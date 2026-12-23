// PocketPlug - MN1400 handhelds (port of MAME's handheld/hh_mn1400.cpp). See hh_mn1400.h.
// SPDX-License-Identifier: BSD-3-Clause

#include "hh_mn1400.h"
#include <cstring>

bool HhMn1400Core::load(const std::vector<RomFile>& roms, std::string& error)
{
    const RomFile* rom = nullptr; const RomFile* pla = nullptr;
    for (auto& r : roms) {
        if (r.name == "mn1400ml") rom = &r;
        if (r.name == "mn1400_common1_output.pla") pla = &r;
    }
    if (!rom) { error = "Missing mn1400ml"; return false; }
    if (!pla) { error = "Missing mn1400_common1_output.pla"; return false; }
    if (!m_cpu.setRom(rom->data, std::string(pla->data.begin(), pla->data.end()))) { error = "The ROM files aren't the right size"; return false; }
    if (!loadScreen(roms, "", 1, 10, error)) return false;
    m_disp.setLevel(0.25f);
    setClock(290000.0 / 3);          // 290 kHz RC oscillator (approximate), 3 clocks per cycle
    reset();
    return true;
}

void HhMn1400Core::reset() { m_cpu.reset(); }

bool HhMn1400Core::saveState(std::vector<uint8_t>& out)
{
    out.clear();
    uint32_t magic = 0x34314e4d;   // 'MN14'
    auto put = [&](const void* p, size_t n) { const uint8_t* b = (const uint8_t*)p; out.insert(out.end(), b, b + n); };
    put(&magic, 4); put(&m_cpu.s, sizeof(m_cpu.s)); put(&m_out, sizeof(m_out)); put(&m_disp, sizeof(m_disp)); put(&m_spk, sizeof(m_spk));
    return true;
}

bool HhMn1400Core::loadState(const std::vector<uint8_t>& in)
{
    if (in.size() != 4 + sizeof(m_cpu.s) + sizeof(m_out) + sizeof(m_disp) + sizeof(m_spk)) return false;
    uint32_t magic; std::memcpy(&magic, in.data(), 4);
    if (magic != 0x34314e4d) return false;
    const uint8_t* p = in.data() + 4;
    std::memcpy(&m_cpu.s, p, sizeof(m_cpu.s)); p += sizeof(m_cpu.s);
    std::memcpy(&m_out, p, sizeof(m_out)); p += sizeof(m_out);
    std::memcpy(&m_disp, p, sizeof(m_disp)); p += sizeof(m_disp);
    std::memcpy(&m_spk, p, sizeof(m_spk));
    m_spkPos = double(now());
    m_audio.clear();
    return true;
}
