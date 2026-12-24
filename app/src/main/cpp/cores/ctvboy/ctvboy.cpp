// PocketPlug - Gakken Compact Vision TV Boy. Port of MAME's misc/ctvboy.cpp (hap). See ctvboy.h.
// SPDX-License-Identifier: BSD-3-Clause

#include "ctvboy.h"
#include <algorithm>
#include <cmath>
#include <cstring>

static const double CPU_CLOCK = 3579545.0 / 4.0;

CtvBoyCore::CtvBoyCore() : m_cpu(this), m_vdg(this)
{
    m_cpu.setExpanded(true);          // the registers and 80-FF are the MCU's own; the rest comes through extRead
    std::memset(&m_s, 0, sizeof(m_s));
    std::memset(m_frame, 0, sizeof(m_frame));
}

bool CtvBoyCore::load(const std::vector<RomFile>& roms, std::string& error)
{
    m_rom.clear();
    for (auto& r : roms) if (r.data.size() == 0x1000) m_rom = r.data;
    if (m_rom.empty()) { error = roms.empty() ? "Pick a cartridge: the console has no game of its own" : "A TV Boy cartridge is 4,096 bytes"; return false; }
    m_crc = 0xffffffffu;
    for (uint8_t b : m_rom) { m_crc ^= b; for (int i = 0; i < 8; i++) m_crc = m_crc >> 1 ^ (m_crc & 1 ? 0xedb88320u : 0); }
    m_crc = ~m_crc;
    m_cpu.setU4(m_crc != 0xb5c33f5b);  // Shigaisen 200X-nen is on an HD6801V0, without the extra timers
    reset();
    return true;
}

void CtvBoyCore::reset()
{
    std::memset(&m_s, 0, sizeof(m_s));
    m_s.decayAt = m_s.irqOff = -1;
    m_vdg.reset();
    m_cpu.setIrq1(false);
    m_cpu.reset();
    m_audioLast = m_cpu.cycles();
    m_s.nextHsync = m_cpu.cycles() * 4 + 228;
}

uint8_t CtvBoyCore::extRead(uint16_t a)
{
    if (a >= 0xf000) return m_rom.empty() ? 0xff : m_rom[a & 0xfff];
    if (a >= 0x40 && a < 0x80) return m_s.low[a & 0x3f];
    if (a >= 0x1000 && a < 0x1800) return m_s.vram[a & 0x7ff];
    return 0;
}

void CtvBoyCore::extWrite(uint16_t a, uint8_t d)
{
    if (a >= 0x40 && a < 0x80) m_s.low[a & 0x3f] = d;
    else if (a >= 0x1000 && a < 0x1800) m_s.vram[a & 0x7ff] = d;
    else if (a == 0x2000) {
        m_vdg.changeMode(MC6847::MODE_GM1, d & 1);
        m_vdg.changeMode(MC6847::MODE_GM0, d >> 1 & 1);
        m_vdg.changeMode(MC6847::MODE_INTEXT, d >> 2 & 1);
        m_vdg.changeMode(MC6847::MODE_AS, d >> 3 & 1);
        m_vdg.changeMode(MC6847::MODE_AG, d >> 4 & 1);
        m_vdg.changeMode(MC6847::MODE_CSS, d >> 5 & 1);
    }
}

uint8_t CtvBoyCore::portIn(int port)
{
    if (port == 1) {                   // P17: the video chip's horizontal sync, low for the last 16 clocks of a line
        int64_t t = (vdgNow() - m_s.nextHsync) % 228;
        if (t < 0) t += 228;
        return t < 212 ? 0x80 : 0;
    }
    if (port == 2) {                   // P21-P24: the controls, active low
        const uint32_t i = m_inputs;
        uint8_t v = 0;
        if (m_s.mux & 1) v |= uint8_t((i >> 4 & 1) << 1 | (i >> 5 & 1) << 2 | (i >> 6 & 1) << 3);
        if (m_s.mux & 2) v |= uint8_t((i & 0xf) << 1);
        return uint8_t(~v);
    }
    return 0xff;
}

void CtvBoyCore::portOut(int port, uint8_t data, uint8_t)
{
    if (port != 1) return;
    audioTo(m_cpu.cycles());
    m_s.mux = ~data & 3;               // P10, P11: which controls
    const uint8_t on = data >> 5 & 1;  // P15: speaker on
    if (on) { m_s.gain = 1.0; m_s.decayAt = -1; }
    else if (m_s.speakerOn) m_s.decayAt = m_cpu.cycles();
    m_s.speakerOn = on;
    m_s.level = data >> 6 & 1;         // P16: speaker
}

uint8_t CtvBoyCore::vdgInput(uint16_t address)
{
    uint8_t d = m_s.vram[address & 0x7ff];
    m_vdg.changeMode(MC6847::MODE_INV, d >> 6 & 1);
    return d;
}

void CtvBoyCore::vdgFsync(int state)
{
    if (!state) { m_cpu.setIrq1(true); m_s.irqOff = m_cpu.cycles() + 14; }   // a 15 microsecond pulse
}

void CtvBoyCore::runFrame()
{
    for (int guard = 0; guard < 800; guard++) {
        int64_t next = m_s.nextHsync;
        const int64_t fs = m_vdg.fsyncDue();
        if (fs >= 0 && fs < next) next = fs;
        int64_t target = (next + 3) / 4;
        if (m_s.irqOff >= 0) target = std::min(target, m_s.irqOff);
        const int64_t now = m_cpu.cycles();
        if (now < target) m_cpu.run(int(target - now));
        if (m_s.irqOff >= 0 && m_cpu.cycles() >= m_s.irqOff) { m_cpu.setIrq1(false); m_s.irqOff = -1; }
        const int64_t t = m_cpu.cycles() * 4;
        for (;;) {
            const int64_t h = m_s.nextHsync, f = m_vdg.fsyncDue();
            if (f >= 0 && f <= t && f < h) { m_vdg.fireFsync(); continue; }
            if (h <= t) { m_vdg.hsyncOn(h); m_s.nextHsync = h + 228; continue; }
            break;
        }
        if (m_vdg.frameReady()) { m_vdg.render(m_frame); break; }
    }
    audioTo(m_cpu.cycles());
}

void CtvBoyCore::audioTo(int64_t cycle)
{
    const double step = 44100.0 / CPU_CLOCK;
    while (m_audioLast < cycle) {
        while (m_s.decayAt >= 0 && m_audioLast >= m_s.decayAt) { m_s.gain /= 1.01; m_s.decayAt += 895; }     // every millisecond
        int64_t n = cycle - m_audioLast;
        if (m_s.decayAt >= 0) n = std::min(n, m_s.decayAt - m_audioLast);
        n = std::min(n, std::max<int64_t>(1, int64_t(std::ceil((1.0 - m_audioPhase) / step))));
        const double lvl = m_s.level ? m_s.gain : 0.0, ph = m_audioPhase + n * step;
        if (ph < 1.0) { m_audioAcc += lvl * n * step; m_audioPhase = ph; }
        else {
            const double v = m_audioAcc + lvl * (1.0 - m_audioPhase);
            m_dc += (v - m_dc) * 0.002;
            if (m_audio.size() < 44100) m_audio.push_back(int16_t(std::max(-32768.0, std::min(32767.0, (v - m_dc) * 12000.0))));
            m_audioPhase = ph - 1.0; m_audioAcc = lvl * m_audioPhase;
        }
        m_audioLast += n;
    }
}

size_t CtvBoyCore::readAudio(int16_t* out, size_t maxSamples)
{
    const size_t n = std::min(maxSamples, m_audio.size());
    std::memcpy(out, m_audio.data(), n * 2);
    m_audio.erase(m_audio.begin(), m_audio.begin() + long(n));
    return n;
}

bool CtvBoyCore::saveState(std::vector<uint8_t>& out)
{
    out.clear();
    auto put = [&](const void* p, size_t n) { out.insert(out.end(), (const uint8_t*)p, (const uint8_t*)p + n); };
    const uint32_t magic = 0x31565443;   // 'CTV1'
    put(&magic, 4); put(&m_crc, 4); put(&m_s, sizeof(m_s)); put(m_cpu.state(), sizeof(M6801::State)); put(&m_vdg.s, sizeof(m_vdg.s)); put(m_cpu.u4(), sizeof(M6801::U4));
    return true;
}

bool CtvBoyCore::loadState(const std::vector<uint8_t>& in)
{
    if (in.size() != 8 + sizeof(m_s) + sizeof(M6801::State) + sizeof(m_vdg.s) + sizeof(M6801::U4)) return false;
    uint32_t h[2]; std::memcpy(h, in.data(), 8);
    if (h[0] != 0x31565443 || h[1] != m_crc) return false;     // another cartridge's state
    const uint8_t* p = in.data() + 8;
    std::memcpy(&m_s, p, sizeof(m_s)); p += sizeof(m_s);
    std::memcpy(m_cpu.state(), p, sizeof(M6801::State)); p += sizeof(M6801::State);
    std::memcpy(&m_vdg.s, p, sizeof(m_vdg.s)); p += sizeof(m_vdg.s);
    std::memcpy(m_cpu.u4(), p, sizeof(M6801::U4));
    m_audioLast = m_cpu.cycles();
    return true;
}
