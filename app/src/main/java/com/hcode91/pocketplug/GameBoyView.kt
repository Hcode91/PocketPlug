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
 * The GP32 and the cartridge handhelds of 1989, 1998, 2001 and 2003, after photos and without the maker's name: the grey brick with its
 * two dark red buttons, the slimmer colour one, the wide one with a button on each shoulder, and the silver one that folds.
 * Upright the picture is on top and the controls have the room under it, sideways they stand on both sides of it, for all of them.
 * The strip over the picture tells the cartridge (tap: menu).
 */
@SuppressLint("ViewConstructor", "ClickableViewAccessibility")
class GameBoyView(ctx: Context, kind: Int, private val fw: Int, private val fh: Int) : View(ctx), SkinPicture {
    companion object { const val GREY = 0; const val COLOUR = 1; const val ADVANCE = 2; const val GP32 = 3; const val SP = 4 }
    /** ADVANCE and SP are two cases of the same machine: one can be put in the other's while it runs */
    var kind = kind
        set(v) { if (v != field) { field = v; col = colours(); if (width > 0) onSizeChanged(width, height, width, height); postInvalidate() } }
    /** the SP's light button */
    var onLight: (() -> Unit)? = null
    var onInput: ((Int) -> Unit)? = null
    var onMenu: (() -> Unit)? = null
    var label: String? = null
        set(v) { field = v; postInvalidate() }
    var externalMask = 0
        set(v) { if (v != field) { field = v; postInvalidate() } }

    private class Col(val body: Long, val low: Long, val lens: Long, val lensLow: Long, val button: Long, val buttonLow: Long, val pill: Long, val ink: Long, val desk: Long)
    private var col = colours()
    private fun colours() = when (kind) {
        GREY -> Col(0xFFD0CCC8, 0xFFB8B4B0, 0xFF96919A, 0xFF7E7983, 0xFF9A2A64, 0xFF701746, 0xFF9C9795, 0xFF34348A, 0xFF50545A)
        COLOUR -> Col(0xFF17A6BA, 0xFF047F90, 0xFF33373D, 0xFF25282D, 0xFF675E5C, 0xFF403938, 0xFF5C5654, 0xFF064F5B, 0xFF2B3A40)
        GP32 -> Col(0xFFF3F5F9, 0xFFCBD1DA, 0xFFA2A4A8, 0xFF77797D, 0xFF9A9DA2, 0xFF6C6F75, 0xFFA6AAB0, 0xFF6F737B, 0xFF363A46)
        SP -> Col(0xFFC6C2C1, 0xFF9C9796, 0xFF1B1C20, 0xFF0C0D0F, 0xFFBBBDBE, 0xFF8D9092, 0xFFB0B2B3, 0xFF5E5A59, 0xFF4B443D)
        else -> Col(0xFF6557AC, 0xFF463A80, 0xFF2A2A2D, 0xFF151517, 0xFFE4E4E6, 0xFFB3B3B9, 0xFFD6D6DA, 0xFFD3CDF0, 0xFF26283A)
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
    private val l = RectF(); private val r = RectF(); private val select = RectF(); private val start = RectF(); private val speaker = RectF(); private val light = RectF()
    /** small round SELECT and START buttons, and where their words are: -1 left, 1 right, 0 over them */
    private val round get() = advance; private var selectWord = 0; private var startWord = 0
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
        tall = h > w * 1.1f; lean = if (kind != GREY || !tall) 0f else -25f; light.setEmpty()
        fun dot(q: RectF, x: Float, y: Float, rr: Float) = q.set(x - rr, y - rr, x + rr, y + rr)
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
            val rr = minOf(w * 0.04f, room * 0.055f); val under = dy + dr
            when (kind) {
                ADVANCE -> { dot(select, w * 0.33f, minOf(under + room * 0.13f, bottom - rr * 6.5f), rr); dot(start, w * 0.33f, minOf(select.centerY() + rr * 3.4f, bottom - rr * 2), rr); selectWord = -1; startWord = -1 }
                GP32 -> { dot(start, w * 0.3f, under + room * 0.1f, rr * 1.1f); dot(select, w * 0.7f, start.centerY(), rr * 1.1f); startWord = -1; selectWord = 1
                    val d = minOf(w * 0.24f, bottom - start.bottom - room * 0.06f); val y = (start.bottom + bottom) / 2; speaker.set(w * 0.77f - d / 2, y - d / 2, w * 0.77f + d / 2, y + d / 2) }
                SP -> { val y = minOf(bottom - rr * 2.2f, under + room * 0.24f); dot(select, w * 0.42f, y, rr * 1.1f); dot(start, w * 0.62f, y, rr * 1.1f); selectWord = 0; startWord = 0
                    dot(light, w * 0.5f, top + room * 0.06f, rr * 0.8f); val d = minOf(w * 0.13f, room * 0.12f); speaker.set(w * 0.52f - d / 2, dy + dr * 0.95f, w * 0.52f + d / 2, dy + dr * 0.95f + d) }
            }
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
            val rr = minOf(h * 0.036f, s * 0.11f)
            when (kind) {
                ADVANCE -> { dot(select, s * 0.68f, h * 0.79f, rr); dot(start, s * 0.68f, h * 0.91f, rr); selectWord = -1; startWord = -1; speaker.set(w - s * 0.78f, h * 0.78f, w - s * 0.26f, h * 0.93f) }
                GP32 -> { dot(start, s * 0.68f, h * 0.77f, rr); dot(select, w - s * 0.68f, h * 0.77f, rr); startWord = -1; selectWord = 1; val d = minOf(s * 0.5f, h * 0.15f); speaker.set(w - s * 0.5f - d / 2, h * 0.9f - d / 2, w - s * 0.5f + d / 2, h * 0.9f + d / 2) }
                SP -> { dot(select, s * 0.52f, h * 0.87f, rr * 1.2f); dot(start, w - s * 0.52f, h * 0.87f, rr * 1.2f); selectWord = 0; startWord = 0; speaker.setEmpty() }
            }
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
        val rad = m * (if (kind == GP32) 0.18f else if (kind == SP) 0.06f else if (advance) 0.13f else 0.05f); val big = m * (if (kind == GREY) 0.2f else 0.13f)
        val shape = Path().apply { addRoundRect(body, if (advance) FloatArray(8) { rad } else floatArrayOf(rad, rad, rad, rad, big, big, if (kind == GREY) rad else big, if (kind == GREY) rad else big), Path.Direction.CW) }
        paint.color = Color.BLACK; paint.shader = LinearGradient(0f, body.top, 0f, body.bottom, c(col.body), c(col.low), Shader.TileMode.CLAMP); cv.drawPath(shape, paint); paint.shader = null
        line.color = 0x40FFFFFF; line.strokeWidth = maxOf(1f, m * 0.005f); cv.save(); cv.clipPath(shape); cv.drawPath(shape, line)
        if (kind == GREY) { // the seam under the top edge
            line.color = 0x30000000; val y = strip.centerY(); cv.drawLine(body.left, y, strip.left - m * 0.02f, y, line); cv.drawLine(strip.right + m * 0.02f, y, body.right, y, line)
        }
        cv.restore()
        if (kind == SP) folding(cv, m)
        slab(cv, strip, strip.height() * 0.32f, c(0x40000000), c(0x22000000)); words(cv, "≡  " + (label ?: "MENU"), strip.centerX(), strip.centerY(), strip.width() * 0.92f, strip.height() * 0.5f, c(if (kind == GREY || kind == GP32 || kind == SP) 0xFF2E2F35 else 0xFFF2F2F6))
        // the glass
        val lr = m * 0.03f; val lc = if (advance || kind == COLOUR) lr * 1.6f else m * 0.09f
        val glass = Path().apply { addRoundRect(lens, floatArrayOf(lr, lr, lr, lr, lc, lc, if (kind == GREY) lr else lc, if (kind == GREY) lr else lc), Path.Direction.CW) }
        paint.color = Color.BLACK; paint.shader = LinearGradient(0f, lens.top, 0f, lens.bottom, c(col.lens), c(col.lensLow), Shader.TileMode.CLAMP); cv.drawPath(glass, paint); paint.shader = null
        if (kind == GREY) { val y = (lens.top + screen.top) / 2; for ((i, k) in longArrayOf(0xFF8C2F5D, 0xFF2F2F7A).withIndex()) { line.color = c(k); line.strokeWidth = m * 0.006f; val q = y + (i * 2 - 1) * m * 0.006f; cv.drawLine(lens.left + m * 0.035f, q, lens.right - m * 0.035f, q, line) } }
        paint.color = c(if (src.width() > baseW || kind != GREY) 0xFF000000 else 0xFF7E8A2E); cv.drawRect(screen, paint)
        cv.drawBitmap(frame, src, dst, smooth)
        // the power light
        val lx = (lens.left + screen.left) / 2; paint.color = c(0xFFFF3B30)
        if (screen.left - lens.left > m * 0.03f) { val y = screen.top + screen.height() * 0.36f; cv.drawCircle(lx, y, m * 0.011f, paint)
            if (tall && (kind == GREY || kind == COLOUR)) words(cv, if (kind == GREY) "BATTERY" else "POWER", lx, y + m * 0.032f, (screen.left - lens.left) * 0.8f, m * 0.016f, c(0xFFDAD8DE)) }

        if (kind == GP32) { // a cross of its own on a round hollow, which tips the way it's pushed
            paint.color = 0x22000000; cv.drawCircle(dx, dy, dr * 1.08f, paint); line.color = 0x50FFFFFF; line.strokeWidth = dr * 0.04f; cv.drawCircle(dx, dy, dr * 1.08f, line)
            paint.color = Color.BLACK; paint.shader = RadialGradient(dx, dy - dr * 0.4f, dr * 1.5f, c(0xFFB4B7BC), c(0xFF7C8086), Shader.TileMode.CLAMP); cv.drawCircle(dx, dy, dr, paint); paint.shader = null
            val sx = dx + dr * 0.06f * ((if (on and GbBits.RIGHT != 0) 1 else 0) - (if (on and GbBits.LEFT != 0) 1 else 0)); val sy = dy + dr * 0.06f * ((if (on and GbBits.DOWN != 0) 1 else 0) - (if (on and GbBits.UP != 0) 1 else 0))
            val leaf = Path().apply { for (k in 0..3) addCircle(sx + dr * 0.36f * intArrayOf(0, 1, 0, -1)[k], sy + dr * 0.36f * intArrayOf(-1, 0, 1, 0)[k], dr * 0.4f, Path.Direction.CW); fillType = Path.FillType.WINDING }
            paint.color = 0x50000000; cv.save(); cv.translate(0f, dr * 0.06f); cv.drawPath(leaf, paint); cv.restore()
            paint.color = Color.BLACK; paint.shader = LinearGradient(0f, sy - dr * 0.8f, 0f, sy + dr * 0.8f, c(0xFFA9ACB1), c(0xFF84878D), Shader.TileMode.CLAMP); cv.drawPath(leaf, paint); paint.shader = null
            line.color = 0x45000000; line.strokeWidth = dr * 0.03f; cv.drawPath(Path().apply { for (k in 0..3) { val one = Path().apply { addCircle(sx + dr * 0.36f * intArrayOf(0, 1, 0, -1)[k], sy + dr * 0.36f * intArrayOf(-1, 0, 1, 0)[k], dr * 0.4f, Path.Direction.CW) }; op(one, Path.Op.UNION) } }, line)
            for ((n, bit) in intArrayOf(GbBits.UP, GbBits.RIGHT, GbBits.DOWN, GbBits.LEFT).withIndex()) { cv.save(); cv.rotate(90f * n, sx, sy)
                if (on and bit != 0) { paint.color = 0x60FFFFFF; cv.drawCircle(sx, sy - dr * 0.36f, dr * 0.36f, paint) }
                paint.color = c(0xFF5C6067); cv.drawPath(tri(sx, sy - dr * 0.5f, dr * 0.1f), paint); cv.restore() }
        } else {
        // the cross in its hollow
        if (kind == SP) { paint.color = 0x1E000000; cv.drawCircle(dx, dy, dr * 1.16f, paint); line.color = 0x60FFFFFF; line.strokeWidth = dr * 0.05f; cv.drawCircle(dx, dy, dr * 1.16f, line) }
        val arm = dr * 0.33f; val cross = Path().apply { addRoundRect(RectF(dx - arm, dy - dr, dx + arm, dy + dr), dr * 0.09f, dr * 0.09f, Path.Direction.CW); addRoundRect(RectF(dx - dr, dy - arm, dx + dr, dy + arm), dr * 0.09f, dr * 0.09f, Path.Direction.CW); fillType = Path.FillType.WINDING }
        val crossTop = when (kind) { SP -> 0xFFBBBDBE; ADVANCE -> 0xFFE2E2E5; COLOUR -> 0xFF7A706D; else -> 0xFF35363B }; val crossLow = when (kind) { SP -> 0xFF94979A; ADVANCE -> 0xFFB9B9BF; COLOUR -> 0xFF4D4543; else -> 0xFF17181B }
        line.color = 0x66000000; line.strokeWidth = dr * 0.07f; cv.drawPath(cross, line)
        paint.color = 0x55000000; cv.save(); cv.translate(0f, dr * 0.06f); cv.drawPath(cross, paint); cv.restore()
        paint.color = Color.BLACK; paint.shader = LinearGradient(0f, dy - dr, 0f, dy + dr, c(crossTop), c(crossLow), Shader.TileMode.CLAMP); cv.drawPath(cross, paint); paint.shader = null
        for ((n, bit) in intArrayOf(GbBits.UP, GbBits.RIGHT, GbBits.DOWN, GbBits.LEFT).withIndex()) {
            cv.save(); cv.rotate(90f * n, dx, dy)
            if (on and bit != 0) { paint.color = 0x60FFFFFF; cv.drawRoundRect(RectF(dx - arm, dy - dr, dx + arm, dy - arm), dr * 0.09f, dr * 0.09f, paint) }
            if (kind == COLOUR) { paint.color = c(0xFF3A3331); cv.drawPath(tri(dx, dy - dr * 0.68f, dr * 0.17f), paint) }
            line.color = 0x38000000; line.strokeWidth = dr * 0.035f; if (kind == GREY) for (k in 0..2) cv.drawLine(dx - arm * 0.6f, dy - dr * (0.84f - k * 0.13f), dx + arm * 0.6f, dy - dr * (0.84f - k * 0.13f), line)
            cv.restore()
        }
        if (kind != SP) { paint.color = 0x28000000; cv.drawCircle(dx, dy, arm * 0.62f, paint) }
        }

        // B and A in their slanting hollow
        if (kind == SP) { paint.style = Paint.Style.STROKE; paint.strokeCap = Paint.Cap.ROUND; paint.strokeWidth = br * 2.72f; paint.color = 0x70FFFFFF; cv.drawLine(b.x, b.y, a.x, a.y, paint); paint.strokeWidth = br * 2.58f; paint.color = c(0xFFA8A4A3); cv.drawLine(b.x, b.y, a.x, a.y, paint); paint.style = Paint.Style.FILL }
        for ((p, bit, n) in listOf(Triple(b, GbBits.B, "B"), Triple(a, GbBits.A, "A"))) {
            val dn = on and bit != 0
            paint.color = 0x50000000; cv.drawCircle(p.x, p.y + br * 0.1f, br * 1.03f, paint)
            paint.color = Color.BLACK; paint.shader = RadialGradient(p.x - br * 0.3f, p.y - br * 0.4f, br * 1.5f, if (dn) c(0xFFF2C14E) else c(col.button), if (dn) c(0xFFB98A20) else c(col.buttonLow), Shader.TileMode.CLAMP)
            cv.drawCircle(p.x, p.y + (if (dn) br * 0.06f else 0f), br, paint); paint.shader = null
            if (kind == GREY) words(cv, n, p.x, p.y + br * 1.5f, br, br * 0.6f, c(col.ink)) else words(cv, n, p.x, p.y, br, br * 0.75f, c(when (kind) { GP32 -> 0xFF44474D; SP -> 0xFF6F7274; ADVANCE -> 0xFF8C8C94; else -> 0xFFB5ABA8 }))
        }
        for ((q, bit, n) in listOf(Triple(select, GbBits.SELECT, "SELECT"), Triple(start, GbBits.START, "START"))) {
            val dn = on and bit != 0
            if (round) {
                val rr = q.width() / 2; val x = q.centerX(); val y = q.centerY(); val at = if (n == "SELECT") selectWord else startWord; val side = if (kind == GP32) 2.1f else 2.2f
                if (kind == ADVANCE) { val t = RectF(x - rr * 7.1f, y - rr * 0.95f, x + rr * 1.5f, y + rr * 0.95f); t.left = maxOf(t.left, body.left + rr * 0.6f); slab(cv, t, rr, 0x26000000, 0x14000000) }
                paint.color = 0x2A000000; cv.drawCircle(x, y, rr * 1.4f, paint); if (kind == SP) { line.color = 0x60FFFFFF; line.strokeWidth = rr * 0.1f; cv.drawCircle(x, y, rr * 1.45f, line) }
                paint.color = Color.BLACK; paint.shader = RadialGradient(x - rr * 0.3f, y - rr * 0.4f, rr * 1.6f, if (dn) c(0xFFF2C14E) else c(col.button), if (dn) c(0xFFB98A20) else c(col.buttonLow), Shader.TileMode.CLAMP); cv.drawCircle(x, y, rr, paint); paint.shader = null
                if (at == 0) words(cv, n, x, y - rr * 2.1f, rr * 4.2f, rr * 0.95f, c(col.ink))
                else { val room = if (at < 0) x - body.left - rr * 2.4f else body.right - x - rr * 2.4f; val ww = minOf(rr * 4.4f, room); words(cv, n, x + at * (rr * side * 0.8f + ww / 2), y, ww, rr * 1.05f, c(col.ink)) }
                continue
            }
            cv.save(); cv.rotate(lean, q.centerX(), q.centerY())
            slab(cv, RectF(q).apply { inset(-q.height() * 0.28f, -q.height() * 0.28f) }, q.height(), 0x26000000, 0x12000000)
            slab(cv, q, q.height() / 2, if (dn) c(0xFFF2C14E) else c(col.pill), if (dn) c(0xFFB98A20) else c(col.pill))
            words(cv, n, q.centerX(), q.bottom + q.height() * 0.85f, q.width(), q.height() * 0.8f, c(col.ink)); cv.restore()
        }
        if (advance) for ((q, bit, n) in listOf(Triple(l, GbBits.L, "L"), Triple(r, GbBits.R, "R"))) {
            val dn = on and bit != 0; slab(cv, q, q.height() * 0.4f, if (dn) c(0xFFF2C14E) else c(if (kind == SP) 0xFFB3AFAE else if (kind == GP32) 0xFFD5D9E0 else 0xFFDADADF), if (dn) c(0xFFB98A20) else c(if (kind == SP) 0xFF8B8786 else if (kind == GP32) 0xFFA9AEB8 else 0xFFA6A6AF)); words(cv, n, q.centerX(), q.centerY(), q.width(), q.height() * 0.55f, c(0xFF3E3F55))
        }
        if (!light.isEmpty) { val rr = light.width() / 2; paint.color = 0x2A000000; cv.drawCircle(light.centerX(), light.centerY(), rr * 1.35f, paint); slab(cv, light, rr, c(0xFFB0B2B3), c(0xFF8D9092)); line.color = c(0xFF6F7274); line.strokeWidth = rr * 0.12f
            cv.drawCircle(light.centerX(), light.centerY(), rr * 0.24f, line); for (k in 0..7) { cv.save(); cv.rotate(45f * k, light.centerX(), light.centerY()); cv.drawLine(light.centerX(), light.centerY() - rr * 0.42f, light.centerX(), light.centerY() - rr * 0.6f, line); cv.restore() } }
        if (speaker.isEmpty) return
        fun dots(q: RectF, n: Int, size: Float, disc: Boolean) { paint.color = 0x90000000.toInt(); for (i in 0 until n) for (k in 0 until n) { val x = (i + 0.5f) / n - 0.5f; val y = (k + 0.5f) / n - 0.5f; if (if (disc) hypot(x, y) < 0.5f else abs(x) + abs(y) < 0.8f) cv.drawCircle(q.centerX() + x * q.width(), q.centerY() + y * q.height(), q.width() * size, paint) } }
        when (kind) {
            GREY -> { // slanting slits
                cv.save(); cv.clipRect(speaker); paint.style = Paint.Style.STROKE; paint.strokeWidth = speaker.width() * 0.055f; paint.color = c(0xB0201C1A)
                for (i in 0..5) { val x = speaker.left + speaker.width() * (0.06f + i * 0.165f); cv.drawLine(x + speaker.width() * 0.1f, speaker.top + speaker.height() * 0.1f, x - speaker.width() * 0.05f, speaker.bottom - speaker.height() * 0.1f, paint) }
                paint.style = Paint.Style.FILL; cv.restore()
            }
            ADVANCE -> { val t = speaker.height() * 0.035f; for (i in 0..5) { val y = speaker.top + speaker.height() * (i + 0.5f) / 6; paint.color = 0x90100C24.toInt(); cv.drawRoundRect(RectF(speaker.left + speaker.width() * 0.02f * i, y - t, speaker.right - speaker.width() * 0.03f * i, y + t), t, t, paint) } }
            GP32 -> { dots(speaker, 10, 0.022f, true); dots(RectF(width - speaker.right, speaker.top, width - speaker.left, speaker.bottom), 10, 0.022f, true) }
            SP -> dots(speaker, 5, 0.035f, false)
            else -> dots(speaker, 7, 0.032f, false)
        }
    }
    private fun tri(x: Float, y: Float, k: Float) = Path().apply { moveTo(x, y - k * 0.7f); lineTo(x + k, y + k * 0.7f); lineTo(x - k, y + k * 0.7f); close() }
    /** the lid, the hinge with a shoulder button at each end, and the lower half; sideways the lid stands between the two halves of it */
    private fun folding(cv: Canvas, m: Float) {
        val e = m * 0.014f; line.strokeWidth = maxOf(1f, m * 0.004f)
        if (tall) {
            paint.color = c(col.desk); cv.drawRect(0f, lens.bottom + e * 1.6f, width.toFloat(), l.top + e, paint)
            slab(cv, RectF(body.left, body.top, body.right, lens.bottom + e * 1.6f), m * 0.05f, c(0xFFC9C5C4), c(0xFFADA8A7))
            val bar = RectF(body.left + m * 0.02f, l.top, body.right - m * 0.02f, l.bottom); slab(cv, bar, bar.height() * 0.3f, c(0xFFD2CECD), c(0xFF7F7A79))
            line.color = 0x80000000.toInt(); cv.drawLine(width / 2f, bar.top, width / 2f, bar.bottom, line)
        } else {
            val lid = RectF(lens.left - e * 1.6f, body.top, lens.right + e * 1.6f, body.bottom); paint.color = 0x60000000; cv.drawRoundRect(RectF(lid).apply { inset(-e * 0.35f, 0f) }, m * 0.03f, m * 0.03f, paint)
            slab(cv, lid, m * 0.03f, c(0xFFC9C5C4), c(0xFFADA8A7))
        }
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
        // the nearer of the two
        val far = select.height() * 0.9f; val s1 = select.around(x, y, far); val s2 = start.around(x, y, far)
        if (s1 || s2) return if (s1 && (!s2 || hypot(x - select.centerX(), y - select.centerY()) < hypot(x - start.centerX(), y - start.centerY()))) GbBits.SELECT else GbBits.START
        return 0
    }
    private fun update() {
        val m = held.values.fold(0) { x, v -> x or v }
        if (m == mask) return
        if (m and mask.inv() != 0) performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
        mask = m; onInput?.invoke(m); invalidate()
    }
    override fun pictureArea(): RectF = screen
    override fun controlAt(x: Float, y: Float) = strip.around(x, y) || !light.isEmpty && light.around(x, y) || hit(x, y) != 0

    override fun onTouchEvent(e: MotionEvent): Boolean {
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN, MotionEvent.ACTION_POINTER_DOWN -> {
                val i = e.actionIndex
                if (strip.around(e.getX(i), e.getY(i), strip.height() * 0.15f)) { onMenu?.invoke(); return true }
                if (!light.isEmpty && light.around(e.getX(i), e.getY(i), light.width() * 0.4f)) { performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP); onLight?.invoke(); return true }
                held[e.getPointerId(i)] = hit(e.getX(i), e.getY(i)); update()
            }
            MotionEvent.ACTION_MOVE -> { for (i in 0 until e.pointerCount) { val id = e.getPointerId(i); if (id in held) held[id] = hit(e.getX(i), e.getY(i)) }; update() }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_POINTER_UP -> { held.remove(e.getPointerId(e.actionIndex)); update() }
            MotionEvent.ACTION_CANCEL -> { held.clear(); update() }
        }
        return true
    }
}
