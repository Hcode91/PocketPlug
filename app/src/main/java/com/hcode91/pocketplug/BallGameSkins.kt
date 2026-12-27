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
 * Ball games and a pinball of around 1980 (Entex, Tiger, Epoch), Epoch's Dracula, and a two-game TV controller; then
 * Entex's and Epoch's space games, a bowling lane, a detective's console, a peg puzzle, a Soviet basketball game and the
 * karaoke microphone.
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
    "efootb4" -> colourField()
    "einvader" -> invaderCase()
    "einvader2" -> invaderTube()
    "egalaxn2" -> galaxyTube()
    "einspace" -> spaceTube()
    "elecbowl" -> bowlingLane()
    "elecdet" -> detectiveConsole()
    "eleciq" -> pegBoard()
    "elbaskb" -> sovietCourt()
    "ekara" -> singMic()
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

private fun cap(x: Float, y: Float, r: Float, col: Long, bit: Int, name: String, size: Float = 30f, ink: Int = Color.WHITE) =
    Control(Kind.BUTTON, x, y, r, color = col.toInt(), bit = bit, label = name, labelSize = size, labelColor = ink)

private fun slide(x: Float, y: Float, opt: Int, name: String, ink: Int, vararg pos: String) =
    Control(Kind.SWITCH, x, y, 32f, color = 0xFFC8CAD0.toInt(), option = opt, positions = pos.toList(), label = name, labelAbove = true, labelSize = 26f, labelColor = ink)

/** Colour football for two at the ends of a wide field: thirty places with a green and a red lamp each, digits above. */
private fun colourField(): HhSkin {
    val body = 0xFF1B1C22.toInt(); val green = 0xFF2BA052L; val red = 0xFFD42A2EL
    val fx = floatArrayOf(2.1f, 11.4f, 20.7f, 29.8f, 39.1f, 47.9f)
    fun x(i: Int) = 96f + fx[i] * 16.2f
    fun y(r: Int) = 665f + r * 120f
    val leds = ArrayList<Led>()
    for (r in 0 until 5) for (i in 0 until 6) {
        leds += Led(LedKind.ROUND, 9 - r, 5 - i, x(i) - 20f, y(r), 18f, LIT_GREEN); leds += Led(LedKind.ROUND, 4 - r, 5 - i, x(i) + 20f, y(r), 18f, LIT)
    }
    for ((i, dx) in listOf(170f, 246f, 462f, 538f, 754f, 830f).withIndex()) leds += digit(15 - i, dx, 450f, 100f, TUBE)
    return HhSkin(
        1000f, 1900f, 0xFF0C1210.toInt(), screen = RectF(), bezel = 0, bezelPad = 0f, menu = PointF(500f, 76f),
        controls = listOf(
            cross(220f, 1620f, 150f, red.toInt(), 0xFF3A3C44.toInt()),
            cap(560f, 1470f, 70f, red, 0x10, "RUN"), cap(730f, 1560f, 70f, red, 0x20, "PASS"), cap(880f, 1680f, 70f, red, 0x40, "KICK"),
            key(500f, 1330f, 250f, 92f, 0xFFE0A21E.toInt(), 0x80, "STATUS", 38f, 0xFF1A1206.toInt()),
            slide(460f, 1770f, 0, "PLAYERS", Color.WHITE, "1", "2"), slide(660f, 1770f, 1, "LEVEL", Color.WHITE, "AM", "PRO"),
            cross(175f, 200f, 100f, green.toInt(), 0xFF3A3C44.toInt(), 12),
            cap(640f, 165f, 48f, green, 0x100, "RUN", 23f), cap(765f, 185f, 48f, green, 0x200, "PASS", 23f), cap(890f, 165f, 48f, green, 0x400, "KICK", 23f),
        ),
        leds = leds,
        drawBody = { c, p, s ->
            shell(c, p, s, 20f, 20f, 980f, 1880f, 60f, body, 0xFF44464F.toInt())
            p.color = 0xFF050507.toInt(); c.drawRoundRect(80f, 340f, 920f, 560f, 18f, 18f, p); s.color = 0xFF8A8D94.toInt(); s.strokeWidth = 4f; c.drawRoundRect(80f, 340f, 920f, 560f, 18f, 18f, s)
            val t = type(23f, 0xFFD8DADF.toInt())
            for ((x0, a, b, d) in listOf(listOf("208", "POS. / DOWN", "VISITOR", "QUARTER"), listOf("500", "YARDS TO GO", "", ""), listOf("792", "YARD LINE", "HOME", "TIME REMAINING"))) {
                val xx = x0.toFloat(); c.drawText(a, xx, 374f, t); c.drawText(b, xx, 527f, t); c.drawText(d, xx, 551f, t) }
            p.color = 0xFF147A44.toInt(); c.drawRoundRect(48f, 580f, 952f, 1230f, 20f, 20f, p)
            p.color = 0xFF0A2A18.toInt(); c.drawRect(92f, 596f, 908f, 1214f, p)
            s.color = 0xFFC8D0CA.toInt(); s.strokeWidth = 4f; c.drawRect(92f, 596f, 908f, 1214f, s)
            for (i in 1 until 10) c.drawLine(92f + i * 81.6f, 596f, 92f + i * 81.6f, 1214f, s)
            p.color = 0xFF07140C.toInt(); for (r in 0 until 5) for (i in 0 until 6) c.drawRoundRect(x(i) - 46f, y(r) - 30f, x(i) + 46f, y(r) + 30f, 28f, 28f, p)
            c.drawText("PLAYER 2", 430f, 180f, type(26f)); c.drawText("PLAYER 1", 220f, 1440f, type(28f))
        },
    )
}

/** pixel pictures behind the glass of the lamp invader game: a saucer, three invaders, a shelter and the gun */
private val INVADERS = listOf(
    listOf("...##...", ".######.", "##.##.##", "########", "..#..#.."),
    listOf("..#..#..", ".######.", "##.##.##", "########", "#.#..#.#", "..#..#.."),
    listOf("...##...", "..####..", ".######.", "##.##.##", "########", "..#..#..", ".#.##.#."),
    listOf(".######.", "########", "##.##.##", "########", ".##..##.", "##....##"),
    listOf(".######.", "########", "########", "###..###", "##....##"),
    listOf("...##...", "...##...", ".######.", "########", "########"),
)

/** Space Invader with lamps: six columns of figures, two shelters and the gun behind a dark red window. */
private fun invaderCase(): HhSkin {
    val body = 0xFFD9D4C6.toInt(); val dark = 0xFF1C1D24.toInt(); val red = 0xFFD42A2EL
    fun x(v: Float) = 175f + v * 33f
    fun y(v: Float) = 430f + (v - 9f) * 33f
    val cols = floatArrayOf(1.2f, 4.8f, 8.4f, 12f, 15.5f, 18.9f)
    val rows = floatArrayOf(11.1f, 14.2f, 17.3f, 20.5f, 23.6f, 26.7f, 31.8f)
    return HhSkin(
        1000f, 1880f, 0xFF10101A.toInt(), screen = RectF(), bezel = 0, bezelPad = 0f, menu = PointF(910f, 92f),
        controls = listOf(
            key(190f, 1560f, 200f, 170f, dark, 4, "◀", 70f), key(420f, 1560f, 200f, 170f, dark, 8, "▶", 70f),
            Control(Kind.BUTTON, 800f, 1560f, 112f, color = red.toInt(), bit = 0x10, label = "FIRE", labelSize = 36f, labelColor = dark),
            slide(500f, 1755f, 0, "LEVEL", dark, "AM", "PRO"),
        ),
        leds = listOf(digit(9, 420f, 330f, 100f), digit(8, 500f, 330f, 100f), digit(7, 580f, 330f, 100f)),
        overlay = { c, p, on ->
            fun figure(k: Int, x: Float, y: Float, lit: Boolean) {
                val m = INVADERS[k]; val q = 8.2f; p.color = if (lit) LIT else 0xFF33080A.toInt()
                for ((j, line) in m.withIndex()) for ((i, ch) in line.withIndex()) if (ch == '#') { val l = x + (i - 4) * q; val t = y + (j - m.size / 2f) * q; c.drawRect(l, t, l + q + .4f, t + q + .4f, p) }
            }
            for (r in 0 until 7) for (i in 0 until 6) figure(if (r == 0) 0 else if (r == 6) 5 else 1 + (r - 1) / 2, x(cols[i]), y(rows[r]), on(r, i))
            figure(4, x(cols[1]), y(29.4f), on(0, 6)); figure(4, x(cols[4]), y(29.4f), on(0, 7))
            false
        },
        drawBody = { c, p, s ->
            shell(c, p, s, 20f, 20f, 980f, 1860f, 70f, body, 0xFF9A947F.toInt())
            p.color = 0xFF2A2B36.toInt(); c.drawRoundRect(70f, 150f, 930f, 1370f, 50f, 50f, p)
            p.color = red.toInt(); for (i in 0 until 3) c.drawRect(70f, 1390f + i * 18f, 930f, 1400f + i * 18f, p)
            p.color = 0xFF14040A.toInt(); c.drawRoundRect(140f, 230f, 860f, 1290f, 26f, 26f, p)
            s.color = 0xFF5A5C68.toInt(); s.strokeWidth = 5f; c.drawRoundRect(140f, 230f, 860f, 1290f, 26f, 26f, s)
            c.drawText("SCORE", 500f, 210f, type(32f))
            p.color = 0x50FFFFFF; for (i in 0 until 40) c.drawCircle(84f + (i * 61 % 52) + (if (i % 2 == 0) 0f else 782f), 180f + i * 29f, if (i % 3 == 0) 4f else 2.4f, p)
        },
    )
}

/** Super Space Invader 2: two gunners on one tube, a row of keys each. */
private fun invaderTube(): HhSkin {
    val body = 0xFF22242C.toInt(); val red = 0xFFD42A2EL; val blue = 0xFF2A62C4L; val grey = 0xFF50535E.toInt()
    return HhSkin(
        1000f, 1960f, 0xFF0A0A12.toInt(), screen = RectF(203f, 150f, 797f, 1518f), bezel = 0xFF030304.toInt(), bezelPad = 20f, menu = PointF(910f, 92f),
        controls = listOf(
            key(110f, 1650f, 130f, 130f, grey, 4, "◀", 54f), key(260f, 1650f, 130f, 130f, grey, 8, "▶", 54f), cap(185f, 1820f, 66f, red, 0x10, "PLAYER 1", 26f),
            key(740f, 1650f, 130f, 130f, grey, 0x4000, "◀", 54f), key(890f, 1650f, 130f, 130f, grey, 0x8000, "▶", 54f), cap(815f, 1820f, 66f, blue, 0x10000, "PLAYER 2", 26f),
            slide(500f, 1780f, 0, "PLAYERS", Color.WHITE, "1", "2"),
        ),
        drawBody = { c, p, s ->
            shell(c, p, s, 20f, 20f, 980f, 1940f, 80f, body, 0xFF4A4D59.toInt())
            p.color = red.toInt(); c.drawRoundRect(120f, 110f, 880f, 1560f, 50f, 50f, p); p.color = 0xFF101117.toInt(); c.drawRoundRect(134f, 124f, 866f, 1546f, 42f, 42f, p)
            p.color = 0x60FFFFFF; for (i in 0 until 50) c.drawCircle(140f + (i * 37 % 34) + (if (i % 2 == 0) 0f else 686f), 140f + i * 28f, if (i % 4 == 0) 4f else 2.2f, p)
        },
    )
}

/** Galaxian 2: the tube upright with a stick and a fire key at each end; the far end is the second player's. */
private fun galaxyTube(): HhSkin {
    val body = 0xFFE3B322.toInt(); val dark = 0xFF1A1B20.toInt(); val red = 0xFFD42A2EL
    return HhSkin(
        1000f, 2000f, 0xFF0C0A10.toInt(), screen = RectF(220f, 330f, 780f, 1528f), bezel = 0xFF030304.toInt(), bezelPad = 22f, menu = PointF(500f, 90f),
        controls = listOf(
            Control(Kind.STICK, 220f, 1760f, 120f, color = dark, base = 0xFFB8901A.toInt(), pad = Pad.BALL, knob = 0.5f),
            Control(Kind.BUTTON, 800f, 1750f, 100f, color = red.toInt(), bit = 0x10, label = "FIRE", labelSize = 34f, labelColor = dark),
            Control(Kind.STICK, 180f, 190f, 96f, color = dark, base = 0xFFB8901A.toInt(), pad = Pad.BALL, knob = 0.5f, stickShift = 12),
            Control(Kind.BUTTON, 830f, 170f, 66f, color = red.toInt(), bit = 0x10000, label = "FIRE", labelSize = 26f, labelColor = dark),
            slide(440f, 1840f, 0, "PLAYERS", dark, "1", "2"), slide(605f, 1840f, 1, "LEVEL", dark, "1", "2"),
        ),
        drawBody = { c, p, s ->
            shell(c, p, s, 20f, 20f, 980f, 1980f, 80f, body, 0xFF8E6D0E.toInt())
            p.color = dark; c.drawRoundRect(110f, 290f, 890f, 1590f, 60f, 60f, p)
            p.color = 0x70FFFFFF; for (i in 0 until 44) c.drawCircle(126f + (i * 41 % 60) + (if (i % 2 == 0) 0f else 690f), 330f + i * 28f, if (i % 4 == 0) 4.5f else 2.4f, p)
            c.drawText("PLAYER 2", 500f, 200f, type(28f, dark)); c.drawText("PLAYER 1", 220f, 1930f, type(28f, dark))
        },
    )
}

/** Invader From Space: a tall red table-top with the tube deep in its hood. */
private fun spaceTube(): HhSkin {
    val red = 0xFFC9252B.toInt(); val dark = 0xFF17181E.toInt(); val yellow = 0xFFF0C22EL
    return HhSkin(
        1000f, 1960f, 0xFF0C080C.toInt(), screen = RectF(330f, 200f, 672f, 1478f), bezel = 0xFF020203.toInt(), bezelPad = 20f, menu = PointF(910f, 92f),
        controls = listOf(
            key(160f, 1680f, 170f, 150f, dark, 4, "◀", 62f), key(355f, 1680f, 170f, 150f, dark, 8, "▶", 62f),
            Control(Kind.BUTTON, 830f, 1680f, 100f, color = yellow.toInt(), bit = 0x10, label = "SHOT", labelSize = 34f),
            Control(Kind.BUTTON, 595f, 1620f, 32f, bw = 170f, bh = 66f, form = Form.PILL, color = 0xFFE8E4DA.toInt(), base = dark, bit = 0x20, label = "SELECT", labelSize = 26f),
            Control(Kind.BUTTON, 595f, 1765f, 32f, bw = 170f, bh = 66f, form = Form.PILL, color = 0xFFE8E4DA.toInt(), base = dark, bit = 0x40, label = "START", labelSize = 26f),
        ),
        drawBody = { c, p, s ->
            shell(c, p, s, 20f, 20f, 980f, 1940f, 90f, red, 0xFF6E1216.toInt())
            p.color = dark; c.drawPath(Path().apply { moveTo(170f, 110f); lineTo(830f, 110f); lineTo(900f, 1540f); lineTo(100f, 1540f); close() }, p)
            p.color = 0xFF24262F.toInt(); c.drawPath(Path().apply { moveTo(200f, 130f); lineTo(800f, 130f); lineTo(720f, 170f); lineTo(280f, 170f); close() }, p)
            // a planet and stars of PocketPlug's own beside the tube
            p.color = 0xFF3E6AC8.toInt(); c.drawCircle(790f, 420f, 62f, p); s.color = yellow.toInt(); s.strokeWidth = 9f; c.save(); c.rotate(-18f, 790f, 420f); c.drawOval(695f, 400f, 885f, 440f, s); c.restore()
            p.color = 0x80FFFFFF.toInt(); for (i in 0 until 40) c.drawCircle(190f + (i * 47 % 100) + (if (i % 2 == 0) 0f else 520f), 220f + i * 31f, if (i % 4 == 0) 4.5f else 2.4f, p)
        },
    )
}

/** Bowling: ten pins at the end of the lane, the aim sweeping over the boards, and the score desk. */
private fun bowlingLane(): HhSkin {
    val wood = 0xFFD2A062.toInt(); val dark = 0xFF1B2230.toInt(); val red = 0xFFD42A2E.toInt()
    val pins = listOf("7.5.2.350.560", "8.5.3.450.560", "9.5.7.550.560", "10.5.6.650.560", "4.5.1.400.640", "5.6.1.500.640", "6.5.5.600.640", "2.5.0.450.720", "3.5.4.550.720", "1.6.0.500.800").map { it.split('.').map { v -> v.toInt() } }
    val leds = ArrayList<Led>()
    leds += Led(LedKind.BAR, 4, 1, 742f, 262f, 42f, LIT); leds += digit(3, 800f, 290f, 118f)
    leds += digit(2, 180f, 290f, 118f); leds += digit(1, 266f, 290f, 118f); leds += digit(0, 352f, 290f, 118f)
    for ((i, w) in listOf("2,PLAYER 1", "3,PLAYER 2", "4,STRIKE", "6,SPARE").withIndex()) leds += Led(LedKind.ROUND, 6, w.substringBefore(',').toInt(), 195f + i * 203f, 415f, 17f, 0xFFFFC83A.toInt())
    for (i in 0..10) leds += Led(LedKind.ROUND, 7 + i / 8, i % 8, 220f + i * 56f, 1330f, 17f, 0xFFFFC83A.toInt())
    return HhSkin(
        1000f, 1880f, 0xFF10131C.toInt(), screen = RectF(), bezel = 0, bezelPad = 0f, menu = PointF(910f, 92f),
        controls = listOf(
            Control(Kind.BUTTON, 500f, 1590f, 130f, color = red, bit = 0x10, label = "ROLL", labelSize = 44f),
            key(170f, 1590f, 220f, 110f, 0xFF4A6AA8.toInt(), 0x20, "NEW GAME", 34f),
            slide(790f, 1560f, 0, "PLAYERS", Color.WHITE, "1", "2"), slide(790f, 1720f, 1, "AIM SPEED", Color.WHITE, "1", "2"),
        ),
        leds = leds,
        overlay = { c, p, on ->
            for (q in pins) {
                val x = q[3].toFloat(); val y = q[4].toFloat(); val up = on(q[1], q[2])
                val b = Path().apply { moveTo(x, y - 62f); cubicTo(x + 22f, y - 62f, x + 15f, y - 30f, x + 12f, y - 22f); cubicTo(x + 30f, y + 4f, x + 24f, y + 28f, x + 14f, y + 40f)
                    lineTo(x - 14f, y + 40f); cubicTo(x - 24f, y + 28f, x - 30f, y + 4f, x - 12f, y - 22f); cubicTo(x - 15f, y - 30f, x - 22f, y - 62f, x, y - 62f); close() }
                p.color = if (up) 0xFFFFF4D8.toInt() else 0xFF2A2520.toInt(); c.drawPath(b, p)
                if (up) { p.color = red; c.drawRect(x - 11f, y - 34f, x + 11f, y - 28f, p); c.drawRect(x - 11f, y - 24f, x + 11f, y - 18f, p) }
            }
            false
        },
        drawBody = { c, p, s ->
            shell(c, p, s, 20f, 20f, 980f, 1860f, 60f, dark, 0xFF0A0E16.toInt())
            p.color = 0xFF050507.toInt(); c.drawRoundRect(100f, 204f, 430f, 372f, 16f, 16f, p); c.drawRoundRect(690f, 204f, 890f, 372f, 16f, 16f, p)
            c.drawText("SCORE", 265f, 186f, type(32f)); c.drawText("FRAME", 790f, 186f, type(32f))
            for ((i, n) in listOf("PLAYER 1", "PLAYER 2", "STRIKE", "SPARE").withIndex()) c.drawText(n, 195f + i * 203f, 465f, type(24f))
            p.color = 0xFF0A0806.toInt(); c.drawRect(270f, 484f, 730f, 870f, p)
            // the gutters and the lane
            p.color = 0xFF3A3D46.toInt(); c.drawPath(Path().apply { moveTo(270f, 850f); lineTo(730f, 850f); lineTo(830f, 1400f); lineTo(170f, 1400f); close() }, p)
            val lane = Path().apply { moveTo(305f, 850f); lineTo(695f, 850f); lineTo(755f, 1400f); lineTo(245f, 1400f); close() }
            p.color = wood; c.drawPath(lane, p); s.color = 0xFFA87840.toInt(); s.strokeWidth = 3f
            for (i in 1 until 9) c.drawLine(305f + i * 43.3f, 850f, 245f + i * 56.7f, 1400f, s)
            p.color = 0xFF8A4A1E.toInt(); for (i in -3..3) { val x = 500f + i * 48f; val y = 1120f + kotlin.math.abs(i) * 24f; c.drawPath(Path().apply { moveTo(x, y - 24f); lineTo(x + 11f, y + 12f); lineTo(x - 11f, y + 12f); close() }, p) }
            p.color = 0xFF241A10.toInt(); c.drawRoundRect(186f, 1300f, 814f, 1360f, 30f, 30f, p)
            c.drawText("GUTTER", 118f, 1340f, type(22f)); c.drawText("GUTTER", 882f, 1340f, type(22f))
        },
    )
}

/** Electronic Detective: a slanted console with a row of digits and the investigator's keys. */
private fun detectiveConsole(): HhSkin {
    val body = 0xFFE9E3D2.toInt(); val brown = 0xFF4A2C1C.toInt(); val red = 0xFFB8242A.toInt(); val dark = 0xFF24252C.toInt(); val blue = 0xFF2C4C86.toInt()
    val leds = listOf(6 to 0, 5 to 1, 4 to 3, 3 to 4, 2 to 5, 1 to 7, 0 to 8).map { (r, i) -> digit(r, 156f + i * 86f, 340f, 104f) }
    val k = ArrayList<Control>()
    for (n in 1..9) k += key(170f + (n - 1) % 3 * 165f, 640f + (n - 1) / 3 * 165f, 140f, 130f, dark, 1 shl n, "$n", 62f)
    k += key(170f, 1135f, 140f, 130f, dark, 1, "0", 62f); k += key(418f, 1135f, 305f, 130f, 0xFF2E8A4A.toInt(), 0x400, "ENTER", 46f)
    k += key(765f, 640f, 290f, 130f, blue, 0x1000, "SUSPECT", 40f); k += key(765f, 805f, 290f, 130f, blue, 0x2000, "PRIVATE QUESTION", 29f)
    k += key(765f, 970f, 290f, 130f, red, 0x4000, "I ACCUSE", 42f); k += key(765f, 1135f, 290f, 130f, 0xFFD89A24.toInt(), 0x800, "END TURN", 40f, 0xFF20140A.toInt())
    k += key(170f, 1330f, 140f, 100f, 0xFF2E8A4A.toInt(), 0x8000, "ON", 40f); k += key(335f, 1330f, 140f, 100f, red, 0x10000, "OFF", 40f)
    return HhSkin(
        1000f, 1500f, 0xFF15100C.toInt(), screen = RectF(), bezel = 0, bezelPad = 0f, menu = PointF(765f, 1330f), controls = k, leds = leds,
        drawBody = { c, p, s ->
            shell(c, p, s, 20f, 20f, 980f, 1480f, 60f, body, 0xFFA89E84.toInt())
            p.color = brown; c.drawRoundRect(56f, 56f, 944f, 480f, 34f, 34f, p); p.color = 0xFF120404.toInt(); c.drawRoundRect(90f, 250f, 910f, 430f, 18f, 18f, p)
            // a magnifying glass over a fingerprint
            c.save(); c.clipPath(Path().apply { addCircle(190f, 148f, 62f, Path.Direction.CW) }); p.color = body; c.drawCircle(190f, 148f, 62f, p)
            s.color = brown; s.strokeWidth = 5f; for (i in 1..6) c.drawOval(190f - i * 9f, 156f - i * 13f, 190f + i * 9f, 156f + i * 13f, s); c.restore()
            s.color = 0xFFD8B25A.toInt(); s.strokeWidth = 11f; c.drawCircle(190f, 148f, 62f, s); s.strokeWidth = 18f; c.drawLine(236f, 194f, 262f, 220f, s)
            c.drawText("CASE FILE", 590f, 150f, type(58f, 0xFFE8D7A8.toInt())); c.drawText("20 SUSPECTS   1 CULPRIT", 590f, 205f, type(31f, 0xFFD8B25A.toInt()))
            p.color = 0xFFCFC6AE.toInt(); c.drawRoundRect(72f, 540f, 928f, 1410f, 30f, 30f, p)
        },
    )
}

/** Electronic I.Q.: thirty lights in six columns and five lines; a letter and a number pick one, the ring of keys jumps it. */
private fun pegBoard(): HhSkin {
    val body = 0xFF2B2D36.toInt(); val board = 0xFF10356E.toInt(); val orange = 0xFFE07A22.toInt(); val white = 0xFFEDEBE4.toInt(); val ink = 0xFF1C1D24.toInt()
    val lines = intArrayOf(6, 5, 4, 1, 0)
    val leds = ArrayList<Led>()
    for (a in 0 until 6) for (l in 0 until 5) leds += Led(LedKind.ROUND, a + 1, lines[l], 185f + a * 105f, 440f + l * 105f, 25f, LIT)
    leds += digit(8, 760f, 185f, 104f); leds += digit(7, 840f, 185f, 104f)
    val k = ArrayList<Control>()
    for (a in 0 until 6) k += key(185f + a * 105f, 1010f, 88f, 88f, white, 1 shl a, "ABCDEF"[a].toString(), 46f, ink)
    for (l in 0 until 5) k += key(845f, 440f + l * 105f, 88f, 88f, white, 0x40 shl l, "${l + 1}", 46f, ink)
    val ring = listOf(Triple(-1, -1, Form.ARROW_UL) to 11, Triple(0, -1, Form.ARROW_UP) to 12, Triple(1, -1, Form.ARROW_UR) to 13, Triple(-1, 0, Form.ARROW_LEFT) to 14,
        Triple(1, 0, Form.ARROW_RIGHT) to 15, Triple(-1, 1, Form.ARROW_DL) to 16, Triple(0, 1, Form.ARROW_DOWN) to 17, Triple(1, 1, Form.ARROW_DR) to 18)
    for ((d, bit) in ring) k += Control(Kind.BUTTON, 380f + d.first * 145f, 1370f + d.second * 145f, 60f, bw = 128f, bh = 128f, form = d.third, color = orange, base = 0xFF16171C.toInt(), bit = 1 shl bit)
    k += key(780f, 1270f, 220f, 110f, 0xFFD42A2E.toInt(), 0x80000, "RESET", 42f)
    k += slide(780f, 1450f, 0, "LEVEL", Color.WHITE, "1", "2")
    return HhSkin(
        1000f, 1640f, 0xFF0E1016.toInt(), screen = RectF(), bezel = 0, bezelPad = 0f, menu = PointF(910f, 1560f), controls = k, leds = leds,
        drawBody = { c, p, s ->
            shell(c, p, s, 20f, 20f, 980f, 1620f, 60f, body, 0xFF50535F.toInt())
            p.color = 0xFF050507.toInt(); c.drawRoundRect(690f, 112f, 910f, 258f, 16f, 16f, p); c.drawText("TIME", 625f, 200f, type(40f))
            for (i in 0 until 5) { p.color = if (i % 2 == 0) orange else white; c.drawCircle(120f + i * 62f, 185f, 22f, p) }
            p.color = board; c.drawRoundRect(110f, 360f, 785f, 940f, 34f, 34f, p); s.color = 0xFF9FB6DC.toInt(); s.strokeWidth = 4f; c.drawRoundRect(110f, 360f, 785f, 940f, 34f, 34f, s)
            s.color = 0x409FB6DC; for (a in 0 until 6) c.drawLine(185f + a * 105f, 440f, 185f + a * 105f, 860f, s); for (l in 0 until 5) c.drawLine(185f, 440f + l * 105f, 710f, 440f + l * 105f, s)
            p.color = 0xFF08162E.toInt(); for (a in 0 until 6) for (l in 0 until 5) c.drawCircle(185f + a * 105f, 440f + l * 105f, 36f, p)
            p.color = 0xFF16171C.toInt(); c.drawCircle(380f, 1370f, 66f, p); c.drawText("JUMP", 380f, 1382f, type(34f))
        },
    )
}

private const val SOVIET_RED = "4.3,20,18.25 4.5,13,25.5 5.3,20,28.5 4.1,27,25.5 5.5,10.5,36.25 5.1,29.5,36.25 8.5,14.5,57.5 7.3,20,54.55 8.1,25.5,57.5 7.5,13.5,46.75 6.3,20,42.125 7.1,26.5,46.75"
private const val SOVIET_GREEN = "8.0,14.5,22.5 7.2,20,25.5 8.4,25.5,22.5 7.0,13.5,33.25 6.2,20,37.875 7.4,26.5,33.25 4.2,20,61.75 4.0,13,54.5 5.2,20,51.5 4.4,27,54.5 5.0,10.5,43.75 5.4,29.5,43.75"

/** The Soviet basketball game: an upright court of red and green lamps. Its LCD-type chip spreads each digit over the matrix. */
private fun sovietCourt(): HhSkin {
    val k = 24.5f; val sx = 500f - 20f * k; val sy = 890f - 40f * k
    fun x(v: Float) = sx + v * k
    fun y(v: Float) = sy + v * k
    val body = 0xFFE4DFD0.toInt(); val dark = 0xFF22242C.toInt(); val blue = 0xFF1E4C9A.toInt(); val red = 0xFFC8262C.toInt()
    val leds = ArrayList(lamps(SOVIET_RED, sx, sy, k, 17f) + lamps(SOVIET_GREEN, sx, sy, k, 17f, LIT_GREEN))
    for (i in 0 until 4) {
        val dx = if (i < 2) 118f + i * 66f else 816f + (i - 2) * 66f; val dy = 870f; val w = 20f; val h = 25f
        for (seg in 0 until 7) {
            val row = ((i shl 1) or ((seg shr 2) xor 1)) and 3; val col = (seg and 3) * 2 + ((i shr 1) xor 1)
            val (ox, oy) = listOf(0f to -2 * h, w to -h, w to h, 0f to 2 * h, -w to h, -w to -h, 0f to 0f)[seg]
            leds += Led(if (seg == 0 || seg == 3 || seg == 6) LedKind.HBAR else LedKind.BAR, row, col, dx + ox, dy + oy, 17f, LIT)
        }
    }
    leds += Led(LedKind.ROUND, 2, 7, 880f, 560f, 17f, LIT); leds += Led(LedKind.ROUND, 2, 6, 880f, 1180f, 17f, LIT)
    return HhSkin(
        1000f, 1960f, 0xFF12131A.toInt(), screen = RectF(), bezel = 0, bezelPad = 0f, menu = PointF(500f, 84f),
        controls = listOf(
            Control(Kind.BUTTON, 120f, 1690f, 60f, bw = 140f, bh = 124f, form = Form.ARROW_LEFT, color = blue, base = dark, bit = 4),
            Control(Kind.BUTTON, 270f, 1590f, 60f, bw = 140f, bh = 124f, form = Form.ARROW_UP, color = blue, base = dark, bit = 1),
            Control(Kind.BUTTON, 420f, 1690f, 60f, bw = 140f, bh = 124f, form = Form.ARROW_RIGHT, color = blue, base = dark, bit = 8),
            Control(Kind.BUTTON, 850f, 1660f, 92f, color = red, bit = 0x10, label = "ОТБОР", labelSize = 30f, labelColor = dark),
            Control(Kind.BUTTON, 105f, 210f, 40f, bw = 96f, bh = 88f, form = Form.ARROW_LEFT, color = blue, base = dark, bit = 0x4000),
            Control(Kind.BUTTON, 215f, 140f, 40f, bw = 96f, bh = 88f, form = Form.ARROW_UP, color = blue, base = dark, bit = 0x1000),
            Control(Kind.BUTTON, 325f, 210f, 40f, bw = 96f, bh = 88f, form = Form.ARROW_RIGHT, color = blue, base = dark, bit = 0x8000),
            Control(Kind.BUTTON, 870f, 170f, 58f, color = red, bit = 0x20, label = "ОТБОР", labelSize = 24f, labelColor = dark),
            slide(600f, 1615f, 0, "ИГРОКИ", dark, "1", "2"), slide(600f, 1790f, 1, "СЛОЖНОСТЬ", dark, "1", "2"),
        ),
        leds = leds,
        drawBody = { c, p, s ->
            shell(c, p, s, 20f, 20f, 980f, 1940f, 60f, body, 0xFF9A937E.toInt())
            p.color = 0xFF101116.toInt(); c.drawRoundRect(50f, 300f, 950f, 1480f, 30f, 30f, p)
            p.color = 0xFF17274A.toInt(); c.drawRect(x(7f), y(17f), x(33f), y(63f), p)
            s.color = 0xFFCDD2DC.toInt(); s.strokeWidth = 6f
            c.drawRect(x(7f), y(17f), x(33f), y(63f), s); c.drawLine(x(7f), y(40f), x(33f), y(40f), s); c.drawCircle(x(20f), y(40f), 4.3f * k, s)
            c.drawArc(RectF(x(8.7f), y(8.7f), x(31.3f), y(31.3f)), 0f, 180f, false, s); c.drawArc(RectF(x(8.7f), y(48.7f), x(31.3f), y(71.3f)), 180f, 180f, false, s)
            for (v in listOf(27f, 53f)) c.drawCircle(x(20f), y(v), 3f * k, s)
            p.color = 0xFF07090F.toInt(); for (e in (SOVIET_RED + " " + SOVIET_GREEN).split(' ')) { val (_, a, b) = e.split(','); c.drawCircle(x(a.toFloat()), y(b.toFloat()), 22f, p) }
            p.color = 0xFF050507.toInt(); c.drawRoundRect(66f, 790f, 232f, 950f, 14f, 14f, p); c.drawRoundRect(768f, 790f, 934f, 950f, 14f, 14f, p)
            c.drawText("1", 149f, 770f, type(34f)); c.drawText("2", 851f, 770f, type(34f))
            c.drawText("АУТ", 880f, 520f, type(30f)); c.drawText("ПРОБЕЖКА", 884f, 1140f, type(17f))
            c.drawText("БАСКЕТБОЛ", 610f, 180f, type(44f, blue))
        },
    )
}

/** The karaoke microphone lying under the TV: the song cartridge in its body, two digits, and the keys along the handle. */
private fun singMic(): HhSkin {
    val body = 0xFFE9EAEE.toInt(); val blue = 0xFF2C5CC0.toInt(); val pink = 0xFFE24C86.toInt(); val ink = 0xFF22242C.toInt()
    fun small(x: Float, y: Float, bit: Int, sign: String) = key(x, y, 92f, 62f, blue, bit, sign, 40f)
    return HhSkin(
        1000f, 720f, 0xFF0B0814.toInt(), screen = RectF(), bezel = 0, bezelPad = 0f, menu = PointF(940f, 660f),
        controls = listOf(
            key(395f, 300f, 110f, 76f, pink, 8, "▲", 42f), key(395f, 420f, 110f, 76f, pink, 4, "▼", 42f),
            Control(Kind.BUTTON, 520f, 300f, 46f, color = 0xFF2E9A5A.toInt(), bit = 0x100, label = "", labelSize = 22f), Control(Kind.BUTTON, 520f, 430f, 40f, color = 0xFFD42A2E.toInt(), bit = 0x200, label = "", labelSize = 22f),
            small(655f, 300f, 0x20, "+"), small(655f, 420f, 0x10, "−"), small(770f, 300f, 0x80, "+"), small(770f, 420f, 0x40, "−"),
            key(895f, 300f, 112f, 62f, blue, 1, "ECHO", 28f), key(895f, 420f, 112f, 62f, blue, 2, "EFFECT", 26f),
        ),
        leds = listOf(digit(0, 395f, 186f, 62f), digit(1, 445f, 186f, 62f)),
        drawBody = { c, p, s ->
            // the grille
            p.color = 0xFF7C808A.toInt(); c.drawCircle(165f, 360f, 140f, p)
            c.save(); c.clipPath(Path().apply { addCircle(165f, 360f, 134f, Path.Direction.CW) }); p.color = 0xFFB9BDC7.toInt(); c.drawCircle(165f, 360f, 134f, p)
            s.color = 0xFF6A6E78.toInt(); s.strokeWidth = 3f; for (i in -20..40) { c.drawLine(i * 18f, 200f, i * 18f + 320f, 520f, s); c.drawLine(i * 18f + 320f, 200f, i * 18f, 520f, s) }; c.restore()
            // the song cartridge, half in, then the body
            p.color = 0xFF3A3D48.toInt(); c.drawRoundRect(560f, 60f, 800f, 200f, 14f, 14f, p); p.color = 0xFFF2D25A.toInt(); c.drawRoundRect(582f, 78f, 778f, 130f, 8f, 8f, p); c.drawText("♪ ♫ ♪", 680f, 118f, type(34f, ink))
            val b = Path().apply { moveTo(250f, 225f); cubicTo(290f, 130f, 360f, 140f, 470f, 142f); lineTo(920f, 170f); cubicTo(1000f, 190f, 1000f, 530f, 920f, 550f); lineTo(470f, 578f); cubicTo(360f, 580f, 290f, 590f, 250f, 495f); close() }
            c.save(); c.translate(6f, 14f); p.color = 0x55000000; c.drawPath(b, p); c.restore()
            p.color = body; c.drawPath(b, p); p.color = Color.BLACK; p.shader = LinearGradient(0f, 140f, 0f, 580f, intArrayOf(0x20FFFFFF, 0x00FFFFFF, 0x38000000), null, Shader.TileMode.CLAMP); c.drawPath(b, p); p.shader = null
            s.color = 0xFF9094A0.toInt(); s.strokeWidth = 5f; c.drawPath(b, s)
            p.color = 0xFF08080A.toInt(); c.drawRoundRect(356f, 148f, 484f, 224f, 10f, 10f, p)
            val t = type(22f, ink); c.drawText("SELECT", 395f, 368f, t); c.drawText("START", 520f, 372f, t); c.drawText("CANCEL", 520f, 496f, t)
            c.drawText("VOLUME", 655f, 368f, t); c.drawText("TEMPO", 770f, 368f, t)
        },
    )
}
