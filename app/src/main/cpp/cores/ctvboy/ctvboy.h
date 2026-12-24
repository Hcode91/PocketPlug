// PocketPlug - Gakken Compact Vision TV Boy
// SPDX-License-Identifier: BSD-3-Clause
//
// Port of MAME's misc/ctvboy.cpp (hap). The console is only the video chip
// (MC6847), 2 KB of RAM, a one-bit speaker and the controls: the processor is
// in the cartridge, an MC6801U4 (HD6801V0 in one game) at 3.579545 MHz / 4 with
// the game in its 4 KB of internal ROM, so there is no BIOS.

#pragma once
#include "../../core_api.h"
#include "../../common/m6801.h"
#include "../../common/mc6847.h"
#include <cstdint>
#include <vector>

// Input bits (1 = pressed): 0 up, 1 down, 2 left, 3 right, 4 A, 5 START / B, 6 PAUSE
class CtvBoyCore : public Core, M6801::Ports, MC6847::Host {
public:
    CtvBoyCore();
    bool load(const std::vector<RomFile>& roms, std::string& error) override;
    void reset() override;
    void runFrame() override;
    const uint32_t* frameBuffer() const override { return m_frame; }
    int frameWidth() const override { return MC6847::WIDTH; }
    int frameHeight() const override { return MC6847::HEIGHT; }
    double refreshRate() const override { return 3579545.0 / (228.0 * 262.0); }
    int sampleRate() const override { return 44100; }
    size_t readAudio(int16_t* out, size_t maxSamples) override;
    void setInputs(uint32_t pressed) override { m_inputs = pressed; }
    bool saveState(std::vector<uint8_t>& out) override;
    bool loadState(const std::vector<uint8_t>& in) override;
    // achievements: the MCU's RAM at 80-FF and 40-7F, the console's 2 KB, and the cartridge's CRC-32
    void memory(std::vector<MemRegion>& out) override {
        out.push_back({ "ram", m_cpu.state()->ram, 128 });
        out.push_back({ "low", m_s.low, sizeof(m_s.low) });
        out.push_back({ "vram", m_s.vram, sizeof(m_s.vram) });
        out.push_back({ "game", (const uint8_t*)&m_crc, 4 });
    }

private:
    uint8_t portIn(int port) override;
    void portOut(int port, uint8_t data, uint8_t ddr) override;
    uint8_t extRead(uint16_t a) override;
    void extWrite(uint16_t a, uint8_t d) override;
    uint8_t vdgInput(uint16_t address) override;
    void vdgFsync(int state) override;
    int64_t vdgNow() override { return m_cpu.cycles() * 4; }
    void audioTo(int64_t cycle);

    M6801 m_cpu;
    MC6847 m_vdg;
    std::vector<uint8_t> m_rom;
    uint32_t m_crc = 0;
    struct State {
        uint8_t vram[0x800];
        uint8_t low[0x40];         // the 6801U4's RAM at 40-7F
        uint8_t mux, speakerOn, level;
        double gain;               // the speaker's volume dies away once P15 is off
        int64_t decayAt, irqOff, nextHsync;
    } m_s;
    uint32_t m_inputs = 0;
    uint32_t m_frame[MC6847::WIDTH * MC6847::HEIGHT];
    int64_t m_audioLast = 0;
    double m_audioPhase = 0, m_audioAcc = 0, m_dc = 0;
    std::vector<int16_t> m_audio;
};
