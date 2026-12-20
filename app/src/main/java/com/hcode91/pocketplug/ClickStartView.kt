package com.hcode91.pocketplug

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.*
import android.view.HapticFeedbackConstants
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.View
import kotlin.math.hypot
import kotlin.math.min

/**
 * LeapFrog ClickStart's keyboard and mouse: a rounded blue keyboard with big keys in
 * alphabetical order (the digits on top, then A-I, J-R and S-Z), Shift, a long space bar and
 * the Music key, and the mouse as a touch pad with its one button. Drag on the pad to move the
 * pointer, tap it to click, or hold the button to drag. The "≡" at the top corner opens the
 * emulator's menu. No maker's name, logo or characters are drawn.
 *
 * On a wide view the pad sits to the right of the keys, on a tall one below them, so it fits a
 * phone either way or one screen of a dual-screen device.
 *
 * Key codes are the ClickStart keyboard's own (clickstart.cpp): A-Z 0x01-0x1a, 0 0x25, 1 0x26,
 * 2 0x28, 3 0x29, 4 0x2a, 5 0x2b, 6 0x2d, 7 0x2e, 8 0x2f, 9 0x24, space 0x27, Music 0x2c,
 * Shift 0xa9 (it latches until the next key).
 */
class ClickStartView(ctx: Context) : View(ctx) {

    var onKey: ((Int, Boolean) -> Unit)? = null
    var onMenu: (() -> Unit)? = null
    /** pointer moved by (dx, dy) in picture pixels */
    var onMouseMove: ((Float, Float) -> Unit)? = null
    /** bit 0: the mouse button */
    var onMouseButtons: ((Int) -> Unit)? = null

    companion object {
        private val DIGITS = intArrayOf(0x26, 0x28, 0x29, 0x2a, 0x2b, 0x2d, 0x2e, 0x2f, 0x24, 0x25)
        const val SPACE = 0x27; const val MUSIC = 0x2c; const val SHIFT = 0xa9

        /** a physical keyboard's key as a ClickStart code, or -1 */
        fun physicalCode(code: Int): Int = when (code) {
            in KeyEvent.KEYCODE_A..KeyEvent.KEYCODE_Z -> code - KeyEvent.KEYCODE_A + 1
            in KeyEvent.KEYCODE_1..KeyEvent.KEYCODE_9 -> DIGITS[code - KeyEvent.KEYCODE_1]
            KeyEvent.KEYCODE_0 -> 0x25
            KeyEvent.KEYCODE_SPACE -> SPACE
            KeyEvent.KEYCODE_SHIFT_LEFT, KeyEvent.KEYCODE_SHIFT_RIGHT -> SHIFT
            KeyEvent.KEYCODE_TAB -> MUSIC
            else -> -1
        }

        /** gamepad: A / ENTER the mouse button; the D-pad moves the pointer (bits 0x100 up, 0x200 down, 0x400 left, 0x800 right) */
        fun keyBit(code: Int): Int = when (code) {
            KeyEvent.KEYCODE_BUTTON_A, KeyEvent.KEYCODE_BUTTON_X, KeyEvent.KEYCODE_ENTER, KeyEvent.KEYCODE_DPAD_CENTER -> 1
            KeyEvent.KEYCODE_DPAD_UP -> 0x100
            KeyEvent.KEYCODE_DPAD_DOWN -> 0x200
            KeyEvent.KEYCODE_DPAD_LEFT -> 0x400
            KeyEvent.KEYCODE_DPAD_RIGHT -> 0x800
            else -> 0
        }
    }

    private class Key(val label: String, val code: Int, val units: Float = 1f, val colour: Int) {
        val rect = RectF()
        var down = false
    }

    private val rowColours = intArrayOf(0xFFFFFFFF.toInt(), 0xFFFFD84A.toInt(), 0xFF8EDB5A.toInt(), 0xFFFF9C4A.toInt(), 0xFFFFFFFF.toInt())
    private val rows: List<List<Key>> = listOf(
        (0 until 10).map { i -> Key(((i + 1) % 10).toString(), DIGITS[i], colour = rowColours[0]) },
        "ABCDEFGHI".map { c -> Key(c.toString(), c - 'A' + 1, colour = rowColours[1]) },
        "JKLMNOPQR".map { c -> Key(c.toString(), c - 'A' + 1, colour = rowColours[2]) },
        "STUVWXYZ".map { c -> Key(c.toString(), c - 'A' + 1, colour = rowColours[3]) },
        listOf(Key("Shift", SHIFT, 2f, 0xFFB9E3FF.toInt()), Key("", SPACE, 5f, rowColours[4]), Key("♪", MUSIC, 2f, 0xFFE7B8FF.toInt())),
    )
    private val keys = rows.flatten()

    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    private val text = Paint(Paint.ANTI_ALIAS_FLAG).apply { textAlign = Paint.Align.CENTER; typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD) }

    private val board = RectF()
    private val pad = RectF()
    private val button = RectF()
    private val menuDot = PointF(); private var menuR = 0f
    private var u = 1f

    private var shiftLatched = false
    private val keyPointers = HashMap<Int, Key>()
    private var padId = -1; private var padX = 0f; private var padY = 0f; private var padMoved = false; private var padDownAt = 0L
    private var buttonId = -1
    private var buttonDown = false

    override fun onSizeChanged(w: Int, h: Int, ow: Int, oh: Int) {
        val wf = w.toFloat(); val hf = h.toFloat()
        val wide = wf > hf * 1.6f
        if (wide) {
            board.set(wf * 0.02f, hf * 0.05f, wf * 0.7f, hf * 0.95f)
            pad.set(wf * 0.73f, hf * 0.08f, wf * 0.98f, hf * 0.68f)
            button.set(wf * 0.73f, hf * 0.72f, wf * 0.98f, hf * 0.94f)
        } else {
            board.set(wf * 0.02f, hf * 0.02f, wf * 0.98f, hf * 0.64f)
            pad.set(wf * 0.06f, hf * 0.68f, wf * 0.66f, hf * 0.97f)
            button.set(wf * 0.7f, hf * 0.68f, wf * 0.94f, hf * 0.97f)
        }
        u = min(board.width() / 12f, board.height() / 6.4f)
        menuR = u * 0.28f
        menuDot.set(board.right - u * 0.5f, board.top + u * 0.42f)
        // five rows of keys; each row is centred on 10 units
        val unit = min((board.width() - u * 0.6f) / 10f, (board.height() - u * 1.0f) / 5f)
        val top = board.top + u * 0.8f
        for ((r, row) in rows.withIndex()) {
            val total = row.sumOf { it.units.toDouble() }.toFloat()
            var x = board.centerX() - total * unit / 2
            val y = top + r * unit
            for (k in row) {
                k.rect.set(x + unit * 0.06f, y + unit * 0.06f, x + k.units * unit - unit * 0.06f, y + unit * 0.94f)
                x += k.units * unit
            }
        }
    }

    override fun onDraw(c: Canvas) {
        c.drawColor(0xFF0E1530.toInt())
        // keyboard body
        val rr = u * 0.6f
        paint.color = 0x55000000
        c.drawRoundRect(board.left + u * 0.08f, board.top + u * 0.12f, board.right + u * 0.08f, board.bottom + u * 0.12f, rr, rr, paint)
        paint.shader = LinearGradient(0f, board.top, 0f, board.bottom, 0xFF3A7BE0.toInt(), 0xFF1F55B8.toInt(), Shader.TileMode.CLAMP)
        c.drawRoundRect(board, rr, rr, paint)
        paint.shader = null
        stroke.color = 0xFF6FA6F2.toInt(); stroke.strokeWidth = u * 0.06f
        c.drawRoundRect(board, rr, rr, stroke)
        // menu
        paint.color = 0x33000000; c.drawCircle(menuDot.x, menuDot.y, menuR * 1.3f, paint)
        text.color = 0xCCFFFFFF.toInt(); text.textSize = menuR * 1.8f
        c.drawText("≡", menuDot.x, menuDot.y + menuR * 0.6f, text)

        for (k in keys) {
            val pressed = k.down || (k.code == SHIFT && shiftLatched)
            val r = k.rect
            val dy = if (pressed) r.height() * 0.06f else 0f
            paint.color = 0x66000000
            c.drawRoundRect(r.left, r.top + r.height() * 0.08f, r.right, r.bottom + r.height() * 0.08f, r.height() * 0.22f, r.height() * 0.22f, paint)
            paint.color = if (pressed) darker(k.colour) else k.colour
            c.drawRoundRect(r.left, r.top + dy, r.right, r.bottom + dy, r.height() * 0.22f, r.height() * 0.22f, paint)
            text.color = 0xFF1B2B55.toInt()
            text.textSize = r.height() * (if (k.label.length > 1) 0.36f else 0.56f)
            if (k.label.isNotEmpty()) c.drawText(k.label, r.centerX(), r.centerY() + dy + text.textSize * 0.36f, text)
        }

        // the mouse: pad and button
        val pr = u * 0.4f
        paint.color = 0xFF1A2448.toInt(); c.drawRoundRect(pad, pr, pr, paint)
        stroke.color = 0xFF3D4D80.toInt(); stroke.strokeWidth = u * 0.05f; c.drawRoundRect(pad, pr, pr, stroke)
        text.color = 0x668FA4E0; text.textSize = u * 0.34f
        c.drawText("drag to point · tap to click", pad.centerX(), pad.centerY() + u * 0.12f, text)
        paint.shader = LinearGradient(0f, button.top, 0f, button.bottom,
            if (buttonDown) 0xFF2E9A3A.toInt() else 0xFF52CC5E.toInt(), 0xFF237A2E.toInt(), Shader.TileMode.CLAMP)
        c.drawRoundRect(button, pr, pr, paint)
        paint.shader = null
        text.color = 0xFFFFFFFF.toInt(); text.textSize = u * 0.42f
        c.drawText("click", button.centerX(), button.centerY() + u * 0.15f, text)
    }

    private fun darker(c: Int): Int {
        val r = (Color.red(c) * 0.78f).toInt(); val g = (Color.green(c) * 0.78f).toInt(); val b = (Color.blue(c) * 0.78f).toInt()
        return Color.rgb(r, g, b)
    }

    private fun keyAt(x: Float, y: Float): Key? = keys.firstOrNull { k ->
        x >= k.rect.left - u * 0.05f && x <= k.rect.right + u * 0.05f && y >= k.rect.top - u * 0.05f && y <= k.rect.bottom + u * 0.05f
    }

    private fun press(k: Key) {
        k.down = true
        if (k.code == SHIFT) { shiftLatched = !shiftLatched; if (shiftLatched) onKey?.invoke(SHIFT, true) else onKey?.invoke(SHIFT, false); invalidate(); return }
        onKey?.invoke(k.code, true)
        invalidate()
    }

    private fun release(k: Key) {
        k.down = false
        if (k.code != SHIFT) {
            onKey?.invoke(k.code, false)
            if (shiftLatched) { shiftLatched = false; onKey?.invoke(SHIFT, false) }
        }
        invalidate()
    }

    private fun setButton(on: Boolean) {
        if (on == buttonDown) return
        buttonDown = on
        onMouseButtons?.invoke(if (on) 1 else 0)
        invalidate()
    }

    @SuppressLint("ClickableViewAccessibility")
    override fun onTouchEvent(e: MotionEvent): Boolean {
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN, MotionEvent.ACTION_POINTER_DOWN -> {
                val i = e.actionIndex
                val id = e.getPointerId(i)
                val x = e.getX(i); val y = e.getY(i)
                if (e.actionMasked == MotionEvent.ACTION_DOWN && hypot(x - menuDot.x, y - menuDot.y) < menuR * 2.4f) { onMenu?.invoke(); return true }
                if (button.contains(x, y)) {
                    performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                    buttonId = id; setButton(true); return true
                }
                if (pad.contains(x, y) && padId < 0) {
                    padId = id; padX = x; padY = y; padMoved = false; padDownAt = e.eventTime; return true
                }
                val k = keyAt(x, y) ?: return true
                performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                keyPointers[id] = k
                press(k)
            }
            MotionEvent.ACTION_MOVE -> {
                if (padId >= 0) {
                    val i = e.findPointerIndex(padId)
                    if (i >= 0) {
                        val dx = e.getX(i) - padX; val dy = e.getY(i) - padY
                        if (!padMoved && hypot(dx, dy) > u * 0.15f) padMoved = true
                        if (padMoved) {
                            // the pad's width crosses the whole 320-pixel picture
                            val s = 320f / pad.width() * 1.2f
                            onMouseMove?.invoke(dx * s, dy * s)
                            padX = e.getX(i); padY = e.getY(i)
                        }
                    }
                }
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_POINTER_UP -> {
                val id = e.getPointerId(e.actionIndex)
                if (id == buttonId) { buttonId = -1; setButton(false); return true }
                if (id == padId) {
                    padId = -1
                    if (!padMoved && e.eventTime - padDownAt < 400) {
                        // a tap: click
                        setButton(true)
                        postDelayed({ if (buttonId < 0) setButton(false) }, 90)
                    }
                    return true
                }
                keyPointers.remove(id)?.let { release(it) }
            }
            MotionEvent.ACTION_CANCEL -> {
                keyPointers.values.forEach { release(it) }; keyPointers.clear()
                padId = -1; buttonId = -1; setButton(false)
            }
        }
        return true
    }
}
