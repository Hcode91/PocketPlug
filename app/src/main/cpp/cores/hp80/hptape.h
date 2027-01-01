// PocketPlug - the HP-85's tape drive: DC100 cartridges and the 1MA6 controller
// SPDX-License-Identifier: BSD-3-Clause
//
// Written after MAME's machine/1ma6.cpp, machine/hp_dc100_tape.cpp and formats/hti_tape.cpp (F. Ulivi; BSD-3-Clause), and it
// reads and writes their .hti files: two tracks, each a list of 16 bit words with their places on the tape.
#pragma once
#include <cstdint>
#include <map>
#include <string>
#include <vector>

class HpTape {
public:
    static bool isImage(const std::vector<uint8_t>& d);
    bool take(const std::vector<uint8_t>& d);
    std::vector<uint8_t> image() const;
    void blank() { m_track[0].clear(); m_track[1].clear(); }
    void insert(bool in, bool locked);

    uint8_t read(int reg);
    void write(int reg, uint8_t d);
    void step(int cycles);
    void reset();
    bool moving() const { return s.speed != 0 || s.set != 0; }
    int percent() const { return int(s.pos * 100 / LENGTH); }

    bool dirty = false;
    struct State {
        double pos, speed, set;
        int32_t rwPos, gap, next, key;
        uint16_t word;
        uint8_t data, status, control, shift, cmd, op, track, in, locked, reading, accel, stopped;
        int8_t bit, idx;
    } s {};

private:
    using Pos = int32_t;
    static constexpr Pos INCH = 968 * 1024, LENGTH = 1824 * INCH, TICK = INCH / 32, ZERO = 619, ONE = 1083, NONE = -1;
    static constexpr double HZ = 613000, SLOW = 10.0 * INCH / HZ, FAST = 60.0 * INCH / HZ, GO = 2.0 * INCH / HZ, ACCEL = 1200.0 * INCH / HZ / HZ;
    enum Op : uint8_t { IDLE, READ, WRITE, ERASE };
    enum Cmd : uint8_t { C_IDLE, C_STOPPING, C_STARTING, C_MOVE, C_RD_SYNC, C_RD, C_WR_SYNC, C_WR_PRE, C_WR, C_GAP };
    using Track = std::map<Pos, uint16_t>;

    static Pos bitLength(bool b) { return b ? ONE : ZERO; }
    static Pos wordLength(uint16_t w);
    bool forward() const { return s.speed == 0 ? s.set >= 0 : s.speed > 0; }
    Track& track() { return m_track[s.track]; }
    Track::iterator at(Track& t, Pos p) const;                 // the first word that ends after p
    void setOp(Op op);
    void stopOp();
    void loadWord();
    void storeWord();
    void motion();
    void bitRead(bool b);
    bool bitWrite();
    bool gapHere();
    void loadByte() { s.idx = 7; s.shift = s.data; s.status |= 0x80; }

    Track m_track[2];
};
