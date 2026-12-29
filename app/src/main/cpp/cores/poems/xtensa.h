// license:BSD-3-Clause
// copyright-holders:AJR, David Haywood, R. Belmont
// PocketPlug: Tensilica Xtensa, ported from MAME's cpu/xtensa/xtensa.{cpp,h}. The memory is reached through a bus class,
// everything that changes is in one plain block (State) for save states.

#pragma once
#include <algorithm>
#include <cstdint>
#include <cstring>
#include <iterator>

namespace poems {

using u8 = uint8_t; using u16 = uint16_t; using u32 = uint32_t; using s8 = int8_t; using s16 = int16_t; using s32 = int32_t;
using s64 = int64_t; using u64 = uint64_t; using offs_t = uint32_t;

class XtensaBus {
public:
	virtual ~XtensaBus() = default;
	virtual u32 read32(u32 a) = 0;                       // word aligned
	virtual void write32(u32 a, u32 d, u32 mask) = 0;    // word aligned, mask = the bytes written
	const u8 *m_rom = nullptr; u32 m_romMask = 0;        // at 0 and at 0x20000000
	u8 *m_ram = nullptr; u32 m_ramMask = 0;              // at 0x2c000000
};

class xtensa_device
{
public:
	xtensa_device();
	void set_bus(XtensaBus *b) { m_bus = b; }
	void start();
	void reset();
	void run(s32 cycles) { m_icount += cycles; execute_run(); }
	void set_input(int line, bool on);
	u32 pc() const { return m_pc; }
	u32 reg(int n) const { return m_a[n]; }

	size_t state_size() const { return size_t(reinterpret_cast<const u8 *>(&m_state_end) - reinterpret_cast<const u8 *>(&m_a_real)); }
	void save(u8 *p) const { std::memcpy(p, &m_a_real, state_size()); }
	void load(const u8 *p) { std::memcpy(&m_a_real, p, state_size()); }

	// interrupt types (the INTTYPE configuration parameter)
	enum irq_type : u8
	{
		IRQ_LEVEL = 0,      // level-sensitive pin, cleared at the source
		IRQ_EDGE,           // edge-triggered pin, cleared by WSR.INTCLEAR
		IRQ_SOFTWARE,       // set by WSR.INTSET, cleared by WSR.INTCLEAR
		IRQ_TIMER,          // set when CCOUNT = CCOMPAREn, cleared by WSR.CCOMPAREn
		IRQ_WRITE_ERROR     // bus error on write, cleared by WSR.INTCLEAR
	};

	// configuration, fixed when a core is synthesised
	void set_startupvector(u32 vector) { m_startupvector = vector; }
	void set_kernel_exception_vector(u32 vector) { m_kernel_exception_vector = vector; }
	void set_user_exception_vector(u32 vector) { m_user_exception_vector = vector; }
	void set_double_exception_vector(u32 vector) { m_double_exception_vector = vector; }
	void set_interrupt_vector(int level, u32 vector) { m_interrupt_vector[level & 7] = vector; } // levels 2..7
	void set_window_vector_base(u32 base) { m_window_vector_base = base; m_window_vectors_set = true; } // six vectors 0x40 apart
	void set_num_aregs(int n) { m_num_physical_regs = n; } // 32 or 64
	void set_irq_level(int irq, int level) { m_irq_level[irq & 31] = level; } // 1..7
	void set_irq_type(int irq, irq_type type) { m_irq_type[irq & 31] = type; }
	void set_timer_interrupt(int timer, int irq) { m_timerint[timer % 3] = irq; } // CCOMPAREn -> interrupt number
	void set_excm_level(int level) { m_excmlevel = level; } // highest level masked by PS.EXCM
	void set_xea1(bool xea1) { m_xea1 = xea1; } // Exception Architecture 1: no PS.EXCM

private:
	// PS register fields
	static constexpr u32 PS_INTLEVEL_MASK = 0x0000000f;
	static constexpr u32 PS_EXCM          = 0x00000010;
	static constexpr u32 PS_UM            = 0x00000020;
	static constexpr u32 PS_RING_MASK     = 0x000000c0;
	static constexpr u32 PS_OWB_MASK      = 0x00000f00;
	static constexpr u32 PS_CALLINC_MASK  = 0x00030000;
	static constexpr u32 PS_WOE           = 0x00040000;
	static constexpr u32 PS_WRITE_MASK    = 0x00070fff;
	static constexpr u32 PS_WRITE_MASK_XEA1 = 0x00070f2f; // no EXCM or RING fields

	// exception causes
	enum : u8
	{
		EXCCAUSE_ILLEGAL             = 0,
		EXCCAUSE_SYSCALL             = 1,
		EXCCAUSE_IFETCH_ERROR        = 2,
		EXCCAUSE_LOADSTORE_ERROR     = 3,
		EXCCAUSE_LEVEL1_INTERRUPT    = 4,
		EXCCAUSE_ALLOCA              = 5,
		EXCCAUSE_DIVIDE_BY_ZERO      = 6,
		EXCCAUSE_PRIVILEGED          = 8,
		EXCCAUSE_LOADSTORE_ALIGNMENT = 9
	};

	// special registers
	u32 extreg_windowbase_r();
	void extreg_windowbase_w(u32 data);
	u32 extreg_windowstart_r();
	void extreg_windowstart_w(u32 data);
	u32 extreg_lbeg_r();
	void extreg_lbeg_w(u32 data);
	u32 extreg_lend_r();
	void extreg_lend_w(u32 data);
	u32 extreg_lcount_r();
	void extreg_lcount_w(u32 data);
	u32 extreg_sar_r();
	void extreg_sar_w(u32 data);
	u32 extreg_scompare1_r();
	void extreg_scompare1_w(u32 data);
	u32 extreg_ps_r();
	void extreg_ps_w(u32 data);
	u32 extreg_cacheattr_r();
	void extreg_cacheattr_w(u32 data);
	u32 extreg_epc_r(offs_t offset);
	void extreg_epc_w(offs_t offset, u32 data);
	u32 extreg_depc_r();
	void extreg_depc_w(u32 data);
	u32 extreg_eps_r(offs_t offset);
	void extreg_eps_w(offs_t offset, u32 data);
	u32 extreg_excsave_r(offs_t offset);
	void extreg_excsave_w(offs_t offset, u32 data);
	u32 extreg_ibreaka0_r();
	void extreg_ibreaka0_w(u32 data);
	u32 extreg_dbreaka0_r();
	void extreg_dbreaka0_w(u32 data);
	u32 extreg_dbreakc0_r();
	void extreg_dbreakc0_w(u32 data);
	u32 extreg_icountlevel_r();
	void extreg_icountlevel_w(u32 data);
	u32 extreg_interrupt_r();
	void extreg_intset_w(u32 data);
	u32 extreg_intclear_r();
	void extreg_intclear_w(u32 data);
	u32 extreg_intenable_r();
	void extreg_intenable_w(u32 data);
	u32 extreg_exccause_r();
	void extreg_exccause_w(u32 data);
	u32 extreg_ccount_r();
	void extreg_ccount_w(u32 data);
	u32 extreg_ccompare_r(offs_t offset);
	void extreg_ccompare_w(offs_t offset, u32 data);

	u32 ext_r(u8 n);
	void ext_w(u8 n, u32 data);

	u8 get_callinc() const { return (m_extreg_ps & PS_CALLINC_MASK) >> 16; }
	void set_callinc(u8 val) { m_extreg_ps = (m_extreg_ps & ~PS_CALLINC_MASK) | (u32(val & 3) << 16); }
	u32 cintlevel() const;

	void handle_bz(u32 inst);
	void handle_retw();
	bool cwoe() const;
	bool ws_bit(u32 window) const { return m_extreg_windowstart >> (window & m_windowbase_mask) & 1; }
	void set_ws_bit(u32 window, bool value);
	void set_windowbase(u32 wb);
	u8 window_class(u32 inst, u8 op0) const;
	u8 live_frame_above(u8 need) const;
	u32 overflow_vector(u32 window) const;
	bool window_check(u8 need);
	void raise_window_exception(u32 vector, u32 owb);
	void check_interrupts();
	void acknowledge_irqs(u32 mask);
	void take_interrupt(int level, u32 mask);
	void take_exception(u8 cause);
	void abort_instruction(u8 cause);
	void update_timers();
	void getop_and_execute();
	void idle_skip(const u8 *p);
	void execute_run();

	u32 get_reg(u8 reg) const { return m_a[reg]; }
	void set_reg(u8 reg, u32 value) { m_a[reg] = value; }

	u32 get_mem32(u32 addr);
	void set_mem32(u32 addr, u32 data);

	u8 get_mem8(u32 addr);
	void set_mem8(u32 addr, u8 data);

	u16 get_mem16(u32 addr);
	void set_mem16(u32 addr, u16 data);

	void handle_reserved(u32 inst);

	void switch_windowbase(s32 change);

	// internal state
	u32 m_a_real[64]; // NAREG physical registers
	u32 m_a[16];
	u32 m_pc;
	s32 m_icount;

	u32 m_extreg_windowbase;
	u32 m_extreg_windowstart;
	u32 m_extreg_sar;
	u32 m_extreg_scompare1;
	u32 m_extreg_lbeg;
	u32 m_extreg_lend;
	u32 m_extreg_lcount;
	u32 m_extreg_ps;
	u32 m_extreg_cacheattr;
	u32 m_extreg_epc[8];      // EPC1..EPC7
	u32 m_extreg_depc;
	u32 m_extreg_eps[8];      // EPS2..EPS7
	u32 m_extreg_excsave[8];  // EXCSAVE1..EXCSAVE7
	u32 m_extreg_ibreaka0;
	u32 m_extreg_dbreaka0;
	u32 m_extreg_dbreakc0;
	u32 m_extreg_icountlevel;
	u32 m_extreg_interrupt;
	u32 m_extreg_intenable;
	u32 m_extreg_exccause;
	u32 m_extreg_ccount;
	u32 m_extreg_ccompare[3];
	u32 m_nextpc;
	u32 m_lcount_at_fetch;
	bool m_waiting;           // suspended by WAITI
	bool m_aborted;           // current instruction raised an exception
	u32 m_state_end;

	XtensaBus *m_bus = nullptr;

	// config
	u32 m_num_physical_regs;
	u32 m_startupvector;
	u32 m_kernel_exception_vector;
	u32 m_user_exception_vector;
	u32 m_double_exception_vector;
	u32 m_interrupt_vector[8];
	u32 m_window_vector_base;
	bool m_window_vectors_set;
	u8 m_irq_level[32];
	u8 m_irq_type[32];
	int m_timerint[3];
	u8 m_excmlevel;
	bool m_xea1;

	// derived from config at start
	u32 m_level_mask[8];         // interrupts at each level
	u32 m_irq_soft_mask;         // software-type interrupts
	u32 m_irq_level_sensitive_mask; // level-type interrupts
	int m_nlevel;
	int m_ncompare;
	u32 m_ps_write_mask;
	u32 m_loop_disable_mask;   // PS bits that disable zero-overhead loops
	u32 m_windowbase_mask;     // NAREG/4 - 1
};

} // namespace poems
