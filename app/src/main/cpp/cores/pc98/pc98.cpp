// PocketPlug - NEC PC-9801 / PC-9821, on NP2kai (see pc98.h)
// SPDX-License-Identifier: MIT

#include "pc98.h"
#include "../../third_party/np2kai/pp/np2_api.h"
#include "../../third_party/np2kai/sdl/libretro/libretro-common/include/libretro.h"
#include "../../third_party/np2kai/pp/np2_pocketplug.h"
#include <algorithm>
#include <cstdio>
#include <cstdlib>
#include <cstring>
#include <map>
#include <sys/stat.h>
#include <unistd.h>

namespace {
Pc98Core* s_core = nullptr;
std::map<std::string, std::string> s_vars;
bool s_varsChanged = false;

const RomFile* findRom(const std::vector<RomFile>& roms, const char* name)
{
    for (auto& r : roms) if (r.name == name) return &r;
    return nullptr;
}

bool writeFile(const std::string& path, const uint8_t* data, size_t size)
{
    FILE* f = fopen(path.c_str(), "wb");
    if (!f) return false;
    bool ok = fwrite(data, 1, size, f) == size;
    fclose(f);
    return ok;
}

void mkdirs(const std::string& path)
{
    for (size_t i = 1; i <= path.size(); i++)
        if (i == path.size() || path[i] == '/') mkdir(path.substr(0, i).c_str(), 0755);
}

// NP2kai's font.rom (Virtual98's FONT.ROM layout, 0x46800 bytes): the 8x8 and 8x16 character
// sets, then the kanji (JIS rows 0x21-0x7c), 32 bytes each: 16 rows of the left half, then the right.
// MAME's kanji ROM holds a character at ((row - 0x20) << 8 | cell) * 32 with the halves interleaved.
std::vector<uint8_t> makeFont(const RomFile& ank8, const RomFile& ank16, const RomFile& kanji)
{
    std::vector<uint8_t> f(0x46800, 0);
    std::copy_n(ank8.data.begin(), std::min<size_t>(0x800, ank8.data.size()), f.begin());
    std::copy_n(ank16.data.begin(), std::min<size_t>(0x1000, ank16.data.size()), f.begin() + 0x800);
    for (int i = 1; i < 0x5d; i++)
        for (int j = 0x20; j < 0x80; j++) {
            size_t s = size_t((i << 8) | j) * 32, o = 0x1800 + size_t(0x60 * 32) * (i - 1) + size_t(j - 0x20) * 32;
            if (s + 32 > kanji.data.size()) continue;
            for (int row = 0; row < 16; row++) {
                f[o + row] = kanji.data[s + row * 2];
                f[o + 16 + row] = kanji.data[s + row * 2 + 1];
            }
        }
    return f;
}

// the PC-9801's twelve 8 KB IPL chips, byte-interleaved into the 96 KB at E8000-FFFFF (MAME's layout)
struct IplChip { const char* name; uint32_t offset; };
const IplChip kPc9801Ipl[] = {
    { "ruq1f 06.bin", 0x00000 }, { "ruq4h 06.bin", 0x00001 }, { "ruq1g 06.bin", 0x04000 }, { "ruq4g 06.bin", 0x04001 },
    { "ruq2d 06.bin", 0x08000 }, { "ruq4b 06.bin", 0x08001 }, { "ruq2e 06.bin", 0x0c000 }, { "ruq4d 06.bin", 0x0c001 },
    { "ruq2f 06.bin", 0x10000 }, { "ruq4e 06.bin", 0x10001 }, { "ruq2g 06.bin", 0x14000 }, { "ruq4f 06.bin", 0x14001 },
};

std::string cacheDir()
{
    const char* tmp = getenv("TMPDIR");
    char cwd[512];
    return tmp && *tmp ? tmp : getcwd(cwd, sizeof cwd) ? cwd : ".";
}
}

Pc98Core::Pc98Core(Model m) : m_model(m)
{
    m_frame.assign(size_t(kW) * kH, 0xff000000u);
    m_sound = 0;
    m_speed = m == PC9801 ? 0 : 1;
}

Pc98Core::~Pc98Core()
{
    if (m_loaded) { np2k_retro_unload_game(); np2k_retro_deinit(); np2k_np2pp_rearm(); }
    if (s_core == this) s_core = nullptr;
}

bool Pc98Core::load(const std::vector<RomFile>& roms, std::string& error)
{
    m_dir = cacheDir() + (m_model == PC9801 ? "/pc98/pc9801" : "/pc98/pc9821");
    std::string np2 = m_dir + "/np2kai";
    mkdirs(np2);
    for (const char* n : { "bios.rom", "font.rom", "itf.rom", "sound.rom", "np2kai.cfg" }) unlink((np2 + "/" + n).c_str());

    if (m_model == PC9801) {
        std::vector<uint8_t> ipl(0x18000, 0xff);
        for (auto& c : kPc9801Ipl) {
            const RomFile* r = findRom(roms, c.name);
            if (!r || r->data.size() != 0x2000) { error = std::string("Missing the PC-9801 IPL ROM ") + c.name; return false; }
            for (size_t i = 0; i < 0x2000; i++) ipl[c.offset + i * 2] = r->data[i];
        }
        const RomFile* a8 = findRom(roms, "d23128c-17.bin");
        const RomFile* a16 = findRom(roms, "hn613128pac8.bin");
        const RomFile* kj = findRom(roms, "kanji.bin");
        if (!a8 || !a16 || !kj) { error = "Missing the PC-9801 character ROMs (d23128c-17.bin, hn613128pac8.bin, kanji.bin)"; return false; }
        std::vector<uint8_t> font = makeFont(*a8, *a16, *kj);
        writeFile(np2 + "/bios.rom", ipl.data(), ipl.size());
        writeFile(np2 + "/font.rom", font.data(), font.size());
    } else {
        const RomFile* font = findRom(roms, "font.rom");
        if (!font || font->data.size() < 0x46800) { error = "Missing the PC-9821 font ROM (font.rom)"; return false; }
        writeFile(np2 + "/font.rom", font->data.data(), font->data.size());
        // without these NP2kai runs its own compatible BIOS
        const RomFile* bios = findRom(roms, "bios.rom");
        const RomFile* itf = findRom(roms, "itf.rom");
        if (bios && bios->data.size() == 0x18000) writeFile(np2 + "/bios.rom", bios->data.data(), bios->data.size());
        if (itf && itf->data.size() == 0x8000) writeFile(np2 + "/itf.rom", itf->data.data(), itf->data.size());
    }
    if (const RomFile* snd = findRom(roms, "sound.rom"))
        if (snd->data.size() == 0x4000) writeFile(np2 + "/sound.rom", snd->data.data(), snd->data.size());
    return start(error);
}

void Pc98Core::applyOptions()
{
    static const char* kSound[] = { "PC9801-26K", "PC9801-86", "PC9801-26K + 86", "None" };
    int snd = std::max(0, std::min(3, m_sound));
    if (m_model == PC9801) {
        static const char* kMult[] = { "2", "4", "8", "16" };
        s_vars["np2kai_model"] = "PC-9801VM";
        s_vars["np2kai_clk_mult"] = kMult[std::max(0, std::min(3, m_speed))];
        s_vars["np2kai_cpu_feature"] = "Intel 80386";
        s_vars["np2kai_ExMemory"] = "1";
        s_vars["np2kai_PEGC"] = "OFF";
        s_vars["np2kai_SNDboard"] = kSound[snd];
    } else {
        static const char* kMult[] = { "8", "16", "30", "40" };
        s_vars["np2kai_model"] = "PC-9801VX";
        s_vars["np2kai_clk_mult"] = kMult[std::max(0, std::min(3, m_speed))];
        s_vars["np2kai_cpu_feature"] = m_speed >= 2 ? "Intel Pentium" : "Intel i486DX";
        s_vars["np2kai_ExMemory"] = "13";
        s_vars["np2kai_PEGC"] = "ON";
        s_vars["np2kai_SNDboard"] = kSound[snd == 0 ? 1 : snd == 1 ? 0 : snd];
    }
    s_vars["np2kai_clk_base"] = "2.4576 MHz";
    s_vars["np2kai_CLGD_en"] = "OFF";
    s_vars["np2kai_PCI_en"] = "OFF";
    s_vars["np2kai_inputmouse"] = "ON";
    s_vars["np2kai_joymode"] = "OFF";
    s_vars["np2kai_joynp2menu"] = "OFF";
    s_vars["np2kai_keyboard"] = "Ja";
    s_vars["np2kai_uselasthddmount"] = "OFF";
    s_vars["np2kai_FastMC"] = "OFF";
    s_varsChanged = true;
}

bool Pc98Core::start(std::string& error)
{
    if (m_loaded) { np2k_retro_unload_game(); np2k_retro_deinit(); np2k_np2pp_rearm(); m_loaded = false; }
    s_core = this;
    applyOptions();
    np2k_retro_set_environment(&Pc98Core::env);
    np2k_retro_set_video_refresh(&Pc98Core::video);
    np2k_retro_set_audio_sample(&Pc98Core::audioSample);
    np2k_retro_set_audio_sample_batch(&Pc98Core::audioBatch);
    np2k_retro_set_input_poll(&Pc98Core::inputPoll);
    np2k_retro_set_input_state(&Pc98Core::inputState);
    np2k_retro_init();
    if (!np2k_retro_load_game(nullptr)) {
        np2k_retro_deinit();
        error = "NP2kai didn't start";
        return false;
    }
    m_loaded = true;
    m_started = false;
    return true;
}

// the first frame starts NP2kai (its libretro frontend runs its main() there); then the disks go in
void Pc98Core::runFrame()
{
    if (!m_loaded) return;
    if (!m_started) {
        np2k_retro_run();
        m_started = true;
        for (int u = 0; u < 2; u++) np2k_np2pp_hdd(u, m_hdd[u].empty() ? nullptr : m_hdd[u].c_str());
        for (int d = 0; d < 2; d++) if (!m_fdd[d].empty()) np2k_np2pp_fdd(d, m_fdd[d].c_str(), 1);
        // the first PC-9801's BASIC calls an option ROM for each of memory switch 4's low bits;
        // NP2kai's default (a later model's) has the CC000 one set, with nothing there
        if (m_model == PC9801) np2k_np2pp_memsw(3, 0x00);
        np2k_np2pp_reset();
    }
    for (int k : m_keys) np2k_np2pp_key(k & 0xff, (k & 0x100) != 0);
    m_keys.clear();
    np2k_retro_run();
}

void Pc98Core::reset()
{
    if (!m_loaded || !m_started) return;
    np2k_np2pp_reset();
}

bool Pc98Core::env(unsigned cmd, void* data)
{
    switch (cmd) {
    case RETRO_ENVIRONMENT_SET_PIXEL_FORMAT: {
        auto f = *static_cast<retro_pixel_format*>(data);
        if (s_core) s_core->m_rgb565 = f == RETRO_PIXEL_FORMAT_RGB565;
        return f == RETRO_PIXEL_FORMAT_RGB565 || f == RETRO_PIXEL_FORMAT_XRGB8888;
    }
    case RETRO_ENVIRONMENT_GET_SAVE_DIRECTORY:
    case RETRO_ENVIRONMENT_GET_SYSTEM_DIRECTORY:
        *static_cast<const char**>(data) = s_core ? s_core->m_dir.c_str() : ".";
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
        *static_cast<unsigned*>(data) = 0;
        return true;
    case RETRO_ENVIRONMENT_GET_INPUT_BITMASKS:
    case RETRO_ENVIRONMENT_SET_VARIABLES:
    case RETRO_ENVIRONMENT_SET_DISK_CONTROL_INTERFACE:
    case RETRO_ENVIRONMENT_SET_SERIALIZATION_QUIRKS:
    case RETRO_ENVIRONMENT_SET_INPUT_DESCRIPTORS:
    case RETRO_ENVIRONMENT_SET_KEYBOARD_CALLBACK:
    case RETRO_ENVIRONMENT_SET_MESSAGE:
        return true;
    default:
        return false;
    }
}

void Pc98Core::video(const void* data, unsigned width, unsigned height, size_t pitch)
{
    if (!s_core || !data || !width || !height) return;
    Pc98Core& c = *s_core;
    const uint8_t* base = static_cast<const uint8_t*>(data);
    unsigned xs[kW];
    for (int x = 0; x < kW; x++) xs[x] = unsigned(x) * width / kW;
    for (int y = 0; y < kH; y++) {
        const uint8_t* row = base + size_t(unsigned(y) * height / kH) * pitch;
        uint32_t* dst = &c.m_frame[size_t(y) * kW];
        if (c.m_rgb565) {
            const uint16_t* src = reinterpret_cast<const uint16_t*>(row);
            for (int x = 0; x < kW; x++) {
                uint32_t p = src[xs[x]];
                uint32_t r = (p >> 11) & 31, g = (p >> 5) & 63, b = p & 31;
                dst[x] = 0xff000000u | ((r << 3 | r >> 2) << 16) | ((g << 2 | g >> 4) << 8) | (b << 3 | b >> 2);
            }
        } else {
            const uint32_t* src = reinterpret_cast<const uint32_t*>(row);
            for (int x = 0; x < kW; x++) dst[x] = src[xs[x]] | 0xff000000u;
        }
    }
}

size_t Pc98Core::audioBatch(const int16_t* data, size_t frames)
{
    if (!s_core) return frames;
    auto& a = s_core->m_audio;
    for (size_t i = 0; i < frames; i++) a.push_back(int16_t((int(data[i * 2]) + data[i * 2 + 1]) / 2));
    if (a.size() > 44100) a.erase(a.begin(), a.end() - 4410);
    return frames;
}

void Pc98Core::audioSample(int16_t l, int16_t r)
{
    int16_t s[2] = { l, r };
    audioBatch(s, 1);
}

size_t Pc98Core::readAudio(int16_t* out, size_t maxSamples)
{
    size_t n = std::min(maxSamples, m_audio.size());
    std::copy_n(m_audio.begin(), n, out);
    m_audio.erase(m_audio.begin(), m_audio.begin() + long(n));
    return n;
}

void Pc98Core::inputPoll() {}

int16_t Pc98Core::inputState(unsigned port, unsigned device, unsigned index, unsigned id)
{
    (void)index;
    if (!s_core || port != 0 || device != RETRO_DEVICE_MOUSE) return 0;
    Pc98Core& c = *s_core;
    switch (id) {
    case RETRO_DEVICE_ID_MOUSE_X: { int d = int(c.m_mx); c.m_mx -= float(d); return int16_t(d); }
    case RETRO_DEVICE_ID_MOUSE_Y: { int d = int(c.m_my); c.m_my -= float(d); return int16_t(d); }
    case RETRO_DEVICE_ID_MOUSE_LEFT: return (c.m_buttons & 1) ? 1 : 0;
    case RETRO_DEVICE_ID_MOUSE_RIGHT: return (c.m_buttons & 4) ? 1 : 0;
    default: return 0;   // the middle button would open NP2kai's own menu
    }
}

void Pc98Core::setAnalog(int stick, float x, float y)
{
    if (stick != 9) return;
    m_mx += x;
    m_my += y;
}

void Pc98Core::keyEvent(int code, bool down)
{
    if (code < 0 || code > 0x7f) return;
    m_keys.push_back(code | (down ? 0x100 : 0));
}

// 0: CPU speed (0-3, restarts); 1: sound board (0-3, restarts)
void Pc98Core::setOption(int id, int value)
{
    if (id == 0) m_speed = value;
    else if (id == 1) m_sound = value;
    else return;
    if (!m_loaded) return;
    applyOptions();
    if (m_started) {
        np2k_retro_run();   // NP2kai reads the changed options at the start of a frame
        np2k_np2pp_reset();
    }
}

bool Pc98Core::mediaInsert(int drive, const std::string& path, std::string& error)
{
    if (drive == 4) {
        if (!np2k_np2pp_new_hdd(path.c_str(), 40)) { error = "Couldn't make the hard disk"; return false; }
        return true;
    }
    if (drive < 0 || drive > 3) { error = "No such drive"; return false; }
    if (access(path.c_str(), R_OK) != 0) { error = "Can't read " + path; return false; }
    if (drive < 2) {
        m_fdd[drive] = path;
        if (m_started) np2k_np2pp_fdd(drive, path.c_str(), 0);
    } else {
        m_hdd[drive - 2] = path;
        if (m_started) { np2k_np2pp_hdd(drive - 2, path.c_str()); np2k_np2pp_reset(); }
    }
    return true;
}

void Pc98Core::mediaEject(int drive)
{
    if (drive < 2 && drive >= 0) {
        m_fdd[drive].clear();
        if (m_started) np2k_np2pp_fdd(drive, nullptr, 0);
    } else if (drive < 4 && drive >= 2) {
        m_hdd[drive - 2].clear();
        if (m_started) { np2k_np2pp_hdd(drive - 2, nullptr); np2k_np2pp_reset(); }
    }
}

int Pc98Core::mediaActivity()
{
    return m_started ? np2k_np2pp_activity() : 0;
}

void Pc98Core::memory(std::vector<MemRegion>& out)
{
    if (!m_started) return;
    unsigned size = 0;
    uint8_t* ram = np2k_np2pp_ram(&size);
    if (ram) out.push_back({ "ram", ram, 0xa0000 });   // the 640 KB of main memory
}

bool Pc98Core::saveState(std::vector<uint8_t>& out)
{
    if (!m_started) return false;
    size_t n = np2k_retro_serialize_size();
    if (!n) return false;
    out.resize(n);
    return np2k_retro_serialize(out.data(), n);
}

bool Pc98Core::loadState(const std::vector<uint8_t>& in)
{
    if (!m_started || in.empty()) return false;
    return np2k_retro_unserialize(in.data(), in.size());
}
