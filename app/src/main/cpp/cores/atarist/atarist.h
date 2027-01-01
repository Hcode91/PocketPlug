// PocketPlug - Atari ST
// SPDX-License-Identifier: GPL-3.0-or-later
//
// Hatari does the emulating (third_party/hatari); this is the way in and out of it, on common/retrohost.
//
// Media 8: the folder for the machine's own files (its TOS as the emulator wants it, the disk for your own things). Media 0: a disk
// (.st .msa .dim .stx .ipf), started by itself; empty path: the computer alone. 1: another disk for drive A while it runs; 3: drive B,
// empty path = your own disk (720 KB, made the first time). mediaSave writes down what the disks have been given.
// Inputs, joystick 1 (the usual one) in bits 0-4 and joystick 0 in 16-20: up, down, left, right, fire.
// setAnalog(9, dx, dy): the mouse, moved by so many of the ST's points since the last frame; mouse buttons: bits 8 left, 5 right.
// Option 1: start again; 2: TOS 0 = 1.02, 1 = 1.00, 2 = 1.04; 3: 1 = the black and white monitor; 4: memory 0 = 1 MB, 1 = 512 KB, 2 = 4 MB;
// 5: 1 = borders shown; 6: joystick 0 in port 0 instead of the mouse; 7: 1 = no drive noises; 8: 1 = fast disks.
// Keys: the ST's own numbers for them (Esc 1 ... ). mediaActivity as in RetroHost, with bit 29 = drive A, 30 = drive B turning.
#pragma once
#include "../../common/retrohost.h"

class AtariStCore : public RetroHost {
public:
    AtariStCore();
    ~AtariStCore() override;
    bool load(const std::vector<RomFile>& roms, std::string& error) override;
    void reset() override;
    void runFrame() override;
    void setInputs(uint32_t in) override { m_pad = in; }
    void setAnalog(int stick, float x, float y) override { if (stick == 9) { m_dx += x; m_dy += y; } }
    void keyEvent(int code, bool down) override;
    void setOption(int id, int value) override;
    int mediaActivity() override;
    bool mediaInsert(int drive, const std::string& path, std::string& error) override;
    bool mediaSave(int drive, const std::string& path) override;
    void mediaEject(int drive) override;
    void memory(std::vector<MemRegion>& out) override;

protected:
    int16_t input(unsigned port, unsigned device, unsigned index, unsigned id) override;

private:
    bool boot(const std::string& path, std::string& error);
    std::vector<uint8_t> m_tos[3];
    std::string m_game;
    uint32_t m_pad = 0;
    float m_dx = 0, m_dy = 0;
    int m_which = 0;
    bool m_port0 = false;
};
