// PocketPlug - Busicom 141-PF printing calculator (1971, the Intel 4004's first job)
// SPDX-License-Identifier: GPL-2.0-or-later
//
// Written after MAME's skeleton/busicom.cpp and busicom_v.cpp (Miodrag Milanovic; BSD-3-Clause):
// a 4004 at 750 kHz running five 4001 ROMs (1,280 bytes), 4002 RAM, a 4003 shift register
// scanning the keyboard's ten columns and another feeding the printer's 20 hammers, the
// printer drum's sector pulses on TEST (a new character comes round every 28 ms), and the
// memory / overflow / minus lamps on a 4002 output port.
//
// The frame is the paper (the last 11 printed lines of 17 columns, red lines in red, 680 x 484)
// with the three lamps in a 40-pixel strip under it: 680 x 524.
// Keys: keyEvent(line * 4 + bit) for MAME's LINE0-LINE7 (CM RM M- M+ / SQRT % M=- M=+ /
// diamond / * = / - + diamond2 000 / 9 6 3 . / 8 5 2 00 / 7 4 1 0 / Sign EX CE C); 40 = paper feed.
// Options: 0 the decimal point switch (0-6, 8), 1 rounding (0 FL, 1 /N, 8 5/4).

#pragma once
#include "../../core_api.h"
#include "../nixie4004/i4004.h"
#include <vector>

class BusicomCore : public Core, private I4004Bus {
public:
    BusicomCore();
    bool load(const std::vector<RomFile>& roms, std::string& error) override;
    void reset() override;
    void runFrame() override;
    const uint32_t* frameBuffer() const override { return m_frame.data(); }
    int frameWidth() const override { return 680; }
    int frameHeight() const override { return 524; }
    double refreshRate() const override { return 50.0; }
    int sampleRate() const override { return 44100; }
    size_t readAudio(int16_t* out, size_t maxSamples) override;
    void setInputs(uint32_t) override {}
    void keyEvent(int code, bool down) override;
    void setOption(int id, int value) override;
    // achievements: the 4002 RAM, and the paper (11 lines x 17 columns of drum codes, then the 11 red flags)
    void memory(std::vector<MemRegion>& out) override
    {
        out.push_back({ "ram", m_cpu.ram, sizeof(m_cpu.ram) });
        out.push_back({ "paper", &m_s.line[0][0], sizeof(m_s.line) + sizeof(m_s.lineRed) });
    }
    bool saveState(std::vector<uint8_t>& out) override;
    bool loadState(const std::vector<uint8_t>& in) override;

private:
    uint8_t romRead(uint16_t addr) override { return addr < sizeof(m_rom) ? m_rom[addr] : 0xff; }
    uint8_t romPortRead(uint16_t addr) override;
    void romPortWrite(uint16_t addr, uint8_t v) override;
    void ramPortWrite(uint8_t addr, uint8_t v) override;
    bool testPin() override { return m_s.timer != 0; }
    void render();

    I4004 m_cpu;
    uint8_t m_rom[0x500];
    std::vector<uint32_t> m_frame;
    std::vector<int16_t> m_audio;
    double m_samplesDue = 0;

    struct State {
        uint8_t keys[10];
        uint32_t kbdShifter, prnShifter;
        uint8_t timer, drum, lamps, paperKey;
        uint8_t line[11][17], lineRed[11];
        int32_t timerCycles, hammer;   // hammer: frames left of the print sound
    } m_s;
};
