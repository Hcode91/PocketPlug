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

/** Input bits of the Game Boy cores (cores/gameboy/gameboy.h). */
object GbBits {
    const val UP = 1; const val DOWN = 2; const val LEFT = 4; const val RIGHT = 8
    const val B = 16; const val A = 32; const val SELECT = 64; const val START = 128; const val L = 256; const val R = 512
    fun keyBit(code: Int): Int = when (code) {
        KeyEvent.KEYCODE_DPAD_UP, KeyEvent.KEYCODE_W -> UP
        KeyEvent.KEYCODE_DPAD_DOWN, KeyEvent.KEYCODE_S -> DOWN
        KeyEvent.KEYCODE_DPAD_LEFT, KeyEvent.KEYCODE_A -> LEFT
        KeyEvent.KEYCODE_DPAD_RIGHT, KeyEvent.KEYCODE_D -> RIGHT
        KeyEvent.KEYCODE_BUTTON_A, KeyEvent.KEYCODE_BUTTON_Y, KeyEvent.KEYCODE_X, KeyEvent.KEYCODE_SPACE -> A
        KeyEvent.KEYCODE_BUTTON_B, KeyEvent.KEYCODE_BUTTON_X, KeyEvent.KEYCODE_Z -> B
        KeyEvent.KEYCODE_BUTTON_L1, KeyEvent.KEYCODE_BUTTON_L2, KeyEvent.KEYCODE_Q -> L
        KeyEvent.KEYCODE_BUTTON_R1, KeyEvent.KEYCODE_BUTTON_R2, KeyEvent.KEYCODE_E -> R
        KeyEvent.KEYCODE_BUTTON_START, KeyEvent.KEYCODE_ENTER -> START
        KeyEvent.KEYCODE_BUTTON_SELECT, KeyEvent.KEYCODE_TAB, KeyEvent.KEYCODE_DEL -> SELECT
        else -> 0
    }
}

/**
 * The GP32 (a pad of its own, a stick for the cross) and the three cartridge handhelds of 1989, 1998 and 2001, without the maker's name: the grey brick with its two dark red buttons, the
 * slimmer colour one in purple, and the wide one with a button on each shoulder. Upright the picture is on top and the controls have the
 * room under it, sideways they stand on both sides of it, for all three. The strip over the picture tells the cartridge (tap: menu).
 */
@SuppressLint("ViewConstructor", "ClickableViewAccessibility")
class GameBoyView(ctx: Context, private val kind: Int, private val fw: Int, private val fh: Int) : View(ctx), SkinPicture {
    companion object { const val GREY = 0; const val COLOUR = 1; const val ADVANCE = 2; const val GP32 = 3 }
    var onInput: ((Int) -> Unit)? = null
    var onMenu: (() -> Unit)? = null
    var label: String? = null
        set(v) { field = v; postInvalidate() }
    var externalMask = 0
        set(v) { if (v != field) { field = v; postInvalidate() } }

    private class Col(val body: Long, val low: Long, val lens: Long, val lensLow: Long, val button: Long, val buttonLow: Long, val pill: Long, val ink: Long, val desk: Long)
    private val col = when (kind) {
        GREY -> Col(0xFFD3D1CB, 0xFFB3B1AA, 0xFF6E6C78, 0xFF5A5863, 0xFFA32B5E, 0xFF741A40, 0xFF8B8892, 0xFF2E2F63, 0xFF50545A)
        COLOUR -> Col(0xFF7C5CB8, 0xFF573D8C, 0xFF26262A, 0xFF121214, 0xFF3C3C42, 0xFF1D1D21, 0xFF3C3C42, 0xFFE9E2F7, 0xFF2E2A3A)
        GP32 -> Col(0xFFE8E9EE, 0xFFC3C6CF, 0xFF2B2D34, 0xFF17181D, 0xFF7E93BE, 0xFF52658F, 0xFF9AA3B5, 0xFF4A5064, 0xFF363A46)
        else -> Col(0xFF5A55B4, 0xFF3A3685, 0xFF1F1F24, 0xFF0D0D10, 0xFFD6D6DE, 0xFFA4A4B0, 0xFFB9B9C6, 0xFFE4E4F4, 0xFF26283A)
    }
    private val advance get() = kind >= ADVANCE

    private val frame = Bitmap.createBitmap(fw, fh, Bitmap.Config.ARGB_8888)
    // the picture's place in the frame: a Super Game Boy's is bigger, with its border
    private val baseW = if (kind == GP32) 320 else if (advance) 240 else 160; private val baseH = if (kind == GP32) 240 else if (advance) 160 else 144
    private val src = Rect(0, 0, baseW, baseH); private val dst = RectF()
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG); private val smooth = Paint(Paint.FILTER_BITMAP_FLAG)
    private val line = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    private val text = Paint(Paint.ANTI_ALIAS_FLAG).apply { textAlign = Paint.Align.CENTER; typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD) }
    private val body = RectF(); private val lens = RectF(); private val screen = RectF(); private val strip = RectF()
    private val l = RectF(); private val r = RectF(); private val select = RectF(); private val start = RectF(); private val speaker = RectF()
    private val a = PointF(); private val b = PointF()
    private var dx = 0f; private var dy = 0f; private var dr = 0f; private var br = 0f; private var tall = true; private var lean = 0f
    private val held = HashMap<Int, Int>(); private var mask = 0

    fun updateFrame(f: IntArray, w: Int, h: Int) {
        if (f.size < fw * fh || w !in 1..fw || h !in 1..fh) return
        frame.setPixels(f, 0, fw, 0, 0, fw, fh)
        if (w != src.width() || h != src.height()) { src.set(0, 0, w, h); fit() }
        postInvalidate()
    }
    private fun fit() { val k = minOf(screen.width() / src.width(), screen.height() / src.height()); dst.set(screen.centerX() - src.width() * k / 2, screen.centerY() - src.height() * k / 2, screen.centerX() + src.width() * k / 2, screen.centerY() + src.height() * k / 2) }

    override fun onSizeChanged(vw: Int, vh: Int, ow: Int, oh: Int) {
        held.clear(); update()
        val w = vw.toFloat(); val h = vh.toFloat(); val g = minOf(w, h) * 0.014f; val ratio = baseW.toFloat() / baseH
        tall = h > w * 1.1f; lean = if (advance || !tall) 0f else -25f
        body.set(g, g, w - g, h - g)
        fun pair(x: Float, y: Float, kw: Float, kh: Float) { select.set(x - kw * 1.14f, y - kh / 2, x - kw * 0.14f, y + kh / 2); start.set(x + kw * 0.14f, y - kh / 2, x + kw * 1.14f, y + kh / 2) }
        if (tall) {
            strip.set(w * 0.16f, g * 2.4f, w * 0.84f, g * 2.4f + minOf(h * 0.045f, w * 0.095f))
            val sw = minOf(w * (if (advance) 0.88f else 0.76f), h * 0.42f * ratio); val sh = sw / ratio; val e = w * (if (advance) 0.03f else 0.05f); val t = strip.bottom + e * 1.5f
            screen.set(w / 2 - sw / 2, t, w / 2 + sw / 2, t + sh); lens.set(maxOf(g * 2.5f, screen.left - e * 1.8f), t - e, minOf(w - g * 2.5f, screen.right + e * 1.8f), screen.bottom + e)
            var top = lens.bottom; val bottom = body.bottom
            if (advance) { val kh = minOf((bottom - top) * 0.13f, w * 0.13f); l.set(w * 0.05f, top + kh * 0.25f, w * 0.34f, top + kh * 1.25f); r.set(w * 0.66f, top + kh * 0.25f, w * 0.95f, top + kh * 1.25f); top += kh * 1.3f }
            val room = bottom - top
            dr = minOf(w * 0.19f, room * 0.28f); dx = w * 0.25f; dy = top + room * 0.38f
            br = minOf(w * 0.088f, room * 0.14f); b.set(w * 0.645f, dy + br * 0.75f); a.set(w * 0.85f, dy - br * 0.35f)
            pair(w * 0.45f, minOf(bottom - room * 0.1f, dy + dr + room * 0.2f), minOf(w * 0.15f, room * 0.3f), minOf(w * 0.045f, room * 0.07f))
            speaker.set(w * 0.7f, bottom - room * 0.24f, w * 0.93f, bottom - room * 0.07f)
        } else {
            strip.set(w * 0.32f, g * 1.7f, w * 0.68f, g * 1.7f + h * 0.07f)
            val side = if (w > h * 1.6f) 0.2f else 0.22f; val e = h * 0.03f
            val sh = minOf(h * 0.8f, (w * (1 - 2 * side) - e * 2) / ratio); val sw = sh * ratio; val t = strip.bottom + e + maxOf(0f, (h - strip.bottom - g * 2 - sh - e * 2) / 2)
            screen.set(w / 2 - sw / 2, t, w / 2 + sw / 2, t + sh); lens.set(screen.left - e * 1.3f, t - e, screen.right + e * 1.3f, minOf(screen.bottom + e, body.bottom - g))
            val s = lens.left; dr = minOf(s * 0.4f, h * 0.24f); dx = s * 0.52f; dy = h * 0.47f
            br = minOf(s * 0.19f, h * 0.105f); b.set(w - s * 0.73f, dy + br * 0.75f); a.set(w - s * 0.28f, dy - br * 0.45f)
            val kw = s * 0.62f; val kh = minOf(h * 0.065f, s * 0.16f)
            select.set(s * 0.52f - kw / 2, h * 0.86f - kh / 2, s * 0.52f + kw / 2, h * 0.86f + kh / 2); start.set(w - s * 0.52f - kw / 2, select.top, w - s * 0.52f + kw / 2, select.bottom)
            if (advance) { l.set(g * 2, g * 2, s * 0.9f, h * 0.135f); r.set(w - s * 0.9f, g * 2, w - g * 2, h * 0.135f) }
            speaker.set(w - s * 0.75f, h * 0.06f, w - s * 0.3f, h * 0.2f)
        }
        fit()
    }

    private fun c(v: Long) = v.toInt()
    private fun slab(cv: Canvas, q: RectF, rad: Float, top: Int, low: Int) { paint.color = Color.BLACK; paint.shader = LinearGradient(0f, q.top, 0f, q.bottom, top, low, Shader.TileMode.CLAMP); cv.drawRoundRect(q, rad, rad, paint); paint.shader = null }
    private fun words(cv: Canvas, s: String, x: Float, y: Float, w: Float, size: Float, colour: Int) {
        text.color = colour; text.textSize = size; var t = s
        while (t.length > 5 && text.measureText(t) > w * 1.5f) t = t.dropLast(2) + "…"
        val m = text.measureText(t); if (m > w) text.textSize *= w / m
        cv.drawText(t, x, y + text.textSize * 0.36f, text)
    }

    override fun onDraw(cv: Canvas) {
        if (width == 0) return
        val m = minOf(width, height).toFloat(); val on = mask or externalMask
        backdrop(cv, c(col.desk))
        // the case: the grey one has its one big round corner
        val rad = m * (if (advance) 0.13f else 0.05f); val big = m * (if (kind == GREY) 0.2f else 0.13f)
        val shape = Path().apply { addRoundRect(body, if (advance) FloatArray(8) { rad } else floatArrayOf(rad, rad, rad, rad, big, big, if (kind == GREY) rad else big, if (kind == GREY) rad else big), Path.Direction.CW) }
        paint.color = Color.BLACK; paint.shader = LinearGradient(0f, body.top, 0f, body.bottom, c(col.body), c(col.low), Shader.TileMode.CLAMP); cv.drawPath(shape, paint); paint.shader = null
        line.color = 0x40FFFFFF; line.strokeWidth = maxOf(1f, m * 0.005f); cv.save(); cv.clipPath(shape); cv.drawPath(shape, line)
        if (kind == GREY) { // the seam under the top edge
            line.color = 0x30000000; val y = strip.centerY(); cv.drawLine(body.left, y, strip.left - m * 0.02f, y, line); cv.drawLine(strip.right + m * 0.02f, y, body.right, y, line)
        }
        cv.restore()
        slab(cv, strip, strip.height() * 0.32f, c(0x40000000), c(0x22000000)); words(cv, "≡  " + (label ?: "MENU"), strip.centerX(), strip.centerY(), strip.width() * 0.92f, strip.height() * 0.5f, c(if (kind == GREY || kind == GP32) 0xFF2E2F35 else 0xFFF2F2F6))
        // the glass
        val lr = m * 0.03f; val lc = if (advance || kind == COLOUR) lr * 1.6f else m * 0.09f
        val glass = Path().apply { addRoundRect(lens, floatArrayOf(lr, lr, lr, lr, lc, lc, if (kind == GREY) lr else lc, if (kind == GREY) lr else lc), Path.Direction.CW) }
        paint.color = Color.BLACK; paint.shader = LinearGradient(0f, lens.top, 0f, lens.bottom, c(col.lens), c(col.lensLow), Shader.TileMode.CLAMP); cv.drawPath(glass, paint); paint.shader = null
        if (kind == GREY) { val y = (lens.top + screen.top) / 2; for ((i, k) in longArrayOf(0xFF8C2F5D, 0xFF2F2F7A).withIndex()) { line.color = c(k); line.strokeWidth = m * 0.006f; val q = y + (i * 2 - 1) * m * 0.006f; cv.drawLine(lens.left + m * 0.035f, q, lens.right - m * 0.035f, q, line) } }
        paint.color = c(if (src.width() > baseW || kind != GREY) 0xFF000000 else 0xFF7E8A2E); cv.drawRect(screen, paint)
        cv.drawBitmap(frame, src, dst, smooth)
        // the power light
        val lx = (lens.left + screen.left) / 2; paint.color = c(0xFFFF3B30)
        if (screen.left - lens.left > m * 0.02f) cv.drawCircle(lx, screen.top + screen.height() * 0.36f, m * 0.011f, paint)

        if (kind == GP32) { // a stick that leans the way it's pushed
            paint.color = 0x30000000; cv.drawCircle(dx, dy, dr * 1.1f, paint); line.color = 0x35000000; line.strokeWidth = dr * 0.04f; cv.drawCircle(dx, dy, dr * 1.1f, line)
            val sx = dx + dr * 0.2f * ((if (on and GbBits.RIGHT != 0) 1 else 0) - (if (on and GbBits.LEFT != 0) 1 else 0)); val sy = dy + dr * 0.2f * ((if (on and GbBits.DOWN != 0) 1 else 0) - (if (on and GbBits.UP != 0) 1 else 0))
            paint.color = 0x50000000; cv.drawCircle(sx, sy + dr * 0.07f, dr * 0.74f, paint)
            paint.color = Color.BLACK; paint.shader = RadialGradient(sx - dr * 0.2f, sy - dr * 0.3f, dr * 1.15f, c(0xFF8D94A6), c(0xFF4A5064), Shader.TileMode.CLAMP); cv.drawCircle(sx, sy, dr * 0.72f, paint); paint.shader = null
            line.color = 0x30FFFFFF; line.strokeWidth = dr * 0.05f; cv.drawCircle(sx, sy, dr * 0.46f, line); line.color = 0x30000000; cv.drawCircle(sx, sy, dr * 0.3f, line)
        } else {
        // the cross in its hollow
        paint.color = 0x22000000; cv.drawCircle(dx, dy, dr * 1.16f, paint)
        val arm = dr * 0.33f; val cross = Path().apply { addRoundRect(RectF(dx - arm, dy - dr, dx + arm, dy + dr), dr * 0.09f, dr * 0.09f, Path.Direction.CW); addRoundRect(RectF(dx - dr, dy - arm, dx + dr, dy + arm), dr * 0.09f, dr * 0.09f, Path.Direction.CW); fillType = Path.FillType.WINDING }
        val crossTop = if (advance) 0xFFC9C9D4 else 0xFF35363B; val crossLow = if (advance) 0xFF9B9BA9 else 0xFF17181B
        paint.color = 0x55000000; cv.save(); cv.translate(0f, dr * 0.06f); cv.drawPath(cross, paint); cv.restore()
        paint.color = Color.BLACK; paint.shader = LinearGradient(0f, dy - dr, 0f, dy + dr, c(crossTop), c(crossLow), Shader.TileMode.CLAMP); cv.drawPath(cross, paint); paint.shader = null
        for ((n, bit) in intArrayOf(GbBits.UP, GbBits.RIGHT, GbBits.DOWN, GbBits.LEFT).withIndex()) {
            cv.save(); cv.rotate(90f * n, dx, dy)
            if (on and bit != 0) { paint.color = 0x60FFFFFF; cv.drawRoundRect(RectF(dx - arm, dy - dr, dx + arm, dy - arm), dr * 0.09f, dr * 0.09f, paint) }
            line.color = 0x38000000; line.strokeWidth = dr * 0.035f; for (k in 0..2) cv.drawLine(dx - arm * 0.6f, dy - dr * (0.84f - k * 0.13f), dx + arm * 0.6f, dy - dr * (0.84f - k * 0.13f), line)
            cv.restore()
        }
        paint.color = 0x28000000; cv.drawCircle(dx, dy, arm * 0.62f, paint)
        }

        // B and A in their slanting hollow
        paint.style = Paint.Style.STROKE; paint.strokeCap = Paint.Cap.ROUND; paint.strokeWidth = br * 2.6f; paint.color = 0x1C000000; cv.drawLine(b.x, b.y, a.x, a.y, paint); paint.style = Paint.Style.FILL
        for ((p, bit, n) in listOf(Triple(b, GbBits.B, "B"), Triple(a, GbBits.A, "A"))) {
            val dn = on and bit != 0
            paint.color = 0x50000000; cv.drawCircle(p.x, p.y + br * 0.1f, br * 1.03f, paint)
            paint.color = Color.BLACK; paint.shader = RadialGradient(p.x - br * 0.3f, p.y - br * 0.4f, br * 1.5f, if (dn) c(0xFFF2C14E) else c(col.button), if (dn) c(0xFFB98A20) else c(col.buttonLow), Shader.TileMode.CLAMP)
            cv.drawCircle(p.x, p.y + (if (dn) br * 0.06f else 0f), br, paint); paint.shader = null
            if (kind == GREY) words(cv, n, p.x + br * 0.45f, p.y + br * 1.5f, br, br * 0.55f, c(col.ink)) else words(cv, n, p.x, p.y, br, br * 0.75f, c(if (kind == GP32) 0xFFF2F4FA else if (advance) 0xFF55566A else 0xFFB9B9C4))
        }
        for ((q, bit, n) in listOf(Triple(select, GbBits.SELECT, "SELECT"), Triple(start, GbBits.START, "START"))) {
            cv.save(); cv.rotate(lean, q.centerX(), q.centerY()); val dn = on and bit != 0
            slab(cv, RectF(q).apply { inset(-q.height() * 0.28f, -q.height() * 0.28f) }, q.height(), 0x26000000, 0x12000000)
            slab(cv, q, q.height() / 2, if (dn) c(0xFFF2C14E) else c(col.pill), if (dn) c(0xFFB98A20) else c(col.pill))
            words(cv, n, q.centerX(), q.bottom + q.height() * 0.85f, q.width(), q.height() * 0.8f, c(col.ink)); cv.restore()
        }
        if (advance) for ((q, bit, n) in listOf(Triple(l, GbBits.L, "L"), Triple(r, GbBits.R, "R"))) {
            val dn = on and bit != 0; slab(cv, q, q.height() * 0.4f, if (dn) c(0xFFF2C14E) else c(0xFFB7B7C6), if (dn) c(0xFFB98A20) else c(0xFF8A8A9C)); words(cv, n, q.centerX(), q.centerY(), q.width(), q.height() * 0.55f, c(0xFF3E3F55))
        } else if (kind == GREY) { // slanting slits
            cv.save(); cv.clipRect(speaker); paint.style = Paint.Style.STROKE; paint.strokeWidth = speaker.width() * 0.055f; paint.color = 0x50000000
            for (i in 0..5) { val x = speaker.left + speaker.width() * (0.06f + i * 0.165f); cv.drawLine(x + speaker.width() * 0.1f, speaker.top + speaker.height() * 0.1f, x - speaker.width() * 0.05f, speaker.bottom - speaker.height() * 0.1f, paint) }
            paint.style = Paint.Style.FILL; cv.restore()
        } else { paint.color = 0x60000000; for (i in 0..5) for (k in 0..3) if ((i != 0 && i != 5) || (k != 0 && k != 3)) cv.drawCircle(speaker.left + speaker.width() * (i + 0.5f) / 6, speaker.top + speaker.height() * (k + 0.5f) / 4, speaker.width() * 0.035f, paint) }
    }

    private fun hit(x: Float, y: Float): Int {
        val ax = x - dx; val ay = y - dy; val d = hypot(ax, ay)
        if (d < dr * 1.4f) {
            if (d < dr * 0.15f) return 0
            var q = 0
            if (abs(ax) > d * 0.38f) q = q or (if (ax > 0) GbBits.RIGHT else GbBits.LEFT)
            if (abs(ay) > d * 0.38f) q = q or (if (ay > 0) GbBits.DOWN else GbBits.UP)
            return q
        }
        if (advance) { if (l.around(x, y, l.height() * 0.12f)) return GbBits.L; if (r.around(x, y, r.height() * 0.12f)) return GbBits.R }
        val da = hypot(x - a.x, y - a.y); val db = hypot(x - b.x, y - b.y)
        // a thumb across both presses both
        if (da < br * 1.45f && db < br * 1.45f) return GbBits.A or GbBits.B
        if (da < br * 1.6f || db < br * 1.6f) return if (da < db) GbBits.A else GbBits.B
        if (select.around(x, y, select.height() * 0.9f)) return GbBits.SELECT
        if (start.around(x, y, start.height() * 0.9f)) return GbBits.START
        return 0
    }
    private fun update() {
        val m = held.values.fold(0) { x, v -> x or v }
        if (m == mask) return
        if (m and mask.inv() != 0) performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
        mask = m; onInput?.invoke(m); invalidate()
    }
    override fun pictureArea(): RectF = screen
    override fun controlAt(x: Float, y: Float) = strip.around(x, y) || hit(x, y) != 0

    override fun onTouchEvent(e: MotionEvent): Boolean {
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN, MotionEvent.ACTION_POINTER_DOWN -> {
                val i = e.actionIndex
                if (strip.around(e.getX(i), e.getY(i), strip.height() * 0.15f)) { onMenu?.invoke(); return true }
                held[e.getPointerId(i)] = hit(e.getX(i), e.getY(i)); update()
            }
            MotionEvent.ACTION_MOVE -> { for (i in 0 until e.pointerCount) { val id = e.getPointerId(i); if (id in held) held[id] = hit(e.getX(i), e.getY(i)) }; update() }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_POINTER_UP -> { held.remove(e.getPointerId(e.actionIndex)); update() }
            MotionEvent.ACTION_CANCEL -> { held.clear(); update() }
        }
        return true
    }
}
