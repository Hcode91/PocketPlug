package com.hcode91.pocketplug

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.*
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.View
import kotlin.math.min

/**
 * Placeholder (no photos yet) for the Applied Concepts chess computers, which have no
 * board of their own - you play on a real one and type the moves:
 *
 *  - Boris (1978): a walnut-wood case with eight red 16-segment digits behind a smoked
 *    window and a 4 x 4 pad of cream keys, the reset switch beside it.
 *  - Boris Diplomat (1979, "dpl"): a flat brown travel case with eight 7-segment digits.
 *
 * The core's frame: [d * 16 + s] = brightness of digit d (left to right) segment s
 * (MAME's 16-segment order, or a-g). Keys go back as input bits by pad position, row by
 * row from the top (see boris.h); bit 16 holds RESET. No maker's name or logo is drawn.
 */
@SuppressLint("ViewConstructor")
class BorisView(ctx: Context, private val dpl: Boolean) : View(ctx) {

    var onInput: ((Int) -> Unit)? = null
    var onMenu: (() -> Unit)? = null

    private val seg = IntArray(128)
    private var mask = 0
    private val pointers = HashMap<Int, Int>()

    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeCap = Paint.Cap.ROUND }
    private val text = Paint(Paint.ANTI_ALIAS_FLAG).apply { textAlign = Paint.Align.CENTER; typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD) }

    // a 1000 x 1500 design space
    private var sc = 1f; private var ox = 0f; private var oy = 0f
    private fun X(v: Float) = ox + v * sc
    private fun Y(v: Float) = oy + v * sc

    private class Key(val col: Int, val row: Int, val main: String, val sub: String) { val rect = RectF() }
    private val keys = listOf(
        Key(0, 0, "G", "7"), Key(1, 0, "H", "8"), Key(2, 0, if (dpl) "9" else "SET", if (dpl) "SET" else "9"), Key(3, 0, "CE", ""),
        Key(0, 1, "D", "4 ♜"), Key(1, 1, "E", "5 ♛"), Key(2, 1, "F", "6 ♚"), Key(3, 1, "TIME", ""),
        Key(0, 2, "A", "1 ♟"), Key(1, 2, "B", "2 ♞"), Key(2, 2, "C", "3 ♝"), Key(3, 2, "RANK", ""),
        Key(0, 3, "0", ""), Key(1, 3, "–", ""), Key(2, 3, "B/W", ""), Key(3, 3, "ENTER", ""),
    )
    private val resetR = RectF(); private val menuR = RectF()

    fun updateFrame(px: IntArray) {
        if (px.size < 128) return
        var changed = false
        for (i in 0 until 128) { val v = px[i] and 0xff; if (seg[i] != v) { seg[i] = v; changed = true } }
        if (changed) postInvalidate()
    }

    override fun onSizeChanged(w: Int, h: Int, ow: Int, oh: Int) {
        sc = min(w / 1000f, h / 1500f)
        ox = (w - 1000f * sc) / 2f; oy = (h - 1500f * sc) / 2f
        val kx = 130f; val ky = 640f; val kw = 185f; val kh = 150f
        for (k in keys) k.rect.set(X(kx + k.col * kw + 10f), Y(ky + k.row * kh + 10f), X(kx + (k.col + 1) * kw - 10f), Y(ky + (k.row + 1) * kh - 10f))
        resetR.set(X(380f), Y(1290f), X(620f), Y(1380f))
        menuR.set(X(820f), Y(1300f), X(940f), Y(1370f))
    }

    override fun onDraw(c: Canvas) {
        c.drawColor(0xFF141210.toInt())
        // case
        val body = RectF(X(40f), Y(60f), X(960f), Y(1440f))
        if (dpl) {
            paint.shader = LinearGradient(0f, body.top, 0f, body.bottom, 0xFF5A3A22.toInt(), 0xFF3E2716.toInt(), Shader.TileMode.CLAMP)
        } else {
            paint.shader = LinearGradient(body.left, 0f, body.right, 0f, intArrayOf(0xFF6E4424.toInt(), 0xFF8A5A30.toInt(), 0xFF6A4020.toInt()), floatArrayOf(0f, 0.5f, 1f), Shader.TileMode.CLAMP)
        }
        c.drawRoundRect(body, 30f * sc, 30f * sc, paint); paint.shader = null
        if (!dpl) {
            // wood grain
            stroke.color = 0x22000000; stroke.strokeWidth = 3f * sc
            for (i in 0 until 26) { val y = 90f + i * 52f; c.drawLine(X(60f), Y(y), X(940f), Y(y + 18f * kotlin.math.sin(i * 1.7f)), stroke) }
        }
        // face plate
        paint.color = if (dpl) 0xFF241810.toInt() else 0xFF1E1A16.toInt()
        c.drawRoundRect(RectF(X(90f), Y(120f), X(910f), Y(1420f)), 20f * sc, 20f * sc, paint)
        // display window
        paint.color = 0xFF180606.toInt(); c.drawRoundRect(RectF(X(120f), Y(200f), X(880f), Y(470f)), 14f * sc, 14f * sc, paint)
        for (d in 0 until 8) drawDigit(c, 145f + d * 92f, 250f, d)
        text.color = 0xFFCFB08A.toInt(); text.textSize = 30f * sc
        c.drawText(if (dpl) "DIPLOMAT" else "CHESS COMPUTER", X(500f), Y(560f), text)
        // keys
        for ((i, k) in keys.withIndex()) {
            val down = mask and (1 shl i) != 0
            val r = k.rect
            paint.color = 0xFF0A0806.toInt(); c.drawRoundRect(r.left, r.top + 6f * sc, r.right, r.bottom + 6f * sc, 12f * sc, 12f * sc, paint)
            paint.color = when {
                k.col == 3 -> if (down) 0xFF8A2A20.toInt() else 0xFFB8392C.toInt()
                else -> if (down) 0xFFCFC2A0.toInt() else 0xFFEDE3C6.toInt()
            }
            val off = if (down) 4f * sc else 0f
            c.drawRoundRect(r.left, r.top + off, r.right, r.bottom + off, 12f * sc, 12f * sc, paint)
            text.color = if (k.col == 3) 0xFFFFF4E6.toInt() else 0xFF2A1E14.toInt()
            if (k.sub.isEmpty()) {
                text.textSize = (if (k.main.length > 2) 34f else 56f) * sc
                c.drawText(k.main, r.centerX(), r.centerY() + text.textSize * 0.36f + off, text)
            } else {
                text.textSize = 50f * sc
                c.drawText(k.main, r.centerX(), r.centerY() - 6f * sc + off, text)
                text.textSize = 30f * sc
                c.drawText(k.sub, r.centerX(), r.centerY() + 38f * sc + off, text)
            }
        }
        // reset and menu
        val rd = mask and (1 shl 16) != 0
        paint.color = if (rd) 0xFF555555.toInt() else 0xFF7A7A7A.toInt()
        c.drawRoundRect(resetR, 14f * sc, 14f * sc, paint)
        text.color = Color.WHITE; text.textSize = 32f * sc
        c.drawText("RESET", resetR.centerX(), resetR.centerY() + 11f * sc, text)
        paint.color = 0xFF3A3632.toInt(); c.drawRoundRect(menuR, 10f * sc, 10f * sc, paint)
        text.textSize = 26f * sc; c.drawText("MENU", menuR.centerX(), menuR.centerY() + 9f * sc, text)
    }

    // 16-segment bars in a 1 x 2 cell (MAME's led16seg order), and a-g for 7 segments
    private val bars16 = arrayOf(
        floatArrayOf(0.1f, 0f, 0.45f, 0f), floatArrayOf(0.55f, 0f, 0.9f, 0f),
        floatArrayOf(1f, 0.1f, 1f, 0.9f), floatArrayOf(1f, 1.1f, 1f, 1.9f),
        floatArrayOf(0.55f, 2f, 0.9f, 2f), floatArrayOf(0.1f, 2f, 0.45f, 2f),
        floatArrayOf(0f, 1.1f, 0f, 1.9f), floatArrayOf(0f, 0.1f, 0f, 0.9f),
        floatArrayOf(0.1f, 1f, 0.45f, 1f), floatArrayOf(0.55f, 1f, 0.9f, 1f),
        floatArrayOf(0.5f, 0.12f, 0.5f, 0.88f), floatArrayOf(0.5f, 1.12f, 0.5f, 1.88f),
        floatArrayOf(0.42f, 1.12f, 0.08f, 1.88f), floatArrayOf(0.08f, 0.12f, 0.42f, 0.88f),
        floatArrayOf(0.92f, 0.12f, 0.58f, 0.88f), floatArrayOf(0.58f, 1.12f, 0.92f, 1.88f))
    private val bars7 = arrayOf(
        floatArrayOf(0.1f, 0f, 0.9f, 0f), floatArrayOf(1f, 0.1f, 1f, 0.9f), floatArrayOf(1f, 1.1f, 1f, 1.9f),
        floatArrayOf(0.1f, 2f, 0.9f, 2f), floatArrayOf(0f, 1.1f, 0f, 1.9f), floatArrayOf(0f, 0.1f, 0f, 0.9f),
        floatArrayOf(0.1f, 1f, 0.9f, 1f))

    private fun drawDigit(c: Canvas, x: Float, y: Float, d: Int) {
        val w = 62f; val h = 80f       // cell: 1 unit = 62 wide, 80 tall per half
        val bars = if (dpl) bars7 else bars16
        stroke.strokeWidth = (if (dpl) 10f else 8f) * sc
        for ((s, b) in bars.withIndex()) {
            val v = seg[d * 16 + s]
            stroke.color = if (v > 0) Color.argb(70 + v * 185 / 255, 255, 40, 30) else 0x16FF4030
            // a slight forward slant
            fun px(ux: Float, uy: Float) = X(x + ux * w + (2f - uy) * 8f)
            c.drawLine(px(b[0], b[1]), Y(y + b[1] * h), px(b[2], b[3]), Y(y + b[3] * h), stroke)
        }
    }

    private fun keyAt(x: Float, y: Float): Int {
        for ((i, k) in keys.withIndex()) if (k.rect.contains(x, y)) return 1 shl i
        if (resetR.contains(x, y)) return 1 shl 16
        return 0
    }

    private fun update() {
        var m = 0
        for (v in pointers.values) m = m or v
        if (m != mask) {
            if (m and mask.inv() != 0) performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
            mask = m; onInput?.invoke(m); invalidate()
        }
    }

    @SuppressLint("ClickableViewAccessibility")
    override fun onTouchEvent(e: MotionEvent): Boolean {
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN, MotionEvent.ACTION_POINTER_DOWN -> {
                val i = e.actionIndex; val x = e.getX(i); val y = e.getY(i)
                if (menuR.contains(x, y)) { onMenu?.invoke(); return true }
                val k = keyAt(x, y)
                if (k != 0) { pointers[e.getPointerId(i)] = k; update() }
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_POINTER_UP -> { pointers.remove(e.getPointerId(e.actionIndex)); update() }
            MotionEvent.ACTION_CANCEL -> { pointers.clear(); update() }
        }
        return true
    }
}
