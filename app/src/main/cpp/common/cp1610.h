// PocketPlug - General Instrument CP1610 processor
// SPDX-License-Identifier: BSD-3-Clause
//
// Written from GI's CP-1600 Microprocessor User's Manual: sixteen-bit registers, ten-bit instructions. step() gives the
// processor's cycles as the manual counts them.
#pragma once
#include <cstdint>

class Cp1610 {
public:
    using Read = uint16_t (*)(void* c, uint16_t a);
    using Write = void (*)(void* c, uint16_t a, uint16_t d);
    struct State { uint16_t r[8]; uint8_t s, z, o, c, i, d, irq, hold, halted; } s {};
    void* ctx = nullptr; Read rd = nullptr; Write wr = nullptr;

    void reset(uint16_t pc) { s = State(); s.r[7] = pc; }
    void irq(bool on) { s.irq = on; }

    int step()
    {
        if (s.irq && s.i && !s.hold) { s.halted = 0; s.irq = 0; wr(ctx, s.r[6]++, s.r[7]); s.r[7] = 0x1004; return 12; }
        s.hold = 0;
        if (s.halted) return 4;
        const uint16_t op = rd(ctx, s.r[7]++) & 0x3ff;
        const bool dbl = s.d; s.d = 0;
        if (op < 0x040) return single(op);
        if (op < 0x080) return shift(op);
        if (op < 0x200) {
            const int a = op >> 3 & 7, b = op & 7; const uint16_t v = s.r[a];
            switch (op >> 6) {
            case 2: s.r[b] = v; nz(v); break;
            case 3: s.r[b] = add(s.r[b], v, 0); break;
            case 4: s.r[b] = add(s.r[b], uint16_t(~v), 1); break;
            case 5: add(s.r[b], uint16_t(~v), 1); break;
            case 6: s.r[b] &= v; nz(s.r[b]); break;
            default: s.r[b] ^= v; nz(s.r[b]); break;
            }
            return b >= 6 ? 7 : 6;
        }
        if (op < 0x240) {
            uint16_t off = rd(ctx, s.r[7]++);
            bool t;
            switch (op & 7) {
            case 0: t = true; break;
            case 1: t = s.c; break;
            case 2: t = s.o; break;
            case 3: t = !s.s; break;
            case 4: t = s.z; break;
            case 5: t = s.s != s.o; break;
            case 6: t = s.z || s.s != s.o; break;
            default: t = s.s != s.c; break;
            }
            if (op & 8) t = !t;
            if (op & 16) t = false;                     // BEXT: nothing is wired to those pins
            if (!t) return 7;
            s.r[7] = uint16_t(s.r[7] + (op & 0x20 ? ~off : off));
            return 9;
        }
        const int mode = op >> 3 & 7, reg = op & 7;
        if (op < 0x280) {                               // MVO
            s.hold = 1;
            uint16_t a = mode ? s.r[mode] : rd(ctx, s.r[7]++);
            if (mode == 7) a = s.r[7];
            uint16_t v = s.r[reg];
            if (mode >= 4) s.r[mode]++;
            wr(ctx, a, v);
            return mode ? 9 : 11;
        }
        uint16_t v; int cyc;
        if (!mode) { v = rd(ctx, rd(ctx, s.r[7]++)); cyc = 10; }
        else {
            auto get = [&] {
                if (mode == 6) return rd(ctx, --s.r[6]);
                uint16_t q = rd(ctx, s.r[mode]); if (mode >= 4) s.r[mode]++; return q;
            };
            v = get(); cyc = mode == 6 ? 11 : 8;
            if (dbl) { v = uint16_t((v & 0xff) | (get() & 0xff) << 8); cyc += 2; }
        }
        switch (op >> 6) {
        case 10: s.r[reg] = v; break;
        case 11: s.r[reg] = add(s.r[reg], v, 0); break;
        case 12: s.r[reg] = add(s.r[reg], uint16_t(~v), 1); break;
        case 13: add(s.r[reg], uint16_t(~v), 1); break;
        case 14: s.r[reg] &= v; nz(s.r[reg]); break;
        default: s.r[reg] ^= v; nz(s.r[reg]); break;
        }
        return cyc;
    }

private:
    void nz(uint16_t v) { s.s = v >> 15; s.z = !v; }
    uint16_t add(uint16_t a, uint16_t b, int c)
    {
        uint32_t r = uint32_t(a) + b + uint32_t(c);
        s.c = r >> 16 & 1; s.o = (~(a ^ b) & (a ^ r)) >> 15 & 1; nz(uint16_t(r));
        return uint16_t(r);
    }
    uint8_t flags() const { return uint8_t(s.s << 7 | s.z << 6 | s.o << 5 | s.c << 4); }

    int single(uint16_t op)
    {
        uint16_t& q = s.r[op & 7]; const int t = (op & 7) >= 6 ? 7 : 6;
        switch (op >> 3) {
        case 0:
            s.hold = 1;
            switch (op) {
            case 0: s.halted = 1; return 4;
            case 1: s.d = 1; return 4;
            case 2: s.i = 1; return 4;
            case 3: s.i = 0; return 4;
            case 4: {
                uint16_t a = rd(ctx, s.r[7]++), b = rd(ctx, s.r[7]++); int l = a >> 8 & 3;
                if (l != 3) s.r[4 + l] = s.r[7];
                if ((a & 3) == 1) s.i = 1; else if ((a & 3) == 2) s.i = 0;
                s.r[7] = uint16_t((a & 0xfc) << 8 | (b & 0x3ff));
                return 12;
            }
            case 6: s.c = 0; return 4;
            case 7: s.c = 1; return 4;
            }
            return 4;
        case 1: nz(++q); return t;
        case 2: nz(--q); return t;
        case 3: q = uint16_t(~q); nz(q); return t;
        case 4: q = add(0, uint16_t(~q), 1); return t;
        case 5: q = add(q, 0, s.c); return t;
        case 6: if (!(op & 4)) s.r[op & 3] = uint16_t(flags() | flags() << 8); return 6;
        default: s.s = q >> 7 & 1; s.z = q >> 6 & 1; s.o = q >> 5 & 1; s.c = q >> 4 & 1; return 6;
        }
    }

    int shift(uint16_t op)
    {
        s.hold = 1;
        uint16_t& q = s.r[op & 3]; const uint16_t v = q; const bool two = op & 4;
        switch (op >> 3 & 7) {
        case 0: q = two ? uint16_t((v & 0xff) * 0x101) : uint16_t(v << 8 | v >> 8); s.s = q >> 7 & 1; s.z = !q; return two ? 8 : 6;
        case 1: q = uint16_t(v << (two ? 2 : 1)); break;
        case 2: q = two ? uint16_t(v << 2 | s.c << 1 | s.o) : uint16_t(v << 1 | s.c); s.c = v >> 15; if (two) s.o = v >> 14 & 1; break;
        case 3: q = uint16_t(v << (two ? 2 : 1)); s.c = v >> 15; if (two) s.o = v >> 14 & 1; break;
        case 4: q = uint16_t(v >> (two ? 2 : 1)); goto low;
        case 5: q = uint16_t(int16_t(v) >> (two ? 2 : 1)); goto low;
        case 6: q = two ? uint16_t(v >> 2 | s.c << 14 | s.o << 15) : uint16_t(v >> 1 | s.c << 15); s.c = v & 1; if (two) s.o = v >> 1 & 1; goto low;
        default: q = uint16_t(int16_t(v) >> (two ? 2 : 1)); s.c = v & 1; if (two) s.o = v >> 1 & 1; goto low;
        }
        nz(q);
        return two ? 8 : 6;
    low:
        s.s = q >> 7 & 1; s.z = !q;
        return two ? 8 : 6;
    }
};
