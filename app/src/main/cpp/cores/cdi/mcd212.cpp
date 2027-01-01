// PocketPlug - Motorola MCD212. See mcd212.h.
// SPDX-License-Identifier: BSD-3-Clause
// copyright-holders: Ryan Holtz, Vincent Halver (MAME)
#include "mcd212.h"

inline uint8_t Mcd212::get_weight_factor(const uint32_t matte_idx)
{
	return (uint8_t)((m_matte_control[matte_idx] & MC_WF) >> MC_WF_SHIFT);
}

inline uint8_t Mcd212::get_matte_op(const uint32_t matte_idx)
{
	return (m_matte_control[matte_idx] & MC_OP) >> MC_OP_SHIFT;
}

void Mcd212::update_matte_arrays()
{
	const int width = get_screen_width();
	const int num_mattes = bitOf(m_image_coding_method, ICM_NM_BIT) ? 2 : 1;

	bool latched_mf[2]{ false, false };
	uint8_t latched_wf[2] = { m_weight_factor[0][0], m_weight_factor[1][0] };
	uint32_t matte_idx[2] = { 0, 4 };

	for (int x = 0; x < width; x++)
	{
		for (int matte = 0; matte < num_mattes; matte++)
		{
			const uint32_t max_matte_id = ((num_mattes == 2) ? 4 : 8) + (matte ? 4 : 0);
			if (matte_idx[matte] >= max_matte_id)
			{
				continue;
			}
			const uint32_t matte_ctrl = m_matte_control[matte_idx[matte]];

			if (uint32_t(x) == (matte_ctrl & MC_X))
			{
				const uint32_t matte_op = get_matte_op(matte_idx[matte]);
				const int flag = (num_mattes == 2) ? matte : bitOf(m_matte_control[matte_idx[matte]], MC_MF_BIT);
				// See 5.10.2 Matte Commands. Changing the MF-bit inside a line is undefined. Greenbook says don't do it.
				// Console validation shows the 220 reads and uses this value anyway.
				switch (matte_op)
				{
				case 0: // Disregard all commands in higher registers. See 5.10.2
					matte_idx[matte] = 8;
					break;
				case 1: case 2: case 3: case 5: case 7: case 10: case 11: // Not used
					break;
				case 4: case 6: // Change weight of plane (A or B)
					latched_wf[bitOf(matte_op, 1)] = get_weight_factor(matte_idx[matte]);
					break;
				case 8: case 9: // (Reset or Set) matte flag
					latched_mf[flag] = bitOf(matte_op, 0);
					break;
				case 12: case 13: case 14: case 15: // Change weight of plane (A or B) and (Reset or Set) matte flag
					latched_wf[bitOf(matte_op, 1)] = get_weight_factor(matte_idx[matte]);
					latched_mf[flag] = bitOf(matte_op, 0);
					break;
				}
				matte_idx[matte]++;
			}
		}
		m_weight_factor[0][x] = latched_wf[0];
		m_weight_factor[1][x] = latched_wf[1];
		m_matte_flag[0][x] = latched_mf[0];
		m_matte_flag[1][x] = latched_mf[1];
	}
}

template <int Path>
void Mcd212::set_register(uint8_t reg, uint32_t value)
{
	if (reg >= 0x80 && reg < 0xc0) // CLUT 0 - 63
	{
		const uint8_t clut_index = m_clut_bank[Path] * 0x40 + (reg - 0x80);
		m_clut[clut_index] = value & 0x00fcfcfc;
		return;
	}


	switch (reg)
	{
		case 0xc0: // Image Coding Method
			if (Path == 0)
			{
				m_image_coding_method = value;
			}
			break;
		case 0xc1: // Transparency Control
			if (Path == 0)
			{
				m_transparency_control = value;
			}
			break;
		case 0xc2: // Plane Order
			if (Path == 0)
			{
				m_plane_order = value & 0x00000007;
			}
			break;
		case 0xc3: // CLUT Bank Register
			m_clut_bank[Path] = Path ? (2 | (value & 0x00000001)) : (value & 0x00000003);
			break;
		case 0xc4: // Transparent Color A
			if (Path == 0)
			{
				m_transparent_color[0] = value & 0x00fcfcfc;
			}
			break;
		case 0xc6: // Transparent Color B
			if (Path == 1)
			{
				m_transparent_color[1] = value & 0x00fcfcfc;
			}
			break;
		case 0xc7: // Mask Color A
			if (Path == 0)
			{
				m_mask_color[0] = value & 0x00fcfcfc;
			}
			break;
		case 0xc9: // Mask Color B
			if (Path == 1)
			{
				m_mask_color[1] = value & 0x00fcfcfc;
			}
			break;
		case 0xca: // Delta YUV Absolute Start Value A
			if (Path == 0)
			{
				m_dyuv_abs_start[0] = value;
			}
			break;
		case 0xcb: // Delta YUV Absolute Start Value B
			if (Path == 1)
			{
				m_dyuv_abs_start[1] = value;
			}
			break;
		case 0xcd: // Cursor Position
			if (Path == 0)
			{
				m_cursor_position = value;
			}
			break;
		case 0xce: // Cursor Control
			if (Path == 0)
			{
				m_cursor_control = value;
			}
			break;
		case 0xcf: // Cursor Pattern
			if (Path == 0)
			{
				m_cursor_pattern[(value >> 16) & 0x000f] = value & 0x0000ffff;
			}
			break;
		case 0xd0: case 0xd1: case 0xd2: case 0xd3: case 0xd4: case 0xd5: case 0xd6: case 0xd7:// matte Control 0-7
			m_matte_control[reg & 7] = value;
			update_matte_arrays();
			break;
		case 0xd8: // Backdrop Color
			if (Path == 0)
			{
				m_backdrop_color = value;
			}
			break;
		case 0xd9: // Mosaic Pixel Hold Factor A
			if (Path == 0)
			{
				m_mosaic_hold[0] = value;
			}
			break;
		case 0xda: // Mosaic Pixel Hold Factor B
			if (Path == 1)
			{
				m_mosaic_hold[1] = value;
			}
			break;
		case 0xdb: // Weight Factor A
			if (Path == 0)
			{
				m_weight_factor[0][0] = value & 0x3f;
				update_matte_arrays();
			}
			break;
		case 0xdc: // Weight Factor B
			if (Path == 1)
			{
				m_weight_factor[1][0] = value & 0x3f;
				update_matte_arrays();
			}
			break;
	}
}

template <int Path>
inline uint32_t Mcd212::get_vsr()
{
	return ((m_dcr[Path] & 0x3f) << 16) | m_vsr[Path];
}

template <int Path>
inline void Mcd212::set_vsr(uint32_t value)
{
	m_vsr[Path] = value & 0x0000ffff;
	m_dcr[Path] &= 0xffc0;
	m_dcr[Path] |= (value >> 16) & 0x003f;
}

template <int Path>
inline void Mcd212::set_dcp(uint32_t value)
{
	m_dcp[Path] = value & 0x0000ffff;
	m_ddr[Path] &= 0xffc0;
	m_ddr[Path] |= (value >> 16) & 0x003f;
}

template <int Path>
inline uint32_t Mcd212::get_dcp()
{
	return ((m_ddr[Path] & 0x3f) << 16) | m_dcp[Path];
}

template <int Path>
inline void Mcd212::set_display_parameters(uint8_t value)
{
	m_ddr[Path] &= 0xf0ff;
	m_ddr[Path] |= (value & 0x0f) << 8;
	m_dcr[Path] &= 0xf7ff;
	m_dcr[Path] |= (value & 0x10) << 7;
}

int Mcd212::get_screen_width()
{
	int width = 768;
	if (!bitOf(m_dcr[0], DCR_CF_BIT) || bitOf(m_csrw[0], CSR1W_ST_BIT))
		width = 720;
	return width;
}

int Mcd212::get_border_width()
{
	int width = 0;
	if (!bitOf(m_dcr[0], DCR_CF_BIT) || bitOf(m_csrw[0], CSR1W_ST_BIT))
		width = 24;
	return width;
}

int Mcd212::get_border_height()
{
	int height = 0;
	if (!bitOf(m_dcr[0], DCR_FD_BIT) && bitOf(m_csrw[0], CSR1W_ST_BIT))
		height = 20;
	return height;
}

void Mcd212::process_ica()
{
	const int max_to_process = m_ica_height * 120;
	// LCT depends on the current frame parity
	uint32_t addr[2];
	addr[0] = addr[1] = !bitOf(m_csrr[0], CSR1R_PA_BIT) ? 0x200 : 0x202;
	bool active[2] = { ica_enabled(0), ica_enabled(1) };

	for (int i = 0; i < max_to_process && (active[0] | active[1]); i++)
	{
		if (active[1])
			active[1] = process_ica_command<1>(addr[1]);
		if (active[0])
			active[0] = process_ica_command<0>(addr[0]);
	}
}

template <int Path>
bool Mcd212::process_ica_command(uint32_t &addr)
{
	uint16_t *ica = plane[Path];

	uint32_t cmd = ica[addr++ & 0x3ffff] << 16;
	cmd |= ica[addr++ & 0x3ffff];

	const uint8_t op = cmd >> 24;
	if ((op >> 4) < 7)
 {}
	// Return false to issue a STOP.
	switch (op >> 4)
	{
		case 0x0: // STOP
			return false;
		case 0x1:// NOP
			return true;
		case 0x2: // RELOAD DCP
			set_dcp<Path>(cmd & 0x003ffffc);
			return true;
		case 0x3: // RELOAD DCP and STOP
			set_dcp<Path>(cmd & 0x003ffffc);
			return false;
		case 0x4: // RELOAD VSR (ICA)
			addr = (cmd & 0x0007ffff) / 2;
			return true;
		case 0x5: // RELOAD VSR and STOP
			set_vsr<Path>(cmd & 0x003fffff);
			return false;
		case 0x6: // INTERRUPT
			m_csrr[1] |= 1 << (2 - Path);
			if (m_csrr[1] & (CSR2R_IT1 | CSR2R_IT2))
				irq(1);
			return true;
		case 0x7:
			if (op & 0x8) // RELOAD DISPLAY PARAMETERS
			{
				set_display_parameters<Path>(cmd & 0x1f);
				return true;
			}
			[[fallthrough]];
		default:
			set_register<Path>(op, cmd & 0x00ffffff);
			return true;
	}
}

template <int Path>
void Mcd212::process_dca()
{
	uint16_t *dca = plane[Path];
	uint32_t addr = (m_dca[Path] & 0x0007ffff) / 2;
	uint32_t cmd = 0;
	uint32_t count = 0;
	uint32_t max = 64;
	bool addr_changed = false;
	bool processing = true;


	while (processing && count < max)
	{
		cmd = dca[addr++ & 0x3ffff] << 16;
		cmd |= dca[addr++ & 0x3ffff];
		count += 4;
		switch ((cmd & 0xff000000) >> 24)
		{
			case 0x00: case 0x01: case 0x02: case 0x03: case 0x04: case 0x05: case 0x06: case 0x07: // STOP
			case 0x08: case 0x09: case 0x0a: case 0x0b: case 0x0c: case 0x0d: case 0x0e: case 0x0f:
				processing = false;
				break;
			case 0x10: case 0x11: case 0x12: case 0x13: case 0x14: case 0x15: case 0x16: case 0x17: // NOP
			case 0x18: case 0x19: case 0x1a: case 0x1b: case 0x1c: case 0x1d: case 0x1e: case 0x1f:
				break;
			case 0x20: case 0x21: case 0x22: case 0x23: case 0x24: case 0x25: case 0x26: case 0x27: // RELOAD DCP
			case 0x28: case 0x29: case 0x2a: case 0x2b: case 0x2c: case 0x2d: case 0x2e: case 0x2f:
				break;
			case 0x30: case 0x31: case 0x32: case 0x33: case 0x34: case 0x35: case 0x36: case 0x37: // RELOAD DCP and STOP
			case 0x38: case 0x39: case 0x3a: case 0x3b: case 0x3c: case 0x3d: case 0x3e: case 0x3f:
				set_dcp<Path>(cmd & 0x003ffffc);
				m_dca[Path] = cmd & 0x0007fffc;
				return;
			case 0x40: case 0x41: case 0x42: case 0x43: case 0x44: case 0x45: case 0x46: case 0x47: // RELOAD VSR
			case 0x48: case 0x49: case 0x4a: case 0x4b: case 0x4c: case 0x4d: case 0x4e: case 0x4f:
				set_vsr<Path>(cmd & 0x003fffff);
				break;
			case 0x50: case 0x51: case 0x52: case 0x53: case 0x54: case 0x55: case 0x56: case 0x57: // RELOAD VSR and STOP
			case 0x58: case 0x59: case 0x5a: case 0x5b: case 0x5c: case 0x5d: case 0x5e: case 0x5f:
				set_vsr<Path>(cmd & 0x003fffff);
				processing = false;
				break;
			case 0x60: case 0x61: case 0x62: case 0x63: case 0x64: case 0x65: case 0x66: case 0x67: // INTERRUPT
			case 0x68: case 0x69: case 0x6a: case 0x6b: case 0x6c: case 0x6d: case 0x6e: case 0x6f:
				m_csrr[1] |= 1 << (2 - Path);
				if (m_csrr[1] & (CSR2R_IT1 | CSR2R_IT2))
					irq(1);
				break;
			case 0x78: case 0x79: case 0x7a: case 0x7b: case 0x7c: case 0x7d: case 0x7e: case 0x7f: // RELOAD DISPLAY PARAMETERS
				set_display_parameters<Path>(cmd & 0x1f);
				break;
			default:
				set_register<Path>(cmd >> 24, cmd & 0x00ffffff);
				break;
		}
	}

	if (!addr_changed)
	{
		addr += (max - count) >> 1;
	}

	m_dca[Path] = addr * 2;
}

template <int Path>
static inline uint8_t BYTE_TO_CLUT(int icm, uint8_t byte, bool clut_select)
{
	switch (icm)
	{
	case 1:
		return byte;
	case 3:
		return (Path ? 0x80 : 0) | (byte & 0x7f);
	case 4:
		if (Path == 0)
		{
			return (clut_select ? 0x80 : 0) | (byte & 0x7f);
		}
		break;
	case 11:
		return (Path ? 0x80 : 0) | (byte & 0x0f);
	default:
		break;
	}
	return 0;
}

template <int Path>
inline uint8_t Mcd212::get_transparency_control()
{
	return (m_transparency_control >> (Path ? 8 : 0)) & 0x0f;
}

template <int Path>
inline uint8_t Mcd212::get_icm()
{
	const uint32_t mask = Path ? ICM_MODE2 : ICM_MODE1;
	const uint32_t shift = Path ? ICM_MODE2_SHIFT : ICM_MODE1_SHIFT;
	return (m_image_coding_method & mask) >> shift;
}

template <int Path>
inline bool Mcd212::get_mosaic_enable()
{
	return (m_ddr[Path] & DDR_FT) == DDR_FT_MOSAIC;
}

template <int Path>
inline uint8_t Mcd212::get_mosaic_factor()
{
	return 1 << (((m_ddr[Path] & DDR_MT) >> DDR_MT_SHIFT) + 1);
}

inline uint32_t Mcd212::dyuv_to_rgb(uint8_t y, uint8_t u, uint8_t v) const
{
	const int y0 = y + 0x100;
	return m_dyuv_rgb_lut[0][y0 + m_dyuv_v_to_r[v]] | m_dyuv_rgb_lut[1][y0 + ((m_dyuv_u_to_g[u] + m_dyuv_v_to_g[v]) >> 8)] | m_dyuv_rgb_lut[2][y0 + m_dyuv_u_to_b[u]];
}

template <int Path>
void Mcd212::process_vsr(uint32_t *pixels, bool *transparent)
{
	const uint8_t *data = reinterpret_cast<uint8_t *>(plane[Path]);
	const uint8_t *data2 = reinterpret_cast<uint8_t*>(!plane[Path]);
	const uint8_t icm = get_icm<Path>();
	const uint8_t tp_ctrl = get_transparency_control<Path>();
	const int width = get_screen_width();

	uint32_t vsr = get_vsr<Path>();
	uint32_t vsr2 = get_vsr<!Path>();

	const uint32_t decodingMode = m_ddr[Path] & DDR_FT;

	const uint8_t mosaic_enable = get_mosaic_enable<Path>();
	const uint8_t mosaic_factor = get_mosaic_factor<Path>();

	const uint32_t dyuv_abs_start = m_dyuv_abs_start[Path];
	uint8_t y = (dyuv_abs_start >> 16) & 0x000000ff;
	uint8_t u = (dyuv_abs_start >>  8) & 0x000000ff;
	uint8_t v = (dyuv_abs_start >>  0) & 0x000000ff;

	const uint32_t mask_bits = (~m_mask_color[Path]) & 0x00fcfcfc;
	const uint32_t tp_color_match = m_transparent_color[Path] & mask_bits;
	const uint8_t tp_ctrl_type = tp_ctrl & 0x07;

	const bool use_rgb_tp_bit = (tp_ctrl_type == TCR_RGB);
	const bool tp_check_parity = !bitOf(tp_ctrl, 3);
	const bool tp_always = ((tp_ctrl_type == TCR_ALWAYS) && tp_check_parity);
	const int matte_flag_index = bitOf(~tp_ctrl_type, 0);
	const bool *const matte_flags = m_matte_flag[matte_flag_index];
	const bool use_matte_flag = (tp_ctrl_type >= TCR_MF0 && tp_ctrl_type <= TCR_MF1_KEY1);
	const bool is_dyuv_rgb = (icm == ICM_DYUV) || ((icm == ICM_RGB555) && (Path == 1)); // DYUV and RGB do not have access to color key.
	const bool use_color_key = !is_dyuv_rgb && ((tp_ctrl_type == TCR_KEY) || (tp_ctrl_type == TCR_MF0_KEY1) || (tp_ctrl_type == TCR_MF1_KEY1));

	if (!icm || !vsr)
	{
		std::fill_n(pixels, width, s_4bpp_color[0]);
		if (icm && use_matte_flag && !tp_always)
		{
			for (int x = 0; x < width; x++)
				transparent[x] = (matte_flags[x] == tp_check_parity);
		}
		else
		{
			std::fill_n(transparent, width, (tp_ctrl == TCR_ALWAYS));
		}
		return;
	}


	if (icm == ICM_DYUV)
	{
		const int pairs = width / 4;
		uint8_t byte0 = data[(vsr++ & 0x0007ffff) ^ 1];
		uint8_t byte1 = data[(vsr++ & 0x0007ffff) ^ 1];
		u += m_delta_uv_lut[byte0];
		v += m_delta_uv_lut[byte1];

		for (int i = 0; i < pairs; i++)
		{
			const uint8_t y2 = y + m_delta_y_lut[byte0];
			y = y2 + m_delta_y_lut[byte1];

			uint8_t u_next = u;
			uint8_t v_next = v;
			if (i + 1 < pairs)
			{
				byte0 = data[(vsr++ & 0x0007ffff) ^ 1];
				byte1 = data[(vsr++ & 0x0007ffff) ^ 1];
				u_next += m_delta_uv_lut[byte0];
				v_next += m_delta_uv_lut[byte1];
			}
			const uint8_t u_half = (u + u_next) >> 1;
			const uint8_t v_half = (v + v_next) >> 1;

			const uint32_t color0 = dyuv_to_rgb(y2, u, v);
			const uint32_t color1 = dyuv_to_rgb(y, u_half, v_half);
			uint32_t *const out = &pixels[i * 4];
			out[0] = color0;
			out[1] = color0;
			out[2] = color1;
			out[3] = color1;

			u = u_next;
			v = v_next;
		}

		if (use_matte_flag && !tp_always)
		{
			for (int x = 0; x < width; x++)
				transparent[x] = (matte_flags[x] == tp_check_parity);
		}
		else
		{
			std::fill_n(transparent, width, tp_always);
		}

		set_vsr<Path>(vsr);
		return;
	}

	const bool fixed_tp = !use_color_key && !use_matte_flag && !(use_rgb_tp_bit && icm == ICM_RGB555 && Path == 1);

	for (int x = 0; x < width; )
	{
		const uint8_t byte = data[(vsr++ & 0x0007ffff) ^ 1];
		uint32_t color0 = 0;
		uint32_t color1 = 0;
		bool rgb_tp_bit = false;
		bool clut_select = bitOf(m_image_coding_method, ICM_CS_BIT);
		if (icm == ICM_RGB555 && Path == 1)
		{
			const uint8_t byte1 = data2[(vsr2++ & 0x0007ffff) ^ 1];
			const uint8_t blue = (byte & 0b11111) << 3;
			const uint8_t green = ((byte & 0b11100000) >> 2) + ((byte1 & 0b11) << 6);
			const uint8_t red = (byte1 & 0b01111100) << 1;
			rgb_tp_bit = (use_rgb_tp_bit && (bitOf(byte1,7) == tp_check_parity));
			color1 = color0 = (uint32_t(red) << 16) | (uint32_t(green) << 8) | blue;
		}
		else if (icm == ICM_CLUT4)
		{
			const uint8_t mask = (decodingMode == DDR_FT_RLE) ? 0x7 : 0xf;
			color0 = m_clut[BYTE_TO_CLUT<Path>(icm, mask & (byte >> 4), clut_select)];
			color1 = m_clut[BYTE_TO_CLUT<Path>(icm, mask & byte, clut_select)];
		}
		else
		{
			color1 = color0 = m_clut[BYTE_TO_CLUT<Path>(icm, byte, clut_select)];
		}

		int length_m = mosaic_enable ? (mosaic_factor * 2) : 2;
		if (decodingMode == DDR_FT_RLE)
		{
			const uint16_t length = (byte & 0x80) ? data[((vsr++) & 0x0007ffff) ^ 1] : 1;
			length_m = length ? (length * 2) : width;
		}

		const bool color_match0 = ((mask_bits & color0) == tp_color_match) == tp_check_parity;
		const bool color_match1 = ((mask_bits & color1) == tp_color_match) == tp_check_parity;
		const int end = std::min<int>(width, x + length_m);
		for (int rl_index = x; rl_index < end; rl_index += 2)
		{
			pixels[rl_index    ] = color0;
			pixels[rl_index + 1] = color1;
			if (!fixed_tp)
			{
				transparent[rl_index    ] = rgb_tp_bit || (use_color_key && color_match0) || (use_matte_flag && (matte_flags[rl_index    ] == tp_check_parity));
				transparent[rl_index + 1] = rgb_tp_bit || (use_color_key && color_match1) || (use_matte_flag && (matte_flags[rl_index + 1] == tp_check_parity));
			}
		}
		x = end;
	}

	// Constant flag pulled out of the loop for speed.
	if (fixed_tp)
	{
		std::fill_n(transparent, width, tp_always);
	}

	set_vsr<Path>(vsr);
	set_vsr<!Path>(vsr2);
}

const uint32_t Mcd212::s_4bpp_color[16] =
{
	0xff101010, 0xff10107a, 0xff107a10, 0xff107a7a, 0xff7a1010, 0xff7a107a, 0xff7a7a10, 0xff7a7a7a,
	0xff101010, 0xff1010e6, 0xff10e610, 0xff10e6e6, 0xffe61010, 0xffe610e6, 0xffe6e610, 0xffe6e6e6
};

const uint32_t Mcd212::s_4bpp_display_color[16] =
{
	0xff000000, 0xff00007b, 0xff007b00, 0xff007b7b, 0xff7b0000, 0xff7b007b, 0xff7b7b00, 0xff7b7b7b,
	0xff000000, 0xff0000f9, 0xff00f900, 0xff00f9f9, 0xfff90000, 0xfff900f9, 0xfff9f900, 0xfff9f9f9
};

template <bool MosaicA, bool MosaicB, bool OrderAB>
void Mcd212::mix_lines(uint32_t *plane_a, bool *transparent_a, uint32_t *plane_b, bool *transparent_b, uint32_t *out)
{
	const uint8_t icmA = get_icm<0>();
	const uint8_t icmB = get_icm<1>();
	uint16_t mosaic_count_a = (m_mosaic_hold[0] & 0x0000ff) << 1;
	uint16_t mosaic_count_b = (m_mosaic_hold[1] & 0x0000ff) << 1;
	const int width = get_screen_width();
	const int border_width = get_border_width();

	uint8_t *weight_a = &m_weight_factor[0][0];
	uint8_t *weight_b = &m_weight_factor[1][0];

	// Console Verified. CLUT4 pixels are drawn in pairs during VSR. So the mosaic here is halved.
	if (icmA == ICM_CLUT4)
		mosaic_count_a >>= 1;
	if (icmB == ICM_CLUT4)
		mosaic_count_b >>= 1;

	// If PAL and 'Standard' bit set, insert a 24px border on the left/right
	if (border_width)
	{
		std::fill_n(out, border_width, s_4bpp_display_color[0]);
		out += border_width;
	}

	const uint32_t *limit = m_dyuv_limit_lut + 0x100;
	// external video: black, as there's no cartridge
	const bool external = bitOf(m_image_coding_method, ICM_EV_BIT);
	const uint32_t backdrop = s_4bpp_display_color[external ? 0 : m_backdrop_color & 15];

	for (int x = 0; x < width; x++)
	{
		if (transparent_a[x] && transparent_b[x])
		{
			out[x] = backdrop;
			continue;
		}
		uint32_t plane_a_cur = MosaicA ? plane_a[x - (x % mosaic_count_a)] : plane_a[x];
		uint32_t plane_b_cur = MosaicB ? plane_b[x - (x % mosaic_count_b)] : plane_b[x];

		if (transparent_a[x])
		{
			plane_a_cur = s_4bpp_color[0];
		}
		else if (OrderAB && (m_transparency_control & TCR_DISABLE_MX))
		{
			plane_b_cur = s_4bpp_color[0];
		}

		if (transparent_b[x])
		{
			plane_b_cur = s_4bpp_color[0];
		}
		else if (!OrderAB && (m_transparency_control & TCR_DISABLE_MX))
		{
			plane_a_cur = s_4bpp_color[0];
		}

		const int32_t plane_a_r = 0xff & (plane_a_cur >> 16);
		const int32_t plane_a_g = 0xff & (plane_a_cur >> 8);
		const int32_t plane_a_b = 0xff & plane_a_cur;
		const int32_t plane_b_r = 0xff & (plane_b_cur >> 16);
		const int32_t plane_b_g = 0xff & (plane_b_cur >> 8);
		const int32_t plane_b_b = 0xff & plane_b_cur;

		const int32_t weighted_a_r = ((plane_a_r - 16) * weight_a[x]) >> 6;
		const int32_t weighted_a_g = ((plane_a_g - 16) * weight_a[x]) >> 6;
		const int32_t weighted_a_b = ((plane_a_b - 16) * weight_a[x]) >> 6;

		const int32_t weighted_b_r = ((plane_b_r - 16) * weight_b[x]) >> 6;
		const int32_t weighted_b_g = ((plane_b_g - 16) * weight_b[x]) >> 6;
		const int32_t weighted_b_b = ((plane_b_b - 16) * weight_b[x]) >> 6;

		const uint32_t mixed_r = limit[weighted_a_r + weighted_b_r + 16];
		const uint32_t mixed_g = limit[weighted_a_g + weighted_b_g + 16];
		const uint32_t mixed_b = limit[weighted_a_b + weighted_b_b + 16];

		const uint32_t out_r = limit[((int32_t(mixed_r) - 16) * 298 + 128) >> 8];
		const uint32_t out_g = limit[((int32_t(mixed_g) - 16) * 298 + 128) >> 8];
		const uint32_t out_b = limit[((int32_t(mixed_b) - 16) * 298 + 128) >> 8];
		out[x] = 0xff000000 | (out_r << 16) | (out_g << 8) | out_b;
	}

	if (border_width)
	{
		std::fill_n(&out[width], border_width, s_4bpp_display_color[0]);
	}
}

void Mcd212::draw_cursor(uint32_t *scanline)
{
	if (!(m_cursor_control & CURCNT_EN))
		return; // Cursor is Disabled

	uint8_t color_index = m_cursor_control & CURCNT_COLOR;
	if (m_blink_active)
	{
		const bool invert = bitOf(m_cursor_control, CURCNT_BLKC_SHIFT);
		if (!invert)
			return; // Normal Blink
		else
			color_index = color_index ^ 0x7; // Inverted Color Blink. MCD212 Section 7.5
	}

	const int border_width = get_border_width();
	const uint16_t cursor_x = (m_cursor_position & 0x3ff) + border_width;
	const uint16_t cursor_y = ((m_cursor_position >> 12) & 0x3ff) + m_ica_height + get_border_height();
	const int32_t y = line - cursor_y;
	const int width = get_screen_width() + border_width;

	if ((0 <= y) && (y < 16))
	{
		const uint32_t color = s_4bpp_display_color[color_index];
		const uint8_t resolution = (m_cursor_control & CURCNT_CUW) ? 1 : 2;
		for (int x = 0; x < 16; x++)
		{
			if (bitOf(m_cursor_pattern[y], 15 - x))
			{
				for (uint32_t j = 0; j < resolution; j++)
				{
					const int index = cursor_x + x * resolution + j;
					if (index < width)
						scanline[index] = color;
				}
			}
		}
	}
}


// ---- PocketPlug's way in and out

uint16_t Mcd212::read(uint32_t offset, uint16_t mem_mask)
{
	const int p = offset & 0x10 ? 0 : 1;            // the second path's registers come first
	switch (offset & 0x0e)
	{
	case 0x00:
	{
		if (!(mem_mask & 0xff)) return 0;
		const uint8_t data = m_csrr[p];
		if (p)
		{
			m_csrr[1] &= ~(CSR2R_IT1 | CSR2R_IT2);
			if (data & (CSR2R_IT1 | CSR2R_IT2)) irq(0);
		}
		return data;
	}
	case 0x02: return m_dcr[p];
	case 0x04: return m_vsr[p];
	case 0x08: return m_ddr[p];
	case 0x0a: return uint16_t(m_dca[p]);
	}
	return 0;
}

void Mcd212::write(uint32_t offset, uint16_t data, uint16_t mem_mask)
{
	const int p = offset & 0x10 ? 0 : 1;
	auto combine = [&](uint16_t old) { return uint16_t((old & ~mem_mask) | (data & mem_mask)); };
	switch (offset & 0x0e)
	{
	case 0x00: m_csrw[p] = combine(m_csrw[p]); break;
	case 0x02: mem_mask &= 0xff00; m_dcr[p] = combine(m_dcr[p]); if (!p) update_frame_geometry(); break;
	case 0x04: m_vsr[p] = combine(m_vsr[p]); break;
	case 0x08: m_ddr[p] = combine(m_ddr[p]); break;
	case 0x0a: m_dca[p] = (m_dca[p] & ~uint32_t(mem_mask)) | (data & mem_mask); break;
	}
}

// 312 lines with 280 shown at 50 Hz, 262 with 240 at 60 Hz
void Mcd212::update_frame_geometry()
{
	const bool ntsc = bitOf(m_dcr[0], DCR_FD_BIT);
	m_total_height = ntsc ? 262 : 312;
	m_ica_height = ntsc ? 22 : 32;
}

void Mcd212::frameStart()
{
	m_csrr[0] &= ~CSR1R_DA;

	// Process ICA
	process_ica();

	if (dca_enabled(0))
		m_dca[0] = get_dcp<0>();
	if (dca_enabled(1))
		m_dca[1] = get_dcp<1>();

	// Cursor Blink
	m_blink_time += 5 + bitOf(m_dcr[0], DCR_FD_BIT); // FD bit * 8... Page 4-3 MCD
	// Adjust the blink time once per frame
	if (!m_blink_active && (m_blink_time >= ((m_cursor_control & CURCNT_CON) >> CURCNT_CON_SHIFT) * 60))
	{
		m_blink_active = true;
		m_blink_time = 0;
	}
	// If blink off time is 0, immediately turn back on.
	if (m_blink_active && (m_blink_time >= ((m_cursor_control & CURCNT_COF) >> CURCNT_COF_SHIFT) * 60))
	{
		m_blink_active = false;
		m_blink_time = 0;
	}
}

void Mcd212::lineEnd()
{
	const int first_line = m_ica_height + get_border_height();
	const int last_line = m_total_height - get_border_height() - 1;
	if (line >= first_line && line <= last_line)
	{
		if (dca_enabled(1))
			process_dca<1>();
		if (dca_enabled(0))
			process_dca<0>();
	}
}

void Mcd212::draw(uint32_t* out, uint32_t* out2)
{
	uint32_t plane_a[768];
	uint32_t plane_b[768];
	bool transparent_a[768];
	bool transparent_b[768];

	const int scanline = line;

	// Process VSR and mix if we're in the visible region
	if (scanline >= m_ica_height)
	{
		bool draw_line = true;
		const int border_height = get_border_height();
		if ((scanline - m_ica_height < border_height) || (scanline >= (m_total_height - border_height)))
		{
			draw_line = false;
		}

		m_csrr[0] |= CSR1R_DA;

		if (draw_line)
		{
			process_vsr<0>(plane_a, transparent_a);
			process_vsr<1>(plane_b, transparent_b);

			const uint8_t mosaic_enable_a = (m_mosaic_hold[0] & 0x800000) >> 23;
			const uint8_t mosaic_enable_b = (m_mosaic_hold[1] & 0x800000) >> 22;
			const uint8_t mixing_mode = (mosaic_enable_a | mosaic_enable_b) | (bitOf(m_plane_order, 0) << 2);
			switch (mixing_mode & 7)
			{
				case 0: // No Mosaic A/B, A->B->Backdrop plane ordering
					mix_lines<false, false, true>(plane_a, transparent_a, plane_b, transparent_b, out);
					break;
				case 1: // Mosaic A, No Mosaic B, A->B->Backdrop plane ordering
					mix_lines<true, false, true>(plane_a, transparent_a, plane_b, transparent_b, out);
					break;
				case 2: // No Mosaic A, Mosaic B, A->B->Backdrop plane ordering
					mix_lines<false, true, true>(plane_a, transparent_a, plane_b, transparent_b, out);
					break;
				case 3: // Mosaic A/B, A->B->Backdrop plane ordering
					mix_lines<true, true, true>(plane_a, transparent_a, plane_b, transparent_b, out);
					break;
				case 4: // No Mosaic A/B, B->A->Backdrop plane ordering
					mix_lines<false, false, false>(plane_a, transparent_a, plane_b, transparent_b, out);
					break;
				case 5: // Mosaic A, No Mosaic B, B->A->Backdrop plane ordering
					mix_lines<true, false, false>(plane_a, transparent_a, plane_b, transparent_b, out);
					break;
				case 6: // No Mosaic A, Mosaic B, B->A->Backdrop plane ordering
					mix_lines<false, true, false>(plane_a, transparent_a, plane_b, transparent_b, out);
					break;
				case 7: // Mosaic A/B, B->A->Backdrop plane ordering
					mix_lines<true, true, false>(plane_a, transparent_a, plane_b, transparent_b, out);
					break;
			}

			draw_cursor(out);
		}
		else
		{
			std::fill_n(out, 768, s_4bpp_display_color[0]);
		}

		if (bitOf(m_dcr[0], DCR_SM_BIT))
		{
			// Interlace Output
			std::copy_n(m_interlace_field[scanline], 768, out2);
			std::copy_n(out, 768, m_interlace_field[scanline]);
		}
		else
		{
			// Single Field Output (duplicate lines)
			std::copy_n(out, 768, out2);
		}
	}

	// the field changes after the last line, also without interlace
	if (scanline == (m_total_height - 1))
	{
		m_csrr[0] ^= CSR1R_PA;
	}
}

void Mcd212::reset()
{
	static_cast<Mcd212State&>(*this) = Mcd212State();
	irq(0);
}

Mcd212::Mcd212()
{
	static const uint8_t s_dyuv_deltas[16] = { 0, 1, 4, 9, 16, 27, 44, 79, 128, 177, 212, 229, 240, 247, 252, 255 };

	for (uint16_t d = 0; d < 0x100; d++)
	{
		m_delta_y_lut[d] = s_dyuv_deltas[d & 15];
		m_delta_uv_lut[d] = s_dyuv_deltas[d >> 4];
	}

	for (uint16_t w = 0; w < 0x300; w++)
	{
		const uint8_t limit = (w < 0x100) ? 0 : (w < 0x200) ? (w - 0x100) : 0xff;
		m_dyuv_limit_lut[w] = limit;

		// the decoder outputs the 7 most significant bits of R, G and B
		m_dyuv_rgb_lut[0][w] = uint32_t(limit & 0xfe) << 16;
		m_dyuv_rgb_lut[1][w] = uint32_t(limit & 0xfe) << 8;
		m_dyuv_rgb_lut[2][w] = uint32_t(limit & 0xfe);
	}

	// trunc{} in the MCD212 equations rounds down, also for negative values
	for (int16_t sw = 0; sw < 0x100; sw++)
	{
		m_dyuv_u_to_b[sw] = (444 * (sw - 128)) >> 8;
		m_dyuv_u_to_g[sw] = -86 * (sw - 128);
		m_dyuv_v_to_g[sw] = -179 * (sw - 128);
		m_dyuv_v_to_r[sw] = (351 * (sw - 128)) >> 8;
	}

}
