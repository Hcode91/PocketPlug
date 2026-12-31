// PocketPlug - Nintendo Entertainment System (1985 console) and the Famicom
// SPDX-License-Identifier: GPL-3.0-or-later
//
// Nestopia UE does the emulating; this is the way in and out of it, on common/retrohost. A cartridge is all it needs (.nes, .unf).
//
// Inputs, for player 1 in bits 0-7 and player 2 in 16-23: up 0, down 1, left 2, right 3, B 4, A 5, SELECT 6, START 7.
// setAnalog(0): the light gun or the paddle, -1 to 1 over the picture; touching fires, x above 1 = let go.
// Options: 0 console (0 as the game says, 1 NTSC, 2 PAL, 3 Famicom; starts again), 1 port 2 (0 as the game says, 1 pad, 2 light gun, 3 paddle),
// 2 all sprites on a line (no flicker). Media 0: the cartridge's battery. mediaActivity bit 29: a gun or paddle is plugged in.

#pragma once
#include "../../common/retrohost.h"

class NesCore : public RetroHost {
public:
    NesCore();
    bool load(const std::vector<RomFile>& roms, std::string& error) override;
    void setOption(int id, int value) override;
    int mediaActivity() override;
    void memory(std::vector<MemRegion>& out) override;

protected:
    int16_t input(unsigned port, unsigned device, unsigned index, unsigned id) override;

private:
    void plug();
    std::vector<uint8_t> m_cart; std::string m_path;
    int m_port2 = 0;
};
