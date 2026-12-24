// PocketPlug - Fujitsu FM TOWNS, on Tsugaru
// SPDX-License-Identifier: BSD-3-Clause
//
// Tsugaru (Soji Yamakawa / CaptainYS; BSD-3) is a library of its own (third_party/tsugaru) with a small C
// interface; this core feeds it ROMs, disks, keys, the pad and the mouse, and scales its picture to 640x480.
//
// ROMs: FMT_SYS, FMT_DOS, FMT_FNT and FMT_DIC (FMT_F20 and MYTOWNS when they're there), under those names or
// MAME's. Without a full set it runs on the FreeTOWNS project's compatible ROMs, which are built in (they are NOT
// Fujitsu's and don't run everything; see third_party/tsugaru/rom/LICENSE.md).
//
// Keys: keyEvent(code) with FM TOWNS JIS key codes. Inputs: bits 0-3 pad up / down / left / right, 4 A, 5 B,
// 6 RUN, 7 SELECT, 8-11 the six-button pad's C X Y Z, 16 / 18 the mouse's left / right button; stick 9 the mouse.
// Drives: 0 / 1 floppy (.d77 .d88 .rdd, raw .bin / .hdm / .xdf), 2 hard disk (restarts), 3 CD (.cue .iso .chd .ccd
// .mds, or a lone .bin / .img), 8 the file the machine's battery-backed settings live in.
#pragma once
#include "../../core_api.h"
#include <memory>
#include <string>
#include <vector>

class FmTownsCore : public Core {
public:
    FmTownsCore();
    ~FmTownsCore() override;
    bool load(const std::vector<RomFile>& roms, std::string& error) override;
    void reset() override;
    void runFrame() override;
    const uint32_t* frameBuffer() const override { return m_frame.data(); }
    int frameWidth() const override { return kW; }
    int frameHeight() const override { return kH; }
    double refreshRate() const override;
    int sampleRate() const override { return 44100; }
    size_t readAudio(int16_t* out, size_t maxSamples) override;
    void setInputs(uint32_t pressed) override { m_inputs = pressed; }
    void setAnalog(int stick, float x, float y) override;
    void keyEvent(int code, bool down) override;
    void setOption(int id, int value) override;
    bool mediaInsert(int drive, const std::string& path, std::string& error) override;
    void mediaEject(int drive) override;
    int mediaActivity() override;
    void memory(std::vector<MemRegion>& out) override;
    bool saveState(std::vector<uint8_t>& out) override;
    bool loadState(const std::vector<uint8_t>& in) override;

    static constexpr int kW = 640, kH = 480;

private:
    bool start(std::string& error);
    void stop();
    bool running() const;
    void picture();
    void message(const char* a, const char* b);
    void saveCmos();
    bool openCd(const std::string& path, std::string& use, std::string& error);

    std::vector<uint32_t> m_frame;
    std::vector<int> m_keys;
    uint32_t m_inputs = 0;
    float m_mx = 0, m_my = 0;
    std::string m_dir, m_fd[2], m_hd, m_cd, m_cmosPath, m_stopped;
    std::vector<uint8_t> m_cmos;
    int m_speed = 1, m_pad6 = 0, m_boot = 0, m_ram = 2, m_model = 0;   // options 0-4
    int m_frames = 0;
    bool m_off = false;
};
