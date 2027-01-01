// PocketPlug - Sharp SM8500 processor, the one in the SM8521 of the Tiger Game.com
// SPDX-License-Identifier: BSD-3-Clause
//
// Made by a script from MAME's cpu/sm8500 (copyright-holders Wilbert Pol; BSD-3-Clause).
#pragma once
#include <cstdint>
#include <functional>

class Sm8500 {
public:
	static constexpr int ILL_INT = 0, DMA_INT = 1, TIM0_INT = 2, EXT_INT = 3, UART_INT = 4, LCDC_INT = 5, TIM1_INT = 6, CK_INT = 7, PIO_INT = 8, WDT_INT = 9, NMI_INT = 10;
	std::function<uint8_t(uint32_t)> m_rd;
	std::function<void(uint32_t, uint8_t)> m_wr;
	std::function<void(int)> m_timer_func = [](int) {}, m_dma_func = [](int) {};
	void reset() { device_reset(); }
	void line(int n, int state) { execute_set_input(n, state); }
	int step() { m_icount = 0; execute_run(); return -m_icount; }
	struct Regs {
		uint16_t m_PC, m_SP, m_IFLAGS, m_oldpc; uint8_t m_IE0, m_IE1, m_IR0, m_IR1, m_SYS, m_CKC, m_clock_changed, m_PS0, m_PS1, m_CheckInterrupts, m_halted;
		uint8_t m_register_ram[0x108];
	} s {};

private:
	static constexpr uint8_t FLAG_C = 0x80, FLAG_Z = 0x40, FLAG_S = 0x20, FLAG_V = 0x10, FLAG_D = 0x08, FLAG_H = 0x04, FLAG_B = 0x02, FLAG_I = 0x01;
	int m_icount = 0;
	void get_sp();
	uint8_t mem_readbyte(uint32_t offset) const;
	void mem_writebyte(uint32_t offset, uint8_t data);
	uint16_t mem_readword(uint32_t a) const { return uint16_t(mem_readbyte(a) << 8 | mem_readbyte(a + 1)); }
	void mem_writeword(uint32_t a, uint16_t d) { mem_writebyte(a, uint8_t(d >> 8)); mem_writebyte(a + 1, uint8_t(d)); }
	void device_reset(); void take_interrupt(uint16_t vector); void process_interrupts(); void execute_run(); void execute_set_input(int inptnum, int state);
};
