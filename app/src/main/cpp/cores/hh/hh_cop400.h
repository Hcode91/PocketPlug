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

#pragma once
#include "hh_base.h"
#include "../../common/cop420.h"

class HhCop400Core : public HhBase, private Cop420::Bus {
public:
    void memory(std::vector<MemRegion>& out) override { out.push_back({ "ram", m_cpu.st.ram, sizeof(m_cpu.st.ram) }); }
    explicit HhCop400Core(const std::string& game);
    bool load(const std::vector<RomFile>& roms, std::string& error) override;
    void reset() override;
    void runFrame() override { runFrameCommon(); }
    bool saveState(std::vector<uint8_t>& out) override;
    bool loadState(const std::vector<uint8_t>& in) override;
    static bool known(const std::string& game) { return game == "bshipg"; }

private:
    int runCpu(int n) override;
    uint64_t now() const override { return m_cycles; }
    uint16_t rows() const;
    uint8_t copReadL() override { return uint8_t(rows() & 0xff); }
    uint8_t copReadIn() override { return uint8_t(rows() >> 8 & 0xf); }
    int copReadSi() override { return m_opt[2] ? 0 : 1; }
    void copWriteD(uint8_t d) override { m_inpMux = d; }
    void copWriteG(uint8_t g) override { speakerLevel((g & 8) ? (g & 7) / 7.0 : 0.0); }
    void copWriteSo(int s) override { m_disp.matrix(now(), 1, s ? 1 : 0); }

    std::vector<uint8_t> m_rom;
    Cop420 m_cpu;
    uint8_t m_inpMux = 0;
    uint64_t m_cycles = 0;
};
