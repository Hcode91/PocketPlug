// PocketPlug - Palm OS handhelds (see palm.h)
// SPDX-License-Identifier: GPL-3.0-or-later

#include "palm.h"
#include "../../third_party/cloudpilot/pp/ppalm.h"
#include <algorithm>
#include <cmath>
#include <cstdio>
#include <cstring>
#include <dirent.h>
#include <zlib.h>

namespace {
const PalmCore* s_owner = nullptr;      // there's one emulated Palm in the library; the core made last has it

bool readAll(const std::string& p, std::vector<uint8_t>& out)
{
    FILE* f = fopen(p.c_str(), "rb");
    if (!f) return false;
    fseek(f, 0, SEEK_END); long n = ftell(f); fseek(f, 0, SEEK_SET);
    out.resize(n > 0 ? size_t(n) : 0);
    bool ok = n > 0 && fread(out.data(), 1, out.size(), f) == out.size();
    fclose(f);
    return ok;
}
std::string ext(const std::string& n)
{
    size_t d = n.rfind('.'); std::string e = d == std::string::npos ? "" : n.substr(d + 1);
    for (auto& c : e) c = char(tolower((unsigned char)c));
    return e;
}
constexpr char MAGIC[8] = { 'P', 'P', 'A', 'L', 'M', '0', '1', 0 };
}

PalmCore::PalmCore(const char* device) : m_device(device), m_frame(160 * 160, 0xff101010u), m_chunk(4096) {}
PalmCore::~PalmCore() { if (s_owner == this) { ppalm_close(); s_owner = nullptr; } }
bool PalmCore::owns(const PalmCore* c) { return s_owner == c; }

bool PalmCore::load(const std::vector<RomFile>& roms, std::string& error)
{
    // the app lists the machine's usual Palm OS first
    for (auto& r : roms) if (r.data.size() >= 0x80000)
        m_roms.push_back({ r.name, r.data, uint32_t(crc32(0, r.data.data(), uInt(r.data.size()))) });
    if (m_roms.empty()) { error = "The Palm's ROM is missing"; return false; }
    return open(0, error);
}

bool PalmCore::open(size_t rom, std::string& error)
{
    if (s_owner && s_owner != this) ppalm_close();
    s_owner = this;
    m_rom = rom;
    if (const char* e = ppalm_open(m_roms[rom].data.data(), m_roms[rom].data.size(), m_device)) { error = e; return false; }
    m_in = 0; m_down = false; m_iconFrames = 0; m_audio.clear();
    return true;
}

void PalmCore::wait(double seconds)
{
    bool ok = true;
    for (double t = 0; t < seconds && ok; t += 1 / 60.0) ppalm_run(1 / 60.0, m_chunk.data(), m_chunk.size(), &ok);
}
void PalmCore::tap(int x, int y, double after) { ppalm_pen(x, y, true); wait(0.14); ppalm_pen(0, 0, false); wait(0.34 + after); }

// The first-time setup, tapped through as its owner would: the stylus targets, the language, the date, "Done"
void PalmCore::setUp()
{
    const std::string& n = m_roms[m_rom].name;
    int os = 41;
    for (size_t i = 0; i + 1 < n.size(); i++) if (isdigit((unsigned char)n[i]) && isdigit((unsigned char)n[i + 1])) { os = (n[i] - '0') * 10 + n[i + 1] - '0'; break; }
    wait(4);
    auto targets = [&] { tap(10, 10, 1); tap(149, 149, 1); tap(79, 60, 1.5); };
    if (!strcmp(m_device, "PalmM515")) { targets(); tap(16, 152, 1); tap(25, 147, 4); tap(67, 152, 1); tap(131, 152, 1.5); }
    else if (os >= 33) { tap(80, 80, 1); tap(80, 80, 1); targets(); tap(67, 152, 1); tap(os >= 40 ? 108 : 97, 152, 1.5); }
    else targets();
}

// it doesn't switch itself off, and its clock is the phone's
void PalmCore::woken() { ppalm_autooff(0); ppalm_clock(); }

void PalmCore::reset()
{
    if (!owns(this)) return;
    ppalm_reset(0);
    wait(4);
    woken();
}

int PalmCore::install(const std::string& path)
{
    std::vector<uint8_t> d;
    if (!readAll(path, d) || d.size() < 78) return -1;
    int r = ppalm_install(d.data(), d.size());
    if (r == 2) { reset(); r = 1; }
    return r;
}

bool PalmCore::mediaInsert(int drive, const std::string& path, std::string& error)
{
    if (!owns(this)) { error = "Another Palm is running"; return false; }
    if (drive == 9) {
        if (ppalm_launch(path.c_str())) return true;
        error = "The Palm couldn't start " + path; return false;
    }
    if (drive == 1) {
        int r = install(path);
        if (r > 0) return true;
        error = r == -1 ? "This isn't a Palm file, or it doesn't fit" : "The Palm didn't take this file"; return false;
    }
    if (drive != 0) { error = "No drives"; return false; }
    m_folder = path;
    std::vector<uint8_t> kept;
    if (readAll(path + "/." + m_device, kept) && unpack(kept)) { woken(); return true; }
    // a new Palm
    if (!open(size_t(std::clamp(m_want, 0, int(m_roms.size()) - 1)), error)) return false;
    setUp();
    std::vector<std::string> files; std::string failed;
    if (DIR* d = opendir(path.c_str())) {
        while (dirent* e = readdir(d)) { std::string n = e->d_name, x = ext(n); if (n[0] != '.' && (x == "prc" || x == "pdb" || x == "pqa")) files.push_back(n); }
        closedir(d);
    }
    std::sort(files.begin(), files.end());
    for (auto& f : files) if (install(path + "/" + f) <= 0) failed += (failed.empty() ? "" : ", ") + f;
    woken();
    if (!failed.empty()) { error = "The Palm didn't take " + failed; return false; }
    return true;
}

bool PalmCore::mediaSave(int drive, const std::string& path)
{
    std::vector<uint8_t> z;
    if (drive != 0 || m_folder.empty() || !owns(this) || !ppalm_ready() || !pack(z)) return false;
    std::string to = (path.empty() ? m_folder : path) + "/." + m_device, part = to + ".part";
    FILE* f = fopen(part.c_str(), "wb");
    if (!f) return false;
    bool ok = fwrite(z.data(), 1, z.size(), f) == z.size();
    ok = fclose(f) == 0 && ok;
    if (ok && rename(part.c_str(), to.c_str()) == 0) return true;
    remove(part.c_str());
    return false;
}

int PalmCore::mediaActivity() { return owns(this) ? (m_on ? 1 : 0) | (ppalm_ready() ? 2 : 0) : 0; }

void PalmCore::runFrame()
{
    if (!owns(this)) return;
    if (m_iconFrames && !--m_iconFrames) ppalm_pen(0, 0, false);
    bool ok = true;
    size_t n = ppalm_run(1 / 60.0, m_chunk.data(), m_chunk.size(), &ok);
    if (m_audio.size() < 44100) m_audio.insert(m_audio.end(), m_chunk.begin(), m_chunk.begin() + long(n));
    if (!ok) { ppalm_reset(0); return; }            // it did something no Palm survives: as with the pin in the back
    bool colour = m_white || strcmp(m_device, "PalmM515") == 0 || strcmp(m_device, "PalmIIIc") == 0;
    m_on = ppalm_frame(m_frame.data(), colour);
    if (!m_on) std::fill(m_frame.begin(), m_frame.end(), colour ? 0xff0c0d0fu : 0xff8f9a80u);
}

size_t PalmCore::readAudio(int16_t* out, size_t max)
{
    size_t n = std::min(max, m_audio.size());
    std::copy_n(m_audio.begin(), n, out);
    m_audio.erase(m_audio.begin(), m_audio.begin() + long(n));
    return n;
}

void PalmCore::setInputs(uint32_t p)
{
    uint32_t c = p ^ m_in; m_in = p;
    if (!c || !owns(this)) return;
    for (int i = 0; i < 7; i++) if (c >> i & 1) ppalm_button(i, p >> i & 1);
    // the icons printed beside the writing area, and the middle of the area itself
    static const int at[5][2] = { { 14, 175 }, { 14, 205 }, { 147, 175 }, { 147, 205 }, { 58, 190 } };
    for (int i = 0; i < 5; i++) if (c >> (7 + i) & 1 && p >> (7 + i) & 1 && !m_down) { ppalm_pen(at[i][0], at[i][1], true); m_iconFrames = 6; }
}

void PalmCore::setAnalog(int stick, float x, float y)
{
    if (stick || !owns(this)) return;
    if (x < 0) { if (m_down) ppalm_pen(0, 0, false); m_down = false; return; }
    int px = std::clamp(int(x * 160), 0, 159), py = std::clamp(int(y * 160), 0, 219);
    if (m_down && px == m_px && py == m_py) return;
    m_px = px; m_py = py; m_down = true; m_iconFrames = 0;
    ppalm_pen(px, py, true);
}

void PalmCore::keyEvent(int code, bool down) { if (down && owns(this)) ppalm_key(code & 0xff); }
void PalmCore::setWallClock(int64_t) { if (owns(this)) ppalm_clock(); }

void PalmCore::setOption(int id, int value)
{
    if (id == 0) m_want = value;
    if (id == 1) reset();
    if (id == 2) m_white = value != 0;
}

// a state: magic, the ROM's CRC, the length unpacked, then zlib
bool PalmCore::pack(std::vector<uint8_t>& out)
{
    size_t n = ppalm_save_size();
    if (!n) return false;
    std::vector<uint8_t> raw(n);
    if (!ppalm_save(raw.data(), n)) return false;
    uLongf z = compressBound(uLong(n));
    out.resize(16 + z);
    uint32_t len = uint32_t(n);
    std::memcpy(&out[0], MAGIC, 8); std::memcpy(&out[8], &m_roms[m_rom].crc, 4); std::memcpy(&out[12], &len, 4);
    if (compress2(&out[16], &z, raw.data(), uLong(n), 1) != Z_OK) return false;
    out.resize(16 + z);
    return true;
}

bool PalmCore::unpack(const std::vector<uint8_t>& in)
{
    uint32_t crc, len;
    if (in.size() < 20 || std::memcmp(in.data(), MAGIC, 8)) return false;
    std::memcpy(&crc, &in[8], 4); std::memcpy(&len, &in[12], 4);
    size_t rom = 0;
    while (rom < m_roms.size() && m_roms[rom].crc != crc) rom++;
    if (rom == m_roms.size() || len > (64u << 20)) return false;
    std::vector<uint8_t> raw(len);
    uLongf n = len;
    if (uncompress(raw.data(), &n, &in[16], uLong(in.size() - 16)) != Z_OK || n != len) return false;
    std::string e;
    if (rom != m_rom && !open(rom, e)) return false;
    m_in = 0; m_down = false;
    return ppalm_load(raw.data(), raw.size());
}

bool PalmCore::saveState(std::vector<uint8_t>& out) { return owns(this) && pack(out); }
bool PalmCore::loadState(const std::vector<uint8_t>& in) { if (!owns(this) || !unpack(in)) return false; ppalm_clock(); return true; }
