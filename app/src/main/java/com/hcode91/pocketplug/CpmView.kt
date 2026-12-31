package com.hcode91.pocketplug

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.*
import android.view.HapticFeedbackConstants
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.View
import kotlin.math.abs
import kotlin.math.hypot

/**
 * The white and blue portable CP/M computer of 1982 (from a photo; no maker's name): the screen in its deep black surround,
 * two upright disk drives beside it with the blue pinstripes between, and the keyboard with black keys and a blue edge. Under or beside it a pad for the games that are steered with keys: what its four ways
 * send is chosen with the key that shows them, as every game had its own.
 *
 * Upright: screen, drives, keyboard and pad when there's room, else the keyboard or the pad (KEYS / PAD). Sideways: the
 * screen in the middle with the pad round it, or over the keyboard. The letters are drawn, not scaled, so they stay sharp.
 *
 * The core's frame is a status block (cores/cpm/cpm.h). Keys send ASCII; SHIFT and CTRL stay down for the next key.
 */
@SuppressLint("ViewConstructor", "ClickableViewAccessibility")
class CpmView(ctx: Context) : View(ctx), SkinPicture {

    var onKey: ((Int) -> Unit)? = null
    var onMenu: (() -> Unit)? = null
    var onGames: (() -> Unit)? = null
    var onWays: ((Int) -> Unit)? = null
    var onKeysShown: ((Boolean) -> Unit)? = null
    var label: String? = null
        set(v) { field = v; postInvalidate() }
    /** the disk in drive B, if any */
    var labelB: String? = null
        set(v) { field = v; postInvalidate() }
    var ways = 0
        set(v) { field = v; postInvalidate() }
    var tint = 0
        set(v) { field = v; postInvalidate() }
    var keysShown = true
        set(v) { field = v; place(width, height); postInvalidate() }

    companion object {
        /** what the pad and the arrow keys send: name, then up, down, left, right */
        class Ways(val name: String, val keys: IntArray)
        val WAYS = listOf(
            Ways("8 2 4 6", intArrayOf('8'.code, '2'.code, '4'.code, '6'.code)),
            Ways("K J H L", intArrayOf('k'.code, 'j'.code, 'h'.code, 'l'.code)),
            Ways("W S A D", intArrayOf('w'.code, 's'.code, 'a'.code, 'd'.code)),
            Ways("^E ^X ^S ^D", intArrayOf(5, 24, 19, 4)),
            Ways("^K ^J ^H ^L", intArrayOf(11, 10, 8, 12)),
        )
        val TINTS = arrayOf<CharSequence>("green", "amber", "white")
        private val INKS = intArrayOf(0xFF52F58A.toInt(), 0xFFFFB637.toInt(), 0xFFE9EEF2.toInt())
        private val GLASS = intArrayOf(0xFF07160D.toInt(), 0xFF171005.toInt(), 0xFF0E1114.toInt())
        private val FULL = "M".repeat(80)
        private const val SHIFT = -1; private const val CTRL = -2; private const val CAPS = -3
        private const val WAY = 1000       // + 0 up, 1 down, 2 left, 3 right

        /** a real keyboard or gamepad: ASCII, or WAY + a direction; -1 = not a key of this computer */
        fun code(keyCode: Int, e: KeyEvent): Int = when (keyCode) {
            KeyEvent.KEYCODE_DPAD_UP -> WAY; KeyEvent.KEYCODE_DPAD_DOWN -> WAY + 1; KeyEvent.KEYCODE_DPAD_LEFT -> WAY + 2; KeyEvent.KEYCODE_DPAD_RIGHT -> WAY + 3
            KeyEvent.KEYCODE_ENTER, KeyEvent.KEYCODE_NUMPAD_ENTER, KeyEvent.KEYCODE_BUTTON_B, KeyEvent.KEYCODE_BUTTON_START -> 13
            KeyEvent.KEYCODE_DEL -> 8; KeyEvent.KEYCODE_FORWARD_DEL -> 127; KeyEvent.KEYCODE_TAB -> 9
            KeyEvent.KEYCODE_ESCAPE, KeyEvent.KEYCODE_BUTTON_SELECT -> 27
            KeyEvent.KEYCODE_BUTTON_A -> 32; KeyEvent.KEYCODE_BUTTON_X -> 'y'.code; KeyEvent.KEYCODE_BUTTON_Y -> 'n'.code
            else -> {
                val c = if (e.isCtrlPressed) e.getUnicodeChar(e.metaState and KeyEvent.META_CTRL_MASK.inv()) else e.unicodeChar
                if (c !in 32..126) -1 else if (e.isCtrlPressed && c in 64..127) c and 31 else c
            }
        }
    }

    /** a code of [Companion.code] as what is sent now */
    fun sends(code: Int) = if (code >= WAY) WAYS[ways].keys[code - WAY] else code

    private class K(val label: String, val code: Int, val units: Float = 1f, val shifted: Int = code, val top: String = "") { val rect = RectF(); var down = false }
    private fun two(a: Char, b: Char) = K(a.toString(), a.code, 1f, b.code, b.toString())
    private fun abc(s: String) = s.map { K(it.toString(), it.lowercaseChar().code, 1f, it.code) }
    /** the four arrows stand in a short row of their own over the right end of the keyboard */
    private val arrows = listOf(K("↑", WAY), K("↓", WAY + 1), K("←", WAY + 2), K("→", WAY + 3))
    private val rows: List<List<K>> = listOf(
        listOf(K("ESC", 27)) + "1!2@3#4$5%6^7&8*9(0)-_=+`~".chunked(2).map { two(it[0], it[1]) } + K("BACK SPACE", 8),
        listOf(K("TAB", 9, 1.5f)) + abc("QWERTYUIOP") + listOf(two('[', '{'), two(']', '}'), K("DEL", 127, 1.5f)),
        listOf(K("CTRL", CTRL), K("CAPS LOCK", CAPS)) + abc("ASDFGHJKL") + listOf(two(';', ':'), two('\'', '"'), K("RETURN", 13, 2f)),
        listOf(K("SHIFT", SHIFT, 1.75f)) + abc("ZXCVBNM") + listOf(two(',', '<'), two('.', '>'), two('/', '?'), K("SHIFT", SHIFT, 1.25f), two('\\', '|'), K("LINE FEED", 10)),
        listOf(K("", 32, 9f)),
    )
    /** the number pad, where the keyboard is wide enough for it */
    private val pad = listOf(listOf(K("7", '7'.code), K("8", '8'.code), K("9", '9'.code), K("-", '-'.code)), listOf(K("4", '4'.code), K("5", '5'.code), K("6", '6'.code), K(",", ','.code)),
        listOf(K("1", '1'.code), K("2", '2'.code), K("3", '3'.code), K("ENTER", 13)), listOf(K("0", '0'.code, 2f), K(".", '.'.code)))
    private val all = rows.flatten() + arrows + pad.flatten()
    private var shift = false; private var ctrl = false; private var caps = false
    private val used = HashSet<K>()

    private fun c(v: Long) = v.toInt()
    private val caseA = c(0xFFF0F1F3); private val caseB = c(0xFFD2D5DA); private val blue = c(0xFF59ADEB); private val dark = c(0xFF2B2D30); private val desk = c(0xFF2A2521)
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val text = Paint(Paint.ANTI_ALIAS_FLAG).apply { textAlign = Paint.Align.CENTER; typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD) }
    private val pen = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    private val mono = Paint(Paint.ANTI_ALIAS_FLAG or Paint.SUBPIXEL_TEXT_FLAG or Paint.LINEAR_TEXT_FLAG).apply { typeface = Typeface.MONOSPACE }

    private val cells = IntArray(80 * 25)
    private val shown = IntArray(80 * 25)
    private val line = CharArray(80)

    private var wide = false; private var boardOn = true; private var padOn = true
    private val body = RectF(); private val screen = RectF(); private val bar = RectF(); private val board = RectF(); private val padBase = RectF()
    private val menuKey = RectF(); private val swapKey = RectF(); private val slots = arrayOf(RectF(), RectF())
    private val small = Array(5) { RectF() }                     // ESC, Y, N, RETURN, what the ways send
    private var px = 0f; private var py = 0f; private var pr = 0f; private var bx = 0f; private var by = 0f; private var br = 0f
    private var u = 1f

    private val pointers = HashMap<Int, K>(); private val padAt = HashMap<Int, Int>(); private val smallAt = HashMap<Int, Int>()
    private var big = -1

    fun updateFrame(f: IntArray) {
        if (f.size < 80 * 25) return
        synchronized(cells) { System.arraycopy(f, 0, cells, 0, 80 * 25) }
        postInvalidate()
    }

    override fun onSizeChanged(w: Int, h: Int, ow: Int, oh: Int) = place(w, h)

    private fun place(vw: Int, vh: Int) {
        if (vw <= 0 || vh <= 0) return
        val w = vw.toFloat(); val h = vh.toFloat(); val g = minOf(w, h) * 0.014f
        wide = w > h * 1.3f
        letGo()
        padBase.setEmpty(); board.setEmpty()
        if (!wide) {
            val sw = minOf(w - g * 4, h * 0.44f / 0.7f); val sh = sw * 0.7f
            screen.set(w / 2 - sw / 2, g * 2, w / 2 + sw / 2, g * 2 + sh)
            bar.set(g, screen.bottom + g * 1.6f, w - g, screen.bottom + g * 1.6f + minOf(w * 0.15f, h * 0.08f))
            body.set(g * 0.4f, g * 0.4f, w - g * 0.4f, bar.bottom + g * 0.6f)
            val top = body.bottom + g; val room = h - top - g
            val both = room > w * 0.42f + w * 0.4f
            boardOn = both || keysShown; padOn = both || !keysShown
            if (both) { val kh = minOf(room * 0.52f, w * 0.52f); placeBoard(RectF(g, top, w - g, top + kh)); placePad(RectF(g, top + kh + g, w - g, h - g)) }
            else if (boardOn) placeBoard(RectF(g, top, w - g, top + minOf(room, w * 0.62f))) else placePad(RectF(g, top, w - g, h - g))
        } else if (keysShown) {
            // as it stands on a desk: screen on the left, the drives upright on the right, the keyboard before it
            boardOn = true; padOn = false
            val bh = h * 0.56f; val sh = bh - g * 4.4f; val sw = minOf(sh / 0.62f, w * 0.5f); val dw = minOf(w * 0.075f, bh * 0.3f); val mid = dw * 1.5f
            val bw = sw + g * 7 + mid + dw * 2
            body.set(w / 2 - bw / 2, g * 0.4f, w / 2 + bw / 2, g * 0.4f + bh)
            screen.set(body.left + g * 2.4f, body.centerY() - sh / 2, body.left + g * 2.4f + sw, body.centerY() + sh / 2)
            bar.setEmpty()
            for (i in 0..1) slots[i].set(body.right - g * 1.6f - dw * (2 - i) + (if (i == 1) g * 0.2f else 0f), body.top + bh * 0.16f, body.right - g * 1.6f - dw * (1 - i), body.bottom - bh * 0.07f)
            val kw = minOf(body.left - g * 2, w * 0.13f)
            menuKey.set(body.left - g - kw, h * 0.03f, body.left - g, h * 0.03f + h * 0.13f)
            swapKey.set(menuKey.left, menuKey.bottom + g * 2, menuKey.right, menuKey.bottom + g * 2 + h * 0.13f)
            placeBoard(RectF(w * 0.07f, body.bottom + g, w * 0.93f, h - g * 0.4f))
            return
        } else {
            boardOn = false; padOn = true
            val barH = h * 0.13f; val side = w * 0.19f
            val sh = minOf(h - barH - g * 5, (w - side * 2 - g * 2) * 0.68f); val sw = minOf(w - side * 2 - g * 2, sh / 0.62f)
            screen.set(w / 2 - sw / 2, g * 1.6f, w / 2 + sw / 2, g * 1.6f + sh)
            bar.set(screen.left - g, screen.bottom + g * 1.4f, screen.right + g, h - g * 1.2f)
            body.set(screen.left - g * 1.6f, g * 0.4f, screen.right + g * 1.6f, h - g * 0.4f)
            val s = body.left
            pr = minOf(s * 0.46f, h * 0.32f); px = s / 2; py = h * 0.6f
            br = minOf(s * 0.3f, h * 0.2f); bx = w - s / 2; by = h * 0.6f
            val kw = s * 0.45f; val kh = minOf(h * 0.12f, kw * 0.55f)
            fun at(i: Int, x: Float, y: Float) = small[i].set(x - kw / 2, y, x + kw / 2, y + kh)
            at(0, s * 0.26f, g); at(4, s * 0.74f, g); at(1, w - s * 0.74f, g); at(2, w - s * 0.26f, g); at(3, w - s / 2, minOf(by + br + g * 2, h - kh - g))
        }
        val bw = bar.width(); val a = bar.top + bar.height() * 0.08f; val b = bar.bottom - bar.height() * 0.08f
        menuKey.set(bar.left + bw * 0.008f, a, bar.left + bw * 0.148f, b); swapKey.set(bar.right - bw * 0.148f, a, bar.right - bw * 0.008f, b)
        val l = menuKey.right + bw * 0.012f; val each = (swapKey.left - bw * 0.012f - l) / 2
        for (i in 0..1) slots[i].set(l + each * i + bw * 0.004f, a, l + each * (i + 1) - bw * 0.004f, b)
    }

    private fun placeBoard(r: RectF) {
        board.set(r)
        val num = wide
        u = r.width() * 0.95f / (15f + (if (num) 4.6f else 0f))
        val x0 = r.left + r.width() * 0.025f
        // from the top: the arrows, five rows, and the blue edge
        val kh = r.height() * 0.88f / 5.85f; var y = r.top + r.height() * 0.025f
        for ((i, k) in arrows.withIndex()) k.rect.set(x0 + u * (11 + i + 0.04f), y, x0 + u * (12 + i - 0.04f), y + kh * 0.81f)
        y += kh * 0.85f
        val top = y
        for ((n, row) in rows.withIndex()) {
            var x = if (n == 4) x0 + u * 2.75f else x0
            for (k in row) { k.rect.set(x + u * 0.04f, y + kh * 0.04f, x + k.units * u - u * 0.04f, y + kh * 0.96f); x += k.units * u }
            y += kh
        }
        for ((n, row) in pad.withIndex()) {
            var x = x0 + u * 15.6f
            for (k in row) {
                if (num) k.rect.set(x + u * 0.04f, top + kh * (n + 0.04f), x + k.units * u - u * 0.04f, top + kh * (n + (if (k.label == "ENTER") 1.96f else 0.96f))) else k.rect.setEmpty()
                x += k.units * u
            }
        }
    }

    private fun placePad(r: RectF) {
        val h = minOf(r.height(), r.width() * 0.6f)
        padBase.set(r.left, r.centerY() - h / 2, r.right, r.centerY() + h / 2)
        val w = padBase.width(); val kh = minOf(h * 0.17f, w * 0.09f); val kw = w * 0.178f; val g = (w * 0.95f - kw * 5) / 4
        for (i in 0..4) small[i].set(padBase.left + w * 0.025f + (kw + g) * i, padBase.bottom - h * 0.04f - kh, padBase.left + w * 0.025f + (kw + g) * i + kw, padBase.bottom - h * 0.04f)
        val free = small[0].top - padBase.top
        pr = minOf(free * 0.46f, w * 0.24f); px = padBase.left + maxOf(pr * 1.1f, w * 0.26f); py = padBase.top + free * 0.52f
        br = minOf(free * 0.34f, w * 0.16f); bx = padBase.right - maxOf(br * 1.2f, w * 0.24f); by = py
    }

    // ---- drawing ----
    private fun shade(r: RectF, a: Int, b: Int) { paint.color = Color.BLACK; paint.shader = LinearGradient(0f, r.top, 0f, r.bottom, a, b, Shader.TileMode.CLAMP) }

    override fun onDraw(canvas: Canvas) {
        backdrop(canvas, desk)
        synchronized(cells) { System.arraycopy(cells, 0, shown, 0, shown.size) }
        val m = minOf(width, height).toFloat()
        shade(body, caseA, caseB); canvas.drawRoundRect(body, m * 0.012f, m * 0.012f, paint); paint.shader = null
        drawStripes(canvas)
        // the deep surround: its four faces catch the light differently
        val e = m * 0.016f; val o = RectF(screen).apply { inset(-e, -e) }
        paint.color = c(0xFF1B1C1E); canvas.drawRoundRect(o, e * 0.6f, e * 0.6f, paint)
        paint.color = c(0xFF333538); canvas.drawPath(Path().apply { moveTo(o.left + e * 0.3f, o.bottom - e * 0.3f); lineTo(o.right - e * 0.3f, o.bottom - e * 0.3f); lineTo(screen.right, screen.bottom); lineTo(screen.left, screen.bottom); close() }, paint)
        paint.color = c(0xFF262729); canvas.drawPath(Path().apply { moveTo(o.right - e * 0.3f, o.top + e * 0.3f); lineTo(o.right - e * 0.3f, o.bottom - e * 0.3f); lineTo(screen.right, screen.bottom); lineTo(screen.right, screen.top); close() }, paint)
        drawScreen(canvas)
        plate(canvas, menuKey, "MENU")
        plate(canvas, swapKey, if (wide) (if (boardOn) "PAD" else "KEYS") else if (boardOn && padOn) "GAMES" else if (boardOn) "PAD" else "KEYS")
        for (i in 0..1) drawDrive(canvas, i)
        if (boardOn) drawBoard(canvas)
        if (padOn) drawPad(canvas)
    }

    /** the blue pinstripes and the power light between the screen and the drives, where that is to be seen */
    private fun drawStripes(canvas: Canvas) {
        if (!(wide && boardOn)) return
        val l = screen.right + (slots[0].left - screen.right) * 0.24f; val r = slots[0].left - (slots[0].left - screen.right) * 0.1f
        val t = body.top + body.height() * 0.05f; val b = body.bottom - body.height() * 0.06f; val w = (r - l) * 0.2f
        pen.color = blue; pen.strokeWidth = maxOf(1f, body.height() * 0.0035f); pen.alpha = 170
        var y = t
        while (y < b - w) { canvas.drawLine(l, y, l + w, y, pen); y += body.height() * 0.0125f }
        while (y < b) { canvas.drawLine(l + w * 0.15f, y, r, y, pen); y += body.height() * 0.0125f }
        pen.alpha = 255
        val cx = (l + w + r) / 2
        paint.color = c(0xFF7A1A14); canvas.drawCircle(cx, body.top + body.height() * 0.13f, body.height() * 0.02f, paint)
        paint.color = c(0xFFFF4B39); canvas.drawCircle(cx, body.top + body.height() * 0.13f, body.height() * 0.013f, paint)
        text.color = blue; text.textSize = minOf(body.height() * 0.045f, (r - l - w) * 0.24f); canvas.drawText("POWER", cx, body.top + body.height() * 0.2f, text)
        for (i in 0..1) { text.textSize = body.height() * 0.06f; canvas.drawText(if (i == 0) "A" else "B", slots[i].centerX(), slots[i].top - body.height() * 0.03f, text) }
    }

    private fun drawScreen(canvas: Canvas) {
        val ink = INKS[tint]; val glass = GLASS[tint]
        paint.color = glass; canvas.drawRoundRect(screen, screen.height() * 0.02f, screen.height() * 0.02f, paint)
        val x0 = screen.left + screen.width() * 0.012f; val cw = screen.width() * 0.976f / 80; val y0 = screen.top + screen.height() * 0.015f; val ch = screen.height() * 0.97f / 24
        mono.textScaleX = 1f; mono.textSize = ch * 0.84f
        // (widths are rounded at some sizes: once more with what came of it)
        repeat(2) { mono.textScaleX *= cw * 80 / mono.measureText(FULL) }
        val fm = mono.fontMetrics; val base = (ch - (fm.descent - fm.ascent)) / 2 - fm.ascent
        val blink = System.currentTimeMillis() / 400 % 2 == 0L
        var again = false
        for (r in 0..23) {
            var i = 0
            while (i < 80) {
                val a = shown[r * 80 + i] shr 8
                var n = i
                var any = false
                while (n < 80 && shown[r * 80 + n] shr 8 == a) { val q = shown[r * 80 + n] and 0x7f; line[n] = if (q < 32) ' ' else q.toChar(); if (q > 32) any = true; n++ }
                val y = y0 + r * ch
                val dim = a and 8 != 0
                val tone = if (dim) mix(ink, glass, 0.45f) else if (a and 2 != 0) mix(ink, Color.WHITE, 0.35f) else ink
                if (a and 1 != 0) { paint.color = tone; canvas.drawRect(x0 + i * cw, y, x0 + n * cw, y + ch, paint) }
                if (a and 16 != 0) again = true
                if (any && !(a and 16 != 0 && blink)) { mono.color = if (a and 1 != 0) glass else tone; canvas.drawText(line, i, n - i, x0 + i * cw, y + base, mono) }
                if (a and 4 != 0) { paint.color = tone; canvas.drawRect(x0 + i * cw, y + ch * 0.92f, x0 + n * cw, y + ch * 0.98f, paint) }
                i = n
            }
        }
        if (shown[24 * 80 + 2] != 0) {
            val cx = shown[24 * 80].coerceIn(0, 79); val cy = shown[24 * 80 + 1].coerceIn(0, 23)
            paint.color = ink; canvas.drawRect(x0 + cx * cw, y0 + cy * ch + ch * 0.86f, x0 + (cx + 1) * cw, y0 + (cy + 1) * ch, paint)
        }
        if (again) postInvalidateDelayed(200)
    }
    private fun mix(a: Int, b: Int, f: Float) = Color.rgb((Color.red(a) + (Color.red(b) - Color.red(a)) * f).toInt(), (Color.green(a) + (Color.green(b) - Color.green(a)) * f).toInt(), (Color.blue(a) + (Color.blue(b) - Color.blue(a)) * f).toInt())

    private fun fit(canvas: Canvas, s: String, r: RectF, size: Float, cy: Float = r.centerY()) {
        text.textSize = size
        val w = text.measureText(s); if (w > r.width() * 0.92f) text.textSize *= r.width() * 0.92f / w
        canvas.drawText(s, r.centerX(), cy + text.textSize * 0.36f, text)
    }

    private fun plate(canvas: Canvas, r: RectF, s: String) {
        if (r.isEmpty) return
        paint.color = c(0xFF2A7DBB); canvas.drawRoundRect(RectF(r).apply { offset(0f, r.height() * 0.05f) }, r.height() * 0.14f, r.height() * 0.14f, paint)
        paint.color = c(0xFF3F98DA); canvas.drawRoundRect(r, r.height() * 0.14f, r.height() * 0.14f, paint)
        text.color = Color.WHITE; fit(canvas, s, r, minOf(r.height() * 0.38f, r.width() * 0.25f))
    }

    private fun drawDrive(canvas: Canvas, i: Int) {
        val r = slots[i]; if (r.isEmpty) return
        val s = if (i == 0) label else labelB
        if (r.height() > r.width()) { drawUpright(canvas, r, s, shown[24 * 80 + 3 + i] != 0); return }
        val h = r.height()
        paint.color = dark; canvas.drawRoundRect(r, h * 0.08f, h * 0.08f, paint)
        val y = r.top + h * 0.74f
        paint.color = c(0xFF0A0B0D); canvas.drawRoundRect(RectF(r.left + r.width() * 0.13f, y - h * 0.07f, r.right - r.width() * 0.05f, y + h * 0.07f), h * 0.04f, h * 0.04f, paint)
        paint.color = c(0xFF3D434B); canvas.drawRoundRect(RectF(r.left + r.width() * 0.48f, y - h * 0.15f, r.left + r.width() * 0.66f, y + h * 0.15f), h * 0.04f, h * 0.04f, paint)
        paint.color = if (shown[24 * 80 + 3 + i] != 0) c(0xFFFF4A33) else c(0xFF561B15); canvas.drawCircle(r.left + r.width() * 0.07f, y, h * 0.06f, paint)
        val l = RectF(r.left + r.width() * 0.13f, r.top + h * 0.1f, r.right - r.width() * 0.04f, r.top + h * 0.5f)
        if (s != null) { paint.color = c(0xFFEDE8DA); canvas.drawRoundRect(l, h * 0.04f, h * 0.04f, paint) }
        text.color = c(0xFFAAB3BD); text.textSize = h * 0.26f; canvas.drawText(if (i == 0) "A" else "B", r.left + r.width() * 0.07f, l.centerY() + text.textSize * 0.36f, text)
        text.color = if (s != null) c(0xFF22262B) else c(0xFF8E98A3)
        var t = s ?: if (i == 0) "Tap to add a game" else "empty"
        text.textSize = l.height() * 0.62f
        while (t.length > 4 && text.measureText(t) > l.width() * 1.5f) t = t.dropLast(2) + "…"
        fit(canvas, t, l, l.height() * 0.62f)
    }

    private fun drawUpright(canvas: Canvas, r: RectF, s: String?, on: Boolean) {
        val w = r.width(); val h = r.height()
        paint.color = c(0xFF17181A); canvas.drawRect(r, paint)
        paint.color = c(0xFF3A3C40); canvas.drawRect(RectF(r).apply { inset(w * 0.05f, w * 0.04f) }, paint)
        // the slot, the hollow for the thumb and the latch
        paint.color = c(0xFF242629); canvas.drawRoundRect(RectF(r.left + w * 0.12f, r.centerY() - h * 0.08f, r.right - w * 0.1f, r.centerY() + h * 0.08f), w * 0.06f, w * 0.06f, paint)
        paint.color = c(0xFF08090A); canvas.drawRect(RectF(r.centerX() - w * 0.08f, r.top + h * 0.05f, r.centerX() + w * 0.08f, r.bottom - h * 0.05f), paint)
        paint.color = c(0xFF4A4D52); canvas.drawRoundRect(RectF(r.left + w * 0.12f, r.centerY() + h * 0.1f, r.left + w * 0.38f, r.centerY() + h * 0.27f), w * 0.05f, w * 0.05f, paint)
        paint.color = if (on) c(0xFFFF4A33) else c(0xFF561B15); canvas.drawCircle(r.left + w * 0.24f, r.top + h * 0.2f, w * 0.07f, paint)
        if (s == null) return
        // the disk's label shows along the slot
        val l = RectF(r.centerX() + w * 0.12f, r.top + h * 0.06f, r.right - w * 0.1f, r.bottom - h * 0.06f)
        paint.color = c(0xFFEDE8DA); canvas.drawRect(l, paint)
        text.color = c(0xFF22262B); text.textSize = l.width() * 0.78f
        var t: String = s
        while (t.length > 4 && text.measureText(t) > l.height() * 0.94f) t = t.dropLast(2) + "…"
        canvas.save(); canvas.rotate(90f, l.centerX(), l.centerY()); canvas.drawText(t, l.centerX(), l.centerY() + text.textSize * 0.36f, text); canvas.restore()
    }

    private fun drawBoard(canvas: Canvas) {
        val rad = board.width() * 0.01f; val edge = board.height() * 0.055f
        // the front edge is blue
        paint.color = blue; canvas.drawRoundRect(board, rad, rad, paint)
        val top = RectF(board.left, board.top, board.right, board.bottom - edge)
        shade(top, caseA, c(0xFFE0E2E6)); canvas.drawRoundRect(top, rad, rad, paint); paint.shader = null
        // a blue line round the keys, and one between them and the number pad
        pen.color = blue; pen.strokeWidth = maxOf(1.5f, board.height() * 0.007f)
        val f0 = RectF(top).apply { inset(board.width() * 0.008f, board.height() * 0.014f) }
        canvas.drawRoundRect(f0, rad * 1.6f, rad * 1.6f, pen)
        if (!pad[0][0].rect.isEmpty) { val x = pad[0][0].rect.left - u * 0.33f; canvas.drawLine(x, f0.top, x, f0.bottom, pen) }
        paint.color = c(0xFF17181A); val e = u * 0.05f
        fun pit(a: RectF, b: RectF) = canvas.drawRoundRect(RectF(a.left - e, a.top - e, b.right + e, b.bottom + e), e * 2, e * 2, paint)
        pit(arrows[0].rect, arrows[3].rect.let { RectF(it.left, it.top, it.right, it.bottom + e * 2) }); pit(rows[0][0].rect, rows[3].last().rect); pit(rows[4][0].rect, rows[4][0].rect)
        if (!pad[0][0].rect.isEmpty) pit(pad[0][0].rect, RectF(pad[0][3].rect.left, 0f, pad[0][3].rect.right, pad[3][0].rect.bottom))
        for (k in all) {
            val r = k.rect; if (r.isEmpty) continue
            val held = k.down || k.code == SHIFT && shift || k.code == CTRL && ctrl || k.code == CAPS && caps
            paint.color = c(0xFF0E0F10); canvas.drawRoundRect(r, u * 0.1f, u * 0.1f, paint)
            val d = r.height() * 0.09f
            val f = RectF(r.left + u * 0.08f, r.top + (if (held) d else r.height() * 0.02f), r.right - u * 0.08f, r.bottom - (if (held) r.height() * 0.04f else d))
            shade(f, c(0xFF515458), c(0xFF303235)); canvas.drawRoundRect(f, u * 0.12f, u * 0.12f, paint); paint.shader = null
            if (k.label.isEmpty()) continue
            text.color = if (held) c(0xFF8FD0FF) else Color.WHITE
            val s = minOf(u, f.height())
            if (k.label == "ENTER") { fit(canvas, k.label, f, s * 0.34f); continue }
            if (k.top.isNotEmpty()) { fit(canvas, k.top, f, s * 0.4f, f.top + f.height() * 0.28f); fit(canvas, k.label, f, s * 0.44f, f.top + f.height() * 0.7f) }
            else if (' ' in k.label) { fit(canvas, k.label.substringBefore(' '), f, s * 0.3f, f.top + f.height() * 0.3f); fit(canvas, k.label.substringAfter(' '), f, s * 0.3f, f.top + f.height() * 0.68f) }
            else fit(canvas, k.label, f, if (k.label.length == 1) s * 0.54f else s * 0.36f)
        }
    }

    private fun drawPad(canvas: Canvas) {
        if (!padBase.isEmpty) { shade(padBase, caseA, caseB); canvas.drawRoundRect(padBase, padBase.height() * 0.05f, padBase.height() * 0.05f, paint); paint.shader = null
            pen.color = blue; pen.strokeWidth = maxOf(1.5f, padBase.height() * 0.007f); canvas.drawRoundRect(RectF(padBase).apply { inset(padBase.width() * 0.01f, padBase.width() * 0.01f) }, padBase.height() * 0.05f, padBase.height() * 0.05f, pen) }
        val now = padAt.values.lastOrNull { it >= 0 } ?: -1
        paint.color = c(0xFF1C2025); canvas.drawCircle(px, py, pr, paint)
        val a = pr * 0.3f
        paint.color = c(0xFF4B525C)
        canvas.drawRoundRect(RectF(px - a, py - pr * 0.88f, px + a, py + pr * 0.88f), a * 0.35f, a * 0.35f, paint); canvas.drawRoundRect(RectF(px - pr * 0.88f, py - a, px + pr * 0.88f, py + a), a * 0.35f, a * 0.35f, paint)
        val names = WAYS[ways].name.split(' ')
        for (d in 0..3) {
            val dx = if (d == 2) -1 else if (d == 3) 1 else 0; val dy = if (d == 0) -1 else if (d == 1) 1 else 0
            val r = RectF(px + dx * pr * 0.6f - a, py + dy * pr * 0.6f - a, px + dx * pr * 0.6f + a, py + dy * pr * 0.6f + a)
            if (now == d) { paint.color = c(0xFFE0A33A); canvas.drawRoundRect(r, a * 0.35f, a * 0.35f, paint) }
            text.color = Color.WHITE; fit(canvas, names[d], r, a * 0.85f)
        }
        val on = big >= 0
        paint.color = c(0xFF14171B); canvas.drawCircle(bx, by, br * 1.1f, paint)
        paint.color = if (on) c(0xFFE0A33A) else c(0xFF3585C2); canvas.drawCircle(bx, by, br, paint)
        text.color = Color.WHITE; fit(canvas, "SPACE", RectF(bx - br * 0.85f, by - br, bx + br * 0.85f, by + br), br * 0.42f)
        val s = arrayOf("ESC", "Y", "N", "RETURN", WAYS[ways].name)
        for (i in 0..4) {
            val r = small[i]; val h = r.height()
            paint.color = c(0xFF14171B); canvas.drawRoundRect(r, h * 0.24f, h * 0.24f, paint)
            paint.color = if (smallAt.containsValue(i)) c(0xFFE0A33A) else if (i == 4) c(0xFF6B5A33) else c(0xFF3585C2); canvas.drawRoundRect(RectF(r).apply { inset(h * 0.07f, h * 0.07f) }, h * 0.2f, h * 0.2f, paint)
            text.color = Color.WHITE; fit(canvas, s[i], r, minOf(h * 0.42f, r.width() * 0.24f))
        }
    }

    // ---- touch ----
    private var repeating = 0
    private val again = object : Runnable { override fun run() { if (repeating > 0) { onKey?.invoke(repeating); postDelayed(this, 75) } } }
    private fun send(code: Int) { onKey?.invoke(code); repeating = code; removeCallbacks(again); postDelayed(again, 420) }
    private fun still() { repeating = 0; removeCallbacks(again) }

    private fun press(k: K) {
        k.down = true
        when (k.code) {
            SHIFT -> { shift = !shift; used.clear() }
            CTRL -> { ctrl = !ctrl; used.clear() }
            CAPS -> caps = !caps
            else -> {
                var v = if (k.code >= WAY) sends(k.code) else if (shift) k.shifted else k.code
                if (caps && v in 'a'.code..'z'.code) v -= 32 else if (caps && shift && v in 'A'.code..'Z'.code) v += 32
                if (ctrl && v in 64..127 && k.code < WAY) v = v and 31
                if (v > 0) send(v)
                val held = pointers.values.filter { it.code == SHIFT || it.code == CTRL }
                if (held.isEmpty()) { shift = false; ctrl = false } else used += held
            }
        }
    }
    private fun release(k: K) {
        k.down = false
        // held down while others were typed: it ends with the finger
        if (k in used) { used -= k; if (k.code == SHIFT) shift = false else ctrl = false }
        if (k.code >= 0) still()
    }

    private fun letGo() { for (k in pointers.values) k.down = false; pointers.clear(); padAt.clear(); smallAt.clear(); big = -1; still() }
    private fun way(x: Float, y: Float): Int { val dx = x - px; val dy = y - py; return if (hypot(dx, dy) < pr * 0.2f) -1 else if (abs(dx) > abs(dy)) (if (dx < 0) 2 else 3) else if (dy < 0) 0 else 1 }
    private fun near(r: RectF, x: Float, y: Float) = r.around(x, y, r.height() * 0.1f)
    private fun onPad(x: Float, y: Float) = padOn && hypot(x - px, y - py) < pr * 1.15f
    private fun onBig(x: Float, y: Float) = padOn && hypot(x - bx, y - by) < br * 1.35f

    override fun pictureArea(): RectF = screen
    override fun controlAt(x: Float, y: Float) = near(menuKey, x, y) || near(swapKey, x, y) || slots.any { near(it, x, y) } || onPad(x, y) || onBig(x, y) || padOn && small.any { near(it, x, y) } || boardOn && all.any { it.rect.contains(x, y) }

    override fun onTouchEvent(e: MotionEvent): Boolean {
        val i = e.actionIndex; val id = e.getPointerId(i); val x = e.getX(i); val y = e.getY(i)
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN, MotionEvent.ACTION_POINTER_DOWN -> {
                if (near(menuKey, x, y)) { onMenu?.invoke(); return true }
                if (near(swapKey, x, y)) { if (boardOn && padOn) onGames?.invoke() else { keysShown = !keysShown; onKeysShown?.invoke(keysShown) }; return true }
                if (slots.any { near(it, x, y) }) { onGames?.invoke(); return true }
                val k = if (boardOn) all.firstOrNull { it.rect.contains(x, y) } else null
                val s = if (padOn) small.indexOfFirst { near(it, x, y) } else -1
                if (k != null) { tick(); pointers[id] = k; press(k) }
                else if (s >= 0) {
                    tick(); smallAt[id] = s
                    if (s == 4) { ways = (ways + 1) % WAYS.size; onWays?.invoke(ways) } else send(intArrayOf(27, 'y'.code, 'n'.code, 13)[s])
                } else if (onBig(x, y)) { tick(); big = id; send(32) }
                else if (onPad(x, y)) { tick(); val d = way(x, y); padAt[id] = d; if (d >= 0) send(WAYS[ways].keys[d]) }
                invalidate()
            }
            MotionEvent.ACTION_MOVE -> for (n in 0 until e.pointerCount) {
                val p = e.getPointerId(n); val old = padAt[p] ?: continue
                val d = way(e.getX(n), e.getY(n))
                if (d >= 0 && d != old) { padAt[p] = d; send(WAYS[ways].keys[d]); invalidate() }
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_POINTER_UP -> {
                pointers.remove(id)?.let { release(it) }
                if (smallAt.remove(id) != null) still()
                if (padAt.remove(id) != null) still()
                if (big == id) { big = -1; still() }
                invalidate()
            }
            MotionEvent.ACTION_CANCEL -> { letGo(); invalidate() }
        }
        return true
    }
    private fun tick() { performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP) }
}
