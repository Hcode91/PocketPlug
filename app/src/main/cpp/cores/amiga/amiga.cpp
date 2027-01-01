// PocketPlug - Commodore Amiga CD32 and Commodore CDTV. See amiga.h.
// SPDX-License-Identifier: GPL-3.0-or-later

#include "amiga.h"
#include "../../third_party/libretro_api/pp_retro.h"
#include <cstdio>
#include <cstdlib>
#include <sys/stat.h>

extern "C" const PpRetro* pp_uae_api(void);

AmigaCore::AmigaCore(bool cdtv) : RetroHost(pp_uae_api(), 720, 576), m_cdtv(cdtv)
{
    for (auto& o : std::vector<std::pair<const char*, const char*>> {
        { "model", "CD32" }, { "model_cd", "CD32" }, { "kickstart", "auto" }, { "video_standard", "PAL" }, { "video_aspect", "auto" }, { "video_resolution", "hires" }, { "video_vresolution", "double" },
        { "crop", "auto" }, { "gfx_colors", "24bit" }, { "statusbar", "bottom" }, { "statusbar_startup", "disabled" }, { "statusbar_messages", "disabled" }, { "shared_nvram", "disabled" }, { "floppy_sound", "100" },
        { "cd_startup_delayed_insert", "disabled" }, { "cd_speed", "100" }, { "sound_filter", "emulated" }, { "cpu_compatibility", "normal" }, { "cpu_throttle", "0.0" }, { "cpu_multiplier", "0" },
        { "video_allow_hz_change", "disabled" }, { "use_whdload", "disabled" }, { "joyport", "joystick" }, { "analogmouse", "disabled" }, { "physicalmouse", "disabled" }, { "cd32pad_options", "disabled" } })
        set(std::string("puae_") + o.first, o.second);
}

bool AmigaCore::load(const std::vector<RomFile>& roms, std::string& error)
{
    const char* tmp = getenv("TMPDIR");
    m_system = std::string(tmp && *tmp ? tmp : "/tmp") + (m_cdtv ? "/cdtv" : "/amiga");
    if (m_saves.empty()) m_saves = m_system + "/saves";
    mkdir(m_system.c_str(), 0700); mkdir(m_saves.c_str(), 0700);
    std::string disc;
    if (m_cdtv) {
        // Kickstart 1.3, and the extended ROM in two chips side by side
        std::vector<char> kick, ext(0x40000); int got = 0;
        for (auto& r : roms) {
            size_t want = r.name == "315093-02.u13" ? 0x40000 : r.name == "391008-01.u34" || r.name == "391009-01.u35" ? 0x20000 : 0;
            if (!want) { if (r.name.find('.') != std::string::npos && r.name.find("v1.") != 0) disc = r.path; continue; }
            std::vector<char> d(want);
            FILE* in = fopen(r.path.c_str(), "rb");
            bool ok = in && fread(d.data(), 1, d.size(), in) == d.size();
            if (in) fclose(in);
            if (!ok) continue;
            got++;
            if (want == 0x40000) kick = d;
            else for (size_t i = 0, o = r.name == "391009-01.u35"; i < want; i++) ext[i * 2 + o] = d[i];
        }
        if (got < 3) { error = "Missing the CDTV's ROMs (from the cdtv zip): 315093-02.u13, 391008-01.u34, 391009-01.u35"; return false; }
        for (auto& f : { std::make_pair("/kick34005.A500", &kick), std::make_pair("/kick34005.CDTV", &ext) }) {
            FILE* o = fopen((m_system + f.first).c_str(), "wb");
            bool ok = o && fwrite(f.second->data(), 1, f.second->size(), o) == f.second->size();
            if (o) fclose(o);
            if (!ok) { error = "No room for the console's files"; return false; }
        }
        return boot(disc, error);
    }
    bool have = false;
    for (auto& r : roms) {
        if (r.name != "391640-03.u6a") { disc = r.path; continue; }
        std::vector<char> d(0x100000);
        FILE* in = fopen(r.path.c_str(), "rb");
        have = in && fread(d.data(), 1, d.size(), in) == d.size();
        if (in) fclose(in);
        // MAME's dump of the one chip has Kickstart first and the CD32's extension after it, not the order PUAE knows it in: it takes
        // them as two files of these names as well
        for (int half = 0; have && half < 2; half++) {
            FILE* f = fopen((m_system + (half ? "/kick40060.CD32.ext" : "/kick40060.CD32")).c_str(), "wb");
            bool ok = f && fwrite(d.data() + half * 0x80000, 1, 0x80000, f) == 0x80000;
            if (f) fclose(f);
            if (!ok) { error = "No room for the console's files"; return false; }
        }
    }
    if (!have) { error = "Missing 391640-03.u6a (from the cd32 zip)"; return false; }
    return boot(disc, error);
}

bool AmigaCore::boot(const std::string& path, std::string& error)
{
    stop();
    set("puae_model", m_cdtv ? "CDTV" : m_fast ? "CD32FR" : "CD32");
    set("puae_model_cd", m_cdtv ? "CDTV" : "CD32");
    m_game = path;
    if (!start(path, nullptr, error)) return false;
    for (unsigned p = 0; p < 2; p++) m_api->set_controller_port_device(p, m_cdtv ? 1 : 517);    // the CD32's own pad (libretro-mapper.h)
    return true;
}
void AmigaCore::reset() { std::string e, g = m_game; if (mine()) boot(g, e); }

bool AmigaCore::mediaInsert(int drive, const std::string& path, std::string& error)
{
    if (drive == 8) { m_saves = path; if (!mine()) return true; std::string g = m_game; return boot(g, error); }
    if (drive == 0) return boot(path, error);
    error = "No such drive";
    return false;
}

void AmigaCore::setOption(int id, int value)
{
    if (id == 1) set("puae_video_standard", value ? "NTSC" : "PAL");
    if (id == 3) m_fast = value;
    if (id == 4) set("puae_joyport", value ? "mouse" : "joystick");
}
