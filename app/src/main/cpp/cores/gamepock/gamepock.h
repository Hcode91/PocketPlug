// PocketPlug - Epoch Game Pocket Computer (1984)
// SPDX-License-Identifier: BSD-3-Clause
//
// Written after MAME's epoch/gamepock.cpp and video/hd44102.cpp (Wilbert Pol, hap; BSD-3-Clause):
//   uPD78C06 at 6 MHz with 4 KB of ROM inside, 2 KB RAM, cartridges of 8 or 16 KB, a 75 x 64 LCD behind three HD44102s, a
//   beeper on the processor's timer.
//
// Media 0 = a cartridge; without one the ROM's own drawing program and sliding puzzle are there.
// Inputs: left, right, up, down in bits 0-3, buttons 1-4 in 4-7, SELECT 8, START 9.
#pragma once
#include "../../common/upd7801.h"
#include "../../core_api.h"

class GamePocketCore : public Core {
public:
    GamePocketCore();
    bool load(const std::vector<RomFile>& roms, std::string& error) override;
    void reset() override;
    void runFrame() override;
    const uint32_t* frameBuffer() const override { return m_frame.data(); }
    int frameWidth() const override { return 75; }
    int frameHeight() const override { return 64; }
    double refreshRate() const override { return 60; }
    int sampleRate() const override { return 44100; }
    size_t readAudio(int16_t* out, size_t maxSamples) override;
    void setInputs(uint32_t in) override { m_in = in; }
    bool mediaInsert(int drive, const std::string& path, std::string& error) override;
    void mediaEject(int) override { m_cart.clear(); reset(); }
    void memory(std::vector<MemRegion>& out) override { out.push_back({ "ram", m_s.ram, sizeof(m_s.ram) }); }
    bool saveState(std::vector<uint8_t>& out) override;
    bool loadState(const std::vector<uint8_t>& in) override;

private:
    struct Lcd { uint8_t ram[4][50], x, y, page, up, off; };
    void control(uint8_t d);

    Upd7801 m_cpu { Upd7801::K78C06 };
    uint8_t m_rom[0x1000] {};
    std::vector<uint8_t> m_cart;
    std::vector<uint32_t> m_frame;
    std::vector<int16_t> m_audio;
    std::vector<float> m_shade;                 // the LCD is slow: pictures fade into one another
    uint32_t m_in = 0;
    struct State { uint8_t ram[0x800], inner[0x80], control, data, beep; Lcd lcd[3]; double cycles, acc; float sum, hpIn, hpOut; } m_s {};
};
