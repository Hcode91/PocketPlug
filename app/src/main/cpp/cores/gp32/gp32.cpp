// PocketPlug - GamePark GP32. See gp32.h.
// SPDX-License-Identifier: GPL-3.0-or-later
#include "gp32.h"
#include <algorithm>
#include <cstring>
#include <ctime>
#include <fstream>
#include <zlib.h>

namespace {
enum { TICK = 8, TIMER0 = 10, DMA0 = 17, URXD0 = 23, IIC = 27, UTXD0 = 28, ADC = 31 };
// the card's pins, as they are active
enum { CE = 1, CLE = 2, ALE = 4, WE = 8, RE = 16 };
uint8_t bcd(int v) { return uint8_t(v / 10 << 4 | v % 10); }
}

Gp32Core::Gp32Core() : m_ram(RAM_SIZE, 0), m_fb(W * H, 0xff000000) { std::memset(m_s.eeprom, 0xff, sizeof(m_s.eeprom)); }

bool Gp32Core::load(const std::vector<RomFile>& roms, std::string& error)
{
    // the newest firmware there is: 1.6.6 plays what the others do
    static const char* const order[] = { "gp32166m.bin", "gp32157e.bin", "gp32156k.bin", "gp32100k.bin", "gp32mfv2.bin" };
    for (const char* n : order) for (auto& r : roms) if (m_rom.empty() && r.name == n && r.data.size() == ROM_SIZE) m_rom = r.data;
    if (m_rom.empty()) { error = "The GP32's firmware (gp32166m.bin) is missing"; return false; }
    for (auto& r : roms) {
        size_t n = r.data.size(), head = n % (32 * PAGE);
        if (n < 0x100000 || (head && head != 0x400)) continue;
        if (head) {
            m_id[0] = r.data[0]; m_id[1] = r.data[1];
            for (size_t i = 0; i < 256; i++) m_unique[i] = r.data[256 + i % 16] ^ (i & 16 ? 0xff : 0); // each card's own number, which its game is locked to
            std::copy_n(r.data.begin() + 272, 16, m_unique + 256);
        }
        m_card.assign(r.data.begin() + long(head), r.data.end());
        if (!head) { m_id[0] = 0xec; m_id[1] = m_card.size() > 0x4000000 ? 0x79 : m_card.size() > 0x2200000 ? 0x76 : m_card.size() > 0x1100000 ? 0x75 : 0x73; }
        m_crc = uint32_t(crc32(0, r.data.data(), uInt(n)));
    }
    delete m_cpu; m_cpu = new didj::ARM926(this);
    reset();
    return true;
}

void Gp32Core::reset()
{
    uint8_t e[sizeof(m_s.eeprom)]; std::memcpy(e, m_s.eeprom, sizeof(e));
    m_s = State(); std::memcpy(m_s.eeprom, e, sizeof(e));
    std::fill(m_ram.begin(), m_ram.end(), uint8_t(0));
    m_audio.clear();
    reg(0x14400008) = 0xffffffff;
    reg(0x14800000) = 0xffffff; reg(0x14800004) = 0x5c080; reg(0x14800008) = 0x28080; reg(0x1480000c) = 0xfff8; reg(0x14800010) = 4;
    reg(0x15800000) = 0x3fc4;
    m_s.fclk = 12000000; m_s.status = 0xc0; m_s.boot = m_card.empty() ? 0 : 1;
    if (!m_cpu) return;
    m_cpu->cpu_id = 0x41129200; m_cpu->cache_type = 0x0d172172;
    m_cpu->reset(); m_cpu->set_irq(false); m_cpu->r[15] = 0;
    m_s.last = m_cpu->insn_count;
}

void Gp32Core::update()
{
    uint32_t mod = reg(0x14400004), p = m_s.srcpnd & ~reg(0x14400008);
    if (!m_s.intpnd && (p & ~mod)) { int n = __builtin_ctz(p & ~mod); m_s.intpnd = 1u << n; m_s.offset = uint32_t(n); }
    m_cpu->set_irq(m_s.intpnd != 0);
    m_cpu->set_fiq((p & mod) != 0);
}

// ---- time ----
void Gp32Core::clocks()
{
    uint32_t v = reg(0x14800004), m = (v >> 12 & 0xff) + 8, p = (v >> 4 & 63) + 2, s = v & 3;
    m_s.fclk = uint32_t(uint64_t(m) * 12000000 / (uint64_t(p) << s));
    if (reg(0x14800010) & 0x10) m_s.fclk = 12000000 / std::max<uint32_t>(1, (reg(0x14800010) & 7) * 2);
}

void Gp32Core::sync()
{
    uint64_t n = m_cpu->insn_count + m_s.idle, d = n - m_s.last;
    m_s.last = n;
    while (d) { uint32_t k = uint32_t(std::min<uint64_t>(d, 20000)); advance(k * uint32_t(m_cpi)); d -= k; }
}

void Gp32Core::advance(uint32_t cycles)
{
    const uint64_t f = m_s.fclk, p = pclk();
    const uint32_t cfg0 = reg(0x15100000), cfg1 = reg(0x15100004);
    m_s.lcd += uint64_t(cycles) * 60; if (m_s.lcd >= f) m_s.lcd %= f;
    for (int i = 0; i < 5; i++) {
        Timer& t = m_s.t[i];
        if (!t.on) continue;
        uint64_t rate = p / (((i < 2 ? cfg0 : cfg0 >> 8) & 0xff) + 1) / (2u << std::min<uint32_t>(cfg1 >> (i * 4) & 15, 3));
        t.acc += cycles * rate;
        uint64_t n = t.acc / f; t.acc %= f;
        while (n) {
            if (n <= t.cnt) { t.cnt -= uint32_t(n); break; }
            n -= t.cnt + 1;
            // a timer can ask for a transfer instead of an interrupt
            if ((cfg1 >> 20 & 15) == uint32_t(i + 1)) { for (int c : { 0, 2, 3 }) { uint32_t con = reg(0x14600008 + uint32_t(c) * 0x20); if (m_s.d[c].on && con & 1u << 23 && (con >> 24 & 3) == 3) dma(c, !(con & 1u << 26)); } }
            else request(TIMER0 + i);
            if (!t.reload || !t.cntb) { t.cnt = 0; t.on = t.reload; break; }
            t.cnt = t.cntb;
        }
    }
    if (reg(0x15700044) & 0x80) {
        m_s.tick += uint64_t(cycles) * 128; uint64_t per = f * ((reg(0x15700044) & 127) + 1);
        while (m_s.tick >= per) { m_s.tick -= per; request(TICK); }
    }
    if (m_s.iicWait > 0 && (m_s.iicWait -= int32_t(cycles)) <= 0) {
        m_s.iicWait = 0; m_s.iicCount++;
        if (reg(0x15400000) & 0x20) { reg(0x15400000) |= 0x10; request(IIC); }
    }
    audioSlots(cycles);
}

// ---- DMA and sound ----
void Gp32Core::dma(int ch, bool once)
{
    auto& d = m_s.d[ch]; uint32_t b = 0x14600000 + uint32_t(ch) * 0x20, con = reg(b + 8);
    int dsz = con >> 20 & 3, n = con >> 27 & 1 ? 4 : 1;
    uint32_t si = reg(b) & 1u << 29 ? 0 : 1u << dsz, di = reg(b + 4) & 1u << 29 ? 0 : 1u << dsz;
    while (d.tc) {
        d.tc--;
        for (int i = 0; i < n; i++) {
            if (dsz == 0) write8(d.dst, read8(d.src)); else if (dsz == 1) write16(d.dst, read16(d.src)); else write32(d.dst, read32(d.src));
            d.src += si; d.dst += di;
        }
        if (once) break;
    }
    if (!d.tc) {
        if (con & 1u << 22) { d.on = 0; reg(b + 0x18) &= ~2u; }
        else { d.src = reg(b) & 0x1fffffff; d.dst = reg(b + 4) & 0x1fffffff; d.tc = con & 0xfffff; }
        if (con & 1u << 28) request(DMA0 + ch);
    }
}

void Gp32Core::audioSlots(uint32_t cycles)
{
    const uint32_t con = reg(0x15508000), mod = reg(0x15508004), psr = reg(0x15508008);
    if (!(con & 1)) return;
    const uint64_t fs = pclk() / (((psr >> 5 & 31) + 1) * (mod & 4 ? 384 : 256));
    if (fs < 4000 || fs > 100000) return;
    m_s.slot += uint64_t(cycles) * fs * 2;
    const uint64_t f = m_s.fclk;
    for (; m_s.slot >= f; m_s.slot -= f) {
        const uint32_t dc = reg(0x14600048);
        if (m_s.count < 8 && m_s.d[2].on && dc & 1u << 23 && (dc >> 24 & 3) == 0) dma(2, !(dc & 1u << 26));
        m_s.channel ^= 1;
        uint16_t v = 0;
        if (m_s.count) { v = m_s.fifo[m_s.head]; m_s.head = (m_s.head + 1) & 15; m_s.count--; }
        m_s.out[m_s.channel] = int16_t(mod & 8 ? v : v << 8);
        if (!m_s.channel) continue;
        for (m_s.pos += 44100.0 / double(fs); m_s.pos >= 1; m_s.pos -= 1)
            if (m_audio.size() < 44100) { m_audio.push_back(m_s.out[0]); m_audio.push_back(m_s.out[1]); }
    }
}

// ---- I2C: the EEPROM with the owner's name and settings, a byte at a time ----
void Gp32Core::iicGo()
{
    uint32_t& con = reg(0x15400000); uint32_t& st = reg(0x15400004); uint32_t& ds = reg(0x1540000c);
    const int mode = st >> 6 & 3;
    if (!(st & 0x20)) { m_s.iicSel = 0; m_s.iicWait = 0; return; }
    uint32_t nack = 0;
    if (!m_s.iicCount) { m_s.iicSel = (ds & 0xf0) == 0xa0; nack = !m_s.iicSel; }
    else if (mode == 2) {
        ds = m_s.iicSel ? m_s.eeprom[m_s.iicAddr & 0x1fff] : 0xff;
        m_s.iicAddr = (m_s.iicAddr + 1) & 0x1fff;
    } else if (m_s.iicSel) {
        const uint8_t v = uint8_t(ds);
        if (m_s.iicCount == 1) m_s.iicAddr = v << 8;
        else if (m_s.iicCount == 2) m_s.iicAddr |= v;
        else { uint8_t& e = m_s.eeprom[m_s.iicAddr & 0x1fff]; if (e != v) m_eepromDirty = true; e = v; m_s.iicAddr = (m_s.iicAddr & ~31) | ((m_s.iicAddr + 1) & 31); }
    } else nack = 1;
    st = (st & ~1u) | nack;
    const uint64_t t = 9ull * (con & 0x40 ? 512 : 16) * ((con & 15) + 1) * m_s.fclk / std::max<uint32_t>(1, pclk());
    m_s.iicWait = int32_t(std::min<uint64_t>(t, 1000000)) + 1;
}

// ---- the SmartMedia card: NAND flash in pages of 512 + 16 bytes ----
std::vector<uint8_t>& Gp32Core::page(uint32_t p)
{
    auto i = m_written.find(p);
    if (i != m_written.end()) return i->second;
    auto& v = m_written[p]; const size_t o = size_t(p) * PAGE;
    if (o + PAGE <= m_card.size()) v.assign(m_card.begin() + long(o), m_card.begin() + long(o) + PAGE); else v.assign(PAGE, 0xff);
    return v;
}

void Gp32Core::cardPins()
{
    const uint32_t pd = reg(0x15600024), pe = reg(0x15600030);
    const uint8_t now = uint8_t((pd & 0x80 ? 0 : CE) | (pe & 0x20 ? CLE : 0) | (pe & 0x10 ? ALE : 0) | (pe & 8 ? 0 : WE) | (pd & 0x100 ? 0 : RE)), was = m_s.pins;
    m_s.pins = now;
    if (m_card.empty() || !(now & CE)) return;
    if (was & WE && !(now & WE)) cardWrite(m_s.tx);                 // it takes a byte as the write pin goes back up
    if (now & RE && !(was & RE)) m_s.rx = cardRead();
}

void Gp32Core::cardWrite(uint8_t c)
{
    if (m_s.pins & CLE) {
        switch (c) {
        case 0x00: m_s.half = 0; break;
        case 0x01: m_s.half = 256; break;
        case 0x50: m_s.half = 512; break;
        case 0x80: std::memset(m_s.prog, 0xff, sizeof(m_s.prog)); break;
        case 0x10: { auto& v = page(m_s.page); for (int i = 0; i < PAGE; i++) v[size_t(i)] &= m_s.prog[i]; m_cardDirty = true; break; }
        case 0xd0: for (uint32_t i = 0; i < 32; i++) { auto& v = page((m_s.page & ~31u) + i); std::fill(v.begin(), v.end(), uint8_t(0xff)); } m_cardDirty = true; break;
        case 0x65: case 0xb5: m_s.boot = 0; m_s.unique = m_s.cmd == (c == 0x65 ? 0x30 : 0x5a); break;
        case 0xff: m_s.half = 0; m_s.unique = 0; break;
        }
        if (c != 0x10 && c != 0xd0) m_s.addrN = 0;
        m_s.col = 0; m_s.cmd = c;
    } else if (m_s.pins & ALE) {
        if (m_s.cmd == 0x90) { m_s.col = 0; return; }
        const int n = m_s.addrN++ + (m_s.cmd == 0x60 ? 1 : 0);
        if (n == 0) { m_s.col = m_s.half == 512 ? 512 + (c & 15) : m_s.half + c; m_s.page = 0; if (m_s.half == 256) m_s.half = 0; }
        else if (n < 4) { if (n == 1) m_s.page = 0; m_s.page |= uint32_t(c) << ((n - 1) * 8); m_s.page %= uint32_t(m_card.size() / PAGE); }
    } else if (m_s.cmd == 0x80 && m_s.col < PAGE) m_s.prog[m_s.col++] = c;
}

uint8_t Gp32Core::cardRead()
{
    if (m_s.cmd == 0x70) return m_s.status;
    if (m_s.cmd == 0x90) { const uint8_t id[4] = { m_id[0], m_id[1], 0xa5, 0xc0 }; return id[m_s.col++ & 3]; }
    if (m_s.unique) { const int o = m_s.col >= 512 ? m_s.col - 256 : m_s.col; m_s.col = std::min(m_s.col + 1, PAGE); return m_s.page == 0 && (o < 256 || m_s.col > 512) && o < 272 ? m_unique[o] : 0; }
    if (m_s.col >= PAGE) { m_s.page = (m_s.page + 1) % uint32_t(m_card.size() / PAGE); m_s.col = m_s.cmd == 0x50 ? 512 : 0; }
    uint8_t v = m_card[size_t(m_s.page) * PAGE + size_t(m_s.col)];
    if (!m_written.empty()) { auto i = m_written.find(m_s.page); if (i != m_written.end()) v = i->second[size_t(m_s.col)]; }
    m_s.col++;
    return v;
}

// ---- the picture: each of the screen's lines is a column, from the bottom up ----
void Gp32Core::draw()
{
    const uint32_t c1 = reg(0x14a00000), c2 = reg(0x14a00004), c3 = reg(0x14a00008), c5 = reg(0x14a00010);
    if (!(c1 & 1)) { std::fill(m_fb.begin(), m_fb.end(), 0xff000000u); return; }
    auto colour = [](uint32_t v) { const uint32_t i = v << 2 & 4, r = (v >> 8 & 0xf8) | i, g = (v >> 3 & 0xf8) | i, b = (v << 2 & 0xf8) | i; return 0xff000000u | (r | r >> 5) << 16 | (g | g >> 5) << 8 | (b | b >> 5); };
    const int bpp = 1 << (c1 >> 1 & 7), cols = std::min<int>(W, int(c2 >> 14 & 1023) + 1), rows = std::min<int>(H, int(c3 >> 8 & 2047) + 1);
    const uint32_t at = reg(0x14a00014) << 1, off = reg(0x14a0001c) >> 11 & 2047, pw = reg(0x14a0001c) & 2047;
    const uint32_t* pal = &m_s.io[slot(0x14a00400)];
    const int flip = c5 & 1 ? (c5 & 2 ? 2 : 1) : c5 & 2 ? 0 : 3;    // the order of the bytes in a word of the picture
    uint32_t pen[256]; if (bpp <= 8) for (int i = 0; i < 1 << bpp; i++) pen[i] = colour(pal[i]);
    std::fill(m_fb.begin(), m_fb.end(), 0xff000000u);
    for (int x = 0; x < cols; x++) {
        const uint32_t row = at + uint32_t(x) * (pw + off) * 2 - RAM;
        if (uint64_t(row) + uint64_t(rows) * uint64_t(bpp) / 8 + 4 > RAM_SIZE) continue;
        const uint8_t* m = &m_ram[row];
        uint32_t* o = &m_fb[size_t(H - 1) * W + size_t(x)];
        for (int y = 0; y < rows; y++, o -= W) {
            if (bpp == 16) *o = colour(uint32_t(m[(y * 2) ^ flip] << 8 | m[(y * 2 + 1) ^ flip]));
            else if (bpp == 8) *o = pen[m[y ^ flip]];
            else *o = pen[m[(y * bpp >> 3) ^ flip] >> (8 - bpp - (y * bpp & 7)) & ((1 << bpp) - 1)];
        }
    }
}

// ---- bus ----
uint8_t* Gp32Core::page_ptr(uint32_t pa)
{
    if (pa >> 24 == RAM >> 24) return &m_ram[pa & (RAM_SIZE - 1) & ~0xfffu];
    if (pa < ROM_SIZE) return &m_rom[pa & ~0xfffu];
    return nullptr;
}
uint32_t Gp32Core::read32(uint32_t pa) { if (uint8_t* p = page_ptr(pa)) { uint32_t v; std::memcpy(&v, p + (pa & 0xffc), 4); return v; } return ioRead(pa); }
uint16_t Gp32Core::read16(uint32_t pa) { if (uint8_t* p = page_ptr(pa)) { uint16_t v; std::memcpy(&v, p + (pa & 0xffe), 2); return v; } return uint16_t(ioRead(pa)); }
uint8_t Gp32Core::read8(uint32_t pa) { if (uint8_t* p = page_ptr(pa)) return p[pa & 0xfff]; return uint8_t(ioRead(pa)); }
void Gp32Core::write32(uint32_t pa, uint32_t v) { if (pa < ROM_SIZE) return; if (uint8_t* p = page_ptr(pa)) std::memcpy(p + (pa & 0xffc), &v, 4); else ioWrite(pa, v, 4); }
void Gp32Core::write16(uint32_t pa, uint16_t v) { if (pa < ROM_SIZE) return; if (uint8_t* p = page_ptr(pa)) std::memcpy(p + (pa & 0xffe), &v, 2); else ioWrite(pa, v, 2); }
void Gp32Core::write8(uint32_t pa, uint8_t v) { if (pa < ROM_SIZE) return; if (uint8_t* p = page_ptr(pa)) p[pa & 0xfff] = v; else ioWrite(pa, v, 1); }

uint32_t Gp32Core::ioRead(uint32_t pa)
{
    if (pa < 0x14000000 || pa >= 0x15c00000) return 0;
    const uint32_t a = pa & ~3u; uint32_t v;
    switch (a) {
    case 0x14400000: v = m_s.srcpnd; break;
    case 0x14400010: v = m_s.intpnd; break;
    case 0x14400014: v = m_s.offset; break;
    case 0x1460000c: case 0x1460002c: case 0x1460004c: case 0x1460006c: { auto& d = m_s.d[a >> 5 & 3]; v = d.tc | (d.on ? 1u << 20 : 0); break; }
    case 0x14600010: case 0x14600030: case 0x14600050: case 0x14600070: v = m_s.d[a >> 5 & 3].src; break;
    case 0x14600014: case 0x14600034: case 0x14600054: case 0x14600074: v = m_s.d[a >> 5 & 3].dst; break;
    case 0x14600018: case 0x14600038: case 0x14600058: case 0x14600078: v = m_s.d[a >> 5 & 3].on ? 2 : 0; break;
    case 0x14a00000: {                                              // the line being shown, counted down
        sync(); const uint32_t n = reg(0x14a00004) >> 14 & 1023, l = uint32_t(m_s.lcd * (n + 10) / std::max<uint32_t>(1, m_s.fclk));
        v = (reg(a) & 0x3ffff) | (l < n ? n - l : 0) << 18; break;
    }
    case 0x15000010: case 0x15004010: v = 6; break;
    case 0x15000018: case 0x15004018: v = 0; break;
    case 0x15100014: case 0x15100020: case 0x1510002c: case 0x15100038: sync(); v = m_s.t[(a - 0x15100014) / 12].cnt; break;
    case 0x15100040: sync(); v = m_s.t[4].cnt; break;
    case 0x15400004: v = reg(a) & ~0xeu; break;
    case 0x15508000: sync(); v = (reg(a) & 0x3f) | uint32_t(m_s.channel) << 8 | (m_s.count ? 0x80 : 0) | 0x40; break;
    case 0x1550800c: v = (reg(a) & 0xf00) | uint32_t(m_s.count) << 4; break;
    case 0x1560000c: {
        static const struct { uint32_t k, b; } g[8] = { { R, 0x8000 }, { L, 0x1000 }, { DOWN, 0x200 }, { UP, 0x800 }, { LEFT, 0x100 }, { RIGHT, 0x400 }, { B, 0x2000 }, { A, 0x4000 } };
        v = (reg(a) & ~0xffffu) | 0xff00 | m_s.rx;
        for (auto& x : g) if (m_keys & x.k) v &= ~x.b;
        break;
    }
    case 0x15600024: v = reg(a) | 0x240; break;                     // ready, and may be written
    case 0x15600030: v = (reg(a) & ~4u) | 0xc0 | (m_card.empty() ? 4 : 0); if (m_keys & SELECT) v &= ~0x80u; if (m_keys & START) v &= ~0x40u; break;
    case 0x15700070: case 0x15700074: case 0x15700078: case 0x1570007c: case 0x15700080: case 0x15700084: case 0x15700088: {
        time_t t = m_wall ? time_t(m_wall) : time(nullptr); struct tm q {}; gmtime_r(&t, &q);
        const uint8_t r[7] = { bcd(q.tm_sec), bcd(q.tm_min), bcd(q.tm_hour), bcd(q.tm_mday), uint8_t(q.tm_wday + 1), bcd(q.tm_mon + 1), bcd(q.tm_year % 100) };
        v = r[(a - 0x15700070) / 4]; break;
    }
    case 0x15800000: v = reg(a) | 0x8000; break;
    case 0x15800004: v = 0x3ff; break;
    case 0x15900004: case 0x15900008: v = 1; break;
    default: v = reg(a);
    }
    return v >> ((pa & 3) * 8);
}

void Gp32Core::ioWrite(uint32_t pa, uint32_t v, int size)
{
    if (pa < 0x14000000 || pa >= 0x15c00000) return;
    const uint32_t a = pa & ~3u;
    if (size < 4 && a != 0x15508010 && a != 0x14400000) { const uint32_t sh = (pa & 3) * 8, m = (size == 1 ? 0xffu : 0xffffu) << sh; v = (reg(a) & ~m) | (v << sh & m); }
    switch (a) {
    case 0x14400000: m_s.srcpnd &= ~v; update(); return;
    case 0x14400010: m_s.intpnd &= ~v; if (!m_s.intpnd) m_s.offset = 0; update(); return;
    case 0x14400004: case 0x14400008: reg(a) = v; update(); return;
    case 0x14600018: case 0x14600038: case 0x14600058: case 0x14600078: {
        sync();
        const int n = a >> 5 & 3; auto& d = m_s.d[n]; const uint32_t b = a - 0x18, con = reg(b + 8);
        if (v & 4) { d.on = 0; d.tc = 0; return; }
        if (v & 2 && !d.on) { d.src = reg(b) & 0x1fffffff; d.dst = reg(b + 4) & 0x1fffffff; d.tc = con & 0xfffff; }
        d.on = v & 2 ? 1 : 0;
        if (d.on && v & 1 && !(con & 1u << 23)) dma(n, !(con & 1u << 26));
        return;
    }
    case 0x14800004: case 0x14800010: case 0x14800014: sync(); reg(a) = v; clocks(); return;
    case 0x1480000c: reg(a) = v & ~4u; if (v & 4) m_cpu->halt(); return;
    case 0x15100000: case 0x15100004: sync(); reg(a) = v; return;
    case 0x15100008: {
        sync(); reg(a) = v;
        static const int base[5] = { 0, 8, 12, 16, 20 };
        for (int i = 0; i < 5; i++) {
            const uint32_t b = v >> base[i]; Timer& t = m_s.t[i];
            if (b & 2) { t.cnt = t.cntb; t.acc = 0; }
            t.reload = b & (i < 4 ? 8 : 4) ? 1 : 0; t.on = b & 1;
        }
        return;
    }
    case 0x1510000c: case 0x15100018: case 0x15100024: case 0x15100030: m_s.t[(a - 0x1510000c) / 12].cntb = v & 0xffff; reg(a) = v; return;
    case 0x1510003c: m_s.t[4].cntb = v & 0xffff; reg(a) = v; return;
    case 0x15400000: { sync(); const uint32_t old = reg(a); reg(a) = v; if (old & 0x10 && !(v & 0x10)) iicGo(); return; }
    case 0x15400004: sync(); reg(a) = (reg(a) & 15) | (v & 0xf0); m_s.iicCount = 0; if (!(reg(0x15400000) & 0x10)) iicGo(); return;
    case 0x15508000: case 0x15508004: case 0x15508008: sync(); reg(a) = v; return;
    case 0x15508010: for (int i = 0; i < (size == 4 ? 2 : 1); i++) if (m_s.count < 16) { m_s.fifo[(m_s.head + m_s.count++) & 15] = uint16_t(v >> (i * 16)); } return;
    case 0x1560000c: reg(a) = v; m_s.tx = uint8_t(v); return;
    case 0x15600024: case 0x15600030: reg(a) = v; cardPins(); return;
    case 0x15800000: reg(a) = v & ~1u; if (v & 1) request(ADC); return;
    }
    reg(a) = v;
}

// ---- frame ----
void Gp32Core::runFrame()
{
    const int SLICES = 64;
    const uint32_t held = m_keys;
    // the firmware's PLAY and its list of games: A is pressed until it reads the card's number, which only a game's start does
    if (m_s.boot && m_start) { if (++m_s.boot > 1500) m_s.boot = 0; else if (m_s.boot > 100 && m_s.boot % 24 < 8) m_keys |= A; }
    for (int i = 0; i < SLICES; i++) {
        const int64_t n = std::max<int64_t>(m_s.fclk / 60 / SLICES / uint32_t(m_cpi), 200);
        const uint64_t i0 = m_cpu->insn_count;
        m_cpu->run(n);
        const uint64_t ran = m_cpu->insn_count - i0;
        if (ran < uint64_t(n)) m_s.idle += uint64_t(n) - ran;
        sync();
    }
    m_keys = held;
    draw();
}

size_t Gp32Core::readAudio(int16_t* out, size_t maxSamples)
{
    const size_t n = std::min(maxSamples & ~size_t(1), m_audio.size());
    std::copy_n(m_audio.begin(), n, out);
    m_audio.erase(m_audio.begin(), m_audio.begin() + long(n));
    return n;
}

void Gp32Core::setOption(int id, int value)
{
    if (id == 1) { if (m_cpu) sync(); m_cpi = std::clamp(value, 2, 6); }
    else if (id == 2) m_start = value != 0;
}

// ---- what the card and the EEPROM hold ----
bool Gp32Core::mediaInsert(int drive, const std::string& path, std::string& error)
{
    std::ifstream f(path, std::ios::binary);
    std::vector<char> b((std::istreambuf_iterator<char>(f)), {});
    if (drive == 1) { if (b.size() == sizeof(m_s.eeprom)) std::memcpy(m_s.eeprom, b.data(), b.size()); m_eepromDirty = false; return true; }
    if (drive != 0) { error = "No such drive"; return false; }
    m_written.clear();
    for (size_t o = 0; o + 4 + PAGE <= b.size(); o += 4 + PAGE) {
        uint32_t p; std::memcpy(&p, &b[o], 4);
        if (size_t(p) * PAGE < m_card.size()) m_written[p].assign(b.begin() + long(o) + 4, b.begin() + long(o) + 4 + PAGE);
    }
    m_cardDirty = false;
    return true;
}
bool Gp32Core::mediaSave(int drive, const std::string& path)
{
    if (drive == 1 ? !m_eepromDirty : drive != 0 || !m_cardDirty) return false;
    std::ofstream f(path, std::ios::binary);
    if (drive == 1) f.write(reinterpret_cast<const char*>(m_s.eeprom), sizeof(m_s.eeprom));
    else for (auto& w : m_written) { f.write(reinterpret_cast<const char*>(&w.first), 4); f.write(reinterpret_cast<const char*>(w.second.data()), PAGE); }
    if (!f) return false;
    (drive == 1 ? m_eepromDirty : m_cardDirty) = false;
    return true;
}

// ---- save states: the machine, the written pages and the memory, packed ----
namespace { const char MAGIC[8] = { 'G', 'P', '3', '2', 'S', 'T', '0', '1' }; }

bool Gp32Core::saveState(std::vector<uint8_t>& out)
{
    if (!m_cpu) return false;
    std::vector<uint8_t> raw;
    auto put = [&](const void* p, size_t n) { auto* b = static_cast<const uint8_t*>(p); raw.insert(raw.end(), b, b + n); };
    raw.reserve(RAM_SIZE + sizeof(State) + 65536);
    put(&m_s, sizeof(m_s));
    m_cpu->state([&](auto& v) { put(&v, sizeof(v)); });
    uint32_t n = uint32_t(m_written.size()); put(&n, 4);
    for (auto& w : m_written) { put(&w.first, 4); put(w.second.data(), PAGE); }
    put(m_ram.data(), m_ram.size());
    uint32_t size = uint32_t(raw.size()), crc = m_crc;
    uLongf len = compressBound(size);
    out.assign(MAGIC, MAGIC + 8); out.resize(16 + len);
    std::memcpy(&out[8], &size, 4); std::memcpy(&out[12], &crc, 4);
    if (compress2(&out[16], &len, raw.data(), size, 1) != Z_OK) { out.clear(); return false; }
    out.resize(16 + len);
    return true;
}

bool Gp32Core::loadState(const std::vector<uint8_t>& in)
{
    if (!m_cpu || in.size() < 16 || std::memcmp(in.data(), MAGIC, 8)) return false;
    uint32_t size, crc; std::memcpy(&size, &in[8], 4); std::memcpy(&crc, &in[12], 4);
    if (crc != m_crc || size < RAM_SIZE + sizeof(State) || size > RAM_SIZE + 0x9000000) return false;
    std::vector<uint8_t> raw(size); uLongf len = size;
    if (uncompress(raw.data(), &len, &in[16], uLong(in.size() - 16)) != Z_OK || len != size) return false;
    size_t cpu = 0; m_cpu->state([&](auto& v) { cpu += sizeof(v); });
    size_t at = sizeof(State) + cpu; uint32_t n;
    if (at + 4 > size) return false;
    std::memcpy(&n, &raw[at], 4);
    if (uint64_t(at) + 4 + uint64_t(n) * (4 + PAGE) + RAM_SIZE != size) return false;
    at = 0;
    auto get = [&](void* p, size_t k) { std::memcpy(p, &raw[at], k); at += k; };
    get(&m_s, sizeof(m_s));
    m_s.head &= 15; m_s.count = std::clamp(m_s.count, 0, 16); m_s.channel &= 1; m_s.col = std::clamp(m_s.col, 0, PAGE); m_s.fclk = std::max<uint32_t>(m_s.fclk, 800000);
    m_s.page %= std::max<uint32_t>(1, uint32_t(m_card.size() / PAGE));
    if (!(m_s.pos >= 0 && m_s.pos < 16)) m_s.pos = 0;
    m_cpu->state([&](auto& v) { get(&v, sizeof(v)); });
    at += 4; m_written.clear();
    for (uint32_t i = 0; i < n; i++) { uint32_t p; get(&p, 4); auto& v = m_written[p]; v.resize(PAGE); get(v.data(), PAGE); }
    get(m_ram.data(), m_ram.size());
    m_cardDirty = !m_written.empty(); m_eepromDirty = true;
    m_cpu->flush_tlb();
    m_audio.clear(); draw();
    return true;
}
