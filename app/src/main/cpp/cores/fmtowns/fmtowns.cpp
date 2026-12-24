// PocketPlug - Fujitsu FM TOWNS, on Tsugaru (see fmtowns.h)
// SPDX-License-Identifier: BSD-3-Clause

#include "fmtowns.h"
#include "../../common/dot_font.h"

#if defined(__LP64__)
#include "../../common/chd/chd.h"
#include "../../third_party/tsugaru/pp/tsugaru_api.h"
#include <algorithm>
#include <cstdio>
#include <cstdlib>
#include <cstring>
#include <dirent.h>
#include <map>
#include <mutex>
#include <strings.h>
#include <sys/stat.h>
#include <unistd.h>
#include <zlib.h>

namespace {
FmTownsCore* s_owner = nullptr;   // Tsugaru runs one machine at a time

std::string lower(std::string s) { for (char& c : s) c = char(tolower((unsigned char)c)); return s; }
std::string dirOf(const std::string& p) { size_t i = p.rfind('/'); return i == std::string::npos ? "" : p.substr(0, i + 1); }
std::string baseOf(const std::string& p) { size_t i = p.rfind('/'); return i == std::string::npos ? p : p.substr(i + 1); }
std::string extOf(const std::string& p) { std::string b = baseOf(p); size_t i = b.rfind('.'); return i == std::string::npos ? "" : lower(b.substr(i + 1)); }
std::string stemOf(const std::string& p) { std::string b = baseOf(p); size_t i = b.rfind('.'); return i == std::string::npos ? b : b.substr(0, i); }
long long sizeOf(const std::string& p) { struct stat st; return stat(p.c_str(), &st) == 0 && S_ISREG(st.st_mode) ? (long long)st.st_size : -1; }

bool writeFile(const std::string& path, const void* data, size_t size)
{
    FILE* f = fopen(path.c_str(), "wb");
    if (!f) return false;
    bool ok = fwrite(data, 1, size, f) == size;
    return fclose(f) == 0 && ok;
}

bool readFile(const std::string& path, std::vector<uint8_t>& out, size_t max)
{
    FILE* f = fopen(path.c_str(), "rb");
    if (!f) return false;
    out.resize(max);
    out.resize(fread(out.data(), 1, max, f));
    fclose(f);
    return true;
}

void mkdirs(const std::string& path)
{
    for (size_t i = 1; i <= path.size(); i++)
        if (i == path.size() || path[i] == '/') mkdir(path.substr(0, i).c_str(), 0755);
}

std::string cacheDir()
{
    const char* tmp = getenv("TMPDIR");
    char cwd[512];
    return tmp && *tmp ? tmp : getcwd(cwd, sizeof cwd) ? cwd : ".";
}

std::string msf(unsigned frames)
{
    char b[16];
    snprintf(b, sizeof b, "%02u:%02u:%02u", frames / 4500, frames / 75 % 60, frames % 75);
    return b;
}

// A CD in a .chd, shown to Tsugaru as one file of raw 2352-byte sectors with a cue sheet beside it.
class ChdCd {
public:
    bool open(const std::string& path, std::string& cue, const std::string& rawName, std::string& error)
    {
        std::string why;
        if (!m_chd.open(path, why)) { error = "Can't read this .chd: " + why; return false; }
        cue = "FILE \"" + rawName + "\" BINARY\n";
        unsigned inFile = 0, inChd = 0;
        for (int i = 0; i < 99; i++) {
            std::string meta;
            char type[32] = "", sub[32] = "", pgType[32] = "", pgSub[32] = "";
            int n = 0, frames = 0, pre = 0, post = 0;
            if (m_chd.metadata("CHT2", meta, i)) {
                if (sscanf(meta.c_str(), "TRACK:%d TYPE:%31s SUBTYPE:%31s FRAMES:%d PREGAP:%d PGTYPE:%31s PGSUB:%31s POSTGAP:%d", &n, type, sub, &frames, &pre, pgType, pgSub, &post) < 4) break;
            } else if (m_chd.metadata("CHTR", meta, i)) {
                if (sscanf(meta.c_str(), "TRACK:%d TYPE:%31s SUBTYPE:%31s FRAMES:%d", &n, type, sub, &frames) < 4) break;
            } else break;
            Track t;
            t.first = inFile;
            t.chdFirst = inChd;
            t.frames = unsigned(frames);
            t.audio = !strcmp(type, "AUDIO");
            t.cooked = !strcmp(type, "MODE1");
            if (!t.audio && strcmp(type, "MODE1") && strcmp(type, "MODE1_RAW") && strcmp(type, "MODE2_RAW")) { error = std::string("This .chd has a track type that isn't supported: ") + type; return false; }
            bool stored = pgType[0] == 'V' && pre > 0 && pre < frames;   // the pregap's sectors are in the file
            char head[64];
            snprintf(head, sizeof head, "  TRACK %02d %s\n", n, t.audio ? "AUDIO" : !strcmp(type, "MODE2_RAW") ? "MODE2/2352" : "MODE1/2352");
            cue += head;
            if (stored) cue += "    INDEX 00 " + msf(inFile) + "\n";
            else if (pre > 0) cue += "    PREGAP " + msf(unsigned(pre)) + "\n";
            cue += "    INDEX 01 " + msf(inFile + (stored ? unsigned(pre) : 0)) + "\n";
            m_tracks.push_back(t);
            inFile += t.frames;
            inChd += (t.frames + 3) / 4 * 4;   // chdman pads every track to four sectors
        }
        if (m_tracks.empty()) { error = "This .chd isn't a CD"; return false; }
        m_size = (long long)inFile * 2352;
        return true;
    }
    long long size() const { return m_size; }
    // called from the machine and from Tsugaru's CD music thread
    bool read(long long offset, uint8_t* dst, int len)
    {
        std::lock_guard<std::mutex> lock(m_lock);
        while (len > 0) {
            unsigned s = unsigned(offset / 2352), at = unsigned(offset % 2352);
            if (s != m_have && !sector(s)) return false;
            int n = std::min<int>(len, int(2352 - at));
            memcpy(dst, m_buf + at, size_t(n));
            dst += n; offset += n; len -= n;
        }
        return true;
    }

private:
    struct Track { unsigned first, chdFirst, frames; bool audio, cooked; };
    bool sector(unsigned s)
    {
        m_have = ~0u;
        for (auto& t : m_tracks) {
            if (s < t.first || s >= t.first + t.frames) continue;
            uint64_t from = uint64_t(t.chdFirst + (s - t.first)) * 2448;
            if (t.cooked) {
                memset(m_buf, 0, sizeof m_buf);
                memset(m_buf + 1, 0xff, 10);
                unsigned a = s + 150;
                auto bcd = [](unsigned v) { return uint8_t(v / 10 << 4 | v % 10); };
                m_buf[12] = bcd(a / 4500); m_buf[13] = bcd(a / 75 % 60); m_buf[14] = bcd(a % 75); m_buf[15] = 1;
                if (!m_chd.read(from, m_buf + 16, 2048)) return false;
            } else if (!m_chd.read(from, m_buf, 2352)) return false;
            if (t.audio) for (int i = 0; i < 2352; i += 2) std::swap(m_buf[i], m_buf[i + 1]);
            m_have = s;
            return true;
        }
        return false;
    }
    ChdFile m_chd;
    std::vector<Track> m_tracks;
    long long m_size = 0;
    uint8_t m_buf[2352];
    unsigned m_have = ~0u;
    std::mutex m_lock;
};

std::mutex s_cdLock;
std::map<std::string, std::shared_ptr<ChdCd>> s_cds;

std::shared_ptr<ChdCd> cdNamed(const char* name)
{
    std::lock_guard<std::mutex> lock(s_cdLock);
    auto it = s_cds.find(name);
    return it == s_cds.end() ? nullptr : it->second;
}
long long hostSize(void*, const char* name) { auto c = cdNamed(name); return c ? c->size() : -1; }
int hostRead(void*, const char* name, long long off, unsigned char* dst, int len) { auto c = cdNamed(name); return c && c->read(off, dst, len); }
const towns_host_files kHostFiles = { nullptr, hostSize, hostRead };

// file names in cue sheets are often in another case than the files (or name a file that was renamed)
bool fixCue(const std::string& path, std::string& use, std::string& error)
{
    std::vector<uint8_t> raw;
    if (!readFile(path, raw, 1 << 20)) { error = "Can't read " + baseOf(path); return false; }
    std::string text(raw.begin(), raw.end()), dir = dirOf(path), out;
    std::vector<std::string> names;
    if (DIR* d = opendir(dir.empty() ? "." : dir.c_str())) {
        while (dirent* e = readdir(d)) names.push_back(e->d_name);
        closedir(d);
    }
    int files = 0;
    bool changed = false;
    for (size_t at = 0; at < text.size();) {
        size_t end = text.find('\n', at);
        std::string line = text.substr(at, end == std::string::npos ? std::string::npos : end - at);
        at = end == std::string::npos ? text.size() : end + 1;
        size_t f = line.find_first_not_of(" \t");
        if (f != std::string::npos && line.size() > f + 5 && !strncasecmp(line.c_str() + f, "FILE ", 5)) {
            size_t q1 = line.find('"'), q2 = line.rfind('"');
            std::string name, kind;
            if (q1 != std::string::npos && q2 > q1) { name = line.substr(q1 + 1, q2 - q1 - 1); kind = line.substr(q2 + 1); }
            else {
                size_t a = line.find_first_not_of(" \t", f + 5), b = line.find_last_of(" \t");
                if (a != std::string::npos && b != std::string::npos && b > a) { name = line.substr(a, b - a); kind = line.substr(b); }
            }
            files++;
            if (lower(kind).find("binary") == std::string::npos) { error = "This disc's music is in separate " + extOf(name) + " files; it needs a .cue with .bin tracks, or a .chd"; return false; }
            std::string want = lower(baseOf(name)), found;
            for (size_t i = want.rfind('\\'); i != std::string::npos; i = std::string::npos) want = want.substr(i + 1);
            for (auto& n : names) if (n == name) found = n;
            if (found.empty()) for (auto& n : names) if (lower(n) == want) found = n;
            if (found.empty()) {
                // the only .bin / .img there must be it
                std::vector<std::string> bins;
                for (auto& n : names) if (extOf(n) == "bin" || extOf(n) == "img") bins.push_back(n);
                if (bins.size() == 1) found = bins[0];
            }
            if (found.empty()) { error = "The disc's " + name + " is missing"; return false; }
            if (found != name) changed = true;
            line = "FILE \"" + found + "\" BINARY";
        }
        out += line + "\n";
    }
    if (!files) { error = "The .cue names no files"; return false; }
    use = path;
    if (changed) {
        use = dir + stemOf(path) + ".fixed.cue";
        if (!writeFile(use, out.data(), out.size())) { error = "Can't write beside " + baseOf(path); return false; }
    }
    return true;
}

struct RomPart { const char* file; size_t size; };
const RomPart kParts[] = { { "FMT_SYS.ROM", 0x40000 }, { "FMT_DOS.ROM", 0x80000 }, { "FMT_FNT.ROM", 0x40000 }, { "FMT_DIC.ROM", 0x80000 }, { "FMT_F20.ROM", 0x80000 } };
const int kMhz[] = { 16, 25, 33, 50, 66 };
const int kRam[] = { 2, 4, 6, 10, 16 };
}

FmTownsCore::FmTownsCore() { m_frame.assign(size_t(kW) * kH, 0xff000000u); }

FmTownsCore::~FmTownsCore() { stop(); }

bool FmTownsCore::running() const { return s_owner == this; }

void FmTownsCore::stop()
{
    if (!running()) return;
    saveCmos();
    towns_stop();
    s_owner = nullptr;
}

double FmTownsCore::refreshRate() const { return towns_refresh_rate(); }

bool FmTownsCore::load(const std::vector<RomFile>& roms, std::string& error)
{
    m_dir = cacheDir() + "/fmtowns";
    mkdirs(m_dir + "/rom");
    towns_set_host_files(&kHostFiles);
    std::vector<uint8_t> own[5];
    for (auto& r : roms) {
        std::string n = lower(r.name);
        static const char* kNames[] = { "sys", "dos", "fnt", "dic", "f20" };
        // fmt_sys.rom, or MAME's other versions (fmt_sys_a.rom, fmthr_sys.rom) where there's no plain one
        for (int i = 0; i < 5; i++) {
            if (r.data.size() != kParts[i].size || n.compare(0, 3, "fmt") || n.find(std::string("_") + kNames[i]) == std::string::npos) continue;
            if (own[i].empty() || n == std::string("fmt_") + kNames[i] + ".rom") own[i] = r.data;
        }
        if (n.find("mytowns") != std::string::npos) writeFile(m_dir + "/rom/MYTOWNS.ROM", r.data.data(), r.data.size());
    }
    bool real = !own[0].empty() && !own[1].empty() && !own[2].empty() && !own[3].empty();
    if (!real) {
        // all five from the compatible set: its parts belong together
        std::vector<uint8_t> all(0x200000);
        size_t zn = 0;
        const uint8_t* z = towns_free_roms(&zn);
        uLongf n = all.size();
        if (uncompress(all.data(), &n, z, uLong(zn)) != Z_OK || n != all.size()) { error = "The built-in ROMs are damaged"; return false; }
        size_t at = 0;
        for (int i = 0; i < 5; i++) { own[i].assign(all.begin() + long(at), all.begin() + long(at + kParts[i].size)); at += kParts[i].size; }
        unlink((m_dir + "/rom/MYTOWNS.ROM").c_str());
    }
    for (int i = 0; i < 5; i++) {
        std::string f = m_dir + "/rom/" + kParts[i].file;
        if (own[i].empty()) { unlink(f.c_str()); continue; }
        if (!writeFile(f, own[i].data(), own[i].size())) { error = "No room to unpack the ROMs"; return false; }
    }
    return true;
}

bool FmTownsCore::start(std::string& error)
{
    if (running()) { saveCmos(); towns_stop(); }
    s_owner = this;
    std::string rom = m_dir + "/rom", cdErr;
    towns_config c = {};
    c.rom_dir = rom.c_str();
    c.model = m_model;
    c.mhz = kMhz[std::max(0, std::min(4, m_speed))];
    c.ram_mb = kRam[std::max(0, std::min(4, m_ram))];
    c.fpu = m_model != 1;
    c.pad6 = m_pad6;
    c.cmos = m_cmos.empty() ? nullptr : m_cmos.data();
    c.cmos_size = m_cmos.size();
    for (int d = 0; d < 2; d++) if (!m_fd[d].empty()) c.fd[d] = m_fd[d].c_str();
    if (!m_hd.empty()) c.hd = m_hd.c_str();
    if (!m_cd.empty()) c.cd = m_cd.c_str();
    c.boot_key = m_boot;
    if (const char* e = towns_start(&c)) { error = e; s_owner = nullptr; return false; }
    m_stopped.clear();
    m_off = false;
    m_frames = 0;
    return true;
}

void FmTownsCore::reset()
{
    // a fresh start also takes in changed settings
    std::string error;
    if (!start(error)) m_stopped = error;
}

void FmTownsCore::runFrame()
{
    if (!running() && m_stopped.empty()) reset();
    if (!m_stopped.empty()) { m_keys.clear(); message("THE FM TOWNS STOPPED", "MENU - RESET STARTS IT AGAIN"); return; }
    // the keyboard's buffer is short: two key changes a frame
    for (int i = 0; i < 2 && !m_keys.empty(); i++) { towns_key(m_keys[0] & 0x7f, m_keys[0] & 0x100); m_keys.erase(m_keys.begin()); }
    towns_pad(m_inputs & 0xfff);
    int dx = std::max(-120, std::min(120, int(m_mx))), dy = std::max(-120, std::min(120, int(m_my)));
    m_mx -= float(dx);
    m_my -= float(dy);
    towns_mouse(dx, dy, m_inputs >> 16 & 1, m_inputs >> 18 & 1);
    if (const char* why = towns_run_frame()) { m_stopped = why; saveCmos(); return; }
    m_off = towns_powered_off() != 0;
    if (m_off) message("POWERED OFF", "MENU - RESET TURNS IT ON");
    else picture();
    if (++m_frames % 300 == 0) saveCmos();
}

void FmTownsCore::picture()
{
    int w = 0, h = 0;
    const uint8_t* p = towns_picture(&w, &h);
    if (!p || w <= 0 || h <= 0) return;
    auto row = [&](int sy, uint32_t* out) {
        const uint8_t* s = p + size_t(sy) * size_t(w) * 4;
        if (w <= kW) {
            for (int x = 0; x < kW; x++) { const uint8_t* q = s + (x * w / kW) * 4; out[x] = 0xff000000u | uint32_t(q[0]) << 16 | uint32_t(q[1]) << 8 | q[2]; }
        } else {
            for (int x = 0; x < kW; x++) {
                int a = x * w / kW, b = std::max(a + 1, (x + 1) * w / kW);
                unsigned r = 0, g = 0, bl = 0, n = unsigned(b - a);
                for (int i = a; i < b; i++) { r += s[i * 4]; g += s[i * 4 + 1]; bl += s[i * 4 + 2]; }
                out[x] = 0xff000000u | (r / n) << 16 | (g / n) << 8 | (bl / n);
            }
        }
    };
    if (h == kH || kH % h == 0) {
        for (int y = 0; y < kH; y++) {
            int sy = y * h / kH;
            if (y && sy == (y - 1) * h / kH) std::copy_n(&m_frame[size_t(y - 1) * kW], kW, &m_frame[size_t(y) * kW]);
            else row(sy, &m_frame[size_t(y) * kW]);
        }
        return;
    }
    // 400 lines or a taller mode: blend neighbouring lines so none looks thicker than the rest
    std::vector<uint32_t> lines[2] = { std::vector<uint32_t>(kW), std::vector<uint32_t>(kW) };
    int have[2] = { -1, -1 };
    for (int y = 0; y < kH; y++) {
        int pos = int((2 * y + 1) * long(h) * 128 / kH) - 128;
        pos = std::max(0, std::min((h - 1) * 256, pos));
        int a = pos >> 8, f = pos & 255, b = std::min(h - 1, a + 1);
        for (int k : { a, b }) if (have[k & 1] != k) { row(k, lines[k & 1].data()); have[k & 1] = k; }
        const uint32_t* u = lines[a & 1].data();
        const uint32_t* v = lines[b & 1].data();
        uint32_t* out = &m_frame[size_t(y) * kW];
        for (int x = 0; x < kW; x++) {
            uint32_t rb = ((u[x] & 0xff00ff) * uint32_t(256 - f) + (v[x] & 0xff00ff) * uint32_t(f)) >> 8 & 0xff00ff;
            uint32_t g = ((u[x] & 0xff00) * uint32_t(256 - f) + (v[x] & 0xff00) * uint32_t(f)) >> 8 & 0xff00;
            out[x] = 0xff000000u | rb | g;
        }
    }
}

void FmTownsCore::message(const char* a, const char* b)
{
    std::fill(m_frame.begin(), m_frame.end(), 0xff000000u);
    const char* l[2] = { a, b };
    for (int i = 0; i < 2; i++) {
        const int s = 3;
        int w = 0;
        for (const char* c = l[i]; *c; c++) w += (DOT_FONT[0][*c - 32].w + 1) * s;
        int x = (kW - w) / 2, y = 200 + i * 40;
        for (const char* c = l[i]; *c; c++) {
            const DotGlyph& g = DOT_FONT[0][*c - 32];
            for (int r = 0; r < 7 * s; r++) for (int q = 0; q < g.w * s; q++)
                if (g.row[r / s] >> (q / s) & 1) m_frame[size_t(y + r) * kW + size_t(x + q)] = 0xffc8c8c8u;
            x += (g.w + 1) * s;
        }
    }
}

size_t FmTownsCore::readAudio(int16_t* out, size_t maxSamples)
{
    if (!running()) return 0;
    int16_t lr[1024];
    size_t done = 0;
    while (done < maxSamples) {
        size_t n = towns_audio(lr, std::min<size_t>(512, maxSamples - done));
        if (!n) break;
        for (size_t i = 0; i < n; i++) out[done + i] = int16_t((int(lr[i * 2]) + lr[i * 2 + 1]) / 2);
        done += n;
    }
    return done;
}

void FmTownsCore::setAnalog(int stick, float x, float y)
{
    if (stick != 9) return;
    m_mx += x;
    m_my += y;
}

void FmTownsCore::keyEvent(int code, bool down)
{
    if (code > 0 && code < 0x7f) m_keys.push_back(code | (down ? 0x100 : 0));
}

// 0 CPU speed (at once); from the next reset: 1 six-button pad, 2 start from (0 the machine's choice, 1 CD,
// 2 floppy, 3 hard disk), 3 memory, 4 model (0 any, 1 386DX, 2 486)
void FmTownsCore::setOption(int id, int value)
{
    if (id == 0) { m_speed = value; if (running()) towns_set_mhz(kMhz[std::max(0, std::min(4, value))]); }
    else if (id == 1) m_pad6 = value;
    else if (id == 2) m_boot = value & 3;
    else if (id == 3) m_ram = value;
    else if (id == 4) m_model = value;
}

bool FmTownsCore::openCd(const std::string& path, std::string& use, std::string& error)
{
    std::string e = extOf(path);
    if (e == "cue") return fixCue(path, use, error);
    if (e == "iso" || e == "ccd" || e == "mds") { use = path; return true; }
    mkdirs(m_dir + "/cd");
    if (e == "chd") {
        auto cd = std::make_shared<ChdCd>();
        std::string cue, raw = stemOf(path) + ".chdraw";
        if (!cd->open(path, cue, raw, error)) return false;
        use = m_dir + "/cd/" + stemOf(path) + ".cue";
        if (!writeFile(use, cue.data(), cue.size())) { error = "No room for the disc's cue sheet"; return false; }
        std::lock_guard<std::mutex> lock(s_cdLock);
        s_cds[m_dir + "/cd/" + raw] = cd;
        return true;
    }
    // a lone image: raw or plain sectors, by its size
    long long n = sizeOf(path);
    bool raw = n % 2352 == 0;
    if (n <= 0 || (!raw && n % 2048 != 0)) { error = baseOf(path) + " isn't a CD image"; return false; }
    std::string cue = "FILE \"" + baseOf(path) + "\" BINARY\n  TRACK 01 MODE1/" + (raw ? "2352" : "2048") + "\n    INDEX 01 00:00:00\n";
    use = dirOf(path) + stemOf(path) + ".made.cue";
    if (!writeFile(use, cue.data(), cue.size())) { error = "Can't write beside " + baseOf(path); return false; }
    return true;
}

bool FmTownsCore::mediaInsert(int drive, const std::string& path, std::string& error)
{
    if (drive == 8) {
        m_cmosPath = path;
        readFile(path, m_cmos, 8192);
        return true;
    }
    if (access(path.c_str(), R_OK) != 0) { error = "Can't read " + baseOf(path); return false; }
    if (drive == 0 || drive == 1) {
        m_fd[drive] = path;
        if (running() && !towns_fd_insert(drive, path.c_str())) { m_fd[drive].clear(); error = baseOf(path) + " isn't a floppy image this can read"; return false; }
        return true;
    }
    if (drive == 2) {
        m_hd = path;
        if (running()) reset();
        return true;
    }
    if (drive == 3) {
        std::string use;
        if (!openCd(path, use, error)) return false;
        m_cd = use;
        if (running()) if (const char* e = towns_cd_insert(use.c_str())) { m_cd.clear(); error = e; return false; }
        return true;
    }
    error = "No such drive";
    return false;
}

void FmTownsCore::mediaEject(int drive)
{
    if (drive == 0 || drive == 1) { if (running()) towns_fd_eject(drive); m_fd[drive].clear(); }
    else if (drive == 2) { m_hd.clear(); if (running()) reset(); }
    else if (drive == 3) { m_cd.clear(); if (running()) towns_cd_eject(); }
}

int FmTownsCore::mediaActivity() { return running() ? towns_activity() : 0; }

void FmTownsCore::memory(std::vector<MemRegion>& out)
{
    if (!running()) return;
    size_t n = 0;
    if (uint8_t* p = towns_ram(&n)) out.push_back({ "ram", p, n });
}

// the machine's battery-backed settings go to their own file when they change
void FmTownsCore::saveCmos()
{
    if (!running() || m_cmosPath.empty()) return;
    size_t n = 0;
    const uint8_t* p = towns_cmos(&n);
    if (!p || (m_cmos.size() == n && !memcmp(m_cmos.data(), p, n))) return;
    m_cmos.assign(p, p + n);
    writeFile(m_cmosPath, m_cmos.data(), n);
}

bool FmTownsCore::saveState(std::vector<uint8_t>& out)
{
    if (!running() || !m_stopped.empty()) return false;
    size_t n = towns_save_state(nullptr, 0);
    if (!n) return false;
    // mostly empty memory: packed, or a quick save would be 8 MB and more
    uLongf z = compressBound(uLong(n));
    std::vector<uint8_t> raw(n);
    towns_save_state(raw.data(), n);
    out.resize(8 + z);
    memcpy(out.data(), "FMT1", 4);
    for (int i = 0; i < 4; i++) out[size_t(4 + i)] = uint8_t(n >> (i * 8));
    if (compress2(out.data() + 8, &z, raw.data(), uLong(n), 1) != Z_OK) return false;
    out.resize(8 + z);
    return true;
}

bool FmTownsCore::loadState(const std::vector<uint8_t>& in)
{
    if (in.size() < 9 || memcmp(in.data(), "FMT1", 4)) return false;
    size_t n = 0;
    for (int i = 0; i < 4; i++) n |= size_t(in[size_t(4 + i)]) << (i * 8);
    if (n > (256u << 20)) return false;
    std::vector<uint8_t> raw(n);
    uLongf got = uLong(n);
    if (uncompress(raw.data(), &got, in.data() + 8, uLong(in.size() - 8)) != Z_OK || got != n) return false;
    if (!running() || !m_stopped.empty()) { std::string e; if (!start(e)) return false; }
    return towns_load_state(raw.data(), raw.size()) != 0;
}

#else
// Tsugaru needs a 64-bit processor
FmTownsCore::FmTownsCore() { m_frame.assign(size_t(kW) * kH, 0xff000000u); }
FmTownsCore::~FmTownsCore() {}
bool FmTownsCore::load(const std::vector<RomFile>&, std::string& error) { error = "The FM TOWNS needs a 64-bit phone"; return false; }
void FmTownsCore::reset() {}
void FmTownsCore::runFrame() {}
double FmTownsCore::refreshRate() const { return 60; }
size_t FmTownsCore::readAudio(int16_t*, size_t) { return 0; }
void FmTownsCore::setAnalog(int, float, float) {}
void FmTownsCore::keyEvent(int, bool) {}
void FmTownsCore::setOption(int, int) {}
bool FmTownsCore::mediaInsert(int, const std::string&, std::string&) { return false; }
void FmTownsCore::mediaEject(int) {}
int FmTownsCore::mediaActivity() { return 0; }
void FmTownsCore::memory(std::vector<MemRegion>&) {}
bool FmTownsCore::saveState(std::vector<uint8_t>&) { return false; }
bool FmTownsCore::loadState(const std::vector<uint8_t>&) { return false; }
#endif
