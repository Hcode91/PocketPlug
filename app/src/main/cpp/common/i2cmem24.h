// PocketPlug - 24C02 / 24C08 / 24C16 / 24C256 serial EEPROMs (MAME devices/machine/i2cmem.cpp; BSD-3-Clause, smf)
// SPDX-License-Identifier: BSD-3-Clause

#pragma once
#include <cstdint>
#include <cstring>

template <int BYTES, int PAGEBYTES> struct I2cMem24 {
    static constexpr int SIZE = BYTES, PAGE = PAGEBYTES;
    uint8_t data[SIZE];
    uint8_t page[PAGE];
    uint8_t scl, sdaw, sdar, state, bits, shift, devsel, addresshigh;
    int byteaddr, pageOffset, pageWritten;
    I2cMem24() { std::memset(this, 0, sizeof(*this)); std::memset(data, 0xff, sizeof(data)); sdar = 1; }
    // what the chip drives on the data line
    int read() const { return (state == I2C_IDLE ? sdaw : sdar) & 1; }

    enum { I2C_IDLE, I2C_DEVSEL, I2C_ADDRHIGH, I2C_ADDRLOW, I2C_DATAIN, I2C_READSELACK, I2C_DATAOUT, I2C_RESET };

    void sda(int st)
    {
        auto& e = *this;
        st &= 1;
        if (e.sdaw == st) return;
        e.sdaw = uint8_t(st);
        if (e.scl && e.sdar) {
            if (e.sdaw) {
                if (e.pageWritten > 0) {
                    int mask = SIZE - 1;
                    int base = e.byteaddr & mask;
                    int root = base & ~(PAGE - 1);
                    for (int i = 0; i < e.pageWritten; i++)
                        e.data[(root | ((base + i) & (PAGE - 1))) & mask] = e.page[i];
                    e.pageWritten = 0;
                }
                e.state = I2C_IDLE;
            } else {
                e.state = I2C_DEVSEL;
                e.bits = 0;
            }
        }
    }

    void scl_(int st)
    {
        auto& e = *this;
        st &= 1;
        if (e.scl == st) return;
        e.scl = uint8_t(st);
        int mask = SIZE - 1;
        switch (e.state) {
        case I2C_DEVSEL: case I2C_ADDRHIGH: case I2C_ADDRLOW: case I2C_DATAIN:
            if (e.bits < 8) {
                if (e.scl) { e.shift = uint8_t((e.shift << 1) | e.sdaw); e.bits++; }
            } else if (e.scl) {
                e.bits++;
            } else if (e.bits == 8) {
                switch (e.state) {
                case I2C_DEVSEL: {
                    e.devsel = e.shift;
                    int amask = SIZE > 0x800 ? 0xfe : 0xfe & ~(mask >> 7);
                    if (e.devsel == 0) e.state = I2C_RESET;
                    else if ((e.devsel & amask) != (0xa0 & amask)) e.state = I2C_IDLE;
                    else if (!(e.devsel & 1)) e.state = SIZE > 0x800 ? I2C_ADDRHIGH : I2C_ADDRLOW;   // parts up to 2 KB: no high address byte
                    else e.state = I2C_READSELACK;
                    break; }
                case I2C_ADDRHIGH:
                    e.addresshigh = e.shift; e.state = I2C_ADDRLOW; break;
                case I2C_ADDRLOW:
                    e.byteaddr = SIZE > 0x800 ? ((e.addresshigh << 8) | e.shift) & mask : (e.shift | (((e.devsel & 0xfe) << 7) & mask));
                    e.pageOffset = 0; e.pageWritten = 0;
                    e.state = I2C_DATAIN;
                    break;
                case I2C_DATAIN:
                    e.page[e.pageOffset] = e.shift;
                    if (++e.pageOffset == PAGE) e.pageOffset = 0;
                    if (++e.pageWritten > PAGE) e.pageWritten = PAGE;
                    break;
                }
                if (e.state != I2C_IDLE) e.sdar = 0;
            } else {
                e.bits = 0;
                e.sdar = 1;
            }
            break;
        case I2C_READSELACK:
            e.bits = 0; e.state = I2C_DATAOUT;
            break;
        case I2C_DATAOUT:
            if (e.bits < 8) {
                if (e.scl) e.bits++;
                else {
                    if (e.bits == 0) { e.shift = e.data[e.byteaddr & mask]; e.byteaddr++; }
                    e.sdar = (e.shift >> 7) & 1;
                    e.shift = uint8_t(e.shift << 1);
                }
            } else {
                if (e.scl) { if (e.sdaw) e.state = I2C_IDLE; e.bits = 0; }
                else e.sdar = 1;
            }
            break;
        case I2C_RESET:
            if (e.scl) { if (e.bits > 8) { e.state = I2C_IDLE; e.sdar = 1; } e.bits++; }
            break;
        }
    }
};

using I2cMem24C02 = I2cMem24<0x100, 8>;
using I2cMem24C08 = I2cMem24<0x400, 16>;      // two address bits in the device select byte
using I2cMem24C16 = I2cMem24<0x800, 16>;      // three address bits there
using I2cMem24C256 = I2cMem24<0x8000, 64>;    // two address bytes
