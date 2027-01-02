// PocketPlug - Game Boy, Game Boy Color and Game Boy Advance (see gameboy.h)
// SPDX-License-Identifier: GPL-3.0-or-later

#include "gameboy.h"
#include "../../third_party/libretro_api/libretro_host.h"
#include "../../third_party/libretro_api/pp_retro.h"
#include <algorithm>
#include <cstring>
#include <fstream>
#include <iterator>

extern "C" const PpRetro* pp_mgba_api(void);
extern "C" void pp_mgba_boot_api(const void* data, size_t size);
extern "C" const uint8_t* pp_mgba_memory_api(int which, size_t* size);
extern "C" int pp_mgba_card_api(const void* data, size_t size);

GameBoyCore::GameBoyCore(Kind kind) : RetroHost(pp_mgba_api(), kind == DMG ? 256 : kind == CGB ? 160 : 240, kind == DMG ? 224 : kind == CGB ? 144 : 160), m_kind(kind)
{
    m_system = ""; m_saves = "";
    set("mgba_use_bios", "ON"); set("mgba_skip_bios", "OFF"); set("mgba_gb_colors", "DMG Green"); set("mgba_gb_colors_preset", "0");
    set("mgba_sgb_borders", "ON"); set("mgba_color_correction", "OFF"); set("mgba_interframe_blending", "OFF"); set("mgba_solar_sensor_level", "5");
    set("mgba_idle_optimization", "Remove Known"); set("mgba_allow_opposing_directions", "no"); set("mgba_frameskip", "disabled"); set("mgba_force_gbp", "OFF");
    set("mgba_audio_low_pass_filter", "disabled"); set("mgba_gb_model", kind == CGB ? "Game Boy Color" : "Game Boy");
}

bool GameBoyCore::load(const std::vector<RomFile>& roms, std::string& error)
{
    std::vector<uint8_t> first;
    for (auto& r : roms) {
        size_t n = r.data.size();
        if (r.name == "dmg_boot.bin" && n == 0x100) m_boot[0] = r.data;
        else if (r.name == "gbc_boot.1" && n == 0x100) first = r.data;
        else if (r.name == "gbc_boot.2" && n == 0x700) { m_boot[1].resize(0x900); std::copy(r.data.begin(), r.data.end(), m_boot[1].begin() + 0x200); }
        else if (r.name == "gba.bin" && n == 0x4000) m_boot[2] = r.data;
        else { m_cart = r.data; m_path = r.path; }
    }
    if (first.empty() || m_boot[1].empty()) m_boot[1].clear(); else std::copy(first.begin(), first.end(), m_boot[1].begin());
    if (m_cart.empty()) { error = "Choose a game: it does nothing without a cartridge"; return false; }
    // some old copies have 512 bytes of a copier's in front
    if (m_kind != AGB && m_cart.size() % 0x4000 == 512) m_cart.erase(m_cart.begin(), m_cart.begin() + 512);
    bool ok = m_kind == AGB ? m_cart.size() > 0xc0 && (m_cart[0xb2] == 0x96 || m_cart[3] == 0xea) : m_cart.size() >= 0x4000;
    if (!ok) { error = m_kind == AGB ? "Not a Game Boy Advance cartridge (.gba)" : "Not a Game Boy cartridge (.gb, .gbc)"; return false; }
    return begin(error);
}

bool GameBoyCore::begin(std::string& error)
{
    const int b = m_kind == AGB ? 2 : m_kind == CGB || m_on >= 2 ? 1 : m_on == 0 ? 0 : -1;
    if (b >= 0) pp_mgba_boot_api(m_boot[b].data(), m_boot[b].size()); else pp_mgba_boot_api(nullptr, 0);
    shades();
    error = "This cartridge isn't known";
    if (!start(m_path, &m_cart, error)) return false;
    error.clear();
    return true;
}

// only the Game Boy itself has a screen with a tint
void GameBoyCore::shades()
{
    static const char* c[4] = { "DMG Green", "GB Pocket", "GB Light", "Grayscale" };
    set("mgba_gb_colors", c[m_kind == DMG && !m_on ? m_shade : 3]);
}

int16_t GameBoyCore::input(unsigned port, unsigned device, unsigned, unsigned id)
{
    if (port || (device & RETRO_DEVICE_MASK) != RETRO_DEVICE_JOYPAD) return 0;
    static const int8_t bit[12] = { 4, -1, 6, 7, 0, 1, 2, 3, 5, -1, 8, 9 };
    return id < 12 && bit[id] >= 0 ? m_in >> bit[id] & 1 : 0;
}

void GameBoyCore::setOption(int id, int value)
{
    if (id == 0 && m_kind == DMG) {
        static const char* m[4] = { "Game Boy", "Super Game Boy", "Game Boy Color", "Game Boy Advance" };
        if ((value & 3) == m_on) return;
        m_on = value & 3; set("mgba_gb_model", m[m_on]);
        if (!m_running || !mine()) return;
        size_t n; std::vector<uint8_t> keep;
        if (auto* p = static_cast<uint8_t*>(mem(0, n))) keep.assign(p, p + n);
        stop();
        std::string e; begin(e);
        if (auto* p = mem(0, n)) if (keep.size() == n) std::memcpy(p, keep.data(), n);
    }
    if (id == 1) { m_shade = value & 3; shades(); }
    if (id == 2) set("mgba_interframe_blending", value ? "lcd_ghosting_fast" : "OFF");
    if (id == 3) set("mgba_color_correction", value ? "Auto" : "OFF");
    if (id == 4) set("mgba_solar_sensor_level", std::to_string(std::clamp(value, 0, 10)));
}

bool GameBoyCore::mediaInsert(int drive, const std::string& path, std::string& error)
{
    if (drive != 5) return RetroHost::mediaInsert(drive, path, error);
    const int waiting = mine() ? pp_mgba_card_api(nullptr, 0) : -1;
    if (waiting < 0) { error = "Cards are for the e-Reader cartridge."; return false; }
    if (path.empty()) { pp_mgba_card_api(nullptr, 1); return true; }
    std::ifstream f(path, std::ios::binary); std::vector<uint8_t> d((std::istreambuf_iterator<char>(f)), {});
    if (d.size() == 2911 || d.size() == 1871) d.push_back(0);           // (a few dumps end one byte early)
    static const size_t SIZES[] = { 1308, 1344, 1872, 2076, 2112, 2912 };
    if (std::find(std::begin(SIZES), std::end(SIZES), d.size()) == std::end(SIZES)) { error = "Not a card's dotcode (.raw, .bin)"; return false; }
    if (waiting >= 16) { error = "Sixteen cards are waiting already."; return false; }
    pp_mgba_card_api(d.data(), d.size());
    return true;
}
int GameBoyCore::mediaActivity() { return RetroHost::mediaActivity() | (m_kind == AGB && mine() && pp_mgba_card_api(nullptr, 0) > 0 ? 1 << 29 : 0); }

// RetroAchievements' maps. Advance: its 32 KB, its 256 KB, the cartridge's. The others: the processor's own addresses, then the Color's
// banks 2-7 at 10000 and the rest of the cartridge's memory at 16000
void GameBoyCore::memory(std::vector<MemRegion>& out)
{
    if (!mine()) return;
    auto at = [](int w, size_t& n) { return pp_mgba_memory_api(w, &n); };
    size_t n;
    if (m_kind == AGB) {
        static const char* const name[3] = { "iwram", "ewram", "save" };
        for (int i = 0; i < 3; i++) if (auto* p = at(i, n)) out.push_back({ name[i], p, i == 2 ? 0x10000 : n });
        return;
    }
    static const uint8_t blank[0x8000] = {};
    size_t end = 0;
    auto gap = [&](size_t to) { while (end < to) { size_t k = std::min(to - end, sizeof blank); out.push_back({ "blank", blank, k }); end += k; } };
    auto put = [&](size_t a, int which, size_t from, size_t len, const char* name) {
        size_t have; auto* p = at(which, have);
        if (!p || have <= from || a < end) return;
        gap(a); len = std::min(len, have - from); out.push_back({ name, p + from, len }); end += len;
    };
    put(0, 0, 0, 0x8000, "rom"); put(0x8000, 1, 0, 0x2000, "vram"); put(0xa000, 3, 0, 0x2000, "save");
    put(0xc000, 2, 0, 0x2000, "ram"); put(0xe000, 2, 0, 0x1e00, "echo"); put(0xfe00, 4, 0, 0xa0, "sprites");
    put(0xff00, 5, 0, 0x80, "io"); put(0xff80, 6, 0, 0x7f, "hram"); put(0xffff, 7, 0, 1, "ie");
    if (m_kind == CGB || m_on == 2) put(0x10000, 2, 0x2000, 0x6000, "banks");
    put(0x16000, 3, 0x2000, 0x1e000, "save 1-15");
}
