// PocketPlug - IMA and Microsoft ADPCM in .wav files to 16 bit sound
// SPDX-License-Identifier: BSD-3-Clause
package javax.microedition.media;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;

final class AdpcmWav {
	private static final int[] STEP = {7, 8, 9, 10, 11, 12, 13, 14, 16, 17, 19, 21, 23, 25, 28, 31, 34, 37, 41, 45, 50, 55, 60, 66, 73, 80, 88, 97, 107, 118, 130, 143, 157, 173, 190, 209, 230, 253, 279, 307, 337, 371, 408, 449, 494,
			544, 598, 658, 724, 796, 876, 963, 1060, 1166, 1282, 1411, 1552, 1707, 1878, 2066, 2272, 2499, 2749, 3024, 3327, 3660, 4026, 4428, 4871, 5358, 5894, 6484, 7132, 7845, 8630, 9493, 10442, 11487, 12635, 13899, 15289, 16818, 18500, 20350, 22385, 24623, 27086, 29794, 32767};
	private static final int[] INDEX = {-1, -1, -1, -1, 2, 4, 6, 8};
	private static final int[] ADAPT = {230, 230, 230, 230, 307, 409, 512, 614, 768, 614, 512, 409, 307, 230, 230, 230};

	private AdpcmWav() {}

	/** @return the file as 16 bit sound, or null if it isn't ADPCM */
	static byte[] toPcm(byte[] f) {
		if (f.length < 44 || f[0] != 'R' || f[1] != 'I' || f[8] != 'W' || f[9] != 'A') return null;
		ByteBuffer b = ByteBuffer.wrap(f).order(ByteOrder.LITTLE_ENDIAN);
		int fmt = -1, data = -1, size = 0;
		for (int p = 12; p + 8 <= f.length; ) {
			int id = b.getInt(p), n = b.getInt(p + 4);
			if (id == 0x20746d66) fmt = p + 8;
			if (id == 0x61746164) { data = p + 8; size = n; break; }
			if (n < 0) return null;
			p += 8 + n + (n & 1);
		}
		if (fmt < 0 || data < 0) return null;
		int kind = b.getShort(fmt), channels = b.getShort(fmt + 2), rate = b.getInt(fmt + 4), align = b.getShort(fmt + 12) & 0xffff;
		if (kind != 0x11 && kind != 2 || channels < 1 || channels > 2 || align < 7 * channels) return null;
		if (size < 0 || size > f.length - data) size = f.length - data;
		ByteBuffer o = ByteBuffer.allocate(44 + size * 4 + 64).order(ByteOrder.LITTLE_ENDIAN);
		o.position(44);
		for (int p = data; p < data + size; p += align) {
			int end = Math.min(p + align, data + size);
			if (kind == 0x11) ima(b, p, end, channels, o); else microsoft(b, p, end, channels, fmt, o);
		}
		int n = o.position() - 44;
		o.putInt(0, 0x46464952).putInt(4, 36 + n).putInt(8, 0x45564157).putInt(12, 0x20746d66).putInt(16, 16).putShort(20, (short) 1).putShort(22, (short) channels)
				.putInt(24, rate).putInt(28, rate * channels * 2).putShort(32, (short) (channels * 2)).putShort(34, (short) 16).putInt(36, 0x61746164).putInt(40, n);
		byte[] r = new byte[44 + n];
		System.arraycopy(o.array(), 0, r, 0, r.length);
		return r;
	}

	private static void ima(ByteBuffer b, int p, int end, int ch, ByteBuffer o) {
		if (end - p < 4 * ch) return;
		int[] v = new int[2], i = new int[2];
		for (int c = 0; c < ch; c++) {
			v[c] = b.getShort(p); i[c] = Math.min(88, b.get(p + 2) & 255); p += 4;
			o.putShort((short) v[c]);
		}
		int[][] s = new int[2][8];
		// eight samples for each channel in turn
		for (; p + 4 * ch <= end; ) {
			for (int c = 0; c < ch; c++) for (int k = 0; k < 8; k++) {
				int n = (b.get(p + (k >> 1)) & 255) >> ((k & 1) * 4) & 15, st = STEP[i[c]], d = st >> 3;
				if ((n & 1) != 0) d += st >> 2;
				if ((n & 2) != 0) d += st >> 1;
				if ((n & 4) != 0) d += st;
				v[c] = clamp(v[c] + ((n & 8) != 0 ? -d : d));
				i[c] = Math.max(0, Math.min(88, i[c] + INDEX[n & 7]));
				s[c][k] = v[c];
				if (k == 7) p += 4;
			}
			for (int k = 0; k < 8; k++) for (int c = 0; c < ch; c++) o.putShort((short) s[c][k]);
		}
	}

	private static void microsoft(ByteBuffer b, int p, int end, int ch, int fmt, ByteBuffer o) {
		if (end - p < 7 * ch) return;
		int pairs = b.getShort(fmt + 20);
		int[] c1 = new int[2], c2 = new int[2], delta = new int[2], s1 = new int[2], s2 = new int[2];
		for (int c = 0; c < ch; c++) { int q = Math.min(pairs - 1, b.get(p++) & 255); c1[c] = b.getShort(fmt + 22 + q * 4); c2[c] = b.getShort(fmt + 24 + q * 4); }
		for (int c = 0; c < ch; c++, p += 2) delta[c] = b.getShort(p);
		for (int c = 0; c < ch; c++, p += 2) s1[c] = b.getShort(p);
		for (int c = 0; c < ch; c++, p += 2) s2[c] = b.getShort(p);
		for (int c = 0; c < ch; c++) o.putShort((short) s2[c]);
		for (int c = 0; c < ch; c++) o.putShort((short) s1[c]);
		for (int c = 0, k = p * 2; k < end * 2; k++, c = ch == 2 ? c ^ 1 : 0) {
			int n = (b.get(k >> 1) & 255) >> ((k & 1) == 0 ? 4 : 0) & 15;
			int v = clamp((s1[c] * c1[c] + s2[c] * c2[c] >> 8) + (n > 7 ? n - 16 : n) * delta[c]);
			s2[c] = s1[c]; s1[c] = v;
			delta[c] = Math.max(16, ADAPT[n] * delta[c] >> 8);
			o.putShort((short) v);
		}
	}

	private static int clamp(int v) {
		return Math.max(-32768, Math.min(32767, v));
	}
}
