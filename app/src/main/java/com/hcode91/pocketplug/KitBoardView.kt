package com.hcode91.pocketplug

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.*
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.View
import kotlin.math.min

/**
 * Single-board microcomputer kits, drawn as the bare board:
 *
 *  - "acrnsys1": the 1979 keyboard/display card - green board with its
 *    chips on the left, the white key panel on the right with the
 *    nine-digit bubble LED display (the left digit isn't wired), the 25
 *    cream keys and the edge connector.
 *
 *  - "bob85": placeholder (no photo yet) for the 1984 8085 trainer - a green
 *    board with the CPU and ROM/RAM chips along the top, six red 7-segment
 *    digits, the 4x4 hex pad and the GO / SMEM / REC / VEK1 / VEK2 / NEXT
 *    column plus RESET.
 *
 *  - "kim1": the 1976 board - dark green with its white ceramic chips, the six
 *    red digits and the black pad of 23 keys with the single-step switch.
 *    Drawn without a photo.
 *
 * The core's frame is a status block: [d * 8 + segment] = brightness of
 * segment a-g / dp of digit d (MAME's digit numbering). Keys go back as
 * input bits (see acrnsys1.h). No maker's name or logo is drawn.
 */
class KitBoardView(ctx: Context, private val style: String) : View(ctx), SkinPicture {

    var onInput: ((Int) -> Unit)? = null
    var onMenu: (() -> Unit)? = null

    private val seg = IntArray(64)
    private var keyMask = 0
    private val pointers = HashMap<Int, Int>()

    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    private val text = Paint(Paint.ANTI_ALIAS_FLAG).apply { textAlign = Paint.Align.CENTER; typeface = Typeface.SANS_SERIF }

    // the board is laid out in a 2048 x 1365 space, scaled to fit
    private var sc = 1f
    private var ox = 0f
    private var oy = 0f
    private val menuR = RectF()

    private data class Key(val cx: Float, val cy: Float, val label: String, val bit: Int)
    private val kim = style == "kim1"
    /** the KIM-1's switch stays where it's put */
    private var single = false
    private val keys = if (style == "bob85") bobKeys() else if (style == "kim1") kimKeys() else ArrayList<Key>().apply {
        val xs = floatArrayOf(860f, 1010f, 1158f, 1305f, 1510f, 1655f)
        val ys = floatArrayOf(635f, 780f, 925f, 1072f)
        val labels = arrayOf(
            arrayOf("c", "d", "e", "f", "m", "l"),
            arrayOf("8", "9", "a", "b", "g", "r"),
            arrayOf("4", "5", "6", "7", "p", "^"),
            arrayOf("0", "1", "2", "3", "s", "v"))
        val cmdBits = mapOf("m" to 16, "g" to 17, "p" to 18, "s" to 19, "l" to 20, "r" to 21, "^" to 22, "v" to 23)
        for (r in 0 until 4) for (c in 0 until 6) {
            val l = labels[r][c]
            val bit = if (c < 4) l.toInt(16) else cmdBits.getValue(l)
            add(Key(xs[c], ys[r], l, bit))
        }
        add(Key(1662f, 482f, "rst", 24))
    }

    private fun bobKeys() = ArrayList<Key>().apply {
        // hex pad: C D E F / 8 9 A B / 4 5 6 7 / 0 1 2 3, commands in two columns on the right
        val xs = floatArrayOf(560f, 740f, 920f, 1100f)
        val ys = floatArrayOf(640f, 810f, 980f, 1150f)
        val rows = arrayOf(intArrayOf(12, 13, 14, 15), intArrayOf(8, 9, 10, 11), intArrayOf(4, 5, 6, 7), intArrayOf(0, 1, 2, 3))
        for (r in 0 until 4) for (c in 0 until 4) add(Key(xs[c], ys[r], "%X".format(rows[r][c]), rows[r][c]))
        add(Key(1360f, 640f, "VEK1", 19)); add(Key(1560f, 640f, "VEK2", 20))
        add(Key(1360f, 810f, "REC", 18)); add(Key(1560f, 810f, "SMEM", 17))
        add(Key(1360f, 980f, "GO", 16)); add(Key(1560f, 980f, "NEXT", 21))
        add(Key(1560f, 1150f, "RESET", 24))
    }

    private fun kimKeys() = ArrayList<Key>().apply {
        val xs = floatArrayOf(1290f, 1455f, 1620f, 1785f)
        val rows = listOf(listOf("GO" to 19, "ST" to 21, "RS" to 22, "SST" to 23), listOf("AD" to 16, "DA" to 17, "PC" to 20, "+" to 18),
            listOf("C" to 12, "D" to 13, "E" to 14, "F" to 15), listOf("8" to 8, "9" to 9, "A" to 10, "B" to 11), listOf("4" to 4, "5" to 5, "6" to 6, "7" to 7), listOf("0" to 0, "1" to 1, "2" to 2, "3" to 3))
        for ((r, row) in rows.withIndex()) for ((i, k) in row.withIndex()) add(Key(xs[i], 480f + 148f * r, k.first, k.second))
    }
    /** a real keyboard's key as a bit, or 0 */
    fun keyBit(code: Int): Int = if (!kim) 0 else when (code) {
        in android.view.KeyEvent.KEYCODE_0..android.view.KeyEvent.KEYCODE_9 -> 1 shl (code - android.view.KeyEvent.KEYCODE_0)
        in android.view.KeyEvent.KEYCODE_NUMPAD_0..android.view.KeyEvent.KEYCODE_NUMPAD_9 -> 1 shl (code - android.view.KeyEvent.KEYCODE_NUMPAD_0)
        in android.view.KeyEvent.KEYCODE_A..android.view.KeyEvent.KEYCODE_F -> 1 shl (10 + code - android.view.KeyEvent.KEYCODE_A)
        android.view.KeyEvent.KEYCODE_ENTER, android.view.KeyEvent.KEYCODE_G, android.view.KeyEvent.KEYCODE_BUTTON_START -> 1 shl 19
        android.view.KeyEvent.KEYCODE_MINUS, android.view.KeyEvent.KEYCODE_DPAD_LEFT -> 1 shl 16; android.view.KeyEvent.KEYCODE_EQUALS, android.view.KeyEvent.KEYCODE_DPAD_RIGHT -> 1 shl 17
        android.view.KeyEvent.KEYCODE_DPAD_UP, android.view.KeyEvent.KEYCODE_PLUS, android.view.KeyEvent.KEYCODE_NUMPAD_ADD -> 1 shl 18
        android.view.KeyEvent.KEYCODE_P -> 1 shl 20; android.view.KeyEvent.KEYCODE_S -> 1 shl 21; android.view.KeyEvent.KEYCODE_R -> 1 shl 22
        else -> 0
    }

    fun updateFrame(px: IntArray) {
        if (px.size < 64) return
        var changed = false
        for (i in 0 until 64) if (seg[i] != px[i]) { seg[i] = px[i]; changed = true }
        if (changed) postInvalidate()
    }

    override fun onSizeChanged(w: Int, h: Int, ow: Int, oh: Int) {
        val menuW = min(w * 0.12f, 220f)
        sc = min((w - menuW * 1.1f) / 2048f, h / 1365f)
        ox = (w - menuW * 1.1f - 2048f * sc) / 2f
        oy = (h - 1365f * sc) / 2f
        // upright, the KIM-1 shows the part with the digits and keys: the rest of the board lies to the left of the screen
        if (kim && h > w) { sc = min(w / 740f, (h - menuW * 0.7f) / 1260f); ox = w / 2f - 1540f * sc; oy = (h + menuW * 0.6f - 1260f * sc) / 2f - 90f * sc }
        menuR.set(w - menuW, h * 0.04f, w - menuW * 0.08f, h * 0.04f + menuW * 0.5f)
    }

    private fun X(v: Float) = ox + v * sc
    private fun Y(v: Float) = oy + v * sc
    private fun rect(l: Float, t: Float, r: Float, b: Float) = RectF(X(l), Y(t), X(r), Y(b))

    override fun onDraw(c: Canvas) {
        backdrop(c, 0xFF15171A.toInt())
        if (style == "bob85") {
            drawBob(c)
        } else if (kim) {
            drawKim(c)
        } else {
        drawBoard(c)
        drawPanel(c)
        drawDisplay(c)
        drawKeys(c)
        }
        paint.color = 0xFF3A3D42.toInt(); c.drawRoundRect(menuR, 10f, 10f, paint)
        text.color = 0xFFE0E0E0.toInt(); text.textSize = menuR.height() * 0.34f; text.isFakeBoldText = true
        c.drawText("MENU", menuR.centerX(), menuR.centerY() + text.textSize * 0.36f, text)
        text.isFakeBoldText = false
    }

    private fun drawBoard(c: Canvas) {
        // board
        paint.color = 0xFF17703A.toInt()
        c.drawRoundRect(rect(55f, 95f, 1920f, 1250f), 14f * sc, 14f * sc, paint)
        // edge connector: cream strip and gold fingers
        paint.color = 0xFFE7E1C6.toInt(); c.drawRect(rect(1900f, 178f, 1975f, 1182f), paint)
        paint.color = 0xFFB9B9AE.toInt()
        for (i in 0 until 17) c.drawRoundRect(rect(1862f, 222f + i * 34f, 1905f, 244f + i * 34f), 6f * sc, 6f * sc, paint)
        // traces
        stroke.color = 0xFF27894C.toInt(); stroke.strokeWidth = 7f * sc
        val tr = Path()
        for (i in 0 until 12) {
            val y = 210f + i * 72f
            tr.moveTo(X(360f), Y(y)); tr.lineTo(X(700f), Y(y)); tr.lineTo(X(745f), Y(y + 30f))
        }
        for (i in 0 until 17) { tr.moveTo(X(1755f), Y(232f + i * 34f)); tr.lineTo(X(1862f), Y(232f + i * 34f)) }
        tr.moveTo(X(180f), Y(390f)); tr.lineTo(X(180f), Y(1150f))
        tr.moveTo(X(440f), Y(470f)); tr.lineTo(X(440f), Y(1150f))
        c.drawPath(tr, stroke)
        // chips (16 / 14 / 8 pin DIPs)
        fun dip(l: Float, t: Float, r: Float, b: Float, pins: Int, label: String) {
            paint.color = 0xFFC9CCCF.toInt()
            val n = pins / 2
            val step = (r - l - 20f) / n
            for (i in 0 until n) {
                c.drawRect(rect(l + 14f + i * step, t - 14f, l + 14f + i * step + step * 0.45f, t + 4f), paint)
                c.drawRect(rect(l + 14f + i * step, b - 4f, l + 14f + i * step + step * 0.45f, b + 14f), paint)
            }
            paint.color = 0xFF1C1C1E.toInt(); c.drawRoundRect(rect(l, t, r, b), 6f * sc, 6f * sc, paint)
            paint.color = 0xFF2C2C30.toInt(); c.drawCircle(X(l + 26f), Y((t + b) / 2f), 10f * sc, paint)
            text.color = 0xFFDDE8DD.toInt(); text.textSize = 30f * sc
            c.drawText(label, X(r + 40f), Y(t + 30f), text)
        }
        dip(110f, 240f, 345f, 350f, 14, "IC1")
        dip(435f, 240f, 670f, 350f, 16, "IC8")
        dip(110f, 525f, 345f, 635f, 14, "IC2")
        dip(460f, 525f, 680f, 635f, 14, "IC4")
        dip(130f, 790f, 360f, 900f, 14, "IC3")
        dip(470f, 790f, 690f, 900f, 14, "IC5")
        dip(232f, 1060f, 345f, 1155f, 8, "IC7")
        dip(470f, 1060f, 690f, 1165f, 14, "IC6")
        // resistors
        fun res(x1: Float, y: Float, x2: Float, bands: IntArray) {
            stroke.color = 0xFFB8BCC0.toInt(); stroke.strokeWidth = 5f * sc
            c.drawLine(X(x1), Y(y), X(x2), Y(y), stroke)
            paint.color = 0xFFD9BE96.toInt()
            val m = (x1 + x2) / 2f
            c.drawRoundRect(rect(m - 55f, y - 15f, m + 55f, y + 15f), 14f * sc, 14f * sc, paint)
            for ((i, col) in bands.withIndex()) { paint.color = col; c.drawRect(rect(m - 38f + i * 22f, y - 15f, m - 28f + i * 22f, y + 15f), paint) }
        }
        val brown = 0xFF6B3A1E.toInt(); val red = 0xFFB0302A.toInt(); val yel = 0xFFE0B21E.toInt(); val vio = 0xFF7A3E8E.toInt(); val blk = 0xFF202020.toInt()
        res(140f, 420f, 290f, intArrayOf(brown, blk, yel, 0xFFC8A040.toInt()))
        res(140f, 655f, 290f, intArrayOf(red, red, brown, 0xFFC8A040.toInt()))
        res(540f, 420f, 700f, intArrayOf(yel, vio, yel, 0xFFC8A040.toInt()))
        res(540f, 448f, 700f, intArrayOf(brown, blk, red, 0xFFC8A040.toInt()))
        res(540f, 718f, 700f, intArrayOf(red, red, yel, 0xFFC8A040.toInt()))
        res(540f, 746f, 700f, intArrayOf(brown, blk, yel, 0xFFC8A040.toInt()))
        res(180f, 935f, 330f, intArrayOf(brown, blk, red, 0xFFC8A040.toInt()))
        res(180f, 965f, 330f, intArrayOf(red, vio, brown, 0xFFC8A040.toInt()))
        res(470f, 980f, 640f, intArrayOf(yel, vio, red, 0xFFC8A040.toInt()))
        res(500f, 1190f, 660f, intArrayOf(brown, blk, yel, 0xFFC8A040.toInt()))
        // capacitors: orange discs, the blue electrolytic
        paint.color = 0xFFC7783C.toInt()
        c.drawOval(rect(160f, 120f, 290f, 160f), paint)
        c.drawOval(rect(225f, 445f, 330f, 485f), paint)
        c.drawOval(rect(365f, 800f, 440f, 900f), paint)
        c.drawOval(rect(335f, 975f, 445f, 1080f), paint)
        c.drawOval(rect(375f, 630f, 430f, 680f), paint)
        c.drawOval(rect(590f, 935f, 640f, 965f), paint)
        c.drawOval(rect(160f, 1110f, 240f, 1160f), paint)
        paint.color = 0xFF2F6FB8.toInt(); c.drawRoundRect(rect(145f, 685f, 320f, 755f), 20f * sc, 20f * sc, paint)
        paint.color = 0xFFDDE6F0.toInt(); c.drawRect(rect(150f, 685f, 170f, 755f), paint)
        // power leads
        stroke.color = 0xFFB0281E.toInt(); stroke.strokeWidth = 8f * sc
        c.drawLine(X(1840f), Y(1240f), X(2040f), Y(1245f), stroke)
        stroke.color = 0xFF151515.toInt()
        c.drawLine(X(1840f), Y(1255f), X(2040f), Y(1262f), stroke)
        // nylon mounting screws
        for ((x, y) in listOf(110f to 160f, 1880f to 155f, 1870f to 1190f, 125f to 1195f)) {
            paint.color = 0xFFD6DDD2.toInt(); c.drawCircle(X(x), Y(y), 26f * sc, paint)
            stroke.color = 0xFFAAB2A6.toInt(); stroke.strokeWidth = 4f * sc; c.drawCircle(X(x), Y(y), 26f * sc, stroke)
        }
    }

    private fun drawPanel(c: Canvas) {
        paint.color = 0xFFE9EAE6.toInt()
        c.drawRect(rect(755f, 160f, 1752f, 1218f), paint)
        // panel screws
        for ((x, y) in listOf(1700f to 212f, 815f to 1168f, 1690f to 1162f)) {
            paint.color = 0xFFDCE3DA.toInt(); c.drawCircle(X(x), Y(y), 24f * sc, paint)
            stroke.color = 0xFFA9B0A6.toInt(); stroke.strokeWidth = 3f * sc; c.drawCircle(X(x), Y(y), 24f * sc, stroke)
            c.drawLine(X(x - 14f), Y(y), X(x + 14f), Y(y), stroke)
        }
        // ribbon cable under the display
        paint.color = 0xFFA8AAAC.toInt()
        c.drawRoundRect(rect(838f, 432f, 1338f, 520f), 30f * sc, 30f * sc, paint)
        stroke.color = 0xFF8E9092.toInt(); stroke.strokeWidth = 3f * sc
        var x = 852f
        while (x < 1330f) { c.drawLine(X(x), Y(440f), X(x), Y(512f), stroke); x += 14f }
    }

    // segment shapes inside one lens (unit square, a-g)
    private val segLines = arrayOf(
        floatArrayOf(0.30f, 0.20f, 0.72f, 0.20f), floatArrayOf(0.74f, 0.23f, 0.70f, 0.48f),
        floatArrayOf(0.70f, 0.53f, 0.66f, 0.78f), floatArrayOf(0.26f, 0.80f, 0.64f, 0.80f),
        floatArrayOf(0.30f, 0.53f, 0.26f, 0.78f), floatArrayOf(0.34f, 0.23f, 0.30f, 0.48f),
        floatArrayOf(0.31f, 0.50f, 0.69f, 0.50f))

    private fun drawDisplay(c: Canvas) {
        // rusty mounting bar, dark carrier board, clear plastic window
        paint.color = 0xFF7A4A2E.toInt(); c.drawRect(rect(772f, 232f, 1345f, 268f), paint)
        paint.color = 0xFF2A4038.toInt(); c.drawRoundRect(rect(762f, 262f, 1352f, 430f), 8f * sc, 8f * sc, paint)
        paint.color = 0xFFCFD8D6.toInt(); c.drawRoundRect(rect(782f, 285f, 1340f, 395f), 10f * sc, 10f * sc, paint)
        paint.color = 0xFFB89A5A.toInt()
        for (i in 0 until 18) c.drawRect(rect(790f + i * 30f, 398f, 802f + i * 30f, 428f), paint)
        val order = intArrayOf(-1, 1, 2, 3, 4, 5, 6, 7, 0)     // left digit isn't wired
        for (i in 0 until 9) {
            val cx = 838f + i * 63.5f
            val cy = 340f
            paint.color = 0xFFF2F0EE.toInt(); c.drawOval(rect(cx - 28f, cy - 36f, cx + 28f, cy + 36f), paint)
            stroke.color = 0xFFB7BBC0.toInt(); stroke.strokeWidth = 2.5f * sc
            c.drawOval(rect(cx - 28f, cy - 36f, cx + 28f, cy + 36f), stroke)
            val d = order[i]
            val l = cx - 28f; val t = cy - 36f
            stroke.strokeCap = Paint.Cap.ROUND
            for (s in 0 until 7) {
                val b = if (d < 0) 0 else seg[d * 8 + s]
                stroke.strokeWidth = 7f * sc
                stroke.color = if (b > 0) Color.argb(55 + b * 200 / 255, 255, 30, 20) else 0x18FF6060
                val p = segLines[s]
                c.drawLine(X(l + p[0] * 56f), Y(t + p[1] * 72f), X(l + p[2] * 56f), Y(t + p[3] * 72f), stroke)
            }
            val dp = if (d < 0) 0 else seg[d * 8 + 7]
            paint.color = if (dp > 0) Color.argb(55 + dp * 200 / 255, 255, 30, 20) else 0x18FF6060
            c.drawCircle(X(l + 0.80f * 56f), Y(t + 0.83f * 72f), 4.5f * sc, paint)
            stroke.strokeCap = Paint.Cap.BUTT
        }
    }

    private fun drawBob(c: Canvas) {
        // board, edge connector, chips along the top
        paint.color = 0xFF1E6B3C.toInt(); c.drawRoundRect(rect(80f, 70f, 1960f, 1290f), 16f * sc, 16f * sc, paint)
        paint.color = 0xFFC9A64A.toInt()
        for (i in 0 until 22) c.drawRect(rect(200f + i * 60f, 1290f, 230f + i * 60f, 1340f), paint)
        stroke.color = 0xFF2C8A50.toInt(); stroke.strokeWidth = 6f * sc
        for (i in 0 until 10) c.drawLine(X(140f), Y(560f + i * 70f), X(380f), Y(560f + i * 70f), stroke)
        fun chip(l: Float, t: Float, r: Float, b: Float, label: String) {
            paint.color = 0xFFC9CCCF.toInt()
            var x = l + 16f
            while (x < r - 16f) { c.drawRect(rect(x, t - 14f, x + 14f, t), paint); c.drawRect(rect(x, b, x + 14f, b + 14f), paint); x += 34f }
            paint.color = 0xFF1C1C1E.toInt(); c.drawRoundRect(rect(l, t, r, b), 6f * sc, 6f * sc, paint)
            text.color = 0xFFCFCFCF.toInt(); text.textSize = 30f * sc
            c.drawText(label, X((l + r) / 2f), Y((t + b) / 2f + 10f), text)
        }
        chip(140f, 140f, 820f, 240f, "8085A")
        chip(140f, 300f, 400f, 380f, "PROM"); chip(450f, 300f, 710f, 380f, "PROM"); chip(760f, 300f, 1020f, 380f, "PROM")
        chip(1080f, 140f, 1420f, 220f, "RAM"); chip(1480f, 140f, 1820f, 220f, "RAM")
        chip(1080f, 300f, 1360f, 380f, "LATCH"); chip(1420f, 300f, 1700f, 380f, "LATCH")
        paint.color = 0xFFB8BCC0.toInt(); c.drawRoundRect(rect(1760f, 290f, 1860f, 390f), 10f * sc, 10f * sc, paint)   // crystal
        // display window
        paint.color = 0xFF141414.toInt(); c.drawRoundRect(rect(480f, 420f, 1680f, 540f), 10f * sc, 10f * sc, paint)
        paint.color = 0xFF2A0806.toInt(); c.drawRect(rect(500f, 432f, 1660f, 528f), paint)
        for (d in 0 until 6) {
            val l = 540f + d * 185f + (if (d >= 4) 40f else 0f); val t = 438f
            stroke.strokeCap = Paint.Cap.ROUND
            for (sg in 0 until 7) {
                val b = seg[d * 8 + sg]
                stroke.strokeWidth = 11f * sc
                stroke.color = if (b > 0) Color.argb(60 + b * 195 / 255, 255, 36, 24) else 0x22FF5040
                val pt = segLines[sg]
                c.drawLine(X(l + pt[0] * 110f), Y(t + pt[1] * 86f), X(l + pt[2] * 110f), Y(t + pt[3] * 86f), stroke)
            }
            val dp = seg[d * 8 + 7]
            paint.color = if (dp > 0) Color.argb(60 + dp * 195 / 255, 255, 36, 24) else 0x22FF5040
            c.drawCircle(X(l + 0.82f * 110f), Y(t + 0.84f * 86f), 6f * sc, paint)
            stroke.strokeCap = Paint.Cap.BUTT
        }
        text.color = 0xFFDDE8DD.toInt(); text.textSize = 26f * sc
        c.drawText("ADDRESS", X(870f), Y(575f), text); c.drawText("DATA", X(1525f), Y(575f), text)
        // keys
        for (k in keys) {
            val down = keyMask and (1 shl k.bit) != 0
            val r = rect(k.cx - 72f, k.cy - 62f, k.cx + 72f, k.cy + 62f)
            paint.color = 0xFF0A0A0A.toInt(); c.drawRoundRect(RectF(r).apply { offset(0f, 7f * sc) }, 10f * sc, 10f * sc, paint)
            val base = when { k.bit == 24 -> 0xFFC0392B.toInt(); k.bit >= 16 -> 0xFF3B6FB0.toInt(); else -> 0xFF2B2B2E.toInt() }
            paint.color = base
            if (down) { r.offset(0f, 5f * sc); paint.alpha = 200 }
            c.drawRoundRect(r, 10f * sc, 10f * sc, paint)
            paint.alpha = 255
            text.color = Color.WHITE; text.textSize = (if (k.label.length > 1) 34f else 60f) * sc; text.isFakeBoldText = true
            c.drawText(k.label, X(k.cx), Y(k.cy + text.textSize / sc * 0.36f), text)
            text.isFakeBoldText = false
        }
    }

    private fun drawKim(c: Canvas) {
        paint.color = 0xFF14382A.toInt(); c.drawRoundRect(rect(70f, 60f, 1980f, 1305f), 14f * sc, 14f * sc, paint)
        // the two edge connectors at the left, and the board's tracks
        paint.color = 0xFFCBA650.toInt()
        for (k in 0..1) for (i in 0 until 22) c.drawRect(rect(20f, 120f + k * 600f + i * 25f, 92f, 134f + k * 600f + i * 25f), paint)
        stroke.color = 0xFF1F5540.toInt(); stroke.strokeWidth = 5f * sc
        for (i in 0 until 40) { val y = 110f + i * 29f; c.drawLine(X(100f), Y(y), X(300f + 90f * (i % 7)), Y(y), stroke); c.drawLine(X(300f + 90f * (i % 7)), Y(y), X(340f + 90f * (i % 7)), Y(y + 40f), stroke) }
        fun chip(l: Float, t: Float, r: Float, b: Float, label: String, white: Boolean) {
            paint.color = 0xFFC9CCCF.toInt(); var x = l + 12f
            while (x < r - 20f) { c.drawRect(rect(x, t - 12f, x + 12f, t), paint); c.drawRect(rect(x, b, x + 12f, b + 12f), paint); x += 30f }
            paint.color = if (white) 0xFFE8E4DA.toInt() else 0xFF1C1C1E.toInt(); c.drawRoundRect(rect(l, t, r, b), 6f * sc, 6f * sc, paint)
            if (white) { paint.color = 0xFFC9A64A.toInt(); c.drawRect(rect((l + r) / 2f - 55f, t + 18f, (l + r) / 2f + 55f, b - 18f), paint) }
            text.color = if (white) 0xFF2A2A2A.toInt() else 0xFFCFCFCF.toInt(); text.textSize = 26f * sc; c.drawText(label, X(l + 60f), Y((t + b) / 2f + 9f), text)
        }
        chip(180f, 130f, 740f, 245f, "6502", true); chip(180f, 320f, 740f, 435f, "6530", true); chip(180f, 510f, 740f, 625f, "6530", true)
        for (i in 0..7) chip(180f + 290f * (i % 2), 720f + 105f * (i / 2), 430f + 290f * (i % 2), 775f + 105f * (i / 2), "RAM", false)
        for (i in 0..4) chip(830f, 130f + 120f * i, 1060f, 190f + 120f * i, "74", false)
        paint.color = 0xFFB8BCC0.toInt(); c.drawRoundRect(rect(850f, 760f, 950f, 870f), 12f * sc, 12f * sc, paint)          // the crystal
        paint.color = 0xFF2F6FB8.toInt(); c.drawRoundRect(rect(830f, 960f, 1040f, 1030f), 18f * sc, 18f * sc, paint)
        // six digits, four and two
        paint.color = 0xFF0E0E0F.toInt(); c.drawRoundRect(rect(1190f, 120f, 1890f, 360f), 10f * sc, 10f * sc, paint)
        for (d in 0 until 6) {
            val l = 1215f + d * 105f + (if (d >= 4) 30f else 0f); val t = 150f
            paint.color = 0xFF2A0907.toInt(); c.drawRoundRect(rect(l, t, l + 96f, t + 180f), 6f * sc, 6f * sc, paint)
            stroke.strokeCap = Paint.Cap.ROUND
            for (sg in 0 until 7) {
                val b = seg[d * 8 + sg]; stroke.strokeWidth = 13f * sc
                stroke.color = if (b > 0) Color.argb(60 + b * 195 / 255, 255, 40, 26) else 0x22FF5040
                val pt = segLines[sg]; c.drawLine(X(l + pt[0] * 96f), Y(t + pt[1] * 180f), X(l + pt[2] * 96f), Y(t + pt[3] * 180f), stroke)
            }
            stroke.strokeCap = Paint.Cap.BUTT
        }
        // the black pad
        paint.color = 0xFF101011.toInt(); c.drawRoundRect(rect(1195f, 400f, 1880f, 1295f), 16f * sc, 16f * sc, paint)
        for (k in keys) {
            val down = keyMask and (1 shl k.bit) != 0
            if (k.bit == 23) {
                paint.color = 0xFF3A3A3D.toInt(); c.drawRoundRect(rect(k.cx - 62f, k.cy - 18f, k.cx + 62f, k.cy + 40f), 10f * sc, 10f * sc, paint)
                paint.color = if (single) 0xFFE5C65A.toInt() else 0xFFE8E6DE.toInt(); val x = if (single) k.cx - 30f else k.cx + 30f; c.drawRoundRect(rect(x - 26f, k.cy - 12f, x + 26f, k.cy + 34f), 8f * sc, 8f * sc, paint)
                text.color = Color.WHITE; text.textSize = 30f * sc; c.drawText(if (single) "SST ON" else "SST", X(k.cx), Y(k.cy - 32f), text); continue
            }
            val r = rect(k.cx - 70f, k.cy - 62f, k.cx + 70f, k.cy + 62f)
            paint.color = if (down) 0xFFE5C65A.toInt() else if (k.bit in 19..22 && k.bit != 20) 0xFF7A2A26.toInt() else if (k.bit >= 16) 0xFF4A4C52.toInt() else 0xFF2E2F33.toInt()
            if (down) r.offset(0f, 4f * sc)
            c.drawRoundRect(r, 12f * sc, 12f * sc, paint)
            text.color = if (down) 0xFF22221E.toInt() else Color.WHITE; text.textSize = (if (k.label.length > 1) 50f else 66f) * sc; text.isFakeBoldText = true
            c.drawText(k.label, X(k.cx), Y(k.cy + 22f), text); text.isFakeBoldText = false
        }
    }

    private fun drawKeys(c: Canvas) {
        text.color = 0xFF151515.toInt(); text.textSize = 62f * sc
        for (k in keys) {
            val down = keyMask and (1 shl k.bit) != 0
            val r = rect(k.cx - 55f, k.cy - 34f, k.cx + 55f, k.cy + 34f)
            paint.color = 0xFF9C977A.toInt(); c.drawRoundRect(RectF(r).apply { offset(0f, 6f * sc) }, 8f * sc, 8f * sc, paint)
            paint.color = if (down) 0xFFE2D69C.toInt() else 0xFFF6EBB2.toInt()
            if (down) r.offset(0f, 4f * sc)
            c.drawRoundRect(r, 8f * sc, 8f * sc, paint)
            val ly = if (k.bit == 24) k.cy - 62f else k.cy - 62f
            val lab = when (k.label) { "^" -> "Λ"; "v" -> "V"; else -> k.label }
            c.drawText(lab, X(k.cx), Y(ly), text)
        }
    }

    // ---- touch ----
    private fun keyAt(x: Float, y: Float): Int {
        for (k in keys) {
            val hit = if (kim) RectF(X(k.cx - 82f), Y(k.cy - 73f), X(k.cx + 82f), Y(k.cy + 73f)) else if (style == "bob85") RectF(X(k.cx - 84f), Y(k.cy - 76f), X(k.cx + 84f), Y(k.cy + 76f))
                else RectF(X(k.cx - 72f), Y(k.cy - 90f), X(k.cx + 72f), Y(k.cy + 50f))
            if (hit.contains(x, y)) return 1 shl k.bit
        }
        return 0
    }

    private fun updateKeys() {
        var m = 0
        for (v in pointers.values) m = m or v
        if (kim) m = m and (1 shl 23).inv() or (if (single) 1 shl 23 else 0)
        if (m != keyMask) {
            if (m and keyMask.inv() != 0) performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
            keyMask = m
            onInput?.invoke(m)
            invalidate()
        }
    }

    // ---- the screen at another size (SkinFrame) ----
    override val keepsShape get() = true
    override fun pictureArea(): RectF? = if (kim) rect(1190f, 120f, 1890f, 360f) else if (style == "bob85") rect(480f, 420f, 1680f, 540f) else rect(762f, 262f, 1352f, 430f)
    override fun controlAt(x: Float, y: Float): Boolean = menuR.around(x, y) || keyAt(x, y) != 0

    @SuppressLint("ClickableViewAccessibility")
    override fun onTouchEvent(e: MotionEvent): Boolean {
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN, MotionEvent.ACTION_POINTER_DOWN -> {
                val i = e.actionIndex; val x = e.getX(i); val y = e.getY(i)
                if (menuR.contains(x, y)) { onMenu?.invoke(); return true }
                val k = keyAt(x, y)
                if (kim && k == 1 shl 23) { single = !single; updateKeys(); return true }
                if (k != 0) { pointers[e.getPointerId(i)] = k; updateKeys() }
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_POINTER_UP -> { pointers.remove(e.getPointerId(e.actionIndex)); updateKeys() }
            MotionEvent.ACTION_CANCEL -> { pointers.clear(); updateKeys() }
        }
        return true
    }
}
