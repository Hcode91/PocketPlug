// PocketPlug - Texas Instruments TMS7000 family. See tms7000.h.
// license:BSD-3-Clause
// copyright-holders:hap, Tim Lindner
#include "tms7000.h"

void Tms7000::init(const uint8_t* rom, uint32_t romSize, int ram, bool two, int divide, bool lvdp)
{
    m_rom = rom; m_romSize = romSize; m_ram = ram; m_two = two; m_divide = divide; m_lvdp = lvdp;
    s = State(); s.ddr[1] = 0xff; s.due[0] = s.due[1] = ~0ull;
}

void Tms7000::reset()
{
    s.idle = false;
    write_p(0x04, 0xff); write_p(0x06, 0xff);
    write_p(0x05, 0); write_p(0x09, 0); write_p(0x0b, 0);
    write_p(0x08, 0xff); write_p(0x0a, 0xff);
    m_sr = 0;
    write_p(0x00, 0);
    if (m_two) write_p(0x10, 0);
    m_sp = 0xff;
    execute_one(0xff);
    m_icount -= 3;
    s.cyc += uint64_t(-m_icount); m_icount = 0;
}

uint8_t Tms7000::rd(uint16_t a)
{
    if (a < 0x100) return a < m_ram ? s.ram[a] : 0;
    if (a >= 0x10000 - m_romSize) return m_rom[a - (0x10000 - m_romSize)];
    if (a < 0x10c || (m_two && a >= 0x110 && a < 0x118)) return pfr(a & 0xff);
    return read ? read(user, a) : 0xff;
}
void Tms7000::wr(uint16_t a, uint8_t d)
{
    if (a < 0x100) { if (a < m_ram) s.ram[a] = d; return; }
    if (a >= 0x10000 - m_romSize) return;
    if (a < 0x10c || (m_two && a >= 0x110 && a < 0x118)) { if (!m_two && (a == 0x104 || a == 0x105)) return; pfw(a & 0xff, d); return; }
    if (write) write(user, a, d);
}

uint8_t Tms7000::pfr(int a)
{
    switch (a) {
    case 0x00: case 0x10: return s.io[a >> 4];
    case 0x02: case 0x12: return uint8_t(s.decrementer[a >> 4]);
    case 0x03: return uint8_t(s.capture[0]);
    case 0x04: case 0x06: case 0x08: case 0x0a: {
        int p = a / 2 - 2;
        return uint8_t(((portIn ? portIn(user, p) : 0xff) & ~s.ddr[p]) | (s.latch[p] & s.ddr[p]));
    }
    case 0x05: case 0x09: case 0x0b: return s.ddr[a / 2 - 2];
    }
    return 0;
}
void Tms7000::pfw(int a, uint8_t d)
{
    switch (a) {
    case 0x00:
        s.io[0] = uint8_t((s.io[0] & (~d & 0x2a)) | (d & 0xd5));
        if (d & 0x02) flag_ext_interrupt(INT1);
        if (d & 0x20) flag_ext_interrupt(INT3);
        check_interrupts();
        break;
    case 0x10: s.io[1] = uint8_t((s.io[1] & (~d & 0x0a)) | (d & 0x05)); check_interrupts(); break;
    case 0x02: case 0x12: s.data[a >> 4] = d; break;
    case 0x03: d &= uint8_t(~0x20); s.control[0] = d; timerReload(0); break;
    case 0x13: s.control[1] = d; timerReload(1); break;
    case 0x04: case 0x06: case 0x08: case 0x0a: {
        int p = a / 2 - 2;
        if (portOut) portOut(user, p, d & s.ddr[p]);
        s.latch[p] = d;
        break;
    }
    case 0x05: case 0x09: case 0x0b: s.ddr[a / 2 - 2] = d; break;
    }
}

void Tms7000::line(int which, bool on)
{
    if (s.irq[which] == on) return;
    s.irq[which] = on;
    flag_ext_interrupt(which);
    if (on) { if (which == INT3) s.capture[0] = uint16_t(s.decrementer[0]); check_interrupts(); s.cyc += uint64_t(-m_icount); m_icount = 0; }
}

void Tms7000::do_interrupt(int irqline)
{
    if (s.idle) { m_icount -= 17; m_pc++; s.idle = false; } else m_icount -= 19;
    if (!irqline && s.held) { s.held = false; s.irq[INT1] = false; s.io[0] &= uint8_t(~2); }
    push8(m_sr); push16(m_pc); m_sr = 0;
    m_pc = read_mem16(uint16_t(0xfffc - irqline * 2));
}

void Tms7000::timerRun(int t)
{
    s.prescaler[t] = s.control[t] & 0x1f;
    if ((s.control[t] & 0xe0) == 0x80) s.due[t] = cycles() + uint64_t(16 / m_divide) * uint64_t(s.prescaler[t] + 1);
}
void Tms7000::timerReload(int t)
{
    s.due[t] = ~0ull;
    if (s.control[t] & 0x80) { s.decrementer[t] = s.data[t]; timerRun(t); }
}
void Tms7000::timerLow(int t)
{
    if (--s.decrementer[t] >= 0) return;
    timerReload(t);
    s.io[t] |= 0x08;
    if (!t && (s.control[1] & 0xa0) == 0xa0 && --s.prescaler[1] < 0) { s.prescaler[1] = s.control[1] & 0x1f; timerLow(1); }
}

void Tms7000::step()
{
    check_interrupts();
    uint8_t op = rd(m_pc++);
    execute_one(op);
    s.cyc += uint64_t(-m_icount); m_icount = 0;
    for (int t = 0; t < 2; t++) while (s.cyc >= s.due[t]) { uint64_t at = s.due[t]; timerLow(t); if (s.due[t] != ~0ull) s.due[t] = at + uint64_t(16 / m_divide) * uint64_t((s.control[t] & 0x1f) + 1); }
}

void Tms7000::flag_ext_interrupt(int extline)
{
	if (extline != TMS7000_INT1_LINE && extline != TMS7000_INT3_LINE)
		return;

	// set/clear for pending external interrupt
	if (m_irq_state[extline])
		m_io_control[0] |= (0x02 << (4 * extline));
	else
		m_io_control[0] &= ~(0x02 << (4 * extline));
}

void Tms7000::check_interrupts()
{
	// global interrupt bit
	if (!(m_sr & SR_I))
		return;

	// check for and handle interrupt
	for (int irqline = 0; irqline < 5; irqline++)
	{
		// INT 1,2,3 are in IOCNT0 d0-d5
		// INT 4,5 are in IOCNT1 d0-d3
		int shift = (irqline > 2) ? irqline * 2 - 6 : irqline * 2;
		if ((m_io_control[irqline > 2] >> shift & 3) == 3)
		{
			// ack
			m_io_control[irqline > 2] &= ~(0x02 << shift);
			if (irqline == 0 || irqline == 2)
				flag_ext_interrupt(irqline / 2);

			do_interrupt(irqline);
			return;
		}
	}
}

void Tms7000::execute_one(uint8_t op)
{
	switch (op)
	{
		case 0xd7: if (m_lvdp) lvdp(); else am_r(&Tms7000::op_swap); break;
		case 0x00: nop(); break;
		case 0x01: idle(); break;
		case 0x05: eint(); break;
		case 0x06: dint(); break;
		case 0x07: setc(); break;
		case 0x08: pop_st(); break;
		case 0x09: stsp(); break;
		case 0x0a: rets(); break;
		case 0x0b: reti(); break;
		case 0x0d: ldsp(); break;
		case 0x0e: push_st(); break;

		case 0x12: am_r2a(&Tms7000::op_mov); break;
		case 0x13: am_r2a(&Tms7000::op_and); break;
		case 0x14: am_r2a(&Tms7000::op_or); break;
		case 0x15: am_r2a(&Tms7000::op_xor); break;
		case 0x16: am_r2a(&Tms7000::op_btjo); break;
		case 0x17: am_r2a(&Tms7000::op_btjz); break;
		case 0x18: am_r2a(&Tms7000::op_add); break;
		case 0x19: am_r2a(&Tms7000::op_adc); break;
		case 0x1a: am_r2a(&Tms7000::op_sub); break;
		case 0x1b: am_r2a(&Tms7000::op_sbb); break;
		case 0x1c: am_r2a(&Tms7000::op_mpy); break;
		case 0x1d: am_r2a(&Tms7000::op_cmp); break;
		case 0x1e: am_r2a(&Tms7000::op_dac); break;
		case 0x1f: am_r2a(&Tms7000::op_dsb); break;

		case 0x22: am_i2a(&Tms7000::op_mov); break;
		case 0x23: am_i2a(&Tms7000::op_and); break;
		case 0x24: am_i2a(&Tms7000::op_or); break;
		case 0x25: am_i2a(&Tms7000::op_xor); break;
		case 0x26: am_i2a(&Tms7000::op_btjo); break;
		case 0x27: am_i2a(&Tms7000::op_btjz); break;
		case 0x28: am_i2a(&Tms7000::op_add); break;
		case 0x29: am_i2a(&Tms7000::op_adc); break;
		case 0x2a: am_i2a(&Tms7000::op_sub); break;
		case 0x2b: am_i2a(&Tms7000::op_sbb); break;
		case 0x2c: am_i2a(&Tms7000::op_mpy); break;
		case 0x2d: am_i2a(&Tms7000::op_cmp); break;
		case 0x2e: am_i2a(&Tms7000::op_dac); break;
		case 0x2f: am_i2a(&Tms7000::op_dsb); break;

		case 0x32: am_r2b(&Tms7000::op_mov); break;
		case 0x33: am_r2b(&Tms7000::op_and); break;
		case 0x34: am_r2b(&Tms7000::op_or); break;
		case 0x35: am_r2b(&Tms7000::op_xor); break;
		case 0x36: am_r2b(&Tms7000::op_btjo); break;
		case 0x37: am_r2b(&Tms7000::op_btjz); break;
		case 0x38: am_r2b(&Tms7000::op_add); break;
		case 0x39: am_r2b(&Tms7000::op_adc); break;
		case 0x3a: am_r2b(&Tms7000::op_sub); break;
		case 0x3b: am_r2b(&Tms7000::op_sbb); break;
		case 0x3c: am_r2b(&Tms7000::op_mpy); break;
		case 0x3d: am_r2b(&Tms7000::op_cmp); break;
		case 0x3e: am_r2b(&Tms7000::op_dac); break;
		case 0x3f: am_r2b(&Tms7000::op_dsb); break;

		case 0x42: am_r2r(&Tms7000::op_mov); break;
		case 0x43: am_r2r(&Tms7000::op_and); break;
		case 0x44: am_r2r(&Tms7000::op_or); break;
		case 0x45: am_r2r(&Tms7000::op_xor); break;
		case 0x46: am_r2r(&Tms7000::op_btjo); break;
		case 0x47: am_r2r(&Tms7000::op_btjz); break;
		case 0x48: am_r2r(&Tms7000::op_add); break;
		case 0x49: am_r2r(&Tms7000::op_adc); break;
		case 0x4a: am_r2r(&Tms7000::op_sub); break;
		case 0x4b: am_r2r(&Tms7000::op_sbb); break;
		case 0x4c: am_r2r(&Tms7000::op_mpy); break;
		case 0x4d: am_r2r(&Tms7000::op_cmp); break;
		case 0x4e: am_r2r(&Tms7000::op_dac); break;
		case 0x4f: am_r2r(&Tms7000::op_dsb); break;

		case 0x52: am_i2b(&Tms7000::op_mov); break;
		case 0x53: am_i2b(&Tms7000::op_and); break;
		case 0x54: am_i2b(&Tms7000::op_or); break;
		case 0x55: am_i2b(&Tms7000::op_xor); break;
		case 0x56: am_i2b(&Tms7000::op_btjo); break;
		case 0x57: am_i2b(&Tms7000::op_btjz); break;
		case 0x58: am_i2b(&Tms7000::op_add); break;
		case 0x59: am_i2b(&Tms7000::op_adc); break;
		case 0x5a: am_i2b(&Tms7000::op_sub); break;
		case 0x5b: am_i2b(&Tms7000::op_sbb); break;
		case 0x5c: am_i2b(&Tms7000::op_mpy); break;
		case 0x5d: am_i2b(&Tms7000::op_cmp); break;
		case 0x5e: am_i2b(&Tms7000::op_dac); break;
		case 0x5f: am_i2b(&Tms7000::op_dsb); break;

		case 0x62: am_b2a(&Tms7000::op_mov); break;
		case 0x63: am_b2a(&Tms7000::op_and); break;
		case 0x64: am_b2a(&Tms7000::op_or); break;
		case 0x65: am_b2a(&Tms7000::op_xor); break;
		case 0x66: am_b2a(&Tms7000::op_btjo); break;
		case 0x67: am_b2a(&Tms7000::op_btjz); break;
		case 0x68: am_b2a(&Tms7000::op_add); break;
		case 0x69: am_b2a(&Tms7000::op_adc); break;
		case 0x6a: am_b2a(&Tms7000::op_sub); break;
		case 0x6b: am_b2a(&Tms7000::op_sbb); break;
		case 0x6c: am_b2a(&Tms7000::op_mpy); break;
		case 0x6d: am_b2a(&Tms7000::op_cmp); break;
		case 0x6e: am_b2a(&Tms7000::op_dac); break;
		case 0x6f: am_b2a(&Tms7000::op_dsb); break;

		case 0x72: am_i2r(&Tms7000::op_mov); break;
		case 0x73: am_i2r(&Tms7000::op_and); break;
		case 0x74: am_i2r(&Tms7000::op_or); break;
		case 0x75: am_i2r(&Tms7000::op_xor); break;
		case 0x76: am_i2r(&Tms7000::op_btjo); break;
		case 0x77: am_i2r(&Tms7000::op_btjz); break;
		case 0x78: am_i2r(&Tms7000::op_add); break;
		case 0x79: am_i2r(&Tms7000::op_adc); break;
		case 0x7a: am_i2r(&Tms7000::op_sub); break;
		case 0x7b: am_i2r(&Tms7000::op_sbb); break;
		case 0x7c: am_i2r(&Tms7000::op_mpy); break;
		case 0x7d: am_i2r(&Tms7000::op_cmp); break;
		case 0x7e: am_i2r(&Tms7000::op_dac); break;
		case 0x7f: am_i2r(&Tms7000::op_dsb); break;

		case 0x80: am_p2a(&Tms7000::op_mov); break;
		case 0x82: am_a2p(&Tms7000::op_mov); break;
		case 0x83: am_a2p(&Tms7000::op_and); break;
		case 0x84: am_a2p(&Tms7000::op_or); break;
		case 0x85: am_a2p(&Tms7000::op_xor); break;
		case 0x86: am_a2p(&Tms7000::op_btjo); break;
		case 0x87: am_a2p(&Tms7000::op_btjz); break;
		case 0x88: movd_dir(); break;
		case 0x8a: lda_dir(); break;
		case 0x8b: sta_dir(); break;
		case 0x8c: br_dir(); break;
		case 0x8d: cmpa_dir(); break;
		case 0x8e: call_dir(); break;

		case 0x91: am_p2b(&Tms7000::op_mov); break;
		case 0x92: am_b2p(&Tms7000::op_mov); break;
		case 0x93: am_b2p(&Tms7000::op_and); break;
		case 0x94: am_b2p(&Tms7000::op_or); break;
		case 0x95: am_b2p(&Tms7000::op_xor); break;
		case 0x96: am_b2p(&Tms7000::op_btjo); break;
		case 0x97: am_b2p(&Tms7000::op_btjz); break;
		case 0x98: movd_ind(); break;
		case 0x9a: lda_ind(); break;
		case 0x9b: sta_ind(); break;
		case 0x9c: br_ind(); break;
		case 0x9d: cmpa_ind(); break;
		case 0x9e: call_ind(); break;

		case 0xa2: am_i2p(&Tms7000::op_mov); break;
		case 0xa3: am_i2p(&Tms7000::op_and); break;
		case 0xa4: am_i2p(&Tms7000::op_or); break;
		case 0xa5: am_i2p(&Tms7000::op_xor); break;
		case 0xa6: am_i2p(&Tms7000::op_btjo); break;
		case 0xa7: am_i2p(&Tms7000::op_btjz); break;
		case 0xa8: movd_inx(); break;
		case 0xaa: lda_inx(); break;
		case 0xab: sta_inx(); break;
		case 0xac: br_inx(); break;
		case 0xad: cmpa_inx(); break;
		case 0xae: call_inx(); break;

		case 0xb0: am_a2a(&Tms7000::op_mov); break; // aka clrc/tsta
		case 0xb1: am_b2a(&Tms7000::op_mov); break; // undocumented
		case 0xb2: am_a(&Tms7000::op_dec); break;
		case 0xb3: am_a(&Tms7000::op_inc); break;
		case 0xb4: am_a(&Tms7000::op_inv); break;
		case 0xb5: am_a(&Tms7000::op_clr); break;
		case 0xb6: am_a(&Tms7000::op_xchb); break;
		case 0xb7: am_a(&Tms7000::op_swap); break;
		case 0xb8: push_a(); break;
		case 0xb9: pop_a(); break;
		case 0xba: am_a(&Tms7000::op_djnz); break;
		case 0xbb: decd_a(); break;
		case 0xbc: am_a(&Tms7000::op_rr); break;
		case 0xbd: am_a(&Tms7000::op_rrc); break;
		case 0xbe: am_a(&Tms7000::op_rl); break;
		case 0xbf: am_a(&Tms7000::op_rlc); break;

		case 0xc0: am_a2b(&Tms7000::op_mov); break;
		case 0xc1: am_b2b(&Tms7000::op_mov); break; // aka tstb
		case 0xc2: am_b(&Tms7000::op_dec); break;
		case 0xc3: am_b(&Tms7000::op_inc); break;
		case 0xc4: am_b(&Tms7000::op_inv); break;
		case 0xc5: am_b(&Tms7000::op_clr); break;
		case 0xc6: am_b(&Tms7000::op_xchb); break; // result equivalent to tstb
		case 0xc7: am_b(&Tms7000::op_swap); break;
		case 0xc8: push_b(); break;
		case 0xc9: pop_b(); break;
		case 0xca: am_b(&Tms7000::op_djnz); break;
		case 0xcb: decd_b(); break;
		case 0xcc: am_b(&Tms7000::op_rr); break;
		case 0xcd: am_b(&Tms7000::op_rrc); break;
		case 0xce: am_b(&Tms7000::op_rl); break;
		case 0xcf: am_b(&Tms7000::op_rlc); break;

		case 0xd0: am_a2r(&Tms7000::op_mov); break;
		case 0xd1: am_b2r(&Tms7000::op_mov); break;
		case 0xd2: am_r(&Tms7000::op_dec); break;
		case 0xd3: am_r(&Tms7000::op_inc); break;
		case 0xd4: am_r(&Tms7000::op_inv); break;
		case 0xd5: am_r(&Tms7000::op_clr); break;
		case 0xd6: am_r(&Tms7000::op_xchb); break;
		case 0xd8: push_r(); break;
		case 0xd9: pop_r(); break;
		case 0xda: am_r(&Tms7000::op_djnz); break;
		case 0xdb: decd_r(); break;
		case 0xdc: am_r(&Tms7000::op_rr); break;
		case 0xdd: am_r(&Tms7000::op_rrc); break;
		case 0xde: am_r(&Tms7000::op_rl); break;
		case 0xdf: am_r(&Tms7000::op_rlc); break;

		case 0xe0: jmp(true); break;
		case 0xe1: jmp(m_sr & SR_N); break; // jn/jlt
		case 0xe2: jmp(m_sr & SR_Z); break; // jz/jeq
		case 0xe3: jmp(m_sr & SR_C); break; // jc/jhs
		case 0xe4: jmp(!(m_sr & (SR_Z | SR_N))); break; // jp/jgt
		case 0xe5: jmp(!(m_sr & SR_N)); break; // jpz/jge - note: error in TI official documentation
		case 0xe6: jmp(!(m_sr & SR_Z)); break; // jnz/jne
		case 0xe7: jmp(!(m_sr & SR_C)); break; // jnc/jl

		case 0xe8: case 0xe9: case 0xea: case 0xeb: case 0xec: case 0xed: case 0xee: case 0xef:
		case 0xf0: case 0xf1: case 0xf2: case 0xf3: case 0xf4: case 0xf5: case 0xf6: case 0xf7:
		case 0xf8: case 0xf9: case 0xfa: case 0xfb: case 0xfc: case 0xfd: case 0xfe: case 0xff:
			trap(op << 1); break;

		default: illegal(op); break;
	}
}

// flag helpers
#define GET_C()     (m_sr >> 7 & 1)
#define SET_C(x)    m_sr = (m_sr & 0x7f) | ((x) >> 1 & 0x80)
#define SET_NZ(x)   m_sr = (m_sr & 0x9f) | ((x) >> 1 & 0x40) | (((x) & 0xff) ? 0 : 0x20)
#define SET_CNZ(x)  m_sr = (m_sr & 0x1f) | ((x) >> 1 & 0xc0) | (((x) & 0xff) ? 0 : 0x20)


// addressing modes (not all opcodes have a write cycle)
#define WB_NO -1
#define AM_WB(write_func, address, param1, param2) \
	int result = (this->*op)(param1, param2); \
	if (result > WB_NO) write_func(address, result)

void Tms7000::am_a(op_func op)
{
	m_icount -= 5;
	AM_WB(write_r8, 0, read_r8(0), 0);
}

void Tms7000::am_b(op_func op)
{
	m_icount -= 5;
	AM_WB(write_r8, 1, read_r8(1), 0);
}

void Tms7000::am_r(op_func op)
{
	m_icount -= 7;
	uint8_t r = imm8();
	AM_WB(write_r8, r, read_r8(r), 0);
}

void Tms7000::am_a2a(op_func op)
{
	m_icount -= 6;
	AM_WB(write_r8, 0, read_r8(0), read_r8(0));
}

void Tms7000::am_a2b(op_func op)
{
	m_icount -= 6;
	AM_WB(write_r8, 1, read_r8(1), read_r8(0));
}

void Tms7000::am_a2p(op_func op)
{
	m_icount -= 10;
	uint8_t r = imm8();
	AM_WB(write_p, r, read_p(r), read_r8(0));
}

void Tms7000::am_a2r(op_func op)
{
	m_icount -= 8;
	uint8_t r = imm8();
	AM_WB(write_r8, r, read_r8(r), read_r8(0));
}

void Tms7000::am_b2a(op_func op)
{
	m_icount -= 5;
	AM_WB(write_r8, 0, read_r8(0), read_r8(1));
}

void Tms7000::am_b2b(op_func op)
{
	m_icount -= 6;
	AM_WB(write_r8, 1, read_r8(1), read_r8(1));
}

void Tms7000::am_b2r(op_func op)
{
	m_icount -= 7;
	uint8_t r = imm8();
	AM_WB(write_r8, r, read_r8(r), read_r8(1));
}

void Tms7000::am_b2p(op_func op)
{
	m_icount -= 9;
	uint8_t r = imm8();
	AM_WB(write_p, r, read_p(r), read_r8(1));
}

void Tms7000::am_r2a(op_func op)
{
	m_icount -= 8;
	AM_WB(write_r8, 0, read_r8(0), read_r8(imm8()));
}

void Tms7000::am_r2b(op_func op)
{
	m_icount -= 8;
	AM_WB(write_r8, 1, read_r8(1), read_r8(imm8()));
}

void Tms7000::am_r2r(op_func op)
{
	m_icount -= 10;
	uint8_t param2 = read_r8(imm8());
	uint8_t r = imm8();
	AM_WB(write_r8, r, read_r8(r), param2);
}

void Tms7000::am_i2a(op_func op)
{
	m_icount -= 7;
	AM_WB(write_r8, 0, read_r8(0), imm8());
}

void Tms7000::am_i2b(op_func op)
{
	m_icount -= 7;
	AM_WB(write_r8, 1, read_r8(1), imm8());
}

void Tms7000::am_i2r(op_func op)
{
	m_icount -= 9;
	uint8_t param2 = imm8();
	uint8_t r = imm8();
	AM_WB(write_r8, r, read_r8(r), param2);
}

void Tms7000::am_i2p(op_func op)
{
	m_icount -= 11;
	uint8_t param2 = imm8();
	uint8_t r = imm8();
	AM_WB(write_p, r, read_p(r), param2);
}

void Tms7000::am_p2a(op_func op)
{
	m_icount -= 9;
	AM_WB(write_r8, 0, read_r8(0), read_p(imm8()));
}

void Tms7000::am_p2b(op_func op)
{
	m_icount -= 8;
	AM_WB(write_r8, 1, read_r8(1), read_p(imm8()));
}



// common opcodes
// 1 param
int Tms7000::op_clr(uint8_t, uint8_t)
{
	uint8_t t = 0;
	SET_CNZ(t);
	return t;
}

int Tms7000::op_dec(uint8_t param1, uint8_t)
{
	uint16_t t = param1 - 1;
	SET_NZ(t);
	SET_C(~t);
	return t;
}

int Tms7000::op_inc(uint8_t param1, uint8_t)
{
	uint16_t t = param1 + 1;
	SET_CNZ(t);
	return t;
}

int Tms7000::op_inv(uint8_t param1, uint8_t)
{
	uint8_t t = ~param1;
	SET_CNZ(t);
	return t;
}

int Tms7000::op_rl(uint8_t param1, uint8_t)
{
	uint16_t t = param1 << 1 | param1 >> 7;
	SET_CNZ(t);
	return t;
}

int Tms7000::op_rlc(uint8_t param1, uint8_t)
{
	uint16_t t = param1 << 1 | GET_C();
	SET_CNZ(t);
	return t;
}

int Tms7000::op_rr(uint8_t param1, uint8_t)
{
	uint16_t t = param1 >> 1 | param1 << 8 | (param1 << 7 & 0x80);
	SET_CNZ(t);
	return t;
}

int Tms7000::op_rrc(uint8_t param1, uint8_t)
{
	uint16_t t = param1 >> 1 | param1 << 8 | GET_C() << 7;
	SET_CNZ(t);
	return t;
}

int Tms7000::op_swap(uint8_t param1, uint8_t)
{
	m_icount -= 3;
	uint16_t t = param1 >> 4 | param1 << 4;
	SET_CNZ(t);
	return t;
}

int Tms7000::op_xchb(uint8_t param1, uint8_t)
{
	m_icount -= 1;
	uint8_t t = read_r8(1);
	SET_CNZ(t);
	write_r8(1, param1);
	return t;
}

// 2 params
int Tms7000::op_adc(uint8_t param1, uint8_t param2)
{
	uint16_t t = param1 + param2 + GET_C();
	SET_CNZ(t);
	return t;
}

int Tms7000::op_add(uint8_t param1, uint8_t param2)
{
	uint16_t t = param1 + param2;
	SET_CNZ(t);
	return t;
}

int Tms7000::op_and(uint8_t param1, uint8_t param2)
{
	uint8_t t = param1 & param2;
	SET_CNZ(t);
	return t;
}

int Tms7000::op_cmp(uint8_t param1, uint8_t param2)
{
	uint16_t t = param1 - param2;
	SET_NZ(t);
	SET_C(~t);
	return WB_NO;
}

int Tms7000::op_mpy(uint8_t param1, uint8_t param2)
{
	m_icount -= 39;
	uint16_t t = param1 * param2;
	SET_CNZ(t >> 8);
	write_mem16(0, t); // always writes result to regs A-B
	return WB_NO;
}

int Tms7000::op_mov(uint8_t, uint8_t param2)
{
	uint8_t t = param2;
	SET_CNZ(t);
	return t;
}

int Tms7000::op_or(uint8_t param1, uint8_t param2)
{
	uint8_t t = param1 | param2;
	SET_CNZ(t);
	return t;
}

int Tms7000::op_sbb(uint8_t param1, uint8_t param2)
{
	uint16_t t = param1 - param2 - (!GET_C());
	SET_NZ(t);
	SET_C(~t);
	return t;
}

int Tms7000::op_sub(uint8_t param1, uint8_t param2)
{
	uint16_t t = param1 - param2;
	SET_NZ(t);
	SET_C(~t);
	return t;
}

int Tms7000::op_xor(uint8_t param1, uint8_t param2)
{
	uint8_t t = param1 ^ param2;
	SET_CNZ(t);
	return t;
}

// BCD arthrimetic handling
static const uint8_t lut_bcd_out[6] = { 0x00, 0x06, 0x00, 0x66, 0x60, 0x66 };

int Tms7000::op_dac(uint8_t param1, uint8_t param2)
{
	m_icount -= 2;
	int c = GET_C();

	uint8_t h1 = param1 >> 4 & 0xf;
	uint8_t l1 = param1 >> 0 & 0xf;
	uint8_t h2 = param2 >> 4 & 0xf;
	uint8_t l2 = param2 >> 0 & 0xf;

	// compute bcd constant
	uint8_t d = ((l1 + l2 + c) < 10) ? 0 : 1;
	if ((h1 + h2) == 9)
		d |= 2;
	else if ((h1 + h2) > 9)
		d |= 4;

	uint8_t t = param1 + param2 + c + lut_bcd_out[d];
	SET_CNZ(t);
	if (d > 2)
		m_sr |= SR_C;

	return t;
}

int Tms7000::op_dsb(uint8_t param1, uint8_t param2)
{
	m_icount -= 2;
	int c = !GET_C();

	uint8_t h1 = param1 >> 4 & 0xf;
	uint8_t l1 = param1 >> 0 & 0xf;
	uint8_t h2 = param2 >> 4 & 0xf;
	uint8_t l2 = param2 >> 0 & 0xf;

	// compute bcd constant
	uint8_t d = ((l1 - c) >= l2) ? 0 : 1;
	if (h1 == h2)
		d |= 2;
	else if (h1 < h2)
		d |= 4;

	uint8_t t = param1 - param2 - c - lut_bcd_out[d];
	SET_CNZ(t);
	if (d <= 2)
		m_sr |= SR_C;

	return t;
}

// branches
void Tms7000::shortbranch(bool check)
{
	m_icount -= 2;
	int8_t d = (int8_t)imm8();

	if (check)
	{
		m_pc += d;
		m_icount -= 2;
	}
}

void Tms7000::jmp(bool check)
{
	m_icount -= 3;
	shortbranch(check);
}

int Tms7000::op_djnz(uint8_t param1, uint8_t)
{
	uint16_t t = param1 - 1;
	shortbranch(t != 0);
	return t;
}

int Tms7000::op_btjo(uint8_t param1, uint8_t param2)
{
	uint8_t t = param1 & param2;
	SET_CNZ(t);
	shortbranch(t != 0);
	return WB_NO;
}

int Tms7000::op_btjz(uint8_t param1, uint8_t param2)
{
	uint8_t t = ~param1 & param2;
	SET_CNZ(t);
	shortbranch(t != 0);
	return WB_NO;
}



// other opcodes
// dec double
void Tms7000::decd_a()
{
	m_icount -= 9;
	uint32_t t = read_r16(0) - 1;
	write_r16(0, t);
	SET_NZ(t >> 8);
	SET_C(~(t >> 8));
}

void Tms7000::decd_b()
{
	m_icount -= 9;
	uint32_t t = read_r16(1) - 1;
	write_r16(1, t);
	SET_NZ(t >> 8);
	SET_C(~(t >> 8));
}

void Tms7000::decd_r()
{
	m_icount -= 11;
	uint8_t r = imm8();
	uint32_t t = read_r16(r) - 1;
	write_r16(r, t);
	SET_NZ(t >> 8);
	SET_C(~(t >> 8));
}

// cmpa extended
void Tms7000::cmpa_dir()
{
	m_icount -= 12;
	uint16_t t = read_r8(0) - read_mem8(imm16());
	SET_NZ(t);
	SET_C(~t);
}

void Tms7000::cmpa_inx()
{
	m_icount -= 14;
	uint16_t t = read_r8(0) - read_mem8(imm16() + read_r8(1));
	SET_NZ(t);
	SET_C(~t);
}

void Tms7000::cmpa_ind()
{
	m_icount -= 11;
	uint16_t t = read_r8(0) - read_mem8(read_r16(imm8()));
	SET_NZ(t);
	SET_C(~t);
}

// lda extended
void Tms7000::lda_dir()
{
	m_icount -= 11;
	uint8_t t = read_mem8(imm16());
	write_r8(0, t);
	SET_CNZ(t);
}

void Tms7000::lda_inx()
{
	m_icount -= 13;
	uint8_t t = read_mem8(imm16() + read_r8(1));
	write_r8(0, t);
	SET_CNZ(t);
}

void Tms7000::lda_ind()
{
	m_icount -= 10;
	uint8_t t = read_mem8(read_r16(imm8()));
	write_r8(0, t);
	SET_CNZ(t);
}

// sta extended
void Tms7000::sta_dir()
{
	m_icount -= 11;
	uint8_t t = read_r8(0);
	write_mem8(imm16(), t);
	SET_CNZ(t);
}

void Tms7000::sta_inx()
{
	m_icount -= 13;
	uint8_t t = read_r8(0);
	write_mem8(imm16() + read_r8(1), t);
	SET_CNZ(t);
}

void Tms7000::sta_ind()
{
	m_icount -= 10;
	uint8_t t = read_r8(0);
	write_mem8(read_r16(imm8()), t);
	SET_CNZ(t);
}

// mov double
void Tms7000::movd_dir()
{
	m_icount -= 15;
	uint16_t t = imm16();
	write_r16(imm8(), t);
	SET_CNZ(t >> 8);
}

void Tms7000::movd_inx()
{
	m_icount -= 17;
	uint16_t t = imm16() + read_r8(1);
	write_r16(imm8(), t);
	SET_CNZ(t >> 8);
}

void Tms7000::movd_ind()
{
	m_icount -= 14;
	uint16_t t = read_r16(imm8());
	write_r16(imm8(), t);
	SET_CNZ(t >> 8);
}

// long branch
void Tms7000::br_dir()
{
	m_icount -= 10;
	m_pc = imm16();
}

void Tms7000::br_inx()
{
	m_icount -= 12;
	m_pc = imm16() + read_r8(1);
}

void Tms7000::br_ind()
{
	m_icount -= 9;
	m_pc = read_r16(imm8());
}

// call/return
void Tms7000::call_dir()
{
	m_icount -= 14;
	uint16_t t = imm16();
	push16(m_pc);
	m_pc = t;
}

void Tms7000::call_inx()
{
	m_icount -= 16;
	uint16_t t = imm16() + read_r8(1);
	push16(m_pc);
	m_pc = t;
}

void Tms7000::call_ind()
{
	m_icount -= 13;
	uint16_t t = read_r16(imm8());
	push16(m_pc);
	m_pc = t;
}

void Tms7000::trap(uint8_t address)
{
	m_icount -= 14;
	push16(m_pc);
	m_pc = read_mem16(0xff00 | address);
}

void Tms7000::reti()
{
	m_icount -= 9;
	m_pc = pull16();
	m_sr = pull8() & 0xf0;
	check_interrupts();
}

void Tms7000::rets()
{
	m_icount -= 7;
	m_pc = pull16();
}

// pop
void Tms7000::pop_a()
{
	m_icount -= 6;
	uint8_t t = pull8();
	write_r8(0, t);
	SET_CNZ(t);
}

void Tms7000::pop_b()
{
	m_icount -= 6;
	uint8_t t = pull8();
	write_r8(1, t);
	SET_CNZ(t);
}

void Tms7000::pop_r()
{
	m_icount -= 8;
	uint8_t t = pull8();
	write_r8(imm8(), t);
	SET_CNZ(t);
}

void Tms7000::pop_st()
{
	m_icount -= 6;
	m_sr = pull8() & 0xf0;
	check_interrupts();
}

// push
void Tms7000::push_a()
{
	m_icount -= 6;
	uint8_t t = read_r8(0);
	push8(t);
	SET_CNZ(t);
}

void Tms7000::push_b()
{
	m_icount -= 6;
	uint8_t t = read_r8(1);
	push8(t);
	SET_CNZ(t);
}

void Tms7000::push_r()
{
	m_icount -= 8;
	uint8_t t = read_r8(imm8());
	push8(t);
	SET_CNZ(t);
}

void Tms7000::push_st()
{
	m_icount -= 6;
	push8(m_sr);
}

// other
void Tms7000::nop()
{
	m_icount -= 5;
}

void Tms7000::idle()
{
	m_icount -= 6;
	m_pc--;
	m_idle_state = true;
}

void Tms7000::dint()
{
	m_icount -= 5;
	m_sr &= ~(SR_N | SR_Z | SR_C | SR_I);
}

void Tms7000::eint()
{
	m_icount -= 5;
	m_sr |= (SR_N | SR_Z | SR_C | SR_I);
	check_interrupts();
}

void Tms7000::ldsp()
{
	m_icount -= 5;
	m_sp = read_r8(1);
}

void Tms7000::stsp()
{
	m_icount -= 6;
	write_r8(1, m_sp);
}

void Tms7000::setc()
{
	m_icount -= 5;
	m_sr = (m_sr & ~SR_N) | SR_C | SR_Z;
}

// not standard
void Tms7000::lvdp()
{
	/* on EXL100, opcode D7 ?? (SWAP R) was changed to LVDP, mostly equivalent to:
	* MOVP P40,xx
	* MOVP P36,A
	*/
	m_icount -= 10; // TODO: check real timing
	imm8(); // always 0x28? discarded?
	read_p(0x28);
	uint8_t t = read_p(0x24);
	write_r8(0, t);
	SET_CNZ(t);
}

// illegal opcode handling
void Tms7000::illegal(uint8_t op)
{
	m_icount -= 5; // guessed
	(void)op;
}
