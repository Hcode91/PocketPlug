// PocketPlug - Texas Instruments TMS5501: five timers, interrupts for an 8080, eight lines in and out, a serial port
// SPDX-License-Identifier: BSD-3-Clause
//
// After MAME's machine/tms5501.cpp (Curt Coder; BSD-3-Clause). The serial side takes and gives whole bytes.
#pragma once
#include <cstdint>

class Tms5501 {
public:
    struct State { uint8_t irq, rb, sta, cmd, rr, tb, mask, sens, xi7; int32_t timer[5]; int32_t sending; } s {};
    void reset() { s = State(); s.irq = 0x20; s.sta = 0x14; }

    uint8_t rb() { s.sta &= uint8_t(~8); s.irq &= uint8_t(~0x10); return s.rb; }
    uint8_t xi(uint8_t in) const { return s.cmd & 4 ? uint8_t(s.xi7 << 7 | (in & 0x7f)) : in; }
    uint8_t status() { uint8_t v = uint8_t(s.sta | (s.irq & s.mask ? 0x20 : 0)); s.sta &= uint8_t(~2); return v; }
    void command(uint8_t d) { s.cmd = d; if (d & 1) { s.sta = 0x14; s.irq = 0x20; s.sending = 0; for (auto& t : s.timer) t = 0; } }
    void rate(uint8_t d) { s.rr = d; }
    void mask(uint8_t d) { s.mask = d; }
    void timer(int n, uint8_t d) { s.timer[n] = d ? d * 128 : 1; }
    // clocks for a byte on the line
    int byteTime(double clock) const
    {
        static const int bauds[7] = { 110, 150, 300, 1200, 2400, 4800, 9600 };
        int b = 0; for (int i = 0; i < 7; i++) if (s.rr >> i & 1) b = bauds[i];
        if (s.cmd & 0x10) b *= 8;
        return b ? int(clock * 10 / b) : 0;
    }
    void received(uint8_t d) { if (s.sta & 8) s.sta |= 2; s.rb = d; s.sta |= 8; raise(0x10); }
    void sens() { raise(4); }
    void xi7(int v) { if (s.cmd & 4 && !s.xi7 && v) raise(0x80); s.xi7 = uint8_t(v); }
    void raise(uint8_t m) { s.irq |= m; }
    void tick(int n)
    {
        static const uint8_t bit[5] = { 1, 2, 8, 0x40, 0x80 };
        for (int i = 0; i < 5; i++) if (s.timer[i] > 0 && (s.timer[i] -= n) <= 0) { s.timer[i] = 0; if (i < 4 || !(s.cmd & 4)) raise(bit[i]); }
    }
    // the interrupt that's first in line: its number, or -1
    int pending() const { int p = s.irq & s.mask; if (!p) return -1; int i = 0; while (!(p >> i & 1)) i++; return i; }
    bool line() const { return s.cmd & 8 && pending() >= 0; }
    static uint8_t rst(int n) { return uint8_t(0xc7 | n << 3); }
    void taken(int n) { s.irq &= uint8_t(~(1 << n)); }
};
