// PocketPlug - Nintendo DS and Nintendo DSi, on melonDS
// SPDX-License-Identifier: GPL-3.0-or-later
//
// melonDS (Arisotura and the melonDS team; GPL-3.0-or-later) is a library of its own (third_party/melonds) behind a
// small interface; this core feeds it the console's files, the game, buttons, stylus, microphone and camera.
//
// Files: DSi - dsi_bios9.bin, dsi_bios7.bin, dsi_firmware.bin, dsi_nand.bin (never written to); DS - optional
// bios9.rom, bios7.rom, firmware.bin (a free replacement is built in). Anything else is the game; a DSi without one
// starts its menu. DSiWare titles are installed in memory on top of the NAND and started directly.
//
// Picture: 256 x 384, the upper screen above the lower one. Sound: stereo.
// Inputs: bits 0-11 A B Select Start Right Left Up Down R L X Y, 12 blow into the microphone, 13 lid closed.
// setAnalog(0, x, y): the stylus at pixel x, y of the lower screen; x < 0: lifted.
// Media 0: the game's save file (or, without a game, what the DSi Menu changed).
// mediaActivity: bit 0 the outer camera is on, bit 1 the inner one, bit 2 there is a save to write, bit 3 switched off.
#pragma once
#include "../../core_api.h"
#include <memory>

namespace ppds { class Console; }

class NdsCore : public Core {
public:
    explicit NdsCore(bool dsi);
    ~NdsCore() override;
    bool load(const std::vector<RomFile>& roms, std::string& error) override;
    bool wantsRomPaths() const override { return true; }
    void reset() override;
    void runFrame() override;
    const uint32_t* frameBuffer() const override { return m_frame.data(); }
    int frameWidth() const override { return 256; }
    int frameHeight() const override { return 384; }
    double refreshRate() const override { return 33513982.0 / 560190.0; }
    int sampleRate() const override { return 48000; }
    int audioChannels() const override { return 2; }
    size_t readAudio(int16_t* out, size_t maxSamples) override;
    void setInputs(uint32_t pressed) override { m_inputs = pressed; }
    void setAnalog(int stick, float x, float y) override;
    void setWallClock(int64_t localSeconds) override;
    void cameraFrame(const uint32_t* argb, int w, int h) override;
    void micInput(const int16_t* mono, size_t n, int rate) override;
    bool mediaInsert(int drive, const std::string& path, std::string& error) override;
    bool mediaSave(int drive, const std::string& path) override;
    int mediaActivity() override;
    void memory(std::vector<MemRegion>& out) override;
    bool saveState(std::vector<uint8_t>& out) override;
    bool loadState(const std::vector<uint8_t>& in) override;

private:
    bool m_dsi;
    std::unique_ptr<ppds::Console> m_ds;
    std::vector<uint32_t> m_frame;
    uint32_t m_inputs = 0, m_rnd = 1;
    bool m_touch = false, m_off = false;
    int m_tx = 0, m_ty = 0;
    int32_t m_breath = 0;
    double m_micPhase = 0;
};
