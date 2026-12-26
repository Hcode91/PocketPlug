// PocketPlug - Rockwell MM76E / MM76EL microcontroller (PPS-4/1 family)
// SPDX-License-Identifier: BSD-3-Clause
//
// Port of MAME's cpu/pps41/pps41base.cpp, mm76.cpp and mm76op.cpp (hap).
// 1 KB of ROM, 48 nibbles of RAM, one level of subroutines; the program counter's low
// six bits are an LFSR. One step is one opcode byte (four internal clocks).

#pragma once
#include <cstdint>
#include <cstring>

class Mm76 {
public:
    struct Bus {
        virtual ~Bus() = default;
        virtual uint8_t mmReadP() = 0;
        virtual void mmWriteD(uint16_t d) = 0;
        virtual void mmWriteR(uint8_t r) = 0;
        virtual uint8_t mmPla(uint8_t a) = 0;     // the output PLA: 5 inputs, 8 outputs
    };
    struct State {
        uint8_t ram[48];
        uint16_t pc, prevPc, stack;
        uint8_t op, prevOp, prev2Op, prev3Op;
        uint8_t a, b, prevB, prev2B, ramAddr, ramDelay;
        uint8_t c, prevC, cIn, cDelay, skip, s, sclock;
        uint16_t d;
        uint8_t r;
        uint8_t intLine[2], intFf[2];
    } st;

    Mm76(Bus* bus, const uint8_t* rom) : m_bus(bus), m_rom(rom) {
        std::memset(&st, 0, sizeof(st));
        std::memset(st.ram, 0xf, sizeof(st.ram));
        st.intLine[0] = st.intLine[1] = 1;
    }
    void reset() {
        st.op = st.prevOp = st.prev2Op = 0;
        st.pc = 0x3ff >> 1 & ~0x3f;
        st.skip = 0;
        m_bus->mmWriteR(st.r = 0xff);
        m_bus->mmWriteD(st.d = 0);
        st.s = 0; st.sclock = 0;
    }
    void setInt(int line, int state) {
        state = state ? 1 : 0;
        if (line == 0) { if (state && !st.intLine[0]) st.intFf[0] = 0; }
        else if (!state && st.intLine[1]) st.intFf[1] = 0;
        st.intLine[line] = uint8_t(state);
    }
    // one opcode byte; returns the cycles taken (transfers take two)
    int step() {
        m_cyc = 0;
        st.prev3Op = st.prev2Op; st.prev2Op = st.prevOp; st.prevOp = st.op; st.prevPc = st.pc;
        st.prev2B = st.prevB; st.prevB = st.b; st.prevC = st.c;
        st.op = m_rom[st.pc & 0x3ff];
        int feed = ((st.pc & 0x3e) == 0) ? 1 : 0;
        feed ^= (st.pc >> 1 ^ st.pc) & 1;
        st.pc = uint16_t((st.pc & ~0x3f) | (st.pc >> 1 & 0x1f) | (feed << 5));
        cycle();
        if (st.skip) { st.skip = isTr(st.op); st.op = 0; }     // still skips through a prefix
        else execute();
        st.ramAddr = st.b;
        if (st.ramDelay) { st.ramAddr = uint8_t((st.ramAddr & ~0xf) | (st.prevB & 0xf)); st.ramDelay = 0; }
        st.cIn = st.cDelay ? st.prevC : st.c;
        st.cDelay = 0;
        return m_cyc;
    }

private:
    static bool isTr(uint8_t o) { return (o & 0xf0) == 0x30; }
    static bool isEob(uint8_t o) { return (o & 0xfc) == 0x1c; }
    static bool isLb(uint8_t o) { return (o & 0xf0) == 0x20; }
    void cycle() {
        m_cyc++;
        if (st.sclock) {        // the serial shift register's own clock (the data input idles high)
            st.sclock--;
            if ((~st.sclock & 1) && st.sclock < 8) st.s = uint8_t((st.s << 1 | 1) & 0xf);
        }
    }
    uint8_t rd() const { uint8_t a = st.ramAddr & 0x3f; return a < 0x30 ? st.ram[a] & 0xf : 0xf; }
    void wr(uint8_t v) { uint8_t a = st.ramAddr & 0x3f; if (a < 0x30) st.ram[a] = v & 0xf; }
    // set / reset / test a memory bit, or a discrete pin when the upper part of B is (or just was) 3
    void bits(int what) {
        const bool now3 = (st.prevB & 0x30) == 0x30, was3 = (st.prev2B & 0x30) == 0x30;
        const int bit = 1 << (st.op & 3);
        if (!was3 && now3) return;                  // not a valid access
        if (was3 || now3) {
            int bl = st.ramAddr & 0xf;
            if (bl <= 10) {
                if (what == 0) { st.d = uint16_t((st.d | 1 << bl) & 0x3ff); m_bus->mmWriteD(st.d); }
                else if (what == 1) { st.d = uint16_t(st.d & ~(1 << bl)); m_bus->mmWriteD(st.d); }
                else st.skip = !(st.d >> bl & 1);
            }
        }
        if (!now3) {
            if (what == 0) wr(uint8_t(rd() | bit));
            else if (what == 1) wr(uint8_t(rd() & ~bit));
            else st.skip = st.skip || !(rd() & bit);
        }
    }
    void exchange() { uint8_t a = st.a; st.a = rd(); wr(a); st.b ^= st.op << 4 & 0x30; }
    void addCarry() { st.a = uint8_t(st.a + rd() + st.cIn); st.c = st.a >> 4 & 1; st.a &= 0xf; st.cDelay = 1; }
    void seg(int half) {
        uint8_t o = m_bus->mmPla(uint8_t((st.cIn << 4 | (rd() & ~st.a & 0xf)) ^ 0x1f));
        uint8_t v = uint8_t((o >> 7 & 1) << 7 | (o >> 5 & 1) << 6 | (o >> 3 & 1) << 5 | (o >> 1 & 1) << 4 | (o & 1) << 3 | (o >> 2 & 1) << 2 | (o >> 4 & 1) << 1 | (o >> 6 & 1));
        st.r = half ? uint8_t((st.r & 0x0f) | (v & 0xf0)) : uint8_t((st.r & 0xf0) | (v & 0x0f));
        m_bus->mmWriteR(st.r);
    }
    void execute() {
        const uint8_t op = st.op;
        if (isTr(st.prevOp)) {       // two-byte opcodes
            switch (op & 0xf0) {
            case 0x20: st.skip = (st.b & 0xf) == (op & 0xf); break;
            case 0x60: st.skip = st.a == (~op & 0xf); break;
            case 0x80: case 0x90: case 0xa0: case 0xb0: cycle(); st.stack = st.pc; longJump(); break;
            case 0xc0: case 0xd0: case 0xe0: case 0xf0: cycle(); longJump(); break;
            }
            return;
        }
        const bool afterLb = isLb(st.prevOp) && !isTr(st.prev2Op);
        switch (op & 0xf0) {
        case 0x20: if (!afterLb && !isEob(st.prevOp)) st.b = op & 0xf; return;      // successive LB / EOB are ignored
        case 0x30: return;
        case 0x60: st.a = uint8_t(st.a + (op & 0xf)); st.skip = !(st.a & 0x10); st.a &= 0xf; return;
        case 0x70: if (!((st.prevOp & 0xf0) == 0x70 && !isTr(st.prev2Op))) st.a = op & 0xf; return;
        case 0x80: case 0x90: case 0xa0: case 0xb0:
            cycle();
            if ((st.pc & 0x380) != 0x380) st.stack = st.pc;       // calls from the subroutine pages don't stack
            st.pc = uint16_t(0x3c0 | (~op & 0x3f));
            return;
        case 0xc0: case 0xd0: case 0xe0: case 0xf0:
            cycle();
            if ((st.pc & 0x380) == 0x380) st.pc &= ~0x40;
            st.pc = uint16_t((st.pc & ~0x3f) | (~op & 0x3f));
            return;
        }
        switch (op & 0xfc) {
        case 0x08: bits(2); return;
        case 0x10: bits(0); return;
        case 0x14: bits(1); return;
        case 0x1c: {
            bool first = afterLb && !(isLb(st.prev2Op) && !isTr(st.prev3Op)) && !isEob(st.prev2Op);
            if ((!afterLb && !isEob(st.prevOp)) || first) st.b ^= op << 4 & 0x3f;
            return; }
        case 0x50: st.a = rd(); st.b ^= op << 4 & 0x30; return;
        case 0x54: exchange(); st.b = uint8_t((st.b & ~0xf) | ((st.b + 1) & 0xf)); st.skip = (st.b & 0xf) == 0; st.ramDelay = 1; return;
        case 0x58: exchange(); return;
        case 0x5c: exchange(); st.b = uint8_t((st.b & ~0xf) | ((st.b - 1) & 0xf)); st.skip = (st.b & 0xf) == 0xf; st.ramDelay = 1; return;
        }
        switch (op) {
        case 0x01: st.skip = !st.cIn; break;
        case 0x02: cycle(); st.pc = st.stack & 0x3ff; break;
        case 0x03: cycle(); st.pc = st.stack & 0x3ff; st.skip = 1; break;
        case 0x04: st.skip = !st.intLine[0]; break;
        case 0x05: st.skip = st.intLine[1]; break;
        case 0x06: st.skip = !st.intFf[1]; st.intFf[1] = 1; break;
        case 0x07: st.skip = !st.intFf[0]; st.intFf[0] = 1; break;
        case 0x0c: st.c = 1; break;
        case 0x0d: st.c = 0; break;
        case 0x0e: seg(0); break;
        case 0x0f: seg(1); break;
        case 0x18: st.r = uint8_t((st.r & 0xf0) | st.a); m_bus->mmWriteR(st.r); break;
        case 0x19: st.r = uint8_t((st.r & 0x0f) | st.a << 4); m_bus->mmWriteR(st.r); break;
        case 0x1a: st.a &= st.r & 0xf; break;
        case 0x1b: st.a &= st.r >> 4; break;
        case 0x40: addCarry(); break;
        case 0x41: addCarry(); st.skip = !st.c; break;
        case 0x42: st.a = (st.a + rd()) & 0xf; break;
        case 0x43: { uint8_t a = st.a; st.a = (st.a + rd()) & 0xf; st.skip = st.a >= a; break; }
        case 0x44: st.b = uint8_t((st.b & ~0xf) | st.a); st.ramDelay = 1; break;
        case 0x45: st.a ^= 0xf; break;
        case 0x46: { uint8_t a = st.a; st.a = st.b & 0xf; st.b = uint8_t((st.b & ~0xf) | a); st.ramDelay = 1; break; }
        case 0x47: st.skip = st.a == rd(); break;
        case 0x4a: st.a = m_bus->mmReadP() & 0xf; break;
        case 0x4b: st.a = ~m_bus->mmReadP() >> 4 & 0xf; break;
        case 0x4c: st.s = st.a; break;
        case 0x4d: st.sclock = 9; break;
        case 0x4e: { uint8_t a = st.a; st.a = st.s; st.s = a; break; }
        default: break;
        }
    }
    void longJump() { st.pc = uint16_t((~st.prevOp & 0xf) << 6 | (~st.op & 0x3f)); }

    Bus* m_bus;
    const uint8_t* m_rom;
    int m_cyc = 0;
};
