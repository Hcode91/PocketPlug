// PocketPlug - Commodore 64 Direct-to-TV, on VICE (see c64dtv.h)
// SPDX-License-Identifier: GPL-2.0-or-later

#include "c64dtv.h"
#include "../../third_party/vice_dtv/pp/vdtv_api.h"
#include "../../third_party/vice_dtv/libretro-common/include/libretro.h"
#include <algorithm>
#include <cstdarg>
#include <cstdio>
#include <cstdlib>
#include <cstring>
#include <map>
#include <sys/stat.h>
#include <unistd.h>

namespace {
C64DtvCore* s_core = nullptr;
std::map<std::string, std::string> s_opts;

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
    (void)level; (void)fmt;   // VICE's log isn't shown anywhere
}

// The core's own defaults, then PocketPlug's choices on top
void takeDefaults(const retro_core_option_definition* o)
{
    for (; o && o->key; o++)
        if (!s_opts.count(o->key)) s_opts[o->key] = o->default_value ? o->default_value : o->values[0].value ? o->values[0].value : "";
}
}

C64DtvCore::C64DtvCore()
{
    m_frame.assign(size_t(kW) * kH, 0xff000000u);
}

C64DtvCore::~C64DtvCore()
{
    if (m_loaded) { vdtv_retro_unload_game(); vdtv_retro_deinit(); }
    if (s_core == this) s_core = nullptr;
}

bool C64DtvCore::load(const std::vector<RomFile>& roms, std::string& error)
{
    const RomFile* flash = nullptr;
    for (auto& r : roms) if (r.name == "flash.u2") flash = &r;
    if (!flash || flash->data.size() != 0x200000) { error = "Missing the C64 DTV flash (flash.u2, 2 MB)"; return false; }
    m_dir = cacheDir() + "/c64dtv";
    m_save = m_dir + "/save";
    mkdirs(m_dir + "/vice/C64DTV");
    mkdirs(m_save);
    unlink((m_dir + "/vice/vicerc").c_str());
    if (!writeFile(m_dir + "/vice/C64DTV/dtvrom.bin", flash->data)) { error = "Couldn't write the flash image"; return false; }

    s_core = this;
    s_opts.clear();
    vdtv_retro_set_environment(&C64DtvCore::env);
    vdtv_retro_set_video_refresh(&C64DtvCore::video);
    vdtv_retro_set_audio_sample(&C64DtvCore::audioSample);
    vdtv_retro_set_audio_sample_batch(&C64DtvCore::audioBatch);
    vdtv_retro_set_input_poll(&C64DtvCore::inputPoll);
    vdtv_retro_set_input_state(&C64DtvCore::inputState);
    vdtv_retro_init();
    if (!vdtv_retro_load_game(nullptr)) {
        vdtv_retro_deinit();
        error = "VICE didn't start";
        return false;
    }
    vdtv_retro_set_controller_port_device(0, RETRO_DEVICE_JOYPAD);
    vdtv_retro_set_controller_port_device(1, RETRO_DEVICE_JOYPAD);
    retro_system_av_info av {};
    vdtv_retro_get_system_av_info(&av);
    if (av.timing.sample_rate > 0) m_rate = int(av.timing.sample_rate + 0.5);
    if (av.timing.fps > 0) m_fps = av.timing.fps;
    m_loaded = true;
    return true;
}

void C64DtvCore::reset()
{
    if (m_loaded) vdtv_retro_reset();
}

void C64DtvCore::runFrame()
{
    if (m_loaded) vdtv_retro_run();
}

bool C64DtvCore::env(unsigned cmd, void* data)
{
    switch (cmd) {
    case RETRO_ENVIRONMENT_GET_LOG_INTERFACE:
        static_cast<retro_log_callback*>(data)->log = logCb;
        return true;
    case RETRO_ENVIRONMENT_SET_PIXEL_FORMAT: {
        auto f = *static_cast<retro_pixel_format*>(data);
        if (s_core) s_core->m_rgb565 = f == RETRO_PIXEL_FORMAT_RGB565;
        return f == RETRO_PIXEL_FORMAT_RGB565 || f == RETRO_PIXEL_FORMAT_XRGB8888;
    }
    case RETRO_ENVIRONMENT_GET_SYSTEM_DIRECTORY:
        *static_cast<const char**>(data) = s_core ? s_core->m_dir.c_str() : ".";
        return true;
    case RETRO_ENVIRONMENT_GET_SAVE_DIRECTORY:
        *static_cast<const char**>(data) = s_core ? s_core->m_save.c_str() : ".";
        return true;
    case RETRO_ENVIRONMENT_GET_CORE_OPTIONS_VERSION:
        *static_cast<unsigned*>(data) = 1;
        return true;
    case RETRO_ENVIRONMENT_SET_CORE_OPTIONS:
        takeDefaults(static_cast<const retro_core_option_definition*>(data));
        return true;
    case RETRO_ENVIRONMENT_SET_CORE_OPTIONS_INTL:
        takeDefaults(static_cast<const retro_core_options_intl*>(data)->us);
        return true;
    case RETRO_ENVIRONMENT_GET_VARIABLE: {
        auto* v = static_cast<retro_variable*>(data);
        auto it = s_opts.find(v->key ? v->key : "");
        v->value = it == s_opts.end() ? nullptr : it->second.c_str();
        return v->value != nullptr;
    }
    case RETRO_ENVIRONMENT_GET_VARIABLE_UPDATE:
        *static_cast<bool*>(data) = false;
        return true;
    case RETRO_ENVIRONMENT_SET_SUPPORT_NO_GAME:
    case RETRO_ENVIRONMENT_SET_GEOMETRY:
    case RETRO_ENVIRONMENT_SET_SYSTEM_AV_INFO:
    case RETRO_ENVIRONMENT_SET_MESSAGE:
    case RETRO_ENVIRONMENT_SET_CORE_OPTIONS_DISPLAY:
        return true;
    default:
        return false;
    }
}

void C64DtvCore::video(const void* data, unsigned width, unsigned height, size_t pitch)
{
    if (!s_core || !data || !width || !height) return;
    C64DtvCore& c = *s_core;
    const uint8_t* base = static_cast<const uint8_t*>(data);
    for (int y = 0; y < kH; y++) {
        const uint8_t* row = base + size_t(unsigned(y) * height / kH) * pitch;
        uint32_t* dst = &c.m_frame[size_t(y) * kW];
        for (int x = 0; x < kW; x++) {
            unsigned sx = unsigned(x) * width / kW;
            if (c.m_rgb565) {
                uint32_t p = reinterpret_cast<const uint16_t*>(row)[sx];
                uint32_t r = (p >> 11) & 31, g = (p >> 5) & 63, b = p & 31;
                dst[x] = 0xff000000u | ((r << 3 | r >> 2) << 16) | ((g << 2 | g >> 4) << 8) | (b << 3 | b >> 2);
            } else {
                dst[x] = reinterpret_cast<const uint32_t*>(row)[sx] | 0xff000000u;
            }
        }
    }
}

size_t C64DtvCore::audioBatch(const int16_t* data, size_t frames)
{
    if (!s_core) return frames;
    auto& a = s_core->m_audio;
    for (size_t i = 0; i < frames; i++) a.push_back(int16_t((int(data[i * 2]) + data[i * 2 + 1]) / 2));
    if (a.size() > 96000) a.erase(a.begin(), a.end() - 9600);
    return frames;
}

void C64DtvCore::audioSample(int16_t l, int16_t r)
{
    int16_t s[2] = { l, r };
    audioBatch(s, 1);
}

size_t C64DtvCore::readAudio(int16_t* out, size_t maxSamples)
{
    size_t n = std::min(maxSamples, m_audio.size());
    std::copy_n(m_audio.begin(), n, out);
    m_audio.erase(m_audio.begin(), m_audio.begin() + long(n));
    return n;
}

void C64DtvCore::inputPoll() {}

int16_t C64DtvCore::inputState(unsigned port, unsigned device, unsigned index, unsigned id)
{
    (void)index;
    if (!s_core || port != 0 || device != RETRO_DEVICE_JOYPAD) return 0;
    uint32_t in = s_core->m_inputs;
    switch (id) {
    case RETRO_DEVICE_ID_JOYPAD_B: return (in & 0x01) ? 1 : 0;
    case RETRO_DEVICE_ID_JOYPAD_UP: return (in & 0x10) ? 1 : 0;
    case RETRO_DEVICE_ID_JOYPAD_DOWN: return (in & 0x20) ? 1 : 0;
    case RETRO_DEVICE_ID_JOYPAD_LEFT: return (in & 0x40) ? 1 : 0;
    case RETRO_DEVICE_ID_JOYPAD_RIGHT: return (in & 0x80) ? 1 : 0;
    default: return 0;
    }
}

void C64DtvCore::memory(std::vector<MemRegion>& out)
{
    if (!m_loaded) return;
    auto* ram = static_cast<uint8_t*>(vdtv_retro_get_memory_data(RETRO_MEMORY_SYSTEM_RAM));
    size_t size = vdtv_retro_get_memory_size(RETRO_MEMORY_SYSTEM_RAM);
    if (ram && size) out.push_back({ "ram", ram, size });
}

bool C64DtvCore::saveState(std::vector<uint8_t>& out)
{
    if (!m_loaded) return false;
    size_t n = vdtv_retro_serialize_size();
    if (!n) return false;
    out.resize(n);
    return vdtv_retro_serialize(out.data(), n);
}

bool C64DtvCore::loadState(const std::vector<uint8_t>& in)
{
    if (!m_loaded || in.empty()) return false;
    return vdtv_retro_unserialize(in.data(), in.size());
}
