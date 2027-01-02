// PocketPlug - Microbee 16k Standard (1982), 32k IC (1983) and Premium PC85 (1986)
// SPDX-License-Identifier: BSD-3-Clause
//
// Written after MAME's ausnz/mbee.cpp and formats/mbee_cas.cpp (Juergen Buchmueller, Robbbert; BSD-3-Clause): a Z80 at 2 or 3.375 MHz,
// a 6545 that scans the keyboard while it draws, 128 letters of one's own, 27 colours on the IC, attributes and sixteen sets of letters on
// the Premium, the option ROMs in their sockets, a loudspeaker on one wire, 32 KB in all three. No disks.
//
// Media 0 = a program, loaded and started: a tape (.wav .tap) or a memory picture (.mwb BASIC, .com .bee .bin machine language);
// 1 = the tape it saves to (.wav); 2 = put in only. Options: common/homecore.h; 10: picture 0 as the machine has it, 1 green, 2 amber, 3 white.
// Keys: row * 8 + bit as in MAME (52 RETURN, 54 BREAK, 55 space, 57 CTRL, 63 SHIFT, 56 58 59 62 arrows). Inputs: left, right, up, down, space.
#pragma once
#include "../../common/homecore.h"
#include "../../common/z80/z80.h"

class MicrobeeCore : public HomeCore {
public:
    enum Model { STANDARD, IC, PREMIUM };
    explicit MicrobeeCore(Model model);
    bool load(const std::vector<RomFile>& roms, std::string& error) override;
    void reset() override;
    const uint32_t* frameBuffer() const override { return m_frame.data(); }
    int frameWidth() const override { return W; }
    int frameHeight() const override { return H; }
    double refreshRate() const override { return 50; }
    void keyEvent(int code, bool down) override { if (code < 64) key(code, down); }
    void setOption(int id, int value) override { if (id == 10) m_colour = value & 3; else HomeCore::setOption(id, value); }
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
    static constexpr int W = 640, H = 288;
    void drawRow(int y);
    void look(int address);             // one key, as the 6545 passes its place in memory
    void step();
    void picture();
    uint8_t portB() const;

    const Model m_model;
    const double CLOCK;
    z80 m_cpu {};
    uint8_t m_rom[0x6000] {}, m_font[0x1000] {}, m_net[0x2000], m_pak[0x20000];
    uint32_t m_pens[100];
    int m_colour = 0;
    std::vector<uint32_t> m_frame;
    std::vector<uint8_t> m_picture;
    int m_kind = 0;                     // 1 BASIC, 2 at 0100, 3 at 0900, 4 says so itself
    bool m_machine = false;
    struct State {
        uint8_t ram[0x8000], video[0x800], colour[0x800], attr[0x800], pcg[0x8800];
        uint8_t reg[32], index, pen, drawing, p08, p09, p0a, p0b, p1c, want, blink;
        uint8_t pioOut, pioDir, pioNext, pioMask, pioCtl, pioVector, pioWas, pioInt;
        uint16_t update, penAt;
    } m_s {};
};
