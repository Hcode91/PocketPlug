// PocketPlug - Atari Lynx
// SPDX-License-Identifier: GPL-3.0-or-later
//
// Handy does the emulating (third_party/handy); this is the way in and out of it, on common/retrohost. The user's own start
// program (lynxboot.img, lynxa.bin in lynx.zip, or lynx.bin) runs first; without it Handy starts the game by itself.
//
// Inputs: 0 up, 1 down, 2 left, 3 right, 4 A, 5 B, 6 Option 1, 7 Option 2, 8 Pause. Options: 0 which way round the picture is
// (0 = as the game says, 1 = lying, 2 = upright, turned right, 3 = upside down, 4 = upright, turned left); 1: 1 = the screen's afterglow.
#pragma once
#include "../../common/retrohost.h"

class AtariLynxCore : public RetroHost {
public:
    AtariLynxCore();
    bool load(const std::vector<RomFile>& roms, std::string& error) override;
    void setInputs(uint32_t in) override { m_pad = in; }
    void setAnalog(int, float, float) override {}
    void setOption(int id, int value) override;
    void memory(std::vector<MemRegion>& out) override;

protected:
    int16_t input(unsigned port, unsigned device, unsigned index, unsigned id) override;

private:
    std::vector<uint8_t> m_cart;
    uint32_t m_pad = 0;
};
