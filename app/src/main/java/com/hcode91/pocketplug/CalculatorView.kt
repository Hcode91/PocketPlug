package com.hcode91.pocketplug

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.*
import android.view.HapticFeedbackConstants
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.View

/**
 * Hewlett-Packard's graphing calculators: the HP 48SX, 48GX and 49G. Upright the display is over the keys, sideways beside them.
 * Between the two is a strip with the menu and the programs. Every key shows what it does alone, after each of the two
 * shift keys, and its letter. After photos, without the maker's name.
 */
@SuppressLint("ViewConstructor", "ClickableViewAccessibility")
class CalculatorView(ctx: Context, private val fw: Int, private val fh: Int, val kind: Int) : View(ctx), SkinPicture {
    companion object {
        const val SX = 0; const val GX = 1; const val G49 = 2
        fun of(id: String) = when (id) { "hp48sx" -> SX; "hp48gx" -> GX; else -> G49 }
        const val ON = 80
        private const val GAP = -1
    }

    /** a key: its code, what's on it, over it in the left and right shift's colours, and its letter */
    private class Key(val code: Int, val label: String, val left: String = "", val right: String = "", val letter: String = "", val w: Float = 1f, val tint: Int = 0) { val rect = RectF(); val cap = RectF() }
    private fun k(code: Int, label: String, left: String = "", right: String = "", letter: String = "", w: Float = 1f, tint: Int = 0) = Key(code, label, left, right, letter, w, tint)
    private fun gap(w: Float = 1f) = Key(GAP, "", w = w)

    private val rows: List<List<Key>> = if (kind == G49) listOf(
        listOf(k(40, "F1", "Y=", "", "A"), k(41, "F2", "WIN", "", "B"), k(42, "F3", "GRAPH", "", "C"), k(43, "F4", "2D/3D", "", "D"), k(44, "F5", "TBLSET", "", "E"), k(45, "F6", "TABLE", "", "F")),
        listOf(k(47, "APPS", "FILES", "BEGIN", "G"), k(39, "MODE", "CUSTOM", "END", "H"), k(31, "TOOL", "i", "|", "I"), gap(), k(51, "▲", tint = 1), gap()),
        listOf(k(23, "VAR", "UPDIR", "COPY", "J"), k(15, "STO▶", "RCL", "CUT", "K"), k(7, "NXT", "PREV", "PASTE", "L"), k(50, "◀", tint = 1), k(49, "▼", tint = 1), k(48, "▶", tint = 1)),
        listOf(k(38, "HIST", "CMD", "UNDO", "M"), k(30, "CAT", "PRG", "CHARS", "N"), k(22, "EQW", "MTRW", "'", "O"), k(14, "SYMB", "MTH", "EVAL", "P"), k(6, "⌫", "DEL", "CLEAR")),
        listOf(k(37, "yˣ", "eˣ", "LN", "Q"), k(29, "√", "x²", "ˣ√y", "R"), k(21, "SIN", "ASIN", "Σ", "S"), k(13, "COS", "ACOS", "∂", "T"), k(5, "TAN", "ATAN", "∫", "U")),
        listOf(k(36, "EEX", "10ˣ", "LOG", "V"), k(28, "+/−", "≠", "=", "W"), k(20, "X", "≤", "<", "X"), k(12, "1/x", "≥", ">", "Y"), k(4, "÷", "ABS", "ARG", "Z")),
        listOf(k(59, "ALPHA", "USER", "ENTRY", tint = 4), k(27, "7", "S.SLV", "NUM.SLV"), k(19, "8", "EXP&LN", "TRIG"), k(11, "9", "FINANCE", "TIME"), k(3, "×", "[ ]", "\" \"")),
        listOf(k(58, "↰", tint = 2), k(26, "4", "CALC", "ALG"), k(18, "5", "MATRICES", "STAT"), k(10, "6", "CONVERT", "UNITS"), k(2, "−", "( )", "_")),
        listOf(k(57, "↱", tint = 3), k(25, "1", "ARITH", "CMPLX"), k(17, "2", "DEF", "LIB"), k(9, "3", "#", "BASE"), k(1, "+", "{ }", "« »")),
        listOf(k(ON, "ON", "CONT", "OFF"), k(24, "0", "∞", "→"), k(16, ".", ": :", "↵"), k(8, "SPC", "π", ","), k(0, "ENTER", "ANS", "→NUM", tint = 1)),
    ) else {
        val g = kind == GX
        // on the 48SX most menus are the left shift's, on the 48GX the right one's (with the left one it shows them as a menu)
        fun m(name: String) = if (g) "" to name else name to ""
        fun p(code: Int, label: String, menu: String, letter: String = "", tint: Int = 0) = m(menu).let { k(code, label, it.first, it.second, letter, tint = tint) }
        listOf(
            listOf(k(12, "", letter = "A"), k(68, "", letter = "B"), k(67, "", letter = "C"), k(66, "", letter = "D"), k(65, "", letter = "E"), k(64, "", letter = "F")),
            listOf(if (g) k(20, "MTH", "RAD", "POLAR", "G") else p(20, "MTH", "PRINT", "G"), p(60, "PRG", if (g) "CHARS" else "I/O", "H"), p(59, "CST", "MODES", "I"), p(58, "VAR", "MEMORY", "J"), p(57, "▲", if (g) "STACK" else "LIBRARY", "K"), k(56, "NXT", "PREV", if (g) "MENU" else "", "L")),
            listOf(k(4, "'", "UP", "HOME", "M"), k(52, "STO", "DEF", "RCL", "N"), k(51, "EVAL", if (g) "→NUM" else "→Q", if (g) "UNDO" else "→NUM", "O"), p(50, "◀", if (g) "PICTURE" else "GRAPH", "P"), p(49, "▼", if (g) "VIEW" else "REVIEW", "Q"), p(48, "▶", "SWAP", "R")),
            listOf(k(28, "SIN", "ASIN", "∂", "S"), k(44, "COS", "ACOS", "∫", "T"), k(43, "TAN", "ATAN", "Σ", "U"), k(42, "√x", "x²", "ˣ√y", "V"), k(41, "yˣ", "10ˣ", "LOG", "W"), k(40, "1/x", "eˣ", "LN", "X")),
            listOf(k(36, "ENTER", "EQUATION", "MATRIX", w = 2f), k(35, "+/−", "EDIT", if (g) "CMD" else "VISIT", "Y"), k(34, "EEX", if (g) "PURG" else "2D", if (g) "ARG" else "3D", "Z"), k(33, "DEL", if (g) "CLEAR" else "PURGE"), k(32, "⌫", "DROP", if (g) "" else "CLR")),
            listOf(k(29, "α", "USER", "ENTRY", w = 1.2f, tint = 4), p(27, "7", "SOLVE"), p(26, "8", "PLOT"), p(25, "9", if (g) "SYMBOLIC" else "ALGEBRA"), k(24, "÷", "( )", "#")),
            listOf(k(21, "↰", w = 1.2f, tint = 2), p(19, "4", "TIME"), p(18, "5", "STAT"), p(17, "6", "UNITS"), k(16, "×", "[ ]", "_")),
            listOf(k(13, "↱", w = 1.2f, tint = 3), if (g) p(11, "1", "I/O") else k(11, "1", "RAD", "POLAR"), if (g) p(10, "2", "LIBRARY") else k(10, "2", "STACK", "ARG"), if (g) p(9, "3", "EQ LIB") else k(9, "3", "CMD", "MENU"), k(8, "−", "« »", "\" \"")),
            listOf(k(ON, "ON", "CONT", "OFF", w = 1.2f), k(3, "0", "=", "→"), k(2, ".", ",", "↵"), k(1, "SPC", "π", "∠"), k(0, "+", "{ }", ": :")),
        )
    }
    private val all = rows.flatten().filter { it.code != GAP }

    var onKey: ((Int, Boolean) -> Unit)? = null
    var onMenu: (() -> Unit)? = null
    var onPrograms: (() -> Unit)? = null

    private class Colors(val caseA: Int, val caseB: Int, val keyA: Int, val keyB: Int, val left: Int, val right: Int, val alpha: Int, val frame: Int, val ink: Int)
    private fun c(v: Long) = v.toInt()
    private val col = when (kind) {
        SX -> Colors(c(0xFF544A47), c(0xFF383130), c(0xFF423C3A), c(0xFF1F1B1A), c(0xFFE58A4E), c(0xFF86B2DC), c(0xFFF2F0EA), c(0xFF1E1B1A), c(0xFFF2F0EA))
        GX -> Colors(c(0xFF3C4448), c(0xFF23292C), c(0xFF2E3538), c(0xFF121617), c(0xFFA79BE8), c(0xFF3FBFA4), c(0xFFF2F0EA), c(0xFF14181A), c(0xFFF2F0EA))
        else -> Colors(c(0xFF93B4BC), c(0xFF6C929C), c(0xFF3A3F3D), c(0xFF1B1E1D), c(0xFF27386E), c(0xFF8E2A3C), c(0xFF9FE0DA), c(0xFF0C0E0F), c(0xFFFFFFFF))
    }
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val text = Paint(Paint.ANTI_ALIAS_FLAG).apply { textAlign = Paint.Align.CENTER; typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD) }
    private val smooth = Paint(Paint.FILTER_BITMAP_FLAG)
    private val frame = Bitmap.createBitmap(fw, fh, Bitmap.Config.ARGB_8888)
    private val px = IntArray(fw * fh)
    private val body = RectF(); private val glass = RectF(); private val screen = RectF(); private val menuKey = RectF(); private val gamesKey = RectF(); private val keys = RectF()
    private val fingers = HashMap<Int, Key>()
    private val down = HashSet<Int>()

    fun updateFrame(f: IntArray) { if (f.size < px.size) return; System.arraycopy(f, 0, px, 0, px.size); postInvalidate() }

    override fun onSizeChanged(w: Int, h: Int, ow: Int, oh: Int) {
        if (w <= 0 || h <= 0) return
        letGo()
        val g = minOf(w, h) * 0.015f; val shape = fh / fw.toFloat()
        val keys = RectF(); val strip: RectF
        if (w > h * 1.15f) {
            body.set(g, g, w - g, h - g)
            val side = minOf(w * 0.5f, (h - g * 8) * 0.74f / shape)
            val sw = side - g * 4; val sh = sw * shape
            screen.set(body.left + g * 2, 0f, body.left + g * 2 + sw, 0f); val top = body.top + (body.height() - sh - h * 0.13f - g * 2) / 2
            screen.top = top; screen.bottom = top + sh
            strip = RectF(screen.left, screen.bottom + g * 2, screen.right, screen.bottom + g * 2 + h * 0.13f)
            keys.set(screen.right + g * 3, body.top + g, body.right - g, body.bottom - g)
            // not wider than they'd be on the real one
            val most = keys.height() * 0.98f; if (keys.width() > most) { val spare = (keys.width() - most) / 2; keys.inset(spare, 0f) }
        } else {
            val bw = minOf(w - g * 2, (h - g * 2) * 0.62f); body.set(w / 2f - bw / 2, g, w / 2f + bw / 2, h - g)
            val sw = minOf(bw * 0.9f, (h * 0.3f) / shape); val sh = sw * shape
            screen.set(w / 2f - sw / 2, body.top + g * 2, w / 2f + sw / 2, body.top + g * 2 + sh)
            strip = RectF(body.left + g * 2, screen.bottom + g * 1.6f, body.right - g * 2, screen.bottom + g * 1.6f + minOf(h * 0.045f, bw * 0.1f))
            keys.set(body.left + g, strip.bottom + g * 0.6f, body.right - g, body.bottom - g)
        }
        glass.set(screen); glass.inset(-g * 0.9f, -g * 0.9f); this.keys.set(keys)
        menuKey.set(strip.left, strip.top, strip.left + strip.width() * 0.3f, strip.bottom); gamesKey.set(strip.left + strip.width() * 0.34f, strip.top, strip.right, strip.bottom)
        val rh = keys.height() / rows.size
        for ((i, row) in rows.withIndex()) {
            val u = keys.width() / row.sumOf { it.w.toDouble() }.toFloat(); var x = keys.left
            for (key in row) {
                key.rect.set(x, keys.top + rh * i, x + u * key.w, keys.top + rh * (i + 1)); x += u * key.w
                val mx = minOf(u * 0.09f, rh * 0.12f)
                if (kind == G49 && key.code in 48..51) continue
                key.cap.set(key.rect.left + mx, key.rect.top + rh * (if (key.left.isEmpty() && key.right.isEmpty() && i == 0) 0.2f else 0.33f), key.rect.right - mx, key.rect.bottom - rh * 0.06f)
            }
        }
        if (kind == G49) diamond(rh)
    }

    /** the HP 49G's arrows: a diamond over two rows */
    private fun diamond(rh: Float) {
        val x = keys.left + keys.width() / 2; val w = keys.width() / 2; val y = keys.top + rh
        fun at(code: Int, l: Float, t: Float, rt: Float, b: Float) { val k = all.first { it.code == code }; k.rect.set(x + w * l, y + rh * 2 * t, x + w * rt, y + rh * 2 * b); k.cap.set(k.rect); k.cap.inset(w * 0.03f, rh * 0.05f) }
        at(51, 0.3f, 0.02f, 0.7f, 0.38f); at(50, 0.02f, 0.32f, 0.38f, 0.68f); at(48, 0.62f, 0.32f, 0.98f, 0.68f); at(49, 0.3f, 0.62f, 0.7f, 0.98f)
    }

    private fun slab(cv: Canvas, r: RectF, rad: Float, a: Int, b: Int) { paint.color = Color.BLACK; paint.shader = LinearGradient(0f, r.top, 0f, r.bottom, a, b, Shader.TileMode.CLAMP); cv.drawRoundRect(r, rad, rad, paint); paint.shader = null }
    private fun fit(cv: Canvas, s: String, x: Float, y: Float, width: Float, size: Float) {
        if (s.isEmpty()) return
        text.textSize = size; val w = text.measureText(s); if (w > width) text.textSize = size * width / w
        cv.drawText(s, x, y + text.textSize * 0.36f, text)
    }

    override fun onDraw(cv: Canvas) {
        cv.drawColor(if (kind == G49) c(0xFFD6DBE0) else c(0xFFB9B4AC))
        val rad = minOf(body.width(), body.height()) * 0.05f
        paint.color = 0x50000000; cv.drawRoundRect(RectF(body).apply { offset(0f, rad * 0.16f) }, rad, rad, paint)
        slab(cv, body, rad, col.caseA, col.caseB)
        if (kind == G49) slab(cv, RectF(glass).apply { inset(-rad * 0.12f, -rad * 0.12f) }, rad * 0.5f, c(0xFF1A1D1E), c(0xFF060707)) else { paint.color = col.frame; cv.drawRoundRect(glass, rad * 0.35f, rad * 0.35f, paint) }
        frame.setPixels(px, 0, fw, 0, 0, fw, fh); cv.drawBitmap(frame, null, screen, smooth)
        for ((r, s) in listOf(menuKey to "≡  MENU", gamesKey to "PROGRAMS AND GAMES")) {
            paint.color = if (kind == G49) 0x58000000 else 0x38FFFFFF; cv.drawRoundRect(r, r.height() * 0.3f, r.height() * 0.3f, paint)
            text.color = Color.WHITE; fit(cv, s, r.centerX(), r.centerY(), r.width() * 0.88f, r.height() * 0.42f)
        }
        for (key in all) {
            val r = key.cap; val held = key.code in down; val h = r.height(); val rr = minOf(r.width(), h) * 0.2f
            // what the shift keys make of it
            val over = key.rect.top + (r.top - key.rect.top) * 0.56f; val size = (r.top - key.rect.top) * 0.66f; val half = key.rect.width() * 0.47f
            if (key.left.isNotEmpty() && key.right.isNotEmpty()) {
                text.color = col.left; fit(cv, key.left, key.rect.left + half * 0.53f, over, half, size)
                text.color = col.right; fit(cv, key.right, key.rect.right - half * 0.53f, over, half, size)
            } else { text.color = if (key.left.isNotEmpty()) col.left else col.right; fit(cv, key.left + key.right, key.rect.centerX(), over, half * 2, size) }
            paint.color = 0xFF101010.toInt(); cv.drawRoundRect(RectF(r).apply { inset(-h * 0.03f, -h * 0.03f); bottom += h * 0.05f }, rr, rr, paint)
            val (a, b) = if (kind != G49 && key.label.isEmpty()) c(0xFFEFE8E4) to c(0xFFC4BBB6) else if (kind == G49) when {
                key.tint == 4 -> c(0xFF2FA39A) to c(0xFF1C736D); key.tint == 2 -> c(0xFF4C68B4) to c(0xFF2C4384); key.tint == 3 -> c(0xFFDE5248) to c(0xFFA8302A)
                key.tint == 1 || key.code in 40..45 || key.code <= 4 -> c(0xFF3F5C5C) to c(0xFF1F3434)
                key.label.length == 1 && key.label[0].isDigit() || key.code == 16 || key.code == 8 -> col.keyA to col.keyB
                else -> c(0xFFA39A80) to c(0xFF7A725C) // the ones with letters, ON and ⌫
            } else when (key.tint) {
                1 -> c(0xFFE8EBEE) to c(0xFFB0B7BE)
                2 -> shade(col.left, 1f) to shade(col.left, 0.72f)
                3 -> shade(col.right, 1f) to shade(col.right, 0.72f)
                4 -> if (kind == G49) col.alpha to shade(col.alpha, 0.75f) else col.keyA to col.keyB
                else -> col.keyA to col.keyB
            }
            val f = RectF(r).apply { if (held) offset(0f, h * 0.04f) }
            slab(cv, f, rr, if (held) c(0xFFE5C65A) else a, if (held) c(0xFFC7A63C) else b)
            text.color = if (held || kind != G49 && (key.tint in 1..3 || key.label.isEmpty())) c(0xFF1A1A1C) else col.ink
            val alone = key.label.isEmpty()
            fit(cv, if (alone) key.letter else key.label, f.centerX() - if (!alone && key.letter.isNotEmpty()) f.width() * 0.06f else 0f, f.centerY(), f.width() * (if (key.letter.isNotEmpty()) 0.64f else 0.84f), h * (if (key.label.length > 1) 0.44f else 0.6f))
            if (!alone && key.letter.isNotEmpty()) { if (!held) { text.color = if (kind == G49) col.alpha else 0xC8FFFFFF.toInt(); if (kind == G49) { paint.color = c(0xFF2F7F80); cv.drawRoundRect(RectF(f.right - f.width() * 0.25f, f.top + h * 0.3f, f.right - f.width() * 0.02f, f.bottom - h * 0.04f), rr, rr, paint) } }; fit(cv, key.letter, f.right - f.width() * (if (kind == G49) 0.135f else 0.11f), f.bottom - h * (if (kind == G49) 0.34f else 0.22f), f.width() * 0.2f, h * 0.3f) }
        }
    }
    private fun shade(v: Int, by: Float) = Color.rgb((Color.red(v) * by).toInt(), (Color.green(v) * by).toInt(), (Color.blue(v) * by).toInt())

    // ---- touch ----
    private fun keyAt(x: Float, y: Float) = all.filter { it.rect.contains(x, y) }.minByOrNull { kotlin.math.hypot(x - it.rect.centerX(), y - it.rect.centerY()) }
    override fun pictureArea(): RectF = screen
    override fun controlAt(x: Float, y: Float) = menuKey.around(x, y) || gamesKey.around(x, y) || all.any { it.cap.around(x, y) }
    override val keepsShape get() = true

    private fun send() {
        val now = fingers.values.map { it.code }.toSet()
        for (k in down.toList()) if (k !in now) { down.remove(k); onKey?.invoke(k, false) }
        for (k in now) if (down.add(k)) onKey?.invoke(k, true)
        postInvalidate()
    }
    private fun letGo() { fingers.clear(); send() }

    override fun onTouchEvent(e: MotionEvent): Boolean {
        val i = e.actionIndex; val x = e.getX(i); val y = e.getY(i)
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN, MotionEvent.ACTION_POINTER_DOWN -> {
                if (menuKey.contains(x, y)) { onMenu?.invoke(); return true }
                if (gamesKey.contains(x, y)) { onPrograms?.invoke(); return true }
                keyAt(x, y)?.let { performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP); fingers[e.getPointerId(i)] = it; send() }
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_POINTER_UP -> { fingers.remove(e.getPointerId(i)); send() }
            MotionEvent.ACTION_CANCEL -> letGo()
        }
        return true
    }

    /** the key for one of a keyboard or a gamepad, or -1 */
    fun physicalCode(code: Int): Int {
        fun label(s: String) = all.firstOrNull { it.label == s }?.code ?: -1
        if (code in KeyEvent.KEYCODE_A..KeyEvent.KEYCODE_Z) return all.firstOrNull { it.letter == "${'A' + (code - KeyEvent.KEYCODE_A)}" }?.code ?: -1
        if (code in KeyEvent.KEYCODE_0..KeyEvent.KEYCODE_9) return label("${code - KeyEvent.KEYCODE_0}")
        if (code in KeyEvent.KEYCODE_NUMPAD_0..KeyEvent.KEYCODE_NUMPAD_9) return label("${code - KeyEvent.KEYCODE_NUMPAD_0}")
        if (code in KeyEvent.KEYCODE_F1..KeyEvent.KEYCODE_F6) return rows[0][code - KeyEvent.KEYCODE_F1].code
        return when (code) {
            KeyEvent.KEYCODE_DPAD_UP -> label("▲"); KeyEvent.KEYCODE_DPAD_DOWN -> label("▼"); KeyEvent.KEYCODE_DPAD_LEFT -> label("◀"); KeyEvent.KEYCODE_DPAD_RIGHT -> label("▶")
            KeyEvent.KEYCODE_ENTER, KeyEvent.KEYCODE_NUMPAD_ENTER, KeyEvent.KEYCODE_BUTTON_A -> label("ENTER")
            KeyEvent.KEYCODE_ESCAPE, KeyEvent.KEYCODE_BUTTON_START -> ON
            KeyEvent.KEYCODE_BUTTON_B, KeyEvent.KEYCODE_DEL -> label("⌫"); KeyEvent.KEYCODE_BUTTON_X -> rows[0][0].code; KeyEvent.KEYCODE_BUTTON_Y -> rows[0][1].code
            KeyEvent.KEYCODE_BUTTON_L1 -> rows[0][4].code; KeyEvent.KEYCODE_BUTTON_R1 -> rows[0][5].code; KeyEvent.KEYCODE_BUTTON_SELECT -> label("SPC")
            KeyEvent.KEYCODE_SPACE -> label("SPC"); KeyEvent.KEYCODE_PERIOD, KeyEvent.KEYCODE_NUMPAD_DOT -> label("."); KeyEvent.KEYCODE_FORWARD_DEL -> label("DEL")
            KeyEvent.KEYCODE_SHIFT_LEFT -> label("↰"); KeyEvent.KEYCODE_SHIFT_RIGHT -> label("↱"); KeyEvent.KEYCODE_ALT_LEFT, KeyEvent.KEYCODE_ALT_RIGHT -> all.first { it.tint == 4 }.code
            KeyEvent.KEYCODE_MINUS, KeyEvent.KEYCODE_NUMPAD_SUBTRACT -> label("−"); KeyEvent.KEYCODE_EQUALS, KeyEvent.KEYCODE_PLUS, KeyEvent.KEYCODE_NUMPAD_ADD -> label("+")
            KeyEvent.KEYCODE_SLASH, KeyEvent.KEYCODE_NUMPAD_DIVIDE -> label("÷"); KeyEvent.KEYCODE_STAR, KeyEvent.KEYCODE_NUMPAD_MULTIPLY -> label("×"); KeyEvent.KEYCODE_APOSTROPHE -> label("'")
            else -> -1
        }
    }
}

/** The programs for a calculator: files in its own form, which begin with HPHP48 or HPHP49. */
object CalculatorFiles {
    fun isProgram(d: ByteArray, newer: Boolean) = d.size > 13 && String(d, 0, 7, Charsets.ISO_8859_1).let { it == if (newer) "HPHP49-" else "HPHP48-" }
    fun list(dir: java.io.File) = dir.listFiles()?.filter { it.isFile && !it.name.startsWith(".") }.orEmpty().sortedBy { it.name.lowercase() }
    /** keeps the programs among these files, also in zips; how many, and how many were written as text */
    fun add(dir: java.io.File, files: List<Pair<String, java.io.InputStream>>, newer: Boolean): Pair<List<java.io.File>, Int> {
        val out = ArrayList<java.io.File>(); var asText = 0
        fun one(name: String, d: ByteArray) {
            if (d.size > 4 && String(d, 0, 4, Charsets.ISO_8859_1) == "%%HP") asText++
            if (!isProgram(d, newer)) return
            val n = name.substringAfterLast('/').substringAfterLast('\\').replace(Regex("[^A-Za-z0-9._ +-]"), "_").trimStart('.').ifBlank { "GAME" }
            java.io.File(dir, n).let { f -> f.writeBytes(d); out += f }
        }
        fun limited(s: java.io.InputStream): ByteArray { val b = java.io.ByteArrayOutputStream(); val t = ByteArray(8192); while (b.size() < 5_000_000) { val n = s.read(t); if (n < 0) break; b.write(t, 0, n) }; return b.toByteArray() }
        for ((name, s) in files) {
            val b = java.io.BufferedInputStream(s); b.mark(4); val zip = b.read() == 'P'.code && b.read() == 'K'.code; b.reset()
            if (!zip) { one(name, limited(b)); continue }
            val z = java.util.zip.ZipInputStream(b); var n = 0
            while (n++ < 2000) { val e = z.nextEntry ?: break; if (!e.isDirectory) one(e.name, limited(z)) }
        }
        return out to asText
    }
}
