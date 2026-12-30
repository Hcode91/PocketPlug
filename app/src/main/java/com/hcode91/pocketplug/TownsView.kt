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

/** Input bits of the FM TOWNS core (see cores/fmtowns/fmtowns.h). */
object TownsBits {
    const val UP = 1; const val DOWN = 2; const val LEFT = 4; const val RIGHT = 8
    const val A = 0x10; const val B = 0x20; const val RUN = 0x40; const val SELECT = 0x80
    const val C = 0x100; const val X = 0x200; const val Y = 0x400; const val Z = 0x800
    const val MOUSE_L = 0x10000; const val MOUSE_R = 0x40000

    /** a real gamepad's buttons */
    fun padBit(code: Int, six: Boolean): Int = when (code) {
        KeyEvent.KEYCODE_DPAD_UP -> UP; KeyEvent.KEYCODE_DPAD_DOWN -> DOWN
        KeyEvent.KEYCODE_DPAD_LEFT -> LEFT; KeyEvent.KEYCODE_DPAD_RIGHT -> RIGHT
        KeyEvent.KEYCODE_BUTTON_A -> A
        KeyEvent.KEYCODE_BUTTON_B -> B
        KeyEvent.KEYCODE_BUTTON_X -> if (six) X else B
        KeyEvent.KEYCODE_BUTTON_Y -> if (six) Y else A
        KeyEvent.KEYCODE_BUTTON_L1 -> if (six) Z else MOUSE_L
        KeyEvent.KEYCODE_BUTTON_R1 -> if (six) C else MOUSE_R
        KeyEvent.KEYCODE_BUTTON_L2, KeyEvent.KEYCODE_BUTTON_THUMBR -> MOUSE_L
        KeyEvent.KEYCODE_BUTTON_START -> RUN
        KeyEvent.KEYCODE_BUTTON_SELECT -> SELECT
        else -> 0
    }
}

/**
 * A 1989 FM TOWNS desk (no maker's name or logo): the grey monitor with its speakers, the grey tower's
 * front (the MENU key, the two floppy slots, the CD door), its two-button pad and its JIS keyboard.
 *
 * It lays itself out for the room it has. Upright: the monitor, the tower's front, then the pad and the
 * keyboard, both when the screen is tall enough, else one at a time with the KEYS / PAD key. Sideways: the
 * picture in the middle with the pad's two halves beside it, and the keyboard under it when it's asked for.
 *
 * The picture is the mouse: drag moves the pointer, a tap clicks, a two-finger tap clicks the right button.
 * Keys send FM TOWNS JIS key codes; SHIFT, CTRL and ALT stay down for the next key when tapped on their own.
 */
@SuppressLint("ViewConstructor")
class TownsView(ctx: Context) : View(ctx), SkinPicture {

    var onKey: ((Int, Boolean) -> Unit)? = null
    /** pad and mouse buttons ([TownsBits]) */
    var onInput: ((Int) -> Unit)? = null
    var onMenu: (() -> Unit)? = null
    var onDisks: (() -> Unit)? = null
    var onMouseMove: ((Float, Float) -> Unit)? = null
    var onKeysShown: ((Boolean) -> Unit)? = null
    /** bit 0 / 1 floppies, 2 CD, 3 hard disk */
    var indicators = 0
        set(v) { if (v != field) { field = v; postInvalidate() } }
    var externalMask = 0
        set(v) { if (v != field) { field = v; postInvalidate() } }
    var discLabel: String? = null
        set(v) { field = v; postInvalidate() }
    /** the keyboard instead of the pad, where only one fits */
    var keysShown = false
        set(v) { field = v; place(width, height); postInvalidate() }
    var sixButtons = false
        set(v) { field = v; place(width, height); postInvalidate() }

    companion object {
        const val W = 640
        const val H = 480
        const val SHIFT = 0x53
        const val CTRL = 0x52
        const val ALT = 0x5c

        /** A real keyboard: Android key -> FM TOWNS JIS key code, or -1 */
        fun physicalCode(code: Int): Int = when (code) {
            KeyEvent.KEYCODE_ESCAPE -> 0x01
            in KeyEvent.KEYCODE_1..KeyEvent.KEYCODE_9 -> 0x02 + (code - KeyEvent.KEYCODE_1); KeyEvent.KEYCODE_0 -> 0x0b
            KeyEvent.KEYCODE_MINUS -> 0x0c; KeyEvent.KEYCODE_EQUALS -> 0x0d; KeyEvent.KEYCODE_BACKSLASH -> 0x0e
            KeyEvent.KEYCODE_DEL -> 0x0f; KeyEvent.KEYCODE_TAB -> 0x10
            KeyEvent.KEYCODE_Q -> 0x11; KeyEvent.KEYCODE_W -> 0x12; KeyEvent.KEYCODE_E -> 0x13; KeyEvent.KEYCODE_R -> 0x14
            KeyEvent.KEYCODE_T -> 0x15; KeyEvent.KEYCODE_Y -> 0x16; KeyEvent.KEYCODE_U -> 0x17; KeyEvent.KEYCODE_I -> 0x18
            KeyEvent.KEYCODE_O -> 0x19; KeyEvent.KEYCODE_P -> 0x1a; KeyEvent.KEYCODE_GRAVE -> 0x1b
            KeyEvent.KEYCODE_LEFT_BRACKET -> 0x1c; KeyEvent.KEYCODE_ENTER -> 0x1d
            KeyEvent.KEYCODE_A -> 0x1e; KeyEvent.KEYCODE_S -> 0x1f; KeyEvent.KEYCODE_D -> 0x20; KeyEvent.KEYCODE_F -> 0x21
            KeyEvent.KEYCODE_G -> 0x22; KeyEvent.KEYCODE_H -> 0x23; KeyEvent.KEYCODE_J -> 0x24; KeyEvent.KEYCODE_K -> 0x25
            KeyEvent.KEYCODE_L -> 0x26; KeyEvent.KEYCODE_SEMICOLON -> 0x27; KeyEvent.KEYCODE_APOSTROPHE -> 0x28
            KeyEvent.KEYCODE_RIGHT_BRACKET -> 0x29
            KeyEvent.KEYCODE_Z -> 0x2a; KeyEvent.KEYCODE_X -> 0x2b; KeyEvent.KEYCODE_C -> 0x2c; KeyEvent.KEYCODE_V -> 0x2d
            KeyEvent.KEYCODE_B -> 0x2e; KeyEvent.KEYCODE_N -> 0x2f; KeyEvent.KEYCODE_M -> 0x30
            KeyEvent.KEYCODE_COMMA -> 0x31; KeyEvent.KEYCODE_PERIOD -> 0x32; KeyEvent.KEYCODE_SLASH -> 0x33
            KeyEvent.KEYCODE_SPACE -> 0x35
            KeyEvent.KEYCODE_NUMPAD_MULTIPLY -> 0x36; KeyEvent.KEYCODE_NUMPAD_DIVIDE -> 0x37; KeyEvent.KEYCODE_NUMPAD_ADD -> 0x38
            KeyEvent.KEYCODE_NUMPAD_SUBTRACT -> 0x39; KeyEvent.KEYCODE_NUMPAD_7 -> 0x3a; KeyEvent.KEYCODE_NUMPAD_8 -> 0x3b
            KeyEvent.KEYCODE_NUMPAD_9 -> 0x3c; KeyEvent.KEYCODE_NUMPAD_EQUALS -> 0x3d; KeyEvent.KEYCODE_NUMPAD_4 -> 0x3e
            KeyEvent.KEYCODE_NUMPAD_5 -> 0x3f; KeyEvent.KEYCODE_NUMPAD_6 -> 0x40; KeyEvent.KEYCODE_NUMPAD_1 -> 0x42
            KeyEvent.KEYCODE_NUMPAD_2 -> 0x43; KeyEvent.KEYCODE_NUMPAD_3 -> 0x44; KeyEvent.KEYCODE_NUMPAD_ENTER -> 0x45
            KeyEvent.KEYCODE_NUMPAD_0 -> 0x46; KeyEvent.KEYCODE_NUMPAD_DOT -> 0x47
            KeyEvent.KEYCODE_INSERT -> 0x48; KeyEvent.KEYCODE_FORWARD_DEL -> 0x4b; KeyEvent.KEYCODE_MOVE_HOME -> 0x4e
            KeyEvent.KEYCODE_DPAD_UP -> 0x4d; KeyEvent.KEYCODE_DPAD_LEFT -> 0x4f; KeyEvent.KEYCODE_DPAD_DOWN -> 0x50
            KeyEvent.KEYCODE_DPAD_RIGHT -> 0x51; KeyEvent.KEYCODE_PAGE_UP -> 0x6e; KeyEvent.KEYCODE_PAGE_DOWN -> 0x70
            KeyEvent.KEYCODE_CTRL_LEFT, KeyEvent.KEYCODE_CTRL_RIGHT -> CTRL
            KeyEvent.KEYCODE_SHIFT_LEFT, KeyEvent.KEYCODE_SHIFT_RIGHT -> SHIFT
            KeyEvent.KEYCODE_ALT_LEFT, KeyEvent.KEYCODE_ALT_RIGHT -> ALT
            KeyEvent.KEYCODE_CAPS_LOCK -> 0x55; KeyEvent.KEYCODE_KATAKANA_HIRAGANA -> 0x56
            KeyEvent.KEYCODE_MUHENKAN -> 0x57; KeyEvent.KEYCODE_HENKAN -> 0x58
            KeyEvent.KEYCODE_BREAK -> 0x7c; KeyEvent.KEYCODE_SYSRQ -> 0x7d
            in KeyEvent.KEYCODE_F1..KeyEvent.KEYCODE_F10 -> 0x5d + (code - KeyEvent.KEYCODE_F1)
            KeyEvent.KEYCODE_F11 -> 0x69; KeyEvent.KEYCODE_F12 -> 0x5b
            else -> -1
        }
    }

    private class K(val label: String, val code: Int, val units: Float = 1f, val top: String = "", val dark: Boolean = false) {
        val rect = RectF(); var down = false
    }

    private val rows: List<List<K>> = listOf(
        listOf(K("BREAK", 0x7c, 1.3f, dark = true), K("COPY", 0x7d, 1.2f, dark = true)) +
            (1..10).map { K("PF$it", 0x5c + it, 1f, dark = true) } + listOf(K("PF11", 0x69, 1.05f, dark = true), K("PF12", 0x5b, 1.05f, dark = true)),
        listOf(K("ESC", 0x01, dark = true), K("1", 0x02, top = "!"), K("2", 0x03, top = "\""), K("3", 0x04, top = "#"),
            K("4", 0x05, top = "$"), K("5", 0x06, top = "%"), K("6", 0x07, top = "&"), K("7", 0x08, top = "'"),
            K("8", 0x09, top = "("), K("9", 0x0a, top = ")"), K("0", 0x0b), K("-", 0x0c, top = "="), K("^", 0x0d, top = "~"),
            K("¥", 0x0e, top = "|"), K("BS", 0x0f, 1.2f, dark = true)),
        listOf(K("TAB", 0x10, 1.4f, dark = true), K("Q", 0x11), K("W", 0x12), K("E", 0x13), K("R", 0x14), K("T", 0x15),
            K("Y", 0x16), K("U", 0x17), K("I", 0x18), K("O", 0x19), K("P", 0x1a), K("@", 0x1b, top = "`"),
            K("[", 0x1c, top = "{"), K("RETURN", 0x1d, 1.8f, dark = true)),
        listOf(K("CTRL", CTRL, 1.7f, dark = true), K("A", 0x1e), K("S", 0x1f), K("D", 0x20), K("F", 0x21), K("G", 0x22),
            K("H", 0x23), K("J", 0x24), K("K", 0x25), K("L", 0x26), K(";", 0x27, top = "+"), K(":", 0x28, top = "*"),
            K("]", 0x29, top = "}"), K("↑", 0x4d, 1.5f, dark = true)),
        listOf(K("SHIFT", SHIFT, 2.1f, dark = true), K("Z", 0x2a), K("X", 0x2b), K("C", 0x2c), K("V", 0x2d), K("B", 0x2e),
            K("N", 0x2f), K("M", 0x30), K(",", 0x31, top = "<"), K(".", 0x32, top = ">"), K("/", 0x33, top = "?"),
            K("_", 0x34, top = "\""), K("←", 0x4f, 1.05f, dark = true), K("→", 0x51, 1.05f, dark = true)),
        listOf(K("CAPS", 0x55, 1.1f, dark = true), K("ALT", ALT, 1.1f, dark = true), K("かな", 0x56, 1.1f, dark = true), K("無変換", 0x57, 1.2f, dark = true),
            K("", 0x35, 3.4f), K("変換", 0x58, 1.2f, dark = true), K("取消", 0x72, 1.1f, dark = true), K("実行", 0x73, 1.1f, dark = true),
            K("INS", 0x48, 1f, dark = true), K("DEL", 0x4b, 1f, dark = true), K("↓", 0x50, 1.9f, dark = true)),
    )
    private val all = rows.flatten()
    private val latched = HashSet<Int>()
    private val usedWhileHeld = HashSet<K>()

    private fun c(v: Long) = v.toInt()
    private val caseLight = c(0xFFC9CBCC)
    private val caseMid = c(0xFFAEB1B3)
    private val caseShade = c(0xFF8C9093)
    private val desk = c(0xFF24262A)
    private val keyLight = c(0xFFDADBDA)
    private val keyLightSide = c(0xFFA3A6A8)
    private val keyDark = c(0xFF7F8588)
    private val keyDarkSide = c(0xFF5D6265)
    private val ink = c(0xFF26292C)

    private val frame = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888)
    private val framePx = IntArray(W * H)
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val text = Paint(Paint.ANTI_ALIAS_FLAG).apply { textAlign = Paint.Align.CENTER; typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD) }
    private val pixelPaint = Paint(Paint.FILTER_BITMAP_FLAG)

    // places
    private var wide = false
    private var padOn = true
    private var boardOn = true
    private val monitor = RectF(); private val screen = RectF(); private val tower = RectF()
    private val menuKey = RectF(); private val swapKey = RectF(); private val disks = RectF()
    private val slots = Array(2) { RectF() }; private val door = RectF()
    private val mouseKeys = Array(2) { RectF() }
    private val padBody = RectF(); private val cross = RectF()
    private class B(val bit: Int, val label: String) { var x = 0f; var y = 0f; var r = 0f; val pill = RectF() }
    private val bA = B(TownsBits.A, "A"); private val bB = B(TownsBits.B, "B"); private val bC = B(TownsBits.C, "C")
    private val bX = B(TownsBits.X, "X"); private val bY = B(TownsBits.Y, "Y"); private val bZ = B(TownsBits.Z, "Z")
    private val bRun = B(TownsBits.RUN, "RUN"); private val bSel = B(TownsBits.SELECT, "SELECT")
    private val round get() = if (sixButtons) listOf(bA, bB, bC, bX, bY, bZ) else listOf(bA, bB)
    private val pills = listOf(bSel, bRun)
    private val board = RectF()
    private var u = 1f

    private var mouseId = -1; private var mx = 0f; private var my = 0f; private var moved = false; private var downAt = 0L; private var twoFinger = false
    private val padIds = HashMap<Int, Int>()
    private val pointers = HashMap<Int, K>()
    private var clicks = 0
    private var sent = 0

    fun updateFrame(px: IntArray) {
        if (px.size < W * H) return
        System.arraycopy(px, 0, framePx, 0, W * H)
        postInvalidate()
    }

    override fun onSizeChanged(vw: Int, vh: Int, ow: Int, oh: Int) = place(vw, vh)

    private fun place(vw: Int, vh: Int) {
        if (vw <= 0 || vh <= 0) return
        val w = vw.toFloat(); val h = vh.toFloat()
        // a nearly square screen (the lower one of a dual-screen handheld) is better off with the upright layout
        wide = w > h * 1.3f
        menuKey.setEmpty(); swapKey.setEmpty(); mouseKeys.forEach { it.setEmpty() }
        if (wide) placeWide(w, h) else placeTall(w, h)
        releaseAll()
    }

    private fun placeTall(w: Float, h: Float) {
        // a squarer screen gives the monitor less than the full width, so the controls keep their room
        val mw = minOf(w * 0.98f, h * 0.52f / 0.79f)
        val sw = mw * 0.9f; val sh = sw * 0.75f
        monitor.set((w - mw) / 2, h * 0.006f, (w + mw) / 2, h * 0.006f + sh + mw * 0.075f)
        screen.set(w / 2 - sw / 2, monitor.top + mw * 0.035f, w / 2 + sw / 2, monitor.top + mw * 0.035f + sh)
        val th = minOf(w * 0.15f, h * 0.08f)
        tower.set(w * 0.01f, monitor.bottom + w * 0.008f, w * 0.99f, monitor.bottom + w * 0.008f + th)
        placeTower()
        val top = tower.bottom + w * 0.012f
        val room = h - top - w * 0.012f
        val keysWant = w * 0.5f; val padWant = w * 0.4f
        val both = room >= keysWant + padWant
        padOn = both || !keysShown
        boardOn = both || keysShown
        if (both) {
            val kh = minOf(room * 0.56f, w * 0.66f)
            placeBoard(w * 0.01f, h - w * 0.012f - kh, w * 0.98f, kh)
            placePad(RectF(w * 0.02f, top, w * 0.98f, board.top - w * 0.015f), true)
        } else if (boardOn) placeBoard(w * 0.01f, top, w * 0.98f, minOf(room, w * 0.7f))
        else placePad(RectF(w * 0.02f, top, w * 0.98f, h - w * 0.012f), true)
    }

    private fun placeWide(w: Float, h: Float) {
        padOn = true
        boardOn = keysShown
        val ph = if (boardOn) h * 0.5f else h
        val top = h * 0.015f
        val th = h * 0.11f
        // the picture in the middle, as big as the pad's halves beside it allow
        val sideMin = w * 0.17f
        var sh = ph - top * 2 - (if (boardOn) 0f else th)
        var sw = sh / 0.75f
        if (sw > w - sideMin * 2) { sw = w - sideMin * 2; sh = sw * 0.75f }
        screen.set((w - sw) / 2, top, (w + sw) / 2, top + sh)
        monitor.set(screen); monitor.inset(-h * 0.012f, -h * 0.012f)
        if (boardOn) {
            tower.set(w * 0.005f, 0f, screen.left - h * 0.03f, th)
            menuKey.set(tower.left, h * 0.015f, tower.left + tower.width() * 0.48f, th * 0.85f)
            disks.set(tower.left + tower.width() * 0.52f, h * 0.015f, tower.right, th * 0.85f)
            slots.forEach { it.setEmpty() }; door.setEmpty()
            swapKey.set(screen.right + h * 0.03f + (w - screen.right) * 0.3f, h * 0.015f, w * 0.995f, th * 0.85f)
            placeBoard(w * 0.1f, ph + h * 0.01f, w * 0.8f, h - ph - h * 0.02f)
        } else {
            tower.set(screen.left, screen.bottom + h * 0.02f, screen.right, h * 0.995f)
            placeTower()
        }
        placePad(RectF(0f, if (boardOn) th else 0f, w, if (boardOn) ph else h), false)
    }

    private fun placeTower() {
        val tw = tower.width(); val th = tower.height()
        val a = tower.top + th * 0.16f; val b = tower.bottom - th * 0.16f
        menuKey.set(tower.left + tw * 0.015f, a, tower.left + tw * 0.16f, b)
        swapKey.set(tower.left + tw * 0.175f, a, tower.left + tw * 0.32f, b)
        disks.set(tower.left + tw * 0.345f, tower.top + th * 0.08f, tower.left + tw * 0.79f, tower.bottom - th * 0.08f)
        val dw = disks.width()
        for (i in 0..1) slots[i].set(disks.left + dw * 0.03f, disks.top + disks.height() * (0.14f + i * 0.42f), disks.left + dw * 0.42f, disks.top + disks.height() * (0.42f + i * 0.42f))
        door.set(disks.left + dw * 0.48f, disks.top + disks.height() * 0.12f, disks.right - dw * 0.03f, disks.bottom - disks.height() * 0.12f)
        mouseKeys[0].set(tower.left + tw * 0.81f, a, tower.left + tw * 0.895f, b)
        mouseKeys[1].set(tower.left + tw * 0.905f, a, tower.right - tw * 0.012f, b)
    }

    /** the pad: one body when it has the width to itself, else its two halves at the sides of the picture */
    private fun placePad(r: RectF, whole: Boolean) {
        val six = sixButtons
        if (whole) {
            val bh = minOf(r.height(), r.width() * 0.52f)
            padBody.set(r.left, r.centerY() - bh / 2, r.right, r.centerY() + bh / 2)
            val cs = minOf(bh * 0.78f, r.width() * (if (six) 0.31f else 0.34f))
            cross.set(padBody.left + bh * 0.1f, padBody.centerY() - cs / 2, padBody.left + bh * 0.1f + cs, padBody.centerY() + cs / 2)
            val gx = padBody.right - bh * 0.1f
            if (six) {
                val rr = minOf(bh * 0.155f, r.width() * 0.062f); val d = rr * 2.15f
                for ((i, b) in listOf(bA, bB, bC).withIndex()) { b.r = rr; b.x = gx - rr - d * (2 - i); b.y = padBody.centerY() + rr * 1.15f - i * rr * 0.25f }
                for ((i, b) in listOf(bX, bY, bZ).withIndex()) { b.r = rr; b.x = gx - rr - d * (2 - i); b.y = padBody.centerY() - rr * 1.15f - i * rr * 0.25f }
            } else {
                val rr = minOf(bh * 0.21f, r.width() * 0.088f)
                bB.r = rr; bA.r = rr
                bB.x = gx - rr * 3.3f; bB.y = padBody.centerY() + rr * 0.35f
                bA.x = gx - rr; bA.y = padBody.centerY() - rr * 0.35f
            }
            // SELECT over RUN in the gap between the cross and the buttons
            val gapL = cross.right + bh * 0.05f; val gapR = round.minOf { it.x - it.r } - bh * 0.05f
            val pw = minOf(gapR - gapL, bh * 0.36f); val phh = pw * 0.44f
            val mid = (gapL + gapR) / 2
            bSel.pill.set(mid - pw / 2, padBody.bottom - bh * 0.14f - phh * 2.5f, mid + pw / 2, padBody.bottom - bh * 0.14f - phh * 1.5f)
            bRun.pill.set(mid - pw / 2, padBody.bottom - bh * 0.14f - phh, mid + pw / 2, padBody.bottom - bh * 0.14f)
            return
        }
        padBody.setEmpty()
        val sideL = screen.left - height * 0.03f; val sideR = width - screen.right - height * 0.03f
        val cs = minOf(sideL * 0.94f, r.height() * 0.62f)
        val cy = r.top + r.height() * (if (boardOn) 0.45f else 0.52f)
        cross.set(sideL / 2 - cs / 2, cy - cs / 2, sideL / 2 + cs / 2, cy + cs / 2)
        val rx = width - sideR / 2
        if (six) {
            val rr = minOf(sideR * 0.145f, r.height() * 0.12f); val d = rr * 2.15f
            for ((i, b) in listOf(bA, bB, bC).withIndex()) { b.r = rr; b.x = rx + d * (i - 1); b.y = cy + rr * 1.15f }
            for ((i, b) in listOf(bX, bY, bZ).withIndex()) { b.r = rr; b.x = rx + d * (i - 1); b.y = cy - rr * 1.15f }
        } else {
            val rr = minOf(sideR * 0.21f, r.height() * 0.17f)
            bB.r = rr; bA.r = rr
            bB.x = rx - rr * 1.12f; bB.y = cy + rr * 0.6f
            bA.x = rx + rr * 1.12f; bA.y = cy - rr * 0.6f
        }
        val pw = minOf(sideL * 0.5f, height * 0.17f); val phh = pw * 0.42f
        val py = if (boardOn) r.bottom - phh * 1.1f else r.bottom - phh * 2.3f
        bSel.pill.set(sideL / 2 - pw / 2, py, sideL / 2 + pw / 2, py + phh)
        bRun.pill.set(rx - pw / 2, py, rx + pw / 2, py + phh)
        if (boardOn) for (b in pills) b.pill.offset(0f, -phh * 0.2f)
    }

    private fun placeBoard(x: Float, y: Float, w: Float, h: Float) {
        board.set(x, y, x + w, y + h)
        val maxUnits = rows.maxOf { r -> r.sumOf { it.units.toDouble() }.toFloat() }
        u = w * 0.98f / maxUnits
        val kh = h * 0.965f / (rows.size - 0.22f)
        var ky = y + h * 0.018f
        for ((ri, r) in rows.withIndex()) {
            val rh = if (ri == 0) kh * 0.78f else kh
            // every row fills the board's width
            val s = maxUnits / r.sumOf { it.units.toDouble() }.toFloat()
            var kx = x + w * 0.01f
            for (k in r) {
                val kw = k.units * u * s
                k.rect.set(kx + u * 0.05f, ky + rh * 0.05f, kx + kw - u * 0.05f, ky + rh * 0.95f)
                kx += kw
            }
            ky += rh
        }
    }

    override fun onDraw(canvas: Canvas) {
        backdrop(canvas, desk)
        val m = minOf(width, height).toFloat()
        // monitor
        if (!wide) {
            paint.color = Color.BLACK
            paint.shader = LinearGradient(0f, monitor.top, 0f, monitor.bottom, caseLight, caseMid, Shader.TileMode.CLAMP)
            canvas.drawRoundRect(monitor, m * 0.02f, m * 0.02f, paint)
            paint.shader = null
            // speaker slits on both sides of the tube
            paint.color = c(0x40000000)
            val sx = monitor.width() * 0.012f
            var sy = screen.top + screen.height() * 0.1f
            while (sy < screen.bottom - screen.height() * 0.1f) {
                canvas.drawRect(monitor.left + sx, sy, screen.left - monitor.width() * 0.02f, sy + m * 0.004f, paint)
                canvas.drawRect(screen.right + monitor.width() * 0.02f, sy, monitor.right - sx, sy + m * 0.004f, paint)
                sy += m * 0.014f
            }
        }
        paint.color = c(0xFF17181A)
        val bz = RectF(screen).apply { inset(-m * 0.012f, -m * 0.012f) }
        canvas.drawRoundRect(bz, m * 0.014f, m * 0.014f, paint)
        frame.setPixels(framePx, 0, W, 0, 0, W, H)
        canvas.drawBitmap(frame, null, screen, pixelPaint)

        // the tower's front
        if (!(wide && boardOn)) {
            paint.color = Color.BLACK
            paint.shader = LinearGradient(0f, tower.top, 0f, tower.bottom, caseLight, caseShade, Shader.TileMode.CLAMP)
            canvas.drawRoundRect(tower, m * 0.014f, m * 0.014f, paint)
            paint.shader = null
            for (i in 0..1) {
                paint.color = c(0xFF3A3E41); canvas.drawRoundRect(slots[i], m * 0.005f, m * 0.005f, paint)
                paint.color = c(0xFF101112)
                canvas.drawRect(slots[i].left + slots[i].width() * 0.08f, slots[i].centerY() - slots[i].height() * 0.1f, slots[i].right - slots[i].width() * 0.22f, slots[i].centerY() + slots[i].height() * 0.1f, paint)
                paint.color = if (indicators and (1 shl i) != 0) c(0xFFFF7A2E) else c(0xFF5A3A28)
                canvas.drawRect(slots[i].right - slots[i].width() * 0.16f, slots[i].centerY() - slots[i].height() * 0.14f, slots[i].right - slots[i].width() * 0.06f, slots[i].centerY() + slots[i].height() * 0.14f, paint)
            }
            // the CD's round-cornered door with a window, the disc behind it
            paint.color = c(0xFF5B6064); canvas.drawRoundRect(door, m * 0.012f, m * 0.012f, paint)
            canvas.save(); canvas.clipRect(door)
            if (discLabel != null) {
                paint.color = c(0xFFB9C2CC); canvas.drawCircle(door.centerX(), door.centerY(), door.height() * 0.7f, paint)
                paint.color = c(0xFF5B6064); canvas.drawCircle(door.centerX(), door.centerY(), door.height() * 0.12f, paint)
            }
            canvas.restore()
            discLabel?.let {
                text.color = ink; text.textSize = door.height() * 0.24f
                var s = it
                while (s.length > 3 && text.measureText(s) > door.width() * 0.86f) s = s.dropLast(1)
                if (s != it) s = s.dropLast(1) + "…"
                paint.color = c(0xD8E9EBEC)
                canvas.drawRoundRect(RectF(door.left + door.width() * 0.04f, door.centerY() - text.textSize * 0.75f, door.right - door.width() * 0.04f, door.centerY() + text.textSize * 0.65f), m * 0.006f, m * 0.006f, paint)
                canvas.drawText(s, door.centerX(), door.centerY() + text.textSize * 0.32f, text)
            } ?: run { text.color = c(0xFFD8DBDD); text.textSize = door.height() * 0.3f; canvas.drawText("CD", door.centerX(), door.centerY() + text.textSize * 0.36f, text) }
            paint.color = if (indicators and 4 != 0) c(0xFF6BE07A) else c(0xFF2E4A33)
            canvas.drawCircle(door.right - m * 0.012f, door.bottom - m * 0.012f, m * 0.006f, paint)
            for (i in 0..1) plate(canvas, mouseKeys[i], if (i == 0) "L" else "R", lit(if (i == 0) TownsBits.MOUSE_L else TownsBits.MOUSE_R), 0.42f)
        } else plate(canvas, disks, "DISKS", false, 0.34f)
        plate(canvas, menuKey, "MENU", false, 0.34f)
        val oneOnly = wide || padOn != boardOn
        if (oneOnly) plate(canvas, swapKey, if (boardOn) "PAD" else "KEYS", false, 0.34f)
        else plate(canvas, swapKey, "DISKS", false, 0.34f)

        if (padOn) drawPad(canvas, m)
        if (boardOn) {
            paint.color = Color.BLACK
            paint.shader = LinearGradient(0f, board.top, 0f, board.bottom, caseLight, caseMid, Shader.TileMode.CLAMP)
            canvas.drawRoundRect(board, u * 0.25f, u * 0.25f, paint)
            paint.shader = null
            for (k in all) drawKey(canvas, k)
        }
    }

    private fun lit(bit: Int) = (sent or externalMask) and bit != 0

    private fun plate(canvas: Canvas, r: RectF, label: String, on: Boolean, size: Float) {
        if (r.isEmpty) return
        paint.color = if (on) c(0xFFF4F5F5) else c(0xFFDFE1E2)
        canvas.drawRoundRect(r, r.height() * 0.14f, r.height() * 0.14f, paint)
        text.color = ink
        text.textSize = minOf(r.height() * size, r.width() / maxOf(1, label.length) * 1.35f)
        canvas.drawText(label, r.centerX(), r.centerY() + text.textSize * 0.36f, text)
    }

    private fun drawPad(canvas: Canvas, m: Float) {
        if (!padBody.isEmpty) {
            val rad = padBody.height() * 0.16f
            paint.color = c(0x55000000)
            canvas.drawRoundRect(RectF(padBody).apply { offset(0f, padBody.height() * 0.03f) }, rad, rad, paint)
            paint.color = Color.BLACK
            paint.shader = LinearGradient(0f, padBody.top, 0f, padBody.bottom, caseLight, caseShade, Shader.TileMode.CLAMP)
            canvas.drawRoundRect(padBody, rad, rad, paint)
            paint.shader = null
        }
        val cs = cross.width(); val arm = cs * 0.33f
        paint.color = c(0xFF777C80); canvas.drawCircle(cross.centerX(), cross.centerY(), cs * 0.53f, paint)
        paint.color = c(0xFF2F3336)
        canvas.drawRoundRect(RectF(cross.left + cs * 0.03f, cross.centerY() - arm / 2, cross.right - cs * 0.03f, cross.centerY() + arm / 2), arm * 0.16f, arm * 0.16f, paint)
        canvas.drawRoundRect(RectF(cross.centerX() - arm / 2, cross.top + cs * 0.03f, cross.centerX() + arm / 2, cross.bottom - cs * 0.03f), arm * 0.16f, arm * 0.16f, paint)
        paint.color = c(0x88FFFFFF)
        for ((bit, dx, dy) in listOf(Triple(TownsBits.UP, 0f, -1f), Triple(TownsBits.DOWN, 0f, 1f), Triple(TownsBits.LEFT, -1f, 0f), Triple(TownsBits.RIGHT, 1f, 0f)))
            if (lit(bit)) canvas.drawCircle(cross.centerX() + dx * arm, cross.centerY() + dy * arm, arm * 0.28f, paint)
        for (b in round) {
            paint.color = c(0x44000000); canvas.drawCircle(b.x, b.y + b.r * 0.1f, b.r * 1.03f, paint)
            paint.color = Color.BLACK
            paint.shader = RadialGradient(b.x - b.r * 0.3f, b.y - b.r * 0.35f, b.r * 1.5f, if (lit(b.bit)) c(0xFF9AA2A8) else c(0xFF6C7378), if (lit(b.bit)) c(0xFF6C7378) else c(0xFF3C4145), Shader.TileMode.CLAMP)
            canvas.drawCircle(b.x, b.y, b.r, paint)
            paint.shader = null
            text.color = c(0xFFF2F3F4); text.textSize = b.r * 0.85f
            canvas.drawText(b.label, b.x, b.y + text.textSize * 0.36f, text)
        }
        for (b in pills) {
            paint.color = if (lit(b.bit)) c(0xFF9AA2A8) else c(0xFF50565A)
            canvas.drawRoundRect(b.pill, b.pill.height() / 2, b.pill.height() / 2, paint)
            text.color = if (padBody.isEmpty) c(0xFFF2F3F4) else c(0xFFF2F3F4)
            text.textSize = minOf(b.pill.height() * 0.5f, b.pill.width() * 0.22f)
            canvas.drawText(b.label, b.pill.centerX(), b.pill.centerY() + text.textSize * 0.36f, text)
        }
    }

    private fun drawKey(canvas: Canvas, k: K) {
        val held = k.down || k.code in latched
        val r = k.rect
        val depth = minOf(u * 0.12f, r.height() * 0.1f)
        paint.color = if (k.dark) keyDarkSide else keyLightSide
        canvas.drawRoundRect(r, u * 0.12f, u * 0.12f, paint)
        val face = RectF(r.left + u * 0.04f, r.top + (if (held) depth else 0f), r.right - u * 0.04f, r.bottom - (if (held) 0f else depth))
        paint.color = if (k.dark) keyDark else keyLight
        canvas.drawRoundRect(face, u * 0.1f, u * 0.1f, paint)
        if (k.label.isEmpty()) return
        text.color = if (k.dark) c(0xFFF4F5F5) else ink
        val fs = minOf(u, face.height() * 0.95f)
        if (k.top.isNotEmpty()) {
            text.textSize = fs * 0.34f
            canvas.drawText(k.top, face.centerX() - face.width() * 0.2f, face.top + face.height() * 0.38f, text)
            text.textSize = fs * 0.42f
            canvas.drawText(k.label, face.centerX() + face.width() * 0.14f, face.bottom - face.height() * 0.16f, text)
            return
        }
        text.textSize = fs * (if (k.label.length <= 1) 0.5f else 0.34f)
        val tw = text.measureText(k.label)
        if (tw > face.width() * 0.92f) text.textSize *= face.width() * 0.92f / tw
        canvas.drawText(k.label, face.centerX(), face.centerY() + text.textSize * 0.36f, text)
    }

    // ---- touch ----

    private fun padHit(x: Float, y: Float, from: Int): Int {
        if (!padOn) return 0
        val cs = cross.width()
        val dx = (x - cross.centerX()) / cs; val dy = (y - cross.centerY()) / cs
        val dirs = TownsBits.UP or TownsBits.DOWN or TownsBits.LEFT or TownsBits.RIGHT
        // a finger that started on the cross may slide a little off it
        if (hypot(dx, dy) < 0.62f || from and dirs != 0 && hypot(dx, dy) < 1f) {
            if (hypot(dx, dy) < 0.1f) return from and dirs
            var b = 0
            val a = Math.toDegrees(Math.atan2(dy.toDouble(), dx.toDouble()))
            if (abs(a) < 67.5) b = b or TownsBits.RIGHT
            if (abs(a) > 112.5) b = b or TownsBits.LEFT
            if (a > 22.5 && a < 157.5) b = b or TownsBits.DOWN
            if (a < -22.5 && a > -157.5) b = b or TownsBits.UP
            return b
        }
        // between two buttons presses both
        var b = 0
        for (k in round) if (hypot(x - k.x, y - k.y) < k.r * 1.22f) b = b or k.bit
        if (b != 0) return b
        for (k in pills) if (RectF(k.pill).apply { inset(-k.pill.height() * 0.4f, -k.pill.height() * 0.5f) }.contains(x, y)) return k.bit
        return 0
    }

    private fun send() {
        val m = padIds.values.fold(clicks) { a, b -> a or b }
        if (m == sent) return
        sent = m
        onInput?.invoke(m)
        invalidate()
    }

    private fun click(bit: Int) {
        clicks = clicks or bit
        send()
        postDelayed({ clicks = clicks and bit.inv(); send() }, 90)
    }

    private fun isLatch(code: Int) = code == SHIFT || code == CTRL || code == ALT

    private fun press(k: K) {
        k.down = true
        if (isLatch(k.code)) {
            if (k.code in latched) { latched -= k.code; onKey?.invoke(k.code, false) }
            else { latched += k.code; onKey?.invoke(k.code, true) }
            usedWhileHeld.clear()
        } else {
            onKey?.invoke(k.code, true)
            for (p in pointers.values) if (isLatch(p.code)) usedWhileHeld += p
        }
    }

    private fun release(k: K) {
        k.down = false
        if (isLatch(k.code)) {
            // held while another key went down: let go with it. Tapped alone: stays down for the next key.
            if (k in usedWhileHeld) { usedWhileHeld -= k; latched -= k.code; onKey?.invoke(k.code, false) }
            return
        }
        onKey?.invoke(k.code, false)
        if (latched.isNotEmpty() && pointers.values.none { isLatch(it.code) }) {
            for (code in latched) onKey?.invoke(code, false)
            latched.clear()
        }
    }

    private fun releaseAll() {
        for (k in pointers.values) release(k)
        pointers.clear(); padIds.clear(); mouseId = -1
        send()
    }

    private fun near(r: RectF, x: Float, y: Float): Boolean = !r.isEmpty && x >= r.left - r.height() * 0.12f && x <= r.right + r.height() * 0.12f && y >= r.top - r.height() * 0.2f && y <= r.bottom + r.height() * 0.2f

    // ---- the screen at another size (SkinFrame) ----
    override fun pictureArea(): RectF? = screen
    override fun controlAt(x: Float, y: Float): Boolean = near(menuKey, x, y) || near(swapKey, x, y) || near(disks, x, y) || mouseKeys.any { near(it, x, y) } ||
        (padOn && (cross.around(x, y, cross.width() * 0.05f) || round.any { hypot(x - it.x, y - it.y) < it.r * 1.15f } || pills.any { it.pill.around(x, y, it.pill.height() * 0.4f) })) ||
        (boardOn && all.any { it.rect.around(x, y, it.rect.height() * 0.1f) })

    @SuppressLint("ClickableViewAccessibility")
    override fun onTouchEvent(e: MotionEvent): Boolean {
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN, MotionEvent.ACTION_POINTER_DOWN -> {
                val i = e.actionIndex
                val id = e.getPointerId(i)
                val x = e.getX(i); val y = e.getY(i)
                if (e.actionMasked == MotionEvent.ACTION_DOWN) {
                    if (near(menuKey, x, y)) { onMenu?.invoke(); return true }
                    if (near(swapKey, x, y)) {
                        if (wide || padOn != boardOn) { keysShown = !keysShown; onKeysShown?.invoke(keysShown) } else onDisks?.invoke()
                        return true
                    }
                    if (near(disks, x, y)) { onDisks?.invoke(); return true }
                }
                for (mb in 0..1) if (near(mouseKeys[mb], x, y)) {
                    performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                    padIds[id] = if (mb == 0) TownsBits.MOUSE_L else TownsBits.MOUSE_R
                    send()
                    return true
                }
                if (screen.contains(x, y)) {
                    if (mouseId < 0) { mouseId = id; mx = x; my = y; moved = false; twoFinger = false; downAt = e.eventTime }
                    else twoFinger = true
                    return true
                }
                if (boardOn) all.firstOrNull { it.rect.contains(x, y) }?.let { k ->
                    performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                    pointers[id] = k
                    press(k)
                    invalidate()
                    return true
                }
                val b = padHit(x, y, 0)
                if (b != 0) { performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP); padIds[id] = b; send() }
            }
            MotionEvent.ACTION_MOVE -> {
                for (i in 0 until e.pointerCount) {
                    val id = e.getPointerId(i)
                    val x = e.getX(i); val y = e.getY(i)
                    if (id == mouseId) {
                        val dx = x - mx; val dy = y - my
                        if (!moved && hypot(dx, dy) > screen.width() * 0.012f) moved = true
                        if (moved) {
                            val s = W / screen.width()
                            onMouseMove?.invoke(dx * s, dy * s)
                            mx = x; my = y
                        }
                    } else padIds[id]?.let { old ->
                        if (old and (TownsBits.MOUSE_L or TownsBits.MOUSE_R) == 0) {
                            val b = padHit(x, y, old)
                            if (b != old) { padIds[id] = b; send() }
                        }
                    }
                }
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_POINTER_UP -> {
                val id = e.getPointerId(e.actionIndex)
                if (id == mouseId) {
                    mouseId = -1
                    if (!moved && e.eventTime - downAt < 400) click(if (twoFinger) TownsBits.MOUSE_R else TownsBits.MOUSE_L)
                } else if (padIds.remove(id) != null) send()
                else pointers.remove(id)?.let { release(it); invalidate() }
            }
            MotionEvent.ACTION_CANCEL -> { releaseAll(); invalidate() }
        }
        return true
    }
}
