// PocketPlug - the HP Series 80's floppy drives: an HP 82937A HP-IB card with its own 8049, and a dual HP 9121 drive on the bus
// SPDX-License-Identifier: BSD-3-Clause
//
// The card after MAME's bus/hp80_io/82937.cpp and machine/1mb5.cpp (F. Ulivi; BSD-3-Clause). The drive is written for PocketPlug after
// HP's Amigo command set: what it is asked to do is done at once, without a processor of its own.
#pragma once
#include <algorithm>
#include <cstdint>
#include <string>
#include <vector>
#include "../../common/mcs48.h"

// the drive at address 0: units 0 and 1
class AmigoDrive {
public:
    static constexpr int SECTORS = 16, HEADS = 2;
    std::vector<uint8_t> disk[2];
    bool dirty[2] = {};
    // the lines, 1 = not pulled
    struct Lines { uint8_t dio = 0xff, dav = 1, nrfd = 1, ndac = 1, eoi = 1, atn = 1, ifc = 1; };
    Lines out;
    void step(const Lines& host);
    void reset() { s = State(); out = Lines(); }
    struct State {
        uint8_t phase, listen, talk, last, sec, state, dsj, unit, head, sector, poll, eoi, full;
        uint16_t cyl; int32_t in, at, have, lamp;
        uint8_t status[4], buf[258], got[258];
    } s {};
private:
    void command(uint8_t c);
    void data(uint8_t d, bool end);
    void execute();
    void answer();
    void status();
    bool seekOk() const { return s.unit < 2 && size_t(place() + 1) * 256 <= disk[s.unit].size(); }
    int place() const { return (s.cyl * HEADS + s.head) * SECTORS + s.sector; }
    void next() { if (++s.sector >= SECTORS) { s.sector = 0; if (++s.head >= HEADS) { s.head = 0; s.cyl++; } } }
    void fail(uint8_t why) { s.dsj = 1; s.status[0] = why; }
};

class Hp82937 : public Mcs48::Bus {
public:
    Hp82937() : m_mcu(this, m_rom, 0x800, 128) {}
    void rom(const std::vector<uint8_t>& d) { std::copy_n(d.begin(), 0x800, m_rom); present = true; }
    bool present = false;
    AmigoDrive drive;
    uint8_t read(int reg);
    void write(int reg, uint8_t d);
    void reset();
    void inten() { hold(false); }
    void clearService() { x.service = 0; }
    bool irq() const { return x.service; }
    bool halt() const { return x.halt; }
    void step(int cycles);

    uint8_t mcsProgram(uint16_t a) override { return m_rom[a & 0x7ff]; }
    uint8_t mcsExtRead(uint8_t a) override;
    void mcsExtWrite(uint8_t a, uint8_t d) override;
    uint8_t mcsPortRead(int port) override;
    void mcsPortWrite(int, uint8_t) override { lines(); }
    int mcsTest(int t) override { return t ? x.cint : x.iatn; }

    struct State { uint8_t sr, cr, ib, ob, ibf, obf, hlten, service, cint, reset, halt, latch, iatn, talker, dioOut; int32_t left; } x {};
    Mcs48& mcu() { return m_mcu; }
private:
    void hold(bool on);
    void halting() { x.halt = x.hlten && x.obf && !x.ibf; }
    void lines();
    uint8_t m_rom[0x800] {};
    Mcs48 m_mcu;
    AmigoDrive::Lines m_host;
};
