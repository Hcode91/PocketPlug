// PocketPlug - HP-85 and HP-86B: see hp80.h
// SPDX-License-Identifier: BSD-3-Clause
#include "hp80.h"
#include <fstream>

namespace {
// rows 0 - 9 of the keyboard: without and with SHIFT, as in MAME
const uint8_t KEYS[80][2] = {
    { 0xa2, 0xac }, { 0xa1, 0xa5 }, { 0x83, 0x87 }, { 0x82, 0x86 }, { 0x81, 0x85 }, { 0x80, 0x84 }, { 0x96, 0x60 }, { 0xff, 0xff },
    { 0x38, 0x2a }, { 0x37, 0x26 }, { 0x36, 0x5e }, { 0x35, 0x25 }, { 0x34, 0x24 }, { 0x33, 0x23 }, { 0x32, 0x40 }, { 0x31, 0x21 },
    { 0x49, 0x69 }, { 0x55, 0x75 }, { 0x59, 0x79 }, { 0x54, 0x74 }, { 0x52, 0x72 }, { 0x45, 0x65 }, { 0x57, 0x77 }, { 0x51, 0x71 },
    { 0x4b, 0x6b }, { 0x4a, 0x6a }, { 0x48, 0x68 }, { 0x47, 0x67 }, { 0x46, 0x66 }, { 0x44, 0x64 }, { 0x53, 0x73 }, { 0x41, 0x61 },
    { 0x4d, 0x6d }, { 0x4e, 0x6e }, { 0x42, 0x62 }, { 0x56, 0x76 }, { 0x43, 0x63 }, { 0x58, 0x78 }, { 0x5a, 0x7a }, { 0x20, 0x20 },
    { 0x2c, 0x3c }, { 0x2e, 0x3e }, { 0x2f, 0x3f }, { 0x8e, 0x90 }, { 0x8d, 0x8d }, { 0x2b, 0x7f }, { 0x2d, 0x7d }, { 0x2a, 0x7e },
    { 0x4c, 0x6c }, { 0x3b, 0x3a }, { 0x27, 0x22 }, { 0x9a, 0x9a }, { 0x94, 0x95 }, { 0xff, 0xff }, { 0x2a, 0x7e }, { 0x2f, 0x7b },
    { 0x4f, 0x6f }, { 0x50, 0x70 }, { 0x28, 0x5b }, { 0x29, 0x5d }, { 0x8f, 0xad }, { 0xa0, 0x92 }, { 0x29, 0x8c }, { 0xff, 0xff },
    { 0x39, 0x28 }, { 0x30, 0x29 }, { 0x2d, 0x5f }, { 0x3d, 0x2b }, { 0x5c, 0x7c }, { 0x99, 0x9b }, { 0x28, 0x8b }, { 0x5e, 0xa6 },
    { 0x9c, 0x93 }, { 0x9d, 0x89 }, { 0xa3, 0xa3 }, { 0xa4, 0xa8 }, { 0x9f, 0x9e }, { 0xaa, 0x88 }, { 0xa9, 0x91 }, { 0x8a, 0x8a }
};
const uint8_t VECTORS[11] = { 0x04, 0x12, 0x08, 0x0a, 0x0c, 0x0e, 0x10, 0x10, 0x10, 0x10, 0x00 };
constexpr char WAIT = 1;                                    // in what is typed: until the drives have been quiet for a second
constexpr size_t SERVICE = 0x69;                            // (octal 100151)
constexpr size_t DISK = 70 * 16 * 256;
bool lif(const std::vector<uint8_t>& d) { return d.size() >= 4096 && d[0] == 0x80 && d[1] == 0; }
}

Hp80Core::Hp80Core(Kind k) : HomeCore("HP80"), m_kind(k), m_cpu(*this), m_frame(size_t(frameWidth() * frameHeight()), 0xff000000) { m_cpu.device_reset(); }

bool Hp80Core::load(const std::vector<RomFile>& roms, std::string& error)
{
    const bool a = m_kind == HP85; int got = 0;
    for (auto& r : roms) {
        const auto& d = r.data; const std::string& n = r.name;
        if (d.size() == 0x2000 && n.size() == 11 && !n.compare(0, 6, "romsys") && n[6] >= '1' && n[6] <= '3') { std::copy(d.begin(), d.end(), m_sys + 0x2000 * (n[6] - '1')); got |= 1 << (n[6] - '1'); }
        else if (d.size() == 0x2000 && n == "rom000.bin") { m_opt[0] = d; got |= 8; }
        else if (d.size() == 0x2000 && d[0] && ((d[0] ^ d[1]) == 0xff || ((d[0] + d[1]) & 0xff) == 0)) { m_opt[d[0]] = d; if (d[0] == 1) got |= 32; }      // its number, and that turned round (HP-85) or negative (HP-86)
        else if (n == "chrgen.bin" && d.size() == (a ? 0x400u : 0x500u)) { std::copy(d.begin(), d.end(), m_font); got |= 16; }
        else if (n == "prt_chrgen.bin" && d.size() == 0x400) { std::copy(d.begin(), d.end(), m_printFont); got |= 32; }
        else if (n == "1820-2437.bin" && d.size() == 0x800) m_hpib.rom(d);
    }
    if (got != 63) { error = a ? "Missing ROMs of hp85.zip" : "Missing ROMs of hp86b.zip"; return false; }
    if (!a && !m_hpib.present) { error = "Missing 1820-2437.bin (from hp82937.zip)"; return false; }
    m_ram.assign(a ? 0x7f00 : 0x80000, 0); m_low = 0x7f00; m_video.assign(0x4000, 0);
    reset();
    return true;
}

void Hp80Core::reset()
{
    const uint8_t lock = m_s.lock;
    fresh(); m_s = State(); m_s.lock = lock;
    std::fill(m_ram.begin(), m_ram.end(), uint8_t(0));
    m_s.topAcked = m_s.topPending = NONE; m_s.kbFree = 1; m_s.code = 0xff; m_s.bank = 0xff;
    m_s.crtSts = m_kind == HP85 ? 0x7c : 0x06; m_s.crtCtl = 6; m_s.prtAt = 192; m_s.prtSts = 0x81; m_s.videoAt = m_s.printAt = ~0ull; m_s.paperAge = 100000;
    m_s.tickAt = HZ / 1000; m_s.keyAt = HZ / 100;
    m_cpu.m_icount = 0; static_cast<CapricornState&>(m_cpu) = CapricornState();
    m_hpib.reset(); m_tape2.reset();
    m_cpu.device_reset();
    m_text.clear(); m_at = 0; m_pause = 0;
}

void Hp80Core::start() { reset(); if (!m_quiet && !m_first.empty()) { m_text = m_first; m_at = 0; m_pause = 120; } }

void Hp80Core::blocks(Blocks& b)
{
    b.push_back({ static_cast<CapricornState*>(&m_cpu), sizeof(CapricornState) }); b.push_back({ &m_s, sizeof(m_s) }); b.push_back({ m_ram.data(), m_ram.size() }); b.push_back({ m_video.data(), m_video.size() });
    b.push_back({ &m_hpib.x, sizeof(m_hpib.x) }); b.push_back({ &m_hpib.mcu().s, sizeof(Mcs48::State) }); b.push_back({ &m_hpib.drive.s, sizeof(AmigoDrive::State) }); b.push_back({ &m_hpib.drive.out, sizeof(AmigoDrive::Lines) });
    b.push_back({ &m_tape2.s, sizeof(HpTape::State) });
}

// ---- interrupts: 0 keyboard, 2 - 5 timers, 6 - 9 cards ----
uint8_t Hp80Core::capIntack()
{
    if (m_s.topPending < NONE) m_s.acked |= uint16_t(1 << m_s.topPending);
    m_s.topAcked = m_s.topPending; line();
    return VECTORS[m_s.topPending];
}
void Hp80Core::line() { m_cpu.setIrq(m_s.global && m_s.topPending < m_s.topAcked); }
void Hp80Core::sortIrqs()
{
    auto top = [](int v) { int i = 0; while (i < NONE && !(v >> i & 1)) i++; return uint8_t(i); };
    m_s.topPending = top(m_s.en & m_s.serv); m_s.topAcked = top(m_s.acked); line();
}
void Hp80Core::irq(int n, bool on) { m_s.serv = uint16_t(on ? m_s.serv | 1 << n : m_s.serv & ~(1 << n)); sortIrqs(); }
void Hp80Core::irqEnable(int n, bool on) { m_s.en = uint16_t(on ? m_s.en | 1 << n : m_s.en & ~(1 << n)); sortIrqs(); }
void Hp80Core::release(int n) { if (m_s.acked >> n & 1) { m_s.acked &= uint16_t(~(1 << n)); sortIrqs(); } }

// ---- memory ----
uint8_t Hp80Core::capRead(uint16_t a) { return a < 0x6000 ? m_sys[a] : a < 0x8000 ? optional(a) : a < 0xff00 ? ram(a) : io(a); }
void Hp80Core::capWrite(uint16_t a, uint8_t d) { if (a >= 0xff00) io(a, d); else if (a >= 0x8000) m_ram[a - 0x8000u] = d; }

uint8_t Hp80Core::io(uint16_t a)
{
    switch (a & 0xff) {
    case 0x02: return uint8_t((m_s.en & 1) | m_s.kbPressed << 1 | (m_s.held[10] & 1) << 3 | m_s.global << 7);
    case 0x03: return m_s.code;
    case 0x0a: return uint8_t((m_s.en >> 2 & 15) | (m_s.now < m_s.busyTo ? 0 : 0x80));
    case 0x0b: { const int i = m_cpu.flatten_burst(); return i < 4 ? m_s.timer[m_s.timerAt].cnt[i] : 0; }
    case 0x40: if (m_s.topAcked == 6) { m_hpib.clearService(); irq(6, false); return 0x58; } return 0xff;
    case 0x58: case 0x59: if (!m_hpib.present) return 0xff; { const uint8_t v = m_hpib.read(a & 1); return v; }
    }
    if (m_kind == HP85) switch (a & 0xff) {
        case 0x06: return m_s.crtSts;
        case 0x07: return m_s.crtIn;
        case 0x08: case 0x09: return m_tape2.read(a & 1);
        case 0x0d: return m_s.chrIn;
        case 0x0e: return m_s.prtSts;
    } else {
        if (a == 0xffc2) return m_s.crtSts;
        if (a == 0xffc3) return m_s.crtIn;
        if (a >= 0xffc8 && a <= 0xffcf) return emc(a);
    }
    return 0xff;
}

void Hp80Core::io(uint16_t a, uint8_t d)
{
    switch (a & 0xff) {
    case 0x00: m_s.global = 1; line(); return;
    case 0x01: m_s.global = 0; line(); return;
    case 0x02:
        if (d & 1) irqEnable(0, true); else if (d & 2) irqEnable(0, false);
        m_s.dac = d >> 5 & 1; m_s.beep = d >> 6 & 1; if (d & 0x80) m_s.flipped ^= 1;
        return;
    case 0x03: if (d == 1) { irq(0, false); m_s.kbFree = 1; release(0); } return;
    case 0x0a: {
        auto& t = m_s.timer[d == 0x0c ? m_s.timerAt : d >> 6];
        if (d == 0x0c) { t.digit = 1; memcpy(t.cnt, t.reg, 4); return; }         // the service ROM's quick test
        const int n = m_s.timerAt = d >> 6;
        if (d & 1) irqEnable(2 + n, false); else if (d & 2) irqEnable(2 + n, true);
        if (d & 4) t.on = 0; else if (d & 8) t.on = 1;
        if (d & 16 || (d & 8 && t.digit)) { t.clear = 1; t.digit = 0; }
        if (d & 32) { irq(2 + n, false); release(2 + n); }
        return; }
    case 0x0b: { const int i = m_cpu.flatten_burst(); if (i < 4) m_s.timer[m_s.timerAt].reg[i] = d; return; }
    case 0x18: m_s.bank = d; return;
    case 0x40: m_hpib.inten(); for (int i = 6; i < 10; i++) irqEnable(i, true); m_s.acked &= 0x3f; sortIrqs(); return;
    case 0x58: case 0x59: if (m_hpib.present) m_hpib.write(a & 1, d); return;
    }
    if (m_kind == HP85) switch (a & 0xff) {
        case 0x04: case 0x05: { uint16_t& v = a & 1 ? m_s.bad : m_s.sad; const int i = m_cpu.flatten_burst(); if (!i) v = uint16_t((v & 0xff00) | d); else if (i == 1) v = uint16_t((v & 0xff) | d << 8); return; }
        case 0x06: m_cpu.flatten_burst(); m_s.crtCtl = d; if (!(d & 1)) return; m_s.crtSts = uint8_t((m_s.crtSts & 0xfe) | 0x80); m_s.videoAt = m_s.now + videoWait() + 6; return;
        case 0x07: m_cpu.flatten_burst(); m_s.crtOut = d; m_s.crtSts = uint8_t((m_s.crtSts & 0xfe) | 0x80); m_s.videoAt = m_s.now + videoWait() + 6; return;
        case 0x08: case 0x09: m_tape2.write(a & 1, d); return;
        case 0x0c:
            if (!d) { memset(m_s.line, 0, sizeof(m_s.line)); m_s.prtAt = 0; print(); }
            else { m_s.prtLen = d; if (!(m_s.prtCtl & 0x80)) m_s.prtAt = 0; }
            return;
        case 0x0d: m_s.chrOut = d; return;
        case 0x0e:
            m_s.prtCtl = d; m_s.prtSts |= 1;
            if (d & 0x20) { m_s.chrIn = printFont(m_s.chrOut, d & 7); m_s.prtSts |= 0x40; } else m_s.prtSts &= uint8_t(~0x40);
            if (d & 0x80) m_s.prtAt = 0;
            return;
        case 0x0f:
            m_cpu.flatten_burst();
            if (m_s.prtAt < 192) { m_s.line[m_s.prtAt++] = d; if (m_s.prtAt == 192 || (!(m_s.prtCtl & 0x80) && m_s.prtAt >= m_s.prtLen)) { print(); m_s.prtAt = 192; } }
            return;
    } else {
        if (a == 0xffc0 || a == 0xffc1) { uint16_t& v = a & 1 ? m_s.bad : m_s.sad; const int i = m_cpu.flatten_burst(); if (!i) v = uint16_t((v & 0xff00) | d); else if (i == 1) v = uint16_t(((v & 0xff) | d << 8) & 0x3fff); }
        else if (a == 0xffc2) { m_s.crtSts = uint8_t((m_s.crtSts & 0x11) | (d & 0xee)); if (d & 1) { m_s.crtSts |= 1; m_s.readRq = 1; m_s.videoAt = m_s.now + videoWait() + 2; } }
        else if (a == 0xffc3) { m_s.crtIn = d; m_s.crtSts |= 1; m_s.readRq = 0; m_s.videoAt = m_s.now + videoWait() + 2; }
        else if (a == 0xffc4) m_s.runLight = !(d & 1);
        else if (a >= 0xffc8 && a <= 0xffcf) emc(a, d);
    }
}

// ---- the HP-86's memory controller: two pointers of 24 bits ----
uint8_t Hp80Core::emc(uint16_t a)
{
    const int i = m_cpu.flatten_burst();
    if (m_s.emc == 2) { uint32_t& p = ptr(); const uint32_t at = p++ - 0x8000u; return at < m_ram.size() ? m_ram[at] : 0xff; }
    m_s.mode = a & 7;
    if (m_s.lmard) { if (!i) return 0xc8; if (i == 1) { m_s.emc = 1; if (m_s.mode & 1) back(); } return 0xff; }
    return i < 3 ? uint8_t(ptr() >> (8 * i)) : 0xff;
}
void Hp80Core::emc(uint16_t a, uint8_t d)
{
    const int i = m_cpu.flatten_burst();
    if (m_s.emc == 2) { const uint32_t at = ptr()++ - 0x8000u; if (at < m_ram.size()) m_ram[at] = d; return; }
    m_s.mode = a & 7;
    if (i < 3) { uint32_t& p = ptr(); p = (p & ~(0xffu << 8 * i)) | uint32_t(d) << 8 * i; }
}
void Hp80Core::capLma(bool lmard)
{
    m_s.lmard = lmard;
    if (m_s.emc == 1) m_s.emc = 2; else if (m_s.emc == 2) { if (!(m_s.mode & 2)) back(); m_s.emc = 0; }
}
void Hp80Core::capOpcode(uint8_t op) { if ((op & 0xc0) == 0x40) m_s.disp = uint8_t(op & 0x20 ? 8 - (op & 7) : 2 - (op & 1)); m_s.mult = op & 1; }

// ---- the screen's memory: free while nothing is shown ----
uint64_t Hp80Core::videoWait() const
{
    const uint64_t t = m_s.now - m_s.frameAt;
    if (m_kind == HP85) { const uint64_t shown = 7488; return m_s.crtCtl & 6 || t >= shown ? 0 : shown - t; }
    const int x = int(t * 1000 % 39200) / 1000;
    return m_s.crtSts & 6 || t >= 9408 || x >= 32 ? 0 : uint64_t(32 - x);
}
uint8_t Hp80Core::vget(uint16_t a, uint16_t mask) const { const int i = a / 2 & 0x1fff & mask; return a & 1 ? uint8_t(m_video[size_t(i)] << 4 | m_video[size_t((i + 1) & mask)] >> 4) : m_video[size_t(i)]; }
void Hp80Core::vput(uint16_t a, uint16_t mask, uint8_t d)
{
    const int i = a / 2 & 0x1fff & mask;
    if (a & 1) { uint8_t& p = m_video[size_t(i)]; p = uint8_t((p & 0xf0) | d >> 4); uint8_t& q = m_video[size_t((i + 1) & mask)]; q = uint8_t((q & 15) | d << 4); } else m_video[size_t(i)] = d;
}
void Hp80Core::videoDone()
{
    m_s.videoAt = ~0ull;
    if (m_kind == HP85) {
        const uint16_t mask = m_s.crtCtl & 0x80 ? 0x1fff : 0x7ff;
        if (m_s.crtCtl & 1) { m_s.crtIn = vget(m_s.bad, mask); m_s.crtCtl &= uint8_t(~1); m_s.crtSts |= 1; } else vput(m_s.bad, mask, m_s.crtOut);
        m_s.bad = uint16_t(m_s.bad + 2); m_s.crtSts &= 0x7f;
    } else {
        if (m_s.readRq) { m_s.readRq = 0; m_s.crtIn = m_video[m_s.bad & 0x3fff]; } else m_video[m_s.bad & 0x3fff] = m_s.crtIn;
        m_s.crtSts &= uint8_t(~1); if (++m_s.bad >= videoLimit()) m_s.bad = 0;
    }
}

// ---- the thermal printer: eight needles go over the paper ----
void Hp80Core::print()
{
    const bool dots = m_s.prtCtl & 0x80; const int rows = dots ? 8 : 10;
    memmove(m_s.paper, m_s.paper[rows], size_t(72 - rows) * 28); memset(m_s.paper[72 - rows], 0, size_t(rows) * 28);
    auto burn = [&](int x, uint8_t c) { if (x < 224) for (int y = 0; y < 8; y++) if (c << y & 0x80) m_s.paper[72 - rows + y][x >> 3] |= uint8_t(0x80 >> (x & 7)); };
    if (dots) for (int i = 0; i < 192; i++) burn(16 + i, m_s.line[i]);
    else for (int i = 0; i < m_s.prtAt && i < 32; i++) for (int k = 0; k < 7; k++) burn(i * 7 + k, printFont(m_s.line[i], k));
    m_s.paperAge = 0; m_s.prtSts &= uint8_t(~1); m_s.printAt = m_s.now + HZ / 2;
}

// ---- a thousand times a second ----
void Hp80Core::clockTick()
{
    for (int n = 0; n < 4; n++) {
        auto& t = m_s.timer[n];
        if (t.clear) { t.clear = 0; memset(t.cnt, 0, 4); continue; }
        if (!t.on) continue;
        if (t.digit) {
            while (t.digit < 9) {
                uint8_t& b = t.cnt[(t.digit - 1) / 2]; bool borrow = false;
                if (t.digit & 1) { if (b & 15) b--; else { b = uint8_t((b & 0xf0) | 9); borrow = true; } } else if (b & 0xf0) b = uint8_t(b - 0x10); else { b = 0x99; borrow = true; }
                if (!borrow) break;
                if (++t.digit == 9) irq(2 + n, true);
            }
            continue;
        }
        for (int i = 0; i < 4; i++) { uint8_t& b = t.cnt[i]; if ((++b & 15) <= 9) break; b = uint8_t(b + 6); if (b < 0xa0) break; b = uint8_t(b + 0x60); }
        if (!memcmp(t.cnt, t.reg, 4)) { memset(t.cnt, 0, 4); irq(2 + n, true); }
    }
    m_s.busyTo = m_s.now + 78;
}

void Hp80Core::keyEvent(int code, bool down)
{
    if (code < 0 || code > 82) return;
    if (code == 81) { if (down) m_s.lock ^= 1; return; }
    uint8_t& b = m_s.held[code >> 3]; const uint8_t bit = uint8_t(1 << (code == 82 ? 1 : code & 7)); b = uint8_t(down ? b | bit : b & ~bit);
}

void Hp80Core::keyboard()
{
    uint8_t any = 0;
    for (int r = 0; r < 10; r++) any |= m_s.held[r];
    // it has started when it listens to the keyboard and shows something; a key waits its turn in the service word
    const bool listens = m_s.global && m_s.en & 1 && !(m_kind == HP85 ? m_s.crtCtl & 6 : m_s.crtSts & 6);
    if (!listens && m_text.size() && !m_at) m_pause = 60;
    if (m_s.kbFree) {
        int k = -1;
        for (int r = 0; r < 10 && k < 0; r++) if (const int n = m_s.held[r] & ~m_s.was[r]) for (int i = 7; i >= 0; i--) if (n >> i & 1) { k = r * 8 + i; break; }
        if (k >= 0 && KEYS[k][0] != 0xff) {
            const uint8_t c = KEYS[k][0]; const bool letter = c >= 'A' && c <= 'Z';
            bool shift = m_s.held[10] & 1; if (letter) shift = shift ^ m_s.lock ^ m_s.flipped;
            uint8_t v = KEYS[k][shift]; if (m_s.held[10] & 2 && ((letter ? c : v) & 0xe0) == 0x40) v &= 0x1f;
            keyCode(v); m_text.clear();
        } else if (m_at < m_text.size() && m_pause <= 0 && (m_kind != HP85 || !(m_ram[SERVICE] & 1))) {
            const char c = m_text[m_at++];
            if (c == WAIT) { if (m_idle < 60) { m_at--; m_pause = 5; } else m_pause = 10; }
            else { keyCode(c == '\r' ? 0x9a : uint8_t(c)); m_pause = c == '\r' ? 40 : m_kind == HP85 ? 3 : 14; }
        }
    }
    if (m_pause > 0) m_pause--;
    m_s.kbPressed = any != 0;
    memcpy(m_s.was, m_s.held, 10);
}

void Hp80Core::events(int cycles)
{
    m_s.now += uint64_t(cycles);
    if (m_s.now >= m_s.videoAt) videoDone();
    if (m_s.now >= m_s.tickAt) { m_s.tickAt += HZ / 1000; clockTick(); }
    if (m_s.now >= m_s.keyAt) { m_s.keyAt += HZ / 100; keyboard(); }
    if (m_s.now >= m_s.printAt) { m_s.printAt = ~0ull; m_s.prtSts |= 1; }
    if (m_kind == HP85) m_tape2.step(cycles);
    if (m_hpib.present) { m_hpib.step(cycles); if (m_hpib.irq() != bool(m_s.serv >> 6 & 1)) irq(6, m_hpib.irq()); }
    constexpr double PER = double(HZ) / 44100;
    while (double(m_s.now) >= m_s.soundAt) {
        m_s.soundAt += PER; m_s.tone += float(HZ / 512.0 / 44100); if (m_s.tone >= 1) m_s.tone -= 1;
        mix((m_s.beep && m_s.tone < 0.5f ? 7000.f : 0.f) + (m_s.dac ? 7000.f : 0.f), 1);
    }
}

void Hp80Core::frame()
{
    const uint64_t shown = m_kind == HP85 ? 7488 : 9408, whole = m_kind == HP85 ? 9984 : 10232, t0 = m_s.frameAt;
    if (m_kind == HP85) m_s.crtSts |= 2; else m_s.crtSts &= uint8_t(~0x10);
    bool drawn = false;
    while (m_s.now < t0 + whole) {
        if (!drawn && m_s.now >= t0 + shown) { drawn = true; if (m_kind == HP85) m_s.crtSts &= uint8_t(~2); else m_s.crtSts |= 0x10; draw(); }
        events(m_hpib.halt() ? 4 : m_cpu.step());
    }
    m_s.frameAt = t0 + whole;
    if (m_tape2.moving()) { const uint8_t o = m_tape2.s.op; (o > 1 ? h.writing : h.running) = 0; }
    if (m_hpib.drive.s.lamp) h.running = 0;
    m_idle = m_tape2.moving() || m_hpib.drive.s.lamp ? 0 : m_idle + 1;
    if (m_at < m_text.size()) h.running = 0;                 // typing goes as fast as the phone
    if (m_s.paperAge < 100000) m_s.paperAge++;
}

void Hp80Core::draw()
{
    const uint32_t LIT[3] = { m_kind == HP85 ? 0xffe4ecf4 : 0xff3fe86a, 0xff3fe86a, 0xffffb43c }; const uint32_t black = 0xff0a0c0b;
    uint32_t on = LIT[m_ink % 3], off = black; uint32_t* o = m_frame.data();
    if (m_kind == HP85) {
        if (m_s.crtCtl & 6) std::fill(m_frame.begin(), m_frame.end(), black);
        else {
            uint16_t a = m_s.sad;
            if (m_s.crtCtl & 0x80) { for (int i = 0; i < 192 * 32; i++, a = uint16_t(a + 2)) { const uint8_t p = vget(a, 0x1fff); for (int x = 0; x < 8; x++) *o++ = p << x & 0x80 ? on : off; } }
            else for (int r = 0; r < 16; r++) for (int c = 0; c < 32; c++, a = uint16_t(a + 2)) {
                const uint8_t ch = vget(a, 0x7ff);
                for (int y = 0; y < 12; y++) { const uint8_t p = y < 8 ? m_font[(ch & 0x7f) * 8 + y] : ch & 0x80 && (y == 9 || y == 10) ? 0xfe : 0; for (int x = 0; x < 8; x++) o[(r * 12 + y) * 256 + c * 8 + x] = p << x & 0x80 ? on : off; }
            }
        }
        // the paper, for a while after something was printed
        if (m_s.paperAge < 400 || (m_paperStays && m_s.paperAge < 100000)) {
            const int up = std::min(76, 8 + m_s.paperAge * 6); uint32_t* f = m_frame.data();
            for (int y = 192 - up; y < 192; y++) for (int x = 10; x < 246; x++) {
                const int py = y - (192 - up) - 4, px = x - 16;
                f[y * 256 + x] = py < 0 ? 0xffb9bcc0 : py < 72 && px >= 0 && px < 224 && m_s.paper[py][px >> 3] << (px & 7) & 0x80 ? 0xff23305a : 0xfff1f0ea;
            }
        }
        return;
    }
    if (m_s.crtSts & 6) { std::fill(m_frame.begin(), m_frame.end(), black); return; }
    if (m_s.crtSts & 0x20) std::swap(on, off);
    const int limit = videoLimit();
    if (m_s.crtSts & 0x80) {
        const int left = m_s.crtSts & 0x40 ? 48 : 120; int a = 0x10e0; std::fill(m_frame.begin(), m_frame.end(), off);
        for (int y = 0; y < 240; y++) for (int x = left; x < 640 - left; x += 8) { const uint8_t p = m_video[size_t(a)]; if (++a >= limit) a = 0; for (int k = 0; k < 8; k++) o[y * 640 + x + k] = p << k & 0x80 ? on : off; }
        return;
    }
    const int rows = m_s.crtSts & 8 ? 24 : 16, lines = 240 / rows; int a = m_s.sad;
    for (int r = 0; r < rows; r++) for (int c = 0; c < 80; c++) {
        const uint8_t ch = m_video[size_t(a & 0x3fff)]; if (++a >= limit) a = 0;
        for (int y = 0; y < lines; y++) { uint8_t p = y < 10 ? m_font[(ch & 0x7f) * 10 + y] : 0; if (ch & 0x80) p = uint8_t(~p); for (int x = 0; x < 8; x++) o[(r * lines + y) * 640 + c * 8 + x] = p << x & 0x80 ? on : off; }
    }
}

// ---- disks, tapes and programs ----
// the BASIC programs in a disk's directory
std::vector<std::string> Hp80Core::programs(const std::vector<uint8_t>& d)
{
    std::vector<std::string> v; if (!lif(d)) return v;
    const size_t dir = size_t(d[8] << 24 | d[9] << 16 | d[10] << 8 | d[11]) * 256, n = size_t(d[16] << 24 | d[17] << 16 | d[18] << 8 | d[19]) * 8;
    for (size_t i = 0; i < n && dir + i * 32 + 32 <= d.size(); i++) {
        const uint8_t* e = &d[dir + i * 32]; const int type = e[10] << 8 | e[11];
        if (type == 0xffff) break;
        if (type < 0xe020 || type > 0xe023) continue;
        std::string name(reinterpret_cast<const char*>(e), 10); while (!name.empty() && name.back() == ' ') name.pop_back();
        v.push_back(name);
    }
    return v;
}
void Hp80Core::type80(const std::string& t) { m_text = t; m_at = 0; m_pause = 10; }
void Hp80Core::setOption(int id, int value)
{
    if (id == 10) m_ink = value; else if (id == 11) m_paperStays = value != 0;
    else if (id == 12) { // starts one of them, from a fresh machine
        const auto v = programs(m_hpib.drive.disk[0]); if (value < 0 || size_t(value) >= v.size()) return;
        reset(); type80("MASS STORAGE IS \":D700\"\r\x01LOAD \"" + v[size_t(value)] + "\"\r\x01RUN\r");
    } else HomeCore::setOption(id, value);
}

bool Hp80Core::program(const std::vector<uint8_t>& d, bool run, std::string& error)
{
    std::string t;
    if (HpTape::isImage(d)) {
        if (m_kind != HP85) { error = "The HP-86B has no tape drive."; return false; }
        if (!m_tape2.take(d)) { error = "This tape can't be read."; return false; }
        m_tape2.insert(true, false); m_ownTape = false; t = "CAT\":T\"\r";
    } else if (lif(d)) {
        if (!m_hpib.present || (m_kind == HP85 && m_opt[0xd0].empty())) { error = "Disks need the HP-IB card's ROM (hp82937.zip) and the Mass Storage ROM (mass.zip from hp85_rom)."; return false; }
        auto& k = m_hpib.drive.disk[0]; k = d; k.resize(std::max(DISK, (d.size() + 255) / 256 * 256), 0xff); m_hpib.drive.dirty[0] = false;
        t = "MASS STORAGE IS \":D700\"\r\x01"; std::string a; const auto v = programs(d); for (auto& n : v) if (n == "Autost" || n == "AUTOST") a = n; if (a.empty() && v.size() == 1) a = v[0];
        t += a.empty() ? "CAT\r" : "LOAD \"" + a + "\"\r\x01RUN\r";
    } else {
        size_t odd = 0; for (uint8_t c : d) if ((c < 32 && c != 9 && c != 10 && c != 13) || c > 126) odd++;
        if (d.empty() || d.size() > 400000 || odd * 20 > d.size()) { error = "This is no HP disk (LIF), tape (.hti) or BASIC text."; return false; }
        t = "SCRATCH\r";
        for (uint8_t c : d) { if (c == 10) { if (t.back() != '\r') t += '\r'; } else if (c == 9) t += ' '; else if (c >= 32 && c < 127) t += char(c); }
        if (t.back() != '\r') t += '\r';
        t += "RUN\r";
    }
    m_first = t;
    if (run) start();
    return true;
}

bool Hp80Core::mediaInsert(int drive, const std::string& path, std::string& error)
{
    std::vector<uint8_t> d;
    if (!path.empty()) {
        std::ifstream f(path, std::ios::binary); if (!f && drive != 1 && drive != 5) { error = "Can't read the file"; return false; }
        d.assign(std::istreambuf_iterator<char>(f), {});
    }
    if (drive == 0 || drive == 2) return program(d, drive == 0, error);
    if (drive == 1) {                                       // the user's own tape
        if (m_kind != HP85) return false;
        if (d.empty()) m_tape2.blank(); else if (!m_tape2.take(d)) { error = "This tape can't be read."; return false; }
        m_tape2.insert(true, false); m_tape2.dirty = false; m_ownTape = true; return true;
    }
    if (drive == 4 || drive == 5) {
        auto& k = m_hpib.drive.disk[drive - 4];
        if (d.empty()) { // an empty disk with an empty directory
            k.assign(DISK, 0); memcpy(k.data(), "\x80\0POCKET\0\0\0\2\x10\0\0\0\0\0\0\x0e", 20); std::fill(k.begin() + 512, k.begin() + 512 + 14 * 256, uint8_t(0xff));
        } else if (lif(d)) { k = d; k.resize(std::max(DISK, (d.size() + 255) / 256 * 256), 0xff); } else { error = "This is no HP disk (LIF)."; return false; }
        m_hpib.drive.dirty[drive - 4] = false; return true;
    }
    return false;
}
bool Hp80Core::mediaSave(int drive, const std::string& path)
{
    std::vector<uint8_t> d;
    if ((drive == 1 || drive == 0) && m_tape2.dirty && m_ownTape == (drive == 1)) { d = m_tape2.image(); m_tape2.dirty = false; }
    else if ((drive == 4 || drive == 5) && m_hpib.drive.dirty[drive - 4]) { d = m_hpib.drive.disk[drive - 4]; m_hpib.drive.dirty[drive - 4] = false; }
    else if (!drive && m_hpib.drive.dirty[0]) { d = m_hpib.drive.disk[0]; m_hpib.drive.dirty[0] = false; }
    if (d.empty()) return false;
    std::ofstream f(path, std::ios::binary); f.write(reinterpret_cast<const char*>(d.data()), long(d.size()));
    return bool(f);
}
void Hp80Core::mediaEject(int drive)
{
    if (drive == 4 || drive == 5) m_hpib.drive.disk[drive - 4].clear();
    else { if (drive || !m_ownTape) { m_tape2.insert(false, false); m_tape2.blank(); m_ownTape = false; } if (!drive) m_first.clear(); }
}
int Hp80Core::mediaActivity() { return (m_kind == HP85 && h.running < 10 && m_tape2.moving() ? 1 : 0) | (h.writing < 10 ? 2 : 0) | (m_hpib.drive.s.lamp ? 4 : 0) | m_tape2.percent() << 8; }
