// PocketPlug - Casio Loopy (My Seal Computer SV-100), on LoopyMSE
// SPDX-License-Identifier: GPL-3.0-or-later
//
// The machine is LoopyMSE (PSI, kasami, partlyhuman and contributors; GPL-3.0) in mse/: the
// SH7021 CPU, the VDP, the uPD937 sound engine, the pad and the cart. This file stands in for
// its SDL front end (src/sdl/main.cpp): it loads the BIOS, sound ROM and cartridge, runs a
// frame, converts the ARGB1555 picture and pulls the sound.

#include "loopy.h"
#include "mse/core/config.h"
#include "mse/core/loopy_io.h"
#include "mse/core/memory.h"
#include "mse/core/system.h"
#include "mse/input/input.h"
#include "mse/sound/sound.h"
#include "mse/video/video.h"

#include <cstring>

namespace {
constexpr size_t BIOS_SIZE = 0x8000;      // hd6437021.lsi302: the SH7021's mask ROM
constexpr size_t SOUND_SIZE = 0x80000;    // hn62434fa.lsi352: the uPD937's wave ROM
Config::SystemInfo g_config;

uint32_t rd32be(const std::vector<uint8_t>& v, size_t at)
{
    return uint32_t(v[at]) << 24 | uint32_t(v[at + 1]) << 16 | uint32_t(v[at + 2]) << 8 | v[at + 3];
}
}

LoopyCore::LoopyCore() : m_fb(W * H, 0xff000000) {}

LoopyCore::~LoopyCore() { stop(); }

bool LoopyCore::load(const std::vector<RomFile>& roms, std::string& error)
{
    for (auto& r : roms) {
        if (r.name == "hd6437021.lsi302") m_bios = r.data;
        else if (r.name == "hn62434fa.lsi352") m_sound = r.data;
        else if (!r.data.empty()) m_cart = r.data;
    }
    if (m_bios.size() != BIOS_SIZE) { error = "hd6437021.lsi302 (the Loopy BIOS) is needed"; return false; }
    if (m_sound.size() != SOUND_SIZE) { error = "hn62434fa.lsi352 (the Loopy sound ROM) is needed"; return false; }
    if (m_cart.size() < 0x480) { error = "No cartridge"; return false; }
    // The header's first word is where the checksummed area starts, inside the cart at 0Exxxxxx.
    // A dump with its bytes swapped in pairs (as MAME's software list keeps them) reads 00 0E xx xx:
    // put it back in the console's byte order.
    if (m_cart[0] != 0x0E) {
        if (m_cart[1] == 0x0E) {
            for (size_t i = 0; i + 1 < m_cart.size(); i += 2) std::swap(m_cart[i], m_cart[i + 1]);
        } else {
            error = "This isn't a Loopy cartridge (its header doesn't point into the cartridge at 0E000000)";
            return false;
        }
    }
    start();
    return true;
}

void LoopyCore::start()
{
    stop();
    g_config = Config::SystemInfo();
    g_config.bios_rom = m_bios;
    g_config.sound_rom = m_sound;
    g_config.cart.rom = m_cart;
    g_config.cart.rom_path = "cart.bin";
    // Battery RAM: the size the header gives (sramfirst..sramlast), blank (FF) to start with
    uint32_t sramFirst = rd32be(m_cart, 0x10), sramLast = rd32be(m_cart, 0x14);
    uint32_t sramSize = sramLast >= sramFirst ? sramLast - sramFirst + 1 : 0;
    if (sramSize > 0x20000) sramSize = 0x20000;
    g_config.cart.sram.assign(sramSize, 0xff);
    System::initialize(g_config);
    m_running = true;
    LoopyIO::update_pad(0xfffe, false);
    setInputs(m_inputs);
    m_audio.clear();
    m_audioFrac = 0;
}

void LoopyCore::stop()
{
    if (!m_running) return;
    System::shutdown(g_config);
    m_running = false;
}

void LoopyCore::reset()
{
    if (!m_cart.empty()) start();
}

void LoopyCore::runFrame()
{
    if (!m_running) return;
    System::run();

    // The picture: 256 wide, 224 or 240 lines tall (the rest shows the backdrop colour)
    const uint16_t* src = System::get_display_output();
    int lines = Video::get_display_scanlines();
    if (lines > H) lines = H;
    auto conv = [](uint16_t c) -> uint32_t {
        uint32_t r = c >> 10 & 31, g = c >> 5 & 31, b = c & 31;
        r = r << 3 | r >> 2; g = g << 3 | g >> 2; b = b << 3 | b >> 2;
        return 0xff000000u | r << 16 | g << 8 | b;
    };
    int top = (H - lines) / 2;
    uint32_t back = conv(Video::get_background_color());
    for (int y = 0; y < H; y++) {
        uint32_t* d = &m_fb[size_t(y) * W];
        int sy = y - top;
        if (sy < 0 || sy >= lines) { for (int x = 0; x < W; x++) d[x] = back; continue; }
        const uint16_t* s = src + size_t(sy) * Video::DISPLAY_WIDTH;
        for (int x = 0; x < W; x++) d[x] = conv(s[x]);
    }

    // The sound: a frame's worth at 48 kHz
    m_audioFrac += Sound::TARGET_SAMPLE_RATE / 60.0;
    int n = int(m_audioFrac);
    m_audioFrac -= n;
    size_t at = m_audio.size();
    m_audio.resize(at + size_t(n));
    Sound::render(m_audio.data() + at, n);
}

int LoopyCore::sampleRate() const { return Sound::TARGET_SAMPLE_RATE; }

size_t LoopyCore::readAudio(int16_t* out, size_t maxSamples)
{
    size_t n = std::min(maxSamples, m_audio.size());
    std::memcpy(out, m_audio.data(), n * sizeof(int16_t));
    m_audio.erase(m_audio.begin(), m_audio.begin() + long(n));
    return n;
}

void LoopyCore::setInputs(uint32_t pressed)
{
    m_inputs = pressed;
    if (!m_running) return;
    static const struct { uint32_t bit; int pad; } kMap[] = {
        { UP, Input::PAD_UP }, { DOWN, Input::PAD_DOWN }, { LEFT, Input::PAD_LEFT }, { RIGHT, Input::PAD_RIGHT },
        { A, Input::PAD_A }, { B, Input::PAD_B }, { C, Input::PAD_C }, { D, Input::PAD_D },
        { L1, Input::PAD_L1 }, { R1, Input::PAD_R1 }, { START, Input::PAD_START },
    };
    for (auto& m : kMap) LoopyIO::update_pad(m.pad, (pressed & m.bit) != 0);
}

void LoopyCore::memory(std::vector<MemRegion>& out)
{
    if (uint8_t* ram = Memory::ram_ptr()) out.push_back({ "ram", ram, size_t(Memory::RAM_SIZE) });
}
