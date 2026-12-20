// PocketPlug - Commodore 64 Direct-to-TV, on VICE
// SPDX-License-Identifier: GPL-2.0-or-later
//
// VICE (GPL-2.0-or-later; the VICE team) emulates the C64 DTV fully: the 6510 with the DTV's extra
// opcodes and registers, the DTV VIC-II with its 256-colour chunky modes, the DMA and blitter, and
// the DTV's 2 MB flash that holds the 30 games and their menu. Its libretro edition is built into
// PocketPlug as a static library (third_party/vice_dtv), all names carrying a vdtv_ prefix; this core
// is the small libretro host for it. The user's MAME c64dtv set gives the flash (flash.u2), which
// VICE knows as dtvrom.bin.
//
// Inputs: bit 0 fire, bits 4-7 up / down / left / right (the stick).

#pragma once
#include "../../core_api.h"
#include <string>
#include <vector>

class C64DtvCore : public Core {
public:
    C64DtvCore();
    ~C64DtvCore() override;
    bool load(const std::vector<RomFile>& roms, std::string& error) override;
    void reset() override;
    void runFrame() override;
    const uint32_t* frameBuffer() const override { return m_frame.data(); }
    int frameWidth() const override { return kW; }
    int frameHeight() const override { return kH; }
    double refreshRate() const override { return m_fps; }
    int sampleRate() const override { return m_rate; }
    size_t readAudio(int16_t* out, size_t maxSamples) override;
    void setInputs(uint32_t pressed) override { m_inputs = pressed; }
    void memory(std::vector<MemRegion>& out) override;
    bool saveState(std::vector<uint8_t>& out) override;
    bool loadState(const std::vector<uint8_t>& in) override;

    static bool env(unsigned cmd, void* data);
    static void video(const void* data, unsigned width, unsigned height, size_t pitch);
    static size_t audioBatch(const int16_t* data, size_t frames);
    static void audioSample(int16_t l, int16_t r);
    static void inputPoll();
    static int16_t inputState(unsigned port, unsigned device, unsigned index, unsigned id);

    static constexpr int kW = 384, kH = 272;   // the PAL picture with its borders

private:
    std::vector<uint32_t> m_frame;
    std::vector<int16_t> m_audio;
    uint32_t m_inputs = 0;
    bool m_loaded = false, m_rgb565 = true;
    int m_rate = 48000;
    double m_fps = 50.125;
    std::string m_dir, m_save;
};
