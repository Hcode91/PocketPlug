// PocketPlug - RCA CDP1802 "COSMAC" processor
// SPDX-License-Identifier: BSD-3-Clause
//
// Sixteen 16-bit registers, one of them the program counter. step() does an instruction and returns its machine cycles
// (2 or 3, of 8 clocks each); the machine takes DMA and interrupts between them through dma() and interrupt().
#pragma once
#include <cstdint>

template <class Bus> class Cdp1802 {
public:
    struct State { uint16_t r[16]; uint8_t d, df, p, x, t, ie, q, idle; } s {};
    Bus* bus;
    explicit Cdp1802(Bus* b) : bus(b) {}

    void reset() { s.r[0] = 0; s.p = s.x = 0; s.ie = 1; s.q = 0; s.idle = 0; s.t = 0; }
    // a byte for a chip that takes DMA: from where register 0 points
    uint8_t dmaOut() { s.idle = 0; return bus->read(s.r[0]++); }
    bool interrupt()
    {
        if (!s.ie) return false;
        s.idle = 0; s.t = uint8_t(s.x << 4 | s.p); s.p = 1; s.x = 2; s.ie = 0;
        return true;
    }

    int step()
    {
        if (s.idle) return 1;
        uint8_t op = fetch(), n = op & 15; uint16_t& R = s.r[n]; uint16_t& X = s.r[s.x];
        switch (op >> 4) {
        case 0: if (n) s.d = bus->read(R); else s.idle = 1; break;
        case 1: R++; break;
        case 2: R--; break;
        case 3: shortBranch(cond(n & 7) != (n >> 3)); break;
        case 4: s.d = bus->read(R++); break;
        case 5: bus->write(R, s.d); break;
        case 6:
            if (!n) X++;
            else if (n < 8) bus->out(n, bus->read(X++));
            else if (n > 8) { s.d = bus->in(n - 8); bus->write(X, s.d); }
            break;
        case 7:
            switch (n) {
            case 0: case 1: { uint8_t v = bus->read(X++); s.p = v & 15; s.x = v >> 4; s.ie = !n; break; }
            case 2: s.d = bus->read(X++); break;
            case 3: bus->write(X--, s.d); break;
            case 4: add(bus->read(X), s.df); break;
            case 5: add(bus->read(X), s.df, 0, 0xff); break;
            case 6: { uint8_t b = s.d & 1; s.d = uint8_t(s.d >> 1 | s.df << 7); s.df = b; break; }
            case 7: add(uint8_t(~bus->read(X)), s.df); break;
            case 8: bus->write(X, s.t); break;
            case 9: s.t = uint8_t(s.x << 4 | s.p); bus->write(s.r[2]--, s.t); s.x = s.p; break;
            case 10: case 11: s.q = n & 1; bus->q(s.q); break;
            case 12: add(fetch(), s.df); break;
            case 13: add(fetch(), s.df, 0, 0xff); break;
            case 14: { uint8_t b = s.d >> 7; s.d = uint8_t(s.d << 1 | s.df); s.df = b; break; }
            case 15: add(uint8_t(~fetch()), s.df); break;
            }
            break;
        case 8: s.d = uint8_t(R); break;
        case 9: s.d = uint8_t(R >> 8); break;
        case 10: R = uint16_t((R & 0xff00) | s.d); break;
        case 11: R = uint16_t((R & 0xff) | s.d << 8); break;
        case 12: {                                  // the long ones
            bool skip = n & 4, c = false;
            switch (n & 3) { case 0: c = true; break; case 1: c = s.q; break; case 2: c = !s.d; break; case 3: c = s.df; break; }
            if (skip) {
                // C4 does nothing; C5-C7 skip when it isn't so, CC when interrupts are on, CD-CF when it is
                bool go = n == 4 ? false : n == 12 ? s.ie != 0 : n & 8 ? c : !c;
                if (go) s.r[s.p] += 2;
            } else {
                if (n & 8) c = !c;
                if (c) { uint8_t h = fetch(), l = fetch(); s.r[s.p] = uint16_t(h << 8 | l); } else s.r[s.p] += 2;
            }
            return 3;
        }
        case 13: s.p = n; break;
        case 14: s.x = n; break;
        case 15:
            switch (n) {
            case 0: s.d = bus->read(X); break;
            case 1: s.d |= bus->read(X); break;
            case 2: s.d &= bus->read(X); break;
            case 3: s.d ^= bus->read(X); break;
            case 4: add(bus->read(X), 0); break;
            case 5: add(bus->read(X), 1, 0, 0xff); break;
            case 6: s.df = s.d & 1; s.d >>= 1; break;
            case 7: add(uint8_t(~bus->read(X)), 1); break;
            case 8: s.d = fetch(); break;
            case 9: s.d |= fetch(); break;
            case 10: s.d &= fetch(); break;
            case 11: s.d ^= fetch(); break;
            case 12: add(fetch(), 0); break;
            case 13: add(fetch(), 1, 0, 0xff); break;
            case 14: s.df = s.d >> 7; s.d = uint8_t(s.d << 1); break;
            case 15: add(uint8_t(~fetch()), 1); break;
            }
            break;
        }
        return 2;
    }

private:
    uint8_t fetch() { return bus->read(s.r[s.p]++); }
    void add(uint8_t v, int carry, int = 0, uint8_t flip = 0) { int r = uint8_t(s.d ^ flip) + v + carry; s.d = uint8_t(r); s.df = uint8_t(r >> 8); }
    bool cond(int c)
    {
        switch (c) { case 0: return true; case 1: return s.q; case 2: return !s.d; case 3: return s.df; default: return bus->flag(c - 3); }
    }
    // the address is in the page of its own byte
    void shortBranch(bool go) { uint16_t at = s.r[s.p]++; uint8_t a = bus->read(at); if (go) s.r[s.p] = uint16_t((at & 0xff00) | a); }
};
