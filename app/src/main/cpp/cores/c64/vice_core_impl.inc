// PocketPlug - the cores on VICE (see c64.h and pet.h), included by c64.cpp, c128.cpp, plus4.cpp and pet.cpp
// SPDX-License-Identifier: GPL-2.0-or-later

#include "../../third_party/vice_dtv/libretro-common/include/libretro.h"
#include <algorithm>
#include <chrono>
#include <cstdarg>
#include <cstdio>
#include <cstdlib>
#include <cstring>
#include <sys/stat.h>
#include <unistd.h>
#ifdef VICE_PET
#include "wavtap.h"
#endif

// a few of VICE's own functions, under their vc64_ (v128_) names
extern "C" {
void V(keyboard_set_keyarr_any)(int row, int col, int value);
void V(keyboard_clear_keymatrix)(void);
int V(vsync_get_warp_mode)(void);
void V(drive_gcr_data_writeback_all)(void);
void V(datasette_control)(int port, int command);
int V(cartridge_attach_image)(int type, const char* filename);
void V(cartridge_detach_image)(int type);
int V(tape_image_attach)(unsigned int unit, const char* name);
int V(tape_image_detach)(unsigned int unit);
int V(file_system_attach_disk)(unsigned int unit, unsigned int drive, const char* filename);
void V(file_system_detach_disk)(unsigned int unit, unsigned int drive);
extern unsigned int V(vice_led_state)[];
extern int V(tape_enabled);
extern int V(tape_motor);
extern int V(tape_control);
extern int V(tape_counter);
#ifdef VICE_C128
extern int V(c128_vdc);
int V(set_vdc)(int enabled);
int V(resources_set_int)(const char* name, int value);
int V(mmu_is_c64config)(void);
uint8_t V(vicii_peek)(uint16_t addr);
int V(keyboard_custom_key_set)(int id, int state);
enum { kCapsKey = 3 };   // KBD_CUSTOM_CAPS
#endif
#if defined(VICE_PLUS4) || defined(VICE_PET)
extern int V(pp_drive_type);
int V(log_resources_set_int)(const char* name, int value);
#endif
}

namespace {
VICE_CORE* s_core = nullptr;
retro_disk_control_ext_callback s_disks {};

void mkdirs(const std::string& path)
{
    for (size_t i = 1; i <= path.size(); i++)
        if (i == path.size() || path[i] == '/') mkdir(path.substr(0, i).c_str(), 0755);
}

bool writeFile(const std::string& path, const std::vector<uint8_t>& data)
{
    FILE* f = fopen(path.c_str(), "wb");
    if (!f) return false;
    bool ok = fwrite(data.data(), 1, data.size(), f) == data.size();
    fclose(f);
    return ok;
}

std::string cacheDir()
{
    const char* tmp = getenv("TMPDIR");
    char cwd[512];
    return tmp && *tmp ? tmp : getcwd(cwd, sizeof cwd) ? cwd : ".";
}

void logCb(enum retro_log_level level, const char* fmt, ...)
{
    if (!getenv("C64_LOG")) return;   // desktop debugging only
    va_list a;
    va_start(a, fmt);
    fprintf(stderr, "[vice %d] ", level);
    vfprintf(stderr, fmt, a);
    va_end(a);
}

bool ends(const std::string& s, const char* e)
{
    size_t n = strlen(e);
    if (s.size() < n) return false;
    return std::equal(s.end() - long(n), s.end(), e, [](char a, char b) { return tolower(a) == b; });
}
}

VICE_CORE::VICE_CORE(int model) : m_model(model)
{
    m_frame.assign(size_t(kW) * kH, 0xff000000u);
}

VICE_CORE::~VICE_CORE()
{
    if (m_started) { V(retro_unload_game)(); V(retro_deinit)(); }
    if (s_core == this) s_core = nullptr;
}

bool VICE_CORE::load(const std::vector<RomFile>& roms, std::string& error)
{
    std::map<std::string, const std::vector<uint8_t>*> f;
    for (auto& r : roms) f[r.name] = &r.data;
    auto has = [&](const char* n, size_t size) { auto i = f.find(n); return i != f.end() && i->second->size() == size; };
    auto join = [&](const char* a, const char* b) { auto v = *f[a]; v.insert(v.end(), f[b]->begin(), f[b]->end()); return v; };
#ifdef VICE_C128
    for (auto n : { "251913-01.u32", "318018-04.u33", "318019-04.u34", "318020-05.u35" })
        if (!has(n, 0x4000)) { error = std::string("Missing the C128's ROMs (MAME set c128): ") + n; return false; }
    if (!has("390059-01.u18", 0x2000)) { error = "Missing the C128's character ROM (MAME set c128: 390059-01.u18)"; return false; }
    if (!has("310654-05.u2", 0x8000)) { error = "Missing the disk drive's ROM (MAME set c1571: 310654-05.u2)"; return false; }
    m_dir = cacheDir() + "/c128";
    const std::string c = m_dir + "/vice/C128/", d = m_dir + "/vice/DRIVES/", v = m_dir + "/vice/";
    m_save = m_dir + "/save";
    mkdirs(c); mkdirs(d); mkdirs(m_save);
    // the C64's BASIC and KERNAL are the two halves of one chip
    const auto& u32 = *f["251913-01.u32"];
    std::vector<uint8_t> basic64(u32.begin(), u32.begin() + 0x2000), kernal64(u32.begin() + 0x2000, u32.end());
    bool ok = writeFile(c + "basic64-901226-01.bin", basic64) && writeFile(c + "kernal64-901227-03.bin", kernal64)
        && writeFile(c + "basic-901226-01.bin", basic64) && writeFile(c + "kernal-901227-03.bin", kernal64)
        && writeFile(c + "basiclo-318018-04.bin", *f["318018-04.u33"]) && writeFile(c + "basichi-318019-04.bin", *f["318019-04.u34"])
        && writeFile(c + "kernal-318020-05.bin", *f["318020-05.u35"]) && writeFile(c + "chargen-390059-01.bin", *f["390059-01.u18"]);
    if (ok && has("jiffydos c128.u35", 0x4000) && has("jiffydos 1571.u2", 0x8000))
        ok = writeFile(v + "JiffyDOS_C128.bin", *f["jiffydos c128.u35"]) && writeFile(v + "JiffyDOS_1571_repl310654.bin", *f["jiffydos 1571.u2"])
            && writeFile(v + "JiffyDOS_C64.bin", has("jiffydos c64.u4", 0x2000) ? *f["jiffydos c64.u4"] : kernal64);
#elif defined(VICE_PLUS4)
    // the C16 and the Plus/4 have the same chips in other sockets: MAME calls their files by the socket
    auto any = [&](std::initializer_list<const char*> l, size_t size) -> const std::vector<uint8_t>* { for (auto n : l) if (has(n, size)) return f[n]; return nullptr; };
    auto *basic = any({ "318006-01.u3", "318006-01.u23" }, 0x4000), *kernal = any({ "318004-05.u4", "318004-05.u24", "318004-04.u4", "318004-04.u24", "318004-03.u4", "318004-03.u24" }, 0x4000);
    if (!basic || !kernal) { error = m_model ? "Missing the Plus/4's ROMs (MAME set plus4p: 318006-01.u23, 318004-05.u24)" : "Missing the C16's ROMs (MAME set c16p: 318006-01.u3, 318004-05.u4)"; return false; }
    bool soft = has("317053-01.u25", 0x4000) && has("317054-01.u26", 0x4000);
    if (m_model && !soft) { error = "Missing the Plus/4's built-in programs (MAME set plus4p: 317053-01.u25, 317054-01.u26)"; return false; }
    m_dir = cacheDir() + (m_model ? "/plus4" : "/c16");
    const std::string c = m_dir + "/vice/PLUS4/";
    m_save = m_dir + "/save";
    mkdirs(c); mkdirs(m_dir + "/vice/DRIVES"); mkdirs(m_save);
    // the KERNAL of NTSC machines differs in a few times only
    bool ok = writeFile(c + "basic-318006-01.bin", *basic) && writeFile(c + "kernal-318004-05.bin", *kernal) && writeFile(c + "kernal-318005-05.bin", *kernal);
    // VICE starts as a Plus/4 before it becomes the C16, and wants to find these
    const std::vector<uint8_t> none(0x4000, 0xff);
    if (ok) ok = writeFile(c + "3plus1-317053-01.bin", soft ? *f["317053-01.u25"] : none) && writeFile(c + "3plus1-317054-01.bin", soft ? *f["317054-01.u26"] : none);
    if (ok && has("318001-01.u4", 0x4000)) { ok = writeFile(m_dir + "/vice/DRIVES/dos1551-318008-01.bin", *f["318001-01.u4"]); m_drives |= 8; }
#elif defined(VICE_PET)
    // 0 = PET 2001 with BASIC 2, 1 = PET 4032, 2 = CBM 8032
    static const char* const sets[3][7] = {
        { "901465-01.ud6", "901465-02.ud7", "901465-03.ud9", "901447-24.ud8", "901447-10.uf10", nullptr, "pet2001n" },
        { "901465-23.ud5", "901465-20.ud6", "901465-21.ud7", "901465-22.ud9", "901447-29.ud8", "901447-10.uf10", "pet4016" },
        { "901465-23.ud10", "901465-20.ud9", "901465-21.ud8", "901465-22.ud6", "901474-03.ud7", "901447-10.ua3", "pet8032" } };
    auto* n = sets[m_model];
    for (int i = 0; i < 6 && n[i]; i++)
        if (!has(n[i], i >= (m_model ? 4 : 3) ? 0x800 : 0x1000)) { error = std::string("Missing the computer's ROMs (MAME set ") + n[6] + "): " + n[i]; return false; }
    m_dir = cacheDir() + "/" + n[6];
    const std::string c = m_dir + "/vice/PET/";
    m_save = m_dir + "/save";
    mkdirs(c); mkdirs(m_dir + "/vice/DRIVES"); mkdirs(m_save);
    bool ok;
    if (!m_model)
        ok = writeFile(c + "basic-2.901465-01-02.bin", join(n[0], n[1])) && writeFile(c + "kernal-2.901465-03.bin", *f[n[2]])
            && writeFile(c + "edit-2-n.901447-24.bin", *f[n[3]]) && writeFile(c + "characters-2.901447-10.bin", *f[n[4]]);
    else {
        auto b = join(n[0], n[1]);
        b.insert(b.end(), f[n[2]]->begin(), f[n[2]]->end());
        ok = writeFile(c + "basic-4.901465-23-20-21.bin", b) && writeFile(c + "kernal-4.901465-22.bin", *f[n[3]])
            && writeFile(c + (m_model == 1 ? "edit-4-n.901447-29.bin" : "edit-4-80-b-50Hz.901474-04_.bin"), *f[n[4]]) && writeFile(c + "characters-2.901447-10.bin", *f[n[5]]);
    }
    // VICE starts as an 8032 before it becomes the computer asked for, and wants to find that one's files
    if (ok && m_model < 2) ok = writeFile(c + "edit-4-80-b-50Hz.901474-04_.bin", *f[n[m_model ? 4 : 3]]);
    if (ok && !m_model) {
        auto b = join(n[0], n[1]);
        b.resize(0x3000, 0xff);
        ok = writeFile(c + "basic-4.901465-23-20-21.bin", b) && writeFile(c + "kernal-4.901465-22.bin", *f[n[2]]);
    }
    // the IEEE-488 drives: 4040 for .d64, 8250 (1001) for .d80 and .d82
    if (ok && has("901468-14.uj1", 0x1000) && has("901468-15.ul1", 0x1000) && has("901468-16.uh1", 0x1000)) {
        auto dos = join("901468-14.uj1", "901468-15.ul1");
        dos.insert(dos.end(), f["901468-16.uh1"]->begin(), f["901468-16.uh1"]->end());
        ok = writeFile(m_dir + "/vice/DRIVES/dos4040-901468-14-16.bin", dos);
        m_drives |= 16;
    }
    if (ok && has("901887-01.ul1", 0x2000) && has("901888-01.uh1", 0x2000)) { ok = writeFile(m_dir + "/vice/DRIVES/dos1001-901887+8-01.bin", join("901887-01.ul1", "901888-01.uh1")); m_drives |= 32; }
#else
    if (!has("901226-01.u3", 0x2000) || !has("901227-03.u4", 0x2000) || !has("901225-01.u5", 0x1000)) {
        error = "Missing the C64's ROMs (MAME set c64: 901226-01.u3, 901227-03.u4, 901225-01.u5)";
        return false;
    }
    if (!has("325302-01.uab4", 0x2000) || !has("901229-05 ae.uab5", 0x2000)) {
        error = "Missing the disk drive's ROMs (MAME set c1541: 325302-01.uab4, 901229-05 ae.uab5)";
        return false;
    }
    m_dir = cacheDir() + "/c64";
    m_save = m_dir + "/save";
    mkdirs(m_dir + "/vice/C64");
    mkdirs(m_dir + "/vice/DRIVES");
    mkdirs(m_save);
    const std::string c = m_dir + "/vice/C64/", d = m_dir + "/vice/DRIVES/", v = m_dir + "/vice/";
    bool ok = writeFile(c + "basic-901226-01.bin", *f["901226-01.u3"]) && writeFile(c + "kernal-901227-03.bin", *f["901227-03.u4"])
        && writeFile(c + "chargen-901225-01.bin", *f["901225-01.u5"]);
    for (auto n : { "JiffyDOS_C64.bin", "JiffyDOS_1541-II.bin" }) unlink((v + n).c_str());
    if (ok && has("jiffydos c64.u4", 0x2000) && has("jiffydos 1541.uab5", 0x2000))
        ok = writeFile(v + "JiffyDOS_C64.bin", *f["jiffydos c64.u4"]) && writeFile(v + "JiffyDOS_1541-II.bin", join("325302-01.uab4", "jiffydos 1541.uab5"));
#endif
    unlink((m_dir + "/vice/vicerc").c_str());
    // the other drives' DOS, when the user has it: 1541, 1571 and 1581
    const std::string dd = m_dir + "/vice/DRIVES/";
    if (ok && has("325302-01.uab4", 0x2000) && has("901229-05 ae.uab5", 0x2000)) {
        auto dos = join("325302-01.uab4", "901229-05 ae.uab5");   // the 1541 and the 1541-II run each other's
        ok = writeFile(dd + "dos1541-325302-01+901229-05.bin", dos) && writeFile(dd + "dos1541ii-251968-03.bin", dos);
        m_drives |= 1;
    }
    if (ok && has("310654-05.u2", 0x8000)) { ok = writeFile(dd + "dos1571-310654-05.bin", *f["310654-05.u2"]); m_drives |= 2; }
    if (ok && has("318045-02.u2", 0x8000)) { ok = writeFile(dd + "dos1581-318045-02.bin", *f["318045-02.u2"]); m_drives |= 4; }
    if (!ok) { error = "Couldn't write the ROM files"; return false; }

    opt("vice_statusbar", "bottom");
    opt("vice_statusbar_startup", "disabled");
    opt("vice_statusbar_messages", "disabled");
    opt("vice_crop", "disabled");
    opt("vice_joyport", "2");
#ifdef VICE_C128
    opt("vice_c128_model", "C128 PAL");
    opt("vice_c128_video_output", "VICII");
    opt("vice_c128_vdc_ram", "64");
#elif defined(VICE_PLUS4)
    opt("vice_plus4_model", m_model ? "PLUS4 PAL" : "C16 PAL");
    opt("vice_plus4_external_palette", "colodore_ted");
    opt("vice_joyport", "1");
#elif defined(VICE_PET)
    opt("vice_pet_model", m_model == 2 ? "8032" : m_model == 1 ? "4032" : "3032");
    opt("vice_pet_external_palette", m_model ? "green" : "white");
#else
    opt("vice_c64_model", "C64 PAL");
#endif
    opt("vice_autoloadwarp", "enabled");
    opt("vice_drive_true_emulation", "enabled");
    opt("vice_drive_sound_emulation", "20%");
    opt("vice_gfx_colors", "24bit");
    opt("vice_resid_sampling", "fast");
#if !defined(VICE_PLUS4) && !defined(VICE_PET)
    opt("vice_external_palette", "colodore");
#endif
    m_changed = false;
    m_loaded = true;
    return true;
}

void VICE_CORE::opt(const char* key, const char* value)
{
    m_opts[key] = value;
    m_changed = true;
}

// VICE starts with the first frame, so that a game put in before that is the one it starts with
bool VICE_CORE::start(std::string& error)
{
    if (m_started) return true;
    s_core = this;
#ifdef VICE_PLUS4
    V(pp_drive_type) = m_drives & 8 && (m_driveType == 1551 || !(m_drives & 1)) ? 1551 : 1542;
#endif
    V(retro_set_environment)(&VICE_CORE::env);
    V(retro_set_video_refresh)(&VICE_CORE::video);
    V(retro_set_audio_sample)(&VICE_CORE::audioSample);
    V(retro_set_audio_sample_batch)(&VICE_CORE::audioBatch);
    V(retro_set_input_poll)(&VICE_CORE::inputPoll);
    V(retro_set_input_state)(&VICE_CORE::inputState);
    V(retro_init)();
    retro_game_info info {};
    info.path = m_game.c_str();
    if (!V(retro_load_game)(m_game.empty() ? nullptr : &info)) {
        V(retro_deinit)();
        error = "VICE didn't start";
        return false;
    }
    V(retro_set_controller_port_device)(0, RETRO_DEVICE_JOYPAD);
    V(retro_set_controller_port_device)(1, RETRO_DEVICE_JOYPAD);
    // asking for the timing also sets VICE's own: its clock doesn't run before that
    retro_system_av_info av {};
    V(retro_get_system_av_info)(&av);
    if (av.timing.fps > 0) m_fps = av.timing.fps;
    m_started = true;
    m_changed = false;
    return true;
}

void VICE_CORE::reset()
{
    m_keys.clear();
    m_down.clear();
    m_show80 = m_key80;
    if (m_started) V(retro_reset)();
}

void VICE_CORE::applyKeys()
{
    auto press = [](int code, int on) {
        if (code == 96) V(keyboard_set_keyarr_any)(-3, 0, on);
#ifdef VICE_C128
        else if (code == 98) V(keyboard_custom_key_set)(kCapsKey, on);
#endif
        else V(keyboard_set_keyarr_any)(code >> 3, code & 7, on);
    };
    for (int k : m_keys) {
        int code = k & 0xff;
        if (k & 0x100) {
            if (!m_down.count(code)) press(code, 1);
            m_down[code] = Key {};
        } else if (m_down.count(code)) m_down[code].up = true;
    }
    m_keys.clear();
    // the KERNAL looks at the keyboard once a frame: a quick tap has to last a few of them
    for (auto i = m_down.begin(); i != m_down.end();) {
        if (i->second.up && i->second.held >= 3) { press(i->first, 0); i = m_down.erase(i); }
        else { i->second.held++; ++i; }
    }
}

void VICE_CORE::runFrame()
{
    if (!m_loaded) return;
    std::string error;
    if (!m_started && !start(error)) { m_loaded = false; return; }
    applyKeys();
#ifdef VICE_C128
    // the KERNAL's own flag for the screen it writes to ($D7): when a program changes it, the other picture is shown
    if (auto* ram = static_cast<uint8_t*>(V(retro_get_memory_data)(RETRO_MEMORY_SYSTEM_RAM))) {
        // memory holds anything at power-up: the flag means something once the KERNAL has set its interrupt vector
        if (!m_kernalUp) m_kernalUp = ram[0x314] == 0x65 && ram[0x315] == 0xfa;
        bool c64 = V(mmu_is_c64config)() != 0;
        int now = c64 || !m_kernalUp ? -1 : ram[0xd7] >> 7;
        if (now >= 0 && now != m_mode80) m_show80 = now == 1;
        if (c64) m_show80 = false;
        m_mode80 = now;
        // some games draw their 80 columns themselves and only turn the 40-column picture off, to run at twice the
        // speed: when that stays off for a second with nothing loading, the other one is what there is to see
        bool off = !c64 && m_kernalUp && !(V(vicii_peek)(0xd011) & 0x10);
        if (off && !m_warp && !(mediaActivity() & 0xff)) {
            if (++m_vicOff == 50 && !m_show80) m_show80 = m_vic80 = true;
        } else if (!off) {
            if (m_vic80 && now != 1) m_show80 = m_key80;
            m_vicOff = 0;
            m_vic80 = false;
        }
    }
    if (m_show80 != (V(c128_vdc) != 0)) {
        V(set_vdc)(m_show80);                                   // this turns the 40/80 key as well: put that back
        V(resources_set_int)("C128ColumnKey", !m_key80);
    }
#endif
    V(retro_run)();
    m_warp = V(vsync_get_warp_mode)() != 0;
    // while VICE wants to hurry (a disk or tape is loading) run as many frames as fit before the next picture is due
    auto t0 = std::chrono::steady_clock::now();
    while (m_warp && std::chrono::steady_clock::now() - t0 < std::chrono::milliseconds(13)) {
        m_audio.clear();
        applyKeys();
        V(retro_run)();
        m_warp = V(vsync_get_warp_mode)() != 0;
    }
}

void VICE_CORE::keyEvent(int code, bool down)
{
#ifdef VICE_C128
    if (code == 97) { if (down) setOption(10, m_show80 ? 0 : 1); return; }
    if ((code >= 0 && code < 88) || code == 98 || code == 96) m_keys.push_back(code | (down ? 0x100 : 0));
    return;
#endif
#ifdef VICE_PET
    if (code >= 0 && code < 80) m_keys.push_back(code | (down ? 0x100 : 0));
    return;
#endif
    if ((code >= 0 && code < 64) || code == 96) m_keys.push_back(code | (down ? 0x100 : 0));
}

void VICE_CORE::setOption(int id, int value)
{
    switch (id) {
    case 0: opt("vice_joyport", value == 1 ? "1" : "2"); break;
    case 1:
        m_ntsc = value == 1;
        m_fps = m_ntsc ? 59.826 : 50.125;
#ifdef VICE_C128
        opt("vice_c128_model", m_ntsc ? "C128 NTSC" : "C128 PAL");
#elif defined(VICE_PLUS4)
        opt("vice_plus4_model", m_model ? (m_ntsc ? "PLUS4 NTSC" : "PLUS4 PAL") : m_ntsc ? "C16 NTSC" : "C16 PAL");
#elif defined(VICE_PET)
#else
        opt("vice_c64_model", m_ntsc ? "C64 NTSC" : "C64 PAL");
#endif
        break;
    case 2: opt("vice_jiffydos", value ? "enabled" : "disabled"); break;
    case 3: opt("vice_autoloadwarp", value ? "enabled" : "disabled"); break;
    case 4: opt("vice_sid_model", value ? "8580" : "6581"); break;
    case 5: opt("vice_drive_sound_emulation", value ? "20%" : "disabled"); break;
    case 6: if (m_started && value >= 0 && value <= 5) V(datasette_control)(0, value); break;
    case 7: opt("vice_floppy_write_protection", value ? "enabled" : "disabled"); break;
#ifdef VICE_C128
    case 8: opt("vice_c128_ram_expansion_unit", value ? "512kB" : "none"); break;
#else
    case 8: opt("vice_ram_expansion_unit", value ? "512kB" : "none"); break;
#endif
    case 9: if (m_started) V(drive_gcr_data_writeback_all)(); break;
#ifdef VICE_C128
    // the 40/80 DISPLAY key, and the monitor's switch with it
    case 10: opt("vice_c128_video_output", value ? "VDC" : "VICII"); m_show80 = m_key80 = value != 0; break;
    case 11: opt("vice_c128_go64", value ? "enabled" : "disabled"); break;
#endif
#ifdef VICE_PLUS4
    case 12: m_driveType = value; if (m_started) V(pp_drive_type) = m_drives & 8 && (value == 1551 || !(m_drives & 1)) ? 1551 : 1542; break;
#endif
#ifdef VICE_PET
    case 13: opt("vice_pet_external_palette", value == 1 ? "amber" : value == 2 ? "white" : "green"); break;
#endif
    default: break;
    }
}

// A disk goes into the emulated drive that reads it. Without that drive's ROM VICE reads the image itself (no
// copy protection or fast loaders then, but any format).
void VICE_CORE::pickDrive(const std::string& path)
{
    std::string p = path;
    if (ends(p, ".m3u")) {
        char line[1024] = "";
        if (FILE* f = fopen(p.c_str(), "r")) { if (fgets(line, sizeof line, f)) line[strcspn(line, "\r\n")] = 0; fclose(f); }
        p = line;
    }
#ifdef VICE_C128
    const int kOwnDrive = 2;   // the 1571 reads single-sided disks as well
#elif defined(VICE_PLUS4)
    const int kOwnDrive = 1 | 8;
#elif defined(VICE_PET)
    const int kOwnDrive = 16;
#else
    const int kOwnDrive = 1;
#endif
    int need = ends(p, ".d80") || ends(p, ".d82") ? 32 : ends(p, ".d81") ? 4 : ends(p, ".d71") || ends(p, ".g71") ? 2 : ends(p, ".d64") || ends(p, ".g64") || ends(p, ".x64") || ends(p, ".nib") ? kOwnDrive : 0;
    bool real = !need || (m_drives & need);
    opt("vice_drive_true_emulation", real ? "enabled" : "disabled");
    opt("vice_virtual_device_traps", real ? "disabled" : "enabled");
}

#ifdef VICE_PET
// most of the PET's tapes are kept as recordings
static std::string tapeOf(const std::string& path, const std::string& dir, std::string& error)
{
    if (!ends(path, ".wav")) return path;
    std::vector<uint8_t> w;
    if (FILE* f = fopen(path.c_str(), "rb")) {
        uint8_t buf[65536];
        for (size_t n; (n = fread(buf, 1, sizeof buf, f)) > 0 && w.size() < (200u << 20);) w.insert(w.end(), buf, buf + n);
        fclose(f);
    }
    auto tap = wavToTap(w, 3, 1000000.0);
    size_t slash = path.rfind('/');
    std::string name = slash == std::string::npos ? path : path.substr(slash + 1), out = dir + "/" + name.substr(0, name.size() - 4) + ".tap";
    if (tap.empty() || !writeFile(out, tap)) { error = "There's no PET tape in this recording"; return ""; }
    return out;
}
#endif

bool VICE_CORE::mediaInsert(int drive, const std::string& file, std::string& error)
{
    if (access(file.c_str(), R_OK) != 0) { error = "Can't read " + file; return false; }
#ifdef VICE_PET
    const std::string path = tapeOf(file, m_save, error);
    if (path.empty()) return false;
#else
    const std::string& path = file;
#endif
    if (drive == 0) {
        m_game = path;
        pickDrive(path);
        m_keys.clear();
        m_show80 = m_key80;
        m_mode80 = -1;
        m_kernalUp = false;
        if (!m_started) return true;
        V(keyboard_clear_keymatrix)();
        m_down.clear();
        retro_game_info info {};
        info.path = m_game.c_str();
        V(retro_unload_game)();
        if (!V(retro_load_game)(&info)) { error = "VICE couldn't open it"; return false; }
        return true;
    }
    if (!m_started && !start(error)) return false;
    if (drive == 1) {
        // through VICE's disk list, so that a save state knows which disk was in
        unsigned n = s_disks.get_num_images ? s_disks.get_num_images() : 0, at = n;
        char p[1024];
        for (unsigned i = 0; i < n; i++)
            if (s_disks.get_image_path(i, p, sizeof p) && path == p) at = i;
        if (at == n && s_disks.add_image_index) {
            retro_game_info info {};
            info.path = path.c_str();
            if (!s_disks.add_image_index() || !s_disks.replace_image_index(n, &info)) { error = "Too many disks"; return false; }
        }
        s_disks.set_eject_state(true);
        s_disks.set_image_index(at);
        s_disks.set_eject_state(false);
        return true;
    }
    if (drive == 2) {
        int r = ends(path, ".crt") ? V(cartridge_attach_image)(0, path.c_str())
            : ends(path, ".tap") || ends(path, ".t64") ? V(tape_image_attach)(1, path.c_str())
            : V(file_system_attach_disk)(8, 0, path.c_str());
        if (r < 0) { error = "VICE couldn't open it"; return false; }
        return true;
    }
    error = "No such drive";
    return false;
}

void VICE_CORE::mediaEject(int drive)
{
    if (drive == 0) m_game.clear();
    if (!m_started) return;
    if (drive == 0) {
        // everything out and the computer back at BASIC
        V(retro_unload_game)();
        V(retro_load_game)(nullptr);
    } else if (drive == 1) V(file_system_detach_disk)(8, 0);
}

int VICE_CORE::mediaActivity()
{
    if (!m_started) return 0;
    int a = (V(vice_led_state)[1] ? 1 : 0) | (m_warp ? 4 : 0);
    if (V(tape_enabled)) a |= 8 | (V(tape_motor) ? 2 : 0) | (V(tape_control) & 7) << 4 | (V(tape_counter) % 1000) << 8;
#ifdef VICE_C128
    a |= (V(c128_vdc) ? 1 << 18 : 0) | (V(mmu_is_c64config)() ? 1 << 19 : 0);
#endif
    return a;
}

bool VICE_CORE::env(unsigned cmd, void* data)
{
    VICE_CORE* c = s_core;
    switch (cmd) {
    case RETRO_ENVIRONMENT_GET_LOG_INTERFACE:
        static_cast<retro_log_callback*>(data)->log = logCb;
        return true;
    case RETRO_ENVIRONMENT_GET_PERF_INTERFACE:
        // VICE's clock; without it, it never draws a picture while it hurries
        static_cast<retro_perf_callback*>(data)->get_time_usec = [] {
            return retro_time_t(std::chrono::duration_cast<std::chrono::microseconds>(std::chrono::steady_clock::now().time_since_epoch()).count());
        };
        return true;
    case RETRO_ENVIRONMENT_SET_PIXEL_FORMAT: {
        auto f = *static_cast<retro_pixel_format*>(data);
        if (c) c->m_rgb565 = f == RETRO_PIXEL_FORMAT_RGB565;
        return f == RETRO_PIXEL_FORMAT_RGB565 || f == RETRO_PIXEL_FORMAT_XRGB8888;
    }
    case RETRO_ENVIRONMENT_GET_SYSTEM_DIRECTORY:
        *static_cast<const char**>(data) = c ? c->m_dir.c_str() : ".";
        return true;
    case RETRO_ENVIRONMENT_GET_SAVE_DIRECTORY:
        *static_cast<const char**>(data) = c ? c->m_save.c_str() : ".";
        return true;
    case RETRO_ENVIRONMENT_GET_CORE_OPTIONS_VERSION:
        *static_cast<unsigned*>(data) = 1;
        return true;
    case RETRO_ENVIRONMENT_SET_CORE_OPTIONS:
    case RETRO_ENVIRONMENT_SET_CORE_OPTIONS_INTL: {
        auto* o = cmd == RETRO_ENVIRONMENT_SET_CORE_OPTIONS ? static_cast<const retro_core_option_definition*>(data)
            : static_cast<const retro_core_options_intl*>(data)->us;
        // the core's own defaults under PocketPlug's choices
        for (; c && o && o->key; o++)
            if (!c->m_opts.count(o->key)) c->m_opts[o->key] = o->default_value ? o->default_value : o->values[0].value ? o->values[0].value : "";
        return true;
    }
    case RETRO_ENVIRONMENT_GET_VARIABLE: {
        auto* v = static_cast<retro_variable*>(data);
        v->value = nullptr;
        if (!c || !v->key) return false;
        auto it = c->m_opts.find(v->key);
        if (it != c->m_opts.end()) v->value = it->second.c_str();
        return v->value != nullptr;
    }
    case RETRO_ENVIRONMENT_GET_VARIABLE_UPDATE:
        *static_cast<bool*>(data) = c && c->m_changed;
        if (c) c->m_changed = false;
        return true;
    case RETRO_ENVIRONMENT_GET_DISK_CONTROL_INTERFACE_VERSION:
        *static_cast<unsigned*>(data) = 1;
        return true;
    case RETRO_ENVIRONMENT_SET_DISK_CONTROL_EXT_INTERFACE:
        s_disks = *static_cast<const retro_disk_control_ext_callback*>(data);
        return true;
    case RETRO_ENVIRONMENT_SET_SYSTEM_AV_INFO:
        if (c && static_cast<const retro_system_av_info*>(data)->timing.fps > 0) c->m_fps = static_cast<const retro_system_av_info*>(data)->timing.fps;
        return true;
    case RETRO_ENVIRONMENT_SET_SUPPORT_NO_GAME:
    case RETRO_ENVIRONMENT_SET_GEOMETRY:
    case RETRO_ENVIRONMENT_SET_MESSAGE:
    case RETRO_ENVIRONMENT_SET_CORE_OPTIONS_DISPLAY:
        return true;
    default:
        return false;
    }
}

void VICE_CORE::video(const void* data, unsigned width, unsigned height, size_t pitch)
{
    if (!s_core || !data || !width || !height) return;
    VICE_CORE& c = *s_core;
#ifdef VICE_C128
    // the VIC-II's 384 dots are drawn twice as wide, and every line of either picture twice
    const int sx = width <= kW / 2 ? 2 : 1, sy = 2;
#elif defined(VICE_PET)
    const int sx = width * 2 <= unsigned(kW) ? 2 : 1, sy = 2;
#else
    const int sx = 1, sy = 1;
#endif
    // dot for dot: NTSC's shorter picture is centred between black lines
    const int w = std::min<int>(int(width), kW / sx), h = std::min<int>(int(height), kH / sy);
    const int x0 = (kW - w * sx) / 2, y0 = (kH - h * sy) / 2;
    if (w * sx != kW || h * sy != kH) std::fill(c.m_frame.begin(), c.m_frame.end(), 0xff000000u);
    for (int y = 0; y < h; y++) {
        const uint8_t* row = static_cast<const uint8_t*>(data) + size_t(y) * pitch;
        uint32_t* dst = &c.m_frame[size_t(y * sy + y0) * kW + size_t(x0)];
        for (int x = 0; x < w; x++) {
            uint32_t v;
            if (c.m_rgb565) {
                uint32_t p = reinterpret_cast<const uint16_t*>(row)[x];
                uint32_t r = (p >> 11) & 31, g = (p >> 5) & 63, b = p & 31;
                v = 0xff000000u | ((r << 3 | r >> 2) << 16) | ((g << 2 | g >> 4) << 8) | (b << 3 | b >> 2);
            } else v = reinterpret_cast<const uint32_t*>(row)[x] | 0xff000000u;
            for (int i = 0; i < sx; i++) dst[x * sx + i] = v;
        }
        if (sy == 2) std::copy_n(dst, size_t(w * sx), dst + kW);
    }
}

size_t VICE_CORE::audioBatch(const int16_t* data, size_t frames)
{
    if (!s_core) return frames;
    auto& a = s_core->m_audio;
    for (size_t i = 0; i < frames; i++) a.push_back(int16_t((int(data[i * 2]) + data[i * 2 + 1]) / 2));
    if (a.size() > 96000) a.erase(a.begin(), a.end() - 9600);
    return frames;
}

void VICE_CORE::audioSample(int16_t l, int16_t r)
{
    int16_t s[2] = { l, r };
    audioBatch(s, 1);
}

size_t VICE_CORE::readAudio(int16_t* out, size_t maxSamples)
{
    size_t n = std::min(maxSamples, m_audio.size());
    std::copy_n(m_audio.begin(), n, out);
    m_audio.erase(m_audio.begin(), m_audio.begin() + long(n));
    return n;
}

void VICE_CORE::inputPoll() {}

int16_t VICE_CORE::inputState(unsigned port, unsigned device, unsigned index, unsigned id)
{
    (void)index;
    if (!s_core || port > 1 || device != RETRO_DEVICE_JOYPAD) return 0;
    uint32_t in = s_core->m_inputs >> (port * 8);
    switch (id) {
    case RETRO_DEVICE_ID_JOYPAD_UP: return in & 1;
    case RETRO_DEVICE_ID_JOYPAD_DOWN: return (in >> 1) & 1;
    case RETRO_DEVICE_ID_JOYPAD_LEFT: return (in >> 2) & 1;
    case RETRO_DEVICE_ID_JOYPAD_RIGHT: return (in >> 3) & 1;
    case RETRO_DEVICE_ID_JOYPAD_B: return (in >> 4) & 1;
    case RETRO_DEVICE_ID_JOYPAD_A: return (in >> 5) & 1;
    default: return 0;
    }
}

void VICE_CORE::memory(std::vector<MemRegion>& out)
{
    if (!m_started) return;
    auto* ram = static_cast<uint8_t*>(V(retro_get_memory_data)(RETRO_MEMORY_SYSTEM_RAM));
    size_t size = V(retro_get_memory_size)(RETRO_MEMORY_SYSTEM_RAM);
    if (ram && size) out.push_back({ "ram", ram, size });
}

bool VICE_CORE::saveState(std::vector<uint8_t>& out)
{
    if (!m_started) return false;
    size_t n = V(retro_serialize_size)();
    if (!n) return false;
    out.resize(n);
    return V(retro_serialize)(out.data(), n);
}

bool VICE_CORE::loadState(const std::vector<uint8_t>& in)
{
    if (!m_started || in.empty()) return false;
    if (!V(retro_unserialize)(in.data(), in.size())) return false;
#ifdef VICE_C128
    V(set_vdc)(m_show80);   // draws all of it again
    V(resources_set_int)("C128ColumnKey", !m_key80);
#endif
#ifdef VICE_PET
    V(log_resources_set_int)("CrtcExternalPalette", 0);   // the state brings VICE's own colours with it
    V(log_resources_set_int)("CrtcExternalPalette", 1);
#endif
    return true;
}
