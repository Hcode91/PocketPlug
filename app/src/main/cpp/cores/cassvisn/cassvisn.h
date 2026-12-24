// PocketPlug - Epoch Cassette Vision (1981)
// SPDX-License-Identifier: BSD-3-Clause
//
// The console has no processor of its own: each cassette holds an NEC uPD777-family chip (D774, D777 or D778)
// that is processor, game ROM and video in one. The chip is W88DodPECuThLOl's PD777 emulator (MIT, pd777/).
// A cartridge here is the chip's two ROMs one after the other, as in MAME's cassvisn_cart list:
// the 0x4d0-byte patterns, then the 0xf00-byte program.

#pragma once
#include "../../core_api.h"
#include <memory>

// Input bits: 0 up, 1 down, 2 left, 3 right (lever 1, and the knobs), 4-7 PUSH 1-4, 8 START, 9 SELECT,
//             10, 11 lever 2 left / right (and player 2's knob), 12 AUX, 13 light gun trigger
// Option 0: course switch 0-4. Analog 2: where the light gun points, 0-1.
class CassVisionCore : public Core {
public:
    CassVisionCore();
    ~CassVisionCore() override;
    bool load(const std::vector<RomFile>& roms, std::string& error) override;
    void reset() override;
    void runFrame() override;
    const uint32_t* frameBuffer() const override;
    int frameWidth() const override { return 375; }
    int frameHeight() const override { return 240; }
    double refreshRate() const override { return 3579545.0 / 2.5 / (91.0 * 262.5); }
    int sampleRate() const override { return 44100; }
    size_t readAudio(int16_t* out, size_t maxSamples) override;
    void setInputs(uint32_t pressed) override;
    void setAnalog(int stick, float x, float y) override;
    void setOption(int id, int value) override;
    void memory(std::vector<MemRegion>& out) override;
    bool saveState(std::vector<uint8_t>& out) override;
    bool loadState(const std::vector<uint8_t>& in) override;
private:
    struct Impl;
    std::unique_ptr<Impl> m;
};
