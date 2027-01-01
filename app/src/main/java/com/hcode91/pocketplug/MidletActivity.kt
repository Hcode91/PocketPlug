package com.hcode91.pocketplug

import android.app.Activity
import android.app.AlertDialog
import android.app.Presentation
import android.content.Intent
import android.content.SharedPreferences
import android.graphics.RectF
import android.hardware.display.DisplayManager
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.util.SparseIntArray
import android.view.Display
import android.view.Gravity
import android.view.KeyEvent
import android.view.View
import android.view.WindowInsets
import android.view.WindowInsetsController
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.TextView
import ru.playsoftware.j2meloader.config.ProfileModel
import java.io.File
import javax.microedition.lcdui.Displayable
import javax.microedition.shell.MicroActivity
import javax.microedition.shell.MicroLoader
import javax.microedition.shell.MidletThread
import kotlin.concurrent.thread

/**
 * Plays Java games for phones (J2ME). They run as programs of the phone itself, in a process of their own, on the library in the
 * j2me module; this puts a phone around their screen ([PhoneView]).
 */
class MidletActivity : MicroActivity() {
    private val ui = Handler(Looper.getMainLooper())
    private lateinit var prefs: SharedPreferences
    private lateinit var jar: File
    private lateinit var about: Map<String, String>
    private lateinit var phone: PhoneView
    private lateinit var root: FrameLayout
    private var note: TextView? = null
    private var name = ""
    private var size = 240 to 320
    private var loader: MicroLoader? = null

    private fun key(k: String) = "$k/${jar.name}"

    override fun onCreate(state: Bundle?) {
        setTheme(androidx.appcompat.R.style.Theme_AppCompat_NoActionBar)
        super.onCreate(state)
        // the library runs one game in a process: a second time (the system remade the screen, say) needs a new one
        if (used) { again = true; startActivity(Intent(this, MidletAgain::class.java).putExtras(intent)); finish(); return }
        prefs = getSharedPreferences("j2me", MODE_PRIVATE)
        jar = File(intent.getStringExtra("cart") ?: ""); if (!jar.isFile) { finish(); return }
        used = true
        about = J2me.about(jar); name = about["MIDlet-Name"] ?: jar.nameWithoutExtension
        size = prefs.getString(key("size"), null)?.split('x')?.mapNotNull { it.toIntOrNull() }?.takeIf { it.size == 2 }?.let { it[0] to it[1] } ?: J2me.screen(jar.nameWithoutExtension, about)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        phone = PhoneView(this, screenView(), size.first, size.second).apply {
            label = name; numbers = prefs.getBoolean(key("numbers"), false)
            onKey = { k, d -> press(k, d) }; onRepeat = { k -> canvas()?.postKeyRepeated(k) }; onMenu = { menu() }
            placeOf = { wide -> place(wide) }
        }
        root = FrameLayout(this).apply { setBackgroundColor(0xFF0D0E11.toInt()); addView(phone) }
        root.setOnApplyWindowInsetsListener { v, i -> val c = i.displayCutout; v.setPadding(c?.safeInsetLeft ?: 0, c?.safeInsetTop ?: 0, c?.safeInsetRight ?: 0, c?.safeInsetBottom ?: 0); i }
        setContentView(root)
        bars()
        prepare()
    }

    @Suppress("DEPRECATION")
    private fun bars() {
        window.attributes = window.attributes.apply { if (android.os.Build.VERSION.SDK_INT >= 28) layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES }
        if (android.os.Build.VERSION.SDK_INT >= 30) { window.setDecorFitsSystemWindows(false); window.insetsController?.apply { systemBarsBehavior = WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE; hide(WindowInsets.Type.systemBars()) } }
        else window.decorView.systemUiVisibility = View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY or View.SYSTEM_UI_FLAG_FULLSCREEN or View.SYSTEM_UI_FLAG_HIDE_NAVIGATION or View.SYSTEM_UI_FLAG_LAYOUT_STABLE or View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN or View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
    }
    override fun onWindowFocusChanged(on: Boolean) { super.onWindowFocusChanged(on); if (on && ::root.isInitialized) bars() else if (!on && ::phone.isInitialized) phone.letGo() }

    // ---- starting ----
    private fun say(s: String?) {
        note?.let { root.removeView(it); note = null }; if (s == null) return
        note = TextView(this).apply { text = s; textSize = 17f; setTextColor(0xFFE9ECF5.toInt()); gravity = Gravity.CENTER; setPadding(60, 60, 60, 60); setBackgroundColor(0xD0101218.toInt()) }
        root.addView(note, FrameLayout.LayoutParams(-1, -2, Gravity.CENTER))
    }

    private fun prepare() {
        val home = File(filesDir, "j2me"); val dir = J2me.folder(home, jar)
        if (!J2me.isReady(dir, jar)) say("Getting $name ready.\nOnly the first start takes this long.")
        thread {
            val bad = runCatching { if (!J2me.isReady(dir, jar)) J2me.make(dir, jar) }.exceptionOrNull()
            ui.post {
                if (isFinishing || isDestroyed) return@post
                say(null)
                if (bad != null) { failed("The game couldn't be made ready: ${bad.message}"); return@post }
                begin(dir)
            }
        }
    }

    private fun begin(dir: File) {
        val p = ProfileModel(dir).apply {
            screenWidth = size.first; screenHeight = size.second; screenBackgroundColor = 0
            screenScaleType = 2; screenGravity = 2; screenScaleRatio = 100 // the screen has the game's shape already, or the player's
            screenFilter = prefs.getBoolean(key("smooth"), false); touchInput = prefs.getBoolean(key("touch"), true); showKeyboard = false; showFps = false
            graphicsMode = drawing; fpsLimit = prefs.getInt(key("fps"), 0); forceFullscreen = false; keyCodesLayout = prefs.getInt(key("make"), 0)
            val s = minOf(size.first, size.second) // letters for the size of the screen, as phones had them
            fontSizeSmall = (if (s <= 130) 10 else if (s <= 180) 13 else 16) * maxOf(240, s) / 240; fontSizeMedium = (if (s <= 130) 12 else if (s <= 180) 15 else 19) * maxOf(240, s) / 240; fontSizeLarge = (if (s <= 130) 14 else if (s <= 180) 19 else 23) * maxOf(240, s) / 240
            keyMappings = SparseIntArray().apply {
                for ((a, j) in listOf(KeyEvent.KEYCODE_BUTTON_A to PhoneView.OK, KeyEvent.KEYCODE_BUTTON_B to 48, KeyEvent.KEYCODE_BUTTON_X to 55, KeyEvent.KEYCODE_BUTTON_Y to 57, KeyEvent.KEYCODE_BUTTON_L1 to PhoneView.SOFT1, KeyEvent.KEYCODE_BUTTON_R1 to PhoneView.SOFT2,
                    KeyEvent.KEYCODE_BUTTON_L2 to 49, KeyEvent.KEYCODE_BUTTON_R2 to 51, KeyEvent.KEYCODE_BUTTON_SELECT to 42, KeyEvent.KEYCODE_BUTTON_START to 35, KeyEvent.KEYCODE_DPAD_CENTER to PhoneView.OK, KeyEvent.KEYCODE_SPACE to PhoneView.OK,
                    KeyEvent.KEYCODE_F1 to PhoneView.SOFT1, KeyEvent.KEYCODE_F2 to PhoneView.SOFT2)) put(a, j)
                for (n in 0..9) put(KeyEvent.KEYCODE_NUMPAD_0 + n, 48 + n)
            }
        }
        val l = MicroLoader(this, dir, p); loader = l
        try {
            l.init(); l.applyConfiguration()
            val m = l.loadMIDletList()
            when {
                m.isEmpty() -> failed("There is no game in this file.")
                m.size == 1 -> startMidlet(l, m.keys.first())
                else -> AlertDialog.Builder(this).setTitle(name).setItems(m.values.toTypedArray()) { _, i -> startMidlet(l, m.keys.elementAt(i)) }.setOnCancelListener { finish() }.show()
            }
        } catch (e: Throwable) { failed(e.toString()) }
    }

    private fun failed(why: String) { if (!isFinishing) AlertDialog.Builder(this).setTitle(name).setMessage(why).setPositiveButton("Leave") { _, _ -> finish() }.setCancelable(false).show() }

    // ---- the game's keys ----
    private fun canvas() = current as? javax.microedition.lcdui.Canvas
    private fun press(k: Int, down: Boolean) {
        canvas()?.let { if (down) it.postKeyPressed(k) else it.postKeyReleased(k); return }
        // the game shows a list or a form, which are Android's: the pad walks through them
        if (k == PhoneView.SOFT1 || k == PhoneView.SOFT2) {
            if (down) binding.displayableContainer.findViewById<View>(if (k == PhoneView.SOFT1) ru.playsoftware.j2meloader.R.id.left_button else ru.playsoftware.j2meloader.R.id.right_button)?.takeIf { it.visibility == View.VISIBLE }?.performClick(); return
        }
        (current as? javax.microedition.lcdui.List)?.let { l ->
            val v = find(binding.displayableContainer) { it is android.widget.ListView } as? android.widget.ListView; val n = l.size()
            val at = if (l.selectedIndex >= 0) l.selectedIndex else marked.coerceIn(0, maxOf(0, n - 1))
            if (v != null && n > 0 && k in intArrayOf(PhoneView.UP, PhoneView.DOWN, PhoneView.OK)) {
                if (!down) return
                if (k == PhoneView.OK) v.performItemClick(v.getChildAt(at - v.firstVisiblePosition), at, v.adapter.getItemId(at))
                else { val to = (at + (if (k == PhoneView.UP) -1 else 1) + n) % n; if (l.selectedIndex >= 0) l.setSelectedIndex(to, true) else marked = to; if (v.isInTouchMode) v.requestFocusFromTouch(); v.setSelection(to) }
                return
            }
        }
        val a = when (k) { PhoneView.UP -> KeyEvent.KEYCODE_DPAD_UP; PhoneView.DOWN -> KeyEvent.KEYCODE_DPAD_DOWN; PhoneView.LEFT -> KeyEvent.KEYCODE_DPAD_LEFT; PhoneView.RIGHT -> KeyEvent.KEYCODE_DPAD_RIGHT; PhoneView.OK -> KeyEvent.KEYCODE_DPAD_CENTER
            PhoneView.CLEAR -> KeyEvent.KEYCODE_DEL; in 48..57 -> KeyEvent.KEYCODE_0 + k - 48; 42 -> KeyEvent.KEYCODE_STAR; 35 -> KeyEvent.KEYCODE_POUND; else -> return }
        if (down && currentFocus == null) binding.displayableContainer.requestFocus()
        dispatchKeyEvent(KeyEvent(if (down) KeyEvent.ACTION_DOWN else KeyEvent.ACTION_UP, a))
    }
    /** the place in a list of ticks, which has no selected line */
    private var marked = 0
    private fun find(v: View, want: (View) -> Boolean): View? = if (want(v)) v else if (v is android.view.ViewGroup) (0 until v.childCount).firstNotNullOfOrNull { find(v.getChildAt(it), want) } else null
    override fun onShown(d: Displayable?) { phone.label = d?.title?.takeIf { it.isNotBlank() && d !is javax.microedition.lcdui.Canvas } ?: name }
    override fun getAppName() = name
    override fun showExitConfirmation() = ui.post { leave() }.let {}

    // ---- menu ----
    private fun menu() {
        phone.letGo()
        val items = ArrayList<Pair<String, () -> Unit>>()
        items += "Screen of the phone: ${size.first} x ${size.second} (change, starts again)" to { sizes() }
        items += "Move or resize the picture..." to { resize() }
        items += (if (phone.numbers) "The pad presses 2 4 6 8 (tap for the arrows)" else "The pad presses the arrows (tap for 2 4 6 8 and 1 3 7 9)") to { phone.numbers = !phone.numbers; pads?.second?.numbers = phone.numbers; put("numbers", phone.numbers); phone.invalidate(); pads?.second?.invalidate() }
        val make = prefs.getInt(key("make"), 0)
        items += "Make of phone, if keys do nothing: ${MAKES[make]} (tap for ${MAKES[(make + 1) % 3]}, starts again)" to { prefs.edit().putInt(key("make"), (make + 1) % 3).commit(); restart() }
        if (pads == null) { val bare = prefs.getBoolean(key("bare"), false)
            items += (if (bare) "Show the phone's keys" else "Hide the phone's keys (for games played by touch or with a gamepad)") to { put("bare", !bare); phone.keysElsewhere = !bare } }
        val touch = prefs.getBoolean(key("touch"), true)
        items += (if (touch) "Touch on the screen: on (switch off, starts again)" else "Touch on the screen: off (switch on, starts again)") to { prefs.edit().putBoolean(key("touch"), !touch).commit(); restart() }
        val smooth = prefs.getBoolean(key("smooth"), false)
        items += (if (smooth) "Picture: smooth (tap for sharp, starts again)" else "Picture: sharp (tap for smooth, starts again)") to { prefs.edit().putBoolean(key("smooth"), !smooth).commit(); restart() }
        val fps = prefs.getInt(key("fps"), 0); val next = SPEEDS[(SPEEDS.indexOf(fps) + 1) % SPEEDS.size]
        items += "Too fast? Pictures a second: ${if (fps == 0) "no limit" else "$fps"} (tap for ${if (next == 0) "no limit" else "$next"})" to { prefs.edit().putInt(key("fps"), next).apply(); javax.microedition.lcdui.Canvas.setLimitFps(next) }
        if (other() != null) items += (if (prefs.getBoolean("dual", true)) "Second screen: the keys (tap to switch off)" else "Second screen: off (tap for the keys there)") to { prefs.edit().putBoolean("dual", !prefs.getBoolean("dual", true)).apply(); dual() }
        items += "About this game" to { AlertDialog.Builder(this).setTitle(name).setMessage(listOf("MIDlet-Vendor", "MIDlet-Version", "MIDlet-Description").mapNotNull { about[it] }.joinToString("\n")).setPositiveButton("OK", null).show() }
        items += "Start again" to { restart() }
        items += "Leave" to { leave() }
        AlertDialog.Builder(this).setTitle(name).setItems(items.map { it.first }.toTypedArray()) { _, i -> items[i].second() }.show()
    }
    private fun put(k: String, v: Boolean) = prefs.edit().putBoolean(key(k), v).apply()
    private fun sizes() {
        AlertDialog.Builder(this).setTitle("Screen of the phone").setItems(SIZES.map { "${it.first} x ${it.second}" }.toTypedArray()) { _, i -> prefs.edit().putString(key("size"), "${SIZES[i].first}x${SIZES[i].second}").commit(); restart() }.show()
    }
    /** One game in a process: this one goes and the next takes over. */
    private fun restart() { again = true; startActivity(Intent(this, MidletAgain::class.java).putExtras(intent)); finish() }
    private var again = false
    private fun leave() { AlertDialog.Builder(this).setMessage("Leave $name? What it saved itself is kept.").setPositiveButton("Leave") { _, _ -> finish() }.setNegativeButton("Stay", null).show() }

    // ---- the picture's place ----
    private fun place(wide: Boolean): RectF? = prefs.getString("place_" + (if (wide) "wide" else "tall") + (if (phone.keysElsewhere) "2" else ""), null)?.split(' ')?.mapNotNull { it.toFloatOrNull() }?.takeIf { it.size == 4 && it[2] > it[0] && it[3] > it[1] }?.let { RectF(it[0], it[1], it[2], it[3]) }
    private fun resize() {
        val ed = ScreenEditor(this, phone, prefs.getBoolean("shape", true)); ed.onKeepShape = { prefs.edit().putBoolean("shape", it).apply() }
        ed.onPlace = { r -> val k = "place_" + (if (phone.width > phone.height) "wide" else "tall") + (if (phone.keysElsewhere) "2" else ""); prefs.edit().apply { if (r == null) remove(k) else putString(k, "${r.left} ${r.top} ${r.right} ${r.bottom}") }.apply(); phone.placeChanged() }
        ed.onDone = { root.removeView(ed) }
        root.addView(ed, FrameLayout.LayoutParams(-1, -1))
    }

    // ---- a second screen: the game here, the keys there ----
    private var pads: Pair<Presentation, PhoneView>? = null
    private val dm by lazy { getSystemService(DisplayManager::class.java) }
    private val displays = object : DisplayManager.DisplayListener { override fun onDisplayAdded(id: Int) = dual(); override fun onDisplayRemoved(id: Int) = dual(); override fun onDisplayChanged(id: Int) {} }
    private var started = false
    private fun other(): Display? { @Suppress("DEPRECATION") val here = windowManager.defaultDisplay.displayId; return dm.getDisplays(DisplayManager.DISPLAY_CATEGORY_PRESENTATION).firstOrNull { it.displayId != here && it.isValid } }
    override fun onStart() { super.onStart(); if (!::root.isInitialized) return; started = true; dm.registerDisplayListener(displays, ui); dual() }
    override fun onStop() { started = false; if (::root.isInitialized) { dm.unregisterDisplayListener(displays); dual() }; super.onStop() }
    private fun dual() {
        val d = if (started && prefs.getBoolean("dual", true)) other() else null
        if (d?.displayId == pads?.first?.display?.displayId) return
        pads?.let { pads = null; it.first.dismiss() }
        if (d != null) {
            val p = Presentation(this, d)
            val v = PhoneView(p.context, null, 3, 4).apply { label = name; numbers = phone.numbers; onKey = { k, b -> press(k, b) }; onRepeat = { k -> canvas()?.postKeyRepeated(k) }; onMenu = { menu() } }
            p.window?.addFlags(WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON); p.setContentView(v)
            try { p.show(); pads = p to v } catch (e: WindowManager.InvalidDisplayException) { pads = null }
        }
        phone.keysElsewhere = pads != null || prefs.getBoolean(key("bare"), false)
    }

    @Deprecated("Deprecated in Java") override fun onBackPressed() = menu()
    override fun onDestroy() {
        if (!::root.isInitialized) { super.onDestroy(); ui.postDelayed({ android.os.Process.killProcess(android.os.Process.myPid()) }, 50); return }
        pads?.first?.dismiss(); pads = null
        super.onDestroy()
        // (the library gives the game a second to finish)
        if (loader == null || again) ui.postDelayed({ android.os.Process.killProcess(android.os.Process.myPid()) }, if (again) 300 else 50)
    }

    companion object {
        private var used = false
        /** OpenGL; tests have none */
        var drawing = 1
        private val MAKES = listOf("Nokia and Sony Ericsson", "Siemens", "Motorola")
        private val SPEEDS = listOf(0, 60, 30, 20, 15, 10)
        private val SIZES = listOf(240 to 320, 176 to 220, 176 to 208, 128 to 160, 128 to 128, 132 to 176, 240 to 400, 320 to 240, 352 to 416, 360 to 640, 640 to 360, 480 to 800, 320 to 480)
    }
}

/** Waits in the app's own process until the last game's is gone, and starts the next. */
class MidletAgain : Activity() {
    override fun onCreate(state: Bundle?) {
        super.onCreate(state)
        Handler(Looper.getMainLooper()).postDelayed({ startActivity(Intent(this, MidletActivity::class.java).putExtras(intent)); finish() }, 1300)
    }
}
