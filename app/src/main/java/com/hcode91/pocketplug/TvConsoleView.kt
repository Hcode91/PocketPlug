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

/** The consoles that share [TvConsoleView]: which bit each part of their controller is (as in the cores' headers) and their colours. */
enum class ConsoleLook(val up: Int, val down: Int, val left: Int, val right: Int, val one: Int, val two: Int) {
    A2600(1, 2, 4, 8, 16, 32), A5200(1, 2, 4, 8, 16, 32), A7800(1, 2, 4, 8, 16, 32), PV1000(32, 4, 16, 8, 64, 128),
    /** its handle is pushed down (one) and pulled up (two), and turned */
    CHANNELF(8, 4, 2, 1, 128, 64),
    /** the Intellivision: a disc of sixteen ways, three buttons at the sides (two is the lower left one, [three] the lower right) and a keypad */
    INTV(4, 8, 1, 2, 16, 32), INTV2(4, 8, 1, 2, 16, 32), INTVECS(4, 8, 1, 2, 16, 32), SCV(4, 8, 1, 2, 16, 32),
    /** three buttons in a row, twelve keys under them */
    JAGUAR(1, 2, 4, 8, 16, 32);

    val isIntv get() = this == INTV || this == INTV2 || this == INTVECS
    val three get() = if (isIntv || this == JAGUAR) 64 else 0
    /** its stick goes every way, not just eight */
    val analog get() = this == A5200 || isIntv
    val keys get() = if (isIntv) listOf("1", "2", "3", "4", "5", "6", "7", "8", "9", "CLEAR", "0", "ENTER") else if (this == SCV) listOf("7", "8", "9", "4", "5", "6", "1", "2", "3", "0", "CL", "EN") else KEYS
    /** what the core calls the nth key */
    fun keyCode(n: Int) = if (this == SCV) intArrayOf(7, 8, 9, 4, 5, 6, 1, 2, 3, 0, 10, 11)[n] else if (isIntv || this == JAGUAR) (if (n < 9) n + 1 else intArrayOf(10, 0, 11)[n - 9]) else n

    /** a switch of the console: a bit while it's held, or a key of the core's (5200) */
    class Part(val name: String, val bit: Int, val key: Int = -1)
    val parts: List<Part> get() = when (this) {
        A2600 -> listOf(Part("SELECT", 1 shl 16), Part("RESET", 1 shl 17))
        A5200 -> listOf(Part("START", 0, 12), Part("PAUSE", 0, 13), Part("RESET", 0, 14))
        A7800 -> listOf(Part("PAUSE", 1 shl 18), Part("SELECT", 1 shl 16), Part("RESET", 1 shl 17))
        PV1000 -> listOf(Part("SELECT", 1), Part("START", 2))
        CHANNELF -> listOf(Part("RESET", 1 shl 20), Part("1 TIME", 1 shl 16), Part("2 MODE", 1 shl 17), Part("3 HOLD", 1 shl 18), Part("4 START", 1 shl 19))
        INTV, INTV2 -> emptyList()
        INTVECS -> listOf(Part("KEYBOARD", 0))
        SCV -> listOf(Part("PAUSE", 1 shl 28))
        JAGUAR -> listOf(Part("OPTION", 1 shl 16), Part("PAUSE", 1 shl 17))
    }

    companion object {
        fun of(id: String) = when (id) { "a2600" -> A2600; "a5200" -> A5200; "a7800" -> A7800; "channelf" -> CHANNELF; "intv" -> INTV; "intv2" -> INTV2; "intvecs" -> INTVECS; "scv" -> SCV; "jaguar" -> JAGUAR; else -> PV1000 }
        val KEYS = listOf("1", "2", "3", "4", "5", "6", "7", "8", "9", "*", "0", "#")
        /** the Computer Module's keyboard, as 64 + row * 8 + bit */
        internal val BOARD: List<List<Pair<String, Int>>> = listOf(
            listOf("ESC" to 68, "1" to 108, "2" to 101, "3" to 100, "4" to 93, "5" to 92, "6" to 85, "7" to 84, "8" to 77, "9" to 76, "0" to 69, "RTN" to 70),
            listOf("CTL" to 110, "Q" to 107, "W" to 99, "E" to 102, "R" to 91, "T" to 94, "Y" to 83, "U" to 86, "I" to 75, "O" to 78, "P" to 67, "↑" to 106),
            listOf("←" to 64, "A" to 111, "S" to 98, "D" to 103, "F" to 90, "G" to 95, "H" to 82, "J" to 87, "K" to 74, "L" to 79, ";" to 66, "→" to 109),
            listOf("SHIFT" to 119, "Z" to 97, "X" to 96, "C" to 89, "V" to 88, "B" to 81, "N" to 80, "M" to 73, "," to 72, "." to 65, "SPACE" to 104, "↓" to 105))
    }
}

/**
 * A console from the years of joysticks, after photos and without the makers' names: the television, the console with its cartridge and
 * its switches, and the controller: a stick (all of its way on the 5200), one or two fire buttons, a keypad where the machine or the game
 * has one, and for the 2600's paddle games a dial. Upright they stand under each other; sideways the picture is between stick and buttons.
 */
@SuppressLint("ViewConstructor", "ClickableViewAccessibility")
class TvConsoleView(ctx: Context, val look: ConsoleLook, private val fw: Int, private val fh: Int) : View(ctx), SkinPicture {
    var onInput: ((Int) -> Unit)? = null
    /** the stick (5200) or the dial (2600), -1 to 1 */
    var onAnalog: ((Float, Float) -> Unit)? = null
    /** 0-11 the keypad, 12- the 5200's three keys */
    var onKey: ((Int, Boolean) -> Unit)? = null
    var onMenu: (() -> Unit)? = null
    var label: String? = null
        set(v) { field = v; postInvalidate() }
    var externalMask = 0
        set(v) { if (v != field) { field = v; postInvalidate() } }
    /** what the 2600's game is played with: 0 joystick, 1 paddles, 2 keypad, 3 joystick and keypad */
    var kind = 0
        set(v) { if (v != field) { field = v; if (width > 0) place(width, height); postInvalidate() } }

    /** the Computer Module's keyboard instead of the controller */
    var board = false
        set(v) { if (v != field) { letGo(); field = v; if (width > 0) place(width, height); postInvalidate() } }

    private class Col(val box: Long, val boxLow: Long, val band: Long, val desk: Long, val fire: Long, val fireLow: Long, val ink: Long)
    private val col = when (look) {
        ConsoleLook.A2600 -> Col(0xFF26262A, 0xFF121214, 0xFFB5682E, 0xFFC9CDCC, 0xFFE0382E, 0xFF9C1D17, 0xFFEE8A2A)
        ConsoleLook.A5200 -> Col(0xFF26272A, 0xFF101113, 0xFFC4C6C8, 0xFFD9DADC, 0xFFE4532A, 0xFFA8341A, 0xFFEDE24A)
        ConsoleLook.A7800 -> Col(0xFF2A2A2D, 0xFF131315, 0xFFCFD1D3, 0xFF5C6070, 0xFFE8402C, 0xFFA82417, 0xFFF2F2F2)
        ConsoleLook.CHANNELF -> Col(0xFF2B2E2C, 0xFF161817, 0xFF5A2E20, 0xFFB9B2A4, 0xFF3A3C3E, 0xFF161718, 0xFFE8D9A8)
        ConsoleLook.INTV -> Col(0xFF473A36, 0xFF2A211F, 0xFFC9AE86, 0xFFBDB4A4, 0xFF54463F, 0xFF2E2420, 0xFFD9C3A0)
        ConsoleLook.INTV2, ConsoleLook.INTVECS -> Col(0xFFDDDCE0, 0xFFAEADB3, 0xFF2C2C2E, 0xFF55587A, 0xFF4A4A4E, 0xFF242427, 0xFFF0F0F2)
        ConsoleLook.SCV -> Col(0xFFE9E9E8, 0xFFBFBFBE, 0xFF2D2E33, 0xFF8894A2, 0xFFF08A30, 0xFFC05E10, 0xFF9A9A98)
        ConsoleLook.JAGUAR -> Col(0xFF2A2B2E, 0xFF101114, 0xFFB0202A, 0xFF8C8F96, 0xFFD02A30, 0xFF86121A, 0xFFC42A32)
        ConsoleLook.PV1000 -> Col(0xFF26357A, 0xFF111A4A, 0xFF1FA89A, 0xFFD9DCE2, 0xFFEE3A42, 0xFFB01720, 0xFFE9E6D6)
    }

    private fun c(v: Long) = v.toInt()
    private val frame = Bitmap.createBitmap(fw, fh, Bitmap.Config.ARGB_8888); private val px = IntArray(fw * fh)
    private var pw = fw; private var ph = fh
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG); private val smooth = Paint(Paint.FILTER_BITMAP_FLAG)
    private val line = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    private val text = Paint(Paint.ANTI_ALIAS_FLAG).apply { textAlign = Paint.Align.CENTER; typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD) }
    private val tv = RectF(); private val screen = RectF(); private val box = RectF(); private val cart = RectF(); private val menu = RectF(); private val pad = RectF()
    private val partAt = look.parts.map { RectF() }; private val keyAt = Array(12) { RectF() }
    private var dx = 0f; private var dy = 0f; private var dr = 0f
    private val one = PointF(); private val two = PointF(); private var br = 0f
    private val dial = RectF()
    /** the Channel F's handle turned to the left and to the right */
    private val turns = look == ConsoleLook.CHANNELF; private val turnL = PointF(); private val turnR = PointF()
    private fun four(x: Float, y: Float, d: Float) { two.set(x, y - d); one.set(x, y + d); turnL.set(x - d, y); turnR.set(x + d, y) }
    private val rounds get() = listOf(one to look.one, two to look.two) + if (turns) listOf(turnL to 16, turnR to 32) else if (look.three != 0) listOf(turnL to look.three) else emptyList()
    private val boardAt = ConsoleLook.BOARD.map { row -> row.map { RectF() } }; private val shifted = HashSet<Int>()
    private var sx = 0f; private var sy = 0f

    /** what each finger holds: the stick, a button (its bit), part 1000 + n, key 2000 + n, the dial 3000 */
    private val held = HashMap<Int, Int>(); private var mask = 0
    private val keypad get() = !board && (look == ConsoleLook.A5200 || look.isIntv || look == ConsoleLook.SCV || look == ConsoleLook.JAGUAR || look == ConsoleLook.A2600 && kind >= 2)
    private val stick get() = !board && !(look == ConsoleLook.A2600 && (kind == 1 || kind == 2))
    private val hasTwo get() = look != ConsoleLook.A2600

    fun updateFrame(f: IntArray, w: Int, h: Int) { if (f.size < px.size || w !in 1..fw || h !in 1..fh) return; System.arraycopy(f, 0, px, 0, h * fw); pw = w; ph = h; postInvalidate() }

    override fun onSizeChanged(w: Int, h: Int, ow: Int, oh: Int) = place(w, h)

    private fun place(vw: Int, vh: Int) {
        letGo()
        val w = vw.toFloat(); val h = vh.toFloat(); val g = minOf(w, h) * 0.014f
        for (k in keyAt) k.setEmpty(); dial.setEmpty(); pad.setEmpty()
        fun keys(r: RectF) { val kw = r.width() / 3; val kh = r.height() / 4; val m = minOf(kw, kh) * 0.07f
            for (i in 0..11) keyAt[i].set(r.left + kw * (i % 3) + m, r.top + kh * (i / 3) + m, r.left + kw * (i % 3 + 1) - m, r.top + kh * (i / 3 + 1) - m) }
        if (h > w * 1.1f) {
            val e = g * 1.4f; val sw = minOf(w - 2 * g - 2 * e, h * 0.42f / 0.75f); val sh = sw * 0.75f
            screen.set(w / 2 - sw / 2, g + e, w / 2 + sw / 2, g + e + sh); tv.set(screen.left - e, g, screen.right + e, screen.bottom + e * 1.3f)
            box.set(w * 0.03f, tv.bottom + g, w * 0.97f, tv.bottom + g + minOf(w * 0.3f, h * 0.15f))
            pad.set(g, box.bottom + g, w - g, h - g)
            val pwid = pad.width(); val k = pad.height()
            if (look == ConsoleLook.A2600 && kind == 1) { dial.set(pad.left + pwid * 0.04f, pad.top + k * 0.06f, pad.right - pwid * 0.3f, pad.bottom - k * 0.06f); br = minOf(pwid * 0.11f, k * 0.22f); one.set(pad.right - pwid * 0.15f, pad.centerY()) }
            else {
                val tall = keypad && k > pwid * 0.78f
                // room for the keys under stick and buttons, or between them
                val top = if (tall) k * 0.5f else k
                dr = minOf(top * 0.42f, pwid * (if (keypad && !tall) 0.16f else 0.22f)); dx = pad.left + pwid * (if (keypad && !tall) 0.18f else 0.25f); dy = pad.top + top * 0.5f
                br = minOf(top * 0.2f, pwid * (if (keypad && !tall) 0.075f else 0.1f))
                if (hasTwo) { two.set(pad.right - pwid * (if (keypad && !tall) 0.2f else 0.34f), dy + br * 0.7f); one.set(pad.right - pwid * (if (keypad && !tall) 0.09f else 0.13f), dy - br * 0.7f) } else one.set(pad.right - pwid * 0.2f, dy)
                if (turns) { br = minOf(top * 0.15f, pwid * 0.085f); four(pad.right - pwid * 0.26f, dy, br * 1.7f) }
                // the Intellivision's: one above, two below
                if (look.isIntv) { one.set(pad.right - br * 2.55f, dy - br * 1.1f); two.set(one.x - br * 1.25f, dy + br * 1.15f); turnL.set(one.x + br * 1.25f, two.y) }
                // A at the right, then B and C going down to the left
                if (look == ConsoleLook.JAGUAR) { br = minOf(top * 0.17f, pwid * (if (tall) 0.076f else 0.05f)); val s = br * (if (tall) 2.25f else 2.3f); if (tall) { dr = minOf(dr, pwid * 0.18f); dx = pad.left + pwid * 0.21f }
                    one.set(pad.right - br * 1.3f, dy - br * 0.9f); two.set(one.x - s, dy); turnL.set(two.x - s, dy + br * 0.9f) }
                if (board) boardIn(pad)
                if (keypad) { if (!stick) { val kw = minOf(pwid * 0.7f, k * 0.9f); keys(RectF(pad.centerX() - kw / 2, pad.top + k * 0.05f, pad.centerX() + kw / 2, pad.bottom - k * 0.05f)) }
                    else if (tall) { val kh = k * 0.46f; val kw = minOf(pwid * 0.8f, kh * 1.3f); keys(RectF(pad.centerX() - kw / 2, pad.top + top, pad.centerX() + kw / 2, pad.top + top + kh)) }
                    else keys(RectF(pad.left + pwid * 0.365f, pad.top + k * 0.08f, pad.left + pwid * 0.665f, pad.bottom - k * 0.08f)) }
            }
        } else {
            val sh = minOf(h * 0.8f, w * (if (w > h * 1.5f) 0.6f else 0.5f) * 0.75f); val sw = sh / 0.75f; val e = g * 1.2f
            screen.set(w / 2 - sw / 2, g + e, w / 2 + sw / 2, g + e + sh); tv.set(screen.left - e, g, screen.right + e, screen.bottom + e)
            box.set(tv.left, tv.bottom + g * 0.8f, tv.right, minOf(h - g * 0.6f, tv.bottom + g + h * 0.17f))
            val s = tv.left; val r = w - tv.right
            dr = minOf(s * 0.43f, h * 0.29f); dx = s * 0.5f; dy = h * 0.6f
            br = minOf(r * 0.21f, h * 0.13f)
            val by = if (keypad && stick) h * 0.78f else h * 0.58f
            if (hasTwo) { two.set(tv.right + r * 0.28f, by + br * 0.35f); one.set(tv.right + r * 0.73f, by - br * 0.55f) } else one.set(tv.right + r * 0.5f, by)
            if (look.isIntv) { br = minOf(r * 0.17f, h * 0.1f); one.set(tv.right + r * 0.5f, by - br * 0.95f); two.set(tv.right + r * 0.26f, by + br * 1.1f); turnL.set(tv.right + r * 0.74f, by + br * 1.1f) }
            if (look == ConsoleLook.JAGUAR) { br = minOf(r * 0.15f, h * 0.1f); one.set(tv.right + r * 0.82f, by - br * 0.9f); two.set(tv.right + r * 0.5f, by); turnL.set(tv.right + r * 0.18f, by + br * 0.9f) }
            if (board) {
                // the picture moves up to make room for the keys
                val t = h * 0.5f; screen.set(w / 2 - t * 0.9f / 0.75f / 2, g, w / 2 + t * 0.9f / 0.75f / 2, g + t * 0.9f); tv.set(screen.left - g, 0f, screen.right + g, screen.bottom + g)
                box.set(g, h * 0.06f, tv.left - g, h * 0.06f + minOf(h * 0.3f, (tv.left - 2 * g) * 0.55f)); boardIn(RectF(w * 0.04f, tv.bottom + g, w * 0.96f, h - g))
            }
            if (turns) { br = minOf(r * 0.17f, h * 0.1f); four(tv.right + r * 0.5f, by, br * 1.72f) }
            if (keypad) { val kw = r * 0.88f; val kh = if (stick) minOf(h * 0.48f, kw * 1.5f) else minOf(h * 0.85f, kw * 1.4f); val t = if (stick) h * 0.03f else h * 0.5f - kh / 2; keys(RectF(tv.right + r * 0.06f, t, tv.right + r * 0.94f, t + kh)) }
            if (look == ConsoleLook.A2600 && kind == 1) { dial.set(g, h * 0.3f, s - g, h * 0.3f + minOf(s - 2 * g, h * 0.6f)); one.set(tv.right + r * 0.5f, h * 0.58f) }
        }
        // the cartridge in the middle, MENU on its left, the switches on its right
        val bw = box.width(); val bh = box.height()
        cart.set(box.left + bw * 0.2f, box.top + bh * 0.1f, box.left + bw * 0.55f, box.top + bh * 0.52f)
        menu.set(box.left + bw * 0.03f, box.top + bh * 0.12f, box.left + bw * 0.17f, box.top + bh * 0.5f)
        if (turns) cart.right = box.left + bw * 0.47f
        if (look.parts.isEmpty()) cart.right = box.left + bw * 0.8f
        val from = if (turns) 0.495f else 0.575f; val n = maxOf(1, look.parts.size); val step = bw * (0.985f - from) / n
        for ((i, r) in partAt.withIndex()) r.set(box.left + bw * from + step * i + step * 0.06f, box.top + bh * 0.12f, box.left + bw * from + step * (i + 1) - step * 0.06f, box.top + bh * 0.5f)
    }

    private fun boardIn(r: RectF) {
        val kh = minOf(r.height() / 4, r.width() / 12 * 1.5f); val kw = r.width() / 12.4f; val top = r.centerY() - kh * 2; val m = minOf(kw, kh) * 0.05f
        for ((n, row) in boardAt.withIndex()) for ((i, k) in row.withIndex()) { val x = r.left + kw * (i + 0.05f + 0.1f * n); k.set(x + m, top + kh * n + m, x + kw - m, top + kh * (n + 1) - m) }
    }

    private fun slab(cv: Canvas, r: RectF, rad: Float, a: Int, b: Int) { paint.color = Color.BLACK; paint.shader = LinearGradient(0f, r.top, 0f, r.bottom, a, b, Shader.TileMode.CLAMP); cv.drawRoundRect(r, rad, rad, paint); paint.shader = null }
    private fun fit(cv: Canvas, s: String, r: RectF, size: Float) {
        text.textSize = size; var t = s
        while (t.length > 5 && text.measureText(t) > r.width() * 1.7f) t = t.dropLast(2) + "…"
        val m = text.measureText(t); if (m > r.width() * 0.92f) text.textSize *= r.width() * 0.92f / m
        cv.drawText(t, r.centerX(), r.centerY() + text.textSize * 0.36f, text)
    }
    private fun ribs(cv: Canvas, r: RectF, n: Int, color: Int) { line.color = color; line.strokeWidth = maxOf(1f, r.height() / n * 0.35f); for (i in 0 until n) { val y = r.top + r.height() * (i + 0.5f) / n; cv.drawLine(r.left, y, r.right, y, line) } }

    override fun onDraw(cv: Canvas) {
        if (width == 0) return
        cv.drawColor(c(col.desk)); val m = minOf(width, height).toFloat()
        paint.color = 0x50000000; cv.drawRoundRect(RectF(tv).apply { offset(0f, m * 0.012f) }, m * 0.03f, m * 0.03f, paint)
        slab(cv, tv, m * 0.03f, c(0xFF38383C), c(0xFF17171A)); paint.color = Color.BLACK; cv.drawRoundRect(screen, m * 0.01f, m * 0.01f, paint)
        frame.setPixels(px, 0, fw, 0, 0, pw, ph); cv.drawBitmap(frame, Rect(0, 0, pw, ph), screen, smooth)
        drawBox(cv); drawPad(cv)
    }

    private fun drawBox(cv: Canvas) {
        val w = box.width(); val h = box.height(); val rad = h * 0.06f
        paint.color = 0x50000000; cv.drawRoundRect(RectF(box).apply { offset(0f, h * 0.05f) }, rad, rad, paint)
        slab(cv, box, rad, c(col.box), c(col.boxLow))
        val low = RectF(box.left + w * 0.015f, box.top + h * 0.6f, box.right - w * 0.015f, box.bottom - h * 0.06f)
        when (look) {
            ConsoleLook.A2600 -> {
                // the black panel with its orange line, the ribs and the strip of wood in front
                line.color = c(col.ink); line.strokeWidth = maxOf(1f, h * 0.012f); cv.drawRoundRect(RectF(box.left + w * 0.012f, box.top + h * 0.05f, box.right - w * 0.012f, box.top + h * 0.56f), rad, rad, line)
                ribs(cv, RectF(low.left, low.top, low.right, low.top + low.height() * 0.42f), 5, c(0xFF3A3A3F))
                val wood = RectF(low.left, low.top + low.height() * 0.48f, low.right, low.bottom); slab(cv, wood, rad * 0.4f, c(0xFFC77A3A), c(0xFF8E4A1C))
                cv.save(); cv.clipRect(wood); line.color = 0x40401800; line.strokeWidth = maxOf(1f, h * 0.008f)
                for (i in 0..5) { val y = wood.top + wood.height() * (i + 0.5f) / 6; cv.drawPath(Path().apply { moveTo(wood.left, y); cubicTo(wood.left + w * 0.3f, y - h * 0.03f, wood.left + w * (0.5f + 0.05f * (i % 3)), y + h * 0.03f, wood.right, y) }, line) }
                cv.restore()
            }
            ConsoleLook.A5200 -> { slab(cv, RectF(low.left, low.top, low.right, low.top + low.height() * 0.55f), rad * 0.3f, c(0xFFD6D8DA), c(0xFFA9ACB0)); line.strokeWidth = maxOf(1f, h * 0.012f)
                paint.shader = LinearGradient(low.left + w * 0.04f, 0f, low.left + w * 0.22f, 0f, intArrayOf(c(0xFFE07A2A), c(0xFFE8D84A), c(0xFF4A62C8), c(0xFF46B04A)), null, Shader.TileMode.CLAMP); cv.drawRect(low.left + w * 0.04f, low.top + low.height() * 0.32f, low.left + w * 0.22f, low.top + low.height() * 0.38f, paint); paint.shader = null
                line.color = c(0xFF45474B); var x = low.left; while (x < low.right) { cv.drawLine(x, low.top + low.height() * 0.68f, x - h * 0.02f, low.bottom, line); x += w * 0.012f } }
            ConsoleLook.A7800 -> { val b = RectF(low.left, low.top, low.right, low.bottom - low.height() * 0.12f); slab(cv, b, rad * 0.3f, c(0xFFE2E4E6), c(0xFFB4B7BB))
                paint.shader = LinearGradient(b.left, 0f, b.right, 0f, intArrayOf(c(0xFFE8322A), c(0xFFF39A2A), c(0xFFF2E23A), c(0xFF3FB65A), c(0xFF2FA0DA), c(0xFF2A3E9C)), null, Shader.TileMode.CLAMP); cv.drawRect(b.left, b.top + b.height() * 0.62f, b.right, b.bottom - b.height() * 0.08f, paint); paint.shader = null }
            ConsoleLook.CHANNELF -> {
                // the dark glass, and the wood that goes round it
                slab(cv, RectF(low.left, low.top, low.right, low.top + low.height() * 0.38f), rad * 0.3f, c(0xFF565561), c(0xFF3A3A44))
                val wood = RectF(box.left, low.top + low.height() * 0.5f, box.right, box.bottom); slab(cv, wood, rad * 0.6f, c(0xFF7A3E2A), c(0xFF4A2118))
                cv.save(); cv.clipRect(wood); line.color = 0x50200800; line.strokeWidth = maxOf(1f, h * 0.008f)
                for (i in 0..6) { val y = wood.top + wood.height() * (i + 0.5f) / 7; cv.drawPath(Path().apply { moveTo(wood.left, y); cubicTo(wood.left + w * 0.35f, y - h * 0.025f, wood.left + w * (0.55f + 0.05f * (i % 3)), y + h * 0.03f, wood.right, y) }, line) }
                cv.restore()
            }
            ConsoleLook.INTV -> {
                // wood at the front, brushed gold over it, and the two hollows the controllers lie in
                slab(cv, RectF(low.left, low.top, low.right, low.top + low.height() * 0.5f), rad * 0.3f, c(0xFFD6BD97), c(0xFFB59A72)); line.color = 0x30000000; line.strokeWidth = maxOf(1f, h * 0.004f)
                for (i in 1..7) { val y = low.top + low.height() * 0.5f * i / 8; cv.drawLine(low.left, y, low.right, y, line) }
                for (x in floatArrayOf(0.06f, 0.62f)) { val q = RectF(low.left + w * x, low.top + low.height() * 0.1f, low.left + w * (x + 0.28f), low.top + low.height() * 0.4f); slab(cv, q, rad * 0.4f, c(0xFF1F1715), c(0xFF3A2E2A)); paint.color = c(0xFFD6BD97); cv.drawCircle(q.right - q.height() * 0.7f, q.centerY(), q.height() * 0.36f, paint) }
                val wood = RectF(box.left, low.top + low.height() * 0.6f, box.right, box.bottom); slab(cv, wood, rad * 0.5f, c(0xFF7A4434), c(0xFF45231A))
                cv.save(); cv.clipRect(wood); line.color = 0x50200C00; line.strokeWidth = maxOf(1f, h * 0.008f)
                for (i in 0..5) { val y = wood.top + wood.height() * (i + 0.5f) / 6; cv.drawPath(Path().apply { moveTo(wood.left, y); cubicTo(wood.left + w * 0.3f, y - h * 0.02f, wood.left + w * (0.5f + 0.06f * (i % 3)), y + h * 0.025f, wood.right, y) }, line) }
                cv.restore()
            }
            ConsoleLook.INTV2, ConsoleLook.INTVECS -> {
                // ribs on the left, the two controllers in their hollow, the black front below
                ribs(cv, RectF(low.left + w * 0.02f, low.top, low.left + w * 0.3f, low.top + low.height() * 0.7f), 6, c(0xFF77767C))
                for (x in floatArrayOf(0.36f, 0.67f)) { val q = RectF(low.left + w * x, low.top, low.left + w * (x + 0.28f), low.top + low.height() * 0.7f); slab(cv, q, rad * 0.4f, c(0xFFF2F1F4), c(0xFFC6C5CA)); paint.color = c(0xFF151517); cv.drawCircle(q.right - q.height() * 0.6f, q.centerY(), q.height() * 0.38f, paint)
                    val k = RectF(q.left + q.width() * 0.08f, q.top + q.height() * 0.16f, q.left + q.width() * 0.5f, q.bottom - q.height() * 0.16f); cv.drawRect(k, paint); line.color = c(0xFFD8323C); line.strokeWidth = maxOf(1f, h * 0.01f); cv.drawRect(k, line) }
                paint.color = c(0xFF18181A); cv.drawRect(box.left, low.top + low.height() * 0.82f, box.right, box.bottom - h * 0.02f, paint)
            }
            ConsoleLook.SCV -> {
                // the black field with its green line, the lid that hides the controllers, the white panel of the keys
                val b = RectF(box.left + w * 0.014f, box.top + h * 0.03f, box.right - w * 0.014f, box.bottom - h * 0.09f); slab(cv, b, rad * 0.4f, c(0xFF1F2023), c(0xFF0E0E10)); paint.color = c(0xFF62B53A); cv.drawRect(b.left, b.top, b.right, b.top + h * 0.035f, paint)
                line.color = c(0xFFE07A2E); line.strokeWidth = maxOf(1f, h * 0.008f); cv.drawLine(b.left + w * 0.02f, box.top + h * 0.56f, b.right - w * 0.24f, box.top + h * 0.56f, line)
                paint.color = c(0xFF050506); cv.drawRect(b.left, low.top + low.height() * 0.12f, b.right - w * 0.22f, b.bottom, paint)
                val q = RectF(b.right - w * 0.2f, low.top, b.right - w * 0.015f, b.bottom - h * 0.03f); paint.color = c(0xFFEDEDEC); cv.drawRoundRect(q, rad * 0.2f, rad * 0.2f, paint); val kw = q.width() / 6; val kh = q.height() / 2; paint.color = c(0xFF77787A)
                for (i in 0..11) { val x = q.left + kw * (i % 6); val y = q.top + kh * (i / 6); cv.drawRect(RectF(x + kw * 0.16f, y + kh * 0.2f, x + kw * 0.84f, y + kh * 0.8f), paint) }
            }
            ConsoleLook.JAGUAR -> {
                // after the photo: ribs at the two back corners, the slot in its raised middle, the big round lid, the red oval button over the dark lip in front with the sockets
                val mid = box.left + w * 0.375f; val r = h * 0.36f; val cy = box.top + h * 0.42f
                line.color = 0x70000000; line.strokeWidth = maxOf(1f, h * 0.016f); for (i in 0..5) for (x in floatArrayOf(box.left + w * (0.03f + 0.018f * i), box.left + w * (0.63f + 0.018f * i))) cv.drawLine(x, box.top + h * 0.03f, x, box.top + h * 0.36f, line)
                paint.shader = LinearGradient(0f, box.top, 0f, box.bottom, c(0xFF4A4B50), c(0xFF27282C), Shader.TileMode.CLAMP); paint.color = Color.BLACK
                cv.drawPath(Path().apply { moveTo(mid - w * 0.17f, box.top); lineTo(mid + w * 0.17f, box.top); lineTo(mid + w * 0.22f, box.bottom - h * 0.2f); quadTo(mid, box.bottom - h * 0.06f, mid - w * 0.22f, box.bottom - h * 0.2f); close() }, paint); paint.shader = null
                paint.color = c(0xFF08080A); cv.drawRoundRect(RectF(mid - w * 0.14f, box.top + h * 0.03f, mid + w * 0.14f, box.top + h * 0.13f), rad * 0.4f, rad * 0.4f, paint)
                val lid = RectF(mid - r * 1.15f, cy - r * 0.62f, mid + r * 1.15f, cy + r * 0.92f); paint.color = 0x70000000; cv.drawOval(RectF(lid).apply { inset(-h * 0.02f, -h * 0.02f) }, paint)
                paint.color = Color.BLACK; paint.shader = LinearGradient(0f, lid.top, 0f, lid.bottom, c(0xFF33343A), c(0xFF55565C), Shader.TileMode.CLAMP); cv.drawOval(lid, paint); paint.shader = null
                val lip = RectF(mid - w * 0.2f, box.bottom - h * 0.19f, mid + w * 0.2f, box.bottom + h * 0.02f); cv.save(); cv.clipRect(box); paint.color = c(0xFF34353A); cv.drawOval(lip, paint); cv.restore()
                for (i in 0..1) { paint.color = c(0xFF060608); cv.drawRoundRect(RectF(mid + w * (0.11f * i - 0.1f), box.bottom - h * 0.1f, mid + w * (0.11f * i - 0.01f), box.bottom - h * 0.035f), rad * 0.3f, rad * 0.3f, paint) }
                val q = RectF(mid - w * 0.032f, box.bottom - h * 0.235f, mid + w * 0.032f, box.bottom - h * 0.145f); paint.color = c(0xFF7A0F14); cv.drawOval(RectF(q).apply { inset(-w * 0.004f, -h * 0.008f) }, paint); paint.color = c(0xFFE8202A); cv.drawOval(q, paint); paint.color = 0x60FFFFFF; cv.drawOval(RectF(q.left + q.width() * 0.2f, q.top + q.height() * 0.12f, q.right - q.width() * 0.3f, q.centerY()), paint)
            }
            ConsoleLook.PV1000 -> {
                // the big dome the cartridge stands in, the ribs at the back corners, the two sockets at the front
                cv.save(); cv.clipRect(box); paint.color = 0x50000000; cv.drawOval(RectF(box.left + w * 0.12f, box.top - h * 0.55f, box.left + w * 0.63f, box.top + h * 0.86f), paint); paint.color = Color.BLACK
                paint.shader = LinearGradient(0f, box.top, 0f, box.top + h * 0.82f, c(0xFF2E3F8C), c(0xFF1B2660), Shader.TileMode.CLAMP); cv.drawOval(RectF(box.left + w * 0.125f, box.top - h * 0.55f, box.left + w * 0.625f, box.top + h * 0.82f), paint); paint.shader = null; cv.restore()
                line.color = 0x60000018; line.strokeWidth = maxOf(1f, h * 0.014f); for (i in 0..4) cv.drawLine(box.left + w * 0.66f, low.top + low.height() * (0.02f + 0.07f * i), low.right, low.top + low.height() * (0.02f + 0.07f * i), line)
                for (i in 0..1) { paint.color = c(0xFF060814); cv.drawCircle(box.left + w * (0.34f + 0.09f * i), box.bottom - h * 0.13f, h * 0.055f, paint); line.color = 0x50FFFFFF; line.strokeWidth = maxOf(1f, h * 0.008f); cv.drawCircle(box.left + w * (0.34f + 0.09f * i), box.bottom - h * 0.13f, h * 0.055f, line) }
                paint.color = c(col.band); for (i in 0..11) for (k in 0..3) cv.drawCircle(low.right - w * (0.02f + 0.013f * i), box.bottom - h * (0.1f + 0.035f * k), h * 0.01f, paint)
            }
        }
        // the cartridge standing in its slot
        paint.color = Color.BLACK; cv.drawRoundRect(RectF(cart).apply { inset(-w * 0.008f, -h * 0.02f) }, rad * 0.5f, rad * 0.5f, paint)
        if (label != null) { slab(cv, cart, rad * 0.5f, c(0xFF3A3A3E), c(0xFF242428)); val l = RectF(cart).apply { inset(cart.width() * 0.03f, cart.height() * 0.12f) }; slab(cv, l, rad * 0.3f, c(if (turns) 0xFFF2D24A else 0xFFF4F0E4), c(if (turns) 0xFFD8B02C else 0xFFDAD5C6)); text.color = c(0xFF222222); fit(cv, label!!, l, l.height() * 0.42f) }
        else { text.color = c(0xFFB8B8B8); fit(cv, "NO CARTRIDGE", cart, cart.height() * 0.28f) }
        key(cv, menu, "≡ MENU", false, 0xFF4A4C52, 0xFF2C2D31, 0xFFFFFFFF)
        for ((i, p) in look.parts.withIndex()) key(cv, partAt[i], p.name, held.containsValue(1000 + i) || p.bit != 0 && externalMask and p.bit != 0, if (look == ConsoleLook.PV1000) 0xFF3A4C9C else if (!turns) 0xFFD8D9DB else if (i == 0) 0xFFF6C526 else 0xFFF3ECCB, if (look == ConsoleLook.PV1000) 0xFF18225C else if (!turns) 0xFFA2A4A8 else if (i == 0) 0xFFD29E12 else 0xFFD6CDA4, if (look == ConsoleLook.PV1000) 0xFFF4F4F4 else 0xFF222226)
    }
    private fun key(cv: Canvas, r: RectF, s: String, on: Boolean, a: Long, b: Long, ink: Long) {
        val rad = minOf(r.width(), r.height()) * 0.16f
        paint.color = Color.BLACK; cv.drawRoundRect(r, rad, rad, paint)
        slab(cv, RectF(r).apply { inset(rad * 0.3f, rad * 0.3f) }, rad * 0.8f, if (on) c(0xFFE5C65A) else c(a), if (on) c(0xFFC7A63C) else c(b))
        // (the Channel F's: a number with its word under it)
        if (turns && s[0].isDigit()) { text.color = c(0xFF22221E); fit(cv, s.take(1), RectF(r.left, r.top, r.right, r.top + r.height() * 0.66f), r.height() * 0.44f); fit(cv, s.drop(2), RectF(r.left, r.top + r.height() * 0.56f, r.right, r.bottom), r.height() * 0.24f); return }
        text.color = if (on) c(0xFF22221E) else c(ink); fit(cv, s, r, r.height() * (if (s.length > 2) 0.34f else 0.5f))
    }

    private fun drawPad(cv: Canvas) {
        val on = mask or externalMask; val m = minOf(width, height).toFloat()
        if (!pad.isEmpty) slab(cv, pad, m * 0.03f, c(col.box), c(col.boxLow))
        if (!dial.isEmpty) {
            val r = minOf(dial.width(), dial.height()) * 0.42f; val x = dial.centerX(); val y = dial.centerY()
            paint.color = c(0xFF0C0C0E); cv.drawCircle(x, y, r * 1.12f, paint); paint.shader = RadialGradient(x, y - r * 0.4f, r * 1.5f, c(0xFF55555A), c(0xFF1C1C1F), Shader.TileMode.CLAMP); cv.drawCircle(x, y, r, paint); paint.shader = null
            line.color = 0x50FFFFFF; line.strokeWidth = r * 0.03f; cv.save(); for (i in 0..23) { cv.rotate(15f, x, y); cv.drawLine(x, y - r * 0.98f, x, y - r * 0.88f, line) }; cv.restore()
            cv.save(); cv.rotate(sx * 135f, x, y); paint.color = c(col.ink); cv.drawRoundRect(RectF(x - r * 0.05f, y - r * 0.82f, x + r * 0.05f, y - r * 0.35f), r * 0.05f, r * 0.05f, paint); cv.restore()
            text.color = c(0xFFB0B0B0); fit(cv, "◀ slide ▶", RectF(x - r * 0.5f, y + r * 0.1f, x + r * 0.5f, y + r * 0.5f), r * 0.2f)
        }
        if (stick) run {
            paint.color = c(0xFF0D0D0F); cv.drawCircle(dx, dy, dr, paint); line.color = c(col.ink); line.strokeWidth = dr * 0.035f; cv.drawCircle(dx, dy, dr * 0.93f, line)
            paint.shader = RadialGradient(dx, dy - dr * 0.3f, dr, c(0xFF3C3C41), c(0xFF17171A), Shader.TileMode.CLAMP); cv.drawCircle(dx, dy, dr * 0.72f, paint); paint.shader = null
            val ax = if (held.containsValue(STICK)) sx else ((if (on and look.right != 0) 1f else 0f) - (if (on and look.left != 0) 1f else 0f)); val ay = if (held.containsValue(STICK)) sy else ((if (on and look.down != 0) 1f else 0f) - (if (on and look.up != 0) 1f else 0f))
            if (look.isIntv) {
                // the disc itself, which tips the way it's pressed
                val gold = look == ConsoleLook.INTV; val a = if (gold) 0xFFEBD9B6 else 0xFF4A4A50; val b = if (gold) 0xFFA98C60 else 0xFF17171A
                paint.shader = RadialGradient(dx - ax * dr * 0.5f, dy - ay * dr * 0.5f - dr * 0.2f, dr * 1.3f, c(a), c(b), Shader.TileMode.CLAMP); cv.drawCircle(dx, dy, dr * 0.84f, paint); paint.shader = null
                if (gold) { // brushed metal: it shines in rays
                    paint.shader = SweepGradient(dx, dy, IntArray(9) { if (it % 2 == 0) 0x50FFFFFF else 0x28402808 }, null); cv.drawCircle(dx, dy, dr * 0.84f, paint); paint.shader = null
                } else { line.color = c(0xFFD9D9DE); line.strokeWidth = dr * 0.04f; cv.drawCircle(dx, dy, dr * 0.86f, line) }
                if (hypot(ax, ay) > 0.1f) { paint.color = 0x50FFFFFF; cv.drawCircle(dx + ax * dr * 0.6f, dy + ay * dr * 0.6f, dr * 0.16f, paint) }
                return@run
            }
            val x = dx + ax * dr * 0.38f; val y = dy + ay * dr * 0.38f; val r = dr * 0.36f
            paint.color = 0x60000000; cv.drawCircle(x + r * 0.1f, y + r * 0.15f, r, paint)
            paint.shader = RadialGradient(x - r * 0.3f, y - r * 0.4f, r * 1.6f, c(if (look == ConsoleLook.PV1000) 0xFF4258B0 else 0xFF6A6A70), c(if (look == ConsoleLook.PV1000) 0xFF141E56 else 0xFF242428), Shader.TileMode.CLAMP); cv.drawCircle(x, y, r, paint); paint.shader = null
            line.color = 0x30FFFFFF; line.strokeWidth = r * 0.06f; cv.drawCircle(x, y, r * 0.72f, line)
        }
        if (stick || !dial.isEmpty) for ((p, bit) in rounds) {
            if (bit == look.two && !hasTwo) continue
            if (look.isIntv) { // flat bars at the edges of the real one
                val down = on and bit != 0; val q = RectF(p.x - br * 1.02f, p.y - br * 0.72f, p.x + br * 1.02f, p.y + br * 0.72f); paint.color = c(0xFF0C0C0E); cv.drawRoundRect(RectF(q).apply { inset(-br * 0.1f, -br * 0.1f) }, br * 0.35f, br * 0.35f, paint)
                slab(cv, q, br * 0.3f, if (down) c(0xFFFFE08A) else c(col.fire), if (down) c(0xFFC79A2A) else c(col.fireLow)); text.color = if (down) c(0xFF22221E) else c(col.ink); fit(cv, when (bit) { look.one -> "TOP"; look.two -> "LEFT"; else -> "RIGHT" }, q, br * 0.5f); continue
            }
            val h = on and bit != 0
            if (look == ConsoleLook.PV1000 && bit == look.two) { // the long pale key over the stick's foot
                val q = RectF(p.x - br * 1f, p.y - br * 0.5f, p.x + br * 1f, p.y + br * 0.5f); paint.color = c(0xFF060814); cv.drawRoundRect(RectF(q).apply { inset(-br * 0.1f, -br * 0.1f) }, br * 0.2f, br * 0.2f, paint)
                slab(cv, q, br * 0.14f, if (h) c(0xFFFFE08A) else c(0xFFF2EFE0), if (h) c(0xFFC79A2A) else c(0xFFCFCBB8)); continue
            }
            paint.color = c(0xFF0C0C0E); cv.drawCircle(p.x, p.y, br * 1.13f, paint)
            paint.shader = RadialGradient(p.x - br * 0.3f, p.y - br * 0.4f, br * 1.5f, if (h) c(0xFFFFE08A) else c(col.fire), if (h) c(0xFFC79A2A) else c(col.fireLow), Shader.TileMode.CLAMP); cv.drawCircle(p.x, p.y, br, paint); paint.shader = null
            if (look == ConsoleLook.JAGUAR) { text.color = if (h) c(0xFF22221E) else Color.WHITE; fit(cv, when (bit) { look.one -> "A"; look.two -> "B"; else -> "C" }, RectF(p.x - br, p.y - br, p.x + br, p.y + br), br * 0.9f) }
            if (turns) { text.color = if (h) c(0xFF22221E) else c(col.ink); fit(cv, when (bit) { 128 -> "PUSH"; 64 -> "PULL"; 16 -> "↺"; else -> "↻" }, RectF(p.x - br * 0.85f, p.y - br, p.x + br * 0.85f, p.y + br), br * (if (bit < 64) 1.1f else 0.55f)) }
        }
        if (keypad && (look.isIntv || look == ConsoleLook.SCV)) { // the panel they sit in: black, edged in red on the white Intellivisions; white on the Super Cassette Vision
            val q = RectF(keyAt[0].left, keyAt[0].top, keyAt[11].right, keyAt[11].bottom).apply { inset(-m * 0.014f, -m * 0.014f) }; paint.color = c(if (look == ConsoleLook.SCV) 0xFFF4F4F3 else 0xFF17110F); cv.drawRoundRect(q, m * 0.012f, m * 0.012f, paint)
            line.strokeWidth = m * 0.004f; line.color = c(if (look == ConsoleLook.INTV) 0xFFD6BD97 else if (look == ConsoleLook.SCV) 0xFF8A8A88 else 0xFFD8323C); cv.drawRoundRect(q, m * 0.012f, m * 0.012f, line)
            if (look.isIntv && look != ConsoleLook.INTV) for (r in keyAt) cv.drawRoundRect(RectF(r).apply { inset(-m * 0.003f, -m * 0.003f) }, m * 0.01f, m * 0.01f, line)
        }
        if (keypad) for ((i, r) in keyAt.withIndex()) key(cv, r, look.keys[i], held.containsValue(2000 + i), if (look == ConsoleLook.INTV) 0xFFE0CCA8 else if (look.isIntv) 0xFF2A2022 else if (look == ConsoleLook.SCV) 0xFF8E8F91 else 0xFF3A3B3F, if (look == ConsoleLook.INTV) 0xFFBBA17A else if (look.isIntv) 0xFF120C0D else if (look == ConsoleLook.SCV) 0xFF5E5F62 else 0xFF1F2023, if (look == ConsoleLook.INTV) 0xFF2A1E18 else if (look == ConsoleLook.A5200 || look == ConsoleLook.A2600) 0xFFF2E04A else 0xFFF6F6F2)
        if (board) for ((n, row) in ConsoleLook.BOARD.withIndex()) for ((i, k) in row.withIndex()) key(cv, boardAt[n][i], k.first, held.containsValue(KEY + k.second) || k.second in shifted, 0xFFF4F2EA, 0xFFCFCCC0, 0xFF2A2A2C)
    }

    // ---- touch ----
    private fun find(x: Float, y: Float): Int {
        partAt.indexOfFirst { it.around(x, y, it.height() * 0.15f) }.let { if (it >= 0) return 1000 + it }
        if (keypad) keyAt.indexOfFirst { it.around(x, y, it.height() * 0.06f) }.let { if (it >= 0) return 2000 + it }
        if (board) { for ((n, row) in boardAt.withIndex()) { val i = row.indexOfFirst { it.around(x, y, it.height() * 0.03f) }; if (i >= 0) return KEY + ConsoleLook.BOARD[n][i].second }; return -1 }
        if (!dial.isEmpty && dial.around(x, y, dial.width() * 0.04f)) return DIAL
        if (stick && hypot(x - dx, y - dy) < dr * 1.3f) return STICK
        if (!stick && dial.isEmpty) return -1
        if (turns || look.three != 0) { val n = rounds.minByOrNull { hypot(x - it.first.x, y - it.first.y) }!!; return if (hypot(x - n.first.x, y - n.first.y) > br * 1.5f) -1 else n.second }
        val a = hypot(x - one.x, y - one.y); val b = if (hasTwo) hypot(x - two.x, y - two.y) else Float.MAX_VALUE
        return if (minOf(a, b) > br * 1.6f) -1 else if (a < b) look.one else look.two
    }
    override fun pictureArea(): RectF = screen
    override fun controlAt(x: Float, y: Float) = menu.contains(x, y) || cart.contains(x, y) || find(x, y) >= 0

    private fun move(what: Int, x: Float, y: Float) {
        if (what == DIAL) { sx = ((x - dial.centerX()) / (dial.width() * 0.42f)).coerceIn(-1f, 1f); onAnalog?.invoke(sx, sy); postInvalidate(); return }
        val ax = (x - dx) / dr; val ay = (y - dy) / dr; val d = hypot(ax, ay); val k = if (d > 1f) 1 / d else 1f
        sx = ax * k; sy = ay * k
        if (look.analog) onAnalog?.invoke(if (abs(sx) < 0.12f) 0f else (sx * 1.15f).coerceIn(-1f, 1f), if (abs(sy) < 0.12f) 0f else (sy * 1.15f).coerceIn(-1f, 1f))
    }
    private fun update() {
        var m = 0
        for (v in held.values) when {
            v == STICK -> { val d = hypot(sx, sy); if (d > 0.25f && !look.analog) { if (abs(sx) > d * 0.4f) m = m or (if (sx > 0) look.right else look.left); if (abs(sy) > d * 0.4f) m = m or (if (sy > 0) look.down else look.up) } }
            v == DIAL || v >= 2000 -> {}
            v >= 1000 -> m = m or look.parts[v - 1000].bit
            else -> m = m or v
        }
        if (m != mask) { if (m and mask.inv() != 0) performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP); mask = m; onInput?.invoke(m) }
        postInvalidate()
    }
    private fun sendKey(v: Int, down: Boolean) {
        if (v >= KEY) { board(v - KEY, down); return }
        val k = if (v in 2000..2011) look.keyCode(v - 2000) else if (v in 1000..1999) look.parts[v - 1000].key else -1; if (k >= 0) { if (down) performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP); onKey?.invoke(k, down) } }
    private fun drop(id: Int) { val v = held.remove(id) ?: return; sendKey(v, false); if (v == STICK) { sx = 0f; sy = 0f; if (look.analog) onAnalog?.invoke(0f, 0f) } }
    private fun letGo() { for (id in held.keys.toList()) drop(id); update() }

    override fun onTouchEvent(e: MotionEvent): Boolean {
        val i = e.actionIndex; val id = e.getPointerId(i)
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN, MotionEvent.ACTION_POINTER_DOWN -> {
                val x = e.getX(i); val y = e.getY(i)
                if (menu.around(x, y, menu.height() * 0.1f) || cart.contains(x, y)) { onMenu?.invoke(); return true }
                val v = find(x, y)
                if (look == ConsoleLook.INTVECS && v == 1000) { performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP); board = !board; return true }
                if (v < 0 || (v == STICK || v == DIAL) && held.containsValue(v)) return true
                held[id] = v; sendKey(v, true); if (v == STICK || v == DIAL) move(v, x, y); update()
            }
            MotionEvent.ACTION_MOVE -> { for (n in 0 until e.pointerCount) { val p = e.getPointerId(n); val v = held[p] ?: continue; val x = e.getX(n); val y = e.getY(n)
                if (v == STICK || v == DIAL) move(v, x, y) else if (hasTwo && v < 1000) { val now = find(x, y); if (now in 1..999) held[p] = now } }; update() }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_POINTER_UP -> { drop(id); update() }
            MotionEvent.ACTION_CANCEL -> letGo()
        }
        return true
    }

    /** a gamepad's or keyboard's key as a bit, or 0 */
    fun keyBit(code: Int): Int = when (code) {
        KeyEvent.KEYCODE_DPAD_UP -> look.up; KeyEvent.KEYCODE_DPAD_DOWN -> look.down; KeyEvent.KEYCODE_DPAD_LEFT -> look.left; KeyEvent.KEYCODE_DPAD_RIGHT -> look.right
        KeyEvent.KEYCODE_BUTTON_X, KeyEvent.KEYCODE_BUTTON_Y, KeyEvent.KEYCODE_C -> if (look.three != 0) look.three else if (code == KeyEvent.KEYCODE_BUTTON_X) look.one else if (code == KeyEvent.KEYCODE_BUTTON_Y && hasTwo) look.two else if (code == KeyEvent.KEYCODE_BUTTON_Y) look.one else 0
        KeyEvent.KEYCODE_BUTTON_A, KeyEvent.KEYCODE_SPACE, KeyEvent.KEYCODE_Z -> look.one
        KeyEvent.KEYCODE_BUTTON_B, KeyEvent.KEYCODE_X -> if (hasTwo) look.two else look.one
        KeyEvent.KEYCODE_BUTTON_START, KeyEvent.KEYCODE_ENTER -> when (look) { ConsoleLook.A2600 -> 1 shl 17; ConsoleLook.A7800 -> 1 shl 18; ConsoleLook.PV1000 -> 2; ConsoleLook.CHANNELF -> 1 shl 19; ConsoleLook.SCV -> 1 shl 28; ConsoleLook.JAGUAR -> 1 shl 17; else -> 0 }
        KeyEvent.KEYCODE_BUTTON_SELECT, KeyEvent.KEYCODE_TAB -> when (look) { ConsoleLook.A2600, ConsoleLook.A7800 -> 1 shl 16; ConsoleLook.PV1000 -> 1; ConsoleLook.CHANNELF, ConsoleLook.JAGUAR -> 1 shl 16; else -> 0 }
        in KeyEvent.KEYCODE_1..KeyEvent.KEYCODE_4 -> if (turns) 1 shl (16 + code - KeyEvent.KEYCODE_1) else 0
        KeyEvent.KEYCODE_BUTTON_R1, KeyEvent.KEYCODE_BUTTON_L1, KeyEvent.KEYCODE_Q, KeyEvent.KEYCODE_W -> if (turns) (if (code == KeyEvent.KEYCODE_BUTTON_L1 || code == KeyEvent.KEYCODE_Q) 16 else 32) else if (look == ConsoleLook.A7800) 1 shl 17 else 0
        else -> 0
    }
    /** a key of the keypad (2600, 5200, Intellivision, Super Cassette Vision) as the core calls it, or -1 */
    fun keypadKey(code: Int): Int = keypadIndex(code).let { if (it in 0..11 && look == ConsoleLook.SCV) (if (it < 9) it + 1 else intArrayOf(10, 0, 11)[it - 9]) else if (it in 0..11) look.keyCode(it) else it }
    private fun keypadIndex(code: Int): Int = when {
        look != ConsoleLook.A5200 && !keypad -> -1
        code in KeyEvent.KEYCODE_1..KeyEvent.KEYCODE_9 -> code - KeyEvent.KEYCODE_1
        code in KeyEvent.KEYCODE_NUMPAD_1..KeyEvent.KEYCODE_NUMPAD_9 -> code - KeyEvent.KEYCODE_NUMPAD_1
        code == KeyEvent.KEYCODE_STAR || code == KeyEvent.KEYCODE_NUMPAD_MULTIPLY -> 9
        code == KeyEvent.KEYCODE_0 || code == KeyEvent.KEYCODE_NUMPAD_0 -> 10
        code == KeyEvent.KEYCODE_POUND -> 11
        look.isIntv || look == ConsoleLook.SCV -> when (code) { KeyEvent.KEYCODE_BUTTON_START, KeyEvent.KEYCODE_ENTER, KeyEvent.KEYCODE_NUMPAD_ENTER -> if (look.isIntv) 11 else -1; KeyEvent.KEYCODE_BUTTON_SELECT, KeyEvent.KEYCODE_TAB -> if (look.isIntv) 9 else 11; KeyEvent.KEYCODE_BUTTON_L1 -> 0; KeyEvent.KEYCODE_BUTTON_R1 -> 1; else -> -1 }
        look != ConsoleLook.A5200 -> -1
        code == KeyEvent.KEYCODE_BUTTON_START || code == KeyEvent.KEYCODE_ENTER -> 12
        code == KeyEvent.KEYCODE_BUTTON_SELECT || code == KeyEvent.KEYCODE_TAB -> 13
        code == KeyEvent.KEYCODE_BUTTON_L1 -> 9; code == KeyEvent.KEYCODE_BUTTON_R1 -> 11
        else -> -1
    }

    /** a key of the Computer Module's keyboard; SHIFT and CTL stay down for the next one */
    private fun board(code: Int, down: Boolean) {
        if (down) performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
        if (code == 119 || code == 110) { if (down) { if (!shifted.remove(code)) { shifted += code; onKey?.invoke(code, true) } else onKey?.invoke(code, false) }; return }
        onKey?.invoke(code, down)
        if (!down) { for (k in shifted) onKey?.invoke(k, false); shifted.clear() }
    }
    /** a real keyboard's key as one of the Computer Module's, or -1 */
    fun boardKey(code: Int): Int {
        if (look != ConsoleLook.INTVECS) return -1
        val n = when (code) {
            in KeyEvent.KEYCODE_A..KeyEvent.KEYCODE_Z -> ('A' + (code - KeyEvent.KEYCODE_A)).toString()
            in KeyEvent.KEYCODE_0..KeyEvent.KEYCODE_9 -> if (board) (code - KeyEvent.KEYCODE_0).toString() else return -1
            KeyEvent.KEYCODE_ENTER -> "RTN"; KeyEvent.KEYCODE_SPACE -> "SPACE"; KeyEvent.KEYCODE_ESCAPE -> "ESC"; KeyEvent.KEYCODE_SEMICOLON -> ";"; KeyEvent.KEYCODE_COMMA -> ","; KeyEvent.KEYCODE_PERIOD -> "."
            KeyEvent.KEYCODE_SHIFT_LEFT, KeyEvent.KEYCODE_SHIFT_RIGHT -> "SHIFT"; KeyEvent.KEYCODE_CTRL_LEFT, KeyEvent.KEYCODE_CTRL_RIGHT -> "CTL"; KeyEvent.KEYCODE_DEL -> "\u2190"
            else -> return -1
        }
        return ConsoleLook.BOARD.flatten().firstOrNull { it.first == n }?.second ?: -1
    }

    private companion object { const val STICK = 5000; const val DIAL = 3000; const val KEY = 6000 }
}
