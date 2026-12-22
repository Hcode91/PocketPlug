package com.hcode91.pocketplug

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PointF
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import com.hcode91.pocketplug.HhSkin.Control
import com.hcode91.pocketplug.HhSkin.Kind
import com.hcode91.pocketplug.HhSkin.Led
import com.hcode91.pocketplug.HhSkin.LedKind

/*
 * More [HhSkin]s. The lights, printing and key positions follow MAME's layouts, which were
 * traced from the real units; the cases round them are plain ones (no photo to go by yet).
 */
internal fun hhSkinMore(id: String): HhSkin? = when (id) {
    "cmsport" -> multisport()
    "cnbaskb" -> courtBasketball()
    "cnfball" -> dashFootball()
    "cnfball2" -> gridFootball()
    "cnsector" -> submarineConsole()
    "comp4" -> codeBreaker()
    "cmspacmn" -> mazeTabletop()
    "comil" -> quizPad()
    "colecofl" -> keypadStick()
    else -> null
}

private const val RED = 0xFFFF2A2A.toInt()
private fun ink(size: Float, color: Int = Color.WHITE, align: Paint.Align = Paint.Align.CENTER) =
    Paint(Paint.ANTI_ALIAS_FLAG).apply { textAlign = align; typeface = Typeface.DEFAULT_BOLD; textSize = size; this.color = color }

/** a plain moulded case with a lighter top edge */
private fun case(c: Canvas, p: Paint, s: Paint, l: Float, t: Float, r: Float, b: Float, rad: Float, color: Int, edge: Int) {
    p.color = 0x55000000; c.drawRoundRect(l + 10f, t + 14f, r + 10f, b + 14f, rad, rad, p)
    p.color = color; c.drawRoundRect(l, t, r, b, rad, rad, p)
    p.color = Color.BLACK
    p.shader = LinearGradient(0f, t, 0f, t + 260f, 0x30FFFFFF, 0x00FFFFFF, Shader.TileMode.CLAMP)
    c.drawRoundRect(l, t, r, b, rad, rad, p); p.shader = null
    s.color = edge; s.strokeWidth = 5f; c.drawRoundRect(l, t, r, b, rad, rad, s)
}

/** Conic Electronic Multisport: 5 x 6 players, a lamp in each top corner for the goals, two digits below. */
private fun multisport(): HhSkin {
    fun lx(x: Float) = 230f + x * 45f
    fun ly(y: Float) = 270f + y * 45f
    val leds = ArrayList<Led>()
    leds += Led(LedKind.ROUND, 5, 7, lx(0f), ly(0f), 17f, RED)
    leds += Led(LedKind.ROUND, 6, 7, lx(12f), ly(0f), 17f, RED)
    for ((k, col) in listOf(7, 6, 5, 4, 3, 0).withIndex()) for (row in 0 until 5)
        leds += Led(LedKind.ROUND, row, col, lx(row * 3f), ly(2.5f + k * 2.5f), 15f, RED)
    leds += Led(LedKind.DIGIT, 5, 0, 440f, 1160f, 120f, RED)
    leds += Led(LedKind.DIGIT, 6, 0, 560f, 1160f, 120f, RED)
    fun arrow(x: Float, y: Float, bit: Int, f: String) = Control(Kind.BUTTON, x, y, 55f, color = 0xFFE8A028.toInt(), bit = bit, bw = 130f, bh = 90f, face = f, faceColor = 0xFF302010.toInt(), faceSize = 44f)
    return HhSkin(
        1000f, 1840f, 0xFF20242A.toInt(), screen = RectF(), bezel = 0, bezelPad = 0f, menu = PointF(500f, 130f),
        controls = listOf(
            arrow(300f, 1450f, 1, "▲"), arrow(300f, 1670f, 2, "▼"), arrow(190f, 1560f, 4, "◀"), arrow(410f, 1560f, 8, "▶"),
            Control(Kind.BUTTON, 760f, 1470f, 62f, color = 0xFFD83028.toInt(), bit = 0x10, bw = 220f, bh = 110f, face = "SHOOT", faceSize = 34f),
            Control(Kind.BUTTON, 760f, 1630f, 62f, color = 0xFF3A64B8.toInt(), bit = 0x20, bw = 220f, bh = 90f, face = "SCORE", faceSize = 32f),
            Control(Kind.SWITCH, 320f, 1306f, 34f, color = 0xFFD8D8D8.toInt(), option = 0, positions = listOf("BASK", "SOCR", "HOCK"), labelSize = 22f),
            Control(Kind.SWITCH, 760f, 1306f, 34f, color = 0xFFD8D8D8.toInt(), option = 1, positions = listOf("AMA", "PRO"), labelSize = 22f),
        ),
        leds = leds,
        drawBody = { c, p, s ->
            case(c, p, s, 70f, 50f, 930f, 1770f, 70f, 0xFF2A2D33.toInt(), 0xFF50545C.toInt())
            p.color = 0xFF0C0D0E.toInt(); c.drawRoundRect(130f, 190f, 870f, 1255f, 30f, 30f, p)
            // a plain pitch that suits all three games (the real one has clip-on overlays)
            s.color = 0xFFD8D8D0.toInt(); s.strokeWidth = 5f
            c.drawRect(170f, 330f, 830f, 1070f, s)
            c.drawLine(170f, 700f, 830f, 700f, s); c.drawCircle(500f, 700f, 90f, s)
            c.drawRect(390f, 330f, 610f, 400f, s); c.drawRect(390f, 1000f, 610f, 1070f, s)
            c.drawText("GOAL", lx(0f), ly(0f) - 34f, ink(22f)); c.drawText("GOAL", lx(12f), ly(0f) - 34f, ink(22f))
        },
    )
}

/** Conic Electronic Basketball: a sideways court of 5 x 6 players, TIME and SCORE digits above. */
private fun courtBasketball(): HhSkin {
    fun lx(x: Float) = 500f + x * 48f
    fun ly(y: Float) = 90f + y * 40f
    val leds = ArrayList<Led>()
    for ((k, row) in listOf(6, 5, 4, 3, 2).withIndex()) for (col in 0 until 6)
        leds += Led(LedKind.ROUND, row, col, lx(3.5f + col * 3f), ly(5.5f + k * 2.5f), 14f, RED)
    leds += Led(LedKind.DIGIT, 8, 0, lx(10.3f), ly(2f), 84f, RED)
    leds += Led(LedKind.DIGIT, 7, 0, lx(11.75f), ly(2f), 84f, RED)
    fun key(x: Float, y: Float, bit: Int, f: String) = Control(Kind.BUTTON, x, y, 50f, color = 0xFFF0F0EA.toInt(), bit = bit, bw = 110f, bh = 96f, face = f, faceColor = 0xFF303030.toInt(), faceSize = 42f)
    return HhSkin(
        2000f, 960f, 0xFF20242A.toInt(), screen = RectF(), bezel = 0, bezelPad = 0f, menu = PointF(1760f, 130f), landscape = true,
        controls = listOf(
            key(280f, 340f, 1, "▲"), key(280f, 600f, 2, "▼"), key(170f, 470f, 4, "◀"), key(390f, 470f, 8, "▶"),
            Control(Kind.BUTTON, 1760f, 450f, 105f, color = 0xFFE86020.toInt(), base = 0xFF7A2C0A.toInt(), bit = 0x10, label = "SHOOT", labelSize = 34f),
            Control(Kind.SWITCH, 280f, 820f, 28f, color = 0xFFD8D8D8.toInt(), option = 0, positions = listOf("1", "2"), labelSize = 26f, label = "SKILL", labelAbove = true),
        ),
        leds = leds,
        drawBody = { c, p, s ->
            case(c, p, s, 40f, 40f, 1950f, 920f, 90f, 0xFF8A4A22.toInt(), 0xFFB87A4A.toInt())
            p.color = 0xFF101010.toInt(); c.drawRoundRect(500f, 80f, 1560f, 840f, 30f, 30f, p)
            c.drawText("TIME", lx(6.5f), ly(2f) + 18f, ink(52f)); c.drawText("SCORE", lx(15.6f), ly(2f) + 18f, ink(52f))
            s.color = Color.WHITE; s.strokeWidth = 6f
            c.drawRect(lx(2.1f), ly(4.1f), lx(20f), ly(16.9f), s)
            c.drawLine(lx(11f), ly(4.1f), lx(11f), ly(16.9f), s); c.drawCircle(lx(11f), ly(10.5f), 74f, s)
            for (left in listOf(true, false)) {
                val x0 = if (left) lx(2.1f) else lx(20f); val d = if (left) 1f else -1f
                c.drawLine(x0, ly(8.6f), x0 + d * 235f, ly(8.6f), s); c.drawLine(x0, ly(12.4f), x0 + d * 235f, ly(12.4f), s)
                c.drawArc(RectF(x0 + d * 235f - 76f, ly(8.6f), x0 + d * 235f + 76f, ly(12.4f)), if (left) -90f else 90f, 180f, false, s)
            }
        },
    )
}

/** Conic Electronic Football: the 9 x 3 field of dashes with the scoreboard of seven digits over it. */
private fun dashFootball(): HhSkin {
    val sx = 4.75f
    fun lx(x: Float) = 65f + (x + 0.5f) * sx
    fun ly(y: Float) = 300f + y * sx
    val leds = ArrayList<Led>()
    for ((x, row) in listOf(27f to 7, 43f to 6, 75f to 5, 91f to 4, 107f to 3, 139f to 1, 155f to 0)) leds += Led(LedKind.DIGIT, row, 0, lx(x), ly(24f), 78f, RED)
    for (i in 0 until 9) for ((k, col) in listOf(10, 9, 8).withIndex())
        leds += Led(LedKind.HBAR, 8 - i, col, lx(11.5f + i * 20f), ly(63f + k * 17f), 21f, RED)
    fun key(x: Float, y: Float, bit: Int, label: String, face: String = "", col: Int = 0xFFF2F2EC.toInt()) =
        Control(Kind.BUTTON, x, y, 56f, color = col, bit = bit, bw = 150f, bh = 105f, face = face, faceColor = 0xFF24402A.toInt(), faceSize = 44f, label = label, labelSize = 27f)
    return HhSkin(
        1000f, 1700f, 0xFF1C2A20.toInt(), screen = RectF(), bezel = 0, bezelPad = 0f, menu = PointF(500f, 175f),
        controls = listOf(
            key(200f, 1080f, 0x40, "SCORE"), key(200f, 1290f, 0x80, "STATUS"),
            key(500f, 1080f, 0x1, "", "▲"), key(500f, 1330f, 0x2, "", "▼"),
            key(800f, 1080f, 0x20, "KICK"), key(800f, 1290f, 0x10, "FORWARD", "▶"),
            Control(Kind.SWITCH, 200f, 1510f, 28f, color = 0xFFE8E8E8.toInt(), option = 0, positions = listOf("1", "2"), label = "PRO", labelAbove = true, labelSize = 26f),
        ),
        leds = leds,
        drawBody = { c, p, s ->
            case(c, p, s, 30f, 60f, 970f, 1640f, 80f, 0xFF2F7A3E.toInt(), 0xFF5CA86A.toInt())
            // scoreboard
            p.color = 0xFFF4F4EE.toInt(); c.drawRect(lx(2f), ly(0f), lx(181f), ly(48f), p)
            p.color = 0xFF0A0A0A.toInt(); c.drawRect(lx(4f), ly(11f), lx(179f), ly(37f), p)
            p.color = 0xFFF4F4EE.toInt(); c.drawRect(lx(58f), ly(1f), lx(60f), ly(47f), p); c.drawRect(lx(123f), ly(1f), lx(125f), ly(47f), p)
            val t = ink(26f, 0xFF20502C.toInt())
            c.drawText("DOWN", lx(31f), ly(8f), t); c.drawText("FIELD POSITION", lx(91.5f), ly(8f), t); c.drawText("YARDS TO GO", lx(152f), ly(8f), t)
            c.drawText("HOME", lx(31f), ly(45f), t); c.drawText("TIME REMAINING", lx(91.5f), ly(45f), t); c.drawText("VISITOR", lx(152f), ly(45f), t)
            // field
            p.color = 0xFFF4F4EE.toInt(); c.drawRect(lx(-1f), ly(53f), lx(184f), ly(107f), p)
            p.color = 0xFF0A0A0A.toInt()
            for (i in 0 until 9) for (k in 0 until 3) c.drawRect(lx(2f + i * 20f), ly(55f + k * 17f), lx(21f + i * 20f), ly(55f + k * 17f + 16f), p)
            p.color = 0xFF265F32.toInt(); c.drawRoundRect(70f, 960f, 930f, 1590f, 50f, 50f, p)
        },
    )
}

/** Conic Electronic Football II: nine digits that double as the top row of the field, two rows of dashes under them. */
private fun gridFootball(): HhSkin {
    val k0 = 2.04f
    fun lx(x: Float) = 102f + (x + 5f) * k0
    fun ly(y: Float) = 460f + (y + 52f) * k0
    val leds = ArrayList<Led>()
    for (i in 0 until 9) {
        leds += Led(LedKind.DIGIT, 8 - i, 0, lx(15f + i * 44f), ly(0.5f), 72f, RED)
        leds += Led(LedKind.HBAR, 8 - i, 8, lx(14.5f + i * 44f), ly(44f), 19f, RED)
        leds += Led(LedKind.HBAR, 8 - i, 9, lx(14.5f + i * 44f), ly(73f), 19f, RED)
    }
    fun key(x: Float, y: Float, bit: Int, label: String, face: String = "", col: Int = 0xFFE89A24.toInt()) =
        Control(Kind.BUTTON, x, y, 56f, color = col, bit = bit, bw = 140f, bh = 100f, face = face, faceColor = 0xFF302008.toInt(), faceSize = 42f, label = label, labelSize = 26f)
    return HhSkin(
        1000f, 1760f, 0xFF26201A.toInt(), screen = RectF(), bezel = 0, bezelPad = 0f, menu = PointF(500f, 190f),
        controls = listOf(
            key(290f, 1110f, 0x1, "", "▲"), key(290f, 1390f, 0x2, "", "▼"), key(170f, 1250f, 0x4, "", "◀"), key(410f, 1250f, 0x8, "", "▶"),
            key(760f, 1110f, 0x10, "KICK / PASS", "", 0xFFD83028.toInt()),
            key(670f, 1330f, 0x40, "SCORE", "", 0xFFEDEDE6.toInt()), key(850f, 1330f, 0x80, "STATUS", "", 0xFFEDEDE6.toInt()),
            Control(Kind.SWITCH, 290f, 1570f, 38f, color = 0xFFE8E8E8.toInt(), option = 0, positions = listOf("RUN", "PASS"), label = "PLAY SELECTOR", labelAbove = true, labelSize = 24f),
            Control(Kind.SWITCH, 760f, 1570f, 38f, color = 0xFFE8E8E8.toInt(), option = 1, positions = listOf("1", "2"), label = "PRO", labelAbove = true, labelSize = 24f),
        ),
        leds = leds,
        drawBody = { c, p, s ->
            case(c, p, s, 40f, 70f, 960f, 1700f, 80f, 0xFF4A3524.toInt(), 0xFF7C6248.toInt())
            p.color = 0xFF1E6A34.toInt(); c.drawRoundRect(70f, 330f, 930f, 950f, 20f, 20f, p)
            p.color = 0xFF0A0A0A.toInt(); c.drawRect(lx(-9f), ly(-52f), lx(394f), ly(111f), p)
            p.color = Color.WHITE
            for (i in 0..9) { val x = lx(-6f + i * 44f); c.drawRect(x - 2f, ly(-52f), x + 2f, ly(111f), p)
                for (y in listOf(2f, 29f, 56f)) c.drawRect(x - 6f, ly(y), x + 6f, ly(y) + 4f, p) }
            val t = ink(27f)
            c.drawText("DOWN", lx(38f), 420f, t); c.drawText("FIELD POSITION", lx(192f), 420f, t); c.drawText("YARDS TO GO", lx(338f), 420f, t)
            c.drawText("HOME", lx(38f), 870f, t); c.drawText("TIME REMAINING", lx(192f), 870f, t); c.drawText("VISITOR", lx(338f), 870f, t)
            p.color = 0xFF3A2A1C.toInt(); c.drawRoundRect(80f, 1000f, 920f, 1650f, 50f, 50f, p)
        },
    )
}

/** Parker Brothers Code Name: Sector: the ship's digits and compass on the left, the "combat information center" keys on the right. */
private fun submarineConsole(): HhSkin {
    val k = 8.2f
    fun lx(x: Float) = 50f + (x + 2f) * k
    fun ly(y: Float) = 45f + (y + 1f) * k
    val red = 0xFF5A0A0E.toInt(); val grey = 0xFFBFBABA.toInt()
    val leds = ArrayList<Led>()
    for ((x, row) in listOf(10f to 5, 31f to 4, 52f to 3, 62f to 2, 72f to 1, 82f to 0)) leds += Led(LedKind.DIGIT, row, 0, lx(x), ly(24.5f), 118f, 0xFFFF4034.toInt())
    for ((row, xy) in listOf(6 to (46f to 66f), 7 to (46f to 130f), 8 to (78f to 98f), 9 to (14f to 98f)))
        leds += Led(LedKind.ROUND, row, 0, lx(xy.first), ly(xy.second), 20f, 0xFFFF4034.toInt())
    fun key(x: Float, y: Float, bit: Int, small: Boolean = false) = Control(Kind.BUTTON, lx(x), ly(y), 34f, color = 0xFFE9E6DE.toInt(), bit = bit,
        bw = if (small) 62f else 134f, bh = 66f, shine = true)
    fun dot(x: Float, y: Float, bit: Int) = Control(Kind.BUTTON, lx(x), ly(y), 24f, color = 0xFFE9E6DE.toInt(), base = 0xFF2A0406.toInt(), bit = bit)
    return HhSkin(
        2000f, 1270f, 0xFF16181A.toInt(), screen = RectF(), bezel = 0, bezelPad = 0f, menu = PointF(lx(212f), ly(17f)), landscape = true,
        controls = listOf(
            key(115f, 37f, 1 shl 8), key(163f, 37f, 1 shl 9), key(211f, 37f, 1 shl 7),
            key(115f, 59f, 1 shl 2), key(139f, 59f, 1 shl 3), dot(163f, 59f, 1 shl 11), key(187f, 59f, 1 shl 1), key(211f, 59f, 1 shl 0),
            key(115f, 106f, 1 shl 6), key(139f, 106f, 1 shl 5), key(163f, 106f, 1 shl 4), dot(187f, 106f, 1 shl 10), key(211f, 106f, 1 shl 12, true),
        ),
        leds = leds,
        drawBody = { c, p, s ->
            case(c, p, s, 24f, 20f, 1976f, 1250f, 50f, 0xFF98B2A6.toInt(), 0xFFC4D6CC.toInt())
            // display
            p.color = 0xFF0A0808.toInt(); c.drawRect(lx(-2f), ly(0f), lx(92f), ly(50f), p)
            s.color = 0xFFE8E4E0.toInt(); s.strokeWidth = 5f
            for (y in listOf(4.5f, 12.5f, 44.5f)) c.drawLine(lx(0f), ly(y), lx(92f), ly(y), s)
            c.drawLine(lx(20.5f), ly(36.5f), lx(92f), ly(36.5f), s)
            for (x in listOf(20.5f, 41.5f)) c.drawLine(lx(x), ly(4.5f), lx(x), ly(44.5f), s)
            c.drawLine(lx(67.5f), ly(4.5f), lx(67.5f), ly(12.5f), s)
            val t = ink(38f)
            for ((x, w) in listOf(10f to "SHIP", 31f to "SPEED", 55f to "NORTH", 79f to "EAST")) c.drawText(w, lx(x), ly(10.2f), t)
            c.drawText("DEPTH", lx(31f), ly(42.2f), t); c.drawText("RANGE", lx(67f), ly(42.2f), t)
            // compass
            p.color = red; c.drawRect(lx(-2f), ly(56f), lx(92f), ly(142f), p); c.drawRect(lx(99f), ly(-1f), lx(230f), ly(142f), p)
            s.color = 0xFFD8D4D0.toInt(); c.drawCircle(lx(46f), ly(98f), 32f * k, s)
            val g = ink(46f, grey)
            for ((w, x, y) in listOf(Triple("NW", 14f, 68f), Triple("NE", 78f, 68f), Triple("SW", 14f, 132f), Triple("SE", 78f, 132f),
                Triple("N", 46f, 79f), Triple("S", 46f, 121f), Triple("E", 68f, 100f), Triple("W", 26f, 100f))) c.drawText(w, lx(x), ly(y), g)
            // key groups
            c.drawText("COMBAT INFORMATION CENTER", lx(155f), ly(19f), ink(56f, grey))
            s.color = grey; s.strokeWidth = 5f
            c.drawRect(lx(102f), ly(28f), lx(152f), ly(46f), s); c.drawRect(lx(174f), ly(28f), lx(224f), ly(46f), s)
            c.drawPath(Path().apply { moveTo(lx(102f), ly(49f)); lineTo(lx(151f), ly(49f)); lineTo(lx(151f), ly(75f)); lineTo(lx(175f), ly(75f)); lineTo(lx(175f), ly(49f))
                lineTo(lx(224f), ly(49f)); lineTo(lx(224f), ly(92f)); lineTo(lx(102f), ly(92f)); close() }, s)
            c.drawRect(lx(102f), ly(97f), lx(176f), ly(130f), s); c.drawRect(lx(198f), ly(97f), lx(224f), ly(130f), s)
            val m = ink(32f, grey)
            for ((w, x, y) in listOf(Triple("NEXT", 136f, 36.5f), Triple("SHIP", 136f, 41.5f), Triple("RECALL", 163f, 47.5f), Triple("MOVE", 190f, 36.5f), Triple("SHIP", 190f, 41.5f),
                Triple("LEFT", 115f, 69.5f), Triple("RIGHT", 139f, 69.5f), Triple("EVASIVE", 163f, 67f), Triple("SUB", 163f, 72f), Triple("SLOWER", 187f, 69.5f), Triple("FASTER", 211f, 69.5f),
                Triple("RANGE", 115f, 116.5f), Triple("AIM", 139f, 116.5f), Triple("FIRE", 163f, 116.5f), Triple("SUB", 187f, 114f), Triple("FINDER", 187f, 119f), Triple("TEACH", 211f, 116.5f), Triple("MODE", 211f, 121.5f)))
                c.drawText(w, lx(x), ly(y), m)
            val b = ink(46f, grey)
            c.drawText("STEERING", lx(127f), ly(76.5f), b); c.drawText("SPEED", lx(199f), ly(76.5f), b)
            c.drawText("NAVIGATIONAL PROGRAMMING", lx(163f), ly(87f), b); c.drawText("SONAR CONTROL", lx(139f), ly(124.5f), b)
        },
    )
}

/** Milton Bradley Comp IV: two columns of five lamps (right number / right place) over a blue keypad with white keys. */
private fun codeBreaker(): HhSkin {
    val k = 14f
    fun lx(x: Float) = 80f + (x + 0f) * k
    fun ly(y: Float) = 210f + (y + 1f) * k
    val leds = ArrayList<Led>()
    for ((i, col) in listOf(4, 10, 2, 1, 0).withIndex()) leds += Led(LedKind.HBAR, 0, col, lx(12f), ly(5f + i * 7f), 50f, 0xFFFF3A20.toInt())
    for ((i, col) in listOf(9, 8, 7, 6, 5).withIndex()) leds += Led(LedKind.HBAR, 0, col, lx(48f), ly(5f + i * 7f), 50f, 0xFFFF3A20.toInt())
    val keys = listOf("7" to 7, "8" to 8, "9" to 9, "4" to 4, "5" to 5, "6" to 6, "1" to 1, "2" to 2, "3" to 3, "R" to 10, "0" to 0, "E" to 11)
    return HhSkin(
        1000f, 1720f, 0xFF1E1A1A.toInt(), screen = RectF(), bezel = 0, bezelPad = 0f, menu = PointF(500f, 130f),
        controls = keys.mapIndexed { i, (f, bit) ->
            Control(Kind.BUTTON, lx(14f + (i % 3) * 16f), ly(51f + (i / 3) * 12f), 60f, color = 0xFFF4F2EC.toInt(), bit = 1 shl bit, bw = 172f, bh = 116f,
                face = f, faceColor = 0xFF1E3A48.toInt(), faceSize = 64f)
        },
        leds = leds,
        drawBody = { c, p, s ->
            case(c, p, s, 40f, 50f, 960f, 1640f, 60f, 0xFF2A2020.toInt(), 0xFF5A4A48.toInt())
            p.color = 0xFF330A03.toInt(); c.drawRect(lx(-1f), ly(-1f), lx(61f), ly(42f), p)
            // the ladder of steps between the lamps, 5 (or R) down to 1
            for (i in 0 until 5) {
                p.color = 0xFF6A2A18.toInt(); c.drawRect(lx(18f), ly(2f + i * 7f), lx(42f), ly(8f + i * 7f), p)
                p.color = 0xFF330A03.toInt(); c.drawRect(lx(24f + i * 0f), ly(2f + i * 7f), lx(36f), ly(8f + i * 7f), p)
                c.drawText("${5 - i}", lx(30f), ly(7f + i * 7f), ink(66f, 0xFFF0D8C8.toInt()))
            }
            c.drawText("R", lx(39.3f), ly(6.6f), ink(44f, 0xFFF0D8C8.toInt()))
            c.drawText("NUMBER", lx(12f), ly(40.4f), ink(38f, 0xFFF0D8C8.toInt())); c.drawText("SEQUENCE", lx(48f), ly(40.4f), ink(38f, 0xFFF0D8C8.toInt()))
            p.color = Color.WHITE; c.drawRect(lx(-1f), ly(42f), lx(61f), ly(43.5f), p)
            p.color = 0xFF468CAA.toInt(); c.drawRect(lx(-1f), ly(43.5f), lx(61f), ly(97f), p)
        },
    )
}

/** Coleco's Ms. Pac-Man tabletop: the tall colour tube in the same cabinet shape as the others of the series, two sticks. */
private fun mazeTabletop(): HhSkin {
    val blue = 0xFF3FA0DC.toInt(); val pink = 0xFFF27BA8.toInt()
    return HhSkin(
        1000f, 1500f, 0xFF101820.toInt(),
        screen = RectF(322f, 196f, 678f, 986f), bezel = 0xFF050608.toInt(), bezelPad = 10f, menu = PointF(500f, 1465f),
        controls = listOf(
            Control(Kind.STICK, 280f, 1230f, 100f, color = 0xFFE03030.toInt(), base = 0xFF2A2A2E.toInt(), arrows = true, eightWay = false, label = "1", labelSize = 26f),
            Control(Kind.STICK, 720f, 1230f, 100f, color = 0xFFE03030.toInt(), base = 0xFF2A2A2E.toInt(), arrows = true, eightWay = false, stickShift = 12, label = "2", labelSize = 26f),
            Control(Kind.SWITCH, 500f, 1300f, 28f, color = 0xFFF4F4F4.toInt(), option = 0, positions = listOf("1", "2"), label = "SKILL", labelAbove = true, labelSize = 24f),
        ),
        drawBody = { c, p, s ->
            p.color = 0x66000000; c.drawRoundRect(88f, 48f, 928f, 1448f, 40f, 40f, p)
            p.color = Color.BLACK
            p.shader = LinearGradient(0f, 40f, 0f, 1440f, intArrayOf(0xFF6CC0F0.toInt(), blue, 0xFF2A78AC.toInt()), null, Shader.TileMode.CLAMP)
            c.drawRoundRect(80f, 40f, 920f, 1440f, 40f, 40f, p); p.shader = null
            p.color = pink; c.drawRoundRect(150f, 70f, 850f, 160f, 14f, 14f, p)
            p.color = 0xFFFDF2F6.toInt(); for (i in 0 until 9) c.drawCircle(200f + i * 75f, 115f, 12f, p)
            p.color = 0xFF10131C.toInt(); c.drawRoundRect(270f, 172f, 730f, 1012f, 24f, 24f, p)
            p.color = 0xFFF6F6F2.toInt(); c.drawRoundRect(110f, 1040f, 890f, 1410f, 28f, 28f, p)
            p.color = 0xFF2F83B8.toInt(); c.drawRoundRect(124f, 1054f, 876f, 1396f, 22f, 22f, p)
            s.color = pink; s.strokeWidth = 8f; c.drawRoundRect(134f, 1064f, 866f, 1386f, 18f, 18f, s)
            val t = ink(22f)
            c.drawText("◀ 1 PLAYER", 500f, 1120f, t); c.drawText("▼ 2 PLAYERS", 500f, 1152f, t); c.drawText("▲ DEMO", 500f, 1184f, t)
        },
    )
}

/** Character Options Who Wants to Be a Millionaire?: the answer keys, the three lifelines and "walk away". */
private fun quizPad(): HhSkin {
    val gold = 0xFFE8B030.toInt()
    fun answer(x: Float, y: Float, bit: Int, f: String) = Control(Kind.BUTTON, x, y, 70f, color = 0xFF2A3E9C.toInt(), bit = bit, bw = 210f, bh = 130f, face = f, faceColor = gold, faceSize = 70f)
    fun life(x: Float, bit: Int, f: String, col: Int = 0xFF5A2A8C.toInt()) = Control(Kind.BUTTON, x, 200f, 46f, color = col, bit = bit, bw = 196f, bh = 104f, face = f, faceSize = 28f)
    return HhSkin(
        1000f, 800f, 0xFF0B0814.toInt(), screen = RectF(), bezel = 0, bezelPad = 0f, menu = PointF(-1f, -1f),
        controls = listOf(
            life(160f, 1 shl 8, "50:50"), life(387f, 1 shl 9, "PHONE A\nFRIEND"), life(613f, 1 shl 10, "ASK THE\nAUDIENCE"), life(840f, 1 shl 11, "WALK\nAWAY", 0xFF8C2A34.toInt()),
            answer(300f, 440f, 1 shl 4, "A"), answer(700f, 440f, 1 shl 5, "B"), answer(300f, 640f, 1 shl 6, "C"), answer(700f, 640f, 1 shl 7, "D"),
        ),
        drawBody = { c, p, s ->
            case(c, p, s, 30f, 60f, 970f, 770f, 120f, 0xFF161A40.toInt(), gold)
            s.color = 0xFF4A58B0.toInt(); s.strokeWidth = 4f; c.drawLine(80f, 320f, 920f, 320f, s)
        },
    )
}

/** The Colecovision Flashback's controller: a short stick, a fire button on each side, MENU and the 12-key pad. */
private fun keypadStick(): HhSkin {
    val controls = ArrayList<Control>()
    controls += Control(Kind.STICK, 290f, 470f, 165f, color = 0xFF2C2C30.toInt(), base = 0xFF0C0C0E.toInt(), arrows = true)
    controls += Control(Kind.BUTTON, 145f, 180f, 60f, color = 0xFFC82820.toInt(), bit = 1 shl 4, bw = 190f, bh = 100f, face = "FIRE L", faceSize = 32f)
    controls += Control(Kind.BUTTON, 435f, 180f, 60f, color = 0xFFC82820.toInt(), bit = 1 shl 5, bw = 190f, bh = 100f, face = "FIRE R", faceSize = 32f)
    controls += Control(Kind.BUTTON, 290f, 730f, 36f, color = 0xFF6A6A70.toInt(), bit = 1 shl 6, bw = 150f, bh = 62f, face = "MENU", faceSize = 28f)
    val keys = listOf("1", "2", "3", "4", "5", "6", "7", "8", "9", "*", "0", "#")
    for ((i, f) in keys.withIndex())
        controls += Control(Kind.BUTTON, 670f + (i % 3) * 115f, 170f + (i / 3) * 155f, 50f, color = 0xFFD8D8D4.toInt(), bit = 1 shl (8 + i), bw = 96f, bh = 112f, face = f, faceColor = 0xFF202024.toInt(), faceSize = 52f)
    return HhSkin(
        1000f, 820f, 0xFF0B0814.toInt(), screen = RectF(), bezel = 0, bezelPad = 0f, menu = PointF(-1f, -1f), controls = controls,
        drawBody = { c, p, s ->
            case(c, p, s, 20f, 60f, 980f, 790f, 60f, 0xFF1A1A1C.toInt(), 0xFF4A4A50.toInt())
            // the brushed strip over the keypad and the keypad's well
            p.color = 0xFF0C0C0E.toInt(); c.drawRoundRect(590f, 90f, 960f, 760f, 24f, 24f, p)
            s.color = 0xFF8A8A92.toInt(); s.strokeWidth = 4f; c.drawRoundRect(590f, 90f, 960f, 760f, 24f, 24f, s)
        },
    )
}
