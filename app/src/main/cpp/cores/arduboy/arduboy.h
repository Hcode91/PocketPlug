// PocketPlug - Arduboy (2016) and Arduboy FX (2021), the credit card sized open-source handhelds
// SPDX-License-Identifier: GPL-3.0-or-later
//
// Ardens (Peter Brown) does the emulating: the ATmega32U4 @ 16 MHz, the 128 x 64 OLED, the two-pin speaker, the RGB light and
// the FX's 16 MB flash chip. This is the way in and out of it. There's no BIOS: a game is the whole program (.hex), or an
// .arduboy archive, which can hold an FX game's data too. An FX game may also come as a .hex and a .bin.
//
// Inputs: 0 up, 1 down, 2 left, 3 right, 4 A, 5 B.   mediaActivity: the light's colour, 0xRRGGBB.
// Media 0: what the game saved (EEPROM, and what it wrote to the FX's chip).

#pragma once
#include "../../core_api.h"
#include <memory>

class ArduboyCore : public Core {
public:
    explicit ArduboyCore(bool fx);
    ~ArduboyCore() override;
    bool load(const std::vector<RomFile>& roms, std::string& error) override;
    void reset() override;
    void runFrame() override;
    const uint32_t* frameBuffer() const override { return m_frame; }
    int frameWidth() const override { return 128; }
    int frameHeight() const override { return 64; }
    double refreshRate() const override { return 60; }
    int sampleRate() const override;
    int audioChannels() const override { return 1; }
    size_t readAudio(int16_t* out, size_t maxSamples) override;
    void setInputs(uint32_t pressed) override { m_pad = pressed; }
    int mediaActivity() override { return m_light; }
    bool mediaInsert(int drive, const std::string& path, std::string& error) override;
    bool mediaSave(int drive, const std::string& path) override;
    void memory(std::vector<MemRegion>& out) override;
    bool saveState(std::vector<uint8_t>& out) override;
    bool loadState(const std::vector<uint8_t>& in) override;

private:
    struct Unit;                       // Ardens, seen only by ardens.cpp
    std::unique_ptr<Unit> m_u;
    const bool m_fx;
    uint32_t m_frame[128 * 64] {};
    std::vector<int16_t> m_audio;
    std::string m_saved;               // the save as last written out
    uint32_t m_pad = 0;
    int m_light = 0;
};
