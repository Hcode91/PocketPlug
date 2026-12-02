// PocketPlug - Fairchild F8 CPU (3850; also the CPU half of the 3870)
// SPDX-License-Identifier: BSD-3-Clause
//
// Port of MAME's cpu/f8/f8.cpp (Juergen Buchmueller, Frank Palazzolo, hap and
// others; BSD-3-Clause): the ROMC-cycle interpreter with PC0 / PC1 / DC0 / DC1
// kept in the CPU (as MAME does), the 64-byte scratchpad, I/O through
// callbacks and the interrupt acknowledge cycle asking the host for a vector.
// Cycle counts are in clock ticks (short cycle 4, long cycle 6).

#pragma once
#include <cstdint>

class F8 {
public:
    typedef uint8_t u8; typedef uint16_t u16; typedef int8_t s8;
    void* ctx = nullptr;
    u8 (*memRd)(void* ctx, u16 a) = nullptr;
    void (*memWr)(void* ctx, u16 a, u8 d) = nullptr;
    u8 (*portRd)(void* ctx, u8 port) = nullptr;
    void (*portWr)(void* ctx, u8 port, u8 d) = nullptr;
    u16 (*intCycle)(void* ctx) = nullptr;       // interrupt acknowledge: the vector

    struct State {
        u16 pc0, pc1, dc0, dc1;
        u8 a, w, is, dbus, io;
        u16 irqVector;
        u8 irqRequest;
        u8 r[64];
    };

    void reset();
    int run(int cycles);                        // returns cycles run
    void setIrq(bool on) { m_irq_request = on; }
    void saveTo(State& s) const;
    void loadFrom(const State& s);

private:
    u8 rd(u16 a) { return memRd(ctx, a); }
    void wr(u16 a, u8 d) { if (memWr) memWr(ctx, a, d); }
    u8 ioRd(u8 p) { return portRd ? portRd(ctx, p) : 0; }
    void ioWr(u8 p, u8 d) { if (portWr) portWr(ctx, p, d); }
    u16 intAck() { return intCycle ? intCycle(ctx) : 0; }

    int m_icount = 0;
    u16 m_pc0 = 0, m_pc1 = 0, m_dc0 = 0, m_dc1 = 0;
    u8 m_a = 0, m_w = 0, m_is = 0, m_dbus = 0, m_io = 0;
    u16 m_irq_vector = 0;
    int m_irq_request = 0;
    u8 m_r[64] = {};

    void CLR_OZCS();
    void SET_SZ(u8 n);
    u8 do_add(u8 n, u8 m, u8 c = 0);
    u8 do_add_decimal(u8 augend, u8 addend);
    void ROMC_00(int insttim);
    void ROMC_01();
    void ROMC_02();
    void ROMC_03(int insttim);
    void ROMC_04();
    void ROMC_05();
    void ROMC_06();
    void ROMC_07();
    void ROMC_08();
    void ROMC_09();
    void ROMC_0A();
    void ROMC_0B();
    void ROMC_0C();
    void ROMC_0D();
    void ROMC_0E();
    void ROMC_0F();
    void ROMC_10();
    void ROMC_11();
    void ROMC_12();
    void ROMC_13();
    void ROMC_14();
    void ROMC_15();
    void ROMC_16();
    void ROMC_17();
    void ROMC_18();
    void ROMC_19();
    void ROMC_1A();
    void ROMC_1B();
    void ROMC_1C(int insttim);
    void ROMC_1D();
    void ROMC_1E();
    void ROMC_1F();
    void illegal();
    void f8_lr_a_ku();
    void f8_lr_a_kl();
    void f8_lr_a_qu();
    void f8_lr_a_ql();
    void f8_lr_ku_a();
    void f8_lr_kl_a();
    void f8_lr_qu_a();
    void f8_lr_ql_a();
    void f8_lr_k_p();
    void f8_lr_p_k();
    void f8_lr_a_is();
    void f8_lr_is_a();
    void f8_pk();
    void f8_lr_p0_q();
    void f8_lr_q_dc();
    void f8_lr_dc_q();
    void f8_lr_dc_h();
    void f8_lr_h_dc();
    void f8_sr_1();
    void f8_sl_1();
    void f8_sr_4();
    void f8_sl_4();
    void f8_lm();
    void f8_st();
    void f8_com();
    void f8_lnk();
    void f8_di();
    void f8_ei();
    void f8_pop();
    void f8_lr_w_j();
    void f8_lr_j_w();
    void f8_inc();
    void f8_li();
    void f8_ni();
    void f8_oi();
    void f8_xi();
    void f8_ai();
    void f8_ci();
    void f8_in();
    void f8_out();
    void f8_pi();
    void f8_jmp();
    void f8_dci();
    void f8_nop();
    void f8_xdc();
    void f8_ds_r(int r);
    void f8_ds_isar();
    void f8_ds_isar_i();
    void f8_ds_isar_d();
    void f8_lr_a_r(int r);
    void f8_lr_a_isar();
    void f8_lr_a_isar_i();
    void f8_lr_a_isar_d();
    void f8_lr_r_a(int r);
    void f8_lr_isar_a();
    void f8_lr_isar_i_a();
    void f8_lr_isar_d_a();
    void f8_lisu(int e);
    void f8_lisl(int e);
    void f8_lis(int i);
    void f8_bt(int e);
    void f8_am();
    void f8_amd();
    void f8_nm();
    void f8_om();
    void f8_xm();
    void f8_cm();
    void f8_adc();
    void f8_br7();
    void f8_bf(int t);
    void f8_ins_0(int n);
    void f8_ins_1(int n);
    void f8_outs_0(int n);
    void f8_outs_1(int n);
    void f8_as(int r);
    void f8_as_isar();
    void f8_as_isar_i();
    void f8_as_isar_d();
    void f8_asd(int r);
    void f8_asd_isar();
    void f8_asd_isar_i();
    void f8_asd_isar_d();
    void f8_xs(int r);
    void f8_xs_isar();
    void f8_xs_isar_i();
    void f8_xs_isar_d();
    void f8_ns(int r);
    void f8_ns_isar();
    void f8_ns_isar_i();
    void f8_ns_isar_d();
};
