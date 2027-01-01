// PocketPlug - the CD-i's CD interface, the CDIC of the "Mono-I" players
// SPDX-License-Identifier: BSD-3-Clause
//
// MAME's philips/cdicdic.cpp (Ryan Holtz, Vincent Halver), taken out of MAME.
#pragma once
#include "disc.h"
#include <algorithm>
#include <cstdint>
#include <cstring>
#include <functional>
#include <utility>

struct CdicState {
	uint16_t m_command = 0;             // 303c00
	uint32_t m_time = 0;                // 303c02
	uint16_t m_file = 0;                // 303c06
	uint32_t m_channel = 0xffffffff;    // 303c08
	uint16_t m_audio_channel = 0xffff;  // 303c0c
	uint16_t m_audio_buffer = 0;        // 303ff4
	uint16_t m_x_buffer = 0;            // 303ff6
	uint16_t m_dma_control = 0;         // 303ff8
	uint16_t m_z_buffer = 0;            // 303ffa
	uint16_t m_interrupt_vector = 0x0f; // 303ffc
	uint16_t m_data_buffer = 0;         // 303ffe
	bool m_cd_byteswap = false;
	uint8_t m_disc_command = 0, m_disc_mode = 0, m_disc_spinup_counter = 0;
	uint32_t m_curr_lba = 0;
	uint8_t m_audio_sector_counter = 0, m_audio_format_sectors = 0;
	bool m_decoding_audio_map = false;
	uint16_t m_decode_addr = 0xffff;
	uint8_t m_atten[4] = { 0xff, 0xff, 0xff, 0xff };     // L to L, L to R, R to R, R to L
	int16_t m_xa_last[4] {};
	float m_deemph_x1[2] {}, m_deemph_y1[2] {};
	alignas(2) uint8_t m_ram[0x4000] {};
};

class Cdic : public CdicState {
public:
	std::function<void(int)> irq;
	// the processor's DMA channel 1 moves count words between its memory at addr and ours; true: into the memory
	std::function<bool(uint32_t& addr, uint32_t& count)> dma;
	std::function<uint16_t(uint32_t)> readMem;
	std::function<void(uint32_t, uint16_t)> writeMem;
	std::function<void(const int16_t* left, const int16_t* right, int n, double rate)> play;
	CdiDisc* disc = nullptr;

	void reset() { static_cast<CdicState&>(*this) = CdicState(); irq(0); }
	void restored() { update_interrupt_state(); }
	uint16_t regs_r(uint32_t offset);
	void regs_w(uint32_t offset, uint16_t data, uint16_t mem_mask);
	uint16_t ram_r(uint32_t offset) const { return reinterpret_cast<const uint16_t*>(m_ram)[offset & 0x1fff]; }
	void ram_w(uint32_t offset, uint16_t data, uint16_t mem_mask) { uint16_t& w = reinterpret_cast<uint16_t*>(m_ram)[offset & 0x1fff]; w = uint16_t((w & ~mem_mask) | (data & mem_mask)); }
	uint8_t intack_r() const { return uint8_t(m_interrupt_vector); }
	void atten_w(uint32_t state);
	void sector_tick();                 // both 75 times a second
	void audio_tick();
	bool reading() const { return m_disc_command != 0; }

private:
	static constexpr uint32_t bitOf(uint32_t x, int n) { return x >> n & 1; }
	enum : uint8_t
	{
		DISC_NONE,
		DISC_MODE1,
		DISC_MODE2,
		DISC_CDDA,
		DISC_TOC
	};

	enum
	{
		SECTOR_SYNC        = 0,

		SECTOR_HEADER      = 12,

		SECTOR_MINUTES     = 12,
		SECTOR_SECONDS     = 13,
		SECTOR_FRACS       = 14,
		SECTOR_MODE        = 15,

		SECTOR_FILE1       = 16,
		SECTOR_CHAN1       = 17,
		SECTOR_SUBMODE1    = 18,
		SECTOR_CODING1     = 19,

		SECTOR_FILE2       = 20,
		SECTOR_CHAN2       = 21,
		SECTOR_SUBMODE2    = 22,
		SECTOR_CODING2     = 23,

		SECTOR_DATA        = 24,

		SECTOR_SIZE        = 2352,
		SECTOR_AUDIO_SIZE  = 2304,

		SECTOR_DATASIZE    = 2048,
		SECTOR_AUDIOSIZE   = 2304,
		SECTOR_VIDEOSIZE   = 2324,

		SUBMODE_EOF        = 0x80,
		SUBMODE_RT         = 0x40,
		SUBMODE_FORM       = 0x20,
		SUBMODE_TRIG       = 0x10,
		SUBMODE_DATA       = 0x08,
		SUBMODE_AUDIO      = 0x04,
		SUBMODE_VIDEO      = 0x02,
		SUBMODE_EOR        = 0x01,

		CODING_EMPHASIS    = 0x40,

		CODING_BPS_MASK    = 0x30,
		CODING_4BPS        = 0x00,
		CODING_8BPS        = 0x10,
		CODING_16BPS       = 0x20,
		CODING_BPS_MPEG    = 0x30,

		CODING_RATE_MASK   = 0x0c,
		CODING_37KHZ       = 0x00,
		CODING_18KHZ       = 0x04,
		CODING_RATE_RESV   = 0x08,
		CODING_44KHZ       = 0x0c,

		CODING_CHAN_MASK   = 0x03,
		CODING_MONO        = 0x00,
		CODING_STEREO      = 0x01,
		CODING_CHAN_RESV   = 0x02,
		CODING_CHAN_MPEG   = 0x03,

		SUBCODE_Q_CONTROL       = 12,
		SUBCODE_Q_TRACK         = 13,
		SUBCODE_Q_INDEX         = 14,
		SUBCODE_Q_MODE1_MINS    = 15,
		SUBCODE_Q_MODE1_SECS    = 16,
		SUBCODE_Q_MODE1_FRAC    = 17,
		SUBCODE_Q_MODE1_ZERO    = 18,
		SUBCODE_Q_MODE1_AMINS   = 19,
		SUBCODE_Q_MODE1_ASECS   = 20,
		SUBCODE_Q_MODE1_AFRAC   = 21,
		SUBCODE_Q_CRC0          = 22,
		SUBCODE_Q_CRC1          = 23
	};

	int16_t m_samples[2][18 * 28 * 2 * 8 + 16];
	void decode_xa_unit(const uint8_t param, int16_t sample, int16_t &sample0, int16_t &sample1, int16_t &out_buffer);
	void decode_8bit_xa_unit(int channel, uint8_t param, const uint8_t *data, int16_t *out_buffer);
	void decode_4bit_xa_unit(int channel, uint8_t param, const uint8_t *data, uint8_t shift, int16_t *out_buffer);
	void play_xa_group(const uint8_t coding, const uint8_t *data, const uint16_t idx);
	void play_audio_sector(const uint8_t coding, const uint8_t *data);
	void play_cdda_sector(const uint8_t *data);
	void process_audio_map();

	void descramble_sector(uint8_t *buffer);
	bool is_valid_sector(const uint8_t *buffer);
	bool is_mode2_sector_selected(const uint8_t *buffer);
	bool is_mode2_audio_selected(const uint8_t *buffer);

	void process_disc_sector();
	void process_sector_data(const uint8_t *buffer, const uint8_t *subcode_buffer);
	void init_disc_read(uint8_t disc_mode);
	void cancel_disc_read();
	void handle_cdic_command();

	void update_interrupt_state();

	uint32_t lba_from_time();

	static uint8_t get_sector_count_for_coding(uint8_t coding);

	static const int16_t s_xa_filter_coef[4][2];
	static const uint16_t s_crc_ccitt_table[256];
};
