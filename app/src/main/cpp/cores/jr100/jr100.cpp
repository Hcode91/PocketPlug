// PocketPlug - National / Panasonic JR-100: see jr100.h
// SPDX-License-Identifier: BSD-3-Clause
#include "jr100.h"

namespace {
// row * 8 + bit, without and with SHIFT
const char KEYS[2][73] = { "\1\1ZXC\1\1\1" "ASDFG\1\1\1" "QWERT\1\1\1" "12345\1\1\1" "67890\1\1\1" "YUIOP\1\1\1" "HJKL;\1\1\1" "VBNM,\1\1\1" ". :\r-\1\1\1",
                           "\1\1\1\1\1\1\1\1" "\1\1\1\1\1\1\1\1" "\1\1\1\1\1\1\1\1" "!\"#$%\1\1\1" "&'()^\1\1\1" "\1@\\[]\1\1\1" "\1\1?/+\1\1\1" "\1\1\1_<\1\1\1" ">\1*\1=\1\1\1" };
}

Jr100Core::Jr100Core(bool export_) : HomeCore("JR10"), m_u(export_), m_cpu(this), m_frame(W * H, 0xff000000) { m_mods[0] = 3; m_hold = 5; m_cpu.setPlain6800(true); }

bool Jr100Core::load(const std::vector<RomFile>& roms, std::string& error)
{
    for (auto& r : roms) if (r.name == (m_u ? "jr100u.ic5" : "jr100.ic5") && r.data.size() == 0x2000) { std::copy(r.data.begin(), r.data.end(), m_rom); reset(); return true; }
    error = m_u ? "Missing jr100u.ic5 (from jr100u.zip)" : "Missing jr100.ic5 (from jr100.zip)"; return false;
}

void Jr100Core::reset()
{
    fresh(); m_s = State(); m_s.t1 = m_s.t2 = 0xffff; m_s.pb7 = 1; m_s.cb2 = 1;
    *m_cpu.state() = M6801::State(); m_cpu.reset();
}

// ---- memory ----
uint8_t Jr100Core::extRead(uint16_t a)
{
    if (a < 0x8000) return m_s.ram[a];
    if (a >= 0xe000) return m_rom[a - 0xe000];
    if (a >= 0xc000 && a < 0xc400) return m_s.video[a - 0xc000];
    if (a >= 0xc800 && a < 0xc810) return viaRead(a & 15);
    if (a == 0xcc02) return uint8_t((m_in >> 1 & 1) | (m_in & 1) << 1 | (m_in & 0x1c));
    return 0xff;
}
void Jr100Core::extWrite(uint16_t a, uint8_t d)
{
    if (a < 0x8000) m_s.ram[a] = d;
    else if (a >= 0xc000 && a < 0xc400) m_s.video[a - 0xc000] = d;
    else if (a >= 0xc800 && a < 0xc810) viaWrite(a & 15, d);
}

// ---- the 6522 ----
uint8_t Jr100Core::viaRead(int r)
{
    State& s = m_s;
    switch (r) {
    case 0: {
        const int line = s.ora & s.ddra & 15;
        uint8_t v = line < 9 ? uint8_t(~row(line) & 0x1f) : 0x1f;
        if (s.pb7) v |= 0x40;
        v = uint8_t((v & ~s.ddrb) | (s.orb & s.ddrb));
        if (s.acr & 0x80) v = uint8_t((v & 0x7f) | s.pb7 << 7);
        s.ifr &= uint8_t(~0x18); return v;
    }
    case 1: s.ifr &= uint8_t(~3); return uint8_t(~s.ddra | (s.ora & s.ddra));
    case 15: return uint8_t(~s.ddra | (s.ora & s.ddra));
    case 2: return s.ddrb;
    case 3: return s.ddra;
    case 4: s.ifr &= uint8_t(~0x40); return uint8_t(s.t1);
    case 5: return uint8_t(s.t1 >> 8);
    case 6: return s.t1ll;
    case 7: return s.t1lh;
    case 8: s.ifr &= uint8_t(~0x20); return uint8_t(s.t2);
    case 9: return uint8_t(s.t2 >> 8);
    case 10: s.ifr &= uint8_t(~4); s.srCount = 0; return s.sr;
    case 11: return s.acr;
    case 12: return s.pcr;
    case 13: if (s.looks < 1000 && (s.looks > 200 || s.now - s.looked < 2000)) s.looks++; else if (s.looks < 201) s.looks = 0; s.looked = s.now; return uint8_t((s.ifr & 0x7f) | (s.ifr & s.ier & 0x7f ? 0x80 : 0));
    default: return uint8_t(s.ier | 0x80);
    }
}
void Jr100Core::viaWrite(int r, uint8_t d)
{
    State& s = m_s;
    switch (r) {
    case 0: s.orb = d; s.ifr &= uint8_t(~0x18); portB(); break;
    case 1: s.ora = d; s.ifr &= uint8_t(~3); break;
    case 15: s.ora = d; break;
    case 2: s.ddrb = d; portB(); break;
    case 3: s.ddra = d; break;
    case 4: case 6: s.t1ll = d; break;
    case 5: s.t1lh = d; s.t1 = s.t1ll | d << 8; s.t1armed = 1; s.ifr &= uint8_t(~0x40); if (s.acr & 0x80) { s.pb7 = 0; portB(); } break;
    case 7: s.t1lh = d; s.ifr &= uint8_t(~0x40); break;
    case 8: s.t2ll = d; break;
    case 9: s.t2 = s.t2ll | d << 8; s.t2armed = 1; s.ifr &= uint8_t(~0x20); break;
    case 10: s.sr = d; s.ifr &= uint8_t(~4); s.srCount = 0; break;
    case 11: s.acr = d; portB(); if (!(d & 0x1c)) s.srTime = 0; break;
    case 12: s.pcr = d; if ((d & 0xc0) == 0xc0 && !(s.acr & 0x10)) cb2(d >> 5 & 1); break;
    case 13: s.ifr &= uint8_t(~d); break;
    case 14: if (d & 0x80) s.ier |= uint8_t(d & 0x7f); else s.ier &= uint8_t(~d); break;
    }
}
// PB7 is the loudspeaker, and goes back in at PB6, where timer 2 counts it
void Jr100Core::portB()
{
    if (!(m_s.acr & 0x80)) m_s.pb7 = m_s.ddrb & 0x80 ? m_s.orb >> 7 : 1;
    if (m_s.lastPb && !m_s.pb7 && m_s.acr & 0x20 && --m_s.t2 < 0) { m_s.t2 = 0xffff; if (m_s.t2armed) { m_s.ifr |= 0x20; m_s.t2armed = 0; } }
    m_s.lastPb = m_s.pb7;
}
void Jr100Core::cb2(int v) { if (v != m_s.cb2) { m_s.cb2 = uint8_t(v); tapeOut(v, m_s.now, CLOCK); } }

void Jr100Core::viaTick()
{
    State& s = m_s;
    s.now++;
    if (--s.t1 < -1) {
        if (s.t1armed) { s.ifr |= 0x40; if (s.acr & 0x80) { s.pb7 = s.acr & 0x40 ? s.pb7 ^ 1 : 1; portB(); } if (!(s.acr & 0x40)) s.t1armed = 0; }
        s.t1 = s.acr & 0x40 ? s.t1ll | s.t1lh << 8 : 0xfffe;
    }
    if (!(s.acr & 0x20) && --s.t2 < 0) { s.t2 = 0xffff; if (s.t2armed) { s.ifr |= 0x20; s.t2armed = 0; } }
    // the shift register writes tapes: over and over (4) or eight bits (5), at timer 2's speed
    const int mode = s.acr >> 2 & 7;
    if (mode >= 4 && mode <= 6 && --s.srTime < 0) {
        s.srTime = mode == 6 ? 0 : s.t2ll + 1; s.srHalf ^= 1;
        if (s.srHalf && (mode == 4 || s.srCount < 8)) {
            cb2(s.sr >> 7); s.sr = uint8_t(s.sr << 1 | s.sr >> 7);
            if (mode != 4 && ++s.srCount == 8) s.ifr |= 4;
        }
    }
    // the tape goes while the computer keeps looking for its waves
    if (!(s.now & 15)) {
        if (s.now - s.looked > 20000) s.looks = 0;
        const int e = s.looks > 200 ? tapeLevel(s.now, CLOCK) : h.head[h.deck].level(m_tape[h.deck]);
        if (e != s.ear) { s.ear = uint8_t(e); if ((s.pcr & 1) == (e ? 0 : 1)) s.ifr |= 2; if ((s.pcr >> 4 & 1) == (e ? 0 : 1)) s.ifr |= 0x10; }
    }
}

// ---- time ----
// MB8861: NIM, OIM, XIM, TMM #,X and ADX # / ext
int Jr100Core::more(uint8_t op)
{
    auto& c = *m_cpu.state(); const uint16_t pc = c.pc.w.l;
    auto flags = [&](uint8_t v, bool n) { c.cc = uint8_t((c.cc & ~0x0e) | (v ? 0 : 4) | (n ? 8 : 0)); };
    if (op == 0xec) { const int x = c.x.w.l + extRead(uint16_t(pc + 1)); c.x.w.l = uint16_t(x); c.cc = uint8_t((c.cc & ~0x0f) | (x >> 16 & 1) | (x & 0xffff ? 0 : 4) | (x >> 12 & 8)); c.pc.w.l = uint16_t(pc + 2); return 4; }
    if (op == 0xfc) {
        const uint16_t a = uint16_t(extRead(uint16_t(pc + 1)) << 8 | extRead(uint16_t(pc + 2))); const int x = c.x.w.l + (extRead(a) << 8 | extRead(uint16_t(a + 1)));
        c.x.w.l = uint16_t(x); c.cc = uint8_t((c.cc & ~0x0f) | (x >> 16 & 1) | (x & 0xffff ? 0 : 4) | (x >> 12 & 8)); c.pc.w.l = uint16_t(pc + 3); return 7;
    }
    const uint8_t d = extRead(uint16_t(pc + 1)); const uint16_t a = uint16_t(c.x.w.l + extRead(uint16_t(pc + 2))); const uint8_t m = extRead(a);
    c.pc.w.l = uint16_t(pc + 3);
    if (op == 0x7b) { const uint8_t v = m & d; c.cc = uint8_t((c.cc & ~0x0e) | (v ? (v == d ? 2 : 8) : 4)); return 7; }
    const uint8_t v = op == 0x71 ? d & m : op == 0x72 ? d | m : d ^ m;
    extWrite(a, v); flags(v, v != 0); return 8;
}

void Jr100Core::frame()
{
    if (m_s.want && ready() && !--m_s.want) picture();
    for (h.cycles += double(LINES) * LINE; h.cycles > 0;) {
        m_cpu.setIrq1(m_s.ifr & m_s.ier & 0x7f);
        auto& c = *m_cpu.state(); int n;
        const bool irq = m_s.ifr & m_s.ier & 0x7f && !(c.cc & 0x10);
        const uint8_t op = c.wai || irq || c.pc.w.l < 0x100 ? 0 : extRead(c.pc.w.l);
        if (op == 0x71 || op == 0x72 || op == 0x75 || op == 0x7b || op == 0xec || op == 0xfc) n = more(op); else n = m_cpu.run(1);
        h.cycles -= n;
        for (int i = 0; i < n; i++) { viaTick(); mix(m_s.pb7 ? 6000.f : -6000.f, CLOCK / 44100); }
    }
    const uint32_t on = m_paper ? 0xff181818 : 0xfff2f2f2, off = m_paper ? 0xfff2f2f2 : 0xff101010;
    std::fill(m_frame.begin(), m_frame.end(), off);
    const bool own = (m_s.orb | ~m_s.ddrb) & 0x20;
    for (int y = 0; y < 192; y++) for (int x = 0; x < 32; x++) {
        const uint8_t t = m_s.video[0x100 + y / 8 * 32 + x], n = t & 127; const bool a = t & 128;
        const uint8_t g = own && a && n < 32 ? m_s.video[n * 8 + (y & 7)] : uint8_t(m_rom[n * 8 + (y & 7)] ^ (a ? 255 : 0));
        uint32_t* o = &m_frame[size_t((y + 16) * W + 16 + x * 8)];
        for (int i = 0; i < 8; i++) o[i] = g << i & 128 ? on : off;
    }
}

// BASIC says READY and waits
bool Jr100Core::ready()
{
    static const char R[] = "READY";
    for (int l = 23; l >= 0; l--) { int i = 0; while (i < 5 && m_s.video[0x100 + l * 32 + i] == R[i] - 32) i++; if (i == 5) return true; }
    return false;
}

bool Jr100Core::press(char c, uint8_t* rows)
{
    if (c >= 'a' && c <= 'z') c = char(c - 32);
    for (int s = 0; s < 2; s++) for (int i = 0; i < 72; i++) if (c > 3 && KEYS[s][i] == c) { rows[i >> 3] |= uint8_t(1 << (i & 7)); if (s) rows[0] |= 2; return true; }
    return false;
}

// "PROG", 1, a name, where it goes, how long it is, 0 = BASIC
void Jr100Core::picture()
{
    const auto& d = m_program;
    auto u32 = [&](size_t p) { return p + 4 <= d.size() ? uint32_t(d[p] | d[p + 1] << 8 | d[p + 2] << 16) | uint32_t(d[p + 3]) << 24 : 0u; };
    size_t p = 12 + size_t(u32(8)); const uint32_t at = u32(p), n = u32(p + 4), kind = u32(p + 8); p += 12;
    if (p > d.size() || at >= 0x8000) return;
    for (uint32_t i = 0; i < n && p + i < d.size() && at + i < 0x8000; i++) m_s.ram[at + i] = d[p + i];
    if (kind) return;                                               // (a program of its own: USR starts it)
    const uint32_t end = at + n - 1;
    for (uint32_t i = 1; i < 4; i++) if (end + i < 0x8000) m_s.ram[end + i] = 0xdf;
    for (int i = 0; i < 4; i++) { m_s.ram[6 + i * 2] = uint8_t((end + uint32_t(i)) >> 8); m_s.ram[7 + i * 2] = uint8_t(end + uint32_t(i)); }
    if (!m_quiet) type("RUN\r", 10);
}

void Jr100Core::start()
{
    h.head[0] = {}; reset(); h.deck = 0;
    if (!m_program.empty()) { m_s.want = 30; return; }
    if (!m_quiet && !m_tape[0].empty()) type("\x03" "LOAD\r\x01\x03RUN\r", 30);
}

bool Jr100Core::mediaInsert(int drive, const std::string& path, std::string& error)
{
    if (drive < 0 || drive > 2) return false;
    TapeWave& t = m_tape[drive == 1];
    if (path.empty()) { t.clear(); h.head[drive == 1].rewind(); return true; }
    const auto d = TapeWave::file(path);
    if (drive != 1) m_program.clear();
    if (TapeWave::isWav(d)) { if (!t.fromWav(d, error)) return false; }
    else if (drive != 1 && d.size() > 24 && !std::memcmp(d.data(), "PROG", 4)) { m_tape[0].clear(); m_program = d; }
    else { error = "This machine takes tapes (.wav) and memory pictures (.prg)."; return false; }
    h.head[drive == 1].rewind();
    if (drive == 0) start();
    return true;
}
