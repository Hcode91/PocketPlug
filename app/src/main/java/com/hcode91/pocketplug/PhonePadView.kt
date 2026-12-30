package com.hcode91.pocketplug

import android.content.Context
import android.graphics.*
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.View
import kotlin.math.abs
import kotlin.math.min

/**
 * The phone-shaped controller of a 2007 life-sim TV game, drawn from a photo with no logo or name: a purple
 * candy-bar handset with a small amber screen at the top (blank here: it isn't emulated), a big gold disc that
 * rocks four ways with a round button in its middle, two silver keys curving round each side of the disc and a
 * white lower band.
 *
 * Sends the plug & play pad's bits (A3dBits): the disc gives the directions, its middle A. Which silver key
 * does what on the real handset isn't known; here the upper left is MENU (START), upper right TIPS (C), lower
 * left DEL (B) and lower right another OK (A), matching what the game's own help text asks for.
 */
class PhonePadView(ctx: Context) : View(ctx) {
    var onInput: ((Int) -> Unit)? = null
    var externalMask = 0
        set(v) { field = v; invalidate() }

    private class Key(val label: String, val bit: Int, val left: Boolean, val upper: Boolean) { val r = RectF() }
    private val keys = listOf(
        Key("MENU", A3dBits.START, true, true), Key("TIPS", A3dBits.C, false, true),
        Key("DEL", A3dBits.B, true, false), Key("OK", A3dBits.A, false, false))
    private val body = RectF()
    private val screen = RectF()
    private var dcx = 0f; private var dcy = 0f; private var dr = 0f
    private var mask = 0
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    private val s = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    private val t = Paint(Paint.ANTI_ALIAS_FLAG).apply { textAlign = Paint.Align.CENTER; typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD) }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        val bh = h * 0.96f
        val bw = min(w * 0.9f, bh * 0.6f)
        body.set((w - bw) / 2, (h - bh) / 2, (w + bw) / 2, (h + bh) / 2)
        screen.set(body.left + bw * 0.2f, body.top + bh * 0.08f, body.right - bw * 0.2f, body.top + bh * 0.33f)
        dcx = body.centerX(); dcy = body.top + bh * 0.58f; dr = bw * 0.27f
        val kw = bw * 0.2f; val kh = bh * 0.085f
        for (k in keys) {
            val x = if (k.left) body.left + bw * 0.04f else body.right - bw * 0.04f - kw
            val y = if (k.upper) dcy - dr * 0.95f else dcy + dr * 0.4f
            k.r.set(x, y, x + kw, y + kh)
        }
    }

    override fun onDraw(c: Canvas) {
        p.color = Color.BLACK     // what the last drawing left (a see-through colour) would dim the first shaded part
        backdrop(c, 0xFF0B0814.toInt())
        val lit = mask or externalMask
        val bw = body.width(); val bh = body.height()
        // handset: purple shell, white lower band
        p.shader = LinearGradient(body.left, 0f, body.right, 0f,
            intArrayOf(0xFF6E1E86.toInt(), 0xFFA33DBE.toInt(), 0xFF7A2492.toInt()), null, Shader.TileMode.CLAMP)
        c.drawRoundRect(body, bw * 0.32f, bw * 0.32f, p)
        p.shader = null
        c.save()
        c.clipRect(body.left, body.top + bh * 0.82f, body.right, body.bottom)
        p.shader = LinearGradient(0f, body.top + bh * 0.82f, 0f, body.bottom, 0xFFF4F2F6.toInt(), 0xFFC9C4D0.toInt(), Shader.TileMode.CLAMP)
        c.drawRoundRect(body, bw * 0.32f, bw * 0.32f, p)
        p.shader = null
        c.restore()
        // screen: silver bezel, amber glass
        p.color = 0xFFB9B6C2.toInt()
        c.drawRoundRect(RectF(screen).apply { inset(-bw * 0.04f, -bw * 0.04f) }, bw * 0.08f, bw * 0.08f, p)
        p.shader = RadialGradient(screen.centerX(), screen.centerY(), screen.width() * 0.7f, 0xFFFFC24A.toInt(), 0xFFD9781A.toInt(), Shader.TileMode.CLAMP)
        c.drawRoundRect(screen, bw * 0.04f, bw * 0.04f, p)
        p.shader = null
        // silver keys
        for (k in keys) {
            val on = (lit and k.bit) != 0
            p.shader = LinearGradient(0f, k.r.top, 0f, k.r.bottom, if (on) 0xFF8E8A98.toInt() else 0xFFF0EEF4.toInt(), 0xFF9C98A6.toInt(), Shader.TileMode.CLAMP)
            c.drawRoundRect(k.r, k.r.height() * 0.5f, k.r.height() * 0.5f, p)
            p.shader = null
            t.textSize = k.r.height() * 0.36f; t.color = 0xFF4A3456.toInt()
            c.drawText(k.label, k.r.centerX(), k.r.centerY() + t.textSize * 0.36f, t)
        }
        // gold disc: rocks four ways, round button in the middle
        p.color = 0xFF54145F.toInt(); c.drawCircle(dcx, dcy, dr * 1.08f, p)
        val dirLit = lit and (A3dBits.UP or A3dBits.DOWN or A3dBits.LEFT or A3dBits.RIGHT)
        var ox = 0f; var oy = 0f
        if ((dirLit and A3dBits.UP) != 0) oy -= dr * 0.05f
        if ((dirLit and A3dBits.DOWN) != 0) oy += dr * 0.05f
        if ((dirLit and A3dBits.LEFT) != 0) ox -= dr * 0.05f
        if ((dirLit and A3dBits.RIGHT) != 0) ox += dr * 0.05f
        p.shader = RadialGradient(dcx - dr * 0.3f + ox, dcy - dr * 0.3f + oy, dr * 1.4f, 0xFFFFD46A.toInt(), 0xFFC8860E.toInt(), Shader.TileMode.CLAMP)
        c.drawCircle(dcx + ox, dcy + oy, dr, p)
        p.shader = null
        s.color = 0x66FFF2C0; s.strokeWidth = dr * 0.03f
        c.drawCircle(dcx + ox, dcy + oy, dr * 0.92f, s)
        // direction marks
        p.color = 0x99A8640A.toInt()
        for (i in 0 until 4) {
            val (ux, uy) = listOf(0f to -1f, 1f to 0f, 0f to 1f, -1f to 0f)[i]
            val px = dcx + ox + ux * dr * 0.72f; val py = dcy + oy + uy * dr * 0.72f
            val path = Path().apply {
                moveTo(px + ux * dr * 0.12f, py + uy * dr * 0.12f)
                lineTo(px - uy * dr * 0.1f, py + ux * dr * 0.1f)
                lineTo(px + uy * dr * 0.1f, py - ux * dr * 0.1f)
                close()
            }
            c.drawPath(path, p)
        }
        val mid = (lit and A3dBits.A) != 0
        p.shader = RadialGradient(dcx + ox - dr * 0.1f, dcy + oy - dr * 0.1f, dr * 0.45f,
            if (mid) 0xFFD99A2A.toInt() else 0xFFFFE08A.toInt(), 0xFFBF7A0C.toInt(), Shader.TileMode.CLAMP)
        c.drawCircle(dcx + ox, dcy + oy, dr * 0.34f, p)
        p.shader = null
    }

    private fun bitsAt(x: Float, y: Float): Int {
        for (k in keys) if (RectF(k.r).apply { inset(-12f, -12f) }.contains(x, y)) return k.bit
        val dx = x - dcx; val dy = y - dcy
        if (dx * dx + dy * dy < dr * dr * 1.3f) {
            if (abs(dx) < dr * 0.36f && abs(dy) < dr * 0.36f) return A3dBits.A
            var m = 0
            if (dy < 0 && abs(dy) > abs(dx) * 0.42f) m = m or A3dBits.UP
            if (dy > 0 && abs(dy) > abs(dx) * 0.42f) m = m or A3dBits.DOWN
            if (dx < 0 && abs(dx) > abs(dy) * 0.42f) m = m or A3dBits.LEFT
            if (dx > 0 && abs(dx) > abs(dy) * 0.42f) m = m or A3dBits.RIGHT
            return m
        }
        return 0
    }

    override fun onTouchEvent(e: MotionEvent): Boolean {
        val up = when (e.actionMasked) {
            MotionEvent.ACTION_UP, MotionEvent.ACTION_POINTER_UP -> e.getPointerId(e.actionIndex)
            MotionEvent.ACTION_CANCEL -> -2
            else -> -1
        }
        var m = 0
        if (up != -2) for (i in 0 until e.pointerCount) if (e.getPointerId(i) != up) m = m or bitsAt(e.getX(i), e.getY(i))
        if (m != mask) {
            if ((m and mask.inv()) != 0) performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
            mask = m
            onInput?.invoke(m)
        }
        invalidate()
        return true
    }
}
