// PocketPlug - Atari 2600 (see a2600.h)
// SPDX-License-Identifier: GPL-3.0-or-later
#include "a2600.h"
#include "../../third_party/libretro_api/libretro_host.h"
#include "../../third_party/libretro_api/pp_retro.h"
#include <algorithm>

extern "C" const PpRetro* pp_stella_api(void);
extern "C" int pp_stella_controllers_api(void);

Atari2600Core::Atari2600Core() : RetroHost(pp_stella_api(), 160, 320)
{
    set("stella2014_color_depth", "24bit"); set("stella2014_mix_frames", "disabled"); set("stella2014_low_pass_filter", "disabled"); set("stella2014_palette", "standard");
}

bool Atari2600Core::load(const std::vector<RomFile>& roms, std::string& error)
{
    if (roms.empty() || roms.back().data.empty()) { error = "Choose a game: the console does nothing without a cartridge"; return false; }
    m_cart = roms.back().data;
    if (m_cart.size() < 2048) m_cart.resize(2048, 0xff);
    error = "This cartridge's board isn't known";
    if (!start(roms.back().path, &m_cart, error)) return false;
    error.clear();
    m_kind = pp_stella_controllers_api();
    for (unsigned p = 0; p < 2; p++) m_api->set_controller_port_device(p, (m_kind >> (p * 2) & 3) == 1 ? RETRO_DEVICE_SUBCLASS(RETRO_DEVICE_ANALOG, 1) : RETRO_DEVICE_JOYPAD);
    return true;
}

int16_t Atari2600Core::input(unsigned port, unsigned device, unsigned index, unsigned id)
{
    if (port > 1) return 0;
    const int kind = m_kind >> (port * 2) & 3;
    if ((device & RETRO_DEVICE_MASK) == RETRO_DEVICE_ANALOG)
        return kind == 1 && index == 0 && port == 0 ? int16_t(std::clamp(id ? m_y : m_x, -1.f, 1.f) * 32767) : 0;
    if ((device & RETRO_DEVICE_MASK) != RETRO_DEVICE_JOYPAD) return 0;
    if (kind == 2) {
        static const uint8_t key[12] = { RETRO_DEVICE_ID_JOYPAD_Y, RETRO_DEVICE_ID_JOYPAD_X, RETRO_DEVICE_ID_JOYPAD_L, RETRO_DEVICE_ID_JOYPAD_UP, RETRO_DEVICE_ID_JOYPAD_B,
            RETRO_DEVICE_ID_JOYPAD_R, RETRO_DEVICE_ID_JOYPAD_LEFT, RETRO_DEVICE_ID_JOYPAD_DOWN, RETRO_DEVICE_ID_JOYPAD_RIGHT, RETRO_DEVICE_ID_JOYPAD_L2, RETRO_DEVICE_ID_JOYPAD_A, RETRO_DEVICE_ID_JOYPAD_R2 };
        for (int i = 0; i < 12; i++) if (key[i] == id) return m_keys >> (port * 12 + unsigned(i)) & 1;
        return 0;
    }
    const uint32_t p = m_pad >> (port * 8);
    if (port == 0) switch (id) {
        case RETRO_DEVICE_ID_JOYPAD_SELECT: return m_pad >> 16 & 1;
        case RETRO_DEVICE_ID_JOYPAD_START: return m_pad >> 17 & 1;
        case RETRO_DEVICE_ID_JOYPAD_L: return int16_t(m_diff[0]);
        case RETRO_DEVICE_ID_JOYPAD_L2: return !m_diff[0];
        case RETRO_DEVICE_ID_JOYPAD_R: return int16_t(m_diff[1]);
        case RETRO_DEVICE_ID_JOYPAD_R2: return !m_diff[1];
        case RETRO_DEVICE_ID_JOYPAD_L3: return !m_bw;
        case RETRO_DEVICE_ID_JOYPAD_R3: return int16_t(m_bw);
    }
    if (kind == 1) return id == RETRO_DEVICE_ID_JOYPAD_A ? p >> 4 & 1 : id == RETRO_DEVICE_ID_JOYPAD_B && port == 0 ? m_pad >> 12 & 1 : 0;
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

void Atari2600Core::setOption(int id, int value)
{
    if (id == 0 || id == 1) m_diff[id] = value & 1;
    else if (id == 2) m_bw = value & 1;
}

int Atari2600Core::mediaActivity() { return int(uint32_t(RetroHost::mediaActivity()) | uint32_t(m_kind & 3) << 29 | uint32_t((m_kind >> 2 & 3) == 2) << 31); }

void Atari2600Core::memory(std::vector<MemRegion>& out)
{
    size_t n; void* p = mem(RETRO_MEMORY_SYSTEM_RAM, n);
    if (p) out.push_back({ "ram", static_cast<const uint8_t*>(p), n });
}
