// PocketPlug - COP400 handhelds (port of MAME's handheld/hh_cop400.cpp). See hh_cop400.h.
// SPDX-License-Identifier: BSD-3-Clause

#include "hh_cop400.h"
#include <cstring>

HhCop400Core::HhCop400Core(const std::string& game) : m_stein(game == "ctstein"), m_calc(game == "dimension"), m_rom(game == "dimension" ? 0x800 : 0x400, 0), m_cpu(this, m_rom.data(), game == "dimension") {}

bool HhCop400Core::load(const std::vector<RomFile>& roms, std::string& error)
{
    const RomFile* rom = nullptr;
    const char* name = m_calc ? "nmc27c16q" : m_stein ? "cop421-nez_n" : "cop420-jwe_n";
    for (auto& r : roms) if (r.name == name && r.data.size() == m_rom.size()) rom = &r;
    if (!rom) { error = std::string("Missing ") + name; return false; }
    std::memcpy(m_rom.data(), rom->data.data(), m_rom.size());
    if (!loadScreen(roms, "", m_calc ? 8 : 1, m_calc ? 8 : m_stein ? 4 : 1, error)) return false;
    if (m_calc) setClock(1500000.0 / 32);
    else setClock((m_stein ? 850000.0 : 800000.0) / 4);   // RC oscillators, CKI divided by 4 (MAME's guesses)
    reset();
    return true;
}

void HhCop400Core::reset()
{
    m_inpMux = 0;
    m_digits = m_segs = 0;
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

uint8_t HhCop400Core::steinRows() const
{
    // L4-L7, active low, rows picked by a low G line: G0 the game switch, G1 start / best score, G2 the buttons
    uint8_t v = 0xf;
    if (!(m_inpMux & 1)) v &= uint8_t(~(1 << (m_opt[0] & 3)));
    if (!(m_inpMux & 2)) v &= uint8_t(~(in(8) | in(9) << 1));
    if (!(m_inpMux & 4)) v &= uint8_t(~(in(4) | in(7) << 1 | in(6) << 2 | in(5) << 3));
    return uint8_t(v << 4 | 0xf);
}

uint8_t HhCop400Core::calcRows() const
{
    uint8_t v = 0xf;
    for (int row = 0; row < 6; row++) if (!(m_digits >> row & 1)) v &= uint8_t(~(m_in >> (row * 4) & 0xf));
    return v;
}

void HhCop400Core::calcOut()
{
    uint8_t seg = 0;
    for (int i = 0; i < 8; i++) seg |= uint8_t((m_segs >> (7 - i) & 1) << i);
    m_disp.matrix(now(), uint8_t(~m_digits), seg);
}

bool HhCop400Core::saveState(std::vector<uint8_t>& out)
{
    out.clear();
    uint32_t magic = 0x30345043;   // 'CP40'
    auto put = [&](const void* p, size_t n) { const uint8_t* b = (const uint8_t*)p; out.insert(out.end(), b, b + n); };
    put(&magic, 4); put(&m_cycles, 8); put(&m_inpMux, 1); put(&m_cpu.st, cpuSize());
    if (m_stein) { put(&m_disp, sizeof(m_disp)); put(&m_spk, sizeof(m_spk)); }
    if (m_calc) { put(&m_digits, 1); put(&m_segs, 1); put(&m_carry, sizeof(m_carry)); put(&m_disp, sizeof(m_disp)); }
    return true;
}

bool HhCop400Core::loadState(const std::vector<uint8_t>& in)
{
    if (in.size() != 4 + 8 + 1 + cpuSize() + (m_stein ? sizeof(m_disp) + sizeof(m_spk) : m_calc ? 2 + sizeof(m_carry) + sizeof(m_disp) : 0)) return false;
    uint32_t magic; std::memcpy(&magic, in.data(), 4);
    if (magic != 0x30345043) return false;
    std::memcpy(&m_cycles, in.data() + 4, 8);
    m_inpMux = in[12];
    std::memcpy(&m_cpu.st, in.data() + 13, cpuSize());
    if (m_stein) { const uint8_t* p = in.data() + 13 + cpuSize(); std::memcpy(&m_disp, p, sizeof(m_disp)); std::memcpy(&m_spk, p + sizeof(m_disp), sizeof(m_spk)); }
    if (m_calc) { m_digits = in[13 + cpuSize()]; m_segs = in[14 + cpuSize()]; const uint8_t* p = in.data() + 15 + cpuSize(); std::memcpy(&m_carry, p, sizeof(m_carry)); std::memcpy(&m_disp, p + sizeof(m_carry), sizeof(m_disp)); }
    m_spkPos = double(m_cycles); m_audio.clear();
    return true;
}
