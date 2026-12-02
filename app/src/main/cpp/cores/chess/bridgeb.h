// PocketPlug - Fidelity Bridge Bidder (1980)
// SPDX-License-Identifier: GPL-2.0-or-later
//
// Port of MAME's fidelity/bridgeb.cpp (hap; BSD-3-Clause): a Z80 at ~1 MHz
// (R/C), a Z80 PIO (port B selects the key rows, port A reads them in bit
// mode - a key press interrupts - and drives the four LEDs and the piezo),
// 16 KB ROM, 1 KB RAM and three DL1414 four-character LED modules that take
// ASCII. No card reader: it's a bidding helper.
//
// keyEvent(code, down): 0-31 = row * 4 + bit of MAME's IN.0-IN.7; 40 = RE.
// The frame is a status block: [0..11] the ASCII shown, left to right;
// [12..15] the LEDs (255 lit).

#pragma once
#include "../../core_api.h"
#include "../../common/z80/z80.h"
#include <vector>

class BridgeBidderCore : public Core {
public:
    BridgeBidderCore();
    bool load(const std::vector<RomFile>& roms, std::string& error) override;
    void reset() override;
    void runFrame() override;
    const uint32_t* frameBuffer() const override { return m_out; }
    int frameWidth() const override { return 16; }
    int frameHeight() const override { return 16; }
    double refreshRate() const override { return 60.0; }
    int sampleRate() const override { return 44100; }
    size_t readAudio(int16_t* out, size_t maxSamples) override;
    void setInputs(uint32_t) override {}
    void keyEvent(int code, bool down) override;
    bool saveState(std::vector<uint8_t>& out) override;
    bool loadState(const std::vector<uint8_t>& in) override;

    uint8_t memRead(uint16_t a);
    void memWrite(uint16_t a, uint8_t d);
    uint8_t ioRead(uint8_t p);
    void ioWrite(uint8_t p, uint8_t d);

private:
    uint8_t inputPins();          // port A inputs A0-A3 (active low keys)
    void pioOutputs();
    void pioCheckIrq();

    uint8_t m_rom[0x4000];
    z80 m_z80{};
    uint8_t m_keys[8] = {};
    uint32_t m_out[16 * 16];
    std::vector<int16_t> m_audio;

    struct Port {
        uint8_t mode, ioMask, out, vector, intCtl, intMask, intEnable, expect, match;
    };
    struct State {
        uint8_t ram[0x400];
        uint8_t ascii[12];
        Port pio[2];
        uint8_t inReset;
    } m_s;
};
