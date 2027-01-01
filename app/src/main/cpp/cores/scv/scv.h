// PocketPlug - Epoch Super Cassette Vision (1984)
// SPDX-License-Identifier: BSD-3-Clause
//
// Written after MAME's epoch/scv.cpp and bus/scv/rom.cpp (Wilbert Pol; BSD-3-Clause):
//   uPD7801G at 4 MHz with 4 KB of ROM inside, the EPOCH TV-1 picture chip with 128 objects, and a uPD1771C whose own
//   program makes the sound. Cartridges of 8 to 128 KB, some with memory of their own.
//
// Media 0 = a cartridge (joined, if it's several chips).
// Inputs: player 1's left, right, up, down, two buttons in bits 0-5, player 2's in 8-13; the keys 0-9, CL, EN in 16-27; PAUSE 28.
#pragma once
#include "../../common/upd1771.h"
#include "../../common/upd7801.h"
#include "../../core_api.h"

class SuperCassetteVisionCore : public Core {
public:
    SuperCassetteVisionCore();
    bool load(const std::vector<RomFile>& roms, std::string& error) override;
    void reset() override;
    void runFrame() override;
    const uint32_t* frameBuffer() const override { return m_frame.data(); }
    int frameWidth() const override { return 192; }
    int frameHeight() const override { return 222; }
    double refreshRate() const override { return 14318181.0 / 2 / 456 / 262; }
    int sampleRate() const override { return 44100; }
    size_t readAudio(int16_t* out, size_t maxSamples) override;
    void setInputs(uint32_t in) override { m_pad = in; m_in = in | m_keys; }
    void keyEvent(int code, bool down) override { if (code >= 0 && code < 12) { const uint32_t b = 1u << (16 + code); m_keys = down ? m_keys | b : m_keys & ~b; m_in = m_pad | m_keys; } }
    bool mediaInsert(int drive, const std::string& path, std::string& error) override;
    bool mediaSave(int drive, const std::string& path) override;
    void mediaEject(int) override { m_cart.clear(); reset(); }
    void memory(std::vector<MemRegion>& out) override;
    bool saveState(std::vector<uint8_t>& out) override;
    bool loadState(const std::vector<uint8_t>& in) override;

private:
    uint8_t read(uint16_t a) const;
    void write(uint16_t a, uint8_t d);
    void run(int clocks);
    void draw();
    void object(int x, int y, int tile, uint8_t col, bool left, bool right, bool top, bool bottom, int clip);

    Upd7801 m_cpu { Upd7801::K7801 };
    Upd1771 m_snd;
    uint8_t m_rom[0x1000] {}, m_font[0x400] {};
    std::vector<uint8_t> m_cart;
    int m_ramSize = 0;
    uint32_t m_pad = 0, m_keys = 0;
    uint8_t m_dot[256 * 256] {};
    std::vector<uint32_t> m_frame;
    std::vector<int16_t> m_audio;
    uint32_t m_in = 0;
    struct State {
        uint8_t inner[0x80], video[0x1404], ram[0x2000], pa, pc, dirty, late, lateByte;
        int32_t cpuLeft, sndLeft, lineLeft; double acc; float sum, hpIn, hpOut;
    } m_s {};
};
