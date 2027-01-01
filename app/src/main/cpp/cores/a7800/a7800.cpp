// PocketPlug - Atari 7800 (see a7800.h)
// SPDX-License-Identifier: GPL-3.0-or-later
#include "a7800.h"
#include "../../third_party/libretro_api/libretro_host.h"
#include "../../third_party/libretro_api/pp_retro.h"

extern "C" const PpRetro* pp_prosystem_api(void);

Atari7800Core::Atari7800Core() : RetroHost(pp_prosystem_api(), 320, 292)
{
    m_system = "/nonexistent";
    set("prosystem_color_depth", "24bit"); set("prosystem_low_pass_filter", "disabled"); set("prosystem_gamepad_dual_stick_hack", "disabled");
}

bool Atari7800Core::load(const std::vector<RomFile>& roms, std::string& error)
{
    if (roms.empty() || roms.back().data.empty()) { error = "Choose a game: the console does nothing without a cartridge"; return false; }
    m_cart = roms.back().data;
    if (m_cart.size() <= 0x2000) { error = "This looks like an Atari 2600 game: play it on the Atari 2600"; return false; }
    if (!start(roms.back().path, &m_cart, error)) return false;
    error.clear();
    return true;
}

int16_t Atari7800Core::input(unsigned port, unsigned device, unsigned, unsigned id)
{
    if ((device & RETRO_DEVICE_MASK) != RETRO_DEVICE_JOYPAD || port > 1) return 0;
    if (port == 0) switch (id) {
        case RETRO_DEVICE_ID_JOYPAD_SELECT: return m_pad >> 16 & 1;
        case RETRO_DEVICE_ID_JOYPAD_X: return m_pad >> 17 & 1;
        case RETRO_DEVICE_ID_JOYPAD_START: return m_pad >> 18 & 1;
        case RETRO_DEVICE_ID_JOYPAD_L: return !m_diff[0];       // (closed = B, the easy side)
        case RETRO_DEVICE_ID_JOYPAD_R: return !m_diff[1];
    }
    const uint32_t p = m_pad >> (port * 8);
    switch (id) {
    case RETRO_DEVICE_ID_JOYPAD_UP: return p & 1;
    case RETRO_DEVICE_ID_JOYPAD_DOWN: return p >> 1 & 1;
    case RETRO_DEVICE_ID_JOYPAD_LEFT: return p >> 2 & 1;
    case RETRO_DEVICE_ID_JOYPAD_RIGHT: return p >> 3 & 1;
    case RETRO_DEVICE_ID_JOYPAD_B: return p >> 4 & 1;
    case RETRO_DEVICE_ID_JOYPAD_A: return p >> 5 & 1;
    }
    return 0;
}

// RetroAchievements reads the processor's whole 64 KB
void Atari7800Core::memory(std::vector<MemRegion>& out)
{
    size_t n; void* p = mem(RETRO_MEMORY_SYSTEM_RAM, n);
    if (p) out.push_back({ "ram", static_cast<const uint8_t*>(p), n });
}
