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
 * board game mat, talking books, head propeller and sports games that plug into the TV. Drawn after photos, except the
 * European microphone, the second ping pong game and the first fishing rod, and those from
 * the golf club on, which had none to go by yet. No makers' names, game logos or characters.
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
    "epo_epp", "epo_epps", "epo_epp2", "epo_epp3" -> pingPong(id)
    "epo_ebox" -> boxingGloves()
    "epo_esdx" -> ballAndBat(false)
    "epo_esht" -> ballAndBat(true)
    "epo_fish" -> fishingRod(0xFF2C6E3C.toInt())
    "epo_efdx" -> reelRod()
    "epo_es2j" -> soccerPads()
    "epo_golf" -> golfClub()
    "epo_guru" -> pedalUnit()
    "epo_hamd" -> shakers()
    "epo_kabj" -> cardKitchen()
    "epo_mail" -> mailComputer()
    "epo_mj" -> mahjongPad()
    "epo_mms", "epo_mmsp" -> stageMat(id == "epo_mmsp")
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

/** The six-sided unit three of these games share, about 440 x 380: a slide switch, four round keys, two more, a label and the camera's or receiver's eye below. */
private fun hexUnit(c: Canvas, p: Paint, s: Paint, x: Float, y: Float, body: Int, edge: Int, cross: Int, slide: Int, label: IntArray, seeThrough: Boolean) {
    p.color = if (seeThrough) 0xFFB9C4CC.toInt() else 0xFFE8E8E4.toInt(); c.drawOval(x - 70f, y + 130f, x + 70f, y + 235f, p)
    val o = Path().apply { moveTo(x - 130f, y - 190f); lineTo(x + 130f, y - 190f); quadTo(x + 160f, y - 190f, x + 172f, y - 160f); lineTo(x + 226f, y - 20f); quadTo(x + 232f, y, x + 222f, y + 20f); lineTo(x + 140f, y + 165f); quadTo(x + 126f, y + 190f, x + 100f, y + 190f); lineTo(x - 100f, y + 190f); quadTo(x - 126f, y + 190f, x - 140f, y + 165f); lineTo(x - 222f, y + 20f); quadTo(x - 232f, y, x - 226f, y - 20f); lineTo(x - 172f, y - 160f); quadTo(x - 160f, y - 190f, x - 130f, y - 190f); close() }
    shell(c, p, s, o, y - 190f, y + 190f, body, edge)
    if (seeThrough) { s.color = 0x2AFFFFFF; s.strokeWidth = 5f; c.drawRoundRect(x - 165f, y - 170f, x - 20f, y - 30f, 20f, 20f, s); c.drawCircle(x + 95f, y + 60f, 52f, s); c.drawLine(x - 175f, y + 40f, x - 90f, y + 150f, s) }
    s.color = 0x30000000; s.strokeWidth = 5f; c.drawPath(Path().apply { moveTo(x - 196f, y - 6f); lineTo(x - 116f, y + 150f); moveTo(x + 196f, y - 6f); lineTo(x + 116f, y + 150f) }, s)
    p.color = slide; c.drawRoundRect(x - 22f, y - 172f, x + 22f, y - 84f, 12f, 12f, p); s.color = 0x50000000; s.strokeWidth = 4f; c.drawLine(x - 22f, y - 128f, x + 22f, y - 128f, s)
    // the label, a plain sunburst
    val l = Path().apply { moveTo(x - 118f, y - 40f); lineTo(x + 118f, y - 40f); lineTo(x + 84f, y + 112f); lineTo(x - 84f, y + 112f); close() }
    c.save(); c.clipPath(l); c.drawColor(label[0]); p.color = label[1]
    for (i in 0 until 9) { val a = Math.toRadians(180.0 + i * 22.5); val b = Math.toRadians(180.0 + i * 22.5 + 11.0); c.drawPath(Path().apply { moveTo(x, y + 90f); lineTo(x + 400f * Math.cos(a).toFloat(), y + 90f + 400f * Math.sin(a).toFloat()); lineTo(x + 400f * Math.cos(b).toFloat(), y + 90f + 400f * Math.sin(b).toFloat()); close() }, p) }
    p.color = label[2]; c.drawOval(x - 150f, y + 74f, x + 150f, y + 220f, p); c.restore(); s.color = edge; s.strokeWidth = 4f; c.drawPath(l, s)
    p.color = 0xFF121216.toInt(); c.drawRoundRect(x - 52f, y + 150f, x + 52f, y + 186f, 10f, 10f, p); p.color = 0x40FFFFFF; c.drawRect(x - 40f, y + 156f, x + 20f, y + 162f, p)
    // where the round keys sit
    p.color = 0x24000000; c.drawCircle(x - 122f, y - 104f, 74f, p); c.drawCircle(x + 118f, y - 104f, 74f, p)
    if (cross != 0) for ((dx, dy) in listOf(0f to -38f, 0f to 38f, -38f to 0f, 38f to 0f)) { p.color = darker(cross); c.drawCircle(x - 122f + dx, y - 101f + dy, 19f, p); p.color = cross; c.drawCircle(x - 122f + dx, y - 104f + dy, 19f, p) }
}
private fun darker(c: Int) = Color.rgb(Color.red(c) * 7 / 10, Color.green(c) * 7 / 10, Color.blue(c) * 7 / 10)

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

/** The headset model's unit: a lilac disc with clear keys round its rim and the two digits in the middle, the headset's arm behind it. */
private fun headsetMic(): HhSkin {
    val lilac = 0xFFC9B6D6.toInt(); val pearl = 0xFFE6DCEA.toInt(); val ink = 0xFF6A5C78.toInt()
    fun lens(x: Float, y: Float, w: Float, h: Float, tilt: Float, col: Int, bit: Int) = Control(Kind.BUTTON, x, y, h / 2, bw = w, bh = h, form = Form.OVAL, tilt = tilt, color = col, bit = bit)
    fun half(x: Float, y: Float, bit: Int, w: Float = 110f, h: Float = 110f) = Control(Kind.BUTTON, x, y, 50f, bw = w, bh = h, form = Form.OVAL, clear = true, bit = bit)
    return HhSkin(
        1000f, 1060f, DARK, screen = RectF(), bezel = 0, bezelPad = 0f, menu = PointF(925f, 1010f),
        controls = listOf(
            lens(290f, 216f, 150f, 92f, -38f, 0xFFB01E90.toInt(), 1), lens(500f, 146f, 160f, 92f, 0f, 0xFF9A1A84.toInt(), 2), lens(710f, 216f, 150f, 92f, 38f, 0xFFC4204C.toInt(), 0x200),
            lens(186f, 530f, 106f, 330f, 0f, 0xFF58A83C.toInt(), 0x100),
            half(814f, 446f, 8, 110f, 150f), half(814f, 614f, 4, 110f, 150f),
            half(300f, 800f, 0x10), half(392f, 866f, 0x20), half(608f, 866f, 0x40), half(700f, 800f, 0x80)),
        leds = listOf(digit(0, 466f, 560f, 74f), digit(1, 530f, 560f, 74f)),
        drawBody = { c, p, s ->
            // the arm of the headset behind the disc
            p.color = pearl; c.drawPath(Path().apply { moveTo(560f, 20f); lineTo(880f, 20f); quadTo(920f, 60f, 900f, 130f); lineTo(780f, 190f); close() }, p)
            shell(c, p, s, Path().apply { addCircle(500f, 530f, 470f, Path.Direction.CW) }, 60f, 1000f, pearl, 0xFFA899B4.toInt())
            p.color = lilac; c.drawCircle(500f, 530f, 420f, p); s.color = 0xFFF4EEF6.toInt(); s.strokeWidth = 6f; c.drawCircle(500f, 530f, 420f, s)
            // the arch over the digits, with two round knobs
            p.color = 0xFFD9CAE2.toInt(); c.drawCircle(384f, 380f, 44f, p); c.drawCircle(616f, 380f, 44f, p); c.drawPath(Path().apply { moveTo(350f, 690f); lineTo(372f, 470f); quadTo(392f, 340f, 500f, 336f); quadTo(608f, 340f, 628f, 470f); lineTo(650f, 690f); close() }, p)
            s.color = 0xFFAE9ABC.toInt(); s.strokeWidth = 5f; c.drawPath(Path().apply { moveTo(372f, 640f); lineTo(384f, 480f); quadTo(400f, 366f, 500f, 362f); quadTo(600f, 366f, 616f, 480f); lineTo(628f, 640f) }, s)
            p.color = 0xFF2A2C2E.toInt(); c.drawRoundRect(418f, 508f, 582f, 612f, 8f, 8f, p)
            // the lenses with two ends
            p.color = 0xFF0E5866.toInt(); c.drawOval(758f, 372f, 870f, 704f, p); p.color = 0xFF2A93A4.toInt(); c.drawOval(762f, 366f, 866f, 696f, p); s.color = 0x60FFFFFF; s.strokeWidth = 4f; c.drawLine(766f, 531f, 862f, 531f, s)
            for ((g, col) in listOf(-1f to 0xFFC02250.toInt(), 1f to 0xFFA02090.toInt())) { c.save(); c.rotate(-g * 36f, 500f + g * 154f, 833f); p.color = darker(col); c.drawOval(500f + g * 154f - 132f, 788f, 500f + g * 154f + 132f, 884f, p); p.color = col; c.drawOval(500f + g * 154f - 130f, 784f, 500f + g * 154f + 130f, 876f, p); c.restore() }
            val w = type(48f); c.drawText("▲", 814f, 470f, w); c.drawText("▼", 814f, 630f, w); c.drawText("−", 300f, 816f, w); c.drawText("+", 392f, 882f, w); c.drawText("−", 608f, 882f, w); c.drawText("+", 700f, 816f, w)
            val t = type(30f, ink); c.drawText("Echo", 330f, 312f, t); c.drawText("Effects", 500f, 238f, t); c.drawText("Cancel", 670f, 312f, t); c.drawText("Volume", 372f, 756f, t); c.drawText("Tempo", 628f, 756f, t)
            c.save(); c.rotate(-90f, 274f, 530f); c.drawText("Start", 274f, 530f, t); c.restore(); c.save(); c.rotate(90f, 726f, 530f); c.drawText("Select / Key", 726f, 530f, t); c.restore()
        },
    )
}

/** The two-ended maze game: a black case, a black panel with four blue arrow keys and one more at each end, and the blue middle with the window and three red slides. */
private fun mazeTube(): HhSkin {
    val blue = 0xFF1482C4.toInt(); val key = 0xFF1E78B8.toInt(); val black = 0xFF16171A.toInt(); val case = 0xFF22262E.toInt(); val red = 0xFFE8382A.toInt()
    fun four(x: Float, y: Float, shift: Int) = Control(Kind.STICK, x, y, 138f, color = key, base = 0xFF0C0D10.toInt(), pad = Pad.KEYS, eightWay = false, stickShift = shift)
    fun end(x: Float, y: Float, bit: Int) = Control(Kind.BUTTON, x, y, 40f, bw = 190f, bh = 96f, form = Form.SOFT, color = key, bit = bit)
    fun slide(y: Float, option: Int, n: String, vararg w: String) = Control(Kind.SWITCH, 118f, y, 24f, color = red, option = option, positions = w.toList(), label = n, labelAbove = true, labelSize = 21f, labelColor = Color.WHITE)
    return HhSkin(
        1000f, 1960f, 0xFF7C5A34.toInt(), screen = RectF(276f, 470f, 724f, 1430f), bezel = 0, bezelPad = 0f, menu = PointF(882f, 1420f),
        controls = listOf(four(330f, 1728f, 0), four(500f, 214f, 12), end(740f, 1740f, 0x10), end(810f, 210f, 0x20), slide(700f, 0, "PLAYERS", "1", "2", "DEMO"), slide(1000f, 1, "SKILL", "1", "2")),
        drawBody = { c, p, s ->
            shell(c, p, s, box(20f, 20f, 980f, 1940f, 40f), 20f, 1940f, case, 0xFF0A0B0E.toInt())
            p.color = 0xFF14161B.toInt(); c.drawRect(20f, 396f, 980f, 412f, p); c.drawRect(20f, 1508f, 980f, 1524f, p)
            for ((t, b) in listOf(56f to 372f, 1550f to 1904f)) { p.color = black; c.drawRoundRect(54f, t, 946f, b, 18f, 18f, p); s.color = 0xFFC8CCD2.toInt(); s.strokeWidth = 7f; c.drawRoundRect(54f, t, 946f, b, 18f, 18f, s) }
            p.color = blue; c.drawRoundRect(36f, 424f, 964f, 1496f, 26f, 26f, p); p.color = 0xFF08060A.toInt(); c.drawRoundRect(236f, 440f, 764f, 1480f, 20f, 20f, p); s.color = SNOW; s.strokeWidth = 8f; c.drawRoundRect(254f, 456f, 746f, 1464f, 18f, 18f, s)
            val t = type(24f); c.drawText("SKILL", 740f, 1674f, t); c.drawText("ONE PLAYER", 740f, 1826f, t); c.drawText("DEMO", 810f, 144f, t); c.drawText("TWO PLAYER", 810f, 296f, t); c.drawText("GHOSTS", 220f, 218f, t)
            // a round eye like the case's badge, without the name
            p.color = 0xFF101418.toInt(); c.drawCircle(864f, 520f, 46f, p); p.color = blue; c.drawCircle(864f, 520f, 40f, p); p.color = SNOW; c.drawCircle(864f, 520f, 28f, p); p.color = 0xFFE07048.toInt(); c.drawCircle(864f, 520f, 12f, p)
        },
    )
}

/** The bowling set: the cream unit with its grey and orange keys, and the clear orange ball with its finger holes and strap. */
private fun rollingBall(): HhSkin {
    val cream = 0xFFEFE8D0.toInt(); val edge = 0xFFB4AB8C.toInt(); val grey = 0xFF9A9CA2.toInt(); val orange = 0xFFF26A1E.toInt()
    return HhSkin(
        1000f, 1000f, DARK, screen = RectF(), bezel = 0, bezelPad = 0f, menu = PointF(500f, 950f),
        controls = listOf(
            Control(Kind.STICK, 170f, 175f, 128f, color = grey, base = edge, pad = Pad.KEYS, eightWay = false, dirs = intArrayOf(4, 8, 0x20, 0x10)),
            round(780f, 230f, 62f, orange, 1, "OK", edge), round(910f, 120f, 54f, grey, 2, "BACK", edge, 26f),
            pill(840f, 620f, 250f, 100f, grey, 0x10000, "GENTLE", 38f), pill(840f, 750f, 250f, 100f, orange, 0x20000, "HARD", 38f)),
        drawBody = { c, p, s ->
            hexUnit(c, p, s, 500f, 215f, cream, edge, 0, orange, intArrayOf(0xFFF6A43A.toInt(), 0xFFFBE9C4.toInt(), 0xFF5AA03C.toInt()), false)
            // the ball
            s.color = 0xFF15161A.toInt(); s.strokeWidth = 12f; c.drawPath(Path().apply { moveTo(520f, 860f); cubicTo(640f, 960f, 690f, 900f, 660f, 800f); cubicTo(640f, 700f, 690f, 600f, 660f, 540f) }, s); p.color = 0xFF15161A.toInt(); c.drawCircle(662f, 700f, 17f, p)
            shell(c, p, s, Path().apply { addCircle(370f, 700f, 230f, Path.Direction.CW) }, 470f, 930f, 0xFFF4600E.toInt(), 0xFFB83E04.toInt())
            p.color = 0x30FFD080; c.drawOval(190f, 520f, 470f, 700f, p); s.color = 0x38FFFFFF; s.strokeWidth = 4f; c.drawCircle(370f, 700f, 176f, s)
            p.color = 0xFFC94406.toInt(); c.drawCircle(320f, 636f, 44f, p); c.drawCircle(444f, 612f, 42f, p); c.drawCircle(436f, 842f, 52f, p); c.drawPath(Path().apply { moveTo(300f, 750f); cubicTo(300f, 690f, 350f, 710f, 400f, 696f); cubicTo(470f, 670f, 520f, 660f, 516f, 720f); cubicTo(510f, 790f, 440f, 756f, 400f, 776f); cubicTo(340f, 806f, 300f, 800f, 300f, 750f); close() }, p)
            p.color = 0x40FFFFFF; c.drawOval(296f, 616f, 334f, 638f, p); c.drawOval(420f, 592f, 456f, 612f, p)
            c.drawText("THROW", 840f, 540f, type(30f, 0xFFC8D0E4.toInt())); c.drawText("or slide a finger on the TV to aim and flick it up to throw", 500f, 472f, type(27f, 0xFF98A2BC.toInt()))
        },
    )
}

/** The orange hammer, the black and red grip for player 2, and the clear red unit, whose blue key is the only one the game reads. */
private fun toyHammer(): HhSkin {
    val orange = 0xFFE0681C.toInt(); val deep = 0xFF9A3E08.toInt(); val red = 0xFFB01A34.toInt(); val violet = 0xFF46307E.toInt(); val sky = 0xFF58B8E4.toInt()
    return HhSkin(
        1000f, 1120f, DARK, screen = RectF(), bezel = 0, bezelPad = 0f, menu = PointF(500f, 1070f),
        controls = listOf(
            round(355f, 128f, 40f, sky, 1, "", 0xFF6A0E20.toInt()), pill(545f, 70f, 160f, 76f, sky, 1, "START", 32f),
            round(190f, 790f, 118f, orange, 0x10000, "SWING", deep, 34f), round(410f, 920f, 78f, 0xFFF0C030.toInt(), 0x40000, "GUARD", deep, 30f),
            round(830f, 790f, 92f, 0xFF2C2E36.toInt(), 0x20000, "PUNCH", red, 30f), round(640f, 920f, 66f, 0xFFF0C030.toInt(), 0x80000, "GUARD", red, 28f)),
        drawBody = { c, p, s ->
            hexUnit(c, p, s, 250f, 235f, red, 0xFF6A0E20.toInt(), violet, sky, intArrayOf(0xFFF0B050.toInt(), 0xFFF8E0A0.toInt(), 0xFFD8602C.toInt()), true)
            p.color = violet; c.drawCircle(400f, 100f, 21f, p)
            // the hammer
            c.save(); c.rotate(-32f, 560f, 520f)
            s.color = 0xFFE8D860.toInt(); s.strokeWidth = 12f; c.drawPath(Path().apply { moveTo(256f, 520f); cubicTo(150f, 560f, 150f, 420f, 270f, 440f) }, s)
            shell(c, p, s, box(250f, 484f, 610f, 566f, 34f), 484f, 566f, orange, deep); shell(c, p, s, box(276f, 470f, 316f, 580f, 14f), 470f, 580f, orange, deep); shell(c, p, s, box(560f, 474f, 630f, 576f, 22f), 474f, 576f, orange, deep)
            p.color = 0xFFF0A0A0.toInt(); c.drawRoundRect(520f, 474f, 550f, 490f, 6f, 6f, p)
            shell(c, p, s, box(780f, 480f, 850f, 570f, 34f), 480f, 570f, orange, deep)
            shell(c, p, s, Path().apply { moveTo(630f, 340f); quadTo(715f, 320f, 800f, 340f); quadTo(836f, 520f, 800f, 706f); quadTo(715f, 726f, 630f, 706f); quadTo(594f, 520f, 630f, 340f); close() }, 330f, 716f, orange, deep)
            c.restore()
            // the grip with its band
            c.save(); c.rotate(24f, 790f, 190f)
            shell(c, p, s, box(640f, 190f, 930f, 280f, 34f), 190f, 280f, 0xFFB4202C.toInt(), 0xFF5A0C14.toInt()); s.color = 0xFFE8C040.toInt(); s.strokeWidth = 9f; c.drawArc(690f, 214f, 760f, 262f, 0f, 360f, false, s); c.drawArc(744f, 214f, 814f, 262f, 0f, 360f, false, s)
            shell(c, p, s, Path().apply { moveTo(650f, 110f); lineTo(920f, 110f); quadTo(956f, 110f, 956f, 150f); quadTo(956f, 206f, 920f, 206f); quadTo(890f, 190f, 860f, 206f); quadTo(826f, 190f, 790f, 206f); quadTo(756f, 190f, 720f, 206f); lineTo(650f, 206f); quadTo(624f, 200f, 624f, 158f); quadTo(624f, 112f, 650f, 110f); close() }, 110f, 206f, 0xFF26282E.toInt(), 0xFF0A0B0E.toInt())
            c.restore()
            c.drawText("PLAYER 1", 100f, 630f, type(26f, 0xFFC8D0E4.toInt())); c.drawText("PLAYER 2", 830f, 660f, type(26f, 0xFFC8D0E4.toInt()))
        },
    )
}

/** The air cannon: a dark metallic tube cut open at the back, over a grip with a ribbed blue trigger. Aiming is done on the TV. */
private fun airCannon(): HhSkin {
    val metal = 0xFF5C5E60.toInt(); val edge = 0xFF2C2E30.toInt(); val blue = 0xFF1454B8.toInt()
    return HhSkin(
        1000f, 900f, DARK, screen = RectF(), bezel = 0, bezelPad = 0f, menu = PointF(500f, 850f),
        controls = listOf(Control(Kind.BUTTON, 702f, 556f, 90f, bw = 190f, bh = 270f, form = Form.SOFT, tilt = -10f, clear = true, bit = 1), pill(270f, 650f, 380f, 130f, 0xFFE8483A.toInt(), 0x10000, "SHOUT!", 52f)),
        drawBody = { c, p, s ->
            c.drawText("TAP THE TV TO SHOOT", 500f, 52f, type(40f, 0xFFE8E4F0.toInt()))
            // the grip
            val grip = Path().apply { moveTo(600f, 350f); lineTo(800f, 330f); quadTo(820f, 420f, 850f, 560f); lineTo(880f, 700f); quadTo(884f, 740f, 846f, 748f); lineTo(690f, 782f); quadTo(646f, 788f, 636f, 750f); quadTo(640f, 716f, 618f, 690f); quadTo(622f, 650f, 598f, 624f); quadTo(604f, 584f, 584f, 556f); quadTo(592f, 510f, 572f, 480f); close() }
            shell(c, p, s, grip, 330f, 786f, metal, edge)
            c.save(); c.rotate(-10f, 702f, 556f); p.color = 0xFF0A2C68.toInt(); c.drawRoundRect(614f, 428f, 790f, 688f, 20f, 20f, p); p.color = blue; for (i in 0 until 10) c.drawRoundRect(618f, 432f + i * 25.4f, 786f, 452f + i * 25.4f, 5f, 5f, p); c.restore()
            // the tube, its side cut away towards the back
            p.color = 0xFF141517.toInt(); c.drawRoundRect(420f, 110f, 850f, 470f, 20f, 20f, p);
            val tube = Path().apply { moveTo(120f, 96f); lineTo(850f, 96f); lineTo(850f, 160f); cubicTo(690f, 170f, 560f, 250f, 530f, 340f); quadTo(516f, 420f, 440f, 476f); lineTo(120f, 476f); quadTo(70f, 286f, 120f, 96f); close() }
            c.save(); c.translate(8f, 14f); p.color = 0x55000000; c.drawPath(tube, p); c.restore(); p.color = Color.BLACK; p.shader = LinearGradient(0f, 96f, 0f, 476f, intArrayOf(0xFF4A4C4E.toInt(), 0xFF8E9092.toInt(), 0xFF5C5E60.toInt(), 0xFF3A3C3E.toInt()), null, Shader.TileMode.CLAMP); c.drawPath(tube, p); p.shader = null; s.color = edge; s.strokeWidth = 6f; c.drawPath(tube, s)
            p.color = 0xFF6E7072.toInt(); c.drawOval(84f, 96f, 156f, 476f, p); p.color = 0xFF1A1B1D.toInt(); c.drawOval(94f, 116f, 146f, 456f, p)
            // a blank badge
            p.color = SNOW; c.drawOval(560f, 116f, 790f, 156f, p); s.color = blue; s.strokeWidth = 7f; c.drawOval(560f, 116f, 790f, 156f, s)
            p.color = 0xFF9A9CA0.toInt(); c.drawRoundRect(780f, 74f, 846f, 98f, 6f, 6f, p); p.color = metal; c.drawRoundRect(240f, 74f, 330f, 98f, 8f, 8f, p)
            c.drawText("TRIGGER", 740f, 836f, type(28f, 0xFFC8D0E4.toInt()))
        },
    )
}

/** The travel game's mat: four coloured panels hemmed in blue, each with a numbered half and a big half, and the round unit clipped to its top. */
private fun travelBoard(): HhSkin {
    val hem = 0xFF2468C0.toInt(); val teal = 0xFF52C4D8.toInt()
    val colours = intArrayOf(0xFFD02A36.toInt(), 0xFFF07A2A.toInt(), 0xFF5CC0DC.toInt(), 0xFF2E9A4C.toInt())
    val left = floatArrayOf(48f, 252f, 548f, 752f)
    fun top(i: Int, bit: Int) = Control(Kind.BUTTON, left[i] + 100f, 366f, 80f, bw = 192f, bh = 170f, form = Form.SQUARE, clear = true, bit = bit)
    fun low(i: Int, bit: Int) = Control(Kind.BUTTON, left[i] + 100f, 580f, 100f, bw = 192f, bh = 236f, form = Form.SQUARE, clear = true, bit = bit)
    return HhSkin(
        1000f, 820f, DARK, screen = RectF(), bezel = 0, bezelPad = 0f, menu = PointF(500f, 776f),
        controls = listOf(top(0, 2), top(1, 1), top(2, 0x40), top(3, 0x80), low(0, 4), low(1, 8), low(2, 0x20), low(3, 0x10)),
        drawBody = { c, p, s ->
            p.color = 0x55000000; c.drawRoundRect(22f, 262f, 994f, 736f, 40f, 40f, p); p.color = hem; c.drawRoundRect(14f, 248f, 986f, 722f, 40f, 40f, p)
            c.save(); c.clipPath(box(34f, 268f, 966f, 702f, 24f)); p.color = SNOW; c.drawRect(34f, 268f, 966f, 702f, p)
            // the middle: a burst of stripes
            for (i in 0 until 12) { p.color = if (i % 2 == 0) 0xFFE8423A.toInt() else 0xFFF8E8D0.toInt(); val a = Math.toRadians(i * 30.0); val b = Math.toRadians(i * 30.0 + 30.0); c.save(); c.clipRect(452f, 268f, 548f, 702f); c.drawPath(Path().apply { moveTo(500f, 500f); lineTo(500f + 400f * Math.cos(a).toFloat(), 500f + 400f * Math.sin(a).toFloat()); lineTo(500f + 400f * Math.cos(b).toFloat(), 500f + 400f * Math.sin(b).toFloat()); close() }, p); c.restore() }
            for (i in 0..3) {
                val l = left[i]; val col = colours[i]
                p.color = col; c.drawRect(l, 268f, l + 200f, 702f, p); p.color = 0x20FFFFFF; for (k in 0..3) c.drawCircle(l + 30f + k * 48f, 470f + (k % 2) * 14f, 13f, p)
                p.color = 0x30FFFFFF; c.drawRoundRect(l + 8f, 284f, l + 192f, 446f, 14f, 14f, p)
                s.color = SNOW; s.strokeWidth = 6f; c.drawRoundRect(l + 12f, 500f, l + 188f, 688f, 14f, 14f, s)
                c.drawText("${i + 1}", l + 100f, 386f, type(104f)); c.drawText(listOf("GADGETS", "ROULETTE", "MAP", "HINT")[i], l + 100f, 430f, type(27f))
                c.drawText(listOf("◀", "▶", "OK", "BACK")[i], l + 100f, if (i < 2) 628f else 612f, type(if (i < 2) 96f else 56f))
            }
            c.restore()
            // the unit
            s.color = 0xFF101114.toInt(); s.strokeWidth = 14f; c.drawPath(Path().apply { moveTo(560f, 40f); cubicTo(620f, -30f, 760f, 60f, 900f, -10f) }, s)
            shell(c, p, s, Path().apply { addCircle(500f, 150f, 134f, Path.Direction.CW) }, 16f, 284f, teal, 0xFF1E7C90.toInt()); p.color = SNOW; c.drawCircle(500f, 146f, 104f, p); p.color = 0xFFF2A0B0.toInt(); c.drawRoundRect(462f, 82f, 538f, 200f, 8f, 8f, p); p.color = 0xFFC85A70.toInt(); c.drawCircle(524f, 146f, 7f, p)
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
    "49,,, 55,,,11 60,ろ,ro,12 54,よ,yo,13 48,も,mo,14 42,ほ,ho,15 36,の,no,16 30,と,to,17 24,そ,so,18 18,こ,ko,19 12,お,o,20"

/** a keyboard types on the page: letters are the letter page's squares, digits the number page's */
internal fun bookKey(code: Int): Int {
    val t = when (code) {
        in KeyEvent.KEYCODE_A..KeyEvent.KEYCODE_Z -> ('A' + (code - KeyEvent.KEYCODE_A)).toString()
        in KeyEvent.KEYCODE_0..KeyEvent.KEYCODE_9 -> (code - KeyEvent.KEYCODE_0).toString()
        else -> return 0
    }
    return PAGE.split(' ').map { it.split(',') }.firstOrNull { it[3] == t }?.let { it[0].toInt() + 1 shl 24 } ?: 0
}

/**
 * The two talking kana books: a page of squares under a carrying handle. The first is white and blue, with a red lever, a
 * wheel and three round keys; the second light blue, with a drum at either side, a yellow cross and two keys.
 */
private fun kanaBook(drums: Boolean): HhSkin {
    val case = if (drums) 0xFF2A9CDC.toInt() else 0xFFF0F1F6.toInt(); val edge = if (drums) 0xFF0E5C8C.toInt() else 0xFFA8ACBC.toInt(); val yellow = 0xFFF2CC1C.toInt(); val red = 0xFFDC2C34.toInt(); val navy = 0xFF24409A.toInt()
    val cols = if (drums) intArrayOf(0xFFE87A28.toInt(), 0xFF2A3646.toInt(), 0xFFE878B4.toInt(), 0xFF7A56C0.toInt(), 0xFF2A62C8.toInt(), 0xFF3AA4E0.toInt(), 0xFF1E9450.toInt(), 0xFF6CB83A.toInt(), 0xFF8E8430.toInt(), 0xFFF08A2A.toInt(), 0xFFDC3040.toInt())
        else intArrayOf(0xFF8C8AA4.toInt(), 0xFFD85868.toInt(), 0xFFE06C9C.toInt(), 0xFFB060B0.toInt(), 0xFF7C7CC8.toInt(), 0xFF6CA8DC.toInt(), 0xFF2EA48C.toInt(), 0xFF5CBC5C.toInt(), 0xFFA08C3C.toInt(), 0xFFF0A048.toInt(), 0xFFDC4058.toInt())
    val rows = PAGE.split(' ').map { it.split(',') }.chunked(11)
    fun x(i: Int) = 98f + i * 80.4f
    fun y(j: Int) = 180f + j * 106f
    val keys = rows.flatMapIndexed { j, r -> r.mapIndexed { i, k -> Control(Kind.BUTTON, x(i), y(j), 38f, bw = 78f, bh = 103f, form = Form.SQUARE, clear = true, bit = k[0].toInt() + 1 shl 24, code = true) } }
    fun strip(cx: Float, cy: Float, w: Float, col: Int, square: Int, t: String, ink: Int = Color.WHITE) = Control(Kind.BUTTON, cx, cy, 32f, bw = w, bh = 66f, form = Form.PILL, color = col, bit = square + 1 shl 24, code = true, face = t, faceSize = 27f, faceColor = ink)
    fun turn(cx: Float, bit: Int) = Control(Kind.BUTTON, cx, 900f, 60f, bw = 130f, bh = 200f, form = Form.PILL, clear = true, bit = bit)
    fun dot(cx: Float, cy: Float, square: Int) = Control(Kind.BUTTON, cx, cy, 30f, color = yellow, base = 0xFFD8D8DC.toInt(), bit = square + 1 shl 24, code = true)
    val below = if (!drums) listOf(
        strip(134f, 718f, 170f, 0xFFF0A020.toInt(), 0, "WRITE"), strip(316f, 718f, 170f, 0xFF9CCC2C.toInt(), 2, "PICTURE"), strip(504f, 718f, 184f, 0xFF4A9CD8.toInt(), 4, "MENU"), strip(690f, 718f, 166f, 0xFFF2B830.toInt(), 7, "HINT"), strip(870f, 718f, 172f, red, 13, "ACTION"),
        Control(Kind.STICK, 128f, 908f, 86f, color = red, base = 0xFF182C70.toInt(), pad = Pad.BALL, knob = 0.6f, eightWay = false, dirs = intArrayOf(0x20000, 0x40000, 0, 0)),
        turn(312f, 0x10000), turn(608f, 0x8000),
        round(748f, 960f, 52f, yellow, 0x4000, "BACK", 0xFF182C70.toInt(), 25f), round(882f, 920f, 62f, red, 0x2000, "OK", 0xFF182C70.toInt(), 27f),
    ) else listOf(
        strip(500f, 722f, 170f, 0xFF1E8A48.toInt(), 7, "HINT"), strip(500f, 804f, 200f, red, 4, "MENU"),
        dot(500f, 950f, 3), dot(500f, 1062f, 6), dot(444f, 1006f, 19), dot(556f, 1006f, 5),
        round(392f, 1120f, 38f, 0xFF1C3488.toInt(), 0x2000, "BACK", 0xFFC8CCD4.toInt(), 23f, INK), round(608f, 1120f, 38f, red, 0x1000, "OK", 0xFFC8CCD4.toInt(), 23f, INK),
        // each drum: its skin, then what is left of its rim
        Control(Kind.BUTTON, 200f, 930f, 90f, bit = 0x10000, clear = true), Control(Kind.BUTTON, 800f, 930f, 90f, bit = 0x20000, clear = true),
        Control(Kind.BUTTON, 200f, 930f, 118f, bit = 0x40000, clear = true), Control(Kind.BUTTON, 800f, 930f, 118f, bit = 0x80000, clear = true),
    )
    val h = if (drums) 1230f else 1120f
    return HhSkin(
        1000f, h, DARK, screen = RectF(), bezel = 0, bezelPad = 0f, menu = if (drums) PointF(500f, 1190f) else PointF(680f, 1068f),
        controls = keys + below,
        drawBody = { c, p, s ->
            // the handle
            s.color = 0x55000000; s.strokeWidth = 44f; c.drawArc(240f, 24f, 776f, 260f, 180f, 180f, false, s); s.color = edge; s.strokeWidth = 46f; c.drawArc(232f, 32f, 768f, 268f, 180f, 180f, false, s); s.color = case; s.strokeWidth = 36f; c.drawArc(232f, 32f, 768f, 268f, 180f, 180f, false, s)
            shell(c, p, s, box(14f, 84f, 986f, h - 12f, 90f), 84f, h - 12f, case, edge)
            if (!drums) { p.color = navy; c.drawPath(Path().apply { moveTo(17f, 772f); quadTo(500f, 800f, 983f, 772f); lineTo(983f, h - 100f); quadTo(980f, h - 15f, 896f, h - 15f); lineTo(104f, h - 15f); quadTo(20f, h - 15f, 17f, h - 100f); close() }, p) }
            else { p.color = SNOW; c.drawPath(Path().apply { moveTo(330f, 860f); lineTo(670f, 860f); lineTo(760f, h - 15f); lineTo(240f, h - 15f); close() }, p) }
            p.color = if (drums) SNOW else 0xFFD8D4EC.toInt(); c.drawRoundRect(44f, 112f, 956f, if (drums) 850f else 760f, 24f, 24f, p)
            if (!drums) { p.color = 0xFF3C2C80.toInt(); c.drawRoundRect(50f, 118f, 950f, 666f, 14f, 14f, p) }
            val kana = type(42f); val latin = type(21f, INK); val say = type(16f, 0xFF60646E.toInt())
            rows.forEachIndexed { j, r -> r.forEachIndexed { i, k ->
                val cx = x(i); val cy = y(j)
                p.color = 0x30000000; c.drawRoundRect(cx - 37f, cy - 47f, cx + 39f, cy + 51f, 9f, 9f, p); p.color = Color.WHITE; c.drawRoundRect(cx - 38f, cy - 50f, cx + 38f, cy + 48f, 9f, 9f, p)
                if (k[1].isNotEmpty()) { p.color = cols[i]; c.drawRoundRect(cx - 34f, cy - 46f, cx + 34f, cy + 14f, 7f, 7f, p); c.drawText(k[1], cx, cy, kana) }
                else { p.color = red; if (drums) { s.color = red; s.strokeWidth = 7f; if (i == 1) c.drawRect(cx - 18f, cy - 34f, cx + 18f, cy + 2f, s) else c.drawText("★", cx, cy + 2f, type(50f, red)) } else { c.drawCircle(cx, cy - 16f, 30f, p); c.drawText(if (i == 0) "◀" else "▶", cx, cy - 4f, type(30f)) } }
                if (k[3].isNotEmpty()) c.drawText(k[3], cx - 18f, cy + 38f, latin)
                if (k[2].isNotEmpty()) c.drawText(k[2], cx + 16f, cy + 37f, say)
            } }
            if (drums) {
                for ((dx, tint) in listOf(200f to 0xFF6CC8E4.toInt(), 800f to 0xFFE0A4DC.toInt())) {
                    p.color = 0x55000000; c.drawCircle(dx + 8f, 944f, 186f, p); p.color = 0xFFF0A030.toInt(); c.drawCircle(dx, 924f, 186f, p); p.color = 0xFFEFE2C4.toInt(); c.drawCircle(dx, 932f, 182f, p)
                    p.color = 0xFF3A3020.toInt(); for (q in 0 until 24) { val a = Math.toRadians(q * 15.0); c.drawCircle(dx + 168f * Math.cos(a).toFloat(), 932f + 168f * Math.sin(a).toFloat(), 4f, p) }
                    s.color = 0xFFC8B68C.toInt(); s.strokeWidth = 5f; c.drawCircle(dx, 930f, 146f, s); p.color = 0xFFF6EACC.toInt(); c.drawCircle(dx, 930f, 143f, p); s.color = tint; s.strokeWidth = 12f; c.drawCircle(dx, 930f, 92f, s); c.drawCircle(dx, 930f, 46f, s)
                }
                p.color = 0xFFE4E4E8.toInt(); c.drawCircle(500f, 1006f, 104f, p)
            } else {
                p.color = 0xFF182C70.toInt(); c.drawCircle(128f, 930f, 74f, p)
                // the wheel: grey, open at the top, with yellow grips
                s.strokeCap = Paint.Cap.ROUND
                val w = Path().apply { moveTo(312f, 850f); cubicTo(306f, 1040f, 400f, 1048f, 460f, 1048f); cubicTo(520f, 1048f, 614f, 1040f, 608f, 850f) }
                c.save(); c.translate(8f, 14f); s.color = 0x55000000; s.strokeWidth = 74f; c.drawPath(w, s); c.restore(); s.color = 0xFF9A9CA0.toInt(); s.strokeWidth = 72f; c.drawPath(w, s)
                s.color = yellow; for (gx in listOf(312f, 608f)) c.drawLine(gx, 848f, gx, 912f, s)
                s.strokeCap = Paint.Cap.BUTT
                p.color = 0xFF9A9CA0.toInt(); c.drawCircle(460f, 960f, 84f, p); p.color = 0xFF4CA8DC.toInt(); c.drawCircle(460f, 956f, 66f, p); p.color = SNOW; c.drawCircle(460f, 966f, 48f, p)
                c.drawText("◀", 312f, 896f, type(44f, 0xFF7A6408.toInt())); c.drawText("▶", 608f, 896f, type(44f, 0xFF7A6408.toInt()))
            }
        },
    )
}

/** The head propeller on its headband, and the clear blue unit: the four white keys choose, red goes on, white goes back. */
private fun headPropeller(): HhSkin {
    val yellow = 0xFFF4D81C.toInt(); val dark = 0xFFA88C04.toInt(); val blue = 0xFF1C2CA8.toInt(); val strap = 0xFF1E4C9C.toInt(); val red = 0xFFDC2430.toInt()
    return HhSkin(
        1000f, 1130f, DARK, screen = RectF(), bezel = 0, bezelPad = 0f, menu = PointF(500f, 1084f),
        controls = listOf(
            Control(Kind.STICK, 220f, 880f, 160f, color = yellow, base = 0xFF2A3040.toInt(), pad = Pad.KEYS, eightWay = true, dirs = intArrayOf(1 shl 24, 2 shl 24, 4 shl 24, 8 shl 24)),
            Control(Kind.BUTTON, 572f, 186f, 34f, clear = true, bit = 0x80000), Control(Kind.BUTTON, 664f, 186f, 34f, clear = true, bit = 0x100000),
            round(570f, 880f, 92f, red, 0x40000, "GO ON (hold)", 0xFF0C1460.toInt(), 28f), round(820f, 880f, 78f, SNOW, 0x8000, "BACK", 0xFF0C1460.toInt(), 28f)),
        drawBody = { c, p, s ->
            // the headband with its strap
            s.strokeCap = Paint.Cap.ROUND; s.color = dark; s.strokeWidth = 40f; val band = Path().apply { moveTo(90f, 640f); cubicTo(20f, 480f, 90f, 330f, 230f, 330f); cubicTo(370f, 330f, 440f, 480f, 370f, 640f) }; c.drawPath(band, s); s.color = yellow; s.strokeWidth = 32f; c.drawPath(band, s); s.strokeCap = Paint.Cap.BUTT
            p.color = strap; c.drawPath(Path().apply { moveTo(44f, 500f); quadTo(230f, 460f, 416f, 500f); lineTo(410f, 566f); quadTo(230f, 526f, 50f, 566f); close() }, p); p.color = 0x24FFFFFF; c.drawRect(60f, 512f, 400f, 520f, p)
            // the propeller on its post and cap
            shell(c, p, s, box(214f, 90f, 246f, 300f, 10f), 90f, 300f, yellow, dark)
            for (g in listOf(-1f, 1f)) shell(c, p, s, Path().apply { moveTo(230f, 72f); lineTo(230f + g * 60f, 58f); lineTo(230f + g * 212f, 46f); lineTo(230f + g * 212f, 104f); lineTo(230f + g * 60f, 106f); lineTo(230f, 96f); close() }, 40f, 110f, yellow, dark)
            shell(c, p, s, Path().apply { addCircle(230f, 84f, 32f, Path.Direction.CW) }, 52f, 116f, yellow, dark)
            shell(c, p, s, Path().apply { moveTo(130f, 330f); quadTo(130f, 262f, 230f, 262f); quadTo(330f, 262f, 330f, 330f); lineTo(324f, 390f); quadTo(230f, 416f, 136f, 390f); close() }, 262f, 410f, yellow, dark)
            hexUnit(c, p, s, 740f, 290f, blue, 0xFF0C1460.toInt(), SNOW, red, intArrayOf(0xFF6CD0E8.toInt(), 0xFFBCECF4.toInt(), 0xFF4CA050.toInt()), true)
            p.color = red; c.drawCircle(842f, 208f, 22f, p); p.color = SNOW; c.drawCircle(890f, 164f, 22f, p)
            c.drawText("LEAN", 220f, 1090f, type(30f, 0xFFC8D0E4.toInt()))
        },
    )
}

/** The sports games' unit: the same six sides, arrows on the left, O and X on the right. */
private fun unitKeys(ok: Int, base: Int, face: String = "OK", arrows: Int = 0xFF9A9CA2.toInt(), back: Int = arrows) = listOf(
    Control(Kind.STICK, 170f, 175f, 128f, color = arrows, base = base, pad = Pad.KEYS, eightWay = false, dirs = intArrayOf(0x10, 0x20, 0x40, 0x80)),
    round(780f, 230f, 62f, ok, 1, face, base), round(910f, 120f, 54f, back, 2, "BACK", base, 26f))
private fun act(x: Float, y: Float, w: Float, h: Float, col: Int, bit: Int, face: String, size: Float = 36f, ink: Int = Color.WHITE) =
    Control(Kind.BUTTON, x, y, 60f, color = col, bit = bit, bw = w, bh = h, face = face, faceSize = size, faceColor = ink)
private val CAPTION = 0xFFC8D0E4.toInt()

/** A round racket on a broad ribbed handle; [grain] prints wood on it as the rice paddles have. */
private fun paddle(c: Canvas, p: Paint, s: Paint, x: Float, y: Float, turn: Float, rubber: Int, handle: Int, grain: Boolean = false) {
    c.save(); c.rotate(turn, x, y)
    val face = Path().apply { addOval(x - 124f, y - 140f, x + 124f, y + 118f, Path.Direction.CW) }
    val body = Path().apply { addOval(x - 132f, y - 148f, x + 132f, y + 126f, Path.Direction.CW) }
    val grip = Path().apply { moveTo(x - 104f, y + 60f); cubicTo(x - 60f, y + 120f, x - 40f, y + 130f, x - 38f, y + 170f); lineTo(x - 40f, y + 262f); quadTo(x, y + 276f, x + 40f, y + 262f); lineTo(x + 38f, y + 170f); cubicTo(x + 40f, y + 130f, x + 60f, y + 120f, x + 104f, y + 60f); close() }
    // the wrist strap
    s.color = 0xFF141416.toInt(); s.strokeWidth = 9f; c.drawPath(Path().apply { moveTo(x, y + 262f); cubicTo(x - 10f, y + 320f, x + 70f, y + 330f, x + 52f, y + 276f) }, s)
    shell(c, p, s, body, y - 148f, y + 126f, handle, darker(handle)); shell(c, p, s, grip, y + 60f, y + 272f, handle, darker(handle))
    c.save(); c.clipPath(face); c.clipRect(x - 130f, y - 150f, x + 130f, y + 72f); c.drawColor(rubber)
    if (grain) { s.color = 0xFFCE9A44.toInt(); s.strokeWidth = 4f
        for (k in 0 until 7) { c.drawLine(x - 120f + k * 11f, y - 150f, x - 112f + k * 9f, y + 80f, s); c.drawLine(x + 46f + k * 13f, y - 150f, x + 66f + k * 10f, y + 80f, s) }
        for (k in 1..3) c.drawPath(Path().apply { moveTo(x - 6f - k * 13f, y + 80f); cubicTo(x - 10f - k * 13f, y + 10f - k * 40f, x + 14f + k * 9f, y + 10f - k * 40f, x + 8f + k * 14f, y + 80f) }, s) }
    p.color = 0x1CFFFFFF; c.drawOval(x - 96f, y - 122f, x + 30f, y - 10f, p); c.restore()
    p.color = 0xFF2A2A2C.toInt(); c.drawCircle(x, y + 92f, 6f, p)
    s.color = darker(handle); s.strokeWidth = 4f; for (k in 0 until 6) c.drawLine(x - 38f, y + 176f + k * 14f, x + 38f, y + 176f + k * 14f, s)
    c.restore()
}

/** Infra-red rackets, or paddles with a wood grain, and a see-through unit in each game's own colour. */
private fun pingPong(id: String): HhSkin {
    val rice = id == "epo_epps"; val third = id == "epo_epp3"
    val red = 0xFFDC3A34.toInt(); val blue = 0xFF1C4CB8.toInt(); val gold = 0xFFF4C41C.toInt(); val green = 0xFF6CC83C.toInt(); val white = 0xFFF4F4F2.toInt(); val pink = 0xFFE43CB4.toInt()
    val body = when (id) { "epo_epp" -> 0xFF1EB04A.toInt(); "epo_epps" -> 0xFFA02058.toInt(); "epo_epp2" -> 0xFF2C78C8.toInt(); else -> 0xFFD0C41C.toInt() }
    val arrows = when (id) { "epo_epp" -> 0xFF2A8C78.toInt(); "epo_epps" -> green; else -> white }
    val ok = when (id) { "epo_epp" -> red; "epo_epps" -> gold; "epo_epp2" -> gold; else -> pink }
    val label = when (id) { "epo_epps" -> intArrayOf(0xFF52B83C.toInt(), 0xFF6CC850.toInt(), 0xFFF0DCA0.toInt()); "epo_epp3" -> intArrayOf(0xFFEC6CA8.toInt(), 0xFFF490C0.toInt(), 0xFFF8F0E8.toInt()); else -> intArrayOf(0xFFF0A024.toInt(), 0xFFFAE0A0.toInt(), 0xFFF4F2EC.toInt()) }
    val toss = id == "epo_epp2" || third
    val handle = if (rice) 0xFFD8AE8C.toInt() else 0xFFEEEBE2.toInt()
    return HhSkin(
        1000f, 1040f, DARK, screen = RectF(), bezel = 0, bezelPad = 0f, menu = PointF(500f, 990f),
        controls = unitKeys(ok, darker(body), if (third) "Y" else "OK", arrows, if (third) white else arrows) + listOf(
            act(500f, 590f, 220f, 116f, 0xFF38A060.toInt(), 1 shl 20, "SOFT", 40f), act(500f, 740f, 220f, 116f, red, 1 shl 16, "HARD", 40f),
            act(840f, 940f, 210f, 90f, blue, 1 shl 17, "HIT", 36f)) + (if (toss) listOf(act(160f, 940f, 210f, 90f, gold, 1 shl 18, "TOSS", 34f, INK)) else emptyList()),
        drawBody = { c, p, s ->
            hexUnit(c, p, s, 500f, 215f, body, darker(body), 0, ok, label, true)
            if (rice) { val wood = 0xFFEAC9A4.toInt(); paddle(c, p, s, 190f, 600f, 10f, wood, handle, true); paddle(c, p, s, 820f, 600f, -10f, wood, handle, true)
                p.color = blue; c.drawOval(780f, 676f, 836f, 712f, p); c.drawText("2P", 808f, 704f, type(26f)) }
            else { paddle(c, p, s, 190f, 600f, 10f, red, handle); paddle(c, p, s, 820f, 600f, -10f, blue, handle) }
            c.drawText("SWING", 500f, 512f, type(30f, CAPTION))
        },
    )
}

/** A pair of boxing gloves: tap one to punch with it. */
private fun boxingGloves(): HhSkin {
    val red = 0xFFE4242A.toInt(); val deep = 0xFF9C1018.toInt(); val body = 0xFF7E1420.toInt(); val yellow = 0xFFF4C81C.toInt()
    fun glove(c: Canvas, p: Paint, s: Paint, x: Float, d: Float) {
        shell(c, p, s, box(x - 92f, 730f, x + 92f, 830f, 20f), 730f, 830f, 0xFF26272C.toInt(), 0xFF0E0E10.toInt())
        shell(c, p, s, Path().apply { moveTo(x - 100f, 740f); cubicTo(x - 160f, 640f, x - 160f, 470f, x - 60f, 456f); cubicTo(x + 10f, 440f, x + 60f, 440f, x + 96f, 470f); cubicTo(x + 160f, 520f, x + 150f, 650f, x + 100f, 740f); close() }, 450f, 740f, red, deep)
        shell(c, p, s, Path().apply { addOval(x + d * 128f - 50f, 560f, x + d * 128f + 50f, 706f, Path.Direction.CW) }, 560f, 706f, red, deep)
        p.color = 0x30FFFFFF; c.drawOval(x - 90f, 480f, x + 10f, 560f, p); s.color = deep; s.strokeWidth = 5f; c.drawLine(x - 80f, 780f, x + 80f, 780f, s)
    }
    return HhSkin(
        1000f, 1010f, DARK, screen = RectF(), bezel = 0, bezelPad = 0f, menu = PointF(500f, 960f),
        controls = unitKeys(yellow, 0xFF480A12.toInt(), "OK", 0xFFF2F2F0.toInt()) + listOf(
            Control(Kind.BUTTON, 250f, 610f, 150f, bw = 320f, bh = 310f, form = Form.SOFT, clear = true, bit = 1 shl 16), Control(Kind.BUTTON, 750f, 610f, 150f, bw = 320f, bh = 310f, form = Form.SOFT, clear = true, bit = 1 shl 17),
            act(250f, 890f, 260f, 86f, 0xFF3A62D0.toInt(), 1 shl 18, "GUARD", 34f), act(750f, 890f, 260f, 86f, 0xFF3A62D0.toInt(), 1 shl 19, "GUARD", 34f)),
        drawBody = { c, p, s ->
            hexUnit(c, p, s, 500f, 215f, body, 0xFF3C0810.toInt(), 0, yellow, intArrayOf(0xFF38A8DC.toInt(), 0xFF7CCCEC.toInt(), red), true)
            glove(c, p, s, 250f, 1f); glove(c, p, s, 750f, -1f)
            c.drawText("LEFT", 250f, 620f, type(40f)); c.drawText("RIGHT", 750f, 620f, type(40f)); c.drawText("TAP TO", 500f, 800f, type(26f, CAPTION)); c.drawText("PUNCH", 500f, 832f, type(26f, CAPTION))
        },
    )
}

/** The ball with four keys under the fingers for the kind of pitch, and the bat. */
private fun ballAndBat(tigers: Boolean): HhSkin {
    val red = 0xFFC8282C.toInt(); val gold = 0xFFF0B428.toInt(); val white = 0xFFF2F3F4.toInt(); val black = 0xFF1A1B1E.toInt(); val orange = 0xFFF08024.toInt()
    val body = if (tigers) 0xFFDCC828.toInt() else 0xFF0C8060.toInt()
    fun finger(i: Int) = round(90f + i * 100f, 650f + (if (i == 0 || i == 3) 22f else 0f), 40f, listOf(0xFFD8443C.toInt(), 0xFFF0B428.toInt(), 0xFF38A060.toInt(), 0xFF3A62D0.toInt())[i], 1 shl (16 + i), "", INK)
    return HhSkin(
        1000f, 1120f, DARK, screen = RectF(), bezel = 0, bezelPad = 0f, menu = PointF(500f, 1072f),
        controls = unitKeys(white, darker(body), "OK", if (tigers) black else orange, if (tigers) white else orange) + (0..3).map { finger(it) } + listOf(
            act(110f, 960f, 170f, 100f, 0xFF38A060.toInt(), 1 shl 20, "SOFT", 32f), act(295f, 960f, 170f, 100f, gold, 1 shl 21, "MEDIUM", 32f, INK), act(480f, 960f, 170f, 100f, red, 1 shl 22, "HARD", 32f),
            act(800f, 930f, 300f, 140f, red, 1 shl 23, "SWING", 48f), act(800f, 1050f, 220f, 72f, 0xFF3A62D0.toInt(), 1 shl 24, "BUNT", 32f)),
        drawBody = { c, p, s ->
            hexUnit(c, p, s, 500f, 215f, body, darker(body), 0, white, if (tigers) intArrayOf(0xFFF4D020.toInt(), 0xFFFAE67C.toInt(), 0xFF2C58B0.toInt()) else intArrayOf(0xFFC83038.toInt(), 0xFFDC5050.toInt(), 0xFFE8B070.toInt()), true)
            shell(c, p, s, Path().apply { addCircle(240f, 680f, 214f, Path.Direction.CW) }, 466f, 894f, 0xFFF4F2EA.toInt(), 0xFFB8B4A6.toInt())
            s.color = red; s.strokeWidth = 7f; c.drawArc(-110f, 520f, 130f, 840f, -52f, 104f, false, s); c.drawArc(350f, 520f, 590f, 840f, 128f, 104f, false, s)
            // the bat: a padded sleeve over the barrel, a white cone, a taped grip and the knob
            c.save(); c.rotate(24f, 790f, 640f)
            val sleeve = box(730f, 400f, 850f, 640f, 26f)
            shell(c, p, s, box(772f, 700f, 808f, 872f, 8f), 700f, 872f, black, 0xFF08080A.toInt()); s.color = 0xFF3C3E44.toInt(); s.strokeWidth = 4f; for (k in 0 until 7) c.drawLine(773f, 742f + k * 18f, 807f, 730f + k * 18f, s)
            shell(c, p, s, Path().apply { moveTo(738f, 632f); lineTo(842f, 632f); cubicTo(842f, 680f, 812f, 690f, 810f, 724f); lineTo(770f, 724f); cubicTo(768f, 690f, 738f, 680f, 738f, 632f); close() }, 632f, 724f, white, 0xFFB4B8C0.toInt())
            if (tigers) { shell(c, p, s, sleeve, 400f, 640f, 0xFFF6D81C.toInt(), 0xFFC8A808.toInt()); c.save(); c.clipPath(sleeve); p.color = black; for (k in 0 until 6) c.drawRect(720f, 418f + k * 40f, 860f, 436f + k * 40f, p); c.restore() }
            else { shell(c, p, s, sleeve, 400f, 640f, 0xFF2438A8.toInt(), 0xFF141E6C.toInt()); p.color = red; c.drawOval(744f, 430f, 836f, 612f, p); s.color = white; s.strokeWidth = 5f; c.drawCircle(790f, 521f, 40f, s) }
            shell(c, p, s, Path().apply { addOval(746f, 860f, 834f, 902f, Path.Direction.CW) }, 860f, 902f, white, 0xFFA8ACB4.toInt()); c.restore()
            c.drawText("PITCH", 240f, 580f, type(26f, 0xFF7C7868.toInt())); c.drawText("THROW", 295f, 1040f, type(26f, CAPTION)); c.drawText("BAT", 960f, 850f, type(26f, CAPTION))
        },
    )
}

/** The short rod: its reel turns while the key is held, and a swing casts. */
private fun fishingRod(body: Int): HhSkin {
    val silver = 0xFFB8BEC8.toInt(); val dark = 0xFF24262C.toInt(); val gold = 0xFFF0B428.toInt()
    return HhSkin(
        1000f, 1000f, DARK, screen = RectF(), bezel = 0, bezelPad = 0f, menu = PointF(500f, 950f),
        controls = unitKeys(gold, darker(body)) + listOf(
            Control(Kind.BUTTON, 260f, 710f, 130f, bit = 1 shl 16, clear = true), act(260f, 915f, 230f, 76f, 0xFF3A62D0.toInt(), 1 shl 17, "REEL SLOWLY", 28f),
            act(800f, 720f, 280f, 116f, 0xFF38A060.toInt(), 1 shl 18, "GENTLE", 38f), act(800f, 860f, 280f, 116f, 0xFFD0342C.toInt(), 1 shl 19, "HARD", 38f)),
        drawBody = { c, p, s ->
            hexUnit(c, p, s, 500f, 215f, body, darker(body), 0, gold, intArrayOf(0xFF58B0E0.toInt(), 0xFFC8ECF8.toInt(), 0xFF1C5C9C.toInt()), false)
            // the rod across the middle, its grip on the left
            c.save(); c.rotate(-14f, 500f, 560f)
            shell(c, p, s, box(300f, 548f, 960f, 566f, 9f), 548f, 566f, silver, 0xFF6C727E.toInt())
            shell(c, p, s, box(40f, 530f, 420f, 584f, 26f), 530f, 584f, dark, 0xFF0C0D10.toInt()); for (i in 0 until 4) { p.color = silver; c.drawRect(560f + i * 110f, 542f, 570f + i * 110f, 572f, p); s.color = silver; s.strokeWidth = 6f; c.drawCircle(565f + i * 110f, 582f, 12f, s) }
            c.restore()
            // the reel
            shell(c, p, s, box(226f, 580f, 294f, 640f, 12f), 580f, 640f, dark, 0xFF0C0D10.toInt())
            shell(c, p, s, Path().apply { addCircle(260f, 710f, 128f, Path.Direction.CW) }, 582f, 838f, silver, 0xFF6C727E.toInt()); s.color = dark; s.strokeWidth = 10f; c.drawCircle(260f, 710f, 92f, s)
            s.strokeWidth = 22f; s.color = dark; c.drawLine(260f, 710f, 330f, 650f, s); p.color = body; c.drawCircle(330f, 650f, 34f, p); p.color = dark; c.drawCircle(260f, 710f, 22f, p)
            c.drawText("HOLD TO REEL", 260f, 860f, type(26f, CAPTION)); c.drawText("SWING THE ROD", 800f, 640f, type(26f, CAPTION))
        },
    )
}

/** The second rod: a silver reel case on a black grip, a ball to steer with, a square key and a pointed one, and a blue crank with two knobs. */
private fun reelRod(): HhSkin {
    val silver = 0xFFC6CAD2.toInt(); val blue = 0xFF3C74C0.toInt(); val sky = 0xFF7CB0E0.toInt(); val black = 0xFF1E2025.toInt(); val knob = 0xFFC8C8BC.toInt()
    return HhSkin(
        1000f, 1080f, DARK, screen = RectF(), bezel = 0, bezelPad = 0f, menu = PointF(120f, 90f),
        controls = listOf(
            Control(Kind.STICK, 420f, 250f, 104f, color = blue, base = 0xFF8C929E.toInt(), pad = Pad.BALL, eightWay = false, dirs = intArrayOf(0x10, 0x20, 0x40, 0x80)),
            Control(Kind.BUTTON, 350f, 456f, 60f, bw = 136f, bh = 120f, form = Form.SQUARE, color = blue, base = 0xFF5C6470.toInt(), bit = 1, face = "OK", faceSize = 42f),
            Control(Kind.BUTTON, 524f, 446f, 54f, bw = 130f, bh = 100f, form = Form.SOFT, color = sky, base = 0xFF5C6470.toInt(), bit = 2, face = "CANCEL", faceSize = 26f, faceColor = INK),
            Control(Kind.BUTTON, 790f, 520f, 150f, bw = 330f, bh = 400f, bit = 1 shl 16, clear = true),
            act(790f, 830f, 280f, 84f, blue, 1 shl 17, "REEL SLOWLY", 32f),
            act(560f, 990f, 250f, 110f, 0xFF38A060.toInt(), 1 shl 18, "GENTLE", 38f), act(840f, 990f, 250f, 110f, 0xFFD0342C.toInt(), 1 shl 19, "HARD", 38f)),
        drawBody = { c, p, s ->
            c.save(); c.rotate(38f, 440f, 340f)
            // the grip below, the rod's black tip above
            shell(c, p, s, Path().apply { moveTo(396f, 90f); lineTo(404f, 0f); quadTo(440f, -16f, 476f, 0f); lineTo(484f, 90f); close() }, -10f, 90f, black, 0xFF08080A.toInt())
            shell(c, p, s, box(356f, 540f, 524f, 1010f, 40f), 540f, 1010f, black, 0xFF0A0A0C.toInt()); s.color = 0xFF3A3D46.toInt(); s.strokeWidth = 6f; c.drawLine(358f, 640f, 522f, 640f, s); c.drawLine(358f, 880f, 522f, 880f, s); c.drawLine(384f, 650f, 384f, 870f, s)
            c.restore()
            // the crank behind the case
            c.drawLine(640f, 420f, 780f, 500f, Paint(s).apply { color = 0xFF50749C.toInt(); strokeWidth = 44f })
            shell(c, p, s, Path().apply { moveTo(752f, 380f); quadTo(800f, 350f, 838f, 392f); cubicTo(812f, 450f, 812f, 560f, 846f, 640f); quadTo(806f, 690f, 760f, 660f); cubicTo(776f, 570f, 776f, 470f, 752f, 380f); close() }, 360f, 680f, sky, blue)
            p.color = blue; c.drawCircle(800f, 520f, 40f, p); p.color = 0xFF284C80.toInt(); c.drawCircle(800f, 520f, 16f, p)
            for (y in listOf(372f, 668f)) { shell(c, p, s, box(756f, y - 52f, 936f, y + 52f, 40f), y - 52f, y + 52f, knob, 0xFF8C8C80.toInt()); s.color = 0x40000000; s.strokeWidth = 5f; for (k in 0 until 3) c.drawLine(840f + k * 26f, y - 34f, 840f + k * 26f, y + 34f, s) }
            // the case
            val o = Path().apply { moveTo(300f, 80f); lineTo(560f, 60f); quadTo(596f, 58f, 612f, 88f); lineTo(690f, 300f); quadTo(698f, 330f, 680f, 356f); lineTo(596f, 560f); quadTo(580f, 588f, 548f, 590f); lineTo(300f, 590f); quadTo(268f, 588f, 252f, 560f); lineTo(180f, 370f); quadTo(170f, 340f, 184f, 312f); lineTo(262f, 106f); quadTo(272f, 82f, 300f, 80f); close() }
            shell(c, p, s, o, 60f, 590f, silver, 0xFF7C828E.toInt()); s.color = 0x60FFFFFF; s.strokeWidth = 8f; c.drawArc(250f, 90f, 640f, 420f, 190f, 110f, false, s)
            p.color = 0xFFA6ACB8.toInt(); c.drawCircle(420f, 250f, 124f, p); p.color = blue; c.drawOval(520f, 96f, 600f, 128f, p)
            c.drawText("HOLD THE CRANK TO REEL", 790f, 760f, type(24f, CAPTION)); c.drawText("SWING THE ROD", 700f, 920f, type(24f, CAPTION))
        },
    )
}

/** The round blue pad with its red keys; a player card goes through the slot along its upper right edge. */
private fun soccerPads(): HhSkin {
    val blue = 0xFF2030B8.toInt(); val edge = 0xFF10186C.toInt(); val white = 0xFFF2F3F6.toInt(); val red = 0xFFD42038.toInt()
    fun k(x: Float, y: Float, bit: Int, l: String) = Control(Kind.BUTTON, x, y, 60f, bw = 120f, bh = 120f, form = Form.PILL, color = red, base = edge, bit = bit, face = l, faceSize = 50f)
    return HhSkin(
        1000f, 940f, DARK, screen = RectF(), bezel = 0, bezelPad = 0f, menu = PointF(120f, 60f),
        controls = listOf(
            Control(Kind.BUTTON, 800f, 110f, 100f, bw = 360f, bh = 210f, clear = true, bit = CARD_SLOT),
            Control(Kind.STICK, 230f, 470f, 132f, color = red, base = edge, pad = Pad.CROSS, dirs = intArrayOf(4, 8, 1, 2)),
            k(740f, 350f, 0x10, "S"), k(620f, 460f, 0x40, "G"), k(860f, 460f, 0x80, "L"), k(740f, 570f, 0x20, "P")),
        drawBody = { c, p, s ->
            // a card on its way through the slot
            c.save(); c.rotate(28f, 800f, 130f); shell(c, p, s, box(690f, 6f, 910f, 180f, 12f), 6f, 180f, 0xFF3C80D0.toInt(), white); p.color = white; c.drawCircle(800f, 70f, 34f, p); p.color = INK; c.drawCircle(800f, 70f, 11f, p); c.restore()
            val o = Path().apply { moveTo(330f, 160f); lineTo(620f, 130f); cubicTo(840f, 130f, 980f, 320f, 976f, 530f); cubicTo(970f, 780f, 780f, 920f, 500f, 920f); cubicTo(220f, 920f, 30f, 780f, 24f, 540f); cubicTo(22f, 460f, 50f, 400f, 90f, 350f); lineTo(250f, 200f); quadTo(290f, 166f, 330f, 160f); close() }
            shell(c, p, s, o, 130f, 920f, blue, edge); s.color = 0x38FFFFFF; s.strokeWidth = 7f; c.drawArc(60f, 190f, 940f, 890f, 100f, 70f, false, s)
            // the slot
            s.color = 0xFF0A1048.toInt(); s.strokeWidth = 16f; c.drawArc(100f, 170f, 948f, 900f, 292f, 50f, false, s)
            c.drawText("SCAN A CARD", 560f, 226f, type(28f, white))
            // the label, plain waves
            val l = Path().apply { moveTo(250f, 690f); quadTo(500f, 640f, 750f, 690f); lineTo(700f, 850f); quadTo(500f, 890f, 300f, 850f); close() }
            c.save(); c.clipPath(l); c.drawColor(0xFF1C4CC4.toInt()); s.color = 0xFF6CB4EC.toInt(); s.strokeWidth = 12f; for (q in 0 until 4) { c.drawArc(130f - q * 26f, 640f, 400f - q * 26f, 900f, -60f, 120f, false, s); c.drawArc(600f + q * 26f, 640f, 870f + q * 26f, 900f, 120f, 120f, false, s) }
            c.restore(); p.color = white; c.drawCircle(500f, 768f, 56f, p); p.color = INK; c.drawCircle(500f, 768f, 18f, p); s.color = INK; s.strokeWidth = 5f; for (q in 0 until 5) { val a = Math.toRadians(q * 72.0 - 90); c.drawLine(500f + 18f * Math.cos(a).toFloat(), 768f + 18f * Math.sin(a).toFloat(), 500f + 52f * Math.cos(a).toFloat(), 768f + 52f * Math.sin(a).toFloat(), s) }
        },
    )
}

/** The golf unit and its club: a key plays a stroke, or the phone is the club. */
private fun golfClub(): HhSkin {
    val body = 0xFF2E8C46.toInt(); val white = 0xFFF2F3F4.toInt(); val gold = 0xFFF0B428.toInt()
    return HhSkin(
        1000f, 1000f, DARK, screen = RectF(), bezel = 0, bezelPad = 0f, menu = PointF(120f, 940f),
        controls = listOf(
            Control(Kind.STICK, 170f, 175f, 128f, color = white, base = darker(body), pad = Pad.KEYS, eightWay = false, dirs = intArrayOf(4, 8, 0x20, 0x10)),
            round(780f, 230f, 62f, gold, 1, "OK", darker(body)), round(910f, 120f, 54f, white, 2, "BACK", darker(body), 26f),
            act(760f, 560f, 340f, 110f, 0xFF38A060.toInt(), 1 shl 16, "SOFT", 42f), act(760f, 700f, 340f, 110f, gold, 1 shl 17, "MEDIUM", 42f, INK), act(760f, 840f, 340f, 110f, 0xFFD0342C.toInt(), 1 shl 18, "HARD", 42f)),
        drawBody = { c, p, s ->
            hexUnit(c, p, s, 500f, 215f, body, darker(body), 0, gold, intArrayOf(0xFF6CC0E8.toInt(), 0xFFD8F0F8.toInt(), 0xFF2C8C3C.toInt()), true)
            c.save(); c.rotate(-24f, 300f, 700f)
            shell(c, p, s, box(286f, 440f, 314f, 640f, 14f), 440f, 640f, INK, 0xFF08080A.toInt()); shell(c, p, s, box(292f, 636f, 308f, 890f, 6f), 636f, 890f, 0xFFC8CCD4.toInt(), 0xFF7C828E.toInt())
            shell(c, p, s, Path().apply { moveTo(286f, 872f); lineTo(314f, 872f); quadTo(316f, 900f, 350f, 906f); cubicTo(420f, 916f, 424f, 968f, 380f, 972f); lineTo(300f, 972f); quadTo(280f, 970f, 280f, 940f); close() }, 872f, 972f, 0xFFD0342C.toInt(), 0xFF80140E.toInt()); c.restore()
            p.color = 0xFFF6F6F2.toInt(); c.drawCircle(540f, 900f, 40f, p); p.color = 0x22000000; for ((x, y) in listOf(528f to 886f, 548f to 882f, 536f to 904f, 556f to 902f, 544f to 920f)) c.drawCircle(x, y, 5f, p)
            c.drawText("SWING", 760f, 478f, type(30f, CAPTION))
        },
    )
}

/** A unicycle's pedals on a stand: turn them on or back, with two keys to face and one to jump. */
private fun pedalUnit(): HhSkin {
    val green = 0xFF3FA04A.toInt(); val yellow = 0xFFF4C828.toInt(); val red = 0xFFE03C30.toInt(); val rim = 0xFF24262C.toInt()
    return HhSkin(
        1000f, 1000f, DARK, screen = RectF(), bezel = 0, bezelPad = 0f, menu = PointF(500f, 950f),
        controls = listOf(
            Control(Kind.BUTTON, 130f, 170f, 70f, bw = 170f, bh = 150f, form = Form.ARROW_LEFT, color = yellow, base = 0xFF9A7A08.toInt(), bit = 0x20),
            Control(Kind.BUTTON, 330f, 170f, 70f, bw = 170f, bh = 150f, form = Form.ARROW_RIGHT, color = yellow, base = 0xFF9A7A08.toInt(), bit = 0x10),
            round(810f, 170f, 96f, red, 8, "JUMP / OK", 0xFF6E1810.toInt(), 30f),
            act(170f, 820f, 260f, 120f, 0xFF3A62D0.toInt(), 1 shl 16, "BACK", 40f), act(500f, 820f, 340f, 140f, green, 1 shl 17, "PEDAL", 50f), act(830f, 820f, 260f, 120f, red, 1 shl 18, "FAST", 40f)),
        drawBody = { c, p, s ->
            shell(c, p, s, Path().apply { moveTo(360f, 330f); lineTo(640f, 330f); lineTo(740f, 700f); lineTo(260f, 700f); close() }, 330f, 700f, green, 0xFF1E5C28.toInt())
            p.color = rim; c.drawCircle(500f, 510f, 196f, p); p.color = 0xFFF2EEDC.toInt(); c.drawCircle(500f, 510f, 158f, p)
            s.color = 0xFFB0AC98.toInt(); s.strokeWidth = 6f; for (k in 0 until 12) { val a = Math.toRadians(k * 30.0); c.drawLine(500f, 510f, 500f + 156f * Math.cos(a).toFloat(), 510f + 156f * Math.sin(a).toFloat(), s) }
            c.save(); c.rotate(28f, 500f, 510f); shell(c, p, s, box(482f, 392f, 518f, 628f, 18f), 392f, 628f, 0xFFC8CCD4.toInt(), 0xFF7C828E.toInt()); shell(c, p, s, box(500f, 372f, 640f, 416f, 14f), 372f, 416f, red, 0xFF80140E.toInt()); shell(c, p, s, box(360f, 604f, 500f, 648f, 14f), 604f, 648f, red, 0xFF80140E.toInt()); c.restore()
            p.color = yellow; c.drawCircle(500f, 510f, 34f, p); c.drawText("TURN THE PEDALS", 500f, 736f, type(26f, 0xFFE4F4E4.toInt()))
        },
    )
}

/** Two shakers, tapped or shaken, each with its key, and the unit they talk to. */
private fun shakers(): HhSkin {
    val orange = 0xFFF09030.toInt(); val cream = 0xFFFFF0D0.toInt(); val pink = 0xFFF08CA8.toInt()
    fun shaker(c: Canvas, p: Paint, s: Paint, x: Float, col: Int, turn: Float) {
        c.save(); c.rotate(turn, x, 640f)
        shell(c, p, s, box(x - 34f, 690f, x + 34f, 880f, 30f), 690f, 880f, cream, 0xFFC8AC74.toInt())
        shell(c, p, s, Path().apply { addCircle(x, 590f, 140f, Path.Direction.CW) }, 450f, 730f, col, darker(col)); p.color = cream; c.drawOval(x - 82f, 560f, x + 82f, 700f, p); p.color = 0x35FFFFFF; c.drawOval(x - 90f, 476f, x + 10f, 556f, p); c.restore()
    }
    return HhSkin(
        1000f, 1040f, DARK, screen = RectF(), bezel = 0, bezelPad = 0f, menu = PointF(500f, 990f),
        controls = unitKeys(orange, 0xFFB08040.toInt(), "OK", 0xFFE05870.toInt()) + listOf(
            Control(Kind.BUTTON, 240f, 590f, 140f, bit = 1 shl 16, clear = true), Control(Kind.BUTTON, 760f, 590f, 140f, bit = 1 shl 17, clear = true),
            act(240f, 930f, 240f, 90f, 0xFF3A7AD0.toInt(), 1 shl 18, "BUTTON", 34f), act(760f, 930f, 240f, 90f, 0xFF3A7AD0.toInt(), 1 shl 19, "BUTTON", 34f)),
        drawBody = { c, p, s ->
            hexUnit(c, p, s, 500f, 215f, cream, 0xFFC8A868.toInt(), 0, orange, intArrayOf(0xFFF8D870.toInt(), 0xFFFFF0B8.toInt(), 0xFF7CC860.toInt()), false)
            shaker(c, p, s, 240f, orange, -10f); shaker(c, p, s, 760f, pink, 10f)
            c.drawText("TAP TO", 500f, 640f, type(26f, CAPTION)); c.drawText("SHAKE", 500f, 672f, type(26f, CAPTION)); c.drawText("SHAKE", 240f, 640f, type(34f, 0xFF8C5A20.toInt())); c.drawText("SHAKE", 760f, 640f, type(34f, 0xFFA04860.toInt()))
        },
    )
}

/** The mahjong pad: a dial to pick a tile, OK in its middle, and a key for each call. */
private fun mahjongPad(): HhSkin {
    val green = 0xFF1E5C46.toInt(); val deep = 0xFF0C3024.toInt(); val ivory = 0xFFF4EEDC.toInt(); val red = 0xFFC8302C.toInt(); val dark = 0xFF1C1E22.toInt()
    fun call(x: Float, y: Float, bit: Int, t: String, col: Int = ivory, ink: Int = INK) = act(x, y, 172f, 104f, col, bit, t, 40f, ink)
    return HhSkin(
        1000f, 760f, DARK, screen = RectF(), bezel = 0, bezelPad = 0f, menu = PointF(500f, 690f),
        controls = listOf(
            Control(Kind.BUTTON, 118f, 330f, 60f, bw = 130f, bh = 240f, form = Form.SOFT, clear = true, bit = 1 shl 17), Control(Kind.BUTTON, 402f, 330f, 60f, bw = 130f, bh = 240f, form = Form.SOFT, clear = true, bit = 1 shl 16),
            Control(Kind.BUTTON, 260f, 330f, 78f, color = red, base = dark, bit = 2, bw = 156f, bh = 156f, form = Form.PILL, face = "OK", faceSize = 48f),
            act(260f, 610f, 230f, 90f, 0xFF50565E.toInt(), 1, "CANCEL", 34f),
            call(620f, 250f, 0x20, "CHI"), call(830f, 250f, 0x40, "PON"), call(620f, 380f, 0x10, "KAN"), call(830f, 380f, 4, "RIICHI", 0xFF3A62D0.toInt(), Color.WHITE), act(725f, 520f, 380f, 110f, red, 8, "WIN", 48f)),
        drawBody = { c, p, s ->
            shell(c, p, s, box(16f, 40f, 984f, 740f, 110f), 40f, 740f, green, deep); s.color = 0x30FFFFFF; s.strokeWidth = 5f; c.drawRoundRect(44f, 68f, 956f, 712f, 88f, 88f, s)
            p.color = 0x50000000; c.drawCircle(266f, 340f, 222f, p); p.color = 0xFFB8BCC4.toInt(); c.drawCircle(260f, 330f, 212f, p); p.color = 0xFF8C919C.toInt(); c.drawCircle(260f, 330f, 196f, p)
            s.color = 0xFF666B76.toInt(); s.strokeWidth = 6f; for (k in 0 until 36) { val a = Math.toRadians(k * 10.0); c.drawLine(260f + 150f * Math.cos(a).toFloat(), 330f + 150f * Math.sin(a).toFloat(), 260f + 190f * Math.cos(a).toFloat(), 330f + 190f * Math.sin(a).toFloat(), s) }
            c.drawText("◀", 118f, 348f, type(54f, INK)); c.drawText("▶", 402f, 348f, type(54f, INK))
            // three tiles along the top
            for ((i, t) in listOf("●", "▮", "◆").withIndex()) { val x = 620f + i * 105f; shell(c, p, s, box(x - 40f, 78f, x + 40f, 178f, 12f), 78f, 178f, ivory, 0xFFB8AC88.toInt()); c.drawText(t, x, 146f, type(52f, listOf(red, green, 0xFF2A4CB0.toInt())[i])) }
        },
    )
}

/** The dance mat: two pads for each player. */
private fun stageMat(plus: Boolean): HhSkin {
    val cloth = if (plus) 0xFF9CD4F0.toInt() else 0xFFF8B8CC.toInt(); val cols = intArrayOf(0xFFF06CA0.toInt(), 0xFF58B84C.toInt(), 0xFF9C6CC8.toInt(), 0xFFF09030.toInt())
    fun x(i: Int) = 145f + i * 236f + (if (i > 1) 4f else 0f)
    return HhSkin(
        1000f, 640f, DARK, screen = RectF(), bezel = 0, bezelPad = 0f, menu = PointF(500f, 590f),
        controls = (0..3).map { Control(Kind.BUTTON, x(it), 330f, 110f, bw = 218f, bh = 330f, form = Form.SOFT, clear = true, bit = 1 shl it) },
        drawBody = { c, p, s ->
            shell(c, p, s, box(12f, 30f, 988f, 628f, 46f), 30f, 628f, cloth, darker(cloth)); s.color = 0x90FFFFFF.toInt(); s.strokeWidth = 8f; c.drawRoundRect(30f, 48f, 970f, 610f, 34f, 34f, s)
            for (i in 0..3) { p.color = cols[i]; c.drawRoundRect(x(i) - 108f, 166f, x(i) + 108f, 494f, 40f, 40f, p); p.color = 0x55FFFFFF
                // a pair of feet
                for (d in intArrayOf(-1, 1)) { c.drawOval(x(i) + d * 40f - 30f, 270f, x(i) + d * 40f + 30f, 400f, p); for (t in 0 until 4) c.drawCircle(x(i) + d * (24f + t * 13f), 254f + t * 5f, 9f, p) } }
            val t = type(28f, 0xFF7A3050.toInt()); c.drawText("PLAYER 1", 263f, 132f, t); c.drawText("PLAYER 2", 739f, 132f, t)
            val u = type(26f, Color.WHITE); for ((i, l) in listOf("CHOOSE", "OK", "CHOOSE", "OK").withIndex()) c.drawText(l, x(i), 464f, u)
        },
    )
}

/** Where the sixty keys of the card reader's sheet sit, right to left as the kana run: a number, its kana and the letter or figure of its other layer. */
private const val SHEET = "50,ゃ,A 45,わ,B 40,ら,C 35,や,D 30,ま,E 25,は,F 20,な,G 15,た,H 10,さ,I 5,か,J 0,あ,K " +
    "51,ゅ,L 46,を,M 41,り,N 36,゛,O 31,み,P 26,ひ,Q 21,に,R 16,ち,S 11,し,T 6,き,U 1,い,V " +
    "52,ょ,W 47,ん,X 42,る,Y 37,ゆ,Z 32,む, 27,ふ, 22,ぬ, 17,つ, 12,す, 7,く, 2,う, " +
    "53,っ,0 48,ー,1 43,れ,2 38,゜,3 33,め,4 28,へ,5 23,ね,6 18,て,7 13,せ,8 8,け,9 3,え,10 " +
    "54,, 49,, 44,ろ,12 39,よ,13 34,も,14 29,ほ,15 24,の,16 19,と,17 14,そ,18 9,こ,19 4,お,20"

/** The pink board: kana on a sheet, a slot for cards, and a strawberry lever between two keys. */
private fun cardKitchen(): HhSkin {
    val pink = 0xFFF49CBC.toInt(); val rose = 0xFFC8507C.toInt(); val red = 0xFFE0303C.toInt(); val white = 0xFFFFF8FA.toInt(); val berry = 0xFFE8304C.toInt()
    val keys = SHEET.split(' ').map { it.split(',') }.chunked(11)
    fun x(i: Int) = 98f + i * 80.4f
    fun y(j: Int) = 330f + j * 96f
    fun code(n: Int) = n + 1 shl 24
    fun strip(cx: Float, n: Int, col: Int, t: String) = Control(Kind.BUTTON, cx, 830f, 32f, bw = 168f, bh = 66f, form = Form.PILL, color = col, bit = code(n), code = true, face = t, faceSize = 27f, faceColor = Color.WHITE)
    return HhSkin(
        1000f, 1130f, DARK, screen = RectF(), bezel = 0, bezelPad = 0f, menu = PointF(908f, 130f),
        controls = keys.flatMapIndexed { j, r -> r.mapIndexed { i, k -> Control(Kind.BUTTON, x(i), y(j), 38f, bw = 78f, bh = 93f, form = Form.SQUARE, clear = true, bit = code(k[0].toInt()), code = true) } } + listOf(
            strip(140f, 55, 0xFFF0A020.toInt(), "WRITE"), strip(320f, 56, 0xFF58B84C.toInt(), "PICTURE"), strip(500f, 57, 0xFF4A9CD8.toInt(), "MENU"), strip(680f, 58, 0xFFB070C8.toInt(), "HINT"), strip(860f, 59, red, "ACTION"),
            Control(Kind.BUTTON, 480f, 130f, 90f, bw = 560f, bh = 210f, clear = true, bit = CARD_SLOT),
            Control(Kind.BUTTON, 372f, 990f, 60f, bw = 130f, bh = 150f, form = Form.ARROW_LEFT, color = berry, base = rose, bit = 0x10000), Control(Kind.BUTTON, 628f, 990f, 60f, bw = 130f, bh = 150f, form = Form.ARROW_RIGHT, color = berry, base = rose, bit = 0x8000),
            round(170f, 970f, 66f, 0xFFFFB4D0.toInt(), 0x4000, "BACK", rose, 27f), round(830f, 970f, 66f, red, 0x2000, "OK", rose, 27f)),
        drawBody = { c, p, s ->
            // a card in the reader
            c.save(); c.rotate(-3f, 480f, 90f); shell(c, p, s, box(370f, 12f, 590f, 180f, 14f), 12f, 180f, white, 0xFFD8B8C4.toInt()); p.color = berry; c.drawOval(448f, 50f, 512f, 116f, p); p.color = 0xFF3C9048.toInt(); c.drawPath(Path().apply { moveTo(452f, 56f); lineTo(508f, 56f); lineTo(480f, 78f); close() }, p); c.restore()
            shell(c, p, s, box(12f, 160f, 988f, 1118f, 80f), 160f, 1118f, pink, rose)
            shell(c, p, s, box(200f, 146f, 760f, 236f, 30f), 146f, 236f, white, 0xFFD8A8BC.toInt()); p.color = INK; c.drawRoundRect(250f, 164f, 710f, 180f, 8f, 8f, p); c.drawText("TAP TO SCAN A CARD", 480f, 218f, type(26f, rose))
            p.color = white; c.drawRoundRect(44f, 262f, 956f, 780f, 24f, 24f, p)
            val kana = type(42f); val latin = type(21f, INK)
            keys.forEachIndexed { j, r -> r.forEachIndexed { i, k ->
                val cx = x(i); val cy = y(j)
                p.color = 0x28000000; c.drawRoundRect(cx - 37f, cy - 43f, cx + 39f, cy + 46f, 9f, 9f, p); p.color = Color.WHITE; c.drawRoundRect(cx - 38f, cy - 46f, cx + 38f, cy + 43f, 9f, 9f, p)
                p.color = if (k[1].isEmpty()) red else if (i % 2 == 0) 0xFFF078A4.toInt() else 0xFFE8A0C0.toInt(); c.drawRoundRect(cx - 34f, cy - 42f, cx + 34f, cy + 14f, 7f, 7f, p)
                c.drawText(if (k[1].isEmpty()) (if (i == 0) "◀" else "▶") else k[1], cx, cy + 2f, kana)
                c.drawText(if (k[1].isEmpty()) (if (i == 0) "BACK" else "NEXT") else k[2], cx, cy + 37f, if (k[1].isEmpty()) type(19f, INK) else latin)
            } }
            p.color = berry; c.drawPath(Path().apply { moveTo(500f, 1070f); cubicTo(440f, 1030f, 436f, 950f, 500f, 950f); cubicTo(564f, 950f, 560f, 1030f, 500f, 1070f); close() }, p); p.color = 0xFF3C9048.toInt(); c.drawOval(462f, 936f, 538f, 966f, p)
        },
    )
}

/** The mail computer's keys, a row at a time: the number of the key, what is printed large and small. A width of its own after the last comma. */
private val MAILKEYS = listOf(
    "57,ESC,,1.2 58,MODE,,1.2 59,FONT,,1.2 60,COLOR,,1.2 61,あアA,,1.2 63,STAMP,,1.2 64,SHEET,,1.2 65,SOUND,,1.2 66,ATTACH,,1.4",
    "1,1,ぬ 2,2,ふ 3,3,あ 4,4,う 9,5,え 10,6,お 11,7,や 12,8,ゆ 13,9,よ 14,0,わ 15,-,ほ 16,^,へ",
    "17,Q,た 18,W,て 19,E,い 20,R,す 21,T,か 22,Y,ん 23,U,な 24,I,に 28,O,ら 29,P,せ 30,♥,゛ 27,DEL,",
    "33,A,ち 34,S,と 35,D,し 36,F,は 37,G,き 38,H,く 39,J,ま 40,K,の 41,L,り 42,!,れ 43,?,む 31,ENT,",
    "49,SHIFT,,1.5 50,Z,つ 51,X,さ 52,C,そ 53,V,ひ 54,B,こ 55,N,み 56,M,も 44,COMMA,ね 45,.,る 46,☺,ろ 47,▲,",
    "62,SPACE,,6.3 67,◀, 68,▼, 69,▶,")

/** The mail computer: a keyboard with a disc to move the pointer and two round keys. */
private fun mailComputer(): HhSkin {
    val sky = 0xFF7CC4EC.toInt(); val deep = 0xFF3C7CB0.toInt(); val white = 0xFFFAFBFD.toInt(); val red = 0xFFE84858.toInt(); val yellow = 0xFFF8D048.toInt()
    fun code(n: Int) = n shl 24
    class K(val n: Int, val big: String, val small: String, val x: Float, val y: Float, val w: Float)
    val keys = MAILKEYS.flatMapIndexed { j, r ->
        val ks = r.split(' ').map { it.split(',') }; val w = ks.map { it.getOrNull(3)?.toFloat() ?: 1f }
        val unit = 940f / maxOf(12f, w.sum()).let { if (j == 0) w.sum() else if (j == 4) 12.5f else 12f }
        var at = 30f + (if (j == 5) unit * 2.7f else 0f)
        ks.mapIndexed { i, k -> val cw = unit * w[i]; K(k[0].toInt(), if (k[1] == "COMMA") "," else k[1], k[2], at + cw / 2, 84f + j * 92f + (if (j == 0) 6f else 0f), cw).also { at += cw } }
    }
    return HhSkin(
        1000f, 960f, DARK, screen = RectF(), bezel = 0, bezelPad = 0f, menu = PointF(500f, 900f),
        controls = keys.map { Control(Kind.BUTTON, it.x, it.y, 40f, bw = it.w - 2f, bh = 90f, form = Form.SQUARE, clear = true, bit = code(it.n), code = true) } + listOf(
            Control(Kind.BUTTON, 200f, 690f, 50f, bw = 110f, bh = 84f, form = Form.TRI_UP, color = yellow, base = deep, bit = code(5), code = true), Control(Kind.BUTTON, 200f, 870f, 50f, bw = 110f, bh = 84f, form = Form.TRI_DOWN, color = yellow, base = deep, bit = code(7), code = true),
            Control(Kind.BUTTON, 104f, 780f, 50f, bw = 84f, bh = 110f, form = Form.TRI_LEFT, color = yellow, base = deep, bit = code(6), code = true), Control(Kind.BUTTON, 296f, 780f, 50f, bw = 84f, bh = 110f, form = Form.TRI_RIGHT, color = yellow, base = deep, bit = code(8), code = true),
            Control(Kind.BUTTON, 690f, 800f, 62f, color = 0xFF4C78D8.toInt(), base = deep, bit = code(26), code = true, label = "CANCEL", labelSize = 27f, labelColor = INK),
            Control(Kind.BUTTON, 860f, 750f, 72f, color = red, base = deep, bit = code(25), code = true, label = "OK", labelSize = 30f, labelColor = INK)),
        drawBody = { c, p, s ->
            shell(c, p, s, box(10f, 14f, 990f, 950f, 70f), 14f, 950f, sky, deep); p.color = white; c.drawRoundRect(22f, 34f, 978f, 600f, 40f, 40f, p)
            p.color = 0x30000000; c.drawCircle(200f, 780f, 158f, p)
            for (k in keys) {
                val x0 = k.x - k.w / 2 + 4f; val x1 = k.x + k.w / 2 - 4f
                p.color = 0xFFB4C4D4.toInt(); c.drawRoundRect(x0, k.y - 38f, x1, k.y + 42f, 12f, 12f, p)
                p.color = if (k.n in 57..66 && k.n != 62) intArrayOf(0xFFF8A0B8.toInt(), 0xFFFCD468.toInt(), 0xFF9CDC8C.toInt())[k.n % 3] else if (k.big.length > 1) 0xFFBCE0F4.toInt() else Color.WHITE; c.drawRoundRect(x0, k.y - 42f, x1, k.y + 36f, 12f, 12f, p)
                if (k.small.isNotEmpty()) { c.drawText(k.big, k.x - 10f, k.y + 2f, type(36f, INK)); c.drawText(k.small, k.x + 18f, k.y + 28f, type(24f, 0xFFD05070.toInt())) }
                else c.drawText(k.big, k.x, k.y + 8f, type(if (k.big.length > 1) 23f else 38f, INK))
            }
        },
    )
}
