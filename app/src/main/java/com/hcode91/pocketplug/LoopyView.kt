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

/** Button bits for the Casio Loopy core (see cores/loopy/loopy.h). */
object LpBits {
    const val UP = 1 shl 0; const val DOWN = 1 shl 1; const val LEFT = 1 shl 2; const val RIGHT = 1 shl 3
    const val A = 1 shl 4; const val B = 1 shl 5; const val C = 1 shl 6; const val D = 1 shl 7
    const val L1 = 1 shl 8; const val R1 = 1 shl 9; const val START = 1 shl 10

    fun keyBit(code: Int): Int = when (code) {
        KeyEvent.KEYCODE_DPAD_UP, KeyEvent.KEYCODE_W -> UP
        KeyEvent.KEYCODE_DPAD_DOWN, KeyEvent.KEYCODE_S -> DOWN
        KeyEvent.KEYCODE_DPAD_LEFT, KeyEvent.KEYCODE_A -> LEFT
        KeyEvent.KEYCODE_DPAD_RIGHT, KeyEvent.KEYCODE_D -> RIGHT
        KeyEvent.KEYCODE_BUTTON_A, KeyEvent.KEYCODE_SPACE, KeyEvent.KEYCODE_K -> A
        KeyEvent.KEYCODE_BUTTON_B, KeyEvent.KEYCODE_C, KeyEvent.KEYCODE_L -> B
        KeyEvent.KEYCODE_BUTTON_X, KeyEvent.KEYCODE_F, KeyEvent.KEYCODE_J -> C
        KeyEvent.KEYCODE_BUTTON_Y, KeyEvent.KEYCODE_V, KeyEvent.KEYCODE_I -> D
        KeyEvent.KEYCODE_BUTTON_L1, KeyEvent.KEYCODE_Q -> L1
        KeyEvent.KEYCODE_BUTTON_R1, KeyEvent.KEYCODE_E -> R1
        KeyEvent.KEYCODE_BUTTON_START, KeyEvent.KEYCODE_ENTER, KeyEvent.KEYCODE_TAB -> START
        else -> 0
    }
}

/**
 * The Loopy pad: a pale pink pad with the cross key on the left, START in the middle, the four
 * round A / B / C / D keys in a diamond on the right (A at the bottom, B right, C left, D top) and
 * the L and R keys along the top edge.
 */
class LoopyPadView(ctx: Context) : View(ctx) {
    var onInput: ((Int) -> Unit)? = null
    var externalMask = 0
        set(v) { field = v; postInvalidate() }

    private class Key(val bit: Int, val color: Int, val label: String) { var x = 0f; var y = 0f; var r = 0f }
    private val faceKeys = listOf(
        Key(LpBits.A, 0xFFEE5C8A.toInt(), "A"), Key(LpBits.B, 0xFF5CB8EE.toInt(), "B"),
        Key(LpBits.C, 0xFFF2C440.toInt(), "C"), Key(LpBits.D, 0xFF62C878.toInt(), "D"),
    )
    private val body = RectF(); private val cross = RectF()
    private val lKey = RectF(); private val rKey = RectF(); private val start = RectF()
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    private val t = Paint(Paint.ANTI_ALIAS_FLAG).apply { textAlign = Paint.Align.CENTER; isFakeBoldText = true }
    private val down = HashMap<Int, Int>()
    private var mask = 0

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        val bw = min(w * 0.96f, h * 2.2f)
        body.set((w - bw) / 2, h * 0.16f, (w + bw) / 2, h * 0.94f)
        val bh = body.height()
        val cs = bh * 0.56f
        val ccx = body.left + bw * 0.24f; val ccy = body.top + bh * 0.52f
        cross.set(ccx - cs / 2, ccy - cs / 2, ccx + cs / 2, ccy + cs / 2)
        val fcx = body.left + bw * 0.76f; val fcy = body.top + bh * 0.52f
        val d = bh * 0.2f; val r = bh * 0.1f
        val pos = listOf(0f to d, d to 0f, -d to 0f, 0f to -d)
        for (k in 0 until 4) { faceKeys[k].x = fcx + pos[k].first; faceKeys[k].y = fcy + pos[k].second; faceKeys[k].r = r }
        lKey.set(body.left + bw * 0.08f, h * 0.02f, body.left + bw * 0.36f, body.top + bh * 0.08f)
        rKey.set(body.right - bw * 0.36f, h * 0.02f, body.right - bw * 0.08f, body.top + bh * 0.08f)
        start.set(body.centerX() - bw * 0.07f, body.top + bh * 0.62f, body.centerX() + bw * 0.07f, body.top + bh * 0.74f)
    }

    override fun onDraw(c: Canvas) {
        c.drawColor(0xFF1A1418.toInt())
        val lit = mask or externalMask
        // L / R keys behind the top edge
        for ((rr, bit, label) in listOf(Triple(lKey, LpBits.L1, "L"), Triple(rKey, LpBits.R1, "R"))) {
            p.color = if (lit and bit != 0) 0xFFFFFFFF.toInt() else 0xFFD8CCD4.toInt()
            c.drawRoundRect(rr, rr.height() * 0.4f, rr.height() * 0.4f, p)
            t.color = 0xFF6A5060.toInt(); t.textSize = rr.height() * 0.5f
            c.drawText(label, rr.centerX(), rr.centerY() + t.textSize * 0.1f, t)
        }
        val rad = body.height() * 0.34f
        p.color = 0x55000000
        c.drawRoundRect(RectF(body.left, body.top + body.height() * 0.05f, body.right, body.bottom + body.height() * 0.04f), rad, rad, p)
        p.shader = LinearGradient(0f, body.top, 0f, body.bottom, 0xFFFBE4EE.toInt(), 0xFFEAC2D4.toInt(), Shader.TileMode.CLAMP)
        c.drawRoundRect(body, rad, rad, p)
        p.shader = null
        // the cross key
        val cs = cross.width(); val arm = cs / 3f
        p.color = 0xFF3A3038.toInt()
        c.drawRoundRect(RectF(cross.left, cross.centerY() - arm / 2, cross.right, cross.centerY() + arm / 2), arm * 0.2f, arm * 0.2f, p)
        c.drawRoundRect(RectF(cross.centerX() - arm / 2, cross.top, cross.centerX() + arm / 2, cross.bottom), arm * 0.2f, arm * 0.2f, p)
        p.color = 0x66FFFFFF
        val dirs = listOf(LpBits.UP to (0f to -1f), LpBits.DOWN to (0f to 1f), LpBits.LEFT to (-1f to 0f), LpBits.RIGHT to (1f to 0f))
        for ((bit, v) in dirs) if (lit and bit != 0)
            c.drawCircle(cross.centerX() + v.first * arm, cross.centerY() + v.second * arm, arm * 0.35f, p)
        // START
        p.color = if (lit and LpBits.START != 0) 0xFFFFFFFF.toInt() else 0xFF9A8090.toInt()
        c.drawRoundRect(start, start.height() * 0.5f, start.height() * 0.5f, p)
        t.color = 0xFF6A5060.toInt(); t.textSize = start.height() * 0.55f
        c.drawText("START", start.centerX(), start.bottom + t.textSize * 1.2f, t)
        // A / B / C / D
        for (k in faceKeys) {
            val on = lit and k.bit != 0
            p.color = 0x44000000; c.drawCircle(k.x, k.y + k.r * 0.14f, k.r, p)
            p.shader = RadialGradient(k.x - k.r * 0.3f, k.y - k.r * 0.35f, k.r * 1.4f,
                if (on) 0xFFFFFFFF.toInt() else lighten(k.color), if (on) lighten(k.color) else k.color, Shader.TileMode.CLAMP)
            c.drawCircle(k.x, k.y, k.r, p)
            p.shader = null
            t.color = 0xFFFFFFFF.toInt(); t.textSize = k.r * 0.9f
            c.drawText(k.label, k.x, k.y + t.textSize * 0.35f, t)
        }
    }

    private fun lighten(c: Int): Int {
        val r = min(255, ((c shr 16) and 255) + 60); val g = min(255, ((c shr 8) and 255) + 60); val b = min(255, (c and 255) + 60)
        return (0xFF shl 24) or (r shl 16) or (g shl 8) or b
    }

    private fun hit(x: Float, y: Float): Int {
        // the cross key: a direction (and diagonals) by where the finger is from its centre
        val big = RectF(cross).apply { inset(-cross.width() * 0.15f, -cross.height() * 0.15f) }
        if (big.contains(x, y)) {
            val dx = (x - cross.centerX()) / (cross.width() / 2); val dy = (y - cross.centerY()) / (cross.height() / 2)
            var m = 0
            if (abs(dx) > 0.25f) m = m or (if (dx < 0) LpBits.LEFT else LpBits.RIGHT)
            if (abs(dy) > 0.25f) m = m or (if (dy < 0) LpBits.UP else LpBits.DOWN)
            return m
        }
        if (RectF(lKey).apply { inset(0f, -lKey.height()) }.contains(x, y)) return LpBits.L1
        if (RectF(rKey).apply { inset(0f, -rKey.height()) }.contains(x, y)) return LpBits.R1
        if (RectF(start).apply { inset(-start.width() * 0.3f, -start.height()) }.contains(x, y)) return LpBits.START
        var best = 0; var bestD = Float.MAX_VALUE
        for (k in faceKeys) {
            val d = hypot(x - k.x, y - k.y)
            if (d < k.r * 1.5f && d < bestD) { bestD = d; best = k.bit }
        }
        return best
    }

    private fun publish() {
        val m = down.values.fold(0) { a, b -> a or b }
        if (m != mask) { mask = m; onInput?.invoke(m); invalidate() }
    }

    override fun onTouchEvent(e: MotionEvent): Boolean {
        val i = e.actionIndex
        val id = e.getPointerId(i)
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN, MotionEvent.ACTION_POINTER_DOWN -> { down[id] = hit(e.getX(i), e.getY(i)); publish() }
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
}

/**
 * The console as a strip above the pad: the pink-and-white Loopy with the cartridge slot on top,
 * the sticker printer's outlet on the front and its RESET and POWER keys.
 */
class LoopyConsoleView(ctx: Context) : View(ctx) {
    var onReset: (() -> Unit)? = null
    var onPower: (() -> Unit)? = null
    private val body = RectF(); private val slot = RectF(); private val outlet = RectF()
    private val reset = RectF(); private val power = RectF()
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    private val t = Paint(Paint.ANTI_ALIAS_FLAG).apply { textAlign = Paint.Align.CENTER; color = 0xFF8A6478.toInt(); isFakeBoldText = true }
    private var pressed = 0

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        val bw = min(w * 0.96f, h * 4.2f)
        body.set((w - bw) / 2, h * 0.08f, (w + bw) / 2, h * 0.94f)
        val bh = body.height()
        slot.set(body.left + bw * 0.3f, body.top + bh * 0.12f, body.left + bw * 0.7f, body.top + bh * 0.3f)
        outlet.set(body.left + bw * 0.32f, body.top + bh * 0.62f, body.left + bw * 0.68f, body.top + bh * 0.72f)
        val kw = bw * 0.09f; val kh = bh * 0.16f
        reset.set(body.left + bw * 0.07f, body.top + bh * 0.4f, body.left + bw * 0.07f + kw, body.top + bh * 0.4f + kh)
        power.set(body.right - bw * 0.07f - kw, body.top + bh * 0.4f, body.right - bw * 0.07f, body.top + bh * 0.4f + kh)
        t.textSize = kh * 0.5f
    }

    override fun onDraw(c: Canvas) {
        c.drawColor(0xFF1A1418.toInt())
        val rad = body.height() * 0.2f
        p.shader = LinearGradient(0f, body.top, 0f, body.bottom, 0xFFFDF2F6.toInt(), 0xFFE6C8D6.toInt(), Shader.TileMode.CLAMP)
        c.drawRoundRect(body, rad, rad, p)
        p.shader = null
        // pink top band and the cartridge slot
        p.color = 0xFFF0A8C4.toInt()
        c.drawRoundRect(RectF(body.left, body.top, body.right, body.top + body.height() * 0.38f), rad, rad, p)
        p.color = 0xFF4A3442.toInt(); c.drawRoundRect(slot, slot.height() * 0.3f, slot.height() * 0.3f, p)
        // the sticker outlet
        p.color = 0xFF2E2028.toInt(); c.drawRoundRect(outlet, outlet.height() * 0.4f, outlet.height() * 0.4f, p)
        t.textSize = outlet.height() * 0.9f; c.drawText("SEAL", outlet.centerX(), outlet.bottom + t.textSize * 1.1f, t)
        t.textSize = reset.height() * 0.5f
        for ((r, label, bit) in listOf(Triple(reset, "RESET", 1), Triple(power, "POWER", 2))) {
            p.color = if (pressed and bit != 0) 0xFFFFE0EC.toInt() else 0xFFE88AAE.toInt()
            c.drawRoundRect(r, r.height() * 0.3f, r.height() * 0.3f, p)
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
