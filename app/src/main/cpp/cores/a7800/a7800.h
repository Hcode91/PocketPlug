// PocketPlug - Atari 7800 ProSystem
// SPDX-License-Identifier: GPL-3.0-or-later
//
// ProSystem does the emulating (third_party/prosystem); this is the way in and out of it, on common/retrohost. The console's own ROM isn't needed.
//
// Inputs, for player 1 in bits 0-5 and player 2 in 8-13: up, down, left, right, left button, right button; 16 SELECT, 17 RESET, 18 PAUSE.
// Options: 0 left difficulty, 1 right difficulty (0 = B, 1 = A).
#pragma once
#include "../../common/retrohost.h"

class Atari7800Core : public RetroHost {
public:
    Atari7800Core();
    bool load(const std::vector<RomFile>& roms, std::string& error) override;
    void setInputs(uint32_t in) override { m_pad = in; }
    void setAnalog(int, float, float) override {}
    void setOption(int id, int value) override { if (id == 0 || id == 1) m_diff[id] = value & 1; }
    void memory(std::vector<MemRegion>& out) override;

protected:
    int16_t input(unsigned port, unsigned device, unsigned index, unsigned id) override;

private:
    std::vector<uint8_t> m_cart;
    uint32_t m_pad = 0;
    int m_diff[2] = { 0, 1 };
};
