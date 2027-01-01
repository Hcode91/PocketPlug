// PocketPlug - a 1997 Pentium PC for BeOS 5, on 86Box
// SPDX-License-Identifier: GPL-2.0-or-later
//
// The PC engine is 86Box (third_party/pcbox, a library of its own): a Pentium MMX board with SeaBIOS (free, built in), a Matrox
// Millennium, an Ensoniq AudioPCI, a hard disk, a CD drive and a floppy drive: parts BeOS has its own drivers for. The user's BeOS
// disc becomes the hard disk (beos_disk.h).
//
// Drives: 0 the start floppy, 1 any floppy, 2 the hard disk (restarts), 3 a CD (.iso, .cue, .bin ...), 4 a folder whose files go onto a CD
// that BeOS unpacks by itself into its Games folder.
// The same PC runs FreeBSD 4 (BeosCore(true)): its hard disk is made by cores/freebsd, it starts from it without a floppy, and the files from
// drive 4 are on a CD for "mount /cdrom".
// Keys: keyEvent(code) with PC set 1 scan codes, extended ones + 0x80. Inputs: bit 16 / 18 / 17 the mouse's left / right / middle button.
// Sticks: 8 puts the pointer at a place in the picture (0..1), 9 moves the mouse, 10 turns its wheel (y), 11 sets its buttons
// (x: 1 left, 2 right, 4 middle) in step with 8.
// mediaActivity: bits 0-2 floppy, hard disk, CD; 3 the disc from drive 4 is unpacked and out again; 8-18 and 19-29 the picture's width and height in the frame.
#pragma once
#include "../../core_api.h"
#include <deque>

class BeosCore : public Core {
public:
    explicit BeosCore(bool freebsd = false);
    ~BeosCore() override;
    bool load(const std::vector<RomFile>& roms, std::string& error) override;
    void reset() override;
    void runFrame() override;
    const uint32_t* frameBuffer() const override { return m_frame.data(); }
    int frameWidth() const override { return kW; }
    int frameHeight() const override { return kH; }
    double refreshRate() const override { return 60.0; }
    int sampleRate() const override { return 48000; }
    int audioChannels() const override { return 2; }
    size_t readAudio(int16_t* out, size_t maxSamples) override;
    void setInputs(uint32_t pressed) override;
    void setAnalog(int stick, float x, float y) override;
    void keyEvent(int code, bool down) override;
    void setOption(int id, int value) override;
    bool mediaInsert(int drive, const std::string& path, std::string& error) override;
    void mediaEject(int drive) override;
    bool mediaSave(int drive, const std::string& path) override;
    int mediaActivity() override;
    bool saveState(std::vector<uint8_t>&) override { return false; }
    bool loadState(const std::vector<uint8_t>&) override { return false; }

    static constexpr int kW = 1024, kH = 768;

private:
    const bool m_bsd;
    struct Act { int kind; float x, y; uint32_t buttons; };   // 0 go to a place, 1 the buttons
    bool start(std::string& error);
    void stop();
    void picture();
    void pointer(int ms);
    void message(const char* a, const char* b);

    std::vector<uint32_t> m_frame, m_raw;
    std::string m_dir, m_hd, m_boot, m_cd, m_fd, m_stopped;
    std::deque<Act> m_acts;
    uint32_t m_buttons = 0, m_sent = 0, m_finger = 0;
    int m_speed = 1, m_ram = 1;                               // options 0, 1
    int m_w = 640, m_h = 480, m_pw = 640, m_ph = 480;         // the PC's picture, and its size in the frame
    int m_actMs = 0, m_stuck = 0, m_lastX = 0, m_lastY = 0, m_settle = 0, m_wait = 0;
    double m_ms = 0;
    bool m_running = false, m_files = false, m_filesDone = false;
    long m_frames = 0;
};
