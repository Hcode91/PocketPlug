// PocketPlug - General Instrument SP0256 speech processor
// SPDX-License-Identifier: BSD-3-Clause
//
// Made by a script from MAME's sound/sp0256.cpp (copyright-holders Joseph Zbiciak, Tim Lindner; BSD-3-Clause): the
// Intellivoice's with its SPB640 queue, and the one on the Jupiter Ace's speech board. sample() is due 10000 times a second
// (the clock / 312).
#pragma once
#include <cstdint>
#include <cstring>

class Sp0256 {
public:
	Sp0256() { reset(); }
	// the 2 KB mask ROM inside the chip
	void setRom(const uint8_t* d, size_t n) { std::memset(m_rom, 0, sizeof(m_rom)); for (size_t i = 0; i < n && i < 0x800; i++) { uint8_t v = d[i], r = 0; for (int b = 0; b < 8; b++) if (v >> b & 1) r |= uint8_t(0x80 >> b); m_rom[0x1000 + i] = r; } m_has = true; }
	bool has() const { return m_has; }
	void reset()
	{
		s = State();
		s.halted = 1; s.filt.rpt = -1; s.filt.rng = 1; s.lrq = 1; s.page = 0x1000 << 3; s.silent = 1; s.sby_line = 1;
	}
	void ald_w(uint8_t d) { if (!s.lrq) return; s.lrq = 0; s.ald = d << 4; s.sby_line = 0; }
	int lrq() const { return s.lrq; }
	int sby() const { return s.sby_line; }
	uint16_t spb640_r(int a) const { return a & 1 ? (s.fifo_head - s.fifo_tail >= 64 ? 0x8000 : 0) : uint16_t(s.lrq << 15); }
	void spb640_w(int a, uint16_t d)
	{
		if (!(a & 1)) ald_w(uint8_t(d));
		else if (d & 0x400) reset();
		else if (s.fifo_head - s.fifo_tail < 64) s.fifo[s.fifo_head++ & 63] = d & 0x3ff;
	}
	int sample()
	{
		if (!m_has) return 0;
		if (s.filt.rpt <= 0) micro();
		if (s.silent && s.filt.rpt <= 0) return 0;
		int16_t out[2] {}; uint32_t at = 0;
		s.filt.update(1, out, &at);
		return at ? out[0] : 0;
	}

	struct lpc12_t {
		int update(int num_samp, int16_t *out, uint32_t *optr);
		void regdec();
		int rpt, cnt; uint32_t per, rng; int amp;
		int16_t f_coef[6], b_coef[6], z_data[6][2]; uint8_t r[16]; int interp;
	private:
		static int16_t limit(int16_t s);
	};
	struct State {
		int sby_line, silent; lpc12_t filt;
		int lrq, ald, pc, stack, fifo_sel, halted;
		uint32_t mode, page, fifo_head, fifo_tail, fifo_bitp; uint16_t fifo[64];
	} s {};

private:
	uint32_t getb(int len);
	void micro();
	void SET_SBY(int v) { s.sby_line = v; }
	uint8_t m_rom[0x10000] {};
	bool m_has = false;
};
