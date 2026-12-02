// PocketPlug - Holtek HT11xx LCD handhelds (port of MAME's handheld/hh_ht11xx.cpp). See hh_ht11xx.h.
// SPDX-License-Identifier: BSD-3-Clause

#include "hh_ht11xx.h"
#include <cstring>

HhHt11xxCore::HhHt11xxCore(const std::string& game) : m_game(game), m_cpu(this, true) {}

bool HhHt11xxCore::load(const std::vector<RomFile>& roms, std::string& error)
{
    const RomFile* rom = nullptr; const RomFile* mel = nullptr;
    for (auto& r : roms) {
        if (r.name == "brke23p2.bin" && r.data.size() == 0x1000) rom = &r;
        if (r.name == "e23plusmarkii96in1.srom") mel = &r;
    }
    if (!rom) { error = "Missing brke23p2.bin"; return false; }
    if (!loadScreen(roms, "brke23p2.svg", 1, 1, error)) return false;
    m_rom = rom->data;
    if (mel) m_melody = mel->data;
    m_cpu.setRom(m_rom.data());
    if (!m_melody.empty()) m_cpu.setMelody(m_melody.data(), m_melody.size());
    m_segKey.assign(8 * 40, -1);
    for (int c = 0; c < 8; c++)
        for (int s = 0; s < 40; s++) m_segKey[size_t(c * 40 + s)] = int16_t(m_svg.key(std::to_string(c) + "." + std::to_string(s)));
    setClock(1000000.0 / 8);       // MAME's guess: 1 MHz / 8, one machine cycle per clock
    reset();
    return true;
}

void HhHt11xxCore::reset()
{
    std::memset(m_cpu.m_ram, 0, sizeof(m_cpu.m_ram));
    m_cpu.reset();
    m_cpu.wakeLine(0);
}

int HhHt11xxCore::runCpu(int n)
{
    int done = 0;
    while (done < n) { int c = m_cpu.step(); m_cycles += uint64_t(c); done += c; }
    return done;
}

uint8_t HhHt11xxCore::htPort(int which)
{
    // active low
    if (which == 1) return uint8_t(~(in(5) | in(6) << 1 | in(7) << 2) & 0xf);
    if (which == 2) return uint8_t(~((in(0) | in(4)) | in(1) << 1 | in(3) << 2 | in(2) << 3) & 0xf);
    return 0xf;
}

void HhHt11xxCore::inputsChanged()
{
    m_cpu.wakeLine(in(7) ? 1 : 0);     // On / Off: wake-up on the press
}

void HhHt11xxCore::runFrame()
{
    if (m_opt[7]) { runFrameCommon(); return; }
    m_carry += m_hz / 60.0;
    int n = int(m_carry);
    m_carry -= n;
    runCpu(n);
    audioTo(double(now()));
    std::fill(m_levels.begin(), m_levels.end(), 0);
    for (int c = 0; c < 8; c++)
        for (int s = 0; s < 40; s++) {
            int k = m_segKey[size_t(c * 40 + s)];
            if (k >= 0 && m_cpu.seg(c, s)) m_levels[size_t(k)] = 255;
        }
    m_svg.render(m_levels.data(), m_fb.data());
    if (m_audio.size() > 44100) m_audio.erase(m_audio.begin(), m_audio.end() - 4410);
}

bool HhHt11xxCore::saveState(std::vector<uint8_t>& out)
{
    out.clear();
    uint32_t magic = 0x31315448;   // 'HT11'
    out.insert(out.end(), (uint8_t*)&magic, (uint8_t*)&magic + 4);
    out.insert(out.end(), (uint8_t*)&m_cycles, (uint8_t*)&m_cycles + 8);
    m_cpu.saveTo(out);
    return true;
}

bool HhHt11xxCore::loadState(const std::vector<uint8_t>& in)
{
    if (in.size() < 12) return false;
    uint32_t magic; std::memcpy(&magic, in.data(), 4);
    if (magic != 0x31315448) return false;
    std::memcpy(&m_cycles, in.data() + 4, 8);
    const uint8_t* p = in.data() + 12;
    if (!m_cpu.loadFrom(p, in.data() + in.size())) return false;
    m_spkPos = double(m_cycles); m_audio.clear();
    return true;
}
