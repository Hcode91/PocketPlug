// PocketPlug - MSX home computers: Sony HB-75P (MSX, 1984), Sony HB-F700P (MSX2, 1986), Sony HB-F1XV (MSX2+, 1989)
// SPDX-License-Identifier: GPL-3.0-or-later
//
// blueMSX does the emulating; this is the way in and out of it, on common/retrohost. It wants a folder with its machines in:
// that is made in the cache folder from the user's ROMs, cut up as MAME's msx2.cpp and msx2p.cpp say they are.
//
// Media 8: the folder for what games save (cartridge memory, changed disks: the disk files themselves aren't written to). Media 0: starts
// a cartridge, disk or tape (empty path: the computer alone). Media 1: another disk for the drive while it runs. A tape's loading command is typed for it.
// Inputs, joystick 1 in bits 0-5 and joystick 2 in 16-21: up, down, left, right, A, B. Option 0: a keyboard key for each of joystick 1's six
// (bits 0-7 the EC_ number, 8-10 which): the pad then is keys (0 = the joystick again).
// keyEvent: the key's number in blueMSX (EC_... in Src/Input/InputEvent.h). Option 1: 0 PAL / NTSC as the game says, 1 always 50 Hz, 2 60 Hz.

#pragma once
#include "../../common/retrohost.h"
#include <deque>

class MsxPcCore : public RetroHost {
public:
    explicit MsxPcCore(const std::string& id);
    bool load(const std::vector<RomFile>& roms, std::string& error) override;
    void reset() override;
    void runFrame() override;
    void keyEvent(int code, bool down) override;
    void setOption(int id, int value) override;
    bool mediaInsert(int drive, const std::string& path, std::string& error) override;
    bool mediaSave(int drive, const std::string& path) override { (void)drive; (void)path; return false; }
    void memory(std::vector<MemRegion>& out) override;

protected:
    int16_t input(unsigned port, unsigned device, unsigned index, unsigned id) override;

private:
    bool boot(const std::string& path, std::string& error);
    void type(const std::string& line);
    std::string m_id, m_game, m_line, m_config, m_configFile;
    bool m_down[96] = {};
    uint8_t m_padKeys[6] = {};
    struct Stroke { int key; bool shift; };
    std::deque<Stroke> m_typing; int m_wait = 0;
};
