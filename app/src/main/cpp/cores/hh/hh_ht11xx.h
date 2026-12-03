// PocketPlug - Holtek HT11xx LCD handhelds (port of MAME's handheld/hh_ht11xx.cpp, David Haywood)
// SPDX-License-Identifier: BSD-3-Clause
//
// brke23p2: E-Star Brick Game 96-in-1 (E-23 Plus Mark II), an HT1190 with a
// 10 x 20 dot LCD plus custom segments. The SVG's elements are named
// com.seg (8 COMs x 40 SEGs), lit straight from the chip's display RAM.
//
// Inputs (HhBase bits): 0 = Rotate / Direction (also bit 4), 1 = Down / Mode,
// 2 = Left / Level, 3 = Right / Speed, 5 = Start / Pause, 6 = Mute,
// 7 = On / Off (wakes the chip from HALT).

#pragma once
#include "hh_base.h"
#include "../../common/ht1130.h"

class HhHt11xxCore : public HhBase, private Ht1130::Bus {
public:
    void memory(std::vector<MemRegion>& out) override { out.push_back({ "ram", m_cpu.m_ram, sizeof(m_cpu.m_ram) }); }
    explicit HhHt11xxCore(const std::string& game);
    bool load(const std::vector<RomFile>& roms, std::string& error) override;
    void reset() override;
    void runFrame() override;
    bool saveState(std::vector<uint8_t>& out) override;
    bool loadState(const std::vector<uint8_t>& in) override;
    static bool known(const std::string& game) { return game == "brke23p2"; }

private:
    int runCpu(int n) override;
    uint64_t now() const override { return m_cycles; }
    void inputsChanged() override;
    uint8_t htPort(int which) override;
    void htTone(int level) override { speaker(level); }

    std::string m_game;
    Ht1130 m_cpu;
    std::vector<uint8_t> m_rom, m_melody;
    uint64_t m_cycles = 0;
    std::vector<int16_t> m_segKey;       // com * 40 + seg -> svg key
};
