// PocketPlug - Nintendo Entertainment System (see nes.h)
// SPDX-License-Identifier: GPL-3.0-or-later

#include "nes.h"
#include "../../third_party/libretro_api/libretro_host.h"
#include "../../third_party/libretro_api/pp_retro.h"
#include <cstring>

extern "C" const PpRetro* pp_nestopia_api(void);
extern "C" int pp_nestopia_port2_api(void);

NesCore::NesCore() : RetroHost(pp_nestopia_api(), 256, 240)
{
    m_system = "/nonexistent"; m_saves = "";             // (its files are built in; the battery is ours to keep)
    set("nestopia_zapper_device", "pointer"); set("nestopia_arkanoid_device", "pointer"); set("nestopia_show_crosshair", "disabled");
    set("nestopia_overscan_v_top", "8"); set("nestopia_overscan_v_bottom", "8"); set("nestopia_overscan_h_left", "0"); set("nestopia_overscan_h_right", "0");
    set("nestopia_nospritelimit", "disabled"); set("nestopia_ram_power_state", "0x00"); set("nestopia_aspect", "auto"); set("nestopia_palette", "royaltea");
    set("nestopia_blargg_ntsc_filter", "disabled"); set("nestopia_force_system", "auto"); set("nestopia_favored_system", "auto");
}

bool NesCore::load(const std::vector<RomFile>& roms, std::string& error)
{
    if (roms.empty()) { error = "Choose a game: the console does nothing without a cartridge"; return false; }
    m_cart = roms.back().data; m_path = roms.back().path;
    if (m_cart.size() < 16 || (std::memcmp(m_cart.data(), "NES\x1a", 4) && std::memcmp(m_cart.data(), "UNIF", 4))) { error = "Not a NES cartridge (.nes)"; return false; }
    // an old copier's name written over the end of the header stands for mapper numbers that aren't meant
    if (!std::memcmp(m_cart.data(), "NES\x1a", 4) && (m_cart[7] & 0x0c) != 0x08 && (m_cart[12] | m_cart[13] | m_cart[14] | m_cart[15])) std::memset(&m_cart[7], 0, 9);
    error = "This cartridge's board isn't known";
    if (!start(m_path, &m_cart, error)) return false;
    error.clear();
    plug();
    return true;
}

void NesCore::plug()
{
    if (!mine()) return;
    // the numbers Nestopia's frontend gives its port 2: what the database says, a pad, the gun, the paddle
    static const unsigned dev[4] = { RETRO_DEVICE_JOYPAD, RETRO_DEVICE_SUBCLASS(RETRO_DEVICE_JOYPAD, 0), RETRO_DEVICE_SUBCLASS(RETRO_DEVICE_POINTER, 0), RETRO_DEVICE_SUBCLASS(RETRO_DEVICE_MOUSE, 0) };
    m_api->set_controller_port_device(1, dev[m_port2 & 3]);
}

int16_t NesCore::input(unsigned port, unsigned device, unsigned, unsigned id)
{
    if ((device & RETRO_DEVICE_MASK) == RETRO_DEVICE_POINTER) {
        auto at = [](float v) { int i = int(v * 0x7fff); return int16_t(i ? i : 1); };
        return id == RETRO_DEVICE_ID_POINTER_X ? at(m_x) : id == RETRO_DEVICE_ID_POINTER_Y ? at(m_y) : id == RETRO_DEVICE_ID_POINTER_PRESSED ? m_touch : 0;
    }
    if ((device & RETRO_DEVICE_MASK) != RETRO_DEVICE_JOYPAD || port > 1) return 0;
    static const int8_t bit[9] = { 4, -1, 6, 7, 0, 1, 2, 3, 5 };
    return id < 9 && bit[id] >= 0 ? m_in >> (port * 16 + unsigned(bit[id])) & 1 : 0;
}

int NesCore::mediaActivity() { return RetroHost::mediaActivity() | (mine() && pp_nestopia_port2_api() ? 1 << 29 : 0); }

void NesCore::setOption(int id, int value)
{
    if (id == 0) {
        static const char* s[4] = { "auto", "ntsc", "pal", "famicom" };
        set("nestopia_force_system", s[value & 3]);
    }
    if (id == 1) { m_port2 = value; plug(); }
    if (id == 2) set("nestopia_nospritelimit", value ? "enabled" : "disabled");
}

// RetroAchievements' map is the processor's own: the 2 KB four times over, and the cartridge's memory at 6000. What's between is blank
void NesCore::memory(std::vector<MemRegion>& out)
{
    static const uint8_t blank[0x4000] = {};
    size_t at = 0;
    while (at < 0x8000) {
        const Piece* p = nullptr; size_t next = 0x8000;
        for (auto& q : m_map) if (q.start < 0x8000) { if (at >= q.start && at < q.start + q.size) p = &q; else if (q.start > at) next = std::min(next, q.start); }
        if (p) { size_t n = std::min(p->start + p->size, size_t(0x8000)) - at; out.push_back({ "ram", p->ptr + (at - p->start), n }); at += n; }
        else { size_t n = std::min(next - at, sizeof blank); out.push_back({ "blank", blank, n }); at += n; }
    }
}
