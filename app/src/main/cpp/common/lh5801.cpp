// PocketPlug - Sharp LH5801 (port of MAME's cpu/lh5801, Peter Trauner). See lh5801.h.
// SPDX-License-Identifier: BSD-3-Clause

#include "lh5801.h"

#define P  s.p.w.l
#define S  s.s.w.l
#define U  s.u.w.l
#define UL s.u.b.l
#define UH s.u.b.h
#define X  s.x.w.l
#define XL s.x.b.l
#define XH s.x.b.h
#define Y  s.y.w.l
#define YL s.y.b.l
#define YH s.y.b.h
#define m_t s.t
#define m_a s.a
#define m_bf s.bf
#define m_dp s.dp
#define m_pu s.pu
#define m_pv s.pv
#define m_tm s.tm
#define m_idle s.idle
#define m_s s.s
#define m_p s.p
#define m_u s.u
#define m_x s.x
#define m_y s.y

#define C  0x01
#define IE 0x02
#define Z  0x04
#define V  0x08
#define H  0x10
#define BIT(v, n) (((v) >> (n)) & 1)

void LH5801::reset()
{
    std::memset(&s, 0, sizeof(s));
    P = uint16_t(m_program.read_byte(0xfffe) << 8 | m_program.read_byte(0xffff));
}

void LH5801::checkIrq()
{
    static const uint16_t vec[3] = { 0xfffc, 0xfffa, 0xfff8 };       // NMI, counter, MI
    for (int i = 0; i < 3; i++)
        if (s.irq[i] && (i == 0 || (m_t & IE))) {
            s.irq[i] = 0;
            op_push(m_t); m_t &= ~IE; op_push_word(P);
            P = uint16_t(m_program.read_byte(vec[i]) << 8 | m_program.read_byte(vec[i] + 1));
            return;
        }
}

int LH5801::run(int cycles)
{
    m_icount = cycles;
    while (m_icount > 0) {
        int before = m_icount;
        checkIrq();
        if (m_idle) m_icount = 0; else op_instruction();
        s.total += uint64_t(before - m_icount);
    }
    return cycles - m_icount;
}

/* Assumptions:
   result = left + right + c
   SBC is like ADC with inverted carry and right side
   (decrement, compare the same as in 6502)
*/
uint8_t LH5801::op_add_generic(int left, int right, int carry)
{
    int res = left + right + carry;
    int c = res & 0x100;
    int v = ((left & 0x7f) + (right & 0x7f) + carry) & 0x80;

    m_t &= ~(H | V | Z | C);

    if (!(res & 0xff)) m_t |= Z;
    if (c) m_t|=C;
    if (((left & 0xf) + (right & 0xf) + carry) & 0x10) m_t |= H;
    if ((c && !v) || (!c && v)) m_t |= V;

    return res;
}

uint16_t LH5801::op_readop_word()
{
    uint16_t r = m_program.read_byte(P++) << 8;
    r |= m_program.read_byte(P++);
    return r;
}


void LH5801::op_adc(uint8_t data)
{
    m_a=op_add_generic(m_a, data, m_t & C);
}

void LH5801::op_add_mem(Bus &space, int addr, uint8_t data)
{
    int v = op_add_generic(space.read_byte(addr), data, 0);
    space.write_byte(addr, v);
}

void LH5801::op_adr(Pair *reg)
{
    reg->b.l = op_add_generic(reg->b.l, m_a, 0);
    if (m_t & C)
    {
        reg->b.h++;
    }
}

void LH5801::op_sbc(uint8_t data)
{
    m_a = op_add_generic(m_a, data ^ 0xff, m_t & C);
}

void LH5801::op_cpa(uint8_t a, uint8_t b)
{
    op_add_generic(a, b ^ 0xff, 1);
}

uint8_t LH5801::op_decimaladd_generic(int left, int right, int carry)
{
    int res = op_add_generic(left, right, carry);

    //DA values taken from official documentation
    uint8_t da;
    if (!(m_t & C) && !(m_t & H))
        da = 0x9a;
    else if (!(m_t & C) &&  (m_t & H))
        da = 0xa0;
    else if ((m_t & C) && !(m_t & H))
        da = 0xfa;
    else    //if ((m_t & C) && (m_t & H))
        da = 0x00;

    return res + da;
}

void LH5801::op_dca(uint8_t data)
{
    m_a += 0x66; // taken from official documentation
    m_a = op_decimaladd_generic(m_a, data, m_t & C);
}

void LH5801::op_dcs(uint8_t data)
{
    m_a = op_decimaladd_generic(m_a, data ^ 0xff, m_t & C);
}

void LH5801::op_and(uint8_t data)
{
    m_a &= data;
    m_t &= ~Z;
    if (!m_a)
    {
        m_t |= Z;
    }
}

void LH5801::op_and_mem(Bus &space, int addr, uint8_t data)
{
    data &= space.read_byte(addr);
    m_t &= ~Z;
    if (!data)
    {
        m_t |= Z;
    }
    space.write_byte(addr, data);
}

void LH5801::op_bit(uint8_t a, uint8_t b)
{
    m_t &= ~Z;
    if (!(a & b))
    {
        m_t |= Z;
    }
}

void LH5801::op_eor(uint8_t data)
{
    m_a ^= data;
    m_t &= ~Z;
    if (!m_a)
    {
        m_t |= Z;
    }
}

void LH5801::op_ora(uint8_t data)
{
    m_a |= data;
    m_t &= ~Z;
    if (!m_a)
    {
        m_t |= Z;
    }
}

void LH5801::op_ora_mem(Bus &space, int addr, uint8_t data)
{
    data |= space.read_byte(addr);
    m_t &= ~Z;
    if (!data)
    {
        m_t |= Z;
    }
    space.write_byte(addr, data);
}

void LH5801::op_lda(uint8_t data)
{
    m_a = data;
    m_t &= ~Z;
    if (!m_a)
    {
        m_t |= Z;
    }
}

void LH5801::op_lde(Pair *reg)
{
    // or z flag depends on reg
    m_a = m_program.read_byte(reg->w.l--);
    m_t &= ~Z;
    if (!m_a)
    {
        m_t |= Z;
    }
}

void LH5801::op_sde(Pair *reg)
{
    m_program.write_byte(reg->w.l--, m_a);
}

void LH5801::op_lin(Pair *reg)
{
    // or z flag depends on reg
    m_a = m_program.read_byte(reg->w.l++);
    m_t &= ~Z;
    if (!m_a)
    {
        m_t |= Z;
    }
}

void LH5801::op_sin(Pair *reg)
{
    m_program.write_byte(reg->w.l++, m_a);
}

void LH5801::op_dec(uint8_t *adr)
{
    *adr = op_add_generic(*adr, 0xff, 0);
}

void LH5801::op_inc(uint8_t *adr)
{
    *adr = op_add_generic(*adr, 1, 0);
}

void LH5801::op_pop()
{
    S++;
    m_a = m_program.read_byte(S);
    m_t &= ~Z;
    if (!m_a)
    {
        m_t |= Z;
    }
}

void LH5801::op_pop_word(Pair *reg)
{
    reg->w.l = (m_program.read_byte(S + 1) << 8) | m_program.read_byte(S + 2);
    S += 2;
    // z flag?
}

void LH5801::op_rtn()
{
    P = (m_program.read_byte(S + 1) << 8) | m_program.read_byte(S + 2);
    S += 2;
}

void LH5801::op_rti()
{
    P = (m_program.read_byte(S + 1) << 8) | m_program.read_byte(S + 2);
    m_t = m_program.read_byte(S + 3);
    S += 3;
}

void LH5801::op_push(uint8_t data)
{
    m_program.write_byte(S--, data);
}

void LH5801::op_push_word(uint16_t data)
{
    m_program.write_byte(S--, data & 0xff);
    m_program.write_byte(S--, data >> 8);
}

void LH5801::op_jmp(uint16_t adr)
{
    P = adr;
}

void LH5801::op_branch_plus(int taken)
{
    uint8_t t = m_program.read_byte(P++);
    if (taken)
    {
        m_icount -= 3;
        P += t;
    }
}

void LH5801::op_branch_minus(int taken)
{
    uint8_t t = m_program.read_byte(P++);
    if (taken)
    {
        m_icount -= 3;
        P -= t;
    }
}

void LH5801::op_lop()
{
    uint8_t t = m_program.read_byte(P++);
    m_icount -= 8;
    if (UL--)
    {
        m_icount -= 3;
        P -= t;
    }
}

void LH5801::op_sjp()
{
    uint16_t n = op_readop_word();
    op_push_word(P);
    P = n;
}

void LH5801::op_vector(int taken, int nr)
{
    if (taken)
    {
        op_push_word(P);
        P = m_program.read_byte(0xff00 + nr) << 8;
        P |= m_program.read_byte(0xff00 + nr + 1);
        m_icount -= 13;
    }
    m_t &= ~Z; // after the jump?
}

void LH5801::op_aex()
{
    m_a = (m_a << 4) | (m_a >> 4);
    // flags?
}

void LH5801::op_drl(Bus &space, int adr)
{
    uint16_t t = m_a | (space.read_byte(adr) << 8);
    m_a = t >> 8;
    space.write_byte(adr, t >> 4);
}

void LH5801::op_drr(Bus &space, int adr)
{
    uint16_t t = space.read_byte(adr) | (m_a << 8);
    m_a = t;
    space.write_byte(adr, t >> 4);
}

void LH5801::op_rol()
{
    int n = m_a;
    m_a = (n << 1) | (m_t & C);
    m_t &= ~(H | V | Z | C);
    if (n & 0x80)
        m_t |= C;
    if (!m_a)
        m_t |= Z;
    if (m_a & 0x10)
        m_t |= H;
    if ((BIT(n, 6) && !BIT(n, 7)) || (!BIT(n, 6) && BIT(n, 7)))
        m_t |= V;
}

void LH5801::op_ror()
{
    int n = m_a;
    m_a = (n | ((m_t & C) << 8)) >> 1;
    m_t &= ~(H | V | Z | C);
    if (n & 0x01)
        m_t |= C;
    if (!m_a)
        m_t |= Z;
    if (m_a & 0x08)
        m_t |= H;
    if ((BIT(n, 0) && BIT(m_a, 1)) || (BIT(m_a, 0) && BIT(n, 1)))
        m_t |= V;
}

void LH5801::op_shl()
{
    int n = m_a;
    m_a <<= 1;
    m_t &= ~(H | V | Z | C);
    if (n & 0x80)
        m_t |= C;
    if (!m_a)
        m_t |= Z;
    if (m_a & 0x10)
        m_t |= H;
    if ((BIT(n, 6) && !BIT(n, 7)) || (!BIT(n, 6) && BIT(n, 7)))
        m_t |= V;
}

void LH5801::op_shr()
{
    int n = m_a;
    m_a >>= 1;
    m_t &= ~(H | V | Z | C);
    if (n & 0x01)
        m_t |= C;
    if (!m_a)
        m_t |= Z;
    if (m_a & 0x08)
        m_t |= H;
    if ((BIT(n, 0) && BIT(m_a, 1)) || (BIT(m_a, 0) && BIT(n, 1)))
        m_t |= V;
}

void LH5801::op_am(int value)
{
    m_tm = value & 0x1ff; m_host->timerLoaded(m_tm);
}

void LH5801::op_ita()
{
    m_a = m_host->inPort();
    m_t &= ~Z;
    if (!m_a)
    {
        m_t |= Z;
    }
}

void LH5801::op_instruction_fd()
{
    int adr;

    int oper = m_program.read_byte(P++);
    switch (oper)
    {
    case 0x01:
        op_sbc(m_io.read_byte(X));
        m_icount -= 11;
        break;
    case 0x03:
        op_adc(m_io.read_byte(X));
        m_icount -= 11;
        break;
    case 0x05:
        op_lda(m_io.read_byte(X));
        m_icount -= 10;
        break;
    case 0x07:
        op_cpa(m_a, m_io.read_byte(X));
        m_icount -= 11;
        break;
    case 0x08: // TODO: What does this opcode actually do?
        X = X;
        m_icount -= 11;
        break;
    case 0x09:
        op_and(m_io.read_byte(X));
        m_icount -= 11;
        break;
    case 0x0a:
        op_pop_word(&m_x);
        m_icount -= 15;
        break;
    case 0x0b:
        op_ora(m_io.read_byte(X));
        m_icount -= 11;
        break;
    case 0x0c:
        op_dcs(m_io.read_byte(X));
        m_icount -= 17;
        break;
    case 0x0d:
        op_eor(m_io.read_byte(X));
        m_icount -= 11;
        break;
    case 0x0e:
        m_io.write_byte(X, m_a);
        m_icount -= 10;
        break;
    case 0x0f:
        op_bit(m_io.read_byte(X), m_a);
        m_icount -= 11;
        break;
    case 0x11:
        op_sbc(m_io.read_byte(Y));
        m_icount -= 11;
        break;
    case 0x13:
        op_adc(m_io.read_byte(Y));
        m_icount -= 11;
        break;
    case 0x15:
        op_lda(m_io.read_byte(Y));
        m_icount -= 10;
        break;
    case 0x17:
        op_cpa(m_a, m_io.read_byte(Y));
        m_icount -= 11;
        break;
    case 0x18:
        X = Y;
        m_icount -= 11;
        break;
    case 0x19:
        op_and(m_io.read_byte(Y));
        m_icount -= 11;
        break;
    case 0x1a:
        op_pop_word(&m_y);
        m_icount -= 15;
        break;
    case 0x1b:
        op_ora(m_io.read_byte(Y));
        m_icount -= 11;
        break;
    case 0x1c:
        op_dcs(m_io.read_byte(Y));
        m_icount -= 17;
        break;
    case 0x1d:
        op_eor(m_io.read_byte(Y));
        m_icount -= 11;
        break;
    case 0x1e: m_io.write_byte(Y,m_a);
        m_icount -= 10;
        break;
    case 0x1f:
        op_bit(m_io.read_byte(Y),m_a);
        m_icount -= 11;
        break;
    case 0x21:
        op_sbc(m_io.read_byte(U));
        m_icount -= 11;
        break;
    case 0x23:
        op_adc(m_io.read_byte(U));
        m_icount -= 11;
        break;
    case 0x25:
        op_lda(m_io.read_byte(U));
        m_icount -= 10;
        break;
    case 0x27:
        op_cpa(m_a, m_io.read_byte(U));
        m_icount -= 11;
        break;
    case 0x28:
        X = U;
        m_icount -= 11;
        break;
    case 0x29:
        op_and(m_io.read_byte(U));
        m_icount -= 11;
        break;
    case 0x2a:
        op_pop_word(&m_u);
        m_icount -= 15;
        break;
    case 0x2b:
        op_ora(m_io.read_byte(U));
        m_icount -= 11;
        break;
    case 0x2c:
        op_dcs(m_io.read_byte(U));
        m_icount -= 17;
        break;
    case 0x2d:
        op_eor(m_io.read_byte(U));
        m_icount -= 11;
        break;
    case 0x2e: m_io.write_byte(U,m_a);
        m_icount -= 10;
        break;
    case 0x2f:
        op_bit(m_io.read_byte(U),m_a);
        m_icount -= 11;
        break;
    case 0x40:
        op_inc(&XH);
        m_icount -= 9;
        break;
    case 0x42:
        op_dec(&XH);
        m_icount -= 9;
        break;
    case 0x48:
        X = S;
        m_icount -= 11;
        break;
    case 0x49:
        op_and_mem(m_io, X, m_program.read_byte(P++));
        m_icount -= 17;
        break;
    case 0x4a: // What does this opcode actually do?
        X = X;
        m_icount -= 11;
        break;
    case 0x4b:
        op_ora_mem(m_io, X, m_program.read_byte(P++));
        m_icount -= 17;
        break;
    case 0x4c: /*off*/
        m_bf = 0;
        m_icount -= 8;
        break;
    case 0x4d:
        op_bit(m_io.read_byte(X), m_program.read_byte(P++));
        m_icount -= 14;
        break;
    case 0x4e:
        S = X;
        m_icount -= 11;
        break;
    case 0x4f:
        op_add_mem(m_io, X, m_program.read_byte(P++));
        m_icount -= 17;
        break;
    case 0x50:
        op_inc(&YH);
        m_icount -= 9;
        break;
    case 0x52:
        op_dec(&YH);
        m_icount -= 9;
        break;
    case 0x58:
        X = P;
        m_icount -= 11;
        break;
    case 0x59:
        op_and_mem(m_io, Y, m_program.read_byte(P++));
        m_icount -= 17;
        break;
    case 0x5a:
        Y = X;
        m_icount -= 11;
        break;
    case 0x5b:
        op_ora_mem(m_io, Y, m_program.read_byte(P++));
        m_icount -= 17;
        break;
    case 0x5d:
        op_bit(m_io.read_byte(Y), m_program.read_byte(P++));
        m_icount -= 14;
        break;
    case 0x5e:
        op_jmp(X);
        m_icount -= 11;
        break; // P=X
    case 0x5f:
        op_add_mem(m_io, Y, m_program.read_byte(P++));
        m_icount -= 17;
        break;
    case 0x60:
        op_inc(&UH);
        m_icount -= 9;
        break;
    case 0x62:
        op_dec(&UH);
        m_icount -= 9;
        break;
    case 0x69:
        op_and_mem(m_io, U, m_program.read_byte(P++));
        m_icount -= 17;
        break;
    case 0x6a:
        U = X;
        m_icount -= 11;
        break;
    case 0x6b:
        op_ora_mem(m_io, U, m_program.read_byte(P++));
        m_icount -= 17;
        break;
    case 0x6d:
        op_bit(m_io.read_byte(U), m_program.read_byte(P++));
        m_icount -= 14;
        break;
    case 0x6f:
        op_add_mem(m_io, U, m_program.read_byte(P++));
        m_icount -= 17;
        break;
    case 0x81: /*sie*/
        m_t |= IE;
        m_icount -= 8;
        break;
    case 0x88:
        op_push_word(X);
        m_icount -= 14;
        break;
    case 0x8a:
        op_pop();
        m_icount -= 12;
        break;
    case 0x8c:
        op_dca(m_io.read_byte(X));
        m_icount -= 19;
        break;
    case 0x8e:
        /*cdv clears internal divider*/
        m_icount -= 8;
        break;
    case 0x98:
        op_push_word(Y);
        m_icount -= 14;
        break;
    case 0x9c:
        op_dca(m_io.read_byte(Y));
        m_icount -= 19;
        break;
    case 0xa1:
        op_sbc(m_io.read_byte(op_readop_word()));
        m_icount -= 17;
        break;
    case 0xa3:
        op_adc(m_io.read_byte(op_readop_word()));
        m_icount -= 17;
        break;
    case 0xa5:
        op_lda(m_io.read_byte(op_readop_word()));
        m_icount -= 16;
        break;
    case 0xa7:
        op_cpa(m_a, m_io.read_byte(op_readop_word()));
        m_icount -= 17;
        break;
    case 0xa8:
        op_push_word(U);
        m_icount -= 14;
        break;
    case 0xa9:
        op_and(m_io.read_byte(op_readop_word()));
        m_icount -= 17;
        break;
    case 0xaa:
        op_lda(m_t);
        m_icount -= 9;
        break;
    case 0xab:
        op_ora(m_io.read_byte(op_readop_word()));
        m_icount -= 17;
        break;
    case 0xac:
        op_dca(m_io.read_byte(U));
        m_icount -= 19;
        break;
    case 0xad:
        op_eor(m_io.read_byte(op_readop_word()));
        m_icount -= 17;
        break;
    case 0xae:
        m_io.write_byte(op_readop_word(), m_a);
        m_icount -= 16;
        break;
    case 0xaf:
        op_bit(m_io.read_byte(op_readop_word()), m_a);
        m_icount -= 17;
        break;
    case 0xb1: /*hlt*/
        m_icount -= 8;
        break;
    case 0xba:
        op_ita();
        m_icount -= 9;
        break;
    case 0xbe: /*rie*/
        m_t &= ~IE;
        m_icount -= 8;
        break;
    case 0xc0: /*rdp*/
        m_dp = 0;
        m_icount -= 8;
        break;
    case 0xc1:
        m_dp = 1; /*sdp*/
        m_icount -= 8;
        break;
    case 0xc8:
        op_push(m_a);
        m_icount -= 11;
        break;
    case 0xca:
        op_adr(&m_x);
        m_icount -= 11;
        break;
    case 0xcc:
        /*atp sends a to data bus*/
        m_icount -= 9;
        break;
    case 0xce:
        op_am(m_a);
        m_icount -= 9;
        break;
    case 0xd3:
        op_drr(m_io, X);
        m_icount -= 16;
        break;
    case 0xd7:
        op_drl(m_io, X);
        m_icount -= 16;
        break;
    case 0xda:
        op_adr(&m_y);
        m_icount -= 11;
        break;
    case 0xde:
        op_am(m_a | 0x100);
        m_icount -= 9;
        break;
    case 0xea:
        op_adr(&m_u);
        m_icount -= 11;
        break;
    case 0xe9:
        adr = op_readop_word();
        op_and_mem(m_io, adr, m_program.read_byte(P++));
        m_icount -= 23;
        break;
    case 0xeb:
        adr = op_readop_word();
        op_ora_mem(m_io, adr, m_program.read_byte(P++));
        m_icount -= 23;
        break;
    case 0xec:
        m_t = m_a;
        m_icount -= 9;
        break;
    case 0xed:
        adr = op_readop_word();
        op_bit(m_io.read_byte(adr), m_program.read_byte(P++));
        m_icount -= 20;
        break;
    case 0xef:
        adr = op_readop_word();
        op_add_mem(m_io, adr, m_program.read_byte(P++));
        m_icount -= 23;
        break;

    default:
        break;
}
}

void LH5801::op_instruction()
{
    int adr;

    int oper = m_program.read_byte(P++);
    switch (oper) {
    case 0x00:
        op_sbc(XL);
        m_icount -= 6;
        break;
    case 0x01:
        op_sbc(m_program.read_byte(X));
        m_icount -= 7;
        break;
    case 0x02:
        op_adc(XL);
        m_icount -= 6;
        break;
    case 0x03:
        op_adc(m_program.read_byte(X));
        m_icount -= 7;
        break;
    case 0x04:
        op_lda(XL);
        m_icount -= 5;
        break;
    case 0x05:
        op_lda(m_program.read_byte(X));
        m_icount -= 6;
        break;
    case 0x06:
        op_cpa(m_a, XL);
        m_icount -= 6;
        break;
    case 0x07:
        op_cpa(m_a, m_program.read_byte(X));
        m_icount -= 7;
        break;
    case 0x08:
        XH = m_a;
        m_icount -= 5;
        break;
    case 0x09:
        op_and(m_program.read_byte(X));
        m_icount -= 7;
        break;
    case 0x0a:
        XL = m_a;
        m_icount -= 5;
        break;
    case 0x0b:
        op_ora(m_program.read_byte(X));
        m_icount -= 7;
        break;
    case 0x0c:
        op_dcs(m_program.read_byte(X));
        m_icount -= 13;
        break;
    case 0x0d:
        op_eor(m_program.read_byte(X));
        m_icount -= 7;
        break;
    case 0x0e:
        m_program.write_byte(X,m_a);
        m_icount -= 6;
        break;
    case 0x0f:
        op_bit(m_program.read_byte(X),m_a);
        m_icount -= 7;
        break;
    case 0x10:
        op_sbc(YL);
        m_icount -= 6;
        break;
    case 0x11:
        op_sbc(m_program.read_byte(Y));
        m_icount -= 7;
        break;
    case 0x12:
        op_adc(YL);
        m_icount -= 6;
        break;
    case 0x13:
        op_adc(m_program.read_byte(Y));
        m_icount -= 7;
        break;
    case 0x14:
        op_lda(YL);
        m_icount -= 5;
        break;
    case 0x15:
        op_lda(m_program.read_byte(Y));
        m_icount -= 6;
        break;
    case 0x16:
        op_cpa(m_a, YL);
        m_icount -= 6;
        break;
    case 0x17:
        op_cpa(m_a, m_program.read_byte(Y));
        m_icount -= 7;
        break;
    case 0x18:
        YH = m_a;
        m_icount -= 5;
        break;
    case 0x19:
        op_and(m_program.read_byte(Y));
        m_icount -= 7;
        break;
    case 0x1a:
        YL = m_a;
        m_icount -= 5;
        break;
    case 0x1b:
        op_ora(m_program.read_byte(Y));
        m_icount -= 7;
        break;
    case 0x1c:
        op_dcs(m_program.read_byte(Y));
        m_icount -= 13;
        break;
    case 0x1d:
        op_eor(m_program.read_byte(Y));
        m_icount -= 7;
        break;
    case 0x1e: m_program.write_byte(Y,m_a);
        m_icount -= 6;
        break;
    case 0x1f:
        op_bit(m_program.read_byte(Y),m_a);
        m_icount -= 7;
        break;
    case 0x20:
        op_sbc(UL);
        m_icount -= 6;
        break;
    case 0x21:
        op_sbc(m_program.read_byte(U));
        m_icount -= 7;
        break;
    case 0x22:
        op_adc(UL);
        m_icount -= 6;
        break;
    case 0x23:
        op_adc(m_program.read_byte(U));
        m_icount -= 7;
        break;
    case 0x24:
        op_lda(UL);
        m_icount -= 5;
        break;
    case 0x25:
        op_lda(m_program.read_byte(U));
        m_icount -= 6;
        break;
    case 0x26:
        op_cpa(m_a, UL);
        m_icount -= 6;
        break;
    case 0x27:
        op_cpa(m_a, m_program.read_byte(U));
        m_icount -= 7;
        break;
    case 0x28:
        UH = m_a;
        m_icount -= 5;
        break;
    case 0x29:
        op_and(m_program.read_byte(U));
        m_icount -= 7;
        break;
    case 0x2a:
        UL = m_a;
        m_icount -= 5;
        break;
    case 0x2b:
        op_ora(m_program.read_byte(U));
        m_icount -= 7;
        break;
    case 0x2c:
        op_dcs(m_program.read_byte(U));
        m_icount -= 13;
        break;
    case 0x2d:
        op_eor(m_program.read_byte(U));
        m_icount -= 7;
        break;
    case 0x2e:
        m_program.write_byte(U, m_a);
        m_icount -= 6;
        break;
    case 0x2f:
        op_bit(m_program.read_byte(U), m_a);
        m_icount -= 7;
        break;
    case 0x38: /*nop*/
        m_icount -= 5;
        break;
    case 0x40:
        op_inc(&XL);
        m_icount -= 5;
        break;
    case 0x41:
        op_sin(&m_x);
        m_icount -= 6;
        break;
    case 0x42:
        op_dec(&XL);
        m_icount -= 5;
        break;
    case 0x43:
        op_sde(&m_x);
        m_icount -= 6;
        break;
    case 0x44: X++;
        m_icount -= 5;
        break;
    case 0x45:
        op_lin(&m_x);
        m_icount -= 6;
        break;
    case 0x46: X--;
        m_icount -= 5;
        break;
    case 0x47:
        op_lde(&m_x);
        m_icount -= 6;
        break;
    case 0x48: XH=m_program.read_byte(P++);
        m_icount -= 6;
        break;
    case 0x49:
        op_and_mem(m_program, X, m_program.read_byte(P++));
        m_icount -= 13;
        break;
    case 0x4a: XL=m_program.read_byte(P++);
        m_icount -= 6;
        break;
    case 0x4b:
        op_ora_mem(m_program, X, m_program.read_byte(P++));
        m_icount -= 13;
        break;
    case 0x4c:
        op_cpa(XH, m_program.read_byte(P++));
        m_icount -= 7;
        break;
    case 0x4d:
        op_bit(m_program.read_byte(X), m_program.read_byte(P++));
        m_icount -= 10;
        break;
    case 0x4e:
        op_cpa(XL, m_program.read_byte(P++));
        m_icount -= 7;
        break;
    case 0x4f:
        op_add_mem(m_program, X, m_program.read_byte(P++));
        m_icount -= 13;
        break;
    case 0x50:
        op_inc(&YL);
        m_icount -= 5;
        break;
    case 0x51:
        op_sin(&m_y);
        m_icount -= 6;
        break;
    case 0x52:
        op_dec(&YL);
        m_icount -= 5;
        break;
    case 0x53:
        op_sde(&m_y);
        m_icount -= 6;
        break;
    case 0x54: Y++;
        m_icount -= 5;
        break;
    case 0x55:
        op_lin(&m_y);
        m_icount -= 6;
        break;
    case 0x56: Y--;
        m_icount -= 5;
        break;
    case 0x57:
        op_lde(&m_y);
        m_icount -= 6;
        break;
    case 0x58: YH=m_program.read_byte(P++);
        m_icount -= 6;
        break;
    case 0x59:
        op_and_mem(m_program, Y, m_program.read_byte(P++));
        m_icount -= 13;
        break;
    case 0x5a: YL=m_program.read_byte(P++);
        m_icount -= 6;
        break;
    case 0x5b:
        op_ora_mem(m_program, Y, m_program.read_byte(P++));
        m_icount -= 13;
        break;
    case 0x5c:
        op_cpa(YH, m_program.read_byte(P++));
        m_icount -= 7;
        break;
    case 0x5d:
        op_bit(m_program.read_byte(Y), m_program.read_byte(P++));
        m_icount -= 10;
        break;
    case 0x5e:
        op_cpa(YL, m_program.read_byte(P++));
        m_icount -= 7;
        break;
    case 0x5f:
        op_add_mem(m_program, Y, m_program.read_byte(P++));
        m_icount -= 13;
        break;
    case 0x60:
        op_inc(&UL);
        m_icount -= 5;
        break;
    case 0x61:
        op_sin(&m_u);
        m_icount -= 6;
        break;
    case 0x62:
        op_dec(&UL);
        m_icount -= 5;
        break;
    case 0x63:
        op_sde(&m_u);
        m_icount -= 6;
        break;
    case 0x64: U++;
        m_icount -= 5;
        break;
    case 0x65:
        op_lin(&m_u);
        m_icount -= 6;
        break;
    case 0x66: U--;
        m_icount -= 5;
        break;
    case 0x67:
        op_lde(&m_u);
        m_icount -= 6;
        break;
    case 0x68: UH=m_program.read_byte(P++);
        m_icount -= 6;
        break;
    case 0x69:
        op_and_mem(m_program, U, m_program.read_byte(P++));
        m_icount -= 13;
        break;
    case 0x6a: UL=m_program.read_byte(P++);
        m_icount -= 6;
        break;
    case 0x6b:
        op_ora_mem(m_program, U, m_program.read_byte(P++));
        m_icount -= 13;
        break;
    case 0x6c:
        op_cpa(UH, m_program.read_byte(P++));
        m_icount -= 7;
        break;
    case 0x6d:
        op_bit(m_program.read_byte(U), m_program.read_byte(P++));
        m_icount -= 10;
        break;
    case 0x6e:
        op_cpa(UL, m_program.read_byte(P++));
        m_icount -= 7;
        break;
    case 0x6f:
        op_add_mem(m_program, U, m_program.read_byte(P++));
        m_icount -= 13;
        break;
    case 0x80:
        op_sbc(XH);
        m_icount -= 6;
        break;
    case 0x81:
        op_branch_plus(!(m_t&C));
        m_icount -= 8;
        break;
    case 0x82:
        op_adc(XH);
        m_icount -= 6;
        break;
    case 0x83:
        op_branch_plus(m_t&C);
        m_icount -= 8;
        break;
    case 0x84:
        op_lda(XH);
        m_icount -= 5;
        break;
    case 0x85:
        op_branch_plus(!(m_t&H));
        m_icount -= 8;
        break;
    case 0x86:
        op_cpa(m_a, XH);
        m_icount -= 6;
        break;
    case 0x87:
        op_branch_plus(m_t&H);
        m_icount -= 8;
        break;
    case 0x88:
        op_lop();
        break;
    case 0x89:
        op_branch_plus(!(m_t&Z));
        m_icount -= 8;
        break;
    case 0x8a:
        op_rti();
        m_icount -= 14;
        break;
    case 0x8b:
        op_branch_plus(m_t&Z);
        m_icount -= 8;
        break;
    case 0x8c:
        op_dca(m_program.read_byte(X));
        m_icount -= 15;
        break;
    case 0x8d:
        op_branch_plus(!(m_t&V));
        m_icount -= 8;
        break;
    case 0x8e:
        op_branch_plus(1);
        m_icount -= 5;
        break;
    case 0x8f:
        op_branch_plus(m_t&V);
        m_icount -= 8;
        break;
    case 0x90:
        op_sbc(YH);
        m_icount -= 6;
        break;
    case 0x91:
        op_branch_minus(!(m_t&C));
        m_icount -= 8;
        break;
    case 0x92:
        op_adc(YH);
        m_icount -= 6;
        break;
    case 0x93:
        op_branch_minus(m_t&C);
        m_icount -= 8;
        break;
    case 0x94:
        op_lda(YH);
        m_icount -= 5;
        break;
    case 0x95:
        op_branch_minus(!(m_t&H));
        m_icount -= 8;
        break;
    case 0x96:
        op_cpa(m_a, YH);
        m_icount -= 6;
        break;
    case 0x97:
        op_branch_minus(m_t&H);
        m_icount -= 8;
        break;
    case 0x99:
        op_branch_minus(!(m_t&Z));
        m_icount -= 8;
        break;
    case 0x9a:
        op_rtn();
        m_icount -= 11;
        break;
    case 0x9b:
        op_branch_minus(m_t&Z);
        m_icount -= 8;
        break;
    case 0x9c:
        op_dca(m_program.read_byte(Y));
        m_icount -= 15;
        break;
    case 0x9d:
        op_branch_minus(!(m_t&V));
        m_icount -= 8;
        break;
    case 0x9e:
        op_branch_minus(1);
        m_icount -= 6;
        break;
    case 0x9f:
        op_branch_minus(m_t&V);
        m_icount -= 8;
        break;
    case 0xa0:
        op_sbc(UH);
        m_icount -= 6;
        break;
    case 0xa2:
        op_adc(UH);
        m_icount -= 6;
        break;
    case 0xa1:
        op_sbc(m_program.read_byte(op_readop_word()));
        m_icount -= 13;
        break;
    case 0xa3:
        op_adc(m_program.read_byte(op_readop_word()));
        m_icount -= 13;
        break;
    case 0xa4:
        op_lda(UH);
        m_icount -= 5;
        break;
    case 0xa5:
        op_lda(m_program.read_byte(op_readop_word()));
        m_icount -= 12;
        break;
    case 0xa6:
        op_cpa(m_a, UH);
        m_icount -= 6;
        break;
    case 0xa7:
        op_cpa(m_a, m_program.read_byte(op_readop_word()));
        m_icount -= 13;
        break;
    case 0xa8: /*spv*/
        m_pv = 1;
        m_icount -= 4;
        break;
    case 0xa9:
        op_and(m_program.read_byte(op_readop_word()));
        m_icount -= 13;
        break;
    case 0xaa:
        S = op_readop_word();
        m_icount -= 6;
        break;
    case 0xab:
        op_ora(m_program.read_byte(op_readop_word()));
        m_icount -= 13;
        break;
    case 0xac:
        op_dca(m_program.read_byte(U));
        m_icount -= 15;
        break;
    case 0xad:
        op_eor(m_program.read_byte(op_readop_word()));
        m_icount -= 13;
        break;
    case 0xae:
        m_program.write_byte(op_readop_word(), m_a);
        m_icount -= 12;
        break;
    case 0xaf:
        op_bit(m_program.read_byte(op_readop_word()), m_a);
        m_icount -= 13;
        break;
    case 0xb1:
        op_sbc(m_program.read_byte(P++));
        m_icount -= 7;
        break;
    case 0xb3:
        op_adc(m_program.read_byte(P++));
        m_icount -= 7;
        break;
    case 0xb5:
        op_lda(m_program.read_byte(P++));
        m_icount -= 6;
        break;
    case 0xb7:
        op_cpa(m_a, m_program.read_byte(P++));
        m_icount -= 7;
        break;
    case 0xb8: /*rpv*/
        m_pv = 0;
        m_icount -= 4;
        break;
    case 0xb9:
        op_and(m_program.read_byte(P++));
        m_icount -= 7;
        break;
    case 0xba:
        op_jmp(op_readop_word());
        m_icount -= 12;
        break;
    case 0xbb:
        op_ora(m_program.read_byte(P++));
        m_icount -= 7;
        break;
    case 0xbd:
        op_eor(m_program.read_byte(P++));
        m_icount -= 7;
        break;
    case 0xbe:
        op_sjp();
        m_icount -= 19;
        break;
    case 0xbf:
        op_bit(m_a, m_program.read_byte(P++));
        m_icount -= 7;
        break;
    case 0xc1:
        op_vector(!(m_t&C), m_program.read_byte(P++));
        m_icount -= 8;
        break;
    case 0xc3:
        op_vector(m_t&C, m_program.read_byte(P++));
        m_icount -= 8;
        break;
    case 0xc5:
        op_vector(!(m_t&H), m_program.read_byte(P++));
        m_icount -= 8;
        break;
    case 0xc7:
        op_vector(m_t&H, m_program.read_byte(P++));
        m_icount -= 8;
        break;
    case 0xc9:
        op_vector(!(m_t&Z), m_program.read_byte(P++));
        m_icount -= 8;
        break;
    case 0xcb:
        op_vector(m_t & Z, m_program.read_byte(P++));
        m_icount -= 8;
        break;
    case 0xcd:
        op_vector(1, m_program.read_byte(P++));
        m_icount -= 7;
        break;
    case 0xcf:
        op_vector(m_t & V, m_program.read_byte(P++));
        m_icount -= 8;
        break;
    case 0xd1:
        op_ror();
        m_icount -= 6;
        break;
    case 0xd3:
        op_drr(m_program, X);
        m_icount -= 12;
        break;
    case 0xd5:
        op_shr();
        m_icount -= 6;
        break;
    case 0xd7:
        op_drl(m_program, X);
        m_icount -= 12;
        break;
    case 0xd9:
        op_shl();
        m_icount -= 6;
        break;
    case 0xdb:
        op_rol();
        m_icount -= 6;
        break;
    case 0xdd:
        op_inc(&m_a);
        m_icount -= 5;
        break;
    case 0xdf:
        op_dec(&m_a);
        m_icount -= 5;
        break;
    case 0xe1:
        m_pu = 1; m_host->speaker(1); /*spu*/
        m_icount -= 4;
        break;
    case 0xe3:
        m_pu = 0; m_host->speaker(0); /*rpu*/
        m_icount -= 4;
        break;
    case 0xe9:
        adr = op_readop_word();
        op_and_mem(m_program, adr, m_program.read_byte(P++));
        m_icount -= 19;
        break;
    case 0xeb:
        adr = op_readop_word();
        op_ora_mem(m_program, adr, m_program.read_byte(P++));
        m_icount -= 19;
        break;
    case 0xed:
        adr = op_readop_word();
        op_bit(m_program.read_byte(adr), m_program.read_byte(P++));
        m_icount -= 16;
        break;
    case 0xef:
        adr = op_readop_word();
        op_add_mem(m_program, adr, m_program.read_byte(P++));
        m_icount -= 19;
        break;
    case 0xf1:
        op_aex();
        m_icount -= 6;
        break;
    case 0xf5: /*tin*/
        m_program.write_byte(Y++, m_program.read_byte(X++));
        m_icount -= 7;
        break;
    case 0xf7: /*cin*/
        op_cpa(m_a, m_program.read_byte(X++));
        m_icount -= 7;
        break;
    case 0xf9:
        m_t &= ~C;
        m_icount -= 4;
        break;
    case 0xfb:
        m_t |= C;
        m_icount -= 4;
        break;
    case 0xfd:
        op_instruction_fd();
        break;
    case 0xc0: case 0xc2: case 0xc4: case 0xc6:
    case 0xc8: case 0xca: case 0xcc: case 0xce:
    case 0xd0: case 0xd2: case 0xd4: case 0xd6:
    case 0xd8: case 0xda: case 0xdc: case 0xde:
    case 0xe0: case 0xe2: case 0xe4: case 0xe6:
    case 0xe8: case 0xea: case 0xec: case 0xee:
    case 0xf0: case 0xf2: case 0xf4: case 0xf6:
    case 0xf8: case 0xfa: case 0xfc: case 0xfe:
        op_vector(1, oper);
        m_icount -= 4;
        break;
    default:
        break;
}

}
