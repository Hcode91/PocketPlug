// PocketPlug - General Instrument PIC1655 microcontroller
// SPDX-License-Identifier: BSD-3-Clause
//
// Port of the PIC1655 part of MAME's cpu/pic16c5x/pic16c5x.cpp (Tony La Porta, hap).
// 512 x 12-bit ROM, 24 bytes of RAM, port A input only, B output only, C open-drain
// both ways, RTCC counting falling edges of its pin. One step is one instruction.

#pragma once
#include <cstdint>
#include <cstring>

class Pic1655 {
public:
    struct Bus {
        virtual ~Bus() = default;
        virtual uint8_t picReadA() = 0;
        virtual uint8_t picReadC() = 0;
        virtual void picWriteB(uint8_t v) = 0;
        virtual void picWriteC(uint8_t v) = 0;
    };
    struct State {
        uint8_t ram[32];
        uint16_t pc, stack[2];
        uint8_t w, status, fsr, tmr, portB, portC, rtcc;
        int8_t delay;
        uint8_t count;
    } st;

    Pic1655(Bus* bus, const uint16_t* rom) : m_bus(bus), m_rom(rom) { std::memset(&st, 0, sizeof(st)); st.status = 0xf8; }
    void reset() { st.pc = 0x1ff; st.delay = 0; st.count = 0; }
    void setRtcc(int s) { s = s ? 1 : 0; if (s != st.rtcc && !s) st.count++; st.rtcc = uint8_t(s); }
    int step() {
        const uint16_t op = m_rom[st.pc];
        st.pc = (st.pc + 1) & 0x1ff;
        m_cyc = 1;
        execute(op);
        int n = st.count;
        st.count = 0;
        if (st.delay > 0) { int d = st.delay; st.delay = int8_t(st.delay - m_cyc); n -= d; }
        if (st.delay <= 0 && n > 0) st.tmr = uint8_t(st.tmr + n);
        return m_cyc;
    }

private:
    enum { C = 1, DC = 2, Z = 4 };
    void flag(int f, bool on) { if (on) st.status |= uint8_t(f); else st.status &= uint8_t(~f); }
    uint8_t get(int a) {
        if (a == 0) a = st.fsr & 0x1f;
        switch (a) {
        case 0: return 0;
        case 1: return st.tmr;
        case 2: return uint8_t(st.pc);
        case 3: return st.status;
        case 4: return st.fsr | 0xe0;
        case 5: return m_bus->picReadA() & 0x0f;
        case 6: return st.portB;
        case 7: return m_bus->picReadC() & st.portC;
        }
        return st.ram[a];
    }
    void put(int a, uint8_t v) {
        if (a == 0) a = st.fsr & 0x1f;
        switch (a) {
        case 0: case 5: return;
        case 1: st.delay = 2; st.tmr = v; return;                      // counting pauses for two cycles
        case 2: st.pc = v; m_cyc++; return;                            // the page bits read as 1 but the ROM is 512 words
        case 3: st.status = v | 0xf8; return;
        case 4: st.fsr = v & 0x1f; return;
        case 6: st.portB = v; m_bus->picWriteB(v); return;
        case 7: st.portC = v; m_bus->picWriteC(v); return;
        }
        st.ram[a] = v;
    }
    void skip() { st.pc = (st.pc + 1) & 0x1ff; m_cyc++; }
    void execute(uint16_t op) {
        const int a = op & 0x1f, bit = op >> 5 & 7;
        const uint8_t k = uint8_t(op);
        uint8_t r, v;
        auto store = [&](uint8_t x) { if (op & 0x20) put(a, x); else st.w = x; };
        if (op >= 0x800) {
            switch (op >> 8 & 0xf) {
            case 0x8: st.w = k; st.pc = st.stack[1] & 0x1ff; st.stack[1] = st.stack[0]; m_cyc = 2; break;           // RETLW
            case 0x9: st.stack[0] = st.stack[1]; st.stack[1] = st.pc; st.pc = k; m_cyc = 2; break;                    // CALL
            case 0xa: case 0xb: st.pc = op & 0x1ff; m_cyc = 2; break;                                                // GOTO
            case 0xc: st.w = k; break;
            case 0xd: st.w |= k; flag(Z, !st.w); break;
            case 0xe: st.w &= k; flag(Z, !st.w); break;
            case 0xf: st.w ^= k; flag(Z, !st.w); break;
            }
            return;
        }
        if (op >= 0x400) {
            r = get(a);
            switch (op >> 8 & 3) {
            case 0: put(a, uint8_t(r & ~(1 << bit))); break;
            case 1: put(a, uint8_t(r | 1 << bit)); break;
            case 2: if (!(r >> bit & 1)) skip(); break;
            case 3: if (r >> bit & 1) skip(); break;
            }
            return;
        }
        switch (op >> 6) {
        case 0x0: if (op & 0x20) put(a, st.w); break;                                                                // MOVWF, NOP
        case 0x1: if (op & 0x20) put(a, 0); else st.w = 0; flag(Z, true); break;                                     // CLRF, CLRW
        case 0x2: r = get(a); v = uint8_t(r - st.w); store(v);
            flag(Z, !v); flag(C, r >= v); flag(DC, (r & 0xf) >= (v & 0xf)); break;                                   // SUBWF
        case 0x3: v = uint8_t(get(a) - 1); store(v); flag(Z, !v); break;
        case 0x4: v = get(a) | st.w; store(v); flag(Z, !v); break;
        case 0x5: v = get(a) & st.w; store(v); flag(Z, !v); break;
        case 0x6: v = get(a) ^ st.w; store(v); flag(Z, !v); break;
        case 0x7: r = get(a); v = uint8_t(r + st.w); store(v); flag(Z, !v); flag(C, r > v); flag(DC, (r & 0xf) > (v & 0xf)); break;
        case 0x8: v = get(a); store(v); flag(Z, !v); break;
        case 0x9: v = uint8_t(~get(a)); store(v); flag(Z, !v); break;
        case 0xa: v = uint8_t(get(a) + 1); store(v); flag(Z, !v); break;
        case 0xb: v = uint8_t(get(a) - 1); store(v); if (!v) skip(); break;
        case 0xc: r = get(a); v = uint8_t(r >> 1 | (st.status & C) << 7); store(v); flag(C, r & 1); break;
        case 0xd: r = get(a); v = uint8_t(r << 1 | (st.status & C)); store(v); flag(C, r & 0x80); break;
        case 0xe: r = get(a); store(uint8_t(r << 4 | r >> 4)); break;
        case 0xf: v = uint8_t(get(a) + 1); store(v); if (!v) skip(); break;
        }
    }
    Bus* m_bus;
    const uint16_t* m_rom;
    int m_cyc = 1;
};
