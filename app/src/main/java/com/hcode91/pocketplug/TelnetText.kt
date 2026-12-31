package com.hcode91.pocketplug

/**
 * What a text game has printed: lines with colours, from the ANSI/VT100 codes games use.
 * Lines keep their full length, so the view can wrap them to any width.
 */
class TelnetText(
    /** 0: lines are as long as the game makes them. Else the width at which the screen starts a new line (ANSI pictures count on 80). */
    private val width: Int = 0,
    /** codes 1 to 31 that aren't controls are pictures too (code page 437) */
    private val pcCharset: Boolean = false,
) {
    class Line {
        var ch = CharArray(32); var at = LongArray(32); var len = 0
        /** the view's cache: where each row starts when wrapped to [cols] */
        var cols = -1; var rows = ONE
        fun put(i: Int, c: Char, a: Long) {
            if (i >= ch.size) { val n = maxOf(i + 1, ch.size * 2); ch = ch.copyOf(n); at = at.copyOf(n) }
            while (len < i) { ch[len] = ' '; at[len] = PLAIN; len++ }
            ch[i] = c; at[i] = a; if (i >= len) len = i + 1
            cols = -1
        }
        fun cut(i: Int) { if (i < len) { len = i; cols = -1 } }
        override fun toString() = String(ch, 0, len)
    }

    val lines = ArrayList<Line>().apply { add(Line()) }
    /** lines dropped at the top so far (the view keeps its place with it) */
    var dropped = 0L; private set
    var row = 0; private set
    var col = 0; private set
    var bell = false

    private var home = 0
    private var fg = NONE; private var bg = NONE
    private var bold = false; private var under = false; private var inverse = false
    private var state = 0
    private val arg = StringBuilder()
    private var swallowed = 0
    private var keepRow = 0; private var keepCol = 0

    private fun attr(): Long {
        val f = if (fg in 0..7 && bold) fg + 8 else fg
        return (f.toLong() and 0x3FFFFFF) or ((bg.toLong() and 0x3FFFFFF) shl 26) or
            (if (bold) BOLD else 0L) or (if (under) UNDER else 0L) or (if (inverse) INVERSE else 0L)
    }

    fun clear() { lines.clear(); lines.add(Line()); row = 0; col = 0; home = 0; dropped = 0; reset(); state = 0 }
    private fun reset() { fg = NONE; bg = NONE; bold = false; under = false; inverse = false }

    /** The line the cursor is on: the game's prompt, usually. */
    fun prompt() = lines.getOrNull(row)?.toString().orEmpty()

    /** Our own words in the text (typed lines, "connected"), in one colour. */
    fun note(s: String, colour: Int) {
        val f = fg; val b = bold; val g = bg; val u = under; val i = inverse
        reset(); fg = colour
        for (c in s) if (c == '\n') { row(1); col = 0 } else print(c)
        fg = f; bold = b; bg = g; under = u; inverse = i
    }

    fun feed(s: String) { for (c in s) one(c); trim() }

    private fun trim() {
        if (lines.size <= MAX + 200) return
        val n = lines.size - MAX
        lines.subList(0, n).clear(); dropped += n
        row = maxOf(0, row - n); home = maxOf(0, home - n); keepRow = maxOf(0, keepRow - n)
    }

    private fun row(d: Int) { row = maxOf(0, row + d); while (row >= lines.size) lines.add(Line()) }

    private fun print(c: Char) {
        row(0)
        if (width > 0 && col >= width) { row(1); col = 0 }
        lines[row].put(col, c, attr()); col++
    }

    private fun one(c: Char) {
        when (state) {
            0 -> when (c) {
                '\u001b' -> state = 1
                '\n' -> { row(1); col = 0 }
                '\r' -> col = 0
                '\b' -> col = maxOf(0, col - 1)
                '\t' -> { val n = 8 - col % 8; repeat(n) { print(' ') } }
                '\u0007' -> bell = true
                '\u000c' -> wipe()
                '\u0000', '\u007f' -> {}
                else -> if (c >= ' ') print(c) else if (pcCharset) print(LOW[c.code])
            }
            1 -> { state = 0; arg.setLength(0)
                when (c) { '[' -> state = 2; ']', 'P', '_', '^' -> state = 3; '(', ')', '*', '+', '#', '%' -> state = 4
                    '7' -> { keepRow = row; keepCol = col }; '8' -> { row = keepRow; row(0); col = keepCol }
                    'D' -> row(1); 'E' -> { row(1); col = 0 }; 'M' -> row(-1); 'c' -> { reset(); wipe() } } }
            2 -> if (c in '@'..'~') { state = 0; control(c) } else if (arg.length < 64) arg.append(c) else state = 0
            3 -> if (c == '\u0007') state = 0 else if (c == '\u001b') state = 5
            4 -> state = 0
            5 -> state = if (c == '\\') 0 else 3
            // ANSI music: notes up to a shift-out character
            6 -> if (c == '\u000e' || c == '\n' || ++swallowed > 600) state = 0
        }
    }

    /** A cleared screen starts lower down, so what was there can still be read by scrolling up. */
    private fun wipe() {
        while (lines.size > 1 && lines.last().len == 0) lines.removeAt(lines.size - 1)
        if (lines.size > 1 || lines[0].len > 0) lines.add(Line())
        home = lines.size - 1; row = home; col = 0
    }

    private fun num(i: Int, d: Int): Int { val v = arg.split(';').getOrNull(i)?.toIntOrNull() ?: 0; return if (v == 0) d else minOf(v, 9999) }

    private fun control(c: Char) {
        if (arg.startsWith("?") || arg.startsWith(">") || arg.startsWith("<")) return
        row(0)
        when (c) {
            'm' -> colours()
            'A' -> row = maxOf(minOf(home, row), row - num(0, 1))
            'B' -> row(minOf(num(0, 1), 60))
            'C' -> { col += num(0, 1); if (width > 0) col = minOf(col, width - 1) else col = minOf(col, 400) }
            'D' -> col = maxOf(0, col - num(0, 1))
            'G' -> col = minOf(num(0, 1), 400) - 1
            'H', 'f' -> {
                if (home == 0 && lines.size > 24) home = lines.size - 24
                row = home; row(minOf(num(0, 1), 100) - 1); col = minOf(num(1, 1), 400) - 1
            }
            'J' -> when (arg.toString().toIntOrNull() ?: 0) {
                2, 3 -> wipe()
                0 -> { lines[row].cut(col); while (lines.size > row + 1) lines.removeAt(lines.size - 1) }
            }
            'K' -> when (arg.toString().toIntOrNull() ?: 0) {
                0 -> lines[row].cut(col)
                1 -> for (i in 0..minOf(col, lines[row].len - 1)) lines[row].put(i, ' ', attr())
                2 -> lines[row].cut(0)
            }
            's' -> { keepRow = row; keepCol = col }
            'u' -> { row = keepRow; row(0); col = keepCol }
            'M', 'N' -> if (pcCharset) { state = 6; swallowed = 0 }
        }
    }

    private fun colours() {
        val p = arg.replace(Regex(":"), ";").split(';').map { it.toIntOrNull() ?: 0 }
        var i = 0
        while (i < p.size) {
            when (val v = p[i]) {
                0 -> reset()
                1 -> bold = true
                2, 22 -> bold = false
                4 -> under = true
                24 -> under = false
                7 -> inverse = true
                27 -> inverse = false
                in 30..37 -> fg = v - 30
                in 40..47 -> bg = v - 40
                in 90..97 -> fg = v - 82
                in 100..107 -> bg = v - 92
                39 -> fg = NONE
                49 -> bg = NONE
                38, 48 -> {
                    val col = when (p.getOrNull(i + 1)) {
                        5 -> (p.getOrNull(i + 2) ?: 0).coerceIn(0, 255).also { i += 2 }
                        2 -> { fun q(k: Int): Int = (p.getOrNull(i + k) ?: 0).coerceIn(0, 255)
                            (RGB or (q(2) shl 16) or (q(3) shl 8) or q(4)).also { i += 4 } }
                        else -> null
                    }
                    if (col != null) if (v == 38) fg = col else bg = col
                }
            }
            i++
        }
    }

    companion object {
        const val MAX = 5000
        const val NONE = 0x2000000
        const val RGB = 0x1000000
        const val PLAIN = NONE.toLong() or (NONE.toLong() shl 26)
        const val BOLD = 1L shl 52; const val UNDER = 1L shl 53; const val INVERSE = 1L shl 54
        private val ONE = intArrayOf(0)
        private const val LOW = " ☺☻♥♦♣♠•◘○◙♂♀♪♫☼►◄↕‼¶§▬↨↑↓→←∟↔▲▼"
        private val BASE = intArrayOf(0x000000, 0xCD3131, 0x2EBD5B, 0xD7BA2E, 0x4A7DF0, 0xC558D8, 0x22B8CF, 0xD0D0D0,
            0x7A7A7A, 0xFF6B6B, 0x5CF08A, 0xFFF06A, 0x85A8FF, 0xF08CFF, 0x6CEBFF, 0xFFFFFF)
        // ANSI pictures want the PC's own sixteen
        private val PC = intArrayOf(0x000000, 0xAA0000, 0x00AA00, 0xAA5500, 0x0000AA, 0xAA00AA, 0x00AAAA, 0xAAAAAA,
            0x555555, 0xFF5555, 0x55FF55, 0xFFFF55, 0x5555FF, 0xFF55FF, 0x55FFFF, 0xFFFFFF)
        fun rgb(c: Int, pc: Boolean): Int = when {
            c and RGB != 0 -> c and 0xFFFFFF
            c < 16 -> (if (pc) PC else BASE)[c]
            c < 232 -> {
                val n = c - 16
                fun l(v: Int) = if (v == 0) 0 else 55 + v * 40
                (l(n / 36) shl 16) or (l(n / 6 % 6) shl 8) or l(n % 6)
            }
            else -> { val g = 8 + (c - 232) * 10; (g shl 16) or (g shl 8) or g }
        }

        /** Row starts of a line [cols] wide, broken at spaces where there are any. */
        fun wrap(l: Line, cols: Int): IntArray {
            if (l.cols == cols) return l.rows
            var r = ONE
            if (l.len > cols) {
                val o = ArrayList<Int>(); var s = 0
                while (true) {
                    o += s
                    if (l.len - s <= cols) break
                    var e = s + cols
                    if (l.ch[e] != ' ') { var k = e; while (k > s && l.ch[k - 1] != ' ') k--; if (k > s + cols / 3) e = k }
                    else while (e < l.len && l.ch[e] == ' ') e++
                    if (e >= l.len) break
                    s = e
                }
                r = o.toIntArray()
            }
            l.cols = cols; l.rows = r
            return r
        }
    }
}
