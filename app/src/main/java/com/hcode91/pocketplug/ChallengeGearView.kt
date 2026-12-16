package com.hcode91.pocketplug

import android.content.Context
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.View
import kotlin.math.min

/** Input bits for the Challenge Gear core (see cores/chalgear/chalgear.h). */
object CgBits {
    const val UP = 1 shl 0; const val DOWN = 1 shl 1; const val LEFT = 1 shl 2; const val RIGHT = 1 shl 3
    const val OK = 1 shl 4; const val BACK = 1 shl 5; const val MENU = 1 shl 6; const val AC = 1 shl 7
    const val POWER = 1 shl 8
    fun digit(n: Int) = 1 shl (9 + n)
    const val DOT = 1 shl 19; const val EQUALS = 1 shl 20
    const val PLUS = 1 shl 21; const val MINUS = 1 shl 22; const val TIMES = 1 shl 23; const val DIVIDE = 1 shl 24
    const val RESET = 1 shl 25

    fun keyBit(code: Int): Int = when (code) {
        KeyEvent.KEYCODE_DPAD_UP -> UP
        KeyEvent.KEYCODE_DPAD_DOWN -> DOWN
        KeyEvent.KEYCODE_DPAD_LEFT -> LEFT
        KeyEvent.KEYCODE_DPAD_RIGHT -> RIGHT
        KeyEvent.KEYCODE_ENTER, KeyEvent.KEYCODE_NUMPAD_ENTER, KeyEvent.KEYCODE_BUTTON_A, KeyEvent.KEYCODE_SPACE -> OK
        KeyEvent.KEYCODE_DEL, KeyEvent.KEYCODE_BUTTON_B, KeyEvent.KEYCODE_ESCAPE -> BACK
        KeyEvent.KEYCODE_BUTTON_START, KeyEvent.KEYCODE_M, KeyEvent.KEYCODE_TAB -> MENU
        KeyEvent.KEYCODE_BUTTON_Y, KeyEvent.KEYCODE_FORWARD_DEL -> AC
        KeyEvent.KEYCODE_BUTTON_SELECT, KeyEvent.KEYCODE_P -> POWER
        in KeyEvent.KEYCODE_0..KeyEvent.KEYCODE_9 -> digit(code - KeyEvent.KEYCODE_0)
        in KeyEvent.KEYCODE_NUMPAD_0..KeyEvent.KEYCODE_NUMPAD_9 -> digit(code - KeyEvent.KEYCODE_NUMPAD_0)
        KeyEvent.KEYCODE_PERIOD, KeyEvent.KEYCODE_NUMPAD_DOT -> DOT
        KeyEvent.KEYCODE_EQUALS, KeyEvent.KEYCODE_NUMPAD_EQUALS -> EQUALS
        KeyEvent.KEYCODE_PLUS, KeyEvent.KEYCODE_NUMPAD_ADD -> PLUS
        KeyEvent.KEYCODE_MINUS, KeyEvent.KEYCODE_NUMPAD_SUBTRACT -> MINUS
        KeyEvent.KEYCODE_STAR, KeyEvent.KEYCODE_NUMPAD_MULTIPLY -> TIMES
        KeyEvent.KEYCODE_SLASH, KeyEvent.KEYCODE_NUMPAD_DIVIDE -> DIVIDE
        else -> 0
    }
}

/**
 * The learning handheld's keypad, laid out as on the real one: OK at both top corners with
 * ON / OFF, MENU, AC and CE (back) between them, the + - x / row, the cross keys on the left and
 * the calculator digits on the right, and the RESET pinhole. A GRADE switch under the screen picks
 * the 5th- or 4th-grade firmware (both are in the set).
 */
class ChallengeGearPadView(ctx: Context) : View(ctx) {
    var onInput: ((Int) -> Unit)? = null
    var onGrade: ((Int) -> Unit)? = null
    var externalMask = 0
        set(v) { field = v; postInvalidate() }
    var grade4 = false
        set(v) { field = v; postInvalidate() }

    private class Key(val bit: Int, val label: String, val color: Int, val round: Boolean = false) { val r = RectF() }
    private val keys = mutableListOf<Key>()
    private val body = RectF(); private val gradeR = RectF()
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    private val t = Paint(Paint.ANTI_ALIAS_FLAG).apply { textAlign = Paint.Align.CENTER; isFakeBoldText = true }
    private val down = HashMap<Int, Int>()
    private var mask = 0

    private val yellow = 0xFFF4CF3A.toInt(); private val orange = 0xFFF08A2C.toInt()
    private val blue = 0xFF3F7FD8.toInt(); private val grey = 0xFFD8D8E0.toInt()

    init {
        keys += Key(CgBits.OK, "OK", yellow); keys += Key(CgBits.POWER, "ON/OFF", grey)
        keys += Key(CgBits.MENU, "MENU", yellow); keys += Key(CgBits.AC, "AC", yellow)
        keys += Key(CgBits.BACK, "CE", yellow); keys += Key(CgBits.OK, "OK", yellow)
        keys += Key(CgBits.PLUS, "+", orange); keys += Key(CgBits.MINUS, "−", orange)
        keys += Key(CgBits.TIMES, "×", orange); keys += Key(CgBits.DIVIDE, "÷", orange)
        keys += Key(CgBits.UP, "▲", blue, true); keys += Key(CgBits.LEFT, "◀", blue, true)
        keys += Key(CgBits.RIGHT, "▶", blue, true); keys += Key(CgBits.DOWN, "▼", blue, true)
        for (d in listOf(7, 8, 9, 4, 5, 6, 1, 2, 3)) keys += Key(CgBits.digit(d), "$d", orange)
        keys += Key(CgBits.digit(0), "0", orange); keys += Key(CgBits.DOT, ".", orange); keys += Key(CgBits.EQUALS, "=", orange)
        keys += Key(CgBits.RESET, "RESET", 0xFF606068.toInt(), true)
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        val bw = min(w * 0.97f, h * 1.15f)
        body.set((w - bw) / 2, h * 0.02f, (w + bw) / 2, h * 0.98f)
        val bh = body.height()
        val l = body.left; val tp = body.top
        fun at(i: Int, cx: Float, cy: Float, kw: Float, kh: Float) { keys[i].r.set(cx - kw / 2, cy - kh / 2, cx + kw / 2, cy + kh / 2) }
        gradeR.set(l + bw * 0.36f, tp + bh * 0.02f, l + bw * 0.64f, tp + bh * 0.1f)
        // top row: OK, ON/OFF, MENU, AC, CE, OK
        val topY = tp + bh * 0.2f; val kw = bw * 0.14f; val kh = bh * 0.1f
        for (i in 0 until 6) at(i, l + bw * (0.09f + i * 0.164f), topY, kw, kh)
        // + - x /
        val opY = tp + bh * 0.34f
        for (i in 0 until 4) at(6 + i, l + bw * (0.43f + i * 0.155f), opY, kw, kh)
        // cross keys
        val cx = l + bw * 0.2f; val cy = tp + bh * 0.63f; val d = bw * 0.12f; val r = bw * 0.065f
        at(10, cx, cy - d, r * 2, r * 2); at(11, cx - d, cy, r * 2, r * 2); at(12, cx + d, cy, r * 2, r * 2); at(13, cx, cy + d, r * 2, r * 2)
        // digits 7 8 9 / 4 5 6 / 1 2 3 / 0 . =
        for (i in 0 until 12) at(14 + i, l + bw * (0.52f + (i % 3) * 0.17f), tp + bh * (0.48f + (i / 3) * 0.13f), kw, kh)
        // the reset pinhole
        at(26, l + bw * 0.12f, tp + bh * 0.9f, bw * 0.05f, bw * 0.05f)
    }

    override fun onDraw(c: Canvas) {
        c.drawColor(0xFF1C1430.toInt())
        p.shader = LinearGradient(0f, body.top, 0f, body.bottom, intArrayOf(0xFF8A62C8.toInt(), 0xFF6A44A8.toInt()), null, Shader.TileMode.CLAMP)
        c.drawRoundRect(body, body.width() * 0.06f, body.width() * 0.06f, p); p.shader = null
        val lit = mask or externalMask
        // grade switch
        p.color = 0xFF2A1E44.toInt(); c.drawRoundRect(gradeR, gradeR.height() / 2, gradeR.height() / 2, p)
        val half = gradeR.width() / 2
        p.color = 0xFFF4CF3A.toInt()
        val knob = if (grade4) RectF(gradeR.left + half, gradeR.top, gradeR.right, gradeR.bottom) else RectF(gradeR.left, gradeR.top, gradeR.left + half, gradeR.bottom)
        c.drawRoundRect(knob, gradeR.height() / 2, gradeR.height() / 2, p)
        t.textSize = gradeR.height() * 0.5f
        t.color = if (grade4) 0xFFEEEEEE.toInt() else 0xFF2A1E44.toInt(); c.drawText("5th", gradeR.left + half / 2, gradeR.centerY() + t.textSize * 0.35f, t)
        t.color = if (grade4) 0xFF2A1E44.toInt() else 0xFFEEEEEE.toInt(); c.drawText("4th", gradeR.right - half / 2, gradeR.centerY() + t.textSize * 0.35f, t)
        t.color = 0xFFE8E0F8.toInt(); t.textSize = gradeR.height() * 0.42f
        c.drawText("GRADE", gradeR.centerX(), gradeR.bottom + t.textSize * 1.2f, t)
        for (k in keys) {
            val on = lit and k.bit != 0
            p.color = if (on) darker(k.color) else k.color
            if (k.round) c.drawOval(k.r, p) else c.drawRoundRect(k.r, k.r.height() * 0.3f, k.r.height() * 0.3f, p)
            t.color = if (k.color == 0xFF606068.toInt()) 0xFFE8E0F8.toInt() else if (k.color == blue) 0xFFFFFFFF.toInt() else 0xFF2A1E44.toInt()
            val big = k.label.length <= 2
            t.textSize = k.r.height() * (if (big) 0.55f else 0.3f)
            if (k.bit == CgBits.RESET) { t.textSize = k.r.height() * 0.55f; c.drawText(k.label, k.r.centerX(), k.r.bottom + t.textSize * 1.2f, t.apply { color = 0xFFE8E0F8.toInt() }) }
            else c.drawText(k.label, k.r.centerX(), k.r.centerY() + t.textSize * 0.36f, t)
        }
    }

    private fun darker(col: Int): Int {
        val r = (col shr 16 and 0xff) * 3 / 5; val g = (col shr 8 and 0xff) * 3 / 5; val b = (col and 0xff) * 3 / 5
        return (0xFF shl 24) or (r shl 16) or (g shl 8) or b
    }

    private fun hit(x: Float, y: Float): Int {
        for (k in keys) {
            val r = RectF(k.r); r.inset(-k.r.width() * 0.08f, -k.r.height() * 0.12f)
            if (r.contains(x, y)) return k.bit
        }
        return 0
    }

    override fun onTouchEvent(e: MotionEvent): Boolean {
        val i = e.actionIndex
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN, MotionEvent.ACTION_POINTER_DOWN -> {
                if (gradeR.contains(e.getX(i), e.getY(i))) {
                    grade4 = !grade4
                    onGrade?.invoke(if (grade4) 1 else 0)
                    return true
                }
                down[e.getPointerId(i)] = hit(e.getX(i), e.getY(i))
            }
            MotionEvent.ACTION_MOVE -> for (j in 0 until e.pointerCount) {
                val id = e.getPointerId(j)
                if (down.containsKey(id)) down[id] = hit(e.getX(j), e.getY(j))
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_POINTER_UP -> down.remove(e.getPointerId(i))
            MotionEvent.ACTION_CANCEL -> down.clear()
        }
        val m = down.values.fold(0) { a, b -> a or b }
        if (m != mask) {
            if (m and mask.inv() != 0) performHapticFeedback(android.view.HapticFeedbackConstants.VIRTUAL_KEY)
            mask = m; onInput?.invoke(m); invalidate()
        }
        return true
    }
}
