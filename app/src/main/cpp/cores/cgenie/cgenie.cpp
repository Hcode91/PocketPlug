// PocketPlug - EACA Colour Genie EG2000. See cgenie.h.
// SPDX-License-Identifier: BSD-3-Clause
#include "cgenie.h"
#include <chrono>
#include <cstdio>

namespace {
uint8_t busR(void* c, uint16_t a) { return static_cast<ColourGenieCore*>(c)->read(a); }
void busW(void* c, uint16_t a, uint8_t d) { static_cast<ColourGenieCore*>(c)->write(a, d); }
uint8_t ioR(z80* z, uint8_t p) { return static_cast<ColourGenieCore*>(z->userdata)->in(p); }
void ioW(z80* z, uint8_t p, uint8_t d) { static_cast<ColourGenieCore*>(z->userdata)->out(p, d); }
void wire(z80& z, ColourGenieCore* c) { z.read_byte = busR; z.write_byte = busW; z.port_in = ioR; z.port_out = ioW; z.userdata = c; }
// a character as line * 8 + bit, plus 256 with SHIFT
int keyFor(char c)
{
    static const char* const plain[7] = { "@ABCDEFG", "HIJKLMNO", "PQRSTUVW", "XYZ", "01234567", "89:;,-./", "\r      " };
    static const char* const shift[2] = { " !\"#$%&'", "()*+<=>?" };
    if (c == ' ') return 6 * 8 + 7;
    for (int l = 0; l < 7; l++) for (int b = 0; plain[l][b]; b++) if (plain[l][b] == c) return l * 8 + b;
    for (int l = 0; l < 2; l++) for (int b = 0; b < 8; b++) if (shift[l][b] == c) return 256 + (4 + l) * 8 + b;
    return -1;
}
constexpr uint32_t HALF = TapeWave::UNIT / 2400;     // half a bit
}

ColourGenieCore::ColourGenieCore() : m_frame(W * H, 0xff000000)
{
    m_ay.outA = [this](uint8_t d) { m_s.select = d & 63; };
    m_ay.inB = [this] { return pots(); };
}

bool ColourGenieCore::load(const std::vector<RomFile>& roms, std::string& error)
{
    static const char* const names[5] = { "cg_rom1.z1", "cg_rom2.z2", "cg_rom3.z3", "cg_rom4.z4", "cgenie1.fnt" };
    int got = 0;
    for (auto& r : roms) {
        for (int i = 0; i < 4; i++) if (r.name == names[i] && r.data.size() == 0x1000) { std::copy(r.data.begin(), r.data.end(), m_rom + i * 0x1000); got |= 1 << i; }
        if (r.name == names[4] && r.data.size() == 0x800) { std::copy(r.data.begin(), r.data.end(), m_font[0]); got |= 16; }
        if (r.name == "cgenieg.fnt" && r.data.size() == 0x800) { std::copy(r.data.begin(), r.data.end(), m_font[1]); got |= 32; }
    }
    for (int i = 0; i < 5; i++) if (!(got >> i & 1)) { error = std::string("Missing ") + names[i] + " (from cgenie.zip)"; return false; }
    if (!(got & 32)) std::copy_n(m_font[0], 0x800, m_font[1]);
    reset();
    return true;
}

void ColourGenieCore::reset()
{
    uint8_t keys[8]; std::memcpy(keys, m_s.keys, 8);
    TapeHead h[2] = { m_s.head[0], m_s.head[1] };
    m_s = State(); std::memcpy(m_s.keys, keys, 8); m_s.head[0] = h[0]; m_s.head[1] = h[1];
    m_s.running = m_s.writing = 1000; m_s.control = 0xff;
    m_ay.reset();
    z80_init(&m_cpu); wire(m_cpu, this);
}

void ColourGenieCore::keyEvent(int code, bool down)
{
    if (code == 64) { if (down) z80_gen_nmi(&m_cpu); return; }
    if (code < 0 || code > 63) return;
    uint8_t b = uint8_t(1 << (code & 7));
    if (down) m_s.keys[code >> 3] |= b; else m_s.keys[code >> 3] &= uint8_t(~b);
}

uint8_t ColourGenieCore::read(uint16_t a) const
{
    if (a < 0x4000) return m_rom[a];
    if (a < 0xc000) return m_s.ram[a - 0x4000];
    if (a < 0xf000 || a >= 0xfc00) return 0xff;
    if (a < 0xf400) return m_s.colour[a & 0x3ff] | 0xf0;
    if (a < 0xf800) return m_s.chars[a & 0x3ff];
    uint8_t v = 0;
    for (int i = 0; i < 8; i++) if (a >> i & 1) v |= uint8_t(m_s.keys[i] | m_s.typed[i]);
    return v;
}

void ColourGenieCore::write(uint16_t a, uint8_t d)
{
    if (a >= 0x4000 && a < 0xc000) m_s.ram[a - 0x4000] = d;
    else if (a >= 0xf000 && a < 0xf400) m_s.colour[a & 0x3ff] = d & 15;
    else if (a >= 0xf400 && a < 0xf800) m_s.chars[a & 0x3ff] = d;
}

// the joystick interface compares each stick with what port A says; the lower half are the keypads' rows
uint8_t ColourGenieCore::pots()
{
    uint8_t v = 15;
    for (int p = 0; p < 2; p++) {
        uint32_t j = m_in >> (p * 8);
        float x = m_stick[p * 2] + (j & 8 ? 1.f : 0) - (j & 4 ? 1.f : 0), y = m_stick[p * 2 + 1] + (j & 2 ? 1.f : 0) - (j & 1 ? 1.f : 0);
        int px = std::clamp(int(32 + x * 32), 0, 63), py = std::clamp(int(32 - y * 32), 0, 63);
        if (px > m_s.select) v |= p ? 0x20 : 0x80;
        if (py > m_s.select) v |= p ? 0x10 : 0x40;
        if (j & 16 && (~m_s.select >> (p * 3) & 7)) v &= uint8_t(~8);
    }
    return v;
}

uint8_t ColourGenieCore::in(uint8_t p)
{
    if (p == 0xf9) return m_ay.read();
    if (p == 0xfb) return m_s.reg >= 14 && m_s.reg < 18 ? m_s.crtc[m_s.reg] : 0;
    if (p != 0xff) return 0xff;
    const TapeWave& t = m_tape[m_s.deck]; TapeHead& h = m_s.head[m_s.deck];
    uint64_t now = m_cpu.cyc, d = now - m_s.tapeRead; m_s.tapeRead = now;
    if (!t.empty() && d < 20000) { h.move(t, uint32_t(double(d) * (TapeWave::UNIT / CLOCK))); m_s.running = 0; }
    return uint8_t(6 | (h.level(t) ? 1 : 0));
}

void ColourGenieCore::out(uint8_t p, uint8_t d)
{
    switch (p) {
    case 0xf8: m_ay.address(d); break;
    case 0xf9: audioTo(m_cpu.cyc); m_ay.write(d); break;
    case 0xfa: m_s.reg = d & 31; break;
    case 0xfb: if (m_s.reg < 16) m_s.crtc[m_s.reg] = d; break;
    case 0xff: if ((d ^ m_s.control) & 1) tapeOut(d & 1); m_s.control = d; break;
    }
}

// ---- tapes ----
void ColourGenieCore::tapeOut(int level)
{
    TapeWave& t = m_tape[1];
    uint64_t now = m_cpu.cyc; double d = double(now - m_s.tapeWritten) * (TapeWave::UNIT / CLOCK);
    m_s.tapeWritten = now; m_s.writing = 0;
    if (d > TapeWave::UNIT / 4) { t.silence(TapeWave::UNIT / 2); if (t.endLevel() == level) t.add(1000); return; }
    t.add(uint32_t(d)); t.dirty = true;
}

// .cas: the bytes of the tape, perhaps with a heading and without the AAs they begin with
bool ColourGenieCore::fromCas(const std::vector<uint8_t>& d)
{
    TapeWave& t = m_tape[0];
    t.clear();
    size_t p = 0;
    static const char head[] = "Colour Genie - Virtual Tape File";
    if (d.size() > sizeof(head) && !std::memcmp(d.data(), head, sizeof(head) - 1)) { while (p < d.size() && d[p]) p++; p++; }
    while (p < d.size() && p < 2000 && d[p] == 0xaa) p++;
    if (p + 16 > d.size() || d[p] != 0x66) return false;
    auto byte = [&](int b) { for (int i = 7; i >= 0; i--) if (b >> i & 1) { t.add(HALF); t.add(HALF); } else t.add(HALF * 2); };
    for (int i = 0; i < 256; i++) byte(0xaa);
    m_s.system = d[p + 1] == 0x55;
    std::memset(m_s.name, 0, sizeof(m_s.name));
    if (m_s.system) { std::memcpy(m_s.name, &d[p + 2], 6); for (int i = 5; i >= 0 && m_s.name[i] == ' '; i--) m_s.name[i] = 0; }
    for (; p < d.size(); p++) byte(d[p]);
    byte(0); t.silence(TapeWave::UNIT);
    return true;
}

// what's on a recording: a program of the machine's, and its name, or one in BASIC
void ColourGenieCore::nameOnTape()
{
    const auto& l = m_tape[0].len;
    m_s.system = 0; std::memset(m_s.name, 0, sizeof(m_s.name));
    uint32_t v = 0; int bits = -1, n = 0; uint8_t got[8] {};
    for (size_t i = 0; i < l.size() && n < 7; i++) {
        bool one = l[i] < HALF * 3 / 2;
        if (one) i++;
        v = v << 1 | (one ? 1 : 0);
        if (bits < 0) { if ((v & 0xffffff) == 0xaaaa66) bits = 0; continue; }
        if (++bits == 8) { got[n++] = uint8_t(v); bits = 0; }
    }
    if (n == 7 && got[0] == 0x55) { m_s.system = 1; std::memcpy(m_s.name, got + 1, 6); for (int i = 5; i >= 0 && m_s.name[i] == ' '; i--) m_s.name[i] = 0; }
}

bool ColourGenieCore::mediaInsert(int drive, const std::string& path, std::string& error)
{
    if (drive == 1) {
        m_tape[1].clear(); m_s.head[1].rewind();
        if (path.empty()) return true;
        auto d = TapeWave::file(path);
        return d.empty() || m_tape[1].fromWav(d, error);
    }
    if (drive != 0 && drive != 2) { error = "No such drive"; return false; }
    auto d = TapeWave::file(path);
    if (d.empty()) { error = "The file couldn't be read"; return false; }
    if (TapeWave::isWav(d)) { if (!m_tape[0].fromWav(d, error)) return false; nameOnTape(); }
    else if (!fromCas(d)) { m_tape[0].clear(); error = "No Colour Genie program found on this tape"; return false; }
    m_s.head[0].rewind(); m_s.deck = 0;
    if (drive == 0 && !m_quiet) start();
    return true;
}
bool ColourGenieCore::mediaSave(int drive, const std::string& path) { return drive == 1 && m_tape[1].dirty && m_s.writing > 100 && m_tape[1].toWav(path); }
void ColourGenieCore::mediaEject(int drive) { m_tape[drive == 1].clear(); m_s.head[drive == 1].rewind(); }
int ColourGenieCore::mediaActivity() { return (m_s.running < 25 ? 1 : 0) | (m_s.writing < 25 ? 2 : 0) | m_s.head[m_s.deck].percent(m_tape[m_s.deck]) << 8; }

void ColourGenieCore::setOption(int id, int value)
{
    if (id == 1) start();
    else if (id == 2) m_s.deck = uint8_t(value & 1);
    else if (id == 3) m_s.head[m_s.deck].rewind();
    else if (id == 4) m_fast = value != 0;
    else if (id == 6) m_quiet = value != 0;
    else if (id == 7) m_german = value != 0;
}

void ColourGenieCore::start()
{
    char name[8]; std::memcpy(name, m_s.name, 8); uint8_t sys = m_s.system;
    reset();
    std::memcpy(m_s.name, name, 8); m_s.system = sys;
    m_s.head[0].rewind();
    if (m_tape[0].empty()) return;
    snprintf(m_s.command, sizeof(m_s.command), "\r%s\r", sys ? "SYSTEM" : "CLOAD");     // (the first RETURN answers MEM SIZE?)
    m_s.typeWhat = 1; m_s.typeWait = 60;
}

// is this the last thing on the screen?
bool ColourGenieCore::prompt(const char* s) const
{
    int at = ((m_s.crtc[12] & 63) << 8 | m_s.crtc[13]) & 0x3fff, n = 40 * 25, e = n - 1, len = int(strlen(s));
    auto c = [&](int i) { return m_s.ram[(at + i) & 0x7fff]; };
    while (e >= 0 && (c(e) == ' ' || c(e) == 0 || c(e) == 0x80)) e--;
    if (e + 1 < len) return false;
    for (int i = 0; i < len; i++) if (c(e - len + 1 + i) != uint8_t(s[i])) return false;
    return true;
}

// SYSTEM, the name, and / when it's loaded; or CLOAD and RUN. A key every six frames
void ColourGenieCore::typing()
{
    if (!m_s.typeWhat) return;
    std::memset(m_s.typed, 0, sizeof(m_s.typed));
    if (m_s.typeWhat == 2) {                                    // SYSTEM asks for the name
        if (!prompt("*?")) return;
        snprintf(m_s.command, sizeof(m_s.command), "%s\r", m_s.name); m_s.typeWhat = 3; m_s.typeAt = 0; m_s.typeWait = 10;
    }
    if (m_s.typeWhat == 4) {                                    // wait for the tape to have been read
        if (m_s.head[0].at < 200 || m_s.running < 10) { m_s.tapeIdle = 0; return; }
        if (++m_s.tapeIdle > 200) { m_s.typeWhat = 0; return; }
        if (!prompt(m_s.system ? "*?" : ">") && !(m_s.system ? false : prompt("READY"))) return;
        snprintf(m_s.command, sizeof(m_s.command), m_s.system ? "/\r" : "RUN\r"); m_s.typeWhat = 5; m_s.typeAt = 0; m_s.typeWait = 10;
    }
    if (m_s.typeWait > 0) { m_s.typeWait--; return; }
    int step = m_s.typeAt / 8, phase = m_s.typeAt % 8;
    m_s.typeAt++;
    if (!m_s.command[step]) { m_s.typeWhat = m_s.typeWhat == 1 ? (m_s.system ? 2 : 4) : m_s.typeWhat == 3 ? 4 : 0; return; }
    int k = keyFor(m_s.command[step]);
    if (k >= 0 && phase < 4) { if (k & 256) m_s.typed[7] |= 1; m_s.typed[(k & 255) >> 3] |= uint8_t(1 << (k & 7)); }
    if (phase == 7 && m_s.command[step] == '\r') m_s.typeWait = m_s.typeWhat == 1 ? 70 : 10;
}

// ---- time ----
void ColourGenieCore::audioTo(uint64_t t)
{
    const double per = CLOCK / 44100.0;
    for (; m_s.audioAt < t; m_s.audioAt++) {
        m_s.sum += m_ay.clock();
        if ((m_s.audioAcc += 1) < per) continue;
        m_s.audioAcc -= per;
        float v = float(m_s.sum / per) * 9000.f, o = v - m_hpIn + 0.995f * m_hpOut;
        m_hpIn = v; m_hpOut = o; m_s.sum = 0;
        if (m_audio.size() < 44100) m_audio.push_back(int16_t(std::clamp(o, -32000.f, 32000.f)));
    }
}

void ColourGenieCore::line(int y)
{
    static const uint32_t bgs[5] = { 0xff000000, 0xff702820, 0xff287020, 0xff484848, 0xff700070 };
    static const uint32_t pal[16] = { 0xff5e5e5e, 0xff11ffea, 0xffff005e, 0xffeaeaea, 0xfffff900, 0xff6eff00, 0xffff5200, 0xffeaff00,
                                      0xff0248ff, 0xff8ed4ff, 0xffff12ff, 0xff8843ff, 0xff8c8c8c, 0xff00fb8c, 0xffd200ff, 0xffffffff };
    uint32_t* p = &m_frame[size_t(y) * W];
    const uint32_t bg = m_s.control & 4 ? bgs[4] : bgs[m_s.control >> 6];
    std::fill(p, p + W, bg);
    const uint8_t* r = m_s.crtc;
    int cols = std::min<int>(r[1], W / 8), high = (r[9] & 31) + 1, rows = r[6] & 127, top = (H - rows * high) / 2;
    if (!cols || y < top || y >= top + rows * high) return;
    int n = (y - top) / high, ra = (y - top) % high, ma = ((r[12] & 63) << 8 | r[13]) + n * r[1];
    bool english = m_english && !(m_s.control & 0x20);
    if (english && y == std::max(top, 0)) {
        m_letters.resize(size_t(r[1] * rows));
        for (size_t i = 0; i < m_letters.size(); i++) m_letters[i] = m_s.ram[(((r[12] & 63) << 8 | r[13]) + int(i)) & 0x3fff];
        m_text.apply(m_letters.data(), r[1], rows);
    }
    int cursor = (r[14] & 63) << 8 | r[15], mode = r[10] >> 5 & 3;
    bool on = ra >= (r[10] & 31) && ra <= (r[11] & 31) && (mode == 0 || (mode == 2 && m_s.flash & 8) || (mode == 3 && m_s.flash & 16));
    p += (W - cols * 8) / 2;
    const uint8_t* font = m_font[m_german];
    for (int x = 0; x < cols; x++, p += 8) {
        int at = (ma + x) & 0x3fff; uint8_t c = m_s.ram[at];
        if (english && size_t(n * r[1] + x) < m_letters.size()) c = m_letters[size_t(n * r[1] + x)];
        if (m_s.control & 0x20) {
            const uint32_t map[4] = { bg, pal[8], pal[6], pal[5] };
            for (int i = 0; i < 8; i++) p[i] = map[c >> (6 - (i & 6)) & 3];
            continue;
        }
        uint8_t g = on && at == cursor ? 0xff : c < 128 || (c < 192 && m_s.control & 16) || (c >= 192 && m_s.control & 8) ? font[c << 3 | (ra & 7)] : m_s.chars[(c << 3 | (ra & 7)) & 0x3ff];
        uint32_t fg = pal[m_s.colour[at & 0x3ff]];
        for (int i = 0; i < 8; i++) if (g & 0x80 >> i) p[i] = fg;
    }
}

void ColourGenieCore::frame()
{
    typing();
    if (m_s.running < 1000) m_s.running++;
    if (m_s.writing < 1000) m_s.writing++;
    m_s.flash++;
    for (int l = 0; l < LINES; l++) {
        if (l < H) line(l);
        m_s.cycles += 568.0 / 4;
        uint64_t t0 = m_cpu.cyc;
        while (double(m_cpu.cyc - t0) < m_s.cycles) z80_step(&m_cpu);
        m_s.cycles -= double(m_cpu.cyc - t0);
    }
    audioTo(m_cpu.cyc);
}

void ColourGenieCore::runFrame()
{
    frame();
    if (!m_fast) return;
    auto t0 = std::chrono::steady_clock::now();
    size_t keep = m_audio.size();
    while ((m_s.running < 3 || m_s.writing < 3) && std::chrono::steady_clock::now() - t0 < std::chrono::milliseconds(12)) frame();
    m_audio.resize(std::min(keep, m_audio.size()));
}

size_t ColourGenieCore::readAudio(int16_t* out, size_t maxSamples)
{
    size_t n = std::min(maxSamples, m_audio.size());
    std::copy_n(m_audio.begin(), n, out);
    m_audio.erase(m_audio.begin(), m_audio.begin() + long(n));
    return n;
}

// ---- save states (the tapes themselves aren't in them) ----
bool ColourGenieCore::saveState(std::vector<uint8_t>& out)
{
    out.assign({ 'C', 'G', 'N', '1' });
    auto put = [&](const void* p, size_t n) { auto b = static_cast<const uint8_t*>(p); out.insert(out.end(), b, b + n); };
    put(&m_cpu, sizeof(m_cpu)); put(&m_ay.s, sizeof(m_ay.s)); put(&m_s, sizeof(m_s));
    return true;
}
bool ColourGenieCore::loadState(const std::vector<uint8_t>& in)
{
    if (in.size() != 4 + sizeof(m_cpu) + sizeof(m_ay.s) + sizeof(m_s) || std::memcmp(in.data(), "CGN1", 4)) return false;
    size_t p = 4;
    auto get = [&](void* q, size_t n) { std::memcpy(q, &in[p], n); p += n; };
    uint8_t keys[8]; std::memcpy(keys, m_s.keys, 8);
    get(&m_cpu, sizeof(m_cpu)); wire(m_cpu, this); get(&m_ay.s, sizeof(m_ay.s)); get(&m_s, sizeof(m_s));
    std::memcpy(m_s.keys, keys, 8);
    m_audio.clear();
    return true;
}
