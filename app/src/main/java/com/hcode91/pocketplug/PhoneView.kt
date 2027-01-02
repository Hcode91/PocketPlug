package com.hcode91.pocketplug

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import android.os.Handler
import android.os.Looper
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.View
import android.view.View.MeasureSpec.EXACTLY
import android.view.ViewGroup
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min

/**
 * A keypad phone of about 2006 around a Java game's screen: two soft keys, a round pad with OK in the middle, call, end and C, and
 * twelve keys. Upright it's the whole phone; sideways the pad is at the left of the screen and the keys at the right.
 * [screen] null: the keys alone, for a second display. Its own design, drawn without a photo.
 */
@SuppressLint("ViewConstructor")
class PhoneView(ctx: Context, private val screen: View?, private var gameW: Int, private var gameH: Int) : ViewGroup(ctx), ResizableScreen {
    companion object {
        // the keys' numbers in Java games (Canvas.KEY_... and Nokia's for the others)
        const val UP = -1; const val DOWN = -2; const val LEFT = -3; const val RIGHT = -4; const val OK = -5; const val SOFT1 = -6; const val SOFT2 = -7; const val CLEAR = -8; const val CALL = -10; const val END = -11
        private val PADS = listOf(Triple('1', "", 49), Triple('2', "ABC", 50), Triple('3', "DEF", 51), Triple('4', "GHI", 52), Triple('5', "JKL", 53), Triple('6', "MNO", 54),
            Triple('7', "PQRS", 55), Triple('8', "TUV", 56), Triple('9', "WXYZ", 57), Triple('*', "+", 42), Triple('0', "⎵", 48), Triple('#', "⇧", 35))
        private const val PAD = 1000
    }

    /** a key of the phone goes down or up */
    var onKey: ((code: Int, down: Boolean) -> Unit)? = null
    /** a key is still down */
    var onRepeat: ((code: Int) -> Unit)? = null
    var onMenu: (() -> Unit)? = null
    /** the pad presses 2 4 6 8, and 1 3 7 9 between them, instead of the arrows */
    var numbers = false
    /** the phone's keys are on a second display: the screen has all the room here */
    var keysElsewhere = false; set(v) { if (field != v) { field = v; requestLayout(); invalidate() } }
    var label = ""; set(v) { field = v; invalidate() }

    override var placeOf: ((wide: Boolean) -> RectF?)? = null
    override val host: View get() = this
    override fun placeChanged() { requestLayout(); invalidate() }
    override fun pictureNow() = RectF(shown)

    private class Key(val code: Int, val rect: RectF, val label: String, val small: String = "", val tint: Int = 0)
    private val keys = ArrayList<Key>()
    private val body = RectF(); private val own = RectF(); private val shown = RectF(); private val menu = RectF(); private val name = RectF()
    private var px = 0f; private var py = 0f; private var pr = 0f
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val text = Paint(Paint.ANTI_ALIAS_FLAG).apply { textAlign = Paint.Align.CENTER }
    private val held = HashMap<Int, IntArray>()      // finger -> the keys it holds
    private val down = LinkedHashMap<Int, Int>()     // key -> how many fingers
    private val ui = Handler(Looper.getMainLooper())

    init { setWillNotDraw(false); isHapticFeedbackEnabled = true; if (screen != null) addView(screen) }

    fun gameSize(w: Int, h: Int) { gameW = w; gameH = h; requestLayout(); invalidate() }

    override fun onMeasure(w: Int, h: Int) {
        val mw = MeasureSpec.getSize(w); val mh = MeasureSpec.getSize(h)
        setMeasuredDimension(mw, mh); arrange(mw.toFloat(), mh.toFloat())
        screen?.measure(MeasureSpec.makeMeasureSpec(max(1, shown.width().toInt()), EXACTLY), MeasureSpec.makeMeasureSpec(max(1, shown.height().toInt()), EXACTLY))
    }
    override fun onLayout(c: Boolean, l: Int, t: Int, r: Int, b: Int) { screen?.layout(shown.left.toInt(), shown.top.toInt(), shown.left.toInt() + screen.measuredWidth, shown.top.toInt() + screen.measuredHeight) }

    /** the largest area of the game's shape in [r] */
    private fun fit(r: RectF) { val s = min(r.width() / gameW, r.height() / gameH); val w = gameW * s; val h = gameH * s; r.set(r.centerX() - w / 2, r.centerY() - h / 2, r.centerX() + w / 2, r.centerY() + h / 2) }

    private fun arrange(w: Float, h: Float) {
        keys.clear(); val g = min(w, h) * 0.014f
        name.setEmpty()
        if (keysElsewhere && screen != null) {
            body.set(0f, 0f, w, h); val m = min(w, h) * 0.07f
            menu.set(w - m * 2f, g, w - g, g + m); own.set(g, g, w - g, h - g); fit(own)
        } else if (screen == null || h > w * 1.15f) {
            // upright (or the keys alone): screen, then the pad between the soft keys, then the twelve keys
            val wide = min(w, h * 0.72f); val l = (w - wide) / 2; val r = l + wide
            body.set(l + g * 0.5f, g * 0.5f, r - g * 0.5f, h - g * 0.5f)
            val bar = wide * 0.07f
            menu.set(r - wide * 0.17f, g * 1.6f, r - g * 2.5f, g * 1.6f + bar); name.set(l + g * 3f, menu.top, menu.left - g, menu.bottom)
            var y = menu.bottom + g
            if (screen != null) {
                val room = h - y - g * 2
                own.set(l + g * 2f, y, r - g * 2f, y + min((wide - g * 4f) * gameH / gameW, room * 0.6f)); fit(own); own.offset(0f, y - own.top)
                y = own.bottom + g * 2
            }
            val left = h - y - g * 2
            val ph = min(left * 0.46f, wide * 0.5f)
            pad(l + wide / 2, y + ph / 2, ph / 2)
            val side = wide * 0.235f; val sh = ph * 0.3f
            val sides = l + wide * 0.035f; val right = r - wide * 0.035f
            keys += Key(SOFT1, RectF(sides, y, sides + side, y + sh), "—"); keys += Key(SOFT2, RectF(right - side, y, right, y + sh), "—")
            keys += Key(CALL, RectF(sides, y + ph - sh, sides + side, y + ph), "CALL", tint = 1); keys += Key(END, RectF(right - side, y + ph - sh, right, y + ph), "END", tint = 2)
            keys += Key(CLEAR, RectF(right - side, y + ph / 2 - sh / 2, right, y + ph / 2 + sh / 2), "C"); keys += Key(PAD, RectF(sides, y + ph / 2 - sh / 2, sides + side, y + ph / 2 + sh / 2), "")
            twelve(RectF(sides, y + ph + g * 2, right, h - g * 3))
        } else {
            val side = max(w * (if (w < h * 1.4f) 0.25f else 0.17f), min(w * 0.3f, (w - h * gameW / gameH) / 2 - g))
            body.set(g * 0.5f, g * 0.5f, w - g * 0.5f, h - g * 0.5f)
            own.set(side + g, g * 1.5f, w - side - g, h - g * 1.5f); fit(own)
            val m = h * 0.085f
            val sh = min(h * 0.13f, side * 0.34f); val sw = side - g * 3
            menu.set(g * 2, g * 2, g * 2 + sw * 0.5f, g * 2 + m)
            keys += Key(SOFT1, RectF(g * 2, h * 0.17f, g * 2 + sw * 0.62f, h * 0.17f + sh), "—"); keys += Key(SOFT2, RectF(w - g * 2 - sw * 0.62f, g * 2, w - g * 2, g * 2 + sh), "—")
            val r = min(sw / 2, h * 0.24f); pad(g * 2 + sw / 2, h * 0.57f, r)
            val kw = sw / 3 - g; val ky = min(h * 0.12f, h - g * 2 - (h * 0.57f + r + g)).coerceAtLeast(h * 0.08f)
            keys += Key(CALL, RectF(g * 2, h - g * 2 - ky, g * 2 + kw, h - g * 2), "CALL", tint = 1); keys += Key(CLEAR, RectF(g * 2 + kw + g * 1.5f, h - g * 2 - ky, g * 2 + 2 * kw + g * 1.5f, h - g * 2), "C")
            keys += Key(END, RectF(g * 2 + 2 * kw + g * 3, h - g * 2 - ky, g * 2 + 3 * kw + g * 3, h - g * 2), "END", tint = 2)
            val top = g * 4 + sh; twelve(RectF(w - g * 2 - sw, top, w - g * 2, min(h - g * 2, top + sw * 1.5f)))
        }
        keys.removeAll { it.code == PAD }
        shown.set(own); if (screen != null) placeOf?.invoke(w > h)?.let { shown.set(placed(it, w, h)) }
        if (screen == null) { own.setEmpty(); shown.setEmpty() }
    }
    private fun pad(x: Float, y: Float, r: Float) { px = x; py = y; pr = r }
    private fun twelve(r: RectF) {
        val gx = r.width() * 0.025f; val gy = min(gx, r.height() * 0.025f); val kw = (r.width() - 2 * gx) / 3; val kh = (r.height() - 3 * gy) / 4
        for ((i, k) in PADS.withIndex()) { val x = r.left + (i % 3) * (kw + gx); val y = r.top + (i / 3) * (kh + gy); keys += Key(k.third, RectF(x, y, x + kw, y + kh), k.first.toString(), k.second) }
    }

    // ---- drawing ----
    private fun covered(r: RectF) = screen != null && RectF.intersects(r, shown)

    override fun onDraw(c: Canvas) {
        c.drawColor(0xFF0D0E11.toInt())
        if (!keysElsewhere || screen == null) {
            paint.shader = LinearGradient(body.left, body.top, body.right, body.bottom, 0xFF1FA39C.toInt(), 0xFF0B625F.toInt(), Shader.TileMode.CLAMP)
            val r = min(body.width(), body.height()) * 0.06f; c.drawRoundRect(body, r, r, paint); paint.shader = null
            // (the teal case after a photo, with a lighter edge)
            paint.style = Paint.Style.STROKE; paint.color = 0x50FFFFFF; paint.strokeWidth = r * 0.07f; c.drawRoundRect(RectF(body).apply { inset(r * 0.14f, r * 0.14f) }, r * 0.9f, r * 0.9f, paint); paint.style = Paint.Style.FILL
        }
        if (screen != null) { paint.color = Color.BLACK; val m = min(width, height) * 0.008f; c.drawRoundRect(RectF(own.left - m, own.top - m, own.right + m, own.bottom + m), m * 2, m * 2, paint) }
        if (!name.isEmpty) {
            text.color = 0xFFD9DDE6.toInt(); text.textAlign = Paint.Align.LEFT; text.textSize = name.height() * 0.52f; text.isFakeBoldText = true
            var s = label; while (s.length > 3 && text.measureText(s) > name.width()) s = s.dropLast(2).trimEnd('…') + "…"
            c.drawText(s, name.left, name.centerY() + text.textSize * 0.36f, text); text.textAlign = Paint.Align.CENTER; text.isFakeBoldText = false
        }
        controls(c, false)
    }
    /** what an enlarged screen lies over is drawn once more on top of it, see-through */
    override fun dispatchDraw(c: Canvas) { super.dispatchDraw(c); if (shown != own || keysElsewhere) { val n = c.saveLayerAlpha(0f, 0f, width.toFloat(), height.toFloat(), 120); controls(c, true); c.restoreToCount(n) } }

    private fun controls(c: Canvas, over: Boolean) {
        val round = min(width, height) * 0.02f
        if (!over || covered(menu)) {
            paint.color = 0xFF1B1E25.toInt(); c.drawRoundRect(menu, round * 0.6f, round * 0.6f, paint)
            text.color = 0xFFE4E7EE.toInt(); text.textSize = min(menu.height() * 0.5f, menu.width() * 0.26f); text.isFakeBoldText = true; c.drawText("MENU", menu.centerX(), menu.centerY() + text.textSize * 0.36f, text)
        }
        if (keysElsewhere && screen != null) return
        for (k in keys) {
            if (over && !covered(k.rect)) continue
            val on = (down[k.code] ?: 0) > 0; val r = k.rect
            paint.color = 0xFF07413F.toInt(); c.drawRoundRect(RectF(r.left - 2, r.top - 2, r.right + 2, r.bottom + 3), round, round, paint)
            paint.color = if (on) 0xFF8FB7F0.toInt() else when (k.tint) { 1 -> 0xFF24633B.toInt(); 2 -> 0xFF7A2A2C.toInt(); else -> if (k.code in 35..57) 0xFF15857F.toInt() else 0xFFD3D7DA.toInt() }; c.drawRoundRect(r, round, round, paint)
            text.color = if (k.tint > 0 || k.code in 35..57 && !on) Color.WHITE else 0xFF1B1F28.toInt(); text.isFakeBoldText = true
            if (k.small.isEmpty()) { text.textSize = min(r.height() * 0.44f, r.width() * (if (k.label.length > 1) 0.27f else 0.5f)); c.drawText(k.label, r.centerX(), r.centerY() + text.textSize * 0.36f, text) }
            else {
                val s = min(r.height() * 0.56f, r.width() * 0.34f); text.textSize = s; c.drawText(k.label, r.centerX() - r.width() * 0.17f, r.centerY() + s * 0.36f, text)
                text.textSize = s * 0.44f; text.isFakeBoldText = false; c.drawText(k.small, r.centerX() + r.width() * 0.19f, r.centerY() + s * 0.2f, text)
            }
        }
        val area = RectF(px - pr, py - pr, px + pr, py + pr)
        if (over && !covered(area)) return
        fun on(k: Int) = (down[k] ?: 0) > 0
        paint.color = 0xFF14161B.toInt(); c.drawCircle(px, py, pr, paint)
        paint.shader = LinearGradient(px, py - pr, px, py + pr, 0xFFD6DAE3.toInt(), 0xFF959CAA.toInt(), Shader.TileMode.CLAMP); c.drawCircle(px, py, pr * 0.96f, paint); paint.shader = null
        text.isFakeBoldText = true; text.textSize = pr * 0.27f
        for ((i, k) in listOf(UP, DOWN, LEFT, RIGHT).withIndex()) {
            val x = px + (if (i == 2) -1 else if (i == 3) 1 else 0) * pr * 0.72f; val y = py + (if (i == 0) -1 else if (i == 1) 1 else 0) * pr * 0.72f; val n = 50 + intArrayOf(0, 6, 2, 4)[i]
            if (on(k) || on(n)) { paint.color = 0xFF6FA2EA.toInt(); c.drawCircle(x, y, pr * 0.22f, paint) }
            text.color = 0xFF1B1F28.toInt(); c.drawText(if (numbers) (n - 48).toString() else "▲▼◀▶"[i].toString(), x, y + pr * 0.1f, text)
        }
        paint.color = 0xFF14161B.toInt(); c.drawCircle(px, py, pr * 0.42f, paint); paint.color = if (on(OK)) 0xFF8FB7F0.toInt() else 0xFF3C4350.toInt(); c.drawCircle(px, py, pr * 0.39f, paint)
        text.color = Color.WHITE; text.textSize = pr * 0.26f; c.drawText("OK", px, py + pr * 0.095f, text)
    }

    // ---- touch ----
    /** the keys at a point; empty: none */
    private fun at(x: Float, y: Float): IntArray {
        if (keysElsewhere && screen != null) return IntArray(0)
        val d = hypot(x - px, y - py)
        if (d < pr * 0.4f) return intArrayOf(OK)
        if (d < pr * 1.12f) return way(x, y)
        var best: Key? = null; var far = Float.MAX_VALUE; val m = min(width, height) * 0.014f
        for (k in keys) { val dx = max(0f, max(k.rect.left - x, x - k.rect.right)); val dy = max(0f, max(k.rect.top - y, y - k.rect.bottom)); val q = hypot(dx, dy); if (q < far && q <= m) { far = q; best = k } }
        return best?.let { intArrayOf(it.code) } ?: IntArray(0)
    }
    private fun way(x: Float, y: Float): IntArray {
        val dx = x - px; val dy = y - py; val a = max(abs(dx), abs(dy)); val h = if (abs(dx) > a * 0.42f) (if (dx < 0) -1 else 1) else 0; val v = if (abs(dy) > a * 0.42f) (if (dy < 0) -1 else 1) else 0
        if (numbers) return intArrayOf(53 + v * 3 + h)
        return listOfNotNull(if (v < 0) UP else if (v > 0) DOWN else null, if (h < 0) LEFT else if (h > 0) RIGHT else null).toIntArray()
    }

    /** the game's own screen gets what isn't on a key */
    override fun onInterceptTouchEvent(e: MotionEvent): Boolean = e.actionMasked == MotionEvent.ACTION_DOWN && (!shown.contains(e.x, e.y) || ((shown != own || keysElsewhere) && (at(e.x, e.y).isNotEmpty() || menu.contains(e.x, e.y))))

    private fun press(id: Int, now: IntArray) {
        val was = held[id] ?: IntArray(0); if (was.contentEquals(now)) return
        if (now.isEmpty()) held.remove(id) else held[id] = now
        for (k in was) if (k !in now) { val n = (down[k] ?: 1) - 1; if (n <= 0) { down.remove(k); onKey?.invoke(k, false) } else down[k] = n }
        for (k in now) if (k !in was) { val n = (down[k] ?: 0) + 1; down[k] = n; if (n == 1) { onKey?.invoke(k, true); performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY) } }
        ui.removeCallbacks(again); if (down.isNotEmpty()) ui.postDelayed(again, 450)
        invalidate()
    }
    private val again = object : Runnable { override fun run() { for (k in down.keys.toList()) onRepeat?.invoke(k); if (down.isNotEmpty()) ui.postDelayed(this, 90) } }
    fun letGo() { for (id in held.keys.toList()) press(id, IntArray(0)) }

    private val onPad = HashSet<Int>()
    @SuppressLint("ClickableViewAccessibility")
    override fun onTouchEvent(e: MotionEvent): Boolean {
        val i = e.actionIndex; val id = e.getPointerId(i)
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN, MotionEvent.ACTION_POINTER_DOWN -> {
                val x = e.getX(i); val y = e.getY(i)
                if (menu.around(x, y, menu.height() * 0.2f)) { onMenu?.invoke(); return true }
                val k = at(x, y); if (hypot(x - px, y - py) < pr * 1.12f && k.isNotEmpty() && k[0] != OK) onPad += id
                press(id, k)
            }
            MotionEvent.ACTION_MOVE -> for (n in 0 until e.pointerCount) { val p = e.getPointerId(n); if (p !in held && p !in onPad) continue
                val x = e.getX(n); val y = e.getY(n)
                // a thumb that began on the pad stays on it
                press(p, if (p in onPad) (if (hypot(x - px, y - py) < pr * 0.22f) IntArray(0) else way(x, y)) else at(x, y)) }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_POINTER_UP -> { onPad -= id; press(id, IntArray(0)) }
            MotionEvent.ACTION_CANCEL -> { onPad.clear(); letGo() }
        }
        return true
    }
}
