// PocketPlug - written for PocketPlug after the MMAPI specification (the original file's licence doesn't go with the GPL)
// SPDX-License-Identifier: BSD-3-Clause
package javax.microedition.media.tone;

import static javax.microedition.media.control.ToneControl.*;

import java.io.ByteArrayOutputStream;

/** Turns a ToneControl sequence into a MIDI file with one track. */
public class ToneSequence {
	// ticks for a whole note; a duration of 1 is then a whole number of ticks at the usual resolutions
	private static final int WHOLE = 64 * 30;
	private static final int MAX_EVENTS = 20000;
	private static final int SQUARE_LEAD = 80;

	private final byte[] s;
	private final ByteArrayOutputStream track = new ByteArrayOutputStream();
	private final int[] blocks = new int[128];
	private int tempo = 120;
	private int resolution = 64;
	private int wait;
	private int events;
	private byte[] file;

	public ToneSequence(byte[] sequence) {
		s = sequence.clone();
	}

	public void process() {
		if (s.length < 4 || s.length % 2 != 0 || s[0] != VERSION || s[1] != 1) bad("version");
		int p = 2;
		if (at(p) == TEMPO) {
			if (s[p + 1] < 5) bad("tempo");
			tempo = s[p + 1] * 4;
			p += 2;
		}
		if (at(p) == RESOLUTION) {
			if (s[p + 1] < 1) bad("resolution");
			resolution = s[p + 1];
			p += 2;
		}
		java.util.Arrays.fill(blocks, -1);
		int us = 60000000 / tempo;
		put(0, 0xff, 0x51, 3, us >> 16 & 255, us >> 8 & 255, us & 255, 0, 0xc0, SQUARE_LEAD, 0, 0xb0, 7, 127);
		while (at(p) == BLOCK_START) {
			int n = s[p + 1];
			if (n < 0) bad("block");
			p += 2;
			blocks[n] = p;
			while (at(p) != BLOCK_END) {
				if (p >= s.length || at(p) == BLOCK_START) bad("block without an end");
				p = at(p) == REPEAT ? p + 4 : p + 2;
			}
			if (s[p + 1] != n) bad("block end");
			p += 2;
		}
		play(p, false, 0);
		delta();
		put(0xff, 0x2f, 0);
		byte[] t = track.toByteArray();
		ByteArrayOutputStream o = new ByteArrayOutputStream(t.length + 22);
		int q = WHOLE / 4;
		for (int b : new int[]{'M', 'T', 'h', 'd', 0, 0, 0, 6, 0, 0, 0, 1, q >> 8, q & 255, 'M', 'T', 'r', 'k', t.length >> 24, t.length >> 16, t.length >> 8, t.length}) o.write(b);
		o.write(t, 0, t.length);
		file = o.toByteArray();
	}

	public byte[] getByteArray() {
		return file;
	}

	private void play(int p, boolean block, int depth) {
		if (depth > 16) bad("blocks inside each other");
		for (; p < s.length; p += 2) {
			int a = s[p], b = s[p + 1];
			if (a >= SILENCE) {
				note(a, b);
			} else if (a == REPEAT) {
				if (b < 2 || p + 3 >= s.length || s[p + 2] < SILENCE) bad("repeat");
				for (int i = 0; i < b; i++) note(s[p + 2], s[p + 3]);
				p += 2;
			} else if (a == SET_VOLUME) {
				if (b < 0 || b > 100) bad("volume");
				delta();
				put(0xb0, 7, b * 127 / 100);
			} else if (a == PLAY_BLOCK) {
				if (b < 0 || blocks[b] < 0) bad("unknown block");
				play(blocks[b], true, depth + 1);
			} else if (a == BLOCK_END && block) {
				return;
			} else {
				bad("event " + a);
			}
		}
	}

	private void note(int n, int duration) {
		if (duration < 1) bad("duration");
		if (++events > MAX_EVENTS) bad("too long");
		int ticks = duration * WHOLE / resolution;
		if (n != SILENCE) {
			delta();
			put(0x90, n, 127);
			wait = ticks;
			delta();
			put(0x80, n, 0);
		} else {
			wait += ticks;
		}
	}

	/** the time since the last event, seven bits at a time */
	private void delta() {
		int shift = 21;
		while (shift > 0 && wait >> shift == 0) shift -= 7;
		for (; shift > 0; shift -= 7) track.write(wait >> shift & 127 | 128);
		track.write(wait & 127);
		wait = 0;
	}

	private int at(int p) {
		return p < s.length ? s[p] : Byte.MIN_VALUE;
	}

	private void put(int... bytes) {
		for (int b : bytes) track.write(b);
	}

	private static void bad(String what) {
		throw new IllegalArgumentException("tone sequence: " + what);
	}
}
