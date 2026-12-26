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
import com.hcode91.pocketplug.HhSkin.Pad

/*
 * Skins of the two card-reading consoles, the camera sword, the dream-life consoles, the drum kit, the racing pad and the two
 * LED sports handhelds. None of them had a photo to go by yet: the keys are the real ones, the cases are our own.
 * No makers' names, game logos or characters.
 */
internal fun cardAndToySkin(id: String): HhSkin? = when (id) {
    "duelmast" -> duelStation()
    "dressmtv" -> dressReader()
    "drgqst" -> cameraSword()
    "dreamlif" -> dreamConsole(0xFFF29AC4, 0xFFB4557F, 0xFF8E5BD0, listOf("A", "B", "C"), yesNo = true)
    "dreamlss" -> dreamConsole(0xFF7A48C0, 0xFF452278, 0xFFF06AB0, listOf("A", "B", "C"), yesNo = false)
    "dsgnwrld" -> designerConsole()
    "drumsups" -> drumKit()
    "dturbogt" -> racingPad()
    "dunksunk" -> dunkOrSink()
    "drdunk" -> pocketHoops()
    else -> null
}

/** The slot where a card goes in: opens the list of cards instead of pressing a key of the machine. */
internal const val CARD_SLOT = 1 shl 30

private const val ROOM = 0xFF0B0814.toInt()
private const val PAPER = 0xFFF6F2EA.toInt()
private fun type(size: Float, color: Int = Color.WHITE) = Paint(Paint.ANTI_ALIAS_FLAG).apply { textAlign = Paint.Align.CENTER; typeface = Typeface.DEFAULT_BOLD; textSize = size; this.color = color }

private fun shell(c: Canvas, p: Paint, s: Paint, o: Path, top: Float, bottom: Float, body: Int, edge: Int) {
    c.save(); c.translate(8f, 14f); p.color = 0x55000000; c.drawPath(o, p); c.restore()
    p.color = body; c.drawPath(o, p)
    p.color = Color.BLACK; p.shader = LinearGradient(0f, top, 0f, bottom, intArrayOf(0x34FFFFFF, 0x00FFFFFF, 0x30000000), null, Shader.TileMode.CLAMP); c.drawPath(o, p); p.shader = null
    s.color = edge; s.strokeWidth = 6f; c.drawPath(o, s)
}
private fun box(l: Float, t: Float, r: Float, b: Float, k: Float) = Path().apply { addRoundRect(l, t, r, b, k, k, Path.Direction.CW) }
private fun cable(c: Canvas, p: Paint, x: Float, to: Float) { p.color = 0xFF08080A.toInt(); c.drawRoundRect(x - 20f, -20f, x + 20f, to, 16f, 16f, p); p.color = 0x28FFFFFF; c.drawRect(x - 10f, 0f, x - 5f, to, p) }
private fun round(x: Float, y: Float, r: Float, col: Int, bit: Int, label: String, ink: Int = Color.WHITE, base: Int = 0xFF17181C.toInt(), size: Float = 34f) =
    Control(Kind.BUTTON, x, y, r, color = col, base = base, bit = bit, label = label, labelSize = size, labelColor = ink)
private fun lozenge(x: Float, y: Float, w: Float, h: Float, col: Int, bit: Int, face: String, size: Float = 30f, ink: Int = Color.WHITE) =
    Control(Kind.BUTTON, x, y, h / 2, bw = w, bh = h, form = Form.PILL, color = col, bit = bit, face = face, faceSize = size, faceColor = ink)

/** A card standing in the slot, its back towards you: tap it to choose another. */
private fun card(c: Canvas, p: Paint, s: Paint, x: Float, y: Float, w: Float, h: Float, a: Int, b: Int) {
    c.save(); c.rotate(-4f, x, y)
    p.color = 0x55000000; c.drawRoundRect(x - w / 2 + 8f, y - h / 2 + 8f, x + w / 2 + 8f, y + h / 2, 14f, 14f, p)
    p.color = PAPER; c.drawRoundRect(x - w / 2, y - h / 2, x + w / 2, y + h / 2, 14f, 14f, p)
    p.color = a; c.drawRoundRect(x - w / 2 + 12f, y - h / 2 + 12f, x + w / 2 - 12f, y + h / 2, 8f, 8f, p)
    p.color = b; c.drawCircle(x, y - h * 0.06f, w * 0.27f, p); s.color = PAPER; s.strokeWidth = 5f; c.drawCircle(x, y - h * 0.06f, w * 0.2f, s)
    c.restore()
}

/** The duel station: a dark console with the scanner's slot along its top, a cross on the left and SCAN / CANCEL on the right. */
private fun duelStation(): HhSkin {
    val gold = 0xFFD9A02C.toInt()
    return HhSkin(
        1000f, 780f, ROOM, screen = RectF(), bezel = 0, bezelPad = 0f, menu = PointF(500f, 700f),
        controls = listOf(
            Control(Kind.STICK, 210f, 520f, 128f, color = 0xFF202228.toInt(), base = gold, pad = Pad.CROSS, eightWay = false, dirs = intArrayOf(4, 8, 0x20, 0x10)),
            round(840f, 440f, 68f, 0xFFD02A2A.toInt(), 1, "SCAN / OK", PAPER), round(690f, 560f, 58f, 0xFF2C62C8.toInt(), 2, "CANCEL", PAPER),
            lozenge(500f, 590f, 150f, 56f, 0xFF4A4E58.toInt(), 0x40, "PAUSE", 28f),
            Control(Kind.BUTTON, 500f, 200f, 120f, bw = 360f, bh = 300f, clear = true, bit = CARD_SLOT)),
        drawBody = { c, p, s ->
            cable(c, p, 900f, 300f)
            card(c, p, s, 500f, 190f, 210f, 300f, 0xFF1E3E8C.toInt(), gold)
            val o = Path().apply { moveTo(70f, 330f); lineTo(330f, 270f); lineTo(670f, 270f); lineTo(930f, 330f); quadTo(985f, 350f, 980f, 410f); lineTo(960f, 690f); quadTo(955f, 750f, 890f, 750f); lineTo(110f, 750f); quadTo(45f, 750f, 40f, 690f); lineTo(20f, 410f); quadTo(15f, 350f, 70f, 330f); close() }
            shell(c, p, s, o, 270f, 750f, 0xFF2A2C36.toInt(), 0xFF101116.toInt())
            // the slot with its light, a gold trim and two blades of colour
            p.color = 0xFF08080C.toInt(); c.drawRoundRect(350f, 296f, 650f, 336f, 12f, 12f, p); p.color = 0xFFE83A3A.toInt(); c.drawRoundRect(366f, 322f, 634f, 330f, 4f, 4f, p)
            s.color = gold; s.strokeWidth = 8f; c.drawPath(Path().apply { moveTo(60f, 400f); lineTo(330f, 350f); lineTo(670f, 350f); lineTo(940f, 400f) }, s)
            for ((g, col) in listOf(-1f to 0xFF2C62C8.toInt(), 1f to 0xFFB42828.toInt())) { p.color = col
                c.drawPath(Path().apply { moveTo(500f + g * 60f, 380f); lineTo(500f + g * 190f, 380f); lineTo(500f + g * 120f, 520f); lineTo(500f + g * 34f, 520f); close() }, p) }
            c.drawText("CARD", 500f, 412f, type(34f)); c.drawText("tap the slot", 500f, 452f, type(24f, 0xFFC8CCD8.toInt()))
        },
    )
}

/** The dress-up reader: a pink case like a jewel box, a cross and two hearts, and the slit that dress cards are drawn through. */
private fun dressReader(): HhSkin {
    val pink = 0xFFF6A6C8.toInt(); val rim = 0xFFC65C92.toInt(); val rose = 0xFFE8408C.toInt(); val gold = 0xFFF2CC54.toInt()
    fun heart(x: Float, y: Float, r: Float) = Path().apply { moveTo(x, y + r); cubicTo(x - r * 1.6f, y - r * 0.1f, x - r * 0.9f, y - r * 1.25f, x, y - r * 0.42f); cubicTo(x + r * 0.9f, y - r * 1.25f, x + r * 1.6f, y - r * 0.1f, x, y + r); close() }
    return HhSkin(
        1000f, 780f, ROOM, screen = RectF(), bezel = 0, bezelPad = 0f, menu = PointF(500f, 700f),
        controls = listOf(
            Control(Kind.STICK, 220f, 520f, 130f, color = 0xFFFFFFFF.toInt(), base = rose, pad = Pad.CROSS, eightWay = false),
            round(850f, 450f, 66f, rose, 0x10, "OK", 0xFF8E2A5C.toInt(), 0xFFFFE4F0.toInt()), round(710f, 580f, 58f, 0xFFB27AE0.toInt(), 0x20, "BACK", 0xFF8E2A5C.toInt(), 0xFFFFE4F0.toInt()),
            Control(Kind.BUTTON, 500f, 200f, 120f, bw = 340f, bh = 300f, clear = true, bit = CARD_SLOT)),
        drawBody = { c, p, s ->
            cable(c, p, 110f, 300f)
            card(c, p, s, 500f, 180f, 190f, 290f, 0xFFF078B0.toInt(), 0xFFFFD0E4.toInt())
            val o = Path().apply { moveTo(150f, 300f); quadTo(500f, 200f, 850f, 300f); quadTo(990f, 340f, 980f, 480f); quadTo(970f, 740f, 780f, 750f); lineTo(220f, 750f); quadTo(30f, 740f, 20f, 480f); quadTo(10f, 340f, 150f, 300f); close() }
            shell(c, p, s, o, 230f, 750f, pink, rim)
            p.color = 0xFF6E2448.toInt(); c.drawRoundRect(360f, 268f, 640f, 296f, 12f, 12f, p); p.color = 0x50FFFFFF; c.drawRoundRect(360f, 298f, 640f, 304f, 3f, 3f, p)
            // a string of pearls round the lid, and a jewel
            for (i in 0..24) { val t = i / 24f; val x = 90f + 820f * t; val y = 420f - 90f * (1 - (2 * t - 1) * (2 * t - 1)); p.color = rim; c.drawCircle(x + 2f, y + 3f, 11f, p); p.color = 0xFFFFF6FA.toInt(); c.drawCircle(x, y, 11f, p) }
            p.color = gold; c.drawPath(heart(500f, 500f, 92f), p); p.color = rose; c.drawPath(heart(500f, 496f, 70f), p); p.color = 0x60FFFFFF; c.drawPath(heart(478f, 474f, 22f), p)
            c.drawText("CARD", 500f, 400f, type(32f, 0xFF8E2A5C.toInt())); c.drawText("tap the slot", 500f, 632f, type(24f, 0xFF8E2A5C.toInt()))
        },
    )
}

/** The camera sword: the unit with its eye at the top and the sword lying in front of it. The cross cuts that way. */
private fun cameraSword(): HhSkin {
    val blade = 0xFFD8DEE8.toInt(); val gold = 0xFFE0B040.toInt(); val deep = 0xFF1C3C8C.toInt()
    return HhSkin(
        1000f, 780f, ROOM, screen = RectF(), bezel = 0, bezelPad = 0f, menu = PointF(500f, 716f),
        controls = listOf(
            Control(Kind.STICK, 250f, 524f, 160f, color = 0xFFECEFF6.toInt(), base = deep, pad = Pad.KEYS, eightWay = true),
            round(840f, 440f, 74f, 0xFFD03030.toInt(), 0x10, "GO ON", PAPER), round(690f, 580f, 60f, 0xFF2C8C5A.toInt(), 0x200, "POINT", PAPER)),
        drawBody = { c, p, s ->
            cable(c, p, 500f, 60f)
            // the unit: a blue block with a visor and the eye
            shell(c, p, s, Path().apply { moveTo(330f, 40f); lineTo(670f, 40f); lineTo(740f, 250f); lineTo(260f, 250f); close() }, 40f, 250f, deep, 0xFF0A1838.toInt())
            p.color = 0xFF101018.toInt(); c.drawRoundRect(380f, 84f, 620f, 200f, 40f, 40f, p); p.color = 0xFF3A1420.toInt(); c.drawCircle(500f, 142f, 44f, p); p.color = 0xFFB02030.toInt(); c.drawCircle(500f, 142f, 26f, p); p.color = 0x90FFFFFF.toInt(); c.drawCircle(490f, 132f, 9f, p)
            for (g in listOf(-1f, 1f)) { p.color = gold; c.drawPath(Path().apply { moveTo(500f + g * 130f, 60f); lineTo(500f + g * 168f, 60f); lineTo(500f + g * 220f, 230f); lineTo(500f + g * 150f, 230f); close() }, p) }
            // the sword, hilt at the lower right
            shell(c, p, s, box(40f, 300f, 960f, 764f, 80f), 300f, 764f, 0xFF20242E.toInt(), 0xFF0C0E12.toInt())
            c.save(); c.rotate(-90f, 500f, 520f); c.translate(0f, 0f)
            p.color = blade; c.drawPath(Path().apply { moveTo(500f, 372f); lineTo(522f, 400f); lineTo(522f, 560f); lineTo(478f, 560f); lineTo(478f, 400f); close() }, p)
            p.color = 0x40000000; c.drawRect(498f, 392f, 502f, 560f, p); p.color = gold; c.drawRoundRect(446f, 556f, 554f, 582f, 10f, 10f, p); p.color = 0xFF7A1E24.toInt(); c.drawRoundRect(484f, 582f, 516f, 640f, 8f, 8f, p); p.color = gold; c.drawCircle(500f, 648f, 16f, p)
            c.restore()
            c.drawText("CUT", 250f, 744f, type(30f, 0xFFC8D0E4.toInt())); c.drawText("or draw your cuts on the TV", 590f, 356f, type(26f, 0xFF98A2BC.toInt()))
        },
    )
}

/** The life consoles: a curvy case, four arrow keys round SELECT, three coloured buttons, and on the first one YES, NO and PAUSE too. */
private fun dreamConsole(body: Long, edge: Long, accent: Long, names: List<String>, yesNo: Boolean): HhSkin {
    val b = body.toInt(); val e = edge.toInt(); val a = accent.toInt(); val white = 0xFFFAF6FC.toInt()
    val keys = mutableListOf(
        Control(Kind.STICK, 230f, 420f, 160f, color = white, base = a, pad = Pad.WEDGES, eightWay = false, dirs = intArrayOf(4, 8, 1, 2)),
        round(690f, 330f, 58f, 0xFFF2C43A.toInt(), 0x20, names[0], white), round(840f, 410f, 58f, 0xFF3CB4D8.toInt(), 0x40, names[1], white), round(690f, 520f, 58f, 0xFF5CC46A.toInt(), 0x80, names[2], white),
        lozenge(520f, 420f, 150f, 64f, a, 0x10, "SELECT", 28f))
    if (yesNo) { keys += lozenge(520f, 540f, 130f, 50f, e, 0x800, "PAUSE", 24f); keys += lozenge(840f, 560f, 120f, 56f, 0xFF44A84E.toInt(), 0x100, "YES", 28f); keys += lozenge(840f, 640f, 120f, 56f, 0xFFD84848.toInt(), 0x200, "NO", 28f) }
    return HhSkin(
        1000f, 760f, ROOM, screen = RectF(), bezel = 0, bezelPad = 0f, menu = PointF(500f, 660f), controls = keys,
        drawBody = { c, p, s ->
            cable(c, p, 500f, 120f)
            val o = Path().apply { moveTo(240f, 110f); cubicTo(400f, 40f, 600f, 40f, 760f, 110f); cubicTo(1010f, 180f, 1010f, 600f, 860f, 700f); cubicTo(740f, 760f, 640f, 690f, 500f, 700f); cubicTo(360f, 690f, 260f, 760f, 140f, 700f); cubicTo(-10f, 600f, -10f, 180f, 240f, 110f); close() }
            shell(c, p, s, o, 60f, 730f, b, e)
            p.color = 0x24FFFFFF; c.drawPath(Path().apply { moveTo(300f, 130f); cubicTo(420f, 90f, 580f, 90f, 700f, 130f); cubicTo(640f, 250f, 360f, 250f, 300f, 130f); close() }, p)
            for ((x, y, r) in listOf(Triple(430f, 160f, 26f), Triple(500f, 180f, 38f), Triple(572f, 160f, 26f))) { p.color = white; c.drawPath(starPath(x, y, r), p) }
            p.color = 0x20000000; c.drawCircle(230f, 420f, 196f, p)
        },
    )
}

/** The designer's console: a slim case like a pattern book, an arrow pad and a row of four keys. */
private fun designerConsole(): HhSkin {
    val body = 0xFF3AB8B0.toInt(); val e = 0xFF1B6C68.toInt(); val pink = 0xFFF0609C.toInt(); val white = 0xFFFAF6FC.toInt()
    return HhSkin(
        1000f, 720f, ROOM, screen = RectF(), bezel = 0, bezelPad = 0f, menu = PointF(500f, 620f),
        controls = listOf(
            Control(Kind.STICK, 250f, 400f, 170f, color = pink, base = 0xFFFFD8E8.toInt(), pad = Pad.DISC, eightWay = false, dirs = intArrayOf(4, 8, 1, 2)),
            round(690f, 340f, 74f, pink, 0x10, "SELECT", white), round(860f, 340f, 58f, 0xFFF2C43A.toInt(), 0x20, "CANCEL", white, size = 28f),
            lozenge(690f, 530f, 150f, 62f, e, 0x40, "MENU", 28f), lozenge(860f, 530f, 150f, 62f, e, 0x800, "PAUSE", 28f)),
        drawBody = { c, p, s ->
            cable(c, p, 820f, 120f)
            shell(c, p, s, box(20f, 90f, 980f, 690f, 110f), 90f, 690f, body, e)
            // stitching all round, a tape measure across the top
            s.color = 0xB0FFFFFF.toInt(); s.strokeWidth = 5f; s.pathEffect = android.graphics.DashPathEffect(floatArrayOf(22f, 14f), 0f); c.drawRoundRect(48f, 118f, 952f, 662f, 88f, 88f, s); s.pathEffect = null
            p.color = 0xFFF6DE72.toInt(); c.drawRect(120f, 146f, 880f, 196f, p); p.color = 0xFF5A4A10.toInt()
            for (i in 0..37) c.drawRect(126f + i * 20f, 146f, 129f + i * 20f, if (i % 5 == 0) 178f else 164f, p)
            p.color = 0x22000000; c.drawCircle(250f, 400f, 206f, p)
        },
    )
}

/** The drum kit: five pads, each in its colour, and START. */
private fun drumKit(): HhSkin {
    fun pad(x: Float, y: Float, r: Float, col: Int, bit: Int) = Control(Kind.BUTTON, x, y, r, color = col, base = 0xFF26282E.toInt(), bit = bit)
    return HhSkin(
        1000f, 820f, ROOM, screen = RectF(), bezel = 0, bezelPad = 0f, menu = PointF(500f, 750f),
        controls = listOf(
            pad(200f, 250f, 118f, 0xFFD83434.toInt(), 0x2000), pad(800f, 250f, 118f, 0xFF38A850.toInt(), 0x4000),
            pad(180f, 560f, 126f, 0xFF3470D8.toInt(), 0x40), pad(500f, 480f, 126f, 0xFFEEC632.toInt(), 0x80), pad(820f, 560f, 126f, 0xFF8E4CC8.toInt(), 0x200),
            lozenge(500f, 230f, 190f, 76f, 0xFF50545E.toInt(), 0x20, "START", 34f)),
        drawBody = { c, p, s ->
            cable(c, p, 500f, 120f)
            val o = Path().apply { moveTo(200f, 80f); lineTo(800f, 80f); quadTo(980f, 90f, 985f, 260f); lineTo(985f, 600f); quadTo(960f, 800f, 760f, 790f); quadTo(500f, 700f, 240f, 790f); quadTo(40f, 800f, 15f, 600f); lineTo(15f, 260f); quadTo(20f, 90f, 200f, 80f); close() }
            shell(c, p, s, o, 80f, 800f, 0xFF3A3D46.toInt(), 0xFF15161A.toInt())
            // the rims of the pads and the speaker's slots
            for ((x, y, r) in listOf(Triple(200f, 250f, 150f), Triple(800f, 250f, 150f), Triple(180f, 560f, 158f), Triple(500f, 480f, 158f), Triple(820f, 560f, 158f))) {
                p.color = 0xFFC8CCD4.toInt(); c.drawCircle(x, y, r, p); p.color = 0xFF8A8E98.toInt(); c.drawCircle(x, y, r - 8f, p)
                for (i in 0 until 6) { val a = Math.toRadians(i * 60.0 + 30); p.color = 0xFFF0F2F6.toInt(); c.drawCircle(x + (r - 7f) * Math.cos(a).toFloat(), y + (r - 7f) * Math.sin(a).toFloat(), 9f, p) } }
            p.color = 0xFF17181C.toInt(); for (i in 0 until 5) c.drawRoundRect(420f + i * 36f, 118f, 432f + i * 36f, 168f, 6f, 6f, p)
        },
    )
}

/** The racing pad: a joystick pad shaped like a steering wheel. */
private fun racingPad(): HhSkin {
    val red = 0xFFC82020.toInt(); val dark = 0xFF1C1E24.toInt()
    return HhSkin(
        1000f, 760f, ROOM, screen = RectF(), bezel = 0, bezelPad = 0f, menu = PointF(500f, 610f),
        controls = listOf(
            Control(Kind.STICK, 250f, 400f, 130f, color = 0xFF30333C.toInt(), base = 0xFFB8BCC6.toInt(), pad = Pad.CROSS, eightWay = true, stickShift = 4),
            round(820f, 350f, 62f, red, 1, "A", 0xFF22242A.toInt(), dark), round(690f, 450f, 62f, 0xFFF0B020.toInt(), 2, "B", 0xFF22242A.toInt(), dark),
            lozenge(445f, 330f, 120f, 48f, dark, 4, "SELECT", 24f), lozenge(560f, 400f, 120f, 48f, dark, 8, "START", 24f)),
        drawBody = { c, p, s ->
            cable(c, p, 500f, 60f)
            // the rim, then the hub with the keys
            for ((w, col) in listOf(96f to 0xFF0A0B0E.toInt(), 84f to dark)) { s.color = col; s.strokeWidth = w; c.drawOval(70f, 70f, 930f, 700f, s) }
            s.color = red; s.strokeWidth = 84f; c.drawArc(70f, 70f, 930f, 700f, 200f, 34f, false, s); c.drawArc(70f, 70f, 930f, 700f, 306f, 34f, false, s)
            s.color = 0x30FFFFFF; s.strokeWidth = 8f; c.drawArc(46f, 46f, 954f, 724f, 200f, 140f, false, s)
            shell(c, p, s, Path().apply { moveTo(150f, 230f); lineTo(850f, 230f); quadTo(940f, 380f, 860f, 540f); lineTo(640f, 660f); lineTo(360f, 660f); lineTo(140f, 540f); quadTo(60f, 380f, 150f, 230f); close() }, 230f, 660f, 0xFFD4D8E0.toInt(), 0xFF7A7E8A.toInt())
            for (y in 0 until 2) for (x in 0 until 12) if ((x + y) % 2 == 0) { p.color = dark; c.drawRect(320f + x * 30f, 244f + y * 22f, 350f + x * 30f, 266f + y * 22f, p) }
        },
    )
}

/** Basketball or submarines: 5 columns of lamps under the hoop, four digits, two slides, a pad of four keys and SHOOT. */
private fun dunkOrSink(): HhSkin {
    val body = 0xFFE4E0D4.toInt(); val e = 0xFF9A9484.toInt(); val black = 0xFF121316.toInt(); val orange = 0xFFE8702A.toInt()
    val rows = listOf(6, 2, 5, 1, 4, 0)
    val leds = mutableListOf<Led>()
    for (x in 0 until 5) for ((i, b) in rows.withIndex()) leds += Led(LedKind.ROUND, x, b, 260f + x * 120f, 560f + i * 92f, 17f)
    leds += Led(LedKind.ROUND, 2, 3, 500f, 474f, 20f, 0xFFFF6A20.toInt())
    for ((i, r) in listOf(5, 6, 7, 8).withIndex()) leds += Led(LedKind.DIGIT, r, 0, listOf(250f, 340f, 660f, 750f)[i], 220f, 96f)
    return HhSkin(
        1000f, 1780f, 0xFF15130F.toInt(), screen = RectF(), bezel = 0, bezelPad = 0f, menu = PointF(500f, 1690f), leds = leds,
        controls = listOf(
            Control(Kind.STICK, 280f, 1470f, 160f, color = orange, base = black, pad = Pad.KEYS, eightWay = false),
            Control(Kind.BUTTON, 740f, 1470f, 96f, color = 0xFFD02828.toInt(), base = black, bit = 0x10, label = "SHOOT / FIRE", labelSize = 34f, labelColor = 0xFF2A2824.toInt()),
            Control(Kind.SWITCH, 280f, 1200f, 34f, color = orange, option = 0, positions = listOf("1", "2", "3"), label = "SKILL", labelAbove = true, labelColor = 0xFF2A2824.toInt(), labelSize = 28f),
            Control(Kind.SWITCH, 720f, 1204f, 52f, color = orange, option = 1, positions = listOf("DUNK", "SUNK"), label = "GAME", labelAbove = true, labelColor = 0xFF2A2824.toInt(), labelSize = 28f)),
        drawBody = { c, p, s ->
            shell(c, p, s, box(90f, 40f, 910f, 1750f, 110f), 40f, 1750f, body, e)
            p.color = black; c.drawRoundRect(140f, 90f, 860f, 1090f, 50f, 50f, p)
            // the score window and its captions: over the lamps for one game, under them for the other
            for ((x, a, b) in listOf(Triple(295f, "PERIOD", "HOME / SUBMARINE"), Triple(705f, "TIME", "VISITOR / DESTROYER"))) { s.color = 0xFF5A5E68.toInt(); s.strokeWidth = 4f; c.drawRoundRect(x - 125f, 150f, x + 125f, 290f, 14f, 14f, s)
                c.drawText(a, x, 134f, type(26f, 0xFFC8CCD4.toInt())); c.drawText(b, x, 326f, type(24f, 0xFFC8CCD4.toInt())) }
            // the court: key, circle, baskets' arc; waves along the bottom for the boats
            s.color = 0xFFE8E4DC.toInt(); s.strokeWidth = 5f
            c.drawRect(196f, 380f, 804f, 1060f, s); c.drawRect(400f, 380f, 600f, 700f, s); c.drawArc(400f, 610f, 600f, 790f, 0f, 180f, false, s); c.drawArc(230f, 180f, 770f, 900f, 20f, 140f, false, s)
            c.drawRoundRect(430f, 408f, 570f, 420f, 4f, 4f, s); s.color = orange; c.drawCircle(500f, 474f, 34f, s)
            s.color = 0xFF3C78B8.toInt(); s.strokeWidth = 5f; for (y in listOf(1022f, 1040f)) c.drawPath(Path().apply { moveTo(204f, y); for (i in 0 until 12) { val x = 204f + i * 49.5f; quadTo(x + 12f, y - 14f, x + 25f, y); quadTo(x + 37f, y + 14f, x + 49.5f, y) } }, s)
        },
    )
}

/** One-on-one basketball: 5 x 4 lamps and the hoop, one digit a side. */
private fun pocketHoops(): HhSkin {
    val body = 0xFFD8582A.toInt(); val e = 0xFF7E2A0E.toInt(); val black = 0xFF121316.toInt()
    val leds = mutableListOf<Led>()
    for ((i, r) in listOf(3, 2, 1, 0).withIndex()) for (b in 0 until 5) leds += Led(LedKind.ROUND, r, b, 260f + b * 120f, 600f + i * 120f, 18f)
    leds += Led(LedKind.ROUND, 0, 5, 500f, 480f, 20f, 0xFFFF6A20.toInt())
    leds += Led(LedKind.DIGIT, 5, 0, 290f, 1096f, 100f); leds += Led(LedKind.DIGIT, 4, 0, 710f, 1096f, 100f)
    return HhSkin(
        1000f, 1720f, 0xFF15100C.toInt(), screen = RectF(), bezel = 0, bezelPad = 0f, menu = PointF(500f, 1640f), leds = leds,
        controls = listOf(
            Control(Kind.STICK, 290f, 1430f, 156f, color = 0xFFF2EEE6.toInt(), base = black, pad = Pad.KEYS, eightWay = false),
            Control(Kind.BUTTON, 740f, 1430f, 94f, color = 0xFF2C62C8.toInt(), base = black, bit = 0x10, label = "SHOOT", labelSize = 36f),
            Control(Kind.SWITCH, 500f, 1262f, 34f, color = 0xFFF2EEE6.toInt(), option = 0, positions = listOf("1", "2"), label = "SKILL", labelAbove = true, labelSize = 28f)),
        drawBody = { c, p, s ->
            shell(c, p, s, box(100f, 200f, 900f, 1690f, 100f), 200f, 1690f, body, e)
            // a backboard stands up over the case
            shell(c, p, s, box(270f, 40f, 730f, 330f, 40f), 40f, 330f, 0xFFF2EEE6.toInt(), 0xFF9A948A.toInt()); s.color = body; s.strokeWidth = 12f; c.drawRect(410f, 130f, 590f, 270f, s)
            p.color = black; c.drawRoundRect(150f, 380f, 850f, 1180f, 46f, 46f, p)
            s.color = 0xFFE8E4DC.toInt(); s.strokeWidth = 5f
            c.drawRect(196f, 412f, 804f, 1010f, s); c.drawRect(400f, 412f, 600f, 690f, s); c.drawArc(400f, 600f, 600f, 780f, 0f, 180f, false, s); c.drawArc(230f, 150f, 770f, 930f, 25f, 130f, false, s)
            s.color = 0xFFFF6A20.toInt(); c.drawCircle(500f, 480f, 34f, s)
            c.drawText("HOME", 290f, 1172f, type(26f, 0xFFC8CCD4.toInt())); c.drawText("VISITOR", 710f, 1172f, type(26f, 0xFFC8CCD4.toInt()))
        },
    )
}
