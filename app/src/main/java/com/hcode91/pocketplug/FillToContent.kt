package com.hcode91.pocketplug

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.View
import android.view.ViewGroup

/**
 * Shows [inner] as large as it can go on this screen without stretching or cropping it.
 *
 * Controller views leave a margin around what they draw (sized for sharing a screen with
 * the TV). This draws [inner] once, finds the box its pixels really cover (anything that
 * isn't transparent or the [backdrop] colour), and lays it out
 * larger, evenly in both directions, so that box fills the screen. The views keep drawing
 * from their own size, so everything stays sharp and touches land where they're drawn.
 */
class FillToContent(ctx: Context, private val inner: View, private val backdrop: Int) : ViewGroup(ctx) {
    private var zoom = 1f
    private var offX = 0
    private var offY = 0
    private var measuredFor = 0L

    init { addView(inner) }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val w = MeasureSpec.getSize(widthMeasureSpec)
        val h = MeasureSpec.getSize(heightMeasureSpec)
        setMeasuredDimension(w, h)
    }

    override fun onLayout(changed: Boolean, l: Int, t: Int, r: Int, b: Int) {
        val w = r - l
        val h = b - t
        if (w <= 0 || h <= 0) return
        val key = (w.toLong() shl 32) or h.toLong()
        if (key != measuredFor) {
            measuredFor = key
            fit(w, h)
        }
        val zw = (w * zoom).toInt()
        val zh = (h * zoom).toInt()
        inner.measure(MeasureSpec.makeMeasureSpec(zw, MeasureSpec.EXACTLY), MeasureSpec.makeMeasureSpec(zh, MeasureSpec.EXACTLY))
        inner.layout(offX, offY, offX + zw, offY + zh)
    }

    /** Lays [inner] out at screen size, finds what it draws, works out the zoom and offset. */
    private fun fit(w: Int, h: Int) {
        zoom = 1f; offX = 0; offY = 0
        inner.measure(MeasureSpec.makeMeasureSpec(w, MeasureSpec.EXACTLY), MeasureSpec.makeMeasureSpec(h, MeasureSpec.EXACTLY))
        inner.layout(0, 0, w, h)
        // a quarter-size picture is plenty to find the edges
        val s = 0.25f
        val bw = maxOf(1, (w * s).toInt())
        val bh = maxOf(1, (h * s).toInt())
        val bmp = Bitmap.createBitmap(bw, bh, Bitmap.Config.ARGB_8888)
        val px = IntArray(bw * bh)
        try {
            val c = Canvas(bmp)
            c.scale(s, s)
            inner.draw(c)
            bmp.getPixels(px, 0, bw, 0, 0, bw, bh)
        } catch (e: RuntimeException) {
            android.util.Log.w("PocketPlug", "dual screen: can't measure the controller", e)
            return
        } finally {
            bmp.recycle()
        }
        // the views paint their own backdrop: that colour counts as empty, like transparent pixels
        fun empty(p: Int): Boolean {
            if ((p ushr 24) <= 16) return true
            return Math.abs(((p shr 16) and 0xFF) - ((backdrop shr 16) and 0xFF)) <= 10 &&
                Math.abs(((p shr 8) and 0xFF) - ((backdrop shr 8) and 0xFF)) <= 10 &&
                Math.abs((p and 0xFF) - (backdrop and 0xFF)) <= 10
        }
        var x0 = bw; var y0 = bh; var x1 = -1; var y1 = -1
        for (y in 0 until bh) for (x in 0 until bw) {
            if (!empty(px[y * bw + x])) {
                if (x < x0) x0 = x
                if (x > x1) x1 = x
                if (y < y0) y0 = y
                if (y > y1) y1 = y
            }
        }
        if (x1 < x0 || y1 < y0) return
        // back to screen pixels, one sample of slack on each side
        val cl = maxOf(0f, (x0 - 1) / s); val ct = maxOf(0f, (y0 - 1) / s)
        val cr = minOf(w.toFloat(), (x1 + 2) / s); val cb = minOf(h.toFloat(), (y1 + 2) / s)
        val z = minOf(w / (cr - cl), h / (cb - ct), 2f)
        if (z <= 1.01f) return
        zoom = z
        // centre the zoomed content on the screen
        offX = ((w - (cr - cl) * z) / 2 - cl * z).toInt()
        offY = ((h - (cb - ct) * z) / 2 - ct * z).toInt()
    }
}
