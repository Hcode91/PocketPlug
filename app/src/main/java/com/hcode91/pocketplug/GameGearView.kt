package com.hcode91.pocketplug

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.*
import android.view.HapticFeedbackConstants
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.View
import kotlin.math.abs
import kotlin.math.hypot

/** Input bits of the Game Gear core (cores/gamegear/gamegear.h). */
object GgBits {
    const val UP = 0x01; const val DOWN = 0x02; const val LEFT = 0x04; const val RIGHT = 0x08
    const val ONE = 0x10; const val TWO = 0x20; const val START = 0x40
    fun keyBit(code: Int): Int = when (code) {
        KeyEvent.KEYCODE_DPAD_UP, KeyEvent.KEYCODE_W -> UP
        KeyEvent.KEYCODE_DPAD_DOWN, KeyEvent.KEYCODE_S -> DOWN
        KeyEvent.KEYCODE_DPAD_LEFT, KeyEvent.KEYCODE_A -> LEFT
        KeyEvent.KEYCODE_DPAD_RIGHT, KeyEvent.KEYCODE_D -> RIGHT
        // 1 is on the left, as X and B are on a pad
        KeyEvent.KEYCODE_BUTTON_X, KeyEvent.KEYCODE_BUTTON_B, KeyEvent.KEYCODE_BUTTON_L1, KeyEvent.KEYCODE_Z, KeyEvent.KEYCODE_1 -> ONE
        KeyEvent.KEYCODE_BUTTON_A, KeyEvent.KEYCODE_BUTTON_Y, KeyEvent.KEYCODE_BUTTON_R1, KeyEvent.KEYCODE_X, KeyEvent.KEYCODE_SPACE, KeyEvent.KEYCODE_2 -> TWO
        KeyEvent.KEYCODE_BUTTON_START, KeyEvent.KEYCODE_ENTER -> START
        else -> 0
    }
}

/**
 * The 1990 colour handheld, after the user's photo (no maker's name or logo): the wide green-black body, the screen in a
 * glossy window that narrows towards the bottom, the red power light, the round faceted pad on the left over the speaker's
 * holes, the blue half-round START at the window's corner and the small black buttons 1 and 2 climbing to the right. Sideways it is the console itself; upright the same parts are laid out for a tall screen. The strip
 * under the screen opens the menu.
 */
@SuppressLint("ViewConstructor", "ClickableViewAccessibility")
class GameGearView(ctx: Context, private val fw: Int, private val fh: Int) : View(ctx), SkinPicture {
    var onInput: ((Int) -> Unit)? = null
    var onMenu: (() -> Unit)? = null
    var externalMask = 0
        set(v) { if (v != field) { field = v; postInvalidate() } }

    private val frame = Bitmap.createBitmap(fw, fh, Bitmap.Config.ARGB_8888)
    private val px = IntArray(fw * fh)
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val line = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    private val text = Paint(Paint.ANTI_ALIAS_FLAG).apply { textAlign = Paint.Align.CENTER; typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD) }
    private val smooth = Paint(Paint.FILTER_BITMAP_FLAG)

    private val body = RectF(); private val window = RectF(); private val screen = RectF(); private val menu = RectF(); private val start = RectF()
    private var dx = 0f; private var dy = 0f; private var dr = 0f
    private val one = PointF(); private val two = PointF(); private var br = 0f
    private var u = 1f; private var tall = false
    private val held = HashMap<Int, Int>(); private var mask = 0
    private val shape = Path(); private val glass = Path()

    fun updateFrame(f: IntArray) { if (f.size < px.size) return; System.arraycopy(f, 0, px, 0, px.size); postInvalidate() }

    override fun onSizeChanged(vw: Int, vh: Int, ow: Int, oh: Int) {
        val w = vw.toFloat(); val h = vh.toFloat()
        tall = h > w * 1.1f
        held.clear(); update()
        shape.reset(); glass.reset()
        if (!tall) {
            // the console is nearly twice as wide as high; a longer phone gives it longer grips
            val bh = minOf(h * 0.985f, w * 0.99f / 1.7f); val bw = minOf(w * 0.99f, bh * 2.25f); u = bh
            body.set((w - bw) / 2, (h - bh) / 2, (w + bw) / 2, (h + bh) / 2)
            val sh = minOf(bh * 0.76f, (bw - bh * 0.86f) * 0.75f); val sw = sh / 0.75f
            screen.set(w / 2 - sw / 2, body.top + bh * 0.09f, w / 2 + sw / 2, body.top + bh * 0.09f + sh)
            window.set(screen.left - bh * 0.05f, body.top + bh * 0.035f, screen.right + bh * 0.05f, screen.bottom + bh * 0.085f)
            menu.set(screen.left, screen.bottom + bh * 0.008f, screen.right, window.bottom - bh * 0.006f)
            val side = screen.left - body.left
            dr = minOf(side * 0.36f, bh * 0.2f); dx = body.left + side * 0.4f; dy = body.top + bh * 0.47f
            br = minOf(side * 0.17f, bh * 0.095f)
            val rx = screen.right
            one.set(rx + side * 0.38f, body.top + bh * 0.63f); two.set(rx + side * 0.75f, body.top + bh * 0.46f)
            val sr = minOf(side * 0.15f, bh * 0.085f); val sx = rx + side * 0.3f; val sy = body.top + bh * 0.2f
            start.set(sx - sr, sy - sr, sx + sr, sy + sr)
            shape.addRoundRect(body, floatArrayOf(bh * 0.09f, bh * 0.09f, bh * 0.09f, bh * 0.09f, bh * 0.2f, bh * 0.2f, bh * 0.2f, bh * 0.2f), Path.Direction.CW)
            trapeze(side * 0.15f, bh * 0.1f)
        } else {
            u = minOf(w * 0.62f, h * 0.36f)
            val sw = minOf(w * 0.9f, h * 0.5f / 0.75f); val sh = sw * 0.75f; val top = h * 0.028f
            screen.set(w / 2 - sw / 2, top + w * 0.02f, w / 2 + sw / 2, top + w * 0.02f + sh)
            window.set(screen.left - w * 0.025f, top - w * 0.015f, screen.right + w * 0.025f, screen.bottom + u * 0.12f)
            menu.set(screen.left, screen.bottom + u * 0.012f, screen.right, window.bottom - u * 0.012f)
            body.set(w * 0.005f, h * 0.003f, w * 0.995f, h * 0.997f)
            val room = body.bottom - window.bottom; val my = window.bottom + room * 0.5f
            dr = minOf(w * 0.215f, room * 0.3f); dx = w * 0.26f; dy = my
            br = minOf(w * 0.095f, room * 0.15f)
            one.set(w * 0.64f, my + br * 0.55f); two.set(w * 0.855f, my - br * 0.55f)
            val sr = minOf(u * 0.085f, room * 0.09f); val sy = window.bottom + room * 0.88f
            start.set(w / 2 - sr, sy - sr, w / 2 + sr, sy + sr)
            shape.addRoundRect(body, w * 0.1f, w * 0.1f, Path.Direction.CW)
            trapeze(w * 0.015f, w * 0.06f)
        }
    }

    /** The glossy window: [out] wider at the top on each side than at the bottom, with round corners. */
    private fun trapeze(out: Float, r: Float) {
        val pts = listOf(PointF(window.left - out, window.top), PointF(window.right + out, window.top), PointF(window.right, window.bottom), PointF(window.left, window.bottom))
        for (i in 0..3) {
            val p = pts[(i + 3) % 4]; val q = pts[i]; val n = pts[(i + 1) % 4]
            fun off(t: PointF): PointF { val d = hypot(t.x - q.x, t.y - q.y); return PointF(q.x + (t.x - q.x) * r / d, q.y + (t.y - q.y) * r / d) }
            val a = off(p); val b = off(n)
            if (i == 0) glass.moveTo(a.x, a.y) else glass.lineTo(a.x, a.y)
            glass.quadTo(q.x, q.y, b.x, b.y)
        }
        glass.close()
    }

    private fun c(v: Long) = v.toInt()

    override fun onDraw(cv: Canvas) {
        backdrop(cv, c(0xFF33363B))
        paint.color = c(0x66000000); cv.save(); cv.translate(0f, u * 0.012f); cv.drawPath(shape, paint); cv.restore()
        paint.color = Color.BLACK
        paint.shader = LinearGradient(0f, body.top, 0f, body.bottom, intArrayOf(c(0xFF3B4646), c(0xFF283131), c(0xFF1A2020)), floatArrayOf(0f, 0.3f, 1f), Shader.TileMode.CLAMP)
        cv.drawPath(shape, paint); paint.shader = null
        line.color = c(0xFF4C5857); line.strokeWidth = u * 0.006f; cv.drawPath(shape, line)
        // the glossy window: a groove round it, then the glass
        line.color = c(0xFF0A0D0D); line.strokeWidth = u * 0.035f; cv.drawPath(glass, line)
        line.color = c(0xFF354040); line.strokeWidth = u * 0.006f; cv.save(); cv.translate(0f, u * 0.018f); cv.drawPath(glass, line); cv.restore()
        paint.color = Color.BLACK
        paint.shader = LinearGradient(0f, window.top, 0f, window.bottom, intArrayOf(c(0xFF2A2D33), c(0xFF0A0B0D), c(0xFF050506)), floatArrayOf(0f, 0.1f, 1f), Shader.TileMode.CLAMP)
        cv.drawPath(glass, paint); paint.shader = null
        paint.color = c(0xFF1B1E20); cv.drawRect(screen.left - u * 0.014f, screen.top - u * 0.014f, screen.right + u * 0.014f, screen.bottom + u * 0.014f, paint)
        frame.setPixels(px, 0, fw, 0, 0, fw, fh)
        cv.drawBitmap(frame, null, screen, smooth)
        text.color = c(0xFF8A8D96); text.textSize = menu.height() * 0.62f; cv.drawText("MENU", menu.centerX(), menu.centerY() + text.textSize * 0.36f, text)
        paint.color = c(0xFFFF3A2C); val ly = menu.centerY(); cv.drawCircle(screen.left + u * 0.03f, ly, u * 0.013f, paint)
        text.textSize = menu.height() * 0.36f; text.textAlign = Paint.Align.LEFT; cv.drawText("POWER", screen.left + u * 0.06f, ly + text.textSize * 0.36f, text); text.textAlign = Paint.Align.CENTER
        // the speaker's holes
        paint.color = c(0xFF070909)
        val gx = if (tall) body.right - u * 0.32f else dx + dr * 0.3f; val gy = if (tall) start.centerY() - u * 0.06f else body.bottom - u * 0.23f; val gs = u * 0.034f
        for (row in 0..4) for (i in -3..3) if (abs(i) < 3 || row in 1..3) cv.drawCircle(gx + i * gs, gy + row * gs, u * 0.0095f, paint)

        val on = mask or externalMask
        // the round pad: raised arms with a groove cut between each pair, in its hollow
        paint.color = c(0xFF101516); cv.drawCircle(dx, dy, dr * 1.06f, paint)
        line.color = c(0xFF46514F); line.strokeWidth = u * 0.005f; cv.drawCircle(dx, dy, dr * 1.06f, line)
        paint.color = Color.BLACK
        paint.shader = RadialGradient(dx - dr * 0.3f, dy - dr * 0.4f, dr * 1.6f, c(0xFF2E3134), c(0xFF08090A), Shader.TileMode.CLAMP); cv.drawCircle(dx, dy, dr, paint); paint.shader = null
        val a = dr * 0.3f
        for ((i, bit) in intArrayOf(GgBits.UP, GgBits.RIGHT, GgBits.DOWN, GgBits.LEFT).withIndex()) {
            cv.save(); cv.rotate(90f * i, dx, dy)
            val arm = Path().apply { moveTo(dx, dy - a * 0.15f); lineTo(dx - a, dy - a * 1.1f); lineTo(dx - a, dy - dr * 0.86f); quadTo(dx, dy - dr * 1.02f, dx + a, dy - dr * 0.86f); lineTo(dx + a, dy - a * 1.1f); close() }
            paint.color = if (on and bit != 0) c(0xFF5D666B) else c(0xFF1C1F21); cv.drawPath(arm, paint)
            line.color = c(0xFF454B4F); line.strokeWidth = u * 0.005f; cv.drawPath(arm, line)
            cv.restore()
        }
        // 1 and 2, joined by the printed line
        val kx = -br * 0.55f; val ky = -br * 1.5f
        line.color = c(0xFFC9CFCE); line.strokeWidth = u * 0.006f
        cv.drawLine(one.x + kx + br * 0.5f, one.y + ky - br * 0.35f, two.x + kx - br * 0.5f, two.y + ky + br * 0.1f, line)
        for ((p, bit, n) in listOf(Triple(one, GgBits.ONE, "1"), Triple(two, GgBits.TWO, "2"))) {
            val dn = on and bit != 0
            paint.color = c(0xFF0B0E0E); cv.drawCircle(p.x, p.y, br * 1.12f, paint)
            paint.color = Color.BLACK
            paint.shader = RadialGradient(p.x - br * 0.3f, p.y - br * 0.4f, br * 1.5f, if (dn) c(0xFF6A7377) else c(0xFF3A3F42), if (dn) c(0xFF2A2F31) else c(0xFF070808), Shader.TileMode.CLAMP)
            cv.drawCircle(p.x, p.y + (if (dn) br * 0.05f else 0f), br, paint); paint.shader = null
            text.color = c(0xFFDDE2E1); text.textSize = br * 0.55f; cv.drawText(n, p.x + kx, p.y + ky + text.textSize * 0.36f, text)
        }
        // START: a blue half-moon whose flat side runs along the window
        val sr = start.width() / 2; val sx = start.centerX(); val sy = start.centerY()
        val moon = Path().apply { addArc(RectF(start.left, start.top, start.right, start.bottom), if (tall) 0f else -75f, 180f); close() }
        cv.save(); cv.translate(if (tall) 0f else -sr * 0.4f, if (tall) -sr * 0.4f else 0f)
        line.color = c(0xFF0A0D0D); line.strokeWidth = sr * 0.16f; cv.drawPath(moon, line)
        paint.color = if (on and GgBits.START != 0) c(0xFF8FB4FF) else c(0xFF2F66D8); cv.drawPath(moon, paint)
        cv.restore()
        text.color = c(0xFFDDE2E1); text.textSize = sr * 0.5f
        if (tall) cv.drawText("START", sx, sy - sr * 0.62f, text)
        else { text.textAlign = Paint.Align.LEFT; cv.drawText("START", sx + sr * 0.95f, sy + text.textSize * 0.1f, text); text.textAlign = Paint.Align.CENTER }
    }

    private fun hit(x: Float, y: Float): Int {
        val ax = x - dx; val ay = y - dy; val d = hypot(ax, ay)
        if (d < dr * 1.35f) {
            if (d < dr * 0.16f) return 0
            var b = 0
            if (abs(ax) > d * 0.38f) b = b or (if (ax > 0) GgBits.RIGHT else GgBits.LEFT)
            if (abs(ay) > d * 0.38f) b = b or (if (ay > 0) GgBits.DOWN else GgBits.UP)
            return b
        }
        val d1 = hypot(x - one.x, y - one.y); val d2 = hypot(x - two.x, y - two.y)
        // a thumb across both presses both
        if (d1 < br * 1.35f && d2 < br * 1.35f) return GgBits.ONE or GgBits.TWO
        if (d1 < br * 1.55f || d2 < br * 1.55f) return if (d1 < d2) GgBits.ONE else GgBits.TWO
        if (start.around(x, y, start.height() * 0.35f)) return GgBits.START
        return 0
    }

    private fun update() {
        val m = held.values.fold(0) { a, v -> a or v }
        if (m == mask) return
        if (m and mask.inv() != 0) performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
        mask = m; onInput?.invoke(m); invalidate()
    }

    override fun pictureArea(): RectF = screen
    override fun controlAt(x: Float, y: Float) = menu.around(x, y) || hypot(x - dx, y - dy) < dr * 1.2f || hit(x, y) != 0

    override fun onTouchEvent(e: MotionEvent): Boolean {
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN, MotionEvent.ACTION_POINTER_DOWN -> {
                val i = e.actionIndex
                if (menu.around(e.getX(i), e.getY(i), u * 0.02f)) { onMenu?.invoke(); return true }
                held[e.getPointerId(i)] = hit(e.getX(i), e.getY(i)); update()
            }
            MotionEvent.ACTION_MOVE -> { for (i in 0 until e.pointerCount) { val id = e.getPointerId(i); if (id in held) held[id] = hit(e.getX(i), e.getY(i)) }; update() }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_POINTER_UP -> { held.remove(e.getPointerId(e.actionIndex)); update() }
            MotionEvent.ACTION_CANCEL -> { held.clear(); update() }
        }
        return true
    }
}
