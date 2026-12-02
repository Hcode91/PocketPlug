// PocketPlug - BOB-85 (1984 8085 trainer)
// SPDX-License-Identifier: GPL-2.0-or-later
//
// Port of MAME's bob85.cpp (Miodrag Milanovic; BSD-3-Clause): an 8085A at
// 5 MHz (2.5 MHz internal), a 768-byte monitor, 1 KB RAM at 0600, six latched
// 7-segment digits on output ports 0A-0F and a 22-key pad read on port 0A.
// The cassette interface (SID/SOD) isn't emulated.
//
// The frame buffer is a status block for the skin, not a picture:
//   [0..47] segment brightness 0-255, digit d (0-5, left to right) * 8 + segment (a-g, dp).

#pragma once
#include "../../core_api.h"
#include "../../common/i8080.h"
#include <vector>

class Bob85Core : public Core {
public:
    Bob85Core();
    bool load(const std::vector<RomFile>& roms, std::string& error) override;
    void reset() override;
    void runFrame() override;
    const uint32_t* frameBuffer() const override { return m_out; }
    int frameWidth() const override { return 32; }
    int frameHeight() const override { return 16; }
    double refreshRate() const override { return 60.0; }
    int sampleRate() const override { return 44100; }
    size_t readAudio(int16_t* out, size_t maxSamples) override;
    // bits 0-15: hex keys 0-F; 16 GO, 17 SMEM, 18 REC, 19 VEK1, 20 VEK2, 21 NEXT; 24 RESET
    void setInputs(uint32_t pressed) override;
    bool saveState(std::vector<uint8_t>& out) override;
    bool loadState(const std::vector<uint8_t>& in) override;

private:
    static uint8_t rd(void* c, uint16_t a, I8080::Access);
    static void wr(void* c, uint16_t a, uint8_t d, I8080::Access);
    static uint8_t in(void* c, uint8_t port);
    static void out(void* c, uint8_t port, uint8_t d);
    uint8_t keyboard();

    uint8_t m_rom[0x300];
    I8080 m_cpu;
    uint32_t m_keys = 0;
    uint32_t m_out[32 * 16];
    uint32_t m_audioDue = 0;

    struct State {
        uint8_t ram[0x400];
        uint8_t digits[6];
        uint8_t prevKey, countKey;
    } m_s;
};
