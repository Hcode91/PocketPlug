// PocketPlug - Mitsubishi Multi 8 (MP-85, 1983)
// SPDX-License-Identifier: BSD-3-Clause
//
// Written after MAME's mitsubishi/multi8.cpp (Angelo Salese; BSD-3-Clause), which calls itself unfinished: a Z80 at 4 MHz with M-BASIC 80 in
// ROM, 640 x 200 dots in eight colours under text of 40 or 80 letters, an AY-3-8912, a tape recorder behind an 8251. The keyboard's own
// processor and the letters nobody dumped well are stood in for. No disks.
//
// Media 0 = a program, loaded and started: a tape (.wav); 1 = the tape it saves to (.wav); 2 = put in only. Options:
// common/homecore.h. Keys: the character's own code (A 65, RETURN 13, arrows 20 22 23 25 ...), 97 SHIFT, 96 CTRL, 98 KANA, 99 CAPS.
// Inputs: left, right, up, down, space, RETURN, as the keys.
#pragma once
#include "../../common/ay8910.h"
#include "../../common/homecore.h"
#include "../../common/z80/z80.h"

class Multi8Core : public HomeCore {
public:
    Multi8Core();
    bool load(const std::vector<RomFile>& roms, std::string& error) override;
    void reset() override;
    const uint32_t* frameBuffer() const override { return m_frame.data(); }
    int frameWidth() const override { return W; }
    int frameHeight() const override { return H; }
    double refreshRate() const override { return 60; }
    void keyEvent(int code, bool down) override { if (down && code == 99) m_s.caps ^= 1; if (down && code == 98) m_s.kana ^= 1; key(code, down); }
    bool mediaInsert(int drive, const std::string& path, std::string& error) override;
    void memory(std::vector<MemRegion>& out) override { out.push_back({ "ram", m_s.ram, sizeof(m_s.ram) }); }

    uint8_t read(uint16_t a) const;
    void write(uint16_t a, uint8_t d);
    uint8_t in(uint8_t p);
    void out(uint8_t p, uint8_t d);

protected:
    void blocks(Blocks& b) override { b.push_back({ &m_cpu, sizeof(m_cpu) }); b.push_back({ &m_s, sizeof(m_s) }); b.push_back({ &m_ay.s, sizeof(m_ay.s) }); }
    void loaded() override;
    void frame() override;
    void start() override;
    bool press(char c, uint8_t* rows) override;
    bool ready() override;

private:
    static constexpr int W = 640, H = 200, LINES = 260;
    static constexpr double CLOCK = 3993600;
    void keys();
    void uart(int cycles);
    void timers(int cycles);
    void interrupt();
    void wave(int level);
    void draw();

    std::string name() const;           // the first program's, off the tape

    Ay8910 m_ay;
    double m_fm = 0;
    float m_voice = 0;
    z80 m_cpu {};
    uint8_t m_rom[0x8000] {}, m_font[0x800] {};
    std::vector<uint8_t> m_kanji;
    std::vector<uint32_t> m_frame;
    struct State {
        uint8_t ram[0x4000], work[0x4000], video[0x10000];
        uint8_t reg[32], index, pens[8], mono, show, bank, vblank;
        uint8_t key, flag, shift, mcu, caps, kana, last;
        uint8_t uartNext, mode, command, rx, rxReady, rxBit, rxByte, tx, txFull, txBits, txNow, ear, line, waveAt, out;
        uint8_t pitNext[4], half, icw, page, mask, pending, service;
        uint16_t kanji, pit[3];
        int32_t pitLeft[3], held, rxLeft, txLeft, counter;
        uint64_t since;
    } m_s {};
};
