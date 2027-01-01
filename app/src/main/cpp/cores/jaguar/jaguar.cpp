// PocketPlug - Atari Jaguar (see jaguar.h)
// SPDX-License-Identifier: GPL-3.0-or-later
#include "jaguar.h"
#include <cstring>

extern "C" { const PpRetro* pp_vjaguar_api(void); void pp_vjaguar_rom_api(int which, const uint8_t* d, size_t n); void pp_vjaguar_pad_api(int player, uint32_t buttons); }

JaguarCore::JaguarCore() : RetroHost(pp_vjaguar_api(), 652, 512)
{
    set("virtualjaguar_usefastblitter", "disabled"); set("virtualjaguar_bios", "disabled"); set("virtualjaguar_bios_type", "k");
    set("virtualjaguar_risc_idle_skip", "enabled"); set("virtualjaguar_pal", "disabled"); set("virtualjaguar_internal_resolution", "1x");
    set("virtualjaguar_pertitle_defaults", "enabled"); set("virtualjaguar_enhancement_profile", "performance"); set("virtualjaguar_crash_detect", "disabled");
}

bool JaguarCore::load(const std::vector<RomFile>& roms, std::string& error)
{
    int got = 0;
    for (auto& r : roms) {
        if (r.name == "jagboot.rom" && r.data.size() == 0x20000) { pp_vjaguar_rom_api(0, r.data.data(), r.data.size()); got |= 1; }
        else if (r.name == "jagwave.rom" && r.data.size() == 0x1000) { pp_vjaguar_rom_api(1, r.data.data(), r.data.size()); got |= 2; }
        else if (r.data.size() >= 0x2000) { m_cart = r.data; m_path = r.path; }
    }
    if (got != 3) { error = std::string("Missing ") + (got & 1 ? "jagwave.rom" : "jagboot.rom") + " (from jaguar.zip)"; return false; }
    if (m_cart.empty()) { error = "Choose a game: the console does nothing without a cartridge"; return false; }
    return start(m_path + ".j64", &m_cart, error);
}

// (the cartridge's memory stays)
void JaguarCore::again()
{
    if (!m_running) return;
    std::string e; size_t n; std::vector<uint8_t> keep;
    if (auto* p = static_cast<uint8_t*>(mem(0, n))) keep.assign(p, p + n);
    stop(); start(m_path + ".j64", &m_cart, e);
    if (auto* p = mem(0, n)) if (keep.size() == n) std::memcpy(p, keep.data(), n);
}

void JaguarCore::setOption(int id, int value)
{
    const char* const on = value ? "enabled" : "disabled";
    if (id == 0 && option("virtualjaguar_pal") != on) { set("virtualjaguar_pal", on); again(); }
    if (id == 1 && option("virtualjaguar_bios") != on) { set("virtualjaguar_bios", on); again(); }
    if (id == 2) set("virtualjaguar_true_color", on);
    if (id == 3) { static const char* S[3] = { "1x", "1.5x", "2x" }; set("virtualjaguar_risc_clock_scale", S[value % 3]); }
}

void JaguarCore::keyEvent(int code, bool down)
{
    if (code < 0 || code > 27) return;
    if (down) m_keys |= 1u << code; else m_keys &= ~(1u << code);
    pads();
}

void JaguarCore::pads()
{
    // the emulator's number for each of ours: 0 - 9 * #, then A B C OPTION PAUSE
    static const uint8_t K[12] = { 8, 7, 11, 15, 6, 10, 14, 5, 9, 13, 4, 12 };
    for (int p = 0; p < 2; p++) {
        const uint32_t i = (m_in >> (p * 8) & 0x7f) | (m_in >> (16 + p * 2) & 3) << 7, k = m_keys >> (p * 16);
        uint32_t b = (i & 15) | (i >> 4 & 31) << 16;
        for (int n = 0; n < 12; n++) if (k >> n & 1) b |= 1u << K[n];
        pp_vjaguar_pad_api(p, b);
    }
}

// RetroAchievements' map: the 2 MB
void JaguarCore::memory(std::vector<MemRegion>& out)
{
    size_t n;
    if (auto* p = static_cast<const uint8_t*>(mem(2, n))) out.push_back({ "ram", p, n });
}
