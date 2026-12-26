// PocketPlug - Kmart's two 1979 LED sports handhelds. See hh_kmart.h.
// SPDX-License-Identifier: BSD-3-Clause

#include "hh_kmart.h"
#include <cstring>

namespace {
const RomFile* find(const std::vector<RomFile>& roms, const char* name, size_t size)
{
    for (auto& r : roms) if (r.name == name && (!size || r.data.size() == size)) return &r;
    return nullptr;
}
struct Out {
    std::vector<uint8_t>& o;
    template <class T> void put(const T& v) { const uint8_t* b = reinterpret_cast<const uint8_t*>(&v); o.insert(o.end(), b, b + sizeof(T)); }
};
struct In {
    const std::vector<uint8_t>& i; size_t p = 0;
    template <class T> void get(T& v) { std::memcpy(&v, i.data() + p, sizeof(T)); p += sizeof(T); }
};
}

// ---- Dunk 'n Sunk ----

bool HhMm76Core::load(const std::vector<RomFile>& roms, std::string& error)
{
    const RomFile* rom = find(roms, "ge-e_1v2280", 0x400);
    const RomFile* pla = find(roms, "mm76_dunksunk_output.pla", 0);
    if (!rom || !pla) { error = rom ? "Missing mm76_dunksunk_output.pla" : "Missing ge-e_1v2280"; return false; }
    std::memcpy(m_rom.data(), rom->data.data(), 0x400);
    if (!m_pla.parse(std::string(pla->data.begin(), pla->data.end()), 5, 8)) { error = "The output PLA could not be read"; return false; }
    if (!loadScreen(roms, "", 9, 7, error)) return false;
    m_disp.setLevel(0.015f);
    m_disp.setBrightLevel(0.2f);
    setClock(390000.0 / 4);        // MAME's guess for the 56K resistor oscillator
    reset();
    inputsChanged();
    return true;
}

void HhMm76Core::reset() { m_cpu.reset(); inputsChanged(); }

void HhMm76Core::inputsChanged()
{
    m_cpu.setInt(0, m_opt[0] > 0);
    m_cpu.setInt(1, m_opt[1] == 0);
    m_sw[0] = uint8_t(m_opt[0]); m_sw[1] = uint8_t(m_opt[1]);
}

uint8_t HhMm76Core::mmReadP()
{
    // PI2 the button, PI4 difficulty 2, PI5-PI8 right, left, down, up; active low
    uint8_t v = uint8_t(in(4) << 1 | (m_opt[0] == 1) << 3 | in(3) << 4 | in(2) << 5 | in(1) << 6 | in(0) << 7);
    return uint8_t(~v);
}

bool HhMm76Core::saveState(std::vector<uint8_t>& out)
{
    out.clear();
    Out o{out};
    o.put(uint32_t(0x36374d4d)); o.put(m_cycles); o.put(m_cpu.st); o.put(m_d); o.put(m_r); o.put(m_disp); o.put(m_spk); o.put(m_carry);
    return true;
}

bool HhMm76Core::loadState(const std::vector<uint8_t>& in)
{
    if (in.size() != 4 + 8 + sizeof(m_cpu.st) + 3 + sizeof(m_disp) + 16) return false;
    In i{in};
    uint32_t magic; i.get(magic);
    if (magic != 0x36374d4d) return false;
    i.get(m_cycles); i.get(m_cpu.st); i.get(m_d); i.get(m_r); i.get(m_disp); i.get(m_spk); i.get(m_carry);
    m_spkPos = double(m_cycles); m_audio.clear();
    return true;
}

// ---- Dr. Dunk ----

bool HhPic1655Core::load(const std::vector<RomFile>& roms, std::string& error)
{
    const RomFile* rom = find(roms, "pic_1655a-051", 0x400);
    if (!rom) { error = "Missing pic_1655a-051"; return false; }
    for (int i = 0; i < 0x200; i++) m_rom[size_t(i)] = uint16_t((rom->data[size_t(i) * 2] | rom->data[size_t(i) * 2 + 1] << 8) & 0xfff);
    if (!loadScreen(roms, "", 6, 7, error)) return false;
    m_disp.setBrightLevel(0.2f);
    setClock(800000.0 / 4);        // MAME's guess for the RC oscillator
    reset();
    return true;
}

uint8_t HhPic1655Core::picReadA()
{
    // A2 the skill switch (low = 2), A3 the keys of the rows picked by a low B line
    uint8_t v = uint8_t(3 | (m_opt[0] ? 0 : 4) | 8);
    for (int i = 0; i < 5; i++) if (!(m_b >> i & 1) && in(i)) v &= uint8_t(~8);
    return v;
}

bool HhPic1655Core::saveState(std::vector<uint8_t>& out)
{
    out.clear();
    Out o{out};
    o.put(uint32_t(0x35353631)); o.put(m_cycles); o.put(m_cpu.st); o.put(m_b); o.put(m_c); o.put(m_disp); o.put(m_spk); o.put(m_carry);
    return true;
}

bool HhPic1655Core::loadState(const std::vector<uint8_t>& in)
{
    if (in.size() != 4 + 8 + sizeof(m_cpu.st) + 2 + sizeof(m_disp) + 16) return false;
    In i{in};
    uint32_t magic; i.get(magic);
    if (magic != 0x35353631) return false;
    i.get(m_cycles); i.get(m_cpu.st); i.get(m_b); i.get(m_c); i.get(m_disp); i.get(m_spk); i.get(m_carry);
    m_spkPos = double(m_cycles); m_audio.clear();
    return true;
}
