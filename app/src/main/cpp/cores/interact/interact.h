// PocketPlug - Interact Model One Home Computer / Interact Family Computer (Interact Electronics, 1978)
// SPDX-License-Identifier: BSD-3-Clause
//
// Written after MAME's hec2hrp driver and formats/hect_tap.cpp (JJ Stacino; BSD-3-Clause): an 8080A at 2 MHz, 16 KB (here the whole
// address space is filled, as on machines with the RS-232 memory box), 112 x 77 dots in four of eight colours, an SN76477
// whose parts are switched by software, a built-in tape recorder, two joysticks with a button and a knob.
//
// Media 0 = a tape (.cin .k7 .wav), started by itself; 1 = the one it saves to (.wav); 2 = put in only. Options: common/homecore.h.
// Keys: row * 8 + bit as in MAME (7 SHIFT, 6 CTRL, 5 CAPS LOCK). Inputs, eight bits for each player: left, right, up, down, fire,
//   second button. Left and right turn the joystick's knob as well; option 13: 1 = only while the second button is held, and nothing else.
#pragma once
#include "../../common/homecore.h"
#include "../../common/i8080.h"
#include "../../common/sn76477.h"

class InteractCore : public HomeCore {
public:
    InteractCore();
    bool load(const std::vector<RomFile>& roms, std::string& error) override;
    void reset() override;
    const uint32_t* frameBuffer() const override { return m_frame.data(); }
    int frameWidth() const override { return W * ZX; }
    int frameHeight() const override { return H * ZY; }
    double refreshRate() const override { return 60; }
    void keyEvent(int code, bool down) override { key(code, down); }
    void setOption(int id, int value) override { if (id == 13) m_turn = value != 0; else HomeCore::setOption(id, value); }
    bool mediaInsert(int drive, const std::string& path, std::string& error) override;
    void memory(std::vector<MemRegion>& out) override { out.push_back({ "ram", m_s.ram + 0x4000, 0xc000 }); }

    uint8_t read(uint16_t a);
    void write(uint16_t a, uint8_t d);

protected:
    void blocks(Blocks& b) override { b.push_back({ &m_i.r, sizeof(m_i.r) }); b.push_back({ &m_s, sizeof(m_s) }); b.push_back({ &m_sn.s, sizeof(m_sn.s) }); }
    void loaded() override { parts(); }
    void frame() override;
    void start() override;
    bool press(char c, uint8_t* rows) override;
    bool ready() override;

private:
    static constexpr int W = 112, H = 77, ZX = 5, ZY = 5;
    static constexpr double CLOCK = 2000000;
    void parts();
    void audioTo(uint64_t t);
    void draw();

    I8080 m_i;
    SN76477 m_sn;
    uint8_t m_rom[0x800] {};
    bool m_turn = false;
    std::vector<uint32_t> m_frame;
    struct State {
        uint64_t now, late; double heard;
        uint8_t ram[0x10000], colour[4], a, b, mode, au[16], mixer, toggles, recording;
        float knob[2];
    } m_s {};
};
