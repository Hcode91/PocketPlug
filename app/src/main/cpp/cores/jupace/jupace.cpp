// PocketPlug - Cantab Jupiter Ace. See jupace.h.
// SPDX-License-Identifier: BSD-3-Clause
#include "jupace.h"

namespace {
uint8_t busR(void* c, uint16_t a) { return static_cast<JupiterAceCore*>(c)->read(a); }
void busW(void* c, uint16_t a, uint8_t d) { static_cast<JupiterAceCore*>(c)->write(a, d); }
uint8_t ioR(z80* z, uint8_t p) { return static_cast<JupiterAceCore*>(z->userdata)->in(p); }
void ioW(z80* z, uint8_t p, uint8_t d) { static_cast<JupiterAceCore*>(z->userdata)->out(p, d); }

const char* const ROWS[8] = { "  zxc", "asdfg", "qwert", "12345", "09876", "poiuy", "\rlkjh", " mnbv" };
const char* const SYMBOLS[8] = { "  :\x60?", "~|\\{}", "  \x7f<>", "!@#$%", "_)('&", "\";\x7f][", "\r=+-^", "\x7f.,*/" };
struct Usage { uint32_t crc; const char* text; };
const Usage USAGE[] = {
#include "usage.inc"
};
// left, right, up, down, fire where the notes name them
const struct { const char* file; const char* keys; } PADS[] = {
    { "gr", "zx  m" }, { "breakout", "al   " }, { "graphics", "58az " }, { "duckshoot", "58  \r" }, { "turbo", "56   " }, { "jumpman", "zxnms" }, { "zapem", "67  9" }, { "tetris", "jlik " }, { "moonbuggy", "ipoaq" },
};
uint32_t crc32(const std::vector<uint8_t>& d)
{
    uint32_t c = ~0u;
    for (uint8_t b : d) { c ^= b; for (int i = 0; i < 8; i++) c = c >> 1 ^ (c & 1 ? 0xedb88320u : 0); }
    return ~c;
}
constexpr uint32_t us(double v) { return uint32_t(v * 10); }
}

JupiterAceCore::JupiterAceCore() : HomeCore("ACE1"), m_frame(W * H, 0xff000000) { m_hold = 5; m_mods[0] = 3; }
void JupiterAceCore::loaded() { m_cpu.read_byte = busR; m_cpu.write_byte = busW; m_cpu.port_in = ioR; m_cpu.port_out = ioW; m_cpu.userdata = this; }

bool JupiterAceCore::load(const std::vector<RomFile>& roms, std::string& error)
{
    int got = 0;
    for (auto& r : roms) {
        if (r.data.size() != 0x1000) continue;
        if (r.name == "rom-a.z1") { std::copy(r.data.begin(), r.data.end(), m_rom); got |= 1; }
        if (r.name == "rom-b.z2") { std::copy(r.data.begin(), r.data.end(), m_rom + 0x1000); got |= 2; }
    }
    if (got != 3) { error = std::string("Missing ") + (got & 1 ? "rom-b.z2" : "rom-a.z1") + " (from jupace.zip)"; return false; }
    reset();
    return true;
}

void JupiterAceCore::reset() { fresh(); m_s = State(); m_ay.reset(); z80_init(&m_cpu); loaded(); }

void JupiterAceCore::keyEvent(int code, bool down)
{
    if (code == 64) { key(0, down); key(56, down); return; }
    key(code, down);
}

uint8_t JupiterAceCore::read(uint16_t a) const
{
    if (a < 0x2000) return m_rom[a];
    if (a >= 0x8000) return 0xff;
    if (a < 0x3000) a &= 0xfbff; else if (a < 0x4000) a &= 0x33ff;
    return m_s.ram[a];
}
void JupiterAceCore::write(uint16_t a, uint8_t d)
{
    if (a < 0x2000 || a >= 0x8000) return;
    if (a < 0x3000) a &= 0xfbff; else if (a < 0x4000) a &= 0x33ff;
    m_s.ram[a] = d;
}

uint8_t JupiterAceCore::in(uint8_t p)
{
    if (!(p & 1)) {
        uint8_t pad[16] {};
        for (int i = 0; i < 5; i++) if (m_in >> i & 1) press((m_pad.empty() ? "5876 " : m_pad.c_str())[i], pad);
        if (m_in & 16 && m_pad.empty()) press('0', pad);
        uint8_t v = 0;
        for (int i = 0; i < 8; i++) if (!(m_cpu.port_hi >> i & 1)) v |= row(i) | pad[i];
        v = uint8_t(~v & 0xdf);
        if (!tapeLevel(m_cpu.cyc, CLOCK, 24)) v |= 0x20;
        audioTo(m_cpu.cyc); m_s.speaker = 0;
        return v;
    }
    if (p == 0x01) return uint8_t((m_in >> 2 & 3) | (m_in & 2 ? 4 : 0) | (m_in & 1 ? 8 : 0) | (m_in & 16 ? 32 : 0));
    if (p == 0xff) return m_ay.read();
    return 0xff;
}
void JupiterAceCore::out(uint8_t p, uint8_t d)
{
    if (!(p & 1)) {
        if ((d >> 3 & 1) != m_s.tape) { tapeOut(!(d >> 3 & 1), m_cpu.cyc, CLOCK); m_s.tape = d >> 3 & 1; }
        audioTo(m_cpu.cyc); m_s.speaker = 1;
    } else if (p == 0xfd) m_ay.address(d);
    else if (p == 0xff) { audioTo(m_cpu.cyc); m_ay.write(d); }
}

// ---- tapes ----
bool JupiterAceCore::fromTap(const std::vector<uint8_t>& d)
{
    if (d.size() < 30 || d[0] != 0x1a || d[1]) return false;
    TapeWave& t = m_tape[0]; t.clear();
    auto pair = [&](double a, double b) { t.add(us(a)); t.add(us(b)); };
    auto byte = [&](uint8_t v) { for (int i = 7; i >= 0; i--) if (v >> i & 1) pair(476, 499); else pair(227, 249); };
    std::string first, load, run; std::vector<uint8_t> head;
    for (size_t p = 0; p + 2 < d.size();) {
        size_t n = size_t(d[p] | d[p + 1] << 8); p += 2;
        if (!n || p + n > d.size()) break;
        bool h1 = n == 0x1a;
        t.silence(TapeWave::UNIT * 2);
        for (int i = h1 ? 4096 : 512; i; i--) pair(612, 612);
        pair(181, 249); byte(h1 ? 0 : 0xff);
        for (size_t i = 0; i < n; i++) byte(d[p + i]);
        pair(272, 1293); t.silence(TapeWave::UNIT / 2);
        if (h1) {
            head.assign(d.begin() + long(p), d.begin() + long(p + n));
            std::string name(head.begin() + 1, head.begin() + 11); while (!name.empty() && name.back() == ' ') name.pop_back();
            if (first.empty()) { first = name; load = head[0] ? "0 0 bload " + name + "\r\x01" : "load " + name + "\r\x01"; }
            else if (run.empty() && !head[0]) load += "load " + name + "\r\x01";
        } else if (!head.empty() && !head[0]) {
            // the words in this dictionary, last one first: each holds the address of the one before
            int org = head[13] | head[14] << 8, at = head[15] | head[16] << 8;
            std::string last;
            for (int i = 0; i < 400 && at - org >= 4 && at - org < int(n); i++) {
                int q = at - org, len = d[p + size_t(q)] & 63;
                if (q - 4 - len < 0 || !len) break;
                std::string w; for (int j = 0; j < len; j++) w += char(d[p + size_t(q - 4 - len + j)] & 127);
                if (last.empty()) last = w;
                for (const char* g : { "RUN", "GO", "G", "PLAY", "START", "GAME" }) if (w == g) run = w;
                at = d[p + size_t(q - 2)] | d[p + size_t(q - 1)] << 8;
            }
            if (run.empty()) for (auto& c : first) c = char(tolower(c));
            head.clear();
        }
        p += n;
    }
    for (auto& c : run) c = char(tolower(c));
    m_script = load + (run.empty() ? "vlist\r" : run + "\r"); m_pad.clear();
    for (auto& u : USAGE) if (u.crc == crc32(d)) m_script = u.text;
    for (auto& k : PADS) if (first == k.file) m_pad = k.keys;
    if (first == "gr" && m_script.find("acevaders") == std::string::npos) m_pad.clear();
    if (first == "graphics" && m_script.find("gr run") == std::string::npos) m_pad.clear();
    return true;
}

// a memory picture: 2000-7FFF packed, ED n x = x n times, ED 00 = the end
bool JupiterAceCore::fromAce(const std::vector<uint8_t>& d)
{
    std::vector<uint8_t> o;
    for (size_t p = 0; p < d.size() && o.size() <= 0x6001;) {
        if (d[p] != 0xed) { o.push_back(d[p++]); continue; }
        if (p + 1 < d.size() && !d[p + 1]) { if (o.size() < 0x2000) return false; o.resize(0x6000); m_picture = o; return true; }
        if (p + 2 >= d.size()) break;
        o.insert(o.end(), d[p + 1], d[p + 2]); p += 3;
    }
    return false;
}

bool JupiterAceCore::mediaInsert(int drive, const std::string& path, std::string& error)
{
    if (drive == 1) {
        m_tape[1].clear(); h.head[1].rewind();
        if (path.empty()) return true;
        auto d = TapeWave::file(path);
        return d.empty() || m_tape[1].fromWav(d, error);
    }
    if (drive != 0 && drive != 2) { error = "No such drive"; return false; }
    auto d = TapeWave::file(path);
    if (d.empty()) { error = "The file couldn't be read"; return false; }
    m_picture.clear(); m_pad.clear();
    if (TapeWave::isWav(d)) { if (!m_tape[0].fromWav(d, error)) return false; m_script = "load\r\x01"; }
    else if (!fromTap(d)) { m_tape[0].clear(); if (!fromAce(d)) { error = "Not a Jupiter Ace tape (.tap, .wav) or memory picture (.ace)"; return false; } }
    h.head[0].rewind(); h.deck = 0;
    if (drive == 0 && !m_quiet) start();
    return true;
}

void JupiterAceCore::start()
{
    reset(); h.head[0].rewind();
    if (!m_picture.empty()) {
        auto r = [&](int a) { return m_picture[size_t(a - 0x2000)]; };
        auto w = [&](int a) { return uint16_t(r(a) | r(a + 1) << 8); };
        for (int a = 0x2000; a < 0x8000; a++) write(uint16_t(a), r(a));
        if (w(0x2080) & 0x3fff) return;
        uint8_t f = r(0x2100);
        m_cpu.a = r(0x2101); m_cpu.sf = f >> 7; m_cpu.zf = f >> 6 & 1; m_cpu.yf = f >> 5 & 1; m_cpu.hf = f >> 4 & 1; m_cpu.xf = f >> 3 & 1; m_cpu.pf = f >> 2 & 1; m_cpu.nf = f >> 1 & 1; m_cpu.cf = f & 1;
        m_cpu.c = r(0x2104); m_cpu.b = r(0x2105); m_cpu.e = r(0x2108); m_cpu.d = r(0x2109); m_cpu.l = r(0x210c); m_cpu.h = r(0x210d);
        m_cpu.ix = w(0x2110); m_cpu.iy = w(0x2114); m_cpu.pc = w(0x211c);
        m_cpu.f_ = r(0x2120); m_cpu.a_ = r(0x2121); m_cpu.c_ = r(0x2124); m_cpu.b_ = r(0x2125); m_cpu.e_ = r(0x2128); m_cpu.d_ = r(0x2129); m_cpu.l_ = r(0x212c); m_cpu.h_ = r(0x212d);
        m_cpu.interrupt_mode = r(0x2130) & 3; m_cpu.iff1 = r(0x2134) & 1; m_cpu.iff2 = r(0x2138) & 1; m_cpu.i = r(0x213c); m_cpu.r = r(0x2140);
        m_cpu.sp = r(0x2119) < 0x80 || !w(0x2080) ? w(0x2118) : 0x8000;
        return;
    }
    if (!m_tape[0].empty()) type(m_script, 40);
}

bool JupiterAceCore::press(char c, uint8_t* rows)
{
    bool up = c >= 'A' && c <= 'Z'; if (up) c = char(c + 32);
    for (int r = 0; r < 8; r++) for (int b = 0; b < 5; b++) {
        if (r == 0 && b < 2) continue;
        if (ROWS[r][b] == c) { rows[r] |= uint8_t(1 << b); if (up) rows[0] |= 1; return true; }
        if (SYMBOLS[r][b] == c && c > 32) { rows[r] |= uint8_t(1 << b); rows[0] |= 2; return true; }
    }
    return false;
}

// ---- time ----
void JupiterAceCore::audioTo(uint64_t t)
{
    for (; h.audioAt < t; h.audioAt++) mix((m_s.speaker ? 7000.f : 0) + m_ay.clock() * 4500.f, CLOCK / 44100);
}

void JupiterAceCore::frame()
{
    bool asked = false;
    for (int l = 0; l < 312; l++) {
        if (l < H) {
            uint32_t* p = &m_frame[size_t(l) * W];
            std::fill(p, p + W, 0xff000000);
            int y = l - 16;
            if (y >= 0 && y < 192) for (int x = 0; x < 32; x++) {
                uint8_t c = m_s.ram[0x2000 + (y >> 3) * 32 + x], g = m_s.ram[0x2800 + (c & 127) * 8 + (y & 7)] ^ (c & 128 ? 0xff : 0);
                for (int i = 0; i < 8; i++) if (g & 0x80 >> i) p[16 + x * 8 + i] = 0xffffffff;
            }
        }
        h.cycles += 208;
        uint64_t t0 = m_cpu.cyc;
        while (double(m_cpu.cyc - t0) < h.cycles) {
            if (l >= 212 && l < 220 && !asked && m_cpu.iff1) { z80_gen_int(&m_cpu, 0xff); asked = true; }
            z80_step(&m_cpu);
        }
        h.cycles -= double(m_cpu.cyc - t0);
    }
    audioTo(m_cpu.cyc);
}
