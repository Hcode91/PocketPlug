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
 * Ball games and a pinball of around 1980 (Entex, Tiger, Epoch), Epoch's Dracula, and a two-game TV controller.
 * The lamps are where they are on the real units (the positions come from MAME's layouts, CC0); the cases round them are
 * PocketPlug's own drawings, made without photos. No makers' names or logos.
 */
internal fun ballGameSkin(id: String): HhSkin? = when (id) {
    "ebball" -> diamondGame(1)
    "ebball2" -> diamondGame(2)
    "ebball3" -> diamondGame(3)
    "ebknight" -> knightTable()
    "ebaskb2" -> pocketCourt()
    "dxfootb" -> replayFootball()
    "efball" -> tubeFootball()
    "edracula" -> castleGame()
    "easports" -> sportsPad()
    else -> null
}

private const val LIT = 0xFFFF2E24.toInt()
private const val LIT_GREEN = 0xFF35F060.toInt()
private const val TUBE = 0xFF7DF6EE.toInt()
private const val NIGHT = 0xFF0B0B10.toInt()

private fun type(size: Float, color: Int = Color.WHITE) = Paint(Paint.ANTI_ALIAS_FLAG).apply { textAlign = Paint.Align.CENTER; typeface = Typeface.DEFAULT_BOLD; textSize = size; this.color = color }

private fun shell(c: Canvas, p: Paint, s: Paint, l: Float, t: Float, r: Float, b: Float, k: Float, body: Int, edge: Int) {
    p.color = 0x55000000; c.drawRoundRect(l + 8f, t + 14f, r + 8f, b + 14f, k, k, p)
    p.color = body; c.drawRoundRect(l, t, r, b, k, k, p)
    p.color = Color.BLACK; p.shader = LinearGradient(0f, t, 0f, b, intArrayOf(0x30FFFFFF, 0x00FFFFFF, 0x2A000000), null, Shader.TileMode.CLAMP); c.drawRoundRect(l, t, r, b, k, k, p); p.shader = null
    s.color = edge; s.strokeWidth = 6f; c.drawRoundRect(l, t, r, b, k, k, s)
}

private fun key(x: Float, y: Float, w: Float, h: Float, col: Int, bit: Int, face: String, size: Float = 30f, ink: Int = Color.WHITE) =
    Control(Kind.BUTTON, x, y, h / 2, bw = w, bh = h, form = Form.SOFT, color = col, base = 0xFF16171B.toInt(), bit = bit, face = face, faceSize = size, faceColor = ink)

private fun cross(x: Float, y: Float, r: Float, col: Int, base: Int, shift: Int = 0) =
    Control(Kind.STICK, x, y, r, color = col, base = base, pad = Pad.CROSS, eightWay = false, stickShift = shift)

/** "row.col,x,y ..." */
private fun lamps(list: String, sx: Float, sy: Float, k: Float, r: Float, color: Int = LIT) = list.split(' ').map { e ->
    val (at, x, y) = e.split(','); val (row, col) = at.split('.')
    Led(LedKind.ROUND, row.toInt(), col.toInt(), sx + x.toFloat() * k, sy + y.toFloat() * k, r, color)
}

private fun digit(row: Int, x: Float, y: Float, h: Float, color: Int = LIT) = Led(LedKind.DIGIT, row, 0, x, y, h, color)

private const val EBBALL_LAMPS = "7.0,87.5,8.5 7.1,91.5,8.5 6.0,87.5,12.5 6.1,91.5,12.5 6.2,95.5,12.5 7.2,87.5,16.5 7.3,91.5,16.5 4.3,3.7,49.7 5.0,96.3,49.7 5.3,23.5,31.5 5.1,76.5,31.5 " +
    "5.2,50,25 4.2,14.5,54.5 4.1,50,37.5 4.0,85.5,54.5 2.3,50,72 0.0,50,77.5 0.1,50,83 0.2,50,88.5 1.0,46.5,94 1.3,53.5,94 3.0,71.5,63.5 3.1,62.5,54.5 " +
    "3.2,37.5,54.5 3.3,28.5,63.5 2.0,75,75 2.1,50,50 2.2,25,75 1.1,44,100 1.2,44,105.5 0.3,50,100 0.4,50,105.5 1.4,56,100 1.5,56,105.5"
private const val EBBALL_PRINT = "SCORE,9.5,4.7,3 COUNT,90,4.7,3 S,83.5,9.45,2.5 B,83.5,13.45,2.5 O,83.5,17.45,2.5 3B,3.7,46.75,2.5 2B,96.3,46.75,2.5 1B,23.5,28.55,2.5 " +
    "1B,76.5,28.55,2.5 HOME,40,23.75,2.5 RUN,60.5,23.75,2.5 B,44,110.55,2.5 S,50,110.55,2.5 B,56,110.55,2.5"
private const val EBBALL2_LAMPS = "4.0,17.5,8.5 4.1,21.5,8.5 5.0,17.5,12.5 5.1,21.5,12.5 5.2,25.5,12.5 4.2,17.5,16.5 4.3,21.5,16.5 3.3,67.5,8.5 3.2,83.5,8.5 3.1,67.5,14.5 3.0,83.5,14.5 " +
    "8.1,3.7,49.7 8.5,96.3,49.7 8.2,23.5,31.5 8.4,76.5,31.5 8.3,50,25 7.4,14.5,54.5 7.5,50,37.5 8.0,85.5,54.5 5.3,50,72 0.7,50,77.5 1.7,50,83 2.7,50,88.5 " +
    "9.7,46.5,94 9.0,53.5,94 7.3,71.5,63.5 7.2,62.5,54.5 7.1,37.5,54.5 7.0,28.5,63.5 6.0,75,75 6.1,50,50 6.2,25,75 9.5,44,100 9.4,44,105.5 6.3,50,100 " +
    "9.3,50,105.5 9.1,56,100 9.2,56,105.5"
private const val EBBALL2_PRINT = "COUNT,20,4.7,3 S,13.5,9.45,2.5 B,13.5,13.45,2.5 O,13.5,17.45,2.5 INNING,58,4.7,3 VISITOR,72.5,4.7,3 HOME,88.5,4.7,3 1B,3.7,46.75,2.5 1B,96.3,46.75,2.5 " +
    "3B,23.5,28.55,2.5 2B,76.5,28.55,2.5 HOME,40,23.75,2.5 RUN,60.5,23.75,2.5 B,44,110.55,2.5 S,50,110.55,2.5 B,56,110.55,2.5"
private const val EBBALL3_LAMPS = "4.0,7.5,8.5 4.1,11.5,8.5 3.0,7.5,12.5 3.1,11.5,12.5 3.2,15.5,12.5 4.2,7.5,16.5 4.3,11.5,16.5 9.2,3.7,49.7 9.4,96.3,49.7 9.1,23.5,31.5 9.5,76.5,31.5 " +
    "9.3,50,25 8.4,14.5,54.5 8.5,50,37.5 9.0,85.5,54.5 6.0,50,72 6.1,50,77.5 6.2,50,83 6.3,50,88.5 7.3,46.5,94 5.3,53.5,94 8.0,71.5,63.5 8.1,62.5,54.5 " +
    "8.2,37.5,54.5 8.3,28.5,63.5 5.0,75,75 5.1,50,50 5.2,25,75 7.2,89.5,81 7.4,44,100 7.5,44,105.5 6.4,50,100 6.5,50,105.5 5.4,56,100 5.5,56,105.5"
private const val EBBALL3_PRINT = "COUNT,10,4.7,3 S,3.5,9.45,2.5 B,3.5,13.45,2.5 O,3.5,17.45,2.5 INNING,53.5,10,3 H,71.5,10,3 V,86.5,10,3 3B,3.7,46.75,2.5 2B,96.3,46.75,2.5 " +
    "1B,23.5,28.55,2.5 1B,76.5,28.55,2.5 HOME,40,23.75,2.5 RUN,60.5,23.75,2.5 FOUL,90,78.25,2.5 B,44,110.55,2.5 S,50,110.55,2.5 B,56,110.55,2.5"
private const val PINBALL_LAMPS = "4.1,139,68 4.0,175,75 4.2,96,84 4.5,140,91 3.4,201,94 7.3,152,104 4.4,121,104 7.2,79,117 4.3,112,122 5.2,103,133 7.4,155,136 5.0,127,153 6.1,177,166 " +
    "3.3,220,197 5.1,141,210 5.3,160,210 3.2,220,210 5.4,119,220 3.1,220,223 6.4,88,231 6.2,200,236 3.0,220,236 6.0,99,241 6.3,183,241 8.4,118,253 " +
    "9.4,168,253 8.0,125,261 9.1,161,261 8.1,115,267 9.0,171,267 7.0,105,273 8.5,125,274 9.5,161,274 7.1,181,273 8.2,115,279 9.3,171,279 8.3,125,285 " +
    "9.2,161,285 6.5,143,296"
private const val COURT_LAMPS = "4.0,20.5,20.5 4.1,23.8,22 4.2,27,21.5 4.3,30.2,22 6.5,33.5,20.5 5.0,20.5,25.5 5.1,24.3,25 5.2,27,26.7 5.3,29.7,25 7.4,33.5,25.5 6.0,20.5,30.5 " +
    "6.1,23.8,29.5 6.2,27,30.5 6.3,30.2,29.5 7.5,33.5,30.5 7.0,20.5,35.5 7.1,23.8,36.5 7.2,27,35.5 7.3,30.2,36.5 8.4,33.5,35.5 8.0,20.5,40.5 8.1,24.3,41 " +
    "8.2,27,39.3 8.3,29.7,41 8.5,33.5,40.5 9.0,20.5,45.5 9.1,23.8,44 9.2,27,44.5 9.3,30.2,44 9.5,33.5,45.5 6.4,27,19.4 9.4,27,46.6"

/** The three baseball games: a ball park of lamps with its score board, the batter's big key below and the pitcher's five beside
 *  it. In a game for one the machine pitches and those five do nothing. */
private fun diamondGame(n: Int): HhSkin {
    val k = 8.6f; val sx = 70f; val sy = 66f
    fun x(v: Float) = sx + v * k
    fun y(v: Float) = sy + v * k
    val body = intArrayOf(0xFFE9E4D2.toInt(), 0xFF27406E.toInt(), 0xFF24252B.toInt())[n - 1]
    val edge = intArrayOf(0xFFB0A88C.toInt(), 0xFF14233F.toInt(), 0xFF0C0C10.toInt())[n - 1]
    val txt = if (n == 1) 0xFF2A2A30.toInt() else Color.WHITE
    val red = 0xFFD4262C.toInt(); val blue = 0xFF2A62C4.toInt(); val dark = 0xFF3C3F48.toInt()
    val leds = ArrayList(lamps(arrayOf(EBBALL_LAMPS, EBBALL2_LAMPS, EBBALL3_LAMPS)[n - 1], sx, sy, k, 15f))
    when (n) {
        1 -> leds += digit(8, x(9f), y(13f), 104f)
        2 -> { leds += digit(0, x(57.6f), y(12.5f), 94f); leds += digit(1, x(73.6f), y(12.5f), 94f); leds += digit(2, x(89.6f), y(12.5f), 94f) }
        else -> {
            for (i in 0 until 9) leds += Led(LedKind.ROUND, if (i < 6) 2 else 3, if (i < 6) i else i - 3, x(50f + i * 5.5f), y(15f), 21f, LIT, "${i + 1}", Color.WHITE)
            // the scores: the tens are one segment each, the other lights for the side at bat
            leds += digit(0, x(78f), y(6f), 76f); leds += digit(1, x(93f), y(6f), 76f)
            leds += Led(LedKind.BAR, 7, 0, x(73.4f), y(4.4f), 17f, LIT); leds += Led(LedKind.BAR, 4, 4, x(70.4f), y(4.4f), 17f, LIT)
            leds += Led(LedKind.BAR, 7, 1, x(88.4f), y(4.4f), 17f, LIT); leds += Led(LedKind.BAR, 4, 5, x(85.4f), y(4.4f), 17f, LIT)
        }
    }
    fun pitch(i: Int, bit: Int, name: String) = key(150f + (i % 5) * 175f, 1660f, 156f, 96f, blue, bit, name, 25f)
    val controls = arrayListOf(
        key(760f, 1300f, 300f, 230f, red, 0x10, "BAT", 78f),
        pitch(0, 0x20, "FAST"), pitch(1, 0x40, "CHANGE"), pitch(2, 0x80, "CURVE"), pitch(3, 0x100, "SLIDER"), pitch(4, 0x200, "KNUCKLE"),
        Control(Kind.SWITCH, 220f, 1175f, 34f, color = 0xFFC8CAD0.toInt(), option = 0, positions = listOf("1", "2"), label = "PLAYERS", labelAbove = true, labelSize = 27f, labelColor = txt),
    )
    when (n) {
        1 -> controls += key(290f, 1370f, 330f, 100f, dark, 0x400, "CHANGE SIDES", 34f)
        2 -> controls += key(290f, 1370f, 330f, 100f, 0xFFE0A21E.toInt(), 0x800, "STEAL", 40f, 0xFF1A1206.toInt())
        else -> {
            controls += Control(Kind.SWITCH, 440f, 1175f, 34f, color = 0xFFC8CAD0.toInt(), option = 1, positions = listOf("AM", "PRO"), label = "LEVEL", labelAbove = true, labelSize = 27f, labelColor = txt)
            controls += key(215f, 1310f, 250f, 100f, 0xFFE0A21E.toInt(), 0x800, "STEAL", 38f, 0xFF1A1206.toInt())
            controls += key(480f, 1310f, 220f, 100f, 0xFFE0A21E.toInt(), 0x400, "BUNT", 38f, 0xFF1A1206.toInt())
            controls += key(345f, 1440f, 480f, 90f, blue, 0x1000, "STEAL DEFENSE", 32f)
        }
    }
    val print = arrayOf(EBBALL_PRINT, EBBALL2_PRINT, EBBALL3_PRINT)[n - 1]
    return HhSkin(
        1000f, 1800f, 0xFF11131A.toInt(), screen = RectF(), bezel = 0, bezelPad = 0f, menu = PointF(925f, 1098f),
        controls = controls, leds = leds,
        drawBody = { c, p, s ->
            shell(c, p, s, 20f, 20f, 980f, 1780f, 60f, body, edge)
            p.color = NIGHT; c.drawRoundRect(50f, 48f, 950f, 1052f, 30f, 30f, p)
            // the park: grass between the foul lines, the infield, the bases
            c.save(); c.clipRect(50f, y(21f), 950f, 1052f)
            val park = Path().apply { moveTo(x(50f), y(103f)); lineTo(x(-3f), y(50f)); arcTo(RectF(x(-5f), y(20.5f), x(105f), y(130.5f)), 208f, 124f); lineTo(x(103f), y(50f)); close() }
            p.color = 0xFF1E7A3C.toInt(); c.drawPath(park, p)
            s.color = 0xFFF0F0EC.toInt(); s.strokeWidth = 5f; c.drawPath(park, s)
            c.restore()
            val infield = Path().apply { moveTo(x(50f), y(103f)); lineTo(x(22f), y(75f)); lineTo(x(50f), y(47f)); lineTo(x(78f), y(75f)); close() }
            p.color = 0xFFB4703A.toInt(); c.drawPath(infield, p)
            val grass = Path().apply { moveTo(x(50f), y(94f)); lineTo(x(31f), y(75f)); lineTo(x(50f), y(56f)); lineTo(x(69f), y(75f)); close() }
            p.color = 0xFF27894A.toInt(); c.drawPath(grass, p)
            p.color = 0xFFB4703A.toInt(); c.drawCircle(x(50f), y(72f), 34f, p); c.drawRect(x(47.4f), y(72f), x(52.6f), y(96f), p); c.drawCircle(x(50f), y(100f), 78f, p)
            p.color = 0xFFF4F4F0.toInt()
            for ((bx, by) in listOf(75f to 75f, 50f to 50f, 25f to 75f)) { c.save(); c.rotate(45f, x(bx), y(by)); c.drawRect(x(bx) - 24f, y(by) - 24f, x(bx) + 24f, y(by) + 24f, p); c.restore() }
            c.drawPath(Path().apply { moveTo(x(47f), y(97.5f)); lineTo(x(53f), y(97.5f)); lineTo(x(53f), y(101.5f)); lineTo(x(50f), y(104f)); lineTo(x(47f), y(101.5f)); close() }, p)
            p.color = 0xFF2C1A10.toInt(); for (l in leds) if (l.kind == LedKind.ROUND && l.y > y(22f)) c.drawCircle(l.x, l.y, 20f, p)
            for (e in print.split(' ')) { val (t, tx, ty, th) = e.split(','); c.drawText(t, x(tx.toFloat()), y(ty.toFloat()), type(th.toFloat() * k * 1.05f)) }
            if (n == 1) for (i in 0..1) { s.color = 0x40FFFFFF; s.strokeWidth = 3f; c.drawRoundRect(if (i == 0) 62f else 760f, 62f, if (i == 0) 236f else 938f, 232f, 14f, 14f, s) }
            p.color = 0x30000000; c.drawRoundRect(54f, 1552f, 946f, 1736f, 26f, 26f, p)
            c.drawText("PITCHER  (SECOND PLAYER)", 500f, 1590f, type(27f, txt)); c.drawText("BATTER", 760f, 1166f, type(30f, txt))
        },
    )
}

/** The pinball table: forty lamps for the ball, two flipper keys on the sides and the plunger. */
private fun knightTable(): HhSkin {
    val k = 4.95f; val sx = -240f; val sy = -262f
    fun x(v: Float) = sx + v * k
    fun y(v: Float) = sy + v * k
    val violet = 0xFF3A2470.toInt(); val gold = 0xFFE4B43C.toInt()
    return HhSkin(
        1000f, 1880f, 0xFF0A0810.toInt(), screen = RectF(), bezel = 0, bezelPad = 0f, menu = PointF(900f, 1400f),
        controls = listOf(
            Control(Kind.BUTTON, 190f, 1660f, 106f, color = 0xFFD42A2E.toInt(), bit = 4, label = "LEFT FLIPPER", labelSize = 28f),
            Control(Kind.BUTTON, 810f, 1660f, 106f, color = 0xFFD42A2E.toInt(), bit = 8, label = "RIGHT FLIPPER", labelSize = 28f),
            key(500f, 1560f, 230f, 120f, gold, 0x10, "SHOOT", 48f, 0xFF20160A.toInt()),
            Control(Kind.SWITCH, 500f, 1735f, 34f, color = 0xFFC8CAD0.toInt(), option = 0, positions = listOf("1", "2", "3", "4"), label = "SKILL", labelAbove = true, labelSize = 27f),
        ),
        leds = lamps(PINBALL_LAMPS, sx, sy, k, 15f) + listOf(digit(2, 440f, 1368f, 92f), digit(1, 505f, 1368f, 92f), digit(0, 570f, 1368f, 92f)),
        drawBody = { c, p, s ->
            shell(c, p, s, 20f, 20f, 980f, 1860f, 70f, 0xFF17181E.toInt(), 0xFF3A3C46.toInt())
            val table = Path().apply { moveTo(x(70f), y(278f)); lineTo(x(70f), y(120f)); cubicTo(x(74f), y(50f), x(225f), y(40f), x(227f), y(130f)); lineTo(x(227f), y(310f)); lineTo(x(70f), y(310f)); close() }
            p.color = Color.BLACK; p.shader = LinearGradient(0f, y(55f), 0f, y(310f), intArrayOf(0xFF241650.toInt(), 0xFF10102C.toInt(), 0xFF2A0F2C.toInt()), null, Shader.TileMode.CLAMP); c.drawPath(table, p); p.shader = null
            c.save(); c.clipPath(table)
            // a shield and stars of PocketPlug's own
            p.color = 0x40FFFFFF; for (i in 0 until 60) c.drawCircle(x(72f + (i * 53 % 150)), y(62f + (i * 37 % 170)), if (i % 5 == 0) 3.5f else 2f, p)
            val shield = Path().apply { moveTo(x(124f), y(160f)); lineTo(x(166f), y(160f)); lineTo(x(166f), y(182f)); cubicTo(x(166f), y(202f), x(152f), y(212f), x(145f), y(217f)); cubicTo(x(138f), y(212f), x(124f), y(202f), x(124f), y(182f)); close() }
            p.color = violet; c.drawPath(shield, p); s.color = gold; s.strokeWidth = 7f; c.drawPath(shield, s); c.drawLine(x(145f), y(163f), x(145f), y(214f), s); c.drawLine(x(126f), y(181f), x(164f), y(181f), s)
            // rings round the upper lamps: the bumpers
            for ((bx, by, col) in listOf(Triple(140f, 91f, 0xFFD23A40.toInt()), Triple(121f, 104f, 0xFF2E9A5A.toInt()), Triple(152f, 104f, 0xFF2E6AD0.toInt()), Triple(127f, 153f, gold), Triple(155f, 136f, 0xFFD23A40.toInt()))) {
                p.color = col; c.drawCircle(x(bx), y(by), 42f, p); p.color = 0xFFF2F2F2.toInt(); c.drawCircle(x(bx), y(by), 32f, p); p.color = 0xFF1A1424.toInt(); c.drawCircle(x(bx), y(by), 24f, p) }
            // the lane of the plunger, the slopes and the flippers
            p.color = 0xFF0C0C18.toInt(); c.drawRect(x(212f), y(170f), x(227f), y(310f), p); s.color = 0xFFB8BCC8.toInt(); s.strokeWidth = 8f; c.drawLine(x(211f), y(140f), x(211f), y(296f), s)
            c.drawPath(Path().apply { moveTo(x(76f), y(215f)); lineTo(x(76f), y(258f)); lineTo(x(106f), y(284f)) }, s); c.drawPath(Path().apply { moveTo(x(205f), y(215f)); lineTo(x(205f), y(258f)); lineTo(x(180f), y(284f)) }, s)
            s.color = gold; s.strokeWidth = 5f; c.drawCircle(x(120f), y(269f), 86f, s); c.drawCircle(x(166f), y(269f), 86f, s)
            c.restore()
            s.color = gold; s.strokeWidth = 8f; c.drawPath(table, s)
            p.color = 0xFF050508.toInt(); c.drawRoundRect(390f, 1306f, 620f, 1430f, 16f, 16f, p); s.color = gold; s.strokeWidth = 5f; c.drawRoundRect(390f, 1306f, 620f, 1430f, 16f, 16f, s)
            p.color = 0xFF0C0A12.toInt(); for (l in lamps(PINBALL_LAMPS, sx, sy, k, 15f)) c.drawCircle(l.x, l.y, 19f, p)
        },
    )
}

/** Basketball for two: the court upright between the players, the second player's keys above it. */
private fun pocketCourt(): HhSkin {
    val k = 33f; val sx = 500f - 27f * k; val sy = 390f - 18f * k
    fun x(v: Float) = sx + v * k
    fun y(v: Float) = sy + v * k
    val orange = 0xFFE27A22.toInt(); val white = 0xFFF2EFE6.toInt(); val black = 0xFF17181D.toInt()
    return HhSkin(
        1000f, 1960f, 0xFF120E0C.toInt(), screen = RectF(), bezel = 0, bezelPad = 0f, menu = PointF(500f, 90f),
        controls = listOf(
            cross(215f, 1690f, 150f, 0xFF2A2B31.toInt(), 0xFFB9B2A0.toInt()),
            Control(Kind.BUTTON, 850f, 1600f, 80f, color = 0xFFD42A2E.toInt(), bit = 0x20, label = "SHOOT", labelSize = 30f, labelColor = black),
            Control(Kind.BUTTON, 660f, 1720f, 80f, color = 0xFF2A62C4.toInt(), bit = 0x10, label = "PASS", labelSize = 30f, labelColor = black),
            cross(180f, 215f, 104f, 0xFF2A2B31.toInt(), 0xFFB9B2A0.toInt(), 12),
            Control(Kind.BUTTON, 880f, 190f, 54f, color = 0xFFD42A2E.toInt(), bit = 0x80, label = "SHOOT", labelSize = 24f, labelColor = black),
            Control(Kind.BUTTON, 735f, 215f, 54f, color = 0xFF2A62C4.toInt(), bit = 0x40, label = "PASS", labelSize = 24f, labelColor = black),
            Control(Kind.SWITCH, 455f, 1555f, 30f, color = 0xFF3A3C44.toInt(), option = 0, positions = listOf("AM", "PRO"), label = "LEVEL", labelAbove = true, labelSize = 26f, labelColor = black),
            Control(Kind.SWITCH, 455f, 1790f, 30f, color = 0xFF3A3C44.toInt(), option = 1, positions = listOf("1", "2"), label = "PLAYERS", labelAbove = true, labelSize = 26f, labelColor = black),
        ),
        leds = lamps(COURT_LAMPS, sx, sy, k, 16f) + listOf(digit(1, 104f, 870f, 96f), digit(0, 172f, 870f, 96f), digit(3, 828f, 870f, 96f), digit(2, 896f, 870f, 96f)),
        drawBody = { c, p, s ->
            shell(c, p, s, 20f, 20f, 980f, 1940f, 60f, white, 0xFFB8AF98.toInt())
            p.color = black; c.drawRoundRect(48f, 352f, 952f, 1420f, 34f, 34f, p)
            p.color = 0xFFB06A34.toInt(); c.drawRect(x(19.3f), y(19.3f), x(34.7f), y(46.7f), p)
            p.color = 0x18000000; for (i in 0 until 8) c.drawRect(x(19.3f + i * 2f), y(19.3f), x(20.2f + i * 2f), y(46.7f), p)
            s.color = Color.WHITE; s.strokeWidth = 6f
            c.drawRect(x(19.3f), y(19.3f), x(34.7f), y(46.7f), s); c.drawLine(x(19.3f), y(33f), x(34.7f), y(33f), s); c.drawCircle(x(27f), y(33f), 1.7f * k, s)
            p.color = orange; c.drawRect(x(25.3f), y(19.3f), x(28.7f), y(25.8f), p); c.drawRect(x(25.3f), y(40.2f), x(28.7f), y(46.7f), p)
            c.drawRect(x(25.3f), y(19.3f), x(28.7f), y(25.8f), s); c.drawRect(x(25.3f), y(40.2f), x(28.7f), y(46.7f), s)
            c.drawArc(RectF(x(25.3f), y(24.1f), x(28.7f), y(27.5f)), 0f, 180f, false, s); c.drawArc(RectF(x(25.3f), y(38.5f), x(28.7f), y(41.9f)), 180f, 180f, false, s)
            p.color = 0xFF2A160A.toInt(); for (l in lamps(COURT_LAMPS, sx, sy, k, 16f)) c.drawCircle(l.x, l.y, 21f, p)
            for ((l, n) in listOf(66f to "PLAYER 1", 790f to "PLAYER 2")) { p.color = 0xFF050507.toInt(); c.drawRoundRect(l, 800f, l + 144f, 940f, 12f, 12f, p); c.drawText(n, l + 72f, 978f, type(25f)); c.drawText("SCORE", l + 72f, 784f, type(25f)) }
        },
    )
}

/** Football with an instant replay: a field of forty red and green lamp pairs running up the case. Red is the first player. */
private fun replayFootball(): HhSkin {
    val silver = 0xFFC9CCD2.toInt(); val black = 0xFF15161A.toInt(); val red = 0xFFD42A2E.toInt(); val green = 0xFF1F9A48.toInt()
    val top = 560f; val step = 78f
    fun lane(row: Int) = 860f - (row + 0.5f) * 180f
    val leds = ArrayList<Led>()
    for (i in 0 until 10) for (r in 0 until 4) {
        leds += Led(LedKind.ROUND, i, r * 2 + 1, lane(r), top + i * step + 24f, 15f, LIT_GREEN)
        leds += Led(LedKind.ROUND, i, r * 2, lane(r), top + i * step + 56f, 15f, LIT)
    }
    for (i in 0 until 4) leds += digit(10 + i, 350f + i * 74f + (if (i > 1) 74f else 0f), 445f, 106f)
    return HhSkin(
        1000f, 1960f, 0xFF0F1210.toInt(), screen = RectF(), bezel = 0, bezelPad = 0f, menu = PointF(500f, 76f),
        controls = listOf(
            cross(215f, 1690f, 150f, red, 0xFF3A3C42.toInt()),
            Control(Kind.BUTTON, 850f, 1555f, 68f, color = red, bit = 0x10, label = "PASS", labelSize = 30f, labelColor = black),
            Control(Kind.BUTTON, 850f, 1775f, 68f, color = red, bit = 0x20, label = "KICK", labelSize = 30f, labelColor = black),
            key(550f, 1590f, 230f, 92f, red, 0x40, "SCORE", 36f), key(550f, 1750f, 230f, 92f, green, 0x80, "REPLAY", 36f),
            cross(180f, 215f, 104f, green, 0xFF3A3C42.toInt(), 12),
            Control(Kind.BUTTON, 735f, 200f, 54f, color = green, bit = 0x100, label = "PASS", labelSize = 24f, labelColor = black),
            Control(Kind.BUTTON, 880f, 200f, 54f, color = green, bit = 0x200, label = "KICK", labelSize = 24f, labelColor = black),
        ),
        leds = leds,
        drawBody = { c, p, s ->
            shell(c, p, s, 20f, 20f, 980f, 1940f, 60f, silver, 0xFF8A8D94.toInt())
            p.color = black; c.drawRoundRect(48f, 352f, 952f, 1420f, 34f, 34f, p)
            p.color = 0xFF050507.toInt(); c.drawRoundRect(260f, 376f, 740f, 514f, 14f, 14f, p); s.color = 0xFF50535C.toInt(); s.strokeWidth = 4f; c.drawRoundRect(260f, 376f, 740f, 514f, 14f, 14f, s)
            p.color = 0xFF1C5A34.toInt(); c.drawRect(140f, 540f, 860f, 1364f, p)
            s.color = 0xFFE8EAE6.toInt(); s.strokeWidth = 4f; c.drawRect(140f, 540f, 860f, 1364f, s)
            for (i in 0..10) c.drawLine(140f, top + i * step, 860f, top + i * step, s)
            val t = type(26f); for (i in 1 until 10) { val yd = if (i <= 5) i * 10 else 100 - i * 10; c.drawText("$yd", 96f, top + i * step + 9f, t); c.drawText("$yd", 904f, top + i * step + 9f, t) }
            p.color = 0xFF0C1A12.toInt(); for (l in leds) if (l.kind == LedKind.ROUND) c.drawCircle(l.x, l.y, 18f, p)
            c.drawText("SKILL", 550f, 1672f, type(25f, black)); c.drawText("SKILL", 550f, 1832f, type(25f, black))
            c.drawText("GREEN: PLAYER 2", 480f, 180f, type(28f, black)); c.drawText("RED: PLAYER 1", 215f, 1500f, type(28f, black))
        },
    )
}

/** Football on a fluorescent tube: ten figures that double as the field, two players to a line. */
private fun tubeFootball(): HhSkin {
    val k = 3.7f; val sx = 1000f - 145f * k; val sy = 330f
    fun x(v: Float) = sx + v * k
    fun y(v: Float) = sy + v * k
    val green = 0xFF1E8A48.toInt(); val yellow = 0xFFE9C232.toInt(); val dark = 0xFF22242A.toInt()
    val leds = ArrayList<Led>()
    for (d in 0 until 10) {
        val l = d * 30f
        for ((i, yy) in listOf(22.5f, 46.5f, 70.5f).withIndex()) { leds += Led(LedKind.HBAR, d, 8 + i, x(l + 10f), y(yy), 31f, TUBE); leds += Led(LedKind.ROUND, d, 4 + i, x(l + 10f), y(yy), 13f, TUBE) }
        for ((col, xx, yy) in listOf(Triple(3, 2.5f, 34.5f), Triple(2, 2.5f, 58.5f), Triple(0, 17.5f, 34.5f), Triple(1, 17.5f, 58.5f))) leds += Led(LedKind.BAR, d, col, x(l + xx), y(yy), 27f, TUBE)
        leds += Led(LedKind.ROUND, d, 7, x(l + 10f), y(9f), 12f, TUBE, "▲", 0xFF0A2424.toInt())
    }
    return HhSkin(
        2000f, 1080f, 0xFF0E1110.toInt(), screen = RectF(), bezel = 0, bezelPad = 0f, menu = PointF(1000f, 60f), landscape = true,
        controls = listOf(
            Control(Kind.BUTTON, 150f, 640f, 62f, bw = 150f, bh = 130f, form = Form.ARROW_UP, color = yellow, base = dark, bit = 1),
            Control(Kind.BUTTON, 150f, 900f, 62f, bw = 150f, bh = 130f, form = Form.ARROW_DOWN, color = yellow, base = dark, bit = 2),
            Control(Kind.BUTTON, 330f, 770f, 62f, bw = 150f, bh = 130f, form = Form.ARROW_RIGHT, color = yellow, base = dark, bit = 8, label = "FORWARD", labelSize = 26f),
            Control(Kind.BUTTON, 1690f, 850f, 86f, color = 0xFFD42A2E.toInt(), bit = 0x10, label = "PASS", labelSize = 32f),
            Control(Kind.BUTTON, 1860f, 720f, 88f, color = 0xFFD42A2E.toInt(), bit = 0x20, label = "KICK", labelSize = 32f),
            Control(Kind.BUTTON, 1750f, 180f, 40f, bw = 100f, bh = 84f, form = Form.ARROW_UP, color = 0xFFF0F0EC.toInt(), base = dark, bit = 0x1000),
            Control(Kind.BUTTON, 1750f, 300f, 40f, bw = 100f, bh = 84f, form = Form.ARROW_DOWN, color = 0xFFF0F0EC.toInt(), base = dark, bit = 0x2000),
            Control(Kind.BUTTON, 1880f, 240f, 50f, color = 0xFFF0F0EC.toInt(), bit = 0x100, label = "RETURN", labelSize = 24f),
            key(760f, 960f, 290f, 90f, dark, 0x40, "DOWN / FIELD", 32f), key(1080f, 960f, 290f, 90f, dark, 0x80, "SCORE / TIME", 32f),
            Control(Kind.SWITCH, 545f, 960f, 28f, color = 0xFFC8CAD0.toInt(), option = 0, positions = listOf("AM", "PRO"), label = "LEVEL", labelAbove = true, labelSize = 24f),
            Control(Kind.SWITCH, 1300f, 960f, 28f, color = 0xFFC8CAD0.toInt(), option = 1, positions = listOf("1", "2"), label = "PLAYERS", labelAbove = true, labelSize = 24f),
        ),
        leds = leds,
        drawBody = { c, p, s ->
            shell(c, p, s, 20f, 20f, 1980f, 1060f, 80f, 0xFF33363E.toInt(), 0xFF121318.toInt())
            p.color = green; c.drawRoundRect(x(-14f), y(-52f), x(304f), y(128f), 24f, 24f, p)
            p.color = 0xFFF0F2EE.toInt(); c.drawRect(x(-8f), y(-43f), x(298f), y(-22f), p); c.drawRect(x(-8f), y(98f), x(298f), y(119f), p)
            p.color = 0xFF050808.toInt(); c.drawRect(x(-5f), y(-19f), x(295f), y(95f), p)
            s.color = 0xFFD8DCD8.toInt(); s.strokeWidth = 6f; for (i in 1 until 10) c.drawLine(x(i * 30f - 5f), y(-4f), x(i * 30f - 5f), y(79f), s)
            val t = type(38f); for (i in 1 until 10) { val yd = if (i <= 5) i * 10 else 100 - i * 10; c.drawText("$yd", x(i * 30f - 5f), y(-7.5f), t); c.drawText("$yd", x(i * 30f - 5f), y(90.5f), t) }
            val ink = type(42f, 0xFF12502C.toInt())
            c.drawText("DOWN", x(30f), y(-28.5f), ink); c.drawText("FIELD POSITION", x(145f), y(-28.5f), ink); c.drawText("YARDS TO GO", x(259f), y(-28.5f), type(34f, 0xFF12502C.toInt()))
            c.drawText("HOME", x(30f), y(112.5f), ink); c.drawText("TIME REMAINING", x(145f), y(112.5f), ink); c.drawText("VISITOR", x(259f), y(112.5f), ink)
            c.drawText("PLAYER 2", 1815f, 112f, type(28f))
        },
    )
}

/** Dracula: a wide tube game, the castle on the bezel. */
private fun castleGame(): HhSkin {
    val red = 0xFFC8202A.toInt(); val black = 0xFF15141A.toInt()
    return HhSkin(
        2000f, 1080f, 0xFF08060C.toInt(), screen = RectF(260f, 190f, 1740f, 595f), bezel = 0xFF020203.toInt(), bezelPad = 22f, menu = PointF(1000f, 84f), landscape = true,
        controls = listOf(
            cross(330f, 850f, 160f, red, 0xFF35333C.toInt()),
            Control(Kind.BUTTON, 1690f, 850f, 118f, color = red, base = 0xFF35333C.toInt(), bit = 0x10, label = "", labelSize = 30f),
            Control(Kind.BUTTON, 880f, 850f, 34f, bw = 190f, bh = 74f, form = Form.PILL, color = 0xFF6A6874.toInt(), base = black, bit = 0x20, label = "SELECT", labelSize = 30f),
            Control(Kind.BUTTON, 1120f, 850f, 34f, bw = 190f, bh = 74f, form = Form.PILL, color = 0xFF6A6874.toInt(), base = black, bit = 0x40, label = "START", labelSize = 30f),
        ),
        drawBody = { c, p, s ->
            shell(c, p, s, 20f, 20f, 1980f, 1060f, 90f, black, 0xFF3E3A48.toInt())
            // the moon, bats and the battlements under the tube
            p.color = 0xFFE8DFA8.toInt(); c.drawPath(Path().apply { addCircle(1850f, 110f, 58f, Path.Direction.CW); op(Path().apply { addCircle(1824f, 96f, 52f, Path.Direction.CW) }, Path.Op.DIFFERENCE) }, p)
            fun bat(x: Float, y: Float, k: Float) { val b = Path().apply { moveTo(x, y); quadTo(x - 26f * k, y - 26f * k, x - 60f * k, y - 14f * k); quadTo(x - 44f * k, y - 2f * k, x - 40f * k, y + 14f * k); quadTo(x - 24f * k, y + 4f * k, x - 12f * k, y + 16f * k); lineTo(x, y + 26f * k)
                lineTo(x + 12f * k, y + 16f * k); quadTo(x + 24f * k, y + 4f * k, x + 40f * k, y + 14f * k); quadTo(x + 44f * k, y - 2f * k, x + 60f * k, y - 14f * k); quadTo(x + 26f * k, y - 26f * k, x, y); close() }; c.drawPath(b, p) }
            p.color = red; bat(150f, 120f, 1.1f); bat(330f, 90f, 0.7f); bat(1580f, 96f, 0.8f)
            p.color = 0xFF2A2632.toInt()
            val wall = Path().apply { moveTo(26f, 1000f); lineTo(26f, 700f); var x = 26f; while (x < 1970f) { lineTo(x, 672f); lineTo(x + 54f, 672f); lineTo(x + 54f, 706f); lineTo(x + 108f, 706f); x += 108f }; lineTo(1974f, 706f); lineTo(1974f, 1000f); quadTo(1970f, 1054f, 1900f, 1054f); lineTo(100f, 1054f); quadTo(30f, 1054f, 26f, 1000f); close() }
            c.drawPath(wall, p)
            s.color = 0xFF3A3644.toInt(); s.strokeWidth = 4f
            for (r in 0 until 6) { val yy = 760f + r * 50f; c.drawLine(40f, yy, 1960f, yy, s); var x = 70f + (r % 2) * 80f; while (x < 1960f) { c.drawLine(x, yy, x, (yy + 50f).coerceAtMost(1040f), s); x += 160f } }
            s.color = red; s.strokeWidth = 6f; c.drawRoundRect(232f, 162f, 1768f, 623f, 26f, 26f, s)
        },
    )
}

/** The controller of the two sports games: a grey pad with a stick, three keys in a curve and START. The first of its pair. */
private fun sportsPad(): HhSkin {
    val body = 0xFF26282E.toInt(); val silver = 0xFFB9BDC6.toInt(); val blue = 0xFF2458B8.toInt(); val txt = 0xFFE4E6EC.toInt()
    return HhSkin(
        1000f, 760f, 0xFF0B0A12.toInt(), screen = RectF(), bezel = 0, bezelPad = 0f, menu = PointF(500f, 560f),
        controls = listOf(
            Control(Kind.STICK, 235f, 350f, 142f, color = 0xFF14151A.toInt(), base = silver, pad = Pad.BALL, knob = 0.6f, dirs = intArrayOf(0x8000, 0x4000, 0x2000, 0x1000)),
            Control(Kind.BUTTON, 640f, 455f, 64f, color = blue, bit = 0x400, label = "A", labelSize = 40f, labelColor = txt),
            Control(Kind.BUTTON, 772f, 375f, 64f, color = blue, bit = 0x200, label = "B", labelSize = 40f, labelColor = txt),
            Control(Kind.BUTTON, 890f, 280f, 64f, color = blue, bit = 0x800, label = "C", labelSize = 40f, labelColor = txt),
            Control(Kind.BUTTON, 500f, 300f, 28f, bw = 126f, bh = 56f, form = Form.PILL, color = 0xFFD02A30.toInt(), bit = 0x100, label = "START", labelSize = 28f, labelColor = txt),
        ),
        drawBody = { c, p, s ->
            p.color = 0xFF08080A.toInt(); c.drawRoundRect(480f, -20f, 520f, 110f, 16f, 16f, p)
            val o = Path().apply { moveTo(500f, 90f); cubicTo(700f, 90f, 900f, 90f, 960f, 230f); cubicTo(1000f, 360f, 985f, 590f, 900f, 680f); cubicTo(840f, 735f, 760f, 700f, 710f, 640f)
                cubicTo(680f, 610f, 320f, 610f, 290f, 640f); cubicTo(240f, 700f, 160f, 735f, 100f, 680f); cubicTo(15f, 590f, 0f, 360f, 40f, 230f); cubicTo(100f, 90f, 300f, 90f, 500f, 90f); close() }
            c.save(); c.translate(8f, 14f); p.color = 0x55000000; c.drawPath(o, p); c.restore()
            p.color = body; c.drawPath(o, p)
            p.color = Color.BLACK; p.shader = LinearGradient(0f, 90f, 0f, 720f, intArrayOf(0x34FFFFFF, 0x00FFFFFF, 0x30000000), null, Shader.TileMode.CLAMP); c.drawPath(o, p); p.shader = null
            s.color = 0xFF101116.toInt(); s.strokeWidth = 6f; c.drawPath(o, s)
            p.color = silver; c.drawCircle(235f, 350f, 170f, p); p.color = body; c.drawCircle(235f, 350f, 156f, p)
            c.save(); c.rotate(-37f, 766f, 372f); p.color = silver; c.drawRoundRect(560f, 278f, 972f, 466f, 94f, 94f, p); p.color = body; c.drawRoundRect(570f, 288f, 962f, 456f, 84f, 84f, p); c.restore()
        },
    )
}
