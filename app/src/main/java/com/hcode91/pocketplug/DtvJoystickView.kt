package com.hcode91.pocketplug

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.*
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.View
import kotlin.math.atan2
import kotlin.math.hypot

/**
 * The C64 Direct-to-TV joystick, after the 1980s arcade-style sticks it copied: a square black base
 * with rounded corners, a black shaft with a red ball top on the left, and a big red fire button in
 * each top corner (both are the same fire button, for left- and right-handed play). The games are on
 * the chip inside; the TV above shows them. No maker's name or logo is drawn.
 *
 * Bits as the C64 DTV core: FIRE, UP, DOWN, LEFT, RIGHT.
 */
class DtvJoystickView(ctx: Context) : View(ctx) {

    var onInput: ((Int) -> Unit)? = null

    companion object {
        const val FIRE = 0x01
        const val UP = 0x10; const val DOWN = 0x20; const val LEFT = 0x40; const val RIGHT = 0x80
    }

    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    private val base = RectF()
    private val stick = PointF(); private var stickR = 0f
    private var knobDx = 0f; private var knobDy = 0f
    private val fires = arrayOf(PointF(), PointF()); private var fireR = 0f

    private val pointers = HashMap<Int, Int>()
    private var stickPointer = -1
    private var mask = 0

    override fun onSizeChanged(w: Int, h: Int, ow: Int, oh: Int) {
        val side = minOf(w * 0.94f, h * 0.92f * 1.25f)
        val bw = side; val bh = side * 0.8f
        base.set((w - bw) / 2, (h - bh) / 2, (w + bw) / 2, (h + bh) / 2)
        // the stick sits low in the middle, the fire buttons in the two top corners
        stick.set(base.centerX(), base.top + bh * 0.6f); stickR = bw * 0.2f
        fireR = bw * 0.085f
        fires[0].set(base.left + bw * 0.14f, base.top + bh * 0.17f)
        fires[1].set(base.right - bw * 0.14f, base.top + bh * 0.17f)
    }

    override fun onDraw(c: Canvas) {
        c.drawColor(0xFF0B0814.toInt())
        val bw = base.width()
        // cable going up to the TV
        stroke.color = 0xFF202020.toInt(); stroke.strokeWidth = bw * 0.012f
        c.drawLine(base.centerX(), base.top, base.centerX(), 0f, stroke)
        // base: shadow, then a black body lit a little from above
        paint.color = 0x66000000
        c.drawRoundRect(RectF(base).apply { offset(bw * 0.012f, bw * 0.018f) }, bw * 0.09f, bw * 0.09f, paint)
        paint.shader = LinearGradient(0f, base.top, 0f, base.bottom, 0xFF34353A.toInt(), 0xFF111114.toInt(), Shader.TileMode.CLAMP)
        c.drawRoundRect(base, bw * 0.09f, bw * 0.09f, paint)
        paint.shader = null
        // the raised top plate the stick comes through
        val plate = RectF(base.left + bw * 0.06f, base.top + base.height() * 0.06f, base.right - bw * 0.06f, base.bottom - base.height() * 0.08f)
        paint.color = 0xFF1E1F23.toInt()
        c.drawRoundRect(plate, bw * 0.06f, bw * 0.06f, paint)
        stroke.color = 0xFF3C3E44.toInt(); stroke.strokeWidth = bw * 0.005f
        c.drawRoundRect(plate, bw * 0.06f, bw * 0.06f, stroke)

        // fire buttons: red domes in black collars
        val held = mask
        for (p in fires) {
            val down = held and FIRE != 0
            paint.color = 0xFF0A0A0A.toInt(); c.drawCircle(p.x, p.y + fireR * 0.1f, fireR * 1.22f, paint)
            paint.shader = RadialGradient(p.x - fireR * 0.3f, p.y - fireR * 0.35f, fireR * 1.4f,
                if (down) 0xFFB01818.toInt() else 0xFFFF4A3A.toInt(), 0xFF8A0E0E.toInt(), Shader.TileMode.CLAMP)
            c.drawCircle(p.x, p.y + (if (down) fireR * 0.08f else 0f), fireR, paint)
            paint.shader = null
        }

        // stick: rubber boot, shaft leaning with the thumb, red ball top
        paint.color = 0xFF0C0C0E.toInt(); c.drawCircle(stick.x, stick.y, stickR * 0.62f, paint)
        paint.color = 0xFF26272B.toInt(); c.drawCircle(stick.x, stick.y, stickR * 0.42f, paint)
        val kx = stick.x + knobDx * stickR * 0.5f; val ky = stick.y + knobDy * stickR * 0.5f
        stroke.color = 0xFF08080A.toInt(); stroke.strokeWidth = stickR * 0.22f; stroke.strokeCap = Paint.Cap.ROUND
        c.drawLine(stick.x, stick.y, kx, ky - stickR * 0.15f, stroke)
        stroke.strokeCap = Paint.Cap.BUTT
        paint.shader = RadialGradient(kx - stickR * 0.12f, ky - stickR * 0.3f, stickR * 0.5f, 0xFFFF5A48.toInt(), 0xFF9C1010.toInt(), Shader.TileMode.CLAMP)
        c.drawCircle(kx, ky - stickR * 0.15f, stickR * 0.3f, paint)
        paint.shader = null
    }

    private fun stickBits(x: Float, y: Float): Int {
        val dx = x - stick.x; val dy = y - stick.y
        knobDx = (dx / stickR).coerceIn(-1f, 1f); knobDy = (dy / stickR).coerceIn(-1f, 1f)
        if (hypot(dx, dy) < stickR * 0.2f) return 0
        val a = Math.toDegrees(atan2(dy.toDouble(), dx.toDouble()))
        var b = 0
        if (a > -67.5 && a < 67.5) b = b or RIGHT
        if (a > 112.5 || a < -112.5) b = b or LEFT
        if (a > 22.5 && a < 157.5) b = b or DOWN
        if (a < -22.5 && a > -157.5) b = b or UP
        return b
    }

    private fun fireAt(x: Float, y: Float): Int =
        if (fires.any { hypot(x - it.x, y - it.y) < fireR * 1.7f }) FIRE else 0

    private fun update() {
        var m = 0
        for (v in pointers.values) m = m or v
        if (m != mask) {
            if (m and mask.inv() != 0) performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
            mask = m
            onInput?.invoke(m)
        }
        invalidate()
    }

    @SuppressLint("ClickableViewAccessibility")
    override fun onTouchEvent(e: MotionEvent): Boolean {
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN, MotionEvent.ACTION_POINTER_DOWN -> {
                val i = e.actionIndex; val id = e.getPointerId(i)
                val x = e.getX(i); val y = e.getY(i)
                val f = fireAt(x, y)
                if (f == 0 && stickPointer < 0 && hypot(x - stick.x, y - stick.y) < stickR * 1.6f) {
                    stickPointer = id; pointers[id] = stickBits(x, y)
                } else pointers[id] = f
                update()
            }
            MotionEvent.ACTION_MOVE -> {
                for (i in 0 until e.pointerCount) {
                    val id = e.getPointerId(i)
                    if (id == stickPointer) pointers[id] = stickBits(e.getX(i), e.getY(i))
                }
                update()
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_POINTER_UP -> {
                val id = e.getPointerId(e.actionIndex)
                pointers.remove(id)
                if (id == stickPointer) { stickPointer = -1; knobDx = 0f; knobDy = 0f }
                update()
            }
            MotionEvent.ACTION_CANCEL -> {
                pointers.clear(); stickPointer = -1; knobDx = 0f; knobDy = 0f
                update()
            }
        }
        return true
    }
}
