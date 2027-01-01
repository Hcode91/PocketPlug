/*
 * Copyright 2018-2021 Nikita Shakarun
 * Copyright 2019-2023 Yury Kharchenko
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

// Changed for PocketPlug: the settings come from the app, and games are put in here as well.
package javax.microedition.shell;

import android.content.Context;
import android.os.Environment;
import android.os.StrictMode;
import android.util.Log;

import androidx.core.content.ContextCompat;

import java.io.File;
import java.io.IOException;
import java.lang.reflect.Constructor;
import java.lang.reflect.InvocationTargetException;
import java.nio.charset.Charset;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;

import javax.microedition.lcdui.Canvas;
import javax.microedition.lcdui.Display;
import javax.microedition.lcdui.Displayable;
import javax.microedition.lcdui.Font;
import javax.microedition.lcdui.event.EventQueue;
import javax.microedition.lcdui.keyboard.KeyMapper;
import javax.microedition.midlet.MIDlet;
import javax.microedition.util.ContextHolder;

import kotlin.io.ConstantsKt;
import kotlin.io.FilesKt;
import ru.playsoftware.j2meloader.config.Config;
import ru.playsoftware.j2meloader.config.ProfileModel;
import ru.playsoftware.j2meloader.util.FileUtils;
import ru.woesss.j2me.jar.Descriptor;

public class MicroLoader {
	private static final String TAG = MicroLoader.class.getName();

	final ProfileModel params;
	private final File appDir;
	private final Context context;
	private final String appDirName;

	public MicroLoader(Context context, File appDir, ProfileModel params) {
		this.context = context;
		this.appDir = appDir;
		this.params = params;
		appDirName = appDir.getName();
	}

	public void init() {
		Display.initDisplay();
		FileUtils.clearDirectory(ContextHolder.getCacheDir());
		ensureDirectory(new File(Config.getFsInternalDir()));
		File externalDriveDir = new File(Config.getFsExternalDir());
		ensureDirectory(externalDriveDir);
		File appDataDir = new File(Config.getDataDir(), appDirName);
		ensureDirectory(new File(appDataDir, "private"));
		ensureDirectory(new File(appDataDir, "cache"));
		ensureDirectory(new File(externalDriveDir, Environment.DIRECTORY_PICTURES));
		ensureDirectory(new File(externalDriveDir, Environment.DIRECTORY_MUSIC));
		StrictMode.setThreadPolicy(new StrictMode.ThreadPolicy.Builder().permitNetwork().penaltyLog().build());
	}

	private static void ensureDirectory(File dir) {
		if (!dir.isDirectory() && !dir.mkdirs()) {
			Log.w(TAG, "Can't create directory: " + dir);
		}
	}

	public LinkedHashMap<String, String> loadMIDletList() throws IOException {
		LinkedHashMap<String, String> midlets = new LinkedHashMap<>();
		Map<String, String> attr = new Descriptor(new File(appDir, Config.MIDLET_MANIFEST_FILE), false).getAttrs();
		MIDlet.initProps(attr);
		for (int i = 1; ; i++) {
			String v = attr.get("MIDlet-" + i);
			if (v == null) {
				break;
			}
			String clazz = v.substring(v.lastIndexOf(',') + 1).trim();
			int comma = v.indexOf(',');
			midlets.put(clazz, comma < 0 ? clazz : v.substring(0, comma).trim());
		}
		return midlets;
	}

	MIDlet loadMIDlet(String mainClass) throws ClassNotFoundException, InstantiationException,
			IllegalAccessException, NoSuchMethodException, InvocationTargetException, IOException {
		if (classes != null) {
			Constructor<?> c = classes.loadClass(mainClass).getDeclaredConstructor();
			c.setAccessible(true);
			return (MIDlet) c.newInstance();
		}
		File dexSource = new File(appDir, Config.MIDLET_DEX_FILE);
		File codeCacheDir = ContextCompat.getCodeCacheDir(context);
		File dexOptDir = new File(codeCacheDir, Config.DEX_OPT_CACHE_DIR);
		if (dexOptDir.exists()) {
			FileUtils.clearDirectory(dexOptDir);
		} else if (!dexOptDir.mkdir()) {
			throw new IOException("Can't create directory: [" + dexOptDir + ']');
		}
		File dexCache = new File(dexOptDir, appDirName);
		FilesKt.copyTo(dexSource, dexCache, true, ConstantsKt.DEFAULT_BUFFER_SIZE);
		if (!dexCache.setReadOnly()) {
			throw new IOException("Can't set readOnly flag for dex cache file");
		}
		dexSource = dexCache;
		ClassLoader loader = new AppClassLoader(dexSource.getAbsolutePath(),
				dexOptDir.getAbsolutePath(), context.getClassLoader(), appDir);
		Log.i(TAG, "loadMIDletList main: " + mainClass + " from dex:" + dexSource.getPath());
		//noinspection unchecked
		Class<MIDlet> clazz = (Class<MIDlet>) loader.loadClass(mainClass);
		Constructor<MIDlet> init = clazz.getDeclaredConstructor();
		init.setAccessible(true);
		return init.newInstance();
	}

	/** for tests without Android's own programs: where the game's classes come from */
	public static ClassLoader classes;

	private void setProperties() {
		final Locale defaultLocale = Locale.getDefault();
		final String country = defaultLocale.getCountry();
		System.setProperty("microedition.locale", defaultLocale.getLanguage()
				+ (country.length() == 2 ? "-" + country : ""));
		// sys -> <emulatorDir>/data, e -> public storage
		String dataUri = "file:///sys/" + appDirName;
		System.setProperty("fileconn.dir.cache", dataUri + "/cache/");
		System.setProperty("fileconn.dir.private", dataUri + "/private/");
		System.setProperty("fileconn.dir.photos",
				"file:///e:/" + Environment.DIRECTORY_PICTURES + "/");
		System.setProperty("fileconn.dir.music",
				"file:///e:/" + Environment.DIRECTORY_MUSIC + "/");
		System.setProperty("user.home", Config.getFsInternalDir());
	}

	public void applyConfiguration() {
		ContextHolder.setVk(null);
		setProperties();
		for (String line : params.systemProperties.split("\n")) {
			String[] prop = line.split(":[ ]*", 2);
			if (prop.length == 2) {
				System.setProperty(prop[0], prop[1]);
				MidletSystem.setProperty(prop[0], prop[1]);
			}
		}
		try {
			Charset.forName(System.getProperty("microedition.encoding"));
		} catch (Exception e) {
			System.setProperty("microedition.encoding", "ISO-8859-1");
			MidletSystem.setProperty("microedition.encoding", "ISO-8859-1");
		}
		Displayable.setVirtualSize(params.screenWidth, params.screenHeight);
		Canvas.setBackgroundColor(params.screenBackgroundColor);
		Canvas.setScale(params.screenGravity, params.screenScaleType, params.screenScaleRatio);
		Canvas.setFilterBitmap(params.screenFilter);
		EventQueue.setImmediate(params.immediateMode);
		Canvas.setGraphicsMode(params.graphicsMode, params.parallelRedrawScreen);
		Canvas.setShaderFilter(null);
		Canvas.setForceFullscreen(params.forceFullscreen);
		Canvas.setShowFps(params.showFps);
		Canvas.setLimitFps(params.fpsLimit);
		Font.applySettings(params);
		KeyMapper.setKeyphoneMode(false);
		KeyMapper.setKeyMapping(params);
		Canvas.setHasTouchInput(params.touchInput);
	}
}
