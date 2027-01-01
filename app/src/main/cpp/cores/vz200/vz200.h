// PocketPlug - Video Technology Laser 200 (1983) and Dick Smith VZ-200 (the Laser 210, 1984)
// SPDX-License-Identifier: GPL-2.0-or-later
//
// Written after MAME's vtech/vtech1.cpp, formats/vt_cas.cpp and bus/vtech/ioexp/joystick.cpp (Juergen Buchmueller, Dirk Best;
// GPL-2.0+ and BSD-3-Clause), the letters from its mc6847.cpp (Nathan Woods; BSD-3-Clause): a Z80 at 3.58 MHz, an MC6847 with text
// of 32 x 16 and 128 x 64 dots in four colours, a loudspeaker with two lines, tapes, two joysticks. With a 16 KB memory box. No disk drive.
//
// Media 0 = a program, loaded and started: a tape (.wav .cas) or a memory picture (.vz); 1 = the tape it saves to (.wav); 2 = put in
// only. Options: common/homecore.h. Keys: row * 8 + bit as in MAME (18 SHIFT, 10 CTRL, 50 RETURN).
// Inputs, eight bits for each player: left, right, up, down, fire, second button; option 12: 1 = the first player's are the keys
// M , Q A, SPACE and SHIFT that most tape games use.
#pragma once
#include "../../common/homecore.h"
#include "../../common/z80/z80.h"

class Vz200Core : public HomeCore {
public:
    explicit Vz200Core(bool vz);
    bool load(const std::vector<RomFile>& roms, std::string& error) override;
    void reset() override;
    const uint32_t* frameBuffer() const override { return m_frame.data(); }
    int frameWidth() const override { return W; }
    int frameHeight() const override { return H; }
    double refreshRate() const override { return CLOCK / (LINES * LINE); }
    void keyEvent(int code, bool down) override { if (code < 64) key(code, down); }
    void setOption(int id, int value) override { if (id == 12) m_keys = value != 0; else HomeCore::setOption(id, value); }
    bool mediaInsert(int drive, const std::string& path, std::string& error) override;
    void memory(std::vector<MemRegion>& out) override { out.push_back({ "ram", m_s.ram, sizeof(m_s.ram) }); }

    uint8_t read(uint16_t a);
    void write(uint16_t a, uint8_t d);
    uint8_t in(uint8_t p) const;

protected:
    void blocks(Blocks& b) override { b.push_back({ &m_cpu, sizeof(m_cpu) }); b.push_back({ &m_s, sizeof(m_s) }); }
    void loaded() override;
    void frame() override;
    void start() override;
    bool press(char c, uint8_t* rows) override;
    bool ready() override;

private:
    static constexpr int W = 296, H = 224, LINES = 312, LINE = 228, TOP = 50;       // 20 and 16 dots of border
    static constexpr double CLOCK = 3579500;
    void audioTo(uint64_t t);
    void drawLine(int y);
    void snapshot();

    const bool m_vz;
    z80 m_cpu {};
    uint8_t m_rom[0x4000] {};
    bool m_keys = false;
    std::vector<uint32_t> m_frame;
    std::vector<uint8_t> m_picture;
    struct State {
        uint8_t ram[0x6000];            // 7000 - CFFF, the picture first
        uint8_t latch, low, want, looks;
    } m_s {};
};
