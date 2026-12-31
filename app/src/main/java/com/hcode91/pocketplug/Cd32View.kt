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
 * The Amiga CD32, drawn from descriptions and without names: a dark grey console with a round lid for the disc, and its pad with four coloured
 * buttons, a play button and one on each shoulder. Upright a television stands over the console, whose lid tells the game (tap: menu) and whose
 * RESET works, with the pad under it; sideways the picture is between the halves of the pad.
 *
 * Bits as in cores/amiga/amiga.h: red 0, green 1, play 3, up 4, down 5, left 6, right 7, blue 8, yellow 9, left shoulder 10, right 11.
 */
@SuppressLint("ViewConstructor", "ClickableViewAccessibility")
class Cd32View(ctx: Context, private val fw: Int, private val fh: Int) : View(ctx), SkinPicture {
    var onInput: ((Int) -> Unit)? = null
    var onMenu: (() -> Unit)? = null
    var onReset: (() -> Unit)? = null
    var label: String? = null
        set(v) { field = v; postInvalidate() }
    var externalMask = 0
        set(v) { if (v != field) { field = v; postInvalidate() } }

    companion object {
        const val UP = 0x10; const val DOWN = 0x20; const val LEFT = 0x40; const val RIGHT = 0x80
        fun keyBit(code: Int): Int = when (code) {
            KeyEvent.KEYCODE_DPAD_UP -> UP; KeyEvent.KEYCODE_DPAD_DOWN -> DOWN; KeyEvent.KEYCODE_DPAD_LEFT -> LEFT; KeyEvent.KEYCODE_DPAD_RIGHT -> RIGHT
            KeyEvent.KEYCODE_BUTTON_A, KeyEvent.KEYCODE_Z, KeyEvent.KEYCODE_SPACE -> 0x001
            KeyEvent.KEYCODE_BUTTON_B, KeyEvent.KEYCODE_X -> 0x100
            KeyEvent.KEYCODE_BUTTON_X, KeyEvent.KEYCODE_A -> 0x002
            KeyEvent.KEYCODE_BUTTON_Y, KeyEvent.KEYCODE_S -> 0x200
            KeyEvent.KEYCODE_BUTTON_START, KeyEvent.KEYCODE_ENTER, KeyEvent.KEYCODE_BUTTON_SELECT -> 0x008
            KeyEvent.KEYCODE_BUTTON_L1, KeyEvent.KEYCODE_BUTTON_L2, KeyEvent.KEYCODE_Q -> 0x400
            KeyEvent.KEYCODE_BUTTON_R1, KeyEvent.KEYCODE_BUTTON_R2, KeyEvent.KEYCODE_W -> 0x800
            else -> 0
        }
    }

    private class B(val name: String, val bit: Int, val a: Long, val z: Long, val wide: Boolean = false) { var x = 0f; var y = 0f; var r = 0f }
    private val buttons = listOf(B("RED", 0x001, 0xFFF0463A, 0xFFA31C14), B("BLUE", 0x100, 0xFF4A86F0, 0xFF1E479C), B("GREEN", 0x002, 0xFF3FBF5C, 0xFF1D7433), B("YELLOW", 0x200, 0xFFF6D046, 0xFFB38C12),
        B("PLAY", 0x008, 0xFF6A6D73, 0xFF3A3C41, true), B("L", 0x400, 0xFF6A6D73, 0xFF3A3C41, true), B("R", 0x800, 0xFF6A6D73, 0xFF3A3C41, true))

    private fun c(v: Long) = v.toInt()
    private val frame = Bitmap.createBitmap(fw, fh, Bitmap.Config.ARGB_8888); private val px = IntArray(fw * fh)
    private var pw = fw; private var ph = fh
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG); private val smooth = Paint(Paint.FILTER_BITMAP_FLAG)
    private val line = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    private val text = Paint(Paint.ANTI_ALIAS_FLAG).apply { textAlign = Paint.Align.CENTER; typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD) }
    private val tv = RectF(); private val screen = RectF(); private val box = RectF(); private val reset = RectF(); private val pad = RectF()
    private var dx = 0f; private var dy = 0f; private var dr = 0f
    private val held = HashMap<Int, Int>(); private var mask = 0

    fun updateFrame(f: IntArray, w: Int, h: Int) { if (f.size < px.size || w !in 1..fw || h !in 1..fh) return; System.arraycopy(f, 0, px, 0, h * fw); pw = w; ph = h; postInvalidate() }

    private fun put(i: Int, x: Float, y: Float, r: Float) { buttons[i].x = x; buttons[i].y = y; buttons[i].r = r }

    override fun onSizeChanged(vw: Int, vh: Int, ow: Int, oh: Int) {
        held.clear(); update()
        val w = vw.toFloat(); val h = vh.toFloat(); val g = minOf(w, h) * 0.012f
        if (h > w * 1.15f) {
            val e = g * 1.6f; val sw = minOf(w - 2 * g - 2 * e, h * 0.42f / 0.75f); val sh = sw * 0.75f
            screen.set(w / 2 - sw / 2, g + e, w / 2 + sw / 2, g + e + sh); tv.set(screen.left - e, g, screen.right + e, screen.bottom + e * 1.4f)
            box.set(w * 0.06f, tv.bottom + g, w * 0.94f, tv.bottom + g + minOf(w * 0.3f, h * 0.13f))
            val room = h - box.bottom - g * 2; val k = minOf(room, w * 0.68f); val t = box.bottom + g + (room - k) / 2
            pad.set(w * 0.012f, t, w * 0.988f, t + k)
            val l = pad.left; val pwid = pad.width(); val r = minOf(pwid * 0.066f, k * 0.115f)
            dr = minOf(pwid * 0.165f, k * 0.28f); dx = l + pwid * 0.22f; dy = t + k * 0.5f
            val bx = l + pwid * 0.775f; val by = t + k * 0.5f; val d = r * 1.5f
            put(0, bx, by + d, r); put(1, bx + d, by, r); put(2, bx - d, by, r); put(3, bx, by - d, r)
            put(4, l + pwid * 0.5f, t + k * 0.5f, r * 0.8f); put(5, dx, t + k * 0.1f, r * 0.75f); put(6, bx, t + k * 0.1f, r * 0.75f)
        } else {
            val sh = minOf(h * 0.86f, w * (if (w > h * 1.5f) 0.6f else 0.5f) * 0.75f); val sw = sh / 0.75f; val e = g * 1.3f
            screen.set(w / 2 - sw / 2, g + e, w / 2 + sw / 2, g + e + sh); tv.set(screen.left - e, g, screen.right + e, screen.bottom + e)
            box.set(tv.left, tv.bottom + g * 0.8f, tv.right, minOf(h - g * 0.6f, tv.bottom + g + h * 0.12f)); pad.setEmpty()
            val s = tv.left; val r = minOf(s * 0.15f, h * 0.1f); val d = r * 1.65f
            dr = minOf(s * 0.42f, h * 0.27f); dx = s * 0.5f; dy = h * 0.55f
            val bx = tv.right + s * 0.5f; val by = h * 0.53f
            put(0, bx, by + d, r); put(1, bx + d, by, r); put(2, bx - d, by, r); put(3, bx, by - d, r)
            val p = minOf(s * 0.2f, h * 0.055f)
            put(4, bx, h * 0.92f, p); put(5, s * 0.5f, h * 0.13f, p); put(6, bx, h * 0.13f, p)
        }
        reset.set(box.right - box.width() * 0.22f, box.top + box.height() * 0.62f, box.right - box.width() * 0.05f, box.top + box.height() * 0.86f)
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
        backdrop(cv, c(0xFF2D3040)); val m = minOf(width, height).toFloat(); val on = mask or externalMask
        slab(cv, tv, m * 0.025f, c(0xFF2B2D30), c(0xFF17181A)); paint.color = Color.BLACK; cv.drawRoundRect(screen, m * 0.008f, m * 0.008f, paint)
        frame.setPixels(px, 0, fw, 0, 0, pw, ph); cv.drawBitmap(frame, Rect(0, 0, pw, ph), screen, smooth)
        // the console: its lid with the disc under a window, the game's name on it
        val w = box.width(); val h = box.height()
        slab(cv, box, h * 0.12f, c(0xFF63666D), c(0xFF33353A))
        val o = RectF(box.centerX() - w * 0.26f, box.top + h * 0.05f, box.centerX() + w * 0.26f, box.top + h * 0.95f)
        paint.color = c(0xFF4B4E55); cv.drawOval(o, paint); line.color = c(0xFF7E828A); line.strokeWidth = maxOf(1f, h * 0.014f); cv.drawOval(o, line)
        val i = RectF(o).apply { inset(o.width() * 0.09f, o.height() * 0.09f) }
        paint.shader = SweepGradient(i.centerX(), i.centerY(), intArrayOf(c(0xFFB9C4D8), c(0xFFE8D8F0), c(0xFF9FB8C8), c(0xFFDCE8D0), c(0xFFB9C4D8)), null); cv.drawOval(i, paint); paint.shader = null
        val l = RectF(i.left + i.width() * 0.06f, i.centerY() - h * 0.14f, i.right - i.width() * 0.06f, i.centerY() + h * 0.14f)
        paint.color = c(0xE6202228); cv.drawRoundRect(l, h * 0.05f, h * 0.05f, paint); text.color = Color.WHITE; fit(cv, label ?: "NO DISC", l.centerX(), l.centerY(), l.width() * 0.92f, h * 0.16f)
        text.color = c(0xFFE4E6EA); fit(cv, "≡ MENU", box.left + w * 0.12f, box.top + h * 0.74f, w * 0.18f, h * 0.17f)
        paint.color = c(0xFF46D46A); cv.drawCircle(box.left + w * 0.06f, box.top + h * 0.28f, h * 0.035f, paint); paint.color = c(0xFFFFA63A); cv.drawCircle(box.left + w * 0.1f, box.top + h * 0.28f, h * 0.035f, paint)
        slab(cv, reset, h * 0.06f, c(0xFF82868E), c(0xFF53565D)); text.color = Color.WHITE; fit(cv, "RESET", reset.centerX(), reset.centerY(), reset.width() * 0.8f, reset.height() * 0.55f)
        if (!pad.isEmpty) {
            val pwid = pad.width(); val k = pad.height(); val x = pad.left; val y = pad.top
            val p = Path().apply {
                moveTo(x + pwid * 0.2f, y + k * 0.14f); lineTo(x + pwid * 0.8f, y + k * 0.14f)
                cubicTo(x + pwid * 0.98f, y + k * 0.14f, x + pwid * 1.02f, y + k * 0.55f, x + pwid * 0.97f, y + k * 0.84f); quadTo(x + pwid * 0.92f, y + k * 1.04f, x + pwid * 0.78f, y + k * 0.92f)
                quadTo(x + pwid * 0.5f, y + k * 0.66f, x + pwid * 0.22f, y + k * 0.92f); quadTo(x + pwid * 0.08f, y + k * 1.04f, x + pwid * 0.03f, y + k * 0.84f)
                cubicTo(x - pwid * 0.02f, y + k * 0.55f, x + pwid * 0.02f, y + k * 0.14f, x + pwid * 0.2f, y + k * 0.14f); close()
            }
            for (b in buttons.takeLast(2)) button(cv, b, on and b.bit != 0)
            cv.save(); cv.translate(0f, k * 0.02f); paint.color = c(0x66000000); cv.drawPath(p, paint); cv.restore()
            paint.color = Color.BLACK; paint.shader = LinearGradient(0f, y, 0f, pad.bottom, c(0xFF5C5F66), c(0xFF2E3035), Shader.TileMode.CLAMP); cv.drawPath(p, paint); paint.shader = null
            line.color = c(0xFF7A7E86); line.strokeWidth = maxOf(1f, k * 0.008f); cv.drawPath(p, line)
        }
        paint.color = c(0xFF1D1F23); cv.drawCircle(dx, dy, dr * 1.06f, paint); slab(cv, RectF(dx - dr, dy - dr, dx + dr, dy + dr), dr, c(0xFF4C4F56), c(0xFF2B2D32))
        for ((n, b) in intArrayOf(UP, RIGHT, DOWN, LEFT).withIndex()) {
            cv.save(); cv.rotate(90f * n, dx, dy); paint.color = if (on and b != 0) c(0xFFFFC860) else c(0xFFB4B8C0); val y = dy - dr * 0.68f; val s = dr * 0.16f
            cv.drawPath(Path().apply { moveTo(dx, y - s); lineTo(dx + s, y + s * 0.6f); lineTo(dx - s, y + s * 0.6f); close() }, paint); cv.restore()
        }
        for (b in if (pad.isEmpty) buttons else buttons.dropLast(2)) button(cv, b, on and b.bit != 0)
    }

    private fun button(cv: Canvas, b: B, down: Boolean) {
        val w = if (b.wide) b.r * 1.5f else b.r; val h = if (b.wide) b.r * 0.72f else b.r
        val r = RectF(b.x - w, b.y - h, b.x + w, b.y + h)
        paint.color = c(0xFF101114); cv.drawRoundRect(RectF(r).apply { inset(-b.r * 0.08f, -b.r * 0.08f) }, h * 1.1f, h * 1.1f, paint)
        slab(cv, r, h, c(if (down) b.z else b.a), c(if (down) b.a else b.z))
        if (b.wide) {
            text.color = if (down) c(0xFFFFC860) else Color.WHITE
            if (b.name == "PLAY") {
                paint.color = text.color; val s = h * 0.5f
                cv.drawPath(Path().apply { moveTo(b.x - s * 1.4f, b.y - s); lineTo(b.x + s * 0.1f, b.y); lineTo(b.x - s * 1.4f, b.y + s); close() }, paint)
                cv.drawRect(b.x + s * 0.45f, b.y - s, b.x + s * 0.85f, b.y + s, paint); cv.drawRect(b.x + s * 1.15f, b.y - s, b.x + s * 1.55f, b.y + s, paint)
            } else fit(cv, b.name, b.x, b.y, w, h * 1.1f)
        }
    }

    private fun hit(x: Float, y: Float): Int {
        val ax = x - dx; val ay = y - dy; val d = hypot(ax, ay)
        if (d < dr * 1.25f) return if (d < dr * 0.15f) 0 else (if (abs(ax) > d * 0.38f) (if (ax > 0) RIGHT else LEFT) else 0) or (if (abs(ay) > d * 0.38f) (if (ay > 0) DOWN else UP) else 0)
        val near = buttons.map { it to hypot((x - it.x) / (if (it.wide) 1.5f else 1f), y - it.y) / it.r }.sortedBy { it.second }
        if (near[0].second > 1.45f) return 0
        // a thumb between two of the round ones presses both
        if (!near[0].first.wide && !near[1].first.wide && near[1].second < 1.16f) return near[0].first.bit or near[1].first.bit
        return near[0].first.bit
    }
    private fun update() {
        val m = held.values.fold(0) { a, v -> a or v }; if (m == mask) return
        if (m and mask.inv() != 0) performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
        mask = m; onInput?.invoke(m); invalidate()
    }
    override fun pictureArea(): RectF = screen
    override fun controlAt(x: Float, y: Float) = box.around(x, y) || hypot(x - dx, y - dy) < dr * 1.2f || hit(x, y) != 0
    override fun onTouchEvent(e: MotionEvent): Boolean {
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN, MotionEvent.ACTION_POINTER_DOWN -> {
                val i = e.actionIndex; val x = e.getX(i); val y = e.getY(i)
                if (reset.around(x, y, box.height() * 0.05f)) { performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP); onReset?.invoke(); return true }
                if (box.contains(x, y)) { onMenu?.invoke(); return true }
                held[e.getPointerId(i)] = hit(x, y); update()
            }
            MotionEvent.ACTION_MOVE -> { for (i in 0 until e.pointerCount) { val p = e.getPointerId(i); if (p in held) held[p] = hit(e.getX(i), e.getY(i)) }; update() }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_POINTER_UP -> { held.remove(e.getPointerId(e.actionIndex)); update() }
            MotionEvent.ACTION_CANCEL -> { held.clear(); update() }
        }
        return true
    }
}
