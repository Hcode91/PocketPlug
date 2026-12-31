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

/** Input bits of the Arduboy core (cores/arduboy/arduboy.h). */
object ArduBits {
    const val UP = 0x01; const val DOWN = 0x02; const val LEFT = 0x04; const val RIGHT = 0x08; const val A = 0x10; const val B = 0x20
    fun keyBit(code: Int): Int = when (code) {
        KeyEvent.KEYCODE_DPAD_UP, KeyEvent.KEYCODE_W -> UP
        KeyEvent.KEYCODE_DPAD_DOWN, KeyEvent.KEYCODE_S -> DOWN
        KeyEvent.KEYCODE_DPAD_LEFT, KeyEvent.KEYCODE_A -> LEFT
        KeyEvent.KEYCODE_DPAD_RIGHT, KeyEvent.KEYCODE_D -> RIGHT
        // A is on the left, as X and A are on a pad
        KeyEvent.KEYCODE_BUTTON_A, KeyEvent.KEYCODE_BUTTON_X, KeyEvent.KEYCODE_BUTTON_L1, KeyEvent.KEYCODE_Z, KeyEvent.KEYCODE_SPACE -> A
        KeyEvent.KEYCODE_BUTTON_B, KeyEvent.KEYCODE_BUTTON_Y, KeyEvent.KEYCODE_BUTTON_R1, KeyEvent.KEYCODE_X, KeyEvent.KEYCODE_ENTER -> B
        else -> 0
    }
}

/**
 * The credit card sized open-source handheld (no maker's name or logo): the white circuit board under its clear front, the screws
 * in the corners, the small black-and-white screen at the top with the coloured light beside it, four red direction buttons
 * and the red A and B. The FX looks the same but for the flash chip on its board. Upright it is the card itself; sideways the
 * screen is in the middle and the buttons go to the hands. MENU is printed under the screen.
 */
@SuppressLint("ViewConstructor", "ClickableViewAccessibility")
class ArduboyView(ctx: Context, private val fw: Int, private val fh: Int, private val fx: Boolean) : View(ctx), SkinPicture {
    var onInput: ((Int) -> Unit)? = null
    var onMenu: (() -> Unit)? = null
    var externalMask = 0
        set(v) { if (v != field) { field = v; postInvalidate() } }

    private val frame = Bitmap.createBitmap(fw, fh, Bitmap.Config.ARGB_8888)
    private val px = IntArray(fw * fh)
    private var light = 0
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val line = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeCap = Paint.Cap.ROUND; strokeJoin = Paint.Join.ROUND }
    private val text = Paint(Paint.ANTI_ALIAS_FLAG).apply { textAlign = Paint.Align.CENTER; typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD) }
    private val sharp = Paint()

    private val body = RectF(); private val glass = RectF(); private val screen = RectF(); private val menu = RectF(); private val chip = RectF()
    private val lamp = PointF()
    private var dx = 0f; private var dy = 0f; private var dr = 0f
    private val a = PointF(); private val b = PointF(); private var br = 0f
    private var u = 1f; private var tall = false
    private val held = HashMap<Int, Int>(); private var mask = 0

    fun updateFrame(f: IntArray, rgb: Int) { if (f.size < px.size) return; System.arraycopy(f, 0, px, 0, px.size); light = rgb and 0xffffff; postInvalidate() }

    override fun onSizeChanged(vw: Int, vh: Int, ow: Int, oh: Int) {
        val w = vw.toFloat(); val h = vh.toFloat()
        tall = h > w * 0.8f
        held.clear(); update()
        if (tall) {
            u = minOf(w, h * 0.55f)
            body.set(w * 0.012f, h * 0.006f, w * 0.988f, h * 0.994f)
            val sw = minOf(w * 0.86f, h * 0.72f); val top = body.top + h * 0.05f
            screen.set(w / 2 - sw / 2, top, w / 2 + sw / 2, top + sw / 2)
            glass.set(screen.left - u * 0.03f, screen.top - u * 0.03f, screen.right + u * 0.03f, screen.bottom + u * 0.075f)
            menu.set(w / 2 - u * 0.17f, glass.bottom + u * 0.025f, w / 2 + u * 0.17f, glass.bottom + u * 0.115f)
            val room = body.bottom - menu.bottom; val my = menu.bottom + room * 0.52f
            dr = minOf(w * 0.22f, room * 0.32f); dx = w * 0.27f; dy = my
            br = minOf(w * 0.085f, room * 0.16f)
            a.set(w * 0.655f, my + br * 0.75f); b.set(w * 0.86f, my - br * 0.75f)
            lamp.set(glass.left + u * 0.05f, menu.centerY())
            chip.set(w / 2 - u * 0.075f, body.bottom - u * 0.24f, w / 2 + u * 0.075f, body.bottom - u * 0.09f)
        } else {
            u = h
            body.set(w * 0.004f, h * 0.008f, w * 0.996f, h * 0.992f)
            val sw = minOf(h * 1.62f, w * 0.6f)
            val cy = h * 0.46f
            screen.set(w / 2 - sw / 2, cy - sw / 4, w / 2 + sw / 2, cy + sw / 4)
            glass.set(screen.left - h * 0.02f, screen.top - h * 0.03f, screen.right + h * 0.02f, screen.bottom + h * 0.045f)
            menu.set(w / 2 - h * 0.13f, glass.bottom + h * 0.02f, w / 2 + h * 0.13f, minOf(glass.bottom + h * 0.095f, h * 0.975f))
            val side = glass.left - body.left
            dr = minOf(side * 0.44f, h * 0.25f); dx = body.left + side * 0.5f; dy = h * 0.56f
            br = minOf(side * 0.2f, h * 0.1f)
            a.set(glass.right + side * 0.28f, dy + br * 0.75f); b.set(glass.right + side * 0.74f, dy - br * 0.75f)
            lamp.set(dx, h * 0.12f)
            val cs = minOf(side * 0.16f, h * 0.07f); val cx = (glass.right + body.right) / 2 - cs * (if (fx) 1.1f else 0f)
            chip.set(cx - cs, body.bottom - h * 0.05f - cs * 2, cx + cs, body.bottom - h * 0.05f)
        }
    }

    private fun c(v: Long) = v.toInt()

    override fun onDraw(cv: Canvas) {
        backdrop(cv, c(0xFF2B2E34))
        // the metal back shows as a rim round the board
        paint.color = Color.BLACK
        paint.shader = LinearGradient(0f, body.top, 0f, body.bottom, c(0xFFC9CDD2), c(0xFF8B9097), Shader.TileMode.CLAMP)
        cv.drawRoundRect(body, u * 0.055f, u * 0.055f, paint)
        val board = RectF(body).apply { inset(u * 0.012f, u * 0.012f) }
        paint.shader = LinearGradient(board.left, board.top, board.right, board.bottom, c(0xFFF8F9FA), c(0xFFE3E6E9), Shader.TileMode.CLAMP)
        cv.drawRoundRect(board, u * 0.045f, u * 0.045f, paint); paint.shader = null
        // copper tracks under the white lacquer
        line.color = c(0xFFD9DDE1); line.strokeWidth = u * 0.006f
        for (i in 0..4) {
            val o = i * u * 0.018f
            track(cv, dx + dr * 0.2f + o, dy - dr * 1.05f, chip.centerX() - u * 0.04f + o * 0.6f, glass.bottom)
            track(cv, a.x - o, a.y + br * 1.35f, chip.right, chip.top + chip.height() * (0.15f + 0.16f * i))
        }
        // the screws
        val s = u * 0.022f; val e = u * 0.055f
        for (x in floatArrayOf(body.left + e, body.right - e)) for (y in floatArrayOf(body.top + e, body.bottom - e)) {
            paint.color = c(0xFFB9BEC4); cv.drawCircle(x, y, s, paint); line.color = c(0xFF7E848B); line.strokeWidth = u * 0.004f; cv.drawCircle(x, y, s, line)
            cv.drawLine(x - s * 0.55f, y, x + s * 0.55f, y, line); cv.drawLine(x, y - s * 0.55f, x, y + s * 0.55f, line)
        }
        // the processor; the FX has its flash chip beside it
        ic(cv, chip)
        if (fx) ic(cv, RectF(chip.right + chip.width() * 0.3f, chip.top + chip.height() * 0.2f, chip.right + chip.width() * 0.85f, chip.bottom - chip.height() * 0.2f))
        // the light
        paint.color = c(0xFFF4F5F6); cv.drawRoundRect(RectF(lamp.x - u * 0.018f, lamp.y - u * 0.018f, lamp.x + u * 0.018f, lamp.y + u * 0.018f), u * 0.004f, u * 0.004f, paint)
        line.color = c(0xFFB2B7BD); line.strokeWidth = u * 0.003f; cv.drawRect(lamp.x - u * 0.018f, lamp.y - u * 0.018f, lamp.x + u * 0.018f, lamp.y + u * 0.018f, line)
        if (light != 0) {
            val g = u * 0.09f
            paint.shader = RadialGradient(lamp.x, lamp.y, g, intArrayOf(light or (0xE0 shl 24), light or (0x60 shl 24), light), floatArrayOf(0.12f, 0.35f, 1f), Shader.TileMode.CLAMP)
            cv.drawCircle(lamp.x, lamp.y, g, paint); paint.shader = null
        }
        // the screen's glass
        paint.color = c(0xFF08090B); cv.drawRoundRect(glass, u * 0.012f, u * 0.012f, paint)
        line.color = c(0xFF34383E); line.strokeWidth = u * 0.004f; cv.drawRoundRect(glass, u * 0.012f, u * 0.012f, line)
        frame.setPixels(px, 0, fw, 0, 0, fw, fh)
        cv.drawBitmap(frame, null, screen, sharp)
        paint.color = c(0xFFFFFFFF); cv.drawRoundRect(menu, menu.height() * 0.3f, menu.height() * 0.3f, paint)
        line.color = c(0xFF9AA0A7); line.strokeWidth = u * 0.004f; cv.drawRoundRect(menu, menu.height() * 0.3f, menu.height() * 0.3f, line)
        text.color = c(0xFF4A4F56); text.textSize = menu.height() * 0.5f; cv.drawText("≡ MENU", menu.centerX(), menu.centerY() + text.textSize * 0.36f, text)

        val on = mask or externalMask
        val k = dr * 0.33f; val o = dr * 0.68f
        cap(cv, dx, dy - o, k, on and ArduBits.UP != 0); cap(cv, dx, dy + o, k, on and ArduBits.DOWN != 0)
        cap(cv, dx - o, dy, k, on and ArduBits.LEFT != 0); cap(cv, dx + o, dy, k, on and ArduBits.RIGHT != 0)
        cap(cv, a.x, a.y, br, on and ArduBits.A != 0); cap(cv, b.x, b.y, br, on and ArduBits.B != 0)
        text.color = c(0xFF4A4F56); text.textSize = br * 0.6f
        cv.drawText("A", a.x, a.y + br * 1.95f, text); cv.drawText("B", b.x, b.y + br * 1.95f, text)
    }

    private fun track(cv: Canvas, x0: Float, y0: Float, x1: Float, y1: Float) {
        val ym = (y0 + y1) / 2; val d = minOf(abs(x1 - x0), abs(y1 - y0)) / 2
        val sx = if (x1 > x0) 1 else -1; val sy = if (y1 > y0) 1 else -1
        cv.drawPath(Path().apply { moveTo(x0, y0); lineTo(x0, ym - sy * d / 2); lineTo(x0 + sx * d, ym + sy * d / 2); lineTo(x1, ym + sy * d / 2); lineTo(x1, y1) }, line)
    }

    private fun ic(cv: Canvas, r: RectF) {
        line.color = c(0xFFAEB4BA); line.strokeWidth = r.height() * 0.05f
        for (i in 1..5) { val y = r.top + r.height() * i / 6; cv.drawLine(r.left - r.height() * 0.07f, y, r.right + r.height() * 0.07f, y, line) }
        paint.color = c(0xFF24272B); cv.drawRoundRect(r, r.height() * 0.06f, r.height() * 0.06f, paint)
        paint.color = c(0xFF4A4F55); cv.drawCircle(r.left + r.width() * 0.2f, r.top + r.height() * 0.17f, r.height() * 0.05f, paint)
    }

    /** a red button in its hole through the clear front */
    private fun cap(cv: Canvas, x: Float, y: Float, r: Float, down: Boolean) {
        paint.color = c(0xFFC5CAD0); cv.drawCircle(x, y, r * 1.18f, paint)
        paint.color = c(0x55000000); cv.drawCircle(x, y + r * (if (down) 0.03f else 0.1f), r * 1.02f, paint)
        paint.color = Color.BLACK
        paint.shader = RadialGradient(x - r * 0.35f, y - r * 0.45f, r * 1.7f, if (down) c(0xFFB31F1F) else c(0xFFF2524A), if (down) c(0xFF6F0E10) else c(0xFFB5161A), Shader.TileMode.CLAMP)
        cv.drawCircle(x, y, if (down) r * 0.95f else r, paint); paint.shader = null
    }

    private fun hit(x: Float, y: Float): Int {
        val ax = x - dx; val ay = y - dy; val d = hypot(ax, ay)
        if (d < dr * 1.4f) {
            if (d < dr * 0.18f) return 0
            var m = 0
            if (abs(ax) > d * 0.38f) m = m or (if (ax > 0) ArduBits.RIGHT else ArduBits.LEFT)
            if (abs(ay) > d * 0.38f) m = m or (if (ay > 0) ArduBits.DOWN else ArduBits.UP)
            return m
        }
        val d1 = hypot(x - a.x, y - a.y); val d2 = hypot(x - b.x, y - b.y)
        // a thumb across both presses both
        if (d1 < br * 1.4f && d2 < br * 1.4f) return ArduBits.A or ArduBits.B
        if (d1 < br * 1.6f || d2 < br * 1.6f) return if (d1 < d2) ArduBits.A else ArduBits.B
        return 0
    }

    private fun update() {
        val m = held.values.fold(0) { x, v -> x or v }
        if (m == mask) return
        if (m and mask.inv() != 0) performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
        mask = m; onInput?.invoke(m); invalidate()
    }

    override fun pictureArea(): RectF = screen
    override fun controlAt(x: Float, y: Float) = menu.around(x, y) || hypot(x - dx, y - dy) < dr * 1.2f || hit(x, y) != 0

    override fun onTouchEvent(e: MotionEvent): Boolean {
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN, MotionEvent.ACTION_POINTER_DOWN -> {
                val i = e.actionIndex
                if (menu.around(e.getX(i), e.getY(i), u * 0.02f)) { onMenu?.invoke(); return true }
                held[e.getPointerId(i)] = hit(e.getX(i), e.getY(i)); update()
            }
            MotionEvent.ACTION_MOVE -> { for (i in 0 until e.pointerCount) { val id = e.getPointerId(i); if (id in held) held[id] = hit(e.getX(i), e.getY(i)) }; update() }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_POINTER_UP -> { held.remove(e.getPointerId(e.actionIndex)); update() }
            MotionEvent.ACTION_CANCEL -> { held.clear(); update() }
        }
        return true
    }
}
