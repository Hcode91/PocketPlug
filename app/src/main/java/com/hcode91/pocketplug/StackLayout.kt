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
        removeAllViews()
        ratios.clear()
    }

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
        for (i in 0 until childCount)
            getChildAt(i).measure(MeasureSpec.makeMeasureSpec(cw, MeasureSpec.EXACTLY), MeasureSpec.makeMeasureSpec(hs[i], MeasureSpec.EXACTLY))
        setMeasuredDimension(w, h)
    }

    override fun onLayout(changed: Boolean, l: Int, t: Int, r: Int, b: Int) {
        val w = r - l
        val hs = heights(w, b - t)
        val cw = childWidth(w, b - t)
        val x = (w - cw) / 2
        var y = ((b - t) - hs.sum()) / 2
        for (i in 0 until childCount) {
            getChildAt(i).layout(x, y, x + cw, y + hs[i])
            y += hs[i]
        }
    }
}
