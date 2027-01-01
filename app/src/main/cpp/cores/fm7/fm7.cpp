// PocketPlug - Fujitsu FM-7 and FM77AV. See fm7.h.
// SPDX-License-Identifier: BSD-3-Clause
#include "fm7.h"

namespace {
const uint16_t KEYS[96][7] = {
#include "keys.inc"
};
enum { CTRL = 96, SHIFT, SHIFT2, CAP, GRAPH, KANA, BREAK = 82 };
}

Fm7Core::Fm7Core(bool av) : HomeCore(av ? "F7AV" : "FM71"), m_av(av), m_host(this), m_opn(m_host), m_frame(640 * 400, 0xff000000)
{
    m_main.ctx = m_sub.ctx = this; m_main.rd = mr; m_main.wr = mw; m_sub.rd = sr; m_sub.wr = sw;
    m_hold = 3; m_mods[SHIFT >> 3] = 1 << (SHIFT & 7);
    m_fdc.perByte = CLOCK * 32e-6; m_fdc.disk[0] = &m_disk[0]; m_fdc.disk[1] = &m_disk[1];
    m_opn.set_fidelity(ymfm::OPN_FIDELITY_MIN);
}

bool Fm7Core::load(const std::vector<RomFile>& roms, std::string& error)
{
    std::vector<uint8_t> bas, dos;
    for (auto& r : roms) {
        auto take = [&](const char* n, size_t size, std::vector<uint8_t>& to) { if (r.name == n && r.data.size() == size) to = r.data; };
        take(m_av ? "fbasic30.rom" : "fbasic300.rom", 0x7c00, m_basic);
        take("subsys_c.rom", 0x2800, m_subC); take("kanji.rom", 0x20000, m_kanji);
        take("subsys_a.rom", 0x2000, m_subA); take("subsys_b.rom", 0x2000, m_subB); take("subsyscg.rom", 0x2000, m_cg); take("initiate.rom", 0x2000, m_init);
        take("tl11-11.m152", 0x800, m_boot); take("boot_bas.rom", 0x200, bas); take("boot_dos_a.rom", 0x200, dos);
    }
    if (m_boot.empty() && !bas.empty() && !dos.empty()) { m_boot = bas; m_boot.insert(m_boot.end(), dos.begin(), dos.end()); m_boot.resize(0x800, 0xff); }
    auto need = [&](const std::vector<uint8_t>& v, const char* n) { if (v.empty() && error.empty()) error = std::string("Missing ") + n; };
    error.clear();
    need(m_basic, m_av ? "fbasic30.rom (from fm77av.zip)" : "fbasic300.rom (from fm7.zip)"); need(m_subC, "subsys_c.rom (from fm7.zip)");
    if (m_av) { need(m_init, "initiate.rom (from fm77av.zip)"); need(m_subA, "subsys_a.rom (from fm77av.zip)"); need(m_subB, "subsys_b.rom (from fm77av.zip)"); need(m_cg, "subsyscg.rom (from fm77av.zip)"); }
    else need(m_boot, "boot_bas.rom and boot_dos_a.rom, or tl11-11.m152 (from fm7.zip)");
    if (!error.empty()) return false;
    reset();
    return true;
}

void Fm7Core::reset()
{
    fresh(); m_s = State();
    m_s.basic = !m_dosMode || m_av; m_s.initRom = m_av; m_s.busy = 0x80; m_s.cg = 0; m_s.nmiMask = 0;
    m_s.repeatDelay = 42; m_s.repeatRate = 4; m_s.repeatKey = -1; m_s.timer[0] = m_s.timer[1] = -1; m_s.eLatch = 1; m_s.joySelect = 0xff;
    for (int i = 0; i < 8; i++) m_s.pal[i] = uint8_t(i);
    for (int i = 0; i < 4096; i++) m_s.analog[i] = uint16_t(i);
    std::memset(m_s.shared, 0xff, sizeof(m_s.shared));
    if (m_av) std::copy_n(&m_init[0x1ff0], 16, m_s.vectors); else { m_s.vectors[14] = 0xfe; m_s.vectors[15] = 0; }
    m_ay.reset(); m_opn.reset(); m_fdc.reset();
    m_main.reset(); m_sub.reset(); lines();
}

void Fm7Core::setOption(int id, int value)
{
    if (id == 7) m_dosMode = value != 0;
    else if (id == 9) m_stop = value != 0;
    else if (id == 20 || id == 21) {
        const int n = id - 20; std::string e;
        if (m_file[n].empty() || value < 0 || value >= D88Disk::count(m_file[n])) return;
        m_which[n] = value; m_disk[n].load(m_file[n], value, e);
    }
    else HomeCore::setOption(id, value);
}

// ---- interrupts ----
void Fm7Core::lines()
{
    m_main.setIrq((m_s.timerIrq && m_s.irqMask & 4) || (m_s.keyIrq && m_s.irqMask & 1) || (m_fdc.s.intrq && m_s.irqMask & 0x10) || m_s.opnIrq);
    m_main.setFirq(m_s.attn || m_s.breakIrq);
    m_sub.setIrq(m_s.cancel); m_sub.setFirq(m_s.keyIrq && !(m_s.irqMask & 1));
}

// ---- the processor for the programs ----
// what an address below FC00 is: the place in m_s.main, 100000 + in the picture's processor's memory, 200000 + in the BASIC ROM, 300000 + in the first ROM
uint32_t Fm7Core::place(uint16_t a) const
{
    if (!m_av) return m_s.basic && a >= 0x8000 ? 0x200000u + (a - 0x8000u) : 0x20000u + a;
    if (m_s.mode & 0x40 && a >= 0x7c00 && a < 0x8000) return uint16_t((m_s.window << 8) + a);
    const uint32_t p = m_s.mode & 0x80 ? uint32_t(m_s.mmr[m_s.segment][a >> 12] & 0x3f) << 12 | (a & 0xfff) : 0x30000u | a;
    if (p >= 0x10000 && p < 0x20000) return 0x100000 | (p & 0xffff);
    if (p >= 0x36000 && p < 0x38000 && m_s.initRom) return 0x300000 | (p & 0x1fff);
    if (p >= 0x38000 && p < 0x3fc00 && m_s.basic) return 0x200000 + (p - 0x38000);
    return p < 0x10000 ? p : p - 0x10000;
}

uint8_t Fm7Core::mainRead(uint16_t a)
{
    if (a >= 0xfc00) {
        if (a < 0xfc80) return m_s.resident[a & 0x3ff];
        if (a < 0xfd00) return m_s.halt ? m_s.shared[a & 0x7f] : 0xff;
        if (a < 0xfe00) return ioRead(a & 0xff);
        if (a >= 0xfff0) return m_s.initRom ? m_init[0x1ff0 | (a & 15)] : m_s.vectors[a & 15];
        return !m_av && a < 0xffe0 ? m_boot[(m_dosMode ? 0x200 : 0) + (a - 0xfe00)] : m_s.resident[a & 0x3ff];
    }
    const uint32_t p = place(a);
    if (p < 0x30000) return m_s.main[p];
    if (p < 0x200000) return subRead(uint16_t(p));
    return p < 0x300000 ? m_basic[p - 0x200000] : m_init[p & 0x1fff];
}
void Fm7Core::mainWrite(uint16_t a, uint8_t d)
{
    if (a >= 0xfc00) {
        if (a < 0xfc80) m_s.resident[a & 0x3ff] = d;
        else if (a < 0xfd00) { if (m_s.halt) m_s.shared[a & 0x7f] = d; }
        else if (a < 0xfe00) ioWrite(a & 0xff, d);
        else if (a >= 0xfff0) m_s.vectors[a & 15] = d;
        else if (a >= 0xffe0 || (m_av && m_s.mode & 1)) m_s.resident[a & 0x3ff] = d;
        return;
    }
    const uint32_t p = place(a);
    if (p < 0x30000) m_s.main[p] = d;
    else if (p < 0x200000) subWrite(uint16_t(p), d);
    else m_s.main[p < 0x300000 ? 0x28000 + (p - 0x200000) : 0x26000 + (p & 0x1fff)] = d;       // the RAM under the ROMs
}

uint8_t Fm7Core::ioRead(int r)
{
    switch (r) {
    case 0x00: return uint8_t((m_s.code >> 1 & 0x80) | 0x7f);
    case 0x01: m_s.keyIrq = 0; lines(); return uint8_t(m_s.code);
    case 0x02: return uint8_t(0x70 | (m_s.tapeMotor && !tapeLevel(m_s.now, CLOCK) ? 0 : 0x80) | 0x0f);
    case 0x03: {
        uint8_t v = 0xff;
        if (m_s.keyIrq && m_s.irqMask & 1) v &= 0xfe;
        if (m_s.timerIrq) v &= 0xfb;
        if (m_s.opnIrq || (m_fdc.s.intrq && m_s.irqMask & 0x10)) v &= 0xf7;
        m_s.timerIrq = 0; lines(); return v;
    }
    case 0x04: { uint8_t v = uint8_t(0xff & (m_s.attn ? ~1 : ~0) & (m_s.breakKey ? ~2 : ~0)); m_s.attn = m_s.breakIrq = 0; lines(); return v; }
    case 0x05: return uint8_t((m_s.busy || m_s.halt ? 0x80 : 0) | 0x7e);
    case 0x0b: return m_av ? uint8_t(0xfe | (m_dosMode ? 0 : 1)) : 0xff;
    case 0x0e: case 0x16: return m_s.psgData;
    case 0x0f: m_s.basic = 1; return 0;
    case 0x12: return m_av ? uint8_t(0xbc | m_s.mode320 | (m_s.y < 200 ? 2 : 0) | (m_s.vsync > 0 ? 1 : 0)) : 0xff;
    case 0x17: return m_s.opnIrq ? 0xf7 : 0xff;
    case 0x18: case 0x19: case 0x1a: case 0x1b: { uint8_t v = m_fdc.read(r & 3); lines(); return v; }
    case 0x1c: return uint8_t(0xfe | m_fdc.s.side);
    case 0x1d: return uint8_t(m_fdc.s.drive | 0x7c | m_fdc.s.motor);
    case 0x1f: return uint8_t(0x3f | (m_fdc.s.drq ? 0x80 : 0) | (m_fdc.s.intrq ? 0x40 : 0));
    case 0x22: case 0x23: return m_kanji.empty() ? 0xff : m_kanji[size_t(m_s.kanji) << 1 | (r & 1)];
    }
    if (r >= 0x38 && r < 0x40) return uint8_t(0xf8 | m_s.pal[r & 7]);
    if (m_av && r >= 0x80 && r < 0x90) return m_s.mmr[m_s.segment][r & 15];
    if (m_av && r == 0x93) return uint8_t(m_s.mode | 0x3e);
    return 0xff;
}

void Fm7Core::ioWrite(int r, uint8_t d)
{
    switch (r) {
    case 0x00: if ((d & 1) != m_s.tapeOut) { if (m_s.tapeMotor) tapeOut(m_s.tapeOut, m_s.now, CLOCK); m_s.tapeOut = d & 1; } m_s.tapeMotor = d & 2; return;
    case 0x02: m_s.irqMask = d; lines(); return;
    case 0x03: audioTo(m_s.now); m_s.speaker = d & 1; m_s.beep = d >> 7 && d & 1; if (d & 0x40 && d & 1) m_s.beepLeft = int(CLOCK * 0.205); return;
    case 0x05: m_s.halt = d & 0x80; if (d & 0x80) m_s.busy = 0x80; if (d & 0x40) m_s.cancel = 1; lines(); return;
    case 0x0d: m_s.psgSelect = d & 3; chip(d & 3, m_av); return;
    case 0x15: m_s.psgSelect = d & 15; chip(d & 15, true); return;
    case 0x0e: case 0x16: m_s.psgData = d; return;
    case 0x0f: m_s.basic = 0; return;
    case 0x10: if (m_av) m_s.initRom = !(d & 2); return;
    case 0x12: if (m_av) m_s.mode320 = d & 0x40; return;
    case 0x13: if (m_av) { m_s.subBank = d & 3; m_sub.reset(); m_s.busy = 0x80; m_s.halt = 0; m_s.wasReset = 1; m_s.cancel = 0; lines(); } return;
    case 0x18: case 0x19: case 0x1a: case 0x1b: m_fdc.write(r & 3, d); lines(); return;
    case 0x1c: m_fdc.s.side = d & 1; return;
    case 0x1d: m_fdc.s.drive = d & 3; m_fdc.s.motor = d & 0x80; return;
    case 0x20: m_s.kanji = uint16_t(d << 8 | (m_s.kanji & 0xff)); return;
    case 0x21: m_s.kanji = uint16_t((m_s.kanji & 0xff00) | d); return;
    case 0x30: m_s.analogAt = uint16_t((d & 15) << 8 | (m_s.analogAt & 0xff)); return;
    case 0x31: m_s.analogAt = uint16_t((m_s.analogAt & 0xf00) | d); return;
    case 0x32: m_s.analog[m_s.analogAt] = uint16_t((m_s.analog[m_s.analogAt] & 0xff0) | (d & 15)); return;
    case 0x33: m_s.analog[m_s.analogAt] = uint16_t((m_s.analog[m_s.analogAt] & 0xf0f) | (d & 15) << 4); return;
    case 0x34: m_s.analog[m_s.analogAt] = uint16_t((m_s.analog[m_s.analogAt] & 0x0ff) | (d & 15) << 8); return;
    case 0x37: m_s.multi = d; return;
    case 0x90: m_s.segment = d & 7; return;
    case 0x92: m_s.window = d; return;
    case 0x93: m_s.mode = d; return;
    }
    if (r >= 0x38 && r < 0x40) m_s.pal[r & 7] = d & 7;
    else if (m_av && r >= 0x80 && r < 0x90) m_s.mmr[m_s.segment][r & 15] = d;
}

// the sound chips sit behind a latch: 1 = read, 2 = write, 3 = the register's number; on the YM2203 also 4 = status, 9 = the joystick
void Fm7Core::chip(int select, bool opn)
{
    audioTo(m_s.now);
    switch (select) {
    case 1: m_s.psgData = opn ? m_opn.read(1) : m_ay.read(); break;
    case 2: if (opn) m_opn.write(1, m_s.psgData); else m_ay.write(m_s.psgData); break;
    case 3: if (opn) m_opn.write(0, m_s.psgData); else m_ay.address(m_s.psgData); break;
    case 4: m_s.psgData = m_opn.read(0); break;
    case 9: m_s.psgData = stick(); break;
    }
}
uint8_t Fm7Core::stick() const
{
    const uint32_t j = m_s.joySelect & 0x40 ? m_in >> 8 : m_in; uint8_t v = 0xff;
    static const uint8_t to[6] = { 4, 8, 1, 2, 0x10, 0x20 };
    for (int i = 0; i < 6; i++) if (j >> i & 1) v &= uint8_t(~to[i]);
    return v;
}

// ---- the processor for the picture ----
int Fm7Core::spot(uint32_t a) const
{
    const uint16_t o = m_s.offset[m_s.page];
    return int(m_s.page * 0xc000u + (m_s.mode320 ? (a & 0xe000) | ((a + o) & 0x1fff) : (a & 0xc000) | ((a + o) & 0x3fff)));
}
uint8_t Fm7Core::vram(uint16_t a, int write)
{
    if (m_s.multi >> (a >> 14) & 1) return 0xff;
    if (m_s.aCmd & 0x80) { alu(a); if (write >= 0) return 0xff; }
    uint8_t& p = m_s.vram[spot(a)];
    if (write >= 0) p = uint8_t(write);
    return p;
}

uint8_t Fm7Core::subRead(uint16_t a)
{
    if (a < 0xc000) return vram(a, -1);
    if (a < 0xd380 || (a >= 0xd500 && a < 0xd800)) return m_s.sub[a & 0x1fff];
    if (a < 0xd400) return m_s.shared[a & 0x7f];
    if (a >= 0xd800) {
        if (!m_av) return m_subC[a - 0xd800];
        if (a < 0xe000) return m_cg[size_t(m_s.cg) << 11 | (a & 0x7ff)];
        switch (m_s.subBank) { case 0: return m_subC[0x800 + (a & 0x1fff)]; case 1: return m_subA[a & 0x1fff]; case 2: return m_subB[a & 0x1fff]; default: return m_cg[a & 0x1fff]; }
    }
    switch (a & 0xff) {
    case 0x00: return uint8_t((m_s.code >> 1 & 0x80) | 0x7f);
    case 0x01: m_s.keyIrq = 0; lines(); return uint8_t(m_s.code);
    case 0x02: m_s.cancel = 0; lines(); return 0xff;
    case 0x03: audioTo(m_s.now); if (m_s.speaker) m_s.beepLeft = int(CLOCK * 0.205); return 0xff;
    case 0x04: m_s.attn = 1; lines(); return 0xff;
    case 0x08: m_s.crt = 1; return 0xff;
    case 0x0a: if (!m_s.halt) m_s.busy = 0; return 0xff;
    }
    if (!m_av) return 0xff;
    switch (a & 0xff) {
    case 0x10: return m_s.aCmd;
    case 0x11: return m_s.aColour;
    case 0x12: return m_s.aMask;
    case 0x13: return m_s.aResult;
    case 0x1b: return uint8_t(0xf8 | m_s.aOff);
    case 0x30: return uint8_t(0x6a | (m_s.y < 200 ? 0x80 : 0) | (m_s.aBusy > 0 ? 0 : 0x10) | (m_s.vsync > 0 ? 4 : 0) | (m_s.wasReset ? 1 : 0));
    case 0x31: { uint8_t v = 0xff; if (m_s.eGot) { v = m_s.eBuf[m_s.eAt++ & 15]; m_s.eGot--; } m_s.eLatch = m_s.eGot ? 1 : 0; return v; }
    case 0x32: return uint8_t(0xff & (m_s.eLatch ? ~0x80 : ~0));
    }
    return 0xff;
}

void Fm7Core::subWrite(uint16_t a, uint8_t d)
{
    if (a < 0xc000) { vram(a, d); return; }
    if (a < 0xd380 || (a >= 0xd500 && a < 0xd800)) { m_s.sub[a & 0x1fff] = d; return; }
    if (a < 0xd400) { m_s.shared[a & 0x7f] = d; return; }
    if (a >= 0xd500) return;
    const int r = a & 0xff; uint16_t& o = m_s.offset[m_s.page];
    switch (r) {
    case 0x08: m_s.crt = 0; return;
    case 0x0a: m_s.busy = 0x80; return;
    case 0x0e: o = uint16_t((d & 0x3f) << 8 | (o & 0xff)); return;
    case 0x0f: o = uint16_t((o & 0xff00) | (m_av && m_s.fine ? d : d & 0xe0)); return;
    }
    if (!m_av) return;
    auto hi = [&](uint16_t& v, int mask) { v = uint16_t((d & mask) << 8 | (v & 0xff)); };
    auto lo = [&](uint16_t& v) { v = uint16_t((v & 0xff00) | d); };
    switch (r) {
    case 0x10: m_s.aCmd = d; return;
    case 0x11: m_s.aColour = d & 7; return;
    case 0x12: m_s.aMask = d; return;
    case 0x13: case 0x14: case 0x15: case 0x16: case 0x17: case 0x18: case 0x19: case 0x1a: m_s.aCompare[r - 0x13] = d; return;
    case 0x1b: m_s.aOff = d & 7; return;
    case 0x1c: case 0x1d: case 0x1e: m_s.aTile[r - 0x1c] = d; return;
    case 0x20: hi(m_s.aAddr, 0x1f); return;
    case 0x21: lo(m_s.aAddr); return;
    case 0x22: hi(m_s.aStyle, 0xff); return;
    case 0x23: lo(m_s.aStyle); return;
    case 0x24: hi(m_s.aX0, 3); return;
    case 0x25: lo(m_s.aX0); return;
    case 0x26: hi(m_s.aY0, 1); return;
    case 0x27: lo(m_s.aY0); return;
    case 0x28: hi(m_s.aX1, 3); return;
    case 0x29: lo(m_s.aX1); return;
    case 0x2a: hi(m_s.aY1, 1); return;
    case 0x2b: lo(m_s.aY1); drawLine(); return;
    case 0x30: m_s.cg = d & 3; m_s.fine = d & 4; m_s.page = d >> 5 & 1; m_s.showPage = d >> 6 & 1; m_s.nmiMask = d & 0x80; return;
    case 0x31: encoder(d); return;
    }
}

// eight points in all planes at once: what's there, the colour asked for, and which of them may change
void Fm7Core::alu(uint32_t a)
{
    uint8_t* p[3]; for (int i = 0; i < 3; i++) p[i] = &m_s.vram[spot((a & 0x3fff) | uint32_t(i) << 14)];
    const uint8_t on = uint8_t(~m_s.aOff & 7), c = m_s.aCmd;
    if (c & 0x40 || (c & 7) == 7) {
        m_s.aResult = 0;
        for (int b = 0x80; b; b >>= 1) {
            const uint8_t col = uint8_t((*p[0] & b ? 1 : 0) | (*p[1] & b ? 2 : 0) | (*p[2] & b ? 4 : 0));
            for (uint8_t k : m_s.aCompare) if (!(k & 0x80) && (k & on) == (col & on)) { m_s.aResult |= uint8_t(b); break; }
        }
    }
    if ((c & 7) == 7) return;
    uint8_t keep = m_s.aMask;
    if (c & 0x40) keep |= c & 0x20 ? m_s.aResult : uint8_t(~m_s.aResult);
    for (int i = 0; i < 3; i++) {
        if (!(on >> i & 1)) continue;
        const uint8_t was = *p[i], col = m_s.aColour >> i & 1 ? 0xff : 0; uint8_t v;
        switch (c & 7) { case 0: v = col; break; case 2: v = was | col; break; case 3: v = was & col; break; case 4: v = was ^ col; break; case 5: v = uint8_t(~was); break; case 6: v = m_s.aTile[i]; break; default: v = 0; }
        *p[i] = uint8_t((was & keep) | (v & ~keep));
    }
}

void Fm7Core::drawLine()
{
    int x = m_s.aX0, y = m_s.aY0; const int x1 = m_s.aX1, y1 = m_s.aY1, dx = std::abs(x1 - x), dy = std::abs(y1 - y), sx = x < x1 ? 1 : -1, sy = y < y1 ? 1 : -1;
    const int wide = m_s.mode320 ? 40 : 80, wrap = m_s.mode320 ? 0x1fff : 0x3fff; const uint8_t mask = m_s.aMask; uint16_t style = m_s.aStyle;
    int err = dx - dy, n = 0;
    for (;; n++) {
        if (m_s.aCmd & 0x80 && style & 0x8000) { m_s.aMask = uint8_t(~(0x80 >> (x & 7))); alu(uint32_t(((x >> 3) + y * wide + (m_s.aAddr << 1)) & wrap) | (m_s.mode320 ? (m_s.aAddr << 1) & 0x2000 : 0)); }
        style = uint16_t(style << 1 | style >> 15);
        if (x == x1 && y == y1) break;
        const int e = 2 * err;
        if (e > -dy) { err -= dy; x += sx; }
        if (e < dx) { err += dx; y += sy; }
    }
    m_s.aMask = mask; m_s.aStyle = style; m_s.aBusy = int(CLOCK * 1e-6 * (n / 16 + 1));
}

// the FM77AV's keyboard processor takes commands
void Fm7Core::encoder(uint8_t d)
{
    if (!m_s.eLeft) { static const uint8_t len[6] = { 2, 1, 2, 1, 2, 3 }; m_s.eLeft = d < 6 ? len[d] : d == 0x83 ? 1 : d >= 0x80 && d <= 0x84 ? 2 : 1; m_s.eAt = 0; }
    if (m_s.eAt == 1 && m_s.eBuf[0] == 0x80 && d == 1) m_s.eLeft = 8;
    m_s.eBuf[m_s.eAt++ & 15] = d; m_s.eGot = 0; m_s.eLatch = 0;
    if (--m_s.eLeft) return;
    m_s.eAt = 0;
    switch (m_s.eBuf[0]) {
    case 0: m_s.scanMode = m_s.eBuf[1]; break;
    case 1: m_s.eBuf[0] = m_s.scanMode; m_s.eGot = 1; break;
    case 3: m_s.eBuf[0] = 0; m_s.eGot = 1; break;
    case 4: if (m_s.eBuf[1]) m_s.repeatRate = 0; else m_s.repeatRate = 4; break;
    case 5: m_s.repeatDelay = m_s.eBuf[1] * 10 * 60 / 1000; m_s.repeatRate = std::max(1, m_s.eBuf[2] * 10 * 60 / 1000); break;
    case 0x80: if (!m_s.eBuf[1]) { static const uint8_t t[7] = { 0x87, 0x01, 0x01, 0x40, 0x12, 0x00, 0x00 }; std::copy_n(t, 7, m_s.eBuf); m_s.eGot = 7; } break;
    case 0x83: m_s.eBuf[0] = 0; m_s.eGot = 1; break;
    }
    if (m_s.eGot) m_s.eLatch = 1;
}

// ---- keyboard ----
void Fm7Core::send(uint16_t code) { if (code) { m_s.code = code; m_s.keyIrq = 1; lines(); } }
void Fm7Core::keyEvent(int code, bool down)
{
    if (code == 128) { if (down) { Common c = h; reset(); h.head[0] = c.head[0]; } return; }
    key(code, down);
}

// once a frame: the keys that went down since, and the one that's held
void Fm7Core::keys()
{
    uint8_t now[14]; for (int i = 0; i < 14; i++) now[i] = row(i);
    static const uint8_t pads[6] = { 62, 64, 59, 67, 53, 29 };
    for (int i = 0; i < 6; i++) if (m_in >> i & 1) now[pads[i] >> 3] |= uint8_t(1 << (pads[i] & 7));
    auto on = [&](int k) { return now[k >> 3] >> (k & 7) & 1; };
    auto was = [&](int k) { return m_s.held[k >> 3] >> (k & 7) & 1; };
    if (on(CAP) && !was(CAP)) m_s.yen ^= 1;                                     // CAP locks, as kana does
    if (on(KANA) && !was(KANA)) m_s.yen ^= 2;
    const bool sh = on(SHIFT) || on(SHIFT2), kana = m_s.yen & 2; const int set = on(CTRL) ? 2 : on(GRAPH) ? 3 : kana ? (sh ? 5 : 4) : sh ? 1 : 0;
    auto code = [&](int k) { uint16_t c = KEYS[k][set]; if (m_s.yen & 1 && set < 2 && ((c >= 'a' && c <= 'z') || (c >= 'A' && c <= 'Z'))) c ^= 0x20; return c; };
    const bool b = on(BREAK); if (b && !m_s.breakKey) m_s.breakIrq = 1;
    if (b != bool(m_s.breakKey)) { m_s.breakKey = b; lines(); }
    for (int k = 1; k < 102; k++) {
        if (on(k) == was(k)) continue;
        if (m_s.scanMode == 2) {
            static const uint8_t mods[6] = { 0x52, 0x53, 0x54, 0x55, 0x56, 0x5a };
            const int c = k < 96 ? KEYS[k][6] : mods[k - 96];
            if (c) send(uint16_t(c | (on(k) ? 0 : 0x80)));
        } else if (on(k) && k < 96) { send(code(k)); m_s.repeatKey = k; m_s.repeatLeft = m_s.repeatDelay; }
        if (!on(k) && k == m_s.repeatKey) m_s.repeatKey = -1;
        if (h.at >= h.length) break;                                            // one a frame: the computer has to fetch it first
        if (on(k)) now[k >> 3] |= uint8_t(1 << (k & 7));
    }
    // the keyboard never tells when a key is let go, games stop their heroes on 5
    const uint8_t pad = m_in & 15;
    if (m_stop && m_s.pad && !pad && m_s.scanMode != 2) send('5');
    m_s.pad = pad;
    if (m_s.scanMode != 2 && m_s.repeatKey > 0 && m_s.repeatRate && on(m_s.repeatKey) && --m_s.repeatLeft <= 0) { m_s.repeatLeft = m_s.repeatRate; if (!m_s.keyIrq) send(code(m_s.repeatKey)); }
    std::copy_n(now, 14, m_s.held);
}

bool Fm7Core::press(char c, uint8_t* rows)
{
    for (int s = 0; s < 2; s++) for (int k = 1; k < 54; k++) if (KEYS[k][s] == uint8_t(c)) {
        rows[k >> 3] |= uint8_t(1 << (k & 7)); if (s) rows[SHIFT >> 3] |= 1 << (SHIFT & 7);
        return true;
    }
    return false;
}

// ---- tapes and disks ----
bool Fm7Core::mediaInsert(int drive, const std::string& path, std::string& error)
{
    if (drive == 1) {
        m_tape[1].clear(); h.head[1].rewind();
        if (path.empty()) return true;
        auto d = TapeWave::file(path);
        return d.empty() || m_tape[1].fromWav(d, error);
    }
    if (drive == 4 || drive == 5) {
        const int n = drive - 4;
        if (path.empty()) { m_disk[n].blank(); m_file[n].clear(); m_which[n] = 0; return true; }
        m_file[n] = TapeWave::file(path); m_which[n] = 0;
        if (!m_disk[n].load(m_file[n], 0, error)) { m_file[n].clear(); return false; }
        if (n == 0 && D88Disk::count(m_file[0]) > 1 && !m_disk[1].in) { std::string e; m_file[1] = m_file[0]; m_which[1] = 1; m_disk[1].load(m_file[1], 1, e); m_disk[1].readOnly = true; }
        return true;
    }
    if (drive != 0 && drive != 2) { error = "No such drive"; return false; }
    auto d = TapeWave::file(path);
    if (d.empty()) { error = "The file couldn't be read"; return false; }
    TapeWave& t = m_tape[0];
    if (TapeWave::isWav(d)) { if (!t.fromWav(d, error)) return false; }
    else if (d.size() > 20 && !std::memcmp(d.data(), "XM7 TAPE IMAGE 0", 16)) {      // .t77: the level and how long, in 9 microseconds
        t.clear(); int level = 0;
        for (size_t p = 16; p + 1 < d.size(); p += 2) {
            const int l = d[p] >> 7; const uint32_t n = uint32_t((d[p] & 0x7f) << 8 | d[p + 1]) * 90;
            if (n == 0x7fff * 90) continue;
            if (l == level || t.empty()) t.silence(n); else t.add(n);
            if (t.len.size() == 1) level = 0;
            level = t.endLevel();
        }
    } else { error = "Not an FM-7 tape (.t77, .wav)"; return false; }
    m_script = "RUN\"\"\r"; h.head[0].rewind(); h.deck = 0;
    if (drive == 0 && !m_quiet) start();
    return true;
}
bool Fm7Core::mediaSave(int drive, const std::string& path)
{
    if (drive != 4 && drive != 5) return HomeCore::mediaSave(drive, path);
    D88Disk& k = m_disk[drive - 4]; const int n = drive - 4;
    if (!k.in || !k.dirty || m_fdc.light() || (n == 1 && m_which[1] && m_file[0] == m_file[1])) return false;
    auto one = k.save(); std::vector<uint8_t> all;
    size_t b = 0;                                               // the other disks of the file stay as they are
    for (int i = 0; i < std::max(1, D88Disk::count(m_file[n])); i++) {
        size_t s = b + 0x20 <= m_file[n].size() ? size_t(m_file[n][b + 0x1c] | m_file[n][b + 0x1d] << 8 | m_file[n][b + 0x1e] << 16) : 0;
        if (i == m_which[n]) all.insert(all.end(), one.begin(), one.end());
        else all.insert(all.end(), m_file[n].begin() + long(b), m_file[n].begin() + long(std::min(m_file[n].size(), b + s)));
        b += s;
    }
    std::ofstream f(path, std::ios::binary);
    f.write(reinterpret_cast<const char*>(all.data()), long(all.size()));
    if (!f.good()) return false;
    m_file[n] = all; k.dirty = false;
    return true;
}
void Fm7Core::mediaEject(int drive)
{
    if (drive == 4 || drive == 5) { m_disk[drive - 4].clear(); m_file[drive - 4].clear(); m_which[drive - 4] = 0; }
    else HomeCore::mediaEject(drive);
}
void Fm7Core::start()
{
    reset(); h.head[0].rewind();
    if (!m_tape[0].empty() && !m_disk[0].in) type("\x03" + m_script, 60);
}
// F-BASIC's text is in the picture's processor's memory: has it written Ready?
bool Fm7Core::ready()
{
    for (int i = 0; i + 5 < 0x1000; i++) if (!std::memcmp(&m_s.sub[i], "Ready", 5)) return true;
    return h.flash > 400;
}

// ---- time ----
void Fm7Core::audioTo(uint64_t t)
{
    constexpr double RATIO = 1228800 / CLOCK;
    ymfm::ym2203::output_data o;
    for (; h.audioAt < t; h.audioAt++) {
        m_s.opnAcc += RATIO;
        while (m_s.opnAcc >= 1) {
            m_s.opnAcc -= 1;
            if (!m_av) m_ayOut = m_ay.clock();
            if (++m_opnDiv < 24) continue;
            m_opnDiv = 0;
            m_opn.generate(&o, 1);
            m_s.opnOut = float(o.data[0]) * 0.55f + float(o.data[1] + o.data[2] + o.data[3]) * 0.16f;
        }
        const bool beep = m_s.beep || m_s.beepLeft > 0;
        if (m_s.beepLeft > 0) m_s.beepLeft--;
        m_s.beepAt += 1200 / CLOCK; if (m_s.beepAt >= 1) m_s.beepAt -= 1;
        mix(m_s.opnOut + (m_av ? 0 : m_ayOut * 5500.f) + (beep && m_s.beepAt < 0.5 ? 2500.f : 0), CLOCK / 44100);
    }
}

void Fm7Core::line(int y)
{
    uint32_t* p = &m_frame[size_t(y) * 1280];
    if (!m_s.crt) std::fill(p, p + 640, 0xff000000);
    else if (m_s.mode320) {
        for (int x = 0; x < 40; x++) {
            uint8_t c[3][4];
            for (int i = 0; i < 3; i++) for (int k = 0; k < 4; k++) c[i][k] = m_s.multi >> (4 + i) & 1 ? 0 : m_s.vram[(k >> 1) * 0xc000 + i * 0x4000 + (k & 1) * 0x2000 + ((y * 40 + x + m_s.offset[k >> 1]) & 0x1fff)];
            for (int b = 7; b >= 0; b--) {
                int n = 0; for (int i = 2; i >= 0; i--) for (int k = 0; k < 4; k++) n = n << 1 | (c[i][k] >> b & 1);
                const int a = m_s.analog[n]; const uint32_t q = 0xff000000 | uint32_t((a >> 4 & 15) * 17) << 16 | uint32_t((a >> 8) * 17) << 8 | uint32_t((a & 15) * 17);
                *p++ = q; *p++ = q;
            }
        }
        p -= 640;
    } else {
        uint32_t pal[8]; for (int i = 0; i < 8; i++) { int q = m_s.pal[i]; pal[i] = 0xff000000 | (q & 2 ? 0xff0000u : 0) | (q & 4 ? 0xff00u : 0) | (q & 1 ? 0xffu : 0); }
        const uint8_t* v = &m_s.vram[m_s.showPage * 0xc000]; const int o = m_s.offset[m_s.showPage];
        for (int x = 0; x < 80; x++) {
            const int at = (y * 80 + x + o) & 0x3fff;
            const uint8_t b = m_s.multi & 0x10 ? 0 : v[at], r = m_s.multi & 0x20 ? 0 : v[0x4000 + at], g = m_s.multi & 0x40 ? 0 : v[0x8000 + at];
            for (int i = 7; i >= 0; i--) *p++ = pal[(b >> i & 1) | (r >> i & 1) << 1 | (g >> i & 1) << 2];
        }
        p -= 640;
    }
    std::copy_n(p, 640, p + 640);
}

void Fm7Core::frame()
{
    keys();
    for (int l = 0; l < 262; l++) {
        m_s.y = l;
        if (l < 200) line(l);
        if (l == 224) m_s.vsync = int(CLOCK * 510e-6);
        h.cycles += CLOCK * 1024 / 16128000;
        while (h.cycles > 0) {
            const int c = m_main.step();
            h.cycles -= c; m_s.now += uint64_t(c);
            m_s.subAhead += c * (SUB / CLOCK);
            while (m_s.subAhead > 0) { if (m_s.halt) { m_s.subAhead = 0; break; } m_s.subAhead -= m_sub.step(); }
            const uint8_t was = m_fdc.s.intrq; m_fdc.tick(c); if (was != m_fdc.s.intrq) lines();
            if (m_s.vsync > 0) m_s.vsync -= c;
            if (m_s.aBusy > 0) m_s.aBusy -= c;
            if ((m_s.timerLeft -= c) <= 0) { m_s.timerLeft += CLOCK * 0.0020345; if (m_s.irqMask & 4) { m_s.timerIrq = 1; lines(); } }
            if ((m_s.nmiLeft -= c) <= 0) { m_s.nmiLeft += CLOCK * 0.02; if (!m_s.nmiMask && !m_s.halt) m_sub.nmi(); }
            for (int i = 0; i < 2; i++) if (m_s.timer[i] >= 0) { m_s.timer[i] -= c; if (m_s.timer[i] < 0) { m_s.timer[i] = -1; m_host.expired(i); } }
        }
    }
    audioTo(m_s.now);
}

// ---- save states (the disks themselves aren't in them) ----
void Fm7Core::blocks(Blocks& b)
{
    b.push_back({ &m_main.r, sizeof(m_main.r) }); b.push_back({ &m_sub.r, sizeof(m_sub.r) }); b.push_back({ &m_ay.s, sizeof(m_ay.s) });
    b.push_back({ &m_fdc.s, sizeof(m_fdc.s) }); b.push_back({ &m_s, sizeof(m_s) });
}
bool Fm7Core::saveState(std::vector<uint8_t>& out)
{
    HomeCore::saveState(out);
    std::vector<uint8_t> y; ymfm::ymfm_saved_state s(y, true); m_opn.save_restore(s);
    out.insert(out.end(), y.begin(), y.end());
    for (int i = 0; i < 4; i++) out.push_back(uint8_t(y.size() >> (i * 8)));
    return true;
}
bool Fm7Core::loadState(const std::vector<uint8_t>& in)
{
    if (in.size() < 8) return false;
    const uint8_t* e = &in[in.size() - 4]; const size_t n = size_t(e[0] | e[1] << 8 | e[2] << 16);
    if (n + 4 > in.size() || !HomeCore::loadState({ in.begin(), in.end() - long(n + 4) })) return false;
    std::vector<uint8_t> y(in.end() - long(n + 4), in.end() - 4); ymfm::ymfm_saved_state s(y, false); m_opn.save_restore(s); m_opn.invalidate_caches();
    return true;
}
