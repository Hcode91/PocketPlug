// PocketPlug - Heathkit H11 (1977): the computer board, its console and its disk drives
// SPDX-License-Identifier: BSD-3-Clause
//
// PocketPlug's own, after DEC's "Microcomputer Processors" handbook and the RX01/RX02 manuals:
//   DEC's LSI-11 (KD11-F) with the extended and floating instructions (KEV11), 28K words, the console debugger in its
//   microcode (ODT: "@"), a serial console at 177560, the 60 Hz line clock with its switch at 177546, and floppy drives at 177170: the H27's
//   (RX01, 256 KB) or, for disks of double density, RX02. The bootstrap at 173000 is done here, without a ROM.
#pragma once
#include <cstdint>
#include <string>
#include <vector>

class Lsi11 {
public:
    struct Disk { std::vector<uint8_t> data; bool dirty = false; };     // sectors as they lie on the disk, tracks of 26
    static constexpr int TRACKS = 77, SECTORS = 26;

    void reset();
    void boot();                            // from drive 0
    int step();                             // cycles of a 2.048 MHz clock
    void tick() { s.clock = s.line; }       // the mains
    // the console line
    bool sendReady() const { return s.sent; }
    uint8_t send() { s.sent = 0; return s.xbuf; }
    void sendDone() { s.xdone = 1; if (s.xcsr & 0x40) s.xirq = 1; }
    void receive(uint8_t c) { s.rbuf = c; s.rdone = 1; if (s.rcsr & 0x40) s.rirq = 1; }
    bool full() const { return s.rdone; }
    bool idle() const { return s.odt && s.odtIn; }
    int busy() const { return s.lamp; }
    void quiet() { if (s.lamp) s.lamp--; }

    static bool take(std::vector<uint8_t> in, Disk& out);               // .dsk or .img of 256 or 512 KB
    Disk disk[2];

    struct State {
        uint16_t r[8]; uint8_t ps, wait, odt, odtIn, clock, line;
        uint8_t ram[0xe000];
        // console
        uint8_t rbuf, xbuf, rdone, xdone, rcsr, xcsr, rirq, xirq, sent;
        // ODT
        uint16_t open, value; uint8_t digits, opened, reg, outN, outAt; char out[40];
        // floppy
        uint16_t cs, es, db, wc, ba; uint8_t fn, unit, phase, track, sector, dirq, lamp, two; int32_t due; uint16_t at; uint8_t buf[256];
    } s {};

private:
    struct Fault { int vector; };
    uint16_t rd(uint16_t a); void wr(uint16_t a, uint16_t d);
    uint8_t rdb(uint16_t a); void wrb(uint16_t a, uint8_t d);
    uint16_t device(uint16_t a); void device(uint16_t a, uint16_t d, int lane);     // lane: 3 a word, 1 and 2 its halves
    void trap(int vector);
    bool interrupt();
    uint16_t address(int mode, int reg, bool byte);
    uint16_t fetch() { const uint16_t v = rd(s.r[7]); s.r[7] = uint16_t(s.r[7] + 2); return v; }
    void execute(uint16_t op);
    void floating(uint16_t op);
    void odt(); void say(const std::string& t); std::string octal(uint16_t v) const;
    void floppy(uint16_t cs); void done(uint16_t error = 0); void feed(uint16_t d);
    int m_cost = 0;
};
