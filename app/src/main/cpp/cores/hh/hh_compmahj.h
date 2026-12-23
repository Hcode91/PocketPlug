// PocketPlug - Nintendo Computer Mah-jong Yakuman (1983)
// SPDX-License-Identifier: BSD-3-Clause
//
// MAME only has the ROM and a skeleton driver, so the machine around the CPU was worked out from the
// program: an LH5801 with 8 KB of ROM at E000 and 256 bytes of RAM at 8000, a dot-matrix LCD at
// 0000-0002, and an LH5811-type port chip at 0008-000F.
//
// LCD, 20 characters of 8 dots by 32 lines, in two halves of ten characters:
//   0000  bit 6 set: how the address moves (bits 4-3: 10 forwards, 01 backwards; bits 2-0: 101 = eleven
//         lines a character, 010 = ten); otherwise bit 0 picks the half
//   0001  bit 7 set: character 0-9; otherwise the first line
//   0002  one line of a character (8 dots); after the last line it goes on to the next character
// Lines 0-10 and 21-31 are the two rows of tiles, 11-20 the text row (19 characters; the last cell of the
// second half is the row of custom marks at its end).
//
// Keys: port A bits 0-2 low pick eight keys each, read on the IN port. Port A bit 5 is the 1 / 2 player
// switch (low = two players); port A 6-7 and port B are the cable to a second machine, which
// isn't emulated.
//
// Options: 0 players (0 = one, 1 = two), 1 = the test program (port B held high at power-on).
// Input bits 0-23: the key matrix, 8 to a column (0-13 = tiles A to N).

#pragma once
#include "hh_base.h"
#include "../../common/lh5801.h"

class HhCompMahjCore : public HhBase, private LH5801::Host {
public:
    HhCompMahjCore() : m_cpu(this) {}
    void memory(std::vector<MemRegion>& out) override { out.push_back({ "ram", m.ram, sizeof(m.ram) }); }
    bool load(const std::vector<RomFile>& roms, std::string& error) override;
    void reset() override;
    void runFrame() override;
    bool saveState(std::vector<uint8_t>& out) override;
    bool loadState(const std::vector<uint8_t>& in) override;
    static bool known(const std::string& game) { return game == "compmahj"; }

private:
    int runCpu(int n) override;
    uint64_t now() const override { return m_cpu.s.total; }
    uint8_t read(uint16_t a) override;
    void write(uint16_t a, uint8_t d) override;
    uint8_t inPort() override;
    void timerLoaded(int value) override;
    void speaker(int level) override { speakerLevel(level ? 1.0 : 0.0); }
    void draw();

    LH5801 m_cpu;
    uint8_t m_rom[0x2000] = {};
    struct State {
        uint8_t ram[0x100];
        uint8_t lcd[2][32][10];
        uint8_t half, mode, line, line0, chr;
        uint8_t reg[16];                 // port chip
        uint8_t shown[32][160];          // how dark each dot is (liquid crystal is slow)
        int64_t timerAt;                 // cycle the counter runs out, -1 = stopped
    } m = {};
};
