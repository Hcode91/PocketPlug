// PocketPlug - Compucolor II (1977)
// SPDX-License-Identifier: BSD-3-Clause
//
// Written after MAME's isc/compucolor.cpp, bus/compucolor/*.cpp, formats/ccvf_dsk.cpp (Curt Coder; BSD-3-Clause):
//   8080 at 2 MHz, 32 KB of RAM and 4 KB of picture memory, 64 x 32 characters in eight colours, a TMS5501 whose serial
//   port is the disk drive's, and two things that were sold for it: SoundWare and the board with four joysticks and an
//   AY-3-8910.
//
// Media 0, 1 = disks CD0 and CD1 (.ccvf; empty path = a new one).
// Option 1: start again and press AUTO, which runs a disk's menu; 5: 1 = the ROM of 1977 (v6.78) if it's there.
// mediaActivity: bits 0, 1 the drives' lights. Keys: line * 8 + bit as in MAME; 128-135 the line with SHIFT (133) and
//   CONTROL (132). Inputs: up, down, left, right, fire in bits 0-4, the second joystick's in 8-12; setAnalog 0 and 1.
#pragma once
#include "../../common/ay8910.h"
#include "../../common/i8080.h"
#include "../../common/tms5501.h"
#include "../../core_api.h"

class CompucolorCore : public Core {
public:
    CompucolorCore();
    bool load(const std::vector<RomFile>& roms, std::string& error) override;
    void reset() override;
    void runFrame() override;
    const uint32_t* frameBuffer() const override { return m_frame.data(); }
    int frameWidth() const override { return W; }
    int frameHeight() const override { return H; }
    double refreshRate() const override { return CLOCK / 124 / LINES; }
    int sampleRate() const override { return 44100; }
    size_t readAudio(int16_t* out, size_t maxSamples) override;
    void setInputs(uint32_t in) override { m_in = in; }
    void setAnalog(int stick, float x, float y) override { if (stick == 0 || stick == 1) { m_stick[stick * 2] = x; m_stick[stick * 2 + 1] = y; } }
    void keyEvent(int code, bool down) override;
    void setOption(int id, int value) override;
    bool mediaInsert(int drive, const std::string& path, std::string& error) override;
    bool mediaSave(int drive, const std::string& path) override;
    void mediaEject(int drive) override { if (drive == 0 || drive == 1) m_disk[drive] = Disk(); }
    int mediaActivity() override;
    void memory(std::vector<MemRegion>& out) override { out.push_back({ "ram", m_s.ram, sizeof(m_s.ram) }); }
    bool saveState(std::vector<uint8_t>& out) override;
    bool loadState(const std::vector<uint8_t>& in) override;

    uint8_t read(uint16_t a) const;
    void write(uint16_t a, uint8_t d);
    uint8_t in(uint8_t p);
    void out(uint8_t p, uint8_t d);

private:
    static constexpr int W = 384, H = 256, LINES = 268, CELL = 26, TRACK = 15360, TRACKS = 41;
    static constexpr double CLOCK = 17971200.0 / 9;
    struct Disk { std::vector<uint8_t> level; bool dirty = false; };
    void select(uint8_t xo);
    void cell();
    void sendNext();
    void draw();
    void audioTo(int64_t t);

    bool m_old = false;
    uint32_t m_in = 0;
    float m_stick[4] {};
    I8080 m_cpu;
    Tms5501 m_tms;
    Ay8910 m_ay;
    std::vector<uint8_t> m_rom[2];
    uint8_t m_font[0x800] {}, m_prom[0x20] {};
    std::vector<uint32_t> m_frame;
    std::vector<int16_t> m_audio;
    float m_hpIn = 0, m_hpOut = 0;
    Disk m_disk[2];
    struct State {
        uint8_t ram[0x8000], video[0x1000], keys[17], crt[16];
        uint8_t xo, start, adc, auto_, typed;
        uint8_t phase[2], step[2];
        // the serial line, a bit for each of the disk's cells
        uint8_t rxd, rxState, rxBits, rxShift, last, sending, txShift, txWait, txd;
        int32_t run, light, pos, cellLeft, slow, cycles, blink, boot;
        int64_t now, audioAt;
        double acc, sum; int32_t n;
    } m_s {};
};
