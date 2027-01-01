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

/** The handhelds with cartridges and a grey screen that share [PocketLcdView]. */
enum class PocketLook(val letters: List<String>, val small: List<Pair<String, Int>>, val pen: Boolean) {
    /** Epoch Game Pocket Computer */
    GAMEPOCK(listOf("1", "2", "3", "4"), listOf("SELECT" to 256, "START" to 512), false),
    /** Tiger Game.com */
    GAMECOM(listOf("A", "B", "C", "D"), listOf("MENU" to 256, "SOUND" to 1024, "PAUSE" to 512), true);

    companion object { fun of(id: String) = if (id == "gamecom") GAMECOM else GAMEPOCK }
}

/**
 * A handheld with its cross on the left, four buttons on the right and a few small keys under the screen, without the maker's name.
 * Sideways it fills the screen as it's held; upright the picture is on top and the controls have the room under it. The strip over
 * the picture tells the cartridge (tap: menu). The Game.com's screen is touched as with its stylus.
 *
 * Bits as in cores/gamepock/gamepock.h and cores/gamecom/gamecom.h.
 */
@SuppressLint("ViewConstructor", "ClickableViewAccessibility")
class PocketLcdView(ctx: Context, val look: PocketLook, private val fw: Int, private val fh: Int) : View(ctx), SkinPicture {
    var onInput: ((Int) -> Unit)? = null
    /** where the stylus is, -1 to 1, or null when it's lifted */
    var onPen: ((PointF?) -> Unit)? = null
    var onMenu: (() -> Unit)? = null
    var label: String? = null
        set(v) { field = v; postInvalidate() }
    var externalMask = 0
        set(v) { if (v != field) { field = v; postInvalidate() } }

    companion object {
        const val LEFT = 1; const val RIGHT = 2; const val UP = 4; const val DOWN = 8
        private const val PEN = 1 shl 20
    }
    fun keyBit(code: Int): Int = when (code) {
        KeyEvent.KEYCODE_DPAD_UP -> UP; KeyEvent.KEYCODE_DPAD_DOWN -> DOWN; KeyEvent.KEYCODE_DPAD_LEFT -> LEFT; KeyEvent.KEYCODE_DPAD_RIGHT -> RIGHT
        KeyEvent.KEYCODE_BUTTON_A, KeyEvent.KEYCODE_Z, KeyEvent.KEYCODE_SPACE, KeyEvent.KEYCODE_1 -> 16
        KeyEvent.KEYCODE_BUTTON_B, KeyEvent.KEYCODE_X, KeyEvent.KEYCODE_2 -> 32
        KeyEvent.KEYCODE_BUTTON_X, KeyEvent.KEYCODE_A, KeyEvent.KEYCODE_3 -> 64
        KeyEvent.KEYCODE_BUTTON_Y, KeyEvent.KEYCODE_S, KeyEvent.KEYCODE_4 -> 128
        KeyEvent.KEYCODE_BUTTON_START, KeyEvent.KEYCODE_ENTER -> 512
        KeyEvent.KEYCODE_BUTTON_SELECT, KeyEvent.KEYCODE_TAB -> 256
        KeyEvent.KEYCODE_BUTTON_R1 -> if (look.pen) 1024 else 0
        else -> 0
    }

    private class Col(val body: Long, val low: Long, val glass: Long, val ring: Long, val cross: Long, val crossLow: Long, val button: Long, val buttonLow: Long, val ink: Long, val word: Long, val desk: Long)
    private val col = if (look == PocketLook.GAMEPOCK) Col(0xFFF7F7F5, 0xFFDEDEDA, 0xFFC4C6C8, 0xFFE9E9E6, 0xFF4A4C4C, 0xFF2A2C2C, 0xFF3A3A3C, 0xFF151517, 0xFFD8D8D8, 0xFFE4E4E2, 0xFF5E6E7E)
        else Col(0xFFC9C8C3, 0xFFA6A5A0, 0xFF8D8C88, 0xFF8D8C88, 0xFF44464C, 0xFF232529, 0xFF44464C, 0xFF232529, 0xFFE6E6E6, 0xFF33343A, 0xFF5B6470)

    private fun c(v: Long) = v.toInt()
    private val frame = Bitmap.createBitmap(fw, fh, Bitmap.Config.ARGB_8888)
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG); private val smooth = Paint(Paint.FILTER_BITMAP_FLAG)
    private val line = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    private val text = Paint(Paint.ANTI_ALIAS_FLAG).apply { textAlign = Paint.Align.CENTER; typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD) }
    private val body = RectF(); private val glass = RectF(); private val screen = RectF(); private val strip = RectF(); private val speaker = RectF()
    private var dx = 0f; private var dy = 0f; private var dr = 0f; private var br = 0f
    private val buttons = Array(4) { PointF() }; private val smallAt = look.small.map { RectF() }
    private val held = HashMap<Int, Int>(); private var mask = 0

    fun updateFrame(f: IntArray) { if (f.size >= fw * fh) { frame.setPixels(f, 0, fw, 0, 0, fw, fh); postInvalidate() } }

    override fun onSizeChanged(vw: Int, vh: Int, ow: Int, oh: Int) {
        letGo()
        val w = vw.toFloat(); val h = vh.toFloat(); val g = minOf(w, h) * 0.015f; val ratio = fw.toFloat() / fh
        body.set(g, g, w - g, h - g)
        fun four(x: Float, y: Float, d: Float) {
            // the Game Pocket Computer's stand in a square, the Game.com's in two slanting pairs
            val lean = if (look.pen) d * 0.12f else 0f
            buttons[0].set(x - d, y - d * 0.9f + lean); buttons[1].set(x + d, y - d * 0.9f - lean); buttons[2].set(x - d, y + d * 0.9f + lean); buttons[3].set(x + d, y + d * 0.9f - lean)
        }
        fun small(l: Float, r: Float, y: Float, kh: Float) { val n = smallAt.size; val s = (r - l) / n; for ((i, q) in smallAt.withIndex()) q.set(l + s * i + s * 0.1f, y, l + s * (i + 1) - s * 0.1f, y + kh) }
        if (h > w * 1.1f) {
            strip.set(w * 0.14f, g * 2.6f, w * 0.86f, g * 2.6f + minOf(h * 0.05f, w * 0.1f))
            val sw = minOf(w * 0.86f, h * 0.45f * ratio); val sh = sw / ratio; val t = strip.bottom + w * 0.05f; val e = w * 0.03f
            screen.set(w / 2 - sw / 2, t, w / 2 + sw / 2, t + sh); glass.set(screen.left - e, t - e, screen.right + e, screen.bottom + e)
            val room = h - g - glass.bottom; val kh = minOf(room * 0.1f, w * 0.09f); small(w * 0.2f, w * 0.8f, glass.bottom + room * 0.06f, kh)
            val a = smallAt[0].bottom + kh * 0.4f; val free = h - g - a
            dr = minOf(w * 0.22f, free * 0.36f); dx = w * 0.27f; dy = a + free * (if (look.pen) 0.38f else 0.46f); br = minOf(w * 0.085f, free * 0.13f); four(w * 0.745f, dy, br * 1.25f)
            speaker.set(w * 0.42f, h - g - free * 0.16f, w * 0.58f, h - g - free * 0.05f)
        } else {
            strip.set(w * 0.3f, g * 1.8f, w * 0.7f, g * 1.8f + h * 0.075f)
            val side = if (w > h * 1.6f) 0.21f else 0.23f; val e = h * 0.022f
            val sh = minOf(h * 0.68f, (w * (1 - 2 * side) - e * 2) / ratio); val sw = sh * ratio; val t = strip.bottom + e * 1.7f
            screen.set(w / 2 - sw / 2, t, w / 2 + sw / 2, t + sh); glass.set(screen.left - e, t - e, screen.right + e, screen.bottom + e)
            val kh = minOf(h * 0.08f, (h - glass.bottom) * 0.45f); small(w / 2 - h * 0.42f, w / 2 + h * 0.42f, glass.bottom + (h - g - glass.bottom - kh) * 0.35f, kh)
            val s = glass.left; dr = minOf(s * 0.41f, h * 0.27f); dx = s * 0.53f; dy = h * (if (look.pen) 0.5f else 0.67f)
            br = minOf(s * 0.17f, h * 0.1f); four(w - s * 0.53f, dy, br * 1.22f)
            speaker.set(s * 0.3f, h * 0.06f, s * 0.76f, h * 0.2f)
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
        cv.drawColor(c(col.desk)); val m = minOf(width, height).toFloat(); val on = mask or externalMask
        slab(cv, body, m * (if (look.pen) 0.1f else 0.045f), c(col.body), c(col.low))
        line.color = 0x38FFFFFF; line.strokeWidth = maxOf(1f, m * 0.005f); cv.drawRoundRect(RectF(body).apply { inset(m * 0.01f, m * 0.01f) }, m * (if (look.pen) 0.092f else 0.038f), m * (if (look.pen) 0.092f else 0.038f), line)
        if (look.pen) {
            // the dark half below, with a wave for an edge and the stylus lying in it
            val up = height > width * 1.1f; val l = if (up) body.bottom - (body.bottom - smallAt[0].bottom) * 0.34f else height * 0.8f; val mid = if (up) l + height * 0.02f else glass.bottom + (body.bottom - glass.bottom) * 0.12f
            cv.save(); cv.clipPath(Path().apply { addRoundRect(body, m * 0.1f, m * 0.1f, Path.Direction.CW) })
            val p = Path().apply { moveTo(body.left, l); cubicTo(width * 0.2f, l, width * 0.22f, mid, width * 0.4f, mid); lineTo(width * 0.6f, mid); cubicTo(width * 0.78f, mid, width * 0.8f, l, body.right, l); lineTo(body.right, body.bottom); lineTo(body.left, body.bottom); close() }
            paint.shader = LinearGradient(0f, l, 0f, body.bottom, c(0xFF44474D), c(0xFF2C2E33), Shader.TileMode.CLAMP); cv.drawPath(p, paint); paint.shader = null; line.color = c(0xFF1C1D21); cv.drawPath(p, line); cv.restore()
            if (up) { val y = (l + body.bottom) / 2 + height * 0.012f; cv.drawPath(Path().apply { moveTo(width * 0.2f, y); quadTo(width * 0.5f, y - height * 0.022f, width * 0.8f, y); quadTo(width * 0.5f, y + height * 0.022f, width * 0.2f, y) }, paint.apply { color = c(0xFF17181B) }) }
            else { paint.color = c(0xFF5E5D59); for (i in 0..6) for (k in 0..3) if ((i + k) % 7 != 0 || i in 1..5) cv.drawCircle(speaker.left + speaker.width() * (i + 0.5f * (k % 2)) / 6.5f, speaker.top + speaker.height() * k / 3f, m * 0.006f, paint) }
            // the hollows the buttons stand in, two and two
            paint.color = c(0xFFB4B3AE); line.color = c(0xFF8A8985); for (i in intArrayOf(0, 2)) { val a = buttons[i]; val b = buttons[i + 1]; paint.style = Paint.Style.STROKE; paint.strokeCap = Paint.Cap.ROUND; paint.color = c(0xFF8A8985); paint.strokeWidth = br * 2.75f; cv.drawLine(a.x, a.y, b.x, b.y, paint); paint.color = c(0xFFBAB9B4); paint.strokeWidth = br * 2.6f; cv.drawLine(a.x, a.y, b.x, b.y, paint); paint.style = Paint.Style.FILL }
        } else {
            // the black field round the screen, edged in silver below, and the orange line round the glass
            val up = height > width * 1.1f; val e = m * 0.02f; val side = if (up) smallAt[0].bottom + m * 0.03f else dy - dr * 1.25f
            val f = RectF(body.left + e, body.top + e, body.right - e, side); val mid = RectF(glass.left - m * 0.03f, f.top, glass.right + m * 0.03f, body.bottom - e)
            paint.color = c(0xFFB9BBBC); cv.drawRect(f.left, f.bottom, f.right, f.bottom + m * 0.014f, paint); if (!up) cv.drawRect(mid.left - m * 0.012f, f.bottom, mid.right + m * 0.012f, mid.bottom, paint)
            paint.color = c(0xFF141415); cv.drawRoundRect(f, m * 0.01f, m * 0.01f, paint); if (!up) cv.drawRect(mid, paint)
            line.color = c(0xFFE0581E); line.strokeWidth = m * 0.006f; cv.drawRect(RectF(glass).apply { inset(-m * 0.014f, -m * 0.014f) }, line)
        }
        slab(cv, strip, strip.height() * 0.3f, c(if (look.pen) 0xFFB4B3AE else 0xFF26262A), c(if (look.pen) 0xFFD0CFCA else 0xFF1A1A1D)); text.color = c(col.word)
        fit(cv, "≡  " + (label ?: "MENU"), strip.centerX(), strip.centerY(), strip.width() * 0.92f, strip.height() * 0.5f)
        slab(cv, glass, m * (if (look.pen) 0.012f else 0.004f), c(col.glass), c(if (look.pen) 0xFFB9B8B3 else 0xFFAEB0B2)); cv.drawBitmap(frame, null, screen, smooth)
        // the cross
        paint.color = c(col.ring); cv.drawCircle(dx, dy, dr * 1.06f, paint)
        line.color = 0x30000000; line.strokeWidth = dr * 0.02f; cv.drawCircle(dx, dy, dr * 1.06f, line)
        run { slab(cv, RectF(dx - dr, dy - dr, dx + dr, dy + dr), dr, c(col.cross), c(col.crossLow)) }
        for ((n, bit) in intArrayOf(UP, RIGHT, DOWN, LEFT).withIndex()) {
            cv.save(); cv.rotate(90f * n, dx, dy); val h = on and bit != 0
            if (look.pen || h) { paint.color = c(if (h) 0xFFE8B84A else 0xFF505259); cv.drawRoundRect(RectF(dx - dr * 0.29f, dy - dr * 0.92f, dx + dr * 0.29f, dy), dr * 0.07f, dr * 0.07f, paint) }
            paint.color = 0x90FFFFFF.toInt(); cv.drawPath(Path().apply { moveTo(dx, dy - dr * 0.8f); lineTo(dx - dr * 0.13f, dy - dr * 0.57f); lineTo(dx + dr * 0.13f, dy - dr * 0.57f); close() }, paint); cv.restore()
        }
        if (look.pen) { paint.color = c(0xFF505259); cv.drawRect(dx - dr * 0.27f, dy - dr * 0.27f, dx + dr * 0.27f, dy + dr * 0.27f, paint) }
        for ((i, p) in buttons.withIndex()) {
            val h = on and (16 shl i) != 0
            if (!look.pen) { // square keys with a light edge in front
                val q = RectF(p.x - br * 0.85f, p.y - br * 0.85f, p.x + br * 0.85f, p.y + br * 0.85f); slab(cv, q, br * 0.1f, c(0xFF8C8C8E), c(0xFFA9A9AB)); slab(cv, RectF(q.left + br * 0.05f, q.top, q.right - br * 0.05f, q.bottom - br * 0.35f), br * 0.08f, c(if (h) 0xFFFFE08A else col.button), c(if (h) 0xFFC79A2A else col.buttonLow))
                text.color = c(if (h) 0xFF22221E else col.ink); fit(cv, look.letters[i], p.x, p.y - br * 0.17f, br * 1.2f, br * 0.8f); continue
            }
            paint.color = c(col.ring); cv.drawCircle(p.x, p.y, br * 1.12f, paint)
            paint.shader = RadialGradient(p.x - br * 0.3f, p.y - br * 0.4f, br * 1.5f, c(if (h) 0xFFFFE08A else col.button), c(if (h) 0xFFC79A2A else col.buttonLow), Shader.TileMode.CLAMP); cv.drawCircle(p.x, p.y, br, paint); paint.shader = null
            text.color = c(if (h) 0xFF22221E else col.ink); fit(cv, look.letters[i], p.x, p.y, br * 1.4f, br * 0.95f)
        }
        for ((i, r) in smallAt.withIndex()) {
            val h = on and look.small[i].second != 0; val rad = r.height() * 0.4f
            paint.color = c(col.ring); cv.drawRoundRect(RectF(r).apply { inset(-r.height() * 0.07f, -r.height() * 0.07f) }, rad, rad, paint)
            slab(cv, r, rad, c(if (h) 0xFFFFE08A else if (look.pen) 0xFF45B3BE else 0xFF5A5A5E), c(if (h) 0xFFC79A2A else if (look.pen) 0xFF258390 else 0xFF38383B)); text.color = c(if (h) 0xFF22221E else 0xFFFFFFFF); fit(cv, look.small[i].first, r.centerX(), r.centerY(), r.width() * 0.86f, r.height() * 0.44f)
        }
    }

    private fun hit(x: Float, y: Float): Int {
        val ax = x - dx; val ay = y - dy; val d = hypot(ax, ay)
        if (d < dr * 1.25f) return if (d < dr * 0.15f) 0 else (if (abs(ax) > d * 0.38f) (if (ax > 0) RIGHT else LEFT) else 0) or (if (abs(ay) > d * 0.38f) (if (ay > 0) DOWN else UP) else 0)
        val n = buttons.indices.minByOrNull { hypot(x - buttons[it].x, y - buttons[it].y) }!!
        if (hypot(x - buttons[n].x, y - buttons[n].y) < br * 1.5f) return 16 shl n
        val i = smallAt.indexOfFirst { it.around(x, y, it.height() * 0.2f) }
        return if (i >= 0) look.small[i].second else 0
    }
    private fun pen(x: Float, y: Float) { onPen?.invoke(PointF(((x - screen.left) / screen.width() * 2 - 1).coerceIn(-1f, 1f), ((y - screen.top) / screen.height() * 2 - 1).coerceIn(-1f, 1f))) }
    private fun update() {
        val m = held.values.fold(0) { a, v -> a or v } and PEN.inv(); if (m == mask) return
        if (m and mask.inv() != 0) performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
        mask = m; onInput?.invoke(m); invalidate()
    }
    private fun letGo() { if (held.containsValue(PEN)) onPen?.invoke(null); held.clear(); update() }
    override fun pictureArea(): RectF = screen
    override fun controlAt(x: Float, y: Float) = strip.contains(x, y) || hit(x, y) != 0
    override fun onTouchEvent(e: MotionEvent): Boolean {
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN, MotionEvent.ACTION_POINTER_DOWN -> {
                val i = e.actionIndex; val x = e.getX(i); val y = e.getY(i)
                if (strip.contains(x, y)) { onMenu?.invoke(); return true }
                if (look.pen && screen.contains(x, y)) { if (!held.containsValue(PEN)) { held[e.getPointerId(i)] = PEN; pen(x, y) } } else held[e.getPointerId(i)] = hit(x, y)
                update()
            }
            MotionEvent.ACTION_MOVE -> { for (i in 0 until e.pointerCount) { val p = e.getPointerId(i); val v = held[p] ?: continue; if (v == PEN) pen(e.getX(i), e.getY(i)) else held[p] = hit(e.getX(i), e.getY(i)) }; update() }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_POINTER_UP -> { if (held.remove(e.getPointerId(e.actionIndex)) == PEN) onPen?.invoke(null); update() }
            MotionEvent.ACTION_CANCEL -> letGo()
        }
        return true
    }
}
