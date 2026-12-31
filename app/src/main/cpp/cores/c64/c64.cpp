// PocketPlug - Commodore 64, on VICE (see c64.h)
// SPDX-License-Identifier: GPL-2.0-or-later

#include "c64.h"
#include "../../third_party/vice_c64/pp/vc64_api.h"
#include "../../third_party/vice_dtv/libretro-common/include/libretro.h"
#include <algorithm>
#include <chrono>
#include <cstdarg>
#include <cstdio>
#include <cstdlib>
#include <cstring>
#include <sys/stat.h>
#include <unistd.h>

// a few of VICE's own functions, under their vc64_ names
extern "C" {
void vc64_keyboard_set_keyarr_any(int row, int col, int value);
void vc64_keyboard_clear_keymatrix(void);
int vc64_vsync_get_warp_mode(void);
void vc64_drive_gcr_data_writeback_all(void);
void vc64_datasette_control(int port, int command);
int vc64_cartridge_attach_image(int type, const char* filename);
void vc64_cartridge_detach_image(int type);
int vc64_tape_image_attach(unsigned int unit, const char* name);
int vc64_tape_image_detach(unsigned int unit);
int vc64_file_system_attach_disk(unsigned int unit, unsigned int drive, const char* filename);
void vc64_file_system_detach_disk(unsigned int unit, unsigned int drive);
extern unsigned int vc64_vice_led_state[];
extern int vc64_tape_enabled;
extern int vc64_tape_motor;
extern int vc64_tape_control;
extern int vc64_tape_counter;
}

namespace {
C64Core* s_core = nullptr;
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

C64Core::C64Core()
{
    m_frame.assign(size_t(kW) * kH, 0xff000000u);
}

C64Core::~C64Core()
{
    if (m_started) { vc64_retro_unload_game(); vc64_retro_deinit(); }
    if (s_core == this) s_core = nullptr;
}

bool C64Core::load(const std::vector<RomFile>& roms, std::string& error)
{
    std::map<std::string, const std::vector<uint8_t>*> f;
    for (auto& r : roms) f[r.name] = &r.data;
    auto has = [&](const char* n, size_t size) { auto i = f.find(n); return i != f.end() && i->second->size() == size; };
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
    unlink((m_dir + "/vice/vicerc").c_str());
    auto join = [&](const char* a, const char* b) { auto v = *f[a]; v.insert(v.end(), f[b]->begin(), f[b]->end()); return v; };
    const std::string c = m_dir + "/vice/C64/", d = m_dir + "/vice/DRIVES/", v = m_dir + "/vice/";
    auto dos = join("325302-01.uab4", "901229-05 ae.uab5");
    bool ok = writeFile(c + "basic-901226-01.bin", *f["901226-01.u3"]) && writeFile(c + "kernal-901227-03.bin", *f["901227-03.u4"])
        && writeFile(c + "chargen-901225-01.bin", *f["901225-01.u5"])
        // the 1541 and the 1541-II run each other's DOS
        && writeFile(d + "dos1541-325302-01+901229-05.bin", dos) && writeFile(d + "dos1541ii-251968-03.bin", dos);
    for (auto n : { "JiffyDOS_C64.bin", "JiffyDOS_1541-II.bin" }) unlink((v + n).c_str());
    if (ok && has("jiffydos c64.u4", 0x2000) && has("jiffydos 1541.uab5", 0x2000))
        ok = writeFile(v + "JiffyDOS_C64.bin", *f["jiffydos c64.u4"]) && writeFile(v + "JiffyDOS_1541-II.bin", join("325302-01.uab4", "jiffydos 1541.uab5"));
    if (!ok) { error = "Couldn't write the ROM files"; return false; }

    opt("vice_statusbar", "bottom");
    opt("vice_statusbar_startup", "disabled");
    opt("vice_statusbar_messages", "disabled");
    opt("vice_crop", "disabled");
    opt("vice_joyport", "2");
    opt("vice_c64_model", "C64 PAL");
    opt("vice_autoloadwarp", "enabled");
    opt("vice_drive_true_emulation", "enabled");
    opt("vice_drive_sound_emulation", "20%");
    opt("vice_gfx_colors", "24bit");
    opt("vice_resid_sampling", "fast");
    opt("vice_external_palette", "colodore");
    m_changed = false;
    m_loaded = true;
    return true;
}

void C64Core::opt(const char* key, const char* value)
{
    m_opts[key] = value;
    m_changed = true;
}

// VICE starts with the first frame, so that a game put in before that is the one it starts with
bool C64Core::start(std::string& error)
{
    if (m_started) return true;
    s_core = this;
    vc64_retro_set_environment(&C64Core::env);
    vc64_retro_set_video_refresh(&C64Core::video);
    vc64_retro_set_audio_sample(&C64Core::audioSample);
    vc64_retro_set_audio_sample_batch(&C64Core::audioBatch);
    vc64_retro_set_input_poll(&C64Core::inputPoll);
    vc64_retro_set_input_state(&C64Core::inputState);
    vc64_retro_init();
    retro_game_info info {};
    info.path = m_game.c_str();
    if (!vc64_retro_load_game(m_game.empty() ? nullptr : &info)) {
        vc64_retro_deinit();
        error = "VICE didn't start";
        return false;
    }
    vc64_retro_set_controller_port_device(0, RETRO_DEVICE_JOYPAD);
    vc64_retro_set_controller_port_device(1, RETRO_DEVICE_JOYPAD);
    // asking for the timing also sets VICE's own: its clock doesn't run before that
    retro_system_av_info av {};
    vc64_retro_get_system_av_info(&av);
    if (av.timing.fps > 0) m_fps = av.timing.fps;
    m_started = true;
    m_changed = false;
    return true;
}

void C64Core::reset()
{
    m_keys.clear();
    m_down.clear();
    if (m_started) vc64_retro_reset();
}

void C64Core::applyKeys()
{
    auto press = [](int code, int on) {
        if (code == 64) vc64_keyboard_set_keyarr_any(-3, 0, on);
        else vc64_keyboard_set_keyarr_any(code >> 3, code & 7, on);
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

void C64Core::runFrame()
{
    if (!m_loaded) return;
    std::string error;
    if (!m_started && !start(error)) { m_loaded = false; return; }
    applyKeys();
    vc64_retro_run();
    m_warp = vc64_vsync_get_warp_mode() != 0;
    // while VICE wants to hurry (a disk or tape is loading) run as many frames as fit before the next picture is due
    auto t0 = std::chrono::steady_clock::now();
    while (m_warp && std::chrono::steady_clock::now() - t0 < std::chrono::milliseconds(13)) {
        m_audio.clear();
        applyKeys();
        vc64_retro_run();
        m_warp = vc64_vsync_get_warp_mode() != 0;
    }
}

void C64Core::keyEvent(int code, bool down)
{
    if (code >= 0 && code <= 64) m_keys.push_back(code | (down ? 0x100 : 0));
}

void C64Core::setOption(int id, int value)
{
    switch (id) {
    case 0: opt("vice_joyport", value == 1 ? "1" : "2"); break;
    case 1:
        m_ntsc = value == 1;
        m_fps = m_ntsc ? 59.826 : 50.125;
        opt("vice_c64_model", m_ntsc ? "C64 NTSC" : "C64 PAL");
        break;
    case 2: opt("vice_jiffydos", value ? "enabled" : "disabled"); break;
    case 3: opt("vice_autoloadwarp", value ? "enabled" : "disabled"); break;
    case 4: opt("vice_sid_model", value ? "8580" : "6581"); break;
    case 5: opt("vice_drive_sound_emulation", value ? "20%" : "disabled"); break;
    case 6: if (m_started && value >= 0 && value <= 5) vc64_datasette_control(0, value); break;
    case 7: opt("vice_floppy_write_protection", value ? "enabled" : "disabled"); break;
    case 8: opt("vice_ram_expansion_unit", value ? "512kB" : "none"); break;
    case 9: if (m_started) vc64_drive_gcr_data_writeback_all(); break;
    default: break;
    }
}

bool C64Core::mediaInsert(int drive, const std::string& path, std::string& error)
{
    if (access(path.c_str(), R_OK) != 0) { error = "Can't read " + path; return false; }
    if (drive == 0) {
        m_game = path;
        m_keys.clear();
        if (!m_started) return true;
        vc64_keyboard_clear_keymatrix();
        m_down.clear();
        retro_game_info info {};
        info.path = m_game.c_str();
        vc64_retro_unload_game();
        if (!vc64_retro_load_game(&info)) { error = "VICE couldn't open it"; return false; }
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
        int r = ends(path, ".crt") ? vc64_cartridge_attach_image(0, path.c_str())
            : ends(path, ".tap") || ends(path, ".t64") ? vc64_tape_image_attach(1, path.c_str())
            : vc64_file_system_attach_disk(8, 0, path.c_str());
        if (r < 0) { error = "VICE couldn't open it"; return false; }
        return true;
    }
    error = "No such drive";
    return false;
}

void C64Core::mediaEject(int drive)
{
    if (drive == 0) m_game.clear();
    if (!m_started) return;
    if (drive == 0) {
        // everything out and the computer back at BASIC
        vc64_retro_unload_game();
        vc64_retro_load_game(nullptr);
    } else if (drive == 1) vc64_file_system_detach_disk(8, 0);
}

int C64Core::mediaActivity()
{
    if (!m_started) return 0;
    int a = (vc64_vice_led_state[1] ? 1 : 0) | (m_warp ? 4 : 0);
    if (vc64_tape_enabled) a |= 8 | (vc64_tape_motor ? 2 : 0) | (vc64_tape_control & 7) << 4 | (vc64_tape_counter % 1000) << 8;
    return a;
}

bool C64Core::env(unsigned cmd, void* data)
{
    C64Core* c = s_core;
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

void C64Core::video(const void* data, unsigned width, unsigned height, size_t pitch)
{
    if (!s_core || !data || !width || !height) return;
    C64Core& c = *s_core;
    // dot for dot: NTSC's shorter picture is centred between black lines
    const int w = std::min<int>(int(width), kW), h = std::min<int>(int(height), kH);
    const int x0 = (kW - w) / 2, y0 = (kH - h) / 2;
    if (w != kW || h != kH) std::fill(c.m_frame.begin(), c.m_frame.end(), 0xff000000u);
    for (int y = 0; y < h; y++) {
        const uint8_t* row = static_cast<const uint8_t*>(data) + size_t(y) * pitch;
        uint32_t* dst = &c.m_frame[size_t(y + y0) * kW + size_t(x0)];
        if (c.m_rgb565) for (int x = 0; x < w; x++) {
            uint32_t p = reinterpret_cast<const uint16_t*>(row)[x];
            uint32_t r = (p >> 11) & 31, g = (p >> 5) & 63, b = p & 31;
            dst[x] = 0xff000000u | ((r << 3 | r >> 2) << 16) | ((g << 2 | g >> 4) << 8) | (b << 3 | b >> 2);
        } else for (int x = 0; x < w; x++) dst[x] = reinterpret_cast<const uint32_t*>(row)[x] | 0xff000000u;
    }
}

size_t C64Core::audioBatch(const int16_t* data, size_t frames)
{
    if (!s_core) return frames;
    auto& a = s_core->m_audio;
    for (size_t i = 0; i < frames; i++) a.push_back(int16_t((int(data[i * 2]) + data[i * 2 + 1]) / 2));
    if (a.size() > 96000) a.erase(a.begin(), a.end() - 9600);
    return frames;
}

void C64Core::audioSample(int16_t l, int16_t r)
{
    int16_t s[2] = { l, r };
    audioBatch(s, 1);
}

size_t C64Core::readAudio(int16_t* out, size_t maxSamples)
{
    size_t n = std::min(maxSamples, m_audio.size());
    std::copy_n(m_audio.begin(), n, out);
    m_audio.erase(m_audio.begin(), m_audio.begin() + long(n));
    return n;
}

void C64Core::inputPoll() {}

int16_t C64Core::inputState(unsigned port, unsigned device, unsigned index, unsigned id)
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

void C64Core::memory(std::vector<MemRegion>& out)
{
    if (!m_started) return;
    auto* ram = static_cast<uint8_t*>(vc64_retro_get_memory_data(RETRO_MEMORY_SYSTEM_RAM));
    size_t size = vc64_retro_get_memory_size(RETRO_MEMORY_SYSTEM_RAM);
    if (ram && size) out.push_back({ "ram", ram, size });
}

bool C64Core::saveState(std::vector<uint8_t>& out)
{
    if (!m_started) return false;
    size_t n = vc64_retro_serialize_size();
    if (!n) return false;
    out.resize(n);
    return vc64_retro_serialize(out.data(), n);
}

bool C64Core::loadState(const std::vector<uint8_t>& in)
{
    if (!m_started || in.empty()) return false;
    return vc64_retro_unserialize(in.data(), in.size());
}
