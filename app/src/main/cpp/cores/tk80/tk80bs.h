// PocketPlug - NEC TK-80BS (1977): the TK-80 with a keyboard, a television picture and BASIC
// SPDX-License-Identifier: BSD-3-Clause
//
// Written after MAME's nec/tk80bs.cpp (Robbbert; BSD-3-Clause) and the programs in its ROMs: an 8080 at 2 MHz, 20 KB RAM, text of
// 32 x 16 with letters, kana and pictures, an 8255 for the keyboard and an 8251 for the tape (300 baud, 1200 and 2400 Hz).
//
// Media 0 = a tape (.wav), loaded and started; 1 = the tape it saves to; 2 = put in only. Options: common/homecore.h; 11: BASIC
// 0 = level 2 (1.1), 1 = level 2 (1.0), 2 = level 1. Key codes = the characters' (65 A, 49 1), 8 backspace, 13 return, 96 CTRL,
// 97 SHIFT, 98 KANA. Inputs: left, right, up, down, space, return.
#pragma once
#include "../../common/homecore.h"
#include "../../common/i8080.h"

class Tk80bsCore : public HomeCore {
public:
    Tk80bsCore();
    bool load(const std::vector<RomFile>& roms, std::string& error) override;
    void reset() override;
    const uint32_t* frameBuffer() const override { return m_frame.data(); }
    int frameWidth() const override { return W; }
    int frameHeight() const override { return H; }
    double refreshRate() const override { return 60; }
    void keyEvent(int code, bool down) override { if (down && code == 98) m_s.kana ^= 1; key(code, down); }
    void setOption(int id, int value) override;
    bool mediaInsert(int drive, const std::string& path, std::string& error) override;
    void memory(std::vector<MemRegion>& out) override { out.push_back({ "ram", m_s.ram, sizeof(m_s.ram) }); }

protected:
    void blocks(Blocks& b) override { b.push_back({ &m_cpu.r, sizeof(m_cpu.r) }); b.push_back({ &m_s, sizeof(m_s) }); }
    void frame() override;
    void start() override;
    bool press(char c, uint8_t* rows) override;
    bool ready() override;

private:
    static constexpr int W = 288, H = 152;
    static constexpr double CLOCK = 2000000;
    uint8_t read(uint16_t a);
    void write(uint16_t a, uint8_t d);
    void keys();
    void uart(int cycles);
    bool fit();                         // the chosen BASIC's ROMs

    I8080 m_cpu;
    std::vector<RomFile> m_files;
    uint8_t m_rom[0x10000] {}, m_font[0x1000] {};
    int m_basic = 0;
    std::vector<uint32_t> m_frame;
    struct State {
        uint8_t ram[0x5000], video[0x200];
        uint8_t key, full, portC, last, kana;
        uint8_t next, mode, command, rx, rxReady, rxBit, rxByte, tx, txFull, txBits, txNow, bit, ear, line, at, out;
        int32_t held, rxLeft, txLeft, idle;
        uint64_t since, now, looked, tape;
    } m_s {};
};
