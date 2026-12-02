// PocketPlug - Mattel Brain Baffler. See brainbaf.h.
// SPDX-License-Identifier: GPL-2.0-or-later

#include "brainbaf.h"
#include <algorithm>
#include <cstring>

namespace {
constexpr double CPU_HZ = 440000.0 / 4.0;    // 4 clocks per cycle
constexpr int RATE = 44100;
}

BrainBafflerCore::BrainBafflerCore() : m_cpu(this)
{
    std::memset(m_out, 0, sizeof(m_out));
}

bool BrainBafflerCore::load(const std::vector<RomFile>& roms, std::string& error)
{
    bool rom = false, pla = false;
    for (auto& r : roms) {
        if (r.name == "mm95_b9000-12" && r.data.size() == 0x800) { m_cpu.setRom(r.data.data(), r.data.size()); rom = true; }
        if (r.name == "mm78la_brainbaf_output.pla") pla = m_cpu.setPla(std::string(r.data.begin(), r.data.end()));
    }
    if (!rom || !pla) { error = "Missing mm95_b9000-12 or mm78la_brainbaf_output.pla"; return false; }
    reset();
    return true;
}

void BrainBafflerCore::reset()
{
    m_cpu.reset();
}

void BrainBafflerCore::keyEvent(int code, bool down)
{
    if (code < 0 || code >= 40) return;
    uint8_t b = uint8_t(1 << (code & 3));
    if (down) m_keys[code >> 2] |= b; else m_keys[code >> 2] &= ~b;
}

uint8_t BrainBafflerCore::readP()
{
    // PI5-PI8: the keyboard rows selected by DIO0-9
    uint8_t v = 0;
    for (int i = 0; i < 10; i++) if (m_inpMux >> i & 1) v |= m_keys[i];
    return uint8_t(v << 4);
}

void BrainBafflerCore::runFrame()
{
    static const int sw[14] = { 0, 1, 2, 7, 8, 9, 10, 3, 4, 11, 12, 13, 5, 6 };   // segment s <- R pin sw[s]
    std::memcpy(m_acc[1], m_acc[0], sizeof(m_acc[0]));
    std::memset(m_acc[0], 0, sizeof(m_acc[0]));
    m_total[1] = m_total[0]; m_total[0] = 0;
    for (int i = 0; i < RATE / 60; i++) {
        double want = CPU_HZ / RATE + m_carry;
        int n = int(want);
        int ran = n > 0 ? m_cpu.run(n) : 0;
        m_carry = want - ran;
        // what the LEDs show during this sample
        uint16_t seg = 0;
        for (int s = 0; s < 14; s++) if (m_r >> sw[s] & 1) seg |= uint16_t(1 << s);
        for (int d = 0; d < 8; d++) if (m_inpMux >> d & 1)
            for (int s = 0; s < 14; s++) if (seg >> s & 1) m_acc[0][d][s] += uint64_t(std::max(ran, 1));
        m_total[0] += uint64_t(std::max(ran, 1));
        static const int lv[4] = { 0, 1, -1, 0 };
        m_audio.push_back(int16_t(lv[m_spk] * 5000));
    }
    uint64_t total = m_total[0] + m_total[1];
    for (int d = 0; d < 8; d++) {
        int src = 7 - d;    // MAME's digit7 is the leftmost
        for (int s = 0; s < 16; s++) {
            uint64_t on = s < 14 ? m_acc[0][src][s] + m_acc[1][src][s] : 0;
            uint64_t v = total ? on * 255 * 8 / total : 0;
            m_out[d * 16 + s] = uint32_t(std::min<uint64_t>(255, v));
        }
    }
}

size_t BrainBafflerCore::readAudio(int16_t* out, size_t maxSamples)
{
    size_t n = std::min(maxSamples, m_audio.size());
    std::copy(m_audio.begin(), m_audio.begin() + n, out);
    m_audio.erase(m_audio.begin(), m_audio.begin() + n);
    return n;
}

bool BrainBafflerCore::saveState(std::vector<uint8_t>& out)
{
    out.clear();
    uint32_t magic = 0x46414242;   // 'BBAF'
    auto put = [&](const void* p, size_t n) { const uint8_t* b = (const uint8_t*)p; out.insert(out.end(), b, b + n); };
    put(&magic, 4); put(&m_cpu.s, sizeof(m_cpu.s)); put(&m_inpMux, 2); put(&m_r, 2); put(&m_spk, 1);
    return true;
}

bool BrainBafflerCore::loadState(const std::vector<uint8_t>& in)
{
    if (in.size() != 4 + sizeof(m_cpu.s) + 5) return false;
    uint32_t magic; std::memcpy(&magic, in.data(), 4);
    if (magic != 0x46414242) return false;
    const uint8_t* p = in.data() + 4;
    std::memcpy(&m_cpu.s, p, sizeof(m_cpu.s)); p += sizeof(m_cpu.s);
    std::memcpy(&m_inpMux, p, 2); std::memcpy(&m_r, p + 2, 2); m_spk = p[4];
    return true;
}
