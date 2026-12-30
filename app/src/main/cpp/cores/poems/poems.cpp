// PocketPlug - Hudson / Konami "PLAY-POEMS" plug and plays (see poems.h)
// SPDX-License-Identifier: BSD-3-Clause

#include "poems.h"
#include <algorithm>
#include <cmath>
#include <cstddef>
#include <cstdio>
#include <cstring>
#ifdef POEMS_DEBUG
#include <cstdlib>
#include <map>
#endif

namespace {
constexpr int LINE = PoemsCore::CLOCK / 60 / PoemsCore::LINES;
constexpr float SWING_MIN = 11, SWING_MAX = 48, SWING_AHEAD = 0, SWING_SIDE = 30;
constexpr int BYTE = PoemsCore::CLOCK / 960;         // a frame of the 9600 baud link
uint8_t rev8(uint32_t v) { uint8_t r = 0; for (int i = 0; i < 8; i++) r = uint8_t(r << 1 | (v >> i & 1)); return r; }
}

bool PoemsCore::load(const std::vector<RomFile>& roms, std::string& error)
{
    m_romv.assign(0x800000, 0);
    bool got = false;
    for (auto& r : roms) if (r.name == m_cfg.romName) {
        if (r.data.size() != m_cfg.romSize) { error = r.name + " has the wrong size"; return false; }
        std::copy(r.data.begin(), r.data.end(), m_romv.begin()); got = true;
    }
    if (!got) { error = "Missing " + m_cfg.romName; return false; }
    if (!m_cfg.eepromName.empty()) {
        m_eeprom.assign(0x400, 0xff);
        for (auto& r : roms) if (r.name == m_cfg.eepromName && r.data.size() == 0x400) m_eeprom = r.data;
    }
    m_ramv.assign(0x40000, 0);
    m_rom = m_romv.data(); m_romMask = 0x7fffff;
    m_ram = m_ramv.data(); m_ramMask = 0x3ffff;
    m_fb.assign(size_t(W) * H, 0xff000000u);

    // the configuration of the chip's CPU, as MAME recovered it from the firmware
    using X = poems::xtensa_device;
    m_cpu.set_bus(this);
    m_cpu.set_startupvector(0x40);
    m_cpu.set_xea1(true);
    m_cpu.set_num_aregs(32);
    m_cpu.set_user_exception_vector(0x2c000184);
    m_cpu.set_kernel_exception_vector(0x2c000194);
    for (int l = 2; l <= 5; l++) m_cpu.set_interrupt_vector(l, 0x2c0001a4u + uint32_t(l - 2) * 0x10);
    m_cpu.set_window_vector_base(0x2c000000);
    static const struct { int level; X::irq_type type; } IRQS[6] = {
        { 2, X::IRQ_TIMER }, { 1, X::IRQ_SOFTWARE }, { 1, X::IRQ_LEVEL }, { 2, X::IRQ_EDGE }, { 3, X::IRQ_EDGE }, { 4, X::IRQ_EDGE } };
    for (int i = 0; i < 6; i++) { m_cpu.set_irq_level(i, IRQS[i].level); m_cpu.set_irq_type(i, IRQS[i].type); }
    m_cpu.set_timer_interrupt(0, 0);
    m_cpu.start();
    reset();
    return true;
}

void PoemsCore::reset()
{
    // the pedometer isn't part of the console: switching that off and on leaves it alone
    const auto mem = std::vector<uint8_t>(m_s.pedo.mem, m_s.pedo.mem + sizeof(m_s.pedo.mem));
    const int64_t wall = m_s.pedo.wall;
    m_s = State();
    std::copy(mem.begin(), mem.end(), m_s.pedo.mem); m_s.pedo.wall = wall;
    m_s.intMask = 0xffffffffu;
    std::fill(m_ramv.begin(), m_ramv.end(), 0);
    m_cpu.reset();
    intcUpdate();
}

// ---- registers ----

uint32_t PoemsCore::read32(uint32_t a)
{
    const uint32_t r = a & 0x1fffffff;
    if (r < 0x800000) { uint32_t v; std::memcpy(&v, m_rom + (r & ~3u), 4); return v; }
    if (r >> 24 == 0x0c) { uint32_t v; std::memcpy(&v, m_ram + (a & m_ramMask & ~3u), 4); return v; }
#ifdef POEMS_DEBUG
    static const char* dbg = getenv("POEMSR");
    if (dbg && r >> 12 == strtoul(dbg, nullptr, 16)) fprintf(stderr, "R %08x pc %08x\n", a, m_cpu.pc());
#endif
    if (r >> 12 == 0x4000) {
        const int ch = r >> 8 & 3; const Serial& s = m_s.ser[ch];
        switch (r & 0xff) {
        case 0x00: return s.ctrl;
        case 0x38: return (s.ring & ~0xffu) | uint32_t(s.rx) << 1;
        case 0x40: return s.status;
        }
        return 0;
    }
    if (r == 0x04001000) return m_s.serEnable;
    if (r == 0x04002040) return ~(m_in & ~(STEP | SWING | SWING_KEYS));
    if (r >> 24 != 8) return 0;
    if (r < 0x08000800) switch (r & 0x7ff) {
        case 0x038: return m_s.vidStatus;
        case 0x040: return uint32_t(m_s.line);
        case 0x044: return m_s.count++ % W;                // where the beam is on the line
        default: return reg(r);
    }
    if (r < 0x08001000) { const uint32_t i = r >> 2 & 0x1ff; return uint32_t(m_s.pal[i]); }
    if (r >> 12 >= 0x8008 && r < 0x0800c000) {
        if (r == 0x08008200) return m_s.snd[0x400 / 4] ? m_s.sndStatus : 1;
        if (r == 0x0800aa04) return m_s.count++ & 3 ? 0xffffffffu : 0;
        return m_s.snd[r >> 2 & 0xfff];
    }
    if (r == 0x0800c044) return m_s.adcLeft > 0;
    if (r == 0x0800c058 || r == 0x0800c05c) return m_cfg.pedometer ? 0 : 0x600;       // the batteries: 4.8 V + 0.58 mV a step; full
    switch (r) {
    case 0x0802000c: return m_s.unk0c;
    case 0x08020010: return m_s.intStatus;
    case 0x08020018: return m_s.intMask;
    case 0x08020020: return m_s.count++ & 3 ? 0xffffffffu : 0;
    }
    return 0;
}

void PoemsCore::write32(uint32_t a, uint32_t d, uint32_t mask)
{
    const uint32_t r = a & 0x1fffffff;
    auto put = [&](uint32_t& v) { v = (v & ~mask) | (d & mask); };
#ifdef POEMS_DEBUG
    static const char* dbg = getenv("POEMSW");
    if (dbg && r >> 12 == strtoul(dbg, nullptr, 16)) fprintf(stderr, "W %08x = %08x & %08x pc %08x line %d\n", a, d, mask, m_cpu.pc(), m_s.line);
#endif
    if (r >> 24 == 0x0c) { uint32_t v; std::memcpy(&v, m_ram + (a & m_ramMask & ~3u), 4); put(v); std::memcpy(m_ram + (a & m_ramMask & ~3u), &v, 4); return; }
    if (r >> 12 == 0x4000) {
        const int ch = r >> 8 & 3; Serial& s = m_s.ser[ch];
        switch (r & 0xff) {
        case 0x00: put(s.ctrl); break;
        case 0x38: put(s.ring); s.rx = 0; if (ch == 3) put(m_s.eeCtrl[2]); break;
        case 0x3c:
            if (m_cfg.swing && ch < 2) { m_s.capOn[ch] = d & 1; if (d & 1) m_s.capPos[ch] = 0; }
            else serialStart(ch, d);
            break;
        case 0x14: if (ch == 3) put(m_s.eeCtrl[3]); break;
        case 0x34: if (ch == 3) put(m_s.eeCtrl[1]); break;
        case 0x40: s.status &= ~(d & mask); break;
        case 0x44: put(s.data); if (ch == 3) put(m_s.eeCtrl[0]); break;
        }
        return;
    }
    if (r == 0x04001000) { put(m_s.serEnable); return; }
    if (r >> 24 != 8) return;
    if (r < 0x08000800) {
        if (r == 0x0800003c) m_s.vidStatus &= ~(d & mask);
        else put(reg(r));
        return;
    }
    if (r < 0x08001000) { uint32_t v = m_s.pal[r >> 2 & 0x1ff]; put(v); m_s.pal[r >> 2 & 0x1ff] = uint16_t(v); return; }
    if (r >> 12 >= 0x8008 && r < 0x0800c000) {
        put(m_s.snd[r >> 2 & 0xfff]);
        if (r == 0x08008200) m_s.sndStatus &= uint8_t(~(d & mask));
        if (r == 0x08008400) m_s.sndLeft = 0;
        if (r >= 0x08008a00 && r < 0x08008a80) { if (d & mask & 1) m_s.voice[r >> 2 & 31].on = 0; }
        else if (r >= 0x08008c00 && r < 0x08008c80) { if ((d & mask) == 1 && !(m_s.snd[(0xa00 + (r & 0x7c)) / 4] & 1)) voiceStart(int(r >> 2 & 31)); }
        else if (r == 0x0800b004) m_s.stepAt = 0;
        else if (r == 0x0800b000) for (int k = 0; k < 2; k++) if (mask >> (k * 16) & 0xffff && m_s.stepAt < 64) m_s.steps[m_s.stepAt++] = uint16_t(d >> (k * 16));
        return;
    }
    switch (r) {
    case 0x0800c044: if (d & mask & 1) m_s.adcLeft = 100; break;      // short: Marimba Tengoku starts ten in a row and keeps the last
    case 0x0801c000: dma(d); break;
    case 0x0801c004: put(m_s.dmaSrc); break;
    case 0x0801c008: put(m_s.dmaLen); break;
    case 0x0801c018: put(m_s.dmaDst); break;
    case 0x0801c024: put(m_s.dmaFill); break;
    case 0x0801c028: put(m_s.dmaMode); break;
    case 0x08020000: if ((d & mask & 0x1ff) == 0x1ff) for (auto& v : m_s.voice) v = Voice(); break;      // holds the parts of the chip in reset; the interrupt mask lives on
    case 0x0802000c: put(m_s.unk0c); break;
    case 0x08020014: m_s.intStatus &= ~(d & mask); intcUpdate(); break;
    case 0x08020018: put(m_s.intMask); intcUpdate(); break;
    }
}

void PoemsCore::dma(uint32_t v)
{
    const bool fill = v == 0x00030101;
    if (!fill && !(v == 0x00030001 && m_s.dmaMode == 0x3210)) {
#ifdef POEMS_DEBUG
        fprintf(stderr, "DMA %08x mode %08x src %08x dst %08x len %x?\n", v, m_s.dmaMode, m_s.dmaSrc, m_s.dmaDst, m_s.dmaLen);
#endif
        return;
    }
    uint32_t s = m_s.dmaSrc, d = m_s.dmaDst;
    for (int64_t n = m_s.dmaLen & 0xffffff; n >= 0; n--, s += 4, d += 4) write32(d, fill ? m_s.dmaFill : read32(s), 0xffffffffu);
}

// ---- serial channels: 100h bytes each; mode 3 is the EEPROM read of channel 3, mode 4 a 9600 baud link, bits reversed ----

void PoemsCore::serialRaise(int ch)
{
    m_s.ser[ch].status |= 1;
    if (m_s.serEnable >> (ch * 4) & 1) { m_s.intStatus |= 4; intcUpdate(); }
}

void PoemsCore::serialStart(int ch, uint32_t v)
{
    Serial& s = m_s.ser[ch];
    if ((s.ctrl & 7) == 3) { if (ch == 3 && !m_eeprom.empty()) eeprom(v); serialRaise(ch); }
    else if ((s.ctrl & 7) == 4 && v == 0x100) {
        if (m_cfg.pedometer && ch == 0) pedoByte(ch, rev8(s.data >> 1));
        s.txLeft = BYTE;
    }
}

// The club sensor of Soukai Golf Champ: three light barriers under the club. Channels 0 and 1 write a word for each into a ring of
// eight: the time in the low half (its unit isn't known; the game takes 12470 / the whole time as the speed), bit 31 or 30 says which.
// Channel 0 has the first barrier on bit 31 and the second on bit 30, channel 1 the third on bit 30 and the second again on bit 31.
// The game works out the direction in degrees from the order and the times of the three.
void PoemsCore::swingStart()
{
    const float v = std::clamp(m_swY, 0.f, 1.f);
    int total = int(12470 / (SWING_MIN + (SWING_MAX - SWING_MIN) * v));
    float deg = SWING_AHEAD + std::clamp(m_swX, -1.f, 1.f) * SWING_SIDE;
#ifdef POEMS_DEBUG
    if (getenv("SWA")) deg = float(atof(getenv("SWA")));
    if (getenv("SWT")) total = atoi(getenv("SWT"));
#endif
    deg = std::fmod(deg + 720.f, 360.f);
    static const uint8_t ORDER[6][3] = { { 0, 2, 1 }, { 0, 1, 2 }, { 1, 0, 2 }, { 1, 2, 0 }, { 2, 1, 0 }, { 2, 0, 1 } };    // first, middle, last
    const int part = std::min(5, int(deg / 60)), in = int(deg) - part * 60;
    const int mid = total * (part & 1 ? 60 - in : in) / 60;
    const int when[3] = { 0, mid, total };
    int n = 0;
    for (int k = 0; k < 3; k++) {
        const int who = ORDER[part][k]; const uint16_t t = uint16_t(1000 + when[k]);
        if (who < 2) m_s.sw[n++] = { 0, uint8_t(who == 0 ? 2 : 1), t };
        if (who > 0) m_s.sw[n++] = { 1, uint8_t(who == 1 ? 2 : 1), t };
    }
    m_s.swAt = 0; m_s.swLeft = 1;
}

void PoemsCore::swingRun(int cycles)
{
    if (m_s.swLeft <= 0 || (m_s.swLeft -= cycles) > 0) return;
    const auto& e = m_s.sw[m_s.swAt];
    if (m_s.capOn[e.ch]) {
        const uint32_t w = uint32_t(e.flag) << 30 | e.time;
        std::memcpy(m_ram + (((m_s.ser[e.ch].ring & 0x3ffe0) + (m_s.capPos[e.ch]++ & 7) * 4u) & 0x3fffc), &w, 4);
        m_s.ser[e.ch].status |= 0x10;
        if (m_s.serEnable >> (e.ch * 4 + 1) & 1) { m_s.intStatus |= 4; intcUpdate(); }
    }
    m_s.swLeft = ++m_s.swAt < 4 ? CLOCK / 1000 : 0;             // the program takes them one by one
}

// Mode 3 speaks I2C: +44 is the chip's address byte, +34 the bytes to send, +38 the buffer for the ones received (after the
// address byte), +14 their number (high half); start 1 sends, 11h receives.
void PoemsCore::eeprom(uint32_t start)
{
    const int n = int(m_s.eeCtrl[3] >> 16);
    if (start & 0x10) {
        for (int i = 0; i < n; i++, m_s.eePos++) m_ram[(m_s.eeCtrl[2] + 1 + uint32_t(i)) & 0x3ffff] = m_eeprom[m_s.eePos & 0x3ff];
    } else if (n > 0) {
        m_s.eePos = (m_s.eeCtrl[0] >> 1 & 3) << 8 | m_ram[m_s.eeCtrl[1] & 0x3ffff];
        for (int i = 1; i < n; i++) {
            m_eeprom[m_s.eePos & 0x3ff] = m_ram[(m_s.eeCtrl[1] + uint32_t(i)) & 0x3ffff];
            m_s.eePos = (m_s.eePos & 0x3f0) | ((m_s.eePos + 1) & 15);          // a page of 16
        }
    }
}

void PoemsCore::serialWord(int ch, uint8_t b)
{
    Serial& s = m_s.ser[ch];
    const uint16_t w = uint16_t(0x200 | rev8(b) << 1);
    std::memcpy(m_ram + (((s.ring & 0x3ffff) + s.rx * 2) & 0x3fffe), &w, 2);
    s.rx = (s.rx + 1) & 15;
}

// The pedometer: packets E0 A5 command address(3) length checksum, checksum = ~(command ^ address ^ length); 1 reads its
// memory, 2 writes it. What a real one holds isn't known, so it starts empty.
void PoemsCore::pedoByte(int ch, uint8_t b)
{
    Pedo& p = m_s.pedo;
#ifdef POEMS_DEBUG
    if (getenv("POEMSP")) fprintf(stderr, "%02x ", b);
#endif
    if (p.wrLen) {
        p.rx[p.rxLen++] = b;
        if (p.rxLen == p.wrLen + 1) {
            for (int i = 0; i < p.wrLen; i++) p.mem[(p.wrAddr + uint32_t(i)) & 0x1ffff] = p.rx[i];
            p.wrLen = p.rxLen = 0;
            static const uint8_t ack[8] = { 0xe0, 0xa5, 2, 0, 0, 0, 0, 0xfd };
            pedoSend(ch, ack, 8);
        }
        return;
    }
    if ((p.rxLen == 0 && b != 0xe0) || (p.rxLen == 1 && b != 0xa5)) { p.rxLen = 0; return; }
    p.rx[p.rxLen++] = b;
    if (p.rxLen == 8) { p.rxLen = 0; pedoPacket(ch); }
}

void PoemsCore::pedoPacket(int ch)
{
    Pedo& p = m_s.pedo;
    if (uint8_t(~(p.rx[2] ^ p.rx[3] ^ p.rx[4] ^ p.rx[5] ^ p.rx[6])) != p.rx[7]) return;
    const uint32_t addr = uint32_t(p.rx[3] << 16 | p.rx[4] << 8 | p.rx[5]);
    const int len = p.rx[6];
#ifdef POEMS_DEBUG
    if (getenv("POEMSP")) fprintf(stderr, "pedometer %d: command %d address %06x length %d\n", ch, p.rx[2], addr, len);
#endif
    if (p.rx[2] == 1) {
        uint8_t out[128] = { 0xe0, 0xa5, 1, uint8_t(len) }, sum = uint8_t(1 ^ len);
        const int n = std::min(len, 120);
        for (int i = 0; i < n; i++) { out[4 + i] = p.mem[(addr + uint32_t(i)) & 0x1ffff]; sum ^= out[4 + i]; }
        out[4 + n] = uint8_t(~sum);
        pedoSend(ch, out, 5 + n);
    } else if (p.rx[2] == 2) {
        p.wrAddr = addr; p.wrLen = uint8_t(std::min(len, 120));
        static const uint8_t ready[8] = { 0xe0, 0xa5, 3, 0, 0, 0, 0, 0xfc };
        pedoSend(ch, ready, 8);
    }
}

void PoemsCore::pedoSend(int ch, const uint8_t* d, int n)
{
    Pedo& p = m_s.pedo;
    std::memcpy(p.tx, d, size_t(n)); p.txLen = uint8_t(n); p.txPos = 0;
    p.left = CLOCK * 3 / 1000;
}

void PoemsCore::timers(int cycles)
{
    if (m_cfg.swing) swingRun(cycles);
    if (m_s.adcLeft > 0) m_s.adcLeft -= cycles;
    if (const int64_t period = int64_t(m_s.snd[0x400 / 4] & 0xffff) * CLOCK) {
        m_s.sndLeft += int64_t(cycles) * outRate();
        if (m_s.sndLeft >= period) {
            m_s.sndLeft %= period; m_s.sndStatus |= 1;
            if (!(m_s.snd[0x204 / 4] & 1)) { m_s.intStatus |= 0x80; intcUpdate(); }
        }
    }
    for (int ch = 0; ch < 4; ch++) if (m_s.ser[ch].txLeft > 0 && (m_s.ser[ch].txLeft -= cycles) <= 0) serialRaise(ch);
    Pedo& p = m_s.pedo;
    if (p.left > 0 && (p.left -= cycles) <= 0) {
        serialWord(0, p.tx[p.txPos++]); serialRaise(0);
        if (p.txPos < p.txLen) p.left += BYTE; else p.txLen = p.txPos = 0, p.left = 0;
    }
}

// What the software reads in the pedometer's memory (found by trying): FB80 year - 2000, month, day, hour, minute, second;
// FB94 this hour's and FB98 today's steps, walked and run (16 bits each, high byte first); from 10000 80h
// bytes for each day of the month, 24 hours and the day's sum at +60; from 11004 80h bytes for each month, a sum for each day;
// from 11801 20h bytes for each month, the year each day's sum is from.
static int daysIn(int year, int month)
{
    static const uint8_t D[12] = { 31, 28, 31, 30, 31, 30, 31, 31, 30, 31, 30, 31 };
    return month == 2 && year % 4 == 0 ? 29 : D[(month - 1) % 12];
}

void PoemsCore::pedoHour()
{
    uint8_t* m = m_s.pedo.mem; uint8_t* t = m + 0xfb80;
    const int day = std::clamp<int>(t[2], 1, 31), month = std::clamp<int>(t[1], 1, 12);
    uint8_t* rec = m + 0x10000 + day * 0x80;
    std::memcpy(rec + std::min<int>(t[3], 23) * 4, m + 0xfb94, 4);
    std::memset(m + 0xfb94, 0, 4);
    if (++t[3] < 24) return;
    t[3] = 0;
    std::memcpy(rec + 0x60, m + 0xfb98, 4);
    std::memcpy(m + 0x11004 + month * 0x80 + (day - 1) * 4, m + 0xfb98, 4);
    m[0x11801 + month * 0x20 + day - 1] = t[0];
    std::memset(m + 0xfb98, 0, 4);
    if (++t[2] > daysIn(t[0], month)) {
        t[2] = 1;
        if (++t[1] > 12) { t[1] = 1; t[0] = uint8_t((t[0] + 1) % 100); }
        std::memset(m + 0x11004 + t[1] * 0x80, 0, 0x7c);        // last year's month makes room
        std::memset(m + 0x11801 + t[1] * 0x20, 0, 0x1f);
    }
    std::memset(m + 0x10000 + t[2] * 0x80, 0, 0x80);
}

void PoemsCore::pedoTick(int64_t seconds)
{
    uint8_t* t = m_s.pedo.mem + 0xfb80;
    int64_t s = t[4] * 60 + t[5] + seconds;
    for (; s >= 3600; s -= 3600) pedoHour();
    t[4] = uint8_t(s / 60); t[5] = uint8_t(s % 60);
}

void PoemsCore::pedoFrame()
{
    Pedo& p = m_s.pedo;
    if (++p.frames >= 60) { p.frames = 0; p.wall++; pedoTick(1); }
    if (p.sinceStep < 1000) p.sinceStep++;
    if (m_in & ~p.lastIn & STEP) {
        const int run = p.sinceStep < 21 ? 2 : 0;                // more than about 170 steps a minute
        p.sinceStep = 0;
        for (int a : { 0xfb94, 0xfb98 }) {
            const int v = (p.mem[a + run] << 8 | p.mem[a + run + 1]) + 1;
            if (v < 0x10000) { p.mem[a + run] = uint8_t(v >> 8); p.mem[a + run + 1] = uint8_t(v); }
        }
    }
    p.lastIn = m_in;
}

void PoemsCore::setWallClock(int64_t t)
{
    if (!m_cfg.pedometer) return;
    Pedo& p = m_s.pedo;
    if (p.wall) {                                               // the time the app was closed or paused
        if (t > p.wall) pedoTick(std::min<int64_t>(t - p.wall, 20ll * 366 * 86400));
        p.wall = t;
        return;
    }
    p.wall = t;                                                 // a new pedometer: today, now
    const int64_t days = t / 86400, sec = t % 86400;
    int y = 2000, mo = 1; int64_t d = days - 10957;             // 1 January 2000
    if (d < 0) return;
    for (int n; d >= (n = y % 4 ? 365 : 366); y++) d -= n;
    for (int n; d >= (n = daysIn(y, mo)); mo++) d -= n;
    const uint8_t v[6] = { uint8_t(y - 2000), uint8_t(mo), uint8_t(d + 1), uint8_t(sec / 3600), uint8_t(sec / 60 % 60), uint8_t(sec % 60) };
    std::memcpy(p.mem + 0xfb80, v, 6);
}

static const char PEDO_ID[8] = { 'E', 'W', 'A', 'L', 'K', '2', 0, 1 };

bool PoemsCore::mediaInsert(int drive, const std::string& path, std::string& error)
{
    if ((!m_cfg.pedometer && m_eeprom.empty()) || drive != 0) { error = "No save memory"; return false; }
    FILE* f = path.empty() ? nullptr : std::fopen(path.c_str(), "rb");
    if (!f) return true;
    if (!m_eeprom.empty()) {
        std::vector<uint8_t> d(m_eeprom.size());
        if (std::fread(d.data(), 1, d.size(), f) == d.size()) m_eeprom = d;
        std::fclose(f);
        return true;
    }
    std::vector<uint8_t> d(16 + sizeof(m_s.pedo.mem));
    const bool ok = std::fread(d.data(), 1, d.size(), f) == d.size() && !std::memcmp(d.data(), PEDO_ID, 8);
    std::fclose(f);
    if (ok) { std::memcpy(&m_s.pedo.wall, d.data() + 8, 8); std::memcpy(m_s.pedo.mem, d.data() + 16, sizeof(m_s.pedo.mem)); }
    return true;
}

bool PoemsCore::mediaSave(int drive, const std::string& path)
{
    if ((!m_cfg.pedometer && m_eeprom.empty()) || drive != 0) return false;
    const std::string tmp = path + ".tmp";
    FILE* f = std::fopen(tmp.c_str(), "wb");
    if (!f) return false;
    if (!m_eeprom.empty()) {
        const bool ok = std::fwrite(m_eeprom.data(), 1, m_eeprom.size(), f) == m_eeprom.size();
        return std::fclose(f) == 0 && ok && std::rename(tmp.c_str(), path.c_str()) == 0;
    }
    bool ok = std::fwrite(PEDO_ID, 1, 8, f) == 8 && std::fwrite(&m_s.pedo.wall, 1, 8, f) == 8 &&
        std::fwrite(m_s.pedo.mem, 1, sizeof(m_s.pedo.mem), f) == sizeof(m_s.pedo.mem);
    ok = std::fclose(f) == 0 && ok;
    return ok && std::rename(tmp.c_str(), path.c_str()) == 0;
}

void PoemsCore::runFrame()
{
    if (m_cfg.pedometer) pedoFrame();
    if (m_cfg.swing) { 
        const uint32_t on = m_in & ~m_s.swIn;
        if (on & SWING_KEYS) { m_swX = 0; m_swY = on & 1u << 19 ? 0.2f : on & 1u << 20 ? 0.55f : 1.f; }
        if (on & (SWING | SWING_KEYS)) swingStart();
        m_s.swIn = m_in;
    }
    // Its interrupts (enabled by the bits of 34): 1 = the picture is done, 2 = every line, 4 = the line of register 44
    m_drawn = 0;
    for (int l = 0; l < LINES; l++) {
        m_s.line = l;
        const int y = l - TOP;
        const bool on = m_s.regs[0] >> 15 & 1;
        if (y >= 0 && y < H && on && m_s.displayOn) {
            uint32_t what = reg(0x34) & 2;
            if (reg(0x34) & 4 && int(reg(0x44) & 0x3ff) == y) what |= 4;
            if (what) {
                render(y);
                m_s.vidStatus |= what; m_s.intStatus |= 0x10;
                m_cpu.set_input(4, true); m_cpu.set_input(5, true); intcUpdate();
            }
        }
        if (y == H) {
            render(H);
            if (on && m_s.displayOn) {
                m_s.vidStatus |= 9;
                if (reg(0x34) & 9) {
                    m_cpu.set_input(4, true); m_cpu.set_input(5, true);
                    m_s.intStatus |= 0x10; intcUpdate();
                }
            }
            m_s.displayOn = on;
        }
        for (int k = 0; k < 5; k++) { m_cpu.run(LINE / 5); timers(LINE / 5); }
    }
    mix(44100 / 60);
}

// ---- picture ----

void PoemsCore::tile(uint32_t addr, int bpp, int pal, bool fx, bool fy, int x, int y, int alpha)
{
    for (int j = 0; j < 8; j++) {
        const int yy = y + (fy ? 7 - j : j);
        if (yy < m_y0 || yy >= m_y1) continue;
        const uint8_t* p = m_ram + ((addr + uint32_t(j * bpp)) & 0x3ffff & ~3u);
        uint32_t* o = m_fb.data() + yy * W;
        for (int i = 0; i < 8; i++) {
            const int c = bpp == 8 ? p[i] : p[i >> 1] >> ((i & 1) * 4) & 15;
            const int xx = x + (fx ? 7 - i : i);
            const uint32_t n = m_pal[(pal + c) & 0x1ff];
            if (!n || xx < 0 || xx >= W) continue;                  // a colour without its top bit is clear
            if (alpha >= 0xff) { o[xx] = n; continue; }
            uint32_t q = 0xff000000u;
            for (int s = 0; s < 24; s += 8) { const int b = o[xx] >> s & 255, t = n >> s & 255; q |= uint32_t(b + (t - b) * alpha / 255) << s; }
            o[xx] = q;
        }
    }
}

// A layer: control, map address, map width (1 = 256, 2 = 512), place, source X and Y (12 fraction bits), map size (height,
// width), position on screen (Y, X), and a 2 x 2 matrix of steps (1000h = 1).
void PoemsCore::layer(int n)
{
    const uint32_t* r = m_s.regs + (0x80 + n * 0x40) / 4;
    const uint32_t cfg = r[0];
    const int width = r[2] == 2 ? 512 : 256, bpp = cfg & 0x20000000 ? 8 : 4;
    const bool flips = !(cfg & 0x10000000);
    // a 256-colour layer keeps its two mirror bits at the top, and the half of the palette below them, where the 16-colour one has its palette
    const uint32_t hf = bpp == 8 ? 0x8000 : 0x800, vf = bpp == 8 ? 0x4000 : 0x400;
    const uint32_t gfx = m_s.regs[(0x70 + (cfg >> 5 & 3) * 4) / 4] & 0x3ffff, base = r[1] & 0x3ffff;
    auto s11 = [](uint32_t v) { v &= 0x7ff; return v & 0x400 ? int(v) - 0x800 : int(v); };
    const int px = s11(r[7]), py = s11(r[7] >> 16), dh = r[6] >> 16 & 0x3ff, dw = int(r[6] & 0x3ff);
    if (!dh || !dw) return;
    const int bank = cfg & 0x00080000 ? 0x100 : 0;
    const int32_t a = int32_t(r[8]), b = int32_t(r[9]), c = int32_t(r[10]), d = int32_t(r[11]);
    const int level = cfg & 31 ? int(cfg & 31) : -1;             // see-through: 1 to 31, 0 = solid
    if (level == 1) return;
    const uint8_t* ram = m_ram;
    for (int y = std::max(m_y0, py); y < std::min(m_y1, py + dh); y++) {
        uint32_t* o = m_fb.data() + y * W;
        for (int x = std::max(0, px); x < std::min(W, px + dw); x++) {
            const int dx = x - px, dy = y - py;
            const int u = ((int32_t(r[4]) + a * dx + b * dy) >> 12) & (width - 1), v = ((int32_t(r[5]) + c * dx + d * dy) >> 12) & 511;
            const uint32_t m = (base + uint32_t((v >> 3) * (width >> 3) + (u >> 3)) * 2) & 0x3fffe;
            const uint32_t t = ram[m] | uint32_t(ram[m + 1]) << 8, num = t & (bpp == 8 ? 0x1fffu : flips ? 0x3ffu : 0xfffu);
            const int fx = flips && t & hf ? 7 - (u & 7) : u & 7, fy = flips && t & vf ? 7 - (v & 7) : v & 7;
            uint32_t q;
            if (bpp == 8) q = m_pal[(bank | (t >> 5 & 0x100)) + ram[(gfx + num * 64 + uint32_t(fy * 8 + fx)) & 0x3ffff]];
            else q = m_pal[bank + (t >> 12) * 16 + (ram[(gfx + num * 32 + uint32_t(fy * 4 + (fx >> 1))) & 0x3ffff] >> ((fx & 1) * 4) & 15)];
            if (!q) continue;
            if (level < 0) { o[x] = q; continue; }
            uint32_t mix = 0xff000000u;
            for (int s = 0; s < 24; s += 8) { const int b0 = o[x] >> s & 255, t0 = q >> s & 255; mix |= uint32_t(b0 + (t0 - b0) * level / 31) << s; }
            o[x] = mix;
        }
    }
}

void PoemsCore::sprites()
{
    const uint32_t base = reg(0x184) & 0x3ffff;
    for (int i = int(reg(0x180) & 0xff); i >= 0; i--) {          // the last one's number; the first is in front
        uint16_t w[4]; std::memcpy(w, m_ram + ((base + uint32_t(i) * 8) & 0x3fff8), 8);
        const int alpha = w[0] >> 10 & 15;
        if (!alpha || w[0] & 0x8000) continue;
        const int x = w[3] & 0x3ff, y = w[2] & 0x3ff, pal = (w[2] >> 10 & 31) * 16, cw = 1 << (w[1] >> 14), chh = 1 << (w[1] >> 12 & 3);
        const uint32_t gfx = (m_s.regs[(0x70 + (w[0] >> 8 & 3) * 4) / 4] & 0x3ffff) + (w[1] & 0x7ff) * 32u;
        const bool fx = w[0] & 2, fy = w[0] & 1;
        for (int yy = 0; yy < chh; yy++) for (int xx = 0; xx < cw; xx++)
            tile(gfx + uint32_t(xx + yy * 32) * 32, 4, pal, fx, fy, x + (fx ? cw - 1 - xx : xx) * 8, y + (fy ? chh - 1 - yy : yy) * 8, alpha == 15 ? 0xff : 0xff - (alpha << 4));
    }
}

void PoemsCore::render(int to)
{
    m_y0 = m_drawn; m_y1 = m_drawn = to;
    if (m_y0 >= m_y1) return;
    const int lum = 0x1f - int(reg(0x5c) >> 16 & 0x1f);
    for (int i = 0; i < 0x200; i++) {
        auto c = [&](int s) { const int v = m_s.pal[i] >> s & 31; return uint32_t((v << 3 | v >> 2) * lum / 31); };
        m_pal[i] = m_s.pal[i] & 0x8000 ? 0xff000000u | c(10) << 16 | c(5) << 8 | c(0) : 0;
    }
    const uint32_t back = reg(0x48);
    auto c = [&](int s) { const uint32_t v = back >> s & 31; return uint32_t((v << 3 | v >> 2) * uint32_t(lum) / 31); };
    std::fill(m_fb.begin() + long(m_y0) * W, m_fb.begin() + long(m_y1) * W, 0xff000000u | c(10) << 16 | c(5) << 8 | c(0));
    // register 0c is the layer's place, 0 in front; of two alike bits 20-24 of its control decide, then its number; bit 17 puts a layer
    // over the sprites
    for (int over = 0; over < 2; over++) {
        int order[4] = { 0, 1, 2, 3 };
        auto place = [&](int n) { const uint32_t* r = m_s.regs + (0x80 + n * 0x40) / 4; return int(r[3] & 3) << 8 | int(r[0] >> 20 & 31) << 3 | n; };
        std::sort(order, order + 4, [&](int a, int b) { return place(a) > place(b); });
        for (int n : order) { const uint32_t c0 = m_s.regs[(0x80 + n * 0x40) / 4]; if (!(c0 & 0x02000000) && int(c0 >> 17 & 1) == over) layer(n); }
        if (!over) sprites();
    }
}

// ---- sound: 32 voices of 4-bit ADPCM, worked out from the firmware of Kenshinkeikaku TV ----
//
// Voice n: 8a00 + 4n stop, 8c00 + 4n start; 9000 + 20h n: pitch (400h = the output rate, 54 MHz / register 8404), format (6 = ADPCM), -, last sample, address
// (high, low); 9400 + 20h n: envelope, its level at +4 and a second one at +10h (3FFFh = full); 9800 + 20h n: volume left and
// right at +4 and +8 (80h = full). The samples decode as IMA ADPCM, low half first, with the step table the program loads at b000.

void PoemsCore::voiceStart(int n)
{
    const uint32_t* r = m_s.snd + (0x1000 + n * 0x20) / 4;
    Voice& v = m_s.voice[n];
    v = Voice();
    v.addr = (r[4] & 0xffff) << 16 | (r[5] & 0xffff);
    v.end = (r[2] & 0xffff) << 16 | (r[3] & 0xffff);
    v.on = 1;
    voiceStep(v);
}

void PoemsCore::voiceStep(Voice& v)
{
    static const int8_t MOVE[8] = { -1, -1, -1, -1, 2, 4, 6, 8 };
    if (v.pos > v.end) { v.on = 0; v.last = v.pcm = 0; return; }
    const uint32_t a = v.addr + (v.pos >> 1), w = ((a & 0x1fffffff) >> 24 == 0x0c) ? m_ram[a & m_ramMask] : m_rom[a & m_romMask];
    const int c = int(v.pos & 1 ? w >> 4 : w & 15), st = m_s.steps[v.index];
    const int d = (st >> 3) + (c & 1 ? st >> 2 : 0) + (c & 2 ? st >> 1 : 0) + (c & 4 ? st : 0);
    v.last = v.pcm;
    v.pcm = std::max(-32768, std::min(32767, v.pcm + (c & 8 ? -d : d)));
    v.index = uint8_t(std::max(0, std::min(63, v.index + MOVE[c & 7])));
    v.pos++;
}

void PoemsCore::mix(int n)
{
    const size_t at = m_audio.size();
    const int rate = outRate();
    std::vector<int32_t> sum(size_t(n) * 2, 0);
    for (int i = 0; i < 32; i++) {
        Voice& v = m_s.voice[i];
        if (!v.on) continue;
        const uint32_t *r = m_s.snd + (0x1000 + i * 0x20) / 4, *e = r + 0x100, *p = e + 0x100;
        const uint32_t step = uint32_t(uint64_t(r[0] & 0xffff) * 64 * uint64_t(rate) / 44100);        // 10000h = one of the voice's samples per output sample
        const int lv = int(e[1] & 0x3fff) * int(e[4] & 0x3fff) >> 14, l = int(p[1] & 0xff) * lv >> 14, q = int(p[2] & 0xff) * lv >> 14;
        for (int k = 0; k < n && v.on; k++) {
            const int s = v.last + int(int64_t(v.pcm - v.last) * (v.frac & 0xffff) >> 16);
            sum[size_t(k) * 2] += s * l >> 8; sum[size_t(k) * 2 + 1] += s * q >> 8;
            v.frac += step;
            while (v.frac >= 0x10000 && v.on) { v.frac -= 0x10000; voiceStep(v); }
        }
    }
    m_audio.resize(at + size_t(n) * 2);
    for (size_t k = 0; k < sum.size(); k++) m_audio[at + k] = int16_t(std::max(-32768, std::min(32767, sum[k])));
    if (m_audio.size() > 88200) m_audio.erase(m_audio.begin(), m_audio.end() - 8820);
}

// ---- states ----

size_t PoemsCore::readAudio(int16_t* out, size_t maxSamples)
{
    const size_t n = std::min(maxSamples, m_audio.size());
    std::copy(m_audio.begin(), m_audio.begin() + long(n), out);
    m_audio.erase(m_audio.begin(), m_audio.begin() + long(n));
    return n;
}

bool PoemsCore::saveState(std::vector<uint8_t>& out)
{
    const size_t c = m_cpu.state_size();
    out.resize(8 + c + m_ramv.size() + sizeof(m_s));
    uint8_t* p = out.data();
    std::memcpy(p, "POEMS\0\0\1", 8); p += 8;
    m_cpu.save(p); p += c;
    std::memcpy(p, m_ramv.data(), m_ramv.size()); p += m_ramv.size();
    std::memcpy(p, &m_s, sizeof(m_s));
    return true;
}

bool PoemsCore::loadState(const std::vector<uint8_t>& in)
{
    const size_t c = m_cpu.state_size();
    const size_t full = 8 + c + m_ramv.size() + sizeof(m_s), early = full - (sizeof(m_s) - offsetof(State, eeCtrl));     // states from before the EEPROM
    if (in.size() > full || in.size() < early || std::memcmp(in.data(), "POEMS\0\0\1", 8)) return false;
    const uint8_t* p = in.data() + 8;
    m_cpu.load(p); p += c;
    std::memcpy(m_ramv.data(), p, m_ramv.size()); p += m_ramv.size();
    std::memcpy(&m_s, p, sizeof(m_s) - (full - in.size()));
    return true;
}
