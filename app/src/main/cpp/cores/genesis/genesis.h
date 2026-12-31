// PocketPlug - Sega Genesis / Mega Drive (1988 console)
// SPDX-License-Identifier: GPL-3.0-or-later
//
// BlastEm (Mike Pavone) does the emulating; this is the way in and out of it, on common/retrohost. A cartridge is all it needs.
//
// Inputs, for player 1 in bits 0-15 and player 2 in 16-31: up 0, down 1, left 2, right 3, A 4, B 5, C 6, X 7, Y 8, Z 9, START 10, MODE 11.
// Options: 0 console (0 as the game says, 1 American, 2 Japanese, 3 European; starts again), 1 pads (0 six buttons, 1 three).
// Media 0: the cartridge's battery.

#pragma once
#include "../../common/retrohost.h"

class GenesisCore : public RetroHost {
public:
    GenesisCore();
    bool load(const std::vector<RomFile>& roms, std::string& error) override;
    void setOption(int id, int value) override;
    void memory(std::vector<MemRegion>& out) override;

protected:
    int16_t input(unsigned port, unsigned device, unsigned index, unsigned id) override;

private:
    std::vector<uint8_t> m_cart; std::string m_path;
};
