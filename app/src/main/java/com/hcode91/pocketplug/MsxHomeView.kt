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
 * An MSX home computer in the dress of the user's photo (no maker's name): the black case with its silver and black top, grey
 * keys, flat black function keys and the black cursor keys with red arrows; over it a pale monitor and a silver drive with what
 * is in it. Beside or under them a pad for the games: its four ways and two buttons are the joystick and the cursor keys at
 * once unless something else is chosen for a game ([Keys]).
 *
 * Upright: monitor, drive, keyboard, and the pad as well when there's room, else keyboard or pad. Sideways: the picture with
 * the keyboard under it, or between the halves of the pad.
 *
 * Keys send blueMSX's numbers (EC_... in its InputEvent.h); SHIFT, CTRL, GRAPH and CODE stay down for the next key.
 */
@SuppressLint("ViewConstructor", "ClickableViewAccessibility")
class MsxHomeView(ctx: Context, private val fw: Int, private val fh: Int, private val jp: Boolean = false) : View(ctx), SkinPicture {

    var onKey: ((Int, Boolean) -> Unit)? = null
    var onJoy: ((Int) -> Unit)? = null
    var onMenu: (() -> Unit)? = null
    var onGames: (() -> Unit)? = null
    var onKeys: (() -> Unit)? = null
    var onKeysShown: ((Boolean) -> Unit)? = null
    var label: String? = null
        set(v) { field = v; postInvalidate() }
    var keys = SETS[0]
        set(v) { letGo(); field = v; postInvalidate() }
    var keysShown = true
        set(v) { field = v; place(width, height); postInvalidate() }
    /** what the pad presses: up, down, left, right, the big button, the second one; from JOY on the joystick's, from BOTH on that and the cursor key or SPACE */
    class Keys(val name: String, val codes: IntArray)

    companion object {
        const val JOY = 100; const val BOTH = 110
        private val WITH = intArrayOf(74, 75, 73, 76, 69, 0)
        const val UP = 0; const val DOWN = 1; const val LEFT = 2; const val RIGHT = 3; const val FIRE = 4; const val TWO = 5
        val PARTS = listOf("Up", "Down", "Left", "Right", "Big button", "Second button")
        /** every key by name, for choosing */
        val NAMES: List<Pair<String, Int>> = listOf("SPACE" to 69, "RETURN" to 39, "SHIFT" to 53, "CTRL" to 40, "GRAPH" to 67, "CODE" to 71, "ESC" to 11, "TAB" to 26, "STOP" to 6, "SELECT" to 8, "HOME" to 7, "INS" to 9,
            "DEL" to 10, "BS" to 25, "↑" to 74, "↓" to 75, "←" to 73, "→" to 76) + (1..5).map { "F$it" to it } + "QWERTYUIOP".mapIndexed { i, ch -> "$ch" to 27 + i } + "ASDFGHJKL".mapIndexed { i, ch -> "$ch" to 41 + i } +
            "ZXCVBNM,./".mapIndexed { i, ch -> "$ch" to 54 + i } + "1234567890".mapIndexed { i, ch -> "$ch" to 12 + i }
        private val JOYS = listOf("↑", "↓", "←", "→", "A", "B")
        fun nameOf(code: Int) = NAMES.firstOrNull { it.second == code }?.first ?: if (code in JOY..JOY + 5) JOYS[code - JOY] else if (code in BOTH..BOTH + 5) JOYS[code - BOTH] else "?"
        val SETS = listOf(
            Keys("Joystick + cursor", IntArray(6) { BOTH + it }),
            Keys("Joystick", IntArray(6) { JOY + it }),
            Keys("Cursor, SPACE, M", intArrayOf(74, 75, 73, 76, 69, 60)),
            Keys("Cursor, SPACE, SHIFT", intArrayOf(74, 75, 73, 76, 69, 53)),
            Keys("Cursor, SPACE, GRAPH", intArrayOf(74, 75, 73, 76, 69, 67)),
        )
        fun parse(s: String?): Keys? {
            s ?: return null
            SETS.firstOrNull { it.name == s }?.let { return it }
            val c = s.split(',').mapNotNull { it.toIntOrNull() }
            return if (c.size == 6 && c.all { it in 1..76 || it in JOY..JOY + 5 || it in BOTH..BOTH + 5 }) Keys("My own", c.toIntArray()) else null
        }
        fun store(k: Keys) = if (SETS.any { it === k }) k.name else k.codes.joinToString(",")

        /** a gamepad's button as a part of the pad, or -1 */
        fun padPart(keyCode: Int) = when (keyCode) {
            KeyEvent.KEYCODE_DPAD_UP -> UP; KeyEvent.KEYCODE_DPAD_DOWN -> DOWN; KeyEvent.KEYCODE_DPAD_LEFT -> LEFT; KeyEvent.KEYCODE_DPAD_RIGHT -> RIGHT
            KeyEvent.KEYCODE_BUTTON_A, KeyEvent.KEYCODE_BUTTON_R1 -> FIRE; KeyEvent.KEYCODE_BUTTON_B, KeyEvent.KEYCODE_BUTTON_X, KeyEvent.KEYCODE_BUTTON_L1 -> TWO
            else -> -1
        }
        private val MODS = setOf(53, 65, 40, 67, 71)
    }

    private class K(val label: String, val code: Int, val units: Float = 1f, val top: String = "") { val rect = RectF(); var down = false }
    private val rows: List<List<K>> = listOf(
        listOf(K("F1", 1, 1.5f), K("F2", 2, 1.5f), K("F3", 3, 1.5f), K("F4", 4, 1.5f), K("F5", 5, 1.5f), K("STOP", 6, 1.5f), K("SELECT", 8, 1.5f), K("HOME", 7, 1.5f), K("INS", 9, 1.5f), K("DEL", 10, 1.5f)),
        listOf(K("ESC", 11), K("1", 12, top = "!"), K("2", 13, top = if (jp) "\"" else "@"), K("3", 14, top = "#"), K("4", 15, top = "$"), K("5", 16, top = "%"), K("6", 17, top = if (jp) "&" else "^"), K("7", 18, top = if (jp) "'" else "&"),
            K("8", 19, top = if (jp) "(" else "*"), K("9", 20, top = if (jp) ")" else "("), if (jp) K("0", 21) else K("0", 21, top = ")"), K("-", 22, top = if (jp) "=" else "_"), if (jp) K("^", 23) else K("=", 23, top = "+"), if (jp) K("¥", 24, top = "|") else K("\\", 24, top = "|"), K("BS", 25)),
        listOf(K("TAB", 26, 1.4f)) + letters("QWERTYUIOP", 27) + listOf(if (jp) K("@", 37) else K("[", 37, top = "{"), if (jp) K("[", 38, top = "{") else K("]", 38, top = "}"), K("RETURN", 39, 1.6f)),
        listOf(K("CTRL", 40, 1.7f)) + letters("ASDFGHJKL", 41) + listOf(K(";", 50, top = if (jp) "+" else ":"), if (jp) K(":", 51, top = "*") else K("'", 51, top = "\""), if (jp) K("]", 52, top = "}") else K("`", 52, top = "~"), K("RETURN", 39, 1.3f)),
        listOf(K("SHIFT", 53, 2.1f)) + letters("ZXCVBNM", 54) + listOf(K(",", 61, top = "<"), K(".", 62, top = ">"), K("/", 63, top = "?"), if (jp) K("_", 64) else K("´", 64), K("SHIFT", 65, 1.9f)),
        listOf(K("CAPS", 66, 1.3f), K("GRAPH", 67, 1.3f), K("", 69, 5.6f), K(if (jp) "かな" else "CODE", 71, 1.4f), K("", 0, 0.2f), K("←", 73, 1.3f), K("↓", 75, 1.3f), K("↑", 74, 1.3f), K("→", 76, 1.3f)),
    )
    private fun letters(s: String, first: Int) = s.mapIndexed { i, ch -> K("$ch", first + i) }
    private val all get() = keysOf
    private val keysOf = rows.flatten().filter { it.code != 0 }
    private val latched = HashSet<Int>()

    private fun c(v: Long) = v.toInt()
    private val creamA = c(0xFFD9DBDD); private val creamB = c(0xFFA9ACB0); private val desk = c(0xFF35506B); private val black = c(0xFF1C1D1F); private val red = c(0xFFE0322A)
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val pen = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    private val text = Paint(Paint.ANTI_ALIAS_FLAG).apply { textAlign = Paint.Align.CENTER; typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD) }
    private val smooth = Paint(Paint.FILTER_BITMAP_FLAG)
    private val frame = Bitmap.createBitmap(fw, fh, Bitmap.Config.ARGB_8888)
    private val px = IntArray(fw * fh)

    private var wide = false; private var boardOn = true; private var padOn = true; private var u = 1f
    private val tv = RectF(); private val screen = RectF(); private val deck = RectF(); private val cassette = RectF(); private val board = RectF(); private val grid = RectF(); private val padBase = RectF()
    private val menuKey = RectF(); private val swapKey = RectF()
    /** SPACE, F1, RETURN, what the pad presses */
    private val small = Array(4) { RectF() }
    private val smallCodes = intArrayOf(69, 1, 39)
    private var dx = 0f; private var dy = 0f; private var dr = 0f
    private val fire = PointF(); private val two = PointF(); private var br = 0f

    // what each finger holds: a key of the keyboard, parts of the pad (a mask), or a small key's code
    private val fingers = HashMap<Int, K>(); private val padAt = HashMap<Int, Int>(); private val smallAt = HashMap<Int, Int>()
    private var padMask = 0
    /** a gamepad's part of it */
    var externalMask = 0
        set(v) { if (v != field) { field = v; press() } }
    private val down = HashMap<Int, Int>(); private var joy = 0

    private var pw = 272; private var ph = 240
    fun updateFrame(f: IntArray, w: Int, h: Int) { if (f.size < px.size || w !in 1..fw || h !in 1..fh) return; System.arraycopy(f, 0, px, 0, h * fw); pw = w; ph = h; postInvalidate() }

    override fun onSizeChanged(w: Int, h: Int, ow: Int, oh: Int) = place(w, h)

    private fun place(vw: Int, vh: Int) {
        if (vw <= 0 || vh <= 0) return
        val w = vw.toFloat(); val h = vh.toFloat(); val g = minOf(w, h) * 0.014f
        wide = w > h * 1.3f
        letGo(); padBase.setEmpty(); board.setEmpty(); grid.setEmpty(); tv.setEmpty()
        if (!wide) {
            val sw = minOf(w * 0.9f, h * 0.42f / 0.75f); val sh = sw * 0.75f; val e = sw * 0.045f
            screen.set(w / 2 - sw / 2, g + e, w / 2 + sw / 2, g + e + sh); tv.set(screen.left - e, g, screen.right + e, screen.bottom + e * 1.3f)
            deck.set(g, tv.bottom + g, w - g, tv.bottom + g + minOf(w * 0.17f, h * 0.085f))
            val top = deck.bottom + g; val room = h - top - g
            val both = room > w * 0.95f
            boardOn = both || keysShown; padOn = both || !keysShown
            if (both) { val kh = minOf(room * 0.52f, w * 0.56f); placeBoard(RectF(g, top, w - g, top + kh)); placePad(RectF(g, top + kh + g, w - g, h - g)) }
            else if (boardOn) placeBoard(RectF(g, top, w - g, top + minOf(room, w * 0.64f))) else placePad(RectF(g, top, w - g, h - g))
        } else if (keysShown) {
            boardOn = true; padOn = false
            val sh = h * 0.5f; val sw = sh / 0.75f; val e = sh * 0.035f
            val right = w * 0.93f; val left = w * 0.07f
            screen.set(left + e, g + e, left + e + sw, g + e + sh); tv.set(left, g, screen.right + e, screen.bottom + e * 1.2f)
            deck.set(tv.right + g * 2, tv.top + sh * 0.12f, right, tv.bottom)
            placeBoard(RectF(left, tv.bottom + g, right, h - g * 0.5f))
        } else {
            boardOn = false; padOn = true
            val dh = h * 0.125f; val sh = minOf(h - dh - g * 6, w * 0.62f * 0.75f); val sw = sh / 0.75f; val e = g * 1.4f
            screen.set(w / 2 - sw / 2, g + e, w / 2 + sw / 2, g + e + sh); tv.set(screen.left - e, g, screen.right + e, screen.bottom + e)
            deck.set(tv.left, tv.bottom + g, tv.right, h - g)
            val s = tv.left
            dr = minOf(s * 0.45f, h * 0.31f); dx = s / 2; dy = h * 0.6f
            br = minOf(s * 0.215f, h * 0.15f); two.set(w - s * 0.73f, h * 0.7f); fire.set(w - s * 0.28f, h * 0.52f)
            val kw = s * 0.45f; val kh = minOf(h * 0.12f, kw * 0.55f)
            fun at(i: Int, x: Float) = small[i].set(x - kw / 2, g * 2, x + kw / 2, g * 2 + kh)
            at(0, s * 0.26f); at(3, s * 0.74f); at(1, w - s * 0.74f); at(2, w - s * 0.26f)
        }
        val dw = deck.width(); val dh = deck.height()
        if (wide && boardOn) {
            // the recorder stands beside the monitor
            cassette.set(deck.left + dw * 0.06f, deck.top + dh * 0.1f, deck.right - dw * 0.06f, deck.top + dh * 0.6f)
            menuKey.set(deck.left + dw * 0.06f, deck.top + dh * 0.7f, deck.left + dw * 0.48f, deck.bottom - dh * 0.07f); swapKey.set(deck.left + dw * 0.52f, menuKey.top, deck.right - dw * 0.06f, menuKey.bottom)
        } else {
            val b = dh * 0.12f
            menuKey.set(deck.left + b, deck.top + b, deck.left + dw * 0.16f, deck.bottom - b); swapKey.set(deck.right - dw * 0.16f, deck.top + b, deck.right - b, deck.bottom - b)
            cassette.set(menuKey.right + b, deck.top + b, swapKey.left - b, deck.bottom - b)
        }
    }

    private fun placeBoard(r: RectF) {
        board.set(r)
        // the strip over the keys, the flat function keys, then five rows
        val gh = r.height() * (if (wide) 0.09f else 0.12f)
        grid.set(r.left + r.width() * 0.012f, r.top + r.height() * 0.02f, r.right - r.width() * 0.012f, r.top + r.height() * 0.02f + gh)
        u = r.width() * 0.97f / 15f
        val x0 = r.left + r.width() * 0.015f; val top = grid.bottom + r.height() * 0.02f; val kh = (r.bottom - r.height() * 0.02f - top) / 5.75f
        for ((n, row) in rows.withIndex()) {
            var x = x0; val y = top + (if (n == 0) 0f else kh * (n - 0.25f)); val h = if (n == 0) kh * 0.68f else kh
            for (k in row) { k.rect.set(x + u * 0.03f, y + h * 0.03f, x + (k.units - 0.03f) * u, y + h * 0.97f); x += k.units * u }
        }
    }

    private fun placePad(r: RectF) {
        val h = minOf(r.height(), r.width() * 0.62f)
        padBase.set(r.left, r.centerY() - h / 2, r.right, r.centerY() + h / 2)
        val w = padBase.width(); val kh = minOf(h * 0.17f, w * 0.09f); val kw = w * 0.22f; val g = (w * 0.95f - kw * 4) / 3
        for (i in 0..3) { val l = padBase.left + w * 0.025f + (kw + g) * i; small[i].set(l, padBase.bottom - h * 0.04f - kh, l + kw, padBase.bottom - h * 0.04f) }
        val free = small[0].top - padBase.top
        dr = minOf(free * 0.46f, w * 0.23f); dx = padBase.left + maxOf(dr * 1.1f, w * 0.26f); dy = padBase.top + free * 0.52f
        br = minOf(free * 0.27f, w * 0.105f); two.set(padBase.right - w * 0.355f, dy + br * 0.55f); fire.set(padBase.right - w * 0.125f, dy - br * 0.55f)
    }

    // ---- drawing ----
    private fun shade(r: RectF, a: Int, b: Int) { paint.color = Color.BLACK; paint.shader = LinearGradient(0f, r.top, 0f, r.bottom, a, b, Shader.TileMode.CLAMP) }
    private fun slab(cv: Canvas, r: RectF, rad: Float, a: Int, b: Int) { shade(r, a, b); cv.drawRoundRect(r, rad, rad, paint); paint.shader = null }
    private fun fit(cv: Canvas, s: String, r: RectF, size: Float, cy: Float = r.centerY()) {
        text.textSize = size
        val w = text.measureText(s); if (w > r.width() * 0.92f) text.textSize *= r.width() * 0.92f / w
        cv.drawText(s, r.centerX(), cy + text.textSize * 0.36f, text)
    }

    override fun onDraw(cv: Canvas) {
        backdrop(cv, desk)
        val m = minOf(width, height).toFloat()
        slab(cv, tv, m * 0.03f, c(0xFFE3E5E6), c(0xFFBFC2C5))
        paint.color = c(0xFF2A2C2E); cv.drawRoundRect(RectF(screen).apply { inset(-m * 0.008f, -m * 0.008f) }, m * 0.014f, m * 0.014f, paint)
        frame.setPixels(px, 0, fw, 0, 0, pw, ph)
        cv.drawBitmap(frame, Rect(0, 0, pw, ph), screen, smooth)
        drawDeck(cv)
        if (boardOn) drawBoard(cv)
        if (padOn) drawPad(cv)
    }

    private fun piano(cv: Canvas, r: RectF, s: String) {
        paint.color = c(0xFF050505); cv.drawRoundRect(r, r.height() * 0.08f, r.height() * 0.08f, paint)
        val f = RectF(r.left + r.width() * 0.03f, r.top + r.height() * 0.04f, r.right - r.width() * 0.03f, r.bottom - r.height() * 0.1f)
        slab(cv, f, r.height() * 0.08f, c(0xFF44474A), c(0xFF1F2123))
        text.color = Color.WHITE; fit(cv, s, f, minOf(r.height() * 0.32f, r.width() * 0.24f))
    }

    private fun drawDeck(cv: Canvas) {
        slab(cv, deck, minOf(deck.width(), deck.height()) * 0.06f, creamA, creamB)
        piano(cv, menuKey, "MENU"); piano(cv, swapKey, if (boardOn && padOn) "GAMES" else if (boardOn) "PAD" else "KEYS")
        val r = cassette; val h = r.height(); val w = r.width()
        slab(cv, r, h * 0.05f, c(0xFFE9EAEB), c(0xFFF7F8F8))
        pen.color = c(0xFF8D9093); pen.strokeWidth = maxOf(1f, h * 0.012f); cv.drawRoundRect(r, h * 0.05f, h * 0.05f, pen)
        text.color = c(0xFF26282A)
        if (label == null) { fit(cv, "Tap to add a game", RectF(r.left, r.top, r.right, r.bottom), h * 0.3f); return }
        paint.color = black; cv.drawRoundRect(RectF(r.left + w * 0.05f, r.top + h * 0.56f, r.right - w * 0.05f, r.top + h * 0.7f), h * 0.03f, h * 0.03f, paint)
        paint.color = red; cv.drawRect(r.right - w * 0.1f, r.top + h * 0.8f, r.right - w * 0.05f, r.top + h * 0.86f, paint)
        var s = label!!; text.textSize = h * 0.28f
        while (s.length > 5 && text.measureText(s) > w * 1.35f) s = s.dropLast(2) + "…"
        fit(cv, s, RectF(r.left + w * 0.04f, 0f, r.right - w * 0.04f, 1f), h * 0.28f, r.top + h * 0.28f)
    }

    private fun drawBoard(cv: Canvas) {
        val rad = board.width() * 0.012f
        paint.color = c(0xFF0E0F10); cv.drawRoundRect(RectF(board).apply { offset(0f, board.height() * 0.012f) }, rad, rad, paint)
        slab(cv, board, rad, c(0xFF303236), c(0xFF1B1C1F))
        // the top: black with a dark red corner, and the silver half with its slits
        paint.color = c(0xFF2A2C2F); cv.drawRect(grid, paint)
        paint.color = c(0xFF5A1D1C); cv.drawRect(grid.left + grid.width() * 0.3f, grid.top, grid.left + grid.width() * 0.44f, grid.bottom, paint)
        slab(cv, RectF(grid.left + grid.width() * 0.44f, grid.top, grid.right, grid.bottom), 0f, creamA, creamB)
        pen.color = c(0xFF77797C); pen.strokeWidth = maxOf(1f, grid.height() * 0.04f)
        for (i in 1..3) cv.drawLine(grid.right - grid.width() * 0.2f, grid.top + grid.height() * 0.24f * i, grid.right - grid.width() * 0.03f, grid.top + grid.height() * 0.24f * i, pen)
        for (k in all) {
            val r = k.rect; val held = k.down || k.code in latched
            val flat = k.code < 11; val arrow = k.code in 73..76
            paint.color = c(0xFF0D0E0F); cv.drawRoundRect(r, u * 0.08f, u * 0.08f, paint)
            val d = if (held) r.height() * 0.05f else 0f
            val f = RectF(r.left + u * 0.05f, r.top + r.height() * 0.03f + d, r.right - u * 0.05f, r.bottom - r.height() * (if (flat) 0.08f else 0.14f) + d)
            if (flat || arrow) slab(cv, f, u * 0.08f, if (held) c(0xFF6A5A3A) else c(0xFF3A3C40), if (held) c(0xFF55482E) else c(0xFF232528))
            else slab(cv, f, u * 0.09f, if (held) c(0xFFE5D9A8) else c(0xFFC9CBCB), if (held) c(0xFFD8C98C) else c(0xFFADAFB0))
            if (k.label.isEmpty()) continue
            text.color = if (arrow) red else if (flat) Color.WHITE else c(0xFF1E2022)
            val s = minOf(u, f.height())
            if (k.top.isNotEmpty()) { fit(cv, k.top, f, s * 0.4f, f.top + f.height() * 0.27f); fit(cv, k.label, f, s * 0.44f, f.top + f.height() * 0.71f) }
            else fit(cv, k.label, f, if (arrow) s * 0.7f else if (flat) f.height() * 0.5f else s * (if (k.label.length == 1) 0.56f else 0.3f))
        }
    }

    private fun drawPad(cv: Canvas) {
        if (!padBase.isEmpty) slab(cv, padBase, padBase.height() * 0.05f, c(0xFF303236), c(0xFF1B1C1F))
        val on = padMask or externalMask
        paint.color = c(0xFF0D0E0F); cv.drawCircle(dx, dy, dr, paint)
        val a = dr * 0.3f
        paint.color = c(0xFFC9CBCB)
        cv.drawRoundRect(RectF(dx - a, dy - dr * 0.88f, dx + a, dy + dr * 0.88f), a * 0.35f, a * 0.35f, paint); cv.drawRoundRect(RectF(dx - dr * 0.88f, dy - a, dx + dr * 0.88f, dy + a), a * 0.35f, a * 0.35f, paint)
        for (d in 0..3) {
            val ox = if (d == LEFT) -1 else if (d == RIGHT) 1 else 0; val oy = if (d == UP) -1 else if (d == DOWN) 1 else 0
            val r = RectF(dx + ox * dr * 0.6f - a, dy + oy * dr * 0.6f - a, dx + ox * dr * 0.6f + a, dy + oy * dr * 0.6f + a)
            if (on and (1 shl d) != 0) { paint.color = c(0xFFE5C65A); cv.drawRoundRect(r, a * 0.35f, a * 0.35f, paint) }
            text.color = c(0xFF1E2022); fit(cv, nameOf(keys.codes[d]), r, a * 0.9f)
        }
        for ((p, i) in listOf(fire to FIRE, two to TWO)) {
            val h = on and (1 shl i) != 0
            paint.color = c(0xFF0D0E0F); cv.drawCircle(p.x, p.y, br * 1.1f, paint)
            paint.color = if (h) c(0xFFE5C65A) else if (i == FIRE) red else c(0xFF8A2A26); cv.drawCircle(p.x, p.y, br, paint)
            text.color = Color.WHITE; fit(cv, nameOf(keys.codes[i]), RectF(p.x - br * 0.85f, p.y - br, p.x + br * 0.85f, p.y + br), br * 0.5f)
        }
        for ((i, s) in listOf("SPACE", "F1", "RETURN", keys.name).withIndex()) {
            val r = small[i]; val h = r.height()
            paint.color = c(0xFF0D0E0F); cv.drawRoundRect(r, h * 0.24f, h * 0.24f, paint)
            paint.color = if (smallAt.containsValue(i)) c(0xFFE5C65A) else if (i == 3) c(0xFF4A4D52) else c(0xFFC9CBCB); cv.drawRoundRect(RectF(r).apply { inset(h * 0.07f, h * 0.07f) }, h * 0.2f, h * 0.2f, paint)
            text.color = if (i == 3) Color.WHITE else c(0xFF1E2022); fit(cv, s, r, minOf(h * 0.42f, r.width() * 0.24f))
        }
    }

    // ---- touch ----
    /** works out every key that's held, and sends what changed */
    private fun press() {
        val now = HashSet<Int>(); var j = 0
        val m = padMask or externalMask
        for (i in 0..5) if (m and (1 shl i) != 0) { val k = keys.codes[i]; if (k >= BOTH) { j = j or (1 shl (k - BOTH)); if (WITH[k - BOTH] != 0) now += WITH[k - BOTH] } else if (k >= JOY) j = j or (1 shl (k - JOY)) else now += k }
        for (k in fingers.values) now += k.code
        now += latched
        for (i in smallAt.values) if (i < 3) now += smallCodes[i]
        // letting go first: a slide from one key to the next never holds both
        for (k in down.keys.toList()) if (k !in now) { down.remove(k); onKey?.invoke(k, false) }
        for (k in now) if (k !in down) { down[k] = 1; onKey?.invoke(k, true) }
        if (j != joy) { joy = j; onJoy?.invoke(j) }
        postInvalidate()
    }
    private fun letGo() { for (k in fingers.values) k.down = false; fingers.clear(); padAt.clear(); smallAt.clear(); latched.clear(); padMask = 0; press() }

    private fun parts(x: Float, y: Float): Int {
        val ax = x - dx; val ay = y - dy; val d = hypot(ax, ay)
        if (d < dr * 1.25f) {
            if (d < dr * 0.18f) return 0
            return (if (abs(ax) > d * 0.4f) (if (ax > 0) 1 shl RIGHT else 1 shl LEFT) else 0) or (if (abs(ay) > d * 0.4f) (if (ay > 0) 1 shl DOWN else 1 shl UP) else 0)
        }
        val a = hypot(x - fire.x, y - fire.y); val b = hypot(x - two.x, y - two.y)
        return if (minOf(a, b) > br * 1.45f) -1 else if (a < b) 1 shl FIRE else 1 shl TWO
    }
    private fun near(r: RectF, x: Float, y: Float) = r.around(x, y, r.height() * 0.08f)
    private fun keyAt(x: Float, y: Float) = if (boardOn) all.firstOrNull { it.rect.around(x, y, u * 0.04f) } else null

    override fun pictureArea(): RectF = screen
    override fun controlAt(x: Float, y: Float) = near(menuKey, x, y) || near(swapKey, x, y) || cassette.contains(x, y) || keyAt(x, y) != null || padOn && (parts(x, y) >= 0 || small.any { near(it, x, y) })

    override fun onTouchEvent(e: MotionEvent): Boolean {
        val i = e.actionIndex; val id = e.getPointerId(i); val x = e.getX(i); val y = e.getY(i)
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN, MotionEvent.ACTION_POINTER_DOWN -> {
                if (near(menuKey, x, y)) { onMenu?.invoke(); return true }
                if (near(swapKey, x, y)) { if (boardOn && padOn) onGames?.invoke() else { keysShown = !keysShown; onKeysShown?.invoke(keysShown) }; return true }
                if (cassette.contains(x, y)) { onGames?.invoke(); return true }
                val k = keyAt(x, y); val s = if (padOn) small.indexOfFirst { near(it, x, y) } else -1
                if (k != null) {
                    tick(); k.down = true; fingers[id] = k
                    if (k.code in MODS && !latched.remove(k.code)) latched += k.code
                } else if (s == 3) { tick(); onKeys?.invoke(); return true }
                else if (s >= 0) { tick(); smallAt[id] = s }
                else if (padOn) { val p = parts(x, y); if (p >= 0) { tick(); padAt[id] = p } }
                hold()
            }
            MotionEvent.ACTION_MOVE -> {
                for (n in 0 until e.pointerCount) { val p = e.getPointerId(n); val old = padAt[p] ?: continue
                    val v = parts(e.getX(n), e.getY(n)); if (v >= 0 && v != old) { padAt[p] = v; if (v and old.inv() != 0) tick() } }
                hold()
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_POINTER_UP -> {
                fingers.remove(id)?.let { k ->
                    k.down = false
                    if (k.code !in MODS) latched.clear()          // it was for this key
                    else if (typed) latched -= k.code             // held while others were typed
                    if (fingers.isEmpty()) typed = false
                }
                padAt.remove(id); smallAt.remove(id); hold()
            }
            MotionEvent.ACTION_CANCEL -> letGo()
        }
        return true
    }
    private var typed = false
    private fun hold() {
        if (fingers.values.any { it.code !in MODS } && fingers.values.any { it.code in MODS }) typed = true
        padMask = padAt.values.fold(0) { a, v -> a or v }; press()
    }
    private fun tick() { performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP) }

    /** The key for a key of a real keyboard, or -1. */
    fun physicalCode(keyCode: Int, event: KeyEvent): Int = when (keyCode) {
        KeyEvent.KEYCODE_ENTER, KeyEvent.KEYCODE_NUMPAD_ENTER, KeyEvent.KEYCODE_BUTTON_START -> 39
        KeyEvent.KEYCODE_SPACE -> 69; KeyEvent.KEYCODE_DEL -> 25; KeyEvent.KEYCODE_FORWARD_DEL -> 10; KeyEvent.KEYCODE_TAB -> 26; KeyEvent.KEYCODE_INSERT -> 9; KeyEvent.KEYCODE_MOVE_HOME -> 7
        KeyEvent.KEYCODE_SHIFT_LEFT -> 53; KeyEvent.KEYCODE_SHIFT_RIGHT -> 65; KeyEvent.KEYCODE_CTRL_LEFT, KeyEvent.KEYCODE_CTRL_RIGHT -> 40
        KeyEvent.KEYCODE_ALT_LEFT -> 67; KeyEvent.KEYCODE_ALT_RIGHT -> 71; KeyEvent.KEYCODE_CAPS_LOCK -> 66
        KeyEvent.KEYCODE_ESCAPE, KeyEvent.KEYCODE_BUTTON_SELECT -> if (keyCode == KeyEvent.KEYCODE_ESCAPE) 11 else 8
        KeyEvent.KEYCODE_BREAK, KeyEvent.KEYCODE_F6 -> 6; KeyEvent.KEYCODE_F7 -> 8; in KeyEvent.KEYCODE_F1..KeyEvent.KEYCODE_F5 -> 1 + keyCode - KeyEvent.KEYCODE_F1; KeyEvent.KEYCODE_BUTTON_Y -> 1
        KeyEvent.KEYCODE_DPAD_UP -> 74; KeyEvent.KEYCODE_DPAD_DOWN -> 75; KeyEvent.KEYCODE_DPAD_LEFT -> 73; KeyEvent.KEYCODE_DPAD_RIGHT -> 76
        KeyEvent.KEYCODE_MINUS -> 22; KeyEvent.KEYCODE_EQUALS -> 23; KeyEvent.KEYCODE_BACKSLASH -> 24; KeyEvent.KEYCODE_LEFT_BRACKET -> 37; KeyEvent.KEYCODE_RIGHT_BRACKET -> 38
        KeyEvent.KEYCODE_SEMICOLON -> 50; KeyEvent.KEYCODE_APOSTROPHE -> 51; KeyEvent.KEYCODE_GRAVE -> 52
        else -> event.getUnicodeChar(0).let { ch -> if (ch <= 0) -1 else NAMES.firstOrNull { it.first == ch.toChar().uppercaseChar().toString() }?.second ?: -1 }
    }
}
