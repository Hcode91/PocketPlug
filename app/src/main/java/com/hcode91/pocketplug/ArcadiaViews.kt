package com.hcode91.pocketplug

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.*
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.View
import kotlin.math.hypot
import kotlin.math.min

private fun Paint.label(size: Float, c: Int) = apply { textSize = size; color = c; textAlign = Paint.Align.CENTER; typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD) }
private val RectF.r get() = min(width(), height())

/**
 * The Arcadia 2001's console: black, the cartridge standing in the middle over a silver panel with four round white
 * buttons and the power key, and a place for a controller at each side. After the user's photo, with no maker's name.
 */
@SuppressLint("ViewConstructor", "ClickableViewAccessibility")
class ArcadiaConsoleView(ctx: Context, private val cartTitle: String) : View(ctx) {
    var onInput: ((Int) -> Unit)? = null
    var onPower: (() -> Unit)? = null

    private class Btn(val label: String, val bit: Int) { val r = RectF() }
    private val buttons = listOf(Btn("POWER", 0), Btn("START", ArcadiaBits.START), Btn("OPTION", ArcadiaBits.OPTION), Btn("SELECT", ArcadiaBits.SELECT), Btn("RESET", ArcadiaBits.RESET))
    private val body = RectF(); private val mid = RectF(); private val slot = RectF(); private val cart = RectF()
    private val p = Paint(Paint.ANTI_ALIAS_FLAG); private val t = Paint(Paint.ANTI_ALIAS_FLAG)
    private var mask = 0; private var power = false

    override fun onSizeChanged(w: Int, h: Int, ow: Int, oh: Int) {
        val hh = min(h * 0.94f, w * 0.34f)
        body.set(w * 0.03f, (h - hh) / 2, w * 0.97f, (h + hh) / 2)
        val b = body.width()
        mid.set(body.left + b * 0.2f, body.top + hh * 0.5f, body.right - b * 0.2f, body.bottom - hh * 0.08f)
        cart.set(mid.left + mid.width() * 0.06f, body.top, mid.right - mid.width() * 0.06f, body.top + hh * 0.42f)
        slot.set(cart.left - b * 0.015f, body.top + hh * 0.36f, cart.right + b * 0.015f, body.top + hh * 0.45f)
        val gap = mid.width() * 0.025f; val bw = (mid.width() - gap * 7) / 5.6f; val t = mid.top + mid.height() * 0.46f; val d = mid.bottom - mid.height() * 0.1f
        // from the left: the four round ones, then the power key
        val order = listOf(1, 2, 3, 4)
        for ((n, i) in order.withIndex()) buttons[i].r.set(mid.left + gap * 1.5f + n * (bw + gap), t, mid.left + gap * 1.5f + n * (bw + gap) + bw, d)
        buttons[0].r.set(mid.right - gap * 1.5f - bw * 1.5f, t, mid.right - gap * 1.5f, d)
    }

    override fun onDraw(c: Canvas) {
        backdrop(c, 0xFF0B0814.toInt())
        val r = body.height() * 0.07f; val hh = body.height()
        fun slab(b: RectF, rad: Float, a: Long, z: Long) { p.color = Color.BLACK; p.shader = LinearGradient(0f, b.top, 0f, b.bottom, a.toInt(), z.toInt(), Shader.TileMode.CLAMP); c.drawRoundRect(b, rad, rad, p); p.shader = null }
        val low = RectF(body.left, body.top + hh * 0.2f, body.right, body.bottom)
        p.color = 0x88000000.toInt(); c.drawRoundRect(RectF(low).apply { offset(0f, r * 0.5f) }, r, r, p)
        slab(low, r, 0xFF333336, 0xFF161618)
        // the two hollows the controllers live in
        for (s in 0..1) {
            val x0 = if (s == 0) body.left + body.width() * 0.025f else mid.right + body.width() * 0.025f; val x1 = if (s == 0) mid.left - body.width() * 0.025f else body.right - body.width() * 0.025f
            slab(RectF(x0, low.top + hh * 0.06f, x1, body.bottom - hh * 0.07f), r * 0.6f, 0xFF070708, 0xFF1D1D20)
        }
        slab(slot, r * 0.3f, 0xFF020203, 0xFF0D0D0F)
        if (cartTitle.isNotEmpty()) {
            slab(cart, r * 0.4f, 0xFF2C2C30, 0xFF101012)
            val l = RectF(cart).apply { inset(cart.width() * 0.05f, cart.height() * 0.14f) }
            p.color = 0xFF050507.toInt(); c.drawRect(l, p)
            // a label in the colours of the rainbow, as on its cartridges
            var s = cartTitle; t.label(l.height() * 0.5f, Color.WHITE)
            while (s.length > 6 && t.measureText(s) > l.width() * 1.3f) s = s.dropLast(2) + "…"
            t.textSize *= min(1f, l.width() * 0.94f / t.measureText(s)); val w = t.measureText(s) / 2
            t.shader = LinearGradient(l.centerX() - w, 0f, l.centerX() + w, 0f, intArrayOf(0xFFF6E13A.toInt(), 0xFFF58A2E.toInt(), 0xFFEA3E8C.toInt(), 0xFF6E6AE8.toInt(), 0xFF35C8E8.toInt(), 0xFFB6EE4A.toInt()), null, Shader.TileMode.CLAMP)
            c.drawText(s, l.centerX(), l.centerY() + t.textSize * 0.3f, t); t.shader = null
            p.color = 0xFFEFE36A.toInt(); c.drawRect(l.left, l.bottom - l.height() * 0.09f, l.right, l.bottom - l.height() * 0.02f, p)
        } else { t.label(hh * 0.085f, 0xFF8A8B90.toInt()); c.drawText("NO CARTRIDGE", slot.centerX(), slot.top - hh * 0.05f, t) }
        slab(mid, r * 0.25f, 0xFFD2C9BA, 0xFFA79D8D)                    // the silver panel
        p.color = 0xFFFF3B2E.toInt(); c.drawCircle(mid.right - mid.width() * 0.05f, mid.top + mid.height() * 0.13f, hh * 0.018f, p)
        val strip = RectF(buttons[1].r.left - hh * 0.02f, buttons[1].r.top - hh * 0.02f, buttons[0].r.right + hh * 0.02f, buttons[1].r.bottom + hh * 0.02f)
        slab(strip, r * 0.3f, 0xFF0D0D0F, 0xFF242427)
        for (k in buttons) {
            val on = if (k.bit == 0) power else mask and k.bit != 0
            if (k.bit == 0) slab(k.r, r * 0.25f, if (on) 0xFF9C9382 else 0xFFDCD3C3, if (on) 0xFFC8BFAF else 0xFFA39A8A)
            else {
                val q = min(k.r.width(), k.r.height()) * 0.46f
                p.shader = RadialGradient(k.r.centerX() - q * 0.3f, k.r.centerY() - q * 0.4f, q * 1.6f, if (on) 0xFFCDBE93.toInt() else Color.WHITE, if (on) 0xFF8D815E.toInt() else 0xFFB0ACA4.toInt(), Shader.TileMode.CLAMP)
                c.drawCircle(k.r.centerX(), k.r.centerY(), if (on) q * 0.93f else q, p); p.shader = null
            }
            t.label(min(mid.height() * 0.17f, k.r.width() * 0.27f), 0xFF24201A.toInt())
            c.drawText(k.label, k.r.centerX(), strip.top - mid.height() * 0.07f, t)
        }
    }

    // a tap is held long enough for games that look seldom
    private var downAt = 0L
    private val letGo = Runnable { mask = 0; onInput?.invoke(0); invalidate() }
    override fun onTouchEvent(e: MotionEvent): Boolean {
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                val k = buttons.firstOrNull { it.r.around(e.x, e.y, it.r.height() * 0.3f) } ?: return true
                performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
                removeCallbacks(letGo)
                if (k.bit == 0) power = true else { mask = k.bit; onInput?.invoke(mask) }
                downAt = e.eventTime; invalidate()
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                if (power) { power = false; if (e.actionMasked == MotionEvent.ACTION_UP) onPower?.invoke(); invalidate() }
                if (mask != 0) postDelayed(letGo, (140 - (e.eventTime - downAt)).coerceAtLeast(0))
            }
        }
        return true
    }
}

/** One of its controllers: a silver plate with twelve round keys, a red fire button at each side, and under them the silver disc with its black lever. */
@SuppressLint("ViewConstructor", "ClickableViewAccessibility")
class ArcadiaControllerView(ctx: Context, private val player: Int) : View(ctx) {
    var onInput: ((Int) -> Unit)? = null
    var onAnalog: ((Float, Float) -> Unit)? = null
    var externalMask = 0
        set(v) { if (v != field) { field = v; postInvalidate() } }

    private val names = listOf("1", "2", "3", "4", "5", "6", "7", "8", "9", "CLEAR", "0", "ENTER")
    private val keys = Array(12) { RectF() }
    private val body = RectF(); private val plate = RectF(); private val fire = arrayOf(RectF(), RectF())
    private var cx = 0f; private var cy = 0f; private var cr = 0f
    private var kx = 0f; private var ky = 0f
    private var stick = -1; private var mask = 0
    private val p = Paint(Paint.ANTI_ALIAS_FLAG); private val t = Paint(Paint.ANTI_ALIAS_FLAG)

    override fun onSizeChanged(w: Int, h: Int, ow: Int, oh: Int) {
        val bh = min(h * 0.96f, w * 1.95f); val bw = min(w * 0.8f, bh * 0.56f)
        body.set((w - bw) / 2, (h - bh) / 2, (w + bw) / 2, (h + bh) / 2)
        plate.set(body.left + bw * 0.09f, body.top + bh * 0.03f, body.right - bw * 0.09f, body.top + bh * 0.54f)
        val g = plate.width() * 0.035f; val kw = (plate.width() - g * 4) / 3; val kh = (plate.height() - g * 5) / 4
        for (i in 0..11) { val x = plate.left + g + i % 3 * (kw + g); val y = plate.top + g + i / 3 * (kh + g); keys[i].set(x, y, x + kw, y + kh) }
        for (s in 0..1) { val x = if (s == 0) body.left - bw * 0.1f else body.right - bw * 0.02f; fire[s].set(x, body.top + bh * 0.12f, x + bw * 0.12f, body.top + bh * 0.36f) }
        cr = min(bw * 0.42f, (body.bottom - plate.bottom) * 0.45f); cx = body.centerX(); cy = (plate.bottom + body.bottom) / 2
        kx = cx; ky = cy
    }

    override fun onDraw(c: Canvas) {
        backdrop(c, 0xFF0B0814.toInt())
        val lit = mask or externalMask
        fun slab(b: RectF, rad: Float, a: Long, z: Long) { p.color = Color.BLACK; p.shader = LinearGradient(0f, b.top, 0f, b.bottom, a.toInt(), z.toInt(), Shader.TileMode.CLAMP); c.drawRoundRect(b, rad, rad, p); p.shader = null }
        val f = lit and ApvsBits.fire(player) != 0
        for (b in fire) slab(b, b.width() * 0.35f, if (f) 0xFFFF9A8C else 0xFFE8382B, if (f) 0xFFE8382B else 0xFF8E1A14)
        val r = body.width() * 0.09f
        slab(body, r, 0xFF36363A, 0xFF161619)
        slab(plate, r * 0.25f, 0xFFCFC6B6, 0xFFA89F8F)
        for (i in 0..11) {
            val on = lit and ApvsBits.key(player, i) != 0; val k = keys[i]
            val q = min(k.width(), k.height()) * 0.47f
            p.color = 0xFF1B1916.toInt(); c.drawCircle(k.centerX(), k.centerY(), q, p)
            p.color = if (on) 0xFFFFD766.toInt() else 0xFFCFC6B6.toInt(); c.drawCircle(k.centerX(), k.centerY(), q * 0.86f, p)
            t.label(if (names[i].length > 1) q * 0.46f else q * 0.95f, 0xFF1D1A16.toInt())
            c.drawText(names[i], k.centerX(), k.centerY() + t.textSize * 0.36f, t)
        }
        p.color = 0xFF0A0A0C.toInt(); c.drawCircle(cx, cy, cr * 1.05f, p)
        p.shader = SweepGradient(cx, cy, intArrayOf(0xFFE9E3D4.toInt(), 0xFF9B9483.toInt(), 0xFFF4EFE2.toInt(), 0xFF8E8777.toInt(), 0xFFE2DCCD.toInt(), 0xFF9B9483.toInt(), 0xFFE9E3D4.toInt()), null)
        c.drawCircle(cx, cy, cr * 0.96f, p); p.shader = null
        p.strokeWidth = cr * 0.16f; p.strokeCap = Paint.Cap.ROUND; p.color = 0xFF2A2A2D.toInt(); c.drawLine(cx, cy, kx, ky, p)
        p.shader = RadialGradient(kx - cr * 0.1f, ky - cr * 0.1f, cr * 0.4f, 0xFF77787E.toInt(), 0xFF151518.toInt(), Shader.TileMode.CLAMP)
        c.drawCircle(kx, ky, cr * 0.32f, p); p.shader = null
        t.label(body.width() * 0.055f, 0xFF8E9098.toInt()); c.drawText(if (player == 0) "PLAYER 1" else "PLAYER 2", cx, body.bottom - body.height() * 0.012f, t)
    }

    private fun at(x: Float, y: Float): Int {
        if (fire.any { it.around(x, y, body.width() * 0.07f) } && keys.none { it.contains(x, y) }) return ApvsBits.fire(player)
        for (i in 0..11) if (keys[i].around(x, y, body.width() * 0.012f)) return ApvsBits.key(player, i)
        return 0
    }
    private fun move(x: Float, y: Float) {
        var ax = (x - cx) / (cr * 0.7f); var ay = (y - cy) / (cr * 0.7f)
        val d = hypot(ax, ay); if (d > 1) { ax /= d; ay /= d }
        kx = cx + ax * cr * 0.55f; ky = cy + ay * cr * 0.55f
        onAnalog?.invoke(ax, ay)
    }
    override fun onTouchEvent(e: MotionEvent): Boolean {
        val i = e.actionIndex; val id = e.getPointerId(i)
        var gone = -1
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN, MotionEvent.ACTION_POINTER_DOWN -> if (stick < 0 && hypot(e.getX(i) - cx, e.getY(i) - cy) < cr * 1.2f) stick = id
            MotionEvent.ACTION_UP, MotionEvent.ACTION_POINTER_UP -> gone = id
            MotionEvent.ACTION_CANCEL -> gone = -2
        }
        if (gone == -2 || gone >= 0 && gone == stick) { stick = -1; kx = cx; ky = cy; onAnalog?.invoke(0f, 0f) }
        var m = 0
        if (gone != -2) for (n in 0 until e.pointerCount) {
            val q = e.getPointerId(n)
            if (q == stick) move(e.getX(n), e.getY(n)) else if (q != gone) m = m or at(e.getX(n), e.getY(n))
        }
        if (m != mask) { if (m and mask.inv() != 0) performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY); mask = m; onInput?.invoke(m) }
        invalidate()
        return true
    }
}
