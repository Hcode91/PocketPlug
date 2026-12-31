// PocketPlug - Commodore 64, on VICE
// SPDX-License-Identifier: GPL-2.0-or-later
//
// VICE (GPL-2.0-or-later; the VICE team) in its libretro edition, built as x64sc (its cycle-exact C64)
// into a static library (third_party/vice_c64, from the source tree it shares with the C64 DTV), all
// names carrying a vc64_ prefix. This core is the small libretro host for it. No ROMs are built in: the
// user's MAME sets c64 and c1541 give BASIC, KERNAL, characters and the drive's DOS, and JiffyDOS for both.
//
// Inputs: joystick 1 (the player's) bits 0-4 up / down / left / right / fire, bit 5 second fire button;
// bits 8-13 the same for the other joystick. Option 0 says which port joystick 1 is plugged into.
// Keys: keyEvent(code) with the C64's own keyboard matrix, code = row * 8 + column (0-63); 64 = RESTORE.
// Drives: 0 = a game to start (disk, tape, cartridge, program or an .m3u list of disks), 1 = another disk
// for the drive while the game runs, 2 = a cartridge, tape or disk without starting it.
// Options: 0 joystick port (1 / 2); 1 TV system (0 PAL, 1 NTSC); 2 JiffyDOS; 3 quick loading (warp while
// the disk or tape turns); 4 sound chip (0 = 6581, 1 = 8580); 5 drive sounds; 6 cassette key (0 stop, 1 play,
// 2 fast forward, 3 rewind, 4 record, 5 counter to 000); 7 write protection; 8 memory expansion (REU, 512 KB);
// 9 write what a game saved to the disk's file now (the app is being left).

#pragma once
#include "../../core_api.h"
#include <map>
#include <string>
#include <vector>

class C64Core : public Core {
public:
    C64Core();
    ~C64Core() override;
    bool load(const std::vector<RomFile>& roms, std::string& error) override;
    void reset() override;
    void runFrame() override;
    const uint32_t* frameBuffer() const override { return m_frame.data(); }
    int frameWidth() const override { return kW; }
    int frameHeight() const override { return kH; }
    double refreshRate() const override { return m_fps; }
    int sampleRate() const override { return 48000; }
    size_t readAudio(int16_t* out, size_t maxSamples) override;
    void setInputs(uint32_t pressed) override { m_inputs = pressed; }
    void keyEvent(int code, bool down) override;
    void setOption(int id, int value) override;
    bool mediaInsert(int drive, const std::string& path, std::string& error) override;
    void mediaEject(int drive) override;
    int mediaActivity() override;      // bit 0 drive, 1 tape turning, 2 loading at full speed, 3 tape in, 4-6 its key, 8-17 its counter
    void memory(std::vector<MemRegion>& out) override;
    bool saveState(std::vector<uint8_t>& out) override;
    bool loadState(const std::vector<uint8_t>& in) override;

    static bool env(unsigned cmd, void* data);
    static void video(const void* data, unsigned width, unsigned height, size_t pitch);
    static size_t audioBatch(const int16_t* data, size_t frames);
    static void audioSample(int16_t l, int16_t r);
    static void inputPoll();
    static int16_t inputState(unsigned port, unsigned device, unsigned index, unsigned id);

    static constexpr int kW = 384, kH = 272;   // the PAL picture with its borders; NTSC's 247 lines sit in the middle

private:
    bool start(std::string& error);
    void opt(const char* key, const char* value);
    void applyKeys();

    struct Key { int held = 0; bool up = false; };
    std::vector<uint32_t> m_frame;
    std::vector<int16_t> m_audio;
    std::vector<int> m_keys;           // queued key events: code | 0x100 when down
    std::map<int, Key> m_down;         // keys held, for how many frames
    std::map<std::string, std::string> m_opts;
    uint32_t m_inputs = 0;
    bool m_loaded = false, m_started = false, m_rgb565 = true, m_changed = false, m_ntsc = false, m_quick = true, m_warp = false;
    double m_fps = 50.125;
    std::string m_dir, m_save, m_game;
};
