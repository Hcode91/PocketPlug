// PocketPlug - MOS Technology KIM-1 (1976)
// SPDX-License-Identifier: BSD-3-Clause
//
// Written after MAME's commodore/kim1.cpp, machine/mos6530.cpp and formats/kim1_cas.cpp (Juergen Buchmueller, Wilbert Pol, Dirk Best
// and others; read for how the board is wired): a 6502 at 1 MHz, 1 KB of memory, two 6530s with its program, memory, lines and
// timers; six red digits and 23 keys; tapes. Option 11 adds the 4 KB of memory the board has address lines for. A loudspeaker on
// the line the handbook's music programs use. No teleprinter.
//
// Media 0 = a program: a tape (.wav .kim) read by the machine's own program, all its parts one after another, or paper tape (.ptp
// .pap .hex .txt, MOS or Intel); then its address is shown, GO starts it. 1 = the tape it saves to (.wav). Options: common/homecore.h.
// The frame is a status block for the skin: [0 - 47] brightness, digit * 8 + segment.
// Inputs: 0 - 15 = 0 - F, 16 AD, 17 DA, 18 +, 19 GO, 20 PC, 21 ST, 22 RS, 23 the SST switch.
#pragma once
#include "../../common/homecore.h"
#include "../../common/m6502.h"

class Kim1Core : public HomeCore {
public:
    Kim1Core();
    bool load(const std::vector<RomFile>& roms, std::string& error) override;
    void reset() override;
    const uint32_t* frameBuffer() const override { return m_out; }
    int frameWidth() const override { return 32; }
    int frameHeight() const override { return 16; }
    double refreshRate() const override { return 60; }
    void setInputs(uint32_t in) override;
    void setOption(int id, int value) override { if (id == 11) m_more = value != 0; else HomeCore::setOption(id, value); }
    bool mediaInsert(int drive, const std::string& path, std::string& error) override;
    void memory(std::vector<MemRegion>& out) override { out.push_back({ "ram", m_s.ram, sizeof(m_s.ram) }); }
    bool saveState(std::vector<uint8_t>& out) override { m_s.cpu = { m_cpu.pc, m_cpu.a, m_cpu.x, m_cpu.y, m_cpu.s, m_cpu.p, uint8_t(m_cpu.m_irqLine), uint8_t(m_cpu.m_nmiPending) }; return HomeCore::saveState(out); }

    uint8_t read(uint16_t a);
    void write(uint16_t a, uint8_t d);

protected:
    void blocks(Blocks& b) override { b.push_back({ &m_s, sizeof(m_s) }); }
    void loaded() override { const auto& c = m_s.cpu; m_cpu.pc = c.pc; m_cpu.a = c.a; m_cpu.x = c.x; m_cpu.y = c.y; m_cpu.s = c.s; m_cpu.p = c.p; m_cpu.m_irqLine = c.irq; m_cpu.m_nmiPending = c.nmi; }
    void frame() override;
    void start() override;
    bool press(char, uint8_t*) override { return false; }

private:
    struct Io { uint8_t a, da, b, db, timer, irq, flag; int32_t left; uint32_t per; };
    bool paper(const std::vector<uint8_t>& d, std::vector<uint8_t>* ram, int& at) const;
    void tick(Io& t, int n);
    uint8_t ioRead(int chip, int r);
    void ioWrite(int chip, int r, uint8_t d);
    uint8_t pins(int chip, bool b);
    void show(uint16_t a) { m_s.ram[0xfa] = uint8_t(a); m_s.ram[0xfb] = uint8_t(a >> 8); }

    M6502 m_cpu;
    uint8_t m_rom[0x800] {};
    uint32_t m_out[32 * 16] {};
    uint32_t m_lit[48] {};
    bool m_more = false;
    std::vector<uint8_t> m_paper;
    struct State {
        uint64_t now, late;
        uint8_t ram[0x1400], small[0x80];
        Io io[2];
        uint8_t high, step, want; int32_t from;     // want: 1 a tape is to be read, 2 it's being read
        float glow[48];
        struct { uint16_t pc; uint8_t a, x, y, s, p, irq, nmi; } cpu;
    } m_s {};
};
