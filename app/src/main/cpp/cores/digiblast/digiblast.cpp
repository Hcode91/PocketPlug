// PocketPlug - Nikko digiBLAST. See digiblast.h.
// SPDX-License-Identifier: GPL-3.0-or-later
#include "digiblast.h"
#include <algorithm>
#include <cstdio>
#include <cstdlib>
#include <cstring>
#include <ctime>
#include <fstream>
#include <zlib.h>

namespace {
enum { EINT0 = 0, EINT4_7 = 4, EINT8_23 = 5, TICK = 8, TIMER0 = 10, UART2 = 15, LCD = 16, DMA0 = 17, UART1 = 23, IIC = 27, UART0 = 28, ADC = 31 };
uint8_t bcd(int v) { return uint8_t(v / 10 << 4 | v % 10); }
bool dbg() { static bool v = getenv("DIGIDBG") != nullptr; return v; }
}

DigiblastCore::DigiblastCore() : m_ram(RAM_SIZE, 0), m_fb(W * H, 0xff000000)
{
}

bool DigiblastCore::load(const std::vector<RomFile>& roms, std::string& error)
{
    for (auto& r : roms) if (!r.data.empty()) m_nand = r.data;
    if (m_nand.size() != 0x1080000 && m_nand.size() != 0x2100000 && m_nand.size() != 0x4200000) { error = "This isn't a digiBLAST cartridge: a dump has 16.5, 33 or 66 MB"; return false; }
    // A new cartridge's EEPROM: the games never set theirs up, so its contents matter. The Atari games need noughts for their
    // tables, three others anything that isn't all the same
    m_crc = uint32_t(crc32(0, m_nand.data(), uInt(m_nand.size())));
    auto is = [&](std::initializer_list<uint32_t> l) { return std::find(l.begin(), l.end(), m_crc) != l.end(); };
    uint32_t seed = 0x1234567;
    for (auto& b : m_s.eeprom) {
        seed = seed * 1103515245 + 12345;
        b = is({ 0x6b5ca82e, 0x09897866, 0xeb1d8fda, 0x69ab74c0 }) ? 0 : is({ 0x40a18574, 0xd11135f5, 0xeba2a2c3 }) ? uint8_t(seed >> 16) : 0xff;
    }
    delete m_cpu; m_cpu = new didj::ARM926(this);
    reset();
    return true;
}

void DigiblastCore::reset()
{
    uint8_t e[0x400]; std::memcpy(e, m_s.eeprom, sizeof(e));
    m_s = State(); std::memcpy(m_s.eeprom, e, sizeof(e));
    std::fill(m_ram.begin(), m_ram.end(), uint8_t(0));
    m_written.clear(); m_audio.clear(); serialLog.clear();
    // the chip's own loader: the first 4 KB of the flash
    for (int p = 0; p < 8; p++) std::memcpy(m_s.sram + p * 512, &m_nand[size_t(p) * 528], 512);
    reg(0x4a000008) = 0xffffffff; reg(0x4a00001c) = 0x7ff; reg(0x560000a4) = 0xfffff0;
    reg(0x4c000000) = 0xffffff; reg(0x4c000004) = 0x5c080; reg(0x4c000008) = 0x28080; reg(0x4c00000c) = 0x7fff0; reg(0x4c000010) = 4;
    reg(0x560000b0) = 0x32410002; reg(0x560000b4) = 1;
    reg(0x58000000) = 0x3fc4; reg(0x54000000) = 0;
    reg(0x4d00005c) = 3;
    m_s.fclk = 12000000; m_s.status = 0xc0;
    m_s.dac[1] = 0xd2; m_s.dac[8] = 0x10; m_s.dac[9] = 0x20; m_s.dac[10] = 9;
    m_cpu->cpu_id = 0x41129200; m_cpu->cache_type = 0x0d172172;
    m_cpu->reset(); m_cpu->set_irq(false); m_cpu->r[15] = 0;
    m_s.last = m_cpu->insn_count;
}

// ---- interrupts ----
void DigiblastCore::update()
{
    uint32_t mod = reg(0x4a000004), p = m_s.srcpnd & ~reg(0x4a000008);
    if (!m_s.intpnd && (p & ~mod)) { int n = __builtin_ctz(p & ~mod); m_s.intpnd = 1u << n; m_s.offset = uint32_t(n); }
    m_cpu->set_irq(m_s.intpnd != 0);
    m_cpu->set_fiq((p & mod) != 0);
}

void DigiblastCore::eintCheck()
{
    uint32_t p = m_s.eintpend & ~reg(0x560000a4);
    if (p & 0xf0) m_s.srcpnd |= 1u << EINT4_7;
    if (p & 0xffff00) m_s.srcpnd |= 1u << EINT8_23;
    update();
}

// the serial ports send at once, so an open transmitter always has room
void DigiblastCore::uartCheck()
{
    static const int line[3] = { UART0, UART1, UART2 };
    for (int i = 0; i < 3; i++) {
        uint32_t bit = 2u << (i * 3);
        if ((reg(0x50000004 + uint32_t(i) * 0x4000) >> 2 & 3) != 1) continue;
        m_s.subsrc |= bit;
        if (!(reg(0x4a00001c) & bit)) m_s.srcpnd |= 1u << line[i];
    }
    update();
}

void DigiblastCore::setInputs(uint32_t k)
{
    // each key is an external interrupt line, low while it's pressed
    static const struct { uint32_t key; int line; } map[] = { { A, 0 }, { L, 1 }, { UP, 2 }, { LEFT, 3 }, { R, 4 }, { B, 5 }, { RIGHT, 6 }, { DOWN, 7 }, { PREV, 8 },
        { START, 16 }, { PLAY, 17 }, { STOP, 18 }, { SELECT, 19 }, { C, 20 }, { NEXT, 21 } };
    uint32_t change = k ^ m_s.keys; m_s.keys = k;
    if (!change || !m_cpu) return;
    for (auto& m : map) if (change & m.key) {
        bool down = k & m.key; int mode = reg(0x56000088 + uint32_t(m.line >> 3) * 4) >> (4 * (m.line & 7)) & 7;
        bool hit = mode == 0 ? down : mode == 1 ? !down : mode < 4 ? down : mode < 6 ? !down : true;
        if (!hit) continue;
        if (m.line < 4) request(m.line); else { m_s.eintpend |= 1u << m.line; eintCheck(); }
    }
}

// ---- time ----
void DigiblastCore::clocks()
{
    uint32_t v = reg(0x4c000004), m = (v >> 12 & 0xff) + 8, p = (v >> 4 & 63) + 2, s = v & 3;
    m_s.fclk = uint32_t(uint64_t(m) * 12000000 / (uint64_t(p) << s));
    if (reg(0x4c000010) & 0x10) m_s.fclk = 12000000 / std::max<uint32_t>(1, (reg(0x4c000010) & 7) * 2);
}

void DigiblastCore::sync()
{
    uint64_t n = m_cpu->insn_count + m_s.idle, d = n - m_s.last;
    m_s.last = n;
    while (d) { uint32_t k = uint32_t(std::min<uint64_t>(d, 20000)); advance(k * uint32_t(m_cpi)); d -= k; }
}

void DigiblastCore::advance(uint32_t cycles)
{
    const uint64_t f = m_s.fclk, p = pclk();
    uint32_t cfg0 = reg(0x51000000), cfg1 = reg(0x51000004);
    for (int i = 0; i < 5; i++) {
        Timer& t = m_s.t[i];
        if (!t.on) continue;
        uint64_t rate = p / (((i < 2 ? cfg0 : cfg0 >> 8) & 0xff) + 1) / (2u << std::min<uint32_t>(cfg1 >> (i * 4) & 15, 3));
        t.acc += cycles * rate;
        uint64_t n = t.acc / f; t.acc %= f;
        while (n) {
            if (n <= t.cnt) { t.cnt -= uint32_t(n); break; }
            n -= t.cnt + 1; request(TIMER0 + i);
            if (!t.reload || !t.cntb) { t.cnt = 0; t.on = t.reload; break; }
            t.cnt = t.cntb;
        }
    }
    if (reg(0x57000044) & 0x80) {
        m_s.tick += uint64_t(cycles) * 128; uint64_t per = f * ((reg(0x57000044) & 127) + 1);
        while (m_s.tick >= per) { m_s.tick -= per; request(TICK); }
    }
    if (m_s.iicWait > 0 && (m_s.iicWait -= int32_t(cycles)) <= 0) {
        m_s.iicWait = 0; m_s.iicCount++;
        if (reg(0x54000000) & 0x20) { reg(0x54000000) |= 0x10; request(IIC); }
    }
    audioSlots(cycles);
}

// ---- DMA and sound ----
void DigiblastCore::dma(int ch, bool once)
{
    auto& d = m_s.d[ch]; uint32_t b = 0x4b000000 + uint32_t(ch) * 0x40, con = reg(b + 0x10);
    int dsz = con >> 20 & 3, n = con >> 28 & 1 ? 4 : 1;
    uint32_t si = reg(b + 4) & 1 ? 0 : 1u << dsz, di = reg(b + 12) & 1 ? 0 : 1u << dsz;
    while (d.tc) {
        d.tc--;
        for (int i = 0; i < n; i++) {
            if (dsz == 0) write8(d.dst, read8(d.src)); else if (dsz == 1) write16(d.dst, read16(d.src)); else write32(d.dst, read32(d.src));
            d.src += si; d.dst += di;
        }
        if (once) break;
    }
    if (!d.tc) {
        if (con & 1u << 22) d.on = 0;
        else { d.src = reg(b) & 0x7fffffff; d.dst = reg(b + 8) & 0x7fffffff; d.tc = con & 0xfffff; }
        if (con & 1u << 29) request(DMA0 + ch);
    }
}

void DigiblastCore::audioSlots(uint32_t cycles)
{
    uint32_t con = reg(0x55000000), mod = reg(0x55000004), psr = reg(0x55000008), fcon = reg(0x5500000c);
    uint64_t fs = 0;
    if (con & 1 && mod & 0x80 && !(mod & 0x100) && !(con & 8)) fs = pclk() / ((con & 2 ? (psr >> 5 & 31) + 1 : 1) * (mod & 4 ? 384 : 256));
    if (fs < 4000 || fs > 100000) return;
    m_s.slot += uint64_t(cycles) * fs * 2;
    const uint64_t f = m_s.fclk;
    for (; m_s.slot >= f; m_s.slot -= f) {
        bool on = fcon & 1u << 13;
        if (on && con & 0x20 && fcon & 1u << 15 && m_s.count < 32 && m_s.d[2].on && reg(0x4b000090) & 1u << 23 && (reg(0x4b000090) >> 24 & 7) == 0) dma(2, !(reg(0x4b000090) & 1u << 27));
        m_s.channel ^= 1;
        uint16_t v = 0;
        if (on && m_s.count) { v = m_s.fifo[m_s.head]; m_s.head = (m_s.head + 1) & 31; m_s.count--; }
        m_s.out[m_s.channel] = int16_t(mod & 8 ? v : v << 8);
        if (!m_s.channel) continue;
        bool quiet = m_s.dac[1] & 2;
        for (m_s.pos += 44100.0 / double(fs); m_s.pos >= 1; m_s.pos -= 1)
            if (m_audio.size() < 44100) { m_audio.push_back(quiet ? 0 : m_s.out[0]); m_audio.push_back(quiet ? 0 : m_s.out[1]); }
    }
}

// ---- I2C: the cartridge's EEPROM at A0 and the DAC at 20, a byte at a time ----
void DigiblastCore::iicGo()
{
    uint32_t& con = reg(0x54000000); uint32_t& st = reg(0x54000004); uint32_t& ds = reg(0x5400000c);
    int mode = st >> 6 & 3;
    if (!(st & 0x20)) { m_s.iicSel = 0; m_s.iicWait = 0; return; }
    uint32_t nack = 1;
    if (!m_s.iicCount) {
        uint8_t a = uint8_t(mode == 2 ? ds | 1 : ds & ~1u);
        m_s.iicSel = (a & 0xf0) == 0xa0 ? 1 : (a & 0xfe) == 0x20 ? 2 : 0;
        if (m_s.iicSel == 1) { m_s.iicMem = (m_s.iicMem & 0xff) | (a >> 1 & 3) << 8; m_s.iicFirst = 1; }
        if (m_s.iicSel == 2) m_s.iicFirst = 1;
        nack = m_s.iicSel ? 0 : 1;
    } else if (mode == 2) {
        ds = 0xff;
        if (m_s.iicSel == 1) { ds = m_s.eeprom[m_s.iicMem & 0x3ff]; m_s.iicMem = (m_s.iicMem + 1) & 0x3ff; }
        if (m_s.iicSel == 2) { ds = m_s.dac[m_s.dacReg & 15]; if (m_s.dacReg & 0x80) m_s.dacReg = uint8_t(0x80 | ((m_s.dacReg + 1) & 15)); }
        nack = st & 1;
    } else {
        uint8_t v = uint8_t(ds);
        if (m_s.iicSel == 1) {
            if (m_s.iicFirst) { m_s.iicMem = (m_s.iicMem & 0x300) | v; m_s.iicFirst = 0; }
            else { if (m_s.eeprom[m_s.iicMem & 0x3ff] != v) m_eepromDirty = true; m_s.eeprom[m_s.iicMem & 0x3ff] = v; m_s.iicMem = (m_s.iicMem & ~15) | ((m_s.iicMem + 1) & 15); }
        }
        if (m_s.iicSel == 2) { if (m_s.iicFirst) { m_s.dacReg = v; m_s.iicFirst = 0; } else { m_s.dac[m_s.dacReg & 15] = v; if (m_s.dacReg & 0x80) m_s.dacReg = uint8_t(0x80 | ((m_s.dacReg + 1) & 15)); } }
        nack = m_s.iicSel ? 0 : 1;
    }
    st = (st & ~1u) | nack;
    uint64_t t = 9ull * (con & 0x40 ? 512 : 16) * ((con & 15) + 1) * m_s.fclk / std::max<uint32_t>(1, pclk());
    m_s.iicWait = int32_t(std::min<uint64_t>(t, 1000000)) + 1;
}

// ---- NAND flash: pages of 512 + 16 bytes ----
void DigiblastCore::nandCommand(uint8_t c)
{
    auto pageOf = [&](uint32_t p) -> std::vector<uint8_t>& {
        auto i = m_written.find(p);
        if (i != m_written.end()) return i->second;
        auto& v = m_written[p]; size_t o = size_t(p) * 528 % m_nand.size(); v.assign(m_nand.begin() + long(o), m_nand.begin() + long(o) + 528); return v;
    };
    switch (c) {
    case 0x00: m_s.half = 0; break;
    case 0x01: m_s.half = 256; break;
    case 0x50: m_s.half = 512; break;
    case 0x80: std::memset(m_s.prog, 0xff, sizeof(m_s.prog)); break;
    case 0x10: { auto& v = pageOf(m_s.page); for (int i = 0; i < 528; i++) v[size_t(i)] &= m_s.prog[i]; break; }
    case 0xd0: for (uint32_t i = 0; i < 32; i++) { auto& v = pageOf((m_s.page & ~31u) + i); std::fill(v.begin(), v.end(), uint8_t(0xff)); } break;
    case 0xff: m_s.half = 0; break;
    }
    if (c != 0x10 && c != 0xd0) m_s.addrN = 0;
    m_s.col = 0; m_s.cmd = c;
}

uint8_t DigiblastCore::nandRead()
{
    if (m_s.cmd == 0x70) return m_s.status;
    if (m_s.cmd == 0x90) { const uint8_t id[4] = { 0x98, uint8_t(m_nand.size() == 0x4200000 ? 0x76 : m_nand.size() == 0x2100000 ? 0x75 : 0x73), 0x00, 0xff }; return id[m_s.col++ & 3]; }
    if (m_s.col >= 528) { m_s.page++; m_s.col = m_s.cmd == 0x50 ? 512 : 0; }
    size_t o = size_t(m_s.page) * 528 + size_t(m_s.col);
    uint8_t v = o < m_nand.size() ? m_nand[o] : 0xff;
    if (!m_written.empty()) { auto i = m_written.find(m_s.page); if (i != m_written.end()) v = i->second[size_t(m_s.col)]; }
    m_s.col++;
    m_s.eccBuf[m_s.eccN & 511] = v; m_s.eccN++;
    return v;
}

uint32_t DigiblastCore::ecc() const
{
    uint32_t e[3] = { 0xff, 0xff, 0xff };
    for (int i = 0; i < std::min(m_s.eccN, 512); i++) {
        uint8_t d = m_s.eccBuf[i];
        auto par = [&](int m) { return uint32_t(__builtin_parity(d & m)); };
        e[2] ^= par(0x55) << 2 ^ par(0xaa) << 3 ^ par(0x33) << 4 ^ par(0xcc) << 5 ^ par(0x0f) << 6 ^ par(0xf0) << 7;
        if (!par(0xff)) continue;
        for (int b = 0; b < 4; b++) { e[0] ^= 1u << (b * 2 + (i >> b & 1)); e[1] ^= 1u << (b * 2 + (i >> (b + 4) & 1)); }
        e[2] ^= 1u << (i >> 8 & 1);
    }
    return e[2] << 16 | e[1] << 8 | e[0];
}

// ---- the picture ----
void DigiblastCore::draw()
{
    uint32_t c1 = reg(0x4d000000), c2 = reg(0x4d000004), c3 = reg(0x4d000008), c5 = reg(0x4d000010);
    if (!(c1 & 1)) { std::fill(m_fb.begin(), m_fb.end(), 0xff000000u); return; }
    uint32_t tpal = reg(0x4d000050);
    if (tpal & 1u << 24) { std::fill(m_fb.begin(), m_fb.end(), 0xff000000u | (tpal & 0xffffff)); return; }
    int bpp = c1 >> 1 & 15, h = int(c2 >> 14 & 1023) + 1, hoz = int(c3 >> 8 & 2047) + 1, pnr = c1 >> 5 & 3;
    int w = bpp & 8 ? hoz : pnr == 2 ? hoz * 8 / 3 : hoz * 4;
    uint32_t at = (reg(0x4d000014) << 1) & 0x7fffffff, off = reg(0x4d00001c) >> 11 & 2047, pw = reg(0x4d00001c) & 2047;
    if (!pw) return;
    const uint32_t* pal = &m_s.io[(0x4d - 0x48) * 512 + 256];
    auto c565 = [&](uint32_t v) {
        uint32_t r, g, b;
        if (c5 & 0x800) { r = v >> 11 & 31; g = v >> 5 & 63; b = v & 31; return 0xff000000u | (r << 3 | r >> 2) << 16 | (g << 2 | g >> 4) << 8 | (b << 3 | b >> 2); }
        r = v >> 11 & 31; g = v >> 6 & 31; b = v >> 1 & 31; return 0xff000000u | (r << 3 | r >> 2) << 16 | (g << 3 | g >> 2) << 8 | (b << 3 | b >> 2);
    };
    uint32_t rl = reg(0x4d000020), gl = reg(0x4d000024), bl = reg(0x4d000028);
    // a larger picture (the television's) is made to fit
    int sw = std::max(w, 1), sh = std::max(h, 1);
    for (int y = 0; y < H; y++) {
        int sy = sh <= H ? y - (H - sh) / 2 : y * sh / H;
        uint32_t* o = &m_fb[size_t(y) * W];
        if (sy < 0 || sy >= sh) { std::fill(o, o + W, 0xff000000u); continue; }
        uint32_t row = at + uint32_t(sy) * (pw + off) * 2 - RAM;
        if (uint64_t(row) + pw * 2 + 4 > RAM_SIZE) { std::fill(o, o + W, 0xff000000u); continue; }
        const uint8_t* m = &m_ram[row];
        // the order of the bytes in a word of the picture
        int flip = c5 & 1 ? (c5 & 2 ? 2 : 1) : c5 & 2 ? 0 : 3;
        auto byte = [&](int i) { return m[i ^ flip]; };
        for (int x = 0; x < W; x++) {
            int sx = sw <= W ? x - (W - sw) / 2 : x * sw / W; uint32_t c = 0xff000000;
            if (sx >= 0 && sx < sw) switch (bpp) {
            case 12: c = c565(uint32_t(byte(sx * 2) << 8 | byte(sx * 2 + 1))); break;
            case 11: c = c565(pal[byte(sx)]); break;
            case 10: c = c565(pal[byte(sx / 2) >> (sx & 1 ? 0 : 4) & 15]); break;
            case 13: { uint32_t v; std::memcpy(&v, m + sx * 4, 4); c = 0xff000000u | (v & 0xffffff); break; }
            case 5: case 4: { uint32_t v = bpp == 5 ? uint32_t(byte(sx * 2) << 8 | byte(sx * 2 + 1)) : sx & 1 ? uint32_t((byte(sx * 3 / 2) & 15) << 8 | byte(sx * 3 / 2 + 1)) : uint32_t(byte(sx * 3 / 2) << 4 | byte(sx * 3 / 2 + 1) >> 4);
                c = 0xff000000u | (v >> 8 & 15) * 0x110000 | (v >> 4 & 15) * 0x1100 | (v & 15) * 0x11; break; }
            case 3: { uint32_t v = byte(sx); c = 0xff000000u | (rl >> (v >> 5 & 7) * 4 & 15) * 0x110000 | (gl >> (v >> 2 & 7) * 4 & 15) * 0x1100 | (bl >> (v & 3) * 4 & 15) * 0x11; break; }
            }
            o[x] = c;
        }
    }
}

// ---- bus ----
uint8_t* DigiblastCore::page_ptr(uint32_t pa)
{
    if (pa >> 26 == RAM >> 26) return &m_ram[pa & (RAM_SIZE - 1) & ~0xfffu];
    if (pa < 0x1000 || (pa & 0xfffff000) == 0x40000000) return m_s.sram;
    return nullptr;
}
uint32_t DigiblastCore::read32(uint32_t pa) { if (uint8_t* p = page_ptr(pa)) { uint32_t v; std::memcpy(&v, p + (pa & 0xffc), 4); return v; } return ioRead(pa, 4); }
uint16_t DigiblastCore::read16(uint32_t pa) { if (uint8_t* p = page_ptr(pa)) { uint16_t v; std::memcpy(&v, p + (pa & 0xffe), 2); return v; } return uint16_t(ioRead(pa, 2)); }
uint8_t DigiblastCore::read8(uint32_t pa) { if (uint8_t* p = page_ptr(pa)) return p[pa & 0xfff]; return uint8_t(ioRead(pa, 1)); }
void DigiblastCore::write32(uint32_t pa, uint32_t v) { if (uint8_t* p = page_ptr(pa)) std::memcpy(p + (pa & 0xffc), &v, 4); else ioWrite(pa, v, 4); }
void DigiblastCore::write16(uint32_t pa, uint16_t v) { if (uint8_t* p = page_ptr(pa)) std::memcpy(p + (pa & 0xffe), &v, 2); else ioWrite(pa, v, 2); }
void DigiblastCore::write8(uint32_t pa, uint8_t v) { if (uint8_t* p = page_ptr(pa)) p[pa & 0xfff] = v; else ioWrite(pa, v, 1); }

uint32_t DigiblastCore::ioRead(uint32_t pa, int size)
{
    if (pa < 0x48000000 || pa >= 0x5c000000) return 0;
    uint32_t a = pa & ~3u, sh = (pa & 3) * 8, v;
    (void)size;
    switch (a) {
    case 0x4a000000: v = m_s.srcpnd; break;
    case 0x4a000010: v = m_s.intpnd; break;
    case 0x4a000014: v = m_s.offset; break;
    case 0x4a000018: v = m_s.subsrc; break;
    case 0x49000000: v = 0x10; break;                                       // USB host: nothing is connected
    case 0x49000008: v = 0; break;
    case 0x4b000014: case 0x4b000054: case 0x4b000094: case 0x4b0000d4: { auto& d = m_s.d[(a >> 6) & 3]; v = d.tc | (d.on ? 1u << 20 : 0); break; }
    case 0x4b000018: case 0x4b000058: case 0x4b000098: case 0x4b0000d8: v = m_s.d[(a >> 6) & 3].src; break;
    case 0x4b00001c: case 0x4b00005c: case 0x4b00009c: case 0x4b0000dc: v = m_s.d[(a >> 6) & 3].dst; break;
    case 0x4b000020: case 0x4b000060: case 0x4b0000a0: case 0x4b0000e0: v = m_s.d[(a >> 6) & 3].on ? 2 : 0; break;
    case 0x4d000000: { sync(); uint32_t n = (reg(0x4d000004) >> 14 & 1023) + 1; v = (reg(a) & 0x3ffff) | (n - 1 - uint32_t(m_s.lcd * 60 / std::max<uint32_t>(1, m_s.fclk) * 0 + (m_cpu->insn_count >> 9) % n)) << 18; break; }
    case 0x4e00000c: v = nandRead(); break;
    case 0x4e000010: v = 1; break;
    case 0x4e000014: v = ecc(); break;
    case 0x50000010: case 0x50004010: case 0x50008010: v = 6; break;
    case 0x50000018: case 0x50004018: case 0x50008018: v = 0; break;
    case 0x51000014: case 0x51000020: case 0x5100002c: case 0x51000038: sync(); v = m_s.t[(a - 0x51000014) / 12].cnt; break;
    case 0x51000040: sync(); v = m_s.t[4].cnt; break;
    case 0x52000140: v = 0; break;
    case 0x55000000: sync(); v = (reg(a) & 0x3f) | uint32_t(m_s.channel) << 8 | (m_s.count ? 0x80 : 0) | 0x40; break;
    case 0x5500000c: v = (reg(a) & 0xf000) | uint32_t(m_s.count) << 6; break;
    case 0x56000054: {
        uint32_t k = m_s.keys; v = 0xff;
        static const uint32_t b[8] = { A, L, UP, LEFT, R, B, RIGHT, DOWN };
        for (int i = 0; i < 8; i++) if (k & b[i]) v &= ~(1u << i);
        break;
    }
    case 0x56000064: {
        uint32_t k = m_s.keys; v = 0xffff;
        static const struct { uint32_t k, b; } g[7] = { { PREV, 1 }, { START, 0x100 }, { PLAY, 0x200 }, { STOP, 0x400 }, { SELECT, 0x800 }, { C, 0x1000 }, { NEXT, 0x2000 } };
        for (auto& x : g) if (k & x.k) v &= ~x.b;
        break;
    }
    case 0x56000074: v = m_tv ? 0 : 0x100; break;
    case 0x560000a8: v = m_s.eintpend; break;
    case 0x57000070: case 0x57000074: case 0x57000078: case 0x5700007c: case 0x57000080: case 0x57000084: case 0x57000088: {
        time_t t = m_wall ? time_t(m_wall) : time(nullptr); struct tm q {}; gmtime_r(&t, &q);
        const uint8_t r[7] = { bcd(q.tm_sec), bcd(q.tm_min), bcd(q.tm_hour), bcd(q.tm_mday), uint8_t(q.tm_wday + 1), bcd(q.tm_mon + 1), bcd(q.tm_year % 100) };
        v = r[(a - 0x57000070) / 4]; break;
    }
    case 0x58000000: v = reg(a) | 0x8000; break;
    case 0x5800000c: case 0x58000010: v = 0x3ff; break;
    case 0x59000004: case 0x59000024: v = 1; break;
    case 0x5a000010: v = 0xc00; break;                                       // no card answers
    default: v = (a & 0x00fff800) ? 0 : reg(a);
    }
    return v >> sh;
}

void DigiblastCore::ioWrite(uint32_t pa, uint32_t v, int size)
{
    if (pa < 0x48000000 || pa >= 0x5c000000) return;
    uint32_t a = pa & ~3u;
    bool small = !(a & 0x00fff800);
    if (size < 4 && small && a != 0x55000010 && a != 0x4a000000) { uint32_t sh = (pa & 3) * 8, m = (size == 1 ? 0xffu : 0xffffu) << sh; v = (reg(a) & ~m) | (v << sh & m); }
    switch (a) {
    case 0x4a000000: m_s.srcpnd &= ~v; uartCheck(); return;
    case 0x4a000010: m_s.intpnd &= ~v; if (!m_s.intpnd) m_s.offset = 0; update(); return;
    case 0x4a000018: m_s.subsrc &= ~v; uartCheck(); return;
    case 0x4a00001c: reg(a) = v; uartCheck(); return;
    case 0x4a000004: case 0x4a000008: reg(a) = v; update(); return;
    case 0x49000008: return;
    case 0x4b000020: case 0x4b000060: case 0x4b0000a0: case 0x4b0000e0: {
        sync();
        int n = a >> 6 & 3; auto& d = m_s.d[n]; uint32_t b = a - 0x20, con = reg(b + 0x10);
        if (v & 4) { d.on = 0; d.tc = 0; return; }
        if (v & 2 && !d.on) { d.src = reg(b) & 0x7fffffff; d.dst = reg(b + 8) & 0x7fffffff; d.tc = con & 0xfffff; }
        d.on = v & 2 ? 1 : 0;
        if (d.on && v & 1 && !(con & 1u << 23)) dma(n, !(con & 1u << 27));
        return;
    }
    case 0x4c000004: case 0x4c000010: case 0x4c000014: sync(); reg(a) = v; clocks(); return;
    case 0x4c00000c: reg(a) = v & ~4u; if (v & 4) m_cpu->halt(); return;
    case 0x4d000054: reg(0x4d000054) &= ~v; return;
    case 0x4d000058: reg(0x4d000058) &= ~v; return;
    case 0x4e000000: if (v & 0x1000) m_s.eccN = 0; reg(a) = v & ~0x1000u; return;
    case 0x4e000004: nandCommand(uint8_t(v)); return;
    case 0x4e000008: {
        uint8_t d = uint8_t(v);
        if (m_s.cmd == 0x90) { m_s.col = 0; return; }
        int n = m_s.addrN++ + (m_s.cmd == 0x60 ? 1 : 0);
        if (n == 0) { m_s.col = m_s.half == 512 ? 512 + (d & 15) : m_s.half + d; m_s.page = 0; if (m_s.half == 256) m_s.half = 0; }
        else { if (n == 1) m_s.page = 0; m_s.page |= uint32_t(d) << ((n - 1) * 8); m_s.page %= uint32_t(m_nand.size() / 528); }
        return;
    }
    case 0x4e00000c: if (m_s.cmd == 0x80 && m_s.col < 528) m_s.prog[m_s.col++] = uint8_t(v); m_s.eccBuf[m_s.eccN++ & 511] = uint8_t(v); return;
    case 0x50000020: case 0x50004020: case 0x50008020:
        serialLog += char(v); if (dbg()) fputc(char(v), stderr);
        if (serialLog.size() > 65536) serialLog.erase(0, 32768);
        uartCheck();
        return;
    case 0x51000000: case 0x51000004: sync(); reg(a) = v; return;
    case 0x51000008: {
        sync(); reg(a) = v;
        static const int base[5] = { 0, 8, 12, 16, 20 };
        for (int i = 0; i < 5; i++) {
            uint32_t b = v >> base[i]; Timer& t = m_s.t[i];
            if (b & 2) { t.cnt = t.cntb; t.acc = 0; }
            t.reload = b & (i < 4 ? 8 : 4) ? 1 : 0; t.on = b & 1;
        }
        return;
    }
    case 0x5100000c: case 0x51000018: case 0x51000024: case 0x51000030: m_s.t[(a - 0x5100000c) / 12].cntb = v & 0xffff; return;
    case 0x5100003c: m_s.t[4].cntb = v & 0xffff; return;
    case 0x54000000: {
        sync(); uint32_t old = reg(a); reg(a) = v;
        if (old & 0x10 && !(v & 0x10)) iicGo();
        return;
    }
    case 0x54000004: sync(); reg(a) = (reg(a) & 15) | (v & 0xf0); m_s.iicCount = 0; if (!(reg(0x54000000) & 0x10)) iicGo(); return;
    case 0x55000000: case 0x55000004: case 0x55000008: sync(); reg(a) = v; return;
    case 0x5500000c: sync(); reg(a) = v & 0xf000; if (!(v & 0x2000)) m_s.count = 0; return;
    case 0x55000010: for (int i = 0; i < (size == 4 ? 2 : 1); i++) if (m_s.count < 32) { m_s.fifo[(m_s.head + m_s.count++) & 31] = uint16_t(v >> (i * 16)); } return;
    case 0x560000a4: reg(a) = v; eintCheck(); return;
    case 0x560000a8: m_s.eintpend &= ~v; return;
    case 0x58000000: reg(a) = v & ~1u; if (v & 1) { m_s.subsrc |= 0x400; if (!(reg(0x4a00001c) & 0x400)) request(ADC); } return;
    }
    if (small) reg(a) = v;
}

// ---- frame ----
void DigiblastCore::runFrame()
{
    const int SLICES = 64;
    for (int i = 0; i < SLICES; i++) {
        int64_t n = std::max<int64_t>(m_s.fclk / 60 / SLICES / uint32_t(m_cpi), 200);
        uint64_t i0 = m_cpu->insn_count;
        m_cpu->run(n);
        uint64_t ran = m_cpu->insn_count - i0;
        if (ran < uint64_t(n)) m_s.idle += uint64_t(n) - ran;
        sync();
    }
    // the picture's end
    if (reg(0x4d000000) & 1) { reg(0x4d000058) |= 2; if (!(reg(0x4d00005c) & 2)) { reg(0x4d000054) |= 2; request(LCD); } }
    draw();
}

size_t DigiblastCore::readAudio(int16_t* out, size_t maxSamples)
{
    size_t n = std::min(maxSamples & ~size_t(1), m_audio.size());
    std::copy_n(m_audio.begin(), n, out);
    m_audio.erase(m_audio.begin(), m_audio.begin() + long(n));
    return n;
}

void DigiblastCore::setOption(int id, int value)
{
    if (id == 1) m_tv = value != 0;
    else if (id == 2) { if (m_cpu) sync(); m_cpi = std::clamp(value, 2, 6); }
}

bool DigiblastCore::mediaInsert(int drive, const std::string& path, std::string& error)
{
    if (drive != 0) { error = "No such drive"; return false; }
    std::ifstream f(path, std::ios::binary);
    char e[sizeof(m_s.eeprom)];
    if (f.read(e, sizeof(e))) std::memcpy(m_s.eeprom, e, sizeof(e));
    m_eepromDirty = false;
    return true;
}
bool DigiblastCore::mediaSave(int drive, const std::string& path)
{
    if (drive != 0 || !m_eepromDirty) return false;
    std::ofstream f(path, std::ios::binary);
    if (!f.write(reinterpret_cast<const char*>(m_s.eeprom), sizeof(m_s.eeprom))) return false;
    m_eepromDirty = false;
    return true;
}

// ---- save states: the machine, the written pages and the memory, packed ----
namespace { const char MAGIC[8] = { 'D', 'I', 'G', 'I', 'B', 'L', '0', '1' }; }

bool DigiblastCore::saveState(std::vector<uint8_t>& out)
{
    if (!m_cpu) return false;
    std::vector<uint8_t> raw;
    auto put = [&](const void* p, size_t n) { auto* b = static_cast<const uint8_t*>(p); raw.insert(raw.end(), b, b + n); };
    raw.reserve(RAM_SIZE + sizeof(State) + 65536);
    put(&m_s, sizeof(m_s));
    m_cpu->state([&](auto& v) { put(&v, sizeof(v)); });
    uint32_t n = uint32_t(m_written.size()); put(&n, 4);
    for (auto& w : m_written) { put(&w.first, 4); put(w.second.data(), 528); }
    put(m_ram.data(), m_ram.size());
    uint32_t size = uint32_t(raw.size()), crc = m_crc;
    uLongf len = compressBound(size);
    out.assign(MAGIC, MAGIC + 8); out.resize(16 + len);
    std::memcpy(&out[8], &size, 4); std::memcpy(&out[12], &crc, 4);
    if (compress2(&out[16], &len, raw.data(), size, 1) != Z_OK) { out.clear(); return false; }
    out.resize(16 + len);
    return true;
}

bool DigiblastCore::loadState(const std::vector<uint8_t>& in)
{
    if (!m_cpu || in.size() < 16 || std::memcmp(in.data(), MAGIC, 8)) return false;
    uint32_t size, crc; std::memcpy(&size, &in[8], 4); std::memcpy(&crc, &in[12], 4);
    if (crc != m_crc || size < RAM_SIZE + sizeof(State) || size > RAM_SIZE + 0x6000000) return false;
    std::vector<uint8_t> raw(size); uLongf len = size;
    if (uncompress(raw.data(), &len, &in[16], uLong(in.size() - 16)) != Z_OK || len != size) return false;
    size_t cpu = 0; m_cpu->state([&](auto& v) { cpu += sizeof(v); });
    size_t at = sizeof(State) + cpu; uint32_t n;
    if (at + 4 > size) return false;
    std::memcpy(&n, &raw[at], 4); at += 4;
    if (uint64_t(at) + uint64_t(n) * 532 + RAM_SIZE != size) return false;
    at = 0;
    auto get = [&](void* p, size_t k) { std::memcpy(p, &raw[at], k); at += k; };
    get(&m_s, sizeof(m_s));
    m_s.head &= 31; m_s.count = std::clamp(m_s.count, 0, 32); m_s.channel &= 1; m_s.col = std::clamp(m_s.col, 0, 528); m_s.fclk = std::max<uint32_t>(m_s.fclk, 1000000);
    if (!(m_s.pos >= 0 && m_s.pos < 16)) m_s.pos = 0;
    m_cpu->state([&](auto& v) { get(&v, sizeof(v)); });
    at += 4; m_written.clear();
    for (uint32_t i = 0; i < n; i++) { uint32_t p; get(&p, 4); auto& v = m_written[p]; v.resize(528); get(v.data(), 528); }
    get(m_ram.data(), m_ram.size());
    m_cpu->flush_tlb();
    m_audio.clear(); draw();
    return true;
}
