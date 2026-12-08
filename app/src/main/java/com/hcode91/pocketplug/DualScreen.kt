package com.hcode91.pocketplug

import android.app.Activity
import android.app.Presentation
import android.content.pm.ActivityInfo
import android.hardware.display.DisplayManager
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.Display
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.View
import android.view.WindowInsets
import android.view.WindowInsetsController
import android.view.WindowManager

/**
 * Dual-screen mode for devices with a second display (Retroid Pocket Duo, AYN Thor, an
 * external monitor...): the TV stays on the activity's screen, filling it, and the
 * controller moves to the other screen.
 *
 * Works on the TV + controller layouts ([StackLayout] with the [TvView] in it): the
 * controller views are taken out of the stack and shown in a [Presentation] on the
 * other display, and put back when that display goes away, the setting is turned off
 * or the activity stops.
 */
class DualScreen(
    private val activity: Activity,
    private val tv: View,
    private val stack: StackLayout,
    private val bgColor: Int,
) {
    companion object {
        const val PREF = "dual_screen"
        /** the other way round: the TV on the second screen, the controller here (a TV or monitor, or a screen you can't touch) */
        const val SWAP = "dual_swap"
    }

    private val dm = activity.getSystemService(DisplayManager::class.java)
    private val prefs get() = activity.getSharedPreferences("settings", Activity.MODE_PRIVATE)
    private val original = stack.entries()
    private var presentation: PadPresentation? = null
    private var savedOrientation: Int? = null
    private var started = false

    /** The user's setting (on by default). */
    var enabled: Boolean
        get() = prefs.getBoolean(PREF, true)
        set(v) { prefs.edit().putBoolean(PREF, v).apply(); update() }

    /** The TV on the second screen and the controller here, instead of the other way round. */
    var swapped: Boolean
        get() = prefs.getBoolean(SWAP, false)
        set(v) { prefs.edit().putBoolean(SWAP, v).apply(); detach(); update() }
    private var attachedSwapped = false

    /** A second screen is there, so the setting means something. */
    val available get() = otherDisplay() != null
    val active get() = presentation != null

    private val listener = object : DisplayManager.DisplayListener {
        override fun onDisplayAdded(id: Int) = update()
        override fun onDisplayRemoved(id: Int) = update()
        override fun onDisplayChanged(id: Int) = update()
    }

    fun start() {
        started = true
        dm.registerDisplayListener(listener, Handler(Looper.getMainLooper()))
        update()
    }

    fun stop() {
        started = false
        dm.unregisterDisplayListener(listener)
        update()
    }

    @Suppress("DEPRECATION")
    private fun hereId(): Int = activity.windowManager.defaultDisplay.displayId

    /** Prefers displays meant for presentations (the Duo's bottom screen is one). */
    private fun otherDisplay(): Display? {
        val here = hereId()
        val usable = { d: Display -> d.displayId != here && d.isValid }
        return dm.getDisplays(DisplayManager.DISPLAY_CATEGORY_PRESENTATION).firstOrNull(usable)
            ?: dm.displays.firstOrNull(usable)
    }

    private fun update() {
        val target = if (started && enabled && original.size > 1) otherDisplay() else null
        val p = presentation
        if (p != null && p.display.displayId == target?.displayId && p.isShowing && attachedSwapped == swapped) return
        if (p != null) detach()
        if (target != null) attach(target)
    }

    private fun attach(d: Display) {
        val tvRatio = original.firstOrNull { it.first === tv }?.second ?: return
        attachedSwapped = swapped
        if (attachedSwapped) { attachSwapped(d); return }
        stack.clear()
        stack.add(tv, tvRatio)
        // no background on the stack itself: FillToContent finds the controller by what is drawn
        val pads = StackLayout(activity, keepShape = true)
        for ((v, r) in original) if (v !== tv) pads.add(v, r)
        val p = PadPresentation(activity, d, FillToContent(activity, pads, bgColor).apply { setBackgroundColor(bgColor) }, bgColor)
        p.setOnDismissListener { if (presentation === p) { presentation = null; restore() } }
        presentation = p
        try {
            p.show()
        } catch (e: WindowManager.InvalidDisplayException) {
            android.util.Log.w("PocketPlug", "dual screen: can't show on display ${d.displayId}", e)
            presentation = null
            pads.clear()
            restore()
            return
        }
        if (savedOrientation == null) savedOrientation = activity.requestedOrientation
        // the TV alone suits a landscape screen
        activity.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
    }

    /** The TV alone on the second screen; the controller stays here, in the stack. */
    private fun attachSwapped(d: Display) {
        stack.clear()
        for ((v, r) in original) if (v !== tv) stack.add(v, r)
        val holder = android.widget.FrameLayout(activity).apply { setBackgroundColor(android.graphics.Color.BLACK) }
        holder.addView(tv, android.widget.FrameLayout.LayoutParams(android.widget.FrameLayout.LayoutParams.MATCH_PARENT, android.widget.FrameLayout.LayoutParams.MATCH_PARENT))
        val p = PadPresentation(activity, d, holder, android.graphics.Color.BLACK)
        p.setOnDismissListener { if (presentation === p) { presentation = null; restore() } }
        presentation = p
        try {
            p.show()
        } catch (e: WindowManager.InvalidDisplayException) {
            android.util.Log.w("PocketPlug", "dual screen: can't show on display ${d.displayId}", e)
            presentation = null
            holder.removeAllViews()
            restore()
        }
    }

    private fun detach() {
        val p = presentation ?: return
        presentation = null
        p.dismiss()
        restore()
    }

    /** Everything back in the single-screen stack, in the original order. */
    private fun restore() {
        presentation?.let { return }
        for ((v, _) in original) (v.parent as? android.view.ViewGroup)?.removeView(v)
        stack.clear()
        for ((v, r) in original) stack.add(v, r)
        savedOrientation?.let { activity.requestedOrientation = it }
        savedOrientation = null
    }

    /**
     * The controller screen. It never takes focus, so gamepad buttons keep going to the
     * activity; anything that still lands here is handed over to it.
     */
    private class PadPresentation(private val owner: Activity, display: Display, private val content: View, private val bgColor: Int) :
        Presentation(owner, display) {

        override fun onCreate(savedInstanceState: Bundle?) {
            super.onCreate(savedInstanceState)
            setContentView(content)
            window?.let { w ->
                w.addFlags(WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                // fill the whole screen, under where the navigation bar would be
                w.setBackgroundDrawable(android.graphics.drawable.ColorDrawable(bgColor))
                if (android.os.Build.VERSION.SDK_INT >= 30) w.setDecorFitsSystemWindows(false)
            }
        }

        override fun onStart() {
            super.onStart()
            if (android.os.Build.VERSION.SDK_INT >= 30) window?.insetsController?.let {
                it.hide(WindowInsets.Type.systemBars())
                it.systemBarsBehavior = WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            }
        }

        override fun dispatchKeyEvent(event: KeyEvent): Boolean = owner.dispatchKeyEvent(event)
        override fun dispatchGenericMotionEvent(ev: MotionEvent): Boolean = owner.dispatchGenericMotionEvent(ev)
    }
}
