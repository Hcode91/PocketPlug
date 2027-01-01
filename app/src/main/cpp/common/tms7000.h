// PocketPlug - Texas Instruments TMS7020, TMS7040, TMS7041 and TMS7042 8-bit microcontrollers: port of MAME's cpu/tms7000
// license:BSD-3-Clause
// copyright-holders:hap, Tim Lindner
#pragma once
#include <cstdint>
#include <cstring>

class Tms7000 {
public:
    enum { INT1 = 0, INT3 = 1 };
    // rom: the last romSize bytes of the address space; ram 128 or 256 bytes; two: the 70x1 / 70x2 with ports A-D and a second timer;
    // divide: 2 or 4 oscillator clocks a cycle; lvdp: the Exelvision EXL 100's own instruction D7
    void init(const uint8_t* rom, uint32_t romSize, int ram, bool two, int divide, bool lvdp);
    void reset();
    void step();                                 // one instruction, or a few cycles asleep
    void line(int which, bool on);
    void hold() { s.held = true; line(INT1, true); }     // INT1 stays up until it's taken
    uint64_t cycles() const { return s.cyc - uint64_t(m_icount); }
    uint16_t pc() const { return m_pc; }

    void* user = nullptr;
    uint8_t (*read)(void*, uint16_t) = nullptr;
    void (*write)(void*, uint16_t, uint8_t) = nullptr;
    uint8_t (*portIn)(void*, int) = nullptr;
    void (*portOut)(void*, int, uint8_t) = nullptr;

    struct State {
        uint8_t ram[256];
        uint64_t cyc, due[2];
        bool irq[2], idle, held;
        uint16_t pc; uint8_t sp, sr, io[3], data[2], control[2], latch[4], ddr[4];
        int32_t decrementer[2], prescaler[2]; uint16_t capture[2];
    } s {};

private:
    typedef int (Tms7000::*op_func)(uint8_t param1, uint8_t param2);
    enum { SR_C = 0x80, SR_N = 0x40, SR_Z = 0x20, SR_I = 0x10 };
    static constexpr int TMS7000_INT1_LINE = 0, TMS7000_INT3_LINE = 1;
    uint16_t& m_pc = s.pc; uint8_t &m_sp = s.sp, &m_sr = s.sr;
    uint8_t (&m_io_control)[3] = s.io; bool (&m_irq_state)[2] = s.irq; bool& m_idle_state = s.idle;
    int m_icount = 0;
    const uint8_t* m_rom = nullptr; uint32_t m_romSize = 0; int m_ram = 128, m_divide = 2; bool m_two = false, m_lvdp = false;

    uint8_t rd(uint16_t a);
    void wr(uint16_t a, uint8_t d);
    uint8_t pfr(int a);
    void pfw(int a, uint8_t d);
    void do_interrupt(int irqline);
    void timerReload(int t);
    void timerRun(int t);
    void timerLow(int t);

    uint8_t read_r8(uint8_t a) { return rd(a); }
    void write_r8(uint8_t a, uint8_t d) { wr(a, d); }
    uint16_t read_r16(uint8_t a) { return uint16_t(rd((a - 1) & 0xff) << 8 | rd(a)); }
    void write_r16(uint8_t a, uint16_t d) { wr((a - 1) & 0xff, uint8_t(d >> 8)); wr(a, uint8_t(d)); }
    uint8_t read_p(uint8_t a) { return rd(uint16_t(0x100 + a)); }
    void write_p(uint8_t a, uint8_t d) { wr(uint16_t(0x100 + a), d); }
    uint8_t read_mem8(uint16_t a) { return rd(a); }
    void write_mem8(uint16_t a, uint8_t d) { wr(a, d); }
    uint16_t read_mem16(uint16_t a) { uint8_t h = rd(a); return uint16_t(h << 8 | rd(uint16_t(a + 1))); }
    void write_mem16(uint16_t a, uint16_t d) { wr(a, uint8_t(d >> 8)); wr(uint16_t(a + 1), uint8_t(d)); }
    uint8_t imm8() { return rd(m_pc++); }
    uint16_t imm16() { uint8_t h = rd(m_pc++); return uint16_t(h << 8 | rd(m_pc++)); }
    uint8_t pull8() { return rd(m_sp--); }
    void push8(uint8_t d) { wr(++m_sp, d); }
    uint16_t pull16() { uint8_t l = rd(m_sp--); return uint16_t(l | rd(m_sp--) << 8); }
    void push16(uint16_t d) { wr(++m_sp, uint8_t(d >> 8)); wr(++m_sp, uint8_t(d)); }

    void am_a(op_func op);
    void am_a2a(op_func op);
    void am_a2b(op_func op);
    void am_a2p(op_func op);
    void am_a2r(op_func op);
    void am_b(op_func op);
    void am_b2a(op_func op);
    void am_b2b(op_func op);
    void am_b2p(op_func op);
    void am_b2r(op_func op);
    void am_i2a(op_func op);
    void am_i2b(op_func op);
    void am_i2p(op_func op);
    void am_i2r(op_func op);
    void am_p2a(op_func op);
    void am_p2b(op_func op);
    void am_r(op_func op);
    void am_r2a(op_func op);
    void am_r2b(op_func op);
    void am_r2r(op_func op);
    int op_adc(uint8_t, uint8_t);
    int op_add(uint8_t, uint8_t);
    int op_and(uint8_t, uint8_t);
    int op_btjo(uint8_t, uint8_t);
    int op_btjz(uint8_t, uint8_t);
    int op_clr(uint8_t, uint8_t);
    int op_cmp(uint8_t, uint8_t);
    int op_dac(uint8_t, uint8_t);
    int op_dec(uint8_t, uint8_t);
    int op_djnz(uint8_t, uint8_t);
    int op_dsb(uint8_t, uint8_t);
    int op_inc(uint8_t, uint8_t);
    int op_inv(uint8_t, uint8_t);
    int op_mov(uint8_t, uint8_t);
    int op_mpy(uint8_t, uint8_t);
    int op_or(uint8_t, uint8_t);
    int op_rl(uint8_t, uint8_t);
    int op_rlc(uint8_t, uint8_t);
    int op_rr(uint8_t, uint8_t);
    int op_rrc(uint8_t, uint8_t);
    int op_sbb(uint8_t, uint8_t);
    int op_sub(uint8_t, uint8_t);
    int op_swap(uint8_t, uint8_t);
    int op_xchb(uint8_t, uint8_t);
    int op_xor(uint8_t, uint8_t);
    void flag_ext_interrupt(int extline);
    void check_interrupts();
    void execute_one(uint8_t op);
    void shortbranch(bool check);
    void jmp(bool check);
    void decd_a();
    void decd_b();
    void decd_r();
    void cmpa_dir();
    void cmpa_inx();
    void cmpa_ind();
    void lda_dir();
    void lda_inx();
    void lda_ind();
    void sta_dir();
    void sta_inx();
    void sta_ind();
    void movd_dir();
    void movd_inx();
    void movd_ind();
    void br_dir();
    void br_inx();
    void br_ind();
    void call_dir();
    void call_inx();
    void call_ind();
    void trap(uint8_t address);
    void reti();
    void rets();
    void pop_a();
    void pop_b();
    void pop_r();
    void pop_st();
    void push_a();
    void push_b();
    void push_r();
    void push_st();
    void nop();
    void idle();
    void dint();
    void eint();
    void ldsp();
    void stsp();
    void setc();
    void lvdp();
    void illegal(uint8_t op);
};
