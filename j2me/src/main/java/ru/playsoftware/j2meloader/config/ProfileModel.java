/*
 *  Copyright 2020 Yury Kharchenko
 *
 *  Licensed under the Apache License, Version 2.0 (the "License");
 *  you may not use this file except in compliance with the License.
 *  You may obtain a copy of the License at
 *
 *      http://www.apache.org/licenses/LICENSE-2.0
 *
 *  Unless required by applicable law or agreed to in writing, software
 *  distributed under the License is distributed on an "AS IS" BASIS,
 *  WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 *  See the License for the specific language governing permissions and
 *  limitations under the License.
 */

// Changed for PocketPlug.
package ru.playsoftware.j2meloader.config;

import android.util.SparseIntArray;


import java.io.File;

import javax.microedition.lcdui.keyboard.VirtualKeyboard;
import javax.microedition.util.ContextHolder;


public class ProfileModel {
	public static final int VERSION = 3;
	/** True if this is a new profile (not yet saved to file) */
	public final transient boolean isNew;

	public transient File dir;

	public int version;

	public int screenWidth;

	public int screenHeight;

	public int screenBackgroundColor;

	public int screenScaleRatio;

	public int orientation;

	public boolean screenScaleToFit;

	public boolean screenKeepAspectRatio;

	public int screenScaleType;

	public int screenGravity;

	public boolean screenFilter;

	public boolean immediateMode;

	public boolean hwAcceleration;

	public int graphicsMode;

	public boolean m3gForceDisableLighting;

	public ShaderInfo shader;

	public boolean parallelRedrawScreen;

	public boolean showFps;

	public int fpsLimit;

	public boolean forceFullscreen;

	public int fontSizeSmall;

	public int fontSizeMedium;

	public int fontSizeLarge;

	public boolean fontApplyDimensions;

	public boolean fontAA;

	public boolean touchInput;

	public boolean showKeyboard;

	public int vkType;

	public int vkButtonShape;

	public int vkAlpha;

	public boolean vkForceOpacity;

	public boolean vkFeedback;

	public int vkHideDelay;

	public int vkBgColor;

	public int vkBgColorSelected;

	public int vkFgColor;

	public int vkFgColorSelected;

	public int vkOutlineColor;

	public int keyCodesLayout;

	public SparseIntArray keyCodeMap;

	public SparseIntArray keyMappings;

	public String soundBank;

	public String systemProperties;

	public boolean disablePause;

	@SuppressWarnings("unused") 
	public ProfileModel() {
		isNew = false;
	}

	public ProfileModel(File dir) {
		this.dir = dir;
		isNew = true;
		version = VERSION;
		screenWidth = 240;
		screenHeight = 320;
		screenBackgroundColor = 0xD0D0D0;
		screenScaleType = 1;
		screenGravity = 1;
		screenScaleRatio = 100;
		screenScaleToFit = true;
		screenKeepAspectRatio = true;
		graphicsMode = 1;

		fontSizeSmall = 18;
		fontSizeMedium = 22;
		fontSizeLarge = 26;
		fontAA = true;

		showKeyboard = true;
		touchInput = true;

		vkButtonShape = VirtualKeyboard.ROUND_RECT_SHAPE;
		vkAlpha = 64;

		vkBgColor = 0xD0D0D0;
		vkFgColor = 0x000080;
		vkBgColorSelected = 0x000080;
		vkFgColorSelected = 0xFFFFFF;
		vkOutlineColor = 0xFFFFFF;
		systemProperties = ContextHolder.getAssetAsString("defaults/system.props");
	}
}
