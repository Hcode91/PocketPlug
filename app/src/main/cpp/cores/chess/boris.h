// PocketPlug - Applied Concepts Boris (1978) and Boris Diplomat (1979)
// SPDX-License-Identifier: GPL-2.0-or-later
//
// Ports of MAME's appliedconcepts/boris.cpp and borisdpl.cpp (hap, Sandro Ronco;
// BSD-3-Clause) with machine/f3853.cpp (3853 SMI and 38T56 PSU timers and
// interrupts):
//  - boris / borisa: MK3850 at 2 MHz + MK3853 SMI, 3 KB ROM, 256 bytes RAM,
//    eight 16-segment LED digits.
//  - borisdpl: F3870 (3850 + 38T56) at 1.5 MHz, 2 KB ROM, 256 bytes RAM on
//    the PSU ports, eight 7-segment digits.
// Both have a 16-key pad (no board sensors: you play on your own board).
//
// The frame is a status block for the skin:
//   [d * 16 + s] brightness 0-255 of digit d (0 = left) segment s
//   (MAME's led16seg order for Boris, a-g for the Diplomat).
// Input bits: key index on the pad, row by row from the top
//   (G.7 H.8 9/SET CE / D.4 E.5 F.6 TIME / A.1 B.2 C.3 RANK / 0 - B/W ENTER), bit 16 = RESET.

#pragma once
#include "../../core_api.h"
#include "../../common/f8.h"
#include <string>
#include <vector>

class BorisCore : public Core {
public:
    explicit BorisCore(const std::string& id);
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
    bool saveState(std::vector<uint8_t>& out) override;
    bool loadState(const std::vector<uint8_t>& in) override;

private:
    static uint8_t memRd(void* c, uint16_t a);
    static void memWr(void* c, uint16_t a, uint8_t d);
    static uint8_t portRd(void* c, uint8_t p);
    static void portWr(void* c, uint8_t p, uint8_t d);
    static uint16_t intAck(void* c);
    uint8_t padRow(int row) const;
    void updateIrq();
    void timerStart(uint8_t value);
    void timerTick();
    void psuWrite(int reg, uint8_t d);
    uint8_t psuRead(int reg);
    void latchDisplay();

    std::string m_id;
    bool m_dpl;
    int m_clock;
    uint8_t m_rom[0x1000];
    F8 m_cpu;
    uint32_t m_keys = 0;
    uint32_t m_out[32 * 16];
    uint64_t m_acc[8][16] = {};
    uint64_t m_accTotal = 0;
    uint64_t m_hist[2][8][16] = {};
    uint64_t m_histTotal[2] = {};
    uint8_t m_lfsrCycles[256];
    uint32_t m_audioDue = 0;

    struct State {
        uint8_t ram[0x100];
        uint8_t io0, io1, latch4042;       // boris
        uint8_t ramAddr, matrix, digitData; // borisdpl
        // 3853 / 38T56
        uint16_t intVector;
        uint8_t extEnable, timerEnable, request, timerStarted, timerCount, timerModulo;
        uint16_t prescaler;
        int64_t timerDue;                   // clocks until the next timer event (INT64_MAX = stopped)
        uint8_t curDigit;
        uint16_t curSegs;
        uint8_t inReset;
        F8::State cpu;
    } m_s;
};
