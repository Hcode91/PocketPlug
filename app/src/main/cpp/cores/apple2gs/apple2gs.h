// PocketPlug - Apple IIGS, ROM 01 (1987) and ROM 3 (1989)
// SPDX-License-Identifier: GPL-3.0-or-later
//
// KEGS does the emulating (third_party/kegs); this is the way in and out of it. One machine at a time.
//
// Media 8: the folder where disks that were written to are kept (whole copies; the images stay as they are) and the Control Panel's
// settings. Media 0: a disk that the computer is started with; empty path: the computer alone. 1: another disk for that drive while
// it runs; 3: the second drive (800 KB or 140 KB, whichever the disk is). mediaSave: writes down what the disks have been given.
// Inputs: 0 up, 1 down, 2 left, 3 right, 4 / 5 the joystick's buttons, 8 the mouse button. setAnalog 9: how far the mouse goes, in dots
// of 640 x 200; 0: a joystick.
// Option 1: start again; 2: 1 = 1 MHz; 3: memory added, in MB; 4: Control-Reset.
// Keys: the Apple Desktop Bus's codes. mediaActivity: bit 29 = a drive is turning.
#pragma once
#include "../../core_api.h"

class Apple2gsCore : public Core {
public:
    explicit Apple2gsCore(bool rom3) : m_rom3(rom3) {}
    ~Apple2gsCore() override;
    bool load(const std::vector<RomFile>& roms, std::string& error) override;
    void reset() override;
    void runFrame() override;
    const uint32_t* frameBuffer() const override { return m_frame.data(); }
    int frameWidth() const override { return 704; }
    int frameHeight() const override { return 462; }
    double refreshRate() const override { return 59.92; }
    int sampleRate() const override { return 48000; }
    int audioChannels() const override { return 2; }
    size_t readAudio(int16_t* out, size_t maxSamples) override;
    void setInputs(uint32_t in) override { m_in = in; }
    void setAnalog(int stick, float x, float y) override;
    void keyEvent(int code, bool down) override;
    void setOption(int id, int value) override;
    bool mediaInsert(int drive, const std::string& path, std::string& error) override;
    bool mediaSave(int drive, const std::string& path) override;
    void mediaEject(int drive) override;
    int mediaActivity() override;
    void memory(std::vector<MemRegion>& out) override;
    bool saveState(std::vector<uint8_t>& out) override;
    bool loadState(const std::vector<uint8_t>& in) override;

private:
    struct Disk { int slot = 0, drive = 0; std::string path, work; };
    bool mine() const;
    void stop();
    bool boot(const std::string& path, std::string& error);
    bool put(Disk& d, int drive, const std::string& path, std::string& error);
    void take(Disk& d);
    bool m_rom3;
    std::string m_saves;
    std::vector<uint8_t> m_rom, m_letters;
    std::vector<uint32_t> m_frame = std::vector<uint32_t>(704 * 462, 0xff000000u);
    Disk m_disks[2];                         // what's in the first drive and in the second
    uint32_t m_in = 0;
    float m_mx = 0, m_my = 0, m_ax = 0, m_ay = 0;
    bool m_button = false;
    int m_mb = 4, m_slow = 0;
};
