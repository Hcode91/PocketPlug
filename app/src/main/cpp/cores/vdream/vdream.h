// PocketPlug - VTech V.Smile family (V.Smile, V.Smile Baby, V.Smile Motion), on V.Dream's core
// SPDX-License-Identifier: GPL-3.0-or-later
#pragma once
#include "../../core_api.h"
#include <string>
#include <vector>

// V.Dream's core keeps its machine in file-level statics, so only one runs at a time
// (PocketPlug only ever has one core alive).
class VdreamCore : public Core {
public:
    enum class Kind { VSMILE, VSMILE_BABY, VSMILE_MOTION };
    explicit VdreamCore(Kind kind);
    ~VdreamCore() override;
    bool wantsRomPaths() const override { return true; }
    bool load(const std::vector<RomFile>& roms, std::string& error) override;
    void reset() override;
    void runFrame() override;
    const uint32_t* frameBuffer() const override { return m_fb.data(); }
    int frameWidth() const override { return W; }
    int frameHeight() const override { return H; }
    double refreshRate() const override { return 60.0; }
    int sampleRate() const override { return 48000; }
    size_t readAudio(int16_t* out, size_t maxSamples) override;
    void setInputs(uint32_t pressed) override;
    void memory(std::vector<MemRegion>& out) override;
    bool saveState(std::vector<uint8_t>& out) override;
    bool loadState(const std::vector<uint8_t>& in) override;

    // Inputs. V.Smile / Motion: the stick, the four coloured keys, ENTER, HELP, EXIT, ABC.
    enum : uint32_t {
        UP = 1u << 0, DOWN = 1u << 1, LEFT = 1u << 2, RIGHT = 1u << 3,
        RED = 1u << 4, YELLOW = 1u << 5, BLUE = 1u << 6, GREEN = 1u << 7,
        ENTER = 1u << 8, HELP = 1u << 9, EXIT = 1u << 10, ABC = 1u << 11,
    };
    // V.Smile Baby's pad: five coloured keys, the cloud and ball keys, EXIT and the mode switch.
    enum : uint32_t {
        B_YELLOW = 1u << 0, B_BLUE = 1u << 1, B_ORANGE = 1u << 2, B_GREEN = 1u << 3, B_RED = 1u << 4,
        B_CLOUD = 1u << 5, B_BALL = 1u << 6, B_EXIT = 1u << 7,
        B_MODE1 = 1u << 8, B_MODE2 = 1u << 9, B_MODE3 = 1u << 10,
    };

private:
    static constexpr int W = 320, H = 240;
    bool start(std::string& error);
    void stop();
    Kind m_kind;
    bool m_running = false;
    std::string m_bios, m_game, m_stateTmp;
    uint8_t m_gameCrc[4] = {};   // the cartridge file's CRC-32, little-endian: the "game" region achievements check
    std::vector<uint32_t> m_fb;
    std::vector<int16_t> m_stereo;
    std::vector<int16_t> m_audio;
    uint32_t m_inputs = 0;
};
