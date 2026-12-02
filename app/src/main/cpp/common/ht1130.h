// PocketPlug - Holtek HT1130 / HT1190 4-bit LCD microcontrollers
// SPDX-License-Identifier: BSD-3-Clause
//
// Port of MAME's devices/cpu/ht1130 (David Haywood; BSD-3-Clause): the
// instruction set, the 8-bit timer, HALT with the external wake-up line, the
// melody generator (a note ROM read through a 7-bit LFSR divider) and the LCD
// segment RAM. One machine cycle per cycle() as in MAME; the tone generator
// runs at the same rate, one square-wave sample per cycle.

#pragma once
#include <cstdint>
#include <cstddef>
#include <vector>

class Ht1130 {
public:
    struct Bus {
        virtual ~Bus() = default;
        virtual uint8_t htPort(int which) = 0;          // 0 = PM, 1 = PS, 2 = PP (4 bits, active low)
        virtual void htPA(uint8_t) {}
        virtual void htTone(int level) = 0;              // 0 / 1, changes only
    };

    Ht1130(Bus* bus, bool ht1190);
    void setRom(const uint8_t* rom) { m_rom = rom; }
    void setMelody(const uint8_t* rom, size_t size) { m_melody = rom; m_melodySize = size; }
    void reset();
    // runs one instruction (or one idle cycle while halted); returns machine cycles used
    int step();
    void wakeLine(int state) { if (state && !m_wakeline) m_inhalt = 0; m_wakeline = uint8_t(state); }
    bool halted() const { return m_inhalt; }
    // LCD: is COM com / SEG seg lit (the HT1190's 8 x 40 or the HT1130's 4 x 32)
    bool seg(int com, int seg) const;

    // state (saved by the core)
    uint32_t m_pc = 0;
    uint8_t m_regs[5] = {}, m_acc = 0, m_carry = 0, m_irqen = 0, m_timer_en = 0, m_inhalt = 0, m_wakeline = 0, m_timerover = 0;
    uint16_t m_timer = 0, m_stackaddr = 0;
    uint8_t m_stackcarry = 0;
    uint8_t m_ram[0x100] = {};
    bool m_sound_on = false, m_sound_repeat = false;
    uint8_t m_sound_channel = 0, m_note_counter = 0, m_sound_freq_div = 64;
    uint32_t m_sound_clock_counter = 0, m_sound_pos = 0, m_sound_rand = 1;
    int32_t m_sound_signal = 0;
    int m_toneOut = 0;
    void saveTo(std::vector<uint8_t>& out) const;
    bool loadFrom(const uint8_t*& p, const uint8_t* end);

private:
    void doOp();
    void cycle();
    uint8_t fetch();
    void toneTick();
    uint8_t dataRead(uint8_t a) const;
    void dataWrite(uint8_t a, uint8_t d);
    void setreg(uint8_t w, uint8_t d) { m_regs[w] = d & 0xf; }
    uint8_t getreg(uint8_t w) const { return m_regs[w] & 0xf; }
    void setacc(uint8_t d) { m_acc = d & 0xf; }
    uint8_t getacc() const { return m_acc & 0xf; }
    void setcarry() { m_carry = 1; }
    void clearcarry() { m_carry = 0; }
    uint8_t getcarry() const { return m_carry & 1; }
    void settimer(uint8_t d) { m_timer = d; }
    void settimer_upper(uint8_t d) { m_timer = uint16_t((m_timer & 0xf) | (d & 0xf) << 4); }
    void settimer_lower(uint8_t d) { m_timer = uint16_t((m_timer & 0xf0) | (d & 0xf)); }
    uint8_t gettimer_upper() const { return (m_timer >> 4) & 0xf; }
    uint8_t gettimer_lower() const { return m_timer & 0xf; }
    uint8_t getr1r0() const { return uint8_t(getreg(1) << 4 | getreg(0)); }
    uint8_t getr1r0_data() const { return dataRead(getr1r0()) & 0xf; }
    void setr1r0_data(uint8_t d) { dataWrite(getr1r0(), d & 0xf); }
    uint8_t getr3r2() const { return uint8_t(getreg(3) << 4 | getreg(2)); }
    uint8_t getr3r2_data() const { return dataRead(getr3r2()) & 0xf; }
    void setr3r2_data(uint8_t d) { dataWrite(getr3r2(), d & 0xf); }

    Bus* m_bus;
    bool m_1190;
    const uint8_t* m_rom = nullptr;
    const uint8_t* m_melody = nullptr;
    size_t m_melodySize = 0;
    int m_icount = 0;
    uint8_t m_lfsr2div[128] = {};
};
