/*
 * Copyright 2015-2016 Nickolay Savchenko
 * Copyright 2017-2021 Nikita Shakarun
 * Copyright 2019-2023 Yury Kharchenko
 * Copyright 2022-2024 Arman Jussupgaliyev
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

// Changed for PocketPlug: what the games and the library need of their screen. The phone around it, its keys and the menus are
// PocketPlug's MidletActivity.
package javax.microedition.shell;

import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Bundle;
import android.view.MenuItem;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.StringRes;
import androidx.appcompat.app.AppCompatActivity;

import javax.microedition.lcdui.Alert;
import javax.microedition.lcdui.Displayable;
import javax.microedition.lcdui.Form;
import javax.microedition.lcdui.ViewHandler;
import javax.microedition.lcdui.event.SimpleEvent;
import javax.microedition.lcdui.overlay.OverlayView;
import javax.microedition.location.LocationProviderImpl;
import javax.microedition.util.ContextHolder;

public abstract class MicroActivity extends AppCompatActivity {
	/** the phone's screen, and what is drawn over it */
	public static final class Binding {
		public FrameLayout displayableContainer;
		public OverlayView overlayView;
	}

	public final Binding binding = new Binding();
	private Displayable current;
	private boolean visible;
	private boolean pauseSuppressed;

	@Override
	protected void onCreate(Bundle savedInstanceState) {
		super.onCreate(savedInstanceState);
		ContextHolder.appContext = getApplicationContext();
		ContextHolder.setCurrentActivity(this);
		ContextHolder.setVibration(true);
		binding.displayableContainer = new FrameLayout(this);
		binding.overlayView = new OverlayView(this, null);
	}

	/** the screen as one view, for the phone to put in its place */
	protected FrameLayout screenView() {
		FrameLayout f = new FrameLayout(this);
		f.addView(binding.displayableContainer, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
		f.addView(binding.overlayView, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
		return f;
	}

	/** a new screen of the game is up */
	protected abstract void onShown(Displayable displayable);

	protected void startMidlet(MicroLoader loader, String mainClass) {
		MidletThread.create(loader, mainClass);
		if (visible) MidletThread.resumeApp();
	}

	@Override
	public void onResume() {
		super.onResume();
		visible = true;
		if (!pauseSuppressed) MidletThread.resumeApp();
	}

	@Override
	public void onPause() {
		if (!pauseSuppressed) {
			visible = false;
			MidletThread.pauseApp();
		}
		super.onPause();
	}

	public void setCurrent(Displayable displayable) {
		ViewHandler.postEvent(new SetCurrentEvent(current, displayable));
		current = displayable;
	}

	public abstract String getAppName();

	public abstract void showExitConfirmation();

	public Displayable getCurrent() {
		return current;
	}

	public boolean isVisible() {
		return visible;
	}

	public void setPauseSuppressed(boolean pauseSuppressed) {
		this.pauseSuppressed = pauseSuppressed;
	}

	@Override
	public boolean onContextItemSelected(@NonNull MenuItem item) {
		if (current instanceof Form) ((Form) current).contextMenuItemSelected(item);
		return super.onContextItemSelected(item);
	}

	@Override
	public void onActivityResult(int requestCode, int resultCode, Intent data) {
		super.onActivityResult(requestCode, resultCode, data);
		ContextHolder.notifyOnActivityResult(requestCode, resultCode, data);
	}

	public void toast(@StringRes int message) {
		runOnUiThread(() -> Toast.makeText(this, message, Toast.LENGTH_LONG).show());
	}

	private class SetCurrentEvent extends SimpleEvent {
		private final Displayable old;
		private final Displayable next;

		private SetCurrentEvent(Displayable old, Displayable next) {
			this.old = old;
			this.next = next;
		}

		@Override
		public void process() {
			if (old != null) old.clearDisplayableView();
			if (next instanceof Alert) return;
			binding.displayableContainer.removeAllViews();
			if (next != null) binding.displayableContainer.addView(next.getDisplayableView());
			onShown(next);
		}
	}

	@Override
	protected void onDestroy() {
		// stop the game explicitly, or its sound goes on
		MidletThread.destroyApp();
		super.onDestroy();
	}

	@Override
	public void onRequestPermissionsResult(int requestCode, @NonNull String[] permissions, @NonNull int[] grantResults) {
		super.onRequestPermissionsResult(requestCode, permissions, grantResults);
		if (requestCode == 1) {
			synchronized (LocationProviderImpl.permissionLock) {
				LocationProviderImpl.permissionLock.notify();
			}
			LocationProviderImpl.permissionResult = grantResults.length > 0 && grantResults[0] == PackageManager.PERMISSION_GRANTED;
		}
	}
}
