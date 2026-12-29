// PocketPlug - National Semiconductor COP420 microcontroller
// SPDX-License-Identifier: BSD-3-Clause
//
// Port of MAME's devices/cpu/cop400 (Curt Coder; BSD-3-Clause), the COP420
// configuration: 1 KB ROM, 64 x 4 RAM, ports G / D / L / IN, SI / SO / SK,
// the 3-level stack, the 10-bit timer (T counts every 4 instruction cycles)
// and the IN-line latches (INIL). The opcode bodies and tables are MAME's.
// One step() = one instruction cycle.

#pragma once
#include <cstdint>
#include <cstring>

class Cop420 {
public:
    struct Bus {
        virtual ~Bus() = default;
        virtual uint8_t copReadL() { return 0; }
        virtual uint8_t copReadG() { return 0; }
        virtual uint8_t copReadIn() { return 0; }
        virtual int copReadSi() { return 0; }
        virtual void copWriteL(uint8_t) {}
        virtual void copWriteG(uint8_t) {}
        virtual void copWriteD(uint8_t) {}
        virtual void copWriteSo(int) {}
        virtual void copWriteSk(int) {}
    };

    // big: a COP444L / COP404L (2 KB of ROM, 128 x 4 bits of RAM and the XABR instruction)
    // small: a COP410L / COP411L (512 bytes of ROM, 32 x 4 bits of RAM, two levels of stack, no IN pins; its instructions are a part of the COP420's)
    struct Small {};
    Cop420(Bus* bus, const uint8_t* rom, Small) : m_bus(bus), m_rom(rom), m_pcMask(0x1ff), m_ramMask(0x37), m_featuremask(1) { std::memset(&st, 0, sizeof(st)); st.opcode = 0x44; }
    Cop420(Bus* bus, const uint8_t* rom, bool big = false)
        : m_bus(bus), m_rom(rom), m_pcMask(big ? 0x7ff : 0x3ff), m_ramMask(big ? 0x7f : 0x3f), m_featuremask(big ? 4 : 2) { std::memset(&st, 0, sizeof(st)); st.opcode = 0x44; }
    void reset();
    void step();

    struct State {
        uint16_t pc, prevpc, sa, sb, sc;
        uint8_t a, b, c, en, g, q, sio, skl, t_lo;
        uint16_t t;
        uint8_t sktLatch, il, in[4], si, soOut, skOut, lOut;
        uint8_t skip, skipLbi, lastSkip, halt, idle, opcode, secondByte;
        uint8_t cnt4;
        uint8_t ram[128];      // the last field: a COP420 saves only the first 64
    } st;

private:
    typedef void (Cop420::*Op)(uint8_t operand);
    static const Op COP420_OPCODE_23_MAP[256];
    static const Op COP420_OPCODE_33_MAP[256];
    static const Op COP420_OPCODE_MAP[256];
    void add(uint8_t operand);
    void adt(uint8_t operand);
    void aisc(uint8_t operand);
    void asc(uint8_t operand);
    void cab(uint8_t operand);
    void camq(uint8_t operand);
    void camt(uint8_t operand);
    void casc(uint8_t operand);
    void cba(uint8_t operand);
    void clra(uint8_t operand);
    void comp(uint8_t operand);
    void cop402m_inin(uint8_t operand);
    void cop420_ret(uint8_t operand);
    void cop444l_xabr(uint8_t operand);
    void cqma(uint8_t operand);
    void ctma(uint8_t operand);
    void halt(uint8_t operand);
    void ing(uint8_t operand);
    void inil(uint8_t operand);
    void inin(uint8_t operand);
    void inl(uint8_t operand);
    void it(uint8_t operand);
    void jid(uint8_t operand);
    void jmp(uint8_t operand);
    void jp(uint8_t operand);
    void jsr(uint8_t operand);
    void lbi(uint8_t operand);
    void ld(uint8_t operand);
    void ldd(uint8_t operand);
    void lei(uint8_t operand);
    void lqid(uint8_t operand);
    void nop(uint8_t operand);
    void obd(uint8_t operand);
    void ogi(uint8_t operand);
    void omg(uint8_t operand);
    void rc(uint8_t operand);
    void ret(uint8_t operand);
    void retsk(uint8_t operand);
    void rmb0(uint8_t operand);
    void rmb1(uint8_t operand);
    void rmb2(uint8_t operand);
    void rmb3(uint8_t operand);
    void sc(uint8_t operand);
    void skc(uint8_t operand);
    void ske(uint8_t operand);
    void skgbz0(uint8_t operand);
    void skgbz1(uint8_t operand);
    void skgbz2(uint8_t operand);
    void skgbz3(uint8_t operand);
    void skgz(uint8_t operand);
    void skmbz0(uint8_t operand);
    void skmbz1(uint8_t operand);
    void skmbz2(uint8_t operand);
    void skmbz3(uint8_t operand);
    void skt(uint8_t operand);
    void smb0(uint8_t operand);
    void smb1(uint8_t operand);
    void smb2(uint8_t operand);
    void smb3(uint8_t operand);
    void stii(uint8_t operand);
    void x(uint8_t operand);
    void xabr(uint8_t operand);
    void xad(uint8_t operand);
    void xas(uint8_t operand);
    void xds(uint8_t operand);
    void xis(uint8_t operand);
    void xor_(uint8_t operand);
    void illegal(uint8_t operand);
    void cop420_op23(uint8_t operand);
    void cop420_op33(uint8_t operand);
    void skip() { st.skip = 1; }
    void skgbz(int bit);
    void skmbz(int bit);
    void sk_update();
    void serial_tick();
    void inil_tick();
    void PUSH(uint16_t data) { st.sc = st.sb; st.sb = st.sa; st.sa = data; }
    void POP() { st.pc = st.sa; st.sa = st.sb; if (m_featuremask != 1) st.sb = st.sc; }
    void WRITE_Q(uint8_t data) { st.q = data; if (st.en >> 2 & 1) { st.lOut = st.q; m_bus->copWriteL(st.q); } }
    void WRITE_G(uint8_t data) { st.g = data; m_bus->copWriteG(data & 0xf); }
    void WRITE_EN(uint8_t data);
    static bool is_control_transfer(uint8_t opcode);

    Bus* m_bus;
    const uint8_t* m_rom;
    const uint16_t m_pcMask;
    const uint8_t m_ramMask;
    const bool m_has_microbus = false, m_has_counter = true, m_has_inil = true;
    const uint8_t m_featuremask;           // COP410_FEATURE, COP420_FEATURE or COP444L_FEATURE
    const uint8_t m_in_mask = 0xf;
};
