// PocketPlug - the memory mascots of the Epoch mail computer
// SPDX-License-Identifier: BSD-3-Clause
//
// From MAME's bus/xavix/mailcot_mascot.cpp (MagikalUnicorn) and machine/i2cmem.cpp (smf), BSD-3-Clause.
// A mascot is a serial EEPROM with two identity straps; its size and the straps say which of twelve characters it is.
// Characters 0-3 have a 24C16, 4-7 a 24C128, 8-11 a 24C32 at address 4.
#pragma once
#include <cstdint>
#include <cstring>

struct XavixMascot {
    enum { IDLE, DEVICE, HIGH, LOW, WRITE, READ, TO_READ };
    uint8_t mem[0x4000], page[64];
    uint8_t scl, sda, out, state, bits, shift, written, offset, acking, nack;
    uint8_t who;              // 0 = nothing plugged in, else character + 1
    uint16_t addr;

    static int sizeOf(int character) { return character < 4 ? 0x800 : character < 8 ? 0x4000 : 0x1000; }
    int size() const { return sizeOf(who - 1); }
    int pageSize() const { return who <= 4 ? 16 : who <= 8 ? 64 : 32; }
    void bus(int nscl, int nsda) { scl = uint8_t(nscl); sda = uint8_t(nsda); out = 1; state = IDLE; bits = shift = written = offset = acking = nack = 0; }
    void plug(int w) { const uint8_t c = scl, d = sda; std::memset(static_cast<void*>(this), 0, sizeof(*this)); std::memset(mem, 0xff, sizeof(mem)); who = uint8_t(w); bus(c, d); }
    // what IO1 reads: the straps on bits 1 and 2, the data line on bit 5
    uint8_t port() const { return who ? uint8_t(((who - 1) & 3) << 1 | ((state == IDLE ? sda : out & sda) & 1) << 5) : 0x26; }

    void write(int nsda, int nscl)
    {
        if (scl && nscl == scl && sda != nsda) {
            if (!nsda) { state = DEVICE; bits = acking = 0; }
            else {
                if (state == WRITE) for (int i = 0; i < written; i++) mem[((addr & ~(pageSize() - 1)) | ((addr + i) & (pageSize() - 1))) & (size() - 1)] = page[i];
                state = IDLE;
            }
            written = 0; out = 1;
        }
        sda = uint8_t(nsda);
        if (nscl == scl) return;
        scl = uint8_t(nscl);
        if (!state || !who) return;
        if (scl) {
            if (state == READ) { if (bits == 9) nack = sda; }
            else if (!acking && bits < 8) { shift = uint8_t(shift << 1 | sda); bits++; }
            return;
        }
        auto send = [&] { shift = mem[addr++ & (size() - 1)]; out = shift >> 7; shift = uint8_t(shift << 1); bits = 1; };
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
            const bool small = who <= 4;      // one address byte, the rest in the device byte
            switch (state) {
            case DEVICE:
                if (small ? (shift & 0xf0) != 0xa0 : (shift & 0xfe) != (who > 8 ? 0xa4 : 0xa0)) { state = IDLE; out = 1; acking = 0; }
                else if (shift & 1) state = TO_READ;
                else if (small) { addr = uint16_t((shift & 0x0e) << 7); state = LOW; }
                else state = HIGH;
                break;
            case HIGH: addr = uint16_t(shift << 8); state = LOW; break;
            case LOW: addr = uint16_t((addr & 0xff00) | shift); state = WRITE; written = offset = 0; break;
            case WRITE: page[offset] = shift; offset = uint8_t((offset + 1) & (pageSize() - 1)); if (written < pageSize()) written++; break;
            }
        }
    }
};
