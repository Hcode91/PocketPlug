package com.hcode91.pocketplug

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.*
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.View
import kotlin.math.min

/**
 * The late-70s / early-80s electronic bridge machines, drawn from photos with no maker's name or
 * model name: the 8 x 4 key matrix in two groups of four columns (bidding keys and suits / card
 * values), RE (reset) in its corner and, for the two that read cards, a card tray under the console
 * where you tap a card to swipe it through the reader.
 *
 *  - "brc": Bridge Challenger - black tray around a cream face, the card-reader slot on the left,
 *    eight bidding lamps (N E S W, vulnerable, double, redouble) over a cyan 14-segment VFD, dark
 *    keys with white labels.
 *  - "brca" / "brcv": Advanced / Voice Bridge Challenger - the same black tray and cream face, with the
 *    bid lamps as a row of small dark windows under the top edge, a narrower green VFD window, the four
 *    suits printed large beside it, white-on-black keys with red diamonds and hearts and, on the voice
 *    model, the speaker grille in the top left corner.
 *  - "bv3": Bridge Challenger III - black tray, cream face with a speaker grille and the card slot,
 *    a black panel holding the VFD and white keys with their names printed above them.
 *  - "bidder": Bridge Bidder - a teal wedge with a smoked red window (twelve red DL1414 characters
 *    from the core, four arrow LEDs in a diamond) over a cream deck of teal keys; no card reader.
 *
 * Keys send keyEvent(code, down): (7 - column) * 4 + row for columns A-H and rows 0-3 of the
 * matrix, 40 = RE, 64 + n = swipe card n (see fidcard.h).
 */
@SuppressLint("ViewConstructor")
class FidCardView(ctx: Context, private val style: String) : View(ctx), SkinPicture {

    var onKey: ((Int, Boolean) -> Unit)? = null
    var onMenu: (() -> Unit)? = null

    private val bidder = style == "bidder"
    private val adv = style == "brca" || style == "brcv"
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
        val top = when (style) { "bidder" -> 500f; "bv3" -> 420f; else -> 420f }
        val kh = if (style == "bv3") 74f else 88f
        for (r in 0 until 4) for (c in 0 until 8) {
            val x = 74f + c * 104f + (if (c >= 4) 36f else 0f) + (if (bidder) (3 - r) * 6f else 0f)
            val y = top + r * (if (style == "bv3") 100f else 108f) + (if (style == "bv3") 26f else 0f)
            val code = if (r == 0 && c == 0) 40 else (7 - c) * 4 + r
            keys += K(labels[r][c], code, RectF(X(x), Y(y), X(x + 88f), Y(y + kh)))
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
        paint.color = Color.BLACK     // what the last drawing left (a see-through colour) would dim the first shaded part
        backdrop(c, 0xFF121212.toInt())
        if (bidder) drawBidderBody(c) else drawTrayBody(c)
        drawDisplay(c)
        for (k in keys) drawKey(c, k)
        if (scanner) {
            // the card tray under the console: a reader slot and the deck to swipe from
            val tray = RectF(X(30f), Y(895f), X(970f), Y(1445f))
            paint.color = 0xFF1C1C1C.toInt(); c.drawRoundRect(tray, 22f * sc, 22f * sc, paint)
            paint.color = 0xFF050505.toInt(); c.drawRoundRect(RectF(X(330f), Y(912f), X(670f), Y(932f)), 8f * sc, 8f * sc, paint)
            text.color = 0xFF9A9A9A.toInt(); text.textSize = 22f * sc
            c.drawText("tap a card to swipe it", X(500f), Y(956f), text)
            for (k in cards) drawCard(c, k)
        }
        paint.color = 0x55FFFFFF; c.drawRoundRect(menuR, 10f * sc, 10f * sc, paint)
        text.color = Color.WHITE; text.textSize = 24f * sc
        c.drawText("MENU", menuR.centerX(), menuR.centerY() + 8f * sc, text)
    }

    // Bridge Challenger / Challenger III: black moulded tray, cream face
    private fun drawTrayBody(c: Canvas) {
        val tray = RectF(X(15f), Y(20f), X(985f), Y(885f))
        paint.shader = LinearGradient(0f, tray.top, 0f, tray.bottom, 0xFF2A2A2A.toInt(), 0xFF0C0C0C.toInt(), Shader.TileMode.CLAMP)
        c.drawRoundRect(tray, 60f * sc, 60f * sc, paint); paint.shader = null
        val face = RectF(X(50f), Y(52f), X(950f), Y(852f))
        paint.shader = LinearGradient(0f, face.top, 0f, face.bottom, 0xFFF1EDE2.toInt(), 0xFFDCD6C6.toInt(), Shader.TileMode.CLAMP)
        c.drawRoundRect(face, 26f * sc, 26f * sc, paint); paint.shader = null
        if (style == "bv3") {
            // speaker grille (a starburst of holes) and the card slot with a card half in it
            paint.color = 0xFF6A665C.toInt()
            for (ring in 1..5) for (a in 0 until 8) {
                val ang = a * Math.PI / 4
                c.drawCircle(X(175f + (ring * 17f) * Math.cos(ang).toFloat()), Y(150f + (ring * 17f) * Math.sin(ang).toFloat()), 3.2f * sc, paint)
            }
            paint.color = 0xFF1A1A1A.toInt(); c.drawRoundRect(RectF(X(95f), Y(250f), X(255f), Y(400f)), 8f * sc, 8f * sc, paint)
            paint.color = 0xFF1E3E78.toInt(); c.drawRoundRect(RectF(X(110f), Y(262f), X(240f), Y(400f)), 6f * sc, 6f * sc, paint)
            stroke.color = 0xFFC8A24A.toInt(); stroke.strokeWidth = 3f * sc
            c.drawCircle(X(175f), Y(330f), 34f * sc, stroke)
            paint.color = 0xFFF1EDE2.toInt(); c.drawRect(RectF(X(95f), Y(360f), X(255f), Y(408f)), paint)
            paint.color = 0xFFE6E0D2.toInt(); c.drawPath(Path().apply { moveTo(X(95f), Y(360f)); lineTo(X(150f), Y(345f)); lineTo(X(160f), Y(360f)); close() }, paint)
            // black panel: display window and keys
            paint.color = 0xFF151515.toInt(); c.drawRoundRect(RectF(X(290f), Y(80f), X(930f), Y(410f)), 14f * sc, 14f * sc, paint)
            c.drawRoundRect(RectF(X(60f), Y(425f), X(940f), Y(840f)), 14f * sc, 14f * sc, paint)
            stroke.color = 0xFFF1EDE2.toInt(); stroke.strokeWidth = 2.5f * sc
            text.color = 0xFFF1EDE2.toInt(); text.textSize = 40f * sc
            for ((i, g) in listOf("♧", "♢", "♡", "♤").withIndex()) c.drawText(g, X(640f + i * 70f), Y(150f), text)
        } else if (adv) {
            // the name strip along the top, the card slot on the left, the voice model's grille
            paint.color = 0xFF1C1C1C.toInt(); c.drawRoundRect(RectF(X(250f), Y(66f), X(930f), Y(100f)), 6f * sc, 6f * sc, paint)
            paint.color = 0xFF1A1A1A.toInt(); c.drawRoundRect(RectF(X(68f), Y(250f), X(108f), Y(380f)), 6f * sc, 6f * sc, paint)
            if (style == "brcv") {
                paint.color = 0xFF6A665C.toInt()
                for (ring in 1..4) for (a in 0 until 8) {
                    val ang = a * Math.PI / 4
                    c.drawCircle(X(150f + (ring * 16f) * Math.cos(ang).toFloat()), Y(145f + (ring * 16f) * Math.sin(ang).toFloat()), 3f * sc, paint)
                }
            }
        } else {
            // card-reader slot on the left, a dark strip where the lamps sit, the key field
            paint.color = 0xFF1A1A1A.toInt(); c.drawRoundRect(RectF(X(70f), Y(300f), X(110f), Y(350f)), 6f * sc, 6f * sc, paint)
            paint.color = 0xFF202020.toInt(); c.drawRoundRect(RectF(X(120f), Y(70f), X(930f), Y(110f)), 8f * sc, 8f * sc, paint)
        }
    }

    // Bridge Bidder: teal wedge, smoked window, cream key deck
    private fun drawBidderBody(c: Canvas) {
        val body = RectF(X(15f), Y(40f), X(985f), Y(980f))
        paint.shader = LinearGradient(0f, body.top, 0f, body.bottom, 0xFF55A89C.toInt(), 0xFF2F7A70.toInt(), Shader.TileMode.CLAMP)
        c.drawRoundRect(body, 70f * sc, 70f * sc, paint); paint.shader = null
        paint.color = 0xFF2A0A0A.toInt(); c.drawRoundRect(RectF(X(60f), Y(80f), X(940f), Y(440f)), 22f * sc, 22f * sc, paint)
        paint.color = 0x22FFFFFF; c.drawRect(RectF(X(60f), Y(80f), X(940f), Y(120f)), paint)
        paint.color = 0xFFE9E3D2.toInt(); c.drawRoundRect(RectF(X(50f), Y(475f), X(950f), Y(945f)), 30f * sc, 30f * sc, paint)
    }

    private fun drawDisplay(c: Canvas) {
        if (bidder) {
            paint.color = 0xFF140404.toInt(); c.drawRoundRect(RectF(X(330f), Y(200f), X(910f), Y(310f)), 10f * sc, 10f * sc, paint)
            mono.textSize = 64f * sc
            for (i in 0 until 12) {
                val ch = status[i].toChar()
                val x = X(358f + i * 47f)
                mono.color = 0x26FF3020
                c.drawText("█", x, Y(280f), mono)
                if (ch in ' '..'~' && ch != ' ') { mono.color = 0xFFFF3A22.toInt(); c.drawText(ch.toString(), x, Y(280f), mono) }
            }
            // four arrow LEDs in a diamond (MAME's layout: led 1 up, 0 down, 2 left, 3 right)
            val cx = 180f; val cy = 255f
            val dirs = listOf(Triple(1, 0f, -1f), Triple(0, 0f, 1f), Triple(2, -1f, 0f), Triple(3, 1f, 0f))
            for ((led, dx, dy) in dirs) {
                val on = status[12 + led] > 0
                paint.color = if (on) 0xFFFF2A1A.toInt() else 0xFF4A120C.toInt()
                val px = cx + dx * 62f; val py = cy + dy * 62f
                val path = Path()
                path.moveTo(X(px + dx * 26f), Y(py + dy * 26f))
                path.lineTo(X(px - dx * 14f + dy * 24f), Y(py - dy * 14f + dx * 24f))
                path.lineTo(X(px - dx * 14f - dy * 24f), Y(py - dy * 14f - dx * 24f))
                path.close(); c.drawPath(path, paint)
            }
            return
        }
        val bv3 = style == "bv3"
        val win = when { bv3 -> RectF(X(320f), Y(190f), X(900f), Y(300f)); adv -> RectF(X(250f), Y(215f), X(690f), Y(315f))
            else -> RectF(X(120f), Y(200f), X(900f), Y(320f)) }
        paint.color = 0xFF0A0F0E.toInt(); c.drawRoundRect(win, 10f * sc, 10f * sc, paint)
        val dx0 = when { bv3 -> 352f; adv -> 272f; else -> 175f }; val pitch = when { bv3 -> 68f; adv -> 52f; else -> 88f }
        for (d in 0 until 8) drawDigit(c, dx0 + d * pitch, when { bv3 -> 217f; adv -> 237f; else -> 224f }, d, when { bv3 -> 0.78f; adv -> 0.62f; else -> 1f })
        if (adv) {
            // the suits printed beside the window, then the lamp row under the top edge
            for ((i, g) in listOf("♣", "♦", "♥", "♠").withIndex()) {
                text.color = if (i == 1 || i == 2) 0xFFD8281E.toInt() else 0xFF1A1A1A.toInt(); text.textSize = 64f * sc
                c.drawText(g, X(730f + i * 60f), Y(290f), text)
            }
            val names = listOf("N", "E", "S", "W", "^V", "<>V", "DB", "RD")
            val grids = listOf(7, 6, 5, 4, 3, 2, 1, 0)
            for ((i, g) in grids.withIndex()) {
                val on = status[g * 16 + 15] > 40
                val x = 300f + i * 82f
                paint.color = 0xFF151515.toInt(); c.drawRoundRect(RectF(X(x - 32f), Y(122f), X(x + 32f), Y(158f)), 5f * sc, 5f * sc, paint)
                paint.color = if (on) 0xFFFF3020.toInt() else 0xFF3A0E08.toInt()
                c.drawRoundRect(RectF(X(x - 20f), Y(132f), X(x + 20f), Y(148f)), 3f * sc, 3f * sc, paint)
                text.color = 0xFF2A2A2A.toInt(); text.textSize = 20f * sc
                c.drawText(names[i], X(x), Y(186f), text)
            }
        } else if (style == "brc") {
            val names = listOf("N", "E", "S", "W", "^V", "<>V", "DB", "RD")
            val grids = listOf(7, 6, 5, 4, 3, 2, 1, 0)     // P17 N ... P10 RD
            for ((i, g) in grids.withIndex()) {
                val on = status[g * 16 + 15] > 40
                val x = 175f + i * 96f
                paint.color = if (on) 0xFFFF3020.toInt() else 0xFF3A0E08.toInt()
                c.drawRoundRect(RectF(X(x - 22f), Y(132f), X(x + 22f), Y(152f)), 4f * sc, 4f * sc, paint)
                text.color = 0xFF2A2A2A.toInt(); text.textSize = 22f * sc
                c.drawText(names[i], X(x), Y(182f), text)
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

    private fun drawDigit(c: Canvas, x: Float, y: Float, d: Int, k: Float = 1f) {
        val w = 52f * k; val h = 36f * k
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
        val off = if (down) 4f * sc else 0f
        val suit = k.label in setOf("♣", "♦", "♥", "♠")
        val (face, shade, ink) = when (style) {
            "bv3" -> Triple(0xFFF4F2EC.toInt(), 0xFF8A8A84.toInt(), 0xFF1A1A1A.toInt())
            "bidder" -> Triple(0xFF3F9388.toInt(), 0xFF1E5650.toInt(), 0xFFF4F0E2.toInt())
            else -> Triple(0xFF2A2A2A.toInt(), 0xFF050505.toInt(), 0xFFF4F0E2.toInt())
        }
        paint.color = shade; c.drawRoundRect(r.left, r.top + 5f * sc, r.right, r.bottom + 5f * sc, 9f * sc, 9f * sc, paint)
        paint.color = face; if (down) paint.alpha = 170
        c.drawRoundRect(r.left, r.top + off, r.right, r.bottom + off, 9f * sc, 9f * sc, paint)
        paint.alpha = 255
        if (style == "bv3") {
            // the name is printed on the panel above the key
            text.color = 0xFFF1EDE2.toInt()
            val lbl = when (k.label) { "YES" -> "YES/ENTER"; "NO" -> "NO/PASS"; "DBL" -> "DOUBLE"; "NT" -> "NOTRUMP"; "RE" -> "RESET"; else -> k.label }
            text.textSize = (if (suit) 30f else 17f) * sc
            c.drawText(lbl, r.centerX(), r.top - 7f * sc, text)
            return
        }
        text.color = if (suit && (k.label == "♥" || k.label == "♦") && style != "bidder") 0xFFFF5A4A.toInt() else ink
        if (adv && suit) text.color = if (k.label == "♥" || k.label == "♦") 0xFFFF4A3A.toInt() else 0xFFF4F0E2.toInt()
        text.textSize = (if (suit) 48f else if (k.label.length > 2) 26f else 34f) * sc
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

    // ---- the screen at another size (SkinFrame) ----
    override val keepsShape get() = true
    override fun pictureArea(): RectF? = when {
        bidder -> RectF(X(330f), Y(200f), X(910f), Y(310f))
        style == "bv3" -> RectF(X(320f), Y(190f), X(900f), Y(300f))
        adv -> RectF(X(250f), Y(215f), X(690f), Y(315f))
        else -> RectF(X(120f), Y(200f), X(900f), Y(320f))
    }
    override fun controlAt(x: Float, y: Float): Boolean = menuR.around(x, y) || keys.any { it.rect.around(x, y, it.rect.height() * 0.1f) } || cards.any { it.rect.around(x, y, it.rect.height() * 0.1f) }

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
