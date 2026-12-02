// PocketPlug - Holtek HT1130 / HT1190 (port of MAME's devices/cpu/ht1130, David Haywood). See ht1130.h.
// SPDX-License-Identifier: BSD-3-Clause

#include "ht1130.h"
#include <algorithm>
#include <cstring>

typedef uint8_t u8;
typedef uint16_t u16;
typedef uint32_t u32;
typedef int32_t s32;
#define BIT(x, n) (((x) >> (n)) & 1)

Ht1130::Ht1130(Bus* bus, bool ht1190) : m_bus(bus), m_1190(ht1190)
{
    // the melody generator's 7-bit Fibonacci LFSR: state -> divisor (its index in the sequence)
    u8 state = 0x40;
    for (unsigned pos = 1; pos <= 127; pos++) {
        m_lfsr2div[state] = u8(pos);
        const u8 feedback = ((state >> 6) ^ state) & 1;
        state = u8(((state << 1) | feedback) & 0x7f);
    }
}

void Ht1130::reset()
{
    m_pc = 0; m_carry = 0; m_irqen = 0; m_timer_en = 0; m_inhalt = 0; m_timerover = 0; m_timer = 0;
}

// data space: HT1130 RAM 0x00-0x7f, display 0xe0-0xff; HT1190 RAM 0x00-0x9f, display 0xb0-0xff
uint8_t Ht1130::dataRead(uint8_t a) const
{
    bool ok = m_1190 ? (a < 0xa0 || a >= 0xb0) : (a < 0x80 || a >= 0xe0);
    return ok ? m_ram[a] : 0;
}

void Ht1130::dataWrite(uint8_t a, uint8_t d)
{
    bool ok = m_1190 ? (a < 0xa0 || a >= 0xb0) : (a < 0x80 || a >= 0xe0);
    if (ok) m_ram[a] = d & 0xf;
}

bool Ht1130::seg(int com, int s) const
{
    if (m_inhalt) return false;
    if (m_1190) {
        int i = 39 - s;                     // MAME builds the 40 bits MSB first
        return m_ram[0xb0 + ((i << 1) | (com >> 2))] >> (com & 3) & 1;
    }
    int i = 31 - s;
    return m_ram[0xe0 + (i ^ 0x1f)] >> (com & 3) & 1;
}

void Ht1130::cycle()
{
    m_icount--;
    if (m_timer_en) m_timer++;
    toneTick();
}

u8 Ht1130::fetch()
{
    cycle();
    return m_rom[m_pc++ & 0xfff];
}

// MAME's sound_stream_update, one sample per machine cycle
void Ht1130::toneTick()
{
    int level = 0;
    if (m_sound_on && m_melody) {
        u32 offset = m_sound_channel < 12 ? m_sound_channel * 32u + (m_note_counter & 31) : 12 * 32u + (m_sound_channel - 12) * 64u + (m_note_counter & 63);
        u8 note = offset < m_melodySize ? m_melody[offset] : 0;
        u32 div = note ? m_lfsr2div[note & 0x7f] : 0;
        if (div) {
            // MAME: period = clock / freq_div / div / 2 samples at a stream rate of clock
            u32 period = std::max<u32>(1, u32(1000000 / 8) / m_sound_freq_div / div / 2);
            if (m_sound_pos >= period) { m_sound_pos -= period; m_sound_signal = !m_sound_signal; }
            m_sound_pos++;
            level = m_sound_signal ? 1 : 0;
        }
    }
    if (level != m_toneOut) { m_toneOut = level; m_bus->htTone(level); }
}

void Ht1130::doOp()
{
	const u8 inst = fetch();

	switch (inst)
	{
	case 0b00001000: // ADC A,[R1R0] : Add data memory contents and carry to the accumulator
	{
		const u8 data = getr1r0_data();

		u8 acc = getacc();
		acc = acc + data + getcarry();
		if (acc & 0x10)
			setcarry();
		else
			clearcarry();
		setacc(acc);

		return;
	}

	case 0b00001001: // ADD A,[R1R0] : Add data memory contents to the accumulator
	{
		const u8 data = getr1r0_data();

		u8 acc = getacc();
		acc = acc + data;
		if (acc & 0x10)
			setcarry();
		else
			clearcarry();
		setacc(acc);

		return;
	}

	case 0b00011010: // AND A,[R1R0] : Logical AND accumulator with data memory
	{
		const u8 data = getr1r0_data();
		const u8 acc = getacc();
		setacc(acc & data);
		return;
	}

	case 0b00011101: // AND [R1R0],A : Logical AND data memory with accumulator
	{
		const u8 data = getr1r0_data();
		const u8 acc = getacc();
		setr1r0_data(data & acc);
		return;
	}

	case 0b00101010: // CLC : Clear carry flag
	{
		clearcarry();
		return;
	}

	case 0b00110110: // DAA : Decimal-Adjust accumulator
	{
		u8 acc = getacc();
		if (acc > 9 || getcarry())
		{
			acc = (acc + 6) & 0xf;
			setcarry();
			setacc(acc);
		}
		return;
	}

	case 0b00111111: // DEC A : Decrement accumulator
	{
		const u8 acc = getacc();
		setacc(acc-1);
		return;
	}

	case 0b00001101: // DEC [R1R0] : Decrement data memory
	{
		const u8 data = getr1r0_data();
		setr1r0_data(data-1);
		return;
	}

	case 0b00001111: // DEC [R3R2] : Decrement data memory
	{
		const u8 data = getr3r2_data();
		setr3r2_data(data-1);
		return;
	}

	case 0b00101101: // DI : Disable interrupt
	{
		m_irqen = 0;
		return;
	}

	case 0b00101100: // EI : Enable interrupt
	{
		m_irqen = 1;
		return;
	}

	case 0b00110010: // IN A,PM : Input port to accumulator (doesn't exist on HT1190, does on HT1130?)
	{
		const u8 data = m_bus->htPort(0) & 0xf;
		setacc(data);
		return;
	}

	case 0b00110011: // IN A,PS : Input port to accumulator
	{
		const u8 data = m_bus->htPort(1) & 0xf;
		setacc(data);
		return;
	}

	case 0b00110100: // IN A,PP : Input port to accumulator
	{
		const u8 data = m_bus->htPort(2) & 0xf;
		setacc(data);
		return;
	}

	case 0b00110001: // INC A : Increment accumulator
	{
		const u8 temp = getacc();
		setacc(temp+1);
		return;
	}

	case 0b00001100: // INC [R1R0] : Increment data memory
	{
		const u8 data = getr1r0_data();
		setr1r0_data(data+1);
		return;
	}

	case 0b00001110: // INC [R3R2] : Increment data memory
	{
		const u8 data = getr3r2_data();
		setr3r2_data(data+1);
		return;
	}

	case 0b00000100: // MOV A,[R1R0] : Move data memory to accumulator
	{
		const u8 data = getr1r0_data();
		setacc(data);
		return;
	}

	case 0b00000110: // MOV A,[R3R2] : Move data memory to accumulator
	{
		const u8 data = getr3r2_data();
		setacc(data);
		return;
	}

	case 0b00000101: // MOV [R1R0],A : Move accumulator to data memory
	{
		const u8 acc = getacc();
		setr1r0_data(acc);
		return;
	}

	case 0b00000111: // MOV [R3R2],A : Move accumulator to data memory
	{
		const u8 acc = getacc();
		setr3r2_data(acc);
		return;
	}

	case 0b00111110: // NOP : No operation
	{
		// nothing
		return;
	}

	case 0b00011100: // OR A,[R1R0] : Logical OR accumulator with data memory
	{
		const u8 data = getr1r0_data();
		const u8 acc = getacc();
		setacc(acc | data);
		return;
	}

	case 0b00011111: // OR [R1R0],A : Logical OR data memory with accumulator
	{
		const u8 data = getr1r0_data();
		const u8 acc = getacc();
		setr1r0_data(data | acc);
		return;
	}

	case 0b00110000: // OUT PA,A : Output accumulator data to port A
	{
		const u8 data = getacc();
		m_bus->htPA(data);
		return;
	}

	case 0b01001110: // READ MR0A : Read ROM code of current page to M(R1,R0) and ACC
	{
		cycle();
		const u16 dataddress = (m_pc & 0xf00) | (getacc() << 4) | (getreg(4));
		const u8 data = m_rom[(dataddress) & 0xfff];
		setr1r0_data((data >> 4) & 0xf);
		setacc(data & 0xf);
		return;
	}

	case 0b01001100: // READ R4A : Read ROM code of current page to R4 and accumulator
	{
		cycle();
		const u16 dataddress = (m_pc & 0xf00) | (getacc() << 4) | (getr1r0_data());
		const u8 data = m_rom[(dataddress) & 0xfff];
		setreg(4, (data >> 4) & 0xf);
		setacc(data & 0xf);
		return;
	}

	case 0b01001111: // READF MR0A : Read ROM Code of page F to M(R1,R0) and ACC
	{
		cycle();
		const u16 dataddress = 0xf00 | (getacc() << 4) | (getreg(4));
		const u8 data = m_rom[(dataddress) & 0xfff];
		setr1r0_data((data >> 4) & 0xf);
		setacc(data & 0xf);
		return;
	}

	case 0b01001101: // READF R4A : Read ROM code of page F to R4 and accumulator
	{
		cycle();
		const u16 dataddress = 0xf00 | (getacc() << 4) | (getr1r0_data());
		const u8 data = m_rom[(dataddress) & 0xfff];
		setreg(4, (data >> 4) & 0xf);
		setacc(data & 0xf);
		return;
	}

	case 0b00000001: // RL A : Rotate accumulator left
	{
		u8 acc = getacc();
		const u8 oldr3 = (acc & 8)>>3;
		if (oldr3)
			setcarry();
		else
			clearcarry();
		acc = (acc << 1) | oldr3;
		setacc(acc);
		return;
	}

	case 0b00000011: // RLC A : Rotate accumulator left through carry
	{
		const u8 oldcarry = getcarry();
		u8 acc = getacc();
		if (acc & 0x8)
			setcarry();
		else
			clearcarry();
		acc = (acc << 1) | oldcarry;
		setacc(acc);
		return;
	}

	case 0b00000000: // RR A : Rotate accumulator right
	{
		u8 acc = getacc();
		const u8 oldr0 = acc & 1;
		if (oldr0)
			setcarry();
		else
			clearcarry();
		acc = (acc >> 1) | oldr0 << 3;
		setacc(acc);
		return;
	}

	case 0b00000010: // RRC A : Rotate accumulator right through carry
	{
		const u8 oldcarry = getcarry();
		u8 acc = getacc();
		if (acc & 0x1)
			setcarry();
		else
			clearcarry();
		acc = (acc >> 1) | (oldcarry << 3);
		setacc(acc);
		return;
	}

	case 0b00001010: // SBC A,[R1R0] : Subtract data memory contents and carry from accumulator
	{
		const u8 data = getr1r0_data();

		u8 acc = getacc();
		acc = acc + (0xf - data) + getcarry();
		if (acc & 0x10)
			setcarry();
		else
			clearcarry();
		setacc(acc);

		return;
	}

	case 0b00101011: // STC : Set carry flag
	{
		setcarry();
		return;
	}

	case 0b00001011: // SUB A,[R1R0] : Subtract data memory contents from accumulator
	{
		const u8 data = getr1r0_data();

		u8 acc = getacc();
		acc = acc + (0xf - data) + 1;
		if (acc & 0x10)
			setcarry();
		else
			clearcarry();
		setacc(acc);

		return;
	}

	case 0b00111001: // TIMER OFF : Set timer to stop counting
	{
		m_timer_en = 0;
		return;
	}

	case 0b00111000: // TIMER ON : Set timer to start counting
	{
		m_timer_en = 1;
		return;
	}

	case 0b00011011: // XOR A,[R1R0] : Logical XOR accumulator with data memory
	{
		const u8 data = getr1r0_data();
		const u8 acc = getacc();
		setacc(acc ^ data);
		return;
	}

	case 0b00011110: // XOR [R1R0],A : Logical XOR data memory with accumulator
	{
		const u8 data = getr1r0_data();
		const u8 acc = getacc();
		setr1r0_data(data ^ acc);
		return;
	}

	//// Opcodes with XH Immediates

	case 0b01000000: // (with 4-bit immediate) : ADD A,XH : Add immediate data to the accumulator
	{
		const u8 operand = fetch() & 0x0f;
		u8 acc = getacc();
		acc += operand;
		if (acc & 0x10)
			setcarry();
		else
			clearcarry();
		setacc(acc);
		return;
	}

	case 0b01000010: // (with 4-bit immediate) : AND A,XH : Logical AND immediate data to accumulator
	{
		const u8 operand = fetch() & 0x0f;
		const u8 acc = getacc();
		setacc(acc & operand);
		return;
	}

	case 0b01000110: // (with 4-bit immediate) : MOV R4,XH : Move immediate data to R4
	{
		const u8 operand = fetch() & 0x0f;
		setreg(4, operand);
		return;
	}

	case 0b01000100: // (with 4-bit immediate) : OR A,XH :  Logical OR immediate data to accumulator
	{
		const u8 operand = fetch() & 0x0f;
		const u8 acc = getacc();
		setacc(acc | operand);
		return;
	}

	case 0b01000001: // (with 4-bit immediate) : SUB A,XH : Subtract immediate data from accumulator
	{
		const u8 operand = fetch() & 0x0f;
		u8 acc = getacc();
		acc += (0xf-operand) + 1;
		if (acc & 0x10)
			setcarry();
		else
			clearcarry();
		setacc(acc);
		return;
	}

	case 0b01000011: // (with 4-bit immediate) : XOR A,XH : Logical XOR immediate data to accumulator
	{
		const u8 operand = fetch() & 0x0f;
		const u8 acc = getacc();
		setacc(acc ^ operand);
		return;
	}

	// case 0b0111dddd: // MOV A,XH : Move immediate data to accumulator
	case 0b01110000: case 0b01110001: case 0b01110010: case 0b01110011:
	case 0b01110100: case 0b01110101: case 0b01110110: case 0b01110111:
	case 0b01111000: case 0b01111001: case 0b01111010: case 0b01111011:
	case 0b01111100: case 0b01111101: case 0b01111110: case 0b01111111:
	{
		const u8 operand = inst & 0x0f;
		setacc(operand);
		return;
	}

	// Ops using registers

	// case 0b0001nnn1: DEC Rn : Decrement register (R0-R4)
	case 0b00010001: case 0b00010011: case 0b00010101: case 0b00010111:
	case 0b00011001:
	{
		const u8 reg = (inst & 0x0e) >> 1;
		const u8 temp = getreg(reg);
		setreg(reg, temp-1);
		return;
	}

	// case 0b0001nnn0: INC Rn : Increment register
	case 0b00010000: case 0b00010010: case 0b00010100: case 0b00010110:
	case 0b00011000:
	{
		const u8 reg = (inst & 0x0e) >> 1;
		const u8 temp = getreg(reg);
		setreg(reg, temp+1);
		return;
	}

	// case 0b0010nnn1: MOV A,Rn : Move register to accumulator
	case 0b00100001: case 0b00100011: case 0b00100101: case 0b00100111:
	case 0b00101001:
	{
		const u8 reg = (inst & 0x0e) >> 1;
		const u8 temp = getreg(reg);
		setacc(temp);
		return;
	}

	// case 0b0010nnn0: MOV Rn,A : Move accumulator to register
	case 0b00100000: case 0b00100010: case 0b00100100: case 0b00100110:
	case 0b00101000:
	{
		const u8 reg = (inst & 0x0e) >> 1;
		const u8 temp = getacc();
		setreg(reg, temp);
		return;
	}

	///////////////////////////////////////////////////////////////////////////////////////
	// 2 reg Move ops
	///////////////////////////////////////////////////////////////////////////////////////

	// case 0b0101dddd: // (with 4-bit immediate) : MOV R1R0,XXH : Move immediate data to R1 and R0
	case 0b01010000: case 0b01010001: case 0b01010010: case 0b01010011:
	case 0b01010100: case 0b01010101: case 0b01010110: case 0b01010111:
	case 0b01011000: case 0b01011001: case 0b01011010: case 0b01011011:
	case 0b01011100: case 0b01011101: case 0b01011110: case 0b01011111:
	{
		const u8 operand = fetch();
		setreg(1, operand & 0xf);
		setreg(0, inst & 0xf);
		return;
	}

	// case 0b0110dddd: // (with 4-bit immediate) : MOV R3R2,XXH : Move immediate data to R3 and R2
	case 0b01100000: case 0b01100001: case 0b01100010: case 0b01100011:
	case 0b01100100: case 0b01100101: case 0b01100110: case 0b01100111:
	case 0b01101000: case 0b01101001: case 0b01101010: case 0b01101011:
	case 0b01101100: case 0b01101101: case 0b01101110: case 0b01101111:
	{
		const u8 operand = fetch();
		setreg(3, operand & 0xf);
		setreg(2, inst & 0xf);
		return;
	}

	///////////////////////////////////////////////////////////////////////////////////////
	// Jump / Call Ops (full address)
	///////////////////////////////////////////////////////////////////////////////////////

	// case 0b1111aaaa: // (with 8-bit immediate) : CALL address : Subroutine call
	case 0b11110000: case 0b11110001: case 0b11110010: case 0b11110011:
	case 0b11110100: case 0b11110101: case 0b11110110: case 0b11110111:
	case 0b11111000: case 0b11111001: case 0b11111010: case 0b11111011:
	case 0b11111100: case 0b11111101: case 0b11111110: case 0b11111111:
	{
		const u8 operand = fetch();
		const u16 fulladdr = ((inst & 0x0f) << 8) | operand;
		m_stackaddr = m_pc;
		m_pc = fulladdr;
		return;
	}

	// case 0b1110aaaa: // (with 8-bit immediate) : JMP address : Direct jump
	case 0b11100000: case 0b11100001: case 0b11100010: case 0b11100011:
	case 0b11100100: case 0b11100101: case 0b11100110: case 0b11100111:
	case 0b11101000: case 0b11101001: case 0b11101010: case 0b11101011:
	case 0b11101100: case 0b11101101: case 0b11101110: case 0b11101111:
	{
		const u8 operand = fetch();
		const u16 fulladdr = ((inst & 0x0f) << 8) | operand;
		m_pc = fulladdr;
		return;
	}

	///////////////////////////////////////////////////////////////////////////////////////
	// Jump / Call Ops (partial address)
	///////////////////////////////////////////////////////////////////////////////////////

	// case 0b11000aaa: (with 8-bit immediate) : JC address : Jump if carry is set
	case 0b11000000: case 0b11000001: case 0b11000010: case 0b11000011:
	case 0b11000100: case 0b11000101: case 0b11000110: case 0b11000111:
	{
		const u8 operand = fetch();
		const u16 fulladdr = ((inst & 0x07) << 8) | operand | (m_pc & 0x800);

		if (getcarry())
			m_pc = fulladdr;

		return;
	}

	// case 0b11001aaa: (with 8-bit immediate) : JNC address : Jump if carry is not set
	case 0b11001000: case 0b11001001: case 0b11001010: case 0b11001011:
	case 0b11001100: case 0b11001101: case 0b11001110: case 0b11001111:
	{
		const u8 operand = fetch();
		const u16 fulladdr = ((inst & 0x07) << 8) | operand | (m_pc & 0x800);

		if (!getcarry())
			m_pc = fulladdr;

		return;
	}

	// case 0b10111aaa: (with 8-bit immediate) : JNZ A,address : Jump if accumulator is not 0
	case 0b10111000: case 0b10111001: case 0b10111010: case 0b10111011:
	case 0b10111100: case 0b10111101: case 0b10111110: case 0b10111111:
	{
		const u8 operand = fetch();
		const u16 fulladdr = ((inst & 0x07) << 8) | operand | (m_pc & 0x800);

		if (getacc())
			m_pc = fulladdr;

		return;
	}

	// case 0b10100aaa: (with 8-bit immediate) : JNZ R0,address : Jump if register is not 0
	case 0b10100000: case 0b10100001: case 0b10100010: case 0b10100011:
	case 0b10100100: case 0b10100101: case 0b10100110: case 0b10100111:
	{
		const u8 operand = fetch();
		const u16 fulladdr = ((inst & 0x07) << 8) | operand | (m_pc & 0x800);

		if (getreg(0))
			m_pc = fulladdr;

		return;
	}

	// case 0b10101aaa: (with 8-bit immediate) : JNZ R1,address : Jump if register is not 0
	case 0b10101000: case 0b10101001: case 0b10101010: case 0b10101011:
	case 0b10101100: case 0b10101101: case 0b10101110: case 0b10101111:
	{
		const u8 operand = fetch();
		const u16 fulladdr = ((inst & 0x07) << 8) | operand | (m_pc & 0x800);

		if (getreg(1))
			m_pc = fulladdr;

		return;
	}

	// case 0b11011aaa: (with 8-bit immediate) : JNZ R4,address : Jump if register is not 0
	case 0b11011000: case 0b11011001: case 0b11011010: case 0b11011011:
	case 0b11011100: case 0b11011101: case 0b11011110: case 0b11011111:
	{
		const u8 operand = fetch();
		const u16 fulladdr = ((inst & 0x07) << 8) | operand | (m_pc & 0x800);

		if (getreg(4))
			m_pc = fulladdr;

		return;
	}

	// case 0b11010aaa: (with 8-bit immediate) : JTMR address : Jump if time-out
	case 0b11010000: case 0b11010001: case 0b11010010: case 0b11010011:
	case 0b11010100: case 0b11010101: case 0b11010110: case 0b11010111:
	{
		const u8 operand = fetch();
		const u16 fulladdr = ((inst & 0x07) << 8) | operand | (m_pc & 0x800);

		if (m_timerover)
		{
			m_pc = fulladdr;
			m_timerover = 0;
		}
		return;
	}

	// case 0b10110aaa: (with 8-bit immediate) : JZ A,address : Jump if accumulator is 0
	case 0b10110000: case 0b10110001: case 0b10110010: case 0b10110011:
	case 0b10110100: case 0b10110101: case 0b10110110: case 0b10110111:
	{
		const u8 operand = fetch();
		const u16 fulladdr = ((inst & 0x07) << 8) | operand | (m_pc & 0x800);

		if (!getacc())
			m_pc = fulladdr;

		return;
	}

	// case 0b100nnaaa: // (with 8-bit immediate) : JAn address : Jump if accumulator bit n is set
	case 0b10000000: case 0b10000001: case 0b10000010: case 0b10000011:
	case 0b10000100: case 0b10000101: case 0b10000110: case 0b10000111:
	case 0b10001000: case 0b10001001: case 0b10001010: case 0b10001011:
	case 0b10001100: case 0b10001101: case 0b10001110: case 0b10001111:
	case 0b10010000: case 0b10010001: case 0b10010010: case 0b10010011:
	case 0b10010100: case 0b10010101: case 0b10010110: case 0b10010111:
	case 0b10011000: case 0b10011001: case 0b10011010: case 0b10011011:
	case 0b10011100: case 0b10011101: case 0b10011110: case 0b10011111:
	{
		const u8 operand = fetch();
		const u16 fulladdr = ((inst & 0x07) << 8) | operand | (m_pc & 0x800);
		const u8 bit = (inst & 0x18) >> 3;

		if (BIT(getacc(),bit))
			m_pc = fulladdr;

		return;
	}

	///////////////////////////////////////////////////////////////////////////////////////
	// Return Ops
	///////////////////////////////////////////////////////////////////////////////////////

	case 0b00101110: // RET : Return from subroutine or interrupt
	{
		m_pc = m_stackaddr;
		return;
	}

	case 0b00101111: // RETI : Return from interrupt subroutine
	{
		m_pc = m_stackaddr;
		if (m_stackcarry)
			setcarry();
		else
			clearcarry();
		return;
	}

	///////////////////////////////////////////////////////////////////////////////////////
	// Timer Ops
	///////////////////////////////////////////////////////////////////////////////////////

	case 0b00111011: // MOV A,TMRH : Move timer high nibble to accumulator
	{
		const u8 data = gettimer_upper();
		setacc(data);
		return;
	}

	case 0b00111010: // MOV A,TMRL : Move timer low nibble to accumulator
	{
		const u8 data = gettimer_lower();
		setacc(data);
		return;
	}

	case 0b00111101: // MOV TMRH,A : Move accumulator to timer high nibble
	{
		const u8 acc = getacc();
		settimer_upper(acc);
		return;
	}

	case 0b00111100: // MOV TMRL,A : Move accumulator to timer low nibble
	{
		const u8 acc = getacc();
		settimer_lower(acc);
		return;
	}

	case 0b01000111: // (with 8-bit immediate) : TIMER XXH : Set immediate data to timer counter
	{
		const u8 operand = fetch();
		settimer(operand);
		return;
	}

	///////////////////////////////////////////////////////////////////////////////////////
	// SOUND Ops
	///////////////////////////////////////////////////////////////////////////////////////

	case 0b01001011: // SOUND A : Activate sound channel with accumulator
	{
				m_sound_channel = getacc();
		m_note_counter = 0;
		m_sound_on = true;
		m_sound_pos = 0;
		u8 speed_idx = 1;
		m_sound_clock_counter = (u32)m_lfsr2div[speed_idx & 0x7f] * m_sound_freq_div * 16;
		return;
	}

	case 0b01001001: // SOUND LOOP : Turn on sound repeat cycle
	{
		m_sound_repeat = true;
		return;
	}

	case 0b01001010: // SOUND OFF : Turn off sound
	{
				m_sound_on = false;
		return;
	}

	case 0b01001000: // SOUND ONE : Turn on sound 1 cycle
	{
		m_sound_repeat = false;
		return;
	}

	case 0b01000101: // (with 4 bit immediate) : SOUND n : Activate sound channel n
	{
		u8 operand = fetch() & 0x0f;
				m_sound_channel = operand;
		m_note_counter = 0;
		m_sound_on = true;
		m_sound_pos = 0;
		u8 speed_idx = 1;
		m_sound_clock_counter = (u32)m_lfsr2div[speed_idx & 0x7f] * m_sound_freq_div * 16;
		return;
	}

	///////////////////////////////////////////////////////////////////////////////////////
	// other Ops
	///////////////////////////////////////////////////////////////////////////////////////

	case 0b00110111: // (with 00111110) : HALT : Halt system clock
	{
		const u8 operand = fetch();
		if (operand == 0b00111110) // this is a 'NOP' must HALT always be followed by NOP to work?
		{
			m_inhalt = 1;
			if (m_icount > 0)
				m_icount = 0;
		}
		else
		{
			
		}
		return;
	}

	default:
	{
		
		return;
	}
	}
}


int Ht1130::step()
{
    if (m_inhalt) { cycle(); return 1; }
    m_icount = 0;
    doOp();
    s32 diff = -m_icount;
    if (m_timer & 0x100) { m_timer -= 0x100; m_timerover = 1; }
    if (m_sound_on) {
        if (m_sound_clock_counter <= (u32)diff) {
            m_note_counter++;
            u8 limit = m_sound_channel < 12 ? 32 : 64;
            if (m_note_counter >= limit) {
                if (m_sound_repeat) m_note_counter = 0;
                else m_sound_on = false;
            }
            if (m_sound_on) m_sound_clock_counter = (u32)m_lfsr2div[1] * m_sound_freq_div * 16;
        } else {
            m_sound_clock_counter -= diff;
        }
    }
    return diff;
}

void Ht1130::saveTo(std::vector<uint8_t>& out) const
{
    auto put = [&](const void* p, size_t n) { const uint8_t* b = (const uint8_t*)p; out.insert(out.end(), b, b + n); };
    put(&m_pc, 4); put(m_regs, 5); put(&m_acc, 1); put(&m_carry, 1); put(&m_irqen, 1); put(&m_timer_en, 1);
    put(&m_inhalt, 1); put(&m_wakeline, 1); put(&m_timerover, 1); put(&m_timer, 2); put(&m_stackaddr, 2);
    put(&m_stackcarry, 1); put(m_ram, sizeof(m_ram)); put(&m_sound_on, 1); put(&m_sound_repeat, 1);
    put(&m_sound_channel, 1); put(&m_note_counter, 1); put(&m_sound_clock_counter, 4); put(&m_sound_pos, 4);
    put(&m_sound_rand, 4); put(&m_sound_signal, 4); put(&m_toneOut, 4);
}

bool Ht1130::loadFrom(const uint8_t*& p, const uint8_t* end)
{
    bool ok = true;
    auto get = [&](void* d, size_t n) { if (p + n > end) { ok = false; return; } std::memcpy(d, p, n); p += n; };
    get(&m_pc, 4); get(m_regs, 5); get(&m_acc, 1); get(&m_carry, 1); get(&m_irqen, 1); get(&m_timer_en, 1);
    get(&m_inhalt, 1); get(&m_wakeline, 1); get(&m_timerover, 1); get(&m_timer, 2); get(&m_stackaddr, 2);
    get(&m_stackcarry, 1); get(m_ram, sizeof(m_ram)); get(&m_sound_on, 1); get(&m_sound_repeat, 1);
    get(&m_sound_channel, 1); get(&m_note_counter, 1); get(&m_sound_clock_counter, 4); get(&m_sound_pos, 4);
    get(&m_sound_rand, 4); get(&m_sound_signal, 4); get(&m_toneOut, 4);
    return ok;
}
