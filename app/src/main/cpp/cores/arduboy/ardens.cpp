// PocketPlug - Ardens (third_party/ardens, MIT) with what it needs, as one file, and the core around it
// SPDX-License-Identifier: GPL-3.0-or-later

#pragma GCC diagnostic ignored "-Wunused-function"
#pragma GCC diagnostic ignored "-Wunused-variable"
#pragma GCC diagnostic ignored "-Wunused-parameter"
#pragma GCC diagnostic ignored "-Wsign-compare"
#pragma GCC diagnostic ignored "-Wswitch"
#ifdef __clang__
#pragma clang diagnostic ignored "-Wdeprecated-declarations"
#else
#pragma GCC diagnostic ignored "-Wdeprecated-declarations"
#pragma GCC diagnostic ignored "-Wclass-memaccess"
#endif

#define ARDENS_NO_SNAPSHOTS
#define ARDENS_NO_DEBUGGER
#define ARDENS_VERSION "0.25.14"
#define ARDENS_VERSION_MAJOR 0          // (written into states and saves)
#define ARDENS_VERSION_MINOR 25
#define ARDENS_VERSION_PATCH 14
#define yyjson_api static
#define MINIZ_NO_STDIO
#define MINIZ_NO_TIME

#include <algorithm>
#include <cstring>
#include <fstream>
#include <sstream>

#include "../../third_party/ardens/miniz/miniz.h"
#include "../../third_party/ardens/miniz/miniz_zip.h"
#include "../../third_party/ardens/yyjson/yyjson.h"

#include "../../third_party/ardens/src/absim_arduboy.cpp"
#include "../../third_party/ardens/src/absim_cpu_data.cpp"
#include "../../third_party/ardens/src/absim_decode.cpp"
#include "../../third_party/ardens/src/absim_disassemble.cpp"
#include "../../third_party/ardens/src/absim_execute.cpp"
#include "../../third_party/ardens/src/absim_led.cpp"
#include "../../third_party/ardens/src/absim_load_file.cpp"
#include "../../third_party/ardens/src/absim_merge_instrs.cpp"
#include "../../third_party/ardens/src/absim_reset.cpp"
#include "../../third_party/ardens/src/absim_snapshot.cpp"

#include "../../third_party/ardens/miniz/miniz.c"
#include "../../third_party/ardens/miniz/miniz_tdef.c"
#include "../../third_party/ardens/miniz/miniz_tinfl.c"
#include "../../third_party/ardens/miniz/miniz_zip.c"
#include "../../third_party/ardens/yyjson/yyjson.c"

#include "arduboy.h"

struct ArduboyCore::Unit { absim::arduboy_t a; };

ArduboyCore::ArduboyCore(bool fx) : m_fx(fx) {}
ArduboyCore::~ArduboyCore() = default;

int ArduboyCore::sampleRate() const { return 16000000 / int(absim::atmega32u4_t::SOUND_CYCLES); }

bool ArduboyCore::load(const std::vector<RomFile>& roms, std::string& error)
{
    const char* none = "Choose a game: the Arduboy does nothing without one";
    m_u.reset(new Unit);
    auto& a = m_u->a;
    a.program_state.cfg.usb_bus_state = decltype(a.program_state.cfg.usb_bus_state)(0);
    bool program = false;
    // the program first, its data after it
    for (int pass = 0; pass < 2; pass++) for (auto& r : roms) {
        if (r.data.size() < 16) continue;
        bool zip = r.data[0] == 'P' && r.data[1] == 'K';
        size_t i = 0;
        while (i < r.data.size() && i < 64 && (r.data[i] <= ' ' || r.data[i] == 0xef || r.data[i] == 0xbb || r.data[i] == 0xbf)) i++;
        bool hex = !zip && i < r.data.size() && r.data[i] == ':';
        if ((zip || hex) != (pass == 0) || (pass == 0 && program)) continue;
        absim::istrstream f(reinterpret_cast<const char*>(r.data.data()), std::streamsize(r.data.size()));
        std::string err = a.load_file(zip ? "game.arduboy" : hex ? "game.hex" : "game.bin", f);
        if (!err.empty()) { m_u.reset(); error = "This game can't be read: " + err; return false; }
        if (pass == 0) program = true;
    }
    if (!program) { m_u.reset(); error = none; return false; }
    if (!m_fx && !a.program_state.fxdata.empty()) { m_u.reset(); error = "This game needs the Arduboy FX's data chip: start it on the Arduboy FX"; return false; }
    a.reset();
    return true;
}

void ArduboyCore::reset()
{
    if (m_u) m_u->a.reset();           // (the EEPROM and the FX's chip keep what they hold)
}

void ArduboyCore::runFrame()
{
    if (!m_u) return;
    using namespace absim::reg;
    auto& a = m_u->a;
    auto on = [this](int bit) { return m_pad >> bit & 1; };
    uint8_t f = bit::PINF::PINF7 | bit::PINF::PINF6 | bit::PINF::PINF5 | bit::PINF::PINF4, e = bit::PINE::PINE6, b = bit::PINB::PINB4;
    if (on(0)) f &= uint8_t(~bit::PINF::PINF7);
    if (on(1)) f &= uint8_t(~bit::PINF::PINF4);
    if (on(2)) f &= uint8_t(~bit::PINF::PINF5);
    if (on(3)) f &= uint8_t(~bit::PINF::PINF6);
    if (on(4)) e = 0;
    if (on(5)) b = 0;
    auto& cpu = a.core_state.cpu;
    cpu.data[addr::PINF] = f; cpu.data[addr::PINE] = e; cpu.data[addr::PINB] = b;
    a.profiler_state.frame_bytes_total = 1024;
    cpu.enabled_autobreaks = 0;
    a.debugger_state.allow_nonstep_breakpoints = false;
    a.debugger_state.paused = false;
    a.peripherals.display.enable_filter = true;
    a.advance(1000000000000ull / 60);
    // the OLED's white has a little blue in it
    for (int i = 0; i < 128 * 64; i++) {
        uint32_t v = a.peripherals.display.filtered_pixels[size_t(i)];
        m_frame[i] = 0xff000000u | (v * 236 / 255) << 16 | (v * 246 / 255) << 8 | v;
    }
    for (auto s : cpu.sound_buffer) m_audio.push_back(int16_t(s));
    cpu.sound_buffer.clear();
    cpu.serial_bytes.clear();
    if (m_audio.size() > 50000) m_audio.erase(m_audio.begin(), m_audio.end() - 10000);
    uint8_t r = 0, g = 0, bl = 0; cpu.led_rgb(r, g, bl);
    m_light = r << 16 | g << 8 | bl;
}

size_t ArduboyCore::readAudio(int16_t* out, size_t max)
{
    size_t n = std::min(max, m_audio.size());
    std::copy_n(m_audio.begin(), n, out);
    m_audio.erase(m_audio.begin(), m_audio.begin() + long(n));
    return n;
}

bool ArduboyCore::mediaInsert(int drive, const std::string& path, std::string& error)
{
    std::ifstream f(path, std::ios::binary);
    if (drive != 0 || !m_u || !f) { error = "Can't open the save"; return false; }
    std::stringstream s; s << f.rdbuf();
    std::istringstream in(s.str());
    if (!m_u->a.load_savedata(in)) { error = "Not this game's save"; return false; }
    m_saved = s.str();
    m_u->a.reset();                    // it's put in before the game starts
    return true;
}

bool ArduboyCore::mediaSave(int drive, const std::string& path)
{
    if (drive != 0 || !m_u) return false;
    std::ostringstream s; m_u->a.save_savedata(s);
    std::string now = s.str();
    if (now.empty() || now == m_saved) return false;
    std::ofstream f(path, std::ios::binary); f.write(now.data(), std::streamsize(now.size()));
    if (!f) return false;
    m_saved = now;
    m_u->a.save_data_state.dirty = false;
    return true;
}

// RetroAchievements' map: the registers and the 2.5 KB of memory in one piece, then the EEPROM
void ArduboyCore::memory(std::vector<MemRegion>& out)
{
    if (!m_u) return;
    auto& cpu = m_u->a.core_state.cpu;
    out.push_back({ "ram", cpu.data.data(), 0xb00 });
    out.push_back({ "eeprom", cpu.eeprom.data(), 0x400 });
}

bool ArduboyCore::saveState(std::vector<uint8_t>& out)
{
    if (!m_u) return false;
    std::ostringstream s;
    if (!m_u->a.save_savestate(s).empty()) return false;
    std::string d = s.str();
    out.assign(d.begin(), d.end());
    return true;
}

bool ArduboyCore::loadState(const std::vector<uint8_t>& in)
{
    if (!m_u) return false;
    std::istringstream s(std::string(in.begin(), in.end()));
    return m_u->a.load_savestate(s).empty();
}
