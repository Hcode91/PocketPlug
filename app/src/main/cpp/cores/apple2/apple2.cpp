// PocketPlug - Apple II family, on AppleWin (see apple2.h)
// SPDX-License-Identifier: GPL-2.0-or-later

#include "apple2.h"
#include "../../third_party/applewin/pp/aw_rename.h"
#include "../../third_party/applewin/source/frontends/libretro/libretro-common/include/libretro.h"
#include "../../third_party/applewin/pp/apple2roms_data.h"
#include "../../third_party/applewin/resource/resource.h"
#include "../../third_party/applewin/pp/aw_pocketplug.h"
#include <algorithm>
#include <cstdarg>
#include <cstdio>
#include <cstdlib>
#include <cstring>
#include <map>
#include <unistd.h>

// the ROM table AppleWin reads its firmware from (declared in pp/apple2roms_data.h)
namespace apple2roms
{
    std::map<uint32_t, std::pair<const unsigned char *, unsigned int>> data;
}

namespace {
Apple2Core* s_core = nullptr;
std::map<std::string, std::string> s_vars;
bool s_varsChanged = false;

void logCb(enum retro_log_level level, const char* fmt, ...)
{
    if (!getenv("AWLOG")) { (void)level; (void)fmt; return; }
    va_list ap; va_start(ap, fmt); vfprintf(stderr, fmt, ap); va_end(ap);
}

const RomFile* findRom(const std::vector<RomFile>& roms, const char* name)
{
    for (auto& r : roms) if (r.name == name) return &r;
    return nullptr;
}
}

Apple2Core::Apple2Core()
{
    m_frame.assign(size_t(m_w) * m_h, 0xff000000u);
}

Apple2Core::~Apple2Core()
{
    if (m_loaded) { aw_retro_unload_game(); aw_retro_deinit(); }
    if (s_core == this) s_core = nullptr;
    apple2roms::data.clear();
}

bool Apple2Core::load(const std::vector<RomFile>& roms, std::string& error)
{
    // the //e (enhanced) firmware: CD ROM then EF ROM = AppleWin's 16 KB Apple2e_Enhanced.rom
    const RomFile* cd = findRom(roms, "342-0304-a.e10");
    const RomFile* ef = findRom(roms, "342-0303-a.e8");
    const RomFile* chr = findRom(roms, "342-0265-a.chr");
    const RomFile* p5 = findRom(roms, "341-0027-a.p5");
    if (!cd || !ef || !chr || !p5 || cd->data.size() != 0x2000 || ef->data.size() != 0x2000 || chr->data.size() != 0x1000 || p5->data.size() != 0x100) {
        error = "Missing the Apple //e ROMs (342-0304-a.e10, 342-0303-a.e8, 342-0265-a.chr) or the Disk II PROM (341-0027-a.p5)";
        return false;
    }
    m_romMain = cd->data;
    m_romMain.insert(m_romMain.end(), ef->data.begin(), ef->data.end());
    m_romVideo = chr->data;
    m_romDisk = p5->data;
    apple2roms::data.clear();
    apple2roms::data[IDR_APPLE2E_ENHANCED_ROM] = { m_romMain.data(), unsigned(m_romMain.size()) };
    apple2roms::data[IDR_APPLE2E_ENHANCED_VIDEO_ROM] = { m_romVideo.data(), unsigned(m_romVideo.size()) };
    apple2roms::data[IDR_DISK2_16SECTOR_FW] = { m_romDisk.data(), unsigned(m_romDisk.size()) };
    return start(error);
}

bool Apple2Core::start(std::string& error)
{
    if (m_loaded) { aw_retro_unload_game(); aw_retro_deinit(); m_loaded = false; }
    s_core = this;
    s_vars["applewin_machine"] = "Apple //e (enhanced)";
    s_vars["applewin_video_mode"] = m_videoMode;
    // AppleWin keeps a few files (its settings) in the save directory
    // (the app points TMPDIR at its cache folder; AppleWin's save states go through a temporary file too)
    char cwd[512];
    const char* tmp = getenv("TMPDIR");
    m_saveDir = tmp && *tmp ? tmp : getcwd(cwd, sizeof cwd) ? cwd : ".";
    aw_retro_set_environment(&Apple2Core::env);
    aw_retro_set_video_refresh(&Apple2Core::video);
    aw_retro_set_audio_sample(&Apple2Core::audioSample);
    aw_retro_set_audio_sample_batch(&Apple2Core::audioBatch);
    aw_retro_set_input_poll(&Apple2Core::inputPoll);
    aw_retro_set_input_state(&Apple2Core::inputState);
    aw_retro_init();
    m_mem.clear();
    if (!aw_retro_load_game(nullptr)) {
        aw_retro_deinit();
        error = "AppleWin didn't start (check the ROM files)";
        return false;
    }
    aw_retro_set_controller_port_device(0, RETRO_DEVICE_JOYPAD);
    retro_system_av_info av = {};
    aw_retro_get_system_av_info(&av);
    m_w = int(av.geometry.base_width); m_h = int(av.geometry.base_height);
    m_rate = int(av.timing.sample_rate + 0.5);
    m_frame.assign(size_t(m_w) * m_h, 0xff000000u);
    m_loaded = true;
    return true;
}

bool Apple2Core::env(unsigned cmd, void* data)
{
    switch (cmd) {
    case RETRO_ENVIRONMENT_GET_LOG_INTERFACE:
        static_cast<retro_log_callback*>(data)->log = logCb;
        return true;
    case RETRO_ENVIRONMENT_SET_PIXEL_FORMAT:
        return *static_cast<retro_pixel_format*>(data) == RETRO_PIXEL_FORMAT_XRGB8888;
    case RETRO_ENVIRONMENT_GET_INPUT_BITMASKS:
        return true;
    case RETRO_ENVIRONMENT_SET_KEYBOARD_CALLBACK:   // keys go straight into AppleWin's buffer instead
        return true;
    case RETRO_ENVIRONMENT_GET_SAVE_DIRECTORY:
    case RETRO_ENVIRONMENT_GET_SYSTEM_DIRECTORY:
        *static_cast<const char**>(data) = s_core ? s_core->m_saveDir.c_str() : ".";
        return true;
    case RETRO_ENVIRONMENT_GET_VARIABLE: {
        auto* v = static_cast<retro_variable*>(data);
        auto it = s_vars.find(v->key ? v->key : "");
        v->value = it == s_vars.end() ? nullptr : it->second.c_str();
        return v->value != nullptr;
    }
    case RETRO_ENVIRONMENT_GET_VARIABLE_UPDATE:
        *static_cast<bool*>(data) = s_varsChanged;
        s_varsChanged = false;
        return true;
    case RETRO_ENVIRONMENT_GET_CORE_OPTIONS_VERSION:
        *static_cast<unsigned*>(data) = 0;   // use plain SET_VARIABLES
        return true;
    case RETRO_ENVIRONMENT_SET_MEMORY_MAPS:
        if (s_core) {
            auto* mm = static_cast<retro_memory_map*>(data);
            s_core->m_mem.clear();
            for (unsigned i = 0; i < mm->num_descriptors; i++) {
                const retro_memory_descriptor& d = mm->descriptors[i];
                s_core->m_mem.push_back({ i == 0 ? "ram" : i == 1 ? "aux" : "mem" + std::to_string(i), static_cast<const uint8_t*>(d.ptr), d.len });
            }
        }
        return true;
    case RETRO_ENVIRONMENT_SET_VARIABLES:
    case RETRO_ENVIRONMENT_SET_CONTROLLER_INFO:
    case RETRO_ENVIRONMENT_SET_INPUT_DESCRIPTORS:
    case RETRO_ENVIRONMENT_SET_SUPPORT_ACHIEVEMENTS:
    case RETRO_ENVIRONMENT_SET_SUPPORT_NO_GAME:
    case RETRO_ENVIRONMENT_SET_MESSAGE:
        return true;
    default:
        return false;
    }
}

void Apple2Core::video(const void* data, unsigned width, unsigned height, size_t pitch)
{
    if (!s_core || !data) return;
    Apple2Core& c = *s_core;
    unsigned w = std::min<unsigned>(width, unsigned(c.m_w)), h = std::min<unsigned>(height, unsigned(c.m_h));
    for (unsigned y = 0; y < h; y++) {
        const uint32_t* src = reinterpret_cast<const uint32_t*>(static_cast<const uint8_t*>(data) + y * pitch);
        uint32_t* dst = &c.m_frame[size_t(y) * c.m_w];
        for (unsigned x = 0; x < w; x++) dst[x] = src[x] | 0xff000000u;
    }
}

size_t Apple2Core::audioBatch(const int16_t* data, size_t frames)
{
    if (!s_core) return frames;
    auto& a = s_core->m_audio;
    for (size_t i = 0; i < frames; i++) a.push_back(int16_t((int(data[i * 2]) + data[i * 2 + 1]) / 2));
    if (a.size() > 44100) a.erase(a.begin(), a.end() - 4410);
    return frames;
}

void Apple2Core::audioSample(int16_t l, int16_t r)
{
    int16_t s[2] = { l, r };
    audioBatch(s, 1);
}

void Apple2Core::inputPoll() {}

int16_t Apple2Core::inputState(unsigned port, unsigned device, unsigned index, unsigned id)
{
    if (!s_core || port != 0) return 0;
    const Apple2Core& c = *s_core;
    uint32_t in = c.m_inputs;
    if (device == RETRO_DEVICE_JOYPAD) {
        int16_t mask = 0;
        if (in & 0x01) mask |= 1 << RETRO_DEVICE_ID_JOYPAD_UP;
        if (in & 0x02) mask |= 1 << RETRO_DEVICE_ID_JOYPAD_DOWN;
        if (in & 0x04) mask |= 1 << RETRO_DEVICE_ID_JOYPAD_LEFT;
        if (in & 0x08) mask |= 1 << RETRO_DEVICE_ID_JOYPAD_RIGHT;
        if (in & 0x10) mask |= 1 << RETRO_DEVICE_ID_JOYPAD_A;
        if (in & 0x20) mask |= 1 << RETRO_DEVICE_ID_JOYPAD_B;
        if (id == RETRO_DEVICE_ID_JOYPAD_MASK) return mask;
        return (mask >> id) & 1;
    }
    return 0;
}

void Apple2Core::keyEvent(int code, bool down)
{
    if (!m_loaded) return;
    // 0x00-0x7f: the character the //e keyboard sends (letters upper or lower case, CTRL+key as 0x01-0x1a,
    // the arrows as 0x08 0x15 0x0b 0x0a); 0x80: CTRL+RESET; 0x81 / 0x82: the Open / Solid Apple keys (held)
    if (code < 0x80) { if (down) aw_pp_key((unsigned char)code); return; }
    if (code == 0x80) { if (down) aw_pp_ctrl_reset(); return; }
    if (code == 0x81 || code == 0x82) aw_pp_apple_key(code == 0x82, down);
}

void Apple2Core::setOption(int id, int value)
{
    // 0: the monitor
    static const char* modes[] = { "Color (Composite Idealized)", "Color (RGB Card/Monitor)", "Color (Composite Monitor)", "Color TV",
        "B&W TV", "Monochrome (Amber)", "Monochrome (Green)", "Monochrome (White)" };
    if (id == 0 && value >= 0 && value < 8 && m_videoMode != modes[value]) {
        m_videoMode = modes[value];
        s_vars["applewin_video_mode"] = m_videoMode;
        s_varsChanged = true;   // picked up on the next frame, no restart
    }
}

void Apple2Core::reset()
{
    if (!m_loaded) return;
    aw_retro_reset();
    for (int d = 0; d < 2; d++) if (!m_disks[d].empty()) aw_pp_insert(d, m_disks[d].c_str());
}

void Apple2Core::runFrame()
{
    if (m_loaded) aw_retro_run();
}

size_t Apple2Core::readAudio(int16_t* out, size_t maxSamples)
{
    size_t n = std::min(maxSamples, m_audio.size());
    std::memcpy(out, m_audio.data(), n * sizeof(int16_t));
    m_audio.erase(m_audio.begin(), m_audio.begin() + long(n));
    return n;
}

bool Apple2Core::mediaInsert(int drive, const std::string& spec, std::string& error)
{
    // "path" puts a disk in drive 1 / 2; "path|boot" (drive 1) also restarts the machine to boot it
    if (drive != 0 && drive != 1) { error = "The Disk II has two drives"; return false; }
    std::string path = spec;
    bool boot = false;
    if (path.size() > 5 && path.compare(path.size() - 5, 5, "|boot") == 0) { boot = true; path.resize(path.size() - 5); }
    if (!m_loaded) { error = "Not running"; return false; }
    if (!aw_pp_insert(drive, path.c_str())) { error = "Not a disk image AppleWin can open (.dsk .do .po .nib .woz)"; return false; }
    m_disks[drive] = path;
    if (boot) {
        aw_retro_reset();
        // the restart builds a new machine: put the disks back
        for (int d = 0; d < 2; d++) if (!m_disks[d].empty()) aw_pp_insert(d, m_disks[d].c_str());
    }
    return true;
}

void Apple2Core::mediaEject(int drive)
{
    if (drive != 0 && drive != 1) return;
    m_disks[drive].clear();
    if (m_loaded) aw_pp_eject(drive);
}

int Apple2Core::mediaActivity()
{
    return m_loaded ? aw_pp_light() : 0;
}

void Apple2Core::memory(std::vector<MemRegion>& out)
{
    for (auto& m : m_mem) out.push_back(m);
}

bool Apple2Core::saveState(std::vector<uint8_t>& out)
{
    if (!m_loaded) return false;
    size_t n = aw_retro_serialize_size();
    if (!n) return false;
    out.assign(n, 0);
    return aw_retro_serialize(out.data(), n);
}

bool Apple2Core::loadState(const std::vector<uint8_t>& in)
{
    return m_loaded && aw_retro_unserialize(in.data(), in.size());
}
