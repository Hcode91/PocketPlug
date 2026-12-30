package com.hcode91.pocketplug

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.view.MotionEvent
import android.view.View
import kotlin.math.abs
import kotlin.math.hypot

/** A view whose picture the player can put anywhere, at any size ([ScreenEditor]). */
interface ResizableScreen {
    /** the player's place for the picture in fractions of [host], for a host that is wider than tall or not; null = as the skin has it */
    var placeOf: ((wide: Boolean) -> RectF?)?
    /** the view the place is measured in */
    val host: View
    /** where the picture is now, in [host]'s pixels */
    fun pictureNow(): RectF
    /** [placeOf] gives something else now */
    fun placeChanged()
}

/** Draws a skin's backdrop, except under a controller that lies over an enlarged TV picture ([StackLayout]): the TV shows there. */
internal fun View.backdrop(c: Canvas, color: Int) {
    var p: android.view.ViewParent? = parent
    while (p != null) {
        val q: Any = p
        if (q is StackLayout) { if (q.overlaid) return; break }
        p = p.parent
    }
    c.drawColor(color)
}

/** [frac] of a [w] x [h] area, in pixels */
internal fun placed(frac: RectF, w: Float, h: Float) = RectF(frac.left * w, frac.top * h, frac.right * w, frac.bottom * h)

/** The arithmetic of dragging a frame, apart from the view so that it can be tested. */
object FrameDrag {
    const val L = 1; const val T = 2; const val R = 4; const val B = 8

    /**
     * [start] with the sides in [sides] moved by [dx], [dy] (0 = the whole frame), inside [w] x [h] and at least [min] in both
     * directions. [shape] > 0 keeps width / height at that value.
     */
    fun drag(start: RectF, sides: Int, dx: Float, dy: Float, w: Float, h: Float, min: Float, shape: Float): RectF {
        val r = RectF(start)
        if (sides == 0) {
            r.offset(dx.coerceIn(-start.left, maxOf(-start.left, w - start.right)), dy.coerceIn(-start.top, maxOf(-start.top, h - start.bottom)))
            return r
        }
        if (sides and L != 0) r.left = (start.left + dx).coerceIn(0f, start.right - min)
        if (sides and R != 0) r.right = (start.right + dx).coerceIn(start.left + min, w)
        if (sides and T != 0) r.top = (start.top + dy).coerceIn(0f, start.bottom - min)
        if (sides and B != 0) r.bottom = (start.bottom + dy).coerceIn(start.top + min, h)
        if (shape <= 0f) return r
        // the side that was pulled furthest decides, as far as the room behind the fixed corner or edge goes
        val acrossOnly = sides and (T or B) == 0; val downOnly = sides and (L or R) == 0
        val wantW = when { acrossOnly -> r.width(); downOnly -> r.height() * shape; abs(r.width() - start.width()) >= abs(r.height() - start.height()) * shape -> r.width(); else -> r.height() * shape }
        val roomW = when { sides and L != 0 -> start.right; sides and R != 0 -> w - start.left; else -> 2 * minOf(start.centerX(), w - start.centerX()) }
        val roomH = when { sides and T != 0 -> start.bottom; sides and B != 0 -> h - start.top; else -> 2 * minOf(start.centerY(), h - start.centerY()) }
        val nw = wantW.coerceAtLeast(maxOf(min, min * shape)).coerceAtMost(minOf(roomW, roomH * shape)); val nh = nw / shape
        when { sides and L != 0 -> { r.right = start.right; r.left = r.right - nw }; sides and R != 0 -> { r.left = start.left; r.right = r.left + nw }
            else -> { r.left = start.centerX() - nw / 2; r.right = r.left + nw } }
        when { sides and T != 0 -> { r.bottom = start.bottom; r.top = r.bottom - nh }; sides and B != 0 -> { r.top = start.top; r.bottom = r.top + nh }
            else -> { r.top = start.centerY() - nh / 2; r.bottom = r.top + nh } }
        return r
    }
}

/**
 * Lies over the machine while its picture is being resized: a frame round the picture with handles on its corners and sides, and
 * three buttons in it. The picture follows the frame as it moves.
 */
@SuppressLint("ViewConstructor")
class ScreenEditor(ctx: Context, private val target: ResizableScreen, private val keep: Boolean) : View(ctx) {
    /** the picture's new place in fractions of the host; null = back to the skin's own */
    var onPlace: ((RectF?) -> Unit)? = null
    var onKeepShape: ((Boolean) -> Unit)? = null
    var onDone: (() -> Unit)? = null

    private val dp = resources.displayMetrics.density
    private var keepShape = keep
    private val line = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; color = 0xFFFFD34F.toInt() }
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG)
    private val text = Paint(Paint.ANTI_ALIAS_FLAG).apply { textAlign = Paint.Align.CENTER; typeface = Typeface.DEFAULT_BOLD }
    private val buttons = Array(3) { RectF() }
    private var finger = -1
    private var sides = 0
    private var pressed = -1
    private var downX = 0f; private var downY = 0f
    private var start = RectF()
    private var shape = 0f

    /** where the host is in this view */
    private fun offset(): FloatArray {
        val a = IntArray(2); val b = IntArray(2)
        target.host.getLocationInWindow(a); getLocationInWindow(b)
        return floatArrayOf((a[0] - b[0]).toFloat(), (a[1] - b[1]).toFloat())
    }

    private fun frame(): RectF = target.pictureNow().apply { val o = offset(); offset(o[0], o[1]) }

    override fun onDraw(c: Canvas) {
        val f = frame()
        // the rest of the machine steps back
        fill.color = 0x73000000
        c.drawRect(0f, 0f, width.toFloat(), f.top, fill); c.drawRect(0f, f.bottom, width.toFloat(), height.toFloat(), fill)
        c.drawRect(0f, f.top, f.left, f.bottom, fill); c.drawRect(f.right, f.top, width.toFloat(), f.bottom, fill)
        line.strokeWidth = 2.5f * dp
        c.drawRect(f, line)
        fill.color = 0xFFFFD34F.toInt()
        val s = 9 * dp
        for (x in floatArrayOf(f.left, f.right)) for (y in floatArrayOf(f.top, f.bottom)) c.drawCircle(x.coerceIn(s, width - s), y.coerceIn(s, height - s), s, fill)
        val t = 3 * dp; val l = 16 * dp
        for (x in floatArrayOf(f.left, f.right)) { val q = x.coerceIn(t, width - t); c.drawRoundRect(q - t, f.centerY() - l, q + t, f.centerY() + l, t, t, fill) }
        for (y in floatArrayOf(f.top, f.bottom)) { val q = y.coerceIn(t, height - t); c.drawRoundRect(f.centerX() - l, q - t, f.centerX() + l, q + t, t, t, fill) }
        layoutButtons(f)
        val labels = arrayOf("Reset", if (keepShape) "Shape: kept" else "Shape: free", "Done")
        text.textSize = 14 * dp
        for (i in 0..2) {
            fill.color = if (i == 2) 0xFFFFD34F.toInt() else 0xE6202228.toInt()
            c.drawRoundRect(buttons[i], 22 * dp, 22 * dp, fill)
            text.color = if (i == 2) Color.BLACK else Color.WHITE
            c.drawText(labels[i], buttons[i].centerX(), buttons[i].centerY() + text.textSize * 0.36f, text)
        }
    }

    /** in the middle of the frame, or as near as the window's edges let them */
    private fun layoutButtons(f: RectF) {
        val h = 44 * dp; val gap = 8 * dp
        val ws = floatArrayOf(76 * dp, 116 * dp, 76 * dp)
        val total = ws.sum() + gap * 2
        var x = (f.centerX() - total / 2).coerceIn(gap, maxOf(gap, width - total - gap))
        // a small frame needs its handles: the buttons go under or over it
        val away = 26 * dp
        val y = when {
            f.width() > total + 2 * away && f.height() > h + 2 * away -> f.centerY() - h / 2
            f.bottom + away + h + gap < height -> f.bottom + away
            f.top - away - h > gap -> f.top - away - h
            else -> f.centerY() - h / 2
        }.coerceIn(gap, maxOf(gap, height - h - gap))
        for (i in 0..2) { buttons[i].set(x, y, x + ws[i], y + h); x += ws[i] + gap }
    }

    private fun sidesAt(f: RectF, x: Float, y: Float): Int {
        // corners first, then edges; the reach is a fingertip, less on a small frame
        val reach = minOf(30 * dp, f.width() * 0.3f, f.height() * 0.3f).coerceAtLeast(14 * dp)
        for ((cx, sx) in listOf(f.left to FrameDrag.L, f.right to FrameDrag.R)) for ((cy, sy) in listOf(f.top to FrameDrag.T, f.bottom to FrameDrag.B))
            if (hypot(x - cx, y - cy) < reach * 1.4f) return sx or sy
        if (y > f.top - reach && y < f.bottom + reach) { if (abs(x - f.left) < reach) return FrameDrag.L; if (abs(x - f.right) < reach) return FrameDrag.R }
        if (x > f.left - reach && x < f.right + reach) { if (abs(y - f.top) < reach) return FrameDrag.T; if (abs(y - f.bottom) < reach) return FrameDrag.B }
        return 0
    }

    @SuppressLint("ClickableViewAccessibility")
    override fun onTouchEvent(e: MotionEvent): Boolean {
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                val x = e.x; val y = e.y
                val f = frame()
                layoutButtons(f)
                pressed = buttons.indexOfFirst { it.contains(x, y) }
                finger = e.getPointerId(0)
                downX = x; downY = y
                val o = offset()
                start = f.apply { offset(-o[0], -o[1]) }
                sides = sidesAt(frame(), x, y)
                shape = if (keepShape && start.height() > 0) start.width() / start.height() else 0f
            }
            MotionEvent.ACTION_MOVE -> {
                val i = e.findPointerIndex(finger)
                if (i < 0) return true
                val dx = e.getX(i) - downX; val dy = e.getY(i) - downY
                // a button that is dragged moves the frame: on a small picture the buttons cover it
                if (pressed >= 0) { if (hypot(dx, dy) < 12 * dp) return true; pressed = -1; sides = 0 }
                val w = target.host.width.toFloat(); val h = target.host.height.toFloat()
                if (w <= 0f || h <= 0f) return true
                val r = FrameDrag.drag(start, sides, dx, dy, w, h, minOf(minOf(w, h) * 0.2f, start.width(), start.height()), shape)
                onPlace?.invoke(RectF(r.left / w, r.top / h, r.right / w, r.bottom / h))
                postInvalidateOnAnimation()
            }
            MotionEvent.ACTION_UP -> {
                when (pressed) {
                    0 -> onPlace?.invoke(null)
                    1 -> { keepShape = !keepShape; onKeepShape?.invoke(keepShape) }
                    2 -> onDone?.invoke()
                }
                pressed = -1; finger = -1
                postInvalidate()
                // the layout may only settle after this
                postDelayed({ invalidate() }, 60)
            }
            MotionEvent.ACTION_CANCEL -> { pressed = -1; finger = -1 }
        }
        return true
    }
}
