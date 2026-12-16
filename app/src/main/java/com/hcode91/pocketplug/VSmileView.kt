package com.hcode91.pocketplug

import android.content.Context
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.View
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.min

/** Button bits for the V.Smile family core (see cores/vdream/vdream.h). */
object VsBits {
    const val UP = 1 shl 0; const val DOWN = 1 shl 1; const val LEFT = 1 shl 2; const val RIGHT = 1 shl 3
    const val RED = 1 shl 4; const val YELLOW = 1 shl 5; const val BLUE = 1 shl 6; const val GREEN = 1 shl 7
    const val ENTER = 1 shl 8; const val HELP = 1 shl 9; const val EXIT = 1 shl 10; const val ABC = 1 shl 11

    // V.Smile Baby
    const val B_YELLOW = 1 shl 0; const val B_BLUE = 1 shl 1; const val B_ORANGE = 1 shl 2; const val B_GREEN = 1 shl 3
    const val B_RED = 1 shl 4; const val B_CLOUD = 1 shl 5; const val B_BALL = 1 shl 6; const val B_EXIT = 1 shl 7
    const val B_MODE1 = 1 shl 8; const val B_MODE2 = 1 shl 9; const val B_MODE3 = 1 shl 10

    fun keyBit(code: Int): Int = when (code) {
        KeyEvent.KEYCODE_DPAD_UP, KeyEvent.KEYCODE_W -> UP
        KeyEvent.KEYCODE_DPAD_DOWN, KeyEvent.KEYCODE_S -> DOWN
        KeyEvent.KEYCODE_DPAD_LEFT, KeyEvent.KEYCODE_A -> LEFT
        KeyEvent.KEYCODE_DPAD_RIGHT, KeyEvent.KEYCODE_D -> RIGHT
        KeyEvent.KEYCODE_BUTTON_A, KeyEvent.KEYCODE_SPACE, KeyEvent.KEYCODE_ENTER -> ENTER
        KeyEvent.KEYCODE_BUTTON_B, KeyEvent.KEYCODE_BACK, KeyEvent.KEYCODE_ESCAPE -> EXIT
        KeyEvent.KEYCODE_BUTTON_Y, KeyEvent.KEYCODE_H -> HELP
        KeyEvent.KEYCODE_BUTTON_X, KeyEvent.KEYCODE_TAB -> ABC
        KeyEvent.KEYCODE_BUTTON_L1, KeyEvent.KEYCODE_1 -> RED
        KeyEvent.KEYCODE_BUTTON_L2, KeyEvent.KEYCODE_2 -> YELLOW
        KeyEvent.KEYCODE_BUTTON_R2, KeyEvent.KEYCODE_3 -> BLUE
        KeyEvent.KEYCODE_BUTTON_R1, KeyEvent.KEYCODE_4 -> GREEN
        else -> 0
    }

    fun babyKeyBit(code: Int): Int = when (code) {
        KeyEvent.KEYCODE_1, KeyEvent.KEYCODE_DPAD_LEFT -> B_YELLOW
        KeyEvent.KEYCODE_2, KeyEvent.KEYCODE_DPAD_UP -> B_BLUE
        KeyEvent.KEYCODE_3, KeyEvent.KEYCODE_BUTTON_A -> B_ORANGE
        KeyEvent.KEYCODE_4, KeyEvent.KEYCODE_DPAD_DOWN -> B_GREEN
        KeyEvent.KEYCODE_5, KeyEvent.KEYCODE_DPAD_RIGHT -> B_RED
        KeyEvent.KEYCODE_BUTTON_L1, KeyEvent.KEYCODE_C -> B_CLOUD
        KeyEvent.KEYCODE_BUTTON_R1, KeyEvent.KEYCODE_V -> B_BALL
        KeyEvent.KEYCODE_BUTTON_B, KeyEvent.KEYCODE_BACK, KeyEvent.KEYCODE_ESCAPE -> B_EXIT
        else -> 0
    }
}

/** Shared touch handling: each finger maps to a mask; the union is published. */
abstract class MultiTouchPad(ctx: Context) : View(ctx) {
    var onInput: ((Int) -> Unit)? = null
    var externalMask = 0
        set(v) { field = v; postInvalidate() }
    private val down = HashMap<Int, Int>()
    protected var mask = 0
        private set
    /** Bits held regardless of fingers (a switch's position). */
    protected open val latched: Int get() = 0

    abstract fun hit(x: Float, y: Float): Int
    /** A tap on something that isn't a held button (a switch); true when handled. */
    open fun tap(x: Float, y: Float): Boolean = false

    protected fun publish() {
        val m = down.values.fold(0) { a, b -> a or b } or latched
        if (m != mask) { mask = m; onInput?.invoke(m) }
        invalidate()
    }

    override fun onTouchEvent(e: MotionEvent): Boolean {
        val i = e.actionIndex
        val id = e.getPointerId(i)
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN, MotionEvent.ACTION_POINTER_DOWN -> {
                if (tap(e.getX(i), e.getY(i))) { publish(); return true }
                down[id] = hit(e.getX(i), e.getY(i)); publish()
            }
            MotionEvent.ACTION_MOVE -> {
                for (k in 0 until e.pointerCount) {
                    val pid = e.getPointerId(k)
                    if (down.containsKey(pid)) down[pid] = hit(e.getX(k), e.getY(k))
                }
                publish()
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_POINTER_UP, MotionEvent.ACTION_CANCEL -> {
                down.remove(id)
                if (e.actionMasked == MotionEvent.ACTION_CANCEL) down.clear()
                publish()
            }
        }
        return true
    }

    protected fun glossy(c: Canvas, p: Paint, x: Float, y: Float, r: Float, color: Int, on: Boolean) {
        p.color = 0x44000000; c.drawCircle(x, y + r * 0.12f, r, p)
        val hi = lighten(color, if (on) 120 else 50)
        p.shader = RadialGradient(x - r * 0.3f, y - r * 0.35f, r * 1.4f, hi, if (on) lighten(color, 40) else color, Shader.TileMode.CLAMP)
        c.drawCircle(x, y, r, p)
        p.shader = null
    }

    protected fun lighten(c: Int, by: Int): Int {
        val r = min(255, ((c shr 16) and 255) + by); val g = min(255, ((c shr 8) and 255) + by); val b = min(255, (c and 255) + by)
        return (0xFF shl 24) or (r shl 16) or (g shl 8) or b
    }
}

/**
 * The V.Smile joystick controller: a blue-and-yellow pad with the big stick on the left, the
 * four coloured keys in a row across the top (red, yellow, blue, green), the round ENTER key on
 * the right and the small HELP, EXIT and ABC keys under it.
 */
class VSmilePadView(ctx: Context) : MultiTouchPad(ctx) {
    private val body = RectF(); private var sx = 0f; private var sy = 0f; private var sr = 0f
    private class Key(val bit: Int, val color: Int, val label: String) { var x = 0f; var y = 0f; var r = 0f }
    private val colours = listOf(
        Key(VsBits.RED, 0xFFE0352E.toInt(), ""), Key(VsBits.YELLOW, 0xFFF4C81E.toInt(), ""),
        Key(VsBits.BLUE, 0xFF2E7CE0.toInt(), ""), Key(VsBits.GREEN, 0xFF3CB44A.toInt(), ""),
    )
    private val enter = Key(VsBits.ENTER, 0xFFF07A1E.toInt(), "ENTER")
    private val small = listOf(
        Key(VsBits.HELP, 0xFF4FA8E8.toInt(), "HELP"), Key(VsBits.EXIT, 0xFF4FA8E8.toInt(), "EXIT"),
        Key(VsBits.ABC, 0xFF4FA8E8.toInt(), "ABC"),
    )
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    private val t = Paint(Paint.ANTI_ALIAS_FLAG).apply { textAlign = Paint.Align.CENTER; isFakeBoldText = true }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        val bw = min(w * 0.96f, h * 2.1f)
        body.set((w - bw) / 2, h * 0.04f, (w + bw) / 2, h * 0.96f)
        val bh = body.height()
        sx = body.left + bw * 0.24f; sy = body.top + bh * 0.58f; sr = bh * 0.3f
        val cy = body.top + bh * 0.16f; val cr = bh * 0.085f
        for (k in colours.indices) { colours[k].x = body.left + bw * (0.38f + 0.08f * k); colours[k].y = cy; colours[k].r = cr }
        enter.x = body.left + bw * 0.76f; enter.y = body.top + bh * 0.5f; enter.r = bh * 0.17f
        for (k in small.indices) { small[k].x = body.left + bw * (0.62f + 0.14f * k); small[k].y = body.top + bh * 0.84f; small[k].r = bh * 0.065f }
    }

    override fun onDraw(c: Canvas) {
        c.drawColor(0xFF0E1A2E.toInt())
        val lit = mask or externalMask
        val rad = body.height() * 0.3f
        p.color = 0x55000000; c.drawRoundRect(RectF(body.left, body.top + 8f, body.right, body.bottom + 8f), rad, rad, p)
        p.shader = LinearGradient(0f, body.top, 0f, body.bottom, 0xFF3C8EE0.toInt(), 0xFF1E5CB0.toInt(), Shader.TileMode.CLAMP)
        c.drawRoundRect(body, rad, rad, p); p.shader = null
        // the yellow band the keys sit on
        p.color = 0xFFF6CC2A.toInt()
        c.drawRoundRect(RectF(body.left + body.width() * 0.33f, body.top + body.height() * 0.05f, body.right - body.width() * 0.04f, body.top + body.height() * 0.27f), 30f, 30f, p)
        // the stick: base ring, then the knob pushed toward the held direction
        p.color = 0xFF163E7A.toInt(); c.drawCircle(sx, sy, sr, p)
        p.color = 0xFF2A5EA8.toInt(); c.drawCircle(sx, sy, sr * 0.82f, p)
        var dx = 0f; var dy = 0f
        if (lit and VsBits.LEFT != 0) dx -= 1f; if (lit and VsBits.RIGHT != 0) dx += 1f
        if (lit and VsBits.UP != 0) dy -= 1f; if (lit and VsBits.DOWN != 0) dy += 1f
        glossy(c, p, sx + dx * sr * 0.35f, sy + dy * sr * 0.35f, sr * 0.45f, 0xFF3CB44A.toInt(), false)
        for (k in colours) glossy(c, p, k.x, k.y, k.r, k.color, lit and k.bit != 0)
        glossy(c, p, enter.x, enter.y, enter.r, enter.color, lit and enter.bit != 0)
        t.color = 0xFFFFFFFF.toInt(); t.textSize = enter.r * 0.42f
        c.drawText(enter.label, enter.x, enter.y + t.textSize * 0.35f, t)
        for (k in small) {
            glossy(c, p, k.x, k.y, k.r, k.color, lit and k.bit != 0)
            t.textSize = k.r * 0.75f; t.color = 0xFFFFFFFF.toInt()
            c.drawText(k.label, k.x, k.y + k.r + t.textSize * 1.1f, t)
        }
    }

    override fun hit(x: Float, y: Float): Int {
        if (hypot(x - sx, y - sy) < sr * 1.25f) {
            val dx = (x - sx) / sr; val dy = (y - sy) / sr
            var m = 0
            if (abs(dx) > 0.3f) m = m or (if (dx < 0) VsBits.LEFT else VsBits.RIGHT)
            if (abs(dy) > 0.3f) m = m or (if (dy < 0) VsBits.UP else VsBits.DOWN)
            return m
        }
        for (k in colours + small + listOf(enter)) if (hypot(x - k.x, y - k.y) < k.r * 1.4f) return k.bit
        return 0
    }
}

/**
 * The V.Smile Baby's pad: a rounded baby-blue board with five big coloured keys across it, the
 * cloud key and the rolling ball key, EXIT, and the three-way mode switch (tap to move it).
 */
class VSmileBabyPadView(ctx: Context) : MultiTouchPad(ctx) {
    private val body = RectF()
    private class Key(val bit: Int, val color: Int) { var x = 0f; var y = 0f; var r = 0f }
    private val keys = listOf(
        Key(VsBits.B_YELLOW, 0xFFF4C81E.toInt()), Key(VsBits.B_BLUE, 0xFF2E7CE0.toInt()),
        Key(VsBits.B_ORANGE, 0xFFF07A1E.toInt()), Key(VsBits.B_GREEN, 0xFF3CB44A.toInt()),
        Key(VsBits.B_RED, 0xFFE0352E.toInt()),
    )
    private val cloud = Key(VsBits.B_CLOUD, 0xFFF2F6FA.toInt())
    private val ball = Key(VsBits.B_BALL, 0xFFB45AD8.toInt())
    private val exit = Key(VsBits.B_EXIT, 0xFF8090A0.toInt())
    private val modeRect = RectF()
    private var mode = 0
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    private val t = Paint(Paint.ANTI_ALIAS_FLAG).apply { textAlign = Paint.Align.CENTER; isFakeBoldText = true; color = 0xFF2A4A6A.toInt() }

    override val latched: Int get() = when (mode) { 0 -> VsBits.B_MODE1; 1 -> VsBits.B_MODE2; else -> VsBits.B_MODE3 }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        val bw = min(w * 0.96f, h * 2.1f)
        body.set((w - bw) / 2, h * 0.04f, (w + bw) / 2, h * 0.96f)
        val bh = body.height()
        val r = min(bw * 0.07f, bh * 0.16f)
        for (k in keys.indices) {
            keys[k].x = body.left + bw * (0.2f + 0.15f * k)
            keys[k].y = body.top + bh * (if (k % 2 == 0) 0.62f else 0.5f)
            keys[k].r = r
        }
        cloud.x = body.left + bw * 0.12f; cloud.y = body.top + bh * 0.22f; cloud.r = bh * 0.11f
        ball.x = body.right - bw * 0.12f; ball.y = body.top + bh * 0.22f; ball.r = bh * 0.11f
        exit.x = body.centerX() + bw * 0.12f; exit.y = body.top + bh * 0.2f; exit.r = bh * 0.07f
        modeRect.set(body.centerX() - bw * 0.2f, body.top + bh * 0.13f, body.centerX() + bw * 0.04f, body.top + bh * 0.27f)
        publish()
    }

    override fun onDraw(c: Canvas) {
        c.drawColor(0xFF0E1A2E.toInt())
        val lit = mask or externalMask
        val rad = body.height() * 0.4f
        p.color = 0x55000000; c.drawRoundRect(RectF(body.left, body.top + 8f, body.right, body.bottom + 8f), rad, rad, p)
        p.shader = LinearGradient(0f, body.top, 0f, body.bottom, 0xFFD8ECFA.toInt(), 0xFF9CCCEE.toInt(), Shader.TileMode.CLAMP)
        c.drawRoundRect(body, rad, rad, p); p.shader = null
        for (k in keys) glossy(c, p, k.x, k.y, k.r, k.color, lit and k.bit != 0)
        glossy(c, p, cloud.x, cloud.y, cloud.r, cloud.color, lit and cloud.bit != 0)
        glossy(c, p, ball.x, ball.y, ball.r, ball.color, lit and ball.bit != 0)
        glossy(c, p, exit.x, exit.y, exit.r, exit.color, lit and exit.bit != 0)
        t.textSize = exit.r * 0.6f
        c.drawText("CLOUD", cloud.x, cloud.y + cloud.r + t.textSize * 1.2f, t)
        c.drawText("BALL", ball.x, ball.y + ball.r + t.textSize * 1.2f, t)
        c.drawText("EXIT", exit.x, exit.y + exit.r + t.textSize * 1.2f, t)
        // the mode switch
        p.color = 0xFF6A8AAA.toInt(); c.drawRoundRect(modeRect, modeRect.height() / 2, modeRect.height() / 2, p)
        val kw = modeRect.width() / 3
        p.color = 0xFFF8FAFC.toInt()
        c.drawRoundRect(RectF(modeRect.left + kw * mode + 4f, modeRect.top + 4f, modeRect.left + kw * (mode + 1) - 4f, modeRect.bottom - 4f), 20f, 20f, p)
        c.drawText("MODE ${mode + 1}", modeRect.centerX(), modeRect.bottom + t.textSize * 1.4f, t)
    }

    override fun tap(x: Float, y: Float): Boolean {
        if (!RectF(modeRect).apply { inset(-20f, -20f) }.contains(x, y)) return false
        mode = (mode + 1) % 3
        return true
    }

    override fun hit(x: Float, y: Float): Int {
        for (k in keys + listOf(cloud, ball, exit)) if (hypot(x - k.x, y - k.y) < k.r * 1.3f) return k.bit
        return 0
    }
}

/**
 * The console as a strip above the pad: the blue-and-yellow V.Smile (or the Baby's white one)
 * with its cartridge slot and the ON and RESET keys.
 */
class VSmileConsoleView(ctx: Context, private val baby: Boolean) : View(ctx) {
    var onReset: (() -> Unit)? = null
    var onPower: (() -> Unit)? = null
    private val body = RectF(); private val slot = RectF(); private val reset = RectF(); private val power = RectF()
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    private val t = Paint(Paint.ANTI_ALIAS_FLAG).apply { textAlign = Paint.Align.CENTER; isFakeBoldText = true }
    private var pressed = 0

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        val bw = min(w * 0.96f, h * 4.2f)
        body.set((w - bw) / 2, h * 0.08f, (w + bw) / 2, h * 0.94f)
        val bh = body.height()
        slot.set(body.left + bw * 0.3f, body.top + bh * 0.18f, body.left + bw * 0.7f, body.top + bh * 0.42f)
        val kw = bw * 0.1f; val kh = bh * 0.2f
        power.set(body.left + bw * 0.08f, body.top + bh * 0.55f, body.left + bw * 0.08f + kw, body.top + bh * 0.55f + kh)
        reset.set(body.right - bw * 0.08f - kw, body.top + bh * 0.55f, body.right - bw * 0.08f, body.top + bh * 0.55f + kh)
        t.textSize = kh * 0.5f
    }

    override fun onDraw(c: Canvas) {
        c.drawColor(0xFF0E1A2E.toInt())
        val rad = body.height() * 0.25f
        p.shader = LinearGradient(0f, body.top, 0f, body.bottom,
            if (baby) 0xFFFAFCFE.toInt() else 0xFF3C8EE0.toInt(), if (baby) 0xFFD6E4F0.toInt() else 0xFF1E5CB0.toInt(), Shader.TileMode.CLAMP)
        c.drawRoundRect(body, rad, rad, p); p.shader = null
        p.color = if (baby) 0xFF9CCCEE.toInt() else 0xFFF6CC2A.toInt()
        c.drawRoundRect(RectF(slot).apply { inset(-slot.width() * 0.08f, -slot.height() * 0.3f) }, rad, rad, p)
        p.color = 0xFF1A2230.toInt(); c.drawRoundRect(slot, slot.height() * 0.3f, slot.height() * 0.3f, p)
        t.color = if (baby) 0xFF2A4A6A.toInt() else 0xFFFFFFFF.toInt()
        for ((r, label, bit) in listOf(Triple(power, "ON / OFF", 2), Triple(reset, "RESET", 1))) {
            p.color = if (pressed and bit != 0) 0xFFFFFFFF.toInt() else 0xFFF07A1E.toInt()
            c.drawRoundRect(r, r.height() * 0.4f, r.height() * 0.4f, p)
            c.drawText(label, r.centerX(), r.bottom + t.textSize * 1.3f, t)
        }
    }

    override fun onTouchEvent(e: MotionEvent): Boolean {
        fun near(r: RectF) = RectF(r).apply { inset(-r.width() * 0.4f, -r.height() * 0.6f) }.contains(e.x, e.y)
        val bit = when { near(reset) -> 1; near(power) -> 2; else -> 0 }
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN -> { pressed = bit; invalidate() }
            MotionEvent.ACTION_UP -> {
                if (bit != 0 && bit == pressed) { if (bit == 1) onReset?.invoke() else onPower?.invoke() }
                pressed = 0; invalidate()
            }
            MotionEvent.ACTION_CANCEL -> { pressed = 0; invalidate() }
        }
        return true
    }
}
