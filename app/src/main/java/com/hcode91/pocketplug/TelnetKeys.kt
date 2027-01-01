package com.hcode91.pocketplug

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.*
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.View
import kotlin.math.min

/**
 * The telnet terminal's own buttons: a compass and everyday commands, and with [full] a whole
 * keyboard too (for the second screen of a two-screen handheld, where the phone's can't go).
 */
class TelnetKeys(ctx: Context, private val full: Boolean, story: Boolean = false) : View(ctx) {
    /** a whole command */
    var onCommand: ((String) -> Unit)? = null
    /** a character, or [ENTER], [ERASE], [OLDER], [NEWER] */
    var onChar: ((Char) -> Unit)? = null

    private class Key(val label: String, val command: String? = null, val char: Char = ' ', val alt: Char = ' ', val kind: Int = 0) { val r = RectF(); var down = false }
    private val keys = ArrayList<Key>()
    private var shift = false
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    private val t = Paint(Paint.ANTI_ALIAS_FLAG).apply { textAlign = Paint.Align.CENTER; typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD) }
    private val compass = listOf("NW", "N", "NE", "W", "LOOK", "E", "SW", "S", "SE").map { Key(it, it.lowercase(), kind = 1) }
    private val more = listOf(Key("UP", "up", kind = 1), Key("DOWN", "down", kind = 1), Key("IN", "in", kind = 1), Key("OUT", "out", kind = 1),
        Key("ITEMS", "inventory")) + (if (story) listOf(Key("LOOK AT", "examine "), Key("TAKE", "take "), Key("UNDO", "undo")) else listOf(Key("SCORE", "score"), Key("WHO", "who"), Key("HELP", "help")))
    private val rows = if (!full) emptyList() else listOf("1!2@3#4$5%6^7&8*9(0)-_", "qQwWeErRtTyYuUiIoOpP'\"", "aAsSdDfFgGhHjJkKlL;:/?", "zZxXcCvVbBnNmM,<.>").map { s -> (s.indices step 2).map { Key(s[it].toString(), char = s[it], alt = s[it + 1]) } }
    private val shiftKey = Key("⇧", kind = 3); private val erase = Key("⌫", char = ERASE, alt = ERASE)
    private val bottom = listOf(Key("▲", char = OLDER, alt = OLDER), Key("▼", char = NEWER, alt = NEWER), Key("SPACE", char = ' ', alt = ' '), Key("ENTER", char = ENTER, alt = ENTER, kind = 2))

    init { keys += compass; keys += more; if (full) { rows.forEach { keys += it }; keys += shiftKey; keys += erase; keys += bottom } }

    override fun onSizeChanged(w: Int, h: Int, ow: Int, oh: Int) {
        val g = min(w, h) * 0.012f
        fun put(k: Key, x: Float, y: Float, kw: Float, kh: Float) { k.r.set(x + g, y + g, x + kw - g, y + kh - g) }
        if (!full) { // beside the text: compass above, commands below
            val cw = w / 3f; val rh = h / 7f
            compass.forEachIndexed { i, k -> put(k, i % 3 * cw, i / 3 * rh, cw, rh) }
            more.forEachIndexed { i, k -> put(k, i % 2 * w / 2f, (3 + i / 2) * rh, w / 2f, rh) }
            return
        }
        // the whole second screen: commands on top, keyboard under them
        val top = h * 0.4f; val cw = min(w * 0.16f, top / 3 * 1.8f); val rh = top / 3
        compass.forEachIndexed { i, k -> put(k, i % 3 * cw, i / 3 * rh, cw, rh) }
        val mx = cw * 3 + g * 2; val mw = (w - mx) / 3
        // up and down, in and out, then the four words
        val at = listOf(0 to 0, 0 to 1, 1 to 0, 1 to 1, 2 to 0, 2 to 1, 0 to 2, 1 to 2)
        more.forEachIndexed { i, k -> put(k, mx + at[i].first * mw, at[i].second * rh, if (i == 7) mw * 2 else mw, rh) }
        val kh = (h - top) / 5; var y = top
        rows.forEachIndexed { n, r ->
            val u = w / 11f; var x = 0f
            if (n == 3) { put(shiftKey, 0f, y, u, kh); x = u }
            for (k in r) { put(k, x, y, u, kh); x += u }
            if (n == 3) put(erase, x, y, w - x, kh)
            y += kh
        }
        val s = floatArrayOf(0.12f, 0.12f, 0.5f, 0.26f); var x = 0f
        bottom.forEachIndexed { i, k -> put(k, x, y, w * s[i], kh); x += w * s[i] }
    }

    override fun onDraw(c: Canvas) {
        c.drawColor(0xFF15171E.toInt())
        for (k in keys) {
            val r = min(k.r.width(), k.r.height()) * 0.16f
            p.color = when { k.down || (k === shiftKey && shift) -> 0xFF5A78D6.toInt(); k.kind == 1 -> 0xFF2C3B5C.toInt(); k.kind == 2 -> 0xFF2F6B45.toInt(); k.command != null -> 0xFF3B3350.toInt(); else -> 0xFF2A2D38.toInt() }
            c.drawRoundRect(k.r, r, r, p)
            val s = if (k.command == null && k.label.length == 1 && shift && k.alt.isLetterOrDigit()) k.alt.toString() else k.label
            t.color = 0xFFE9ECF5.toInt(); t.textSize = min(k.r.height() * 0.42f, k.r.width() / maxOf(1.4f, s.length * 0.78f))
            c.drawText(s, k.r.centerX(), k.r.centerY() + t.textSize * 0.36f, t)
            if (k.char != ' ' && k.alt != ' ' && !k.alt.isLetter() && k.alt != k.char) { t.color = 0xFF9BA6C8.toInt(); t.textSize *= 0.55f; c.drawText(k.alt.toString(), k.r.right - t.textSize * 0.8f, k.r.top + t.textSize * 1.1f, t) }
        }
    }

    @SuppressLint("ClickableViewAccessibility")
    override fun onTouchEvent(e: MotionEvent): Boolean {
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN, MotionEvent.ACTION_POINTER_DOWN -> {
                val x = e.getX(e.actionIndex); val y = e.getY(e.actionIndex)
                val k = keys.firstOrNull { it.r.contains(x, y) } ?: return true
                k.down = true; performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                when { k === shiftKey -> shift = !shift
                    k.command != null -> onCommand?.invoke(k.command)
                    else -> { onChar?.invoke(if (shift) k.alt else k.char); if (shift && k.alt != ERASE) shift = false } }
                invalidate()
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL, MotionEvent.ACTION_POINTER_UP -> { keys.forEach { it.down = false }; invalidate() }
        }
        return true
    }

    companion object { const val ENTER = '\n'; const val ERASE = '\b'; const val OLDER = '\u0011'; const val NEWER = '\u0012' }
}
