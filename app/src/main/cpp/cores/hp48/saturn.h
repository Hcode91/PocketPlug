// PocketPlug - Saturn CPU
// SPDX-License-Identifier: BSD-3-Clause
//
// MAME's cpu/saturn (Peter Trauner, Antoine Mine; BSD-3-Clause) with its device framework replaced by a small bus
// interface. satops.ipp and sattable.ipp are MAME's files; what
// was corrected in the first (constants, the sticky bit, SREQ?) is marked PocketPlug.
#ifndef MAME_CPU_SATURN_SATURN_H
#define MAME_CPU_SATURN_SATURN_H

#pragma once
#include <cstdint>
#include <cstring>

#define SATURN_IRQ_LINE 0
#define SATURN_NMI_LINE 1
#define SATURN_WAKEUP_LINE 2

// what a save state holds
struct SaturnState
{
	typedef uint8_t Saturn64[16];
	Saturn64 m_reg[9] = {}; //r0,r1,r2,r3,r4,a,b,c,d
	uint32_t m_d[2] = {}, m_pc = 0, m_oldpc = 0, m_rstk[8] = {}; // 20 bit, packed addresses
	uint8_t m_p = 0; // 4 bit pointer
	uint16_t m_out = 0; // 12 bit (packed)
	uint8_t m_carry = 0, m_decimal = 0;
	uint16_t m_st = 0; // status 16 bit
	uint8_t m_hst = 0; // hardware status 4 bit
	uint8_t m_nmi_state = 0, m_irq_state = 0;
	uint8_t m_irq_enable = 0;     /* INTON / INTOFF */
	uint8_t m_in_irq = 0;         /* already servicing IRQ */
	uint8_t m_pending_irq = 0;    /* IRQ is pending */
	uint8_t m_sleeping = 0;       /* low-consumption state */
	int32_t m_monitor_id = 0, m_monitor_in = 0, m_icount = 0;
};

class saturn_device : public SaturnState
{
public:
	struct Bus
	{
		virtual ~Bus() = default;
		virtual uint8_t satFetch(uint32_t a) = 0;
		virtual uint8_t satRead(uint32_t a) = 0;
		virtual void satWrite(uint32_t a, uint8_t d) = 0;
		virtual void satCrc(uint32_t a, uint8_t d) = 0;
		virtual void satOut(uint32_t v) = 0;
		virtual uint32_t satIn() = 0;
		virtual void satReset() = 0;
		virtual void satConfig(uint32_t v) = 0;
		virtual void satUnconfig(uint32_t v) = 0;
		virtual uint32_t satId() = 0;
		virtual void satRsi() = 0;
	};
	explicit saturn_device(Bus& b) : m_bus(b), m_cache{ b }, m_program{ b } { }
	void clear() { static_cast<SaturnState&>(*this) = SaturnState(); }
	void device_reset() { m_pc = 0; m_sleeping = 0; m_irq_enable = 0; m_in_irq = 0; }
	void pulse(int line);
	void run(int cycles);
	bool asleep() const { return m_sleeping; }
	uint32_t pc() const { return m_pc; }

private:
	Bus& m_bus;
	struct Fetch { Bus& b; uint8_t read_byte(uint32_t a) { return b.satFetch(a); } } m_cache;
	struct Data { Bus& b; uint8_t read_byte(uint32_t a) { return b.satRead(a); } void write_byte(uint32_t a, uint8_t d) { b.satWrite(a, d); } } m_program;
	void m_out_func(uint32_t v) { m_bus.satOut(v); }
	uint32_t m_in_func() { return m_bus.satIn(); }
	void m_reset_func(int) { m_bus.satReset(); }
	void m_config_func(uint32_t v) { m_bus.satConfig(v); }
	void m_unconfig_func(uint32_t v) { m_bus.satUnconfig(v); }
	uint32_t m_id_func() { return m_bus.satId(); }
	void m_crc_func(uint32_t a, uint8_t d, uint32_t) { m_bus.satCrc(a, d); }
	void m_rsi_func(int) { m_bus.satRsi(); }

	void saturn_take_irq();
	int READ_OP();
	int READ_OP_ARG();
	int READ_OP_ARG8();
	int8_t READ_OP_DIS8();
	int READ_OP_ARG12();
	int READ_OP_DIS12();
	int READ_OP_ARG16();
	int16_t READ_OP_DIS16();
	int READ_OP_ARG20();
	int READ_NIBBLE(uint32_t adr);
	int READ_8(uint32_t adr);
	int READ_12(uint32_t adr);
	int READ_16(uint32_t adr);
	int READ_20(uint32_t adr);
	void WRITE_NIBBLE(uint32_t adr, uint8_t nib);
	int S64_READ_X(int r);
	int S64_READ_WORD(int r);
	int S64_READ_A(int r);
	void S64_WRITE_X(int r, int v);
	void S64_WRITE_WORD(int r, int v);
	void S64_WRITE_A(int r, int v);
	uint32_t saturn_pop();
	void saturn_push(uint32_t adr);
	void saturn_interrupt_on();
	void saturn_interrupt_off();
	void saturn_reset_interrupt();
	void saturn_mem_reset();
	void saturn_mem_config();
	void saturn_mem_unconfig();
	void saturn_mem_id();
	void saturn_shutdown();
	void saturn_bus_command_b();
	void saturn_bus_command_c();
	void saturn_bus_command_d();
	void saturn_serial_request();
	void saturn_out_c();
	void saturn_out_cs();
	void saturn_in(int reg);
	void saturn_sethex() { m_decimal=0; }
	void saturn_setdec() { m_decimal=1; }
	void saturn_clear_st();
	void saturn_st_to_c();
	void saturn_c_to_st();
	void saturn_exchange_c_st();
	void saturn_jump_after_test();
	void saturn_st_clear_bit();
	void saturn_st_set_bit();
	void saturn_st_jump_bit_clear();
	void saturn_st_jump_bit_set();
	void saturn_hst_clear_bits();
	void saturn_hst_bits_cleared();
	void saturn_exchange_p();
	void saturn_p_to_c();
	void saturn_c_to_p();
	void saturn_dec_p();
	void saturn_inc_p();
	void saturn_load_p();
	void saturn_p_equals();
	void saturn_p_not_equals();
	void saturn_ca_p_1();
	void saturn_load_reg(int reg);
	void saturn_jump(int adr, int jump);
	void saturn_call(int adr);
	void saturn_return(int yes);
	void saturn_return_carry_set();
	void saturn_return_carry_clear();
	void saturn_return_interrupt();
	void saturn_return_xm_set();
	void saturn_pop_c();
	void saturn_push_c();
	void saturn_indirect_jump(int reg);
	void saturn_equals_zero(int reg, int begin, int count);
	void saturn_equals(int reg, int begin, int count, int right);
	void saturn_not_equals_zero(int reg, int begin, int count);
	void saturn_not_equals(int reg, int begin, int count, int right);
	void saturn_greater(int reg, int begin, int count, int right);
	void saturn_greater_equals(int reg, int begin, int count, int right);
	void saturn_smaller_equals(int reg, int begin, int count, int right);
	void saturn_smaller(int reg, int begin, int count, int right);
	void saturn_jump_bit_clear(int reg);
	void saturn_jump_bit_set(int reg);
	void saturn_load_pc(int reg);
	void saturn_store_pc(int reg);
	void saturn_exchange_pc(int reg);
	void saturn_load_adr(int reg, int nibbles);
	void saturn_add_adr(int reg);
	void saturn_sub_adr(int reg);
	void saturn_adr_to_reg(int adr, int reg);
	void saturn_reg_to_adr(int reg, int adr);
	void saturn_adr_to_reg_word(int adr, int reg);
	void saturn_reg_to_adr_word(int reg, int adr);
	void saturn_exchange_adr_reg(int adr, int reg);
	void saturn_exchange_adr_reg_word(int adr, int reg);
	void saturn_load_nibbles(int reg, int begin, int count, int adr);
	void saturn_store_nibbles(int reg, int begin, int count, int adr);
	void saturn_clear_bit(int reg);
	void saturn_set_bit(int reg);
	void saturn_clear(int reg, int begin, int count);
	void saturn_exchange(int left, int begin, int count, int right);
	void saturn_copy(int dest, int begin, int count, int src);
	void saturn_add(int reg, int begin, int count, int right);
	void saturn_add_const(int reg, int begin, int count, uint8_t right);
	void saturn_sub(int reg, int begin, int count, int right);
	void saturn_sub_const(int reg, int begin, int count, int right);
	void saturn_sub2(int reg, int begin, int count, int right);
	void saturn_increment(int reg, int begin, int count);
	void saturn_decrement(int reg, int begin, int count);
	void saturn_invert(int reg, int begin, int count);
	void saturn_negate(int reg, int begin, int count);
	void saturn_or(int dest, int begin, int count, int src);
	void saturn_and(int dest, int begin, int count, int src);
	void saturn_shift_nibble_left(int reg, int begin, int count);
	void saturn_shift_nibble_right(int reg, int begin, int count);
	void saturn_rotate_nibble_left_w(int reg);
	void saturn_rotate_nibble_right_w(int reg);
	void saturn_shift_right(int reg, int begin, int count);
	void saturn_invalid3(int op1, int op2, int op3);
	void saturn_invalid4(int op1, int op2, int op3, int op4);
	void saturn_invalid5(int op1, int op2, int op3, int op4, int op5);
	void saturn_invalid6(int op1, int op2, int op3, int op4, int op5, int op6);
	void saturn_instruction_0e();
	void saturn_instruction_1();
	void saturn_instruction_80();
	void saturn_instruction_81a();
	void saturn_instruction_81();
	void saturn_instruction_8();
	void saturn_instruction_9();
	void saturn_instruction_a();
	void saturn_instruction_b();
	void saturn_instruction();
};
#endif
