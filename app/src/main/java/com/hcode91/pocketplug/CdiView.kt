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
 * The Philips CD-i after a photo, without its names: a dark grey player like a video recorder, with the disc's drawer on the left, a dark window in the middle
 * (it tells the disc; tap: menu), and its rounded pad. Upright the television stands over the player and the pad is below; sideways the picture is between the
 * pad's two halves. The picture itself moves the pointer: drag, and tap for button 1.
 *
 * Bits as in cores/cdi/cdi.h: up 0, down 1, left 2, right 3, button 1 4, button 2 5, both 6.
 */
@SuppressLint("ViewConstructor", "ClickableViewAccessibility")
class CdiView(ctx: Context, private val fw: Int, private val fh: Int) : View(ctx), SkinPicture {
    var onInput: ((Int) -> Unit)? = null
    /** the pointer, by so many of the player's 768 x 560 points */
    var onMove: ((Float, Float) -> Unit)? = null
    var onMenu: (() -> Unit)? = null
    var onReset: (() -> Unit)? = null
    var label: String? = null
        set(v) { field = v; postInvalidate() }
    var externalMask = 0
        set(v) { if (v != field) { field = v; postInvalidate() } }
    var reading = false
        set(v) { if (v != field) { field = v; postInvalidate() } }

    companion object {
        const val UP = 1; const val DOWN = 2; const val LEFT = 4; const val RIGHT = 8
        fun keyBit(code: Int): Int = when (code) {
            KeyEvent.KEYCODE_DPAD_UP -> UP; KeyEvent.KEYCODE_DPAD_DOWN -> DOWN; KeyEvent.KEYCODE_DPAD_LEFT -> LEFT; KeyEvent.KEYCODE_DPAD_RIGHT -> RIGHT
            KeyEvent.KEYCODE_BUTTON_A, KeyEvent.KEYCODE_BUTTON_X, KeyEvent.KEYCODE_BUTTON_START, KeyEvent.KEYCODE_BUTTON_L1, KeyEvent.KEYCODE_Z, KeyEvent.KEYCODE_SPACE, KeyEvent.KEYCODE_ENTER -> 16
            KeyEvent.KEYCODE_BUTTON_B, KeyEvent.KEYCODE_BUTTON_SELECT, KeyEvent.KEYCODE_BUTTON_R1, KeyEvent.KEYCODE_X -> 32
            KeyEvent.KEYCODE_BUTTON_Y, KeyEvent.KEYCODE_C -> 64
            else -> 0
        }
    }

    private class B(val name: String, val bit: Int) { var x = 0f; var y = 0f; var r = 0f }
    private val buttons = listOf(B("1", 16), B("2", 32), B("1+2", 64))

    private fun c(v: Long) = v.toInt()
    private val frame = Bitmap.createBitmap(fw, fh, Bitmap.Config.ARGB_8888); private val px = IntArray(fw * fh)
    private var pw = fw; private var ph = fh
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG); private val smooth = Paint(Paint.FILTER_BITMAP_FLAG)
    private val line = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    private val text = Paint(Paint.ANTI_ALIAS_FLAG).apply { textAlign = Paint.Align.CENTER; typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD) }
    private val tv = RectF(); private val screen = RectF(); private val box = RectF(); private val reset = RectF(); private val pad = RectF()
    private var dx = 0f; private var dy = 0f; private var dr = 0f
    private val held = HashMap<Int, Int>(); private var mask = 0; private var tapped = 0
    private val slop = android.view.ViewConfiguration.get(ctx).scaledTouchSlop
    private val untap = Runnable { tapped = 0; update() }

    /** the finger on the picture */
    private var finger = -1; private var fx = 0f; private var fy = 0f; private var downX = 0f; private var downY = 0f; private var downAt = 0L; private var moved = false; private var second = false

    fun updateFrame(f: IntArray, w: Int, h: Int) { if (f.size < px.size || w !in 1..fw || h !in 1..fh) return; System.arraycopy(f, 0, px, 0, h * fw); pw = w; ph = h; postInvalidate() }

    private fun put(i: Int, x: Float, y: Float, r: Float) { buttons[i].x = x; buttons[i].y = y; buttons[i].r = r }

    override fun onSizeChanged(vw: Int, vh: Int, ow: Int, oh: Int) {
        held.clear(); finger = -1; update()
        val w = vw.toFloat(); val h = vh.toFloat(); val g = minOf(w, h) * 0.012f
        if (h > w * 1.15f) {
            val e = g * 1.6f; val sw = minOf(w - 2 * g - 2 * e, h * 0.44f / 0.75f); val sh = sw * 0.75f
            screen.set(w / 2 - sw / 2, g + e, w / 2 + sw / 2, g + e + sh); tv.set(screen.left - e, g, screen.right + e, screen.bottom + e * 1.4f)
            box.set(w * 0.03f, tv.bottom + g, w * 0.97f, tv.bottom + g + minOf(w * 0.2f, h * 0.11f))
            val room = h - box.bottom - g * 2; val k = minOf(room, w * 0.6f); val t = box.bottom + g + (room - k) / 2
            pad.set(w * 0.015f, t, w * 0.985f, t + k)
            val l = pad.left; val pwid = pad.width(); val r = minOf(pwid * 0.072f, k * 0.13f)
            dr = minOf(pwid * 0.155f, k * 0.28f); dx = l + pwid * 0.2f; dy = t + k * 0.5f
            put(0, l + pwid * 0.70f, t + k * 0.66f, r * 1.1f); put(1, l + pwid * 0.86f, t + k * 0.52f, r * 1.1f); put(2, l + pwid * 0.745f, t + k * 0.32f, r * 0.9f)
        } else {
            val sh = minOf(h * 0.86f, w * (if (w > h * 1.5f) 0.6f else 0.5f) * 0.75f); val sw = sh / 0.75f; val e = g * 1.3f
            screen.set(w / 2 - sw / 2, g + e, w / 2 + sw / 2, g + e + sh); tv.set(screen.left - e, g, screen.right + e, screen.bottom + e)
            box.set(tv.left, tv.bottom + g * 0.8f, tv.right, minOf(h - g * 0.6f, tv.bottom + g + h * 0.12f)); pad.setEmpty()
            val s = tv.left; val r = minOf(s * 0.2f, h * 0.12f)
            dr = minOf(s * 0.42f, h * 0.27f); dx = s * 0.5f; dy = h * 0.58f
            val bx = tv.right + s * 0.5f
            put(0, bx - s * 0.2f, h * 0.68f, r); put(1, bx + s * 0.22f, h * 0.68f - r * 1.5f, r); put(2, bx - s * 0.14f, h * 0.68f - r * 2.9f, r * 0.85f)
        }
        reset.set(box.right - box.width() * 0.135f, box.top + box.height() * 0.28f, box.right - box.width() * 0.02f, box.top + box.height() * 0.62f)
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
        backdrop(cv, c(0xFF34424C)); val m = minOf(width, height).toFloat(); val on = mask or externalMask
        slab(cv, tv, m * 0.025f, c(0xFF2B2D30), c(0xFF17181A)); paint.color = Color.BLACK; cv.drawRoundRect(screen, m * 0.008f, m * 0.008f, paint)
        frame.setPixels(px, 0, fw, 0, 0, pw, ph); cv.drawBitmap(frame, Rect(0, 0, pw, ph), screen, smooth)
        // the player: its lid seen a little from above, the drawer, small keys, the window, and the flap under it
        val w = box.width(); val h = box.height(); val x = box.left; val y = box.top
        slab(cv, box, h * 0.04f, c(0xFF55575A), c(0xFF2F3134))
        slab(cv, RectF(x, y, box.right, y + h * 0.16f), h * 0.04f, c(0xFF6C6E71), c(0xFF55575A))
        line.color = c(0xFF1E1F21); line.strokeWidth = maxOf(1f, h * 0.016f); cv.drawLine(x, y + h * 0.16f, box.right, y + h * 0.16f, line)
        val dw = RectF(x + w * 0.015f, y + h * 0.24f, x + w * 0.35f, y + h * 0.62f); slab(cv, dw, h * 0.02f, c(0xFF4A4C4F), c(0xFF3B3D40)); cv.drawRoundRect(dw, h * 0.02f, h * 0.02f, line)
        for (i in 0..2) for (j in 0..1) { val k = RectF(x + w * (0.37f + j * 0.03f), y + h * (0.25f + i * 0.135f), x + w * (0.393f + j * 0.03f), y + h * (0.325f + i * 0.135f)); slab(cv, k, h * 0.015f, c(0xFF75777B), c(0xFF55575A)) }
        val win = RectF(x + w * 0.44f, y + h * 0.22f, x + w * 0.845f, y + h * 0.64f); slab(cv, win, h * 0.03f, c(0xFF141015), c(0xFF0A090C))
        text.color = c(0xFF8FE3D0); fit(cv, label ?: "NO DISC", win.centerX(), win.top + win.height() * 0.36f, win.width() * 0.9f, h * 0.15f)
        text.color = c(0xFFB9BEC6); fit(cv, "≡ MENU", win.centerX(), win.top + win.height() * 0.76f, win.width() * 0.5f, h * 0.115f)
        paint.color = if (reading) c(0xFF59E08A) else c(0xFF20452D); cv.drawCircle(win.right - h * 0.07f, win.bottom - h * 0.075f, h * 0.024f, paint)
        slab(cv, reset, h * 0.03f, c(0xFF7A7D81), c(0xFF55575A)); text.color = Color.WHITE; fit(cv, "RESET", reset.centerX(), reset.centerY(), reset.width() * 0.8f, reset.height() * 0.5f)
        val flap = RectF(x + w * 0.44f, y + h * 0.72f, box.right - w * 0.02f, y + h * 0.9f); slab(cv, flap, h * 0.02f, c(0xFF1C1D1F), c(0xFF26282A))
        for (i in 0..1) { paint.color = c(0xFF0A0A0B); cv.drawCircle(flap.left + w * (0.06f + i * 0.06f), flap.centerY(), h * 0.055f, paint) }
        if (!pad.isEmpty) {
            val a = pad.width(); val k = pad.height(); val l = pad.left; val t = pad.top
            // two round ends, with a waist in between
            val p = Path().apply {
                moveTo(l + a * 0.2f, t + k * 0.06f); cubicTo(l + a * 0.36f, t + k * 0.06f, l + a * 0.36f, t + k * 0.2f, l + a * 0.5f, t + k * 0.2f)
                cubicTo(l + a * 0.64f, t + k * 0.2f, l + a * 0.64f, t + k * 0.06f, l + a * 0.8f, t + k * 0.06f); cubicTo(l + a * 1.066f, t + k * 0.06f, l + a * 1.066f, t + k * 0.96f, l + a * 0.8f, t + k * 0.96f)
                cubicTo(l + a * 0.64f, t + k * 0.96f, l + a * 0.64f, t + k * 0.72f, l + a * 0.5f, t + k * 0.72f); cubicTo(l + a * 0.36f, t + k * 0.72f, l + a * 0.36f, t + k * 0.96f, l + a * 0.2f, t + k * 0.96f)
                cubicTo(l - a * 0.066f, t + k * 0.96f, l - a * 0.066f, t + k * 0.06f, l + a * 0.2f, t + k * 0.06f); close()
            }
            cv.save(); cv.translate(0f, k * 0.02f); paint.color = c(0x66000000); cv.drawPath(p, paint); cv.restore()
            paint.color = Color.BLACK; paint.shader = LinearGradient(0f, t, 0f, pad.bottom, c(0xFF8C8F93), c(0xFF606367), Shader.TileMode.CLAMP); cv.drawPath(p, paint); paint.shader = null
            line.color = c(0xFFAFB2B6); line.strokeWidth = maxOf(1f, k * 0.008f); cv.drawPath(p, line)
        }
        paint.color = c(0xFF45484C); cv.drawCircle(dx, dy, dr * 1.06f, paint); slab(cv, RectF(dx - dr, dy - dr, dx + dr, dy + dr), dr, c(0xFF6A6D72), c(0xFF7C8085))
        val s = dr * 0.3f; val q = dr * 0.86f
        slab(cv, RectF(dx - s, dy - q, dx + s, dy + q), s * 0.35f, c(0xFF2E3033), c(0xFF1E2022)); slab(cv, RectF(dx - q, dy - s, dx + q, dy + s), s * 0.35f, c(0xFF2A2C2F), c(0xFF232527))
        for ((n, b) in intArrayOf(UP, RIGHT, DOWN, LEFT).withIndex()) {
            cv.save(); cv.rotate(90f * n, dx, dy); paint.color = if (on and b != 0) c(0xFFFFC860) else c(0xFF73777C); val a = dy - q * 0.78f; val e = s * 0.5f
            cv.drawPath(Path().apply { moveTo(dx, a - e * 0.6f); lineTo(dx + e, a + e * 0.6f); lineTo(dx - e, a + e * 0.6f); close() }, paint); cv.restore()
        }
        for (b in buttons) {
            val down = on and b.bit != 0; val r = RectF(b.x - b.r, b.y - b.r, b.x + b.r, b.y + b.r)
            paint.color = c(0xFF45484C); cv.drawCircle(b.x, b.y, b.r * 1.1f, paint)
            slab(cv, r, b.r, c(if (down) 0xFF1B1D1F else 0xFF3E4145), c(if (down) 0xFF3A3D41 else 0xFF1F2124))
            text.color = if (down) c(0xFFFFC860) else c(0xFFE6E8EB); fit(cv, b.name, b.x, b.y, b.r * 1.3f, b.r * 0.9f)
        }
    }

    private fun hit(x: Float, y: Float): Int {
        val ax = x - dx; val ay = y - dy; val d = hypot(ax, ay)
        if (d < dr * 1.25f) return if (d < dr * 0.15f) 0 else (if (abs(ax) > d * 0.38f) (if (ax > 0) RIGHT else LEFT) else 0) or (if (abs(ay) > d * 0.38f) (if (ay > 0) DOWN else UP) else 0)
        val b = buttons.minByOrNull { hypot(x - it.x, y - it.y) / it.r }!!
        return if (hypot(x - b.x, y - b.y) < b.r * 1.5f) b.bit else 0
    }
    private fun update() {
        val m = held.values.fold(tapped) { a, v -> a or v }; if (m == mask) return
        if (m and mask.inv() != 0) performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
        mask = m; onInput?.invoke(m); invalidate()
    }
    private fun tap(bit: Int) { tapped = bit; update(); removeCallbacks(untap); postDelayed(untap, 110) }
    override fun pictureArea(): RectF = screen
    override fun controlAt(x: Float, y: Float) = box.around(x, y) || hypot(x - dx, y - dy) < dr * 1.2f || hit(x, y) != 0
    override fun onTouchEvent(e: MotionEvent): Boolean {
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN, MotionEvent.ACTION_POINTER_DOWN -> {
                val i = e.actionIndex; val x = e.getX(i); val y = e.getY(i); val b = hit(x, y)
                if (b == 0 && reset.around(x, y, box.height() * 0.05f)) { performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP); onReset?.invoke(); return true }
                if (b == 0 && box.contains(x, y)) { onMenu?.invoke(); return true }
                if (b == 0 && screen.contains(x, y)) {
                    if (finger >= 0) { second = true; return true }
                    finger = e.getPointerId(i); fx = x; fy = y; downX = x; downY = y; downAt = e.eventTime; moved = false; second = false; return true
                }
                held[e.getPointerId(i)] = b; update()
            }
            MotionEvent.ACTION_MOVE -> {
                for (i in 0 until e.pointerCount) {
                    val p = e.getPointerId(i)
                    if (p in held) held[p] = hit(e.getX(i), e.getY(i))
                    if (p == finger) {
                        val x = e.getX(i); val y = e.getY(i)
                        if (!moved && hypot(x - downX, y - downY) > slop) { moved = true; fx = x; fy = y }
                        if (moved) { val k = 768f / screen.width() * 1.15f; onMove?.invoke((x - fx) * k, (y - fy) * k); fx = x; fy = y }
                    }
                }
                update()
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_POINTER_UP -> {
                val p = e.getPointerId(e.actionIndex); held.remove(p); update()
                if (p == finger) { finger = -1; if (!moved && e.eventTime - downAt < 500) tap(if (second) 32 else 16) }
            }
            MotionEvent.ACTION_CANCEL -> { held.clear(); finger = -1; update() }
        }
        return true
    }
}
