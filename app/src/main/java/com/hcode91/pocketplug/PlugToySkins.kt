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
 * European microphone, the second ping pong game and the first fishing rod, which had none to go by yet. No makers' names, game logos or characters.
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
    "epo_pabj" -> kanaBook(false, true)
    "epo_dtcj" -> headPropeller()
    "epo_epp", "epo_epps", "epo_epp2", "epo_epp3" -> pingPong(id)
    "epo_ebox" -> boxingGloves()
    "epo_esdx" -> ballAndBat(false)
    "epo_esht" -> ballAndBat(true)
    "epo_fish" -> fishingRod(0xFF2C6E3C.toInt())
    "epo_efdx" -> reelRod()
    "epo_es2j" -> soccerPads()
    "epo_golf" -> golfClub(false)
    "epo_rgfj" -> golfClub(true)
    "epo_stad" -> homeRunBat()
    "epo_strk" -> kickSensors()
    "epo_tenn" -> tennisRackets()
    "epo_quiz" -> quizMats()
    "epo_tetr" -> blockPads()
    "epo_tfit" -> fitnessRackets()
    "epo_tfp2" -> friendMats(0)
    "epo_tp2s" -> friendMats(1)
    "epo_tp2p" -> friendMats(2)
    "epo_sdb" -> rollingBalls()
    "epo_ntpj" -> pianoComputer()
    "epo_sskj", "epo_ssk2" -> barAndMat(id == "epo_ssk2")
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
private fun kanaBook(drums: Boolean, honey: Boolean = false): HhSkin {
    val case = if (drums) 0xFF2A9CDC.toInt() else if (honey) 0xFFF4DC30.toInt() else 0xFFF0F1F6.toInt(); val edge = if (drums) 0xFF0E5C8C.toInt() else if (honey) 0xFFA88E0C.toInt() else 0xFFA8ACBC.toInt(); val yellow = if (honey) SNOW else 0xFFF2CC1C.toInt(); val red = if (honey) 0xFF8E44C0.toInt() else 0xFFDC2C34.toInt(); val navy = if (honey) 0xFF3E8E3A.toInt() else 0xFF24409A.toInt()
    val socket = if (honey) 0xFF1E5220.toInt() else 0xFF182C70.toInt()
    val cols = if (drums) intArrayOf(0xFFE87A28.toInt(), 0xFF2A3646.toInt(), 0xFFE878B4.toInt(), 0xFF7A56C0.toInt(), 0xFF2A62C8.toInt(), 0xFF3AA4E0.toInt(), 0xFF1E9450.toInt(), 0xFF6CB83A.toInt(), 0xFF8E8430.toInt(), 0xFFF08A2A.toInt(), 0xFFDC3040.toInt())
        else if (honey) intArrayOf(0xFF8C68B4.toInt(), 0xFF607088.toInt(), 0xFFE04C90.toInt(), 0xFF8C50A8.toInt(), 0xFF4858B8.toInt(), 0xFF2C88C8.toInt(), 0xFF189C88.toInt(), 0xFF4CA050.toInt(), 0xFF98884C.toInt(), 0xFFE08C30.toInt(), 0xFFDC4048.toInt())
        else intArrayOf(0xFF8C8AA4.toInt(), 0xFFD85868.toInt(), 0xFFE06C9C.toInt(), 0xFFB060B0.toInt(), 0xFF7C7CC8.toInt(), 0xFF6CA8DC.toInt(), 0xFF2EA48C.toInt(), 0xFF5CBC5C.toInt(), 0xFFA08C3C.toInt(), 0xFFF0A048.toInt(), 0xFFDC4058.toInt())
    val rows = PAGE.split(' ').map { it.split(',') }.chunked(11)
    fun x(i: Int) = 98f + i * 80.4f
    fun y(j: Int) = 180f + j * 106f
    val keys = rows.flatMapIndexed { j, r -> r.mapIndexed { i, k -> Control(Kind.BUTTON, x(i), y(j), 38f, bw = 78f, bh = 103f, form = Form.SQUARE, clear = true, bit = k[0].toInt() + 1 shl 24, code = true) } }
    fun strip(cx: Float, cy: Float, w: Float, col: Int, square: Int, t: String, ink: Int = Color.WHITE) = Control(Kind.BUTTON, cx, cy, 32f, bw = w, bh = 66f, form = Form.PILL, color = col, bit = square + 1 shl 24, code = true, face = t, faceSize = 27f, faceColor = ink)
    fun turn(cx: Float, bit: Int) = Control(Kind.BUTTON, cx, 900f, 60f, bw = 130f, bh = 200f, form = Form.PILL, clear = true, bit = bit)
    fun dot(cx: Float, cy: Float, square: Int) = Control(Kind.BUTTON, cx, cy, 30f, color = yellow, base = 0xFFD8D8DC.toInt(), bit = square + 1 shl 24, code = true)
    val below = if (!drums) listOf(
        strip(134f, 718f, 170f, if (honey) 0xFFEC7C2C.toInt() else 0xFFF0A020.toInt(), 0, "WRITE"), strip(316f, 718f, 170f, if (honey) 0xFF44A83C.toInt() else 0xFF9CCC2C.toInt(), 2, "PICTURE"), strip(504f, 718f, 184f, if (honey) 0xFF28A8DC.toInt() else 0xFF4A9CD8.toInt(), 4, "MENU"), strip(690f, 718f, 166f, if (honey) 0xFFD8A830.toInt() else 0xFFF2B830.toInt(), 7, "HINT"), strip(870f, 718f, 172f, if (honey) 0xFFE04030.toInt() else red, 13, "ACTION"),
        Control(Kind.STICK, 128f, 908f, 86f, color = red, base = socket, pad = Pad.BALL, knob = 0.6f, eightWay = false, dirs = intArrayOf(0x20000, 0x40000, 0, 0)),
        turn(312f, 0x10000), turn(608f, 0x8000),
        round(748f, 960f, 52f, yellow, 0x4000, "BACK", socket, 25f), round(882f, 920f, 62f, red, 0x2000, "OK", socket, 27f),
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
            p.color = if (drums) SNOW else if (honey) 0xFFA8642C.toInt() else 0xFFD8D4EC.toInt(); c.drawRoundRect(44f, 112f, 956f, if (drums) 850f else 760f, 24f, 24f, p)
            if (!drums) { p.color = if (honey) 0xFF3C9C34.toInt() else 0xFF3C2C80.toInt(); c.drawRoundRect(50f, 118f, 950f, 666f, 14f, 14f, p) }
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
                if (honey) {
                    // a honey pot for the lever's foot, and the wheel: a bar with purple grips and a yellow button in its white middle
                    p.color = 0xFF2C5C28.toInt(); c.drawCircle(128f, 930f, 74f, p)
                    c.save(); c.rotate(-2f, 460f, 940f); shell(c, p, s, box(286f, 912f, 634f, 966f, 20f), 912f, 966f, SNOW, 0xFFB4B4B8.toInt()); c.restore()
                    for (gx in listOf(312f, 608f)) shell(c, p, s, box(gx - 64f, 852f, gx + 64f, 1008f, 58f), 852f, 1008f, red, darker(red))
                    p.color = 0x44000000; c.drawCircle(466f, 952f, 92f, p); p.color = SNOW; c.drawCircle(460f, 940f, 92f, p); s.color = 0xFFB4B4B8.toInt(); s.strokeWidth = 5f; c.drawCircle(460f, 940f, 92f, s); p.color = 0xFFF8C420.toInt(); c.drawCircle(460f, 940f, 60f, p); p.color = 0x50FFFFFF; c.drawCircle(442f, 920f, 18f, p)
                } else {
                // the wheel: grey, open at the top, with yellow grips
                s.strokeCap = Paint.Cap.ROUND
                val w = Path().apply { moveTo(312f, 850f); cubicTo(306f, 1040f, 400f, 1048f, 460f, 1048f); cubicTo(520f, 1048f, 614f, 1040f, 608f, 850f) }
                c.save(); c.translate(8f, 14f); s.color = 0x55000000; s.strokeWidth = 74f; c.drawPath(w, s); c.restore(); s.color = 0xFF9A9CA0.toInt(); s.strokeWidth = 72f; c.drawPath(w, s)
                s.color = yellow; for (gx in listOf(312f, 608f)) c.drawLine(gx, 848f, gx, 912f, s)
                s.strokeCap = Paint.Cap.BUTT
                p.color = 0xFF9A9CA0.toInt(); c.drawCircle(460f, 960f, 84f, p); p.color = 0xFF4CA8DC.toInt(); c.drawCircle(460f, 956f, 66f, p); p.color = SNOW; c.drawCircle(460f, 966f, 48f, p)
                }
                val gy = if (honey) 946f else 896f; val gi = if (honey) Color.WHITE else 0xFF7A6408.toInt(); c.drawText("◀", 312f, gy, type(44f, gi)); c.drawText("▶", 608f, gy, type(44f, gi))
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

/** The golf unit with a compass dial round its lens, lime-green on the [later] game, darker with yellow and blue keys on the first, and the driver that is swung over it. */
private fun golfClub(later: Boolean): HhSkin {
    val lime = if (later) 0xFF62D24A.toInt() else 0xFF24904C.toInt(); val deep = if (later) 0xFF2E8424.toInt() else 0xFF0F5428.toInt(); val white = 0xFFF4F5F4.toInt(); val red = 0xFFD8302A.toInt(); val ink = 0xFF16171B.toInt(); val sun = 0xFFF4DC78.toInt(); val sky = 0xFF4C6CCC.toInt()
    return HhSkin(
        1000f, 1040f, DARK, screen = RectF(), bezel = 0, bezelPad = 0f, menu = PointF(555f, 1000f),
        controls = listOf(
            Control(Kind.STICK, 330f, 370f, 108f, color = if (later) white else sun, base = deep, pad = Pad.KEYS, eightWay = false, dirs = if (later) intArrayOf(4, 8, 0x10, 0x20) else intArrayOf(4, 8, 0x20, 0x10)),
            pill(652f, 408f, 124f, 124f, if (later) red else sun, 1, "OK", 44f, if (later) Color.WHITE else INK), pill(752f, 296f, 104f, 104f, if (later) white else sky, 2, "BACK", 27f, if (later) INK else Color.WHITE),
            act(770f, 640f, 330f, 104f, 0xFF38A060.toInt(), 1 shl 16, "SOFT", 42f), act(770f, 770f, 330f, 104f, 0xFFF0B428.toInt(), 1 shl 17, "MEDIUM", 42f, INK), act(770f, 900f, 330f, 104f, red, 1 shl 18, "HARD", 42f)),
        drawBody = { c, p, s ->
            val o = Path().apply { moveTo(350f, 26f); quadTo(360f, 14f, 380f, 14f); lineTo(620f, 14f); quadTo(640f, 14f, 650f, 26f); lineTo(842f, 252f); quadTo(858f, 276f, 846f, 302f); lineTo(752f, 480f); quadTo(740f, 502f, 712f, 502f); lineTo(288f, 502f); quadTo(260f, 502f, 248f, 480f); lineTo(154f, 302f); quadTo(142f, 276f, 158f, 252f); close() }
            shell(c, p, s, o, 14f, 502f, lime, deep)
            // the dial, its marks and the lens
            p.color = 0xFF9CB0B4.toInt(); c.drawCircle(500f, 148f, 118f, p); p.color = 0xFF2A5A50.toInt(); c.drawCircle(500f, 148f, 104f, p); p.color = 0xFF9CB0B4.toInt(); c.drawCircle(500f, 148f, 76f, p)
            s.color = white; for (k in 0 until 24) { val a = Math.toRadians(k * 15.0); val q = if (k % 6 == 0) 78f else 88f; s.strokeWidth = if (k % 6 == 0) 6f else 4f; c.drawLine(500f + q * Math.cos(a).toFloat(), 148f + q * Math.sin(a).toFloat(), 500f + 102f * Math.cos(a).toFloat(), 148f + 102f * Math.sin(a).toFloat(), s) }
            p.color = ink; c.drawCircle(500f, 148f, 48f, p); p.color = 0xFF3A3E48.toInt(); c.drawCircle(500f, 148f, 24f, p); p.color = 0x66FFFFFF; c.drawCircle(484f, 132f, 10f, p)
            // the slide switches between the keys
            for ((x, y) in listOf(500f to 316f, 500f to 404f)) { p.color = if (later) 0xFF7C1410.toInt() else darker(sky); c.drawRoundRect(x - 24f, y - 30f, x + 24f, y + 34f, 12f, 12f, p); p.color = if (later) red else sky; c.drawRoundRect(x - 24f, y - 34f, x + 24f, y + 28f, 12f, 12f, p); p.color = 0x40FFFFFF; c.drawRoundRect(x - 16f, y - 28f, x + 16f, y - 14f, 6f, 6f, p) }
            // the club
            c.save(); c.rotate(24f, 330f, 760f)
            shell(c, p, s, Path().apply { moveTo(312f, 560f); lineTo(350f, 560f); lineTo(344f, 800f); lineTo(318f, 800f); close() }, 560f, 800f, ink, 0xFF050506.toInt()); s.color = 0xFF44474F.toInt(); s.strokeWidth = 4f; for (k in 0 until 15) c.drawLine(314f, 574f + k * 15f, 348f, 566f + k * 15f, s)
            shell(c, p, s, box(320f, 796f, 342f, 900f, 8f), 796f, 900f, ink, 0xFF050506.toInt()); c.restore()
            shell(c, p, s, Path().apply { moveTo(246f, 868f); cubicTo(180f, 850f, 70f, 880f, 66f, 930f); cubicTo(64f, 976f, 140f, 1010f, 220f, 1010f); cubicTo(300f, 1008f, 340f, 950f, 318f, 902f); quadTo(300f, 874f, 246f, 868f); close() }, 860f, 1010f, if (later) 0xFF22242A.toInt() else 0xFF242C6C.toInt(), if (later) 0xFF08080A.toInt() else 0xFF101438.toInt())
            p.color = 0xFFB4B8BE.toInt(); c.drawPath(Path().apply { moveTo(308f, 900f); cubicTo(330f, 940f, 296f, 996f, 216f, 1000f); cubicTo(220f, 950f, 260f, 916f, 308f, 900f); close() }, p)
            p.color = 0xFFF6F6F2.toInt(); c.drawCircle(440f, 972f, 40f, p); p.color = 0x22000000; for ((x, y) in listOf(428f to 958f, 448f to 954f, 436f to 976f, 456f to 974f, 444f to 992f)) c.drawCircle(x, y, 5f, p)
        },
    )
}

/** The yellow stand with half a unicycle on it: a saddle with its orange keys, a black tyre on white spokes, orange pedals. */
private fun pedalUnit(): HhSkin {
    val yellow = 0xFFF8D810.toInt(); val gold = 0xFFB08A00.toInt(); val orange = 0xFFF08A18.toInt(); val black = 0xFF1C1E24.toInt()
    fun side(x: Float, bit: Int, form: Form) = Control(Kind.BUTTON, x, 130f, 70f, bw = 150f, bh = 130f, form = form, color = orange, base = 0xFF8C4A04.toInt(), bit = bit)
    return HhSkin(
        1000f, 1080f, DARK, screen = RectF(), bezel = 0, bezelPad = 0f, menu = PointF(910f, 60f),
        controls = listOf(
            side(290f, 0x20, Form.ARROW_LEFT), side(710f, 0x10, Form.ARROW_RIGHT),
            Control(Kind.BUTTON, 500f, 130f, 74f, bw = 220f, bh = 116f, form = Form.PILL, color = orange, bit = 8, face = "JUMP / OK", faceSize = 36f, faceColor = Color.WHITE),
            act(170f, 990f, 260f, 112f, 0xFF2F9A48.toInt(), 1 shl 16, "BACK", 40f), act(500f, 990f, 340f, 124f, orange, 1 shl 17, "PEDAL", 50f), act(830f, 990f, 260f, 112f, 0xFFE03C30.toInt(), 1 shl 18, "FAST", 40f)),
        drawBody = { c, p, s ->
            // the base with its picture, a plain beach
            shell(c, p, s, box(220f, 740f, 780f, 910f, 34f), 740f, 910f, yellow, gold)
            c.save(); c.clipPath(box(262f, 776f, 738f, 886f, 14f)); c.drawColor(0xFF58B8E8.toInt()); p.color = 0xFF2F9A48.toInt(); c.drawOval(200f, 846f, 560f, 960f, p); c.drawOval(480f, 836f, 860f, 960f, p); p.color = 0xFFE03C50.toInt(); for (x in intArrayOf(330, 520, 660)) { p.color = 0xFF1F7A30.toInt(); c.drawArc(x - 38f, 796f, x + 38f, 872f, 0f, 180f, true, p); p.color = 0xFFE8384C.toInt(); c.drawArc(x - 30f, 800f, x + 30f, 862f, 0f, 180f, true, p) }; c.restore()
            // the tyre
            p.color = 0x55000000; c.drawCircle(510f, 556f, 236f, p); p.color = black; c.drawCircle(500f, 540f, 234f, p); s.color = 0xFF3C404A.toInt(); s.strokeWidth = 5f; c.drawCircle(500f, 540f, 214f, s)
            p.color = 0xFFF2F2F0.toInt(); c.drawCircle(500f, 540f, 176f, p); p.color = 0xFFC4C6CA.toInt()
            for (k in 0 until 12) { c.save(); c.rotate(k * 30f, 500f, 540f); c.drawPath(Path().apply { moveTo(490f, 480f); lineTo(510f, 480f); lineTo(530f, 384f); lineTo(470f, 384f); close() }, p); c.restore() }
            // the fork from the saddle, the crank and the pedals
            shell(c, p, s, Path().apply { moveTo(446f, 200f); lineTo(554f, 200f); lineTo(536f, 560f); quadTo(500f, 600f, 464f, 560f); close() }, 200f, 580f, yellow, gold)
            c.save(); c.rotate(-32f, 500f, 540f); shell(c, p, s, box(476f, 400f, 524f, 680f, 22f), 400f, 680f, orange, 0xFF9A5204.toInt()); shell(c, p, s, box(500f, 374f, 660f, 432f, 16f), 374f, 432f, orange, 0xFF9A5204.toInt()); shell(c, p, s, box(340f, 648f, 500f, 706f, 16f), 648f, 706f, orange, 0xFF9A5204.toInt()); c.restore()
            p.color = 0xFFFFB040.toInt(); c.drawCircle(500f, 540f, 34f, p); s.color = 0xFF9A5204.toInt(); s.strokeWidth = 5f; c.drawCircle(500f, 540f, 34f, s)
            // the saddle
            shell(c, p, s, Path().apply { moveTo(230f, 30f); lineTo(770f, 30f); cubicTo(850f, 30f, 860f, 220f, 780f, 226f); cubicTo(660f, 232f, 620f, 250f, 500f, 250f); cubicTo(380f, 250f, 340f, 232f, 220f, 226f); cubicTo(140f, 220f, 150f, 30f, 230f, 30f); close() }, 30f, 250f, yellow, gold)
        },
    )
}

/** The orange unit and two grips with a hand hole and five yellow bells each, a red and a blue one. */
private fun shakers(): HhSkin {
    val orange = 0xFFF49A20.toInt(); val mint = 0xFFB8ECC8.toInt(); val pink = 0xFFF8A0B4.toInt(); val yellow = 0xFFF8CC18.toInt()
    fun grip(c: Canvas, p: Paint, s: Paint, x: Float, col: Int, edge: Int, name: String) {
        for (k in -2..2) { val a = Math.toRadians(270.0 + k * 34); val bx = x + 200f * Math.cos(a).toFloat(); val by = 706f + 206f * Math.sin(a).toFloat()
            p.color = 0x44000000; c.drawCircle(bx + 6f, by + 10f, 44f, p); p.color = yellow; c.drawCircle(bx, by, 44f, p); s.color = 0xFFA07C00.toInt(); s.strokeWidth = 5f; c.drawLine(bx - 42f, by, bx + 42f, by, s); p.color = 0xFF5A4400.toInt(); c.drawCircle(bx, by + 18f, 8f, p); p.color = 0x70FFFFFF; c.drawCircle(bx - 14f, by - 18f, 10f, p) }
        val o = Path().apply { fillType = Path.FillType.EVEN_ODD; moveTo(x - 190f, 880f); lineTo(x - 190f, 700f); cubicTo(x - 180f, 560f, x - 80f, 530f, x, 530f); cubicTo(x + 80f, 530f, x + 180f, 560f, x + 190f, 700f); lineTo(x + 190f, 880f); quadTo(x + 190f, 910f, x + 160f, 910f); lineTo(x - 160f, 910f); quadTo(x - 190f, 910f, x - 190f, 880f); close()
            addRoundRect(x - 128f, 690f, x + 128f, 836f, 34f, 34f, Path.Direction.CW) }
        shell(c, p, s, o, 530f, 910f, col, edge)
        // the hold's finger grooves and the label over it
        p.color = edge; for (k in -1..1) c.drawOval(x + k * 66f - 26f, 828f, x + k * 66f + 26f, 850f, p)
        p.color = 0xFFF8E070.toInt(); c.drawPath(box(x - 126f, 578f, x + 126f, 668f, 30f), p); c.drawText(name, x + 0f, 768f, type(40f, CAPTION))
    }
    return HhSkin(
        1000f, 940f, DARK, screen = RectF(), bezel = 0, bezelPad = 0f, menu = PointF(500f, 470f),
        controls = unitKeys(pink, 0xFFB46408.toInt(), "OK", mint) + listOf(
            Control(Kind.BUTTON, 250f, 770f, 130f, bw = 380f, bh = 280f, form = Form.SOFT, bit = 1 shl 16, clear = true), Control(Kind.BUTTON, 750f, 770f, 130f, bw = 380f, bh = 280f, form = Form.SOFT, bit = 1 shl 17, clear = true),
            Control(Kind.BUTTON, 250f, 623f, 36f, bw = 210f, bh = 74f, form = Form.PILL, color = 0xFFE03028.toInt(), bit = 1 shl 18, face = "BUTTON", faceSize = 30f, faceColor = Color.WHITE),
            Control(Kind.BUTTON, 750f, 623f, 36f, bw = 210f, bh = 74f, form = Form.PILL, color = 0xFFE03028.toInt(), bit = 1 shl 19, face = "BUTTON", faceSize = 30f, faceColor = Color.WHITE)),
        drawBody = { c, p, s ->
            hexUnit(c, p, s, 500f, 215f, orange, 0xFFB46408.toInt(), 0, pink, intArrayOf(0xFF8CDC90.toInt(), 0xFFF8F0A0.toInt(), 0xFF50B860.toInt()), false)
            grip(c, p, s, 250f, 0xFFD42A30.toInt(), 0xFF86141A.toInt(), "SHAKE"); grip(c, p, s, 750f, 0xFF2C3C8C.toInt(), 0xFF141C4C.toInt(), "SHAKE")
        },
    )
}

/** Two great mahjong tiles side by side: the one-of-circles is the dial, the seven circles of the other are the keys. */
private fun mahjongPad(): HhSkin {
    val ivory = 0xFFF6F5F2.toInt(); val side = 0xFFC9C4DC.toInt(); val gold = 0xFFB08C2C.toInt(); val navy = 0xFF20223C.toInt(); val red = 0xFFC8242C.toInt()
    class K(val x: Float, val y: Float, val bit: Int, val t: String, val col: Int)
    val keys = listOf(K(596f, 112f, 0x10, "KAN", navy), K(746f, 150f, 0x20, "CHI", navy), K(896f, 188f, 0x40, "PON", navy),
        K(656f, 374f, 4, "RIICHI", red), K(836f, 374f, 8, "WIN", red), K(656f, 540f, 1, "CANCEL", red), K(836f, 540f, 2, "OK", red))
    fun rings(c: Canvas, p: Paint, x: Float, y: Float, r: Float, col: Int) {
        p.color = 0xFF2A2C48.toInt(); c.drawCircle(x, y + 7f, r + 5f, p); p.color = Color.WHITE; c.drawCircle(x, y, r, p); p.color = col; c.drawCircle(x, y, r * .86f, p); p.color = Color.WHITE
        for (k in 0 until 6) { val a = Math.toRadians(k * 60.0 + 30); c.drawCircle(x + r * .58f * Math.cos(a).toFloat(), y + r * .58f * Math.sin(a).toFloat(), r * .22f, p) }
        c.drawCircle(x, y, r * .3f, p); p.color = col; c.drawCircle(x, y, r * .17f, p)
    }
    return HhSkin(
        1000f, 760f, DARK, screen = RectF(), bezel = 0, bezelPad = 0f, menu = PointF(250f, 600f),
        controls = listOf(
            Control(Kind.BUTTON, 140f, 340f, 90f, bw = 190f, bh = 380f, form = Form.SOFT, clear = true, bit = 1 shl 17), Control(Kind.BUTTON, 360f, 340f, 90f, bw = 190f, bh = 380f, form = Form.SOFT, clear = true, bit = 1 shl 16)) +
            keys.map { Control(Kind.BUTTON, it.x, it.y, 66f, bit = it.bit, clear = true) },
        drawBody = { c, p, s ->
            for (x0 in floatArrayOf(14f, 508f)) {
                shell(c, p, s, box(x0, 26f, x0 + 478f, 744f, 40f), 26f, 744f, gold, 0xFF6C5210.toInt()); p.color = side; c.drawRoundRect(x0, 26f, x0 + 478f, 716f, 40f, 40f, p); p.color = ivory; c.drawRoundRect(x0, 22f, x0 + 478f, 668f, 40f, 40f, p)
            }
            // the dial: petals round a red flower
            p.color = navy; c.drawCircle(250f, 344f, 214f, p); p.color = Color.WHITE; c.drawCircle(250f, 338f, 206f, p); p.color = navy; c.drawCircle(250f, 338f, 194f, p); p.color = Color.WHITE
            for (k in 0 until 14) { c.save(); c.rotate(k * 360f / 14, 250f, 338f); c.drawPath(Path().apply { moveTo(250f, 232f); cubicTo(214f, 214f, 216f, 168f, 238f, 160f); lineTo(250f, 174f); lineTo(262f, 160f); cubicTo(284f, 168f, 286f, 214f, 250f, 232f); close() }, p); c.restore() }
            c.drawCircle(250f, 338f, 112f, p); p.color = red; c.drawCircle(250f, 338f, 104f, p); p.color = Color.WHITE
            for (k in 0 until 16) { val a = Math.toRadians(k * 22.5); c.drawCircle(250f + 78f * Math.cos(a).toFloat(), 338f + 78f * Math.sin(a).toFloat(), 13f, p) }
            c.drawCircle(250f, 338f, 52f, p); p.color = red; c.drawCircle(250f, 338f, 42f, p); p.color = Color.WHITE; for (k in 0 until 8) { val a = Math.toRadians(k * 45.0); c.drawCircle(250f + 26f * Math.cos(a).toFloat(), 338f + 26f * Math.sin(a).toFloat(), 8f, p) }
            val g = type(60f, 0xFF8C8CA0.toInt()); c.drawText("◀", 70f, 104f, g); c.drawText("▶", 430f, 104f, g)
            for (k in keys) { rings(c, p, k.x, k.y, 58f, k.col); c.drawText(k.t, k.x, k.y + 92f, type(27f, INK)) }
        },
    )
}

/** The long dance mat for two: the first game's orange tartan with a yellow edge, or the second one's blue tartan in a white and pink one. */
private fun stageMat(plus: Boolean): HhSkin {
    val cols = if (plus) intArrayOf(0xFFF080C0.toInt(), 0xFF84CC3C.toInt(), 0xFF6A2C98.toInt(), 0xFFF88818.toInt()) else intArrayOf(0xFFF494A4.toInt(), 0xFF2E9A2C.toInt(), 0xFF7C3C90.toInt(), 0xFFF49038.toInt())
    val rim = if (plus) 0xFFF088B0.toInt() else 0xFFF0801C.toInt(); val band = if (plus) 0xFFF8F6F2.toInt() else 0xFFFCE490.toInt(); val cloth = if (plus) 0xFF3C74D0.toInt() else 0xFFF07820.toInt()
    fun x(i: Int) = 148f + i * 226f + (if (i > 1) 26f else 0f)
    return HhSkin(
        1000f, 640f, DARK, screen = RectF(), bezel = 0, bezelPad = 0f, menu = PointF(500f, 566f),
        controls = (0..3).map { Control(Kind.BUTTON, x(it), 352f, 104f, bw = 216f, bh = 300f, form = Form.OVAL, clear = true, bit = 1 shl it) },
        drawBody = { c, p, s ->
            // the unit clipped to the far edge
            val pink = 0xFFF4A4BC.toInt(); shell(c, p, s, box(410f, 10f, 590f, 130f, 56f), 10f, 130f, pink, 0xFFB46480.toInt()); p.color = 0xFF16171B.toInt(); c.drawRoundRect(462f, 46f, 538f, 62f, 8f, 8f, p); p.color = 0xFF6CB4E0.toInt(); c.drawCircle(500f, 32f, 9f, p)
            shell(c, p, s, box(12f, 76f, 988f, 628f, 52f), 76f, 628f, rim, darker(rim)); p.color = band; c.drawRoundRect(24f, 88f, 976f, 616f, 42f, 42f, p)
            c.save(); c.clipPath(box(48f, 118f, 952f, 588f, 26f)); c.drawColor(cloth); p.color = if (plus) 0x5CFFFFFF else 0x60FFE060
            for (k in 0..12) c.drawRect(20f + k * 80f, 100f, 56f + k * 80f, 600f, p); for (k in 0..6) c.drawRect(40f, 110f + k * 80f, 960f, 146f + k * 80f, p)
            s.color = if (plus) 0xFFF8E850.toInt() else 0xFFF8F4C0.toInt(); s.strokeWidth = 4f; for (k in 0..12) c.drawLine(78f + k * 80f, 100f, 78f + k * 80f, 600f, s); for (k in 0..6) c.drawLine(40f, 168f + k * 80f, 960f, 168f + k * 80f, s); c.restore()
            for (i in 0..3) {
                val o = Path().apply { addOval(x(i) - 106f, 202f, x(i) + 106f, 502f, Path.Direction.CW) }
                p.color = cols[i]; c.drawPath(o, p); s.color = if (plus) 0xB0FFFFFF.toInt() else 0xFF40202C.toInt(); s.strokeWidth = 5f; c.drawPath(o, s)
                p.color = 0x50FFFFFF; for (d in intArrayOf(-1, 1)) { c.drawOval(x(i) + d * 36f - 27f, 296f, x(i) + d * 36f + 27f, 414f, p); for (t in 0 until 4) c.drawCircle(x(i) + d * (20f + t * 12f), 282f + t * 5f, 8f, p) }
                c.drawText(if (i % 2 == 0) "CHOOSE" else "OK", x(i), 462f, type(28f, Color.WHITE))
            }
            for ((a, t) in listOf(261f to "1P", 739f to "2P")) { p.color = if (a < 500f) 0xFFE0407C.toInt() else 0xFF3CA0DC.toInt(); c.drawRoundRect(a - 52f, 138f, a + 52f, 186f, 24f, 24f, p); c.drawText(t, a, 174f, type(34f, Color.WHITE)) }
        },
    )
}

/** Where the sixty keys of the card reader's sheet sit, right to left as the kana run: a number, its kana and the letter or figure of its other layer. */
private const val SHEET = "50,ゃ,A 45,わ,B 40,ら,C 35,や,D 30,ま,E 25,は,F 20,な,G 15,た,H 10,さ,I 5,か,J 0,あ,K " +
    "51,ゅ,L 46,を,M 41,り,N 36,゛,O 31,み,P 26,ひ,Q 21,に,R 16,ち,S 11,し,T 6,き,U 1,い,V " +
    "52,ょ,W 47,ん,X 42,る,Y 37,ゆ,Z 32,む, 27,ふ, 22,ぬ, 17,つ, 12,す, 7,く, 2,う, " +
    "53,っ,0 48,ー,1 43,れ,2 38,゜,3 33,め,4 28,へ,5 23,ね,6 18,て,7 13,せ,8 8,け,9 3,え,10 " +
    "54,, 49,, 44,ろ,12 39,よ,13 34,も,14 29,ほ,15 24,の,16 19,と,17 14,そ,18 9,こ,19 4,お,20"

/** The pink learning board: sixty coloured squares, a strip of five words, a red card reader between two strawberries and two round keys. */
private fun cardKitchen(): HhSkin {
    val pink = 0xFFF8B4D0.toInt(); val rose = 0xFFD8407C.toInt(); val edge = 0xFFA82C5C.toInt(); val red = 0xFFE0202C.toInt(); val white = 0xFFFFFAFC.toInt()
    val cols = intArrayOf(0xFF8C3C80.toInt(), 0xFF806070.toInt(), 0xFFD0285C.toInt(), 0xFF6C3C90.toInt(), 0xFF40408C.toInt(), 0xFF5088CC.toInt(), 0xFF2C9C84.toInt(), 0xFF6CB040.toInt(), 0xFFA88830.toInt(), 0xFFF08828.toInt(), 0xFFD83058.toInt())
    val keys = SHEET.split(' ').map { it.split(',') }.chunked(11)
    fun x(i: Int) = 102f + i * 79.6f
    fun y(j: Int) = 178f + j * 100f
    fun code(n: Int) = n + 1 shl 24
    fun strip(cx: Float, w: Float, n: Int, col: Int, t: String, ink: Int = Color.WHITE) = Control(Kind.BUTTON, cx, 706f, 32f, bw = w, bh = 66f, form = Form.PILL, color = col, bit = code(n), code = true, face = t, faceSize = 27f, faceColor = ink)
    return HhSkin(
        1000f, 1130f, DARK, screen = RectF(), bezel = 0, bezelPad = 0f, menu = PointF(786f, 846f),
        controls = keys.flatMapIndexed { j, r -> r.mapIndexed { i, k -> Control(Kind.BUTTON, x(i), y(j), 38f, bw = 78f, bh = 97f, form = Form.SQUARE, clear = true, bit = code(k[0].toInt()), code = true) } } + listOf(
            strip(145f, 166f, 55, 0xFFF08828.toInt(), "WRITE"), strip(323f, 170f, 56, 0xFF6CB040.toInt(), "PICTURE"), strip(505f, 172f, 57, 0xFFF078A8.toInt(), "MENU"), strip(683f, 162f, 58, 0xFFA8CC30.toInt(), "HINT", 0xFF3C5400.toInt()), strip(857f, 166f, 59, red, "ACTION"),
            Control(Kind.BUTTON, 400f, 910f, 100f, bw = 320f, bh = 270f, form = Form.SOFT, clear = true, bit = CARD_SLOT),
            Control(Kind.BUTTON, 136f, 950f, 92f, bit = 0x10000, clear = true), Control(Kind.BUTTON, 660f, 950f, 92f, bit = 0x8000, clear = true),
            round(800f, 978f, 48f, 0xFFF0508C.toInt(), 0x4000, "BACK", edge, 25f), round(906f, 930f, 54f, red, 0x2000, "OK", edge, 27f)),
        drawBody = { c, p, s ->
            // the handle and the case, its corners swelling towards the bottom
            s.color = edge; s.strokeWidth = 62f; c.drawArc(190f, 34f, 810f, 300f, 200f, 140f, false, s); s.color = pink; s.strokeWidth = 52f; c.drawArc(190f, 34f, 810f, 300f, 200f, 140f, false, s)
            shell(c, p, s, Path().apply { moveTo(120f, 74f); lineTo(880f, 74f); quadTo(966f, 74f, 972f, 160f); lineTo(992f, 960f); quadTo(992f, 1112f, 840f, 1116f); quadTo(500f, 1134f, 160f, 1116f); quadTo(8f, 1112f, 8f, 960f); lineTo(28f, 160f); quadTo(34f, 74f, 120f, 74f); close() }, 74f, 1120f, pink, edge)
            c.save(); c.clipPath(Path().apply { moveTo(60f, 790f); lineTo(940f, 790f); quadTo(980f, 800f, 980f, 960f); quadTo(976f, 1098f, 840f, 1102f); quadTo(500f, 1118f, 160f, 1102f); quadTo(24f, 1098f, 20f, 960f); quadTo(20f, 800f, 60f, 790f); close() }); c.drawColor(rose); c.restore()
            p.color = 0xFFF49CC0.toInt(); c.drawRoundRect(48f, 112f, 952f, 754f, 22f, 22f, p); p.color = 0x50FFFFFF; for (j in 0..15) for (i in 0..22) c.drawCircle(60f + i * 40f, 126f + j * 40f, 6f, p)
            p.color = 0xFFF060A0.toInt(); c.drawRoundRect(48f, 660f, 952f, 754f, 22f, 22f, p)
            val kana = type(46f); val latin = type(21f, INK)
            keys.forEachIndexed { j, r -> r.forEachIndexed { i, k ->
                val cx = x(i); val cy = y(j); val move = k[1].isEmpty(); val col = cols[i]
                p.color = Color.WHITE; c.drawRoundRect(cx - 38f, cy - 47f, cx + 38f, cy + 46f, 9f, 9f, p)
                if (move) { p.color = red; c.drawCircle(cx, cy - 12f, 29f, p); c.drawText(if (i == 0) "◀" else "▶", cx, cy + 2f, type(36f)) }
                else { p.color = if (i % 2 == 0 && j == 3 && i < 2) 0xFF9CCC40.toInt() else col; c.drawRoundRect(cx - 35f, cy - 44f, cx + 35f, cy + 16f, 7f, 7f, p); s.color = 0x45FFFFFF; s.strokeWidth = 2f; c.drawLine(cx, cy - 42f, cx, cy + 14f, s); c.drawLine(cx - 33f, cy - 14f, cx + 33f, cy - 14f, s); c.drawText(k[1], cx, cy + 3f, kana) }
                if (!move && k[2].isNotEmpty()) { p.color = if (j < 3) 0xFFFFF4A0.toInt() else 0xFFC4E4F8.toInt(); c.drawRect(cx - 34f, cy + 19f, cx + 34f, cy + 42f, p) }
                c.drawText(if (!move) k[2] else if (i == 0) "BACK" else "11", cx, cy + 38f, if (move && i == 0) type(19f, INK) else latin)
            } }
            // a card in the red reader
            c.save(); c.rotate(-4f, 400f, 840f); shell(c, p, s, box(300f, 772f, 500f, 900f, 12f), 772f, 900f, white, 0xFFD8B8C4.toInt()); p.color = 0xFF58A840.toInt(); c.drawRoundRect(308f, 780f, 492f, 796f, 6f, 6f, p); p.color = red; c.drawOval(376f, 806f, 424f, 852f, p); c.restore()
            shell(c, p, s, Path().apply { moveTo(256f, 848f); quadTo(400f, 826f, 544f, 848f); quadTo(566f, 854f, 556f, 890f); cubicTo(530f, 930f, 520f, 1000f, 500f, 1040f); quadTo(470f, 1076f, 400f, 1076f); quadTo(330f, 1076f, 300f, 1040f); cubicTo(280f, 1000f, 270f, 930f, 244f, 890f); quadTo(234f, 854f, 256f, 848f); close() }, 840f, 1076f, 0xFFD01C40.toInt(), 0xFF800C24.toInt())
            p.color = 0xFF50081A.toInt(); c.drawRoundRect(262f, 866f, 538f, 878f, 6f, 6f, p); val t = type(30f); c.drawText("TAP TO", 400f, 952f, t); c.drawText("SCAN A", 400f, 990f, t); c.drawText("CARD", 400f, 1028f, t)
            for ((bx, a) in listOf(136f to "◀", 660f to "▶")) {
                shell(c, p, s, Path().apply { moveTo(bx, 1050f); cubicTo(bx - 84f, 1010f, bx - 104f, 880f, bx - 40f, 872f); quadTo(bx, 864f, bx + 40f, 872f); cubicTo(bx + 104f, 880f, bx + 84f, 1010f, bx, 1050f); close() }, 870f, 1050f, 0xFFE4202A.toInt(), 0xFF900C14.toInt())
                p.color = 0xFF1C8C64.toInt(); c.drawPath(Path().apply { moveTo(bx - 58f, 868f); lineTo(bx - 20f, 872f); lineTo(bx - 14f, 838f); lineTo(bx + 14f, 838f); lineTo(bx + 20f, 872f); lineTo(bx + 58f, 868f); lineTo(bx + 30f, 896f); lineTo(bx, 884f); lineTo(bx - 30f, 896f); close() }, p)
                p.color = 0xFF400408.toInt(); for ((dx, dy) in listOf(-44f to 920f, 44f to 920f, -22f to 1004f, 22f to 1004f)) c.drawOval(bx + dx - 5f, dy - 8f, bx + dx + 5f, dy + 8f, p); c.drawText(a, bx, 976f, type(58f))
            }
        },
    )
}

/** The mail computer's keys, a row at a time: the number of the key, what is printed large and small, and its width where that isn't one. */
private val MAILKEYS = listOf(
    "1,1,ぬ 2,2,ふ 3,3,あ 4,4,う 9,5,え 10,6,お 11,7,や 12,8,ゆ 13,9,よ 14,0,わ 15,-,ほ 16,^,へ 27,DEL,",
    "17,Q,た 18,W,て 19,E,い 20,R,す 21,T,か 22,Y,ん 23,U,な 24,I,に 28,O,ら 29,P,せ 30,♥,゛",
    "33,A,ち 34,S,と 35,D,し 36,F,は 37,G,き 38,H,く 39,J,ま 40,K,の 41,L,り 42,!,れ 43,?,む",
    "49,SHIFT,,1.5 50,Z,つ 51,X,さ 52,C,そ 53,V,ひ 54,B,こ 55,N,み 56,M,も 44,COMMA,ね 45,.,る 46,☺,ろ 47,▲,",
    "62,SPACE,,6 67,◀, 68,▼, 69,▶,",
    "57,ESC,,1.4 58,MODE,,1.4 59,FONT,,1.4 60,COLOR,,1.5 61,あアA,,1.4 63,STAMP,,1.5 64,SHEET,,1.5 65,SOUND,,1.4 66,ATTACH,,1.5")

/** the number the mail computer's mascot plug sends; no key has it */
internal const val MASCOT_PLUG = 100 shl 24

/** The mail computer: a pink cloud with a round pad for the pointer, two round keys and white oval ones for typing. */
private fun mailComputer(): HhSkin {
    val pink = 0xFFE878A4.toInt(); val deep = 0xFFA84470.toInt(); val rose = 0xFFE04C88.toInt(); val white = 0xFFFAFAFD.toInt(); val blue = 0xFF5CA8DC.toInt()
    fun code(n: Int) = n shl 24
    class K(val n: Int, val big: String, val small: String, val x: Float, val y: Float, val w: Float)
    val unit = 72.6f
    val start = floatArrayOf(0f, .25f, .5f, 0f, 2.6f, 0f)
    val keys = MAILKEYS.flatMapIndexed { j, r ->
        var at = 28f + start[j] * unit
        r.split(' ').map { it.split(',') }.map { k -> val cw = unit * (k.getOrNull(3)?.toFloat() ?: 1f); K(k[0].toInt(), if (k[1] == "COMMA") "," else k[1], k[2], at + cw / 2, 388f + j * 92f, cw).also { at += cw } }
    }
    val enter = K(31, "ENTER", "", 916f, 526f, 100f)
    // which way each part of the pad pushes: up, left, down, right
    val pad = listOf(K(5, "▲", "", 176f, 128f, 170f), K(6, "◀", "", 92f, 206f, 86f), K(7, "▼", "", 176f, 284f, 170f), K(8, "▶", "", 260f, 206f, 86f))
    return HhSkin(
        1000f, 980f, DARK, screen = RectF(), bezel = 0, bezelPad = 0f, menu = PointF(638f, 206f),
        controls = keys.map { Control(Kind.BUTTON, it.x, it.y, 40f, bw = it.w - 2f, bh = 90f, form = Form.OVAL, clear = true, bit = code(it.n), code = true) } + listOf(
            Control(Kind.BUTTON, enter.x, enter.y, 60f, bw = 110f, bh = 150f, form = Form.SOFT, clear = true, bit = code(31), code = true),
            Control(Kind.BUTTON, 464f, 214f, 60f, bw = 250f, bh = 130f, clear = true, bit = MASCOT_PLUG, code = true),
            Control(Kind.BUTTON, 742f, 236f, 58f, bw = 116f, bh = 116f, form = Form.PILL, color = rose, bit = code(26), code = true, face = "✕", faceSize = 60f, faceColor = 0xFFFFD4E4.toInt()),
            Control(Kind.BUTTON, 878f, 186f, 64f, bw = 128f, bh = 128f, form = Form.PILL, color = rose, bit = code(25), code = true, face = "○", faceSize = 70f, faceColor = 0xFFFFD4E4.toInt())) +
            pad.map { Control(Kind.BUTTON, it.x, it.y, 46f, bw = it.w, bh = if (it.w > 100f) 78f else 78f, form = Form.SOFT, clear = true, bit = code(it.n), code = true) },
        drawBody = { c, p, s ->
            // the cloud: a box with humps along its top
            val o = Path().apply { addRoundRect(8f, 120f, 992f, 970f, 90f, 90f, Path.Direction.CW) }
            for ((x, y, r) in listOf(Triple(150f, 170f, 140f), Triple(350f, 130f, 122f), Triple(540f, 122f, 114f), Triple(716f, 134f, 116f), Triple(866f, 170f, 124f))) o.op(Path().apply { addCircle(x, y, r, Path.Direction.CW) }, Path.Op.UNION)
            shell(c, p, s, o, 8f, 970f, pink, deep)
            p.color = 0x1EFFFFFF; c.drawRoundRect(18f, 336f, 982f, 958f, 60f, 60f, p)
            // the pad and its dots
            p.color = 0x50700030; c.drawCircle(180f, 216f, 134f, p); p.color = deep; c.drawCircle(176f, 210f, 132f, p); p.color = rose; c.drawCircle(176f, 204f, 128f, p); p.color = 0x30FFFFFF; c.drawCircle(176f, 204f, 60f, p)
            for (k in pad) c.drawText(k.big, 176f + (k.x - 176f) * 1.06f, k.y + 17f, type(46f, 0xFFFFD4E4.toInt()))
            // a little white cloud, blank, where the mascot plugs in
            p.color = 0x40700030; c.drawRoundRect(352f, 212f, 580f, 240f, 14f, 14f, p); p.color = white; c.drawRoundRect(350f, 206f, 450f, 232f, 13f, 13f, p)
            for ((x, y, r) in listOf(Triple(456f, 214f, 36f), Triple(490f, 188f, 38f), Triple(530f, 190f, 36f), Triple(556f, 220f, 32f), Triple(520f, 240f, 36f), Triple(480f, 242f, 32f))) c.drawCircle(x, y, r, p)
            val t = type(24f); c.drawText("CANCEL", 742f, 326f, t); c.drawText("OK", 878f, 280f, t)
            // the keys
            for (k in keys) {
                val x0 = k.x - k.w / 2 + 3f; val x1 = k.x + k.w / 2 - 3f
                p.color = 0x60700030; c.drawRoundRect(x0, k.y - 28f, x1, k.y + 42f, 36f, 36f, p)
                p.color = 0xFFCCD4E8.toInt(); c.drawRoundRect(x0, k.y - 34f, x1, k.y + 36f, 35f, 35f, p); p.color = white; c.drawRoundRect(x0, k.y - 38f, x1, k.y + 31f, 34f, 34f, p)
                if (k.small.isNotEmpty()) { c.drawText(k.big, k.x - 11f, k.y + 5f, type(33f, blue)); c.drawText(k.small, k.x + 13f, k.y + 24f, type(22f, 0xFFE0508C.toInt())) }
                else c.drawText(k.big, k.x, k.y + (if (k.big.length > 1) 5f else 11f), type(if (k.n == 27) 20f else if (k.big.length > 1) 23f else 36f, blue))
            }
            for (pass in 0..1) { p.color = if (pass == 0) 0x60700030 else white; val d = if (pass == 0) 8f else 0f
                for ((x, y, r) in listOf(Triple(894f, 484f, 34f), Triple(934f, 480f, 36f), Triple(950f, 520f, 34f), Triple(886f, 526f, 36f), Triple(916f, 526f, 44f), Triple(900f, 566f, 34f), Triple(938f, 566f, 36f))) c.drawCircle(x, y + d, r, p) }
            c.drawText("ENTER", 917f, 534f, type(26f, blue))
        },
    )
}

/** The see-through unit of the first four Excite games, about 520 x 420: flat on top, widest at a third of its height, round below, with a label. */
private fun domeUnit(c: Canvas, p: Paint, s: Paint, x: Float, y: Float, body: Int, edge: Int, slide: Int, label: IntArray, seeThrough: Boolean = true) {
    val o = Path().apply { moveTo(x - 160f, y - 200f); lineTo(x + 160f, y - 200f); quadTo(x + 184f, y - 200f, x + 198f, y - 178f); lineTo(x + 262f, y - 60f); quadTo(x + 272f, y - 38f, x + 264f, y - 14f); cubicTo(x + 240f, y + 70f, x + 200f, y + 130f, x + 146f, y + 172f); cubicTo(x + 90f, y + 206f, x - 90f, y + 206f, x - 146f, y + 172f); cubicTo(x - 200f, y + 130f, x - 240f, y + 70f, x - 264f, y - 14f); quadTo(x - 272f, y - 38f, x - 262f, y - 60f); lineTo(x - 198f, y - 178f); quadTo(x - 184f, y - 200f, x - 160f, y - 200f); close() }
    shell(c, p, s, o, y - 200f, y + 200f, body, edge)
    // the seams either side, curved like the case
    s.color = 0x38000000; s.strokeWidth = 5f; for (d in listOf(-1f, 1f)) c.drawPath(Path().apply { moveTo(x + d * 250f, y - 20f); cubicTo(x + d * 176f, y + 20f, x + d * 150f, y + 90f, x + d * 146f, y + 168f) }, s)
    if (seeThrough) { s.color = 0x2CFFFFFF; s.strokeWidth = 5f; c.drawRoundRect(x - 178f, y - 182f, x + 178f, y - 66f, 24f, 24f, s); p.color = 0x20FFFFFF; c.drawCircle(x - 128f, y - 118f, 56f, p); c.drawCircle(x + 128f, y - 118f, 56f, p); p.color = 0x50FFFFFF; c.drawRoundRect(x - 140f, y - 192f, x + 60f, y - 184f, 4f, 4f, p) }
    p.color = darker(slide); c.drawRoundRect(x - 20f, y - 154f, x + 20f, y - 78f, 18f, 18f, p); p.color = slide; c.drawRoundRect(x - 20f, y - 158f, x + 20f, y - 86f, 18f, 18f, p); s.color = 0x60FFFFFF; s.strokeWidth = 4f; c.drawLine(x - 12f, y - 122f, x + 12f, y - 122f, s)
    if (label.isEmpty()) return
    // the label, a plain sunburst
    val l = Path().apply { moveTo(x - 124f, y - 46f); quadTo(x, y - 64f, x + 124f, y - 46f); lineTo(x + 76f, y + 128f); quadTo(x, y + 142f, x - 76f, y + 128f); close() }
    c.save(); c.clipPath(l); c.drawColor(label[0]); p.color = label[1]
    for (i in 0 until 9) { val a = Math.toRadians(180.0 + i * 22.5); val b = Math.toRadians(191.0 + i * 22.5); c.drawPath(Path().apply { moveTo(x, y + 100f); lineTo(x + 400f * Math.cos(a).toFloat(), y + 100f + 400f * Math.sin(a).toFloat()); lineTo(x + 400f * Math.cos(b).toFloat(), y + 100f + 400f * Math.sin(b).toFloat()); close() }, p) }
    p.color = label[2]; c.drawOval(x - 150f, y + 84f, x + 150f, y + 230f, p); c.restore(); s.color = edge; s.strokeWidth = 4f; c.drawPath(l, s)
}

/** The see-through oval unit that sits on a mat, with a plain picture in its window. */
private fun ovalUnit(c: Canvas, p: Paint, s: Paint, x: Float, y: Float, w: Float, h: Float, body: Int, sky: Int, ground: Int) {
    shell(c, p, s, Path().apply { addOval(x - w, y - h, x + w, y + h, Path.Direction.CW) }, y - h, y + h, body, darker(body))
    s.color = 0x50FFFFFF; s.strokeWidth = 6f; c.drawArc(x - w * 0.88f, y - h * 0.84f, x + w * 0.88f, y + h * 0.84f, 205f, 110f, false, s)
    val i = Path().apply { addOval(x - w * 0.68f, y - h * 0.62f, x + w * 0.68f, y + h * 0.66f, Path.Direction.CW) }
    c.save(); c.clipPath(i); c.drawColor(sky); p.color = ground; c.drawOval(x - w, y + h * 0.12f, x + w, y + h * 1.4f, p); c.restore(); s.color = darker(body); s.strokeWidth = 5f; c.drawPath(i, s)
    p.color = 0xFF8CE05A.toInt(); c.drawCircle(x + w * 0.84f, y - h * 0.1f, 7f, p)
}

/** The home run game: its sea-green unit, and the bat with a blue foam barrel and the ways to swing it. */
private fun homeRunBat(): HhSkin {
    val body = 0xFF2FA8A0.toInt(); val red = 0xFFDC3A30.toInt(); val blue = 0xFF2458C4.toInt(); val cream = 0xFFF0ECDC.toInt(); val dim = 0xFFA8A28C.toInt()
    return HhSkin(
        1000f, 900f, DARK, screen = RectF(), bezel = 0, bezelPad = 0f, menu = PointF(925f, 850f),
        controls = unitKeys(red, darker(body), "O", blue, blue) + act(500f, 790f, 460f, 150f, red, 1 shl 16, "SWING", 64f),
        drawBody = { c, p, s ->
            domeUnit(c, p, s, 500f, 215f, body, darker(body), red, intArrayOf(0xFF4CA83C.toInt(), 0xFF7CC85C.toInt(), 0xFFD8A868.toInt()))
            // the bat lies across, thick end left
            c.save(); c.rotate(-5f, 500f, 570f)
            shell(c, p, s, box(92f, 502f, 470f, 638f, 46f), 502f, 638f, blue, 0xFF12307C.toInt()); p.color = 0x28FFFFFF; c.drawRoundRect(120f, 520f, 440f, 544f, 12f, 12f, p)
            shell(c, p, s, Path().apply { moveTo(430f, 506f); cubicTo(520f, 510f, 570f, 546f, 660f, 548f); lineTo(660f, 592f); cubicTo(570f, 594f, 520f, 630f, 430f, 634f); quadTo(500f, 570f, 430f, 506f); close() }, 506f, 634f, cream, dim)
            shell(c, p, s, box(650f, 542f, 906f, 598f, 12f), 542f, 598f, 0xFF1C1D21.toInt(), 0xFF08080A.toInt()); s.color = 0xFF484B52.toInt(); s.strokeWidth = 5f; for (k in 0 until 15) c.drawLine(660f + k * 16f, 596f, 676f + k * 16f, 544f, s)
            shell(c, p, s, box(900f, 528f, 942f, 612f, 18f), 528f, 612f, cream, dim); c.restore()
        },
    )
}

/** The penalty game: a deep blue unit and two clear sensors, each strapped to a shin with a purple-blue band and a turquoise button on it. */
private fun kickSensors(): HhSkin {
    val body = 0xFF2434B4.toInt(); val red = 0xFFD8302C.toInt(); val white = 0xFFF2F3F4.toInt(); val teal = 0xFF1CA8D0.toInt(); val strap = 0xFF3A3CC0.toInt(); val ice = 0xFF9CBCD4.toInt()
    fun side(x: Float, col: Int, soft: Int, hard: Int, key: Int) = listOf(act(x - 108f, 890f, 200f, 116f, 0xFF38A060.toInt(), 1 shl soft, "SOFT", 38f), act(x + 108f, 890f, 200f, 116f, col, 1 shl hard, "KICK", 42f), round(x, 712f, 48f, teal, 1 shl key, "", 0xFF0E6C8C.toInt()))
    return HhSkin(
        1000f, 1040f, DARK, screen = RectF(), bezel = 0, bezelPad = 0f, menu = PointF(500f, 1000f),
        controls = unitKeys(red, darker(body), "O", white, white) + side(250f, red, 20, 16, 18) + side(750f, 0xFF2C64C8.toInt(), 21, 17, 19),
        drawBody = { c, p, s ->
            domeUnit(c, p, s, 500f, 215f, body, darker(body), red, intArrayOf(0xFF3C88D8.toInt(), 0xFF78B4EC.toInt(), 0xFFF4B030.toInt()))
            for ((x, name) in listOf(250f to "PLAYER 1", 750f to "PLAYER 2")) {
                // the band, its loops and the see-through case
                shell(c, p, s, box(x - 228f, 590f, x + 228f, 706f, 14f), 590f, 706f, strap, darker(strap)); s.color = 0x30000000; s.strokeWidth = 3f; for (k in 0 until 6) c.drawLine(x - 222f, 606f + k * 17f, x + 222f, 606f + k * 17f, s)
                for (d in listOf(-1f, 1f)) shell(c, p, s, box(x + d * 128f - 18f, 574f, x + d * 128f + 18f, 722f, 14f), 574f, 722f, teal, 0xFF0E6C8C.toInt())
                shell(c, p, s, Path().apply { moveTo(x - 76f, 478f); lineTo(x + 76f, 478f); quadTo(x + 96f, 478f, x + 104f, 500f); lineTo(x + 122f, 566f); lineTo(x + 118f, 752f); quadTo(x + 116f, 782f, x + 86f, 782f); lineTo(x - 86f, 782f); quadTo(x - 116f, 782f, x - 118f, 752f); lineTo(x - 122f, 566f); lineTo(x - 104f, 500f); quadTo(x - 96f, 478f, x - 76f, 478f); close() }, 478f, 782f, ice, 0xFF54748C.toInt())
                s.color = 0x50FFFFFF; s.strokeWidth = 4f; c.drawRoundRect(x - 96f, 600f, x + 96f, 766f, 16f, 16f, s); p.color = 0xFF6C8CA4.toInt(); for (dx in listOf(-88f, 88f)) c.drawCircle(x + dx, 588f, 9f, p)
                // the lens
                p.color = 0xFF7490A8.toInt(); c.drawCircle(x, 556f, 62f, p); p.color = 0xFFC4D4E4.toInt(); c.drawCircle(x, 556f, 54f, p); s.color = 0xFF90A8BC.toInt(); s.strokeWidth = 6f; c.drawLine(x, 512f, x, 600f, s); p.color = 0x80FFFFFF.toInt(); c.drawCircle(x - 20f, 536f, 12f, p)
                c.drawText(name, x, 648f, type(28f, 0xFF2A2C70.toInt()))
            }
        },
    )
}

/** The tennis game: a see-through yellow unit and a racket each, red and blue, with the button on its handle that tosses the ball up to serve. */
private fun tennisRackets(): HhSkin {
    val body = 0xFFC8C420.toInt(); val black = 0xFF24262C.toInt(); val red = 0xFFD8302C.toInt(); val white = 0xFFF2F3F4.toInt(); val blue = 0xFF2C64C8.toInt(); val ball = 0xFFD8E838.toInt()
    fun racket(c: Canvas, p: Paint, s: Paint, x: Float, turn: Float, col: Int) {
        c.save(); c.rotate(turn, x, 640f)
        s.color = 0xE8FFFFFF.toInt(); s.strokeWidth = 4f; c.save(); c.clipPath(Path().apply { addOval(x - 112f, 470f, x + 112f, 730f, Path.Direction.CW) }); p.color = 0x18FFFFFF; c.drawRect(x - 120f, 460f, x + 120f, 740f, p)
        for (k in -6..6) c.drawLine(x + k * 18f, 460f, x + k * 18f, 740f, s); for (k in 0..14) c.drawLine(x - 120f, 472f + k * 19f, x + 120f, 472f + k * 19f, s); c.restore()
        shell(c, p, s, Path().apply { moveTo(x - 60f, 716f); lineTo(x - 22f, 800f); lineTo(x + 22f, 800f); lineTo(x + 60f, 716f); lineTo(x + 40f, 724f); lineTo(x + 4f, 776f); lineTo(x - 4f, 776f); lineTo(x - 40f, 724f); close() }, 716f, 800f, col, darker(col))
        s.color = darker(col); s.strokeWidth = 30f; c.drawOval(x - 118f, 464f, x + 118f, 736f, s); s.color = col; s.strokeWidth = 22f; c.drawOval(x - 118f, 464f, x + 118f, 736f, s)
        shell(c, p, s, box(x - 24f, 794f, x + 24f, 950f, 14f), 794f, 950f, 0xFF1C1D21.toInt(), 0xFF08080A.toInt()); p.color = white; c.drawCircle(x, 776f, 15f, p); c.restore()
    }
    return HhSkin(
        1000f, 1080f, DARK, screen = RectF(), bezel = 0, bezelPad = 0f, menu = PointF(500f, 1030f),
        controls = unitKeys(red, 0xFF6CB030.toInt(), "O", black, black) + listOf(
            act(500f, 540f, 210f, 112f, 0xFF38A060.toInt(), 1 shl 20, "SOFT", 40f), act(500f, 680f, 210f, 112f, red, 1 shl 16, "HARD", 40f), act(500f, 820f, 210f, 112f, ball, 1 shl 18, "TOSS", 40f, INK),
            act(884f, 1020f, 200f, 84f, blue, 1 shl 17, "HIT", 34f), act(670f, 1020f, 170f, 84f, ball, 1 shl 19, "TOSS", 32f, INK)),
        drawBody = { c, p, s ->
            domeUnit(c, p, s, 500f, 215f, body, darker(body), red, intArrayOf(0xFFE04C78.toInt(), 0xFFF08CA8.toInt(), 0xFF3CA050.toInt()))
            racket(c, p, s, 210f, 8f, red); racket(c, p, s, 790f, -8f, blue)
            c.drawText("1P", 210f, 1020f, type(34f, CAPTION)); c.drawText("2P", 556f, 1034f, type(34f, CAPTION))
        },
    )
}

/** The quiz: one long mat with four stations of four coloured pads, drawn folded in two, and the red unit on it. */
private fun quizMats(): HhSkin {
    val red = 0xFFE0302C.toInt(); val blue = 0xFF2C64C8.toInt(); val yellow = 0xFFF8D020.toInt(); val green = 0xFF2C9C58.toInt(); val cloth = 0xFFF6F4F0.toInt(); val orange = 0xFFF08024.toInt(); val black = 0xFF1A1A1E.toInt()
    // red, blue, yellow, green: the answers 1 to 4
    val bits = listOf(intArrayOf(0, 3, 1, 2), intArrayOf(4, 7, 5, 6), intArrayOf(9, 14, 10, 13), intArrayOf(16, 17, 18, 19))
    fun cx(q: Int) = 254f + (q % 2) * 492f
    fun cy(q: Int) = 288f + (q / 2) * 512f
    val cols = intArrayOf(red, blue, yellow, green)
    return HhSkin(
        1000f, 1090f, DARK, screen = RectF(), bezel = 0, bezelPad = 0f, menu = PointF(500f, 1058f),
        controls = (0..3).flatMap { q -> (0..3).map { k -> Control(Kind.BUTTON, cx(q) + (if (k % 2 == 0) -99f else 99f), cy(q) + (if (k < 2) -91f else 91f), 80f, bw = 184f, bh = 170f, form = Form.SOFT, color = cols[k], bit = 1 shl bits[q][k], face = "${k + 1}", faceSize = 84f) } },
        drawBody = { c, p, s ->
            for (row in 0..1) {
                val y = cy(row * 2)
                shell(c, p, s, box(10f, y - 236f, 990f, y + 236f, 26f), y - 236f, y + 236f, orange, 0xFFA84C08.toInt())
                c.save(); c.clipPath(box(24f, y - 222f, 976f, y + 222f, 16f)); c.drawColor(cloth)
                // dots along the edges and green lines crossing between the stations
                s.color = green; s.strokeWidth = 14f; for (x in listOf(8f, 500f, 992f)) { c.drawLine(x - 60f, y - 200f, x + 60f, y + 200f, s); c.drawLine(x + 60f, y - 200f, x - 60f, y + 200f, s) }
                for (k in 0 until 24) { p.color = if (k % 2 == 0) red else orange; val r = if (k % 3 == 0) 15f else 10f; c.drawCircle(36f + k * 40f, y - 208f, r, p); p.color = if (k % 2 == 0) green else red; c.drawCircle(36f + k * 40f, y + 208f, r, p) }
                c.restore()
                for (q in 0..1) {
                    val x = cx(q); s.color = black; s.strokeWidth = 12f; p.color = cloth; c.drawCircle(x, y, 196f, p); c.drawCircle(x, y, 196f, s)
                    p.color = black; c.drawRoundRect(x - 200f, y - 185f, x + 200f, y + 185f, 24f, 24f, p)
                }
            }
            for (q in 0..3) { p.color = SNOW; c.drawRoundRect(cx(q) - 84f, cy(q) - 226f, cx(q) + 84f, cy(q) - 190f, 18f, 18f, p); c.drawText("PLAYER ${q + 1}", cx(q), cy(q) - 198f, type(26f, INK)) }
            // the unit where the mat's middle is
            ovalUnit(c, p, s, 500f, 544f, 150f, 62f, red, yellow, 0xFFF08C28.toInt())
            c.drawText("1 goes back, 2 decides, 3 and 4 move left and right in the menus", 500f, 34f, type(25f, CAPTION))
        },
    )
}

/** The ball race: a green console with a blue ball for player 1 (the bigger one here) and an orange one with a red ball for player 2; the yellow button jumps. */
private fun rollingBalls(): HhSkin {
    val blue = 0xFF1E50B4.toInt(); val red = 0xFFD42040.toInt(); val gold = 0xFFF8E020.toInt(); val green = 0xFF2CC49C.toInt(); val orange = 0xFFF4A048.toInt()
    return HhSkin(
        1000f, 1030f, DARK, screen = RectF(), bezel = 0, bezelPad = 0f, menu = PointF(812f, 60f),
        controls = listOf(
            Control(Kind.BUTTON, 312f, 330f, 270f, bw = 560f, bh = 560f, form = Form.PILL, clear = true, ball = 0), pill(312f, 820f, 208f, 208f, gold, 1 shl 8, "JUMP", 52f, INK),
            Control(Kind.BUTTON, 812f, 500f, 160f, bw = 340f, bh = 340f, form = Form.PILL, clear = true, ball = 1), pill(812f, 808f, 136f, 136f, gold, 1 shl 4, "JUMP", 36f, INK)),
        drawBody = { c, p, s ->
            fun console(x: Float, y: Float, k: Float, col: Int, ball: Int, plate: Int, name: String) {
                c.save(); c.translate(x, y); c.scale(k, k)
                shell(c, p, s, Path().apply { moveTo(-230f, -300f); lineTo(230f, -300f); quadTo(292f, -300f, 292f, -236f); lineTo(288f, 130f); cubicTo(286f, 230f, 226f, 240f, 226f, 330f); lineTo(230f, 610f); quadTo(230f, 670f, 172f, 670f); lineTo(-172f, 670f); quadTo(-230f, 670f, -230f, 610f); lineTo(-226f, 330f); cubicTo(-226f, 240f, -286f, 230f, -288f, 130f); lineTo(-292f, -236f); quadTo(-292f, -300f, -230f, -300f); close() }, -300f, 670f, col, darker(col))
                // the printed ring, the socket and the ball
                p.color = plate; c.drawCircle(0f, 0f, 262f, p); s.color = 0xFFF8E860.toInt(); s.strokeWidth = 7f; c.drawCircle(0f, 0f, 250f, s); s.color = 0xFFF0F4F8.toInt(); c.drawCircle(0f, 0f, 222f, s)
                p.color = 0xA0FFFFFF.toInt(); for (i in 0 until 24) { val a = Math.toRadians(i * 15.0); c.drawCircle(236f * Math.cos(a).toFloat(), 236f * Math.sin(a).toFloat(), 6f, p) }
                p.color = 0xFF14161E.toInt(); c.drawCircle(0f, 0f, 208f, p); p.color = ball; c.drawCircle(0f, 0f, 198f, p)
                p.shader = android.graphics.RadialGradient(-70f, -80f, 260f, intArrayOf(0x90FFFFFF.toInt(), 0x00FFFFFF, 0x60000000), floatArrayOf(0f, 0.4f, 1f), Shader.TileMode.CLAMP); c.drawCircle(0f, 0f, 198f, p); p.shader = null
                p.color = plate; c.drawRoundRect(-60f, 268f, 60f, 352f, 10f, 10f, p); s.color = 0xFFF8E860.toInt(); s.strokeWidth = 5f; c.drawRoundRect(-60f, 268f, 60f, 352f, 10f, 10f, s); c.drawText(name, 0f, 336f, type(72f))
                c.restore()
            }
            console(312f, 330f, 1f, green, blue, 0xFF2C7CD0.toInt(), "1"); console(812f, 500f, 0.61f, orange, red, 0xFFE0508C.toInt(), "2")
            c.drawText("ROLL THE BALL", 312f, 974f, type(26f, INK))
        },
    )
}

/** The keys of the piano computer: a number, and what is printed on them. */
private const val PIANOKEYS = "12:ESC 2:♪ 4:MODE 5:あ/A 7:!? 8:☺ 10:✉ 9:⌫|18:1 19:2 20:3 21:4 22:5 23:6 24:7 25:8 26:9 17:0|50:Q 56:W 38:E 51:R 53:T 58:Y 54:U 42:I 48:O 49:P|34:A 52:S 37:D 39:F 40:G 41:H 43:J 44:K 45:L 28:;|59:Z 57:X 36:C 55:V 35:B 47:N 46:M 29:, 31:. 32:/"

/** The pink piano computer: letter keys above two octaves of pink piano keys, its two round hand controls, and a mouse. */
private fun pianoComputer(): HhSkin {
    val pink = 0xFFF8BCD4.toInt(); val rose = 0xFFF07CB0.toInt(); val deep = 0xFFC04C84.toInt(); val cream = 0xFFFFFAF8.toInt(); val red = 0xFFE03050.toInt(); val blue = 0xFF3C84D8.toInt()
    val rows = PIANOKEYS.split('|').map { r -> r.split(' ').map { it.substringBefore(':').toInt() to it.substringAfter(':') } }
    fun key(x: Float, y: Float, w: Float, n: Int, t: String, col: Int = cream, size: Float = if (t.length > 3) 22f else if (t.length > 1) 27f else 38f) = Control(Kind.BUTTON, x, y, 36f, bw = w, bh = 74f, form = Form.SOFT, color = col, bit = n shl 24, code = true, face = t, faceSize = size, faceColor = if (col == cream) INK else Color.WHITE)
    val letters = rows.flatMapIndexed { j, r -> val w = 900f / r.size; r.mapIndexed { i, (n, t) -> key(50f + w * (i + 0.5f), 92f + j * 86f, w - 10f, n, t, if (j == 0) rose else cream) } }
    val under = listOf(
        Control(Kind.BUTTON, 140f, 522f, 36f, bw = 170f, bh = 74f, form = Form.SOFT, color = rose, bit = 1 shl 31, face = "SHIFT", faceSize = 27f),
        key(400f, 522f, 320f, 1, " ", rose), key(650f, 522f, 160f, 11, "ENTER", rose), key(780f, 522f, 74f, 15, "◀", rose), key(866f, 522f, 74f, 16, "▶", rose), key(930f, 522f, 40f, 6, "↩", rose))
    // white keys from F to E, black ones over their joins
    val white = intArrayOf(0, 2, 4, 6, 7, 9, 11, 12, 14, 16, 18, 19, 21, 23); val black = intArrayOf(1, 3, 5, -1, 8, 10, -1, 13, 15, 17, -1, 20, 22)
    val notes = listOf("ファ", "ソ", "ラ", "シ", "ド", "レ", "ミ")
    val ww = 940f / 14
    val piano = black.toList().mapIndexedNotNull { i, n -> if (n < 0) null else Control(Kind.BUTTON, 30f + ww * (i + 1), 680f, 30f, bw = 42f, bh = 172f, form = Form.SQUARE, color = 0xFF2A1218.toInt(), bit = 1 shl n) } +
        white.mapIndexed { i, n -> Control(Kind.BUTTON, 30f + ww * (i + 0.5f), 750f, 30f, bw = ww - 5f, bh = 310f, clear = true, bit = 1 shl n) }
    // a hand control: right, left, down, up and its middle, numbers in a row
    fun hand(x: Float, first: Int) = listOf(66f to 0f, -66f to 0f, 0f to 66f, 0f to -66f, 0f to 0f).mapIndexed { i, (dx, dy) -> Control(Kind.BUTTON, x + dx, 1072f + dy, if (i == 4) 34f else 36f, clear = true, bit = first + i shl 24, code = true) }
    return HhSkin(
        1000f, 1300f, DARK, screen = RectF(), bezel = 0, bezelPad = 0f, menu = PointF(500f, 1262f),
        controls = letters + under + piano + hand(130f, 65) + hand(870f, 70) + listOf(
            Control(Kind.BUTTON, 392f, 1070f, 100f, bw = 260f, bh = 270f, clear = true, ball = 0), Control(Kind.BUTTON, 632f, 1070f, 90f, bw = 190f, bh = 250f, form = Form.SOFT, color = red, bit = 75 shl 24, code = true, face = "CLICK", faceSize = 48f)),
        drawBody = { c, p, s ->
            shell(c, p, s, box(12f, 24f, 988f, 1220f, 70f), 24f, 1220f, pink, deep)
            // the white lower case, the dark bed of the letter keys and the piano's
            p.color = cream; c.drawPath(Path().apply { moveTo(16f, 930f); quadTo(500f, 890f, 984f, 930f); lineTo(984f, 1150f); quadTo(984f, 1216f, 918f, 1216f); lineTo(82f, 1216f); quadTo(16f, 1216f, 16f, 1150f); close() }, p)
            p.color = 0xFF7C2C50.toInt(); c.drawRoundRect(34f, 44f, 966f, 570f, 26f, 26f, p); p.color = 0xFF5C1838.toInt(); c.drawRoundRect(26f, 586f, 974f, 912f, 10f, 10f, p)
            val note = type(22f)
            for (i in 0 until 14) {
                val x0 = 32f + ww * i; val x1 = 28f + ww * (i + 1); val x = (x0 + x1) / 2
                p.color = 0xFFC86C98.toInt(); c.drawRoundRect(x0, 594f, x1, 906f, 8f, 8f, p); p.color = 0xFFFAB4D4.toInt(); c.drawRoundRect(x0, 594f, x1, 896f, 8f, 8f, p)
                p.color = 0xFFE4308C.toInt(); c.drawCircle(x - 12f, 836f, 14f, p); c.drawCircle(x + 12f, 836f, 14f, p); c.drawPath(Path().apply { moveTo(x - 25f, 842f); lineTo(x + 25f, 842f); lineTo(x, 872f); close() }, p); c.drawText(notes[i % 7], x, 851f, note)
            }
            for ((x, col) in listOf(130f to red, 870f to blue)) {
                p.color = 0x44000000; c.drawCircle(x + 4f, 1082f, 108f, p); p.color = deep; c.drawCircle(x, 1074f, 108f, p); p.color = 0xFFF490BC.toInt(); c.drawCircle(x, 1068f, 104f, p); p.color = 0x30FFFFFF; c.drawCircle(x, 1068f, 88f, p)
                val a = type(34f, deep); c.drawText("▲", x, 1012f, a); c.drawText("▼", x, 1152f, a); c.drawText("◀", x - 74f, 1084f, a); c.drawText("▶", x + 74f, 1084f, a)
                p.color = SNOW; c.drawCircle(x, 1070f, 38f, p); p.color = col; c.drawCircle(x, 1070f, 30f, p); p.color = 0x60FFFFFF; c.drawCircle(x - 9f, 1060f, 9f, p)
            }
            // the mouse
            shell(c, p, s, Path().apply { addOval(300f, 970f, 484f, 1160f, Path.Direction.CW) }, 970f, 1160f, Color.WHITE, 0xFFC89CB0.toInt())
            s.color = 0xFFC89CB0.toInt(); s.strokeWidth = 4f; c.drawLine(392f, 972f, 392f, 1040f, s); p.color = red; c.drawCircle(392f, 1046f, 13f, p); c.drawText("DRAG", 392f, 1130f, type(24f, deep))
        },
    )
}

/** The obstacle courses: a bar that is tipped and shaken with both hands, and a mat with a pad for each foot: black bricks with red pads, or green flames on yellow. */
private fun barAndMat(second: Boolean): HhSkin {
    val rim = if (second) 0xFFEC7428.toInt() else 0xFFD4182C.toInt(); val red = 0xFFE03C2C.toInt(); val green = 0xFF3C9C34.toInt(); val yellow = 0xFFF8E428.toInt(); val black = 0xFF18181C.toInt()
    val bar = if (second) 0xFFE8E8E8.toInt() else 0xFF5C6068.toInt(); val dark = if (second) 0xFF9A9A9A.toInt() else 0xFF2C2E34.toInt()
    val medal = if (second) 0xFF38B83C.toInt() else red
    /** [n] points bent to one side, like a pinwheel */
    fun wheel(x: Float, y: Float, n: Int, out: Float, inner: Float) = Path().apply { for (k in 0 until n) { val a = Math.toRadians(k * 360.0 / n - 60); val b = Math.toRadians((k + 0.62) * 360.0 / n - 60)
        val tx = x + out * Math.cos(a).toFloat(); val ty = y + out * Math.sin(a).toFloat(); if (k == 0) moveTo(tx, ty) else lineTo(tx, ty); lineTo(x + inner * Math.cos(b).toFloat(), y + inner * Math.sin(b).toFloat()) }; close() }
    return HhSkin(
        1000f, 1010f, DARK, screen = RectF(), bezel = 0, bezelPad = 0f, menu = PointF(500f, 970f),
        controls = listOf(
            act(170f, 292f, 280f, 112f, 0xFF2C64C8.toInt(), 8 shl 24, "TIP LEFT", 40f), act(500f, 292f, 320f, 130f, red, 16 shl 24, "SHAKE", 54f), act(830f, 292f, 280f, 112f, 0xFF2C64C8.toInt(), 4 shl 24, "TIP RIGHT", 40f),
            Control(Kind.BUTTON, 260f, 680f, 170f, bw = 390f, bh = 390f, form = Form.PILL, clear = true, bit = 0x4000), Control(Kind.BUTTON, 740f, 680f, 170f, bw = 390f, bh = 390f, form = Form.PILL, clear = true, bit = 0x8000)),
        drawBody = { c, p, s ->
            // the bar with its end caps, two light strips and the medallion in the middle
            shell(c, p, s, box(90f, 96f, 910f, 154f, 22f), 96f, 154f, bar, dark)
            for (x in floatArrayOf(300f, 700f)) { p.color = if (second) 0x28000000 else 0xFFC8D0D4.toInt(); c.drawRoundRect(x - 84f, 104f, x + 84f, 118f, 5f, 5f, p) }
            for (x in floatArrayOf(84f, 916f)) { shell(c, p, s, box(x - 56f, 78f, x + 56f, 172f, 18f), 78f, 172f, bar, dark); s.color = dark; s.strokeWidth = 5f; c.drawLine(x - 30f, 82f, x - 30f, 168f, s); c.drawLine(x + 30f, 82f, x + 30f, 168f, s); p.color = black; c.drawPath(Path().apply { moveTo(x - 20f, 125f); lineTo(x, 111f); lineTo(x + 20f, 125f); lineTo(x, 139f); close() }, p) }
            shell(c, p, s, box(428f, 50f, 572f, 200f, 22f), 50f, 200f, bar, dark); p.color = black; c.drawCircle(500f, 125f, 56f, p); p.color = medal; c.drawCircle(500f, 125f, 50f, p); p.color = if (second) SNOW else black; c.drawPath(wheel(500f, 125f, 4, 44f, 13f), p)
            // the mat
            val o = box(14f, 432f, 986f, 926f, 24f); shell(c, p, s, o, 432f, 926f, rim, darker(rim))
            c.save(); c.clipPath(box(32f, 450f, 968f, 908f, 12f))
            if (second) {
                c.drawColor(yellow); p.color = green
                // flames from below and rays from the middle of the top
                for (k in 0 until 9) { val x = 20f + k * 120f; c.drawPath(Path().apply { moveTo(x - 70f, 920f); cubicTo(x - 40f, 800f, x + 40f, 760f, x - 10f, 620f); cubicTo(x + 80f, 720f, x + 40f, 800f, x + 90f, 920f); close() }, p) }
                p.color = black; for (k in 0 until 7) { val a = Math.toRadians(20.0 + k * 23); val b = Math.toRadians(29.0 + k * 23); c.drawPath(Path().apply { moveTo(500f, 440f); lineTo(500f + 300f * Math.cos(a).toFloat(), 440f + 300f * Math.sin(a).toFloat()); lineTo(500f + 300f * Math.cos(b).toFloat(), 440f + 300f * Math.sin(b).toFloat()); close() }, p) }
            } else {
                c.drawColor(0xFFF4F4F2.toInt()); s.color = black; s.strokeWidth = 12f
                for (j in 0..6) { c.drawLine(20f, 450f + j * 70f, 980f, 450f + j * 70f, s); for (k in 0..7) { val x = 30f + k * 140f + (j % 2) * 70f; c.drawLine(x, 450f + j * 70f, x, 520f + j * 70f, s) } }
                p.color = black; c.drawPath(Path().apply { moveTo(32f, 620f); lineTo(150f, 450f); lineTo(420f, 450f); lineTo(500f, 560f); lineTo(580f, 450f); lineTo(850f, 450f); lineTo(968f, 620f); lineTo(968f, 860f); lineTo(860f, 908f); lineTo(600f, 908f); lineTo(500f, 780f); lineTo(400f, 908f); lineTo(140f, 908f); lineTo(32f, 860f); close() }, p)
            }
            c.restore()
            for ((x, t) in listOf(260f to "LEFT", 740f to "RIGHT")) {
                if (second) {
                    p.color = black; c.drawCircle(x, 680f, 204f, p); p.color = yellow; c.drawCircle(x, 680f, 194f, p); p.color = black; c.drawCircle(x, 680f, 184f, p); p.color = green; c.drawPath(wheel(x, 680f, 24, 180f, 146f), p); p.color = yellow; c.drawPath(wheel(x, 680f, 4, 146f, 42f), p)
                } else {
                    p.color = SNOW; c.drawCircle(x, 680f, 200f, p); p.color = red; c.drawCircle(x, 680f, 188f, p); p.color = black; c.drawPath(wheel(x, 680f, 4, 158f, 44f), p)
                }
                val w = type(34f, if (second) black else Color.WHITE); c.drawText(t, x, 692f, w)
            }
            ovalUnit(c, p, s, 500f, 436f, 148f, 66f, if (second) 0xFFE8641C.toInt() else 0xFFC8202C.toInt(), if (second) 0xFF58A8D8.toInt() else 0xFF28304C.toInt(), if (second) 0xFF3C8C34.toInt() else 0xFFB46428.toInt())
            c.drawText("left goes back, right decides, tip to choose", 500f, 30f, type(24f, CAPTION))
        },
    )
}

/** The falling blocks game, from a photo: a glossy pink pad in the shape of a T-block, with a white cross and keys and yellow L, R and START; a small one below for the second player. */
private fun blockPads(): HhSkin {
    val pink = 0xFFE8509C.toInt(); val edge = 0xFFA82C6C.toInt(); val white = 0xFFFAFAFA.toInt(); val yellow = 0xFFF8D01C.toInt(); val print = 0xFFFBC8E0.toInt()
    fun tee(w: Float, t: Float, m: Float, b: Float, stem: Float, k: Float) = Path().apply { addRoundRect(500f - stem, t, 500f + stem, m + 2 * k, k, k, Path.Direction.CW); op(box(500f - w, m, 500f + w, b, k), Path.Op.UNION) }
    return HhSkin(
        1000f, 1190f, DARK, screen = RectF(), bezel = 0, bezelPad = 0f, menu = PointF(500f, 740f),
        controls = listOf(
            pill(178f, 206f, 250f, 92f, yellow, 0x80, "L", 44f, INK), pill(822f, 206f, 250f, 92f, yellow, 0x100, "R", 44f, INK),
            Control(Kind.STICK, 180f, 462f, 130f, color = white, base = 0, pad = Pad.CROSS, eightWay = false),
            round(876f, 400f, 74f, white, 0x20, "A", edge, 40f, print), round(716f, 508f, 74f, white, 0x40, "B", edge, 40f, print), Control(Kind.BUTTON, 500f, 516f, 60f, bw = 130f, bh = 116f, form = Form.TRI_RIGHT, color = yellow, base = edge, bit = 0x10),
            Control(Kind.STICK, 160f, 1000f, 104f, color = white, base = 0, pad = Pad.CROSS, eightWay = false, dirs = intArrayOf(1 shl 20, 1 shl 21, 1 shl 22, 1 shl 23)),
            pill(420f, 930f, 130f, 70f, yellow, 1 shl 16, "L", 34f, INK), pill(570f, 930f, 130f, 70f, yellow, 1 shl 17, "R", 34f, INK), Control(Kind.BUTTON, 495f, 1050f, 45f, bw = 110f, bh = 90f, form = Form.TRI_RIGHT, color = yellow, base = edge, bit = 0x200),
            pill(890f, 950f, 116f, 116f, white, 1 shl 19, "A", 44f, edge), pill(750f, 1040f, 116f, 116f, white, 1 shl 18, "B", 44f, edge)),
        drawBody = { c, p, s ->
            s.color = 0xFF17181C.toInt(); s.strokeWidth = 16f; c.drawLine(470f, 0f, 470f, 40f, s); c.drawLine(530f, 0f, 530f, 40f, s)
            shell(c, p, s, tee(480f, 24f, 226f, 688f, 168f, 34f), 24f, 688f, pink, edge); shell(c, p, s, box(20f, 846f, 980f, 1140f, 34f), 846f, 1140f, pink, edge)
            // the seams that make it four blocks, and the shine
            s.color = 0x60901C5C; s.strokeWidth = 6f; c.drawLine(334f, 244f, 334f, 676f, s); c.drawLine(666f, 244f, 666f, 676f, s); c.drawLine(350f, 240f, 650f, 240f, s)
            p.color = 0x38FFFFFF; c.drawRoundRect(44f, 262f, 316f, 288f, 13f, 13f, p); c.drawRoundRect(684f, 262f, 956f, 288f, 13f, 13f, p); c.drawRoundRect(40f, 862f, 960f, 880f, 9f, 9f, p)
            // the label: falling blocks on pale pink
            p.color = 0xFFF8B4D2.toInt(); c.drawRoundRect(362f, 52f, 638f, 218f, 10f, 10f, p)
            val cols = intArrayOf(0xFF2C8CDC.toInt(), 0xFFF08C28.toInt(), 0xFF44B858.toInt(), 0xFF8C54C8.toInt())
            for ((i, q) in listOf(listOf(0 to 1, 1 to 1, 1 to 0, 2 to 1), listOf(3 to 0, 4 to 0, 4 to 1, 4 to 2), listOf(5 to 1, 5 to 2, 6 to 1, 6 to 2), listOf(0 to 2, 1 to 2, 2 to 2, 3 to 2)).withIndex()) { p.color = cols[i]; for ((a, b) in q) c.drawRoundRect(376f + a * 36f, 78f + b * 36f, 409f + a * 36f, 111f + b * 36f, 5f, 5f, p) }
            p.color = edge; c.drawRoundRect(446f, 340f, 554f, 396f, 28f, 28f, p); p.color = yellow; c.drawRoundRect(452f, 344f, 552f, 390f, 23f, 23f, p); s.color = 0xFFD0A000.toInt(); s.strokeWidth = 4f; c.drawLine(500f, 350f, 500f, 384f, s)
            c.drawText("ON  OFF", 500f, 324f, type(26f, print)); c.drawText("START", 500f, 616f, type(30f, print)); c.drawText("UP DROPS A BLOCK", 186f, 646f, type(20f, print)); c.drawText("2P", 640f, 1112f, type(30f, print))
        },
    )
}

/** The tennis and fitness set: the unit from a photo, see-through teal with lilac keys; and a pink racket and a blue one, each with a round and a square key. */
private fun fitnessRackets(): HhSkin {
    val teal = 0xFF22979A.toInt(); val lilac = 0xFF8C98DC.toInt(); val pink = 0xFFE8508C.toInt(); val blue = 0xFF2C78D0.toInt(); val white = 0xFFF2F3F4.toInt(); val black = 0xFF24262C.toInt()
    fun racket(c: Canvas, p: Paint, s: Paint, x: Float, turn: Float, col: Int) {
        c.save(); c.rotate(turn, x, 640f); s.color = 0xD0FFFFFF.toInt(); s.strokeWidth = 4f
        c.save(); c.clipPath(Path().apply { addOval(x - 112f, 470f, x + 112f, 730f, Path.Direction.CW) }); for (k in -6..6) c.drawLine(x + k * 18f, 460f, x + k * 18f, 740f, s); for (k in 0..14) c.drawLine(x - 120f, 472f + k * 19f, x + 120f, 472f + k * 19f, s); c.restore()
        shell(c, p, s, box(x - 30f, 730f, x + 30f, 950f, 20f), 730f, 950f, col, darker(col)); shell(c, p, s, box(x - 26f, 820f, x + 26f, 956f, 16f), 820f, 956f, black, 0xFF08080A.toInt())
        s.color = darker(col); s.strokeWidth = 30f; c.drawOval(x - 118f, 464f, x + 118f, 736f, s); s.color = col; s.strokeWidth = 22f; c.drawOval(x - 118f, 464f, x + 118f, 736f, s)
        p.color = white; c.drawCircle(x, 768f, 12f, p); c.drawRect(x - 10f, 790f, x + 10f, 810f, p); c.restore()
    }
    return HhSkin(
        1000f, 1260f, DARK, screen = RectF(), bezel = 0, bezelPad = 0f, menu = PointF(500f, 1216f),
        controls = unitKeys(0xFFF2F4F8.toInt(), 0xFF14686C.toInt(), "OK", lilac, lilac) + listOf(
            act(500f, 500f, 200f, 96f, 0xFF38A060.toInt(), 1 shl 18, "SOFT", 38f), act(500f, 616f, 200f, 96f, 0xFFF0B030.toInt(), 1 shl 19, "MEDIUM", 36f, INK), act(500f, 732f, 200f, 96f, 0xFFD8302C.toInt(), 1 shl 20, "HARD", 38f),
            act(500f, 860f, 200f, 104f, pink, 1 shl 16, "● TOSS", 38f), act(500f, 978f, 200f, 90f, pink, 1 shl 17, "■ SLICE", 34f),
            act(155f, 1110f, 250f, 100f, blue, 1 shl 21, "2P ●", 38f), act(415f, 1110f, 200f, 100f, blue, 1 shl 22, "2P ■", 38f), act(645f, 1110f, 190f, 100f, blue, 1 shl 23, "2P SOFT", 34f), act(870f, 1110f, 200f, 100f, blue, 1 shl 25, "2P HARD", 34f)),
        drawBody = { c, p, s ->
            domeUnit(c, p, s, 500f, 215f, teal, 0xFF0E5A5E.toInt(), white, intArrayOf(0xFF58B8F0.toInt(), 0xFFD0ECFC.toInt(), 0xFFF0D040.toInt()))
            racket(c, p, s, 205f, 8f, pink); racket(c, p, s, 795f, -8f, blue); c.drawText("1P", 100f, 1010f, type(34f, CAPTION)); c.drawText("2P", 900f, 1010f, type(34f, CAPTION))
        },
    )
}

/** The three attraction-park games: two feet and a key to decide for each player. [kind] 0 has every pad in its own colour; 1, from a photo, a pale mat with a red edge
 *  and one with a blue; 2, from a photo, one long bright mat with four star pads. */
private fun friendMats(kind: Int): HhSkin {
    val pads = when (kind) {
        0 -> intArrayOf(0xFFE03A34.toInt(), 0xFF2C6CD8.toInt(), 0xFFF08C28.toInt(), 0xFF34A850.toInt(), 0xFFF070A8.toInt(), 0xFF8040B0.toInt())
        1 -> intArrayOf(0xFFD8282C.toInt(), 0xFFD8282C.toInt(), 0xFFF08A1C.toInt(), 0xFF1C4CB0.toInt(), 0xFF1C4CB0.toInt(), 0xFF189448.toInt())
        else -> intArrayOf(0xFFE03C48.toInt(), 0xFF2CA060.toInt(), 0xFFE04890.toInt(), 0xFFE03C48.toInt(), 0xFF2CA060.toInt(), 0xFFE04890.toInt())
    }
    val cloth = when (kind) { 0 -> intArrayOf(0xFFF4F0DC.toInt(), 0xFFF4F0DC.toInt()); 1 -> intArrayOf(0xFFF0E6C4.toInt(), 0xFFF0E6C4.toInt()); else -> intArrayOf(0xFF3C8CD8.toInt(), 0xFF3C8CD8.toInt()) }
    val edges = if (kind == 1) intArrayOf(pads[0], pads[3]) else IntArray(2) { darker(cloth[it]) }
    val yellow = 0xFFF8D030.toInt(); val black = 0xFF1C1C22.toInt()
    fun y0(m: Int) = 36f + m * 500f
    fun star(x: Float, y: Float, r: Float, q: Float = 0.46f) = Path().apply { for (i in 0 until 10) { val a = Math.PI * i / 5 - Math.PI / 2; val d = if (i % 2 == 0) r else r * q; val u = x + (d * Math.cos(a)).toFloat(); val v = y + (d * Math.sin(a)).toFloat(); if (i == 0) moveTo(u, v) else lineTo(u, v) }; close() }
    val okX = if (kind == 1) 772f else 500f
    fun feet(m: Int) = listOf(
        Control(Kind.BUTTON, 262f, y0(m) + 300f, 160f, bw = 400f, bh = 320f, form = Form.OVAL, clear = true, bit = 1 shl (m * 3)), Control(Kind.BUTTON, 738f, y0(m) + 300f, 160f, bw = 400f, bh = 320f, form = Form.OVAL, clear = true, bit = 2 shl (m * 3)),
        if (kind == 1) act(okX, y0(m) + 66f, 360f, 116f, pads[m * 3 + 2], 4 shl (m * 3), if (m == 0) "★ OK" else "★★ OK", 46f) else pill(okX, y0(m) + 78f, 260f, 104f, pads[m * 3 + 2], 4 shl (m * 3), if (m == 0) "OK" else "2P OK", 44f))
    return HhSkin(
        1000f, 1080f, DARK, screen = RectF(), bezel = 0, bezelPad = 0f, menu = PointF(500f, 1048f),
        controls = feet(0) + feet(1),
        drawBody = { c, p, s ->
            for (m in 0..1) {
                val y = y0(m); val b = if (kind == 2 && m == 0) y + 500f else y + 474f; if (kind == 2 && m == 1) c.save().also { c.clipRect(0f, y - 16f, 1000f, y + 520f) }
                val o = if (kind != 2) box(24f, y - 10f, 976f, b, 30f) else box(24f, 26f, 976f, 1010f, 40f)
                if (kind != 2 || m == 0) shell(c, p, s, o, y - 10f, if (kind == 2) 1010f else b, cloth[m], edges[m])
                c.save(); c.clipPath(o)
                when (kind) {
                    0 -> { p.color = 0x24FFFFFF; for (i in 0 until 9) c.drawPath(Path().apply { moveTo(-60f + i * 130f, y + 480f); lineTo(0f + i * 130f, y + 480f); lineTo(200f + i * 130f, y - 20f); lineTo(140f + i * 130f, y - 20f); close() }, p) }
                    1 -> { // the washed-out print: balls, balloons and stripes
                        val pale = intArrayOf(0x50F0A050, 0x5070B060, 0x506088C8, 0x50D86060); val r = java.util.Random(5L + m)
                        for (i in 0 until 16) { p.color = pale[i % 4]; val u = 60f + r.nextInt(880); val v = y + r.nextInt(460); val q = 26f + r.nextInt(50); if (i % 3 == 0) { c.save(); c.rotate(r.nextInt(90).toFloat(), u, v); c.drawRect(u - q * 2, v - 14f, u + q * 2, v + 14f, p); c.restore() } else c.drawCircle(u, v, q, p) }
                        s.color = edges[m]; s.strokeWidth = 30f; c.drawPath(o, s) }
                    else -> { // stripes of every colour behind the pads
                        val r = java.util.Random(9L + m); val gay = intArrayOf(0xFFF070A8.toInt(), 0xFF58D0E8.toInt(), 0xFF7C5CD0.toInt(), 0xFF58C868.toInt(), 0xFFF8D030.toInt(), 0xFF2C64C8.toInt())
                        for (i in 0 until 34) { p.color = gay[i % 6]; val u = r.nextInt(1000).toFloat(); val v = y + r.nextInt(500); if (i % 2 == 0) c.drawPath(star(u, v, 18f + r.nextInt(26)), p) else c.drawCircle(u, v, 8f + r.nextInt(20), p) }
                        s.color = 0xFF5CC8EC.toInt(); s.strokeWidth = 26f; c.drawPath(o, s) }
                }
                c.restore()
                for (f in 0..1) {
                    val x = 262f + f * 476f; val cy = y + 300f; val col = pads[m * 3 + f]
                    p.color = if (kind == 1) yellow else SNOW; c.drawOval(x - 212f, cy - 168f, x + 212f, cy + 168f, p); p.color = col; c.drawOval(x - 200f, cy - 156f, x + 200f, cy + 156f, p)
                    c.save(); c.scale(1f, 0.79f, x, cy)
                    when (kind) {
                        0 -> { s.color = darker(col); s.strokeWidth = 7f; c.drawCircle(x, cy, 148f, s); p.color = black; val d = if (f == 0) 1f else -1f
                            c.drawOval(x - 34f, cy - 36f, x + 34f, cy + 36f, p); c.drawOval(x - 24f - d * 4f, cy + 14f, x + 24f - d * 4f, cy + 92f, p); for (t in 0 until 5) c.drawCircle(x + d * (30f - t * 15f), cy - 60f + t * 3f, 11f - t * 1.3f, p) }
                        1 -> { s.color = SNOW; s.strokeWidth = 6f; if (f == 0) for (i in 0 until 14) { c.save(); c.rotate(i * 360f / 14, x, cy); c.drawPath(star(x, cy - 134f, 27f, 0.5f), s); c.restore() } else { c.drawCircle(x, cy, 154f, s); c.drawCircle(x, cy, 142f, s); for (i in -2..2) { val h = i * 48f; val w = Math.sqrt(142.0 * 142 - h * h).toFloat(); c.drawLine(x - w, cy + h, x + w, cy + h, s) } } }
                        else -> { p.color = 0xFFF08A28.toInt(); c.drawCircle(x, cy, 156f, p); p.color = 0xFFFCE040.toInt(); c.drawPath(star(x, cy + 6f, 142f, 0.5f), p); s.color = 0xFFD87818.toInt(); s.strokeWidth = 5f; c.drawPath(star(x, cy + 6f, 142f, 0.5f), s) }
                    }
                    c.restore()
                }
                c.drawText(if (m == 0) "1P" else "2P", 92f, y + 70f, type(48f, if (kind == 2) SNOW else if (kind == 1) edges[m] else black))
                if (kind == 2 && m == 1) c.restore()
            }
        },
    )
}
