package com.hcode91.pocketplug

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.*
import android.view.HapticFeedbackConstants
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.View
import kotlin.math.min

/**
 * A PLATO terminal: the square plasma screen, which is also the touch panel, in its dark case, and the keyset with
 * PLATO's own keys (NEXT, BACK, HELP, LAB, DATA, STOP ...). Upright the keyset is under the screen, sideways beside it.
 * SHIFT stays down for the next key when it's tapped on its own. No maker's name or logo.
 */
@SuppressLint("ViewConstructor")
class PlatoView(ctx: Context) : View(ctx), SkinPicture {
    /** the byte a key sends (plato.h) */
    var onKey: ((Int) -> Unit)? = null
    /** the panel was touched, 0..1 from the top left */
    var onTouch: ((Float, Float) -> Unit)? = null
    var onMenu: (() -> Unit)? = null
    var onLessons: (() -> Unit)? = null
    /** bit 0 connected, 1 connecting, 2 the host wants touches, 3 signing on by itself */
    var state = 0
        set(v) { if (v != field) { field = v; postInvalidate() } }

    companion object {
        const val SIZE = 512
        private val PLASMA = IntArray(256) { val v = Math.pow(it / 255.0, 0.85); Color.rgb((38 + 217 * v).toInt(), (12 + 104 * v).toInt(), (14 + 26 * v).toInt()) }
        /** blue is what lessons use for backgrounds, so it stays dark; red and green text comes out bright */
        private fun lum(c: Int) = min(255, ((c shr 16 and 255) * 141 + (c shr 8 and 255) * 192 + (c and 255) * 26) shr 8)
        private const val SHIFT = -1; private const val MENU = -2; private const val LESSONS = -3

        /** PLATO's keys: plain and shifted code */
        val NEXT = 0x0d to 0x1e; val BACK = 0x02 to 0x0e; val HELP = 0x0b to 0x09; val LAB = 0x0c to 0x0f
        val DATA = 0x12 to 0x1d; val STOP = 0x01 to 0x11; val EDIT = 0x1a to 0x18; val ERASE = 0x08 to 0x19
        val ANS = 0x07 to 0x07; val COPY = 0x03 to 0x16; val TERM = 0x14 to 0x14; val SUPER = 0x13 to 0x17; val SUB = 0x04 to 0x05
        val MICRO = 0x7b to 0x7b; val FONT = 0x7f to 0x7f

        /** a real keyboard or gamepad; -1 = not one of ours. The arrows are PLATO's: w, a, d and x around the s. */
        fun code(key: Int, e: KeyEvent): Int {
            val sh = e.isShiftPressed
            fun of(k: Pair<Int, Int>) = if (sh) k.second else k.first
            return when (key) {
                KeyEvent.KEYCODE_ENTER, KeyEvent.KEYCODE_NUMPAD_ENTER, KeyEvent.KEYCODE_BUTTON_A, KeyEvent.KEYCODE_BUTTON_START -> of(NEXT)
                KeyEvent.KEYCODE_DEL, KeyEvent.KEYCODE_FORWARD_DEL -> of(ERASE)
                KeyEvent.KEYCODE_ESCAPE, KeyEvent.KEYCODE_BUTTON_B -> of(BACK)
                KeyEvent.KEYCODE_BUTTON_X -> DATA.first; KeyEvent.KEYCODE_BUTTON_Y -> LAB.first
                KeyEvent.KEYCODE_BUTTON_SELECT -> HELP.first
                KeyEvent.KEYCODE_BUTTON_L1 -> BACK.second; KeyEvent.KEYCODE_BUTTON_R1 -> NEXT.second
                KeyEvent.KEYCODE_DPAD_UP -> 'w'.code; KeyEvent.KEYCODE_DPAD_DOWN -> 'x'.code
                KeyEvent.KEYCODE_DPAD_LEFT -> 'a'.code; KeyEvent.KEYCODE_DPAD_RIGHT -> 'd'.code
                KeyEvent.KEYCODE_F1 -> of(HELP); KeyEvent.KEYCODE_F2 -> of(LAB); KeyEvent.KEYCODE_F3 -> of(DATA); KeyEvent.KEYCODE_F4 -> of(BACK)
                KeyEvent.KEYCODE_F5 -> of(EDIT); KeyEvent.KEYCODE_F6 -> of(COPY); KeyEvent.KEYCODE_F7 -> of(TERM); KeyEvent.KEYCODE_F8 -> of(ANS)
                KeyEvent.KEYCODE_F9 -> of(SUPER); KeyEvent.KEYCODE_F10 -> of(SUB); KeyEvent.KEYCODE_F12 -> of(STOP)
                KeyEvent.KEYCODE_TAB -> of(DATA)
                else -> {
                    if (e.isCtrlPressed) when (key) {
                        KeyEvent.KEYCODE_N -> of(NEXT); KeyEvent.KEYCODE_B -> of(BACK); KeyEvent.KEYCODE_H -> of(HELP); KeyEvent.KEYCODE_L -> of(LAB)
                        KeyEvent.KEYCODE_D -> of(DATA); KeyEvent.KEYCODE_S -> of(STOP); KeyEvent.KEYCODE_E -> of(EDIT); KeyEvent.KEYCODE_R -> of(ERASE)
                        KeyEvent.KEYCODE_A -> of(ANS); KeyEvent.KEYCODE_C -> of(COPY); KeyEvent.KEYCODE_T -> of(TERM); KeyEvent.KEYCODE_P -> of(SUPER)
                        KeyEvent.KEYCODE_Y -> of(SUB); KeyEvent.KEYCODE_M -> of(MICRO); KeyEvent.KEYCODE_F -> of(FONT)
                        else -> -1
                    } else e.getUnicodeChar(e.metaState).let { if (it in 0x20..0x7e) it else -1 }
                }
            }
        }
    }

    private class Key(val label: String, val code: Int, val shifted: Int, val units: Float = 1f, val special: Boolean = false) { val r = RectF(); var down = false }
    private fun c(a: Char, b: Char) = Key(a.toString(), a.code, b.code)
    private fun f(l: String, k: Pair<Int, Int>, u: Float = 1.5f) = Key(l, k.first, k.second, u, true)
    private val rows: List<List<Key>> = listOf(
        listOf(f("HELP", HELP), f("LAB", LAB), f("DATA", DATA), f("EDIT", EDIT), f("BACK", BACK), f("STOP", STOP), Key("NEXT", NEXT.first, NEXT.second, 2f, true)),
        listOf(f("TERM", TERM, 1.4f), f("ANS", ANS, 1.3f), f("COPY", COPY, 1.4f), f("SUPER", SUPER, 1.4f), f("SUB", SUB, 1.3f), f("MICRO", MICRO, 1.4f), f("FONT", FONT, 1.3f), Key("GAMES", LESSONS, LESSONS, 1.6f, true)),
        "1234567890-=".zip("!@#$%^&*()_+").map { (a, b) -> c(a, b) },
        "qwertyuiop[]".zip("QWERTYUIOP{}").map { (a, b) -> c(a, b) },
        "asdfghjkl;'".zip("ASDFGHJKL:\"").map { (a, b) -> c(a, b) } + f("ERASE", ERASE, 1.4f),
        listOf(Key("SHIFT", SHIFT, SHIFT, 1.6f, true)) + "zxcvbnm,./".zip("ZXCVBNM<>?").map { (a, b) -> c(a, b) } + c('\\', '|'),
        listOf(Key("MENU", MENU, MENU, 1.6f, true), Key("", 0x20, 0x20, 7f), Key("NEXT", NEXT.first, NEXT.second, 2.6f, true)),
    )
    private val keys = rows.flatten()
    /** the eight arrows of the PLATO keyset */
    private val arrows = mapOf('q' to "↖", 'w' to "↑", 'e' to "↗", 'a' to "←", 'd' to "→", 'z' to "↙", 'x' to "↓", 'c' to "↘")
    private var shift = false
    private var shiftHeld = -1; private var shiftUsed = false
    private val pointers = HashMap<Int, Key>()

    private val frame = Bitmap.createBitmap(SIZE, SIZE, Bitmap.Config.ARGB_8888)
    private val px = IntArray(SIZE * SIZE); private val glow = IntArray(SIZE * SIZE)
    /** show everything in the orange of the real plasma panel */
    var plasma = false
        set(v) { if (v != field) { field = v; postInvalidate() } }
    private val case = RectF(); private val screen = RectF(); private val board = RectF()
    private val p = Paint(Paint.ANTI_ALIAS_FLAG); private val smooth = Paint(Paint.FILTER_BITMAP_FLAG)
    private val t = Paint(Paint.ANTI_ALIAS_FLAG).apply { textAlign = Paint.Align.CENTER; typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD) }

    fun updateFrame(pixels: IntArray) {
        if (pixels.size < px.size) return
        synchronized(px) { System.arraycopy(pixels, 0, px, 0, px.size) }
        postInvalidate()
    }

    override fun onSizeChanged(w: Int, h: Int, ow: Int, oh: Int) {
        val side: Float
        if (h >= w * 0.8f) { // upright, and near-square (foldables, second screens): the keyset gets the full width
            side = min(w * 0.91f, h * 0.57f)
            screen.set((w - side) / 2, h * 0.02f + side * 0.02f, (w + side) / 2, h * 0.02f + side * 1.02f)
            case.set(screen.left - side * 0.045f, screen.top - side * 0.035f, screen.right + side * 0.045f, screen.bottom + side * 0.085f)
            val room = h - case.bottom
            val need = min(room * 0.97f, w * 0.98f / 12.95f * 7 * 2f)
            board.set(w * 0.01f, case.bottom + (room - need) * 0.5f, w * 0.99f, case.bottom + (room - need) * 0.5f + need)
        } else {
            side = min(h * 0.875f, w * 0.54f)
            val top = (h - side * 1.12f) / 2 + side * 0.035f
            screen.set(side * 0.05f, top, side * 1.05f, top + side)
            case.set(screen.left - side * 0.045f, screen.top - side * 0.035f, screen.right + side * 0.045f, screen.bottom + side * 0.085f)
            val l = case.right + w * 0.01f; val need = min(h * 0.96f, (w * 0.995f - l) / 12.95f * 7 * 2f)
            board.set(l, (h - need) / 2, w * 0.995f, (h + need) / 2)
        }
        val u = board.width() / 12.95f; val rh = board.height() / (rows.size + 0.3f)
        rows.forEachIndexed { i, r ->
            val total = r.sumOf { it.units.toDouble() }.toFloat()
            val s = if (total > 12.2f) 12.2f / total else 1f
            var x = board.centerX() - total * u * s / 2; val y = board.top + rh * (0.15f + i)
            for (k in r) { k.r.set(x + u * 0.05f, y + rh * 0.06f, x + k.units * u * s - u * 0.05f, y + rh * 0.94f); x += k.units * u * s }
        }
    }

    override fun pictureArea(): RectF? = screen
    override fun controlAt(x: Float, y: Float) = keys.any { it.r.around(x, y, it.r.height() * 0.1f) }
    override val keepsShape: Boolean get() = true

    override fun onDraw(c: Canvas) {
        backdrop(c, 0xFF15161A.toInt())
        p.style = Paint.Style.FILL; p.color = 0xFF000000.toInt()
        val r = case.width() * 0.03f
        // the PLATO V terminal: a plum face between wooden sides, a copper line, and the dark panel with its lamps
        val side = r * 1.05f; val lip = screen.bottom + r * 0.62f
        p.shader = LinearGradient(0f, case.top, 0f, lip, 0xFF43222F.toInt(), 0xFF2F1822.toInt(), Shader.TileMode.CLAMP)
        c.drawRoundRect(case.left, case.top, case.right, case.bottom, r * 0.6f, r * 0.6f, p); p.shader = null
        p.color = 0xFF14101A.toInt(); c.drawRect(case.left + side, lip, case.right - side, case.bottom - r * 0.1f, p)
        p.color = 0xFF9A5A43.toInt(); c.drawRect(case.left + side, lip, case.right - side, lip + r * 0.16f, p)
        p.color = 0xFF57303B.toInt(); c.drawRect(case.left + side, case.top + r * 0.2f, case.right - side, case.top + r * 0.34f, p)
        wood(c, case.left, case.top, case.left + side, case.bottom, r * 0.5f); wood(c, case.right - side, case.top, case.right, case.bottom, r * 0.5f)
        p.color = 0xFF0B0608.toInt()
        c.drawRect(screen.left - r * 0.2f, screen.top - r * 0.2f, screen.right + r * 0.2f, screen.bottom + r * 0.2f, p)
        synchronized(px) {
            if (plasma) { for (n in px.indices) glow[n] = PLASMA[lum(px[n])]; frame.setPixels(glow, 0, SIZE, 0, 0, SIZE, SIZE) }
            else frame.setPixels(px, 0, SIZE, 0, 0, SIZE, SIZE)
        }
        c.drawBitmap(frame, null, screen, smooth)
        // lamps on the lower panel: connected (or trying), and the touch panel listening
        val ly = (lip + r * 0.16f + case.bottom) / 2
        fun lamp(x: Float, col: Int) { p.color = 0xFF3A2830.toInt(); c.drawRoundRect(x - r * 0.5f, ly - r * 0.3f, x + r * 0.5f, ly + r * 0.3f, r * 0.12f, r * 0.12f, p); p.color = col; c.drawRoundRect(x - r * 0.36f, ly - r * 0.17f, x + r * 0.36f, ly + r * 0.17f, r * 0.08f, r * 0.08f, p) }
        lamp(case.right - r * 8f, if (state and 1 != 0) 0xFFFF7A30.toInt() else if (state and 2 != 0) 0xFFFFC83A.toInt() else 0xFF5A3A3A.toInt())
        lamp(case.right - r * 4f, if (state and 4 != 0) 0xFFFF7A30.toInt() else 0xFF5A3A3A.toInt())
        p.color = 0xFF6B4A45.toInt(); c.drawRoundRect(case.left + r * 3f, ly - r * 0.14f, case.left + r * 5.6f, ly + r * 0.14f, r * 0.1f, r * 0.1f, p)

        val end = board.width() * 0.0135f
        p.shader = LinearGradient(0f, board.top, 0f, board.bottom, 0xFF38202B.toInt(), 0xFF26141C.toInt(), Shader.TileMode.CLAMP)
        c.drawRoundRect(board, end, end, p); p.shader = null
        p.color = 0xFF9A5A43.toInt(); c.drawRect(board.left + end, board.bottom - end * 0.55f, board.right - end, board.bottom - end * 0.25f, p)
        wood(c, board.left, board.top, board.left + end, board.bottom, end * 0.45f); wood(c, board.right - end, board.top, board.right, board.bottom, end * 0.45f)
        for (k in keys) {
            val on = k.down || (k.code == SHIFT && shift)
            val kr = min(k.r.width(), k.r.height()) * 0.14f
            p.color = 0xFF120A0E.toInt(); c.drawRoundRect(k.r.left, k.r.top + kr * 0.4f, k.r.right, k.r.bottom + kr * 0.5f, kr, kr, p)
            val base = when { k.code == LESSONS || k.code == MENU -> 0xFFB0694A.toInt(); k.special -> 0xFFEADFCB.toInt(); else -> 0xFFD2AE7E.toInt() }
            fun dim(f: Float) = Color.rgb((Color.red(base) * f).toInt(), (Color.green(base) * f).toInt(), (Color.blue(base) * f).toInt())
            p.color = if (on) dim(0.65f) else base; c.drawRoundRect(k.r, kr, kr, p)
            if (k.special) {
                t.color = 0xFF2A1A16.toInt(); t.textSize = min(k.r.height() * 0.36f, k.r.width() * 1.35f / k.label.length)
                c.drawText(k.label, k.r.centerX(), k.r.centerY() + t.textSize * 0.36f, t)
            } else if (k.label.isNotEmpty()) {
                t.color = 0xFF1B1B1D.toInt()
                val letter = k.label[0].isLetter()
                val s = min(k.r.height() * 0.5f, k.r.width() * 0.62f)
                t.textSize = s
                val show = if (letter) (if (shift) k.shifted.toChar().toString() else k.label) else if (shift) k.shifted.toChar().toString() else k.label
                val arrow = arrows[k.label[0]]
                c.drawText(show, k.r.centerX() - (if (arrow != null) k.r.width() * 0.14f else 0f), k.r.centerY() + s * 0.36f, t)
                if (arrow != null || !letter) {
                    t.textSize = s * 0.55f; t.color = 0xFF7A2E10.toInt()
                    c.drawText(arrow ?: if (shift) k.label else k.shifted.toChar().toString(), k.r.right - k.r.width() * 0.22f, k.r.top + k.r.height() * 0.36f, t)
                }
            }
        }
    }

    private fun wood(c: Canvas, l: Float, t: Float, r: Float, b: Float, k: Float) {
        p.shader = LinearGradient(l, 0f, r, 0f, 0xFFD39B62.toInt(), 0xFFB87C48.toInt(), Shader.TileMode.CLAMP)
        c.drawRoundRect(l, t, r, b, k, k, p); p.shader = null
    }

    private fun press(k: Key) {
        when (k.code) {
            MENU -> onMenu?.invoke()
            LESSONS -> onLessons?.invoke()
            else -> { onKey?.invoke(if (shift) k.shifted else k.code); if (shiftHeld >= 0) shiftUsed = true else shift = false }
        }
    }

    @SuppressLint("ClickableViewAccessibility")
    override fun onTouchEvent(e: MotionEvent): Boolean {
        val i = e.actionIndex; val id = e.getPointerId(i)
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN, MotionEvent.ACTION_POINTER_DOWN -> {
                val x = e.getX(i); val y = e.getY(i)
                val k = keys.firstOrNull { it.r.around(x, y, it.r.height() * 0.05f) }
                if (k == null) { if (screen.contains(x, y)) onTouch?.invoke((x - screen.left) / screen.width(), (y - screen.top) / screen.height()); return true }
                performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                k.down = true; pointers[id] = k
                if (k.code == SHIFT) { shiftUsed = shift; shift = true; shiftHeld = id } else press(k)
                invalidate()
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_POINTER_UP, MotionEvent.ACTION_CANCEL -> {
                // held with another key it's an ordinary shift; tapped it waits for the next key, tapped again it's off
                if (id == shiftHeld || e.actionMasked == MotionEvent.ACTION_CANCEL) { if (shiftUsed) shift = false; shiftHeld = -1 }
                pointers.remove(id)?.down = false
                if (e.actionMasked == MotionEvent.ACTION_CANCEL) { pointers.values.forEach { it.down = false }; pointers.clear() }
                invalidate()
            }
        }
        return true
    }
}
