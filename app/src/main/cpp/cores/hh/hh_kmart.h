// PocketPlug - Kmart's two 1979 LED sports handhelds (ports of MAME's handheld/hh_pps41.cpp and hh_pic16.cpp, hap)
// SPDX-License-Identifier: BSD-3-Clause
//
// dunksunk: Dunk 'n Sunk, a Rockwell MM76EL. D0 is the speaker, D1-D5 pick the lamp rows and
// D6-D9 the digits, R (low) lights the lamps; the keys sit on the parallel input, the game
// and difficulty switches on it and the two interrupt pins.
// drdunk: Dr. Dunk, a GI PIC1655A. B0-B3 pick the lamp rows, B4 / B5 the digits, B0-B4 the keys
// read on A3, C0-C6 (low) light the lamps, C7 is the speaker; B0 also clocks the counter.
// flash: Ideal's Flash, a GI PIC1655A too. B0-B3 (low) are lamps, B4 / B5 (low) pick the half of the ring and the
// digit, C1-C7 (low) the digit's segments and, with C0 low, the keys; B7 is the speaker and B6 (low) charges its volume,
// which then dies away like a bell. Its keys are bits 0-7, clockwise from the top.
//
// The frame is the lamp matrix: rows of 7 (9 rows and 6 rows); white = your own player, brighter.
// Input bits: 0-3 up, down, left, right, 4 shoot / fire. Options: 0 difficulty (dunksunk 0-2,
// drdunk 0-1), 1 dunksunk's game switch (0 = basketball, 1 = submarine).

#pragma once
#include "hh_base.h"
#include "../../common/mm76.h"
#include "../../common/pic1655.h"
#include "../../common/tms1k.h"

class HhMm76Core : public HhBase, private Mm76::Bus {
public:
    HhMm76Core() : m_rom(0x400, 0), m_cpu(this, m_rom.data()) {}
    static bool known(const std::string& game) { return game == "dunksunk"; }
    void memory(std::vector<MemRegion>& out) override { out.push_back({ "ram", m_cpu.st.ram, sizeof(m_cpu.st.ram) }); out.push_back({ "switch", m_sw, sizeof(m_sw) }); }
    bool load(const std::vector<RomFile>& roms, std::string& error) override;
    void reset() override;
    void runFrame() override { runFrameCommon(); }
    bool saveState(std::vector<uint8_t>& out) override;
    bool loadState(const std::vector<uint8_t>& in) override;

private:
    int runCpu(int n) override { int d = 0; while (d < n) { int c = m_cpu.step(); d += c; m_cycles += uint64_t(c); } return d; }
    uint64_t now() const override { return m_cycles; }
    void inputsChanged() override;
    uint8_t mmReadP() override;
    void mmWriteD(uint16_t d) override { speaker(d & 1); m_d = d; show(); }
    void mmWriteR(uint8_t r) override { m_r = r; show(); }
    uint8_t mmPla(uint8_t a) override { return uint8_t(m_pla.read(a)); }
    void show() { m_disp.matrix(now(), m_d >> 1, uint8_t(~m_r) & 0x7f); }

    std::vector<uint8_t> m_rom;
    Mm76 m_cpu;
    Pla m_pla;
    uint16_t m_d = 0;
    uint8_t m_r = 0;
    uint8_t m_sw[2] = {};          // the switches as the achievements see them: difficulty, game
    uint64_t m_cycles = 0;
};

class HhPic1655Core : public HhBase, private Pic1655::Bus {
public:
    explicit HhPic1655Core(const std::string& game = "drdunk") : m_flash(game == "flash"), m_rom(0x200, 0), m_cpu(this, m_rom.data()) {}
    static bool known(const std::string& game) { return game == "drdunk" || game == "flash"; }
    void memory(std::vector<MemRegion>& out) override { out.push_back({ "ram", m_cpu.st.ram, sizeof(m_cpu.st.ram) }); out.push_back({ "switch", m_sw, sizeof(m_sw) }); }
    bool load(const std::vector<RomFile>& roms, std::string& error) override;
    void reset() override { m_b = m_c = 0; m_cpu.reset(); }
    void runFrame() override { runFrameCommon(); }
    bool saveState(std::vector<uint8_t>& out) override;
    bool loadState(const std::vector<uint8_t>& in) override;

private:
    int runCpu(int n) override;
    uint64_t now() const override { return m_cycles; }
    void inputsChanged() override { m_sw[0] = uint8_t(m_opt[0]); }
    uint8_t picReadA() override;
    uint8_t picReadC() override { return m_flash && (m_c & 1) ? uint8_t(~(m_in & 0xfe)) : 0xff; }       // m_c is what C pulls low
    void picWriteB(uint8_t v) override;
    void picWriteC(uint8_t v) override { if (!m_flash) speaker(v >> 7 & 1); m_c = uint8_t(~v); show(); }
    void show()
    {
        if (m_flash) m_disp.matrix(now(), ~m_b >> 4 & 3, uint32_t(m_c >> 1 & 0x7f) | uint32_t(~m_b & 15) << 7);
        else m_disp.matrix(now(), m_b & 0x3f, m_c & 0x7f);
    }

    const bool m_flash;
    double m_ring = 0;             // Flash: the speaker's charge

    std::vector<uint16_t> m_rom;
    Pic1655 m_cpu;
    uint8_t m_b = 0, m_c = 0;
    uint8_t m_sw[1] = {};          // the skill switch as the achievements see it
    uint64_t m_cycles = 0;
};
