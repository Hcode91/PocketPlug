// PocketPlug - a CP/M 2.2 computer that needs no ROMs or system disk (see cpm.h)
// SPDX-License-Identifier: GPL-2.0-or-later
#include "cpm.h"
#include <algorithm>
#include <cctype>
#include <cstring>
#include <ctime>
#include <dirent.h>
#include <sys/stat.h>
#include <unistd.h>

static const uint32_t STATE_MAGIC = 0x314d5043;   // "CPM1"

bool CpmCore::load(const std::vector<RomFile>&, std::string&)
{
    m_s.clock = 40;
    reset();
    return true;
}

void CpmCore::reset()
{
    closeAll();
    int vt = m_s.terminal, clock = m_s.clock;
    std::memset(&m_s, 0, sizeof m_s);
    m_s.terminal = vt; m_s.vt52 = vt == 1; m_s.known = vt != 0; m_s.clock = clock;
    m_batch.clear(); m_text.clear();
    clear(0, 0, 23, 79);
    m_s.bottom = 23; m_s.cursorOn = 1;
    z80_init(&m_cpu);
    m_cpu.read_byte = rd; m_cpu.write_byte = wr; m_cpu.port_in = in; m_cpu.port_out = out; m_cpu.userdata = this;
    say("64K CP/M 2.2\r\n");
    warmBoot();
}

// ---------------- the operating system's memory ----------------
void CpmCore::lowMemory()
{
    uint8_t* r = m_s.ram;
    auto jp = [&](uint16_t at, uint16_t to) { r[at] = 0xc3; r[at + 1] = to & 255; r[at + 2] = to >> 8; };
    jp(0x0000, BIOS + 3);
    jp(0x0005, BDOS);
    r[3] = 0;
    std::memset(r + 0xf800, 0, 0x800);
    static const uint8_t serial[6] = { 'P', 'P', 0, 0, 0, 1 };
    std::memcpy(r + 0xf800, serial, 6);
    r[BDOS] = 0xc9;
    for (int i = 0; i < 17; i++) { jp(uint16_t(BIOS + 3 * i), uint16_t(BIOSCODE + i)); r[BIOSCODE + i] = 0xc9; }
    // drives of 8 MB in blocks of 4 KB, 1024 names
    static const uint8_t dpb[15] = { 0x80, 0, 5, 31, 1, 0xff, 0x07, 0xff, 0x03, 0xff, 0, 0, 0, 0, 0 };
    std::memcpy(r + DPB, dpb, sizeof dpb);
    for (int i = 0; i < 2; i++) {
        uint8_t* d = r + DPH + 16 * i;
        d[8] = 0x80; d[9] = 0xfc;           // the directory buffer
        d[10] = DPB & 255; d[11] = DPB >> 8;
        d[14] = ALV & 255; d[15] = ALV >> 8;
    }
    std::memset(r + ALV, 0xff, 1);
}

void CpmCore::warmBoot()
{
    for (auto& f : m_files) fflush(f.second);
    closeAll();
    lowMemory();
    m_s.dma = 0x80;
    m_s.mode = 0;
    m_s.lineLen = 0;
    if ((m_s.ram[4] & 15) > 1 || m_folder[m_s.ram[4] & 15].empty()) m_s.ram[4] = 0;
    prompt();
}

void CpmCore::ret(uint16_t hl)
{
    m_cpu.h = hl >> 8; m_cpu.l = hl & 255; m_cpu.a = m_cpu.l; m_cpu.b = m_cpu.h;
}

int CpmCore::takeKey()
{
    int k = m_s.keys[0];
    std::memmove(m_s.keys, m_s.keys + 1, size_t(--m_s.nkeys));
    return k;
}

void CpmCore::keyEvent(int code, bool down)
{
    if (down && code > 0 && code < 0x80 && m_s.nkeys < 250) m_s.keys[m_s.nkeys++] = uint8_t(code);
}

void CpmCore::echo(uint8_t c)
{
    if (c < 32 && c != 7 && c != 8 && c != 9 && c != 10 && c != 13) { put('^'); put(uint8_t(c + 64)); }
    else put(c);
}

/** The BDOS's line editor. What has been typed stays in m_s, so a line can take any number of frames. */
int CpmCore::readLine(uint8_t* buf, int max)
{
    auto rub = [&] {
        uint8_t c = m_s.line[--m_s.lineLen];
        for (int i = 0; i < (c < 32 ? 2 : 1); i++) { put(8); put(' '); put(8); }
    };
    while (m_s.nkeys) {
        int k = takeKey();
        if (k == 13 || k == 10) { put(13); int n = m_s.lineLen; std::memcpy(buf, m_s.line, size_t(n)); m_s.lineLen = 0; return n; }
        if (k == 3 && !m_s.lineLen) { put('^'); put('C'); return -2; }
        if (k == 8 || k == 0x7f) { if (m_s.lineLen) rub(); continue; }
        if (k == 21 || k == 24) { while (m_s.lineLen) rub(); continue; }
        if (k == 5) { put(13); put(10); continue; }
        if (m_s.lineLen >= max) { put(7); continue; }
        m_s.line[m_s.lineLen++] = uint8_t(k);
        if (k == 9) { put(' '); m_s.line[m_s.lineLen - 1] = ' '; } else echo(uint8_t(k));
    }
    return -1;
}

// ---------------- files ----------------
static std::string fcbName(const uint8_t* n)
{
    std::string s;
    for (int i = 0; i < 11; i++) s += char(toupper(n[i] & 0x7f));
    return s;
}

/** "zork1.com" as "ZORK1   COM"; empty when it isn't a name CP/M can have */
static std::string cpmName(const std::string& host)
{
    size_t dot = host.rfind('.');
    std::string a = host.substr(0, dot), b = dot == std::string::npos ? "" : host.substr(dot + 1);
    if (a.empty() || a.size() > 8 || b.size() > 3 || a.find('.') != std::string::npos) return "";
    std::string s = a + std::string(8 - a.size(), ' ') + b + std::string(3 - b.size(), ' ');
    for (char& c : s) { if ((unsigned char)c < 32 || (unsigned char)c > 126 || strchr("<>,;:=?*[]", c)) return ""; c = char(toupper(c)); }
    return s;
}

static std::string hostName(const std::string& n)
{
    std::string a = n.substr(0, 8), b = n.substr(8);
    while (!a.empty() && a.back() == ' ') a.pop_back();
    while (!b.empty() && b.back() == ' ') b.pop_back();
    for (char& c : a) if (c == '/') c = '_';
    for (char& c : b) if (c == '/') c = '_';
    return b.empty() ? a : a + "." + b;
}

std::vector<CpmCore::Entry> CpmCore::dir(int drive)
{
    std::vector<Entry> v;
    if (drive < 0 || drive > 1 || m_folder[drive].empty()) return v;
    if (DIR* d = opendir(m_folder[drive].c_str())) {
        while (dirent* e = readdir(d)) {
            std::string n = cpmName(e->d_name);
            struct stat st;
            if (n.empty() || stat((m_folder[drive] + "/" + e->d_name).c_str(), &st) != 0 || !S_ISREG(st.st_mode)) continue;
            v.push_back({ n, m_folder[drive] + "/" + e->d_name, long(st.st_size) });
        }
        closedir(d);
    }
    std::sort(v.begin(), v.end(), [](const Entry& a, const Entry& b) { return a.name < b.name; });
    return v;
}

bool CpmCore::match(const uint8_t* p, const std::string& n)
{
    for (int i = 0; i < 11; i++) if ((p[i] & 0x7f) != '?' && toupper(p[i] & 0x7f) != n[size_t(i)]) return false;
    return true;
}

int CpmCore::driveOf(uint16_t fcb) const
{
    int d = m_s.ram[fcb] & 0x1f;
    return d == 0 || m_s.ram[fcb] == '?' ? m_s.ram[4] & 15 : d - 1;
}

std::string CpmCore::find(int drive, const uint8_t* name, long* size)
{
    for (auto& e : dir(drive)) if (match(name, e.name)) { if (size) *size = e.size; return e.host; }
    return "";
}

void CpmCore::closeAll() { for (auto& f : m_files) fclose(f.second); m_files.clear(); }
void CpmCore::closeFile(const std::string& path) { auto i = m_files.find(path); if (i != m_files.end()) { fclose(i->second); m_files.erase(i); } }

/** The file an FCB names, kept open between calls under "drive + name" */
FILE* CpmCore::file(int drive, uint16_t fcb, bool create)
{
    if (drive < 0 || drive > 1 || m_folder[drive].empty()) return nullptr;
    m_light[drive] = 8;
    std::string n = fcbName(m_s.ram + fcb + 1), id = char('A' + drive) + n;
    if (create) closeFile(id);
    auto i = m_files.find(id);
    if (i != m_files.end()) return i->second;
    std::string path = find(drive, m_s.ram + fcb + 1);
    if (path.empty() && !create) return nullptr;
    if (path.empty()) {
        path = hostName(n);
        if (path.empty() || n.find('?') != std::string::npos) return nullptr;
        path = m_folder[drive] + "/" + path;
    }
    FILE* f = fopen(path.c_str(), create ? "w+b" : "r+b");
    if (!f) f = fopen(path.c_str(), "rb");
    if (!f) return nullptr;
    if (m_files.size() > 12) closeAll();
    return m_files[id] = f;
}

/** what an opened extent looks like in its FCB: its number of records, and blocks in use */
void CpmCore::extent(uint8_t* f, long size)
{
    long recs = (size + 127) / 128, before = (f[12] & 31) * 128L + (f[14] & 63) * 4096L;
    f[15] = uint8_t(std::clamp(recs - before, 0L, 128L));
    for (int i = 0; i < 16; i++) f[16 + i] = i < (f[15] + 7) / 8 ? 2 : 0;
}

int CpmCore::readRec(uint16_t fcb, long r)
{
    FILE* f = file(driveOf(fcb), fcb);
    if (!f) return 1;
    uint8_t b[128];
    if (fseek(f, r * 128, SEEK_SET) != 0) return 1;
    size_t n = fread(b, 1, 128, f);
    if (!n) return 1;
    std::memset(b + n, 0x1a, 128 - n);
    for (int i = 0; i < 128; i++) m_s.ram[uint16_t(m_s.dma + i)] = b[i];
    return 0;
}

int CpmCore::writeRec(uint16_t fcb, long r)
{
    FILE* f = file(driveOf(fcb), fcb);
    if (!f || r > 65535) return f ? 6 : 1;
    fseek(f, 0, SEEK_END);
    for (long end = ftell(f); end < r * 128; end++) fputc(0, f);
    uint8_t b[128];
    for (int i = 0; i < 128; i++) b[i] = m_s.ram[uint16_t(m_s.dma + i)];
    if (fseek(f, r * 128, SEEK_SET) != 0 || fwrite(b, 1, 128, f) != 128) return 2;   // the disk is full
    fflush(f);
    return 0;
}

/** Search for first / next: a directory entry for each 32 KB of a file when the FCB asks for all extents */
int CpmCore::search(bool first)
{
    uint16_t fcb = uint16_t(m_cpu.d << 8 | m_cpu.e);
    if (first) {
        int d = driveOf(fcb);
        m_found.clear(); m_foundAt = 0; m_foundExt = 0;
        uint8_t* f = m_s.ram + fcb;
        bool every = f[0] == '?';
        m_foundAll = every || f[12] == '?';
        for (auto& e : dir(d)) if (every || match(f + 1, e.name)) m_found.push_back(e);
        if (d >= 0 && d < 2) m_light[d] = 8;
    }
    if (m_foundAt >= m_found.size()) return 0xff;
    const Entry& e = m_found[m_foundAt];
    long recs = (e.size + 127) / 128, left = recs - m_foundExt * 256;
    uint8_t d[128];
    std::memset(d, 0xe5, sizeof d);
    std::memset(d, 0, 32);
    std::memcpy(d + 1, e.name.data(), 11);
    long in = std::min(left, 256L), ex = m_foundExt * 2 + (in > 128 ? 1 : 0);
    d[12] = uint8_t(ex & 31); d[14] = uint8_t(ex >> 5);
    d[15] = uint8_t(in > 128 ? in - 128 : in);
    for (int i = 0; i < (in + 31) / 32; i++) d[16 + i * 2] = uint8_t(i + 2);
    for (int i = 0; i < 128; i++) m_s.ram[uint16_t(m_s.dma + i)] = d[i];
    if (m_foundAll && left > 256) m_foundExt++; else { m_foundAt++; m_foundExt = 0; }
    return 0;
}

// ---------------- the calls ----------------
bool CpmCore::bdos()
{
    uint16_t de = uint16_t(m_cpu.d << 8 | m_cpu.e);
    uint8_t* r = m_s.ram;
    // (an FCB at the very top of memory would run over the end)
    uint16_t fcb = uint16_t(std::min<int>(de, 0xffd0));
    uint8_t* f = r + fcb;
    switch (m_cpu.c) {
    case 0: warmBoot(); return true;
    case 1: { if (key() < 0) return false; int k = takeKey(); if (k >= 32 || k == 13 || k == 10 || k == 9 || k == 8) put(uint8_t(k)); ret(uint16_t(k)); return true; }
    case 2: put(m_cpu.e); ret(0); return true;
    case 3: ret(0x1a); return true;
    case 4: case 5: ret(0); return true;
    case 6:
        if (m_cpu.e == 0xff) ret(uint16_t(key() < 0 ? 0 : takeKey()));
        else if (m_cpu.e == 0xfe) ret(key() < 0 ? 0 : 0xff);
        else if (m_cpu.e == 0xfd) { if (key() < 0) return false; ret(uint16_t(takeKey())); }
        else { put(m_cpu.e); ret(0); }
        return true;
    case 7: ret(r[3]); return true;
    case 8: r[3] = m_cpu.e; ret(0); return true;
    case 9: for (int i = 0; i < 65536 && r[uint16_t(de + i)] != '$'; i++) put(r[uint16_t(de + i)]); ret(0); return true;
    case 10: {
        uint8_t line[256];
        int n = readLine(line, std::max<int>(1, r[de]));
        if (n == -2) { warmBoot(); return true; }
        if (n < 0) return false;
        r[uint16_t(de + 1)] = uint8_t(n);
        for (int i = 0; i < n; i++) r[uint16_t(de + 2 + i)] = line[i];
        ret(0);
        return true;
    }
    case 11: ret(key() < 0 ? 0 : 0xff); return true;
    case 12: ret(0x22); return true;
    case 13: m_s.dma = 0x80; r[4] &= 0xf0; ret(0); return true;
    case 14:
        if (m_cpu.e > 1 || m_folder[m_cpu.e].empty()) {
            if (m_cpu.e > 15) { ret(0xff); return true; }
            say(std::string("\r\nBdos Err On ") + char('A' + m_cpu.e) + ": Select"); warmBoot(); return true;
        }
        r[4] = uint8_t((r[4] & 0xf0) | m_cpu.e); ret(0); return true;
    case 15: {
        long size = 0; int d = driveOf(fcb);
        std::string path = find(d, f + 1, &size);
        if (path.empty()) { ret(0xff); return true; }
        // a pattern opens the first file it fits
        for (auto& e : dir(d)) if (match(f + 1, e.name)) { std::memcpy(f + 1, e.name.data(), 11); break; }
        FILE* h = file(d, fcb);
        if (!h) { ret(0xff); return true; }
        fseek(h, 0, SEEK_END); size = ftell(h);
        f[14] = 0; f[13] = 0;
        // an extent the file doesn't have can't be opened
        if ((f[12] & 31) && (size + 127) / 128 <= (f[12] & 31) * 128L) { ret(0xff); return true; }
        extent(f, size);
        ret(0);
        return true;
    }
    case 16: {
        if (FILE* h = file(driveOf(fcb), fcb)) { fflush(h); closeFile(char('A' + driveOf(fcb)) + fcbName(f + 1)); ret(0); } else ret(0xff);
        return true;
    }
    case 17: ret(uint16_t(search(true))); return true;
    case 18: ret(uint16_t(search(false))); return true;
    case 19: {
        int n = 0;
        for (auto& e : dir(driveOf(fcb))) if (match(f + 1, e.name)) { closeFile(char('A' + driveOf(fcb)) + e.name); if (remove(e.host.c_str()) == 0) n++; }
        ret(n ? 0 : 0xff);
        return true;
    }
    case 20: {
        long at = record(f);
        int e = readRec(fcb, at);
        if (!e) { if ((at & 127) == 0) { FILE* h = file(driveOf(fcb), fcb); fseek(h, 0, SEEK_END); extent(f, ftell(h)); } setRecord(f, at + 1); }
        ret(uint16_t(e));
        return true;
    }
    case 21: {
        long at = record(f);
        int e = writeRec(fcb, at);
        if (!e) { f[15] = uint8_t(std::max<int>(f[15], int(at & 127) + 1)); f[16] = 2; setRecord(f, at + 1); if (((at + 1) & 127) == 0) f[15] = 0; }
        ret(uint16_t(e));
        return true;
    }
    case 22: {
        FILE* h = file(driveOf(fcb), fcb, true);
        f[13] = f[14] = f[15] = 0; std::memset(f + 16, 0, 16);
        ret(h ? 0 : 0xff);
        return true;
    }
    case 23: {
        int d = driveOf(fcb);
        std::string from = find(d, f + 1), to = hostName(fcbName(f + 17));
        closeAll();
        ret(!from.empty() && !to.empty() && rename(from.c_str(), (m_folder[d] + "/" + to).c_str()) == 0 ? 0 : 0xff);
        return true;
    }
    case 24: ret(uint16_t((m_folder[0].empty() ? 0 : 1) | (m_folder[1].empty() ? 0 : 2))); return true;
    case 25: ret(r[4] & 15); return true;
    case 26: m_s.dma = de; ret(0); return true;
    case 27: ret(ALV); return true;
    case 28: case 30: ret(0); return true;
    case 29: ret(0); return true;
    case 31: ret(DPB); return true;
    case 32: if (m_cpu.e == 0xff) ret(r[4] >> 4); else { r[4] = uint8_t((r[4] & 15) | m_cpu.e << 4); ret(0); } return true;
    case 33: case 34: case 40: {
        long at = f[33] | f[34] << 8;
        if (f[35]) { ret(6); return true; }
        setRecord(f, at);
        int e = m_cpu.c == 33 ? readRec(fcb, at) : writeRec(fcb, at);
        if (!e) { FILE* h = file(driveOf(fcb), fcb); fseek(h, 0, SEEK_END); extent(f, ftell(h)); }
        ret(uint16_t(e));
        return true;
    }
    case 35: {
        long size = 0;
        if (FILE* h = file(driveOf(fcb), fcb)) { fseek(h, 0, SEEK_END); size = ftell(h); }
        else { f[33] = f[34] = f[35] = 0; ret(0xff); return true; }
        long n = (size + 127) / 128;
        f[33] = n & 255; f[34] = n >> 8 & 255; f[35] = uint8_t(n >> 16); ret(0);
        return true;
    }
    case 36: { long n = record(f); f[33] = n & 255; f[34] = n >> 8 & 255; f[35] = uint8_t(n >> 16); ret(0); return true; }
    case 37: ret(0); return true;
    case 105: {      // CP/M 3's clock, which some programs try: days since 1978, hours and minutes in BCD
        time_t now = time(nullptr); tm t {}; localtime_r(&now, &t);
        auto bcd = [](int v) { return uint8_t(v / 10 << 4 | v % 10); };
        tm day = t; day.tm_hour = 12; day.tm_min = day.tm_sec = 0; day.tm_isdst = -1;
        long days = long((mktime(&day) - 252504000) / 86400) + 1;
        r[de] = days & 255; r[uint16_t(de + 1)] = days >> 8 & 255; r[uint16_t(de + 2)] = bcd(t.tm_hour); r[uint16_t(de + 3)] = bcd(t.tm_min);
        ret(bcd(t.tm_sec));
        return true;
    }
    default: ret(0); return true;
    }
}

bool CpmCore::bios(int fn)
{
    auto a = [&](uint8_t v) { m_cpu.a = v; };
    auto hl = [&](uint16_t v) { m_cpu.h = v >> 8; m_cpu.l = v & 255; };
    switch (fn) {
    case 0: case 1: warmBoot(); break;
    case 2: a(key() < 0 ? 0 : 0xff); break;
    case 3: if (key() < 0) return false; a(uint8_t(takeKey())); break;
    case 4: put(m_cpu.c); break;
    case 7: a(0x1a); break;
    case 9: hl(m_cpu.c < 2 && !m_folder[m_cpu.c].empty() ? uint16_t(DPH + 16 * m_cpu.c) : 0); break;
    case 12: m_s.dma = uint16_t(m_cpu.b << 8 | m_cpu.c); break;
    case 13: case 14: a(1); break;                       // there are no tracks and sectors to read
    case 15: a(0xff); break;
    case 16: hl(uint16_t(m_cpu.b << 8 | m_cpu.c)); break;
    default: break;
    }
    return true;
}

// ---------------- the prompt ----------------
void CpmCore::say(const std::string& s) { for (char c : s) put(uint8_t(c)); }

void CpmCore::prompt()
{
    // on a line of its own: after a command that said nothing, the cursor is back under what was typed
    bool used = m_s.cx != 0;
    for (int c = 0; c < 80; c++) used |= m_s.screen[m_s.cy][c] != ' ';
    if (used) say("\r\n");
    say(std::string(1, char('A' + (m_s.ram[4] & 15))) + ">");
}

static std::string upper(std::string s) { for (char& c : s) c = char(toupper((unsigned char)c)); return s; }
static std::string trim(const std::string& s) { size_t a = s.find_first_not_of(" \t"), b = s.find_last_not_of(" \t"); return a == std::string::npos ? "" : s.substr(a, b - a + 1); }

/** "B:NAME.TXT" or "*.COM" into an FCB's first 12 bytes */
static void toFcb(const std::string& w0, uint8_t* f)
{
    std::string w = w0;
    std::memset(f, 0, 16); std::memset(f + 1, ' ', 11);
    if (w.size() > 1 && w[1] == ':') { f[0] = uint8_t(w[0] - '@'); w = w.substr(2); }
    int i = 0, end = 8;
    for (char c : w) {
        if (c == '.' && end == 8) { i = 8; end = 11; continue; }
        if (c == '*') { while (i < end) f[1 + i++] = '?'; continue; }
        if (strchr("<>,;:=[]", c)) break;
        if (i < end) f[1 + i++] = uint8_t(c);
    }
}

bool CpmCore::program(int drive, const std::string& name, const std::string& tail)
{
    std::string path = find(drive, reinterpret_cast<const uint8_t*>(name.data()));
    if (path.empty()) return false;
    FILE* f = fopen(path.c_str(), "rb");
    if (!f) return false;
    uint8_t* r = m_s.ram;
    std::vector<uint8_t> b(0xf800 - 0x100 + 1);
    size_t n = fread(b.data(), 1, b.size(), f);
    fclose(f);
    if (n == b.size()) { say("\r\nBad load"); return true; }
    lowMemory();
    std::memcpy(r + 0x100, b.data(), n);
    // the first two words are file names, the rest of the line is at 80
    std::string w[2];
    size_t at = 0;
    for (auto& s : w) {
        while (at < tail.size() && strchr(" \t,=", tail[at])) at++;
        while (at < tail.size() && !strchr(" \t,=", tail[at])) s += tail[at++];
    }
    toFcb(w[0], r + 0x5c); toFcb(w[1], r + 0x6c); std::memset(r + 0x7c, 0, 4);
    std::memset(r + 0x80, 0, 128);
    std::string t = tail.empty() ? "" : " " + tail;
    if (t.size() > 126) t.resize(126);
    r[0x80] = uint8_t(t.size());
    std::memcpy(r + 0x81, t.data(), t.size());
    say("\r\n");
    z80_init(&m_cpu);
    m_cpu.read_byte = rd; m_cpu.write_byte = wr; m_cpu.port_in = in; m_cpu.port_out = out; m_cpu.userdata = this;
    m_cpu.pc = 0x100;
    m_cpu.sp = 0xf7fe;                   // the return address there is 0: a plain RET ends the program
    r[0xf7fe] = r[0xf7ff] = 0;
    m_cpu.c = r[4];
    m_s.dma = 0x80;
    m_s.mode = 1;
    if (!m_s.terminal) m_s.vt52 = m_s.known = 0;
    if (drive >= 0 && drive < 2) m_light[drive] = 20;
    return true;
}

void CpmCore::command(std::string line)
{
    line = trim(upper(line));
    if (line.empty() || line[0] == ';') { prompt(); return; }
    size_t sp = line.find_first_of(" \t");
    std::string cmd = line.substr(0, sp), tail = sp == std::string::npos ? "" : trim(line.substr(sp));
    int cur = m_s.ram[4] & 15;
    if (cmd.size() == 2 && cmd[1] == ':') {
        int d = cmd[0] - 'A';
        if (d < 0 || d > 1 || m_folder[d].empty()) say("\r\nThere is no drive " + cmd); else m_s.ram[4] = uint8_t(d);
        prompt(); return;
    }
    uint8_t f[36] = {};
    toFcb(tail, f);
    int d = f[0] ? f[0] - 1 : cur;
    if (cmd == "DIR" || cmd == "LS") {
        if (tail.empty()) std::memset(f + 1, '?', 11);
        int n = 0;
        for (auto& e : dir(d)) if (match(f + 1, e.name)) {
            say(n % 4 ? " : " : std::string("\r\n") + char('A' + d) + ": ");
            say(e.name.substr(0, 8) + " " + e.name.substr(8));
            n++;
        }
        if (!n) say("\r\nNo file");
    } else if (cmd == "ERA") {
        int n = 0;
        for (auto& e : dir(d)) if (!tail.empty() && match(f + 1, e.name) && remove(e.host.c_str()) == 0) n++;
        if (!n) say("\r\nNo file");
    } else if (cmd == "REN") {
        size_t eq = tail.find('=');
        uint8_t g[36] = {};
        if (eq != std::string::npos) toFcb(trim(tail.substr(eq + 1)), g);
        std::string from = eq == std::string::npos ? "" : find(d, g + 1), to = hostName(fcbName(f + 1));
        if (from.empty()) say("\r\nNo file");
        else if (!find(d, f + 1).empty()) say("\r\nFile exists");
        else rename(from.c_str(), (m_folder[d] + "/" + to).c_str());
    } else if (cmd == "TYPE") {
        std::string p = tail.empty() ? "" : find(d, f + 1);
        FILE* h = p.empty() ? nullptr : fopen(p.c_str(), "rb");
        if (!h) say("\r\nNo file");
        else {
            m_text.assign(1 << 20, 0);
            m_text.resize(fread(m_text.data(), 1, m_text.size(), h));
            fclose(h);
            m_textAt = 0;
            say("\r\n");
            typeMore();
            return;
        }
    } else if (cmd == "SAVE") {
        size_t s = tail.find(' ');
        int pages = atoi(tail.c_str());
        if (s != std::string::npos) toFcb(trim(tail.substr(s)), f);
        d = f[0] ? f[0] - 1 : cur;
        FILE* h = s == std::string::npos || pages < 0 || pages > 246 || d > 1 || m_folder[d].empty() ? nullptr : fopen((m_folder[d] + "/" + hostName(fcbName(f + 1))).c_str(), "wb");
        if (!h) say("\r\n?"); else { fwrite(m_s.ram + 0x100, 256, size_t(pages), h); fclose(h); }
    } else if (cmd == "USER") {
        // one user area is all there is
    } else if (cmd == "CLS") {
        clear(0, 0, 23, 79); m_s.cx = m_s.cy = 0;
    } else {
        uint8_t g[16];
        toFcb(cmd, g);
        std::string n(reinterpret_cast<char*>(g + 1), 8);
        bool other = g[9] != ' ' && std::memcmp(g + 9, "COM", 3) != 0;
        std::vector<int> drives;
        if (g[0]) drives = { g[0] - 1 }; else drives = { cur, 0, 1 };
        if (!other && n.find('?') == std::string::npos) for (int i : drives) {
            if (program(i, n + "COM", tail)) { if (m_s.mode == 0) prompt(); return; }
            // NAME.SUB: its lines are typed one after the other, $1 $2 ... are the words after its name
            std::string p = find(i, reinterpret_cast<const uint8_t*>((n + "SUB").data()));
            if (p.empty()) continue;
            std::vector<std::string> a = { n };
            for (size_t k = 0; k < tail.size();) { size_t e = tail.find(' ', k); if (e == std::string::npos) e = tail.size(); if (e > k) a.push_back(tail.substr(k, e - k)); k = e + 1; }
            if (FILE* h = fopen(p.c_str(), "rb")) {
                std::vector<std::string> lines;
                char b[256];
                while (fgets(b, sizeof b, h) && lines.size() < 1000) {
                    std::string s, t = b;
                    t = t.substr(0, t.find_first_of("\r\n\x1a"));
                    for (size_t k = 0; k < t.size(); k++) {
                        if (t[k] == '$' && k + 1 < t.size() && isdigit((unsigned char)t[k + 1])) { size_t v = size_t(t[++k] - '0'); if (v < a.size()) s += a[v]; }
                        else if (t[k] == '$' && k + 1 < t.size() && t[k + 1] == '$') { s += '$'; k++; }
                        else s += t[k];
                    }
                    lines.push_back(s);
                }
                fclose(h);
                m_batch.insert(m_batch.begin(), lines.begin(), lines.end());
            }
            prompt();
            return;
        }
        say("\r\n" + cmd + "?");
    }
    prompt();
}

/** a screenful of TYPE's text; a key shows the next, ^C ends it */
void CpmCore::typeMore()
{
    int rows = 0;
    while (m_textAt < m_text.size() && m_text[m_textAt] != 0x1a && rows < 22) {
        uint8_t c = m_text[m_textAt++] & 0x7f;
        int x = m_s.cx;
        if (c == 10 && m_s.cx) put(13);
        put(c);
        if (c == 10 || (c >= 32 && x >= 80)) rows++;
    }
    if (m_textAt < m_text.size() && m_text[m_textAt] != 0x1a) { if (m_s.cx) say("\r\n"); say("-- a key for more --"); m_s.mode = 2; }
    else { m_text.clear(); m_s.mode = 0; prompt(); }
}

void CpmCore::ccp()
{
    if (m_s.mode == 2) {
        if (key() < 0) return;
        int k = takeKey();
        say("\r                    \r");
        if (k == 3) { m_text.clear(); m_s.mode = 0; prompt(); } else typeMore();
        return;
    }
    if (!m_batch.empty()) {
        std::string l = m_batch.front(); m_batch.pop_front();
        say(l); command(l);
        return;
    }
    // what SUBMIT.COM leaves behind: a file of lines, the next one last
    uint8_t sub[12]; toFcb("$$$.SUB", sub);
    std::string p = m_folder[0].empty() ? "" : find(0, sub + 1);
    if (!p.empty()) {
        std::string l;
        long left = 0;
        if (FILE* h = fopen(p.c_str(), "r+b")) {
            fseek(h, 0, SEEK_END); left = ftell(h) / 128 - 1;
            uint8_t b[128] = {};
            if (left >= 0) { fseek(h, left * 128, SEEK_SET); if (fread(b, 1, 128, h) == 128) l.assign(reinterpret_cast<char*>(b + 1), std::min<size_t>(b[0], 126)); }
            fflush(h);
            if (left > 0 && ftruncate(fileno(h), left * 128) != 0) left = 0;
            fclose(h);
        }
        if (left <= 0) remove(p.c_str());
        say(l); command(l);
        return;
    }
    uint8_t line[256];
    int n = readLine(line, 126);
    if (n == -2) { say("\r\n"); prompt(); } else if (n >= 0) command(std::string(reinterpret_cast<char*>(line), size_t(n)));
}

// ---------------- running ----------------
void CpmCore::runFrame()
{
    for (int& l : m_light) if (l) l--;
    m_audioDue += 44100 / 60;
    m_s.waiting = 0;
    if (m_s.mode != 1) { ccp(); if (m_s.mode != 1) m_s.waiting = 1; }
    if (m_s.mode == 1) {
        m_s.due += m_s.clock * 100000.0 / 60;
        while (m_s.due > 0 && m_s.mode == 1) {
            uint16_t pc = m_cpu.pc;
            if (pc >= 0xf800 && (pc == BDOS || (pc >= BIOSCODE && pc < BIOSCODE + 17))) {
                bool done = pc == BDOS ? bdos() : bios(pc - BIOSCODE);
                if (!done) { m_s.waiting = 1; m_s.due = 0; break; }
                if (m_s.mode != 1) break;
                if (pc == m_cpu.pc) {
                    m_cpu.pc = uint16_t(m_s.ram[m_cpu.sp] | m_s.ram[uint16_t(m_cpu.sp + 1)] << 8);
                    m_cpu.sp += 2;
                }
                m_s.due -= 150;
                continue;
            }
            // (a jump to 0 is the BIOS's warm boot by way of the jump there, which a debugger may have changed)
            unsigned long c = m_cpu.cyc;
            z80_step(&m_cpu);
            m_s.due -= double(m_cpu.cyc - c);
            if (m_cpu.halted) { warmBoot(); break; }     // nothing would ever wake it
        }
        if (m_s.mode != 1) m_s.due = 0;
    }
    render();
}

void CpmCore::setOption(int id, int value)
{
    if (id == 0) { m_s.terminal = value; m_s.vt52 = value == 1; m_s.known = value != 0; }
    if (id == 1) m_s.clock = std::clamp(value, 10, 2000);
}

bool CpmCore::mediaInsert(int drive, const std::string& path, std::string& error)
{
    if (drive == 9) {
        m_batch.clear(); m_text.clear();
        m_s.nkeys = 0;
        // a game's start on a clean screen
        clear(0, 0, 23, 79);
        m_s.cx = m_s.cy = m_s.top = m_s.cur = m_s.esc = 0; m_s.bottom = 23; m_s.cursorOn = 1;
        warmBoot();
        m_batch.push_back(path);
        return true;
    }
    struct stat st;
    if (drive < 0 || drive > 1) { error = "No such drive"; return false; }
    if (stat(path.c_str(), &st) != 0 || !S_ISDIR(st.st_mode)) { error = "Can't open " + path; return false; }
    closeAll();
    m_folder[drive] = path;
    return true;
}

void CpmCore::mediaEject(int drive)
{
    if (drive < 0 || drive > 1) return;
    closeAll();
    m_folder[drive].clear();
}

// ---------------- the terminal ----------------
void CpmCore::clear(int r0, int c0, int r1, int c1)
{
    for (int r = r0; r <= r1; r++)
        for (int c = (r == r0 ? c0 : 0); c <= (r == r1 ? c1 : 79); c++) { m_s.screen[r][c] = ' '; m_s.attr[r][c] = 0; }
}

void CpmCore::scroll(int t, int dir)
{
    int b = m_s.bottom;
    if (t > b) return;
    if (dir > 0) {
        std::memmove(m_s.screen[t], m_s.screen[t + 1], size_t(b - t) * 80);
        std::memmove(m_s.attr[t], m_s.attr[t + 1], size_t(b - t) * 160);
        clear(b, 0, b, 79);
    } else {
        std::memmove(m_s.screen[t + 1], m_s.screen[t], size_t(b - t) * 80);
        std::memmove(m_s.attr[t + 1], m_s.attr[t], size_t(b - t) * 160);
        clear(t, 0, t, 79);
    }
}

void CpmCore::lf() { if (m_s.cy == m_s.bottom) scroll(m_s.top, 1); else if (m_s.cy < 23) m_s.cy++; }

void CpmCore::csi(uint8_t f)
{
    auto P = [&](int i, int def) { int v = i < m_s.npar ? m_s.par[i] : 0; return v ? v : def; };
    int n = P(0, 1), x = std::min(m_s.cx, 79), y = m_s.cy;
    if (m_s.priv) { if (P(0, 0) == 25 && (f == 'h' || f == 'l')) m_s.cursorOn = f == 'h'; return; }
    switch (f) {
    case 'H': case 'f': m_s.cy = std::clamp(P(0, 1) - 1, 0, 23); m_s.cx = std::clamp(P(1, 1) - 1, 0, 79); break;
    case 'A': m_s.cy = std::max(y - n, 0); break;
    case 'B': m_s.cy = std::min(y + n, 23); break;
    case 'C': m_s.cx = std::min(x + n, 79); break;
    case 'D': m_s.cx = std::max(x - n, 0); break;
    case 'J': { int m = P(0, 0); if (m == 0) clear(y, x, 23, 79); else if (m == 1) clear(0, 0, y, x); else clear(0, 0, 23, 79); break; }
    case 'K': { int m = P(0, 0); clear(y, m == 0 ? x : 0, y, m == 1 ? x : 79); break; }
    case 'm':
        for (int i = 0; i < std::max(m_s.npar, 1); i++) {
            int v = P(i, 0), on = v == 1 ? 2 : v == 2 ? 8 : v == 4 ? 4 : v == 5 ? 16 : v == 7 ? 1 : 0;
            if (v == 0) m_s.cur = 0; else if (on) m_s.cur |= on;
            else if (v == 22) m_s.cur &= ~10; else if (v == 24) m_s.cur &= ~4; else if (v == 25) m_s.cur &= ~16; else if (v == 27) m_s.cur &= ~1;
        }
        break;
    case 'r':
        m_s.top = std::clamp(P(0, 1) - 1, 0, 23); m_s.bottom = std::clamp(P(1, 24) - 1, 0, 23);
        if (m_s.bottom <= m_s.top) { m_s.top = 0; m_s.bottom = 23; }
        m_s.cx = m_s.cy = 0;
        break;
    case 'L': case 'M': for (int i = 0; i < std::min(n, 24); i++) scroll(y, f == 'L' ? -1 : 1); break;
    case 'P': case '@': {
        n = std::min(n, 80 - x);
        int from = f == 'P' ? x + n : x, to = f == 'P' ? x : x + n;
        std::memmove(&m_s.screen[y][to], &m_s.screen[y][from], size_t(80 - x - n));
        std::memmove(&m_s.attr[y][to], &m_s.attr[y][from], size_t(80 - x - n) * 2);
        if (f == 'P') clear(y, 80 - n, y, 79); else clear(y, x, y, x + n - 1);
        break;
    }
    case 's': m_s.saveX = m_s.cx; m_s.saveY = m_s.cy; break;
    case 'u': m_s.cx = m_s.saveX; m_s.cy = m_s.saveY; break;
    case 'n': if (P(0, 0) == 6) { char b[40]; snprintf(b, sizeof b, "\x1b[%d;%dR", y + 1, x + 1); for (char* q = b; *q; q++) keyEvent(*q, true); } break;
    default: break;
    }
}

void CpmCore::put(uint8_t c)
{
    c &= 0x7f;
    auto home = [&] { clear(0, 0, 23, 79); m_s.cx = m_s.cy = 0; };
    int x = std::min(m_s.cx, 79);
    switch (m_s.esc) {
    case 1:
        m_s.esc = 0;
        // which terminal it was set up for shows in the first codes that only one of them has
        if (!m_s.known) {
            if (strchr("AHIJKjklpqx", c)) m_s.vt52 = m_s.known = 1;
            else if (strchr("=T*[", c)) m_s.known = 1;
            else if (c == 'Y') { m_s.esc = 11; return; }             // a VT52's cursor, or "clear to the end"
        }
        if (m_s.vt52) switch (c) {
            case 'Y': m_s.esc = 2; return;
            case 'A': if (m_s.cy > 0) m_s.cy--; return;
            case 'B': if (m_s.cy < 23) m_s.cy++; return;
            case 'C': m_s.cx = std::min(x + 1, 79); return;
            case 'D': m_s.cx = std::max(x - 1, 0); return;
            case 'E': home(); return;
            case 'H': m_s.cx = m_s.cy = 0; return;
            case 'I': if (m_s.cy == 0) scroll(0, -1); else m_s.cy--; return;
            case 'J': clear(m_s.cy, x, 23, 79); return;
            case 'K': clear(m_s.cy, x, m_s.cy, 79); return;
            case 'L': scroll(m_s.cy, -1); return;
            case 'M': scroll(m_s.cy, 1); return;
            case 'j': m_s.saveX = m_s.cx; m_s.saveY = m_s.cy; return;
            case 'k': m_s.cx = m_s.saveX; m_s.cy = m_s.saveY; return;
            case 'l': clear(m_s.cy, 0, m_s.cy, 79); return;
            case 'p': m_s.cur |= 1; return;
            case 'q': m_s.cur &= ~1; return;
            case 'x': case 'y': m_s.esc = c == 'x' ? 8 : 9; return;     // H19 modes: 5 is the cursor
            default: break;
        }
        switch (c) {
        case '[': m_s.esc = 4; m_s.npar = 0; m_s.priv = 0; std::memset(m_s.par, 0, sizeof m_s.par); return;
        case '=': m_s.esc = 2; return;
        case '*': case '+': case ':': case ';': home(); return;
        case 'T': case 't': clear(m_s.cy, x, m_s.cy, 79); return;
        case 'Y': case 'y': clear(m_s.cy, x, 23, 79); return;
        case 'E': scroll(m_s.cy, -1); return;
        case 'R': scroll(m_s.cy, 1); return;
        case 'Q': case 'W': m_s.npar = 1; m_s.par[0] = 1; m_s.priv = 0; csi(c == 'Q' ? '@' : 'P'); return;
        case ')': m_s.cur |= 8; return;                              // TeleVideo: half intensity
        case '(': m_s.cur &= ~8; return;
        case 'G': m_s.esc = 5; return;                               // TeleVideo attributes
        case 'B': m_s.esc = 6; return;                               // Kaypro attributes on
        case 'C': m_s.esc = 7; return;                               // and off
        case '.': m_s.esc = 10; return;                              // the cursor's shape
        case '7': m_s.saveX = m_s.cx; m_s.saveY = m_s.cy; return;
        case '8': m_s.cx = m_s.saveX; m_s.cy = m_s.saveY; return;
        case 'M': if (m_s.cy == m_s.top) scroll(m_s.top, -1); else if (m_s.cy > 0) m_s.cy--; return;
        case 'D': lf(); return;
        case 'c': home(); m_s.top = 0; m_s.bottom = 23; m_s.cur = 0; m_s.cursorOn = 1; return;
        default: return;
        }
    case 2: m_s.escRow = c - 32; m_s.esc = 3; return;
    case 3: m_s.esc = 0; m_s.cy = std::clamp(m_s.escRow, 0, 23); m_s.cx = std::clamp(c - 32, 0, 79); return;
    case 4:
        if (c >= '0' && c <= '9') { if (!m_s.npar) m_s.npar = 1; int& p = m_s.par[m_s.npar - 1]; p = std::min(p * 10 + c - '0', 999); return; }
        if (c == ';') { if (!m_s.npar) m_s.npar = 1; if (m_s.npar < 8) m_s.par[m_s.npar++] = 0; return; }
        if (c == '?') { m_s.priv = 1; return; }
        if (c >= 0x20) { m_s.esc = 0; csi(c); return; }
        break;
    case 5: { m_s.esc = 0; int v = c - '0'; m_s.cur = v < 0 || v > 15 ? 0 : (v & 2 ? 16 : 0) | (v & 4 ? 1 : 0) | (v & 8 ? 4 : 0); return; }
    case 6: case 7: {
        bool on = m_s.esc == 6;
        m_s.esc = 0;
        static const int bit[4] = { 1, 8, 16, 4 };                  // reverse, dim, blinking, underlined
        if (c >= '0' && c <= '3') { if (on) m_s.cur |= bit[c - '0']; else m_s.cur &= ~bit[c - '0']; }
        else if (c == '4') m_s.cursorOn = on;
        else if (c == '6') { if (on) { m_s.saveX = m_s.cx; m_s.saveY = m_s.cy; } else { m_s.cx = m_s.saveX; m_s.cy = m_s.saveY; } }
        return;
    }
    case 8: case 9: if (c == '5') m_s.cursorOn = m_s.esc == 9; m_s.esc = 0; return;
    case 11:
        if (c >= 32 && c < 56) { m_s.vt52 = m_s.known = 1; m_s.escRow = c - 32; m_s.esc = 3; return; }
        clear(m_s.cy, x, 23, 79);
        m_s.esc = 0;
        break;
    case 10: m_s.cursorOn = c != '0'; m_s.esc = 0; return;
    default: break;
    }
    switch (c) {
    case 0: case 0x7f: return;
    case 0x07: m_s.bell = 44100 / 12; m_s.bells++; return;
    case 0x08: if (m_s.cx > 0) m_s.cx = x - 1; return;
    case 0x09: m_s.cx = std::min(79, (x + 8) & ~7); return;
    case 0x0a: lf(); return;
    case 0x0b: if (m_s.cy > 0) m_s.cy--; return;
    case 0x0c: if (m_s.vt52) home(); else m_s.cx = std::min(x + 1, 79); return;
    case 0x0d: m_s.cx = 0; return;
    case 0x17: if (!m_s.vt52) clear(m_s.cy, x, 23, 79); return;
    case 0x18: if (!m_s.vt52) clear(m_s.cy, x, m_s.cy, 79); return;
    case 0x1a: if (!m_s.vt52) home(); return;
    case 0x1b: m_s.esc = 1; return;
    case 0x1e: m_s.cx = m_s.cy = 0; return;
    default: break;
    }
    if (c < 0x20) return;
    if (m_s.cx > 79) { m_s.cx = 0; lf(); }
    m_s.attr[m_s.cy][m_s.cx] = uint16_t(m_s.cur);
    m_s.screen[m_s.cy][m_s.cx++] = c;
}

void CpmCore::render()
{
    for (int r = 0; r < 24; r++) for (int c = 0; c < 80; c++) m_out[size_t(r * 80 + c)] = m_s.screen[r][c] | uint32_t(m_s.attr[r][c]) << 8;
    uint32_t* s = &m_out[24 * 80];
    s[0] = uint32_t(std::min(m_s.cx, 79)); s[1] = uint32_t(m_s.cy); s[2] = uint32_t(m_s.cursorOn);
    s[3] = m_light[0] > 0; s[4] = m_light[1] > 0; s[5] = m_s.bells; s[6] = m_s.mode == 1; s[7] = m_s.waiting;
}

size_t CpmCore::readAudio(int16_t* out, size_t max)
{
    size_t n = std::min<size_t>(max, m_audioDue);
    m_audioDue -= uint32_t(n);
    for (size_t i = 0; i < n; i++) {
        if (m_s.bell > 0) { m_s.bell--; m_phase = (m_phase + 1) % 50; out[i] = int16_t((m_phase < 25 ? 3600 : -3600) * std::min(m_s.bell, 400) / 400); }
        else out[i] = 0;
    }
    return n;
}

// ---------------- save states (the files themselves aren't in them) ----------------
bool CpmCore::saveState(std::vector<uint8_t>& out)
{
    for (auto& f : m_files) fflush(f.second);
    uint32_t head[3] = { STATE_MAGIC, uint32_t(sizeof m_s), uint32_t(sizeof m_cpu) };
    out.resize(sizeof head + sizeof m_s + sizeof m_cpu);
    std::memcpy(out.data(), head, sizeof head);
    std::memcpy(out.data() + sizeof head, &m_s, sizeof m_s);
    std::memcpy(out.data() + sizeof head + sizeof m_s, &m_cpu, sizeof m_cpu);
    return true;
}

bool CpmCore::loadState(const std::vector<uint8_t>& in)
{
    uint32_t head[3];
    if (in.size() != sizeof head + sizeof m_s + sizeof m_cpu) return false;
    std::memcpy(head, in.data(), sizeof head);
    if (head[0] != STATE_MAGIC || head[1] != sizeof m_s || head[2] != sizeof m_cpu) return false;
    closeAll();
    std::memcpy(&m_s, in.data() + sizeof head, sizeof m_s);
    std::memcpy(&m_cpu, in.data() + sizeof head + sizeof m_s, sizeof m_cpu);
    m_cpu.read_byte = rd; m_cpu.write_byte = wr; m_cpu.port_in = CpmCore::in; m_cpu.port_out = CpmCore::out; m_cpu.userdata = this;
    // nothing out of range from a damaged file
    m_s.cx = std::clamp(m_s.cx, 0, 80); m_s.cy = std::clamp(m_s.cy, 0, 23); m_s.top = std::clamp(m_s.top, 0, 23); m_s.bottom = std::clamp(m_s.bottom, m_s.top, 23);
    m_s.nkeys = std::clamp(m_s.nkeys, 0, 250); m_s.lineLen = std::clamp(m_s.lineLen, 0, 255); m_s.npar = std::clamp(m_s.npar, 0, 8); m_s.escRow = std::clamp(m_s.escRow, -32, 95);
    m_s.saveX = std::clamp(m_s.saveX, 0, 79); m_s.saveY = std::clamp(m_s.saveY, 0, 23); m_s.clock = std::clamp(m_s.clock, 10, 2000);
    m_batch.clear(); m_text.clear(); if (m_s.mode == 2) m_s.mode = 0;
    render();
    return true;
}
