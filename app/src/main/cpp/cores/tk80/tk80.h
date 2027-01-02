// PocketPlug - NEC TK-80 (1976): a board with an 8080A, 25 keys and eight red digits
// SPDX-License-Identifier: BSD-3-Clause
//
// Written after MAME's trainer/tk80.cpp (Miodrag Milanovic, Robbbert; BSD-3-Clause): 2.048 MHz, 768 bytes of monitor, 1 KB RAM
// (512 bytes and as many added) at 8000, the digits straight out of its last eight bytes. The tape connector isn't there.
//
// The frame is a status block for the skin: [0..63] brightness 0-255, digit d (0-7, left to right) * 8 + segment (a-g, dp).
#pragma once
#include "../../core_api.h"
#include "../../common/i8080.h"
#include <vector>

class Tk80Core : public Core {
public:
    Tk80Core();
    bool load(const std::vector<RomFile>& roms, std::string& error) override;
    void reset() override;
    void runFrame() override;
    const uint32_t* frameBuffer() const override { return m_out; }
    int frameWidth() const override { return 32; }
    int frameHeight() const override { return 16; }
    double refreshRate() const override { return 60.0; }
    int sampleRate() const override { return 44100; }
    size_t readAudio(int16_t* out, size_t maxSamples) override;
    // bits 0-15: 0-F; 16 RUN, 17 RET, 18 ADRS SET, 19 READ DECR, 20 READ INCR, 21 WRITE INCR, 22 STORE DATA, 23 LOAD DATA; 24 RESET
    void setInputs(uint32_t pressed) override;
    bool saveState(std::vector<uint8_t>& out) override;
    bool loadState(const std::vector<uint8_t>& in) override;

private:
    uint8_t m_rom[0x300] {};
    I8080 m_cpu;
    uint32_t m_keys = 0, m_out[32 * 16] {}, m_audioDue = 0;
    struct State { uint8_t ram[0x400], portC; int32_t over; } m_s {};
};
