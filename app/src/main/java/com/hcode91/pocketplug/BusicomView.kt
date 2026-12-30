package com.hcode91.pocketplug

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.*
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.View
import kotlin.math.min

/**
 * The printing calculator of 1971, from a photo (no maker's name): a cream case, the black printer cover with the paper
 * coming out of it (the core draws the last 11 lines and the three lamps), then the black panel - the decimal point and
 * rounding slides on top; the blue sign / exchange / clear column, the white number pad, the white - + = with the blue
 * diamond, divide and multiply, and the blue memory block. Four keys of the other versions of the machine (the program
 * knows them) sit in the strip below: 000, the second diamond, the square root and the paper feed. Tap the paper for the menu.
 *
 * Keys send keyEvent(code) (see busicom.h); the switches go out as options 0 (decimal places) and
 * 1 (rounding).
 */
@SuppressLint("ViewConstructor")
class BusicomView(ctx: Context, private val fw: Int, private val fh: Int) : View(ctx), SkinPicture {

    var onKey: ((Int, Boolean) -> Unit)? = null
    var onOption: ((Int, Int) -> Unit)? = null
    var onMenu: (() -> Unit)? = null

    /** a key at a place on the panel (columns of 1 with gaps between the blocks, rows from the top) */
    private class K(val label: String, val code: Int, val color: Int, val x: Float, val y: Float, val kw: Float = 1f, val kh: Float = 1f, val ink: Int = 0) { val rect = RectF(); var down = false }
    private val white = 0xFFE9E7DE.toInt(); private val dark = 0xFF44464C.toInt(); private val blue = 0xFF2F66C0.toInt(); private val redInk = 0xFFFF9A8A.toInt()
    private val all: List<K> = listOf(
        K("S", 28, blue, 0f, 0f), K("EX", 29, blue, 0f, 1f), K("CE", 30, blue, 0f, 2f), K("C", 31, blue, 0f, 3f),
        K("7", 24, white, 1.25f, 0f), K("8", 20, white, 2.25f, 0f), K("9", 16, white, 3.25f, 0f),
        K("4", 25, white, 1.25f, 1f), K("5", 21, white, 2.25f, 1f), K("6", 17, white, 3.25f, 1f),
        K("1", 26, white, 1.25f, 2f), K("2", 22, white, 2.25f, 2f), K("3", 18, white, 3.25f, 2f),
        K("0", 27, white, 1.25f, 3f), K("00", 23, white, 2.25f, 3f), K(".", 19, white, 3.25f, 3f),
        K("−", 12, white, 4.5f, 0f), K("+", 13, white, 4.5f, 1f, kh = 2f), K("=", 11, white, 4.5f, 3f, kw = 2f),
        K("◇", 8, blue, 5.5f, 0f), K("÷", 9, blue, 5.5f, 1f), K("×", 10, blue, 5.5f, 2f),
        K("%", 5, blue, 7.75f, 0f), K("M=+", 7, blue, 6.75f, 1f), K("M+", 3, blue, 7.75f, 1f),
        K("M=−", 6, blue, 6.75f, 2f, ink = redInk), K("M−", 2, blue, 7.75f, 2f, ink = redInk), K("RM", 1, blue, 6.75f, 3f), K("CM", 0, blue, 7.75f, 3f),
        K("000", 15, dark, 0f, 4.35f, 2f, 0.7f), K("◇2", 14, dark, 2.25f, 4.35f, 2f, 0.7f), K("√", 4, dark, 4.5f, 4.35f, 2f, 0.7f), K("FEED", 40, dark, 6.75f, 4.35f, 2f, 0.7f),
    )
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
    private val deck = RectF(); private val paper = RectF(); private val body = RectF(); private val dpR = RectF(); private val rndR = RectF()
    private val pointers = HashMap<Int, K>()

    fun updateFrame(px: IntArray) {
        if (px.size < framePx.size) return
        System.arraycopy(px, 0, framePx, 0, framePx.size)
        postInvalidate()
    }

    override fun onSizeChanged(w: Int, h: Int, ow: Int, oh: Int) {
        val dw = w * 0.92f
        val unit = dw * 0.95f / 8.75f; val rowH = min(unit * 1.12f, h * 0.075f)
        val deckH = rowH * 5.2f + h * 0.085f
        body.set(w * 0.01f, h * 0.01f, w * 0.99f, h * 0.99f)
        deck.set((w - dw) / 2, body.bottom - h * 0.045f - deckH, (w + dw) / 2, body.bottom - h * 0.045f)
        val room = deck.top - h * 0.075f - body.top
        val pw = min(w * 0.84f, room * fw / fh); val ph = pw * fh / fw
        paper.set((w - pw) / 2, body.top + h * 0.035f + (room - ph) * 0.5f, (w + pw) / 2, body.top + h * 0.035f + (room - ph) * 0.5f + ph)
        val left = deck.left + (dw - unit * 8.75f) / 2; val top = deck.top + h * 0.075f
        dpR.set(left, deck.top + h * 0.012f, left + unit * 4.5f, deck.top + h * 0.062f)
        rndR.set(left + unit * 5.4f, dpR.top, left + unit * 8.75f, dpR.bottom)
        for (k in all) k.rect.set(left + k.x * unit, top + k.y * rowH, left + (k.x + k.kw) * unit, top + (k.y + k.kh) * rowH)
    }

    override fun onDraw(c: Canvas) {
        backdrop(c, 0xFF1C1D20.toInt())
        // the case, the printer's black cover, the paper
        paint.shader = LinearGradient(0f, body.top, 0f, body.bottom, 0xFFE6E2D4.toInt(), 0xFFC9C4B2.toInt(), Shader.TileMode.CLAMP)
        c.drawRoundRect(body, 34f, 34f, paint); paint.shader = null
        val m = width * 0.03f
        paint.color = 0xFF9E9A8A.toInt(); c.drawRoundRect(paper.left - m * 1.2f, paper.top - m * 0.6f, paper.right + m * 1.2f, paper.bottom + m * 1.1f, m, m, paint)
        paint.color = 0xFF1E1F22.toInt(); c.drawRoundRect(paper.left - m, paper.top - m * 0.8f, paper.right + m, paper.bottom + m * 0.8f, m, m, paint)
        frame.setPixels(framePx, 0, fw, 0, 0, fw, fh)
        c.drawBitmap(frame, null, paper, smooth)
        paint.color = 0xFF55575C.toInt(); c.drawRect(paper.left, paper.bottom, paper.right, paper.bottom + m * 0.3f, paint)
        // the black panel
        paint.color = 0xFF8E8A7A.toInt(); c.drawRoundRect(deck.left - 5f, deck.top - 5f, deck.right + 5f, deck.bottom + 5f, 12f, 12f, paint)
        paint.color = 0xFF1B1C1F.toInt(); c.drawRoundRect(deck, 10f, 10f, paint)
        slide(c, dpR, Array(dpValues.size) { dpValues[it].toString() }, decimals, "DECIMALS")
        slide(c, rndR, roundNames, rounding, "ROUND")
        for (k in all) {
            val r = k.rect; val g = height * 0.0015f
            // a square base with a raised round (or long) cap, as on the real keys
            paint.color = shade(k.color, 0.72f); c.drawRoundRect(r.left + g, r.top + g, r.right - g, r.bottom - g, 6f, 6f, paint)
            paint.color = k.color; c.drawRoundRect(r.left + g, r.top + g, r.right - g, r.bottom - g * 4, 6f, 6f, paint)
            val q = min(r.width(), r.height()) * 0.12f; val o = if (k.down) g * 2 else 0f; val rad = min(r.width(), r.height()) * 0.38f
            paint.color = shade(k.color, 0.8f); c.drawRoundRect(r.left + q, r.top + q * 0.8f, r.right - q, r.bottom - q * 1.1f, rad, rad, paint)
            paint.color = if (k.down) shade(k.color, 0.9f) else lighter(k.color); c.drawRoundRect(r.left + q, r.top + q * 0.5f + o, r.right - q, r.bottom - q * 1.7f + o, rad, rad, paint)
            text.color = if (k.ink != 0) k.ink else if (k.color == white) 0xFF202020.toInt() else 0xFFF6F6F2.toInt()
            text.textSize = min(r.height() * 0.46f, r.width() * (if (k.label.length > 2) 0.32f else 0.42f))
            c.drawText(k.label, r.centerX(), r.centerY() - q * 0.5f + o + text.textSize * 0.36f, text)
        }
    }

    private fun shade(c: Int, f: Float) = Color.rgb((Color.red(c) * f).toInt(), (Color.green(c) * f).toInt(), (Color.blue(c) * f).toInt())
    private fun lighter(c: Int) = Color.rgb(Color.red(c) + (255 - Color.red(c)) / 6, Color.green(c) + (255 - Color.green(c)) / 6, Color.blue(c) + (255 - Color.blue(c)) / 6)

    /** a slide switch with its positions printed under it; tapping moves it on */
    private fun slide(c: Canvas, r: RectF, names: Array<String>, at: Int, title: String) {
        val step = r.width() / names.size; val y = r.top + r.height() * 0.6f
        text.color = 0xFF9A9CA2.toInt(); text.textSize = r.height() * 0.24f; c.drawText(title, r.centerX(), r.top + r.height() * 0.22f, text)
        paint.color = 0xFF050506.toInt(); c.drawRoundRect(r.left, r.top + r.height() * 0.3f, r.right, y, 5f, 5f, paint)
        val x = r.left + step * (at + 0.5f)
        paint.color = 0xFF5A5D64.toInt(); c.drawRoundRect(x - step * 0.38f, r.top + r.height() * 0.24f, x + step * 0.38f, y + r.height() * 0.04f, 5f, 5f, paint)
        paint.color = 0xFF8A8E96.toInt(); c.drawRect(x - 2f, r.top + r.height() * 0.28f, x + 2f, y, paint)
        for ((i, n) in names.withIndex()) { text.color = if (i == at) 0xFFFFE9A0.toInt() else 0xFFD8D8D4.toInt(); text.textSize = min(r.height() * 0.32f, step * 0.5f); c.drawText(n, r.left + step * (i + 0.5f), r.bottom, text) }
    }

    // ---- the screen at another size (SkinFrame) ----
    override fun pictureArea(): RectF? = paper
    override fun controlAt(x: Float, y: Float): Boolean = dpR.around(x, y) || rndR.around(x, y) || all.any { it.rect.around(x, y, it.rect.height() * 0.1f) }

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
