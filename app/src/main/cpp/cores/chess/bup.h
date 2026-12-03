// PocketPlug - Mephisto Blitz- und Problemlösungs-Modul (Hegener + Glaser, 1985)
// SPDX-License-Identifier: GPL-2.0-or-later
//
// Port of MAME's hegenerglaser/mm2.cpp B&P configuration with the sensors board
// (mboard.cpp) and display module 1 (mdisplay1.cpp) (Dirk Verwiebe, Cowering, hap;
// BSD-3-Clause): R65C02 at 3.6864 MHz with a 450 Hz IRQ (the 1985 prototype: 2.097 MHz,
// 512 Hz, a 4 kHz beeper), 4 KB RAM, a 74HC259 latch for the six module LEDs, the
// sound and the LCD common, the magnetic sensors board and its 64 LEDs, and the
// 4-digit LCD fed through shift registers. The 2025 version also reads 4000-7FFF
// (the MM II module slot), which is left empty.
//
// The frame is a status block for the skin:
//   [0..63] pieces, [64] piece in hand, [65] its square + 1,
//   [66..129] board LED brightness (rank * 8 + file),
//   [130..161] LCD segments, 4 digits x 8 (a-g, dp), 1 = dark segment shown,
//   [170..175] module LEDs: clock, End, Err, +, black, white (0-255).
// Input bits: 0-5 keys 1-6 (pawn ... king), 6 White, 7 Black, 8 CL, 9 ENT, 10 BEST,
// 11 INFO, 12 MON, 13 POS, 14 LEV, 15 MEM, 16-17 the two RES keys (both = reset).

#pragma once
#include "../../core_api.h"
#include "../../common/w65c02.h"
#include "../../common/chessboard.h"
#include "../../common/pwmdisplay.h"
#include <string>
#include <vector>

class BupCore : public Core, private W65C02::Bus {
public:
    BupCore(std::string romLo, std::string romHi, bool prototype, bool slot);
    bool load(const std::vector<RomFile>& roms, std::string& error) override;
    void reset() override;
    void runFrame() override;
    const uint32_t* frameBuffer() const override { return m_out; }
    int frameWidth() const override { return 32; }
    int frameHeight() const override { return 16; }
    double refreshRate() const override { return 60.0; }
    int sampleRate() const override { return 44100; }
    size_t readAudio(int16_t* out, size_t maxSamples) override;
    void setInputs(uint32_t pressed) override;
    void keyEvent(int code, bool down) override { if (down) chessBoardKey(m_s.board, code); }
    void memory(std::vector<MemRegion>& out) override { out.push_back({ "ram", m_s.ram, sizeof(m_s.ram) }); }
    bool saveState(std::vector<uint8_t>& out) override;
    bool loadState(const std::vector<uint8_t>& in) override;

private:
    uint8_t read(uint16_t a) override;
    void write(uint16_t a, uint8_t d) override;
    void updateLcd();

    std::string m_romLo, m_romHi;
    bool m_proto, m_slot;
    int m_hz, m_irqPeriod;
    std::vector<uint8_t> m_rom;
    W65C02 m_cpu;
    uint32_t m_keys = 0;
    uint32_t m_out[32 * 16];
    std::vector<int16_t> m_audio;
    uint32_t m_ledAcc[64 + 6];
    uint32_t m_slices = 0;
    double m_carry = 0;
    uint64_t m_time = 0;
    int m_ran = 0;          // cycles run in the current slice (for LCD timing)
    double m_beepPhase = 0;

    struct State {
        uint8_t ram[0x1000];
        uint8_t mux, ledData, latch, irqLine;
        uint32_t digitData;
        int32_t irqCount;
        ChessBoard board;
        PwmDisplay lcd;
    } m_s;
};
