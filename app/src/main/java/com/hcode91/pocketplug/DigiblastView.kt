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
 * The Nikko digiBLAST after a photo, without its name: a silver handheld with round knobs at its corners, the cross over the holes of the loudspeaker on the left,
 * A, B and C down the right edge, the four keys of a tape recorder under the screen and SELECT and START below them. Its two shoulder buttons are at the top.
 * Sideways it fills the screen as it is; upright the screen is on top and the buttons have the room under it. The strip over the picture tells the cartridge (tap: menu).
 *
 * Bits as in cores/digiblast/digiblast.h.
 */
@SuppressLint("ViewConstructor", "ClickableViewAccessibility")
class DigiblastView(ctx: Context, private val fw: Int, private val fh: Int) : View(ctx), SkinPicture {
    var onInput: ((Int) -> Unit)? = null
    var onMenu: (() -> Unit)? = null
    var label: String? = null
        set(v) { field = v; postInvalidate() }
    var externalMask = 0
        set(v) { if (v != field) { field = v; postInvalidate() } }

    companion object {
        const val UP = 1; const val DOWN = 2; const val LEFT = 4; const val RIGHT = 8
        fun keyBit(code: Int): Int = when (code) {
            KeyEvent.KEYCODE_DPAD_UP -> UP; KeyEvent.KEYCODE_DPAD_DOWN -> DOWN; KeyEvent.KEYCODE_DPAD_LEFT -> LEFT; KeyEvent.KEYCODE_DPAD_RIGHT -> RIGHT
            KeyEvent.KEYCODE_BUTTON_A, KeyEvent.KEYCODE_Z, KeyEvent.KEYCODE_SPACE -> 16
            KeyEvent.KEYCODE_BUTTON_B, KeyEvent.KEYCODE_X -> 32
            KeyEvent.KEYCODE_BUTTON_X, KeyEvent.KEYCODE_BUTTON_Y, KeyEvent.KEYCODE_C -> 64
            KeyEvent.KEYCODE_BUTTON_L1, KeyEvent.KEYCODE_A -> 128; KeyEvent.KEYCODE_BUTTON_R1, KeyEvent.KEYCODE_S -> 256
            KeyEvent.KEYCODE_BUTTON_START, KeyEvent.KEYCODE_ENTER -> 512; KeyEvent.KEYCODE_BUTTON_SELECT, KeyEvent.KEYCODE_SHIFT_RIGHT -> 1024
            KeyEvent.KEYCODE_BUTTON_L2, KeyEvent.KEYCODE_MEDIA_PREVIOUS, KeyEvent.KEYCODE_1 -> 1 shl 11; KeyEvent.KEYCODE_BUTTON_THUMBL, KeyEvent.KEYCODE_MEDIA_STOP, KeyEvent.KEYCODE_2 -> 1 shl 12
            KeyEvent.KEYCODE_BUTTON_THUMBR, KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE, KeyEvent.KEYCODE_MEDIA_PLAY, KeyEvent.KEYCODE_3 -> 1 shl 13; KeyEvent.KEYCODE_BUTTON_R2, KeyEvent.KEYCODE_MEDIA_NEXT, KeyEvent.KEYCODE_4 -> 1 shl 14
            else -> 0
        }
    }

    private class B(val name: String, val bit: Int, val round: Boolean) { val r = RectF() }
    private val buttons = listOf(B("A", 16, true), B("B", 32, true), B("C", 64, true), B("L", 128, false), B("R", 256, false), B("SELECT", 1024, true), B("START", 512, true),
        B("PREV", 1 shl 11, false), B("STOP", 1 shl 12, false), B("PLAY", 1 shl 13, false), B("NEXT", 1 shl 14, false))

    private fun c(v: Long) = v.toInt()
    private val frame = Bitmap.createBitmap(fw, fh, Bitmap.Config.ARGB_8888)
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG); private val smooth = Paint(Paint.FILTER_BITMAP_FLAG)
    private val line = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    private val text = Paint(Paint.ANTI_ALIAS_FLAG).apply { textAlign = Paint.Align.CENTER; typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD) }
    private val body = RectF(); private val glass = RectF(); private val screen = RectF(); private val strip = RectF(); private val speaker = RectF()
    private var dx = 0f; private var dy = 0f; private var dr = 0f
    private val held = HashMap<Int, Int>(); private var mask = 0

    fun updateFrame(f: IntArray) { if (f.size >= fw * fh) { frame.setPixels(f, 0, fw, 0, 0, fw, fh); postInvalidate() } }

    private fun ring(i: Int, x: Float, y: Float, r: Float) { buttons[i].r.set(x - r, y - r, x + r, y + r) }

    override fun onSizeChanged(vw: Int, vh: Int, ow: Int, oh: Int) {
        held.clear(); update()
        val w = vw.toFloat(); val h = vh.toFloat(); val g = minOf(w, h) * 0.015f
        body.set(g, g, w - g, h - g)
        val ratio = fw.toFloat() / fh
        if (h > w * 1.1f) {
            val sh0 = w * 0.06f; strip.set(w * 0.2f, g * 2.4f, w * 0.8f, g * 2.4f + minOf(h * 0.05f, w * 0.1f))
            val sw = minOf(w - g * 2 - sh0 * 1.1f, h * 0.44f * ratio); val sh = sw / ratio; val t = strip.bottom + sh0 * 0.8f
            screen.set(w / 2 - sw / 2, t, w / 2 + sw / 2, t + sh); glass.set(screen.left - sh0 * 0.28f, t - sh0 * 0.28f, screen.right + sh0 * 0.28f, screen.bottom + sh0 * 0.28f)
            val left = h - g - glass.bottom; val kh = minOf(left * 0.13f, w * 0.13f); val ky = glass.bottom + left * 0.04f; val kw = w * 0.8f / 4
            for (i in 0..3) buttons[7 + i].r.set(w * 0.1f + kw * i + g * 0.3f, ky, w * 0.1f + kw * (i + 1) - g * 0.3f, ky + kh)
            val a = ky + kh; val room = h - g - a; dr = minOf(w * 0.21f, room * 0.28f); dx = g + w * 0.27f; dy = a + room * 0.42f
            val r = minOf(w * 0.085f, room * 0.115f); ring(0, w * 0.86f, dy - r * 2.1f, r); ring(1, w * 0.72f, dy, r); ring(2, w * 0.86f, dy + r * 2.1f, r)
            val q = minOf(w * 0.05f, room * 0.06f); ring(5, w * 0.41f, a + room * 0.84f, q); ring(6, w * 0.59f, a + room * 0.84f, q)
            buttons[3].r.set(w * 0.03f, strip.top, w * 0.17f, strip.bottom); buttons[4].r.set(w * 0.83f, strip.top, w * 0.97f, strip.bottom)
            speaker.set(w * 0.08f, a + room * 0.78f, w * 0.26f, a + room * 0.93f)
        } else {
            strip.set(w * 0.3f, g * 1.6f, w * 0.7f, g * 1.6f + h * 0.075f)
            val side = if (w > h * 1.6f) 0.17f else 0.2f
            val sh = minOf(h * 0.68f, (w * (1 - 2 * side) - g * 4) / ratio); val sw = sh * ratio; val t = strip.bottom + h * 0.035f
            screen.set(w / 2 - sw / 2, t, w / 2 + sw / 2, t + sh); glass.set(screen.left - g, t - g, screen.right + g, screen.bottom + g)
            val s = glass.left; val kh = minOf(h * 0.085f, h - glass.bottom - g * 3); val ky = glass.bottom + minOf(g * 1.2f, h * 0.02f); val kw = minOf(sw, h) * 0.7f / 4; val x0 = w / 2 - kw * 2
            for (i in 0..3) buttons[7 + i].r.set(x0 + kw * i + g * 0.3f, ky, x0 + kw * (i + 1) - g * 0.3f, ky + kh)
            dr = minOf(s * 0.4f, h * 0.24f); dx = s * 0.53f; dy = h * 0.42f
            val r = minOf(s * 0.17f, h * 0.085f); val e = w - s; ring(0, e + s * 0.7f, h * 0.26f, r); ring(1, e + s * 0.36f, h * 0.43f, r); ring(2, e + s * 0.5f, h * 0.43f + r * 2.5f, r)
            val q = minOf(s * 0.13f, h * 0.05f); ring(5, e + s * 0.28f, h * 0.84f, q); ring(6, e + s * 0.72f, h * 0.84f, q)
            buttons[3].r.set(s * 0.14f, g * 1.6f, s * 0.9f, g * 1.6f + h * 0.085f); buttons[4].r.set(e + s * 0.1f, g * 1.6f, e + s * 0.86f, g * 1.6f + h * 0.085f)
            val m = minOf(s * 0.24f, h * 0.11f); speaker.set(s * 0.5f - m, h * 0.83f - m, s * 0.5f + m, h * 0.83f + m)
        }
    }

    private fun slab(cv: Canvas, r: RectF, rad: Float, a: Int, b: Int) { paint.color = Color.BLACK; paint.shader = LinearGradient(0f, r.top, 0f, r.bottom, a, b, Shader.TileMode.CLAMP); cv.drawRoundRect(r, rad, rad, paint); paint.shader = null }
    private fun fit(cv: Canvas, s: String, x: Float, y: Float, w: Float, size: Float) {
        text.textSize = size; var t = s
        while (t.length > 5 && text.measureText(t) > w * 1.5f) t = t.dropLast(2) + "…"
        val m = text.measureText(t); if (m > w) text.textSize *= w / m
        cv.drawText(t, x, y + text.textSize * 0.36f, text)
    }

    override fun onDraw(cv: Canvas) {
        if (width == 0) return
        cv.drawColor(c(0xFF26282E)); val m = minOf(width, height).toFloat(); val on = mask or externalMask
        // the dark knobs at the corners, and the silver body over them
        for (x in floatArrayOf(body.left, body.right - m * 0.16f)) for (y in floatArrayOf(body.top, body.bottom - m * 0.1f)) slab(cv, RectF(x, y, x + m * 0.16f, y + m * 0.1f), m * 0.05f, c(0xFF8E9095), c(0xFF55575C))
        val b = RectF(body).apply { inset(m * 0.006f, m * 0.022f) }; slab(cv, b, m * 0.09f, c(0xFFE4E5E8), c(0xFFA6A8AD)); line.color = c(0xFFF8F8FA); line.strokeWidth = maxOf(1f, m * 0.005f); cv.drawRoundRect(RectF(b).apply { inset(m * 0.01f, m * 0.01f) }, m * 0.08f, m * 0.08f, line)
        slab(cv, strip, strip.height() * 0.3f, c(0xFFC6C8CC), c(0xFFDCDDE0)); text.color = c(0xFF4A4C52); fit(cv, "≡  " + (label ?: "MENU"), strip.centerX(), strip.centerY(), strip.width() * 0.92f, strip.height() * 0.5f)
        slab(cv, glass, m * 0.016f, c(0xFF1B1C1F), c(0xFF0B0B0D)); cv.drawBitmap(frame, null, screen, smooth)
        // loudspeaker: holes in rings
        paint.color = c(0xFF4A4C50); val sx = speaker.centerX(); val sy = speaker.centerY(); val sr = minOf(speaker.width(), speaker.height()) / 2
        cv.drawCircle(sx, sy, sr * 0.09f, paint); for (k in 1..3) for (i in 0 until k * 6) { val a = i * 2 * Math.PI / (k * 6); cv.drawCircle(sx + sr * 0.3f * k * Math.cos(a).toFloat(), sy + sr * 0.3f * k * Math.sin(a).toFloat(), sr * 0.08f, paint) }
        // the cross in its ring
        paint.color = c(0xFF8A8C92); cv.drawCircle(dx, dy, dr * 1.05f, paint); slab(cv, RectF(dx - dr, dy - dr, dx + dr, dy + dr), dr, c(0xFFD6D7DA), c(0xFFB0B2B7))
        for ((n, bit) in intArrayOf(UP, RIGHT, DOWN, LEFT).withIndex()) {
            cv.save(); cv.rotate(90f * n, dx, dy); paint.color = c(if (on and bit != 0) 0xFFFFC860 else 0xFF9A9CA2); cv.drawRoundRect(RectF(dx - dr * 0.27f, dy - dr * 0.88f, dx + dr * 0.27f, dy), dr * 0.08f, dr * 0.08f, paint)
            paint.color = c(0xFF55575C); cv.drawPath(Path().apply { moveTo(dx, dy - dr * 0.76f); lineTo(dx - dr * 0.13f, dy - dr * 0.52f); lineTo(dx + dr * 0.13f, dy - dr * 0.52f); close() }, paint); cv.restore()
        }
        paint.color = c(0xFF808288); cv.drawCircle(dx, dy, dr * 0.16f, paint)
        for (k in buttons) button(cv, k, on and k.bit != 0)
    }

    private fun button(cv: Canvas, b: B, down: Boolean) {
        val r = b.r; val s = minOf(r.width(), r.height()); val rad = if (b.round) s / 2 else s * 0.16f
        paint.color = c(0xFF6E7076); cv.drawRoundRect(RectF(r).apply { inset(-s * 0.06f, -s * 0.06f) }, rad * 1.1f, rad * 1.1f, paint)
        slab(cv, r, rad, c(if (down) 0xFFFFD98A else 0xFFE9EAEC), c(if (down) 0xFFE0A63A else 0xFFB4B6BB)); text.color = c(0xFF4A4C52)
        val x = r.centerX(); val y = r.centerY(); val k = s * 0.22f
        if (b.bit >= 1 shl 11) {
            paint.color = c(0xFF4A4C52)
            fun tri(at: Float, d: Float) = cv.drawPath(Path().apply { moveTo(at - k * 0.7f * d, y - k); lineTo(at + k * 0.7f * d, y); lineTo(at - k * 0.7f * d, y + k); close() }, paint)
            fun bar(at: Float) = cv.drawRect(at - k * 0.15f, y - k, at + k * 0.15f, y + k, paint)
            when (b.name) { "PLAY" -> tri(x, 1.3f); "STOP" -> cv.drawRect(x - k, y - k, x + k, y + k, paint); "NEXT" -> { tri(x - k * 1.1f, 1f); tri(x + k * 0.3f, 1f); bar(x + k * 1.35f) }; else -> { tri(x + k * 1.1f, -1f); tri(x - k * 0.3f, -1f); bar(x - k * 1.35f) } }
        } else if (b.name.length > 1) fit(cv, b.name, x, r.bottom + s * 0.45f, s * 1.9f, s * 0.44f) else fit(cv, b.name, x, y, r.width() * 0.7f, s * 0.55f)
    }

    private fun hit(x: Float, y: Float): Int {
        val ax = x - dx; val ay = y - dy; val d = hypot(ax, ay)
        if (d < dr * 1.25f) return if (d < dr * 0.15f) 0 else (if (abs(ax) > d * 0.38f) (if (ax > 0) RIGHT else LEFT) else 0) or (if (abs(ay) > d * 0.38f) (if (ay > 0) DOWN else UP) else 0)
        return buttons.filter { val s = minOf(it.r.width(), it.r.height()) * (if (it.round) 0.28f else 0.08f); x > it.r.left - s && x < it.r.right + s && y > it.r.top - s && y < it.r.bottom + s }
            .minByOrNull { hypot(x - it.r.centerX(), y - it.r.centerY()) }?.bit ?: 0
    }
    private fun update() {
        val m = held.values.fold(0) { a, v -> a or v }; if (m == mask) return
        if (m and mask.inv() != 0) performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
        mask = m; onInput?.invoke(m); invalidate()
    }
    override fun pictureArea(): RectF = screen
    override fun controlAt(x: Float, y: Float) = strip.contains(x, y) || hit(x, y) != 0
    override fun onTouchEvent(e: MotionEvent): Boolean {
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN, MotionEvent.ACTION_POINTER_DOWN -> {
                val i = e.actionIndex; val x = e.getX(i); val y = e.getY(i)
                if (strip.contains(x, y)) { onMenu?.invoke(); return true }
                held[e.getPointerId(i)] = hit(x, y); update()
            }
            MotionEvent.ACTION_MOVE -> { for (i in 0 until e.pointerCount) { val p = e.getPointerId(i); if (p in held) held[p] = hit(e.getX(i), e.getY(i)) }; update() }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_POINTER_UP -> { held.remove(e.getPointerId(e.actionIndex)); update() }
            MotionEvent.ACTION_CANCEL -> { held.clear(); update() }
        }
        return true
    }
}
