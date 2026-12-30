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
 * PocketPlug's own drawings after photos of the real units. No makers' names or logos.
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
    "esoccer" -> soccerField()
    "esbattle" -> battleField()
    "eturtles" -> turtleTube()
    "estargte" -> gateTube()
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

private const val AMBER = 0xFFFFB02E.toInt()
private const val GLASS = 0xFF24060C.toInt()
private const val YELLOW = 0xFFF0D818.toInt()
private const val CREAM = 0xFFE9E4D3.toInt()

/** a slide switch with a red knob, as on Entex's cases */
private fun redSlide(x: Float, y: Float, opt: Int, name: String, ink: Int, vararg pos: String) =
    Control(Kind.SWITCH, x, y, 32f, color = 0xFFD8322A.toInt(), option = opt, positions = pos.toList(), label = name, labelAbove = true, labelSize = 24f, labelColor = ink)

private fun tile(x: Float, y: Float, w: Float, h: Float, col: Int, bit: Int, face: String, size: Float = 30f, ink: Int = Color.WHITE) =
    Control(Kind.BUTTON, x, y, h / 2, bw = w, bh = h, form = Form.SQUARE, color = col, base = 0xFF16171B.toInt(), bit = bit, face = face, faceSize = size, faceColor = ink)

private fun fill(c: Canvas, p: Paint, col: Int, l: Float, t: Float, r: Float, b: Float, k: Float) { p.color = col; c.drawRoundRect(l, t, r, b, k, k, p) }
private fun rim(c: Canvas, s: Paint, col: Int, w: Float, l: Float, t: Float, r: Float, b: Float, k: Float) { s.color = col; s.strokeWidth = w; c.drawRoundRect(l, t, r, b, k, k, s) }
private fun poly(vararg v: Float) = Path().apply { moveTo(v[0], v[1]); for (i in 2 until v.size step 2) lineTo(v[i], v[i + 1]); close() }

/** The three baseball games: the ball park in its shield-shaped window with the score board, the batter's keys below and the
 *  second player's pitching unit clipped on top. In a game for one the machine pitches and those keys do nothing. */
private fun diamondGame(n: Int): HhSkin {
    val k = 8.6f; val sx = 70f; val sy = 214f
    fun x(v: Float) = sx + v * k
    fun y(v: Float) = sy + v * k
    val body = intArrayOf(0xFF23242E.toInt(), CREAM, 0xFF222226.toInt())[n - 1]
    val edge = intArrayOf(0xFF0E0F16.toInt(), 0xFFB3AB93.toInt(), 0xFF0C0C10.toInt())[n - 1]
    val txt = if (n == 2) 0xFF2A2A30.toInt() else Color.WHITE
    val red = 0xFFD8322A.toInt(); val unit = 0xFF14151B.toInt(); val dark = 0xFF1C1408.toInt()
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
    val throws = arrayListOf("FAST" to 0x20, "CHANGE" to 0x40, "CURVE" to 0x80, "SLIDER" to 0x100, "KNUCKLE" to 0x200)
    if (n == 3) throws += "STEAL\nDEFENSE" to 0x1000
    val pitch = 860f / throws.size
    val controls = ArrayList<Control>()
    for ((i, t) in throws.withIndex()) controls += tile(70f + pitch * (i + .5f), 122f, pitch - 16f, 84f, if (n == 3) red else YELLOW, t.second, t.first, if (n == 3) 22f else 26f, if (n == 3) Color.WHITE else dark)
    when (n) {
        1 -> {
            controls += tile(480f, 1650f, 560f, 170f, YELLOW, 0x10, "BAT", 72f, dark)
            controls += tile(860f, 1370f, 130f, 170f, YELLOW, 0x400, "CHANGE\nSIDES", 24f, dark)
            controls += redSlide(500f, 1390f, 0, "PLAYERS", txt, "1", "2")
        }
        2 -> {
            controls += tile(520f, 1470f, 400f, 200f, YELLOW, 0x10, "BAT", 72f, dark)
            controls += tile(845f, 1470f, 190f, 200f, YELLOW, 0x800, "STEAL", 42f, dark)
            controls += redSlide(185f, 1480f, 0, "PLAYERS", Color.WHITE, "1", "2")
        }
        else -> {
            controls += tile(500f, 1500f, 380f, 190f, red, 0x10, "BAT", 72f)
            controls += tile(185f, 1500f, 210f, 150f, red, 0x400, "BUNT", 40f); controls += tile(815f, 1500f, 210f, 150f, red, 0x800, "STEAL", 40f)
            controls += redSlide(150f, 1240f, 0, "PLAYERS", txt, "1", "2"); controls += redSlide(850f, 1240f, 1, "LEVEL", txt, "AM", "PRO")
        }
    }
    val print = arrayOf(EBBALL_PRINT, EBBALL2_PRINT, EBBALL3_PRINT)[n - 1]
    return HhSkin(
        1000f, 1800f, 0xFF11131A.toInt(), screen = RectF(), bezel = 0, bezelPad = 0f, menu = PointF(if (n == 1) 160f else 925f, if (n == 1) 1230f else 1130f),
        controls = controls, leds = leds,
        drawBody = { c, p, s ->
            shell(c, p, s, 20f, 60f, 980f, 1780f, 60f, body, edge)
            fill(c, p, if (n == 2) 0xFFD9D3C0.toInt() else unit, 48f, 24f, 952f, 196f, 22f); rim(c, s, edge, 4f, 48f, 24f, 952f, 196f, 22f)
            c.drawText("PITCHER  (PLAYER 2)", 500f, 64f, type(25f, txt))
            if (n == 1) {
                fill(c, p, GLASS, x(1f), y(6f), x(17f), y(20f), 8f); fill(c, p, GLASS, x(81f), y(6f), x(98f), y(20f), 8f)
                fill(c, p, 0xFF08080C.toInt(), x(22f), y(2f), x(76f), y(16f), 12f); rim(c, s, 0xFF3A4C86.toInt(), 5f, x(22f), y(2f), x(76f), y(16f), 12f)
                c.drawText("ELECTRONIC", x(49f), y(7f), type(34f)); c.drawText("BASEBALL", x(49f), y(13.8f), type(56f))
            } else { fill(c, p, GLASS, x(-1f), y(-1.5f), x(100f), y(20f), 14f); rim(c, s, 0xFF000000.toInt(), 6f, x(-1f), y(-1.5f), x(100f), y(20f), 14f)
                if (n == 2) { rim(c, s, Color.WHITE, 3f, x(65f), y(6f), x(81f), y(18.6f), 2f); rim(c, s, Color.WHITE, 3f, x(81f), y(6f), x(97.5f), y(18.6f), 2f) } }
            // the park: a dark red window, green grass, the lamps' bays and the base paths left as glass
            val w = Path().apply { moveTo(x(43f), y(113f)); lineTo(x(57f), y(113f)); lineTo(x(102.5f), y(65f)); lineTo(x(102.5f), y(47f)); cubicTo(x(88f), y(11f), x(12f), y(11f), x(-2.5f), y(47f)); lineTo(x(-2.5f), y(65f)); close() }
            s.color = if (n == 2) 0xFFCFC8B4.toInt() else 0xFF0A0A0E.toInt(); s.strokeWidth = 26f; s.strokeJoin = Paint.Join.ROUND; c.drawPath(w, s)
            p.color = GLASS; c.drawPath(w, p)
            c.save(); c.clipPath(w)
            val green = if (n == 2) 0xFF1E7A34.toInt() else 0xFF22744E.toInt()
            p.color = green; c.drawCircle(x(50f), y(90f), 60f * k, p)
            s.color = 0xFFF0F0EC.toInt(); s.strokeWidth = 4f; c.drawCircle(x(50f), y(90f), 60f * k, s)
            for ((bx, by) in listOf(3.7f to 49.7f, 96.3f to 49.7f, 23.5f to 31.5f, 76.5f to 31.5f, 50f to 25f)) { p.color = GLASS; c.drawCircle(x(bx), y(by), 27f, p); s.strokeWidth = 4f; c.drawCircle(x(bx), y(by), 27f, s) }
            val infield = poly(x(50f), y(44f), x(81f), y(75f), x(50f), y(106f), x(19f), y(75f)); p.color = GLASS; c.drawPath(infield, p); c.drawPath(infield, s)
            val grass = poly(x(50f), y(57f), x(68f), y(75f), x(50f), y(93f), x(32f), y(75f)); p.color = green; c.drawPath(grass, p); c.drawPath(grass, s)
            // the foul lines
            s.strokeWidth = 5f; for (d in listOf(0f, 14f)) { c.drawLine(x(50f), y(106f) + d, x(-6f), y(50f) + d, s); c.drawLine(x(50f), y(106f) + d, x(106f), y(50f) + d, s) }
            p.color = GLASS; c.drawPath(poly(x(38f), y(94f), x(62f), y(94f), x(62f), y(114f), x(38f), y(114f)), p)
            c.drawRect(x(47.6f), y(72f), x(52.4f), y(96f), p); c.drawCircle(x(50f), y(72f), 38f, p)
            s.strokeWidth = 3f; c.drawLine(x(47.6f), y(76f), x(47.6f), y(93f), s); c.drawLine(x(52.4f), y(76f), x(52.4f), y(93f), s)
            c.drawRect(x(41.5f), y(91f), x(48f), y(97.4f), s); c.drawRect(x(52f), y(91f), x(58.5f), y(97.4f), s)
            for ((bx, by) in listOf(75f to 75f, 50f to 50f, 25f to 75f)) { c.save(); c.rotate(45f, x(bx), y(by)); p.color = GLASS; c.drawRect(x(bx) - 26f, y(by) - 26f, x(bx) + 26f, y(by) + 26f, p); c.drawRect(x(bx) - 26f, y(by) - 26f, x(bx) + 26f, y(by) + 26f, s); c.restore() }
            c.restore()
            p.color = 0xFF12040A.toInt(); for (l in leds) if (l.kind == LedKind.ROUND && l.y > y(22f)) c.drawCircle(l.x, l.y, 20f, p)
            for (e in "$print LEFT,14.5,51.2,2.4 CENTER,50,34.2,2.4 RIGHT,85.5,51.2,2.4 PITCHER,50,66.8,2.2".split(' ')) { val (t, tx, ty, th) = e.split(','); c.drawText(t, x(tx.toFloat()), y(ty.toFloat()), type(th.toFloat() * k * 1.05f)) }
            when (n) {
                1 -> { p.color = 0xFF14151C.toInt(); for (i in 0 until 9) { val yy = 1290f + i * 20f; val h = kotlin.math.sqrt((90f * 90f - (yy - 1370f) * (yy - 1370f)).coerceAtLeast(100f)); c.drawRoundRect(160f - h, yy, 160f + h, yy + 9f, 4f, 4f, p) } }
                2 -> { fill(c, p, 0xFF15161C.toInt(), 50f, 1300f, 950f, 1740f, 46f); c.drawText("BASEBALL 2", 600f, 1690f, type(64f)) }
                else -> { fill(c, p, 0xFF8E9096.toInt(), 50f, 1360f, 950f, 1740f, 24f); c.drawText("BASEBALL 3", 500f, 1700f, type(64f, 0xFF1E3F9A.toInt())) }
            }
        },
    )
}

/** The pinball table: a black case, the painted table in its window, a red flipper key on each side of its narrow foot, the
 *  skill slide and the yellow plunger key. The painting is PocketPlug's own. */
private fun knightTable(): HhSkin {
    val k = 4.95f; val sx = -240f; val sy = -150f
    fun x(v: Float) = sx + v * k
    fun y(v: Float) = sy + v * k
    val gold = 0xFFE4B43C.toInt(); val red = 0xFFE23B22.toInt(); val wood = 0xFF5A2A16.toInt()
    return HhSkin(
        1000f, 1900f, 0xFF14151A.toInt(), screen = RectF(), bezel = 0, bezelPad = 0f, menu = PointF(910f, 1810f),
        controls = listOf(
            tile(140f, 1330f, 150f, 330f, red, 4, "", 28f), tile(860f, 1330f, 150f, 330f, red, 8, "", 28f),
            tile(690f, 1700f, 190f, 170f, YELLOW, 0x10, "SHOOT", 42f, 0xFF20160A.toInt()),
            Control(Kind.SWITCH, 330f, 1700f, 38f, color = red, option = 0, positions = listOf("1", "2", "3", "4"), label = "SKILL", labelAbove = true, labelSize = 30f),
        ),
        leds = lamps(PINBALL_LAMPS, sx, sy, k, 15f) + listOf(digit(2, 412f, 1452f, 92f), digit(1, 478f, 1452f, 92f), digit(0, 544f, 1452f, 92f)),
        drawBody = { c, p, s ->
            shell(c, p, s, 20f, 20f, 980f, 1880f, 80f, 0xFF25262B.toInt(), 0xFF0E0F13.toInt())
            fill(c, p, 0xFF0A0A0D.toInt(), 60f, 50f, 940f, 150f, 18f); c.drawText("PINBALL", 500f, 121f, type(62f, 0xFFD8482E.toInt()))
            val table = Path().apply { moveTo(238f, 1540f); lineTo(238f, y(262f)); lineTo(x(70f), y(246f)); lineTo(x(70f), y(120f)); cubicTo(x(74f), y(56f), x(225f), y(56f), x(229f), y(130f)); lineTo(x(229f), y(246f)); lineTo(762f, y(262f)); lineTo(762f, 1540f); close() }
            s.color = 0xFF08080B.toInt(); s.strokeWidth = 40f; s.strokeJoin = Paint.Join.ROUND; c.drawPath(table, s)
            p.color = 0xFFB4231C.toInt(); c.drawPath(table, p)
            c.save(); c.clipPath(table)
            // a low sun behind a fortress on its hill, under a brown beam
            p.color = gold; c.drawCircle(500f, y(150f), 285f, p); p.color = 0xFFF2D468.toInt(); c.drawCircle(500f, y(150f), 225f, p)
            p.color = 0xFF1C1410.toInt()
            c.drawPath(Path().apply { moveTo(60f, y(236f)); cubicTo(260f, y(205f), 330f, y(196f), 372f, y(186f)); lineTo(628f, y(186f)); cubicTo(690f, y(200f), 800f, y(212f), 940f, y(232f)); lineTo(940f, y(262f)); lineTo(60f, y(262f)); close() }, p)
            for ((l, t, r) in listOf(Triple(372f, 158f, 436f), Triple(564f, 158f, 628f), Triple(462f, 134f, 538f), Triple(372f, 172f, 628f))) { c.drawRect(l, y(t), r, y(190f), p); var q = l; while (q < r - 4f) { c.drawRect(q, y(t) - 18f, q + 16f, y(t), p); q += 24f } }
            p.color = gold; for (q in listOf(394f, 586f, 492f)) c.drawRect(q, y(165f), q + 16f, y(165f) + 34f, p)
            p.color = wood; c.drawRect(x(66f), y(48f), x(232f), y(76f), p); c.drawRect(230f, y(256f), 770f, 1560f, p)
            // the stone border and the lane of the plunger
            s.color = gold; s.strokeWidth = 26f; c.drawPath(table, s); s.color = 0xFF7A4A14.toInt(); s.strokeWidth = 4f; for (i in 0 until 26) { val yy = y(100f) + i * 32f; c.drawLine(x(70f), yy, x(73f), yy, s); c.drawLine(x(226f), yy, x(229f), yy, s) }
            s.color = 0xFFD8D2C0.toInt(); s.strokeWidth = 9f; c.drawLine(x(211f), y(150f), x(211f), y(246f), s)
            // two swords point at the flippers
            for (m in listOf(-1f, 1f)) { val q = 500f + m * 238f; p.color = 0xFFC8CCD4.toInt(); c.drawPath(poly(q - 9f, y(252f), q + 9f, y(252f), q + 7f, y(292f), q, y(300f), q - 7f, y(292f)), p); p.color = gold; c.drawRect(q - 34f, y(250f), q + 34f, y(253f), p) }
            s.color = gold; s.strokeWidth = 5f; c.drawCircle(x(120f), y(269f), 82f, s); c.drawCircle(x(166f), y(269f), 82f, s)
            c.restore()
            // rings round the upper lamps: the bumpers
            for ((bx, by) in listOf(140f to 91f, 121f to 104f, 152f to 104f, 127f to 153f, 155f to 136f)) { p.color = 0xFF14100E.toInt(); c.drawCircle(x(bx), y(by), 38f, p); s.color = 0xFFF0ECE0.toInt(); s.strokeWidth = 5f; c.drawCircle(x(bx), y(by), 34f, s) }
            fill(c, p, 0xFF160406.toInt(), 366f, 1386f, 590f, 1518f, 10f); rim(c, s, gold, 5f, 366f, 1386f, 590f, 1518f, 10f)
            p.color = 0xFF14080A.toInt(); for (l in lamps(PINBALL_LAMPS, sx, sy, k, 15f)) c.drawCircle(l.x, l.y, 20f, p)
        },
    )
}

/** Basketball for two: the dark red court in its cross-shaped window, yellow keys for the players at both ends. */
private fun pocketCourt(): HhSkin {
    val k = 32f; val sx = 500f - 27f * k; val sy = 430f - 18f * k
    fun x(v: Float) = sx + v * k
    fun y(v: Float) = sy + v * k
    val dark = 0xFF1C1408.toInt(); val ink = 0xFFD8D9DC.toInt()
    return HhSkin(
        1000f, 1820f, 0xFF0E0E10.toInt(), screen = RectF(), bezel = 0, bezelPad = 0f, menu = PointF(910f, 1210f),
        controls = listOf(
            Control(Kind.STICK, 300f, 1610f, 150f, color = YELLOW, base = 0, pad = Pad.KEYS, eightWay = false),
            tile(650f, 1620f, 130f, 210f, YELLOW, 0x10, "", 30f), tile(845f, 1620f, 130f, 210f, YELLOW, 0x20, "", 30f),
            Control(Kind.STICK, 700f, 185f, 115f, color = YELLOW, base = 0, pad = Pad.KEYS, eightWay = false, stickShift = 12),
            tile(400f, 180f, 96f, 150f, YELLOW, 0x40, "", 24f), tile(210f, 180f, 96f, 150f, YELLOW, 0x80, "", 24f),
            redSlide(885f, 470f, 0, "LEVEL", ink, "AM", "PRO"), redSlide(115f, 1210f, 1, "PLAYERS", ink, "1", "2"),
        ),
        leds = lamps(COURT_LAMPS, sx, sy, k, 16f) + listOf(digit(1, 95f, 911f, 88f), digit(0, 159f, 911f, 88f), digit(3, 841f, 911f, 88f), digit(2, 905f, 911f, 88f)),
        drawBody = { c, p, s ->
            shell(c, p, s, 20f, 20f, 980f, 1800f, 44f, 0xFF3A3B3E.toInt(), 0xFF18191B.toInt())
            fill(c, p, 0xFF1D1E21.toInt(), 44f, 44f, 956f, 330f, 40f); fill(c, p, 0xFF1D1E21.toInt(), 44f, 1410f, 956f, 1776f, 40f)
            val w = poly(x(17.9f), y(17.6f), x(36.1f), y(17.6f), x(36.1f), 780f, 966f, 780f, 966f, 1040f, x(36.1f), 1040f, x(36.1f), y(48.4f), x(17.9f), y(48.4f), x(17.9f), 1040f, 34f, 1040f, 34f, 780f, x(17.9f), 780f)
            s.color = 0xFF111214.toInt(); s.strokeWidth = 30f; s.strokeJoin = Paint.Join.ROUND; c.drawPath(w, s)
            p.color = 0xFF3A0A12.toInt(); c.drawPath(w, p)
            s.color = Color.WHITE; s.strokeWidth = 5f
            c.drawRect(x(19.3f), y(19.3f), x(34.7f), y(46.7f), s); c.drawLine(x(18.6f), y(33f), x(35.4f), y(33f), s); c.drawCircle(x(27f), y(33f), 1.9f * k, s)
            c.drawRect(x(25f), y(19.3f), x(29f), y(25.3f), s); c.drawRect(x(25f), y(40.7f), x(29f), y(46.7f), s)
            c.drawArc(RectF(x(25f), y(23.3f), x(29f), y(27.3f)), 0f, 180f, false, s); c.drawArc(RectF(x(25f), y(38.7f), x(29f), y(42.7f)), 180f, 180f, false, s)
            p.color = Color.WHITE; c.drawPath(poly(x(25.6f), y(18f), x(28.4f), y(18f), x(28.9f), y(19.5f), x(25.1f), y(19.5f)), p); c.drawPath(poly(x(25.6f), y(48f), x(28.4f), y(48f), x(28.9f), y(46.5f), x(25.1f), y(46.5f)), p)
            rim(c, s, Color.WHITE, 5f, 52f, 846f, 202f, 976f, 2f); rim(c, s, Color.WHITE, 5f, 798f, 846f, 948f, 976f, 2f)
            val t = type(24f); c.drawText("SCORE 1", 127f, 832f, t); c.drawText("SCORE 2", 873f, 832f, t)
            p.color = 0xFF1C0408.toInt(); for (l in lamps(COURT_LAMPS, sx, sy, k, 16f)) c.drawCircle(l.x, l.y, 20f, p)
            val h = type(32f, ink); c.drawText("PASS", 650f, 1490f, h); c.drawText("SHOOT", 845f, 1490f, h)
            val u = type(26f, ink); c.drawText("PASS", 400f, 292f, u); c.drawText("SHOOT", 210f, 292f, u)
        },
    )
}

/** Football with an instant replay: a cream case, a star-shaped rocker and two white keys on a green plate at each end, the
 *  field of forty red and green lamp pairs between them. Red is the first player. */
private fun replayFootball(): HhSkin {
    val plate = 0xFF14503A.toInt(); val star = 0xFFC2501E.toInt(); val white = 0xFFF2F0E6.toInt(); val ink = 0xFF2A2A2A.toInt()
    val top = 552f; val step = 78f
    fun lane(row: Int) = 700f - (row + 0.5f) * 108f
    val leds = ArrayList<Led>()
    for (i in 0 until 10) for (r in 0 until 4) {
        leds += Led(LedKind.ROUND, i, r * 2 + 1, lane(r), top + i * step + 23f, 14f, LIT_GREEN)
        leds += Led(LedKind.ROUND, i, r * 2, lane(r), top + i * step + 55f, 14f, LIT)
    }
    for (i in 0 until 4) leds += digit(10 + i, 775f + (i % 2) * 62f, 856f + (i / 2) * 124f, 88f)
    fun starPad(x: Float, y: Float, r: Float, shift: Int) = Control(Kind.STICK, x, y, r, color = 0, base = 0, pad = Pad.NONE, eightWay = false, stickShift = shift)
    return HhSkin(
        1000f, 1940f, 0xFF14140F.toInt(), screen = RectF(), bezel = 0, bezelPad = 0f, menu = PointF(910f, 1448f),
        controls = listOf(
            starPad(500f, 1700f, 190f, 0), tile(200f, 1690f, 130f, 130f, white, 0x10, "", 30f), tile(800f, 1690f, 130f, 130f, white, 0x20, "", 30f),
            tile(806f, 700f, 116f, 116f, white, 0x40, "SCORE\nSKILL", 25f, ink), tile(806f, 1140f, 116f, 116f, white, 0x80, "REPLAY\nSKILL", 25f, ink),
            starPad(500f, 235f, 150f, 12), tile(800f, 245f, 108f, 108f, white, 0x100, "", 24f), tile(200f, 245f, 108f, 108f, white, 0x200, "", 24f),
        ),
        leds = leds,
        drawBody = { c, p, s ->
            shell(c, p, s, 20f, 20f, 980f, 1920f, 50f, CREAM, 0xFFB3AB93.toInt())
            for ((a, m) in listOf(poly(100f, 60f, 900f, 60f, 850f, 410f, 150f, 410f) to 0, poly(150f, 1500f, 850f, 1500f, 900f, 1880f, 100f, 1880f) to 1)) { p.color = plate; c.drawPath(a, p); s.color = 0xFF1A1A18.toInt(); s.strokeWidth = 7f; c.drawPath(a, s) }
            for (i in 0 until 5) rim(c, s, if (i % 2 == 0) 0xFFCFC7AE.toInt() else 0xFFF6F2E6.toInt(), 8f, 50f + i * 9f, 438f + i * 9f, 950f - i * 9f, 1472f - i * 9f, 80f)
            fill(c, p, 0xFF17181A.toInt(), 96f, 484f, 904f, 1426f, 36f)
            c.save(); c.rotate(-90f, 182f, 955f); c.drawText("FOOTBALL", 182f, 984f, type(92f, 0xFFE6D9A8.toInt())); c.restore()
            p.color = 0xFF08090A.toInt(); c.drawRect(262f, 520f, 706f, 1364f, p); s.color = 0xFFE8EAE6.toInt(); s.strokeWidth = 4f; c.drawRect(262f, 520f, 706f, 1364f, s)
            for (i in 0..10) { val yy = top + i * step; c.drawLine(262f, yy, 290f, yy, s); c.drawLine(678f, yy, 706f, yy, s) }; c.drawLine(262f, top + 5 * step, 706f, top + 5 * step, s)
            p.color = 0xFF16161A.toInt(); for (l in leds) if (l.kind == LedKind.ROUND) c.drawCircle(l.x, l.y, 17f, p)
            fill(c, p, 0xFF2C0818.toInt(), 732f, 790f, 880f, 1046f, 14f)
            // the rockers: four blunt arms round a thumb hollow, with an arrow on each
            for ((cx, cy, r) in listOf(Triple(500f, 1700f, 176f), Triple(500f, 235f, 138f))) {
                val a = Path(); for (i in 0 until 4) { val m = android.graphics.Matrix().apply { setRotate(i * 90f, cx, cy) }
                    a.addPath(Path().apply { moveTo(cx - r * .7f, cy - r * .3f); lineTo(cx - r * .3f, cy - r); lineTo(cx + r * .3f, cy - r); lineTo(cx + r * .7f, cy - r * .3f); lineTo(cx, cy + r * .1f); close(); transform(m) }) }
                c.save(); c.translate(0f, 12f); p.color = 0xFF6A280C.toInt(); c.drawPath(a, p); c.restore(); p.color = star; c.drawPath(a, p)
                p.color = 0xFFA8421A.toInt(); c.drawCircle(cx, cy, r * .38f, p); p.color = 0x30FFFFFF; c.drawCircle(cx, cy + r * .08f, r * .3f, p)
                for (i in 0 until 4) { c.save(); c.rotate(i * 90f, cx, cy); p.color = 0xFF8A3412.toInt(); c.drawPath(poly(cx, cy - r * .86f, cx + r * .16f, cy - r * .62f, cx - r * .16f, cy - r * .62f), p); c.restore() }
            }
            val t = type(30f); c.drawText("PASS", 200f, 1596f, t); c.drawText("KICK", 800f, 1596f, t); val u = type(26f); c.drawText("KICK", 200f, 338f, u); c.drawText("PASS", 800f, 338f, u)
            c.drawText("PLAYER 1: RED", 235f, 1840f, type(26f)); c.drawText("PLAYER 2: GREEN", 250f, 108f, type(24f))
        },
    )
}

/** Football on a fluorescent tube, in its yellow case: ten figures that double as the field, two players to a line. */
private fun tubeFootball(): HhSkin {
    val k = 3.3f; val sx = 1000f - 145f * k; val sy = 390f
    fun x(v: Float) = sx + v * k
    fun y(v: Float) = sy + v * k
    val yellow = 0xFFF2B01C.toInt(); val ink = 0xFF1C1A14.toInt(); val red = 0xFFE03A2C.toInt(); val blue = 0xFF2E8AE6.toInt()
    val leds = ArrayList<Led>()
    for (d in 0 until 10) {
        val l = d * 30f
        for ((i, yy) in listOf(22.5f, 46.5f, 70.5f).withIndex()) { leds += Led(LedKind.HBAR, d, 8 + i, x(l + 10f), y(yy), 28f, TUBE); leds += Led(LedKind.ROUND, d, 4 + i, x(l + 10f), y(yy), 12f, TUBE) }
        for ((col, xx, yy) in listOf(Triple(3, 2.5f, 34.5f), Triple(2, 2.5f, 58.5f), Triple(0, 17.5f, 34.5f), Triple(1, 17.5f, 58.5f))) leds += Led(LedKind.BAR, d, col, x(l + xx), y(yy), 24f, TUBE)
        leds += Led(LedKind.ROUND, d, 7, x(l + 10f), y(9f), 11f, TUBE, "▲", 0xFF0A2424.toInt())
    }
    fun sq(x: Float, y: Float, bit: Int, face: String, size: Float, col: Int, d: Float = 132f) = tile(x, y, d, d, ink, bit, face, size, col)
    fun flip(x: Float, y: Float, opt: Int, name: String, vararg pos: String) = Control(Kind.SWITCH, x, y, 36f, color = 0xFF3A3C40.toInt(), option = opt, positions = pos.toList(), label = name, labelAbove = true, labelSize = 27f, labelColor = ink)
    return HhSkin(
        2000f, 1080f, 0xFF14120C.toInt(), screen = RectF(), bezel = 0, bezelPad = 0f, menu = PointF(1000f, 66f), landscape = true,
        controls = listOf(
            sq(150f, 610f, 1, "▲", 72f, red), sq(150f, 830f, 2, "▼", 72f, red), tile(325f, 720f, 130f, 330f, ink, 8, "◀▶", 60f, red),
            sq(1690f, 830f, 0x10, "PASS", 40f, red, 160f), sq(1870f, 690f, 0x20, "KICK", 40f, red, 160f),
            sq(700f, 962f, 0x40, "DOWN\nFIELD", 30f, red), sq(860f, 962f, 0x80, "SCORE\nTIME", 30f, red),
            sq(1690f, 170f, 0x1000, "▲", 54f, blue, 110f), sq(1690f, 300f, 0x2000, "▼", 54f, blue, 110f), sq(1860f, 235f, 0x100, "RE-\nTURN", 32f, blue, 120f),
            flip(1100f, 968f, 0, "LEVEL", "AM", "PRO"), flip(1300f, 968f, 1, "PLAYERS", "1", "2"),
        ),
        leds = leds,
        drawBody = { c, p, s ->
            shell(c, p, s, 20f, 20f, 1980f, 1060f, 60f, yellow, 0xFFB87C0C.toInt())
            rim(c, s, 0xFFD8980F.toInt(), 5f, 60f, 52f, 1940f, 1036f, 30f)
            p.color = 0xFFB87C0C.toInt(); for (i in 0 until 6) c.drawRoundRect(100f, 110f + i * 40f, 250f, 128f + i * 40f, 9f, 9f, p)
            fill(c, p, 0xFF3A2A14.toInt(), 384f, 124f, 1616f, 866f, 371f); fill(c, p, 0xFF0C7A3E.toInt(), 406f, 146f, 1594f, 844f, 349f)
            c.drawText("FOOTBALL", 1000f, 226f, type(72f))
            // the goals, and a helmet for each side in PocketPlug's own drawing
            s.color = Color.WHITE; s.strokeWidth = 7f
            for (m in listOf(-1f, 1f)) { val q = 1000f + m * 497f; c.drawLine(q, 470f, q + m * 34f, 470f, s); c.drawLine(q, 590f, q + m * 34f, 590f, s); c.drawLine(q + m * 14f, 470f, q + m * 14f, 590f, s) }
            p.color = 0xFFF0F2EE.toInt()
            for ((l, r) in listOf(-8f to 76f, 80f to 210f, 214f to 298f)) { c.drawRect(x(l), y(-42f), x(r), y(-24f), p); c.drawRect(x(l), y(100f), x(r), y(118f), p) }
            p.color = 0xFF050808.toInt(); c.drawRect(x(-10f), y(-20f), x(300f), y(96f), p); s.color = Color.WHITE; s.strokeWidth = 6f; c.drawRect(x(-10f), y(-20f), x(300f), y(96f), s)
            s.color = 0xFFD8DCD8.toInt(); s.strokeWidth = 5f; for (i in 1 until 10) c.drawLine(x(i * 30f - 5f), y(-4f), x(i * 30f - 5f), y(82f), s)
            val t = type(34f); for (i in 1 until 10) { val yd = if (i <= 5) i * 10 else 100 - i * 10; c.drawText("$yd", x(i * 30f - 5f), y(-8f), t) }
            val g = 0xFF12502C.toInt()
            c.drawText("DOWN", x(34f), y(-29f), type(34f, g)); c.drawText("FIELD POSITION", x(145f), y(-29f), type(34f, g)); c.drawText("YARDS TO GO", x(256f), y(-29f), type(32f, g))
            c.drawText("HOME", x(34f), y(113f), type(34f, g)); c.drawText("TIME REMAINING", x(145f), y(113f), type(34f, g)); c.drawText("VISITOR", x(256f), y(113f), type(34f, g))
            c.drawText("PLAYER 2", 1775f, 92f, type(28f, ink)); c.drawText("PLAYER 1", 235f, 510f, type(28f, ink))
        },
    )
}

/** Dracula: the red case with a black front, the tube in a red ring, a haunted hill drawn in red lines round it. */
private fun castleGame(): HhSkin {
    val red = 0xFFD02026.toInt(); val black = 0xFF101013.toInt(); val line = 0xFFC8303A.toInt()
    return HhSkin(
        2000f, 1080f, 0xFF08060C.toInt(), screen = RectF(300f, 176f, 1700f, 559f), bezel = 0xFF020203.toInt(), bezelPad = 14f, menu = PointF(1400f, 990f), landscape = true,
        controls = listOf(
            Control(Kind.STICK, 330f, 870f, 140f, color = 0xFF2A2A2E.toInt(), base = 0xFF1B1B1F.toInt(), pad = Pad.BALL, knob = 0.5f, eightWay = false),
            Control(Kind.BUTTON, 1690f, 865f, 90f, bw = 250f, bh = 210f, form = Form.SOFT, color = 0xFF2A2A2E.toInt(), base = black, bit = 0x10),
            Control(Kind.BUTTON, 1000f, 805f, 34f, bw = 180f, bh = 62f, form = Form.SOFT, color = 0xFF34343A.toInt(), base = black, bit = 0x20, label = "SELECT", labelSize = 28f),
            Control(Kind.BUTTON, 1000f, 925f, 34f, bw = 180f, bh = 62f, form = Form.SOFT, color = 0xFF34343A.toInt(), base = black, bit = 0x40, label = "START", labelSize = 28f),
        ),
        drawBody = { c, p, s ->
            shell(c, p, s, 20f, 20f, 1980f, 1060f, 60f, red, 0xFF7A0E14.toInt())
            fill(c, p, black, 62f, 52f, 1938f, 690f, 24f); fill(c, p, black, 140f, 690f, 1860f, 1030f, 24f); s.color = 0xFF2C2C32.toInt(); s.strokeWidth = 4f; c.drawLine(140f, 706f, 1860f, 706f, s)
            s.color = line; s.strokeWidth = 4f
            fun bat(x: Float, y: Float, k: Float, a: Float) { c.save(); c.rotate(a, x, y); c.drawPath(Path().apply { moveTo(x, y - 6f * k); lineTo(x - 8f * k, y - 18f * k); quadTo(x - 30f * k, y - 20f * k, x - 52f * k, y - 34f * k); quadTo(x - 60f * k, y, x - 50f * k, y + 24f * k)
                quadTo(x - 38f * k, y + 6f * k, x - 26f * k, y + 22f * k); quadTo(x - 14f * k, y + 8f * k, x, y + 30f * k); quadTo(x + 14f * k, y + 8f * k, x + 26f * k, y + 22f * k); quadTo(x + 38f * k, y + 6f * k, x + 50f * k, y + 24f * k)
                quadTo(x + 60f * k, y, x + 52f * k, y - 34f * k); quadTo(x + 30f * k, y - 20f * k, x + 8f * k, y - 18f * k); close() }, s); c.restore() }
            bat(152f, 250f, 1f, -18f); bat(300f, 94f, .7f, -6f); bat(1560f, 90f, .6f, 6f); bat(1846f, 210f, 1.1f, 14f)
            // the castle on its rock, the fence and the graves
            c.drawCircle(150f, 470f, 44f, s)
            c.drawPath(poly(110f, 590f, 110f, 500f, 124f, 470f, 138f, 500f, 138f, 540f, 160f, 540f, 160f, 480f, 176f, 446f, 192f, 480f, 192f, 556f, 216f, 556f, 216f, 590f), s)
            p.color = line; c.drawPath(Path().apply { moveTo(84f, 670f); lineTo(104f, 590f); lineTo(224f, 590f); cubicTo(250f, 610f, 190f, 624f, 246f, 640f); lineTo(262f, 670f); close() }, p)
            for (i in 0 until 67) { val q = 290f + i * 22f; val yy = 642f + 8f * kotlin.math.sin(i * .22f); c.drawLine(q, yy - 24f, q, yy + 24f, s); if (i < 66) { val y2 = 642f + 8f * kotlin.math.sin((i + 1) * .22f); c.drawLine(q, yy - 14f, q + 22f, y2 - 14f, s); c.drawLine(q, yy + 12f, q + 22f, y2 + 12f, s) } }
            for ((q, h) in listOf(1806f to 96f)) c.drawPath(Path().apply { moveTo(q - 26f, 668f); lineTo(q - 26f, 668f - h); quadTo(q, 668f - h - 34f, q + 26f, 668f - h); lineTo(q + 26f, 668f); close() }, s)
            c.drawPath(poly(1868f, 668f, 1868f, 580f, 1838f, 580f, 1838f, 556f, 1868f, 556f, 1868f, 520f, 1894f, 520f, 1894f, 556f, 1924f, 556f, 1924f, 580f, 1894f, 580f, 1894f, 668f), s)
            fill(c, p, 0xFF020203.toInt(), 236f, 130f, 1764f, 604f, 130f); rim(c, s, line, 8f, 236f, 130f, 1764f, 604f, 130f)
            p.color = 0xFF1B1B1F.toInt(); for (i in 0 until 6) c.drawRoundRect(560f + i * 24f, 760f, 572f + i * 24f, 830f, 6f, 6f, p)
            rim(c, s, 0xFF2C2C32.toInt(), 5f, 1540f, 736f, 1840f, 996f, 50f)
        },
    )
}

/** The controller of the two sports games: a black pad with two humps, a stick, three keys in a curve, START and a small RESET. */
private fun sportsPad(): HhSkin {
    val body = 0xFF26272C.toInt(); val txt = 0xFFE4E6EC.toInt(); val black = 0xFF101014.toInt()
    fun k(x: Float, y: Float, bit: Int, n: String) = Control(Kind.BUTTON, x, y, 62f, bw = 124f, bh = 124f, form = Form.PILL, color = black, base = 0xFF3A3C44.toInt(), bit = bit, face = n, faceSize = 52f, faceColor = txt)
    return HhSkin(
        1000f, 820f, 0xFF0B0A12.toInt(), screen = RectF(), bezel = 0, bezelPad = 0f, menu = PointF(500f, 640f),
        controls = listOf(
            Control(Kind.STICK, 235f, 480f, 140f, color = black, base = 0xFF34363E.toInt(), pad = Pad.BALL, knob = 0.6f, dirs = intArrayOf(0x8000, 0x4000, 0x2000, 0x1000)),
            k(650f, 590f, 0x400, "A"), k(785f, 505f, 0x200, "B"), k(895f, 395f, 0x800, "C"),
            Control(Kind.BUTTON, 640f, 355f, 26f, bw = 130f, bh = 52f, form = Form.PILL, color = 0xFFC9CCD4.toInt(), base = black, bit = 0x100, tilt = -24f, label = "", labelSize = 26f),
        ),
        drawBody = { c, p, s ->
            fill(c, p, 0xFF08080A.toInt(), 470f, -20f, 530f, 200f, 16f); p.color = 0xFF2C2E34.toInt(); for (i in 0 until 6) c.drawRect(470f, 20f + i * 28f, 530f, 34f + i * 28f, p)
            val hump = Path().apply { moveTo(170f, 260f); lineTo(230f, 90f); quadTo(238f, 60f, 270f, 60f); lineTo(420f, 60f); quadTo(450f, 60f, 450f, 90f); lineTo(450f, 260f); close(); moveTo(830f, 260f); lineTo(770f, 90f); quadTo(762f, 60f, 730f, 60f); lineTo(580f, 60f); quadTo(550f, 60f, 550f, 90f); lineTo(550f, 260f); close() }
            p.color = 0xFF1B1C21.toInt(); c.drawPath(hump, p); s.color = 0xFF3C3E46.toInt(); s.strokeWidth = 5f; c.drawPath(hump, s)
            val o = Path().apply { moveTo(500f, 220f); cubicTo(720f, 215f, 900f, 230f, 955f, 340f); cubicTo(1000f, 460f, 985f, 690f, 900f, 770f); cubicTo(840f, 815f, 760f, 780f, 710f, 720f)
                cubicTo(680f, 690f, 320f, 690f, 290f, 720f); cubicTo(240f, 780f, 160f, 815f, 100f, 770f); cubicTo(15f, 690f, 0f, 460f, 45f, 340f); cubicTo(100f, 230f, 280f, 215f, 500f, 220f); close() }
            c.save(); c.translate(8f, 14f); p.color = 0x55000000; c.drawPath(o, p); c.restore()
            p.color = body; c.drawPath(o, p)
            p.color = Color.BLACK; p.shader = LinearGradient(0f, 200f, 0f, 800f, intArrayOf(0x34FFFFFF, 0x00FFFFFF, 0x30000000), null, Shader.TileMode.CLAMP); c.drawPath(o, p); p.shader = null
            s.color = 0xFF101116.toInt(); s.strokeWidth = 6f; c.drawPath(o, s)
            p.color = 0xFF1B1C21.toInt(); c.drawCircle(235f, 480f, 168f, p)
            c.save(); c.rotate(-24f, 640f, 355f); c.drawText("START", 640f, 318f, type(28f, txt)); c.restore()
            p.color = 0xFF3A0C0E.toInt(); c.drawCircle(330f, 110f, 12f, p)
        },
    )
}

private fun cap(x: Float, y: Float, r: Float, col: Int, bit: Int, name: String, size: Float = 30f, ink: Int = Color.WHITE) =
    Control(Kind.BUTTON, x, y, r, color = col, bit = bit, label = name, labelSize = size, labelColor = ink)

/** Colour football for two at the ends of a cream case: thirty places with a green and a red lamp each, digits above. */
private fun colourField(): HhSkin {
    val red = 0xFFD8322A.toInt(); val dark = 0xFF1C1408.toInt(); val ink = 0xFF3A3830.toInt()
    val fx = floatArrayOf(2.1f, 11.4f, 20.7f, 29.8f, 39.1f, 47.9f)
    fun x(i: Int) = 96f + fx[i] * 16.2f
    fun y(r: Int) = 790f + r * 108f
    val leds = ArrayList<Led>()
    for (r in 0 until 5) for (i in 0 until 6) {
        leds += Led(LedKind.ROUND, 9 - r, 5 - i, x(i) - 20f, y(r), 18f, LIT_GREEN); leds += Led(LedKind.ROUND, 4 - r, 5 - i, x(i) + 20f, y(r), 18f, LIT)
    }
    for ((i, dx) in listOf(170f, 246f, 462f, 538f, 754f, 830f).withIndex()) leds += digit(15 - i, dx, 580f, 100f, TUBE)
    return HhSkin(
        1000f, 1840f, 0xFF10110E.toInt(), screen = RectF(), bezel = 0, bezelPad = 0f, menu = PointF(910f, 1390f),
        controls = listOf(
            Control(Kind.STICK, 770f, 1610f, 145f, color = YELLOW, base = 0, pad = Pad.KEYS, eightWay = false),
            tile(162f, 1580f, 104f, 200f, red, 0x10, "R", 60f), tile(284f, 1580f, 104f, 200f, red, 0x20, "P", 60f), tile(406f, 1580f, 104f, 200f, red, 0x40, "K", 60f),
            Control(Kind.BUTTON, 545f, 1700f, 50f, bw = 100f, bh = 100f, form = Form.PILL, color = YELLOW, bit = 0x80, face = "ST", faceSize = 44f, faceColor = dark),
            Control(Kind.STICK, 230f, 210f, 118f, color = YELLOW, base = 0, pad = Pad.KEYS, eightWay = false, stickShift = 12),
            tile(594f, 215f, 84f, 150f, red, 0x400, "K", 46f), tile(694f, 215f, 84f, 150f, red, 0x200, "P", 46f), tile(794f, 215f, 84f, 150f, red, 0x100, "R", 46f),
            Control(Kind.BUTTON, 440f, 130f, 42f, bw = 84f, bh = 84f, form = Form.PILL, color = YELLOW, bit = 0x80, face = "ST", faceSize = 36f, faceColor = dark),
            redSlide(140f, 1390f, 0, "PLAYERS", ink, "1", "2"), redSlide(350f, 1390f, 1, "LEVEL", ink, "AM", "PRO"),
        ),
        leds = leds,
        drawBody = { c, p, s ->
            shell(c, p, s, 20f, 20f, 980f, 1820f, 50f, CREAM, 0xFFB3AB93.toInt())
            fill(c, p, 0xFF17181C.toInt(), 60f, 50f, 940f, 372f, 40f); fill(c, p, 0xFF17181C.toInt(), 60f, 1450f, 940f, 1790f, 40f)
            fill(c, p, 0xFFF0B81C.toInt(), 96f, 1464f, 474f, 1696f, 14f); fill(c, p, 0xFFF0B81C.toInt(), 540f, 128f, 848f, 304f, 14f)
            c.drawText("COLOR FOOTBALL 4", 285f, 1762f, type(36f))
            for (i in 0 until 4) rim(c, s, if (i % 2 == 0) 0xFFCFC7AE.toInt() else 0xFFF6F2E6.toInt(), 7f, 34f + i * 7f, 402f + i * 7f, 966f - i * 7f, 1322f - i * 4f, 50f)
            fill(c, p, 0xFF0A0A0C.toInt(), 70f, 440f, 930f, 680f, 18f); rim(c, s, Color.WHITE, 4f, 96f, 492f, 904f, 648f, 2f)
            val t = type(23f)
            for ((x0, a, b) in listOf(listOf("208", "POS. / DOWN", "VISITOR / QUARTER"), listOf("500", "YDS TO GO", ""), listOf("792", "YD LINE", "HOME / TIME"))) { c.drawText(a, x0.toFloat(), 478f, t); c.drawText(b, x0.toFloat(), 672f, t) }
            fill(c, p, 0xFF17844A.toInt(), 56f, 694f, 944f, 1306f, 18f); p.color = 0xFF0C0C0E.toInt(); c.drawRect(96f, 730f, 904f, 1270f, p)
            s.color = Color.WHITE; s.strokeWidth = 5f; c.drawRect(96f, 730f, 904f, 1270f, s)
            for (i in 1 until 10) { val q = 96f + i * 80.8f; c.drawLine(q, 730f, q, 748f, s); c.drawLine(q, 1252f, q, 1270f, s) }
            c.drawPath(Path().apply { moveTo(96f, 900f); lineTo(64f, 870f); moveTo(64f, 870f); lineTo(64f, 1130f); lineTo(96f, 1100f); moveTo(904f, 900f); lineTo(936f, 870f); lineTo(936f, 1130f); lineTo(904f, 1100f) }, s)
            p.color = 0xFF1A1A1E.toInt(); for (r in 0 until 5) for (i in 0 until 6) c.drawRoundRect(x(i) - 46f, y(r) - 30f, x(i) + 46f, y(r) + 30f, 28f, 28f, p)
            c.drawText("R RUN   P PASS   K KICK   ST STATUS", 640f, 1355f, type(24f, ink)); c.drawText("PLAYER 2", 694f, 110f, type(26f))
        },
    )
}

private fun slide(x: Float, y: Float, opt: Int, name: String, ink: Int, vararg pos: String) =
    Control(Kind.SWITCH, x, y, 32f, color = 0xFFC8CAD0.toInt(), option = opt, positions = pos.toList(), label = name, labelAbove = true, labelSize = 26f, labelColor = ink)

/** pixel pictures behind the glass of the lamp invader game: a saucer, three invaders, a shelter and the gun */
private val INVADERS = listOf(
    listOf("...##...", ".######.", "##.##.##", "########", "..#..#.."),
    listOf("..#..#..", ".######.", "##.##.##", "########", "#.#..#.#", "..#..#.."),
    listOf("...##...", "..####..", ".######.", "##.##.##", "########", "..#..#..", ".#.##.#."),
    listOf(".######.", "########", "##.##.##", "########", ".##..##.", "##....##"),
    listOf(".######.", "########", "########", "###..###", "##....##"),
    listOf("...##...", "...##...", ".######.", "########", "########"),
)

/** Space Invader with lamps: six columns of figures, two shelters and the gun behind a dark red window in a black case. */
private fun invaderCase(): HhSkin {
    val body = 0xFF2B2C2F.toInt(); val orange = 0xFFF2971E.toInt(); val brown = 0xFF8A5208.toInt()
    fun x(v: Float) = 175f + v * 33f
    fun y(v: Float) = 460f + (v - 9f) * 33f
    val cols = floatArrayOf(1.2f, 4.8f, 8.4f, 12f, 15.5f, 18.9f)
    val rows = floatArrayOf(11.1f, 14.2f, 17.3f, 20.5f, 23.6f, 26.7f, 31.8f)
    return HhSkin(
        1000f, 1860f, 0xFF121214.toInt(), screen = RectF(), bezel = 0, bezelPad = 0f, menu = PointF(880f, 1770f),
        controls = listOf(
            tile(385f, 1515f, 160f, 160f, orange, 4, "◁", 80f, brown), tile(615f, 1515f, 160f, 160f, orange, 8, "▷", 80f, brown),
            tile(195f, 1690f, 150f, 150f, orange, 0x10, "FIRE", 48f, brown),
            redSlide(128f, 1455f, 0, "LEVEL", Color.WHITE, "AM", "PRO"),
        ),
        picture = RectF(146f, 250f, 854f, 1280f),
        leds = listOf(digit(9, 430f, 352f, 92f), digit(8, 500f, 352f, 92f), digit(7, 570f, 352f, 92f)),
        overlay = { c, p, on ->
            fun figure(k: Int, x: Float, y: Float, lit: Boolean) {
                val m = INVADERS[k]; val q = 8.2f; p.color = if (lit) LIT else 0xFF33080E.toInt()
                for ((j, line) in m.withIndex()) for ((i, ch) in line.withIndex()) if (ch == '#') { val l = x + (i - 4) * q; val t = y + (j - m.size / 2f) * q; c.drawRect(l, t, l + q + .4f, t + q + .4f, p) }
            }
            for (r in 0 until 7) for (i in 0 until 6) figure(if (r == 0) 0 else if (r == 6) 5 else 1 + (r - 1) / 2, x(cols[i]), y(rows[r]), on(r, i))
            figure(4, x(cols[1]), y(29.4f), on(0, 6)); figure(4, x(cols[4]), y(29.4f), on(0, 7))
            false
        },
        drawBody = { c, p, s ->
            val o = Path().apply { moveTo(140f, 20f); lineTo(860f, 20f); quadTo(900f, 22f, 912f, 62f); cubicTo(985f, 500f, 990f, 1200f, 972f, 1780f); quadTo(966f, 1838f, 910f, 1840f); lineTo(90f, 1840f); quadTo(34f, 1838f, 28f, 1780f); cubicTo(10f, 1200f, 15f, 500f, 88f, 62f); quadTo(100f, 22f, 140f, 20f); close() }
            p.color = body; c.drawPath(o, p); p.color = Color.BLACK; p.shader = LinearGradient(0f, 20f, 0f, 1840f, intArrayOf(0x30FFFFFF, 0x00FFFFFF, 0x38000000), null, Shader.TileMode.CLAMP); c.drawPath(o, p); p.shader = null
            s.color = 0xFF101113.toInt(); s.strokeWidth = 7f; c.drawPath(o, s)
            fill(c, p, 0xFF08080A.toInt(), 200f, 48f, 800f, 168f, 10f); c.drawText("SPACE INVADER", 500f, 132f, type(62f, 0xFFC8CAD0.toInt()))
            fill(c, p, 0xFF141517.toInt(), 96f, 206f, 904f, 1330f, 60f); fill(c, p, 0xFF17050C.toInt(), 146f, 250f, 854f, 1280f, 20f)
            fill(c, p, 0xFF35081A.toInt(), 372f, 288f, 628f, 416f, 6f); rim(c, s, Color.WHITE, 5f, 372f, 288f, 628f, 416f, 6f); c.drawText("SCORE", 285f, 366f, type(38f))
            p.color = 0xFF17181A.toInt(); c.drawPath(poly(230f, 1352f, 770f, 1352f, 800f, 1600f, 780f, 1626f, 220f, 1626f, 200f, 1600f), p); c.drawText("BEAM FORCE CONTROL", 500f, 1396f, type(27f, 0xFF6A6C72.toInt()))
            p.color = 0xFF111214.toInt(); c.drawCircle(195f, 1690f, 122f, p)
        },
    )
}

/** Entex's two space stations, one player at each end of a tall tube: a case full of pipes, ribs and panels. */
private fun stationCase(c: Canvas, p: Paint, s: Paint, body: Int, light: Boolean) {
    val edge = if (light) 0xFFB3AB93.toInt() else 0xFF08080A.toInt(); val low = if (light) 0xFFD0C9B4.toInt() else 0xFF131416.toInt(); val high = if (light) 0xFFFAF7EC.toInt() else 0xFF34363A.toInt()
    // the two ends with their broken outline
    for (m in 0..1) { c.save(); if (m == 1) c.rotate(180f, 500f, 980f)
        val o = Path().apply { moveTo(90f, 460f); lineTo(90f, 330f); lineTo(60f, 330f); lineTo(60f, 230f); lineTo(90f, 220f); lineTo(90f, 90f); lineTo(130f, 90f); lineTo(130f, 56f); lineTo(260f, 56f); lineTo(260f, 26f); lineTo(380f, 26f); lineTo(380f, 50f)
            lineTo(620f, 50f); lineTo(620f, 26f); lineTo(740f, 26f); lineTo(740f, 56f); lineTo(870f, 56f); lineTo(870f, 90f); lineTo(910f, 90f); lineTo(910f, 220f); lineTo(940f, 230f); lineTo(940f, 330f); lineTo(910f, 330f); lineTo(910f, 460f); close() }
        c.save(); c.translate(6f, 12f); p.color = 0x55000000; c.drawPath(o, p); c.restore(); p.color = body; c.drawPath(o, p); s.color = edge; s.strokeWidth = 6f; c.drawPath(o, s)
        for (i in 0 until 5) { p.color = low; c.drawRoundRect(410f, 58f + i * 13f, 590f, 65f + i * 13f, 3f, 3f, p) }
        for (q in listOf(130f, 780f)) { fill(c, p, low, q, 76f, q + 92f, 108f, 8f); fill(c, p, high, q + 6f, 80f, q + 86f, 88f, 4f) }
        s.color = low; s.strokeWidth = 12f; c.drawPath(Path().apply { moveTo(100f, 300f); lineTo(100f, 130f); lineTo(230f, 124f); moveTo(900f, 300f); lineTo(900f, 130f); lineTo(770f, 124f) }, s)
        c.restore() }
    fill(c, p, body, 40f, 440f, 960f, 1520f, 26f); rim(c, s, edge, 7f, 40f, 440f, 960f, 1520f, 26f); fill(c, p, low, 40f, 440f, 960f, 474f, 16f); fill(c, p, low, 40f, 1486f, 960f, 1520f, 16f)
    fill(c, p, 0xFF0C0508.toInt(), 84f, 484f, 916f, 1476f, 14f)
}

/** Super Space Invader 2: the black station, two keys and FIRE at each end. The far end is the second player's. */
private fun invaderTube(): HhSkin {
    val violet = 0xFF6A5AD0.toInt(); val orange = 0xFFF0642A.toInt(); val pad = 0xFF101113.toInt(); val ink = 0xFF7A200A.toInt()
    return HhSkin(
        1000f, 1960f, 0xFF36383C.toInt(), screen = RectF(293f, 500f, 707f, 1460f), bezel = 0, bezelPad = 0f, menu = PointF(870f, 520f),
        controls = listOf(
            Control(Kind.BUTTON, 590f, 1690f, 70f, bw = 120f, bh = 130f, form = Form.TRI_LEFT, color = violet, base = pad, bit = 4), Control(Kind.BUTTON, 770f, 1690f, 70f, bw = 120f, bh = 130f, form = Form.TRI_RIGHT, color = violet, base = pad, bit = 8),
            Control(Kind.BUTTON, 250f, 1690f, 80f, bw = 160f, bh = 160f, form = Form.PILL, color = orange, base = pad, bit = 0x10, face = "FIRE", faceSize = 46f, faceColor = ink),
            Control(Kind.BUTTON, 250f, 270f, 56f, bw = 104f, bh = 112f, form = Form.TRI_LEFT, color = violet, base = pad, bit = 0x4000), Control(Kind.BUTTON, 410f, 270f, 56f, bw = 104f, bh = 112f, form = Form.TRI_RIGHT, color = violet, base = pad, bit = 0x8000),
            Control(Kind.BUTTON, 740f, 270f, 66f, bw = 132f, bh = 132f, form = Form.PILL, color = orange, base = pad, bit = 0x10000, face = "FIRE", faceSize = 38f, faceColor = ink),
            slide(420f, 1690f, 0, "PLAYERS", Color.WHITE, "1", "2"),
        ),
        drawBody = { c, p, s ->
            stationCase(c, p, s, 0xFF222326.toInt(), false)
            for ((x, y, r) in listOf(Triple(590f, 1692f, 82f), Triple(770f, 1692f, 82f), Triple(250f, 272f, 72f), Triple(410f, 272f, 72f))) { fill(c, p, 0xFF15161A.toInt(), x - r, y - r, x + r, y + r, 8f); rim(c, s, 0xFF34363A.toInt(), 3f, x - r, y - r, x + r, y + r, 8f) }
            c.drawText("PLAYER 2", 575f, 280f, type(24f))
        },
    )
}

/** Galaxian 2: the cream station. The ship's end has two keys and FIRE; the second player's end has four. */
private fun galaxyTube(): HhSkin {
    val violet = 0xFF4638A8.toInt(); val orange = 0xFFF0642A.toInt(); val pad = 0xFFDCD6C2.toInt(); val ink = 0xFF9A300E.toInt(); val dark = 0xFF3A3830.toInt()
    fun tri(x: Float, y: Float, w: Float, f: Form, bit: Int) = Control(Kind.BUTTON, x, y, w / 2, bw = w, bh = w, form = f, color = violet, base = pad, bit = bit)
    return HhSkin(
        1000f, 1960f, 0xFF26272A.toInt(), screen = RectF(276f, 500f, 724f, 1460f), bezel = 0, bezelPad = 0f, menu = PointF(870f, 520f),
        controls = listOf(
            tri(600f, 1690f, 126f, Form.TRI_LEFT, 4), tri(780f, 1690f, 126f, Form.TRI_RIGHT, 8),
            Control(Kind.BUTTON, 235f, 1690f, 80f, bw = 160f, bh = 160f, form = Form.PILL, color = orange, base = pad, bit = 0x10, face = "FIRE", faceSize = 46f, faceColor = ink),
            tri(400f, 206f, 84f, Form.TRI_UP, 0x1000), tri(400f, 374f, 84f, Form.TRI_DOWN, 0x2000), tri(300f, 290f, 84f, Form.TRI_LEFT, 0x4000), tri(500f, 290f, 84f, Form.TRI_RIGHT, 0x8000),
            Control(Kind.BUTTON, 760f, 285f, 66f, bw = 132f, bh = 132f, form = Form.PILL, color = orange, base = pad, bit = 0x10000, face = "FIRE", faceSize = 38f, faceColor = ink),
            slide(420f, 1615f, 0, "PLAYERS", dark, "1", "2"), slide(420f, 1785f, 1, "SKILL", dark, "1", "2"),
        ),
        drawBody = { c, p, s ->
            stationCase(c, p, s, 0xFFE4DFCE.toInt(), true)
            for ((x, y, r) in listOf(Triple(600f, 1692f, 80f), Triple(780f, 1692f, 80f), Triple(400f, 208f, 49f), Triple(400f, 376f, 49f), Triple(300f, 292f, 49f), Triple(500f, 292f, 49f))) { fill(c, p, 0xFFD6CFBA.toInt(), x - r, y - r, x + r, y + r, 8f); rim(c, s, 0xFFB3AB93.toInt(), 3f, x - r, y - r, x + r, y + r, 8f) }
            c.drawText("PLAYER 2", 630f, 420f, type(24f, dark)); c.drawText("GALAXY SHIP CONTROL", 660f, 1830f, type(24f, 0xFF8A836C.toInt()))
        },
    )
}

/** Invader From Space: a white case with a round black radar scope, the tube upright in its middle. */
private fun spaceTube(): HhSkin {
    val white = 0xFFEDECE4.toInt(); val black = 0xFF161619.toInt(); val red = 0xFFD8202C.toInt()
    fun pill(x: Float, y: Float, bit: Int, n: String) = Control(Kind.BUTTON, x, y, 34f, bw = 136f, bh = 78f, form = Form.PILL, color = black, base = black, bit = bit, label = n, labelAbove = true, labelSize = 32f, labelColor = black)
    return HhSkin(
        1000f, 1700f, 0xFF3A2A22.toInt(), screen = RectF(371f, 80f, 629f, 1044f), bezel = 0, bezelPad = 0f, menu = PointF(910f, 1120f),
        controls = listOf(
            Control(Kind.BUTTON, 470f, 1240f, 60f, bw = 250f, bh = 124f, form = Form.PILL, color = black, base = black, bit = 0x10),
            Control(Kind.STICK, 470f, 1500f, 125f, color = 0xFFC9CCD2.toInt(), base = 0, pad = Pad.BALL, knob = 0.34f, eightWay = false),
            pill(820f, 1310f, 0x20, "LEVEL"), pill(820f, 1470f, 0x40, "START"),
        ),
        drawBody = { c, p, s ->
            shell(c, p, s, 20f, 20f, 980f, 1680f, 40f, white, 0xFFB8B4A6.toInt())
            fill(c, p, 0xFFF6F5EE.toInt(), 270f, 1050f, 672f, 1650f, 24f); rim(c, s, 0xFFCFCBBC.toInt(), 5f, 270f, 1050f, 672f, 1650f, 24f)
            p.color = 0xFF050506.toInt(); c.drawOval(4f, 26f, 996f, 1098f, p); s.color = 0xFF2A2A2E.toInt(); s.strokeWidth = 12f; c.drawOval(14f, 36f, 986f, 1088f, s)
            // the scope's rings, open where the tube is
            c.save(); c.clipPath(Path().apply { addRect(0f, 0f, 355f, 1100f, Path.Direction.CW); addRect(645f, 0f, 1000f, 1100f, Path.Direction.CW) })
            s.color = 0xFFD6DCE4.toInt(); s.strokeWidth = 7f; for (i in 0 until 6) c.drawOval(70f + i * 48f, 96f + i * 52f, 930f - i * 48f, 1028f - i * 52f, s)
            s.strokeWidth = 13f; c.drawLine(70f, 562f, 330f, 562f, s); c.drawLine(670f, 562f, 930f, 562f, s); c.restore()
            c.drawText("FIRE", 470f, 1350f, type(38f, red))
            p.color = red; for (m in listOf(-1f, 1f)) { c.drawPath(poly(470f + m * 225f, 1500f, 470f + m * 170f, 1470f, 470f + m * 170f, 1530f), p); for (i in 0 until 2) c.drawRect(minOf(470f + m * (156f - i * 18f), 470f + m * (146f - i * 18f)), 1472f, maxOf(470f + m * (156f - i * 18f), 470f + m * (146f - i * 18f)), 1528f, p) }
            fill(c, p, 0xFF3A3A3E.toInt(), 390f, 1466f, 550f, 1534f, 34f)
            p.color = 0xFFCFCBBC.toInt(); for (i in 0 until 5) c.drawRoundRect(80f, 1300f + i * 40f, 230f, 1318f + i * 40f, 9f, 9f, p)
        },
    )
}

/** Bowling: the long lane in its cream frame, ten pins, the lit score board over them and the ball's cup at the near end. */
private fun bowlingLane(): HhSkin {
    val ice = 0xFFA8F4FF.toInt(); val black = 0xFF14151B.toInt()
    val pins = listOf("7.5.2.350.110", "8.5.3.450.110", "9.5.7.550.110", "10.5.6.650.110", "4.5.1.400.185", "5.6.1.500.185", "6.5.5.600.185", "2.5.0.450.260", "3.5.4.550.260", "1.6.0.500.335").map { it.split('.').map { v -> v.toInt() } }
    val leds = ArrayList<Led>()
    for (q in pins) leds += Led(LedKind.ROUND, q[1], q[2], q[3].toFloat(), q[4].toFloat(), 24f, ice, "${q[0]}", 0xFF0A2A34.toInt())
    leds += digit(2, 130f, 165f, 74f); leds += digit(1, 182f, 165f, 74f); leds += digit(0, 234f, 165f, 74f)
    leds += Led(LedKind.BAR, 4, 1, 146f, 283f, 26f, LIT); leds += digit(3, 184f, 300f, 74f)
    for (i in 0..10) leds += Led(LedKind.ROUND, 7 + i / 8, i % 8, 195f + i * 61f, 1090f, 17f, AMBER)
    return HhSkin(
        1000f, 1900f, 0xFF17120E.toInt(), screen = RectF(), bezel = 0, bezelPad = 0f, menu = PointF(500f, 1842f),
        controls = listOf(
            Control(Kind.BUTTON, 770f, 1690f, 100f, bw = 200f, bh = 200f, form = Form.PILL, color = 0xFF33353F.toInt(), base = 0xFF050507.toInt(), bit = 0x10, face = "ROLL", faceSize = 52f),
            key(160f, 1710f, 130f, 110f, 0xFFE2E2DC.toInt(), 0x20, "NEW\nGAME", 32f, 0xFF22242A.toInt()),
            slide(320f, 1700f, 0, "PLAYERS", Color.WHITE, "1", "2"), slide(475f, 1700f, 1, "AIM", Color.WHITE, "1", "2"),
        ),
        picture = RectF(76f, 58f, 924f, 1122f),
        leds = leds,
        overlay = { c, p, on ->
            for ((i, w) in listOf("2,PLAYER I", "3,PLAYER II", "4,STRIKE", "6,SPARE").withIndex()) c.drawText(w.substringAfter(','), 800f, 175f + i * 44f, type(34f, if (on(6, w.substringBefore(',').toInt())) AMBER else 0xFF33291A.toInt()))
            // the pins on the lane: those still standing, the back row first
            for (q in pins) {
                val x = 500f + (q[3] - 500) * 1.25f; val y = 505f + (q[4] - 110) * .3f; if (!on(q[1], q[2])) continue
                p.color = 0xFFF6EBD0.toInt(); c.drawPath(Path().apply { moveTo(x, y - 60f); cubicTo(x + 20f, y - 60f, x + 14f, y - 30f, x + 11f, y - 22f); cubicTo(x + 28f, y + 4f, x + 22f, y + 28f, x + 13f, y + 40f)
                    lineTo(x - 13f, y + 40f); cubicTo(x - 22f, y + 28f, x - 28f, y + 4f, x - 11f, y - 22f); cubicTo(x - 14f, y - 30f, x - 20f, y - 60f, x, y - 60f); close() }, p)
                p.color = 0x30000000; c.drawRect(x - 12f, y - 32f, x + 12f, y - 26f, p)
            }
            false
        },
        drawBody = { c, p, s ->
            val frame = 0xFFDCD6C6.toInt()
            // the frame and the black bed run towards you
            p.color = frame; c.drawPath(poly(170f, 420f, 830f, 420f, 990f, 1880f, 10f, 1880f), p); s.color = 0xFF9A937E.toInt(); s.strokeWidth = 5f; c.drawPath(poly(170f, 420f, 830f, 420f, 990f, 1880f, 10f, 1880f), s)
            p.color = black; c.drawPath(poly(200f, 420f, 800f, 420f, 950f, 1850f, 50f, 1850f), p)
            p.color = Color.BLACK; p.shader = LinearGradient(0f, 420f, 0f, 600f, 0xFF4A3420.toInt(), 0xFF120C08.toInt(), Shader.TileMode.CLAMP); c.drawRect(212f, 420f, 788f, 612f, p); p.shader = null
            p.color = 0xFFDDBE8C.toInt(); c.drawPath(poly(285f, 612f, 715f, 612f, 800f, 1540f, 200f, 1540f), p)
            s.color = 0x40906030; s.strokeWidth = 3f; for (i in 1 until 16) c.drawLine(285f + i * 26.9f, 612f, 200f + i * 37.5f, 1540f, s)
            p.color = 0xFF3A2A1A.toInt(); for (i in -3..3) c.drawCircle(500f + i * 62f, 980f + kotlin.math.abs(i) * 8f, 6f, p)
            fill(c, p, 0x90201408.toInt(), 160f, 1058f, 840f, 1122f, 32f); s.color = 0xFFC8202A.toInt(); s.strokeWidth = 9f; c.drawLine(228f, 1235f, 772f, 1235f, s)
            // the score board
            shell(c, p, s, 40f, 30f, 960f, 410f, 60f, frame, 0xFF9A937E.toInt()); fill(c, p, 0xFF050507.toInt(), 76f, 58f, 924f, 382f, 26f)
            s.color = 0xFF2A3A44.toInt(); s.strokeWidth = 3f; c.drawPath(poly(290f, 78f, 710f, 78f, 500f, 380f), s)
            val t = type(28f, 0xFFE8B0A8.toInt()); c.drawText("SCORE", 182f, 114f, t); c.drawText("FRAME", 182f, 250f, t)
            fill(c, p, 0xFF0A0B10.toInt(), 80f, 1590f, 570f, 1800f, 24f); rim(c, s, 0xFFC9CCD2.toInt(), 5f, 80f, 1590f, 570f, 1800f, 24f)
            fill(c, p, 0xFF050507.toInt(), 630f, 1566f, 910f, 1820f, 50f)
        },
    )
}

/** Electronic Detective: a white desk console, its suspect cards in the holder, and under the digits the coloured key that
 *  says what an answer means: side of town, part of town, place, and the two suspects it was with. */
private fun detectiveConsole(): HhSkin {
    val white = 0xFFE6E6E4.toInt(); val blue = 0xFF2E86B4.toInt(); val ink = 0xFF141414.toInt()
    val leds = listOf(6 to 0, 5 to 1, 4 to 3, 3 to 4, 2 to 5, 1 to 7, 0 to 8).map { (r, i) -> digit(r, 326f + i * 58f, 470f, 80f) }
    val k = ArrayList<Control>()
    fun b(x: Float, y: Float, w: Float, bit: Int, n: String, size: Float) { k += tile(x, y, w, 88f, blue, bit, n, size) }
    for (n in 1..9) b(1090f + (n - 1) % 3 * 150f, 440f + (n - 1) / 3 * 122f, 124f, 1 shl n, "$n", 52f)
    b(1390f, 806f, 124f, 1, "0", 52f); b(1090f, 940f, 124f, 0x8000, "ON", 40f); b(1240f, 940f, 124f, 0x10000, "OFF", 40f)
    for ((i, q) in listOf("SUSPECT" to 0x1000, "PRIVATE QUESTION" to 0x2000, "I ACCUSE" to 0x4000, "ENTER" to 0x400, "END TURN" to 0x800).withIndex()) b(1640f, if (i == 4) 940f else 440f + i * 122f, 280f, q.second, q.first, if (i == 1) 27f else 36f)
    return HhSkin(
        1840f, 1080f, 0xFF4A463C.toInt(), screen = RectF(), bezel = 0, bezelPad = 0f, menu = PointF(1770f, 330f), controls = k, leds = leds, landscape = true,
        drawBody = { c, p, s ->
            shell(c, p, s, 20f, 20f, 1820f, 1060f, 40f, white, 0xFFA8A8A4.toInt()); rim(c, s, 0xFFC4C4C0.toInt(), 5f, 60f, 50f, 1780f, 1030f, 24f)
            // the card holder: blank faces of nobody in particular
            fill(c, p, 0xFFD2D2CE.toInt(), 110f, 180f, 850f, 380f, 14f); p.color = 0xFF2A2A2A.toInt(); c.drawRect(150f, 74f, 800f, 190f, p); fill(c, p, 0xFFF6F4EC.toInt(), 160f, 104f, 790f, 330f, 6f)
            for (q in listOf(240f, 370f)) { p.color = 0xFFD8A888.toInt(); c.drawOval(q - 34f, 150f, q + 34f, 240f, p); p.color = 0xFF4A3224.toInt(); c.drawArc(RectF(q - 38f, 138f, q + 38f, 220f), 180f, 180f, true, p); p.color = blue; c.drawArc(RectF(q - 56f, 240f, q + 56f, 350f), 180f, 180f, true, p) }
            p.color = 0xFFB8B6AE.toInt(); for (i in 0 until 5) c.drawRect(460f, 160f + i * 34f, 740f, 170f + i * 34f, p); fill(c, p, 0xFFDCDCD8.toInt(), 110f, 300f, 850f, 380f, 14f)
            c.drawText("ELECTRONIC DETECTIVE", 1380f, 130f, type(56f, ink))
            p.color = 0xFF9A9A96.toInt(); for (i in 0 until 8) c.drawRoundRect(1020f, 170f + i * 24f, 1700f, 180f + i * 24f, 5f, 5f, p)
            // the key to the digits, each colour running down from its own
            fill(c, p, 0xFFF4F2EA.toInt(), 100f, 400f, 900f, 1010f, 12f)
            p.color = 0xFFF01E1E.toInt(); c.drawPath(poly(296f, 520f, 356f, 520f, 356f, 1010f, 900f, 1010f, 100f, 1010f, 100f, 780f, 296f, 640f), p); c.drawRect(100f, 930f, 900f, 1010f, p)
            p.color = 0xFFF47A28.toInt(); c.drawRect(356f, 520f, 440f, 930f, p); c.drawRect(356f, 830f, 900f, 930f, p)
            p.color = 0xFF111111.toInt(); c.drawRect(440f, 520f, 470f, 830f, p); p.color = 0xFFF4E620.toInt(); c.drawRect(470f, 520f, 530f, 830f, p); c.drawRect(470f, 630f, 900f, 830f, p)
            p.color = 0xFFF4F2EA.toInt(); c.drawRect(530f, 520f, 900f, 630f, p)
            s.color = 0xFF111111.toInt(); s.strokeWidth = 4f; c.drawPath(Path().apply { moveTo(296f, 520f); lineTo(296f, 640f); lineTo(100f, 780f); moveTo(356f, 520f); lineTo(356f, 930f); lineTo(900f, 930f); moveTo(470f, 830f); lineTo(900f, 830f); moveTo(530f, 520f); lineTo(530f, 630f); lineTo(900f, 630f) }, s)
            fill(c, p, 0xFF150406.toInt(), 270f, 410f, 850f, 530f, 8f)
            fun left(t: String, x: Float, y: Float, z: Float) = c.drawText(t, x, y, type(z, ink).apply { textAlign = Paint.Align.LEFT })
            left("\"I was with these suspects\"", 546f, 586f, 26f); left("\"I was at the ...\"", 486f, 668f, 27f)
            for ((i, w) in listOf("A  Art Show", "b  Theatre", "C  Card Party").withIndex()) left(w, 486f, 716f + i * 44f, 29f); for ((i, w) in listOf("d  Docks", "E  Embassy", "F  Factory").withIndex()) left(w, 706f, 716f + i * 44f, 29f)
            left("3  \"Uptown\"", 372f, 892f, 28f); left("4  \"Midtown\"", 546f, 892f, 28f); left("5  \"Downtown\"", 712f, 892f, 26f)
            left("1  \"on the West Side\"", 130f, 982f, 32f); left("2  \"on the East Side\"", 520f, 982f, 32f)
        },
    )
}

/** Electronic I.Q.: thirty lights behind a red window on a wide head; round keys for the column and the line, and a sun of
 *  eight that jumps the light. */
private fun pegBoard(): HhSkin {
    val body = 0xFF30342F.toInt(); val yellow = 0xFFF0BC3A.toInt(); val red = 0xFFC8262C.toInt(); val white = 0xFFE4E6E0.toInt()
    val lines = intArrayOf(6, 5, 4, 1, 0)
    val leds = ArrayList<Led>()
    for (a in 0 until 6) for (l in 0 until 5) leds += Led(LedKind.ROUND, a + 1, lines[l], 275f + a * 90f, 262f + l * 66f, 19f, LIT)
    leds += digit(8, 470f, 128f, 78f); leds += digit(7, 530f, 128f, 78f)
    val k = ArrayList<Control>()
    for (a in 0 until 6) k += cap(150f + a * 140f, 755f, 46f, yellow, 1 shl a, "ABCDEF"[a].toString(), 36f, white)
    for (l in 0 until 5) k += cap(150f + l * 140f, 920f, 46f, yellow, 0x40 shl l, "${l + 1}", 36f, white)
    k += cap(850f, 920f, 46f, red, 0x80000, "RESET", 32f, white)
    for ((i, bit) in listOf(12, 13, 15, 18, 17, 16, 14, 11).withIndex()) { val a = Math.toRadians(i * 45.0 - 90.0); k += Control(Kind.BUTTON, 500f + 205f * kotlin.math.cos(a).toFloat(), 1395f + 205f * kotlin.math.sin(a).toFloat(), 62f, color = red, base = 0xFF1C1E1C.toInt(), bit = 1 shl bit) }
    k += slide(190f, 1740f, 0, "LEVEL", Color.WHITE, "1", "2")
    return HhSkin(
        1000f, 1840f, 0xFF1C1610.toInt(), screen = RectF(), bezel = 0, bezelPad = 0f, menu = PointF(870f, 1750f), controls = k, leds = leds,
        drawBody = { c, p, s ->
            shell(c, p, s, 60f, 560f, 940f, 1820f, 60f, body, 0xFF161815.toInt()); shell(c, p, s, 16f, 20f, 984f, 640f, 46f, body, 0xFF161815.toInt())
            fill(c, p, 0xFF121412.toInt(), 52f, 56f, 948f, 606f, 20f)
            c.drawText("I.Q.", 210f, 158f, type(80f, white)); c.drawText("TIME", 690f, 142f, type(36f, white))
            fill(c, p, 0xFF3A0A14.toInt(), 420f, 76f, 580f, 180f, 4f); rim(c, s, white, 5f, 420f, 76f, 580f, 180f, 4f)
            fill(c, p, 0xFF4A0E1A.toInt(), 180f, 194f, 820f, 584f, 20f); rim(c, s, white, 5f, 180f, 194f, 820f, 584f, 20f)
            val t = type(28f, white); for (a in 0 until 6) c.drawText("ABCDEF"[a].toString(), 275f + a * 90f, 228f, t); for (l in 0 until 5) { c.drawText("${l + 1}", 207f, 272f + l * 66f, t); c.drawText("${l + 1}", 793f, 272f + l * 66f, t) }
            p.color = 0xFF23060C.toInt(); for (a in 0 until 6) for (l in 0 until 5) c.drawCircle(275f + a * 90f, 262f + l * 66f, 25f, p)
            p.color = white; for (r in 0 until 11) for (i in 0 until 3) { c.drawCircle(88f + i * 32f, 224f + r * 34f, 9f, p); c.drawCircle(848f + i * 32f, 224f + r * 34f, 9f, p) }
            for (i in 0 until 8) { c.save(); c.rotate(i * 45f, 500f, 1395f); p.color = white; c.drawPath(poly(500f, 1395f - 350f, 566f, 1395f - 284f, 434f, 1395f - 284f), p); c.restore() }
            p.color = body; c.drawCircle(500f, 1395f, 288f, p); s.color = white; s.strokeWidth = 5f; c.drawCircle(500f, 1395f, 288f, s); c.drawCircle(500f, 1395f, 118f, s)
            p.color = white; c.drawPath(poly(512f, 1322f, 462f, 1402f, 496f, 1402f, 484f, 1468f, 540f, 1384f, 504f, 1384f), p)
        },
    )
}

private const val SOVIET_RED = "4.3,20,18.25 4.5,13,25.5 5.3,20,28.5 4.1,27,25.5 5.5,10.5,36.25 5.1,29.5,36.25 8.5,14.5,57.5 7.3,20,54.55 8.1,25.5,57.5 7.5,13.5,46.75 6.3,20,42.125 7.1,26.5,46.75"
private const val SOVIET_GREEN = "8.0,14.5,22.5 7.2,20,25.5 8.4,25.5,22.5 7.0,13.5,33.25 6.2,20,37.875 7.4,26.5,33.25 4.2,20,61.75 4.0,13,54.5 5.2,20,51.5 4.4,27,54.5 5.0,10.5,43.75 5.4,29.5,43.75"

/** The Soviet basketball game: an orange case with four rounded corners, a black oval and a court of red and green lamps. The
 *  first player is on the left and plays to the right. Its LCD-type chip spreads each digit over the matrix. */
private fun sovietCourt(): HhSkin {
    val k = 18.4f; val cx = 900f; val cy = 590f
    // the lamps are listed for a court standing up; here it lies on its side
    fun turn(list: String) = list.split(' ').joinToString(" ") { e -> val (at, a, b) = e.split(','); "$at,${40f - b.toFloat()},${a.toFloat() - 20f}" }
    val orange = 0xFFEE8238.toInt(); val teal = 0xFF4FA898.toInt(); val blue = 0xFF5E9AD8.toInt(); val black = 0xFF16171C.toInt()
    val leds = ArrayList(lamps(turn(SOVIET_RED), cx, cy, k, 13f) + lamps(turn(SOVIET_GREEN), cx, cy, k, 13f, LIT_GREEN))
    for (i in 0 until 4) {
        val dx = if (i < 2) 782f + i * 62f else 962f + (i - 2) * 62f; val dy = 146f; val w = 19f; val h = 22f
        for (seg in 0 until 7) {
            val row = ((i shl 1) or ((seg shr 2) xor 1)) and 3; val col = (seg and 3) * 2 + ((i shr 1) xor 1)
            val (ox, oy) = listOf(0f to -2 * h, w to -h, w to h, 0f to 2 * h, -w to h, -w to -h, 0f to 0f)[seg]
            leds += Led(if (seg == 0 || seg == 3 || seg == 6) LedKind.HBAR else LedKind.BAR, row, col, dx + ox, dy + oy, 15f, LIT)
        }
    }
    leds += Led(LedKind.ROUND, 2, 6, 660f, 850f, 13f, LIT); leds += Led(LedKind.ROUND, 2, 7, 1140f, 850f, 13f, LIT)
    fun pad(x: Float, y: Float, vararg d: Int) = Control(Kind.STICK, x, y, 118f, color = teal, base = 0, pad = Pad.CROSS, eightWay = false, dirs = d)
    fun ball(x: Float, y: Float, bit: Int) = Control(Kind.BUTTON, x, y, 84f, color = blue, base = 0xFF8A4414.toInt(), bit = bit, label = "ОТБОР", labelSize = 28f, labelColor = 0xFF6A300C.toInt())
    return HhSkin(
        1800f, 1080f, 0xFF2C2416.toInt(), screen = RectF(), bezel = 0, bezelPad = 0f, menu = PointF(900f, 1010f), landscape = true,
        controls = listOf(
            pad(190f, 850f, 4, 8, 0, 1), ball(1610f, 840f, 0x10), pad(1610f, 220f, 0x8000, 0x4000, 0x1000, 0), ball(190f, 200f, 0x20),
            slide(420f, 968f, 0, "ИГРОКИ", 0xFF3A1A06.toInt(), "1", "2"), slide(1400f, 968f, 1, "СЛОЖНОСТЬ", 0xFF3A1A06.toInt(), "1", "2"),
        ),
        leds = leds,
        drawBody = { c, p, s ->
            val o = Path().apply { moveTo(200f, 50f); cubicTo(600f, 10f, 1200f, 10f, 1600f, 50f); cubicTo(1760f, 66f, 1800f, 200f, 1770f, 330f); cubicTo(1740f, 420f, 1740f, 660f, 1770f, 750f); cubicTo(1800f, 900f, 1760f, 1010f, 1600f, 1030f)
                cubicTo(1200f, 1074f, 600f, 1074f, 200f, 1030f); cubicTo(40f, 1010f, 0f, 900f, 30f, 750f); cubicTo(60f, 660f, 60f, 420f, 30f, 330f); cubicTo(0f, 200f, 40f, 66f, 200f, 50f); close() }
            c.save(); c.translate(6f, 14f); p.color = 0x55000000; c.drawPath(o, p); c.restore(); p.color = orange; c.drawPath(o, p)
            p.color = Color.BLACK; p.shader = LinearGradient(0f, 20f, 0f, 1070f, intArrayOf(0x38FFFFFF, 0x00FFFFFF, 0x28000000), null, Shader.TileMode.CLAMP); c.drawPath(o, p); p.shader = null; s.color = 0xFFA8501A.toInt(); s.strokeWidth = 6f; c.drawPath(o, s)
            s.strokeWidth = 4f; for (q in listOf(420f, 640f, 1160f, 1380f)) c.drawLine(q, 40f, q, 160f, s); for (q in listOf(330f, 640f, 1160f, 1470f)) c.drawLine(q, 940f, q, 1040f, s)
            for (i in 0 until 5) rim(c, s, if (i % 2 == 0) 0xFF2A2C34.toInt() else 0xFF0C0D11.toInt(), 12f, 318f + i * 10f, 176f + i * 9f, 1482f - i * 10f, 920f - i * 9f, 300f)
            fill(c, p, black, 362f, 216f, 1438f, 880f, 270f); fill(c, p, black, 700f, 52f, 1100f, 250f, 24f)
            fill(c, p, 0xFF22060A.toInt(), 740f, 76f, 886f, 216f, 8f); fill(c, p, 0xFF22060A.toInt(), 920f, 76f, 1066f, 216f, 8f)
            fun x(v: Float) = cx + v * k
            fun y(v: Float) = cy + v * k
            s.color = Color.WHITE; s.strokeWidth = 5f; c.save(); c.clipRect(x(-24.6f), y(-13.2f), x(24.6f), y(13.2f))
            c.drawRect(x(-24.5f), y(-13f), x(24.5f), y(13f), s); c.drawLine(x(0f), y(-13f), x(0f), y(13f), s); c.drawCircle(x(0f), y(0f), 4.4f * k, s)
            for (m in listOf(-1f, 1f)) { c.drawArc(RectF(x(m * 21f - 11.6f), y(-11.6f), x(m * 21f + 11.6f), y(11.6f)), if (m < 0) -90f else 90f, 180f, false, s); c.drawLine(x(m * 21f), y(-11.6f), x(m * 24.5f), y(-11.6f), s); c.drawLine(x(m * 21f), y(11.6f), x(m * 24.5f), y(11.6f), s)
                c.drawPath(poly(x(m * 24.5f), y(-5f), x(m * 13f), y(-3f), x(m * 13f), y(3f), x(m * 24.5f), y(5f)), s); c.drawCircle(x(m * 13f), y(0f), 3f * k, s) }
            c.restore()
            p.color = 0xFF07080B.toInt(); for (l in leds) if (l.kind == LedKind.ROUND) c.drawCircle(l.x, l.y, 17f, p)
            c.drawText("ПРОБЕЖКА", 575f, 858f, type(23f, blue)); c.drawText("АУТ", 1192f, 858f, type(23f, blue)); c.drawText("БАСКЕТБОЛ", 900f, 864f, type(42f, 0xFFE2483C.toInt()))
            c.drawText("ИГРОК 1", 190f, 700f, type(26f, 0xFF6A300C.toInt())); c.drawText("ИГРОК 2", 1610f, 376f, type(26f, 0xFF6A300C.toInt()))
        },
    )
}

/** The karaoke microphone under the TV: the head of the silver case with its coloured keys; the handle runs off the bottom. */
private fun singMic(): HhSkin {
    val violet = 0xFF7C5CC4.toInt(); val yellow = 0xFFF0D01E.toInt(); val ink = 0xFF4A4A4E.toInt()
    fun oval(x: Float, y: Float, w: Float, h: Float, col: Int, bit: Int, sign: String, size: Float = 46f) = Control(Kind.BUTTON, x, y, h / 2, bw = w, bh = h, form = Form.PILL, color = col, base = ink, bit = bit, face = sign, faceSize = size, faceColor = 0xFF2A1A4A.toInt())
    return HhSkin(
        1000f, 1000f, 0xFF0B0814.toInt(), screen = RectF(), bezel = 0, bezelPad = 0f, menu = PointF(925f, 940f),
        controls = listOf(
            key(285f, 210f, 120f, 84f, violet, 0x80, "+", 54f), key(285f, 306f, 120f, 84f, violet, 0x40, "−", 54f),
            key(715f, 210f, 120f, 84f, violet, 0x20, "+", 54f), key(715f, 306f, 120f, 84f, violet, 0x10, "−", 54f),
            oval(500f, 330f, 110f, 100f, 0xFFF07AA0.toInt(), 0x200, "×", 60f),
            oval(230f, 480f, 124f, 124f, yellow, 1, ""), oval(770f, 480f, 124f, 124f, yellow, 2, ""),
            key(500f, 486f, 140f, 106f, violet, 8, "▲", 50f), key(500f, 604f, 140f, 106f, violet, 4, "▼", 50f),
            oval(500f, 772f, 240f, 108f, 0xFF62C06A.toInt(), 0x100, ""),
        ),
        leds = listOf(digit(0, 468f, 196f, 72f), digit(1, 528f, 196f, 72f)),
        drawBody = { c, p, s ->
            val o = Path().apply { moveTo(330f, 90f); lineTo(670f, 90f); cubicTo(860f, 160f, 910f, 330f, 895f, 500f); cubicTo(880f, 700f, 790f, 760f, 740f, 830f); lineTo(735f, 1040f); lineTo(265f, 1040f); lineTo(260f, 830f); cubicTo(210f, 760f, 120f, 700f, 105f, 500f); cubicTo(90f, 330f, 140f, 160f, 330f, 90f); close() }
            fill(c, p, 0xFF6A6C74.toInt(), 340f, 24f, 660f, 120f, 34f); p.color = 0xFF50525A.toInt(); for (i in 0 until 15) c.drawRect(352f + i * 20f, 34f, 360f + i * 20f, 84f, p)
            p.color = 0xFFC2BEB0.toInt(); c.drawPath(o, p); p.color = Color.BLACK; p.shader = LinearGradient(100f, 0f, 900f, 0f, intArrayOf(0x40000000, 0x50FFFFFF, 0x10FFFFFF, 0x40000000), null, Shader.TileMode.CLAMP); c.drawPath(o, p); p.shader = null
            s.color = 0xFF85816F.toInt(); s.strokeWidth = 6f; c.drawPath(o, s); c.drawOval(150f, 120f, 850f, 850f, s)
            s.strokeWidth = 5f; c.drawPath(Path().apply { moveTo(262f, 900f); lineTo(390f, 900f); lineTo(410f, 960f); lineTo(590f, 960f); lineTo(610f, 900f); lineTo(738f, 900f) }, s)
            fill(c, p, 0xFF0A0A0C.toInt(), 420f, 146f, 580f, 246f, 12f)
            val t = type(27f, 0xFF3A3A3C.toInt()); c.drawText("Tempo", 285f, 384f, t); c.drawText("Volume", 715f, 384f, t); c.drawText("Cancel", 500f, 412f, t)
            c.drawText("Echo", 230f, 576f, t); c.drawText("Effects", 770f, 576f, t); c.drawText("Select / Key", 500f, 692f, t); c.drawText("Start", 500f, 862f, t)
        },
    )
}

private const val SOCCER_LAMPS = "0.2,10.5,3 0.1,13,3 0.0,15.5,3 1.3,5.5,5.5 1.2,10.5,5.5 1.1,15.5,5.5 1.0,20.5,5.5 2.3,5.5,10.5 2.2,10.5,10.5 2.1,15.5,10.5 2.0,20.5,10.5 3.3,5.5,15.5 3.2,10.5,15.5 3.1,15.5,15.5 " +
    "3.0,20.5,15.5 4.3,5.5,20.5 4.2,10.5,20.5 4.1,15.5,20.5 4.0,20.5,20.5 5.3,5.5,25.5 5.2,10.5,25.5 5.1,15.5,25.5 5.0,20.5,25.5 6.3,5.5,30.5 6.2,10.5,30.5 6.1,15.5,30.5 6.0,20.5,30.5 7.2,10.5,33 " +
    "7.1,13,33 7.0,15.5,33"
private const val BATTLE_LAMPS = "0.0,929,1746 0.1,940,1582 0.2,787,1670 0.3,873,1456 0.4,723,1529 0.5,808,1326 0.6,654,1390 0.7,750,1189 1.0,596,1274 1.1,679,1060 1.2,529,1152 1.3,609,923 1.4,455,1008 1.5,537,777 " +
    "1.6,378,852 1.7,473,659 2.0,308,722 2.1,416,526 2.2,244,605 2.3,283,457 3.0,155,1735 3.1,210,1511 3.2,265,1308 3.3,312,1100 4.0,243,1878 4.1,381,1716 4.2,540,1542 5.0,1039,400 " +
    "5.1,987,629 5.2,929,858 5.3,868,1091 6.0,907,351 6.1,784,508 6.2,677,642 7.0,1113,2103 7.1,145,95"

/** Electronic Soccer, from a photo: a cream case with a black panel of yellow keys at each end, the second player's upside down,
 *  and a light green pitch of thirty lamps in a deep window between two little score windows. */
private fun soccerField(): HhSkin {
    val k = 21f; val sx = 500f - 12.5f * k; val sy = 480f
    fun x(v: Float) = sx + v * k
    fun y(v: Float) = sy + v * k
    val cream = 0xFFEBDDB4.toInt(); val low = 0xFFD2C294.toInt(); val black = 0xFF1C1B1A.toInt(); val yellow = 0xFFF2B41C.toInt(); val ink = 0xFF3A3424.toInt()
    fun panel(c: Canvas, p: Paint) { p.color = low; c.drawPath(poly(24f, 1356f, 976f, 1356f, 976f, 1380f, 24f, 1380f), p); p.color = black; c.drawPath(poly(56f, 1400f, 944f, 1400f, 966f, 1800f, 34f, 1800f), p) }
    return HhSkin(
        1000f, 1880f, 0xFF16140F.toInt(), screen = RectF(), bezel = 0, bezelPad = 0f, menu = PointF(120f, 1300f),
        controls = listOf(
            Control(Kind.STICK, 320f, 1600f, 170f, color = yellow, base = 0, pad = Pad.KEYS, eightWay = false), tile(760f, 1620f, 230f, 210f, yellow, 0x10, "", 54f),
            Control(Kind.STICK, 560f, 226f, 118f, color = yellow, base = 0, pad = Pad.KEYS, eightWay = false, stickShift = 12), tile(230f, 226f, 170f, 150f, yellow, 0x20, "", 40f),
            redSlide(890f, 1322f, 0, "PLAYERS", ink, "1", "2")),
        leds = lamps(SOCCER_LAMPS, sx, sy, k, 14f) + listOf(digit(8, 880f, y(16.3f), 84f), digit(9, 120f, y(18.7f), 84f)),
        drawBody = { c, p, s ->
            shell(c, p, s, 16f, 20f, 984f, 1860f, 54f, cream, 0xFFB4A678.toInt())
            panel(c, p); c.save(); c.translate(0f, 1500f); c.scale(1f, -0.8f); panel(c, p); c.restore()
            // the window's sunken edge, with a bay each side for the score
            for ((i, col) in listOf(0xFFC2B283.toInt(), 0xFFF4E8C4.toInt(), low).withIndex()) { val d = 34f - i * 12f; fill(c, p, col, 168f - d, 440f - d, 832f + d, 1262f + d, 50f); fill(c, p, col, 60f - d / 2, 716f - d, 940f + d / 2, 976f + d, 40f) }
            fill(c, p, 0xFF17503C.toInt(), 172f, 444f, 828f, 1258f, 24f)
            val grass = 0xFF7CB43C.toInt(); fill(c, p, grass, x(1f), y(1.4f), x(24f), y(33.6f), 4f)
            p.shader = LinearGradient(0f, y(1f), 0f, y(34f), intArrayOf(0x40206A10, 0x00FFFFFF, 0x20FFFFFF), null, Shader.TileMode.CLAMP); c.drawRect(x(1f), y(1.4f), x(24f), y(33.6f), p); p.shader = null
            s.color = 0xFFEDF4E4.toInt(); s.strokeWidth = 5f; s.strokeJoin = Paint.Join.MITER
            c.drawRect(x(1f), y(3.2f), x(24f), y(31.8f), s); c.drawLine(x(1f), y(17.5f), x(24f), y(17.5f), s)
            p.color = grass; c.drawCircle(x(12.5f), y(17.5f), 3.1f * k, p); c.drawCircle(x(12.5f), y(17.5f), 3.1f * k, s)
            for (m in 0..1) { c.save(); if (m == 1) c.rotate(180f, x(12.5f), y(17.5f)); c.drawRect(x(5.8f), y(3.2f), x(19.2f), y(9.2f), s); c.drawRect(x(8f), y(3.2f), x(17f), y(6.6f), s); c.drawRect(x(8.4f), y(0.6f), x(16.6f), y(3.2f), s); c.drawArc(RectF(x(10.2f), y(8f), x(14.8f), y(10.4f)), 0f, 180f, false, s)
                c.drawArc(RectF(x(-1f), y(1.2f), x(3f), y(5.2f)), 0f, 90f, false, s); c.drawArc(RectF(x(22f), y(1.2f), x(26f), y(5.2f)), 90f, 90f, false, s); c.restore() }
            p.color = 0xFF5A2A20.toInt(); for (l in lamps(SOCCER_LAMPS, sx, sy, k, 14f)) c.drawCircle(l.x, l.y, 16f, p)
            for (dx in listOf(836f, 76f)) fill(c, p, 0xFF241C12.toInt(), dx, 732f, dx + 88f, 960f, 10f)
            val white = type(22f); c.drawText("SCORE", 880f, 910f, white); p.color = Color.WHITE; c.drawPath(poly(866f, 922f, 894f, 922f, 880f, 942f), p)
            c.save(); c.rotate(180f, 500f, 846f); c.drawText("SCORE", 880f, 910f, white); c.drawPath(poly(866f, 922f, 894f, 922f, 880f, 942f), p); c.restore()
            c.drawText("KICK", 760f, 1484f, type(40f)); c.save(); c.rotate(180f, 230f, 336f); c.drawText("KICK", 230f, 346f, type(30f)); c.restore()
        },
    )
}

/** Space Battle, from a photo: a black case, tall yellow keys at each end (the second player's upside down) and a white grid with a ship in each corner over the lamps. */
private fun battleField(): HhSkin {
    val k = 0.42f; val sx = 500f - 629f * k; val sy = 470f
    fun x(v: Float) = sx + v * k
    fun y(v: Float) = sy + v * k
    val black = 0xFF1B1B1D.toInt(); val yellow = 0xFFF6E21C.toInt(); val ink = 0xFF14140F.toInt(); val white = 0xFFE6ECF4.toInt()
    val all = lamps(BATTLE_LAMPS, sx, sy, k, 15f)
    val l = x(-40f); val t = y(-30f); val r = x(1298f); val b = y(2222f)
    fun ends(c: Canvas, p: Paint, s: Paint) { fill(c, p, 0xFF101012.toInt(), 44f, 1546f, 956f, 1848f, 40f); s.color = 0xFF3A3A3E.toInt(); s.strokeWidth = 4f; c.drawRoundRect(44f, 1546f, 956f, 1848f, 40f, 40f, s) }
    fun ship(c: Canvas, p: Paint, s: Paint, cx: Float, cy: Float, turn: Float, wide: Boolean) {
        c.save(); c.translate(cx, cy); c.rotate(turn); p.color = white
        if (wide) { c.drawPath(poly(-62f, 14f, -24f, -8f, -16f, -40f, 16f, -40f, 24f, -8f, 62f, 14f, 62f, 34f, 20f, 26f, -20f, 26f, -62f, 34f), p); p.color = 0xFF0A0608.toInt(); c.drawCircle(0f, -8f, 13f, p) }
        else { c.drawPath(poly(-66f, 22f, -14f, 6f, 0f, -34f, 14f, 6f, 66f, 22f, 14f, 30f, -14f, 30f), p); c.drawRect(-40f, -14f, -30f, 24f, p); c.drawRect(30f, -14f, 40f, 24f, p) }
        p.color = 0xFF0A0608.toInt(); for (i in 0..2) c.drawRect(-9f, 9f + i * 7f, 9f, 12f + i * 7f, p); c.restore()
    }
    return HhSkin(
        1000f, 1900f, 0xFF2A2422.toInt(), screen = RectF(), bezel = 0, bezelPad = 0f, menu = PointF(110f, 1470f),
        controls = listOf(
            tile(180f, 1698f, 190f, 250f, yellow, 0x10, "F1", 60f, ink), tile(420f, 1698f, 190f, 250f, yellow, 0x20, "F2", 60f, ink), tile(740f, 1698f, 300f, 190f, yellow, 0x40, "LAUNCH", 58f, ink),
            tile(210f, 208f, 230f, 140f, yellow, 0x200, "", 34f), tile(470f, 208f, 150f, 200f, yellow, 0x100, "", 44f), tile(690f, 208f, 150f, 200f, yellow, 0x80, "", 44f),
            redSlide(886f, 620f, 0, "PLAYERS", Color.WHITE, "1", "2")),
        leds = all + listOf(digit(8, 880f, y(1040f), 84f), digit(9, 120f, y(1150f), 84f)),
        drawBody = { c, p, s ->
            shell(c, p, s, 16f, 20f, 984f, 1880f, 56f, black, 0xFF060607.toInt()); ends(c, p, s); c.save(); c.rotate(180f, 500f, 950f); ends(c, p, s); c.restore()
            for ((i, col) in listOf(0xFF343438.toInt(), 0xFF0C0C0E.toInt()).withIndex()) { val d = 26f - i * 12f; fill(c, p, col, l - d, t - d, r + d, b + d, 34f); fill(c, p, col, 62f - d / 2, y(860f) - d, 938f + d / 2, y(1330f) + d, 30f) }
            fill(c, p, 0xFF12060E.toInt(), l, t, r, b, 6f)
            for ((q, w) in listOf(210f to "LAUNCH", 470f to "F2", 690f to "F1")) { c.save(); c.rotate(180f, q, 331f); c.drawText(w, q, 340f, type(28f, yellow)); c.restore() }
            s.color = white; s.strokeWidth = 4f; s.strokeJoin = Paint.Join.MITER; for (i in 0..8) c.drawLine(l + (r - l) * i / 8f, t, l + (r - l) * i / 8f, b, s); for (i in 0..8) c.drawLine(l, t + (b - t) * i / 8f, r, t + (b - t) * i / 8f, s)
            p.color = 0xFF3A0A10.toInt(); for (q in all) c.drawCircle(q.x, q.y, 18f, p)
            c.save(); c.clipRect(l, t, r, b); ship(c, p, s, l + 78f, b - 44f, 0f, false); ship(c, p, s, r - 80f, b - 76f, -28f, true); ship(c, p, s, r - 76f, t + 44f, 180f, false); ship(c, p, s, l + 84f, t + 80f, 152f, true); c.restore()
            for (dx in listOf(832f, 72f)) fill(c, p, 0xFF0A0508.toInt(), dx, y(870f), dx + 96f, y(1320f), 8f)
            val w = type(22f); c.drawText("SCORE", 880f, y(1200f), w); p.color = Color.WHITE; c.drawPath(poly(866f, y(1225f), 894f, y(1225f), 880f, y(1270f)), p); c.save(); c.rotate(180f, 500f, y(1095f)); c.drawText("SCORE", 880f, y(1200f), w); c.drawPath(poly(866f, y(1225f), 894f, y(1225f), 880f, y(1270f)), p); c.restore()
        },
    )
}

/** Turtles, from a photo: played from its narrow end, a dark green case with a black panel and a lime stick at each end, and a bright green board round a blue-rimmed tube. */
private fun turtleTube(): HhSkin {
    val case = 0xFF14443E.toInt(); val board = 0xFF3CC43C.toInt(); val lime = 0xFF9CE02C.toInt(); val black = 0xFF0C0E0E.toInt(); val gold = 0xFFE4DA94.toInt(); val blue = 0xFF1E90DC.toInt(); val orange = 0xFFE85A2A.toInt(); val ink = 0xFF06200C.toInt()
    fun stick(x: Float, y: Float, r: Float, shift: Int) = Control(Kind.STICK, x, y, r, color = lime, base = 0xFF2C4A34.toInt(), eightWay = false, stickShift = shift, knob = 0.5f)
    fun sw(y: Float, o: Int, n: String, first: Int, vararg w: String) = Control(Kind.SWITCH, 134f, y, 26f, color = 0xFF2A2E2C.toInt(), option = o, positions = w.toList(), initial = first, label = n, labelAbove = true, labelSize = 22f, labelColor = ink)
    return HhSkin(
        1000f, 1960f, 0xFF120C08.toInt(), screen = RectF(289f, 480f, 719f, 1440f), bezel = 0, bezelPad = 0f, menu = PointF(872f, 1420f),
        controls = listOf(stick(620f, 1722f, 138f, 0), tile(250f, 1722f, 220f, 200f, orange, 0x10, "", 44f), stick(500f, 214f, 118f, 12),
            sw(640f, 0, "PLAYER", 0, "1", "2"), sw(950f, 1, "SKILL", 0, "1", "2"), sw(1262f, 3, "SPEED", 1, "1", "2", "3")),
        drawBody = { c, p, s ->
            shell(c, p, s, 16f, 20f, 984f, 1940f, 44f, case, 0xFF08241F.toInt())
            for ((t, b) in listOf(50f to 378f, 1536f to 1908f)) { fill(c, p, black, 48f, t, 952f, b, 26f); rim(c, s, gold, 5f, 64f, t + 16f, 936f, b - 16f, 14f) }
            // the board in panels, split where the case's lines run
            fill(c, p, 0xFF120E14.toInt(), 30f, 404f, 970f, 1510f, 8f); fill(c, p, board, 236f, 420f, 792f, 1494f, 40f)
            for (i in 0..2) { val t = 420f + i * 362f; fill(c, p, board, 46f, t, 224f, t + 350f, 26f); c.drawRect(200f, t + 40f, 250f, t + 310f, p); c.drawRect(770f, t + 40f, 806f, t + 310f, p); fill(c, p, board, 780f, t, 954f, t + 350f, 26f) }
            fill(c, p, black, 256f, 450f, 752f, 1470f, 34f); rim(c, s, blue, 9f, 262f, 456f, 746f, 1464f, 30f)
            // a turtle, and a beetle at the far end
            s.color = lime; s.strokeWidth = 7f; for ((x, y) in listOf(842f to 1722f)) { c.drawOval(x - 44f, y - 34f, x + 44f, y + 34f, s); c.drawPath(poly(x - 20f, y - 14f, x, y - 22f, x + 20f, y - 14f, x + 20f, y + 14f, x, y + 22f, x - 20f, y + 14f), s); c.drawCircle(x + 58f, y, 12f, s); for ((a, d) in listOf(-34f to -34f, 34f to -34f, -34f to 34f, 34f to 34f)) c.drawCircle(x + a, y + d * 1.15f, 9f, s) }
            s.color = orange; s.strokeWidth = 8f; c.drawRect(170f, 180f, 250f, 248f, s); c.drawLine(210f, 180f, 210f, 248f, s); for (d in listOf(-1f, 1f)) for (q in listOf(166f, 214f, 262f)) { c.drawLine(210f + d * 40f, 214f + (q - 214f) * 0.5f, 210f + d * 66f, q, s) }
            fill(c, p, black, 806f, 760f, 930f, 1130f, 18f); for (i in 0 until 4) { p.color = intArrayOf(blue, Color.WHITE, blue, Color.WHITE)[i]; c.drawRoundRect(836f, 790f + i * 82f, 900f, 852f + i * 82f, 14f, 14f, p) }
            c.drawText("BUG BOMB", 250f, 1868f, type(28f, gold)); c.drawText("PLAYER 2", 790f, 224f, type(28f, gold))
        },
    )
}

/** Stargate, from a photo: a cream cabinet round a dark blue one, a yellow striped sign on top, and a brushed metal panel with an up-and-down stick and square keys. */
private fun gateTube(): HhSkin {
    val cream = 0xFFE9E4CE.toInt(); val navy = 0xFF25244E.toInt(); val deep = 0xFF17163A.toInt(); val gold = 0xFFF6B21C.toInt(); val yellow = 0xFFFCC81C.toInt(); val red = 0xFFE8442A.toInt(); val orange = 0xFFEE6A28.toInt(); val metal = 0xFFC2C2C6.toInt(); val ink = 0xFF2A2650.toInt()
    fun sw(x: Float, o: Int, n: String, first: Int, vararg w: String) = Control(Kind.SWITCH, x, 836f, 26f, color = 0xFF0E0E1C.toInt(), option = o, positions = w.toList(), initial = first, label = n, labelAbove = true, labelSize = 22f)
    val tube = RectF(70f, 276f, 930f, 658f)
    return HhSkin(
        1000f, 1540f, 0xFF1A1816.toInt(), screen = tube, bezel = 0, bezelPad = 0f, menu = PointF(886f, 836f),
        controls = listOf(
            Control(Kind.STICK, 206f, 1200f, 140f, color = 0xFFD8D8DC.toInt(), base = 0xFF1C1B2E.toInt(), eightWay = false, dirs = intArrayOf(1, 2, 0, 0), knob = 0.44f),
            tile(472f, 1080f, 150f, 140f, 0xFFF4F0DC.toInt(), 0x10, "◀ ▶", 44f, ink), tile(650f, 1080f, 150f, 140f, gold, 0x20, "", 30f), tile(828f, 1080f, 150f, 140f, gold, 0x100, "", 30f),
            tile(516f, 1310f, 238f, 170f, gold, 0x40, "", 40f), tile(778f, 1310f, 250f, 170f, red, 0x80, "", 40f),
            sw(180f, 0, "PLAYER", 0, "1", "2"), sw(420f, 1, "SKILL", 0, "1", "2"), sw(670f, 3, "SPEED", 1, "1", "2", "3")),
        drawBody = { c, p, s ->
            p.color = 0x55000000; c.drawPath(poly(38f, 34f, 978f, 34f, 1000f, 1530f, 14f, 1530f), p)
            shell(c, p, s, 10f, 16f, 990f, 1524f, 40f, cream, 0xFFB0AA90.toInt()); fill(c, p, navy, 34f, 38f, 966f, 1484f, 24f)
            p.shader = LinearGradient(0f, 700f, 0f, 930f, intArrayOf(0x30000000, 0x18FFFFFF, 0x28000000), null, Shader.TileMode.CLAMP); p.color = Color.BLACK; c.drawRect(34f, 740f, 966f, 930f, p); p.shader = null
            // the sign: two yellow bars, a red line and a little ship
            fill(c, p, metal, 48f, 52f, 952f, 206f, 10f); fill(c, p, deep, 56f, 60f, 944f, 198f, 10f); fill(c, p, yellow, 66f, 68f, 934f, 104f, 8f); fill(c, p, yellow, 66f, 154f, 934f, 190f, 8f)
            p.color = red; c.drawRect(90f, 126f, 700f, 133f, p); p.color = 0xFFE8EAF2.toInt(); c.drawPath(poly(730f, 116f, 800f, 116f, 880f, 129f, 800f, 142f, 730f, 142f, 744f, 129f), p); p.color = red; c.drawPath(poly(746f, 124f, 806f, 124f, 834f, 129f, 806f, 134f, 746f, 134f), p)
            p.color = 0xFFB8C0E8.toInt(); for ((a, b) in listOf(130f to 114f, 220f to 146f, 340f to 113f, 460f to 145f, 590f to 114f, 680f to 146f, 910f to 114f)) c.drawCircle(a, b, 4f, p)
            // the sunken surround, ribbed above and ruled below
            fill(c, p, deep, 48f, 218f, 952f, 722f, 26f); s.color = 0xFF34336A.toInt(); s.strokeWidth = 4f; for (h in 0..1) for (i in 0 until 14) c.drawRect(90f + h * 420f + i * 28f, 228f, 114f + h * 420f + i * 28f, 252f, s)
            for (h in 0..1) { c.drawRect(90f + h * 420f, 676f, 482f + h * 420f, 712f, s); c.drawLine(90f + h * 420f, 694f, 482f + h * 420f, 694f, s) }
            fill(c, p, 0xFF0C0410.toInt(), tube.left - 10f, tube.top - 10f, tube.right + 10f, tube.bottom + 10f, 14f); rim(c, s, 0xFF4A1040.toInt(), 5f, tube.left - 10f, tube.top - 10f, tube.right + 10f, tube.bottom + 10f, 14f)
            // the metal panel
            fill(c, p, metal, 46f, 944f, 954f, 1470f, 14f); p.shader = LinearGradient(46f, 944f, 954f, 1470f, intArrayOf(0x40FFFFFF, 0x20000000, 0x40FFFFFF, 0x18000000), null, Shader.TileMode.CLAMP); p.color = Color.BLACK; c.drawRoundRect(46f, 944f, 954f, 1470f, 14f, 14f, p); p.shader = null
            rim(c, s, orange, 9f, 58f, 956f, 942f, 1458f, 14f); rim(c, s, ink, 5f, 72f, 970f, 366f, 1444f, 18f); rim(c, s, ink, 5f, 380f, 970f, 928f, 1444f, 18f)
            for ((x, y, w) in listOf(Triple(650f, 1188f, "SMART BOMB"), Triple(828f, 1188f, "INVISO"), Triple(472f, 1188f, "TURN"), Triple(516f, 1432f, "THRUST"), Triple(778f, 1432f, "FIRE"))) c.drawText(w, x, y, type(if (w.length > 6) 24f else 26f, ink))
        },
        // the strip of red film over the ground
        overlay = { c, p, _ -> p.color = 0xFFFF3A28.toInt(); p.xfermode = android.graphics.PorterDuffXfermode(android.graphics.PorterDuff.Mode.MULTIPLY); c.drawRect(tube.left + tube.width() * 0.055f, tube.top + tube.height() * 0.80f, tube.right, tube.bottom, p); p.xfermode = null; false },
    )
}
