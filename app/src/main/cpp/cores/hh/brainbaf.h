// PocketPlug - Mattel Brain Baffler (1979)
// SPDX-License-Identifier: GPL-2.0-or-later
//
// Port of MAME's handheld/hh_pps41.cpp brainbaf driver (hap; BSD-3-Clause):
// a Rockwell MM78LA (B9000) at ~440 kHz with its output PLA, eight red
// 14-segment LED digits multiplexed on DIO0-7, a 37-key keyboard read on
// PI5-PI8 through DIO0-9, and the 2-bit speaker. Eight word games.
//
// keyEvent(code, down): code = row * 4 + bit of MAME's IN.0-IN.9.
// The frame is a status block: [d * 16 + s] = brightness 0-255 of digit d
// (0 = left) segment s, MAME's led14seg order.

#pragma once
#include "../../core_api.h"
#include "../../common/mm78la.h"
#include <vector>

class BrainBafflerCore : public Core, MM78LA::Host {
public:
    BrainBafflerCore();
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

    uint8_t readP() override;
    void writeD(uint16_t d) override { m_inpMux = d; }
    void writeR(uint16_t r) override { m_r = r; }
    void writeSpk(uint8_t level) override { m_spk = level & 3; }

private:
    MM78LA m_cpu;
    uint8_t m_keys[10] = {};
    uint16_t m_inpMux = 0, m_r = 0;
    uint8_t m_spk = 2;
    double m_carry = 0;
    uint64_t m_acc[2][8][16] = {};
    uint64_t m_total[2] = {};
    uint32_t m_out[32 * 16];
    std::vector<int16_t> m_audio;
};
