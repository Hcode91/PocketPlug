// PocketPlug - Emerson Arcadia 2001 family
// SPDX-License-Identifier: GPL-2.0-or-later
//
// Written after MAME's arcadia/arcadia.cpp, arcadia_v.cpp (Peter Trauner) and arcadia_a.cpp (David Viens,
// Peter Trauner), all GPL-2.0+, and bus/arcadia (Fabio Priuli, BSD-3-Clause):
//   Signetics 2650 at 895 kHz and the Signetics 2637 video / sound chip, whose 768 bytes hold the
//   whole of the machine's RAM. 16 x 26 characters, four objects, one sound channel. No system ROM.
//
// Inputs: bits 0-11 player 1's keypad 1 2 3 4 5 6 7 8 9 CLEAR 0 ENTER, 12-23 player 2's; 24 START,
// 25 OPTION, 26 SELECT, 27 RESET. The fire buttons are wired to "2". setAnalog: the two sticks.
// Option 0: 1 = the two controllers change places.
#pragma once
#include "../../core_api.h"
#include "../../common/s2650.h"

class ArcadiaCore : public Core {
public:
    ArcadiaCore();
    bool load(const std::vector<RomFile>& roms, std::string& error) override;
    void reset() override;
    void runFrame() override;
    const uint32_t* frameBuffer() const override { return m_frame.data(); }
    int frameWidth() const override { return VW; }
    int frameHeight() const override { return VH; }
    double refreshRate() const override { return 15720.0 / 262.0; }
    int sampleRate() const override { return 44100; }
    size_t readAudio(int16_t* out, size_t maxSamples) override;
    void setInputs(uint32_t in) override;
    void setAnalog(int stick, float x, float y) override;
    void setOption(int id, int value) override { if (id == 0) m_swap = value != 0; }
    void memory(std::vector<MemRegion>& out) override { out.push_back({ "ram", m_s.reg, 0x300 }); }
    bool saveState(std::vector<uint8_t>& out) override;
    bool loadState(const std::vector<uint8_t>& in) override;

    uint8_t read(uint16_t a);
    void write(uint16_t a, uint8_t d);
    int sense() const { return m_s.line >= 216; }

private:
    static constexpr int XPOS = 32, W = 192, H = 262, VX = 16, VW = 160, VH = 240;
    void line();
    void drawRow(int y, const uint8_t* codes);
    void drawChar(const uint8_t* ch, int code, int y, int x);
    void drawObjects();
    bool touching(int a, int b) const;
    void fillLine(int y);
    uint8_t keys(int col);

    S2650 m_cpu;
    std::vector<uint8_t> m_cart;
    bool m_golf = false, m_swap = false;
    uint32_t m_in = 0, m_latch = 0, m_seen = 0;
    int m_latchAge = 0;
    uint8_t m_stick[2][2];
    uint8_t m_block[0x40][8];
    std::vector<uint32_t> m_frame;
    std::vector<int16_t> m_audio;
    float m_hpIn = 0, m_hpOut = 0;
    struct State {
        uint8_t reg[0x400];
        uint8_t udc[8][8];
        uint8_t pix[H + 24][W + 16];          // colours 0-7, with room for what hangs over the edges
        uint8_t bg[H + 24][W / 8 + 2];
        int32_t line, row, shift, adDelay, adSelect, ypos, graphics, tall, rows26, multicolor;
        int32_t x[4], y[4];
        uint8_t snd[3], mode, tone, noise;
        int32_t vol, size, pos;
        uint32_t lfsr;
        double cycles, sample;
    } m_s;
};
