// PocketPlug - Sega Game Gear (1990 handheld)
// SPDX-License-Identifier: GPL-3.0-or-later
//
// Gearsystem (Ignacio Sanchez) does the emulating: the Z80, the 315-5377 video chip, the stereo sound chip and the
// cartridges' boards with their battery RAM or EEPROM. This is the way in and out of it. The Majesco console's 1 KB
// start-up ROM (majbios.rom) runs first if it's there; without it a game starts at once, as on the consoles before it.
//
// The frame is 160 x 144; a cartridge that puts the console into Master System mode gives 256 x 192.
// Inputs: 0 up, 1 down, 2 left, 3 right, 4 button 1, 5 button 2, 6 START.
// Option 0: 1 = a console sold in Japan (some games change their name and language). It starts again.
// Media 0: what the cartridge saves.

#pragma once
#include "../../core_api.h"
#include <memory>

class GameGearCore : public Core {
public:
    GameGearCore();
    ~GameGearCore() override;
    bool load(const std::vector<RomFile>& roms, std::string& error) override;
    void reset() override;
    void runFrame() override;
    const uint32_t* frameBuffer() const override { return m_frame.data(); }
    int frameWidth() const override { return m_w; }
    int frameHeight() const override { return m_h; }
    double refreshRate() const override { return m_fps; }
    int sampleRate() const override { return 44100; }
    int audioChannels() const override { return 2; }
    size_t readAudio(int16_t* out, size_t maxSamples) override;
    void setInputs(uint32_t pressed) override;
    void setOption(int id, int value) override;
    bool mediaInsert(int drive, const std::string& path, std::string& error) override;
    bool mediaSave(int drive, const std::string& path) override;
    void memory(std::vector<MemRegion>& out) override;
    bool saveState(std::vector<uint8_t>& out) override;
    bool loadState(const std::vector<uint8_t>& in) override;

private:
    struct Gear;                       // Gearsystem, seen only by gearsystem.cpp
    std::unique_ptr<Gear> m_g;
    std::vector<uint32_t> m_frame;
    std::vector<int16_t> m_audio, m_chunk;
    std::string m_saved;               // the cartridge's memory as last written out
    bool m_japan = false, m_japanOnly = false;
    uint32_t m_pad = 0;
    int m_w = 160, m_h = 144;
    double m_fps = 59.92274;
};
