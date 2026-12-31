// PocketPlug - Amstrad PCW 8256 and PCW 9512
// SPDX-License-Identifier: GPL-2.0-or-later
//
// Written after MAME's amstrad/pcw.cpp and pcw_v.cpp (Kevin Thacker; GPL-2.0+) and Jacob Nevins' description of the
// machine: Z80A at 4 MHz (less what the picture takes), 256 or 512 KB in 16 KB pages, 720 x 256 dots whose lines a
// table in memory puts in any order, a beeper of 3750 Hz, a uPD765 and the keyboard as sixteen bytes of memory.
// The program that starts the machine is in the printer controller's ROM (40026.ic701 / 40103.ic109). The printer is
// always there, ready, and prints nothing.
//
// Media 0 = drive A (.dsk; an empty path is a new disk), the machine is started again; 2 = drive A while it runs;
//   3 = drive B; 4 = a CP/M Plus disk, which starts the machine when the disk in A can't, and then makes room for it.
// Option 1: start again; 6: 1 = don't start when a disk goes in; 7: what a disk without a start of its own gets typed,
//   0 = nothing, 1 = the name of its only program; 8: 1 = green screen, 2 = white, 0 = the machine's own.
// setInputs: 0 up, 1 down, 2 left, 3 right, 4 fire of a Kempston or Spectravideo joystick.
// mediaActivity: 4 / 8 the drives, 16 = the CP/M disk is in A.
// Keys: line * 8 + bit of the bytes at 3FF0.
#pragma once
#include "../../core_api.h"
#include "../../common/upd765.h"
#include "../../common/z80/z80.h"

class PcwCore : public Core {
public:
    explicit PcwCore(bool pcw9512);
    bool load(const std::vector<RomFile>& roms, std::string& error) override;
    void reset() override;
    void runFrame() override;
    const uint32_t* frameBuffer() const override { return m_frame.data(); }
    int frameWidth() const override { return 720; }
    int frameHeight() const override { return 256; }
    double refreshRate() const override { return 50.0; }
    int sampleRate() const override { return 44100; }
    size_t readAudio(int16_t* out, size_t maxSamples) override;
    void setInputs(uint32_t in) override { m_joy = in; }
    void keyEvent(int code, bool down) override;
    void setOption(int id, int value) override;
    bool mediaInsert(int drive, const std::string& path, std::string& error) override;
    bool mediaSave(int drive, const std::string& path) override;
    void mediaEject(int drive) override;
    int mediaActivity() override;
    void memory(std::vector<MemRegion>& out) override { out.push_back({ "ram", m_ram.data(), m_ram.size() }); }
    bool saveState(std::vector<uint8_t>& out) override;
    bool loadState(const std::vector<uint8_t>& in) override;

    uint8_t read(uint16_t a) const;
    void write(uint16_t a, uint8_t d) { m_ram[size_t(m_s.wr[a >> 14]) * 0x4000 % m_ram.size() + (a & 0x3fff)] = d; }
    uint8_t in(uint8_t p);
    void out(uint8_t p, uint8_t d);

private:
    void banks();
    void drawLine(int y);
    void start();
    void typing();
    void interrupts();
    static int sum(DskImage& d);
    static bool boots(DskImage& d, bool pcw9512);
    std::string onlyProgram(DskImage& d) const;

    bool m_9512, m_quiet = false;
    int m_color = 0, m_typeName = 1;
    z80 m_cpu;
    Upd765 m_fdc;
    std::vector<uint8_t> m_boot, m_ram;
    DskImage m_system, m_waiting;               // the CP/M disk; the disk that takes its place
    std::string m_type;
    uint32_t m_joy = 0;
    std::vector<uint32_t> m_frame;
    std::vector<int16_t> m_audio;
    float m_hpIn = 0, m_hpOut = 0;
    struct State {
        uint8_t bank[4], rd[4], wr[4], force, roller, scroll, video, counter, fdcTo, beep, vblank, fdcWas, nmiHeld;
        uint8_t keys[16], typed[16];
        int32_t timer, pulse, line, frames, idle, waiting, typeAt;
        double cycles, sample, tone;
    } m_s {};
};
