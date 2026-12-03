// PocketPlug - Busicom 141-PF printing calculator
// SPDX-License-Identifier: GPL-2.0-or-later
//
// Written after MAME's skeleton/busicom.cpp and busicom_v.cpp (Miodrag Milanovic). See busicom.h.

#include "busicom.h"
#include <algorithm>
#include <cstring>

#include "busicom_font.inc"

namespace {
constexpr int CPU_CYCLES_PER_SEC = 750000 / 8;          // instruction cycles
constexpr int DRUM_HALF_PERIOD = CPU_CYCLES_PER_SEC * 28 / 1000;   // the TEST line toggles every 28 ms
const char* kRoms[5] = { "busicom.l01", "busicom.l02", "busicom.l05", "busicom.l07", "busicom.l11" };
const uint8_t kGrey[8] = { 0xff, 0xdb, 0xb7, 0x92, 0x6e, 0x49, 0x25, 0x00 };
const uint8_t kRed[7] = { 0xb0, 0xb5, 0xc0, 0xc5, 0xd0, 0xd5, 0xdf };
}

BusicomCore::BusicomCore() : m_cpu(this)
{
    std::memset(m_rom, 0xff, sizeof(m_rom));
    std::memset(&m_s, 0, sizeof(m_s));
    m_frame.assign(680 * 524, 0xffffffffu);
}

bool BusicomCore::load(const std::vector<RomFile>& roms, std::string& error)
{
    for (int i = 0; i < 5; i++) {
        bool got = false;
        for (auto& r : roms) if (r.name == kRoms[i] && r.data.size() == 0x100) { std::memcpy(&m_rom[i * 0x100], r.data.data(), 0x100); got = true; }
        if (!got) { error = std::string("Missing ") + kRoms[i]; return false; }
    }
    std::memset(m_cpu.ram, 0, sizeof(m_cpu.ram));
    std::memset(m_cpu.status, 0, sizeof(m_cpu.status));
    reset();
    return true;
}

void BusicomCore::reset()
{
    uint8_t dp = m_s.keys[8], rnd = m_s.keys[9];
    std::memset(&m_s, 0, sizeof(m_s));
    m_s.keys[8] = dp; m_s.keys[9] = rnd;
    m_s.timerCycles = DRUM_HALF_PERIOD;
    m_cpu.reset();
    render();
}

void BusicomCore::keyEvent(int code, bool down)
{
    if (code == 40) { m_s.paperKey = down ? 1 : 0; return; }
    if (code < 0 || code >= 32) return;
    uint8_t& l = m_s.keys[code >> 2];
    if (down) l |= uint8_t(1 << (code & 3)); else l &= uint8_t(~(1 << (code & 3)));
}

void BusicomCore::setOption(int id, int value)
{
    // the decimal point and rounding switches are keyboard columns 8 and 9
    if (id == 0) m_s.keys[8] = uint8_t(value & 0x0f);
    if (id == 1) m_s.keys[9] = uint8_t(value & 0x0f);
}

uint8_t BusicomCore::romPortRead(uint16_t addr)
{
    switch ((addr >> 4) & 0x0f) {
    case 1: {
        // the keyboard column picked by the first 0 among the shifter's ten outputs
        int col = 0;
        for (int i = 0; i < 10; i++) if (!(m_s.kbdShifter >> i & 1)) { col = i; break; }
        return m_s.keys[col] & 0x0f;
    }
    case 2:
        // the drum's index sector, and the paper feed key
        return uint8_t((m_s.drum == 0 ? 1 : 0) | (m_s.paperKey ? 8 : 0));
    default:
        return 0x0f;
    }
}

void BusicomCore::romPortWrite(uint16_t addr, uint8_t v)
{
    if (((addr >> 4) & 0x0f) != 0) return;
    // ROM 0: the two 4003 shift registers, clocked by bits 0 (keyboard) and 2 (printer), data on bit 1
    if (v & 1) m_s.kbdShifter = (m_s.kbdShifter << 1) | (v >> 1 & 1);
    if (v & 4) m_s.prnShifter = (m_s.prnShifter << 1) | (v >> 1 & 1);
}

void BusicomCore::ramPortWrite(uint8_t addr, uint8_t v)
{
    if (addr == 0) {
        // the printer: bit 0 red ribbon, bit 1 fire the hammers, bit 3 advance the paper
        if (v & 1) m_s.lineRed[10] = 1;
        if (v & 2) {
            for (int i = 3; i < 18; i++) if (m_s.prnShifter >> i & 1) m_s.line[10][i - 3] = uint8_t(m_s.drum + 1);
            if (m_s.prnShifter & 1) m_s.line[10][15] = uint8_t(m_s.drum + 13 + 1);
            if (m_s.prnShifter & 2) m_s.line[10][16] = uint8_t(m_s.drum + 26 + 1);
            m_s.hammer = 2;
        }
        if (v & 8) {
            for (int j = 0; j < 10; j++) { std::memcpy(m_s.line[j], m_s.line[j + 1], 17); m_s.lineRed[j] = m_s.lineRed[j + 1]; }
            std::memset(m_s.line[10], 0, 17);
            m_s.lineRed[10] = 0;
        }
    } else if (addr == 1) {
        m_s.lamps = v & 7;   // memory, overflow, minus
    }
}

void BusicomCore::runFrame()
{
    int budget = CPU_CYCLES_PER_SEC / 50;
    while (budget > 0) {
        int n = m_cpu.step();
        budget -= n;
        m_s.timerCycles -= n;
        if (m_s.timerCycles <= 0) {
            m_s.timerCycles += DRUM_HALF_PERIOD;
            m_s.timer ^= 1;
            if (m_s.timer) { m_s.drum++; if (m_s.drum == 13) m_s.drum = 0; }
        }
    }
    render();
    // a click for each hammer strike
    m_samplesDue += 44100.0 / 50.0;
    int ns = int(m_samplesDue); m_samplesDue -= ns;
    for (int i = 0; i < ns; i++) m_audio.push_back(m_s.hammer > 0 && i < 220 ? int16_t((i & 8) ? 3000 : -3000) : 0);
    if (m_s.hammer > 0) m_s.hammer--;
    if (m_audio.size() > 44100) m_audio.erase(m_audio.begin(), m_audio.end() - 4410);
}

void BusicomCore::render()
{
    for (int y = 0; y < 11; y++) {
        bool red = m_s.lineRed[y] != 0;
        for (int x = 0; x < 17; x++) {
            int chr = m_s.line[y][x];
            if (chr >= kBusicomFontChars) chr = 0;
            for (int j = 0; j < 44; j++) {
                uint32_t* row = &m_frame[size_t(y * 44 + j) * 680 + size_t(x * 40)];
                for (int b = 0; b < 40; b++) {
                    int v = 0;
                    if (b < 34) {
                        size_t i = size_t(44 * 34) * size_t(chr) + size_t(j * 34 + b);
                        v = (kBusicomFont[i >> 1] >> ((i & 1) * 4)) & 0x0f;
                    }
                    uint32_t c;
                    if (red && v) c = 0xff000000u | uint32_t(kRed[std::min(v, 7) - 1]) << 16;
                    else { uint8_t g = kGrey[v & 7]; c = 0xff000000u | uint32_t(g) << 16 | uint32_t(g) << 8 | g; }
                    row[b] = c;
                }
            }
        }
    }
    // the lamp strip: memory (green), overflow (red), minus (red)
    for (int y = 484; y < 524; y++) for (int x = 0; x < 680; x++) m_frame[size_t(y) * 680 + x] = 0xff202020u;
    static const uint32_t on[3] = { 0xff40e040u, 0xffff3020u, 0xffff3020u };
    for (int k = 0; k < 3; k++) {
        int cx = 140 + k * 200, cy = 504;
        uint32_t c = (m_s.lamps >> k & 1) ? on[k] : 0xff404040u;
        for (int y = -10; y <= 10; y++) for (int x = -10; x <= 10; x++) if (x * x + y * y <= 100) m_frame[size_t(cy + y) * 680 + size_t(cx + x)] = c;
    }
}

size_t BusicomCore::readAudio(int16_t* out, size_t maxSamples)
{
    size_t n = std::min(maxSamples, m_audio.size());
    std::memcpy(out, m_audio.data(), n * sizeof(int16_t));
    m_audio.erase(m_audio.begin(), m_audio.begin() + long(n));
    return n;
}

bool BusicomCore::saveState(std::vector<uint8_t>& out)
{
    out.clear();
    uint32_t magic = 0x31344642;   // 'BF41'
    auto put = [&](const void* p, size_t n) { const uint8_t* b = (const uint8_t*)p; out.insert(out.end(), b, b + n); };
    put(&magic, 4);
    put(&m_s, sizeof(m_s));
    put(&m_cpu.a, 1); put(&m_cpu.c, 1); put(m_cpu.r, sizeof(m_cpu.r)); put(m_cpu.stack, sizeof(m_cpu.stack));
    put(&m_cpu.sp, 1); put(&m_cpu.src, 1); put(&m_cpu.bank, 1);
    put(m_cpu.ram, sizeof(m_cpu.ram)); put(m_cpu.status, sizeof(m_cpu.status));
    return true;
}

bool BusicomCore::loadState(const std::vector<uint8_t>& in)
{
    size_t need = 4 + sizeof(m_s) + 2 + sizeof(m_cpu.r) + sizeof(m_cpu.stack) + 3 + sizeof(m_cpu.ram) + sizeof(m_cpu.status);
    if (in.size() != need) return false;
    uint32_t magic; std::memcpy(&magic, in.data(), 4);
    if (magic != 0x31344642) return false;
    const uint8_t* p = in.data() + 4;
    auto get = [&](void* d, size_t n) { std::memcpy(d, p, n); p += n; };
    get(&m_s, sizeof(m_s));
    get(&m_cpu.a, 1); get(&m_cpu.c, 1); get(m_cpu.r, sizeof(m_cpu.r)); get(m_cpu.stack, sizeof(m_cpu.stack));
    get(&m_cpu.sp, 1); get(&m_cpu.src, 1); get(&m_cpu.bank, 1);
    get(m_cpu.ram, sizeof(m_cpu.ram)); get(m_cpu.status, sizeof(m_cpu.status));
    render();
    return true;
}
