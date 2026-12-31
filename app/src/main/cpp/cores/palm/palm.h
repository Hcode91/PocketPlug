// PocketPlug - Palm OS handhelds: Palm m515 (2002), Palm IIIc (2000), Palm Vx (1999), Palm III (1998)
// SPDX-License-Identifier: GPL-3.0-or-later
//
// CloudpilotEmu (Christian Speckner), which grew out of Palm's own POSE, does the emulating: the DragonBall processor, the
// screen controllers and the sound output, with the Palm's ROM. This is the way in and out of it.
//
// Media 0 is a folder, and each folder is a Palm of its own: a new one is started and taken through its first-time setup,
// then the .prc and .pdb files in the folder are put on it; a hidden file in the folder (".PalmVx") keeps its memory,
// so it goes on where it was left. mediaSave(0) writes that. Media 1 puts one more file on it; media 9 starts a program by its database's name.
//
// The frame is 160 x 160. Inputs: 0-3 the application buttons, 4 up, 5 down, 6 power, 7 Applications, 8 Menu, 9 Calculator,
// 10 Find, 11 a tap in the writing area. setAnalog(0): the stylus, both 0-1 of the screen's width (the area under the
// screen goes on to 1.4); x below 0 = lifted. keyEvent: a typed character.
// Option 0: which Palm OS the next new folder gets (its place in the list of ROMs that are there). Option 1: soft reset.
// Option 2: 1 = grey screens are drawn white and black.

#pragma once
#include "../../core_api.h"

class PalmCore : public Core {
public:
    explicit PalmCore(const char* device);
    ~PalmCore() override;
    bool load(const std::vector<RomFile>& roms, std::string& error) override;
    void reset() override;
    void runFrame() override;
    const uint32_t* frameBuffer() const override { return m_frame.data(); }
    int frameWidth() const override { return 160; }
    int frameHeight() const override { return 160; }
    double refreshRate() const override { return 60; }
    int sampleRate() const override { return 44100; }
    size_t readAudio(int16_t* out, size_t maxSamples) override;
    void setInputs(uint32_t pressed) override;
    void setAnalog(int stick, float x, float y) override;
    void keyEvent(int code, bool down) override;
    void setOption(int id, int value) override;
    void setWallClock(int64_t localSeconds) override;
    bool mediaInsert(int drive, const std::string& path, std::string& error) override;
    bool mediaSave(int drive, const std::string& path) override;
    int mediaActivity() override;                       // 1 = the screen is on, 2 = programs run on it
    bool saveState(std::vector<uint8_t>& out) override;
    bool loadState(const std::vector<uint8_t>& in) override;

private:
    struct Rom { std::string name; std::vector<uint8_t> data; uint32_t crc; };
    bool open(size_t rom, std::string& error);
    void setUp();
    void wait(double seconds);
    void tap(int x, int y, double after);
    int install(const std::string& path);
    void woken();
    bool pack(std::vector<uint8_t>& out);
    bool unpack(const std::vector<uint8_t>& in);
    static bool owns(const PalmCore* c);

    const char* m_device;
    std::vector<Rom> m_roms;
    size_t m_rom = 0; int m_want = 0;
    std::string m_folder;
    std::vector<uint32_t> m_frame;
    std::vector<int16_t> m_audio, m_chunk;
    uint32_t m_in = 0;
    int m_px = -1, m_py = -1, m_iconFrames = 0;
    bool m_down = false, m_white = false, m_on = false;
};
