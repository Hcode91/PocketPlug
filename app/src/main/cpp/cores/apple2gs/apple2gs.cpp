// PocketPlug - Apple IIGS. See apple2gs.h.
// SPDX-License-Identifier: GPL-3.0-or-later

#include "apple2gs.h"
#include <algorithm>
#include <cstdio>
#include <cstdlib>
#include <cstring>
#include <sys/stat.h>

extern "C" {
void pp_kegs_rom_api(const uint8_t* rom, int size, const uint8_t* letters);
bool pp_kegs_start_api(const uint8_t* bram, int megabytes);
void pp_kegs_stop_api(void);
void pp_kegs_reset_api(void);
void pp_kegs_speed_api(int slow);
void pp_kegs_bram_api(uint8_t* to);
void pp_kegs_frame_api(void);
const uint32_t* pp_kegs_picture_api(int* width, int* height, int* stride);
int pp_kegs_sound_api(int16_t* to, int max);
void pp_kegs_key_api(int code, bool down);
void pp_kegs_mouse_api(int dx, int dy, bool button);
void pp_kegs_stick_api(int x, int y, int buttons);
const uint8_t* pp_kegs_ram_api(int bank);
int pp_kegs_drives_api(void);
bool pp_kegs_disk_api(int slot, int drive, const char* path);
void pp_kegs_flush_api(void);
size_t pp_kegs_state_size_api(void);
size_t pp_kegs_save_api(uint8_t* to, size_t n);
bool pp_kegs_load_api(const uint8_t* from, size_t n);
}

namespace {
Apple2gsCore* s_owner = nullptr;
enum { BRAM = 512, BLOCK = 512 };

bool readFile(const std::string& path, std::vector<uint8_t>& out)
{
    FILE* f = fopen(path.c_str(), "rb");
    if (!f) return false;
    fseek(f, 0, SEEK_END); long n = ftell(f); fseek(f, 0, SEEK_SET);
    out.resize(size_t(std::max(n, 0L)));
    bool ok = fread(out.data(), 1, out.size(), f) == out.size();
    fclose(f);
    return ok;
}
bool writeFile(const std::string& path, const uint8_t* p, size_t n)
{
    std::string part = path + ".part";
    FILE* f = fopen(part.c_str(), "wb");
    if (!f) return false;
    bool ok = fwrite(p, 1, n, f) == n;
    ok = fclose(f) == 0 && ok && rename(part.c_str(), path.c_str()) == 0;
    if (!ok) remove(part.c_str());
    return ok;
}
long sizeOf(const std::string& path) { struct stat s; return stat(path.c_str(), &s) ? -1 : long(s.st_size); }
std::string nameOf(const std::string& path) { size_t s = path.rfind('/'); return s == std::string::npos ? path : path.substr(s + 1); }
std::string ending(const std::string& p) { size_t d = p.rfind('.'); std::string e = d == std::string::npos ? "" : p.substr(d + 1); for (char& c : e) c = char(tolower(c)); return e; }

/** how much a disk holds: the image's own word for it where it has one */
long holds(const std::string& path)
{
    std::vector<uint8_t> h(64);
    long n = sizeOf(path);
    if (FILE* f = fopen(path.c_str(), "rb")) { if (fread(h.data(), 1, h.size(), f) != h.size()) h.assign(64, 0); fclose(f); }
    if (!std::memcmp(h.data(), "2IMG", 4)) return n - 64;
    if (!std::memcmp(h.data(), "WOZ", 3)) return h[21] == 1 ? 143360 : 819200;
    return n;
}

void put32(std::vector<uint8_t>& o, uint32_t v) { for (int i = 0; i < 4; i++) o.push_back(uint8_t(v >> (8 * i))); }
struct Reader {
    const std::vector<uint8_t>& b; size_t at = 0; bool bad = false;
    uint32_t n32() { if (b.size() - at < 4) { bad = true; return 0; } uint32_t v = b[at] | b[at + 1] << 8 | b[at + 2] << 16 | uint32_t(b[at + 3]) << 24; at += 4; return v; }
    const uint8_t* bytes(size_t n) { if (bad || b.size() - at < n) { bad = true; return nullptr; } const uint8_t* p = b.data() + at; at += n; return p; }
};
}

Apple2gsCore::~Apple2gsCore() { stop(); }
bool Apple2gsCore::mine() const { return s_owner == this; }

bool Apple2gsCore::load(const std::vector<RomFile>& roms, std::string& error)
{
    std::vector<uint8_t> a, b;
    for (auto& r : roms) {
        if (r.name == "341-0728" && r.data.size() == 0x20000) a = r.data;
        // the chip's two halves are the other way round in the computer
        if (r.name == "341-0748" && r.data.size() == 0x20000) { b.assign(r.data.begin() + 0x10000, r.data.end()); b.insert(b.end(), r.data.begin(), r.data.begin() + 0x10000); }
        if (r.name == "342-0077-b" && r.data.size() == 0x20000 && !m_rom3) b = r.data;
        if (r.name == "344s0047.bin" && r.data.size() == 0x4000) m_letters.assign(r.data.begin(), r.data.begin() + 0x800);
    }
    if (m_rom3) m_rom = a;
    m_rom.insert(m_rom.end(), b.begin(), b.end());
    if (m_letters.empty()) { error = "Missing 344s0047.bin (from the apple2gs zip)"; return false; }
    if (m_rom.size() != (m_rom3 ? 0x40000u : 0x20000u)) { error = m_rom3 ? "Missing 341-0728 or 341-0748 (from the apple2gs zip)" : "Missing 342-0077-b (from the apple2gsr1 zip)"; return false; }
    const char* tmp = getenv("TMPDIR");
    m_saves = std::string(tmp && *tmp ? tmp : "/tmp") + "/apple2gs";
    mkdir(m_saves.c_str(), 0700);
    return boot("", error);
}

void Apple2gsCore::stop()
{
    if (!mine()) return;
    for (Disk& d : m_disks) take(d);
    std::vector<uint8_t> bram(BRAM);
    pp_kegs_bram_api(bram.data());
    writeFile(m_saves + (m_rom3 ? "/control-panel-3" : "/control-panel-1"), bram.data(), bram.size());
    pp_kegs_stop_api();
    s_owner = nullptr;
}

bool Apple2gsCore::boot(const std::string& path, std::string& error)
{
    if (s_owner) s_owner->stop();
    s_owner = this;
    std::vector<uint8_t> bram;
    if (!readFile(m_saves + (m_rom3 ? "/control-panel-3" : "/control-panel-1"), bram) || bram.size() != BRAM) bram.clear();
    pp_kegs_rom_api(m_rom.data(), int(m_rom.size()), m_letters.data());
    if (!pp_kegs_start_api(bram.empty() ? nullptr : bram.data(), m_mb)) { error = "The computer didn't start"; return false; }
    pp_kegs_speed_api(m_slow);
    m_button = false; m_mx = m_my = 0;
    return path.empty() || put(m_disks[0], 0, path, error);
}

/** the original disk goes in; from the moment one is kept in the saves folder, that one */
bool Apple2gsCore::put(Disk& d, int drive, const std::string& path, std::string& error)
{
    take(d);
    long n = holds(path);
    if (n < 1024) { error = "This disk can't be read"; return false; }
    std::string e = ending(path), work = path;
    d.slot = n < 300000 ? 6 : n <= 1000000 ? 5 : 7; d.drive = drive;
    if (e == "sdk" || e == "gz") d.slot = 5;                    // packed ones can only be read
    else {
        // the same disk in both drives would be written to twice
        Disk& other = m_disks[&d == &m_disks[0] ? 1 : 0];
        if (other.path == path) take(other);
        work = m_saves + "/" + nameOf(path);
        std::vector<uint8_t> b;
        long have = sizeOf(work);                               // (a .woz may grow when it's written to)
        if ((have < 0 || (have != sizeOf(path) && e != "woz")) && (!readFile(path, b) || !writeFile(work, b.data(), b.size()))) { error = "There's no room for the disk's copy"; return false; }
    }
    if (!pp_kegs_disk_api(d.slot, d.drive, work.c_str())) { error = "This disk can't be read"; pp_kegs_disk_api(d.slot, d.drive, nullptr); if (work != path) remove(work.c_str()); d = Disk(); return false; }
    d.path = path; d.work = work;
    return true;
}
void Apple2gsCore::take(Disk& d)
{
    if (d.path.empty()) return;
    pp_kegs_disk_api(d.slot, d.drive, nullptr);
    // a copy nothing was written to isn't kept
    std::vector<uint8_t> a, b;
    if (d.work != d.path && readFile(d.path, a) && readFile(d.work, b) && a == b) remove(d.work.c_str());
    d = Disk();
}

void Apple2gsCore::reset() { std::string e, a = m_disks[0].path, b = m_disks[1].path; if (boot(a, e) && !b.empty()) put(m_disks[1], 1, b, e); }

void Apple2gsCore::runFrame()
{
    if (!mine()) return;
    float x = float(int(m_in >> 3 & 1) - int(m_in >> 2 & 1)), y = float(int(m_in >> 1 & 1) - int(m_in & 1));
    if (x == 0 && y == 0) { x = m_ax; y = m_ay; }
    pp_kegs_stick_api(int(x * 32767), int(y * 32767), int(m_in >> 4 & 3));
    int dx = int(m_mx), dy = int(m_my);
    bool button = m_in >> 8 & 1;
    if (dx || dy || button != m_button) { pp_kegs_mouse_api(dx, dy, button); m_mx -= float(dx); m_my -= float(dy); m_button = button; }
    pp_kegs_frame_api();
    int w, h, stride;
    const uint32_t* p = pp_kegs_picture_api(&w, &h, &stride);
    w = std::min(w, 704); h = std::min(h, 462);
    if (p) for (int r = 0; r < h; r++) for (int c = 0; c < w; c++) m_frame[size_t(r) * 704 + size_t(c)] = 0xff000000u | p[size_t(r) * size_t(stride) + size_t(c)];
}
size_t Apple2gsCore::readAudio(int16_t* out, size_t max) { return mine() ? size_t(pp_kegs_sound_api(out, int(max / 2))) * 2 : 0; }

void Apple2gsCore::setAnalog(int stick, float x, float y)
{
    if (stick == 9) { m_mx += x; m_my += y; }
    else if (stick == 0) { m_ax = std::clamp(x, -1.f, 1.f); m_ay = std::clamp(y, -1.f, 1.f); }
}
void Apple2gsCore::keyEvent(int code, bool down) { if (mine() && code >= 0 && code < 0x80) pp_kegs_key_api(code, down); }

void Apple2gsCore::setOption(int id, int value)
{
    if (id == 1) reset();
    else if (id == 2) { m_slow = value; if (mine()) pp_kegs_speed_api(value); }
    else if (id == 3) { value = std::clamp(value, 0, 8); if (value != m_mb) { m_mb = value; if (mine()) reset(); } }
    else if (id == 4 && mine()) pp_kegs_reset_api();
}

int Apple2gsCore::mediaActivity() { return mine() && pp_kegs_drives_api() & 1 ? 1 << 29 : 0; }

bool Apple2gsCore::mediaInsert(int drive, const std::string& path, std::string& error)
{
    if (drive == 8) { std::string g = m_disks[0].path; stop(); m_saves = path; return boot(g, error); }
    if (drive == 0) return boot(path, error);
    if ((drive != 1 && drive != 3) || !mine()) { error = "No such drive"; return false; }
    if (path.empty()) { mediaEject(drive); return true; }
    return put(m_disks[drive == 3], drive == 3, path, error);
}
bool Apple2gsCore::mediaSave(int, const std::string&) { if (mine()) pp_kegs_flush_api(); return mine(); }
void Apple2gsCore::mediaEject(int drive) { if (mine()) take(m_disks[drive == 3]); }

void Apple2gsCore::memory(std::vector<MemRegion>& out) { if (mine()) if (const uint8_t* p = pp_kegs_ram_api(0)) out.push_back({ "ram", p, 0x20000 }); }

// ---- save states: the computer, and what the disks in it have that the originals don't ----
bool Apple2gsCore::saveState(std::vector<uint8_t>& out)
{
    if (!mine()) return false;
    pp_kegs_flush_api();
    out.assign(pp_kegs_state_size_api() + 4, 0);
    size_t n = out.size() > 4 ? pp_kegs_save_api(out.data() + 4, out.size() - 4) : 0;
    if (!n) return false;
    out.resize(n + 4);
    for (int i = 0; i < 4; i++) out[size_t(i)] = uint8_t(n >> (8 * i));
    for (const Disk& d : m_disks) {
        put32(out, uint32_t(d.path.size())); out.insert(out.end(), d.path.begin(), d.path.end());
        std::vector<uint8_t> a, b;
        size_t count = out.size(); uint32_t blocks = 0; put32(out, 0);
        if (d.work == d.path || !readFile(d.path, a) || !readFile(d.work, b) || a.size() != b.size()) continue;
        for (size_t at = 0; at < a.size(); at += BLOCK) {
            size_t l = std::min(size_t(BLOCK), a.size() - at);
            if (!std::memcmp(&a[at], &b[at], l)) continue;
            put32(out, uint32_t(at)); out.insert(out.end(), b.begin() + long(at), b.begin() + long(at + l)); blocks++;
        }
        for (int i = 0; i < 4; i++) out[count + size_t(i)] = uint8_t(blocks >> (8 * i));
    }
    return true;
}
bool Apple2gsCore::loadState(const std::vector<uint8_t>& in)
{
    if (!mine()) return false;
    Reader r { in };
    uint32_t n = r.n32();
    const uint8_t* state = r.bytes(n);
    if (!state) return false;
    struct Was { std::string path; std::vector<std::pair<uint32_t, const uint8_t*>> blocks; std::vector<uint8_t> image; } was[2];
    for (Was& w : was) {
        uint32_t l = r.n32(); const uint8_t* p = l < 4096 ? r.bytes(l) : nullptr;
        if (!p) return false;
        w.path.assign(reinterpret_cast<const char*>(p), l);
        // the app's folder has another name on another phone: the disk of that name beside the ones that are in
        if (l && sizeOf(w.path) < 0) for (const Disk& d : m_disks) if (!d.path.empty()) { std::string q = d.path.substr(0, d.path.size() - nameOf(d.path).size()) + nameOf(w.path); if (sizeOf(q) >= 0) { w.path = q; break; } }
        if (l && !readFile(w.path, w.image)) return false;
        for (uint32_t c = r.n32(); c && !r.bad; c--) {
            uint32_t at = r.n32(); if (at >= w.image.size()) return false;
            size_t m = std::min(size_t(BLOCK), w.image.size() - at);
            const uint8_t* b = r.bytes(m); if (!b) return false;
            std::memcpy(&w.image[at], b, m);
        }
    }
    if (r.bad) return false;
    std::string e;
    for (int i = 0; i < 2; i++) take(m_disks[i]);
    for (int i = 0; i < 2; i++) if (!was[i].path.empty()) {
        std::string x = ending(was[i].path);
        if (x != "sdk" && x != "gz" && !writeFile(m_saves + "/" + nameOf(was[i].path), was[i].image.data(), was[i].image.size())) return false;
        if (!put(m_disks[i], i, was[i].path, e)) return false;
    }
    return pp_kegs_load_api(state, n);
}
