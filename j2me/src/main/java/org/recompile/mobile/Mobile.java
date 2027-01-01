// PocketPlug - what FreeJ2ME's M3G asks of the rest of FreeJ2ME
// SPDX-License-Identifier: GPL-3.0-or-later
package org.recompile.mobile;

import android.util.Log;

import java.io.InputStream;

import javax.microedition.shell.AppClassLoader;

public final class Mobile {
	public static final byte LOG_DEBUG = 0, LOG_INFO = 1, LOG_WARNING = 2, LOG_ERROR = 3;
	// 0 never, 1 as the game asks, 2 always
	public static int m3gAntiAliasingMode = 1, m3gPerspectiveCorrectionMode = 1, m3gBilinearFilterMode = 1, m3gDitheringMode = 1, m3gMipmapMode = 1;
	/** a fault-finding view of everything without a texture, as in FreeJ2ME's own settings */
	public static boolean M3GRenderUntexturedPolygons = false;
	public static boolean M3GRenderWireframe, m3gDisableFog, halfResM3GRaster;
	public static int m3gPerspCorrSubFactor = 7;

	private Mobile() {}

	public static void log(byte level, String text) {
		if (level >= LOG_WARNING) Log.w("M3G", text);
	}

	public static InputStream getMIDletResourceAsStream(String name) {
		return AppClassLoader.getResourceAsStream(null, name);
	}

	public static void addM3GImageReference(Object o) {}

	public static void addM3GObjectReference(Object o) {}
}
