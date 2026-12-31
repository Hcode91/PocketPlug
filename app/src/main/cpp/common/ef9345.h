// PocketPlug - Thomson EF9345 semi-graphic display processor
// SPDX-License-Identifier: GPL-2.0-or-later
//
// Written after MAME's devices/video/ef9345.cpp (Daniel Coulom, Sandro Ronco; GPL-2.0+), itself from
// Daniel Coulom's DCVG5k and DCAlice. 25 rows of 40 or 80 characters from its own 16 KB of memory, the
// built-in character sets (charset.rom), double sizes, redefinable and four-colour characters.
// The 8 bits x 80 and variable x 40 codes aren't done, as in MAME.
//
// The picture is 1008 x 270: three dots for each of the 336 of a 40-column line, two for each of the
// 492 of an 80-column one.
#pragma once
#include <algorithm>
#include <cstdint>
#include <cstring>

class EF9345 {
public:
    static constexpr int W = 1008, H = 270, VRAM = 0x4000;
    struct State {
        uint8_t vram[VRAM];
        uint8_t r[8], state, tgs, mat, pat, dor, ror, blink, dial[40];
        uint8_t latchC0, latchM, latchI, latchU;
        uint16_t base[4], block;
        int32_t busy;               // nanoseconds left of the command, -1 = until reset
        int32_t blinkNs;
    } s;

    explicit EF9345(uint32_t* frame) : m_out(frame) { std::memset(&s, 0, sizeof(s)); }

    // 8 KB: G0, its accents' base, two mosaic sets
    void setCharset(const uint8_t* rom)
    {
        m_rom = rom;
        for (int j = 0; j < 0x10; j++) std::memcpy(m_acc + j * 0x200, rom + 0x600, 0x200);
        for (int j = 0; j < 0x200; j += 0x40) for (int i = 0; i < 4; i++) {
            uint8_t* a = m_acc + j + i;
            for (int b = 0; b <= 0x800; b += 0x800) {
                a[b + 0x204] |= 0x1c;                               // tilde
                a[b + 0x404] |= 0x10; a[b + 0x408] |= 0x08;         // acute
                a[b + 0x604] |= 0x04; a[b + 0x608] |= 0x08;         // grave
                a[b + 0x1204] |= 0x08;                              // point
                a[b + 0x1404] |= 0x14;                              // trema
                a[b + 0x1620] |= 0x08; a[b + 0x1624] |= 0x04;       // cedilla
            }
        }
    }

    void reset()
    {
        std::memset(s.r, 0, sizeof(s) - VRAM);
        setMode();
        std::fill_n(m_out, W * H, color(0));
    }

    uint8_t read(int o)
    {
        if (o & 7) return s.r[o & 7];
        s.state = s.busy ? s.state | 0x80 : s.state & 0x7f;
        return s.state;
    }
    void write(int o, uint8_t d) { s.r[o & 7] = d; if (o & 8) exec(s.r[0]); }

    void tick(int ns)
    {
        if (s.busy > 0) s.busy = std::max(0, s.busy - ns);
        s.blinkNs += ns;
        if (s.blinkNs >= 500000000) { s.blinkNs -= 500000000; s.blink = (s.blink + 3) & 3; }
    }

    // at every tenth line of the picture: row 0-24, then 25 = the picture is over
    void row(int y)
    {
        if (y == 25) { s.state &= 0xfb; return; }
        if (s.busy > 0) s.busy += 104000;                           // the display takes its time from the command
        if (y == 0) { s.state |= 0x04; border(0); }
        bool on = y == 0 ? s.pat & 1 : y < 12 ? s.pat & 2 : s.pat & 4;
        border(y + 1);
        if (on) for (int x = 0; x < 40; x++) character(x, y);
        if (y == 24) border(26);
    }

private:
    enum { M24x40, MVAR40, M8x80, M12x80, M16x40 };
    static uint32_t color(int c) { return 0xff000000u | (c & 1 ? 0xff0000u : 0) | (c & 2 ? 0xff00u : 0) | (c & 4 ? 0xffu : 0); }
    uint32_t* m_out;
    const uint8_t* m_rom = nullptr;
    uint8_t m_acc[0x2000] = {};

    int mode() const
    {
        int t = s.tgs >> 6;
        if (s.pat & 0x80) return t == 0 ? M16x40 : M24x40;
        return t == 0 ? M24x40 : t == 1 ? MVAR40 : t == 2 ? M8x80 : M12x80;
    }
    bool wide() const { int m = mode(); return m == M12x80 || m == M8x80; }
    uint8_t& ram(int a) { return s.vram[a & (VRAM - 1)]; }

    void setMode()
    {
        s.base[0] = s.base[1] = uint16_t((s.dor & 7) << 11);
        s.base[2] = uint16_t((s.dor & 0x30) << 8);
        s.base[3] = uint16_t(s.base[2] + 0x800);
        s.block = uint16_t(0x800 * (((s.ror >> 4) | (s.ror & 0x40) >> 5 | (s.ror & 0x20) >> 3) & 0x0c));
    }

    uint8_t glyph(int type, int a)
    {
        if (type < 4) return m_rom[(0x800 * type + a) & 0x1fff];
        if (type < 8) return m_acc[(0x800 * (type & 3) + a) & 0x1fff];
        if (type < 12) return ram(s.base[type - 8] + a);
        return ram(a);
    }

    // ---- drawing ----
    void border(int y)
    {
        std::fill_n(m_out + y * 10 * W, 10 * W, color(s.mat));
    }
    void put40(const uint8_t* p, int x, int y)
    {
        for (int i = 0; i < 10; i++) {
            uint32_t* d = m_out + ((y + 1) * 10 + i) * W + (x + 1) * 24;
            for (int j = 0; j < 8; j++, d += 3) d[0] = d[1] = d[2] = color(p[i * 8 + j]);
        }
    }
    void put80(const uint8_t* p, int x, int y)
    {
        for (int i = 0; i < 10; i++) {
            uint32_t* d = m_out + ((y + 1) * 10 + i) * W + 24 + x * 12;
            for (int j = 0; j < 6; j++, d += 2) d[0] = d[1] = color(p[i * 6 + j]);
        }
    }

    int rowIndex(int y) const
    {
        int j = y == 0 ? s.tgs >> 5 & 1 : (s.ror & 0x1f) + y - 1;
        return j > 31 ? j - 24 : j;
    }
    int cell(int x, int y) const
    {
        int i = x;
        if (!(s.tgs & 0x80) && x > 0 && (s.dial[x - 1] == 1 || s.dial[x - 1] == 4 || s.dial[x - 1] == 5)) i--;
        return 0x40 * rowIndex(y) + i;
    }
    int cursorCell() const { int i = s.r[6] & 0x1f; if (i < 8) i &= 1; return 0x40 * i + (s.r[7] & 0x3f); }

    // which quarter or half of a double-size character this is
    int dial(int x, int attr)
    {
        uint8_t* d = s.dial;
        if (x > 0 && d[x - 1] == 1) d[x] = 2;
        else if (x > 0 && d[x - 1] == 5) d[x] = 10;
        else if (d[x] == 1) d[x] = 4;
        else if (d[x] == 2) d[x] = 8;
        else if (d[x] == 3) d[x] = 12;
        else d[x] = attr == 1 ? 5 : attr == 2 ? 3 : attr == 3 ? 1 : 0;
        return d[x];
    }
    static void zoom(uint8_t* p, int n)
    {
        if (!(n & 0x0a)) for (int i = 0; i < 80; i += 8) for (int j = 7; j > 0; j--) p[i + j] = p[i + j / 2];
        if (!(n & 0x05)) for (int i = 0; i < 80; i += 8) for (int j = 0; j < 7; j++) p[i + j] = p[i + 4 + j / 2];
        if (!(n & 0x0c)) for (int i = 0; i < 8; i++) for (int j = 9; j > 0; j--) p[i + 8 * j] = p[i + 8 * ((j - 1) / 2)];
        if (!(n & 0x03)) for (int i = 0; i < 8; i++) for (int j = 0; j < 9; j++) p[i + 8 * j] = p[i + 32 + 8 * ((j + 1) / 2)];
    }

    // colours after insert, flash, conceal, negative and the cursor; returns whether the cursor underlines
    bool colors(int& c0, int& c1, bool insert, bool flash, bool conceal, bool negative, bool cursor) const
    {
        int flip = 0; bool line = false;
        if (negative) std::swap(c0, c1);
        if (cursor) switch (s.mat & 0x70) {
            case 0x40: flip = 7; break;
            case 0x50: line = true; break;
            case 0x60: if (s.blink & 1) flip = 7; break;
            case 0x70: line = s.blink & 1; break;
        }
        switch (s.pat & 0x30) {
            case 0x00: if (insert) { c0 = 0; c1 ^= flip; } else c0 = c1 = 0; break;
            case 0x10: if (insert) { c0 ^= flip; c1 ^= flip; } else c0 = c1 = 0; break;
            default: c0 ^= flip; c1 ^= flip;
        }
        if ((flash && (s.pat & 0x40) && negative == !!(s.blink & 2)) || (conceal && (s.pat & 8))) c1 = c0;
        return line;
    }

    void two40(int type, int addr, int d, int at, int x, int y, int c0, int c1, bool ins, bool fl, bool con, bool neg, bool under)
    {
        uint8_t p[80];
        if (d > 0 && !(d & 5)) at++;
        bool line = colors(c0, c1, ins, fl, con, neg, at == cursorCell());
        if ((type & 7) != 2 && (type & 7) != 3) under |= line;
        for (int i = 0; i < 10; i++) {
            uint8_t ch = glyph(type, addr + i * 4);
            for (int b = 0; b < 8; b++) p[i * 8 + b] = uint8_t(ch >> b & 1 ? c1 : c0);
        }
        if (under) std::memset(p + 72, c1, 8);
        if (d > 0) zoom(p, d);
        if (s.mat & 0x80) zoom(p, y & 1 ? 0x0c : 0x03);
        put40(p, x, y);
    }

    void four40(int c, int b, int a, int x, int y)
    {
        uint8_t col[8], p[80]; int low = b >> 1 & 1, n = 0;
        s.dial[x] = 0;
        std::memset(col, 7, 8);
        for (int i = 0; i < 8; i++) if (a >> i & 1) col[n++] = uint8_t(i);
        int bank = (b >> 5 & 1) << 2 | (b >> 3 & 1) << 1 | (b >> 4 & 1);
        int at = 0x800 * bank + 0x40 * (c >> 2 & 0x1f) + (c & 3);
        if (low) at += 5 * (b & 4);
        for (int i = 0; i < 10; i++) {
            uint8_t ch = ram(at + 4 * (i >> low));
            for (int j = 0; j < 8; j++) p[i * 8 + j] = col[ch >> (j & 6) & 3];
        }
        put40(p, x, y);
    }

    void half80(int c, int a, int x, int y, bool cursor)
    {
        uint8_t p[60];
        bool ins = s.dor >> (a & 1 ? 7 : 3) & 1, under = false;
        int c1 = s.dor >> (a & 1 ? 4 : 0) & 7, c0 = s.mat & 7;
        if (!(c & 0x80)) {
            under = a >> 1 & 1;
            under ^= colors(c0, c1, ins, a >> 2 & 1, false, a >> 3 & 1, cursor);
            for (int i = 0; i < 10; i++) {
                uint8_t ch = glyph(0, (c >> 2 & 0x1f) * 0x40 + (c & 3) + 4 * i);
                for (int b = 0; b < 6; b++) p[i * 6 + b] = uint8_t(ch >> b & 1 ? c1 : c0);
            }
        } else {
            under = colors(c0, c1, ins, false, false, false, cursor);
            int bits = (c & 0x7f) | (a >> 1 & 7) << 7;
            for (int i = 0; i < 10; i++) for (int j = 0; j < 6; j++) p[i * 6 + j] = uint8_t(bits >> (i / 2 * 2 + j / 3) & 1 ? c1 : c0);
        }
        if (under) std::memset(p + 54, c1, 6);
        put80(p, x, y);
    }

    void character(int x, int y)
    {
        int m = mode();
        if (m == M12x80) {
            int at = cell(x, y), odd = s.r[7] >> 7, attr = ram(s.block + at + 0x1000);
            bool cur = at == cursorCell();
            half80(ram(s.block + at), attr >> 4, 2 * x, y, cur && !odd);
            half80(ram(s.block + at + 0x800), attr & 15, 2 * x + 1, y, cur && odd);
            return;
        }
        if (m != M24x40 && m != M16x40) return;
        int at = cell(x, s.mat & 0x80 && y > 1 ? y / 2 : y);
        int c = ram(s.block + at), b = ram(s.block + at + 0x800);
        if (m == M16x40) {
            int a = c, d = dial(x, a & 0x80 ? 0 : (a >> 4 & 1) << 1 | (a >> 5 & 1));
            int type = (b & 0x80) >> 4 | (a & 0x80) >> 6, addr = (b >> 2 & 0x1f) * 0x40 + (b & 3);
            if (x == 0) s.latchM = s.latchI = s.latchU = s.latchC0 = 0;
            if ((b & 0xe0) == 0x80) {
                type = 0; addr = 31 * 0x40 + 3;
                s.latchM = b & 1; s.latchI = b >> 1 & 1; s.latchU = b >> 2 & 1;
            }
            if (a & 0x80) s.latchC0 = a >> 4 & 7;
            two40(type, addr, d, at, x, y, s.latchC0, a & 7, s.latchI, a >> 3 & 1, s.latchM, !(a & 0x80) && (a & 0x40), s.latchU);
            return;
        }
        int a = ram(s.block + at + 0x1000);
        if ((b & 0xc0) == 0xc0) { four40(c, b, a, x, y); return; }
        int d = dial(x, (b >> 1 & 1) << 1 | (b >> 3 & 1)), type = b >> 4;
        bool under = (!(type & 6) || (type & 0xc) == 4) && (b & 0x10);
        two40(type, (c >> 2 & 0x1f) * 0x40 + (c & 3), d, at, x, y, a & 7, a >> 4 & 7, b & 1, a >> 3 & 1, b >> 2 & 1, a >> 7 & 1, under);
    }

    // ---- commands ----
    int ptr(int r) const
    {
        int x = s.r[r], y = s.r[r - 1];
        if (y < 8) y &= 1;
        return (x & 0x3f) | (x & 0x40) << 6 | (x & 0x80) << 4 | (y & 0x1f) << 6 | (y & 0x20) << 8;
    }
    void incX(int r) { int i = (s.r[r] & 0x3f) + 1; if (i > 39) { i -= 40; s.state |= 0x40; } s.r[r] = uint8_t((s.r[r] & 0xc0) | i); }
    void incY(int r) { int i = (s.r[r] & 0x1f) + 1; if (i > 31) i -= 24; s.r[r] = uint8_t((s.r[r] & 0xe0) | i); }
    bool atStart(int r) const { return !(s.r[r] & 0x3f); }

    void exec(uint8_t cmd)
    {
        uint8_t* r = s.r;
        s.state = 0;
        if ((r[5] & 0x3f) == 39) s.state |= 0x10;
        if ((r[7] & 0x3f) == 39) s.state |= 0x20;
        int a = ptr(7);
        bool inc = cmd & 1;
        switch (cmd) {
        case 0x00: case 0x01: case 0x02: case 0x03:                     // KRF, KRG: write a character
            s.busy = cmd & 2 ? 5500 : 4000;
            ram(a) = r[1]; ram(a + 0x800) = r[2];
            if (!(cmd & 2)) ram(a + 0x1000) = r[3];
            if (inc) incX(7);
            break;
        case 0x05: case 0x07:                                           // CLF, CLG: fill the page, for ever
            s.busy = -1;
            for (int i = 0; i < 32 * 40; i++) {
                a = ptr(7);
                ram(a) = r[1]; ram(a + 0x800) = r[2];
                if (cmd == 0x05) ram(a + 0x1000) = r[3];
                incX(7);
                if (atStart(7)) incY(6);
            }
            break;
        case 0x08: case 0x09: case 0x0a: case 0x0b:                     // and read one
            s.busy = 7500;
            r[1] = ram(a); r[2] = ram(a + 0x800);
            if (!(cmd & 2)) r[3] = ram(a + 0x1000);
            if (inc) incX(7);
            break;
        case 0x30: case 0x31: case 0x34: case 0x35: case 0x38: case 0x39: case 0x3c: case 0x3d: {   // OCT: a byte
            int p = cmd & 4 ? 5 : 7;
            if (cmd & 8) { s.busy = 4500; r[1] = ram(ptr(p)); } else { s.busy = 4000; ram(ptr(p)) = r[1]; }
            if (inc) { incX(p); if (p == 7 && atStart(7)) incY(6); }
            break;
        }
        case 0x50: case 0x51: {                                         // KRL: 80 columns, 12 bits
            s.busy = 12500;
            ram(a) = r[1];
            if (a & 0x800) ram(a + 0x800) = uint8_t((ram(a + 0x800) & 0xf0) | (r[3] & 0x0f));
            else ram(a + 0x1000) = uint8_t((ram(a + 0x1000) & 0x0f) | (r[3] & 0xf0));
            if (inc) next80();
            break;
        }
        case 0x58: case 0x59:
            s.busy = 11500;
            r[1] = ram(a); r[3] = ram(a + (a & 0x800 ? 0x800 : 0x1000));
            if (inc) next80();
            break;
        case 0x81: case 0x82: case 0x83: case 0x84: case 0x87:          // IND: the inner registers
            s.busy = 2000;
            *inner(cmd & 7) = r[1];
            setMode();
            s.state &= 0x8f;
            break;
        case 0x88: case 0x89: case 0x8a: case 0x8b: case 0x8c: case 0x8f:
            s.busy = 3500;
            r[1] = cmd & 7 ? *inner(cmd & 7) : glyph((r[6] & 0x20) >> 3 | (r[7] & 0x40) >> 5 | r[7] >> 7, (r[6] & 0x1f) << 6 | (r[7] & 0x3f));
            s.state &= 0x8f;
            break;
        case 0x90: case 0x91: case 0x95: case 0x99: s.busy = 1000; break;
        case 0xb0: s.busy = 2000; incY(6); s.state &= 0x8f; break;
        case 0xd5: case 0xd6: case 0xd9: case 0xda: case 0xe5: case 0xe6: case 0xe9: case 0xea: case 0xf5: case 0xf6: case 0xf9: case 0xfa: {   // MVB, MVD, MVT
            int n = (cmd >> 4) - 0x0c, from = cmd & 4 ? 7 : 5, to = cmd & 4 ? 5 : 7;
            s.busy = 2000;
            for (int i = 0; i < 32 * 40; i++) {
                int a1 = ptr(from), a2 = ptr(to);
                for (int k = 0; k < n; k++) ram(a2 + k * 0x800) = ram(a1 + k * 0x800);
                incX(from); incX(to);
                if (atStart(5) && inc) break;
                if (atStart(7)) { if (inc) break; incY(6); }
                s.busy += 4000 * n;
            }
            s.state &= 0x8f;
            break;
        }
        default: break;                                                 // KRC and the rest: not done
        }
    }
    uint8_t* inner(int n) { return n == 1 ? &s.tgs : n == 2 ? &s.mat : n == 3 ? &s.pat : n == 4 ? &s.dor : &s.ror; }
    void next80() { if (!(s.r[7] & 0x80)) s.r[7] |= 0x80; else { s.r[7] &= 0x7f; incX(7); } }
};
