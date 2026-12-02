// PocketPlug - COP400 handhelds (port of MAME's handheld/hh_cop400.cpp). See hh_cop400.h.
// SPDX-License-Identifier: BSD-3-Clause

#include "hh_cop400.h"
#include <cstring>

HhCop400Core::HhCop400Core(const std::string&) : m_rom(0x400, 0), m_cpu(this, m_rom.data()) {}

bool HhCop400Core::load(const std::vector<RomFile>& roms, std::string& error)
{
    const RomFile* rom = nullptr;
    for (auto& r : roms) if (r.name == "cop420-jwe_n" && r.data.size() == 0x400) rom = &r;
    if (!rom) { error = "Missing cop420-jwe_n"; return false; }
    std::memcpy(m_rom.data(), rom->data.data(), 0x400);
    if (!loadScreen(roms, "", 1, 1, error)) return false;
    setClock(800000.0 / 4);          // RC oscillator about 800 kHz, CKI divided by 4 (MAME's guesses)
    reset();
    return true;
}

void HhCop400Core::reset()
{
    m_inpMux = 0;
    m_cpu.reset();
}

int HhCop400Core::runCpu(int n)
{
    for (int i = 0; i < n; i++) { m_cpu.step(); m_cycles++; }
    return n;
}

uint16_t HhCop400Core::rows() const
{
    // MAME's IN.0-IN.3, D0-D3 (active low on the D line): D0 P1 CLE + letters, D1 P1 CM + numbers + fire,
    // D2 / D3 the same for P2
    uint16_t v = 0;
    int base = m_opt[1] ? 2 : 0;
    for (int row = 0; row < 4; row++) {
        if (m_inpMux >> row & 1) continue;          // selected when low
        if ((row & 2) != base) continue;
        uint16_t bits = 0;
        if (!(row & 1)) {
            bits = uint16_t(in(21));
            for (int i = 0; i < 10; i++) bits |= uint16_t(in(10 + i) << (i + 1));
        } else {
            bits = uint16_t(in(22));
            for (int i = 0; i < 10; i++) bits |= uint16_t(in(i) << (i + 1));
            bits |= uint16_t(in(20) << 11);
        }
        v |= bits;
    }
    return uint16_t(~v & 0xfff);
}

bool HhCop400Core::saveState(std::vector<uint8_t>& out)
{
    out.clear();
    uint32_t magic = 0x30345043;   // 'CP40'
    auto put = [&](const void* p, size_t n) { const uint8_t* b = (const uint8_t*)p; out.insert(out.end(), b, b + n); };
    put(&magic, 4); put(&m_cycles, 8); put(&m_inpMux, 1); put(&m_cpu.st, sizeof(m_cpu.st));
    return true;
}

bool HhCop400Core::loadState(const std::vector<uint8_t>& in)
{
    if (in.size() != 4 + 8 + 1 + sizeof(m_cpu.st)) return false;
    uint32_t magic; std::memcpy(&magic, in.data(), 4);
    if (magic != 0x30345043) return false;
    std::memcpy(&m_cycles, in.data() + 4, 8);
    m_inpMux = in[12];
    std::memcpy(&m_cpu.st, in.data() + 13, sizeof(m_cpu.st));
    m_spkPos = double(m_cycles); m_audio.clear();
    return true;
}
