// PocketPlug - Mitsubishi MELPS 4 handhelds (port of MAME's handheld/hh_melps4.cpp, hap)
// SPDX-License-Identifier: BSD-3-Clause
//
// cfrogger: Coleco Frogger (1981), an M58846-701P on a cyan / red / green VFD (12 x 16 matrix):
// D0-D11 the grid, S0-S7 / F0-F3 / G0-G3 the plates; F0-F1 also select the two joystick rows
// read on K0-K1, K3 is the difficulty switch (option 0) and T drives the speaker. The START
// button is wired to the MCU's reset pin: the game restarts while it is held.
//
// Input bits: 0 up, 1 down, 2 left, 3 right, 4 START (reset).

#pragma once
#include "hh_base.h"
#include "../../common/m58846.h"

class HhMelps4Core : public HhBase, private M58846::Io {
public:
    void memory(std::vector<MemRegion>& out) override { out.push_back({ "ram", m_cpu.s.ram, sizeof(m_cpu.s.ram) }); }
    explicit HhMelps4Core(const std::string& game);
    bool load(const std::vector<RomFile>& roms, std::string& error) override;
    void reset() override;
    void runFrame() override { runFrameCommon(); }
    bool saveState(std::vector<uint8_t>& out) override;
    bool loadState(const std::vector<uint8_t>& in) override;
    static bool known(const std::string& game) { return game == "cfrogger"; }

private:
    int runCpu(int n) override;
    uint64_t now() const override { return m_s.cycles; }
    void inputsChanged() override;

    uint16_t readK() override;
    void writeD(uint16_t d) override { m_s.grid = d; m_disp.matrix(now(), m_s.grid, m_s.plate); }
    void writePort(int port, uint8_t data) override;
    void writeT(int t) override { speaker(t); }

    std::vector<uint8_t> m_rom;
    M58846 m_cpu;
    struct State {
        uint64_t cycles;
        uint32_t grid, plate;
        uint8_t inpMux, resetHeld;
    } m_s;
};
