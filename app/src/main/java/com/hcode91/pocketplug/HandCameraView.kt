package com.hcode91.pocketplug

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.view.MotionEvent
import android.view.View

/**
 * One or two fingers standing for the hands in front of a toy's camera: a finger that touches is a hand the camera sees, lifting it
 * closes the hand. Used for the TV's picture and for the sensor window of [HandCameraView].
 */
class HandTracker(private val move: (Int, Float, Float) -> Unit, private val seen: (Int) -> Unit) {
    private val finger = intArrayOf(-1, -1)

    /** true if the event was a hand's (it began inside [r]) */
    fun onTouch(e: MotionEvent, r: RectF): Boolean {
        val i = e.actionIndex; val id = e.getPointerId(i)
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN -> { finger.fill(-1); if (!r.contains(e.x, e.y)) return false; put(e, i, r) }
            MotionEvent.ACTION_POINTER_DOWN -> if (finger.any { it >= 0 } && r.contains(e.getX(i), e.getY(i))) put(e, i, r)
            MotionEvent.ACTION_MOVE -> { if (finger.all { it < 0 }) return false; for (n in 0 until e.pointerCount) at(e.getPointerId(n))?.let { h -> send(h, e, n, r) } }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> { val mine = finger.any { it >= 0 }; finger.fill(-1); seen(0); return mine }
            MotionEvent.ACTION_POINTER_UP -> at(id)?.let { finger[it] = -1; seen(mask()) }
        }
        return finger.any { it >= 0 }
    }
    private fun at(id: Int): Int? = finger.indexOf(id).takeIf { it >= 0 }
    private fun mask() = (if (finger[0] >= 0) 1 else 0) or (if (finger[1] >= 0) 2 else 0)
    private fun put(e: MotionEvent, i: Int, r: RectF) {
        // a lone finger is the hand on its side
        val left = e.getX(i) < r.centerX()
        val h = when { finger[0] >= 0 && finger[1] >= 0 -> return; finger[0] >= 0 -> 1; finger[1] >= 0 -> 0; else -> if (left) 0 else 1 }
        finger[h] = e.getPointerId(i); send(h, e, i, r); seen(mask())
    }
    private fun send(h: Int, e: MotionEvent, i: Int, r: RectF) = move(h, ((e.getX(i) - r.left) / r.width()).coerceIn(0f, 1f), ((e.getY(i) - r.top) / r.height()).coerceIn(0f, 1f))
}

/**
 * The two battle toys with a camera: a console with its dark sensor window, where the fingers are the player's hands. The first
 * comes with an eyepiece worn on the head, the second with bands for the fingers. PocketPlug's own drawing, without a photo of
 * the real units; no makers' names, logos or characters.
 */
class HandCameraView(ctx: Context, private val eyepiece: Boolean) : View(ctx) {
    var onHand: ((Int, Float, Float) -> Unit)? = null
    var onSeen: ((Int) -> Unit)? = null
    private val at = FloatArray(4) { if (it % 2 == 0) (if (it == 0) 0.35f else 0.65f) else 0.5f }
    private var hands = 0
    private val tracker = HandTracker({ h, x, y -> show(h, x, y); onHand?.invoke(h, x, y) }, { m -> hands = m; onSeen?.invoke(m); postInvalidateOnAnimation() })
    private val win = RectF()
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    private val s = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }

    /** where a hand is (a gamepad's stick moves it too) */
    fun show(h: Int, x: Float, y: Float) { at[h * 2] = x; at[h * 2 + 1] = y; postInvalidateOnAnimation() }
    var padHands = 0
        set(v) { field = v; postInvalidateOnAnimation() }

    override fun onDraw(c: Canvas) {
        val w = width.toFloat(); val h = height.toFloat(); val u = minOf(w / 1000f, h / 800f)
        c.drawColor(0xFF0B0814.toInt())
        val shell = if (eyepiece) 0xFF2F7A3E.toInt() else 0xFFE8A424.toInt(); val dark = if (eyepiece) 0xFF14401E.toInt() else 0xFF8A4A0C.toInt(); val trim = if (eyepiece) 0xFFE6E9EC.toInt() else 0xFF2A5FB0.toInt()
        val b = RectF(w / 2 - 480 * u, h / 2 - 380 * u, w / 2 + 480 * u, h / 2 + 380 * u)
        p.color = 0x55000000; c.drawRoundRect(b.left + 8 * u, b.top + 14 * u, b.right + 8 * u, b.bottom + 14 * u, 90 * u, 90 * u, p)
        p.color = trim; c.drawRoundRect(b, 90 * u, 90 * u, p)
        val i = RectF(b).apply { inset(22 * u, 22 * u) }
        p.color = shell; c.drawRoundRect(i, 72 * u, 72 * u, p)
        p.color = Color.BLACK; p.shader = LinearGradient(0f, i.top, 0f, i.bottom, intArrayOf(0x40FFFFFF, 0, 0x38000000), null, Shader.TileMode.CLAMP); c.drawRoundRect(i, 72 * u, 72 * u, p); p.shader = null
        s.color = dark; s.strokeWidth = 5 * u; c.drawRoundRect(i, 72 * u, 72 * u, s)
        // the sensor window, 4 : 3 like the picture
        win.set(w / 2 - 380 * u, i.top + 36 * u, w / 2 + 380 * u, i.top + 606 * u)
        p.color = dark; c.drawRoundRect(win.left - 16 * u, win.top - 16 * u, win.right + 16 * u, win.bottom + 16 * u, 40 * u, 40 * u, p)
        val clip = Path().apply { addRoundRect(win, 28 * u, 28 * u, Path.Direction.CW) }
        c.save(); c.clipPath(clip)
        p.color = if (eyepiece) 0xFF06170B.toInt() else 0xFF17060A.toInt(); c.drawRect(win, p)
        val line = if (eyepiece) 0x5046E070 else 0x50F07050
        s.color = line; s.strokeWidth = 2 * u
        for (k in 1..7) { val x = win.left + win.width() * k / 8; c.drawLine(x, win.top, x, win.bottom, s); if (k < 6) { val y = win.top + win.height() * k / 6; c.drawLine(win.left, y, win.right, y, s) } }
        for (r in intArrayOf(70, 150)) c.drawCircle(win.centerX(), win.centerY(), r * u, s)
        for (k in 0..1) {
            val x = win.left + at[k * 2] * win.width(); val y = win.top + at[k * 2 + 1] * win.height(); val on = (hands or padHands) shr k and 1 != 0
            if (on) { p.shader = RadialGradient(x, y, 110 * u, intArrayOf(0xF0FFFFFF.toInt(), 0x90FFE070.toInt(), 0), floatArrayOf(0.2f, 0.45f, 1f), Shader.TileMode.CLAMP); c.drawCircle(x, y, 110 * u, p); p.shader = null }
            else { s.color = 0x60FFFFFF; s.strokeWidth = 4 * u; c.drawCircle(x, y, 40 * u, s) }
        }
        c.restore()
        p.color = 0xFFF6F4EC.toInt(); p.textAlign = Paint.Align.CENTER; p.typeface = Typeface.DEFAULT_BOLD; p.textSize = 32 * u
        c.drawText("TOUCH: HAND OPEN   LIFT: HAND CLOSED", w / 2, win.bottom + 66 * u, p)
        p.typeface = Typeface.DEFAULT
    }

    @SuppressLint("ClickableViewAccessibility")
    override fun onTouchEvent(e: MotionEvent): Boolean { tracker.onTouch(e, win); return true }
}
