// PocketPlug - Acorn Electron and the BT Merlin M2105
// SPDX-License-Identifier: GPL-2.0-or-later
//
// Written after MAME's acorn/electron.cpp, acorn/electron_ula.cpp and
// bus/electron/m2105.cpp (Wilbert Pol, Nigel Barnes; BSD-3-Clause):
//   6502 at 2 MHz (1 MHz while it touches RAM), 32 KB RAM, the ULA (eight screen
//   modes from 640 x 256 down, the 8-entry palette, a square-wave sound counter,
//   the paged ROM slots and its five interrupts), the 14 x 4 keyboard matrix.
// The M2105 (BT Merlin, an Electron in a business terminal case) adds 64 KB of
// expansion ROM in slots 0-3 / 12-15, 64 KB of battery-backed RAM paged through
// &FD00 (page register &FCF0), two 6522 VIAs, a 2681 DUART for the serial and
// modem lines and a TMS5220 speech chip. The serial lines, the modem and the
// printer go nowhere, and the speech chip is a stand-in that always reports
// ready (no speech).
//
// Keys: keyEvent(line * 4 + bit) for MAME's LINE.0-LINE.13; 56 = BREAK.
// Option 0 picks the M2105 ROM version: 0 = 3.50, 1 = 3.41, 2 = 2.07 (resets).

#pragma once
#include "../../core_api.h"
#include "../../common/m6502.h"
#include "../../common/via6522.h"
#include <string>
#include <vector>

class ElectronCore : public Core {
public:
    explicit ElectronCore(bool m2105);
    bool load(const std::vector<RomFile>& roms, std::string& error) override;
    void reset() override;
    void runFrame() override;
    const uint32_t* frameBuffer() const override { return m_frame.data(); }
    int frameWidth() const override { return 640; }
    int frameHeight() const override { return 256; }
    double refreshRate() const override { return 2000000.0 / (312.0 * 128.0); }
    int sampleRate() const override { return 44100; }
    size_t readAudio(int16_t* out, size_t maxSamples) override;
    void setInputs(uint32_t) override {}
    void keyEvent(int code, bool down) override;
    void setOption(int id, int value) override;
    void memory(std::vector<MemRegion>& out) override;
    bool saveState(std::vector<uint8_t>& out) override;
    bool loadState(const std::vector<uint8_t>& in) override;

    uint8_t read(uint16_t a);
    void write(uint16_t a, uint8_t d);

private:
    void ulaWrite(uint16_t a, uint8_t d);
    void updateIrq();
    void drawLine(int y);
    void endLine(int line);
    uint32_t pen(int i) const;
    void hardReset();
    uint8_t duartRead(int r);
    void duartWrite(int r, uint8_t d);
    void duartTick(int cycles2MHz);

    bool m_m2105;
    M6502 m_cpu;
    std::vector<uint8_t> m_mos;           // 32 KB: BASIC then the MOS
    std::vector<uint8_t> m_expRom[3];     // M2105 versions 3.50, 3.41, 2.07
    std::vector<uint32_t> m_frame;
    std::vector<int16_t> m_audio;
    Via6522 m_via[2];
    double m_sampleAcc = 0;
    int m_extra = 0;                      // extra cycles from 1 MHz accesses
    int m_viaHalf = 0;

    struct State {
        uint8_t ram[0x8000];
        uint8_t nvram[0x10000];
        uint8_t keys[14];
        uint8_t intStatus, intControl, rompage, dispMode, commsMode, soundOn, soundDiv, palette[8];
        uint16_t screenStart, screenAddr;
        uint8_t screenRa, ramPage, romsel, version;
        int32_t lineCycles, line;
        double soundPhase;
        // 2681 DUART: only its counter / timer and interrupt status do anything
        uint8_t duAcr, duImr, duIsr, duCtu, duCtl, duRunning;
        double duCount;      // counts down in X1 clocks (3.6864 MHz) / prescale
    } m_s;
};
