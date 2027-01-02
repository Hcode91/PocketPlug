// PocketPlug - Atari Lynx (see atarilynx.h)
// SPDX-License-Identifier: GPL-3.0-or-later
#include "atarilynx.h"
#include "../../third_party/libretro_api/libretro_host.h"
#include "../../third_party/libretro_api/pp_retro.h"

extern "C" const PpRetro* pp_handy_api(void);
extern "C" void pp_handy_rom_api(const unsigned char* d);

AtariLynxCore::AtariLynxCore() : RetroHost(pp_handy_api(), 160, 160)
{
    m_system = "/nonexistent";
    set("handy_rot", "Auto"); set("handy_gfx_colors", "24bit"); set("handy_lcd_ghosting", "disabled"); set("handy_refresh_rate", "60");
}

bool AtariLynxCore::load(const std::vector<RomFile>& roms, std::string& error)
{
    const RomFile* game = nullptr; const RomFile* boot = nullptr;
    for (auto& r : roms) {
        // the good dump of the start program, then the other
        if (r.data.size() == 0x200) { if (!boot || r.name != "lynx.bin") boot = &r; }
        else if (!r.data.empty()) game = &r;
    }
    if (!game) { error = "Choose a game: the console does nothing without a cartridge"; return false; }
    pp_handy_rom_api(boot ? boot->data.data() : nullptr);
    m_cart = game->data;
    if (!start(game->path, &m_cart, error)) return false;
    error.clear();
    return true;
}

void AtariLynxCore::setOption(int id, int value)
{
    static const char* const R[5] = { "Auto", "None", "90", "180", "270" };
    if (id == 0 && value >= 0 && value < 5) set("handy_rot", R[value]);
    if (id == 1) set("handy_lcd_ghosting", value ? "2frames" : "disabled");
}

int16_t AtariLynxCore::input(unsigned port, unsigned device, unsigned, unsigned id)
{
    if ((device & RETRO_DEVICE_MASK) != RETRO_DEVICE_JOYPAD || port) return 0;
    auto bit = [&](unsigned i) -> int { switch (i) {
        case RETRO_DEVICE_ID_JOYPAD_UP: return m_pad & 1;
        case RETRO_DEVICE_ID_JOYPAD_DOWN: return m_pad >> 1 & 1;
        case RETRO_DEVICE_ID_JOYPAD_LEFT: return m_pad >> 2 & 1;
        case RETRO_DEVICE_ID_JOYPAD_RIGHT: return m_pad >> 3 & 1;
        case RETRO_DEVICE_ID_JOYPAD_A: return m_pad >> 4 & 1;
        case RETRO_DEVICE_ID_JOYPAD_B: return m_pad >> 5 & 1;
        case RETRO_DEVICE_ID_JOYPAD_L: return m_pad >> 6 & 1;
        case RETRO_DEVICE_ID_JOYPAD_R: return m_pad >> 7 & 1;
        case RETRO_DEVICE_ID_JOYPAD_START: return m_pad >> 8 & 1;
        } return 0; };
    if (id == RETRO_DEVICE_ID_JOYPAD_MASK) { int v = 0; for (unsigned i = 0; i < 16; i++) v |= bit(i) << i; return int16_t(v); }
    return int16_t(bit(id));
}

// RetroAchievements reads the whole 64 KB
void AtariLynxCore::memory(std::vector<MemRegion>& out)
{
    size_t n; void* p = mem(RETRO_MEMORY_SYSTEM_RAM, n);
    if (p) out.push_back({ "ram", static_cast<const uint8_t*>(p), n });
}
