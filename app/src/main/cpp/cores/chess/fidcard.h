// PocketPlug - Fidelity electronic card games: Bridge Challenger, Advanced Bridge
// Challenger and Voice Bridge Challenger (1979), Bridge Challenger III (1982)
// SPDX-License-Identifier: GPL-2.0-or-later
//
// Port of MAME's fidelity/card.cpp (Kevin Horton, Jonathan Gevaryahu, Sandro
// Ronco, hap; BSD-3-Clause): a Z80 at 2.5 MHz whose only I/O is an 8041 UPI
// at 5 MHz; the 8041 scans the 8 x 4 keys, drives the eight-digit
// 14-segment VFD (grids on P1, segments through an 8243 expander), the eight
// LEDs and the one-bit tone, and reads the optical card scanner on T0.
// The voice model (bridgecv) has an S14001A on any write to 0xe000-0xffff
// instead of the tone; while it is busy it holds the Z80's WAIT line.
//
// keyEvent(code, down): 0-31 = row * 4 + bit of MAME's IN.0-IN.7; 40 = RE
// (reset, held); 64 + n = swipe card n past the scanner (0-12 spades A-K,
// 13-14 jokers, 15-27 hearts A-K, 28-40 clubs A-K, 41-53 diamonds A-K).
// The frame is a status block: [d * 16 + s] = brightness of digit d (0 =
// left) segment s (MAME's led14seg order); s = 15 is LED d.

#pragma once
#include "../../core_api.h"
#include "../../common/z80/z80.h"
#include "../../common/mcs48.h"
#include "../../common/s14001a.h"
#include <string>
#include <vector>

class FidCardCore : public Core, Mcs48::Bus {
public:
    explicit FidCardCore(const std::string& id);
    bool load(const std::vector<RomFile>& roms, std::string& error) override;
    void reset() override;
    void runFrame() override;
    const uint32_t* frameBuffer() const override { return m_out; }
    int frameWidth() const override { return 32; }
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

    // 8041 side
    uint8_t mcsProgram(uint16_t) override { return 0xff; }
    uint8_t mcsExtRead(uint8_t) override { return 0xff; }
    void mcsExtWrite(uint8_t, uint8_t) override {}
    uint8_t mcsPortRead(int port) override;
    void mcsPortWrite(int port, uint8_t d) override { if (port == 1) m_s.inpMux = d; }
    int mcsTest(int t) override;
    uint8_t mcsExpRead(int port) override { return m_s.exp[port & 3]; }
    void mcsExpWrite(int port, uint8_t d, int op) override;

private:
    void resetCpus();
    std::string m_id;
    uint8_t m_rom[0x6000];
    uint8_t m_mcuRom[0x400];
    std::vector<uint8_t> m_speechRom;
    S14001A m_speech;
    bool m_voice = false;
    z80 m_z80{};
    Mcs48 m_mcu;
    uint8_t m_keys[8] = {};
    uint32_t m_out[32 * 16];
    uint64_t m_acc[2][8][16] = {};
    uint64_t m_total[2] = {};
    std::vector<int16_t> m_audio;
    long m_t1n = 0;

    struct State {
        uint8_t ram[0x400];
        uint8_t inpMux, exp[4], inReset;
        uint16_t vfd;
        uint32_t barcode;
        int64_t zClock, mClock, bcClock;      // in 5 MHz ticks
        int64_t spClock;
        Mcs48::State mcu;
        Mcs48::Upi upi;
    } m_s;
};
