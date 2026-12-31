package com.hcode91.pocketplug

import android.content.Context
import android.view.ViewGroup

/**
 * Stacks children vertically, each wanting (width * ratio) of height, and
 * centres the stack. If the screen is too short, everything is scaled down
 * evenly so the TV and the controller always both fit.
 *
 * With [keepShape] the width shrinks along with the height, so each child
 * keeps the proportions it was drawn for (used on a second screen that is
 * wider than it is tall).
 *
 * A [TvView] whose picture the player has resized gets the whole area, behind the others, which keep
 * their places; the ones its picture reaches under turn see-through.
 */
class StackLayout(ctx: Context, private val keepShape: Boolean = false) : ViewGroup(ctx) {
    private val ratios = mutableListOf<Float>()

    fun add(v: android.view.View, heightRatio: Float) {
        ratios += heightRatio
        addView(v)
    }

    /** The children with their height ratios, in order. */
    fun entries(): List<Pair<android.view.View, Float>> = (0 until childCount).map { getChildAt(it) to ratios[it] }

    /** Removes every child, so they can be moved to another layout. */
    fun clear() {
        for (i in 0 until childCount) { getChildAt(i).alpha = 1f; (getChildAt(i) as? TvView)?.custom = null }
        overlaid = false
        gap(0)
        removeAllViews()
        ratios.clear()
    }

    /** the TV's picture has a place of the player's: the controllers lie over it, without their backdrops */
    var overlaid = false
        private set

    /**
     * The last child as a row of two controllers with an empty view between them: with the phone on its side they stand
     * left and right of the picture, and the console under it.
     */
    var sides: android.view.View? = null
    private fun beside(w: Int, h: Int) = sides != null && childCount == 3 && w > h * 1.1f
    private fun besidePlaces(w: Int, h: Int): List<android.graphics.Rect> {
        val ch = minOf(h * 0.2f, w * 0.18f); val tw = minOf((h - ch) / ratios[0], w * 0.6f); val th = tw * ratios[0]
        val x = (w - tw) / 2; val y = (h - th - ch) / 2
        return listOf(android.graphics.Rect(x.toInt(), y.toInt(), (x + tw).toInt(), (y + th).toInt()), android.graphics.Rect(x.toInt(), (y + th).toInt(), (x + tw).toInt(), (y + th + ch).toInt()), android.graphics.Rect(0, 0, w, h))
    }
    private fun gap(px: Int) { sides?.layoutParams?.let { if (it.width != px) { it.width = px; sides?.layoutParams = it } } }

    private fun scale(w: Int, h: Int): Float {
        val want = ratios.sum() * w
        return if (want <= 0f) 1f else minOf(1f, h / want)
    }

    private fun childWidth(w: Int, h: Int) = if (keepShape) (w * scale(w, h)).toInt() else w

    private fun heights(w: Int, h: Int): IntArray {
        val s = scale(w, h)
        return ratios.map { (it * w * s).toInt() }.toIntArray()
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val w = MeasureSpec.getSize(widthMeasureSpec)
        val h = MeasureSpec.getSize(heightMeasureSpec)
        val hs = heights(w, h)
        val cw = childWidth(w, h)
        val was = overlaid
        overlaid = false
        val side = if (beside(w, h)) besidePlaces(w, h) else null
        gap(side?.get(0)?.width() ?: 0)
        for (i in 0 until childCount) {
            val v = getChildAt(i)
            if (v is TvView) { v.custom = v.placeOf?.invoke(w > h); overlaid = v.custom != null }
            val whole = v is TvView && v.custom != null
            v.measure(MeasureSpec.makeMeasureSpec(if (whole) w else side?.get(i)?.width() ?: cw, MeasureSpec.EXACTLY), MeasureSpec.makeMeasureSpec(if (whole) h else side?.get(i)?.height() ?: hs[i], MeasureSpec.EXACTLY))
        }
        if (was != overlaid) for (i in 0 until childCount) redraw(getChildAt(i))
        setMeasuredDimension(w, h)
    }

    override fun onLayout(changed: Boolean, l: Int, t: Int, r: Int, b: Int) {
        val w = r - l
        val hs = heights(w, b - t)
        val cw = childWidth(w, b - t)
        val side = if (beside(w, b - t)) besidePlaces(w, b - t) else null
        val x = (w - cw) / 2
        var y = ((b - t) - hs.sum()) / 2
        val tv = (0 until childCount).map { getChildAt(it) }.filterIsInstance<TvView>().firstOrNull { it.custom != null }
        val pic = tv?.let { placed(it.custom!!, w.toFloat(), (b - t).toFloat()) }
        var cover = b - t
        for (i in 0 until childCount) {
            val v = getChildAt(i)
            if (v === tv) v.layout(0, 0, w, b - t)
            else if (side != null) side[i].let { q -> v.layout(q.left, q.top, q.right, q.bottom); v.alpha = if (pic != null) 0.8f else 1f }
            else {
                v.layout(x, y, x + cw, y + hs[i])
                if (pic != null) cover = minOf(cover, y)
                v.alpha = if (pic != null && covered(pic, x, y, x + cw, y + hs[i]) > 0.08f) 0.65f else 1f
            }
            y += hs[i]
        }
        tv?.coverTop = cover
    }

    /** how much of a controller's area the picture reaches under */
    private fun covered(p: android.graphics.RectF, l: Int, t: Int, r: Int, b: Int): Float {
        val ow = minOf(p.right, r.toFloat()) - maxOf(p.left, l.toFloat()); val oh = minOf(p.bottom, b.toFloat()) - maxOf(p.top, t.toFloat())
        return if (ow <= 0 || oh <= 0 || r <= l || b <= t) 0f else ow * oh / ((r - l).toFloat() * (b - t))
    }

    private fun redraw(v: android.view.View) {
        v.invalidate()
        if (v is ViewGroup) for (i in 0 until v.childCount) redraw(v.getChildAt(i))
    }
}
