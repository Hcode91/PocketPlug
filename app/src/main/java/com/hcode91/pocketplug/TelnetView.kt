package com.hcode91.pocketplug

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.*
import android.view.GestureDetector
import android.view.MotionEvent
import android.view.ScaleGestureDetector
import android.view.View
import android.widget.OverScroller
import kotlin.math.max
import kotlin.math.min

/** The text screen of the telnet terminal: wraps to its width, scrolls back, and a pinch sizes the letters. */
class TelnetView(ctx: Context) : View(ctx) {
    enum class Tint { COLOUR, GREEN, AMBER, PAPER }

    var text: TelnetText = sample()
        set(v) { field = v; up = 0f; lastRows = 0L; changed() }
    /** pictures drawn with letters: 80 across, never wrapped, sized to fit */
    var picture = false
        set(v) { field = v; measureLetters(); changed() }
    var tint = Tint.COLOUR
        set(v) { field = v; invalidate() }
    /** letter height in pixels */
    var letters = 15f * resources.displayMetrics.scaledDensity
        set(v) { val d = resources.displayMetrics.scaledDensity; field = v.coerceIn(7f * d, 40f * d); measureLetters(); changed() }
    var onLetters: ((Float) -> Unit)? = null
    var onSize: ((cols: Int, rows: Int) -> Unit)? = null
    var onTap: (() -> Unit)? = null
    var onHold: ((String) -> Unit)? = null

    private val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { typeface = Typeface.MONOSPACE }
    private val fill = Paint()
    private var cw = 1f; private var ch = 1f; private var base = 0f
    private var size = letters
    var cols = 80; private set
    var rows = 24; private set
    /** how far up from the newest line, in pixels */
    private var up = 0f
    private var lastRows = 0L
    private var unread = false
    private val pad = 6f * resources.displayMetrics.density
    private val scroller = OverScroller(ctx)

    init { isFocusable = false; measureLetters() }

    private fun measureLetters() {
        size = letters
        p.textSize = size
        if (picture && width > 0) { size *= (width - pad * 2) / (p.measureText("M") * 80); size = min(size, letters * 2.2f); p.textSize = size }
        cw = p.measureText("M")
        val m = p.fontMetrics
        // pictures need their rows to touch, at about the PC's own shape
        ch = if (picture) cw * 2 else (m.descent - m.ascent) * 1.04f
        base = (ch - (m.descent - m.ascent)) / 2 - m.ascent
        if (width <= 0) return
        val c = if (picture) 80 else max(20, ((width - pad * 2) / cw).toInt()); val r = max(5, ((height - pad) / ch).toInt())
        if (c != cols || r != rows) { cols = c; rows = r }
        onSize?.invoke(cols, rows)
    }

    override fun onSizeChanged(w: Int, h: Int, ow: Int, oh: Int) { measureLetters(); changed() }

    private fun wrapCols() = if (picture) 100000 else cols
    private fun total(): Int { var n = 0; val c = wrapCols(); for (l in text.lines) n += TelnetText.wrap(l, c).size; return n }

    /** New text: follow it, unless the reader has scrolled up, who then stays where they are. */
    fun changed() {
        val t = total() + text.dropped
        if (up > ch / 2 && lastRows in 1 until t) { up += (t - lastRows) * ch; unread = true }
        lastRows = t
        up = up.coerceIn(0f, limit())
        invalidate()
    }
    private fun limit() = max(0f, total() * ch - (height - pad))
    fun toEnd() { scroller.forceFinished(true); up = 0f; unread = false; invalidate() }
    fun page(d: Int) { scroller.forceFinished(true); up = (up + d * (height - ch * 2)).coerceIn(0f, limit()); if (up <= 0f) unread = false; invalidate() }

    private fun back() = when (tint) { Tint.PAPER -> 0xFFF4EFE2.toInt(); Tint.GREEN -> 0xFF061008.toInt(); Tint.AMBER -> 0xFF120B03.toInt(); else -> 0xFF0B0C10.toInt() }
    private fun ink() = when (tint) { Tint.PAPER -> 0xFF2A2722.toInt(); Tint.GREEN -> 0xFF4DF07A.toInt(); Tint.AMBER -> 0xFFFFB02E.toInt(); else -> if (picture) 0xFFAAAAAA.toInt() else 0xFFDADCE2.toInt() }

    private fun colour(c: Int, bold: Boolean, ground: Boolean): Int {
        if (c == TelnetText.NONE) return if (ground) 0 else if (bold && tint == Tint.COLOUR) Color.WHITE else ink()
        val v = TelnetText.rgb(c, picture)
        val lum = (Color.red(v) * 0.35f + Color.green(v) * 0.5f + Color.blue(v) * 0.15f) / 255f
        return when (tint) {
            Tint.COLOUR -> 0xFF000000.toInt() or v
            Tint.PAPER -> if (ground) mix(back(), 0xFF000000.toInt() or v, 0.35f) else mix(0xFF000000.toInt() or v, 0xFF1A1712.toInt(), 0.25f + 0.5f * lum)
            else -> mix(back(), ink(), if (ground) lum * 0.6f else 0.45f + lum * 0.55f)
        }
    }
    private fun mix(a: Int, b: Int, f: Float) = Color.rgb((Color.red(a) + (Color.red(b) - Color.red(a)) * f).toInt(), (Color.green(a) + (Color.green(b) - Color.green(a)) * f).toInt(), (Color.blue(a) + (Color.blue(b) - Color.blue(a)) * f).toInt())

    private fun attrs(a: Long, fb: IntArray) {
        val bold = a and TelnetText.BOLD != 0L
        var f = colour((a and 0x3FFFFFF).toInt(), bold, false); var b = colour((a shr 26 and 0x3FFFFFF).toInt(), false, true)
        if (a and TelnetText.INVERSE != 0L) { val t = f; f = if (b == 0) back() else b; b = t }
        // dark blue or black on black can't be read; games meant it for other screens
        if (tint == Tint.COLOUR && !picture && b == 0) { val l = Color.red(f) * 0.3f + Color.green(f) * 0.6f + Color.blue(f) * 0.1f; if (l < 58) f = mix(f, 0xFF9AA0B4.toInt(), 0.5f) }
        fb[0] = f; fb[1] = b
    }

    private val fb = IntArray(2)
    override fun onDraw(c: Canvas) {
        c.drawColor(back())
        val wc = wrapCols(); val ls = text.lines
        // with little text it starts at the top, like any screen
        var y = height - pad / 2 + up
        val all = total() * ch
        if (all < height - pad) y = pad / 2 + all
        var i = ls.size - 1
        while (i >= 0 && y > 0) {
            val l = ls[i]; val rs = TelnetText.wrap(l, wc)
            for (k in rs.size - 1 downTo 0) {
                y -= ch
                if (y < height && y + ch > 0) row(c, l, rs[k], if (k + 1 < rs.size) rs[k + 1] else l.len, y)
            }
            i--
        }
        if (unread && up > ch) {
            val t = "new text  ▼"; p.textSize = 13f * resources.displayMetrics.scaledDensity
            val w = p.measureText(t); val m = p.textSize
            fill.color = 0xFF3D6BE0.toInt(); c.drawRoundRect(width / 2f - w / 2 - m, height - m * 2.6f, width / 2f + w / 2 + m, height - m * 0.6f, m, m, fill)
            p.color = Color.WHITE; p.isUnderlineText = false; p.isFakeBoldText = false; c.drawText(t, width / 2f - w / 2, height - m * 1.25f, p)
            p.textSize = size
        }
    }

    private fun row(c: Canvas, l: TelnetText.Line, from: Int, to: Int, y: Float) {
        var i = from
        while (i < to) {
            val a = l.at[i]; var j = i + 1
            while (j < to && l.at[j] == a) j++
            attrs(a, fb)
            val x = pad + (i - from) * cw
            if (fb[1] != 0) { fill.color = fb[1]; c.drawRect(x, y, pad + (j - from) * cw + 0.5f, y + ch + 0.5f, fill) }
            p.color = fb[0]; p.isUnderlineText = a and TelnetText.UNDER != 0L; p.isFakeBoldText = a and TelnetText.BOLD != 0L && !picture
            var k = i
            while (k < j) { // plain letters in one go; anything else on its own, so that columns stay straight
                if (l.ch[k] in ' '..'~') { var e = k + 1; while (e < j && l.ch[e] in ' '..'~') e++; c.drawText(l.ch, k, e - k, pad + (k - from) * cw, y + base, p); k = e }
                else {
                    val pair = Character.isHighSurrogate(l.ch[k]) && k + 1 < j
                    if (!block(c, l.ch[k], pad + (k - from) * cw, y)) {
                        // as a letter, not as an emoji, and no wider than its column (Chinese, Japanese and emoji pairs keep their size)
                        val t = if (pair) String(l.ch, k, 2) else if (l.ch[k] in '\u2190'..'\u27BF') l.ch[k] + "\uFE0E" else l.ch[k].toString()
                        val w = if (pair || l.ch[k] >= '\u2E80') 0f else p.measureText(t)
                        if (w > cw * 1.02f) p.textScaleX = cw / w
                        c.drawText(t, pad + (k - from) * cw, y + base, p); p.textScaleX = 1f
                    }
                    k += if (pair) 2 else 1
                }
            }
            i = j
        }
    }

    /** Blocks and lines of the PC character set, drawn to meet without gaps whatever the font. */
    private fun block(c: Canvas, q: Char, x: Float, y: Float): Boolean {
        fill.color = p.color; val r = x + cw + 0.5f; val b = y + ch + 0.5f; val mx = x + cw / 2; val my = y + ch / 2
        when (q) {
            '█' -> c.drawRect(x, y, r, b, fill)
            '▀' -> c.drawRect(x, y, r, my, fill)
            '▄' -> c.drawRect(x, my, r, b, fill)
            '▌' -> c.drawRect(x, y, mx, b, fill)
            '▐' -> c.drawRect(mx, y, r, b, fill)
            '░', '▒', '▓' -> { fill.alpha = if (q == '░') 64 else if (q == '▒') 128 else 192; c.drawRect(x, y, r, b, fill); fill.alpha = 255 }
            in '─'..'╬' -> {
                val s = LINES[q] ?: return false; val t = max(1f, cw / 9); val g = t * 1.4f // u r d l: 0 none, 1 single, 2 double
                fun h(x0: Float, x1: Float, n: Int) { if (n == 1) c.drawRect(x0, my - t / 2, x1, my + t / 2, fill) else if (n == 2) for (o in floatArrayOf(-g, g)) c.drawRect(x0, my + o - t / 2, x1, my + o + t / 2, fill) }
                fun v(y0: Float, y1: Float, n: Int) { if (n == 1) c.drawRect(mx - t / 2, y0, mx + t / 2, y1, fill) else if (n == 2) for (o in floatArrayOf(-g, g)) c.drawRect(mx + o - t / 2, y0, mx + o + t / 2, y1, fill) }
                val e = if (s.any { it == '2' }) g + t / 2 else t / 2
                v(y, my + e, s[0] - '0'); h(mx - e, r, s[1] - '0'); v(my - e, b, s[2] - '0'); h(x, mx + e, s[3] - '0')
            }
            else -> return false
        }
        return true
    }

    // ---- touch ----
    private val gestures = GestureDetector(ctx, object : GestureDetector.SimpleOnGestureListener() {
        override fun onDown(e: MotionEvent): Boolean { scroller.forceFinished(true); return true }
        override fun onScroll(a: MotionEvent?, b: MotionEvent, dx: Float, dy: Float): Boolean {
            if (scale.isInProgress) return false
            up = (up - dy).coerceIn(0f, limit()); if (up <= 0f) unread = false
            invalidate(); return true
        }
        override fun onFling(a: MotionEvent?, b: MotionEvent, vx: Float, vy: Float): Boolean {
            scroller.fling(0, up.toInt(), 0, vy.toInt(), 0, 0, 0, limit().toInt()); postInvalidateOnAnimation(); return true
        }
        override fun onSingleTapUp(e: MotionEvent): Boolean { if (unread && e.y > height - ch * 3) toEnd() else onTap?.invoke(); return true }
        override fun onLongPress(e: MotionEvent) { lineAt(e.y)?.let { onHold?.invoke(it) } }
    })
    private val scale = ScaleGestureDetector(ctx, object : ScaleGestureDetector.SimpleOnScaleGestureListener() {
        override fun onScale(d: ScaleGestureDetector): Boolean { letters *= d.scaleFactor; return true }
        override fun onScaleEnd(d: ScaleGestureDetector) { onLetters?.invoke(letters) }
    })

    private fun lineAt(ty: Float): String? {
        val all = total() * ch; var y = if (all < height - pad) pad / 2 + all else height - pad / 2 + up
        for (i in text.lines.size - 1 downTo 0) { y -= TelnetText.wrap(text.lines[i], wrapCols()).size * ch; if (ty >= y) return text.lines[i].toString().trim().ifEmpty { null } }
        return null
    }

    override fun computeScroll() {
        if (scroller.computeScrollOffset()) { up = scroller.currY.toFloat().coerceIn(0f, limit()); if (up <= 0f) unread = false; postInvalidateOnAnimation() }
    }

    @SuppressLint("ClickableViewAccessibility")
    override fun onTouchEvent(e: MotionEvent): Boolean { scale.onTouchEvent(e); gestures.onTouchEvent(e); return true }

    companion object {
        private val LINES = HashMap<Char, String>().apply {
            val k = "─│┌┐└┘├┤┬┴┼═║╒╓╔╕╖╗╘╙╚╛╜╝╞╟╠╡╢╣╤╥╦╧╨╩╪╫╬"
            val v = ("0101 1010 0110 0011 1100 1001 1110 1011 0111 1101 1111 0202 2020 0210 0120 0220 0012 0021 0022 1200 2100 2200 1002 2001 2002 " +
                "1210 2120 2220 1012 2021 2022 0212 0121 0222 1202 2101 2202 1212 2121 2222").split(' ')
            for (i in k.indices) put(k[i], v[i])
        }

        /** For the machine's picture in the list. */
        private fun sample() = TelnetText().apply {
            feed("\u001b[1;33mThe crossroads\u001b[0m\r\nTwo old roads meet at a leaning signpost. A lantern\r\nburns in the window of the inn to the east.\r\n\r\n" +
                "\u001b[32mObvious exits: north, east, south, west\u001b[0m\r\n\u001b[36mA grey cat is sitting here.\u001b[0m\r\n\r\n> look signpost\r\n" +
                "It points everywhere at once.\r\n\r\n> ")
        }
    }
}
