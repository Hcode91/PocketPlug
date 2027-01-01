// PocketPlug - NEC uPD7801 and uPD78C06 processors. See upd7801.h (made by a script from MAME's cpu/upd7810).
// SPDX-License-Identifier: BSD-3-Clause
// copyright-holders:Juergen Buchmueller
#include "upd7801.h"

void Upd7801::setup()
{
	if (m_kind == K7801) { m_op48 = s_op48_7801; m_op4C = s_op4C_7801; m_op4D = s_op4D_7801; m_op60 = s_op60_7801; m_op64 = s_op64_7801; m_op70 = s_op70_7801; m_op74 = s_op74_7801; m_opXX = s_opXX_7801; }
	else { m_op48 = s_op48_78c06; m_op4C = s_op4C_78c06; m_op4D = s_op4D_78c06; m_op60 = s_op60_78c06; m_op64 = s_op64_78c06; m_op70 = s_op70_78c06; m_op74 = s_op74_78c06; m_opXX = s_opXX_78c06; }
	m_pa_pullups = m_pb_pullups = m_pc_pullups = m_pd_pullups = m_pf_pullups = 0xff;
}

static inline int BIT(int v, int n) { return v >> n & 1; }
enum { CLEAR_LINE, ASSERT_LINE };
#define PAR7(n) ((((n)>>6)^((n)>>5)^((n)>>4)^((n)>>3)^((n)>>2)^((n)>>1)^((n)))&1)
#define PAR8(n) ((((n)>>7)^((n)>>6)^((n)>>5)^((n)>>4)^((n)>>3)^((n)>>2)^((n)>>1)^((n)))&1)

#define PPC     m_ppc.w.l
#define PC      m_pc.w.l
#define PCL     m_pc.b.l
#define PCH     m_pc.b.h
#define PCD     m_pc.d
#define SP      m_sp.w.l
#define SPL     m_sp.b.l
#define SPH     m_sp.b.h
#define SPD     m_sp.d
#define PSW     m_psw
#define OP      m_op
#define OP2     m_op2
#define IFF     m_iff
#define EA      m_ea.w.l
#define EAL     m_ea.b.l
#define EAH     m_ea.b.h
#define VA      m_va.w.l
#define V       m_va.b.h
#define A       m_va.b.l
#define VAD     m_va.d
#define BC      m_bc.w.l
#define B       m_bc.b.h
#define C       m_bc.b.l
#define DE      m_de.w.l
#define D       m_de.b.h
#define E       m_de.b.l
#define HL      m_hl.w.l
#define H       m_hl.b.h
#define L       m_hl.b.l
#define EA2     m_ea2.w.l
#define VA2     m_va2.w.l
#define BC2     m_bc2.w.l
#define DE2     m_de2.w.l
#define HL2     m_hl2.w.l

#define OVC0    m_ovc0
#define OVC1    m_ovc1
#define OVCE    m_ovce
#define OVCF    m_ovcf
#define OVCS    m_ovcs
#define EDGES   m_edges

#define CNT0    m_cnt.b.l
#define CNT1    m_cnt.b.h
#define TM0     m_tm.b.l
#define TM1     m_tm.b.h
#define ECNT    m_ecnt.w.l
#define ECPT    m_ecnt.w.h
#define ETM0    m_etm.w.l
#define ETM1    m_etm.w.h

#define MA      m_ma
#define MB      m_mb
#define MCC     m_mcc
#define MC      m_mc
#define MM      m_mm
#define MF      m_mf
#define MT      m_mt
#define TMM     m_tmm
#define ETMM    m_etmm
#define EOM     m_eom
#define SML     m_sml
#define SMH     m_smh
#define PANM    m_panm
#define ANM     m_anm
#define MKL     m_mkl
#define MKH     m_mkh
#define ZCM     m_zcm

#define CR      m_cr
#define RXB     m_rxb
#define TXB     m_txb

#define RXD     m_rxd
#define TXD     m_txd
#define SCK     m_sck
#define TI      m_ti
#define TO      m_to
#define CI      m_ci
#define LV0     m_lv0
#define LV1     m_lv1
#define CO0     m_co0
#define CO1     m_co1

#define IRR     m_irr
#define ITF     m_itf


//**************************************************************************
//  MEMORY/OPCODE READ/WRITE
//**************************************************************************

#define RDOP(O)     O = m_opcodes.read_byte(PCD); PC++
#define RDOPARG(A)  A = m_opcodes.read_byte(PCD); PC++
#define RM(A)       m_program.read_byte(A)
#define WM(A,V)     m_program.write_byte(A,V)


//**************************************************************************
//  I/O PORTS
//**************************************************************************

/* port numbers for PA,PB,PC,PD and PF */
enum
{
	UPD7810_PORTA, UPD7810_PORTB, UPD7810_PORTC, UPD7810_PORTD, UPD7810_PORTF, UPD7807_PORTT
};



//**************************************************************************
//  PSW OPERATIONS
//**************************************************************************

#define ZHC_ADD(after,before,carry)     \
	if (after == 0) PSW |= Z; else PSW &= ~Z; \
	if (after == before) \
		PSW = (PSW&~CY) | (carry); \
	else if (after < before)            \
		PSW |= CY;          \
	else                                \
		PSW &= ~CY;             \
	if ((after & 15) < (before & 15))   \
		PSW |= HC;                      \
	else                                \
		PSW &= ~HC;

#define ZHC_SUB(after,before,carry)     \
	if (after == 0) PSW |= Z; else PSW &= ~Z; \
	if (before == after)                    \
		PSW = (PSW & ~CY) | (carry);    \
	else if (after > before)            \
		PSW |= CY;          \
	else                                \
		PSW &= ~CY;             \
	if ((after & 15) > (before & 15))   \
		PSW |= HC;                      \
	else                                \
		PSW &= ~HC;

#define SKIP_CY     if (CY == (PSW & CY)) PSW |= SK
#define SKIP_NC     if (0 == (PSW & CY)) PSW |= SK
#define SKIP_Z      if (Z == (PSW & Z)) PSW |= SK
#define SKIP_NZ     if (0 == (PSW & Z)) PSW |= SK

#define SET_Z(n)    if (n) PSW &= ~Z; else PSW |= Z

uint8_t Upd7801::RP(int port)
{
	uint8_t data = 0xff;
	switch (port)
	{
	case UPD7810_PORTA:
		if (m_ma && m_pa_in_cb)  // NS20031301 no need to read if the port is set as output
			m_pa_in = m_pa_in_cb(m_ma);
		data = (m_pa_in & m_ma) | (m_pa_out & ~m_ma);
		break;
	case UPD7810_PORTB:
		if (m_mb && m_pb_in_cb)  // NS20031301 no need to read if the port is set as output
			m_pb_in = m_pb_in_cb(m_mb);
		data = (m_pb_in & m_mb) | (m_pb_out & ~m_mb);
		break;
	case UPD7810_PORTC:
		data = read_pc();
		break;
	case UPD7810_PORTD:
		if (m_pd_in_cb)
			m_pd_in = m_pd_in_cb(0xff);
		switch (m_mm & 0x07)
		{
		case 0x00:          /* PD input mode, PF port mode */
			data = m_pd_in;
			break;
		case 0x01:          /* PD output mode, PF port mode */
			data = m_pd_out;
			break;
		default:            /* PD extension mode, PF port/extension mode */
			data = 0xff;    /* what do we see on the port here? */
			break;
		}
		break;
	case UPD7810_PORTF:
		if (m_mf && m_pf_in_cb)
			m_pf_in = m_pf_in_cb(m_mf);
		switch (m_mm & 0x06)
		{
		case 0x00:          /* PD input/output mode, PF port mode */
			data = (m_pf_in & m_mf) | (m_pf_out & ~m_mf);
			break;
		case 0x02:          /* PD extension mode, PF0-3 extension mode, PF4-7 port mode */
			data = (m_pf_in & m_mf) | (m_pf_out & ~m_mf);
			data |= 0x0f;   /* what would we see on the lower bits here? */
			break;
		case 0x04:          /* PD extension mode, PF0-5 extension mode, PF6-7 port mode */
			data = (m_pf_in & m_mf) | (m_pf_out & ~m_mf);
			data |= 0x3f;   /* what would we see on the lower bits here? */
			break;
		case 0x06:
			data = 0xff;    /* what would we see on the lower bits here? */
			break;
		}
		break;
	case UPD7807_PORTT: // NS20031301 partial implementation
		data = 0xff;
		break;
	default: break;
	}
	return data;
}

void Upd7801::WP(int port, uint8_t data)
{
	switch (port)
	{
	case UPD7810_PORTA:
		m_pa_out = data;
		data = (data & ~m_ma) | (m_pa_pullups & m_ma);
		m_pa_out_cb(data);
		break;
	case UPD7810_PORTB:
		m_pb_out = data;
		data = (data & ~m_mb) | (m_pb_pullups & m_mb);
		m_pb_out_cb(data);
		break;
	case UPD7810_PORTC:
		m_pc_out = data;
		write_pc(data);
		break;
	case UPD7810_PORTD:
		m_pd_out = data;
		switch (m_mm & 0x07)
		{
		case 0x00:          /* PD input mode, PF port mode */
			data = m_pd_pullups;
			break;
		case 0x01:          /* PD output mode, PF port mode */
			data = m_pd_out;
			break;
		default:            /* PD extension mode, PF port/extension mode */
			return;
		}
		m_pd_out_cb(data);
		break;
	case UPD7810_PORTF:
		m_pf_out = data;
		data = (data & ~m_mf) | (m_pf_pullups & m_mf);
		switch (m_mm & 0x06)
		{
		case 0x00:          /* PD input/output mode, PF port mode */
			break;
		case 0x02:          /* PD extension mode, PF0-3 extension mode, PF4-7 port mode */
			data |= 0x0f;   /* what would come out for the lower bits here? */
			break;
		case 0x04:          /* PD extension mode, PF0-5 extension mode, PF6-7 port mode */
			data |= 0x3f;   /* what would come out for the lower bits here? */
			break;
		case 0x06:
			data |= 0xff;   /* what would come out for the lower bits here? */
			break;
		}
		m_pf_out_cb(data);
		break;
	default: break;
	}
}

void Upd7801::write_smh(uint8_t data)
{
	if (!BIT(SMH, 2) && BIT(data, 2)) IRR |= INTFST;
	SMH = data;
}

void Upd7801::upd7810_to_output_change(int state)
{
	if ((SMH & 0x03) == 0x00 && state != TO)
		update_sio(1);
	TO = state;
	m_to_func(TO);

	if (m_mcc & 0x10)
		WP(UPD7810_PORTC, m_pc_out);
}

void Upd7801::upd7810_sio_output()
{
	/* shift out more bits? */
	if (m_txcnt > 0)
	{
		if (!(SML & 0x03) && (SMH & 0x20))
		{
			TXD = BIT(m_txs, 7);
			m_txs <<= 1;
		}
		else
		{
			TXD = m_txs & 1;
			m_txs >>= 1;
		}
		if (m_mcc & 0x01)
			WP(UPD7810_PORTC, m_pc_out);
		m_txcnt--;
		if (0 == m_txcnt)
			IRR |= INTFST;      /* serial transfer completed */
	}
	else
	if (SMH & 0x04) /* send enable ? */
	{
		/* nothing written into the transmitter buffer ? */
		if (0 == m_txbuf)
			return;
		m_txbuf = 0;

		if (SML & 0x03)         /* asynchronous mode ? */
		{
			switch (SML & 0xfc)
			{
			case 0x48:  /* 7bits, no parity, 1 stop bit */
			case 0x68:  /* 7bits, no parity, 1 stop bit (parity select = 1 but parity is off) */
				/* insert start bit in bit0, stop bit int bit8 */
				m_txs = (TXB << 1) | (1 << 8);
				m_txcnt = 9;
				break;
			case 0x4c:  /* 8bits, no parity, 1 stop bit */
			case 0x6c:  /* 8bits, no parity, 1 stop bit (parity select = 1 but parity is off) */
				/* insert start bit in bit0, stop bit int bit9 */
				m_txs = (TXB << 1) | (1 << 9);
				m_txcnt = 10;
				break;
			case 0x58:  /* 7bits, odd parity, 1 stop bit */
				/* insert start bit in bit0, parity in bit 8, stop bit in bit9 */
				m_txs = (TXB << 1) | (PAR7(TXB) << 8) | (1 << 9);
				m_txcnt = 10;
				break;
			case 0x5c:  /* 8bits, odd parity, 1 stop bit */
				/* insert start bit in bit0, parity in bit 9, stop bit int bit10 */
				m_txs = (TXB << 1) | (PAR8(TXB) << 9) | (1 << 10);
				m_txcnt = 11;
				break;
			case 0x78:  /* 7bits, even parity, 1 stop bit */
				/* insert start bit in bit0, parity in bit 8, stop bit in bit9 */
				m_txs = (TXB << 1) | ((PAR7(TXB) ^ 1) << 8) | (1 << 9);
				m_txcnt = 10;
				break;
			case 0x7c:  /* 8bits, even parity, 1 stop bit */
				/* insert start bit in bit0, parity in bit 9, stop bit int bit10 */
				m_txs = (TXB << 1) | ((PAR8(TXB) ^ 1) << 9) | (1 << 10);
				m_txcnt = 11;
				break;
			case 0xc8:  /* 7bits, no parity, 2 stop bits */
			case 0xe8:  /* 7bits, no parity, 2 stop bits (parity select = 1 but parity is off) */
				/* insert start bit in bit0, stop bits int bit8+9 */
				m_txs = (TXB << 1) | (3 << 8);
				m_txcnt = 10;
				break;
			case 0xcc:  /* 8bits, no parity, 2 stop bits */
			case 0xec:  /* 8bits, no parity, 2 stop bits (parity select = 1 but parity is off) */
				/* insert start bit in bit0, stop bits in bits9+10 */
				m_txs = (TXB << 1) | (3 << 9);
				m_txcnt = 11;
				break;
			case 0xd8:  /* 7bits, odd parity, 2 stop bits */
				/* insert start bit in bit0, parity in bit 8, stop bits in bits9+10 */
				m_txs = (TXB << 1) | (PAR7(TXB) << 8) | (3 << 9);
				m_txcnt = 11;
				break;
			case 0xdc:  /* 8bits, odd parity, 2 stop bits */
				/* insert start bit in bit0, parity in bit 9, stop bits int bit10+11 */
				m_txs = (TXB << 1) | (PAR8(TXB) << 9) | (3 << 10);
				m_txcnt = 12;
				break;
			case 0xf8:  /* 7bits, even parity, 2 stop bits */
				/* insert start bit in bit0, parity in bit 8, stop bits in bit9+10 */
				m_txs = (TXB << 1) | ((PAR7(TXB) ^ 1) << 8) | (3 << 9);
				m_txcnt = 11;
				break;
			case 0xfc:  /* 8bits, even parity, 2 stop bits */
				/* insert start bit in bit0, parity in bit 9, stop bits int bits10+10 */
				m_txs = (TXB << 1) | ((PAR8(TXB) ^ 1) << 9) | (1 << 10);
				m_txcnt = 12;
				break;
			}
		}
		else
		{
			/* synchronous mode */
			m_txs = TXB;
			m_txcnt = 8;
		}
	}
}

void Upd7801::upd7810_sio_input()
{
	if (0 == m_rxcnt && (SMH & 0x48) == 0x48 && !(SML & 0x03))
		m_rxcnt = 8;

	/* sample next bit? */
	if (m_rxcnt > 0)
	{
		RXD = 1;
		if (!(SML & 0x03) && (SMH & 0x20))
			m_rxs = (m_rxs << 1) | RXD;
		else
			m_rxs = (m_rxs >> 1) | ((uint16_t)RXD << 15);
		m_rxcnt--;
		if (0 == m_rxcnt)
		{
			/* reset the TSK bit */
			SMH &= ~0x40;
			/* serial receive completed interrupt */
			IRR |= INTFSR;
			/* now extract the data from the shift register */
			if (SML & 0x03)     /* asynchronous mode ? */
			{
				switch (SML & 0xfc)
				{
				case 0x48:  /* 7bits, no parity, 1 stop bit */
				case 0x68:  /* 7bits, no parity, 1 stop bit (parity select = 1 but parity is off) */
					m_rxs >>= 16 - 9;
					m_rxs |= ~0U << 9;
					RXB = (m_rxs >> 1) & 0x7f;
					if ((1 << 8) != (m_rxs & (1 | (1 << 8))))
						IRR |= INTER;   /* framing error */
					break;
				case 0x4c:  /* 8bits, no parity, 1 stop bit */
				case 0x6c:  /* 8bits, no parity, 1 stop bit (parity select = 1 but parity is off) */
					m_rxs >>= 16 - 10;
					m_rxs |= ~0U << 10;
					RXB = (m_rxs >> 1) & 0xff;
					if ((1 << 9) != (m_rxs & (1 | (1 << 9))))
						IRR |= INTER;   /* framing error */
					break;
				case 0x58:  /* 7bits, odd parity, 1 stop bit */
					m_rxs >>= 16 - 10;
					m_rxs |= ~0U << 10;
					RXB = (m_rxs >> 1) & 0x7f;
					if ((1 << 9) != (m_rxs & (1 | (1 << 9))))
						IRR |= INTER;   /* framing error */
					if (PAR7(RXB) != ((m_rxs >> 8) & 1))
						IRR |= INTER;   /* parity error */
					break;
				case 0x5c:  /* 8bits, odd parity, 1 stop bit */
					m_rxs >>= 16 - 11;
					m_rxs |= ~0U << 11;
					RXB = (m_rxs >> 1) & 0xff;
					if ((1 << 10) != (m_rxs & (1 | (1 << 10))))
						IRR |= INTER;   /* framing error */
					if (PAR8(RXB) != ((m_rxs >> 9) & 1))
						IRR |= INTER;   /* parity error */
					break;
				case 0x78:  /* 7bits, even parity, 1 stop bit */
					m_rxs >>= 16 - 10;
					m_rxs |= ~0U << 10;
					RXB = (m_rxs >> 1) & 0x7f;
					if ((1 << 9) != (m_rxs & (1 | (1 << 9))))
						IRR |= INTER;   /* framing error */
					if (PAR7(RXB) != ((m_rxs >> 8) & 1))
						IRR |= INTER;   /* parity error */
					break;
				case 0x7c:  /* 8bits, even parity, 1 stop bit */
					m_rxs >>= 16 - 11;
					m_rxs |= ~0U << 11;
					RXB = (m_rxs >> 1) & 0xff;
					if ((1 << 10) != (m_rxs & (1 | (1 << 10))))
						IRR |= INTER;   /* framing error */
					if (PAR8(RXB) != ((m_rxs >> 9) & 1))
						IRR |= INTER;   /* parity error */
					break;
				case 0xc8:  /* 7bits, no parity, 2 stop bits */
				case 0xe8:  /* 7bits, no parity, 2 stop bits (parity select = 1 but parity is off) */
					m_rxs >>= 16 - 10;
					m_rxs |= ~0U << 10;
					RXB = (m_rxs >> 1) & 0x7f;
					if ((3 << 9) != (m_rxs & (1 | (3 << 9))))
						IRR |= INTER;   /* framing error */
					if (PAR7(RXB) != ((m_rxs >> 8) & 1))
						IRR |= INTER;   /* parity error */
					break;
				case 0xcc:  /* 8bits, no parity, 2 stop bits */
				case 0xec:  /* 8bits, no parity, 2 stop bits (parity select = 1 but parity is off) */
					m_rxs >>= 16 - 11;
					m_rxs |= ~0U << 11;
					RXB = (m_rxs >> 1) & 0xff;
					if ((3 << 10) != (m_rxs & (1 | (3 << 10))))
						IRR |= INTER;   /* framing error */
					if (PAR8(RXB) != ((m_rxs >> 9) & 1))
						IRR |= INTER;   /* parity error */
					break;
				case 0xd8:  /* 7bits, odd parity, 2 stop bits */
					m_rxs >>= 16 - 11;
					m_rxs |= ~0U << 11;
					RXB = (m_rxs >> 1) & 0x7f;
					if ((3 << 10) != (m_rxs & (1 | (3 << 10))))
						IRR |= INTER;   /* framing error */
					if (PAR7(RXB) != ((m_rxs >> 8) & 1))
						IRR |= INTER;   /* parity error */
					break;
				case 0xdc:  /* 8bits, odd parity, 2 stop bits */
					m_rxs >>= 16 - 12;
					m_rxs |= ~0U << 12;
					RXB = (m_rxs >> 1) & 0xff;
					if ((3 << 11) != (m_rxs & (1 | (3 << 11))))
						IRR |= INTER;   /* framing error */
					if (PAR8(RXB) != ((m_rxs >> 9) & 1))
						IRR |= INTER;   /* parity error */
					break;
				case 0xf8:  /* 7bits, even parity, 2 stop bits */
					m_rxs >>= 16 - 11;
					m_rxs |= ~0U << 11;
					RXB = (m_rxs >> 1) & 0x7f;
					if ((3 << 10) != (m_rxs & (1 | (3 << 10))))
						IRR |= INTER;   /* framing error */
					if (PAR7(RXB) != ((m_rxs >> 8) & 1))
						IRR |= INTER;   /* parity error */
					break;
				case 0xfc:  /* 8bits, even parity, 2 stop bits */
					m_rxs >>= 16 - 12;
					m_rxs |= ~0U << 12;
					RXB = (m_rxs >> 1) & 0xff;
					if ((3 << 11) != (m_rxs & (1 | (3 << 11))))
						IRR |= INTER;   /* framing error */
					if (PAR8(RXB) != ((m_rxs >> 9) & 1))
						IRR |= INTER;   /* parity error */
					break;
				}
			}
			else if (SMH & 0x20)
			{
				RXB = m_rxs & 0xff;
			}
			else
			{
				RXB = m_rxs >> 8;
			}
		}
	}
	else
	if (SMH & 0x08) /* receive enable ? */
	{
		if (SML & 0x03)     /* asynchronous mode ? */
		{
			// start bit check
			RXD = 1;
			m_rxs = (m_rxs >> 1) | ((uint16_t)RXD << 15);
			if ((m_rxs & 0xc000) != 0x4000)
				return;

			switch (SML & 0xfc)
			{
			case 0x48:  /* 7bits, no parity, 1 stop bit */
			case 0x68:  /* 7bits, no parity, 1 stop bit (parity select = 1 but parity is off) */
				m_rxcnt = 9;
				break;
			case 0x4c:  /* 8bits, no parity, 1 stop bit */
			case 0x6c:  /* 8bits, no parity, 1 stop bit (parity select = 1 but parity is off) */
				m_rxcnt = 10;
				break;
			case 0x58:  /* 7bits, odd parity, 1 stop bit */
				m_rxcnt = 10;
				break;
			case 0x5c:  /* 8bits, odd parity, 1 stop bit */
				m_rxcnt = 11;
				break;
			case 0x78:  /* 7bits, even parity, 1 stop bit */
				m_rxcnt = 10;
				break;
			case 0x7c:  /* 8bits, even parity, 1 stop bit */
				m_rxcnt = 11;
				break;
			case 0xc8:  /* 7bits, no parity, 2 stop bits */
			case 0xe8:  /* 7bits, no parity, 2 stop bits (parity select = 1 but parity is off) */
				m_rxcnt = 10;
				break;
			case 0xcc:  /* 8bits, no parity, 2 stop bits */
			case 0xec:  /* 8bits, no parity, 2 stop bits (parity select = 1 but parity is off) */
				m_rxcnt = 11;
				break;
			case 0xd8:  /* 7bits, odd parity, 2 stop bits */
				m_rxcnt = 11;
				break;
			case 0xdc:  /* 8bits, odd parity, 2 stop bits */
				m_rxcnt = 12;
				break;
			case 0xf8:  /* 7bits, even parity, 2 stop bits */
				m_rxcnt = 11;
				break;
			case 0xfc:  /* 8bits, even parity, 2 stop bits */
				m_rxcnt = 12;
				break;
			}

			m_rxcnt--; // reduce by one since we already received the start bit at this point
		}
	}
}

void Upd7801::update_sio(int cycles)
{
	const int divider[] = { 2, 384 / 3, 24 / 3, 2 };
	const int prescale[] = { 1, 1, 16, 64 };
	const int interval = divider[SMH & 0x03] * prescale[SML & 0x03];

	OVCS += cycles;

	while (OVCS >= interval / 2)
	{
		OVCS -= (interval / 2);

		if (0 == (EDGES ^= 1))
			upd7810_sio_input(); // rising edge
		else
			upd7810_sio_output(); // falling edge
	}
}

void Upd7801::upd7810_write_TXB()
{
	m_txbuf = 1;
}

void Upd7801::device_reset_7810()
{
	m_ppc.d = 0;
	m_pc.d = 0;
	m_sp.d = 0;
	m_op = 0;
	m_op2 = 0;
	m_iff = 0;
	m_iff_pending = 0;
	m_psw = 0;
	m_ea.d = 0;
	m_va.d = 0;
	m_bc.d = 0;
	m_de.d = 0;
	m_hl.d = 0;
	m_ea2.d = 0;
	m_va2.d = 0;
	m_bc2.d = 0;
	m_de2.d = 0;
	m_hl2.d = 0;
	m_cnt.d = 0;
	m_tm.d = 0;
	m_ecnt.d = 0;
	m_etm.d = 0;
	MA = 0xff;
	MB = 0xff;
	MCC = 0;
	MC = 0xff;
	MM &= 8;
	MF = 0xff;
	m_mt = 0;
	TMM = 0xff;
	ETMM = 0xff;
	m_eom = 0;
	m_sml = 0;
	m_smh = 0;
	PANM = 0xff;
	m_anm = 0;
	MKL = 0xFF;
	MKH = 0xFF; // ??
	m_zcm = 0;
	m_pa_in = 0;
	m_pb_in = 0;
	m_pc_in = 0;
	m_pd_in = 0;
	m_pf_in = 0;
	m_pa_out = 0;
	m_pb_out = 0;
	m_pc_out = 0;
	m_pd_out = 0;
	m_pf_out = 0;
	m_cr[0] = 0;
	m_cr[1] = 0;
	m_cr[2] = 0;
	m_cr[3] = 0;
	m_txb = 0;
	m_rxb = 0;
	m_txd = 0;
	m_rxd = 0;
	m_sck = 0;
	m_ti = 0;
	m_to = 0;
	m_lv0 = 0;
	m_lv1 = 0;
	m_co0 = 0;
	m_co1 = 0;
	m_irr = 0;
	m_itf = 0;
	m_nmi = 0;
	m_int1 = 0;
	m_int2 = 1; // physical (inverted) INT2 line state
	m_halt = 0;

	m_txs = 0;
	m_rxs = ~0;
	m_txcnt = 0;
	m_rxcnt = 0;
	m_txbuf = 0;
	m_ovc0 = 0;
	m_ovc1 = 0;
	m_ovce = 0;
	m_ovcf = 0;
	m_ovcs = 0;
	m_edges = 0;
	m_adcnt = 0;
	m_adtot = 0;
	m_tmpcr = 0;
	m_shdone = 0;
	m_adout = 0;
	m_adin = 0;
	m_adrange = 0;
}

void Upd7801::device_reset_7801()
{
	device_reset_7810();
	MA = 0;     /* Port A is output port on the uPD7801 */
	m_ovc0 = 0;
	m_int2 = 0;
}

void Upd7801::device_reset_78c06()
{
	device_reset_7810();
	MA = 0;     /* All outputs */
	MC = 0xFF;  /* All inputs */
	V = 0xFF;   /* The vector register is always pointing to FF00 */
	TM0 = 0xFF; /* Timer seems to be running from boot */
	m_ovc0 = ( ( TMM & 0x04 ) ? 16 * 8 : 8 ) * TM0;
}

void Upd7801::handle_timers_7801(int cycles)
{
	if ( m_ovc0 )
	{
		m_ovc0 -= cycles;

		/* Check if timer expired */
		if ( m_ovc0 <= 0 )
		{
			IRR |= INTFT0;

			/* Reset the timer flip/fliop */
			upd7810_to_output_change(0);

			/* Reload the timer */
			m_ovc0 = 8 * ( TM0 + ( ( TM1 & 0x0f ) << 8 ) );
		}
	}
}

void Upd7801::handle_timers_78c06(int cycles)
{
	if ( m_ovc0 ) {
		m_ovc0 -= cycles;

		if ( m_ovc0 <= 0 )
		{
			IRR |= INTFT0;
			if (0x00 == (TMM & 0x03))
				upd7810_to_output_change(TO ^ 1);

			while ( m_ovc0 <= 0 )
				m_ovc0 += ( ( TMM & 0x04 ) ? 16 * 8 : 8 ) * TM0;
		}
	}
}

uint8_t Upd7801::read_pc_7810()
{
	if (m_mc && m_pc_in_cb)  // NS20031301 no need to read if the port is set as output
		m_pc_in = m_pc_in_cb(m_mc);
	uint8_t data = (m_pc_in & m_mc) | (m_pc_out & ~m_mc);
	if (m_mcc & 0x01)   /* PC0 = TxD output */
		data = (data & ~0x01) | (m_txd & 1 ? 0x01 : 0x00);
	if (m_mcc & 0x02)   /* PC1 = RxD input */
		data = (data & ~0x02) | (m_rxd & 1 ? 0x02 : 0x00);
	if (m_mcc & 0x04)   /* PC2 = SCK input/output */
		data = (data & ~0x04) | (m_sck & 1 ? 0x04 : 0x00);
	if (m_mcc & 0x08)   /* PC3 = TI/INT2 input */
		data = (data & ~0x08) | (m_int2 & 1 ? 0x08 : 0x00);
	if (m_mcc & 0x10)   /* PC4 = TO output */
		data = (data & ~0x10) | (m_to & 1 ? 0x10 : 0x00);
	if (m_mcc & 0x20)   /* PC5 = CI input */
		data = (data & ~0x20) | (m_ci & 1 ? 0x20 : 0x00);
	if (m_mcc & 0x40)   /* PC6 = CO0 output */
		data = (data & ~0x40) | (m_co0 & 1 ? 0x40 : 0x00);
	if (m_mcc & 0x80)   /* PC7 = CO1 output */
		data = (data & ~0x80) | (m_co1 & 1 ? 0x80 : 0x00);
	return data;
}

uint8_t Upd7801::read_pc_7801()
{
	const uint8_t inputs = 0x84 | (m_mc & 0x03);

	if ((m_mc & 0x87) && m_pc_in_cb)  // NS20031301 no need to read if the port is set as output
		m_pc_in = m_pc_in_cb(inputs);
	uint8_t data = (m_pc_in & inputs) | (m_pc_out & ~inputs);
	if (!BIT(m_mc, 2))  /* TODO PC2 = -SCS input */
		data = (data & ~0x04) | 0x04;
	if (!BIT(m_mc, 7))  /* TODO PC7 = HOLD input */
		data = (data & ~0x80);
	return data;
}

void Upd7801::write_pc_7810(uint8_t data)
{
	data = (data & ~m_mc) | (m_pc_pullups & m_mc);
	if (m_mcc & 0x01)   /* PC0 = TxD output */
		data = (data & ~0x01) | (m_txd & 1 ? 0x01 : 0x00);
	if (m_mcc & 0x02)   /* PC1 = RxD input */
		data = (data & ~0x02) | (m_rxd & 1 ? 0x02 : 0x00);
	if (m_mcc & 0x04)   /* PC2 = SCK input/output */
		data = (data & ~0x04) | (m_sck & 1 ? 0x04 : 0x00);
	if (m_mcc & 0x08)   /* PC3 = TI/INT2 input */
		data = (data & ~0x08) | (m_int2 & 1 ? 0x08 : 0x00);
	if (m_mcc & 0x10)   /* PC4 = TO output */
		data = (data & ~0x10) | (m_to & 1 ? 0x10 : 0x00);
	if (m_mcc & 0x20)   /* PC5 = CI input */
		data = (data & ~0x20) | (m_ci & 1 ? 0x20 : 0x00);
	if (m_mcc & 0x40)   /* PC6 = CO0 output */
		data = (data & ~0x40) | (m_co0 & 1 ? 0x40 : 0x00);
	if (m_mcc & 0x80)   /* PC7 = CO1 output */
		data = (data & ~0x80) | (m_co1 & 1 ? 0x80 : 0x00);
	m_pc_out_cb(data);
}

void Upd7801::write_pc_7801(uint8_t data)
{
	const uint8_t inputs = 0x84 | (m_mc & 0x03);

	data = (data & ~inputs) | (m_pc_pullups & inputs);
	if (!BIT(m_mc, 3))  /* TODO PC3 = SAK output */
		data = (data & ~0x08);
	if (!BIT(m_mc, 4))  /* PC4 = TO output */
		data = (data & ~0x10) | (m_to & 1 ? 0x10 : 0x00);
	if (!BIT(m_mc, 5))  /* TODO PC5 = IO/-M output */
		data = (data & ~0x20);
	if (!BIT(m_mc, 6))  /* TODO PC6 = HLDA output */
		data = (data & ~0x40);
	m_pc_out_cb(data);
}

void Upd7801::upd7810_take_irq_7810()
{
	uint16_t vector = 0;
	uint16_t irr_mask = 0;
	int irqline = 0;

	/* check the interrupts in priority sequence */
	if (IRR & INTFNMI)
	{
		/* Nonmaskable interrupt */
		irqline = INPUT_LINE_NMI;
		vector = 0x0004;
		irr_mask = INTFNMI;
	}
	else
	if ((IRR & INTFT0)  && 0 == (MKL & 0x02))
	{
		vector = 0x0008;
		if (0 != (MKL & 0x04))
			irr_mask = INTFT0;
	}
	else
	if ((IRR & INTFT1)  && 0 == (MKL & 0x04))
	{
		vector = 0x0008;
		if (0 != (MKL & 0x02))
			irr_mask = INTFT1;
	}
	else
	if ((IRR & INTF1)   && 0 == (MKL & 0x08))
	{
		irqline = UPD7810_INTF1;
		vector = 0x0010;
		if (0 != (MKL & 0x10))
			irr_mask = INTF1;
	}
	else
	if ((IRR & INTF2)   && 0 == (MKL & 0x10))
	{
		irqline = UPD7810_INTF2;
		vector = 0x0010;
		if (0 != (MKL & 0x08))
			irr_mask = INTF2;
	}
	else
	if ((IRR & INTFE0)  && 0 == (MKL & 0x20))
	{
		vector = 0x0018;
		if (0 != (MKL & 0x40))
			irr_mask = INTFE0;
	}
	else
	if ((IRR & INTFE1)  && 0 == (MKL & 0x40))
	{
		vector = 0x0018;
		if (0 != (MKL & 0x20))
			irr_mask = INTFE1;
	}
	else
	if ((IRR & INTFEIN) && 0 == (MKL & 0x80))
	{
		vector = 0x0020;
		if (0 != (MKH & 0x01))
			irr_mask = INTFEIN;
	}
	else
	if ((IRR & INTFAD)  && 0 == (MKH & 0x01))
	{
		vector = 0x0020;
		if (0 != (MKL & 0x80))
			irr_mask = INTFAD;
	}
	else
	if ((IRR & INTFSR)  && 0 == (MKH & 0x02))
	{
		vector = 0x0028;
		if (0 != (MKH & 0x04))
			irr_mask = INTFSR;
	}
	else
	if ((IRR & INTFST)  && 0 == (MKH & 0x04))
	{
		vector = 0x0028;
		if (0 != (MKH & 0x02))
			irr_mask = INTFST;
	}

	if (vector)
	{
		// release halt on any non-masked interrupt even when IFF = 0
		m_halt = 0;

		/* global interrupt disable? */
		if (0 == IFF && !(IRR & INTFNMI))
			return;

				SP--;
		WM( SP, PSW );
		SP--;
		WM( SP, PCH );
		SP--;
		WM( SP, PCL );
		IFF = m_iff_pending = 0;
		IRR &= ~irr_mask;
		PSW &= ~(SK|L0|L1);
		PC = vector;
	}
}

void Upd7801::upd7810_take_irq_7801()
{
	uint16_t vector = 0;
	uint16_t irr_mask = 0;
	int irqline = 0;

	/* 1 - SOFTI - vector at 0x0060 */
	/* 2 - INT0 - Masked by MK0 bit */
	if ( IRR & INTF0 && 0 == (MKL & 0x01 ) )
	{
		irqline = UPD7810_INTF0;
		vector = 0x0004;
	}
	/* 3 - INTT - Masked by MKT bit */
	if ( IRR & INTFT0 && 0 == ( MKL & 0x02 ) )
	{
		vector = 0x0008;
		irr_mask = INTFT0;
	}
	/* 4 - INT1 - Masked by MK1 bit */
	if ( IRR & INTF1 && 0 == ( MKL & 0x04 ) )
	{
		irqline = UPD7810_INTF1;
		vector = 0x0010;
		irr_mask = INTF1;
	}
	/* 5 - INT2 - Masked by MK2 bit */
	if ( IRR & INTF2 && 0 == ( MKL & 0x08 ) )
	{
		irqline = UPD7810_INTF2;
		vector = 0x0020;
		irr_mask = INTF2;
	}
	/* 6 - INTS - Masked by MKS bit */
	if ( IRR & INTFST && 0 == ( MKL & 0x10 ) )
	{
		vector = 0x0040;
		irr_mask = INTFST;
	}

	if (vector)
	{
		// release halt on any non-masked interrupt even when IFF = 0
		m_halt = 0;

		/* global interrupt disable? */
		if (0 == IFF)
			return;

				SP--;
		WM( SP, PSW );
		SP--;
		WM( SP, PCH );
		SP--;
		WM( SP, PCL );
		IFF = m_iff_pending = 0;
		IRR &= ~irr_mask;
		PSW &= ~(SK|L0|L1);
		PC = vector;
	}
}

void Upd7801::execute_run()
{
	do
	{
		if (m_halt)
		{
			// continue running peripherals until a pending (internal or external) interrupt
			m_icount--;
			handle_timers(1);
			upd7810_take_irq();
			continue;
		}

		int cc;

		PPC = PC;

		RDOP(OP);

		/*
		 * clear L0 and/or L1 flags for all opcodes except
		 * L0   for "MVI L,xx" or "LXI H,xxxx"
		 * L1   for "MVI A,xx"
		 */
		PSW &= ~m_opXX[OP].mask_l0_l1;

		/* skip flag set and not SOFTI opcode? */
		if ((PSW & SK) && (OP != 0x72))
		{
			if (m_opXX[OP].cycles)
			{
				cc = m_opXX[OP].cycles_skip;
				PC += m_opXX[OP].oplen - 1;
			}
			else
			{
				RDOP(OP2);
				switch (OP)
				{
				case 0x48:
					cc = m_op48[OP2].cycles_skip;
					PC += m_op48[OP2].oplen - 2;
					break;
				case 0x4c:
					cc = m_op4C[OP2].cycles_skip;
					PC += m_op4C[OP2].oplen - 2;
					break;
				case 0x4d:
					cc = m_op4D[OP2].cycles_skip;
					PC += m_op4D[OP2].oplen - 2;
					break;
				case 0x60:
					cc = m_op60[OP2].cycles_skip;
					PC += m_op60[OP2].oplen - 2;
					break;
				case 0x64:
					cc = m_op64[OP2].cycles_skip;
					PC += m_op64[OP2].oplen - 2;
					break;
				case 0x70:
					cc = m_op70[OP2].cycles_skip;
					PC += m_op70[OP2].oplen - 2;
					break;
				case 0x74:
					cc = m_op74[OP2].cycles_skip;
					PC += m_op74[OP2].oplen - 2;
					break;
				default:
					cc = 4;
				}
			}
			PSW &= ~SK;
			handle_timers( cc );
		}
		else
		{
			cc = m_opXX[OP].cycles;
			handle_timers( cc );
			(this->*m_opXX[OP].opfunc)();
		}
		m_icount -= cc;
		upd7810_take_irq();
		m_iff = m_iff_pending;
	} while (m_icount > 0);
}

void Upd7801::execute_set_input_7801(int irqline, int state)
{
	/* The uPD7801 can check for falling and rising edges changes on the INT2 input */
	switch ( irqline )
	{
	case UPD7810_INTF0:
		/* INT0 is level sensitive */
		if ( state == ASSERT_LINE )
			IRR |= INTF0;
		else
			IRR &= ~INTF0;
		break;

	case UPD7810_INTF1:
		/* INT1 is rising edge sensitive */
		if ( m_int1 == CLEAR_LINE && state == ASSERT_LINE )
			IRR |= INTF1;

		m_int1 = state;
		break;

	case UPD7810_INTF2:
		/* INT2 is rising or falling edge sensitive */
		/* Check if the ES bit is set then check for rising edge, otherwise falling edge */
		if ( MKL & 0x20 )
		{
			if ( m_int2 == CLEAR_LINE && state == ASSERT_LINE )
			{
				IRR |= INTF2;
			}
		}
		else
		{
			if ( m_int2 == ASSERT_LINE && state == CLEAR_LINE )
			{
				IRR |= INTF2;
			}
		}
		m_int2 = state;
		break;
	}
}

void Upd7801::execute_set_input_7810(int irqline, int state)
{
	switch (irqline) {
	case INPUT_LINE_NMI:
		/* NMI is falling edge sensitive */
		if ( m_nmi == CLEAR_LINE && state == ASSERT_LINE )
			IRR |= INTFNMI;

		m_nmi = state;
		break;
	case UPD7810_INTF1:
		/* INT1 is rising edge sensitive */
		if ( m_int1 == CLEAR_LINE && state == ASSERT_LINE )
			IRR |= INTF1;

		m_int1 = state;
		break;
	case UPD7810_INTF2:
		/* INT2 is falling edge sensitive */
		/* we store the physical state (inverse of the logical state) */
		/* to keep the handling of port C consistent with the upd7801 */
		if ( (!m_int2) == CLEAR_LINE && state == ASSERT_LINE )
			IRR |= INTF2;

		m_int2 = !state;
		break;
	default:
		break;
	}
	/* resetting interrupt requests is done with the SKIT/SKNIT opcodes only! */
}

void Upd7801::illegal()
{
}

void Upd7801::illegal2()
{
}

/* 48 0a: 0100 1000 0000 1010 */
void Upd7801::SK_CY()
{
	if (CY == (PSW & CY))
		PSW |= SK;
}

/* 48 0c: 0100 1000 0000 1100 */
void Upd7801::SK_Z()
{
	if (Z == (PSW & Z))
		PSW |= SK;
}

/* 48 1a: 0100 1000 0001 1010 */
void Upd7801::SKN_CY()
{
	if (0 == (PSW & CY))
		PSW |= SK;
}

/* 48 1c: 0100 1000 0001 1100 */
void Upd7801::SKN_Z()
{
	if (0 == (PSW & Z))
		PSW |= SK;
}

/* 48 21: 0100 1000 0010 0001 */
void Upd7801::SLR_A()
{
	PSW = (PSW & ~CY) | (A & CY);
	A >>= 1;
}

/* 48 23: 0100 1000 0010 0011 */
void Upd7801::SLR_C()
{
	PSW = (PSW & ~CY) | (C & CY);
	C >>= 1;
}

/* 48 25: 0100 1000 0010 0101 */
void Upd7801::SLL_A()
{
	PSW = (PSW & ~CY) | ((A >> 7) & CY);
	A <<= 1;
}

/* 48 27: 0100 1000 0010 0111 */
void Upd7801::SLL_C()
{
	PSW = (PSW & ~CY) | ((C >> 7) & CY);
	C <<= 1;
}

/* 48 29: 0100 1000 0010 1001 */
void Upd7801::CALB()
{
	SP--;
	WM( SPD, PCH );
	SP--;
	WM( SPD, PCL );

	PC = BC;
}

/* 48 2a: 0100 1000 0010 1010 */
void Upd7801::CLC()
{
	PSW &= ~CY;
}

/* 48 2b: 0100 1000 0010 1011 */
void Upd7801::STC()
{
	PSW |= CY;
}

/* 48 31: 0100 1000 0011 0001 */
void Upd7801::RLR_A()
{
	uint8_t carry=(PSW&CY)<<7;
	PSW = (PSW & ~CY) | (A & CY);
	A = (A >> 1) | carry;
}

/* 48 33: 0100 1000 0011 0011 */
void Upd7801::RLR_C()
{
	uint8_t carry=(PSW&CY)<<7;
	PSW = (PSW & ~CY) | (C & CY);
	C = (C >> 1) | carry;
}

/* 48 35: 0100 1000 0011 0101 */
void Upd7801::RLL_A()
{
	uint8_t carry=PSW&CY;
	PSW = (PSW & ~CY) | ((A >> 7) & CY);
	A = (A << 1) | carry;
}

/* 48 37: 0100 1000 0011 0111 */
void Upd7801::RLL_C()
{
	uint8_t carry=PSW&CY;
	PSW = (PSW & ~CY) | ((C >> 7) & CY);
	C = (C << 1) | carry;
}

/* 48 38: 0100 1000 0011 1000 */
void Upd7801::RLD()
{
	uint8_t m = RM( HL ), tmp;
	tmp = (m << 4) | (A & 0x0f);
	A = (A & 0xf0) | (m >> 4);
	WM( HL, tmp );
}

/* 48 39: 0100 1000 0011 1001 */
void Upd7801::RRD()
{
	uint8_t m = RM( HL ), tmp;
	tmp = (A << 4) | (m >> 4);
	A = (A & 0xf0) | (m & 0x0f);
	WM( HL, tmp );
}

/* 48 3b: 0100 1000 0011 1011 */
void Upd7801::HLT()
{
	m_halt = 1;
}

/* 48 41: 0100 1000 0100 0001 */
void Upd7801::SKIT_FT0()
{
	if (IRR & INTFT0)
		PSW |= SK;
	IRR &= ~INTFT0;
}

/* 48 43: 0100 1000 0100 0011 */
void Upd7801::SKIT_F1()
{
	if (IRR & INTF1)
		PSW |= SK;
	IRR &= ~INTF1;
}

/* 48 44: 0100 1000 0100 0100 */
void Upd7801::SKIT_F2()
{
	if (IRR & INTF2)
		PSW |= SK;
	IRR &= ~INTF2;
}

/* 48 4a: 0100 1000 0100 1010 */
void Upd7801::SKIT_FST()
{
	if (IRR & INTFST)
		PSW |= SK;
	IRR &= ~INTFST;
}

/* 48 61: 0100 1000 0110 0001 */
void Upd7801::SKNIT_FT0()
{
	if (0 == (IRR & INTFT0))
		PSW |= SK;
	IRR &= ~INTFT0;
}

/* 48 63: 0100 1000 0110 0011 */
void Upd7801::SKNIT_F1()
{
	if (0 == (IRR & INTF1))
		PSW |= SK;
	IRR &= ~INTF1;
}

/* 48 64: 0100 1000 0110 0100 */
void Upd7801::SKNIT_F2()
{
	if (0 == (IRR & INTF2))
		PSW |= SK;
	IRR &= ~INTF2;
}

/* 48 6a: 0100 1000 0110 1010 */
void Upd7801::SKNIT_FST()
{
	if (0 == (IRR & INTFST))
		PSW |= SK;
	IRR &= ~INTFST;
}

/* 48 a8: 0100 1000 1010 1000 */
void Upd7801::TABLE()
{
	uint16_t ea = PC + A + 1;
	C = RM( ea );
	B = RM( ea + 1 );
}

/* prefix 4C */
/* 4c c0: 0100 1100 1100 0000 */
void Upd7801::MOV_A_PA()
{
	A = RP( UPD7810_PORTA );
}

/* 4c c1: 0100 1100 1100 0001 */
void Upd7801::MOV_A_PB()
{
	A = RP( UPD7810_PORTB );
}

/* 4c c2: 0100 1100 1100 0010 */
void Upd7801::MOV_A_PC()
{
	A = RP( UPD7810_PORTC );
}

/* 4c c7: 0100 1100 1100 0111 */
void Upd7801::MOV_A_MKL()
{
	A = MKL;
}

/* prefix 4D */
/* 4d c0: 0100 1101 1100 0000 */
void Upd7801::MOV_PA_A()
{
	WP( UPD7810_PORTA, A );
}

/* 4d c1: 0100 1101 1100 0001 */
void Upd7801::MOV_PB_A()
{
	WP( UPD7810_PORTB, A );
}

/* 4d c2: 0100 1101 1100 0010 */
void Upd7801::MOV_PC_A()
{
	WP( UPD7810_PORTC, A );
}

/* 4d c7: 0100 1101 1100 0111 */
void Upd7801::MOV_MKL_A()
{
	MKL = A;
}

/* 4d cd: 0100 1101 1100 1101 */
void Upd7801::MOV_TMM_A()
{
	TMM = A;
}

/* 4d d3: 0100 1101 1101 0011 */
void Upd7801::MOV_MB_A()
{
	if (MB == A)
		return;
	MB = A;
	WP(UPD7810_PORTB, m_pb_out);
}

/* 4d d4: 0100 1101 1101 0100 */
void Upd7801::MOV_MC_A()
{
	if (MC == A)
		return;
	MC = A;
	WP(UPD7810_PORTC, m_pc_out);
}

/* 4d da: 0100 1101 1101 1010 */
void Upd7801::MOV_TM0_A()
{
	TM0 = A;
}

/* 4d db: 0100 1101 1101 1011 */
void Upd7801::MOV_TM1_A()
{
	TM1 = A;
}

/* prefix 60 */
/* 60 08: 0110 0000 0000 1000 */
void Upd7801::ANA_V_A()
{
	V &= A;
	SET_Z(V);
}

/* 60 09: 0110 0000 0000 1001 */
void Upd7801::ANA_A_A()
{
	A &= A;
	SET_Z(A);
}

/* 60 0a: 0110 0000 0000 1010 */
void Upd7801::ANA_B_A()
{
	B &= A;
	SET_Z(B);
}

/* 60 0b: 0110 0000 0000 1011 */
void Upd7801::ANA_C_A()
{
	C &= A;
	SET_Z(C);
}

/* 60 0c: 0110 0000 0000 1100 */
void Upd7801::ANA_D_A()
{
	D &= A;
	SET_Z(D);
}

/* 60 0d: 0110 0000 0000 1101 */
void Upd7801::ANA_E_A()
{
	E &= A;
	SET_Z(E);
}

/* 60 0e: 0110 0000 0000 1110 */
void Upd7801::ANA_H_A()
{
	H &= A;
	SET_Z(H);
}

/* 60 0f: 0110 0000 0000 1111 */
void Upd7801::ANA_L_A()
{
	L &= A;
	SET_Z(L);
}

/* 60 10: 0110 0000 0001 0000 */
void Upd7801::XRA_V_A()
{
	V ^= A;
	SET_Z(V);
}

/* 60 11: 0110 0000 0001 0001 */
void Upd7801::XRA_A_A()
{
	A ^= A;
	SET_Z(A);
}

/* 60 12: 0110 0000 0001 0010 */
void Upd7801::XRA_B_A()
{
	B ^= A;
	SET_Z(B);
}

/* 60 13: 0110 0000 0001 0011 */
void Upd7801::XRA_C_A()
{
	C ^= A;
	SET_Z(C);
}

/* 60 14: 0110 0000 0001 0100 */
void Upd7801::XRA_D_A()
{
	D ^= A;
	SET_Z(D);
}

/* 60 15: 0110 0000 0001 0101 */
void Upd7801::XRA_E_A()
{
	E ^= A;
	SET_Z(E);
}

/* 60 16: 0110 0000 0001 0110 */
void Upd7801::XRA_H_A()
{
	H ^= A;
	SET_Z(H);
}

/* 60 17: 0110 0000 0001 0111 */
void Upd7801::XRA_L_A()
{
	L ^= A;
	SET_Z(L);
}

/* 60 18: 0110 0000 0001 1000 */
void Upd7801::ORA_V_A()
{
	V |= A;
	SET_Z(V);
}

/* 60 19: 0110 0000 0001 1001 */
void Upd7801::ORA_A_A()
{
	A |= A;
	SET_Z(A);
}

/* 60 1a: 0110 0000 0001 1010 */
void Upd7801::ORA_B_A()
{
	B |= A;
	SET_Z(B);
}

/* 60 1b: 0110 0000 0001 1011 */
void Upd7801::ORA_C_A()
{
	C |= A;
	SET_Z(C);
}

/* 60 1c: 0110 0000 0001 1100 */
void Upd7801::ORA_D_A()
{
	D |= A;
	SET_Z(D);
}

/* 60 1d: 0110 0000 0001 1101 */
void Upd7801::ORA_E_A()
{
	E |= A;
	SET_Z(E);
}

/* 60 1e: 0110 0000 0001 1110 */
void Upd7801::ORA_H_A()
{
	H |= A;
	SET_Z(H);
}

/* 60 1f: 0110 0000 0001 1111 */
void Upd7801::ORA_L_A()
{
	L |= A;
	SET_Z(L);
}

/* 60 20: 0110 0000 0010 0000 */
void Upd7801::ADDNC_V_A()
{
	uint8_t tmp = V + A;
	ZHC_ADD( tmp, V, 0 );
	V = tmp;
	SKIP_NC;
}

/* 60 21: 0110 0000 0010 0001 */
void Upd7801::ADDNC_A_A()
{
	uint8_t tmp = A + A;
	ZHC_ADD( tmp, A, 0 );
	A = tmp;
	SKIP_NC;
}

/* 60 22: 0110 0000 0010 0010 */
void Upd7801::ADDNC_B_A()
{
	uint8_t tmp = B + A;
	ZHC_ADD( tmp, B, 0 );
	B = tmp;
	SKIP_NC;
}

/* 60 23: 0110 0000 0010 0011 */
void Upd7801::ADDNC_C_A()
{
	uint8_t tmp = C + A;
	ZHC_ADD( tmp, C, 0 );
	C = tmp;
	SKIP_NC;
}

/* 60 24: 0110 0000 0010 0100 */
void Upd7801::ADDNC_D_A()
{
	uint8_t tmp = D + A;
	ZHC_ADD( tmp, D, 0 );
	D = tmp;
	SKIP_NC;
}

/* 60 25: 0110 0000 0010 0101 */
void Upd7801::ADDNC_E_A()
{
	uint8_t tmp = E + A;
	ZHC_ADD( tmp, E, 0 );
	E = tmp;
	SKIP_NC;
}

/* 60 26: 0110 0000 0010 0110 */
void Upd7801::ADDNC_H_A()
{
	uint8_t tmp = H + A;
	ZHC_ADD( tmp, H, 0 );
	H = tmp;
	SKIP_NC;
}

/* 60 27: 0110 0000 0010 0111 */
void Upd7801::ADDNC_L_A()
{
	uint8_t tmp = L + A;
	ZHC_ADD( tmp, L, 0 );
	L = tmp;
	SKIP_NC;
}

/* 60 28: 0110 0000 0010 1000 */
void Upd7801::GTA_V_A()
{
	uint16_t tmp = V - A - 1;
	ZHC_SUB( tmp, V, 0 );
	SKIP_NC;
}

/* 60 29: 0110 0000 0010 1001 */
void Upd7801::GTA_A_A()
{
	uint16_t tmp = A - A - 1;
	ZHC_SUB( tmp, A, 0 );
	SKIP_NC;
}

/* 60 2a: 0110 0000 0010 1010 */
void Upd7801::GTA_B_A()
{
	uint16_t tmp = B - A - 1;
	ZHC_SUB( tmp, B, 0 );
	SKIP_NC;
}

/* 60 2b: 0110 0000 0010 1011 */
void Upd7801::GTA_C_A()
{
	uint16_t tmp = C - A - 1;
	ZHC_SUB( tmp, C, 0 );
	SKIP_NC;
}

/* 60 2c: 0110 0000 0010 1100 */
void Upd7801::GTA_D_A()
{
	uint16_t tmp = D - A - 1;
	ZHC_SUB( tmp, D, 0 );
	SKIP_NC;
}

/* 60 2d: 0110 0000 0010 1101 */
void Upd7801::GTA_E_A()
{
	uint16_t tmp = E - A - 1;
	ZHC_SUB( tmp, E, 0 );
	SKIP_NC;
}

/* 60 2e: 0110 0000 0010 1110 */
void Upd7801::GTA_H_A()
{
	uint16_t tmp = H - A - 1;
	ZHC_SUB( tmp, H, 0 );
	SKIP_NC;
}

/* 60 2f: 0110 0000 0010 1111 */
void Upd7801::GTA_L_A()
{
	uint16_t tmp = L - A - 1;
	ZHC_SUB( tmp, L, 0 );
	SKIP_NC;
}

/* 60 30: 0110 0000 0011 0000 */
void Upd7801::SUBNB_V_A()
{
	uint8_t tmp = V - A;
	ZHC_SUB( tmp, V, 0 );
	V = tmp;
	SKIP_NC;
}

/* 60 31: 0110 0000 0011 0001 */
void Upd7801::SUBNB_A_A()
{
	uint8_t tmp = A - A;
	ZHC_SUB( tmp, A, 0 );
	A = tmp;
	SKIP_NC;
}

/* 60 32: 0110 0000 0011 0010 */
void Upd7801::SUBNB_B_A()
{
	uint8_t tmp = B - A;
	ZHC_SUB( tmp, B, 0 );
	B = tmp;
	SKIP_NC;
}

/* 60 33: 0110 0000 0011 0011 */
void Upd7801::SUBNB_C_A()
{
	uint8_t tmp = C - A;
	ZHC_SUB( tmp, C, 0 );
	C = tmp;
	SKIP_NC;
}

/* 60 34: 0110 0000 0011 0100 */
void Upd7801::SUBNB_D_A()
{
	uint8_t tmp = D - A;
	ZHC_SUB( tmp, D, 0 );
	D = tmp;
	SKIP_NC;
}

/* 60 35: 0110 0000 0011 0101 */
void Upd7801::SUBNB_E_A()
{
	uint8_t tmp = E - A;
	ZHC_SUB( tmp, E, 0 );
	E = tmp;
	SKIP_NC;
}

/* 60 36: 0110 0000 0011 0110 */
void Upd7801::SUBNB_H_A()
{
	uint8_t tmp = H - A;
	ZHC_SUB( tmp, H, 0 );
	H = tmp;
	SKIP_NC;
}

/* 60 37: 0110 0000 0011 0111 */
void Upd7801::SUBNB_L_A()
{
	uint8_t tmp = L - A;
	ZHC_SUB( tmp, L, 0 );
	L = tmp;
	SKIP_NC;
}

/* 60 38: 0110 0000 0011 1000 */
void Upd7801::LTA_V_A()
{
	uint8_t tmp = V - A;
	ZHC_SUB( tmp, V, 0 );
	SKIP_CY;
}

/* 60 39: 0110 0000 0011 1001 */
void Upd7801::LTA_A_A()
{
	uint8_t tmp = A - A;
	ZHC_SUB( tmp, A, 0 );
	SKIP_CY;
}

/* 60 3a: 0110 0000 0011 1010 */
void Upd7801::LTA_B_A()
{
	uint8_t tmp = B - A;
	ZHC_SUB( tmp, B, 0 );
	SKIP_CY;
}

/* 60 3b: 0110 0000 0011 1011 */
void Upd7801::LTA_C_A()
{
	uint8_t tmp = C - A;
	ZHC_SUB( tmp, C, 0 );
	SKIP_CY;
}

/* 60 3c: 0110 0000 0011 1100 */
void Upd7801::LTA_D_A()
{
	uint8_t tmp = D - A;
	ZHC_SUB( tmp, D, 0 );
	SKIP_CY;
}

/* 60 3d: 0110 0000 0011 1101 */
void Upd7801::LTA_E_A()
{
	uint8_t tmp = E - A;
	ZHC_SUB( tmp, E, 0 );
	SKIP_CY;
}

/* 60 3e: 0110 0000 0011 1110 */
void Upd7801::LTA_H_A()
{
	uint8_t tmp = H - A;
	ZHC_SUB( tmp, H, 0 );
	SKIP_CY;
}

/* 60 3f: 0110 0000 0011 1111 */
void Upd7801::LTA_L_A()
{
	uint8_t tmp = L - A;
	ZHC_SUB( tmp, L, 0 );
	SKIP_CY;
}

/* 60 40: 0110 0000 0100 0000 */
void Upd7801::ADD_V_A()
{
	uint8_t tmp = V + A;
	ZHC_ADD( tmp, V, 0 );
	V = tmp;
}

/* 60 41: 0110 0000 0100 0001 */
void Upd7801::ADD_A_A()
{
	uint8_t tmp = A + A;
	ZHC_ADD( tmp, A, 0 );
	A = tmp;
}

/* 60 42: 0110 0000 0100 0010 */
void Upd7801::ADD_B_A()
{
	uint8_t tmp = B + A;
	ZHC_ADD( tmp, B, 0 );
	B = tmp;
}

/* 60 43: 0110 0000 0100 0011 */
void Upd7801::ADD_C_A()
{
	uint8_t tmp = C + A;
	ZHC_ADD( tmp, C, 0 );
	C = tmp;
}

/* 60 44: 0110 0000 0100 0100 */
void Upd7801::ADD_D_A()
{
	uint8_t tmp = D + A;
	ZHC_ADD( tmp, D, 0 );
	D = tmp;
}

/* 60 45: 0110 0000 0100 0101 */
void Upd7801::ADD_E_A()
{
	uint8_t tmp = E + A;
	ZHC_ADD( tmp, E, 0 );
	E = tmp;
}

/* 60 46: 0110 0000 0100 0110 */
void Upd7801::ADD_H_A()
{
	uint8_t tmp = H + A;
	ZHC_ADD( tmp, H, 0 );
	H = tmp;
}

/* 60 47: 0110 0000 0100 0111 */
void Upd7801::ADD_L_A()
{
	uint8_t tmp = L + A;
	ZHC_ADD( tmp, L, 0 );
	L = tmp;
}

/* 60 50: 0110 0000 0101 0000 */
void Upd7801::ADC_V_A()
{
	uint8_t tmp = V + A + (PSW & CY);
	ZHC_ADD( tmp, V, (PSW & CY) );
	V = tmp;
}

/* 60 51: 0110 0000 0101 0001 */
void Upd7801::ADC_A_A()
{
	uint8_t tmp = A + A + (PSW & CY);
	ZHC_ADD( tmp, A, (PSW & CY) );
	A = tmp;
}

/* 60 52: 0110 0000 0101 0010 */
void Upd7801::ADC_B_A()
{
	uint8_t tmp = B + A + (PSW & CY);
	ZHC_ADD( tmp, B, (PSW & CY) );
	B = tmp;
}

/* 60 53: 0110 0000 0101 0011 */
void Upd7801::ADC_C_A()
{
	uint8_t tmp = C + A + (PSW & CY);
	ZHC_ADD( tmp, C, (PSW & CY) );
	C = tmp;
}

/* 60 54: 0110 0000 0101 0100 */
void Upd7801::ADC_D_A()
{
	uint8_t tmp = D + A + (PSW & CY);
	ZHC_ADD( tmp, D, (PSW & CY) );
	D = tmp;
}

/* 60 55: 0110 0000 0101 0101 */
void Upd7801::ADC_E_A()
{
	uint8_t tmp = E + A + (PSW & CY);
	ZHC_ADD( tmp, E, (PSW & CY) );
	E = tmp;
}

/* 60 56: 0110 0000 0101 0110 */
void Upd7801::ADC_H_A()
{
	uint8_t tmp = H + A + (PSW & CY);
	ZHC_ADD( tmp, H, (PSW & CY) );
	H = tmp;
}

/* 60 57: 0110 0000 0101 0111 */
void Upd7801::ADC_L_A()
{
	uint8_t tmp = L + A + (PSW & CY);
	ZHC_ADD( tmp, L, (PSW & CY) );
	L = tmp;
}

/* 60 60: 0110 0000 0110 0000 */
void Upd7801::SUB_V_A()
{
	uint8_t tmp = V - A;
	ZHC_SUB( tmp, V, 0 );
	V = tmp;
}

/* 60 61: 0110 0000 0110 0001 */
void Upd7801::SUB_A_A()
{
	uint8_t tmp = A - A;
	ZHC_SUB( tmp, A, 0 );
	A = tmp;
}

/* 60 62: 0110 0000 0110 0010 */
void Upd7801::SUB_B_A()
{
	uint8_t tmp = B - A;
	ZHC_SUB( tmp, B, 0 );
	B = tmp;
}

/* 60 63: 0110 0000 0110 0011 */
void Upd7801::SUB_C_A()
{
	uint8_t tmp = C - A;
	ZHC_SUB( tmp, C, 0 );
	C = tmp;
}

/* 60 64: 0110 0000 0110 0100 */
void Upd7801::SUB_D_A()
{
	uint8_t tmp = D - A;
	ZHC_SUB( tmp, D, 0 );
	D = tmp;
}

/* 60 65: 0110 0000 0110 0101 */
void Upd7801::SUB_E_A()
{
	uint8_t tmp = E - A;
	ZHC_SUB( tmp, E, 0 );
	E = tmp;
}

/* 60 66: 0110 0000 0110 0110 */
void Upd7801::SUB_H_A()
{
	uint8_t tmp = H - A;
	ZHC_SUB( tmp, H, 0 );
	H = tmp;
}

/* 60 67: 0110 0000 0110 0111 */
void Upd7801::SUB_L_A()
{
	uint8_t tmp = L - A;
	ZHC_SUB( tmp, L, 0 );
	L = tmp;
}

/* 60 68: 0110 0000 0110 1000 */
void Upd7801::NEA_V_A()
{
	uint8_t tmp = V - A;
	ZHC_SUB( tmp, V, 0 );
	SKIP_NZ;
}

/* 60 69: 0110 0000 0110 1001 */
void Upd7801::NEA_A_A()
{
	uint8_t tmp = A - A;
	ZHC_SUB( tmp, A, 0 );
	SKIP_NZ;
}

/* 60 6a: 0110 0000 0110 1010 */
void Upd7801::NEA_B_A()
{
	uint8_t tmp = B - A;
	ZHC_SUB( tmp, B, 0 );
	SKIP_NZ;
}

/* 60 6b: 0110 0000 0110 1011 */
void Upd7801::NEA_C_A()
{
	uint8_t tmp = C - A;
	ZHC_SUB( tmp, C, 0 );
	SKIP_NZ;
}

/* 60 6c: 0110 0000 0110 1100 */
void Upd7801::NEA_D_A()
{
	uint8_t tmp = D - A;
	ZHC_SUB( tmp, D, 0 );
	SKIP_NZ;
}

/* 60 6d: 0110 0000 0110 1101 */
void Upd7801::NEA_E_A()
{
	uint8_t tmp = E - A;
	ZHC_SUB( tmp, E, 0 );
	SKIP_NZ;
}

/* 60 6e: 0110 0000 0110 1110 */
void Upd7801::NEA_H_A()
{
	uint8_t tmp = H - A;
	ZHC_SUB( tmp, H, 0 );
	SKIP_NZ;
}

/* 60 6f: 0110 0000 0110 1111 */
void Upd7801::NEA_L_A()
{
	uint8_t tmp = L - A;
	ZHC_SUB( tmp, L, 0 );
	SKIP_NZ;
}

/* 60 70: 0110 0000 0111 0000 */
void Upd7801::SBB_V_A()
{
	uint8_t tmp = V - A - (PSW & CY);
	ZHC_SUB( tmp, V, (PSW & CY) );
	V = tmp;
}

/* 60 71: 0110 0000 0111 0001 */
void Upd7801::SBB_A_A()
{
	uint8_t tmp = A - A - (PSW & CY);
	ZHC_SUB( tmp, A, (PSW & CY) );
	A = tmp;
}

/* 60 72: 0110 0000 0111 0010 */
void Upd7801::SBB_B_A()
{
	uint8_t tmp = B - A - (PSW & CY);
	ZHC_SUB( tmp, B, (PSW & CY) );
	B = tmp;
}

/* 60 73: 0110 0000 0111 0011 */
void Upd7801::SBB_C_A()
{
	uint8_t tmp = C - A - (PSW & CY);
	ZHC_SUB( tmp, C, (PSW & CY) );
	C = tmp;
}

/* 60 74: 0110 0000 0111 0100 */
void Upd7801::SBB_D_A()
{
	uint8_t tmp = D - A - (PSW & CY);
	ZHC_SUB( tmp, D, (PSW & CY) );
	D = tmp;
}

/* 60 75: 0110 0000 0111 0101 */
void Upd7801::SBB_E_A()
{
	uint8_t tmp = E - A - (PSW & CY);
	ZHC_SUB( tmp, E, (PSW & CY) );
	E = tmp;
}

/* 60 76: 0110 0000 0111 0110 */
void Upd7801::SBB_H_A()
{
	uint8_t tmp = H - A - (PSW & CY);
	ZHC_SUB( tmp, H, (PSW & CY) );
	H = tmp;
}

/* 60 77: 0110 0000 0111 0111 */
void Upd7801::SBB_L_A()
{
	uint8_t tmp = L - A - (PSW & CY);
	ZHC_SUB( tmp, L, (PSW & CY) );
	L = tmp;
}

/* 60 78: 0110 0000 0111 1000 */
void Upd7801::EQA_V_A()
{
	uint8_t tmp = V - A;
	ZHC_SUB( tmp, V, 0 );
	SKIP_Z;
}

/* 60 79: 0110 0000 0111 1001 */
void Upd7801::EQA_A_A()
{
	uint8_t tmp = A - A;
	ZHC_SUB( tmp, A, 0 );
	SKIP_Z;
}

/* 60 7a: 0110 0000 0111 1010 */
void Upd7801::EQA_B_A()
{
	uint8_t tmp = B - A;
	ZHC_SUB( tmp, B, 0 );
	SKIP_Z;
}

/* 60 7b: 0110 0000 0111 1011 */
void Upd7801::EQA_C_A()
{
	uint8_t tmp = C - A;
	ZHC_SUB( tmp, C, 0 );
	SKIP_Z;
}

/* 60 7c: 0110 0000 0111 1100 */
void Upd7801::EQA_D_A()
{
	uint8_t tmp = D - A;
	ZHC_SUB( tmp, D, 0 );
	SKIP_Z;
}

/* 60 7d: 0110 0000 0111 1101 */
void Upd7801::EQA_E_A()
{
	uint8_t tmp = E - A;
	ZHC_SUB( tmp, E, 0 );
	SKIP_Z;
}

/* 60 7e: 0110 0000 0111 1110 */
void Upd7801::EQA_H_A()
{
	uint8_t tmp = H - A;
	ZHC_SUB( tmp, H, 0 );
	SKIP_Z;
}

/* 60 7f: 0110 0000 0111 1111 */
void Upd7801::EQA_L_A()
{
	uint8_t tmp = L - A;
	ZHC_SUB( tmp, L, 0 );
	SKIP_Z;
}

/* 60 88: 0110 0000 1000 1000 */
void Upd7801::ANA_A_V()
{
	A &= V;
	SET_Z(A);
}

/* 60 8a: 0110 0000 1000 1010 */
void Upd7801::ANA_A_B()
{
	A &= B;
	SET_Z(A);
}

/* 60 8b: 0110 0000 1000 1011 */
void Upd7801::ANA_A_C()
{
	A &= C;
	SET_Z(A);
}

/* 60 8c: 0110 0000 1000 1100 */
void Upd7801::ANA_A_D()
{
	A &= D;
	SET_Z(A);
}

/* 60 8d: 0110 0000 1000 1101 */
void Upd7801::ANA_A_E()
{
	A &= E;
	SET_Z(A);
}

/* 60 8e: 0110 0000 1000 1110 */
void Upd7801::ANA_A_H()
{
	A &= H;
	SET_Z(A);
}

/* 60 8f: 0110 0000 1000 1111 */
void Upd7801::ANA_A_L()
{
	A &= L;
	SET_Z(A);
}

/* 60 90: 0110 0000 1001 0000 */
void Upd7801::XRA_A_V()
{
	A ^= V;
	SET_Z(A);
}

/* 60 92: 0110 0000 1001 0010 */
void Upd7801::XRA_A_B()
{
	A ^= B;
	SET_Z(A);
}

/* 60 93: 0110 0000 1001 0011 */
void Upd7801::XRA_A_C()
{
	A ^= C;
	SET_Z(A);
}

/* 60 94: 0110 0000 1001 0100 */
void Upd7801::XRA_A_D()
{
	A ^= D;
	SET_Z(A);
}

/* 60 95: 0110 0000 1001 0101 */
void Upd7801::XRA_A_E()
{
	A ^= E;
	SET_Z(A);
}

/* 60 96: 0110 0000 1001 0110 */
void Upd7801::XRA_A_H()
{
	A ^= H;
	SET_Z(A);
}

/* 60 97: 0110 0000 1001 0111 */
void Upd7801::XRA_A_L()
{
	A ^= L;
	SET_Z(A);
}

/* 60 98: 0110 0000 1001 1000 */
void Upd7801::ORA_A_V()
{
	A |= V;
	SET_Z(A);
}

/* 60 9a: 0110 0000 1001 1010 */
void Upd7801::ORA_A_B()
{
	A |= B;
	SET_Z(A);
}

/* 60 9b: 0110 0000 1001 1011 */
void Upd7801::ORA_A_C()
{
	A |= C;
	SET_Z(A);
}

/* 60 9c: 0110 0000 1001 1100 */
void Upd7801::ORA_A_D()
{
	A |= D;
	SET_Z(A);
}

/* 60 9d: 0110 0000 1001 1101 */
void Upd7801::ORA_A_E()
{
	A |= E;
	SET_Z(A);
}

/* 60 9e: 0110 0000 1001 1110 */
void Upd7801::ORA_A_H()
{
	A |= H;
	SET_Z(A);
}

/* 60 9f: 0110 0000 1001 1111 */
void Upd7801::ORA_A_L()
{
	A |= L;
	SET_Z(A);
}

/* 60 a0: 0110 0000 1010 0000 */
void Upd7801::ADDNC_A_V()
{
	uint8_t tmp = A + V;
	ZHC_ADD( tmp, A, 0 );
	A = tmp;
	SKIP_NC;
}

/* 60 a2: 0110 0000 1010 0010 */
void Upd7801::ADDNC_A_B()
{
	uint8_t tmp = A + B;
	ZHC_ADD( tmp, A, 0 );
	A = tmp;
	SKIP_NC;
}

/* 60 a3: 0110 0000 1010 0011 */
void Upd7801::ADDNC_A_C()
{
	uint8_t tmp = A + C;
	ZHC_ADD( tmp, A, 0 );
	A = tmp;
	SKIP_NC;
}

/* 60 a4: 0110 0000 1010 0100 */
void Upd7801::ADDNC_A_D()
{
	uint8_t tmp = A + D;
	ZHC_ADD( tmp, A, 0 );
	A = tmp;
	SKIP_NC;
}

/* 60 a5: 0110 0000 1010 0101 */
void Upd7801::ADDNC_A_E()
{
	uint8_t tmp = A + E;
	ZHC_ADD( tmp, A, 0 );
	A = tmp;
	SKIP_NC;
}

/* 60 a6: 0110 0000 1010 0110 */
void Upd7801::ADDNC_A_H()
{
	uint8_t tmp = A + H;
	ZHC_ADD( tmp, A, 0 );
	A = tmp;
	SKIP_NC;
}

/* 60 a7: 0110 0000 1010 0111 */
void Upd7801::ADDNC_A_L()
{
	uint8_t tmp = A + L;
	ZHC_ADD( tmp, A, 0 );
	A = tmp;
	SKIP_NC;
}

/* 60 a8: 0110 0000 1010 1000 */
void Upd7801::GTA_A_V()
{
	uint16_t tmp = A - V - 1;
	ZHC_SUB( tmp, A, 0 );
	SKIP_NC;
}

/* 60 aa: 0110 0000 1010 1010 */
void Upd7801::GTA_A_B()
{
	uint16_t tmp = A - B - 1;
	ZHC_SUB( tmp, A, 0 );
	SKIP_NC;
}

/* 60 ab: 0110 0000 1010 1011 */
void Upd7801::GTA_A_C()
{
	uint16_t tmp = A - C - 1;
	ZHC_SUB( tmp, A, 0 );
	SKIP_NC;
}

/* 60 ac: 0110 0000 1010 1100 */
void Upd7801::GTA_A_D()
{
	uint16_t tmp = A - D - 1;
	ZHC_SUB( tmp, A, 0 );
	SKIP_NC;
}

/* 60 ad: 0110 0000 1010 1101 */
void Upd7801::GTA_A_E()
{
	uint16_t tmp = A - E - 1;
	ZHC_SUB( tmp, A, 0 );
	SKIP_NC;
}

/* 60 ae: 0110 0000 1010 1110 */
void Upd7801::GTA_A_H()
{
	uint16_t tmp = A - H - 1;
	ZHC_SUB( tmp, A, 0 );
	SKIP_NC;
}

/* 60 af: 0110 0000 1010 1111 */
void Upd7801::GTA_A_L()
{
	uint16_t tmp = A - L - 1;
	ZHC_SUB( tmp, A, 0 );
	SKIP_NC;
}

/* 60 b0: 0110 0000 1011 0000 */
void Upd7801::SUBNB_A_V()
{
	uint8_t tmp = A - V;
	ZHC_SUB( tmp, A, 0 );
	A = tmp;
	SKIP_NC;
}

/* 60 b2: 0110 0000 1011 0010 */
void Upd7801::SUBNB_A_B()
{
	uint8_t tmp = A - B;
	ZHC_SUB( tmp, A, 0 );
	A = tmp;
	SKIP_NC;
}

/* 60 b3: 0110 0000 1011 0011 */
void Upd7801::SUBNB_A_C()
{
	uint8_t tmp = A - C;
	ZHC_SUB( tmp, A, 0 );
	A = tmp;
	SKIP_NC;
}

/* 60 b4: 0110 0000 1011 0100 */
void Upd7801::SUBNB_A_D()
{
	uint8_t tmp = A - D;
	ZHC_SUB( tmp, A, 0 );
	A = tmp;
	SKIP_NC;
}

/* 60 b5: 0110 0000 1011 0101 */
void Upd7801::SUBNB_A_E()
{
	uint8_t tmp = A - E;
	ZHC_SUB( tmp, A, 0 );
	A = tmp;
	SKIP_NC;
}

/* 60 b6: 0110 0000 1011 0110 */
void Upd7801::SUBNB_A_H()
{
	uint8_t tmp = A - H;
	ZHC_SUB( tmp, A, 0 );
	A = tmp;
	SKIP_NC;
}

/* 60 b7: 0110 0000 1011 0111 */
void Upd7801::SUBNB_A_L()
{
	uint8_t tmp = A - L;
	ZHC_SUB( tmp, A, 0 );
	A = tmp;
	SKIP_NC;
}

/* 60 b8: 0110 0000 1011 1000 */
void Upd7801::LTA_A_V()
{
	uint8_t tmp = A - V;
	ZHC_SUB( tmp, A, 0 );
	SKIP_CY;
}

/* 60 ba: 0110 0000 1011 1010 */
void Upd7801::LTA_A_B()
{
	uint8_t tmp = A - B;
	ZHC_SUB( tmp, A, 0 );
	SKIP_CY;
}

/* 60 bb: 0110 0000 1011 1011 */
void Upd7801::LTA_A_C()
{
	uint8_t tmp = A - C;
	ZHC_SUB( tmp, A, 0 );
	SKIP_CY;
}

/* 60 bc: 0110 0000 1011 1100 */
void Upd7801::LTA_A_D()
{
	uint8_t tmp = A - D;
	ZHC_SUB( tmp, A, 0 );
	SKIP_CY;
}

/* 60 bd: 0110 0000 1011 1101 */
void Upd7801::LTA_A_E()
{
	uint8_t tmp = A - E;
	ZHC_SUB( tmp, A, 0 );
	SKIP_CY;
}

/* 60 be: 0110 0000 1011 1110 */
void Upd7801::LTA_A_H()
{
	uint8_t tmp = A - H;
	ZHC_SUB( tmp, A, 0 );
	SKIP_CY;
}

/* 60 bf: 0110 0000 1011 1111 */
void Upd7801::LTA_A_L()
{
	uint8_t tmp = A - L;
	ZHC_SUB( tmp, A, 0 );
	SKIP_CY;
}

/* 60 c0: 0110 0000 1100 0000 */
void Upd7801::ADD_A_V()
{
	uint8_t tmp = A + V;
	ZHC_ADD( tmp, A, 0 );
	A = tmp;
}

/* 60 c2: 0110 0000 1100 0010 */
void Upd7801::ADD_A_B()
{
	uint8_t tmp = A + B;
	ZHC_ADD( tmp, A, 0 );
	A = tmp;
}

/* 60 c3: 0110 0000 1100 0011 */
void Upd7801::ADD_A_C()
{
	uint8_t tmp = A + C;
	ZHC_ADD( tmp, A, 0 );
	A = tmp;
}

/* 60 c4: 0110 0000 1100 0100 */
void Upd7801::ADD_A_D()
{
	uint8_t tmp = A + D;
	ZHC_ADD( tmp, A, 0 );
	A = tmp;
}

/* 60 c5: 0110 0000 1100 0101 */
void Upd7801::ADD_A_E()
{
	uint8_t tmp = A + E;
	ZHC_ADD( tmp, A, 0 );
	A = tmp;
}

/* 60 c6: 0110 0000 1100 0110 */
void Upd7801::ADD_A_H()
{
	uint8_t tmp = A + H;
	ZHC_ADD( tmp, A, 0 );
	A = tmp;
}

/* 60 c7: 0110 0000 1100 0111 */
void Upd7801::ADD_A_L()
{
	uint8_t tmp = A + L;
	ZHC_ADD( tmp, A, 0 );
	A = tmp;
}

/* 60 c8: 0110 0000 1100 1000 */
void Upd7801::ONA_A_V()
{
	if (A & V)
		PSW = (PSW & ~Z) | SK;
	else
		PSW |= Z;
}

/* 60 c9: 0110 0000 1100 1001 */
void Upd7801::ONA_A_A()
{
	if (A & A)
		PSW = (PSW & ~Z) | SK;
	else
		PSW |= Z;
}

/* 60 ca: 0110 0000 1100 1010 */
void Upd7801::ONA_A_B()
{
	if (A & B)
		PSW = (PSW & ~Z) | SK;
	else
		PSW |= Z;
}

/* 60 cb: 0110 0000 1100 1011 */
void Upd7801::ONA_A_C()
{
	if (A & C)
		PSW = (PSW & ~Z) | SK;
	else
		PSW |= Z;
}

/* 60 cc: 0110 0000 1100 1100 */
void Upd7801::ONA_A_D()
{
	if (A & D)
		PSW = (PSW & ~Z) | SK;
	else
		PSW |= Z;
}

/* 60 cd: 0110 0000 1100 1101 */
void Upd7801::ONA_A_E()
{
	if (A & E)
		PSW = (PSW & ~Z) | SK;
	else
		PSW |= Z;
}

/* 60 ce: 0110 0000 1100 1110 */
void Upd7801::ONA_A_H()
{
	if (A & H)
		PSW = (PSW & ~Z) | SK;
	else
		PSW |= Z;
}

/* 60 cf: 0110 0000 1100 1111 */
void Upd7801::ONA_A_L()
{
	if (A & L)
		PSW = (PSW & ~Z) | SK;
	else
		PSW |= Z;
}

/* 60 d0: 0110 0000 1101 0000 */
void Upd7801::ADC_A_V()
{
	uint8_t tmp = A + V + (PSW & CY);
	ZHC_ADD( tmp, A, (PSW & CY) );
	A = tmp;
}

/* 60 d2: 0110 0000 1101 0010 */
void Upd7801::ADC_A_B()
{
	uint8_t tmp = A + B + (PSW & CY);
	ZHC_ADD( tmp, A, (PSW & CY) );
	A = tmp;
}

/* 60 d3: 0110 0000 1101 0011 */
void Upd7801::ADC_A_C()
{
	uint8_t tmp = A + C + (PSW & CY);
	ZHC_ADD( tmp, A, (PSW & CY) );
	A = tmp;
}

/* 60 d4: 0110 0000 1101 0100 */
void Upd7801::ADC_A_D()
{
	uint8_t tmp = A + D + (PSW & CY);
	ZHC_ADD( tmp, A, (PSW & CY) );
	A = tmp;
}

/* 60 d5: 0110 0000 1101 0101 */
void Upd7801::ADC_A_E()
{
	uint8_t tmp = A + E + (PSW & CY);
	ZHC_ADD( tmp, A, (PSW & CY) );
	A = tmp;
}

/* 60 d6: 0110 0000 1101 0110 */
void Upd7801::ADC_A_H()
{
	uint8_t tmp = A + H + (PSW & CY);
	ZHC_ADD( tmp, A, (PSW & CY) );
	A = tmp;
}

/* 60 d7: 0110 0000 1101 0111 */
void Upd7801::ADC_A_L()
{
	uint8_t tmp = A + L + (PSW & CY);
	ZHC_ADD( tmp, A, (PSW & CY) );
	A = tmp;
}

/* 60 d8: 0110 0000 1101 1000 */
void Upd7801::OFFA_A_V()
{
	if ( A & V )
		PSW &= ~Z;
	else
		PSW = PSW | Z | SK;
}

/* 60 d9: 0110 0000 1101 1001 */
void Upd7801::OFFA_A_A()
{
	if ( A & A )
		PSW &= ~Z;
	else
		PSW = PSW | Z | SK;
}

/* 60 da: 0110 0000 1101 1010 */
void Upd7801::OFFA_A_B()
{
	if ( A & B )
		PSW &= ~Z;
	else
		PSW = PSW | Z | SK;
}

/* 60 db: 0110 0000 1101 1011 */
void Upd7801::OFFA_A_C()
{
	if ( A & C )
		PSW &= ~Z;
	else
		PSW = PSW | Z | SK;
}

/* 60 dc: 0110 0000 1101 1100 */
void Upd7801::OFFA_A_D()
{
	if ( A & D )
		PSW &= ~Z;
	else
		PSW = PSW | Z | SK;
}

/* 60 dd: 0110 0000 1101 1101 */
void Upd7801::OFFA_A_E()
{
	if ( A & E )
		PSW &= ~Z;
	else
		PSW = PSW | Z | SK;
}

/* 60 de: 0110 0000 1101 1110 */
void Upd7801::OFFA_A_H()
{
	if ( A & H )
		PSW &= ~Z;
	else
		PSW = PSW | Z | SK;
}

/* 60 df: 0110 0000 1101 1111 */
void Upd7801::OFFA_A_L()
{
	if ( A & L )
		PSW &= ~Z;
	else
		PSW = PSW | Z | SK;
}

/* 60 e0: 0110 0000 1110 0000 */
void Upd7801::SUB_A_V()
{
	uint8_t tmp = A - V;
	ZHC_SUB( tmp, A, 0 );
	A = tmp;
}

/* 60 e2: 0110 0000 1110 0010 */
void Upd7801::SUB_A_B()
{
	uint8_t tmp = A - B;
	ZHC_SUB( tmp, A, 0 );
	A = tmp;
}

/* 60 e3: 0110 0000 1110 0011 */
void Upd7801::SUB_A_C()
{
	uint8_t tmp = A - C;
	ZHC_SUB( tmp, A, 0 );
	A = tmp;
}

/* 60 e4: 0110 0000 1110 0100 */
void Upd7801::SUB_A_D()
{
	uint8_t tmp = A - D;
	ZHC_SUB( tmp, A, 0 );
	A = tmp;
}

/* 60 e5: 0110 0000 1110 0101 */
void Upd7801::SUB_A_E()
{
	uint8_t tmp = A - E;
	ZHC_SUB( tmp, A, 0 );
	A = tmp;
}

/* 60 e6: 0110 0000 1110 0110 */
void Upd7801::SUB_A_H()
{
	uint8_t tmp = A - H;
	ZHC_SUB( tmp, A, 0 );
	A = tmp;
}

/* 60 e7: 0110 0000 1110 0111 */
void Upd7801::SUB_A_L()
{
	uint8_t tmp = A - L;
	ZHC_SUB( tmp, A, 0 );
	A = tmp;
}

/* 60 e8: 0110 0000 1110 1000 */
void Upd7801::NEA_A_V()
{
	uint8_t tmp = A - V;
	ZHC_SUB( tmp, A, 0 );
	SKIP_NZ;
}

/* 60 ea: 0110 0000 1110 1010 */
void Upd7801::NEA_A_B()
{
	uint8_t tmp = A - B;
	ZHC_SUB( tmp, A, 0 );
	SKIP_NZ;
}

/* 60 eb: 0110 0000 1110 1011 */
void Upd7801::NEA_A_C()
{
	uint8_t tmp = A - C;
	ZHC_SUB( tmp, A, 0 );
	SKIP_NZ;
}

/* 60 ec: 0110 0000 1110 1100 */
void Upd7801::NEA_A_D()
{
	uint8_t tmp = A - D;
	ZHC_SUB( tmp, A, 0 );
	SKIP_NZ;
}

/* 60 ed: 0110 0000 1110 1101 */
void Upd7801::NEA_A_E()
{
	uint8_t tmp = A - E;
	ZHC_SUB( tmp, A, 0 );
	SKIP_NZ;
}

/* 60 ee: 0110 0000 1110 1110 */
void Upd7801::NEA_A_H()
{
	uint8_t tmp = A - H;
	ZHC_SUB( tmp, A, 0 );
	SKIP_NZ;
}

/* 60 ef: 0110 0000 1110 1111 */
void Upd7801::NEA_A_L()
{
	uint8_t tmp = A - L;
	ZHC_SUB( tmp, A, 0 );
	SKIP_NZ;
}

/* 60 f0: 0110 0000 1111 0000 */
void Upd7801::SBB_A_V()
{
	uint8_t tmp = A - V - (PSW & CY);
	ZHC_SUB( tmp, A, (PSW & CY) );
	A = tmp;
}

/* 60 f2: 0110 0000 1111 0010 */
void Upd7801::SBB_A_B()
{
	uint8_t tmp = A - B - (PSW & CY);
	ZHC_SUB( tmp, A, (PSW & CY) );
	A = tmp;
}

/* 60 f3: 0110 0000 1111 0011 */
void Upd7801::SBB_A_C()
{
	uint8_t tmp = A - C - (PSW & CY);
	ZHC_SUB( tmp, A, (PSW & CY) );
	A = tmp;
}

/* 60 f4: 0110 0000 1111 0100 */
void Upd7801::SBB_A_D()
{
	uint8_t tmp = A - D - (PSW & CY);
	ZHC_SUB( tmp, A, (PSW & CY) );
	A = tmp;
}

/* 60 f5: 0110 0000 1111 0101 */
void Upd7801::SBB_A_E()
{
	uint8_t tmp = A - E - (PSW & CY);
	ZHC_SUB( tmp, A, (PSW & CY) );
	A = tmp;
}

/* 60 f6: 0110 0000 1111 0110 */
void Upd7801::SBB_A_H()
{
	uint8_t tmp = A - H - (PSW & CY);
	ZHC_SUB( tmp, A, (PSW & CY) );
	A = tmp;
}

/* 60 f7: 0110 0000 1111 0111 */
void Upd7801::SBB_A_L()
{
	uint8_t tmp = A - L - (PSW & CY);
	ZHC_SUB( tmp, A, (PSW & CY) );
	A = tmp;
}

/* 60 f8: 0110 0000 1111 1000 */
void Upd7801::EQA_A_V()
{
	uint8_t tmp = A - V;
	ZHC_SUB( tmp, A, 0 );
	SKIP_Z;
}

/* 60 fa: 0110 0000 1111 1010 */
void Upd7801::EQA_A_B()
{
	uint8_t tmp = A - B;
	ZHC_SUB( tmp, A, 0 );
	SKIP_Z;
}

/* 60 fb: 0110 0000 1111 1011 */
void Upd7801::EQA_A_C()
{
	uint8_t tmp = A - C;
	ZHC_SUB( tmp, A, 0 );
	SKIP_Z;
}

/* 60 fc: 0110 0000 1111 1100 */
void Upd7801::EQA_A_D()
{
	uint8_t tmp = A - D;
	ZHC_SUB( tmp, A, 0 );
	SKIP_Z;
}

/* 60 fd: 0110 0000 1111 1101 */
void Upd7801::EQA_A_E()
{
	uint8_t tmp = A - E;
	ZHC_SUB( tmp, A, 0 );
	SKIP_Z;
}

/* 60 fe: 0110 0000 1111 1110 */
void Upd7801::EQA_A_H()
{
	uint8_t tmp = A - H;
	ZHC_SUB( tmp, A, 0 );
	SKIP_Z;
}

/* 60 ff: 0110 0000 1111 1111 */
void Upd7801::EQA_A_L()
{
	uint8_t tmp = A - L;
	ZHC_SUB( tmp, A, 0 );
	SKIP_Z;
}

/* 64 08: 0110 0100 0000 1000 xxxx xxxx */
void Upd7801::ANI_PA_xx()
{
	uint8_t pa = RP( UPD7810_PORTA), imm;
	RDOPARG( imm );
	pa &= imm;
	WP( UPD7810_PORTA, pa );
	SET_Z(pa);
}

/* 64 09: 0110 0100 0000 1001 xxxx xxxx */
void Upd7801::ANI_PB_xx()
{
	uint8_t pb = RP( UPD7810_PORTB), imm;
	RDOPARG( imm );
	pb &= imm;
	WP( UPD7810_PORTB, pb );
	SET_Z(pb);
}

/* 64 0a: 0110 0100 0000 1010 xxxx xxxx */
void Upd7801::ANI_PC_xx()
{
	uint8_t pc = RP( UPD7810_PORTC), imm;
	RDOPARG( imm );
	pc &= imm;
	WP( UPD7810_PORTC, pc );
	SET_Z(pc);
}

/* 64 0f: 0110 0100 0000 1111 xxxx xxxx */
void Upd7801::ANI_MKL_xx()
{
	uint8_t imm;
	RDOPARG( imm );
	MKL &= imm;
	SET_Z(MKL);
}

/* 64 10: 0110 0100 0001 0000 xxxx xxxx */
void Upd7801::XRI_PA_xx()
{
	uint8_t pa = RP( UPD7810_PORTA ), imm;
	RDOPARG( imm );
	pa ^= imm;
	WP( UPD7810_PORTA, pa );
	SET_Z(pa);
}

/* 64 11: 0110 0100 0001 0001 xxxx xxxx */
void Upd7801::XRI_PB_xx()
{
	uint8_t pb = RP( UPD7810_PORTB ), imm;
	RDOPARG( imm );
	pb ^= imm;
	WP( UPD7810_PORTB, pb );
	SET_Z(pb);
}

/* 64 12: 0110 0100 0001 0010 xxxx xxxx */
void Upd7801::XRI_PC_xx()
{
	uint8_t pc = RP( UPD7810_PORTC ), imm;
	RDOPARG( imm );
	pc ^= imm;
	WP( UPD7810_PORTC, pc );
	SET_Z(pc);
}

/* 64 17: 0110 0100 0001 0111 xxxx xxxx */
void Upd7801::XRI_MKL_xx()
{
	uint8_t imm;
	RDOPARG( imm );
	MKL ^= imm;
	SET_Z(MKL);
}

/* 64 18: 0110 0100 0001 1000 xxxx xxxx */
void Upd7801::ORI_PA_xx()
{
	uint8_t pa = RP( UPD7810_PORTA ), imm;
	RDOPARG( imm );
	pa |= imm;
	WP( UPD7810_PORTA, pa );
	SET_Z(pa);
}

/* 64 19: 0110 0100 0001 1001 xxxx xxxx */
void Upd7801::ORI_PB_xx()
{
	uint8_t pb = RP( UPD7810_PORTB ), imm;
	RDOPARG( imm );
	pb |= imm;
	WP( UPD7810_PORTB, pb );
	SET_Z(pb);
}

/* 64 1a: 0110 0100 0001 1010 xxxx xxxx */
void Upd7801::ORI_PC_xx()
{
	uint8_t pc = RP( UPD7810_PORTC ), imm;
	RDOPARG( imm );
	pc |= imm;
	WP( UPD7810_PORTC, pc );
	SET_Z(pc);
}

/* 64 1f: 0110 0100 0001 1111 xxxx xxxx */
void Upd7801::ORI_MKL_xx()
{
	uint8_t imm;
	RDOPARG( imm );
	MKL |= imm;
	SET_Z(MKL);
}

/* 64 20: 0110 0100 0010 0000 xxxx xxxx */
void Upd7801::ADINC_PA_xx()
{
	uint8_t pa = RP( UPD7810_PORTA );
	uint8_t tmp, imm;

	RDOPARG( imm );
	tmp = pa + imm;

	ZHC_ADD( tmp, pa, 0 );
	WP( UPD7810_PORTA , tmp );
	SKIP_NC;
}

/* 64 21: 0110 0100 0010 0001 xxxx xxxx */
void Upd7801::ADINC_PB_xx()
{
	uint8_t pb = RP( UPD7810_PORTB );
	uint8_t tmp, imm;

	RDOPARG( imm );
	tmp = pb + imm;

	ZHC_ADD( tmp, pb, 0 );
	WP( UPD7810_PORTB, tmp );
	SKIP_NC;
}

/* 64 22: 0110 0100 0010 0010 xxxx xxxx */
void Upd7801::ADINC_PC_xx()
{
	uint8_t pc = RP( UPD7810_PORTC );
	uint8_t tmp, imm;

	RDOPARG( imm );
	tmp = pc + imm;

	ZHC_ADD( tmp, pc, 0 );
	WP( UPD7810_PORTC, tmp );
	SKIP_NC;
}

/* 64 27: 0110 0100 0010 0111 xxxx xxxx */
void Upd7801::ADINC_MKL_xx()
{
	uint8_t tmp, imm;

	RDOPARG( imm );
	tmp = MKL + imm;

	ZHC_ADD( tmp, MKL, 0 );
	MKL = tmp;
	SKIP_NC;
}

/* 64 28: 0110 0100 0010 1000 xxxx xxxx */
void Upd7801::GTI_PA_xx()
{
	uint8_t pa = RP( UPD7810_PORTA ), imm;
	uint16_t tmp;

	RDOPARG( imm );
	tmp = pa - imm - 1;
	ZHC_SUB( tmp, pa, 0 );

	SKIP_NC;
}

/* 64 29: 0110 0100 0010 1001 xxxx xxxx */
void Upd7801::GTI_PB_xx()
{
	uint8_t pb = RP( UPD7810_PORTB ), imm;
	uint16_t tmp;

	RDOPARG( imm );
	tmp = pb - imm - 1;
	ZHC_SUB( tmp, pb, 0 );

	SKIP_NC;
}

/* 64 2a: 0110 0100 0010 1010 xxxx xxxx */
void Upd7801::GTI_PC_xx()
{
	uint8_t pc = RP( UPD7810_PORTC ), imm;
	uint16_t tmp;

	RDOPARG( imm );
	tmp = pc - imm - 1;
	ZHC_SUB( tmp, pc, 0 );

	SKIP_NC;
}

/* 64 2f: 0110 0100 0010 1111 xxxx xxxx */
void Upd7801::GTI_MKL_xx()
{
	uint8_t imm;
	uint16_t tmp;

	RDOPARG( imm );
	tmp = MKL - imm - 1;
	ZHC_SUB( tmp, MKL, 0 );

	SKIP_NC;
}

/* 64 30: 0110 0100 0011 0000 xxxx xxxx */
void Upd7801::SUINB_PA_xx()
{
	uint8_t pa = RP( UPD7810_PORTA ), tmp, imm;

	RDOPARG( imm );
	tmp = pa - imm;
	ZHC_SUB( tmp, pa, 0 );
	pa = tmp;
	WP( UPD7810_PORTA, pa );
	SKIP_NC;
}

/* 64 31: 0110 0100 0011 0001 xxxx xxxx */
void Upd7801::SUINB_PB_xx()
{
	uint8_t pb = RP( UPD7810_PORTB ), tmp, imm;

	RDOPARG( imm );
	tmp = pb - imm;
	ZHC_SUB( tmp, pb, 0 );
	pb = tmp;
	WP( UPD7810_PORTB, pb );
	SKIP_NC;
}

/* 64 32: 0110 0100 0011 0010 xxxx xxxx */
void Upd7801::SUINB_PC_xx()
{
	uint8_t pc = RP( UPD7810_PORTC ), tmp, imm;

	RDOPARG( imm );
	tmp = pc - imm;
	ZHC_SUB( tmp, pc, 0 );
	pc = tmp;
	WP( UPD7810_PORTC, pc );
	SKIP_NC;
}

/* 64 37: 0110 0100 0011 0111 xxxx xxxx */
void Upd7801::SUINB_MKL_xx()
{
	uint8_t tmp, imm;

	RDOPARG( imm );
	tmp = MKL - imm;
	ZHC_SUB( tmp, MKL, 0 );
	MKL = tmp;
	SKIP_NC;
}

/* 64 38: 0110 0100 0011 1000 xxxx xxxx */
void Upd7801::LTI_PA_xx()
{
	uint8_t pa = RP( UPD7810_PORTA ), tmp, imm;
	RDOPARG( imm );
	tmp = pa - imm;
	ZHC_SUB( tmp, pa, 0 );
	SKIP_CY;
}

/* 64 39: 0110 0100 0011 1001 xxxx xxxx */
void Upd7801::LTI_PB_xx()
{
	uint8_t pb = RP( UPD7810_PORTB ), tmp, imm;
	RDOPARG( imm );
	tmp = pb - imm;
	ZHC_SUB( tmp, pb, 0 );
	SKIP_CY;
}

/* 64 3a: 0110 0100 0011 1010 xxxx xxxx */
void Upd7801::LTI_PC_xx()
{
	uint8_t pc = RP( UPD7810_PORTC ), tmp, imm;
	RDOPARG( imm );
	tmp = pc - imm;
	ZHC_SUB( tmp, pc, 0 );
	SKIP_CY;
}

/* 64 3f: 0110 0100 0011 1111 xxxx xxxx */
void Upd7801::LTI_MKL_xx()
{
	uint8_t tmp, imm;

	RDOPARG( imm );
	tmp = MKL - imm;
	ZHC_SUB( tmp, MKL, 0 );
	SKIP_CY;
}

/* 64 40: 0110 0100 0100 0000 xxxx xxxx */
void Upd7801::ADI_PA_xx()
{
	uint8_t pa = RP( UPD7810_PORTA ), tmp, imm;

	RDOPARG( imm );
	tmp = pa + imm;
	ZHC_ADD( tmp, pa, 0 );
	pa = tmp;
	WP( UPD7810_PORTA, pa );
}

/* 64 41: 0110 0100 0100 0001 xxxx xxxx */
void Upd7801::ADI_PB_xx()
{
	uint8_t pb = RP( UPD7810_PORTB ), tmp, imm;

	RDOPARG( imm );
	tmp = pb + imm;
	ZHC_ADD( tmp, pb, 0 );
	pb = tmp;
	WP( UPD7810_PORTB, pb );
}

/* 64 42: 0110 0100 0100 0010 xxxx xxxx */
void Upd7801::ADI_PC_xx()
{
	uint8_t pc = RP( UPD7810_PORTC ), tmp, imm;

	RDOPARG( imm );
	tmp = pc + imm;
	ZHC_ADD( tmp, pc, 0 );
	pc = tmp;
	WP( UPD7810_PORTC, pc );
}

/* 64 47: 0110 0100 0100 0111 xxxx xxxx */
void Upd7801::ADI_MKL_xx()
{
	uint8_t tmp, imm;

	RDOPARG( imm );
	tmp = MKL + imm;
	ZHC_ADD( tmp, MKL, 0 );
	MKL = tmp;
}

/* 64 48: 0110 0100 0100 1000 xxxx xxxx */
void Upd7801::ONI_PA_xx()
{
	uint8_t pa = RP( UPD7810_PORTA ), imm;

	RDOPARG( imm );
	SET_Z( pa & imm );
	SKIP_NZ;
}

/* 64 49: 0110 0100 0100 1001 xxxx xxxx */
void Upd7801::ONI_PB_xx()
{
	uint8_t pb = RP( UPD7810_PORTB ), imm;

	RDOPARG( imm );
	SET_Z( pb & imm );
	SKIP_NZ;
}

/* 64 4a: 0110 0100 0100 1010 xxxx xxxx */
void Upd7801::ONI_PC_xx()
{
	uint8_t pc = RP( UPD7810_PORTC ), imm;

	RDOPARG( imm );
	SET_Z( pc & imm );
	SKIP_NZ;
}

/* 64 4f: 0110 0100 0100 1111 xxxx xxxx */
void Upd7801::ONI_MKL_xx()
{
	uint8_t imm;

	RDOPARG( imm );
	SET_Z( MKL & imm );
	SKIP_NZ;
}

/* 64 50: 0110 0100 0101 0000 xxxx xxxx */
void Upd7801::ACI_PA_xx()
{
	uint8_t pa = RP( UPD7810_PORTA ), tmp, imm;

	RDOPARG( imm );
	tmp = pa + imm + (PSW & CY);
	ZHC_ADD( tmp, pa, (PSW & CY) );
	pa = tmp;
	WP( UPD7810_PORTA, pa );
}

/* 64 51: 0110 0100 0101 0001 xxxx xxxx */
void Upd7801::ACI_PB_xx()
{
	uint8_t pb = RP( UPD7810_PORTB ), tmp, imm;

	RDOPARG( imm );
	tmp = pb + imm + (PSW & CY);
	ZHC_ADD( tmp, pb, (PSW & CY) );
	pb = tmp;
	WP( UPD7810_PORTB, pb );
}

/* 64 52: 0110 0100 0101 0010 xxxx xxxx */
void Upd7801::ACI_PC_xx()
{
	uint8_t pc = RP( UPD7810_PORTC ), tmp, imm;

	RDOPARG( imm );
	tmp = pc + imm + (PSW & CY);
	ZHC_ADD( tmp, pc, (PSW & CY) );
	pc = tmp;
	WP( UPD7810_PORTC, pc );
}

/* 64 57: 0110 0100 0101 0111 xxxx xxxx */
void Upd7801::ACI_MKL_xx()
{
	uint8_t imm, tmp;

	RDOPARG( imm );
	tmp = MKL + imm + (PSW & CY);
	ZHC_ADD( tmp, MKL, (PSW & CY) );
	MKL = tmp;
}

/* 64 58: 0110 0100 0101 1000 xxxx xxxx */
void Upd7801::OFFI_PA_xx()
{
	uint8_t pa = RP( UPD7810_PORTA ), imm;

	RDOPARG( imm );
	SET_Z( pa & imm );
	SKIP_Z;
}

/* 64 59: 0110 0100 0101 1001 xxxx xxxx */
void Upd7801::OFFI_PB_xx()
{
	uint8_t pb = RP( UPD7810_PORTB ), imm;

	RDOPARG( imm );
	SET_Z( pb & imm );
	SKIP_Z;
}

/* 64 5a: 0110 0100 0101 1010 xxxx xxxx */
void Upd7801::OFFI_PC_xx()
{
	uint8_t pc = RP( UPD7810_PORTC ), imm;

	RDOPARG( imm );
	SET_Z( pc & imm );
	SKIP_Z;
}

/* 64 5f: 0110 0100 0101 1111 xxxx xxxx */
void Upd7801::OFFI_MKL_xx()
{
	uint8_t imm;

	RDOPARG( imm );
	SET_Z( MKL & imm );
	SKIP_Z;
}

/* 64 60: 0110 0100 0110 0000 xxxx xxxx */
void Upd7801::SUI_PA_xx()
{
	uint8_t pa = RP( UPD7810_PORTA ), tmp, imm;

	RDOPARG( imm );
	tmp = pa - imm;
	ZHC_SUB( tmp, pa, 0 );
	pa = tmp;
	WP( UPD7810_PORTA, pa );
}

/* 64 61: 0110 0100 0110 0001 xxxx xxxx */
void Upd7801::SUI_PB_xx()
{
	uint8_t pb = RP( UPD7810_PORTB ), tmp, imm;

	RDOPARG( imm );
	tmp = pb - imm;
	ZHC_SUB( tmp, pb, 0 );
	pb = tmp;
	WP( UPD7810_PORTB, pb );
}

/* 64 62: 0110 0100 0110 0010 xxxx xxxx */
void Upd7801::SUI_PC_xx()
{
	uint8_t pc = RP( UPD7810_PORTC ), tmp, imm;

	RDOPARG( imm );
	tmp = pc - imm;
	ZHC_SUB( tmp, pc, 0 );
	pc = tmp;
	WP( UPD7810_PORTC, pc );
}

/* 64 67: 0110 0100 0110 0111 xxxx xxxx */
void Upd7801::SUI_MKL_xx()
{
	uint8_t tmp, imm;

	RDOPARG( imm );
	tmp = MKL - imm;
	ZHC_SUB( tmp, MKL, 0 );
	MKL = tmp;
}

/* 64 68: 0110 0100 0110 1000 xxxx xxxx */
void Upd7801::NEI_PA_xx()
{
	uint8_t pa = RP( UPD7810_PORTA ), tmp, imm;

	RDOPARG( imm );
	tmp = pa - imm;
	ZHC_SUB( tmp, pa, 0 );
	SKIP_NZ;
}

/* 64 69: 0110 0100 0110 1001 xxxx xxxx */
void Upd7801::NEI_PB_xx()
{
	uint8_t pb = RP( UPD7810_PORTB ), tmp, imm;

	RDOPARG( imm );
	tmp = pb - imm;
	ZHC_SUB( tmp, pb, 0 );
	SKIP_NZ;
}

/* 64 6a: 0110 0100 0110 1010 xxxx xxxx */
void Upd7801::NEI_PC_xx()
{
	uint8_t pc = RP( UPD7810_PORTC ), tmp, imm;

	RDOPARG( imm );
	tmp = pc - imm;
	ZHC_SUB( tmp, pc, 0 );
	SKIP_NZ;
}

/* 64 6f: 0110 0100 0110 1111 xxxx xxxx */
void Upd7801::NEI_MKL_xx()
{
	uint8_t tmp, imm;

	RDOPARG( imm );
	tmp = MKL - imm;
	ZHC_SUB( tmp, MKL, 0 );
	SKIP_NZ;
}

/* 64 70: 0110 0100 0111 0000 xxxx xxxx */
void Upd7801::SBI_PA_xx()
{
	uint8_t pa = RP( UPD7810_PORTA ), tmp, imm;

	RDOPARG( imm );
	tmp = pa - imm - (PSW & CY);
	ZHC_SUB( tmp, pa, (PSW & CY) );
	pa = tmp;
	WP( UPD7810_PORTA, pa );
}

/* 64 71: 0110 0100 0111 0001 xxxx xxxx */
void Upd7801::SBI_PB_xx()
{
	uint8_t pb = RP( UPD7810_PORTB ), tmp, imm;

	RDOPARG( imm );
	tmp = pb - imm - (PSW & CY);
	ZHC_SUB( tmp, pb, (PSW & CY) );
	pb = tmp;
	WP( UPD7810_PORTB, pb );
}

/* 64 72: 0110 0100 0111 0010 xxxx xxxx */
void Upd7801::SBI_PC_xx()
{
	uint8_t pc = RP( UPD7810_PORTC ), tmp, imm;

	RDOPARG( imm );
	tmp = pc - imm - (PSW & CY);
	ZHC_SUB( tmp, pc, (PSW & CY) );
	pc = tmp;
	WP( UPD7810_PORTC, pc );
}

/* 64 77: 0110 0100 0111 0111 xxxx xxxx */
void Upd7801::SBI_MKL_xx()
{
	uint8_t tmp, imm;

	RDOPARG( imm );
	tmp = MKL - imm - (PSW & CY);
	ZHC_SUB( tmp, MKL, (PSW & CY) );
	MKL = tmp;
}

/* 64 78: 0110 0100 0111 1000 xxxx xxxx */
void Upd7801::EQI_PA_xx()
{
	uint8_t pa = RP( UPD7810_PORTA ), tmp, imm;

	RDOPARG( imm );
	tmp = pa - imm;
	ZHC_SUB( tmp, pa, 0 );
	SKIP_Z;
}

/* 64 79: 0110 0100 0111 1001 xxxx xxxx */
void Upd7801::EQI_PB_xx()
{
	uint8_t pb = RP( UPD7810_PORTB ), tmp, imm;

	RDOPARG( imm );
	tmp = pb - imm;
	ZHC_SUB( tmp, pb, 0 );
	SKIP_Z;
}

/* 64 7a: 0110 0100 0111 1010 xxxx xxxx */
void Upd7801::EQI_PC_xx()
{
	uint8_t pc = RP( UPD7810_PORTC ), tmp, imm;

	RDOPARG( imm );
	tmp = pc - imm;
	ZHC_SUB( tmp, pc, 0 );
	SKIP_Z;
}

/* 64 7f: 0110 0100 0111 1111 xxxx xxxx */
void Upd7801::EQI_MKL_xx()
{
	uint8_t tmp, imm;

	RDOPARG( imm );
	tmp = MKL - imm;
	ZHC_SUB( tmp, MKL, 0 );
	SKIP_Z;
}

/* prefix 70 */
/* 70 0e: 0111 0000 0000 1110 llll llll hhhh hhhh */
void Upd7801::SSPD_w()
{
	PAIR ea;
	ea.d = 0;

	RDOPARG( ea.b.l );
	RDOPARG( ea.b.h );
	WM( ea.d, SPL );
	WM( ea.d + 1, SPH );
}

/* 70 0f: 0111 0000 0000 1111 llll llll hhhh hhhh */
void Upd7801::LSPD_w()
{
	PAIR ea;
	ea.d = 0;

	RDOPARG( ea.b.l );
	RDOPARG( ea.b.h );
	SPL = RM( ea.d );
	SPH = RM( ea.d + 1 );
}

/* 70 1e: 0111 0000 0001 1110 llll llll hhhh hhhh */
void Upd7801::SBCD_w()
{
	PAIR ea;
	ea.d = 0;

	RDOPARG( ea.b.l );
	RDOPARG( ea.b.h );
	WM( ea.d, C );
	WM( ea.d + 1, B );
}

/* 70 1f: 0111 0000 0001 1111 llll llll hhhh hhhh */
void Upd7801::LBCD_w()
{
	PAIR ea;
	ea.d = 0;

	RDOPARG( ea.b.l );
	RDOPARG( ea.b.h );
	C = RM( ea.d );
	B = RM( ea.d + 1 );
}

/* 70 2e: 0111 0000 0010 1110 llll llll hhhh hhhh */
void Upd7801::SDED_w()
{
	PAIR ea;
	ea.d = 0;

	RDOPARG( ea.b.l );
	RDOPARG( ea.b.h );
	WM( ea.d, E );
	WM( ea.d + 1, D );
}

/* 70 2f: 0111 0000 0010 1111 llll llll hhhh hhhh */
void Upd7801::LDED_w()
{
	PAIR ea;
	ea.d = 0;

	RDOPARG( ea.b.l );
	RDOPARG( ea.b.h );
	E = RM( ea.d );
	D = RM( ea.d + 1 );
}

/* 70 3e: 0111 0000 0011 1110 llll llll hhhh hhhh */
void Upd7801::SHLD_w()
{
	PAIR ea;
	ea.d = 0;

	RDOPARG( ea.b.l );
	RDOPARG( ea.b.h );
	WM( ea.d, L );
	WM( ea.d + 1, H );
}

/* 70 3f: 0111 0000 0011 1111 llll llll hhhh hhhh */
void Upd7801::LHLD_w()
{
	PAIR ea;
	ea.d = 0;

	RDOPARG( ea.b.l );
	RDOPARG( ea.b.h );
	L = RM( ea.d );
	H = RM( ea.d + 1 );
}

/* 70 68: 0111 0000 0110 1000 llll llll hhhh hhhh */
void Upd7801::MOV_V_w()
{
	PAIR ea;
	ea.d = 0;

	RDOPARG( ea.b.l );
	RDOPARG( ea.b.h );
	V = RM( ea.d );
}

/* 70 69: 0111 0000 0110 1001 llll llll hhhh hhhh */
void Upd7801::MOV_A_w()
{
	PAIR ea;
	ea.d = 0;

	RDOPARG( ea.b.l );
	RDOPARG( ea.b.h );
	A = RM( ea.d );
}

/* 70 6a: 0111 0000 0110 1010 llll llll hhhh hhhh */
void Upd7801::MOV_B_w()
{
	PAIR ea;
	ea.d = 0;

	RDOPARG( ea.b.l );
	RDOPARG( ea.b.h );
	B = RM( ea.d );
}

/* 70 6b: 0111 0000 0110 1011 llll llll hhhh hhhh */
void Upd7801::MOV_C_w()
{
	PAIR ea;
	ea.d = 0;

	RDOPARG( ea.b.l );
	RDOPARG( ea.b.h );
	C = RM( ea.d );
}

/* 70 6c: 0111 0000 0110 1100 llll llll hhhh hhhh */
void Upd7801::MOV_D_w()
{
	PAIR ea;
	ea.d = 0;

	RDOPARG( ea.b.l );
	RDOPARG( ea.b.h );
	D = RM( ea.d );
}

/* 70 6d: 0111 0000 0110 1101 llll llll hhhh hhhh */
void Upd7801::MOV_E_w()
{
	PAIR ea;
	ea.d = 0;

	RDOPARG( ea.b.l );
	RDOPARG( ea.b.h );
	E = RM( ea.d );
}

/* 70 6e: 0111 0000 0110 1110 llll llll hhhh hhhh */
void Upd7801::MOV_H_w()
{
	PAIR ea;
	ea.d = 0;

	RDOPARG( ea.b.l );
	RDOPARG( ea.b.h );
	H = RM( ea.d );
}

/* 70 6f: 0111 0000 0110 1111 llll llll hhhh hhhh */
void Upd7801::MOV_L_w()
{
	PAIR ea;
	ea.d = 0;

	RDOPARG( ea.b.l );
	RDOPARG( ea.b.h );
	L = RM( ea.d );
}

/* 70 78: 0111 0000 0111 1000 llll llll hhhh hhhh */
void Upd7801::MOV_w_V()
{
	PAIR ea;
	ea.d = 0;

	RDOPARG( ea.b.l );
	RDOPARG( ea.b.h );
	WM( ea.d, V );
}

/* 70 79: 0111 0000 0111 1001 llll llll hhhh hhhh */
void Upd7801::MOV_w_A()
{
	PAIR ea;
	ea.d = 0;

	RDOPARG( ea.b.l );
	RDOPARG( ea.b.h );
	WM( ea.d, A );
}

/* 70 7a: 0111 0000 0111 1010 llll llll hhhh hhhh */
void Upd7801::MOV_w_B()
{
	PAIR ea;
	ea.d = 0;

	RDOPARG( ea.b.l );
	RDOPARG( ea.b.h );
	WM( ea.d, B );
}

/* 70 7b: 0111 0000 0111 1011 llll llll hhhh hhhh */
void Upd7801::MOV_w_C()
{
	PAIR ea;
	ea.d = 0;

	RDOPARG( ea.b.l );
	RDOPARG( ea.b.h );
	WM( ea.d, C );
}

/* 70 7c: 0111 0000 0111 1100 llll llll hhhh hhhh */
void Upd7801::MOV_w_D()
{
	PAIR ea;
	ea.d = 0;

	RDOPARG( ea.b.l );
	RDOPARG( ea.b.h );
	WM( ea.d, D );
}

/* 70 7d: 0111 0000 0111 1101 llll llll hhhh hhhh */
void Upd7801::MOV_w_E()
{
	PAIR ea;
	ea.d = 0;

	RDOPARG( ea.b.l );
	RDOPARG( ea.b.h );
	WM( ea.d, E );
}

/* 70 7e: 0111 0000 0111 1110 llll llll hhhh hhhh */
void Upd7801::MOV_w_H()
{
	PAIR ea;
	ea.d = 0;

	RDOPARG( ea.b.l );
	RDOPARG( ea.b.h );
	WM( ea.d, H );
}

/* 70 7f: 0111 0000 0111 1111 llll llll hhhh hhhh */
void Upd7801::MOV_w_L()
{
	PAIR ea;
	ea.d = 0;

	RDOPARG( ea.b.l );
	RDOPARG( ea.b.h );
	WM( ea.d, L );
}

/* 70 89: 0111 0000 1000 1001 */
void Upd7801::ANAX_B()
{
	A &= RM( BC );
	SET_Z(A);
}

/* 70 8a: 0111 0000 1000 1010 */
void Upd7801::ANAX_D()
{
	A &= RM( DE );
	SET_Z(A);
}

/* 70 8b: 0111 0000 1000 1011 */
void Upd7801::ANAX_H()
{
	A &= RM( HL );
	SET_Z(A);
}

/* 70 8c: 0111 0000 1000 1100 */
void Upd7801::ANAX_Dp()
{
	A &= RM( DE );
	DE++;
	SET_Z(A);
}

/* 70 8d: 0111 0000 1000 1101 */
void Upd7801::ANAX_Hp()
{
	A &= RM( HL );
	HL++;
	SET_Z(A);
}

/* 70 8e: 0111 0000 1000 1110 */
void Upd7801::ANAX_Dm()
{
	A &= RM( DE );
	DE--;
	SET_Z(A);
}

/* 70 8f: 0111 0000 1000 1111 */
void Upd7801::ANAX_Hm()
{
	A &= RM( HL );
	HL--;
	SET_Z(A);
}

/* 70 91: 0111 0000 1001 0001 */
void Upd7801::XRAX_B()
{
	A ^= RM( BC );
	SET_Z(A);
}

/* 70 92: 0111 0000 1001 0010 */
void Upd7801::XRAX_D()
{
	A ^= RM( DE );
	SET_Z(A);
}

/* 70 93: 0111 0000 1001 0011 */
void Upd7801::XRAX_H()
{
	A ^= RM( HL );
	SET_Z(A);
}

/* 70 94: 0111 0000 1001 0100 */
void Upd7801::XRAX_Dp()
{
	A ^= RM( DE );
	DE++;
	SET_Z(A);
}

/* 70 95: 0111 0000 1001 0101 */
void Upd7801::XRAX_Hp()
{
	A ^= RM( HL );
	HL++;
	SET_Z(A);
}

/* 70 96: 0111 0000 1001 0110 */
void Upd7801::XRAX_Dm()
{
	A ^= RM( DE );
	DE--;
	SET_Z(A);
}

/* 70 97: 0111 0000 1001 0111 */
void Upd7801::XRAX_Hm()
{
	A ^= RM( HL );
	HL--;
	SET_Z(A);
}

/* 70 99: 0111 0000 1001 1001 */
void Upd7801::ORAX_B()
{
	A |= RM( BC );
	SET_Z(A);
}

/* 70 9a: 0111 0000 1001 1010 */
void Upd7801::ORAX_D()
{
	A |= RM( DE );
	SET_Z(A);
}

/* 70 9b: 0111 0000 1001 1011 */
void Upd7801::ORAX_H()
{
	A |= RM( HL );
	SET_Z(A);
}

/* 70 9c: 0111 0000 1001 0100 */
void Upd7801::ORAX_Dp()
{
	A |= RM( DE );
	DE++;
	SET_Z(A);
}

/* 70 9d: 0111 0000 1001 1101 */
void Upd7801::ORAX_Hp()
{
	A |= RM( HL );
	HL++;
	SET_Z(A);
}

/* 70 9e: 0111 0000 1001 1110 */
void Upd7801::ORAX_Dm()
{
	A |= RM( DE );
	DE--;
	SET_Z(A);
}

/* 70 9f: 0111 0000 1001 1111 */
void Upd7801::ORAX_Hm()
{
	A |= RM( HL );
	HL--;
	SET_Z(A);
}

/* 70 a1: 0111 0000 1010 0001 */
void Upd7801::ADDNCX_B()
{
	uint8_t tmp = A + RM( BC );
	ZHC_ADD( tmp, A, 0 );
	A = tmp;
	SKIP_NC;
}

/* 70 a2: 0111 0000 1010 0010 */
void Upd7801::ADDNCX_D()
{
	uint8_t tmp = A + RM( DE );
	ZHC_ADD( tmp, A, 0 );
	A = tmp;
	SKIP_NC;
}

/* 70 a3: 0111 0000 1010 0011 */
void Upd7801::ADDNCX_H()
{
	uint8_t tmp = A + RM( HL );
	ZHC_ADD( tmp, A, 0 );
	A = tmp;
	SKIP_NC;
}

/* 70 a4: 0111 0000 1010 0100 */
void Upd7801::ADDNCX_Dp()
{
	uint8_t tmp = A + RM( DE );
	DE++;
	ZHC_ADD( tmp, A, 0 );
	A = tmp;
	SKIP_NC;
}

/* 70 a5: 0111 0000 1010 0101 */
void Upd7801::ADDNCX_Hp()
{
	uint8_t tmp = A + RM( HL );
	HL++;
	ZHC_ADD( tmp, A, 0 );
	A = tmp;
	SKIP_NC;
}

/* 70 a6: 0111 0000 1010 0110 */
void Upd7801::ADDNCX_Dm()
{
	uint8_t tmp = A + RM( DE );
	DE--;
	ZHC_ADD( tmp, A, 0 );
	A = tmp;
	SKIP_NC;
}

/* 70 a7: 0111 0000 1010 0111 */
void Upd7801::ADDNCX_Hm()
{
	uint8_t tmp = A + RM( HL );
	HL--;
	ZHC_ADD( tmp, A, 0 );
	A = tmp;
	SKIP_NC;
}

/* 70 a9: 0111 0000 1010 1001 */
void Upd7801::GTAX_B()
{
	uint16_t tmp = A - RM( BC ) - 1;
	ZHC_SUB( tmp, A, 0 );
	SKIP_NC;
}

/* 70 aa: 0111 0000 1010 1010 */
void Upd7801::GTAX_D()
{
	uint16_t tmp = A - RM( DE ) - 1;
	ZHC_SUB( tmp, A, 0 );
	SKIP_NC;
}

/* 70 ab: 0111 0000 1010 1011 */
void Upd7801::GTAX_H()
{
	uint16_t tmp = A - RM( HL ) - 1;
	ZHC_SUB( tmp, A, 0 );
	SKIP_NC;
}

/* 70 ac: 0111 0000 1010 1100 */
void Upd7801::GTAX_Dp()
{
	uint16_t tmp = A - RM( DE ) - 1;
	DE++;
	ZHC_SUB( tmp, A, 0 );
	SKIP_NC;
}

/* 70 ad: 0111 0000 1010 1101 */
void Upd7801::GTAX_Hp()
{
	uint16_t tmp = A - RM( HL ) - 1;
	HL++;
	ZHC_SUB( tmp, A, 0 );
	SKIP_NC;
}

/* 70 ae: 0111 0000 1010 1110 */
void Upd7801::GTAX_Dm()
{
	uint16_t tmp = A - RM( DE ) - 1;
	DE--;
	ZHC_SUB( tmp, A, 0 );
	SKIP_NC;
}

/* 70 af: 0111 0000 1010 1111 */
void Upd7801::GTAX_Hm()
{
	uint16_t tmp = A - RM( HL ) - 1;
	HL--;
	ZHC_SUB( tmp, A, 0 );
	SKIP_NC;
}

/* 70 b1: 0111 0000 1011 0001 */
void Upd7801::SUBNBX_B()
{
	uint8_t tmp = A - RM( BC );
	ZHC_SUB( tmp, A, 0 );
	A = tmp;
	SKIP_NC;
}

/* 70 b2: 0111 0000 1011 0010 */
void Upd7801::SUBNBX_D()
{
	uint8_t tmp = A - RM( DE );
	ZHC_SUB( tmp, A, 0 );
	A = tmp;
	SKIP_NC;
}

/* 70 b3: 0111 0000 1011 0011 */
void Upd7801::SUBNBX_H()
{
	uint8_t tmp = A - RM( HL );
	ZHC_SUB( tmp, A, 0 );
	A = tmp;
	SKIP_NC;
}

/* 70 b4: 0111 0000 1011 0100 */
void Upd7801::SUBNBX_Dp()
{
	uint8_t tmp = A - RM( DE );
	DE++;
	ZHC_SUB( tmp, A, 0 );
	A = tmp;
	SKIP_NC;
}

/* 70 b5: 0111 0000 1011 0101 */
void Upd7801::SUBNBX_Hp()
{
	uint8_t tmp = A - RM( HL );
	HL++;
	ZHC_SUB( tmp, A, 0 );
	A = tmp;
	SKIP_NC;
}

/* 70 b6: 0111 0000 1011 0110 */
void Upd7801::SUBNBX_Dm()
{
	uint8_t tmp = A - RM( DE );
	DE--;
	ZHC_SUB( tmp, A, 0 );
	A = tmp;
	SKIP_NC;
}

/* 70 b7: 0111 0000 1011 0111 */
void Upd7801::SUBNBX_Hm()
{
	uint8_t tmp = A - RM( HL );
	HL--;
	ZHC_SUB( tmp, A, 0 );
	A = tmp;
	SKIP_NC;
}

/* 70 b9: 0111 0000 1011 1001 */
void Upd7801::LTAX_B()
{
	uint8_t tmp = A - RM( BC );
	ZHC_SUB( tmp, A, 0 );
	SKIP_CY;
}

/* 70 ba: 0111 0000 1011 1010 */
void Upd7801::LTAX_D()
{
	uint8_t tmp = A - RM( DE );
	ZHC_SUB( tmp, A, 0 );
	SKIP_CY;
}

/* 70 bb: 0111 0000 1011 1011 */
void Upd7801::LTAX_H()
{
	uint8_t tmp = A - RM( HL );
	ZHC_SUB( tmp, A, 0 );
	SKIP_CY;
}

/* 70 bc: 0111 0000 1011 1100 */
void Upd7801::LTAX_Dp()
{
	uint8_t tmp = A - RM( DE );
	DE++;
	ZHC_SUB( tmp, A, 0 );
	SKIP_CY;
}

/* 70 bd: 0111 0000 1011 1101 */
void Upd7801::LTAX_Hp()
{
	uint8_t tmp = A - RM( HL );
	HL++;
	ZHC_SUB( tmp, A, 0 );
	SKIP_CY;
}

/* 70 be: 0111 0000 1011 1110 */
void Upd7801::LTAX_Dm()
{
	uint8_t tmp = A - RM( DE );
	DE--;
	ZHC_SUB( tmp, A, 0 );
	SKIP_CY;
}

/* 70 bf: 0111 0000 1011 1111 */
void Upd7801::LTAX_Hm()
{
	uint8_t tmp = A - RM( HL );
	HL--;
	ZHC_SUB( tmp, A, 0 );
	SKIP_CY;
}

/* 70 c1: 0111 0000 1100 0001 */
void Upd7801::ADDX_B()
{
	uint8_t tmp = A + RM( BC );
	ZHC_ADD( tmp, A, 0 );
	A = tmp;
}

/* 70 c2: 0111 0000 1100 0010 */
void Upd7801::ADDX_D()
{
	uint8_t tmp = A + RM( DE );
	ZHC_ADD( tmp, A, 0 );
	A = tmp;
}

/* 70 c3: 0111 0000 1100 0011 */
void Upd7801::ADDX_H()
{
	uint8_t tmp = A + RM( HL );
	ZHC_ADD( tmp, A, 0 );
	A = tmp;
}

/* 70 c4: 0111 0000 1100 0100 */
void Upd7801::ADDX_Dp()
{
	uint8_t tmp = A + RM( DE );
	DE++;
	ZHC_ADD( tmp, A, 0 );
	A = tmp;
}

/* 70 c5: 0111 0000 1100 0101 */
void Upd7801::ADDX_Hp()
{
	uint8_t tmp = A + RM( HL );
	HL++;
	ZHC_ADD( tmp, A, 0 );
	A = tmp;
}

/* 70 c6: 0111 0000 1100 0110 */
void Upd7801::ADDX_Dm()
{
	uint8_t tmp = A + RM( DE );
	DE--;
	ZHC_ADD( tmp, A, 0 );
	A = tmp;
}

/* 70 c7: 0111 0000 1100 0111 */
void Upd7801::ADDX_Hm()
{
	uint8_t tmp = A + RM( HL );
	HL--;
	ZHC_ADD( tmp, A, 0 );
	A = tmp;
}

/* 70 c9: 0111 0000 1100 1001 */
void Upd7801::ONAX_B()
{
	if (A & RM( BC ))
		PSW = (PSW & ~Z) | SK;
	else
		PSW |= Z;
}

/* 70 ca: 0111 0000 1100 1010 */
void Upd7801::ONAX_D()
{
	if (A & RM( DE ))
		PSW = (PSW & ~Z) | SK;
	else
		PSW |= Z;
}

/* 70 cb: 0111 0000 1100 1011 */
void Upd7801::ONAX_H()
{
	if (A & RM( HL ))
		PSW = (PSW & ~Z) | SK;
	else
		PSW |= Z;
}

/* 70 cc: 0111 0000 1100 1100 */
void Upd7801::ONAX_Dp()
{
	if (A & RM( DE ))
		PSW = (PSW & ~Z) | SK;
	else
		PSW |= Z;
	DE++;
}

/* 70 cd: 0111 0000 1100 1101 */
void Upd7801::ONAX_Hp()
{
	if (A & RM( HL ))
		PSW = (PSW & ~Z) | SK;
	else
		PSW |= Z;
	HL++;
}

/* 70 ce: 0111 0000 1100 1110 */
void Upd7801::ONAX_Dm()
{
	if (A & RM( DE ))
		PSW = (PSW & ~Z) | SK;
	else
		PSW |= Z;
	DE--;
}

/* 70 cf: 0111 0000 1100 1111 */
void Upd7801::ONAX_Hm()
{
	if (A & RM( HL ))
		PSW = (PSW & ~Z) | SK;
	else
		PSW |= Z;
	HL--;
}

/* 70 d1: 0111 0000 1101 0001 */
void Upd7801::ADCX_B()
{
	uint8_t tmp = A + RM( BC ) + (PSW & CY);
	ZHC_ADD( tmp, A, (PSW & CY) );
	A = tmp;
}

/* 70 d2: 0111 0000 1101 0010 */
void Upd7801::ADCX_D()
{
	uint8_t tmp = A + RM( DE ) + (PSW & CY);
	ZHC_ADD( tmp, A, (PSW & CY) );
	A = tmp;
}

/* 70 d3: 0111 0000 1101 0011 */
void Upd7801::ADCX_H()
{
	uint8_t tmp = A + RM( HL ) + (PSW & CY);
	ZHC_ADD( tmp, A, (PSW & CY) );
	A = tmp;
}

/* 70 d4: 0111 0000 1101 0100 */
void Upd7801::ADCX_Dp()
{
	uint8_t tmp = A + RM( DE ) + (PSW & CY);
	DE++;
	ZHC_ADD( tmp, A, (PSW & CY) );
	A = tmp;
}

/* 70 d5: 0111 0000 1101 0101 */
void Upd7801::ADCX_Hp()
{
	uint8_t tmp = A + RM( HL ) + (PSW & CY);
	HL++;
	ZHC_ADD( tmp, A, (PSW & CY) );
	A = tmp;
}

/* 70 d6: 0111 0000 1101 0110 */
void Upd7801::ADCX_Dm()
{
	uint8_t tmp = A + RM( DE ) + (PSW & CY);
	DE--;
	ZHC_ADD( tmp, A, (PSW & CY) );
	A = tmp;
}

/* 70 d7: 0111 0000 1101 0111 */
void Upd7801::ADCX_Hm()
{
	uint8_t tmp = A + RM( HL ) + (PSW & CY);
	HL--;
	ZHC_ADD( tmp, A, (PSW & CY) );
	A = tmp;
}

/* 70 d9: 0111 0000 1101 1001 */
void Upd7801::OFFAX_B()
{
	if ( A & RM( BC ) )
		PSW &= ~Z;
	else
		PSW = PSW | Z | SK;
}

/* 70 da: 0111 0000 1101 1010 */
void Upd7801::OFFAX_D()
{
	if ( A & RM( DE ) )
		PSW &= ~Z;
	else
		PSW = PSW | Z | SK;
}

/* 70 db: 0111 0000 1101 1011 */
void Upd7801::OFFAX_H()
{
	if ( A & RM( HL ) )
		PSW &= ~Z;
	else
		PSW = PSW | Z | SK;
}

/* 70 dc: 0111 0000 1101 1100 */
void Upd7801::OFFAX_Dp()
{
	if ( A & RM( DE ) )
		PSW &= ~Z;
	else
		PSW = PSW | Z | SK;
	DE++;
}

/* 70 dd: 0111 0000 1101 1101 */
void Upd7801::OFFAX_Hp()
{
	if ( A & RM( HL ) )
		PSW &= ~Z;
	else
		PSW = PSW | Z | SK;
	HL++;
}

/* 70 de: 0111 0000 1101 1110 */
void Upd7801::OFFAX_Dm()
{
	if ( A & RM( DE ) )
		PSW &= ~Z;
	else
		PSW = PSW | Z | SK;
	DE--;
}

/* 70 df: 0111 0000 1101 1111 */
void Upd7801::OFFAX_Hm()
{
	if ( A & RM( HL ) )
		PSW &= ~Z;
	else
		PSW = PSW | Z | SK;
	HL--;
}

/* 70 e1: 0111 0000 1110 0001 */
void Upd7801::SUBX_B()
{
	uint8_t tmp = A - RM( BC );
	ZHC_SUB( tmp, A, 0 );
	A = tmp;
}

/* 70 e2: 0111 0000 1110 0010 */
void Upd7801::SUBX_D()
{
	uint8_t tmp = A - RM( DE );
	ZHC_SUB( tmp, A, 0 );
	A = tmp;
}

/* 70 e3: 0111 0000 1110 0011 */
void Upd7801::SUBX_H()
{
	uint8_t tmp = A - RM( HL );
	ZHC_SUB( tmp, A, 0 );
	A = tmp;
}

/* 70 e4: 0111 0000 1110 0100 */
void Upd7801::SUBX_Dp()
{
	uint8_t tmp = A - RM( DE );
	ZHC_SUB( tmp, A, 0 );
	A = tmp;
	DE++;
}

/* 70 e5: 0111 0000 1110 0101 */
void Upd7801::SUBX_Hp()
{
	uint8_t tmp = A - RM( HL );
	ZHC_SUB( tmp, A, 0 );
	A = tmp;
	HL++;
}

/* 70 e6: 0111 0000 1110 0110 */
void Upd7801::SUBX_Dm()
{
	uint8_t tmp = A - RM( DE );
	ZHC_SUB( tmp, A, 0 );
	A = tmp;
	DE--;
}

/* 70 e7: 0111 0000 1110 0111 */
void Upd7801::SUBX_Hm()
{
	uint8_t tmp = A - RM( HL );
	ZHC_SUB( tmp, A, 0 );
	A = tmp;
	HL--;
}

/* 70 e9: 0111 0000 1110 1001 */
void Upd7801::NEAX_B()
{
	uint8_t tmp = A - RM( BC );
	ZHC_SUB( tmp, A, 0 );
	SKIP_NZ;
}

/* 70 ea: 0111 0000 1110 1010 */
void Upd7801::NEAX_D()
{
	uint8_t tmp = A - RM( DE );
	ZHC_SUB( tmp, A, 0 );
	SKIP_NZ;
}

/* 70 eb: 0111 0000 1110 1011 */
void Upd7801::NEAX_H()
{
	uint8_t tmp = A - RM( HL );
	ZHC_SUB( tmp, A, 0 );
	SKIP_NZ;
}

/* 70 ec: 0111 0000 1110 1100 */
void Upd7801::NEAX_Dp()
{
	uint8_t tmp = A - RM( DE );
	DE++;
	ZHC_SUB( tmp, A, 0 );
	SKIP_NZ;
}

/* 70 ed: 0111 0000 1110 1101 */
void Upd7801::NEAX_Hp()
{
	uint8_t tmp = A - RM( HL );
	HL++;
	ZHC_SUB( tmp, A, 0 );
	SKIP_NZ;
}

/* 70 ee: 0111 0000 1110 1110 */
void Upd7801::NEAX_Dm()
{
	uint8_t tmp = A - RM( DE );
	DE--;
	ZHC_SUB( tmp, A, 0 );
	SKIP_NZ;
}

/* 70 ef: 0111 0000 1110 1111 */
void Upd7801::NEAX_Hm()
{
	uint8_t tmp = A - RM( HL );
	HL--;
	ZHC_SUB( tmp, A, 0 );
	SKIP_NZ;
}

/* 70 f1: 0111 0000 1111 0001 */
void Upd7801::SBBX_B()
{
	uint8_t tmp = A - RM( BC ) - (PSW & CY);
	ZHC_SUB( tmp, A, (PSW & CY) );
	A = tmp;
}

/* 70 f2: 0111 0000 1111 0010 */
void Upd7801::SBBX_D()
{
	uint8_t tmp = A - RM( DE ) - (PSW & CY);
	ZHC_SUB( tmp, A, (PSW & CY) );
	A = tmp;
}

/* 70 f3: 0111 0000 1111 0011 */
void Upd7801::SBBX_H()
{
	uint8_t tmp = A - RM( HL ) - (PSW & CY);
	ZHC_SUB( tmp, A, (PSW & CY) );
	A = tmp;
}

/* 70 f4: 0111 0000 1111 0100 */
void Upd7801::SBBX_Dp()
{
	uint8_t tmp = A - RM( DE ) - (PSW & CY);
	DE++;
	ZHC_SUB( tmp, A, (PSW & CY) );
	A = tmp;
}

/* 70 f5: 0111 0000 1111 0101 */
void Upd7801::SBBX_Hp()
{
	uint8_t tmp = A - RM( HL ) - (PSW & CY);
	HL++;
	ZHC_SUB( tmp, A, (PSW & CY) );
	A = tmp;
}

/* 70 f6: 0111 0000 1111 0110 */
void Upd7801::SBBX_Dm()
{
	uint8_t tmp = A - RM( DE ) - (PSW & CY);
	DE--;
	ZHC_SUB( tmp, A, (PSW & CY) );
	A = tmp;
}

/* 70 f7: 0111 0000 1111 0111 */
void Upd7801::SBBX_Hm()
{
	uint8_t tmp = A - RM( HL ) - (PSW & CY);
	HL--;
	ZHC_SUB( tmp, A, (PSW & CY) );
	A = tmp;
}

/* 70 f9: 0111 0000 1111 1001 */
void Upd7801::EQAX_B()
{
	uint8_t tmp = A - RM( BC );
	ZHC_SUB( tmp, A, 0 );
	SKIP_Z;
}

/* 70 fa: 0111 0000 1111 1010 */
void Upd7801::EQAX_D()
{
	uint8_t tmp = A - RM( DE );
	ZHC_SUB( tmp, A, 0 );
	SKIP_Z;
}

/* 70 fb: 0111 0000 1111 1011 */
void Upd7801::EQAX_H()
{
	uint8_t tmp = A - RM( HL );
	ZHC_SUB( tmp, A, 0 );
	SKIP_Z;
}

/* 70 fc: 0111 0000 1111 1100 */
void Upd7801::EQAX_Dp()
{
	uint8_t tmp = A - RM( DE );
	DE++;
	ZHC_SUB( tmp, A, 0 );
	SKIP_Z;
}

/* 70 fd: 0111 0000 1111 1101 */
void Upd7801::EQAX_Hp()
{
	uint8_t tmp = A - RM( HL );
	HL++;
	ZHC_SUB( tmp, A, 0 );
	SKIP_Z;
}

/* 70 fe: 0111 0000 1111 1110 */
void Upd7801::EQAX_Dm()
{
	uint8_t tmp = A - RM( DE );
	DE--;
	ZHC_SUB( tmp, A, 0 );
	SKIP_Z;
}

/* 70 ff: 0111 0000 1111 1111 */
void Upd7801::EQAX_Hm()
{
	uint8_t tmp = A - RM( HL );
	HL--;
	ZHC_SUB( tmp, A, 0 );
	SKIP_Z;
}

/* prefix 74 */
/* 74 08: 0111 0100 0000 1000 xxxx xxxx */
void Upd7801::ANI_V_xx()
{
	uint8_t imm;
	RDOPARG( imm );
	V &= imm;
	SET_Z(V);
}

/* 74 09: 0111 0100 0000 1001 xxxx xxxx */
void Upd7801::ANI_A_xx()
{
	uint8_t imm;
	RDOPARG( imm );
	A &= imm;
	SET_Z(A);
}

/* 74 0a: 0111 0100 0000 1010 xxxx xxxx */
void Upd7801::ANI_B_xx()
{
	uint8_t imm;
	RDOPARG( imm );
	B &= imm;
	SET_Z(B);
}

/* 74 0b: 0111 0100 0000 1011 xxxx xxxx */
void Upd7801::ANI_C_xx()
{
	uint8_t imm;
	RDOPARG( imm );
	C &= imm;
	SET_Z(C);
}

/* 74 0c: 0111 0100 0000 1100 xxxx xxxx */
void Upd7801::ANI_D_xx()
{
	uint8_t imm;
	RDOPARG( imm );
	D &= imm;
	SET_Z(D);
}

/* 74 0d: 0111 0100 0000 1101 xxxx xxxx */
void Upd7801::ANI_E_xx()
{
	uint8_t imm;
	RDOPARG( imm );
	E &= imm;
	SET_Z(E);
}

/* 74 0e: 0111 0100 0000 1110 xxxx xxxx */
void Upd7801::ANI_H_xx()
{
	uint8_t imm;
	RDOPARG( imm );
	H &= imm;
	SET_Z(H);
}

/* 74 0f: 0111 0100 0000 1111 xxxx xxxx */
void Upd7801::ANI_L_xx()
{
	uint8_t imm;
	RDOPARG( imm );
	L &= imm;
	SET_Z(L);
}

/* 74 10: 0111 0100 0001 0000 xxxx xxxx */
void Upd7801::XRI_V_xx()
{
	uint8_t imm;
	RDOPARG( imm );
	V ^= imm;
	SET_Z(V);
}

/* 74 11: 0111 0100 0001 0001 xxxx xxxx */
void Upd7801::XRI_A_xx()
{
	uint8_t imm;
	RDOPARG( imm );
	A ^= imm;
	SET_Z(A);
}

/* 74 12: 0111 0100 0001 0010 xxxx xxxx */
void Upd7801::XRI_B_xx()
{
	uint8_t imm;
	RDOPARG( imm );
	B ^= imm;
	SET_Z(B);
}

/* 74 13: 0111 0100 0001 0011 xxxx xxxx */
void Upd7801::XRI_C_xx()
{
	uint8_t imm;
	RDOPARG( imm );
	C ^= imm;
	SET_Z(C);
}

/* 74 14: 0111 0100 0001 0100 xxxx xxxx */
void Upd7801::XRI_D_xx()
{
	uint8_t imm;
	RDOPARG( imm );
	D ^= imm;
	SET_Z(D);
}

/* 74 15: 0111 0100 0001 0101 xxxx xxxx */
void Upd7801::XRI_E_xx()
{
	uint8_t imm;
	RDOPARG( imm );
	E ^= imm;
	SET_Z(E);
}

/* 74 16: 0111 0100 0001 0110 xxxx xxxx */
void Upd7801::XRI_H_xx()
{
	uint8_t imm;
	RDOPARG( imm );
	H ^= imm;
	SET_Z(H);
}

/* 74 17: 0111 0100 0001 0111 xxxx xxxx */
void Upd7801::XRI_L_xx()
{
	uint8_t imm;
	RDOPARG( imm );
	L ^= imm;
	SET_Z(L);
}

/* 74 18: 0111 0100 0001 1000 xxxx xxxx */
void Upd7801::ORI_V_xx()
{
	uint8_t imm;
	RDOPARG( imm );
	V |= imm;
	SET_Z(V);
}

/* 74 19: 0111 0100 0001 1001 xxxx xxxx */
void Upd7801::ORI_A_xx()
{
	uint8_t imm;
	RDOPARG( imm );
	A |= imm;
	SET_Z(A);
}

/* 74 1a: 0111 0100 0001 1010 xxxx xxxx */
void Upd7801::ORI_B_xx()
{
	uint8_t imm;
	RDOPARG( imm );
	B |= imm;
	SET_Z(B);
}

/* 74 1b: 0111 0100 0001 1011 xxxx xxxx */
void Upd7801::ORI_C_xx()
{
	uint8_t imm;
	RDOPARG( imm );
	C |= imm;
	SET_Z(C);
}

/* 74 1c: 0111 0100 0001 1100 xxxx xxxx */
void Upd7801::ORI_D_xx()
{
	uint8_t imm;
	RDOPARG( imm );
	D |= imm;
	SET_Z(D);
}

/* 74 1d: 0111 0100 0001 1101 xxxx xxxx */
void Upd7801::ORI_E_xx()
{
	uint8_t imm;
	RDOPARG( imm );
	E |= imm;
	SET_Z(E);
}

/* 74 1e: 0111 0100 0001 1110 xxxx xxxx */
void Upd7801::ORI_H_xx()
{
	uint8_t imm;
	RDOPARG( imm );
	H |= imm;
	SET_Z(H);
}

/* 74 1f: 0111 0100 0001 1111 xxxx xxxx */
void Upd7801::ORI_L_xx()
{
	uint8_t imm;
	RDOPARG( imm );
	L |= imm;
	SET_Z(L);
}

/* 74 20: 0111 0100 0010 0000 xxxx xxxx */
void Upd7801::ADINC_V_xx()
{
	uint8_t tmp, imm;

	RDOPARG( imm );
	tmp = V + imm;

	ZHC_ADD( tmp, V, 0 );
	V = tmp;
	SKIP_NC;
}

/* 74 21: 0111 0100 0010 0001 xxxx xxxx */
void Upd7801::ADINC_A_xx()
{
	uint8_t tmp, imm;

	RDOPARG( imm );
	tmp = A + imm;

	ZHC_ADD( tmp, A, 0 );
	A = tmp;
	SKIP_NC;
}

/* 74 22: 0111 0100 0010 0010 xxxx xxxx */
void Upd7801::ADINC_B_xx()
{
	uint8_t tmp, imm;

	RDOPARG( imm );
	tmp = B + imm;

	ZHC_ADD( tmp, B, 0 );
	B = tmp;
	SKIP_NC;
}

/* 74 23: 0111 0100 0010 0011 xxxx xxxx */
void Upd7801::ADINC_C_xx()
{
	uint8_t tmp, imm;

	RDOPARG( imm );
	tmp = C + imm;

	ZHC_ADD( tmp, C, 0 );
	C = tmp;
	SKIP_NC;
}

/* 74 24: 0111 0100 0010 0100 xxxx xxxx */
void Upd7801::ADINC_D_xx()
{
	uint8_t tmp, imm;

	RDOPARG( imm );
	tmp = D + imm;

	ZHC_ADD( tmp, D, 0 );
	D = tmp;
	SKIP_NC;
}

/* 74 25: 0111 0100 0010 0101 xxxx xxxx */
void Upd7801::ADINC_E_xx()
{
	uint8_t tmp, imm;

	RDOPARG( imm );
	tmp = E + imm;

	ZHC_ADD( tmp, E, 0 );
	E = tmp;
	SKIP_NC;
}

/* 74 26: 0111 0100 0010 0110 xxxx xxxx */
void Upd7801::ADINC_H_xx()
{
	uint8_t tmp, imm;

	RDOPARG( imm );
	tmp = H + imm;

	ZHC_ADD( tmp, H, 0 );
	H = tmp;
	SKIP_NC;
}

/* 74 27: 0111 0100 0010 0111 xxxx xxxx */
void Upd7801::ADINC_L_xx()
{
	uint8_t tmp, imm;

	RDOPARG( imm );
	tmp = L + imm;

	ZHC_ADD( tmp, L, 0 );
	L = tmp;
	SKIP_NC;
}

/* 74 28: 0111 0100 0010 1000 xxxx xxxx */
void Upd7801::GTI_V_xx()
{
	uint8_t imm;
	uint16_t tmp;

	RDOPARG( imm );
	tmp = V - imm - 1;
	ZHC_SUB( tmp, V, 0 );

	SKIP_NC;
}

/* 74 29: 0111 0100 0010 1001 xxxx xxxx */
void Upd7801::GTI_A_xx()
{
	uint8_t imm;
	uint16_t tmp;

	RDOPARG( imm );
	tmp = A - imm - 1;
	ZHC_SUB( tmp, A, 0 );

	SKIP_NC;
}

/* 74 2a: 0111 0100 0010 1010 xxxx xxxx */
void Upd7801::GTI_B_xx()
{
	uint8_t imm;
	uint16_t tmp;

	RDOPARG( imm );
	tmp = B - imm - 1;
	ZHC_SUB( tmp, B, 0 );

	SKIP_NC;
}

/* 74 2b: 0111 0100 0010 1011 xxxx xxxx */
void Upd7801::GTI_C_xx()
{
	uint8_t imm;
	uint16_t tmp;

	RDOPARG( imm );
	tmp = C - imm - 1;
	ZHC_SUB( tmp, C, 0 );

	SKIP_NC;
}

/* 74 2c: 0111 0100 0010 1100 xxxx xxxx */
void Upd7801::GTI_D_xx()
{
	uint8_t imm;
	uint16_t tmp;

	RDOPARG( imm );
	tmp = D - imm - 1;
	ZHC_SUB( tmp, D, 0 );

	SKIP_NC;
}

/* 74 2d: 0111 0100 0010 1101 xxxx xxxx */
void Upd7801::GTI_E_xx()
{
	uint8_t imm;
	uint16_t tmp;

	RDOPARG( imm );
	tmp = E - imm - 1;
	ZHC_SUB( tmp, E, 0 );

	SKIP_NC;
}

/* 74 2e: 0111 0100 0010 1110 xxxx xxxx */
void Upd7801::GTI_H_xx()
{
	uint8_t imm;
	uint16_t tmp;

	RDOPARG( imm );
	tmp = H - imm - 1;
	ZHC_SUB( tmp, H, 0 );

	SKIP_NC;
}

/* 74 2f: 0111 0100 0010 1111 xxxx xxxx */
void Upd7801::GTI_L_xx()
{
	uint8_t imm;
	uint16_t tmp;

	RDOPARG( imm );
	tmp = L - imm - 1;
	ZHC_SUB( tmp, L, 0 );

	SKIP_NC;
}

/* 74 30: 0111 0100 0011 0000 xxxx xxxx */
void Upd7801::SUINB_V_xx()
{
	uint8_t tmp, imm;

	RDOPARG( imm );
	tmp = V - imm;
	ZHC_SUB( tmp, V, 0 );
	V = tmp;
	SKIP_NC;
}

/* 74 31: 0111 0100 0011 0001 xxxx xxxx */
void Upd7801::SUINB_A_xx()
{
	uint8_t tmp, imm;

	RDOPARG( imm );
	tmp = A - imm;
	ZHC_SUB( tmp, A, 0 );
	A = tmp;
	SKIP_NC;
}

/* 74 32: 0111 0100 0011 0010 xxxx xxxx */
void Upd7801::SUINB_B_xx()
{
	uint8_t tmp, imm;

	RDOPARG( imm );
	tmp = B - imm;
	ZHC_SUB( tmp, B, 0 );
	B = tmp;
	SKIP_NC;
}

/* 74 33: 0111 0100 0011 0011 xxxx xxxx */
void Upd7801::SUINB_C_xx()
{
	uint8_t tmp, imm;

	RDOPARG( imm );
	tmp = C - imm;
	ZHC_SUB( tmp, C, 0 );
	C = tmp;
	SKIP_NC;
}

/* 74 34: 0111 0100 0011 0100 xxxx xxxx */
void Upd7801::SUINB_D_xx()
{
	uint8_t tmp, imm;

	RDOPARG( imm );
	tmp = D - imm;
	ZHC_SUB( tmp, D, 0 );
	D = tmp;
	SKIP_NC;
}

/* 74 35: 0111 0100 0011 0101 xxxx xxxx */
void Upd7801::SUINB_E_xx()
{
	uint8_t tmp, imm;

	RDOPARG( imm );
	tmp = E - imm;
	ZHC_SUB( tmp, E, 0 );
	E = tmp;
	SKIP_NC;
}

/* 74 36: 0111 0100 0011 0110 xxxx xxxx */
void Upd7801::SUINB_H_xx()
{
	uint8_t tmp, imm;

	RDOPARG( imm );
	tmp = H - imm;
	ZHC_SUB( tmp, H, 0 );
	H = tmp;
	SKIP_NC;
}

/* 74 37: 0111 0100 0011 0111 xxxx xxxx */
void Upd7801::SUINB_L_xx()
{
	uint8_t tmp, imm;

	RDOPARG( imm );
	tmp = L - imm;
	ZHC_SUB( tmp, L, 0 );
	L = tmp;
	SKIP_NC;
}

/* 74 38: 0111 0100 0011 1000 xxxx xxxx */
void Upd7801::LTI_V_xx()
{
	uint8_t tmp, imm;

	RDOPARG( imm );
	tmp = V - imm;
	ZHC_SUB( tmp, V, 0 );
	SKIP_CY;
}

/* 74 39: 0111 0100 0011 1001 xxxx xxxx */
void Upd7801::LTI_A_xx()
{
	uint8_t tmp, imm;

	RDOPARG( imm );
	tmp = A - imm;
	ZHC_SUB( tmp, A, 0 );
	SKIP_CY;
}

/* 74 3a: 0111 0100 0011 1010 xxxx xxxx */
void Upd7801::LTI_B_xx()
{
	uint8_t tmp, imm;

	RDOPARG( imm );
	tmp = B - imm;
	ZHC_SUB( tmp, B, 0 );
	SKIP_CY;
}

/* 74 3b: 0111 0100 0011 1011 xxxx xxxx */
void Upd7801::LTI_C_xx()
{
	uint8_t tmp, imm;

	RDOPARG( imm );
	tmp = C - imm;
	ZHC_SUB( tmp, C, 0 );
	SKIP_CY;
}

/* 74 3c: 0111 0100 0011 1100 xxxx xxxx */
void Upd7801::LTI_D_xx()
{
	uint8_t tmp, imm;

	RDOPARG( imm );
	tmp = D - imm;
	ZHC_SUB( tmp, D, 0 );
	SKIP_CY;
}

/* 74 3d: 0111 0100 0011 1101 xxxx xxxx */
void Upd7801::LTI_E_xx()
{
	uint8_t tmp, imm;

	RDOPARG( imm );
	tmp = E - imm;
	ZHC_SUB( tmp, E, 0 );
	SKIP_CY;
}

/* 74 3e: 0111 0100 0011 1110 xxxx xxxx */
void Upd7801::LTI_H_xx()
{
	uint8_t tmp, imm;

	RDOPARG( imm );
	tmp = H - imm;
	ZHC_SUB( tmp, H, 0 );
	SKIP_CY;
}

/* 74 3f: 0111 0100 0011 1111 xxxx xxxx */
void Upd7801::LTI_L_xx()
{
	uint8_t tmp, imm;

	RDOPARG( imm );
	tmp = L - imm;
	ZHC_SUB( tmp, L, 0 );
	SKIP_CY;
}

/* 74 40: 0111 0100 0100 0000 xxxx xxxx */
void Upd7801::ADI_V_xx()
{
	uint8_t tmp, imm;

	RDOPARG( imm );
	tmp = V + imm;

	ZHC_ADD( tmp, V, 0 );
	V = tmp;
}

/* 74 41: 0111 0100 0100 0001 xxxx xxxx */
void Upd7801::ADI_A_xx()
{
	uint8_t tmp, imm;

	RDOPARG( imm );
	tmp = A + imm;

	ZHC_ADD( tmp, A, 0 );
	A = tmp;
}

/* 74 42: 0111 0100 0100 0010 xxxx xxxx */
void Upd7801::ADI_B_xx()
{
	uint8_t tmp, imm;

	RDOPARG( imm );
	tmp = B + imm;

	ZHC_ADD( tmp, B, 0 );
	B = tmp;
}

/* 74 43: 0111 0100 0100 0011 xxxx xxxx */
void Upd7801::ADI_C_xx()
{
	uint8_t tmp, imm;

	RDOPARG( imm );
	tmp = C + imm;

	ZHC_ADD( tmp, C, 0 );
	C = tmp;
}

/* 74 44: 0111 0100 0100 0100 xxxx xxxx */
void Upd7801::ADI_D_xx()
{
	uint8_t tmp, imm;

	RDOPARG( imm );
	tmp = D + imm;

	ZHC_ADD( tmp, D, 0 );
	D = tmp;
}

/* 74 45: 0111 0100 0100 0101 xxxx xxxx */
void Upd7801::ADI_E_xx()
{
	uint8_t tmp, imm;

	RDOPARG( imm );
	tmp = E + imm;

	ZHC_ADD( tmp, E, 0 );
	E = tmp;
}

/* 74 46: 0111 0100 0100 0110 xxxx xxxx */
void Upd7801::ADI_H_xx()
{
	uint8_t tmp, imm;

	RDOPARG( imm );
	tmp = H + imm;

	ZHC_ADD( tmp, H, 0 );
	H = tmp;
}

/* 74 47: 0111 0100 0100 0111 xxxx xxxx */
void Upd7801::ADI_L_xx()
{
	uint8_t tmp, imm;

	RDOPARG( imm );
	tmp = L + imm;

	ZHC_ADD( tmp, L, 0 );
	L = tmp;
}

/* 74 48: 0111 0100 0100 1000 xxxx xxxx */
void Upd7801::ONI_V_xx()
{
	uint8_t imm;

	RDOPARG( imm );
	SET_Z( V & imm );
	SKIP_NZ;
}

/* 74 49: 0111 0100 0100 1001 xxxx xxxx */
void Upd7801::ONI_A_xx()
{
	uint8_t imm;

	RDOPARG( imm );
	SET_Z( A & imm );
	SKIP_NZ;
}

/* 74 4a: 0111 0100 0100 1010 xxxx xxxx */
void Upd7801::ONI_B_xx()
{
	uint8_t imm;

	RDOPARG( imm );
	SET_Z( B & imm );
	SKIP_NZ;
}

/* 74 4b: 0111 0100 0100 1011 xxxx xxxx */
void Upd7801::ONI_C_xx()
{
	uint8_t imm;

	RDOPARG( imm );
	SET_Z( C & imm );
	SKIP_NZ;
}

/* 74 4c: 0111 0100 0100 1100 xxxx xxxx */
void Upd7801::ONI_D_xx()
{
	uint8_t imm;

	RDOPARG( imm );
	SET_Z( D & imm );
	SKIP_NZ;
}

/* 74 4d: 0111 0100 0100 1101 xxxx xxxx */
void Upd7801::ONI_E_xx()
{
	uint8_t imm;

	RDOPARG( imm );
	SET_Z( E & imm );
	SKIP_NZ;
}

/* 74 4e: 0111 0100 0100 1110 xxxx xxxx */
void Upd7801::ONI_H_xx()
{
	uint8_t imm;

	RDOPARG( imm );
	SET_Z( H & imm );
	SKIP_NZ;
}

/* 74 4f: 0111 0100 0100 1111 xxxx xxxx */
void Upd7801::ONI_L_xx()
{
	uint8_t imm;

	RDOPARG( imm );
	SET_Z( L & imm );
	SKIP_NZ;
}

/* 74 50: 0111 0100 0101 0000 xxxx xxxx */
void Upd7801::ACI_V_xx()
{
	uint8_t tmp, imm;

	RDOPARG( imm );
	tmp = V + imm + (PSW & CY);
	ZHC_ADD( tmp, V, (PSW & CY) );
	V = tmp;
}

/* 74 51: 0111 0100 0101 0001 xxxx xxxx */
void Upd7801::ACI_A_xx()
{
	uint8_t tmp, imm;

	RDOPARG( imm );
	tmp = A + imm + (PSW & CY);
	ZHC_ADD( tmp, A, (PSW & CY) );
	A = tmp;
}

/* 74 52: 0111 0100 0101 0010 xxxx xxxx */
void Upd7801::ACI_B_xx()
{
	uint8_t tmp, imm;

	RDOPARG( imm );
	tmp = B + imm + (PSW & CY);
	ZHC_ADD( tmp, B, (PSW & CY) );
	B = tmp;
}

/* 74 53: 0111 0100 0101 0011 xxxx xxxx */
void Upd7801::ACI_C_xx()
{
	uint8_t tmp, imm;

	RDOPARG( imm );
	tmp = C + imm + (PSW & CY);
	ZHC_ADD( tmp, C, (PSW & CY) );
	C = tmp;
}

/* 74 54: 0111 0100 0101 0100 xxxx xxxx */
void Upd7801::ACI_D_xx()
{
	uint8_t tmp, imm;

	RDOPARG( imm );
	tmp = D + imm + (PSW & CY);
	ZHC_ADD( tmp, D, (PSW & CY) );
	D = tmp;
}

/* 74 55: 0111 0100 0101 0101 xxxx xxxx */
void Upd7801::ACI_E_xx()
{
	uint8_t tmp, imm;

	RDOPARG( imm );
	tmp = E + imm + (PSW & CY);
	ZHC_ADD( tmp, E, (PSW & CY) );
	E = tmp;
}

/* 74 56: 0111 0100 0101 0110 xxxx xxxx */
void Upd7801::ACI_H_xx()
{
	uint8_t tmp, imm;

	RDOPARG( imm );
	tmp = H + imm + (PSW & CY);
	ZHC_ADD( tmp, H, (PSW & CY) );
	H = tmp;
}

/* 74 57: 0111 0100 0101 0111 xxxx xxxx */
void Upd7801::ACI_L_xx()
{
	uint8_t tmp, imm;

	RDOPARG( imm );
	tmp = L + imm + (PSW & CY);
	ZHC_ADD( tmp, L, (PSW & CY) );
	L = tmp;
}

/* 74 58: 0111 0100 0101 1000 xxxx xxxx */
void Upd7801::OFFI_V_xx()
{
	uint8_t imm;

	RDOPARG( imm );
	SET_Z( V & imm );
	SKIP_Z;
}

/* 74 59: 0111 0100 0101 1001 xxxx xxxx */
void Upd7801::OFFI_A_xx()
{
	uint8_t imm;

	RDOPARG( imm );
	SET_Z( A & imm );
	SKIP_Z;
}

/* 74 5a: 0111 0100 0101 1010 xxxx xxxx */
void Upd7801::OFFI_B_xx()
{
	uint8_t imm;

	RDOPARG( imm );
	SET_Z( B & imm );
	SKIP_Z;
}

/* 74 5b: 0111 0100 0101 1011 xxxx xxxx */
void Upd7801::OFFI_C_xx()
{
	uint8_t imm;

	RDOPARG( imm );
	SET_Z( C & imm );
	SKIP_Z;
}

/* 74 5c: 0111 0100 0101 1100 xxxx xxxx */
void Upd7801::OFFI_D_xx()
{
	uint8_t imm;

	RDOPARG( imm );
	SET_Z( D & imm );
	SKIP_Z;
}

/* 74 5d: 0111 0100 0101 1101 xxxx xxxx */
void Upd7801::OFFI_E_xx()
{
	uint8_t imm;

	RDOPARG( imm );
	SET_Z( E & imm );
	SKIP_Z;
}

/* 74 5e: 0111 0100 0101 1110 xxxx xxxx */
void Upd7801::OFFI_H_xx()
{
	uint8_t imm;

	RDOPARG( imm );
	SET_Z( H & imm );
	SKIP_Z;
}

/* 74 5f: 0111 0100 0101 1111 xxxx xxxx */
void Upd7801::OFFI_L_xx()
{
	uint8_t imm;

	RDOPARG( imm );
	SET_Z( L & imm );
	SKIP_Z;
}

/* 74 60: 0111 0100 0110 0000 xxxx xxxx */
void Upd7801::SUI_V_xx()
{
	uint8_t tmp, imm;

	RDOPARG( imm );
	tmp = V - imm;
	ZHC_SUB( tmp, V, 0 );
	V = tmp;
}

/* 74 61: 0111 0100 0110 0001 xxxx xxxx */
void Upd7801::SUI_A_xx()
{
	uint8_t tmp, imm;

	RDOPARG( imm );
	tmp = A - imm;
	ZHC_SUB( tmp, A, 0 );
	A = tmp;
}

/* 74 62: 0111 0100 0110 0010 xxxx xxxx */
void Upd7801::SUI_B_xx()
{
	uint8_t tmp, imm;

	RDOPARG( imm );
	tmp = B - imm;
	ZHC_SUB( tmp, B, 0 );
	B = tmp;
}

/* 74 63: 0111 0100 0110 0011 xxxx xxxx */
void Upd7801::SUI_C_xx()
{
	uint8_t tmp, imm;

	RDOPARG( imm );
	tmp = C - imm;
	ZHC_SUB( tmp, C, 0 );
	C = tmp;
}

/* 74 64: 0111 0100 0110 0100 xxxx xxxx */
void Upd7801::SUI_D_xx()
{
	uint8_t tmp, imm;

	RDOPARG( imm );
	tmp = D - imm;
	ZHC_SUB( tmp, D, 0 );
	D = tmp;
}

/* 74 65: 0111 0100 0110 0101 xxxx xxxx */
void Upd7801::SUI_E_xx()
{
	uint8_t tmp, imm;

	RDOPARG( imm );
	tmp = E - imm;
	ZHC_SUB( tmp, E, 0 );
	E = tmp;
}

/* 74 66: 0111 0100 0110 0110 xxxx xxxx */
void Upd7801::SUI_H_xx()
{
	uint8_t tmp, imm;

	RDOPARG( imm );
	tmp = H - imm;
	ZHC_SUB( tmp, H, 0 );
	H = tmp;
}

/* 74 67: 0111 0100 0110 0111 xxxx xxxx */
void Upd7801::SUI_L_xx()
{
	uint8_t tmp, imm;

	RDOPARG( imm );
	tmp = L - imm;
	ZHC_SUB( tmp, L, 0 );
	L = tmp;
}

/* 74 68: 0111 0100 0110 1000 xxxx xxxx */
void Upd7801::NEI_V_xx()
{
	uint8_t tmp, imm;

	RDOPARG( imm );
	tmp = V - imm;
	ZHC_SUB( tmp, V, 0 );
	SKIP_NZ;
}

/* 74 69: 0111 0100 0110 1001 xxxx xxxx */
void Upd7801::NEI_A_xx()
{
	uint8_t tmp, imm;

	RDOPARG( imm );
	tmp = A - imm;
	ZHC_SUB( tmp, A, 0 );
	SKIP_NZ;
}

/* 74 6a: 0111 0100 0110 1010 xxxx xxxx */
void Upd7801::NEI_B_xx()
{
	uint8_t tmp, imm;

	RDOPARG( imm );
	tmp = B - imm;
	ZHC_SUB( tmp, B, 0 );
	SKIP_NZ;
}

/* 74 6b: 0111 0100 0110 1011 xxxx xxxx */
void Upd7801::NEI_C_xx()
{
	uint8_t tmp, imm;

	RDOPARG( imm );
	tmp = C - imm;
	ZHC_SUB( tmp, C, 0 );
	SKIP_NZ;
}

/* 74 6c: 0111 0100 0110 1100 xxxx xxxx */
void Upd7801::NEI_D_xx()
{
	uint8_t tmp, imm;

	RDOPARG( imm );
	tmp = D - imm;
	ZHC_SUB( tmp, D, 0 );
	SKIP_NZ;
}

/* 74 6d: 0111 0100 0110 1101 xxxx xxxx */
void Upd7801::NEI_E_xx()
{
	uint8_t tmp, imm;

	RDOPARG( imm );
	tmp = E - imm;
	ZHC_SUB( tmp, E, 0 );
	SKIP_NZ;
}

/* 74 6e: 0111 0100 0110 1110 xxxx xxxx */
void Upd7801::NEI_H_xx()
{
	uint8_t tmp, imm;

	RDOPARG( imm );
	tmp = H - imm;
	ZHC_SUB( tmp, H, 0 );
	SKIP_NZ;
}

/* 74 6f: 0111 0100 0110 1111 xxxx xxxx */
void Upd7801::NEI_L_xx()
{
	uint8_t tmp, imm;

	RDOPARG( imm );
	tmp = L - imm;
	ZHC_SUB( tmp, L, 0 );
	SKIP_NZ;
}

/* 74 70: 0111 0100 0111 0000 xxxx xxxx */
void Upd7801::SBI_V_xx()
{
	uint8_t tmp, imm;

	RDOPARG( imm );
	tmp = V - imm - (PSW & CY);
	ZHC_SUB( tmp, V, (PSW & CY) );
	V = tmp;
}

/* 74 71: 0111 0100 0111 0001 xxxx xxxx */
void Upd7801::SBI_A_xx()
{
	uint8_t tmp, imm;

	RDOPARG( imm );
	tmp = A - imm - (PSW & CY);
	ZHC_SUB( tmp, A, (PSW & CY) );
	A = tmp;
}

/* 74 72: 0111 0100 0111 0010 xxxx xxxx */
void Upd7801::SBI_B_xx()
{
	uint8_t tmp, imm;

	RDOPARG( imm );
	tmp = B - imm - (PSW & CY);
	ZHC_SUB( tmp, B, (PSW & CY) );
	B = tmp;
}

/* 74 73: 0111 0100 0111 0011 xxxx xxxx */
void Upd7801::SBI_C_xx()
{
	uint8_t tmp, imm;

	RDOPARG( imm );
	tmp = C - imm - (PSW & CY);
	ZHC_SUB( tmp, C, (PSW & CY) );
	C = tmp;
}

/* 74 74: 0111 0100 0111 0100 xxxx xxxx */
void Upd7801::SBI_D_xx()
{
	uint8_t tmp, imm;

	RDOPARG( imm );
	tmp = D - imm - (PSW & CY);
	ZHC_SUB( tmp, D, (PSW & CY) );
	D = tmp;
}

/* 74 75: 0111 0100 0111 0101 xxxx xxxx */
void Upd7801::SBI_E_xx()
{
	uint8_t tmp, imm;

	RDOPARG( imm );
	tmp = E - imm - (PSW & CY);
	ZHC_SUB( tmp, E, (PSW & CY) );
	E = tmp;
}

/* 74 76: 0111 0100 0111 0110 xxxx xxxx */
void Upd7801::SBI_H_xx()
{
	uint8_t tmp, imm;

	RDOPARG( imm );
	tmp = H - imm - (PSW & CY);
	ZHC_SUB( tmp, H, (PSW & CY) );
	H = tmp;
}

/* 74 77: 0111 0100 0111 0111 xxxx xxxx */
void Upd7801::SBI_L_xx()
{
	uint8_t tmp, imm;

	RDOPARG( imm );
	tmp = L - imm - (PSW & CY);
	ZHC_SUB( tmp, L, (PSW & CY) );
	L = tmp;
}

/* 74 78: 0111 0100 0111 1000 xxxx xxxx */
void Upd7801::EQI_V_xx()
{
	uint8_t tmp, imm;

	RDOPARG( imm );
	tmp = V - imm;
	ZHC_SUB( tmp, V, 0 );
	SKIP_Z;
}

/* 74 79: 0111 0100 0111 1001 xxxx xxxx */
void Upd7801::EQI_A_xx()
{
	uint8_t tmp, imm;

	RDOPARG( imm );
	tmp = A - imm;
	ZHC_SUB( tmp, A, 0 );
	SKIP_Z;
}

/* 74 7a: 0111 0100 0111 1010 xxxx xxxx */
void Upd7801::EQI_B_xx()
{
	uint8_t tmp, imm;

	RDOPARG( imm );
	tmp = B - imm;
	ZHC_SUB( tmp, B, 0 );
	SKIP_Z;
}

/* 74 7b: 0111 0100 0111 1011 xxxx xxxx */
void Upd7801::EQI_C_xx()
{
	uint8_t tmp, imm;

	RDOPARG( imm );
	tmp = C - imm;
	ZHC_SUB( tmp, C, 0 );
	SKIP_Z;
}

/* 74 7c: 0111 0100 0111 1100 xxxx xxxx */
void Upd7801::EQI_D_xx()
{
	uint8_t tmp, imm;

	RDOPARG( imm );
	tmp = D - imm;
	ZHC_SUB( tmp, D, 0 );
	SKIP_Z;
}

/* 74 7d: 0111 0100 0111 1101 xxxx xxxx */
void Upd7801::EQI_E_xx()
{
	uint8_t tmp, imm;

	RDOPARG( imm );
	tmp = E - imm;
	ZHC_SUB( tmp, E, 0 );
	SKIP_Z;
}

/* 74 7e: 0111 0100 0111 1110 xxxx xxxx */
void Upd7801::EQI_H_xx()
{
	uint8_t tmp, imm;

	RDOPARG( imm );
	tmp = H - imm;
	ZHC_SUB( tmp, H, 0 );
	SKIP_Z;
}

/* 74 7f: 0111 0100 0111 1111 xxxx xxxx */
void Upd7801::EQI_L_xx()
{
	uint8_t tmp, imm;

	RDOPARG( imm );
	tmp = L - imm;
	ZHC_SUB( tmp, L, 0 );
	SKIP_Z;
}

/* 74 88: 0111 0100 1000 1000 oooo oooo */
void Upd7801::ANAW_wa()
{
	PAIR ea = m_va;
	RDOPARG( ea.b.l );

	A &= RM( ea.d );
	SET_Z(A);
}

/* 74 90: 0111 0100 1001 0000 oooo oooo */
void Upd7801::XRAW_wa()
{
	PAIR ea = m_va;
	RDOPARG( ea.b.l );

	A ^= RM( ea.d );
	SET_Z(A);
}

/* 74 98: 0111 0100 1001 1000 oooo oooo */
void Upd7801::ORAW_wa()
{
	PAIR ea = m_va;
	RDOPARG( ea.b.l );

	A |= RM( ea.d );
	SET_Z(A);
}

/* 74 a0: 0111 0100 1010 0000 oooo oooo */
void Upd7801::ADDNCW_wa()
{
	PAIR ea = m_va;
	uint8_t tmp;

	RDOPARG( ea.b.l );

	tmp = A + RM( ea.d );
	ZHC_ADD( tmp, A, 0 );
	A = tmp;
	SKIP_NC;
}

/* 74 a8: 0111 0100 1010 1000 oooo oooo */
void Upd7801::GTAW_wa()
{
	PAIR ea = m_va;
	uint16_t tmp;

	RDOPARG( ea.b.l );
	tmp = A - RM( ea.d ) - 1;
	ZHC_SUB( tmp, A, 0 );
	SKIP_NC;
}

/* 74 b0: 0111 0100 1011 0000 oooo oooo */
void Upd7801::SUBNBW_wa()
{
	PAIR ea = m_va;
	uint8_t tmp;

	RDOPARG( ea.b.l );
	tmp = A - RM( ea.d );
	ZHC_SUB( tmp, A, 0 );
	A = tmp;
	SKIP_NC;
}

/* 74 b8: 0111 0100 1011 1000 oooo oooo */
void Upd7801::LTAW_wa()
{
	PAIR ea = m_va;
	uint8_t tmp;

	RDOPARG( ea.b.l );
	tmp = A - RM( ea.d );
	ZHC_SUB( tmp, A, 0 );
	SKIP_CY;
}

/* 74 c0: 0111 0100 1100 0000 oooo oooo */
void Upd7801::ADDW_wa()
{
	PAIR ea = m_va;
	uint8_t tmp;
	RDOPARG( ea.b.l );
	tmp = A + RM( ea.d );
	ZHC_ADD( tmp, A, 0 );
	A = tmp;
}

/* 74 c8: 0111 0100 1100 1000 oooo oooo */
void Upd7801::ONAW_wa()
{
	PAIR ea = m_va;
	RDOPARG( ea.b.l );

	if (A & RM( ea.d ))
		PSW = (PSW & ~Z) | SK;
	else
		PSW |= Z;
}

/* 74 d0: 0111 0100 1101 0000 oooo oooo */
void Upd7801::ADCW_wa()
{
	PAIR ea = m_va;
	uint8_t tmp;

	RDOPARG( ea.b.l );
	tmp = A + RM( ea.d ) + (PSW & CY);
	ZHC_ADD( tmp, A, (PSW & CY) );
	A = tmp;
}

/* 74 d8: 0111 0100 1101 1000 oooo oooo */
void Upd7801::OFFAW_wa()
{
	PAIR ea = m_va;
	RDOPARG( ea.b.l );

	if ( A & RM( ea.d ) )
		PSW &= ~Z;
	else
		PSW = PSW | Z | SK;
}

/* 74 e0: 0111 0100 1110 0000 oooo oooo */
void Upd7801::SUBW_wa()
{
	PAIR ea = m_va;
	uint8_t tmp;

	RDOPARG( ea.b.l );
	tmp = A - RM( ea.d );
	ZHC_SUB( tmp, A, 0 );
	A = tmp;
}

/* 74 e8: 0111 0100 1110 1000 oooo oooo */
void Upd7801::NEAW_wa()
{
	PAIR ea = m_va;
	uint8_t tmp;

	RDOPARG( ea.b.l );
	tmp = A - RM( ea.d );
	ZHC_SUB( tmp, A, 0 );
	SKIP_NZ;
}

/* 74 f0: 0111 0100 1111 0000 oooo oooo */
void Upd7801::SBBW_wa()
{
	PAIR ea = m_va;
	uint8_t tmp;

	RDOPARG( ea.b.l );
	tmp = A - RM( ea.d ) - (PSW & CY);
	ZHC_SUB( tmp, A, (PSW & CY) );
	A = tmp;
}

/* 74 f8: 0111 0100 1111 1000 oooo oooo */
void Upd7801::EQAW_wa()
{
	PAIR ea = m_va;
	uint8_t tmp;

	RDOPARG( ea.b.l );
	tmp = A - RM( ea.d );
	ZHC_SUB( tmp, A, 0 );
	SKIP_Z;
}

/* 00: 0000 0000 */
void Upd7801::NOP()
{
}

/* 01: 0000 0001 oooo oooo */
void Upd7801::LDAW_wa()
{
	PAIR ea = m_va;

	RDOPARG( ea.b.l );

	A = RM( ea.d );
}

/* 02: 0000 0010 */
void Upd7801::INX_SP()
{
	SP++;
}

/* 03: 0000 0011 */
void Upd7801::DCX_SP()
{
	SP--;
}

/* 04: 0000 0100 llll llll hhhh hhhh */
void Upd7801::LXI_S_w()
{
	RDOPARG( SPL );
	RDOPARG( SPH );
}

/* 05: 0000 0101 oooo oooo xxxx xxxx */
void Upd7801::ANIW_wa_xx()
{
	PAIR ea = m_va;
	uint8_t m, imm;

	RDOPARG( ea.b.l );
	RDOPARG( imm );
	m = RM( ea.d );
	m &= imm;
	WM( ea.d, m );
	SET_Z(m);
}

/* 0a: 0000 1010 */
void Upd7801::MOV_A_B()
{
	A = B;
}

/* 0b: 0000 1011 */
void Upd7801::MOV_A_C()
{
	A = C;
}

/* 0c: 0000 1100 */
void Upd7801::MOV_A_D()
{
	A = D;
}

/* 0d: 0000 1101 */
void Upd7801::MOV_A_E()
{
	A = E;
}

/* 0e: 0000 1110 */
void Upd7801::MOV_A_H()
{
	A = H;
}

/* 0f: 0000 1111 */
void Upd7801::MOV_A_L()
{
	A = L;
}

/* 10: 0001 0000 */
void Upd7801::EXA()
{
	uint16_t tmp;
	tmp = EA; EA = EA2; EA2 = tmp;
	tmp = VA; VA = VA2; VA2 = tmp;
}

/* 11: 0001 0001 */
void Upd7801::EXX()
{
	uint16_t tmp;
	tmp = BC; BC = BC2; BC2 = tmp;
	tmp = DE; DE = DE2; DE2 = tmp;
	tmp = HL; HL = HL2; HL2 = tmp;
}

/* 12: 0001 0010 */
void Upd7801::INX_BC()
{
	BC++;
}

/* 13: 0001 0011 */
void Upd7801::DCX_BC()
{
	BC--;
}

/* 14: 0001 0100 llll llll hhhh hhhh */
void Upd7801::LXI_B_w()
{
	RDOPARG( C );
	RDOPARG( B );
}

/* 15: 0001 0101 oooo oooo xxxx xxxx */
void Upd7801::ORIW_wa_xx()
{
	PAIR ea = m_va;
	uint8_t m, imm;

	RDOPARG( ea.b.l );
	RDOPARG( imm );
	m = RM( ea.d );
	m |= imm;
	WM( ea.d, m );
	SET_Z(m);
}

/* 1a: 0001 1010 */
void Upd7801::MOV_B_A()
{
	B = A;
}

/* 1b: 0001 1011 */
void Upd7801::MOV_C_A()
{
	C = A;
}

/* 1c: 0001 1100 */
void Upd7801::MOV_D_A()
{
	D = A;
}

/* 1d: 0001 1101 */
void Upd7801::MOV_E_A()
{
	E = A;
}

/* 1e: 0001 1110 */
void Upd7801::MOV_H_A()
{
	H = A;
}

/* 1f: 0001 1111 */
void Upd7801::MOV_L_A()
{
	L = A;
}

/* 20: 0010 0000 oooo oooo */
void Upd7801::INRW_wa()
{
	PAIR ea = m_va;
	uint8_t tmp, m;
	uint8_t old_cy = PSW & CY;

	RDOPARG( ea.b.l );
	m = RM( ea.d );
	tmp = m + 1;
	ZHC_ADD( tmp, m, 0 );
	WM( ea.d, tmp );
	SKIP_CY;
	PSW = ( PSW & ~CY ) | old_cy;
}

/* 21: 0010 0001 */
void Upd7801::JB()
{
	PC = BC;
}

/* 22: 0010 0010 */
void Upd7801::INX_DE()
{
	DE++;
}

/* 23: 0010 0011 */
void Upd7801::DCX_DE()
{
	DE--;
}

/* 24: 0010 0100 llll llll hhhh hhhh */
void Upd7801::LXI_D_w()
{
	RDOPARG( E );
	RDOPARG( D );
}

/* 25: 0010 0101 oooo oooo xxxx xxxx */
void Upd7801::GTIW_wa_xx()
{
	PAIR ea = m_va;
	uint8_t m, imm;
	uint16_t tmp;

	RDOPARG( ea.b.l );
	RDOPARG( imm );
	m = RM( ea.d );
	tmp = m - imm - 1;
	ZHC_SUB( tmp, m, 0 );
	SKIP_NC;
}

/* 29: 0010 1001 */
void Upd7801::LDAX_B()
{
	A = RM( BC );
}

/* 2a: 0010 1010 */
void Upd7801::LDAX_D()
{
	A = RM( DE );
}

/* 2b: 0010 1011 */
void Upd7801::LDAX_H()
{
	A = RM( HL );
}

/* 2c: 0010 1100 */
void Upd7801::LDAX_Dp()
{
	A = RM( DE );
	DE++;
}

/* 2d: 0010 1101 dddd dddd */
void Upd7801::LDAX_Hp()
{
	A = RM( HL );
	HL++;
}

/* 2e: 0010 1110 dddd dddd */
void Upd7801::LDAX_Dm()
{
	A = RM( DE );
	DE--;
}

/* 2f: 0010 1111 dddd dddd */
void Upd7801::LDAX_Hm()
{
	A = RM( HL );
	HL--;
}

/* 30: 0011 0000 oooo oooo */
void Upd7801::DCRW_wa()
{
	PAIR ea = m_va;
	uint8_t tmp, m;
	uint8_t old_cy = PSW & CY;

	RDOPARG( ea.b.l );
	m = RM( ea.d );
	tmp = m - 1;
	ZHC_SUB( tmp, m, 0 );
	WM( ea.d, tmp );
	SKIP_CY;
	PSW = ( PSW & ~CY ) | old_cy;
}

/* 31: 0011 0001 */
void Upd7801::BLOCK()
{
	WM( DE, RM( HL ) );
	DE++;
	HL++;
	C--;
	if (C == 0xff)
		PSW |= CY;
	else
	{
		PSW &= ~CY;
		PC--;
	}
}

/* 32: 0011 0010 */
void Upd7801::INX_HL()
{
	HL++;
}

/* 33: 0011 0011 */
void Upd7801::DCX_HL()
{
	HL--;
}

/* 34: 0011 0100 llll llll hhhh hhhh */
void Upd7801::LXI_H_w()
{
	if (PSW & L0) { /* overlay active? */
		PC+=2;
		return;
	}
	RDOPARG( L );
	RDOPARG( H );
	PSW |= L0;
}

/* 35: 0011 0101 oooo oooo xxxx xxxx */
void Upd7801::LTIW_wa_xx()
{
	PAIR ea = m_va;
	uint8_t tmp, m, imm;

	RDOPARG( ea.b.l );
	RDOPARG( imm );
	m = RM( ea.d );
	tmp = m - imm;
	ZHC_SUB( tmp, m, 0 );
	SKIP_CY;
}

/* 39: 0011 1001 */
void Upd7801::STAX_B()
{
	WM( BC, A );
}

/* 3a: 0011 1010 */
void Upd7801::STAX_D()
{
	WM( DE, A );
}

/* 3b: 0011 1011 */
void Upd7801::STAX_H()
{
	WM( HL, A );
}

/* 3c: 0011 1100 */
void Upd7801::STAX_Dp()
{
	WM( DE, A );
	DE++;
}

/* 3d: 0011 1101 */
void Upd7801::STAX_Hp()
{
	WM( HL, A );
	HL++;
}

/* 3e: 0011 1110 */
void Upd7801::STAX_Dm()
{
	WM( DE, A );
	DE--;
}

/* 3f: 0011 1111 */
void Upd7801::STAX_Hm()
{
	WM( HL, A );
	HL--;
}

/* 40: 0100 0000 llll llll hhhh hhhh */
void Upd7801::CALL_w()
{
	PAIR w;
	w.d = 0;

	RDOPARG( w.b.l );
	RDOPARG( w.b.h );

	SP--;
	WM( SPD, PCH );
	SP--;
	WM( SPD, PCL );

	PC = w.w.l;
}

/* 41: 0100 0001 */
void Upd7801::INR_A()
{
	uint8_t old_cy = PSW & CY;
	uint8_t tmp = A + 1;
	ZHC_ADD( tmp, A, 0 );
	A = tmp;
	SKIP_CY;
	PSW = ( PSW & ~CY ) | old_cy;
}

/* 42: 0100 0010 */
void Upd7801::INR_B()
{
	uint8_t old_cy = PSW & CY;
	uint8_t tmp = B + 1;
	ZHC_ADD( tmp, B, 0 );
	B = tmp;
	SKIP_CY;
	PSW = ( PSW & ~CY ) | old_cy;
}

/* 43: 0100 0011 */
void Upd7801::INR_C()
{
	uint8_t old_cy = PSW & CY;
	uint8_t tmp = C + 1;
	ZHC_ADD( tmp, C, 0 );
	C = tmp;
	SKIP_CY;
	PSW = ( PSW & ~CY ) | old_cy;
}

/* 45: 0100 0101 oooo oooo xxxx xxxx */
void Upd7801::ONIW_wa_xx()
{
	PAIR ea = m_va;
	uint8_t imm;

	RDOPARG( ea.b.l );
	RDOPARG( imm );

	SET_Z( RM( ea.d ) & imm );
	SKIP_NZ;
}

/* 48: prefix */
void Upd7801::PRE_48()
{
	RDOP(OP2);
	m_icount -= m_op48[OP2].cycles;
	handle_timers(m_op48[OP2].cycles);
	(this->*m_op48[OP2].opfunc)();
}

/* 49: 0100 1001 xxxx xxxx */
void Upd7801::MVIX_BC_xx()
{
	uint8_t imm;
	RDOPARG( imm );
	WM( BC, imm );
}

/* 4a: 0100 1010 xxxx xxxx */
void Upd7801::MVIX_DE_xx()
{
	uint8_t imm;
	RDOPARG( imm );
	WM( DE, imm );
}

/* 4b: 0100 1011 xxxx xxxx */
void Upd7801::MVIX_HL_xx()
{
	uint8_t imm;
	RDOPARG( imm );
	WM( HL, imm );
}

/* 4c: prefix */
void Upd7801::PRE_4C()
{
	RDOP(OP2);
	m_icount -= m_op4C[OP2].cycles;
	handle_timers(m_op4C[OP2].cycles);
	(this->*m_op4C[OP2].opfunc)();
}

/* 4d: prefix */
void Upd7801::PRE_4D()
{
	RDOP(OP2);
	m_icount -= m_op4D[OP2].cycles;
	handle_timers(m_op4D[OP2].cycles);
	(this->*m_op4D[OP2].opfunc)();
}

/* 4e: 0100 111d dddd dddd */
void Upd7801::JRE()
{
	uint8_t offs;
	RDOPARG( offs );
	if (OP & 0x01)
		PC -= 256 - offs;
	else
		PC += offs;
}

/* 51: 0101 0001 */
void Upd7801::DCR_A()
{
	uint8_t old_cy = PSW & CY;
	uint8_t tmp = A - 1;
	ZHC_SUB( tmp, A, 0 );
	A = tmp;
	SKIP_CY;
	PSW = ( PSW & ~CY ) | old_cy;
}

/* 52: 0101 0010 */
void Upd7801::DCR_B()
{
	uint8_t old_cy = PSW & CY;
	uint8_t tmp = B - 1;
	ZHC_SUB( tmp, B, 0 );
	B = tmp;
	SKIP_CY;
	PSW = ( PSW & ~CY ) | old_cy;
}

/* 53: 0101 0011 */
void Upd7801::DCR_C()
{
	uint8_t old_cy = PSW & CY;
	uint8_t tmp = C - 1;
	ZHC_SUB( tmp, C, 0 );
	C = tmp;
	SKIP_CY;
	PSW = ( PSW & ~CY ) | old_cy;
}

/* 54: 0101 0100 llll llll hhhh hhhh */
void Upd7801::JMP_w()
{
	PAIR w;
	w.d = 0;

	RDOPARG( w.b.l );
	RDOPARG( w.b.h );

	PCD = w.d;
}

/* 55: 0101 0101 oooo oooo xxxx xxxx */
void Upd7801::OFFIW_wa_xx()
{
	PAIR ea = m_va;
	uint8_t imm;

	RDOPARG( ea.b.l );
	RDOPARG( imm );

	SET_Z( RM( ea.d ) & imm );
	SKIP_Z;
}

/* 58: 0101 1000 oooo oooo (7810 only) */
void Upd7801::BIT_0_wa()
{
	PAIR ea = m_va;

	RDOPARG( ea.b.l );

	if (RM( ea.d ) & 0x01)
		PSW |= SK;
}

/* 59: 0101 1001 oooo oooo (7810 only) */
void Upd7801::BIT_1_wa()
{
	PAIR ea = m_va;

	RDOPARG( ea.b.l );

	if (RM( ea.d ) & 0x02)
		PSW |= SK;
}

/* 5a: 0101 1010 oooo oooo (7810 only) */
void Upd7801::BIT_2_wa()
{
	PAIR ea = m_va;

	RDOPARG( ea.b.l );

	if (RM( ea.d ) & 0x04)
		PSW |= SK;
}

/* 5b: 0101 1011 oooo oooo (7810 only) */
void Upd7801::BIT_3_wa()
{
	PAIR ea = m_va;

	RDOPARG( ea.b.l );

	if (RM( ea.d ) & 0x08)
		PSW |= SK;
}

/* 5c: 0101 1100 oooo oooo (7810 only) */
void Upd7801::BIT_4_wa()
{
	PAIR ea = m_va;

	RDOPARG( ea.b.l );

	if (RM( ea.d ) & 0x10)
		PSW |= SK;
}

/* 5d: 0101 1101 oooo oooo (7810 only) */
void Upd7801::BIT_5_wa()
{
	PAIR ea = m_va;

	RDOPARG( ea.b.l );

	if (RM( ea.d ) & 0x20)
		PSW |= SK;
}

/* 5e: 0101 1110 oooo oooo (7810 only) */
void Upd7801::BIT_6_wa()
{
	PAIR ea = m_va;

	RDOPARG( ea.b.l );

	if (RM( ea.d ) & 0x40)
		PSW |= SK;
}

/* 5f: 0101 1111 oooo oooo (7810 only) */
void Upd7801::BIT_7_wa()
{
	PAIR ea = m_va;

	RDOPARG( ea.b.l );

	if (RM( ea.d ) & 0x80)
		PSW |= SK;
}

/* 60:*/
void Upd7801::PRE_60()
{
	RDOP(OP2);
	m_icount -= m_op60[OP2].cycles;
	handle_timers(m_op60[OP2].cycles);
	(this->*m_op60[OP2].opfunc)();
}

/* 61: 0110 0001 */
void Upd7801::DAA()
{
	uint8_t l = A & 0x0f;
	uint8_t h = A >> 4;
	uint8_t adj = 0x00;
	uint8_t old_cy = PSW & CY;

	if (0 == (PSW & HC))
	{
		if (l < 10)
		{
			if (!(h < 10 && 0 == (PSW & CY)))
			adj = 0x60;
		}
		else
		{
			if (h < 9 && 0 == (PSW & CY))
				adj = 0x06;
			else
				adj = 0x66;
		}
	}
	else if (l < 3)
	{
		if (h < 10 && 0 == (PSW & CY))
			adj = 0x06;
		else
			adj = 0x66;
	}

	uint8_t tmp = A + adj;
	ZHC_ADD( tmp, A, PSW & CY );
	PSW |= old_cy;
	A = tmp;
}

/* 62: 0110 0010 */
void Upd7801::RETI()
{
	PCL = RM( SPD );
	SP++;
	PCH = RM( SPD );
	SP++;
	PSW = RM( SPD );
	SP++;
}

/* 63: 0110 0011 oooo oooo */
void Upd7801::STAW_wa()
{
	PAIR ea = m_va;

	RDOPARG( ea.b.l );

	WM( ea.d, A );
}

/* 64: prefix */
void Upd7801::PRE_64()
{
	RDOP(OP2);
	m_icount -= m_op64[OP2].cycles;
	handle_timers(m_op64[OP2].cycles);
	(this->*m_op64[OP2].opfunc)();
}

/* 65: 0110 0101 oooo oooo xxxx xxxx */
void Upd7801::NEIW_wa_xx()
{
	PAIR ea = m_va;
	uint8_t tmp, m, imm;

	RDOPARG( ea.b.l );
	RDOPARG( imm );
	m = RM( ea.d );
	tmp = m - imm;
	ZHC_SUB( tmp, m, 0 );
	SKIP_NZ;
}

/* 68: 0110 1000 xxxx xxxx */
void Upd7801::MVI_V_xx()
{
	RDOPARG( V );
}

/* 69: 0110 1001 xxxx xxxx */
void Upd7801::MVI_A_xx()
{
	if (PSW & L1) { /* overlay active? */
		PC++;
		return;     /* NOP */
	}
	RDOPARG( A );
	PSW |= L1;
}

/* 6a: 0110 1010 xxxx xxxx */
void Upd7801::MVI_B_xx()
{
	RDOPARG( B );
}

/* 6b: 0110 1011 xxxx xxxx */
void Upd7801::MVI_C_xx()
{
	RDOPARG( C );
}

/* 6c: 0110 1100 xxxx xxxx */
void Upd7801::MVI_D_xx()
{
	RDOPARG( D );
}

/* 6d: 0110 1101 xxxx xxxx */
void Upd7801::MVI_E_xx()
{
	RDOPARG( E );
}

/* 6e: 0110 1110 xxxx xxxx */
void Upd7801::MVI_H_xx()
{
	RDOPARG( H );
}

/* 6f: 0110 1111 xxxx xxxx */
void Upd7801::MVI_L_xx()
{
	if (PSW & L0) { /* overlay active? */
		PC++;
		return;     /* NOP */
	}
	RDOPARG( L );
	PSW |= L0;
}

/* 70: prefix */
void Upd7801::PRE_70()
{
	RDOP(OP2);
	m_icount -= m_op70[OP2].cycles;
	handle_timers(m_op70[OP2].cycles);
	(this->*m_op70[OP2].opfunc)();
}

/* 71: 0111 0001 oooo oooo xxxx xxxx */
void Upd7801::MVIW_wa_xx()
{
	PAIR ea = m_va;
	uint8_t imm;

	RDOPARG( ea.b.l );
	RDOPARG( imm );

	WM( ea.d, imm );
}

/* 72: 0111 0010 */
void Upd7801::SOFTI()
{
	SP--;
	WM( SPD, PSW );
	SP--;
	WM( SPD, PCH );
	SP--;
	WM( SPD, PCL );

	PC = 0x0060;
}

/* 74: prefix */
void Upd7801::PRE_74()
{
	RDOP(OP2);
	m_icount -= m_op74[OP2].cycles;
	handle_timers(m_op74[OP2].cycles);
	(this->*m_op74[OP2].opfunc)();
}

/* 75: 0111 0101 oooo oooo xxxx xxxx */
void Upd7801::EQIW_wa_xx()
{
	PAIR ea = m_va;
	uint8_t tmp, m, imm;

	RDOPARG( ea.b.l );
	RDOPARG( imm );
	m = RM( ea.d );
	tmp = m - imm;
	ZHC_SUB( tmp, m, 0 );
	SKIP_Z;
}

/* 78: 0111 1ddd dddd dddd */
void Upd7801::CALF()
{
	PAIR w;
	w.d = 0;

	RDOPARG( w.b.l );
	w.b.h = 0x08 + (OP & 0x07);

	SP--;
	WM( SPD, PCH );
	SP--;
	WM( SPD, PCL );

	PCD = w.d;
}

/* a0: 1010 0000 */
void Upd7801::POP_VA()
{
	A = RM( SPD );
	SP++;
	V = RM( SPD );
	SP++;
}

/* a1: 1010 0001 */
void Upd7801::POP_BC()
{
	C = RM( SPD );
	SP++;
	B = RM( SPD );
	SP++;
}

/* a2: 1010 0010 */
void Upd7801::POP_DE()
{
	E = RM( SPD );
	SP++;
	D = RM( SPD );
	SP++;
}

/* a3: 1010 0011 */
void Upd7801::POP_HL()
{
	L = RM( SPD );
	SP++;
	H = RM( SPD );
	SP++;
}

/* aa: 1010 1010 */
void Upd7801::EI()
{
	m_iff_pending = 1;
}

/* b0: 1011 0000 */
void Upd7801::PUSH_VA()
{
	SP--;
	WM( SPD, V );
	SP--;
	WM( SPD, A );
}

/* b1: 1011 0001 */
void Upd7801::PUSH_BC()
{
	SP--;
	WM( SPD, B );
	SP--;
	WM( SPD, C );
}

/* b2: 1011 0010 */
void Upd7801::PUSH_DE()
{
	SP--;
	WM( SPD, D );
	SP--;
	WM( SPD, E );
}

/* b3: 1011 0011 */
void Upd7801::PUSH_HL()
{
	SP--;
	WM( SPD, H );
	SP--;
	WM( SPD, L );
}

/* b8: 1011 1000 */
void Upd7801::RET()
{
	PCL = RM( SPD );
	SP++;
	PCH = RM( SPD );
	SP++;
}

/* b9: 1011 1001 */
void Upd7801::RETS()
{
	PCL = RM( SPD );
	SP++;
	PCH = RM( SPD );
	SP++;
	PSW|=SK;    /* skip one instruction */
}

/* ba: 1011 1010 */
void Upd7801::DI()
{
	IFF = m_iff_pending = 0;
}

/* c0: 11dd dddd */
void Upd7801::JR()
{
	int8_t offs = (int8_t)(OP << 2) >> 2;
	PC += offs;
}

void Upd7801::CALT_7801()
{
	PAIR w;
	w.d = 0;

	w.w.l = 0x80 + 2 * (OP & 0x3f);

	SP--;
	WM( SPD, PCH );
	SP--;
	WM( SPD, PCL );

	PCL=RM(w.w.l);
	PCH=RM(w.w.l+1);
}

void Upd7801::IN()
{
	PAIR ea;
	ea.b.h = B;
	ea.b.l = OP2;

	A = m_io.read_byte(ea.w.l);
}

void Upd7801::OUT()
{
	PAIR ea;
	ea.b.h = B;
	ea.b.l = OP2;

	m_io.write_byte(ea.w.l, A);
}

void Upd7801::MOV_A_S()
{
}

void Upd7801::MOV_S_A()
{
}

void Upd7801::PEN()
{
}

void Upd7801::PER()
{
}

void Upd7801::PEX()
{
}

void Upd7801::SIO()
{
}

void Upd7801::SKIT_F0()
{
	if (IRR & INTF0)
		PSW |= SK;
}

void Upd7801::SKNIT_F0()
{
	if (0 == (IRR & INTF0))
		PSW |= SK;
}

void Upd7801::STM()
{
	m_ovc0 = ( ( TMM & 0x04 ) ? 16 * 8 : 8 ) * TM0;
}

void Upd7801::STM_7801()
{
	/* Set the timer flip/flop */
	upd7810_to_output_change(1);

	/* Reload the timer */
	m_ovc0 = 8 * ( TM0 + ( ( TM1 & 0x0f ) << 8 ) );
}

void Upd7801::MOV_MC_A_7801()
{
	/* On the 7801 the mode C bits function as follows: */
	/*       Cn=1   Cn=0         */
	/* PC0  Input   Output       */
	/* PC1  Input   Output       */
	/* PC2  Input   -SCS Input   */
	/* PC3  Output  SAK Output   */
	/* PC4  Output  To Output    */
	/* PC5  Output  IO/-M Output */
	/* PC6  Output  HLDA Output  */
	/* PC7  Input   HOLD Input   */
	if (MC == A)
		return;
	MC = A;
	WP(UPD7810_PORTC, m_pc_out);
}

const Upd7801::opcode_s Upd7801::s_op48_7801[256] =
{
	/* 0x00 - 0x1F */
	{&Upd7801::SKIT_F0,       2, 8, 8,L0|L1}, {&Upd7801::SKIT_FT0,      2, 8, 8,L0|L1},
	{&Upd7801::SKIT_F1,       2, 8, 8,L0|L1}, {&Upd7801::SKIT_F2,       2, 8, 8,L0|L1},
	{&Upd7801::SKIT_FST,      2, 8, 8,L0|L1}, {&Upd7801::illegal2,      2, 8, 8,L0|L1},
	{&Upd7801::illegal2,      2, 8, 8,L0|L1}, {&Upd7801::illegal2,      2, 8, 8,L0|L1},
	{&Upd7801::illegal2,      2, 8, 8,L0|L1}, {&Upd7801::illegal2,      2, 8, 8,L0|L1},
	{&Upd7801::SK_CY,         2, 8, 8,L0|L1}, {&Upd7801::illegal2,      2, 8, 8,L0|L1},
	{&Upd7801::SK_Z,          2, 8, 8,L0|L1}, {&Upd7801::illegal2,      2, 8, 8,L0|L1},
	{&Upd7801::PUSH_VA,       2,17,17,L0|L1}, {&Upd7801::POP_VA,        2,15,15,L0|L1},

	{&Upd7801::SKNIT_F0,      2, 8, 8,L0|L1}, {&Upd7801::SKNIT_FT0,     2, 8, 8,L0|L1},
	{&Upd7801::SKNIT_F1,      2, 8, 8,L0|L1}, {&Upd7801::SKNIT_F2,      2, 8, 8,L0|L1},
	{&Upd7801::SKNIT_FST,     2, 8, 8,L0|L1}, {&Upd7801::illegal2,      2, 8, 8,L0|L1},
	{&Upd7801::illegal2,      2, 8, 8,L0|L1}, {&Upd7801::illegal2,      2, 8, 8,L0|L1},
	{&Upd7801::illegal2,      2, 8, 8,L0|L1}, {&Upd7801::illegal,       2, 8, 8,L0|L1},
	{&Upd7801::SKN_CY,        2, 8, 8,L0|L1}, {&Upd7801::illegal2,      2, 8, 8,L0|L1},
	{&Upd7801::SKN_Z,         2, 8, 8,L0|L1}, {&Upd7801::illegal2,      2, 8, 8,L0|L1},
	{&Upd7801::PUSH_BC,       2,17,17,L0|L1}, {&Upd7801::POP_BC,        2,15,15,L0|L1},

	/* 0x20 - 0x3F */
	{&Upd7801::EI,            2, 8, 8,L0|L1}, {&Upd7801::illegal2,      2, 8, 8,L0|L1},
	{&Upd7801::illegal2,      2, 8, 8,L0|L1}, {&Upd7801::illegal2,      2, 8, 8,L0|L1},
	{&Upd7801::DI,            2, 8, 8,L0|L1}, {&Upd7801::illegal2,      2, 8, 8,L0|L1},
	{&Upd7801::illegal2,      2, 8, 8,L0|L1}, {&Upd7801::illegal2,      2, 8, 8,L0|L1},
	{&Upd7801::illegal2,      2, 8, 8,L0|L1}, {&Upd7801::illegal2,      2, 8, 8,L0|L1},
	{&Upd7801::CLC,           2, 8, 8,L0|L1}, {&Upd7801::STC,           2, 8, 8,L0|L1},
	{&Upd7801::PEN,           2,11,11,L0|L1}, {&Upd7801::PEX,           2,11,11,L0|L1},
	{&Upd7801::PUSH_DE,       2,17,17,L0|L1}, {&Upd7801::POP_DE,        2,15,15,L0|L1},

	{&Upd7801::RLL_A,         2, 8, 8,L0|L1}, {&Upd7801::RLR_A,         2, 8, 8,L0|L1},
	{&Upd7801::RLL_C,         2, 8, 8,L0|L1}, {&Upd7801::RLR_C,         2, 8, 8,L0|L1},
	{&Upd7801::SLL_A,         2, 8, 8,L0|L1}, {&Upd7801::SLR_A,         2, 8, 8,L0|L1},
	{&Upd7801::SLL_C,         2, 8, 8,L0|L1}, {&Upd7801::SLR_C,         2, 8, 8,L0|L1},
	{&Upd7801::RLD,           2,17,17,L0|L1}, {&Upd7801::RRD,           2,17,17,L0|L1},
	{&Upd7801::illegal2,      2, 8, 8,L0|L1}, {&Upd7801::illegal2,      2, 8, 8,L0|L1},
	{&Upd7801::PER,           2,11,11,L0|L1}, {&Upd7801::illegal2,      2, 8, 8,L0|L1},
	{&Upd7801::PUSH_HL,       2,17,17,L0|L1}, {&Upd7801::POP_HL,        2,15,15,L0|L1},

	/* 0x40 - 0x5F */
	{&Upd7801::illegal2,      2, 8, 8,L0|L1}, {&Upd7801::illegal2,      2, 8, 8,L0|L1},
	{&Upd7801::illegal2,      2, 8, 8,L0|L1}, {&Upd7801::illegal2,      2, 8, 8,L0|L1},
	{&Upd7801::illegal2,      2, 8, 8,L0|L1}, {&Upd7801::illegal2,      2, 8, 8,L0|L1},
	{&Upd7801::illegal2,      2, 8, 8,L0|L1}, {&Upd7801::illegal2,      2, 8, 8,L0|L1},
	{&Upd7801::illegal2,      2, 8, 8,L0|L1}, {&Upd7801::illegal2,      2, 8, 8,L0|L1},
	{&Upd7801::illegal2,      2, 8, 8,L0|L1}, {&Upd7801::illegal2,      2, 8, 8,L0|L1},
	{&Upd7801::illegal2,      2, 8, 8,L0|L1}, {&Upd7801::illegal2,      2, 8, 8,L0|L1},
	{&Upd7801::illegal2,      2, 8, 8,L0|L1}, {&Upd7801::illegal2,      2, 8, 8,L0|L1},

	{&Upd7801::illegal2,      2, 8, 8,L0|L1}, {&Upd7801::illegal2,      2, 8, 8,L0|L1},
	{&Upd7801::illegal2,      2, 8, 8,L0|L1}, {&Upd7801::illegal2,      2, 8, 8,L0|L1},
	{&Upd7801::illegal2,      2, 8, 8,L0|L1}, {&Upd7801::illegal2,      2, 8, 8,L0|L1},
	{&Upd7801::illegal2,      2, 8, 8,L0|L1}, {&Upd7801::illegal2,      2, 8, 8,L0|L1},
	{&Upd7801::illegal2,      2, 8, 8,L0|L1}, {&Upd7801::illegal2,      2, 8, 8,L0|L1},
	{&Upd7801::illegal2,      2, 8, 8,L0|L1}, {&Upd7801::illegal2,      2, 8, 8,L0|L1},
	{&Upd7801::illegal2,      2, 8, 8,L0|L1}, {&Upd7801::illegal2,      2, 8, 8,L0|L1},
	{&Upd7801::illegal2,      2, 8, 8,L0|L1}, {&Upd7801::illegal2,      2, 8, 8,L0|L1},

	/* 0x60 - 0x7F */
	{&Upd7801::illegal2,      2, 8, 8,L0|L1}, {&Upd7801::illegal2,      2, 8, 8,L0|L1},
	{&Upd7801::illegal2,      2, 8, 8,L0|L1}, {&Upd7801::illegal2,      2, 8, 8,L0|L1},
	{&Upd7801::illegal2,      2, 8, 8,L0|L1}, {&Upd7801::illegal2,      2, 8, 8,L0|L1},
	{&Upd7801::illegal2,      2, 8, 8,L0|L1}, {&Upd7801::illegal2,      2, 8, 8,L0|L1},
	{&Upd7801::illegal2,      2, 8, 8,L0|L1}, {&Upd7801::illegal2,      2, 8, 8,L0|L1},
	{&Upd7801::illegal2,      2, 8, 8,L0|L1}, {&Upd7801::illegal2,      2, 8, 8,L0|L1},
	{&Upd7801::illegal2,      2, 8, 8,L0|L1}, {&Upd7801::illegal2,      2, 8, 8,L0|L1},
	{&Upd7801::illegal2,      2, 8, 8,L0|L1}, {&Upd7801::illegal2,      2, 8, 8,L0|L1},

	{&Upd7801::illegal2,      2, 8, 8,L0|L1}, {&Upd7801::illegal2,      2, 8, 8,L0|L1},
	{&Upd7801::illegal2,      2, 8, 8,L0|L1}, {&Upd7801::illegal2,      2, 8, 8,L0|L1},
	{&Upd7801::illegal2,      2, 8, 8,L0|L1}, {&Upd7801::illegal2,      2, 8, 8,L0|L1},
	{&Upd7801::illegal2,      2, 8, 8,L0|L1}, {&Upd7801::illegal2,      2, 8, 8,L0|L1},
	{&Upd7801::illegal2,      2, 8, 8,L0|L1}, {&Upd7801::illegal2,      2, 8, 8,L0|L1},
	{&Upd7801::illegal2,      2, 8, 8,L0|L1}, {&Upd7801::illegal2,      2, 8, 8,L0|L1},
	{&Upd7801::illegal2,      2, 8, 8,L0|L1}, {&Upd7801::illegal2,      2, 8, 8,L0|L1},
	{&Upd7801::illegal2,      2, 8, 8,L0|L1}, {&Upd7801::illegal2,      2, 8, 8,L0|L1},

	/* 0x80 - 0x9F */
	{&Upd7801::illegal2,      2, 8, 8,L0|L1}, {&Upd7801::illegal2,      2, 8, 8,L0|L1},
	{&Upd7801::illegal2,      2, 8, 8,L0|L1}, {&Upd7801::illegal2,      2, 8, 8,L0|L1},
	{&Upd7801::illegal2,      2, 8, 8,L0|L1}, {&Upd7801::illegal2,      2, 8, 8,L0|L1},
	{&Upd7801::illegal2,      2, 8, 8,L0|L1}, {&Upd7801::illegal2,      2, 8, 8,L0|L1},
	{&Upd7801::illegal2,      2, 8, 8,L0|L1}, {&Upd7801::illegal2,      2, 8, 8,L0|L1},
	{&Upd7801::illegal2,      2, 8, 8,L0|L1}, {&Upd7801::illegal2,      2, 8, 8,L0|L1},
	{&Upd7801::illegal2,      2, 8, 8,L0|L1}, {&Upd7801::illegal2,      2, 8, 8,L0|L1},
	{&Upd7801::illegal2,      2, 8, 8,L0|L1}, {&Upd7801::illegal2,      2, 8, 8,L0|L1},

	{&Upd7801::illegal2,      2, 8, 8,L0|L1}, {&Upd7801::illegal2,      2, 8, 8,L0|L1},
	{&Upd7801::illegal2,      2, 8, 8,L0|L1}, {&Upd7801::illegal2,      2, 8, 8,L0|L1},
	{&Upd7801::illegal2,      2, 8, 8,L0|L1}, {&Upd7801::illegal2,      2, 8, 8,L0|L1},
	{&Upd7801::illegal2,      2, 8, 8,L0|L1}, {&Upd7801::illegal2,      2, 8, 8,L0|L1},
	{&Upd7801::illegal2,      2, 8, 8,L0|L1}, {&Upd7801::illegal2,      2, 8, 8,L0|L1},
	{&Upd7801::illegal2,      2, 8, 8,L0|L1}, {&Upd7801::illegal2,      2, 8, 8,L0|L1},
	{&Upd7801::illegal2,      2, 8, 8,L0|L1}, {&Upd7801::illegal2,      2, 8, 8,L0|L1},
	{&Upd7801::illegal2,      2, 8, 8,L0|L1}, {&Upd7801::illegal2,      2, 8, 8,L0|L1},

	/* 0xA0 - 0xBF */
	{&Upd7801::illegal2,      2, 8, 8,L0|L1}, {&Upd7801::illegal2,      2, 8, 8,L0|L1},
	{&Upd7801::illegal2,      2, 8, 8,L0|L1}, {&Upd7801::illegal2,      2, 8, 8,L0|L1},
	{&Upd7801::illegal2,      2, 8, 8,L0|L1}, {&Upd7801::illegal2,      2, 8, 8,L0|L1},
	{&Upd7801::illegal2,      2, 8, 8,L0|L1}, {&Upd7801::illegal2,      2, 8, 8,L0|L1},
	{&Upd7801::illegal2,      2, 8, 8,L0|L1}, {&Upd7801::illegal2,      2, 8, 8,L0|L1},
	{&Upd7801::illegal2,      2, 8, 8,L0|L1}, {&Upd7801::illegal2,      2, 8, 8,L0|L1},
	{&Upd7801::illegal2,      2, 8, 8,L0|L1}, {&Upd7801::illegal2,      2, 8, 8,L0|L1},
	{&Upd7801::illegal2,      2, 8, 8,L0|L1}, {&Upd7801::illegal2,      2, 8, 8,L0|L1},

	{&Upd7801::illegal2,      2, 8, 8,L0|L1}, {&Upd7801::illegal2,      2, 8, 8,L0|L1},
	{&Upd7801::illegal2,      2, 8, 8,L0|L1}, {&Upd7801::illegal2,      2, 8, 8,L0|L1},
	{&Upd7801::illegal2,      2, 8, 8,L0|L1}, {&Upd7801::illegal2,      2, 8, 8,L0|L1},
	{&Upd7801::illegal2,      2, 8, 8,L0|L1}, {&Upd7801::illegal2,      2, 8, 8,L0|L1},
	{&Upd7801::illegal2,      2, 8, 8,L0|L1}, {&Upd7801::illegal2,      2, 8, 8,L0|L1},
	{&Upd7801::illegal2,      2, 8, 8,L0|L1}, {&Upd7801::illegal2,      2, 8, 8,L0|L1},
	{&Upd7801::illegal2,      2, 8, 8,L0|L1}, {&Upd7801::illegal2,      2, 8, 8,L0|L1},
	{&Upd7801::illegal2,      2, 8, 8,L0|L1}, {&Upd7801::illegal2,      2, 8, 8,L0|L1},

	/* 0xC0 - 0xDF */
	{&Upd7801::illegal2,      2, 8, 8,L0|L1}, {&Upd7801::illegal2,      2, 8, 8,L0|L1},
	{&Upd7801::illegal2,      2, 8, 8,L0|L1}, {&Upd7801::illegal2,      2, 8, 8,L0|L1},
	{&Upd7801::illegal2,      2, 8, 8,L0|L1}, {&Upd7801::illegal2,      2, 8, 8,L0|L1},
	{&Upd7801::illegal2,      2, 8, 8,L0|L1}, {&Upd7801::illegal2,      2, 8, 8,L0|L1},
	{&Upd7801::illegal2,      2, 8, 8,L0|L1}, {&Upd7801::illegal2,      2, 8, 8,L0|L1},
	{&Upd7801::illegal2,      2, 8, 8,L0|L1}, {&Upd7801::illegal2,      2, 8, 8,L0|L1},
	{&Upd7801::illegal2,      2, 8, 8,L0|L1}, {&Upd7801::illegal2,      2, 8, 8,L0|L1},
	{&Upd7801::illegal2,      2, 8, 8,L0|L1}, {&Upd7801::illegal2,      2, 8, 8,L0|L1},

	{&Upd7801::illegal2,      2, 8, 8,L0|L1}, {&Upd7801::illegal2,      2, 8, 8,L0|L1},
	{&Upd7801::illegal2,      2, 8, 8,L0|L1}, {&Upd7801::illegal2,      2, 8, 8,L0|L1},
	{&Upd7801::illegal2,      2, 8, 8,L0|L1}, {&Upd7801::illegal2,      2, 8, 8,L0|L1},
	{&Upd7801::illegal2,      2, 8, 8,L0|L1}, {&Upd7801::illegal2,      2, 8, 8,L0|L1},
	{&Upd7801::illegal2,      2, 8, 8,L0|L1}, {&Upd7801::illegal2,      2, 8, 8,L0|L1},
	{&Upd7801::illegal2,      2, 8, 8,L0|L1}, {&Upd7801::illegal2,      2, 8, 8,L0|L1},
	{&Upd7801::illegal2,      2, 8, 8,L0|L1}, {&Upd7801::illegal2,      2, 8, 8,L0|L1},
	{&Upd7801::illegal2,      2, 8, 8,L0|L1}, {&Upd7801::illegal2,      2, 8, 8,L0|L1},

	/* 0xE0 - 0xFF */
	{&Upd7801::illegal2,      2, 8, 8,L0|L1}, {&Upd7801::illegal2,      2, 8, 8,L0|L1},
	{&Upd7801::illegal2,      2, 8, 8,L0|L1}, {&Upd7801::illegal2,      2, 8, 8,L0|L1},
	{&Upd7801::illegal2,      2, 8, 8,L0|L1}, {&Upd7801::illegal2,      2, 8, 8,L0|L1},
	{&Upd7801::illegal2,      2, 8, 8,L0|L1}, {&Upd7801::illegal2,      2, 8, 8,L0|L1},
	{&Upd7801::illegal2,      2, 8, 8,L0|L1}, {&Upd7801::illegal2,      2, 8, 8,L0|L1},
	{&Upd7801::illegal2,      2, 8, 8,L0|L1}, {&Upd7801::illegal2,      2, 8, 8,L0|L1},
	{&Upd7801::illegal2,      2, 8, 8,L0|L1}, {&Upd7801::illegal2,      2, 8, 8,L0|L1},
	{&Upd7801::illegal2,      2, 8, 8,L0|L1}, {&Upd7801::illegal2,      2, 8, 8,L0|L1},

	{&Upd7801::illegal2,      2, 8, 8,L0|L1}, {&Upd7801::illegal2,      2, 8, 8,L0|L1},
	{&Upd7801::illegal2,      2, 8, 8,L0|L1}, {&Upd7801::illegal2,      2, 8, 8,L0|L1},
	{&Upd7801::illegal2,      2, 8, 8,L0|L1}, {&Upd7801::illegal2,      2, 8, 8,L0|L1},
	{&Upd7801::illegal2,      2, 8, 8,L0|L1}, {&Upd7801::illegal2,      2, 8, 8,L0|L1},
	{&Upd7801::illegal2,      2, 8, 8,L0|L1}, {&Upd7801::illegal2,      2, 8, 8,L0|L1},
	{&Upd7801::illegal2,      2, 8, 8,L0|L1}, {&Upd7801::illegal2,      2, 8, 8,L0|L1},
	{&Upd7801::illegal2,      2, 8, 8,L0|L1}, {&Upd7801::illegal2,      2, 8, 8,L0|L1},
	{&Upd7801::illegal2,      2, 8, 8,L0|L1}, {&Upd7801::illegal2,      2, 8, 8,L0|L1}
};

const Upd7801::opcode_s Upd7801::s_op4C_7801[256] =
{
	/* 0x00 - 0x1F */
	{&Upd7801::IN,            2,10,10,L0|L1}, {&Upd7801::IN,            2,10,10,L0|L1},
	{&Upd7801::IN,            2,10,10,L0|L1}, {&Upd7801::IN,            2,10,10,L0|L1},
	{&Upd7801::IN,            2,10,10,L0|L1}, {&Upd7801::IN,            2,10,10,L0|L1},
	{&Upd7801::IN,            2,10,10,L0|L1}, {&Upd7801::IN,            2,10,10,L0|L1},
	{&Upd7801::IN,            2,10,10,L0|L1}, {&Upd7801::IN,            2,10,10,L0|L1},
	{&Upd7801::IN,            2,10,10,L0|L1}, {&Upd7801::IN,            2,10,10,L0|L1},
	{&Upd7801::IN,            2,10,10,L0|L1}, {&Upd7801::IN,            2,10,10,L0|L1},
	{&Upd7801::IN,            2,10,10,L0|L1}, {&Upd7801::IN,            2,10,10,L0|L1},

	{&Upd7801::IN,            2,10,10,L0|L1}, {&Upd7801::IN,            2,10,10,L0|L1},
	{&Upd7801::IN,            2,10,10,L0|L1}, {&Upd7801::IN,            2,10,10,L0|L1},
	{&Upd7801::IN,            2,10,10,L0|L1}, {&Upd7801::IN,            2,10,10,L0|L1},
	{&Upd7801::IN,            2,10,10,L0|L1}, {&Upd7801::IN,            2,10,10,L0|L1},
	{&Upd7801::IN,            2,10,10,L0|L1}, {&Upd7801::IN,            2,10,10,L0|L1},
	{&Upd7801::IN,            2,10,10,L0|L1}, {&Upd7801::IN,            2,10,10,L0|L1},
	{&Upd7801::IN,            2,10,10,L0|L1}, {&Upd7801::IN,            2,10,10,L0|L1},
	{&Upd7801::IN,            2,10,10,L0|L1}, {&Upd7801::IN,            2,10,10,L0|L1},

	/* 0x20 - 0x3F */
	{&Upd7801::IN,            2,10,10,L0|L1}, {&Upd7801::IN,            2,10,10,L0|L1},
	{&Upd7801::IN,            2,10,10,L0|L1}, {&Upd7801::IN,            2,10,10,L0|L1},
	{&Upd7801::IN,            2,10,10,L0|L1}, {&Upd7801::IN,            2,10,10,L0|L1},
	{&Upd7801::IN,            2,10,10,L0|L1}, {&Upd7801::IN,            2,10,10,L0|L1},
	{&Upd7801::IN,            2,10,10,L0|L1}, {&Upd7801::IN,            2,10,10,L0|L1},
	{&Upd7801::IN,            2,10,10,L0|L1}, {&Upd7801::IN,            2,10,10,L0|L1},
	{&Upd7801::IN,            2,10,10,L0|L1}, {&Upd7801::IN,            2,10,10,L0|L1},
	{&Upd7801::IN,            2,10,10,L0|L1}, {&Upd7801::IN,            2,10,10,L0|L1},

	{&Upd7801::IN,            2,10,10,L0|L1}, {&Upd7801::IN,            2,10,10,L0|L1},
	{&Upd7801::IN,            2,10,10,L0|L1}, {&Upd7801::IN,            2,10,10,L0|L1},
	{&Upd7801::IN,            2,10,10,L0|L1}, {&Upd7801::IN,            2,10,10,L0|L1},
	{&Upd7801::IN,            2,10,10,L0|L1}, {&Upd7801::IN,            2,10,10,L0|L1},
	{&Upd7801::IN,            2,10,10,L0|L1}, {&Upd7801::IN,            2,10,10,L0|L1},
	{&Upd7801::IN,            2,10,10,L0|L1}, {&Upd7801::IN,            2,10,10,L0|L1},
	{&Upd7801::IN,            2,10,10,L0|L1}, {&Upd7801::IN,            2,10,10,L0|L1},
	{&Upd7801::IN,            2,10,10,L0|L1}, {&Upd7801::IN,            2,10,10,L0|L1},

	/* 0x40 - 0x5F */
	{&Upd7801::IN,            2,10,10,L0|L1}, {&Upd7801::IN,            2,10,10,L0|L1},
	{&Upd7801::IN,            2,10,10,L0|L1}, {&Upd7801::IN,            2,10,10,L0|L1},
	{&Upd7801::IN,            2,10,10,L0|L1}, {&Upd7801::IN,            2,10,10,L0|L1},
	{&Upd7801::IN,            2,10,10,L0|L1}, {&Upd7801::IN,            2,10,10,L0|L1},
	{&Upd7801::IN,            2,10,10,L0|L1}, {&Upd7801::IN,            2,10,10,L0|L1},
	{&Upd7801::IN,            2,10,10,L0|L1}, {&Upd7801::IN,            2,10,10,L0|L1},
	{&Upd7801::IN,            2,10,10,L0|L1}, {&Upd7801::IN,            2,10,10,L0|L1},
	{&Upd7801::IN,            2,10,10,L0|L1}, {&Upd7801::IN,            2,10,10,L0|L1},

	{&Upd7801::IN,            2,10,10,L0|L1}, {&Upd7801::IN,            2,10,10,L0|L1},
	{&Upd7801::IN,            2,10,10,L0|L1}, {&Upd7801::IN,            2,10,10,L0|L1},
	{&Upd7801::IN,            2,10,10,L0|L1}, {&Upd7801::IN,            2,10,10,L0|L1},
	{&Upd7801::IN,            2,10,10,L0|L1}, {&Upd7801::IN,            2,10,10,L0|L1},
	{&Upd7801::IN,            2,10,10,L0|L1}, {&Upd7801::IN,            2,10,10,L0|L1},
	{&Upd7801::IN,            2,10,10,L0|L1}, {&Upd7801::IN,            2,10,10,L0|L1},
	{&Upd7801::IN,            2,10,10,L0|L1}, {&Upd7801::IN,            2,10,10,L0|L1},
	{&Upd7801::IN,            2,10,10,L0|L1}, {&Upd7801::IN,            2,10,10,L0|L1},

	/* 0x60 - 0x7F */
	{&Upd7801::IN,            2,10,10,L0|L1}, {&Upd7801::IN,            2,10,10,L0|L1},
	{&Upd7801::IN,            2,10,10,L0|L1}, {&Upd7801::IN,            2,10,10,L0|L1},
	{&Upd7801::IN,            2,10,10,L0|L1}, {&Upd7801::IN,            2,10,10,L0|L1},
	{&Upd7801::IN,            2,10,10,L0|L1}, {&Upd7801::IN,            2,10,10,L0|L1},
	{&Upd7801::IN,            2,10,10,L0|L1}, {&Upd7801::IN,            2,10,10,L0|L1},
	{&Upd7801::IN,            2,10,10,L0|L1}, {&Upd7801::IN,            2,10,10,L0|L1},
	{&Upd7801::IN,            2,10,10,L0|L1}, {&Upd7801::IN,            2,10,10,L0|L1},
	{&Upd7801::IN,            2,10,10,L0|L1}, {&Upd7801::IN,            2,10,10,L0|L1},

	{&Upd7801::IN,            2,10,10,L0|L1}, {&Upd7801::IN,            2,10,10,L0|L1},
	{&Upd7801::IN,            2,10,10,L0|L1}, {&Upd7801::IN,            2,10,10,L0|L1},
	{&Upd7801::IN,            2,10,10,L0|L1}, {&Upd7801::IN,            2,10,10,L0|L1},
	{&Upd7801::IN,            2,10,10,L0|L1}, {&Upd7801::IN,            2,10,10,L0|L1},
	{&Upd7801::IN,            2,10,10,L0|L1}, {&Upd7801::IN,            2,10,10,L0|L1},
	{&Upd7801::IN,            2,10,10,L0|L1}, {&Upd7801::IN,            2,10,10,L0|L1},
	{&Upd7801::IN,            2,10,10,L0|L1}, {&Upd7801::IN,            2,10,10,L0|L1},
	{&Upd7801::IN,            2,10,10,L0|L1}, {&Upd7801::IN,            2,10,10,L0|L1},

	/* 0x80 - 0x9F */
	{&Upd7801::IN,            2,10,10,L0|L1}, {&Upd7801::IN,            2,10,10,L0|L1},
	{&Upd7801::IN,            2,10,10,L0|L1}, {&Upd7801::IN,            2,10,10,L0|L1},
	{&Upd7801::IN,            2,10,10,L0|L1}, {&Upd7801::IN,            2,10,10,L0|L1},
	{&Upd7801::IN,            2,10,10,L0|L1}, {&Upd7801::IN,            2,10,10,L0|L1},
	{&Upd7801::IN,            2,10,10,L0|L1}, {&Upd7801::IN,            2,10,10,L0|L1},
	{&Upd7801::IN,            2,10,10,L0|L1}, {&Upd7801::IN,            2,10,10,L0|L1},
	{&Upd7801::IN,            2,10,10,L0|L1}, {&Upd7801::IN,            2,10,10,L0|L1},
	{&Upd7801::IN,            2,10,10,L0|L1}, {&Upd7801::IN,            2,10,10,L0|L1},

	{&Upd7801::IN,            2,10,10,L0|L1}, {&Upd7801::IN,            2,10,10,L0|L1},
	{&Upd7801::IN,            2,10,10,L0|L1}, {&Upd7801::IN,            2,10,10,L0|L1},
	{&Upd7801::IN,            2,10,10,L0|L1}, {&Upd7801::IN,            2,10,10,L0|L1},
	{&Upd7801::IN,            2,10,10,L0|L1}, {&Upd7801::IN,            2,10,10,L0|L1},
	{&Upd7801::IN,            2,10,10,L0|L1}, {&Upd7801::IN,            2,10,10,L0|L1},
	{&Upd7801::IN,            2,10,10,L0|L1}, {&Upd7801::IN,            2,10,10,L0|L1},
	{&Upd7801::IN,            2,10,10,L0|L1}, {&Upd7801::IN,            2,10,10,L0|L1},
	{&Upd7801::IN,            2,10,10,L0|L1}, {&Upd7801::IN,            2,10,10,L0|L1},

	/* 0xA0 - 0xBF */
	{&Upd7801::IN,            2,10,10,L0|L1}, {&Upd7801::IN,            2,10,10,L0|L1},
	{&Upd7801::IN,            2,10,10,L0|L1}, {&Upd7801::IN,            2,10,10,L0|L1},
	{&Upd7801::IN,            2,10,10,L0|L1}, {&Upd7801::IN,            2,10,10,L0|L1},
	{&Upd7801::IN,            2,10,10,L0|L1}, {&Upd7801::IN,            2,10,10,L0|L1},
	{&Upd7801::IN,            2,10,10,L0|L1}, {&Upd7801::IN,            2,10,10,L0|L1},
	{&Upd7801::IN,            2,10,10,L0|L1}, {&Upd7801::IN,            2,10,10,L0|L1},
	{&Upd7801::IN,            2,10,10,L0|L1}, {&Upd7801::IN,            2,10,10,L0|L1},
	{&Upd7801::IN,            2,10,10,L0|L1}, {&Upd7801::IN,            2,10,10,L0|L1},

	{&Upd7801::IN,            2,10,10,L0|L1}, {&Upd7801::IN,            2,10,10,L0|L1},
	{&Upd7801::IN,            2,10,10,L0|L1}, {&Upd7801::IN,            2,10,10,L0|L1},
	{&Upd7801::IN,            2,10,10,L0|L1}, {&Upd7801::IN,            2,10,10,L0|L1},
	{&Upd7801::IN,            2,10,10,L0|L1}, {&Upd7801::IN,            2,10,10,L0|L1},
	{&Upd7801::IN,            2,10,10,L0|L1}, {&Upd7801::IN,            2,10,10,L0|L1},
	{&Upd7801::IN,            2,10,10,L0|L1}, {&Upd7801::IN,            2,10,10,L0|L1},
	{&Upd7801::IN,            2,10,10,L0|L1}, {&Upd7801::IN,            2,10,10,L0|L1},
	{&Upd7801::IN,            2,10,10,L0|L1}, {&Upd7801::IN,            2,10,10,L0|L1},

	/* 0xC0 - 0xDF */
	{&Upd7801::MOV_A_PA,      2,10,10,L0|L1}, {&Upd7801::MOV_A_PB,      2,10,10,L0|L1},
	{&Upd7801::MOV_A_PC,      2,10,10,L0|L1}, {&Upd7801::MOV_A_MKL,     2,10,10,L0|L1},
	{&Upd7801::illegal2,      2, 8, 8,L0|L1}, {&Upd7801::illegal2,      2, 8, 8,L0|L1},
	{&Upd7801::illegal2,      2, 8, 8,L0|L1}, {&Upd7801::illegal2,      2, 8, 8,L0|L1},
	{&Upd7801::MOV_A_S,       2,10,10,L0|L1}, {&Upd7801::illegal2,      2, 8, 8,L0|L1},
	{&Upd7801::illegal2,      2, 8, 8,L0|L1}, {&Upd7801::illegal2,      2, 8, 8,L0|L1},
	{&Upd7801::illegal2,      2, 8, 8,L0|L1}, {&Upd7801::illegal2,      2, 8, 8,L0|L1},
	{&Upd7801::illegal2,      2, 8, 8,L0|L1}, {&Upd7801::illegal2,      2, 8, 8,L0|L1},

	{&Upd7801::illegal2,      2, 8, 8,L0|L1}, {&Upd7801::illegal2,      2, 8, 8,L0|L1},
	{&Upd7801::illegal2,      2, 8, 8,L0|L1}, {&Upd7801::illegal2,      2, 8, 8,L0|L1},
	{&Upd7801::illegal2,      2, 8, 8,L0|L1}, {&Upd7801::illegal2,      2, 8, 8,L0|L1},
	{&Upd7801::illegal2,      2, 8, 8,L0|L1}, {&Upd7801::illegal2,      2, 8, 8,L0|L1},
	{&Upd7801::illegal2,      2, 8, 8,L0|L1}, {&Upd7801::illegal2,      2, 8, 8,L0|L1},
	{&Upd7801::illegal2,      2, 8, 8,L0|L1}, {&Upd7801::illegal2,      2, 8, 8,L0|L1},
	{&Upd7801::illegal2,      2, 8, 8,L0|L1}, {&Upd7801::illegal2,      2, 8, 8,L0|L1},
	{&Upd7801::illegal2,      2, 8, 8,L0|L1}, {&Upd7801::illegal2,      2, 8, 8,L0|L1},

	/* 0xE0 - 0xFF */
	{&Upd7801::illegal2,      2, 8, 8,L0|L1}, {&Upd7801::illegal2,      2, 8, 8,L0|L1},
	{&Upd7801::illegal2,      2, 8, 8,L0|L1}, {&Upd7801::illegal2,      2, 8, 8,L0|L1},
	{&Upd7801::illegal2,      2, 8, 8,L0|L1}, {&Upd7801::illegal2,      2, 8, 8,L0|L1},
	{&Upd7801::illegal2,      2, 8, 8,L0|L1}, {&Upd7801::illegal2,      2, 8, 8,L0|L1},
	{&Upd7801::illegal2,      2, 8, 8,L0|L1}, {&Upd7801::illegal2,      2, 8, 8,L0|L1},
	{&Upd7801::illegal2,      2, 8, 8,L0|L1}, {&Upd7801::illegal2,      2, 8, 8,L0|L1},
	{&Upd7801::illegal2,      2, 8, 8,L0|L1}, {&Upd7801::illegal2,      2, 8, 8,L0|L1},
	{&Upd7801::illegal2,      2, 8, 8,L0|L1}, {&Upd7801::illegal2,      2, 8, 8,L0|L1},

	{&Upd7801::illegal2,      2, 8, 8,L0|L1}, {&Upd7801::illegal2,      2, 8, 8,L0|L1},
	{&Upd7801::illegal2,      2, 8, 8,L0|L1}, {&Upd7801::illegal2,      2, 8, 8,L0|L1},
	{&Upd7801::illegal2,      2, 8, 8,L0|L1}, {&Upd7801::illegal2,      2, 8, 8,L0|L1},
	{&Upd7801::illegal2,      2, 8, 8,L0|L1}, {&Upd7801::illegal2,      2, 8, 8,L0|L1},
	{&Upd7801::illegal2,      2, 8, 8,L0|L1}, {&Upd7801::illegal2,      2, 8, 8,L0|L1},
	{&Upd7801::illegal2,      2, 8, 8,L0|L1}, {&Upd7801::illegal2,      2, 8, 8,L0|L1},
	{&Upd7801::illegal2,      2, 8, 8,L0|L1}, {&Upd7801::illegal2,      2, 8, 8,L0|L1},
	{&Upd7801::illegal2,      2, 8, 8,L0|L1}, {&Upd7801::illegal2,      2, 8, 8,L0|L1}
};

const Upd7801::opcode_s Upd7801::s_op4D_7801[256] =
{
	/* 0x00 - 0x1F */
	{&Upd7801::OUT,           2,10,10,L0|L1}, {&Upd7801::OUT,           2,10,10,L0|L1},
	{&Upd7801::OUT,           2,10,10,L0|L1}, {&Upd7801::OUT,           2,10,10,L0|L1},
	{&Upd7801::OUT,           2,10,10,L0|L1}, {&Upd7801::OUT,           2,10,10,L0|L1},
	{&Upd7801::OUT,           2,10,10,L0|L1}, {&Upd7801::OUT,           2,10,10,L0|L1},
	{&Upd7801::OUT,           2,10,10,L0|L1}, {&Upd7801::OUT,           2,10,10,L0|L1},
	{&Upd7801::OUT,           2,10,10,L0|L1}, {&Upd7801::OUT,           2,10,10,L0|L1},
	{&Upd7801::OUT,           2,10,10,L0|L1}, {&Upd7801::OUT,           2,10,10,L0|L1},
	{&Upd7801::OUT,           2,10,10,L0|L1}, {&Upd7801::OUT,           2,10,10,L0|L1},

	{&Upd7801::OUT,           2,10,10,L0|L1}, {&Upd7801::OUT,           2,10,10,L0|L1},
	{&Upd7801::OUT,           2,10,10,L0|L1}, {&Upd7801::OUT,           2,10,10,L0|L1},
	{&Upd7801::OUT,           2,10,10,L0|L1}, {&Upd7801::OUT,           2,10,10,L0|L1},
	{&Upd7801::OUT,           2,10,10,L0|L1}, {&Upd7801::OUT,           2,10,10,L0|L1},
	{&Upd7801::OUT,           2,10,10,L0|L1}, {&Upd7801::OUT,           2,10,10,L0|L1},
	{&Upd7801::OUT,           2,10,10,L0|L1}, {&Upd7801::OUT,           2,10,10,L0|L1},
	{&Upd7801::OUT,           2,10,10,L0|L1}, {&Upd7801::OUT,           2,10,10,L0|L1},
	{&Upd7801::OUT,           2,10,10,L0|L1}, {&Upd7801::OUT,           2,10,10,L0|L1},

	/* 0x20 - 0x3F */
	{&Upd7801::OUT,           2,10,10,L0|L1}, {&Upd7801::OUT,           2,10,10,L0|L1},
	{&Upd7801::OUT,           2,10,10,L0|L1}, {&Upd7801::OUT,           2,10,10,L0|L1},
	{&Upd7801::OUT,           2,10,10,L0|L1}, {&Upd7801::OUT,           2,10,10,L0|L1},
	{&Upd7801::OUT,           2,10,10,L0|L1}, {&Upd7801::OUT,           2,10,10,L0|L1},
	{&Upd7801::OUT,           2,10,10,L0|L1}, {&Upd7801::OUT,           2,10,10,L0|L1},
	{&Upd7801::OUT,           2,10,10,L0|L1}, {&Upd7801::OUT,           2,10,10,L0|L1},
	{&Upd7801::OUT,           2,10,10,L0|L1}, {&Upd7801::OUT,           2,10,10,L0|L1},
	{&Upd7801::OUT,           2,10,10,L0|L1}, {&Upd7801::OUT,           2,10,10,L0|L1},

	{&Upd7801::OUT,           2,10,10,L0|L1}, {&Upd7801::OUT,           2,10,10,L0|L1},
	{&Upd7801::OUT,           2,10,10,L0|L1}, {&Upd7801::OUT,           2,10,10,L0|L1},
	{&Upd7801::OUT,           2,10,10,L0|L1}, {&Upd7801::OUT,           2,10,10,L0|L1},
	{&Upd7801::OUT,           2,10,10,L0|L1}, {&Upd7801::OUT,           2,10,10,L0|L1},
	{&Upd7801::OUT,           2,10,10,L0|L1}, {&Upd7801::OUT,           2,10,10,L0|L1},
	{&Upd7801::OUT,           2,10,10,L0|L1}, {&Upd7801::OUT,           2,10,10,L0|L1},
	{&Upd7801::OUT,           2,10,10,L0|L1}, {&Upd7801::OUT,           2,10,10,L0|L1},
	{&Upd7801::OUT,           2,10,10,L0|L1}, {&Upd7801::OUT,           2,10,10,L0|L1},

	/* 0x40 - 0x5F */
	{&Upd7801::OUT,           2,10,10,L0|L1}, {&Upd7801::OUT,           2,10,10,L0|L1},
	{&Upd7801::OUT,           2,10,10,L0|L1}, {&Upd7801::OUT,           2,10,10,L0|L1},
	{&Upd7801::OUT,           2,10,10,L0|L1}, {&Upd7801::OUT,           2,10,10,L0|L1},
	{&Upd7801::OUT,           2,10,10,L0|L1}, {&Upd7801::OUT,           2,10,10,L0|L1},
	{&Upd7801::OUT,           2,10,10,L0|L1}, {&Upd7801::OUT,           2,10,10,L0|L1},
	{&Upd7801::OUT,           2,10,10,L0|L1}, {&Upd7801::OUT,           2,10,10,L0|L1},
	{&Upd7801::OUT,           2,10,10,L0|L1}, {&Upd7801::OUT,           2,10,10,L0|L1},
	{&Upd7801::OUT,           2,10,10,L0|L1}, {&Upd7801::OUT,           2,10,10,L0|L1},

	{&Upd7801::OUT,           2,10,10,L0|L1}, {&Upd7801::OUT,           2,10,10,L0|L1},
	{&Upd7801::OUT,           2,10,10,L0|L1}, {&Upd7801::OUT,           2,10,10,L0|L1},
	{&Upd7801::OUT,           2,10,10,L0|L1}, {&Upd7801::OUT,           2,10,10,L0|L1},
	{&Upd7801::OUT,           2,10,10,L0|L1}, {&Upd7801::OUT,           2,10,10,L0|L1},
	{&Upd7801::OUT,           2,10,10,L0|L1}, {&Upd7801::OUT,           2,10,10,L0|L1},
	{&Upd7801::OUT,           2,10,10,L0|L1}, {&Upd7801::OUT,           2,10,10,L0|L1},
	{&Upd7801::OUT,           2,10,10,L0|L1}, {&Upd7801::OUT,           2,10,10,L0|L1},
	{&Upd7801::OUT,           2,10,10,L0|L1}, {&Upd7801::OUT,           2,10,10,L0|L1},

	/* 0x60 - 0x7F */
	{&Upd7801::OUT,           2,10,10,L0|L1}, {&Upd7801::OUT,           2,10,10,L0|L1},
	{&Upd7801::OUT,           2,10,10,L0|L1}, {&Upd7801::OUT,           2,10,10,L0|L1},
	{&Upd7801::OUT,           2,10,10,L0|L1}, {&Upd7801::OUT,           2,10,10,L0|L1},
	{&Upd7801::OUT,           2,10,10,L0|L1}, {&Upd7801::OUT,           2,10,10,L0|L1},
	{&Upd7801::OUT,           2,10,10,L0|L1}, {&Upd7801::OUT,           2,10,10,L0|L1},
	{&Upd7801::OUT,           2,10,10,L0|L1}, {&Upd7801::OUT,           2,10,10,L0|L1},
	{&Upd7801::OUT,           2,10,10,L0|L1}, {&Upd7801::OUT,           2,10,10,L0|L1},
	{&Upd7801::OUT,           2,10,10,L0|L1}, {&Upd7801::OUT,           2,10,10,L0|L1},

	{&Upd7801::OUT,           2,10,10,L0|L1}, {&Upd7801::OUT,           2,10,10,L0|L1},
	{&Upd7801::OUT,           2,10,10,L0|L1}, {&Upd7801::OUT,           2,10,10,L0|L1},
	{&Upd7801::OUT,           2,10,10,L0|L1}, {&Upd7801::OUT,           2,10,10,L0|L1},
	{&Upd7801::OUT,           2,10,10,L0|L1}, {&Upd7801::OUT,           2,10,10,L0|L1},
	{&Upd7801::OUT,           2,10,10,L0|L1}, {&Upd7801::OUT,           2,10,10,L0|L1},
	{&Upd7801::OUT,           2,10,10,L0|L1}, {&Upd7801::OUT,           2,10,10,L0|L1},
	{&Upd7801::OUT,           2,10,10,L0|L1}, {&Upd7801::OUT,           2,10,10,L0|L1},
	{&Upd7801::OUT,           2,10,10,L0|L1}, {&Upd7801::OUT,           2,10,10,L0|L1},

	/* 0x80 - 0x9F */
	{&Upd7801::OUT,           2,10,10,L0|L1}, {&Upd7801::OUT,           2,10,10,L0|L1},
	{&Upd7801::OUT,           2,10,10,L0|L1}, {&Upd7801::OUT,           2,10,10,L0|L1},
	{&Upd7801::OUT,           2,10,10,L0|L1}, {&Upd7801::OUT,           2,10,10,L0|L1},
	{&Upd7801::OUT,           2,10,10,L0|L1}, {&Upd7801::OUT,           2,10,10,L0|L1},
	{&Upd7801::OUT,           2,10,10,L0|L1}, {&Upd7801::OUT,           2,10,10,L0|L1},
	{&Upd7801::OUT,           2,10,10,L0|L1}, {&Upd7801::OUT,           2,10,10,L0|L1},
	{&Upd7801::OUT,           2,10,10,L0|L1}, {&Upd7801::OUT,           2,10,10,L0|L1},
	{&Upd7801::OUT,           2,10,10,L0|L1}, {&Upd7801::OUT,           2,10,10,L0|L1},

	{&Upd7801::OUT,           2,10,10,L0|L1}, {&Upd7801::OUT,           2,10,10,L0|L1},
	{&Upd7801::OUT,           2,10,10,L0|L1}, {&Upd7801::OUT,           2,10,10,L0|L1},
	{&Upd7801::OUT,           2,10,10,L0|L1}, {&Upd7801::OUT,           2,10,10,L0|L1},
	{&Upd7801::OUT,           2,10,10,L0|L1}, {&Upd7801::OUT,           2,10,10,L0|L1},
	{&Upd7801::OUT,           2,10,10,L0|L1}, {&Upd7801::OUT,           2,10,10,L0|L1},
	{&Upd7801::OUT,           2,10,10,L0|L1}, {&Upd7801::OUT,           2,10,10,L0|L1},
	{&Upd7801::OUT,           2,10,10,L0|L1}, {&Upd7801::OUT,           2,10,10,L0|L1},
	{&Upd7801::OUT,           2,10,10,L0|L1}, {&Upd7801::OUT,           2,10,10,L0|L1},

	/* 0xA0 - 0xBF */
	{&Upd7801::OUT,           2,10,10,L0|L1}, {&Upd7801::OUT,           2,10,10,L0|L1},
	{&Upd7801::OUT,           2,10,10,L0|L1}, {&Upd7801::OUT,           2,10,10,L0|L1},
	{&Upd7801::OUT,           2,10,10,L0|L1}, {&Upd7801::OUT,           2,10,10,L0|L1},
	{&Upd7801::OUT,           2,10,10,L0|L1}, {&Upd7801::OUT,           2,10,10,L0|L1},
	{&Upd7801::OUT,           2,10,10,L0|L1}, {&Upd7801::OUT,           2,10,10,L0|L1},
	{&Upd7801::OUT,           2,10,10,L0|L1}, {&Upd7801::OUT,           2,10,10,L0|L1},
	{&Upd7801::OUT,           2,10,10,L0|L1}, {&Upd7801::OUT,           2,10,10,L0|L1},
	{&Upd7801::OUT,           2,10,10,L0|L1}, {&Upd7801::OUT,           2,10,10,L0|L1},

	{&Upd7801::OUT,           2,10,10,L0|L1}, {&Upd7801::OUT,           2,10,10,L0|L1},
	{&Upd7801::OUT,           2,10,10,L0|L1}, {&Upd7801::OUT,           2,10,10,L0|L1},
	{&Upd7801::OUT,           2,10,10,L0|L1}, {&Upd7801::OUT,           2,10,10,L0|L1},
	{&Upd7801::OUT,           2,10,10,L0|L1}, {&Upd7801::OUT,           2,10,10,L0|L1},
	{&Upd7801::OUT,           2,10,10,L0|L1}, {&Upd7801::OUT,           2,10,10,L0|L1},
	{&Upd7801::OUT,           2,10,10,L0|L1}, {&Upd7801::OUT,           2,10,10,L0|L1},
	{&Upd7801::OUT,           2,10,10,L0|L1}, {&Upd7801::OUT,           2,10,10,L0|L1},
	{&Upd7801::OUT,           2,10,10,L0|L1}, {&Upd7801::OUT,           2,10,10,L0|L1},

	/* 0xC0 - 0xDF */
	{&Upd7801::MOV_PA_A,      2,10,10,L0|L1}, {&Upd7801::MOV_PB_A,      2,10,10,L0|L1},
	{&Upd7801::MOV_PC_A,      2,10,10,L0|L1}, {&Upd7801::MOV_MKL_A,     2,10,10,L0|L1},
	{&Upd7801::MOV_MB_A,      2,10,10,L0|L1}, {&Upd7801::MOV_MC_A_7801, 2,10,10,L0|L1},
	{&Upd7801::MOV_TM0_A,     2,10,10,L0|L1}, {&Upd7801::MOV_TM1_A,     2,10,10,L0|L1},
	{&Upd7801::MOV_S_A,       2,10,10,L0|L1}, {&Upd7801::illegal2,      2, 8, 8,L0|L1},
	{&Upd7801::illegal2,      2, 8, 8,L0|L1}, {&Upd7801::illegal2,      2, 8, 8,L0|L1},
	{&Upd7801::illegal2,      2, 8, 8,L0|L1}, {&Upd7801::illegal2,      2, 8, 8,L0|L1},
	{&Upd7801::illegal2,      2, 8, 8,L0|L1}, {&Upd7801::illegal2,      2, 8, 8,L0|L1},

	{&Upd7801::illegal2,      2, 8, 8,L0|L1}, {&Upd7801::illegal2,      2, 8, 8,L0|L1},
	{&Upd7801::illegal2,      2, 8, 8,L0|L1}, {&Upd7801::illegal2,      2, 8, 8,L0|L1},
	{&Upd7801::illegal2,      2, 8, 8,L0|L1}, {&Upd7801::illegal2,      2, 8, 8,L0|L1},
	{&Upd7801::illegal2,      2, 8, 8,L0|L1}, {&Upd7801::illegal2,      2, 8, 8,L0|L1},
	{&Upd7801::illegal2,      2, 8, 8,L0|L1}, {&Upd7801::illegal2,      2, 8, 8,L0|L1},
	{&Upd7801::illegal2,      2, 8, 8,L0|L1}, {&Upd7801::illegal2,      2, 8, 8,L0|L1},
	{&Upd7801::illegal2,      2, 8, 8,L0|L1}, {&Upd7801::illegal2,      2, 8, 8,L0|L1},
	{&Upd7801::illegal2,      2, 8, 8,L0|L1}, {&Upd7801::illegal2,      2, 8, 8,L0|L1},

	/* 0xE0 - 0xFF */
	{&Upd7801::illegal2,      2, 8, 8,L0|L1}, {&Upd7801::illegal2,      2, 8, 8,L0|L1},
	{&Upd7801::illegal2,      2, 8, 8,L0|L1}, {&Upd7801::illegal2,      2, 8, 8,L0|L1},
	{&Upd7801::illegal2,      2, 8, 8,L0|L1}, {&Upd7801::illegal2,      2, 8, 8,L0|L1},
	{&Upd7801::illegal2,      2, 8, 8,L0|L1}, {&Upd7801::illegal2,      2, 8, 8,L0|L1},
	{&Upd7801::illegal2,      2, 8, 8,L0|L1}, {&Upd7801::illegal2,      2, 8, 8,L0|L1},
	{&Upd7801::illegal2,      2, 8, 8,L0|L1}, {&Upd7801::illegal2,      2, 8, 8,L0|L1},
	{&Upd7801::illegal2,      2, 8, 8,L0|L1}, {&Upd7801::illegal2,      2, 8, 8,L0|L1},
	{&Upd7801::illegal2,      2, 8, 8,L0|L1}, {&Upd7801::illegal2,      2, 8, 8,L0|L1},

	{&Upd7801::illegal2,      2, 8, 8,L0|L1}, {&Upd7801::illegal2,      2, 8, 8,L0|L1},
	{&Upd7801::illegal2,      2, 8, 8,L0|L1}, {&Upd7801::illegal2,      2, 8, 8,L0|L1},
	{&Upd7801::illegal2,      2, 8, 8,L0|L1}, {&Upd7801::illegal2,      2, 8, 8,L0|L1},
	{&Upd7801::illegal2,      2, 8, 8,L0|L1}, {&Upd7801::illegal2,      2, 8, 8,L0|L1},
	{&Upd7801::illegal2,      2, 8, 8,L0|L1}, {&Upd7801::illegal2,      2, 8, 8,L0|L1},
	{&Upd7801::illegal2,      2, 8, 8,L0|L1}, {&Upd7801::illegal2,      2, 8, 8,L0|L1},
	{&Upd7801::illegal2,      2, 8, 8,L0|L1}, {&Upd7801::illegal2,      2, 8, 8,L0|L1},
	{&Upd7801::illegal2,      2, 8, 8,L0|L1}, {&Upd7801::illegal2,      2, 8, 8,L0|L1}
};

const Upd7801::opcode_s Upd7801::s_op60_7801[256] =
{
	/* 0x00 - 0x1F */
	{&Upd7801::illegal2,      2, 8, 8,L0|L1}, {&Upd7801::illegal2,      2, 8, 8,L0|L1},
	{&Upd7801::illegal2,      2, 8, 8,L0|L1}, {&Upd7801::illegal2,      2, 8, 8,L0|L1},
	{&Upd7801::illegal2,      2, 8, 8,L0|L1}, {&Upd7801::illegal2,      2, 8, 8,L0|L1},
	{&Upd7801::illegal2,      2, 8, 8,L0|L1}, {&Upd7801::illegal2,      2, 8, 8,L0|L1},
	{&Upd7801::ANA_V_A,       2, 8, 8,L0|L1}, {&Upd7801::ANA_A_A,       2, 8, 8,L0|L1},
	{&Upd7801::ANA_B_A,       2, 8, 8,L0|L1}, {&Upd7801::ANA_C_A,       2, 8, 8,L0|L1},
	{&Upd7801::ANA_D_A,       2, 8, 8,L0|L1}, {&Upd7801::ANA_E_A,       2, 8, 8,L0|L1},
	{&Upd7801::ANA_H_A,       2, 8, 8,L0|L1}, {&Upd7801::ANA_L_A,       2, 8, 8,L0|L1},

	{&Upd7801::XRA_V_A,       2, 8, 8,L0|L1}, {&Upd7801::XRA_A_A,       2, 8, 8,L0|L1},
	{&Upd7801::XRA_B_A,       2, 8, 8,L0|L1}, {&Upd7801::XRA_C_A,       2, 8, 8,L0|L1},
	{&Upd7801::XRA_D_A,       2, 8, 8,L0|L1}, {&Upd7801::XRA_E_A,       2, 8, 8,L0|L1},
	{&Upd7801::XRA_H_A,       2, 8, 8,L0|L1}, {&Upd7801::XRA_L_A,       2, 8, 8,L0|L1},
	{&Upd7801::ORA_V_A,       2, 8, 8,L0|L1}, {&Upd7801::ORA_A_A,       2, 8, 8,L0|L1},
	{&Upd7801::ORA_B_A,       2, 8, 8,L0|L1}, {&Upd7801::ORA_C_A,       2, 8, 8,L0|L1},
	{&Upd7801::ORA_D_A,       2, 8, 8,L0|L1}, {&Upd7801::ORA_E_A,       2, 8, 8,L0|L1},
	{&Upd7801::ORA_H_A,       2, 8, 8,L0|L1}, {&Upd7801::ORA_L_A,       2, 8, 8,L0|L1},

	/* 0x20 - 0x3F */
	{&Upd7801::ADDNC_V_A,     2, 8, 8,L0|L1}, {&Upd7801::ADDNC_A_A,     2, 8, 8,L0|L1},
	{&Upd7801::ADDNC_B_A,     2, 8, 8,L0|L1}, {&Upd7801::ADDNC_C_A,     2, 8, 8,L0|L1},
	{&Upd7801::ADDNC_D_A,     2, 8, 8,L0|L1}, {&Upd7801::ADDNC_E_A,     2, 8, 8,L0|L1},
	{&Upd7801::ADDNC_H_A,     2, 8, 8,L0|L1}, {&Upd7801::ADDNC_L_A,     2, 8, 8,L0|L1},
	{&Upd7801::GTA_V_A,       2, 8, 8,L0|L1}, {&Upd7801::GTA_A_A,       2, 8, 8,L0|L1},
	{&Upd7801::GTA_B_A,       2, 8, 8,L0|L1}, {&Upd7801::GTA_C_A,       2, 8, 8,L0|L1},
	{&Upd7801::GTA_D_A,       2, 8, 8,L0|L1}, {&Upd7801::GTA_E_A,       2, 8, 8,L0|L1},
	{&Upd7801::GTA_H_A,       2, 8, 8,L0|L1}, {&Upd7801::GTA_L_A,       2, 8, 8,L0|L1},

	{&Upd7801::SUBNB_V_A,     2, 8, 8,L0|L1}, {&Upd7801::SUBNB_A_A,     2, 8, 8,L0|L1},
	{&Upd7801::SUBNB_B_A,     2, 8, 8,L0|L1}, {&Upd7801::SUBNB_C_A,     2, 8, 8,L0|L1},
	{&Upd7801::SUBNB_D_A,     2, 8, 8,L0|L1}, {&Upd7801::SUBNB_E_A,     2, 8, 8,L0|L1},
	{&Upd7801::SUBNB_H_A,     2, 8, 8,L0|L1}, {&Upd7801::SUBNB_L_A,     2, 8, 8,L0|L1},
	{&Upd7801::LTA_V_A,       2, 8, 8,L0|L1}, {&Upd7801::LTA_A_A,       2, 8, 8,L0|L1},
	{&Upd7801::LTA_B_A,       2, 8, 8,L0|L1}, {&Upd7801::LTA_C_A,       2, 8, 8,L0|L1},
	{&Upd7801::LTA_D_A,       2, 8, 8,L0|L1}, {&Upd7801::LTA_E_A,       2, 8, 8,L0|L1},
	{&Upd7801::LTA_H_A,       2, 8, 8,L0|L1}, {&Upd7801::LTA_L_A,       2, 8, 8,L0|L1},

	/* 0x40 - 0x5F */
	{&Upd7801::ADD_V_A,       2, 8, 8,L0|L1}, {&Upd7801::ADD_A_A,       2, 8, 8,L0|L1},
	{&Upd7801::ADD_B_A,       2, 8, 8,L0|L1}, {&Upd7801::ADD_C_A,       2, 8, 8,L0|L1},
	{&Upd7801::ADD_D_A,       2, 8, 8,L0|L1}, {&Upd7801::ADD_E_A,       2, 8, 8,L0|L1},
	{&Upd7801::ADD_H_A,       2, 8, 8,L0|L1}, {&Upd7801::ADD_L_A,       2, 8, 8,L0|L1},
	{&Upd7801::illegal2,      2, 8, 8,L0|L1}, {&Upd7801::illegal2,      2, 8, 8,L0|L1},
	{&Upd7801::illegal2,      2, 8, 8,L0|L1}, {&Upd7801::illegal2,      2, 8, 8,L0|L1},
	{&Upd7801::illegal2,      2, 8, 8,L0|L1}, {&Upd7801::illegal2,      2, 8, 8,L0|L1},
	{&Upd7801::illegal2,      2, 8, 8,L0|L1}, {&Upd7801::illegal2,      2, 8, 8,L0|L1},

	{&Upd7801::ADC_V_A,       2, 8, 8,L0|L1}, {&Upd7801::ADC_A_A,       2, 8, 8,L0|L1},
	{&Upd7801::ADC_B_A,       2, 8, 8,L0|L1}, {&Upd7801::ADC_C_A,       2, 8, 8,L0|L1},
	{&Upd7801::ADC_D_A,       2, 8, 8,L0|L1}, {&Upd7801::ADC_E_A,       2, 8, 8,L0|L1},
	{&Upd7801::ADC_H_A,       2, 8, 8,L0|L1}, {&Upd7801::ADC_L_A,       2, 8, 8,L0|L1},
	{&Upd7801::illegal2,      2, 8, 8,L0|L1}, {&Upd7801::illegal2,      2, 8, 8,L0|L1},
	{&Upd7801::illegal2,      2, 8, 8,L0|L1}, {&Upd7801::illegal2,      2, 8, 8,L0|L1},
	{&Upd7801::illegal2,      2, 8, 8,L0|L1}, {&Upd7801::illegal2,      2, 8, 8,L0|L1},
	{&Upd7801::illegal2,      2, 8, 8,L0|L1}, {&Upd7801::illegal2,      2, 8, 8,L0|L1},

	/* 0x60 - 0x7F */
	{&Upd7801::SUB_V_A,       2, 8, 8,L0|L1}, {&Upd7801::SUB_A_A,       2, 8, 8,L0|L1},
	{&Upd7801::SUB_B_A,       2, 8, 8,L0|L1}, {&Upd7801::SUB_C_A,       2, 8, 8,L0|L1},
	{&Upd7801::SUB_D_A,       2, 8, 8,L0|L1}, {&Upd7801::SUB_E_A,       2, 8, 8,L0|L1},
	{&Upd7801::SUB_H_A,       2, 8, 8,L0|L1}, {&Upd7801::SUB_L_A,       2, 8, 8,L0|L1},
	{&Upd7801::NEA_V_A,       2, 8, 8,L0|L1}, {&Upd7801::NEA_A_A,       2, 8, 8,L0|L1},
	{&Upd7801::NEA_B_A,       2, 8, 8,L0|L1}, {&Upd7801::NEA_C_A,       2, 8, 8,L0|L1},
	{&Upd7801::NEA_D_A,       2, 8, 8,L0|L1}, {&Upd7801::NEA_E_A,       2, 8, 8,L0|L1},
	{&Upd7801::NEA_H_A,       2, 8, 8,L0|L1}, {&Upd7801::NEA_L_A,       2, 8, 8,L0|L1},

	{&Upd7801::SBB_V_A,       2, 8, 8,L0|L1}, {&Upd7801::SBB_A_A,       2, 8, 8,L0|L1},
	{&Upd7801::SBB_B_A,       2, 8, 8,L0|L1}, {&Upd7801::SBB_C_A,       2, 8, 8,L0|L1},
	{&Upd7801::SBB_D_A,       2, 8, 8,L0|L1}, {&Upd7801::SBB_E_A,       2, 8, 8,L0|L1},
	{&Upd7801::SBB_H_A,       2, 8, 8,L0|L1}, {&Upd7801::SBB_L_A,       2, 8, 8,L0|L1},
	{&Upd7801::EQA_V_A,       2, 8, 8,L0|L1}, {&Upd7801::EQA_A_A,       2, 8, 8,L0|L1},
	{&Upd7801::EQA_B_A,       2, 8, 8,L0|L1}, {&Upd7801::EQA_C_A,       2, 8, 8,L0|L1},
	{&Upd7801::EQA_D_A,       2, 8, 8,L0|L1}, {&Upd7801::EQA_E_A,       2, 8, 8,L0|L1},
	{&Upd7801::EQA_H_A,       2, 8, 8,L0|L1}, {&Upd7801::EQA_L_A,       2, 8, 8,L0|L1},

	/* 0x80 - 0x9F */
	{&Upd7801::illegal2,      2, 8, 8,L0|L1}, {&Upd7801::illegal2,      2, 8, 8,L0|L1},
	{&Upd7801::illegal2,      2, 8, 8,L0|L1}, {&Upd7801::illegal2,      2, 8, 8,L0|L1},
	{&Upd7801::illegal2,      2, 8, 8,L0|L1}, {&Upd7801::illegal2,      2, 8, 8,L0|L1},
	{&Upd7801::illegal2,      2, 8, 8,L0|L1}, {&Upd7801::illegal2,      2, 8, 8,L0|L1},
	{&Upd7801::ANA_A_V,       2, 8, 8,L0|L1}, {&Upd7801::ANA_A_A,       2, 8, 8,L0|L1},
	{&Upd7801::ANA_A_B,       2, 8, 8,L0|L1}, {&Upd7801::ANA_A_C,       2, 8, 8,L0|L1},
	{&Upd7801::ANA_A_D,       2, 8, 8,L0|L1}, {&Upd7801::ANA_A_E,       2, 8, 8,L0|L1},
	{&Upd7801::ANA_A_H,       2, 8, 8,L0|L1}, {&Upd7801::ANA_A_L,       2, 8, 8,L0|L1},

	{&Upd7801::XRA_A_V,       2, 8, 8,L0|L1}, {&Upd7801::XRA_A_A,       2, 8, 8,L0|L1},
	{&Upd7801::XRA_A_B,       2, 8, 8,L0|L1}, {&Upd7801::XRA_A_C,       2, 8, 8,L0|L1},
	{&Upd7801::XRA_A_D,       2, 8, 8,L0|L1}, {&Upd7801::XRA_A_E,       2, 8, 8,L0|L1},
	{&Upd7801::XRA_A_H,       2, 8, 8,L0|L1}, {&Upd7801::XRA_A_L,       2, 8, 8,L0|L1},
	{&Upd7801::ORA_A_V,       2, 8, 8,L0|L1}, {&Upd7801::ORA_A_A,       2, 8, 8,L0|L1},
	{&Upd7801::ORA_A_B,       2, 8, 8,L0|L1}, {&Upd7801::ORA_A_C,       2, 8, 8,L0|L1},
	{&Upd7801::ORA_A_D,       2, 8, 8,L0|L1}, {&Upd7801::ORA_A_E,       2, 8, 8,L0|L1},
	{&Upd7801::ORA_A_H,       2, 8, 8,L0|L1}, {&Upd7801::ORA_A_L,       2, 8, 8,L0|L1},

	/* 0xA0 - 0xBF */
	{&Upd7801::ADDNC_A_V,     2, 8, 8,L0|L1}, {&Upd7801::ADDNC_A_A,     2, 8, 8,L0|L1},
	{&Upd7801::ADDNC_A_B,     2, 8, 8,L0|L1}, {&Upd7801::ADDNC_A_C,     2, 8, 8,L0|L1},
	{&Upd7801::ADDNC_A_D,     2, 8, 8,L0|L1}, {&Upd7801::ADDNC_A_E,     2, 8, 8,L0|L1},
	{&Upd7801::ADDNC_A_H,     2, 8, 8,L0|L1}, {&Upd7801::ADDNC_A_L,     2, 8, 8,L0|L1},
	{&Upd7801::GTA_A_V,       2, 8, 8,L0|L1}, {&Upd7801::GTA_A_A,       2, 8, 8,L0|L1},
	{&Upd7801::GTA_A_B,       2, 8, 8,L0|L1}, {&Upd7801::GTA_A_C,       2, 8, 8,L0|L1},
	{&Upd7801::GTA_A_D,       2, 8, 8,L0|L1}, {&Upd7801::GTA_A_E,       2, 8, 8,L0|L1},
	{&Upd7801::GTA_A_H,       2, 8, 8,L0|L1}, {&Upd7801::GTA_A_L,       2, 8, 8,L0|L1},

	{&Upd7801::SUBNB_A_V,     2, 8, 8,L0|L1}, {&Upd7801::SUBNB_A_A,     2, 8, 8,L0|L1},
	{&Upd7801::SUBNB_A_B,     2, 8, 8,L0|L1}, {&Upd7801::SUBNB_A_C,     2, 8, 8,L0|L1},
	{&Upd7801::SUBNB_A_D,     2, 8, 8,L0|L1}, {&Upd7801::SUBNB_A_E,     2, 8, 8,L0|L1},
	{&Upd7801::SUBNB_A_H,     2, 8, 8,L0|L1}, {&Upd7801::SUBNB_A_L,     2, 8, 8,L0|L1},
	{&Upd7801::LTA_A_V,       2, 8, 8,L0|L1}, {&Upd7801::LTA_A_A,       2, 8, 8,L0|L1},
	{&Upd7801::LTA_A_B,       2, 8, 8,L0|L1}, {&Upd7801::LTA_A_C,       2, 8, 8,L0|L1},
	{&Upd7801::LTA_A_D,       2, 8, 8,L0|L1}, {&Upd7801::LTA_A_E,       2, 8, 8,L0|L1},
	{&Upd7801::LTA_A_H,       2, 8, 8,L0|L1}, {&Upd7801::LTA_A_L,       2, 8, 8,L0|L1},

	/* 0xC0 - 0xDF */
	{&Upd7801::ADD_A_V,       2, 8, 8,L0|L1}, {&Upd7801::ADD_A_A,       2, 8, 8,L0|L1},
	{&Upd7801::ADD_A_B,       2, 8, 8,L0|L1}, {&Upd7801::ADD_A_C,       2, 8, 8,L0|L1},
	{&Upd7801::ADD_A_D,       2, 8, 8,L0|L1}, {&Upd7801::ADD_A_E,       2, 8, 8,L0|L1},
	{&Upd7801::ADD_A_H,       2, 8, 8,L0|L1}, {&Upd7801::ADD_A_L,       2, 8, 8,L0|L1},
	{&Upd7801::ONA_A_V,       2, 8, 8,L0|L1}, {&Upd7801::ONA_A_A,       2, 8, 8,L0|L1},
	{&Upd7801::ONA_A_B,       2, 8, 8,L0|L1}, {&Upd7801::ONA_A_C,       2, 8, 8,L0|L1},
	{&Upd7801::ONA_A_D,       2, 8, 8,L0|L1}, {&Upd7801::ONA_A_E,       2, 8, 8,L0|L1},
	{&Upd7801::ONA_A_H,       2, 8, 8,L0|L1}, {&Upd7801::ONA_A_L,       2, 8, 8,L0|L1},

	{&Upd7801::ADC_A_V,       2, 8, 8,L0|L1}, {&Upd7801::ADC_A_A,       2, 8, 8,L0|L1},
	{&Upd7801::ADC_A_B,       2, 8, 8,L0|L1}, {&Upd7801::ADC_A_C,       2, 8, 8,L0|L1},
	{&Upd7801::ADC_A_D,       2, 8, 8,L0|L1}, {&Upd7801::ADC_A_E,       2, 8, 8,L0|L1},
	{&Upd7801::ADC_A_H,       2, 8, 8,L0|L1}, {&Upd7801::ADC_A_L,       2, 8, 8,L0|L1},
	{&Upd7801::OFFA_A_V,      2, 8, 8,L0|L1}, {&Upd7801::OFFA_A_A,      2, 8, 8,L0|L1},
	{&Upd7801::OFFA_A_B,      2, 8, 8,L0|L1}, {&Upd7801::OFFA_A_C,      2, 8, 8,L0|L1},
	{&Upd7801::OFFA_A_D,      2, 8, 8,L0|L1}, {&Upd7801::OFFA_A_E,      2, 8, 8,L0|L1},
	{&Upd7801::OFFA_A_H,      2, 8, 8,L0|L1}, {&Upd7801::OFFA_A_L,      2, 8, 8,L0|L1},

	/* 0xE0 - 0xFF */
	{&Upd7801::SUB_A_V,       2, 8, 8,L0|L1}, {&Upd7801::SUB_A_A,       2, 8, 8,L0|L1},
	{&Upd7801::SUB_A_B,       2, 8, 8,L0|L1}, {&Upd7801::SUB_A_C,       2, 8, 8,L0|L1},
	{&Upd7801::SUB_A_D,       2, 8, 8,L0|L1}, {&Upd7801::SUB_A_E,       2, 8, 8,L0|L1},
	{&Upd7801::SUB_A_H,       2, 8, 8,L0|L1}, {&Upd7801::SUB_A_L,       2, 8, 8,L0|L1},
	{&Upd7801::NEA_A_V,       2, 8, 8,L0|L1}, {&Upd7801::NEA_A_A,       2, 8, 8,L0|L1},
	{&Upd7801::NEA_A_B,       2, 8, 8,L0|L1}, {&Upd7801::NEA_A_C,       2, 8, 8,L0|L1},
	{&Upd7801::NEA_A_D,       2, 8, 8,L0|L1}, {&Upd7801::NEA_A_E,       2, 8, 8,L0|L1},
	{&Upd7801::NEA_A_H,       2, 8, 8,L0|L1}, {&Upd7801::NEA_A_L,       2, 8, 8,L0|L1},

	{&Upd7801::SBB_A_V,       2, 8, 8,L0|L1}, {&Upd7801::SBB_A_A,       2, 8, 8,L0|L1},
	{&Upd7801::SBB_A_B,       2, 8, 8,L0|L1}, {&Upd7801::SBB_A_C,       2, 8, 8,L0|L1},
	{&Upd7801::SBB_A_D,       2, 8, 8,L0|L1}, {&Upd7801::SBB_A_E,       2, 8, 8,L0|L1},
	{&Upd7801::SBB_A_H,       2, 8, 8,L0|L1}, {&Upd7801::SBB_A_L,       2, 8, 8,L0|L1},
	{&Upd7801::EQA_A_V,       2, 8, 8,L0|L1}, {&Upd7801::EQA_A_A,       2, 8, 8,L0|L1},
	{&Upd7801::EQA_A_B,       2, 8, 8,L0|L1}, {&Upd7801::EQA_A_C,       2, 8, 8,L0|L1},
	{&Upd7801::EQA_A_D,       2, 8, 8,L0|L1}, {&Upd7801::EQA_A_E,       2, 8, 8,L0|L1},
	{&Upd7801::EQA_A_H,       2, 8, 8,L0|L1}, {&Upd7801::EQA_A_L,       2, 8, 8,L0|L1}
};

const Upd7801::opcode_s Upd7801::s_op64_7801[256] =
{
	/* 0x00 - 0x1F */
	{&Upd7801::illegal2,      2, 8, 8,L0|L1}, {&Upd7801::illegal2,      2, 8, 8,L0|L1},
	{&Upd7801::illegal2,      2, 8, 8,L0|L1}, {&Upd7801::illegal2,      2, 8, 8,L0|L1},
	{&Upd7801::illegal2,      2, 8, 8,L0|L1}, {&Upd7801::illegal2,      2, 8, 8,L0|L1},
	{&Upd7801::illegal2,      2, 8, 8,L0|L1}, {&Upd7801::illegal2,      2, 8, 8,L0|L1},
	{&Upd7801::ANI_V_xx,      3,11,11,L0|L1}, {&Upd7801::ANI_A_xx,      3,11,11,L0|L1},
	{&Upd7801::ANI_B_xx,      3,11,11,L0|L1}, {&Upd7801::ANI_C_xx,      3,11,11,L0|L1},
	{&Upd7801::ANI_D_xx,      3,11,11,L0|L1}, {&Upd7801::ANI_E_xx,      3,11,11,L0|L1},
	{&Upd7801::ANI_H_xx,      3,11,11,L0|L1}, {&Upd7801::ANI_L_xx,      3,11,11,L0|L1},

	{&Upd7801::XRI_V_xx,      3,11,11,L0|L1}, {&Upd7801::XRI_A_xx,      3,11,11,L0|L1},
	{&Upd7801::XRI_B_xx,      3,11,11,L0|L1}, {&Upd7801::XRI_C_xx,      3,11,11,L0|L1},
	{&Upd7801::XRI_D_xx,      3,11,11,L0|L1}, {&Upd7801::XRI_E_xx,      3,11,11,L0|L1},
	{&Upd7801::XRI_H_xx,      3,11,11,L0|L1}, {&Upd7801::XRI_L_xx,      3,11,11,L0|L1},
	{&Upd7801::ORI_V_xx,      3,11,11,L0|L1}, {&Upd7801::ORI_A_xx,      3,11,11,L0|L1},
	{&Upd7801::ORI_B_xx,      3,11,11,L0|L1}, {&Upd7801::ORI_C_xx,      3,11,11,L0|L1},
	{&Upd7801::ORI_D_xx,      3,11,11,L0|L1}, {&Upd7801::ORI_E_xx,      3,11,11,L0|L1},
	{&Upd7801::ORI_H_xx,      3,11,11,L0|L1}, {&Upd7801::ORI_L_xx,      3,11,11,L0|L1},

	/* 0x20 - 0x3F */
	{&Upd7801::ADINC_V_xx,    3,11,11,L0|L1}, {&Upd7801::ADINC_A_xx,    3,11,11,L0|L1},
	{&Upd7801::ADINC_B_xx,    3,11,11,L0|L1}, {&Upd7801::ADINC_C_xx,    3,11,11,L0|L1},
	{&Upd7801::ADINC_D_xx,    3,11,11,L0|L1}, {&Upd7801::ADINC_E_xx,    3,11,11,L0|L1},
	{&Upd7801::ADINC_H_xx,    3,11,11,L0|L1}, {&Upd7801::ADINC_L_xx,    3,11,11,L0|L1},
	{&Upd7801::GTI_V_xx,      3,11,11,L0|L1}, {&Upd7801::GTI_A_xx,      3,11,11,L0|L1},
	{&Upd7801::GTI_B_xx,      3,11,11,L0|L1}, {&Upd7801::GTI_C_xx,      3,11,11,L0|L1},
	{&Upd7801::GTI_D_xx,      3,11,11,L0|L1}, {&Upd7801::GTI_E_xx,      3,11,11,L0|L1},
	{&Upd7801::GTI_H_xx,      3,11,11,L0|L1}, {&Upd7801::GTI_L_xx,      3,11,11,L0|L1},

	{&Upd7801::SUINB_V_xx,    3,11,11,L0|L1}, {&Upd7801::SUINB_A_xx,    3,11,11,L0|L1},
	{&Upd7801::SUINB_B_xx,    3,11,11,L0|L1}, {&Upd7801::SUINB_C_xx,    3,11,11,L0|L1},
	{&Upd7801::SUINB_D_xx,    3,11,11,L0|L1}, {&Upd7801::SUINB_E_xx,    3,11,11,L0|L1},
	{&Upd7801::SUINB_H_xx,    3,11,11,L0|L1}, {&Upd7801::SUINB_L_xx,    3,11,11,L0|L1},
	{&Upd7801::LTI_V_xx,      3,11,11,L0|L1}, {&Upd7801::LTI_A_xx,      3,11,11,L0|L1},
	{&Upd7801::LTI_B_xx,      3,11,11,L0|L1}, {&Upd7801::LTI_C_xx,      3,11,11,L0|L1},
	{&Upd7801::LTI_D_xx,      3,11,11,L0|L1}, {&Upd7801::LTI_E_xx,      3,11,11,L0|L1},
	{&Upd7801::LTI_H_xx,      3,11,11,L0|L1}, {&Upd7801::LTI_L_xx,      3,11,11,L0|L1},

	/* 0x40 - 0x5F */
	{&Upd7801::ADI_V_xx,      3,11,11,L0|L1}, {&Upd7801::ADI_A_xx,      3,11,11,L0|L1},
	{&Upd7801::ADI_B_xx,      3,11,11,L0|L1}, {&Upd7801::ADI_C_xx,      3,11,11,L0|L1},
	{&Upd7801::ADI_D_xx,      3,11,11,L0|L1}, {&Upd7801::ADI_E_xx,      3,11,11,L0|L1},
	{&Upd7801::ADI_H_xx,      3,11,11,L0|L1}, {&Upd7801::ADI_L_xx,      3,11,11,L0|L1},
	{&Upd7801::ONI_V_xx,      3,11,11,L0|L1}, {&Upd7801::ONI_A_xx,      3,11,11,L0|L1},
	{&Upd7801::ONI_B_xx,      3,11,11,L0|L1}, {&Upd7801::ONI_C_xx,      3,11,11,L0|L1},
	{&Upd7801::ONI_D_xx,      3,11,11,L0|L1}, {&Upd7801::ONI_E_xx,      3,11,11,L0|L1},
	{&Upd7801::ONI_H_xx,      3,11,11,L0|L1}, {&Upd7801::ONI_L_xx,      3,11,11,L0|L1},

	{&Upd7801::ACI_V_xx,      3,11,11,L0|L1}, {&Upd7801::ACI_A_xx,      3,11,11,L0|L1},
	{&Upd7801::ACI_B_xx,      3,11,11,L0|L1}, {&Upd7801::ACI_C_xx,      3,11,11,L0|L1},
	{&Upd7801::ACI_D_xx,      3,11,11,L0|L1}, {&Upd7801::ACI_E_xx,      3,11,11,L0|L1},
	{&Upd7801::ACI_H_xx,      3,11,11,L0|L1}, {&Upd7801::ACI_L_xx,      3,11,11,L0|L1},
	{&Upd7801::OFFI_V_xx,     3,11,11,L0|L1}, {&Upd7801::OFFI_A_xx,     3,11,11,L0|L1},
	{&Upd7801::OFFI_B_xx,     3,11,11,L0|L1}, {&Upd7801::OFFI_C_xx,     3,11,11,L0|L1},
	{&Upd7801::OFFI_D_xx,     3,11,11,L0|L1}, {&Upd7801::OFFI_E_xx,     3,11,11,L0|L1},
	{&Upd7801::OFFI_H_xx,     3,11,11,L0|L1}, {&Upd7801::OFFI_L_xx,     3,11,11,L0|L1},

	/* 0x60 - 0x7F */
	{&Upd7801::SUI_V_xx,      3,11,11,L0|L1}, {&Upd7801::SUI_A_xx,      3,11,11,L0|L1},
	{&Upd7801::SUI_B_xx,      3,11,11,L0|L1}, {&Upd7801::SUI_C_xx,      3,11,11,L0|L1},
	{&Upd7801::SUI_D_xx,      3,11,11,L0|L1}, {&Upd7801::SUI_E_xx,      3,11,11,L0|L1},
	{&Upd7801::SUI_H_xx,      3,11,11,L0|L1}, {&Upd7801::SUI_L_xx,      3,11,11,L0|L1},
	{&Upd7801::NEI_V_xx,      3,11,11,L0|L1}, {&Upd7801::NEI_A_xx,      3,11,11,L0|L1},
	{&Upd7801::NEI_B_xx,      3,11,11,L0|L1}, {&Upd7801::NEI_C_xx,      3,11,11,L0|L1},
	{&Upd7801::NEI_D_xx,      3,11,11,L0|L1}, {&Upd7801::NEI_E_xx,      3,11,11,L0|L1},
	{&Upd7801::NEI_H_xx,      3,11,11,L0|L1}, {&Upd7801::NEI_L_xx,      3,11,11,L0|L1},

	{&Upd7801::SBI_V_xx,      3,11,11,L0|L1}, {&Upd7801::SBI_A_xx,      3,11,11,L0|L1},
	{&Upd7801::SBI_B_xx,      3,11,11,L0|L1}, {&Upd7801::SBI_C_xx,      3,11,11,L0|L1},
	{&Upd7801::SBI_D_xx,      3,11,11,L0|L1}, {&Upd7801::SBI_E_xx,      3,11,11,L0|L1},
	{&Upd7801::SBI_H_xx,      3,11,11,L0|L1}, {&Upd7801::SBI_L_xx,      3,11,11,L0|L1},
	{&Upd7801::EQI_V_xx,      3,11,11,L0|L1}, {&Upd7801::EQI_A_xx,      3,11,11,L0|L1},
	{&Upd7801::EQI_B_xx,      3,11,11,L0|L1}, {&Upd7801::EQI_C_xx,      3,11,11,L0|L1},
	{&Upd7801::EQI_D_xx,      3,11,11,L0|L1}, {&Upd7801::EQI_E_xx,      3,11,11,L0|L1},
	{&Upd7801::EQI_H_xx,      3,11,11,L0|L1}, {&Upd7801::EQI_L_xx,      3,11,11,L0|L1},

	/* 0x80 - 0x9F */
	{&Upd7801::illegal2,      2, 8, 8,L0|L1}, {&Upd7801::illegal2,      2, 8, 8,L0|L1},
	{&Upd7801::illegal2,      2, 8, 8,L0|L1}, {&Upd7801::illegal2,      2, 8, 8,L0|L1},
	{&Upd7801::illegal2,      2, 8, 8,L0|L1}, {&Upd7801::illegal2,      2, 8, 8,L0|L1},
	{&Upd7801::illegal2,      2, 8, 8,L0|L1}, {&Upd7801::illegal2,      2, 8, 8,L0|L1},
	{&Upd7801::ANI_PA_xx,     3,17,17,L0|L1}, {&Upd7801::ANI_PB_xx,     3,17,17,L0|L1},
	{&Upd7801::ANI_PC_xx,     3,17,17,L0|L1}, {&Upd7801::ANI_MKL_xx,    3,17,17,L0|L1},
	{&Upd7801::illegal2,      2, 8, 8,L0|L1}, {&Upd7801::illegal2,      2, 8, 8,L0|L1},
	{&Upd7801::illegal2,      2, 8, 8,L0|L1}, {&Upd7801::illegal2,      2, 8, 8,L0|L1},

	{&Upd7801::XRI_PA_xx,     3,17,17,L0|L1}, {&Upd7801::XRI_PB_xx,     3,17,17,L0|L1},
	{&Upd7801::XRI_PC_xx,     3,17,17,L0|L1}, {&Upd7801::XRI_MKL_xx,    3,17,17,L0|L1},
	{&Upd7801::illegal2,      2, 8, 8,L0|L1}, {&Upd7801::illegal2,      2, 8, 8,L0|L1},
	{&Upd7801::illegal2,      2, 8, 8,L0|L1}, {&Upd7801::illegal2,      2, 8, 8,L0|L1},
	{&Upd7801::ORI_PA_xx,     3,17,17,L0|L1}, {&Upd7801::ORI_PB_xx,     3,17,17,L0|L1},
	{&Upd7801::ORI_PC_xx,     3,17,17,L0|L1}, {&Upd7801::ORI_MKL_xx,    3,17,17,L0|L1},
	{&Upd7801::illegal2,      2, 8, 8,L0|L1}, {&Upd7801::illegal2,      2, 8, 8,L0|L1},
	{&Upd7801::illegal2,      2, 8, 8,L0|L1}, {&Upd7801::illegal2,      2, 8, 8,L0|L1},

	/* 0xA0 - 0xBF */
	{&Upd7801::ADINC_PA_xx,   3,17,17,L0|L1}, {&Upd7801::ADINC_PB_xx,   3,17,17,L0|L1},
	{&Upd7801::ADINC_PC_xx,   3,17,17,L0|L1}, {&Upd7801::ADINC_MKL_xx,  3,17,17,L0|L1},
	{&Upd7801::illegal2,      2, 8, 8,L0|L1}, {&Upd7801::illegal2,      2, 8, 8,L0|L1},
	{&Upd7801::illegal2,      2, 8, 8,L0|L1}, {&Upd7801::illegal2,      2, 8, 8,L0|L1},
	{&Upd7801::GTI_PA_xx,     3,14,14,L0|L1}, {&Upd7801::GTI_PB_xx,     3,14,14,L0|L1},
	{&Upd7801::GTI_PC_xx,     3,14,14,L0|L1}, {&Upd7801::GTI_MKL_xx,    3,14,14,L0|L1},
	{&Upd7801::illegal2,      2, 8, 8,L0|L1}, {&Upd7801::illegal2,      2, 8, 8,L0|L1},
	{&Upd7801::illegal2,      2, 8, 8,L0|L1}, {&Upd7801::illegal2,      2, 8, 8,L0|L1},

	{&Upd7801::SUINB_PA_xx,   3,17,17,L0|L1}, {&Upd7801::SUINB_PB_xx,   3,17,17,L0|L1},
	{&Upd7801::SUINB_PC_xx,   3,17,17,L0|L1}, {&Upd7801::SUINB_MKL_xx,  3,17,17,L0|L1},
	{&Upd7801::illegal2,      2, 8, 8,L0|L1}, {&Upd7801::illegal2,      2, 8, 8,L0|L1},
	{&Upd7801::illegal2,      2, 8, 8,L0|L1}, {&Upd7801::illegal2,      2, 8, 8,L0|L1},
	{&Upd7801::LTI_PA_xx,     3,14,14,L0|L1}, {&Upd7801::LTI_PB_xx,     3,14,14,L0|L1},
	{&Upd7801::LTI_PC_xx,     3,14,14,L0|L1}, {&Upd7801::LTI_MKL_xx,    3,14,14,L0|L1},
	{&Upd7801::illegal2,      2, 8, 8,L0|L1}, {&Upd7801::illegal2,      2, 8, 8,L0|L1},
	{&Upd7801::illegal2,      2, 8, 8,L0|L1}, {&Upd7801::illegal2,      2, 8, 8,L0|L1},

	/* 0xC0 - 0xDF */
	{&Upd7801::ADI_PA_xx,     3,17,17,L0|L1}, {&Upd7801::ADI_PB_xx,     3,17,17,L0|L1},
	{&Upd7801::ADI_PC_xx,     3,17,17,L0|L1}, {&Upd7801::ADI_MKL_xx,    3,17,17,L0|L1},
	{&Upd7801::illegal2,      2, 8, 8,L0|L1}, {&Upd7801::illegal2,      2, 8, 8,L0|L1},
	{&Upd7801::illegal2,      2, 8, 8,L0|L1}, {&Upd7801::illegal2,      2, 8, 8,L0|L1},
	{&Upd7801::ONI_PA_xx,     3,14,14,L0|L1}, {&Upd7801::ONI_PB_xx,     3,14,14,L0|L1},
	{&Upd7801::ONI_PC_xx,     3,14,14,L0|L1}, {&Upd7801::ONI_MKL_xx,    3,14,14,L0|L1},
	{&Upd7801::illegal2,      2, 8, 8,L0|L1}, {&Upd7801::illegal2,      2, 8, 8,L0|L1},
	{&Upd7801::illegal2,      2, 8, 8,L0|L1}, {&Upd7801::illegal2,      2, 8, 8,L0|L1},

	{&Upd7801::ACI_PA_xx,     3,17,17,L0|L1}, {&Upd7801::ACI_PB_xx,     3,17,17,L0|L1},
	{&Upd7801::ACI_PC_xx,     3,17,17,L0|L1}, {&Upd7801::ACI_MKL_xx,    3,17,17,L0|L1},
	{&Upd7801::illegal2,      2, 8, 8,L0|L1}, {&Upd7801::illegal2,      2, 8, 8,L0|L1},
	{&Upd7801::illegal2,      2, 8, 8,L0|L1}, {&Upd7801::illegal2,      2, 8, 8,L0|L1},
	{&Upd7801::OFFI_PA_xx,    3,14,14,L0|L1}, {&Upd7801::OFFI_PB_xx,    3,14,14,L0|L1},
	{&Upd7801::OFFI_PC_xx,    3,14,14,L0|L1}, {&Upd7801::OFFI_MKL_xx,   3,14,14,L0|L1},
	{&Upd7801::illegal2,      2, 8, 8,L0|L1}, {&Upd7801::illegal2,      2, 8, 8,L0|L1},
	{&Upd7801::illegal2,      2, 8, 8,L0|L1}, {&Upd7801::illegal2,      2, 8, 8,L0|L1},

	/* 0xE0 - 0xFF */
	{&Upd7801::SUI_PA_xx,     3,17,17,L0|L1}, {&Upd7801::SUI_PB_xx,     3,17,17,L0|L1},
	{&Upd7801::SUI_PC_xx,     3,17,17,L0|L1}, {&Upd7801::SUI_MKL_xx,    3,17,17,L0|L1},
	{&Upd7801::illegal2,      2, 8, 8,L0|L1}, {&Upd7801::illegal2,      2, 8, 8,L0|L1},
	{&Upd7801::illegal2,      2, 8, 8,L0|L1}, {&Upd7801::illegal2,      2, 8, 8,L0|L1},
	{&Upd7801::NEI_PA_xx,     3,14,14,L0|L1}, {&Upd7801::NEI_PB_xx,     3,14,14,L0|L1},
	{&Upd7801::NEI_PC_xx,     3,14,14,L0|L1}, {&Upd7801::NEI_MKL_xx,    3,14,14,L0|L1},
	{&Upd7801::illegal2,      2, 8, 8,L0|L1}, {&Upd7801::illegal2,      2, 8, 8,L0|L1},
	{&Upd7801::illegal2,      2, 8, 8,L0|L1}, {&Upd7801::illegal2,      2, 8, 8,L0|L1},

	{&Upd7801::SBI_PA_xx,     3,17,17,L0|L1}, {&Upd7801::SBI_PB_xx,     3,17,17,L0|L1},
	{&Upd7801::SBI_PC_xx,     3,17,17,L0|L1}, {&Upd7801::SBI_MKL_xx,    3,17,17,L0|L1},
	{&Upd7801::illegal2,      2, 8, 8,L0|L1}, {&Upd7801::illegal2,      2, 8, 8,L0|L1},
	{&Upd7801::illegal2,      2, 8, 8,L0|L1}, {&Upd7801::illegal2,      2, 8, 8,L0|L1},
	{&Upd7801::EQI_PA_xx,     3,14,14,L0|L1}, {&Upd7801::EQI_PB_xx,     3,14,14,L0|L1},
	{&Upd7801::EQI_PC_xx,     3,14,14,L0|L1}, {&Upd7801::EQI_MKL_xx,    3,14,14,L0|L1},
	{&Upd7801::illegal2,      2, 8, 8,L0|L1}, {&Upd7801::illegal2,      2, 8, 8,L0|L1},
	{&Upd7801::illegal2,      2, 8, 8,L0|L1}, {&Upd7801::illegal2,      2, 8, 8,L0|L1}
};

const Upd7801::opcode_s Upd7801::s_op70_7801[256] =
{
	/* 0x00 - 0x1F */
	{&Upd7801::illegal2,      2, 8, 8,L0|L1}, {&Upd7801::illegal2,      2, 8, 8,L0|L1},
	{&Upd7801::illegal2,      2, 8, 8,L0|L1}, {&Upd7801::illegal2,      2, 8, 8,L0|L1},
	{&Upd7801::illegal2,      2, 8, 8,L0|L1}, {&Upd7801::illegal2,      2, 8, 8,L0|L1},
	{&Upd7801::illegal2,      2, 8, 8,L0|L1}, {&Upd7801::illegal2,      2, 8, 8,L0|L1},
	{&Upd7801::illegal2,      2, 8, 8,L0|L1}, {&Upd7801::illegal2,      2, 8, 8,L0|L1},
	{&Upd7801::illegal2,      2, 8, 8,L0|L1}, {&Upd7801::illegal2,      2, 8, 8,L0|L1},
	{&Upd7801::illegal2,      2, 8, 8,L0|L1}, {&Upd7801::illegal2,      2, 8, 8,L0|L1},
	{&Upd7801::SSPD_w,        4,20,20,L0|L1}, {&Upd7801::LSPD_w,        4,20,20,L0|L1},

	{&Upd7801::illegal2,      2, 8, 8,L0|L1}, {&Upd7801::illegal2,      2, 8, 8,L0|L1},
	{&Upd7801::illegal2,      2, 8, 8,L0|L1}, {&Upd7801::illegal2,      2, 8, 8,L0|L1},
	{&Upd7801::illegal2,      2, 8, 8,L0|L1}, {&Upd7801::illegal2,      2, 8, 8,L0|L1},
	{&Upd7801::illegal2,      2, 8, 8,L0|L1}, {&Upd7801::illegal2,      2, 8, 8,L0|L1},
	{&Upd7801::illegal2,      2, 8, 8,L0|L1}, {&Upd7801::illegal2,      2, 8, 8,L0|L1},
	{&Upd7801::illegal2,      2, 8, 8,L0|L1}, {&Upd7801::illegal2,      2, 8, 8,L0|L1},
	{&Upd7801::illegal2,      2, 8, 8,L0|L1}, {&Upd7801::illegal2,      2, 8, 8,L0|L1},
	{&Upd7801::SBCD_w,        4,20,20,L0|L1}, {&Upd7801::LBCD_w,        4,20,20,L0|L1},

	/* 0x20 - 0x3F */
	{&Upd7801::illegal2,      2, 8, 8,L0|L1}, {&Upd7801::illegal2,      2, 8, 8,L0|L1},
	{&Upd7801::illegal2,      2, 8, 8,L0|L1}, {&Upd7801::illegal2,      2, 8, 8,L0|L1},
	{&Upd7801::illegal2,      2, 8, 8,L0|L1}, {&Upd7801::illegal2,      2, 8, 8,L0|L1},
	{&Upd7801::illegal2,      2, 8, 8,L0|L1}, {&Upd7801::illegal2,      2, 8, 8,L0|L1},
	{&Upd7801::illegal2,      2, 8, 8,L0|L1}, {&Upd7801::illegal2,      2, 8, 8,L0|L1},
	{&Upd7801::illegal2,      2, 8, 8,L0|L1}, {&Upd7801::illegal2,      2, 8, 8,L0|L1},
	{&Upd7801::illegal2,      2, 8, 8,L0|L1}, {&Upd7801::illegal2,      2, 8, 8,L0|L1},
	{&Upd7801::SDED_w,        4,20,20,L0|L1}, {&Upd7801::LDED_w,        4,20,20,L0|L1},

	{&Upd7801::illegal2,      2, 8, 8,L0|L1}, {&Upd7801::illegal2,      2, 8, 8,L0|L1},
	{&Upd7801::illegal2,      2, 8, 8,L0|L1}, {&Upd7801::illegal2,      2, 8, 8,L0|L1},
	{&Upd7801::illegal2,      2, 8, 8,L0|L1}, {&Upd7801::illegal2,      2, 8, 8,L0|L1},
	{&Upd7801::illegal2,      2, 8, 8,L0|L1}, {&Upd7801::illegal2,      2, 8, 8,L0|L1},
	{&Upd7801::illegal2,      2, 8, 8,L0|L1}, {&Upd7801::illegal2,      2, 8, 8,L0|L1},
	{&Upd7801::illegal2,      2, 8, 8,L0|L1}, {&Upd7801::illegal2,      2, 8, 8,L0|L1},
	{&Upd7801::illegal2,      2, 8, 8,L0|L1}, {&Upd7801::illegal2,      2, 8, 8,L0|L1},
	{&Upd7801::SHLD_w,        4,20,20,L0|L1}, {&Upd7801::LHLD_w,        4,20,20,L0|L1},

	/* 0x40 - 0x5F */
	{&Upd7801::illegal2,      2, 8, 8,L0|L1}, {&Upd7801::illegal2,      2, 8, 8,L0|L1},
	{&Upd7801::illegal2,      2, 8, 8,L0|L1}, {&Upd7801::illegal2,      2, 8, 8,L0|L1},
	{&Upd7801::illegal2,      2, 8, 8,L0|L1}, {&Upd7801::illegal2,      2, 8, 8,L0|L1},
	{&Upd7801::illegal2,      2, 8, 8,L0|L1}, {&Upd7801::illegal2,      2, 8, 8,L0|L1},
	{&Upd7801::illegal2,      2, 8, 8,L0|L1}, {&Upd7801::illegal2,      2, 8, 8,L0|L1},
	{&Upd7801::illegal2,      2, 8, 8,L0|L1}, {&Upd7801::illegal2,      2, 8, 8,L0|L1},
	{&Upd7801::illegal2,      2, 8, 8,L0|L1}, {&Upd7801::illegal2,      2, 8, 8,L0|L1},
	{&Upd7801::illegal2,      2, 8, 8,L0|L1}, {&Upd7801::illegal2,      2, 8, 8,L0|L1},

	{&Upd7801::illegal2,      2, 8, 8,L0|L1}, {&Upd7801::illegal2,      2, 8, 8,L0|L1},
	{&Upd7801::illegal2,      2, 8, 8,L0|L1}, {&Upd7801::illegal2,      2, 8, 8,L0|L1},
	{&Upd7801::illegal2,      2, 8, 8,L0|L1}, {&Upd7801::illegal2,      2, 8, 8,L0|L1},
	{&Upd7801::illegal2,      2, 8, 8,L0|L1}, {&Upd7801::illegal2,      2, 8, 8,L0|L1},
	{&Upd7801::illegal2,      2, 8, 8,L0|L1}, {&Upd7801::illegal2,      2, 8, 8,L0|L1},
	{&Upd7801::illegal2,      2, 8, 8,L0|L1}, {&Upd7801::illegal2,      2, 8, 8,L0|L1},
	{&Upd7801::illegal2,      2, 8, 8,L0|L1}, {&Upd7801::illegal2,      2, 8, 8,L0|L1},
	{&Upd7801::illegal2,      2, 8, 8,L0|L1}, {&Upd7801::illegal2,      2, 8, 8,L0|L1},

	/* 0x60 - 0x7F */
	{&Upd7801::illegal2,      2, 8, 8,L0|L1}, {&Upd7801::illegal2,      2, 8, 8,L0|L1},
	{&Upd7801::illegal2,      2, 8, 8,L0|L1}, {&Upd7801::illegal2,      2, 8, 8,L0|L1},
	{&Upd7801::illegal2,      2, 8, 8,L0|L1}, {&Upd7801::illegal2,      2, 8, 8,L0|L1},
	{&Upd7801::illegal2,      2, 8, 8,L0|L1}, {&Upd7801::illegal2,      2, 8, 8,L0|L1},
	{&Upd7801::MOV_V_w,       4,17,17,L0|L1}, {&Upd7801::MOV_A_w,       4,17,17,L0|L1},
	{&Upd7801::MOV_B_w,       4,17,17,L0|L1}, {&Upd7801::MOV_C_w,       4,17,17,L0|L1},
	{&Upd7801::MOV_D_w,       4,17,17,L0|L1}, {&Upd7801::MOV_E_w,       4,17,17,L0|L1},
	{&Upd7801::MOV_H_w,       4,17,17,L0|L1}, {&Upd7801::MOV_L_w,       4,17,17,L0|L1},

	{&Upd7801::illegal2,      2, 8, 8,L0|L1}, {&Upd7801::illegal2,      2, 8, 8,L0|L1},
	{&Upd7801::illegal2,      2, 8, 8,L0|L1}, {&Upd7801::illegal2,      2, 8, 8,L0|L1},
	{&Upd7801::illegal2,      2, 8, 8,L0|L1}, {&Upd7801::illegal2,      2, 8, 8,L0|L1},
	{&Upd7801::illegal2,      2, 8, 8,L0|L1}, {&Upd7801::illegal2,      2, 8, 8,L0|L1},
	{&Upd7801::MOV_w_V,       4,17,17,L0|L1}, {&Upd7801::MOV_w_A,       4,17,17,L0|L1},
	{&Upd7801::MOV_w_B,       4,17,17,L0|L1}, {&Upd7801::MOV_w_C,       4,17,17,L0|L1},
	{&Upd7801::MOV_w_D,       4,17,17,L0|L1}, {&Upd7801::MOV_w_E,       4,17,17,L0|L1},
	{&Upd7801::MOV_w_H,       4,17,17,L0|L1}, {&Upd7801::MOV_w_L,       4,17,17,L0|L1},

	/* 0x80 - 0x9F */
	{&Upd7801::illegal2,      2, 8, 8,L0|L1}, {&Upd7801::illegal2,      2, 8, 8,L0|L1},
	{&Upd7801::illegal2,      2, 8, 8,L0|L1}, {&Upd7801::illegal2,      2, 8, 8,L0|L1},
	{&Upd7801::illegal2,      2, 8, 8,L0|L1}, {&Upd7801::illegal2,      2, 8, 8,L0|L1},
	{&Upd7801::illegal2,      2, 8, 8,L0|L1}, {&Upd7801::illegal2,      2, 8, 8,L0|L1},
	{&Upd7801::illegal2,      2, 8, 8,L0|L1}, {&Upd7801::ANAX_B,        2,11,11,L0|L1},
	{&Upd7801::ANAX_D,        2,11,11,L0|L1}, {&Upd7801::ANAX_H,        2,11,11,L0|L1},
	{&Upd7801::ANAX_Dp,       2,11,11,L0|L1}, {&Upd7801::ANAX_Hp,       2,11,11,L0|L1},
	{&Upd7801::ANAX_Dm,       2,11,11,L0|L1}, {&Upd7801::ANAX_Hm,       2,11,11,L0|L1},

	{&Upd7801::illegal2,      2, 8, 8,L0|L1}, {&Upd7801::XRAX_B,        2,11,11,L0|L1},
	{&Upd7801::XRAX_D,        2,11,11,L0|L1}, {&Upd7801::XRAX_H,        2,11,11,L0|L1},
	{&Upd7801::XRAX_Dp,       2,11,11,L0|L1}, {&Upd7801::XRAX_Hp,       2,11,11,L0|L1},
	{&Upd7801::XRAX_Dm,       2,11,11,L0|L1}, {&Upd7801::XRAX_Hm,       2,11,11,L0|L1},
	{&Upd7801::illegal2,      2, 8, 8,L0|L1}, {&Upd7801::ORAX_B,        2,11,11,L0|L1},
	{&Upd7801::ORAX_D,        2,11,11,L0|L1}, {&Upd7801::ORAX_H,        2,11,11,L0|L1},
	{&Upd7801::ORAX_Dp,       2,11,11,L0|L1}, {&Upd7801::ORAX_Hp,       2,11,11,L0|L1},
	{&Upd7801::ORAX_Dm,       2,11,11,L0|L1}, {&Upd7801::ORAX_Hm,       2,11,11,L0|L1},

	/* 0xA0 - 0xBF */
	{&Upd7801::illegal2,      2, 8, 8,L0|L1}, {&Upd7801::ADDNCX_B,      2,11,11,L0|L1},
	{&Upd7801::ADDNCX_D,      2,11,11,L0|L1}, {&Upd7801::ADDNCX_H,      2,11,11,L0|L1},
	{&Upd7801::ADDNCX_Dp,     2,11,11,L0|L1}, {&Upd7801::ADDNCX_Hp,     2,11,11,L0|L1},
	{&Upd7801::ADDNCX_Dm,     2,11,11,L0|L1}, {&Upd7801::ADDNCX_Hm,     2,11,11,L0|L1},
	{&Upd7801::illegal2,      2, 8, 8,L0|L1}, {&Upd7801::GTAX_B,        2,11,11,L0|L1},
	{&Upd7801::GTAX_D,        2,11,11,L0|L1}, {&Upd7801::GTAX_H,        2,11,11,L0|L1},
	{&Upd7801::GTAX_Dp,       2,11,11,L0|L1}, {&Upd7801::GTAX_Hp,       2,11,11,L0|L1},
	{&Upd7801::GTAX_Dm,       2,11,11,L0|L1}, {&Upd7801::GTAX_Hm,       2,11,11,L0|L1},

	{&Upd7801::illegal2,      2, 8, 8,L0|L1}, {&Upd7801::SUBNBX_B,      2,11,11,L0|L1},
	{&Upd7801::SUBNBX_D,      2,11,11,L0|L1}, {&Upd7801::SUBNBX_H,      2,11,11,L0|L1},
	{&Upd7801::SUBNBX_Dp,     2,11,11,L0|L1}, {&Upd7801::SUBNBX_Hp,     2,11,11,L0|L1},
	{&Upd7801::SUBNBX_Dm,     2,11,11,L0|L1}, {&Upd7801::SUBNBX_Hm,     2,11,11,L0|L1},
	{&Upd7801::illegal2,      2, 8, 8,L0|L1}, {&Upd7801::LTAX_B,        2,11,11,L0|L1},
	{&Upd7801::LTAX_D,        2,11,11,L0|L1}, {&Upd7801::LTAX_H,        2,11,11,L0|L1},
	{&Upd7801::LTAX_Dp,       2,11,11,L0|L1}, {&Upd7801::LTAX_Hp,       2,11,11,L0|L1},
	{&Upd7801::LTAX_Dm,       2,11,11,L0|L1}, {&Upd7801::LTAX_Hm,       2,11,11,L0|L1},

	/* 0xC0 - 0xDF */
	{&Upd7801::illegal2,      2, 8, 8,L0|L1}, {&Upd7801::ADDX_B,        2,11,11,L0|L1},
	{&Upd7801::ADDX_D,        2,11,11,L0|L1}, {&Upd7801::ADDX_H,        2,11,11,L0|L1},
	{&Upd7801::ADDX_Dp,       2,11,11,L0|L1}, {&Upd7801::ADDX_Hp,       2,11,11,L0|L1},
	{&Upd7801::ADDX_Dm,       2,11,11,L0|L1}, {&Upd7801::ADDX_Hm,       2,11,11,L0|L1},
	{&Upd7801::illegal2,      2, 8, 8,L0|L1}, {&Upd7801::ONAX_B,        2,11,11,L0|L1},
	{&Upd7801::ONAX_D,        2,11,11,L0|L1}, {&Upd7801::ONAX_H,        2,11,11,L0|L1},
	{&Upd7801::ONAX_Dp,       2,11,11,L0|L1}, {&Upd7801::ONAX_Hp,       2,11,11,L0|L1},
	{&Upd7801::ONAX_Dm,       2,11,11,L0|L1}, {&Upd7801::ONAX_Hm,       2,11,11,L0|L1},

	{&Upd7801::illegal2,      2, 8, 8,L0|L1}, {&Upd7801::ADCX_B,        2,11,11,L0|L1},
	{&Upd7801::ADCX_D,        2,11,11,L0|L1}, {&Upd7801::ADCX_H,        2,11,11,L0|L1},
	{&Upd7801::ADCX_Dp,       2,11,11,L0|L1}, {&Upd7801::ADCX_Hp,       2,11,11,L0|L1},
	{&Upd7801::ADCX_Dm,       2,11,11,L0|L1}, {&Upd7801::ADCX_Hm,       2,11,11,L0|L1},
	{&Upd7801::illegal2,      2, 8, 8,L0|L1}, {&Upd7801::OFFAX_B,       2,11,11,L0|L1},
	{&Upd7801::OFFAX_D,       2,11,11,L0|L1}, {&Upd7801::OFFAX_H,       2,11,11,L0|L1},
	{&Upd7801::OFFAX_Dp,      2,11,11,L0|L1}, {&Upd7801::OFFAX_Hp,      2,11,11,L0|L1},
	{&Upd7801::OFFAX_Dm,      2,11,11,L0|L1}, {&Upd7801::OFFAX_Hm,      2,11,11,L0|L1},

	/* 0xE0 - 0xFF */
	{&Upd7801::illegal2,      2, 8, 8,L0|L1}, {&Upd7801::SUBX_B,        2,11,11,L0|L1},
	{&Upd7801::SUBX_D,        2,11,11,L0|L1}, {&Upd7801::SUBX_H,        2,11,11,L0|L1},
	{&Upd7801::SUBX_Dp,       2,11,11,L0|L1}, {&Upd7801::SUBX_Hp,       2,11,11,L0|L1},
	{&Upd7801::SUBX_Dm,       2,11,11,L0|L1}, {&Upd7801::SUBX_Hm,       2,11,11,L0|L1},
	{&Upd7801::illegal2,      2, 8, 8,L0|L1}, {&Upd7801::NEAX_B,        2,11,11,L0|L1},
	{&Upd7801::NEAX_D,        2,11,11,L0|L1}, {&Upd7801::NEAX_H,        2,11,11,L0|L1},
	{&Upd7801::NEAX_Dp,       2,11,11,L0|L1}, {&Upd7801::NEAX_Hp,       2,11,11,L0|L1},
	{&Upd7801::NEAX_Dm,       2,11,11,L0|L1}, {&Upd7801::NEAX_Hm,       2,11,11,L0|L1},

	{&Upd7801::illegal2,      2, 8, 8,L0|L1}, {&Upd7801::SBBX_B,        2,11,11,L0|L1},
	{&Upd7801::SBBX_D,        2,11,11,L0|L1}, {&Upd7801::SBBX_H,        2,11,11,L0|L1},
	{&Upd7801::SBBX_Dp,       2,11,11,L0|L1}, {&Upd7801::SBBX_Hp,       2,11,11,L0|L1},
	{&Upd7801::SBBX_Dm,       2,11,11,L0|L1}, {&Upd7801::SBBX_Hm,       2,11,11,L0|L1},
	{&Upd7801::illegal2,      2, 8, 8,L0|L1}, {&Upd7801::EQAX_B,        2,11,11,L0|L1},
	{&Upd7801::EQAX_D,        2,11,11,L0|L1}, {&Upd7801::EQAX_H,        2,11,11,L0|L1},
	{&Upd7801::EQAX_Dp,       2,11,11,L0|L1}, {&Upd7801::EQAX_Hp,       2,11,11,L0|L1},
	{&Upd7801::EQAX_Dm,       2,11,11,L0|L1}, {&Upd7801::EQAX_Hm,       2,11,11,L0|L1}
};

const Upd7801::opcode_s Upd7801::s_op74_7801[256] =
{
	/* 0x00 - 0x1F */
	{&Upd7801::illegal2,      2, 8, 8,L0|L1}, {&Upd7801::illegal2,      2, 8, 8,L0|L1},
	{&Upd7801::illegal2,      2, 8, 8,L0|L1}, {&Upd7801::illegal2,      2, 8, 8,L0|L1},
	{&Upd7801::illegal2,      2, 8, 8,L0|L1}, {&Upd7801::illegal2,      2, 8, 8,L0|L1},
	{&Upd7801::illegal2,      2, 8, 8,L0|L1}, {&Upd7801::illegal2,      2, 8, 8,L0|L1},
	{&Upd7801::illegal2,      2, 8, 8,L0|L1}, {&Upd7801::illegal2,      2, 8, 8,L0|L1},
	{&Upd7801::illegal2,      2, 8, 8,L0|L1}, {&Upd7801::illegal2,      2, 8, 8,L0|L1},
	{&Upd7801::illegal2,      2, 8, 8,L0|L1}, {&Upd7801::illegal2,      2, 8, 8,L0|L1},
	{&Upd7801::illegal2,      2, 8, 8,L0|L1}, {&Upd7801::illegal2,      2, 8, 8,L0|L1},

	{&Upd7801::illegal2,      2, 8, 8,L0|L1}, {&Upd7801::illegal2,      2, 8, 8,L0|L1},
	{&Upd7801::illegal2,      2, 8, 8,L0|L1}, {&Upd7801::illegal2,      2, 8, 8,L0|L1},
	{&Upd7801::illegal2,      2, 8, 8,L0|L1}, {&Upd7801::illegal2,      2, 8, 8,L0|L1},
	{&Upd7801::illegal2,      2, 8, 8,L0|L1}, {&Upd7801::illegal2,      2, 8, 8,L0|L1},
	{&Upd7801::illegal2,      2, 8, 8,L0|L1}, {&Upd7801::illegal2,      2, 8, 8,L0|L1},
	{&Upd7801::illegal2,      2, 8, 8,L0|L1}, {&Upd7801::illegal2,      2, 8, 8,L0|L1},
	{&Upd7801::illegal2,      2, 8, 8,L0|L1}, {&Upd7801::illegal2,      2, 8, 8,L0|L1},
	{&Upd7801::illegal2,      2, 8, 8,L0|L1}, {&Upd7801::illegal2,      2, 8, 8,L0|L1},

	/* 0x20 - 0x3F */
	{&Upd7801::illegal2,      2, 8, 8,L0|L1}, {&Upd7801::illegal2,      2, 8, 8,L0|L1},
	{&Upd7801::illegal2,      2, 8, 8,L0|L1}, {&Upd7801::illegal2,      2, 8, 8,L0|L1},
	{&Upd7801::illegal2,      2, 8, 8,L0|L1}, {&Upd7801::illegal2,      2, 8, 8,L0|L1},
	{&Upd7801::illegal2,      2, 8, 8,L0|L1}, {&Upd7801::illegal2,      2, 8, 8,L0|L1},
	{&Upd7801::illegal2,      2, 8, 8,L0|L1}, {&Upd7801::illegal2,      2, 8, 8,L0|L1},
	{&Upd7801::illegal2,      2, 8, 8,L0|L1}, {&Upd7801::illegal2,      2, 8, 8,L0|L1},
	{&Upd7801::illegal2,      2, 8, 8,L0|L1}, {&Upd7801::illegal2,      2, 8, 8,L0|L1},
	{&Upd7801::illegal2,      2, 8, 8,L0|L1}, {&Upd7801::illegal2,      2, 8, 8,L0|L1},

	{&Upd7801::illegal2,      2, 8, 8,L0|L1}, {&Upd7801::illegal2,      2, 8, 8,L0|L1},
	{&Upd7801::illegal2,      2, 8, 8,L0|L1}, {&Upd7801::illegal2,      2, 8, 8,L0|L1},
	{&Upd7801::illegal2,      2, 8, 8,L0|L1}, {&Upd7801::illegal2,      2, 8, 8,L0|L1},
	{&Upd7801::illegal2,      2, 8, 8,L0|L1}, {&Upd7801::illegal2,      2, 8, 8,L0|L1},
	{&Upd7801::illegal2,      2, 8, 8,L0|L1}, {&Upd7801::illegal2,      2, 8, 8,L0|L1},
	{&Upd7801::illegal2,      2, 8, 8,L0|L1}, {&Upd7801::illegal2,      2, 8, 8,L0|L1},
	{&Upd7801::illegal2,      2, 8, 8,L0|L1}, {&Upd7801::illegal2,      2, 8, 8,L0|L1},
	{&Upd7801::illegal2,      2, 8, 8,L0|L1}, {&Upd7801::illegal2,      2, 8, 8,L0|L1},

	/* 0x40 - 0x5F */
	{&Upd7801::illegal2,      2, 8, 8,L0|L1}, {&Upd7801::illegal2,      2, 8, 8,L0|L1},
	{&Upd7801::illegal2,      2, 8, 8,L0|L1}, {&Upd7801::illegal2,      2, 8, 8,L0|L1},
	{&Upd7801::illegal2,      2, 8, 8,L0|L1}, {&Upd7801::illegal2,      2, 8, 8,L0|L1},
	{&Upd7801::illegal2,      2, 8, 8,L0|L1}, {&Upd7801::illegal2,      2, 8, 8,L0|L1},
	{&Upd7801::illegal2,      2, 8, 8,L0|L1}, {&Upd7801::illegal2,      2, 8, 8,L0|L1},
	{&Upd7801::illegal2,      2, 8, 8,L0|L1}, {&Upd7801::illegal2,      2, 8, 8,L0|L1},
	{&Upd7801::illegal2,      2, 8, 8,L0|L1}, {&Upd7801::illegal2,      2, 8, 8,L0|L1},
	{&Upd7801::illegal2,      2, 8, 8,L0|L1}, {&Upd7801::illegal2,      2, 8, 8,L0|L1},

	{&Upd7801::illegal2,      2, 8, 8,L0|L1}, {&Upd7801::illegal2,      2, 8, 8,L0|L1},
	{&Upd7801::illegal2,      2, 8, 8,L0|L1}, {&Upd7801::illegal2,      2, 8, 8,L0|L1},
	{&Upd7801::illegal2,      2, 8, 8,L0|L1}, {&Upd7801::illegal2,      2, 8, 8,L0|L1},
	{&Upd7801::illegal2,      2, 8, 8,L0|L1}, {&Upd7801::illegal2,      2, 8, 8,L0|L1},
	{&Upd7801::illegal2,      2, 8, 8,L0|L1}, {&Upd7801::illegal2,      2, 8, 8,L0|L1},
	{&Upd7801::illegal2,      2, 8, 8,L0|L1}, {&Upd7801::illegal2,      2, 8, 8,L0|L1},
	{&Upd7801::illegal2,      2, 8, 8,L0|L1}, {&Upd7801::illegal2,      2, 8, 8,L0|L1},
	{&Upd7801::illegal2,      2, 8, 8,L0|L1}, {&Upd7801::illegal2,      2, 8, 8,L0|L1},

	/* 0x60 - 0x7F */
	{&Upd7801::illegal2,      2, 8, 8,L0|L1}, {&Upd7801::illegal2,      2, 8, 8,L0|L1},
	{&Upd7801::illegal2,      2, 8, 8,L0|L1}, {&Upd7801::illegal2,      2, 8, 8,L0|L1},
	{&Upd7801::illegal2,      2, 8, 8,L0|L1}, {&Upd7801::illegal2,      2, 8, 8,L0|L1},
	{&Upd7801::illegal2,      2, 8, 8,L0|L1}, {&Upd7801::illegal2,      2, 8, 8,L0|L1},
	{&Upd7801::illegal2,      2, 8, 8,L0|L1}, {&Upd7801::illegal2,      2, 8, 8,L0|L1},
	{&Upd7801::illegal2,      2, 8, 8,L0|L1}, {&Upd7801::illegal2,      2, 8, 8,L0|L1},
	{&Upd7801::illegal2,      2, 8, 8,L0|L1}, {&Upd7801::illegal2,      2, 8, 8,L0|L1},
	{&Upd7801::illegal2,      2, 8, 8,L0|L1}, {&Upd7801::illegal2,      2, 8, 8,L0|L1},

	{&Upd7801::illegal2,      2, 8, 8,L0|L1}, {&Upd7801::illegal2,      2, 8, 8,L0|L1},
	{&Upd7801::illegal2,      2, 8, 8,L0|L1}, {&Upd7801::illegal2,      2, 8, 8,L0|L1},
	{&Upd7801::illegal2,      2, 8, 8,L0|L1}, {&Upd7801::illegal2,      2, 8, 8,L0|L1},
	{&Upd7801::illegal2,      2, 8, 8,L0|L1}, {&Upd7801::illegal2,      2, 8, 8,L0|L1},
	{&Upd7801::illegal2,      2, 8, 8,L0|L1}, {&Upd7801::illegal2,      2, 8, 8,L0|L1},
	{&Upd7801::illegal2,      2, 8, 8,L0|L1}, {&Upd7801::illegal2,      2, 8, 8,L0|L1},
	{&Upd7801::illegal2,      2, 8, 8,L0|L1}, {&Upd7801::illegal2,      2, 8, 8,L0|L1},
	{&Upd7801::illegal2,      2, 8, 8,L0|L1}, {&Upd7801::illegal2,      2, 8, 8,L0|L1},

	/* 0x80 - 0x9F */
	{&Upd7801::illegal2,      2, 8, 8,L0|L1}, {&Upd7801::illegal2,      2, 8, 8,L0|L1},
	{&Upd7801::illegal2,      2, 8, 8,L0|L1}, {&Upd7801::illegal2,      2, 8, 8,L0|L1},
	{&Upd7801::illegal2,      2, 8, 8,L0|L1}, {&Upd7801::illegal2,      2, 8, 8,L0|L1},
	{&Upd7801::illegal2,      2, 8, 8,L0|L1}, {&Upd7801::illegal2,      2, 8, 8,L0|L1},
	{&Upd7801::ANAW_wa,       3,14,14,L0|L1}, {&Upd7801::illegal2,      2, 8, 8,L0|L1},
	{&Upd7801::illegal2,      2, 8, 8,L0|L1}, {&Upd7801::illegal2,      2, 8, 8,L0|L1},
	{&Upd7801::illegal2,      2, 8, 8,L0|L1}, {&Upd7801::illegal2,      2, 8, 8,L0|L1},
	{&Upd7801::illegal2,      2, 8, 8,L0|L1}, {&Upd7801::illegal2,      2, 8, 8,L0|L1},

	{&Upd7801::XRAW_wa,       3,14,14,L0|L1}, {&Upd7801::illegal2,      2, 8, 8,L0|L1},
	{&Upd7801::illegal2,      2, 8, 8,L0|L1}, {&Upd7801::illegal2,      2, 8, 8,L0|L1},
	{&Upd7801::illegal2,      2, 8, 8,L0|L1}, {&Upd7801::illegal2,      2, 8, 8,L0|L1},
	{&Upd7801::illegal2,      2, 8, 8,L0|L1}, {&Upd7801::illegal2,      2, 8, 8,L0|L1},
	{&Upd7801::ORAW_wa,       3,14,14,L0|L1}, {&Upd7801::illegal2,      2, 8, 8,L0|L1},
	{&Upd7801::illegal2,      2, 8, 8,L0|L1}, {&Upd7801::illegal2,      2, 8, 8,L0|L1},
	{&Upd7801::illegal2,      2, 8, 8,L0|L1}, {&Upd7801::illegal2,      2, 8, 8,L0|L1},
	{&Upd7801::illegal2,      2, 8, 8,L0|L1}, {&Upd7801::illegal2,      2, 8, 8,L0|L1},

	/* 0xA0 - 0xBF */
	{&Upd7801::ADDNCW_wa,     3,14,14,L0|L1}, {&Upd7801::illegal2,      2, 8, 8,L0|L1},
	{&Upd7801::illegal2,      2, 8, 8,L0|L1}, {&Upd7801::illegal2,      2, 8, 8,L0|L1},
	{&Upd7801::illegal2,      2, 8, 8,L0|L1}, {&Upd7801::illegal2,      2, 8, 8,L0|L1},
	{&Upd7801::illegal2,      2, 8, 8,L0|L1}, {&Upd7801::illegal2,      2, 8, 8,L0|L1},
	{&Upd7801::GTAW_wa,       3,14,14,L0|L1}, {&Upd7801::illegal2,      2, 8, 8,L0|L1},
	{&Upd7801::illegal2,      2, 8, 8,L0|L1}, {&Upd7801::illegal2,      2, 8, 8,L0|L1},
	{&Upd7801::illegal2,      2, 8, 8,L0|L1}, {&Upd7801::illegal2,      2, 8, 8,L0|L1},
	{&Upd7801::illegal2,      2, 8, 8,L0|L1}, {&Upd7801::illegal2,      2, 8, 8,L0|L1},

	{&Upd7801::SUBNBW_wa,     3,14,14,L0|L1}, {&Upd7801::illegal2,      2, 8, 8,L0|L1},
	{&Upd7801::illegal2,      2, 8, 8,L0|L1}, {&Upd7801::illegal2,      2, 8, 8,L0|L1},
	{&Upd7801::illegal2,      2, 8, 8,L0|L1}, {&Upd7801::illegal2,      2, 8, 8,L0|L1},
	{&Upd7801::illegal2,      2, 8, 8,L0|L1}, {&Upd7801::illegal2,      2, 8, 8,L0|L1},
	{&Upd7801::LTAW_wa,       3,14,14,L0|L1}, {&Upd7801::illegal2,      2, 8, 8,L0|L1},
	{&Upd7801::illegal2,      2, 8, 8,L0|L1}, {&Upd7801::illegal2,      2, 8, 8,L0|L1},
	{&Upd7801::illegal2,      2, 8, 8,L0|L1}, {&Upd7801::illegal2,      2, 8, 8,L0|L1},
	{&Upd7801::illegal2,      2, 8, 8,L0|L1}, {&Upd7801::illegal2,      2, 8, 8,L0|L1},

	/* 0xC0 - 0xDF */
	{&Upd7801::ADDW_wa,       3,14,14,L0|L1}, {&Upd7801::illegal2,      2, 8, 8,L0|L1},
	{&Upd7801::illegal2,      2, 8, 8,L0|L1}, {&Upd7801::illegal2,      2, 8, 8,L0|L1},
	{&Upd7801::illegal2,      2, 8, 8,L0|L1}, {&Upd7801::illegal2,      2, 8, 8,L0|L1},
	{&Upd7801::illegal2,      2, 8, 8,L0|L1}, {&Upd7801::illegal2,      2, 8, 8,L0|L1},
	{&Upd7801::ONAW_wa,       3,14,14,L0|L1}, {&Upd7801::illegal2,      2, 8, 8,L0|L1},
	{&Upd7801::illegal2,      2, 8, 8,L0|L1}, {&Upd7801::illegal2,      2, 8, 8,L0|L1},
	{&Upd7801::illegal2,      2, 8, 8,L0|L1}, {&Upd7801::illegal2,      2, 8, 8,L0|L1},
	{&Upd7801::illegal2,      2, 8, 8,L0|L1}, {&Upd7801::illegal2,      2, 8, 8,L0|L1},

	{&Upd7801::ADCW_wa,       3,14,14,L0|L1}, {&Upd7801::illegal2,      2, 8, 8,L0|L1},
	{&Upd7801::illegal2,      2, 8, 8,L0|L1}, {&Upd7801::illegal2,      2, 8, 8,L0|L1},
	{&Upd7801::illegal2,      2, 8, 8,L0|L1}, {&Upd7801::illegal2,      2, 8, 8,L0|L1},
	{&Upd7801::illegal2,      2, 8, 8,L0|L1}, {&Upd7801::illegal2,      2, 8, 8,L0|L1},
	{&Upd7801::OFFAW_wa,      3,14,14,L0|L1}, {&Upd7801::illegal2,      2, 8, 8,L0|L1},
	{&Upd7801::illegal2,      2, 8, 8,L0|L1}, {&Upd7801::illegal2,      2, 8, 8,L0|L1},
	{&Upd7801::illegal2,      2, 8, 8,L0|L1}, {&Upd7801::illegal2,      2, 8, 8,L0|L1},
	{&Upd7801::illegal2,      2, 8, 8,L0|L1}, {&Upd7801::illegal2,      2, 8, 8,L0|L1},

	/* 0xE0 - 0xFF */
	{&Upd7801::SUBW_wa,       3,14,14,L0|L1}, {&Upd7801::illegal2,      2, 8, 8,L0|L1},
	{&Upd7801::illegal2,      2, 8, 8,L0|L1}, {&Upd7801::illegal2,      2, 8, 8,L0|L1},
	{&Upd7801::illegal2,      2, 8, 8,L0|L1}, {&Upd7801::illegal2,      2, 8, 8,L0|L1},
	{&Upd7801::illegal2,      2, 8, 8,L0|L1}, {&Upd7801::illegal2,      2, 8, 8,L0|L1},
	{&Upd7801::NEAW_wa,       3,14,14,L0|L1}, {&Upd7801::illegal2,      2, 8, 8,L0|L1},
	{&Upd7801::illegal2,      2, 8, 8,L0|L1}, {&Upd7801::illegal2,      2, 8, 8,L0|L1},
	{&Upd7801::illegal2,      2, 8, 8,L0|L1}, {&Upd7801::illegal2,      2, 8, 8,L0|L1},
	{&Upd7801::illegal2,      2, 8, 8,L0|L1}, {&Upd7801::illegal2,      2, 8, 8,L0|L1},

	{&Upd7801::SBBW_wa,       3,14,14,L0|L1}, {&Upd7801::illegal2,      2, 8, 8,L0|L1},
	{&Upd7801::illegal2,      2, 8, 8,L0|L1}, {&Upd7801::illegal2,      2, 8, 8,L0|L1},
	{&Upd7801::illegal2,      2, 8, 8,L0|L1}, {&Upd7801::illegal2,      2, 8, 8,L0|L1},
	{&Upd7801::illegal2,      2, 8, 8,L0|L1}, {&Upd7801::illegal2,      2, 8, 8,L0|L1},
	{&Upd7801::EQAW_wa,       3,14,14,L0|L1}, {&Upd7801::illegal2,      2, 8, 8,L0|L1},
	{&Upd7801::illegal2,      2, 8, 8,L0|L1}, {&Upd7801::illegal2,      2, 8, 8,L0|L1},
	{&Upd7801::illegal2,      2, 8, 8,L0|L1}, {&Upd7801::illegal2,      2, 8, 8,L0|L1},
	{&Upd7801::illegal2,      2, 8, 8,L0|L1}, {&Upd7801::illegal2,      2, 8, 8,L0|L1}
};

const Upd7801::opcode_s Upd7801::s_opXX_7801[256] =
{
	/* 0x00 - 0x1F */
	{&Upd7801::NOP,           1, 4, 4,L0|L1}, {&Upd7801::HLT,           1, 6, 6,L0|L1},
	{&Upd7801::INX_SP,        1, 7, 7,L0|L1}, {&Upd7801::DCX_SP,        1, 7, 7,L0|L1},
	{&Upd7801::LXI_S_w,       3,10,10,L0|L1}, {&Upd7801::ANIW_wa_xx,    3,16,16,L0|L1},
	{&Upd7801::illegal,       1, 4, 4,L0|L1}, {&Upd7801::ANI_A_xx,      2, 7, 7,L0|L1},
	{&Upd7801::RET,           1,11,11,L0|L1}, {&Upd7801::SIO,           1, 4, 4,L0|L1},
	{&Upd7801::MOV_A_B,       1, 4, 4,L0|L1}, {&Upd7801::MOV_A_C,       1, 4, 4,L0|L1},
	{&Upd7801::MOV_A_D,       1, 4, 4,L0|L1}, {&Upd7801::MOV_A_E,       1, 4, 4,L0|L1},
	{&Upd7801::MOV_A_H,       1, 4, 4,L0|L1}, {&Upd7801::MOV_A_L,       1, 4, 4,L0|L1},

	{&Upd7801::EXA,           1, 4, 4,L0|L1}, {&Upd7801::EXX,           1, 4, 4,L0|L1},
	{&Upd7801::INX_BC,        1, 7, 7,L0|L1}, {&Upd7801::DCX_BC,        1, 7, 7,L0|L1},
	{&Upd7801::LXI_B_w,       3,10,10,L0|L1}, {&Upd7801::ORIW_wa_xx,    3,16,16,L0|L1},
	{&Upd7801::XRI_A_xx,      2, 7, 7,L0|L1}, {&Upd7801::ORI_A_xx,      2, 7, 7,L0|L1},
	{&Upd7801::RETS,          1,11,11,L0|L1}, {&Upd7801::STM_7801,      1, 4, 4,L0|L1},
	{&Upd7801::MOV_B_A,       1, 4, 4,L0|L1}, {&Upd7801::MOV_C_A,       1, 4, 4,L0|L1},
	{&Upd7801::MOV_D_A,       1, 4, 4,L0|L1}, {&Upd7801::MOV_E_A,       1, 4, 4,L0|L1},
	{&Upd7801::MOV_H_A,       1, 4, 4,L0|L1}, {&Upd7801::MOV_L_A,       1, 4, 4,L0|L1},

	/* 0x20 - 0x3F */
	{&Upd7801::INRW_wa,       2,13,13,L0|L1}, {&Upd7801::TABLE,         1,19,19,L0|L1},
	{&Upd7801::INX_DE,        1, 7, 7,L0|L1}, {&Upd7801::DCX_DE,        1, 7, 7,L0|L1},
	{&Upd7801::LXI_D_w,       3,10,10,L0|L1}, {&Upd7801::GTIW_wa_xx,    3,13,13,L0|L1},
	{&Upd7801::ADINC_A_xx,    2, 7, 7,L0|L1}, {&Upd7801::GTI_A_xx,      2, 7, 7,L0|L1},
	{&Upd7801::LDAW_wa,       2,10,10,L0|L1}, {&Upd7801::LDAX_B,        1, 7, 7,L0|L1},
	{&Upd7801::LDAX_D,        1, 7, 7,L0|L1}, {&Upd7801::LDAX_H,        1, 7, 7,L0|L1},
	{&Upd7801::LDAX_Dp,       1, 7, 7,L0|L1}, {&Upd7801::LDAX_Hp,       1, 7, 7,L0|L1},
	{&Upd7801::LDAX_Dm,       1, 7, 7,L0|L1}, {&Upd7801::LDAX_Hm,       1, 7, 7,L0|L1},

	{&Upd7801::DCRW_wa,       2,13,13,L0|L1}, {&Upd7801::BLOCK,         1,13,13,L0|L1},
	{&Upd7801::INX_HL,        1, 7, 7,L0|L1}, {&Upd7801::DCX_HL,        1, 7, 7,L0|L1},
	{&Upd7801::LXI_H_w,       3,10,10,   L1}, {&Upd7801::LTIW_wa_xx,    3,13,13,L0|L1},
	{&Upd7801::SUINB_A_xx,    2, 7, 7,L0|L1}, {&Upd7801::LTI_A_xx,      2, 7, 7,L0|L1},
	{&Upd7801::STAW_wa,       2,10,10,L0|L1}, {&Upd7801::STAX_B,        1, 7, 7,L0|L1},
	{&Upd7801::STAX_D,        1, 7, 7,L0|L1}, {&Upd7801::STAX_H,        1, 7, 7,L0|L1},
	{&Upd7801::STAX_Dp,       1, 7, 7,L0|L1}, {&Upd7801::STAX_Hp,       1, 7, 7,L0|L1},
	{&Upd7801::STAX_Dm,       1, 7, 7,L0|L1}, {&Upd7801::STAX_Hm,       1, 7, 7,L0|L1},

	/* 0x40 - 0x5F */
	{&Upd7801::illegal,       1, 4, 4,L0|L1}, {&Upd7801::INR_A,         1, 4, 4,L0|L1},
	{&Upd7801::INR_B,         1, 4, 4,L0|L1}, {&Upd7801::INR_C,         1, 4, 4,L0|L1},
	{&Upd7801::CALL_w,        3,16,16,L0|L1}, {&Upd7801::ONIW_wa_xx,    3,13,13,L0|L1},
	{&Upd7801::ADI_A_xx,      2, 7, 7,L0|L1}, {&Upd7801::ONI_A_xx,      2, 7, 7,L0|L1},
	{&Upd7801::PRE_48,        1, 0, 0,L0|L1}, {&Upd7801::MVIX_BC_xx,    2,10,10,L0|L1},
	{&Upd7801::MVIX_DE_xx,    2,10,10,L0|L1}, {&Upd7801::MVIX_HL_xx,    2,10,10,L0|L1},
	{&Upd7801::PRE_4C,        1, 0, 0,L0|L1}, {&Upd7801::PRE_4D,        1, 0, 0,L0|L1},
	{&Upd7801::JRE,           2,17,17,L0|L1}, {&Upd7801::JRE,           2,17,17,L0|L1},

	{&Upd7801::illegal,       1, 4, 4,L0|L1}, {&Upd7801::DCR_A,         1, 4, 4,L0|L1},
	{&Upd7801::DCR_B,         1, 4, 4,L0|L1}, {&Upd7801::DCR_C,         1, 4, 4,L0|L1},
	{&Upd7801::JMP_w,         3,10,10,L0|L1}, {&Upd7801::OFFIW_wa_xx,   3,13,13,L0|L1},
	{&Upd7801::ACI_A_xx,      2, 7, 7,L0|L1}, {&Upd7801::OFFI_A_xx,     2, 7, 7,L0|L1},
	{&Upd7801::BIT_0_wa,      2,10,10,L0|L1}, {&Upd7801::BIT_1_wa,      2,10,10,L0|L1},
	{&Upd7801::BIT_2_wa,      2,10,10,L0|L1}, {&Upd7801::BIT_3_wa,      2,10,10,L0|L1},
	{&Upd7801::BIT_4_wa,      2,10,10,L0|L1}, {&Upd7801::BIT_5_wa,      2,10,10,L0|L1},
	{&Upd7801::BIT_6_wa,      2,10,10,L0|L1}, {&Upd7801::BIT_7_wa,      2,10,10,L0|L1},

	/* 0x60 - 0x7F */
	{&Upd7801::PRE_60,        1, 0, 0,L0|L1}, {&Upd7801::DAA,           1, 4, 4,L0|L1},
	{&Upd7801::RETI,          1,15,15,L0|L1}, {&Upd7801::CALB,          2,13,13,L0|L1},
	{&Upd7801::PRE_64,        1, 0, 0,L0|L1}, {&Upd7801::NEIW_wa_xx,    3,13,13,L0|L1},
	{&Upd7801::SUI_A_xx,      2, 7, 7,L0|L1}, {&Upd7801::NEI_A_xx,      2, 7, 7,L0|L1},
	{&Upd7801::MVI_V_xx,      2, 7, 7,L0|L1}, {&Upd7801::MVI_A_xx,      2, 7, 7,L0   },
	{&Upd7801::MVI_B_xx,      2, 7, 7,L0|L1}, {&Upd7801::MVI_C_xx,      2, 7, 7,L0|L1},
	{&Upd7801::MVI_D_xx,      2, 7, 7,L0|L1}, {&Upd7801::MVI_E_xx,      2, 7, 7,L0|L1},
	{&Upd7801::MVI_H_xx,      2, 7, 7,L0|L1}, {&Upd7801::MVI_L_xx,      2, 7, 7,   L1},

	{&Upd7801::PRE_70,        1, 0, 0,L0|L1}, {&Upd7801::MVIW_wa_xx,    3,13,13,L0|L1},
	{&Upd7801::SOFTI,         1,19,19,L0|L1}, {&Upd7801::JB,            1, 4, 4,L0|L1},
	{&Upd7801::PRE_74,        1, 0, 0,L0|L1}, {&Upd7801::EQIW_wa_xx,    3,13,13,L0|L1},
	{&Upd7801::SBI_A_xx,      2, 7, 7,L0|L1}, {&Upd7801::EQI_A_xx,      2, 7, 7,L0|L1},
	{&Upd7801::CALF,          2,16,16,L0|L1}, {&Upd7801::CALF,          2,16,16,L0|L1},
	{&Upd7801::CALF,          2,16,16,L0|L1}, {&Upd7801::CALF,          2,16,16,L0|L1},
	{&Upd7801::CALF,          2,16,16,L0|L1}, {&Upd7801::CALF,          2,16,16,L0|L1},
	{&Upd7801::CALF,          2,16,16,L0|L1}, {&Upd7801::CALF,          2,16,16,L0|L1},

	/* 0x80 - 0x9F */
	{&Upd7801::CALT_7801,     1,19,19,L0|L1}, {&Upd7801::CALT_7801,     1,19,19,L0|L1},
	{&Upd7801::CALT_7801,     1,19,19,L0|L1}, {&Upd7801::CALT_7801,     1,19,19,L0|L1},
	{&Upd7801::CALT_7801,     1,19,19,L0|L1}, {&Upd7801::CALT_7801,     1,19,19,L0|L1},
	{&Upd7801::CALT_7801,     1,19,19,L0|L1}, {&Upd7801::CALT_7801,     1,19,19,L0|L1},
	{&Upd7801::CALT_7801,     1,19,19,L0|L1}, {&Upd7801::CALT_7801,     1,19,19,L0|L1},
	{&Upd7801::CALT_7801,     1,19,19,L0|L1}, {&Upd7801::CALT_7801,     1,19,19,L0|L1},
	{&Upd7801::CALT_7801,     1,19,19,L0|L1}, {&Upd7801::CALT_7801,     1,19,19,L0|L1},
	{&Upd7801::CALT_7801,     1,19,19,L0|L1}, {&Upd7801::CALT_7801,     1,19,19,L0|L1},

	{&Upd7801::CALT_7801,     1,19,19,L0|L1}, {&Upd7801::CALT_7801,     1,19,19,L0|L1},
	{&Upd7801::CALT_7801,     1,19,19,L0|L1}, {&Upd7801::CALT_7801,     1,19,19,L0|L1},
	{&Upd7801::CALT_7801,     1,19,19,L0|L1}, {&Upd7801::CALT_7801,     1,19,19,L0|L1},
	{&Upd7801::CALT_7801,     1,19,19,L0|L1}, {&Upd7801::CALT_7801,     1,19,19,L0|L1},
	{&Upd7801::CALT_7801,     1,19,19,L0|L1}, {&Upd7801::CALT_7801,     1,19,19,L0|L1},
	{&Upd7801::CALT_7801,     1,19,19,L0|L1}, {&Upd7801::CALT_7801,     1,19,19,L0|L1},
	{&Upd7801::CALT_7801,     1,19,19,L0|L1}, {&Upd7801::CALT_7801,     1,19,19,L0|L1},
	{&Upd7801::CALT_7801,     1,19,19,L0|L1}, {&Upd7801::CALT_7801,     1,19,19,L0|L1},

	/* 0xA0 - 0xBF */
	{&Upd7801::CALT_7801,     1,19,19,L0|L1}, {&Upd7801::CALT_7801,     1,19,19,L0|L1},
	{&Upd7801::CALT_7801,     1,19,19,L0|L1}, {&Upd7801::CALT_7801,     1,19,19,L0|L1},
	{&Upd7801::CALT_7801,     1,19,19,L0|L1}, {&Upd7801::CALT_7801,     1,19,19,L0|L1},
	{&Upd7801::CALT_7801,     1,19,19,L0|L1}, {&Upd7801::CALT_7801,     1,19,19,L0|L1},
	{&Upd7801::CALT_7801,     1,19,19,L0|L1}, {&Upd7801::CALT_7801,     1,19,19,L0|L1},
	{&Upd7801::CALT_7801,     1,19,19,L0|L1}, {&Upd7801::CALT_7801,     1,19,19,L0|L1},
	{&Upd7801::CALT_7801,     1,19,19,L0|L1}, {&Upd7801::CALT_7801,     1,19,19,L0|L1},
	{&Upd7801::CALT_7801,     1,19,19,L0|L1}, {&Upd7801::CALT_7801,     1,19,19,L0|L1},

	{&Upd7801::CALT_7801,     1,19,19,L0|L1}, {&Upd7801::CALT_7801,     1,19,19,L0|L1},
	{&Upd7801::CALT_7801,     1,19,19,L0|L1}, {&Upd7801::CALT_7801,     1,19,19,L0|L1},
	{&Upd7801::CALT_7801,     1,19,19,L0|L1}, {&Upd7801::CALT_7801,     1,19,19,L0|L1},
	{&Upd7801::CALT_7801,     1,19,19,L0|L1}, {&Upd7801::CALT_7801,     1,19,19,L0|L1},
	{&Upd7801::CALT_7801,     1,19,19,L0|L1}, {&Upd7801::CALT_7801,     1,19,19,L0|L1},
	{&Upd7801::CALT_7801,     1,19,19,L0|L1}, {&Upd7801::CALT_7801,     1,19,19,L0|L1},
	{&Upd7801::CALT_7801,     1,19,19,L0|L1}, {&Upd7801::CALT_7801,     1,19,19,L0|L1},
	{&Upd7801::CALT_7801,     1,19,19,L0|L1}, {&Upd7801::CALT_7801,     1,19,19,L0|L1},

	/* 0xC0 - 0xDF */
	{&Upd7801::JR,            1,13,13,L0|L1}, {&Upd7801::JR,            1,13,13,L0|L1},
	{&Upd7801::JR,            1,13,13,L0|L1}, {&Upd7801::JR,            1,13,13,L0|L1},
	{&Upd7801::JR,            1,13,13,L0|L1}, {&Upd7801::JR,            1,13,13,L0|L1},
	{&Upd7801::JR,            1,13,13,L0|L1}, {&Upd7801::JR,            1,13,13,L0|L1},
	{&Upd7801::JR,            1,13,13,L0|L1}, {&Upd7801::JR,            1,13,13,L0|L1},
	{&Upd7801::JR,            1,13,13,L0|L1}, {&Upd7801::JR,            1,13,13,L0|L1},
	{&Upd7801::JR,            1,13,13,L0|L1}, {&Upd7801::JR,            1,13,13,L0|L1},
	{&Upd7801::JR,            1,13,13,L0|L1}, {&Upd7801::JR,            1,13,13,L0|L1},

	{&Upd7801::JR,            1,13,13,L0|L1}, {&Upd7801::JR,            1,13,13,L0|L1},
	{&Upd7801::JR,            1,13,13,L0|L1}, {&Upd7801::JR,            1,13,13,L0|L1},
	{&Upd7801::JR,            1,13,13,L0|L1}, {&Upd7801::JR,            1,13,13,L0|L1},
	{&Upd7801::JR,            1,13,13,L0|L1}, {&Upd7801::JR,            1,13,13,L0|L1},
	{&Upd7801::JR,            1,13,13,L0|L1}, {&Upd7801::JR,            1,13,13,L0|L1},
	{&Upd7801::JR,            1,13,13,L0|L1}, {&Upd7801::JR,            1,13,13,L0|L1},
	{&Upd7801::JR,            1,13,13,L0|L1}, {&Upd7801::JR,            1,13,13,L0|L1},
	{&Upd7801::JR,            1,13,13,L0|L1}, {&Upd7801::JR,            1,13,13,L0|L1},

	/* 0xE0 - 0xFF */
	{&Upd7801::JR,            1,13,13,L0|L1}, {&Upd7801::JR,            1,13,13,L0|L1},
	{&Upd7801::JR,            1,13,13,L0|L1}, {&Upd7801::JR,            1,13,13,L0|L1},
	{&Upd7801::JR,            1,13,13,L0|L1}, {&Upd7801::JR,            1,13,13,L0|L1},
	{&Upd7801::JR,            1,13,13,L0|L1}, {&Upd7801::JR,            1,13,13,L0|L1},
	{&Upd7801::JR,            1,13,13,L0|L1}, {&Upd7801::JR,            1,13,13,L0|L1},
	{&Upd7801::JR,            1,13,13,L0|L1}, {&Upd7801::JR,            1,13,13,L0|L1},
	{&Upd7801::JR,            1,13,13,L0|L1}, {&Upd7801::JR,            1,13,13,L0|L1},
	{&Upd7801::JR,            1,13,13,L0|L1}, {&Upd7801::JR,            1,13,13,L0|L1},

	{&Upd7801::JR,            1,13,13,L0|L1}, {&Upd7801::JR,            1,13,13,L0|L1},
	{&Upd7801::JR,            1,13,13,L0|L1}, {&Upd7801::JR,            1,13,13,L0|L1},
	{&Upd7801::JR,            1,13,13,L0|L1}, {&Upd7801::JR,            1,13,13,L0|L1},
	{&Upd7801::JR,            1,13,13,L0|L1}, {&Upd7801::JR,            1,13,13,L0|L1},
	{&Upd7801::JR,            1,13,13,L0|L1}, {&Upd7801::JR,            1,13,13,L0|L1},
	{&Upd7801::JR,            1,13,13,L0|L1}, {&Upd7801::JR,            1,13,13,L0|L1},
	{&Upd7801::JR,            1,13,13,L0|L1}, {&Upd7801::JR,            1,13,13,L0|L1},
	{&Upd7801::JR,            1,13,13,L0|L1}, {&Upd7801::JR,            1,13,13,L0|L1}
};

const Upd7801::opcode_s Upd7801::s_op48_78c06[256] =
{
	/* 0x00 - 0x1F */
	{&Upd7801::SKIT_F0,       2,12,12,L0|L1}, {&Upd7801::SKIT_FT0,      2,12,12,L0|L1},
	{&Upd7801::SKIT_F1,       2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::SKIT_FST,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::SK_CY,         2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::SK_Z,          2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::PUSH_VA,       2,21,21,L0|L1}, {&Upd7801::POP_VA,        2,18,18,L0|L1},

	{&Upd7801::SKNIT_F0,      2,12,12,L0|L1}, {&Upd7801::SKNIT_FT0,     2,12,12,L0|L1},
	{&Upd7801::SKNIT_F1,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::SKNIT_FST,     2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::SKN_CY,        2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::SKN_Z,         2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::PUSH_BC,       2,21,21,L0|L1}, {&Upd7801::POP_BC,        2,18,18,L0|L1},

	/* 0x20 - 0x3F */
	{&Upd7801::EI,            2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::DI,            2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::CLC,           2,12,12,L0|L1}, {&Upd7801::STC,           2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::PEX,           2,15,15,L0|L1},
	{&Upd7801::PUSH_DE,       2,21,21,L0|L1}, {&Upd7801::POP_DE,        2,18,18,L0|L1},

	{&Upd7801::RLL_A,         2,12,12,L0|L1}, {&Upd7801::RLR_A,         2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::RLD,           2,21,21,L0|L1}, {&Upd7801::RRD,           2,21,21,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::PER,           2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::PUSH_HL,       2,21,21,L0|L1}, {&Upd7801::POP_HL,        2,18,18,L0|L1},

	/* 0x40 - 0x5F */
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},

	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},

	/* 0x60 - 0x7F */
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},

	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},

	/* 0x80 - 0x9F */
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},

	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},

	/* 0xA0 - 0xBF */
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},

	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},

	/* 0xC0 - 0xDF */
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},

	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},

	/* 0xE0 - 0xFF */
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},

	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1}
};

const Upd7801::opcode_s Upd7801::s_op4C_78c06[256] =
{
	/* 0x00 - 0x1F */
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},

	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},

	/* 0x20 - 0x3F */
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},

	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},

	/* 0x40 - 0x5F */
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},

	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},

	/* 0x60 - 0x7F */
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},

	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},

	/* 0x80 - 0x9F */
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},

	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},

	/* 0xA0 - 0xBF */
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},

	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},

	/* 0xC0 - 0xDF */
	{&Upd7801::MOV_A_PA,      2,14,14,L0|L1}, {&Upd7801::MOV_A_PB,      2,14,14,L0|L1},
	{&Upd7801::MOV_A_PC,      2,14,14,L0|L1}, {&Upd7801::MOV_A_MKL,     2,14,14,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::MOV_A_S,       2,14,14,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},

	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},

	/* 0xE0 - 0xFF */
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},

	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1}
};

const Upd7801::opcode_s Upd7801::s_op4D_78c06[256] =
{
	/* 0x00 - 0x1F */
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},

	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},

	/* 0x20 - 0x3F */
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},

	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},

	/* 0x40 - 0x5F */
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},

	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},

	/* 0x60 - 0x7F */
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},

	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},

	/* 0x80 - 0x9F */
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},

	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},

	/* 0xA0 - 0xBF */
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},

	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},

	/* 0xC0 - 0xDF */
	{&Upd7801::MOV_PA_A,      2,14,14,L0|L1}, {&Upd7801::MOV_PB_A,      2,14,14,L0|L1},
	{&Upd7801::MOV_PC_A,      2,14,14,L0|L1}, {&Upd7801::MOV_MKL_A,     2,14,14,L0|L1},
	{&Upd7801::MOV_MB_A,      2,14,14,L0|L1}, {&Upd7801::MOV_MC_A,      2,14,14,L0|L1},
	{&Upd7801::MOV_TM0_A,     2,14,14,L0|L1}, {&Upd7801::MOV_TM1_A,     2,14,14,L0|L1},
	{&Upd7801::MOV_S_A,       2,14,14,L0|L1}, {&Upd7801::MOV_TMM_A,     2,14,14,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},

	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},

	/* 0xE0 - 0xFF */
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},

	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1}
};

const Upd7801::opcode_s Upd7801::s_op60_78c06[256] =
{
	/* 0x00 - 0x1F */
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::ANA_A_A,       2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},

	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::XRA_A_A,       2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::ORA_A_A,       2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},

	/* 0x20 - 0x3F */
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::ADDNC_A_A,     2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::GTA_A_A,       2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},

	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::SUBNB_A_A,     2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::LTA_A_A,       2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},

	/* 0x40 - 0x5F */
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::ADD_A_A,       2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},

	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::ADC_A_A,       2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},

	/* 0x60 - 0x7F */
	{&Upd7801::illegal2,      2, 8, 8,L0|L1}, {&Upd7801::SUB_A_A,       2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::NEA_A_A,       2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},

	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::SBB_A_A,       2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::EQA_A_A,       2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},

	/* 0x80 - 0x9F */
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::ANA_A_A,       2,12,12,L0|L1},
	{&Upd7801::ANA_A_B,       2,12,12,L0|L1}, {&Upd7801::ANA_A_C,       2,12,12,L0|L1},
	{&Upd7801::ANA_A_D,       2,12,12,L0|L1}, {&Upd7801::ANA_A_E,       2,12,12,L0|L1},
	{&Upd7801::ANA_A_H,       2,12,12,L0|L1}, {&Upd7801::ANA_A_L,       2,12,12,L0|L1},

	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::XRA_A_A,       2,12,12,L0|L1},
	{&Upd7801::XRA_A_B,       2,12,12,L0|L1}, {&Upd7801::XRA_A_C,       2,12,12,L0|L1},
	{&Upd7801::XRA_A_D,       2,12,12,L0|L1}, {&Upd7801::XRA_A_E,       2,12,12,L0|L1},
	{&Upd7801::XRA_A_H,       2,12,12,L0|L1}, {&Upd7801::XRA_A_L,       2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::ORA_A_A,       2,12,12,L0|L1},
	{&Upd7801::ORA_A_B,       2,12,12,L0|L1}, {&Upd7801::ORA_A_C,       2,12,12,L0|L1},
	{&Upd7801::ORA_A_D,       2,12,12,L0|L1}, {&Upd7801::ORA_A_E,       2,12,12,L0|L1},
	{&Upd7801::ORA_A_H,       2,12,12,L0|L1}, {&Upd7801::ORA_A_L,       2,12,12,L0|L1},

	/* 0xA0 - 0xBF */
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::ADDNC_A_A,     2,12,12,L0|L1},
	{&Upd7801::ADDNC_A_B,     2,12,12,L0|L1}, {&Upd7801::ADDNC_A_C,     2,12,12,L0|L1},
	{&Upd7801::ADDNC_A_D,     2,12,12,L0|L1}, {&Upd7801::ADDNC_A_E,     2,12,12,L0|L1},
	{&Upd7801::ADDNC_A_H,     2,12,12,L0|L1}, {&Upd7801::ADDNC_A_L,     2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::GTA_A_A,       2,12,12,L0|L1},
	{&Upd7801::GTA_A_B,       2,12,12,L0|L1}, {&Upd7801::GTA_A_C,       2,12,12,L0|L1},
	{&Upd7801::GTA_A_D,       2,12,12,L0|L1}, {&Upd7801::GTA_A_E,       2,12,12,L0|L1},
	{&Upd7801::GTA_A_H,       2,12,12,L0|L1}, {&Upd7801::GTA_A_L,       2,12,12,L0|L1},

	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::SUBNB_A_A,     2,12,12,L0|L1},
	{&Upd7801::SUBNB_A_B,     2,12,12,L0|L1}, {&Upd7801::SUBNB_A_C,     2,12,12,L0|L1},
	{&Upd7801::SUBNB_A_D,     2,12,12,L0|L1}, {&Upd7801::SUBNB_A_E,     2,12,12,L0|L1},
	{&Upd7801::SUBNB_A_H,     2,12,12,L0|L1}, {&Upd7801::SUBNB_A_L,     2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::LTA_A_A,       2,12,12,L0|L1},
	{&Upd7801::LTA_A_B,       2,12,12,L0|L1}, {&Upd7801::LTA_A_C,       2,12,12,L0|L1},
	{&Upd7801::LTA_A_D,       2,12,12,L0|L1}, {&Upd7801::LTA_A_E,       2,12,12,L0|L1},
	{&Upd7801::LTA_A_H,       2,12,12,L0|L1}, {&Upd7801::LTA_A_L,       2,12,12,L0|L1},

	/* 0xC0 - 0xDF */
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::ADD_A_A,       2,12,12,L0|L1},
	{&Upd7801::ADD_A_B,       2,12,12,L0|L1}, {&Upd7801::ADD_A_C,       2,12,12,L0|L1},
	{&Upd7801::ADD_A_D,       2,12,12,L0|L1}, {&Upd7801::ADD_A_E,       2,12,12,L0|L1},
	{&Upd7801::ADD_A_H,       2,12,12,L0|L1}, {&Upd7801::ADD_A_L,       2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::ONA_A_A,       2,12,12,L0|L1},
	{&Upd7801::ONA_A_B,       2,12,12,L0|L1}, {&Upd7801::ONA_A_C,       2,12,12,L0|L1},
	{&Upd7801::ONA_A_D,       2,12,12,L0|L1}, {&Upd7801::ONA_A_E,       2,12,12,L0|L1},
	{&Upd7801::ONA_A_H,       2,12,12,L0|L1}, {&Upd7801::ONA_A_L,       2,12,12,L0|L1},

	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::ADC_A_A,       2,12,12,L0|L1},
	{&Upd7801::ADC_A_B,       2,12,12,L0|L1}, {&Upd7801::ADC_A_C,       2,12,12,L0|L1},
	{&Upd7801::ADC_A_D,       2,12,12,L0|L1}, {&Upd7801::ADC_A_E,       2,12,12,L0|L1},
	{&Upd7801::ADC_A_H,       2,12,12,L0|L1}, {&Upd7801::ADC_A_L,       2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::OFFA_A_A,      2,12,12,L0|L1},
	{&Upd7801::OFFA_A_B,      2,12,12,L0|L1}, {&Upd7801::OFFA_A_C,      2,12,12,L0|L1},
	{&Upd7801::OFFA_A_D,      2,12,12,L0|L1}, {&Upd7801::OFFA_A_E,      2,12,12,L0|L1},
	{&Upd7801::OFFA_A_H,      2,12,12,L0|L1}, {&Upd7801::OFFA_A_L,      2,12,12,L0|L1},

	/* 0xE0 - 0xFF */
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::SUB_A_A,       2,12,12,L0|L1},
	{&Upd7801::SUB_A_B,       2,12,12,L0|L1}, {&Upd7801::SUB_A_C,       2,12,12,L0|L1},
	{&Upd7801::SUB_A_D,       2,12,12,L0|L1}, {&Upd7801::SUB_A_E,       2,12,12,L0|L1},
	{&Upd7801::SUB_A_H,       2,12,12,L0|L1}, {&Upd7801::SUB_A_L,       2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::NEA_A_A,       2,12,12,L0|L1},
	{&Upd7801::NEA_A_B,       2,12,12,L0|L1}, {&Upd7801::NEA_A_C,       2,12,12,L0|L1},
	{&Upd7801::NEA_A_D,       2,12,12,L0|L1}, {&Upd7801::NEA_A_E,       2,12,12,L0|L1},
	{&Upd7801::NEA_A_H,       2,12,12,L0|L1}, {&Upd7801::NEA_A_L,       2,12,12,L0|L1},

	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::SBB_A_A,       2,12,12,L0|L1},
	{&Upd7801::SBB_A_B,       2,12,12,L0|L1}, {&Upd7801::SBB_A_C,       2,12,12,L0|L1},
	{&Upd7801::SBB_A_D,       2,12,12,L0|L1}, {&Upd7801::SBB_A_E,       2,12,12,L0|L1},
	{&Upd7801::SBB_A_H,       2,12,12,L0|L1}, {&Upd7801::SBB_A_L,       2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::EQA_A_A,       2,12,12,L0|L1},
	{&Upd7801::EQA_A_B,       2,12,12,L0|L1}, {&Upd7801::EQA_A_C,       2,12,12,L0|L1},
	{&Upd7801::EQA_A_D,       2,12,12,L0|L1}, {&Upd7801::EQA_A_E,       2,12,12,L0|L1},
	{&Upd7801::EQA_A_H,       2,12,12,L0|L1}, {&Upd7801::EQA_A_L,       2,12,12,L0|L1}
};

const Upd7801::opcode_s Upd7801::s_op64_78c06[256] =
{
	/* 0x00 - 0x1F */
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::ANI_A_xx,      3,17,17,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},

	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::XRI_A_xx,      3,17,17,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::ORI_A_xx,      3,17,17,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},

	/* 0x20 - 0x3F */
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::ADINC_A_xx,    3,17,17,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::GTI_A_xx,      3,17,17,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},

	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::SUINB_A_xx,    3,17,17,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      3,12,12,L0|L1}, {&Upd7801::LTI_A_xx,      3,17,17,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},

	/* 0x40 - 0x5F */
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::ADI_A_xx,      3,17,17,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::ONI_A_xx,      3,17,17,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},

	{&Upd7801::illegal2,      3,12,12,L0|L1}, {&Upd7801::ACI_A_xx,      3,17,17,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      3,12,12,L0|L1}, {&Upd7801::OFFI_A_xx,     3,17,17,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},

	/* 0x60 - 0x7F */
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::SUI_A_xx,      3,17,17,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::NEI_A_xx,      3,17,17,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},

	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::SBI_A_xx,      3,17,17,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::EQI_A_xx,      3,17,17,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},

	/* 0x80 - 0x9F */
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::ANI_PA_xx,     3,23,23,L0|L1}, {&Upd7801::ANI_PB_xx,     3,23,23,L0|L1},
	{&Upd7801::ANI_PC_xx,     3,23,23,L0|L1}, {&Upd7801::ANI_MKL_xx,    3,23,23,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},

	{&Upd7801::XRI_PA_xx,     3,23,23,L0|L1}, {&Upd7801::XRI_PB_xx,     3,23,23,L0|L1},
	{&Upd7801::XRI_PC_xx,     3,23,23,L0|L1}, {&Upd7801::XRI_MKL_xx,    3,23,23,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::ORI_PA_xx,     3,23,23,L0|L1}, {&Upd7801::ORI_PB_xx,     3,23,23,L0|L1},
	{&Upd7801::ORI_PC_xx,     3,23,23,L0|L1}, {&Upd7801::ORI_MKL_xx,    3,23,23,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},

	/* 0xA0 - 0xBF */
	{&Upd7801::ADINC_PA_xx,   3,23,23,L0|L1}, {&Upd7801::ADINC_PB_xx,   3,23,23,L0|L1},
	{&Upd7801::ADINC_PC_xx,   3,23,23,L0|L1}, {&Upd7801::ADINC_MKL_xx,  3,23,23,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::GTI_PA_xx,     3,20,20,L0|L1}, {&Upd7801::GTI_PB_xx,     3,20,20,L0|L1},
	{&Upd7801::GTI_PC_xx,     3,20,20,L0|L1}, {&Upd7801::GTI_MKL_xx,    3,20,20,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},

	{&Upd7801::SUINB_PA_xx,   3,23,23,L0|L1}, {&Upd7801::SUINB_PB_xx,   3,23,23,L0|L1},
	{&Upd7801::SUINB_PC_xx,   3,23,23,L0|L1}, {&Upd7801::SUINB_MKL_xx,  3,23,23,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::LTI_PA_xx,     3,20,20,L0|L1}, {&Upd7801::LTI_PB_xx,     3,20,20,L0|L1},
	{&Upd7801::LTI_PC_xx,     3,20,20,L0|L1}, {&Upd7801::LTI_MKL_xx,    3,20,20,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},

	/* 0xC0 - 0xDF */
	{&Upd7801::ADI_PA_xx,     3,23,23,L0|L1}, {&Upd7801::ADI_PB_xx,     3,23,23,L0|L1},
	{&Upd7801::ADI_PC_xx,     3,23,23,L0|L1}, {&Upd7801::ADI_MKL_xx,    3,23,23,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::ONI_PA_xx,     3,20,20,L0|L1}, {&Upd7801::ONI_PB_xx,     3,20,20,L0|L1},
	{&Upd7801::ONI_PC_xx,     3,20,20,L0|L1}, {&Upd7801::ONI_MKL_xx,    3,20,20,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},

	{&Upd7801::ACI_PA_xx,     3,23,23,L0|L1}, {&Upd7801::ACI_PB_xx,     3,23,23,L0|L1},
	{&Upd7801::ACI_PC_xx,     3,23,23,L0|L1}, {&Upd7801::ACI_MKL_xx,    3,23,23,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::OFFI_PA_xx,    3,20,20,L0|L1}, {&Upd7801::OFFI_PB_xx,    3,20,20,L0|L1},
	{&Upd7801::OFFI_PC_xx,    3,20,20,L0|L1}, {&Upd7801::OFFI_MKL_xx,   3,20,20,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},

	/* 0xE0 - 0xFF */
	{&Upd7801::SUI_PA_xx,     3,23,23,L0|L1}, {&Upd7801::SUI_PB_xx,     3,23,23,L0|L1},
	{&Upd7801::SUI_PC_xx,     3,23,23,L0|L1}, {&Upd7801::SUI_MKL_xx,    3,23,23,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::NEI_PA_xx,     3,20,20,L0|L1}, {&Upd7801::NEI_PB_xx,     3,20,20,L0|L1},
	{&Upd7801::NEI_PC_xx,     3,20,20,L0|L1}, {&Upd7801::NEI_MKL_xx,    3,20,20,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},

	{&Upd7801::SBI_PA_xx,     3,23,23,L0|L1}, {&Upd7801::SBI_PB_xx,     3,23,23,L0|L1},
	{&Upd7801::SBI_PC_xx,     3,23,23,L0|L1}, {&Upd7801::SBI_MKL_xx,    3,23,23,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::EQI_PA_xx,     3,20,20,L0|L1}, {&Upd7801::EQI_PB_xx,     3,20,20,L0|L1},
	{&Upd7801::EQI_PC_xx,     3,20,20,L0|L1}, {&Upd7801::EQI_MKL_xx,    3,20,20,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1}
};

const Upd7801::opcode_s Upd7801::s_op70_78c06[256] =
{
	/* 0x00 - 0x1F */
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::SSPD_w,        4,28,28,L0|L1}, {&Upd7801::LSPD_w,        4,28,28,L0|L1},

	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::SBCD_w,        4,28,28,L0|L1}, {&Upd7801::LBCD_w,        4,28,28,L0|L1},

	/* 0x20 - 0x3F */
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::SDED_w,        4,28,28,L0|L1}, {&Upd7801::LDED_w,        4,28,28,L0|L1},

	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::SHLD_w,        4,28,28,L0|L1}, {&Upd7801::LHLD_w,        4,28,28,L0|L1},

	/* 0x40 - 0x5F */
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},

	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},

	/* 0x60 - 0x7F */
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::MOV_A_w,       4,25,25,L0|L1},
	{&Upd7801::MOV_B_w,       4,25,25,L0|L1}, {&Upd7801::MOV_C_w,       4,25,25,L0|L1},
	{&Upd7801::MOV_D_w,       4,25,25,L0|L1}, {&Upd7801::MOV_E_w,       4,25,25,L0|L1},
	{&Upd7801::MOV_H_w,       4,25,25,L0|L1}, {&Upd7801::MOV_L_w,       4,25,25,L0|L1},

	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::MOV_w_A,       4,25,25,L0|L1},
	{&Upd7801::MOV_w_B,       4,25,25,L0|L1}, {&Upd7801::MOV_w_C,       4,25,25,L0|L1},
	{&Upd7801::MOV_w_D,       4,25,25,L0|L1}, {&Upd7801::MOV_w_E,       4,25,25,L0|L1},
	{&Upd7801::MOV_w_H,       4,25,25,L0|L1}, {&Upd7801::MOV_w_L,       4,25,25,L0|L1},

	/* 0x80 - 0x9F */
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::ANAX_B,        2,15,15,L0|L1},
	{&Upd7801::ANAX_D,        2,15,15,L0|L1}, {&Upd7801::ANAX_H,        2,15,15,L0|L1},
	{&Upd7801::ANAX_Dp,       2,15,15,L0|L1}, {&Upd7801::ANAX_Hp,       2,15,15,L0|L1},
	{&Upd7801::ANAX_Dm,       2,15,15,L0|L1}, {&Upd7801::ANAX_Hm,       2,15,15,L0|L1},

	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::XRAX_B,        2,15,15,L0|L1},
	{&Upd7801::XRAX_D,        2,15,15,L0|L1}, {&Upd7801::XRAX_H,        2,15,15,L0|L1},
	{&Upd7801::XRAX_Dp,       2,15,15,L0|L1}, {&Upd7801::XRAX_Hp,       2,15,15,L0|L1},
	{&Upd7801::XRAX_Dm,       2,15,15,L0|L1}, {&Upd7801::XRAX_Hm,       2,15,15,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::ORAX_B,        2,15,15,L0|L1},
	{&Upd7801::ORAX_D,        2,15,15,L0|L1}, {&Upd7801::ORAX_H,        2,15,15,L0|L1},
	{&Upd7801::ORAX_Dp,       2,15,15,L0|L1}, {&Upd7801::ORAX_Hp,       2,15,15,L0|L1},
	{&Upd7801::ORAX_Dm,       2,15,15,L0|L1}, {&Upd7801::ORAX_Hm,       2,15,15,L0|L1},

	/* 0xA0 - 0xBF */
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::ADDNCX_B,      2,15,15,L0|L1},
	{&Upd7801::ADDNCX_D,      2,15,15,L0|L1}, {&Upd7801::ADDNCX_H,      2,15,15,L0|L1},
	{&Upd7801::ADDNCX_Dp,     2,15,15,L0|L1}, {&Upd7801::ADDNCX_Hp,     2,15,15,L0|L1},
	{&Upd7801::ADDNCX_Dm,     2,15,15,L0|L1}, {&Upd7801::ADDNCX_Hm,     2,15,15,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::GTAX_B,        2,15,15,L0|L1},
	{&Upd7801::GTAX_D,        2,15,15,L0|L1}, {&Upd7801::GTAX_H,        2,15,15,L0|L1},
	{&Upd7801::GTAX_Dp,       2,15,15,L0|L1}, {&Upd7801::GTAX_Hp,       2,15,15,L0|L1},
	{&Upd7801::GTAX_Dm,       2,15,15,L0|L1}, {&Upd7801::GTAX_Hm,       2,15,15,L0|L1},

	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::SUBNBX_B,      2,15,15,L0|L1},
	{&Upd7801::SUBNBX_D,      2,15,15,L0|L1}, {&Upd7801::SUBNBX_H,      2,15,15,L0|L1},
	{&Upd7801::SUBNBX_Dp,     2,15,15,L0|L1}, {&Upd7801::SUBNBX_Hp,     2,15,15,L0|L1},
	{&Upd7801::SUBNBX_Dm,     2,15,15,L0|L1}, {&Upd7801::SUBNBX_Hm,     2,15,15,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::LTAX_B,        2,15,15,L0|L1},
	{&Upd7801::LTAX_D,        2,15,15,L0|L1}, {&Upd7801::LTAX_H,        2,15,15,L0|L1},
	{&Upd7801::LTAX_Dp,       2,15,15,L0|L1}, {&Upd7801::LTAX_Hp,       2,15,15,L0|L1},
	{&Upd7801::LTAX_Dm,       2,15,15,L0|L1}, {&Upd7801::LTAX_Hm,       2,15,15,L0|L1},

	/* 0xC0 - 0xDF */
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::ADDX_B,        2,15,15,L0|L1},
	{&Upd7801::ADDX_D,        2,15,15,L0|L1}, {&Upd7801::ADDX_H,        2,15,15,L0|L1},
	{&Upd7801::ADDX_Dp,       2,15,15,L0|L1}, {&Upd7801::ADDX_Hp,       2,15,15,L0|L1},
	{&Upd7801::ADDX_Dm,       2,15,15,L0|L1}, {&Upd7801::ADDX_Hm,       2,15,15,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::ONAX_B,        2,15,15,L0|L1},
	{&Upd7801::ONAX_D,        2,15,15,L0|L1}, {&Upd7801::ONAX_H,        2,15,15,L0|L1},
	{&Upd7801::ONAX_Dp,       2,15,15,L0|L1}, {&Upd7801::ONAX_Hp,       2,15,15,L0|L1},
	{&Upd7801::ONAX_Dm,       2,15,15,L0|L1}, {&Upd7801::ONAX_Hm,       2,15,15,L0|L1},

	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::ADCX_B,        2,15,15,L0|L1},
	{&Upd7801::ADCX_D,        2,15,15,L0|L1}, {&Upd7801::ADCX_H,        2,15,15,L0|L1},
	{&Upd7801::ADCX_Dp,       2,15,15,L0|L1}, {&Upd7801::ADCX_Hp,       2,15,15,L0|L1},
	{&Upd7801::ADCX_Dm,       2,15,15,L0|L1}, {&Upd7801::ADCX_Hm,       2,15,15,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::OFFAX_B,       2,15,15,L0|L1},
	{&Upd7801::OFFAX_D,       2,15,15,L0|L1}, {&Upd7801::OFFAX_H,       2,15,15,L0|L1},
	{&Upd7801::OFFAX_Dp,      2,15,15,L0|L1}, {&Upd7801::OFFAX_Hp,      2,15,15,L0|L1},
	{&Upd7801::OFFAX_Dm,      2,15,15,L0|L1}, {&Upd7801::OFFAX_Hm,      2,15,15,L0|L1},

	/* 0xE0 - 0xFF */
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::SUBX_B,        2,15,15,L0|L1},
	{&Upd7801::SUBX_D,        2,15,15,L0|L1}, {&Upd7801::SUBX_H,        2,15,15,L0|L1},
	{&Upd7801::SUBX_Dp,       2,15,15,L0|L1}, {&Upd7801::SUBX_Hp,       2,15,15,L0|L1},
	{&Upd7801::SUBX_Dm,       2,15,15,L0|L1}, {&Upd7801::SUBX_Hm,       2,15,15,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::NEAX_B,        2,15,15,L0|L1},
	{&Upd7801::NEAX_D,        2,15,15,L0|L1}, {&Upd7801::NEAX_H,        2,15,15,L0|L1},
	{&Upd7801::NEAX_Dp,       2,15,15,L0|L1}, {&Upd7801::NEAX_Hp,       2,15,15,L0|L1},
	{&Upd7801::NEAX_Dm,       2,15,15,L0|L1}, {&Upd7801::NEAX_Hm,       2,15,15,L0|L1},

	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::SBBX_B,        2,15,15,L0|L1},
	{&Upd7801::SBBX_D,        2,15,15,L0|L1}, {&Upd7801::SBBX_H,        2,15,15,L0|L1},
	{&Upd7801::SBBX_Dp,       2,15,15,L0|L1}, {&Upd7801::SBBX_Hp,       2,15,15,L0|L1},
	{&Upd7801::SBBX_Dm,       2,15,15,L0|L1}, {&Upd7801::SBBX_Hm,       2,15,15,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::EQAX_B,        2,15,15,L0|L1},
	{&Upd7801::EQAX_D,        2,15,15,L0|L1}, {&Upd7801::EQAX_H,        2,15,15,L0|L1},
	{&Upd7801::EQAX_Dp,       2,15,15,L0|L1}, {&Upd7801::EQAX_Hp,       2,15,15,L0|L1},
	{&Upd7801::EQAX_Dm,       2,15,15,L0|L1}, {&Upd7801::EQAX_Hm,       2,15,15,L0|L1}
};

const Upd7801::opcode_s Upd7801::s_op74_78c06[256] =
{
	/* 0x00 - 0x1F */
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},

	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},

	/* 0x20 - 0x3F */
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},

	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},

	/* 0x40 - 0x5F */
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},

	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},

	/* 0x60 - 0x7F */
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},

	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},

	/* 0x80 - 0x9F */
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::ANAW_wa,       3,14,14,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},

	{&Upd7801::XRAW_wa,       3,14,14,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::ORAW_wa,       3,14,14,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},

	/* 0xA0 - 0xBF */
	{&Upd7801::ADDNCW_wa,     3,14,14,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::GTAW_wa,       3,14,14,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},

	{&Upd7801::SUBNBW_wa,     3,14,14,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::LTAW_wa,       3,14,14,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},

	/* 0xC0 - 0xDF */
	{&Upd7801::ADDW_wa,       3,14,14,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::ONAW_wa,       3,14,14,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},

	{&Upd7801::ADCW_wa,       3,14,14,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::OFFAW_wa,      3,14,14,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},

	/* 0xE0 - 0xFF */
	{&Upd7801::SUBW_wa,       3,14,14,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::NEAW_wa,       3,14,14,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},

	{&Upd7801::SBBW_wa,       3,14,14,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::EQAW_wa,       3,14,14,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1},
	{&Upd7801::illegal2,      2,12,12,L0|L1}, {&Upd7801::illegal2,      2,12,12,L0|L1}
};

const Upd7801::opcode_s Upd7801::s_opXX_78c06[256] =
{
	/* 0x00 - 0x1F */
	{&Upd7801::NOP,           1, 6, 6,L0|L1}, {&Upd7801::HLT,           1, 6, 6,L0|L1},
	{&Upd7801::INX_SP,        1, 9, 9,L0|L1}, {&Upd7801::DCX_SP,        1, 9, 9,L0|L1},
	{&Upd7801::LXI_S_w,       3,16,16,L0|L1}, {&Upd7801::ANIW_wa_xx,    3,22,22,L0|L1},
	{&Upd7801::illegal,       1, 6, 6,L0|L1}, {&Upd7801::ANI_A_xx,      2,11,11,L0|L1},
	{&Upd7801::RET,           1,12,12,L0|L1}, {&Upd7801::SIO,           1, 6, 6,L0|L1},
	{&Upd7801::MOV_A_B,       1, 6, 6,L0|L1}, {&Upd7801::MOV_A_C,       1, 6, 6,L0|L1},
	{&Upd7801::MOV_A_D,       1, 6, 6,L0|L1}, {&Upd7801::MOV_A_E,       1, 6, 6,L0|L1},
	{&Upd7801::MOV_A_H,       1, 6, 6,L0|L1}, {&Upd7801::MOV_A_L,       1, 6, 6,L0|L1},

	{&Upd7801::illegal,       1, 6, 6,L0|L1}, {&Upd7801::illegal,       1, 6, 6,L0|L1},
	{&Upd7801::INX_BC,        1, 9, 9,L0|L1}, {&Upd7801::DCX_BC,        1, 9, 9,L0|L1},
	{&Upd7801::LXI_B_w,       3,16,16,L0|L1}, {&Upd7801::ORIW_wa_xx,    3,22,2,L0|L1},
	{&Upd7801::XRI_A_xx,      2,11,11,L0|L1}, {&Upd7801::ORI_A_xx,      2,11,11,L0|L1},
	{&Upd7801::RETS,          1,12,12,L0|L1}, {&Upd7801::STM,           1, 6, 6,L0|L1},
	{&Upd7801::MOV_B_A,       1, 6, 6,L0|L1}, {&Upd7801::MOV_C_A,       1, 6, 6,L0|L1},
	{&Upd7801::MOV_D_A,       1, 6, 6,L0|L1}, {&Upd7801::MOV_E_A,       1, 6, 6,L0|L1},
	{&Upd7801::MOV_H_A,       1, 6, 6,L0|L1}, {&Upd7801::MOV_L_A,       1, 6, 6,L0|L1},

	/* 0x20 - 0x3F */
	{&Upd7801::INRW_wa,       2,17,17,L0|L1}, {&Upd7801::illegal,       1, 4, 4,L0|L1},
	{&Upd7801::INX_DE,        1, 9, 9,L0|L1}, {&Upd7801::DCX_DE,        1, 9, 9,L0|L1},
	{&Upd7801::LXI_D_w,       3,16,16,L0|L1}, {&Upd7801::GTIW_wa_xx,    3,19,19,L0|L1},
	{&Upd7801::ADINC_A_xx,    2,11,11,L0|L1}, {&Upd7801::GTI_A_xx,      2,11,11,L0|L1},
	{&Upd7801::LDAW_wa,       2,14,14,L0|L1}, {&Upd7801::LDAX_B,        1, 9, 9,L0|L1},
	{&Upd7801::LDAX_D,        1, 9, 9,L0|L1}, {&Upd7801::LDAX_H,        1, 9, 9,L0|L1},
	{&Upd7801::LDAX_Dp,       1, 9, 9,L0|L1}, {&Upd7801::LDAX_Hp,       1, 9, 9,L0|L1},
	{&Upd7801::LDAX_Dm,       1, 9, 9,L0|L1}, {&Upd7801::LDAX_Hm,       1, 9, 9,L0|L1},

	{&Upd7801::DCRW_wa,       2,17,17,L0|L1}, {&Upd7801::illegal,       1, 4, 4,L0|L1},
	{&Upd7801::INX_HL,        1, 9, 9,L0|L1}, {&Upd7801::DCX_HL,        1, 9, 9,L0|L1},
	{&Upd7801::LXI_H_w,       3,16,16,   L1}, {&Upd7801::LTIW_wa_xx,    3,19,19,L0|L1},
	{&Upd7801::SUINB_A_xx,    2,11,11,L0|L1}, {&Upd7801::LTI_A_xx,      2,11,11,L0|L1},
	{&Upd7801::STAW_wa,       2,14,14,L0|L1}, {&Upd7801::STAX_B,        1, 9, 9,L0|L1},
	{&Upd7801::STAX_D,        1, 9, 9,L0|L1}, {&Upd7801::STAX_H,        1, 9, 9,L0|L1},
	{&Upd7801::STAX_Dp,       1, 9, 9,L0|L1}, {&Upd7801::STAX_Hp,       1, 9, 9,L0|L1},
	{&Upd7801::STAX_Dm,       1, 9, 9,L0|L1}, {&Upd7801::STAX_Hm,       1, 9, 9,L0|L1},

	/* 0x40 - 0x5F */
	{&Upd7801::illegal,       1, 6, 6,L0|L1}, {&Upd7801::INR_A,         1, 6, 6,L0|L1},
	{&Upd7801::INR_B,         1, 6, 6,L0|L1}, {&Upd7801::INR_C,         1, 6, 6,L0|L1},
	{&Upd7801::CALL_w,        3,22,22,L0|L1}, {&Upd7801::ONIW_wa_xx,    3,19,19,L0|L1},
	{&Upd7801::ADI_A_xx,      2,11,11,L0|L1}, {&Upd7801::ONI_A_xx,      2,11,11,L0|L1},
	{&Upd7801::PRE_48,        1, 0, 0,L0|L1}, {&Upd7801::illegal,       1, 6, 6,L0|L1},
	{&Upd7801::illegal,       1, 6, 6,L0|L1}, {&Upd7801::illegal,       1, 6, 6,L0|L1},
	{&Upd7801::PRE_4C,        1, 0, 0,L0|L1}, {&Upd7801::PRE_4D,        1, 0, 0,L0|L1},
	{&Upd7801::JRE,           2,17,17,L0|L1}, {&Upd7801::JRE,           2,17,17,L0|L1},

	{&Upd7801::illegal,       1, 6, 6,L0|L1}, {&Upd7801::DCR_A,         1, 6, 6,L0|L1},
	{&Upd7801::DCR_B,         1, 6, 6,L0|L1}, {&Upd7801::DCR_C,         1, 6, 6,L0|L1},
	{&Upd7801::JMP_w,         3,16,16,L0|L1}, {&Upd7801::OFFIW_wa_xx,   3,19,19,L0|L1},
	{&Upd7801::ACI_A_xx,      2,11,11,L0|L1}, {&Upd7801::OFFI_A_xx,     2,11,11,L0|L1},
	{&Upd7801::illegal,       1, 6, 6,L0|L1}, {&Upd7801::illegal,       1, 6, 6,L0|L1},
	{&Upd7801::illegal,       1, 6, 6,L0|L1}, {&Upd7801::illegal,       1, 6, 6,L0|L1},
	{&Upd7801::illegal,       1, 6, 6,L0|L1}, {&Upd7801::illegal,       1, 6, 6,L0|L1},
	{&Upd7801::illegal,       1, 6, 6,L0|L1}, {&Upd7801::illegal,       1, 6, 6,L0|L1},

	/* 0x60 - 0x7F */
	{&Upd7801::PRE_60,        1, 0, 0,L0|L1}, {&Upd7801::DAA,           1, 6, 6,L0|L1},
	{&Upd7801::RETI,          1,15,15,L0|L1}, {&Upd7801::CALB,          2,13,13,L0|L1},
	{&Upd7801::PRE_64,        1, 0, 0,L0|L1}, {&Upd7801::NEIW_wa_xx,    3,19,19,L0|L1},
	{&Upd7801::SUI_A_xx,      2,11,11,L0|L1}, {&Upd7801::NEI_A_xx,      2,11,11,L0|L1},
	{&Upd7801::illegal,       1, 6, 6,L0|L1}, {&Upd7801::MVI_A_xx,      2,11,11,L0   },
	{&Upd7801::MVI_B_xx,      2,11,11,L0|L1}, {&Upd7801::MVI_C_xx,      2,11,11,L0|L1},
	{&Upd7801::MVI_D_xx,      2,11,11,L0|L1}, {&Upd7801::MVI_E_xx,      2,11,11,L0|L1},
	{&Upd7801::MVI_H_xx,      2,11,11,L0|L1}, {&Upd7801::MVI_L_xx,      2,11,11,   L1},

	{&Upd7801::PRE_70,        1, 0, 0,L0|L1}, {&Upd7801::MVIW_wa_xx,    3,13,13,L0|L1},
	{&Upd7801::SOFTI,         1,19,19,L0|L1}, {&Upd7801::JB,            1, 6, 6,L0|L1},
	{&Upd7801::PRE_74,        1, 0, 0,L0|L1}, {&Upd7801::EQIW_wa_xx,    3,19,19,L0|L1},
	{&Upd7801::SBI_A_xx,      2,11,11,L0|L1}, {&Upd7801::EQI_A_xx,      2,11,11,L0|L1},
	{&Upd7801::CALF,          2,17,17,L0|L1}, {&Upd7801::CALF,          2,17,17,L0|L1},
	{&Upd7801::CALF,          2,17,17,L0|L1}, {&Upd7801::CALF,          2,17,17,L0|L1},
	{&Upd7801::CALF,          2,17,17,L0|L1}, {&Upd7801::CALF,          2,17,17,L0|L1},
	{&Upd7801::CALF,          2,17,17,L0|L1}, {&Upd7801::CALF,          2,17,17,L0|L1},

	/* 0x80 - 0x9F */
	{&Upd7801::CALT_7801,     1,19,19,L0|L1}, {&Upd7801::CALT_7801,     1,19,19,L0|L1},
	{&Upd7801::CALT_7801,     1,19,19,L0|L1}, {&Upd7801::CALT_7801,     1,19,19,L0|L1},
	{&Upd7801::CALT_7801,     1,19,19,L0|L1}, {&Upd7801::CALT_7801,     1,19,19,L0|L1},
	{&Upd7801::CALT_7801,     1,19,19,L0|L1}, {&Upd7801::CALT_7801,     1,19,19,L0|L1},
	{&Upd7801::CALT_7801,     1,19,19,L0|L1}, {&Upd7801::CALT_7801,     1,19,19,L0|L1},
	{&Upd7801::CALT_7801,     1,19,19,L0|L1}, {&Upd7801::CALT_7801,     1,19,19,L0|L1},
	{&Upd7801::CALT_7801,     1,19,19,L0|L1}, {&Upd7801::CALT_7801,     1,19,19,L0|L1},
	{&Upd7801::CALT_7801,     1,19,19,L0|L1}, {&Upd7801::CALT_7801,     1,19,19,L0|L1},

	{&Upd7801::CALT_7801,     1,19,19,L0|L1}, {&Upd7801::CALT_7801,     1,19,19,L0|L1},
	{&Upd7801::CALT_7801,     1,19,19,L0|L1}, {&Upd7801::CALT_7801,     1,19,19,L0|L1},
	{&Upd7801::CALT_7801,     1,19,19,L0|L1}, {&Upd7801::CALT_7801,     1,19,19,L0|L1},
	{&Upd7801::CALT_7801,     1,19,19,L0|L1}, {&Upd7801::CALT_7801,     1,19,19,L0|L1},
	{&Upd7801::CALT_7801,     1,19,19,L0|L1}, {&Upd7801::CALT_7801,     1,19,19,L0|L1},
	{&Upd7801::CALT_7801,     1,19,19,L0|L1}, {&Upd7801::CALT_7801,     1,19,19,L0|L1},
	{&Upd7801::CALT_7801,     1,19,19,L0|L1}, {&Upd7801::CALT_7801,     1,19,19,L0|L1},
	{&Upd7801::CALT_7801,     1,19,19,L0|L1}, {&Upd7801::CALT_7801,     1,19,19,L0|L1},

	/* 0xA0 - 0xBF */
	{&Upd7801::CALT_7801,     1,19,19,L0|L1}, {&Upd7801::CALT_7801,     1,19,19,L0|L1},
	{&Upd7801::CALT_7801,     1,19,19,L0|L1}, {&Upd7801::CALT_7801,     1,19,19,L0|L1},
	{&Upd7801::CALT_7801,     1,19,19,L0|L1}, {&Upd7801::CALT_7801,     1,19,19,L0|L1},
	{&Upd7801::CALT_7801,     1,19,19,L0|L1}, {&Upd7801::CALT_7801,     1,19,19,L0|L1},
	{&Upd7801::CALT_7801,     1,19,19,L0|L1}, {&Upd7801::CALT_7801,     1,19,19,L0|L1},
	{&Upd7801::CALT_7801,     1,19,19,L0|L1}, {&Upd7801::CALT_7801,     1,19,19,L0|L1},
	{&Upd7801::CALT_7801,     1,19,19,L0|L1}, {&Upd7801::CALT_7801,     1,19,19,L0|L1},
	{&Upd7801::CALT_7801,     1,19,19,L0|L1}, {&Upd7801::CALT_7801,     1,19,19,L0|L1},

	{&Upd7801::CALT_7801,     1,19,19,L0|L1}, {&Upd7801::CALT_7801,     1,19,19,L0|L1},
	{&Upd7801::CALT_7801,     1,19,19,L0|L1}, {&Upd7801::CALT_7801,     1,19,19,L0|L1},
	{&Upd7801::CALT_7801,     1,19,19,L0|L1}, {&Upd7801::CALT_7801,     1,19,19,L0|L1},
	{&Upd7801::CALT_7801,     1,19,19,L0|L1}, {&Upd7801::CALT_7801,     1,19,19,L0|L1},
	{&Upd7801::CALT_7801,     1,19,19,L0|L1}, {&Upd7801::CALT_7801,     1,19,19,L0|L1},
	{&Upd7801::CALT_7801,     1,19,19,L0|L1}, {&Upd7801::CALT_7801,     1,19,19,L0|L1},
	{&Upd7801::CALT_7801,     1,19,19,L0|L1}, {&Upd7801::CALT_7801,     1,19,19,L0|L1},
	{&Upd7801::CALT_7801,     1,19,19,L0|L1}, {&Upd7801::CALT_7801,     1,19,19,L0|L1},

	/* 0xC0 - 0xDF */
	{&Upd7801::JR,            1,12,12,L0|L1}, {&Upd7801::JR,            1,12,12,L0|L1},
	{&Upd7801::JR,            1,12,12,L0|L1}, {&Upd7801::JR,            1,12,12,L0|L1},
	{&Upd7801::JR,            1,12,12,L0|L1}, {&Upd7801::JR,            1,12,12,L0|L1},
	{&Upd7801::JR,            1,12,12,L0|L1}, {&Upd7801::JR,            1,12,12,L0|L1},
	{&Upd7801::JR,            1,12,12,L0|L1}, {&Upd7801::JR,            1,12,12,L0|L1},
	{&Upd7801::JR,            1,12,12,L0|L1}, {&Upd7801::JR,            1,12,12,L0|L1},
	{&Upd7801::JR,            1,12,12,L0|L1}, {&Upd7801::JR,            1,12,12,L0|L1},
	{&Upd7801::JR,            1,12,12,L0|L1}, {&Upd7801::JR,            1,12,12,L0|L1},

	{&Upd7801::JR,            1,12,12,L0|L1}, {&Upd7801::JR,            1,12,12,L0|L1},
	{&Upd7801::JR,            1,12,12,L0|L1}, {&Upd7801::JR,            1,12,12,L0|L1},
	{&Upd7801::JR,            1,12,12,L0|L1}, {&Upd7801::JR,            1,12,12,L0|L1},
	{&Upd7801::JR,            1,12,12,L0|L1}, {&Upd7801::JR,            1,12,12,L0|L1},
	{&Upd7801::JR,            1,12,12,L0|L1}, {&Upd7801::JR,            1,12,12,L0|L1},
	{&Upd7801::JR,            1,12,12,L0|L1}, {&Upd7801::JR,            1,12,12,L0|L1},
	{&Upd7801::JR,            1,12,12,L0|L1}, {&Upd7801::JR,            1,12,12,L0|L1},
	{&Upd7801::JR,            1,12,12,L0|L1}, {&Upd7801::JR,            1,12,12,L0|L1},

	/* 0xE0 - 0xFF */
	{&Upd7801::JR,            1,12,12,L0|L1}, {&Upd7801::JR,            1,12,12,L0|L1},
	{&Upd7801::JR,            1,12,12,L0|L1}, {&Upd7801::JR,            1,12,12,L0|L1},
	{&Upd7801::JR,            1,12,12,L0|L1}, {&Upd7801::JR,            1,12,12,L0|L1},
	{&Upd7801::JR,            1,12,12,L0|L1}, {&Upd7801::JR,            1,12,12,L0|L1},
	{&Upd7801::JR,            1,12,12,L0|L1}, {&Upd7801::JR,            1,12,12,L0|L1},
	{&Upd7801::JR,            1,12,12,L0|L1}, {&Upd7801::JR,            1,12,12,L0|L1},
	{&Upd7801::JR,            1,12,12,L0|L1}, {&Upd7801::JR,            1,12,12,L0|L1},
	{&Upd7801::JR,            1,12,12,L0|L1}, {&Upd7801::JR,            1,12,12,L0|L1},

	{&Upd7801::JR,            1,12,12,L0|L1}, {&Upd7801::JR,            1,12,12,L0|L1},
	{&Upd7801::JR,            1,12,12,L0|L1}, {&Upd7801::JR,            1,12,12,L0|L1},
	{&Upd7801::JR,            1,12,12,L0|L1}, {&Upd7801::JR,            1,12,12,L0|L1},
	{&Upd7801::JR,            1,12,12,L0|L1}, {&Upd7801::JR,            1,12,12,L0|L1},
	{&Upd7801::JR,            1,12,12,L0|L1}, {&Upd7801::JR,            1,12,12,L0|L1},
	{&Upd7801::JR,            1,12,12,L0|L1}, {&Upd7801::JR,            1,12,12,L0|L1},
	{&Upd7801::JR,            1,12,12,L0|L1}, {&Upd7801::JR,            1,12,12,L0|L1},
	{&Upd7801::JR,            1,12,12,L0|L1}, {&Upd7801::JR,            1,12,12,L0|L1}
};

