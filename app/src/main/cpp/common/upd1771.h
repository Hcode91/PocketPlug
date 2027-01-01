// PocketPlug - NEC uPD1771C, the sound processor of the Epoch Super Cassette Vision
// SPDX-License-Identifier: BSD-3-Clause
//
// Made by a script from MAME's cpu/upd177x (copyright-holders Wilbert Pol; BSD-3-Clause), which runs the program inside the
// chip: 512 words of 16 bits. It's clocked at 6 MHz, an instruction takes 8 clocks.
#pragma once
#include <cstdint>
#include <cstring>
#include <functional>

class Upd1771 {
public:
	uint16_t rom[0x200] {};
	std::function<void(uint8_t)> m_pb_out_cb = [](uint8_t) {};
	struct State {
		uint16_t pc, counter;
		uint8_t sp, a, a_save, h, n, timer, x, y, pa, pb, ram[0x40], md0, md1, pnc1, pnc2, dac, noise_counter_bit;
		bool skip, skip_save, ts, ns, ss, dac_sign, tn_int;
	} s {};

	void reset() { uint8_t r[0x40]; std::memcpy(r, s.ram, 0x40); uint8_t p1 = s.pnc1, p2 = s.pnc2; s = State(); std::memcpy(s.ram, r, 0x40); s.pnc1 = p1; s.pnc2 = p2; s.dac_sign = true; set_noise_counter_bit(); }
	void pa_w(uint8_t d) { s.pa = d; }
	// one instruction, 8 or 16 clocks
	int step() { m_icount = 0; execute_run(); return -m_icount; }
	int level() const { return s.dac_sign ? -s.dac : s.dac; }

private:
	int m_icount = 0;
	static int bit(int v, int n) { return v >> n & 1; }
	uint16_t word(int a) const { return rom[a & 0x1ff]; }
	void op0xxx(uint16_t opcode);
	void op1xxx(uint16_t opcode);
	void op2xxx(uint16_t opcode);
	void op3xxx(uint16_t opcode);
	void op7xxx(uint16_t opcode);
	void op89xxx(uint16_t opcode);
	void opabxxx(uint16_t opcode);
	void opcdxxx(uint16_t opcode);
	void opefxxx(uint16_t opcode);
	void handle_timer();
	void set_noise_counter_bit();
	void m_cycle();
	void execute_run();
};
