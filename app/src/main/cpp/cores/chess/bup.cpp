// PocketPlug - Mephisto Blitz- und Problemlösungs-Modul
// SPDX-License-Identifier: GPL-2.0-or-later
//
// Port of MAME's hegenerglaser/mm2.cpp (B&P sets) (Dirk Verwiebe, Cowering, hap). See bup.h.

#include "bup.h"
#include <algorithm>
#include <cstring>

namespace {
constexpr int AUDIO_HZ = 44100;
}

BupCore::BupCore(std::string romLo, std::string romHi, bool prototype, bool slot)
    : m_romLo(std::move(romLo)), m_romHi(std::move(romHi)), m_proto(prototype), m_slot(slot), m_cpu(this)
{
    // 7.3728 MHz / 2, IRQ from the 4020's Q13 (450 Hz); the prototype 4.194304 MHz / 2 and 512 Hz
    m_hz = m_proto ? 2097152 : 3686400;
    m_irqPeriod = m_proto ? 4096 : 0x2000;
    std::memset(m_out, 0, sizeof(m_out));
    std::memset(m_ledAcc, 0, sizeof(m_ledAcc));
    std::memset(&m_s, 0, sizeof(m_s));
}

bool BupCore::load(const std::vector<RomFile>& roms, std::string& error)
{
    m_rom.assign(0x10000, 0xff);
    bool lo = false, hi = false;
    for (auto& r : roms) {
        if (r.name == m_romLo && r.data.size() == 0x4000) { std::memcpy(&m_rom[0x8000], r.data.data(), 0x4000); lo = true; }
        else if (r.name == m_romHi && r.data.size() == 0x4000) { std::memcpy(&m_rom[0xc000], r.data.data(), 0x4000); hi = true; }
    }
    if (!lo || !hi) { error = "Missing the module's ROMs (" + m_romLo + ", " + m_romHi + ")"; return false; }
    m_s.board.init(true, int32_t(int64_t(m_hz) * 150 / 1000));   // 150 ms sensor delay
    m_s.lcd.init(4, 8);
    m_s.lcd.setLevel(0.75f);
    reset();
    return true;
}

void BupCore::reset()
{
    std::memset(m_s.ram, 0, sizeof(m_s.ram));
    m_s.mux = 0xff; m_s.ledData = 0; m_s.latch = 0; m_s.irqLine = 0;
    m_s.irqCount = m_irqPeriod;
    m_cpu.setIrq(false);
    m_cpu.p = 0x34;
    m_cpu.reset();
}

void BupCore::setInputs(uint32_t pressed)
{
    // the two RES keys in series pulse the CPU's reset
    if ((pressed & 0x30000) == 0x30000 && (m_keys & 0x30000) != 0x30000) {
        m_s.irqLine = 0; m_cpu.setIrq(false);
        m_cpu.reset();
    }
    m_keys = pressed;
}

void BupCore::updateLcd()
{
    uint32_t data = (m_s.latch & 0x80) ? ~m_s.digitData : m_s.digitData;
    for (int i = 0; i < 4; i++) m_s.lcd.writeRow(m_time + uint64_t(m_ran), i, data >> (i * 8) & 0xff);
}

uint8_t BupCore::read(uint16_t a)
{
    if (a < 0x1000) return m_s.ram[a];
    if (a >= 0x8000) return m_rom[a];
    if (a >= 0x1800 && a < 0x1808) {
        // keypad: the LCD common (latch Q7) picks the row, the address the key; pressed = d7 low
        uint8_t row = uint8_t(m_keys >> ((m_s.latch & 0x80) ? 8 : 0));
        return uint8_t(~((row >> (a & 7) & 1) << 7));
    }
    if (a == 0x2000) {
        uint8_t b = 0xff;
        for (int i = 0; i < 8; i++) if (!(m_s.mux >> i & 1)) b &= uint8_t(~m_s.board.readRank(i));
        return b;
    }
    if (m_slot && a >= 0x4000) return 0xff;   // the 2025 version's MM II module slot, empty
    return 0xff;   // the 2025 version's empty module slot at 4000-7FFF reads open bus too
}

void BupCore::write(uint16_t a, uint8_t d)
{
    if (a < 0x1000) { m_s.ram[a] = d; return; }
    if (a >= 0x1000 && a < 0x1008) {
        int bit = a & 7;
        m_s.latch = uint8_t((m_s.latch & ~(1 << bit)) | ((d >> 7 & 1) << bit));
        if (bit == 7) updateLcd();
        return;
    }
    switch (a) {
    case 0x2800:
        // the LCD shift registers; this access also clears the IRQ
        m_s.digitData = (m_s.digitData >> 8) | (uint32_t(d) << 24);
        updateLcd();
        m_s.irqLine = 0; m_cpu.setIrq(false);
        return;
    case 0x3000: m_s.ledData = d; return;
    case 0x3800: m_s.mux = d; return;
    default: return;
    }
}

void BupCore::runFrame()
{
    const int perFrame = m_hz / 60;
    int done = 0;
    const double perSample = double(m_hz) / AUDIO_HZ;
    uint64_t start = m_time;
    while (done < perFrame) {
        m_carry += perSample;
        int slice = int(m_carry);
        m_carry -= slice;
        m_ran = 0;
        while (m_ran < slice) {
            int step = std::min(slice - m_ran, int(m_s.irqCount));
            int n = m_cpu.run(step);
            if (n <= 0) n = step;
            m_ran += n;
            m_s.irqCount -= n;
            m_s.board.tick(n);
            if (m_s.irqCount <= 0) { m_s.irqCount += m_irqPeriod; m_s.irqLine = 1; m_cpu.setIrq(true); }
        }
        m_time += uint64_t(m_ran);
        m_ran = 0;
        done += slice;
        for (int r = 0; r < 8; r++) {
            if (m_s.mux >> r & 1) continue;
            for (int f = 0; f < 8; f++) if (m_s.ledData >> f & 1) m_ledAcc[r * 8 + f]++;
        }
        for (int i = 0; i < 6; i++) if (m_s.latch >> i & 1) m_ledAcc[64 + i]++;
        m_slices++;
        // sound on Q6: a 1-bit DAC, or on the prototype a 4096 Hz beeper it gates
        bool q6 = (m_s.latch & 0x40) != 0;
        if (m_proto) {
            m_beepPhase += 4096.0 / AUDIO_HZ;
            if (m_beepPhase >= 1.0) m_beepPhase -= 1.0;
            m_audio.push_back(q6 ? (m_beepPhase < 0.5 ? 6000 : -6000) : 0);
        } else m_audio.push_back(q6 ? 6000 : 0);
    }
    m_s.lcd.frame(m_time, uint32_t(m_time - start));

    std::memset(m_out, 0, sizeof(m_out));
    for (int i = 0; i < 64; i++) m_out[i] = m_s.board.piece[i];
    m_out[64] = m_s.board.hand;
    m_out[65] = uint32_t(m_s.board.handPos + 1);
    for (int i = 0; i < 64; i++) m_out[66 + i] = std::min<uint32_t>(255, m_slices ? m_ledAcc[i] * 255 * 8 / m_slices : 0);
    for (int d = 0; d < 4; d++) for (int sgm = 0; sgm < 8; sgm++) m_out[130 + d * 8 + sgm] = m_s.lcd.on(d, sgm) ? 1 : 0;
    // module LEDs in the order they sit: clock (Q5), End (Q4), Err (Q3), + (Q2), black (Q0), white (Q1)
    static const int order[6] = { 5, 4, 3, 2, 0, 1 };
    for (int i = 0; i < 6; i++) m_out[170 + i] = std::min<uint32_t>(255, m_slices ? m_ledAcc[64 + order[i]] * 255 * 2 / m_slices : 0);
    std::memset(m_ledAcc, 0, sizeof(m_ledAcc));
    m_slices = 0;
    if (m_audio.size() > 44100) m_audio.erase(m_audio.begin(), m_audio.end() - 4410);
}

size_t BupCore::readAudio(int16_t* out, size_t maxSamples)
{
    size_t n = std::min(maxSamples, m_audio.size());
    std::memcpy(out, m_audio.data(), n * sizeof(int16_t));
    m_audio.erase(m_audio.begin(), m_audio.begin() + long(n));
    return n;
}

bool BupCore::saveState(std::vector<uint8_t>& out)
{
    out.clear();
    uint32_t magic = 0x50554221;   // '!BUP'
    auto put = [&](const void* p, size_t n) { const uint8_t* b = (const uint8_t*)p; out.insert(out.end(), b, b + n); };
    put(&magic, 4);
    put(&m_s, sizeof(m_s));
    struct { uint16_t pc; uint8_t a, x, y, s, p, wait, stop, irq, nmi; } c =
        { m_cpu.pc, m_cpu.a, m_cpu.x, m_cpu.y, m_cpu.s, m_cpu.p, m_cpu.waiting, m_cpu.stopped, m_cpu.m_irqLine, m_cpu.m_nmiPending };
    put(&c, sizeof(c));
    put(&m_time, sizeof(m_time));
    return true;
}

bool BupCore::loadState(const std::vector<uint8_t>& in)
{
    struct { uint16_t pc; uint8_t a, x, y, s, p, wait, stop, irq, nmi; } c;
    if (in.size() != 4 + sizeof(m_s) + sizeof(c) + sizeof(m_time)) return false;
    uint32_t magic; std::memcpy(&magic, in.data(), 4);
    if (magic != 0x50554221) return false;
    const uint8_t* p = in.data() + 4;
    std::memcpy(&m_s, p, sizeof(m_s)); p += sizeof(m_s);
    std::memcpy(&c, p, sizeof(c)); p += sizeof(c);
    std::memcpy(&m_time, p, sizeof(m_time));
    m_cpu.pc = c.pc; m_cpu.a = c.a; m_cpu.x = c.x; m_cpu.y = c.y; m_cpu.s = c.s; m_cpu.p = c.p;
    m_cpu.waiting = c.wait; m_cpu.stopped = c.stop; m_cpu.m_irqLine = c.irq; m_cpu.m_nmiPending = c.nmi;
    return true;
}
