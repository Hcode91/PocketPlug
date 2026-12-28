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
import android.view.KeyEvent
import com.hcode91.pocketplug.HhSkin.Control
import com.hcode91.pocketplug.HhSkin.Form
import com.hcode91.pocketplug.HhSkin.Kind
import com.hcode91.pocketplug.HhSkin.Led
import com.hcode91.pocketplug.HhSkin.LedKind
import com.hcode91.pocketplug.HhSkin.Pad

/*
 * Skins of the karaoke microphones that come with songs, the maze tube, and the bowling ball, hammer, air cannon,
 * board game, talking books and head propeller that plug into the TV. None had a photo to go by yet: the keys are
 * the real ones, the cases our own. No makers' names, game logos or characters.
 */
internal fun plugToySkin(id: String): HhSkin? = when (id) {
    "ekarag" -> songMic()
    "ekaraphs" -> headsetMic()
    "epacman2" -> mazeTube()
    "epo_bowl" -> rollingBall()
    "epo_crok" -> toyHammer()
    "epo_dmon" -> airCannon()
    "epo_doka" -> travelBoard()
    "epo_dabj" -> kanaBook(false)
    "epo_dab2j" -> kanaBook(true)
    "epo_dtcj" -> headPropeller()
    else -> null
}

private const val DARK = 0xFF0B0814.toInt()
private const val SNOW = 0xFFF6F4EE.toInt()
private const val INK = 0xFF23252C.toInt()
private fun type(size: Float, color: Int = Color.WHITE) = Paint(Paint.ANTI_ALIAS_FLAG).apply { textAlign = Paint.Align.CENTER; typeface = Typeface.DEFAULT_BOLD; textSize = size; this.color = color }
private fun box(l: Float, t: Float, r: Float, b: Float, k: Float) = Path().apply { addRoundRect(l, t, r, b, k, k, Path.Direction.CW) }
private fun shell(c: Canvas, p: Paint, s: Paint, o: Path, top: Float, bottom: Float, body: Int, edge: Int) {
    c.save(); c.translate(8f, 14f); p.color = 0x55000000; c.drawPath(o, p); c.restore()
    p.color = body; c.drawPath(o, p)
    p.color = Color.BLACK; p.shader = LinearGradient(0f, top, 0f, bottom, intArrayOf(0x38FFFFFF, 0x00FFFFFF, 0x2C000000), null, Shader.TileMode.CLAMP); c.drawPath(o, p); p.shader = null
    s.color = edge; s.strokeWidth = 6f; c.drawPath(o, s)
}
private fun round(x: Float, y: Float, r: Float, col: Int, bit: Int, label: String, base: Int = 0xFF17181C.toInt(), size: Float = 30f, ink: Int = Color.WHITE) =
    Control(Kind.BUTTON, x, y, r, color = col, base = base, bit = bit, label = label, labelSize = size, labelColor = ink)
private fun pill(x: Float, y: Float, w: Float, h: Float, col: Int, bit: Int, face: String, size: Float = 32f, ink: Int = Color.WHITE) =
    Control(Kind.BUTTON, x, y, h / 2, bw = w, bh = h, form = Form.PILL, color = col, bit = bit, face = face, faceSize = size, faceColor = ink)
private fun digit(row: Int, x: Float, y: Float, h: Float) = Led(LedKind.DIGIT, row, 0, x, y, h, 0xFFFF2E24.toInt())

/** The European karaoke microphone: a silver-blue wand, its keys in the same places as on the first one. */
private fun songMic(): HhSkin {
    val blue = 0xFF2E4FA8.toInt(); val silver = 0xFFC9CED8.toInt(); val ink = 0xFF2A2F3C.toInt()
    fun k(x: Float, y: Float, bit: Int, f: String) = pill(x, y, 128f, 88f, blue, bit, f, 50f)
    return HhSkin(
        1000f, 1000f, DARK, screen = RectF(), bezel = 0, bezelPad = 0f, menu = PointF(925f, 940f),
        controls = listOf(
            k(285f, 216f, 0x80, "+"), k(285f, 316f, 0x40, "−"), k(715f, 216f, 0x20, "+"), k(715f, 316f, 0x10, "−"),
            pill(500f, 336f, 112f, 100f, 0xFFD8443C.toInt(), 0x200, "×", 60f),
            round(230f, 490f, 60f, 0xFFF0B428.toInt(), 1, "", ink), round(770f, 490f, 60f, 0xFFF0B428.toInt(), 2, "", ink),
            pill(500f, 492f, 146f, 106f, blue, 8, "▲", 48f), pill(500f, 610f, 146f, 106f, blue, 4, "▼", 48f),
            pill(500f, 776f, 250f, 108f, 0xFF3FA85A.toInt(), 0x100, "START", 42f)),
        leds = listOf(digit(0, 468f, 196f, 72f), digit(1, 528f, 196f, 72f)),
        drawBody = { c, p, s ->
            p.color = 0xFF50545E.toInt(); c.drawRoundRect(330f, 16f, 670f, 130f, 50f, 50f, p); p.color = 0xFF6E7380.toInt(); for (i in 0 until 7) for (j in 0 until 3) c.drawRoundRect(350f + i * 44f, 28f + j * 28f, 384f + i * 44f, 48f + j * 28f, 6f, 6f, p)
            val o = Path().apply { moveTo(320f, 96f); lineTo(680f, 96f); cubicTo(850f, 150f, 900f, 330f, 888f, 520f); cubicTo(876f, 700f, 760f, 780f, 744f, 860f); lineTo(740f, 1040f); lineTo(260f, 1040f); lineTo(256f, 860f); cubicTo(240f, 780f, 124f, 700f, 112f, 520f); cubicTo(100f, 330f, 150f, 150f, 320f, 96f); close() }
            shell(c, p, s, o, 90f, 1000f, silver, 0xFF7E8696.toInt())
            s.color = blue; s.strokeWidth = 14f; c.drawArc(150f, 130f, 850f, 850f, 118f, 50f, false, s); c.drawArc(150f, 130f, 850f, 850f, 12f, 50f, false, s)
            p.color = 0xFF0A0A0C.toInt(); c.drawRoundRect(420f, 146f, 580f, 246f, 12f, 12f, p)
            val t = type(27f, ink)
            c.drawText("Tempo", 285f, 394f, t); c.drawText("Volume", 715f, 394f, t); c.drawText("Cancel", 500f, 418f, t); c.drawText("Echo", 230f, 592f, t); c.drawText("Effects", 770f, 592f, t); c.drawText("Select", 500f, 696f, t)
        },
    )
}

/** The headset model: the headphones with their microphone arm, and the small unit with the keys. */
private fun headsetMic(): HhSkin {
    val pink = 0xFFE0408C.toInt(); val grey = 0xFFD6D8E0.toInt(); val ink = 0xFF33363F.toInt()
    fun k(x: Float, y: Float, bit: Int, f: String) = pill(x, y, 116f, 80f, 0xFF5A5F70.toInt(), bit, f, 46f)
    return HhSkin(
        1000f, 1080f, DARK, screen = RectF(), bezel = 0, bezelPad = 0f, menu = PointF(925f, 1020f),
        controls = listOf(
            pill(500f, 560f, 150f, 100f, pink, 8, "▲", 46f), pill(500f, 674f, 150f, 100f, pink, 4, "▼", 46f),
            pill(500f, 830f, 260f, 104f, 0xFF3FA85A.toInt(), 0x100, "START", 42f), pill(500f, 956f, 190f, 78f, 0xFF8A8F9E.toInt(), 0x200, "CANCEL", 32f),
            k(270f, 560f, 0x80, "+"), k(270f, 652f, 0x40, "−"), k(730f, 560f, 0x20, "+"), k(730f, 652f, 0x10, "−"),
            round(270f, 850f, 54f, 0xFFF0B428.toInt(), 1, "Echo", ink, 27f, ink), round(730f, 850f, 54f, 0xFFF0B428.toInt(), 2, "Effects", ink, 27f, ink)),
        leds = listOf(digit(0, 468f, 448f, 66f), digit(1, 528f, 448f, 66f)),
        drawBody = { c, p, s ->
            // the headphones
            s.color = 0xFF2A2C34.toInt(); s.strokeWidth = 40f; c.drawArc(250f, 40f, 750f, 560f, 190f, 160f, false, s); s.color = pink; s.strokeWidth = 12f; c.drawArc(250f, 40f, 750f, 560f, 195f, 150f, false, s)
            for (g in listOf(-1f, 1f)) { p.color = 0xFF2A2C34.toInt(); c.drawOval(500f + g * 250f - 62f, 190f, 500f + g * 250f + 62f, 350f, p); p.color = pink; c.drawOval(500f + g * 250f - 38f, 218f, 500f + g * 250f + 38f, 322f, p) }
            s.color = 0xFF2A2C34.toInt(); s.strokeWidth = 14f; c.drawPath(Path().apply { moveTo(250f, 340f); quadTo(270f, 376f, 400f, 340f) }, s); p.color = 0xFF50545E.toInt(); c.drawOval(376f, 306f, 446f, 366f, p)
            shell(c, p, s, box(150f, 384f, 850f, 1060f, 90f), 384f, 1060f, grey, 0xFF8C90A0.toInt())
            p.color = 0xFF0A0A0C.toInt(); c.drawRoundRect(420f, 400f, 580f, 496f, 12f, 12f, p)
            val t = type(27f, ink); c.drawText("Tempo", 270f, 728f, t); c.drawText("Volume", 730f, 728f, t); c.drawText("Select", 500f, 756f, t)
        },
    )
}

/** Entex's second maze game: a yellow table station with a stick and a Skill Control key at each end's side; the far end steers the ghosts. */
private fun mazeTube(): HhSkin {
    val yellow = 0xFFF2C81E.toInt(); val edge = 0xFFA07C08.toInt(); val low = 0xFFD8AC10.toInt(); val black = 0xFF17171A.toInt(); val red = 0xFFD8302A.toInt()
    fun slide(y: Float, option: Int, n: String, vararg w: String) = Control(Kind.SWITCH, 760f, y, 26f, color = red, option = option, positions = w.toList(), label = n, labelAbove = true, labelSize = 23f, labelColor = black)
    return HhSkin(
        1000f, 1960f, 0xFF26272A.toInt(), screen = RectF(276f, 500f, 724f, 1460f), bezel = 0, bezelPad = 0f, menu = PointF(870f, 520f),
        controls = listOf(
            Control(Kind.STICK, 280f, 1730f, 130f, color = red, base = black, pad = Pad.BALL, eightWay = false),
            Control(Kind.STICK, 500f, 260f, 110f, color = 0xFF3A58C8.toInt(), base = black, pad = Pad.BALL, eightWay = false, stickShift = 12),
            pill(560f, 1690f, 170f, 100f, red, 0x10, "SKILL", 36f), pill(560f, 1830f, 170f, 70f, black, 0x20, "LIGHT TEST", 24f),
            slide(1660f, 0, "PLAYERS", "1", "2", "DEMO"), slide(1800f, 1, "DIFFICULTY", "1", "2")),
        drawBody = { c, p, s ->
            shell(c, p, s, Path().apply { moveTo(190f, 40f); lineTo(810f, 40f); quadTo(900f, 40f, 910f, 140f); lineTo(960f, 460f); lineTo(960f, 1510f); lineTo(910f, 1830f); quadTo(900f, 1930f, 810f, 1930f); lineTo(190f, 1930f); quadTo(100f, 1930f, 90f, 1830f); lineTo(40f, 1510f); lineTo(40f, 460f); lineTo(90f, 140f); quadTo(100f, 40f, 190f, 40f); close() }, 40f, 1930f, yellow, edge)
            p.color = low; c.drawRoundRect(56f, 462f, 944f, 1500f, 26f, 26f, p); p.color = 0xFF060608.toInt(); c.drawRoundRect(96f, 484f, 904f, 1476f, 16f, 16f, p)
            // a strip of maze and pellets either side of the tube
            s.color = 0xFF2C46B8.toInt(); s.strokeWidth = 8f
            for (x in listOf(150f, 760f)) { for (i in 0 until 7) c.drawRoundRect(x, 520f + i * 134f, x + 90f, 600f + i * 134f, 14f, 14f, s); p.color = 0xFFF0E0A0.toInt(); for (i in 0 until 6) c.drawCircle(x + 45f, 627f + i * 134f, 9f, p) }
            p.color = low; for ((x, y, r) in listOf(Triple(280f, 1730f, 170f), Triple(500f, 260f, 148f))) c.drawCircle(x, y, r, p)
            c.drawText("PLAYER 2", 720f, 270f, type(26f, black)); c.drawText("start / speed", 560f, 1762f, type(21f, black))
        },
    )
}

/** The bowling set: the unit with its two keys and camera eye, the ball in front of it. */
private fun rollingBall(): HhSkin {
    val blue = 0xFF2450B4.toInt(); val dark = 0xFF10265C.toInt(); val red = 0xFFD62E34.toInt()
    return HhSkin(
        1000f, 940f, DARK, screen = RectF(), bezel = 0, bezelPad = 0f, menu = PointF(500f, 880f),
        controls = listOf(
            Control(Kind.STICK, 210f, 600f, 130f, color = SNOW, base = dark, pad = Pad.KEYS, eightWay = false, dirs = intArrayOf(4, 8, 0x20, 0x10)),
            round(360f, 190f, 62f, red, 1, "", dark), round(640f, 190f, 62f, 0xFF3A78E0.toInt(), 2, "", dark),
            pill(840f, 540f, 250f, 100f, 0xFF3FA85A.toInt(), 0x10000, "GENTLE", 38f), pill(840f, 670f, 250f, 100f, 0xFFF07A20.toInt(), 0x20000, "HARD", 38f)),
        drawBody = { c, p, s ->
            shell(c, p, s, Path().apply { moveTo(230f, 40f); lineTo(770f, 40f); quadTo(830f, 40f, 846f, 110f); lineTo(876f, 290f); quadTo(880f, 330f, 830f, 330f); lineTo(170f, 330f); quadTo(120f, 330f, 124f, 290f); lineTo(154f, 110f); quadTo(170f, 40f, 230f, 40f); close() }, 40f, 330f, blue, dark)
            p.color = 0xFF08080C.toInt(); c.drawRoundRect(440f, 92f, 560f, 160f, 14f, 14f, p); p.color = 0xFF3A1420.toInt(); c.drawCircle(500f, 126f, 22f, p); p.color = 0x90FFFFFF.toInt(); c.drawCircle(494f, 120f, 5f, p)
            c.drawText("○  OK", 360f, 300f, type(30f)); c.drawText("×  BACK", 640f, 300f, type(30f))
            // the ball
            p.color = 0x55000000; c.drawOval(400f, 760f, 640f, 800f, p); p.color = red; c.drawCircle(515f, 640f, 142f, p); p.color = 0x40FFFFFF; c.drawCircle(470f, 585f, 46f, p); p.color = 0xFF4A0C10.toInt(); c.drawCircle(500f, 620f, 17f, p); c.drawCircle(548f, 612f, 17f, p); c.drawCircle(536f, 668f, 20f, p)
            c.drawText("THROW", 840f, 460f, type(30f, 0xFFC8D0E4.toInt())); c.drawText("or slide the ball on the TV to aim, and flick it up to throw", 500f, 420f, type(29f, 0xFF98A2BC.toInt()))
        },
    )
}

/** The hammer and the wristband, and the unit's one key. */
private fun toyHammer(): HhSkin {
    val wood = 0xFFC08A48.toInt(); val brown = 0xFF6A4420.toInt(); val red = 0xFFD62E34.toInt(); val blue = 0xFF2C68C8.toInt(); val gold = 0xFFE8B42A.toInt()
    return HhSkin(
        1000f, 1000f, DARK, screen = RectF(), bezel = 0, bezelPad = 0f, menu = PointF(500f, 940f),
        controls = listOf(
            round(210f, 640f, 110f, red, 0x10000, "SWING", brown, 34f), round(410f, 790f, 74f, gold, 0x40000, "GUARD", brown, 30f),
            round(830f, 640f, 84f, blue, 0x20000, "PUNCH", 0xFF10244C.toInt(), 30f), round(650f, 800f, 62f, gold, 0x80000, "GUARD", 0xFF10244C.toInt(), 28f),
            pill(500f, 600f, 170f, 84f, 0xFF3FA85A.toInt(), 1, "START", 36f)),
        drawBody = { c, p, s ->
            c.save(); c.rotate(-24f, 300f, 260f)
            p.color = 0x55000000; c.drawRoundRect(98f, 104f, 518f, 294f, 30f, 30f, p)
            shell(c, p, s, box(262f, 250f, 330f, 520f, 24f), 250f, 520f, wood, brown)
            shell(c, p, s, box(90f, 90f, 510f, 280f, 30f), 90f, 280f, 0xFFD8A05C.toInt(), brown)
            p.color = brown; for (x in listOf(130f, 440f)) c.drawRect(x, 92f, x + 30f, 278f, p)
            p.color = gold; c.drawCircle(300f, 185f, 56f, p); s.color = brown; s.strokeWidth = 6f; c.drawCircle(300f, 185f, 56f, s); c.drawCircle(300f, 185f, 38f, s)
            c.restore()
            // the wristband
            p.color = 0x55000000; c.drawRoundRect(648f, 172f, 958f, 402f, 60f, 60f, p)
            shell(c, p, s, box(640f, 160f, 950f, 390f, 60f), 160f, 390f, blue, 0xFF10244C.toInt()); p.color = 0xFF1A438A.toInt(); c.drawRoundRect(640f, 200f, 950f, 222f, 8f, 8f, p); c.drawRoundRect(640f, 328f, 950f, 350f, 8f, 8f, p)
            p.color = gold; c.drawCircle(795f, 275f, 44f, p); s.color = 0xFF10244C.toInt(); c.drawCircle(795f, 275f, 44f, s)
            c.drawText("PLAYER 1", 230f, 505f, type(26f, 0xFFC8D0E4.toInt())); c.drawText("PLAYER 2", 800f, 505f, type(26f, 0xFFC8D0E4.toInt()))
        },
    )
}

/** The air cannon: a silver tube you shout into. Aiming is done on the TV. */
private fun airCannon(): HhSkin {
    val silver = 0xFFC6CCD6.toInt(); val edge = 0xFF717A8A.toInt(); val sky = 0xFF2A9ADC.toInt()
    return HhSkin(
        1000f, 760f, DARK, screen = RectF(), bezel = 0, bezelPad = 0f, menu = PointF(500f, 700f),
        controls = listOf(pill(250f, 600f, 360f, 120f, sky, 1, "TRIGGER", 44f), pill(750f, 600f, 360f, 120f, 0xFFE8483A.toInt(), 0x10000, "SHOUT!", 48f)),
        drawBody = { c, p, s ->
            c.drawText("TAP THE TV TO SHOOT", 500f, 56f, type(40f, 0xFFE8E4F0.toInt()))
            shell(c, p, s, Path().apply { moveTo(200f, 170f); lineTo(780f, 120f); lineTo(780f, 440f); lineTo(200f, 390f); close() }, 120f, 440f, silver, edge)
            p.color = edge; c.drawOval(730f, 110f, 850f, 450f, p); p.color = 0xFF20242E.toInt(); c.drawOval(752f, 140f, 836f, 420f, p)
            p.color = sky; c.drawRoundRect(280f, 158f, 330f, 400f, 14f, 14f, p); c.drawRoundRect(640f, 128f, 690f, 432f, 14f, 14f, p)
            shell(c, p, s, box(150f, 190f, 220f, 370f, 24f), 190f, 370f, sky, 0xFF0E4C74.toInt())
            s.color = 0xFF50586A.toInt(); s.strokeWidth = 26f; c.drawPath(Path().apply { moveTo(420f, 396f); quadTo(420f, 480f, 490f, 480f); quadTo(560f, 480f, 560f, 404f) }, s)
        },
    )
}

/** The travel board game's unit: two rows of four colours. The bottom row turns left and right, confirms and goes back; the top row is the turn's extras. */
private fun travelBoard(): HhSkin {
    val sky = 0xFF2E9BE0.toInt(); val edge = 0xFF0E4C74.toInt()
    val colours = intArrayOf(0xFFD8343A.toInt(), 0xFFF08A24.toInt(), 0xFF2A55C0.toInt(), 0xFF36A050.toInt())
    fun x(i: Int) = 158f + i * 228f
    fun top(i: Int, bit: Int) = Control(Kind.BUTTON, x(i), 320f, 46f, bw = 180f, bh = 92f, form = Form.PILL, color = colours[i], base = edge, bit = bit, face = "${i + 1}", faceSize = 50f)
    fun low(i: Int, bit: Int, f: String) = Control(Kind.BUTTON, x(i), 600f, 80f, bw = 190f, bh = 170f, form = Form.SOFT, color = colours[i], base = edge, bit = bit, face = f, faceSize = if (f.length > 1) 46f else 72f)
    return HhSkin(
        1000f, 860f, DARK, screen = RectF(), bezel = 0, bezelPad = 0f, menu = PointF(500f, 790f),
        controls = listOf(top(0, 2), top(1, 1), top(2, 0x40), top(3, 0x80), low(0, 4, "◀"), low(1, 8, "▶"), low(2, 0x20, "OK"), low(3, 0x10, "BACK")),
        drawBody = { c, p, s ->
            shell(c, p, s, box(24f, 40f, 976f, 840f, 100f), 40f, 840f, sky, edge)
            p.color = 0xFF1F7CBC.toInt(); c.drawRoundRect(48f, 246f, 952f, 440f, 50f, 50f, p); c.drawRoundRect(48f, 480f, 952f, 720f, 50f, 50f, p)
            // a trail of spaces across the top
            for (i in 0 until 9) { val cx = 140f + i * 90f; val cy = 130f + (if (i % 2 == 0) 0f else 22f); p.color = listOf(SNOW, 0xFFF4D03A.toInt(), 0xFFF29AB4.toInt())[i % 3]; c.drawCircle(cx, cy, 26f, p); s.color = edge; s.strokeWidth = 5f; c.drawCircle(cx, cy, 26f, s) }
            val t = type(26f); for ((i, n) in listOf("GADGETS", "ROULETTE", "MAP", "HINT").withIndex()) c.drawText(n, x(i), 410f, t)
        },
    )
}

// The page of both books: 11 x 5 squares. Each is a kana, on the letter page a letter, on the number page a number.
// "square kana reading letter/number", a row at a time from the left; the numbers are those of the core's touch squares.
private const val PAGE =
    "51,ゃ,ya,A 62,わ,wa,B 56,ら,ra,C 50,や,ya,D 44,ま,ma,E 38,は,ha,F 32,な,na,G 26,た,ta,H 20,さ,sa,I 14,か,ka,J 8,あ,a,K " +
    "53,ゅ,yu,L 63,を,wo,M 57,り,ri,N 37,゛,,O 45,み,mi,P 39,ひ,hi,Q 33,に,ni,R 27,ち,chi,S 21,し,shi,T 15,き,ki,U 9,い,i,V " +
    "61,ょ,yo,W 64,ん,n,X 58,る,ru,Y 52,ゆ,yu,Z 46,む,mu, 40,ふ,fu, 34,ぬ,nu, 28,つ,tsu, 22,す,su, 16,く,ku, 10,う,u, " +
    "31,っ,tsu,0 65,ー,,1 59,れ,re,2 43,゜,,3 47,め,me,4 41,へ,he,5 35,ね,ne,6 29,て,te,7 23,せ,se,8 17,け,ke,9 11,え,e,10 " +
    "55,,,11 60,ろ,ro,12 54,よ,yo,13 48,も,mo,14 42,ほ,ho,15 36,の,no,16 30,と,to,17 24,そ,so,18 18,こ,ko,19 12,お,o,20"

/** a keyboard types on the page: letters are the letter page's squares, digits the number page's */
internal fun bookKey(code: Int): Int {
    val t = when (code) {
        in KeyEvent.KEYCODE_A..KeyEvent.KEYCODE_Z -> ('A' + (code - KeyEvent.KEYCODE_A)).toString()
        in KeyEvent.KEYCODE_0..KeyEvent.KEYCODE_9 -> (code - KeyEvent.KEYCODE_0).toString()
        else -> return 0
    }
    return PAGE.split(' ').map { it.split(',') }.firstOrNull { it[3] == t }?.let { it[0].toInt() + 1 shl 24 } ?: 0
}

/** The two talking kana books: the page with its touch squares, and the controls below. The second has two drums and a cross instead of the lever. */
private fun kanaBook(drums: Boolean): HhSkin {
    val cover = if (drums) 0xFFD8342E.toInt() else 0xFF2E8CD8.toInt(); val edge = if (drums) 0xFF7A1410.toInt() else 0xFF0E4270.toInt(); val yellow = 0xFFF4C828.toInt(); val red = 0xFFE03A34.toInt()
    val tints = intArrayOf(0xFFFFD9DE.toInt(), 0xFFFFE7C2.toInt(), 0xFFFFF6B8.toInt(), 0xFFD9F2C4.toInt(), 0xFFCDE9FA.toInt())
    val rows = PAGE.split(' ').map { it.split(',') }.chunked(11)
    fun x(i: Int) = 86f + i * 82.8f
    fun y(j: Int) = 104f + j * 112f
    val keys = rows.flatMapIndexed { j, r -> r.mapIndexed { i, k -> Control(Kind.BUTTON, x(if (j == 4 && i > 0) i else i), y(j), 38f, bw = 80f, bh = 108f, form = Form.SQUARE, clear = true, bit = k[0].toInt() + 1 shl 24, code = true) } }
    fun page(cx: Float, cy: Float, w: Float, col: Int, square: Int, t: String, ink: Int = Color.WHITE) = Control(Kind.BUTTON, cx, cy, 34f, bw = w, bh = 74f, form = Form.PILL, color = col, bit = square + 1 shl 24, code = true, face = t, faceSize = 30f, faceColor = ink)
    val below = if (!drums) listOf(
        Control(Kind.STICK, 190f, 880f, 120f, color = red, base = edge, pad = Pad.BALL, eightWay = false, dirs = intArrayOf(0x20000, 0x40000, 0x10000, 0x8000)),
        page(440f, 760f, 200f, red, 4, "MENU"), page(690f, 760f, 260f, 0xFFB8DC22.toInt(), 2, "PICTURE", INK),
        round(560f, 880f, 70f, yellow, 0x4000, "BACK / SMALLER", edge, 25f), round(812f, 900f, 76f, red, 0x2000, "OK / BIGGER", edge, 25f),
    ) else listOf(
        page(348f, 744f, 180f, red, 4, "MENU"), page(560f, 744f, 220f, 0xFFF29A28.toInt(), 49, "PICTURE"),
        round(740f, 744f, 38f, 0xFF3A78E0.toInt(), 0x2000, "", edge), round(880f, 744f, 46f, red, 0x1000, "", edge),
        Control(Kind.BUTTON, 150f, 706f, 30f, bw = 66f, bh = 56f, form = Form.TRI_UP, color = yellow, bit = 4 shl 24, code = true), Control(Kind.BUTTON, 150f, 806f, 30f, bw = 66f, bh = 56f, form = Form.TRI_DOWN, color = yellow, bit = 7 shl 24, code = true),
        Control(Kind.BUTTON, 86f, 756f, 30f, bw = 56f, bh = 66f, form = Form.TRI_LEFT, color = yellow, bit = 20 shl 24, code = true), Control(Kind.BUTTON, 214f, 756f, 30f, bw = 56f, bh = 66f, form = Form.TRI_RIGHT, color = yellow, bit = 6 shl 24, code = true),
        // each drum: its skin, and its rim either side of it
        Control(Kind.BUTTON, 292f, 1010f, 130f, bw = 250f, bh = 250f, form = Form.PILL, clear = true, bit = 0x10000), Control(Kind.BUTTON, 708f, 1010f, 130f, bw = 250f, bh = 250f, form = Form.PILL, clear = true, bit = 0x20000),
        Control(Kind.BUTTON, 86f, 1010f, 60f, bw = 110f, bh = 270f, form = Form.PILL, clear = true, bit = 0x40000), Control(Kind.BUTTON, 914f, 1010f, 60f, bw = 110f, bh = 270f, form = Form.PILL, clear = true, bit = 0x80000),
    )
    val h = if (drums) 1200f else 1050f
    return HhSkin(
        1000f, h, DARK, screen = RectF(), bezel = 0, bezelPad = 0f, menu = if (drums) PointF(500f, 1150f) else PointF(380f, 1000f),
        controls = keys + below,
        drawBody = { c, p, s ->
            shell(c, p, s, box(10f, 10f, 990f, h - 10f, 50f), 10f, h - 10f, cover, edge)
            p.color = SNOW; c.drawRoundRect(36f, 34f, 964f, 626f, 22f, 22f, p)
            val kana = type(44f, INK); val small = type(18f, 0xFF60646E.toInt()); val latin = type(24f, 0xFFC02838.toInt()).apply { textAlign = Paint.Align.RIGHT }
            rows.forEachIndexed { j, r -> r.forEachIndexed { i, k ->
                val cx = x(i); val cy = y(j)
                p.color = tints[(i + j) % 5]; c.drawRoundRect(cx - 38f, cy - 52f, cx + 38f, cy + 52f, 10f, 10f, p)
                if (k[1].isNotEmpty()) c.drawText(k[1], cx, cy + 22f, kana)
                if (k[2].isNotEmpty()) c.drawText(k[2], cx, cy + 44f, small)
                if (k[3].isNotEmpty()) c.drawText(k[3], cx + 33f, cy - 28f, latin)
            } }
            if (drums) {
                c.drawText("back", 740f, 816f, type(22f)); c.drawText("OK", 880f, 824f, type(24f))
                for ((dx, tint) in listOf(292f to 0xFFD4F0FA.toInt(), 708f to 0xFFFBD6E4.toInt())) { p.color = 0x55000000; c.drawCircle(dx + 6f, 1022f, 178f, p); p.color = yellow; c.drawCircle(dx, 1010f, 176f, p); p.color = 0xFFC89A10.toInt(); c.drawCircle(dx, 1010f, 142f, p); p.color = SNOW; c.drawCircle(dx, 1010f, 134f, p); p.color = tint; c.drawCircle(dx, 1010f, 100f, p) }
                c.drawText("RIM", 86f, 890f, type(22f)); c.drawText("RIM", 914f, 890f, type(22f))
            } else { p.color = edge; c.drawCircle(190f, 880f, 142f, p) }
        },
    )
}

/** The head propeller: it flies the way it leans. */
private fun headPropeller(): HhSkin {
    val yellow = 0xFFF4C020.toInt(); val dark = 0xFF8A6404.toInt(); val pink = 0xFFF0709C.toInt(); val blue = 0xFF3A78E0.toInt()
    return HhSkin(
        1000f, 900f, DARK, screen = RectF(), bezel = 0, bezelPad = 0f, menu = PointF(500f, 840f),
        controls = listOf(
            Control(Kind.STICK, 250f, 620f, 170f, color = SNOW, base = 0xFF2A3040.toInt(), pad = Pad.KEYS, eightWay = true, dirs = intArrayOf(1 shl 24, 2 shl 24, 4 shl 24, 8 shl 24)),
            round(820f, 570f, 92f, pink, 0x40000, "GO ON (hold)", 0xFF17181C.toInt(), 28f), round(620f, 700f, 70f, blue, 0x8000, "BACK", 0xFF17181C.toInt(), 28f)),
        drawBody = { c, p, s ->
            for (g in listOf(-1f, 1f)) { val o = Path().apply { moveTo(500f, 120f); cubicTo(500f + g * 120f, 60f, 500f + g * 330f, 50f, 500f + g * 430f, 110f); cubicTo(500f + g * 330f, 180f, 500f + g * 120f, 180f, 500f, 140f); close() }; shell(c, p, s, o, 50f, 180f, yellow, dark) }
            p.color = dark; c.drawRoundRect(484f, 130f, 516f, 250f, 10f, 10f, p); p.color = yellow; c.drawCircle(500f, 130f, 30f, p)
            shell(c, p, s, Path().apply { moveTo(330f, 370f); cubicTo(330f, 200f, 670f, 200f, 670f, 370f); close() }, 230f, 370f, yellow, dark)
            c.drawText("LEAN", 250f, 850f, type(30f, 0xFFC8D0E4.toInt()))
        },
    )
}
