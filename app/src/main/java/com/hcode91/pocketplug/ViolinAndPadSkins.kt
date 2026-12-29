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
 * A toy violin for the TV, consoles and a TV set with many games inside, two sports games of 1979 and a health planner. Drawn after
 * photos of the real units, except the wireless sports set, which is PocketPlug's own design with the keys the real one has.
 * The lamps are where they are on the real units (the positions come from MAME's layouts, CC0). No makers' names, game logos
 * or characters.
 */
internal fun violinAndPadSkin(id: String): HhSkin? = when (id) {
    "evio" -> violin()
    "exsprt48" -> twoRemotes()
    "fccomp88" -> compactPads()
    "fapocket" -> pocketWithSwitch()
    "f5_620" -> longPocket()
    "f2pbball" -> ballPark()
    "f3in1" -> threeFields()
    "ewalk2tv" -> walkingBox()
    else -> null
}

private const val DARK = 0xFF0B0814.toInt()
private const val LIT = 0xFFFF2E24.toInt()
private const val A = 0x01
private const val B = 0x02
private const val SELECT = 0x04
private const val START = 0x08
private const val STICK = 4

private fun type(size: Float, color: Int = Color.WHITE) = Paint(Paint.ANTI_ALIAS_FLAG).apply { textAlign = Paint.Align.CENTER; typeface = Typeface.DEFAULT_BOLD; textSize = size; this.color = color }
private fun box(l: Float, t: Float, r: Float, b: Float, k: Float) = Path().apply { addRoundRect(l, t, r, b, k, k, Path.Direction.CW) }
private fun poly(vararg v: Float) = Path().apply { moveTo(v[0], v[1]); for (i in 2 until v.size step 2) lineTo(v[i], v[i + 1]); close() }
private fun shell(c: Canvas, p: Paint, s: Paint, o: Path, top: Float, bottom: Float, body: Int, edge: Int) {
    c.save(); c.translate(8f, 14f); p.color = 0x55000000; c.drawPath(o, p); c.restore()
    p.color = body; c.drawPath(o, p)
    p.color = Color.BLACK; p.shader = LinearGradient(0f, top, 0f, bottom, intArrayOf(0x38FFFFFF, 0x00FFFFFF, 0x2C000000), null, Shader.TileMode.CLAMP); c.drawPath(o, p); p.shader = null
    s.color = edge; s.strokeWidth = 6f; c.drawPath(o, s)
}
private fun disc(x: Float, y: Float, r: Float, col: Int, bit: Int, face: String, size: Float, ink: Int = Color.WHITE) =
    Control(Kind.BUTTON, x, y, r, bw = 2 * r, bh = 2 * r, form = Form.PILL, color = col, bit = bit, face = face, faceSize = size, faceColor = ink)
private fun bar(x: Float, y: Float, w: Float, h: Float, col: Int, bit: Int, label: String, ink: Int) =
    Control(Kind.BUTTON, x, y, h / 2, bw = w, bh = h, form = Form.PILL, color = col, bit = bit, label = label, labelSize = 26f, labelColor = ink)
private fun tile(x: Float, y: Float, w: Float, h: Float, col: Int, bit: Int, face: String, size: Float, ink: Int = Color.WHITE) =
    Control(Kind.BUTTON, x, y, h / 2, bw = w, bh = h, form = Form.SOFT, color = col, base = 0xFF16171B.toInt(), bit = bit, face = face, faceSize = size, faceColor = ink)
private fun slide(x: Float, y: Float, opt: Int, name: String, ink: Int, vararg pos: String) =
    Control(Kind.SWITCH, x, y, 32f, color = 0xFFD8322A.toInt(), option = opt, positions = pos.toList(), label = name, labelAbove = true, labelSize = 24f, labelColor = ink)

/** The toy violin: the bow is dragged across it from side to side. The keys and the digit are on its body, the vibrato key at
 *  the neck, and a smaller second bow plays the other part. */
private fun violin(): HhSkin {
    val wood = 0xFF7A2C1C.toInt(); val deep = 0xFF3E120A.toInt(); val amber = 0xFFC96A1E.toInt(); val gold = 0xFFE8B84A.toInt(); val black = 0xFF17120F.toInt(); val white = 0xFFF4EEE2.toInt(); val green = 0xFF10261E.toInt()
    fun bow(y: Float, h: Float, n: Int) = Control(Kind.BUTTON, 500f, y, h / 2, bw = 960f, bh = h, form = Form.SOFT, clear = true, ball = n)
    return HhSkin(
        1000f, 1180f, DARK, screen = RectF(), bezel = 0, bezelPad = 0f, menu = PointF(930f, 1130f),
        controls = listOf(
            disc(190f, 110f, 62f, black, 2, "▲", 46f, gold), disc(190f, 254f, 62f, black, 1, "▼", 46f, gold),
            disc(810f, 110f, 62f, 0xFF3FA85A.toInt(), 4, "OK", 40f), disc(810f, 254f, 62f, 0xFFD8443C.toInt(), 8, "BACK", 30f),
            bow(620f, 230f, 0), bow(1010f, 130f, 1),
            tile(290f, 815f, 250f, 92f, amber, 1 shl 20, "VIBRATO", 38f), tile(710f, 815f, 250f, 92f, amber, 1 shl 21, "2P VIBRATO", 34f)),
        leds = listOf(Led(LedKind.DIGIT, 0, 0, 500f, 508f, 84f, LIT)),
        drawBody = { c, p, s ->
            // the slim frame on one side, open to the table behind it
            s.color = 0x55000000; s.strokeWidth = 54f; val bow = Path().apply { moveTo(440f, 360f); cubicTo(220f, 330f, 250f, 500f, 270f, 560f); cubicTo(180f, 620f, 120f, 740f, 180f, 830f) }
            c.save(); c.translate(8f, 14f); c.drawPath(bow, s); c.restore(); s.color = deep; s.strokeWidth = 56f; c.drawPath(bow, s); s.color = wood; s.strokeWidth = 42f; c.drawPath(bow, s)
            // the full side, with the square bite out of its waist
            val o = Path().apply { moveTo(500f, 350f); lineTo(620f, 350f); cubicTo(730f, 344f, 800f, 380f, 800f, 430f); lineTo(648f, 436f); lineTo(648f, 556f); lineTo(740f, 552f); cubicTo(860f, 590f, 920f, 700f, 880f, 810f)
                cubicTo(830f, 920f, 640f, 940f, 500f, 930f); lineTo(330f, 912f); cubicTo(250f, 890f, 210f, 850f, 240f, 780f); lineTo(420f, 700f); lineTo(420f, 350f); close() }
            shell(c, p, s, o, 350f, 930f, wood, deep)
            p.color = green; c.drawPath(poly(420f, 640f, 580f, 640f, 650f, 860f, 500f, 912f, 380f, 860f), p)
            // the chin rest: a black leaf with an amber one beside it
            c.save(); c.rotate(-32f, 250f, 880f); p.color = amber; c.drawOval(190f, 800f, 440f, 905f, p); p.color = black; c.drawOval(70f, 830f, 360f, 940f, p); p.color = 0x40FFFFFF; c.drawOval(110f, 846f, 270f, 876f, p); c.restore()
            // the neck, the head with its four pegs, the red block with the digit and the strings
            p.color = 0xFF4A160E.toInt(); c.drawPath(poly(452f, 96f, 548f, 96f, 572f, 440f, 428f, 440f), p); p.color = black; c.drawPath(poly(460f, 120f, 540f, 120f, 560f, 440f, 440f, 440f), p)
            p.color = deep; c.drawRoundRect(446f, 24f, 554f, 124f, 14f, 14f, p); p.color = amber; c.drawRoundRect(462f, -14f, 538f, 36f, 20f, 20f, p)
            for ((m, y) in listOf(1f to 52f, -1f to 66f, 1f to 96f, -1f to 110f)) { p.color = amber; c.drawRoundRect(minOf(500f + m * 54f, 500f + m * 140f), y - 14f, maxOf(500f + m * 54f, 500f + m * 140f), y + 14f, 14f, 14f, p) }
            p.color = 0xFFA01A24.toInt(); c.drawRoundRect(416f, 436f, 584f, 580f, 18f, 18f, p); p.color = black; c.drawRoundRect(440f, 452f, 560f, 564f, 12f, 12f, p)
            s.color = 0xFFDDE2E8.toInt(); s.strokeWidth = 5f; for (i in 0 until 4) { c.drawLine(470f + i * 20f, 118f, 452f + i * 32f, 436f, s); c.drawLine(446f + i * 36f, 580f, 446f + i * 36f, 846f, s) }
            // the bows
            for ((y, h) in listOf(620f to 1f, 1010f to 0.7f)) {
                p.color = 0x50000000; c.drawRoundRect(24f, y + 20f * h, 984f, y + 34f * h, 7f, 7f, p)
                p.color = 0xFF6A2418.toInt(); c.drawRoundRect(16f, y - 44f * h, 984f, y - 22f * h, 10f, 10f, p); p.color = white; c.drawRect(60f, y + 2f * h, 930f, y + 18f * h, p)
                p.color = black; c.drawRoundRect(880f, y - 26f * h, 950f, y + 26f * h, 8f, 8f, p); p.color = 0xFF6A2418.toInt(); c.drawPath(poly(16f, y - 40f * h, 66f, y - 40f * h, 62f, y + 22f * h), p)
                p.color = 0xFFC9CED8.toInt(); c.drawRoundRect(954f, y - 48f * h, 990f, y - 18f * h, 6f, 6f, p)
            }
            c.drawText("DRAG THE BOW FROM SIDE TO SIDE", 500f, 704f, type(27f, white)); c.drawText("2P BOW", 500f, 1084f, type(26f, 0xFFB8B4AC.toInt()))
        },
    )
}

/** The health planner: a small square box with a round pad of five keys (its shape as in the game's own picture of it), and the
 *  pedometer it reads beside it: a tap on that is a step. */
private fun walkingBox(): HhSkin {
    val white = 0xFFF3F4F5.toInt(); val edge = 0xFFA4A9B0.toInt(); val key = 0xFFB4B6BC.toInt(); val ink = 0xFF4A525E.toInt()
    fun arrow(x: Float, y: Float, bit: Int, face: String) = Control(Kind.BUTTON, x, y, 72f, bw = 144f, bh = 144f, form = Form.PILL, color = key, base = 0xFF8C9096.toInt(), bit = bit, face = face, faceSize = 46f)
    return HhSkin(
        1000f, 1180f, DARK, screen = RectF(), bezel = 0, bezelPad = 0f, menu = PointF(70f, 70f),
        controls = listOf(
            arrow(500f, 520f, 0x200, "▲"), arrow(500f, 900f, 0x10, "▼"), arrow(310f, 710f, 0x1000, "◀"), arrow(690f, 710f, 0x400, "▶"),
            disc(500f, 710f, 100f, key, 0x8000, "OK", 60f), Control(Kind.BUTTON, 190f, 990f, 76f, bw = 152f, bh = 152f, form = Form.PILL, color = key, base = 0xFF8C9096.toInt(), bit = 0x10000, label = "BACK / END", labelSize = 28f, labelColor = ink, labelAbove = true),
            Control(Kind.BUTTON, 800f, 262f, 74f, bw = 148f, bh = 88f, form = Form.PILL, color = 0xFFE8862A.toInt(), bit = 1 shl 17, face = "STEP", faceSize = 42f)),
        drawBody = { c, p, s ->
            // the picture and sound cables, and the pedometer standing in its slot
            for ((x, k) in listOf(190f to 0xFFF0C020.toInt(), 290f to 0xFFF4F4F4.toInt(), 390f to 0xFFD8242A.toInt())) {
                s.color = 0xFF17181C.toInt(); s.strokeWidth = 16f; c.drawPath(Path().apply { moveTo(x, 260f); cubicTo(x - 10f, 100f, 150f, 60f, 140f + (x - 190f) * 0.3f, -20f) }, s)
                p.color = k; c.drawRoundRect(x - 22f, 210f, x + 22f, 350f, 10f, 10f, p); p.color = 0x30000000; c.drawRect(x + 6f, 216f, x + 22f, 350f, p) }
            shell(c, p, s, box(690f, 14f, 910f, 420f, 60f), 14f, 420f, white, edge)
            p.color = 0xFFB9E6C0.toInt(); c.drawRoundRect(726f, 100f, 874f, 196f, 10f, 10f, p); s.color = edge; s.strokeWidth = 4f; c.drawRoundRect(726f, 100f, 874f, 196f, 10f, 10f, s)
            p.color = 0xFF3A5A40.toInt(); for ((x, y) in listOf(780f to 156f, 826f to 138f)) { c.drawOval(x - 13f, y - 24f, x + 13f, y + 10f, p); c.drawOval(x - 9f, y + 14f, x + 9f, y + 32f, p) }
            c.drawText("PEDOMETER", 800f, 72f, type(25f, ink))
            // the box, with the thicker front edge below
            shell(c, p, s, box(30f, 360f, 970f, 1160f, 110f), 360f, 1160f, 0xFFB9BDC4.toInt(), edge); shell(c, p, s, box(30f, 336f, 970f, 1110f, 110f), 336f, 1110f, white, edge)
            p.color = 0xFFE4DEE6.toInt(); c.drawCircle(500f, 710f, 300f, p)
            p.color = 0xFF17A864.toInt(); c.drawPath(poly(826f, 966f, 844f, 984f, 826f, 1002f, 808f, 984f), p); c.drawText("POWER", 826f, 1046f, type(26f, ink))
        },
    )
}

/** The wireless sports set: two white wands on their sides, a pad and four keys on each. */
private fun twoRemotes(): HhSkin {
    val white = 0xFFF0F2F5.toInt(); val edge = 0xFFA8AEB8.toInt(); val ink = 0xFF4A505C.toInt()
    val col = intArrayOf(0xFF2A78D0.toInt(), 0xFFE07820.toInt())
    fun wand(m: Int): List<Control> { val y = 250f + m * 500f; val h = m * 8; return listOf(
        Control(Kind.STICK, 215f, y, 130f, color = col[m], base = 0, pad = Pad.KEYS, stickShift = STICK + h),
        disc(880f, y - 70f, 70f, col[m], A shl h, "A", 56f), disc(715f, y + 30f, 70f, col[m], B shl h, "B", 56f), disc(560f, y - 60f, 52f, 0xFF8A919E.toInt(), 4 shl h, "C", 44f),
        bar(480f, y + 92f, 150f, 54f, 0xFF8A919E.toInt(), START shl h, if (m == 0) "START" else "2P START", ink)) }
    return HhSkin(
        1000f, 1010f, DARK, screen = RectF(), bezel = 0, bezelPad = 0f, menu = PointF(500f, 502f),
        controls = wand(0) + wand(1),
        drawBody = { c, p, s ->
            for (m in 0..1) { val y = 250f + m * 500f
                shell(c, p, s, box(18f, y - 206f, 982f, y + 206f, 120f), y - 206f, y + 206f, white, edge); s.color = col[m]; s.strokeWidth = 10f; c.drawRoundRect(40f, y - 184f, 960f, y + 184f, 100f, 100f, s)
                p.color = 0x33000000; for (i in 0 until 5) c.drawCircle(420f + i * 26f, y - 120f, 7f, p); c.drawText(if (m == 0) "1P" else "2P", 400f, y + 14f, type(46f, col[m])) }
        },
    )
}

/** The compact TV console with its two pads: cream and dark red, square keys on the first and round ones like it on the second. */
private fun compactPads(): HhSkin {
    val white = 0xFFF4F2EE.toInt(); val orange = 0xFFF0701E.toInt(); val grey = 0xFF8E9298.toInt(); val ink = 0xFF6A6E74.toInt()
    fun pad(m: Int): List<Control> { val y = 262f + m * 470f; val h = m * 8; return listOf(
        Control(Kind.STICK, 224f, y, 118f, color = orange, base = 0, pad = Pad.CROSS, eightWay = true, stickShift = STICK + h),
        disc(884f, y - 6f, 56f, orange, A shl h, "A", 44f), disc(776f, y + 84f, 56f, orange, B shl h, "B", 44f), disc(776f, y - 96f, 50f, orange, A shl h, "A", 36f), disc(668f, y - 6f, 50f, orange, B shl h, "B", 36f),
        disc(426f, y + 34f, 34f, grey, SELECT shl h, "", 20f), disc(536f, y + 34f, 34f, grey, START shl h, "", 20f)) }
    return HhSkin(
        1000f, 1000f, DARK, screen = RectF(), bezel = 0, bezelPad = 0f, menu = PointF(481f, 497f),
        controls = pad(0) + pad(1),
        drawBody = { c, p, s ->
            for (m in 0..1) { val y = 262f + m * 470f
                // the orange shoulders, then the body with a waist
                p.color = orange; c.drawRoundRect(110f, y - 222f, 350f, y - 100f, 60f, 60f, p); c.drawRoundRect(650f, y - 222f, 890f, y - 100f, 60f, 60f, p)
                val o = Path().apply { moveTo(224f, y - 200f); lineTo(776f, y - 200f); cubicTo(1050f, y - 200f, 1050f, y + 200f, 776f, y + 200f); cubicTo(690f, y + 200f, 660f, y + 140f, 580f, y + 140f)
                    lineTo(420f, y + 140f); cubicTo(340f, y + 140f, 310f, y + 200f, 224f, y + 200f); cubicTo(-50f, y + 200f, -50f, y - 200f, 224f, y - 200f); close() }
                shell(c, p, s, o, y - 200f, y + 200f, white, 0xFFC4C0B8.toInt())
                p.color = orange; c.drawRoundRect(400f, y - 158f, 562f, y - 112f, 10f, 10f, p); c.drawText(if (m == 0) "1P" else "2P", 481f, y - 122f, type(34f))
                c.drawText("SELECT", 426f, y + 100f, type(22f, ink)); c.drawText("START", 536f, y + 100f, type(22f, ink)) }
        },
    )
}

/** The pocket console with a switch between its two sets of games. */
private fun pocketWithSwitch(): HhSkin {
    val body = 0xFFB01A26.toInt(); val black = 0xFF17171A.toInt(); val ink = 0xFF2A2010.toInt()
    fun k(x: Float, y: Float, bit: Int, n: String) = Control(Kind.BUTTON, x, y, 64f, bw = 128f, bh = 128f, form = Form.PILL, color = black, bit = bit, label = n, labelSize = 34f, labelColor = ink)
    return HhSkin(
        1720f, 800f, 0xFF0C0C10.toInt(), screen = RectF(480f, 96f, 1160f, 606f), bezel = 0xFF050506.toInt(), bezelPad = 18f, menu = PointF(1600f, 704f), landscape = true,
        controls = listOf(
            Control(Kind.STICK, 280f, 390f, 150f, color = black, base = 0, pad = Pad.CROSS, stickShift = STICK),
            k(1516f, 190f, A, "AA"), k(1330f, 190f, B, "BB"), k(1516f, 420f, A, "A"), k(1330f, 420f, B, "B"),
            Control(Kind.BUTTON, 690f, 700f, 32f, bw = 130f, bh = 56f, form = Form.PILL, color = black, bit = SELECT), Control(Kind.BUTTON, 950f, 700f, 32f, bw = 130f, bh = 56f, form = Form.PILL, color = black, bit = START),
            Control(Kind.BUTTON, 200f, 146f, 26f, bw = 34f, bh = 76f, form = Form.SOFT, color = black, reset = true),
            Control(Kind.SWITCH, 280f, 706f, 28f, color = 0xFFE8C058.toInt(), option = 0, positions = listOf("508", "130"), label = "GAMES", labelAbove = true, labelSize = 24f)),
        drawBody = { c, p, s ->
            shell(c, p, s, box(18f, 16f, 1702f, 784f, 84f), 16f, 784f, body, 0xFF5E0A12.toInt())
            // the brushed gold plate
            val o = box(66f, 56f, 1654f, 640f, 44f); p.color = 0xFFD8AE48.toInt(); c.drawPath(o, p)
            c.save(); c.clipPath(o); for (i in 0 until 145) { p.color = if (i * 7 % 5 < 2) 0x22FFF2C0 else 0x14000000; c.drawRect(66f, 56f + i * 4f, 1654f, 58f + i * 4f + (i * 3 % 3), p) }
            p.color = Color.BLACK; p.shader = LinearGradient(66f, 56f, 1654f, 640f, intArrayOf(0x40FFFFFF, 0x00FFFFFF, 0x38000000, 0x20FFFFFF), null, Shader.TileMode.CLAMP); c.drawRect(66f, 56f, 1654f, 640f, p); p.shader = null; c.restore()
            s.color = 0xFF7E5C18.toInt(); s.strokeWidth = 4f; c.drawPath(o, s)
            c.drawText("RESET", 200f, 222f, type(26f, ink)); p.color = 0xFF3AD84A.toInt(); c.drawCircle(400f, 130f, 9f, p)
            c.drawText("SELECT", 690f, 662f, type(24f, 0xFFF0D8B0.toInt())); c.drawText("START", 950f, 662f, type(24f, 0xFFF0D8B0.toInt()))
        },
    )
}

/** The long pocket console: a flat dark slab with the screen in the middle and coloured round keys. */
private fun longPocket(): HhSkin {
    val body = 0xFFE23A40.toInt(); val blue = 0xFF3A8EE6.toInt(); val dark = 0xFF7E1218.toInt()
    return HhSkin(
        1720f, 800f, 0xFF0C0C10.toInt(), screen = RectF(476f, 100f, 1244f, 676f), bezel = 0xFF050506.toInt(), bezelPad = 26f, menu = PointF(860f, 744f), landscape = true,
        controls = listOf(
            Control(Kind.STICK, 224f, 300f, 124f, color = blue, base = 0, pad = Pad.CROSS, stickShift = STICK), Control(Kind.STICK, 300f, 590f, 84f, color = blue, base = dark, pad = Pad.BALL, knob = 0.72f, stickShift = STICK),
            disc(1608f, 290f, 58f, blue, A, "A", 50f), disc(1498f, 400f, 58f, blue, B, "B", 50f), disc(1498f, 180f, 58f, body, A, "X", 50f), disc(1388f, 290f, 58f, body, B, "Y", 50f),
            disc(1540f, 610f, 52f, blue, START, "ST", 38f), Control(Kind.BUTTON, 372f, 118f, 28f, bw = 50f, bh = 66f, form = Form.SOFT, color = blue, bit = SELECT, label = "SEL", labelSize = 24f)),
        drawBody = { c, p, s ->
            p.color = blue; c.drawRoundRect(300f, 6f, 500f, 60f, 18f, 18f, p)
            shell(c, p, s, box(22f, 26f, 1698f, 780f, 120f), 26f, 780f, body, dark)
            s.color = dark; s.strokeWidth = 5f; c.drawLine(424f, 28f, 424f, 778f, s); c.drawLine(1296f, 28f, 1296f, 778f, s)
            s.strokeWidth = 7f; for ((x, y) in listOf(1498f to 180f, 1388f to 290f)) c.drawCircle(x, y, 64f, s)
            p.color = 0x50000000; for (i in 0 until 5) c.drawCircle(1400f + i * 24f, 720f, 6f, p)
        },
    )
}

private fun lamps(list: String, sx: Float, sy: Float, k: Float, r: Float) = list.split(' ').map { e ->
    val (at, x, y) = e.split(','); val (row, col) = at.split('.')
    Led(LedKind.ROUND, row.toInt(), col.toInt(), sx + x.toFloat() * k, sy + y.toFloat() * k, r, LIT)
}
private fun digit(row: Int, x: Float, y: Float, h: Float) = Led(LedKind.DIGIT, row, 0, x, y, h, LIT)

private const val PARK_LAMPS = "8.7,8.75,3.65 6.7,16.2,3.65 0.3,3.5,9.5 3.2,6.5,8.5 2.3,9.5,7.5 1.2,3.5,12.5 2.2,6.5,11.5 1.3,9.5,10.5 0.4,15.5,7.5 0.5,18.5,8.5 3.4,21.5,9.5 1.4,15.5,10.5 3.3,18.5,11.5 2.4,21.5,12.5 " +
    "1.7,12.5,11.5 1.0,9.5,14.5 2.1,15.5,14.5 1.1,6.5,17.5 4.7,12.5,17.5 2.0,18.5,17.5 0.7,3.5,20.5 4.0,12.5,20.5 2.7,21.5,20.5 0.0,6.5,23.5 4.1,12.5,23.5 3.1,18.5,23.5 0.2,6.5,26.5 0.1,9.5,26.5 " +
    "4.2,12.5,26.5 3.0,15.5,26.5 1.5,18.5,26.5 4.4,9.5,29.5 3.7,12.5,29.5 4.3,15.5,29.5 4.6,9.5,32.5 3.5,12.5,32.5 4.5,15.5,32.5"
private const val FIELD_LAMPS = "0.0,0.5,10.5 0.1,4.5,10.5 0.2,8.5,10.5 0.3,12.5,10.5 0.4,16.5,10.5 0.5,20.5,10.5 0.6,24.5,10.5 0.7,28.5,10.5 1.0,0.5,13.5 1.1,4.5,13.5 1.2,8.5,13.5 1.3,12.5,13.5 1.4,16.5,13.5 1.5,20.5,13.5 " +
    "1.6,24.5,13.5 1.7,28.5,13.5 2.0,0.5,16.5 2.1,4.5,16.5 2.2,8.5,16.5 2.3,12.5,16.5 2.4,16.5,16.5 2.5,20.5,16.5 2.6,24.5,16.5 2.7,28.5,16.5 3.0,0.5,19.5 3.1,4.5,19.5 3.2,8.5,19.5 3.3,12.5,19.5 " +
    "3.4,16.5,19.5 3.5,20.5,19.5 3.6,24.5,19.5 3.7,28.5,19.5 4.0,0.5,22.5 4.1,4.5,22.5 4.2,8.5,22.5 4.3,12.5,22.5 4.4,16.5,22.5 4.5,20.5,22.5 4.6,24.5,22.5 4.7,28.5,22.5"

/** 2 Player Baseball: the diamond with the hits printed in the outfield and the score board on top, the batter's keys on the
 *  left and the pitcher's on the right. */
private fun ballPark(): HhSkin {
    val k = 34f; val sx = 75f; val sy = 462f                                    // the layout starts at 3, -2
    fun x(v: Float) = sx + (v - 3f) * k
    fun y(v: Float) = sy + (v + 2f) * k
    val body = 0xFFECE7DC.toInt(); val green = 0xFF23503E.toInt(); val white = 0xFFE6E6E0.toInt(); val black = 0xFF18191B.toInt(); val glass = 0xFF5A0C12.toInt(); val key = 0xFF33363A.toInt()
    val all = lamps(PARK_LAMPS, sx, sy, k, 13f)
    fun dia(l: Float, t: Float, w: Float) = poly(x(l + w / 2), y(t), x(l + w), y(t + w / 2), x(l + w / 2), y(t + w), x(l), y(t + w / 2))
    return HhSkin(
        1000f, 2320f, 0xFF14160F.toInt(), screen = RectF(), bezel = 0, bezelPad = 0f, menu = PointF(500f, 2262f),
        controls = listOf(
            // the pitcher's keys, in the compartment at the far end
            tile(150f, 200f, 170f, 130f, key, 0x200, "◀ CURVE", 32f, white), tile(850f, 200f, 170f, 130f, key, 0x800, "CURVE ▶", 32f, white), tile(382f, 160f, 210f, 110f, key, 0x1000, "FAST", 38f, white), tile(618f, 160f, 210f, 110f, key, 0x400, "SLOW", 38f, white), tile(500f, 300f, 446f, 96f, key, 0x100, "PICK OFF", 38f, white),
            tile(500f, 1890f, 330f, 100f, key, 0x40, "STEAL", 42f, white), tile(500f, 2160f, 330f, 110f, key, 0x10, "SWING", 48f, white), tile(210f, 2030f, 150f, 200f, key, 0x80, "SCORE", 36f, white), tile(730f, 2030f, 150f, 200f, key, 0x20, "PITCH", 36f, white),
            slide(210f, 1810f, 0, "PLAYERS", white, "1", "2", "P"),
            Control(Kind.BUTTON, 880f, 1950f, 40f, bw = 100f, bh = 90f, form = Form.SQUARE, color = key, base = black, label = "RESET", labelSize = 26f, labelColor = white, reset = true)),
        leds = all + listOf(digit(8, x(7.75f), y(1.7f), 72f), digit(7, x(9.75f), y(1.7f), 72f), digit(6, x(21.2f), y(1.7f), 72f), digit(5, x(23.2f), y(1.7f), 72f)),
        drawBody = { c, p, s ->
            shell(c, p, s, box(16f, 14f, 984f, 2306f, 70f), 14f, 2306f, body, 0xFFA49C8C.toInt())
            p.color = black; c.drawRoundRect(54f, 54f, 946f, 384f, 24f, 24f, p); c.drawRoundRect(54f, 1716f, 946f, 2272f, 24f, 24f, p)
            s.color = 0xFFC9C2B4.toInt(); s.strokeWidth = 6f; c.drawRoundRect(30f, 420f, 970f, 1690f, 40f, 40f, s)
            p.color = green; c.drawRoundRect(x(2.3f), y(-1.8f), x(28.7f), y(33.4f), 14f, 14f, p); p.color = glass; c.drawRoundRect(x(5.6f), y(-1.6f), x(25.4f), y(3.5f), 12f, 12f, p)
            // the foul lines, and the diamond as a red glass track between two white edges
            s.color = white; s.strokeWidth = 6f; c.drawLine(x(5.5f), y(18.5f), x(2.4f), y(15.4f), s); c.drawLine(x(25.5f), y(18.5f), x(28.6f), y(15.4f), s)
            p.color = white; c.drawPath(dia(5.5f, 8.5f, 20f), p); p.color = glass; c.drawPath(dia(5.8f, 8.8f, 19.4f), p); p.color = white; c.drawPath(dia(7.2f, 10.2f, 16.6f), p); p.color = green; c.drawPath(dia(7.4f, 10.4f, 16.2f), p)
            p.color = black; c.drawCircle(x(15.5f), y(15.5f), k, p); c.drawRect(x(14.97f), y(15.5f), x(16.03f), y(27.5f), p)
            p.color = white; c.drawPath(poly(x(14.5f), y(26.5f), x(16.5f), y(26.5f), x(16.5f), y(28f), x(15.5f), y(29f), x(14.5f), y(28f)), p)
            s.strokeWidth = 5f; for (l in listOf(11.8f, 17.8f)) c.drawRect(x(l), y(26.8f), x(l + 1.4f), y(31.2f), s)
            for (q in listOf(6.55f, 18f)) { c.drawRect(x(q), y(-0.5f), x(q + 6.4f), y(3.15f), s); c.drawLine(x(q + 2.15f), y(-0.5f), x(q + 2.15f), y(3.15f), s); c.drawLine(x(q + 4.2f), y(-0.5f), x(q + 4.2f), y(3.15f), s) }
            fun t(n: String, v: Float, w: Float, z: Float) = c.drawText(n, x(v), y(w), type(z, white))
            t("VISITOR", 9.75f, -0.75f, 28f); t("HOME TEAM", 21.2f, -0.75f, 28f); t("BALLS", 7.7f, 0.35f, 18f); t("STKS", 9.8f, 0.35f, 18f); t("AT BAT", 11.85f, 0.35f, 17f); t("AT BAT", 19.1f, 0.35f, 17f); t("OUTS", 21.2f, 0.35f, 18f); t("INGS", 23.3f, 0.35f, 18f)
            val hits = "FLY OUT,6.5,8.7 HOME RUN,9.5,7.7 GR. OUT,12.5,6.7 TRIPLE,6.5,11.7 GR. OUT,9.5,10.7 SINGLE,12.5,9.7 FLY OUT,18.5,6.7 FLY OUT,21.5,7.7 DOUBLE,24.5,8.7 SINGLE,18.5,9.7 SINGLE,21.5,10.7 GR. OUT,24.5,11.7"
            for (h in Regex("([A-Z. ]+),([\\d.]+),([\\d.]+)").findAll(hits)) { val (n, a, b) = h.destructured; t(n.trim(), a.toFloat(), b.toFloat(), 19f) }
            t("P", 15.5f, 14.2f, 32f); t("2ND", 15.5f, 8f, 28f); t("3RD", 4.2f, 19.9f, 28f); t("1ST", 26.8f, 19.9f, 28f); t("STRIKE", 15.5f, 32.4f, 32f); t("FOUL", 7.9f, 24.9f, 24f); t("FOUL", 23.2f, 24.9f, 24f)
            t("CURVE", 9.9f, 27.8f, 25f); t("BALL", 10.3f, 30.8f, 25f); t("CURVE", 21.1f, 27.8f, 25f); t("BALL", 20.7f, 30.8f, 25f)
            p.color = 0xFF260606.toInt(); for (l in all) c.drawCircle(l.x, l.y, 15f, p)
            c.drawText("PITCHER", 500f, 92f, type(26f, white)); c.drawText("P: PRACTICE", 210f, 1896f, type(20f, white))
        },
    )
}

/** Football, basketball and soccer on one field of forty lamps; the lines under them change with the switch. */
private fun threeFields(): HhSkin {
    val k = 34f; val kh = 25f; val sx = 307f; val sy = 18f
    fun x(v: Float) = sx + v * k
    fun y(v: Float) = sy + v * kh
    val body = 0xFFEFE9DC.toInt(); val white = 0xFFF6F2E8.toInt(); val black = 0xFF16171B.toInt(); val ink = 0xFF7E93B8.toInt()
    val all = FIELD_LAMPS.split(' ').map { e -> val (at, a, b) = e.split(','); val (row, col) = at.split('.'); Led(LedKind.ROUND, row.toInt(), col.toInt(), x(a.toFloat()), y(b.toFloat()), 14f, LIT) }
    fun tri(px: Float, py: Float, w: Float, h: Float, f: Form, bit: Int) = Control(Kind.BUTTON, px, py, minOf(w, h) / 2, bw = w, bh = h, form = f, color = white, base = 0xFF6A6862.toInt(), bit = bit)
    return HhSkin(
        1600f, 980f, 0xFF0C0F14.toInt(), screen = RectF(), bezel = 0, bezelPad = 0f, menu = PointF(1510f, 70f), landscape = true,
        controls = listOf(
            disc(170f, 790f, 62f, white, 0x10, "D", 50f, black), disc(330f, 790f, 62f, white, 0x20, "K", 50f, black), disc(490f, 790f, 62f, white, 0x40, "P", 50f, black),
            slide(700f, 800f, 0, "GAME", ink, "1", "2", "3"), slide(960f, 800f, 1, "SKILL", ink, "1", "2"),
            tri(1330f, 755f, 150f, 80f, Form.TRI_UP, 1), tri(1330f, 865f, 150f, 80f, Form.TRI_DOWN, 2), tri(1200f, 810f, 84f, 160f, Form.TRI_LEFT, 4), tri(1460f, 810f, 84f, 160f, Form.TRI_RIGHT, 8)),
        leds = all + listOf(digit(6, x(9f), 132f, 72f), digit(7, x(11f), 132f, 72f), digit(8, x(18f), 132f, 72f), digit(9, x(20f), 132f, 72f)),
        drawBody = { c, p, s ->
            shell(c, p, s, box(14f, 14f, 1586f, 966f, 60f), 14f, 966f, body, 0xFFA8A294.toInt())
            p.color = 0x28000000; for (m in 0..1) for (i in 0 until 4) c.drawRect(if (m == 0) 16f else 1508f, 250f + i * 40f, if (m == 0) 92f else 1584f, 258f + i * 40f, p)
            // the stadium: green lanes round a dark pitch
            p.color = 0xFFC8C1B2.toInt(); c.drawRoundRect(100f, 56f, 1500f, 664f, 304f, 304f, p); p.color = 0xFF1F7A34.toInt(); c.drawRoundRect(124f, 80f, 1476f, 640f, 280f, 280f, p)
            s.color = black; s.strokeWidth = 5f; for (i in 1..4) c.drawRoundRect(124f + i * 26f, 80f + i * 24f, 1476f - i * 26f, 640f - i * 24f, 280f - i * 24f, 280f - i * 24f, s)
            p.color = black; c.drawRoundRect(566f, 62f, 1034f, 196f, 12f, 12f, p)
            c.drawText("HOME", x(6f) - 10f, 146f, type(26f, white)); c.drawText("VISITORS", x(24f) + 14f, 146f, type(26f, white)); c.drawText("SCORE", 800f, 92f, type(26f, white))
            p.color = black; c.drawRoundRect(60f, 700f, 1540f, 934f, 24f, 24f, p)
            c.drawText("1 FOOTBALL  2 BASKETBALL  3 SOCCER", 800f, 906f, type(20f, ink)); c.drawText("STATUS", 170f, 890f, type(22f, ink)); c.drawText("KICK / SHOOT", 330f, 890f, type(22f, ink)); c.drawText("PASS", 490f, 890f, type(22f, ink))
        },
        drawSwitched = { c, p, s, opt ->
            val g = opt[0]; val f = RectF(x(-0.8f), y(8.4f), x(29.8f), y(24.4f)); val m = f.centerY(); val h = f.centerX()
            // the ends of the stadium, then the lines of the game
            val end = intArrayOf(0xFF6E3A8A.toInt(), 0xFFB07038.toInt(), 0xFFC4552A.toInt())[g]
            p.color = end; c.drawOval(f.left - 96f, m - 130f, f.left + 96f, m + 130f, p); c.drawOval(f.right - 96f, m - 130f, f.right + 96f, m + 130f, p)
            p.color = 0xFF1A1512.toInt(); c.drawRect(f, p); s.color = 0xE0FFFFFF.toInt(); s.strokeWidth = 4f; c.drawRect(f, s)
            when (g) {
                0 -> { for (i in 1..9) { val v = f.left + f.width() * i / 10f; c.drawLine(v, f.top, v, f.bottom, s) }; for (i in 1..9) { val n = if (i <= 5) i * 10 else (10 - i) * 10; c.drawText("$n", f.left + f.width() * i / 10f, f.bottom - 10f, type(24f)) } }
                1 -> { c.drawLine(h, f.top, h, f.bottom, s); c.drawCircle(h, m, 62f, s); for (d in 0..1) { val e = if (d == 0) f.left else f.right; val q = if (d == 0) 1f else -1f; c.drawRect(minOf(e, e + q * 160f), m - 70f, maxOf(e, e + q * 160f), m + 70f, s); c.drawCircle(e + q * 160f, m, 70f, s); c.drawCircle(e + q * 34f, m, 18f, s) } }
                else -> { c.drawLine(h, f.top, h, f.bottom, s); c.drawCircle(h, m, 70f, s); for (d in 0..1) { val e = if (d == 0) f.left else f.right; val q = if (d == 0) 1f else -1f; c.drawRect(minOf(e, e + q * 120f), m - 120f, maxOf(e, e + q * 120f), m + 120f, s); c.drawRect(minOf(e, e + q * 60f), m - 66f, maxOf(e, e + q * 60f), m + 66f, s) } }
            }
            p.color = 0xFF2A0808.toInt(); for (l in all) c.drawCircle(l.x, l.y, 17f, p)
        },
    )
}
