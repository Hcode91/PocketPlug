package com.hcode91.pocketplug

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.view.MotionEvent
import android.view.View

/**
 * Just the machine's picture, as big as the screen allows at its own shape, on black: for
 * playing on a landscape screen with real buttons ("fill the screen") and for the picture on
 * a second display. Tapping it calls [onTap] (the menu).
 */
class PictureView(ctx: Context, private var fw: Int, private var fh: Int) : View(ctx), ResizableScreen {
    override var placeOf: ((wide: Boolean) -> RectF?)? = null
    override val host: View get() = this
    override fun pictureNow(): RectF { measureDst(); return RectF(dst) }
    override fun placeChanged() = invalidate()

    /** the part of the frame that holds the picture, from its top left corner (0 = all of it) */
    private var usedW = 0; private var usedH = 0
    private val src = android.graphics.Rect()
    fun use(w: Int, h: Int) { usedW = w.coerceIn(0, fw); usedH = h.coerceIn(0, fh) }
    var onTap: (() -> Unit)? = null
    /** light-gun games: a finger on the picture (0-1 across and down; true = down, false = lifted) */
    var onAim: ((Boolean, Float, Float) -> Unit)? = null
    var hands: HandTracker? = null
    /** where a pad's stick is aiming (0-1), or null */
    var cross: android.graphics.PointF? = null
        set(v) { field = v; postInvalidate() }
    /** width / height of the picture as it should look; 0 = from its pixels */
    var aspect = 0f
        set(v) { field = v; postInvalidate() }

    private var bmp = Bitmap.createBitmap(fw.coerceAtLeast(1), fh.coerceAtLeast(1), Bitmap.Config.ARGB_8888)
    private var px = IntArray(fw * fh)
    private val paint = Paint(Paint.FILTER_BITMAP_FLAG)
    private val dst = RectF()
    private var aiming = false

    fun updateFrame(frame: IntArray) {
        val n = fw * fh
        if (frame.size < n) return
        synchronized(this) { System.arraycopy(frame, 0, px, 0, n) }
        postInvalidate()
    }

    override fun onDraw(c: Canvas) {
        c.drawColor(Color.BLACK)
        synchronized(this) { bmp.setPixels(px, 0, fw, 0, 0, fw, fh) }
        measureDst()
        src.set(0, 0, if (usedW > 0) usedW else fw, if (usedH > 0) usedH else fh)
        c.drawBitmap(bmp, src, dst, paint)
        cross?.let { drawCross(c, dst, it, paint) }
    }

    private fun measureDst() {
        placeOf?.invoke(width > height)?.let { dst.set(placed(it, width.toFloat(), height.toFloat())); return }
        val shape = if (aspect > 0f) aspect else if (usedW > 0 && usedH > 0) usedW.toFloat() / usedH else fw.toFloat() / fh
        val w = width.toFloat(); val h = height.toFloat()
        var dw = w; var dh = w / shape
        if (dh > h) { dh = h; dw = h * shape }
        dst.set((w - dw) / 2, (h - dh) / 2, (w + dw) / 2, (h + dh) / 2)
    }

    private var handled = false

    @SuppressLint("ClickableViewAccessibility")
    override fun onTouchEvent(e: MotionEvent): Boolean {
        hands?.let { if (it.onTouch(e, dst)) { handled = true; return true } }
        if (handled) { if (e.actionMasked == MotionEvent.ACTION_DOWN) handled = false else return true }
        // light-gun games: the picture is the target, the black bars beside it open the menu
        onAim?.let { if (e.actionMasked == MotionEvent.ACTION_DOWN) aiming = dst.contains(e.x, e.y)
            if (aiming) { aimTouch(e, dst, it); return true } }
        if (e.actionMasked == MotionEvent.ACTION_UP) onTap?.invoke()
        return true
    }

    companion object {
        /** whether a machine's frame is a picture (not a few lamps or segments drawn by its skin) */
        fun isPicture(w: Int, h: Int) = w >= 96 && h >= 64
        /** the usual shape: double-width hi-res frames are shown at 4:3, others as their pixels */
        fun defaultAspect(w: Int, h: Int): Float = if (w.toFloat() / h > 1.9f) 4f / 3f else 0f
    }
}
