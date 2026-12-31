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
 * A portable CP/M computer of about 1982 (nobody's in particular, no names or logos): a steel case with a green screen,
 * two disk drives, and its keyboard. Under or beside it a pad for the games that are steered with keys: what its four ways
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
    private val rows: List<List<K>> = listOf(
        listOf(K("ESC", 27, 1.2f)) + "1!2@3#4$5%6^7&8*9(0)-_=+".chunked(2).map { two(it[0], it[1]) } + K("BACK SPACE", 8, 1.3f),
        listOf(K("TAB", 9, 1.5f)) + abc("QWERTYUIOP") + listOf(two('[', '{'), two(']', '}'), K("DEL", 127)),
        listOf(K("CTRL", CTRL, 1.75f)) + abc("ASDFGHJKL") + listOf(two(';', ':'), two('\'', '"'), K("RETURN", 13, 1.75f)),
        listOf(K("SHIFT", SHIFT, 2.2f)) + abc("ZXCVBNM") + listOf(two(',', '<'), two('.', '>'), two('/', '?'), K("SHIFT", SHIFT, 2.3f)),
        listOf(K("CAPS LOCK", CAPS, 1.5f), two('\\', '|'), two('`', '~'), K("", 32, 5.8f), K("^C", 3, 1.2f), K("←", WAY + 2), K("↓", WAY + 1), K("↑", WAY), K("→", WAY + 3)),
    )
    private val all = rows.flatten()
    private var shift = false; private var ctrl = false; private var caps = false
    private val used = HashSet<K>()

    private fun c(v: Long) = v.toInt()
    private val steelA = c(0xFF9AA5B1); private val steelB = c(0xFF76818E); private val dark = c(0xFF23272D); private val desk = c(0xFF2A2521)
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val text = Paint(Paint.ANTI_ALIAS_FLAG).apply { textAlign = Paint.Align.CENTER; typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD) }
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
            boardOn = true; padOn = false
            val sh = h * 0.55f; val sw = minOf(sh / 0.6f, w * 0.68f); val side = w * 0.15f
            screen.set(w / 2 - sw / 2, g * 1.4f, w / 2 + sw / 2, sh)
            body.set(screen.left - g, g * 0.4f, screen.right + g, sh + g)
            bar.setEmpty()
            // the drives on the right of the screen, the two keys on its left
            val x = body.right + g
            menuKey.set(body.left - g - side * 0.8f, h * 0.04f, body.left - g, h * 0.04f + h * 0.12f)
            swapKey.set(menuKey.left, menuKey.bottom + g * 2, menuKey.right, menuKey.bottom + g * 2 + h * 0.12f)
            for (i in 0..1) slots[i].set(x, h * (0.04f + 0.24f * i), minOf(w - g, x + side), h * (0.24f + 0.24f * i))
            placeBoard(RectF(w * 0.09f, body.bottom + g, w * 0.91f, h - g * 0.6f))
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
        u = r.width() * 0.97f / 14.5f
        val kh = r.height() * 0.94f / 5; var y = r.top + r.height() * 0.03f
        for (row in rows) {
            var x = r.left + r.width() * 0.015f
            for (k in row) { k.rect.set(x + u * 0.04f, y + kh * 0.04f, x + k.units * u - u * 0.04f, y + kh * 0.96f); x += k.units * u }
            y += kh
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
        shade(body, steelA, steelB); canvas.drawRoundRect(body, m * 0.018f, m * 0.018f, paint); paint.shader = null
        paint.color = c(0xFF14171B); canvas.drawRoundRect(RectF(screen).apply { inset(-m * 0.011f, -m * 0.011f) }, m * 0.02f, m * 0.02f, paint)
        drawScreen(canvas)
        plate(canvas, menuKey, "MENU")
        plate(canvas, swapKey, if (wide) (if (boardOn) "PAD" else "KEYS") else if (boardOn && padOn) "GAMES" else if (boardOn) "PAD" else "KEYS")
        for (i in 0..1) drawDrive(canvas, i)
        if (boardOn) drawBoard(canvas)
        if (padOn) drawPad(canvas)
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
        paint.color = c(0xFF3B444E); canvas.drawRoundRect(RectF(r).apply { offset(0f, r.height() * 0.05f) }, r.height() * 0.14f, r.height() * 0.14f, paint)
        paint.color = c(0xFF4E5965); canvas.drawRoundRect(r, r.height() * 0.14f, r.height() * 0.14f, paint)
        text.color = Color.WHITE; fit(canvas, s, r, minOf(r.height() * 0.38f, r.width() * 0.25f))
    }

    private fun drawDrive(canvas: Canvas, i: Int) {
        val r = slots[i]; if (r.isEmpty) return
        val h = r.height(); val s = if (i == 0) label else labelB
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

    private fun drawBoard(canvas: Canvas) {
        val rad = board.width() * 0.012f
        shade(board, steelA, steelB); canvas.drawRoundRect(board, rad, rad, paint); paint.shader = null
        paint.color = c(0xFF1C2025); canvas.drawRoundRect(RectF(board).apply { inset(board.width() * 0.008f, board.height() * 0.015f) }, rad, rad, paint)
        for (k in all) {
            val held = k.down || k.code == SHIFT && shift || k.code == CTRL && ctrl || k.code == CAPS && caps
            val r = k.rect; val blue = k.label.length > 1 || k.code >= WAY
            paint.color = if (blue) c(0xFF2C3E55) else c(0xFF2F333A); canvas.drawRoundRect(r, u * 0.1f, u * 0.1f, paint)
            val d = r.height() * 0.09f
            val f = RectF(r.left + u * 0.06f, r.top + (if (held) d else r.height() * 0.02f), r.right - u * 0.06f, r.bottom - (if (held) r.height() * 0.04f else d))
            shade(f, if (blue) c(0xFF5B7597) else c(0xFF5C626C), if (blue) c(0xFF48607F) else c(0xFF484D56)); canvas.drawRoundRect(f, u * 0.1f, u * 0.1f, paint); paint.shader = null
            if (k.label.isEmpty()) continue
            text.color = if (held) c(0xFFFFD98A) else Color.WHITE
            val s = minOf(u, f.height())
            if (k.top.isNotEmpty()) { fit(canvas, k.top, f, s * 0.4f, f.top + f.height() * 0.28f); fit(canvas, k.label, f, s * 0.44f, f.top + f.height() * 0.7f) }
            else if (' ' in k.label) { fit(canvas, k.label.substringBefore(' '), f, s * 0.3f, f.top + f.height() * 0.3f); fit(canvas, k.label.substringAfter(' '), f, s * 0.3f, f.top + f.height() * 0.68f) }
            else fit(canvas, k.label, f, if (k.label.length == 1) s * 0.54f else s * 0.36f)
        }
    }

    private fun drawPad(canvas: Canvas) {
        if (!padBase.isEmpty) { shade(padBase, steelB, c(0xFF5B6570)); canvas.drawRoundRect(padBase, padBase.height() * 0.08f, padBase.height() * 0.08f, paint); paint.shader = null }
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
        paint.color = if (on) c(0xFFE0A33A) else c(0xFF48607F); canvas.drawCircle(bx, by, br, paint)
        text.color = Color.WHITE; fit(canvas, "SPACE", RectF(bx - br * 0.85f, by - br, bx + br * 0.85f, by + br), br * 0.42f)
        val s = arrayOf("ESC", "Y", "N", "RETURN", WAYS[ways].name)
        for (i in 0..4) {
            val r = small[i]; val h = r.height()
            paint.color = c(0xFF14171B); canvas.drawRoundRect(r, h * 0.24f, h * 0.24f, paint)
            paint.color = if (smallAt.containsValue(i)) c(0xFFE0A33A) else if (i == 4) c(0xFF6B5A33) else c(0xFF48607F); canvas.drawRoundRect(RectF(r).apply { inset(h * 0.07f, h * 0.07f) }, h * 0.2f, h * 0.2f, paint)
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
