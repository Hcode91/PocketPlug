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
import com.hcode91.pocketplug.HhSkin.Form
import com.hcode91.pocketplug.HhSkin.Kind
import com.hcode91.pocketplug.HhSkin.Led
import com.hcode91.pocketplug.HhSkin.LedKind

/*
 * More [HhSkin]s, after photos of the real units except where noted. No makers' names, game
 * logos or characters are drawn; the badges are left blank.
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
private const val CREAM = 0xFFEDE8D8.toInt()
private const val CREAM_EDGE = 0xFFB9B19A.toInt()
private const val CONIC_BLUE = 0xFF2A93CC.toInt()

/** the speaker grooves with their (blank) badge and the raised title, as on Conic's cream cases */
private fun conicFoot(c: Canvas, p: Paint, y: Float, title: String, titleY: Float) {
    p.color = CREAM_EDGE
    for (i in 0 until 6) c.drawRoundRect(70f, y + i * 34f, 480f, y + i * 34f + 13f, 6f, 6f, p)
    p.color = 0xFF14161C.toInt(); c.drawRect(120f, y + 58f, 400f, y + 126f, p)
    c.drawText(title, 500f, titleY - 3f, ink(60f, 0xFFFFFDF4.toInt())); c.drawText(title, 500f, titleY, ink(60f, 0xFF978E74.toInt()))
}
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

/** Conic Electronic Multisport, from a photo: a cream case with blue direction buttons in a diamond, red SCORE and
 *  SHOOT, and a printed card over the lamps that is swapped for each sport (here it follows the game switch). */
private fun multisport(): HhSkin {
    fun px(col: Int) = 215f + col * 142.5f
    fun py(row: Int) = 345f + row * 92f
    val leds = ArrayList<Led>()
    leds += Led(LedKind.ROUND, 5, 7, 250f, 250f, 17f, RED)
    leds += Led(LedKind.ROUND, 8, -1, 500f, 250f, 17f, RED)
    leds += Led(LedKind.ROUND, 6, 7, 750f, 250f, 17f, RED)
    for ((k, col) in listOf(7, 6, 5, 4, 3, 0).withIndex()) for (row in 0 until 5)
        leds += Led(LedKind.ROUND, row, col, px(row), py(k), 15f, RED)
    leds += Led(LedKind.DIGIT, 5, 0, 455f, 925f, 98f, RED)
    leds += Led(LedKind.DIGIT, 6, 0, 545f, 925f, 98f, RED)
    val ring = 0xFFC9C2AC.toInt(); val print = 0xFF6E6752.toInt()
    fun round(x: Float, y: Float, bit: Int, col: Int, label: String = "") = Control(Kind.BUTTON, x, y, 56f, color = col, base = ring, bit = bit, label = label, labelColor = print, labelSize = 28f)
    return HhSkin(
        1000f, 1880f, 0xFF3A3D42.toInt(), screen = RectF(), bezel = 0, bezelPad = 0f, menu = PointF(760f, 1640f),
        controls = listOf(
            round(500f, 1210f, 1, CONIC_BLUE), round(500f, 1450f, 2, CONIC_BLUE), round(365f, 1330f, 4, CONIC_BLUE), round(635f, 1330f, 8, CONIC_BLUE),
            round(165f, 1420f, 0x20, 0xFFE0302C.toInt(), "SCORE"), round(835f, 1420f, 0x10, 0xFFE0302C.toInt(), "SHOOT"),
            Control(Kind.SWITCH, 200f, 1150f, 36f, color = 0xFF3A3A40.toInt(), option = 1, positions = listOf("1", "2"), labelColor = print, labelSize = 28f),
            Control(Kind.SWITCH, 780f, 1150f, 44f, color = 0xFF3A3A40.toInt(), option = 0, positions = listOf("BASKET", "SOCCER", "HOCKEY"), labelColor = print, labelSize = 20f),
        ),
        leds = leds,
        drawBody = { c, p, s ->
            case(c, p, s, 50f, 90f, 950f, 1850f, 50f, CREAM, CREAM_EDGE)
            s.color = ring; s.strokeWidth = 5f
            c.drawPath(Path().apply { moveTo(500f, 1125f); lineTo(735f, 1330f); lineTo(500f, 1535f); lineTo(265f, 1330f); close() }, s)
            conicFoot(c, p, 1565f, "ELECTRONIC MULTISPORT", 1822f)
        },
        drawSwitched = { c, p, s, opt ->
            val sport = opt[0].coerceIn(0, 2)
            p.color = listOf(0xFFD9452A, 0xFF2F8F45, 0xFF2F6FB5)[sport].toInt()
            c.drawRoundRect(110f, 20f, 890f, 150f, 14f, 14f, p); c.drawRoundRect(95f, 125f, 905f, 1060f, 40f, 40f, p)
            if (sport == 0) { p.color = 0x22000000; for (i in 0 until 26) c.drawRect(110f + i * 30f, 150f, 112f + i * 30f, 1050f, p) }
            c.drawText(listOf("BASKETBALL", "SOCCER", "ICE HOCKEY")[sport], 500f, 104f, ink(58f))
            // the smoked field and the round score window
            p.color = 0xFF17110F.toInt(); c.drawRect(165f, 300f, 835f, 850f, p); c.drawCircle(500f, 925f, 118f, p)
            for (x in listOf(250f, 500f, 750f)) c.drawCircle(x, 250f, 30f, p)
            s.color = Color.WHITE; s.strokeWidth = 5f
            c.drawCircle(500f, 925f, 118f, s); c.drawRect(165f, 300f, 835f, 850f, s)
            for (x in listOf(250f, 750f)) c.drawCircle(x, 250f, 30f, s)
            when (sport) {
                0 -> {   // the key, the free throw circle and the board
                    c.drawRect(400f, 300f, 600f, 575f, s); c.drawCircle(500f, 575f, 100f, s)
                    c.drawRect(420f, 200f, 580f, 285f, s); c.drawCircle(500f, 262f, 38f, s)
                }
                1 -> {   // goal, both boxes and the penalty arc
                    c.drawRect(420f, 205f, 580f, 300f, s); c.drawRect(290f, 300f, 710f, 575f, s); c.drawRect(395f, 300f, 605f, 400f, s)
                    c.drawArc(RectF(410f, 520f, 590f, 640f), 0f, 180f, false, s)
                }
                else -> { // goal, crease and face-off circles
                    c.drawRect(440f, 215f, 560f, 300f, s); c.drawArc(RectF(400f, 210f, 600f, 400f), 0f, 180f, false, s)
                    c.drawCircle(300f, 520f, 72f, s); c.drawCircle(700f, 520f, 72f, s); c.drawLine(165f, 700f, 835f, 700f, s)
                }
            }
            val t = ink(36f)
            c.drawText("HOME", 250f, 202f, t); c.drawText("VISITOR", 750f, 202f, t); c.drawText("SCORE", 265f, 1000f, t); c.drawText("TIME", 735f, 1000f, t)
        },
    )
}

/** Conic Electronic Basketball (MP0907; no photo of this version yet): a sideways court of 5 x 6 players, TIME and SCORE digits above. */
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

/** Conic Electronic Football, from a photo: the cream case with the green window, three round blue buttons on the
 *  left, and blue up / down arrows round the long red FORWARD button. */
private fun dashFootball(): HhSkin {
    val leds = ArrayList<Led>()
    for ((x, row) in listOf(212f to 7, 290f to 6, 410f to 5, 500f to 4, 590f to 3, 715f to 1, 793f to 0)) leds += Led(LedKind.DIGIT, row, 0, x, 258f, 88f, RED)
    val cell = 720f / 9
    for (i in 0 until 9) for ((k, col) in listOf(10, 9, 8).withIndex())
        leds += Led(LedKind.HBAR, 8 - i, col, 140f + cell * (i + 0.5f), 477f + k * 72f, 21f, RED)
    val ring = 0xFFC9C2AC.toInt(); val print = 0xFF7E765E.toInt()
    fun round(y: Float, bit: Int, label: String) = Control(Kind.BUTTON, 235f, y, 56f, color = CONIC_BLUE, base = ring, bit = bit, label = label, labelColor = print, labelSize = 34f)
    return HhSkin(
        1000f, 1950f, 0xFF4A4C50.toInt(), screen = RectF(), bezel = 0, bezelPad = 0f, menu = PointF(740f, 1600f),
        controls = listOf(
            round(985f, 0x20, "KICK"), round(1170f, 0x80, "STATUS"), round(1355f, 0x40, "SCORE"),
            Control(Kind.BUTTON, 655f, 875f, 95f, color = CONIC_BLUE, bit = 0x1, bw = 210f, bh = 185f, form = Form.ARROW_UP),
            Control(Kind.BUTTON, 655f, 1090f, 60f, color = 0xFFC8202C.toInt(), bit = 0x10, bw = 300f, bh = 118f, form = Form.PILL),
            Control(Kind.BUTTON, 655f, 1305f, 95f, color = CONIC_BLUE, bit = 0x2, bw = 210f, bh = 185f, form = Form.ARROW_DOWN),
            Control(Kind.SWITCH, 235f, 800f, 40f, color = 0xFF3A3A40.toInt(), option = 0, positions = listOf("1", "2"), labelColor = print, labelSize = 32f),
        ),
        leds = leds,
        drawBody = { c, p, s ->
            case(c, p, s, 30f, 40f, 970f, 1920f, 36f, CREAM, CREAM_EDGE)
            s.color = ring; s.strokeWidth = 5f; c.drawRoundRect(62f, 70f, 938f, 1770f, 24f, 24f, s)
            p.color = 0xFF137A35.toInt(); c.drawRoundRect(85f, 95f, 915f, 715f, 70f, 70f, p)
            s.color = 0xFF7A745E.toInt(); s.strokeWidth = 8f; c.drawRoundRect(85f, 95f, 915f, 715f, 70f, 70f, s)
            // scoreboard
            p.color = 0xFFDDDDE2.toInt(); c.drawRect(140f, 145f, 860f, 372f, p)
            p.color = 0xFF14090C.toInt(); c.drawRect(150f, 194f, 350f, 322f, p); c.drawRect(360f, 194f, 640f, 322f, p); c.drawRect(650f, 194f, 850f, 322f, p)
            val t = ink(27f, 0xFFB02A3A.toInt())
            c.drawText("DOWN", 250f, 180f, t); c.drawText("FIELD POSITION", 500f, 180f, t); c.drawText("YARDS TO GO", 750f, 180f, t)
            c.drawText("HOME", 250f, 357f, t); c.drawText("TIME REMAINING", 500f, 357f, t); c.drawText("VISITOR", 750f, 357f, t)
            // the field in its oval
            s.color = 0xFFE4F0E4.toInt(); s.strokeWidth = 5f; c.drawRoundRect(98f, 430f, 902f, 670f, 120f, 120f, s)
            p.color = 0xFF14090C.toInt(); c.drawRect(140f, 433f, 860f, 667f, p)
            p.color = 0xFFE4E4E4.toInt()
            for (i in 0..9) { val x = 140f + i * cell; c.drawRect(x - 2f, 433f, x + 2f, 667f, p); for (y in listOf(511f, 588f)) c.drawRect(x - 8f, y, x + 8f, y + 5f, p) }
            // the outlined triangles beside FORWARD
            s.color = print; s.strokeWidth = 6f
            for (d in listOf(-1f, 1f)) c.drawPath(Path().apply { moveTo(655f + d * 250f, 1090f); lineTo(655f + d * 172f, 1045f); lineTo(655f + d * 172f, 1135f); close() }, s)
            conicFoot(c, p, 1520f, "ELECTRONIC FOOTBALL", 1865f)
        },
    )
}

/** Conic Electronic Football II (no photo yet): nine digits that double as the top row of the field, two rows of dashes under them. */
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

/** Parker Brothers Code Name: Sector, from a photo: the grey-blue console with the display and the compass rose on
 *  the left, the maroon "combat information center" in the middle and the ON / OFF slide on the right. */
private fun submarineConsole(): HhSkin {
    // photo pixels -> design space
    fun lx(x: Float) = 20f + (x - 10f) * 1.66f
    fun ly(y: Float) = 30f + (y - 95f) * 1.72f
    val maroon = 0xFF5E1020.toInt(); val pale = 0xFFE6DCDC.toInt(); val key = 0xFF8EA4A8.toInt()
    val red = 0xFFFF2A48.toInt()
    val leds = ArrayList<Led>()
    for ((x, row) in listOf(127f to 5, 202f to 4, 272f to 3, 311f to 2, 350f to 1, 389f to 0)) leds += Led(LedKind.DIGIT, row, 0, lx(x), ly(270f), 88f, red)
    for ((row, xy) in listOf(6 to (253f to 458f), 7 to (251f to 686f), 8 to (367f to 572f), 9 to (136f to 571f)))
        leds += Led(LedKind.ROUND, row, 0, lx(xy.first), ly(xy.second), 21f, red)
    fun k(x: Float, y: Float, bit: Int, small: Boolean = false) = Control(Kind.BUTTON, lx(x), ly(y), 34f, color = key, bit = 1 shl bit, bw = if (small) 60f else 112f, bh = 62f, form = Form.SQUARE)
    fun dot(x: Float, y: Float, bit: Int) = Control(Kind.BUTTON, lx(x), ly(y), 20f, color = 0xFFB8C4C6.toInt(), base = 0xFF2A0610.toInt(), bit = 1 shl bit)
    return HhSkin(
        2000f, 1200f, 0xFF20262E.toInt(), screen = RectF(), bezel = 0, bezelPad = 0f, menu = PointF(lx(1105f), ly(220f)), landscape = true,
        controls = listOf(
            k(600f, 347f, 8), k(785f, 347f, 9), k(966f, 347f, 7),
            k(600f, 430f, 2), k(692f, 430f, 3), dot(783f, 429f, 11), k(876f, 430f, 1), k(966f, 430f, 0),
            k(600f, 594f, 6), k(692f, 594f, 5), k(785f, 594f, 4), dot(875f, 592f, 10), k(966f, 594f, 12, true),
        ),
        leds = leds,
        drawBody = { c, p, s ->
            case(c, p, s, lx(12f), ly(98f), lx(1178f), ly(756f), 50f, 0xFF9DB4BC.toInt(), 0xFF56666F.toInt())
            // sunken, textured surrounds of the display and the power slide
            p.color = 0xFF89A0A8.toInt()
            c.drawRoundRect(lx(28f), ly(112f), lx(460f), ly(392f), 18f, 18f, p); c.drawRoundRect(lx(1042f), ly(138f), lx(1170f), ly(738f), 14f, 14f, p)
            p.color = 0xFF7D949C.toInt(); for (i in 0 until 420) c.drawCircle(lx(32f + (i * 173 % 424)), ly(116f + (i * 97 % 272)), 3f, p)
            for (i in 0 until 200) c.drawCircle(lx(1046f + (i * 59 % 120)), ly(142f + (i * 137 % 592)), 3f, p)
            p.color = 0xFF150509.toInt(); c.drawRoundRect(lx(62f), ly(158f), lx(428f), ly(372f), 12f, 12f, p)
            s.color = pale; s.strokeWidth = 4f
            for (y in listOf(188f, 218f, 322f, 352f)) c.drawLine(lx(70f), ly(y), lx(420f), ly(y), s)
            c.drawLine(lx(165f), ly(188f), lx(165f), ly(322f), s); c.drawLine(lx(240f), ly(188f), lx(240f), ly(352f), s)
            c.drawLine(lx(331f), ly(188f), lx(331f), ly(218f), s); c.drawLine(lx(165f), ly(322f), lx(165f), ly(352f), s)
            val t = ink(32f)
            for ((w, x) in listOf("SHIP" to 117f, "SPEED" to 202f, "NORTH" to 285f, "EAST" to 375f)) c.drawText(w, lx(x), ly(210f), t)
            c.drawText("DEPTH", lx(202f), ly(344f), t); c.drawText("RANGE", lx(330f), ly(344f), t)
            // compass
            p.color = maroon; c.drawRoundRect(lx(42f), ly(412f), lx(459f), ly(733f), 12f, 12f, p); c.drawRoundRect(lx(543f), ly(140f), lx(1019f), ly(735f), 12f, 12f, p)
            val cx = lx(251f); val cy = ly(572f)
            fun ray(dx: Float, dy: Float, w: Float) {   // one point of the rose: a light half and a dark half
                val nx = -dy; val ny = dx; val l = kotlin.math.hypot(dx, dy)
                for (side in listOf(1f, -1f)) {
                    p.color = if (side > 0) pale else maroon
                    c.drawPath(Path().apply { moveTo(cx, cy); lineTo(cx + dx * 0.32f + nx / l * w * side, cy + dy * 0.32f + ny / l * w * side); lineTo(cx + dx, cy + dy); close() }, p)
                }
                c.drawPath(Path().apply { moveTo(cx, cy); lineTo(cx + dx * 0.32f + nx / l * w, cy + dy * 0.32f + ny / l * w); lineTo(cx + dx, cy + dy); lineTo(cx + dx * 0.32f - nx / l * w, cy + dy * 0.32f - ny / l * w); close() }, s)
            }
            s.strokeWidth = 3f
            for ((dx, dy) in listOf(1f to 1f, 1f to -1f, -1f to 1f, -1f to -1f)) ray(dx * 140f, dy * 140f, 30f)
            for ((dx, dy) in listOf(0f to -1f, 1f to 0f, 0f to 1f, -1f to 0f)) ray(dx * 92f, dy * 92f, 26f)
            // the dashed frame: arrows from each lamp towards the corners
            p.color = pale; s.color = pale; s.strokeWidth = 4f
            fun arrow(x0: Float, y0: Float, x1: Float, y1: Float) {
                c.drawLine(lx(x0), ly(y0), lx(x1), ly(y1), s); val hx = kotlin.math.sign(x1 - x0); val hy = kotlin.math.sign(y1 - y0)
                c.drawPath(Path().apply { val ex = lx(x1); val ey = ly(y1); moveTo(ex + hx * 12f, ey + hy * 12f); lineTo(ex - hx * 8f + hy * 10f, ey - hy * 8f + hx * 10f); lineTo(ex - hx * 8f - hy * 10f, ey - hy * 8f - hx * 10f); close() }, p)
            }
            for (y in listOf(458f, 687f)) { arrow(230f, y, 172f, y); arrow(276f, y, 324f, y) }
            for (x in listOf(132f, 366f)) { arrow(x, 548f, x, 502f); arrow(x, 596f, x, 644f) }
            val d = ink(40f, pale)
            for ((w, x, y, a) in listOf(listOf("NW", 143f, 470f, -45f), listOf("NE", 350f, 470f, 45f), listOf("SW", 143f, 676f, 45f), listOf("SE", 352f, 676f, -45f))) {
                c.save(); c.translate(lx(x as Float), ly(y as Float)); c.rotate(a as Float); c.drawText(w as String, 0f, 14f, d); c.restore() }
            val b0 = ink(48f, pale)
            for ((w, x, y) in listOf(Triple("N", 247f, 510f), Triple("S", 247f, 660f), Triple("E", 321f, 583f), Triple("W", 171f, 583f))) c.drawText(w, lx(x), ly(y), b0)
            // the command panel
            c.drawText("COMBAT INFORMATION CENTER", lx(781f), ly(181f), ink(48f, pale))
            val h = ink(28f, pale, Paint.Align.LEFT)
            for ((w, x, y) in listOf(Triple("1. Press NEXT SHIP", 572f, 204f), Triple("2. Press RANGE", 572f, 224f), Triple("3. AIM and FIRE", 572f, 245f), Triple("if in range", 591f, 264f),
                Triple("4. Adjust SPEED", 572f, 286f), Triple("and/or STEERING", 591f, 306f), Triple("5. Press MOVE SHIP", 834f, 204f), Triple("6. Plot course on", 834f, 224f),
                Triple("the chart", 853f, 245f), Triple("7. Press RANGE", 834f, 264f), Triple("8. AIM and FIRE", 834f, 286f), Triple("if in range", 853f, 306f))) c.drawText(w, lx(x), ly(y), h)
            s.color = pale; s.strokeWidth = 5f
            c.drawRoundRect(lx(558f), ly(325f), lx(734f), ly(380f), 14f, 14f, s); c.drawRoundRect(lx(835f), ly(327f), lx(1008f), ly(383f), 14f, 14f, s)
            c.drawPath(Path().apply { moveTo(lx(558f), ly(407f)); lineTo(lx(733f), ly(407f)); lineTo(lx(733f), ly(506f)); lineTo(lx(836f), ly(506f)); lineTo(lx(836f), ly(408f))
                lineTo(lx(1008f), ly(408f)); lineTo(lx(1008f), ly(547f)); lineTo(lx(558f), ly(547f)); close() }, s)
            c.drawRoundRect(lx(558f), ly(571f), lx(839f), ly(677f), 14f, 14f, s); c.drawRoundRect(lx(927f), ly(571f), lx(1008f), ly(677f), 14f, 14f, s)
            val m = ink(28f, pale)
            for ((w, x, y) in listOf(Triple("NEXT", 684f, 347f), Triple("SHIP", 684f, 366f), Triple("RECALL", 785f, 397f), Triple("MOVE", 881f, 350f), Triple("SHIP", 881f, 369f),
                Triple("LEFT", 600f, 474f), Triple("RIGHT", 692f, 474f), Triple("EVASIVE", 785f, 465f), Triple("SUB", 785f, 484f), Triple("SLOWER", 876f, 476f), Triple("FASTER", 966f, 476f),
                Triple("RANGE", 600f, 638f), Triple("AIM", 692f, 638f), Triple("FIRE", 785f, 638f), Triple("SUB", 883f, 629f), Triple("FINDER", 883f, 648f), Triple("TEACH", 967f, 638f), Triple("MODE", 967f, 656f)))
                c.drawText(w, lx(x), ly(y), m)
            val b = ink(36f, pale)
            c.drawText("STEERING", lx(646f), ly(500f), b); c.drawText("SPEED", lx(921f), ly(502f), b); c.drawText("NAVIGATIONAL PROGRAMMING", lx(785f), ly(533f), b); c.drawText("SONAR CONTROL", lx(697f), ly(665f), b)
            c.drawText("Remember to turn OFF when not in use.", lx(782f), ly(716f), ink(35f, 0xFFA87A84.toInt()))
            // the power slide (for show: the app's own menu switches the game off)
            p.color = 0xFF26323C.toInt(); c.drawRect(lx(1072f), ly(462f), lx(1112f), ly(560f), p)
            p.color = 0xFF4E6270.toInt(); c.drawRoundRect(lx(1070f), ly(466f), lx(1114f), ly(508f), 6f, 6f, p); p.color = 0xFFC03030.toInt(); c.drawRect(lx(1076f), ly(514f), lx(1108f), ly(554f), p)
            val e = ink(34f, 0xFFC2D2D8.toInt()); c.drawText("ON", lx(1092f), ly(440f), e); c.drawText("OFF", lx(1092f), ly(588f), e)
        },
    )
}

/** Milton Bradley Comp IV, from a photo: a blue desk console, the lamps in a dark red upright window joined to the
 *  numbers 5 to 1, and twelve square white keys on the slope below. */
private fun codeBreaker(): HhSkin {
    fun ry(i: Int) = 195f + i * 100f
    val leds = ArrayList<Led>()
    for ((i, col) in listOf(4, 10, 2, 1, 0).withIndex()) leds += Led(LedKind.HBAR, 0, col, 250f, ry(i), 44f, 0xFFFF4028.toInt())
    for ((i, col) in listOf(9, 8, 7, 6, 5).withIndex()) leds += Led(LedKind.HBAR, 0, col, 750f, ry(i), 44f, 0xFFFF4028.toInt())
    val keys = listOf("7" to 7, "8" to 8, "9" to 9, "4" to 4, "5" to 5, "6" to 6, "1" to 1, "2" to 2, "3" to 3, "R" to 10, "0" to 0, "E" to 11)
    return HhSkin(
        1000f, 1720f, 0xFF4A4840.toInt(), screen = RectF(), bezel = 0, bezelPad = 0f, menu = PointF(500f, 1640f),
        controls = keys.mapIndexed { i, (f, bit) ->
            Control(Kind.BUTTON, 260f + (i % 3) * 240f, 1010f + (i / 3) * 170f, 60f, color = 0xFFF2F2F0.toInt(), bit = 1 shl bit, bw = 190f, bh = 132f,
                face = f, faceColor = 0xFF22262E.toInt(), faceSize = 72f, form = Form.SQUARE)
        },
        leds = leds,
        drawBody = { c, p, s ->
            val hood = Path().apply { moveTo(170f, 40f); quadTo(500f, 10f, 830f, 40f); lineTo(925f, 880f); lineTo(75f, 880f); close() }
            val slope = Path().apply { moveTo(75f, 870f); lineTo(925f, 870f); lineTo(965f, 1660f); quadTo(965f, 1690f, 935f, 1690f); lineTo(65f, 1690f); quadTo(35f, 1690f, 35f, 1660f); close() }
            p.color = 0x55000000; c.save(); c.translate(10f, 14f); c.drawPath(slope, p); c.restore()
            p.color = 0xFF1B3682.toInt(); c.drawPath(hood, p); p.color = 0xFF2A4DA6.toInt(); c.drawPath(slope, p)
            s.color = 0xFF16296A.toInt(); s.strokeWidth = 5f; c.drawPath(slope, s)
            // the lamp window in its light frame
            val win = Path().apply { moveTo(170f, 100f); quadTo(500f, 78f, 830f, 100f); lineTo(885f, 810f); quadTo(500f, 850f, 115f, 810f); close() }
            p.color = 0xFF46101C.toInt(); c.drawPath(win, p); s.color = 0xFFE4E4E4.toInt(); s.strokeWidth = 12f; c.drawPath(win, s)
            s.strokeWidth = 5f
            for (i in 0 until 5) {
                c.drawRoundRect(192f, ry(i) - 32f, 308f, ry(i) + 32f, 14f, 14f, s); c.drawRoundRect(692f, ry(i) - 32f, 808f, ry(i) + 32f, 14f, 14f, s)
                c.drawLine(308f, ry(i), 455f, ry(i), s); if (i > 0) c.drawLine(545f, ry(i), 692f, ry(i), s)
            }
            p.color = 0xFFEDEDED.toInt(); c.drawRoundRect(455f, 148f, 545f, 645f, 14f, 14f, p)
            for (i in 0 until 5) c.drawText("${5 - i}", 500f, ry(i) + 25f, ink(70f, 0xFF46101C.toInt()))
            c.drawText("R", 640f, ry(0) + 25f, ink(70f, 0xFFEDEDED.toInt()))
            c.drawRoundRect(160f, 680f, 460f, 745f, 12f, 12f, s); c.drawRoundRect(540f, 680f, 840f, 745f, 12f, 12f, s)
            c.drawText("NUMBER", 310f, 727f, ink(42f, 0xFFEDEDED.toInt())); c.drawText("SEQUENCE", 690f, 727f, ink(42f, 0xFFEDEDED.toInt()))
        },
    )
}

/** Coleco's Ms. Pac-Man tabletop, from a photo: a blue cabinet narrowing to the top, the deep black hood over the
 *  tube, and a control deck edged in yellow with two white ball-top sticks (player 1's is on the right). */
private fun mazeTabletop(): HhSkin {
    val blue = 0xFF2B6CC4.toInt(); val yellow = 0xFFF2D530.toInt(); val pink = 0xFFE8488E.toInt()
    return HhSkin(
        1000f, 1520f, 0xFF2A1A14.toInt(),
        screen = RectF(322f, 214f, 678f, 1004f), bezel = 0xFF050608.toInt(), bezelPad = 10f, menu = PointF(500f, 1455f),
        controls = listOf(
            Control(Kind.STICK, 740f, 1222f, 95f, color = 0xFFF4F4F0.toInt(), base = 0xFF2459A6.toInt(), arrows = true, eightWay = false, label = "PLAYER 1", labelSize = 26f),
            Control(Kind.STICK, 260f, 1222f, 95f, color = 0xFFF4F4F0.toInt(), base = 0xFF2459A6.toInt(), arrows = true, eightWay = false, stickShift = 12, label = "PLAYER 2", labelSize = 26f),
            Control(Kind.SWITCH, 500f, 1150f, 28f, color = 0xFF3A3A40.toInt(), option = 0, positions = listOf("1", "2"), label = "SKILL", labelAbove = true, labelSize = 24f),
        ),
        drawBody = { c, p, s ->
            val cab = Path().apply { moveTo(190f, 36f); lineTo(810f, 36f); quadTo(832f, 36f, 836f, 60f); lineTo(925f, 1060f); lineTo(75f, 1060f); lineTo(164f, 60f); quadTo(168f, 36f, 190f, 36f); close() }
            p.color = Color.BLACK; p.shader = LinearGradient(0f, 36f, 0f, 1060f, 0xFF3F84DC.toInt(), blue, Shader.TileMode.CLAMP); c.drawPath(cab, p); p.shader = null
            s.color = 0xFF1C4A8C.toInt(); s.strokeWidth = 5f; c.drawPath(cab, s)
            // blank marquee, then the hood
            p.color = 0xFF0C0C12.toInt(); c.drawRoundRect(215f, 62f, 785f, 168f, 10f, 10f, p)
            s.color = yellow; s.strokeWidth = 5f; c.drawRoundRect(225f, 72f, 775f, 158f, 8f, 8f, s)
            p.color = pink; for (i in 0 until 8) c.drawCircle(272f + i * 65f, 115f, 13f, p)
            p.color = 0xFF08080C.toInt(); c.drawPath(Path().apply { moveTo(222f, 182f); lineTo(778f, 182f); lineTo(850f, 1040f); lineTo(150f, 1040f); close() }, p)
            p.color = 0xFF16161E.toInt(); c.drawPath(Path().apply { moveTo(222f, 182f); lineTo(306f, 198f); lineTo(306f, 1022f); lineTo(150f, 1040f); close() }, p)
            c.drawPath(Path().apply { moveTo(778f, 182f); lineTo(694f, 198f); lineTo(694f, 1022f); lineTo(850f, 1040f); close() }, p)
            // the deck
            p.color = blue; c.drawRoundRect(60f, 1050f, 940f, 1490f, 24f, 24f, p)
            s.color = 0xFF1C4A8C.toInt(); s.strokeWidth = 5f; c.drawRoundRect(60f, 1050f, 940f, 1490f, 24f, 24f, s)
            s.color = yellow; s.strokeWidth = 5f; c.drawRoundRect(82f, 1070f, 918f, 1412f, 18f, 18f, s); s.strokeWidth = 3f; c.drawRoundRect(94f, 1082f, 906f, 1400f, 14f, 14f, s)
            val t = ink(22f, yellow)
            c.drawText("TO START", 500f, 1268f, t); c.drawText("◀ 1 PLAYER", 500f, 1300f, t); c.drawText("▼ 2 PLAYERS", 500f, 1330f, t); c.drawText("▲ DEMO", 500f, 1360f, t)
        },
    )
}

/** Character Options Who Wants to Be a Millionaire?, from a photo: a purple pad with dark blue ends, A to D on pointed
 *  black keys down the right, the lifelines on round-ended keys down the left, and the big round emblem (left plain). */
private fun quizPad(): HhSkin {
    val gold = 0xFFF0A030.toInt(); val dark = 0xFF16161E.toInt()
    fun y(i: Int) = 205f + i * 118f
    fun answer(i: Int, f: String) = Control(Kind.BUTTON, 850f, y(i), 50f, color = dark, bit = 1 shl (4 + i), bw = 190f, bh = 96f, face = f, faceColor = gold, faceSize = 54f, form = Form.TAG)
    fun life(i: Int, f: String) = Control(Kind.BUTTON, 150f, y(i), 50f, color = dark, bit = 1 shl (8 + i), bw = 176f, bh = 88f, face = f, faceColor = gold, faceSize = 25f, form = Form.PILL)
    return HhSkin(
        1000f, 740f, 0xFF0B0814.toInt(), screen = RectF(), bezel = 0, bezelPad = 0f, menu = PointF(-1f, -1f),
        controls = listOf(life(0, "50:50"), life(1, "PHONE A\nFRIEND"), life(2, "ASK THE\nAUDIENCE"), life(3, "WALK\nAWAY"), answer(0, "A"), answer(1, "B"), answer(2, "C"), answer(3, "D")),
        drawBody = { c, p, s ->
            val navy = 0xFF262B66.toInt()
            p.color = 0xFF1C2050.toInt(); c.drawPath(Path().apply { moveTo(390f, 14f); lineTo(610f, 14f); lineTo(665f, 90f); lineTo(335f, 90f); close() }, p)
            case(c, p, s, 24f, 62f, 976f, 716f, 46f, navy, 0xFF4A52A0.toInt())
            p.color = 0xFF7044AC.toInt(); c.drawPath(Path().apply { moveTo(40f, 128f); quadTo(500f, 104f, 960f, 128f); lineTo(960f, 650f); quadTo(500f, 674f, 40f, 650f); close() }, p)
            p.color = navy; c.drawRoundRect(740f, 138f, 966f, 640f, 34f, 34f, p); c.drawRoundRect(34f, 138f, 260f, 640f, 34f, 34f, p)
            // gold rings round the lifelines
            s.color = gold; s.strokeWidth = 4f; for (i in 0 until 4) c.drawRoundRect(54f, y(i) - 51f, 246f, y(i) + 51f, 51f, 51f, s)
            // the emblem: rings only
            p.color = 0xFF14142C.toInt(); c.drawCircle(500f, 389f, 226f, p)
            s.color = 0xFF4F9ED8.toInt(); s.strokeWidth = 7f; c.drawCircle(500f, 389f, 212f, s); s.strokeWidth = 4f; c.drawCircle(500f, 389f, 158f, s)
            p.color = 0xFF1D2A5C.toInt(); c.drawCircle(500f, 389f, 154f, p)
            p.color = gold; for (i in 0 until 12) { val a = Math.toRadians(i * 30.0); c.drawCircle(500f + (185 * Math.cos(a)).toFloat(), 389f + (185 * Math.sin(a)).toFloat(), 7f, p) }
            c.drawText("?", 500f, 455f, ink(190f, 0xFF4F9ED8.toInt()))
        },
    )
}

/** The Colecovision Flashback, from a photo: the ribbed black console with its two ports, and the hand controller laid
 *  on its side: the flat round stick, a fire button on each edge of the waist and the black 12-key pad. */
private fun keypadStick(): HhSkin {
    val controls = ArrayList<Control>()
    controls += Control(Kind.STICK, 250f, 580f, 180f, color = 0xFF2A2A2E.toInt(), base = 0xFF0A0A0B.toInt(), arrows = true)
    controls += Control(Kind.BUTTON, 520f, 325f, 60f, color = 0xFF2C2C30.toInt(), bit = 1 shl 5, bw = 150f, bh = 120f, face = "FIRE\nR", faceSize = 32f)
    controls += Control(Kind.BUTTON, 520f, 835f, 60f, color = 0xFF2C2C30.toInt(), bit = 1 shl 4, bw = 150f, bh = 120f, face = "FIRE\nL", faceSize = 32f)
    controls += Control(Kind.BUTTON, 872f, 72f, 30f, color = 0xFF3A3A40.toInt(), bit = 1 shl 6, bw = 140f, bh = 58f, face = "MENU", faceSize = 28f)
    val keys = listOf("1", "2", "3", "4", "5", "6", "7", "8", "9", "*", "0", "#")
    for ((i, f) in keys.withIndex())
        controls += Control(Kind.BUTTON, 686f + (i % 3) * 112f, 355f + (i / 3) * 150f, 50f, color = 0xFF1C1C1F.toInt(), bit = 1 shl (8 + i), bw = 100f, bh = 132f, face = f, faceSize = 58f, form = Form.SQUARE)
    return HhSkin(
        1000f, 930f, 0xFF0B0814.toInt(), screen = RectF(), bezel = 0, bezelPad = 0f, menu = PointF(-1f, -1f), controls = controls,
        drawBody = { c, p, s ->
            // the console
            p.color = 0xFF151517.toInt(); c.drawRoundRect(24f, 14f, 976f, 214f, 18f, 18f, p)
            p.color = 0xFF26262A.toInt(); for (i in 0 until 38) c.drawRect(44f + i * 20f, 28f, 54f + i * 20f, 104f, p)
            p.color = 0xFFD8D8DC.toInt(); c.drawRect(44f, 114f, 956f, 119f, p)
            p.color = 0xFF9A9AA2.toInt(); c.drawRect(44f, 140f, 956f, 164f, p); c.drawRect(44f, 184f, 956f, 192f, p)
            for ((x, w) in listOf(300f to "PLAYER 1", 700f to "PLAYER 2")) {
                p.color = 0xFF0A0A0B.toInt(); c.drawPath(Path().apply { moveTo(x - 58f, 132f); lineTo(x + 58f, 132f); lineTo(x + 46f, 176f); lineTo(x - 46f, 176f); close() }, p)
                p.color = 0xFF9A9AA2.toInt(); for (k in 0 until 5) c.drawCircle(x - 32f + k * 16f, 146f, 3f, p); for (k in 0 until 4) c.drawCircle(x - 24f + k * 16f, 162f, 3f, p)
                c.drawText(w, x, 209f, ink(17f, 0xFFB8B8C0.toInt()))
            }
            // the controller
            case(c, p, s, 24f, 262f, 976f, 898f, 40f, 0xFF19191B.toInt(), 0xFF3C3C42.toInt())
            p.color = 0xFF101012.toInt(); c.drawRect(436f, 266f, 604f, 894f, p)
            s.color = 0xFF3C3C42.toInt(); s.strokeWidth = 4f; c.drawLine(436f, 266f, 436f, 894f, s); c.drawLine(604f, 266f, 604f, 894f, s)
            p.color = 0xFF3C3C42.toInt(); c.drawRoundRect(626f, 280f, 970f, 880f, 14f, 14f, p)
        },
    )
}
