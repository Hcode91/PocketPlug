// PocketPlug - Apple II family, on AppleWin
// SPDX-License-Identifier: GPL-2.0-or-later
//
// AppleWin (Tom Charlesworth, Michael Pohoreski, Nick Westgate and many others; the Linux /
// libretro version by Andrea Odetti; GPL-2+) is built into PocketPlug as a static library
// (third_party/applewin) and driven through its libretro frontend, whose entry points are
// renamed aw_retro_*. This core is the small libretro host for it: it hands AppleWin the
// user's ROM files, answers its option queries, collects its picture and sound, and passes
// key presses, the joystick and disk images through.
//
// ROMs come from MAME's sets: the Apple //e (enhanced) CD and EF ROMs and character ROM
// (apple2ee) and the Disk II's boot PROM (a2diskiing).
//
// Keys: keyEvent(code): 0x00-0x7f the character the //e keyboard sends, 0x80 CTRL+RESET, 0x81 / 0x82
// Open / Solid Apple. Inputs: 0-3 joystick up / down / left / right, 4 button 0, 5 button 1.

#pragma once
#include "../../core_api.h"
#include <string>
#include <vector>

class Apple2Core : public Core {
public:
    Apple2Core();
    ~Apple2Core() override;
    bool load(const std::vector<RomFile>& roms, std::string& error) override;
    void reset() override;
    void runFrame() override;
    const uint32_t* frameBuffer() const override { return m_frame.data(); }
    int frameWidth() const override { return m_w; }
    int frameHeight() const override { return m_h; }
    double refreshRate() const override { return 60.0; }
    int sampleRate() const override { return m_rate; }
    size_t readAudio(int16_t* out, size_t maxSamples) override;
    void setInputs(uint32_t pressed) override { m_inputs = pressed; }
    void keyEvent(int code, bool down) override;
    void setOption(int id, int value) override;
    bool mediaInsert(int drive, const std::string& path, std::string& error) override;
    void mediaEject(int drive) override;
    int mediaActivity() override;
    void memory(std::vector<MemRegion>& out) override;
    bool saveState(std::vector<uint8_t>& out) override;
    bool loadState(const std::vector<uint8_t>& in) override;

    // the libretro callbacks (static, as libretro has no user data pointer)
    static bool env(unsigned cmd, void* data);
    static void video(const void* data, unsigned width, unsigned height, size_t pitch);
    static size_t audioBatch(const int16_t* data, size_t frames);
    static void audioSample(int16_t l, int16_t r);
    static void inputPoll();
    static int16_t inputState(unsigned port, unsigned device, unsigned index, unsigned id);

private:
    bool start(std::string& error);

    std::vector<uint8_t> m_romMain, m_romVideo, m_romDisk;
    std::vector<uint32_t> m_frame;
    int m_w = 560, m_h = 384, m_rate = 44100;
    std::vector<int16_t> m_audio;
    uint32_t m_inputs = 0;
    bool m_loaded = false;
    std::string m_disks[2];           // the disks in drives 1 and 2
    std::string m_videoMode = "Color (Composite Idealized)";
    std::vector<MemRegion> m_mem;
    std::string m_saveDir;
};
