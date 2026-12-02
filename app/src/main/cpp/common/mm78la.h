// PocketPlug - Rockwell MM78LA (PPS-4/1 family) MCU
// SPDX-License-Identifier: BSD-3-Clause
//
// Port of MAME's cpu/pps41 (hap; BSD-3-Clause), the MM76 -> MM78 -> MM78LA
// chain folded into one class: 2 KB ROM, 128 x 4 RAM, the LFSR program
// counter with its subroutine pages, TR-prefixed long transfers, the delayed
// RAM address / carry quirks, TAB, the 12 D pins and 14 RO pins, the output
// PLA (a 16-entry table loaded from MAME's Berkeley .pla file) and the tone
// generator / speaker. No serial I/O (the LA has none).

#pragma once
#include <cstdint>
#include <string>

class MM78LA {
public:
    struct Host {
        virtual ~Host() = default;
        virtual uint8_t readP() = 0;
        virtual uint16_t readD() { return 0; }
        virtual void writeD(uint16_t d) = 0;
        virtual uint16_t readR() { return 0; }
        virtual void writeR(uint16_t r) = 0;
        virtual void writeSpk(uint8_t level) = 0;   // 0-3
    };

    struct State {
        uint16_t pc, prevPc;
        uint8_t op, prevOp, prev2Op, prev3Op;
        uint16_t stack[2];
        uint8_t a, b, prevB, prev2B, ramAddr, ramDelay, sag;
        uint8_t c, prevC, cIn, cDelay, x, skip, skipCount, s;
        uint16_t dOutput, rOutput;
        uint8_t intLine[2], intFF[2];
        uint8_t toneOn, toneFreq, toneCount, spkOutput, iosState;
        uint8_t ram[128];
    } s{};

    explicit MM78LA(Host* h) : m_h(h) {}
    void setRom(const uint8_t* rom, size_t n);
    bool setPla(const std::string& text);          // MAME's .pla (Berkeley) file
    void reset();
    int run(int cycles);                            // returns cycles run

private:
    Host* m_h;
    uint8_t m_rom[0x800] = {};
    uint32_t m_pla[16] = {};
    int m_icount = 0;

    static bool isTr(uint8_t op) { return (op & 0xf0) == 0x30; }
    static bool isEob(uint8_t op) { return (op & 0xf8) == 0x08; }
    static bool isLb(uint8_t op) { return (op & 0xf0) == 0x10; }
    static bool isLai(uint8_t op) { return (op & 0xf0) == 0x40; }
    uint8_t ramR() const { return s.ram[s.ramAddr & 0x7f] & 0xf; }
    void ramW(uint8_t d) { s.ram[s.ramAddr & 0x7f] = d & 0xf; }
    void cycle();
    void incPc();
    void popPc();
    void pushPc();
    void toggleSpeaker();
    void executeOne();
    void opX();
    void opAc();
    void opTl();
    void opTml();
};
