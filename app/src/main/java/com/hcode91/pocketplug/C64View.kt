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

/** Input bits of the Commodore 64 core (see cores/c64/c64.h); the second player's are 8 higher. */
object C64Bits {
    const val UP = 1; const val DOWN = 2; const val LEFT = 4; const val RIGHT = 8
    const val FIRE = 0x10; const val FIRE2 = 0x20
    const val DIRS = 15

    /** a real gamepad: A fires, B jumps (up) */
    fun padBit(code: Int): Int = when (code) {
        KeyEvent.KEYCODE_DPAD_UP -> UP; KeyEvent.KEYCODE_DPAD_DOWN -> DOWN
        KeyEvent.KEYCODE_DPAD_LEFT -> LEFT; KeyEvent.KEYCODE_DPAD_RIGHT -> RIGHT
        KeyEvent.KEYCODE_BUTTON_A, KeyEvent.KEYCODE_BUTTON_R1 -> FIRE
        KeyEvent.KEYCODE_BUTTON_B -> UP
        KeyEvent.KEYCODE_BUTTON_L1 -> FIRE2
        else -> 0
    }
    /** the pad's other buttons are the keys games ask for */
    fun padKey(code: Int): Int = when (code) {
        KeyEvent.KEYCODE_BUTTON_X -> C64View.SPACE
        KeyEvent.KEYCODE_BUTTON_Y -> C64View.RETURN
        KeyEvent.KEYCODE_BUTTON_START -> C64View.F1
        KeyEvent.KEYCODE_BUTTON_SELECT -> C64View.RUN_STOP
        else -> -1
    }
}

/**
 * The 1982 Commodore 64 (no maker's name or logo): a TV, the round-edged beige case with its dark brown keys, the disk
 * drive in front, or the cassette deck when a tape is in it, and a black joystick with a red fire button.
 *
 * It lays itself out for the room it has. Upright: TV, computer, drive and joystick, all when the screen is tall enough,
 * else the computer or the joystick with the KEYS / STICK key. Sideways: the picture in the middle, the stick on its left,
 * fire on its right, and the keyboard under it when it's asked for.
 *
 * [c128]: the 1985 Commodore 128 instead, with its flat cream case, grey-topped extra keys and number pad. Its core's frame
 * holds both of its pictures: 40 columns at twice the size in the middle, 80 columns over all of it.
 *
 * Keys send the C64's own matrix (row * 8 + column). SHIFT, CTRL and C= stay down for the next key when tapped on their
 * own; SHIFT LOCK locks, as on the real one.
 */
@SuppressLint("ViewConstructor", "ClickableViewAccessibility")
class C64View(ctx: Context, private val c128: Boolean = false) : View(ctx), SkinPicture {

    var onKey: ((Int, Boolean) -> Unit)? = null
    /** the joystick ([C64Bits]) */
    var onInput: ((Int) -> Unit)? = null
    var onMenu: (() -> Unit)? = null
    var onGames: (() -> Unit)? = null
    /** the next disk of the game, or the menu to choose one */
    var onSwapDisk: (() -> Unit)? = null
    /** a cassette key: 0 stop, 1 play, 2 fast forward, 3 rewind, 4 record, 5 the counter's button */
    var onTape: ((Int) -> Unit)? = null
    var onPort: (() -> Unit)? = null
    var onKeysShown: ((Boolean) -> Unit)? = null

    /** the core's mediaActivity: bit 0 drive, 1 tape turning, 2 loading at full speed, 3 tape in, 4-6 its key, 8-17 the counter, 18 80 columns, 19 the C128 being a C64 */
    var indicators = 0
        set(v) { if (v != field) { val deck = field xor v and 8 != 0; field = v; if (deck) post { place(width, height) }; postInvalidate() } }
    var externalMask = 0
        set(v) { if (v != field) { field = v; postInvalidate() } }
    var mediaLabel: String? = null
        set(v) { field = v; postInvalidate() }
    /** how many disks the game has: more than one shows the key that turns or swaps them */
    var disks = 1
        set(v) { field = v; post { place(width, height); invalidate() } }
    var port = 2
        set(v) { field = v; postInvalidate() }
    var autoFire = false
        set(v) { field = v; postInvalidate() }
    /** the keyboard instead of the joystick, where only one fits */
    var keysShown = false
        set(v) { field = v; place(width, height); postInvalidate() }
    /** how much of the border is shown: 0 all, 1 some, 2 none */
    var border = 1
        set(v) { field = v; postInvalidate() }

    companion object {
        const val W = 384; const val H = 272
        const val W128 = 856; const val H128 = 576
        const val RETURN = 1; const val F1 = 4; const val SPACE = 60; const val RUN_STOP = 63; const val RESTORE = 96
        const val LSHIFT = 15; const val RSHIFT = 52; const val CTRL = 58; const val CBM = 61
        const val CRSR_DOWN = 7; const val CRSR_RIGHT = 2
        /** SHIFT LOCK holds the left SHIFT; the core never sees this code */
        const val LOCK = 100
        /** the C128's own keys */
        const val HELP = 64; const val TAB = 67; const val ESC = 72; const val LINE_FEED = 75; const val ENTER = 76; const val ALT = 80
        const val UP = 83; const val DOWN = 84; const val LEFT = 85; const val RIGHT = 86; const val NO_SCROLL = 87
        const val DISPLAY = 97; const val CAPS = 98

        /** A real keyboard: Android key -> the C64 keys it presses, by position */
        fun physicalCodes(code: Int): IntArray = when (code) {
            KeyEvent.KEYCODE_DPAD_UP -> intArrayOf(RSHIFT, CRSR_DOWN)
            KeyEvent.KEYCODE_DPAD_LEFT -> intArrayOf(RSHIFT, CRSR_RIGHT)
            KeyEvent.KEYCODE_INSERT -> intArrayOf(RSHIFT, 0)
            KeyEvent.KEYCODE_F2 -> intArrayOf(RSHIFT, F1); KeyEvent.KEYCODE_F4 -> intArrayOf(RSHIFT, 5)
            KeyEvent.KEYCODE_F6 -> intArrayOf(RSHIFT, 6); KeyEvent.KEYCODE_F8 -> intArrayOf(RSHIFT, 3)
            else -> single(code).let { if (it < 0) IntArray(0) else intArrayOf(it) }
        }

        /** The C128's extra keys, which are dead while it's a C64 */
        fun physicalCodes128(code: Int): IntArray = when (code) {
            KeyEvent.KEYCODE_ESCAPE -> ESC; KeyEvent.KEYCODE_TAB -> TAB; KeyEvent.KEYCODE_ALT_LEFT, KeyEvent.KEYCODE_ALT_RIGHT -> ALT
            KeyEvent.KEYCODE_CTRL_LEFT -> CTRL; KeyEvent.KEYCODE_PAGE_DOWN, KeyEvent.KEYCODE_BREAK -> RUN_STOP
            KeyEvent.KEYCODE_DPAD_UP -> UP; KeyEvent.KEYCODE_DPAD_DOWN -> DOWN; KeyEvent.KEYCODE_DPAD_LEFT -> LEFT; KeyEvent.KEYCODE_DPAD_RIGHT -> RIGHT
            KeyEvent.KEYCODE_F9 -> HELP; KeyEvent.KEYCODE_F10 -> DISPLAY; KeyEvent.KEYCODE_F12, KeyEvent.KEYCODE_SCROLL_LOCK -> NO_SCROLL
            KeyEvent.KEYCODE_NUMPAD_0 -> 81; KeyEvent.KEYCODE_NUMPAD_1 -> 71; KeyEvent.KEYCODE_NUMPAD_2 -> 68; KeyEvent.KEYCODE_NUMPAD_3 -> 79
            KeyEvent.KEYCODE_NUMPAD_4 -> 69; KeyEvent.KEYCODE_NUMPAD_5 -> 66; KeyEvent.KEYCODE_NUMPAD_6 -> 77; KeyEvent.KEYCODE_NUMPAD_7 -> 70
            KeyEvent.KEYCODE_NUMPAD_8 -> 65; KeyEvent.KEYCODE_NUMPAD_9 -> 78; KeyEvent.KEYCODE_NUMPAD_DOT -> 82
            KeyEvent.KEYCODE_NUMPAD_ADD -> 73; KeyEvent.KEYCODE_NUMPAD_SUBTRACT -> 74; KeyEvent.KEYCODE_NUMPAD_ENTER -> ENTER
            else -> -1
        }.let { if (it < 0) physicalCodes(code) else intArrayOf(it) }

        private fun single(code: Int): Int = when (code) {
            KeyEvent.KEYCODE_A -> 10; KeyEvent.KEYCODE_B -> 28; KeyEvent.KEYCODE_C -> 20; KeyEvent.KEYCODE_D -> 18; KeyEvent.KEYCODE_E -> 14
            KeyEvent.KEYCODE_F -> 21; KeyEvent.KEYCODE_G -> 26; KeyEvent.KEYCODE_H -> 29; KeyEvent.KEYCODE_I -> 33; KeyEvent.KEYCODE_J -> 34
            KeyEvent.KEYCODE_K -> 37; KeyEvent.KEYCODE_L -> 42; KeyEvent.KEYCODE_M -> 36; KeyEvent.KEYCODE_N -> 39; KeyEvent.KEYCODE_O -> 38
            KeyEvent.KEYCODE_P -> 41; KeyEvent.KEYCODE_Q -> 62; KeyEvent.KEYCODE_R -> 17; KeyEvent.KEYCODE_S -> 13; KeyEvent.KEYCODE_T -> 22
            KeyEvent.KEYCODE_U -> 30; KeyEvent.KEYCODE_V -> 31; KeyEvent.KEYCODE_W -> 9; KeyEvent.KEYCODE_X -> 23; KeyEvent.KEYCODE_Y -> 25; KeyEvent.KEYCODE_Z -> 12
            KeyEvent.KEYCODE_1, KeyEvent.KEYCODE_NUMPAD_1 -> 56; KeyEvent.KEYCODE_2, KeyEvent.KEYCODE_NUMPAD_2 -> 59
            KeyEvent.KEYCODE_3, KeyEvent.KEYCODE_NUMPAD_3 -> 8; KeyEvent.KEYCODE_4, KeyEvent.KEYCODE_NUMPAD_4 -> 11
            KeyEvent.KEYCODE_5, KeyEvent.KEYCODE_NUMPAD_5 -> 16; KeyEvent.KEYCODE_6, KeyEvent.KEYCODE_NUMPAD_6 -> 19
            KeyEvent.KEYCODE_7, KeyEvent.KEYCODE_NUMPAD_7 -> 24; KeyEvent.KEYCODE_8, KeyEvent.KEYCODE_NUMPAD_8 -> 27
            KeyEvent.KEYCODE_9, KeyEvent.KEYCODE_NUMPAD_9 -> 32; KeyEvent.KEYCODE_0, KeyEvent.KEYCODE_NUMPAD_0 -> 35
            KeyEvent.KEYCODE_GRAVE -> 57; KeyEvent.KEYCODE_MINUS, KeyEvent.KEYCODE_NUMPAD_ADD, KeyEvent.KEYCODE_PLUS -> 40
            KeyEvent.KEYCODE_EQUALS, KeyEvent.KEYCODE_NUMPAD_SUBTRACT -> 43
            KeyEvent.KEYCODE_LEFT_BRACKET, KeyEvent.KEYCODE_AT -> 46; KeyEvent.KEYCODE_RIGHT_BRACKET, KeyEvent.KEYCODE_STAR, KeyEvent.KEYCODE_NUMPAD_MULTIPLY -> 49
            KeyEvent.KEYCODE_SEMICOLON -> 45; KeyEvent.KEYCODE_APOSTROPHE -> 50; KeyEvent.KEYCODE_BACKSLASH -> 53
            KeyEvent.KEYCODE_COMMA -> 47; KeyEvent.KEYCODE_PERIOD, KeyEvent.KEYCODE_NUMPAD_DOT -> 44; KeyEvent.KEYCODE_SLASH, KeyEvent.KEYCODE_NUMPAD_DIVIDE -> 55
            KeyEvent.KEYCODE_FORWARD_DEL -> 54; KeyEvent.KEYCODE_MOVE_HOME -> 51; KeyEvent.KEYCODE_MOVE_END -> 48; KeyEvent.KEYCODE_PAGE_UP -> RESTORE
            KeyEvent.KEYCODE_ENTER, KeyEvent.KEYCODE_NUMPAD_ENTER -> RETURN; KeyEvent.KEYCODE_SPACE -> SPACE; KeyEvent.KEYCODE_DEL -> 0
            KeyEvent.KEYCODE_ESCAPE -> RUN_STOP; KeyEvent.KEYCODE_TAB -> CTRL; KeyEvent.KEYCODE_CTRL_LEFT, KeyEvent.KEYCODE_CTRL_RIGHT -> CBM
            KeyEvent.KEYCODE_SHIFT_LEFT -> LSHIFT; KeyEvent.KEYCODE_SHIFT_RIGHT -> RSHIFT
            KeyEvent.KEYCODE_DPAD_DOWN -> CRSR_DOWN; KeyEvent.KEYCODE_DPAD_RIGHT -> CRSR_RIGHT
            KeyEvent.KEYCODE_F1 -> F1; KeyEvent.KEYCODE_F3 -> 5; KeyEvent.KEYCODE_F5 -> 6; KeyEvent.KEYCODE_F7 -> 3
            else -> -1
        }
    }

    /** what a key of a real keyboard presses on this computer as it is now */
    fun codes(code: Int): IntArray = if (c128 && indicators and 0x80000 == 0) physicalCodes128(code) else physicalCodes(code)

    private class K(val label: String, val code: Int, val units: Float = 1f, val top: String = "", val grey: Boolean = false) {
        val rect = RectF(); var down = false
    }

    private val rows: List<List<K>> = listOf(
        listOf(K("←", 57), K("1", 56, top = "!"), K("2", 59, top = "\""), K("3", 8, top = "#"), K("4", 11, top = "$"), K("5", 16, top = "%"),
            K("6", 19, top = "&"), K("7", 24, top = "'"), K("8", 27, top = "("), K("9", 32, top = ")"), K("0", 35), K("+", 40), K("-", 43), K("£", 48),
            K("HOME", 51, top = "CLR"), K("DEL", 0, top = "INST")),
        listOf(K("CTRL", CTRL, 1.5f), K("Q", 62), K("W", 9), K("E", 14), K("R", 17), K("T", 22), K("Y", 25), K("U", 30), K("I", 33), K("O", 38), K("P", 41),
            K("@", 46), K("*", 49), K("↑", 54, top = "π"), K("RESTORE", RESTORE, 1.5f)),
        listOf(K("STOP", RUN_STOP, top = "RUN"), K("LOCK", LOCK, top = "SHIFT"), K("A", 10), K("S", 13), K("D", 18), K("F", 21), K("G", 26), K("H", 29),
            K("J", 34), K("K", 37), K("L", 42), K(":", 45, top = "["), K(";", 50, top = "]"), K("=", 53), K("RETURN", RETURN, 2f)),
        listOf(K("C=", CBM), K("SHIFT", LSHIFT, 1.5f), K("Z", 12), K("X", 23), K("C", 20), K("V", 31), K("B", 28), K("N", 39), K("M", 36),
            K(",", 47, top = "<"), K(".", 44, top = ">"), K("/", 55, top = "?"), K("SHIFT", RSHIFT, 1.5f), K("⇅", CRSR_DOWN, top = "CRSR"), K("⇄", CRSR_RIGHT, top = "CRSR")),
        listOf(K("", SPACE, 9f)),
    )
    private val fkeys = if (c128) emptyList() else listOf(K("f1", F1, top = "f2", grey = true), K("f3", 5, top = "f4", grey = true), K("f5", 6, top = "f6", grey = true), K("f7", 3, top = "f8", grey = true))
    /** the C128's row of grey keys along the top, in groups of four, the last over the number pad */
    private val topRow = if (!c128) emptyList() else listOf(K("ESC", ESC, grey = true), K("TAB", TAB, grey = true), K("ALT", ALT, grey = true), K("LOCK", CAPS, top = "CAPS", grey = true),
        K("HELP", HELP, grey = true), K("FEED", LINE_FEED, top = "LINE", grey = true), K("DISPLAY", DISPLAY, top = "40/80", grey = true), K("SCROLL", NO_SCROLL, top = "NO", grey = true),
        K("↑", UP, grey = true), K("↓", DOWN, grey = true), K("←", LEFT, grey = true), K("→", RIGHT, grey = true),
        K("F1", F1, grey = true), K("F3", 5, grey = true), K("F5", 6, grey = true), K("F7", 3, grey = true))
    private val pad = if (!c128) emptyList() else listOf(
        listOf(K("7", 70), K("8", 65), K("9", 78), K("+", 73)), listOf(K("4", 69), K("5", 66), K("6", 77), K("-", 74)),
        listOf(K("1", 71), K("2", 68), K("3", 79), K("ENTER", ENTER)), listOf(K("0", 81, 2f), K(".", 82)))
    private val all = rows.flatten() + fkeys + topRow + pad.flatten()
    private var caps = false
    private val latched = HashSet<Int>()
    private val usedWhileHeld = HashSet<K>()
    private var locked = false

    private fun c(v: Long) = v.toInt()
    private val caseTop = c(0xFFC3BAA6); private val caseBottom = c(0xFFA59B86); private val caseEdge = c(0xFF857C69)
    private val keyFace = c(0xFF4A3F37); private val keySide = c(0xFF2A231E)
    private val greyFace = c(0xFF8B8375); private val greySide = c(0xFF5F584C)
    private val cream = c(0xFFE6E1CF); private val desk = c(0xFF2B2623); private val red = c(0xFFC8281E)

    private val fw = if (c128) W128 else W
    private val fh = if (c128) H128 else H
    private val frame = Bitmap.createBitmap(fw, fh, Bitmap.Config.ARGB_8888)
    private val framePx = IntArray(fw * fh)
    private val src = Rect()
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val line = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    private val text = Paint(Paint.ANTI_ALIAS_FLAG).apply { textAlign = Paint.Align.CENTER; typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD) }
    private val pixelPaint = Paint(Paint.FILTER_BITMAP_FLAG)

    private var wide = false
    private var stickOn = true
    private var boardOn = true
    private val tv = RectF(); private val screen = RectF()
    private val board = RectF(); private val well = RectF(); private var u = 1f
    private val bar = RectF()            // the drive or the cassette deck
    private val menuKey = RectF(); private val swapKey = RectF(); private val sideKey = RectF()
    private val slot = RectF(); private val window = RectF()
    private val tapeKeys = Array(5) { RectF() }; private val counter = RectF()
    private val base = RectF()           // the joystick's black base; empty when it's in two halves beside the picture
    private var sx = 0f; private var sy = 0f; private var sr = 0f     // the stick's middle and reach
    private var fx = 0f; private var fy = 0f; private var fr = 0f     // fire
    private val small = Array(5) { RectF() }                          // SPACE, F1, RUN/STOP, port, auto-fire

    private val sticks = HashMap<Int, Int>(); private val fires = HashSet<Int>()
    private val pointers = HashMap<Int, K>()
    private val smallKeys = HashMap<Int, Int>()
    private var kx = 0f; private var ky = 0f                          // how far the ball is pushed (-1..1)
    private var sent = 0
    private var autoPhase = false
    private val deck get() = indicators and 8 != 0

    fun updateFrame(px: IntArray) {
        if (px.size < fw * fh) return
        System.arraycopy(px, 0, framePx, 0, fw * fh)
        postInvalidate()
    }

    override fun onSizeChanged(vw: Int, vh: Int, ow: Int, oh: Int) = place(vw, vh)

    // ---- where everything goes ----

    private fun place(vw: Int, vh: Int) {
        if (vw <= 0 || vh <= 0) return
        val w = vw.toFloat(); val h = vh.toFloat()
        wide = w > h * 1.3f
        releaseAll()
        if (wide) placeWide(w, h) else placeTall(w, h)
    }

    private fun placeTall(w: Float, h: Float) {
        val gap = w * 0.012f
        val tw = minOf(w * 0.98f, h * 0.47f / 0.76f)
        val sw = tw * 0.92f; val sh = sw * 0.75f
        tv.set((w - tw) / 2, h * 0.006f, (w + tw) / 2, h * 0.006f + sh + tw * 0.07f)
        screen.set(w / 2 - sw / 2, tv.top + tw * 0.035f, w / 2 + sw / 2, tv.top + tw * 0.035f + sh)
        val bh = minOf(w * 0.17f, h * 0.085f)
        bar.set(gap, tv.bottom + gap, w - gap, tv.bottom + gap + bh)
        placeBar()
        val top = bar.bottom + gap
        val room = h - top - gap
        val both = room >= w * 0.5f + w * 0.42f
        stickOn = both || !keysShown
        boardOn = both || keysShown
        if (both) {
            val kh = minOf(room * 0.52f, w * 0.62f)
            placeBoard(RectF(gap, top, w - gap, top + kh))
            placeStick(RectF(gap, board.bottom + gap, w - gap, h - gap))
        } else if (boardOn) placeBoard(RectF(gap, top, w - gap, top + minOf(room, w * 0.72f)))
        else placeStick(RectF(gap, top, w - gap, h - gap))
    }

    private fun placeWide(w: Float, h: Float) {
        stickOn = true
        boardOn = keysShown
        val top = h * 0.015f
        val barH = h * 0.13f
        val ph = if (boardOn) h * 0.5f else h
        val sideMin = w * 0.19f
        var sh = ph - top * 2 - (if (boardOn) 0f else barH + top)
        var sw = sh / 0.75f
        if (sw > w - sideMin * 2) { sw = w - sideMin * 2; sh = sw * 0.75f }
        screen.set((w - sw) / 2, top, (w + sw) / 2, top + sh)
        tv.set(screen); tv.inset(-h * 0.012f, -h * 0.012f)
        if (boardOn) {
            // the drive's strip goes above the keys
            bar.set(w * 0.1f, ph, w * 0.9f, ph + h * 0.1f)
            placeBar()
            placeBoard(RectF(w * 0.1f, bar.bottom + top, w * 0.9f, h - top))
        } else {
            val bw = minOf(maxOf(sw, h * 1.15f), w - sideMin * 2)
            bar.set((w - bw) / 2, screen.bottom + h * 0.02f, (w + bw) / 2, h - top)
            placeBar()
        }
        // the stick on the left of the picture, fire on its right
        base.setEmpty()
        val side = minOf(screen.left, w - screen.right) - h * 0.03f
        val area = if (boardOn) ph else h
        sr = minOf(side * 0.47f, area * 0.34f)
        sx = maxOf(sr * 1.05f, side / 2); sy = area * (if (boardOn) 0.56f else 0.58f)
        fr = minOf(side * 0.3f, area * 0.24f)
        fx = w - side / 2; fy = sy
        val kw = side * 0.46f; val kh = minOf(area * 0.13f, kw * 0.55f)
        fun at(i: Int, x: Float, y: Float) = small[i].set(x - kw / 2, y - kh / 2, x + kw / 2, y + kh / 2)
        at(0, side * 0.25f + w * 0.004f, top + kh / 2); at(1, side * 0.76f + w * 0.004f, top + kh / 2)
        at(2, w - side * 0.76f - w * 0.004f, top + kh / 2); at(3, w - side * 0.25f - w * 0.004f, top + kh / 2)
        at(4, w - side * 0.25f - w * 0.004f, minOf(fy + fr + kh * 1.1f, area - kh * 0.6f))
    }

    private fun placeBar() {
        val w = bar.width(); val h = bar.height(); val a = bar.top + h * 0.14f; val b = bar.bottom - h * 0.14f
        menuKey.set(bar.left + w * 0.012f, a, bar.left + w * 0.145f, b)
        swapKey.set(bar.right - w * 0.145f, a, bar.right - w * 0.012f, b)
        var right = swapKey.left - w * 0.012f
        if (!deck && disks > 1) { sideKey.set(right - w * 0.133f, a, right, b); right = sideKey.left - w * 0.012f } else sideKey.setEmpty()
        val left = menuKey.right + w * 0.015f
        slot.set(left, bar.top + h * 0.1f, right, bar.bottom - h * 0.1f)
        window.setEmpty(); counter.setEmpty()
        tapeKeys.forEach { it.setEmpty() }
        if (deck) {
            // the cassette behind its window, the counter, and the row of keys
            val sw = slot.width()
            window.set(slot.left + sw * 0.01f, slot.top + h * 0.05f, slot.left + sw * 0.3f, slot.bottom - h * 0.05f)
            counter.set(window.right + sw * 0.02f, slot.top + h * 0.2f, window.right + sw * 0.115f, slot.bottom - h * 0.2f)
            val kl = counter.right + sw * 0.02f; val kw = (slot.right - kl) / 5
            for (i in 0..4) tapeKeys[i].set(kl + kw * i + kw * 0.04f, slot.top + h * 0.02f, kl + kw * (i + 1) - kw * 0.04f, slot.bottom - h * 0.02f)
        }
    }

    private fun placeBoard(r: RectF) {
        board.set(r)
        val w = r.width(); val h = r.height()
        // on the right the C64 has a column of four grey function keys, the C128 its number pad
        u = w * 0.965f / (16f + 0.45f + (if (c128) 4f else 1.55f))
        val head = h * (if (c128) 0.17f else 0.13f)
        val kh = (h - head - h * 0.05f) / (if (c128) 6.25f else 5f)
        val x0 = r.left + w * 0.0175f
        var y = r.top + head
        val padX = x0 + u * 16.45f
        if (c128) {
            for ((i, k) in topRow.withIndex()) {
                val x = if (i < 12) x0 + u * (6f * (i / 4) + i % 4) else padX + u * (i - 12)
                k.rect.set(x + u * 0.03f, y + kh * 0.03f, x + u * 0.97f, y + kh * 0.97f)
            }
            y += kh * 1.25f
            for ((ri, row) in pad.withIndex()) {
                var x = padX
                for (k in row) {
                    // ENTER is two rows high
                    k.rect.set(x + u * 0.03f, y + kh * (ri + 0.03f), x + k.units * u - u * 0.03f, y + kh * (ri + (if (k.code == ENTER) 1.97f else 0.97f)))
                    x += k.units * u
                }
            }
        }
        well.set(x0 - u * 0.12f, y - kh * 0.06f, x0 + u * 16.12f, y + kh * 4.04f)
        for ((ri, row) in rows.withIndex()) {
            var x = if (ri == 4) x0 + u * 3f else x0
            for (k in row) {
                k.rect.set(x + u * 0.03f, y + kh * 0.03f, x + k.units * u - u * 0.03f, y + kh * 0.97f)
                x += k.units * u
            }
            y += kh
        }
        for ((i, k) in fkeys.withIndex()) k.rect.set(padX, r.top + head + kh * i + kh * 0.03f, padX + u * 1.5f, r.top + head + kh * (i + 1) - kh * 0.03f)
    }

    private fun placeStick(r: RectF) {
        val h = minOf(r.height(), r.width() * 0.62f)
        base.set(r.left, r.centerY() - h / 2, r.right, r.centerY() + h / 2)
        val w = base.width()
        val kh = minOf(h * 0.15f, w * 0.085f)
        // the five small buttons in a row along the front edge
        val kw = w * 0.166f; val g = (w * 0.94f - kw * 5) / 4
        for (i in 0..4) small[i].set(base.left + w * 0.03f + (kw + g) * i, base.bottom - h * 0.05f - kh, base.left + w * 0.03f + (kw + g) * i + kw, base.bottom - h * 0.05f)
        val free = small[0].top - base.top
        sr = minOf(free * 0.45f, w * 0.26f)
        sx = base.left + maxOf(sr * 1.12f, w * 0.27f); sy = base.top + free * 0.52f
        fr = minOf(free * 0.31f, w * 0.15f)
        fx = base.right - maxOf(fr * 1.25f, w * 0.22f); fy = sy
    }

    // ---- drawing ----

    override fun onDraw(canvas: Canvas) {
        backdrop(canvas, desk)
        val m = minOf(width, height).toFloat()
        drawTv(canvas, m)
        if (deck) drawDeck(canvas, m) else drawDrive(canvas, m)
        plate(canvas, menuKey, "MENU")
        if (wide || stickOn != boardOn) plate(canvas, swapKey, if (boardOn) "HIDE" else "KEYS") else plate(canvas, swapKey, "GAMES")
        if (!sideKey.isEmpty) plate(canvas, sideKey, "SWAP")
        if (boardOn) drawBoard(canvas, m)
        if (stickOn) drawStick(canvas, m)
    }

    private fun shade(r: RectF, a: Int, b: Int) { paint.color = Color.BLACK; paint.shader = LinearGradient(0f, r.top, 0f, r.bottom, a, b, Shader.TileMode.CLAMP) }

    private fun drawTv(canvas: Canvas, m: Float) {
        if (!wide) {
            shade(tv, c(0xFFB9AF9B), c(0xFF8F8571))
            canvas.drawRoundRect(tv, m * 0.022f, m * 0.022f, paint)
            paint.shader = null
        }
        paint.color = c(0xFF141210)
        canvas.drawRoundRect(RectF(screen).apply { inset(-m * 0.014f, -m * 0.014f) }, m * 0.02f, m * 0.02f, paint)
        frame.setPixels(framePx, 0, fw, 0, 0, fw, fh)
        if (c128 && indicators and 0x40000 != 0) {
            when (border) { 0 -> src.set(0, 0, fw, fh); 1 -> src.set(56, 28, 808, 548); else -> src.set(108, 68, 756, 496) }
            canvas.drawBitmap(frame, src, screen, pixelPaint)
            return
        }
        when (border) { 0 -> src.set(0, 0, W, H); 1 -> src.set(16, 12, 368, 259); else -> src.set(32, 35, 352, 235) }
        if (c128) src.set(44 + src.left * 2, 16 + src.top * 2, 44 + src.right * 2, 16 + src.bottom * 2)
        // without its border the picture is wider than the tube
        val to = if (border < 2) screen else RectF(screen).apply { inset(0f, (height() - width() / 1.5f) / 2) }
        if (border == 2) { paint.color = Color.BLACK; canvas.drawRect(screen, paint) }
        canvas.drawBitmap(frame, src, to, pixelPaint)
    }

    private fun drawDrive(canvas: Canvas, m: Float) {
        if (bar.isEmpty) return
        shade(bar, caseTop, caseBottom)
        canvas.drawRoundRect(bar, m * 0.014f, m * 0.014f, paint)
        paint.shader = null
        // the drive's black front with its slot, latch and two lights
        paint.color = c(0xFF26221E)
        canvas.drawRoundRect(slot, m * 0.008f, m * 0.008f, paint)
        val h = slot.height(); val w = slot.width()
        val y = slot.top + h * 0.72f
        paint.color = c(0xFF080706); canvas.drawRoundRect(RectF(slot.left + w * 0.13f, y - h * 0.08f, slot.right - w * 0.04f, y + h * 0.08f), h * 0.05f, h * 0.05f, paint)
        paint.color = c(0xFF3A342E); canvas.drawRoundRect(RectF(slot.left + w * 0.47f, y - h * 0.17f, slot.left + w * 0.68f, y + h * 0.17f), h * 0.05f, h * 0.05f, paint)
        paint.color = c(0xFF49D05A); canvas.drawCircle(slot.left + w * 0.045f, y, h * 0.06f, paint)
        paint.color = if (indicators and 1 != 0) c(0xFFFF4A33) else c(0xFF5A1C15); canvas.drawCircle(slot.left + w * 0.09f, y, h * 0.06f, paint)
        label(canvas, RectF(slot.left + w * 0.03f, slot.top + h * 0.08f, slot.right - w * 0.03f, slot.top + h * 0.47f), mediaLabel ?: "Tap for disks, tapes and cartridges", mediaLabel != null)
    }

    private fun label(canvas: Canvas, r: RectF, s0: String, paper: Boolean) {
        if (paper) { paint.color = c(0xFFEDE8DA); canvas.drawRoundRect(r, r.height() * 0.12f, r.height() * 0.12f, paint) }
        text.color = if (paper) c(0xFF2A2622) else c(0xFFBDB4A2)
        text.textSize = r.height() * 0.72f
        val fast = indicators and 4 != 0
        var s = if (fast) "$s0  ▶▶" else s0
        if (text.measureText(s) > r.width() * 0.96f) text.textSize = maxOf(r.height() * 0.5f, text.textSize * r.width() * 0.96f / text.measureText(s))
        while (s.length > 4 && text.measureText(s) > r.width() * 0.96f) s = s.dropLast(2) + "…"
        canvas.drawText(s, r.centerX(), r.centerY() + text.textSize * 0.35f, text)
    }

    /** the cream cassette deck: the tape behind its silver door, the counter, and its black keys */
    private fun drawDeck(canvas: Canvas, m: Float) {
        shade(bar, cream, c(0xFFC9C3AE))
        canvas.drawRoundRect(bar, m * 0.02f, m * 0.02f, paint)
        paint.shader = null
        shade(slot, c(0xFFA9A9A8), c(0xFF77777A))
        canvas.drawRoundRect(slot, m * 0.006f, m * 0.006f, paint)
        paint.shader = null
        paint.color = c(0xFF1C1B1D); canvas.drawRoundRect(window, m * 0.008f, m * 0.008f, paint)
        // the cassette: label, and two reels that turn
        val wh = window.height(); val lab = RectF(window.left + window.width() * 0.06f, window.top + wh * 0.07f, window.right - window.width() * 0.06f, window.top + wh * 0.4f)
        label(canvas, lab, mediaLabel ?: "TAPE", true)
        val spin = if (indicators and 2 != 0) (System.currentTimeMillis() % 100000) / 260f * (if (indicators shr 4 and 7 == 3) -1f else 1f) else 0.4f
        val n = indicators shr 8 and 0x3ff
        for (i in 0..1) {
            val cx = window.left + window.width() * (if (i == 0) 0.3f else 0.7f); val cy = window.top + wh * 0.7f
            // the tape winds from the left reel to the right one
            val full = if (i == 0) 1f - n / 1000f else n / 1000f
            paint.color = c(0xFF4A2F22); canvas.drawCircle(cx, cy, wh * (0.17f + 0.1f * full), paint)
            paint.color = c(0xFFE8E4DA); canvas.drawCircle(cx, cy, wh * 0.13f, paint)
            line.color = c(0xFF2A2826); line.strokeWidth = wh * 0.035f
            for (t in 0..2) { val a = spin + t * 2.094f; canvas.drawLine(cx, cy, cx + kotlin.math.cos(a) * wh * 0.11f, cy + kotlin.math.sin(a) * wh * 0.11f, line) }
        }
        paint.color = c(0xFF101010); canvas.drawRoundRect(counter, m * 0.004f, m * 0.004f, paint)
        text.color = c(0xFFF4F1E8); text.textSize = minOf(counter.height() * 0.62f, counter.width() * 0.5f)
        canvas.drawText("%03d".format(n), counter.centerX(), counter.centerY() + text.textSize * 0.36f, text)
        val now = indicators shr 4 and 7
        for (i in 0..4) {
            val r = RectF(tapeKeys[i]); val on = TAPE_CODE[i] != 0 && now == TAPE_CODE[i]
            paint.color = c(0xFF111112); canvas.drawRoundRect(r, m * 0.005f, m * 0.005f, paint)
            if (on) r.top += r.height() * 0.1f else r.bottom -= r.height() * 0.1f
            shade(r, c(0xFF4B4B4F), c(0xFF29292C))
            canvas.drawRoundRect(r, m * 0.005f, m * 0.005f, paint)
            paint.shader = null
            text.color = if (on) c(0xFFFFC96B) else c(0xFFEDEBE4)
            text.textSize = r.height() * 0.38f
            val sw = text.measureText(TAPE_SIGN[i]); if (sw > r.width() * 0.62f) text.textSize *= r.width() * 0.62f / sw
            canvas.drawText(TAPE_SIGN[i], r.centerX(), r.top + r.height() * 0.46f, text)
            text.textSize = minOf(r.height() * 0.24f, r.width() * 0.235f)
            canvas.drawText(TAPE_NAME[i], r.centerX(), r.bottom - r.height() * 0.14f, text)
        }
    }
    private val TAPE_CODE = intArrayOf(4, 1, 3, 2, 0)
    private val TAPE_NAME = arrayOf("RECORD", "PLAY", "REWIND", "F.FWD", "STOP")
    private val TAPE_SIGN = arrayOf("●", "▶", "◀◀", "▶▶", "■")

    private fun plate(canvas: Canvas, r: RectF, s: String) {
        if (r.isEmpty) return
        paint.color = c(0xFF5E5548); canvas.drawRoundRect(RectF(r).apply { offset(0f, r.height() * 0.06f) }, r.height() * 0.16f, r.height() * 0.16f, paint)
        paint.color = greyFace; canvas.drawRoundRect(r, r.height() * 0.16f, r.height() * 0.16f, paint)
        text.color = c(0xFFF6F2E8)
        text.textSize = minOf(r.height() * 0.4f, r.width() * 0.27f)
        val tw = text.measureText(s); if (tw > r.width() * 0.8f) text.textSize *= r.width() * 0.8f / tw
        canvas.drawText(s, r.centerX(), r.centerY() + text.textSize * 0.36f, text)
    }

    private fun drawBoard(canvas: Canvas, m: Float) {
        if (c128) { drawBoard128(canvas); return }
        val rad = minOf(board.height() * 0.09f, board.width() * 0.03f)
        paint.color = c(0x66000000); canvas.drawRoundRect(RectF(board).apply { offset(0f, board.height() * 0.012f) }, rad, rad, paint)
        shade(board, caseTop, caseBottom)
        canvas.drawRoundRect(board, rad, rad, paint)
        paint.shader = null
        // the ribs along the back edge, the rainbow badge and the power light
        line.color = c(0x40000000); line.strokeWidth = maxOf(1f, board.height() * 0.004f)
        for (i in 1..4) { val y = board.top + board.height() * 0.02f * i; canvas.drawLine(board.left + rad, y, board.right - rad, y, line) }
        val bh = board.height() * 0.05f
        val badge = RectF(well.left + u * 0.2f, board.top + board.height() * 0.04f, well.left + u * 4.6f, board.top + board.height() * 0.04f + bh)
        paint.color = c(0xFF3A3530); canvas.drawRoundRect(badge, bh / 2, bh / 2, paint)
        val stripes = longArrayOf(0xFFD8322B, 0xFFE98A2A, 0xFFEFD23C, 0xFF4FAE4B, 0xFF3C78C8)
        val sh = bh * 0.72f / 5
        for ((i, s) in stripes.withIndex()) { paint.color = c(s); canvas.drawRect(badge.left + bh * 0.5f, badge.top + bh * 0.14f + sh * i, badge.right - bh * 0.5f, badge.top + bh * 0.14f + sh * (i + 1), paint) }
        val pw = RectF(fkeys[0].rect.centerX() - u * 0.95f, badge.top, fkeys[0].rect.centerX() + u * 0.95f, badge.bottom)
        paint.color = c(0xFF3A3530); canvas.drawRoundRect(pw, bh / 2, bh / 2, paint)
        text.color = cream; text.textSize = bh * 0.55f; canvas.drawText("POWER", pw.centerX() - u * 0.22f, pw.centerY() + text.textSize * 0.36f, text)
        paint.color = c(0xFFFF3B2A); canvas.drawCircle(pw.right - bh * 0.6f, pw.centerY(), bh * 0.24f, paint)
        // the dark pits the keys stand in
        paint.color = c(0xFF1B1613)
        canvas.drawRoundRect(well, u * 0.14f, u * 0.14f, paint)
        val sp = rows[4][0].rect
        canvas.drawRoundRect(RectF(sp.left - u * 0.12f, well.bottom - u * 0.2f, sp.right + u * 0.12f, sp.bottom + u * 0.1f), u * 0.14f, u * 0.14f, paint)
        canvas.drawRoundRect(RectF(fkeys[0].rect.left - u * 0.1f, well.top, fkeys[0].rect.right + u * 0.1f, well.bottom), u * 0.14f, u * 0.14f, paint)
        for (k in all) drawKey(canvas, k)
    }

    /** the C128: a wide flat case, long dark vents along the back, and the keys in shallow pits */
    private fun drawBoard128(canvas: Canvas) {
        val h = board.height(); val rad = minOf(h * 0.035f, board.width() * 0.012f)
        paint.color = c(0x66000000); canvas.drawRoundRect(RectF(board).apply { offset(0f, h * 0.014f) }, rad, rad, paint)
        shade(board, c(0xFFDDD8CB), c(0xFFC4BEAF))
        canvas.drawRoundRect(board, rad, rad, paint)
        paint.shader = null
        line.color = c(0xFF4A4338); line.strokeWidth = maxOf(1f, h * 0.0055f)
        for (i in 0..5) { val y = board.top + h * (0.018f + 0.0145f * i); canvas.drawLine(board.left + u * 0.4f, y, board.right - u * 0.4f, y, line) }
        // the power light on the left, a silver plate on the right
        val y = board.top + h * 0.13f
        paint.color = c(0xFFE8463A); canvas.drawRoundRect(RectF(topRow[0].rect.left, y - h * 0.008f, topRow[0].rect.left + u * 0.55f, y + h * 0.008f), h * 0.006f, h * 0.006f, paint)
        text.color = c(0xFF4A4338); text.textSize = minOf(h * 0.036f, u * 0.42f); text.textAlign = Paint.Align.LEFT
        canvas.drawText("POWER", topRow[0].rect.left + u * 0.7f, y + text.textSize * 0.36f, text)
        text.textAlign = Paint.Align.CENTER
        val plate = RectF(board.right - u * 5.1f, y - h * 0.024f, board.right - u * 0.45f, y + h * 0.024f)
        shade(plate, c(0xFFC9CACC), c(0xFF97999D)); canvas.drawRect(plate, paint); paint.shader = null
        text.color = Color.WHITE; text.textSize = minOf(plate.height() * 0.6f, u * 0.4f)
        canvas.drawText("PERSONAL COMPUTER", plate.centerX(), plate.centerY() + text.textSize * 0.36f, text)
        // the pits
        paint.color = c(0xFF6B6558)
        val e = u * 0.07f
        fun pit(a: RectF, b: RectF) = canvas.drawRoundRect(RectF(a.left - e, a.top - e, b.right + e, b.bottom + e), e * 1.5f, e * 1.5f, paint)
        for (i in 0..3) pit(topRow[i * 4].rect, topRow[i * 4 + 3].rect)
        pit(rows[0][0].rect, rows[3].last().rect)
        pit(rows[4][0].rect, rows[4][0].rect)
        pit(pad[0][0].rect, pad[2][3].rect)
        for (k in all) drawKey(canvas, k)
    }

    private fun drawKey(canvas: Canvas, k: K) {
        val held = k.down || k.code in latched || k.code == LOCK && locked || k.code == CAPS && caps || k.code == DISPLAY && indicators and 0x40000 != 0
        val r = k.rect
        // on the C128 the letters are cream all over, the others have grey sides
        val plain = k.label.length == 1 && k.units == 1f && k.top != "CRSR" || k.label.isEmpty() || k.label == "0"
        paint.color = if (c128) (if (k.grey) c(0xFF5B5852) else if (plain) c(0xFFA39D8E) else c(0xFF7E7A71)) else if (k.grey) greySide else keySide
        canvas.drawRoundRect(r, u * 0.1f, u * 0.1f, paint)
        // the cap: narrower at the top, with a lit upper edge
        val d = r.height() * 0.1f
        val f = RectF(r.left + u * 0.07f, r.top + r.height() * 0.03f + (if (held) d else 0f), r.right - u * 0.07f, r.bottom - r.height() * 0.07f - (if (held) 0f else d))
        if (c128) shade(f, if (k.grey) c(0xFFA5A198) else c(0xFFF3EFE4), if (k.grey) c(0xFF8A867E) else c(0xFFDFDACC))
        else shade(f, if (k.grey) c(0xFFA39A8A) else c(0xFF5C5047), if (k.grey) greyFace else keyFace)
        canvas.drawRoundRect(f, u * 0.12f, u * 0.12f, paint)
        paint.shader = null
        if (k.label.isEmpty()) return
        text.color = if (c128) (if (held) c(0xFFB4261A) else c(0xFF24211C)) else if (held) c(0xFFFFD98A) else c(0xFFF3EFE6)
        val fs = minOf(u, f.height() * 0.95f)
        if (k.code == ENTER) {
            // written down the tall key
            text.textSize = minOf(f.width() * 0.42f, f.height() * 0.17f)
            for ((i, ch) in k.label.withIndex()) canvas.drawText(ch.toString(), f.centerX(), f.top + f.height() * (0.14f + 0.18f * i) + text.textSize * 0.36f, text)
            return
        }
        fun put(s: String, size: Float, y: Float) {
            text.textSize = fs * size
            val tw = text.measureText(s)
            if (tw > f.width() * 0.94f) text.textSize *= f.width() * 0.94f / tw
            canvas.drawText(s, f.centerX(), y + text.textSize * 0.36f, text)
        }
        if (k.top.isEmpty()) put(k.label, if (k.label.length == 1) 0.56f else 0.36f, f.centerY())
        else {
            val long = k.label.length > 1 || k.top.length > 1
            if (k.grey && !c128) { put(k.label, 0.5f, f.top + f.height() * 0.34f); text.alpha = 170; put(k.top, 0.36f, f.top + f.height() * 0.75f); text.alpha = 255 }
            else { put(k.top, if (long) 0.32f else 0.42f, f.top + f.height() * 0.27f); put(k.label, if (long && k.label.length > 1) 0.32f else 0.5f, f.top + f.height() * 0.69f) }
        }
    }

    private fun lit(bit: Int) = (sent or externalMask) and bit != 0

    private fun drawStick(canvas: Canvas, m: Float) {
        if (!base.isEmpty) {
            val rad = base.height() * 0.09f
            paint.color = c(0x66000000); canvas.drawRoundRect(RectF(base).apply { offset(0f, base.height() * 0.02f) }, rad, rad, paint)
            shade(base, c(0xFF2E2D2E), c(0xFF161617))
            canvas.drawRoundRect(base, rad, rad, paint)
            paint.shader = null
        }
        // where the ball leans: under the finger, or where a real pad pushes it
        val pad = externalMask
        var lx = kx; var ly = ky
        if (sticks.isEmpty()) {
            lx = (if (pad and C64Bits.RIGHT != 0) 1f else 0f) - (if (pad and C64Bits.LEFT != 0) 1f else 0f)
            ly = (if (pad and C64Bits.DOWN != 0) 1f else 0f) - (if (pad and C64Bits.UP != 0) 1f else 0f)
        }
        // the round plate, the red collar, the shaft and the ball
        paint.color = c(0xFF0D0D0E); canvas.drawCircle(sx, sy, sr, paint)
        paint.color = c(0xFF232325); canvas.drawCircle(sx, sy, sr * 0.93f, paint)
        paint.color = red
        for (a in 0..3) canvas.save().also {
            canvas.rotate(90f * a, sx, sy)
            canvas.drawPath(Path().apply { moveTo(sx, sy - sr * 0.88f); lineTo(sx - sr * 0.085f, sy - sr * 0.74f); lineTo(sx + sr * 0.085f, sy - sr * 0.74f); close() }, paint)
            canvas.restore()
        }
        paint.color = c(0xFF7E1610); canvas.drawCircle(sx, sy, sr * 0.36f, paint)
        paint.color = red; canvas.drawCircle(sx, sy - sr * 0.015f, sr * 0.33f, paint)
        val bx = sx + lx * sr * 0.42f; val by = sy + ly * sr * 0.42f
        line.color = c(0xFF0B0B0C); line.strokeWidth = sr * 0.2f; line.strokeCap = Paint.Cap.ROUND
        canvas.drawLine(sx, sy, bx, by, line)
        line.strokeCap = Paint.Cap.BUTT
        paint.color = Color.BLACK
        paint.shader = RadialGradient(bx - sr * 0.12f, by - sr * 0.16f, sr * 0.5f, c(0xFF5C5C60), c(0xFF111112), Shader.TileMode.CLAMP)
        canvas.drawCircle(bx, by, sr * 0.34f, paint)
        paint.shader = null
        // fire
        val on = lit(C64Bits.FIRE) || fires.isNotEmpty()
        paint.color = c(0xFF070708); canvas.drawCircle(fx, fy, fr * 1.12f, paint)
        paint.color = c(0xFF861711); canvas.drawCircle(fx, fy + fr * 0.05f, fr, paint)
        paint.color = Color.BLACK
        paint.shader = RadialGradient(fx - fr * 0.25f, fy - fr * 0.35f, fr * 1.4f, if (on) c(0xFFFF7A6B) else c(0xFFE8463A), if (on) c(0xFFD8372B) else c(0xFFB3221A), Shader.TileMode.CLAMP)
        canvas.drawCircle(fx, fy + (if (on) fr * 0.05f else -fr * 0.02f), fr * 0.93f, paint)
        paint.shader = null
        val names = arrayOf("SPACE", "F1", "RUN/STOP", "PORT $port", "AUTO")
        for (i in 0..4) {
            val r = small[i]; val h = r.height()
            val down = smallKeys.containsValue(i) || i == 4 && autoFire
            // a round red button with its name beside it
            paint.color = c(0xFF0A0A0B); canvas.drawRoundRect(r, h * 0.5f, h * 0.5f, paint)
            paint.color = if (down) c(0xFFFF6A5B) else red; canvas.drawRoundRect(RectF(r).apply { inset(h * 0.09f, h * 0.09f) }, h * 0.42f, h * 0.42f, paint)
            text.color = Color.WHITE
            text.textSize = minOf(h * 0.42f, r.width() * 0.2f)
            val tw = text.measureText(names[i]); if (tw > r.width() * 0.78f) text.textSize *= r.width() * 0.78f / tw
            canvas.drawText(names[i], r.centerX(), r.centerY() + text.textSize * 0.36f, text)
        }
    }

    // ---- touch ----

    private val autoTick = object : Runnable {
        override fun run() {
            if (!autoFire || fires.isEmpty()) { autoPhase = false; return }
            autoPhase = !autoPhase
            send()
            postDelayed(this, 60)   // three frames down, three up
        }
    }

    private fun send() {
        var b = sticks.values.fold(0) { a, v -> a or v }
        if (fires.isNotEmpty() && !autoPhase) b = b or C64Bits.FIRE
        if (b == sent) return
        sent = b
        onInput?.invoke(b)
        invalidate()
    }

    /** the stick has eight ways; a wobble in the middle is nothing */
    private fun lean(x: Float, y: Float): Int {
        val dx = (x - sx) / sr; val dy = (y - sy) / sr
        val d = hypot(dx, dy)
        kx = dx / maxOf(1f, d); ky = dy / maxOf(1f, d)
        if (d < 0.22f) return 0
        val a = Math.toDegrees(atan2(dy.toDouble(), dx.toDouble()))
        var b = 0
        if (abs(a) < 67.5) b = b or C64Bits.RIGHT
        if (abs(a) > 112.5) b = b or C64Bits.LEFT
        if (a > 22.5 && a < 157.5) b = b or C64Bits.DOWN
        if (a < -22.5 && a > -157.5) b = b or C64Bits.UP
        return b
    }

    private fun isLatch(code: Int) = code == LSHIFT || code == RSHIFT || code == CTRL || code == CBM || c128 && code == ALT

    private fun press(k: K) {
        k.down = true
        if (k.code == LOCK) { locked = !locked; onKey?.invoke(LSHIFT, locked); return }
        if (k.code == CAPS) { caps = !caps; onKey?.invoke(CAPS, caps); return }
        if (isLatch(k.code)) {
            if (k.code in latched) { latched -= k.code; up(k.code) } else { latched += k.code; onKey?.invoke(k.code, true) }
            usedWhileHeld.clear()
        } else {
            onKey?.invoke(k.code, true)
            for (p in pointers.values) if (isLatch(p.code)) usedWhileHeld += p
        }
    }

    /** a left SHIFT let go while SHIFT LOCK is down stays down */
    private fun up(code: Int) { if (!(code == LSHIFT && locked)) onKey?.invoke(code, false) }

    private fun release(k: K) {
        k.down = false
        if (k.code == LOCK || k.code == CAPS) return
        if (isLatch(k.code)) {
            if (k in usedWhileHeld) { usedWhileHeld -= k; latched -= k.code; up(k.code) }
            return
        }
        onKey?.invoke(k.code, false)
        if (latched.isNotEmpty() && pointers.values.none { isLatch(it.code) }) { for (code in latched) up(code); latched.clear() }
    }

    private fun smallDown(id: Int, i: Int) {
        smallKeys[id] = i
        when (i) { 0 -> onKey?.invoke(SPACE, true); 1 -> onKey?.invoke(F1, true); 2 -> onKey?.invoke(RUN_STOP, true); 3 -> onPort?.invoke(); 4 -> autoFire = !autoFire }
        invalidate()
    }
    private fun smallUp(i: Int) { when (i) { 0 -> onKey?.invoke(SPACE, false); 1 -> onKey?.invoke(F1, false); 2 -> onKey?.invoke(RUN_STOP, false) } }

    private fun releaseAll() {
        for (k in pointers.values) release(k)
        for (i in smallKeys.values) smallUp(i)
        pointers.clear(); smallKeys.clear(); sticks.clear(); fires.clear(); kx = 0f; ky = 0f; autoPhase = false
        send()
    }

    private fun near(r: RectF, x: Float, y: Float) = r.around(x, y, r.height() * 0.12f)
    private fun onStick(x: Float, y: Float) = stickOn && hypot(x - sx, y - sy) < sr * 1.15f
    private fun onFire(x: Float, y: Float) = stickOn && hypot(x - fx, y - fy) < fr * 1.45f

    // ---- the screen at another size (SkinFrame) ----
    override fun pictureArea(): RectF = screen
    override fun controlAt(x: Float, y: Float): Boolean = near(bar, x, y) || onStick(x, y) || onFire(x, y) || (stickOn && small.any { near(it, x, y) }) ||
        (boardOn && all.any { it.rect.around(x, y, it.rect.height() * 0.06f) })

    override fun onTouchEvent(e: MotionEvent): Boolean {
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN, MotionEvent.ACTION_POINTER_DOWN -> {
                val i = e.actionIndex; val id = e.getPointerId(i); val x = e.getX(i); val y = e.getY(i)
                if (near(menuKey, x, y)) { onMenu?.invoke(); return true }
                if (near(swapKey, x, y)) {
                    if (wide || stickOn != boardOn) { keysShown = !keysShown; onKeysShown?.invoke(keysShown) } else onGames?.invoke()
                    return true
                }
                if (near(sideKey, x, y)) { tick(); onSwapDisk?.invoke(); return true }
                if (deck) {
                    for (t in 0..4) if (near(tapeKeys[t], x, y)) { tick(); onTape?.invoke(TAPE_CODE[t]); return true }
                    if (near(counter, x, y)) { tick(); onTape?.invoke(5); return true }
                }
                if (near(slot, x, y)) { onGames?.invoke(); return true }
                if (boardOn) all.firstOrNull { it.rect.contains(x, y) }?.let { k -> tick(); pointers[id] = k; press(k); invalidate(); return true }
                if (stickOn) small.indexOfFirst { near(it, x, y) }.let { s -> if (s >= 0) { tick(); smallDown(id, s); return true } }
                if (onFire(x, y)) { tick(); fires += id; send(); if (autoFire) { removeCallbacks(autoTick); postDelayed(autoTick, 60) } }
                else if (onStick(x, y)) { sticks[id] = lean(x, y); send(); invalidate() }
            }
            MotionEvent.ACTION_MOVE -> for (i in 0 until e.pointerCount) {
                val id = e.getPointerId(i)
                sticks[id]?.let { old -> val b = lean(e.getX(i), e.getY(i)); if (b != old) { sticks[id] = b; send() }; invalidate() }
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_POINTER_UP -> {
                val id = e.getPointerId(e.actionIndex)
                pointers.remove(id)?.let { release(it); invalidate() }
                smallKeys.remove(id)?.let { smallUp(it); invalidate() }
                if (sticks.remove(id) != null) { kx = 0f; ky = 0f; send(); invalidate() }
                if (fires.remove(id)) { autoPhase = false; send(); invalidate() }
            }
            MotionEvent.ACTION_CANCEL -> { releaseAll(); invalidate() }
        }
        return true
    }

    private fun tick() { performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP) }
}
