// PocketPlug - Matsushita MN1400 handhelds (port of MAME's handheld/hh_mn1400.cpp, hap)
// SPDX-License-Identifier: BSD-3-Clause
//
// compperf: Lakeside Computer Perfection (1979), a 28-pin MN1400: 10 lamps, 2-bit sound.
// E0, D0-D3 and C5-C9 each drive a lamp (low = lit) and a button read on SNS0; SET is SNS1.
//
// Input bits: 0-8 buttons 1-9, 9 button 0, 10 SCORE, 11 SET.
// Options: 0 game (0-3 = 1-4), 1 mode (0 T, 1 N, 2 R), 2 skill (0-2 = 1-3).

#pragma once
#include "hh_base.h"
#include "../../common/mn1400.h"

class HhMn1400Core : public HhBase, private MN1400::Io {
public:
    void memory(std::vector<MemRegion>& out) override { out.push_back({ "ram", m_cpu.s.ram, sizeof(m_cpu.s.ram) }); }
    HhMn1400Core() : m_cpu(this, true), m_out(0) { m_opt[1] = 1; }
    bool load(const std::vector<RomFile>& roms, std::string& error) override;
    void reset() override;
    void runFrame() override { runFrameCommon(); }
    bool saveState(std::vector<uint8_t>& out) override;
    bool loadState(const std::vector<uint8_t>& in) override;
    static bool known(const std::string& game) { return game == "compperf"; }

private:
    int runCpu(int n) override { return m_cpu.run(n); }
    uint64_t now() const override { return m_cpu.s.total; }
    uint8_t readA() override { return uint8_t((m_opt[0] >= 3 ? 0 : 1 << m_opt[0]) | in(10) << 3); }
    uint8_t readB() override { return uint8_t((m_opt[1] == 0 ? 1 : m_opt[1] == 2 ? 2 : 0) | (m_opt[2] == 1 ? 8 : m_opt[2] == 2 ? 4 : 0)); }
    uint8_t readSns() override { return uint8_t(((m_in & m_out & 0x3ff) ? 1 : 0) | in(11) << 1); }
    void lamps(uint16_t mask, uint16_t v) { m_out = uint16_t((m_out & ~mask) | (v & mask)); m_disp.matrix(now(), 1, ~m_out & 0x3ff); }
    void writeC(uint16_t c) override { lamps(0x3e0, c); }
    void writeD(uint8_t d) override { lamps(0x1e, uint16_t(d << 1)); }
    void writeE(uint8_t e) override { lamps(1, e); int l = e >> 2 & 3; speakerLevel(l == 1 ? 1.0 : l == 2 ? 0.0 : 0.5); }

    MN1400 m_cpu;
    uint16_t m_out;
};
