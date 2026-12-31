// PocketPlug - Sega Genesis / Mega Drive (see genesis.h)
// SPDX-License-Identifier: GPL-3.0-or-later

#include "genesis.h"
#include <cstring>

extern "C" const PpRetro* pp_blastem_api(void);

GenesisCore::GenesisCore() : RetroHost(pp_blastem_api(), 640, 576)
{
    set("blastem_system_type", "gen");
    set("blastem_io_1", "gamepad6.1"); set("blastem_io_2", "gamepad6.2");
}

bool GenesisCore::load(const std::vector<RomFile>& roms, std::string& error)
{
    if (roms.empty()) { error = "Choose a game: the console does nothing without a cartridge"; return false; }
    m_cart = roms.back().data; m_path = roms.back().path;
    // a copier's header, with the ROM interleaved after it
    if (m_cart.size() > 0x4200 && m_cart.size() % 0x4000 == 512 && m_cart[8] == 0xaa && m_cart[9] == 0xbb) {
        std::vector<uint8_t> out(m_cart.size() - 512);
        for (size_t b = 0; b + 0x4000 <= out.size(); b += 0x4000)
            for (size_t i = 0; i < 0x2000; i++) { out[b + i * 2 + 1] = m_cart[512 + b + i]; out[b + i * 2] = m_cart[512 + b + 0x2000 + i]; }
        m_cart = out;
    }
    if (m_cart.size() < 0x200) { error = "Not a Genesis cartridge"; return false; }
    if (std::memcmp(&m_cart[0x100], "SEGA 32X", 8) == 0) { error = "This game is for the 32X, which isn't emulated"; return false; }
    // (its name's ending tells BlastEm the system)
    return start(m_path + ".md", &m_cart, error);
}

int16_t GenesisCore::input(unsigned port, unsigned, unsigned, unsigned id)
{
    // libretro's button for each of ours, as BlastEm's frontend reads them
    static const int8_t bit[16] = { 4, 7, 11, 10, 0, 1, 2, 3, 5, 8, 9, 6, -1, -1, -1, -1 };
    return port < 2 && id < 16 && bit[id] >= 0 ? m_in >> (port * 16 + unsigned(bit[id])) & 1 : 0;
}

void GenesisCore::setOption(int id, int value)
{
    if (id == 0) {
        static const char* r[4] = { "U", "U", "J", "E" };
        set("blastem_region", r[value & 3]); set("blastem_force_region", value ? "on" : "off");
        if (m_running) { std::string e; size_t n; std::vector<uint8_t> keep; if (auto* p = static_cast<uint8_t*>(mem(0, n))) keep.assign(p, p + n); stop(); start(m_path + ".md", &m_cart, e); if (auto* p = mem(0, n)) if (keep.size() == n) std::memcpy(p, keep.data(), n); }
    }
    if (id == 1) { set("blastem_io_1", value ? "gamepad3.1" : "gamepad6.1"); set("blastem_io_2", value ? "gamepad3.2" : "gamepad6.2"); }
}

// RetroAchievements' map: the 64 KB, then the cartridge's memory
void GenesisCore::memory(std::vector<MemRegion>& out)
{
    size_t n;
    if (auto* p = static_cast<const uint8_t*>(mem(2, n))) out.push_back({ "ram", p, n });
    if (auto* p = static_cast<const uint8_t*>(mem(0, n))) out.push_back({ "cart", p, n });
}
