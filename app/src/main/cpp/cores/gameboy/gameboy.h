// PocketPlug - Nintendo Game Boy (1989), Game Boy Color (1998) and Game Boy Advance (2001)
// SPDX-License-Identifier: GPL-3.0-or-later
//
// mGBA does the emulating; this is the way in and out of it, on common/retrohost. The cartridge is the last file of load(). The
// boot ROMs are optional: dmg_boot.bin, gbc_boot.1 + .2 (or gbc_bios.bin in one piece), gba.bin.
//
// Inputs: up 0, down 1, left 2, right 3, B 4, A 5, SELECT 6, START 7, L 8, R 9.
// Options: 0 (Game Boy) what it's played on: 0 a Game Boy, 1 Super Game Boy, 2 Game Boy Color, 3 Game Boy Advance; starts again.
//   1 colours of the Game Boy's screen: 0 green, 1 Pocket, 2 Light, 3 grey. 2: 1 = the slow screen's ghosting. 3: 1 = a colour screen's own
//   dull colours. 4: how bright the sun is, 0-10 (Boktai). Media 0: the cartridge's battery, with its clock; 5: a card's dotcode
//   (.raw .bin) for the e-Reader cartridge, up to 16 wait their turn, an empty path takes them back. mediaActivity: 1 << 29 = cards are waiting.
#pragma once
#include "../../common/retrohost.h"

class GameBoyCore : public RetroHost {
public:
    enum Kind { DMG, CGB, AGB };
    explicit GameBoyCore(Kind kind);
    bool load(const std::vector<RomFile>& roms, std::string& error) override;
    void setOption(int id, int value) override;
    void memory(std::vector<MemRegion>& out) override;
    bool mediaInsert(int drive, const std::string& path, std::string& error) override;
    int mediaActivity() override;

protected:
    int16_t input(unsigned port, unsigned device, unsigned index, unsigned id) override;

private:
    bool begin(std::string& error);
    void shades();
    const Kind m_kind;
    int m_on = 0, m_shade = 0;
    std::vector<uint8_t> m_cart, m_boot[3]; std::string m_path;
};
