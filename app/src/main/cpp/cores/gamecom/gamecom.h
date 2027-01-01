// PocketPlug - Tiger Electronics Game.com (1997)
// SPDX-License-Identifier: BSD-3-Clause
//
// Written after MAME's tiger/gamecom.cpp, gamecom_m.cpp and gamecom_v.cpp (Wilbert Pol, Robbbert; BSD-3-Clause):
//   SM8521 at 5.53 MHz with 4 KB of ROM inside, 256 KB with the organizer's programs, 200 x 160 points in five greys, a
//   touch panel of 13 x 10 squares, three sound channels and a converter, two cartridge slots, 8 KB kept by a battery.
//
// Media 0 and 2 = the two cartridge slots, 1 = what the battery keeps.
// Inputs: left, right, up, down in bits 0-3, A B C D in 4-7, MENU 8, PAUSE 9, SOUND 10, POWER 11; setAnalog(9, x, y) = where the
//   stylus touches (-1..1), setAnalog(9, -2, 0) = it's lifted. Option 7: the picture's colours, 0 = the LCD's green, 1 = greys.
#pragma once
#include "../../common/sm8500.h"
#include "../../core_api.h"

class GameComCore : public Core {
public:
    GameComCore();
    bool load(const std::vector<RomFile>& roms, std::string& error) override;
    void reset() override;
    void runFrame() override;
    const uint32_t* frameBuffer() const override { return m_frame.data(); }
    int frameWidth() const override { return 200; }
    int frameHeight() const override { return 160; }
    double refreshRate() const override { return 59.732155; }
    int sampleRate() const override { return 44100; }
    size_t readAudio(int16_t* out, size_t maxSamples) override;
    void setInputs(uint32_t in) override { m_in = in; }
    void setAnalog(int stick, float x, float y) override { if (stick == 9) { m_touch = x > -1.5f; m_x = (x + 1) / 2; m_y = (y + 1) / 2; } }
    void setOption(int id, int value) override { if (id == 7) m_grey = value & 1; }
    void setWallClock(int64_t t) override { m_clock = t; }
    bool mediaInsert(int drive, const std::string& path, std::string& error) override;
    bool mediaSave(int drive, const std::string& path) override;
    void mediaEject(int drive) override { if (drive == 0 || drive == 2) { m_cart[drive / 2].clear(); reset(); } }
    void memory(std::vector<MemRegion>& out) override { out.push_back({ "ram", m_s.ram, sizeof(m_s.ram) }); out.push_back({ "nvram", m_s.keep, sizeof(m_s.keep) }); }
    bool saveState(std::vector<uint8_t>& out) override;
    bool loadState(const std::vector<uint8_t>& in) override;

private:
    uint8_t read(uint32_t a) const;
    void write(uint32_t a, uint8_t d);
    uint8_t rom(size_t a) const;
    void keys();
    void timers(int cycles);
    void dma();
    void sound(int cycles);
    void line(int x);
    void autoStart();

    Sm8500 m_cpu;
    uint8_t m_inner[0x1000] {};
    std::vector<uint8_t> m_kernel, m_cart[2];
    std::vector<uint32_t> m_frame;
    std::vector<float> m_shade;
    std::vector<int16_t> m_audio;
    uint32_t m_in = 0;
    bool m_touch = false; float m_x = 0, m_y = 0;
    int m_grey = 0;
    int64_t m_clock = 0;
    struct State {
        uint8_t ram[0x400], video[0x4000], keep[0x2000], slot, dirty, menu, started, asks; int32_t frames;
        struct { uint8_t on, top; uint32_t count, max; } t[2];
        struct { double left; uint8_t at; } v[3];
        int32_t cycles; double second, acc; float sum, hpIn, hpOut; uint32_t noise;
    } m_s {};
};
