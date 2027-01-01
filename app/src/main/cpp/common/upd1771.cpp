// PocketPlug - NEC uPD1771C. See upd1771.h (made by a script from MAME's cpu/upd177x).
// SPDX-License-Identifier: BSD-3-Clause
// copyright-holders:Wilbert Pol
#include "upd1771.h"

static constexpr int MD0_3264_BIT = 0;
static constexpr int MD0_TN_BIT = 1;
static constexpr int MD0_NS_BIT = 2;
static constexpr int MD0_NSF1_BIT = 3;
static constexpr int MD0_NSF2_BIT = 4;
static constexpr int MD0_OUT_BIT = 5;
static constexpr int MD0_IF_BIT = 6;
static constexpr int MD1_NSF3_BIT = 0;
static constexpr int MD1_TIME_BIT = 1;
static constexpr int MD1_EXT_BIT = 2;

static constexpr int VECTOR_TONE1 = 0x20;
static constexpr int VECTOR_TONE2 = 0x24;
static constexpr int VECTOR_TONE3 = 0x28;
static constexpr int VECTOR_TONE4 = 0x2c;
static constexpr int VECTOR_NOISE = 0x48;
static constexpr int VECTOR_EXT   = 0x60;
static constexpr int VECTOR_TIME  = 0x80;

static constexpr int STACK_START = 0x20;



void Upd1771::op0xxx(uint16_t opcode)
{
	switch (opcode)
	{
	case 0x0000:  // NOP
		break;
	case 0x0002:  // OUT PA
		s.pa = s.a;
		break;
	case 0x0004:  // OUT PB
		s.pb = s.a;
		m_pb_out_cb(s.pb);
		break;
	case 0x0008:  // MOV X,RG
		s.x = s.pnc1 & 0x7f;
		break;
	case 0x0201:  // MOV N,A
		s.n = s.a;
		break;
	case 0x0208:  // MOV X,A
		s.x = s.a & 0x7f;
		break;
	case 0x0401:  // IN PA
		s.a = s.pa;
		break;
	case 0x0402:  // IN PB
		s.a = s.pb;
		break;
	case 0x0404:  // RAR
		s.a = ((s.a & 0x01) << 7) | (s.a >> 1);
		break;
	case 0x0408:  // RAL
		s.a = ((s.a & 0x80) >> 7) | (s.a << 1);
		break;
	case 0x0502:  // OUT DA
		s.dac = (s.ss ^ s.ts) ? ~s.a : s.a;
		s.dac_sign = s.ss;
		break;
	case 0x0504:  // MUL1
		if (!bit(s.y, 0))
		{
			s.a = s.a >> 1;
		}
		s.y = s.y >> 1;
		break;
	case 0x050c:  // MUL2, usually gets executed 5 times to calculate X * (Y / 32)
		if (bit(s.y, 0))
		{
			s.a = (s.a + s.x) >> 1;
		}
		else
		{
			s.a = s.a >> 1;
		}
		s.y = s.y >> 1;
		break;
	case 0x0800:  // RET
		s.sp = (s.sp - 1) & 0x07;
		s.pc = (s.ram[STACK_START + (s.sp * 2) + 1] << 8) | s.ram[STACK_START + (s.sp * 2)];
		break;
	case 0x090f:  // RETI
		s.sp = (s.sp - 1) & 0x07;
		s.pc = (s.ram[STACK_START + (s.sp * 2) + 1] << 8) | s.ram[STACK_START + (s.sp * 2)];
		s.a = s.a_save;
		s.skip = s.skip_save;
		s.tn_int = false;
		break;

	default: break;
	}
}

void Upd1771::op1xxx(uint16_t opcode)
{
	switch (opcode & 0x0e0f)
	{
	case 0x0000:  // MOV Y,Rr
		s.y = s.ram[(opcode >> 4) & 0x1f] & 0x1f;
		break;
	case 0x0005:  // MOV A,Rr
		s.a = s.ram[(opcode >> 4) & 0x1f];
		break;
	case 0x0201:  // MOV Rr,A
		s.ram[(opcode >> 4) & 0x1f] = s.a;
		break;
	case 0x0409:  // MIX Rr
	case 0x0509:  // MIX Rr
		s.ns = bit(s.md0, MD0_NSF1_BIT) ? bit(s.pnc2 , 2) : false;
		if (s.ts ^ s.ns)
		{
			s.ss = s.ts ^ ((s.ram[(opcode >> 4) & 0x1f] < s.a) ? true : false);
			s.a = s.ram[(opcode >> 4) & 0x1f] - s.a;
		}
		else
		{
			s.ss = s.ts ^ ((s.ram[(opcode >> 4) & 0x1f] + s.a > 255) ? true : false);
			s.a = s.ram[(opcode >> 4) & 0x1f] + s.a;
		}
		break;
	case 0x0601:  // MOV (H),A
		s.ram[s.h] = s.a;
		break;
	case 0x0801:  // TBL0 A,(Rr)
	case 0x0901:  // TBL0 A,(Rr)
		{
			const uint8_t reg = (opcode >> 4) & 0x1e;
			const uint16_t addr = (s.ram[reg + 1] << 8) | s.ram[reg];
			const uint16_t data = word(addr >> 1);
			s.a = bit(addr, 0) ? data >> 8 : data & 0xff;
		}
		m_cycle();
		break;
	case 0x0802:  // TBL0 X,(Rr)
	case 0x0902:  // TBL0 X,(Rr)
		{
			const uint8_t reg = (opcode >> 4) & 0x1e;
			const uint16_t addr = (s.ram[reg + 1] << 8) | s.ram[reg];
			const uint16_t data = word(addr >> 1);
			s.x = bit(addr, 0) ? (data >> 8) : data;
			s.ts = bit(s.x, 7);
			s.x &= 0x7f;
		}
		m_cycle();
		break;

	default: break;
	}
}

void Upd1771::op2xxx(uint16_t opcode)
{
	switch (opcode & 0x0f00)
	{
	case 0x0100:  // MVI MD0,A
		s.md0 = opcode & 0x7f;
		set_noise_counter_bit();
		break;
	default: break;
	}
}

void Upd1771::op3xxx(uint16_t opcode)
{
	switch (opcode & 0x0f00)
	{
	case 0x0400:  // MVI A,n
		s.a = opcode & 0xff;
		break;
	case 0x0800:
		if (!(opcode & 0x00c0))
		{
			s.h = opcode & 0x3f;
		}
		break;
	default: break;
	}
}

void Upd1771::op7xxx(uint16_t opcode)
{
	// CALL
	s.ram[STACK_START + (s.sp * 2) + 1] = s.pc >> 8;
	s.ram[STACK_START + (s.sp * 2)] = s.pc & 0xff;
	s.sp = (s.sp + 1) & 0x07;
	s.pc = (s.pc & 0xf000) | (opcode & 0x0fff);
}

void Upd1771::op89xxx(uint16_t opcode)
{
	switch (opcode & 0x1f00)
	{
	case 0x0000:  // ADI A,n
		s.a = s.a + (opcode & 0xff);
		break;
	case 0x0200:  // ANDI A,n
		s.a = s.a & (opcode & 0xff);
		break;
	case 0x0600:  // ORI A,n
		s.a = s.a | (opcode & 0xff);
		break;
	case 0x0800:  // ADIS A,n
		s.a = s.a + (opcode & 0xff);
		s.skip = (s.a < (opcode & 0xff));
		break;
	case 0x0c00:  // SBIS A,n
		s.skip = s.a < (opcode & 0xff);
		s.a = s.a - (opcode & 0xff);
		break;
	case 0x0e00:  // XORI A,n
		s.a = s.a ^ (opcode & 0xff);
		break;
	case 0x1000:  // TADI NC A,n
		s.skip = (s.a + (opcode & 0xff) < 0x100);
		break;
	case 0x1400:  // TSBI NC A,n
		s.skip = (s.a >= (opcode & 0xff));
		break;
	case 0x1600:  // TSBI NZ A,n
		s.skip = (s.a != (opcode & 0xff));
		break;
	case 0x1a00:  // TANDI Z A,n
		s.skip = (s.a & (opcode & 0xff)) == 0;
		break;
	case 0x1c00:  // TSBI C A,n
		s.skip = (s.a < (opcode & 0xff));
		break;

	default: break;
	}
}

void Upd1771::opabxxx(uint16_t opcode)
{
	switch (opcode & 0x1f00)
	{
	case 0x0d00:  // SBS H,n
		{
			uint8_t old_h = s.h;
			s.h = (s.h - (opcode & 0x3f)) & 0x3f;
			if (old_h < s.h)
			{
				s.skip = true;
			}
		}
		break;
	case 0x1200:  // TANDI NZ (H),n
		s.skip = (s.ram[s.h] & (opcode & 0xff));
		break;
	case 0x1a00:  // TANDI Z (H),n
		s.skip = (s.ram[s.h] & (opcode & 0xff)) == 0;
		break;
	case 0x1f00:  // TSB Z H,n
		s.skip = (s.h == (opcode & 0xff));
		break;

	default: break;
	}
}

void Upd1771::opcdxxx(uint16_t opcode)
{
	switch (opcode & 0x1e0f)
	{
	case 0x0008:  // AD Rr,A
		s.ram[(opcode >> 4) & 0x1f] += s.a;
		break;
	case 0x1e00:  // TSB Z A,Rr
		s.skip = (s.a == s.ram[(opcode >> 4) & 0x1f]);
		break;
	case 0x0000:  // AD A,Rr
		s.a += s.ram[(opcode >> 4) & 0x1f];
		break;

	default: break;
	}
}

void Upd1771::opefxxx(uint16_t opcode)
{
	switch (opcode & 0x1e00)
	{
	case 0x0000:  // ADI Rr,n
		s.ram[(opcode >> 4) & 0x1f] += (opcode & 0x0f);
		break;
	case 0x0200:  // ADIS Rr,n
		s.ram[(opcode >> 4) & 0x1f] += (opcode & 0x0f);
		s.skip = (s.ram[(opcode >> 4) & 0x1f] < (opcode & 0x0f));
		break;
	case 0x0400:  // SBI Rr,n
		s.ram[(opcode >> 4) & 0x1f] -= (opcode & 0x0f);
		break;
	case 0x0600:  // SBIS Rr,n
		s.skip = (s.ram[(opcode >> 4) & 0x1f] < (opcode & 0x0f));
		s.ram[(opcode >> 4) & 0x1f] -= (opcode & 0x0f);
		break;
	case 0x0800:  // TADI NC Rr,n
		s.skip = (s.ram[(opcode >> 4) & 0x1f] + (opcode & 0x0f) < 0x100);
		break;
	case 0x0c00:  // TSBI NC Rr,n
		s.skip = (s.ram[(opcode >> 4) & 0x1f] >= (opcode & 0x0f));
		break;
	case 0x0e00:  // TSBI C Rr,n
		s.skip = (s.ram[(opcode >> 4) & 0x1f] < (opcode & 0x0f));
		break;
	case 0x1200:  // ADIMS Rr,n
		{
			const uint8_t reg = (opcode >> 4) & 0x1f;
			if (bit(s.md0, 0))
			{
				s.skip = ((s.ram[reg] & 0x3f) + (opcode & 0x0f)) > 0x3f;
				s.ram[reg] = (s.ram[reg] & 0xc0) | ((s.ram[reg] + (opcode & 0x0f)) & 0x3f);
			}
			else
			{
				s.skip = ((s.ram[reg] & 0x1f) + (opcode & 0x0f)) > 0x1f;
				s.ram[reg] = (s.ram[reg] & 0xe0) | ((s.ram[reg] + (opcode & 0x0f)) & 0x1f);
			}
		}
		break;

	default: break;
	}
}

void Upd1771::handle_timer()
{
	if (s.n >= 8)
	{
		if (s.timer == 0 || !--s.timer)
		{
			if (bit(s.md0, MD0_TN_BIT) && !s.tn_int)
			{
				// Trigger TN IRQ
				s.ram[STACK_START + (s.sp * 2) + 1] = s.pc >> 8;
				s.ram[STACK_START + (s.sp * 2)] = s.pc & 0xff;
				s.sp = (s.sp + 1) & 0x07;
				s.skip_save = s.skip;
				s.skip = false;
				s.a_save = s.a;
				if (s.n >= 0x40)
				{
					s.pc = VECTOR_TONE4;
				}
				else if (s.n >= 0x20)
				{
					s.pc = VECTOR_TONE3;
				}
				else if (s.n >= 0x10)
				{
					s.pc = VECTOR_TONE2;
				}
				else
				{
					s.pc = VECTOR_TONE1;
				}
				s.tn_int = true;
			}
			if (s.n >= 0x40)
			{
				s.timer = s.n;
			}
			else if (s.n >= 0x20)
			{
				s.timer = s.n * 2;
			}
			else if (s.n >= 0x10)
			{
				s.timer = s.n * 4;
			}
			else
			{
				s.timer = s.n * 8;
			}
		}
	}
}

void Upd1771::set_noise_counter_bit()
{
	if (bit(s.md0, MD0_NSF2_BIT))
	{
		s.noise_counter_bit = (bit(s.md1, MD1_NSF3_BIT)) ? 5 : 8;
	}
	else
	{
		s.noise_counter_bit = (bit(s.md1, MD1_NSF3_BIT)) ? 6 : 9;
	}
}

void Upd1771::m_cycle()
{
	m_icount -= 8;
	const uint16_t old_counter = s.counter;
	s.counter++;
	const uint16_t counter_diff = old_counter ^ s.counter;
	if (bit(counter_diff, 9))
	{
		if (bit(s.md1, MD1_TIME_BIT))
		{
		}
	}
	if (bit(counter_diff, s.noise_counter_bit))
	{
		s.pnc1 = ((s.pnc1 << 1) | ((bit(s.pnc1, 6) ^ bit(s.pnc1, 5)) ? 1 : 0)) & 0x7f;
		if (bit(s.md0, MD0_NSF1_BIT))
		{
			s.pnc2 = (s.pnc2 << 1) | (bit(s.pnc2, 0) ? 0 : 1);
		}
		else
		{
			s.pnc2 = (s.pnc2 << 1) | ((bit(s.pnc2, 2) ^ bit(s.pnc2, 1)) ? 0 : 1);
		}

		if (bit(s.md0, MD0_NS_BIT))
		{
		}
	}
}

void Upd1771::execute_run()
{
	do
	{
		handle_timer();
		if (!s.skip)
		{
			uint16_t opcode = word(s.pc++);
			switch (opcode & 0xf000)
			{
			case 0x0000: op0xxx(opcode); break;
			case 0x1000: op1xxx(opcode); break;
			case 0x2000: op2xxx(opcode); break;
			case 0x3000: op3xxx(opcode); break;
			case 0x4000: s.ram[(opcode >> 8) & 0x1f] = opcode & 0xff; break;  // MVI Rr,n
			case 0x5000: s.ram[(opcode >> 8) & 0x1f] = opcode & 0xff; break;  // MVI Rr,n
			case 0x6000: s.pc = (s.pc & 0xf000) | (opcode & 0x0fff); break;  // JMP n
			case 0x7000: op7xxx(opcode); break;
			case 0x8000: op89xxx(opcode); break;
			case 0x9000: op89xxx(opcode); break;
			case 0xa000: opabxxx(opcode); break;
			case 0xb000: opabxxx(opcode); break;
			case 0xc000: opcdxxx(opcode); break;
			case 0xd000: opcdxxx(opcode); break;
			case 0xe000: opefxxx(opcode); break;
			case 0xf000: opefxxx(opcode); break;
			}
		}
		else
		{
			s.pc++;
			s.skip = false;
		}
		m_cycle();
	} while (m_icount > 0);
}

