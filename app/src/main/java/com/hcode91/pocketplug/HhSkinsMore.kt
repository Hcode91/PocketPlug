package com.hcode91.pocketplug

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PointF
import android.graphics.RadialGradient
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
    "comparc" -> twelveLamps()
    "copycat" -> colourOctagon()
    "cpacman" -> dotMuncher()
    "cqback" -> quarterback()
    "compperf" -> domeRing()
    "compmahj" -> tileSlab()
    "cpatrolm" -> lightGunPad()
    "conyteni", "conyping" -> racketPad(id == "conyteni")
    "conyfght" -> gloveFootPad()
    "ctstein" -> fourPanels()
    "ctntune" -> tuneBidder()
    "cutepet" -> petPod()
    "ctvboy" -> tvBoy()
    "cybar120" -> chromePad()
    "cybrtvfe" -> domePad(0xFFC8141C, 0xFF8E0A10, 0xFFF6F2EC)
    "cybrtvbb" -> domePad(0xFFF6F2F4, 0xFFD2CACF, 0xFFE0188E)
    "cassvisn" -> cassetteVision()
    "d12power" -> slabPad()
    "dataman" -> dataMan()
    "dancmix3", "dbdancem", "ddmmeg12", "ddmsup", "ddr33v", "ddrdismx", "ddrfammt", "ddrstraw", "decathln" -> danceMatSkin(id)
    "d9_500" -> tallPocket(0xFFD9D6CC, 0xFFB2AEA2, 0xFFA01E46)
    "ebball", "ebball2", "ebball3", "ebknight", "ebaskb2", "dxfootb", "efball", "edracula", "easports", "efootb4", "einvader", "einvader2", "egalaxn2", "einspace", "esoccer", "esbattle", "eturtles", "estargte", "elecbowl", "elecdet", "eleciq", "elbaskb",
    "ekara" -> ballGameSkin(id)
    "ekarag", "ekaraphs", "epacman2", "epo_bowl", "epo_crok", "epo_dab2j", "epo_dabj", "epo_dmon", "epo_doka", "epo_dtcj",
    "epo_epp", "epo_epps", "epo_epp2", "epo_epp3", "epo_ebox", "epo_esdx", "epo_esht", "epo_fish", "epo_efdx", "epo_es2j",
    "epo_golf", "epo_guru", "epo_hamd", "epo_kabj", "epo_mail", "epo_mj", "epo_mms", "epo_mmsp",
    "epo_stad", "epo_strk", "epo_tenn", "epo_quiz", "epo_sdb", "epo_rgfj", "epo_ntpj", "epo_pabj", "epo_sskj", "epo_ssk2",
    "epo_tetr", "epo_tfit", "epo_tfp2", "epo_tp2s", "epo_tp2p" -> plugToySkin(id)
    "evio", "exsprt48", "fccomp88", "fapocket", "f5_620", "f2pbball", "f3in1", "ewalk2tv" -> violinAndPadSkin(id)
    "poemgolf", "marimba", "flufflav", "fcpocket", "fingerd", "flash", "fingbowl" -> clubAndCampSkin(id)
    "dvnimbus", "denv150", "dgun2500", "dgun2561", "dgun2573", "dgun2869", "dgun2953", "dgun2959", "dgun806", "dgun851", "dgun853" -> gamePadSkin(id)
    else -> monsterPetSkin(id)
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

/** a lamp that isn't drawn: makes the skin keep the lights' states for its overlay */
private val HIDDEN_LED = listOf(Led(LedKind.ROUND, 0, 0, -900f, -900f, 1f))

private fun glowOf(c: Int, on: Boolean) = if (on) Color.rgb(Color.red(c) * 3 / 4 + 64, Color.green(c) * 3 / 4 + 64, Color.blue(c) * 3 / 4 + 64)
    else Color.rgb(Color.red(c) * 52 / 100, Color.green(c) * 52 / 100, Color.blue(c) * 52 / 100)

/** Tandy-12 Computerized Arcade, from a photo: the pale slab with a black panel of twelve coloured lamp keys, their
 *  game names under them, two small orange keys at the top and three black ones at the bottom. */
private fun twelveLamps(): HhSkin {
    val names = listOf("ORGAN", "SONG WRITER", "REPEAT", "TORPEDO", "TAG-IT", "ROULETTE", "BASEBALL", "REPEAT PLUS", "TREASURE HUNT", "COMPETE", "FIRE AWAY", "HIDE 'N SEEK")
    val colours = listOf(0xFF7A3AD0, 0xFFFFA030, 0xFFF040B0, 0xFF20B070, 0xFF2A5AE8, 0xFF30C0F0, 0xFFF0D020, 0xFFFF4A28, 0xFF70F040, 0xFFE82028, 0xFFB0A0F8, 0xFFA04038).map { it.toInt() }
    fun kx(i: Int) = 265f + (i / 4) * 235f
    fun ky(i: Int) = 330f + (i % 4) * 228f
    val hw = 92f; val hh = 82f
    fun tile(i: Int, g: Float = 0f) = Path().apply { val x = kx(i); val y = ky(i)
        moveTo(x - hw - g, y - hh - g); lineTo(x + hw + g, y - hh - g); lineTo(x + hw + g, y + hh - 34f); lineTo(x + hw - 34f, y + hh + g); lineTo(x - hw - g, y + hh + g); close() }
    val print = 0xFF6A6862.toInt()
    fun black(x: Float, bit: Int, label: String) = Control(Kind.BUTTON, x, 1345f, 50f, color = 0xFF2A2826.toInt(), bit = 1 shl bit, bw = 118f, bh = 104f, label = label, labelColor = print, labelSize = 27f)
    fun orange(x: Float, bit: Int, label: String) = Control(Kind.BUTTON, x, 120f, 30f, color = 0xFFF08A30.toInt(), bit = 1 shl bit, bw = 104f, bh = 56f, label = label, labelColor = print, labelSize = 24f)
    return HhSkin(
        1000f, 1530f, 0xFF3A2A20.toInt(), screen = RectF(), bezel = 0, bezelPad = 0f, menu = PointF(500f, 120f),
        controls = (0 until 12).map { Control(Kind.BUTTON, kx(it), ky(it), 90f, bit = 1 shl it, bw = hw * 2, bh = hh * 2, form = Form.SQUARE, clear = true) } +
            listOf(black(290f, 12, "START"), black(500f, 13, "SELECT"), black(710f, 14, "PLAY-2 / HIT-7"), orange(300f, 15, "REPEAT-2"), orange(700f, 16, "SPACE-2")),
        leds = HIDDEN_LED,
        drawBody = { c, p, s ->
            case(c, p, s, 40f, 40f, 960f, 1500f, 70f, 0xFFDAD7CC.toInt(), 0xFFA5A298.toInt())
            p.color = 0xFFC9C6BA.toInt(); c.drawRect(44f, 250f, 78f, 1300f, p); c.drawRect(922f, 250f, 956f, 1300f, p)
            p.color = 0xFF0E0E10.toInt(); c.drawRoundRect(118f, 212f, 882f, 1190f, 22f, 22f, p)
            p.color = 0xFFC4C1B5.toInt(); c.drawRoundRect(170f, 1265f, 830f, 1445f, 28f, 28f, p)
            for (i in 0 until 12) {
                c.drawText(names[i], kx(i) - 8f, ky(i) + hh + 34f, ink(22f, 0xFFE8E8EC.toInt()))
                c.drawText("${i + 1}", kx(i) + hw + 14f, ky(i) + hh, ink(28f, 0xFFE8E8EC.toInt()))
            }
        },
        overlay = { c, p, on ->
            for (i in 0 until 12) {
                val lit = on(0, i); val col = colours[i]
                if (lit) { p.color = (col and 0xFFFFFF) or 0x50000000; c.drawPath(tile(i, 14f), p) }
                p.color = glowOf(col, lit); c.drawPath(tile(i), p)
                // the lens pattern
                p.color = if (lit) 0x30FFFFFF else 0x18FFFFFF
                for (k in 1 until 9) { c.drawRect(kx(i) - hw + k * 20.4f, ky(i) - hh + 6f, kx(i) - hw + k * 20.4f + 2f, ky(i) + hh - 34f, p); c.drawRect(kx(i) - hw + 6f, ky(i) - hh + k * 16f, kx(i) + hw - 6f, ky(i) - hh + k * 16f + 2f, p) }
            }
            false
        },
    )
}

/** Tiger Copy Cat, from a photo: a white octagon with four long pointed pads, a lamp beside each, and the striped
 *  panel in the middle with its two slides and three keys. */
private fun colourOctagon(): HhSkin {
    val yellow = 0xFFF0B020.toInt(); val green = 0xFF28C850.toInt(); val red = 0xFFD82028.toInt(); val orange = 0xFFFF6420.toInt()
    fun pad(x: Float, y: Float, w: Float, h: Float) = Path().apply { val t = minOf(w, h) * 0.5f
        if (w > h) { moveTo(x - w / 2, y); lineTo(x - w / 2 + t, y - h / 2); lineTo(x + w / 2 - t, y - h / 2); lineTo(x + w / 2, y); lineTo(x + w / 2 - t, y + h / 2); lineTo(x - w / 2 + t, y + h / 2) }
        else { moveTo(x, y - h / 2); lineTo(x + w / 2, y - h / 2 + t); lineTo(x + w / 2, y + h / 2 - t); lineTo(x, y + h / 2); lineTo(x - w / 2, y + h / 2 - t); lineTo(x - w / 2, y - h / 2 + t) }
        close() }
    class P(val x: Float, val y: Float, val w: Float, val h: Float, val col: Int, val bit: Int)
    val pads = listOf(P(500f, 145f, 480f, 150f, yellow, 1), P(500f, 855f, 480f, 150f, green, 2), P(145f, 500f, 150f, 480f, red, 4), P(855f, 500f, 150f, 480f, orange, 8))
    fun key(x: Float, col: Int, bit: Int, label: String) = Control(Kind.BUTTON, x, 520f, 28f, color = col, bit = bit, bw = 68f, bh = 58f, label = label, labelSize = 19f, labelColor = 0xFF1A0E08.toInt(), form = Form.SQUARE)
    return HhSkin(
        1000f, 1060f, 0xFF5A5058.toInt(), screen = RectF(), bezel = 0, bezelPad = 0f, menu = PointF(60f, 1010f),
        controls = pads.map { Control(Kind.BUTTON, it.x, it.y, 90f, bit = it.bit, bw = it.w - 30f, bh = it.h - 10f, form = if (it.w > it.h) Form.PILL else Form.SQUARE, clear = true) } + listOf(
            key(385f, yellow, 0x20, "REPLAY"), key(500f, green, 0x10, "PLAY"), key(615f, yellow, 0x40, "BEST PLAY"),
            Control(Kind.SWITCH, 500f, 420f, 30f, color = 0xFF2A2A2E.toInt(), option = 0, positions = listOf("1", "2", "3", "4"), labelSize = 24f, labelColor = 0xFF1A0E08.toInt()),
            Control(Kind.SWITCH, 500f, 645f, 30f, color = 0xFF2A2A2E.toInt(), option = 1, positions = listOf("1", "2", "3"), labelSize = 24f, labelColor = 0xFF0C2010.toInt()),
        ),
        leds = listOf(Led(LedKind.ROUND, 0, 3, 500f, 270f, 17f, 0xFFFFC020.toInt()), Led(LedKind.ROUND, 0, 0, 500f, 738f, 17f, 0xFF30F060.toInt()),
            Led(LedKind.ROUND, 0, 1, 262f, 500f, 17f, RED), Led(LedKind.ROUND, 0, 2, 738f, 500f, 17f, 0xFFFF8020.toInt())),
        drawBody = { c, p, s ->
            fun oct(m: Float, dy: Float) = Path().apply { val a = 290f; moveTo(a, m + dy); lineTo(1000f - a, m + dy); lineTo(1000f - m, a + dy); lineTo(1000f - m, 1000f - a + dy); lineTo(1000f - a, 1000f - m + dy); lineTo(a, 1000f - m + dy); lineTo(m, 1000f - a + dy); lineTo(m, a + dy); close() }
            p.color = 0xFFB9BCBE.toInt(); c.drawPath(oct(16f, 34f), p)
            p.color = 0xFFF1F3F2.toInt(); c.drawPath(oct(16f, 0f), p)
            s.color = 0xFFCDD2D2.toInt(); s.strokeWidth = 5f; c.drawPath(oct(30f, 0f), s)
            for (d in pads) {
                p.color = 0x40000000; c.drawPath(pad(d.x, d.y + 10f, d.w + 8f, d.h + 8f), p)
                p.color = d.col; c.drawPath(pad(d.x, d.y, d.w, d.h), p)
                s.color = 0x40FFFFFF; s.strokeWidth = 6f; c.drawPath(pad(d.x, d.y, d.w - 26f, d.h - 26f), s)
            }
            // the striped panel
            for ((i, col) in listOf(0xFFF3C324, 0xFFF08A2A, 0xFFDC2E2C, 0xFF2F9E44).withIndex()) { p.color = col.toInt(); c.drawRect(320f, 310f + i * 97f, 680f, 407f + i * 97f, p) }
            s.color = 0xFF9A9E9E.toInt(); s.strokeWidth = 5f; c.drawRect(320f, 310f, 680f, 698f, s)
            c.drawText("SKILL LEVEL", 500f, 385f, ink(24f, 0xFF1A0E08.toInt())); c.drawText("GAME", 500f, 612f, ink(24f, 0xFF1A0E08.toInt()))
        },
    )
}

/** Coleco Pac-Man tabletop, from a photo: a black cabinet with yellow side panels (the artwork left out), and a black
 *  deck edged in yellow with two cream ball-top sticks. */
private fun dotMuncher(): HhSkin {
    val yellow = 0xFFF4DE1E.toInt(); val cream = 0xFFF0EAD2.toInt(); val black = 0xFF1C1C1E.toInt()
    return HhSkin(
        1000f, 1560f, 0xFFB9B4AA.toInt(),
        screen = RectF(322f, 200f, 678f, 994f), bezel = 0xFF050608.toInt(), bezelPad = 10f, menu = PointF(500f, 1500f),
        controls = listOf(
            Control(Kind.STICK, 250f, 1240f, 92f, color = cream, base = 0xFF0C0C0E.toInt(), arrows = true, eightWay = false, label = "PLAYER 1", labelColor = yellow, labelSize = 26f),
            Control(Kind.STICK, 750f, 1240f, 92f, color = cream, base = 0xFF0C0C0E.toInt(), arrows = true, eightWay = false, stickShift = 12, label = "PLAYER 2", labelColor = yellow, labelSize = 26f),
            Control(Kind.SWITCH, 500f, 1160f, 28f, color = 0xFF3A3A40.toInt(), option = 0, positions = listOf("1", "2"), label = "SKILL", labelAbove = true, labelColor = yellow, labelSize = 24f),
        ),
        drawBody = { c, p, s ->
            val cab = Path().apply { moveTo(200f, 30f); lineTo(800f, 30f); lineTo(850f, 90f); lineTo(925f, 1060f); lineTo(75f, 1060f); lineTo(150f, 90f); close() }
            p.color = black; c.drawPath(cab, p); s.color = 0xFF3C3C40.toInt(); s.strokeWidth = 5f; c.drawPath(cab, s)
            // yellow sides with a plain maze pattern in place of the artwork
            for (d in listOf(1f, -1f)) { fun x(v: Float) = 500f + d * v
                p.color = yellow; c.drawPath(Path().apply { moveTo(x(298f), 178f); lineTo(x(338f), 110f); lineTo(x(405f), 1030f); lineTo(x(338f), 1030f); close() }, p)
                s.color = 0xFF2C62B8.toInt(); s.strokeWidth = 7f
                for (k in 0 until 6) { val y = 250f + k * 130f; val cx = x(337f + k * 8f); c.drawRect(cx - 14f, y, cx + 14f, y + 62f, s) }
            }
            p.color = 0xFF08080A.toInt(); c.drawPath(Path().apply { moveTo(212f, 178f); lineTo(788f, 178f); lineTo(832f, 1038f); lineTo(168f, 1038f); close() }, p)
            // the deck
            p.color = black; c.drawPath(Path().apply { moveTo(75f, 1050f); lineTo(925f, 1050f); lineTo(970f, 1120f); lineTo(970f, 1440f); lineTo(900f, 1535f); lineTo(100f, 1535f); lineTo(30f, 1440f); lineTo(30f, 1120f); close() }, p)
            s.color = yellow; s.strokeWidth = 10f
            c.drawPath(Path().apply { moveTo(110f, 1085f); lineTo(890f, 1085f); lineTo(930f, 1140f); lineTo(930f, 1390f); lineTo(870f, 1465f); lineTo(130f, 1465f); lineTo(70f, 1390f); lineTo(70f, 1140f); close() }, s)
            val t = ink(22f, yellow)
            for ((i, w) in listOf("TO START", "▶ 1 PLAYER", "◀ HEAD TO HEAD", "▲ EAT & RUN", "▼ DEMO").withIndex()) c.drawText(w, 500f, 1285f + i * 32f, t)
        },
    )
}

/** Coleco Electronic Quarterback, from a photo: a cream case with a wide head for the display, green panels, blue
 *  arrow keys and red K/P and D keys, the play lever and the skill slide between them. */
private fun quarterback(): HhSkin {
    val blue = 0xFF2A50B8.toInt(); val red = 0xFFDC2C34.toInt(); val green = 0xFF1E9A4C.toInt()
    val cell = 690f / 9; val x0 = 155f; val top = 205f; val h = 262f
    val leds = ArrayList<Led>()
    for (i in 0 until 9) {
        val x = x0 + cell * (i + 0.5f)
        leds += Led(LedKind.DIGIT, 8 - i, 0, x, top + 78f, 98f, RED)
        leds += Led(LedKind.HBAR, 8 - i, 8, x, top + 166f, 19f, RED); leds += Led(LedKind.HBAR, 8 - i, 9, x, top + 220f, 19f, RED)
    }
    fun key(x: Float, y: Float, col: Int, bit: Int, face: String, size: Float) = Control(Kind.BUTTON, x, y, 60f, color = col, bit = bit, bw = 140f, bh = 128f, face = face, faceSize = size, form = Form.SQUARE)
    return HhSkin(
        1000f, 1790f, 0xFF8A8C94.toInt(), screen = RectF(), bezel = 0, bezelPad = 0f, menu = PointF(500f, 1735f),
        controls = listOf(
            key(285f, 870f, blue, 1, "⇧", 104f), key(285f, 1080f, blue, 2, "⇩", 104f), key(715f, 1120f, blue, 8, "⇔", 96f),
            key(715f, 900f, red, 0x10, "K/P", 56f), key(500f, 1235f, red, 0x20, "D", 72f),
            Control(Kind.SWITCH, 500f, 840f, 38f, color = 0xFFC8C8CC.toInt(), option = 0, positions = listOf("RUN", "KICK", "PASS"), labelSize = 23f),
            Control(Kind.SWITCH, 500f, 1010f, 36f, color = 0xFF2A2A2E.toInt(), option = 1, positions = listOf("1", "2"), label = "SKILL", labelAbove = true, labelSize = 24f),
        ),
        leds = leds,
        drawBody = { c, p, s ->
            // the grip, then the wider head
            case(c, p, s, 130f, 560f, 870f, 1770f, 50f, 0xFFE9E2B8.toInt(), 0xFFB5AE86.toInt())
            case(c, p, s, 30f, 40f, 970f, 640f, 50f, 0xFFE9E2B8.toInt(), 0xFFB5AE86.toInt())
            p.color = green; c.drawRoundRect(90f, 95f, 910f, 590f, 24f, 24f, p); c.drawRoundRect(175f, 690f, 825f, 1700f, 24f, 24f, p)
            // the scoreboard frame, white over blue
            p.color = 0xFFEDEFF4.toInt(); c.drawRect(120f, 118f, 880f, 520f, p)
            p.color = 0xFF4A9AE0.toInt(); c.drawRect(120f, 200f, 152f, 472f, p); c.drawRect(848f, 200f, 880f, 472f, p)
            val t = ink(25f, 0xFF20304A.toInt())
            c.drawText("DOWN", 240f, 152f, t); c.drawText("FIELD POSITION", 500f, 152f, t); c.drawText("YARDS TO GO", 755f, 152f, t)
            c.drawText("HOME", 240f, 186f, t); c.drawText("TIME REMAINING", 500f, 186f, t); c.drawText("VISITOR", 755f, 186f, t)
            c.drawText("GOAL", 170f, 505f, ink(20f, 0xFF20304A.toInt())); c.drawText("GOAL", 830f, 505f, ink(20f, 0xFF20304A.toInt()))
            p.color = 0xFF16070A.toInt(); c.drawRect(x0, top, x0 + cell * 9, top + h, p)
            p.color = 0xFFE0E2E8.toInt()
            for (i in 0..9) c.drawRect(x0 + i * cell - 2f, top, x0 + i * cell + 2f, top + h, p)
            p.color = red; c.drawRoundRect(400f, 536f, 600f, 578f, 6f, 6f, p)   // the badge, left blank
            c.drawText("KICK / PASS", 715f, 1010f, ink(26f)); c.drawText("DISPLAY", 500f, 1340f, ink(28f))
            p.color = 0xFF101014.toInt(); c.drawRect(195f, 1430f, 805f, 1640f, p)
            c.drawText("ELECTRONIC", 500f, 1515f, ink(66f, 0xFFF4E03A.toInt())); c.drawText("QUARTERBACK", 500f, 1602f, ink(70f, 0xFF6AB0F4.toInt()))
        },
    )
}

/** Lakeside Computer Perfection, from a photo: a white round base with its clear teal dome swung back, ten blue wedge
 *  keys round the rim, a dark red ring with numbered shapes over the lamps, and the black middle with the switches. */
private fun domeRing(): HhSkin {
    val cx = 500f; val cy = 640f; val blue = 0xFF1F63C8.toInt()
    // key 1 sits just right of the bottom, the numbers run clockwise
    fun ang(i: Int) = Math.toRadians((72 + i * 36).toDouble())
    fun ax(i: Int, r: Float) = cx + r * kotlin.math.cos(ang(i)).toFloat()
    fun ay(i: Int, r: Float) = cy + r * kotlin.math.sin(ang(i)).toFloat()
    fun wedge(i: Int, r0: Float, r1: Float, gap: Float) = Path().apply {
        val a = 72f + i * 36f
        arcTo(RectF(cx - r1, cy - r1, cx + r1, cy + r1), a - 18f + gap, 36f - 2 * gap, true)
        arcTo(RectF(cx - r0, cy - r0, cx + r0, cy + r0), a + 18f - gap * 1.3f, -(36f - 2.6f * gap)); close() }
    fun small(x: Float, y: Float, col: Int, bit: Int) = Control(Kind.BUTTON, x, y, 24f, color = col, base = 0xFF2A2A2E.toInt(), bit = bit)
    return HhSkin(
        1000f, 1230f, 0xFF8A7C62.toInt(), screen = RectF(), bezel = 0, bezelPad = 0f, menu = PointF(930f, 1160f),
        controls = listOf(
            small(446f, 585f, 0xFF28B848.toInt(), 1 shl 11), small(554f, 585f, 0xFFD82A30.toInt(), 1 shl 10),
            Control(Kind.SWITCH, 412f, 655f, 20f, color = 0xFFB8BCC4.toInt(), option = 1, positions = listOf("T", "N", "R"), initial = 1, labelSize = 20f),
            Control(Kind.SWITCH, 588f, 655f, 20f, color = 0xFFB8BCC4.toInt(), option = 2, positions = listOf("3", "2", "1"), initial = 2, sets = listOf(listOf(2 to 2), listOf(2 to 1), listOf(2 to 0)), labelSize = 20f),
            Control(Kind.SWITCH, 500f, 728f, 20f, color = 0xFFB8BCC4.toInt(), option = 0, positions = listOf("1", "2", "3", "4"), labelSize = 20f),
        ) + (0 until 10).map { Control(Kind.BUTTON, ax(it, 390f), ay(it, 390f), 78f, bit = 1 shl it, clear = true) },
        leds = HIDDEN_LED,
        drawBody = { c, p, s ->
            // the dome behind, the white base
            p.color = 0xFF137F86.toInt(); c.drawOval(RectF(40f, 20f, 960f, 900f), p)
            p.color = 0x50C0FFFF; c.drawOval(RectF(130f, 50f, 870f, 420f), p); p.color = 0xFF137F86.toInt(); c.drawOval(RectF(150f, 74f, 850f, 440f), p)
            p.color = 0x55000000; c.drawCircle(cx + 8f, cy + 34f, 492f, p)
            p.color = 0xFFC9CCCE.toInt(); c.drawCircle(cx, cy + 22f, 490f, p)
            p.color = 0xFFF3F4F2.toInt(); c.drawCircle(cx, cy, 490f, p)
            p.color = 0xFF3C0C18.toInt(); c.drawCircle(cx, cy, 462f, p)
            p.color = 0xFF56142A.toInt(); c.drawCircle(cx, cy, 322f, p)
            s.color = 0xFF2A0810.toInt(); s.strokeWidth = 5f
            for (i in 0 until 10) { val a = Math.toRadians((54 + i * 36).toDouble()); c.drawLine(cx + 168f * kotlin.math.cos(a).toFloat(), cy + 168f * kotlin.math.sin(a).toFloat(), cx + 455f * kotlin.math.cos(a).toFloat(), cy + 455f * kotlin.math.sin(a).toFloat(), s) }
            for (i in 0 until 10) {
                p.color = 0xFF123C80.toInt(); c.save(); c.translate(0f, 9f); c.drawPath(wedge(i, 332f, 448f, 3f), p); c.restore()
                p.color = blue; c.drawPath(wedge(i, 332f, 448f, 3f), p)
                p.color = 0x2EFFFFFF; c.drawPath(wedge(i, 400f, 436f, 5f), p)
            }
            p.color = Color.WHITE; c.drawCircle(cx, cy, 172f, p); p.color = 0xFF111114.toInt(); c.drawCircle(cx, cy, 163f, p)
            c.drawText("COMPUTER", cx, 519f, ink(25f, 0xFFF4E03A.toInt())); c.drawText("PERFECTION", cx, 545f, ink(25f, 0xFFF4E03A.toInt()))
            val t = ink(18f, 0xFFD8D8DC.toInt()); c.drawText("SET", 394f, 592f, t); c.drawText("SCORE", 616f, 592f, t); c.drawText("MODE", 412f, 640f, t); c.drawText("SKILL", 588f, 640f, t); c.drawText("GAME", 500f, 714f, t)
        },
        overlay = { c, p, on ->
            val st = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; color = Color.WHITE; strokeWidth = 7f }
            for (i in 0 until 10) {
                val x = ax(i, 262f); val y = ay(i, 262f); val lit = on(0, i)
                if (lit) { p.color = 0x50FF3048; c.drawCircle(x, y, 78f, p); p.color = 0xFFFF3A50.toInt(); c.drawCircle(x, y, 50f, p); p.color = 0xFFFFB0B8.toInt(); c.drawCircle(x, y, 20f, p) }
                c.drawCircle(x, y, 50f, st)
                // a different simple shape in each ring
                val sides = listOf(3, 4, 0, 8, 4, 5, 6, 4, 0, 3)[i]
                if (sides == 0) { if (i == 2) { c.drawLine(x - 32f, y, x + 32f, y, st); c.drawLine(x, y - 32f, x, y + 32f, st) } else c.drawCircle(x, y, 28f, st) }
                else c.drawPath(Path().apply { val off = if (i == 1) 45 else -90
                    for (k in 0 until sides) { val a = Math.toRadians((off + k * 360 / sides).toDouble()); val px = x + 36f * kotlin.math.cos(a).toFloat(); val py = y + 36f * kotlin.math.sin(a).toFloat(); if (k == 0) moveTo(px, py) else lineTo(px, py) }
                    close() }, st)
                c.drawText("${(i + 1) % 10}", ax(i, 193f), ay(i, 193f) + 9f, ink(26f))
            }
            false
        },
    )
}

/** Nintendo Computer Mah-jong Yakuman, from a photo: a wide dark green slab with a black deck, the long LCD with its
 *  printed tile outlines and the letters A to M, two rows of small cream keys, and the red draw key. */
private fun tileSlab(): HhSkin {
    val dot = 8.6f; val lx = 150f; val key = 0xFFE6E0C4.toInt(); val print = 0xFFC8CCC4.toInt()
    val rows = listOf(100f, 214f, 318f)   // tops of the discards, the text and your hand
    val controls = ArrayList<Control>()
    for (i in 0 until 13) {
        val low = i % 2 == 0
        controls += Control(Kind.BUTTON, 450f + i * 63f, if (low) 672f else 556f, 40f, color = key, bit = 1 shl HhView.MAHJONG_KEYS[i], bw = 56f, bh = 74f, label = "${'A' + i}", labelColor = print, labelSize = 30f, form = Form.PILL)
    }
    fun wide(x: Float, y: Float, bit: Int, label: String, col: Int = key) = Control(Kind.BUTTON, x, y, 48f, color = col, bit = 1 shl bit, bw = 98f, bh = 108f, label = label, labelColor = print, labelSize = 25f, form = Form.SOFT)
    controls += wide(140f, 610f, 6, "RIICHI リーチ"); controls += wide(318f, 610f, 7, "WIN アガリ")
    controls += wide(1370f, 610f, 15, "DRAW ツモ", 0xFFD22A34.toInt())
    controls += wide(1500f, 610f, 23, "PON ポン"); controls += wide(1625f, 610f, 22, "CHI チー"); controls += wide(1750f, 610f, 21, "KAN カン"); controls += wide(1880f, 610f, 20, "START")
    controls += Control(Kind.SWITCH, 1770f, 270f, 40f, color = 0xFF1A1A1C.toInt(), option = 0, positions = listOf("1", "2"), label = "PLAYERS", labelAbove = true, labelColor = print, labelSize = 28f)
    fun part(a: Int, b: Int, y: Float) = HhSkin.ScreenPart(a / 32f, b / 32f, RectF(lx, y, lx + 160 * dot, y + (b - a) * dot))
    return HhSkin(
        2000f, 840f, 0xFFD8D6D2.toInt(), screen = RectF(), bezel = 0, bezelPad = 0f, menu = PointF(1770f, 400f), landscape = true,
        controls = controls,
        parts = listOf(part(0, 11, rows[0]), part(11, 21, rows[1]), part(21, 32, rows[2])),
        drawBody = { c, p, s ->
            case(c, p, s, 24f, 20f, 1976f, 816f, 44f, 0xFF25403C.toInt(), 0xFF14211F.toInt())
            p.color = 0xFF161C1C.toInt(); c.drawRoundRect(48f, 484f, 1952f, 792f, 20f, 20f, p)
            p.color = 0xFF0C1010.toInt(); c.drawRoundRect(76f, 44f, 1600f, 468f, 18f, 18f, p)
            p.shader = LinearGradient(0f, 66f, 0f, 446f, 0xFF9CC08E.toInt(), 0xFF86B07C.toInt(), Shader.TileMode.CLAMP); p.color = Color.BLACK
            c.drawRect(100f, 66f, 1576f, 446f, p); p.shader = null
            // the printed tile outlines and letters
            s.color = 0x70264A34; s.strokeWidth = 3f
            for (y in listOf(rows[0], rows[2])) for (i in 0 until 20) c.drawRoundRect(lx + i * 8 * dot - 1f, y - 6f, lx + (i + 1) * 8 * dot - 3f, y + 11 * dot + 5f, 5f, 5f, s)
            for (i in 0 until 13) c.drawText("${'A' + i}", lx + (i + 0.45f) * 8 * dot, 441f, ink(24f, 0xFF20402C.toInt()))
            p.color = 0xFFF06A20.toInt(); c.drawRoundRect(1738f, 88f, 1802f, 136f, 8f, 8f, p)
            c.drawText("COMPUTER MAH-JONG", 1770f, 70f, ink(22f, print))
        },
        overlay = { c, p, _ ->
            // the gaps between the dots
            p.color = 0xFF8FB684.toInt()
            for ((k, y) in rows.withIndex()) { val n = if (k == 1) 10 else 11
                for (i in 0..160) c.drawRect(lx + i * dot - 0.6f, y, lx + i * dot + 0.6f, y + n * dot, p)
                for (i in 0..n) c.drawRect(lx, y + i * dot - 0.6f, lx + 160 * dot, y + i * dot + 0.6f, p) }
            false
        },
    )
}

/** City Patrolman's gun (no photo of the real one yet, so a plain toy revolver): the shooting is done on the TV. */
private fun lightGunPad(): HhSkin = HhSkin(
    1000f, 620f, 0xFF0B0814.toInt(), screen = RectF(), bezel = 0, bezelPad = 0f, menu = PointF(-1f, -1f),
    controls = listOf(
        Control(Kind.BUTTON, 250f, 480f, 80f, color = 0xFFD8482A.toInt(), bit = 2, bw = 330f, bh = 130f, face = "RELOAD", faceSize = 58f),
    ),
    drawBody = { c, p, s ->
        c.drawText("TAP THE TV TO SHOOT", 500f, 56f, ink(42f, 0xFFE8E4F0.toInt()))
        val body = 0xFF3A3E48.toInt(); val edge = 0xFF6A7080.toInt()
        val grip = Path().apply { moveTo(700f, 270f); lineTo(860f, 250f); quadTo(935f, 420f, 940f, 590f); lineTo(790f, 600f); quadTo(770f, 440f, 700f, 350f); close() }
        p.color = 0xFF7A4A2A.toInt(); c.drawPath(grip, p); s.color = 0xFF4A2A16.toInt(); s.strokeWidth = 6f; c.drawPath(grip, s)
        p.color = body; c.drawRoundRect(90f, 130f, 620f, 205f, 14f, 14f, p); c.drawRoundRect(300f, 200f, 620f, 235f, 8f, 8f, p); c.drawRoundRect(560f, 120f, 870f, 300f, 30f, 30f, p)
        p.color = 0xFFF07A20.toInt(); c.drawRoundRect(70f, 124f, 118f, 211f, 10f, 10f, p)
        p.color = 0xFF4C525E.toInt(); c.drawRoundRect(590f, 140f, 740f, 275f, 24f, 24f, p)
        p.color = 0xFF2A2E36.toInt(); for (i in 0 until 3) c.drawRoundRect(604f, 158f + i * 38f, 726f, 176f + i * 38f, 9f, 9f, p)
        s.color = edge; s.strokeWidth = 6f; c.drawRoundRect(590f, 300f, 715f, 400f, 44f, 44f, s)
        p.color = 0xFF9AA0AC.toInt(); c.drawRoundRect(640f, 300f, 662f, 372f, 10f, 10f, p)
        p.color = body; c.drawPath(Path().apply { moveTo(850f, 130f); lineTo(915f, 92f); lineTo(925f, 120f); lineTo(870f, 190f); close() }, p)
    },
)

/** The VR rackets (no photo of the real ones yet, so plain rackets): three swings of different strength. */
private fun racketPad(tennis: Boolean): HhSkin {
    val dark = 0xFF2C303A.toInt()
    fun swing(x: Float, n: Int, face: String, col: Int, r: Float) = Control(Kind.BUTTON, x, 420f, r, color = col, base = 0xFF14161C.toInt(), bit = 1 shl (8 + n), label = face, labelSize = 32f)
    fun key(x: Float, bit: Int, face: String) = Control(Kind.BUTTON, x, 80f, 34f, color = 0xFF3C4250.toInt(), bit = bit, bw = 190f, bh = 74f, face = face, faceSize = 32f)
    return HhSkin(
        1000f, 700f, 0xFF0B0814.toInt(), screen = RectF(), bezel = 0, bezelPad = 0f, menu = PointF(-1f, -1f),
        controls = listOf(
            Control(Kind.STICK, 180f, 420f, 118f, color = 0xFF3A3E48.toInt(), base = 0xFF14161C.toInt(), arrows = true, eightWay = false, label = "MENUS", labelSize = 26f),
            swing(420f, 8, "SOFT", 0xFF38B060.toInt(), 74f), swing(620f, 10, "MEDIUM", 0xFFF0B020.toInt(), 84f), swing(845f, 12, "HARD", 0xFFE03A30.toInt(), 96f),
            key(180f, 0x20, "BACK"), key(845f, 0x10, "ENTER")),
        drawBody = { c, p, s ->
            case(c, p, s, 24f, 20f, 976f, 676f, 60f, dark, 0xFF4C5262.toInt())
            c.drawText("SWING", 620f, 262f, ink(40f, 0xFFDDE2EE.toInt()))
            // a racket between the two keys
            val head = if (tennis) 0xFFE8C020.toInt() else 0xFFD03028.toInt()
            p.color = 0xFF8A5A30.toInt(); c.save(); c.rotate(70f, 512f, 90f)
            c.drawRoundRect(500f, 90f, 524f, 250f, 8f, 8f, p)
            if (tennis) { s.color = head; s.strokeWidth = 14f; c.drawOval(RectF(452f, -58f, 572f, 102f), s); s.color = 0x90FFFFFF.toInt(); s.strokeWidth = 3f
                c.save(); c.clipPath(Path().apply { addOval(RectF(458f, -52f, 566f, 96f), Path.Direction.CW) })
                for (i in 0 until 12) { c.drawLine(452f + i * 12f, -58f, 452f + i * 12f, 102f, s); c.drawLine(452f, -58f + i * 14f, 572f, -58f + i * 14f, s) }; c.restore() }
            else { p.color = head; c.drawOval(RectF(448f, -40f, 576f, 100f), p) }
            c.restore()
        },
    )
}

/** The VR boxing gloves and foot straps (no photo yet): a key for each punch, kick and guard. */
private fun gloveFootPad(): HhSkin {
    val red = 0xFFD8323A.toInt(); val blue = 0xFF3A62D0.toInt(); val grey = 0xFF5A6070.toInt()
    fun b(x: Float, y: Float, n: Int, face: String, col: Int, w: Float = 200f, h: Float = 150f) = Control(Kind.BUTTON, x, y, 60f, color = col, bit = 1 shl (8 + n), bw = w, bh = h, face = face, faceSize = 33f)
    fun key(x: Float, bit: Int, face: String) = Control(Kind.BUTTON, x, 78f, 34f, color = 0xFF3C4250.toInt(), bit = bit, bw = 180f, bh = 70f, face = face, faceSize = 30f)
    return HhSkin(
        1000f, 740f, 0xFF0B0814.toInt(), screen = RectF(), bezel = 0, bezelPad = 0f, menu = PointF(-1f, -1f),
        controls = listOf(
            Control(Kind.STICK, 500f, 330f, 84f, color = 0xFF3A3E48.toInt(), base = 0xFF14161C.toInt(), arrows = true, eightWay = false, label = "MENUS", labelSize = 24f),
            b(160f, 250f, 1, "LEFT\nPUNCH", red), b(840f, 250f, 5, "RIGHT\nPUNCH", red),
            b(160f, 425f, 9, "LEFT\nKICK", blue), b(840f, 425f, 12, "RIGHT\nKICK", blue),
            b(160f, 600f, 3, "LEFT\nGUARD", grey), b(840f, 600f, 7, "RIGHT\nGUARD", grey),
            b(390f, 600f, 2, "HARD\nLEFT", 0xFFA01E28.toInt(), 170f), b(610f, 600f, 6, "HARD\nRIGHT", 0xFFA01E28.toInt(), 170f),
            key(160f, 0x20, "BACK"), key(840f, 0x10, "ENTER")),
        drawBody = { c, p, s ->
            case(c, p, s, 24f, 20f, 976f, 716f, 60f, 0xFF2C303A.toInt(), 0xFF4C5262.toInt())
            for (d in listOf(-1f, 1f)) { val x = 500f + d * 105f   // a pair of gloves
                p.color = red; c.drawOval(RectF(x - 62f, 46f, x + 62f, 146f), p); c.drawCircle(x - d * 52f, 112f, 26f, p)
                p.color = Color.WHITE; c.drawRoundRect(x - 44f, 140f, x + 44f, 172f, 8f, 8f, p) }
        },
    )
}

/** Castle Toy Einstein, from a photo: a long white box with four coloured panels that light up, a brushed-metal
 *  strip between them with BEST SCORE, the difficulty slider and START GAME, and metal strips down both ends. */
private fun fourPanels(): HhSkin {
    class P(val x: Float, val y: Float, val dark: Int, val light: Int, val bit: Int, val lamp: Int)
    val ps = listOf(
        P(385f, 205f, 0xFFD8121E.toInt(), 0xFFFF6A5A.toInt(), 0x10, 0), P(1115f, 205f, 0xFF0E4AB4.toInt(), 0xFF5C9CFF.toInt(), 0x20, 3),
        P(385f, 525f, 0xFF10A45A.toInt(), 0xFF7CFFA0.toInt(), 0x40, 2), P(1115f, 525f, 0xFFC4D010.toInt(), 0xFFFBFF7C.toInt(), 0x80, 1))
    val black = 0xFF141414.toInt()
    fun panel(d: P) = RectF(d.x - 235f, d.y - 140f, d.x + 235f, d.y + 140f)
    fun key(y: Float, col: Int, bit: Int, label: String) = Control(Kind.BUTTON, 750f, y, 40f, color = col, bit = bit, label = label, labelSize = 26f, labelColor = black)
    return HhSkin(
        1500f, 740f, 0xFF3A342C.toInt(), screen = RectF(), bezel = 0, bezelPad = 0f, menu = PointF(750f, 690f), landscape = true,
        controls = ps.map { Control(Kind.BUTTON, it.x, it.y, 130f, bit = it.bit, bw = 470f, bh = 280f, form = Form.SQUARE, clear = true) } + listOf(
            key(110f, 0xFF2A7CDC.toInt(), 0x200, "BEST SCORE"), key(560f, 0xFFE02A2E.toInt(), 0x100, "START GAME"),
            Control(Kind.SWITCH, 750f, 292f, 23f, color = 0xFF3A3A3E.toInt(), option = 0, positions = listOf("1", "2", "3", "4"), labelSize = 26f, labelColor = black)),
        leds = ps.map { Led(LedKind.ROUND, 0, it.lamp, it.x, it.y, 1f, it.light) },
        overlay = { c, p, on ->
            for (d in ps) if (on(0, d.lamp)) {
                p.color = d.light; c.drawRoundRect(panel(d), 26f, 26f, p)
                p.color = Color.WHITE; p.shader = RadialGradient(d.x, d.y, 270f, 0xC0FFFFFF.toInt(), 0x00FFFFFF, Shader.TileMode.CLAMP)
                c.drawRoundRect(panel(d), 26f, 26f, p); p.shader = null
            }
            false
        },
        drawBody = { c, p, s ->
            case(c, p, s, 20f, 16f, 1480f, 720f, 40f, 0xFFF4F3EF.toInt(), 0xFFC4C2BA.toInt())
            fun metal(l: Float, t: Float, r: Float, b: Float) {
                p.color = Color.BLACK; p.shader = LinearGradient(l, t, r, b, intArrayOf(0xFF9A9CA0.toInt(), 0xFFD2D4D8.toInt(), 0xFFA6A8AC.toInt()), null, Shader.TileMode.CLAMP)
                c.drawRoundRect(l, t, r, b, 16f, 16f, p); p.shader = null
                p.color = 0x14000000; var y = t + 6f; while (y < b - 4f) { c.drawRect(l + 3f, y, r - 3f, y + 1.5f, p); y += 6f }
            }
            metal(645f, 40f, 855f, 655f); metal(48f, 60f, 122f, 676f); metal(1378f, 60f, 1452f, 676f)
            for (d in ps) {
                val r = panel(d)
                p.color = 0x33000000; c.drawRoundRect(r.left - 6f, r.top - 6f, r.right + 6f, r.bottom + 9f, 30f, 30f, p)
                p.color = d.dark; c.drawRoundRect(r, 26f, 26f, p)
                p.color = Color.BLACK; p.shader = LinearGradient(0f, r.top, 0f, r.bottom, intArrayOf(0x40FFFFFF, 0x00FFFFFF, 0x30000000), floatArrayOf(0f, 0.5f, 1f), Shader.TileMode.CLAMP); c.drawRoundRect(r, 26f, 26f, p); p.shader = null
                s.color = 0x28FFFFFF; s.strokeWidth = 3f; c.drawCircle(d.x, if (d.y < 360f) d.y + 85f else d.y - 85f, 44f, s)
            }
            c.drawText("DIFFICULTY", 750f, 252f, ink(27f, black))
            p.color = black; c.drawRect(665f, 398f, 835f, 408f, p); c.drawRect(665f, 440f, 835f, 450f, p)
        },
    )
}

/** Castle Toy Name That Tune, from a photo: a ribbed cream box with two big domes that light up (yellow and red),
 *  a green PLAY, a blue START, a round window for the red number and ten small blue buttons for the bid. */
private fun tuneBidder(): HhSkin {
    val yellow = 0xFFF2B20C.toInt(); val red = 0xFFDC2440.toInt(); val blue = 0xFF1666C0.toInt(); val green = 0xFF0C8A3A.toInt()
    fun bx(i: Int) = 112f + i * 94.6f
    fun round(x: Float, y: Float, r: Float, col: Int, bit: Int, face: String, size: Float) = Control(Kind.BUTTON, x, y, r, bw = 2 * r, bh = 2 * r, form = Form.PILL, color = col, bit = bit, face = face, faceSize = size)
    return HhSkin(
        1500f, 790f, 0xFF4A4038.toInt(), screen = RectF(), bezel = 0, bezelPad = 0f, menu = PointF(1400f, 90f), landscape = true,
        controls = listOf(Control(Kind.BUTTON, 292f, 275f, 200f, bit = 1 shl 10, clear = true), Control(Kind.BUTTON, 1214f, 495f, 186f, bit = 1 shl 11, clear = true),
            round(672f, 188f, 92f, green, 1 shl 12, "PLAY", 48f), round(645f, 433f, 68f, blue, 1 shl 13, "START", 36f)) +
            (0 until 10).map { round(bx(it), 640f, 38f, blue, 1 shl it, "${it + 1}", 38f) },
        leds = listOf(Led(LedKind.DIGIT, 0, 0, 826f, 456f, 62f, RED), Led(LedKind.ROUND, 0, 7, 292f, 275f, 1f, yellow), Led(LedKind.ROUND, 0, 8, 1214f, 495f, 1f, red)),
        overlay = { c, p, on ->
            // the two domes light up from inside
            for ((x, y, k) in listOf(Triple(292f, 275f, 7), Triple(1214f, 495f, 8))) {
                val r = if (k == 7) 196f else 182f
                if (on(0, k)) { p.color = Color.WHITE; p.shader = RadialGradient(x, y, r, 0xB0FFFFFF.toInt(), 0x38FFFFFF, Shader.TileMode.CLAMP); c.drawCircle(x, y, r, p); p.shader = null }
            }
            // two painted-on noughts behind the number, lit with it
            if (on(0, 0)) for (x in listOf(872f, 918f)) { val q = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = 7.5f; color = RED }
                c.drawRoundRect(x - 13f, 429f, x + 13f, 483f, 6f, 6f, q) }
            false
        },
        drawBody = { c, p, s ->
            case(c, p, s, 16f, 16f, 1484f, 766f, 12f, 0xFFDDD5C0.toInt(), 0xFFB4AB94.toInt())
            var x = 34f; while (x < 1470f) { p.color = 0xFFF1EAD8.toInt(); c.drawRect(x, 26f, x + 13f, 756f, p); p.color = 0x26000000; c.drawRect(x + 13f, 26f, x + 16f, 756f, p); x += 24f }
            fun ring(cx: Float, cy: Float, r: Float) { p.color = 0x30000000; c.drawCircle(cx + 3f, cy + 6f, r, p); p.color = 0xFFF1EAD8.toInt(); c.drawCircle(cx, cy, r, p) }
            fun dome(cx: Float, cy: Float, r: Float, col: Int) {
                ring(cx, cy, r + 14f); p.color = col; c.drawCircle(cx, cy, r, p)
                p.color = Color.BLACK; p.shader = RadialGradient(cx + r * 0.35f, cy - r * 0.4f, r * 1.3f, intArrayOf(0x70FFFFFF, 0x00FFFFFF, 0x50000000), floatArrayOf(0f, 0.45f, 1f), Shader.TileMode.CLAMP); c.drawCircle(cx, cy, r, p); p.shader = null
                p.color = 0x40FFFFFF; for (i in 0 until 20) { val a = Math.PI * i / 10; c.drawCircle(cx + (Math.cos(a) * r * 0.84f).toFloat(), cy + (Math.sin(a) * r * 0.84f).toFloat(), 6f, p) }
            }
            dome(292f, 275f, 200f, yellow); dome(1214f, 495f, 186f, red)
            ring(672f, 188f, 104f); ring(645f, 433f, 80f)
            ring(962f, 208f, 128f); p.color = Color.BLACK; p.shader = LinearGradient(850f, 90f, 1080f, 330f, intArrayOf(0xFFB6BEC2.toInt(), 0xFFE4EAEC.toInt(), 0xFF8E979C.toInt()), null, Shader.TileMode.CLAMP); c.drawCircle(962f, 208f, 118f, p); p.shader = null
            p.color = 0xFF2A9AD0.toInt(); for (i in 0 until 22) { val a = Math.PI * i / 11; c.drawCircle(962f + (Math.cos(a) * 104f).toFloat(), 208f + (Math.sin(a) * 104f).toFloat(), 5.5f, p) }
            for (i in 0 until 3) c.drawRoundRect(900f, 160f + i * 40f, 1024f, 172f + i * 40f, 6f, 6f, p)
            ring(872f, 456f, 92f); p.color = 0xFF12060A.toInt(); c.drawCircle(872f, 456f, 82f, p)
            for (i in 0 until 10) ring(bx(i), 640f, 46f)
        },
    )
}

/** Dream Cube Cute Pet Park, from a photo: a square pink pet with one round corner at each end of a diagonal, a front
 *  printed with coloured bands, and three pink buttons: a speech bubble (A), a flower (B) and a heart (C). */
private fun petPod(): HhSkin {
    val pink = 0xFFF08CAC.toInt(); val deep = 0xFFC45C84.toInt()
    val at = listOf(288f to 855f, 492f to 858f, 694f to 862f)
    fun shape(n: Int, x: Float, y: Float, r: Float): Path { val o = Path()
        fun join(add: Path.() -> Unit) { o.op(Path().apply(add), Path.Op.UNION) }
        when (n) {
            0 -> { join { addOval(RectF(x - r, y - r, x + r, y + r * 0.9f), Path.Direction.CW) }; join { moveTo(x + r * 0.1f, y + r * 0.6f); lineTo(x + r * 0.95f, y + r * 1.15f); lineTo(x + r * 0.85f, y + r * 0.1f); close() } }
            1 -> { join { addCircle(x, y, r * 0.65f, Path.Direction.CW) }; for (k in 0 until 6) { val a = Math.PI * k / 3; join { addCircle(x + (Math.cos(a) * r * 0.62f).toFloat(), y + (Math.sin(a) * r * 0.62f).toFloat(), r * 0.42f, Path.Direction.CW) } } }
            else -> join { moveTo(x, y + r); cubicTo(x - r * 1.5f, y + r * 0.1f, x - r * 1.05f, y - r * 1.15f, x, y - r * 0.45f); cubicTo(x + r * 1.05f, y - r * 1.15f, x + r * 1.5f, y + r * 0.1f, x, y + r); close() }
        }
        return o
    }
    fun slab(l: Float, t: Float, r: Float, b: Float, small: Float, big: Float) = Path().apply {
        addRoundRect(RectF(l, t, r, b), floatArrayOf(small, small, big, big, small, small, big, big), Path.Direction.CW) }
    return HhSkin(
        1000f, 1040f, 0xFF2C2036.toInt(), screen = RectF(212f, 208f, 788f, 669f), bezel = 0xFF141014.toInt(), bezelPad = 16f, menu = PointF(882f, 900f),
        controls = at.mapIndexed { i, (x, y) -> Control(Kind.BUTTON, x, y, 90f, bit = 1 shl i, clear = true) },
        drawBody = { c, p, s ->
            val body = slab(24f, 24f, 976f, 1010f, 50f, 230f); val face = slab(58f, 56f, 942f, 976f, 34f, 200f)
            c.save(); c.translate(8f, 14f); p.color = 0x55000000; c.drawPath(body, p); c.restore()
            p.color = pink; c.drawPath(body, p); s.color = deep; s.strokeWidth = 6f; c.drawPath(body, s)
            c.save(); c.clipPath(face)
            val bands = listOf(56f to 0xFFF29AB4.toInt(), 225f to 0xFFF6D94C.toInt(), 400f to 0xFFA8C84A.toInt(), 590f to 0xFF8CC6EA.toInt(), 765f to 0xFFB49AD8.toInt())
            for ((y, col) in bands) { p.color = col; c.drawRect(58f, y, 942f, 976f, p) }
            p.color = 0xFFFFFAF6.toInt(); for ((x, r) in listOf(110f to 40f, 200f to 62f, 330f to 50f, 450f to 42f, 580f to 48f, 720f to 74f, 850f to 56f)) c.drawCircle(x, 62f, r, p)
            fun star(x: Float, y: Float, r: Float, col: Int) { p.color = col; val o = Path(); for (i in 0 until 10) { val a = -Math.PI / 2 + Math.PI * i / 5; val q = if (i % 2 == 0) r else r * 0.5f
                val sx = x + (Math.cos(a) * q).toFloat(); val sy = y + (Math.sin(a) * q).toFloat(); if (i == 0) o.moveTo(sx, sy) else o.lineTo(sx, sy) }; o.close(); c.drawPath(o, p) }
            star(125f, 165f, 38f, 0xFFF2A83C.toInt()); star(862f, 195f, 26f, Color.WHITE); star(560f, 160f, 20f, Color.WHITE); star(870f, 560f, 22f, Color.WHITE); star(200f, 715f, 22f, Color.WHITE)
            // the printed treats: a cupcake, a drink, an ice lolly; a ring, a cone, a pineapple
            p.color = 0xFFF2A83C.toInt(); c.drawCircle(130f, 290f, 34f, p); p.color = 0xFFE86A8A.toInt(); c.drawRect(104f, 300f, 156f, 362f, p); p.color = 0xFF6A4AA0.toInt(); c.drawCircle(130f, 252f, 12f, p)
            p.color = 0xFFF08A5A.toInt(); c.drawRoundRect(98f, 440f, 162f, 545f, 14f, 14f, p); p.color = 0x80FFFFFF.toInt(); c.drawRoundRect(98f, 425f, 162f, 470f, 10f, 10f, p)
            p.color = 0xFFF4DC58.toInt(); c.drawRoundRect(98f, 612f, 162f, 730f, 32f, 32f, p); p.color = 0xFFF08AA0.toInt(); c.drawRoundRect(98f, 612f, 162f, 665f, 32f, 32f, p); p.color = 0xFFE0A050.toInt(); c.drawRect(123f, 730f, 137f, 760f, p)
            s.color = 0xFFF2A03C.toInt(); s.strokeWidth = 22f; c.drawCircle(868f, 312f, 38f, s)
            p.color = 0xFFF29AB4.toInt(); c.drawCircle(868f, 455f, 30f, p); p.color = 0xFFF2A83C.toInt(); c.drawPath(Path().apply { moveTo(838f, 470f); lineTo(898f, 470f); lineTo(860f, 550f); close() }, p)
            p.color = 0xFFF0C030.toInt(); c.drawOval(RectF(834f, 640f, 902f, 740f), p); p.color = 0xFF4E9A48.toInt(); c.drawPath(Path().apply { moveTo(846f, 645f); lineTo(840f, 600f); lineTo(862f, 625f); lineTo(870f, 595f); lineTo(880f, 625f); lineTo(900f, 605f); lineTo(890f, 645f); close() }, p)
            for ((i, col) in listOf(0xFFF08A5A, 0xFF7EB04E, 0xFFF2C03C, 0xFF7EB04E, 0xFFF08A5A).withIndex()) { val x = 310f + i * 78f; p.color = col.toInt()
                c.drawPath(Path().apply { moveTo(x, 690f); lineTo(x + 62f, 690f); lineTo(x + 62f, 755f); lineTo(x + 31f, 735f); lineTo(x, 755f); close() }, p) }
            c.restore()
            s.color = 0x55FFFFFF; s.strokeWidth = 5f; c.drawPath(face, s)
            for ((i, a) in at.withIndex()) {
                p.color = 0xFF4A3A60.toInt(); c.drawPath(shape(i, a.first, a.second, 84f), p)
                p.color = 0xFFD86C94.toInt(); c.drawPath(shape(i, a.first, a.second + 5f, 73f), p)
                p.color = 0xFFFF9CBC.toInt(); c.drawPath(shape(i, a.first, a.second, 70f), p)
                c.drawText("ABC"[i].toString(), a.first, a.second + 18f, ink(50f, 0xCCFFFFFF.toInt()))
            }
        },
    )
}

private fun pocketButtons(vt: Boolean): IntArray = if (vt) intArrayOf(4, 1, 2, 8, 4, 0, 0) else intArrayOf(0, 0x10, 0x20, 0x40, 0, 0x80, 0x100)   // stick shift, A, B, start, select, rapid A, rapid B

private const val CHROME = 0xFFB9BEC6.toInt()

private fun disc(x: Float, y: Float, r: Float, col: Int, bit: Int, face: String = "", size: Float = 0f, faceColor: Int = Color.WHITE) =
    Control(Kind.BUTTON, x, y, r, bw = 2 * r, bh = 2 * r, form = Form.PILL, color = col, bit = bit, face = face, faceSize = size, faceColor = faceColor)

private fun pill(x: Float, y: Float, w: Float, h: Float, col: Int, bit: Int, label: String, labelColor: Int) =
    Control(Kind.BUTTON, x, y, h / 2, bw = w, bh = h, form = Form.PILL, color = col, bit = bit, label = label, labelSize = 24f, labelColor = labelColor)

/** Defender M2500P, from a photo: a red case with silver wings, a chrome pad and four chrome buttons in a diamond,
 *  round a black-framed screen. Two of the buttons are START and SELECT here. */
private fun chromePad(): HhSkin {
    val b = pocketButtons(true); val dark = 0xFF2A2C32.toInt()
    return HhSkin(
        1640f, 820f, 0xFF16161A.toInt(), screen = RectF(480f, 140f, 1160f, 650f), bezel = 0xFF08080A.toInt(), bezelPad = 42f, menu = PointF(1290f, 118f), landscape = true,
        controls = listOf(
            Control(Kind.STICK, 252f, 410f, 128f, color = CHROME, base = 0xFF6C7178.toInt(), arrows = true, stickShift = b[0]),
            disc(1474f, 410f, 54f, CHROME, b[1], "A", 54f, dark), disc(1370f, 510f, 54f, CHROME, b[2], "B", 54f, dark),
            disc(1370f, 310f, 54f, CHROME, b[3], "START", 25f, dark), disc(1272f, 410f, 50f, CHROME, b[4], "SELECT", 21f, dark)),
        drawBody = { c, p, s ->
            val red = 0xFFDC1A14.toInt(); val edge = 0xFF9C0C0A.toInt()
            p.color = 0xFF1C1C20.toInt(); c.drawRoundRect(20f, 130f, 200f, 690f, 80f, 80f, p); c.drawRoundRect(1440f, 130f, 1620f, 690f, 80f, 80f, p)
            case(c, p, s, 34f, 60f, 1606f, 760f, 190f, red, edge)
            for (x in listOf(110f, 1206f)) { p.color = Color.BLACK; p.shader = LinearGradient(0f, 210f, 0f, 610f, 0xFFDADDE2.toInt(), 0xFFA6AAB2.toInt(), Shader.TileMode.CLAMP); c.drawRoundRect(x, 210f, x + 324f, 610f, 44f, 44f, p); p.shader = null
                s.color = edge; s.strokeWidth = 4f; c.drawRoundRect(x, 210f, x + 324f, 610f, 44f, 44f, s) }
            p.color = 0xFF08080A.toInt(); c.drawRoundRect(420f, 84f, 1220f, 724f, 20f, 20f, p)
            p.color = 0xFFC8CCD2.toInt(); c.drawCircle(350f, 118f, 26f, p)
            p.color = 0x66000000; for (i in 0 until 5) c.drawCircle(1330f + i * 26f, 690f, 6f, p)
        },
    )
}

/** Lexibook's JL2500 pocket consoles, from a photo of the Barbie one: a domed case with coloured trim lines, a pad on
 *  the left and four round buttons in a diamond (two of them repeat). The Ferrari version is drawn as the same case in red. */
private fun domePad(body: Long, edge: Long, accent: Long): HhSkin {
    val b = pocketButtons(false); val acc = accent.toInt(); val light = Color.luminance(acc) > 0.6f
    val ink = if (light) 0xFFB01018.toInt() else Color.WHITE; val lab = if (light) 0xFFFFFFFF.toInt() else 0xFF7A6872.toInt()
    return HhSkin(
        1640f, 830f, 0xFF14121A.toInt(), screen = RectF(430f, 130f, 1190f, 700f), bezel = acc, bezelPad = 22f, menu = PointF(520f, 68f), landscape = true,
        controls = listOf(
            Control(Kind.STICK, 215f, 440f, 122f, color = acc, base = 0xFF2A2228.toInt(), arrows = true, stickShift = b[0]),
            disc(1492f, 440f, 58f, acc, b[1], "A", 52f, ink), disc(1385f, 540f, 58f, acc, b[2], "B", 52f, ink),
            disc(1385f, 340f, 52f, acc, b[5], "AA", 38f, ink), disc(1278f, 440f, 52f, acc, b[6], "BB", 38f, ink),
            pill(1288f, 672f, 110f, 46f, acc, b[3], "START", lab)),
        drawBody = { c, p, s ->
            val o = Path().apply { moveTo(30f, 660f); cubicTo(30f, 330f, 200f, 30f, 560f, 30f); lineTo(1080f, 30f); cubicTo(1440f, 30f, 1610f, 330f, 1610f, 660f)
                cubicTo(1610f, 800f, 1420f, 810f, 1250f, 780f); cubicTo(1000f, 745f, 640f, 745f, 390f, 780f); cubicTo(220f, 810f, 30f, 800f, 30f, 660f); close() }
            c.save(); c.translate(8f, 14f); p.color = 0x55000000; c.drawPath(o, p); c.restore()
            p.color = body.toInt(); c.drawPath(o, p)
            p.color = Color.BLACK; p.shader = LinearGradient(0f, 30f, 0f, 800f, intArrayOf(0x38FFFFFF, 0x00FFFFFF, 0x22000000), null, Shader.TileMode.CLAMP); c.drawPath(o, p); p.shader = null
            s.color = edge.toInt(); s.strokeWidth = 6f; c.drawPath(o, s)
            s.color = acc; s.strokeWidth = 11f
            c.drawPath(Path().apply { moveTo(395f, 72f); lineTo(330f, 200f); cubicTo(250f, 280f, 215f, 300f, 215f, 330f) }, s); c.drawLine(215f, 565f, 215f, 795f, s)
            c.drawPath(Path().apply { moveTo(1245f, 72f); lineTo(1310f, 200f); cubicTo(1360f, 230f, 1385f, 250f, 1385f, 300f) }, s); c.drawLine(1385f, 600f, 1385f, 795f, s)
            p.color = 0x33000000; for (i in 0 until 10) c.drawRoundRect(660f + i * 33f, 52f, 672f + i * 33f, 82f, 6f, 6f, p)
        },
    )
}

/** D12 Power, from a photo: a flat dark-grey slab with a thin red edge that is also a power bank. The screen is in the
 *  middle, the pad and the buttons sit in round wells, and four blue lights show the charge. */
private fun slabPad(): HhSkin {
    val b = pocketButtons(true); val key = 0xFF4A4D55.toInt(); val txt = 0xFF9EA2AC.toInt()
    return HhSkin(
        1640f, 860f, 0xFF0C0C10.toInt(), screen = RectF(462f, 150f, 1178f, 687f), bezel = 0xFF050506.toInt(), bezelPad = 26f, menu = PointF(1290f, 118f), landscape = true,
        controls = listOf(
            Control(Kind.STICK, 240f, 410f, 128f, color = key, base = 0xFF24262B.toInt(), arrows = true, stickShift = b[0]),
            disc(1496f, 410f, 54f, key, b[1], "A", 46f), disc(1400f, 506f, 54f, key, b[2], "B", 46f), disc(1400f, 314f, 54f, key, b[1], "A", 46f), disc(1304f, 410f, 54f, key, b[2], "B", 46f),
            pill(240f, 680f, 170f, 52f, key, b[4], "SELECT", txt), pill(1400f, 680f, 170f, 52f, key, b[3], "START", txt)),
        drawBody = { c, p, s ->
            case(c, p, s, 30f, 40f, 1610f, 820f, 110f, 0xFF35373D.toInt(), 0xFFB02028.toInt())
            p.color = 0xFF08080A.toInt(); c.drawRoundRect(424f, 78f, 1216f, 782f, 26f, 26f, p)
            for (x in listOf(240f, 1400f)) { p.color = 0xFF2A2C31.toInt(); c.drawCircle(x, 410f, 172f, p); s.color = 0xFF50535B.toInt(); s.strokeWidth = 4f; c.drawCircle(x, 410f, 172f, s) }
            p.color = 0xFF0A0A0C.toInt(); for (i in 0 until 4) for (k in 0 until 2) c.drawRoundRect(196f + k * 52f, 92f + i * 22f, 236f + k * 52f, 102f + i * 22f, 5f, 5f, p)
            p.color = 0xFF35C8FF.toInt(); for (i in 0 until 4) c.drawCircle(1395f + i * 34f, 118f, 8f, p)
        },
    )
}

/** Gakken Compact Vision TV Boy, from a photo: the beige console is its own controller, a bar to hold on the left with
 *  a blue START on it and a black stick on the right. The real fire button is on top of the stick; the stick is a touch
 *  pad here, so it sits by the left thumb instead. */
private fun tvBoy(): HhSkin {
    val beige = 0xFFD8D2C0.toInt(); val edge = 0xFFA8A08A.toInt(); val blue = 0xFF1E6AC0.toInt(); val red = 0xFFD03428.toInt()
    return HhSkin(
        1000f, 660f, 0xFF0B0814.toInt(), screen = RectF(), bezel = 0, bezelPad = 0f, menu = PointF(520f, 585f),
        controls = listOf(
            Control(Kind.BUTTON, 165f, 130f, 60f, bw = 170f, bh = 110f, form = Form.SOFT, color = blue, bit = 0x20, face = "START", faceSize = 40f),
            disc(165f, 350f, 84f, blue, 0x10, "A", 72f),
            Control(Kind.BUTTON, 475f, 430f, 40f, bw = 120f, bh = 60f, form = Form.SOFT, color = red, bit = 0x40, label = "PAUSE", labelSize = 26f, labelColor = 0xFF4A463C.toInt()),
            Control(Kind.STICK, 780f, 340f, 150f, color = blue, base = 0xFF15161A.toInt(), arrows = true, stickShift = 0)),
        drawBody = { c, p, s ->
            case(c, p, s, 20f, 60f, 980f, 640f, 44f, beige, edge)
            p.color = 0x18000000; c.drawRect(300f, 66f, 312f, 634f, p)
            case(c, p, s, 45f, 24f, 285f, 620f, 60f, 0xFFE4DECC.toInt(), edge)                               // the bar to hold
            p.color = 0xFF26282C.toInt(); c.drawRoundRect(345f, 30f, 640f, 210f, 12f, 12f, p)                 // the cartridge
            p.color = 0xFFD8DCE2.toInt(); c.drawRoundRect(368f, 52f, 617f, 172f, 6f, 6f, p); p.color = 0xFF5A6A9A.toInt(); c.drawRect(368f, 52f, 617f, 92f, p); p.color = red; c.drawRect(368f, 150f, 617f, 172f, p)
            p.color = 0xFFC2BBA6.toInt(); c.drawRoundRect(330f, 205f, 655f, 235f, 8f, 8f, p)
            p.color = red; c.drawCircle(420f, 320f, 9f, p); p.color = 0xFF3A3830.toInt(); c.drawRoundRect(450f, 308f, 540f, 332f, 6f, 6f, p); p.color = red; c.drawRoundRect(505f, 302f, 535f, 338f, 6f, 6f, p)
            c.drawText("POWER", 495f, 290f, ink(24f, 0xFF4A463C.toInt()))
            p.color = 0xFF9ABADA.toInt(); c.drawRect(660f, 560f, 950f, 572f, p); c.drawRect(660f, 582f, 950f, 594f, p)
            p.color = 0xFF2A2C30.toInt(); c.drawCircle(780f, 340f, 190f, p); p.color = 0xFF3C3F45.toInt(); c.drawCircle(780f, 340f, 176f, p)
        },
    )
}

/** Epoch Cassette Vision, from a photo: the controls are on the console. A white case with a black T, two knobs a side,
 *  the course slider, two little levers and four PUSH buttons. The left lever is made big enough for a thumb and turns
 *  the knobs too; the PUSH buttons are together under the right one. */
private fun cassetteVision(): HhSkin {
    val white = 0xFFE4E4E2.toInt(); val black = 0xFF1B1B1D.toInt(); val key = 0xFFECECEA.toInt(); val lab = 0xFFD8D8D6.toInt()
    fun push(n: Int, x: Float, y: Float) = Control(Kind.BUTTON, x, y, 60f, bw = 128f, bh = 104f, form = Form.SOFT, color = key, bit = 0x10 shl n, face = "${n + 1}", faceSize = 56f, faceColor = black)
    fun small(x: Float, bit: Int, label: String) = Control(Kind.BUTTON, x, 292f, 34f, bw = 96f, bh = 56f, form = Form.SOFT, color = key, bit = bit, label = label, labelSize = 24f, labelColor = lab, labelAbove = true)
    return HhSkin(
        1000f, 760f, 0xFF0B0814.toInt(), screen = RectF(), bezel = 0, bezelPad = 0f, menu = PointF(500f, 705f),
        controls = listOf(
            Control(Kind.STICK, 178f, 470f, 128f, color = 0xFFC8CACE.toInt(), base = 0xFF0C0C0E.toInt(), arrows = true, stickShift = 0),
            push(0, 742f, 420f), push(1, 884f, 420f), push(2, 742f, 560f), push(3, 884f, 560f),
            small(388f, 0x200, "SELECT"), small(500f, 0x1000, "AUX"), small(612f, 0x100, "START"),
            Control(Kind.SWITCH, 500f, 420f, 27f, color = 0xFFC8CACE.toInt(), option = 0, positions = listOf("LL", "L", "C", "R", "RR"), initial = 2, label = "", labelSize = 22f, labelColor = lab),
            Control(Kind.BUTTON, 440f, 590f, 44f, bw = 96f, bh = 84f, form = Form.ARROW_LEFT, color = 0xFFC8CACE.toInt(), bit = 0x400),
            Control(Kind.BUTTON, 560f, 590f, 44f, bw = 96f, bh = 84f, form = Form.ARROW_RIGHT, color = 0xFFC8CACE.toInt(), bit = 0x800)),
        drawBody = { c, p, s ->
            case(c, p, s, 16f, 16f, 984f, 744f, 40f, white, 0xFFA8A8A4.toInt())
            p.color = black; c.drawRoundRect(320f, 28f, 680f, 400f, 18f, 18f, p); c.drawRoundRect(34f, 330f, 966f, 728f, 30f, 30f, p)
            p.color = white; c.drawRoundRect(385f, 58f, 615f, 158f, 12f, 12f, p); p.color = 0xFF0A0A0C.toInt(); c.drawRoundRect(400f, 74f, 600f, 142f, 8f, 8f, p)   // the cassette
            p.color = 0xFFF4F4F0.toInt(); c.drawRoundRect(412f, 84f, 588f, 132f, 4f, 4f, p)
            for (x in listOf(110f, 240f, 760f, 890f)) {
                p.color = 0x33000000; c.drawCircle(x + 5f, 188f, 62f, p); p.color = 0xFF101012.toInt(); c.drawCircle(x, 180f, 60f, p)
                p.color = 0xFF2C2D31.toInt(); c.drawCircle(x, 172f, 36f, p); p.color = 0xFF47494F.toInt(); c.drawCircle(x, 168f, 24f, p)
            }
            c.drawText("COURSE", 500f, 385f, ink(24f, lab)); c.drawText("LEVER 1 / KNOBS", 178f, 650f, ink(24f, lab)); c.drawText("LEVER 2", 500f, 665f, ink(24f, lab)); c.drawText("PUSH", 813f, 650f, ink(24f, lab))
        },
    )
}

/** Upright pocket consoles with NES-style games: a big screen over the pad. No photo yet, so the case is a plain one. */
private fun tallPocket(body: Long, edge: Long, accent: Long, vt: Boolean = true): HhSkin {
    val b = pocketButtons(vt); val acc = accent.toInt(); val txt = 0xFF50545C.toInt()
    fun pill(x: Float, bit: Int, label: String) = Control(Kind.BUTTON, x, 1500f, 30f, color = 0xFF60646E.toInt(), bit = bit, bw = 130f, bh = 46f, form = Form.PILL, label = label, labelSize = 28f, labelColor = txt)
    return HhSkin(
        1000f, 1720f, 0xFF0B0814.toInt(), screen = RectF(105f, 130f, 895f, 871f), bezel = 0xFF101216.toInt(), bezelPad = 48f, menu = PointF(500f, 1640f),
        controls = listOf(
            Control(Kind.STICK, 260f, 1190f, 140f, color = 0xFF2A2C32.toInt(), base = 0xFF101114.toInt(), arrows = true, stickShift = b[0]),
            Control(Kind.BUTTON, 850f, 1120f, 82f, bw = 164f, bh = 164f, form = Form.PILL, color = acc, bit = b[1], face = "A", faceSize = 64f), Control(Kind.BUTTON, 660f, 1235f, 82f, bw = 164f, bh = 164f, form = Form.PILL, color = acc, bit = b[2], face = "B", faceSize = 64f),
            if (vt) pill(400f, b[4], "SELECT") else pill(400f, 0x80, "SOUND"), pill(600f, b[3], "START")),
        drawBody = { c, p, s ->
            case(c, p, s, 24f, 20f, 976f, 1696f, 84f, body.toInt(), edge.toInt())
            s.color = 0x22000000; s.strokeWidth = 4f; c.drawLine(60f, 985f, 940f, 985f, s)
            p.color = 0x44000000; c.save(); c.rotate(-24f, 820f, 1580f); for (i in 0 until 5) c.drawRoundRect(740f + i * 34f, 1525f, 754f + i * 34f, 1635f, 7f, 7f, p); c.restore()
        },
    )
}

/** DataMan (Texas Instruments), from a photo: a silver robot of a calculator with ribbed arms and feet, a dark hood over the
 *  blue-green tube, and orange keys on a blue panel. */
private fun dataMan(): HhSkin {
    val orange = 0xFFE8941C.toInt(); val dark = 0xFF17181C.toInt(); val silver = 0xFFA3A7AE.toInt(); val edge = 0xFF6E727A.toInt(); val blue = 0xFF31A3CE.toInt(); val glow = 0xFF58F2DC.toInt()
    fun key(x: Float, y: Float, bit: Int, face: String, size: Float = 58f, wide: Boolean = true) =
        Control(Kind.BUTTON, x, y, 60f, bw = if (wide) 142f else 116f, bh = if (wide) 100f else 116f, form = if (wide) Form.SOFT else Form.PILL, color = orange, bit = 1 shl bit, face = face, faceSize = size, faceColor = dark, shine = false)
    fun round(x: Float, y: Float, bit: Int, face: String, label: String, size: Float) =
        Control(Kind.BUTTON, x, y, 58f, bw = 116f, bh = 116f, form = Form.PILL, color = orange, bit = 1 shl bit, face = face, faceSize = size, faceColor = dark, label = label, labelSize = 21f, labelColor = 0xFFF2F6F8.toInt(), shine = false)
    val xs = floatArrayOf(262f, 420f, 578f, 740f)
    // the display: two digits, the sign, two digits, the equals sign, three digits
    val at = floatArrayOf(172f, 252f, 0f, 432f, 512f, 668f, 748f, 828f)
    return HhSkin(
        1000f, 1720f, 0xFF0B1A3A.toInt(), screen = RectF(), bezel = 0, bezelPad = 0f, menu = PointF(500f, 1652f),
        controls = listOf(
            round(xs[0], 690f, 23, "\u03DF", "ELECTRO FLASH", 70f), round(xs[1], 690f, 22, "[?]", "", 48f), round(xs[2], 690f, 21, "OFF", "", 42f), round(xs[3], 690f, 20, "ON", "USER ENTRY", 46f),
            round(xs[0], 870f, 19, "\u2739", "WIPE OUT", 70f), round(xs[1], 870f, 18, "???", "GUESSER", 48f), round(xs[2], 870f, 17, "\u2197", "FORCE OUT", 66f), key(xs[3], 860f, 16, "\u00F7", 80f, false),
            key(xs[0], 1040f, 15, "7"), key(xs[1], 1040f, 14, "8"), key(xs[2], 1040f, 13, "9"), key(xs[3], 1040f, 12, "\u00D7", 80f, false),
            key(xs[0], 1185f, 11, "4"), key(xs[1], 1185f, 10, "5"), key(xs[2], 1185f, 9, "6"), key(xs[3], 1185f, 8, "\u2212", 80f, false),
            key(xs[0], 1330f, 7, "1"), key(xs[1], 1330f, 6, "2"), key(xs[2], 1330f, 5, "3"), key(xs[3], 1330f, 4, "+", 80f, false),
            key(xs[0], 1485f, 3, "GO", 50f), key(xs[1], 1485f, 2, "0"), key(xs[2], 1485f, 1, "MEMORY\nBANK", 28f), key(xs[3], 1485f, 0, "=", 66f)),
        leds = listOf(0, 1, 3, 4, 5, 6, 7).map { Led(LedKind.DIGIT, it, 0, at[it], 330f, 104f, glow) },
        overlay = { c, p, on ->
            p.strokeCap = Paint.Cap.ROUND
            fun col(o: Boolean) { p.color = if (o) glow else 0xFF123A3A.toInt() }
            fun bar(o: Boolean, l: Float, t: Float, r: Float, b: Float) { if (o) { col(true); c.drawRoundRect(l, t, r, b, 5f, 5f, p) } }
            // the sign: minus, the two halves of the plus, the dots of the division sign, the cross
            bar(on(2, 6), 312f, 324f, 368f, 336f); bar(on(2, 1), 334f, 300f, 346f, 328f); bar(on(2, 4), 334f, 332f, 346f, 360f)
            bar(on(2, 0), 332f, 296f, 348f, 311f); bar(on(2, 3), 332f, 349f, 348f, 364f)
            if (on(2, 5)) { col(true); p.strokeWidth = 12f; c.drawLine(318f, 308f, 362f, 352f, p); c.drawLine(362f, 308f, 318f, 352f, p) }
            bar(on(4, 7), 566f, 312f, 612f, 323f); bar(on(4, 7), 566f, 339f, 612f, 350f)
            if (on(3, 7)) { col(true); c.drawCircle(589f, 372f, 7f, p) }
            // the target of the games and the electro flash
            val lit = (0 until 8).map { on(8, it) }
            if (lit.any { it }) for (i in 0 until 8) { col(lit[i]); c.save(); c.rotate(i * 45f, 500f, 440f); c.drawRoundRect(495f, 412f, 505f, 428f, 4f, 4f, p); c.restore() }
            false
        },
        drawBody = { c, p, s ->
            case(c, p, s, 214f, 1560f, 480f, 1700f, 18f, silver, edge); case(c, p, s, 520f, 1560f, 786f, 1700f, 18f, silver, edge)               // the feet
            p.color = edge; for (i in 0 until 6) { c.drawRect(228f + i * 42f, 1684f, 250f + i * 42f, 1700f, p); c.drawRect(534f + i * 42f, 1684f, 556f + i * 42f, 1700f, p) }
            case(c, p, s, 60f, 760f, 940f, 1240f, 40f, 0xFF8C9098.toInt(), edge)                                                          // the arms, ribbed
            for (i in 0 until 11) { val y = 786f + i * 40f; p.color = 0xFFB9BDC4.toInt(); c.drawRoundRect(48f, y, 952f, y + 25f, 12f, 12f, p); p.color = 0x44000000; c.drawRect(60f, y + 20f, 940f, y + 25f, p) }
            case(c, p, s, 100f, 120f, 900f, 1610f, 46f, silver, edge)
            case(c, p, s, 70f, 110f, 930f, 480f, 34f, 0xFF1A1B1F.toInt(), 0xFF050506.toInt())                                              // the hood
            p.color = 0xFF2B2D33.toInt(); c.drawRoundRect(200f, 84f, 800f, 126f, 12f, 12f, p); p.color = 0xFF101114.toInt(); for (i in 0 until 14) c.drawCircle(232f + i * 41f, 104f, 8f, p)
            p.color = 0xFF06090B.toInt(); c.drawRoundRect(104f, 226f, 896f, 466f, 22f, 22f, p); p.color = 0x18FFFFFF; c.drawRoundRect(104f, 226f, 896f, 290f, 22f, 22f, p)
            c.drawText("D A T A M A N", 500f, 196f, ink(44f, 0xFF7C828C.toInt()))
            // the blue panel with its stepped right edge
            val panel = Path().apply { moveTo(176f, 590f); lineTo(812f, 590f); lineTo(812f, 720f); lineTo(842f, 780f); lineTo(812f, 850f); lineTo(842f, 950f); lineTo(812f, 1040f); lineTo(842f, 1110f); lineTo(812f, 1190f); lineTo(842f, 1260f); lineTo(812f, 1330f); lineTo(842f, 1400f); lineTo(842f, 1572f); lineTo(176f, 1572f); close() }
            p.color = 0xFFF0F4F6.toInt(); c.drawPath(panel, p); s.color = 0xFFF0F4F6.toInt(); s.strokeWidth = 14f; c.drawPath(panel, s); p.color = blue; c.drawPath(panel, p); s.color = dark; s.strokeWidth = 4f; c.drawPath(panel, s)
        },
    )
}
