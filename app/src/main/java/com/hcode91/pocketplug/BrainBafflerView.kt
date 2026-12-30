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
 * The 1979 word-game handheld (Mattel Brain Baffler), from a photo, without the names: a wide
 * cream case with a dark band across the top holding the red display window (SCORE printed over
 * each half), and a tan keyboard plate below - A1-J0 in dark brown keys, K-T and U-Z in cream with
 * the red STOP keys at both ends of the U-Z row, and the bottom row of function keys: PLAYER
 * BONUS (dark) at both ends, GAME, GO and SCORE in red-brown, ENTRY to GIVE-UP in orange.
 *
 * Keys send keyEvent(code, down), code = MAME's row * 4 + bit (see brainbaf.h). The frame is
 * [d * 16 + s] = brightness of digit d (left to right) segment s, MAME's 14-segment order.
 */
@SuppressLint("ViewConstructor")
class BrainBafflerView(ctx: Context) : View(ctx), SkinPicture {

    var onKey: ((Int, Boolean) -> Unit)? = null
    var onMenu: (() -> Unit)? = null

    private class K(val label: String, val code: Int, val color: Int, val row: Int, val col: Float, val labelBelow: String = "") {
        val rect = RectF(); var down = 0
    }

    private val brown = 0xFF4A2E22.toInt(); private val cream = 0xFFE2D2A8.toInt(); private val red = 0xFFE0331E.toInt()
    private val rust = 0xFFA8361E.toInt(); private val orange = 0xFFF08A2A.toInt(); private val dark = 0xFF2A1C16.toInt()

    private val keys: List<K> = ArrayList<K>().apply {
        val r0 = listOf("A1" to 4, "B2" to 8, "C3" to 12, "D4" to 16, "E5" to 20, "F6" to 24, "G7" to 28, "H8" to 32, "I9" to 36, "J0" to 0)
        r0.forEachIndexed { i, (l, c) -> add(K(l, c, brown, 0, i.toFloat())) }
        val r1 = listOf("K" to 5, "L" to 9, "M" to 13, "N" to 17, "O" to 21, "P" to 25, "Q" to 29, "R" to 33, "S" to 37, "T" to 1)
        r1.forEachIndexed { i, (l, c) -> add(K(l, c, cream, 1, i.toFloat())) }
        add(K("STOP", 38, red, 2, 0f))
        val r2 = listOf("U" to 14, "V" to 18, "W" to 22, "X" to 26, "Y" to 30, "Z" to 34)
        r2.forEachIndexed { i, (l, c) -> add(K(l, c, cream, 2, i + 2f)) }
        add(K("STOP", 38, red, 2, 9f))
        val r3 = listOf(Triple("PLAYER", 7, dark), Triple("GAME", 11, rust), Triple("GO", 15, rust), Triple("ENTRY", 19, orange),
            Triple("CLEAR", 23, orange), Triple("REFRESH", 27, orange), Triple("BUY", 31, orange), Triple("GIVE-UP", 35, orange),
            Triple("SCORE", 39, rust), Triple("PLAYER", 3, dark))
        r3.forEachIndexed { i, (l, c, col) -> add(K(l, c, col, 3, i.toFloat(), if (l == "PLAYER") "BONUS" else "")) }
    }

    private val seg = IntArray(128)
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeCap = Paint.Cap.ROUND }
    private val text = Paint(Paint.ANTI_ALIAS_FLAG).apply { textAlign = Paint.Align.CENTER; typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD) }
    private var sc = 1f; private var ox = 0f; private var oy = 0f
    private fun X(v: Float) = ox + v * sc
    private fun Y(v: Float) = oy + v * sc
    private val menuR = RectF()
    private val pointers = HashMap<Int, K>()

    fun updateFrame(px: IntArray) {
        if (px.size < 128) return
        var changed = false
        for (i in 0 until 128) { val v = px[i] and 0xff; if (seg[i] != v) { seg[i] = v; changed = true } }
        if (changed) postInvalidate()
    }

    /** Hardware keyboard: letters, digits (= A-J), Enter, Backspace (CLEAR), Space (GO). */
    fun physicalCode(keyCode: Int, e: KeyEvent): Int {
        when (keyCode) {
            KeyEvent.KEYCODE_ENTER -> return 19
            KeyEvent.KEYCODE_DEL -> return 23
            KeyEvent.KEYCODE_SPACE -> return 15
            KeyEvent.KEYCODE_ESCAPE -> return 38
        }
        val ch = e.getUnicodeChar(0).toChar().uppercaseChar()
        if (ch in '0'..'9') return keys.first { it.row == 0 && it.label[1] == ch }.code
        if (ch in 'A'..'J') return keys.first { it.row == 0 && it.label[0] == ch }.code
        return keys.firstOrNull { it.label.length == 1 && it.label[0] == ch }?.code ?: -1
    }

    override fun onSizeChanged(w: Int, h: Int, ow: Int, oh: Int) {
        sc = min(w / 1640f, h / 1000f)
        ox = (w - 1640f * sc) / 2f; oy = (h - 1000f * sc) / 2f
        for (k in keys) {
            val x = 175f + k.col * 132f; val y = 470f + k.row * 125f
            k.rect.set(X(x - 46f), Y(y - 34f), X(x + 46f), Y(y + 34f))
        }
        menuR.set(X(1470f), Y(60f), X(1580f), Y(120f))
    }

    override fun onDraw(c: Canvas) {
        backdrop(c, 0xFF161412.toInt())
        // case
        val body = RectF(X(30f), Y(30f), X(1610f), Y(970f))
        paint.color = 0x66000000; c.drawRoundRect(body.left + 8f * sc, body.top + 12f * sc, body.right + 8f * sc, body.bottom + 12f * sc, 40f * sc, 40f * sc, paint)
        paint.shader = LinearGradient(0f, body.top, 0f, body.bottom, 0xFFF0E4C6.toInt(), 0xFFD8C8A0.toInt(), Shader.TileMode.CLAMP)
        c.drawRoundRect(body, 40f * sc, 40f * sc, paint); paint.shader = null
        // dark top band with the display window
        paint.color = 0xFF1C1816.toInt(); c.drawRoundRect(RectF(X(60f), Y(60f), X(1580f), Y(330f)), 24f * sc, 24f * sc, paint)
        paint.color = 0xFF2C2422.toInt(); c.drawRect(RectF(X(60f), Y(140f), X(1580f), Y(150f)), paint)
        paint.color = 0xFF120606.toInt(); c.drawRoundRect(RectF(X(520f), Y(170f), X(1120f), Y(300f)), 8f * sc, 8f * sc, paint)
        text.color = 0xFFCFC6BE.toInt(); text.textSize = 24f * sc
        c.drawText("SCORE", X(670f), Y(162f), text); c.drawText("SCORE", X(970f), Y(162f), text)
        for (d in 0 until 8) drawDigit(c, 552f + d * 72f, 190f, d)
        // keyboard plate
        paint.color = 0xFFC9AE84.toInt(); c.drawRoundRect(RectF(X(70f), Y(390f), X(1570f), Y(945f)), 20f * sc, 20f * sc, paint)
        stroke.color = 0xFF6A4A32.toInt(); stroke.strokeWidth = 4f * sc
        c.drawRoundRect(RectF(X(90f), Y(405f), X(1550f), Y(930f)), 16f * sc, 16f * sc, stroke)
        for (k in keys) drawKey(c, k)
        paint.color = 0x55FFFFFF; c.drawRoundRect(menuR, 10f * sc, 10f * sc, paint)
        text.color = 0xFF1C1816.toInt(); text.textSize = 24f * sc
        c.drawText("MENU", menuR.centerX(), menuR.centerY() + 8f * sc, text)
    }

    private fun drawKey(c: Canvas, k: K) {
        val r = k.rect
        // label printed above the key, as on the plate
        text.textSize = (if (k.label.length > 4) 20f else 24f) * sc
        text.color = if (k.color == red) 0xFFC02A18.toInt() else 0xFF3A2418.toInt()
        val above = if (k.row == 0 && k.label.length == 2) "${k.label[0]} ${k.label[1]}" else k.label
        c.drawText(above, r.centerX(), r.top - 10f * sc, text)
        if (k.labelBelow.isNotEmpty()) c.drawText(k.labelBelow, r.centerX(), r.bottom + 28f * sc, text)
        paint.color = 0xFF2A1A12.toInt(); c.drawRoundRect(r.left, r.top + 5f * sc, r.right, r.bottom + 5f * sc, 10f * sc, 10f * sc, paint)
        paint.color = k.color
        if (k.down > 0) paint.alpha = 170
        val off = if (k.down > 0) 4f * sc else 0f
        c.drawRoundRect(r.left, r.top + off, r.right, r.bottom + off, 10f * sc, 10f * sc, paint)
        paint.alpha = 255
        stroke.color = 0x40FFFFFF; stroke.strokeWidth = 3f * sc
        c.drawRoundRect(r.left + 6f * sc, r.top + 6f * sc + off, r.right - 6f * sc, r.bottom - 6f * sc + off, 8f * sc, 8f * sc, stroke)
    }

    // MAME's led14seg order in a 1 x 2 cell
    private val bars14 = arrayOf(
        floatArrayOf(0.1f, 0f, 0.9f, 0f), floatArrayOf(1f, 0.1f, 1f, 0.9f), floatArrayOf(1f, 1.1f, 1f, 1.9f),
        floatArrayOf(0.1f, 2f, 0.9f, 2f), floatArrayOf(0f, 1.1f, 0f, 1.9f), floatArrayOf(0f, 0.1f, 0f, 0.9f),
        floatArrayOf(0.1f, 1f, 0.45f, 1f), floatArrayOf(0.55f, 1f, 0.9f, 1f),
        floatArrayOf(0.5f, 0.12f, 0.5f, 0.88f), floatArrayOf(0.5f, 1.12f, 0.5f, 1.88f),
        floatArrayOf(0.42f, 1.12f, 0.08f, 1.88f), floatArrayOf(0.08f, 0.12f, 0.42f, 0.88f),
        floatArrayOf(0.92f, 0.12f, 0.58f, 0.88f), floatArrayOf(0.58f, 1.12f, 0.92f, 1.88f))

    private fun drawDigit(c: Canvas, x: Float, y: Float, d: Int) {
        val w = 40f; val h = 45f
        stroke.strokeWidth = 6f * sc
        for ((s, b) in bars14.withIndex()) {
            val v = seg[d * 16 + s]
            stroke.color = if (v > 0) Color.argb(70 + v * 185 / 255, 255, 40, 30) else 0x14FF4030
            fun px(ux: Float, uy: Float) = X(x + ux * w + (2f - uy) * 4f)
            c.drawLine(px(b[0], b[1]), Y(y + b[1] * h), px(b[2], b[3]), Y(y + b[3] * h), stroke)
        }
    }

    private fun press(k: K, down: Boolean) {
        if (down) {
            if (k.down++ == 0) { performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP); onKey?.invoke(k.code, true) }
        } else if (k.down > 0 && --k.down == 0) onKey?.invoke(k.code, false)
        invalidate()
    }

    // ---- the screen at another size (SkinFrame) ----
    override val keepsShape get() = true
    override fun pictureArea(): RectF? = RectF(X(520f), Y(170f), X(1120f), Y(300f))
    override fun controlAt(x: Float, y: Float): Boolean = menuR.around(x, y) || keys.any { it.rect.around(x, y, 10f * sc) }

    @SuppressLint("ClickableViewAccessibility")
    override fun onTouchEvent(e: MotionEvent): Boolean {
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN, MotionEvent.ACTION_POINTER_DOWN -> {
                val i = e.actionIndex; val x = e.getX(i); val y = e.getY(i)
                if (menuR.contains(x, y)) { onMenu?.invoke(); return true }
                val k = keys.firstOrNull { RectF(it.rect).apply { inset(-12f * sc, -14f * sc) }.contains(x, y) } ?: return true
                pointers[e.getPointerId(i)] = k; press(k, true)
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_POINTER_UP -> pointers.remove(e.getPointerId(e.actionIndex))?.let { press(it, false) }
            MotionEvent.ACTION_CANCEL -> { for (k in pointers.values) press(k, false); pointers.clear() }
        }
        return true
    }
}
