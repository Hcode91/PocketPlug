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
 * board game mat, talking books and head propeller that plug into the TV. Drawn after photos, except the European
 * microphone and the ten sports games at the end, which had none to go by yet. No makers' names, game logos or characters.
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
    "epo_esdx" -> ballAndBat(0xFF1E4FA0.toInt(), 0xFFF2F2EE.toInt())
    "epo_esht" -> ballAndBat(0xFF16171B.toInt(), 0xFFF6C818.toInt())
    "epo_fish" -> fishingRod(0xFF2C6E3C.toInt())
    "epo_efdx" -> fishingRod(0xFF1C5C9C.toInt())
    "epo_es2j" -> soccerPads()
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
private fun unitKeys(ok: Int, base: Int, face: String = "OK") = listOf(
    Control(Kind.STICK, 170f, 175f, 128f, color = 0xFF9A9CA2.toInt(), base = base, pad = Pad.KEYS, eightWay = false, dirs = intArrayOf(0x10, 0x20, 0x40, 0x80)),
    round(780f, 230f, 62f, ok, 1, face, base), round(910f, 120f, 54f, 0xFF9A9CA2.toInt(), 2, "BACK", base, 26f))
private fun act(x: Float, y: Float, w: Float, h: Float, col: Int, bit: Int, face: String, size: Float = 36f, ink: Int = Color.WHITE) =
    Control(Kind.BUTTON, x, y, 60f, color = col, bit = bit, bw = w, bh = h, face = face, faceSize = size, faceColor = ink)
private val CAPTION = 0xFFC8D0E4.toInt()

private fun paddle(c: Canvas, p: Paint, s: Paint, x: Float, y: Float, turn: Float, rubber: Int) {
    c.save(); c.rotate(turn, x, y)
    val wood = 0xFFC99252.toInt()
    shell(c, p, s, box(x - 26f, y + 96f, x + 26f, y + 230f, 16f), y + 96f, y + 230f, wood, 0xFF7E5426.toInt())
    shell(c, p, s, Path().apply { addOval(x - 118f, y - 140f, x + 118f, y + 120f, Path.Direction.CW) }, y - 140f, y + 120f, rubber, darker(rubber))
    p.color = wood; c.drawPath(Path().apply { moveTo(x - 72f, y + 92f); lineTo(x + 72f, y + 92f); lineTo(x + 26f, y + 132f); lineTo(x - 26f, y + 132f); close() }, p)
    p.color = 0x22FFFFFF; c.drawOval(x - 84f, y - 112f, x + 20f, y - 10f, p)
    c.restore()
}

/** Infra-red rackets; the rice paddle one comes with a pair of wooden paddles instead. */
private fun pingPong(id: String): HhSkin {
    val rice = id == "epo_epps"; val third = id == "epo_epp3"
    val body = when (id) { "epo_epp" -> 0xFF2458B0.toInt(); "epo_epps" -> 0xFFB8282C.toInt(); "epo_epp2" -> 0xFF20845C.toInt(); else -> 0xFFE8609C.toInt() }
    val red = 0xFFD02C30.toInt(); val blue = 0xFF2A56C0.toInt(); val gold = 0xFFF0B428.toInt()
    val toss = id == "epo_epp2" || third
    return HhSkin(
        1000f, 1000f, DARK, screen = RectF(), bezel = 0, bezelPad = 0f, menu = PointF(500f, 950f),
        controls = unitKeys(gold, darker(body), if (third) "Y" else "OK") + listOf(
            act(490f, 590f, 230f, 116f, 0xFF38A060.toInt(), 1 shl 20, "SOFT", 40f), act(490f, 740f, 230f, 116f, red, 1 shl 16, "HARD", 40f),
            act(840f, 830f, 210f, 96f, blue, 1 shl 17, "HIT", 36f)) + (if (toss) listOf(act(180f, 880f, 230f, 88f, gold, 1 shl 18, "TOSS", 34f, INK)) else emptyList()),
        drawBody = { c, p, s ->
            hexUnit(c, p, s, 500f, 215f, body, darker(body), 0, gold, intArrayOf(0xFF6CC0E8.toInt(), 0xFFD8F0F8.toInt(), 0xFF2C8C58.toInt()), false)
            if (rice) for ((x, y, a) in listOf(Triple(190f, 620f, -14f), Triple(840f, 600f, 12f))) {
                c.save(); c.rotate(a, x, y); val wood = 0xFFE0B878.toInt()
                shell(c, p, s, Path().apply { moveTo(x - 24f, y + 220f); lineTo(x - 30f, y + 80f); cubicTo(x - 60f, y + 50f, x - 104f, y - 20f, x - 84f, y - 90f); cubicTo(x - 64f, y - 146f, x + 64f, y - 146f, x + 84f, y - 90f); cubicTo(x + 104f, y - 20f, x + 60f, y + 50f, x + 30f, y + 80f); lineTo(x + 24f, y + 220f); quadTo(x, y + 236f, x - 24f, y + 220f); close() }, y - 140f, y + 230f, wood, 0xFF9A7438.toInt())
                s.color = 0x409A7438; s.strokeWidth = 4f; for (i in -2..2) c.drawLine(x + i * 24f, y - 100f + 12f * i * i, x + i * 9f, y + 200f, s)
                p.color = INK; c.drawRoundRect(x - 12f, y - 128f, x + 12f, y - 110f, 6f, 6f, p); c.restore()
            } else { paddle(c, p, s, 190f, 600f, -14f, red); paddle(c, p, s, 840f, 590f, 12f, blue) }
            c.drawText("SWING", 490f, 512f, type(30f, CAPTION)); c.drawText("PLAYER 2", 840f, 444f, type(24f, CAPTION))
        },
    )
}

/** A pair of boxing gloves: tap one to punch with it. */
private fun boxingGloves(): HhSkin {
    val red = 0xFFD0202A.toInt(); val deep = 0xFF7C0E16.toInt(); val body = 0xFF26282E.toInt()
    fun glove(c: Canvas, p: Paint, s: Paint, x: Float, d: Float) {
        shell(c, p, s, box(x - 92f, 730f, x + 92f, 830f, 20f), 730f, 830f, 0xFFF4F2EC.toInt(), 0xFFB0ACA0.toInt())
        shell(c, p, s, Path().apply { moveTo(x - 100f, 740f); cubicTo(x - 160f, 640f, x - 160f, 470f, x - 60f, 456f); cubicTo(x + 10f, 440f, x + 60f, 440f, x + 96f, 470f); cubicTo(x + 160f, 520f, x + 150f, 650f, x + 100f, 740f); close() }, 450f, 740f, red, deep)
        shell(c, p, s, Path().apply { addOval(x + d * 128f - 50f, 560f, x + d * 128f + 50f, 706f, Path.Direction.CW) }, 560f, 706f, red, deep)
        p.color = 0x30FFFFFF; c.drawOval(x - 90f, 480f, x + 10f, 560f, p); s.color = deep; s.strokeWidth = 5f; c.drawLine(x - 80f, 780f, x + 80f, 780f, s)
    }
    return HhSkin(
        1000f, 1010f, DARK, screen = RectF(), bezel = 0, bezelPad = 0f, menu = PointF(500f, 960f),
        controls = unitKeys(red, 0xFF101114.toInt()) + listOf(
            Control(Kind.BUTTON, 250f, 610f, 150f, bw = 320f, bh = 310f, form = Form.SOFT, clear = true, bit = 1 shl 16), Control(Kind.BUTTON, 750f, 610f, 150f, bw = 320f, bh = 310f, form = Form.SOFT, clear = true, bit = 1 shl 17),
            act(250f, 890f, 260f, 86f, 0xFF3A62D0.toInt(), 1 shl 18, "GUARD", 34f), act(750f, 890f, 260f, 86f, 0xFF3A62D0.toInt(), 1 shl 19, "GUARD", 34f)),
        drawBody = { c, p, s ->
            hexUnit(c, p, s, 500f, 215f, body, 0xFF0C0D10.toInt(), 0, red, intArrayOf(0xFFC8242C.toInt(), 0xFFF0A030.toInt(), 0xFF2A2C34.toInt()), false)
            glove(c, p, s, 250f, 1f); glove(c, p, s, 750f, -1f)
            c.drawText("LEFT", 250f, 620f, type(40f)); c.drawText("RIGHT", 750f, 620f, type(40f)); c.drawText("TAP TO", 500f, 800f, type(26f, CAPTION)); c.drawText("PUNCH", 500f, 832f, type(26f, CAPTION))
        },
    )
}

/** The ball with four keys under the fingers for the kind of pitch, and the bat. */
private fun ballAndBat(body: Int, trim: Int): HhSkin {
    val red = 0xFFC8282C.toInt(); val gold = 0xFFF0B428.toInt()
    fun finger(i: Int) = round(90f + i * 100f, 650f + (if (i == 0 || i == 3) 22f else 0f), 40f, listOf(0xFFD8443C.toInt(), 0xFFF0B428.toInt(), 0xFF38A060.toInt(), 0xFF3A62D0.toInt())[i], 1 shl (16 + i), "", INK)
    return HhSkin(
        1000f, 1120f, DARK, screen = RectF(), bezel = 0, bezelPad = 0f, menu = PointF(500f, 1072f),
        controls = unitKeys(gold, darker(body)) + (0..3).map { finger(it) } + listOf(
            act(110f, 960f, 170f, 100f, 0xFF38A060.toInt(), 1 shl 20, "SOFT", 32f), act(295f, 960f, 170f, 100f, gold, 1 shl 21, "MEDIUM", 32f, INK), act(480f, 960f, 170f, 100f, red, 1 shl 22, "HARD", 32f),
            act(800f, 930f, 300f, 140f, red, 1 shl 23, "SWING", 48f), act(800f, 1050f, 220f, 72f, 0xFF3A62D0.toInt(), 1 shl 24, "BUNT", 32f)),
        drawBody = { c, p, s ->
            hexUnit(c, p, s, 500f, 215f, body, darker(body), 0, trim, intArrayOf(0xFF78C0EC.toInt(), 0xFFDCEEF8.toInt(), 0xFF3C9048.toInt()), false)
            shell(c, p, s, Path().apply { addCircle(240f, 680f, 214f, Path.Direction.CW) }, 466f, 894f, 0xFFF4F2EA.toInt(), 0xFFB8B4A6.toInt())
            s.color = red; s.strokeWidth = 7f; c.drawArc(-110f, 520f, 130f, 840f, -52f, 104f, false, s); c.drawArc(350f, 520f, 590f, 840f, 128f, 104f, false, s)
            c.save(); c.rotate(28f, 790f, 630f)
            shell(c, p, s, Path().apply { moveTo(768f, 880f); lineTo(772f, 700f); cubicTo(770f, 620f, 744f, 560f, 744f, 460f); quadTo(744f, 410f, 790f, 410f); quadTo(836f, 410f, 836f, 460f); cubicTo(836f, 560f, 810f, 620f, 808f, 700f); lineTo(812f, 880f); close() }, 410f, 880f, trim, darker(trim))
            p.color = body; c.drawRect(768f, 740f, 812f, 860f, p); shell(c, p, s, box(756f, 860f, 824f, 890f, 12f), 860f, 890f, trim, darker(trim)); c.restore()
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

/** Two pads and the slot the player cards are drawn through; this is player 1's pad. */
private fun soccerPads(): HhSkin {
    val blue = 0xFF1C3E9C.toInt(); val edge = 0xFF0E2260.toInt(); val white = 0xFFF2F3F6.toInt()
    fun k(x: Float, y: Float, col: Int, bit: Int, l: String) = Control(Kind.BUTTON, x, y, 62f, bw = 124f, bh = 124f, form = Form.PILL, color = col, base = edge, bit = bit, face = l, faceSize = 52f)
    return HhSkin(
        1000f, 900f, DARK, screen = RectF(), bezel = 0, bezelPad = 0f, menu = PointF(500f, 850f),
        controls = listOf(
            Control(Kind.BUTTON, 500f, 160f, 100f, bw = 520f, bh = 220f, clear = true, bit = CARD_SLOT),
            Control(Kind.STICK, 240f, 580f, 134f, color = 0xFF2A2D36.toInt(), base = edge, pad = Pad.CROSS, dirs = intArrayOf(4, 8, 1, 2)),
            k(760f, 470f, 0xFFD8342C.toInt(), 0x10, "S"), k(650f, 580f, 0xFFF0B428.toInt(), 0x40, "G"), k(870f, 580f, 0xFF38A060.toInt(), 0x80, "L"), k(760f, 690f, 0xFF3A7AE0.toInt(), 0x20, "P")),
        drawBody = { c, p, s ->
            // the reader, a card in its slot
            c.save(); c.rotate(-4f, 500f, 100f); shell(c, p, s, box(390f, 14f, 610f, 190f, 12f), 14f, 190f, 0xFF3C9048.toInt(), white); p.color = white; c.drawCircle(500f, 84f, 36f, p); p.color = INK; c.drawCircle(500f, 84f, 12f, p); c.restore()
            shell(c, p, s, box(240f, 130f, 760f, 280f, 34f), 130f, 280f, white, 0xFFA8ACB8.toInt()); p.color = INK; c.drawRoundRect(300f, 150f, 700f, 170f, 8f, 8f, p); p.color = blue; c.drawRect(243f, 226f, 757f, 250f, p)
            c.drawText("TAP TO SCAN A CARD", 500f, 212f, type(28f, INK))
            shell(c, p, s, Path().apply { moveTo(220f, 370f); lineTo(780f, 370f); cubicTo(960f, 370f, 990f, 560f, 976f, 700f); cubicTo(966f, 820f, 850f, 830f, 780f, 780f); lineTo(220f, 780f); cubicTo(150f, 830f, 34f, 820f, 24f, 700f); cubicTo(10f, 560f, 40f, 370f, 220f, 370f); close() }, 370f, 810f, blue, edge)
            s.color = 0x50FFFFFF; s.strokeWidth = 5f; c.drawCircle(500f, 575f, 66f, s); c.drawLine(500f, 400f, 500f, 750f, s)
        },
    )
}
