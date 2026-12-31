// PocketPlug - Amstrad CPC 464 and CPC 6128
// SPDX-License-Identifier: GPL-3.0-or-later
//
// Caprice32 does the emulating (third_party/cap32); this is the way in and out of it, on common/retrohost.
//
// Media 8: the folder for what is written to disks (files of their own, the images stay as they are). Media 0: a disk (.dsk), tape (.cdt),
// snapshot (.sna) or cartridge (.cpr), started by itself; empty path: the computer alone. 1: another disk for drive A or tape while it runs;
// 3: drive B. mediaSave: writes down what the disks have been given.
// Inputs, joystick 1 in bits 0-5 and joystick 2 in 16-21: up, down, left, right, fire 1, fire 2.
// Option 1: start again; 2: 1 = green screen; 3: tape 0 stop, 1 play, 2 rewind; 4: 1 = tapes at high speed; 6: 1 = start with nothing in.
// Keys: row * 8 + bit of the keyboard matrix. mediaActivity as in RetroHost, with bit 29 = drive, 30 = tape running.
#pragma once
#include "../../common/retrohost.h"

class CpcCore : public RetroHost {
public:
    explicit CpcCore(bool cpc464);
    bool load(const std::vector<RomFile>& roms, std::string& error) override;
    void reset() override;
    void runFrame() override;
    void keyEvent(int code, bool down) override;
    void setOption(int id, int value) override;
    int mediaActivity() override;
    bool mediaInsert(int drive, const std::string& path, std::string& error) override;
    bool mediaSave(int drive, const std::string& path) override;
    void mediaEject(int drive) override;
    void memory(std::vector<MemRegion>& out) override;

protected:
    int16_t input(unsigned, unsigned, unsigned, unsigned) override { return 0; }

private:
    bool boot(const std::string& path, std::string& error);
    bool m_464, m_dos = false;
    std::string m_game;
    uint8_t m_down[10] = {};
};
