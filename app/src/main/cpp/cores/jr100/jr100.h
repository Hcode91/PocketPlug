// PocketPlug - National JR-100 (1981) and JR-100U
// SPDX-License-Identifier: BSD-3-Clause
//
// Written after MAME's matsushita/jr100.cpp (Miodrag Milanovic, Robbbert; BSD-3-Clause): an MB8861, which is a 6800 with six more
// instructions, at 894 kHz, a 6522 that does the keys, the tape and the sound, text of 32 x 24 with 32 letters of one's own, 16 or 32 KB.
// Its 6522 is a fuller one than common/via6522.h: timer 1 makes the sound on PB7, timer 2 counts it, and the shift register writes tapes.
//
// Media 0 = a program, loaded and started: a tape (.wav) or a memory picture (.prg); 1 = the
// tape it saves to (.wav); 2 = put in only. Options: common/homecore.h; 10: 1 = black on white. Keys: row * 8 + bit as in MAME (0 CTRL,
// 1 SHIFT, 67 RETURN). Inputs: left, right, up, down, button.
#pragma once
#include "../../common/homecore.h"
#include "../../common/m6801.h"

class Jr100Core : public HomeCore, private M6801::Ports {
public:
    explicit Jr100Core(bool export_);
    bool load(const std::vector<RomFile>& roms, std::string& error) override;
    void reset() override;
    const uint32_t* frameBuffer() const override { return m_frame.data(); }
    int frameWidth() const override { return W; }
    int frameHeight() const override { return H; }
    double refreshRate() const override { return CLOCK / (LINES * LINE); }
    void keyEvent(int code, bool down) override { if (code < 72) key(code, down); }
    void setOption(int id, int value) override { if (id == 10) m_paper = value != 0; else HomeCore::setOption(id, value); }
    bool mediaInsert(int drive, const std::string& path, std::string& error) override;
    void memory(std::vector<MemRegion>& out) override { out.push_back({ "ram", m_s.ram, sizeof(m_s.ram) }); }

protected:
    void blocks(Blocks& b) override { b.push_back({ m_cpu.state(), sizeof(M6801::State) }); b.push_back({ &m_s, sizeof(m_s) }); }
    void frame() override;
    void start() override;
    bool press(char c, uint8_t* rows) override;
    bool ready() override;

private:
    static constexpr int W = 288, H = 224, LINES = 262, LINE = 57;      // 16 dots of border
    static constexpr double CLOCK = 14318181.0 / 16;
    uint8_t extRead(uint16_t a) override;
    void extWrite(uint16_t a, uint8_t d) override;
    int more(uint8_t op);
    uint8_t viaRead(int r);
    void viaWrite(int r, uint8_t d);
    void viaTick();
    void portB();
    void cb2(int v);
    void picture();

    const bool m_u;
    M6801 m_cpu;
    uint8_t m_rom[0x2000] {};
    bool m_paper = false;
    std::vector<uint32_t> m_frame;
    std::vector<uint8_t> m_program;
    struct State {
        uint8_t ram[0x8000], video[0x400];
        uint8_t ora, orb, ddra, ddrb, acr, pcr, ifr, ier, sr, t1ll, t1lh, t2ll;
        uint8_t t1armed, t2armed, pb7, lastPb, ear, cb2, srCount, srHalf, want;
        int32_t t1, t2, srTime;
        int32_t looks;
        uint64_t now, looked;
    } m_s {};
};
