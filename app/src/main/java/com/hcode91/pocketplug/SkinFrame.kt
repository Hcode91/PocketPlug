package com.hcode91.pocketplug

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.PointF
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.RectF
import android.view.MotionEvent
import android.view.View
import android.widget.FrameLayout
import kotlin.math.hypot

/** A skin with a screen of its own, which [SkinFrame] can show at another size and place. */
interface SkinPicture {
    /** where the skin draws its screen, in the view's pixels; null = it has none to resize */
    fun pictureArea(): RectF?
    /** something to press is here (a little generously): it shows through the picture and keeps working under it. Must have no side effects */
    fun controlAt(x: Float, y: Float): Boolean
    /** lamps and glass segments look wrong stretched: the shape is kept unless the player says otherwise */
    val keepsShape: Boolean get() = false
}

internal fun RectF.around(x: Float, y: Float, by: Float = 0f) = !isEmpty && x >= left - by && x <= right + by && y >= top - by && y <= bottom + by
internal fun PointF.around(px: Float, py: Float, r: Float) = r > 0f && hypot(px - x, py - y) < r

/**
 * Holds a machine's skin. Until the player moves the skin's screen it only passes everything on. From then on it draws the skin,
 * a dark glass where the screen was, the screen again at the player's size, and over that, see-through, the controls it covers.
 * Fingers on the enlarged screen are handed to the skin where its own screen is, so touch screens and mice keep working.
 */
@SuppressLint("ViewConstructor")
class SkinFrame(ctx: Context, val skin: View) : FrameLayout(ctx), ResizableScreen {
    private val pic = skin as SkinPicture

    init { addView(skin, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT)) }

    override var placeOf: ((wide: Boolean) -> RectF?)? = null
    override val host: View get() = this
    val keepsShape get() = pic.keepsShape
    val resizable: Boolean get() = width > 0 && pic.pictureArea().let { it != null && it.width() >= 8f && it.height() >= 8f }

    private var custom: RectF? = null
    private val own = RectF()
    private val toPlace = Matrix()
    private val toOwn = Matrix()
    /** the controls under the picture: a small picture of where they are */
    private var mask: Bitmap? = null
    private val maskPaint = Paint(Paint.FILTER_BITMAP_FLAG).apply { xfermode = PorterDuffXfermode(PorterDuff.Mode.DST_IN) }
    private val glass = Paint(Paint.ANTI_ALIAS_FLAG)
    private val cell = 8f

    override fun pictureNow(): RectF { read(); return RectF(custom ?: pic.pictureArea() ?: RectF()) }
    override fun placeChanged() { read(); invalidate() }

    override fun onLayout(changed: Boolean, l: Int, t: Int, r: Int, b: Int) {
        super.onLayout(changed, l, t, r, b)
        custom = null; own.setEmpty()
        read()
    }

    override fun onDescendantInvalidated(child: View, target: View) {
        super.onDescendantInvalidated(child, target)
        // the skin has rearranged itself (a keyboard shown, another panel): draw the enlarged screen from its new place
        if (custom != null && pic.pictureArea() != own) invalidate()
    }

    /** works out the sizes again if anything has changed */
    private fun read() {
        val w = width.toFloat(); val h = height.toFloat()
        val area = pic.pictureArea()
        val f = if (w > 0 && area != null && !area.isEmpty) placeOf?.invoke(w > h) else null
        if (f == null || area == null) { custom = null; mask = null; return }
        val now = placed(f, w, h)
        if (now == custom && area == own) return
        custom = now; own.set(area)
        toPlace.setRectToRect(own, now, Matrix.ScaleToFit.FILL)
        toPlace.invert(toOwn)
        mask = findControls(now)
    }

    private fun findControls(r: RectF): Bitmap? {
        val cols = (r.width() / cell).toInt() + 1; val rows = (r.height() / cell).toInt() + 1
        val px = IntArray(cols * rows); var any = false
        for (y in 0 until rows) for (x in 0 until cols)
            if (pic.controlAt(r.left + (x + 0.5f) * cell, r.top + (y + 0.5f) * cell)) { px[y * cols + x] = SEEN shl 24; any = true }
        return if (any) Bitmap.createBitmap(px, cols, rows, Bitmap.Config.ARGB_8888) else null
    }

    override fun dispatchDraw(c: Canvas) {
        super.dispatchDraw(c)
        read()
        val r = custom ?: return
        val time = drawingTime
        glass.color = 0xFF0C0D10.toInt()
        c.drawRect(own.left - 1, own.top - 1, own.right + 1, own.bottom + 1, glass)
        val edge = resources.displayMetrics.density * 2f
        glass.color = 0xFF050506.toInt()
        c.drawRect(r.left - edge, r.top - edge, r.right + edge, r.bottom + edge, glass)
        c.save()
        c.clipRect(r)
        c.concat(toPlace)
        c.clipRect(own)
        drawChild(c, skin, time)
        c.restore()
        val m = mask ?: return
        val layer = c.saveLayer(r, null)
        drawChild(c, skin, time)
        c.drawBitmap(m, null, RectF(r.left, r.top, r.left + m.width * cell, r.top + m.height * cell), maskPaint)
        c.restoreToCount(layer)
    }

    // ---- touch ----
    /** fingers that came down on the enlarged screen */
    private val onPicture = HashSet<Int>()
    private var ignoring = false

    override fun dispatchTouchEvent(e: MotionEvent): Boolean {
        val r = custom ?: run { onPicture.clear(); ignoring = false; return super.dispatchTouchEvent(e) }
        val a = e.actionMasked
        if (a == MotionEvent.ACTION_DOWN) { onPicture.clear(); ignoring = false }
        if (a == MotionEvent.ACTION_DOWN || a == MotionEvent.ACTION_POINTER_DOWN) {
            val i = e.actionIndex; val x = e.getX(i); val y = e.getY(i)
            if (r.contains(x, y)) { if (!pic.controlAt(x, y)) onPicture += e.getPointerId(i) }
            // the glass the picture has left does nothing
            else if (a == MotionEvent.ACTION_DOWN && own.contains(x, y) && !pic.controlAt(x, y)) ignoring = true
        }
        if (ignoring) return true
        val done = if (onPicture.isEmpty()) skin.dispatchTouchEvent(e) else {
            val n = e.pointerCount
            val props = Array(n) { MotionEvent.PointerProperties().also { p -> e.getPointerProperties(it, p) } }
            val at = Array(n) { i ->
                MotionEvent.PointerCoords().also { p ->
                    e.getPointerCoords(i, p)
                    if (e.getPointerId(i) in onPicture) { val q = floatArrayOf(e.getX(i), e.getY(i)); toOwn.mapPoints(q); p.x = q[0]; p.y = q[1] }
                }
            }
            val m = MotionEvent.obtain(e.downTime, e.eventTime, e.action, n, props, at, e.metaState, e.buttonState, e.xPrecision, e.yPrecision, e.deviceId, e.edgeFlags, e.source, e.flags)
            skin.dispatchTouchEvent(m).also { m.recycle() }
        }
        when (a) {
            MotionEvent.ACTION_POINTER_UP -> onPicture -= e.getPointerId(e.actionIndex)
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> onPicture.clear()
        }
        return done
    }

    private companion object {
        /** how much of a control is seen over the picture, of 255 */
        const val SEEN = 165
    }
}
