// PocketPlug - the keyboard side of the XaviX "Piano PC"
// SPDX-License-Identifier: BSD-3-Clause
//
// Ported from MAME's tvgames/xavix_io_suprtvpc_controller.cpp and xavix_io_ntpj_piano.cpp (MagikalUnicorn), BSD-3-Clause.
// One small controller reads the typing keys, two hand controls and a clock, and sends each change over a line the console clocks
// (I/O event 2); another sends the 24 piano keys as one word (I/O event 1). A 24C64 keeps the owner's things.
#pragma once
#include <cstdint>
#include <cstring>
#include <ctime>

struct XavixPiano {
    enum { IDLE, DEVICE, HIGH, LOW, WRITE, READ, TO_READ };
    uint8_t mem[0x2000], page[32];
    uint8_t scl, sda, out, state, bits, shift, written, offset, acking, nack;
    uint16_t addr;
    // the keyboard's controller
    uint8_t head, count, pads[2], clock, link, sending, host, hostBits, left, data;
    uint16_t queue[128], word;
    uint32_t hostWord, stamp;
    uint64_t keys;
    // the piano
    uint32_t notes;
    uint8_t pianoClock, pianoBit, pianoData, scanning;
    int32_t event[2];         // CPU cycles until the piano's and the keyboard's event, 0 = none
    int32_t ahead;            // the clock as its owner set it, seconds from the phone's

    static constexpr int SOON = 430;    // 10 us

    void reset()
    {
        uint8_t keep[sizeof(mem)]; std::memcpy(keep, mem, sizeof(mem));
        const int32_t a = ahead;
        std::memset(static_cast<void*>(this), 0, sizeof(*this));
        std::memcpy(mem, keep, sizeof(mem)); ahead = a;
        sda = out = 1; pads[0] = pads[1] = 0xff; stamp = ~0u;
    }

    void i2c(int nscl, int nsda)
    {
        if (scl && nscl && sda != nsda) {
            if (!nsda) { state = DEVICE; bits = acking = 0; }
            else { for (int i = 0; i < written; i++) mem[((addr & ~31) | ((addr + i) & 31)) & 0x1fff] = page[i]; state = IDLE; }
            written = 0; out = 1;
        }
        sda = uint8_t(nsda);
        if (nscl == scl) return;
        scl = uint8_t(nscl);
        if (!state) return;
        if (scl) {
            if (state == READ) { if (bits == 9) nack = sda; }
            else if (!acking && bits < 8) { shift = uint8_t(shift << 1 | sda); bits++; }
            return;
        }
        auto send = [&] { shift = mem[addr++ & 0x1fff]; out = shift >> 7; shift = uint8_t(shift << 1); bits = 1; };
        if (state == READ) {
            if (bits < 8) { out = shift >> 7; shift = uint8_t(shift << 1); bits++; }
            else if (bits == 8) { out = 1; bits = 9; }
            else if (nack) { state = IDLE; out = 1; }
            else send();
        } else if (acking) {
            acking = bits = 0; out = 1;
            if (state == TO_READ) { state = READ; send(); }
        } else if (bits == 8) {
            acking = 1; out = 0;
            switch (state) {
            case DEVICE: if ((shift & 0xfe) != 0xa0) { state = IDLE; out = 1; } else state = shift & 1 ? TO_READ : HIGH; break;
            case HIGH: addr = uint16_t(shift << 8 | (addr & 0xff)); state = LOW; break;
            case LOW: addr = uint16_t((addr & 0xff00) | shift); state = WRITE; written = offset = 0; break;
            case WRITE: page[offset] = shift; offset = (offset + 1) & 31; if (written < 32) written++; break;
            }
        }
    }

    uint32_t now() const
    {
        const time_t t = time(nullptr) + ahead; struct tm b; localtime_r(&t, &b);
        return uint32_t(b.tm_sec < 60 ? b.tm_sec : 59) | uint32_t(b.tm_min) << 6 | uint32_t(b.tm_hour) << 12 | uint32_t(b.tm_mday) << 17 | uint32_t(b.tm_mon + 1) << 22 | uint32_t(b.tm_year - 100) << 26;
    }
    void setClock(uint32_t w)
    {
        struct tm b = {}; b.tm_sec = w & 63; b.tm_min = w >> 6 & 63; b.tm_hour = w >> 12 & 31; b.tm_mday = w >> 17 & 31; b.tm_mon = int(w >> 22 & 15) - 1; b.tm_year = 100 + int(w >> 26); b.tm_isdst = -1;
        if (b.tm_sec > 59 || b.tm_min > 59 || b.tm_hour > 23 || !b.tm_mday || b.tm_mon < 0 || b.tm_mon > 11) return;
        const time_t t = mktime(&b);
        if (t != time_t(-1)) ahead = int32_t(t - time(nullptr));
        stamp = ~0u;
    }
    bool report(int type, uint32_t d)
    {
        if (count >= 128) return false;
        queue[(head + count++) & 127] = uint16_t(type << 8 | (d & 0xff));
        return true;
    }
    // every picture: what has changed goes into the queue
    void scan(uint64_t k, uint8_t p1, uint8_t p2)
    {
        if (!link) return;
        const uint32_t t = now();
        if (t != stamp && count <= 124) { for (int i = 3; i >= 0; i--) report(i, t >> (i * 8)); stamp = t; }
        for (int i = 0; i < 64; i++) if (((k ^ keys) >> i & 1) && report(6, uint32_t(i | (k >> i & 1 ? 0x40 : 0)))) keys ^= uint64_t(1) << i;
        const uint8_t p[2] = { p1, p2 };
        for (int i = 0; i < 2; i++) if (p[i] != pads[i] && report(4 + i, p[i])) pads[i] = p[i];
    }
    // the console's two lines: the clock and whether it drives it, the data and whether it drives that
    void serial(int clk, bool on, int d, bool driven)
    {
        const bool starting = on && !link;
        if (link && !on) { event[1] = 0; head = count = left = data = sending = host = hostBits = 0; hostWord = 0; }
        link = on;
        if (starting) stamp = now();
        if (!on) { clock = uint8_t(clk); return; }
        const bool edge = clk != clock;
        if (driven) {
            if (!host && clk) { sending = left = data = 0; host = 1; hostBits = 0; hostWord = 0; event[1] = SOON; }
            else if (host && edge && hostBits < 32) { hostWord = hostWord << 1 | uint32_t(d); hostBits++; event[1] = SOON; }
        } else if (host) {
            if (hostBits == 32) setClock(hostWord);
            host = 0; event[1] = 0;
        } else if (sending && edge) {
            if (--left) { data = word >> (left - 1) & 1; event[1] = SOON; } else sending = data = 0;
        } else if (!sending && clk && edge && count) {
            static const uint8_t SIZE[8] = { 8, 8, 8, 8, 5, 5, 7, 8 };
            const uint16_t q = queue[head]; head = (head + 1) & 127; count--;
            const int n = SIZE[q >> 8 & 7];
            word = uint16_t((q >> 8) << n | (q & ((1 << n) - 1))); left = uint8_t(3 + n);
            data = word >> (left - 1) & 1; sending = 1; event[1] = SOON;
        }
        clock = uint8_t(clk);
    }
    void pianoLine(int clk, bool on, uint32_t held)
    {
        if (!on) { event[0] = 0; pianoBit = pianoData = scanning = 0; pianoClock = uint8_t(clk); return; }
        if (clk == pianoClock) return;
        if (!scanning) { notes = held; pianoBit = 0; pianoData = notes & 1; scanning = 1; event[0] = SOON; }
        else if (++pianoBit < 24) { pianoData = notes >> pianoBit & 1; event[0] = SOON; }
        else pianoData = scanning = 0;
        pianoClock = uint8_t(clk);
    }
};
