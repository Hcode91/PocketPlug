// PocketPlug - Sharp LH5801 (port of MAME's cpu/lh5801, Peter Trauner)
// SPDX-License-Identifier: BSD-3-Clause
//
// The CPU of the Sharp PC-1500 and of the Computer Mah-jong Yakuman: 8 bits, two 64 KB address
// spaces (ME0 / ME1). Left to the host: the time its counter takes, and the PU speaker latch.

#pragma once
#include <cstdint>
#include <cstring>

class LH5801 {
public:
    struct Host {
        virtual ~Host() {}
        virtual uint8_t read(uint16_t a) = 0;
        virtual void write(uint16_t a, uint8_t d) = 0;
        virtual uint8_t readIo(uint16_t a) { (void)a; return 0; }
        virtual void writeIo(uint16_t a, uint8_t d) { (void)a; (void)d; }
        virtual uint8_t inPort() { return 0xff; }
        virtual void timerLoaded(int value) { (void)value; }     // AM0 / AM1
        virtual void speaker(int level) { (void)level; }         // SPU / RPU
    };
    explicit LH5801(Host* h) : m_host(h), m_program{h, false}, m_io{h, true} {}
    void reset();
    int run(int cycles);                    // returns the cycles spent (at least "cycles")
    void timerIrq() { s.irq[1] = 1; s.idle = 0; }

    union Pair { struct { uint8_t l, h; } b; struct { uint16_t l; } w; };
    struct State {
        Pair s, p, u, x, y;
        uint8_t t, a, bf, dp, pu, pv, idle, irq[3];
        int32_t tm;
        uint64_t total;
    } s;

private:
    struct Bus {
        Host* h; bool io;
        uint8_t read_byte(int a) { return io ? h->readIo(uint16_t(a)) : h->read(uint16_t(a)); }
        void write_byte(int a, uint8_t d) { if (io) h->writeIo(uint16_t(a), d); else h->write(uint16_t(a), d); }
    };
    void checkIrq();
    uint8_t op_add_generic(int left, int right, int carry);
    uint16_t op_readop_word();
    void op_adc(uint8_t data);
    void op_add_mem(Bus &space, int addr, uint8_t data);
    void op_adr(Pair *reg);
    void op_sbc(uint8_t data);
    void op_cpa(uint8_t a, uint8_t b);
    uint8_t op_decimaladd_generic(int left, int right, int carry);
    void op_dca(uint8_t data);
    void op_dcs(uint8_t data);
    void op_and(uint8_t data);
    void op_and_mem(Bus &space, int addr, uint8_t data);
    void op_bit(uint8_t a, uint8_t b);
    void op_eor(uint8_t data);
    void op_ora(uint8_t data);
    void op_ora_mem(Bus &space, int addr, uint8_t data);
    void op_lda(uint8_t data);
    void op_lde(Pair *reg);
    void op_sde(Pair *reg);
    void op_lin(Pair *reg);
    void op_sin(Pair *reg);
    void op_dec(uint8_t *adr);
    void op_inc(uint8_t *adr);
    void op_pop();
    void op_pop_word(Pair *reg);
    void op_rtn();
    void op_rti();
    void op_push(uint8_t data);
    void op_push_word(uint16_t data);
    void op_jmp(uint16_t adr);
    void op_branch_plus(int taken);
    void op_branch_minus(int taken);
    void op_lop();
    void op_sjp();
    void op_vector(int taken, int nr);
    void op_aex();
    void op_drl(Bus &space, int adr);
    void op_drr(Bus &space, int adr);
    void op_rol();
    void op_ror();
    void op_shl();
    void op_shr();
    void op_am(int value);
    void op_ita();
    void op_instruction_fd();
    void op_instruction();
    Host* m_host;
    Bus m_program, m_io;
    int m_icount = 0;
};
