// PocketPlug - host for libretro cores (see retrohost.h)
// SPDX-License-Identifier: GPL-3.0-or-later

#include "retrohost.h"
#include "../third_party/libretro_api/libretro_host.h"
#include "../third_party/libretro_api/pp_retro.h"
#include <algorithm>
#include <cstdarg>
#include <cstdio>
#include <cstdlib>
#include <cstring>

namespace {
RetroHost* s_now = nullptr;                      // whose call into a library is running
std::map<const PpRetro*, RetroHost*> s_owner;    // each library has one machine
struct Now { RetroHost* old; explicit Now(RetroHost* h) : old(s_now) { s_now = h; } ~Now() { s_now = old; } };
}

struct RetroCalls {
    static void log(enum retro_log_level level, const char* fmt, ...)
    {
        if (!getenv("RETROLOG") && level < RETRO_LOG_ERROR) return;
        va_list a; va_start(a, fmt); vfprintf(stderr, fmt, a); va_end(a);
    }
    static bool environment(unsigned cmd, void* data)
    {
        RetroHost* h = s_now;
        if (!h) return false;
        if (!data) return cmd == RETRO_ENVIRONMENT_GET_INPUT_BITMASKS || cmd == RETRO_ENVIRONMENT_SET_MEMORY_MAPS;
        switch (cmd) {
        case RETRO_ENVIRONMENT_GET_CAN_DUPE: *static_cast<bool*>(data) = true; return true;
        case RETRO_ENVIRONMENT_SET_PIXEL_FORMAT: h->m_format = *static_cast<const enum retro_pixel_format*>(data); return true;
        case RETRO_ENVIRONMENT_GET_SYSTEM_DIRECTORY: *static_cast<const char**>(data) = h->m_system.empty() ? nullptr : h->m_system.c_str(); return !h->m_system.empty();
        case RETRO_ENVIRONMENT_GET_SAVE_DIRECTORY: *static_cast<const char**>(data) = h->m_saves.empty() ? nullptr : h->m_saves.c_str(); return !h->m_saves.empty();
        case RETRO_ENVIRONMENT_GET_VARIABLE: {
            auto* v = static_cast<struct retro_variable*>(data);
            auto i = h->m_options.find(v->key ? v->key : "");
            v->value = i == h->m_options.end() ? nullptr : i->second.c_str();
            return v->value != nullptr;
        }
        case RETRO_ENVIRONMENT_GET_VARIABLE_UPDATE: *static_cast<bool*>(data) = h->m_changed; h->m_changed = false; return true;
        case RETRO_ENVIRONMENT_SET_GEOMETRY: { auto* g = static_cast<const struct retro_game_geometry*>(data); if (g->aspect_ratio > 0) h->m_baseAspect = g->aspect_ratio; return true; }
        case RETRO_ENVIRONMENT_SET_SYSTEM_AV_INFO: {
            auto* a = static_cast<const struct retro_system_av_info*>(data);
            if (a->geometry.aspect_ratio > 0) h->m_baseAspect = a->geometry.aspect_ratio;
            return true;
        }
        case RETRO_ENVIRONMENT_GET_LOG_INTERFACE: static_cast<struct retro_log_callback*>(data)->log = log; return true;
        case RETRO_ENVIRONMENT_GET_CORE_OPTIONS_VERSION: *static_cast<unsigned*>(data) = 2; return true;
        case RETRO_ENVIRONMENT_GET_INPUT_BITMASKS: return true;
        case RETRO_ENVIRONMENT_SET_MEMORY_MAPS: {
            auto* m = static_cast<const struct retro_memory_map*>(data);
            h->m_map.clear();
            for (unsigned i = 0; i < m->num_descriptors; i++) if (auto& d = m->descriptors[i]; d.ptr) h->m_map.push_back({ d.start, d.len, static_cast<const uint8_t*>(d.ptr) + d.offset });
            return true;
        }
        case RETRO_ENVIRONMENT_SET_VARIABLES: case RETRO_ENVIRONMENT_SET_CORE_OPTIONS: case RETRO_ENVIRONMENT_SET_CORE_OPTIONS_V2:
        case RETRO_ENVIRONMENT_SET_CORE_OPTIONS_INTL: case RETRO_ENVIRONMENT_SET_CORE_OPTIONS_V2_INTL: case RETRO_ENVIRONMENT_SET_CORE_OPTIONS_DISPLAY:
        case RETRO_ENVIRONMENT_SET_INPUT_DESCRIPTORS: case RETRO_ENVIRONMENT_SET_CONTROLLER_INFO: case RETRO_ENVIRONMENT_SET_SUPPORT_NO_GAME:
        case RETRO_ENVIRONMENT_SET_PERFORMANCE_LEVEL: return true;
        default: return false;
        }
    }
    static void video(const void* data, unsigned w, unsigned h, size_t pitch)
    {
        RetroHost* c = s_now;
        if (!c || !data) return;
        w = std::min<unsigned>(w, unsigned(c->m_fw)); h = std::min<unsigned>(h, unsigned(c->m_fh));
        c->m_w = int(w); c->m_h = int(h);
        for (unsigned y = 0; y < h; y++) {
            uint32_t* d = &c->m_frame[size_t(y) * size_t(c->m_fw)];
            const uint8_t* p = static_cast<const uint8_t*>(data) + y * pitch;
            if (c->m_format == RETRO_PIXEL_FORMAT_XRGB8888) for (unsigned x = 0; x < w; x++) d[x] = 0xff000000u | reinterpret_cast<const uint32_t*>(p)[x];
            else {
                auto* s = reinterpret_cast<const uint16_t*>(p);
                if (c->m_format == RETRO_PIXEL_FORMAT_RGB565) for (unsigned x = 0; x < w; x++) { uint32_t v = s[x], r = v >> 11, g = v >> 5 & 63, b = v & 31; d[x] = 0xff000000u | (r << 3 | r >> 2) << 16 | (g << 2 | g >> 4) << 8 | (b << 3 | b >> 2); }
                else for (unsigned x = 0; x < w; x++) { uint32_t v = s[x], r = v >> 10 & 31, g = v >> 5 & 31, b = v & 31; d[x] = 0xff000000u | (r << 3 | r >> 2) << 16 | (g << 3 | g >> 2) << 8 | (b << 3 | b >> 2); }
            }
        }
    }
    static size_t audio(const int16_t* data, size_t frames)
    {
        if (s_now && s_now->m_audio.size() < 192000) s_now->m_audio.insert(s_now->m_audio.end(), data, data + frames * 2);
        return frames;
    }
    static void sample(int16_t l, int16_t r) { int16_t s[2] = { l, r }; audio(s, 1); }
    static void poll() {}
    static int16_t state(unsigned port, unsigned device, unsigned index, unsigned id)
    {
        if (!s_now) return 0;
        if (device == RETRO_DEVICE_JOYPAD && id == RETRO_DEVICE_ID_JOYPAD_MASK) {
            int m = 0;
            for (unsigned i = 0; i < 16; i++) if (s_now->input(port, device, index, i)) m |= 1 << i;
            return int16_t(m);
        }
        return s_now->input(port, device, index, id);
    }
};

RetroHost::RetroHost(const PpRetro* api, int fw, int fh) : m_api(api), m_fw(fw), m_fh(fh), m_w(fw), m_h(fh), m_frame(size_t(fw) * size_t(fh), 0xff000000u) {}
RetroHost::~RetroHost() { stop(); }
bool RetroHost::mine() const { auto i = s_owner.find(m_api); return m_running && i != s_owner.end() && i->second == this; }

void RetroHost::set(const std::string& key, const std::string& value) { if (option(key) != value) { m_options[key] = value; m_changed = true; } }

bool RetroHost::start(const std::string& path, const std::vector<uint8_t>* data, std::string& error)
{
    auto i = s_owner.find(m_api);
    if (i != s_owner.end() && i->second) i->second->stop();
    s_owner[m_api] = this;
    Now now(this);
    m_api->set_environment(reinterpret_cast<void*>(&RetroCalls::environment));
    m_api->set_video_refresh(reinterpret_cast<void*>(&RetroCalls::video));
    m_api->set_audio_sample(reinterpret_cast<void*>(&RetroCalls::sample));
    m_api->set_audio_sample_batch(reinterpret_cast<void*>(&RetroCalls::audio));
    m_api->set_input_poll(reinterpret_cast<void*>(&RetroCalls::poll));
    m_api->set_input_state(reinterpret_cast<void*>(&RetroCalls::state));
    m_api->init();
    struct retro_game_info g {};
    g.path = path.c_str();
    if (data) { g.data = data->data(); g.size = data->size(); }
    m_running = true;
    if (!m_api->load_game(path.empty() ? nullptr : &g)) { m_api->deinit(); m_running = false; s_owner[m_api] = nullptr; if (error.empty()) error = "This game didn't start"; return false; }
    struct retro_system_av_info av {};
    m_api->get_system_av_info(&av);
    m_fps = av.timing.fps; m_rate = int(av.timing.sample_rate + 0.5);
    if (av.geometry.aspect_ratio > 0) m_baseAspect = av.geometry.aspect_ratio;
    m_audio.clear(); m_saved.clear();
    return true;
}

void RetroHost::stop()
{
    if (!mine()) { m_running = false; return; }
    Now now(this);
    m_api->unload_game(); m_api->deinit();
    m_running = false; s_owner[m_api] = nullptr;
}

void RetroHost::reset() { if (mine()) { Now now(this); m_api->reset(); } }
void RetroHost::runFrame()
{
    if (!mine()) return;
    Now now(this);
    m_api->run();
    // games of some machines change between 50 and 60 pictures a second
    struct retro_system_av_info av {};
    m_api->get_system_av_info(&av);
    if (av.timing.fps > 20) m_fps = av.timing.fps;
}

size_t RetroHost::readAudio(int16_t* out, size_t max)
{
    size_t n = std::min(max, m_audio.size()) & ~size_t(1);
    std::copy_n(m_audio.begin(), n, out);
    m_audio.erase(m_audio.begin(), m_audio.begin() + long(n));
    return n;
}

int16_t RetroHost::input(unsigned port, unsigned device, unsigned, unsigned id)
{
    if ((device & RETRO_DEVICE_MASK) != RETRO_DEVICE_JOYPAD || port > 1 || id > 15) return 0;
    return m_in >> (port * 16 + id) & 1;
}

int RetroHost::mediaActivity() { return m_w | m_h << 11 | std::clamp(int(m_baseAspect * 100 + 0.5), 0, 255) << 21; }

void* RetroHost::mem(unsigned id, size_t& size) const
{
    size = 0;
    if (!mine()) return nullptr;
    Now now(const_cast<RetroHost*>(this));
    void* p = m_api->get_memory_data(id);
    if (p) size = m_api->get_memory_size(id);
    return size ? p : nullptr;
}

bool RetroHost::mediaInsert(int drive, const std::string& path, std::string& error)
{
    size_t n; void* p = drive ? nullptr : mem(RETRO_MEMORY_SAVE_RAM, n);
    if (!p) { error = "This game has no battery"; return false; }
    FILE* f = fopen(path.c_str(), "rb");
    if (!f) { error = "Can't open the save"; return false; }
    std::vector<uint8_t> d(n);
    size_t got = fread(d.data(), 1, n, f); fclose(f);
    if (!got) { error = "The save is empty"; return false; }
    std::memcpy(p, d.data(), got);
    m_saved.assign(static_cast<uint8_t*>(p), static_cast<uint8_t*>(p) + n);
    return true;
}

bool RetroHost::mediaSave(int drive, const std::string& path)
{
    size_t n; auto* p = drive ? nullptr : static_cast<uint8_t*>(mem(RETRO_MEMORY_SAVE_RAM, n));
    if (!p) return false;
    // nothing written yet, or nothing new
    if (m_saved.empty() ? std::all_of(p, p + n, [&](uint8_t b) { return b == p[0]; }) : m_saved.size() == n && std::equal(p, p + n, m_saved.begin())) return false;
    std::string part = path + ".part";
    FILE* f = fopen(part.c_str(), "wb");
    if (!f) return false;
    bool ok = fwrite(p, 1, n, f) == n;
    ok = fclose(f) == 0 && ok && rename(part.c_str(), path.c_str()) == 0;
    if (ok) m_saved.assign(p, p + n);
    return ok;
}

bool RetroHost::saveState(std::vector<uint8_t>& out)
{
    if (!mine()) return false;
    Now now(this);
    size_t n = m_api->serialize_size();
    out.assign(n, 0);
    return n && m_api->serialize(out.data(), n);
}
bool RetroHost::loadState(const std::vector<uint8_t>& in) { if (!mine() || in.empty()) return false; Now now(this); return m_api->unserialize(in.data(), in.size()); }
