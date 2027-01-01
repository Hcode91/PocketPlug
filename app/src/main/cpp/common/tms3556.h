// PocketPlug - Texas Instruments TMS3556 video display processor: port of MAME's video/tms3556
// license:BSD-3-Clause
// copyright-holders:Raphael Nabet
//
// 40 x 25 letters of its own alphabets, 320 x 250 points in eight colours, or both on one screen. 64 KB of its own memory.
#pragma once
#include <cstdint>
#include <cstring>

class Tms3556 {
public:
    static constexpr int W = 336, H = 252;
    struct State {
        uint8_t ram[0x10000], c[8]; uint16_t a[8];
        uint8_t reg, reg2; bool rowCol, bamp, initRead, reading;
        uint16_t colrow, xy, p;
        int32_t line, blink, blinkCount, bg, name, graphics, row; int32_t dbl[40];
    } s {};
    uint32_t* frame = nullptr;

    void reset() { s = State(); for (auto& x : s.a) x = 0xffff; }

    uint8_t vramR()
    {
        if (s.bamp) { s.bamp = false; s.reading = false; s.p = uint16_t(s.a[1] - (s.initRead ? 0 : 1)); }
        if (s.rowCol) { s.rowCol = false; s.reading = true; s.xy = uint16_t(s.colrow - (s.initRead ? 0 : 1)); }
        s.initRead = false; s.reg = 0;
        uint16_t& q = s.reading ? s.xy : s.p;
        uint8_t v = s.ram[q++];
        if (q == s.a[7]) q = s.a[1];
        return v;
    }
    void vramW(uint8_t d)
    {
        if (s.bamp) { s.bamp = false; s.reading = true; s.p = s.a[1]; }
        if (s.rowCol) { s.rowCol = false; s.reading = false; s.xy = s.colrow; }
        uint16_t& q = s.reading ? s.p : s.xy;
        s.ram[q++] = d;
        if (q == s.a[7]) q = s.a[1];
        s.reg = 0;
    }
    uint8_t regR() { s.reg = s.reg2; return 0; }
    void regW(uint8_t d)
    {
        if (!s.reg) { s.reg = d & 15; s.reg2 = d >> 4; return; }
        if (s.reg < 8) {
            s.c[s.reg] = d;
            if (s.reg < 3) { s.colrow = uint16_t(s.c[2] << 8 | s.c[1]); s.rowCol = true; }
        } else {
            s.a[s.reg - 8] = uint16_t((s.c[2] << 8 | s.c[1]) + (s.reg >= 11 && s.reg <= 14 ? 2 : 1));
            s.rowCol = false; s.bamp = s.reg == 9;
        }
        s.reg = s.reg2;
    }
    uint8_t initptr() { s.initRead = true; s.reg = 0; return 0xff; }

    int lines() const { return s.c[4] & 0x40 ? 262 : 313; }
    void scanline()
    {
        if (s.line == lines() - 3) {
            if (s.blinkCount) s.blinkCount--;
            if (!s.blinkCount) { s.blink = !s.blink; s.blinkCount = 60; }
            s.bg = s.c[7] >> 5; s.name = 0; s.row = 0; s.graphics = 0;
            std::memset(s.dbl, 0, sizeof(s.dbl));
        }
        if (s.line < H) draw(&frame[s.line * W]);
        if (++s.line >= lines()) s.line = 0;
    }

private:
    static uint32_t rgb(int c) { return 0xff000000u | (c & 1 ? 0xff0000u : 0) | (c & 2 ? 0xff00u : 0) | (c & 4 ? 0xffu : 0); }
    uint8_t rd(int a) const { return s.ram[a & 0xffff]; }
    void fill(uint32_t* p, int n, int c) { for (int i = 0; i < n; i++) p[i] = rgb(c); }

    void draw(uint32_t* p)
    {
        int mode = s.c[6] >> 6;
        if (s.line < 1 || s.line >= 1 + (s.c[4] & 0x40 ? 210 : 250)) { fill(p, W, s.bg); s.graphics = 0; return; }
        if (!mode) { fill(p, W, s.bg); return; }
        if (mode == 2 || (mode == 3 && s.graphics)) { bitmap(p); last(mode == 3); return; }
        if (!s.row) s.row = 10;
        s.row--;
        text(p);
        if (mode == 3 && !s.row) last(true);
    }
    void last(bool mixed)
    {
        s.c[7] = rd(s.a[2] + s.name); s.bg = s.c[7] >> 5;
        if (mixed) s.graphics = s.c[7] >> 4 & 1;
        s.name += 2;
    }
    void bitmap(uint32_t* p)
    {
        fill(p, 8, s.bg); p += 8;
        for (int x = 0; x < 40; x++, s.name += 3) {
            int b = rd(s.a[2] + s.name), g = rd(s.a[2] + s.name + 1), r = rd(s.a[2] + s.name + 2);
            for (int i = 7; i >= 0; i--) *p++ = rgb((b >> i & 1) << 2 | (g >> i & 1) << 1 | (r >> i & 1));
        }
        fill(p, 8, s.bg);
    }
    void text(uint32_t* p)
    {
        int margin = s.c[7] >> 5, zone = margin, at = s.name; bool masked = s.c[7] & 8, half = false;
        const bool masks = s.c[5] & 0x20;
        fill(p, 8, margin); p += 8;
        for (int x = 0; x < 40; x++, at += 2) {
            int hi = rd(s.a[2] + at), lo = rd(s.a[2] + at + 1), fg = hi >> 5, bg, bits; bool wide = false;
            if ((lo & 0x7f) == 0x20) {          // a space sets the colour behind what follows
                if (masked && masks) fg = zone;
                zone = hi & 7; masked = hi & 8; bg = zone; bits = 0xff;
                if (!s.row) s.dbl[x] = 0;
            } else {
                int set = (hi >> 2 & 2) | (hi >> 4 & 1); bool tall = false;
                if (set < 2 || (set == 3 && !(s.c[5] & 8))) {
                    if (hi & 4) { bg = fg; fg = zone; } else bg = zone;
                    wide = hi & 2; tall = hi & 1;
                } else bg = zone = hi & 7;
                if ((lo & 0x80) && s.blink) fg = bg;
                int from = s.a[3 + set] + (lo & 0x7f);
                if (!tall) { bits = rd(from + 128 * s.row); if (!s.row) s.dbl[x] = 0; }
                else { bits = rd(from + 128 * ((s.dbl[x] ? 0 : 5) + (s.row >> 1))); if (!s.row) s.dbl[x] = !s.dbl[x]; }
                if (masked && masks) bits = 0;
            }
            if (!wide) { for (int i = 7; i >= 0; i--) *p++ = rgb(bits >> i & 1 ? fg : bg); half = false; }
            else {
                if (half) bits <<= 4;
                for (int i = 7; i >= 4; i--) { uint32_t c = rgb(bits >> i & 1 ? fg : bg); *p++ = c; *p++ = c; }
                half = !half;
            }
        }
        fill(p, 8, margin);
        if (!s.row) s.name = at;
    }
};
