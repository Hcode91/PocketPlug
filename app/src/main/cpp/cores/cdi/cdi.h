// PocketPlug - Philips CD-i (1991), a "Mono-I" player such as the CDI 220 and the Magnavox CDI 200
// SPDX-License-Identifier: BSD-3-Clause
//
// Written after MAME's philips/cdi.cpp, machine/scc68070.cpp, philips/cdislavehle.cpp (Ryan Holtz; BSD-3-Clause):
//   Philips SCC68070 at 15 MHz with its interrupts, timer and DMA; MCD212 (mcd212.h), 1 MB in two planes; the CDIC that reads the disc and
//   plays its ADPCM sound (cdic.h); the SLAVE microcontroller for the pointer and the volume, done by what it answers; MK48T08 clock and memory.
// Without the Digital Video Cartridge, and without the serial port.
//
// load: the ROM and the disc, if there is one. Media 8: the folder for the player's memory (before load, too). Media 0: a disc (.cue .chd .bin .iso), path empty = none; starts again.
// Inputs: bits 0-3 up, down, left, right; 4, 5 = button 1, 2; 6 = both. setAnalog(9, dx, dy): the pointer moved by so many of its 768 x 560 points.
// setAnalog(0, x, y): the stick, -1 .. 1.
// Option 1: 1 = a 60 Hz player (NTSC), from the next start. Option 2: how fast the pad moves the pointer, 1-9 (4).
// Option 3: 0 = the player's own screen waits for you; 1 = a disc starts by itself.
// mediaActivity: the picture's width | height << 11 | 1 << 29 while the disc is read.
#pragma once
#include "../../core_api.h"
#include "cdic.h"
#include "mcd212.h"
#include <memory>

class CdiCore : public Core {
public:
    CdiCore();
    ~CdiCore() override;
    bool load(const std::vector<RomFile>& roms, std::string& error) override;
    bool wantsRomPaths() const override { return true; }
    void reset() override;
    void runFrame() override;
    const uint32_t* frameBuffer() const override { return m_shown.data(); }
    int frameWidth() const override { return Mcd212::WIDTH; }
    int frameHeight() const override { return 560; }          // 480 of them at 60 Hz: see mediaActivity
    double refreshRate() const override { return m_ntsc ? 59.94 : 50.0; }
    int sampleRate() const override { return 44100; }
    int audioChannels() const override { return 2; }
    size_t readAudio(int16_t* out, size_t maxSamples) override;
    void setInputs(uint32_t in) override { m_in = in; }
    void setAnalog(int stick, float x, float y) override;
    void setOption(int id, int value) override;
    bool mediaInsert(int drive, const std::string& path, std::string& error) override;
    bool mediaSave(int drive, const std::string& path) override;
    int mediaActivity() override { return Mcd212::WIDTH | m_rows << 11 | (m_busy ? 1 << 29 : 0); }
    void setWallClock(int64_t localSeconds) override;
    void memory(std::vector<MemRegion>& out) override;
    bool saveState(std::vector<uint8_t>& out) override;
    bool loadState(const std::vector<uint8_t>& in) override;

    uint16_t read16(uint32_t a, uint16_t mask);
    void write16(uint32_t a, uint16_t d, uint16_t mask);
    int intAck(int level);

private:
    void bind();
    int64_t now() const;
    uint16_t scc_r(uint32_t a, uint16_t mask);
    void scc_w(uint32_t a, uint16_t d, uint16_t mask);
    void updateIpl();
    void setTimer0();
    uint8_t clockByte(int reg) const;
    uint16_t slave_r(int ch);
    void slave_w(int ch, uint8_t d);
    void answer(double seconds, int ch, std::initializer_list<uint8_t> bytes, uint8_t cmd);
    void pollPointer();
    void wait(int planeNo);
    void play(const int16_t* l, const int16_t* r, int n, double rate);
    void run();
    void mixFrame();
    double clock() const { return m_ntsc ? 15104900.0 : 15000000.0; }
    void saveMemory();

    Mcd212 m_vid;
    Cdic m_cdic;
    CdiDisc m_disc;
    std::vector<uint8_t> m_rom;
    std::vector<uint16_t> m_mem;                    // plane A, plane B, and the cartridge's two blocks of RAM
    std::vector<uint32_t> m_out, m_shown;
    std::string m_dir;
    uint32_t m_in = 0;
    bool m_ntsc = false, m_ntscNext = false, m_restart = false, m_busy = false, m_loaded = false, m_auto = true;
    int m_rows = 560, m_speed = 4, m_busyFor = 0;
    int64_t m_wall = 0;
    float m_dx = 0, m_dy = 0, m_sx = 0, m_sy = 0, m_ramp = 0;
    uint8_t m_nv[0x2000] {}, m_nvSaved[0x2000] {};

    struct Queue { std::vector<int16_t> s; double pos = 0, rate = 37800; } m_q;
    std::vector<int16_t> m_audio;

    struct Channel { uint8_t buf[4], index, count, cmd; };
    struct State {
        int64_t now = 0;                            // processor cycles
        int64_t lineAt = 0; double lineFrac = 0;    // where the present line began
        int line = 0; bool half = false;
        int64_t sectorAt = 0; int64_t timerAt = INT64_MAX, slaveAt = INT64_MAX;
        uint8_t ipl = 0, in2 = 0, in4 = 0, int1 = 0, lir = 0, picr1 = 0, picr2 = 0;
        bool timerInt = false, rxInt = false, txInt = false, i2cInt = false;
        uint8_t i2c[5] = { 0, 0, 0x10, 0, 0 };      // data, address, status, control, clock
        uint8_t umr = 0, usr = 0x0c, ucsr = 0, ucr = 0, uth = 0;
        uint8_t tsr = 0, tcr = 0; uint16_t reload = 0, t0 = 0, t1 = 0, t2 = 0;
        struct { uint8_t csr = 0, cer = 0, dcr = 0, ocr = 0, scr = 0, ccr = 0; uint16_t mtc = 0; uint32_t mac = 0, dac = 0; } dma[2];
        uint8_t mmu[0x80] = {};
        Channel ch[4] = {};
        uint8_t inBuf[17] = {}, inIndex = 0, inCount = 0;
        int mx = 0, my = 0; uint8_t btn = 0;
        bool mute = false;
        uint8_t nvCtl = 0;
        uint8_t begun = 0;                          // counts up once the player's own screen is there
    } m_s;
};
