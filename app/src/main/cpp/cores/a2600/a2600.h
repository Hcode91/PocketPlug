// PocketPlug - Atari 2600 Video Computer System
// SPDX-License-Identifier: GPL-3.0-or-later
//
// Stella does the emulating (third_party/stella); this is the way in and out of it, on common/retrohost. No system ROM.
//
// Inputs, for player 1 in bits 0-5 and player 2 in 8-13: up, down, left, right, fire, a two-button pad's other button; 16 SELECT, 17 RESET.
// setAnalog(0 / 1, x): the first and the second paddle, -1 to 1; their buttons are the players' fire.
// Keys: 0-11 the left keypad's 1 2 3 4 5 6 7 8 9 * 0 #, 12-23 the right one's.
// Options: 0 left difficulty, 1 right difficulty (0 = B, 1 = A), 2 black and white.
// mediaActivity bits 29-30: the left controller (0 joystick, 1 paddles, 2 keypad); bit 31: a keypad on the right.
#pragma once
#include "../../common/retrohost.h"

class Atari2600Core : public RetroHost {
public:
    Atari2600Core();
    bool load(const std::vector<RomFile>& roms, std::string& error) override;
    void setInputs(uint32_t in) override { m_pad = in; }
    void setAnalog(int stick, float x, float y) override { (void)y; if (stick == 0) m_x = x; else if (stick == 1) m_y = x; }
    void keyEvent(int code, bool down) override { if (code >= 0 && code < 24) { if (down) m_keys |= 1u << code; else m_keys &= ~(1u << code); } }
    void setOption(int id, int value) override;
    int mediaActivity() override;
    void memory(std::vector<MemRegion>& out) override;

protected:
    int16_t input(unsigned port, unsigned device, unsigned index, unsigned id) override;

private:
    std::vector<uint8_t> m_cart;
    uint32_t m_pad = 0, m_keys = 0;
    int m_diff[2] = { 0, 0 }, m_bw = 0, m_kind = 0;
};
