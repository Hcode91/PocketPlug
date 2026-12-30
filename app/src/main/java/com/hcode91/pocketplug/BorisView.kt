package com.hcode91.pocketplug

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.*
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.View
import kotlin.math.min
import kotlin.math.sin

/**
 * The Applied Concepts chess computers, from photos. Neither has a board of its own that it
 * can see: you play on a real one and type the moves. No maker's or model name is drawn.
 *
 *  - Boris (1978): a hinged walnut box. At the back, a brown display housing with eight red
 *    16-segment digits behind a dark window ("from" / "to" over it, "hrs" "min" "sec" under);
 *    at the front, a brown plate with a dark card holding the 4 x 4 black keys (labels printed
 *    under each, red piece symbols under the letter keys) and the Reset / ON / OFF slide.
 *  - Boris Diplomat (1979, dpl): a blue case with the display hood (eight red 7-segment
 *    digits) at the back left, the pegged travel board under a clear lid at the back right
 *    and, at the front, a light membrane card printed as a 3 x 8 checkerboard: every square
 *    is a key, the blue ones and the light ones, labelled on the square (some blue squares are
 *    blank and do nothing). RESET is one of the squares.
 *
 * The core's frame: [d * 16 + s] = brightness of digit d (left to right) segment s (MAME's
 * 16-segment order, or a-g). Keys go back as input bits by pad position (see boris.h:
 * 0-3 G7 H8 9/SET CE, 4-7 D4 E5 F6 TIME, 8-11 A1 B2 C3 RANK, 12-15 0 - B/W ENTER), bit 16 = RESET.
 */
@SuppressLint("ViewConstructor")
class BorisView(ctx: Context, private val dpl: Boolean) : View(ctx), SkinPicture {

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
    private fun R(l: Float, t: Float, r: Float, b: Float) = RectF(X(l), Y(t), X(r), Y(b))

    /** A key: design-space rect, input bit (-1 = blank), the label and the piece symbol under it. */
    private class Key(val l: Float, val t: Float, val r: Float, val b: Float, val bit: Int, val label: String,
                      val piece: String = "", val blue: Boolean = false)

    private val keys: List<Key> = if (!dpl) {
        // Boris: 4 x 4 black keys, labels under each
        val names = arrayOf("G•7", "H•8", "SET", "CE", "D•4", "E•5", "F•6", "TIME",
            "A•1", "B•2", "C•3", "RANK", "0", "–", "B/W", "ENTER")
        val pieces = arrayOf("", "", "", "", "♖", "♕", "♔", "", "♙", "♘", "♗", "", "", "", "", "")
        List(16) { i ->
            val c = i % 4; val r = i / 4
            val x = 150f + c * 135f; val y = 905f + r * 135f
            Key(x, y, x + 100f, y + 52f, i, names[i], pieces[i])
        }
    } else {
        // Diplomat: the 3 x 8 checkerboard card; bit, label, piece per square, row by row
        val cells = arrayOf(
            arrayOf(Triple(-1, "", ""), Triple(0, "G 7", ""), Triple(1, "H 8", ""), Triple(2, "9/SET", ""),
                Triple(12, "0", ""), Triple(14, "B/W", ""), Triple(-1, "", ""), Triple(16, "RESET", "")),
            arrayOf(Triple(7, "TIME", ""), Triple(4, "D 4", "♖"), Triple(5, "E 5", "♕"), Triple(6, "F 6", "♔"),
                Triple(-1, "", ""), Triple(13, "–", ""), Triple(3, "CE", ""), Triple(-1, "", "")),
            arrayOf(Triple(-1, "", ""), Triple(8, "A 1", "♙"), Triple(9, "B 2", "♘"), Triple(10, "C 3", "♗"),
                Triple(-1, "", ""), Triple(11, "RANK", ""), Triple(-1, "", ""), Triple(15, "ENTER", "")),
        )
        val out = ArrayList<Key>()
        for (r in 0 until 3) for (c in 0 until 8) {
            val (bit, label, piece) = cells[r][c]
            val x = 105f + c * 99f; val y = 1010f + r * 112f
            out += Key(x, y, x + 93f, y + 104f, bit, label, piece, blue = (r + c) % 2 == 0)
        }
        out
    }
    private val resetSlide = RectF(); private val menuR = RectF()

    fun updateFrame(px: IntArray) {
        if (px.size < 128) return
        var changed = false
        for (i in 0 until 128) { val v = px[i] and 0xff; if (seg[i] != v) { seg[i] = v; changed = true } }
        if (changed) postInvalidate()
    }

    override fun onSizeChanged(w: Int, h: Int, ow: Int, oh: Int) {
        sc = min(w / 1000f, h / 1500f)
        ox = (w - 1000f * sc) / 2f; oy = (h - 1500f * sc) / 2f
        resetSlide.set(R(735f, 900f, 860f, 1010f))
        menuR.set(if (dpl) R(770f, 1380f, 900f, 1440f) else R(820f, 1390f, 950f, 1450f))
    }

    override fun onDraw(c: Canvas) {
        paint.color = Color.BLACK     // what the last drawing left (a see-through colour) would dim the first shaded part
        backdrop(c, 0xFF15120F.toInt())
        if (dpl) drawDiplomat(c) else drawBoris(c)
        paint.color = 0x66000000; c.drawRoundRect(menuR, 10f * sc, 10f * sc, paint)
        text.color = 0xCCFFFFFF.toInt(); text.textSize = 26f * sc
        c.drawText("MENU", menuR.centerX(), menuR.centerY() + 9f * sc, text)
    }

    // ---------------------------------------------------------------- Boris

    private fun wood(c: Canvas, r: RectF, base: Int, dark: Int) {
        paint.shader = LinearGradient(r.left, 0f, r.right, 0f, intArrayOf(dark, base, dark), floatArrayOf(0f, 0.5f, 1f), Shader.TileMode.CLAMP)
        c.drawRect(r, paint); paint.shader = null
        stroke.color = 0x26000000; stroke.strokeWidth = 3f * sc
        var y = r.top + 14f * sc; var i = 0
        while (y < r.bottom) {
            c.drawLine(r.left, y, r.right, y + 10f * sc * sin(i * 1.3f), stroke)
            y += 26f * sc; i++
        }
    }

    private fun drawBoris(c: Canvas) {
        // the box: walnut walls round a recessed floor
        wood(c, R(30f, 230f, 970f, 1470f), 0xFF5E3E26.toInt(), 0xFF3E2716.toInt())
        wood(c, R(70f, 270f, 930f, 1430f), 0xFF4A2F1C.toInt(), 0xFF35200F.toInt())
        // display housing
        paint.color = 0xFF6B4A33.toInt(); c.drawRect(R(70f, 270f, 930f, 640f), paint)
        paint.color = 0xFF5A3C28.toInt(); c.drawRect(R(70f, 270f, 930f, 360f), paint)
        paint.color = 0xFF3A2416.toInt()
        for (p in listOf(PointF(110f, 300f), PointF(890f, 300f))) c.drawCircle(X(p.x), Y(p.y), 9f * sc, paint)
        // the window
        paint.color = 0xFF140A0C.toInt(); c.drawRect(R(100f, 395f, 900f, 600f), paint)
        paint.color = 0xFF1E0E10.toInt(); c.drawRect(R(100f, 395f, 900f, 420f), paint)
        text.color = 0xFFCFC6BE.toInt(); text.textSize = 30f * sc; text.isFakeBoldText = false
        text.typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
        c.drawText("from", X(225f), Y(445f), text); c.drawText("to", X(410f), Y(445f), text)
        c.drawText("hrs", X(225f), Y(588f), text); c.drawText("min", X(410f), Y(588f), text); c.drawText("sec", X(600f), Y(588f), text)
        text.typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        for (d in 0 until 8) drawDigit(c, 135f + d * 96f, 455f, d, 48f, 42f)
        // keypad plate and card
        paint.color = 0xFF7A5238.toInt(); c.drawRect(R(70f, 690f, 930f, 1430f), paint)
        paint.color = 0xFF5E3E28.toInt(); c.drawRect(R(70f, 690f, 930f, 720f), paint)
        paint.color = 0xFF2E2420.toInt(); c.drawRoundRect(R(110f, 760f, 900f, 1400f), 10f * sc, 10f * sc, paint)
        // keys
        for (k in keys) {
            val down = mask and (1 shl k.bit) != 0
            val r = R(k.l, k.t, k.r, k.b)
            paint.color = 0xFF060606.toInt(); c.drawRoundRect(r.left, r.top + 5f * sc, r.right, r.bottom + 5f * sc, 8f * sc, 8f * sc, paint)
            paint.color = if (down) 0xFF050505.toInt() else 0xFF1C1C1E.toInt()
            val off = if (down) 4f * sc else 0f
            c.drawRoundRect(r.left, r.top + off, r.right, r.bottom + off, 8f * sc, 8f * sc, paint)
            stroke.color = 0x33FFFFFF; stroke.strokeWidth = 2f * sc
            c.drawLine(r.left + 8f * sc, r.top + 6f * sc + off, r.right - 8f * sc, r.top + 6f * sc + off, stroke)
            text.color = 0xFFEDEDED.toInt(); text.textSize = 30f * sc
            c.drawText(k.label, r.centerX(), Y(k.b + 42f), text)
            if (k.piece.isNotEmpty()) {
                text.color = 0xFFE0453A.toInt(); text.textSize = 30f * sc
                c.drawText(k.piece, r.centerX(), Y(k.b + 74f), text)
            }
        }
        // Reset / ON / OFF slide (the reset end is spring-loaded: hold it)
        val held = mask and (1 shl 16) != 0
        text.color = 0xFFEDEDED.toInt(); text.textSize = 28f * sc; text.textAlign = Paint.Align.RIGHT
        c.drawText("Reset", X(820f), Y(880f), text)
        c.drawText("ON", X(820f), Y(950f), text); c.drawText("OFF", X(820f), Y(1010f), text)
        text.textAlign = Paint.Align.CENTER
        paint.color = 0xFF0C0C0C.toInt(); c.drawRoundRect(R(840f, 850f, 880f, 1020f), 6f * sc, 6f * sc, paint)
        paint.color = 0xFF3A3A3A.toInt()
        val ky = if (held) 860f else 920f
        c.drawRoundRect(R(843f, ky, 877f, ky + 50f), 5f * sc, 5f * sc, paint)
        stroke.color = 0xFF5A5A5A.toInt(); stroke.strokeWidth = 2f * sc
        for (i in 0 until 4) c.drawLine(X(848f), Y(ky + 10f + i * 10f), X(872f), Y(ky + 10f + i * 10f), stroke)
        // the line-drawn king in the corner
        stroke.color = 0xFFD8D0C4.toInt(); stroke.strokeWidth = 3f * sc
        val kx = 830f; val kb = 1360f
        c.drawLine(X(kx), Y(kb - 230f), X(kx), Y(kb - 200f), stroke)
        c.drawLine(X(kx - 14f), Y(kb - 216f), X(kx + 14f), Y(kb - 216f), stroke)
        c.drawOval(R(kx - 22f, kb - 200f, kx + 22f, kb - 160f), stroke)
        c.drawLine(X(kx - 18f), Y(kb - 160f), X(kx - 30f), Y(kb - 40f), stroke)
        c.drawLine(X(kx + 18f), Y(kb - 160f), X(kx + 30f), Y(kb - 40f), stroke)
        c.drawRoundRect(R(kx - 48f, kb - 40f, kx + 48f, kb), 6f * sc, 6f * sc, stroke)
        for (i in 0 until 5) c.drawLine(X(kx - 60f - i * 14f), Y(kb - 30f - i * 30f), X(kx - 40f - i * 14f), Y(kb - 30f - i * 30f), stroke)
    }

    // ---------------------------------------------------------------- Diplomat

    private fun drawDiplomat(c: Canvas) {
        val body = R(40f, 140f, 960f, 1450f)
        paint.color = 0x66000000; c.drawRoundRect(body.left + 8f * sc, body.top + 12f * sc, body.right + 8f * sc, body.bottom + 12f * sc, 30f * sc, 30f * sc, paint)
        paint.shader = LinearGradient(0f, body.top, 0f, body.bottom, 0xFF3B66A8.toInt(), 0xFF2C5394.toInt(), Shader.TileMode.CLAMP)
        c.drawRoundRect(body, 30f * sc, 30f * sc, paint); paint.shader = null
        stroke.color = 0xFF22447A.toInt(); stroke.strokeWidth = 4f * sc; c.drawRoundRect(body, 30f * sc, 30f * sc, stroke)
        // display hood with the red window
        paint.color = 0xFF34609E.toInt(); c.drawRoundRect(R(90f, 190f, 500f, 640f), 26f * sc, 26f * sc, paint)
        paint.color = 0xFF2A5190.toInt(); c.drawRoundRect(R(110f, 210f, 480f, 330f), 22f * sc, 22f * sc, paint)
        paint.color = 0xFF180404.toInt(); c.drawRoundRect(R(105f, 370f, 490f, 560f), 14f * sc, 14f * sc, paint)
        paint.color = 0xFF3A0808.toInt(); c.drawRect(R(130f, 395f, 465f, 535f), paint)
        for (d in 0 until 8) drawDigit(c, 150f + d * 39f, 410f, d, 24f, 46f)
        // the pegged travel board under its clear lid
        val board = R(560f, 180f, 925f, 640f)
        paint.color = 0xFF1E3A6A.toInt(); c.drawRoundRect(board, 12f * sc, 12f * sc, paint)
        val bw = (board.width() - 40f * sc) / 8f; val bh = (board.height() - 60f * sc) / 8f
        for (r in 0 until 8) for (cc in 0 until 8) {
            val cx = board.left + 20f * sc + (cc + 0.5f) * bw; val cy = board.top + 30f * sc + (r + 0.5f) * bh
            paint.color = 0xFF0E1E3A.toInt(); c.drawCircle(cx, cy, 5f * sc, paint)
            if (r < 2 || r > 5) {
                paint.color = if (r < 2) 0xFF141414.toInt() else 0xFFE8E8E4.toInt()
                c.drawCircle(cx, cy - 6f * sc, (if (r == 0 || r == 7) 15f else 12f) * sc, paint)
            }
        }
        paint.color = 0x33C8D8F0; c.drawRoundRect(board, 12f * sc, 12f * sc, paint)
        stroke.color = 0x88AAC4E8.toInt(); stroke.strokeWidth = 4f * sc; c.drawRoundRect(board, 12f * sc, 12f * sc, stroke)
        // the name plate, left blank
        paint.color = 0xFF2E5698.toInt(); c.drawRoundRect(R(110f, 690f, 480f, 800f), 14f * sc, 14f * sc, paint)
        // keypad recess and the checkerboard card
        paint.color = 0xFF2A4F8E.toInt(); c.drawRoundRect(R(70f, 880f, 930f, 1380f), 22f * sc, 22f * sc, paint)
        paint.color = 0xFFBCC8D8.toInt(); c.drawRoundRect(R(90f, 990f, 910f, 1360f), 10f * sc, 10f * sc, paint)
        for (k in keys) {
            val down = k.bit >= 0 && mask and (1 shl k.bit) != 0
            val r = R(k.l, k.t, k.r, k.b)
            if (k.blue) {
                paint.color = if (down) 0xFF1E4C8C.toInt() else 0xFF2F6BB8.toInt()
                c.drawRoundRect(r, 14f * sc, 14f * sc, paint)
            } else if (down) {
                paint.color = 0xFF9AA8BC.toInt(); c.drawRoundRect(r, 14f * sc, 14f * sc, paint)
            }
            if (k.label.isEmpty()) continue
            text.color = if (k.blue) 0xFFF2F6FC.toInt() else 0xFF2A5AA8.toInt()
            text.textSize = (if (k.label.length > 3) 24f else 34f) * sc
            val ly = if (k.piece.isEmpty()) r.centerY() + text.textSize * 0.36f else r.top + 44f * sc
            c.drawText(k.label, r.centerX(), ly, text)
            if (k.piece.isNotEmpty()) {
                text.color = 0xFFD8B03A.toInt(); text.textSize = 30f * sc
                c.drawText(k.piece, r.centerX(), r.top + 88f * sc, text)
            }
        }
    }

    // ---------------------------------------------------------------- digits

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

    private fun drawDigit(c: Canvas, x: Float, y: Float, d: Int, w: Float, h: Float) {
        val bars = if (dpl) bars7 else bars16
        stroke.strokeWidth = (if (dpl) 6f else 6f) * sc
        for ((s, b) in bars.withIndex()) {
            val v = seg[d * 16 + s]
            stroke.color = if (v > 0) Color.argb(70 + v * 185 / 255, 255, 40, 30) else 0x14FF4030
            fun px(ux: Float, uy: Float) = X(x + ux * w + (2f - uy) * w * 0.1f)
            c.drawLine(px(b[0], b[1]), Y(y + b[1] * h), px(b[2], b[3]), Y(y + b[3] * h), stroke)
        }
    }

    // ---------------------------------------------------------------- touch

    private fun keyAt(x: Float, y: Float): Int {
        for (k in keys) {
            if (k.bit < 0) continue
            // Boris: the label under a key counts as the key too
            val hit = if (dpl) R(k.l, k.t, k.r, k.b) else R(k.l - 15f, k.t - 15f, k.r + 15f, k.b + 40f)
            if (hit.contains(x, y)) return 1 shl k.bit
        }
        if (!dpl && resetSlide.contains(x, y)) return 1 shl 16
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

    // ---- the screen at another size (SkinFrame) ----
    override val keepsShape get() = true
    override fun pictureArea(): RectF? = if (dpl) R(105f, 370f, 490f, 560f) else R(100f, 395f, 900f, 600f)
    override fun controlAt(x: Float, y: Float): Boolean = menuR.around(x, y) || keyAt(x, y) != 0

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
