package com.hcode91.pocketplug

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.*
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.View
import kotlin.math.min

/**
 * The printing calculator of 1971 (placeholder until there's a photo; no maker's name): the paper
 * coming out of the printer on top (the core draws the last 11 lines and the three lamps), then the
 * keyboard - memory keys, the operations, the number pad with 00 and 000, CE / C, Sign and EX - and
 * the decimal point and rounding switches. Tap the paper for the menu.
 *
 * Keys send keyEvent(code) (see busicom.h); the switches go out as options 0 (decimal places) and
 * 1 (rounding).
 */
@SuppressLint("ViewConstructor")
class BusicomView(ctx: Context, private val fw: Int, private val fh: Int) : View(ctx) {

    var onKey: ((Int, Boolean) -> Unit)? = null
    var onOption: ((Int, Int) -> Unit)? = null
    var onMenu: (() -> Unit)? = null

    private class K(val label: String, val code: Int, val color: Int) { val rect = RectF(); var down = false }
    private val grey = 0xFFD6D2C6.toInt(); private val dark = 0xFF4A4C52.toInt(); private val red = 0xFFC0392B.toInt(); private val blue = 0xFF2F5C8A.toInt()
    private val rows: List<List<K>> = listOf(
        listOf(K("CM", 0, blue), K("RM", 1, blue), K("M−", 2, blue), K("M+", 3, blue), K("√", 4, dark)),
        listOf(K("%", 5, dark), K("M=−", 6, blue), K("M=+", 7, blue), K("◇", 8, dark), K("÷", 9, dark)),
        listOf(K("7", 24, grey), K("8", 20, grey), K("9", 16, grey), K("×", 10, dark), K("CE", 30, red)),
        listOf(K("4", 25, grey), K("5", 21, grey), K("6", 17, grey), K("−", 12, dark), K("C", 31, red)),
        listOf(K("1", 26, grey), K("2", 22, grey), K("3", 18, grey), K("+", 13, dark), K("SIGN", 28, dark)),
        listOf(K("0", 27, grey), K("00", 23, grey), K("000", 15, grey), K(".", 19, grey), K("EX", 29, dark)),
        listOf(K("◇2", 14, dark), K("=", 11, dark), K("FEED", 40, dark)),
    )
    private val all = rows.flatten()
    private val dpValues = intArrayOf(0, 1, 2, 3, 4, 5, 6, 8)
    private val roundValues = intArrayOf(0, 1, 8)
    private val roundNames = arrayOf("FL", "/N", "5/4")
    var decimals = 0          // index into dpValues
    var rounding = 0          // index into roundValues

    private val frame = Bitmap.createBitmap(fw, fh, Bitmap.Config.ARGB_8888)
    private val framePx = IntArray(fw * fh)
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val text = Paint(Paint.ANTI_ALIAS_FLAG).apply { textAlign = Paint.Align.CENTER; typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD) }
    private val smooth = Paint(Paint.FILTER_BITMAP_FLAG)
    private val paper = RectF(); private val body = RectF(); private val dpR = RectF(); private val rndR = RectF()
    private val pointers = HashMap<Int, K>()

    fun updateFrame(px: IntArray) {
        if (px.size < framePx.size) return
        System.arraycopy(px, 0, framePx, 0, framePx.size)
        postInvalidate()
    }

    override fun onSizeChanged(w: Int, h: Int, ow: Int, oh: Int) {
        val pw = w * 0.86f
        val ph = min(pw * fh / fw, h * 0.36f)
        paper.set((w - pw) / 2, h * 0.02f, (w + pw) / 2, h * 0.02f + ph)
        body.set(w * 0.03f, paper.bottom - h * 0.01f, w * 0.97f, h * 0.99f)
        val sw = body.width() * 0.4f
        dpR.set(body.left + body.width() * 0.06f, body.top + h * 0.03f, body.left + body.width() * 0.06f + sw, body.top + h * 0.075f)
        rndR.set(body.right - body.width() * 0.06f - sw, dpR.top, body.right - body.width() * 0.06f, dpR.bottom)
        val kTop = dpR.bottom + h * 0.025f
        val rowH = (body.bottom - h * 0.02f - kTop) / rows.size
        val colW = body.width() * 0.9f / 5f
        val left = body.left + body.width() * 0.05f
        for ((ri, r) in rows.withIndex()) {
            val span = 5f / r.size
            for ((ci, k) in r.withIndex()) {
                val x = left + ci * span * colW
                k.rect.set(x + colW * 0.08f, kTop + ri * rowH + rowH * 0.1f, x + span * colW - colW * 0.08f, kTop + (ri + 1) * rowH - rowH * 0.1f)
            }
        }
    }

    override fun onDraw(c: Canvas) {
        c.drawColor(0xFF1C1D20.toInt())
        // the paper roll's slot and the paper
        paint.color = 0xFF2E2F33.toInt(); c.drawRoundRect(paper.left - 14f, paper.top - 6f, paper.right + 14f, paper.bottom + 10f, 18f, 18f, paint)
        frame.setPixels(framePx, 0, fw, 0, 0, fw, fh)
        c.drawBitmap(frame, null, paper, smooth)
        // the case
        paint.shader = LinearGradient(0f, body.top, 0f, body.bottom, 0xFF8E8A80.toInt(), 0xFF6E6A62.toInt(), Shader.TileMode.CLAMP)
        c.drawRoundRect(body, 30f, 30f, paint); paint.shader = null
        // the switches
        for ((r, label) in listOf(dpR to "DECIMALS  ${dpValues[decimals]}", rndR to "ROUND  ${roundNames[rounding]}")) {
            paint.color = 0xFF2A2B2E.toInt(); c.drawRoundRect(r, 12f, 12f, paint)
            text.color = 0xFFF0E6C8.toInt(); text.textSize = r.height() * 0.42f
            c.drawText(label, r.centerX(), r.centerY() + text.textSize * 0.36f, text)
        }
        for (k in all) {
            val r = k.rect
            paint.color = 0xFF1A1A1A.toInt(); c.drawRoundRect(r.left, r.top + 6f, r.right, r.bottom + 6f, 14f, 14f, paint)
            paint.color = k.color; if (k.down) paint.alpha = 170
            val off = if (k.down) 4f else 0f
            c.drawRoundRect(r.left, r.top + off, r.right, r.bottom + off, 14f, 14f, paint)
            paint.alpha = 255
            text.color = if (k.color == grey) 0xFF202020.toInt() else 0xFFF6F6F2.toInt()
            text.textSize = r.height() * (if (k.label.length > 2) 0.3f else 0.46f)
            c.drawText(k.label, r.centerX(), r.centerY() + off + text.textSize * 0.36f, text)
        }
    }

    @SuppressLint("ClickableViewAccessibility")
    override fun onTouchEvent(e: MotionEvent): Boolean {
        val i = e.actionIndex
        val id = e.getPointerId(i)
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN, MotionEvent.ACTION_POINTER_DOWN -> {
                val x = e.getX(i); val y = e.getY(i)
                if (paper.contains(x, y)) { if (e.actionMasked == MotionEvent.ACTION_DOWN) onMenu?.invoke(); return true }
                if (dpR.contains(x, y)) { decimals = (decimals + 1) % dpValues.size; onOption?.invoke(0, dpValues[decimals]); invalidate(); return true }
                if (rndR.contains(x, y)) { rounding = (rounding + 1) % roundValues.size; onOption?.invoke(1, roundValues[rounding]); invalidate(); return true }
                val k = all.firstOrNull { it.rect.contains(x, y) } ?: return true
                performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                k.down = true; pointers[id] = k; onKey?.invoke(k.code, true); invalidate()
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_POINTER_UP -> pointers.remove(id)?.let { it.down = false; onKey?.invoke(it.code, false); invalidate() }
            MotionEvent.ACTION_CANCEL -> { for (k in pointers.values) { k.down = false; onKey?.invoke(k.code, false) }; pointers.clear(); invalidate() }
        }
        return true
    }
}
