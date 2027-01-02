// PocketPlug - Mera-Elzab Meritum I Model 1 (1983) and Model 2 (1985)
// SPDX-License-Identifier: BSD-3-Clause
//
// Written after MAME's trs/meritum.cpp (Robbbert; BSD-3-Clause): a Polish TRS-80 Model I Level II with a U880D at 2.5 MHz, 16 or 48 KB,
// text of 64 x 16 with 128 x 48 blocks, a tape recorder that is also the sound. No disks, no printer, no three-voice sound board.
//
// Media 0 = a program, loaded and started: a tape (.wav, or the TRS-80's .cas, played at this machine's speed) or a TRS-80
// command file (.cmd); 1 = the tape it saves to (.wav); 2 = put in only. Options: common/homecore.h; 10: picture 0 white, 1 green,
// 2 amber. Keys: row * 8 + bit as in MAME (48 ENTER, 50 BREAK, 51-54 arrows, 55 space, 56 SHIFT). Inputs: the arrows and space.
#pragma once
#include "../../common/homecore.h"
#include "../../common/z80/z80.h"

class MeritumCore : public HomeCore {
public:
    explicit MeritumCore(int model);
    bool load(const std::vector<RomFile>& roms, std::string& error) override;
    void reset() override;
    const uint32_t* frameBuffer() const override { return m_frame.data(); }
    int frameWidth() const override { return W; }
    int frameHeight() const override { return H; }
    double refreshRate() const override { return CLOCK / (LINES * LINE); }
    void keyEvent(int code, bool down) override { if (code < 64) key(code, down); }
    void setOption(int id, int value) override { if (id == 10) m_colour = value; else HomeCore::setOption(id, value); }
    bool mediaInsert(int drive, const std::string& path, std::string& error) override;
    void memory(std::vector<MemRegion>& out) override { out.push_back({ "ram", m_s.ram, sizeof(m_s.ram) }); }

    uint8_t read(uint16_t a) const;
    void write(uint16_t a, uint8_t d);
    uint8_t in(uint8_t p);
    void out(uint8_t p, uint8_t d);

protected:
    void blocks(Blocks& b) override { b.push_back({ &m_cpu, sizeof(m_cpu) }); b.push_back({ &m_s, sizeof(m_s) }); }
    void loaded() override;
    void frame() override;
    void start() override;
    bool press(char c, uint8_t* rows) override;
    bool ready() override;

private:
    static constexpr int W = 400, H = 208, LINES = 312, LINE = 160;     // 8 dots of border
    static constexpr double CLOCK = 2500000;
    void program();

    const int m_model;
    z80 m_cpu {};
    uint8_t m_rom[0x3800] {}, m_font[0x1000] {};
    int m_colour = 0;
    std::vector<uint32_t> m_frame;
    std::vector<uint8_t> m_command;
    bool m_machine = false; std::string m_name;
    struct State {
        uint8_t ram[0xc400];            // 3C00 - FFFF, the picture first
        uint8_t latch, pulse, ear, want;
    } m_s {};
};
