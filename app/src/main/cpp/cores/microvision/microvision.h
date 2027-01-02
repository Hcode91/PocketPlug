// PocketPlug - Milton Bradley Microvision (1979)
// SPDX-License-Identifier: BSD-3-Clause
//
// Written after MAME's miltonbradley/microvision.cpp and video/hlcd0488.cpp (Dan Boris, Wilbert Pol, hap, Kevin Horton; BSD-3-Clause):
// the handheld with the first cartridges. The processor sits in the cartridge, a TMS1100 or an Intel 8021; the console is a 16 x 16
// liquid crystal screen, twelve keys, a paddle knob and a piezo.
//
// Inputs: bits 0-11 the keys, left to right and top to bottom; 12 and 13 turn the knob left and right. setAnalog 0: the knob, x from -1 to 1
// (y = 2: let go of it, it stays). Options: 0 the knob by itself, 0-255; 1: 1 = all keys, also those the cartridge covers up.
#pragma once
#include "../../common/mcs48.h"
#include "../../common/tms1k.h"
#include "../../core_api.h"
#include <memory>

class MicrovisionCore : public Core, private TMS1K::Io, private Mcs48::Bus {
public:
    MicrovisionCore();
    bool load(const std::vector<RomFile>& roms, std::string& error) override;
    void reset() override;
    void runFrame() override;
    const uint32_t* frameBuffer() const override { return m_frame.data(); }
    int frameWidth() const override { return S; }
    int frameHeight() const override { return S; }
    double refreshRate() const override { return 60; }
    int sampleRate() const override { return 44100; }
    size_t readAudio(int16_t* out, size_t maxSamples) override;
    void setInputs(uint32_t pressed) override { m_in = pressed; }
    void setAnalog(int stick, float x, float) override { if (!stick) m_s.knob = int32_t((x < -1 ? 0 : x > 1 ? 2 : x + 1) * 127.5f); }
    void setOption(int id, int value) override { if (id == 0) m_s.knob = value & 255; if (id == 1) m_all = value != 0; }
    // the knob's place << 8, 1 = this cartridge uses it
    int mediaActivity() override { return m_s.knob << 8 | (m_paddle ? 1 : 0) | (m_all ? 0xfff : m_mask) << 16; }
    bool saveState(std::vector<uint8_t>& out) override;
    bool loadState(const std::vector<uint8_t>& in) override;
    void memory(std::vector<MemRegion>& out) override;

private:
    static constexpr int CELL = 12, S = 16 * CELL + 1;
    uint8_t readK() override;
    void writeO(uint16_t o) override { lcd(o & 15, m_s.latch, m_s.clock); }
    void writeR(uint32_t r) override;
    uint8_t mcsProgram(uint16_t) override { return 0; }
    uint8_t mcsExtRead(uint8_t) override { return 0; }
    void mcsExtWrite(uint8_t, uint8_t d) override { m_s.p0 = d; }        // (the 8021 has OUTL P0,A there)
    uint8_t mcsPortRead(int) override { return 0xff; }
    void mcsPortWrite(int port, uint8_t d) override;
    int mcsTest(int t) override;
    uint8_t mcsBusRead() override;
    uint8_t keys(int column) const;
    void lcd(int data, int latch, int clock);
    void sound(int level);

    std::vector<uint8_t> m_rom;
    bool m_intel = false, m_paddle = false, m_all = false;
    int m_clock = 500000, m_mask = 0xfff;
    uint32_t m_in = 0;
    std::unique_ptr<TMS1K> m_ti;
    std::unique_ptr<Mcs48> m_8021;
    std::vector<uint32_t> m_frame;
    std::vector<int16_t> m_audio;
    struct State {
        uint64_t now, since, charged;       // in the processor's clocks
        uint32_t r;
        uint8_t data, latch, clock, count, lat[8], p0, p2, level;
        uint16_t row, col;
        int32_t knob;
        float lit[256], shade[256];
        double left, acc, hp;
    } m_s {};
};
