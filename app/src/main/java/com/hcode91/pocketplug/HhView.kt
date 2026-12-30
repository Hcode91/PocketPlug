package com.hcode91.pocketplug

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.*
import android.view.HapticFeedbackConstants
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.View
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.hypot
import kotlin.math.min

/**
 * Dedicated handheld / tabletop games (MAME's hh_* drivers): the case, the
 * screen (the core renders the game's own SVG artwork into the frame) and the
 * game's controls, all described by an [HhSkin] per machine. No maker's name
 * or logo is drawn.
 *
 * Input bits (hh_base.h): 0 up, 1 down, 2 left, 3 right, 4.. buttons;
 * switches are core options (setOption) and go out through [onOption].
 */
class HhView(ctx: Context, private val skin: HhSkin, private val srcW: Int, private val srcH: Int) : View(ctx), SkinPicture {

    var onInput: ((Int) -> Unit)? = null
    var onOption: ((Int, Int) -> Unit)? = null
    var onMenu: (() -> Unit)? = null
    var onReset: (() -> Unit)? = null
    /** Shown over the screen while a pet's clock is fast-forwarded. */
    @Volatile var status: String? = null
        set(v) { field = v; postInvalidate() }
    var externalMask = 0
        set(v) { field = v; postInvalidate() }

    private val frame = Bitmap.createBitmap(srcW, srcH, Bitmap.Config.ARGB_8888).apply { if (skin.parts.isNotEmpty()) eraseColor(Color.WHITE) }   // clear glass until the first picture
    private val lock = Any()
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    private val text = Paint(Paint.ANTI_ALIAS_FLAG).apply { textAlign = Paint.Align.CENTER; typeface = Typeface.DEFAULT_BOLD }
    private val dotPic = Paint()       // small colour LCDs keep their square dots
    private val pic = Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG)

    // layout in a W x H design space (skin.w x skin.h), fitted to the view
    private var sc = 1f; private var ox = 0f; private var oy = 0f
    private val pointers = HashMap<Int, Int>()     // pointer -> control index
    private val stickDir = HashMap<Int, Int>()     // pointer -> stick bits
    private var touchMask = 0
    private val optValue = IntArray(8).also { a -> skin.controls.forEach { if (it.kind == HhSkin.Kind.SWITCH) a[it.option] = it.initial } }

    fun initialOptions(): List<Pair<Int, Int>> =
        skin.controls.filter { it.kind == HhSkin.Kind.SWITCH }.flatMap { switchSets(it, optValue[it.option]) }

    private fun switchSets(k: HhSkin.Control, pos: Int): List<Pair<Int, Int>> =
        if (k.sets.isNotEmpty()) k.sets[pos] else listOf(k.option to pos)

    private val lit = BooleanArray(srcW * srcH)
    /** lit, but weaker than the others (sports games show your own player brighter) */
    private val dim = BooleanArray(srcW * srcH)

    fun updateFrame(px: IntArray) {
        if (px.size < srcW * srcH) return
        if (skin.leds.isNotEmpty()) {
            var changed = false
            for (i in 0 until srcW * srcH) { 
                val v = px[i] and 0xFFFFFF; val on = v != 0; val weak = v == 0x808080
                if (lit[i] != on || dim[i] != weak) { lit[i] = on; dim[i] = weak; changed = true }
            }
            if (changed) postInvalidate()
            return
        }
        synchronized(lock) { frame.setPixels(px, 0, srcW, 0, 0, srcW, srcH) }
        postInvalidate()
    }

    /** column -1: a lamp wired to every column of its row */
    private fun lamp(y: Int, x: Int, color: Int): Int = if (x < 0) (0 until srcW).firstOrNull { on(y, it) }.let { if (it == null) blendDark(color) else lamp(y, it, color) } else when {
        !on(y, x) -> blendDark(color)
        dim[y * srcW + x] -> Color.rgb(Color.red(color) * 6 / 10, Color.green(color) * 6 / 10, Color.blue(color) * 6 / 10)
        else -> color
    }
    private fun glow(y: Int, x: Int): Boolean = if (x < 0) (0 until srcW).any { glow(y, it) } else on(y, x) && !dim[y * srcW + x]
    private fun on(y: Int, x: Int) = y in 0 until srcH && x in 0 until srcW && lit[y * srcW + x]

    override fun onSizeChanged(w: Int, h: Int, ow: Int, oh: Int) {
        sc = min(w / skin.w, h / skin.h)
        ox = (w - skin.w * sc) / 2f
        oy = (h - skin.h * sc) / 2f
    }

    override fun onDraw(c: Canvas) {
        paint.color = Color.BLACK     // what the last drawing left (a see-through colour) would dim the first shaded part
        backdrop(c, skin.backdrop)
        c.save(); c.translate(ox, oy); c.scale(sc, sc)
        skin.drawBody(c, paint, stroke)
        skin.drawSwitched?.invoke(c, paint, stroke, optValue)
        if (skin.leds.isNotEmpty()) {
            for (l in skin.leds) drawLed(c, l)
        } else drawScreen(c)
        skin.overlay?.let { if (it(c, paint) { r, col -> on(r, col) }) postInvalidateOnAnimation() }
        val mask = touchMask or externalMask
        for (ctl in skin.controls) drawControl(c, ctl, mask)
        // menu dot
        if (skin.menu.x >= 0f) {
            paint.color = 0x55000000; c.drawCircle(skin.menu.x, skin.menu.y, 26f, paint)
            text.color = 0xCCFFFFFF.toInt(); text.textSize = 24f; c.drawText("≡", skin.menu.x, skin.menu.y + 9f, text)
        }
        c.restore()
    }

    private fun drawLed(c: Canvas, l: HhSkin.Led) {
        when (l.kind) {
            HhSkin.LedKind.ROUND -> {
                val o = glow(l.row, l.col)
                paint.color = lamp(l.row, l.col, l.color)
                c.drawCircle(l.x, l.y, l.r, paint)
                if (o) { paint.color = (l.color and 0x00FFFFFF) or 0x40000000; c.drawCircle(l.x, l.y, l.r * 1.9f, paint)
                    if (l.text.isEmpty()) { paint.color = 0x88FFFFFF.toInt(); c.drawCircle(l.x - l.r * 0.3f, l.y - l.r * 0.3f, l.r * 0.3f, paint) } }
                if (l.text.isNotEmpty()) {
                    text.color = l.textColor; text.textSize = l.r * 0.95f
                    c.drawText(l.text, l.x, l.y + l.r * 0.34f, text)
                }
            }
            HhSkin.LedKind.BAR -> {
                // a thin upright lamp; l.r = half its height
                val o = glow(l.row, l.col)
                paint.color = lamp(l.row, l.col, l.color)
                c.drawRoundRect(l.x - l.r * 0.3f, l.y - l.r, l.x + l.r * 0.3f, l.y + l.r, l.r * 0.1f, l.r * 0.1f, paint)
                if (o) { paint.color = (l.color and 0x00FFFFFF) or 0x30000000; c.drawRoundRect(l.x - l.r * 0.7f, l.y - l.r * 1.3f, l.x + l.r * 0.7f, l.y + l.r * 1.3f, l.r * 0.5f, l.r * 0.5f, paint) }
            }
            HhSkin.LedKind.HBAR -> {
                // a flat lying lamp; l.r = half its width
                val o = glow(l.row, l.col)
                val hh = l.r * 0.36f
                paint.color = lamp(l.row, l.col, l.color)
                c.drawRoundRect(l.x - l.r, l.y - hh, l.x + l.r, l.y + hh, hh * 0.3f, hh * 0.3f, paint)
                if (o) { paint.color = (l.color and 0x00FFFFFF) or 0x30000000; c.drawRoundRect(l.x - l.r * 1.25f, l.y - hh * 2.2f, l.x + l.r * 1.25f, l.y + hh * 2.2f, hh, hh, paint) }
            }
            HhSkin.LedKind.DIGIT -> {
                // 7 segments a-g on columns 0-6 of the row; l.r = digit height
                val h = l.r; val w = h * 0.55f; val t = h * 0.12f
                val x0 = l.x - w / 2; val y0 = l.y - h / 2
                val segs = arrayOf(
                    floatArrayOf(x0 + t, y0, x0 + w - t, y0 + t), floatArrayOf(x0 + w - t, y0 + t, x0 + w, y0 + h / 2 - t / 2),
                    floatArrayOf(x0 + w - t, y0 + h / 2 + t / 2, x0 + w, y0 + h - t), floatArrayOf(x0 + t, y0 + h - t, x0 + w - t, y0 + h),
                    floatArrayOf(x0, y0 + h / 2 + t / 2, x0 + t, y0 + h - t), floatArrayOf(x0, y0 + t, x0 + t, y0 + h / 2 - t / 2),
                    floatArrayOf(x0 + t, y0 + h / 2 - t / 2, x0 + w - t, y0 + h / 2 + t / 2))
                for (i in 0 until 7) {
                    paint.color = lamp(l.row, i, l.color)
                    val sg = segs[i]; c.drawRoundRect(sg[0], sg[1], sg[2], sg[3], t / 2, t / 2, paint)
                }
            }
        }
    }

    private fun blendDark(c: Int) = Color.rgb(Color.red(c) / 6 + 18, Color.green(c) / 6 + 14, Color.blue(c) / 6 + 14)

    /** white LCD glass -> clear, dark segments -> dark ink */
    private val ink = Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG).apply {
        colorFilter = ColorMatrixColorFilter(ColorMatrix(floatArrayOf(
            0f, 0f, 0f, 0f, 18f,
            0f, 0f, 0f, 0f, 20f,
            0f, 0f, 0f, 0f, 16f,
            -0.33f, -0.33f, -0.34f, 0f, 255f)))
    }

    private fun drawScreen(c: Canvas) {
        if (skin.parts.isNotEmpty()) {
            synchronized(lock) {
                for (p in skin.parts) {
                    val src = Rect(0, (p.srcTop * srcH).toInt(), srcW, (p.srcBottom * srcH).toInt())
                    c.drawBitmap(frame, src, p.dst, ink)
                }
            }
            return
        }
        val s = skin.screen
        if (s.isEmpty) return                    // a controller for a TV game: no screen of its own
        // screen bezel and picture
        paint.color = skin.bezel
        c.drawRoundRect(RectF(s.left - skin.bezelPad, s.top - skin.bezelPad, s.right + skin.bezelPad, s.bottom + skin.bezelPad), skin.bezelPad, skin.bezelPad, paint)
        paint.color = Color.BLACK; c.drawRect(s, paint)
        if (skin.screenRotate != 0) synchronized(lock) {
            // a sideways tube: fit the turned picture, then draw it turned about the window's centre
            val fa = srcH.toFloat() / srcW; val sa = s.width() / s.height()
            val (dw, dh) = if (fa > sa) s.width() to s.width() / fa else s.height() * fa to s.height()
            c.save(); c.rotate(skin.screenRotate.toFloat(), s.centerX(), s.centerY())
            c.drawBitmap(frame, null, RectF(s.centerX() - dh / 2, s.centerY() - dw / 2, s.centerX() + dh / 2, s.centerY() + dw / 2), pic)
            c.restore()
        } else synchronized(lock) {
            // keep the artwork's aspect inside the screen window
            val fa = srcW.toFloat() / srcH; val sa = s.width() / s.height()
            val dst = if (fa > sa) { val hh = s.width() / fa; RectF(s.left, s.centerY() - hh / 2, s.right, s.centerY() + hh / 2) }
                      else { val ww = s.height() * fa; RectF(s.centerX() - ww / 2, s.top, s.centerX() + ww / 2, s.bottom) }
            c.drawBitmap(frame, null, dst, if (srcW <= 96) dotPic else pic)
        }
        // a little glass sheen
        paint.shader = LinearGradient(s.left, s.top, s.left, s.bottom, 0x22FFFFFF, 0x00FFFFFF, Shader.TileMode.CLAMP)
        c.drawRect(s.left, s.top, s.right, s.top + s.height() * 0.4f, paint); paint.shader = null
        status?.let { t ->
            paint.color = 0xD0101418.toInt(); c.drawRect(s, paint)
            text.color = Color.WHITE; text.textSize = s.width() * 0.085f
            t.split('\n').forEachIndexed { i, line -> c.drawText(line, s.centerX(), s.centerY() + (i * 1.5f - 0.3f) * text.textSize, text) }
        }
    }

    private fun buttonShape(c: Canvas, k: HhSkin.Control, dy: Float) {
        val l = k.x - k.bw / 2; val t = k.y - k.bh / 2 + dy; val r = l + k.bw; val b = t + k.bh
        val rad = when (k.form) { HhSkin.Form.SQUARE -> k.bh * 0.08f; HhSkin.Form.PILL -> k.bh / 2; else -> k.bh * 0.3f }
        when (k.form) {
            HhSkin.Form.ARROW_UP, HhSkin.Form.ARROW_DOWN -> {
                val up = k.form == HhSkin.Form.ARROW_UP
                fun y(f: Float) = if (up) t + k.bh * f else b - k.bh * f
                val inset = k.bw * 0.13f
                c.drawPath(Path().apply { moveTo(k.x, y(0f)); lineTo(r, y(0.48f)); lineTo(r - inset, y(0.6f)); lineTo(r - inset, y(1f))
                    lineTo(l + inset, y(1f)); lineTo(l + inset, y(0.6f)); lineTo(l, y(0.48f)); close() }, paint)
            }
            HhSkin.Form.ARROW_LEFT, HhSkin.Form.ARROW_RIGHT -> {
                val left = k.form == HhSkin.Form.ARROW_LEFT; val cy = (t + b) / 2
                fun x(f: Float) = if (left) l + k.bw * f else r - k.bw * f
                val inset = k.bh * 0.13f
                c.drawPath(Path().apply { moveTo(x(0f), cy); lineTo(x(0.48f), t); lineTo(x(0.6f), t + inset); lineTo(x(1f), t + inset)
                    lineTo(x(1f), b - inset); lineTo(x(0.6f), b - inset); lineTo(x(0.48f), b); close() }, paint)
            }
            HhSkin.Form.ARROW_UL, HhSkin.Form.ARROW_UR, HhSkin.Form.ARROW_DL, HhSkin.Form.ARROW_DR -> {
                c.save(); c.rotate(when (k.form) { HhSkin.Form.ARROW_UL -> -45f; HhSkin.Form.ARROW_UR -> 45f; HhSkin.Form.ARROW_DL -> -135f; else -> 135f }, k.x, (t + b) / 2)
                fun y(f: Float) = t + k.bh * f
                val inset = k.bw * 0.3f
                c.drawPath(Path().apply { moveTo(k.x, y(0f)); lineTo(r, y(0.52f)); lineTo(r - inset, y(0.5f)); lineTo(r - inset, y(1f))
                    lineTo(l + inset, y(1f)); lineTo(l + inset, y(0.5f)); lineTo(l, y(0.52f)); close() }, paint)
                c.restore()
            }
            HhSkin.Form.TRI_UP -> c.drawPath(Path().apply { moveTo(k.x, t); lineTo(r, b); lineTo(l, b); close() }, paint)
            HhSkin.Form.TRI_DOWN -> c.drawPath(Path().apply { moveTo(k.x, b); lineTo(r, t); lineTo(l, t); close() }, paint)
            HhSkin.Form.TRI_LEFT -> c.drawPath(Path().apply { moveTo(l, (t + b) / 2); lineTo(r, t); lineTo(r, b); close() }, paint)
            HhSkin.Form.TRI_RIGHT -> c.drawPath(Path().apply { moveTo(r, (t + b) / 2); lineTo(l, t); lineTo(l, b); close() }, paint)
            HhSkin.Form.TAG -> c.drawPath(Path().apply { val d = k.bh * 0.3f
                moveTo(l, (t + b) / 2); lineTo(l + d, t); lineTo(r - d * 0.4f, t); lineTo(r, t + d * 0.4f); lineTo(r, b - d * 0.4f); lineTo(r - d * 0.4f, b); lineTo(l + d, b); close() }, paint)
            HhSkin.Form.KIDNEY -> c.drawPath(kidneyPath(l, t, r, b), paint)
            HhSkin.Form.STAR -> c.drawPath(starPath(k.x, (t + b) / 2, k.bw / 2), paint)
            HhSkin.Form.FLOWER -> { val q = k.bw / 2; val y = (t + b) / 2
                for (i in 0 until 8) { val a = Math.toRadians(i * 45.0); c.drawCircle(k.x + q * 0.72f * Math.cos(a).toFloat(), y + q * 0.72f * Math.sin(a).toFloat(), q * 0.3f, paint) }
                c.drawCircle(k.x, y, q * 0.76f, paint) }
            HhSkin.Form.OVAL -> c.drawOval(l, t, r, b, paint)
            else -> c.drawRoundRect(l, t, r, b, rad, rad, paint)
        }
    }

    private fun drawControl(c: Canvas, k: HhSkin.Control, mask: Int) {
        text.textSize = k.labelSize
        when (k.kind) {
            HhSkin.Kind.STICK -> {
                val dir = if (k.dirs == null) (mask shr k.stickShift) and 0xF else (0..3).sumOf { if (mask and k.dirs[it] != 0) 1 shl it else 0 }
                val dx = (if (dir and 8 != 0) 1 else 0) - (if (dir and 4 != 0) 1 else 0)
                val dy = (if (dir and 2 != 0) 1 else 0) - (if (dir and 1 != 0) 1 else 0)
                if (k.pad != HhSkin.Pad.BALL) { drawPad(c, k, dir, dx, dy); return }
                paint.color = k.base; c.drawCircle(k.x, k.y, k.r, paint)
                paint.color = 0x33000000; c.drawCircle(k.x, k.y, k.r * 0.75f, paint)
                if (k.arrows) {
                    paint.color = 0xFFF0F0F0.toInt()
                    val a = k.r * 0.17f; val d = k.r * 1.0f
                    for ((ux, uy) in listOf(0f to -1f, 0f to 1f, -1f to 0f, 1f to 0f)) {
                        val cx = k.x + ux * d; val cy = k.y + uy * d
                        c.drawPath(Path().apply {
                            moveTo(cx + ux * a, cy + uy * a)
                            lineTo(cx - ux * a + uy * a, cy - uy * a + ux * a)
                            lineTo(cx - ux * a - uy * a, cy - uy * a - ux * a); close()
                        }, paint)
                    }
                }
                val kx = k.x + dx * k.r * 0.35f; val ky = k.y + dy * k.r * 0.35f
                paint.color = 0xFF202020.toInt(); c.drawCircle(k.x, k.y, k.r * 0.2f, paint)
                stroke.color = 0xFF202020.toInt(); stroke.strokeWidth = k.r * 0.22f; c.drawLine(k.x, k.y, kx, ky, stroke)
                paint.color = k.color; c.drawCircle(kx, ky, k.r * k.knob, paint)
                paint.color = 0x44FFFFFF; c.drawCircle(kx - k.r * k.knob * 0.3f, ky - k.r * k.knob * 0.3f, k.r * k.knob * 0.38f, paint)
            }
            HhSkin.Kind.BUTTON -> if (k.clear) {
                if (if (k.code) mask and CODE_BITS == k.bit else mask and k.bit != 0) { paint.color = 0x55000000; if (k.bw > 0f) buttonShape(c, k, 0f) else c.drawCircle(k.x, k.y, k.r, paint) }
            } else if (k.bw > 0f) {
                val down = if (k.reset) pointers.values.any { skin.controls[it] === k } else mask and k.bit != 0
                val off = if (down) 5f else 0f
                c.save(); c.rotate(k.tilt, k.x, k.y)
                paint.color = darker(darker(k.color)); buttonShape(c, k, 8f)
                paint.color = if (down) darker(k.color) else k.color
                buttonShape(c, k, off)
                if (!down && k.shine && k.form == HhSkin.Form.SOFT) { paint.color = 0x30FFFFFF; c.drawRoundRect(k.x - k.bw / 2 + 8f, k.y - k.bh / 2 + 6f, k.x + k.bw / 2 - 8f, k.y - k.bh / 2 + k.bh * 0.3f, 10f, 10f, paint) }
                if (k.face.isNotEmpty()) {
                    text.color = k.faceColor; text.textSize = k.faceSize
                    val lines = k.face.split("\n")
                    val y0 = k.y + off - (lines.size - 1) * k.faceSize * 0.55f + k.faceSize * 0.36f
                    lines.forEachIndexed { li, ln -> c.drawText(ln, k.x, y0 + li * k.faceSize * 1.1f, text) }
                    text.textSize = k.labelSize
                }
                c.restore()
            } else {
                val down = mask and k.bit != 0
                paint.color = k.base; c.drawCircle(k.x, k.y, k.r * 1.18f, paint)
                paint.color = if (down) darker(k.color) else k.color
                c.drawCircle(k.x, k.y + (if (down) k.r * 0.06f else 0f), k.r, paint)
                if (!down) { paint.color = 0x33FFFFFF; c.drawCircle(k.x - k.r * 0.3f, k.y - k.r * 0.3f, k.r * 0.3f, paint) }
            }
            HhSkin.Kind.SWITCH -> {
                // a slide switch with its positions labelled underneath
                val n = k.positions.size
                if (k.vertical) {
                    val hgt = k.r * 2f * n; val top = k.y - hgt / 2
                    paint.color = 0xFF151515.toInt(); c.drawRoundRect(k.x - k.r * 0.45f, top, k.x + k.r * 0.45f, top + hgt, k.r * 0.4f, k.r * 0.4f, paint)
                    val v = optValue[k.option]
                    val ky = top + k.r * (2 * v + 1)
                    paint.color = k.color; c.drawRoundRect(k.x - k.r * 0.9f, ky - k.r * 0.6f, k.x + k.r * 0.9f, ky + k.r * 0.6f, k.r * 0.25f, k.r * 0.25f, paint)
                    text.color = k.labelColor
                    for (i in 0 until n) c.drawText(k.positions[i], k.x + (if (k.labelLeft) -1 else 1) * (k.r + k.labelSize), top + k.r * (2 * i + 1) + k.labelSize * 0.35f, text)
                    if (k.label.isNotEmpty()) c.drawText(k.label, k.x, top - k.labelSize * 1.6f, text)
                    return
                }
                val w = k.r * 2f * n; val l = k.x - w / 2
                if (k.plate != 0) { paint.color = k.plate; c.drawRect(k.x - k.plateW / 2, k.y - k.plateH / 2, k.x + k.plateW / 2, k.y + k.plateH / 2, paint)
                    paint.color = 0x22000000; c.drawRect(k.x - k.plateW / 2, k.y + k.plateH / 2 - 4f, k.x + k.plateW / 2, k.y + k.plateH / 2, paint) }
                paint.color = 0xFF151515.toInt(); c.drawRoundRect(l, k.y - k.r * 0.45f, l + w, k.y + k.r * 0.45f, k.r * 0.4f, k.r * 0.4f, paint)
                val v = optValue[k.option]
                val kx = l + k.r * (2 * v + 1)
                paint.color = k.color; c.drawRoundRect(kx - k.r * 0.8f, k.y - k.r * 0.55f, kx + k.r * 0.8f, k.y + k.r * 0.55f, k.r * 0.25f, k.r * 0.25f, paint)
                text.color = k.labelColor
                if (k.sideLabels && n == 3) {
                    text.textAlign = Paint.Align.RIGHT; c.drawText(k.positions[0], l - 12f, k.y + k.labelSize * 0.35f, text)
                    text.textAlign = Paint.Align.CENTER; c.drawText(k.positions[1], k.x, k.y - k.r * 0.7f, text)
                    text.textAlign = Paint.Align.LEFT; c.drawText(k.positions[2], l + w + 12f, k.y + k.labelSize * 0.35f, text)
                    text.textAlign = Paint.Align.CENTER
                } else for (i in 0 until n) c.drawText(k.positions[i], l + k.r * (2 * i + 1), k.y + k.r + k.labelSize, text)
            }
        }
        if (k.label.isNotEmpty()) {
            text.color = k.labelColor
            val ly = if (k.labelAbove) k.y - k.r * 1.3f - k.labelSize * 0.3f else k.y + k.r * 1.3f + k.labelSize
            if (k.kind != HhSkin.Kind.SWITCH || k.labelAbove) c.drawText(k.label, k.x, ly, text)
        }
    }

    /** direction pads: the pressed side sinks and darkens (or lightens, on a black pad) */
    private fun drawPad(c: Canvas, k: HhSkin.Control, dir: Int, dx: Int, dy: Int) {
        val r = k.r; val dark = Color.luminance(k.color) < 0.12f
        val hit = if (dark) 0x48FFFFFF else 0x50000000
        val sides = listOf(1 to 0f, 8 to 90f, 2 to 180f, 4 to 270f)      // up, right, down, left: the bit and the turn from "up"
        if (k.pad == HhSkin.Pad.NONE) {
            paint.color = 0x40000000
            for ((bit, turn) in sides) if (dir and bit != 0) { c.save(); c.rotate(turn, k.x, k.y); c.drawCircle(k.x, k.y - r * 0.62f, r * 0.3f, paint); c.restore() }
            return
        }
        when (k.pad) {
            HhSkin.Pad.CROSS -> {
                val w = r * 0.34f; val e = r * 0.15f; val rad = r * 0.12f
                if (k.base != 0) { paint.color = k.base
                    c.drawRoundRect(k.x - w - e, k.y - r - e, k.x + w + e, k.y + r + e, rad + e, rad + e, paint); c.drawRoundRect(k.x - r - e, k.y - w - e, k.x + r + e, k.y + w + e, rad + e, rad + e, paint) }
                paint.color = darker(k.color)
                c.drawRoundRect(k.x - w, k.y - r + 6f, k.x + w, k.y + r + 6f, rad, rad, paint); c.drawRoundRect(k.x - r, k.y - w + 6f, k.x + r, k.y + w + 6f, rad, rad, paint)
                paint.color = k.color
                c.drawRoundRect(k.x - w, k.y - r, k.x + w, k.y + r, rad, rad, paint); c.drawRoundRect(k.x - r, k.y - w, k.x + r, k.y + w, rad, rad, paint)
                for ((bit, turn) in sides) { c.save(); c.rotate(turn, k.x, k.y)
                    if (dir and bit != 0) { paint.color = hit; c.drawRoundRect(k.x - w, k.y - r, k.x + w, k.y - w, rad, rad, paint) }
                    paint.color = 0x30000000; for (i in 0 until 3) c.drawRect(k.x - w * 0.6f, k.y - r * (0.88f - i * 0.13f), k.x + w * 0.6f, k.y - r * (0.84f - i * 0.13f), paint)
                    c.restore() }
                paint.color = 0x28000000; c.drawCircle(k.x, k.y, w * 0.7f, paint)
            }
            HhSkin.Pad.WEDGES, HhSkin.Pad.KEYS -> {
                val shape = Path()
                if (k.pad == HhSkin.Pad.WEDGES) {
                    shape.addArc(RectF(k.x - r, k.y - r, k.x + r, k.y + r), -115f, 50f)
                    shape.lineTo(k.x + r * 0.13f, k.y - r * 0.24f); shape.lineTo(k.x - r * 0.13f, k.y - r * 0.24f); shape.close()
                } else {
                    shape.moveTo(k.x - r * 0.26f, k.y - r); shape.lineTo(k.x + r * 0.26f, k.y - r); shape.lineTo(k.x + r * 0.34f, k.y - r * 0.92f)
                    shape.lineTo(k.x + r * 0.34f, k.y - r * 0.44f); shape.lineTo(k.x, k.y - r * 0.1f); shape.lineTo(k.x - r * 0.34f, k.y - r * 0.44f); shape.lineTo(k.x - r * 0.34f, k.y - r * 0.92f); shape.close()
                }
                if (k.base != 0) { paint.color = k.base; c.drawCircle(k.x, k.y, r * 1.12f, paint) }
                for ((bit, turn) in sides) {
                    c.save(); c.translate(0f, 6f); c.rotate(turn, k.x, k.y); paint.color = darker(k.color); c.drawPath(shape, paint); c.restore()
                    c.save(); c.rotate(turn, k.x, k.y); paint.color = k.color; c.drawPath(shape, paint)
                    if (dir and bit != 0) { paint.color = hit; c.drawPath(shape, paint) }
                    paint.color = if (dark) 0x38FFFFFF else 0x38000000
                    c.drawPath(Path().apply { moveTo(k.x, k.y - r * 0.84f); lineTo(k.x + r * 0.11f, k.y - r * 0.68f); lineTo(k.x - r * 0.11f, k.y - r * 0.68f); close() }, paint)
                    c.restore()
                }
            }
            else -> {   // the disc tips towards the thumb
                val tx = dx * r * 0.07f; val ty = dy * r * 0.07f
                paint.color = k.base; c.drawCircle(k.x, k.y, r * 1.1f, paint)
                paint.color = k.color; c.drawCircle(k.x + tx, k.y + ty, r * 0.94f, paint)
                paint.color = 0x30000000; c.drawCircle(k.x + tx, k.y + ty, r * 0.62f, paint)
                paint.color = 0x14FFFFFF; c.drawCircle(k.x + tx * 2, k.y + ty * 2, r * 0.56f, paint)
                for ((bit, turn) in sides) { c.save(); c.rotate(turn, k.x, k.y); paint.color = if (dir and bit != 0) 0xC0FFFFFF.toInt() else 0x58FFFFFF
                    c.drawPath(Path().apply { moveTo(k.x, k.y - r * 0.86f); lineTo(k.x + r * 0.11f, k.y - r * 0.7f); lineTo(k.x - r * 0.11f, k.y - r * 0.7f); close() }, paint); c.restore() }
                paint.color = 0x40000000; c.drawCircle(k.x + tx, k.y + ty, r * 0.07f, paint)
            }
        }
    }

    private fun darker(c: Int) = Color.rgb(Color.red(c) * 6 / 10, Color.green(c) * 6 / 10, Color.blue(c) * 6 / 10)

    // ---- touch ----
    private fun hit(sx: Float, sy: Float): Int {
        val x = (sx - ox) / sc; val y = (sy - oy) / sc
        skin.controls.forEachIndexed { i, k ->
            val reach = if (k.kind == HhSkin.Kind.SWITCH) k.r * k.positions.size + 20f else k.r * 1.6f
            if (k.kind == HhSkin.Kind.SWITCH && k.vertical) {
                if (abs(x - k.x) < k.r * 2.5f && abs(y - k.y) < reach) return i
            } else if (k.kind == HhSkin.Kind.SWITCH) {
                if (abs(x - k.x) < reach && abs(y - k.y) < k.r * 2f) return i
            } else if (k.bw > 0f) {
                val slop = if (k.code) 1f else 20f     // squares of a page touch each other
                if (abs(x - k.x) < k.bw / 2 + slop && abs(y - k.y) < k.bh / 2 + slop) return i
            } else if (hypot(x - k.x, y - k.y) < reach) {
                // a stick and a direction pad side by side: the nearer one takes the thumb
                val d = hypot(x - k.x, y - k.y) / k.r
                if (k.kind != HhSkin.Kind.STICK || skin.controls.none { it !== k && it.kind == HhSkin.Kind.STICK && hypot(x - it.x, y - it.y) / it.r < d }) return i
            }
        }
        if (skin.menu.x >= 0f && hypot(x - skin.menu.x, y - skin.menu.y) < 60f) return -2
        return -1
    }

    private fun stickBits(k: HhSkin.Control, sx: Float, sy: Float): Int {
        val x = (sx - ox) / sc - k.x; val y = (sy - oy) / sc - k.y
        if (hypot(x, y) < k.r * 0.25f) return 0
        val a = Math.toDegrees(atan2(y.toDouble(), x.toDouble()))
        var m = 0
        if (k.eightWay) {
            if (a > -157.5 && a < -22.5) m = m or 1
            if (a > 22.5 && a < 157.5) m = m or 2
            if (a > 112.5 || a < -112.5) m = m or 4
            if (a > -67.5 && a < 67.5) m = m or 8
        } else {
            m = when {
                a >= -135 && a < -45 -> 1
                a >= 45 && a < 135 -> 2
                a >= 135 || a < -135 -> 4
                else -> 8
            }
        }
        return m
    }

    private fun update() {
        var m = 0
        for ((p, i) in pointers) {
            val k = skin.controls[i]
            val d = stickDir[p] ?: 0
            if (k.code) { m = m and CODE_BITS.inv() or k.bit; continue }
            m = m or if (k.kind != HhSkin.Kind.STICK) k.bit else if (k.dirs == null) d shl k.stickShift else (0..3).sumOf { if (d shr it and 1 != 0) k.dirs[it] else 0 }
        }
        if (m != touchMask) {
            if (m and touchMask.inv() != 0) performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
            touchMask = m
            onInput?.invoke(m)
            invalidate()
        }
    }

    private val rollAt = HashMap<Int, PointF>()
    private val roll = FloatArray(4)
    /** how far ball [n] was dragged since the last call, in the skin's own units */
    fun takeRoll(n: Int): Pair<Float, Float> = synchronized(roll) { (roll[n * 2] to roll[n * 2 + 1]).also { roll[n * 2] = 0f; roll[n * 2 + 1] = 0f } }

    // ---- the screen at another size (SkinFrame) ----
    override val keepsShape get() = skin.leds.isNotEmpty() || skin.parts.isNotEmpty()
    override fun pictureArea(): RectF? {
        val r = RectF()
        if (skin.picture != null) r.set(skin.picture)
        else if (skin.leds.isNotEmpty()) {
            // the lamps together, unless they are among the buttons
            for (l in skin.leds) { val w = l.r * if (l.kind == HhSkin.LedKind.DIGIT) 0.4f else 1.4f; val h = l.r * if (l.kind == HhSkin.LedKind.DIGIT) 0.65f else 1.4f; r.union(l.x - w, l.y - h, l.x + w, l.y + h) }
            // (a few lamps are not a picture)
            if (skin.leds.sumOf { l -> if (l.kind == HhSkin.LedKind.DIGIT) 3 else 1 as Int } < 6 || skin.controls.count { r.contains(it.x, it.y) } > 2) return null
        } else if (skin.parts.isNotEmpty()) for (p in skin.parts) r.union(p.dst)
        else r.set(skin.screen)
        return if (r.isEmpty) null else RectF(ox + r.left * sc, oy + r.top * sc, ox + r.right * sc, oy + r.bottom * sc)
    }
    override fun controlAt(x: Float, y: Float): Boolean = hit(x, y) != -1

    @SuppressLint("ClickableViewAccessibility")
    override fun onTouchEvent(e: MotionEvent): Boolean {
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN, MotionEvent.ACTION_POINTER_DOWN -> {
                val i = e.actionIndex; val id = e.getPointerId(i)
                val h = hit(e.getX(i), e.getY(i))
                when {
                    h == -2 -> onMenu?.invoke()
                    h >= 0 -> {
                        val k = skin.controls[h]
                        if (k.kind == HhSkin.Kind.SWITCH) {
                            val n = k.positions.size
                            // tap the left or right half to move the slider that way
                            val v = optValue[k.option]
                            optValue[k.option] = if (k.vertical) {
                                // tap a position to move the slider there
                                val y = (e.getY(i) - oy) / sc
                                ((y - (k.y - k.r * n)) / (2 * k.r)).toInt().coerceIn(0, n - 1)
                            } else {
                                val x = (e.getX(i) - ox) / sc
                                if (x < k.x - k.r * 0.5f) maxOf(0, v - 1) else if (x > k.x + k.r * 0.5f) minOf(n - 1, v + 1) else (v + 1) % n
                            }
                            for ((o, value) in switchSets(k, optValue[k.option])) onOption?.invoke(o, value)
                            performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
                            invalidate()
                        } else {
                            pointers[id] = h
                            if (k.reset) { onReset?.invoke(); performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY); invalidate() }
                            if (k.kind == HhSkin.Kind.STICK) stickDir[id] = stickBits(k, e.getX(i), e.getY(i))
                            if (k.ball >= 0) rollAt[id] = PointF(e.getX(i), e.getY(i))
                            update()
                        }
                    }
                }
            }
            MotionEvent.ACTION_MOVE -> {
                for (i in 0 until e.pointerCount) {
                    val id = e.getPointerId(i)
                    val idx = pointers[id] ?: continue
                    val k = skin.controls[idx]
                    if (k.kind == HhSkin.Kind.STICK) stickDir[id] = stickBits(k, e.getX(i), e.getY(i))
                    if (k.ball >= 0) rollAt[id]?.let { synchronized(roll) { roll[k.ball * 2] += (e.getX(i) - it.x) / sc; roll[k.ball * 2 + 1] += (e.getY(i) - it.y) / sc }; it.set(e.getX(i), e.getY(i)) }
                }
                update()
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_POINTER_UP -> {
                val id = e.getPointerId(e.actionIndex); if (pointers.remove(id)?.let { skin.controls[it].reset } == true) invalidate(); stickDir.remove(id); update()
            }
            MotionEvent.ACTION_CANCEL -> { pointers.clear(); stickDir.clear(); update() }
        }
        return true
    }

    companion object {
        /** games whose buttons aren't the usual pad: gamepad / keyboard key to input bits */
        fun keyBit(id: String, code: Int): Int = when (id) {
            "cpatrolm" -> when (code) {   // trigger, reload
                KeyEvent.KEYCODE_BUTTON_A, KeyEvent.KEYCODE_BUTTON_R1, KeyEvent.KEYCODE_BUTTON_R2, KeyEvent.KEYCODE_SPACE, KeyEvent.KEYCODE_BUTTON_START -> 1
                KeyEvent.KEYCODE_BUTTON_B, KeyEvent.KEYCODE_BUTTON_L1, KeyEvent.KEYCODE_BUTTON_L2, KeyEvent.KEYCODE_R -> 2
                else -> 0
            }
            "conyteni", "conyping", "conyfght" -> {
                val fight = id == "conyfght"
                fun move(n: Int) = 1 shl (8 + n)
                when (code) {
                    KeyEvent.KEYCODE_BUTTON_START, KeyEvent.KEYCODE_ENTER -> 0x10
                    KeyEvent.KEYCODE_BUTTON_SELECT, KeyEvent.KEYCODE_ESCAPE -> 0x20
                    KeyEvent.KEYCODE_BUTTON_X, KeyEvent.KEYCODE_Z -> move(if (fight) 1 else 8)
                    KeyEvent.KEYCODE_BUTTON_Y, KeyEvent.KEYCODE_X -> move(if (fight) 5 else 10)
                    KeyEvent.KEYCODE_BUTTON_A, KeyEvent.KEYCODE_C -> move(12)
                    KeyEvent.KEYCODE_BUTTON_B, KeyEvent.KEYCODE_V -> if (fight) move(9) else 0x20
                    KeyEvent.KEYCODE_BUTTON_L1 -> if (fight) move(3) else 0
                    KeyEvent.KEYCODE_BUTTON_R1 -> if (fight) move(7) else 0
                    else -> keyBit(code) and 0xF
                }
            }
            "ebball", "ebball2", "ebball3" -> when (code) {       // A bats; the shoulders are the second player's pitches
                KeyEvent.KEYCODE_BUTTON_A, KeyEvent.KEYCODE_ENTER, KeyEvent.KEYCODE_SPACE, KeyEvent.KEYCODE_DPAD_DOWN -> 0x10
                KeyEvent.KEYCODE_BUTTON_X, KeyEvent.KEYCODE_S -> if (id == "ebball") 0 else 0x800
                KeyEvent.KEYCODE_BUTTON_B, KeyEvent.KEYCODE_BUTTON_START, KeyEvent.KEYCODE_C -> if (id == "ebball2") 0 else 0x400
                KeyEvent.KEYCODE_BUTTON_Y, KeyEvent.KEYCODE_D -> if (id == "ebball3") 0x1000 else 0
                KeyEvent.KEYCODE_BUTTON_L1, KeyEvent.KEYCODE_1 -> 0x20
                KeyEvent.KEYCODE_BUTTON_R1, KeyEvent.KEYCODE_2 -> 0x40
                KeyEvent.KEYCODE_BUTTON_L2, KeyEvent.KEYCODE_3 -> 0x80
                KeyEvent.KEYCODE_BUTTON_R2, KeyEvent.KEYCODE_4 -> 0x100
                KeyEvent.KEYCODE_BUTTON_SELECT, KeyEvent.KEYCODE_5 -> 0x200
                else -> 0
            }
            "ebknight" -> when (code) {
                KeyEvent.KEYCODE_DPAD_LEFT, KeyEvent.KEYCODE_BUTTON_L1, KeyEvent.KEYCODE_BUTTON_L2, KeyEvent.KEYCODE_A, KeyEvent.KEYCODE_SHIFT_LEFT -> 0x04
                KeyEvent.KEYCODE_DPAD_RIGHT, KeyEvent.KEYCODE_BUTTON_R1, KeyEvent.KEYCODE_BUTTON_R2, KeyEvent.KEYCODE_BUTTON_B, KeyEvent.KEYCODE_D, KeyEvent.KEYCODE_SHIFT_RIGHT -> 0x08
                KeyEvent.KEYCODE_BUTTON_A, KeyEvent.KEYCODE_BUTTON_START, KeyEvent.KEYCODE_DPAD_DOWN, KeyEvent.KEYCODE_SPACE, KeyEvent.KEYCODE_ENTER -> 0x10
                else -> 0
            }
            "efootb4" -> when (code) {                            // A runs with the ball, B passes, X kicks, START is STATUS
                KeyEvent.KEYCODE_BUTTON_A, KeyEvent.KEYCODE_SPACE, KeyEvent.KEYCODE_Z -> 0x10
                KeyEvent.KEYCODE_BUTTON_B, KeyEvent.KEYCODE_X -> 0x20
                KeyEvent.KEYCODE_BUTTON_X, KeyEvent.KEYCODE_BUTTON_Y, KeyEvent.KEYCODE_C -> 0x40
                KeyEvent.KEYCODE_BUTTON_START, KeyEvent.KEYCODE_BUTTON_SELECT, KeyEvent.KEYCODE_ENTER -> 0x80
                else -> keyBit(code) and 0xF
            }
            "einvader", "einvader2", "einspace", "egalaxn2" -> when (code) {   // left, right and fire
                KeyEvent.KEYCODE_BUTTON_SELECT, KeyEvent.KEYCODE_TAB -> if (id == "einspace") 0x20 else 0
                KeyEvent.KEYCODE_BUTTON_START, KeyEvent.KEYCODE_ENTER -> if (id == "einspace") 0x40 else 0
                KeyEvent.KEYCODE_BUTTON_A, KeyEvent.KEYCODE_BUTTON_B, KeyEvent.KEYCODE_BUTTON_X, KeyEvent.KEYCODE_BUTTON_Y, KeyEvent.KEYCODE_SPACE, KeyEvent.KEYCODE_Z, KeyEvent.KEYCODE_X -> 0x10
                else -> keyBit(code) and 0xF
            }
            "elecbowl" -> when (code) {                           // A rolls, START is a new game
                KeyEvent.KEYCODE_BUTTON_A, KeyEvent.KEYCODE_BUTTON_B, KeyEvent.KEYCODE_BUTTON_X, KeyEvent.KEYCODE_SPACE, KeyEvent.KEYCODE_Z -> 0x10
                KeyEvent.KEYCODE_BUTTON_START, KeyEvent.KEYCODE_N -> 0x20
                else -> 0
            }
            "elecdet" -> when (code) {                            // A ENTER, B END TURN, X SUSPECT, Y PRIVATE QUESTION, R1 I ACCUSE, START / SELECT on and off; digits on a keyboard
                in KeyEvent.KEYCODE_0..KeyEvent.KEYCODE_9 -> 1 shl (code - KeyEvent.KEYCODE_0)
                in KeyEvent.KEYCODE_NUMPAD_0..KeyEvent.KEYCODE_NUMPAD_9 -> 1 shl (code - KeyEvent.KEYCODE_NUMPAD_0)
                KeyEvent.KEYCODE_BUTTON_A, KeyEvent.KEYCODE_ENTER, KeyEvent.KEYCODE_NUMPAD_ENTER -> 0x400
                KeyEvent.KEYCODE_BUTTON_B, KeyEvent.KEYCODE_E -> 0x800
                KeyEvent.KEYCODE_BUTTON_X, KeyEvent.KEYCODE_S -> 0x1000
                KeyEvent.KEYCODE_BUTTON_Y, KeyEvent.KEYCODE_P -> 0x2000
                KeyEvent.KEYCODE_BUTTON_R1, KeyEvent.KEYCODE_A -> 0x4000
                KeyEvent.KEYCODE_BUTTON_START -> 0x8000
                KeyEvent.KEYCODE_BUTTON_SELECT -> 0x10000
                else -> 0
            }
            "eleciq" -> when (code) {                             // the ring on the d-pad, its corners on L1 R1 L2 R2; letters and numbers on a keyboard or by touch
                in KeyEvent.KEYCODE_A..KeyEvent.KEYCODE_F -> 1 shl (code - KeyEvent.KEYCODE_A)
                in KeyEvent.KEYCODE_1..KeyEvent.KEYCODE_5 -> 0x40 shl (code - KeyEvent.KEYCODE_1)
                KeyEvent.KEYCODE_BUTTON_L1 -> 0x800
                KeyEvent.KEYCODE_DPAD_UP -> 0x1000
                KeyEvent.KEYCODE_BUTTON_R1 -> 0x2000
                KeyEvent.KEYCODE_DPAD_LEFT -> 0x4000
                KeyEvent.KEYCODE_DPAD_RIGHT -> 0x8000
                KeyEvent.KEYCODE_BUTTON_L2 -> 0x10000
                KeyEvent.KEYCODE_DPAD_DOWN -> 0x20000
                KeyEvent.KEYCODE_BUTTON_R2 -> 0x40000
                KeyEvent.KEYCODE_BUTTON_START, KeyEvent.KEYCODE_R -> 0x80000
                else -> 0
            }
            "elbaskb" -> when (code) {                            // the court lies on its side: right is up the court, up and down its two sides
                KeyEvent.KEYCODE_DPAD_RIGHT -> 0x1
                KeyEvent.KEYCODE_DPAD_UP -> 0x4
                KeyEvent.KEYCODE_DPAD_DOWN -> 0x8
                KeyEvent.KEYCODE_BUTTON_A, KeyEvent.KEYCODE_BUTTON_B, KeyEvent.KEYCODE_BUTTON_X, KeyEvent.KEYCODE_SPACE, KeyEvent.KEYCODE_Z -> 0x10
                else -> 0
            }
            "epacman2" -> when (code) {                           // the stick, Skill Control / start and the light test
                KeyEvent.KEYCODE_BUTTON_A, KeyEvent.KEYCODE_BUTTON_START, KeyEvent.KEYCODE_ENTER, KeyEvent.KEYCODE_SPACE -> 0x10
                KeyEvent.KEYCODE_BUTTON_SELECT, KeyEvent.KEYCODE_TAB -> 0x20
                else -> keyBit(code) and 0xF
            }
            "epo_bowl" -> when (code) {                           // the pad chooses and aims, A is O, B is X, X throws gently, Y hard
                KeyEvent.KEYCODE_BUTTON_A, KeyEvent.KEYCODE_BUTTON_START, KeyEvent.KEYCODE_ENTER -> 1
                KeyEvent.KEYCODE_BUTTON_B, KeyEvent.KEYCODE_DEL -> 2
                KeyEvent.KEYCODE_BUTTON_X, KeyEvent.KEYCODE_BUTTON_L1, KeyEvent.KEYCODE_BUTTON_L2, KeyEvent.KEYCODE_Z -> 0x10000
                KeyEvent.KEYCODE_BUTTON_Y, KeyEvent.KEYCODE_BUTTON_R1, KeyEvent.KEYCODE_BUTTON_R2, KeyEvent.KEYCODE_X -> 0x20000
                KeyEvent.KEYCODE_DPAD_UP -> 4
                KeyEvent.KEYCODE_DPAD_DOWN -> 8
                KeyEvent.KEYCODE_DPAD_RIGHT -> 0x10
                KeyEvent.KEYCODE_DPAD_LEFT -> 0x20
                else -> 0
            }
            "epo_crok" -> when (code) {                           // A swings, B guards, START; X punches and Y guards for player 2
                KeyEvent.KEYCODE_BUTTON_START, KeyEvent.KEYCODE_BUTTON_SELECT, KeyEvent.KEYCODE_ENTER -> 1
                KeyEvent.KEYCODE_BUTTON_A, KeyEvent.KEYCODE_SPACE, KeyEvent.KEYCODE_DPAD_DOWN -> 0x10000
                KeyEvent.KEYCODE_BUTTON_B, KeyEvent.KEYCODE_BUTTON_L1, KeyEvent.KEYCODE_Z -> 0x40000
                KeyEvent.KEYCODE_BUTTON_X, KeyEvent.KEYCODE_X -> 0x20000
                KeyEvent.KEYCODE_BUTTON_Y, KeyEvent.KEYCODE_BUTTON_R1, KeyEvent.KEYCODE_C -> 0x80000
                else -> 0
            }
            "epo_dmon" -> when (code) {                           // the trigger and the shout
                KeyEvent.KEYCODE_BUTTON_A, KeyEvent.KEYCODE_BUTTON_R1, KeyEvent.KEYCODE_BUTTON_R2, KeyEvent.KEYCODE_BUTTON_START, KeyEvent.KEYCODE_ENTER, KeyEvent.KEYCODE_SPACE -> 0x10001
                else -> 0
            }
            "epo_doka" -> when (code) {                           // left, right, orange 2 / roulette, blue confirm, green back, red 1, blue 3, green 4
                KeyEvent.KEYCODE_DPAD_LEFT, KeyEvent.KEYCODE_DPAD_UP -> 4
                KeyEvent.KEYCODE_DPAD_RIGHT, KeyEvent.KEYCODE_DPAD_DOWN -> 8
                KeyEvent.KEYCODE_BUTTON_A, KeyEvent.KEYCODE_ENTER, KeyEvent.KEYCODE_BUTTON_START -> 0x20
                KeyEvent.KEYCODE_BUTTON_B, KeyEvent.KEYCODE_DEL -> 0x10
                KeyEvent.KEYCODE_BUTTON_L1, KeyEvent.KEYCODE_1 -> 2
                KeyEvent.KEYCODE_BUTTON_Y, KeyEvent.KEYCODE_BUTTON_R1, KeyEvent.KEYCODE_SPACE, KeyEvent.KEYCODE_2 -> 1
                KeyEvent.KEYCODE_BUTTON_L2, KeyEvent.KEYCODE_BUTTON_X, KeyEvent.KEYCODE_3 -> 0x40
                KeyEvent.KEYCODE_BUTTON_R2, KeyEvent.KEYCODE_BUTTON_SELECT, KeyEvent.KEYCODE_4 -> 0x80
                else -> 0
            }
            "epo_dabj", "epo_pabj" -> when (code) {                           // the lever, red, yellow, and START for the book's MENU
                KeyEvent.KEYCODE_DPAD_LEFT -> 0x10000
                KeyEvent.KEYCODE_DPAD_RIGHT -> 0x8000
                KeyEvent.KEYCODE_DPAD_UP -> 0x20000
                KeyEvent.KEYCODE_DPAD_DOWN -> 0x40000
                KeyEvent.KEYCODE_BUTTON_A -> 0x2000
                KeyEvent.KEYCODE_BUTTON_B -> 0x4000
                KeyEvent.KEYCODE_BUTTON_X, KeyEvent.KEYCODE_BUTTON_Y -> 3 shl 24
                KeyEvent.KEYCODE_BUTTON_START, KeyEvent.KEYCODE_ESCAPE -> 5 shl 24
                KeyEvent.KEYCODE_ENTER -> 0x2000
                KeyEvent.KEYCODE_DEL -> 0x4000
                else -> bookKey(code)
            }
            "epo_dab2j" -> when (code) {                          // the cross is on the page; L1 / R1 the drums, L2 / R2 their rims
                KeyEvent.KEYCODE_DPAD_UP -> 4 shl 24
                KeyEvent.KEYCODE_DPAD_DOWN -> 7 shl 24
                KeyEvent.KEYCODE_DPAD_RIGHT -> 6 shl 24
                KeyEvent.KEYCODE_DPAD_LEFT -> 20 shl 24
                KeyEvent.KEYCODE_BUTTON_L1, KeyEvent.KEYCODE_BUTTON_X -> 0x10000
                KeyEvent.KEYCODE_BUTTON_R1, KeyEvent.KEYCODE_BUTTON_Y -> 0x20000
                KeyEvent.KEYCODE_BUTTON_L2 -> 0x40000
                KeyEvent.KEYCODE_BUTTON_R2 -> 0x80000
                KeyEvent.KEYCODE_BUTTON_A, KeyEvent.KEYCODE_ENTER -> 0x1000
                KeyEvent.KEYCODE_BUTTON_B, KeyEvent.KEYCODE_DEL -> 0x2000
                KeyEvent.KEYCODE_BUTTON_START, KeyEvent.KEYCODE_ESCAPE -> 5 shl 24
                KeyEvent.KEYCODE_BUTTON_SELECT -> 50 shl 24
                else -> bookKey(code)
            }
            "epo_dtcj" -> when (code) {                           // lean the propeller, pink goes on, blue goes back
                KeyEvent.KEYCODE_DPAD_UP -> 1 shl 24
                KeyEvent.KEYCODE_DPAD_DOWN -> 2 shl 24
                KeyEvent.KEYCODE_DPAD_LEFT -> 4 shl 24
                KeyEvent.KEYCODE_DPAD_RIGHT -> 8 shl 24
                KeyEvent.KEYCODE_BUTTON_A, KeyEvent.KEYCODE_BUTTON_START, KeyEvent.KEYCODE_ENTER, KeyEvent.KEYCODE_SPACE -> 0x40000
                KeyEvent.KEYCODE_BUTTON_B, KeyEvent.KEYCODE_DEL -> 0x8000
                KeyEvent.KEYCODE_BUTTON_L1 -> 0x80000
                KeyEvent.KEYCODE_BUTTON_R1 -> 0x100000
                else -> 0
            }
            "epo_epp", "epo_epps", "epo_epp2", "epo_epp3", "epo_ebox", "epo_esdx", "epo_esht", "epo_fish", "epo_efdx" -> {
                val act = when (id) {                             // X, Y, L1, R1, L2, R2, START
                    "epo_ebox" -> intArrayOf(16, 17, 16, 17, 18, 19, 0)                      // left and right punch, the guards
                    "epo_esdx", "epo_esht" -> intArrayOf(21, 23, 20, 22, 24, 23, 23)         // throws, swing, bunt
                    "epo_fish", "epo_efdx" -> intArrayOf(18, 19, 17, 16, 17, 16, 0)          // rod swings, slow and fast reel
                    else -> intArrayOf(20, 16, 18, 16, 21, 17, 0)                            // soft and hard swing, the racket's button; L2 / R2 player 2
                }
                fun b(i: Int) = if (act[i] == 0) 1 else 1 shl act[i]
                when (code) {                                     // the unit: A is O, B is X
                    KeyEvent.KEYCODE_BUTTON_A, KeyEvent.KEYCODE_ENTER -> 1
                    KeyEvent.KEYCODE_BUTTON_B, KeyEvent.KEYCODE_DEL -> 2
                    KeyEvent.KEYCODE_BUTTON_X, KeyEvent.KEYCODE_Z -> b(0)
                    KeyEvent.KEYCODE_BUTTON_Y, KeyEvent.KEYCODE_X, KeyEvent.KEYCODE_SPACE -> b(1)
                    KeyEvent.KEYCODE_BUTTON_L1, KeyEvent.KEYCODE_A -> b(2)
                    KeyEvent.KEYCODE_BUTTON_R1, KeyEvent.KEYCODE_S -> b(3)
                    KeyEvent.KEYCODE_BUTTON_L2 -> b(4)
                    KeyEvent.KEYCODE_BUTTON_R2 -> b(5)
                    KeyEvent.KEYCODE_BUTTON_START -> b(6)
                    KeyEvent.KEYCODE_DPAD_UP -> 0x10
                    KeyEvent.KEYCODE_DPAD_DOWN -> 0x20
                    KeyEvent.KEYCODE_DPAD_LEFT -> 0x40
                    KeyEvent.KEYCODE_DPAD_RIGHT -> 0x80
                    // the ball's four keys
                    KeyEvent.KEYCODE_1, KeyEvent.KEYCODE_BUTTON_SELECT -> if (act[0] == 21) 1 shl 16 else 0
                    KeyEvent.KEYCODE_2, KeyEvent.KEYCODE_BUTTON_THUMBL -> if (act[0] == 21) 1 shl 17 else 0
                    KeyEvent.KEYCODE_3, KeyEvent.KEYCODE_BUTTON_THUMBR -> if (act[0] == 21) 1 shl 18 else 0
                    KeyEvent.KEYCODE_4 -> if (act[0] == 21) 1 shl 19 else 0
                    else -> 0
                }
            }
            "epo_golf" -> when (code) {                           // A is O, B is X; X, Y and R1 a soft, middling and hard stroke
                KeyEvent.KEYCODE_BUTTON_A, KeyEvent.KEYCODE_ENTER -> 1
                KeyEvent.KEYCODE_BUTTON_B, KeyEvent.KEYCODE_DEL -> 2
                KeyEvent.KEYCODE_DPAD_UP -> 4
                KeyEvent.KEYCODE_DPAD_DOWN -> 8
                KeyEvent.KEYCODE_DPAD_RIGHT -> 0x10
                KeyEvent.KEYCODE_DPAD_LEFT -> 0x20
                KeyEvent.KEYCODE_BUTTON_X, KeyEvent.KEYCODE_BUTTON_L1, KeyEvent.KEYCODE_Z -> 1 shl 16
                KeyEvent.KEYCODE_BUTTON_Y, KeyEvent.KEYCODE_X -> 1 shl 17
                KeyEvent.KEYCODE_BUTTON_R1, KeyEvent.KEYCODE_C -> 1 shl 18
                else -> 0
            }
            "epo_rgfj" -> when (code) {                           // as the first golf game, with the arrows the other way about
                KeyEvent.KEYCODE_DPAD_LEFT -> 0x10
                KeyEvent.KEYCODE_DPAD_RIGHT -> 0x20
                else -> keyBit("epo_golf", code)
            }
            "epo_stad", "epo_strk", "epo_tenn" -> when (code) {   // A is O, B is X; X soft, Y hard, L1 the sensor's or racket's button; the baseball bat takes any of them
                KeyEvent.KEYCODE_BUTTON_A, KeyEvent.KEYCODE_ENTER -> 1
                KeyEvent.KEYCODE_BUTTON_B, KeyEvent.KEYCODE_DEL -> 2
                KeyEvent.KEYCODE_DPAD_UP -> 0x10
                KeyEvent.KEYCODE_DPAD_DOWN -> 0x20
                KeyEvent.KEYCODE_DPAD_LEFT -> 0x40
                KeyEvent.KEYCODE_DPAD_RIGHT -> 0x80
                KeyEvent.KEYCODE_BUTTON_X, KeyEvent.KEYCODE_Z -> if (id == "epo_stad") 1 shl 16 else 1 shl 20
                KeyEvent.KEYCODE_BUTTON_Y, KeyEvent.KEYCODE_BUTTON_R1, KeyEvent.KEYCODE_X, KeyEvent.KEYCODE_SPACE -> 1 shl 16
                KeyEvent.KEYCODE_BUTTON_L1, KeyEvent.KEYCODE_BUTTON_START, KeyEvent.KEYCODE_C -> if (id == "epo_stad") 1 shl 16 else 1 shl 18
                KeyEvent.KEYCODE_BUTTON_R2, KeyEvent.KEYCODE_M -> if (id == "epo_stad") 0 else 1 shl 17
                KeyEvent.KEYCODE_BUTTON_L2, KeyEvent.KEYCODE_N -> if (id == "epo_stad") 0 else 1 shl 19
                else -> 0
            }
            "ewalk2tv" -> when (code) {                           // A is OK, B goes back or ends, X or Y is a step for the pedometer
                KeyEvent.KEYCODE_DPAD_DOWN -> 0x10
                KeyEvent.KEYCODE_DPAD_UP -> 0x200
                KeyEvent.KEYCODE_DPAD_RIGHT -> 0x400
                KeyEvent.KEYCODE_DPAD_LEFT -> 0x1000
                KeyEvent.KEYCODE_BUTTON_A, KeyEvent.KEYCODE_BUTTON_START, KeyEvent.KEYCODE_ENTER -> 0x8000
                KeyEvent.KEYCODE_BUTTON_B, KeyEvent.KEYCODE_BUTTON_SELECT, KeyEvent.KEYCODE_DEL -> 0x10000
                KeyEvent.KEYCODE_BUTTON_X, KeyEvent.KEYCODE_BUTTON_Y, KeyEvent.KEYCODE_BUTTON_R1, KeyEvent.KEYCODE_SPACE -> 1 shl 17
                else -> 0
            }
            "poemgolf" -> when (code) {                           // A is O, B is X; Y, X and R1 swing softly, evenly and hard
                KeyEvent.KEYCODE_DPAD_UP, KeyEvent.KEYCODE_DPAD_RIGHT -> 0x400
                KeyEvent.KEYCODE_DPAD_DOWN, KeyEvent.KEYCODE_DPAD_LEFT -> 0x800
                KeyEvent.KEYCODE_BUTTON_A, KeyEvent.KEYCODE_BUTTON_START, KeyEvent.KEYCODE_ENTER -> 0x8000
                KeyEvent.KEYCODE_BUTTON_B, KeyEvent.KEYCODE_BUTTON_SELECT, KeyEvent.KEYCODE_DEL -> 0x10000
                KeyEvent.KEYCODE_BUTTON_Y, KeyEvent.KEYCODE_Z -> 1 shl 19
                KeyEvent.KEYCODE_BUTTON_X, KeyEvent.KEYCODE_X -> 1 shl 20
                KeyEvent.KEYCODE_BUTTON_R1, KeyEvent.KEYCODE_BUTTON_R2, KeyEvent.KEYCODE_C, KeyEvent.KEYCODE_SPACE -> 1 shl 21
                else -> 0
            }
            "marimba" -> when (code) {                            // the bars from left to right: left, up or X, A, B, right or R1
                KeyEvent.KEYCODE_DPAD_LEFT, KeyEvent.KEYCODE_BUTTON_L1, KeyEvent.KEYCODE_1 -> 0x02
                KeyEvent.KEYCODE_DPAD_UP, KeyEvent.KEYCODE_DPAD_DOWN, KeyEvent.KEYCODE_BUTTON_X, KeyEvent.KEYCODE_2 -> 0x04
                KeyEvent.KEYCODE_BUTTON_A, KeyEvent.KEYCODE_BUTTON_START, KeyEvent.KEYCODE_ENTER, KeyEvent.KEYCODE_3 -> 0x08
                KeyEvent.KEYCODE_BUTTON_B, KeyEvent.KEYCODE_BUTTON_Y, KeyEvent.KEYCODE_4 -> 0x10
                KeyEvent.KEYCODE_DPAD_RIGHT, KeyEvent.KEYCODE_BUTTON_R1, KeyEvent.KEYCODE_5 -> 0x200
                else -> 0
            }
            "flufflav" -> when (code) {
                KeyEvent.KEYCODE_DPAD_LEFT, KeyEvent.KEYCODE_DPAD_UP -> 1
                KeyEvent.KEYCODE_DPAD_RIGHT, KeyEvent.KEYCODE_DPAD_DOWN -> 2
                KeyEvent.KEYCODE_BUTTON_A, KeyEvent.KEYCODE_BUTTON_START, KeyEvent.KEYCODE_ENTER -> 4
                KeyEvent.KEYCODE_BUTTON_B, KeyEvent.KEYCODE_BUTTON_SELECT, KeyEvent.KEYCODE_DEL -> 8
                KeyEvent.KEYCODE_BUTTON_X, KeyEvent.KEYCODE_BUTTON_Y, KeyEvent.KEYCODE_SPACE -> 0x10
                else -> 0
            }
            "fingerd" -> when (code) {                            // the four corners: the D-pad or L1, L2, R1, R2; A is the middle
                KeyEvent.KEYCODE_DPAD_LEFT, KeyEvent.KEYCODE_BUTTON_L2, KeyEvent.KEYCODE_Z -> 0x40
                KeyEvent.KEYCODE_DPAD_UP, KeyEvent.KEYCODE_BUTTON_L1, KeyEvent.KEYCODE_Q -> 0x10
                KeyEvent.KEYCODE_DPAD_RIGHT, KeyEvent.KEYCODE_BUTTON_R1, KeyEvent.KEYCODE_E -> 0x80
                KeyEvent.KEYCODE_DPAD_DOWN, KeyEvent.KEYCODE_BUTTON_R2, KeyEvent.KEYCODE_C -> 0x20
                KeyEvent.KEYCODE_BUTTON_A, KeyEvent.KEYCODE_BUTTON_X, KeyEvent.KEYCODE_BUTTON_Y, KeyEvent.KEYCODE_ENTER, KeyEvent.KEYCODE_S -> 1
                KeyEvent.KEYCODE_BUTTON_START -> 1
                else -> 0
            }
            "flash" -> when (code) {                              // the ring: up, Y, right, B, down, A, left, X; START starts, SELECT is GAME, R1 PLAYERS
                KeyEvent.KEYCODE_DPAD_UP -> 1
                KeyEvent.KEYCODE_BUTTON_Y -> 2
                KeyEvent.KEYCODE_DPAD_RIGHT -> 4
                KeyEvent.KEYCODE_BUTTON_B, KeyEvent.KEYCODE_BUTTON_R1 -> 8
                KeyEvent.KEYCODE_DPAD_DOWN, KeyEvent.KEYCODE_BUTTON_START, KeyEvent.KEYCODE_ENTER -> 0x10
                KeyEvent.KEYCODE_BUTTON_A, KeyEvent.KEYCODE_BUTTON_SELECT -> 0x20
                KeyEvent.KEYCODE_DPAD_LEFT -> 0x40
                KeyEvent.KEYCODE_BUTTON_X -> 0x80
                else -> 0
            }
            "fingbowl" -> when (code) {                           // the keyboard's 1 to 8 and Q to I are the pads; START begins an event
                in KeyEvent.KEYCODE_1..KeyEvent.KEYCODE_8 -> 1 shl (code - KeyEvent.KEYCODE_1)
                KeyEvent.KEYCODE_Q -> 1 shl 8; KeyEvent.KEYCODE_W -> 1 shl 9; KeyEvent.KEYCODE_E -> 1 shl 10; KeyEvent.KEYCODE_R -> 1 shl 11
                KeyEvent.KEYCODE_T -> 1 shl 12; KeyEvent.KEYCODE_Y -> 1 shl 13; KeyEvent.KEYCODE_U -> 1 shl 14; KeyEvent.KEYCODE_I -> 1 shl 15
                KeyEvent.KEYCODE_BUTTON_START, KeyEvent.KEYCODE_ENTER -> 1 shl 1
                KeyEvent.KEYCODE_BUTTON_A -> 1; KeyEvent.KEYCODE_BUTTON_X -> 1 shl 2; KeyEvent.KEYCODE_BUTTON_SELECT -> 1 shl 13
                KeyEvent.KEYCODE_BUTTON_L1 -> 1 shl 14; KeyEvent.KEYCODE_BUTTON_R1 -> 1 shl 15; KeyEvent.KEYCODE_BUTTON_Y -> 1 shl 11
                else -> 0
            }
            "evio" -> when (code) {                               // up and down choose, A is OK, B goes back; the sticks and left / right draw the bow, the shoulders are vibrato
                KeyEvent.KEYCODE_DPAD_DOWN -> 1
                KeyEvent.KEYCODE_DPAD_UP -> 2
                KeyEvent.KEYCODE_BUTTON_A, KeyEvent.KEYCODE_BUTTON_START, KeyEvent.KEYCODE_ENTER -> 4
                KeyEvent.KEYCODE_BUTTON_B, KeyEvent.KEYCODE_BUTTON_SELECT, KeyEvent.KEYCODE_DEL -> 8
                KeyEvent.KEYCODE_DPAD_LEFT, KeyEvent.KEYCODE_Z -> 1 shl 16
                KeyEvent.KEYCODE_DPAD_RIGHT, KeyEvent.KEYCODE_X -> 1 shl 17
                KeyEvent.KEYCODE_BUTTON_X, KeyEvent.KEYCODE_N -> 1 shl 18
                KeyEvent.KEYCODE_BUTTON_Y, KeyEvent.KEYCODE_M -> 1 shl 19
                KeyEvent.KEYCODE_BUTTON_L1, KeyEvent.KEYCODE_BUTTON_R1, KeyEvent.KEYCODE_SPACE -> 1 shl 20
                else -> 0
            }
            "exsprt48" -> when (code) {                           // A, B, C, start
                KeyEvent.KEYCODE_BUTTON_A, KeyEvent.KEYCODE_X, KeyEvent.KEYCODE_SPACE -> 0x01
                KeyEvent.KEYCODE_BUTTON_B, KeyEvent.KEYCODE_Z -> 0x02
                KeyEvent.KEYCODE_BUTTON_X, KeyEvent.KEYCODE_BUTTON_Y, KeyEvent.KEYCODE_C -> 0x04
                KeyEvent.KEYCODE_BUTTON_START, KeyEvent.KEYCODE_ENTER -> 0x08
                else -> (keyBit(code) and 0xF) shl 4
            }
            "f2pbball" -> when (code) {                           // A swings, B pitches; the pad bends, speeds up or slows down the ball
                KeyEvent.KEYCODE_BUTTON_A, KeyEvent.KEYCODE_SPACE, KeyEvent.KEYCODE_Z -> 0x10
                KeyEvent.KEYCODE_BUTTON_B, KeyEvent.KEYCODE_X -> 0x20
                KeyEvent.KEYCODE_BUTTON_X, KeyEvent.KEYCODE_C -> 0x40
                KeyEvent.KEYCODE_BUTTON_Y, KeyEvent.KEYCODE_V -> 0x80
                KeyEvent.KEYCODE_BUTTON_L1, KeyEvent.KEYCODE_BUTTON_R1, KeyEvent.KEYCODE_B -> 0x100
                KeyEvent.KEYCODE_DPAD_LEFT -> 0x200
                KeyEvent.KEYCODE_DPAD_DOWN -> 0x400
                KeyEvent.KEYCODE_DPAD_RIGHT -> 0x800
                KeyEvent.KEYCODE_DPAD_UP -> 0x1000
                else -> 0
            }
            "f3in1" -> when (code) {                              // A kicks or shoots, B passes, X is D
                KeyEvent.KEYCODE_BUTTON_A, KeyEvent.KEYCODE_K, KeyEvent.KEYCODE_Z, KeyEvent.KEYCODE_SPACE -> 0x20
                KeyEvent.KEYCODE_BUTTON_B, KeyEvent.KEYCODE_P, KeyEvent.KEYCODE_X -> 0x40
                KeyEvent.KEYCODE_BUTTON_X, KeyEvent.KEYCODE_BUTTON_START, KeyEvent.KEYCODE_C -> 0x10
                else -> keyBit(code) and 0xF
            }
            "esoccer" -> when (code) {                            // the pad runs, A kicks; R1 is player 2's kick
                KeyEvent.KEYCODE_BUTTON_A, KeyEvent.KEYCODE_BUTTON_B, KeyEvent.KEYCODE_BUTTON_X, KeyEvent.KEYCODE_SPACE, KeyEvent.KEYCODE_Z -> 0x10
                KeyEvent.KEYCODE_BUTTON_R1, KeyEvent.KEYCODE_M -> 0x20
                else -> keyBit(code) and 0xF
            }
            "esbattle" -> when (code) {                           // A and B fire, X launches; L1, R1 and Y for player 2
                KeyEvent.KEYCODE_BUTTON_A, KeyEvent.KEYCODE_Z, KeyEvent.KEYCODE_1 -> 0x10
                KeyEvent.KEYCODE_BUTTON_B, KeyEvent.KEYCODE_X, KeyEvent.KEYCODE_2 -> 0x20
                KeyEvent.KEYCODE_BUTTON_X, KeyEvent.KEYCODE_SPACE, KeyEvent.KEYCODE_3 -> 0x40
                KeyEvent.KEYCODE_BUTTON_L1, KeyEvent.KEYCODE_I -> 0x80
                KeyEvent.KEYCODE_BUTTON_R1, KeyEvent.KEYCODE_O -> 0x100
                KeyEvent.KEYCODE_BUTTON_Y, KeyEvent.KEYCODE_P -> 0x200
                else -> 0
            }
            "eturtles" -> when (code) {
                KeyEvent.KEYCODE_BUTTON_A, KeyEvent.KEYCODE_BUTTON_B, KeyEvent.KEYCODE_BUTTON_X, KeyEvent.KEYCODE_BUTTON_START, KeyEvent.KEYCODE_SPACE, KeyEvent.KEYCODE_ENTER, KeyEvent.KEYCODE_Z -> 0x10
                else -> keyBit(code) and 0xF
            }
            "estargte" -> when (code) {                           // A fires, B turns round, X or right thrusts, Y the smart bomb, L1 inviso
                KeyEvent.KEYCODE_DPAD_UP -> 1
                KeyEvent.KEYCODE_DPAD_DOWN -> 2
                KeyEvent.KEYCODE_DPAD_LEFT, KeyEvent.KEYCODE_BUTTON_B, KeyEvent.KEYCODE_X -> 0x10
                KeyEvent.KEYCODE_BUTTON_Y, KeyEvent.KEYCODE_C -> 0x20
                KeyEvent.KEYCODE_DPAD_RIGHT, KeyEvent.KEYCODE_BUTTON_X, KeyEvent.KEYCODE_BUTTON_R1, KeyEvent.KEYCODE_SHIFT_LEFT -> 0x40
                KeyEvent.KEYCODE_BUTTON_A, KeyEvent.KEYCODE_SPACE, KeyEvent.KEYCODE_Z -> 0x80
                KeyEvent.KEYCODE_BUTTON_L1, KeyEvent.KEYCODE_V -> 0x100
                else -> 0
            }
            "epo_tetr" -> when (code) {
                KeyEvent.KEYCODE_BUTTON_A, KeyEvent.KEYCODE_X -> 0x20
                KeyEvent.KEYCODE_BUTTON_B, KeyEvent.KEYCODE_Z, KeyEvent.KEYCODE_DEL -> 0x40
                KeyEvent.KEYCODE_BUTTON_L1, KeyEvent.KEYCODE_Q -> 0x80
                KeyEvent.KEYCODE_BUTTON_R1, KeyEvent.KEYCODE_W -> 0x100
                KeyEvent.KEYCODE_BUTTON_START, KeyEvent.KEYCODE_ENTER -> 0x10
                KeyEvent.KEYCODE_BUTTON_SELECT -> 0x200
                else -> keyBit(code) and 0xF
            }
            "epo_tfit" -> when (code) {                           // A is the racket's round key, B the square one, X / Y / R1 soft, medium and hard; START and SELECT the unit's OK and BACK
                KeyEvent.KEYCODE_BUTTON_START, KeyEvent.KEYCODE_ENTER -> 1
                KeyEvent.KEYCODE_BUTTON_SELECT, KeyEvent.KEYCODE_DEL -> 2
                KeyEvent.KEYCODE_DPAD_UP -> 0x10
                KeyEvent.KEYCODE_DPAD_DOWN -> 0x20
                KeyEvent.KEYCODE_DPAD_LEFT -> 0x40
                KeyEvent.KEYCODE_DPAD_RIGHT -> 0x80
                KeyEvent.KEYCODE_BUTTON_A, KeyEvent.KEYCODE_C -> 1 shl 16
                KeyEvent.KEYCODE_BUTTON_B, KeyEvent.KEYCODE_V -> 1 shl 17
                KeyEvent.KEYCODE_BUTTON_X, KeyEvent.KEYCODE_Z -> 1 shl 18
                KeyEvent.KEYCODE_BUTTON_Y, KeyEvent.KEYCODE_X -> 1 shl 19
                KeyEvent.KEYCODE_BUTTON_R1, KeyEvent.KEYCODE_SPACE -> 1 shl 20
                KeyEvent.KEYCODE_BUTTON_L1, KeyEvent.KEYCODE_N -> 1 shl 21
                KeyEvent.KEYCODE_BUTTON_L2, KeyEvent.KEYCODE_M -> 1 shl 25
                else -> 0
            }
            "epo_tfp2", "epo_tp2s", "epo_tp2p" -> when (code) {   // left and right are the feet, A decides; X, B and Y for player 2
                KeyEvent.KEYCODE_DPAD_LEFT, KeyEvent.KEYCODE_BUTTON_L1, KeyEvent.KEYCODE_Z -> 1
                KeyEvent.KEYCODE_DPAD_RIGHT, KeyEvent.KEYCODE_BUTTON_R1, KeyEvent.KEYCODE_X -> 2
                KeyEvent.KEYCODE_BUTTON_A, KeyEvent.KEYCODE_BUTTON_START, KeyEvent.KEYCODE_ENTER, KeyEvent.KEYCODE_SPACE -> 4
                KeyEvent.KEYCODE_BUTTON_X, KeyEvent.KEYCODE_N -> 8
                KeyEvent.KEYCODE_BUTTON_B, KeyEvent.KEYCODE_M -> 0x10
                KeyEvent.KEYCODE_BUTTON_Y, KeyEvent.KEYCODE_DEL -> 0x20
                else -> 0
            }
            "epo_quiz" -> when (code) {                           // the answers by their colours: B red, X blue, Y yellow, A green; 1-4 on a keyboard, the letter rows for the others
                KeyEvent.KEYCODE_BUTTON_B, KeyEvent.KEYCODE_1, KeyEvent.KEYCODE_DEL -> 1
                KeyEvent.KEYCODE_BUTTON_X, KeyEvent.KEYCODE_2, KeyEvent.KEYCODE_ENTER, KeyEvent.KEYCODE_BUTTON_START -> 8
                KeyEvent.KEYCODE_BUTTON_Y, KeyEvent.KEYCODE_3, KeyEvent.KEYCODE_DPAD_LEFT -> 2
                KeyEvent.KEYCODE_BUTTON_A, KeyEvent.KEYCODE_4, KeyEvent.KEYCODE_DPAD_RIGHT -> 4
                KeyEvent.KEYCODE_Q -> 1 shl 4
                KeyEvent.KEYCODE_W -> 1 shl 7
                KeyEvent.KEYCODE_E -> 1 shl 5
                KeyEvent.KEYCODE_R -> 1 shl 6
                KeyEvent.KEYCODE_A -> 1 shl 9
                KeyEvent.KEYCODE_S -> 1 shl 14
                KeyEvent.KEYCODE_D -> 1 shl 10
                KeyEvent.KEYCODE_F -> 1 shl 13
                KeyEvent.KEYCODE_Z -> 1 shl 16
                KeyEvent.KEYCODE_X -> 1 shl 17
                KeyEvent.KEYCODE_C -> 1 shl 18
                KeyEvent.KEYCODE_V -> 1 shl 19
                else -> 0
            }
            "epo_sdb" -> when (code) {                            // the D-pad rolls the ball, A jumps; W A S D and Q for player 2
                KeyEvent.KEYCODE_BUTTON_A, KeyEvent.KEYCODE_BUTTON_START, KeyEvent.KEYCODE_ENTER, KeyEvent.KEYCODE_SPACE -> 1 shl 8
                KeyEvent.KEYCODE_BUTTON_B, KeyEvent.KEYCODE_Q -> 1 shl 4
                KeyEvent.KEYCODE_DPAD_UP -> 1 shl 16
                KeyEvent.KEYCODE_DPAD_DOWN -> 1 shl 17
                KeyEvent.KEYCODE_DPAD_LEFT -> 1 shl 18
                KeyEvent.KEYCODE_DPAD_RIGHT -> 1 shl 19
                KeyEvent.KEYCODE_W -> 1 shl 20
                KeyEvent.KEYCODE_S -> 1 shl 21
                KeyEvent.KEYCODE_A -> 1 shl 22
                KeyEvent.KEYCODE_D -> 1 shl 23
                else -> 0
            }
            "epo_sskj", "epo_ssk2" -> when (code) {               // B and A (or L1 and R1) are the feet, left and right tip the bar, Y shakes it
                KeyEvent.KEYCODE_BUTTON_B, KeyEvent.KEYCODE_BUTTON_L1, KeyEvent.KEYCODE_DEL, KeyEvent.KEYCODE_Z -> 0x4000
                KeyEvent.KEYCODE_BUTTON_A, KeyEvent.KEYCODE_BUTTON_R1, KeyEvent.KEYCODE_ENTER, KeyEvent.KEYCODE_X -> 0x8000
                KeyEvent.KEYCODE_DPAD_LEFT, KeyEvent.KEYCODE_DPAD_UP, KeyEvent.KEYCODE_BUTTON_L2 -> 8 shl 24
                KeyEvent.KEYCODE_DPAD_RIGHT, KeyEvent.KEYCODE_DPAD_DOWN, KeyEvent.KEYCODE_BUTTON_R2 -> 4 shl 24
                KeyEvent.KEYCODE_BUTTON_X, KeyEvent.KEYCODE_BUTTON_Y, KeyEvent.KEYCODE_SPACE -> 16 shl 24
                else -> 0
            }
            "epo_ntpj" -> when (code) {                           // the D-pad moves the mouse and A clicks; a keyboard types
                KeyEvent.KEYCODE_DPAD_UP -> 76 shl 24
                KeyEvent.KEYCODE_DPAD_DOWN -> 77 shl 24
                KeyEvent.KEYCODE_DPAD_LEFT -> 78 shl 24
                KeyEvent.KEYCODE_DPAD_RIGHT -> 79 shl 24
                KeyEvent.KEYCODE_BUTTON_A -> 75 shl 24
                KeyEvent.KEYCODE_BUTTON_B, KeyEvent.KEYCODE_ESCAPE -> 12 shl 24
                KeyEvent.KEYCODE_BUTTON_START, KeyEvent.KEYCODE_ENTER -> 11 shl 24
                KeyEvent.KEYCODE_DEL -> 9 shl 24
                KeyEvent.KEYCODE_SPACE -> 1 shl 24
                KeyEvent.KEYCODE_COMMA -> 29 shl 24
                KeyEvent.KEYCODE_MINUS -> 30 shl 24
                KeyEvent.KEYCODE_PERIOD -> 31 shl 24
                KeyEvent.KEYCODE_SLASH -> 32 shl 24
                KeyEvent.KEYCODE_SEMICOLON -> 28 shl 24
                KeyEvent.KEYCODE_SHIFT_LEFT, KeyEvent.KEYCODE_SHIFT_RIGHT -> 1 shl 31
                in KeyEvent.KEYCODE_A..KeyEvent.KEYCODE_Z -> 34 + (code - KeyEvent.KEYCODE_A) shl 24
                in KeyEvent.KEYCODE_0..KeyEvent.KEYCODE_9 -> 17 + (code - KeyEvent.KEYCODE_0) shl 24
                else -> 0
            }
            "epo_guru" -> when (code) {                           // A jumps, R1 pedals, R2 pedals fast, L1 pedals back
                KeyEvent.KEYCODE_BUTTON_A, KeyEvent.KEYCODE_BUTTON_START, KeyEvent.KEYCODE_ENTER, KeyEvent.KEYCODE_SPACE -> 8
                KeyEvent.KEYCODE_DPAD_RIGHT -> 0x10
                KeyEvent.KEYCODE_DPAD_LEFT -> 0x20
                KeyEvent.KEYCODE_BUTTON_L1, KeyEvent.KEYCODE_BUTTON_Y, KeyEvent.KEYCODE_Z -> 1 shl 16
                KeyEvent.KEYCODE_BUTTON_R1, KeyEvent.KEYCODE_BUTTON_X, KeyEvent.KEYCODE_X -> 1 shl 17
                KeyEvent.KEYCODE_BUTTON_R2, KeyEvent.KEYCODE_BUTTON_B, KeyEvent.KEYCODE_C -> 1 shl 18
                else -> 0
            }
            "epo_hamd" -> when (code) {                           // X and Y (or L1 and R1) shake, START presses both shakers' keys
                KeyEvent.KEYCODE_BUTTON_A, KeyEvent.KEYCODE_ENTER -> 1
                KeyEvent.KEYCODE_BUTTON_B, KeyEvent.KEYCODE_DEL -> 2
                KeyEvent.KEYCODE_DPAD_UP -> 0x10
                KeyEvent.KEYCODE_DPAD_DOWN -> 0x20
                KeyEvent.KEYCODE_DPAD_LEFT -> 0x40
                KeyEvent.KEYCODE_DPAD_RIGHT -> 0x80
                KeyEvent.KEYCODE_BUTTON_X, KeyEvent.KEYCODE_BUTTON_L1, KeyEvent.KEYCODE_Z -> 1 shl 16
                KeyEvent.KEYCODE_BUTTON_Y, KeyEvent.KEYCODE_BUTTON_R1, KeyEvent.KEYCODE_X -> 1 shl 17
                KeyEvent.KEYCODE_BUTTON_L2, KeyEvent.KEYCODE_A -> 1 shl 18
                KeyEvent.KEYCODE_BUTTON_R2, KeyEvent.KEYCODE_S -> 1 shl 19
                KeyEvent.KEYCODE_BUTTON_START, KeyEvent.KEYCODE_SPACE -> 3 shl 18
                else -> 0
            }
            "epo_mj" -> when (code) {
                KeyEvent.KEYCODE_BUTTON_B, KeyEvent.KEYCODE_DEL -> 1
                KeyEvent.KEYCODE_BUTTON_A, KeyEvent.KEYCODE_ENTER, KeyEvent.KEYCODE_SPACE -> 2
                KeyEvent.KEYCODE_BUTTON_START, KeyEvent.KEYCODE_R -> 4
                KeyEvent.KEYCODE_BUTTON_SELECT, KeyEvent.KEYCODE_W -> 8
                KeyEvent.KEYCODE_BUTTON_L1, KeyEvent.KEYCODE_K -> 0x10
                KeyEvent.KEYCODE_BUTTON_X, KeyEvent.KEYCODE_C -> 0x20
                KeyEvent.KEYCODE_BUTTON_Y, KeyEvent.KEYCODE_P -> 0x40
                KeyEvent.KEYCODE_DPAD_RIGHT, KeyEvent.KEYCODE_DPAD_DOWN -> 1 shl 16
                KeyEvent.KEYCODE_DPAD_LEFT, KeyEvent.KEYCODE_DPAD_UP -> 1 shl 17
                else -> 0
            }
            "epo_mms", "epo_mmsp" -> when (code) {
                KeyEvent.KEYCODE_DPAD_LEFT, KeyEvent.KEYCODE_BUTTON_X, KeyEvent.KEYCODE_BUTTON_B, KeyEvent.KEYCODE_Z -> 1
                KeyEvent.KEYCODE_DPAD_RIGHT, KeyEvent.KEYCODE_BUTTON_A, KeyEvent.KEYCODE_ENTER, KeyEvent.KEYCODE_X -> 2
                KeyEvent.KEYCODE_BUTTON_L1, KeyEvent.KEYCODE_C -> 4
                KeyEvent.KEYCODE_BUTTON_R1, KeyEvent.KEYCODE_V -> 8
                else -> 0
            }
            "epo_kabj" -> when (code) {                           // the lever and its keys; START scans a card, letters press their squares
                KeyEvent.KEYCODE_DPAD_LEFT -> 0x10000
                KeyEvent.KEYCODE_DPAD_RIGHT -> 0x8000
                KeyEvent.KEYCODE_BUTTON_A, KeyEvent.KEYCODE_ENTER -> 0x2000
                KeyEvent.KEYCODE_BUTTON_B, KeyEvent.KEYCODE_DEL -> 0x4000
                KeyEvent.KEYCODE_BUTTON_START -> CARD_SLOT
                KeyEvent.KEYCODE_BUTTON_SELECT, KeyEvent.KEYCODE_ESCAPE -> 58 shl 24
                KeyEvent.KEYCODE_BUTTON_X -> 59 shl 24
                KeyEvent.KEYCODE_BUTTON_Y -> 60 shl 24
                in KeyEvent.KEYCODE_A..KeyEvent.KEYCODE_Z -> intArrayOf(50, 45, 40, 35, 30, 25, 20, 15, 10, 5, 0, 51, 46, 41, 36, 31, 26, 21, 16, 11, 6, 1, 52, 47, 42, 37)[code - KeyEvent.KEYCODE_A] + 1 shl 24
                in KeyEvent.KEYCODE_0..KeyEvent.KEYCODE_9 -> 53 - 5 * (code - KeyEvent.KEYCODE_0) + 1 shl 24
                else -> 0
            }
            "epo_mail" -> when (code) {                           // the disc and the two round keys on a pad, everything else on a keyboard
                KeyEvent.KEYCODE_DPAD_UP -> 5 shl 24
                KeyEvent.KEYCODE_DPAD_LEFT -> 6 shl 24
                KeyEvent.KEYCODE_DPAD_DOWN -> 7 shl 24
                KeyEvent.KEYCODE_DPAD_RIGHT -> 8 shl 24
                KeyEvent.KEYCODE_BUTTON_A -> 25 shl 24
                KeyEvent.KEYCODE_BUTTON_B -> 26 shl 24
                KeyEvent.KEYCODE_DEL -> 27 shl 24
                KeyEvent.KEYCODE_ENTER, KeyEvent.KEYCODE_BUTTON_START -> 31 shl 24
                KeyEvent.KEYCODE_SPACE -> 62 shl 24
                KeyEvent.KEYCODE_ESCAPE, KeyEvent.KEYCODE_BUTTON_SELECT -> 57 shl 24
                KeyEvent.KEYCODE_COMMA -> 44 shl 24
                KeyEvent.KEYCODE_PERIOD -> 45 shl 24
                KeyEvent.KEYCODE_MINUS -> 15 shl 24
                KeyEvent.KEYCODE_SHIFT_LEFT, KeyEvent.KEYCODE_SHIFT_RIGHT -> 0x10000
                in KeyEvent.KEYCODE_A..KeyEvent.KEYCODE_Z -> intArrayOf(33, 54, 52, 35, 19, 36, 37, 38, 24, 39, 40, 41, 56, 55, 28, 29, 17, 20, 34, 21, 23, 53, 18, 51, 22, 50)[code - KeyEvent.KEYCODE_A] shl 24
                in KeyEvent.KEYCODE_0..KeyEvent.KEYCODE_9 -> intArrayOf(14, 1, 2, 3, 4, 9, 10, 11, 12, 13)[code - KeyEvent.KEYCODE_0] shl 24
                else -> 0
            }
            "epo_es2j" -> when (code) {                           // A passes and decides, B shoots, X rolls the ball, Y kicks it long; START scans a card
                KeyEvent.KEYCODE_DPAD_LEFT -> 1
                KeyEvent.KEYCODE_DPAD_RIGHT -> 2
                KeyEvent.KEYCODE_DPAD_UP -> 4
                KeyEvent.KEYCODE_DPAD_DOWN -> 8
                KeyEvent.KEYCODE_BUTTON_A, KeyEvent.KEYCODE_ENTER, KeyEvent.KEYCODE_X -> 0x20
                KeyEvent.KEYCODE_BUTTON_B, KeyEvent.KEYCODE_BUTTON_R1, KeyEvent.KEYCODE_Z -> 0x10
                KeyEvent.KEYCODE_BUTTON_X, KeyEvent.KEYCODE_A -> 0x40
                KeyEvent.KEYCODE_BUTTON_Y, KeyEvent.KEYCODE_S -> 0x80
                KeyEvent.KEYCODE_BUTTON_START, KeyEvent.KEYCODE_BUTTON_SELECT, KeyEvent.KEYCODE_C -> CARD_SLOT
                else -> 0
            }
            "ekara", "ekarag", "ekaraphs" -> when (code) {                              // up and down choose, A starts, B cancels; the shoulder keys are volume and tempo
                KeyEvent.KEYCODE_DPAD_UP -> 0x08
                KeyEvent.KEYCODE_DPAD_DOWN -> 0x04
                KeyEvent.KEYCODE_BUTTON_A, KeyEvent.KEYCODE_BUTTON_START, KeyEvent.KEYCODE_ENTER, KeyEvent.KEYCODE_SPACE -> 0x100
                KeyEvent.KEYCODE_BUTTON_B, KeyEvent.KEYCODE_DEL -> 0x200
                KeyEvent.KEYCODE_BUTTON_X, KeyEvent.KEYCODE_E -> 0x01
                KeyEvent.KEYCODE_BUTTON_Y, KeyEvent.KEYCODE_F -> 0x02
                KeyEvent.KEYCODE_BUTTON_L1 -> 0x10
                KeyEvent.KEYCODE_BUTTON_R1 -> 0x20
                KeyEvent.KEYCODE_BUTTON_L2 -> 0x40
                KeyEvent.KEYCODE_BUTTON_R2 -> 0x80
                else -> 0
            }
            "ebaskb2" -> when (code) {                            // A shoots, B passes
                KeyEvent.KEYCODE_BUTTON_A, KeyEvent.KEYCODE_SPACE, KeyEvent.KEYCODE_X -> 0x20
                KeyEvent.KEYCODE_BUTTON_B, KeyEvent.KEYCODE_BUTTON_X, KeyEvent.KEYCODE_Z -> 0x10
                else -> keyBit(code) and 0xF
            }
            "dxfootb" -> when (code) {                            // A passes, B kicks; X and Y are green's: its kick is needed in a game for one too
                KeyEvent.KEYCODE_BUTTON_START, KeyEvent.KEYCODE_ENTER -> 0x40
                KeyEvent.KEYCODE_BUTTON_SELECT, KeyEvent.KEYCODE_TAB -> 0x80
                KeyEvent.KEYCODE_BUTTON_X, KeyEvent.KEYCODE_C -> 0x100
                KeyEvent.KEYCODE_BUTTON_Y, KeyEvent.KEYCODE_V -> 0x200
                else -> keyBit(code) and 0x3F
            }
            "efball" -> when (code) {                             // up, down, right = FORWARD, A passes, B kicks
                KeyEvent.KEYCODE_BUTTON_START, KeyEvent.KEYCODE_ENTER -> 0x40
                KeyEvent.KEYCODE_BUTTON_SELECT, KeyEvent.KEYCODE_TAB -> 0x80
                KeyEvent.KEYCODE_BUTTON_X, KeyEvent.KEYCODE_BUTTON_Y, KeyEvent.KEYCODE_C -> 0x100
                else -> keyBit(code) and 0x3B
            }
            "edracula" -> when (code) {
                KeyEvent.KEYCODE_BUTTON_SELECT, KeyEvent.KEYCODE_TAB -> 0x20
                KeyEvent.KEYCODE_BUTTON_START, KeyEvent.KEYCODE_ENTER -> 0x40
                KeyEvent.KEYCODE_BUTTON_B -> 0x10
                else -> keyBit(code) and 0x1F
            }
            "easports" -> when (code) {
                KeyEvent.KEYCODE_DPAD_UP, KeyEvent.KEYCODE_W -> 0x8000
                KeyEvent.KEYCODE_DPAD_DOWN, KeyEvent.KEYCODE_S -> 0x4000
                KeyEvent.KEYCODE_DPAD_LEFT, KeyEvent.KEYCODE_A -> 0x2000
                KeyEvent.KEYCODE_DPAD_RIGHT, KeyEvent.KEYCODE_D -> 0x1000
                KeyEvent.KEYCODE_BUTTON_X, KeyEvent.KEYCODE_Z -> 0x400
                KeyEvent.KEYCODE_BUTTON_A, KeyEvent.KEYCODE_X, KeyEvent.KEYCODE_SPACE -> 0x200
                KeyEvent.KEYCODE_BUTTON_B, KeyEvent.KEYCODE_BUTTON_R1, KeyEvent.KEYCODE_C -> 0x800
                KeyEvent.KEYCODE_BUTTON_START, KeyEvent.KEYCODE_ENTER -> 0x100
                else -> 0
            }
            "dgun2953" -> when (code) {   // up, down, left, right, A, B, start, sound
                KeyEvent.KEYCODE_DPAD_UP, KeyEvent.KEYCODE_W -> 0x01
                KeyEvent.KEYCODE_DPAD_DOWN, KeyEvent.KEYCODE_S -> 0x02
                KeyEvent.KEYCODE_DPAD_LEFT, KeyEvent.KEYCODE_A -> 0x04
                KeyEvent.KEYCODE_DPAD_RIGHT, KeyEvent.KEYCODE_D -> 0x08
                KeyEvent.KEYCODE_BUTTON_A, KeyEvent.KEYCODE_X, KeyEvent.KEYCODE_SPACE -> 0x10
                KeyEvent.KEYCODE_BUTTON_B, KeyEvent.KEYCODE_BUTTON_X, KeyEvent.KEYCODE_Z -> 0x20
                KeyEvent.KEYCODE_BUTTON_START, KeyEvent.KEYCODE_ENTER -> 0x40
                KeyEvent.KEYCODE_BUTTON_SELECT, KeyEvent.KEYCODE_TAB -> 0x80
                else -> 0
            }
            "cybar120", "d12power", "d9_500", "denv150", "dvnimbus", "dgun2500", "dgun2561", "dgun2573", "dgun2869", "dgun2959", "dgun806", "dgun851", "dgun853", "dturbogt", "fccomp88", "fapocket", "f5_620" -> when (code) {   // NES order: A, B, select, start, then the pad
                KeyEvent.KEYCODE_BUTTON_A, KeyEvent.KEYCODE_X, KeyEvent.KEYCODE_SPACE -> 0x01
                KeyEvent.KEYCODE_BUTTON_B, KeyEvent.KEYCODE_BUTTON_X, KeyEvent.KEYCODE_Z -> 0x02
                KeyEvent.KEYCODE_BUTTON_SELECT, KeyEvent.KEYCODE_TAB -> 0x04
                KeyEvent.KEYCODE_BUTTON_START, KeyEvent.KEYCODE_ENTER -> 0x08
                else -> (keyBit(code) and 0xF) shl 4
            }
            "cybrtvfe", "cybrtvbb" -> when (code) {              // A, B, start / pause, rapid A, rapid B
                KeyEvent.KEYCODE_BUTTON_START, KeyEvent.KEYCODE_ENTER -> 0x40
                KeyEvent.KEYCODE_BUTTON_Y, KeyEvent.KEYCODE_C -> 0x80
                KeyEvent.KEYCODE_BUTTON_X, KeyEvent.KEYCODE_V -> 0x100
                else -> keyBit(code) and 0x3F
            }
            "dbdancem", "ddrdismx", "ddrstraw" -> when (code) {   // NES order; the buttons on the right are the arrows too
                KeyEvent.KEYCODE_BUTTON_SELECT, KeyEvent.KEYCODE_TAB -> 0x04
                KeyEvent.KEYCODE_BUTTON_START, KeyEvent.KEYCODE_ENTER -> 0x08
                else -> danceBit(code, 0x10, 0x20, 0x40, 0x80)
            }
            "ddmsup", "ddmmeg12" -> when (code) {                 // shoulders: the corner arrows
                KeyEvent.KEYCODE_BUTTON_SELECT, KeyEvent.KEYCODE_ESCAPE, KeyEvent.KEYCODE_TAB -> 0x10
                KeyEvent.KEYCODE_BUTTON_START, KeyEvent.KEYCODE_ENTER -> 0x20
                KeyEvent.KEYCODE_BUTTON_L1, KeyEvent.KEYCODE_Q -> 0x40
                KeyEvent.KEYCODE_BUTTON_R1, KeyEvent.KEYCODE_E -> 0x80
                KeyEvent.KEYCODE_BUTTON_L2, KeyEvent.KEYCODE_Z -> 0x100
                KeyEvent.KEYCODE_BUTTON_R2, KeyEvent.KEYCODE_C -> 0x200
                else -> danceBit(code, 0x01, 0x08, 0x02, 0x04)
            }
            "dancmix3" -> when (code) {
                KeyEvent.KEYCODE_BUTTON_START, KeyEvent.KEYCODE_ENTER -> 0x100
                KeyEvent.KEYCODE_BUTTON_SELECT, KeyEvent.KEYCODE_ESCAPE, KeyEvent.KEYCODE_TAB -> 0x200
                KeyEvent.KEYCODE_BUTTON_L1, KeyEvent.KEYCODE_Q -> 0x20
                KeyEvent.KEYCODE_BUTTON_R1, KeyEvent.KEYCODE_E -> 0x40
                KeyEvent.KEYCODE_BUTTON_L2, KeyEvent.KEYCODE_Z -> 0x08
                KeyEvent.KEYCODE_BUTTON_R2, KeyEvent.KEYCODE_C -> 0x01
                KeyEvent.KEYCODE_BUTTON_THUMBL, KeyEvent.KEYCODE_BUTTON_THUMBR, KeyEvent.KEYCODE_SPACE -> 0x400
                else -> danceBit(code, 0x02, 0x04, 0x10, 0x80)
            }
            "ddr33v" -> when (code) {
                KeyEvent.KEYCODE_BUTTON_SELECT, KeyEvent.KEYCODE_ESCAPE, KeyEvent.KEYCODE_TAB -> 0x10
                KeyEvent.KEYCODE_BUTTON_START, KeyEvent.KEYCODE_ENTER -> 0x20
                else -> danceBit(code, 0x01, 0x08, 0x02, 0x04)
            }
            "decathln" -> if (code == KeyEvent.KEYCODE_BUTTON_START || code == KeyEvent.KEYCODE_ENTER) 0x200 else danceBit(code, 0x01, 0x08, 0x02, 0x04)
            "ddrfammt" -> if (code == KeyEvent.KEYCODE_BUTTON_START || code == KeyEvent.KEYCODE_ENTER) 0x08 else danceBit(code, 0x01, 0x02, 0x04, 0x08)
            "dataman" -> when (code) {
                in KeyEvent.KEYCODE_0..KeyEvent.KEYCODE_9 -> 1 shl DATAMAN_KEYS[code - KeyEvent.KEYCODE_0]
                KeyEvent.KEYCODE_PLUS, KeyEvent.KEYCODE_NUMPAD_ADD, KeyEvent.KEYCODE_DPAD_UP -> 1 shl 4
                KeyEvent.KEYCODE_MINUS, KeyEvent.KEYCODE_NUMPAD_SUBTRACT, KeyEvent.KEYCODE_DPAD_DOWN -> 1 shl 8
                KeyEvent.KEYCODE_STAR, KeyEvent.KEYCODE_NUMPAD_MULTIPLY, KeyEvent.KEYCODE_X, KeyEvent.KEYCODE_DPAD_RIGHT -> 1 shl 12
                KeyEvent.KEYCODE_SLASH, KeyEvent.KEYCODE_NUMPAD_DIVIDE, KeyEvent.KEYCODE_DPAD_LEFT -> 1 shl 16
                KeyEvent.KEYCODE_EQUALS, KeyEvent.KEYCODE_ENTER, KeyEvent.KEYCODE_BUTTON_A -> 1
                KeyEvent.KEYCODE_M, KeyEvent.KEYCODE_BUTTON_B -> 1 shl 1
                KeyEvent.KEYCODE_G, KeyEvent.KEYCODE_SPACE, KeyEvent.KEYCODE_BUTTON_X -> 1 shl 3
                KeyEvent.KEYCODE_O, KeyEvent.KEYCODE_BUTTON_START -> 1 shl 20
                KeyEvent.KEYCODE_F, KeyEvent.KEYCODE_BUTTON_L1 -> 1 shl 17
                KeyEvent.KEYCODE_N, KeyEvent.KEYCODE_BUTTON_R1 -> 1 shl 18
                KeyEvent.KEYCODE_W, KeyEvent.KEYCODE_BUTTON_L2 -> 1 shl 19
                KeyEvent.KEYCODE_E, KeyEvent.KEYCODE_BUTTON_R2 -> 1 shl 23
                KeyEvent.KEYCODE_BUTTON_SELECT, KeyEvent.KEYCODE_Q -> 1 shl 22
                else -> 0
            }
            "ctvboy" -> when (code) {                             // A, START (also the second button), pause
                KeyEvent.KEYCODE_BUTTON_START, KeyEvent.KEYCODE_ENTER, KeyEvent.KEYCODE_BUTTON_X -> 0x20
                KeyEvent.KEYCODE_BUTTON_SELECT, KeyEvent.KEYCODE_P -> 0x40
                else -> keyBit(code) and 0x3F
            }
            "digimon", "digimonv2", "digimonv3", "digicolr" -> when (code) {   // A next, B OK, C back
                KeyEvent.KEYCODE_BUTTON_X, KeyEvent.KEYCODE_BUTTON_Y, KeyEvent.KEYCODE_DPAD_RIGHT, KeyEvent.KEYCODE_DPAD_DOWN, KeyEvent.KEYCODE_A -> 1
                KeyEvent.KEYCODE_BUTTON_A, KeyEvent.KEYCODE_BUTTON_START, KeyEvent.KEYCODE_ENTER, KeyEvent.KEYCODE_B -> 2
                KeyEvent.KEYCODE_BUTTON_B, KeyEvent.KEYCODE_ESCAPE, KeyEvent.KEYCODE_C -> 4
                KeyEvent.KEYCODE_BUTTON_SELECT -> 5                 // A and C together: the sound, or setting the clock
                else -> 0
            }
            "discpal", "disppal" -> when (code) {                 // the pad, two buttons, pause
                KeyEvent.KEYCODE_BUTTON_START, KeyEvent.KEYCODE_ENTER, KeyEvent.KEYCODE_BUTTON_SELECT -> 0x40
                else -> keyBit(code) and 0x3F
            }
            "dnce2000" -> when (code) {                           // the corners: SELECT and START above, two more below
                KeyEvent.KEYCODE_BUTTON_L1, KeyEvent.KEYCODE_BUTTON_SELECT, KeyEvent.KEYCODE_Q, KeyEvent.KEYCODE_TAB -> 0x04
                KeyEvent.KEYCODE_BUTTON_R1, KeyEvent.KEYCODE_BUTTON_START, KeyEvent.KEYCODE_E, KeyEvent.KEYCODE_ENTER -> 0x08
                KeyEvent.KEYCODE_BUTTON_L2, KeyEvent.KEYCODE_Z -> 0x01
                KeyEvent.KEYCODE_BUTTON_R2, KeyEvent.KEYCODE_C -> 0x02
                else -> danceBit(code, 0x10, 0x20, 0x40, 0x80)
            }
            "dnv200fs" -> when (code) {
                KeyEvent.KEYCODE_BUTTON_START, KeyEvent.KEYCODE_ENTER, KeyEvent.KEYCODE_BUTTON_SELECT, KeyEvent.KEYCODE_ESCAPE -> 0x40
                else -> keyBit(code) and 0x7F
            }
            "dorapdc" -> when (code) {                            // the shoulder buttons too
                KeyEvent.KEYCODE_BUTTON_START, KeyEvent.KEYCODE_ENTER, KeyEvent.KEYCODE_BUTTON_SELECT -> 0x40
                KeyEvent.KEYCODE_BUTTON_L1, KeyEvent.KEYCODE_BUTTON_L2, KeyEvent.KEYCODE_Q -> 0x80
                KeyEvent.KEYCODE_BUTTON_R1, KeyEvent.KEYCODE_BUTTON_R2, KeyEvent.KEYCODE_E -> 0x100
                else -> keyBit(code) and 0x3F
            }
            "dphh8213", "dphh8630", "dphh8633", "dphh8661" -> when (code) {   // the pad, A, B, START, SOUND
                KeyEvent.KEYCODE_BUTTON_START, KeyEvent.KEYCODE_ENTER -> 0x40
                KeyEvent.KEYCODE_BUTTON_SELECT, KeyEvent.KEYCODE_M -> if (id == "dphh8213") 0 else 0x80
                else -> keyBit(code) and 0x3F
            }
            "doyousud" -> when (code) {
                KeyEvent.KEYCODE_DPAD_DOWN, KeyEvent.KEYCODE_S -> 0x01
                KeyEvent.KEYCODE_DPAD_LEFT, KeyEvent.KEYCODE_A -> 0x02
                KeyEvent.KEYCODE_DPAD_RIGHT, KeyEvent.KEYCODE_D -> 0x04
                KeyEvent.KEYCODE_DPAD_UP, KeyEvent.KEYCODE_W -> 0x08
                KeyEvent.KEYCODE_BUTTON_START, KeyEvent.KEYCODE_BUTTON_SELECT, KeyEvent.KEYCODE_ESCAPE, KeyEvent.KEYCODE_M -> 0x10
                KeyEvent.KEYCODE_BUTTON_R1, KeyEvent.KEYCODE_BUTTON_Y, KeyEvent.KEYCODE_PLUS, KeyEvent.KEYCODE_EQUALS, KeyEvent.KEYCODE_NUMPAD_ADD -> 0x40
                KeyEvent.KEYCODE_BUTTON_X, KeyEvent.KEYCODE_P -> 0x80
                KeyEvent.KEYCODE_BUTTON_L1, KeyEvent.KEYCODE_BUTTON_B, KeyEvent.KEYCODE_MINUS, KeyEvent.KEYCODE_NUMPAD_SUBTRACT -> 0x100
                KeyEvent.KEYCODE_BUTTON_A, KeyEvent.KEYCODE_ENTER, KeyEvent.KEYCODE_SPACE -> 0x200
                else -> 0
            }
            "doraglob" -> when (code) {                           // the continents on 1 to 7 as they lie from left to right
                KeyEvent.KEYCODE_DPAD_UP, KeyEvent.KEYCODE_W -> 1 shl 16
                KeyEvent.KEYCODE_DPAD_LEFT, KeyEvent.KEYCODE_A -> 1 shl 17
                KeyEvent.KEYCODE_DPAD_RIGHT, KeyEvent.KEYCODE_D -> 1 shl 18
                KeyEvent.KEYCODE_DPAD_DOWN, KeyEvent.KEYCODE_S -> 1 shl 19
                KeyEvent.KEYCODE_BUTTON_A, KeyEvent.KEYCODE_ENTER, KeyEvent.KEYCODE_SPACE -> 1 shl 6
                KeyEvent.KEYCODE_BUTTON_B, KeyEvent.KEYCODE_ESCAPE, KeyEvent.KEYCODE_DEL -> 1 shl 7
                KeyEvent.KEYCODE_BUTTON_X, KeyEvent.KEYCODE_R -> 1 shl 3
                KeyEvent.KEYCODE_BUTTON_Y, KeyEvent.KEYCODE_H -> 1 shl 11
                KeyEvent.KEYCODE_BUTTON_START, KeyEvent.KEYCODE_BUTTON_L1, KeyEvent.KEYCODE_F1 -> 1 shl 10
                KeyEvent.KEYCODE_BUTTON_R1, KeyEvent.KEYCODE_F2 -> 1 shl 15
                KeyEvent.KEYCODE_BUTTON_SELECT, KeyEvent.KEYCODE_BUTTON_R2, KeyEvent.KEYCODE_F3 -> 1 shl 2
                KeyEvent.KEYCODE_1 -> 1 shl 1
                KeyEvent.KEYCODE_2 -> 1 shl 5
                KeyEvent.KEYCODE_3 -> 1 shl 4
                KeyEvent.KEYCODE_4 -> 1 shl 8
                KeyEvent.KEYCODE_5 -> 1
                KeyEvent.KEYCODE_6 -> 1 shl 12
                KeyEvent.KEYCODE_7 -> 1 shl 9
                else -> 0
            }
            "doraphon" -> when (code) {
                KeyEvent.KEYCODE_DPAD_UP, KeyEvent.KEYCODE_W -> 1 shl 24
                KeyEvent.KEYCODE_DPAD_DOWN, KeyEvent.KEYCODE_S -> 1 shl 25
                KeyEvent.KEYCODE_DPAD_LEFT, KeyEvent.KEYCODE_A -> 1 shl 26
                KeyEvent.KEYCODE_DPAD_RIGHT, KeyEvent.KEYCODE_D -> 1 shl 27
                in KeyEvent.KEYCODE_1..KeyEvent.KEYCODE_9 -> { val n = code - KeyEvent.KEYCODE_1; 1 shl (n % 3 * 4 + n / 3) }
                in KeyEvent.KEYCODE_NUMPAD_1..KeyEvent.KEYCODE_NUMPAD_9 -> { val n = code - KeyEvent.KEYCODE_NUMPAD_1; 1 shl (n % 3 * 4 + n / 3) }
                KeyEvent.KEYCODE_0, KeyEvent.KEYCODE_NUMPAD_0 -> 1 shl 7
                KeyEvent.KEYCODE_BUTTON_A, KeyEvent.KEYCODE_ENTER, KeyEvent.KEYCODE_SPACE -> 1 shl 13
                KeyEvent.KEYCODE_BUTTON_B, KeyEvent.KEYCODE_ESCAPE, KeyEvent.KEYCODE_DEL -> 1 shl 17
                KeyEvent.KEYCODE_BUTTON_X, KeyEvent.KEYCODE_STAR, KeyEvent.KEYCODE_R -> 1 shl 3
                KeyEvent.KEYCODE_BUTTON_Y, KeyEvent.KEYCODE_POUND, KeyEvent.KEYCODE_H -> 1 shl 11
                KeyEvent.KEYCODE_BUTTON_START, KeyEvent.KEYCODE_F1 -> 1 shl 18
                KeyEvent.KEYCODE_BUTTON_SELECT, KeyEvent.KEYCODE_F2 -> 1 shl 21
                KeyEvent.KEYCODE_BUTTON_L1, KeyEvent.KEYCODE_L -> 1 shl 28
                KeyEvent.KEYCODE_BUTTON_R1, KeyEvent.KEYCODE_G -> 1 shl 12
                else -> 0
            }
            "dreamlif", "dreamlss", "dsgnwrld" -> when (code) {   // left, right, up, down, SELECT, then A B C / CANCEL MENU
                KeyEvent.KEYCODE_DPAD_LEFT, KeyEvent.KEYCODE_A -> 0x01
                KeyEvent.KEYCODE_DPAD_RIGHT, KeyEvent.KEYCODE_D -> 0x02
                KeyEvent.KEYCODE_DPAD_UP, KeyEvent.KEYCODE_W -> 0x04
                KeyEvent.KEYCODE_DPAD_DOWN, KeyEvent.KEYCODE_S -> 0x08
                KeyEvent.KEYCODE_BUTTON_A, KeyEvent.KEYCODE_ENTER, KeyEvent.KEYCODE_SPACE -> 0x10
                KeyEvent.KEYCODE_BUTTON_B, KeyEvent.KEYCODE_ESCAPE, KeyEvent.KEYCODE_Z -> 0x20
                KeyEvent.KEYCODE_BUTTON_X, KeyEvent.KEYCODE_X -> 0x40
                KeyEvent.KEYCODE_BUTTON_Y, KeyEvent.KEYCODE_C -> if (id == "dsgnwrld") 0x40 else 0x80
                KeyEvent.KEYCODE_BUTTON_START, KeyEvent.KEYCODE_P -> if (id == "dreamlss") 0x80 else 0x800
                KeyEvent.KEYCODE_BUTTON_R1, KeyEvent.KEYCODE_Y -> if (id == "dreamlif") 0x100 else 0
                KeyEvent.KEYCODE_BUTTON_L1, KeyEvent.KEYCODE_N -> if (id == "dreamlif") 0x200 else 0
                else -> 0
            }
            "drumsups" -> when (code) {                           // red and green also move through the menus
                KeyEvent.KEYCODE_DPAD_UP, KeyEvent.KEYCODE_BUTTON_L1, KeyEvent.KEYCODE_W -> 0x2000
                KeyEvent.KEYCODE_DPAD_DOWN, KeyEvent.KEYCODE_BUTTON_R1, KeyEvent.KEYCODE_S -> 0x4000
                KeyEvent.KEYCODE_DPAD_LEFT, KeyEvent.KEYCODE_BUTTON_X, KeyEvent.KEYCODE_A -> 0x40
                KeyEvent.KEYCODE_BUTTON_A, KeyEvent.KEYCODE_SPACE -> 0x80
                KeyEvent.KEYCODE_DPAD_RIGHT, KeyEvent.KEYCODE_BUTTON_B, KeyEvent.KEYCODE_D -> 0x200
                KeyEvent.KEYCODE_BUTTON_START, KeyEvent.KEYCODE_ENTER -> 0x20
                else -> 0
            }
            "duelmast" -> when (code) {
                KeyEvent.KEYCODE_DPAD_UP, KeyEvent.KEYCODE_W -> 0x04
                KeyEvent.KEYCODE_DPAD_DOWN, KeyEvent.KEYCODE_S -> 0x08
                KeyEvent.KEYCODE_DPAD_RIGHT, KeyEvent.KEYCODE_D -> 0x10
                KeyEvent.KEYCODE_DPAD_LEFT, KeyEvent.KEYCODE_A -> 0x20
                KeyEvent.KEYCODE_BUTTON_A, KeyEvent.KEYCODE_ENTER, KeyEvent.KEYCODE_SPACE -> 0x01
                KeyEvent.KEYCODE_BUTTON_B, KeyEvent.KEYCODE_ESCAPE -> 0x02
                KeyEvent.KEYCODE_BUTTON_START, KeyEvent.KEYCODE_P -> 0x40
                KeyEvent.KEYCODE_BUTTON_X, KeyEvent.KEYCODE_BUTTON_Y, KeyEvent.KEYCODE_BUTTON_SELECT, KeyEvent.KEYCODE_C -> CARD_SLOT
                else -> 0
            }
            "dressmtv" -> when (code) {
                KeyEvent.KEYCODE_BUTTON_START, KeyEvent.KEYCODE_ENTER -> 0x10
                KeyEvent.KEYCODE_ESCAPE -> 0x20
                KeyEvent.KEYCODE_BUTTON_X, KeyEvent.KEYCODE_BUTTON_Y, KeyEvent.KEYCODE_BUTTON_SELECT, KeyEvent.KEYCODE_C -> CARD_SLOT
                else -> keyBit(code) and 0x3F
            }
            "drgqst" -> when (code) {                             // the pad cuts, A goes on, B points the sword ahead
                KeyEvent.KEYCODE_BUTTON_A, KeyEvent.KEYCODE_BUTTON_START, KeyEvent.KEYCODE_ENTER, KeyEvent.KEYCODE_SPACE -> 0x10
                KeyEvent.KEYCODE_BUTTON_B, KeyEvent.KEYCODE_BUTTON_R1, KeyEvent.KEYCODE_BUTTON_R2, KeyEvent.KEYCODE_X -> 0x200
                else -> keyBit(code) and 0xF
            }
            "dunksunk", "drdunk" -> if (code == KeyEvent.KEYCODE_BUTTON_B || code == KeyEvent.KEYCODE_BUTTON_START || code == KeyEvent.KEYCODE_ENTER) 0x10 else keyBit(code) and 0x1F
            "dinothun" -> when (code) {                           // trigger / start, music, reload, a cut to either side
                KeyEvent.KEYCODE_BUTTON_A, KeyEvent.KEYCODE_BUTTON_R1, KeyEvent.KEYCODE_BUTTON_R2, KeyEvent.KEYCODE_SPACE, KeyEvent.KEYCODE_BUTTON_START, KeyEvent.KEYCODE_ENTER -> 1
                KeyEvent.KEYCODE_BUTTON_SELECT, KeyEvent.KEYCODE_M -> 2
                KeyEvent.KEYCODE_BUTTON_B, KeyEvent.KEYCODE_BUTTON_L1, KeyEvent.KEYCODE_BUTTON_L2, KeyEvent.KEYCODE_R -> 4
                KeyEvent.KEYCODE_BUTTON_X, KeyEvent.KEYCODE_DPAD_LEFT, KeyEvent.KEYCODE_A -> 0x20
                KeyEvent.KEYCODE_BUTTON_Y, KeyEvent.KEYCODE_DPAD_RIGHT, KeyEvent.KEYCODE_D -> 0x80
                else -> 0
            }
            "dmbtjunc" -> when (code) {                           // red OK, green left, blue right
                KeyEvent.KEYCODE_BUTTON_A, KeyEvent.KEYCODE_ENTER, KeyEvent.KEYCODE_BUTTON_START, KeyEvent.KEYCODE_SPACE, KeyEvent.KEYCODE_DPAD_DOWN -> 1
                KeyEvent.KEYCODE_BUTTON_X, KeyEvent.KEYCODE_BUTTON_L1, KeyEvent.KEYCODE_DPAD_LEFT, KeyEvent.KEYCODE_A -> 2
                KeyEvent.KEYCODE_BUTTON_B, KeyEvent.KEYCODE_BUTTON_R1, KeyEvent.KEYCODE_DPAD_RIGHT, KeyEvent.KEYCODE_D -> 4
                else -> 0
            }
            "ditto" -> when (code) {                              // the corners: yellow, blue, orange, red
                KeyEvent.KEYCODE_BUTTON_Y, KeyEvent.KEYCODE_BUTTON_L1, KeyEvent.KEYCODE_1, KeyEvent.KEYCODE_DPAD_UP -> 0x10
                KeyEvent.KEYCODE_BUTTON_X, KeyEvent.KEYCODE_BUTTON_L2, KeyEvent.KEYCODE_2, KeyEvent.KEYCODE_DPAD_LEFT -> 0x20
                KeyEvent.KEYCODE_BUTTON_A, KeyEvent.KEYCODE_BUTTON_R2, KeyEvent.KEYCODE_3, KeyEvent.KEYCODE_DPAD_DOWN -> 0x40
                KeyEvent.KEYCODE_BUTTON_B, KeyEvent.KEYCODE_BUTTON_R1, KeyEvent.KEYCODE_4, KeyEvent.KEYCODE_DPAD_RIGHT -> 0x80
                else -> 0
            }
            "dimension" -> when (code) {
                KeyEvent.KEYCODE_0, KeyEvent.KEYCODE_NUMPAD_0 -> 1
                in KeyEvent.KEYCODE_1..KeyEvent.KEYCODE_9 -> { val n = code - KeyEvent.KEYCODE_1; 1 shl (4 + n / 3 * 4 + n % 3) }
                in KeyEvent.KEYCODE_NUMPAD_1..KeyEvent.KEYCODE_NUMPAD_9 -> { val n = code - KeyEvent.KEYCODE_NUMPAD_1; 1 shl (4 + n / 3 * 4 + n % 3) }
                KeyEvent.KEYCODE_PERIOD, KeyEvent.KEYCODE_COMMA, KeyEvent.KEYCODE_NUMPAD_DOT -> 1 shl 1
                KeyEvent.KEYCODE_N -> 1 shl 2
                KeyEvent.KEYCODE_EQUALS, KeyEvent.KEYCODE_ENTER, KeyEvent.KEYCODE_NUMPAD_ENTER, KeyEvent.KEYCODE_BUTTON_A -> 1 shl 3
                KeyEvent.KEYCODE_PLUS, KeyEvent.KEYCODE_NUMPAD_ADD, KeyEvent.KEYCODE_DPAD_UP -> 1 shl 7
                KeyEvent.KEYCODE_MINUS, KeyEvent.KEYCODE_NUMPAD_SUBTRACT, KeyEvent.KEYCODE_DPAD_DOWN -> 1 shl 11
                KeyEvent.KEYCODE_STAR, KeyEvent.KEYCODE_NUMPAD_MULTIPLY, KeyEvent.KEYCODE_X, KeyEvent.KEYCODE_DPAD_RIGHT -> 1 shl 15
                KeyEvent.KEYCODE_P -> 1 shl 16
                KeyEvent.KEYCODE_R -> 1 shl 17
                KeyEvent.KEYCODE_Q -> 1 shl 18
                KeyEvent.KEYCODE_SLASH, KeyEvent.KEYCODE_NUMPAD_DIVIDE, KeyEvent.KEYCODE_DPAD_LEFT -> 1 shl 19
                KeyEvent.KEYCODE_F -> 1 shl 20
                KeyEvent.KEYCODE_S -> 1 shl 21
                KeyEvent.KEYCODE_M -> 1 shl 22
                KeyEvent.KEYCODE_C, KeyEvent.KEYCODE_DEL, KeyEvent.KEYCODE_ESCAPE, KeyEvent.KEYCODE_BUTTON_B -> 1 shl 23
                else -> 0
            }
            "cutepet" -> when (code) {                            // A next, B OK, C back
                KeyEvent.KEYCODE_BUTTON_X, KeyEvent.KEYCODE_DPAD_RIGHT, KeyEvent.KEYCODE_DPAD_DOWN, KeyEvent.KEYCODE_A -> 1
                KeyEvent.KEYCODE_BUTTON_A, KeyEvent.KEYCODE_ENTER, KeyEvent.KEYCODE_B -> 2
                KeyEvent.KEYCODE_BUTTON_B, KeyEvent.KEYCODE_ESCAPE, KeyEvent.KEYCODE_C -> 4
                else -> 0
            }
            "ctntune" -> when (code) {
                in KeyEvent.KEYCODE_1..KeyEvent.KEYCODE_9 -> 1 shl (code - KeyEvent.KEYCODE_1)
                KeyEvent.KEYCODE_0 -> 1 shl 9
                KeyEvent.KEYCODE_BUTTON_L1, KeyEvent.KEYCODE_BUTTON_X, KeyEvent.KEYCODE_Y -> 1 shl 10
                KeyEvent.KEYCODE_BUTTON_R1, KeyEvent.KEYCODE_BUTTON_B, KeyEvent.KEYCODE_R -> 1 shl 11
                KeyEvent.KEYCODE_BUTTON_A, KeyEvent.KEYCODE_SPACE, KeyEvent.KEYCODE_P -> 1 shl 12
                KeyEvent.KEYCODE_BUTTON_START, KeyEvent.KEYCODE_ENTER -> 1 shl 13
                else -> 0
            }
            "compmahj" -> when (code) {
                in KeyEvent.KEYCODE_A..KeyEvent.KEYCODE_M -> 1 shl MAHJONG_KEYS[code - KeyEvent.KEYCODE_A]
                KeyEvent.KEYCODE_BUTTON_A, KeyEvent.KEYCODE_SPACE -> 1 shl 15           // draw / discard what you drew
                KeyEvent.KEYCODE_BUTTON_START, KeyEvent.KEYCODE_ENTER -> 1 shl 20
                KeyEvent.KEYCODE_BUTTON_X, KeyEvent.KEYCODE_P -> 1 shl 23                // pon
                KeyEvent.KEYCODE_BUTTON_Y, KeyEvent.KEYCODE_O -> 1 shl 22                // chi
                KeyEvent.KEYCODE_BUTTON_L1, KeyEvent.KEYCODE_N -> 1 shl 21              // kan
                KeyEvent.KEYCODE_BUTTON_R1, KeyEvent.KEYCODE_R -> 1 shl 6                // riichi
                KeyEvent.KEYCODE_BUTTON_SELECT, KeyEvent.KEYCODE_W -> 1 shl 7            // win
                else -> 0
            }
            else -> keyBit(code)
        }

        /** dance mats: the d-pad or the four face buttons are the arrows, so both thumbs can dance */
        private fun danceBit(code: Int, up: Int, down: Int, left: Int, right: Int): Int = when (code) {
            KeyEvent.KEYCODE_DPAD_UP, KeyEvent.KEYCODE_W, KeyEvent.KEYCODE_BUTTON_Y -> up
            KeyEvent.KEYCODE_DPAD_DOWN, KeyEvent.KEYCODE_S, KeyEvent.KEYCODE_BUTTON_A -> down
            KeyEvent.KEYCODE_DPAD_LEFT, KeyEvent.KEYCODE_A, KeyEvent.KEYCODE_BUTTON_X -> left
            KeyEvent.KEYCODE_DPAD_RIGHT, KeyEvent.KEYCODE_D, KeyEvent.KEYCODE_BUTTON_B -> right
            else -> 0
        }

        /** DataMan: the matrix position of the keys 0 to 9 */
        val DATAMAN_KEYS = intArrayOf(2, 7, 6, 5, 11, 10, 9, 15, 14, 13)

        /** Computer Mah-jong Yakuman: the matrix position of the keys A to M */
        val MAHJONG_KEYS = intArrayOf(4, 5, 2, 3, 0, 1, 8, 9, 10, 11, 12, 13, 14)

        fun keyBit(code: Int): Int = when (code) {
            KeyEvent.KEYCODE_DPAD_UP, KeyEvent.KEYCODE_W -> 0x01
            KeyEvent.KEYCODE_DPAD_DOWN, KeyEvent.KEYCODE_S -> 0x02
            KeyEvent.KEYCODE_DPAD_LEFT, KeyEvent.KEYCODE_A -> 0x04
            KeyEvent.KEYCODE_DPAD_RIGHT, KeyEvent.KEYCODE_D -> 0x08
            KeyEvent.KEYCODE_BUTTON_A, KeyEvent.KEYCODE_Z, KeyEvent.KEYCODE_SPACE -> 0x10
            KeyEvent.KEYCODE_BUTTON_B, KeyEvent.KEYCODE_X -> 0x20
            KeyEvent.KEYCODE_BUTTON_X, KeyEvent.KEYCODE_C -> 0x40
            KeyEvent.KEYCODE_BUTTON_Y, KeyEvent.KEYCODE_V -> 0x80
            KeyEvent.KEYCODE_BUTTON_START, KeyEvent.KEYCODE_ENTER -> 0x100
            KeyEvent.KEYCODE_BUTTON_SELECT, KeyEvent.KEYCODE_TAB -> 0x200
            KeyEvent.KEYCODE_BUTTON_L1 -> 0x400
            KeyEvent.KEYCODE_BUTTON_R1 -> 0x800
            else -> 0
        }
    }
}

/** where a [HhSkin.Control.code] number goes */
internal const val CODE_BITS = 0x7F000000

/** A handheld's look: case, screen window and controls, in a w x h design space. */
class HhSkin(
    val w: Float, val h: Float,
    val backdrop: Int,
    val screen: RectF,
    val bezel: Int,
    val bezelPad: Float,
    val menu: PointF,
    val controls: List<Control>,
    val drawBody: (Canvas, Paint, Paint) -> Unit,
    /** LED / lamp games: the lights (the frame is the PWM matrix) instead of a screen picture */
    val leds: List<Led> = emptyList(),
    /** wide cases (Game & Watch style) are shown in landscape */
    val landscape: Boolean = false,
    /** split screens: a band of the frame (srcTop..srcBottom, 0-1 of its height) shown in dst.
     *  These are LCDs with printed artwork under the glass: the body draws the print and
     *  only the dark segments are laid over it */
    val parts: List<ScreenPart> = emptyList(),
    /** drawn after the lights: gets the light state (row, col); return true to be drawn again next frame */
    val overlay: ((Canvas, Paint, (Int, Int) -> Boolean) -> Boolean)? = null,
    /** tubes mounted sideways: the picture is turned by this many degrees (90 / -90) in the window */
    val screenRotate: Int = 0,
    /** drawn over the body, for artwork that changes with the switches (gets each option's position) */
    val drawSwitched: ((Canvas, Paint, Paint, IntArray) -> Unit)? = null,
    /** what counts as the game's screen when it is resized, where the body or the overlay draws part of it */
    val picture: RectF? = null,
) {
    class ScreenPart(val srcTop: Float, val srcBottom: Float, val dst: RectF)
    enum class Kind { STICK, BUTTON, SWITCH }
    /** outlines of rectangular buttons: SQUARE has nearly sharp corners, TAG points to the left, TRI_... are triangles, ARROW_UL... point to the corners */
    enum class Form { SOFT, SQUARE, PILL, ARROW_UP, ARROW_DOWN, ARROW_LEFT, ARROW_RIGHT, TRI_UP, TRI_DOWN, TRI_LEFT, TRI_RIGHT, TAG, ARROW_UL, ARROW_UR, ARROW_DL, ARROW_DR,
        /** a key hollowed out along its top, a five-pointed star with round tips, a flower with eight petals, an oval */
        KIDNEY, STAR, FLOWER, OVAL }
    /** how a stick is drawn: a ball on a shaft, a cross, four wedges round a hub, four pointed keys, or a rocking disc */
    enum class Pad { BALL, CROSS, WEDGES, KEYS, DISC,
        /** drawn by the body: only the pressed side is shaded */
        NONE }
    enum class LedKind { ROUND, DIGIT, BAR, HBAR }
    class Led(val kind: LedKind, val row: Int, val col: Int, val x: Float, val y: Float, val r: Float, val color: Int = 0xFFFF2A20.toInt(),
              /** printed over a round lamp (e.g. its number) */
              val text: String = "", val textColor: Int = Color.WHITE)
    class Control(
        val kind: Kind, val x: Float, val y: Float, val r: Float,
        val color: Int = 0xFFD02020.toInt(), val base: Int = 0xFF1A1A1A.toInt(),
        val bit: Int = 0, val label: String = "", val labelColor: Int = Color.WHITE, val labelSize: Float = 30f,
        val labelAbove: Boolean = false,
        val option: Int = 0, val positions: List<String> = emptyList(), val initial: Int = 0,
        val eightWay: Boolean = true,
        // rectangular buttons (0 = round)
        val bw: Float = 0f, val bh: Float = 0f,
        val arrows: Boolean = false,
        // switches: the options each position sets (position -> list of option id to value)
        val sets: List<List<Pair<Int, Int>>> = emptyList(),
        val plate: Int = 0, val plateW: Float = 0f, val plateH: Float = 0f, val sideLabels: Boolean = false,
        val vertical: Boolean = false, val labelLeft: Boolean = false,
        /** sticks: where their up / down / left / right bits go (12: the second stick) */
        val stickShift: Int = 0,
        /** sticks whose bits lie in another order: up, down, left, right */
        val dirs: IntArray? = null,
        // text printed on the button itself
        val face: String = "", val faceColor: Int = Color.WHITE, val faceSize: Float = 30f, val shine: Boolean = true,
        val form: Form = Form.SOFT,
        /** the button is drawn by the body or the overlay (e.g. it lights up): only darkened while pressed */
        val clear: Boolean = false,
        val pad: Pad = Pad.BALL,
        /** the size of a stick's ball, as a part of [r] */
        val knob: Float = 0.42f,
        /** rectangular buttons: turned by this many degrees */
        val tilt: Float = 0f,
        /** the console's own RESET button: restarts the machine instead of setting a bit */
        val reset: Boolean = false,
        /** [bit] is a number in bits 24-30 (a square of a touch book, one at a time) instead of a line of its own */
        val code: Boolean = false,
        /** a ball or a mouse: dragging over it rolls it ([HhView.takeRoll]) */
        val ball: Int = -1,
    )

    companion object {
        fun forMachine(id: String): HhSkin? = when (id) {
            "alnattck" -> alienAttack()
            "bambball" -> bambinoBasketball()
            "bmboxing" -> bambinoBoxing()
            "bmsoccer" -> bambinoSoccer()
            "bmsafari" -> bambinoSafari()
            "alnchase" -> alienChase()
            "alphie" -> alphie()
            "amaztron" -> amazeATron()
            "arcmania" -> arcadeMania()
            "arrball" -> arrangeBall()
            "blastit" -> blastIt()
            "bankshot" -> bankShot()
            "astrocmd" -> astroCommand()
            "atakaast" -> atakaAsteroidov()
            "auslalom" -> autoslalom()
            "autorace" -> autoRace()
            "bassmate" -> bassmate()
            "bbtime" -> burgerTime()
            "bpengo" -> pengoTabletop()
            "bcclimbr" -> crazyClimber()
            "bdoramon" -> dorayaki()
            "bcheetah" -> cheetahCar()
            "bfriskyt" -> plumberTom()
            "bzaxxon" -> skyFortress()
            "cdkong" -> girderClimber()
            "cchime" -> melodyDoorbell()
            "bigtrak" -> bigTrak()
            "bgunf" -> gunDuel()
            "bgalaxn" -> beamGalaxy()
            "brke23p2" -> brickGame()
            "bship", "bshipb", "bshipg" -> battleship()
            else -> hhSkinMore(id)
        }

        /** Tandy (A-One LSI) Arrange Ball (1980), from a photo: the black case with a blank badge,
         *  the red panel with the 2-digit LED, the 4 x 4 numbered lamps joined by lines, the arc of
         *  lamps up to START and the L1-L4 tabs; underneath the speaker slots, the ON / OFF and
         *  SLOW / FAST slides and the STOP and SHOT push buttons. */
        private fun bankShot(): HhSkin {
            // the table: MAME layout units (17 x 11) -> design space
            fun tx(x: Float) = 75f + x * 50f
            fun ty(y: Float) = 430f + y * 50f
            val spots = listOf(
                9 to 7 to (8f to 0f),
                10 to 7 to (1f to 1f),
                10 to 6 to (3f to 1f),
                10 to 5 to (5f to 1f),
                10 to 4 to (7f to 1f),
                10 to 3 to (9f to 1f),
                10 to 2 to (11f to 1f),
                10 to 1 to (13f to 1f),
                10 to 0 to (15f to 1f),
                9 to 6 to (2f to 2f),
                9 to 5 to (4f to 2f),
                9 to 4 to (6f to 2f),
                9 to 3 to (8f to 2f),
                9 to 2 to (10f to 2f),
                9 to 1 to (12f to 2f),
                9 to 0 to (14f to 2f),
                8 to 7 to (1f to 3f),
                8 to 6 to (3f to 3f),
                8 to 5 to (5f to 3f),
                8 to 4 to (7f to 3f),
                8 to 3 to (9f to 3f),
                8 to 2 to (11f to 3f),
                8 to 1 to (13f to 3f),
                8 to 0 to (15f to 3f),
                7 to 6 to (2f to 4f),
                7 to 5 to (4f to 4f),
                7 to 4 to (6f to 4f),
                7 to 3 to (8f to 4f),
                7 to 2 to (10f to 4f),
                7 to 1 to (12f to 4f),
                7 to 0 to (14f to 4f),
                6 to 7 to (1f to 5f),
                6 to 6 to (3f to 5f),
                6 to 5 to (5f to 5f),
                6 to 4 to (7f to 5f),
                6 to 3 to (9f to 5f),
                6 to 2 to (11f to 5f),
                6 to 1 to (13f to 5f),
                6 to 0 to (15f to 5f),
                5 to 6 to (2f to 6f),
                5 to 5 to (4f to 6f),
                5 to 4 to (6f to 6f),
                5 to 3 to (8f to 6f),
                5 to 2 to (10f to 6f),
                5 to 1 to (12f to 6f),
                5 to 0 to (14f to 6f),
                4 to 7 to (1f to 7f),
                4 to 6 to (3f to 7f),
                4 to 5 to (5f to 7f),
                4 to 4 to (7f to 7f),
                4 to 3 to (9f to 7f),
                4 to 2 to (11f to 7f),
                4 to 1 to (13f to 7f),
                4 to 0 to (15f to 7f),
                3 to 6 to (2f to 8f),
                3 to 5 to (4f to 8f),
                3 to 4 to (6f to 8f),
                3 to 3 to (8f to 8f),
                3 to 2 to (10f to 8f),
                3 to 1 to (12f to 8f),
                3 to 0 to (14f to 8f),
                2 to 7 to (1f to 9f),
                2 to 6 to (3f to 9f),
                2 to 5 to (5f to 9f),
                2 to 4 to (7f to 9f),
                2 to 3 to (9f to 9f),
                2 to 2 to (11f to 9f),
                2 to 1 to (13f to 9f),
                2 to 0 to (15f to 9f),
                3 to 7 to (8f to 10f)
            )
            val leds = spots.map { (ro, xy) -> Led(LedKind.ROUND, ro.first, ro.second, tx(xy.first + 0.5f), ty(xy.second + 0.5f), 17f, 0xFFFF3A44.toInt()) }
            fun key(x: Float, y: Float, bit: Int, label: String) = Control(Kind.BUTTON, x, y, 40f, color = 0xFF202024.toInt(), bit = bit, bw = 170f, bh = 90f,
                face = "", shine = false, label = label, labelAbove = y < 600f, labelColor = 0xFFE8E8E8.toInt(), labelSize = 26f)
            return HhSkin(
                1000f, 1460f, 0xFF2E2E34.toInt(),
                screen = RectF(), bezel = 0, bezelPad = 0f,
                menu = PointF(500f, 1420f),
                controls = listOf(
                    key(230f, 300f, 0x08, "SELECT / SCORE"), key(500f, 300f, 0x10, "BALL UP"), key(770f, 300f, 0x20, "BALL OVER"),
                    key(230f, 1130f, 0x01, "ANGLE"), key(500f, 1130f, 0x02, "AIM"), key(770f, 1130f, 0x04, "CUE UP / SHOOT"),
                ),
                leds = leds,
                drawBody = { c, p, s ->
                    // the black case
                    p.color = 0xFF141418.toInt(); c.drawRoundRect(30f, 40f, 970f, 1400f, 60f, 60f, p)
                    p.color = 0xFF1E1E24.toInt(); c.drawRoundRect(55f, 160f, 945f, 1260f, 40f, 40f, p)
                    // white rails and the dark felt, as the unit's printed table
                    p.color = 0xFFE6E6E6.toInt(); c.drawRect(tx(0f), ty(0f), tx(17f), ty(11f), p)
                    p.color = 0xFF210709.toInt(); c.drawRect(tx(1f), ty(1f), tx(16f), ty(10f), p)
                    // the six pockets
                    for ((px, py) in listOf(0.7f to 0.7f, 8.5f to 0.5f, 16.3f to 0.7f, 0.7f to 10.3f, 8.5f to 10.5f, 16.3f to 10.3f)) {
                        p.color = 0xFF0A0A0C.toInt(); c.drawCircle(tx(px), ty(py), 34f, p)
                    }
                    // diamond marks on the rails
                    p.color = 0xFF202020.toInt()
                    for (x in listOf(3.5f, 5.5f, 11.5f, 13.5f)) { c.drawRect(tx(x) - 5f, ty(0.2f), tx(x) + 5f, ty(0.8f), p); c.drawRect(tx(x) - 5f, ty(10.2f), tx(x) + 5f, ty(10.8f), p) }
                    for (y in listOf(3.5f, 5.5f, 7.5f)) { c.drawRect(tx(0.2f), ty(y) - 5f, tx(0.8f), ty(y) + 5f, p); c.drawRect(tx(16.2f), ty(y) - 5f, tx(16.8f), ty(y) + 5f, p) }
                    // unlit lamps
                    p.color = 0xFF3A0C10.toInt()
                    for (l in leds) c.drawCircle(l.x, l.y, 16f, p)
                    // speaker grille
                    p.color = 0xFF0A0A0C.toInt()
                    for (i in 0 until 8) c.drawRoundRect(400f + i * 26f, 1300f, 412f + i * 26f, 1370f, 6f, 6f, p)
                    s.color = 0xFF5A5A62.toInt(); s.strokeWidth = 3f
                    c.drawRoundRect(30f, 40f, 970f, 1400f, 60f, 60f, s)
                },
            )
        }

        private fun blastIt(): HhSkin {
            // Entex Blast It (from a photo): a tall off-white case widening toward the bottom, a
            // recessed top panel with a black plate, the dark plum window (score box over a 7 x 7
            // field of red lamps) in a raised square frame, three red keys below and a black plate
            // under them; the AM / PRO switch on the left edge. MAME layout units -> design space.
            fun lx(x: Float) = 250f + (x - 5f) * 7.576f
            fun ly(y: Float) = 540f + (y - 4.5f) * 8.2f
            val red = 0xFFFF2A40.toInt()
            val leds = ArrayList<Led>()
            for (i1 in 0 until 7) {
                for ((k, i2) in listOf(6, 5, 4).withIndex())
                    leds += Led(LedKind.HBAR, i1, i2, lx(10f + i1 * 8.5f + 2.5f), ly(30f + k * 7.3f + 0.85f), 19f, red)
                for ((k, i2) in listOf(3, 2, 1).withIndex())
                    leds += Led(LedKind.ROUND, i1, i2, lx(11.5f + i1 * 8.5f + 1f), ly(51.9f + k * 7.3f + 1f), 7f, red)
                leds += Led(LedKind.HBAR, i1, 0, lx(10f + i1 * 8.5f + 2.5f), ly(73.8f + 0.85f), 19f, red)
            }
            for ((k, row) in listOf(7, 8, 9).withIndex()) leds += Led(LedKind.DIGIT, row, 0, lx(32f + k * 6f + 3f), ly(15.5f), 66f, 0xFFFF2038.toInt())
            val cream = 0xFFEDE8DA.toInt()
            return HhSkin(
                1000f, 1900f, 0xFF2A6A34.toInt(),
                screen = RectF(), bezel = 0, bezelPad = 0f,
                menu = PointF(500f, 230f),
                controls = listOf(
                    Control(Kind.BUTTON, 300f, 1500f, 60f, color = 0xFFE8442E.toInt(), bit = 0x2, bw = 150f, bh = 95f, face = "◀", faceColor = 0xFF8A2014.toInt(), faceSize = 44f, shine = false),
                    Control(Kind.BUTTON, 500f, 1480f, 60f, color = 0xFFE8442E.toInt(), bit = 0x4, bw = 110f, bh = 140f, face = "▲", faceColor = 0xFF8A2014.toInt(), faceSize = 44f, shine = false),
                    Control(Kind.BUTTON, 700f, 1500f, 60f, color = 0xFFE8442E.toInt(), bit = 0x1, bw = 150f, bh = 95f, face = "▶", faceColor = 0xFF8A2014.toInt(), faceSize = 44f, shine = false),
                    Control(Kind.SWITCH, 75f, 960f, 26f, color = 0xFFE8A0A0.toInt(), option = 0, vertical = true,
                        positions = listOf("AM", "PRO"), initial = 0, sets = listOf(listOf(0 to 0), listOf(0 to 1)), labelColor = 0xFF6A6458.toInt(), labelSize = 24f),
                ),
                leds = leds,
                drawBody = { c, p, s ->
                    val body = Path().apply {
                        moveTo(190f, 40f); lineTo(810f, 40f); quadTo(860f, 40f, 865f, 100f)
                        lineTo(905f, 1820f); quadTo(905f, 1870f, 855f, 1870f); lineTo(145f, 1870f); quadTo(95f, 1870f, 95f, 1820f)
                        lineTo(135f, 100f); quadTo(140f, 40f, 190f, 40f); close()
                    }
                    p.color = 0x55000000; c.save(); c.translate(10f, 14f); c.drawPath(body, p); c.restore()
                    p.color = cream; c.drawPath(body, p)
                    s.color = 0xFFC9C2B0.toInt(); s.strokeWidth = 4f; c.drawPath(body, s)
                    // recessed top panel with the black plate (blank; tap for the menu)
                    p.color = 0xFFE2DCCB.toInt(); c.drawRoundRect(190f, 90f, 810f, 400f, 40f, 40f, p)
                    s.color = 0xFFCFC8B4.toInt(); s.strokeWidth = 6f; c.drawRoundRect(190f, 90f, 810f, 400f, 40f, 40f, s)
                    p.color = 0xFF101014.toInt(); c.drawRoundRect(230f, 180f, 770f, 290f, 8f, 8f, p)
                    s.color = 0xFF5A5A60.toInt(); s.strokeWidth = 3f; c.drawRoundRect(236f, 186f, 764f, 284f, 6f, 6f, s)
                    // raised square frame round the window
                    p.color = 0x33000000; c.drawRoundRect(196f, 470f, 816f, 1210f, 50f, 50f, p)
                    p.color = 0xFFF4F0E4.toInt(); c.drawRoundRect(186f, 456f, 806f, 1196f, 50f, 50f, p)
                    s.color = 0xFFD6D0BE.toInt(); s.strokeWidth = 5f; c.drawRoundRect(186f, 456f, 806f, 1196f, 50f, 50f, s)
                    p.color = 0xFF0E0608.toInt(); c.drawRoundRect(lx(2f), ly(1.5f), lx(74f), ly(84f), 40f, 40f, p)
                    p.shader = RadialGradient(lx(38f), ly(40f), 420f, 0xFF2A1220.toInt(), 0xFF120810.toInt(), Shader.TileMode.CLAMP)
                    c.drawRoundRect(lx(2.5f), ly(2f), lx(73.5f), ly(83.5f), 36f, 36f, p); p.shader = null
                    // score box
                    s.color = 0xFFE07AB0.toInt(); s.strokeWidth = 5f; c.drawRect(lx(24.5f), ly(9f), lx(52f), ly(22f), s)
                    val t = Paint(Paint.ANTI_ALIAS_FLAG).apply { textAlign = Paint.Align.RIGHT; typeface = Typeface.DEFAULT_BOLD; color = 0xFFE8E4E8.toInt(); textSize = 36f }
                    c.drawText("SCORE", lx(22.5f), ly(17.3f), t)
                    // faint printed field grid behind the lamps
                    p.color = 0x22FF4060
                    for (i in 0 until 7) for (j in 0 until 7) c.drawRect(lx(10f + i * 8.5f), ly(30f + j * 7.3f), lx(15f + i * 8.5f), ly(31.7f + j * 7.3f), p)
                    // lower recess, the plate under the keys, the side switch slot
                    p.color = 0xFFE2DCCB.toInt(); c.drawRoundRect(170f, 1300f, 830f, 1800f, 50f, 50f, p)
                    s.color = 0xFFCFC8B4.toInt(); s.strokeWidth = 6f; c.drawRoundRect(170f, 1300f, 830f, 1800f, 50f, 50f, s)
                    p.color = 0xFF101014.toInt(); c.drawRoundRect(330f, 1650f, 670f, 1740f, 6f, 6f, p)
                    p.color = 0xFFF0C040.toInt()
                    val bolt = Path().apply { moveTo(360f, 1662f); lineTo(395f, 1662f); lineTo(378f, 1690f); lineTo(398f, 1690f); lineTo(352f, 1730f); lineTo(368f, 1700f); lineTo(350f, 1700f); close() }
                    c.drawPath(bolt, p)
                    p.color = 0xFFD8D2C2.toInt(); c.drawRoundRect(92f, 860f, 118f, 1060f, 10f, 10f, p)
                },
            )
        }

        private fun arrangeBall(): HhSkin {
            // MAME layout units -> design space
            fun lx(x: Float) = 200f + x * 24f
            fun ly(y: Float) = 330f + (y - 3f) * 24f
            val grid = (0 until 16).map { n ->
                Led(LedKind.ROUND, n / 4, n % 4, lx(1.5f + 5f * (n % 4)), ly(11.5f + 5f * (n / 4)), 24f, 0xFFFF2030.toInt(),
                    text = "${n + 1}", textColor = 0xFFE8E2E0.toInt())
            }
            val arcPos = listOf(22.5f to 26.5f, 21.9f to 20.5f, 21.2f to 15f, 20.4f to 9.5f, 17.1f to 7.5f, 13.9f to 8.5f)
            val arc = arcPos.mapIndexed { i, (x, y) -> Led(LedKind.ROUND, 6, i, lx(x), ly(y), if (i == 0) 16f else 14f, 0xFFFF3A20.toInt()) }
            val panelRed = 0xFF6E1420.toInt(); val orange = 0xFFE8855A.toInt()
            return HhSkin(
                1000f, 1720f, 0xFF3A3A3E.toInt(),
                screen = RectF(), bezel = 0, bezelPad = 0f,
                menu = PointF(500f, 1680f),
                controls = listOf(
                    Control(Kind.SWITCH, 420f, 1440f, 34f, color = 0xFF9A9AA0.toInt(), option = 0, vertical = true,
                        positions = listOf("", ""), initial = 0, sets = listOf(listOf(0 to 0), listOf(0 to 1))),
                    Control(Kind.BUTTON, 590f, 1440f, 40f, color = 0xFF26262C.toInt(), bit = 0x2, bw = 120f, bh = 108f,
                        face = "PUSH", faceColor = 0xFF8A8A90.toInt(), faceSize = 28f, shine = false,
                        label = "STOP", labelAbove = true, labelColor = 0xFFE0E0E0.toInt(), labelSize = 28f),
                    Control(Kind.BUTTON, 760f, 1440f, 40f, color = 0xFF26262C.toInt(), bit = 0x1, bw = 120f, bh = 108f,
                        face = "PUSH", faceColor = 0xFF8A8A90.toInt(), faceSize = 28f, shine = false,
                        label = "SHOT", labelAbove = true, labelColor = 0xFFE0E0E0.toInt(), labelSize = 28f),
                ),
                leds = grid + arc + listOf(
                    Led(LedKind.DIGIT, 5, 0, lx(2.75f), ly(5.5f), 88f, 0xFFFF2040.toInt()),
                    Led(LedKind.DIGIT, 4, 0, lx(5.25f), ly(5.5f), 88f, 0xFFFF2040.toInt()),
                ),
                drawBody = { c, p, s ->
                    // the black case, wider at the top
                    val body = Path().apply {
                        moveTo(190f, 60f); quadTo(500f, 20f, 810f, 60f); quadTo(880f, 70f, 885f, 150f)
                        lineTo(900f, 1580f); quadTo(900f, 1650f, 830f, 1655f); lineTo(170f, 1655f); quadTo(100f, 1650f, 100f, 1580f)
                        lineTo(115f, 150f); quadTo(120f, 70f, 190f, 60f); close()
                    }
                    p.color = 0xFF16161E.toInt(); c.drawPath(body, p)
                    p.color = 0xFF1E1E28.toInt(); c.drawRoundRect(140f, 230f, 860f, 1150f, 60f, 60f, p)
                    // the blank badge (a dark arch with a gold rim)
                    s.color = 0xFFB8A040.toInt(); s.strokeWidth = 5f
                    val badge = Path().apply { moveTo(300f, 205f); quadTo(500f, 70f, 700f, 205f); close() }
                    p.color = 0xFF2A2A2A.toInt(); c.drawPath(badge, p); c.drawPath(badge, s)
                    // the red panel
                    p.color = 0xFF0C0C10.toInt(); c.drawRoundRect(lx(-2.2f), ly(1.6f), lx(26.2f), ly(33.4f), 30f, 30f, p)
                    p.color = panelRed; c.drawRoundRect(lx(-1.4f), ly(2.3f), lx(25.4f), ly(32.7f), 14f, 14f, p)
                    p.color = 0xFF5A0E18.toInt(); c.drawRect(lx(-1.4f), ly(9.5f), lx(19.5f), ly(28.2f), p)
                    // display window
                    s.color = orange; s.strokeWidth = 6f
                    p.color = 0xFF220406.toInt(); c.drawRoundRect(lx(0.5f), ly(3f), lx(7.5f), ly(8f), 10f, 10f, p)
                    c.drawRoundRect(lx(0.5f), ly(3f), lx(7.5f), ly(8f), 10f, 10f, s)
                    // the lines joining the lamps
                    s.color = orange; s.strokeWidth = 5f
                    fun g(cx: Int, cy: Int) = PointF(lx(1.5f + 5f * cx), ly(11.5f + 5f * cy))
                    for (i in 0 until 4) {
                        c.drawLine(g(0, i).x, g(0, i).y, g(3, i).x, g(3, i).y, s)
                        c.drawLine(g(i, 0).x, g(i, 0).y, g(i, 3).x, g(i, 3).y, s)
                    }
                    for ((a, b) in listOf((1 to 0) to (0 to 1), (3 to 0) to (2 to 1), (1 to 1) to (2 to 2), (2 to 1) to (1 to 2), (1 to 2) to (0 to 3), (2 to 2) to (3 to 3))) {
                        val pa = g(a.first, a.second); val pb = g(b.first, b.second); c.drawLine(pa.x, pa.y, pb.x, pb.y, s)
                    }
                    // white rings round the numbered lamps
                    for (n in 0 until 16) {
                        val q = g(n % 4, n / 4)
                        p.color = 0xFFF2EEEA.toInt(); c.drawCircle(q.x, q.y, 36f, p)
                        p.color = 0xFF2A0608.toInt(); c.drawCircle(q.x, q.y, 28f, p)
                    }
                    // rings round the arc lamps, the small dots between them, START
                    for ((x, y) in arcPos) { p.color = orange; c.drawCircle(lx(x), ly(y), 24f, p); p.color = 0xFF2A0608.toInt(); c.drawCircle(lx(x), ly(y), 18f, p) }
                    s.color = orange; s.strokeWidth = 5f; c.drawCircle(lx(22.5f), ly(26.5f), 34f, s)
                    p.color = orange
                    for ((x, y) in listOf(15.5f to 8f, 18.75f to 8.5f, 20.67f to 11.43f, 20.93f to 13.07f, 21.43f to 16.93f, 21.67f to 18.57f, 22.1f to 22.4f, 22.27f to 24f))
                        c.drawCircle(lx(x), ly(y), 6f, p)
                    val t = Paint(Paint.ANTI_ALIAS_FLAG).apply { textAlign = Paint.Align.CENTER; typeface = Typeface.DEFAULT_BOLD; color = 0xFFF0F0F0.toInt(); textSize = 26f }
                    c.drawText("START", lx(22.5f), ly(29.3f), t)
                    // the L1-L4 tabs
                    t.textSize = 30f
                    for (i in 0 until 4) {
                        val cx = lx(1.5f + 5f * i)
                        p.color = if (i % 2 == 0) orange else 0xFFF2EEEA.toInt()
                        c.drawRoundRect(cx - 40f, ly(28.9f), cx + 40f, ly(29.6f) + 30f, 10f, 10f, p)
                        c.drawCircle(cx, ly(29.6f) + 12f, 40f, p)
                        t.color = if (i % 2 == 0) 0xFFF8F0E8.toInt() else 0xFF3A2A2A.toInt()
                        c.drawText("L${i + 1}", cx, ly(29.9f) + 6f, t)
                    }
                    // speaker slots
                    p.color = 0xFF0A0A0E.toInt()
                    for (i in 0 until 10) c.drawRoundRect(368f + i * 28f, 1210f, 382f + i * 28f, 1290f, 7f, 7f, p)
                    // the control well, the ON / OFF slide (always on) and the labels
                    p.color = 0xFF101016.toInt(); c.drawRoundRect(170f, 1340f, 830f, 1560f, 16f, 16f, p)
                    p.color = 0xFF151515.toInt(); c.drawRoundRect(234f, 1378f, 266f, 1502f, 14f, 14f, p)
                    p.color = 0xFF9A9AA0.toInt(); c.drawRoundRect(220f, 1384f, 280f, 1428f, 8f, 8f, p)
                    t.color = 0xFFE0E0E0.toInt(); t.textSize = 28f
                    c.drawText("ON", 250f, 1366f, t); c.drawText("OFF", 250f, 1540f, t)
                    c.drawText("SLOW", 420f, 1366f, t); c.drawText("FAST", 420f, 1540f, t)
                },
            )
        }

        /** Epoch Astro Command (1982), from a photo: the black tabletop with the wide smoked window
         *  over the VFD, the joystick with its arrows, the OFF / ON slide, SELECT and START, the
         *  round BOMB and square MISSILE buttons, and the silver JOYSTICK / MODE / FIRE strip. */
        private fun astroCommand() = HhSkin(
            1000f, 1200f, 0xFF8E8E8A.toInt(),
            screen = RectF(150f, 190f, 850f, 381f), bezel = 0xFF050505.toInt(), bezelPad = 6f,
            menu = PointF(500f, 1165f),
            controls = listOf(
                Control(Kind.STICK, 250f, 860f, 105f, color = 0xFF151515.toInt(), base = 0xFF242424.toInt(), arrows = true, eightWay = true),
                Control(Kind.BUTTON, 500f, 820f, 40f, color = 0xFF1C1C1C.toInt(), bit = 0x10, bw = 96f, bh = 60f,
                    label = "SELECT", labelColor = 0xFFE8E8E8.toInt(), labelSize = 24f),
                Control(Kind.BUTTON, 500f, 940f, 40f, color = 0xFF1C1C1C.toInt(), bit = 0x20, bw = 96f, bh = 60f,
                    label = "START", labelColor = 0xFFE8E8E8.toInt(), labelSize = 24f),
                Control(Kind.BUTTON, 760f, 700f, 62f, color = 0xFF1A1A1A.toInt(), base = 0xFF0C0C0C.toInt(), bit = 0x80,
                    label = "BOMB", labelColor = 0xFFE8E8E8.toInt(), labelSize = 24f),
                Control(Kind.BUTTON, 690f, 850f, 40f, color = 0xFF1A1A1A.toInt(), bit = 0x40, bw = 130f, bh = 118f,
                    label = "MISSILE", labelColor = 0xFFE8E8E8.toInt(), labelSize = 24f),
            ),
            drawBody = { c, p, _ ->
                // the case: a slanted top over the control deck
                p.color = 0xFFB4B4B0.toInt(); c.drawRoundRect(40f, 40f, 960f, 1130f, 30f, 30f, p)
                p.color = 0xFF1E1E1E.toInt(); c.drawRoundRect(50f, 52f, 950f, 1110f, 26f, 26f, p)
                p.color = 0xFF2A2A2A.toInt(); c.drawRoundRect(80f, 80f, 920f, 560f, 16f, 16f, p)
                // the smoked window
                p.shader = LinearGradient(0f, 120f, 0f, 520f, intArrayOf(0xFF0E0C0C.toInt(), 0xFF1E1A1A.toInt(), 0xFF0A0A0A.toInt()), null, Shader.TileMode.CLAMP)
                c.drawRoundRect(120f, 120f, 880f, 500f, 10f, 10f, p); p.shader = null
                // the deck
                val deck = Path().apply { moveTo(60f, 600f); lineTo(940f, 600f); lineTo(950f, 1060f); lineTo(50f, 1060f); close() }
                p.color = 0xFF262626.toInt(); c.drawPath(deck, p)
                p.color = 0xFF303030.toInt(); c.drawRoundRect(380f, 640f, 620f, 1010f, 12f, 12f, p)
                p.color = 0xFF1A1A1A.toInt(); c.drawRoundRect(395f, 655f, 605f, 995f, 10f, 10f, p)
                // the OFF / ON slide (always on)
                p.color = 0xFF080808.toInt(); c.drawRoundRect(440f, 690f, 560f, 724f, 12f, 12f, p)
                p.color = 0xFF3A3A3A.toInt(); c.drawRoundRect(500f, 682f, 556f, 732f, 6f, 6f, p)
                val t = Paint(Paint.ANTI_ALIAS_FLAG).apply { textAlign = Paint.Align.CENTER; typeface = Typeface.DEFAULT_BOLD; color = 0xFFE8E8E8.toInt(); textSize = 22f }
                c.drawText("OFF", 440f, 760f, t); c.drawText("ON", 556f, 760f, t)
                // the silver strip
                p.color = 0xFFD8D8D4.toInt(); c.drawRect(70f, 1050f, 930f, 1090f, p)
                t.color = 0xFF2A2A2A.toInt(); t.textSize = 26f
                c.drawText("JOYSTICK", 250f, 1080f, t); c.drawText("MODE", 500f, 1080f, t); c.drawText("FIRE", 730f, 1080f, t)
            },
        )

        /** Elektronika "Ataka asteroidov" in the Game & Watch style case of the photo: red frame,
         *  gold face, the screen in its raised gold surround with a red rim, the cross pad on the left
         *  (up / down: the left cannons), B and A on the right (the right cannons: up, down) and the
         *  three small grey keys (GAME A, GAME B, TIME). */
        private fun atakaAsteroidov() = HhSkin(
            1600f, 960f, 0xFF5A1018.toInt(),
            screen = RectF(430f, 190f, 1150f, 670f), bezel = 0xFFC82838.toInt(), bezelPad = 16f,
            menu = PointF(800f, 900f),
            landscape = true,
            controls = listOf(
                Control(Kind.STICK, 200f, 690f, 130f, color = 0x55000000, base = 0x00000000, eightWay = false),
                Control(Kind.BUTTON, 1310f, 700f, 64f, color = 0xFFD8303E.toInt(), base = 0xFF8A1C26.toInt(), bit = 0x10,
                    label = "B", labelColor = 0xFF3A2A20.toInt(), labelSize = 40f),
                Control(Kind.BUTTON, 1480f, 700f, 64f, color = 0xFFD8303E.toInt(), base = 0xFF8A1C26.toInt(), bit = 0x20,
                    label = "A", labelColor = 0xFF3A2A20.toInt(), labelSize = 40f),
                Control(Kind.BUTTON, 1370f, 110f, 40f, color = 0xFFCFCFCF.toInt(), bit = 0x40, bw = 110f, bh = 52f,
                    label = "GAME A", labelColor = 0xFF3A2A20.toInt(), labelSize = 24f),
                Control(Kind.BUTTON, 1370f, 230f, 40f, color = 0xFFCFCFCF.toInt(), bit = 0x80, bw = 110f, bh = 52f,
                    label = "GAME B", labelColor = 0xFF3A2A20.toInt(), labelSize = 24f),
                Control(Kind.BUTTON, 1370f, 350f, 40f, color = 0xFFCFCFCF.toInt(), bit = 0x100, bw = 110f, bh = 52f,
                    label = "TIME", labelColor = 0xFF3A2A20.toInt(), labelSize = 24f),
            ),
            drawBody = { c, p, s ->
                p.color = 0xFFC2283A.toInt(); c.drawRoundRect(10f, 10f, 1590f, 950f, 40f, 40f, p)
                p.color = 0xFFE4D2A2.toInt(); c.drawRoundRect(40f, 46f, 1560f, 914f, 14f, 14f, p)
                // raised surround of the screen
                p.color = 0xFFD6C290.toInt(); c.drawRoundRect(375f, 95f, 1205f, 770f, 24f, 24f, p)
                p.color = 0xFFEEDFB6.toInt(); c.drawRoundRect(385f, 102f, 1195f, 760f, 20f, 20f, p)
                // red rings round the small keys
                for (y in listOf(110f, 230f, 350f)) { p.color = 0xFFC2283A.toInt(); c.drawRoundRect(1305f, y - 36f, 1435f, y + 36f, 34f, 34f, p) }
                // the cross pad
                p.color = 0xFFB01E2E.toInt(); c.drawRoundRect(60f, 550f, 340f, 830f, 26f, 26f, p)
                p.color = 0xFF2C2C2C.toInt()
                c.drawRoundRect(155f, 570f, 245f, 810f, 12f, 12f, p); c.drawRoundRect(80f, 645f, 320f, 735f, 12f, 12f, p)
                p.color = 0xFF3C3C3C.toInt(); c.drawCircle(200f, 690f, 34f, p)
                s.color = 0xFF4A4A4A.toInt(); s.strokeWidth = 4f
                for ((dx, dy) in listOf(0f to -1f, 0f to 1f, -1f to 0f, 1f to 0f)) c.drawCircle(200f + dx * 85f, 690f + dy * 85f, 18f, s)
            },
        )

        /** Elektronika IM-23 Autoslalom (1991), from a photo: the silver Elektronika case, the screen
         *  in the middle, the big orange keys at the sides (left: SPEED and ←, right: START and →)
         *  and the small black GAME A / GAME B / TIME keys at the top right. */
        private fun autoslalom() = HhSkin(
            1600f, 900f, 0xFF404448.toInt(),
            screen = RectF(450f, 200f, 1150f, 637f), bezel = 0xFFE8862C.toInt(), bezelPad = 12f,
            menu = PointF(800f, 850f),
            landscape = true,
            controls = listOf(
                Control(Kind.BUTTON, 170f, 330f, 66f, color = 0xFFF08A2C.toInt(), base = 0xFF9A9A9A.toInt(), bit = 0x10,
                    label = "SPEED", labelColor = 0xFF2A2A2A.toInt(), labelSize = 28f),
                Control(Kind.BUTTON, 170f, 630f, 66f, color = 0xFFF08A2C.toInt(), base = 0xFF9A9A9A.toInt(), bit = 0x04,
                    label = "◄", labelColor = 0xFF2A2A2A.toInt(), labelSize = 34f),
                Control(Kind.BUTTON, 1430f, 480f, 66f, color = 0xFFF08A2C.toInt(), base = 0xFF9A9A9A.toInt(), bit = 0x20,
                    label = "START", labelColor = 0xFF2A2A2A.toInt(), labelSize = 28f),
                Control(Kind.BUTTON, 1430f, 700f, 66f, color = 0xFFF08A2C.toInt(), base = 0xFF9A9A9A.toInt(), bit = 0x08,
                    label = "►", labelColor = 0xFF2A2A2A.toInt(), labelSize = 34f),
                Control(Kind.BUTTON, 1470f, 120f, 26f, color = 0xFF202020.toInt(), base = 0xFF8A8A8A.toInt(), bit = 0x40,
                    label = "GAME A", labelAbove = false, labelColor = 0xFF2A2A2A.toInt(), labelSize = 22f),
                Control(Kind.BUTTON, 1470f, 235f, 26f, color = 0xFF202020.toInt(), base = 0xFF8A8A8A.toInt(), bit = 0x80,
                    label = "GAME B", labelColor = 0xFF2A2A2A.toInt(), labelSize = 22f),
                Control(Kind.BUTTON, 1300f, 120f, 26f, color = 0xFF202020.toInt(), base = 0xFF8A8A8A.toInt(), bit = 0x100,
                    label = "TIME", labelColor = 0xFF2A2A2A.toInt(), labelSize = 22f),
            ),
            drawBody = { c, p, s ->
                p.color = 0xFFF4F4F0.toInt(); c.drawRoundRect(10f, 10f, 1590f, 890f, 50f, 50f, p)
                p.shader = LinearGradient(0f, 40f, 0f, 860f, intArrayOf(0xFFDADCDC.toInt(), 0xFFC4C6C8.toInt(), 0xFFD6D8D8.toInt()), null, Shader.TileMode.CLAMP)
                c.drawRoundRect(40f, 40f, 1560f, 860f, 30f, 30f, p); p.shader = null
                s.color = 0xFF9A9C9E.toInt(); s.strokeWidth = 3f; c.drawRoundRect(40f, 40f, 1560f, 860f, 30f, 30f, s)
                // the orange line round the screen
                s.color = 0xFFE8862C.toInt(); s.strokeWidth = 6f; c.drawRoundRect(410f, 140f, 1190f, 700f, 20f, 20f, s)
                p.color = 0xFFE8862C.toInt(); c.drawRect(500f, 760f, 1100f, 770f, p)
            },
        )

        /** Electronic Battleship, drawn from a photo of the 1982 console (no maker's name): the black
         *  case with its lid up - the target grid in the lid between two blue instrument panels - the
         *  red explosion window over the key deck, the number row 1-10 with CM (yellow) and the letter
         *  row A-J with CLE (blue), the red FIRE key, the white LOAD / GO slide, and the ocean grid
         *  with the grey ships in the tray. The PLAYER switch (option 1) hands the keys to the other
         *  console. The game itself is played with the pegs and grids of the real board: note your own
         *  ships and shots on paper. */
        private fun battleship(): HhSkin {
            val black = 0xFF16181A.toInt()
            fun key(x: Float, y: Float, bit: Int, label: String, color: Int = black, ink: Int = Color.WHITE, w: Float = 70f) =
                Control(Kind.BUTTON, x, y, 32f, color = color, bit = 1 shl bit, bw = w, bh = 70f, face = label,
                    faceColor = ink, faceSize = 28f, shine = false)
            val letters = "ABCDEFGHIJ"
            val ctl = ArrayList<Control>()
            for (i in 0 until 10) {
                val x = 205f + i * 76f
                ctl += key(x, 960f, i, (i + 1).toString())
                ctl += key(x, 1060f, 10 + i, letters[i].toString())
            }
            ctl += key(118f, 960f, 22, "CM", 0xFFE8C42A.toInt(), 0xFF1A1A1A.toInt(), 76f)
            ctl += key(118f, 1060f, 21, "CLE", 0xFF6AA8E0.toInt(), 0xFF1A1A1A.toInt(), 76f)
            ctl += Control(Kind.BUTTON, 150f, 830f, 52f, color = 0xFFD8302A.toInt(), base = 0xFF2A2A2A.toInt(), bit = 1 shl 20,
                label = "FIRE", labelAbove = true, labelColor = 0xFFE8E8E8.toInt(), labelSize = 26f)
            ctl += Control(Kind.SWITCH, 840f, 830f, 30f, color = 0xFFF0EEE6.toInt(), option = 2,
                positions = listOf("LOAD", "GO"), initial = 0, labelColor = 0xFFE8E8E8.toInt(), labelSize = 22f)
            ctl += Control(Kind.SWITCH, 500f, 1505f, 26f, color = 0xFF9AA2AA.toInt(), option = 1,
                positions = listOf("PLAYER 1", "PLAYER 2"), initial = 0, labelColor = 0xFFB8C0C8.toInt(), labelSize = 20f)
            return HhSkin(
                1000f, 1640f, 0xFF0E1012.toInt(),
                screen = RectF(), bezel = 0, bezelPad = 0f,
                menu = PointF(920f, 1590f),
                controls = ctl,
                leds = listOf(Led(LedKind.ROUND, 0, 0, 500f, 752f, 12f, 0xFFFF5A2A.toInt())),
                overlay = { c, p, on ->
                    // the explosion window lights up red round the ship's silhouette
                    if (on(0, 0)) { p.color = 0x88FF3A1A.toInt(); c.drawRoundRect(330f, 730f, 670f, 880f, 10f, 10f, p) }
                    p.color = 0xFFDADCDC.toInt()
                    val ship = Path().apply { moveTo(370f, 860f); lineTo(630f, 860f); lineTo(610f, 840f); lineTo(560f, 840f); lineTo(550f, 815f)
                        lineTo(530f, 815f); lineTo(520f, 790f); lineTo(505f, 790f); lineTo(495f, 822f); lineTo(450f, 822f); lineTo(440f, 838f); lineTo(380f, 840f); close() }
                    c.drawPath(ship, p)
                    false
                },
                drawBody = { c, p, s ->
                    // the lid: dark frame, the two blue instrument panels and the target grid
                    p.color = 0xFF2A2C30.toInt(); c.drawRoundRect(30f, 30f, 970f, 690f, 24f, 24f, p)
                    p.color = 0xFF1A1C1E.toInt(); c.drawRoundRect(60f, 60f, 940f, 660f, 14f, 14f, p)
                    for (sx in listOf(80f, 770f)) {
                        p.color = 0xFF3A8CC8.toInt(); c.drawRoundRect(sx, 90f, sx + 150f, 630f, 8f, 8f, p)
                        p.color = 0xFF1E2E44.toInt()
                        c.drawCircle(sx + 42f, 140f, 30f, p); c.drawCircle(sx + 108f, 140f, 30f, p)
                        for (r in 0 until 6) c.drawRoundRect(sx + 18f, 200f + r * 70f, sx + 132f, 240f + r * 70f, 5f, 5f, p)
                        p.color = 0xFFE89A2A.toInt(); for (r in 0 until 6) c.drawRect(sx + 28f, 212f + r * 70f, sx + 70f, 228f + r * 70f, p)
                    }
                    p.color = 0xFF1E8A8A.toInt(); c.drawRect(250f, 80f, 750f, 640f, p)
                    p.color = 0xFF0E4A4A.toInt()
                    for (r in 0 until 10) for (col in 0 until 10) c.drawCircle(300f + col * 46f, 150f + r * 50f, 9f, p)
                    val t = Paint(Paint.ANTI_ALIAS_FLAG).apply { textAlign = Paint.Align.CENTER; typeface = Typeface.DEFAULT_BOLD; color = 0xFF9AE0E0.toInt(); textSize = 24f }
                    for (i in 0 until 10) { c.drawText((i + 1).toString(), 300f + i * 46f, 112f, t); c.drawText("ABCDEFGHIJ"[i].toString(), 268f, 158f + i * 50f, t) }
                    // the console
                    p.color = 0xFF222428.toInt(); c.drawRoundRect(30f, 700f, 970f, 1130f, 18f, 18f, p)
                    p.color = 0xFF8A8E94.toInt(); c.drawRoundRect(320f, 720f, 680f, 890f, 12f, 12f, p)
                    p.color = 0xFF3A0A0A.toInt(); c.drawRoundRect(330f, 730f, 670f, 880f, 10f, 10f, p)
                    p.color = 0xFF0C0C0E.toInt(); c.drawRoundRect(60f, 915f, 940f, 1105f, 10f, 10f, p)
                    // the ocean tray with the fleet
                    p.color = 0xFF2A2C30.toInt(); c.drawRoundRect(30f, 1150f, 970f, 1560f, 24f, 24f, p)
                    p.color = 0xFF1E8A8A.toInt(); c.drawRect(200f, 1170f, 800f, 1460f, p)
                    p.color = 0xFF0E4A4A.toInt()
                    for (r in 0 until 10) for (col in 0 until 10) c.drawCircle(228f + col * 60f, 1186f + r * 29f, 6f, p)
                    p.color = 0xFFB8BCC0.toInt()
                    c.drawRoundRect(270f, 1210f, 300f, 1360f, 14f, 14f, p); c.drawRoundRect(410f, 1220f, 446f, 1420f, 16f, 16f, p)
                    c.drawRoundRect(545f, 1190f, 573f, 1290f, 13f, 13f, p); c.drawRoundRect(630f, 1260f, 658f, 1370f, 13f, 13f, p)
                    c.drawRoundRect(720f, 1215f, 746f, 1285f, 12f, 12f, p)
                    p.color = 0xFF16181A.toInt(); for (i in 0 until 6) for (j in 0 until 3) c.drawCircle(80f + i * 20f, 1480f + j * 20f, 5f, p)
                },
            )
        }

        /** Brick Game 96-in-1, drawn from a photo (no maker's name): the grey tall-brick case, the screen
         *  in a yellow line with the columns of little grey blocks either side of it, START / PAUSE,
         *  ON / OFF and MUTE in a row of small yellow keys, then LEFT, RIGHT and DOWN (with their menu
         *  jobs: level, speed, mode) and the big ROTATE key. Frame: 671 x 960. */
        private fun brickGame(): HhSkin {
            val key = 0xFFF2C81E.toInt(); val ring = 0xFF9A7A10.toInt(); val ink = 0xFF3A3A3A.toInt()
            return HhSkin(
                1000f, 1800f, 0xFF262420.toInt(),
                screen = RectF(240f, 150f, 760f, 894f), bezel = 0xFFB4B8B8.toInt(), bezelPad = 14f,
                menu = PointF(500f, 1730f),
                controls = listOf(
                    Control(Kind.BUTTON, 300f, 1110f, 26f, color = key, base = ring, bit = 0x20,
                        label = "START / PAUSE", labelColor = ink, labelSize = 24f),
                    Control(Kind.BUTTON, 500f, 1110f, 26f, color = key, base = ring, bit = 0x80,
                        label = "ON / OFF", labelColor = ink, labelSize = 24f),
                    Control(Kind.BUTTON, 700f, 1110f, 26f, color = key, base = ring, bit = 0x40,
                        label = "MUTE", labelColor = ink, labelSize = 24f),
                    Control(Kind.BUTTON, 180f, 1340f, 62f, color = key, base = ring, bit = 0x04,
                        label = "LEFT  LEVEL", labelColor = ink, labelSize = 22f),
                    Control(Kind.BUTTON, 420f, 1300f, 62f, color = key, base = ring, bit = 0x08,
                        label = "RIGHT  SPEED", labelColor = ink, labelSize = 22f),
                    Control(Kind.BUTTON, 300f, 1490f, 62f, color = key, base = ring, bit = 0x02,
                        label = "DOWN  MODE", labelColor = ink, labelSize = 22f),
                    Control(Kind.BUTTON, 770f, 1380f, 92f, color = key, base = ring, bit = 0x01,
                        label = "ROTATE", labelColor = ink, labelSize = 26f),
                ),
                drawBody = { c, p, s ->
                    // the wide top half round the screen, then the narrower rounded lower half
                    val body = Path().apply {
                        addRoundRect(RectF(40f, 30f, 960f, 1010f), 70f, 70f, Path.Direction.CW)
                        addRoundRect(RectF(80f, 900f, 920f, 1780f), floatArrayOf(40f, 40f, 40f, 40f, 170f, 170f, 170f, 170f), Path.Direction.CW)
                    }
                    p.shader = LinearGradient(0f, 30f, 0f, 1780f, intArrayOf(0xFFC8CACA.toInt(), 0xFFB2B4B4.toInt()), null, Shader.TileMode.CLAMP)
                    c.drawPath(body, p); p.shader = null
                    s.color = 0xFF8A8C8C.toInt(); s.strokeWidth = 4f; c.drawPath(body, s)
                    // the yellow line round the screen
                    s.color = 0xFFE8B81E.toInt(); s.strokeWidth = 6f; c.drawRoundRect(200f, 110f, 800f, 935f, 10f, 10f, s)
                    // little grey blocks in columns beside the screen
                    p.color = 0xFF8E9292.toInt()
                    for (side in listOf(84f, 856f)) for (col in 0 until 2) for (r in 0 until 4) for (g in 0 until 3) {
                        val x = side + col * 32f; val y = 140f + g * 290f + r * 34f
                        c.drawRoundRect(x, y, x + 26f, y + 26f, 4f, 4f, p)
                    }
                    p.color = 0xFF9A9C9C.toInt(); for (i in 0 until 5) for (j in 0 until 3) c.drawCircle(650f + i * 24f, 1640f + j * 24f, 6f, p)
                },
            )
        }

        /** Bassmate Computer (1984): a clamshell. The lid holds the lure screen, its row tags and
         *  pictures of the lures; the base the conditions screen with its eight keys, COMPUTE,
         *  and the ALARM / ACL pinholes. The LCDs are printed in red and teal bands with the
         *  choices; a lit segment darkens its box. Frame: 960 x 1263, the lid's screen in the
         *  top 627 rows. */
        private fun bassmate(): HhSkin {
            val fw = 960f; val split = 627f; val fh = 1263f
            val top = RectF(300f, 225f, 840f, 225f + 540f * split / fw)
            val bot = RectF(300f, 1215f, 840f, 1215f + 540f * (fh - split) / fw)
            val sx = 540f / fw
            // source rows and columns of the boxes (see the SVGs)
            val topRows = floatArrayOf(40f, 108f, 177f, 246f, 315f, 384f, 453f, 522f)
            val botRows = floatArrayOf(665f, 734f, 803f, 872f, 941f, 1010f, 1079f, 1148f)
            val topCols = floatArrayOf(47f, 223f, 398f, 573f, 748f)
            val botCols = floatArrayOf(60f, 234f, 406f, 579f, 751f)
            fun ty(r: Int) = top.top + topRows[r] * sx
            fun by(r: Int) = bot.top + (botRows[r] - split) * sx
            val rowH = 65f * sx
            val red = 0xFFB9584A.toInt(); val teal = 0xFF3F8580.toInt(); val olive = 0xFF8A8446.toInt()
            val topText = listOf(
                listOf("LIZD", "WORM", "JIG", "SPOON", "GRUB"),
                listOf("CHUGR", "MINNW", "BUZZ", "CrSHL", "CrMED"),
                listOf("CrDEP", "SPIN"),
                listOf("1/8", "1/4", "3/8", "1/2", "1"),
                listOf("SILVR", "GOLD", "FLUOR"), listOf("LITE", "MED", "DARK"),
                listOf("LARGE", "MED", "SMALL"), listOf("SLOW", "MOD", "JERKY"))
            val topBand = intArrayOf(red, red, red, teal, red, teal, red, teal)
            val botText = listOf(
                listOf("SPRG", "SUM", "FALL", "WNTR"), listOf("35-49", "50-64", "65-79", "80+"),
                listOf("1-6", "7-15", "16-30", "30+"), listOf("EARLY", "DKmid", "CLmid", "LATE"),
                listOf("CHANL", "COVE", "LAKE", "INLET", "BKWTR"), listOf("TIMBR", "ROCKS", "GRASS", "NONE"),
                listOf("MUDDY", "MURKY", "CLEAR"), listOf("CALM", "MOD", "STRG"))
            val keyY = FloatArray(8) { by(it) + rowH / 2 }
            fun key(r: Int, bit: Int) = Control(Kind.BUTTON, 888f + (if (r % 2 == 0) 0f else 22f), keyY[r], 0f,
                color = 0xFFC9C9C4.toInt(), base = 0xFF6E6E6A.toInt(), bit = bit, bw = 60f, bh = 30f)
            val tp = Paint(Paint.ANTI_ALIAS_FLAG).apply { typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD) }
            fun tag(c: Canvas, p: Paint, x0: Float, y0: Float, x1: Float, y1: Float, fill: Int, ink: Int, label: String, size: Float, pointRight: Boolean = true) {
                val path = Path().apply {
                    moveTo(x0, y0); lineTo(x1 - (if (pointRight) (y1 - y0) / 2 else 0f), y0); lineTo(x1, (y0 + y1) / 2)
                    lineTo(x1 - (if (pointRight) (y1 - y0) / 2 else 0f), y1); lineTo(x0, y1); close()
                }
                p.color = fill; c.drawPath(path, p)
                tp.color = ink; tp.textSize = size; tp.textAlign = Paint.Align.LEFT
                c.drawText(label, x0 + 12f, (y0 + y1) / 2 + size * 0.36f, tp)
            }
            fun lcd(c: Canvas, p: Paint, area: RectF, rows: FloatArray, cols: FloatArray, srcTop: Float, texts: List<List<String>>, bands: IntArray, extra: (Canvas) -> Unit) {
                p.color = 0xFF151512.toInt(); c.drawRoundRect(area.left - 18f, area.top - 18f, area.right + 18f, area.bottom + 18f, 14f, 14f, p)
                p.color = 0xFF4E5040.toInt(); c.drawRect(area, p)
                for (r in 0 until 8) {
                    val y0 = area.top + (rows[r] - srcTop) * sx
                    val n = texts[r].size
                    val x1 = area.left + (cols[n - 1] + 172f) * sx
                    p.color = bands[r]; c.drawRect(area.left + cols[0] * sx - 2f, y0, x1, y0 + rowH, p)
                    tp.textAlign = Paint.Align.CENTER; tp.textSize = rowH * 0.5f
                    tp.color = 0xFFF2DCCB.toInt().let { if (bands[r] == teal) 0xFFD2ECE6.toInt() else it }
                    for ((k, t) in texts[r].withIndex())
                        c.drawText(t, area.left + (cols[k] + 86f) * sx, y0 + rowH * 0.68f, tp)
                }
                extra(c)
                // glass sheen
                p.shader = LinearGradient(0f, area.top, 0f, area.bottom, 0x18FFFFFF, 0x00FFFFFF, Shader.TileMode.CLAMP)
                c.drawRect(area, p); p.shader = null
            }
            fun lure(c: Canvas, p: Paint, s: Paint, x: Float, y: Float, w: Float, kind: Int) {
                // simple line drawings: 0 plug with a lip, 1 spoon, 2 worm, 3 skirted jig/spinner
                s.color = 0xFF2A2A2A.toInt(); s.strokeWidth = 3f
                p.color = 0xFFEDEDE8.toInt()
                when (kind) {
                    0 -> { c.drawOval(x, y - w * 0.13f, x + w * 0.8f, y + w * 0.13f, p); c.drawOval(x, y - w * 0.13f, x + w * 0.8f, y + w * 0.13f, s)
                           c.drawLine(x, y, x - w * 0.15f, y + w * 0.12f, s); c.drawCircle(x + w * 0.12f, y - w * 0.03f, w * 0.03f, s)
                           c.drawLine(x + w * 0.35f, y + w * 0.13f, x + w * 0.35f, y + w * 0.24f, s); c.drawLine(x + w * 0.65f, y + w * 0.12f, x + w * 0.65f, y + w * 0.24f, s)
                           c.drawLine(x + w * 0.8f, y, x + w, y, s) }
                    1 -> { c.drawOval(x + w * 0.3f, y - w * 0.12f, x + w * 0.75f, y + w * 0.12f, p); c.drawOval(x + w * 0.3f, y - w * 0.12f, x + w * 0.75f, y + w * 0.12f, s)
                           c.drawLine(x, y, x + w * 0.3f, y, s); c.drawLine(x + w * 0.75f, y, x + w, y + w * 0.1f, s) }
                    2 -> { val path = Path().apply { moveTo(x, y); cubicTo(x + w * 0.3f, y - w * 0.2f, x + w * 0.6f, y + w * 0.2f, x + w, y - w * 0.05f) }
                           s.strokeWidth = w * 0.06f; s.color = 0xFFDCDCD6.toInt(); c.drawPath(path, s)
                           s.strokeWidth = 2f; s.color = 0xFF2A2A2A.toInt(); c.drawPath(path, s) }
                    else -> { c.drawCircle(x + w * 0.2f, y, w * 0.08f, p); c.drawCircle(x + w * 0.2f, y, w * 0.08f, s)
                              for (k in 0 until 6) c.drawLine(x + w * 0.28f, y, x + w * (0.75f + k * 0.04f), y - w * 0.12f + k * w * 0.05f, s)
                              c.drawLine(x, y - w * 0.1f, x + w * 0.2f, y, s) }
                }
            }
            return HhSkin(
                1000f, 2000f, 0xFF0E0E0E.toInt(),
                screen = RectF(top), bezel = 0, bezelPad = 0f,
                menu = PointF(500f, 1965f),
                parts = listOf(ScreenPart(0f, split / fh, top), ScreenPart(split / fh, 1f, bot)),
                controls = listOf(
                    key(0, 0x10), key(1, 0x20), key(2, 0x40), key(3, 0x80),
                    key(4, 0x100), key(5, 0x200), key(6, 0x400), key(7, 0x800),
                    Control(Kind.BUTTON, 200f, 1120f, 40f, color = 0xFF1A1A1A.toInt(), base = 0xFF8C8C86.toInt(), bit = 0x1000),
                    Control(Kind.BUTTON, 815f, 1880f, 12f, color = 0xFF2A2A2A.toInt(), base = 0xFF8A7A50.toInt(), bit = 0x4000,
                        label = "ACL", labelColor = 0xFF222222.toInt(), labelSize = 22f),
                    Control(Kind.BUTTON, 880f, 1880f, 12f, color = 0xFF2A2A2A.toInt(), base = 0xFF8A7A50.toInt(), bit = 0x2000,
                        label = "ALARM", labelColor = 0xFF222222.toInt(), labelSize = 22f),
                ),
                drawBody = { c, p, s ->
                    // the black clamshell, lid above the base
                    p.color = 0xFF1C1C1E.toInt()
                    c.drawRoundRect(20f, 20f, 980f, 975f, 40f, 40f, p)
                    c.drawRoundRect(20f, 1000f, 980f, 1980f, 40f, 40f, p)
                    // hinge
                    p.color = 0xFF2A2A2C.toInt(); c.drawRect(120f, 960f, 880f, 1015f, p)
                    p.color = 0xFFD8D8D8.toInt(); for (k in 0 until 40) c.drawRect(300f + k * 10f, 972f, 305f + k * 10f, 1003f, p)
                    // lid plate: brushed silver panel inside a cream frame
                    p.color = 0xFFE9E4D2.toInt(); c.drawRoundRect(45f, 45f, 955f, 945f, 22f, 22f, p)
                    p.shader = LinearGradient(0f, 60f, 940f, 900f, intArrayOf(0xFFCFCFCB.toInt(), 0xFFEDEDEA.toInt(), 0xFFC4C4C0.toInt()), null, Shader.TileMode.MIRROR)
                    c.drawRoundRect(70f, 70f, 930f, 920f, 10f, 10f, p); p.shader = null
                    // lure pictures with their names, around the screen
                    tp.textAlign = Paint.Align.CENTER; tp.textSize = 22f; tp.color = 0xFF2C6FD0.toInt()
                    val pics = listOf(Triple(320f, 625f, 2) to "WORM", Triple(520f, 625f, 3) to "LIZARD", Triple(720f, 625f, 0) to "MINNOW",
                        Triple(110f, 95f, 3) to "JIG", Triple(330f, 95f, 3) to "GRUB", Triple(550f, 95f, 1) to "SPOON", Triple(760f, 95f, 0) to "CHUGGER")
                    for ((t, name) in pics) { lure(c, p, s, t.first, t.second + 45f, 140f, t.third); c.drawText(name, t.first + 70f, t.second + 10f, tp) }
                    // the lid's row tags, lined up with the screen's rows
                    tag(c, p, 75f, ty(0) + 2f, 282f, ty(2) + rowH, 0xFF2A78D6.toInt(), Color.WHITE, "BODY TYPE", 24f)
                    val lidTags = listOf("WT. SINKER", "METAL COLOR", "BASE COLOR", "SIZE BAIT", "RETRIEVE")
                    for ((k, t) in lidTags.withIndex()) {
                        val dark = k % 2 == 0
                        tag(c, p, 75f, ty(3 + k) + 3f, 282f, ty(3 + k) + rowH - 3f, if (dark) 0xFF151515.toInt() else Color.WHITE, if (dark) Color.WHITE else 0xFF151515.toInt(), t, 21f)
                    }
                    // the red "use this lure" arrow under the tags
                    p.color = 0xFFD9312A.toInt()
                    c.drawPath(Path().apply { moveTo(85f, ty(7) + rowH + 36f); lineTo(195f, ty(7) + rowH + 14f); lineTo(305f, ty(7) + rowH + 36f); close() }, p)
                    c.drawRoundRect(85f, ty(7) + rowH + 40f, 305f, ty(7) + rowH + 110f, 8f, 8f, p)
                    tp.color = Color.WHITE; tp.textSize = 24f
                    c.drawText("USE THIS", 195f, ty(7) + rowH + 70f, tp); c.drawText("LURE", 195f, ty(7) + rowH + 98f, tp)
                    // crankbait column on the right of the lid
                    tp.textSize = 20f; tp.color = 0xFF2C6FD0.toInt()
                    c.drawText("CRANKBAIT", 500f, 760f, tp)
                    for ((k, n) in listOf("SHALLOW", "MIDWATER", "DEEP").withIndex()) {
                        c.drawText(n, 220f + k * 280f, 795f, tp); lure(c, p, s, 160f + k * 280f, 850f, 130f, 0)
                    }

                    lcd(c, p, top, topRows, topCols, 0f, topText, topBand) { cc ->
                        // CHANGE LOCATION across the last three boxes of row 2, and the clock's olive window
                        val y0 = ty(2)
                        p.color = olive; cc.drawRect(top.left + 398f * sx, y0, top.left + 921f * sx, y0 + rowH, p)
                        tp.color = 0xFFF4E8B0.toInt(); tp.textSize = rowH * 0.5f; tp.textAlign = Paint.Align.CENTER
                        cc.drawText("CHANGE LOCATION", top.left + 660f * sx, y0 + rowH * 0.68f, tp)
                        p.color = 0xFF6F6C3C.toInt(); cc.drawRect(top.left + 585f * sx, ty(4), top.left + 921f * sx, ty(7) + rowH, p)
                    }
                    // base plate
                    p.color = 0xFFE9E4D2.toInt(); c.drawRoundRect(45f, 1035f, 955f, 1945f, 22f, 22f, p)
                    // the keys' black and white stripes fanning out to the right edge
                    for (r in 0 until 8) {
                        p.color = if (r % 2 == 0) 0xFF151515.toInt() else Color.WHITE
                        val y0 = by(r); val y1 = y0 + rowH
                        c.drawPath(Path().apply {
                            moveTo(bot.right + 18f, y0 + 4f); lineTo(930f, y0 - 2f); lineTo(950f, y0 - 2f)
                            lineTo(950f, y1 + 2f); lineTo(930f, y1 + 2f); lineTo(bot.right + 18f, y1 - 4f); close()
                        }, p)
                    }
                    // condition tags
                    val conds = listOf("SEASON", "WTR. TEMP F", "WTR. DEPTH (FT)", "TIME OF DAY", "STRUCTURE", "COVER", "WTR. CLARITY", "WIND")
                    for ((k, t) in conds.withIndex()) {
                        val dark = k % 2 == 0
                        tag(c, p, 75f, by(k) + 3f, 282f, by(k) + rowH - 3f, if (dark) 0xFF151515.toInt() else Color.WHITE, if (dark) Color.WHITE else 0xFF151515.toInt(), t, 20f)
                    }
                    // COMPUTE: the round key's dish and its red arrow tag
                    p.color = 0xFFD4CFBC.toInt(); c.drawCircle(200f, 1120f, 58f, p)
                    p.color = 0xFFD9312A.toInt()
                    c.drawPath(Path().apply { moveTo(270f, 1120f); lineTo(300f, 1095f); lineTo(520f, 1095f); lineTo(520f, 1145f); lineTo(300f, 1145f); close() }, p)
                    tp.color = Color.WHITE; tp.textSize = 26f; tp.textAlign = Paint.Align.CENTER
                    c.drawText("COMPUTE", 410f, 1129f, tp)
                    // ENTER CONDITIONS arrow under the tags
                    val ey = by(7) + rowH + 20f
                    p.color = 0xFFD9312A.toInt()
                    c.drawPath(Path().apply { moveTo(85f, ey + 24f); lineTo(195f, ey); lineTo(305f, ey + 24f); close() }, p)
                    c.drawRoundRect(85f, ey + 28f, 305f, ey + 100f, 8f, 8f, p)
                    tp.color = Color.WHITE; tp.textSize = 24f
                    c.drawText("ENTER", 195f, ey + 58f, tp); c.drawText("CONDITIONS", 195f, ey + 88f, tp)
                    lcd(c, p, bot, botRows, botCols, split, botText, intArrayOf(red, teal, red, teal, red, teal, red, teal)) {}
                },
            )
        }

        /** Mattel Auto Race (1976), from a photo: the grey case with a blank black badge, the black
         *  track with white lines down the right side holding the LED window (score on top, the cars as
         *  red bars in three lanes), the GEAR 1-4 slide and the START / RESET slide beside the coloured
         *  labels, the speaker grille, and the car-shaped steering slide at the foot of the track. */
        private fun autoRace(): HhSkin {
            fun lx(x: Float) = 560f + (x - 16f) * 35f
            fun ly(y: Float) = 250f + (y - 5.8f) * 30f
            val cars = (0 until 7).flatMap { k ->
                val y = ly(12.5f + 3.2f * k)
                listOf(2 to 17.5f, 5 to 20f, 6 to 22.5f).map { (col, x) -> Led(LedKind.BAR, 6 - k, col, lx(x), y, 22f, 0xFFFF1A26.toInt()) }
            }
            return HhSkin(
                900f, 1500f, 0xFF2A2626.toInt(),
                screen = RectF(), bezel = 0, bezelPad = 0f,
                menu = PointF(450f, 1465f),
                controls = listOf(
                    Control(Kind.SWITCH, 330f, 560f, 40f, color = 0xFF2A2A2A.toInt(), option = 0, vertical = true,
                        positions = listOf("", "", "", ""), initial = 3,
                        sets = listOf(listOf(0 to 3), listOf(0 to 2), listOf(0 to 1), listOf(0 to 0))),
                    Control(Kind.SWITCH, 330f, 900f, 40f, color = 0xFF2A2A2A.toInt(), option = 2, vertical = true,
                        positions = listOf("", ""), initial = 0, sets = listOf(listOf(2 to 0), listOf(2 to 1))),
                    Control(Kind.SWITCH, lx(20f), 1310f, 60f, color = 0xFFC8C8C4.toInt(), option = 1,
                        positions = listOf("", "", ""), initial = 1, labelColor = 0xFFE0E0E0.toInt()),
                ),
                leds = cars + listOf(
                    Led(LedKind.DIGIT, 7, 0, lx(18.9f), ly(7.75f), 66f, 0xFFFF1A26.toInt()),
                    Led(LedKind.DIGIT, 8, 0, lx(21.1f), ly(7.75f), 66f, 0xFFFF1A26.toInt()),
                ),
                drawBody = { c, p, s ->
                    p.color = 0xFFA8A8A4.toInt(); c.drawRoundRect(40f, 30f, 870f, 1440f, 40f, 40f, p)
                    p.color = 0xFFCDCDC8.toInt(); c.drawRoundRect(50f, 38f, 860f, 1428f, 36f, 36f, p)
                    // blank badge
                    p.color = 0xFF141414.toInt(); c.drawRoundRect(90f, 80f, 470f, 190f, 14f, 14f, p)
                    // the track: black with white lines
                    val track = Path().apply { moveTo(500f, 70f); lineTo(830f, 70f); lineTo(830f, 1410f); lineTo(560f, 1410f); lineTo(500f, 1300f); close() }
                    p.color = 0xFF111111.toInt(); c.drawPath(track, p)
                    s.color = 0xFFE8E8E8.toInt(); s.strokeWidth = 4f
                    for (i in 1 until 6) { val x = 500f + i * 55f; c.drawLine(x, 80f, x, 200f, s); c.drawLine(x, 1200f, x, 1400f, s) }
                    // the display well and window
                    p.color = 0xFFB8B8B4.toInt(); c.drawRoundRect(lx(15.4f), ly(5.2f), lx(24.6f), ly(35.2f), 30f, 30f, p)
                    p.color = 0xFF180606.toInt(); c.drawRoundRect(lx(16f), ly(5.8f), lx(24f), ly(34.5f), 12f, 12f, p)
                    s.color = 0xFF8A8A8A.toInt(); s.strokeWidth = 4f
                    c.drawLine(lx(18.69f), ly(9.7f), lx(18.69f), ly(33.7f), s); c.drawLine(lx(21.31f), ly(9.7f), lx(21.31f), ly(33.7f), s)
                    p.color = 0xFFE8E8E8.toInt(); c.drawRect(lx(16f), ly(9.7f), lx(24f), ly(9.9f), p)
                    // the steering slot
                    p.color = 0xFF050505.toInt(); c.drawRoundRect(lx(20f) - 190f, 1290f, lx(20f) + 190f, 1330f, 16f, 16f, p)
                    // the label strip beside the slides
                    p.color = 0xFF141414.toInt(); c.drawRoundRect(170f, 380f, 280f, 990f, 10f, 10f, p)
                    val t = Paint(Paint.ANTI_ALIAS_FLAG).apply { textAlign = Paint.Align.CENTER; typeface = Typeface.DEFAULT_BOLD; textSize = 26f; color = 0xFFEDEDED.toInt() }
                    c.drawText("GEAR", 225f, 425f, t)
                    val gearCol = intArrayOf(0xFFF2D21E.toInt(), 0xFFF2A21E.toInt(), 0xFFF2761E.toInt(), 0xFFE83C1E.toInt())
                    for (i in 0 until 4) {
                        val y = 560f - 120f + i * 80f
                        p.color = gearCol[i]; c.drawRoundRect(185f, y - 30f, 265f, y + 30f, 6f, 6f, p)
                        t.color = 0xFF141414.toInt(); t.textSize = 38f; c.drawText("${4 - i}", 220f, y + 14f, t)
                        p.color = 0xFF141414.toInt(); c.drawCircle(252f, y, 5f, p)
                    }
                    // chequered flags
                    p.color = 0xFFEDEDED.toInt()
                    for (i in 0 until 4) for (j in 0 until 3) if ((i + j) % 2 == 0) c.drawRect(195f + i * 14f, 760f + j * 14f, 209f + i * 14f, 774f + j * 14f, p)
                    for ((y, label) in listOf(880f to "START", 920f to "RESET")) {
                        p.color = 0xFFE8501E.toInt(); c.drawRoundRect(180f, y - 18f, 270f, y + 18f, 6f, 6f, p)
                        t.color = 0xFF141414.toInt(); t.textSize = 24f; c.drawText(label, 225f, y + 8f, t)
                    }
                    // the slide wells
                    p.color = 0xFFB4B4B0.toInt(); c.drawRoundRect(295f, 380f, 365f, 990f, 14f, 14f, p)
                    // speaker grille
                    p.color = 0xFFB0B0AC.toInt()
                    for (i in 0 until 6) c.drawRoundRect(120f, 1080f + i * 50f, 470f - i * 6f, 1106f + i * 50f, 6f, 6f, p)
                },
            )
        }

        // ---- placeholders until photos: plain cases around the screen and the game's controls ----

        /** Bandai Burger Time (1983): tall VFD tabletop, joystick and two buttons. */
        /** Bandai Pengo (1983), from a photo, without the names or the characters: the square white case,
         *  the wide VFD in a black window framed by pale-blue ice floes, ribbed vents top right and bottom
         *  right, and the grey control strip: the blue START / ATTACK key, the POWER and SOUND slides (drawn
         *  at ON) and the blue-knobbed stick in its square frame with the four arrow marks. */
        private fun pengoTabletop(): HhSkin {
            val blue = 0xFF2F5FB0.toInt()
            return HhSkin(
                1000f, 1000f, 0xFF16181C.toInt(),
                screen = RectF(110f, 250f, 640f, 460f), bezel = 0xFF0A0A0C.toInt(), bezelPad = 8f,
                menu = PointF(500f, 965f),
                controls = listOf(
                    Control(Kind.BUTTON, 200f, 780f, 50f, color = blue, base = 0xFF1C3A70.toInt(), bit = 1 shl 4, bw = 104f, bh = 104f,
                        label = "START", labelAbove = true, labelColor = 0xFF2A2A2A.toInt(), labelSize = 26f),
                    Control(Kind.STICK, 790f, 780f, 90f, color = blue, base = 0xFFCFD2D6.toInt(), arrows = false, eightWay = false),
                ),
                drawBody = { c, p, s ->
                    p.color = 0x66000000; c.drawRoundRect(48f, 58f, 968f, 948f, 30f, 30f, p)
                    p.shader = LinearGradient(0f, 40f, 0f, 940f, 0xFFF6F6F4.toInt(), 0xFFE2E2DE.toInt(), Shader.TileMode.CLAMP)
                    c.drawRoundRect(40f, 40f, 960f, 940f, 30f, 30f, p); p.shader = null
                    s.color = 0xFFCACAC6.toInt(); s.strokeWidth = 3f
                    c.drawRoundRect(40f, 40f, 960f, 940f, 30f, 30f, s)
                    c.drawLine(40f, 90f, 960f, 90f, s)
                    // vents
                    for (i in 0 until 5) { c.drawLine(700f, 130f + i * 20f, 920f, 130f + i * 20f, s); c.drawLine(880f, 760f + i * 22f, 940f, 760f + i * 22f, s) }
                    // the black window and its ice floes
                    p.color = 0xFF14161A.toInt(); c.drawRect(80f, 150f, 670f, 570f, p)
                    p.color = 0xFF2A1E1A.toInt(); c.drawRect(110f, 460f, 640f, 520f, p)
                    val ice = 0xFF8EC6EA.toInt(); val iceHi = 0xFFDDF0FA.toInt()
                    for ((x0, dir) in listOf(80f to 1f, 670f to -1f)) {
                        p.color = ice
                        c.drawPath(Path().apply {
                            moveTo(x0, 300f); lineTo(x0 + dir * 25f, 330f); lineTo(x0 + dir * 15f, 380f); lineTo(x0 + dir * 30f, 420f)
                            lineTo(x0 + dir * 22f, 500f); lineTo(x0, 520f); close()
                        }, p)
                        p.color = iceHi
                        c.drawPath(Path().apply { moveTo(x0, 330f); lineTo(x0 + dir * 12f, 360f); lineTo(x0, 400f); close() }, p)
                    }
                    p.color = ice
                    c.drawPath(Path().apply {
                        moveTo(80f, 520f); lineTo(200f, 505f); lineTo(330f, 525f); lineTo(470f, 500f); lineTo(600f, 520f); lineTo(670f, 505f)
                        lineTo(670f, 570f); lineTo(80f, 570f); close()
                    }, p)
                    p.color = iceHi
                    for (x in listOf(150f, 300f, 450f, 590f)) c.drawRect(x, 540f, x + 60f, 548f, p)
                    // the control strip
                    p.color = 0xFFE9E9E6.toInt(); c.drawRoundRect(60f, 640f, 940f, 900f, 14f, 14f, p)
                    s.color = 0xFFB8B8B4.toInt(); s.strokeWidth = 3f; c.drawRoundRect(60f, 640f, 940f, 900f, 14f, 14f, s)
                    val t = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF2A2A2A.toInt(); textSize = 26f; textAlign = Paint.Align.CENTER
                        typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD) }
                    c.drawText("ATTACK", 200f, 870f, t)
                    for ((x, name) in listOf(360f to "POWER", 500f to "SOUND")) {
                        c.drawText(name, x, 700f, t)
                        p.color = 0xFFF8F8F6.toInt(); c.drawRect(x - 34f, 720f, x + 34f, 850f, p)
                        s.color = 0xFF9A9A96.toInt(); c.drawRect(x - 34f, 720f, x + 34f, 850f, s)
                        p.color = blue; c.drawRoundRect(x - 26f, 728f, x + 4f, 790f, 4f, 4f, p)
                        t.textSize = 20f; t.textAlign = Paint.Align.LEFT
                        c.drawText("ON", x + 10f, 750f, t); c.drawText("OFF", x + 6f, 840f, t)
                        t.textSize = 26f; t.textAlign = Paint.Align.CENTER
                    }
                    c.drawText("ACTION", 790f, 670f, t)
                    s.color = 0xFF2F5FB0.toInt(); s.strokeWidth = 4f; c.drawRect(700f, 690f, 880f, 870f, s)
                    p.color = 0xFF2F5FB0.toInt()
                    for ((dx, dy) in listOf(0f to -1f, 0f to 1f, -1f to 0f, 1f to 0f)) {
                        val cx = 790f + dx * 108f; val cy = 780f + dy * 108f
                        c.drawPath(Path().apply {
                            moveTo(cx + dx * 10f, cy + dy * 10f)
                            lineTo(cx - dx * 6f + dy * 9f, cy - dy * 6f + dx * 9f)
                            lineTo(cx - dx * 6f - dy * 9f, cy - dy * 6f - dx * 9f); close()
                        }, p)
                    }
                },
            )
        }

        private fun burgerTime() = HhSkin(
            1000f, 1320f, 0xFF161A22.toInt(),
            screen = RectF(360f, 80f, 640f, 878f), bezel = 0xFF0A0A0C.toInt(), bezelPad = 14f,
            menu = PointF(500f, 1290f),
            controls = listOf(
                Control(Kind.STICK, 290f, 1080f, 110f, color = 0xFFE23A2A.toInt(), base = 0xFF1C1C1C.toInt(), arrows = true, eightWay = false),
                Control(Kind.BUTTON, 640f, 1110f, 58f, color = 0xFFF2C230.toInt(), bit = 1 shl 4, label = "A", labelColor = Color.WHITE),
                Control(Kind.BUTTON, 800f, 1040f, 58f, color = 0xFF2E7AD8.toInt(), bit = 1 shl 5, label = "B", labelColor = Color.WHITE),
            ),
            drawBody = { c, p, _ ->
                p.color = 0xFFE8E4DA.toInt(); c.drawRoundRect(230f, 30f, 770f, 940f, 40f, 40f, p)
                p.color = 0xFFD23A2E.toInt(); c.drawRoundRect(60f, 900f, 940f, 1250f, 50f, 50f, p)
                p.color = 0xFF2A2A2E.toInt(); c.drawRoundRect(300f, 50f, 700f, 920f, 24f, 24f, p)
            },
        )

        /** Bandai Crazy Climber (1982), from a photo: the tall grey-beige case with black corner caps,
         *  the VFD tower between printed skyscrapers (white outlines on black), a blank name strip, the
         *  black ribbed band, then the L.HAND and R.HAND levers in outlined boxes (UP / DOWN arrows)
         *  either side of the POWER light, the ON / OFF slide and START. */
        /** Chromatronics' wall chime: no display, two bell pushes, the tune switches and the tempo / tone knobs. */
        private fun melodyDoorbell(): HhSkin {
            val wood = 0xFF7A4A26.toInt()
            val brass = 0xFFD8B256.toInt()
            return HhSkin(
                1000f, 1460f, 0xFF1A120C.toInt(),
                screen = RectF(), bezel = 0, bezelPad = 0f,
                menu = PointF(500f, 1425f),
                controls = listOf(
                    Control(Kind.SWITCH, 500f, 560f, 40f, color = brass, option = 0, initial = 0,
                        positions = listOf("A", "B", "C", "D", "E", "F", "G", "H"), label = "TUNE",
                        labelAbove = true, labelColor = 0xFFF4E6C8.toInt(), labelSize = 26f),
                    Control(Kind.SWITCH, 500f, 760f, 40f, color = brass, option = 1, initial = 0,
                        positions = listOf("1", "2", "3"), label = "BANK",
                        labelAbove = true, labelColor = 0xFFF4E6C8.toInt(), labelSize = 26f),
                    Control(Kind.SWITCH, 290f, 950f, 34f, color = brass, option = 2, initial = 1,
                        positions = listOf("SLOW", "", "FAST"), label = "TEMPO",
                        labelAbove = true, labelColor = 0xFFF4E6C8.toInt(), labelSize = 22f),
                    Control(Kind.SWITCH, 710f, 950f, 34f, color = brass, option = 3, initial = 1,
                        positions = listOf("SHORT", "", "LONG"), label = "TONE",
                        labelAbove = true, labelColor = 0xFFF4E6C8.toInt(), labelSize = 22f),
                    Control(Kind.BUTTON, 300f, 1200f, 90f, color = 0xFFF2EEE4.toInt(), base = brass, bit = 1 shl 4,
                        label = "FRONT DOOR", labelAbove = true, labelColor = 0xFFF4E6C8.toInt(), labelSize = 26f),
                    Control(Kind.BUTTON, 700f, 1200f, 90f, color = 0xFFF2EEE4.toInt(), base = brass, bit = 1 shl 5,
                        label = "REAR DOOR", labelAbove = true, labelColor = 0xFFF4E6C8.toInt(), labelSize = 26f),
                ),
                drawBody = { c, p, s ->
                    p.color = 0x66000000; c.drawRoundRect(98f, 58f, 918f, 1088f, 30f, 30f, p)
                    p.shader = LinearGradient(0f, 50f, 0f, 1080f, intArrayOf(0xFF94603A.toInt(), wood, 0xFF573218.toInt()), null, Shader.TileMode.CLAMP)
                    c.drawRoundRect(90f, 50f, 910f, 1080f, 30f, 30f, p); p.shader = null
                    // the brass chime tubes and the grille
                    for (i in 0 until 6) {
                        p.color = brass; c.drawRoundRect(190f + i * 110f, 110f, 250f + i * 110f, 420f - i * 24f, 24f, 24f, p)
                        p.color = 0x55FFFFFF; c.drawRect(204f + i * 110f, 120f, 214f + i * 110f, 400f - i * 24f, p)
                    }
                    s.color = brass; s.strokeWidth = 4f; c.drawRoundRect(130f, 470f, 870f, 1040f, 20f, 20f, s)
                    // the two bell pushes outside
                    p.color = 0xFF2A1C12.toInt()
                    c.drawRoundRect(190f, 1110f, 410f, 1330f, 24f, 24f, p); c.drawRoundRect(590f, 1110f, 810f, 1330f, 24f, 24f, p)
                },
            )
        }

        /**
         * Coleco's tabletop as in the photo: a sea-green cabinet with a deep blue hood over the colour
         * VFD and a striped red / yellow / white marquee, blue side art, and an orange-red control
         * deck with yellow and white stripes along its front: the cream joystick on the left, the
         * OFF / ON slide switch in the middle and the round yellow JUMP button on the right.
         */
        private fun girderClimber(): HhSkin {
            val green = 0xFF7FA79C.toInt()
            val tp = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF2A1A16.toInt(); textSize = 22f; textAlign = Paint.Align.CENTER }
            return HhSkin(
                1000f, 1460f, 0xFF10161A.toInt(),
                screen = RectF(290f, 170f, 710f, 918f), bezel = 0xFF050608.toInt(), bezelPad = 10f,
                menu = PointF(500f, 1425f),
                controls = listOf(
                    Control(Kind.STICK, 270f, 1150f, 100f, color = 0xFFF0E6CC.toInt(), base = 0xFF2A2A2E.toInt(), arrows = true, eightWay = false),
                    Control(Kind.BUTTON, 760f, 1110f, 62f, color = 0xFFF8D860.toInt(), base = 0xFF8A6A18.toInt(), bit = 1 shl 4,
                        label = "JUMP", labelAbove = false, labelColor = Color.WHITE, labelSize = 28f),
                ),
                drawBody = { c, p, s ->
                    // the cabinet
                    p.color = 0x66000000; c.drawRoundRect(88f, 48f, 928f, 1408f, 36f, 36f, p)
                    p.shader = LinearGradient(0f, 40f, 0f, 1400f, intArrayOf(0xFF94BBB0.toInt(), green, 0xFF5E8278.toInt()), null, Shader.TileMode.CLAMP)
                    c.drawRoundRect(80f, 40f, 920f, 1400f, 36f, 36f, p); p.shader = null
                    // blue side panels
                    p.color = 0xFF4CA6E0.toInt()
                    c.drawRoundRect(100f, 150f, 210f, 950f, 16f, 16f, p); c.drawRoundRect(790f, 150f, 900f, 950f, 16f, 16f, p)
                    // the striped marquee over the hood
                    val bands = intArrayOf(0xFFE04030.toInt(), 0xFFF2C440.toInt(), 0xFFF6F2E8.toInt(), 0xFFE04030.toInt())
                    for (i in bands.indices) { p.color = bands[i]; c.drawRect(230f, 62f + i * 22f, 770f, 84f + i * 22f, p) }
                    // the deep blue hood around the screen
                    p.color = 0xFF2C64B8.toInt(); c.drawRoundRect(240f, 150f, 760f, 960f, 20f, 20f, p)
                    p.color = 0xFF1A3C78.toInt(); c.drawRect(260f, 920f, 740f, 960f, p)
                    // the control deck: orange-red with yellow and white stripes along the front
                    p.color = 0xFFE8542C.toInt(); c.drawRoundRect(120f, 1000f, 880f, 1370f, 24f, 24f, p)
                    p.color = 0xFFF2C440.toInt(); c.drawRect(120f, 1270f, 880f, 1292f, p); c.drawRect(120f, 1316f, 880f, 1336f, p)
                    p.color = 0xFFF6F2E8.toInt(); c.drawRect(120f, 1292f, 880f, 1316f, p)
                    s.color = 0xFF3E5A52.toInt(); s.strokeWidth = 4f; c.drawRoundRect(120f, 1000f, 880f, 1370f, 24f, 24f, s)
                    // the OFF / ON slide switch
                    p.color = 0xFF2A1A16.toInt(); c.drawRoundRect(470f, 1040f, 530f, 1064f, 10f, 10f, p)
                    p.color = 0xFF14100E.toInt(); c.drawRoundRect(506f, 1034f, 524f, 1070f, 6f, 6f, p)
                    c.drawText("OFF", 440f, 1060f, tp); c.drawText("ON", 556f, 1060f, tp)
                },
            )
        }

        /**
         * Bandai's FL tabletop as in the photo: a pale grey-blue cabinet, the big screen window
         * between two columns of black louvres with white bracket marks, and the control deck below:
         * the orange POWER and SOUND slide switches and SELECT key along the top, the big orange
         * START / FIRE key on the left, the black ball-top stick on the right under ACTION.
         * (The real one shows the tall VFD tube through a mirror; it's drawn flat here.)
         */
        private fun skyFortress(): HhSkin {
            val shell = 0xFFAFC4D6.toInt()
            val orange = 0xFFF0782C.toInt()
            val ink = 0xFF1A2430.toInt()
            val tp = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = ink; textSize = 24f; textAlign = Paint.Align.CENTER; typeface = Typeface.DEFAULT_BOLD }
            return HhSkin(
                1000f, 1460f, 0xFF141A20.toInt(),
                screen = RectF(290f, 90f, 710f, 838f), bezel = 0xFF050608.toInt(), bezelPad = 10f,
                menu = PointF(500f, 1425f),
                controls = listOf(
                    Control(Kind.STICK, 760f, 1190f, 100f, color = 0xFF141414.toInt(), base = 0xFF8A9AA8.toInt(), arrows = true, eightWay = false),
                    Control(Kind.BUTTON, 560f, 1040f, 34f, color = orange, base = 0xFF8A3E12.toInt(), bit = 1 shl 5,
                        label = "SELECT", labelAbove = true, labelColor = ink, labelSize = 22f),
                    Control(Kind.BUTTON, 250f, 1230f, 74f, color = orange, base = 0xFF8A3E12.toInt(), bit = 1 shl 4,
                        label = "FIRE", labelAbove = false, labelColor = ink, labelSize = 26f),
                ),
                drawBody = { c, p, s ->
                    p.color = 0x66000000; c.drawRoundRect(78f, 38f, 938f, 1408f, 24f, 24f, p)
                    p.shader = LinearGradient(0f, 30f, 0f, 1400f, intArrayOf(0xFFC6D6E4.toInt(), shell, 0xFF8EA4B8.toInt()), null, Shader.TileMode.CLAMP)
                    c.drawRoundRect(70f, 30f, 930f, 1400f, 24f, 24f, p); p.shader = null
                    // the louvres beside the screen window, with their white bracket marks
                    p.color = 0xFF101418.toInt()
                    for (i in 0 until 9) {
                        c.drawRect(110f, 110f + i * 80f, 250f, 150f + i * 80f, p)
                        c.drawRect(750f, 110f + i * 80f, 890f, 150f + i * 80f, p)
                    }
                    s.color = Color.WHITE; s.strokeWidth = 5f
                    c.drawLine(268f, 300f, 268f, 640f, s); c.drawLine(268f, 300f, 240f, 320f, s); c.drawLine(268f, 640f, 240f, 620f, s)
                    c.drawLine(732f, 300f, 732f, 640f, s); c.drawLine(732f, 300f, 760f, 320f, s); c.drawLine(732f, 640f, 760f, 620f, s)
                    // the deck, framed by a thin black line
                    p.color = 0xFFA2B8CC.toInt(); c.drawRoundRect(100f, 900f, 900f, 1370f, 16f, 16f, p)
                    s.color = ink; s.strokeWidth = 3f; c.drawRoundRect(130f, 930f, 870f, 1340f, 10f, 10f, s)
                    // POWER and SOUND slide switches (decor; the menu has the sound)
                    for ((x, label) in listOf(250f to "POWER", 400f to "SOUND")) {
                        c.drawText(label, x, 1010f, tp)
                        p.color = orange; c.drawRoundRect(x - 45f, 1024f, x + 45f, 1056f, 6f, 6f, p)
                        tp.textSize = 16f; c.drawText("OFF / ON", x, 1080f, tp); tp.textSize = 24f
                    }
                    c.drawText("START", 250f, 1140f, tp)
                    c.drawText("ACTION", 760f, 1060f, tp)
                    // the FL badge (the game's name stays off the skin)
                    tp.textSize = 56f; c.drawText("FL", 480f, 1250f, tp); tp.textSize = 24f
                },
            )
        }

        /** Bandai Frisky Tom (1981), from a photo, without the name: the black case with a brushed cream
         *  face, teal stripes above and below the teal-framed VFD window, on the left the SOUND OFF slide,
         *  the orange TIME / GAME 1-2 slide (drawn; the emulation has no clock mode), the ACL hole and the
         *  ATTACK : START key (it sends both, as one key on the real one), and on the right the black
         *  stick in a cream disc with a teal compass star. */
        private fun plumberTom(): HhSkin {
            val teal = 0xFF1E8C8A.toInt()
            return HhSkin(
                1260f, 840f, 0xFF121418.toInt(),
                screen = RectF(345f, 240f, 835f, 413f), bezel = 0xFF0A0A0A.toInt(), bezelPad = 10f,
                menu = PointF(630f, 815f),
                landscape = true,
                controls = listOf(
                    Control(Kind.STICK, 1010f, 470f, 70f, color = 0xFF1A1A1A.toInt(), base = 0xFF0E0E0E.toInt(), arrows = false, eightWay = false),
                    Control(Kind.SWITCH, 210f, 218f, 30f, color = 0xFF1E1E1E.toInt(), option = 4, positions = listOf("", ""),
                        sets = listOf(listOf(5 to 0), listOf(5 to 1))),
                    Control(Kind.BUTTON, 210f, 548f, 40f, color = 0xFF1C1C1C.toInt(), base = 0xFF080808.toInt(), bit = (1 shl 4) or (1 shl 5), bw = 120f, bh = 56f),
                ),
                drawBody = { c, p, s ->
                    // the black case and its lower lip
                    p.color = 0xFF0C0C0C.toInt(); c.drawRoundRect(60f, 80f, 1200f, 790f, 26f, 26f, p)
                    p.color = 0xFF1A1A1A.toInt(); c.drawRect(70f, 700f, 1190f, 780f, p)
                    // the brushed cream face (the disc sits on the black at its lower right)
                    p.shader = LinearGradient(90f, 100f, 1130f, 660f, intArrayOf(0xFFEEE8D2.toInt(), 0xFFE2DBC2.toInt(), 0xFFEAE4CC.toInt()), null, Shader.TileMode.CLAMP)
                    c.drawRoundRect(90f, 100f, 1140f, 670f, 14f, 14f, p); p.shader = null
                    s.color = 0x14000000; s.strokeWidth = 1.5f
                    var y = 108f; while (y < 664f) { c.drawLine(96f, y, 1134f, y, s); y += 6f }
                    // teal stripes and the window frame
                    p.color = teal
                    for (i in 0 until 3) { c.drawRect(330f, 118f + i * 22f, 850f, 128f + i * 22f, p); c.drawRect(330f, 488f + i * 22f, 850f, 498f + i * 22f, p) }
                    c.drawRoundRect(320f, 200f, 860f, 455f, 14f, 14f, p)
                    p.color = 0xFF1A1A1A.toInt(); c.drawRoundRect(334f, 214f, 846f, 441f, 8f, 8f, p)
                    // left column: teal plates
                    val t = Paint(Paint.ANTI_ALIAS_FLAG).apply { textAlign = Paint.Align.CENTER; typeface = Typeface.DEFAULT_BOLD; color = Color.WHITE; textSize = 24f }
                    p.color = teal
                    c.drawRoundRect(130f, 180f, 290f, 380f, 12f, 12f, p)
                    c.drawRoundRect(130f, 500f, 290f, 630f, 12f, 12f, p)
                    c.drawText("SOUND OFF", 210f, 282f, t)
                    // the orange TIME / GAME 1-2 slide
                    p.color = 0xFF151515.toInt(); c.drawRoundRect(145f, 300f, 275f, 340f, 8f, 8f, p)
                    p.color = 0xFFEE6A4A.toInt(); c.drawRoundRect(150f, 304f, 270f, 336f, 6f, 6f, p)
                    c.drawText("TIME:GAME 1.2", 210f, 370f, t)
                    // ACL
                    p.color = 0xFF2A2A2A.toInt(); c.drawCircle(210f, 425f, 24f, p)
                    p.color = 0xFF0A0A0A.toInt(); c.drawCircle(210f, 425f, 18f, p)
                    t.color = 0xFF1A1A1A.toInt(); c.drawText("ACL", 210f, 478f, t)
                    t.color = Color.WHITE; c.drawText("ATTACK:START", 210f, 614f, t)
                    // right: the black corner, the cream disc and the teal compass
                    p.color = 0xFF0C0C0C.toInt(); c.drawRoundRect(860f, 520f, 1200f, 790f, 26f, 26f, p)
                    p.color = 0xFF0C0C0C.toInt(); c.drawCircle(1010f, 470f, 168f, p)
                    p.color = 0xFFEAE4CC.toInt(); c.drawCircle(1010f, 470f, 152f, p)
                    s.color = teal; s.strokeWidth = 4f
                    c.drawArc(1010f - 112f, 470f - 112f, 1010f + 112f, 470f + 112f, 15f, 60f, false, s)
                    c.drawArc(1010f - 112f, 470f - 112f, 1010f + 112f, 470f + 112f, 105f, 60f, false, s)
                    c.drawArc(1010f - 112f, 470f - 112f, 1010f + 112f, 470f + 112f, 195f, 60f, false, s)
                    c.drawArc(1010f - 112f, 470f - 112f, 1010f + 112f, 470f + 112f, 285f, 60f, false, s)
                    p.color = teal
                    val star = Path().apply {
                        moveTo(1010f, 470f - 145f); lineTo(1028f, 452f); lineTo(1010f + 145f, 470f); lineTo(1028f, 488f)
                        lineTo(1010f, 470f + 145f); lineTo(992f, 488f); lineTo(1010f - 145f, 470f); lineTo(992f, 452f); close()
                    }
                    c.drawPath(star, p)
                },
            )
        }

        /** Big Trak, from a photo, without the name: the white body with the yellow / orange / red /
         *  black stripe and black treads, and the dark keypad well with its 4 x 7 keys (blue moves,
         *  orange numbers, red / white / green functions) under a floor view where the tank
         *  drives what you programmed: its motors are the outputs (row 0: 0 IR LED, 1 lamp, 2 left
         *  forward, 3 left reverse, 4 right forward, 5 right reverse). One step is a body length,
         *  15 turn steps a quarter turn, as on the real one. */
        private fun bigTrak(): HhSkin {
            fun key(x: Float, y: Float, bit: Int, label: String, color: Int) =
                Control(Kind.BUTTON, x, y, 40f, color = color, bit = 1 shl bit, bw = 150f, bh = 92f, face = label,
                    faceColor = if (color == 0xFFF2F2EE.toInt()) 0xFF1A1A1A.toInt() else Color.WHITE, faceSize = 32f, shine = false)
            val blue = 0xFF2A5AB8.toInt(); val orange = 0xFFE8862A.toInt(); val red = 0xFFD8302A.toInt()
            val white = 0xFFF2F2EE.toInt(); val green = 0xFF2E9A4A.toInt()
            val cols = floatArrayOf(230f, 410f, 590f, 770f)
            val rows = floatArrayOf(905f, 1015f, 1125f, 1235f, 1345f, 1455f, 1565f)
            // the floor simulation (floor units: tank lengths; 0,0 the middle; heading 0 = up)
            var tx = 0.0; var ty = 0.0; var th = 0.0; var last = 0L
            val trail = ArrayList<FloatArray>()
            val fl = RectF(70f, 70f, 930f, 760f)
            val unit = 52f
            return HhSkin(
                1000f, 1720f, 0xFF1E2228.toInt(),
                screen = RectF(), bezel = 0, bezelPad = 0f,
                menu = PointF(500f, 1690f),
                picture = fl,
                controls = listOf(
                    key(cols[1], rows[0], 1, "▲", blue), key(cols[3], rows[0], 3, "CLR", red),
                    key(cols[0], rows[1], 4, "◀", blue), key(cols[1], rows[1], 0, "HOLD", white), key(cols[2], rows[1], 6, "▶", blue), key(cols[3], rows[1], 2, "FIRE", red),
                    key(cols[1], rows[2], 5, "▼", blue), key(cols[3], rows[2], 7, "CLS", red),
                    key(cols[0], rows[3], 8, "7", orange), key(cols[1], rows[3], 9, "8", orange), key(cols[2], rows[3], 10, "9", orange), key(cols[3], rows[3], 11, "RPT", white),
                    key(cols[0], rows[4], 12, "4", orange), key(cols[1], rows[4], 13, "5", orange), key(cols[2], rows[4], 14, "6", orange), key(cols[3], rows[4], 15, "TEST", white),
                    key(cols[0], rows[5], 16, "1", orange), key(cols[1], rows[5], 17, "2", orange), key(cols[2], rows[5], 18, "3", orange), key(cols[3], rows[5], 19, "CK", white),
                    key(cols[0], rows[6], 20, "IN", white), key(cols[1], rows[6], 21, "0", orange), key(cols[2], rows[6], 22, "OUT", white), key(cols[3], rows[6], 23, "GO", green),
                ),
                leds = listOf(Led(LedKind.ROUND, 0, 1, 900f, 830f, 16f, 0xFFFF4A2A.toInt())),
                drawBody = { c, p, s ->
                    // the floor
                    p.color = 0xFFD9CBA8.toInt(); c.drawRoundRect(fl, 18f, 18f, p)
                    s.color = 0x22000000; s.strokeWidth = 2f
                    var gx = fl.centerX() - kotlin.math.floor((fl.centerX() - fl.left) / unit) * unit
                    while (gx < fl.right) { if (gx > fl.left) c.drawLine(gx, fl.top, gx, fl.bottom, s); gx += unit }
                    var gy = fl.centerY() - kotlin.math.floor((fl.centerY() - fl.top) / unit) * unit
                    while (gy < fl.bottom) { if (gy > fl.top) c.drawLine(fl.left, gy, fl.right, gy, s); gy += unit }
                    // the white body (treads either side, the yellow / orange / red / black stripe) and the
                    // dark keypad well with its grey surround
                    p.color = 0xFF161616.toInt(); c.drawRoundRect(30f, 800f, 100f, 1650f, 26f, 26f, p); c.drawRoundRect(900f, 800f, 970f, 1650f, 26f, 26f, p)
                    p.color = 0xFF3A3A3A.toInt(); var ty2 = 815f; while (ty2 < 1640f) { c.drawRect(36f, ty2, 94f, ty2 + 10f, p); c.drawRect(906f, ty2, 964f, ty2 + 10f, p); ty2 += 34f }
                    p.color = 0xFFF2F0EA.toInt(); c.drawRoundRect(80f, 790f, 920f, 1660f, 30f, 30f, p)
                    val stripes = intArrayOf(0xFFF2C21E.toInt(), 0xFFF07A1E.toInt(), 0xFFD8302A.toInt(), 0xFF151515.toInt())
                    for ((i, col) in stripes.withIndex()) { p.color = col; c.drawRect(80f, 1620f - i * 14f, 920f, 1631f - i * 14f, p) }
                    p.color = 0xFF9A9EA4.toInt(); c.drawRoundRect(120f, 830f, 880f, 1590f, 20f, 20f, p)
                    p.color = 0xFF1C1E22.toInt(); c.drawRoundRect(140f, 850f, 860f, 1575f, 14f, 14f, p)
                    val t = Paint(Paint.ANTI_ALIAS_FLAG).apply { textAlign = Paint.Align.CENTER; typeface = Typeface.DEFAULT_BOLD; color = 0xFFDADADA.toInt(); textSize = 22f }
                    c.drawText("LAMP", 900f, 870f, t)
                },
                overlay = { c, p, on ->
                    val now = System.nanoTime()
                    val dt = if (last == 0L) 0.0 else ((now - last) / 1e9).coerceAtMost(0.1)
                    last = now
                    val l = (if (on(0, 2)) 1 else 0) - (if (on(0, 3)) 1 else 0)
                    val r = (if (on(0, 4)) 1 else 0) - (if (on(0, 5)) 1 else 0)
                    val moving = l != 0 || r != 0
                    if (moving) {
                        th += (l - r) / 2.0 * Math.toRadians(4.8) * dt         // spin: 6 degrees a step
                        val v = (l + r) / 2.0 * 0.8 * dt                          // a body length a step
                        tx += kotlin.math.sin(th) * v; ty -= kotlin.math.cos(th) * v
                        // wrap round the floor
                        val hw = (fl.width() / 2 - 30f) / unit; val hh = (fl.height() / 2 - 30f) / unit
                        if (tx > hw) tx -= 2 * hw; if (tx < -hw) tx += 2 * hw
                        if (ty > hh) ty -= 2 * hh; if (ty < -hh) ty += 2 * hh
                        val px = fl.centerX() + tx.toFloat() * unit; val py = fl.centerY() + ty.toFloat() * unit
                        val lastPt = trail.lastOrNull()
                        if (lastPt == null || kotlin.math.hypot(lastPt[0] - px, lastPt[1] - py) > 6f) {
                            trail.add(floatArrayOf(px, py)); if (trail.size > 400) trail.removeAt(0)
                        }
                    }
                    p.color = 0x553A2A10
                    var prev: FloatArray? = null
                    for (pt in trail) { val q = prev; if (q != null && kotlin.math.hypot(q[0] - pt[0], q[1] - pt[1]) < 60f) {
                        val st = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0x553A2A10; strokeWidth = 6f }; c.drawLine(q[0], q[1], pt[0], pt[1], st) }; prev = pt }
                    // the tank, seen from above
                    c.save()
                    c.translate(fl.centerX() + tx.toFloat() * unit, fl.centerY() + ty.toFloat() * unit)
                    c.rotate(Math.toDegrees(th).toFloat())
                    p.color = 0xFF2A2A2A.toInt(); c.drawRoundRect(-30f, -40f, -18f, 40f, 4f, 4f, p); c.drawRoundRect(18f, -40f, 30f, 40f, 4f, 4f, p)
                    p.color = 0xFFE8E8E4.toInt(); c.drawRoundRect(-20f, -44f, 20f, 42f, 8f, 8f, p)
                    p.color = 0xFF3A6AC8.toInt(); c.drawRoundRect(-14f, -10f, 14f, 30f, 5f, 5f, p)
                    p.color = if (on(0, 1)) 0xFFFF4A2A.toInt() else 0xFF7A2A20.toInt(); c.drawCircle(0f, -34f, 7f, p)
                    if (on(0, 1)) { p.color = 0x66FF6A3A; c.drawCircle(0f, -60f, 18f, p) }
                    c.restore()
                    moving
                },
            )
        }

        /** Bandai Gunfighter (1980), from a photo, without the name: the tan boomerang case, its black
         *  centre panel with the VFD in a white frame (ladder bars either side, SCORE at each end,
         *  cactus and brush printed under the tube), and the two players' wings: an orange FIRE key
         *  over the dark up / down ACTION KEYs, a speaker grille on the left, the PLAYERS slide
         *  (1 / 2 / 3 / MANUAL) and the POWER slide on the right. Left player: bits 0, 1, 4; right: 8, 9, 5. */
        private fun gunDuel(): HhSkin {
            val tan = 0xFFD9BC8C.toInt(); val tanDark = 0xFFB89A6A.toInt(); val ink = 0xFF5A4630.toInt()
            fun keys(x: Float, y: Float, fire: Int, up: Int, down: Int) = listOf(
                Control(Kind.BUTTON, x, y, 34f, color = 0xFFF07A2A.toInt(), bit = 1 shl fire, bw = 150f, bh = 70f, face = "FIRE",
                    faceColor = 0xFF6A2A0A.toInt(), faceSize = 22f, shine = false),
                Control(Kind.BUTTON, x - 40f, y + 95f, 30f, color = 0xFF3A3632.toInt(), bit = 1 shl up, bw = 72f, bh = 64f, face = "▲",
                    faceColor = 0xFFB8B0A4.toInt(), faceSize = 26f, shine = false),
                Control(Kind.BUTTON, x + 40f, y + 95f, 30f, color = 0xFF3A3632.toInt(), bit = 1 shl down, bw = 72f, bh = 64f, face = "▼",
                    faceColor = 0xFFB8B0A4.toInt(), faceSize = 26f, shine = false))
            return HhSkin(
                1600f, 900f, 0xFF3A2A1C.toInt(),
                screen = RectF(470f, 300f, 1130f, 481f), bezel = 0xFF050608.toInt(), bezelPad = 8f,
                menu = PointF(800f, 860f),
                landscape = true,
                controls = keys(230f, 560f, 4, 0, 1) + keys(1370f, 560f, 5, 8, 9) + listOf(
                    Control(Kind.SWITCH, 1330f, 380f, 22f, color = 0xFF3A3632.toInt(), option = 0, positions = listOf("1", "2", "3", "M"),
                        labelColor = ink, labelSize = 20f),
                ),
                drawBody = { c, p, s ->
                    // the boomerang case: wings raised at the ends, a deep middle
                    val body = Path().apply {
                        moveTo(40f, 640f); lineTo(380f, 150f); lineTo(470f, 110f); lineTo(1130f, 110f); lineTo(1220f, 150f)
                        lineTo(1560f, 640f); lineTo(1560f, 760f); lineTo(1300f, 830f); lineTo(300f, 830f); lineTo(40f, 760f); close()
                    }
                    p.color = tanDark; c.save(); c.translate(0f, 14f); c.drawPath(body, p); c.restore()
                    p.color = tan; c.drawPath(body, p)
                    // the black centre panel and the band under it
                    val panel = Path().apply {
                        moveTo(440f, 150f); lineTo(1160f, 150f); lineTo(1170f, 600f); lineTo(1290f, 790f); lineTo(310f, 790f); lineTo(430f, 600f); close()
                    }
                    p.color = 0xFF141414.toInt(); c.drawPath(panel, p)
                    p.color = tan; c.drawRect(520f, 700f, 1080f, 790f, p)
                    p.color = tanDark; for (i in 0 until 3) { c.drawRect(600f, 715f + i * 20f, 720f, 722f + i * 20f, p); c.drawRect(880f, 715f + i * 20f, 1000f, 722f + i * 20f, p) }
                    // the white frame round the tube, ladder bars, SCORE, and the desert print below
                    s.color = 0xFFEDEDE6.toInt(); s.strokeWidth = 5f
                    c.drawRect(455f, 285f, 1145f, 540f, s)
                    p.color = 0xFFEDEDE6.toInt()
                    for (i in 0 until 9) { c.drawRect(395f, 280f + i * 30f, 445f, 286f + i * 30f, p); c.drawRect(1155f, 280f + i * 30f, 1205f, 286f + i * 30f, p) }
                    c.drawRect(455f, 560f, 1145f, 565f, p)
                    fun cactus(x: Float, h: Float) { c.drawRect(x - 4f, 560f - h, x + 4f, 560f, p); c.drawRect(x - 16f, 560f - h * 0.6f, x - 10f, 560f - h * 0.3f, p)
                        c.drawRect(x - 16f, 560f - h * 0.32f, x - 4f, 560f - h * 0.26f, p); c.drawRect(x + 10f, 560f - h * 0.75f, x + 16f, 560f - h * 0.4f, p); c.drawRect(x + 4f, 560f - h * 0.42f, x + 16f, 560f - h * 0.36f, p) }
                    cactus(570f, 44f); cactus(620f, 30f); cactus(890f, 44f); cactus(980f, 30f); cactus(1010f, 40f)
                    s.strokeWidth = 2.5f
                    for (x in listOf(520f, 700f, 830f, 1080f)) for (k in 0 until 5) c.drawLine(x, 558f, x - 22f + k * 11f, 546f, s)
                    val t = Paint(Paint.ANTI_ALIAS_FLAG).apply { textAlign = Paint.Align.CENTER; typeface = Typeface.DEFAULT_BOLD; color = 0xFFEDEDE6.toInt(); textSize = 18f }
                    c.save(); c.rotate(90f, 480f, 390f); c.drawText("SCORE", 480f, 390f, t); c.restore()
                    c.save(); c.rotate(-90f, 1120f, 390f); c.drawText("SCORE", 1120f, 390f, t); c.restore()
                    // left wing: speaker grille; right wing: the PLAYERS and POWER slides
                    p.color = tanDark
                    for (i in 0 until 7) c.drawRect(250f + i * 16f, 380f - i * 6f, 258f + i * 16f, 520f - i * 6f, p)
                    t.color = ink; t.textSize = 20f
                    c.drawText("ACTION KEY", 230f, 745f, t); c.drawText("ACTION KEY", 1370f, 745f, t)
                    c.drawText("PLAYERS", 1330f, 330f, t)
                    p.color = 0xFF151515.toInt(); c.drawRoundRect(1180f, 440f, 1240f, 520f, 8f, 8f, p)
                    p.color = 0xFF3A3632.toInt(); c.drawRoundRect(1186f, 446f, 1234f, 478f, 6f, 6f, p)
                    c.drawText("POWER", 1210f, 430f, t); t.textSize = 16f; c.drawText("ON", 1262f, 466f, t); c.drawText("OFF", 1266f, 510f, t)
                },
            )
        }

        /** Galaxian tabletop, drawn from a photo of the US release (no maker's or game's name): the
         *  blue rocket-shaped case, the tall VFD window with the score band at its top, two orange
         *  slides (SKILL 1 / 2 and POWER) and a grey panel with three orange keys - FIRE, left and
         *  right. */
        private fun beamGalaxy() = HhSkin(
            1000f, 2000f, 0xFF101418.toInt(),
            screen = RectF(372f, 190f, 628f, 1080f), bezel = 0xFF050505.toInt(), bezelPad = 8f,
            menu = PointF(500f, 1960f),
            controls = listOf(
                Control(Kind.BUTTON, 250f, 1720f, 78f, color = 0xFFF07A1E.toInt(), base = 0xFF8A3A0A.toInt(), bit = 1 shl 4,
                    label = "FIRE", labelColor = Color.WHITE, labelSize = 30f),
                Control(Kind.BUTTON, 500f, 1720f, 78f, color = 0xFFF07A1E.toInt(), base = 0xFF8A3A0A.toInt(), bit = 0x04,
                    label = "◀", labelColor = Color.WHITE, labelSize = 34f),
                Control(Kind.BUTTON, 750f, 1720f, 78f, color = 0xFFF07A1E.toInt(), base = 0xFF8A3A0A.toInt(), bit = 0x08,
                    label = "▶", labelColor = Color.WHITE, labelSize = 34f),
                Control(Kind.SWITCH, 330f, 1440f, 24f, color = 0xFFF07A1E.toInt(), option = 4, positions = listOf("1", "2"),
                    labelColor = Color.WHITE, labelSize = 24f, sets = listOf(listOf(0 to 0), listOf(0 to 1))),
                Control(Kind.SWITCH, 670f, 1440f, 24f, color = 0xFFF07A1E.toInt(), option = 6, positions = listOf("ON", "OFF"),
                    labelColor = Color.WHITE, labelSize = 24f, sets = listOf(listOf(7 to 0), listOf(7 to 1))),
            ),
            drawBody = { c, p, s ->
                // the rocket: a tall tower flaring out to a wide foot
                val body = Path().apply {
                    moveTo(300f, 140f); quadTo(300f, 40f, 400f, 40f); lineTo(600f, 40f); quadTo(700f, 40f, 700f, 140f)
                    lineTo(700f, 1160f); cubicTo(700f, 1420f, 960f, 1480f, 960f, 1760f); lineTo(960f, 1860f); quadTo(960f, 1920f, 900f, 1920f)
                    lineTo(100f, 1920f); quadTo(40f, 1920f, 40f, 1860f); lineTo(40f, 1760f); cubicTo(40f, 1480f, 300f, 1420f, 300f, 1160f); close()
                }
                p.shader = LinearGradient(0f, 0f, 1000f, 0f, intArrayOf(0xFF1A4EB4.toInt(), 0xFF3A7AE6.toInt(), 0xFF1A4EB4.toInt()), null, Shader.TileMode.CLAMP)
                c.drawPath(body, p); p.shader = null
                s.color = 0xFF0E2E78.toInt(); s.strokeWidth = 5f; c.drawPath(body, s)
                // the black window frame, the score band and the strip under the window
                p.color = 0xFF0A0A0E.toInt(); c.drawRoundRect(340f, 110f, 660f, 1220f, 16f, 16f, p)
                p.color = 0xFF1A1440.toInt(); c.drawRect(360f, 125f, 640f, 182f, p)
                val t = Paint(Paint.ANTI_ALIAS_FLAG).apply { textAlign = Paint.Align.CENTER; typeface = Typeface.DEFAULT_BOLD; color = 0xFFC8C8F0.toInt(); textSize = 28f }
                c.drawText("SCORE", 500f, 165f, t)
                p.color = 0xFF2A1E6A.toInt(); c.drawRect(360f, 1100f, 640f, 1200f, p)
                // the grey control panel
                p.color = 0xFF3C3E44.toInt(); c.drawRoundRect(110f, 1560f, 890f, 1880f, 40f, 40f, p)
                t.color = Color.WHITE; t.textSize = 24f
                c.drawText("SKILL", 330f, 1395f, t); c.drawText("POWER", 670f, 1395f, t)
            },
        )

        private fun crazyClimber(): HhSkin {
            val line = 0xFF3A3632.toInt()
            return HhSkin(
                1000f, 2000f, 0xFF101418.toInt(),
                screen = RectF(372f, 150f, 628f, 1040f), bezel = 0xFF050505.toInt(), bezelPad = 8f,
                menu = PointF(500f, 1960f),
                controls = listOf(
                    Control(Kind.STICK, 245f, 1640f, 95f, color = 0xFF1A1A1A.toInt(), base = 0xFFCFC9BC.toInt(), eightWay = false),
                    Control(Kind.STICK, 755f, 1640f, 95f, color = 0xFF1A1A1A.toInt(), base = 0xFFCFC9BC.toInt(), eightWay = false, stickShift = 12),
                    Control(Kind.SWITCH, 500f, 1560f, 26f, color = 0xFF2A2A2A.toInt(), option = 6, vertical = true, positions = listOf("", ""),
                        sets = listOf(listOf(7 to 0), listOf(7 to 1))),
                    Control(Kind.BUTTON, 500f, 1745f, 40f, color = 0xFF3A3A3A.toInt(), bit = 1 shl 4, bw = 120f, bh = 90f),
                ),
                drawBody = { c, p, s ->
                    // case with black corner caps top and bottom
                    p.color = 0xFF151515.toInt(); c.drawRoundRect(20f, 20f, 980f, 1940f, 40f, 40f, p)
                    p.color = 0xFFD8D2C4.toInt(); c.drawRect(20f, 90f, 980f, 1870f, p)
                    // the black window with the printed skyline either side of the tower
                    p.color = 0xFF080808.toInt(); c.drawRoundRect(60f, 110f, 940f, 1090f, 10f, 10f, p)
                    s.color = 0xFFDADADA.toInt(); s.strokeWidth = 4f
                    fun tower(l: Float, t: Float, r: Float) {
                        c.drawRect(l, t, r, 1080f, s)
                        var y = t + 40f
                        while (y < 1060f) { var x = l + 14f; while (x < r - 20f) { c.drawRect(x, y, x + 12f, y + 18f, s); x += 26f }; y += 44f }
                    }
                    tower(80f, 640f, 200f); tower(200f, 470f, 340f); tower(660f, 380f, 790f)
                    c.drawLine(725f, 300f, 725f, 380f, s); tower(790f, 560f, 925f)
                    // name strip (left blank) and the ribbed band
                    p.color = 0xFFE2DCCF.toInt(); c.drawRect(60f, 1110f, 940f, 1230f, p)
                    p.color = 0xFF1C1C1C.toInt(); c.drawRect(20f, 1260f, 980f, 1380f, p)
                    s.color = 0xFF333333.toInt(); s.strokeWidth = 5f
                    for (i in 0 until 5) c.drawLine(20f, 1280f + i * 22f, 980f, 1280f + i * 22f, s)
                    // side ridges on the left
                    s.color = 0xFFB8B2A4.toInt(); for (i in 0 until 4) c.drawLine(20f, 1000f + i * 30f, 70f, 1000f + i * 30f, s)
                    // the control panel boxes
                    s.color = line; s.strokeWidth = 4f
                    c.drawRoundRect(85f, 1450f, 405f, 1830f, 10f, 10f, s); c.drawRoundRect(595f, 1450f, 915f, 1830f, 10f, 10f, s)
                    val t = Paint(Paint.ANTI_ALIAS_FLAG).apply { textAlign = Paint.Align.CENTER; typeface = Typeface.DEFAULT_BOLD; color = line; textSize = 34f }
                    c.drawText("L.HAND", 245f, 1430f, t); c.drawText("R.HAND", 755f, 1430f, t)
                    t.textSize = 30f
                    for (x in listOf(245f, 755f)) { c.drawText("UP", x, 1495f, t); c.drawText("DOWN", x, 1810f, t) }
                    p.color = line
                    fun tri(x: Float, y: Float, up: Boolean) { val d = if (up) -1f else 1f
                        c.drawPath(Path().apply { moveTo(x, y + d * 20f); lineTo(x - 18f, y - d * 6f); lineTo(x + 18f, y - d * 6f); close() }, p) }
                    for (x in listOf(245f, 755f)) { tri(x, 1520f, true); tri(x, 1760f, false) }
                    c.drawText("POWER", 500f, 1460f, t)
                    p.color = 0xFFE8502A.toInt(); c.drawRoundRect(470f, 1480f, 530f, 1496f, 4f, 4f, p)
                    t.textSize = 26f; c.drawText("ON", 445f, 1540f, t); c.drawText("OFF", 445f, 1600f, t)
                    t.textSize = 30f; c.drawText("START", 500f, 1825f, t)
                },
            )
        }

        /** Bandai Dokodemo Dorayaki (1983), from a photo of the "Push Up" tabletop: white case with
         *  the flip-up lid (its artwork left off), the wide screen in a dark surround, vents either
         *  side, the decorative OPEN key, START, the POWER and SOUND slides and the ACTION stick,
         *  all in blue outlines. START is the game's button. */
        private fun dorayaki() = HhSkin(
            1280f, 720f, 0xFF121418.toInt(),
            screen = RectF(300f, 160f, 896f, 395f), bezel = 0xFF140A0A.toInt(), bezelPad = 10f,
            menu = PointF(640f, 690f),
            landscape = true,
            controls = listOf(
                Control(Kind.STICK, 1125f, 540f, 62f, color = 0xFFE0302A.toInt(), base = 0xFFF2F2EE.toInt(), arrows = false, eightWay = false),
                Control(Kind.BUTTON, 297f, 593f, 40f, color = 0xFFE0302A.toInt(), bit = 1 shl 4, bw = 112f, bh = 54f),
                Control(Kind.SWITCH, 472f, 590f, 22f, color = 0xFFE0302A.toInt(), option = 6, vertical = true, positions = listOf("", ""),
                    sets = listOf(listOf(7 to 0), listOf(7 to 1))),
                Control(Kind.SWITCH, 598f, 590f, 22f, color = 0xFFE0302A.toInt(), option = 4, vertical = true, positions = listOf("", ""),
                    sets = listOf(listOf(5 to 0), listOf(5 to 1))),
            ),
            drawBody = { c, p, s ->
                val blue = 0xFF1E5AC8.toInt()
                // the case and its front edge
                p.color = 0xFFC9C6BE.toInt(); c.drawRoundRect(22f, 104f, 1262f, 706f, 30f, 30f, p)
                p.color = 0xFFF2F1EC.toInt(); c.drawRoundRect(20f, 95f, 1260f, 690f, 30f, 30f, p)
                // the flip-up lid along the top
                p.color = 0xFFD8D6CF.toInt(); c.drawRoundRect(140f, 48f, 1180f, 112f, 10f, 10f, p)
                p.color = 0xFFF6F5F0.toInt(); c.drawRoundRect(140f, 38f, 1180f, 100f, 10f, 10f, p)
                // vents
                s.color = 0xFFCFCCC4.toInt(); s.strokeWidth = 6f
                for (i in 0 until 6) { c.drawLine(45f, 130f + i * 22f, 185f, 130f + i * 22f, s); c.drawLine(1035f, 140f + i * 22f, 1220f, 140f + i * 22f, s) }
                // the dark surround and glass
                p.color = 0xFFDEDBD3.toInt(); c.drawRoundRect(250f, 100f, 1000f, 500f, 16f, 16f, p)
                p.color = 0xFF2A2626.toInt(); c.drawRoundRect(268f, 100f, 982f, 470f, 12f, 12f, p)
                p.color = 0xFF180C0C.toInt(); c.drawRoundRect(288f, 118f, 908f, 438f, 6f, 6f, p)
                // the OPEN key (lifts the lid on the real one)
                s.color = blue; s.strokeWidth = 3f
                c.drawRoundRect(62f, 372f, 162f, 440f, 6f, 6f, s)
                p.color = 0xFFE0302A.toInt(); c.drawRoundRect(78f, 386f, 146f, 424f, 4f, 4f, p)
                val t = Paint(Paint.ANTI_ALIAS_FLAG).apply { textAlign = Paint.Align.CENTER; typeface = Typeface.DEFAULT_BOLD; color = blue; textSize = 26f }
                c.drawText("OPEN", 112f, 470f, t)
                // START, POWER and SOUND frames
                c.drawRoundRect(215f, 530f, 380f, 640f, 6f, 6f, s); c.drawText("START", 297f, 545f, t)
                c.drawRoundRect(412f, 540f, 530f, 640f, 6f, 6f, s); c.drawText("POWER", 472f, 545f, t)
                c.drawRoundRect(540f, 540f, 658f, 640f, 6f, 6f, s); c.drawText("SOUND", 598f, 545f, t)
                t.textSize = 20f
                c.drawText("ON", 428f, 575f, t); c.drawText("OFF", 428f, 625f, t)
                c.drawText("ON", 640f, 575f, t); c.drawText("OFF", 640f, 625f, t)
                // the ACTION square with its arrows
                c.drawRoundRect(1060f, 475f, 1190f, 605f, 6f, 6f, s)
                t.textSize = 26f; c.drawText("ACTION", 1125f, 440f, t)
                p.color = blue
                fun tri(x: Float, y: Float, dx: Float, dy: Float) {
                    val path = Path(); path.moveTo(x + dx * 18f, y + dy * 18f)
                    path.lineTo(x - dy * 14f, y + dx * 14f); path.lineTo(x + dy * 14f, y - dx * 14f); path.close(); c.drawPath(path, p)
                }
                tri(1125f, 462f, 0f, -1f); tri(1125f, 618f, 0f, 1f); tri(1046f, 540f, -1f, 0f); tri(1204f, 540f, 1f, 0f)
            },
        )

        /** Bandai System Control Car: Cheetah / Incredible Brain Buggy (1979), from a photo, seen from
         *  above: the black buggy with the grey-white stripe over the roof, orange cab, grey wheels and
         *  bumper, the program keys (white) on the rear deck between the red tail lights, two grey jerry
         *  cans and the orange flag. Three lights on the bonnet show the motors (steer left / drive /
         *  steer right); the PROGRAM / RUN slide sits beside the keys. */
        private fun cheetahCar(): HhSkin {
            fun key(x: Float, y: Float, bit: Int, label: String, color: Int = 0xFFF2F2EE.toInt(), ink: Int = 0xFF1A1A1A.toInt()) =
                Control(Kind.BUTTON, x, y, 40f, color = color, bit = bit, bw = 120f, bh = 84f, face = label, faceColor = ink, faceSize = 34f, shine = false)
            return HhSkin(
                1000f, 1400f, 0xFF3A3A38.toInt(),
                screen = RectF(), bezel = 0, bezelPad = 0f,
                menu = PointF(500f, 1370f),
                controls = listOf(
                    key(330f, 800f, 1 shl 4, "◀"), key(500f, 740f, 1 shl 5, "▲"), key(670f, 800f, 1 shl 6, "▶"),
                    key(500f, 860f, 1 shl 8, "STOP"),
                    key(260f, 975f, 1 shl 9, "1"), key(420f, 975f, 1 shl 10, "2"), key(580f, 975f, 1 shl 11, "3"), key(740f, 975f, 1 shl 12, "4"),
                    key(500f, 1090f, 1 shl 7, "GO", 0xFFE8E8E2.toInt(), 0xFF2E8A3E.toInt()),
                    Control(Kind.SWITCH, 790f, 1090f, 24f, color = 0xFFD8D8D2.toInt(), option = 0, vertical = true, positions = listOf("PROG", "RUN"),
                        labelColor = 0xFFF2F2F2.toInt(), labelSize = 22f),
                ),
                leds = listOf(
                    Led(LedKind.ROUND, 0, 0, 330f, 170f, 30f, 0xFFF2C230.toInt(), "◀", 0xFF1A1A1A.toInt()),
                    Led(LedKind.ROUND, 0, 1, 500f, 150f, 36f, 0xFF3AD25A.toInt(), "▲", 0xFF1A1A1A.toInt()),
                    Led(LedKind.ROUND, 0, 2, 670f, 170f, 30f, 0xFFF2C230.toInt(), "▶", 0xFF1A1A1A.toInt()),
                ),
                drawBody = { c, p, s ->
                    // wheels: dark tyres with grey hubs
                    for ((x, y) in listOf(150f to 300f, 850f to 300f, 150f to 1060f, 850f to 1060f)) {
                        p.color = 0xFF111111.toInt(); c.drawRoundRect(x - 80f, y - 130f, x + 80f, y + 130f, 36f, 36f, p)
                        p.color = 0xFF2A2A2A.toInt(); for (i in 0 until 7) c.drawRect(x - 80f, y - 120f + i * 36f, x + 80f, y - 108f + i * 36f, p)
                        p.color = 0xFFB8BAB8.toInt(); c.drawRoundRect(if (x < 500f) x + 50f else x - 80f, y - 60f, if (x < 500f) x + 80f else x - 50f, y + 60f, 10f, 10f, p)
                    }
                    // grey front bumper and the black body
                    p.color = 0xFFB8BAB6.toInt(); c.drawRoundRect(230f, 40f, 770f, 100f, 20f, 20f, p)
                    p.color = 0xFF1C1C1E.toInt(); c.drawRoundRect(210f, 70f, 790f, 1260f, 70f, 70f, p)
                    // bonnet
                    p.color = 0xFF262628.toInt(); c.drawRoundRect(240f, 90f, 760f, 300f, 40f, 40f, p)
                    // roof with the grey-white stripe over the orange cab
                    p.color = 0xFFE85A1E.toInt(); c.drawRoundRect(250f, 300f, 750f, 640f, 24f, 24f, p)
                    p.color = 0xFF2A2A2C.toInt(); c.drawRoundRect(240f, 330f, 760f, 470f, 20f, 20f, p)
                    p.color = 0xFFE6E6E2.toInt(); c.drawRect(420f, 330f, 580f, 470f, p)
                    p.color = 0xFFC0C0BC.toInt(); c.drawRect(380f, 330f, 420f, 470f, p); c.drawRect(580f, 330f, 620f, 470f, p)
                    p.color = 0xFFF47A2E.toInt(); c.drawRoundRect(290f, 500f, 470f, 620f, 18f, 18f, p); c.drawRoundRect(530f, 500f, 710f, 620f, 18f, 18f, p)
                    // the rear deck with the keys, red tail lights and grey back bumper
                    p.color = 0xFF151516.toInt(); c.drawRoundRect(230f, 680f, 770f, 1170f, 20f, 20f, p)
                    p.color = 0xFFD8302A.toInt(); c.drawRoundRect(212f, 1150f, 262f, 1250f, 8f, 8f, p); c.drawRoundRect(738f, 1150f, 788f, 1250f, 8f, 8f, p)
                    p.color = 0xFFB8BAB6.toInt(); c.drawRoundRect(230f, 1250f, 770f, 1300f, 18f, 18f, p)
                    // two grey jerry cans on the tail
                    p.color = 0xFF9EA2A0.toInt(); c.drawRoundRect(330f, 1180f, 460f, 1260f, 10f, 10f, p); c.drawRoundRect(540f, 1180f, 670f, 1260f, 10f, 10f, p)
                    s.color = 0xFF7A7E7C.toInt(); s.strokeWidth = 4f
                    c.drawLine(350f, 1200f, 440f, 1240f, s); c.drawLine(560f, 1200f, 650f, 1240f, s)
                    // the orange flag on its whip
                    s.color = 0xFFDADADA.toInt(); s.strokeWidth = 4f; c.drawLine(735f, 700f, 735f, 560f, s)
                    p.color = 0xFFF05A1E.toInt(); c.drawPath(Path().apply { moveTo(737f, 560f); lineTo(830f, 590f); lineTo(737f, 625f); close() }, p)
                },
            )
        }

        /** Playskool Alphie (1978), from the box: the blue robot with the button at its neck, the
         *  five LEDs down its chest over the coloured stripes, the question arm (left) and answer
         *  arm (right) that slide along the stripes, and the activity selector at its waist. */
        private fun alphie() = HhSkin(
            1000f, 1320f, 0xFF0E1428.toInt(),
            screen = RectF(), bezel = 0, bezelPad = 0f,
            menu = PointF(500f, 1290f),
            controls = listOf(
                Control(Kind.BUTTON, 500f, 338f, 44f, color = 0xFFF4F4F4.toInt(), base = 0xFF1E6FB0.toInt(), bit = 0x01),
                Control(Kind.SWITCH, 255f, 675f, 46f, color = 0xFFF6D02A.toInt(), option = 0, vertical = true,
                    positions = listOf("", "", "", "", ""), label = "QUESTION", labelColor = 0xFFE8F2FF.toInt(), labelSize = 22f),
                Control(Kind.SWITCH, 745f, 675f, 46f, color = 0xFFF6D02A.toInt(), option = 1, vertical = true,
                    positions = listOf("", "", "", "", ""), label = "ANSWER", labelColor = 0xFFE8F2FF.toInt(), labelSize = 22f),
                Control(Kind.SWITCH, 500f, 990f, 40f, color = 0xFFF6D02A.toInt(), option = 2,
                    positions = listOf("?", "☾", "★", "♪"), labelColor = 0xFFE8F2FF.toInt(), labelSize = 26f),
            ),
            leds = (0 until 5).map { Led(LedKind.ROUND, 0, it, 500f, 465f + it * 92f, 20f, 0xFFFF3020.toInt()) },
            drawBody = { c, p, s ->
                // antenna and head
                p.color = 0xFFD8302A.toInt(); c.drawRoundRect(465f, 18f, 535f, 80f, 14f, 14f, p)
                p.color = 0xFF2C8BD2.toInt(); c.drawRoundRect(320f, 60f, 680f, 300f, 46f, 46f, p)
                p.color = 0xFF1E6FB0.toInt(); c.drawCircle(305f, 180f, 42f, p); c.drawCircle(695f, 180f, 42f, p)
                p.color = 0xFF7CC4F0.toInt(); c.drawRoundRect(360f, 100f, 640f, 265f, 30f, 30f, p)
                for (ex in listOf(430f, 570f)) {
                    p.color = 0xFFF2A21C.toInt(); c.drawCircle(ex, 170f, 52f, p)
                    p.color = 0xFFFFE07A.toInt(); c.drawCircle(ex, 170f, 40f, p)
                    p.color = 0xFF3A3A9A.toInt(); c.drawCircle(ex, 176f, 26f, p)
                    p.color = Color.WHITE; c.drawCircle(ex - 8f, 166f, 7f, p)
                }
                p.color = 0xFFF2A21C.toInt(); c.drawRoundRect(450f, 228f, 550f, 250f, 10f, 10f, p)
                // arms
                p.color = 0xFFD8302A.toInt()
                c.drawRoundRect(50f, 560f, 160f, 640f, 18f, 18f, p); c.drawRoundRect(840f, 560f, 950f, 640f, 18f, 18f, p)
                // body frame and the striped panel
                p.color = 0xFF2C8BD2.toInt(); c.drawRoundRect(150f, 380f, 850f, 1060f, 60f, 60f, p)
                p.color = 0xFFF2F2F2.toInt(); c.drawRoundRect(205f, 418f, 795f, 935f, 24f, 24f, p)
                val stripes = intArrayOf(0xFF3EA84A.toInt(), 0xFFD8302A.toInt(), 0xFFF28A1C.toInt(), 0xFF7A3A9A.toInt(), 0xFF2A7AD2.toInt())
                for (i in 0 until 5) { p.color = stripes[i]; c.drawRect(222f, 430f + i * 92f + 8f, 778f, 430f + (i + 1) * 92f - 8f, p) }
                // the chest column with the LED housings and the speaker rings
                p.color = 0xFF2C8BD2.toInt(); c.drawRoundRect(440f, 400f, 560f, 940f, 20f, 20f, p)
                p.color = 0xFF16161A.toInt(); for (i in 0 until 5) c.drawRoundRect(462f, 430f + i * 92f + 4f, 538f, 430f + (i + 1) * 92f - 4f, 18f, 18f, p)
                s.color = 0xEEFFFFFF.toInt(); s.strokeWidth = 5f
                for (rr in listOf(70f, 90f, 110f)) {
                    c.drawArc(RectF(500f - rr, 649f - rr, 500f + rr, 649f + rr), 140f, 80f, false, s)
                    c.drawArc(RectF(500f - rr, 649f - rr, 500f + rr, 649f + rr), -40f, 80f, false, s)
                }
                // waist slot for the activity selector
                p.color = 0xFF16161A.toInt(); c.drawRoundRect(320f, 955f, 680f, 1000f, 20f, 20f, p)
                // legs with red and white bands
                for (lx in listOf(230f, 560f)) {
                    p.color = 0xFF2C8BD2.toInt(); c.drawRoundRect(lx, 1060f, lx + 210f, 1250f, 26f, 26f, p)
                    for (b in 0 until 3) { p.color = if (b % 2 == 0) 0xFFD8302A.toInt() else 0xFFF2F2F2.toInt(); c.drawRect(lx + 10f, 1150f + b * 26f, lx + 200f, 1172f + b * 26f, p) }
                }
            },
        )

        /** Coleco Amaze-A-Tron (1978), from a photo: white case, blue top with the 5 x 5 numbered
         *  squares, the red 2-digit LED display, the red and green player LEDs, the OFF / ON switch,
         *  and the blue GAME START and green GAME SELECT buttons. */
        private fun amazeATron(): HhSkin {
            val squares = (0 until 25).map { n ->
                val col = n % 5; val row = n / 5
                Control(Kind.BUTTON, 200f + col * 150f, 175f + row * 125f, 40f, color = 0xFFF4F4F2.toInt(), bit = 1 shl n,
                    bw = 118f, bh = 98f, face = "${n + 1}", faceColor = 0xFF1E3A8A.toInt(), faceSize = 50f, shine = false)
            }
            return HhSkin(
                1000f, 1320f, 0xFF2A4A9A.toInt(),
                screen = RectF(), bezel = 0, bezelPad = 0f,
                menu = PointF(500f, 1290f),
                controls = squares + listOf(
                    Control(Kind.SWITCH, 700f, 925f, 26f, color = 0xFF2A2A2A.toInt(), option = 6, positions = listOf("OFF", "ON"), initial = 1,
                        labelColor = 0xFFE8E8E8.toInt(), labelSize = 22f, sets = listOf(listOf(7 to 1), listOf(7 to 0))),
                    Control(Kind.BUTTON, 300f, 1085f, 40f, color = 0xFF1E5AC8.toInt(), bit = 1 shl 26, bw = 110f, bh = 100f,
                        label = "GAME\nSTART".replace("\n", " "), labelColor = 0xFFE8E8E8.toInt(), labelSize = 24f),
                    Control(Kind.BUTTON, 440f, 1085f, 40f, color = 0xFF22A050.toInt(), bit = 1 shl 25, bw = 110f, bh = 100f,
                        label = "GAME SELECT", labelColor = 0xFFE8E8E8.toInt(), labelSize = 24f),
                ),
                leds = listOf(
                    Led(LedKind.ROUND, 0, 0, 240f, 925f, 16f, 0xFFFF3020.toInt()),
                    Led(LedKind.ROUND, 1, 0, 340f, 925f, 16f, 0xFF30E050.toInt()),
                    Led(LedKind.DIGIT, 3, 0, 700f, 830f, 60f, 0xFFFF2A20.toInt()),
                    Led(LedKind.DIGIT, 2, 0, 750f, 830f, 60f, 0xFFFF2A20.toInt()),
                ),
                drawBody = { c, p, _ ->
                    // white case
                    p.color = 0xFFCFCFCF.toInt(); c.drawRoundRect(70f, 40f, 930f, 1250f, 50f, 50f, p)
                    p.color = 0xFFF6F6F4.toInt(); c.drawRoundRect(78f, 46f, 922f, 1238f, 46f, 46f, p)
                    // blue top
                    p.color = 0xFF2449A8.toInt(); c.drawRoundRect(105f, 90f, 895f, 780f, 26f, 26f, p)
                    p.color = 0xFF1C3C90.toInt(); for (n in 0 until 25) { val x = 200f + (n % 5) * 150f; val y = 175f + (n / 5) * 125f; c.drawRect(x - 66f, y - 56f, x + 66f, y + 56f, p) }
                    // display strip
                    p.color = 0xFF151515.toInt(); c.drawRect(105f, 790f, 895f, 870f, p)
                    p.color = 0xFF2A0606.toInt(); c.drawRoundRect(650f, 795f, 800f, 865f, 6f, 6f, p)
                    // black control panel
                    p.color = 0xFF151515.toInt(); c.drawRoundRect(140f, 885f, 880f, 1200f, 18f, 18f, p)
                    p.color = 0xFF202020.toInt(); c.drawRect(140f, 965f, 880f, 975f, p)
                },
            )
        }

        /** Milton Bradley Electronic Arcade Mania (1983), from the box: "The Machine", a small black
         *  arcade cabinet with the game slide over 9 LEDs, and three rows of buttons: orange 1 2 3;
         *  red Run Amuk, yellow, blue Sneak Attack; green Alien Raiders, yellow, purple Rattler. */
        private fun arcadeMania() = HhSkin(
            800f, 1320f, 0xFF120E1E.toInt(),
            screen = RectF(), bezel = 0, bezelPad = 0f,
            menu = PointF(400f, 1290f),
            controls = listOf(
                Control(Kind.BUTTON, 270f, 790f, 40f, color = 0xFFF28A1C.toInt(), bit = 0x001, bw = 112f, bh = 92f, face = "1", faceColor = Color.WHITE, faceSize = 54f),
                Control(Kind.BUTTON, 400f, 790f, 40f, color = 0xFFF28A1C.toInt(), bit = 0x002, bw = 112f, bh = 92f, face = "2", faceColor = Color.WHITE, faceSize = 54f),
                Control(Kind.BUTTON, 530f, 790f, 40f, color = 0xFFF28A1C.toInt(), bit = 0x004, bw = 112f, bh = 92f, face = "3", faceColor = Color.WHITE, faceSize = 54f),
                Control(Kind.BUTTON, 270f, 905f, 40f, color = 0xFFC03232.toInt(), bit = 0x008, bw = 112f, bh = 92f, face = "RUN\nAMUK", faceSize = 22f),
                Control(Kind.BUTTON, 400f, 905f, 40f, color = 0xFFF2D22A.toInt(), bit = 0x010, bw = 112f, bh = 92f),
                Control(Kind.BUTTON, 530f, 905f, 40f, color = 0xFF2640C0.toInt(), bit = 0x020, bw = 112f, bh = 92f, face = "SNEAK\nATTACK", faceSize = 20f),
                Control(Kind.BUTTON, 270f, 1020f, 40f, color = 0xFF269A34.toInt(), bit = 0x040, bw = 112f, bh = 92f, face = "Alien\nRaiders", faceSize = 21f),
                Control(Kind.BUTTON, 400f, 1020f, 40f, color = 0xFFF2D22A.toInt(), bit = 0x080, bw = 112f, bh = 92f),
                Control(Kind.BUTTON, 530f, 1020f, 40f, color = 0xFFB24080.toInt(), bit = 0x100, bw = 112f, bh = 92f, face = "Rattler", faceSize = 22f),
            ),
            leds = (0 until 9).map { Led(LedKind.ROUND, 0, it, 280f + (it % 3) * 120f, 345f + (it / 3) * 105f, 22f, 0xFFFF6A10.toInt()) },
            drawBody = { c, p, s ->
                // the cabinet
                p.color = 0xFF050505.toInt(); c.drawRoundRect(150f, 50f, 650f, 1240f, 30f, 30f, p)
                p.color = 0xFF141414.toInt(); c.drawRoundRect(160f, 60f, 640f, 1230f, 26f, 26f, p)
                // marquee slot (the slide's title shows here; drawn blank)
                p.color = 0xFF1E3A1E.toInt(); c.drawRoundRect(205f, 95f, 595f, 225f, 12f, 12f, p)
                p.color = 0x2290FF90; c.drawRoundRect(215f, 105f, 585f, 215f, 10f, 10f, p)
                // the slide window over the LEDs
                p.color = 0xFF2A0E06.toInt(); c.drawRoundRect(205f, 265f, 595f, 610f, 14f, 14f, p)
                s.color = 0xFF3A1A10.toInt(); s.strokeWidth = 3f
                for (i in 0 until 3) for (j in 0 until 3) c.drawCircle(280f + j * 120f, 345f + i * 105f, 40f, s)
                // vent ridges
                p.color = 0xFF0A0A0A.toInt(); for (i in 0 until 4) c.drawRoundRect(215f, 640f + i * 18f, 585f, 650f + i * 18f, 4f, 4f, p)
                // button deck
                p.color = 0xFF0C0C0C.toInt(); c.drawRoundRect(195f, 725f, 605f, 1085f, 16f, 16f, p)
            },
        )

        /** Tomy Alien Chase (1984), from a photo: a cream base with a dark grey control strip
         *  (POWER, SOUND, LEVEL and PLAYER slide switches, the joystick), and the dark grey
         *  box on top holding the two-sided VFD beside a printed card (drawn without its text). */
        private fun alienChase() = HhSkin(
            1000f, 1150f, 0xFF8E9296.toInt(),
            screen = RectF(540f, 70f, 790f, 700f), bezel = 0xFF101010.toInt(), bezelPad = 10f,
            menu = PointF(500f, 1118f),
            controls = listOf(
                Control(Kind.SWITCH, 210f, 915f, 22f, color = 0xFFF26B1D.toInt(), option = 4, vertical = true,
                    positions = listOf("", ""), initial = 0, label = "POWER", labelColor = 0xFFE8E4D8.toInt(), labelSize = 20f,
                    sets = listOf(listOf(7 to 0), listOf(7 to 1))),
                Control(Kind.SWITCH, 300f, 915f, 22f, color = 0xFF6E6E6E.toInt(), option = 3, vertical = true,
                    positions = listOf("", ""), initial = 0, label = "SOUND", labelColor = 0xFFE8E4D8.toInt(), labelSize = 20f,
                    sets = listOf(listOf(5 to 0), listOf(5 to 1))),
                Control(Kind.SWITCH, 390f, 915f, 22f, color = 0xFFB8B8B8.toInt(), option = 2, vertical = true,
                    positions = listOf("", ""), initial = 1, label = "LEVEL", labelColor = 0xFFE8E4D8.toInt(), labelSize = 20f,
                    sets = listOf(listOf(1 to 1), listOf(1 to 0))),
                Control(Kind.SWITCH, 480f, 915f, 22f, color = 0xFFB8B8B8.toInt(), option = 6, vertical = true,
                    positions = listOf("", ""), initial = 1, label = "PLAYER", labelColor = 0xFFE8E4D8.toInt(), labelSize = 20f,
                    sets = listOf(listOf(0 to 1), listOf(0 to 0))),
                Control(Kind.STICK, 760f, 900f, 90f, color = 0xFF151515.toInt(), base = 0xFF2C2E31.toInt(), eightWay = false),
            ),
            drawBody = { c, p, s ->
                // cream base
                p.color = 0xFF2A2A2A.toInt(); c.drawRoundRect(70f, 1050f, 930f, 1090f, 12f, 12f, p)
                p.shader = LinearGradient(0f, 720f, 0f, 1060f, intArrayOf(0xFFF3EBCF.toInt(), 0xFFE6DCBC.toInt()), null, Shader.TileMode.CLAMP)
                c.drawRoundRect(60f, 720f, 940f, 1060f, 36f, 36f, p); p.shader = null
                // control strip
                p.color = 0xFF3A3C40.toInt(); c.drawRoundRect(120f, 800f, 880f, 1018f, 10f, 10f, p)
                p.color = 0xFF2E3034.toInt(); c.drawRect(600f, 800f, 604f, 1018f, p)
                val t = Paint(Paint.ANTI_ALIAS_FLAG).apply { textAlign = Paint.Align.CENTER; typeface = Typeface.DEFAULT_BOLD; color = 0xFFE8E4D8.toInt(); textSize = 17f }
                for ((x, top, bot) in listOf(Triple(210f, "ON", "OFF"), Triple(300f, "ON", "OFF"), Triple(390f, "PRO", "AMA"), Triple(480f, "TWO", "ONE"))) {
                    c.drawText(top, x, 866f, t); c.drawText(bot, x, 978f, t)
                }
                t.textSize = 30f; c.drawText("1 PLAYER SIDE", 345f, 1006f, t)
                t.textSize = 20f; c.drawText("START", 760f, 820f, t); c.drawText("GAME 0,1,2,3", 760f, 990f, t)
                // the display box
                p.color = 0xFF2F3134.toInt(); c.drawRoundRect(110f, 30f, 890f, 760f, 14f, 14f, p)
                p.color = 0xFF46494D.toInt(); c.drawRect(110f, 30f, 890f, 46f, p)
                // printed card beside the screen (no text): white grid, blue and pink bands
                p.color = 0xFFF2F2F4.toInt(); c.drawRect(150f, 70f, 520f, 700f, p)
                s.color = 0xFFC9C3E0.toInt(); s.strokeWidth = 2f
                var x = 150f; while (x <= 520f) { c.drawLine(x, 70f, x, 700f, s); x += 28f }
                var y = 70f; while (y <= 700f) { c.drawLine(150f, y, 520f, y, s); y += 28f }
                p.color = 0xFF5160C8.toInt(); c.drawRect(150f, 82f, 520f, 128f, p); c.drawRect(150f, 640f, 520f, 688f, p)
                p.color = 0xFFC8407A.toInt(); c.drawRect(150f, 340f, 520f, 384f, p)
                p.color = 0xFF5160C8.toInt(); c.drawRect(800f, 82f, 860f, 128f, p); c.drawRect(800f, 640f, 860f, 688f, p)
                p.color = 0xFFC8407A.toInt(); c.drawRect(800f, 340f, 860f, 384f, p)
                // the dark window over both
                p.color = 0x22000000; c.drawRect(150f, 70f, 860f, 700f, p)
            },
        )

        /** Coleco Alien Attack (1981), from a photo: orange case with wings and black grilles,
         *  a black front panel with the smoked VFD window, a silver strip with the
         *  SKILL 1 / OFF / SKILL 2 slide, orange FIRE and teal MOVE paddles, and the
         *  joystick disc with its four arrows. */
        private fun bambinoBoxing(): HhSkin {
            // Bambino Knock-Em Out Boxing (from a photo): a tan case shaped like a wide hat - the
            // raised black centre with the title strip, the cyan tube behind a blue filter, a
            // grille, the players / skill switches and the red START / RESET key - and a brown
            // key panel on each wing with six green keys (TWO PLAYER left, ONE PLAYER right).
            // Input bits: P1 high / medium / low / normal / back / ducking 0x1-0x20, P2 0x40-0x800,
            // start 0x1000; option 0 players, 1 skill, 7 power.
            val green = 0xFF9CCB2E.toInt(); val brown = 0xFF4A2A1A.toInt(); val label = 0xFFF2EEE0.toInt()
            fun key(x: Float, y: Float, bit: Int, name: String) = Control(Kind.BUTTON, x, y, 34f, color = green, bit = bit, bw = 104f, bh = 66f,
                label = name, labelAbove = true, labelColor = label, labelSize = 22f, shine = false)
            return HhSkin(
                1600f, 1000f, 0xFFE8DCDC.toInt(),
                screen = RectF(530f, 250f, 1070f, 399f), bezel = 0xFF06100E.toInt(), bezelPad = 12f,
                menu = PointF(800f, 925f),
                landscape = true,
                controls = listOf(
                    // ONE PLAYER (right)
                    key(1245f, 700f, 0x1, "HIGH"), key(1245f, 800f, 0x2, "MEDIUM"), key(1245f, 900f, 0x4, "LOW"),
                    key(1405f, 650f, 0x10, "BACK"), key(1405f, 750f, 0x8, "NORMAL"), key(1405f, 850f, 0x20, "DUCKING"),
                    // TWO PLAYER (left)
                    key(195f, 700f, 0x400, "BACK"), key(195f, 800f, 0x200, "NORMAL"), key(195f, 900f, 0x800, "DUCKING"),
                    key(355f, 650f, 0x40, "HIGH"), key(355f, 750f, 0x80, "MEDIUM"), key(355f, 850f, 0x100, "LOW"),
                    Control(Kind.BUTTON, 930f, 560f, 34f, color = 0xFFF04A2A.toInt(), bit = 0x1000, bw = 110f, bh = 64f,
                        label = "START/RESET", labelAbove = true, labelColor = label, labelSize = 22f, shine = false),
                    Control(Kind.SWITCH, 680f, 520f, 16f, color = 0xFFDADADA.toInt(), option = 0,
                        positions = listOf("1", "2"), initial = 0, labelColor = label, labelSize = 20f,
                        plate = 0xFF1A1A1A.toInt(), plateW = 110f, plateH = 40f),
                    Control(Kind.SWITCH, 680f, 620f, 16f, color = 0xFFDADADA.toInt(), option = 6,
                        positions = listOf("1", "OFF", "2"), initial = 0, labelColor = label, labelSize = 20f,
                        plate = 0xFF1A1A1A.toInt(), plateW = 160f, plateH = 40f,
                        sets = listOf(listOf(1 to 0, 7 to 0), listOf(7 to 1), listOf(1 to 1, 7 to 0))),
                ),
                drawBody = { c, p, s ->
                    val body = Path().apply {
                        moveTo(590f, 70f); quadTo(800f, 50f, 1010f, 70f); quadTo(1050f, 75f, 1055f, 120f)
                        lineTo(1080f, 420f); quadTo(1090f, 470f, 1150f, 470f); lineTo(1480f, 470f); quadTo(1540f, 470f, 1545f, 530f)
                        lineTo(1570f, 930f); quadTo(1570f, 975f, 1520f, 975f); lineTo(80f, 975f); quadTo(30f, 975f, 30f, 930f)
                        lineTo(55f, 530f); quadTo(60f, 470f, 120f, 470f); lineTo(450f, 470f); quadTo(510f, 470f, 520f, 420f)
                        lineTo(545f, 120f); quadTo(550f, 75f, 590f, 70f); close()
                    }
                    p.color = 0x44000000; c.save(); c.translate(10f, 14f); c.drawPath(body, p); c.restore()
                    p.shader = LinearGradient(0f, 60f, 0f, 980f, intArrayOf(0xFFF0D898.toInt(), 0xFFE2C47E.toInt(), 0xFFCFAE68.toInt()),
                        floatArrayOf(0f, 0.6f, 1f), Shader.TileMode.CLAMP)
                    c.drawPath(body, p); p.shader = null
                    p.color = 0xFF6A3A24.toInt(); c.drawRect(60f, 960f, 1540f, 975f, p)
                    s.color = 0xFFB8985A.toInt(); s.strokeWidth = 5f; c.drawPath(body, s)
                    // the raised black centre
                    p.color = 0xFFD8BC78.toInt(); c.drawRoundRect(565f, 95f, 1035f, 730f, 40f, 40f, p)
                    p.color = 0xFF0A0C0C.toInt(); c.drawRoundRect(590f, 120f, 1010f, 705f, 30f, 30f, p)
                    // title strip
                    p.color = 0xFF14302C.toInt(); c.drawRect(560f, 160f, 1040f, 225f, p)
                    val t = Paint(Paint.ANTI_ALIAS_FLAG).apply { textAlign = Paint.Align.CENTER; typeface = Typeface.DEFAULT_BOLD; color = Color.WHITE; textSize = 44f }
                    c.drawText("Boxing", 800f, 208f, t)
                    // grille under the tube
                    p.color = 0xFF1C1E1E.toInt()
                    for (i in 0 until 26) c.drawRoundRect(620f + i * 14.5f, 432f, 628f + i * 14.5f, 470f, 3f, 3f, p)
                    // switch / start panel
                    p.color = 0xFF121414.toInt(); c.drawRoundRect(600f, 485f, 1000f, 690f, 16f, 16f, p)
                    t.textSize = 20f; t.color = label
                    c.drawText("PLAYERS", 680f, 500f, t); c.drawText("SKILL LEVEL", 680f, 600f, t)
                    // the two key panels
                    for ((x0, title) in listOf(90f to "TWO PLAYER", 1130f to "ONE PLAYER")) {
                        p.color = 0x33000000; c.drawRoundRect(x0 - 6f, 532f, x0 + 386f, 950f, 22f, 22f, p)
                        p.color = brown; c.drawRoundRect(x0, 540f, x0 + 380f, 945f, 18f, 18f, p)
                        p.color = 0xFFEDE6C8.toInt(); c.drawRoundRect(x0 + 20f, 548f, x0 + 360f, 598f, 10f, 10f, p)
                        t.color = 0xFF2A2018.toInt(); t.textSize = 26f; c.drawText(title, x0 + 190f, 583f, t)
                        // the bracket lines joining the keys of each column
                        s.color = 0xFFEDE6C8.toInt(); s.strokeWidth = 3f
                        val bx = x0 + 190f
                        c.drawLine(bx, 650f, bx, 900f, s); c.drawLine(bx - 30f, 775f, bx + 30f, 775f, s)
                        c.drawLine(x0 + 105f, 935f, x0 + 265f, 935f, s)
                        c.drawLine(x0 + 105f, 925f, x0 + 105f, 935f, s); c.drawLine(x0 + 265f, 925f, x0 + 265f, 935f, s)
                    }
                    // the small blue badge (blank; tap for the menu)
                    p.color = 0xFF2E8ED8.toInt(); c.drawRoundRect(730f, 900f, 870f, 950f, 6f, 6f, p)
                    s.color = 0xFFDDEEFF.toInt(); s.strokeWidth = 2f; c.drawRoundRect(736f, 906f, 864f, 944f, 4f, 4f, s)
                },
            )
        }

        private fun bambinoSoccer(): HhSkin {
            // from a photo: a wide beige hexagonal case with ribbed bands top and bottom, the tube
            // lying sideways in the middle behind a green printed pitch, the goalkeeper's orange
            // panel (up / down) on the left, two slide switches under the tube's left end, and the
            // ball-carrier's orange panel on the right - a four-way diamond with the red SHOOT and
            // DISPLAY (banana shot) squares beside it. The tube's top end (the keeper's goal) is on
            // the left, so the core's directions are turned: carrier left = 8, up = 1, right = 2,
            // down = 4; keeper up = 0x20, down = 0x10.
            val orange = 0xFFE2622A.toInt(); val key = 0xFF1C1C1C.toInt(); val red = 0xFFA4161A.toInt()
            fun arrow(x: Float, y: Float, bit: Int, f: String) =
                Control(Kind.BUTTON, x, y, 46f, color = key, bit = bit, bw = 92f, bh = 92f, face = f, faceColor = 0xFFF2B21E.toInt(), faceSize = 34f)
            return HhSkin(
                1700f, 1000f, 0xFF1C1A16.toInt(),
                screen = RectF(470f, 380f, 1230f, 600f), bezel = 0xFF0A0C0A.toInt(), bezelPad = 10f,
                menu = PointF(850f, 930f), landscape = true, screenRotate = -90,
                controls = listOf(
                    arrow(225f, 380f, 0x20, "\u25B2"), arrow(225f, 600f, 0x10, "\u25BC"),
                    Control(Kind.SWITCH, 545f, 760f, 18f, color = 0xFF2A2A2A.toInt(), option = 0,
                        positions = listOf("1", "2"), initial = 0, labelColor = 0xFF5A4A36.toInt(), labelSize = 20f,
                        vertical = true, plate = 0xFF3A3026.toInt(), plateW = 44f, plateH = 100f),
                    Control(Kind.SWITCH, 640f, 760f, 18f, color = 0xFF2A2A2A.toInt(), option = 1,
                        positions = listOf("1", "2"), initial = 0, labelColor = 0xFF5A4A36.toInt(), labelSize = 20f,
                        vertical = true, plate = 0xFF3A3026.toInt(), plateW = 44f, plateH = 100f),
                    Control(Kind.BUTTON, 1355f, 330f, 40f, color = red, bit = 0x40, bw = 70f, bh = 70f,
                        label = "SHOOT", labelColor = 0xFF2A1A0E.toInt(), labelSize = 20f, labelAbove = true),
                    Control(Kind.BUTTON, 1355f, 650f, 40f, color = red, bit = 0x80, bw = 70f, bh = 70f,
                        label = "DISPLAY", labelColor = 0xFF2A1A0E.toInt(), labelSize = 20f),
                    arrow(1490f, 340f, 0x1, "\u25B2"), arrow(1400f, 490f, 0x8, "\u25C0"),
                    arrow(1580f, 490f, 0x2, "\u25B6"), arrow(1490f, 640f, 0x4, "\u25BC"),
                ),
                drawBody = { c, p, st ->
                    val body = Path().apply {
                        moveTo(250f, 90f); lineTo(1450f, 90f); lineTo(1660f, 300f); lineTo(1660f, 700f)
                        lineTo(1450f, 910f); lineTo(250f, 910f); lineTo(40f, 700f); lineTo(40f, 300f); close()
                    }
                    p.color = 0x66000000; c.save(); c.translate(10f, 14f); c.drawPath(body, p); c.restore()
                    p.shader = LinearGradient(0f, 90f, 0f, 910f, intArrayOf(0xFFE3CDAE.toInt(), 0xFFD6BD98.toInt(), 0xFFC4A983.toInt()),
                        floatArrayOf(0f, 0.5f, 1f), Shader.TileMode.CLAMP)
                    c.drawPath(body, p); p.shader = null
                    st.color = 0xFFAE9572.toInt(); st.strokeWidth = 4f; c.drawPath(body, st)
                    // ribbed bands over the tube and the raised centre deck
                    st.color = 0xFFBFA580.toInt(); st.strokeWidth = 5f
                    for (i in 0 until 4) { c.drawLine(560f, 130f + i * 26f, 1140f, 130f + i * 26f, st); c.drawLine(560f, 790f + i * 26f, 1140f, 790f + i * 26f, st) }
                    st.color = 0xFFB59D78.toInt(); st.strokeWidth = 3f
                    c.drawLine(420f, 95f, 420f, 905f, st); c.drawLine(1280f, 95f, 1280f, 905f, st)
                    // the printed pitch round the tube
                    p.color = 0xFF0E1A10.toInt(); c.drawRect(440f, 250f, 1260f, 730f, p)
                    st.color = 0xFF2E8A44.toInt(); st.strokeWidth = 6f
                    for (i in 0 until 6) {
                        val inset = 12f + i * 16f
                        c.drawRoundRect(440f + inset, 250f + inset, 1260f - inset, 730f - inset, 30f, 30f, st)
                    }
                    p.color = 0xFF0E1A10.toInt(); c.drawRect(462f, 372f, 1238f, 608f, p)
                    val t = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF5AC070.toInt(); textSize = 20f
                        typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD) }
                    c.drawText("1 HOME      SCORE      VISITOR", 640f, 345f, t)
                    c.drawText("2 HALF      TIME REMAINING", 660f, 650f, t)
                    // the two orange control panels
                    p.color = orange
                    c.drawRoundRect(125f, 270f, 325f, 710f, 18f, 18f, p)
                    c.drawRoundRect(1295f, 250f, 1645f, 730f, 18f, 18f, p)
                    p.color = 0xFF8A3A18.toInt()
                    c.drawRoundRect(145f, 290f, 305f, 690f, 12f, 12f, st.apply { color = 0xFF9A4420.toInt(); strokeWidth = 4f })
                    val l = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF2A1A0E.toInt(); textSize = 20f; textAlign = Paint.Align.CENTER
                        typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD) }
                    c.save(); c.rotate(-90f, 110f, 490f); c.drawText("GOALKEEPER", 110f, 490f, l); c.restore()
                    c.drawText("BALL CARRIER", 1490f, 760f, l)
                    c.drawText("SKILL", 545f, 690f, l); c.drawText("PLAYERS", 640f, 690f, l)
                },
            )
        }

        private fun bambinoSafari(): HhSkin {
            // from a photo: a round olive-green case with the tube behind a dark trapezoid window
            // ringed with grooves, and a khaki control deck at the front: the slide switch and a
            // striped red indicator on the left, the four arrow keys in a cross and the orange FIRE
            // key on the right. Bits: right 1, up 2, down 4, left 8, fire 0x10; option 0 difficulty 1-3.
            val olive = 0xFFA4AA34.toInt(); val deck = 0xFFC4BE86.toInt(); val ink = 0xFF4A4426.toInt()
            fun arrow(x: Float, y: Float, bit: Int, f: String) =
                Control(Kind.BUTTON, x, y, 44f, color = 0xFFB0A66E.toInt(), bit = bit, bw = 88f, bh = 80f, face = f, faceColor = 0xFFC2301E.toInt(), faceSize = 32f)
            return HhSkin(
                1000f, 1500f, 0xFF16140E.toInt(),
                screen = RectF(410f, 150f, 590f, 930f), bezel = 0xFF101208.toInt(), bezelPad = 10f,
                menu = PointF(500f, 1440f),
                controls = listOf(
                    Control(Kind.SWITCH, 245f, 1085f, 18f, color = 0xFF222222.toInt(), option = 0,
                        positions = listOf("1", "2", "3"), initial = 0, labelColor = ink, labelSize = 20f,
                        plate = 0xFF3A361E.toInt(), plateW = 130f, plateH = 40f),
                    Control(Kind.BUTTON, 770f, 1085f, 44f, color = 0xFFF06A1E.toInt(), bit = 0x10, bw = 110f, bh = 76f,
                        label = "FIRE", labelColor = ink, labelSize = 22f),
                    arrow(530f, 1085f, 0x2, "\u25B2"), arrow(420f, 1185f, 0x8, "\u25C0"),
                    arrow(640f, 1185f, 0x1, "\u25B6"), arrow(530f, 1285f, 0x4, "\u25BC"),
                ),
                drawBody = { c, p, st ->
                    p.color = 0x66000000; c.drawOval(52f, 74f, 968f, 1424f, p)
                    p.shader = RadialGradient(430f, 500f, 760f, intArrayOf(0xFFC0C64A.toInt(), olive, 0xFF7E8424.toInt()),
                        floatArrayOf(0f, 0.55f, 1f), Shader.TileMode.CLAMP)
                    c.drawOval(40f, 60f, 960f, 1410f, p); p.shader = null
                    st.color = 0xFF6E7420.toInt(); st.strokeWidth = 5f; c.drawOval(40f, 60f, 960f, 1410f, st)
                    // the dark trapezoid window with its grooves
                    val win = Path().apply { moveTo(330f, 110f); lineTo(670f, 110f); lineTo(790f, 970f); lineTo(210f, 970f); close() }
                    p.color = 0xFF22241A.toInt(); c.drawPath(win, p)
                    st.color = 0xFF33362A.toInt(); st.strokeWidth = 4f
                    for (i in 1 until 9) { val y = 970f - i * 30f; c.drawArc(500f - 260f + i * 8f, y - 60f, 500f + 260f - i * 8f, y + 60f, 200f, 140f, false, st) }
                    st.color = 0xFF8E9430.toInt(); st.strokeWidth = 6f; c.drawPath(win, st)
                    // the control deck
                    p.color = deck; c.drawRoundRect(150f, 1010f, 850f, 1350f, 30f, 30f, p)
                    st.color = 0xFF9E9862.toInt(); st.strokeWidth = 4f; c.drawRoundRect(150f, 1010f, 850f, 1350f, 30f, 30f, st)
                    // striped indicator
                    p.color = 0xFFF2E6E6.toInt(); c.drawRect(200f, 1180f, 300f, 1240f, p)
                    p.color = 0xFFD8304A.toInt(); for (i in 0 until 7) c.drawRect(206f + i * 13f, 1184f, 213f + i * 13f, 1236f, p)
                    val t = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = ink; textSize = 20f; textAlign = Paint.Align.CENTER
                        typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD) }
                    c.drawText("SKILL", 245f, 1050f, t)
                },
            )
        }

        private fun bambinoBasketball() = HhSkin(
            1000f, 1500f, 0xFF140A0A.toInt(),
            screen = RectF(150f, 210f, 850f, 385f), bezel = 0xFF0C0606.toInt(), bezelPad = 14f,
            menu = PointF(500f, 1400f),
            controls = listOf(
                Control(Kind.BUTTON, 300f, 500f, 34f, color = 0xFFEDE6D6.toInt(), bit = 0x200,
                    label = "DISPLAY", labelAbove = true, labelColor = Color.WHITE, labelSize = 24f),
                Control(Kind.BUTTON, 700f, 500f, 34f, color = 0xFFEDE6D6.toInt(), bit = 0x100,
                    label = "START", labelAbove = true, labelColor = Color.WHITE, labelSize = 24f),
                // option 0: skill level 1-3
                Control(Kind.SWITCH, 300f, 640f, 20f, color = 0xFFDADADA.toInt(), option = 0,
                    positions = listOf("1", "2", "3"), initial = 0, labelColor = Color.WHITE, labelSize = 22f,
                    plate = 0xFF1A1010.toInt(), plateW = 200f, plateH = 50f),
                // option 1: teams (0 = one player, 1 = two)
                Control(Kind.SWITCH, 700f, 640f, 20f, color = 0xFFDADADA.toInt(), option = 1,
                    positions = listOf("1", "2"), initial = 0, labelColor = Color.WHITE, labelSize = 22f,
                    plate = 0xFF1A1010.toInt(), plateW = 150f, plateH = 50f),
                Control(Kind.BUTTON, 500f, 860f, 58f, color = 0xFFF2C21E.toInt(), bit = 0x01,
                    label = "SHOOT", labelAbove = true, labelColor = Color.WHITE, labelSize = 28f),
                Control(Kind.BUTTON, 300f, 960f, 52f, color = 0xFFEDE6D6.toInt(), bit = 0x04,
                    face = "\u25C0", faceColor = 0xFF8A1A14.toInt(), faceSize = 36f),
                Control(Kind.BUTTON, 700f, 960f, 52f, color = 0xFFEDE6D6.toInt(), bit = 0x08,
                    face = "\u25B6", faceColor = 0xFF8A1A14.toInt(), faceSize = 36f),
                Control(Kind.BUTTON, 270f, 1200f, 52f, color = 0xFF2A2A2A.toInt(), bit = 0x10,
                    label = "LOW", labelAbove = true, labelColor = Color.WHITE, labelSize = 26f),
                Control(Kind.BUTTON, 500f, 1200f, 52f, color = 0xFF2A2A2A.toInt(), bit = 0x20,
                    label = "MEDIUM", labelAbove = true, labelColor = Color.WHITE, labelSize = 26f),
                Control(Kind.BUTTON, 730f, 1200f, 52f, color = 0xFF2A2A2A.toInt(), bit = 0x40,
                    label = "HIGH", labelAbove = true, labelColor = Color.WHITE, labelSize = 26f),
            ),
            drawBody = { c, p, s ->
                // the red hourglass case
                val body = Path().apply {
                    moveTo(110f, 90f); quadTo(110f, 60f, 140f, 60f); lineTo(860f, 60f); quadTo(890f, 60f, 890f, 90f)
                    lineTo(900f, 560f); cubicTo(900f, 700f, 780f, 720f, 780f, 800f)
                    cubicTo(780f, 880f, 920f, 900f, 920f, 1050f); lineTo(930f, 1430f); quadTo(930f, 1460f, 900f, 1460f)
                    lineTo(100f, 1460f); quadTo(70f, 1460f, 70f, 1430f); lineTo(80f, 1050f)
                    cubicTo(80f, 900f, 220f, 880f, 220f, 800f); cubicTo(220f, 720f, 100f, 700f, 100f, 560f); close()
                }
                p.shader = LinearGradient(80f, 0f, 920f, 0f, intArrayOf(0xFFA3140F.toInt(), 0xFFD9261C.toInt(), 0xFFC21E16.toInt(), 0xFF8E110C.toInt()),
                    floatArrayOf(0f, 0.35f, 0.7f, 1f), Shader.TileMode.CLAMP)
                c.drawPath(body, p); p.shader = null
                s.color = 0x55000000; s.strokeWidth = 6f; c.drawPath(body, s)
                // the black visor round the tube
                p.color = 0xFF1A0A0A.toInt(); c.drawRoundRect(120f, 160f, 880f, 440f, 30f, 30f, p)
                p.color = 0x22FFFFFF; c.drawRoundRect(130f, 168f, 870f, 200f, 16f, 16f, p)
                // switch labels
                val t = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE; textSize = 24f; textAlign = Paint.Align.CENTER
                    typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD) }
                c.drawText("SKILL LEVEL", 300f, 590f, t)
                c.drawText("TEAMS", 700f, 590f, t)
                // the lower court panel
                p.color = 0x33000000; c.drawRoundRect(170f, 1090f, 830f, 1300f, 40f, 40f, p)
                c.drawText("DRIBBLE", 500f, 1330f, t)
                c.drawText("BALL CARRIER", 500f, 1050f, t)
            },
        )

        private fun alienAttack() = HhSkin(
            1200f, 1000f, 0xFF120E0A.toInt(),
            screen = RectF(408f, 160f, 798f, 302f), bezel = 0xFF1C0C0A.toInt(), bezelPad = 12f,
            menu = PointF(600f, 960f),
            controls = listOf(
                Control(Kind.SWITCH, 595f, 414f, 22f, color = 0xFFDADADA.toInt(), option = 6,
                    positions = listOf("SKILL 1", "OFF", "SKILL 2"), initial = 0, sideLabels = true,
                    labelColor = 0xFF1A1A1A.toInt(), labelSize = 17f,
                    plate = 0xFFB4B2AC.toInt(), plateW = 476f, plateH = 60f,
                    // option 0: skill (0 = 1, 1 = 2); option 7: power (1 = off)
                    sets = listOf(listOf(0 to 0, 7 to 0), listOf(7 to 1), listOf(0 to 1, 7 to 0))),
                Control(Kind.BUTTON, 466f, 552f, 40f, color = 0xFFEA6A2C.toInt(), bit = 0x20, bw = 158f, bh = 74f,
                    label = "FIRE", labelAbove = true, labelColor = Color.WHITE, labelSize = 26f),
                Control(Kind.BUTTON, 460f, 652f, 40f, color = 0xFF2E9AA8.toInt(), bit = 0x10, bw = 160f, bh = 76f,
                    label = "MOVE", labelColor = Color.WHITE, labelSize = 26f),
                Control(Kind.STICK, 730f, 604f, 96f, color = 0xFFEDEBE2.toInt(), base = 0xFF1E1E1E.toInt(), arrows = true, eightWay = true),
            ),
            drawBody = { c, p, s ->
                val body = Path().apply {
                    moveTo(140f, 72f); lineTo(1080f, 72f); quadTo(1098f, 74f, 1100f, 96f)
                    lineTo(1106f, 296f); lineTo(936f, 880f); lineTo(936f, 912f); lineTo(266f, 912f); lineTo(266f, 880f)
                    lineTo(96f, 296f); lineTo(118f, 96f); quadTo(120f, 74f, 140f, 72f); close()
                }
                p.shader = LinearGradient(0f, 72f, 0f, 912f, intArrayOf(0xFFF26A28.toInt(), 0xFFE85E1E.toInt(), 0xFFD9541A.toInt()), null, Shader.TileMode.CLAMP)
                c.drawPath(body, p); p.shader = null
                // the facets beside the panel
                p.color = 0x22FFFFFF
                c.drawPath(Path().apply { moveTo(300f, 72f); lineTo(350f, 72f); lineTo(350f, 880f); lineTo(312f, 880f); close() }, p)
                c.drawPath(Path().apply { moveTo(850f, 72f); lineTo(900f, 72f); lineTo(888f, 880f); lineTo(850f, 880f); close() }, p)
                p.color = 0x18000000
                c.drawPath(Path().apply { moveTo(96f, 296f); lineTo(300f, 330f); lineTo(330f, 880f); lineTo(266f, 880f); close() }, p)
                c.drawPath(Path().apply { moveTo(1106f, 296f); lineTo(900f, 330f); lineTo(870f, 880f); lineTo(936f, 880f); close() }, p)
                // black grilles on the wings
                for (left in listOf(true, false)) {
                    val g = if (left) Path().apply { moveTo(136f, 108f); lineTo(230f, 112f); lineTo(236f, 330f); lineTo(126f, 262f); close() }
                            else Path().apply { moveTo(970f, 112f); lineTo(1064f, 108f); lineTo(1074f, 262f); lineTo(964f, 330f); close() }
                    p.color = 0xFF1A1A1A.toInt(); c.drawPath(g, p)
                    s.color = 0xFF050505.toInt(); s.strokeWidth = 4f
                    for (i in 0 until 6) { val y = 170f + i * 18f; if (left) c.drawLine(140f, y, 228f, y, s) else c.drawLine(972f, y, 1060f, y, s) }
                }
                // the black front panel
                p.color = 0xFF1B1B1B.toInt(); c.drawRect(350f, 72f, 850f, 880f, p)
                p.color = 0xFF101010.toInt(); c.drawRect(350f, 72f, 850f, 80f, p)
                // smoked window round the VFD
                p.color = 0xFF3A1A14.toInt(); c.drawRect(396f, 148f, 810f, 314f, p)
                // FIRE / MOVE recess
                p.color = 0xFF111111.toInt(); c.drawRoundRect(368f, 482f, 560f, 728f, 18f, 18f, p)
                // blank silver name plate
                p.color = 0xFFB4B2AC.toInt(); c.drawRect(340f, 768f, 858f, 832f, p)
                p.color = 0x22000000; c.drawRect(340f, 828f, 858f, 832f, p)
                // the front lip
                p.color = 0xFFC94E16.toInt(); c.drawRect(266f, 880f, 936f, 912f, p)
            },
        )
    }
}
