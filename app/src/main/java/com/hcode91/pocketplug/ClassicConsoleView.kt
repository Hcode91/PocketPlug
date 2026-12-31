package com.hcode91.pocketplug

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.*
import android.view.HapticFeedbackConstants
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.View
import kotlin.math.abs
import kotlin.math.hypot

/**
 * Three consoles without names or logos: [master] the flat black one of 1986 with the red lines, whose PAUSE is on the console, and the two of
 * 1985 and 1988 after the user's photos: [genesis] the black one with its round lid
 * and the six-button pad, otherwise the grey one with the flap, its red light and the square pad with two red buttons. Upright a television stands over the console, whose slot tells
 * the game (tap: menu) and whose RESET works, with the pad under it; sideways the picture is between the halves of the pad.
 *
 * Bits: the grey one's up, down, left, right, B, A, SELECT, START; the black one's up, down, left, right, A, B, C, X, Y, Z, START, MODE;
 * the flat one's up, down, left, right, 1, 2, PAUSE, RESET (cores/nes/nes.h, cores/genesis/genesis.h, cores/gamegear/gamegear.h).
 */
@SuppressLint("ViewConstructor", "ClickableViewAccessibility")
class ClassicConsoleView(ctx: Context, private val genesis: Boolean, private val fw: Int, private val fh: Int, private val master: Boolean = false) : View(ctx), SkinPicture {
    var onInput: ((Int) -> Unit)? = null
    var onMenu: (() -> Unit)? = null
    var onReset: (() -> Unit)? = null
    /** the light gun or paddle: -1 to 1 over the picture, touching; x = 4 when let go */
    var onAim: ((Float, Float) -> Unit)? = null
    @Volatile var aiming = false
    var label: String? = null
        set(v) { field = v; postInvalidate() }
    /** the pad with X, Y, Z and MODE */
    var six = true
        set(v) { field = v; if (width > 0) { place(); invalidate() } }
    var externalMask = 0
        set(v) { if (v != field) { field = v; postInvalidate() } }

    companion object {
        const val UP = 1; const val DOWN = 2; const val LEFT = 4; const val RIGHT = 8
        /** a gamepad's button as a bit */
        fun keyBit(genesis: Boolean, code: Int, master: Boolean = false): Int = if (master) when (code) {
            KeyEvent.KEYCODE_DPAD_UP -> UP; KeyEvent.KEYCODE_DPAD_DOWN -> DOWN; KeyEvent.KEYCODE_DPAD_LEFT -> LEFT; KeyEvent.KEYCODE_DPAD_RIGHT -> RIGHT
            KeyEvent.KEYCODE_BUTTON_START, KeyEvent.KEYCODE_ENTER, KeyEvent.KEYCODE_BUTTON_SELECT -> 0x40
            KeyEvent.KEYCODE_BUTTON_A, KeyEvent.KEYCODE_BUTTON_X, KeyEvent.KEYCODE_Z -> 0x10
            KeyEvent.KEYCODE_BUTTON_B, KeyEvent.KEYCODE_BUTTON_Y, KeyEvent.KEYCODE_X -> 0x20
            else -> 0
        } else when (code) {
            KeyEvent.KEYCODE_DPAD_UP -> UP; KeyEvent.KEYCODE_DPAD_DOWN -> DOWN; KeyEvent.KEYCODE_DPAD_LEFT -> LEFT; KeyEvent.KEYCODE_DPAD_RIGHT -> RIGHT
            KeyEvent.KEYCODE_BUTTON_START, KeyEvent.KEYCODE_ENTER -> if (genesis) 0x400 else 0x80
            KeyEvent.KEYCODE_BUTTON_SELECT, KeyEvent.KEYCODE_TAB -> if (genesis) 0x800 else 0x40
            // the black pad's lower row lies under X, A, B as A, B, C; its upper row on L1, Y, R1
            KeyEvent.KEYCODE_BUTTON_X, KeyEvent.KEYCODE_Z -> 0x10
            KeyEvent.KEYCODE_BUTTON_A, KeyEvent.KEYCODE_X -> 0x20
            KeyEvent.KEYCODE_BUTTON_B, KeyEvent.KEYCODE_C -> if (genesis) 0x40 else 0x10
            KeyEvent.KEYCODE_BUTTON_L1, KeyEvent.KEYCODE_A -> if (genesis) 0x80 else 0
            KeyEvent.KEYCODE_BUTTON_Y, KeyEvent.KEYCODE_S -> if (genesis) 0x100 else 0x20
            KeyEvent.KEYCODE_BUTTON_R1, KeyEvent.KEYCODE_D -> if (genesis) 0x200 else 0
            else -> 0
        }
    }

    private class B(val name: String, val bit: Int, val pill: Boolean = false) { var x = 0f; var y = 0f; var r = 0f }
    private val buttons = if (genesis) listOf(B("A", 0x10), B("B", 0x20), B("C", 0x40), B("X", 0x80), B("Y", 0x100), B("Z", 0x200), B("START", 0x400, true), B("MODE", 0x800, true))
        else if (master) listOf(B("1", 0x10), B("2", 0x20), B("PAUSE", 0x40, true))
        else listOf(B("B", 0x10), B("A", 0x20), B("SELECT", 0x40, true), B("START", 0x80, true))

    private fun c(v: Long) = v.toInt()
    private val frame = Bitmap.createBitmap(fw, fh, Bitmap.Config.ARGB_8888); private val px = IntArray(fw * fh)
    private var pw = if (genesis) 320 else 256; private var ph = 224
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG); private val smooth = Paint(Paint.FILTER_BITMAP_FLAG)
    private val line = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    private val text = Paint(Paint.ANTI_ALIAS_FLAG).apply { textAlign = Paint.Align.CENTER; typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD) }
    private val tv = RectF(); private val screen = RectF(); private val box = RectF(); private val reset = RectF(); private val pause = RectF(); private val pad = RectF()
    private var dx = 0f; private var dy = 0f; private var dr = 0f; private var tall = true
    private val held = HashMap<Int, Int>(); private var mask = 0; private var gun = -1

    fun updateFrame(f: IntArray, w: Int, h: Int) { if (f.size < px.size || w !in 1..fw || h !in 1..fh) return; System.arraycopy(f, 0, px, 0, h * fw); pw = w; ph = h; postInvalidate() }

    override fun onSizeChanged(w: Int, h: Int, ow: Int, oh: Int) { held.clear(); update(); place() }

    private fun put(i: Int, x: Float, y: Float, r: Float) { buttons[i].x = x; buttons[i].y = y; buttons[i].r = r }

    private fun place() {
        val w = width.toFloat(); val h = height.toFloat(); val g = minOf(w, h) * 0.012f
        for (b in buttons) b.r = 0f
        tall = h > w * 1.15f
        if (tall) {
            val e = g * 1.6f; val sw = minOf(w - 2 * g - 2 * e, h * 0.42f / 0.75f); val sh = sw * 0.75f
            screen.set(w / 2 - sw / 2, g + e, w / 2 + sw / 2, g + e + sh); tv.set(screen.left - e, g, screen.right + e, screen.bottom + e * 1.4f)
            val bh = minOf(w * 0.3f, h * 0.13f)
            box.set(w * 0.06f, tv.bottom + g, w * 0.94f, tv.bottom + g + bh)
            val room = h - box.bottom - g * 2
            val ph = minOf(room, w * (if (genesis) 0.66f else 0.56f)); val top = box.bottom + g + (room - ph) / 2
            pad.set(w * 0.012f, top, w * 0.988f, top + ph)
            placePad(pad.left, pad.width(), pad.top, ph)
        } else {
            val sh = minOf(h * 0.86f, w * (if (w > h * 1.5f) 0.6f else 0.5f) * 0.75f); val sw = sh / 0.75f; val e = g * 1.3f
            screen.set(w / 2 - sw / 2, g + e, w / 2 + sw / 2, g + e + sh); tv.set(screen.left - e, g, screen.right + e, screen.bottom + e)
            box.set(tv.left, tv.bottom + g * 0.8f, tv.right, minOf(h - g * 0.6f, tv.bottom + g + h * 0.12f)); pad.setEmpty()
            val s = tv.left
            dr = minOf(s * 0.42f, h * 0.27f); dx = s * 0.5f; dy = h * 0.55f
            fun x(f: Float) = tv.right + s * f
            if (genesis) {
                val r = minOf(s * 0.145f, h * 0.105f)
                put(0, x(0.2f), h * 0.66f, r); put(1, x(0.5f), h * 0.58f, r); put(2, x(0.8f), h * 0.5f, r)
                if (six) { put(3, x(0.16f), h * 0.4f, r * 0.8f); put(4, x(0.44f), h * 0.32f, r * 0.8f); put(5, x(0.72f), h * 0.24f, r * 0.8f); put(7, s * 0.5f, h * 0.12f, minOf(s * 0.16f, h * 0.05f)) }
                put(6, x(0.5f), h * 0.88f, minOf(s * 0.19f, h * 0.055f))
            } else {
                val r = minOf(s * 0.2f, h * 0.15f)
                put(0, x(0.27f), h * 0.6f, r); put(1, x(0.74f), h * 0.6f, r)
                if (master) put(2, x(0.5f), h * 0.9f, minOf(s * 0.19f, h * 0.055f))
                else { put(2, s * 0.5f, h * 0.9f, minOf(s * 0.19f, h * 0.055f)) }
                if (!master) put(3, x(0.5f), h * 0.9f, minOf(s * 0.19f, h * 0.055f))
            }
        }
        if (genesis) reset.set(box.right - box.width() * 0.25f, box.top + box.height() * 0.66f, box.right - box.width() * 0.07f, box.top + box.height() * 0.84f)
        else if (master) {
            reset.set(box.right - box.width() * 0.19f, box.top + box.height() * 0.6f, box.right - box.width() * 0.05f, box.top + box.height() * 0.84f)
            pause.set(reset.left - box.width() * 0.17f, reset.top, reset.left - box.width() * 0.03f, reset.bottom)
        }
        else reset.set(box.left + box.width() * 0.2f, box.top + box.height() * 0.64f, box.left + box.width() * 0.33f, box.top + box.height() * 0.84f)
    }

    private fun placePad(l: Float, w: Float, t: Float, h: Float) {
        if (genesis) {
            dr = minOf(w * 0.17f, h * 0.31f); dx = l + w * 0.235f; dy = t + h * 0.47f
            val r = minOf(w * 0.066f, h * 0.115f)
            put(0, l + w * 0.64f, t + h * 0.66f, r); put(1, l + w * 0.775f, t + h * 0.575f, r); put(2, l + w * 0.91f, t + h * 0.49f, r)
            if (six) { put(3, l + w * 0.6f, t + h * 0.38f, r * 0.78f); put(4, l + w * 0.725f, t + h * 0.29f, r * 0.78f); put(5, l + w * 0.85f, t + h * 0.2f, r * 0.78f); put(7, l + w * 0.47f, t + h * 0.24f, r * 0.78f) }
            put(6, l + w * 0.47f, t + h * 0.46f, r * 0.85f)
        } else if (master) {
            dr = minOf(w * 0.165f, h * 0.34f); dx = l + w * 0.215f; dy = t + h * 0.52f
            val r = minOf(w * 0.085f, h * 0.17f)
            put(0, l + w * 0.66f, t + h * 0.6f, r); put(1, l + w * 0.87f, t + h * 0.6f, r)
        } else {
            dr = minOf(w * 0.17f, h * 0.36f); dx = l + w * 0.2f; dy = t + h * 0.56f
            val r = minOf(w * 0.075f, h * 0.15f)
            put(0, l + w * 0.725f, t + h * 0.68f, r); put(1, l + w * 0.895f, t + h * 0.68f, r)
            put(2, l + w * 0.435f, t + h * 0.73f, r * 0.45f); put(3, l + w * 0.565f, t + h * 0.73f, r * 0.45f)
        }
    }

    // ---- drawing ----
    private fun slab(cv: Canvas, r: RectF, rad: Float, a: Int, b: Int) {
        paint.color = Color.BLACK; paint.shader = LinearGradient(0f, r.top, 0f, r.bottom, a, b, Shader.TileMode.CLAMP); cv.drawRoundRect(r, rad, rad, paint); paint.shader = null
    }
    private fun fit(cv: Canvas, s: String, x: Float, y: Float, w: Float, size: Float) {
        text.textSize = size; var t = s
        while (t.length > 5 && text.measureText(t) > w * 1.5f) t = t.dropLast(2) + "…"
        val m = text.measureText(t); if (m > w) text.textSize *= w / m
        cv.drawText(t, x, y + text.textSize * 0.36f, text)
    }

    override fun onDraw(cv: Canvas) {
        if (width == 0) return
        backdrop(cv, if (genesis || master) c(0xFF2A2D33) else c(0xFF55504A))
        val m = minOf(width, height).toFloat()
        slab(cv, tv, m * 0.025f, c(0xFF2B2D30), c(0xFF17181A))
        paint.color = Color.BLACK; cv.drawRoundRect(screen, m * 0.008f, m * 0.008f, paint)
        frame.setPixels(px, 0, fw, 0, 0, pw, ph)
        cv.drawBitmap(frame, Rect(0, 0, pw, ph), screen, smooth)
        if (genesis) blackBox(cv) else if (master) flatBox(cv) else greyBox(cv)
        if (!pad.isEmpty) if (genesis) blackPad(cv) else if (master) flatPad(cv) else greyPad(cv)
        cross(cv)
        val on = mask or externalMask
        for (b in buttons) if (b.r > 0) button(cv, b, on and b.bit != 0)
    }

    private fun greyBox(cv: Canvas) {
        val w = box.width(); val h = box.height(); val low = box.top + h * 0.56f
        // the lower half goes in towards its foot
        paint.color = c(0xFF8E8B8C)
        cv.drawPath(Path().apply { moveTo(box.left, low); lineTo(box.right, low); lineTo(box.right - w * 0.035f, box.bottom); lineTo(box.left + w * 0.035f, box.bottom); close() }, paint)
        slab(cv, RectF(box.left, box.top, box.right, low), h * 0.03f, c(0xFFE6E1D3), c(0xFFD0CABB))
        // the black band and its ribs
        val b = RectF(box.right - w * 0.24f, box.top, box.right - w * 0.1f, low)
        paint.color = c(0xFF2A292C); cv.drawRect(b, paint)
        line.color = c(0xFF4A494D); line.strokeWidth = maxOf(1f, h * 0.012f); for (i in 1..5) cv.drawLine(b.left, b.top + b.height() * i / 6f, b.right, b.top + b.height() * i / 6f, line)
        // the flap with the game's name
        val f = RectF(box.left + w * 0.06f, box.top + h * 0.08f, b.left - w * 0.03f, low - h * 0.05f)
        line.color = c(0xFF9F9A8B); line.strokeWidth = maxOf(1f, h * 0.012f); cv.drawRect(f, line)
        text.color = c(0xFFB3231E); fit(cv, label ?: "", f.centerX(), f.centerY(), f.width() * 0.92f, h * 0.17f)
        for ((i, s) in listOf("POWER", "RESET").withIndex()) {
            val r = RectF(reset).apply { if (i == 0) offset(-reset.width() * 1.12f, 0f) }
            slab(cv, r, h * 0.02f, c(0xFFB2AFB0), c(0xFF9A9798)); line.color = c(0xFF5F5D5E); cv.drawRect(r, line)
            text.color = c(0xFFB3231E); fit(cv, s, r.centerX(), r.centerY(), r.width() * 0.8f, r.height() * 0.5f)
        }
        paint.color = c(0xFFFF3324); val lx = reset.left - reset.width() * 1.32f; cv.drawRect(lx - h * 0.02f, reset.top + h * 0.02f, lx + h * 0.02f, reset.bottom - h * 0.02f, paint)
        text.color = c(0xFF2A292C); fit(cv, "≡ MENU", box.right - w * 0.17f, (low + box.bottom) / 2, w * 0.16f, h * 0.15f)
    }

    private fun blackBox(cv: Canvas) {
        val w = box.width(); val h = box.height()
        slab(cv, box, h * 0.09f, c(0xFF35373A), c(0xFF141516))
        val o = RectF(box.left + w * 0.09f, box.top + h * 0.04f, box.right - w * 0.09f, box.top + h * 0.6f)
        paint.color = c(0xFF1C1D1F); cv.drawOval(o, paint); line.color = c(0xFF505357); line.strokeWidth = maxOf(1f, h * 0.012f); cv.drawOval(o, line)
        // the slot, with the cartridge's label in it
        val l = RectF(o.left + o.width() * 0.17f, o.centerY() - h * 0.13f, o.right - o.width() * 0.17f, o.centerY() + h * 0.13f)
        paint.color = c(0xFF08090A); cv.drawRoundRect(RectF(l).apply { inset(-h * 0.03f, -h * 0.03f) }, h * 0.03f, h * 0.03f, paint)
        paint.color = c(0xFFE4E5E7); cv.drawRect(l, paint)
        text.color = c(0xFF17181A); fit(cv, label ?: "", l.centerX(), l.centerY(), l.width() * 0.94f, h * 0.18f)
        for (i in 0..1) {
            val r = RectF(reset).apply { if (i == 0) offset(-(box.width() * 0.68f), 0f) }
            paint.color = c(0xFF08090A); cv.drawRoundRect(RectF(r).apply { inset(-h * 0.02f, -h * 0.02f) }, h * 0.1f, h * 0.1f, paint)
            slab(cv, r, h * 0.09f, c(0xFF4A4D51), c(0xFF2A2C2F))
            text.color = c(0xFFD5D7DA); fit(cv, if (i == 0) "POWER" else "RESET", r.centerX(), r.centerY(), r.width() * 0.8f, r.height() * 0.55f)
        }
        paint.color = c(0xFFFF3324); cv.drawCircle(box.centerX() - w * 0.12f, reset.centerY(), h * 0.025f, paint)
        text.color = c(0xFFD5D7DA); fit(cv, "≡ MENU", box.centerX() + w * 0.02f, reset.centerY(), w * 0.22f, h * 0.16f)
    }

    /** a tapered black case, red lines around its right half, the cartridge standing in the middle of the top */
    private fun flatBox(cv: Canvas) {
        val w = box.width(); val h = box.height(); val on = mask or externalMask; val low = box.top + h * 0.52f
        paint.color = Color.BLACK; paint.shader = LinearGradient(0f, box.top, 0f, box.bottom, c(0xFF3A3B3E), c(0xFF121314), Shader.TileMode.CLAMP)
        cv.drawPath(Path().apply { moveTo(box.left + w * 0.035f, box.top); lineTo(box.right - w * 0.035f, box.top); lineTo(box.right, low); lineTo(box.right - w * 0.01f, box.bottom); lineTo(box.left + w * 0.01f, box.bottom); lineTo(box.left, low); close() }, paint); paint.shader = null
        // the panel with the buttons and its red lines
        paint.color = c(0xFF0D0E0F); cv.drawRect(box.left + w * 0.006f, low, box.right - w * 0.006f, box.bottom - h * 0.08f, paint)
        line.color = c(0xFFD3262C); line.strokeWidth = maxOf(1.5f, h * 0.016f)
        for (i in 0..3) { val y = low + h * (0.03f + 0.022f * i); cv.drawLine(box.left + w * (0.27f + 0.012f * i), y, box.right - w * 0.02f, y, line) }
        cv.drawLine(box.left + w * 0.27f, low + h * 0.03f, box.left + w * 0.22f, box.bottom - h * 0.1f, line); cv.drawLine(box.left + w * 0.02f, box.bottom - h * 0.1f, box.right - w * 0.02f, box.bottom - h * 0.1f, line)
        // the cartridge
        val l = RectF(box.left + w * 0.2f, box.top + h * 0.09f, box.right - w * 0.2f, box.top + h * 0.42f)
        paint.color = c(0xFF050506); cv.drawRoundRect(RectF(l).apply { inset(-h * 0.04f, -h * 0.04f) }, h * 0.03f, h * 0.03f, paint)
        paint.color = c(0xFFF2F2F0); cv.drawRect(l, paint)
        line.color = c(0x33D3262C); line.strokeWidth = maxOf(1f, h * 0.008f)
        val g = l.height() / 4; var x = l.left + g; while (x < l.right) { cv.drawLine(x, l.top, x, l.bottom, line); x += g }; for (i in 1..3) cv.drawLine(l.left, l.top + g * i, l.right, l.top + g * i, line)
        text.color = c(0xFF1A1A1C); fit(cv, label ?: "", l.centerX(), l.centerY(), l.width() * 0.94f, h * 0.18f)
        for ((r, s, b) in listOf(Triple(pause, "PAUSE", 0x40), Triple(reset, "RESET", 0x80))) {
            paint.color = Color.BLACK; cv.drawRoundRect(RectF(r).apply { inset(-h * 0.02f, -h * 0.02f) }, h * 0.03f, h * 0.03f, paint)
            slab(cv, r, h * 0.02f, if (on and b != 0) c(0xFFE0A33A) else c(0xFF55585D), if (on and b != 0) c(0xFFB57F22) else c(0xFF34363A))
            text.color = Color.WHITE; fit(cv, s, r.centerX(), r.centerY(), r.width() * 0.86f, r.height() * 0.5f)
        }
        paint.color = c(0xFFFF3324); cv.drawRect(box.left + w * 0.05f, reset.centerY() - h * 0.02f, box.left + w * 0.09f, reset.centerY() + h * 0.02f, paint)
        text.color = c(0xFFD5D7DA); fit(cv, "≡ MENU", box.left + w * 0.45f, reset.centerY(), w * 0.2f, h * 0.17f)
    }

    private fun flatPad(cv: Canvas) {
        val w = pad.width(); val h = pad.height(); val l = pad.left; val t = pad.top
        paint.color = c(0x66000000); cv.drawRoundRect(RectF(pad).apply { offset(0f, h * 0.02f) }, h * 0.07f, h * 0.07f, paint)
        slab(cv, pad, h * 0.07f, c(0xFF3A3B3E), c(0xFF161718))
        val f = RectF(l + w * 0.02f, t + h * 0.05f, pad.right - w * 0.02f, pad.bottom - h * 0.05f)
        paint.color = c(0xFF101112); cv.drawRoundRect(f, h * 0.05f, h * 0.05f, paint)
        line.color = c(0xFF5C5F64); line.strokeWidth = maxOf(1f, h * 0.007f)
        for (i in 0..2) { val y = f.top + h * (0.04f + 0.025f * i); cv.drawLine(l + w * 0.44f, y, f.right - w * 0.02f, y, line) }
        line.color = c(0xFFD3262C); line.strokeWidth = maxOf(1.5f, h * 0.012f)
        val a = buttons[0]; val b = buttons[1]; val e = a.r * 1.35f
        cv.drawRoundRect(RectF(a.x - e, a.y - e, b.x + e, b.y + e), e * 0.15f, e * 0.15f, line)
        text.color = c(0xFFE8E8EA); text.textSize = h * 0.062f
        cv.drawText("1   START", a.x, a.y - e - h * 0.03f, text); cv.drawText("2", b.x, b.y - e - h * 0.03f, text)
    }

    private fun greyPad(cv: Canvas) {
        val w = pad.width(); val h = pad.height()
        paint.color = c(0x66000000); cv.drawRoundRect(RectF(pad).apply { offset(0f, h * 0.02f) }, h * 0.03f, h * 0.03f, paint)
        slab(cv, pad, h * 0.03f, c(0xFFDFDACC), c(0xFFC6C0B1))
        val f = RectF(pad.left + w * 0.03f, pad.top + h * 0.14f, pad.right - w * 0.03f, pad.bottom - h * 0.06f)
        paint.color = c(0xFF222124); cv.drawRoundRect(f, h * 0.03f, h * 0.03f, paint)
        // the grey stripes between cross and buttons
        paint.color = c(0xFF8E8B8C)
        for (i in 0..2) { val t = f.top + f.height() * (0.03f + 0.13f * i); cv.drawRoundRect(RectF(pad.left + w * 0.375f, t, pad.left + w * 0.625f, t + f.height() * 0.1f), h * 0.015f, h * 0.015f, paint) }
        paint.color = c(0xFFD8D3C5); cv.drawRoundRect(RectF(pad.left + w * 0.375f, f.top + f.height() * 0.57f, pad.left + w * 0.625f, f.bottom - f.height() * 0.08f), h * 0.03f, h * 0.03f, paint)
        for (b in buttons.take(2)) { paint.color = c(0xFFD8D3C5); val e = b.r * 1.16f; cv.drawRoundRect(RectF(b.x - e, b.y - e, b.x + e, b.y + e), e * 0.12f, e * 0.12f, paint) }
        text.color = c(0xFFC5261F); text.textSize = h * 0.055f
        cv.drawText("SELECT", buttons[2].x, f.top + f.height() * 0.53f, text); cv.drawText("START", buttons[3].x, f.top + f.height() * 0.53f, text)
        for (b in buttons.take(2)) cv.drawText(b.name, b.x + b.r * 0.6f, b.y + b.r * 1.7f, text.apply { textSize = h * 0.075f })
    }

    private fun blackPad(cv: Canvas) {
        val w = pad.width(); val h = pad.height(); val l = pad.left; val t = pad.top
        val p = Path().apply {
            moveTo(l + w * 0.22f, t + h * 0.04f); quadTo(l + w * 0.5f, t - h * 0.01f, l + w * 0.78f, t + h * 0.02f)
            cubicTo(l + w * 1.02f, t + h * 0.05f, l + w * 1.02f, t + h * 0.62f, l + w * 0.95f, t + h * 0.86f); quadTo(l + w * 0.89f, t + h * 1.03f, l + w * 0.76f, t + h * 0.94f)
            quadTo(l + w * 0.5f, t + h * 0.72f, l + w * 0.27f, t + h * 0.94f); quadTo(l + w * 0.12f, t + h * 1.04f, l + w * 0.055f, t + h * 0.86f)
            cubicTo(l - w * 0.02f, t + h * 0.55f, l, t + h * 0.08f, l + w * 0.22f, t + h * 0.04f); close()
        }
        cv.save(); cv.translate(0f, h * 0.02f); paint.color = c(0x66000000); cv.drawPath(p, paint); cv.restore()
        paint.color = Color.BLACK; paint.shader = LinearGradient(0f, t, 0f, pad.bottom, c(0xFF3B3D41), c(0xFF17181A), Shader.TileMode.CLAMP); cv.drawPath(p, paint); paint.shader = null
        line.color = c(0xFF55585C); line.strokeWidth = maxOf(1f, h * 0.008f); cv.drawPath(p, line)
        paint.color = c(0xFF0E0F10); cv.drawCircle(dx, dy, dr * 1.16f, paint)
        cv.save(); cv.rotate(-17f, l + w * 0.75f, t + h * 0.44f)
        cv.drawRoundRect(RectF(l + w * 0.56f, t + h * (if (six) 0.17f else 0.32f), l + w * 0.965f, t + h * 0.72f), h * 0.16f, h * 0.16f, paint); cv.restore()
    }

    private fun cross(cv: Canvas) {
        val on = mask or externalMask; val a = dr * 0.32f
        if (master) {
            // a square plate that rocks, with a raised cross
            paint.color = c(0xFF050506); cv.drawRoundRect(RectF(dx - dr * 1.07f, dy - dr * 1.07f, dx + dr * 1.07f, dy + dr * 1.07f), dr * 0.16f, dr * 0.16f, paint)
            slab(cv, RectF(dx - dr, dy - dr, dx + dr, dy + dr), dr * 0.13f, c(0xFF44474B), c(0xFF26282A))
        } else
        if (pad.isEmpty || genesis) { paint.color = if (genesis) c(0xFF202225) else c(0xFF8E8B8C); cv.drawCircle(dx, dy, dr, paint) }
        else { paint.color = c(0xFF8E8B8C); val e = a * 1.14f; val k = dr * 1.03f; cv.drawRoundRect(RectF(dx - e, dy - k, dx + e, dy + k), a * 0.2f, a * 0.2f, paint); cv.drawRoundRect(RectF(dx - k, dy - e, dx + k, dy + e), a * 0.2f, a * 0.2f, paint) }
        val l = dr * (if (genesis) 0.86f else 0.96f); val rr = a * (if (genesis) 0.4f else 0.15f)
        paint.color = if (genesis) c(0xFF3C3F43) else c(0xFF1A1A1C)
        cv.drawRoundRect(RectF(dx - a, dy - l, dx + a, dy + l), rr, rr, paint); cv.drawRoundRect(RectF(dx - l, dy - a, dx + l, dy + a), rr, rr, paint)
        paint.color = if (genesis) c(0xFF303236) else c(0xFF242426); cv.drawCircle(dx, dy, a * 0.62f, paint)
        for ((i, b) in intArrayOf(UP, RIGHT, DOWN, LEFT).withIndex()) {
            cv.save(); cv.rotate(90f * i, dx, dy)
            paint.color = if (on and b != 0) c(0xFFFFC860) else c(0xFF75787D); val y = dy - l * 0.72f; val s = a * 0.42f
            cv.drawPath(Path().apply { moveTo(dx, y - s); lineTo(dx + s, y + s * 0.6f); lineTo(dx - s, y + s * 0.6f); close() }, paint); cv.restore()
        }
    }

    private fun button(cv: Canvas, b: B, down: Boolean) {
        if (b.pill) {
            val w = b.r * (if (genesis) 1.35f else 1.5f); val h = b.r * 0.62f
            paint.color = c(0xFF050506); cv.drawRoundRect(RectF(b.x - w * 1.08f, b.y - h * 1.15f, b.x + w * 1.08f, b.y + h * 1.15f), h, h, paint)
            paint.color = if (down) c(0xFFE0A33A) else if (genesis) c(0xFF7A7D82) else c(0xFF38383B); cv.drawRoundRect(RectF(b.x - w, b.y - h, b.x + w, b.y + h), h, h, paint)
            // the names are printed on the pad where there is one, on the button where there's not
            if (genesis || pad.isEmpty) { text.color = Color.WHITE; fit(cv, b.name, b.x, b.y, w * 1.5f, h * 0.95f) }
            return
        }
        paint.color = c(0xFF050506); cv.drawCircle(b.x, b.y, b.r * 1.08f, paint)
        val small = genesis && b.bit in 0x80..0x200
        val a = if (genesis) (if (small) c(0xFF8C8F94) else c(0xFF45484C)) else if (master) c(0xFF5D6065) else c(0xFFE8392E); val z = if (genesis) (if (small) c(0xFF5C5F64) else c(0xFF202225)) else if (master) c(0xFF2C2E31) else c(0xFFB01D17)
        paint.color = Color.BLACK; paint.shader = LinearGradient(b.x, b.y - b.r, b.x, b.y + b.r, if (down) z else a, if (down) a else z, Shader.TileMode.CLAMP); cv.drawCircle(b.x, b.y, b.r, paint); paint.shader = null
        if (genesis || master || pad.isEmpty) { text.color = if (down) c(0xFFFFC860) else Color.WHITE; fit(cv, b.name, b.x, b.y, b.r * 1.4f, b.r * 0.95f) }
    }

    // ---- touch ----
    private fun hit(x: Float, y: Float): Int {
        val ax = x - dx; val ay = y - dy; val d = hypot(ax, ay)
        if (d < dr * 1.3f) return if (d < dr * 0.15f) 0 else (if (abs(ax) > d * 0.38f) (if (ax > 0) RIGHT else LEFT) else 0) or (if (abs(ay) > d * 0.38f) (if (ay > 0) DOWN else UP) else 0)
        val near = buttons.filter { it.r > 0 }.map { it to hypot((x - it.x) / (if (it.pill) 1.5f else 1f), y - it.y) / it.r }.sortedBy { it.second }
        if (near.isEmpty() || near[0].second > 1.5f) return 0
        // a thumb between two of the round ones presses both
        if (near.size > 1 && !near[0].first.pill && !near[1].first.pill && near[1].second < 1.22f) return near[0].first.bit or near[1].first.bit
        return near[0].first.bit
    }

    private fun update() {
        val m = held.values.fold(0) { a, v -> a or v }
        if (m == mask) return
        if (m and mask.inv() != 0) performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
        mask = m; onInput?.invoke(m); invalidate()
    }
    private fun aim(x: Float, y: Float) { onAim?.invoke(((x - screen.left) / screen.width() * 2 - 1).coerceIn(-1f, 1f), ((y - screen.top) / screen.height() * 2 - 1).coerceIn(-1f, 1f)) }

    override fun pictureArea(): RectF = screen
    override fun controlAt(x: Float, y: Float) = box.around(x, y) || hypot(x - dx, y - dy) < dr * 1.2f || hit(x, y) != 0

    override fun onTouchEvent(e: MotionEvent): Boolean {
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN, MotionEvent.ACTION_POINTER_DOWN -> {
                val i = e.actionIndex; val x = e.getX(i); val y = e.getY(i); val p = e.getPointerId(i)
                if (master && pause.around(x, y, box.height() * 0.05f)) { held[p] = 0x40; update(); return true }
                if (master && reset.around(x, y, box.height() * 0.05f)) { held[p] = 0x80; update(); return true }
                if (reset.around(x, y, box.height() * 0.05f)) { performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP); onReset?.invoke(); return true }
                if (box.contains(x, y)) { onMenu?.invoke(); return true }
                val b = hit(x, y)
                if (b == 0 && aiming && screen.contains(x, y)) { gun = p; aim(x, y); return true }
                held[p] = b; update()
            }
            MotionEvent.ACTION_MOVE -> { for (i in 0 until e.pointerCount) { val p = e.getPointerId(i); if (p == gun) aim(e.getX(i), e.getY(i)) else if (p in held && !(held[p] in listOf(0x40, 0x80) && master)) held[p] = hit(e.getX(i), e.getY(i)) }; update() }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_POINTER_UP -> { val p = e.getPointerId(e.actionIndex); if (p == gun) { gun = -1; onAim?.invoke(4f, 4f) }; held.remove(p); update() }
            MotionEvent.ACTION_CANCEL -> { if (gun >= 0) { gun = -1; onAim?.invoke(4f, 4f) }; held.clear(); update() }
        }
        return true
    }
}
