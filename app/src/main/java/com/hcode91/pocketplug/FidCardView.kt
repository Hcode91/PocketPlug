package com.hcode91.pocketplug

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.*
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.View
import kotlin.math.min

/**
 * Placeholder (no photos yet) for the late-70s / early-80s electronic bridge machines, no maker's
 * name drawn: a dark brown console with the display at the back, the 8 x 4 key matrix in two
 * groups of four columns (suits, bidding keys / card values), RE (reset) in its corner of the
 * matrix and, for the two that read cards, a scanner panel where you tap a card to swipe it.
 *
 *  - "brc": Bridge Challenger - cyan 14-segment VFD, eight bidding LEDs (N E S W, vulnerable,
 *    double, redouble), card scanner.
 *  - "bv3": Bridge Challenger III - the same without the LEDs, its own key labels.
 *  - "bidder": Bridge Bidder - twelve red DL1414 characters (ASCII from the core) and four LEDs,
 *    no scanner.
 *
 * Keys send keyEvent(code, down): (7 - column) * 4 + row for columns A-H and rows 0-3 of the
 * matrix, 40 = RE, 64 + n = swipe card n (see fidcard.h).
 */
@SuppressLint("ViewConstructor")
class FidCardView(ctx: Context, private val style: String) : View(ctx) {

    var onKey: ((Int, Boolean) -> Unit)? = null
    var onMenu: (() -> Unit)? = null

    private val bidder = style == "bidder"
    private val scanner = !bidder
    private val status = IntArray(256)

    private class K(val label: String, val code: Int, val rect: RectF, val suit: Int = -1) { var down = 0 }
    private val keys = ArrayList<K>()
    private val cards = ArrayList<K>()
    private val menuR = RectF()
    private val pointers = HashMap<Int, K>()

    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeCap = Paint.Cap.ROUND }
    private val text = Paint(Paint.ANTI_ALIAS_FLAG).apply { textAlign = Paint.Align.CENTER; typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD) }
    private val mono = Paint(Paint.ANTI_ALIAS_FLAG).apply { textAlign = Paint.Align.CENTER; typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD) }
    private var sc = 1f; private var ox = 0f; private var oy = 0f
    private fun X(v: Float) = ox + v * sc
    private fun Y(v: Float) = oy + v * sc

    // matrix labels by [row][column A-H]
    private val labels: Array<Array<String>> = when (style) {
        "bv3" -> arrayOf(
            arrayOf("RE", "🔊", "CLEAR", "YES", "JACK", "QUEEN", "KING", "ACE"),
            arrayOf("REVIEW", "AUTO", "DBL", "NO", "7", "8", "9", "10"),
            arrayOf("DEALER", "CONV", "SCORE", "PLAYER", "3", "4", "5", "6"),
            arrayOf("♣", "♦", "♥", "♠", "NT", "QUIT", "1", "2"))
        "bidder" -> arrayOf(
            arrayOf("RE", "🔊", "CL", "EN", "J", "Q", "K", "A"),
            arrayOf("BR", "PR", "DB", "HD", "7", "8", "9", "10"),
            arrayOf("DL", "CV", "VL", "IN", "3", "4", "5", "6"),
            arrayOf("♣", "♦", "♥", "♠", "NT", "P", "1", "2"))
        else -> arrayOf(
            arrayOf("RE", "🔊", "CL", "EN", "J", "Q", "K", "A"),
            arrayOf("BR", "PB", "DB", "SC", "7", "8", "9", "10"),
            arrayOf("DL", "CV", "VL", "PL", "3", "4", "5", "6"),
            arrayOf("♣", "♦", "♥", "♠", "NT", "P", "1", "2"))
    }

    fun updateFrame(px: IntArray) {
        val n = min(px.size, 256)
        var changed = false
        for (i in 0 until n) { val v = px[i] and 0xff; if (status[i] != v) { status[i] = v; changed = true } }
        if (changed) postInvalidate()
    }

    override fun onSizeChanged(w: Int, h: Int, ow: Int, oh: Int) {
        sc = min(w / 1000f, h / 1500f)
        ox = (w - 1000f * sc) / 2f; oy = (h - 1500f * sc) / 2f
        keys.clear(); cards.clear()
        val top = if (bidder) 470f else 400f
        for (r in 0 until 4) for (c in 0 until 8) {
            val x = 70f + c * 104f + (if (c >= 4) 40f else 0f)
            val y = top + r * 112f
            val code = if (r == 0 && c == 0) 40 else (7 - c) * 4 + r
            keys += K(labels[r][c], code, RectF(X(x), Y(y), X(x + 92f), Y(y + 92f)))
        }
        if (scanner) {
            // 4 suit rows of A-K, then the two jokers
            val suits = listOf(0 to 0, 2 to 15, 3 to 28, 1 to 41)   // suit glyph index to the first code: spades, hearts, clubs, diamonds
            for ((row, pair) in suits.withIndex()) {
                val (glyph, base) = pair
                for (v in 0 until 13) {
                    val x = 60f + v * 68f; val y = 960f + row * 98f
                    cards += K(RANKS[v], 64 + base + v, RectF(X(x), Y(y), X(x + 60f), Y(y + 88f)), glyph)
                }
            }
            for (j in 0 until 2) {
                val x = 60f + j * 140f; val y = 1360f
                cards += K("JOKER", 64 + 13 + j, RectF(X(x), Y(y), X(x + 128f), Y(y + 60f)), 4)
            }
        }
        menuR.set(X(840f), Y(1400f), X(950f), Y(1460f))
    }

    override fun onDraw(c: Canvas) {
        c.drawColor(0xFF141210.toInt())
        val body = RectF(X(20f), Y(30f), X(980f), Y(1480f))
        paint.shader = LinearGradient(0f, body.top, 0f, body.bottom, 0xFF4A3426.toInt(), 0xFF2E2018.toInt(), Shader.TileMode.CLAMP)
        c.drawRoundRect(body, 30f * sc, 30f * sc, paint); paint.shader = null
        drawDisplay(c)
        // key panel
        val kt = if (bidder) 450f else 380f
        paint.color = 0xFF1A120E.toInt(); c.drawRoundRect(RectF(X(50f), Y(kt), X(950f), Y(kt + 470f)), 18f * sc, 18f * sc, paint)
        for (k in keys) drawKey(c, k)
        if (scanner) {
            paint.color = 0xFF1A120E.toInt(); c.drawRoundRect(RectF(X(40f), Y(890f), X(960f), Y(1440f)), 18f * sc, 18f * sc, paint)
            text.color = 0xFFC8B8A0.toInt(); text.textSize = 26f * sc
            c.drawText("CARD SCANNER — tap a card to swipe it", X(500f), Y(935f), text)
            for (k in cards) drawCard(c, k)
        }
        paint.color = 0x55FFFFFF; c.drawRoundRect(menuR, 10f * sc, 10f * sc, paint)
        text.color = Color.WHITE; text.textSize = 24f * sc
        c.drawText("MENU", menuR.centerX(), menuR.centerY() + 8f * sc, text)
    }

    private fun drawDisplay(c: Canvas) {
        val win = RectF(X(80f), Y(80f), X(920f), Y(250f))
        paint.color = 0xFF050806.toInt(); c.drawRoundRect(win, 14f * sc, 14f * sc, paint)
        if (bidder) {
            paint.color = 0xFF1A0404.toInt(); c.drawRect(RectF(X(110f), Y(110f), X(890f), Y(220f)), paint)
            mono.textSize = 72f * sc
            for (i in 0 until 12) {
                val ch = status[i].toChar()
                val x = X(140f + i * 63f)
                mono.color = 0x30FF3020
                c.drawText("█", x, Y(195f), mono)
                if (ch in ' '..'~' && ch != ' ') { mono.color = 0xFFFF3A22.toInt(); c.drawText(ch.toString(), x, Y(195f), mono) }
            }
            // four LEDs
            for (i in 0 until 4) {
                val on = status[12 + i] > 0
                paint.color = if (on) 0xFFFF3020.toInt() else 0xFF401008.toInt()
                c.drawCircle(X(320f + i * 120f), Y(330f), 18f * sc, paint)
            }
            return
        }
        for (d in 0 until 8) drawDigit(c, 130f + d * 98f, 105f, d)
        if (style == "brc") {
            val names = listOf("N", "E", "S", "W", "^V", "<>V", "DB", "RD")
            val grids = listOf(7, 6, 5, 4, 3, 2, 1, 0)     // P17 N ... P10 RD
            for ((i, g) in grids.withIndex()) {
                val on = status[g * 16 + 15] > 40
                val x = 135f + i * 104f
                paint.color = if (on) 0xFFFF3020.toInt() else 0xFF3A0E08.toInt()
                c.drawCircle(X(x), Y(300f), 14f * sc, paint)
                text.color = 0xFFC8B8A0.toInt(); text.textSize = 22f * sc
                c.drawText(names[i], X(x), Y(345f), text)
            }
        }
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
        val w = 52f; val h = 58f
        stroke.strokeWidth = 7f * sc
        for ((s, b) in bars14.withIndex()) {
            val v = status[d * 16 + s]
            stroke.color = if (v > 0) Color.argb(70 + v * 185 / 255, 80, 255, 220) else 0x1450FFDC
            fun px(ux: Float, uy: Float) = X(x + ux * w + (2f - uy) * 5f)
            c.drawLine(px(b[0], b[1]), Y(y + b[1] * h), px(b[2], b[3]), Y(y + b[3] * h), stroke)
        }
    }

    private fun drawKey(c: Canvas, k: K) {
        val r = k.rect
        val down = k.down > 0
        paint.color = 0xFF080606.toInt(); c.drawRoundRect(r.left, r.top + 5f * sc, r.right, r.bottom + 5f * sc, 10f * sc, 10f * sc, paint)
        val suit = k.label in setOf("♣", "♦", "♥", "♠")
        paint.color = when {
            k.code == 40 -> 0xFFB83224.toInt()
            suit -> 0xFFF2ECDE.toInt()
            k.label.length <= 2 && k.label.firstOrNull()?.isDigit() == true || k.label in setOf("A", "K", "Q", "J", "ACE", "KING", "QUEEN", "JACK", "NT") -> 0xFFE8DCC0.toInt()
            else -> 0xFF5A4A3E.toInt()
        }
        val off = if (down) 4f * sc else 0f
        if (down) paint.alpha = 180
        c.drawRoundRect(r.left, r.top + off, r.right, r.bottom + off, 10f * sc, 10f * sc, paint)
        paint.alpha = 255
        val light = paint.color == 0xFFF2ECDE.toInt() || paint.color == 0xFFE8DCC0.toInt()
        text.color = when {
            suit && (k.label == "♥" || k.label == "♦") -> 0xFFC8201A.toInt()
            light -> 0xFF221A14.toInt()
            else -> 0xFFF2ECDE.toInt()
        }
        text.textSize = (if (suit) 52f else if (k.label.length > 4) 20f else if (k.label.length > 2) 26f else 38f) * sc
        c.drawText(k.label, r.centerX(), r.centerY() + text.textSize * 0.36f + off, text)
    }

    private fun drawCard(c: Canvas, k: K) {
        val r = k.rect
        paint.color = if (k.down > 0) 0xFFCFC8B8.toInt() else 0xFFFBF8F0.toInt()
        c.drawRoundRect(r, 8f * sc, 8f * sc, paint)
        val red = k.suit == 1 || k.suit == 2
        text.color = if (k.suit == 4) 0xFF2A5AA8.toInt() else if (red) 0xFFC8201A.toInt() else 0xFF161616.toInt()
        if (k.suit == 4) {
            text.textSize = 24f * sc; c.drawText(k.label, r.centerX(), r.centerY() + 8f * sc, text)
        } else {
            text.textSize = 28f * sc; c.drawText(k.label, r.centerX(), r.top + 34f * sc, text)
            text.textSize = 34f * sc; c.drawText(SUITS[k.suit], r.centerX(), r.bottom - 12f * sc, text)
        }
    }

    private fun press(k: K, down: Boolean) {
        if (down) {
            if (k.down++ == 0) { performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP); onKey?.invoke(k.code, true) }
        } else if (k.down > 0 && --k.down == 0) onKey?.invoke(k.code, false)
        invalidate()
    }

    @SuppressLint("ClickableViewAccessibility")
    override fun onTouchEvent(e: MotionEvent): Boolean {
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN, MotionEvent.ACTION_POINTER_DOWN -> {
                val i = e.actionIndex; val x = e.getX(i); val y = e.getY(i)
                if (menuR.contains(x, y)) { onMenu?.invoke(); return true }
                val k = (keys + cards).firstOrNull { it.rect.contains(x, y) } ?: return true
                pointers[e.getPointerId(i)] = k; press(k, true)
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_POINTER_UP -> pointers.remove(e.getPointerId(e.actionIndex))?.let { press(it, false) }
            MotionEvent.ACTION_CANCEL -> { for (k in pointers.values) press(k, false); pointers.clear() }
        }
        return true
    }

    companion object {
        private val RANKS = arrayOf("A", "2", "3", "4", "5", "6", "7", "8", "9", "10", "J", "Q", "K")
        private val SUITS = arrayOf("♠", "♦", "♥", "♣")
    }
}
