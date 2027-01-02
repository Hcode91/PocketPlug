// PocketPlug - MOS 6522 VIA with what tape recorders hang on: timer 1 on PB7, all four control lines as inputs
// SPDX-License-Identifier: BSD-3-Clause
//
// Plain data, so it goes into a save state as it is. tick() is one phi2 cycle. Lines: set(line, level), 0 CA1, 1 CA2, 2 CB1, 3 CB2.
#pragma once
#include <cstdint>

struct Via6522t {
    uint8_t ora, orb, ddra, ddrb, acr, pcr, ifr, ier, sr, t1ll, t1lh, t2ll, t1armed, t2armed, pb7, lines;
    int32_t t1, t2;

    void reset() { *this = Via6522t(); t1 = t2 = 0xffff; pb7 = 1; lines = 15; }
    bool irq() const { return ifr & ier & 0x7f; }
    uint8_t portA() const { return uint8_t(ora | ~ddra); }
    uint8_t portB() const { const uint8_t v = uint8_t(orb | ~ddrb); return acr & 0x80 ? uint8_t((v & 0x7f) | pb7 << 7) : v; }
    void set(int line, int level)
    {
        const uint8_t m = uint8_t(1 << line); if (((lines & m) != 0) == (level != 0)) return;
        lines ^= m;
        static const uint8_t FLAG[4] = { 2, 1, 0x10, 8 };
        const int c = line < 2 ? pcr & 15 : pcr >> 4; bool up;
        if (!(line & 1)) up = c & 1; else { if (c & 8) return; up = c & 4; }
        if (up == (level != 0)) ifr |= FLAG[line];
    }
    void tick()
    {
        if (--t1 < -1) {
            if (t1armed) { ifr |= 0x40; pb7 = acr & 0x40 ? pb7 ^ 1 : 1; if (!(acr & 0x40)) t1armed = 0; }
            t1 = acr & 0x40 ? t1ll | t1lh << 8 : 0xfffe;
        }
        if (!(acr & 0x20) && --t2 < 0) { t2 = 0xffff; if (t2armed) { ifr |= 0x20; t2armed = 0; } }
    }
    uint8_t read(int r, uint8_t inA, uint8_t inB)
    {
        switch (r & 15) {
        case 0: ifr &= uint8_t((pcr & 0xa0) == 0x20 ? ~0x10 : ~0x18); { uint8_t v = uint8_t((inB & ~ddrb) | (orb & ddrb)); return acr & 0x80 ? uint8_t((v & 0x7f) | pb7 << 7) : v; }
        case 1: ifr &= uint8_t((pcr & 0x0a) == 0x02 ? ~2 : ~3); return uint8_t((inA & ~ddra) | (ora & ddra));
        case 2: return ddrb;
        case 3: return ddra;
        case 4: ifr &= uint8_t(~0x40); return uint8_t(t1);
        case 5: return uint8_t(t1 >> 8);
        case 6: return t1ll;
        case 7: return t1lh;
        case 8: ifr &= uint8_t(~0x20); return uint8_t(t2);
        case 9: return uint8_t(t2 >> 8);
        case 10: ifr &= uint8_t(~4); return sr;
        case 11: return acr;
        case 12: return pcr;
        case 13: return uint8_t((ifr & 0x7f) | (irq() ? 0x80 : 0));
        case 14: return uint8_t(ier | 0x80);
        default: return uint8_t((inA & ~ddra) | (ora & ddra));
        }
    }
    void write(int r, uint8_t d)
    {
        switch (r & 15) {
        case 0: orb = d; ifr &= uint8_t((pcr & 0xa0) == 0x20 ? ~0x10 : ~0x18); break;
        case 1: ora = d; ifr &= uint8_t((pcr & 0x0a) == 0x02 ? ~2 : ~3); break;
        case 2: ddrb = d; break;
        case 3: ddra = d; break;
        case 4: case 6: t1ll = d; break;
        case 5: t1lh = d; t1 = t1ll | d << 8; t1armed = 1; ifr &= uint8_t(~0x40); pb7 = 0; break;
        case 7: t1lh = d; ifr &= uint8_t(~0x40); break;
        case 8: t2ll = d; break;
        case 9: t2 = t2ll | d << 8; t2armed = 1; ifr &= uint8_t(~0x20); break;
        case 10: sr = d; ifr &= uint8_t(~4); break;
        case 11: acr = d; break;
        case 12: pcr = d; break;
        case 13: ifr &= uint8_t(~d); break;
        case 14: if (d & 0x80) ier |= uint8_t(d & 0x7f); else ier &= uint8_t(~d); break;
        default: ora = d; break;
        }
    }
};
