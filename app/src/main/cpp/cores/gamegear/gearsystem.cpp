// PocketPlug - Gearsystem (Ignacio Sanchez, GPL-3.0-or-later) as one file in a namespace of its own: its classes are
// called Processor, Memory, Video ... as other cores' are. See third_party/gearsystem.
// SPDX-License-Identifier: GPL-3.0-or-later

// everything the sources include from outside, before the namespace opens
#include <algorithm>
#include <cassert>
#include <cctype>
#include <cerrno>
#include <climits>
#include <cmath>
#include <cstdarg>
#include <cstddef>
#include <cstdint>
#include <cstdio>
#include <cstdlib>
#include <cstring>
#include <ctime>
#include <ctype.h>
#include <errno.h>
#include <fstream>
#include <iomanip>
#include <iostream>
#include <limits.h>
#include <list>
#include <math.h>
#include <new>
#include <sstream>
#include <stack>
#include <streambuf>
#include <string>
#include <sys/stat.h>
#include <sys/types.h>
#include <vector>
#ifdef __ANDROID__
#include <android/log.h>
#endif

#include "gamegear.h"

#pragma GCC diagnostic ignored "-Wunused-function"
#pragma GCC diagnostic ignored "-Wunused-variable"

namespace gearsys {
bool g_mcp_stdio_mode = true;      // nothing to the log
#include "../../third_party/gearsystem/src/audio/Blip_Buffer.cpp"
#include "../../third_party/gearsystem/src/audio/Sms_Apu.cpp"
#include "../../third_party/gearsystem/src/audio/Stereo_Buffer.cpp"
#include "../../third_party/gearsystem/src/Audio.cpp"
#include "../../third_party/gearsystem/src/BootromMemoryRule.cpp"
#include "../../third_party/gearsystem/src/Cartridge.cpp"
#include "../../third_party/gearsystem/src/CodemastersMemoryRule.cpp"
#include "../../third_party/gearsystem/src/Eeprom93C46MemoryRule.cpp"
#include "../../third_party/gearsystem/src/GameGearIOPorts.cpp"
#include "../../third_party/gearsystem/src/GearsystemCore.cpp"
#include "../../third_party/gearsystem/src/Input.cpp"
#include "../../third_party/gearsystem/src/IratahackMemoryRule.cpp"
#include "../../third_party/gearsystem/src/JanggunMemoryRule.cpp"
#include "../../third_party/gearsystem/src/JumboDahjeeMemoryRule.cpp"
#include "../../third_party/gearsystem/src/Korean0000XORFFMemoryRule.cpp"
#include "../../third_party/gearsystem/src/Korean2000XOR1FMemoryRule.cpp"
#include "../../third_party/gearsystem/src/KoreanBFFCMemoryRule.cpp"
#include "../../third_party/gearsystem/src/KoreanFFF3FFFCMemoryRule.cpp"
#include "../../third_party/gearsystem/src/KoreanFFFEMemoryRule.cpp"
#include "../../third_party/gearsystem/src/KoreanFFFFHiComMemoryRule.cpp"
#include "../../third_party/gearsystem/src/KoreanMDFFF0MemoryRule.cpp"
#include "../../third_party/gearsystem/src/KoreanMDFFF5MemoryRule.cpp"
#include "../../third_party/gearsystem/src/KoreanMSX32KB2000MemoryRule.cpp"
#include "../../third_party/gearsystem/src/KoreanMSX8KB0300MemoryRule.cpp"
#include "../../third_party/gearsystem/src/KoreanMSXSMS8000MemoryRule.cpp"
#include "../../third_party/gearsystem/src/KoreanMemoryRule.cpp"
#include "../../third_party/gearsystem/src/KoreanSMS32KB2000MemoryRule.cpp"
#include "../../third_party/gearsystem/src/MSXMemoryRule.cpp"
#include "../../third_party/gearsystem/src/MarkIIILink.cpp"
#include "../../third_party/gearsystem/src/Memory.cpp"
#include "../../third_party/gearsystem/src/MemoryRule.cpp"
#include "../../third_party/gearsystem/src/Multi4PAKAllActionMemoryRule.cpp"
#include "../../third_party/gearsystem/src/Processor.cpp"
#include "../../third_party/gearsystem/src/Profiler.cpp"
#include "../../third_party/gearsystem/src/RomOnlyMemoryRule.cpp"
#include "../../third_party/gearsystem/src/SG1000MemoryRule.cpp"
#include "../../third_party/gearsystem/src/SegaMemoryRule.cpp"
#include "../../third_party/gearsystem/src/SmsIOPorts.cpp"
#include "../../third_party/gearsystem/src/TraceLogger.cpp"
#include "../../third_party/gearsystem/src/VgmRecorder.cpp"
#include "../../third_party/gearsystem/src/Video.cpp"
#include "../../third_party/gearsystem/src/YM2413.cpp"
#include "../../third_party/gearsystem/src/opcodes.cpp"
#include "../../third_party/gearsystem/src/opcodes_cb.cpp"
#include "../../third_party/gearsystem/src/opcodes_ed.cpp"
}

// ---- the core ----

struct GameGearCore::Gear {
    gearsys::GearsystemCore core;
    gearsys::Cartridge::ForceConfiguration config { gearsys::Cartridge::CartridgeNotSupported, gearsys::Cartridge::CartridgeExportGG,
        gearsys::Cartridge::CartridgeUnknownRegion, gearsys::Cartridge::CartridgeUnknownSystem };      // the rest as the cartridge says
};

GameGearCore::GameGearCore() : m_frame(256 * 224, 0xff000000u), m_chunk(GS_AUDIO_BUFFER_SIZE_V1) {}
GameGearCore::~GameGearCore() = default;

bool GameGearCore::load(const std::vector<RomFile>& roms, std::string& error)
{
    const std::vector<uint8_t>* cart = nullptr;
    const std::vector<uint8_t>* boot = nullptr;
    for (auto& r : roms) if (r.name == "majbios.rom" && r.data.size() == 0x400) boot = &r.data; else cart = &r.data;
    if (!cart) { error = "Choose a game: the Game Gear does nothing without a cartridge"; return false; }
    if (cart->size() < 0x400 || cart->size() > MAX_ROM_SIZE) { error = "Not a Game Gear cartridge"; return false; }
    m_g.reset(new Gear);
    auto& c = m_g->core;
    c.Init(gearsys::GS_PIXEL_BGRA8888);
    if (boot && c.GetMemory()->LoadBootromFromBuffer(boot->data(), int(boot->size()), true)) c.GetMemory()->EnableBootromGG(true);
    // (the name's ending is what makes it a Game Gear cartridge; those that want Master System mode are known)
    // Games that came out everywhere look at which country's console they are in. One sold only in Japan gets a Japanese one.
    m_japanOnly = (cart->size() >= 0x8000 && std::memcmp(cart->data() + 0x7ff0, "TMR SEGA", 8) == 0 && ((*cart)[0x7fff] >> 4) == 5);
    m_g->config.zone = m_japan || m_japanOnly ? gearsys::Cartridge::CartridgeJapanGG : gearsys::Cartridge::CartridgeExportGG;
    if (!c.LoadROMFromBuffer(cart->data(), int(cart->size()), &m_g->config, "game.gg")) { m_g.reset(); error = "This cartridge's board isn't known"; return false; }
    gearsys::GS_RuntimeInfo info {};
    c.GetRuntimeInfo(info);
    m_w = std::clamp(info.screen_width, 1, 256); m_h = std::clamp(info.screen_height, 1, 224); m_fps = info.fps;
    m_pad = 0;
    return true;
}

void GameGearCore::setOption(int id, int value)
{
    if (id != 0) return;
    m_japan = value == 1;
    if (m_g) reset();
}

void GameGearCore::reset()
{
    if (!m_g) return;
    // the cartridge's battery keeps its memory
    std::stringstream s;
    auto* rule = m_g->core.GetMemory()->GetCurrentRule();
    bool keep = rule && rule->PersistedRAM();
    if (keep) rule->SaveRam(s);
    m_g->config.zone = m_japan || m_japanOnly ? gearsys::Cartridge::CartridgeJapanGG : gearsys::Cartridge::CartridgeExportGG;
    m_g->core.ResetROM(&m_g->config);
    rule = m_g->core.GetMemory()->GetCurrentRule();
    if (keep && rule) rule->LoadRam(s, int32_t(s.str().size()));
    m_pad = 0;
}

void GameGearCore::runFrame()
{
    if (!m_g) return;
    int n = 0;
    m_g->core.RunToVBlank(reinterpret_cast<uint8_t*>(m_frame.data()), m_chunk.data(), &n);
    m_audio.insert(m_audio.end(), m_chunk.begin(), m_chunk.begin() + std::clamp(n, 0, int(m_chunk.size())));
    if (m_audio.size() > 44100) m_audio.erase(m_audio.begin(), m_audio.end() - 8820);
}

size_t GameGearCore::readAudio(int16_t* out, size_t max)
{
    size_t n = std::min(max, m_audio.size()) & ~size_t(1);
    std::copy_n(m_audio.begin(), n, out);
    m_audio.erase(m_audio.begin(), m_audio.begin() + long(n));
    return n;
}

void GameGearCore::setInputs(uint32_t p)
{
    if (!m_g || p == m_pad) return;
    using namespace gearsys;
    static const GS_Keys keys[7] = { Key_Up, Key_Down, Key_Left, Key_Right, Key_1, Key_2, Key_Start };
    for (int i = 0; i < 7; i++) if ((p ^ m_pad) >> i & 1) {
        if (p >> i & 1) m_g->core.KeyPressed(Joypad_1, keys[i]); else m_g->core.KeyReleased(Joypad_1, keys[i]);
    }
    m_pad = p;
}

bool GameGearCore::mediaInsert(int drive, const std::string& path, std::string& error)
{
    auto* rule = m_g ? m_g->core.GetMemory()->GetCurrentRule() : nullptr;
    if (drive != 0 || !rule) { error = "There is no cartridge"; return false; }
    std::ifstream f(path, std::ios::binary);
    if (!f) { error = "Can't open the save"; return false; }
    std::stringstream s; s << f.rdbuf();
    m_saved = s.str();
    if (m_saved.empty() || !rule->LoadRam(s, int32_t(m_saved.size()))) { m_saved.clear(); error = "Not this cartridge's save"; return false; }
    return true;
}

bool GameGearCore::mediaSave(int drive, const std::string& path)
{
    auto* rule = m_g ? m_g->core.GetMemory()->GetCurrentRule() : nullptr;
    if (drive != 0 || !rule || !rule->PersistedRAM()) return false;
    std::stringstream s; rule->SaveRam(s);
    std::string now = s.str();
    if (now.empty() || now == m_saved) return false;
    std::ofstream f(path, std::ios::binary); f.write(now.data(), std::streamsize(now.size()));
    if (!f) return false;
    m_saved = now;
    return true;
}

// RetroAchievements' map: the console's 8 KB, then the cartridge's memory
void GameGearCore::memory(std::vector<MemRegion>& out)
{
    if (!m_g) return;
    auto* mem = m_g->core.GetMemory();
    out.push_back({ "ram", mem->GetMemoryMap() + 0xc000, 0x2000 });
    if (auto* rule = mem->GetCurrentRule()) if (rule->GetRamBanks() && rule->GetRamSize() > 0) out.push_back({ "cart", rule->GetRamBanks(), size_t(rule->GetRamSize()) });
}

bool GameGearCore::saveState(std::vector<uint8_t>& out)
{
    size_t n = 0;
    if (!m_g || !m_g->core.SaveState(static_cast<uint8_t*>(nullptr), n) || !n) return false;
    out.resize(n);
    if (!m_g->core.SaveState(out.data(), n)) return false;
    out.resize(n);
    return true;
}

bool GameGearCore::loadState(const std::vector<uint8_t>& in)
{
    if (!m_g || !m_g->core.LoadState(in.data(), in.size())) return false;
    uint32_t p = m_pad;                // the buttons as they are now, not as they were
    m_pad = ~p & 0x7f; setInputs(p);
    return true;
}
