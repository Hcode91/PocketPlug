// PocketPlug - Atari Jaguar (1993 console)
// SPDX-License-Identifier: GPL-3.0-or-later
//
// Virtual Jaguar does the emulating; this is the way in and out of it, on common/retrohost. The console's own two programs
// (jagboot.rom, jagwave.rom) come from the user's files. Cartridges only, no CDs.
//
// Inputs, for player 1 in bits 0-7 and player 2 in 8-15: up 0, down 1, left 2, right 3, A 4, B 5, C 6; OPTION 16, PAUSE 17, and player 2's 18, 19.
// keyEvent: the pad's twelve keys, player * 16 + 0-9, 10 = *, 11 = #.
// Options: 0 television (0 American, 1 European; starts again), 1 start (0 straight into the game, 1 with the console's own start;
// starts again), 2 smoother shading, 3 how fast its two fast processors go (0 as made, 1 x 1.5, 2 x 2).
// Media 0: the cartridge's memory.
#pragma once
#include "../../common/retrohost.h"

class JaguarCore : public RetroHost {
public:
    JaguarCore();
    bool load(const std::vector<RomFile>& roms, std::string& error) override;
    void setOption(int id, int value) override;
    void setInputs(uint32_t pressed) override { m_in = pressed; pads(); }
    void keyEvent(int code, bool down) override;
    void memory(std::vector<MemRegion>& out) override;

protected:
    int16_t input(unsigned, unsigned, unsigned, unsigned) override { return 0; }

private:
    void pads();
    void again();
    std::vector<uint8_t> m_cart; std::string m_path;
    uint32_t m_keys = 0;
};
