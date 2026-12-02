// PocketPlug - Applied Concepts Boris / Boris Diplomat. See boris.h.
// SPDX-License-Identifier: GPL-2.0-or-later

#include "boris.h"
#include <algorithm>
#include <cstring>
#include <climits>

namespace { constexpr int64_t STOPPED = INT64_MAX; }

BorisCore::BorisCore(const std::string& id) : m_id(id), m_dpl(id == "borisdpl")
{
    m_clock = m_dpl ? 1500000 : 2000000;
    std::memset(m_rom, 0xff, sizeof(m_rom));
    std::memset(m_out, 0, sizeof(m_out));
    std::memset(&m_s, 0, sizeof(m_s));
    // 3853 LFSR: timer value -> counts until it reaches 0xfe
    m_lfsrCycles[0xff] = 0xff;
    uint8_t reg = 0xfe;
    for (int i = 0xfe; i >= 0; i--) {
        m_lfsrCycles[reg] = uint8_t(i);
        reg = uint8_t(reg << 1 | (((reg >> 7) ^ (reg >> 5) ^ (reg >> 4) ^ (reg >> 3) ^ 1) & 1));
    }
    m_cpu.ctx = this;
    m_cpu.memRd = memRd; m_cpu.memWr = memWr; m_cpu.portRd = portRd; m_cpu.portWr = portWr; m_cpu.intCycle = intAck;
}

bool BorisCore::load(const std::vector<RomFile>& roms, std::string& error)
{
    int got = 0;
    for (auto& r : roms) {
        if (r.data.size() != 0x800) continue;
        if (m_dpl && r.name == "007-7024-00_7847.u8") { std::memcpy(m_rom, r.data.data(), 0x800); got = 3; }
        if (!m_dpl && (r.name == "007-7020-01_c10617" || r.name == "007-7020-00_c10502")) { std::memcpy(m_rom, r.data.data(), 0x800); got |= 1; }
        if (!m_dpl && (r.name == "007-7021-01_c10618" || r.name == "007-7021-00_c10503")) { std::memcpy(m_rom + 0x800, r.data.data(), 0x800); got |= 2; }
    }
    if (got != 3) { error = "Missing the program ROM(s)"; return false; }
    reset();
    return true;
}

void BorisCore::reset()
{
    // the support chip's registers clear at power-on (MAME writes 0 to all four)
    m_s.request = 0; m_s.extEnable = 0; m_s.timerEnable = 0;
    m_s.timerStarted = 0; m_s.timerCount = 0; m_s.timerModulo = 0;
    m_s.prescaler = m_dpl ? 1 : 31;
    m_s.timerDue = STOPPED;
    m_s.intVector = m_dpl ? 0x5020 : 0;
    m_s.io0 = m_s.io1 = m_s.latch4042 = 0;
    m_s.ramAddr = m_s.matrix = m_s.digitData = 0;
    if (!m_dpl) timerStart(0);
    updateIrq();
    m_cpu.reset();
}

void BorisCore::setInputs(uint32_t pressed)
{
    m_keys = pressed;
    m_s.inReset = (pressed >> 16) & 1;     // RESET is held on the CPU's reset pin
    if (m_s.inReset) reset();
}

// key bit for MAME's IN.row bit col, per model (the pad is the same, the wiring isn't)
uint8_t BorisCore::padRow(int row) const
{
    // pad index: 0-3 G7 H8 9 CE, 4-7 D4 E5 F6 TIME, 8-11 A1 B2 C3 RANK, 12-15 0 - BW ENTER
    // boris: IN.0 = pad row 0, IN.1 = row 1, IN.2 = row 2, IN.3 = row 3
    // borisdpl: IN.0 = pad row 3, IN.1 = row 2, IN.2 = row 1, IN.3 = row 0
    int padRow = m_dpl ? 3 - row : row;
    return uint8_t((m_keys >> (padRow * 4)) & 0xf);
}

void BorisCore::updateIrq() { m_cpu.setIrq(m_s.request != 0); }

uint16_t BorisCore::intAck(void* c)
{
    auto* s = static_cast<BorisCore*>(c);
    if (s->m_s.extEnable && s->m_s.request) { s->m_s.request = 0; s->updateIrq(); return uint16_t(s->m_s.intVector | 0x80); }
    if (s->m_s.timerEnable && s->m_s.request) { s->m_s.request = 0; s->updateIrq(); return uint16_t(s->m_s.intVector & ~0x80); }
    return 0;
}

void BorisCore::timerStart(uint8_t value)
{
    if (!m_dpl) {
        m_s.timerDue = value != 0xff ? int64_t(m_s.prescaler) * m_lfsrCycles[value] : STOPPED;
    } else {
        m_s.timerCount = value;
        m_s.timerDue = m_s.timerStarted ? int64_t(m_s.prescaler) : STOPPED;
    }
}

void BorisCore::timerTick()
{
    if (!m_dpl) {
        if (m_s.timerEnable) { m_s.request = 1; updateIrq(); }
        m_s.timerDue = int64_t(m_s.prescaler) * 0xff;
    } else {
        if (--m_s.timerCount == 0) {
            m_s.timerCount = m_s.timerModulo;
            if (m_s.timerEnable) { m_s.request = 1; updateIrq(); }
        }
        timerStart(m_s.timerCount);
    }
}

void BorisCore::psuWrite(int reg, uint8_t d)
{
    if (!m_dpl) {           // 3853 SMI
        switch (reg) {
        case 0: m_s.intVector = uint16_t(d << 8 | (m_s.intVector & 0xff)); break;
        case 1: m_s.intVector = uint16_t((m_s.intVector & 0xff00) | d); break;
        case 2: m_s.extEnable = (d & 3) == 1; m_s.timerEnable = (d & 3) == 3; updateIrq(); break;
        case 3: m_s.request = 0; updateIrq(); timerStart(d); break;
        }
        return;
    }
    switch (reg) {          // 38T56 PSU
    case 0: m_s.ram[m_s.ramAddr] = d; break;          // port A: RAM data
    case 1: m_s.ramAddr = d; break;                    // port B: RAM address
    case 2: {
        int p = 200;
        if (~d & 0x80) p /= 20;
        if (~d & 0x40) p /= 5;
        if (~d & 0x20) p /= 2;
        m_s.prescaler = uint16_t(p);
        uint8_t prev = m_s.timerStarted;
        m_s.timerStarted = (d >> 3) & 1;
        if (m_s.timerStarted != prev) timerStart(m_s.timerCount);
        m_s.extEnable = d & 1;
        m_s.timerEnable = (d >> 1) & 1;
        updateIrq();
        break;
    }
    case 3:
        m_s.timerModulo = d;
        m_s.request = 0; updateIrq();
        timerStart(d);
        break;
    }
}

uint8_t BorisCore::psuRead(int reg)
{
    if (!m_dpl) return reg == 0 ? uint8_t(m_s.intVector >> 8) : reg == 1 ? uint8_t(m_s.intVector) : 0;
    switch (reg) {
    case 0: return m_s.ram[m_s.ramAddr];
    case 1: return m_s.ramAddr;
    case 2: return 0x80;                     // external interrupt pin: idle
    default: return m_s.timerCount;
    }
}

uint8_t BorisCore::memRd(void* c, uint16_t a)
{
    auto* s = static_cast<BorisCore*>(c);
    if (s->m_dpl) return s->m_rom[a & 0x7ff];
    a &= 0xfff;
    if (a < 0xc00) return s->m_rom[a];
    return s->m_s.ram[a & 0xff];
}

void BorisCore::memWr(void* c, uint16_t a, uint8_t d)
{
    auto* s = static_cast<BorisCore*>(c);
    if (s->m_dpl) return;
    a &= 0xfff;
    if (a >= 0xc00) s->m_s.ram[a & 0xff] = d;
}

void BorisCore::latchDisplay()
{
    if (!m_dpl) {
        // port 1 is latched by the 4042 while its clock (port 0 bit 3, inverted output) is low
        uint8_t v = m_s.io1;
        if (m_s.io0 & 8)
            m_s.latch4042 = uint8_t(((v >> 4) & 1) << 7 | ((v >> 2) & 1) << 6 | ((v >> 0) & 1) << 5 | ((v >> 6) & 1) << 4 |
                                    ((v >> 5) & 1) << 3 | ((v >> 1) & 1) << 2 | ((v >> 3) & 1) << 1 | ((v >> 7) & 1));
        m_s.curSegs = uint16_t(~(m_s.latch4042 << 8 | m_s.io1));
        m_s.curDigit = uint8_t(~m_s.io0 & 7);
    } else {
        m_s.curSegs = m_s.digitData;
        m_s.curDigit = m_s.matrix & 7;
    }
}

uint8_t BorisCore::portRd(void* c, uint8_t p)
{
    auto* s = static_cast<BorisCore*>(c);
    if (!s->m_dpl) {
        if (p == 0) {
            uint8_t d = s->m_s.io0;
            uint8_t sel = ~d & 7;
            if (sel >= 4) d |= uint8_t(s->padRow(sel - 4) << 4);
            return d;
        }
        if (p >= 0x0c && p <= 0x0f) return s->psuRead(p & 3);
        return 0;
    }
    if (p == 0) {
        uint8_t d = s->m_s.matrix;
        if ((s->m_s.matrix & 7) < 4) d |= uint8_t(s->padRow(s->m_s.matrix & 3) << 4);
        return d;
    }
    if (p >= 4 && p <= 7) return s->psuRead(p & 3);
    return 0;
}

void BorisCore::portWr(void* c, uint8_t p, uint8_t d)
{
    auto* s = static_cast<BorisCore*>(c);
    if (!s->m_dpl) {
        if (p == 0) { s->m_s.io0 = d; s->latchDisplay(); }
        else if (p == 1) { s->m_s.io1 = d; s->latchDisplay(); }
        else if (p >= 0x0c && p <= 0x0f) s->psuWrite(p & 3, d);
        return;
    }
    if (p == 0) { s->m_s.matrix = d; s->latchDisplay(); }
    else if (p == 1) { s->m_s.digitData = uint8_t(~d & 0x7f); s->latchDisplay(); }
    else if (p >= 4 && p <= 7) s->psuWrite(p & 3, d);
}

void BorisCore::runFrame()
{
    const int perFrame = m_clock / 60;
    int done = 0;
    if (!m_s.inReset) {
        while (done < perFrame) {
            // one instruction at a time: the display multiplex is faster than any useful slice
            int ran = m_cpu.run(1);
            done += ran;
            // the digit shown during this slice (the display is multiplexed)
            uint8_t dg = m_s.curDigit;
            for (int b = 0; b < 16; b++) if (m_s.curSegs >> b & 1) m_acc[dg][b] += uint64_t(ran);
            m_accTotal += uint64_t(ran);
            if (m_s.timerDue != STOPPED) {
                m_s.timerDue -= ran;
                while (m_s.timerDue != STOPPED && m_s.timerDue <= 0) {
                    int64_t over = m_s.timerDue;
                    timerTick();
                    if (m_s.timerDue != STOPPED) m_s.timerDue += over;
                }
            }
        }
    }
    // brightness: duty over the last two frames (one scan of the eight digits takes about
    // 1.4 frames on Boris), scaled for the 1/8 multiplex
    std::memcpy(m_hist[1], m_hist[0], sizeof(m_hist[0]));
    std::memcpy(m_hist[0], m_acc, sizeof(m_acc));
    m_histTotal[1] = m_histTotal[0];
    m_histTotal[0] = m_accTotal;
    uint64_t total = m_histTotal[0] + m_histTotal[1];
    for (int d = 0; d < 8; d++) {
        // Boris numbers its digits right to left (MAME digit7 is leftmost)
        int src = m_dpl ? d : 7 - d;
        for (int b = 0; b < 16; b++) {
            uint64_t on = m_hist[0][src][b] + m_hist[1][src][b];
            uint64_t v = total ? on * 255 * 8 / total : 0;
            m_out[d * 16 + b] = uint32_t(std::min<uint64_t>(255, v));
        }
    }
    std::memset(m_acc, 0, sizeof(m_acc));
    m_accTotal = 0;
    m_audioDue += 735;
}

size_t BorisCore::readAudio(int16_t* out, size_t maxSamples)
{
    size_t n = std::min<size_t>(maxSamples, m_audioDue);
    std::memset(out, 0, n * sizeof(int16_t));
    m_audioDue -= uint32_t(n);
    return n;
}

bool BorisCore::saveState(std::vector<uint8_t>& out)
{
    m_cpu.saveTo(m_s.cpu);
    uint32_t magic = 0x53524f42;   // 'BORS'
    out.clear();
    auto put = [&](const void* p, size_t n) { const uint8_t* b = (const uint8_t*)p; out.insert(out.end(), b, b + n); };
    put(&magic, 4); put(&m_s, sizeof(m_s));
    return true;
}

bool BorisCore::loadState(const std::vector<uint8_t>& in)
{
    if (in.size() != 4 + sizeof(m_s)) return false;
    uint32_t magic; std::memcpy(&magic, in.data(), 4);
    if (magic != 0x53524f42) return false;
    std::memcpy(&m_s, in.data() + 4, sizeof(m_s));
    m_cpu.loadFrom(m_s.cpu);
    return true;
}
