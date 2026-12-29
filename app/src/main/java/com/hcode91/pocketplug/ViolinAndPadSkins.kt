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
 * A toy violin for the TV, consoles and a TV set with many games inside, two sports games of 1979 and a health planner. Not drawn after
 * photos: PocketPlug's own designs with the keys the real units have. The lamps are where they are on the real units
 * (the positions come from MAME's layouts, CC0). No makers' names, game logos or characters.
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
    val wood = 0xFFB8501E.toInt(); val deep = 0xFF6E2A0C.toInt(); val gold = 0xFFE8B84A.toInt(); val black = 0xFF17120F.toInt(); val white = 0xFFF4EEE2.toInt()
    fun bow(y: Float, h: Float, n: Int) = Control(Kind.BUTTON, 500f, y, h / 2, bw = 960f, bh = h, form = Form.SOFT, clear = true, ball = n)
    return HhSkin(
        1000f, 1180f, DARK, screen = RectF(), bezel = 0, bezelPad = 0f, menu = PointF(930f, 1130f),
        controls = listOf(
            disc(190f, 110f, 62f, black, 2, "▲", 46f, gold), disc(190f, 254f, 62f, black, 1, "▼", 46f, gold),
            disc(810f, 110f, 62f, 0xFF3FA85A.toInt(), 4, "OK", 40f), disc(810f, 254f, 62f, 0xFFD8443C.toInt(), 8, "BACK", 30f),
            bow(620f, 230f, 0), bow(1010f, 130f, 1),
            tile(290f, 815f, 270f, 100f, gold, 1 shl 20, "VIBRATO", 38f, black), tile(710f, 815f, 270f, 100f, gold, 1 shl 21, "2P VIBRATO", 34f, black)),
        leds = listOf(Led(LedKind.DIGIT, 0, 0, 500f, 366f, 96f, LIT)),
        drawBody = { c, p, s ->
            val o = Path().apply { moveTo(500f, 60f); cubicTo(700f, 50f, 800f, 150f, 770f, 300f); cubicTo(755f, 372f, 700f, 380f, 690f, 450f); cubicTo(684f, 520f, 760f, 540f, 820f, 620f)
                cubicTo(910f, 760f, 790f, 930f, 500f, 926f); cubicTo(210f, 930f, 90f, 760f, 180f, 620f); cubicTo(240f, 540f, 316f, 520f, 310f, 450f); cubicTo(300f, 380f, 245f, 372f, 230f, 300f); cubicTo(200f, 150f, 300f, 50f, 500f, 60f); close() }
            shell(c, p, s, o, 60f, 926f, wood, deep)
            p.color = 0x22FFE0A0; for (i in 0 until 7) c.drawRoundRect(330f + i * 52f, 90f, 344f + i * 52f, 900f, 7f, 7f, p)
            // the f-holes, the fingerboard, the bridge and four strings
            s.color = black; s.strokeWidth = 15f; s.strokeCap = Paint.Cap.ROUND
            for (m in listOf(1f, -1f)) c.drawPath(Path().apply { moveTo(500f + m * 176f, 470f); cubicTo(500f + m * 120f, 440f, 500f + m * 240f, 760f, 500f + m * 196f, 746f) }, s)
            s.strokeCap = Paint.Cap.BUTT
            p.color = black; c.drawPath(poly(452f, -20f, 548f, -20f, 566f, 290f, 434f, 290f), p); c.drawRoundRect(440f, 300f, 560f, 432f, 14f, 14f, p)
            p.color = 0xFFEBC98C.toInt(); c.drawRoundRect(410f, 736f, 590f, 764f, 10f, 10f, p)
            s.color = 0xFFDDE2E8.toInt(); s.strokeWidth = 4f; for (i in 0 until 4) { c.drawLine(464f + i * 24f, -20f, 470f + i * 20f, 296f, s); c.drawLine(446f + i * 36f, 440f, 446f + i * 36f, 900f, s) }
            // the bows
            for ((y, h) in listOf(620f to 1f, 1010f to 0.7f)) {
                p.color = 0x50000000; c.drawRoundRect(24f, y + 20f * h, 984f, y + 34f * h, 7f, 7f, p)
                p.color = 0xFF4A2410.toInt(); c.drawRoundRect(16f, y - 44f * h, 984f, y - 22f * h, 10f, 10f, p); p.color = white; c.drawRect(60f, y + 2f * h, 930f, y + 18f * h, p)
                p.color = black; c.drawRoundRect(880f, y - 26f * h, 950f, y + 26f * h, 8f, 8f, p); p.color = 0xFF4A2410.toInt(); c.drawPath(poly(16f, y - 40f * h, 66f, y - 40f * h, 62f, y + 22f * h), p)
                p.color = 0xFFC9CED8.toInt(); c.drawRoundRect(954f, y - 48f * h, 990f, y - 18f * h, 6f, 6f, p)
            }
            c.drawText("DRAG THE BOW FROM SIDE TO SIDE", 500f, 704f, type(27f, white)); c.drawText("2P BOW", 500f, 1084f, type(26f, 0xFFB8B4AC.toInt()))
        },
    )
}

/** The health planner: a small square box with a round pad of five keys (its shape as in the game's own picture of it), and the
 *  pedometer it reads beside it: a tap on that is a step. */
private fun walkingBox(): HhSkin {
    val white = 0xFFF1F3F5.toInt(); val edge = 0xFFA9B0B8.toInt(); val key = 0xFF8B929C.toInt(); val ink = 0xFF4A525E.toInt(); val green = 0xFF5FA83C.toInt()
    fun arrow(x: Float, y: Float, w: Float, h: Float, bit: Int, face: String) = Control(Kind.BUTTON, x, y, minOf(w, h) / 2, bw = w, bh = h, form = Form.PILL, color = key, bit = bit, face = face, faceSize = 44f)
    return HhSkin(
        1000f, 900f, DARK, screen = RectF(), bezel = 0, bezelPad = 0f, menu = PointF(930f, 60f),
        controls = listOf(
            arrow(330f, 190f, 190f, 110f, 0x200, "▲"), arrow(330f, 510f, 190f, 110f, 0x10, "▼"), arrow(170f, 350f, 110f, 190f, 0x1000, "◀"), arrow(490f, 350f, 110f, 190f, 0x400, "▶"),
            disc(330f, 350f, 88f, green, 0x8000, "OK", 54f), bar(330f, 716f, 260f, 84f, key, 0x10000, "BACK / END", ink),
            Control(Kind.BUTTON, 820f, 610f, 92f, bw = 184f, bh = 184f, form = Form.PILL, color = 0xFFE8862A.toInt(), bit = 1 shl 17, face = "STEP", faceSize = 48f)),
        drawBody = { c, p, s ->
            shell(c, p, s, box(20f, 40f, 640f, 850f, 70f), 40f, 850f, white, edge)
            p.color = 0xFFDDE1E6.toInt(); c.drawCircle(330f, 350f, 268f, p); s.color = edge; s.strokeWidth = 5f; c.drawCircle(330f, 350f, 268f, s)
            p.color = 0xFF3A4048.toInt(); c.drawRoundRect(170f, 812f, 490f, 832f, 8f, 8f, p)
            // the pedometer, its cable and its little window
            s.color = 0xFF3A4048.toInt(); s.strokeWidth = 14f; c.drawPath(Path().apply { moveTo(636f, 780f); cubicTo(740f, 860f, 820f, 860f, 820f, 760f) }, s)
            shell(c, p, s, box(690f, 220f, 950f, 770f, 120f), 220f, 770f, 0xFFDCE6EE.toInt(), edge)
            p.color = 0xFF8FA08A.toInt(); c.drawRoundRect(726f, 300f, 914f, 430f, 18f, 18f, p); s.color = 0xFF55604F.toInt(); s.strokeWidth = 5f; c.drawRoundRect(726f, 300f, 914f, 430f, 18f, 18f, s)
            // two footprints
            p.color = 0xFF2E3A2C.toInt()
            for ((x, y) in listOf(786f to 372f, 846f to 350f)) { c.drawOval(x - 15f, y - 26f, x + 15f, y + 14f, p); c.drawOval(x - 11f, y + 18f, x + 11f, y + 40f, p) }
            c.drawText("PEDOMETER", 820f, 480f, type(28f, ink))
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
    val cream = 0xFFEAE4D6.toInt(); val red = 0xFF9C2230.toInt(); val gold = 0xFFD8B468.toInt(); val black = 0xFF1C1B1E.toInt()
    fun pad(m: Int): List<Control> { val y = 270f + m * 460f; val h = m * 8; return listOf(
        Control(Kind.STICK, 210f, y + 20f, 134f, color = black, base = 0, pad = Pad.CROSS, eightWay = true, stickShift = STICK + h),
        disc(870f, y + 30f, 72f, red, A shl h, "A", 56f), disc(700f, y + 30f, 72f, red, B shl h, "B", 56f),
        bar(420f, y + 60f, 120f, 46f, black, SELECT shl h, "SELECT", red), bar(556f, y + 60f, 120f, 46f, black, START shl h, "START", red)) }
    return HhSkin(
        1000f, 960f, DARK, screen = RectF(), bezel = 0, bezelPad = 0f, menu = PointF(500f, 508f),
        controls = pad(0) + pad(1),
        drawBody = { c, p, s ->
            for (m in 0..1) { val y = 270f + m * 460f
                shell(c, p, s, box(18f, y - 190f, 982f, y + 200f, 40f), y - 190f, y + 200f, red, 0xFF5A0E18.toInt()); p.color = gold; c.drawRoundRect(52f, y - 156f, 948f, y + 166f, 26f, 26f, p); p.color = cream; c.drawRoundRect(60f, y - 148f, 940f, y + 158f, 20f, 20f, p)
                p.color = red; c.drawRoundRect(376f, y - 120f, 604f, y - 60f, 12f, 12f, p); c.drawText(if (m == 0) "I" else "II", 490f, y - 74f, type(44f, gold)) }
        },
    )
}

/** The pocket console with a switch between its two sets of games. */
private fun pocketWithSwitch(): HhSkin {
    val body = 0xFFD82C34.toInt(); val white = 0xFFF2F2F0.toInt(); val black = 0xFF1A1A1E.toInt(); val gold = 0xFFF0C050.toInt()
    return HhSkin(
        1000f, 1700f, DARK, screen = RectF(110f, 130f, 890f, 715f), bezel = 0xFF0E0F12.toInt(), bezelPad = 44f, menu = PointF(500f, 1640f),
        controls = listOf(
            Control(Kind.STICK, 262f, 1110f, 145f, color = black, base = white, pad = Pad.CROSS, stickShift = STICK),
            disc(850f, 1040f, 84f, gold, A, "A", 66f, black), disc(664f, 1160f, 84f, gold, B, "B", 66f, black),
            bar(390f, 1430f, 150f, 54f, white, SELECT, "SELECT", white), bar(610f, 1430f, 150f, 54f, white, START, "START", white),
            Control(Kind.SWITCH, 500f, 880f, 32f, color = gold, option = 0, positions = listOf("508", "130"), label = "GAMES", labelAbove = true, labelSize = 26f)),
        drawBody = { c, p, s ->
            shell(c, p, s, box(24f, 20f, 976f, 1676f, 90f), 20f, 1676f, body, 0xFF7E1016.toInt())
            p.color = 0x30000000; c.drawCircle(262f, 1110f, 182f, p); c.save(); c.rotate(-24f, 757f, 1100f); c.drawRoundRect(556f, 990f, 958f, 1210f, 110f, 110f, p); c.restore()
            p.color = 0x55000000; c.save(); c.rotate(-24f, 820f, 1560f); for (i in 0 until 6) c.drawRoundRect(720f + i * 36f, 1510f, 734f + i * 36f, 1610f, 7f, 7f, p); c.restore()
        },
    )
}

/** The long pocket console: a flat dark slab with the screen in the middle and coloured round keys. */
private fun longPocket(): HhSkin {
    val body = 0xFF20242E.toInt(); val key = 0xFF3A404E.toInt(); val txt = 0xFFC8CCD4.toInt(); val blue = 0xFF36A0F0.toInt(); val red = 0xFFE84850.toInt()
    return HhSkin(
        1720f, 800f, 0xFF0C0C10.toInt(), screen = RectF(480f, 110f, 1240f, 680f), bezel = 0xFF050506.toInt(), bezelPad = 26f, menu = PointF(860f, 742f), landscape = true,
        controls = listOf(
            Control(Kind.STICK, 236f, 330f, 140f, color = key, base = 0xFF12141A.toInt(), pad = Pad.CROSS, stickShift = STICK),
            disc(1590f, 330f, 66f, red, A, "A", 54f), disc(1470f, 450f, 66f, blue, B, "B", 54f), disc(1470f, 210f, 54f, red, A, "A", 42f), disc(1350f, 330f, 54f, blue, B, "B", 42f),
            bar(236f, 630f, 170f, 54f, key, SELECT, "SELECT", txt), bar(1484f, 630f, 170f, 54f, key, START, "START", txt)),
        drawBody = { c, p, s ->
            shell(c, p, s, box(22f, 26f, 1698f, 780f, 110f), 26f, 780f, body, 0xFF0A0B0F.toInt())
            s.color = blue; s.strokeWidth = 7f; c.drawPath(Path().apply { moveTo(420f, 60f); lineTo(420f, 746f) }, s); s.color = red; c.drawPath(Path().apply { moveTo(1300f, 60f); lineTo(1300f, 746f) }, s)
            p.color = 0x24FFFFFF; c.drawCircle(236f, 330f, 184f, p); p.color = 0x90000000.toInt(); for (i in 0 until 6) { c.drawCircle(176f + i * 24f, 720f, 6f, p); c.drawCircle(1424f + i * 24f, 720f, 6f, p) }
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
    val k = 36f; val sx = 50f; val sy = 40f                                     // the layout starts at 3, -2
    fun x(v: Float) = sx + (v - 3f) * k
    fun y(v: Float) = sy + (v + 2f) * k
    val body = 0xFFE8E2D0.toInt(); val green = 0xFF0C5A2C.toInt(); val white = 0xFFDCDCD6.toInt(); val black = 0xFF101010.toInt(); val ink = 0xFF2A2A2E.toInt()
    val red = 0xFFD03028.toInt(); val blue = 0xFF2C5CA8.toInt(); val yellow = 0xFFF0C030.toInt()
    val all = lamps(PARK_LAMPS, sx, sy, k, 13f)
    fun dia(l: Float, t: Float, w: Float) = poly(x(l + w / 2), y(t), x(l + w), y(t + w / 2), x(l + w / 2), y(t + w), x(l), y(t + w / 2))
    return HhSkin(
        1000f, 1960f, 0xFF14160F.toInt(), screen = RectF(), bezel = 0, bezelPad = 0f, menu = PointF(500f, 1912f),
        controls = listOf(
            tile(190f, 1585f, 270f, 170f, red, 0x10, "SWING", 54f), tile(118f, 1745f, 126f, 96f, blue, 0x40, "STEAL", 32f), tile(262f, 1745f, 126f, 96f, blue, 0x80, "SCORE", 32f),
            tile(810f, 1530f, 270f, 100f, red, 0x20, "PITCH", 46f), tile(738f, 1645f, 126f, 90f, yellow, 0x1000, "FAST", 32f, black), tile(882f, 1645f, 126f, 90f, yellow, 0x400, "SLOW", 32f, black),
            tile(738f, 1750f, 126f, 90f, yellow, 0x200, "◀ CURVE", 24f, black), tile(882f, 1750f, 126f, 90f, yellow, 0x800, "CURVE ▶", 24f, black), tile(810f, 1845f, 270f, 70f, blue, 0x100, "PICK OFF", 32f),
            slide(500f, 1620f, 0, "PLAYERS", ink, "1", "2", "P"),
            Control(Kind.BUTTON, 500f, 1770f, 34f, bw = 150f, bh = 68f, form = Form.PILL, color = 0xFF6A6E78.toInt(), base = black, label = "RESET", labelSize = 24f, labelColor = ink, reset = true)),
        leds = all + listOf(digit(8, x(7.75f), y(1.7f), 76f), digit(7, x(9.75f), y(1.7f), 76f), digit(6, x(21.2f), y(1.7f), 76f), digit(5, x(23.2f), y(1.7f), 76f)),
        drawBody = { c, p, s ->
            shell(c, p, s, box(16f, 14f, 984f, 1944f, 60f), 14f, 1944f, body, 0xFFA49C84.toInt())
            p.color = black; c.drawRoundRect(x(2.4f), y(-2f) - 6f, x(28.6f), y(33f), 20f, 20f, p)
            c.save(); c.clipRect(x(2.7f), y(3.6f), x(28.3f), y(32.8f)); c.drawColor(green)
            p.color = white; c.drawPath(dia(3f, 3.5f, 25f), p); p.color = green; c.drawPath(dia(3f, 3.1f, 25f), p); c.restore()
            p.color = white; c.drawPath(dia(5.5f, 8.5f, 20f), p); p.color = black; c.drawPath(dia(5.75f, 8.75f, 19.5f), p); p.color = green; c.drawPath(dia(7.25f, 10.25f, 16.5f), p)
            p.color = black; c.drawCircle(x(15.5f), y(15.5f), k, p); c.drawRect(x(14.97f), y(15.5f), x(16.03f), y(27.5f), p)
            p.color = white; c.drawPath(poly(x(14.5f), y(26.5f), x(16.5f), y(26.5f), x(16.5f), y(28f), x(15.5f), y(29f), x(14.5f), y(28f)), p)
            s.color = white; s.strokeWidth = 5f; for (l in listOf(11.8f, 17.8f)) c.drawRect(x(l), y(26.8f), x(l + 1.4f), y(31.2f), s)
            for (q in listOf(6.55f, 18f)) { c.drawRect(x(q), y(-0.5f), x(q + 6.4f), y(3.15f), s); c.drawLine(x(q + 2.15f), y(-0.5f), x(q + 2.15f), y(3.15f), s); c.drawLine(x(q + 4.2f), y(-0.5f), x(q + 4.2f), y(3.15f), s) }
            fun t(n: String, v: Float, w: Float, z: Float) = c.drawText(n, x(v), y(w), type(z, white))
            t("VISITOR", 9.75f, -0.75f, 30f); t("HOME TEAM", 21.2f, -0.75f, 30f); t("BALLS", 7.7f, 0.35f, 19f); t("STRIKES", 9.8f, 0.35f, 17f); t("AT BAT", 11.85f, 0.35f, 18f); t("AT BAT", 19.1f, 0.35f, 18f); t("OUTS", 21.2f, 0.35f, 19f); t("INNINGS", 23.3f, 0.35f, 17f)
            val hits = "FLY OUT,6.5,8.7 HOME RUN,9.5,7.7 GR. OUT,12.5,6.7 TRIPLE,6.5,11.7 GR. OUT,9.5,10.7 SINGLE,12.5,9.7 FLY OUT,18.5,6.7 FLY OUT,21.5,7.7 DOUBLE,24.5,8.7 SINGLE,18.5,9.7 SINGLE,21.5,10.7 GR. OUT,24.5,11.7"
            for (h in Regex("([A-Z. ]+),([\\d.]+),([\\d.]+)").findAll(hits)) { val (n, a, b) = h.destructured; t(n.trim(), a.toFloat(), b.toFloat(), 20f) }
            t("P", 15.5f, 14.2f, 32f); t("2nd", 15.5f, 8f, 30f); t("3rd", 4.3f, 18.9f, 30f); t("1st", 26.7f, 18.9f, 30f); t("STRIKE", 15.5f, 32.4f, 32f); t("FOUL", 7.9f, 24.9f, 26f); t("FOUL", 23.2f, 24.9f, 26f)
            t("CURVE", 10f, 27.8f, 26f); t("BALL", 10.4f, 30.8f, 26f); t("CURVE", 21f, 27.8f, 26f); t("BALL", 20.6f, 30.8f, 26f)
            p.color = 0xFF260606.toInt(); for (l in all) c.drawCircle(l.x, l.y, 16f, p)
            c.drawText("P: PRACTICE", 500f, 1708f, type(20f, ink))
            for ((n, v) in listOf("BATTER" to 190f, "PITCHER" to 810f)) c.drawText(n, v, 1458f, type(30f, ink))
        },
    )
}

/** Football, basketball and soccer on one field of forty lamps; the lines under them change with the switch. */
private fun threeFields(): HhSkin {
    val k = 29f; val sx = 66f; val sy = 140f
    fun x(v: Float) = sx + v * k
    fun y(v: Float) = sy + v * k
    val body = 0xFF24303E.toInt(); val cream = 0xFFEDE6D2.toInt(); val black = 0xFF0E0E12.toInt(); val red = 0xFFD8322A.toInt()
    val all = lamps(FIELD_LAMPS, sx, sy, k, 15f)
    return HhSkin(
        1000f, 1560f, 0xFF0C0F14.toInt(), screen = RectF(), bezel = 0, bezelPad = 0f, menu = PointF(500f, 1504f),
        controls = listOf(
            slide(300f, 960f, 0, "GAME", cream, "1", "2", "3"), slide(790f, 960f, 1, "SKILL", cream, "1", "2"),
            Control(Kind.STICK, 270f, 1260f, 160f, color = 0xFFF0B030.toInt(), base = black, pad = Pad.KEYS, eightWay = false),
            disc(640f, 1330f, 82f, red, 0x20, "K", 66f), disc(830f, 1210f, 82f, red, 0x40, "P", 66f), tile(640f, 1160f, 130f, 80f, 0xFF4A78B8.toInt(), 0x10, "D", 46f)),
        leds = all + listOf(digit(6, x(9f), y(1.5f), 84f), digit(7, x(11f), y(1.5f), 84f), digit(8, x(18f), y(1.5f), 84f), digit(9, x(20f), y(1.5f), 84f)),
        drawBody = { c, p, s ->
            shell(c, p, s, box(16f, 14f, 984f, 1544f, 70f), 14f, 1544f, body, 0xFF0A0E14.toInt())
            p.color = black; c.drawRoundRect(38f, 60f, 962f, 850f, 30f, 30f, p); s.color = cream; s.strokeWidth = 5f; c.drawRoundRect(38f, 60f, 962f, 850f, 30f, 30f, s)
            c.drawText("HOME", x(5.5f), y(2.2f), type(30f, cream)); c.drawText("VISITORS", x(24.5f), y(2.2f), type(30f, cream))
            c.drawText("1 FOOTBALL   2 BASKETBALL   3 SOCCER", 300f, 1046f, type(20f, cream))
            c.drawText("KICK / SHOOT", 640f, 1444f, type(22f, cream)); c.drawText("PASS", 830f, 1324f, type(22f, cream)); c.drawText("STATUS", 640f, 1232f, type(22f, cream))
        },
        drawSwitched = { c, p, s, opt ->
            val g = opt[0]; val f = RectF(x(-0.6f), y(8.6f), x(29.6f), y(24.2f))
            p.color = intArrayOf(0xFF1E6A34.toInt(), 0xFFB07038.toInt(), 0xFF2E7C2E.toInt())[g]; c.drawRect(f, p)
            s.color = 0xE0FFFFFF.toInt(); s.strokeWidth = 4f; c.drawRect(f, s); val m = f.centerY(); val h = f.centerX()
            when (g) {
                0 -> { for (i in 1..9) { val v = f.left + f.width() * i / 10f; c.drawLine(v, f.top, v, f.bottom, s) }; for (i in 1..9) { val n = if (i <= 5) i * 10 else (10 - i) * 10; c.drawText("$n", f.left + f.width() * i / 10f, f.bottom - 12f, type(24f)) } }
                1 -> { c.drawLine(h, f.top, h, f.bottom, s); c.drawCircle(h, m, 62f, s); for (d in 0..1) { val e = if (d == 0) f.left else f.right; val q = if (d == 0) 1f else -1f; c.drawRect(minOf(e, e + q * 150f), m - 70f, maxOf(e, e + q * 150f), m + 70f, s); c.drawCircle(e + q * 150f, m, 70f, s); c.drawCircle(e + q * 34f, m, 18f, s) } }
                else -> { c.drawLine(h, f.top, h, f.bottom, s); c.drawCircle(h, m, 70f, s); for (d in 0..1) { val e = if (d == 0) f.left else f.right; val q = if (d == 0) 1f else -1f; c.drawRect(minOf(e, e + q * 130f), m - 130f, maxOf(e, e + q * 130f), m + 130f, s); c.drawRect(minOf(e, e + q * 56f), m - 68f, maxOf(e, e + q * 56f), m + 68f, s) } }
            }
            p.color = 0xFF2A0808.toInt(); for (l in all) c.drawCircle(l.x, l.y, 19f, p)
        },
    )
}
