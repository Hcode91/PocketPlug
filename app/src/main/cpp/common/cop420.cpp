// PocketPlug - COP420 (port of MAME's devices/cpu/cop400, Curt Coder). See cop420.h.
// SPDX-License-Identifier: BSD-3-Clause

#include "cop420.h"

#define BIT(x, n)       (((x) >> (n)) & 1)
#define ROM(a)          m_rom[(a) & m_pcMask]
#define RAM_R(a)        st.ram[(a) & m_ramMask]
#define RAM_W(a, v)     (st.ram[(a) & m_ramMask] = uint8_t((v) & 0xf))
#define IN_G()          (m_bus->copReadG() & 0xf)
#define IN_L()          m_bus->copReadL()
#define IN_SI()         (m_bus->copReadSi() & 1)
#define IN_IN()         (m_bus->copReadIn() & 0xf)
#define IN_CKO()        0
#define OUT_G(v)        m_bus->copWriteG((v) & 0xf)
#define OUT_L(v)        m_bus->copWriteL(st.lOut = (v))
#define OUT_D(v)        m_bus->copWriteD((v) & 0xf)
#define OUT_SK(v)       m_bus->copWriteSk(st.skOut = (v))
#define OUT_SO(v)       m_bus->copWriteSo(st.soOut = (v))
#define PC              st.pc
#define A               st.a
#define B               st.b
#define C               st.c
#define G               st.g
#define Q               st.q
#define EN              st.en
#define SA              st.sa
#define SB              st.sb
#define SC              st.sc
#define SIO             st.sio
#define SKL             st.skl
#define T               st.t
#define IL              st.il
#define m_opcode        st.opcode
#define m_skip_lbi      st.skipLbi
#define m_skt_latch     st.sktLatch
#define m_halt          st.halt
#define m_idle          st.idle
#define m_skip          st.skip
#define m_last_skip     st.lastSkip
#define m_second_byte   st.secondByte
#define m_prevpc        st.prevpc
#define m_si            st.si
#define m_in            st.in
#define COP410_FEATURE  0x01
#define COP420_FEATURE  0x02
#define COP444L_FEATURE 0x04
#define COP424C_FEATURE 0x08

void Cop420::reset()
{
    PC = 0; A = 0; B = 0; C = 0;
    OUT_D(0);
    EN = 0;
    OUT_L(0);
    WRITE_G(0);
    SKL = 1;
    OUT_SK(0);
    T = 0;
    m_skt_latch = 1;
    m_halt = 0; m_idle = 0; m_second_byte = 0;
    st.cnt4 = 0;
}

void Cop420::WRITE_EN(uint8_t data)
{
    if (EN != data) {
        EN = data;
        if (BIT(EN, 2)) OUT_L(Q); else OUT_L(0);
        sk_update();
    }
}

void Cop420::sk_update()
{
    if (BIT(EN, 0)) OUT_SK(SKL); else OUT_SK(0);
}

void Cop420::illegal(uint8_t) {}

void Cop420::cop420_op23(uint8_t operand) { if (m_featuremask == COP444L_FEATURE) { if (operand & 0x80) xad(operand); else ldd(operand); return; } (this->*COP420_OPCODE_23_MAP[operand])(operand); }
void Cop420::cop420_op33(uint8_t operand) { if (m_featuremask == COP444L_FEATURE && operand & 0x80) { lbi(operand); return; } (this->*COP420_OPCODE_33_MAP[operand])(operand); }

bool Cop420::is_control_transfer(uint8_t opcode)
{
    if ((opcode & 0x80) == 0x80 && opcode != 0xbf) return true;
    if ((opcode & 0xf0) == 0x60) return true;
    if ((opcode & 0xfe) == 0x48) return true;
    return false;
}

void Cop420::serial_tick()
{
    if (BIT(EN, 0)) {
        OUT_SO(BIT(EN, 3));
        m_si <<= 1;
        m_si = uint8_t((m_si & 0x0e) | IN_SI());
        if ((m_si & 0x0f) == 0x0c) { SIO--; SIO &= 0x0f; }
    } else {
        if (BIT(EN, 3)) OUT_SO(BIT(SIO, 3)); else OUT_SO(0);
        SIO = uint8_t(((SIO << 1) | IN_SI()) & 0x0f);
    }
}

void Cop420::inil_tick()
{
    uint8_t in = IN_IN();
    for (int i = 0; i < 4; i++) {
        m_in[i] = uint8_t((m_in[i] << 1) | BIT(in, i));
        if ((m_in[i] & 0x07) == 0x04) IL |= uint8_t(1 << i);
    }
}

void Cop420::step()
{
    // the timer: T counts every 4 instruction cycles, overflow sets SKT and ends IT
    if (++st.cnt4 >= 4) {
        st.cnt4 = 0;
        T = uint16_t((T + 1) & 0x3ff);
        if (!T) { m_skt_latch = 1; if (m_idle) { m_idle = 0; m_halt = 0; } }
    }
    if (m_halt || m_idle) return;
    if (!m_second_byte && !m_skip) m_prevpc = PC;
    if (!BIT(EN, 0) && SKL) { OUT_SK(0); OUT_SK(1); }
    uint8_t operand = ROM(PC);
    PC = uint16_t((PC + 1) & m_pcMask);
    if (!m_second_byte) m_opcode = operand;
    static const uint8_t two[256] = {};
    (void)two;
    bool twoByte = m_opcode == 0x23 || m_opcode == 0x33 || (m_opcode & 0xf8) == 0x60 || (m_opcode & 0xf8) == 0x68;
    if (!m_second_byte && BIT(EN, 1) && BIT(IL, 1) && !is_control_transfer(m_opcode) && !m_skip_lbi) {
        IL &= ~2;
        m_last_skip = m_skip;
        m_skip = 0;
        PUSH(PC);
        PC = 0x0ff;
        EN &= ~2;
    } else if (!m_second_byte && twoByte) {
        m_second_byte = 1;
    } else if (m_skip) {
        m_skip = 0;
        m_second_byte = 0;
    } else {
        Op function = COP420_OPCODE_MAP[m_opcode];
        if (m_featuremask == COP444L_FEATURE) {      // where its map differs: XABR with 3 bits, and jumps over 2 KB
            if (m_opcode == 0x12) function = &Cop420::cop444l_xabr;
            else if ((m_opcode & 0xf8) == 0x60) function = &Cop420::jmp;
            else if ((m_opcode & 0xf8) == 0x68) function = &Cop420::jsr;
        }
        if (!m_second_byte && (function == &Cop420::jid || function == &Cop420::lqid)) {
            if (function == &Cop420::lqid) PUSH(PC);
            PC = uint16_t((PC & 0x700) | (A << 4) | RAM_R(B));
            m_second_byte = 1;
        } else {
            (this->*function)(operand);
            if (m_skip_lbi > 0) m_skip_lbi--;
            m_second_byte = 0;
        }
    }
    serial_tick();
    inil_tick();
}

// license:BSD-3-Clause
// copyright-holders:Curt Coder
/***************************************************************************

    cop400op.hxx

    National Semiconductor COP400 Emulator.

***************************************************************************/

/***************************************************************************
    ARITHMETIC INSTRUCTIONS
***************************************************************************/

/*

    Mnemonic:           ASC

    Hex Code:           30
    Binary:             0 0 1 1 0 0 0 0

    Data Flow:          A + C + RAM(B) -> A
                        Carry -> C

    Skip Conditions:    Carry

    Description:        Add with Carry, Skip on Carry

*/

void Cop420::asc(uint8_t operand)
{
	A = A + C + RAM_R(B);

	if (A > 0xF)
	{
		C = 1;
		skip();
		A &= 0xF;
	}
	else
	{
		C = 0;
	}
}

/*

    Mnemonic:           ADD

    Hex Code:           31
    Binary:             0 0 1 1 0 0 0 1

    Data Flow:          A + RAM(B) -> A

    Description:        Add RAM to A

*/

void Cop420::add(uint8_t operand)
{
	A = (A + RAM_R(B)) & 0x0F;
}

/*

    Mnemonic:           AISC

    Operand:            y
    Hex Code:           5-
    Binary:             0 1 0 1 y3 y2 y1 y0

    Data Flow:          A + y -> A

    Skip Conditions:    Carry

    Description:        Add Immediate, Skip on Carry (y != 0)

*/

void Cop420::aisc(uint8_t operand)
{
	uint8_t y = m_opcode & 0x0f;

	A = A + y;

	if (A > 0x0f)
	{
		skip();
		A &= 0xF;
	}
}

/*

    Mnemonic:           CLRA

    Hex Code:           00
    Binary:             0 0 0 0 0 0 0 0

    Data Flow:          0 -> A

    Description:        Clear A

*/

void Cop420::clra(uint8_t operand)
{
	A = 0;
}

/*

    Mnemonic:           COMP

    Hex Code:           40
    Binary:             0 1 0 0 0 0 0 0

    Data Flow:          ~A -> A

    Description:        Ones Complement of A to A

*/

void Cop420::comp(uint8_t operand)
{
	A = A ^ 0xF;
}

/*

    Mnemonic:           NOP

    Hex Code:           44
    Binary:             0 1 0 0 0 1 0 0

    Description:        No Operation

*/

void Cop420::nop(uint8_t operand)
{
	// do nothing
}

/*

    Mnemonic:           RC

    Hex Code:           32
    Binary:             0 0 1 1 0 0 1 0

    Data Flow:          "0" -> C

    Description:        Reset C

*/

void Cop420::rc(uint8_t operand)
{
	C = 0;
}

/*

    Mnemonic:           SC

    Hex Code:           22
    Binary:             0 0 1 0 0 0 1 0

    Data Flow:          "1" -> C

    Description:        Set C

*/

void Cop420::sc(uint8_t operand)
{
	C = 1;
}

/*

    Mnemonic:           XOR

    Hex Code:           02
    Binary:             0 0 0 0 0 0 1 0

    Data Flow:          A ^ RAM(B) -> A

    Description:        Exclusive-OR RAM with A

*/

void Cop420::xor_(uint8_t operand)
{
	A = A ^ RAM_R(B);
}

/*

    Mnemonic:           ADT

    Hex Code:           4A
    Binary:             0 1 0 0 1 0 1 0

    Data Flow:          A + 10 -> A

    Description:        Add Ten to A

*/

void Cop420::adt(uint8_t operand)
{
	A = (A + 10) & 0x0F;
}

/*

    Mnemonic:           CASC

    Hex Code:           10
    Binary:             0 0 0 1 0 0 0 0

    Data Flow:          ~A + RAM(B) + C -> A
                        Carry -> C

    Skip Conditions:    Carry

    Description:        Complement and Add with Carry, Skip on Carry

*/

void Cop420::casc(uint8_t operand)
{
	A = (A ^ 0xF) + RAM_R(B) + C;

	if (A > 0xF)
	{
		C = 1;
		skip();
		A &= 0xF;
	}
	else
	{
		C = 0;
	}
}

/***************************************************************************
    TRANSFER-OF-CONTROL INSTRUCTIONS
***************************************************************************/

/*

    Mnemonic:           JID

    Hex Code:           FF
    Binary:             1 1 1 1 1 1 1 1

    Data Flow:          ROM(PC10:8,A,M) -> PC7:0

    Description:        Jump Indirect

*/

void Cop420::jid(uint8_t operand)
{
	PC = (PC & 0x700) | operand;
}

/*

    Mnemonic:           JMP

    Operand:            a
    Hex Code:           6- --
    Binary:             0 1 1 0 0 a10 a9 a8 a7 a6 a5 a4 a3 a2 a1 a0

    Data Flow:          a -> PC

    Description:        Jump

*/

void Cop420::jmp(uint8_t operand)
{
	PC = ((m_opcode & 0x07) << 8) | operand;
}

/*

    Mnemonic:           JP

    Operand:            a
    Hex Code:           --
    Binary:             1 a6 a5 a4 a3 a2 a1 a0
                        (pages 2,3 only)

                        1 1 a5 a4 a3 a2 a1 a0
                        (all other pages)

    Data Flow:          a -> PC6:0

                        a -> PC5:0

    Description:        Jump within Page

*/

void Cop420::jp(uint8_t operand)
{
	uint8_t page = PC >> 6;

	if (page == 2 || page == 3)
	{
		uint8_t a = m_opcode & 0x7f;
		PC = (PC & 0x780) | a;
	}
	else if ((m_opcode & 0xc0) == 0xc0)
	{
		uint8_t a = m_opcode & 0x3f;
		PC = (PC & 0x7c0) | a;
	}
	else
	{
		// JSRP
		uint8_t a = m_opcode & 0x3f;
		PUSH(PC);
		PC = 0x80 | a;
	}
}

/*

    Mnemonic:           JSR

    Operand:            a
    Hex Code:           6- --
    Binary:             0 1 1 0 1 a10 a9 a8 a7 a6 a5 a4 a3 a2 a1 a0

    Data Flow:          PC + 1 -> SA -> SB -> SC
                        a -> PC

    Description:        Jump to Subroutine

*/

void Cop420::jsr(uint8_t operand)
{
	PUSH(PC);
	PC = ((m_opcode & 0x07) << 8) | operand;
}

/*

    Mnemonic:           RET

    Hex Code:           48
    Binary:             0 1 0 0 1 0 0 0

    Data Flow:          SC -> SB -> SA -> PC

    Description:        Return from Subroutine

*/

void Cop420::ret(uint8_t operand)
{
	POP();
}

/*

    Processor:          COP420

    Mnemonic:           RET

    Hex Code:           48
    Binary:             0 1 0 0 1 0 0 0

    Data Flow:          SC -> SB -> SA -> PC

    Description:        Return from Subroutine, restore Skip logic

*/

void Cop420::cop420_ret(uint8_t operand)
{
	POP();
	m_skip = m_last_skip;
}

/*

    Mnemonic:           RETSK

    Hex Code:           49
    Binary:             0 1 0 0 1 0 0 1

    Data Flow:          SC -> SB -> SA -> PC

    Skip Conditions:    Always Skip on Return

    Description:        Return from Subroutine then Skip

*/

void Cop420::retsk(uint8_t operand)
{
	POP();
	skip();
}

/*

    Processor:          COP410C/COP411C

    Mnemonic:           HALT

    Hex Code:           33 38
    Binary:             0 0 1 1 0 0 1 1 0 0 1 1 1 0 0 0

    Description:        Halt processor

*/

void Cop420::halt(uint8_t operand)
{
	m_halt = true;
}

/*

    Mnemonic:           IT

    Hex Code:           33 39
    Binary:             0 0 1 1 0 0 1 1 0 0 1 1 1 0 0 1

    Description:        IDLE till Timer Overflows then Continues

*/

void Cop420::it(uint8_t operand)
{
	m_halt = true;
	m_idle = true;
}

/***************************************************************************
    MEMORY REFERENCE INSTRUCTIONS
***************************************************************************/

/*

    Mnemonic:           CAMQ

    Hex Code:           33 3C
    Binary:             0 0 1 1 0 0 1 1 0 0 1 1 1 1 0 0

    Data Flow:          A -> Q7:4
                        RAM(B) -> Q3:0

    Description:        Copy A, RAM to Q

*/

void Cop420::camq(uint8_t operand)
{
	/*

	    Excerpt from the COP410L data sheet:

	    False states may be generated on L0-L7 during the execution of the CAMQ instruction.
	    The L-ports should not be used as clocks for edge sensitive devices such as flip-flops,
	    counters, shift registers, etc. the following short program that illustrates this situation.

	    START:
	        CLRA        ;ENABLE THE Q
	        LEI 4       ;REGISTER TO L LINES
	        LBI TEST
	        STII 3
	        AISC 12
	    LOOP:
	        LBI TEST    ;LOAD Q WITH X'C3
	        CAMQ
	        JP LOOP

	    In this program the internal Q register is enabled onto the L lines and a steady bit
	    pattern of logic highs is output on L0, L1, L6, L7, and logic lows on L2-L5 via the
	    two-byte CAMQ instruction. Timing constraints on the device are such that the Q
	    register may be temporarily loaded with the second byte of the CAMQ opcode (3C) prior
	    to receiving the valid data pattern. If this occurs, the opcode will ripple onto the L
	    lines and cause negative-going glitches on L0, L1, L6, L7, and positive glitches on
	    L2-L5. Glitch durations are under 2 ms, although the exact value may vary due to data
	    patterns, processing parameters, and L line loading. These false states are peculiar
	    only to the CAMQ instruction and the L lines.

	*/

	uint8_t data = (A << 4) | RAM_R(B);

	WRITE_Q(data);

#ifdef CAMQ_BUG
	WRITE_Q(0x3c);
	WRITE_Q(data);
#endif
}

/*

    Mnemonic:           LD

    Operand:            r
    Hex Code:           -5
    Binary:             0 0 r1 r0 0 1 0 1

    Data Flow:          RAM(B) -> A
                        Br ^ r -> Br

    Description:        Load RAM into A, Exclusive-OR Br with r

*/

void Cop420::ld(uint8_t operand)
{
	uint8_t r = m_opcode & 0x30;

	A = RAM_R(B);
	B = B ^ r;
}

/*

    Mnemonic:           LQID

    Hex Code:           BF
    Binary:             1 0 1 1 1 1 1 1

    Data Flow:          ROM(PC10:8,A,M) -> Q
                        SB -> SC

    Description:        Load Q Indirect

*/

void Cop420::lqid(uint8_t operand)
{
	WRITE_Q(operand);
	POP();
}

/*

    Mnemonic:           RMB

    Operand:            0
                        1
                        2
                        3

    Hex Code:           4C
                        45
                        42
                        43

    Binary:             0 1 0 0 1 1 0 0
                        0 1 0 0 0 1 0 1
                        0 1 0 0 0 0 1 0
                        0 1 0 0 0 0 1 1

    Data Flow:          0 -> RAM(B)0
                        0 -> RAM(B)1
                        0 -> RAM(B)2
                        0 -> RAM(B)3

    Description:        Reset RAM Bit

*/

void Cop420::rmb0(uint8_t operand) { RAM_W(B, RAM_R(B) & 0xE); }
void Cop420::rmb1(uint8_t operand) { RAM_W(B, RAM_R(B) & 0xD); }
void Cop420::rmb2(uint8_t operand) { RAM_W(B, RAM_R(B) & 0xB); }
void Cop420::rmb3(uint8_t operand) { RAM_W(B, RAM_R(B) & 0x7); }

/*

    Mnemonic:           SMB

    Operand:            0
                        1
                        2
                        3

    Hex Code:           4D
                        47
                        46
                        4B

    Binary:             0 1 0 0 1 1 0 1
                        0 1 0 0 0 1 1 1
                        0 1 0 0 0 1 1 0
                        0 1 0 0 1 0 1 1

    Data Flow:          1 -> RAM(B)0
                        1 -> RAM(B)1
                        1 -> RAM(B)2
                        1 -> RAM(B)3

    Description:        Set RAM Bit

*/

void Cop420::smb0(uint8_t operand) { RAM_W(B, RAM_R(B) | 0x1); }
void Cop420::smb1(uint8_t operand) { RAM_W(B, RAM_R(B) | 0x2); }
void Cop420::smb2(uint8_t operand) { RAM_W(B, RAM_R(B) | 0x4); }
void Cop420::smb3(uint8_t operand) { RAM_W(B, RAM_R(B) | 0x8); }

/*

    Mnemonic:           STII

    Operand:            y
    Hex Code:           7-
    Binary:             0 1 1 1 y3 y2 y1 y0

    Data Flow:          y -> RAM(B)
                        Bd + 1 -> Bd

    Description:        Store Memory Immediate and Increment Bd

*/

void Cop420::stii(uint8_t operand)
{
	uint8_t y = m_opcode & 0x0f;
	uint16_t Bd;

	RAM_W(B, y);

	Bd = ((B & 0x0f) + 1) & 0x0f;
	B = (B & 0x70) + Bd;
}

/*

    Mnemonic:           X

    Operand:            r
    Hex Code:           -6
    Binary:             0 0 r1 r0 0 1 1 0

    Data Flow:          RAM(B) <-> A
                        Br ^ r -> Br

    Description:        Exchange RAM with A, Exclusive-OR Br with r

*/

void Cop420::x(uint8_t operand)
{
	uint8_t r = m_opcode & 0x30;
	uint8_t t = RAM_R(B);

	RAM_W(B, A);

	A = t;
	B = B ^ r;
}

/*

    Mnemonic:           XAD

    Operand:            r,d
    Hex Code:           23 --
    Binary:             0 0 1 0 0 0 1 1 1 r2 r1 r0 d3 d2 d1 d0

    Data Flow:          RAM(r,d) <-> A

    Description:        Exchange A with RAM pointed to directly by r,d

*/

void Cop420::xad(uint8_t operand)
{
	uint8_t rd = operand & 0x7f;
	uint8_t t = A;

	A = RAM_R(rd);

	RAM_W(rd, t);
}

/*

    Mnemonic:           XDS

    Operand:            r
    Hex Code:           -7
    Binary:             0 0 r1 r0 0 1 1 1

    Data Flow:          RAM(B) <-> A
                        Bd - 1 -> Bd
                        Br ^ r -> Br

    Skip Conditions:    Bd decrements past 0

    Description:        Exchange RAM with A and Decrement Bd, Exclusive-OR Br with r

*/

void Cop420::xds(uint8_t operand)
{
	uint8_t t, Bd;
	uint8_t r = m_opcode & 0x30;

	t = RAM_R(B);
	RAM_W(B, A);
	A = t;

	Bd = ((B & 0x0f) - 1) & 0x0f;
	B = (B & 0x70) | Bd;

	B = B ^ r;

	if (Bd == 0x0f)
		skip();
}

/*

    Mnemonic:           XIS

    Operand:            r
    Hex Code:           -4
    Binary:             0 0 r1 r0 0 1 0 0

    Data Flow:          RAM(B) <-> A
                        Bd + 1 -> Bd
                        Br ^ r -> Br

    Skip Conditions:    Bd increments past 15

    Description:        Exchange RAM with A and Increment Bd, Exclusive-OR Br with r

*/

void Cop420::xis(uint8_t operand)
{
	uint8_t t, Bd;
	uint8_t r = m_opcode & 0x30;

	t = RAM_R(B);
	RAM_W(B, A);
	A = t;

	Bd = ((B & 0x0f) + 1) & 0x0f;
	B = (B & 0x70) | Bd;

	B = B ^ r;

	if (Bd == 0x00)
		skip();
}

/*

    Mnemonic:           CQMA

    Hex Code:           33 2C
    Binary:             0 0 1 1 0 0 1 1 0 0 1 0 1 1 0 0

    Data Flow:          Q7:4 -> RAM(B)
                        Q3:0 -> A

    Description:        Copy Q to RAM, A

*/

void Cop420::cqma(uint8_t operand)
{
	RAM_W(B, Q >> 4);
	A = Q & 0xF;
}

/*

    Mnemonic:           LDD

    Operand:            r, d
    Hex Code:           23 --
    Binary:             0 0 1 0 0 0 1 1 0 r2 r1 r0 d3 d2 d1 d0

    Data Flow:          RAM(r,d) -> A

    Description:        Load A with RAM pointed to directly by r,d

*/

void Cop420::ldd(uint8_t operand)
{
	uint8_t rd = operand & 0x7f;

	A = RAM_R(rd);
}

/*

    Mnemonic:           CAMT

    Hex Code:           33 3F
    Binary:

    Data Flow:          A -> T7:4
                        RAM(B) -> T3:0

    Description:        Copy A, RAM to T

*/

void Cop420::camt(uint8_t operand)
{
	T = (A << 4) | RAM_R(B);
}
/*

    Mnemonic:           CTMA

    Hex Code:           33 2F
    Binary:

    Data Flow:          T7:4 -> RAM(B)
                        T3:0 -> A

    Description:        Copy T to RAM, A

*/

void Cop420::ctma(uint8_t operand)
{
	RAM_W(B, T >> 4);
	A = T & 0x0f;
}

/***************************************************************************
    REGISTER REFERENCE INSTRUCTIONS
***************************************************************************/

/*

    Mnemonic:           CAB

    Hex Code:           50
    Binary:             0 1 0 1 0 0 0 0 0

    Data Flow:          A -> Bd

    Description:        Copy A to Bd

*/

void Cop420::cab(uint8_t operand)
{
	B = (B & 0x70) | A;
}

/*

    Mnemonic:           CBA

    Hex Code:           4E
    Binary:             0 1 0 0 1 1 1 0

    Data Flow:          Bd -> A

    Description:        Copy Bd to A

*/

void Cop420::cba(uint8_t operand)
{
	A = B & 0xF;
}

/*

    Mnemonic:           LBI

    Operand:            r,d
    Hex Code:           --
                        33 --

    Binary:             0 0 r1 r0 d3 d2 d1 d0 (d-1)
                        0 0 1 1 0 0 1 1 1 r2 r1 r0 d3 d2 d1 d0

    Data Flow:          r,d -> B

    Skip Conditions:    Skip until not a LBI

    Description:        Load B Immediate with r,d

*/

void Cop420::lbi(uint8_t operand)
{
	m_skip_lbi++;
	if (m_skip_lbi > 1) return;
	m_skip_lbi++;

	if (operand & 0x80)
	{
		B = operand & 0x7f;
	}
	else
	{
		B = (operand & 0x30) | (((operand & 0x0f) + 1) & 0x0f);
	}
}

/*

    Mnemonic:           LEI

    Operand:            y
    Hex Code:           33 6-
    Binary:             0 0 1 1 0 0 1 1 0 1 1 0 y3 y2 y1 y0

    Data Flow:          y -> EN

    Description:        Load EN Immediate

*/

void Cop420::lei(uint8_t operand)
{
	uint8_t y = operand & 0x0f;

	WRITE_EN(y);
}

/*

    Mnemonic:           XABR

    Hex Code:           12
    Binary:             0 0 0 1 0 0 1 0

    Data Flow:          A <-> Br(0,0 -> A3,A2)

    Description:        Exchange A with Br

*/

void Cop420::xabr(uint8_t operand)
{
	uint8_t Br = A & 0x03;
	uint8_t Bd = B & 0x0f;

	A = B >> 4;
	B = (Br << 4) + Bd;
}

/*

    Processor:          COP444L

    Mnemonic:           XABR

    Hex Code:           12
    Binary:             0 0 0 1 0 0 1 0

    Data Flow:          A <-> Br(0 -> A3)

    Description:        Exchange A with Br

*/

void Cop420::cop444l_xabr(uint8_t operand)
{
	uint8_t Br = A & 0x07;
	uint8_t Bd = B & 0x0f;

	A = B >> 4;
	B = (Br << 4) + Bd;
}

/***************************************************************************
    TEST INSTRUCTIONS
***************************************************************************/

/*

    Mnemonic:           SKC

    Hex Code:           20
    Binary:             0 0 1 0 0 0 0 0

    Skip Conditions:    C = "1"

    Description:        Skip if C is True

*/

void Cop420::skc(uint8_t operand)
{
	if (C == 1)
		skip();
}

/*

    Mnemonic:           SKE

    Hex Code:           21
    Binary:             0 0 1 0 0 0 0 1

    Skip Conditions:    A = RAM(B)

    Description:        Skip if A Equals RAM

*/

void Cop420::ske(uint8_t operand)
{
	if (A == RAM_R(B))
		skip();
}

/*

    Mnemonic:           SKGZ

    Hex Code:           33 21
    Binary:             00 0 1 1 0 0 1 1 0 0 1 0 0 0 0 1

    Skip Conditions:    G3:0 = 0

    Description:        Skip if G is Zero (all 4 bits)

*/

void Cop420::skgz(uint8_t operand)
{
	if (IN_G() == 0)
		skip();
}

/*

    Mnemonic:           SKGBZ

    Hex Code:           33 01
                        33 11
                        33 03
                        33 13

    Binary:

    Skip Conditions:    G0 = 0
                        G1 = 0
                        G2 = 0
                        G3 = 0

    Description:        Skip if G Bit is Zero

*/

void Cop420::skgbz(int bit)
{
	if (!BIT(IN_G(), bit))
		skip();
}

void Cop420::skgbz0(uint8_t operand) { skgbz(0); }
void Cop420::skgbz1(uint8_t operand) { skgbz(1); }
void Cop420::skgbz2(uint8_t operand) { skgbz(2); }
void Cop420::skgbz3(uint8_t operand) { skgbz(3); }

/*

    Mnemonic:           SKMBZ

    Hex Code:           01
                        11
                        03
                        13

    Binary:

    Skip Conditions:    RAM(B)0 = 0
                        RAM(B)0 = 1
                        RAM(B)0 = 2
                        RAM(B)0 = 3

    Description:        Skip if RAM Bit is Zero

*/

void Cop420::skmbz(int bit)
{
	if (!BIT(RAM_R(B), bit))
		skip();
}

void Cop420::skmbz0(uint8_t operand) { skmbz(0); }
void Cop420::skmbz1(uint8_t operand) { skmbz(1); }
void Cop420::skmbz2(uint8_t operand) { skmbz(2); }
void Cop420::skmbz3(uint8_t operand) { skmbz(3); }

/*

    Mnemonic:           SKT

    Hex Code:           41
    Binary:             0 1 0 0 0 0 0 1

    Skip Conditions:    A time-base counter carry has occurred since last test

    Description:        Skip on Timer

*/

void Cop420::skt(uint8_t operand)
{
	if (m_skt_latch)
	{
		m_skt_latch = 0;
		skip();
	}
}

/***************************************************************************
    INPUT/OUTPUT INSTRUCTIONS
***************************************************************************/

/*

    Mnemonic:           ING

    Hex Code:           33 2A
    Binary:

    Data Flow:          G -> A

    Description:        Input G Ports to A

*/

void Cop420::ing(uint8_t operand)
{
	A = IN_G();
}

/*

    Mnemonic:           INL

    Hex Code:           33 2E
    Binary:

    Data Flow:          L7:4 -> RAM(B)
                        L3:0 -> A

    Description:        Input L Ports to RAM,A

*/

void Cop420::inl(uint8_t operand)
{
	uint8_t L = IN_L();

	RAM_W(B, L >> 4);
	A = L & 0xF;
}

/*

    Mnemonic:           OBD

    Hex Code:           33 3E
    Binary:

    Data Flow:          Bd -> D

    Description:        Output Bd to D Outputs

*/

void Cop420::obd(uint8_t operand)
{
	OUT_D(B & 0x0f);
}

/*

    Mnemonic:           OMG

    Hex Code:           33 3A
    Binary:

    Data Flow:          RAM(B) -> G

    Description:        Output RAM to G Ports

*/

void Cop420::omg(uint8_t operand)
{
	WRITE_G(RAM_R(B));
}

/*

    Mnemonic:           XAS

    Hex Code:           4F
    Binary:             0 1 0 0 1 1 1 1

    Data Flow:          A <-> SIO
                        C -> SK

    Description:        Exchange A with SIO

*/

void Cop420::xas(uint8_t operand)
{
	uint8_t t = SIO;
	SIO = A;
	A = t;

	if (SKL != C)
	{
		SKL = C;
		sk_update();
	}
}

/*

    Mnemonic:           ININ

    Hex Code:           33 28
    Binary:

    Data Flow:          IN -> A

    Description:        Input IN Inputs to A

*/

void Cop420::inin(uint8_t operand)
{
	A = IN_IN();
}

/*

    Processor:          COP402M

    Mnemonic:           ININ

    Hex Code:           33 28
    Binary:

    Data Flow:          IN -> A, A1 = "1"

    Description:        Input IN Inputs to A

*/

void Cop420::cop402m_inin(uint8_t operand)
{
	A = IN_IN() | 0x02;
}

/*

    Mnemonic:           INIL

    Hex Code:           33 29
    Binary:

    Data Flow:          IL3,CKO,"0",IL0 -> A

    Description:        Input IL Latches to A

*/

void Cop420::inil(uint8_t operand)
{
	A = (IL & 0x09) | IN_CKO() << 2;

	IL = 0;
}

/*

    Mnemonic:           OGI

    Operand:            y
    Hex Code:           33 5-
    Binary:             0 0 1 1 0 0 1 1 0 1 0 1 y3 y2 y1 y0

    Data Flow:          y -> G

    Description:        Output to G Ports Immediate

*/

void Cop420::ogi(uint8_t operand)
{
	uint8_t y = operand & 0x0f;

	WRITE_G(y);
}


const Cop420::Op Cop420::COP420_OPCODE_23_MAP[256] =
{
	&Cop420::ldd         , &Cop420::ldd       , &Cop420::ldd       , &Cop420::ldd       , &Cop420::ldd       , &Cop420::ldd       , &Cop420::ldd       , &Cop420::ldd       ,
	&Cop420::ldd         , &Cop420::ldd       , &Cop420::ldd       , &Cop420::ldd       , &Cop420::ldd       , &Cop420::ldd       , &Cop420::ldd       , &Cop420::ldd       ,
	&Cop420::ldd         , &Cop420::ldd       , &Cop420::ldd       , &Cop420::ldd       , &Cop420::ldd       , &Cop420::ldd       , &Cop420::ldd       , &Cop420::ldd       ,
	&Cop420::ldd         , &Cop420::ldd       , &Cop420::ldd       , &Cop420::ldd       , &Cop420::ldd       , &Cop420::ldd       , &Cop420::ldd       , &Cop420::ldd       ,
	&Cop420::ldd         , &Cop420::ldd       , &Cop420::ldd       , &Cop420::ldd       , &Cop420::ldd       , &Cop420::ldd       , &Cop420::ldd       , &Cop420::ldd       ,
	&Cop420::ldd         , &Cop420::ldd       , &Cop420::ldd       , &Cop420::ldd       , &Cop420::ldd       , &Cop420::ldd       , &Cop420::ldd       , &Cop420::ldd       ,
	&Cop420::ldd         , &Cop420::ldd       , &Cop420::ldd       , &Cop420::ldd       , &Cop420::ldd       , &Cop420::ldd       , &Cop420::ldd       , &Cop420::ldd       ,
	&Cop420::ldd         , &Cop420::ldd       , &Cop420::ldd       , &Cop420::ldd       , &Cop420::ldd       , &Cop420::ldd       , &Cop420::ldd       , &Cop420::ldd       ,

	&Cop420::illegal     , &Cop420::illegal   , &Cop420::illegal   , &Cop420::illegal   , &Cop420::illegal   , &Cop420::illegal   , &Cop420::illegal   , &Cop420::illegal   ,
	&Cop420::illegal     , &Cop420::illegal   , &Cop420::illegal   , &Cop420::illegal   , &Cop420::illegal   , &Cop420::illegal   , &Cop420::illegal   , &Cop420::illegal   ,
	&Cop420::illegal     , &Cop420::illegal   , &Cop420::illegal   , &Cop420::illegal   , &Cop420::illegal   , &Cop420::illegal   , &Cop420::illegal   , &Cop420::illegal   ,
	&Cop420::illegal     , &Cop420::illegal   , &Cop420::illegal   , &Cop420::illegal   , &Cop420::illegal   , &Cop420::illegal   , &Cop420::illegal   , &Cop420::illegal   ,
	&Cop420::illegal     , &Cop420::illegal   , &Cop420::illegal   , &Cop420::illegal   , &Cop420::illegal   , &Cop420::illegal   , &Cop420::illegal   , &Cop420::illegal   ,
	&Cop420::illegal     , &Cop420::illegal   , &Cop420::illegal   , &Cop420::illegal   , &Cop420::illegal   , &Cop420::illegal   , &Cop420::illegal   , &Cop420::illegal   ,
	&Cop420::illegal     , &Cop420::illegal   , &Cop420::illegal   , &Cop420::illegal   , &Cop420::illegal   , &Cop420::illegal   , &Cop420::illegal   , &Cop420::illegal   ,
	&Cop420::illegal     , &Cop420::illegal   , &Cop420::illegal   , &Cop420::illegal   , &Cop420::illegal   , &Cop420::illegal   , &Cop420::illegal   , &Cop420::illegal   ,

	&Cop420::xad         , &Cop420::xad       , &Cop420::xad       , &Cop420::xad       , &Cop420::xad       , &Cop420::xad       , &Cop420::xad       , &Cop420::xad       ,
	&Cop420::xad         , &Cop420::xad       , &Cop420::xad       , &Cop420::xad       , &Cop420::xad       , &Cop420::xad       , &Cop420::xad       , &Cop420::xad       ,
	&Cop420::xad         , &Cop420::xad       , &Cop420::xad       , &Cop420::xad       , &Cop420::xad       , &Cop420::xad       , &Cop420::xad       , &Cop420::xad       ,
	&Cop420::xad         , &Cop420::xad       , &Cop420::xad       , &Cop420::xad       , &Cop420::xad       , &Cop420::xad       , &Cop420::xad       , &Cop420::xad       ,
	&Cop420::xad         , &Cop420::xad       , &Cop420::xad       , &Cop420::xad       , &Cop420::xad       , &Cop420::xad       , &Cop420::xad       , &Cop420::xad       ,
	&Cop420::xad         , &Cop420::xad       , &Cop420::xad       , &Cop420::xad       , &Cop420::xad       , &Cop420::xad       , &Cop420::xad       , &Cop420::xad       ,
	&Cop420::xad         , &Cop420::xad       , &Cop420::xad       , &Cop420::xad       , &Cop420::xad       , &Cop420::xad       , &Cop420::xad       , &Cop420::xad       ,
	&Cop420::xad         , &Cop420::xad       , &Cop420::xad       , &Cop420::xad       , &Cop420::xad       , &Cop420::xad       , &Cop420::xad       , &Cop420::xad       ,

	&Cop420::illegal     , &Cop420::illegal   , &Cop420::illegal   , &Cop420::illegal   , &Cop420::illegal   , &Cop420::illegal   , &Cop420::illegal   , &Cop420::illegal   ,
	&Cop420::illegal     , &Cop420::illegal   , &Cop420::illegal   , &Cop420::illegal   , &Cop420::illegal   , &Cop420::illegal   , &Cop420::illegal   , &Cop420::illegal   ,
	&Cop420::illegal     , &Cop420::illegal   , &Cop420::illegal   , &Cop420::illegal   , &Cop420::illegal   , &Cop420::illegal   , &Cop420::illegal   , &Cop420::illegal   ,
	&Cop420::illegal     , &Cop420::illegal   , &Cop420::illegal   , &Cop420::illegal   , &Cop420::illegal   , &Cop420::illegal   , &Cop420::illegal   , &Cop420::illegal   ,
	&Cop420::illegal     , &Cop420::illegal   , &Cop420::illegal   , &Cop420::illegal   , &Cop420::illegal   , &Cop420::illegal   , &Cop420::illegal   , &Cop420::illegal   ,
	&Cop420::illegal     , &Cop420::illegal   , &Cop420::illegal   , &Cop420::illegal   , &Cop420::illegal   , &Cop420::illegal   , &Cop420::illegal   , &Cop420::illegal   ,
	&Cop420::illegal     , &Cop420::illegal   , &Cop420::illegal   , &Cop420::illegal   , &Cop420::illegal   , &Cop420::illegal   , &Cop420::illegal   , &Cop420::illegal   ,
	&Cop420::illegal     , &Cop420::illegal   , &Cop420::illegal   , &Cop420::illegal   , &Cop420::illegal   , &Cop420::illegal   , &Cop420::illegal   , &Cop420::illegal
};

const Cop420::Op Cop420::COP420_OPCODE_33_MAP[256] =
{
	&Cop420::illegal     , &Cop420::skgbz0    , &Cop420::illegal   , &Cop420::skgbz2    , &Cop420::illegal   , &Cop420::illegal   , &Cop420::illegal   , &Cop420::illegal   ,
	&Cop420::illegal     , &Cop420::illegal   , &Cop420::illegal   , &Cop420::illegal   , &Cop420::illegal   , &Cop420::illegal   , &Cop420::illegal   , &Cop420::illegal   ,
	&Cop420::illegal     , &Cop420::skgbz1    , &Cop420::illegal   , &Cop420::skgbz3    , &Cop420::illegal   , &Cop420::illegal   , &Cop420::illegal   , &Cop420::illegal   ,
	&Cop420::illegal     , &Cop420::illegal   , &Cop420::illegal   , &Cop420::illegal   , &Cop420::illegal   , &Cop420::illegal   , &Cop420::illegal   , &Cop420::illegal   ,
	&Cop420::illegal     , &Cop420::skgz      , &Cop420::illegal   , &Cop420::illegal   , &Cop420::illegal   , &Cop420::illegal   , &Cop420::illegal   , &Cop420::illegal   ,
	&Cop420::inin        , &Cop420::inil      , &Cop420::ing       , &Cop420::illegal   , &Cop420::cqma      , &Cop420::illegal   , &Cop420::inl       , &Cop420::illegal   ,
	&Cop420::illegal     , &Cop420::illegal   , &Cop420::illegal   , &Cop420::illegal   , &Cop420::illegal   , &Cop420::illegal   , &Cop420::illegal   , &Cop420::illegal   ,
	&Cop420::illegal     , &Cop420::illegal   , &Cop420::omg       , &Cop420::illegal   , &Cop420::camq      , &Cop420::illegal   , &Cop420::obd       , &Cop420::illegal   ,

	&Cop420::illegal     , &Cop420::illegal   , &Cop420::illegal   , &Cop420::illegal   , &Cop420::illegal   , &Cop420::illegal   , &Cop420::illegal   , &Cop420::illegal   ,
	&Cop420::illegal     , &Cop420::illegal   , &Cop420::illegal   , &Cop420::illegal   , &Cop420::illegal   , &Cop420::illegal   , &Cop420::illegal   , &Cop420::illegal   ,
	&Cop420::ogi         , &Cop420::ogi       , &Cop420::ogi       , &Cop420::ogi       , &Cop420::ogi       , &Cop420::ogi       , &Cop420::ogi       , &Cop420::ogi       ,
	&Cop420::ogi         , &Cop420::ogi       , &Cop420::ogi       , &Cop420::ogi       , &Cop420::ogi       , &Cop420::ogi       , &Cop420::ogi       , &Cop420::ogi       ,
	&Cop420::lei         , &Cop420::lei       , &Cop420::lei       , &Cop420::lei       , &Cop420::lei       , &Cop420::lei       , &Cop420::lei       , &Cop420::lei       ,
	&Cop420::lei         , &Cop420::lei       , &Cop420::lei       , &Cop420::lei       , &Cop420::lei       , &Cop420::lei       , &Cop420::lei       , &Cop420::lei       ,
	&Cop420::illegal     , &Cop420::illegal   , &Cop420::illegal   , &Cop420::illegal   , &Cop420::illegal   , &Cop420::illegal   , &Cop420::illegal   , &Cop420::illegal   ,
	&Cop420::illegal     , &Cop420::illegal   , &Cop420::illegal   , &Cop420::illegal   , &Cop420::illegal   , &Cop420::illegal   , &Cop420::illegal   , &Cop420::illegal   ,

	&Cop420::lbi         , &Cop420::lbi       , &Cop420::lbi       , &Cop420::lbi       , &Cop420::lbi       , &Cop420::lbi       , &Cop420::lbi       , &Cop420::lbi       ,
	&Cop420::lbi         , &Cop420::lbi       , &Cop420::lbi       , &Cop420::lbi       , &Cop420::lbi       , &Cop420::lbi       , &Cop420::lbi       , &Cop420::lbi       ,
	&Cop420::lbi         , &Cop420::lbi       , &Cop420::lbi       , &Cop420::lbi       , &Cop420::lbi       , &Cop420::lbi       , &Cop420::lbi       , &Cop420::lbi       ,
	&Cop420::lbi         , &Cop420::lbi       , &Cop420::lbi       , &Cop420::lbi       , &Cop420::lbi       , &Cop420::lbi       , &Cop420::lbi       , &Cop420::lbi       ,
	&Cop420::lbi         , &Cop420::lbi       , &Cop420::lbi       , &Cop420::lbi       , &Cop420::lbi       , &Cop420::lbi       , &Cop420::lbi       , &Cop420::lbi       ,
	&Cop420::lbi         , &Cop420::lbi       , &Cop420::lbi       , &Cop420::lbi       , &Cop420::lbi       , &Cop420::lbi       , &Cop420::lbi       , &Cop420::lbi       ,
	&Cop420::lbi         , &Cop420::lbi       , &Cop420::lbi       , &Cop420::lbi       , &Cop420::lbi       , &Cop420::lbi       , &Cop420::lbi       , &Cop420::lbi       ,
	&Cop420::lbi         , &Cop420::lbi       , &Cop420::lbi       , &Cop420::lbi       , &Cop420::lbi       , &Cop420::lbi       , &Cop420::lbi       , &Cop420::lbi       ,

	&Cop420::illegal     , &Cop420::illegal   , &Cop420::illegal   , &Cop420::illegal   , &Cop420::illegal   , &Cop420::illegal   , &Cop420::illegal   , &Cop420::illegal   ,
	&Cop420::illegal     , &Cop420::illegal   , &Cop420::illegal   , &Cop420::illegal   , &Cop420::illegal   , &Cop420::illegal   , &Cop420::illegal   , &Cop420::illegal   ,
	&Cop420::illegal     , &Cop420::illegal   , &Cop420::illegal   , &Cop420::illegal   , &Cop420::illegal   , &Cop420::illegal   , &Cop420::illegal   , &Cop420::illegal   ,
	&Cop420::illegal     , &Cop420::illegal   , &Cop420::illegal   , &Cop420::illegal   , &Cop420::illegal   , &Cop420::illegal   , &Cop420::illegal   , &Cop420::illegal   ,
	&Cop420::illegal     , &Cop420::illegal   , &Cop420::illegal   , &Cop420::illegal   , &Cop420::illegal   , &Cop420::illegal   , &Cop420::illegal   , &Cop420::illegal   ,
	&Cop420::illegal     , &Cop420::illegal   , &Cop420::illegal   , &Cop420::illegal   , &Cop420::illegal   , &Cop420::illegal   , &Cop420::illegal   , &Cop420::illegal   ,
	&Cop420::illegal     , &Cop420::illegal   , &Cop420::illegal   , &Cop420::illegal   , &Cop420::illegal   , &Cop420::illegal   , &Cop420::illegal   , &Cop420::illegal   ,
	&Cop420::illegal     , &Cop420::illegal   , &Cop420::illegal   , &Cop420::illegal   , &Cop420::illegal   , &Cop420::illegal   , &Cop420::illegal   , &Cop420::illegal
};

const Cop420::Op Cop420::COP420_OPCODE_MAP[256] =
{
	&Cop420::clra        , &Cop420::skmbz0    , &Cop420::xor_      , &Cop420::skmbz2        , &Cop420::xis       , &Cop420::ld        , &Cop420::x         , &Cop420::xds       ,
	&Cop420::lbi         , &Cop420::lbi       , &Cop420::lbi       , &Cop420::lbi           , &Cop420::lbi       , &Cop420::lbi       , &Cop420::lbi       , &Cop420::lbi       ,
	&Cop420::casc        , &Cop420::skmbz1    , &Cop420::xabr      , &Cop420::skmbz3        , &Cop420::xis       , &Cop420::ld        , &Cop420::x         , &Cop420::xds       ,
	&Cop420::lbi         , &Cop420::lbi       , &Cop420::lbi       , &Cop420::lbi           , &Cop420::lbi       , &Cop420::lbi       , &Cop420::lbi       , &Cop420::lbi       ,
	&Cop420::skc         , &Cop420::ske       , &Cop420::sc        , &Cop420::cop420_op23   , &Cop420::xis       , &Cop420::ld        , &Cop420::x         , &Cop420::xds       ,
	&Cop420::lbi         , &Cop420::lbi       , &Cop420::lbi       , &Cop420::lbi           , &Cop420::lbi       , &Cop420::lbi       , &Cop420::lbi       , &Cop420::lbi       ,
	&Cop420::asc         , &Cop420::add       , &Cop420::rc        , &Cop420::cop420_op33   , &Cop420::xis       , &Cop420::ld        , &Cop420::x         , &Cop420::xds       ,
	&Cop420::lbi         , &Cop420::lbi       , &Cop420::lbi       , &Cop420::lbi           , &Cop420::lbi       , &Cop420::lbi       , &Cop420::lbi       , &Cop420::lbi       ,

	&Cop420::comp        , &Cop420::skt       , &Cop420::rmb2      , &Cop420::rmb3          , &Cop420::nop       , &Cop420::rmb1      , &Cop420::smb2      , &Cop420::smb1      ,
	&Cop420::cop420_ret  , &Cop420::retsk     , &Cop420::adt       , &Cop420::smb3          , &Cop420::rmb0      , &Cop420::smb0      , &Cop420::cba       , &Cop420::xas       ,
	&Cop420::cab         , &Cop420::aisc      , &Cop420::aisc      , &Cop420::aisc          , &Cop420::aisc      , &Cop420::aisc      , &Cop420::aisc      , &Cop420::aisc      ,
	&Cop420::aisc        , &Cop420::aisc      , &Cop420::aisc      , &Cop420::aisc          , &Cop420::aisc      , &Cop420::aisc      , &Cop420::aisc      , &Cop420::aisc      ,
	&Cop420::jmp         , &Cop420::jmp       , &Cop420::jmp       , &Cop420::jmp           , &Cop420::illegal   , &Cop420::illegal   , &Cop420::illegal   , &Cop420::illegal   ,
	&Cop420::jsr         , &Cop420::jsr       , &Cop420::jsr       , &Cop420::jsr           , &Cop420::illegal   , &Cop420::illegal   , &Cop420::illegal   , &Cop420::illegal   ,
	&Cop420::stii        , &Cop420::stii      , &Cop420::stii      , &Cop420::stii          , &Cop420::stii      , &Cop420::stii      , &Cop420::stii      , &Cop420::stii      ,
	&Cop420::stii        , &Cop420::stii      , &Cop420::stii      , &Cop420::stii          , &Cop420::stii      , &Cop420::stii      , &Cop420::stii      , &Cop420::stii      ,

	&Cop420::jp          , &Cop420::jp        , &Cop420::jp        , &Cop420::jp            , &Cop420::jp        , &Cop420::jp        , &Cop420::jp        , &Cop420::jp        ,
	&Cop420::jp          , &Cop420::jp        , &Cop420::jp        , &Cop420::jp            , &Cop420::jp        , &Cop420::jp        , &Cop420::jp        , &Cop420::jp        ,
	&Cop420::jp          , &Cop420::jp        , &Cop420::jp        , &Cop420::jp            , &Cop420::jp        , &Cop420::jp        , &Cop420::jp        , &Cop420::jp        ,
	&Cop420::jp          , &Cop420::jp        , &Cop420::jp        , &Cop420::jp            , &Cop420::jp        , &Cop420::jp        , &Cop420::jp        , &Cop420::jp        ,
	&Cop420::jp          , &Cop420::jp        , &Cop420::jp        , &Cop420::jp            , &Cop420::jp        , &Cop420::jp        , &Cop420::jp        , &Cop420::jp        ,
	&Cop420::jp          , &Cop420::jp        , &Cop420::jp        , &Cop420::jp            , &Cop420::jp        , &Cop420::jp        , &Cop420::jp        , &Cop420::jp        ,
	&Cop420::jp          , &Cop420::jp        , &Cop420::jp        , &Cop420::jp            , &Cop420::jp        , &Cop420::jp        , &Cop420::jp        , &Cop420::jp        ,
	&Cop420::jp          , &Cop420::jp        , &Cop420::jp        , &Cop420::jp            , &Cop420::jp        , &Cop420::jp        , &Cop420::jp        , &Cop420::lqid      ,

	&Cop420::jp          , &Cop420::jp        , &Cop420::jp        , &Cop420::jp            , &Cop420::jp        , &Cop420::jp        , &Cop420::jp        , &Cop420::jp        ,
	&Cop420::jp          , &Cop420::jp        , &Cop420::jp        , &Cop420::jp            , &Cop420::jp        , &Cop420::jp        , &Cop420::jp        , &Cop420::jp        ,
	&Cop420::jp          , &Cop420::jp        , &Cop420::jp        , &Cop420::jp            , &Cop420::jp        , &Cop420::jp        , &Cop420::jp        , &Cop420::jp        ,
	&Cop420::jp          , &Cop420::jp        , &Cop420::jp        , &Cop420::jp            , &Cop420::jp        , &Cop420::jp        , &Cop420::jp        , &Cop420::jp        ,
	&Cop420::jp          , &Cop420::jp        , &Cop420::jp        , &Cop420::jp            , &Cop420::jp        , &Cop420::jp        , &Cop420::jp        , &Cop420::jp        ,
	&Cop420::jp          , &Cop420::jp        , &Cop420::jp        , &Cop420::jp            , &Cop420::jp        , &Cop420::jp        , &Cop420::jp        , &Cop420::jp        ,
	&Cop420::jp          , &Cop420::jp        , &Cop420::jp        , &Cop420::jp            , &Cop420::jp        , &Cop420::jp        , &Cop420::jp        , &Cop420::jp        ,
	&Cop420::jp          , &Cop420::jp        , &Cop420::jp        , &Cop420::jp            , &Cop420::jp        , &Cop420::jp        , &Cop420::jp        , &Cop420::jid
};
