// PocketPlug - National JR-200 (1982) and Panasonic JR-200U (1983)
// SPDX-License-Identifier: BSD-3-Clause
//
// Written after MAME's matsushita/jr200.cpp (Angelo Salese, Roberto Zandona'; BSD-3-Clause). Its two chips nobody dumped, the
// MN1271 (timers, sound, tape) and the MN1544 (the keyboard's own processor), come from VJR-200 (FIND; BSD-3-Clause) by way of
// jr200-web-emulator (BSD-3-Clause), in vjr/: see there. An MN1800A (a 6802) at 1.34 MHz, text of 32 x 24 and 64 x 48 blocks in eight
// colours, letters of one's own, three voices, 32 KB, two joysticks.
//
// Media 0 = a program, loaded and started: a tape (.wav .cjr); 1 = the tape it saves to (.wav); 2 = put in only.
// Options: common/homecore.h. Keys: row * 8 + bit as in MAME (28 RETURN, 57 SHIFT, 59 CTRL, 60 GRAPH, 62 KANA, 63 BREAK).
// Inputs, eight bits for each player: left, right, up, down, fire, second button; option 12: 1 = the first player's are the
// arrow keys and SPACE.
#pragma once
#include "../../common/homecore.h"
#include "../../common/m6801.h"
#include "vjr/peripherals.hpp"

class Jr200Core : public HomeCore, private M6801::Ports {
public:
    explicit Jr200Core(bool american);
    bool load(const std::vector<RomFile>& roms, std::string& error) override;
    void reset() override;
    const uint32_t* frameBuffer() const override { return m_frame.data(); }
    int frameWidth() const override { return W; }
    int frameHeight() const override { return H; }
    double refreshRate() const override { return 59.94; }
    void keyEvent(int code, bool down) override;
    void setOption(int id, int value) override { if (id == 12) m_keys = value != 0; else HomeCore::setOption(id, value); }
    bool mediaInsert(int drive, const std::string& path, std::string& error) override;
    void memory(std::vector<MemRegion>& out) override { out.push_back({ "ram", m_s.ram, 0x8000 }); }

protected:
    void blocks(Blocks& b) override { b.push_back({ m_cpu.state(), sizeof(M6801::State) }); b.push_back({ &m_s, sizeof(m_s) }); b.push_back({ &m_io, sizeof(m_io) }); b.push_back({ &m_kbd, sizeof(m_kbd) }); }
    void frame() override;
    void start() override;
    bool press(char c, uint8_t* rows) override;
    bool ready() override;

private:
    static constexpr int W = 288, H = 224;
    static constexpr double CLOCK = jr200::kCpuClockHz;
    uint8_t extRead(uint16_t a) override;
    void extWrite(uint16_t a, uint8_t d) override;
    void keys();
    void picture();

    const bool m_us;
    M6801 m_cpu;
    uint8_t m_rom[0x4000] {}, m_font[0x800] {};
    bool m_keys = false;
    jr200::Mn1271 m_io;
    jr200::Mn1544 m_kbd;
    jr200::PcmQueue m_pcm;
    std::vector<uint32_t> m_frame;
    struct State {
        uint8_t ram[0x8000], video[0x1800];     // C000 - D7FF
        uint8_t edge, code, mode, scan, machine;
        int32_t held, wait;
        uint64_t now, shift;
    } m_s {};
};
