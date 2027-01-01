// PocketPlug - HP 48SX, HP 48GX and HP 49G: see hp48.h
// SPDX-License-Identifier: BSD-3-Clause
#include "hp48.h"
#include <fstream>

namespace {
// what each module answers when it is asked for its size and its place: I/O, RAM, CE1, CE2, NCE3
constexpr uint8_t SIZE_ID[5] = { 0x00, 0x03, 0x05, 0x07, 0x01 }, PLACE_ID[5] = { 0x19, 0xf4, 0xf6, 0xf8, 0xf2 };
}

Hp48Core::Hp48Core(Kind k) : HomeCore("HP48"), m_kind(k), m_cpu(*this), m_frame(W * H, 0xff000000) { m_hold = 6; m_fast = false; }

bool Hp48Core::load(const std::vector<RomFile>& roms, std::string& error)
{
    const char* name = m_kind == SX ? "sxrom-j" : m_kind == GX ? "gxrom-r" : "hp49gv119.rom";
    const size_t size = m_kind == SX ? 0x40000 : m_kind == GX ? 0x80000 : 0x200000;
    for (auto& r : roms) if (r.name == name && r.data.size() == size) { m_rom.resize(size * 2); for (size_t i = 0; i < size; i++) { m_rom[i * 2] = r.data[i] & 15; m_rom[i * 2 + 1] = r.data[i] >> 4; } }
    if (m_rom.empty()) { error = std::string("Missing ") + name + (m_kind == SX ? " (from hp48sx.zip)" : m_kind == GX ? " (from hp48gx.zip)" : " (from hp49g.zip)"); return false; }
    m_ram.assign(size_t(m_kind == SX ? 32 : m_kind == GX ? 128 : 512) * 2048, 0);
    m_card.assign(128 * 2048, 0);
    empty();
    return true;
}

void Hp48Core::empty()
{
    std::fill(m_ram.begin(), m_ram.end(), uint8_t(0)); std::fill(m_card.begin(), m_card.end(), uint8_t(0)); m_waiting.clear();
    reset();
    // "Try To Recover Memory?" No: there is nothing yet
    std::string t = std::string("\x03\x02\x04") + char(0x80 | (m_kind == G49 ? 45 : 64));
    if (m_kind == G49) t += "\x02\x04\x03\xad\x02\x04\x03\xa7\x02\x08\x9c\x02\x04\xad\x02\x04\xad";        // MODE, +/-, OK: RPN, as on the 48s
    type(t, 30);
}

// the button under the calculator's foot: its memory stays
void Hp48Core::reset()
{
    fresh();
    const uint8_t card = m_s.card; const uint32_t t2 = m_s.timer2;
    m_s = State(); m_s.card = card; m_s.timer2 = t2;
    m_cpu.clear(); m_cpu.device_reset();
    satReset();
}

void Hp48Core::blocks(Blocks& b)
{
    b.push_back({ static_cast<SaturnState*>(&m_cpu), sizeof(SaturnState) }); b.push_back({ &m_s, sizeof(m_s) });
    b.push_back({ m_ram.data(), m_ram.size() }); b.push_back({ m_card.data(), m_card.size() });
}

void Hp48Core::setOption(int id, int value)
{
    if (id == 7) m_clock = uint32_t(value);
    else if (id == 10) empty();
    else if (id == 9) type("\xff", 1);
    else if (id == 8) { m_s.card = value != 0; map(); }
}

// ---- memory: the ROM, and over it the modules, which are told where to be ----
void Hp48Core::map()
{
    std::fill_n(m_can, 256, uint8_t(0)); m_ioAt = 0x100000;
    const bool g = m_kind != SX;
    for (uint32_t p = 0; p < 256; p++) {
        uint32_t at = (p & 127) << 12;
        if (m_kind == G49) at = p & 64 ? uint32_t(m_s.bank >> 1 & 15) * 0x40000 + ((p & 63) << 12) : uint32_t(m_s.bank >> 5 & 3) * 0x40000 + ((p & 63) << 12);
        else if (m_kind == GX && m_s.io[0x29] & 8) at = p << 12;                    // the second half of the ROM instead of port 2
        m_page[p] = &m_rom[at % m_rom.size()];
    }
    // CE2 goes before CE1, whatever the order they are told their places in
    static const int order[5] = { 4, 2, 3, 1, 0 };
    for (int i : order) {
        const Module& m = m_s.mod[i]; if (m.state != 2) continue;
        const uint32_t room = ~m.mask & 0xfffff;
        if (room & (room + 1)) continue;
        if (i == 0) { m_ioAt = m.base; continue; }
        uint8_t* data = nullptr; uint32_t size = 0; bool sw = false;
        if (i == 1) { data = m_ram.data(); size = m_kind == G49 ? 0x80000 : uint32_t(m_ram.size()); }
        else if (i == 2) { if (g) sw = true; else if (m_s.card) { data = m_card.data(); size = uint32_t(m_card.size()); } }
        else if (i == 3) { if (m_kind == G49) { data = &m_ram[0x80000]; size = 0x40000; } else if (g && m_s.card) { data = m_card.data(); size = uint32_t(m_card.size()); } }
        else if (m_kind == G49) { data = &m_ram[0xc0000]; size = 0x40000; }
        for (uint32_t a = m.base; a <= m.base + room; a += 0x1000) {
            const uint32_t p = a >> 12 & 255;
            if (sw) m_can[p] = 2; else if (!data) { m_page[p] = m_none; m_can[p] = 0; } else { m_page[p] = data + ((a - m.base) & (size - 1)); m_can[p] = 1; }
        }
    }
}
uint8_t Hp48Core::read(uint32_t a)
{
    a &= 0xfffff;
    if (a - m_ioAt < 0x40) return ioRead(int(a - m_ioAt));
    if (m_can[a >> 12] == 2) { bank(a); return 0; }
    return m_page[a >> 12][a & 0xfff];
}
void Hp48Core::satWrite(uint32_t a, uint8_t d)
{
    a &= 0xfffff;
    if (a - m_ioAt < 0x40) { ioWrite(int(a - m_ioAt), d & 15); return; }
    if (m_can[a >> 12] == 1) m_page[a >> 12][a & 0xfff] = d & 15;
    else if (m_can[a >> 12] == 2 && m_kind == G49) bank(a);
}
void Hp48Core::satReset()
{
    for (auto& m : m_s.mod) m.state = 0;
    m_s.mod[0].state = 1; m_s.mod[0].mask = 0xfffc0;
    map();
}
void Hp48Core::satConfig(uint32_t v)
{
    for (auto& m : m_s.mod) {
        if (m.state == 0) { m.mask = v & 0xff000; m.state = 1; return; }
        if (m.state == 1) { m.base = v & m.mask; m.state = 2; map(); return; }
    }
}
void Hp48Core::satUnconfig(uint32_t v)
{
    for (int i : { 0, 1, 3, 2, 4 }) { Module& m = m_s.mod[i]; if (m.state == 2 && m.base == (v & m.mask)) { m.state = i ? 0 : 1; map(); return; } }
}
uint32_t Hp48Core::satId()
{
    for (int i = 0; i < 5; i++) {
        const Module& m = m_s.mod[i];
        if (m.state == 0) return SIZE_ID[i] | (m.mask & ~0xffu);
        if (m.state == 1) return PLACE_ID[i] | (m.base & ~0x3fu);
    }
    return 0;
}

// ---- the chip's registers ----
void Hp48Core::ioWrite(int r, uint8_t d)
{
    switch (r) {
    case 4: case 5: case 6: case 7: { const int s = (r - 4) * 4; m_s.crc = uint16_t((m_s.crc & ~(15 << s)) | d << s); return; }
    case 0x29: { const uint8_t was = m_s.io[r]; m_s.io[r] = d; if ((was ^ d) & 8) map(); return; }
    case 0x37: m_s.timer1 = d; return;
    case 0x38: case 0x39: case 0x3a: case 0x3b: case 0x3c: case 0x3d: case 0x3e: case 0x3f: { const int s = (r - 0x38) * 4; m_s.timer2 = (m_s.timer2 & ~(15u << s)) | uint32_t(d) << s; return; }
    case 0x0e: if (d & 1) m_cpu.pulse(SATURN_IRQ_LINE); m_s.io[r] = d & 14; return;
    case 0x13: m_s.io[0x11] &= uint8_t(~4); return;
    case 0x17: m_s.io[r] = d; m_s.io[0x12] |= 3; m_s.sendAt = 3; return;           // a byte to the serial line, where nobody listens
    default: m_s.io[r] = d;
    }
}
uint8_t Hp48Core::ioRead(int r)
{
    switch (r) {
    case 4: case 5: case 6: case 7: return m_s.crc >> (r - 4) * 4 & 15;
    case 8: return 0;                                                               // the batteries are fine
    case 0x28: case 0x29: {                                                         // lines still to be drawn above the menu
        int last = int(reg(0x28, 2) & 0x3f); const int line = int(m_s.beat & 127) / 2;
        if (last <= 1) last = 0x3f;
        const int v = line <= last ? last - line : 0;
        return uint8_t(r == 0x29 ? v >> 4 | (m_s.io[0x29] & 12) : v & 15);
    }
    case 0x37: return m_s.timer1;
    case 0x38: case 0x39: case 0x3a: case 0x3b: case 0x3c: case 0x3d: case 0x3e: case 0x3f: return m_s.timer2 >> (r - 0x38) * 4 & 15;
    case 0x15: m_s.io[0x11] &= uint8_t(~1); return m_s.io[r];
    case 0x0f: return m_s.card && m_kind != G49 ? m_kind == GX ? 2 | 8 : 1 | 4 : 0;
    default: return m_s.io[r];
    }
}
void Hp48Core::satOut(uint32_t v) { m_s.out = uint16_t(v); m_s.beep = v >> 11 & 1; }
uint32_t Hp48Core::satIn()
{
    uint32_t v = 0;
    for (int i = 0; i < 9; i++) if (m_s.out >> i & 1) v |= row(i);
    return v | (row(10) & 1 ? 0x8000 : 0);
}

// ---- time: the processor in pieces of 1/8192 of a second ----
void Hp48Core::slice()
{
    m_cpu.run(int((m_kind == SX ? 2000000 : 3937007) / 8192));
    const double per = 8192 / 44100.0;
    for (int i = 0; i < 6; i++) mix(m_s.beep ? 3500.f : -3500.f, per * 6);
    m_s.beat++;
    uint8_t* io = m_s.io;
    if (m_s.sendAt && !--m_s.sendAt) { io[0x12] &= uint8_t(~3); if (io[0x10] & 4) m_cpu.pulse(SATURN_IRQ_LINE); }
    auto carry = [&](int r) {
        if (io[r] & 6) { io[r] |= 8; io[0x18] |= 4; }
        if (io[r] & 4) m_cpu.pulse(SATURN_WAKEUP_LINE);
        if (io[r] & 2) m_cpu.pulse(SATURN_NMI_LINE);
    };
    if (io[0x2f] & 1) {
        if (--m_s.timer2 == 0xffffffff) carry(0x2f);
        if ((m_s.beat & 511) == 0) { m_s.timer1 = (m_s.timer1 - 1) & 15; if (m_s.timer1 == 15) carry(0x2e); }
    }
    if ((m_s.beat & 7) == 0) {
        if (row(10) & 1) { io[0x19] |= 8; m_cpu.pulse(SATURN_WAKEUP_LINE); m_cpu.pulse(SATURN_NMI_LINE); }
        else {
            const bool any = satIn() != 0;
            if (any && !m_s.pressed) { io[0x19] |= 8; m_cpu.pulse(SATURN_WAKEUP_LINE); m_cpu.pulse(SATURN_IRQ_LINE); }
            m_s.pressed = any;
        }
    }
}
void Hp48Core::frame()
{
    m_still = m_cpu.asleep() && h.phase == 0 ? m_still + 1 : 0;
    if (m_still > 30 && h.at >= h.length && m_s.io[0] & 8) {
        if (m_clock) setClock();
        std::string e; if (!m_waiting.empty()) store(e);
    }
    for (int i = 0; i < 128; i++) slice();
    draw();
}

// ---- the display ----
void Hp48Core::draw()
{
    static const float paper[3] = { 150, 163, 122 }, ink[3] = { 18, 20, 52 };
    auto shade = [&](float v) { uint32_t c = 0xff; for (int i = 0; i < 3; i++) c = c << 8 | uint32_t(paper[i] + (ink[i] - paper[i]) * v); return c; };
    const bool on = m_s.io[0] & 8; const int left = m_s.io[0] & 7;
    float dark = std::clamp((float(reg(1, 2) & 31) - (m_kind == SX ? 0 : 3)) / (m_kind == SX ? 13 : 14), 0.12f, 1.f);
    int step = int(reg(0x25, 3) & ~1u); if (step & 0x800) step -= 0x1000;
    int last = int(reg(0x28, 2) & 0x3f); if (last <= 1) last = 0x3f;
    uint32_t at = reg(0x20, 5) & ~1u;
    bool dots[64][131] = {};
    if (on) for (int y = 0; y < 64; y++) {
        if (y == last + 1) at = reg(0x30, 5) & ~1u;
        const int off = y <= last ? left : 0;
        for (int x = 0; x < 34; x++, at++) {
            const uint8_t v = at - m_ioAt < 0x40 || m_can[at >> 12 & 255] == 2 ? 0 : m_page[at >> 12 & 255][at & 0xfff];
            for (int b = 0; b < 4; b++) { const int q = x * 4 + b - off; if (q >= 0 && q < 131) dots[y][q] = v >> b & 1; }
        }
        if (y <= last) at += uint32_t((step + left / 4 + 1) & ~1);
        at &= 0xfffff;
    }
    // it is a slow display: quick changes make greys
    std::fill(m_frame.begin(), m_frame.end(), shade(0));
    for (int y = 0; y < 64; y++) for (int x = 0; x < 131; x++) {
        float& v = m_dots[y][x]; v += ((dots[y][x] ? dark : 0) - v) * 0.3f;
        const uint32_t c = shade(v), edge = shade(v * 0.82f);
        for (int j = 0; j < 4; j++) { uint32_t* p = &m_frame[size_t(34 + y * 4 + j) * W + size_t(12 + x * 4)]; for (int i = 0; i < 4; i++) p[i] = i == 3 || j == 3 ? edge : c; }
    }
    // the signs: left shift, right shift, alpha, a message, busy, sending
    static const uint16_t SIGN[6][7] = {
        { 0x020, 0x060, 0x0fc, 0x1fe, 0x0ce, 0x066, 0x026 }, { 0x010, 0x018, 0x0fc, 0x1fe, 0x1cc, 0x198, 0x190 }, { 0x000, 0x0e4, 0x1b4, 0x118, 0x118, 0x1b4, 0x0e2 },
        { 0x102, 0x084, 0x132, 0x138, 0x132, 0x084, 0x102 }, { 0x1fe, 0x0fc, 0x078, 0x030, 0x048, 0x0b4, 0x1fe }, { 0x010, 0x018, 0x1fc, 0x1fe, 0x1fc, 0x018, 0x010 } };
    const uint32_t signs = on || reg(0xb, 2) & 0x80 ? reg(0xb, 2) : 0;
    for (int s = 0; s < 6; s++) if (signs & 0x80 && signs >> s & 1)
        for (int j = 0; j < 7; j++) for (int i = 0; i < 9; i++) if (SIGN[s][j] >> (8 - i) & 1)
            for (int q = 0; q < 9; q++) m_frame[size_t(6 + j * 3 + q / 3) * W + size_t(30 + s * 88 + i * 3 + q % 3)] = shade(1);
}

// ---- programs ----
namespace {
// where the keys for A to Z and 0 to 9 are
constexpr uint8_t LETTERS[2][26] = {
    { 12, 68, 67, 66, 65, 64, 20, 60, 59, 58, 57, 56, 4, 52, 51, 50, 49, 48, 28, 44, 43, 42, 41, 40, 35, 34 },
    { 40, 41, 42, 43, 44, 45, 47, 39, 31, 23, 15, 7, 38, 30, 22, 14, 37, 29, 21, 13, 5, 36, 28, 20, 12, 4 } };
constexpr uint8_t DIGITS[2][10] = { { 3, 11, 10, 9, 19, 18, 17, 27, 26, 25 }, { 24, 25, 17, 9, 26, 18, 10, 27, 19, 11 } };
char keyChar(int k) { return char(0x80 | k); }
// how long an object is; 0 = it isn't one, or it goes past the end
size_t objectSize(const std::vector<uint8_t>& n, size_t at, bool g49, int deep = 0)
{
    auto num = [&](size_t a, int c) { uint32_t v = 0; for (int i = c - 1; i >= 0; i--) v = v << 4 | (a + size_t(i) < n.size() ? n[a + size_t(i)] : 0); return v; };
    if (at + 5 > n.size() || deep > 200) return 0;
    size_t l = 0;
    switch (num(at, 5)) {
    case 0x02911: l = 10; break; case 0x02933: l = 21; break; case 0x02955: l = 26; break; case 0x02977: l = 37; break; case 0x0299d: l = 47; break;
    case 0x029bf: l = 7; break; case 0x02baa: l = 15; break; case 0x02e92: l = 11; break; case 0x026ac: l = g49 ? 12 : 5; break;
    case 0x02e48: case 0x02e6d: l = 7 + num(at + 5, 2) * 2; break;
    case 0x02afc: l = 7 + num(at + 5, 2) * 2; { const size_t k = objectSize(n, at + l, g49, deep + 1); if (!k) return 0; l += k; } break;
    case 0x02686: case 0x02a74: case 0x02ab8: case 0x02ada: case 0x02d9d:                      // lists, programs: until their end mark
        for (l = 5; num(at + l, 5) != 0x0312b; ) { const size_t k = objectSize(n, at + l, g49, deep + 1); if (!k) return 0; l += k; }
        l += 5; break;
    case 0x02a96: {                                                                            // a directory: its last variable is behind a distance
        const uint32_t far = num(at + 8, 5); if (!far) { l = 13; break; }
        l = 8 + far; l += num(at + l, 2) * 2 + 4; const size_t k = objectSize(n, at + l, g49, deep + 1); if (!k) return 0; l += k; break;
    }
    case 0x0263a: l = 5; l += num(at + l, 5); l += num(at + l, 5); break;
    case 0x02660: l = 5; for (int i = 0; i < 4; i++) l += num(at + l, 5); break;
    case 0x02614: case 0x026d5: case 0x026fe: case 0x029e8: case 0x02a0a: case 0x02a2c: case 0x02a4e: case 0x02b1e: case 0x02b40: case 0x02b62: case 0x02b88:
    case 0x02bcc: case 0x02bee: case 0x02c10: case 0x02dcc: l = 5 + num(at + 5, 5); break;
    default: l = 5;                                                                            // an address in the ROM
    }
    return at + l <= n.size() ? l : 0;
}
}
bool Hp48Core::press(char c, uint8_t* rows)
{
    const int k = uint8_t(c) & 0x7f;
    if (uint8_t(c) == 0xff) { rows[10] |= 1; const int f3 = m_kind == G49 ? 42 : 67; rows[f3 >> 3] |= uint8_t(1 << (f3 & 7)); }     // ON with the third menu key
    else if (uint8_t(c) >= 0x80) rows[k >> 3] |= uint8_t(1 << (k & 7));
    return true;
}
bool Hp48Core::ready() { return m_still > 20; }

// its memory: temporary objects, the return stack, free room, and the stack with the addresses of what's on it
bool Hp48Core::push(const std::vector<uint8_t>& n, std::string& error)
{
    const uint32_t top = m_kind == SX ? 0x7056f : 0x806ee, avail = m_kind == SX ? 0x7066e : m_kind == GX ? 0x807ed : 0x80e9b;
    const uint32_t a = peek(top, 5), b = peek(top + 5, 5), c = peek(top + 10, 5), len = uint32_t(n.size()) + 6;
    if (a > b || b > c || c < (m_kind == SX ? 0x70000u : 0x80000u)) { error = "The calculator is busy: try again in a moment"; return false; }
    if (b + len + 100 > c) { error = "Not enough memory: this needs " + std::to_string(n.size() / 2048 + 1) + " KB, and " + std::to_string((c - b) / 2048) + " KB are free"; return false; }
    std::vector<uint8_t> keep(b - a); for (uint32_t i = 0; i < b - a; i++) keep[i] = read(a + i);
    for (uint32_t i = 0; i < b - a; i++) satWrite(a + len + i, keep[i]);
    poke(top, a + len, 5); poke(top + 5, b + len, 5);
    satWrite(a, 0); for (uint32_t i = 0; i < n.size(); i++) satWrite(a + 1 + i, n[i]);
    poke(a + len - 5, len, 5);
    poke(c - 5, a + 1, 5); poke(top + 10, c - 5, 5); poke(avail, (c - 5 - (b + len)) / 5, 5);
    return true;
}
bool Hp48Core::store(std::string& error)
{
    const auto n = std::move(m_waiting); m_waiting.clear();
    if (!push(n, error)) return false;
    const int g = m_kind == G49; uint32_t prolog = 0; for (int i = 4; i >= 0; i--) prolog = prolog << 4 | n[size_t(i)];
    std::string t = std::string(1, keyChar(80)) + "\x02\x02";                       // ON shows the stack
    if (prolog == 0x02b40) {                                        // a library: into port 0, and it wants a restart
        t += keyChar(DIGITS[g][0]); t += keyChar(g ? 15 : 52); t += "\x02\x04\x03"; t += "\xff";
    } else {
        if (g) t += keyChar(57);
        t += keyChar(g ? 22 : 4); t += std::string(2, keyChar(g ? 59 : 29));
        for (char c : m_name) t += keyChar(c >= 'A' ? LETTERS[g][c - 'A'] : DIGITS[g][c - '0']);
        t += keyChar(g ? 0 : 36); t += "\x02\x02"; t += keyChar(g ? 15 : 52); t += "\x02\x04\x03"; t += keyChar(g ? 23 : 58);
    }
    type(t, 10);
    return true;
}

bool Hp48Core::mediaInsert(int drive, const std::string& path, std::string& error)
{
    std::ifstream f(path, std::ios::binary);
    std::vector<uint8_t> d((std::istreambuf_iterator<char>(f)), {});
    if (drive == 8) {                                               // where it was left
        if (d.size() < 100 || !loadState(d)) return true;
        h.length = h.at = 0; std::memset(h.keys, 0, sizeof(h.keys)); std::memset(h.typed, 0, sizeof(h.typed));
        return true;
    }
    if (d.size() < 13) { error = "The file couldn't be read"; return false; }
    const std::string head(d.begin(), d.begin() + 8);
    if (head.compare(0, 4, "%%HP") == 0) { error = "This is a program as text. PocketPlug takes them in the calculator's own form, which begins with HPHP48 or HPHP49"; return false; }
    if (head.compare(0, 7, "HPHP48-") && head.compare(0, 7, "HPHP49-")) { error = "Not a program for this calculator: they begin with HPHP48 or HPHP49"; return false; }
    if (head[5] == '9' && m_kind != G49) { error = "This program is for the HP 49G"; return false; }
    if (head[5] == '8' && m_kind == G49) { error = "This program is for the HP 48"; return false; }
    m_waiting.resize((d.size() - 8) * 2);
    for (size_t i = 8; i < d.size(); i++) { m_waiting[(i - 8) * 2] = d[i] & 15; m_waiting[(i - 8) * 2 + 1] = d[i] >> 4; }
    if (m_waiting.size() + 400 > m_ram.size() + (m_kind == SX && m_s.card ? 262144 : 0)) { m_waiting.clear(); error = "This program is bigger than the calculator's memory"; return false; }
    // exactly the object: what follows it in the file would upset the calculator's memory
    const size_t size = objectSize(m_waiting, 0, m_kind == G49);
    if (size <= 5) { m_waiting.clear(); error = "The file is damaged or not complete"; return false; }
    m_waiting.resize(size);
    // a name for it
    m_name.clear(); const size_t at = path.find_last_of('/');
    for (char c : path.substr(at == std::string::npos ? 0 : at + 1)) { if (c == '.') break; if (c >= 'a' && c <= 'z') c = char(c - 32); if (m_name.size() < 8 && ((c >= 'A' && c <= 'Z') || (c >= '0' && c <= '9' && !m_name.empty()))) m_name += c; }
    if (m_name.empty()) m_name = "GAME";
    return true;
}
bool Hp48Core::mediaSave(int drive, const std::string& path)
{
    if (drive != 8) return false;
    std::vector<uint8_t> v; saveState(v);
    std::ofstream f(path, std::ios::binary);
    return bool(f.write(reinterpret_cast<const char*>(v.data()), long(v.size())));
}

// its clock: the time of the next event, in 1/8192 seconds since the year 0, less what the timer still has to go
void Hp48Core::setClock()
{
    const uint32_t at = m_kind == SX ? 0x70052 : 0x80058;
    auto crc = [&]() { uint16_t w = 0; for (uint32_t i = 0; i < 13; i++) w = uint16_t((w >> 4) ^ (((w ^ read(at + i)) & 15) * 0x1081)); return w; };
    auto get = [&](uint32_t a) { int64_t v = 0; for (int i = 12; i >= 0; i--) v = v << 4 | read(a + uint32_t(i)); return v; };
    auto put = [&](uint32_t a, int64_t v) { for (uint32_t i = 0; i < 13; i++, v >>= 4) satWrite(a + i, uint8_t(v & 15)); };
    const int64_t next = get(at);
    if (!next || crc() != peek(at + 13, 4)) return;
    const int64_t by = (m_clock + int64_t(719163 + 365) * 86400) * 8192 - (next - int64_t(m_s.timer2));
    m_clock = 0;
    if (std::abs(by) < 2 * 8192) return;
    const int64_t off = get(at + 17);
    put(at, next + by); poke(at + 13, crc(), 4); if (off) put(at + 17, off + by);
}
