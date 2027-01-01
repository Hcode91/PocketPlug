// PocketPlug - written for PocketPlug after the MMAPI specification (the original file's licence doesn't go with the GPL)
// SPDX-License-Identifier: BSD-3-Clause
package javax.microedition.media.tone;

import java.io.IOException;

import javax.microedition.media.Manager;
import javax.microedition.media.MediaException;
import javax.microedition.media.Player;
import javax.microedition.media.PlayerListener;
import javax.microedition.media.control.ToneControl;

/** Single tones: each is a tone sequence of one note. */
public class ToneManager {
	private static final ToneManager instance = new ToneManager();
	private Player last;

	public static ToneManager getInstance() {
		return instance;
	}

	public synchronized void playTone(int note, int duration, int volume) throws MediaException {
		Player p;
		try {
			p = createPlayer(note, duration, volume);
		} catch (IOException e) {
			throw new MediaException(e.toString());
		}
		if (last != null) last.close();
		last = p;
		p.addPlayerListener((player, event, data) -> {
			if (PlayerListener.END_OF_MEDIA.equals(event)) player.close();
		});
		p.start();
	}

	/** @param duration in milliseconds */
	public static Player createPlayer(int note, int duration, int volume) throws MediaException, IOException {
		if (note < 0 || note > 127 || duration <= 0) throw new IllegalArgumentException();
		volume = Math.max(0, Math.min(100, volume));
		// at 508 beats a minute (4 x 127) a whole note is 472 ms: a resolution that lets the duration fit into 127
		int resolution = 127;
		int tempo = 127;
		while (duration * (long) resolution * tempo * 4 / 240000 > 127 && resolution > 1) resolution--;
		while (duration * (long) resolution * tempo * 4 / 240000 > 127 && tempo > 5) tempo--;
		int d = (int) Math.max(1, Math.min(127, duration * (long) resolution * tempo * 4 / 240000));
		byte[] s = {ToneControl.VERSION, 1, ToneControl.TEMPO, (byte) tempo, ToneControl.RESOLUTION, (byte) resolution,
				ToneControl.SET_VOLUME, (byte) volume, (byte) note, (byte) d};
		Player p = Manager.createPlayer(Manager.TONE_DEVICE_LOCATOR);
		p.realize();
		((ToneControl) p.getControl(MidiToneConstants.TONE_CONTROL_FULL_NAME)).setSequence(s);
		return p;
	}
}
