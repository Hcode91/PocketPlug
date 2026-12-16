// PocketPlug - Oki MSM665xx (nX-8/500S core) microcontroller
// SPDX-License-Identifier: BSD-3-Clause
//
// Port of MAME's devices/cpu/olms66k/msm665xx.cpp (AJR; BSD-3-Clause). The instruction state
// machine, decode tables and ALU are MAME's, unchanged apart from the memory accessors, which go
// to a Bus. MAME's core has no interrupts: this port adds maskable interrupt acceptance at
// instruction boundaries (the machine says which vector is pending; PC, CSR when expanded, ACC,
// LRB and PSW are pushed, MIE cleared, PC loaded from the vector), as the MSM66573 manual
// describes. The SFRs and internal RAM are the machine's, so the CPU registers that live there
// (SSP, LRB, PSW, ACC, TSR, DSR, ROMWIN, MEMSCON) are public for it to map.

#pragma once
#include <cstdint>
#include <cstring>

class Msm665xx {
public:
    typedef uint8_t u8; typedef uint16_t u16; typedef uint32_t u32; typedef int8_t s8; typedef int16_t s16; typedef int32_t s32;
    struct Bus {
        virtual ~Bus() = default;
        virtual u8 prog_r8(u32 a) = 0;
        virtual u8 data_r8(u32 a) = 0;
        virtual u16 data_r16(u32 a) = 0;        // word aligned (bit 0 ignored)
        virtual void data_w8(u32 a, u8 d) = 0;
        virtual void data_w16(u32 a, u16 d) = 0;
        virtual int irq_pending() { return -1; }   // vector address of the interrupt to take, or -1
        virtual void irq_taken(int vector) {}
    };
    explicit Msm665xx(Bus* bus) : m_bus(bus) {}
    void reset();
    // runs at least `cycles` clock states (2 states per minimum instruction); returns the states run
    int run(int cycles);
    u32 pc() const { return u32(m_csr) << 16 | m_pc; }
    u32 ppc() const { return m_ppc; }

    // registers mapped in the SFR area by the machine
    u16 m_acc = 0, m_pc = 0;
    u32 m_ppc = 0;
    u16 m_psw = 0, m_lrb = 0, m_ssp = 0;
    u8 m_csr = 0, m_dsr = 0, m_tsr = 0, m_romwin = 0x30, m_memscon = 0;

    enum class inst_state : u8;

private:
    template <typename T> static constexpr int NXBIT(T x, int n) { return int((x >> n) & 1); }
    template <typename T> static constexpr T NXBIT(T x, int n, int w) { return T((x >> n) & ((T(1) << w) - 1)); }
    static s32 sext_(u32 v, int bits) { return s32(v << (32 - bits)) >> (32 - bits); }
    u16 prog_r16u(u32 a) { return u16(m_bus->prog_r8(a & 0xfffff) | m_bus->prog_r8((a + 1) & 0xfffff) << 8); }
    bool irq_check();

    Bus* m_bus;
public:
    inst_state m_state;
    u8 m_inst = 0;
    u8 m_fetch_byte = 0;
    u16 m_adr = 0;
    u16 m_seg = 0;
    u16 m_tmp[2] = {0, 0};
    int m_icount = 0;
private:
	u16 addr_lr(u8 n) const noexcept { return 0x0200 + (n & 7) + (m_lrb & 0x00ff) * 8; }
	u16 addr_er(u8 n) const noexcept { return 0x0200 + (n & 3) * 2 + (m_lrb & 0x00ff) * 8; }
	u16 addr_pr(u8 n) const noexcept { return 0x0200 + (n & 3) * 2 + (m_psw & 0x0007) * 8; }

	void set_adr_fix8(u8 fix8) noexcept { m_adr = 0x0200 | fix8; m_seg = 0; }
	void set_adr_off8(u8 off8) noexcept { m_adr = (m_lrb & 0xff00) | off8; m_seg = get_seg(m_adr); }
	void set_adr_sfr8(u8 sfr8) noexcept { m_adr = sfr8; m_seg = 0; }

	u16 get_seg(u16 addr) const noexcept;

	u8 data_read_byte(u16 seg, u16 adr) { return s16(seg) < 0 ? m_bus->prog_r8(u32(seg) << 16 | adr) : m_bus->data_r8(u32(seg) << 16 | adr); }
	u16 data_read_word(u16 seg, u16 adr) { return s16(seg) < 0 ? prog_r16u(u32(seg) << 16 | adr) : m_bus->data_r16(u32(seg) << 16 | adr); }
	void data_write_byte(u16 seg, u16 adr, u8 data) { m_bus->data_w8(u32(seg) << 16 | adr, data); }
	void data_write_word(u16 seg, u16 adr, u16 data) { m_bus->data_w16(u32(seg) << 16 | adr, data); }

	void next_inst() { if (irq_check()) return; m_inst = m_fetch_byte; m_state = s_inst_decode[NXBIT(m_psw, 12)][m_inst]; m_ppc = u32(m_csr) << 16 | u16(m_pc - 1);  }
	void next_inst_and_store_byte(u8 data) { data_write_byte(m_seg, m_adr, data); if (irq_check()) return; m_inst = m_fetch_byte; m_state = s_inst_decode[NXBIT(m_psw, 12)][m_inst]; m_ppc = u32(m_csr) << 16 | u16(m_pc - 1);  }
	void next_inst_and_store_word(u16 data) { data_write_word(m_seg, m_adr, data); if (irq_check()) return; m_inst = m_fetch_byte; m_state = s_inst_decode[NXBIT(m_psw, 12)][m_inst]; m_ppc = u32(m_csr) << 16 | u16(m_pc - 1);  }
	void prefetch() { m_fetch_byte = m_bus->prog_r8(u32(m_csr) << 16 | m_pc); ++m_pc; }

	void acc_load_byte(u8 data) noexcept
	{
		m_acc = (m_acc & 0xff00) | data;
		if (data == 0)
			m_psw |= 0x4000;
		else
			m_psw &= 0xbfff;
		m_psw &= 0xefff;
	}

	void acc_load_word(u16 data) noexcept
	{
		m_acc = data;
		if (data == 0)
			m_psw |= 0x4000;
		else
			m_psw &= 0xbfff;
		m_psw |= 0x1000;
	}

	void setzs_byte(u8 data) noexcept
	{
		if (data == 0)
			m_psw |= 0x4000;
		else
			m_psw &= 0xbfff;
		if (s8(data) < 0)
			m_psw |= 0x0800;
		else
			m_psw &= 0xf7ff;
	}

	void setzs_word(u16 data) noexcept
	{
		if (data == 0)
			m_psw |= 0x4000;
		else
			m_psw &= 0xbfff;
		if (s16(data) < 0)
			m_psw |= 0x0800;
		else
			m_psw &= 0xf7ff;
	}

	u16 do_add(u16 n1, u16 n2, bool c = false) noexcept;
	u8 do_addb(u8 n1, u8 n2, bool c = false) noexcept;
	u16 do_sub(u16 n1, u16 n2, bool c = false) noexcept;
	u8 do_subb(u8 n1, u8 n2, bool c = false) noexcept;
	u16 do_aluop_word(u16 n1, u16 n2) noexcept;
	u8 do_aluop_byte(u8 n1, u8 n2) noexcept;
	u16 do_inc(u16 n) noexcept;
	u8 do_incb(u8 n) noexcept;
	u16 do_dec(u16 n) noexcept;
	u8 do_decb(u8 n) noexcept;
	u16 do_rol(u16 n) noexcept;
	u8 do_rolb(u8 n) noexcept;
	u16 do_ror(u16 n) noexcept;
	u8 do_rorb(u8 n) noexcept;
	void do_mul(u16 n) noexcept;
	void do_div(u16 n) noexcept;
	void do_divb(u8 n) noexcept;
	void do_divq(u16 n) noexcept;

    static const inst_state s_inst_decode[2][0x100];
    static const inst_state s_prefixed_inst_decode[2][0x100];
};
