// PocketPlug - Mitsubishi M58846 (MELPS 4) microcontroller
// SPDX-License-Identifier: BSD-3-Clause
//
// Port of MAME's devices/cpu/melps4 (hap; BSD-3-Clause): melps4.cpp, melps4op.cpp and the
// M58846 configuration (2K x 9 ROM, 128 x 4 RAM, 12 D pins, subroutine page 2, interrupt
// page 1, timer 1 counting to 127 every machine cycle and timer 2 with reload and the T
// output). The opcode bodies are MAME's. One step() = one instruction, returning the
// machine cycles it took (an interrupt adds one); the timers tick once per cycle.

#pragma once
#include <cstdint>
#include <cstring>

class M58846 {
public:
    enum { PORT_S = 0, PORT_F, PORT_G, PORT_U };
    struct Io {
        virtual ~Io() = default;
        virtual uint16_t readK() { return 0; }
        virtual uint16_t readD() { return 0; }
        virtual uint8_t readS() { return 0; }
        virtual uint8_t readF() { return 0; }
        virtual void writeD(uint16_t) {}
        virtual void writePort(int, uint8_t) {}   // S (8 bits), F, G (4 bits), U (1 bit)
        virtual void writeT(int) {}
    };

    M58846(Io* io, const uint8_t* rom) : m_io(io), m_rom(rom) { std::memset(&s, 0, sizeof(s)); s.c = 7; s.intp = 1; }
    void reset();
    int step();
    void setInt(int state);      // the INT pin

    struct State {
        uint16_t pc, prevPc, stack[3], op, prevOp;
        uint8_t bitmask;
        uint16_t portD;
        uint8_t portS, portF, portT;
        uint8_t sm, sms, baFlag, spParam, cps, skip, inte, intp, irqflag[3];
        uint8_t intState, prohibitIrq, possibleIrq;
        uint8_t tmrCount[2], tmrReload, tmrIrqEnabled[2];
        uint8_t a, b, e, y, y2, x, x2, z, z2, cy, cy2, h, l, c, v, w;
        uint8_t ram[128];
    } s;

private:
    Io* m_io;
    const uint8_t* m_rom;
    int m_cycles = 0;

    uint8_t ramR() const { return s.ram[(s.z << 6 | s.x << 4 | s.y) & 0x7f] & 0xf; }
    void ramW(uint8_t d) { s.ram[(s.z << 6 | s.x << 4 | s.y) & 0x7f] = d & 0xf; }
    void popPc();
    void pushPc();
    uint8_t readGenPort(int port);
    void writeGenPort(int port, uint8_t data);
    int readDPin(int bit);
    void writeDPin(int bit, int state);    // bit 16 clears the port
    void writeV(uint8_t d) { s.tmrIrqEnabled[0] = d & 1; s.possibleIrq = 1; s.v = d; }
    void doInterrupt(int which);
    void checkInterrupt();
    void timerTick();
    void execute();

    void opLcps();
    void opXam();
    void opDey();
    void opB();
    void opRt();
    void opAmc();
};
