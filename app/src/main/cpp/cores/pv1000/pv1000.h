// PocketPlug - Casio PV-1000 (1983)
// SPDX-License-Identifier: BSD-3-Clause
//
// Written after MAME's casio/pv1000.cpp (Wilbert Pol, sound by David Viens; BSD-3-Clause):
//   Z80 at 3.58 MHz, stopped by the NEC D65010G031 while it draws; 2 KB of RAM; three square waves. No system ROM.
//
// Inputs: bits 0-7 player 1's select, start, down, right, left, up, first and second button; 8-15 player 2's.
#pragma once
#include "../../core_api.h"
#include "../../common/z80/z80.h"

class Pv1000Core : public Core {
public:
    Pv1000Core();
    bool load(const std::vector<RomFile>& roms, std::string& error) override;
    void reset() override;
    void runFrame() override;
    const uint32_t* frameBuffer() const override { return m_frame.data(); }
    int frameWidth() const override { return 224; }
    int frameHeight() const override { return 244; }
    double refreshRate() const override { return 17897725.0 / 4 / 288 / 262; }
    int sampleRate() const override { return 44100; }
    size_t readAudio(int16_t* out, size_t maxSamples) override;
    void setInputs(uint32_t in) override { m_in = in; }
    void memory(std::vector<MemRegion>& out) override { out.push_back({ "ram", m_s.ram, sizeof(m_s.ram) }); }
    bool saveState(std::vector<uint8_t>& out) override;
    bool loadState(const std::vector<uint8_t>& in) override;

    uint8_t in(int port);
    void out(int port, uint8_t d);
    uint8_t read(uint16_t a) const { return a < 0x8000 ? (a < m_cart.size() ? m_cart[a] : 0xff) : a >= 0xb800 && a < 0xc000 ? m_s.ram[a - 0xb800] : 0; }
    void write(uint16_t a, uint8_t d) { if (a >= 0xb800 && a < 0xc000) m_s.ram[a - 0xb800] = d; }

private:
    uint8_t sticks() const;
    void draw(int row);
    void audioTo(int64_t t);

    z80 m_z;
    std::vector<uint8_t> m_cart, m_chars;
    std::vector<uint32_t> m_frame;
    std::vector<int16_t> m_audio;
    float m_hpIn = 0, m_hpOut = 0;
    uint32_t m_in = 0;
    struct State {
        uint8_t ram[0x800];
        uint8_t reg[8], irqOn, irq, bank, force, border, off;
        int64_t now, frameAt, audioAt;              // in clocks of 17.897725 MHz
        struct { uint32_t count; uint8_t period, val; } voice[3];
        uint8_t mix;
        double pos;
    } m_s {};
};
