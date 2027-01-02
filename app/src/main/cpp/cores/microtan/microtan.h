// PocketPlug - Tangerine Microtan 65 with TANEX (1979)
// SPDX-License-Identifier: BSD-3-Clause
//
// Written after MAME's tangerine/microtan.cpp and bus/tanbus (Juergen Buchmueller, Nigel Barnes; BSD-3-Clause): a 6502 at 750 kHz, text of
// 32 x 16 that can turn into 64 x 64 blocks one place at a time, an ASCII keyboard, and on TANEX two 6522, Microsoft BASIC, XBUG and a tape
// recorder. With 47 KB and the two AY-3-8910 many of its games play.
//
// Media 0 = a program: a memory picture (.m65 .dmp) goes straight on, for a tape (.wav) BASIC's LOAD is typed; 1 = the tape it saves to
// (.wav); 2 = put in only. Options: common/homecore.h; 10: picture 0 white, 1 green, 2 amber. Keys: row * 8 + bit as in MAME (28 RETURN,
// 29 BREAK, 30 CTRL, 44 SHIFT, 57 space, 72 RESET). Inputs: left, right, up, down, fire, second button.
#pragma once
#include "../../common/ay8910.h"
#include "../../common/homecore.h"
#include "../../common/m6502.h"
#include "../../common/via6522t.h"

class MicrotanCore : public HomeCore {
public:
    MicrotanCore();
    bool load(const std::vector<RomFile>& roms, std::string& error) override;
    void reset() override;
    const uint32_t* frameBuffer() const override { return m_frame.data(); }
    int frameWidth() const override { return W; }
    int frameHeight() const override { return H; }
    double refreshRate() const override { return CLOCK / (LINES * LINE); }
    void keyEvent(int code, bool down) override { if (code == 72) { if (down) restart(); } else if (code < 72) key(code, down); }
    void setOption(int id, int value) override { if (id == 10) m_colour = value; else HomeCore::setOption(id, value); }
    bool mediaInsert(int drive, const std::string& path, std::string& error) override;
    void memory(std::vector<MemRegion>& out) override { out.push_back({ "ram", m_s.ram, sizeof(m_s.ram) }); }

    uint8_t read(uint16_t a);
    void write(uint16_t a, uint8_t d);

protected:
    void blocks(Blocks& b) override { b.push_back({ &m_cpu, sizeof(m_cpu) }); b.push_back({ &m_s, sizeof(m_s) }); b.push_back({ &m_ay[0].s, sizeof(m_ay[0].s) }); b.push_back({ &m_ay[1].s, sizeof(m_ay[1].s) }); }
    void loaded() override;
    void frame() override;
    void start() override;
    bool press(char c, uint8_t* rows) override;
    bool ready() override;

private:
    static constexpr int W = 272, H = 272, LINES = 312, LINE = 48;      // 8 dots of border
    static constexpr double CLOCK = 750000;
    void restart();
    void keys();
    void picture();

    M6502 m_cpu;
    Ay8910 m_ay[2];
    uint8_t m_rom[0x4000] {}, m_font[0x800] {};
    int m_colour = 0;
    std::vector<uint32_t> m_frame;
    std::vector<uint8_t> m_picture;
    struct State {
        uint8_t ram[0xbc00], chunky[0x200];
        uint8_t blocks, ascii, strobe, want, nmi, last, ear, listens;
        int32_t held, looks;
        uint64_t now, looked;
        Via6522t via[2];
    } m_s {};
};
