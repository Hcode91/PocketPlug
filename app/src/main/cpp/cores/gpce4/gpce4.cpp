// PocketPlug - GeneralPlus GPCE4 (u'nSP 2.0) handhelds with an ST7735 LCD and an SPI flash
// SPDX-License-Identifier: BSD-3-Clause
//
// The chip: 4K words of RAM, I/O at 3000-30ff, 32K words of mask ROM at 4000, and the SPI flash seen
// directly at 200000-3fffff (read only; writes go through the SPI port). Vectors sit at 4010.
#include "gpce4.h"
#include <algorithm>
#include <cmath>
#include <cstring>

#ifdef GPCE4_TRACE
#include <cstdio>
#include <map>
std::map<uint32_t, uint32_t> g_ioLog;           // (write << 31 | address << 16 | value) -> count
std::map<uint32_t, uint32_t> g_ioPc;
#define TRACE(w, a, v) { uint32_t k_ = uint32_t(w) << 31 | uint32_t(a) << 16 | uint32_t(v); g_ioLog[k_]++; g_ioPc[k_] = m_cpu.pc(); }
#else
#define TRACE(w, a, v)
#endif

bool Gpce4Core::load(const std::vector<RomFile>& roms, std::string& error)
{
    const RomFile *in = nullptr, *fl = nullptr;
    for (auto& r : roms) { if (r.name == m_cfg.internalName) in = &r; if (r.name == m_cfg.flashName) fl = &r; }
    if (!in) { error = "Missing " + m_cfg.internalName; return false; }
    if (!fl) { error = "Missing " + m_cfg.flashName; return false; }
    if (in->data.size() < 0x10000 || fl->data.size() < m_cfg.flashSize) { error = "A ROM file is too small"; return false; }
    m_rom.resize(0x8000);
    for (int i = 0; i < 0x8000; i++) m_rom[i] = uint16_t(in->data[2 * i] | in->data[2 * i + 1] << 8);
    m_settle.clear();
    for (size_t i = 0; i + 2 < m_rom.size(); i++)     // cmp r4, 999 / ja out of the loop
        if (m_rom[i] == 0x490c && m_rom[i + 1] == 0x03e7 && m_rom[i + 2] == 0x9e05) m_settle.push_back(i + 1);
    m_flashRom.assign(fl->data.begin(), fl->data.begin() + m_cfg.flashSize);
    m_flash = m_flashRom;
    m_dirty.assign(m_cfg.flashSize >> 12, 0);
    m_lcd.assign(256 * 256, 0);
    m_fb.assign(size_t(m_cfg.lcdW) * m_cfg.lcdH, 0xff000000u);
    m_cpu.set_iso(20);
    m_cpu.set_vectorbase(0x4010);
    m_cpu.set_bootvectorbase(0x4010);
    m_cpu.set_bus(this);
    reset();
    return true;
}

void Gpce4Core::reset()
{
    std::memset(m_ram, 0, sizeof(m_ram));
    m_s = State();
    std::fill(m_lcd.begin(), m_lcd.end(), 0);
    m_audio.clear();
    m_cpu.reset();
    updateIrqs();
    render();
}

// ---- interrupts -----------------------------------------------------------------------------------------
// status bits 16-31 belong to INT_Ctrl (3050 / 3051), bits 0-15 to INT2_Ctrl (3053 / 3054)
void Gpce4Core::updateIrqs()
{
    uint32_t p = pending();
    if (p) m_s.asleep = 0;
    auto line = [&](int l, uint32_t mask) { m_cpu.set_state_unsynced(l, (p & mask) ? 1 : 0); };
    line(UNSP_IRQ0_LINE, 0x80000000u);          // timer A
    line(UNSP_IRQ1_LINE, 0x40000000u);          // timer B
    line(UNSP_IRQ2_LINE, 0x20000000u);          // timer C
    line(UNSP_IRQ3_LINE, 0x0bc00000u);          // ADC, SPI, SPI2
    line(UNSP_IRQ4_LINE, 0x00300000u);          // USB, key change
    line(UNSP_IRQ5_LINE, 0x00030000u);          // external pins
    line(UNSP_IRQ6_LINE, 0x00001f00u);          // touch timers, 4 kHz, 2 kHz, 512 Hz
    line(UNSP_IRQ7_LINE, 0x00000037u);          // stack, 64 Hz, 16 Hz, 2 Hz
}

void Gpce4Core::tick(double dt)
{
    // rate in Hz -> status bit
    static const struct { double hz; int bit; } T[8] = {
        { 2, 0 }, { 16, 1 }, { 64, 2 }, { 512, 8 }, { 2048, 9 }, { 4096, 10 }, { 1000, 29 }, { 20000, 31 } };
    uint32_t raise = 0;
    for (int i = 0; i < 8; i++) {
        m_s.acc[i] += T[i].hz * dt;
        if (m_s.acc[i] >= 1) { m_s.acc[i] -= std::floor(m_s.acc[i]); raise |= 1u << T[i].bit; }
    }
    raise |= 1u << 24;                          // SPI2 has room for more pixels
    if (raise & ~m_status) { m_status |= raise; updateIrqs(); }
}

// ---- bus ------------------------------------------------------------------------------------------------
uint16_t Gpce4Core::read_word(uint32_t a)
{
    a &= 0x3fffff;
    if (a >= 0x200000) {
        uint32_t b = ((a - 0x200000) * 2 + (m_s.io[0xe9] & 1) * 0x400000u) & (m_cfg.flashSize - 1);
        return uint16_t(m_flash[b] | m_flash[b + 1] << 8);
    }
    if (a < 0x1000) return m_ram[a];
    if (a >= 0x4000 && a < 0x10000) return m_rom[(a - 0x4000) & 0x7fff];
    if (a >= 0x3000 && a < 0x3100) { uint16_t v = ioRead(a & 0xff); TRACE(0, a & 0x7fff, v); return v; }
    return 0;
}

void Gpce4Core::write_word(uint32_t a, uint16_t d)
{
    a &= 0x3fffff;
    if (a < 0x1000) m_ram[a] = d;
    else if (a >= 0x3000 && a < 0x3100) { TRACE(1, a & 0x7fff, d); ioWrite(a & 0xff, d); }
}

uint16_t Gpce4Core::ioRead(int a)
{
    switch (a) {
    case 0x00: case 0x01: return uint16_t(0xffff & ~((m_in & 7) << 3));         // buttons on A3-A5, active low
    case 0x04: return 0xffff & ~0x0010;                                         // B2 not charging, B4 no charger
    case 0x08: case 0x09: return 0xffff;
    case 0x39: return m_s.io[a] & ~2;
    case 0x51: return uint16_t(m_status >> 16);
    case 0x54: return uint16_t(m_status);
    case 0x71: return 0xffff;                                                   // battery full
    case 0x70: case 0x72: case 0x90: if (a == 0x90) return m_s.io[a]; return 0;
    case 0x91: case 0x93: case 0x94: case 0x95: return 0;
    case 0xe0: return m_s.io[a] & ~0x0800;
    case 0xe3: return 0x8000;
    case 0xe4: {
        if (!m_s.rxn) return 0;
        uint8_t v = m_s.rx[0];
        std::memmove(m_s.rx, m_s.rx + 1, 7); m_s.rx[7] = 0; m_s.rxn--;
        return v;
    }
    case 0xe5: return 4;
    case 0xe6: return 0;
    }
    return m_s.io[a];
}

void Gpce4Core::ioWrite(int a, uint16_t d)
{
    m_s.io[a] = d;
    switch (a) {
    case 0x04: m_s.io[0x05] = d; break;                                         // port B data and buffer are one latch
    case 0x50: case 0x53: updateIrqs(); break;
    case 0x51: m_status &= ~(uint32_t(d) << 16); updateIrqs(); break;
    case 0x54: m_status &= ~uint32_t(d); updateIrqs(); break;
    case 0x36: if (d == 0x5555 && !pending()) m_s.asleep = 1; break;
    case 0x92: if (m_s.io[0x05] & 0x0400) lcdData(uint8_t(d)); else lcdCommand(uint8_t(d)); break;   // B10: data / command
    case 0xe0: if (d & 0x0800) { m_s.rxn = 0; m_s.fcmd = -1; m_s.fstep = 0; } break;
    case 0xe2:
        flashByte(uint8_t(d));
        if (m_s.rxn < 8) m_s.rx[m_s.rxn++] = m_s.flatch;
        break;
    }
}

// ---- SPI flash ------------------------------------------------------------------------------------------
void Gpce4Core::flashByte(uint8_t d)
{
    const uint32_t mask = m_cfg.flashSize - 1;
    State& s = m_s;
    if (s.fcmd < 0) {
        s.fstep = 0;
        switch (d) {
        case 0x06: s.fstat |= 2; break;
        case 0x04: s.fstat &= ~2; break;
        case 0x50: case 0x66: case 0x99: case 0xab: case 0xb9: case 0xff: break;
        case 0x60: case 0xc7: break;             // chip erase: never seen, not wanted
        default: s.fcmd = d;
        }
        return;
    }
    int st = s.fstep++;
    auto address = [&]() { if (st < 3) { s.faddr = s.faddr << 8 | d; if (st == 2) s.faddr &= mask; } return st < 3; };
    switch (s.fcmd) {
    case 0x01: s.fconf = d; s.fcmd = -1; break;
    case 0x05: case 0x35: s.flatch = s.fstat; if (s.fcmd == 0x35) s.fcmd = -1; else if (st == 0) s.fcmd = -1; break;
    case 0x15: s.flatch = s.fconf; s.fcmd = -1; break;
    case 0x03: if (!address()) { s.flatch = m_flash[s.faddr]; s.faddr = (s.faddr + 1) & mask; } break;
    case 0x0b: if (!address() && st > 3) { s.flatch = m_flash[s.faddr]; s.faddr = (s.faddr + 1) & mask; } break;
    case 0xeb: if (!address() && st > 5) { s.flatch = m_flash[s.faddr]; s.faddr = (s.faddr + 1) & mask; } break;
    case 0x02:
        if (!address() && (s.fstat & 2)) {
            m_flash[s.faddr] &= d;
            m_dirty[s.faddr >> 12] = 1;
            s.faddr = (s.faddr & ~0xffu) | ((s.faddr + 1) & 0xff);
        }
        break;
    case 0x20:
        if (st < 3) { address(); if (st == 2 && (s.fstat & 2)) { uint32_t p = s.faddr & ~0xfffu; std::fill_n(m_flash.begin() + p, 0x1000, 0xff); m_dirty[p >> 12] = 1; } }
        break;
    case 0x9f: { static const uint8_t id[3] = { 0xc2, 0x20, 0x17 }; s.flatch = id[std::min(st, 2)]; break; }   // MX25L6433F
    default: break;
    }
}

// ---- ST7735 ---------------------------------------------------------------------------------------------
void Gpce4Core::lcdCommand(uint8_t d)
{
    m_s.lcmd = d; m_s.lstep = 0;
    if (d == 0x10) m_s.sleep = 1;
    else if (d == 0x11) m_s.sleep = 0;
    else if (d == 0x28) m_s.on = 0;
    else if (d == 0x29) m_s.on = 1;
    else if (d == 0x2c) { m_s.x = m_s.x0; m_s.y = m_s.y0; }
}

void Gpce4Core::lcdData(uint8_t d)
{
    State& s = m_s;
    int st = s.lstep++;
    auto range = [&](int32_t& lo, int32_t& hi) {
        int32_t& v = st < 2 ? lo : hi;
        if (st < 4) v = (st & 1) ? ((v & 0xff00) | d) : (d << 8 | (v & 0xff));
    };
    switch (s.lcmd) {
    case 0x2a: range(s.x0, s.x1); s.x = s.x0; break;
    case 0x2b: range(s.y0, s.y1); s.y = s.y0; break;
    case 0x36: if (st == 0) s.madctl = d; break;
    case 0x2c:
        s.latch = s.latch << 8 | d;
        if (st & 1) {
            int col = (s.madctl & 0x20) ? s.x : s.y, row = (s.madctl & 0x20) ? s.y : 129 - s.x;
            m_lcd[(row & 0xff) * 256 + (col & 0xff)] = uint16_t(s.latch);
            if (++s.x > s.x1) { s.x = s.x0; if (++s.y > s.y1) s.y = s.y0; }
        }
        break;
    }
}

void Gpce4Core::render()
{
    const bool on = m_s.on && !m_s.sleep;
    for (int y = 0; y < m_cfg.lcdH; y++)
        for (int x = 0; x < m_cfg.lcdW; x++) {
            uint16_t p = on ? m_lcd[((y + m_cfg.lcdY) & 0xff) * 256 + ((x + m_cfg.lcdX) & 0xff)] : 0;
            uint32_t r = p >> 11 & 31, g = p >> 5 & 63, b = p & 31;
            m_fb[size_t(y) * m_cfg.lcdW + x] = 0xff000000u | (r << 3 | r >> 2) << 16 | (g << 2 | g >> 4) << 8 | (b << 3 | b >> 2);
        }
}

// ---- running --------------------------------------------------------------------------------------------
void Gpce4Core::setInputs(uint32_t pressed)
{
    if ((pressed ^ m_in) & 7) { m_in = pressed; irq(20); }     // the key-change interrupt also wakes the chip
    m_in = pressed;
}

void Gpce4Core::runClocks(int clocks, bool sound)
{
    m_s.left += clocks;
    while (m_s.left > 0) {
        if (!m_s.asleep) {
            m_cpu.m_core->m_icount += TICK;
            m_cpu.execute_run();
        }
        m_s.left -= TICK;
        tick(double(TICK) / CLOCK);
        if (!sound) continue;
        m_s.sampleAcc += double(TICK) * sampleRate() / CLOCK;
        while (m_s.sampleAcc >= 1) {
            m_s.sampleAcc -= 1;
            // the piezo hangs on PWM0, a square wave that turns over with every overflow of timer B
            double out = 0;
            if (m_s.io[0x20] & 0xff) {
                double hz = CLOCK / double(0x10000 - m_s.io[0x12]) / 2;
                m_s.pwmPhase += hz / sampleRate();
                m_s.pwmPhase -= std::floor(m_s.pwmPhase);
                out = m_s.pwmPhase < 0.5 ? 1 : -1;
            }
            m_s.level += (out - m_s.level) * 0.5;
            m_audio.push_back(int16_t(m_s.level * 5000));
        }
    }
}

void Gpce4Core::runFrame()
{
    runClocks(CLOCK / 60, true);
    if (m_audio.size() > 48000) m_audio.erase(m_audio.begin(), m_audio.end() - 12000);
    render();
}

// The pet's day goes on while the app is closed. Its chip sleeps between two ticks of the half-second clock,
// so those stretches are skipped in one go, and while it is awake it gets by on a fraction of its clock speed.
bool Gpce4Core::advanceTime(double seconds)
{
    if (seconds <= 0) return true;
    const int FAST = 10;
    uint32_t in = m_in; setInputs(0);
    // Digimon Color counts to 1000 at every wake-up to let the buttons settle; nobody is pressing any now
    for (size_t i : m_settle) m_rom[i] = 1;
    while (seconds > 0) {
        if (m_s.asleep) {
            double dt = std::min(seconds, (1 - m_s.acc[0]) / 2 + 1e-9);
            tick(dt); seconds -= dt;
        } else {
            m_cpu.m_core->m_icount += TICK;
            m_cpu.execute_run();
            const double dt = double(TICK) * FAST / CLOCK;
            tick(dt); seconds -= dt;
        }
    }
    for (size_t i : m_settle) m_rom[i] = 0x03e7;
    setInputs(in);
    render();
    return true;
}

size_t Gpce4Core::readAudio(int16_t* out, size_t maxSamples)
{
    size_t n = std::min(maxSamples, m_audio.size());
    std::memcpy(out, m_audio.data(), n * sizeof(int16_t));
    m_audio.erase(m_audio.begin(), m_audio.begin() + n);
    return n;
}

// ---- save states ----------------------------------------------------------------------------------------
bool Gpce4Core::saveState(std::vector<uint8_t>& out)
{
    auto put = [&](const void* p, size_t n) { out.insert(out.end(), (const uint8_t*)p, (const uint8_t*)p + n); };
    out.clear();
    uint32_t magic = 0x34435047;    // 'GPC4'
    put(&magic, 4);
    put(m_cpu.m_core, sizeof(*m_cpu.m_core));
    put(m_ram, sizeof(m_ram));
    put(&m_s, sizeof(m_s));
    put(m_lcd.data(), m_lcd.size() * 2);
    for (uint32_t i = 0; i < m_dirty.size(); i++) if (m_dirty[i]) { put(&i, 4); put(&m_flash[size_t(i) << 12], 0x1000); }
    return true;
}

bool Gpce4Core::loadState(const std::vector<uint8_t>& in)
{
    const size_t fixed = 4 + sizeof(*m_cpu.m_core) + sizeof(m_ram) + sizeof(m_s) + m_lcd.size() * 2;
    uint32_t magic = 0;
    if (in.size() < fixed || (in.size() - fixed) % 0x1004) return false;
    std::memcpy(&magic, in.data(), 4);
    if (magic != 0x34435047) return false;
    const uint8_t* p = in.data() + 4;
    auto get = [&](void* d, size_t n) { std::memcpy(d, p, n); p += n; };
    get(m_cpu.m_core, sizeof(*m_cpu.m_core));
    get(m_ram, sizeof(m_ram));
    get(&m_s, sizeof(m_s));
    get(m_lcd.data(), m_lcd.size() * 2);
    for (size_t i = 0; i < m_dirty.size(); i++)
        if (m_dirty[i]) { std::copy_n(m_flashRom.begin() + (i << 12), 0x1000, m_flash.begin() + (i << 12)); m_dirty[i] = 0; }
    for (const uint8_t* end = in.data() + in.size(); p < end;) {
        uint32_t i; get(&i, 4);
        if (i >= m_dirty.size()) return false;
        get(&m_flash[size_t(i) << 12], 0x1000); m_dirty[i] = 1;
    }
    updateIrqs();
    m_audio.clear();
    render();
    return true;
}
