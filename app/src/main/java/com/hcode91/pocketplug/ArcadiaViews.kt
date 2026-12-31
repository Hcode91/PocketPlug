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
 * The Arcadia 2001's console: black, with the cartridge slot, a power light and a row of gold buttons in the middle and
 * a place for a controller at each side. Drawn from descriptions, with no maker's name.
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
        val hh = min(h * 0.92f, w * 0.34f)
        body.set(w * 0.03f, (h - hh) / 2, w * 0.97f, (h + hh) / 2)
        val b = body.width()
        mid.set(body.left + b * 0.13f, body.top + hh * 0.06f, body.right - b * 0.13f, body.bottom - hh * 0.08f)
        slot.set(mid.left + mid.width() * 0.18f, mid.top + mid.height() * 0.07f, mid.right - mid.width() * 0.18f, mid.top + mid.height() * 0.5f)
        cart.set(slot.left + slot.width() * 0.05f, slot.top + slot.height() * 0.1f, slot.right - slot.width() * 0.05f, slot.bottom - slot.height() * 0.1f)
        val gap = mid.width() * 0.03f; val bw = (mid.width() - gap * 6) / 5
        for ((i, k) in buttons.withIndex()) k.r.set(mid.left + gap + i * (bw + gap), mid.bottom - mid.height() * 0.3f, mid.left + gap + i * (bw + gap) + bw, mid.bottom - mid.height() * 0.07f)
    }

    override fun onDraw(c: Canvas) {
        backdrop(c, 0xFF0B0814.toInt())
        val r = body.height() * 0.09f
        p.color = 0x88000000.toInt(); c.drawRoundRect(body.left, body.top + r * 0.4f, body.right, body.bottom + r * 0.4f, r, r, p)
        fun slab(b: RectF, rad: Float, a: Long, z: Long) { p.color = Color.BLACK; p.shader = LinearGradient(0f, b.top, 0f, b.bottom, a.toInt(), z.toInt(), Shader.TileMode.CLAMP); c.drawRoundRect(b, rad, rad, p); p.shader = null }
        slab(body, r, 0xFF38383B, 0xFF17171A)
        // the two hollows the controllers live in
        for (s in 0..1) {
            val x0 = if (s == 0) body.left + body.width() * 0.02f else mid.right + body.width() * 0.02f; val x1 = if (s == 0) mid.left - body.width() * 0.02f else body.right - body.width() * 0.02f
            slab(RectF(x0, body.top + body.height() * 0.1f, x1, body.bottom - body.height() * 0.12f), r * 0.6f, 0xFF08080A, 0xFF1C1C1F)
        }
        slab(mid, r * 0.6f, 0xFFB9B6AD, 0xFF85827A)                    // brushed metal
        slab(slot, r * 0.4f, 0xFF050506, 0xFF151518)
        if (cartTitle.isNotEmpty()) {
            slab(cart, r * 0.3f, 0xFF2E2E32, 0xFF141417)
            val l = RectF(cart).apply { inset(cart.width() * 0.04f, cart.height() * 0.16f) }
            p.color = 0xFFD9C48C.toInt(); c.drawRoundRect(l, r * 0.15f, r * 0.15f, p)
            var s = cartTitle; t.label(l.height() * 0.5f, 0xFF2A2210.toInt())
            while (s.length > 6 && t.measureText(s) > l.width() * 0.94f) s = s.dropLast(2) + "…"
            c.drawText(s, l.centerX(), l.centerY() + t.textSize * 0.36f, t)
        } else { t.label(slot.height() * 0.24f, 0xFF77787C.toInt()); c.drawText("NO CARTRIDGE", slot.centerX(), slot.centerY() + t.textSize * 0.36f, t) }
        for (k in buttons) {
            val on = if (k.bit == 0) power else mask and k.bit != 0
            p.color = 0xFF3A372E.toInt(); c.drawRoundRect(RectF(k.r).apply { inset(-r * 0.1f, -r * 0.1f) }, k.r.r / 2, k.r.r / 2, p)
            slab(k.r, k.r.r / 2, if (on) 0xFFB48A30 else 0xFFF1D68A, if (on) 0xFF8A6718 else 0xFFB48A30)
            t.label(min(mid.height() * 0.1f, k.r.width() * 0.26f), 0xFF1D1C18.toInt())
            c.drawText(k.label, k.r.centerX(), k.r.top - mid.height() * 0.05f, t)
        }
        p.color = 0xFFFF3B2E.toInt(); c.drawCircle((slot.right + mid.right) / 2, slot.centerY(), mid.height() * 0.045f, p)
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

/** One of its controllers: twelve keys, a red fire button at each side, and under them the disc with its little joystick. */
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
        slab(plate, r * 0.4f, 0xFFB9B6AD, 0xFF8E8B83)
        for (i in 0..11) {
            val on = lit and ApvsBits.key(player, i) != 0; val k = keys[i]
            slab(k, r * 0.25f, if (on) 0xFFFFE28A else 0xFF2D2D31, if (on) 0xFFD9A93A else 0xFF151518)
            t.label(if (names[i].length > 1) min(k.height() * 0.36f, k.width() * 0.25f) else k.height() * 0.56f, if (on) 0xFF1D1C18.toInt() else 0xFFF1E3B8.toInt())
            c.drawText(names[i], k.centerX(), k.centerY() + t.textSize * 0.36f, t)
        }
        p.color = 0xFF0A0A0C.toInt(); c.drawCircle(cx, cy, cr * 1.05f, p)
        p.shader = RadialGradient(cx, cy, cr, intArrayOf(0xFF8E8B83.toInt(), 0xFFCFCBC0.toInt(), 0xFF77746C.toInt()), floatArrayOf(0f, 0.8f, 1f), Shader.TileMode.CLAMP)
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
