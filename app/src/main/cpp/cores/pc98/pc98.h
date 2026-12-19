// PocketPlug - NEC PC-9801 / PC-9821, on NP2kai
// SPDX-License-Identifier: MIT
//
// NP2kai (the Neko Project II authors, SimK's np21/w and AZO; MIT, with GPL parts) is built into
// PocketPlug as a static library (third_party/np2kai) and driven through its libretro frontend,
// whose names all carry an np2k_ prefix. This core is the small libretro host for it: it writes
// the user's ROMs where NP2kai looks for them (bios.rom, font.rom, itf.rom, sound.rom), answers its
// option queries, collects its picture and sound, and passes keys, the mouse and disks through.
//
// PC-9801 (1982): MAME's pc9801 set. The twelve IPL chips make the 96 KB BIOS with N88-BASIC(86);
// the character ROMs and kanji ROM make NP2kai's font.rom. NP2kai runs it as a PC-9801VM (V30 class).
// PC-9821: MAME's pc9821 set (bios.rom, itf.rom, font.rom), run on NP2kai's 486 / Pentium core with
// the PC-9801-86 sound board, PEGC 256-colour graphics and extended memory for Windows 3.1 / 95.
// Either takes the PC-9801-26K board's sound.rom (MAME's pc9801_26) when it's there.
//
// Keys: keyEvent(code) with PC-98 key codes 0x00-0x7f. Inputs: bits 0-2 the mouse's left, middle and
// right buttons; stick 9 the mouse's movement. Drives: 0 / 1 floppy (.d88 .fdi .hdm .fdd .xdf .nfd
// .dup .tfd .88d .d98 .98d), 2 / 3 hard disk (.hdi .nhd .thd .vhd .hdd .hdn; restarts). Drive 4 makes
// a blank 40 MB .hdi at the given path.

#pragma once
#include "../../core_api.h"
#include <string>
#include <vector>

class Pc98Core : public Core {
public:
    enum Model { PC9801 = 0, PC9821 = 1 };
    explicit Pc98Core(Model m);
    ~Pc98Core() override;
    bool load(const std::vector<RomFile>& roms, std::string& error) override;
    void reset() override;
    void runFrame() override;
    const uint32_t* frameBuffer() const override { return m_frame.data(); }
    int frameWidth() const override { return kW; }
    int frameHeight() const override { return kH; }
    double refreshRate() const override { return 56.4; }
    int sampleRate() const override { return 44100; }
    size_t readAudio(int16_t* out, size_t maxSamples) override;
    void setInputs(uint32_t pressed) override { m_buttons = pressed & 7; }
    void setAnalog(int stick, float x, float y) override;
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

    static constexpr int kW = 640, kH = 480;   // 400-line screens are stretched to 4:3 like a PC-98 monitor

private:
    bool start(std::string& error);
    void applyOptions();

    Model m_model;
    std::vector<uint32_t> m_frame;
    std::vector<int16_t> m_audio;
    std::vector<int> m_keys;           // queued key events: code | 0x100 when down
    uint32_t m_buttons = 0;
    float m_mx = 0, m_my = 0;
    bool m_loaded = false, m_started = false, m_rgb565 = true;
    std::string m_dir;                 // the scratch folder NP2kai treats as its system folder
    std::string m_fdd[2], m_hdd[2];
    int m_speed = 1, m_sound = 0;      // options: CPU speed (0-3), sound board (0-2)
};
