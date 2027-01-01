// PocketPlug - Atari ST. See atarist.h.
// SPDX-License-Identifier: GPL-3.0-or-later
#include "atarist.h"
#include "../../third_party/libretro_api/libretro_host.h"
#include "../../third_party/libretro_api/pp_retro.h"
#include <cstdlib>
#include <cstring>
#include <sys/stat.h>

extern "C" {
const PpRetro* pp_hatari_api(void);
void pp_hatari_key_api(int code, int down);
bool pp_hatari_disk_api(int drive, const char* path);
bool pp_hatari_blank_api(const char* path);
void pp_hatari_flush_api(void);
int pp_hatari_lights_api(void);
const uint8_t* pp_hatari_ram_api(size_t* size);
}

AtariStCore::AtariStCore() : RetroHost(pp_hatari_api(), 832, 588)
{
    set("hatari_machinetype", "st"); set("hatari_memory_size", "1024"); set("hatari_cpu_level", "0"); set("hatari_cpu_clock", "8");
    set("hatari_cpu_compatible", "enabled"); set("hatari_cpu_cycle_exact", "enabled"); set("hatari_cpu_addr24", "enabled"); set("hatari_fastboot", "enabled");
    set("hatari_auto_insert_disk_b", "disabled"); set("hatari_drive_leds", "disabled"); set("hatari_vkbd", "disabled"); set("hatari_floppy_sound_volume", "25");
    set("hatari_joystick_port0", "none"); set("hatari_joystick_port1", "real"); set("hatari_joystick_jump_fire2", "disabled"); set("hatari_borders", "disabled");
}
AtariStCore::~AtariStCore() { if (mine()) pp_hatari_flush_api(); }

bool AtariStCore::load(const std::vector<RomFile>& roms, std::string& error)
{
    // British ones first, then the American
    static const char* const names[3][2] = { { "tos102uk.bin", "tos102.bin" }, { "tos100uk.bin", "tos100.bin" }, { "tos104uk.bin", "tos104.bin" } };
    bool any = false;
    for (int i = 0; i < 3; i++) for (auto* n : names[i]) for (auto& r : roms) if (r.name == n && m_tos[i].empty() && r.data.size() == 0x30000) { m_tos[i] = r.data; any = true; }
    if (!any) { error = "Missing the TOS (tos102uk.bin, from the st_uk zip)"; return false; }
    const char* tmp = getenv("TMPDIR");
    m_saves = std::string(tmp && *tmp ? tmp : "/tmp") + "/atarist";
    mkdir(m_saves.c_str(), 0700);
    return boot("", error);
}

bool AtariStCore::boot(const std::string& path, std::string& error)
{
    if (mine()) pp_hatari_flush_api();
    stop();
    int t = m_which;
    for (int i = 0; i < 3 && m_tos[t].empty(); i++) t = i;
    m_system = m_saves;
    FILE* f = fopen((m_system + "/tos.img").c_str(), "wb");
    bool ok = f && fwrite(m_tos[t].data(), 1, m_tos[t].size(), f) == m_tos[t].size();
    if (f) fclose(f);
    if (!ok) { error = "Can't write in the machine's folder"; return false; }
    m_game = path;
    m_dx = m_dy = 0;
    // the computer alone gets an empty disk of its own: without any it looks for one for most of a minute
    std::string first = path;
    if (first.empty()) {
        first = m_saves + "/my disk.st";
        struct stat st;
        if (stat(first.c_str(), &st) != 0 && !pp_hatari_blank_api(first.c_str())) first.clear();
    }
    return start(first, nullptr, error);
}

void AtariStCore::reset() { std::string e, g = m_game; if (mine()) boot(g, e); }

void AtariStCore::runFrame()
{
    // whole steps now, the rest later
    m_x = float(int(m_dx)); m_y = float(int(m_dy)); m_dx -= m_x; m_dy -= m_y;
    RetroHost::runFrame();
}

void AtariStCore::keyEvent(int code, bool down) { if (mine()) pp_hatari_key_api(code, down); }

int16_t AtariStCore::input(unsigned port, unsigned device, unsigned, unsigned id)
{
    if (device == RETRO_DEVICE_MOUSE) switch (id) {
        case RETRO_DEVICE_ID_MOUSE_X: return int16_t(m_x);
        case RETRO_DEVICE_ID_MOUSE_Y: return int16_t(m_y);
        case RETRO_DEVICE_ID_MOUSE_LEFT: return m_pad >> 8 & 1;
        case RETRO_DEVICE_ID_MOUSE_RIGHT: return m_pad >> 5 & 1;
        default: return 0;
    }
    if (device != RETRO_DEVICE_JOYPAD || port > 1) return 0;
    const uint32_t p = m_pad >> (port * 16);
    switch (id) {
    case RETRO_DEVICE_ID_JOYPAD_UP: return p & 1;
    case RETRO_DEVICE_ID_JOYPAD_DOWN: return p >> 1 & 1;
    case RETRO_DEVICE_ID_JOYPAD_LEFT: return p >> 2 & 1;
    case RETRO_DEVICE_ID_JOYPAD_RIGHT: return p >> 3 & 1;
    case RETRO_DEVICE_ID_JOYPAD_B: return p >> 4 & 1;
    }
    return 0;
}

void AtariStCore::setOption(int id, int value)
{
    static const char* const mem[3] = { "1024", "512", "4096" };
    if (id == 1) reset();
    else if (id == 2) m_which = value < 0 || value > 2 ? 0 : value;
    else if (id == 3) set("hatari_monitor_type", value ? "mono" : "rgb");
    else if (id == 4) set("hatari_memory_size", mem[value < 0 || value > 2 ? 0 : value]);
    else if (id == 5) set("hatari_borders", value ? "enabled" : "disabled");
    else if (id == 6) set("hatari_joystick_port0", value ? "real" : "none");
    else if (id == 8) set("hatari_fast_floppy", value ? "enabled" : "disabled");
    else if (id == 7) set("hatari_floppy_sound", value ? "disabled" : "enabled");
}

int AtariStCore::mediaActivity() { return RetroHost::mediaActivity() | (mine() ? (pp_hatari_lights_api() & 3) << 29 : 0); }

bool AtariStCore::mediaInsert(int drive, const std::string& path, std::string& error)
{
    if (drive == 8) { m_saves = path; std::string g = m_game; return boot(g, error); }
    if (drive == 0) return boot(path, error);
    if (!mine() || (drive != 1 && drive != 3)) { error = "No such drive"; return false; }
    std::string p = path;
    if (p.empty() && drive == 3) {
        p = m_saves + "/my disk.st";
        struct stat st;
        if (stat(p.c_str(), &st) != 0 && !pp_hatari_blank_api(p.c_str())) { error = "Can't make your disk"; return false; }
    }
    if (pp_hatari_disk_api(drive == 3, p.empty() ? nullptr : p.c_str())) return true;
    error = "This disk can't be read";
    return false;
}
bool AtariStCore::mediaSave(int, const std::string&) { if (mine()) pp_hatari_flush_api(); return mine(); }
void AtariStCore::mediaEject(int drive) { if (mine()) pp_hatari_disk_api(drive == 3, nullptr); }
void AtariStCore::memory(std::vector<MemRegion>& out) { size_t n = 0; if (mine()) if (auto* p = pp_hatari_ram_api(&n)) out.push_back({ "ram", p, n }); }
