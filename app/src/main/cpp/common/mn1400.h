// PocketPlug - Matsushita (Panasonic) MN1400 4-bit MCU
// SPDX-License-Identifier: BSD-3-Clause
//
// Port of MAME's cpu/mn1400 (hap): 1 KB ROM, 64 nibbles of RAM, two stack levels, 3 clocks per cycle.
// The counter's input pin isn't emulated, as in MAME.

#pragma once
#include "tms1k.h"      // Pla
#include <cstdint>

class MN1400 {
public:
    struct Io {
        virtual ~Io() {}
        virtual uint8_t readA() { return 0; }
        virtual uint8_t readB() { return 0; }
        virtual uint8_t readSns() { return 0; }
        virtual void writeC(uint16_t c) { (void)c; }
        virtual void writeD(uint8_t d) { (void)d; }
        virtual void writeE(uint8_t e) { (void)e; }
    };
    // the 28-pin package: CO5-CO9 and four scrambled D pins only
    MN1400(Io* io, bool pins28) : m_io(io), m_28(pins28) { s = State(); }
    bool setRom(const std::vector<uint8_t>& rom, const std::string& outputPla);
    void reset();
    int run(int cycles);

    struct State {
        uint16_t pc, stack[2], c;
        uint8_t sp, a, x, y, status, counter, ec;
        uint8_t ram[64];
        uint64_t total;
    } s;

private:
    enum { FZ = 1, FC = 2, FP = 4 };
    int step();
    void setZ(uint8_t v) { s.status = uint8_t((s.status & ~FZ) | ((v & 0xf) ? 0 : FZ)); }
    void setCZ(uint8_t v) { setZ(v); s.status = uint8_t((s.status & ~FC) | ((v & 0x10) ? FC : 0)); }
    void outC(uint16_t v) { s.c = v & (m_28 ? 0x3e0 : 0xfff); m_io->writeC(s.c); }
    void outD(uint8_t index);
    Io* m_io;
    bool m_28;
    uint8_t m_rom[0x400] = {};
    Pla m_opla;
};
