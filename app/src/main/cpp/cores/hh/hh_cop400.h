// PocketPlug - National Semiconductor COP400 handhelds (port of MAME's handheld/hh_cop400.cpp, hap)
// SPDX-License-Identifier: BSD-3-Clause
//
// bshipg: Milton Bradley Electronic Battleship 4750G (1982), a COP420. D0-D3
// select the key rows, read on L (8 bits) and IN (4 bits), active low; SI is
// the Load / Go switch; G0-G2 drive a 3-bit resistor DAC (G3 enables it); SO
// lights the explosion lamp.
//
// Input bits (the player at the console, option 1: 0 = P1, 1 = P2): 0-9
// numbers 1-10, 10-19 letters A-J, 20 fire, 21 clear last entry, 22 clear
// memory. Option 2: the Load / Go switch (1 = Go).
//
// ctstein: Castle Toy Einstein (1979), a COP421 (a COP420 without the IN
// pins). G0-G2 select the input rows, read on L4-L7 (active low); L0-L3 light
// the four lamps; SK is the speaker. Input bits: 4-7 red, blue, green, yellow
// (MAME's buttons 1-4), 8 start, 9 best score. Option 0: the game switch, 0-3.

//
// dimension: SCAT The Dimension (1983), a carpenter's feet-and-inches calculator
// on a COP404L with an external 2 KB EPROM. D0-D3 and G0-G3 pick the digit (low)
// and L lights its segments, L7 = segment A; IN reads the key rows of D0-D3 and
// G0-G1, active low. Input bits: row * 4 + column (0 0 . +/- =, 1 1 2 3 +,
// 2 4 5 6 -, 3 7 8 9 x, 4 pi root square divide, 5 FDM STO RCL CE/C). No sound.

#pragma once
#include "hh_base.h"
#include "../../common/cop420.h"

class HhCop400Core : public HhBase, private Cop420::Bus {
public:
    void memory(std::vector<MemRegion>& out) override { out.push_back({ "ram", m_cpu.st.ram, ramSize() }); }
    explicit HhCop400Core(const std::string& game);
    bool load(const std::vector<RomFile>& roms, std::string& error) override;
    void reset() override;
    void runFrame() override { runFrameCommon(); }
    bool saveState(std::vector<uint8_t>& out) override;
    bool loadState(const std::vector<uint8_t>& in) override;
    static bool known(const std::string& game) { return game == "bshipg" || game == "ctstein" || game == "dimension"; }

private:
    int runCpu(int n) override;
    uint64_t now() const override { return m_cycles; }
    uint16_t rows() const;
    uint8_t copReadL() override { return m_calc ? 0xff : m_stein ? steinRows() : uint8_t(rows() & 0xff); }
    uint8_t copReadIn() override { return m_calc ? calcRows() : uint8_t(rows() >> 8 & 0xf); }
    int copReadSi() override { return m_opt[2] ? 0 : 1; }
    void copWriteD(uint8_t d) override { if (m_calc) { m_digits = uint8_t((m_digits & 0xf0) | (d & 0xf)); calcOut(); } else if (!m_stein) m_inpMux = d; }
    void copWriteL(uint8_t l) override { if (m_calc) { m_segs = l; calcOut(); } else if (m_stein) m_disp.matrix(now(), 1, l & 0xf); }
    void copWriteSk(int s) override { if (m_stein) speaker(s); }
    uint8_t steinRows() const;
    uint8_t calcRows() const;
    void calcOut();
    size_t ramSize() const { return m_calc ? 128 : 64; }
    size_t cpuSize() const { return sizeof(m_cpu.st) - 128 + ramSize(); }
    void copWriteG(uint8_t g) override { if (m_calc) { m_digits = uint8_t((m_digits & 0xf) | (g & 0xf) << 4); calcOut(); } else if (m_stein) m_inpMux = g & 7; else speakerLevel((g & 8) ? (g & 7) / 7.0 : 0.0); }
    void copWriteSo(int s) override { if (!m_stein && !m_calc) m_disp.matrix(now(), 1, s ? 1 : 0); }

    const bool m_stein, m_calc;
    std::vector<uint8_t> m_rom;
    Cop420 m_cpu;
    uint8_t m_inpMux = 0;
    uint8_t m_digits = 0, m_segs = 0;     // The Dimension's display: digits (low = on) and segments
    uint64_t m_cycles = 0;
};
