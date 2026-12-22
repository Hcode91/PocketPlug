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
 * More [HhSkin]s, after photos of the real units. No makers' names, game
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
    "bbear" -> talkingBear()
    "bultrman" -> monsterBattle()
    "cfrogger" -> pondHopper()
    "cgalaxn" -> swarmAttack()
    "comil" -> quizPad()
    "colecofl" -> keypadStick()
    else -> null
}

private const val RED = 0xFFFF2A2A.toInt()
private const val CREAM = 0xFFEDE8D8.toInt()
private const val CREAM_EDGE = 0xFFB9B19A.toInt()
private const val CONIC_BLUE = 0xFF2A93CC.toInt()

/** the speaker grooves with their (blank) badge and the raised title, as on Conic's cases */
private fun conicFoot(c: Canvas, p: Paint, y: Float, title: String, titleY: Float, groove: Int = CREAM_EDGE, badge: Int = 0xFF14161C.toInt(),
                      lit: Int = 0xFFFFFDF4.toInt(), letters: Int = 0xFF978E74.toInt()) {
    p.color = groove
    for (i in 0 until 6) c.drawRoundRect(70f, y + i * 34f, 480f, y + i * 34f + 13f, 6f, 6f, p)
    p.color = badge; c.drawRect(120f, y + 58f, 400f, y + 126f, p)
    c.drawText(title, 500f, titleY - 3f, ink(60f, lit)); c.drawText(title, 500f, titleY, ink(60f, letters))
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

/** Conic Electronic Basketball, from a photo of the US release: an orange case with a six-sided screen head, the half
 *  court lying on its side, and a white ball on the grip that holds four red triangles round the SHOOT button. */
private fun courtBasketball(): HhSkin {
    val orange = 0xFFF28A1E.toInt(); val red = 0xFFB4202A.toInt(); val white = 0xFFF2EEE6.toInt()
    val leds = ArrayList<Led>()
    for ((k, row) in listOf(6, 5, 4, 3, 2).withIndex()) for (col in 0 until 6)
        leds += Led(LedKind.ROUND, row, col, 300f + col * 87f, 302f + k * 70f, 14f, RED)
    leds += Led(LedKind.DIGIT, 8, 0, 485f, 167f, 68f, RED); leds += Led(LedKind.DIGIT, 7, 0, 545f, 167f, 68f, RED)
    fun tri(x: Float, y: Float, bit: Int, form: Form) = Control(Kind.BUTTON, x, y, 70f, color = red, bit = bit, bw = 142f, bh = 134f, form = form)
    val cy = 1035f
    return HhSkin(
        1000f, 1560f, 0xFF2C2A2A.toInt(), screen = RectF(), bezel = 0, bezelPad = 0f, menu = PointF(500f, 1480f),
        controls = listOf(
            tri(500f, cy - 185f, 1, Form.TRI_UP), tri(500f, cy + 185f, 2, Form.TRI_DOWN), tri(300f, cy, 4, Form.TRI_LEFT), tri(700f, cy, 8, Form.TRI_RIGHT),
            Control(Kind.BUTTON, 500f, cy, 66f, color = red, base = 0xFF8C5A20.toInt(), bit = 0x10),
            Control(Kind.SWITCH, 872f, 890f, 28f, color = 0xFF3A3A3E.toInt(), option = 0, positions = listOf("1", "2"), vertical = true, labelSize = 30f),
        ),
        leds = leds,
        drawBody = { c, p, s ->
            // the grip
            case(c, p, s, 145f, 640f, 855f, 1530f, 50f, orange, 0xFFC06A10.toInt())
            p.color = 0xFFCB7212.toInt()
            for (i in 0 until 17) { c.drawRect(160f, 850f + i * 22f, 236f, 858f + i * 22f, p); c.drawRect(764f, 850f + i * 22f, 840f, 858f + i * 22f, p) }
            // the six-sided head and its window
            fun hex(i: Float) = Path().apply { moveTo(95f + i, 25f + i); lineTo(905f - i, 25f + i); lineTo(975f - i, 370f); lineTo(905f - i * 1.05f, 710f - i); lineTo(95f + i * 1.05f, 710f - i); lineTo(25f + i, 370f); close() }
            s.strokeJoin = Paint.Join.ROUND
            p.color = orange; c.drawPath(hex(12f), p); s.color = orange; s.strokeWidth = 46f; c.drawPath(hex(12f), s)
            s.color = 0xFFFFA94A.toInt(); s.strokeWidth = 7f; c.drawPath(hex(42f), s)
            s.strokeJoin = Paint.Join.MITER
            p.color = 0xFF4E3024.toInt(); c.drawPath(hex(72f), p)
            c.save(); c.clipPath(hex(72f)); p.color = 0xFF20120E.toInt(); for (i in 0 until 15) c.drawRect(0f, 240f + i * 28f, 1000f, 243f + i * 28f, p)
            p.color = 0xFFD8CEC4.toInt(); for (i in 0 until 6) { c.drawRect(110f, 122f + i * 17f, 232f, 125f + i * 17f, p); c.drawRect(788f, 122f + i * 17f, 890f, 125f + i * 17f, p) }
            c.restore()
            // clock / score
            p.color = 0xFF4E3024.toInt(); c.drawRect(246f, 112f, 774f, 222f, p)
            s.color = white; s.strokeWidth = 5f; c.drawRect(246f, 112f, 774f, 222f, s)
            p.color = 0xFF14080A.toInt(); c.drawRect(442f, 116f, 588f, 218f, p)
            c.drawText("TIME", 345f, 181f, ink(42f, white)); c.drawText("SCORE", 680f, 181f, ink(42f, white))
            // the court: key, free throw circle, centre circle
            p.color = 0xFF14080A.toInt(); c.drawRect(250f, 252f, 785f, 632f, p); c.drawRect(136f, 368f, 236f, 516f, p)
            s.strokeWidth = 5f; c.drawRect(250f, 252f, 785f, 632f, s); c.drawRect(136f, 368f, 236f, 516f, s)
            c.drawLine(250f, 368f, 500f, 368f, s); c.drawLine(250f, 516f, 500f, 516f, s); c.drawLine(500f, 368f, 500f, 516f, s)
            c.drawCircle(500f, 442f, 74f, s); c.drawArc(RectF(711f, 368f, 859f, 516f), 90f, 180f, false, s)
            // the hoop
            c.drawCircle(188f, 442f, 25f, s); s.strokeWidth = 3f
            for (i in -2..2) { c.drawLine(206f, 442f + i * 11f, 246f, 442f + i * 7f + 7f, s); c.drawLine(206f, 442f + i * 11f, 246f, 442f + i * 7f - 7f, s) }
            // the ball round the buttons
            p.color = white; c.drawCircle(500f, cy, 290f, p)
            c.save(); c.clipPath(Path().apply { addCircle(500f, cy, 292f, Path.Direction.CW) }); s.color = orange; s.strokeWidth = 15f
            c.drawLine(500f, 700f, 500f, 1400f, s)
            c.drawOval(RectF(352f, cy - 330f, 648f, cy + 330f), s); c.restore()
            c.drawText("ELECTRONIC BASKETBALL", 500f, 1407f, ink(49f, white))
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

/** Conic Electronic Football II, from a photo of the US release: a green case with red arrows round the yellow PASS / KICK
 *  button, and nine digits that double as the top row of the field, with two rows of dashes under them. */
private fun gridFootball(): HhSkin {
    val cell = 756f / 9; val x0 = 122f; val top = 215f; val h = 330f
    val leds = ArrayList<Led>()
    for (i in 0 until 9) {
        val x = x0 + cell * (i + 0.5f)
        leds += Led(LedKind.DIGIT, 8 - i, 0, x, top + 97f, 118f, RED)
        leds += Led(LedKind.HBAR, 8 - i, 8, x, top + 206f, 21f, RED); leds += Led(LedKind.HBAR, 8 - i, 9, x, top + 270f, 21f, RED)
    }
    val green = 0xFF17935A.toInt(); val dark = 0xFF0E6A40.toInt(); val pale = 0xFF9AE0BC.toInt()
    val red = 0xFFDC2430.toInt(); val yellow = 0xFFEFE62A.toInt()
    fun arrow(x: Float, y: Float, bit: Int, form: Form) = Control(Kind.BUTTON, x, y, 80f, color = red, bit = bit, bw = 172f, bh = 164f, form = form)
    fun round(x: Float, y: Float, bit: Int, label: String = "") = Control(Kind.BUTTON, x, y, 54f, color = yellow, base = dark, bit = bit, label = label, labelColor = pale, labelSize = 32f)
    return HhSkin(
        1000f, 1800f, 0xFF3C3A3C.toInt(), screen = RectF(), bezel = 0, bezelPad = 0f, menu = PointF(740f, 1500f),
        controls = listOf(
            arrow(500f, 815f, 1, Form.ARROW_UP), arrow(500f, 1195f, 2, Form.ARROW_DOWN), arrow(300f, 1005f, 4, Form.ARROW_LEFT), arrow(700f, 1005f, 8, Form.ARROW_RIGHT),
            round(500f, 1005f, 0x10), round(215f, 1240f, 0x80, "STATUS"), round(785f, 1240f, 0x40, "SCORE"),
            Control(Kind.SWITCH, 215f, 745f, 40f, color = 0xFF1A1A1C.toInt(), option = 1, positions = listOf("1", "2"), labelColor = pale, labelSize = 32f),
            Control(Kind.SWITCH, 785f, 745f, 46f, color = 0xFF1A1A1C.toInt(), option = 0, positions = listOf("PASS", "RUN"), initial = 1, sets = listOf(listOf(0 to 1), listOf(0 to 0)), labelColor = pale, labelSize = 32f),
        ),
        leds = leds,
        drawBody = { c, p, s ->
            case(c, p, s, 25f, 30f, 975f, 1775f, 60f, green, dark)
            // the window with the printed field
            p.color = 0xFF12823A.toInt(); c.drawRoundRect(50f, 80f, 950f, 670f, 50f, 50f, p); s.color = dark; s.strokeWidth = 7f; c.drawRoundRect(50f, 80f, 950f, 670f, 50f, 50f, s)
            p.color = Color.WHITE
            val t = ink(35f)
            for ((y, ws) in listOf(150f to listOf("DOWN" to 200f, "FIELD POSITION" to 482f, "YARDS TO GO" to 775f), 610f to listOf("HOME" to 200f, "TIME REMAINING" to 482f, "VISITOR" to 775f))) {
                var x = 62f
                for ((w, cx) in ws) { val half = t.measureText(w) / 2 + 14f; if (cx - half > x) c.drawRect(x, y - 14f, cx - half, y - 10f, p); c.drawText(w, cx, y, t); x = cx + half }
                if (x < 938f) c.drawRect(x, y - 14f, 938f, y - 10f, p)
            }
            c.drawRect(58f, top - 9f, 942f, top - 2f, p); c.drawRect(58f, top + h + 2f, 942f, top + h + 9f, p)
            p.color = 0xFF16070A.toInt(); c.drawRect(x0, top, x0 + cell * 9, top + h, p)
            p.color = 0xFFE8E8EC.toInt()
            for (i in 0..9) { val x = x0 + i * cell; val w = if (i == 0 || i == 9) 5f else 2.5f; c.drawRect(x - w, top, x + w, top + h, p)
                for (f in listOf(0.25f, 0.5f, 0.75f)) c.drawRect(x - 9f, top + h * f, x + 9f, top + h * f + 5f, p) }
            // goal posts
            s.color = Color.WHITE; s.strokeWidth = 5f
            for (d in listOf(-1f, 1f)) { val gx = 500f + d * 410f
                c.drawLine(gx, 330f, gx, 430f, s); c.drawLine(gx + d * 22f, 305f, gx - d * 20f, 345f, s); c.drawLine(gx + d * 22f, 405f, gx - d * 20f, 445f, s) }
            // the sunken panel edge, grooves and title
            s.color = dark; s.strokeWidth = 5f; c.drawRoundRect(52f, 690f, 948f, 1645f, 26f, 26f, s)
            c.drawText("PASS", 500f, 934f, ink(30f, pale)); c.drawText("KICK", 500f, 1101f, ink(30f, pale))
            conicFoot(c, p, 1400f, "ELECTRONIC FOOTBALL II", 1725f, groove = dark, badge = 0xFF0F7A35.toInt(), lit = 0xFF0B5432.toInt(), letters = 0xFF5CCB92.toInt())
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

/** The body Coleco's upright tabletops share: a cabinet narrowing to the top with a marquee, the deep hood and the deck. */
private fun cabinet(c: Canvas, p: Paint, s: Paint, body: Int, edge: Int, inside: Int) {
    val cab = Path().apply { moveTo(190f, 36f); lineTo(810f, 36f); quadTo(832f, 36f, 836f, 60f); lineTo(920f, 1060f); lineTo(80f, 1060f); lineTo(164f, 60f); quadTo(168f, 36f, 190f, 36f); close() }
    p.color = body; c.drawPath(cab, p); s.color = edge; s.strokeWidth = 5f; c.drawPath(cab, s)
    p.color = inside; c.drawPath(Path().apply { moveTo(212f, 182f); lineTo(788f, 182f); lineTo(858f, 1040f); lineTo(142f, 1040f); close() }, p)
    // the deck, its front corners cut off
    val deck = Path().apply { moveTo(80f, 1050f); lineTo(920f, 1050f); lineTo(975f, 1110f); lineTo(975f, 1390f); lineTo(860f, 1500f); lineTo(140f, 1500f); lineTo(25f, 1390f); lineTo(25f, 1110f); close() }
    p.color = body; c.drawPath(deck, p); s.color = edge; c.drawPath(deck, s)
}
private fun deckPlate(i: Float) = Path().apply { moveTo(95f + i, 1075f + i); lineTo(905f - i, 1075f + i); lineTo(950f - i, 1122f + i * 0.6f); lineTo(950f - i, 1375f - i * 0.6f); lineTo(848f - i, 1470f - i); lineTo(152f + i, 1470f - i); lineTo(50f + i, 1375f - i * 0.6f); lineTo(50f + i, 1122f + i * 0.6f); close() }

/** Coleco's Frogger tabletop, from a photo: a lime green cabinet, silver plates with a tyre track down the right, the
 *  white RESET button on the left, the SKILL slide in the middle and a white stick on the right. */
private fun pondHopper(): HhSkin {
    val lime = 0xFF6CD02A.toInt(); val ink = 0xFF24262C.toInt()
    fun track(c: Canvas, p: Paint, x: Float, y0: Float, y1: Float) {
        p.color = 0xFF2A2A2C.toInt(); var y = y0
        while (y < y1 - 14f) { for (k in 0 until 4) { val dy = if (k % 2 == 0) 0f else 9f
            c.drawPath(Path().apply { moveTo(x + k * 27f, y + dy); lineTo(x + k * 27f + 22f, y + 9f - dy); lineTo(x + k * 27f + 22f, y + 16f - dy); lineTo(x + k * 27f, y + 7f + dy); close() }, p) }; y += 20f }
    }
    return HhSkin(
        1000f, 1540f, 0xFF12305E.toInt(),
        screen = RectF(300f, 232f, 688f, 1000f), bezel = 0xFF050608.toInt(), bezelPad = 8f, menu = PointF(500f, 1425f),
        controls = listOf(
            Control(Kind.STICK, 735f, 1255f, 105f, color = 0xFFF4F0EA.toInt(), base = 0xFF3C9A2C.toInt(), arrows = true, eightWay = false),
            Control(Kind.BUTTON, 235f, 1230f, 66f, color = 0xFFF4F0EA.toInt(), base = 0xFF1C1C20.toInt(), bit = 1 shl 4, label = "RESET", labelColor = ink, labelSize = 36f),
            Control(Kind.SWITCH, 485f, 1200f, 38f, color = 0xFF3A3A3E.toInt(), option = 0, positions = listOf("1", "2"), label = "SKILL", labelAbove = true, labelColor = ink, labelSize = 30f),
        ),
        drawBody = { c, p, s ->
            cabinet(c, p, s, lime, 0xFF3E8C12.toInt(), 0xFF4FA81C.toInt())
            // the marquee: water, bank and road, with no title
            p.color = 0xFFD8D8D4.toInt(); c.drawRoundRect(200f, 58f, 800f, 166f, 8f, 8f, p)
            p.color = 0xFF2F8FDC.toInt(); c.drawRect(212f, 68f, 640f, 128f, p); p.color = 0xFFF2DC2A.toInt(); c.drawRect(212f, 128f, 640f, 138f, p)
            c.save(); c.clipRect(652f, 62f, 792f, 162f); track(c, p, 668f, 60f, 176f); c.restore()
            // the silver plate round the tube
            p.color = 0xFFA8AAAC.toInt(); c.drawPath(Path().apply { moveTo(236f, 214f); lineTo(764f, 214f); lineTo(826f, 1024f); lineTo(174f, 1024f); close() }, p)
            c.save(); c.clipPath(Path().apply { moveTo(236f, 214f); lineTo(764f, 214f); lineTo(826f, 1024f); lineTo(174f, 1024f); close() }); track(c, p, 704f, 214f, 1040f); c.restore()
            p.color = 0xFF3E8C2C.toInt()
            for ((x, y) in listOf(235f to 420f, 255f to 520f, 225f to 640f, 250f to 760f, 220f to 880f)) c.drawOval(RectF(x - 28f, y - 20f, x + 24f, y + 20f), p)   // lily pads
            // the deck plate in its yellow and blue borders
            p.color = 0xFF2F7FC4.toInt(); c.drawPath(deckPlate(0f), p); p.color = 0xFFF2DC2A.toInt(); c.drawPath(deckPlate(12f), p)
            p.color = 0xFFB4B6B8.toInt(); c.drawPath(deckPlate(22f), p)
            c.save(); c.clipPath(deckPlate(22f)); track(c, p, 683f, 1090f, 1460f); c.restore()
        },
    )
}

/** Coleco's Galaxian tabletop, from a photo: a slate blue cabinet, planets on the black plate round the tube, and a deck in
 *  lime with green stripes in the middle: a white-knobbed stick over a white FIRE button for each player. */
private fun swarmAttack(): HhSkin {
    val slate = 0xFF4A6B88.toInt(); val red = 0xFFD8342C.toInt(); val ink = 0xFF2A3A30.toInt()
    fun stick(x: Float, shift: Int) = Control(Kind.STICK, x, 1218f, 74f, color = 0xFFF0E8D8.toInt(), base = 0xFF8C9A40.toInt(), arrows = true, eightWay = false, stickShift = shift)
    fun fire(x: Float, bit: Int) = Control(Kind.BUTTON, x, 1404f, 46f, color = 0xFFF6F4EC.toInt(), base = 0xFF9AA050.toInt(), bit = 1 shl bit)
    return HhSkin(
        1000f, 1540f, 0xFF1C1E24.toInt(),
        screen = RectF(309f, 214f, 691f, 998f), bezel = 0xFF050608.toInt(), bezelPad = 6f, menu = PointF(500f, 1425f),
        controls = listOf(
            stick(225f, 0), fire(225f, 4), stick(775f, 12), fire(775f, 16),
            Control(Kind.SWITCH, 500f, 1172f, 34f, color = 0xFF3A3A3E.toInt(), option = 0, positions = listOf("1", "2"), label = "PLAYERS", labelAbove = true, labelColor = ink, labelSize = 26f),
        ),
        drawBody = { c, p, s ->
            cabinet(c, p, s, slate, 0xFF2C4256.toInt(), 0xFF16181E.toInt())
            // the cream marquee with a rainbow streak, no title
            p.color = 0xFFF0EADA.toInt(); c.drawRoundRect(200f, 58f, 800f, 166f, 8f, 8f, p)
            for ((i, k) in listOf(0xFFD8342C, 0xFFF29A24, 0xFFF2DC2A, 0xFF3CA84A, 0xFF2F7FC4).withIndex()) { p.color = k.toInt()
                c.drawPath(Path().apply { moveTo(230f, 128f - i * 10f); quadTo(500f, 160f - i * 12f, 770f, 88f - i * 4f); lineTo(770f, 92f - i * 4f); quadTo(500f, 172f - i * 12f, 230f, 138f - i * 10f); close() }, p) }
            // planets and stars on the black plate
            val plate = Path().apply { moveTo(222f, 196f); lineTo(778f, 196f); lineTo(846f, 1028f); lineTo(154f, 1028f); close() }
            c.save(); c.clipPath(plate); p.color = 0xFF07070A.toInt(); c.drawPath(plate, p)
            s.color = 0xFFE4E6EA.toInt()
            for ((x, y, q) in listOf(Triple(250f, 330f, 26f), Triple(220f, 480f, 46f), Triple(258f, 640f, 24f), Triple(210f, 800f, 58f), Triple(250f, 960f, 32f),
                Triple(748f, 300f, 34f), Triple(766f, 470f, 26f), Triple(790f, 640f, 58f), Triple(744f, 800f, 24f), Triple(790f, 940f, 48f))) {
                s.strokeWidth = 5f; c.drawCircle(x, y, q, s); s.strokeWidth = 3f; c.drawArc(RectF(x - q * 0.7f, y - q * 0.7f, x + q * 0.7f, y + q * 0.7f), 100f, 150f, false, s) }
            p.color = Color.WHITE; for (i in 0 until 46) { val left = i % 2 == 0; c.drawCircle((if (left) 165f else 700f) + (i * 61 % 135), 210f + (i * 173 % 800), if (i % 3 == 0) 3.5f else 2f, p) }
            c.restore()
            // the deck
            c.save(); c.clipPath(deckPlate(0f))
            p.color = 0xFFD6DC48.toInt(); c.drawPath(deckPlate(0f), p)
            p.color = 0xFF2E9A5A.toInt(); c.drawRect(372f, 1060f, 628f, 1480f, p)
            p.color = 0xFFD6DC48.toInt(); for (i in 0 until 7) c.drawRect(372f, 1262f + i * 22f, 628f, 1271f + i * 22f, p)
            p.color = 0xFFD6DC48.toInt(); c.drawRect(405f, 1075f, 595f, 1240f, p)
            c.restore()
            s.color = 0xFF2C4256.toInt(); s.strokeWidth = 4f; c.drawPath(deckPlate(0f), s)
            val t = ink(27f, ink); val f = ink(32f, red)
            c.drawText("PLAYER 1", 225f, 1108f, t); c.drawText("PLAYER 2", 775f, 1108f, t); c.drawText("FIRE", 225f, 1350f, f); c.drawText("FIRE", 775f, 1350f, f)
        },
    )
}

/** Bandai's flip-top Push Up console, from a photo of one with its lid open: a cream case with ribbed shoulders, the lid
 *  standing up behind the dark well of the tube, a red START / ATTACK key and slides on the left, and a red left / right
 *  stick on the right. The POWER and SOUND slides and the OPEN key are only drawn. */
private fun monsterBattle(): HhSkin {
    val cream = 0xFFEFE8D6.toInt(); val shade = 0xFFCDC4AE.toInt(); val red = 0xFFCE2B2B.toInt(); val dark = 0xFF8E1A1C.toInt(); val blue = 0xFF3566A8.toInt()
    return HhSkin(
        1300f, 850f, 0xFF20242C.toInt(),
        screen = RectF(218f, 146f, 1082f, 449f), bezel = 0xFF050506.toInt(), bezelPad = 10f, menu = PointF(760f, 690f), landscape = true,
        controls = listOf(
            Control(Kind.BUTTON, 300f, 670f, 70f, color = red, base = dark, bit = 1 shl 4, bw = 150f, bh = 84f),
            Control(Kind.STICK, 1085f, 660f, 78f, color = red, base = 0xFFD9D0BB.toInt(), eightWay = false),
        ),
        drawBody = { c, p, s ->
            // the lid, standing open behind
            p.color = shade; c.drawPath(Path().apply { moveTo(150f, 34f); lineTo(1150f, 34f); lineTo(1122f, 92f); lineTo(178f, 92f); close() }, p)
            p.color = cream; c.drawRoundRect(132f, 22f, 1168f, 50f, 10f, 10f, p)
            // the case: raised shoulders beside the well, wider at the front
            val body = Path().apply { moveTo(66f, 118f); lineTo(1234f, 118f); lineTo(1252f, 470f); lineTo(1284f, 770f); quadTo(650f, 806f, 16f, 770f); lineTo(48f, 470f); close() }
            c.save(); c.translate(0f, 22f); p.color = 0xFF1C2840.toInt(); c.drawPath(body, p); c.restore()
            p.shader = LinearGradient(0f, 118f, 0f, 800f, intArrayOf(0xFFF8F2E2.toInt(), 0xFFE4DBC6.toInt()), null, Shader.TileMode.CLAMP)
            c.drawPath(body, p); p.shader = null
            s.color = shade; s.strokeWidth = 4f; c.drawPath(body, s)
            for (i in 0 until 9) { val y = 150f + i * 20f; c.drawLine(74f, y, 168f, y, s); c.drawLine(1132f, y, 1226f, y, s) }
            // the well
            p.color = 0xFF2A2C36.toInt(); c.drawPath(Path().apply { moveTo(184f, 84f); lineTo(1116f, 84f); lineTo(1116f, 500f); lineTo(184f, 500f); close() }, p)
            p.color = 0xFF14151B.toInt(); c.drawPath(Path().apply { moveTo(204f, 100f); lineTo(1096f, 100f); lineTo(1096f, 470f); lineTo(204f, 470f); close() }, p)
            s.color = shade; c.drawLine(184f, 502f, 1116f, 502f, s)
            // OPEN, the slides and the frames printed round them
            val t = ink(24f, blue)
            fun key(l: Float, y: Float, r: Float, b: Float) { p.color = dark; c.drawRoundRect(l, y, r, b, 6f, 6f, p); p.color = red; c.drawRoundRect(l + 5f, y + 4f, r - 5f, b - 8f, 5f, 5f, p) }
            s.color = blue; s.strokeWidth = 3f
            c.drawRect(72f, 520f, 156f, 574f, s); key(80f, 528f, 148f, 566f); c.drawText("OPEN", 114f, 602f, t)
            c.drawRoundRect(200f, 598f, 400f, 742f, 6f, 6f, s)
            for ((x, name) in listOf(500f to "POWER", 640f to "SOUND")) {
                c.drawRoundRect(x - 62f, 598f, x + 62f, 742f, 6f, 6f, s); key(x - 6f, 622f, x + 44f, 720f)
                p.color = dark; c.drawRect(x, 668f, x + 38f, 673f, p)
                c.drawText("ON", x - 34f, 648f, ink(20f, blue)); c.drawText("OFF", x - 34f, 712f, ink(20f, blue))
                p.color = 0xFFEAE2CE.toInt(); c.drawRect(x - 48f, 590f, x + 48f, 606f, p); c.drawText(name, x, 607f, t)
            }
            p.color = 0xFFEAE2CE.toInt(); c.drawRect(252f, 590f, 348f, 606f, p); c.drawText("START", 300f, 607f, t)
            p.color = 0xFFE5DCC7.toInt(); c.drawRect(246f, 732f, 354f, 750f, p); c.drawText("ATTACK", 300f, 751f, t)
            // the stick's frame, with arrows left and right only
            c.drawRect(975f, 560f, 1195f, 750f, s); p.color = 0xFFEBE3D0.toInt(); c.drawRect(1034f, 550f, 1136f, 570f, p); c.drawText("ACTION", 1085f, 569f, t)
            p.color = blue
            c.drawPath(Path().apply { moveTo(948f, 655f); lineTo(976f, 635f); lineTo(976f, 675f); close() }, p)
            c.drawPath(Path().apply { moveTo(1222f, 655f); lineTo(1194f, 635f); lineTo(1194f, 675f); close() }, p)
        },
    )
}

/** The talking bear puppet, from a photo: shaggy dark brown fur, tan muzzle, ears and paws, amber eyes, an open mouth and a
 *  yellow spotted neckerchief (no name on it). His three sensors are the mouth (open and close it to make him talk), the
 *  neck (scratch it when he asks) and the body (hug). No screen. */
private fun talkingBear(): HhSkin {
    val fur = 0xFF43332A.toInt(); val dark = 0xFF2C211B.toInt(); val tan = 0xFFE3BC90.toInt(); val yellow = 0xFFF2C024.toInt()
    /** a patch of fur: the shape, then short hairs in three browns over it, all lying outwards and down */
    fun furry(c: Canvas, p: Paint, s: Paint, r: RectF, seed: Int) {
        p.color = fur; c.drawOval(r, p)
        val rnd = java.util.Random(seed.toLong()); val n = (r.width() * r.height() / 170f).toInt()
        val browns = intArrayOf(0xFF2C211B.toInt(), 0xFF5C483A.toInt(), 0xFF786252.toInt(), 0xFF3A2B22.toInt())
        s.strokeWidth = 3.2f; s.strokeCap = Paint.Cap.ROUND
        for (i in 0 until n) {
            val a = rnd.nextFloat() * 6.2832f; val q = kotlin.math.sqrt(rnd.nextFloat())
            val x = r.centerX() + kotlin.math.cos(a) * q * r.width() / 2; val y = r.centerY() + kotlin.math.sin(a) * q * r.height() / 2
            val l = 13f + rnd.nextFloat() * 12f; s.color = browns[rnd.nextInt(4)]
            c.drawLine(x, y, x + kotlin.math.cos(a) * l * 0.8f, y + kotlin.math.sin(a) * l * 0.5f + l * 0.6f, s)
        }
        s.strokeCap = Paint.Cap.BUTT
    }
    return HhSkin(
        1000f, 1400f, 0xFF1C2A3A.toInt(),
        screen = RectF(), bezel = 0, bezelPad = 0f, menu = PointF(500f, 1365f),
        parts = listOf(HhSkin.ScreenPart(0f, 1f, RectF())),
        controls = listOf(
            Control(Kind.BUTTON, 500f, 548f, 60f, color = 0xFFD8707A.toInt(), base = 0xFF7A2A34.toInt(), bit = 1 shl 4, bw = 176f, bh = 78f, face = "MOUTH", faceColor = Color.WHITE, faceSize = 32f, shine = false, form = Form.PILL),
            Control(Kind.BUTTON, 500f, 716f, 50f, color = yellow, base = 0xFFA87C0C.toInt(), bit = 1 shl 6, bw = 250f, bh = 74f, face = "NECK", faceColor = 0xFF8A2A14.toInt(), faceSize = 32f, shine = false),
            Control(Kind.BUTTON, 500f, 1010f, 80f, color = 0xFF5C483A.toInt(), base = dark, bit = 1 shl 5, bw = 270f, bh = 190f, face = "HUG", faceColor = 0xFFF2DCC0.toInt(), faceSize = 44f, shine = false),
        ),
        drawBody = { c, p, s ->
            // body and feet, then the arms with their pale paws held up in front
            furry(c, p, s, RectF(205f, 650f, 795f, 1290f), 1)
            for ((x, k) in listOf(300f to 2, 700f to 3)) { furry(c, p, s, RectF(x - 135f, 1130f, x + 135f, 1330f), k); p.color = tan; c.drawOval(RectF(x - 78f, 1172f, x + 78f, 1306f), p) }
            for ((x, d, k) in listOf(Triple(205f, 1f, 4), Triple(795f, -1f, 5))) {
                c.save(); c.rotate(d * 24f, x, 860f); furry(c, p, s, RectF(x - 88f, 700f, x + 88f, 1030f), k); c.restore()
                val px = x + d * 18f; p.color = 0xFFC79E72.toInt(); c.drawOval(RectF(px - 74f, 832f, px + 74f, 972f), p); p.color = 0xFFF0D2AE.toInt(); c.drawOval(RectF(px - 70f, 826f, px + 70f, 960f), p)
                s.color = 0xFFC79E72.toInt(); s.strokeWidth = 5f; for (i in -1..1) c.drawLine(px + i * 30f, 836f, px + i * 26f, 872f, s)
            }
            // ears and head
            for ((x, k) in listOf(262f to 6, 738f to 7)) { furry(c, p, s, RectF(x - 100f, 68f, x + 100f, 262f), k); p.color = tan; c.drawOval(RectF(x - 52f, 116f, x + 52f, 220f), p) }
            furry(c, p, s, RectF(190f, 90f, 810f, 680f), 8)
            // eyes: tan lids, amber iris
            for (x in floatArrayOf(392f, 608f)) {
                p.color = tan; c.drawOval(RectF(x - 58f, 252f, x + 58f, 366f), p); p.color = 0xFFF6F0E4.toInt(); c.drawOval(RectF(x - 44f, 268f, x + 44f, 356f), p)
                p.color = 0xFFA8641E.toInt(); c.drawCircle(x, 314f, 34f, p); p.color = 0xFF14100C.toInt(); c.drawCircle(x, 314f, 20f, p); p.color = Color.WHITE; c.drawCircle(x - 10f, 302f, 8f, p)
            }
            // muzzle, nose, and the open mouth (the button is the tongue)
            p.color = 0xFFC79E72.toInt(); c.drawOval(RectF(318f, 384f, 682f, 640f), p); p.color = tan; c.drawOval(RectF(322f, 378f, 678f, 622f), p)
            p.color = 0xFF16110E.toInt(); c.drawOval(RectF(438f, 376f, 562f, 456f), p); p.color = 0xFF6A6460.toInt(); c.drawOval(RectF(466f, 386f, 506f, 404f), p)
            s.color = 0xFF16110E.toInt(); s.strokeWidth = 6f; c.drawLine(500f, 452f, 500f, 486f, s)
            p.color = 0xFF4A1820.toInt(); c.drawPath(Path().apply { moveTo(384f, 484f); quadTo(500f, 512f, 616f, 484f); quadTo(610f, 616f, 500f, 618f); quadTo(390f, 616f, 384f, 484f); close() }, p)
            // the neckerchief
            p.color = 0xFFC8960E.toInt(); c.drawPath(Path().apply { moveTo(258f, 672f); quadTo(500f, 730f, 742f, 672f); lineTo(700f, 770f); lineTo(500f, 890f); lineTo(300f, 770f); close() }, p)
            p.color = yellow; c.drawPath(Path().apply { moveTo(258f, 664f); quadTo(500f, 722f, 742f, 664f); lineTo(700f, 760f); lineTo(500f, 878f); lineTo(300f, 760f); close() }, p)
            p.color = 0xFFFFF4D0.toInt(); for ((x, y) in listOf(300f to 700f, 338f to 742f, 662f to 742f, 700f to 700f, 412f to 780f, 470f to 800f, 530f to 800f, 588f to 780f, 500f to 846f, 446f to 824f, 554f to 824f)) c.drawCircle(x, y, 9f, p)
        },
    )
}
