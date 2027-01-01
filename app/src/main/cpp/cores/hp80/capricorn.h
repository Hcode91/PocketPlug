// PocketPlug - HP "Capricorn" CPU (1MB1), the processor of the Series 80 computers
// SPDX-License-Identifier: BSD-3-Clause
//
// MAME's cpu/capricorn (F. Ulivi; BSD-3-Clause) with its device framework replaced by a small bus interface.
#pragma once
#include <cstdint>

struct CapricornState
{
	uint8_t m_reg[ 64 ];    // R00-R77
	uint8_t m_arp, m_drp, m_reg_E;
	uint16_t m_flags, m_genpc;
	bool m_flatten;         // Consecutive accesses to memory are "flattened"
	uint16_t m_start_addr, m_curr_addr;
	int32_t m_icount;
};

class Capricorn : public CapricornState
{
public:
	struct Bus
	{
		virtual ~Bus() = default;
		virtual uint8_t capRead(uint16_t a) = 0;
		virtual void capWrite(uint16_t a, uint8_t d) = 0;
		virtual uint8_t capFetch(uint16_t a) = 0;
		virtual void capLma(bool) {}            // start of a Load Memory Address cycle, true for a LMARD one
		virtual void capOpcode(uint8_t) {}      // each opcode fetched
		virtual uint8_t capIntack() = 0;        // interrupt acknowledge: the vector
	};
	explicit Capricorn(Bus& b) : CapricornState(), m_bus(b), m_cache{ b }, m_program{ b } { }

	uint8_t flatten_burst();
	void device_reset();
	void setIrq(bool on);
	int step();             // one instruction or the start of an interrupt: its cycles

private:
	Bus& m_bus;
	struct Fetch { Bus& b; uint8_t read_byte(uint16_t a) { return b.capFetch(a); } } m_cache;
	struct Data { Bus& b; uint8_t read_byte(uint16_t a) { return b.capRead(a); } void write_byte(uint16_t a, uint8_t d) { b.capWrite(a, d); } } m_program;
	void m_opcode_func(uint8_t op) { m_bus.capOpcode(op); }
	void m_lma_out(bool lmard) { m_bus.capLma(lmard); }
	uint8_t m_intack_in() { return m_bus.capIntack(); }

	// Effective Addresses
	// When b17 = 0, b15..b0 hold 16-bit memory address
	// When b17 = 1, b5..b0 hold register index
	typedef unsigned ea_addr_t;

	void start_mem_burst(ea_addr_t addr , bool lmard = false);
	uint16_t read_u16(ea_addr_t addr , bool lmard = true);
	void write_u16(ea_addr_t addr , uint16_t v);
	uint8_t RM(ea_addr_t& addr);
	void WM(ea_addr_t& addr , uint8_t v);
	uint8_t fetch();
	void offset_pc(uint16_t offset);
	void vector_to_pc(uint8_t vector);
	void do_jump(bool condition);
	uint8_t get_lower_boundary() const;
	uint8_t get_upper_boundary() const;
	void update_flags_right(uint8_t res);
	void update_flags_left(uint8_t res);
	void update_flags_every(uint8_t res);
	ea_addr_t get_ea_reg_imm();
	ea_addr_t get_ea_lit_imm(bool multibyte);
	ea_addr_t get_ea_reg_dir();
	ea_addr_t get_ea_lit_dir();
	ea_addr_t get_ea_reg_indir();
	ea_addr_t get_ea_idx_dir();
	ea_addr_t get_ea_jsbx();
	ea_addr_t get_ea_lit_indir();
	ea_addr_t get_ea_idx_indir();

	static uint8_t add_bcd_digits(uint8_t first , uint8_t second , bool& carry);
	static uint8_t add_bcd_bytes(uint8_t first , uint8_t second , bool& carry);
	static uint8_t sub_bcd_digits(uint8_t first , uint8_t second , bool& carry);
	static uint8_t sub_bcd_bytes(uint8_t first , uint8_t second , bool& carry);

	void do_AN_op(ea_addr_t ea);
	void do_LD_op(ea_addr_t ea , bool multibyte);
	void do_ST_op(ea_addr_t ea , bool multibyte);
	void do_AD_op(ea_addr_t ea , bool multibyte);
	void do_SB_op(ea_addr_t ea , bool multibyte);
	void do_CM_op(ea_addr_t ea , bool multibyte);
	void do_OR_op(bool multibyte);
	void do_XR_op(bool multibyte);
	void do_IC_op(bool multibyte);
	void do_DC_op(bool multibyte);
	void do_TC_op(bool multibyte);
	void do_NC_op(bool multibyte);
	void do_TS_op(bool multibyte);
	void do_CL_op(bool multibyte);
	void do_EL_op(bool multibyte);
	void do_LL_op(bool multibyte);
	void do_ER_op(bool multibyte);
	void do_LR_op(bool multibyte);
	void do_SAD_op();
	void do_PAD_op();
	void do_RTN_op();
	void push_pc();
	void do_JSB_op(ea_addr_t ea);
	void do_PU_op(bool multibyte , bool direct , bool increment);
	void do_PO_op(bool multibyte , bool direct , bool increment);

	void execute_one(uint8_t opcode);
	void take_interrupt();
};
