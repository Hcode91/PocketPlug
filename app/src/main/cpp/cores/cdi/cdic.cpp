// PocketPlug - the CD-i's CDIC. See cdic.h.
// SPDX-License-Identifier: BSD-3-Clause
// copyright-holders: Ryan Holtz, Vincent Halver (MAME)
#include "cdic.h"

static constexpr int16_t clip_int16(int32_t sample)
{
	return int16_t(std::clamp<int32_t>(sample, -32768, 32767));
}

const int16_t Cdic::s_xa_filter_coef[4][2] =
{
	{ 0x000,  0x000 },
	{ 0x0F0,  0x000 },
	{ 0x1CC, -0x0D0 },
	{ 0x188, -0x0DC }
};

const uint16_t Cdic::s_crc_ccitt_table[256] =
{
	0x0000, 0x1021, 0x2042, 0x3063, 0x4084, 0x50a5, 0x60c6, 0x70e7,
	0x8108, 0x9129, 0xa14a, 0xb16b, 0xc18c, 0xd1ad, 0xe1ce, 0xf1ef,
	0x1231, 0x0210, 0x3273, 0x2252, 0x52b5, 0x4294, 0x72f7, 0x62d6,
	0x9339, 0x8318, 0xb37b, 0xa35a, 0xd3bd, 0xc39c, 0xf3ff, 0xe3de,
	0x2462, 0x3443, 0x0420, 0x1401, 0x64e6, 0x74c7, 0x44a4, 0x5485,
	0xa56a, 0xb54b, 0x8528, 0x9509, 0xe5ee, 0xf5cf, 0xc5ac, 0xd58d,
	0x3653, 0x2672, 0x1611, 0x0630, 0x76d7, 0x66f6, 0x5695, 0x46b4,
	0xb75b, 0xa77a, 0x9719, 0x8738, 0xf7df, 0xe7fe, 0xd79d, 0xc7bc,
	0x48c4, 0x58e5, 0x6886, 0x78a7, 0x0840, 0x1861, 0x2802, 0x3823,
	0xc9cc, 0xd9ed, 0xe98e, 0xf9af, 0x8948, 0x9969, 0xa90a, 0xb92b,
	0x5af5, 0x4ad4, 0x7ab7, 0x6a96, 0x1a71, 0x0a50, 0x3a33, 0x2a12,
	0xdbfd, 0xcbdc, 0xfbbf, 0xeb9e, 0x9b79, 0x8b58, 0xbb3b, 0xab1a,
	0x6ca6, 0x7c87, 0x4ce4, 0x5cc5, 0x2c22, 0x3c03, 0x0c60, 0x1c41,
	0xedae, 0xfd8f, 0xcdec, 0xddcd, 0xad2a, 0xbd0b, 0x8d68, 0x9d49,
	0x7e97, 0x6eb6, 0x5ed5, 0x4ef4, 0x3e13, 0x2e32, 0x1e51, 0x0e70,
	0xff9f, 0xefbe, 0xdfdd, 0xcffc, 0xbf1b, 0xaf3a, 0x9f59, 0x8f78,
	0x9188, 0x81a9, 0xb1ca, 0xa1eb, 0xd10c, 0xc12d, 0xf14e, 0xe16f,
	0x1080, 0x00a1, 0x30c2, 0x20e3, 0x5004, 0x4025, 0x7046, 0x6067,
	0x83b9, 0x9398, 0xa3fb, 0xb3da, 0xc33d, 0xd31c, 0xe37f, 0xf35e,
	0x02b1, 0x1290, 0x22f3, 0x32d2, 0x4235, 0x5214, 0x6277, 0x7256,
	0xb5ea, 0xa5cb, 0x95a8, 0x8589, 0xf56e, 0xe54f, 0xd52c, 0xc50d,
	0x34e2, 0x24c3, 0x14a0, 0x0481, 0x7466, 0x6447, 0x5424, 0x4405,
	0xa7db, 0xb7fa, 0x8799, 0x97b8, 0xe75f, 0xf77e, 0xc71d, 0xd73c,
	0x26d3, 0x36f2, 0x0691, 0x16b0, 0x6657, 0x7676, 0x4615, 0x5634,
	0xd94c, 0xc96d, 0xf90e, 0xe92f, 0x99c8, 0x89e9, 0xb98a, 0xa9ab,
	0x5844, 0x4865, 0x7806, 0x6827, 0x18c0, 0x08e1, 0x3882, 0x28a3,
	0xcb7d, 0xdb5c, 0xeb3f, 0xfb1e, 0x8bf9, 0x9bd8, 0xabbb, 0xbb9a,
	0x4a75, 0x5a54, 0x6a37, 0x7a16, 0x0af1, 0x1ad0, 0x2ab3, 0x3a92,
	0xfd2e, 0xed0f, 0xdd6c, 0xcd4d, 0xbdaa, 0xad8b, 0x9de8, 0x8dc9,
	0x7c26, 0x6c07, 0x5c64, 0x4c45, 0x3ca2, 0x2c83, 0x1ce0, 0x0cc1,
	0xef1f, 0xff3e, 0xcf5d, 0xdf7c, 0xaf9b, 0xbfba, 0x8fd9, 0x9ff8,
	0x6e17, 0x7e36, 0x4e55, 0x5e74, 0x2e93, 0x3eb2, 0x0ed1, 0x1ef0
};

#define CRC_CCITT_ROUND(accum, data) (((accum << 8) | data) ^ s_crc_ccitt_table[accum >> 8])

//**************************************************************************
//  MEMBER FUNCTIONS
//**************************************************************************

void Cdic::decode_xa_unit(const uint8_t param, int16_t sample, int16_t &sample0, int16_t &sample1, int16_t &out_buffer)
{
	const int16_t *const filter = s_xa_filter_coef[(param >> 4) & 3]; // High bits are reserved.
	const uint8_t range = std::min<uint8_t>(param & 0xf, 12); // Should be at most 8. Some decoders set 13..15 to 9.

	int32_t sample32 = sample; // Work in 32-bit, clamp to avoid peaking audio.
	sample32 = (sample32 >> range) + ((int32_t(filter[0]) * sample0 + int32_t(filter[1]) * sample1 + 128) >> 8);

	sample = clip_int16(sample32);
	sample1 = std::exchange(sample0, sample);
	out_buffer = sample;
}

void Cdic::decode_8bit_xa_unit(int channel, uint8_t param, const uint8_t *data, int16_t *out_buffer)
{
	int16_t *const old_samples = &m_xa_last[channel << 1];
	for (int i = 0; i < 28; i++)
	{
		int16_t sample = int16_t(uint16_t(*data) << 8);
		decode_xa_unit(param, sample, old_samples[0], old_samples[1], out_buffer[i]);
		data += 4;
	}
}

void Cdic::decode_4bit_xa_unit(int channel, uint8_t param, const uint8_t *data, uint8_t shift, int16_t *out_buffer)
{
	int16_t *const old_samples = &m_xa_last[channel << 1];
	for (int i = 0; i < 28; i++)
	{
		int16_t sample = int16_t(uint16_t((*data >> shift) & 0xf) << 12);
		decode_xa_unit(param, sample, old_samples[0], old_samples[1], out_buffer[i]);
		data += 4;
	}
}

void Cdic::play_xa_group(const uint8_t coding, const uint8_t *data, const uint16_t idx)
{
	static const uint16_t HEADER_OFFSET_4BIT[8] = { 4, 5, 6, 7, 12, 13, 14, 15 };
	static const uint16_t HEADER_OFFSET_8BIT[4] = { 4, 5, 6, 7 };
	static const uint16_t DATA_OFFSET_4BIT[8] = { 16, 16, 17, 17, 18, 18, 19, 19 };
	static const uint16_t DATA_OFFSET_8BIT[4] = { 16, 17, 18, 19 };

	const uint8_t num_samples = coding & CODING_8BPS ? 4 : 8;

	for (uint8_t i = 0; i < num_samples; i++)
	{
		switch (coding & (CODING_BPS_MASK | CODING_CHAN_MASK))
		{
		case CODING_4BPS | CODING_MONO:
			decode_4bit_xa_unit(0, data[HEADER_OFFSET_4BIT[i]], data + DATA_OFFSET_4BIT[i], (i & 1) ? 4 : 0, &m_samples[0][idx + i * 28]);
			break;

		case CODING_4BPS | CODING_STEREO:
			decode_4bit_xa_unit(i & 1, data[HEADER_OFFSET_4BIT[i]], data + DATA_OFFSET_4BIT[i], (i & 1) ? 4 : 0, &m_samples[i & 1][idx + (i >> 1) * 28]);
			break;

		case CODING_8BPS | CODING_MONO:
			decode_8bit_xa_unit(0, data[HEADER_OFFSET_8BIT[i]], data + DATA_OFFSET_8BIT[i], &m_samples[0][idx + i * 28]);
			break;

		case CODING_8BPS | CODING_STEREO:
			decode_8bit_xa_unit(i & 1, data[HEADER_OFFSET_8BIT[i]], data + DATA_OFFSET_8BIT[i], &m_samples[i & 1][idx + (i >> 1) * 28]);
			break;
		}
	}
}

void Cdic::play_cdda_sector(const uint8_t *data)
{

	const uint16_t NUM_SAMPLES = SECTOR_SIZE / 4;
	for (uint16_t i = 0; i < NUM_SAMPLES; i++)
	{
		m_samples[0][i] = int16_t((data[(i * 4) + 1] << 8) | data[(i * 4) + 0]);
		m_samples[1][i] = int16_t((data[(i * 4) + 3] << 8) | data[(i * 4) + 2]);
	}

	play(m_samples[0], m_samples[1], NUM_SAMPLES, 44100.0);
}

void Cdic::play_audio_sector(const uint8_t coding, const uint8_t *data)
{
	// (16 bit and 44.1 kHz aren't used for this by any disc, and MAME doesn't know them either)
	if ((coding & CODING_CHAN_MASK) > CODING_STEREO || (coding & CODING_BPS_MASK) >= CODING_16BPS || (coding & CODING_RATE_MASK) > CODING_18KHZ)
		return;

	const int channels = coding & CODING_STEREO ? 2 : 1;
	// 18.9 kHz is doubled, so that a change of the rate leaves no gap
	const bool half_rate = (coding & CODING_RATE_MASK) == CODING_18KHZ;
	const uint16_t bps = ((coding & CODING_BPS_MASK) == CODING_8BPS);
	const uint16_t chan = ((coding & CODING_CHAN_MASK) == CODING_STEREO);
	const uint16_t num_samples = 8 >> (bps + chan);

	{
		uint16_t offset = 0;
		for (uint16_t i = 0; i < SECTOR_AUDIO_SIZE; i += 128, data += 128)
		{
			play_xa_group(coding, data, offset);
			offset += 28 * num_samples;
		}

		if (coding & CODING_EMPHASIS)
		{
			// 50/15 us de-emphasis, y = g * (x - z * x') + p * y'
			static const float s_deemph[2][3] =
			{
				{ 0.475001f,  0.135021f, 0.589135f }, // 37.8 kHz: g, z, p
				{ 0.614375f, -0.062739f, 0.347080f }  // 18.9 kHz
			};
			const float *const coef = s_deemph[(coding & CODING_RATE_MASK) == CODING_18KHZ];
			for (int ch = 0; ch < channels; ch++)
			{
				int16_t *const samples = &m_samples[ch][0];
				for (uint16_t i = 0; i < 18 * 28 * num_samples; i++)
				{
					const float x = samples[i];
					const float y = coef[0] * (x - coef[1] * m_deemph_x1[ch]) + coef[2] * m_deemph_y1[ch];
					m_deemph_x1[ch] = x;
					m_deemph_y1[ch] = y;
					samples[i] = int16_t(std::clamp(y, -32768.0f, 32767.0f));
				}
			}
		}

		static int16_t out[2][18 * 28 * 8 * 2];
		int n = 0;
		int16_t sampleL = 0, sampleR = 0, outL = 0, outR = 0;
		const float scaleLL = m_atten[0] / 255.0f;
		const float scaleLR = m_atten[1] / 255.0f;
		const float scaleRR = m_atten[2] / 255.0f;
		const float scaleRL = m_atten[3] / 255.0f;
		for (uint16_t i = 0; i < 18 * 28 * num_samples; i++)
		{
			sampleL = m_samples[0][i];
			sampleR = m_samples[coding & CODING_STEREO][i];

			const int16_t prevL = outL, prevR = outR;
			outL = int16_t(std::clamp(sampleL * scaleLL + sampleR * scaleRL, -32768.0f, 32767.0f));
			outR = int16_t(std::clamp(sampleL * scaleLR + sampleR * scaleRR, -32768.0f, 32767.0f));
			if (half_rate)
			{
				out[0][n] = i ? int16_t((prevL + outL) >> 1) : outL;
				out[1][n++] = i ? int16_t((prevR + outR) >> 1) : outR;
			}
			out[0][n] = outL;
			out[1][n++] = outR;
		}
		play(out[0], out[1], n, 45158400.0 * 3 / 7 / 512);
	}
}

void Cdic::audio_tick()
{
	if (m_audio_sector_counter > 0)
	{
		m_audio_sector_counter--;
		if (m_audio_sector_counter > 0)
		{
			return;
		}
	}

	if (m_decoding_audio_map)
	{
		process_audio_map();
	}
}

void Cdic::process_audio_map()
{
	if (m_decode_addr == 0xffff)
	{
		m_audio_sector_counter = 0;
		m_audio_format_sectors = 0;
		m_decoding_audio_map = false;
		return;
	}

	uint8_t *ram = &m_ram[m_decode_addr & 0x3ffe];
	m_decode_addr ^= 0x1a00;

	const bool was_decoding = (m_audio_format_sectors != 0);

	const uint8_t coding = ram[(SECTOR_CODING2 - SECTOR_HEADER) ^ 1];
	if (coding != 0xff)
	{
		m_decoding_audio_map = true;
		m_audio_format_sectors = get_sector_count_for_coding(coding);
		m_audio_sector_counter = m_audio_format_sectors;

		ram += SECTOR_DATA - SECTOR_HEADER;
		uint8_t swapped_data[(SECTOR_SIZE - (SECTOR_DATA - SECTOR_HEADER))];
		for (uint16_t i = 0; i < (SECTOR_SIZE - (SECTOR_DATA - SECTOR_HEADER)); i++)
		{
			swapped_data[i ^ 1] = ram[i];
		}
		play_audio_sector(coding, swapped_data);
	}
	else
	{
		m_decode_addr = 0xffff;
		m_audio_sector_counter = 0;
		m_z_buffer |= 0x0001;
	}

	if (was_decoding)
	{
		m_audio_buffer |= 0x8000;
		update_interrupt_state();
	}
}

void Cdic::update_interrupt_state()
{
	const bool interrupt_active = (bool)bitOf(m_x_buffer | m_audio_buffer, 15);
	if (!interrupt_active)
 {}
	irq(interrupt_active ? 1 : 0);
}

void Cdic::descramble_sector(uint8_t *buffer)
{
	// the scrambler of ECMA-130, annex B: x^15 + x + 1, starting at 1
	uint16_t reg = 1;
	for (uint32_t i = 12; i < SECTOR_SIZE; i++)
	{
		uint8_t v = 0;
		for (int b = 0; b < 8; b++)
		{
			v |= uint8_t((reg & 1) << b);
			reg = uint16_t((reg >> 1) | (((reg ^ (reg >> 1)) & 1) << 14));
		}
		buffer[i] ^= v;
	}
}

bool Cdic::is_valid_sector(const uint8_t *buffer)
{
	const uint32_t real_lba = m_curr_lba + 150;
	const uint8_t mins = real_lba / (60 * 75);
	const uint8_t secs = (real_lba / 75) % 60;
	const uint8_t frac = real_lba % 75;
	const uint8_t mins_bcd = ((mins / 10) << 4) | (mins % 10);
	const uint8_t secs_bcd = ((secs / 10) << 4) | (secs % 10);
	const uint8_t frac_bcd = ((frac / 10) << 4) | (frac % 10);

	// Verify MSF
	if (mins_bcd != buffer[SECTOR_MINUTES] || secs_bcd != buffer[SECTOR_SECONDS] || frac_bcd != buffer[SECTOR_FRACS])
	{
		return false;
	}

	// Verify mode
	if (buffer[SECTOR_MODE] != 1 && buffer[SECTOR_MODE] != 2)
	{
		return false;
	}

	// Verify duplicate info
	if (buffer[SECTOR_FILE1] != buffer[SECTOR_FILE2])
	{
		return false;
	}
	if (buffer[SECTOR_CHAN1] != buffer[SECTOR_CHAN2])
	{
		return false;
	}
	if (buffer[SECTOR_SUBMODE1] != buffer[SECTOR_SUBMODE2])
	{
		return false;
	}
	if (buffer[SECTOR_CODING1] != buffer[SECTOR_CODING2])
	{
		return false;
	}

	return true;
}

bool Cdic::is_mode2_sector_selected(const uint8_t *buffer)
{
	if ((buffer[SECTOR_FILE2] << 8) != m_file)
	{
		return false;
	}

	if (buffer[SECTOR_SUBMODE2] & SUBMODE_EOF)
	{
		m_disc_command = 0;
	}

	// End-of-File, End-of-Record, or Trigger sectors skip selection beyond initial file selection.
	if (buffer[SECTOR_SUBMODE2] & (SUBMODE_EOF | SUBMODE_TRIG | SUBMODE_EOR))
	{
		return true;
	}

	// Sectors with no applicable data are skipped.
	if (!(buffer[SECTOR_SUBMODE2] & (SUBMODE_DATA | SUBMODE_AUDIO | SUBMODE_VIDEO)))
	{
		return false;
	}

	// Select based on the specified channel mask.
	const bool channel_selected = (bool)bitOf(m_channel, buffer[SECTOR_CHAN2]);

	return channel_selected;
}

bool Cdic::is_mode2_audio_selected(const uint8_t *buffer)
{
	// Non-Mode-2, Non-Audio sectors are never selected for audio playback.
	if (!(buffer[SECTOR_SUBMODE2] & SUBMODE_FORM) || !(buffer[SECTOR_SUBMODE2] & SUBMODE_AUDIO))
	{
		return false;
	}

	// Select based on the specified audio channel mask.
	const bool channel_selected = (bool)bitOf(m_audio_channel, buffer[SECTOR_CHAN2]);

	return channel_selected;
}

void Cdic::sector_tick()
{
	if (m_disc_command == 0)
	{
		return;
	}

	if (m_disc_spinup_counter != 0)
	{
		m_disc_spinup_counter--;
		return;
	}

	process_disc_sector();

	if (m_disc_command == 0)
	{
		cancel_disc_read();
		return;
	}

	m_curr_lba++;
}

uint8_t Cdic::get_sector_count_for_coding(uint8_t coding)
{
	uint8_t base_count = 2;

	switch (coding & CODING_BPS_MASK)
	{
	case CODING_4BPS:
		// Twice as many 4bpp audio frames fit as usual
		base_count *= 2;
		break;
	case CODING_8BPS:
	case CODING_16BPS:
		// No multiplier vs. base
		break;
	case CODING_BPS_MPEG:
		// Unsupported; clear to zero for now
		base_count = 0;
		break;
	}

	switch (coding & CODING_RATE_MASK)
	{
	case CODING_18KHZ:
		// Twice as many half-rate audio frames fit as usual
		base_count *= 2;
		break;
	case CODING_37KHZ:
	case CODING_44KHZ:
		// No multiplier vs. base
		break;
	case CODING_RATE_RESV:
		// Unsupported reserved mode; clear to zero for now
		base_count = 0;
		break;
	}

	switch (coding & CODING_CHAN_MASK)
	{
	case CODING_MONO:
		// Twice as many mono audio frames fit vs. stereo
		base_count *= 2;
		break;
	case CODING_STEREO:
		// No multiplier vs. base
		break;
	case CODING_CHAN_RESV:
	case CODING_CHAN_MPEG:
		// MPEG mode and reserved modes are unsupported; clear to zero for now
		base_count = 0;
		break;
	}

	return base_count;
}

void Cdic::process_disc_sector()
{
	const uint32_t real_lba = m_curr_lba + 150;
	const uint8_t mins = real_lba / (60 * 75);
	const uint8_t secs = (real_lba / 75) % 60;
	const uint8_t frac = real_lba % 75;
	const uint8_t mins_bcd = ((mins / 10) << 4) | (mins % 10);
	const uint8_t secs_bcd = ((secs / 10) << 4) | (secs % 10);
	const uint8_t frac_bcd = ((frac / 10) << 4) | (frac % 10);

	uint8_t buffer[2560] = { 0 };
	disc->read(m_curr_lba, buffer);

	// Detect a byteswapped loose-bin image from a data sector's sync pattern
	static const uint8_t s_byteswapped_sync[12] = { 0xff, 0x00, 0xff, 0xff, 0xff, 0xff, 0xff, 0xff, 0xff, 0xff, 0x00, 0xff };
	if (m_disc_mode != DISC_CDDA && !memcmp(buffer, s_byteswapped_sync, sizeof(s_byteswapped_sync)))
	{
		m_cd_byteswap = true;
	}

	if (m_cd_byteswap)
	{
		for (uint16_t i = 0; i < 2560; i += 2)
		{
			std::swap(buffer[i], buffer[i + 1]);
		}
	}

	if (!is_valid_sector(buffer))
	{
		uint8_t descramble_buffer[2560];
		memcpy(descramble_buffer, buffer, sizeof(descramble_buffer));
		descramble_sector(descramble_buffer);

		if (!is_valid_sector(descramble_buffer))
		{
		}
		else
		{
			memcpy(buffer, descramble_buffer, sizeof(descramble_buffer));
		}
	}

	if (buffer[SECTOR_MODE] == 2 && m_disc_mode == DISC_MODE2)
	{
		// First, filter whether we want to process this sector at all.
		if (!is_mode2_sector_selected(buffer))
		{
			return;
		}

		// Next, determine if we want to process this sector as an audio sector.
		if (is_mode2_audio_selected(buffer))
		{
			m_audio_sector_counter = get_sector_count_for_coding(buffer[SECTOR_CODING2]);
			m_decoding_audio_map = false;
			m_decode_addr = 0xffff;

			play_audio_sector(buffer[SECTOR_CODING2], buffer + SECTOR_DATA);
		}
	}
	else if (m_disc_mode == DISC_CDDA)
	{
		m_audio_sector_counter = 2;
		m_decoding_audio_map = false;
		m_decode_addr = 0xffff;

		play_cdda_sector(buffer);            // (the disc gives its sound low byte first)
	}

	// Calculate subcode data
	uint8_t subcode_buffer[96];
	memset(subcode_buffer, 0, sizeof(subcode_buffer));

	const auto &tracks = disc->tracks;
	const uint32_t track_count = uint32_t(tracks.size());
	if (m_disc_mode == DISC_TOC)
	{
		uint8_t *toc_buffer = buffer;
		uint32_t entry_count = 0;

		// Determine total frame count for data, and total audio track count
		uint32_t frames = 150;
		int audio_tracks = 0;
		int other_tracks = 0;
		uint32_t audio_starts[100];
		for (uint32_t i = 0; i < track_count; i++)
		{
			frames += tracks[i].frames;

			if (!tracks[i].audio)
			{
				other_tracks++;
			}
			else
			{
				audio_starts[audio_tracks++] = tracks[i].start + 150;
			}
		}

		// Determine last-frame MSF
		const uint8_t total_mins = frames / (60 * 75);
		const uint8_t total_secs = (frames / 75) % 60;
		const uint8_t total_frac = frames % 75;

		// Specify any audio tracks first
		for (int i = 0; i < audio_tracks; i++)
		{
			const uint8_t audio_mins = audio_starts[i] / (60 * 75);
			const uint8_t audio_secs = (audio_starts[i] / 75) % 60;
			const uint8_t audio_frac = audio_starts[i] % 75;
			const uint8_t audio_mins_bcd = ((audio_mins / 10) << 4) | (audio_mins % 10);
			const uint8_t audio_secs_bcd = ((audio_secs / 10) << 4) | (audio_secs % 10);
			const uint8_t audio_frac_bcd = ((audio_frac / 10) << 4) | (audio_frac % 10);

			const uint8_t track_bcd = (((i + 1) / 10) << 4) | ((i + 1) % 10);

			for (int j = 0; j < 3; j++)
			{
				*toc_buffer++ = 0x01;       // Track type (CD-DA)
				*toc_buffer++ = track_bcd;  // Track number
				*toc_buffer++ = audio_mins_bcd;
				*toc_buffer++ = audio_secs_bcd;
				*toc_buffer++ = audio_frac_bcd;
				entry_count++;
			}
		}

		// Packet A0 (lead-in)
		for (int i = 0; i < 3; i++)
		{
			*toc_buffer++ = (other_tracks > 0) ? 0x41 : 0x01;
			*toc_buffer++ = 0xa0;
			*toc_buffer++ = 0x01;
			*toc_buffer++ = (other_tracks > 0) ? 0x10 : 0x00;
			*toc_buffer++ = 0x00;
			entry_count++;
		}

		// Packet A1
		for (int i = 0; i < 3; i++)
		{
			*toc_buffer++ = (audio_tracks > 0) ? 0x01 : 0x41;
			*toc_buffer++ = 0xa1;
			if (audio_tracks > 0)
			{
				uint8_t last_audio_track = audio_tracks;
				*toc_buffer++ = ((last_audio_track / 10) << 4) | (last_audio_track % 10);
			}
			else
			{
				*toc_buffer++ = 0x00;
			}
			*toc_buffer++ = 0x00;
			*toc_buffer++ = 0x00;
			entry_count++;
		}

		// Packet A2 (lead-out)
		for (int i = 0; i < 3; i++)
		{
			*toc_buffer++ = (audio_tracks > 0) ? 0x01 : 0x41;
			*toc_buffer++ = 0xa2;
			*toc_buffer++ = ((total_mins / 10) << 4) | (total_mins % 10);
			*toc_buffer++ = ((total_secs / 10) << 4) | (total_secs % 10);
			*toc_buffer++ = ((total_frac / 10) << 4) | (total_frac % 10);
			entry_count++;
		}

		uint8_t *toc_data = &buffer[(m_curr_lba % entry_count) * 5];

		subcode_buffer[SUBCODE_Q_CONTROL] = toc_data[0];
		subcode_buffer[SUBCODE_Q_TRACK] = 0x00;
		subcode_buffer[SUBCODE_Q_INDEX] = toc_data[1];
		subcode_buffer[SUBCODE_Q_MODE1_MINS] = 0xa0;
		subcode_buffer[SUBCODE_Q_MODE1_SECS] = secs_bcd;
		subcode_buffer[SUBCODE_Q_MODE1_FRAC] = frac_bcd;
		subcode_buffer[SUBCODE_Q_MODE1_ZERO] = 0x00;
		subcode_buffer[SUBCODE_Q_MODE1_AMINS] = toc_data[2];
		subcode_buffer[SUBCODE_Q_MODE1_ASECS] = toc_data[3];
		subcode_buffer[SUBCODE_Q_MODE1_AFRAC] = toc_data[4];
	}
	else
	{
		uint8_t track = 1;
		for (uint32_t i = 0; i < track_count; i++)
		{
			if (m_curr_lba >= tracks[i].start)
				track = i + 1;
		}

		const uint32_t track_start = track_count ? tracks[track - 1].start : 0;
		const uint32_t rel_lba = (m_curr_lba >= track_start) ? (m_curr_lba - track_start) : 0;

		const uint8_t rel_mins = rel_lba / (60 * 75);
		const uint8_t rel_secs = (rel_lba / 75) % 60;
		const uint8_t rel_frac = rel_lba % 75;

		subcode_buffer[SUBCODE_Q_CONTROL] = (m_disc_mode == DISC_CDDA ? 0x01 : 0x41);
		subcode_buffer[SUBCODE_Q_TRACK] = ((track / 10) << 4) | (track % 10);
		subcode_buffer[SUBCODE_Q_INDEX] = 0x01;
		subcode_buffer[SUBCODE_Q_MODE1_MINS] = ((rel_mins / 10) << 4) | (rel_mins % 10);
		subcode_buffer[SUBCODE_Q_MODE1_SECS] = ((rel_secs / 10) << 4) | (rel_secs % 10);
		subcode_buffer[SUBCODE_Q_MODE1_FRAC] = ((rel_frac / 10) << 4) | (rel_frac % 10);
		subcode_buffer[SUBCODE_Q_MODE1_ZERO] = 0x00;
		subcode_buffer[SUBCODE_Q_MODE1_AMINS] = mins_bcd;
		subcode_buffer[SUBCODE_Q_MODE1_ASECS] = secs_bcd;
		subcode_buffer[SUBCODE_Q_MODE1_AFRAC] = frac_bcd;
	}

	subcode_buffer[SUBCODE_Q_CRC0] = 0xff;
	subcode_buffer[SUBCODE_Q_CRC1] = 0xff;

	uint16_t crc_accum = 0;
	for (int i = 0; i < 12; i++)
		crc_accum = CRC_CCITT_ROUND(crc_accum, subcode_buffer[SUBCODE_Q_CONTROL + i]);

	subcode_buffer[SUBCODE_Q_CRC0] = (uint8_t)(crc_accum >> 8);
	subcode_buffer[SUBCODE_Q_CRC1] = (uint8_t)crc_accum;

	process_sector_data(buffer, subcode_buffer);
}

void Cdic::process_sector_data(const uint8_t *buffer, const uint8_t *subcode_buffer)
{
	m_data_buffer ^= 0x0001;
	m_data_buffer &= ~0x0004;

	uint16_t *dev_buffer = (uint16_t *)&m_ram[(m_data_buffer & 0x0005) * 0xa00];

	for (int i = SECTOR_HEADER; i < SECTOR_FILE2; i += 2)
		*dev_buffer++ = ((uint16_t)buffer[i] << 8) | buffer[i + 1];

	if (m_command == 0x2a && is_mode2_audio_selected(buffer))
	{
		m_data_buffer |= 0x0004;
		dev_buffer += 0x1400;
	}

	for (int i = SECTOR_FILE2; i < SECTOR_SIZE; i += 2)
		*dev_buffer++ = ((uint16_t)buffer[i] << 8) | buffer[i + 1];

	for (int i = SUBCODE_Q_CONTROL; i <= SUBCODE_Q_CRC1; i++)
		*dev_buffer++ = subcode_buffer[i];

	m_x_buffer |= 0x8000;
	m_data_buffer |= 0x4000;
	update_interrupt_state();

	if (m_command == 0x23 || m_command == 0x24) // Reset? If so, stop.
		cancel_disc_read();
}

uint16_t Cdic::regs_r(uint32_t offset)
{
	uint32_t addr = offset + 0x3c00/2;

	switch (addr)
	{
		case 0x3c00/2: // Command register
			return m_command;

		case 0x3c02/2: // Time register (MSW)
 {}
			return m_time >> 16;

		case 0x3c04/2: // Time register (LSW)
 {}
			return m_time & 0x0000ffff;

		case 0x3c06/2: // File register
			return m_file;

		case 0x3c08/2: // Channel register (MSW)
 {}
			return m_channel >> 16;

		case 0x3c0a/2: // Channel register (LSW)
 {}
			return m_channel & 0x0000ffff;

		case 0x3c0c/2: // Audio Channel register
			return m_audio_channel;

		case 0x3ff4/2: // ABUF
		{
			uint16_t temp = m_audio_buffer;
			m_audio_buffer &= 0x7fff;
			update_interrupt_state();
			return temp;
		}

		case 0x3ff6/2: // XBUF
		{
			uint16_t temp = m_x_buffer;
			m_x_buffer &= 0x7fff;
			update_interrupt_state();
			return temp;
		}

		case 0x3ffa/2: // AUDCTL
		{
			// bit 11: audio map decoding (live); bit 0: decoder went idle since the last read
			const uint16_t data = (m_z_buffer & ~0x0800) | ((m_decoding_audio_map && m_decode_addr != 0xffff) ? 0x0800 : 0);
			m_z_buffer &= ~0x0001;
			return data;
		}

		case 0x3ffe/2:
			return m_data_buffer;

		default:
			return 0;
	}
}

void Cdic::regs_w(uint32_t offset, uint16_t data, uint16_t mem_mask)
{
	uint32_t addr = offset + 0x3c00/2;

	switch (addr)
	{
		case 0x3c00/2: // Command register
			m_command = uint16_t((m_command & ~mem_mask) | (data & mem_mask));
			break;

		case 0x3c02/2: // Time register (MSW)
			m_time &= ~(mem_mask << 16);
			m_time |= (data & mem_mask) << 16;
			break;

		case 0x3c04/2: // Time register (LSW)
			m_time &= ~mem_mask;
			m_time |= data & mem_mask;
			break;

		case 0x3c06/2: // File register
			m_file = uint16_t((m_file & ~mem_mask) | (data & mem_mask));
			break;

		case 0x3c08/2: // Channel register (MSW)
			m_channel &= ~(mem_mask << 16);
			m_channel |= (data & mem_mask) << 16;
			break;

		case 0x3c0a/2: // Channel register (LSW)
			m_channel &= ~mem_mask;
			m_channel |= data & mem_mask;
			break;

		case 0x3c0c/2: // Audio Channel register
			m_audio_channel = uint16_t((m_audio_channel & ~mem_mask) | (data & mem_mask));
			break;

		case 0x3ff4/2:
			m_audio_buffer = uint16_t((m_audio_buffer & ~mem_mask) | (data & mem_mask));
			break;

		case 0x3ff6/2:
			m_x_buffer = uint16_t((m_x_buffer & ~mem_mask) | (data & mem_mask));
			break;

		case 0x3ff8/2:
		{
			uint32_t addr = 0, count = 0;
			const bool to_memory = dma(addr, count);
			uint32_t device_index = (data & 0x3fff) >> 1;
			for (uint32_t i = 0; i < count; i++)
			{
				if (to_memory)
					writeMem(addr + i * 2, ram_r(device_index++));
				else
					ram_w(device_index++, readMem(addr + i * 2), 0xffff);
			}
			break;
		}

		case 0x3ffa/2:
		{
			m_z_buffer = uint16_t((m_z_buffer & ~mem_mask) | (data & mem_mask));
			if (!(m_z_buffer & 0x2000))
			{
				// bit 11 requests decoder status; bit 0 reads the answer
				if ((m_z_buffer & 0x0800) && m_audio_sector_counter == 0)
					m_z_buffer |= 0x0001;

				if (m_decoding_audio_map)
				{
					m_decoding_audio_map = false;
					m_audio_sector_counter = 0;
					m_audio_format_sectors = 0;
				}
			}
			else if (!m_decoding_audio_map || m_decode_addr == 0xffff)
			{
				if (m_decode_addr == 0xffff)
					m_decode_addr = m_z_buffer & 0x3a00;
				m_audio_format_sectors = 0;
				m_audio_sector_counter = 1;
				m_decoding_audio_map = true;
				std::fill_n(m_xa_last, 4, 0);
				std::fill_n(m_deemph_x1, 2, 0.0f);
				std::fill_n(m_deemph_y1, 2, 0.0f);
			}
			break;
		}

		case 0x3ffc/2:
			m_interrupt_vector = uint16_t((m_interrupt_vector & ~mem_mask) | (data & mem_mask));
			break;

		case 0x3ffe/2:
			m_data_buffer = uint16_t((m_data_buffer & ~mem_mask) | (data & mem_mask));
			if (m_data_buffer & 0x8000)
			{
				handle_cdic_command();
			}
			if (!(m_data_buffer & 0x4000))
			{
				m_disc_command = 0;
				m_disc_mode = 0;
				m_disc_spinup_counter = 0;
				m_curr_lba = 0;
				m_x_buffer &= 0x7fff; // Data-ready interrupt is only serviced while bit 14 is set
				update_interrupt_state();
			}
			break;

		default:
			break;
	}
}

void Cdic::atten_w(uint32_t state)
{
	m_atten[0] = (state & 0xff000000) >> 24;
	m_atten[1] = (state & 0x00ff0000) >> 16;
	m_atten[2] = (state & 0x0000ff00) >> 8;
	m_atten[3] = (state & 0x000000ff);
}

void Cdic::init_disc_read(uint8_t disc_mode)
{
	m_disc_command = m_command;
	m_disc_mode = disc_mode;
	m_curr_lba = lba_from_time();
	// TODO: Spinup time should be a variable based on distance on disc.
	m_disc_spinup_counter = 6; // Bugfix #14462: 6 or higher is required to prevent some softlocks.
}

void Cdic::cancel_disc_read()
{
	m_disc_command = 0;
	m_disc_mode = 0;
	m_curr_lba = 0;
	m_disc_spinup_counter = 0;
}

void Cdic::handle_cdic_command()
{
	switch (m_command)
	{
		case 0x23: // Reset Mode 1
			if (m_disc_command == 0)
				init_disc_read(DISC_MODE1);
			break;
		case 0x24: // Reset Mode 2
			if (m_disc_command == 0)
				init_disc_read(DISC_MODE1);
			break;
		case 0x2b: // Stop CDDA
			cancel_disc_read();
			break;
		case 0x2e: // Update
			break;
		case 0x27: // Fetch TOC
			init_disc_read(DISC_TOC);
			break;
		case 0x28: // Play CDDA
			init_disc_read(DISC_CDDA);
			break;
		case 0x29: // Read Mode 1
		case 0x2c: // Seek
			init_disc_read(DISC_MODE1);
			break;
		case 0x2a: // Read Mode 2
			init_disc_read(DISC_MODE2);
			break;
	}

	m_data_buffer &= ~0x8000;
}

uint32_t Cdic::lba_from_time()
{
	const uint8_t bcd_mins = (m_time >> 24) & 0xff;
	const uint8_t mins_upper_digit = bcd_mins >> 4;
	const uint8_t mins_lower_digit = bcd_mins & 0xf;
	const uint8_t raw_mins = (mins_upper_digit * 10) + mins_lower_digit;

	const uint8_t bcd_secs = (m_time >> 16) & 0xff;
	const uint8_t secs_upper_digit = bcd_secs >> 4;
	const uint8_t secs_lower_digit = bcd_secs & 0xf;
	const uint8_t raw_secs = (secs_upper_digit * 10) + secs_lower_digit;

	uint32_t lba = ((raw_mins * 60) + raw_secs) * 75;

	const uint8_t bcd_frac = (m_time >> 8) & 0xff;
	const bool even_second = bitOf(bcd_frac, 7);
	if (!even_second)
	{
		const uint8_t frac_upper_digit = bcd_frac >> 4;
		const uint8_t frac_lower_digit = bcd_frac & 0xf;
		const uint8_t raw_frac = (frac_upper_digit * 10) + frac_lower_digit;
		lba += raw_frac;
	}

	if (lba >= 150)
		lba -= 150;

	return lba;
}
