// PocketPlug - Benesse Challenge Gear. See chalgear.h.
// SPDX-License-Identifier: BSD-3-Clause

#include "chalgear.h"
#include <cstring>
#include <cstdio>

namespace {
// SFR addresses (MSM66573 manual, table 20-1)
enum {
    RTCCON = 0x13, P6 = 0x1e, P6IO = 0x26,
    IRQ0 = 0x30, IE0 = 0x34, IRQ4 = 0x5c, IE4 = 0x5d,
    TBCKDVR = 0x60, TM0C = 0x62, TM0R = 0x64, TM0CON = 0x66,
    ADCON0L = 0x9c, ADCON0H = 0x9d, ADINT0 = 0x9e, ADR00 = 0xa0,
    P8 = 0xb8, P9 = 0xb9, P10 = 0xba, P11 = 0xbb,
};
// the 8-bit timers: counter address (reload = +1, control = +2), IRQ register, bit
struct Tm8 { int c; int irq; int bit; };
const Tm8 kTm8[5] = { { 0x70, 0x31, 6 }, { 0x74, 0x32, 6 }, { 0x78, 0x33, 0 }, { 0x7c, 0x33, 4 }, { 0xcc, 0x5c, 4 } };
// interrupt sources in vector order: IRQ register, bit, vector
struct Src { int irq; int bit; int vec; };
const Src kSrc[] = {
    { 0x30, 0, 0x0a }, { 0x30, 1, 0x0c }, { 0x30, 6, 0x16 }, { 0x30, 7, 0x18 },
    { 0x31, 0, 0x1a }, { 0x31, 1, 0x1c }, { 0x31, 2, 0x1e }, { 0x31, 3, 0x20 }, { 0x31, 6, 0x26 }, { 0x31, 7, 0x28 },
    { 0x32, 0, 0x2a }, { 0x32, 1, 0x2c }, { 0x32, 6, 0x36 }, { 0x32, 7, 0x38 },
    { 0x33, 0, 0x3a }, { 0x33, 2, 0x3e }, { 0x33, 4, 0x42 }, { 0x33, 5, 0x44 }, { 0x33, 7, 0x48 },
    { 0x5c, 0, 0x6a }, { 0x5c, 1, 0x6c }, { 0x5c, 2, 0x6e }, { 0x5c, 3, 0x70 }, { 0x5c, 4, 0x72 },
};
int ieOf(int irq) { return irq == IRQ4 ? IE4 : irq + 4; }
}

ChalgearCore::ChalgearCore() : m_rom(0x80000, 0xff), m_cpu(this), m_fb(W * H, 0xffc8d0b8)
{
    std::memset(&m_s, 0, sizeof(m_s));
    std::memset(m_s.eeprom, 0xff, sizeof(m_s.eeprom));
}

bool ChalgearCore::load(const std::vector<RomFile>& roms, std::string& error)
{
    m_bios[0].clear(); m_bios[1].clear();
    for (auto& f : roms) {
        if (f.data.size() != 0x80000) continue;
        if (f.name == "ms040501.ic2") m_bios[0] = f.data;
        if (f.name == "ms040402.ic2") m_bios[1] = f.data;
        if (m_dir.empty() && !f.path.empty()) {
            size_t slash = f.path.find_last_of('/');
            m_dir = slash == std::string::npos ? std::string(".") : f.path.substr(0, slash);
        }
    }
    if (m_bios[0].empty() && m_bios[1].empty()) { error = "Missing ms040501.ic2 (or ms040402.ic2)"; return false; }
    selectBios();
    return true;
}

void ChalgearCore::setOption(int id, int value)
{
    // option 0: 0 = the 5th-grade firmware (ms040501), 1 = the 4th-grade one (ms040402)
    if (id != 0 || value == m_grade4) return;
    m_grade4 = value ? 1 : 0;
    selectBios();
}

void ChalgearCore::selectBios()
{
    int g = m_grade4;
    if (m_bios[g].empty()) g ^= 1;
    std::memcpy(m_rom.data(), m_bios[g].data(), 0x80000);
    // each firmware keeps its own EEPROM file beside the ROM set
    m_eepPath = m_dir.empty() ? std::string() : m_dir + (g ? "/chalgear4.eep" : "/chalgear5.eep");
    std::memset(m_s.eeprom, 0xff, sizeof(m_s.eeprom));
    if (!m_eepPath.empty())
        if (FILE* f = std::fopen(m_eepPath.c_str(), "rb")) {
            if (std::fread(m_s.eeprom, 1, sizeof(m_s.eeprom), f) != sizeof(m_s.eeprom)) std::memset(m_s.eeprom, 0xff, sizeof(m_s.eeprom));
            std::fclose(f);
        }
    reset();
}

void ChalgearCore::reset()
{
    uint8_t ee[2048];
    std::memcpy(ee, m_s.eeprom, sizeof(ee));
    std::memset(&m_s, 0, sizeof(m_s));
    std::memcpy(m_s.eeprom, ee, sizeof(ee));
    m_s.sfr[TBCKDVR] = 0xf0;
    m_s.sfr[TM0CON] = 0x70;
    m_s.sfr[RTCCON] = 0xf0;
    m_s.sfr[ADCON0L] = m_s.sfr[ADCON0H] = 0x80;
    m_s.sfr[ADINT0] = 0xf0;
    for (int i = 0; i < 5; i++) m_s.sfr[kTm8[i].c + 2] = 0x70;
    m_s.i2cScl = m_s.i2cSda = 1;
    m_s.i2cOut = 1;
    m_cpu.reset();
}

// ---------------------------------------------------------------------------
// data space
// ---------------------------------------------------------------------------
void (*ChalgearCore::s_sfrHook)(int, int, bool) = nullptr;

uint8_t ChalgearCore::prog_r8(uint32_t a)
{
    if (a & 0x80000) {
        if (s_sfrHook) s_sfrHook(int(a | 0x2000000), 0xff, false);
        return 0xff;
    }
    return m_rom[a & 0x7ffff];
}

uint8_t ChalgearCore::data_r8(uint32_t a)
{
    uint16_t o = uint16_t(a);
    if ((a >> 16) == 0 && o < 0x200) { uint8_t v = sfrRead(o); if (s_sfrHook) s_sfrHook(o, v, false); return v; }
    if ((a >> 16) == 0 && o < 0x1200) return m_s.ram[o - 0x200];
    if (o == 0x8000 || o == 0x8001) return lcdRead(o & 1);
    if (s_sfrHook) s_sfrHook(int(a | 0x1000000), 0xff, false);
    return 0xff;
}

void ChalgearCore::data_w8(uint32_t a, uint8_t d)
{
    uint16_t o = uint16_t(a);
    if ((a >> 16) == 0 && o < 0x200) { if (s_sfrHook) s_sfrHook(o, d, true); sfrWrite(o, d); return; }
    if ((a >> 16) == 0 && o < 0x1200) { m_s.ram[o - 0x200] = d; return; }
    if (o == 0x8000 || o == 0x8001) { lcdWrite(o & 1, d); return; }
    if (s_sfrHook) s_sfrHook(int(a | 0x1000000), d, true);
}

uint8_t ChalgearCore::sfrRead(int a)
{
    Msm665xx& c = m_cpu;
    switch (a) {
    case 0x00: return uint8_t(c.m_ssp); case 0x01: return uint8_t(c.m_ssp >> 8);
    case 0x02: return uint8_t(c.m_lrb); case 0x03: return uint8_t(c.m_lrb >> 8);
    case 0x04: return uint8_t(c.m_psw); case 0x05: return uint8_t(c.m_psw >> 8);
    case 0x06: return uint8_t(c.m_acc); case 0x07: return uint8_t(c.m_acc >> 8);
    case 0x08: return c.m_tsr; case 0x09: return c.m_dsr;
    case 0x0b: return c.m_romwin;
    case 0x11: return uint8_t(c.m_memscon | 0xfc);
    case RTCCON: return uint8_t(m_s.sfr[RTCCON] | 0xf0);
    case ADCON0L: case ADCON0H: return uint8_t(m_s.sfr[a] | 0x80);
    case ADINT0: return uint8_t(m_s.sfr[a] | 0xf0);
    case P6: {
        // P6.5 is SDA: an input bit reads the line (the EEPROM pulls it low)
        uint8_t io = m_s.sfr[P6IO];
        // input pins are pulled up; P6.0 is the ON / OFF key (low while held)
        uint8_t pins = uint8_t(0xff & ~((m_in >> 8) & 1));
        uint8_t v = uint8_t((m_s.sfr[P6] & io) | (~io & pins));
        if (!(io & 0x20)) v = uint8_t((v & ~0x20) | (m_s.i2cOut ? 0x20 : 0));
        else if (!m_s.i2cOut) v &= ~0x20;
        return v;
    }
    case P10: return keyRows();
    }
    return m_s.sfr[a];
}

void ChalgearCore::sfrWrite(int a, uint8_t d)
{
    Msm665xx& c = m_cpu;
    switch (a) {
    case 0x00: c.m_ssp = uint16_t((c.m_ssp & 0xff00) | d); return;
    case 0x01: c.m_ssp = uint16_t((c.m_ssp & 0x00ff) | d << 8); return;
    case 0x02: c.m_lrb = uint16_t((c.m_lrb & 0xff00) | d); return;
    case 0x03: c.m_lrb = uint16_t((c.m_lrb & 0x00ff) | d << 8); return;
    case 0x04: c.m_psw = uint16_t((c.m_psw & 0xff00) | d); return;
    case 0x05: c.m_psw = uint16_t((c.m_psw & 0x00ff) | d << 8); return;
    case 0x06: c.m_acc = uint16_t((c.m_acc & 0xff00) | d); return;
    case 0x07: c.m_acc = uint16_t((c.m_acc & 0x00ff) | d << 8); return;
    case 0x08: c.m_tsr = d & 0x0f; return;
    case 0x09: c.m_dsr = d & 0x0f; return;
    case 0x0b: c.m_romwin = d | 0x30; return;
    case 0x11: c.m_memscon = d & 0x03; return;
    case RTCCON:
        if (d & 1) m_s.rtcAcc = 0;      // RTCCL clears the counter and itself
        m_s.sfr[RTCCON] = d & 0x0e;
        return;
    case TM0C: case TM0C + 1:
        // writing the counter writes the reload register too
        m_s.sfr[a] = d; m_s.sfr[a + 2] = d;
        return;
    case ADCON0L:
        m_s.sfr[a] = d & 0x77;
        if ((d & 0x10) && !m_s.adScan) { m_s.adScanCh = d & 7; m_s.adScan = adTime(); }
        if (!(d & 0x10)) m_s.adScan = 0;
        return;
    case ADCON0H:
        m_s.sfr[a] = d & 0x77;
        if (d & 0x10) m_s.adSelect = adTime();
        return;
    case ADINT0:
        m_s.sfr[a] = d & 0x0f;
        return;
    case P6: case P6IO:
        m_s.sfr[a] = d;
        eepromLines();
        return;
    }
    for (int i = 0; i < 5; i++)
        if (a == kTm8[i].c) { m_s.sfr[a] = d; m_s.sfr[a + 1] = d; return; }
    m_s.sfr[a] = d;
}

// ---------------------------------------------------------------------------
// A/D converter: every channel reads a healthy battery (about 3/4 of full scale)
// ---------------------------------------------------------------------------
int32_t ChalgearCore::adTime() const
{
    static const int32_t kClk[4] = { 384, 256, 192, 128 };
    return kClk[(m_s.sfr[ADCON0H] >> 5) & 3];
}

void ChalgearCore::adResult(int ch)
{
    uint16_t v = 0x300;
    m_s.sfr[ADR00 + ch * 2] = uint8_t(v);
    m_s.sfr[ADR00 + ch * 2 + 1] = uint8_t(v >> 8);
}

void ChalgearCore::adTick(int clocks)
{
    if (m_s.adSelect > 0 && (m_s.adSelect -= clocks) <= 0) {
        m_s.adSelect = 0;
        adResult(m_s.sfr[ADCON0H] & 7);
        m_s.sfr[ADCON0H] &= ~0x10;
        m_s.sfr[ADINT0] |= 0x02;
        if (m_s.sfr[ADINT0] & 0x08) m_s.sfr[0x33] |= 0x20;
    }
    while (m_s.adScan > 0 && (m_s.adScan -= clocks) <= 0) {
        clocks = 0;
        adResult(m_s.adScanCh);
        if (m_s.adScanCh == 7) {
            m_s.sfr[ADINT0] |= 0x01;
            if (m_s.sfr[ADINT0] & 0x04) m_s.sfr[0x33] |= 0x20;
            if (m_s.sfr[ADCON0L] & 0x40) { m_s.adScan = 0; m_s.sfr[ADCON0L] &= ~0x10; break; }
            m_s.adScanCh = m_s.sfr[ADCON0L] & 7;
        } else {
            m_s.adScanCh++;
        }
        m_s.adScan = adTime();
    }
}

// ---------------------------------------------------------------------------
// interrupts and timers
// ---------------------------------------------------------------------------
int ChalgearCore::irq_pending()
{
    for (const Src& s : kSrc)
        if ((m_s.sfr[s.irq] & m_s.sfr[ieOf(s.irq)]) >> s.bit & 1) return s.vec;
    return -1;
}

void ChalgearCore::irq_taken(int vector)
{
    for (const Src& s : kSrc)
        if (s.vec == vector) { m_s.sfr[s.irq] &= uint8_t(~(1 << s.bit)); return; }
}

void ChalgearCore::tick(int clocks)
{
    m_s.clocks += uint64_t(clocks);
    adTick(clocks);
    const uint32_t tbc = uint32_t(16 - (m_s.sfr[TBCKDVR] & 0x0f));     // CPUCLK / TBCCLK
    // timer 0 (16-bit, auto-reload)
    uint8_t con = m_s.sfr[TM0CON];
    if ((con & 0x08) && (con & 7) != 7) {
        uint32_t div = tbc << (con & 7);
        m_s.pre[0] += uint32_t(clocks);
        uint32_t n = m_s.pre[0] / div;
        m_s.pre[0] %= div;
        uint32_t cnt = uint32_t(m_s.sfr[TM0C] | m_s.sfr[TM0C + 1] << 8);
        while (n) {
            uint32_t left = 0x10000 - cnt;
            if (n < left) { cnt += n; break; }
            n -= left;
            cnt = uint32_t(m_s.sfr[TM0R] | m_s.sfr[TM0R + 1] << 8);
            m_s.sfr[0x31] |= 0x01;
            m_s.sfr[TM0CON] ^= 0x80;
            if (cnt == 0xffff && n > 0x10000) n %= 0x10000;
        }
        m_s.sfr[TM0C] = uint8_t(cnt); m_s.sfr[TM0C + 1] = uint8_t(cnt >> 8);
    }
    // 8-bit timers 3, 4, 5, 6, 9
    static const uint16_t kDiv[8] = { 1, 2, 4, 8, 32, 256, 0, 0 };
    static const uint16_t kDiv6[8] = { 8, 16, 32, 64, 128, 256, 1024, 4096 };
    for (int i = 0; i < 5; i++) {
        const Tm8& t = kTm8[i];
        uint8_t tc = m_s.sfr[t.c + 2];
        if (!(tc & 0x08)) continue;
        uint32_t div;
        if (i == 3) { if (tc & 0x80) continue; div = tbc * kDiv6[tc & 7]; }
        else { if (!kDiv[tc & 7]) continue; div = tbc * kDiv[tc & 7]; }
        m_s.pre[1 + i] += uint32_t(clocks);
        uint32_t n = m_s.pre[1 + i] / div;
        m_s.pre[1 + i] %= div;
        uint32_t cnt = m_s.sfr[t.c];
        while (n) {
            uint32_t left = 0x100 - cnt;
            if (n < left) { cnt += n; break; }
            n -= left;
            cnt = m_s.sfr[t.c + 1];
            m_s.sfr[t.irq] |= uint8_t(1 << t.bit);
            if (i != 3) m_s.sfr[t.c + 2] ^= 0x80;
            if (cnt == 0xff) n = 0;
        }
        m_s.sfr[t.c] = uint8_t(cnt);
    }
    // the buzzer: timer 9's output on P11.6 when that pin is set to its secondary function
    {
        bool on = (m_s.sfr[0xce] & 0x08) && (m_s.sfr[0xcb] & 0x40);
        double level = on && (m_s.sfr[0xce] & 0x80) ? 1.0 : 0.0;
        m_audAcc += level * clocks;
        m_audClk += clocks;
        const double per = double(CLOCK) / 44100.0;
        while (m_audClk >= per) {
            double v = m_audAcc / m_audClk;     // average over the span (whole samples so far)
            m_audio.push_back(int16_t((v - 0.5) * (on ? 12000 : 0)));
            m_audClk -= per;
            m_audAcc = level * m_audClk;
        }
        if (m_audio.size() > 44100) m_audio.erase(m_audio.begin(), m_audio.end() - 4410);
    }
    // real-time counter (32.768 kHz crystal): 1, 0.5, 0.25 or 0.125 s
    if (m_s.sfr[RTCCON] & 0x02) {
        uint32_t period = uint32_t(CLOCK >> ((m_s.sfr[RTCCON] >> 2) & 3));
        m_s.rtcAcc += uint32_t(clocks);
        if (m_s.rtcAcc >= period) { m_s.rtcAcc -= period; m_s.sfr[0x33] |= 0x80; }
    }
}

// ---------------------------------------------------------------------------
// keypad and EEPROM
// ---------------------------------------------------------------------------
void ChalgearCore::setInputs(uint32_t pressed)
{
    // input bits (see chalgear.h) to key-matrix positions: bit = P8 column * 8 + P10 line
    static const int8_t kPos[25] = {
        3, 7, 5, 4,             // up, down, left, right (column 0)
        0, 16, 1, 8,            // OK, CE / back, menu, AC
        -1,                     // ON / OFF (P6.0)
        15, 13, 21, 29, 12, 20, 28, 11, 19, 27,   // 0-9
        23, 31,                 // . =
        2, 10, 18, 26,          // + - x /
    };
    uint32_t m = 0;
    for (int i = 0; i < 25; i++) if (kPos[i] >= 0 && (pressed >> i & 1)) m |= 1u << kPos[i];
    // the reset pinhole: a pulse on EXINT1 with P6.1 high makes the firmware restart itself
    if ((pressed & ~m_in) >> 25 & 1) m_s.sfr[0x31] |= 0x02;
    m_in = pressed;
    m_matrix = m;
}

void ChalgearCore::setMatrix(uint32_t m)
{
    m_matrix = m;
}

uint8_t ChalgearCore::keyRows()
{
    // P8.0-P8.3 driven low select the four columns; a pressed key pulls its P10 line low
    // (P10.0-P10.5 and P10.7; P10.6 reads low)
    uint8_t sel = uint8_t(~m_s.sfr[P8] & m_s.sfr[0xc0] & 0x0f);
    uint8_t rows = 0;
    for (int c = 0; c < 4; c++) if (sel >> c & 1) rows |= uint8_t(m_matrix >> (c * 8));
    return uint8_t(0xbf & ~rows);
}

void ChalgearCore::eepromLines()
{
    // P6.5 SDA, P6.6 SCL; an input pin floats high (pull-up)
    uint8_t p = m_s.sfr[P6], io = m_s.sfr[P6IO];
    int scl = (io & 0x40) ? (p >> 6 & 1) : 1;
    int sda = (io & 0x20) ? (p >> 5 & 1) : 1;
    int oldScl = m_s.i2cScl, oldSda = m_s.i2cSda;
    m_s.i2cScl = uint8_t(scl); m_s.i2cSda = uint8_t(sda);
    // states: 0 idle, 1 device byte, 2 word address, 3 write data, 4 read data, 5 ignore until stop
    if (scl && oldScl && oldSda && !sda) {          // start
        m_s.i2cState = 1; m_s.i2cBits = 0; m_s.i2cByte = 0; m_s.i2cOut = 1;
        return;
    }
    if (scl && oldScl && !oldSda && sda) {          // stop: a write cycle ends here
        m_s.i2cState = 0; m_s.i2cOut = 1;
        if (m_eepDirty) eepromSave();
        return;
    }
    if (m_s.i2cState == 0 || m_s.i2cState == 5) return;
    if (!oldScl && scl) {                           // rising edge: sample
        if (m_s.i2cBits < 8) {
            if (m_s.i2cState != 4) m_s.i2cByte = uint8_t(m_s.i2cByte << 1 | sda);
            m_s.i2cBits++;
        } else {
            // ninth clock: ack slot
            if (m_s.i2cState == 4 && sda) m_s.i2cState = 5;   // master NAK ends the read
            m_s.i2cBits = 0;
            if (m_s.i2cState == 4) m_s.i2cAddr++;
        }
    } else if (oldScl && !scl) {                    // falling edge: drive
        if (m_s.i2cBits == 8) {
            // byte done: ack and act on it
            uint8_t b = m_s.i2cByte;
            m_s.i2cOut = 1;
            switch (m_s.i2cState) {
            case 1:
                if ((b & 0xf0) != 0xa0) { m_s.i2cState = 5; return; }
                m_s.i2cDev = uint8_t((b >> 1) & 7);
                if (b & 1) { m_s.i2cState = 4; m_s.i2cOut = 0; m_s.i2cRead = 1; }
                else { m_s.i2cState = 2; m_s.i2cOut = 0; }
                break;
            case 2:
                m_s.i2cAddr = b; m_s.i2cState = 3; m_s.i2cOut = 0;
                break;
            case 3:
                m_s.eeprom[(m_s.i2cDev << 8 | m_s.i2cAddr) & 0x7ff] = b;
                m_eepDirty = true;
                m_s.i2cAddr = uint8_t((m_s.i2cAddr & 0xf0) | ((m_s.i2cAddr + 1) & 0x0f));
                m_s.i2cOut = 0;
                break;
            case 4:
                m_s.i2cOut = 1;     // release for the master's ack
                break;
            }
            m_s.i2cByte = 0;
        } else if (m_s.i2cState == 4) {
            if (m_s.i2cBits == 0 && m_s.i2cRead) m_s.i2cRead = 0;
            uint8_t v = m_s.eeprom[(m_s.i2cDev << 8 | m_s.i2cAddr) & 0x7ff];
            m_s.i2cOut = uint8_t(v >> (7 - m_s.i2cBits) & 1);
        } else {
            m_s.i2cOut = 1;
        }
    }
}

void ChalgearCore::eepromSave()
{
    m_eepDirty = false;
    if (m_eepPath.empty()) return;
    std::string tmp = m_eepPath + ".tmp";
    if (FILE* f = std::fopen(tmp.c_str(), "wb")) {
        bool ok = std::fwrite(m_s.eeprom, 1, sizeof(m_s.eeprom), f) == sizeof(m_s.eeprom);
        ok = std::fclose(f) == 0 && ok;
        if (ok) std::rename(tmp.c_str(), m_eepPath.c_str()); else std::remove(tmp.c_str());
    }
}

// ---------------------------------------------------------------------------
// NT7502 LCD controller (MAME's sed1560 / nt7502 command set)
// ---------------------------------------------------------------------------
static const int PAGE = 132;   // NT7502: 132 columns x 9 pages (1188 bytes); MAME passes the SED1560's 166

uint8_t ChalgearCore::lcdRead(int a)
{
    if (!a) return uint8_t((m_s.adc << 6) | (m_s.lcdOn << 5));   // never busy
    uint8_t d = m_s.data;
    if (m_s.column < PAGE) {
        m_s.data = m_s.ddr[(m_s.page * PAGE + m_s.column) % 1188];
        if (!m_s.modifyWrite) m_s.column++;
    } else {
        m_s.data = 0;
    }
    return d;
}

void ChalgearCore::lcdWrite(int a, uint8_t d)
{
    if (a) {
        m_s.data = d;
        if (m_s.column < PAGE) { m_s.ddr[(m_s.page * PAGE + m_s.column) % 1188] = d; m_s.column++; }
        return;
    }
    if (m_s.lastCmd == 0x81) { m_s.contrast = d & 0x3f; m_s.lastCmd = 0; return; }
    if (m_s.lastCmd == 0xad) { m_s.lastCmd = 0; return; }
    if (d == 0x81 || d == 0xad) { m_s.lastCmd = d; return; }
    if ((d & 0xfe) == 0xae) m_s.lcdOn = d & 1;
    else if ((d & 0xc0) == 0x40) m_s.startLine = d & 0x3f;
    else if ((d & 0xf0) == 0xb0) m_s.page = d & 0x0f;
    else if ((d & 0xf0) == 0x00) m_s.column = uint8_t((m_s.column & 0xf0) | (d & 0x0f));
    else if ((d & 0xf0) == 0x10) m_s.column = uint8_t((m_s.column & 0x0f) | ((d << 4) & 0xf0));
    else if ((d & 0xfe) == 0xa0) m_s.adc = d & 1;
    else if ((d & 0xfe) == 0xa6) m_s.reverse = d & 1;
    else if ((d & 0xfe) == 0xa4) m_s.fill = d & 1;
    else if (d == 0xe2) { m_s.startLine = 0; m_s.column = 0; m_s.page = 0; }
    else if (d == 0xe0) { m_s.modifyWrite = 1; m_s.oldColumn = m_s.column; }
    else if (d == 0xee) { m_s.modifyWrite = 0; m_s.column = m_s.oldColumn; }
}

void ChalgearCore::render()
{
    const uint32_t off = 0xffc8d0b8, on = 0xff1c2418;
    for (int y = 0; y < H; y++) {
        int line = (y + m_s.startLine) & 63;
        for (int x = 0; x < W; x++) {
            // the glass shows segments 0-99 counted from the right: with ADC reversed (as the
            // firmware sets it) that is RAM columns 32-131 left to right
            int col = m_s.adc ? (32 + x) : (99 - x);
            int bit = m_s.ddr[(line >> 3) * PAGE + col] >> (line & 7) & 1;
            if (m_s.fill) bit = 1;
            if (m_s.reverse) bit ^= 1;
            if (!m_s.lcdOn) bit = 0;
            m_fb[y * W + x] = bit ? on : off;
        }
    }
}

// ---------------------------------------------------------------------------
void ChalgearCore::runFrame()
{
    int budget = CLOCK / 60;
    while (budget > 0) {
        int n = m_cpu.run(64);
        tick(n);
        budget -= n;
    }
    render();
}

size_t ChalgearCore::readAudio(int16_t* out, size_t maxSamples)
{
    size_t n = m_audio.size() < maxSamples ? m_audio.size() : maxSamples;
    std::memcpy(out, m_audio.data(), n * sizeof(int16_t));
    m_audio.erase(m_audio.begin(), m_audio.begin() + long(n));
    return n;
}

namespace {
const uint32_t kStateMagic = 0x31474843;   // 'CHG1'
}

bool ChalgearCore::saveState(std::vector<uint8_t>& out)
{
    out.clear();
    auto put = [&](const void* p, size_t n) { const uint8_t* b = (const uint8_t*)p; out.insert(out.end(), b, b + n); };
    Msm665xx& c = m_cpu;
    put(&kStateMagic, 4);
    put(&c.m_acc, 2); put(&c.m_pc, 2); put(&c.m_ppc, 4); put(&c.m_psw, 2); put(&c.m_lrb, 2); put(&c.m_ssp, 2);
    put(&c.m_csr, 1); put(&c.m_dsr, 1); put(&c.m_tsr, 1); put(&c.m_romwin, 1); put(&c.m_memscon, 1);
    put(&c.m_state, 1); put(&c.m_inst, 1); put(&c.m_fetch_byte, 1); put(&c.m_adr, 2); put(&c.m_seg, 2); put(c.m_tmp, 4);
    put(&m_s, sizeof(m_s));
    return true;
}

bool ChalgearCore::loadState(const std::vector<uint8_t>& in)
{
    const size_t need = 4 + 2 + 2 + 4 + 2 + 2 + 2 + 5 + 3 + 2 + 2 + 4 + sizeof(m_s);
    if (in.size() != need) return false;
    uint32_t magic; std::memcpy(&magic, in.data(), 4);
    if (magic != kStateMagic) return false;
    const uint8_t* p = in.data() + 4;
    auto get = [&](void* d, size_t n) { std::memcpy(d, p, n); p += n; };
    Msm665xx& c = m_cpu;
    get(&c.m_acc, 2); get(&c.m_pc, 2); get(&c.m_ppc, 4); get(&c.m_psw, 2); get(&c.m_lrb, 2); get(&c.m_ssp, 2);
    get(&c.m_csr, 1); get(&c.m_dsr, 1); get(&c.m_tsr, 1); get(&c.m_romwin, 1); get(&c.m_memscon, 1);
    get(&c.m_state, 1); get(&c.m_inst, 1); get(&c.m_fetch_byte, 1); get(&c.m_adr, 2); get(&c.m_seg, 2); get(c.m_tmp, 4);
    get(&m_s, sizeof(m_s));
    m_audio.clear();
    m_audAcc = m_audClk = 0;
    return true;
}
