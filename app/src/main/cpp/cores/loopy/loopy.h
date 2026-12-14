// PocketPlug - Casio Loopy (My Seal Computer SV-100), on LoopyMSE
// SPDX-License-Identifier: GPL-3.0-or-later
#pragma once
#include "../../core_api.h"
#include <vector>

// LoopyMSE keeps its machine in namespace-level statics, so only one Loopy runs at a time
// (PocketPlug only ever has one core alive).
class LoopyCore : public Core {
public:
    LoopyCore();
    ~LoopyCore() override;
    bool load(const std::vector<RomFile>& roms, std::string& error) override;
    void reset() override;
    void runFrame() override;
    const uint32_t* frameBuffer() const override { return m_fb.data(); }
    int frameWidth() const override { return W; }
    int frameHeight() const override { return H; }
    double refreshRate() const override { return 60.0; }
    int sampleRate() const override;
    size_t readAudio(int16_t* out, size_t maxSamples) override;
    void setInputs(uint32_t pressed) override;
    void memory(std::vector<MemRegion>& out) override;
    bool saveState(std::vector<uint8_t>& out) override { out.clear(); return false; }
    bool loadState(const std::vector<uint8_t>& in) override { (void)in; return false; }

    // Inputs (the Loopy pad): the d-pad, A / B / C / D, L / R and START; the mouse buttons
    enum : uint32_t {
        UP = 1u << 0, DOWN = 1u << 1, LEFT = 1u << 2, RIGHT = 1u << 3,
        A = 1u << 4, B = 1u << 5, C = 1u << 6, D = 1u << 7,
        L1 = 1u << 8, R1 = 1u << 9, START = 1u << 10,
    };

private:
    static constexpr int W = 256, H = 240;
    void start();
    void stop();
    bool m_running = false;
    std::vector<uint8_t> m_bios, m_sound, m_cart;
    std::vector<uint32_t> m_fb;
    std::vector<int16_t> m_audio;
    double m_audioFrac = 0;
    uint32_t m_inputs = 0;
};
