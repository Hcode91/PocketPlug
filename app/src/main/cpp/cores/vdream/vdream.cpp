// PocketPlug - VTech V.Smile family (V.Smile, V.Smile Baby, V.Smile Motion), on V.Dream's core
// SPDX-License-Identifier: GPL-3.0-or-later
//
// The machine is V.Dream's vdcore (FODSOFT, GPL-3.0-or-later) in vd/, built with every global
// symbol prefixed vd_ (vd_rename.h). This file stands in for its Qt / SDL front ends: it picks the
// BIOS and the cartridge, runs a frame, converts the RGBA picture and folds the stereo sound to mono.

#include "vd_rename.h"
#include "vdream.h"
#include "vd/core.h"
#include "vd/state.h"

#include <cstdio>
#include <cstring>
#include <zlib.h>

extern "C" const uint16_t* Bus_RamPtr(uint32_t* words);   // vd/vsmile/bus.h (C, not wrapped)

namespace {
bool isBios(const std::string& name)
{
    return name == "vsmile_v100.bin" || name == "vsmile_v102.bin" || name == "vsmile_v103.bin" ||
           name == "vsmilebabybios.bin" || name == "vsmilemotion.bin" || name == "vmotionbios.bin";
}
std::string dirOf(const std::string& p)
{
    size_t s = p.find_last_of('/');
    return s == std::string::npos ? std::string(".") : p.substr(0, s);
}
}

VdreamCore::VdreamCore(Kind kind) : m_kind(kind), m_fb(size_t(W) * H, 0xff000000) {}

VdreamCore::~VdreamCore() { stop(); }

bool VdreamCore::load(const std::vector<RomFile>& roms, std::string& error)
{
    // The BIOS: the newest V.Smile one there is; the Baby's; the Motion's
    static const char* const smile[] = { "vsmile_v103.bin", "vsmile_v102.bin", "vsmile_v100.bin", nullptr };
    static const char* const baby[] = { "vsmilebabybios.bin", nullptr };
    static const char* const motion[] = { "vsmilemotion.bin", "vmotionbios.bin", nullptr };
    const char* const* want = m_kind == Kind::VSMILE ? smile : m_kind == Kind::VSMILE_BABY ? baby : motion;
    for (int i = 0; want[i] && m_bios.empty(); i++)
        for (auto& r : roms) if (r.name == want[i] && !r.path.empty()) { m_bios = r.path; break; }
    for (auto& r : roms) if (!isBios(r.name) && !r.path.empty()) { m_game = r.path; break; }
    if (m_bios.empty()) { error = std::string(want[0]) + " (the console's BIOS) is needed"; return false; }
    // No cartridge: the console on its own (the BIOS run as the program)
    if (m_game.empty()) m_game = m_bios;
    // Which cartridge it is, for achievements that belong to one game
    if (FILE* f = std::fopen(m_game.c_str(), "rb")) {
        uLong crc = crc32(0L, Z_NULL, 0);
        unsigned char buf[65536];
        size_t n;
        while ((n = std::fread(buf, 1, sizeof buf, f)) > 0) crc = crc32(crc, buf, uInt(n));
        std::fclose(f);
        for (int i = 0; i < 4; i++) m_gameCrc[i] = uint8_t(crc >> (8 * i));
    }
    m_stateTmp = dirOf(m_bios) + "/.vdream_state.tmp";
    return start(error);
}

bool VdreamCore::start(std::string& error)
{
    stop();
    Console console = m_kind == Kind::VSMILE_BABY ? CONSOLE_VSMILEBABY : CONSOLE_VSMILE;
    if (!Core_Init(console)) { error = "The V.Smile core didn't start"; return false; }
    // Any dump runs (V.Dream otherwise only opens games in its own list), on the interpreter
    Core_SetHomebrew(true);
    Core_SetCpuMode(CPUMODE_INTERPRETER);
    CoreStatus st = Core_OpenGame(m_game.c_str(), m_bios.c_str(), true);
    if (st != CORE_OK) {
        error = std::string("The cartridge didn't load: ") + Core_StatusText(st);
        Core_Shutdown();
        return false;
    }
    m_running = true;
    Core_SetInput(m_inputs);
    m_audio.clear();
    return true;
}

void VdreamCore::stop()
{
    if (!m_running) return;
    Core_Shutdown();
    m_running = false;
}

void VdreamCore::reset()
{
    if (m_running) Core_Reset();
}

void VdreamCore::runFrame()
{
    if (!m_running) return;
    Core_RunFrame();

    // RGBA8 in memory (R first) to the 0xAARRGGBB words PocketPlug draws, centred if smaller
    Frame f = Core_GetFrame();
    if (f.pixels && f.width && f.height) {
        int w = int(f.width) < W ? int(f.width) : W, h = int(f.height) < H ? int(f.height) : H;
        int ox = (W - w) / 2, oy = (H - h) / 2;
        if (w != W || h != H) std::fill(m_fb.begin(), m_fb.end(), 0xff000000u);
        for (int y = 0; y < h; y++) {
            const uint32_t* s = f.pixels + size_t(y) * f.width;
            uint32_t* d = &m_fb[size_t(y + oy) * W + ox];
            for (int x = 0; x < w; x++) {
                uint32_t p = s[x];
                d[x] = 0xff000000u | (p & 0xff) << 16 | (p & 0xff00) | (p >> 16 & 0xff);
            }
        }
    }

    // Stereo to mono
    m_stereo.resize(4096 * 2);
    for (;;) {
        uint32_t n = Core_GetAudio(m_stereo.data(), 4096);
        if (!n) break;
        size_t at = m_audio.size();
        m_audio.resize(at + n);
        for (uint32_t i = 0; i < n; i++) m_audio[at + i] = int16_t((int(m_stereo[i * 2]) + m_stereo[i * 2 + 1]) / 2);
        if (n < 4096) break;
    }
    // Keep at most a second queued if nobody reads it
    if (m_audio.size() > 48000) m_audio.erase(m_audio.begin(), m_audio.end() - 48000);
}

size_t VdreamCore::readAudio(int16_t* out, size_t maxSamples)
{
    size_t n = std::min(maxSamples, m_audio.size());
    std::memcpy(out, m_audio.data(), n * sizeof(int16_t));
    m_audio.erase(m_audio.begin(), m_audio.begin() + long(n));
    return n;
}

void VdreamCore::setInputs(uint32_t pressed)
{
    // Our bits are V.Dream's INPUT_* / INPUT_BABY_* positions
    m_inputs = pressed;
    if (m_running) Core_SetInput(pressed);
}

void VdreamCore::memory(std::vector<MemRegion>& out)
{
    if (!m_running) return;
    uint32_t words = 0;
    if (const uint16_t* ram = Bus_RamPtr(&words))
        out.push_back({ "ram", reinterpret_cast<const uint8_t*>(ram), size_t(words) * 2 });
    out.push_back({ "game", m_gameCrc, sizeof m_gameCrc });
}

// V.Dream saves states to a file: go through a scratch file beside the BIOS
bool VdreamCore::saveState(std::vector<uint8_t>& out)
{
    out.clear();
    if (!m_running || Core_SaveState(m_stateTmp.c_str()) != STATE_OK) return false;
    FILE* f = std::fopen(m_stateTmp.c_str(), "rb");
    if (!f) return false;
    std::fseek(f, 0, SEEK_END);
    long n = std::ftell(f);
    std::fseek(f, 0, SEEK_SET);
    if (n > 0) { out.resize(size_t(n)); if (std::fread(out.data(), 1, size_t(n), f) != size_t(n)) out.clear(); }
    std::fclose(f);
    std::remove(m_stateTmp.c_str());
    return !out.empty();
}

bool VdreamCore::loadState(const std::vector<uint8_t>& in)
{
    if (!m_running || in.empty()) return false;
    FILE* f = std::fopen(m_stateTmp.c_str(), "wb");
    if (!f) return false;
    bool ok = std::fwrite(in.data(), 1, in.size(), f) == in.size();
    std::fclose(f);
    ok = ok && Core_LoadState(m_stateTmp.c_str()) == STATE_OK;
    std::remove(m_stateTmp.c_str());
    if (ok) Core_SetInput(m_inputs);
    return ok;
}
