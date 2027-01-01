/*
 * Copyright 2018-2019 Nikita Shakarun
 * Copyright 2020-2023 Yury Kharchenko
 * Copyright 2022 Arman Jussupgaliyev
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

// Changed for PocketPlug: everything is in the app's own files.
package ru.playsoftware.j2meloader.config;

import java.io.File;

import javax.microedition.util.ContextHolder;

public class Config {
	public static final String DEX_OPT_CACHE_DIR = "dex_opt";
	public static final String MIDLET_DATA_DIR = "/data/";
	public static final String MIDLET_DEX_FILE = "/converted.dex";
	public static final String MIDLET_ICON_FILE = "/icon.png";
	public static final String MIDLET_KEY_LAYOUT_FILE = "/VirtualKeyboardLayout";
	public static final String MIDLET_MANIFEST_FILE = MIDLET_DEX_FILE + ".conf";
	public static final String MIDLET_RES_DIR = "/res";
	public static final String MIDLET_RES_FILE = "/res.jar";
	public static final String SHADERS_DIR = "/shaders/";

	public static String getEmulatorDir() {
		return new File(ContextHolder.getAppContext().getFilesDir(), "j2me").getPath();
	}

	public static String getDataDir() {
		return getEmulatorDir() + MIDLET_DATA_DIR;
	}

	/** the games: a folder each, with the jar, its programs turned into Android's and its manifest */
	public static String getAppDir() {
		return getEmulatorDir() + "/converted/";
	}

	public static String getFsInternalDir() {
		return getEmulatorDir() + "/fs/c/";
	}

	public static String getFsExternalDir() {
		return getEmulatorDir() + "/fs/e/";
	}
}
