// PocketPlug - VTech CreatiVision (1981)
// SPDX-License-Identifier: BSD-3-Clause
//
// Written after MAME's vtech/crvision.cpp and bus/crvision/rom.cpp (Wilbert Pol, Curt Coder, Fabio Priuli; BSD-3-Clause):
//   6502 at 2 MHz, 1 KB of RAM, TMS9929 at 50 Hz, SN76489A, a 6821 for the controllers, whose keypads together are a
//   keyboard. Cartridges of 4 to 18 KB. The cassette and printer interfaces aren't in here.
//
// Media 0: another cartridge (it starts). Option 1: start again.
// Inputs: bits 0-5 player 1's up, down, left, right, button 1 and 2; 8-13 player 2's; 16 = RESET.
// Keys: row of the PIA * 64 + line * 8 + bit, as in MAME's PA0.0 to PA3.7; 112 = RESET.
#pragma once
#include "../../core_api.h"
#include "../../common/m6502.h"
#include "../../common/pia6821.h"
#include "../../common/sn76489.h"
#include "../../common/tms9928a.h"

class CreatiVisionCore : public Core, private PIA6821::Host {
public:
    CreatiVisionCore();
    bool load(const std::vector<RomFile>& roms, std::string& error) override;
    void reset() override;
    void runFrame() override;
    const uint32_t* frameBuffer() const override { return m_frame.data(); }
    int frameWidth() const override { return W; }
    int frameHeight() const override { return H; }
    double refreshRate() const override { return 10738635.0 / 2 / 342 / 313; }
    int sampleRate() const override { return 44100; }
    size_t readAudio(int16_t* out, size_t maxSamples) override;
    void setInputs(uint32_t in) override;
    void keyEvent(int code, bool down) override;
    bool mediaInsert(int drive, const std::string& path, std::string& error) override;
    void mediaEject(int drive) override { if (drive == 0) { m_cart.clear(); reset(); } }
    void setOption(int id, int value) override { if (id == 1 && value) reset(); }
    void memory(std::vector<MemRegion>& out) override { out.push_back({ "ram", m_s.ram, sizeof(m_s.ram) }); out.push_back({ "vram", m_vdp.vram, sizeof(m_vdp.vram) }); }
    bool saveState(std::vector<uint8_t>& out) override;
    bool loadState(const std::vector<uint8_t>& in) override;

    uint8_t read(uint16_t a);
    void write(uint16_t a, uint8_t d);

private:
    bool use(std::vector<uint8_t> cart, std::string& error);
    static constexpr int W = 280, H = 216;
    bool hasInA() override { return true; }
    uint8_t inA() override { return 0xff; }
    bool hasInB() override { return true; }
    uint8_t inB() override;
    void outA(uint8_t d) override { m_s.rows = ~d & 15; }
    void outB(uint8_t d, uint8_t) override { m_s.latch = d; }
    void cb2(int s) override { if (!s) { audioTo(m_s.now); m_psg.write(m_s.latch); m_s.busy = 32; m_pia.cb1W(0); } }
    void audioTo(int64_t t);

    M6502 m_cpu;
    PIA6821 m_pia;
    Sn76489 m_psg;
    Tms9928a m_vdp;
    std::vector<uint8_t> m_bios, m_cart;
    std::vector<uint32_t> m_frame;
    std::vector<int16_t> m_audio;
    float m_hpIn = 0, m_hpOut = 0;
    uint32_t m_in = 0;
    uint8_t m_keys[4][8] {};
    struct State {
        uint8_t ram[0x400];
        uint8_t rows, latch;
        int64_t now, audioAt;
        double cycles, pos, sum;
        int32_t count, busy;                        // busy: cycles until the sound chip is ready (CB1)
    } m_s {};
};
