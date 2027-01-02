package com.hcode91.pocketplug

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.*
import android.view.HapticFeedbackConstants
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.View
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.hypot

/**
 * The Atari Lynx, the first handheld with a colour screen, and the Milton Bradley Microvision, the first with cartridges: both drawn
 * after photos, without the makers' names.
 *
 * The Lynx: a long dark grey case with round ends, the cross in its black ring on the left, three small keys in a column beside the screen,
 * and on the right B and A twice, above and below the loudspeaker, for holding it either way up. Upright the picture is on top. Games that
 * were held upright bring a picture of 102 x 160. The Microvision: tall and tan between two black ends, the screen on top, the blue keys
 * under it (those a game doesn't use are only outlined) and the knob on the black end below; sideways the knob is on the left, the keys on the right.
 *
 * Bits as in cores/atarilynx/atarilynx.h and cores/microvision/microvision.h.
 */
@SuppressLint("ViewConstructor", "ClickableViewAccessibility")
class CartHandheldView(ctx: Context, val lynx: Boolean, private val fw: Int, private val fh: Int) : View(ctx), SkinPicture {
    var onInput: ((Int) -> Unit)? = null
    /** the knob, -1 to 1, or null when it's let go of */
    var onKnob: ((Float?) -> Unit)? = null
    var onMenu: (() -> Unit)? = null
    var label: String? = null
        set(v) { field = v; postInvalidate() }
    var externalMask = 0
        set(v) { if (v != field) { field = v; postInvalidate() } }
    /** Microvision: which keys the cartridge has, whether it uses the knob, and where that is (0 to 255) */
    var state = 0
        set(v) { if (v != field) { field = v; postInvalidate() } }

    companion object { private const val KNOB = 1 shl 20 }
    fun keyBit(code: Int): Int = if (lynx) when (code) {
        KeyEvent.KEYCODE_DPAD_UP -> 1; KeyEvent.KEYCODE_DPAD_DOWN -> 2; KeyEvent.KEYCODE_DPAD_LEFT -> 4; KeyEvent.KEYCODE_DPAD_RIGHT -> 8
        KeyEvent.KEYCODE_BUTTON_A, KeyEvent.KEYCODE_BUTTON_Y, KeyEvent.KEYCODE_X -> 16; KeyEvent.KEYCODE_BUTTON_B, KeyEvent.KEYCODE_BUTTON_X, KeyEvent.KEYCODE_Z -> 32
        KeyEvent.KEYCODE_BUTTON_L1, KeyEvent.KEYCODE_1 -> 64; KeyEvent.KEYCODE_BUTTON_R1, KeyEvent.KEYCODE_2 -> 128
        KeyEvent.KEYCODE_BUTTON_START, KeyEvent.KEYCODE_ENTER -> 256
        else -> 0
    } else when (code) {
        in KeyEvent.KEYCODE_1..KeyEvent.KEYCODE_9 -> 1 shl (code - KeyEvent.KEYCODE_1); KeyEvent.KEYCODE_MINUS -> 1 shl 9; KeyEvent.KEYCODE_0 -> 1 shl 10; KeyEvent.KEYCODE_EQUALS -> 1 shl 11
        KeyEvent.KEYCODE_DPAD_LEFT -> if (usesKnob) 1 shl 12 else 1 shl 3; KeyEvent.KEYCODE_DPAD_RIGHT -> if (usesKnob) 1 shl 13 else 1 shl 5; KeyEvent.KEYCODE_DPAD_UP -> 1 shl 1; KeyEvent.KEYCODE_DPAD_DOWN -> 1 shl 7
        KeyEvent.KEYCODE_BUTTON_A, KeyEvent.KEYCODE_SPACE -> 1 shl 10; KeyEvent.KEYCODE_BUTTON_B -> 1 shl 11; KeyEvent.KEYCODE_BUTTON_X -> 1 shl 9; KeyEvent.KEYCODE_BUTTON_Y -> 1 shl 4
        KeyEvent.KEYCODE_BUTTON_L1 -> 1; KeyEvent.KEYCODE_BUTTON_R1 -> 1 shl 2; KeyEvent.KEYCODE_BUTTON_START, KeyEvent.KEYCODE_ENTER -> 1 shl 11; KeyEvent.KEYCODE_BUTTON_SELECT -> 1 shl 9
        else -> 0
    }
    val usesKnob get() = state and 1 != 0

    private fun c(v: Long) = v.toInt()
    private val frame = Bitmap.createBitmap(fw, fh, Bitmap.Config.ARGB_8888); private var pw = fw; private var ph = if (lynx) 102 else fh
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG); private val smooth = Paint(Paint.FILTER_BITMAP_FLAG)
    private val line = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    private val text = Paint(Paint.ANTI_ALIAS_FLAG).apply { textAlign = Paint.Align.CENTER; typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD) }
    private val body = RectF(); private val glass = RectF(); private val screen = RectF(); private val strip = RectF(); private val face = RectF()
    private var dx = 0f; private var dy = 0f; private var dr = 0f; private var br = 0f
    private val a = PointF(); private val b = PointF(); private val a2 = PointF(); private val b2 = PointF(); private val holes = RectF(); private var column = false; private val small = Array(3) { RectF() }; private val keys = Array(12) { RectF() }
    private val held = HashMap<Int, Int>(); private var mask = 0
    private var turn = 0f; private var from = 0f; private var start = 0f

    fun updateFrame(f: IntArray, w: Int = fw, h: Int = fh) {
        if (f.size < fw * fh || w !in 1..fw || h !in 1..fh) return
        frame.setPixels(f, 0, fw, 0, 0, fw, fh)
        if (w != pw || h != ph) { pw = w; ph = h; fitPicture() }
        postInvalidate()
    }
    /** the picture within its glass: across, or upright for the games held that way */
    private fun fitPicture() { val e = minOf(glass.width(), glass.height()) * 0.05f; val r = pw.toFloat() / ph; val h = minOf(glass.height() - e * 2, (glass.width() - e * 2) / r); val w = h * r; screen.set(glass.centerX() - w / 2, glass.centerY() - h / 2, glass.centerX() + w / 2, glass.centerY() + h / 2) }

    override fun onSizeChanged(vw: Int, vh: Int, ow: Int, oh: Int) {
        letGo(); a2.set(-1e6f, 0f); b2.set(-1e6f, 0f); holes.setEmpty(); column = false
        val w = vw.toFloat(); val h = vh.toFloat(); val g = minOf(w, h) * 0.015f; body.set(g, g, w - g, h - g); val up = h > w * 1.1f
        if (lynx) {
            fun smalls(l: Float, r: Float, y: Float, kh: Float) { val s = (r - l) / 3; for ((i, q) in small.withIndex()) q.set(l + s * i + s * 0.1f, y, l + s * (i + 1) - s * 0.1f, y + kh) }
            if (up) {
                strip.set(w * 0.14f, g * 2.6f, w * 0.86f, g * 2.6f + minOf(h * 0.05f, w * 0.1f))
                val gh = minOf(h * 0.44f, w * 0.72f); val t = strip.bottom + w * 0.03f; glass.set(w * 0.05f, t, w * 0.95f, t + gh)
                val room = h - g - glass.bottom; val kh = minOf(room * 0.11f, w * 0.1f); smalls(w * 0.14f, w * 0.86f, glass.bottom + room * 0.07f, kh)
                val at = small[0].bottom + kh * 0.4f; val free = h - g - at; dr = minOf(w * 0.23f, free * 0.38f); dx = w * 0.28f; dy = at + free * 0.47f
                br = minOf(w * 0.095f, free * 0.16f); a.set(w * 0.86f, dy - br * 0.35f); b.set(w * 0.63f, dy + br * 0.35f)
                holes.set(w * 0.34f, h - g - free * 0.13f, w * 0.66f, h - g - free * 0.04f)
            } else {
                // the three keys stand in a column right of the screen, the buttons in two pairs
                strip.set(w * 0.34f, g * 1.8f, w * 0.66f, g * 1.8f + h * 0.07f); column = true
                val s = minOf(w * 0.215f, h * 0.52f); val t = strip.bottom + h * 0.025f; val cw = minOf(w * 0.085f, h * 0.17f); glass.set(s, t, w - s - cw - g, h - g * 3f)
                val kh = h * 0.085f; for ((i, q) in small.withIndex()) { val y = glass.top + glass.height() * (0.24f + 0.29f * i); q.set(glass.right + g * 1.2f, y - kh / 2, glass.right + g * 1.2f + cw, y + kh / 2) }
                dr = minOf(s * 0.42f, h * 0.28f); dx = s * 0.52f; dy = h * 0.44f
                val l = small[0].right + g; val room = w - g * 2f - l; br = minOf(room * 0.235f, h * 0.115f); val x1 = l + room * 0.25f; val x2 = l + room * 0.76f
                b.set(x1, h * 0.25f); a.set(x2, h * 0.25f + br * 0.15f); b2.set(x1, h * 0.79f); a2.set(x2, h * 0.79f - br * 0.15f); holes.set(l + room * 0.12f, h * 0.25f + br * 1.6f, w - g * 2f - room * 0.1f, h * 0.79f - br * 1.6f)
            }
        } else {
            fun twelve(r: RectF) { val kw = r.width() / 3; val kh = r.height() / 4; for ((i, k) in keys.withIndex()) k.set(r.left + kw * (i % 3) + kw * 0.07f, r.top + kh * (i / 3) + kh * 0.09f, r.left + kw * (i % 3 + 1) - kw * 0.07f, r.top + kh * (i / 3 + 1) - kh * 0.09f) }
            if (up) {
                val m = minOf(w * 0.94f, h * 0.56f); body.set(w / 2 - m / 2, g, w / 2 + m / 2, h - g)
                strip.set(body.left + m * 0.12f, g * 2.4f, body.right - m * 0.12f, g * 2.4f + minOf(h * 0.045f, w * 0.09f))
                val s = minOf(m * 0.66f, h * 0.34f); val t = strip.bottom + h * 0.015f; glass.set(w / 2 - s / 2, t, w / 2 + s / 2, t + s)
                dr = minOf(m * 0.17f, h * 0.085f); dx = body.right - m * 0.25f; dy = h - g - dr * 1.25f
                face.set(body.left + m * 0.07f, glass.bottom + h * 0.02f, body.right - m * 0.07f, dy - dr * 1.25f); twelve(RectF(face).apply { inset(m * 0.02f, h * 0.008f) })
            } else {
                strip.set(w * 0.34f, g * 1.8f, w * 0.66f, g * 1.8f + h * 0.075f)
                val s = minOf(h - strip.bottom - g * 5, w * 0.42f); glass.set(w / 2 - s / 2, strip.bottom + g * 1.5f, w / 2 + s / 2, strip.bottom + g * 1.5f + s)
                dr = minOf(glass.left * 0.36f, h * 0.25f); dx = glass.left * 0.52f; dy = h * 0.58f
                val l = glass.right + w * 0.015f; face.set(l, h * 0.08f, w - g - w * 0.01f, h * 0.94f); twelve(RectF(face).apply { inset(w * 0.006f, h * 0.02f) })
            }
        }
        fitPicture()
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
        val m = minOf(width, height).toFloat(); val on = mask or externalMask
        cv.drawColor(c(if (lynx) 0xFF8B97A3 else 0xFF6C7A78))
        if (lynx) drawLynx(cv, m, on) else drawMicrovision(cv, m, on)
        slab(cv, strip, strip.height() * 0.3f, c(0xFF2C2D31), c(0xFF1C1D20)); text.color = c(0xFFE4E4E2); fit(cv, "≡  " + (label ?: "MENU"), strip.centerX(), strip.centerY(), strip.width() * 0.92f, strip.height() * 0.5f)
        cv.drawBitmap(frame, Rect(0, 0, pw, ph), screen, smooth)
    }

    private fun drawLynx(cv: Canvas, m: Float, on: Int) {
        slab(cv, body, m * (if (column) 0.3f else 0.12f), c(0xFF68696C), c(0xFF454649))
        line.color = 0x30FFFFFF; line.strokeWidth = maxOf(1f, m * 0.005f); cv.drawRoundRect(RectF(body).apply { inset(m * 0.012f, m * 0.012f) }, m * (if (column) 0.288f else 0.108f), m * (if (column) 0.288f else 0.108f), line)
        // the raised plate round the screen and its four screws; the loudspeaker's holes
        val plate = RectF(glass.left - m * 0.03f, glass.top - m * 0.03f, if (column) small[0].right + m * 0.012f else glass.right + m * 0.03f, if (column) glass.bottom + m * 0.03f else small[0].bottom + m * 0.03f)
        slab(cv, plate, m * 0.01f, c(0xFF626366), c(0xFF505154)); line.color = 0x50000000; line.strokeWidth = m * 0.003f; cv.drawRoundRect(plate, m * 0.01f, m * 0.01f, line)
        if (!holes.isEmpty) { paint.color = c(0xFF222326); val d = m * 0.019f; val nx = (holes.width() / d).toInt(); val ny = (holes.height() / d).toInt(); for (i in 0..nx) for (k in 0..ny) cv.drawCircle(holes.left + holes.width() * i / maxOf(1, nx), holes.top + holes.height() * k / maxOf(1, ny), m * 0.0045f, paint) }
        slab(cv, glass, m * 0.006f, c(0xFF0E0E10), c(0xFF060607))
        paint.color = c(0xFF1C1B1C); cv.drawCircle(dx, dy, dr * 1.14f, paint)
        slab(cv, RectF(dx - dr, dy - dr, dx + dr, dy + dr), dr, c(0xFF232427), c(0xFF0C0D0E))
        for (n in 0..3) {
            val bit = intArrayOf(1, 8, 2, 4)[n]; val h = on and bit != 0; cv.save(); cv.rotate(90f * n, dx, dy)
            slab(cv, RectF(dx - dr * 0.3f, dy - dr * 0.94f, dx + dr * 0.3f, dy), dr * 0.08f, c(if (h) 0xFFE8B84A else 0xFF3A3B3F), c(if (h) 0xFFC79A2A else 0xFF1C1D20))
            paint.color = 0x90FFFFFF.toInt(); cv.drawPath(Path().apply { moveTo(dx, dy - dr * 0.82f); lineTo(dx - dr * 0.14f, dy - dr * 0.58f); lineTo(dx + dr * 0.14f, dy - dr * 0.58f); close() }, paint); cv.restore()
        }
        paint.color = c(0xFF2A2B2E); cv.drawRect(dx - dr * 0.28f, dy - dr * 0.28f, dx + dr * 0.28f, dy + dr * 0.28f, paint)
        for ((p, q) in listOf(a to ("A" to 16), b to ("B" to 32), a2 to ("A" to 16), b2 to ("B" to 32))) {
            if (p.x < 0) continue
            val h = on and q.second != 0; paint.color = c(0xFF2A2B2F); cv.drawCircle(p.x, p.y, br * 1.13f, paint)
            paint.shader = RadialGradient(p.x - br * 0.3f, p.y - br * 0.4f, br * 1.5f, c(if (h) 0xFFFFE08A else 0xFF4A4B4F), c(if (h) 0xFFC79A2A else 0xFF08080A), Shader.TileMode.CLAMP); cv.drawCircle(p.x, p.y, br, paint); paint.shader = null
            text.color = c(if (h) 0xFF22221E else 0xFFF09A22); fit(cv, q.first, p.x, p.y, br, br * 0.9f)
        }
        for ((i, r) in small.withIndex()) {
            val h = on and intArrayOf(64, 256, 128)[i] != 0; val rad = r.height() * 0.4f; paint.color = c(0xFF2A2B2F); cv.drawRoundRect(RectF(r).apply { inset(-r.height() * 0.08f, -r.height() * 0.08f) }, rad, rad, paint)
            slab(cv, r, rad, c(if (h) 0xFFFFE08A else 0xFF3E3F42), c(if (h) 0xFFC79A2A else 0xFF1E1F22)); text.color = c(if (h) 0xFF22221E else 0xFFF09A22); fit(cv, listOf("OPTION 1", "PAUSE", "OPTION 2")[i], r.centerX(), r.centerY(), r.width() * 0.88f, r.height() * 0.42f)
        }
    }

    private fun drawMicrovision(cv: Canvas, m: Float, on: Int) {
        slab(cv, body, m * 0.045f, c(0xFFC8AA8A), c(0xFFA88A6A)); val up = height > width * 1.1f
        // the black ends: over the screen, and where the knob is
        cv.save(); cv.clipPath(Path().apply { addRoundRect(body, m * 0.045f, m * 0.045f, Path.Direction.CW) }); paint.color = c(0xFF2A231E)
        if (up) { cv.drawRect(body.left, body.top, body.right, strip.bottom + height * 0.006f, paint); cv.drawRect(body.left, dy - dr * 1.3f, body.right, body.bottom, paint) } else { cv.drawRect(body.left, body.top, glass.left - m * 0.06f, body.bottom, paint); cv.drawRect(body.right - m * 0.02f, body.top, body.right, body.bottom, paint) }
        cv.restore()
        // the cartridge's plate, a little sunk, and the window with its blue, red, orange and yellow edge
        line.color = 0x50503820; line.strokeWidth = m * 0.004f; cv.drawRoundRect(face, m * 0.02f, m * 0.02f, line)
        slab(cv, RectF(glass).apply { inset(-m * 0.03f, -m * 0.03f) }, m * 0.03f, c(0xFF8E7052), c(0xFFD6BA9A)); paint.color = c(0xFFEDE8DC); cv.drawRoundRect(RectF(glass).apply { inset(-m * 0.014f, -m * 0.014f) }, m * 0.016f, m * 0.016f, paint)
        val e = glass.width() * 0.035f; for ((n, k) in longArrayOf(0xFF2456A8, 0xFFD8432E, 0xFFEE8A2E, 0xFFF2C83A).withIndex()) { paint.color = c(k); val t = glass.bottom - glass.height() * (if (n == 0) 0.55f else 0.55f + 0.1f * n); val q = if (n == 0) glass.bottom else t + glass.height() * 0.1f; cv.drawRect(glass.left, t, glass.left + e, q, paint); cv.drawRect(glass.right - e, t, glass.right, q, paint) }
        paint.color = c(0xFF2456A8); cv.drawRect(glass.left, glass.bottom - e, glass.right, glass.bottom, paint); paint.color = c(0xFFAEB3A4); cv.drawRect(RectF(glass).apply { inset(e, e) }, paint)
        val has = state shr 16 and 0xfff
        for ((i, k) in keys.withIndex()) {
            val h = on and (1 shl i) != 0; val there = has == 0 || has shr i and 1 != 0; val r = minOf(k.width(), k.height()) * 0.12f
            if (!there) { line.color = 0x30302820; line.strokeWidth = m * 0.004f; cv.drawRoundRect(k, r, r, line); continue }
            slab(cv, k, r, c(if (h) 0xFFFFE08A else 0xFF3E78C8), c(if (h) 0xFFC79A2A else 0xFF1F4E98)); line.color = 0x50FFFFFF; line.strokeWidth = m * 0.003f; cv.drawRoundRect(RectF(k).apply { inset(r * 0.5f, r * 0.5f) }, r, r, line)
            text.color = c(if (h) 0xFF22221E else 0xFFFFFFFF); fit(cv, "${i + 1}", k.centerX(), k.centerY(), k.width() * 0.7f, minOf(k.height(), k.width()) * 0.5f)
        }
        // the knob, as far round as the game has it
        val live = usesKnob || state == 0; paint.color = c(0xFF120E0B); cv.drawCircle(dx, dy, dr * 1.1f, paint)
        paint.shader = RadialGradient(dx - dr * 0.3f, dy - dr * 0.4f, dr * 1.6f, c(if (live) 0xFF5A504A else 0xFF3A332E), c(0xFF17120F), Shader.TileMode.CLAMP); cv.drawCircle(dx, dy, dr, paint); paint.shader = null
        cv.save(); cv.rotate(((state shr 8 and 255) / 255f - 0.5f) * 270f, dx, dy)
        for (i in 0..23) { cv.save(); cv.rotate(15f * i, dx, dy); line.color = 0x60000000; line.strokeWidth = dr * 0.04f; cv.drawLine(dx, dy - dr * 0.97f, dx, dy - dr * 0.82f, line); cv.restore() }
        paint.color = c(if (live) 0xFFF2EDE0 else 0xFF8A857A); cv.drawRoundRect(RectF(dx - dr * 0.05f, dy - dr * 0.78f, dx + dr * 0.05f, dy - dr * 0.35f), dr * 0.05f, dr * 0.05f, paint); cv.restore()
    }

    private fun hit(x: Float, y: Float): Int {
        val ax = x - dx; val ay = y - dy; val d = hypot(ax, ay)
        if (lynx) {
            if (d < dr * 1.3f) return if (d < dr * 0.15f) 0 else (if (abs(ax) > d * 0.38f) (if (ax > 0) 8 else 4) else 0) or (if (abs(ay) > d * 0.38f) (if (ay > 0) 2 else 1) else 0)
            val p = minOf(hypot(x - a.x, y - a.y), hypot(x - a2.x, y - a2.y)); val q = minOf(hypot(x - b.x, y - b.y), hypot(x - b2.x, y - b2.y))
            if (minOf(p, q) < br * 1.45f) return if (abs(p - q) < br * 0.3f) 48 else if (p < q) 16 else 32
            val i = small.indexOfFirst { it.around(x, y, it.height() * 0.2f) }
            return if (i >= 0) intArrayOf(64, 256, 128)[i] else 0
        }
        if (d < dr * 1.25f) return KNOB
        val i = keys.indexOfFirst { it.around(x, y, it.height() * 0.06f) }
        return if (i >= 0) 1 shl i else 0
    }
    // the knob turns with the finger going round it, or simply left and right
    private fun angle(x: Float, y: Float) = Math.toDegrees(atan2((y - dy).toDouble(), (x - dx).toDouble())).toFloat()
    private fun knob(x: Float, y: Float, first: Boolean) {
        val n = angle(x, y)
        if (first) { turn = ((state shr 8 and 255) / 255f) * 2 - 1; start = x }
        else { var s = n - from; if (s > 180) s -= 360f; if (s < -180) s += 360f
            val slide = (x - start) / (dr * 1.6f); start = x
            turn = (turn + (if (hypot(x - dx, y - dy) > dr * 0.45f && hypot(x - dx, y - dy) < dr * 1.5f) s / 135f else slide)).coerceIn(-1f, 1f) }
        from = n; onKnob?.invoke(turn)
    }
    private fun update() {
        val m = held.values.fold(0) { s, v -> s or v } and KNOB.inv(); if (m == mask) return
        if (m and mask.inv() != 0) performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
        mask = m; onInput?.invoke(m); invalidate()
    }
    private fun letGo() { if (held.containsValue(KNOB)) onKnob?.invoke(null); held.clear(); update() }
    override fun pictureArea(): RectF = if (lynx) glass else screen
    override fun controlAt(x: Float, y: Float) = strip.contains(x, y) || hit(x, y) != 0
    override fun onTouchEvent(e: MotionEvent): Boolean {
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN, MotionEvent.ACTION_POINTER_DOWN -> {
                val i = e.actionIndex; val x = e.getX(i); val y = e.getY(i)
                if (strip.contains(x, y)) { onMenu?.invoke(); return true }
                val v = hit(x, y); if (v == KNOB && held.containsValue(KNOB)) return true
                held[e.getPointerId(i)] = v; if (v == KNOB) knob(x, y, true); update()
            }
            MotionEvent.ACTION_MOVE -> { for (i in 0 until e.pointerCount) { val p = e.getPointerId(i); val v = held[p] ?: continue; if (v == KNOB) knob(e.getX(i), e.getY(i), false) else held[p] = hit(e.getX(i), e.getY(i)).let { if (it == KNOB) 0 else it } }; update() }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_POINTER_UP -> { if (held.remove(e.getPointerId(e.actionIndex)) == KNOB) onKnob?.invoke(null); update() }
            MotionEvent.ACTION_CANCEL -> letGo()
        }
        return true
    }
}
