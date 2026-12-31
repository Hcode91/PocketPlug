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

/** The home computers that share [HomeComputerView]: their keyboards, colours and what a pad can press on them. */
enum class HomeLook(val library: String, val hasPad: Boolean, val ascii: Boolean, val drives: Boolean = false) {
    ALICE32("alice", true, false), ALICE90("alice", true, false), APPLE1("apple1", false, true), ABC80("abc80", true, true),
    PCW8256("pcw", true, false, true), PCW9512("pcw", true, false, true);

    /** One key: what it sends, what it sends with SHIFT (machines that take characters), its second legend and the word above it. */
    class K(val label: String, val code: Int, val units: Float = 1f, val top: String = "", val alt: Int = 0, val word: String = "", val tint: Int = 0) { val rect = RectF(); var down = false }

    val rows: List<List<K>> by lazy { when (this) {
        ALICE32, ALICE90 -> alice()
        APPLE1 -> apple1()
        ABC80 -> abc80()
        PCW8256, PCW9512 -> pcw()
    } }
    /** how far each row starts from the left, in keys */
    val inset: FloatArray get() = when (this) {
        ALICE32 -> floatArrayOf(0f, 0.5f, 0f, 0f); ALICE90 -> floatArrayOf(0f, 0.5f, 0f, 0f, 3.2f)
        APPLE1 -> floatArrayOf(0f, 0f, 0f, 0.3f, 3f); ABC80 -> floatArrayOf(0.4f, 0f, 0f, 0f, 3f)
        else -> floatArrayOf(0f, 0f, 0f, 0f, 0f, 0f)
    }
    val width: Float get() = rows.withIndex().maxOf { (i, r) -> inset[i] + r.sumOf { it.units.toDouble() }.toFloat() }
    /** keys that stay down for the next one */
    val mods: Set<Int> get() = when (this) { ALICE32, ALICE90 -> setOf(62, 6); PCW8256, PCW9512 -> setOf(21, 87, 73); else -> setOf(SHIFT, CTRL) }

    val sets: List<Keys> by lazy { when (this) {
        ALICE32, ALICE90 -> listOf(set("Q S Z W", "Z", "W", "Q", "S", "SPACE", "ENTER"), set("S D", "E", "X", "S", "D", "SPACE", "ENTER"), set("K M O ;", "O", ";", "K", "M", "SPACE", "ENTER"))
        ABC80 -> listOf(set("W A S D", "W", "S", "A", "D", "SPACE", "RETURN"), set("8 2 4 6", "8", "2", "4", "6", "5", "RETURN"), set("A Z , .", "A", "Z", ",", ".", "SPACE", "RETURN"))
        PCW8256, PCW9512 -> listOf(set("Q A O P", "Q", "A", "O", "P", "SPACE", "RETURN"), set("Cursor keys", "↑", "↓", "←", "→", "SPACE", "RETURN"), set("A Z , .", "A", "Z", ",", ".", "SPACE", "RETURN"),
            Keys("Joystick", intArrayOf(JOY, JOY + 1, JOY + 2, JOY + 3, JOY + 4, codeOf("SPACE"))))
        APPLE1 -> listOf(Keys("", IntArray(6)))
    } }
    /** the three small keys by the pad */
    val small: List<String> get() = when (this) { ALICE32, ALICE90 -> listOf("1", "O", "N"); ABC80 -> listOf("1", "J", "N"); else -> listOf("1", "S", "N") }

    /** what the pad presses: up, down, left, right, the big button, the second one; JOY = the joystick instead */
    class Keys(val name: String, val codes: IntArray)
    private fun set(name: String, vararg k: String) = Keys(name, IntArray(6) { codeOf(k[it]) })

    val names: List<Pair<String, Int>> by lazy { rows.flatten().filter { it.code != SHIFT && it.code != CTRL && it.code != LOCK && it.label.isNotEmpty() || it.units > 4 }.map { (if (it.units > 4) "SPACE" else it.label) to it.code }.distinctBy { it.second } }
    fun codeOf(n: String) = names.firstOrNull { it.first == n }?.second ?: 0
    fun nameOf(code: Int) = if (code in JOY..JOY + 4) listOf("↑", "↓", "←", "→", "FIRE")[code - JOY] else names.firstOrNull { it.second == code }?.first ?: "?"
    fun parse(s: String?): Keys? {
        s ?: return null
        sets.firstOrNull { it.name == s }?.let { return it }
        val c = s.split(',').mapNotNull { it.toIntOrNull() }
        return if (c.size == 6) Keys("My own", c.toIntArray()) else null
    }
    fun store(k: Keys) = if (sets.any { it === k }) k.name else k.codes.joinToString(",")

    // ---- the keyboards ----
    // Alice: line * 8 + bit of the matrix, the keys in the French order; the words are what CONTROL types
    private fun alice(): List<List<K>> {
        fun k(l: String, code: Int, top: String = "", word: String = "", u: Float = 1f) = K(l, code, u, top, word = word)
        val a = listOf(
            listOf(k("1", 12, "!", "RUN"), k("2", 20, "\"", "CONT"), k("3", 28, "#", "CSAVE"), k("4", 36, "$", "CLOAD"), k("5", 44, "%", "NEW"), k("6", 52, "&", "LIST"), k("7", 60, "'", "CLEAR"),
                k("8", 5, "(", "CLS"), k("9", 13, ")", "PRINT"), k("0", 4), k(":", 21, "*", "END"), k("-", 45, "=", "STOP"), k("BREAK", 22, u = 1.4f)),
            listOf(k("A", 10, word = "L.DEL"), k("Z", 58, word = "↑"), k("E", 40, word = "SET"), k("R", 18, word = "RESET"), k("T", 34, word = "READ"), k("Y", 11, word = "RESTORE"), k("U", 42, word = "FOR"),
                k("I", 9, word = "NEXT"), k("O", 57, word = "STEP"), k("P", 2, word = "INKEY$"), k("@", 0, word = "INPUT"), k("ENTER", 51, u = 1.9f)),
            listOf(k("CTRL", 6, u = 1.1f), k("Q", 8, word = "←"), k("S", 26, word = "→"), k("D", 32, word = "GOSUB"), k("F", 48, word = "RETURN"), k("G", 56, word = "IF"), k("H", 1, word = "THEN"),
                k("J", 17, word = "GOTO"), k("K", 25, word = "SOUND"), k("L", 33, word = "PEEK"), k("M", 29, word = "COS"), k(";", 61, "+", "POKE")),
            listOf(k("SHIFT", 62, u = 1.6f), k("W", 19, word = "↓"), k("X", 3, word = "SGN"), k("C", 24, word = "INT"), k("V", 50, word = "RND"), k("B", 16, word = "ABS"), k("N", 49, word = "SIN"),
                k(",", 37, "<", "TAN"), k(".", 53, ">", "LOG"), k("/", 41, "?", "SQR")) + (if (this == ALICE32) listOf(k("SPACE", 59, u = 2.8f)) else listOf(k("SHIFT", 62, u = 1.8f))),
        )
        return if (this == ALICE32) a else a + listOf(listOf(K("", 59, 7f)))
    }

    private fun chars(s: String, alt: String = "") = s.mapIndexed { i, ch -> val b = alt.getOrNull(i)?.takeIf { it != ' ' }; K("$ch", ch.code, top = b?.toString() ?: "", alt = b?.code ?: 0) }
    // the Apple I takes the seven bits of a character from whatever keyboard was wired to it; shifted letters as on a Teletype
    private fun apple1() = listOf(
        listOf(K("ESC", 27)) + chars("1234567890:-", "!\"#$%&'() *=") + listOf(K("RESET", 200, 1.5f, tint = 1)),
        listOf(K("CTRL", CTRL, 1.4f)) + chars("QWERTYUIOP", "        _@") + listOf(K("RETURN", 13, 1.9f), K("CLEAR", 201, 1.2f, tint = 1)),
        listOf(K("_", 95, 1.7f, "RUB OUT")) + chars("ASDFGHJKL;", "       [\\+") + listOf(K("'", 39, alt = 34, top = "\"")),
        listOf(K("SHIFT", SHIFT, 1.8f)) + chars("ZXCVBNM,./", "     ^]<>?") + listOf(K("SHIFT", SHIFT, 1.8f)),
        listOf(K("", 32, 7.5f)),
    )
    // Swedish: Ä Ö Å Ü É are [ \ ] ^ @, their small letters { | } ~ `
    private fun abc80() = listOf(
        chars("1234567890+", "!\"#$%&/()=?").map { if (it.alt == '$'.code) K(it.label, it.code, 1f, "¤", it.alt) else it } + listOf(K("É", 64, alt = 96), K("←", 8), K("→", 9), K("RESET", 200, 1.3f, tint = 1)),
        listOf(K("CTRL", CTRL, 1.5f)) + chars("QWERTYUIOP") + listOf(K("Å", 93), K("Ü", 94), K("RETURN", 13, 1.8f)),
        listOf(K("LOCK", LOCK, 1.8f)) + chars("ASDFGHJKL") + listOf(K("Ö", 92), K("Ä", 91), K("'", 39, alt = 42, top = "*")),
        listOf(K("SHIFT", SHIFT, 1.3f), K("<", 60, alt = 62, top = ">")) + chars("ZXCVBNM") + listOf(K(",", 44, alt = 59, top = ";"), K(".", 46, alt = 58, top = ":"), K("-", 45, alt = 95, top = "_"), K("SHIFT", SHIFT, 1.9f)),
        listOf(K("", 32, 7.5f)),
    )
    // PCW: line * 8 + bit of the sixteen bytes of memory the keyboard is
    private fun pcw(): List<List<K>> {
        fun k(l: String, code: Int, top: String = "", u: Float = 1f, tint: Int = 0) = K(l, code, u, top, tint = tint)
        return listOf(
            listOf(k("f1 f2", 2, u = 1.25f, tint = 2), k("f3 f4", 0, u = 1.25f, tint = 2), k("f5 f6", 72, u = 1.25f, tint = 2), k("f7 f8", 76, u = 1.25f, tint = 2), k("PTR", 9, u = 1.2f, tint = 2), k("EXIT", 8, u = 1.2f, tint = 2),
                k("CUT", 10, u = 1.2f, tint = 2), k("COPY", 11, u = 1.2f, tint = 2), k("PASTE", 3, u = 1.25f, tint = 2), k("CAN", 74, u = 1.2f, tint = 2), k("EXTRA", 73, u = 1.35f, tint = 2), k("DEL →", 16, u = 1.4f, tint = 2)),
            listOf(k("STOP", 66, u = 1.1f, tint = 2), k("1", 64, "!"), k("2", 65, "\""), k("3", 57, "£"), k("4", 56, "$"), k("5", 49, "%"), k("6", 48, "'"), k("7", 41, "&"), k("8", 40, "*"), k("9", 33, "("), k("0", 32, ")"), k("-", 25, "_"), k("=", 24, "+"),
                k("← DEL", 79, u = 1.9f, tint = 2)),
            listOf(k("TAB", 68, u = 1.5f, tint = 2), k("Q", 67), k("W", 59), k("E", 58), k("R", 50), k("T", 51), k("Y", 43), k("U", 42), k("I", 35), k("O", 34), k("P", 27), k("[", 26, "{"), k("]", 17, "}"), k("RETURN", 18, u = 1.5f, tint = 2)),
            listOf(k("LOCK", 70, u = 1.7f, tint = 2), k("A", 69), k("S", 60), k("D", 61), k("F", 53), k("G", 52), k("H", 44), k("J", 45), k("K", 37), k("L", 36), k(";", 29, ":"), k("§", 28, "<"), k("#", 19, ">"), k("ENTER", 77, u = 1.3f, tint = 2)),
            listOf(k("SHIFT", 21, u = 2.1f, tint = 2), k("Z", 71), k("X", 63), k("C", 62), k("V", 55), k("B", 54), k("N", 46), k("M", 38), k(",", 39), k(".", 31), k("/", 30, "?"), k("½", 22, "@"), k("SHIFT", 21, u = 1.9f, tint = 2)),
            listOf(k("ALT", 87, u = 1.4f, tint = 2), k("[+]", 23, tint = 2), k("", 47, u = 6.2f), k("[-]", 75, tint = 2), k("←", 15, tint = 2), k("↓", 78, tint = 2), k("↑", 14, tint = 2), k("→", 6, tint = 2), k("0", 1, u = 1.4f, tint = 2)),
        )
    }

    companion object {
        const val JOY = 1000; const val SHIFT = -1; const val CTRL = -2; const val LOCK = -3
        fun of(id: String) = when (id) { "alice32" -> ALICE32; "alice90" -> ALICE90; "apple1" -> APPLE1; "abc80" -> ABC80; "pcw9512" -> PCW9512; else -> PCW8256 }
        val PARTS = listOf("Up", "Down", "Left", "Right", "Big button", "Second button")
    }
}

/**
 * A home computer of around 1980: its screen, its recorder or disk drives (tap them for games), its keyboard, and
 * where it has any use a pad that presses the keys a game is steered with ([HomeLook.Keys], chosen for each game).
 * Drawn without photos and with no maker's name.
 *
 * Upright: screen, recorder, keyboard, and the pad as well when there's room, else keyboard or pad. Sideways: the
 * picture with the keyboard under it, or between the halves of the pad.
 */
@SuppressLint("ViewConstructor", "ClickableViewAccessibility")
class HomeComputerView(ctx: Context, private val fw: Int, private val fh: Int, val look: HomeLook) : View(ctx), SkinPicture {

    var onKey: ((Int, Boolean) -> Unit)? = null
    var onJoy: ((Int) -> Unit)? = null
    var onMenu: (() -> Unit)? = null
    var onGames: (() -> Unit)? = null
    var onKeys: (() -> Unit)? = null
    var onKeysShown: ((Boolean) -> Unit)? = null
    var label: String? = null
        set(v) { field = v; postInvalidate() }
    var isDisc = look.drives
        set(v) { field = v; postInvalidate() }
    var keys = look.sets[0]
        set(v) { letGo(); field = v; postInvalidate() }
    var keysShown = true
        set(v) { field = v || !look.hasPad; place(width, height); postInvalidate() }
    /** the core's mediaActivity: 1 tape running, 2 recording, 4 / 8 the drives, how far the tape is << 8 */
    var activity = 0
        set(v) { if (v != field) { field = v; postInvalidate() } }

    private val rows = look.rows
    private val all = rows.flatten()
    private val latched = HashSet<Int>()
    /** the ABC 80's letters are capitals unless this is off */
    private var capitals = true

    private class Colors(val caseA: Long, val caseB: Long, val keyA: Long, val keyB: Long, val ink: Long, val tintA: Long, val tintB: Long, val tintInk: Long, val desk: Long, val fire: Long, val tv: Long)
    private val col = when (look) {
        HomeLook.ALICE32 -> Colors(0xFFE0301F, 0xFFB91F14, 0xFF3A3A3C, 0xFF1E1E20, 0xFFFFFFFF, 0xFF3A3A3C, 0xFF1E1E20, 0xFFFFFFFF, 0xFFB9A78C, 0xFF2B2B2D, 0xFF2A2A2C)
        HomeLook.ALICE90 -> Colors(0xFFE0301F, 0xFFB91F14, 0xFFF3F1EA, 0xFFD4D0C4, 0xFF1E1E1E, 0xFFF3F1EA, 0xFFD4D0C4, 0xFF1E1E1E, 0xFFB9A78C, 0xFF2B2B2D, 0xFF2A2A2C)
        HomeLook.APPLE1 -> Colors(0xFF9A6A3C, 0xFF6E4522, 0xFF4A4A4E, 0xFF29292C, 0xFFFFFFFF, 0xFFD85A2C, 0xFFA93C16, 0xFFFFFFFF, 0xFF3C3A34, 0xFFD85A2C, 0xFF20201F)
        HomeLook.ABC80 -> Colors(0xFFD9CDB2, 0xFFB9A988, 0xFF5A4636, 0xFF38291E, 0xFFFFFFFF, 0xFFC96A2A, 0xFF9A4A16, 0xFFFFFFFF, 0xFF4A5A4E, 0xFFC96A2A, 0xFF4A3A2E)
        else -> Colors(0xFFECE6D4, 0xFFCFC7B0, 0xFFF7F3E6, 0xFFDDD6C2, 0xFF22221E, 0xFFB9B39F, 0xFF958F7C, 0xFF22221E, 0xFF55606A, 0xFF3E8E54, 0xFFE4DDC9)
    }

    private fun c(v: Long) = v.toInt()
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val pen = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    private val text = Paint(Paint.ANTI_ALIAS_FLAG).apply { textAlign = Paint.Align.CENTER; typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD) }
    private val smooth = Paint(Paint.FILTER_BITMAP_FLAG)
    private val frame = Bitmap.createBitmap(fw, fh, Bitmap.Config.ARGB_8888)
    private val px = IntArray(fw * fh)

    private var wide = false; private var boardOn = true; private var padOn = true; private var u = 1f
    private val tv = RectF(); private val screen = RectF(); private val deck = RectF(); private val cassette = RectF(); private val board = RectF(); private val padBase = RectF()
    private val menuKey = RectF(); private val swapKey = RectF()
    private val small = Array(4) { RectF() }
    private val smallCodes = IntArray(3) { look.codeOf(look.small[it]) }
    private var dx = 0f; private var dy = 0f; private var dr = 0f
    private val fire = PointF(); private val two = PointF(); private var br = 0f

    // what each finger holds: a key of the keyboard, parts of the pad (a mask), or a small key
    private val fingers = HashMap<Int, HomeLook.K>(); private val sent = HashMap<HomeLook.K, Int>(); private val padAt = HashMap<Int, Int>(); private val smallAt = HashMap<Int, Int>()
    private var padMask = 0
    /** a gamepad's part of it */
    var externalMask = 0
        set(v) { if (v != field) { field = v; press() } }
    private val down = HashSet<Int>(); private var joy = 0

    fun updateFrame(f: IntArray) { if (f.size < px.size) return; System.arraycopy(f, 0, px, 0, px.size); postInvalidate() }

    override fun onSizeChanged(w: Int, h: Int, ow: Int, oh: Int) = place(w, h)

    private fun place(vw: Int, vh: Int) {
        if (vw <= 0 || vh <= 0) return
        val w = vw.toFloat(); val h = vh.toFloat(); val g = minOf(w, h) * 0.014f
        wide = w > h * 1.3f
        letGo(); padBase.setEmpty(); board.setEmpty(); tv.setEmpty()
        // more rows need a taller board
        val shape = if (rows.size > 5) 0.6f else if (rows.size > 4) 0.54f else 0.46f
        if (!wide) {
            val sw = minOf(w * 0.92f, h * 0.42f / 0.75f); val sh = sw * 0.75f; val e = sw * 0.04f
            screen.set(w / 2 - sw / 2, g + e, w / 2 + sw / 2, g + e + sh); tv.set(screen.left - e, g, screen.right + e, screen.bottom + e * 1.3f)
            deck.set(g, tv.bottom + g, w - g, tv.bottom + g + minOf(w * 0.17f, h * 0.085f))
            val top = deck.bottom + g; val room = h - top - g
            val both = look.hasPad && room > w * (shape + 0.42f)
            boardOn = both || keysShown || !look.hasPad; padOn = look.hasPad && (both || !keysShown)
            if (both) { val kh = w * shape; placeBoard(RectF(g, top, w - g, top + kh)); placePad(RectF(g, top + kh + g, w - g, h - g)) }
            else if (boardOn) placeBoard(RectF(g, top, w - g, top + minOf(room, w * (shape + 0.1f)))) else placePad(RectF(g, top, w - g, h - g))
        } else if (keysShown || !look.hasPad) {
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
        val m = r.width() * 0.025f
        u = (r.width() - m * 2) / look.width
        val top = r.top + r.height() * 0.045f; val kh = (r.bottom - r.height() * 0.04f - top) / rows.size
        for ((n, row) in rows.withIndex()) {
            var x = r.left + m + look.inset[n] * u
            for (k in row) { k.rect.set(x + u * 0.03f, top + kh * (n + 0.03f), x + (k.units - 0.03f) * u, top + kh * (n + 0.97f)); x += k.units * u }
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
        cv.drawColor(c(col.desk))
        frame.setPixels(px, 0, fw, 0, 0, fw, fh)
        val e = tv.width() * 0.03f
        paint.color = 0x50000000; cv.drawRoundRect(RectF(tv).apply { offset(0f, e * 0.4f) }, e, e, paint)
        slab(cv, tv, e, c(col.tv), if (look.drives) c(col.caseB) else c(0xFF141414))
        paint.color = Color.BLACK; cv.drawRoundRect(RectF(screen).apply { inset(-e * 0.35f, -e * 0.35f) }, e * 0.6f, e * 0.6f, paint)
        cv.drawBitmap(frame, null, screen, smooth)
        drawDeck(cv)
        if (boardOn) drawBoard(cv)
        if (padOn) drawPad(cv)
    }

    private fun drawDeck(cv: Canvas) {
        val rad = deck.height().coerceAtMost(deck.width()) * 0.06f
        slab(cv, deck, rad, if (look == HomeLook.APPLE1) c(0xFF2A2A2B) else c(col.caseA), if (look == HomeLook.APPLE1) c(0xFF161617) else c(col.caseB))
        for ((r, s) in listOf(menuKey to "MENU", swapKey to (if (!look.hasPad || boardOn && padOn) "GAMES" else if (keysShown) "PAD" else "KEYS"))) {
            paint.color = c(0xFF1C1C1E); cv.drawRoundRect(r, rad, rad, paint)
            text.color = Color.WHITE; fit(cv, s, r, minOf(r.height() * 0.4f, r.width() * 0.26f))
        }
        val t = cassette; val h = t.height(); val w = t.width(); val on = activity and 3 != 0
        paint.color = c(0xFF101011); cv.drawRoundRect(t, rad, rad, paint)
        if (isDisc) {
            // a drive's front: slot, latch, light, and the disk's label showing in it
            val slot = RectF(t.left + w * 0.05f, t.top + h * 0.52f, t.right - w * 0.05f, t.top + h * 0.66f)
            paint.color = c(0xFF2E2E30); cv.drawRoundRect(RectF(t).apply { inset(h * 0.05f, h * 0.05f) }, rad, rad, paint)
            paint.color = Color.BLACK; cv.drawRoundRect(slot, h * 0.03f, h * 0.03f, paint)
            label?.let { s ->
                val l = RectF(t.left + w * 0.08f, t.top + h * 0.12f, t.right - w * 0.08f, slot.centerY())
                paint.color = c(0xFFF4F0E4); cv.drawRoundRect(l, h * 0.03f, h * 0.03f, paint)
                text.color = c(0xFF222222); fit(cv, short(s, l), l, l.height() * 0.62f)
            }
            paint.color = if (activity and 12 != 0) c(0xFFFF3A2C) else c(0xFF5A1A14); cv.drawRoundRect(RectF(t.left + w * 0.06f, t.top + h * 0.76f, t.left + w * 0.06f + h * 0.2f, t.top + h * 0.86f), h * 0.02f, h * 0.02f, paint)
            paint.color = c(0xFF4A4A4E); cv.drawRoundRect(RectF(t.right - w * 0.06f - h * 0.35f, t.top + h * 0.74f, t.right - w * 0.06f, t.top + h * 0.88f), h * 0.03f, h * 0.03f, paint)
            if (label == null) { text.color = c(0xFFB8B8B8); fit(cv, "Tap to add a game", RectF(t.left, t.top, t.right, slot.top), h * 0.28f) }
            return
        }
        if (label == null) { text.color = c(0xFFD0D0D0); fit(cv, if (look == HomeLook.APPLE1) "Tap to add a program" else "Tap to add a game", t, h * 0.3f); return }
        val far = (activity shr 8 and 255) / 100f
        slab(cv, RectF(t).apply { inset(h * 0.04f, h * 0.04f) }, rad, c(0xFF55555A), c(0xFF303034))
        val l = RectF(t.left + w * 0.04f, t.top + h * 0.09f, t.right - w * 0.04f, t.top + h * 0.4f); paint.color = c(0xFFF4F0E4); cv.drawRoundRect(l, h * 0.03f, h * 0.03f, paint)
        text.color = c(0xFF222222); fit(cv, short(label!!, l), l, l.height() * 0.72f)
        val y = t.top + h * 0.67f; val full = h * 0.2f; val turn = if (on) System.currentTimeMillis() / 6 % 360 else 0L
        for (i in 0..1) {
            val x = t.centerX() + (if (i == 0) -1 else 1) * minOf(w * 0.17f, h * 0.75f); val much = if (i == 0) 1 - far else far
            paint.color = c(0xFF5B3A2A); cv.drawCircle(x, y, h * 0.1f + (full - h * 0.1f) * much.coerceIn(0f, 1f), paint)
            paint.color = c(0xFFEDE8DA); cv.drawCircle(x, y, h * 0.085f, paint)
            pen.color = c(0xFF24211F); pen.strokeWidth = h * 0.022f
            cv.save(); cv.rotate(-turn.toFloat(), x, y); for (k in 0..2) { cv.rotate(60f, x, y); cv.drawLine(x - h * 0.06f, y, x + h * 0.06f, y, pen) }; cv.restore()
        }
        paint.color = if (activity and 2 != 0) c(0xFFFF3A2C) else if (on) c(0xFF48C84A) else c(0xFF4A4A40); cv.drawCircle(t.right - w * 0.06f, y, h * 0.045f, paint)
        if (on) postInvalidateDelayed(40)
    }
    private fun short(name: String, l: RectF): String {
        var s = name; text.textSize = l.height() * 0.72f
        while (s.length > 5 && text.measureText(s) > l.width() * 1.35f) s = s.dropLast(2) + "…"
        return s
    }

    private fun drawBoard(cv: Canvas) {
        val rad = board.width() * 0.014f
        paint.color = 0x50000000; cv.drawRoundRect(RectF(board).apply { offset(0f, board.height() * 0.014f) }, rad, rad, paint)
        slab(cv, board, rad, c(col.caseA), c(col.caseB))
        val words = look == HomeLook.ALICE32
        for (k in all) {
            val held = k.down || k.code in latched || (k.code == HomeLook.LOCK && capitals)
            // the Alice 32 has its words on the case, above flat keys
            val r = if (words) RectF(k.rect).apply { top += height() * 0.24f; inset(u * 0.05f, 0f) } else k.rect
            if (words && k.word.isNotEmpty()) { text.color = Color.WHITE; fit(cv, k.word, RectF(k.rect).apply { bottom = r.top }, k.rect.height() * 0.2f) }
            paint.color = c(0xFF151515); cv.drawRoundRect(r, u * 0.1f, u * 0.1f, paint)
            val d = if (held) r.height() * 0.05f else 0f
            val f = RectF(r.left + u * 0.05f, r.top + r.height() * 0.03f + d, r.right - u * 0.05f, r.bottom - r.height() * (if (words) 0.08f else 0.14f) + d)
            val a = if (k.tint != 0) col.tintA else col.keyA; val b = if (k.tint != 0) col.tintB else col.keyB
            slab(cv, f, u * 0.09f, if (held) c(0xFFE5C65A) else c(a), if (held) c(0xFFC7A63C) else c(b))
            if (k.label.isEmpty()) continue
            text.color = if (held) c(0xFF22221E) else if (k.tint != 0) c(col.tintInk) else c(col.ink)
            val s = minOf(u, f.height())
            val main = if (k.top.isNotEmpty()) f.top + f.height() * 0.7f else f.centerY()
            if (k.top.isNotEmpty()) fit(cv, k.top, f, s * (if (k.top.length > 1) 0.26f else 0.38f), f.top + f.height() * 0.27f)
            fit(cv, k.label, f, s * (if (k.label.length > 1) 0.32f else if (k.top.isNotEmpty()) 0.46f else 0.56f), main)
        }
    }

    private fun drawPad(cv: Canvas) {
        if (!padBase.isEmpty) slab(cv, padBase, padBase.height() * 0.05f, c(col.caseA), c(col.caseB))
        val on = padMask or externalMask; val gold = c(0xFFE5C65A); val dark = c(0xFF1E1E20); val pale = c(0xFFEDEAE0)
        paint.color = dark; cv.drawCircle(dx, dy, dr, paint)
        val a = dr * 0.3f
        paint.color = pale
        cv.drawRoundRect(RectF(dx - a, dy - dr * 0.88f, dx + a, dy + dr * 0.88f), a * 0.35f, a * 0.35f, paint); cv.drawRoundRect(RectF(dx - dr * 0.88f, dy - a, dx + dr * 0.88f, dy + a), a * 0.35f, a * 0.35f, paint)
        for (d in 0..3) {
            val ox = if (d == 2) -1 else if (d == 3) 1 else 0; val oy = if (d == 0) -1 else if (d == 1) 1 else 0
            val r = RectF(dx + ox * dr * 0.6f - a, dy + oy * dr * 0.6f - a, dx + ox * dr * 0.6f + a, dy + oy * dr * 0.6f + a)
            if (on and (1 shl d) != 0) { paint.color = gold; cv.drawRoundRect(r, a * 0.35f, a * 0.35f, paint) }
            text.color = dark; fit(cv, look.nameOf(keys.codes[d]), r, a * 0.9f)
        }
        for ((p, i) in listOf(fire to 4, two to 5)) {
            val h = on and (1 shl i) != 0
            paint.color = dark; cv.drawCircle(p.x, p.y, br * 1.1f, paint)
            paint.color = if (h) gold else if (i == 4) c(col.fire) else c(0xFF5C5A55); cv.drawCircle(p.x, p.y, br, paint)
            pen.color = 0x60FFFFFF; pen.strokeWidth = br * 0.05f; cv.drawCircle(p.x, p.y, br * 0.92f, pen)
            text.color = Color.WHITE; fit(cv, look.nameOf(keys.codes[i]), RectF(p.x - br * 0.85f, p.y - br, p.x + br * 0.85f, p.y + br), br * 0.5f)
        }
        for ((i, s) in (look.small + keys.name).withIndex()) {
            val r = small[i]; val h = r.height()
            paint.color = dark; cv.drawRoundRect(r, h * 0.24f, h * 0.24f, paint)
            paint.color = if (smallAt.containsValue(i)) gold else if (i == 3) c(0xFF3C3A36) else pale; cv.drawRoundRect(RectF(r).apply { inset(h * 0.07f, h * 0.07f) }, h * 0.2f, h * 0.2f, paint)
            text.color = if (i == 3) Color.WHITE else dark; fit(cv, s, r, minOf(h * 0.42f, r.width() * 0.24f))
        }
    }

    // ---- touch ----
    /** what a key sends now, with SHIFT, CTRL and the capitals of the machines that take characters */
    private fun codeNow(k: HomeLook.K): Int {
        if (!look.ascii) return k.code
        val shift = HomeLook.SHIFT in latched || fingers.values.any { it.code == HomeLook.SHIFT }; val ctrl = HomeLook.CTRL in latched || fingers.values.any { it.code == HomeLook.CTRL }
        if (ctrl && k.code in 64..95) return k.code and 31
        if (shift && k.alt != 0) return k.alt
        // ABC 80: small letters, also Ä Ö Å Ü É
        if (look == HomeLook.ABC80 && k.code in 64..94 && capitals == shift) return k.code + 32
        return k.code
    }

    /** works out every key that's held, and sends what changed */
    private fun press() {
        val now = HashSet<Int>(); var j = 0
        val m = padMask or externalMask
        if (look.hasPad) for (i in 0..5) if (m and (1 shl i) != 0) { val k = keys.codes[i]; if (k >= HomeLook.JOY) j = j or (1 shl (k - HomeLook.JOY)) else now += k }
        for (k in fingers.values) if (k.code >= 0) now += sent.getOrPut(k) { codeNow(k) }
        sent.keys.retainAll(fingers.values.toSet())
        if (!look.ascii) now += latched
        for (i in smallAt.values) if (i < 3) now += smallCodes[i]
        // letting go first: a slide from one key to the next never holds both
        for (k in down.toList()) if (k !in now) { down.remove(k); onKey?.invoke(k, false) }
        for (k in now) if (down.add(k)) onKey?.invoke(k, true)
        if (j != joy) { joy = j; onJoy?.invoke(j) }
        postInvalidate()
    }
    private fun letGo() { for (k in fingers.values) k.down = false; fingers.clear(); padAt.clear(); smallAt.clear(); latched.clear(); padMask = 0; press() }

    private fun parts(x: Float, y: Float): Int {
        val ax = x - dx; val ay = y - dy; val d = hypot(ax, ay)
        if (d < dr * 1.25f) {
            if (d < dr * 0.18f) return 0
            return (if (abs(ax) > d * 0.4f) (if (ax > 0) 8 else 4) else 0) or (if (abs(ay) > d * 0.4f) (if (ay > 0) 2 else 1) else 0)
        }
        val a = hypot(x - fire.x, y - fire.y); val b = hypot(x - two.x, y - two.y)
        return if (minOf(a, b) > br * 1.45f) -1 else if (a < b) 16 else 32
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
                if (near(swapKey, x, y)) { if (!look.hasPad || boardOn && padOn) onGames?.invoke() else { keysShown = !keysShown; onKeysShown?.invoke(keysShown) }; return true }
                if (cassette.contains(x, y)) { onGames?.invoke(); return true }
                val k = keyAt(x, y); val s = if (padOn) small.indexOfFirst { near(it, x, y) } else -1
                if (k != null) {
                    tick()
                    if (k.code == HomeLook.LOCK) { capitals = !capitals; postInvalidate(); return true }
                    k.down = true; fingers[id] = k
                    if (k.code in look.mods && !latched.remove(k.code)) latched += k.code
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
                    if (k.code !in look.mods) latched.clear()        // it was for this key
                    else if (typed) latched -= k.code                // held while others were typed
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
        if (fingers.values.any { it.code !in look.mods } && fingers.values.any { it.code in look.mods }) typed = true
        padMask = padAt.values.fold(0) { a, v -> a or v }; press()
    }
    private fun tick() { performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP) }

    /** The code for a key of a real keyboard, or -1. */
    fun physicalCode(keyCode: Int, event: KeyEvent): Int {
        val n = when (keyCode) {
            KeyEvent.KEYCODE_ENTER, KeyEvent.KEYCODE_NUMPAD_ENTER, KeyEvent.KEYCODE_BUTTON_START -> if (look == HomeLook.ALICE32 || look == HomeLook.ALICE90) "ENTER" else "RETURN"
            KeyEvent.KEYCODE_SPACE -> "SPACE"
            KeyEvent.KEYCODE_DEL -> when (look) { HomeLook.APPLE1 -> "_"; HomeLook.ABC80 -> "←"; HomeLook.PCW8256, HomeLook.PCW9512 -> "← DEL"; else -> return 8 }
            KeyEvent.KEYCODE_FORWARD_DEL -> "DEL →"
            KeyEvent.KEYCODE_SHIFT_LEFT, KeyEvent.KEYCODE_SHIFT_RIGHT -> if (look.ascii) return -1 else "SHIFT"
            KeyEvent.KEYCODE_CTRL_LEFT, KeyEvent.KEYCODE_CTRL_RIGHT -> if (look.ascii) return -1 else if (look.drives) "ALT" else "CTRL"
            KeyEvent.KEYCODE_ESCAPE, KeyEvent.KEYCODE_BUTTON_SELECT -> when { look.drives -> "STOP"; look == HomeLook.APPLE1 -> "ESC"; look.ascii -> return 3; else -> "BREAK" }
            KeyEvent.KEYCODE_TAB -> "TAB"; KeyEvent.KEYCODE_INSERT -> "EXTRA"; KeyEvent.KEYCODE_MOVE_HOME -> "CAN"; KeyEvent.KEYCODE_MOVE_END -> "EXIT"
            KeyEvent.KEYCODE_F1, KeyEvent.KEYCODE_F2 -> "f1 f2"; KeyEvent.KEYCODE_F3, KeyEvent.KEYCODE_F4 -> "f3 f4"; KeyEvent.KEYCODE_F5, KeyEvent.KEYCODE_F6 -> "f5 f6"; KeyEvent.KEYCODE_F7, KeyEvent.KEYCODE_F8 -> "f7 f8"
            KeyEvent.KEYCODE_F12 -> "RESET"
            KeyEvent.KEYCODE_DPAD_UP -> "↑"; KeyEvent.KEYCODE_DPAD_DOWN -> "↓"; KeyEvent.KEYCODE_DPAD_LEFT -> "←"; KeyEvent.KEYCODE_DPAD_RIGHT -> "→"
            else -> null
        }
        if (n != null) return look.names.firstOrNull { it.first == n }?.second ?: -1
        if (look.ascii) {
            val ch = event.unicodeChar and 0xffff
            if (event.isCtrlPressed) return event.getUnicodeChar(0).let { if (it in 97..122) it and 31 else -1 }
            return when {
                look == HomeLook.ABC80 -> "ÄÖÅÜÉäöåüé".indexOf(ch.toChar()).let { i -> if (i >= 0) intArrayOf(91, 92, 93, 94, 64, 123, 124, 125, 126, 96)[i] else if (ch in 97..122 && !event.isShiftPressed) ch - 32 else if (ch in 32..126) ch else -1 }
                ch in 97..122 -> ch - 32
                ch in 32..95 -> ch
                else -> -1
            }
        }
        val ch = event.getUnicodeChar(0); if (ch <= 0) return -1
        return look.names.firstOrNull { it.first == ch.toChar().uppercaseChar().toString() }?.second ?: -1
    }
}
