// PocketPlug - Commodore Amiga CD32
// SPDX-License-Identifier: GPL-3.0-or-later
//
// PUAE does the emulating (third_party/uae); this is the way in and out of it, on common/retrohost.
//
// load: the ROM, and the disc if there is one. Media 8: the folder for the console's memory of saved games (before load, too). Media 0: a disc (.cue .chd .iso .bin or .zip of them), empty path = none.
// Inputs: RetroHost's Pad bits, 0-15 player 1, 16-31 player 2. On the CD32's pad: B = red, A = blue, Y = green, X = yellow, L / R, START = play / pause.
// Option 1: 0 PAL, 1 NTSC (from the next start). Option 3: 1 = 8 MB more memory (from the next start).
#pragma once
#include "../../common/retrohost.h"

class AmigaCore : public RetroHost {
public:
    AmigaCore();
    bool load(const std::vector<RomFile>& roms, std::string& error) override;
    bool wantsRomPaths() const override { return true; }
    void reset() override;
    void setOption(int id, int value) override;
    bool mediaInsert(int drive, const std::string& path, std::string& error) override;
    bool mediaSave(int, const std::string&) override { return false; }

private:
    bool boot(const std::string& path, std::string& error);
    std::string m_game;
    int m_fast = 0;
};
