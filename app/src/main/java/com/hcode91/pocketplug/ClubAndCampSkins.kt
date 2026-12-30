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
 * A golf club and a row of bars for the TV, a pet behind a row of small doors, a pocket console, a finger dance mat and two games of
 * 1980 / 81. PocketPlug's own drawings without photos of the real units: the keys, what they are called and where the lamps are
 * follow the games themselves and MAME's notes. No makers' names, game logos or characters.
 */
internal fun clubAndCampSkin(id: String): HhSkin? = when (id) {
    "poemgolf" -> golfClub()
    "marimba" -> fiveBars()
    "flufflav" -> smallDoors()
    "fcpocket" -> switchPocket()
    "fingerd" -> fingerMat()
    "flash" -> eightWedges()
    "fingbowl" -> fingerTrack()
    else -> null
}

private const val DARK = 0xFF0B0814.toInt()
private const val LIT = 0xFFFF2E24.toInt()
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

/** The golf game: its base with the sensor under a strip of turf, over which a finger swings the club, and four keys. */
private fun golfClub(): HhSkin {
    val white = 0xFFF1F3F2.toInt(); val edge = 0xFFA6ACAA.toInt(); val green = 0xFF2E9A48.toInt(); val ink = 0xFF3A4640.toInt()
    return HhSkin(
        1000f, 1180f, DARK, screen = RectF(), bezel = 0, bezelPad = 0f, menu = PointF(500f, 1118f),
        controls = listOf(
            Control(Kind.BUTTON, 500f, 370f, 300f, bw = 860f, bh = 620f, form = Form.SOFT, clear = true, ball = 0),
            disc(190f, 850f, 78f, green, 0x400, "▲", 52f), disc(190f, 1030f, 78f, green, 0x800, "▼", 52f),
            disc(660f, 940f, 92f, 0xFF3A72D0.toInt(), 0x10000, "✕", 70f), disc(860f, 900f, 92f, 0xFFE0442E.toInt(), 0x8000, "◯", 64f)),
        drawBody = { c, p, s ->
            shell(c, p, s, box(20f, 20f, 980f, 1160f, 80f), 20f, 1160f, white, edge)
            // the turf, the sensor's three windows and the ball's place
            val t = box(70f, 60f, 930f, 680f, 40f); p.color = 0xFF2F8A3C.toInt(); c.drawPath(t, p)
            c.save(); c.clipPath(t); for (i in 0 until 9) { p.color = if (i % 2 == 0) 0x18FFFFFF else 0x10000000; c.drawRect(70f, 60f + i * 70f, 930f, 130f + i * 70f, p) }; c.restore()
            p.color = 0xFF16201A.toInt(); c.drawRoundRect(360f, 300f, 640f, 400f, 20f, 20f, p); p.color = 0xFF5A1418.toInt(); for (x in listOf(420f, 500f, 580f)) c.drawCircle(x, 350f, 20f, p)
            p.color = Color.WHITE; c.drawCircle(500f, 240f, 34f, p); p.color = 0x22000000; for (i in 0 until 6) c.drawCircle(484f + i % 3 * 16f, 230f + i / 3 * 18f, 4f, p)
            s.color = 0xC0FFFFFF.toInt(); s.strokeWidth = 8f; c.drawLine(500f, 620f, 500f, 470f, s); c.drawLine(500f, 440f, 464f, 490f, s); c.drawLine(500f, 440f, 536f, 490f, s)
            c.drawText("SWIPE UP TO SWING", 500f, 660f, type(30f)); c.drawText("OK", 860f, 1034f, type(30f, ink)); c.drawText("BACK / MAP", 660f, 1074f, type(30f, ink))
        },
    )
}

/** The bar instrument: five bars, the outer ones longer, struck with the fingers. */
private fun fiveBars(): HhSkin {
    val wood = 0xFFB4713A.toInt(); val edge = 0xFF6A3C18.toInt()
    val cols = longArrayOf(0xFFF4F2EA, 0xFFF4C81E, 0xFFE03A34, 0xFF2F78D8, 0xFF35A850); val bits = intArrayOf(0x02, 0x04, 0x08, 0x10, 0x200)
    return HhSkin(
        1200f, 1000f, DARK, screen = RectF(), bezel = 0, bezelPad = 0f, menu = PointF(600f, 60f),
        controls = List(5) { i -> val h = 640f - 50f * i
            Control(Kind.BUTTON, 172f + i * 214f, 500f, 100f, bw = 188f, bh = h, form = Form.SOFT, color = cols[i].toInt(), base = 0xFF2A1A0E.toInt(), bit = bits[i], face = if (i == 2) "OK" else "", faceSize = 50f) },
        drawBody = { c, p, s ->
            shell(c, p, s, poly(20f, 110f, 1180f, 180f, 1180f, 860f, 20f, 930f), 110f, 930f, wood, edge)
            // the two rails the bars lie on
            p.color = 0xFF3A2010.toInt(); c.drawPath(poly(40f, 236f, 1160f, 300f, 1160f, 340f, 40f, 276f), p); c.drawPath(poly(40f, 764f, 1160f, 700f, 1160f, 660f, 40f, 724f), p)
        },
    )
}

/** The pet behind the row of small doors: a lavender cabin with a roof, its picture where the door's window is. */
private fun smallDoors(): HhSkin {
    val lav = 0xFFC9B4EE.toInt(); val deep = 0xFF8468B8.toInt(); val cream = 0xFFFFF6E4.toInt(); val pink = 0xFFF6A8C8.toInt(); val mint = 0xFF8ED8C0.toInt(); val ink = 0xFF5A4488.toInt()
    fun k(x: Float, y: Float, bit: Int, col: Int, face: String, n: String) = Control(Kind.BUTTON, x, y, 72f, bw = 144f, bh = 144f, form = Form.PILL, color = col, base = deep, bit = bit, face = face, faceSize = 46f, faceColor = ink, label = n, labelSize = 30f, labelColor = ink)
    return HhSkin(
        1000f, 1560f, 0xFF1C1430.toInt(), screen = RectF(220f, 330f, 780f, 890f), bezel = 0xFF3A2A58.toInt(), bezelPad = 26f, menu = PointF(500f, 1494f),
        controls = listOf(
            k(180f, 1080f, 1, pink, "◀", "LEFT / FLUSH"), k(820f, 1080f, 2, pink, "▶", "RIGHT"), k(390f, 1240f, 8, cream, "↩", "BACK"), k(610f, 1240f, 4, mint, "OK", "CHOOSE"),
            Control(Kind.BUTTON, 860f, 700f, 52f, bw = 104f, bh = 104f, form = Form.PILL, color = cream, base = deep, bit = 0x10, face = "♪", faceSize = 60f, faceColor = ink, label = "CALL", labelSize = 28f, labelColor = ink)),
        drawBody = { c, p, s ->
            shell(c, p, s, box(60f, 220f, 940f, 1430f, 90f), 220f, 1430f, lav, deep)
            // the roof of tufts, with a chimney of cloud
            val roof = Path().apply { moveTo(20f, 270f); for (i in 0 until 8) { val x = 20f + i * 120f; cubicTo(x, 330f, x + 120f, 330f, x + 120f, 270f) }; lineTo(800f, 60f); cubicTo(640f, 10f, 360f, 10f, 200f, 60f); close() }
            shell(c, p, s, roof, 20f, 330f, cream, 0xFFD8C8A4.toInt())
            p.color = pink; c.drawPath(Path().apply { moveTo(500f, 196f); cubicTo(420f, 140f, 440f, 80f, 500f, 116f); cubicTo(560f, 80f, 580f, 140f, 500f, 196f) }, p)
            // the door frame's hinges and planks below
            p.color = deep; for (y in listOf(400f, 780f)) c.drawRoundRect(120f, y, 186f, y + 40f, 12f, 12f, p)
            s.color = 0x40684C9C; s.strokeWidth = 5f; for (i in 1..4) c.drawLine(60f + i * 176f, 940f, 60f + i * 176f, 1424f, s)
            p.color = 0xE0FFF6E4.toInt(); c.drawRoundRect(84f, 960f, 916f, 1376f, 60f, 60f, p)
        },
    )
}

/** The pocket console with two memories: a blue and white slab, the switch between them on its edge. */
private fun switchPocket(): HhSkin {
    val body = 0xFFECEFF3.toInt(); val blue = 0xFF2458B8.toInt(); val ink = 0xFF2A3A58.toInt(); val red = 0xFFD8322A.toInt()
    fun bar(x: Float, bit: Int) = Control(Kind.BUTTON, x, 706f, 28f, bw = 124f, bh = 50f, form = Form.PILL, color = 0xFF6A7486.toInt(), bit = bit)
    return HhSkin(
        1720f, 800f, 0xFF0C0C10.toInt(), screen = RectF(480f, 90f, 1240f, 630f), bezel = 0xFF050506.toInt(), bezelPad = 24f, menu = PointF(860f, 744f), landscape = true,
        controls = listOf(
            Control(Kind.STICK, 236f, 330f, 150f, color = blue, base = 0, pad = Pad.CROSS, stickShift = STICK),
            disc(1590f, 270f, 74f, red, 1, "A", 60f), disc(1400f, 390f, 74f, red, 2, "B", 60f), bar(640f, 4), bar(1080f, 8),
            Control(Kind.SWITCH, 236f, 640f, 30f, color = red, option = 0, positions = listOf("472", "128"), label = "GAMES", labelAbove = true, labelSize = 26f, labelColor = ink),
            Control(Kind.BUTTON, 1500f, 640f, 30f, bw = 60f, bh = 60f, form = Form.PILL, color = 0xFF6A7486.toInt(), reset = true, label = "RESET", labelSize = 24f, labelColor = ink)),
        drawBody = { c, p, s ->
            shell(c, p, s, box(18f, 16f, 1702f, 784f, 150f), 16f, 784f, body, 0xFF8C96A8.toInt())
            p.color = blue; c.drawRoundRect(432f, 42f, 1288f, 674f, 40f, 40f, p)
            c.drawText("SELECT", 640f, 768f, type(24f, ink)); c.drawText("START", 1080f, 768f, type(24f, ink))
        },
    )
}

/** The finger dance mat: a small stage with its screen, and five pads for the fingertips below. */
private fun fingerMat(): HhSkin {
    val body = 0xFF1A1C24.toInt(); val edge = 0xFF4A5066.toInt(); val blue = 0xFF28A8E0.toInt(); val pink = 0xFFE03AA8.toInt(); val red = 0xFFE8342C.toInt()
    fun pad(x: Float, y: Float, col: Int, bit: Int, f: Form) = Control(Kind.BUTTON, x, y, 118f, bw = 236f, bh = 236f, form = f, color = col, base = 0xFF0A0B10.toInt(), bit = bit)
    return HhSkin(
        1000f, 1860f, 0xFF08080C.toInt(), screen = RectF(130f, 130f, 870f, 824f), bezel = 0xFF050506.toInt(), bezelPad = 26f, menu = PointF(500f, 1790f),
        controls = listOf(
            pad(220f, 1170f, pink, 0x10, Form.ARROW_UL), pad(780f, 1170f, pink, 0x80, Form.ARROW_UR), pad(220f, 1590f, blue, 0x40, Form.ARROW_DL), pad(780f, 1590f, blue, 0x20, Form.ARROW_DR),
            disc(500f, 1380f, 122f, red, 1, "◎", 130f)),
        drawBody = { c, p, s ->
            shell(c, p, s, box(24f, 24f, 976f, 1840f, 80f), 24f, 1840f, body, edge)
            for ((i, col) in listOf(pink, blue).withIndex()) { s.color = col; s.strokeWidth = 8f; c.drawRoundRect(60f + i * 14f, 60f + i * 14f, 940f - i * 14f, 894f - i * 14f, 50f, 50f, s) }
            s.color = edge; s.strokeWidth = 5f; c.drawRoundRect(70f, 1020f, 930f, 1740f, 50f, 50f, s)
            for ((x, y) in listOf(220f to 1170f, 780f to 1170f, 220f to 1590f, 780f to 1590f)) { p.color = 0xFF242838.toInt(); c.drawRoundRect(x - 136f, y - 136f, x + 136f, y + 136f, 26f, 26f, p) }
        },
    )
}

/** The round game of 1980: eight coloured keys round a ring of lamps, and two digits in the middle. */
private fun eightWedges(): HhSkin {
    val body = 0xFF1C1C20.toInt(); val white = 0xFFE8E4DA.toInt()
    val cols = longArrayOf(0xFFB81838, 0xFF58B8E8, 0xFFE0A050, 0xFF38A048, 0xFFE85828, 0xFF2438A0, 0xFFF0D020, 0xFF145828)
    fun at(i: Int, r: Float): Pair<Float, Float> { val a = Math.toRadians(i * 45.0 - 90.0); return (500f + r * Math.cos(a).toFloat()) to (520f + r * Math.sin(a).toFloat()) }
    return HhSkin(
        1000f, 1180f, 0xFF15110E.toInt(), screen = RectF(), bezel = 0, bezelPad = 0f, menu = PointF(500f, 1110f),
        controls = List(8) { i -> val (x, y) = at(i, 340f)
            Control(Kind.BUTTON, x, y, 112f, bw = 224f, bh = 190f, form = Form.SOFT, tilt = i * 45f - if (i in 3..5) 180f else 0f, color = cols[i].toInt(), base = 0xFF0A0A0C.toInt(), bit = 1 shl i, face = when (i) { 3 -> "PLAYERS"; 4 -> "START"; 5 -> "GAME"; else -> "" }, faceSize = 34f) },
        leds = List(8) { i -> val (x, y) = at(i, 196f); Led(LedKind.ROUND, i / 4, 7 + i % 4, x, y, 16f, LIT) } + listOf(Led(LedKind.DIGIT, 1, 0, 460f, 520f, 110f, LIT), Led(LedKind.DIGIT, 0, 0, 540f, 520f, 110f, LIT)),
        drawBody = { c, p, s ->
            shell(c, p, s, Path().apply { addCircle(500f, 520f, 490f, Path.Direction.CW) }, 30f, 1010f, body, 0xFF4A4A52.toInt())
            s.color = white; s.strokeWidth = 5f; c.drawCircle(500f, 520f, 230f, s); c.drawCircle(500f, 520f, 462f, s)
            p.color = 0xFF2A0808.toInt(); for (i in 0 until 8) { val (x, y) = at(i, 196f); c.drawCircle(x, y, 20f, p) }; c.drawRoundRect(400f, 440f, 600f, 600f, 18f, 18f, p)
        },
    )
}

/** The finger athletics game: sixteen numbered pads round a running track, the three digits and what the pads do in the middle. */
private fun fingerTrack(): HhSkin {
    val body = 0xFF1F4E9A.toInt(); val white = 0xFFF2F0E8.toInt(); val clay = 0xFFC2562E.toInt(); val grass = 0xFF2E7E3A.toInt()
    // pads 1 to 16 run round the track the way the numbers count, from the starting line at the bottom right
    val xs = floatArrayOf(700f, 540f, 380f, 220f, 110f, 110f, 110f, 220f, 380f, 540f, 700f, 860f, 1010f, 1090f, 1090f, 1010f).map { it + 100f }
    val ys = floatArrayOf(800f, 800f, 800f, 770f, 640f, 490f, 340f, 200f, 170f, 170f, 170f, 170f, 230f, 390f, 580f, 740f)
    val does = "START LINE,START EVENT,PRACTICE,,HURDLES CLEAR,1 DOWN,2 DOWN,3 DOWN / MISS,,POLE VAULT,LAST SCORE,TOTAL,RECORD,SKIP EVENT,SKILL,PLAYER".split(',')
    return HhSkin(
        1400f, 1000f, 0xFF0C0F14.toInt(), screen = RectF(), bezel = 0, bezelPad = 0f, menu = PointF(1310f, 62f), landscape = true,
        controls = List(16) { i -> Control(Kind.BUTTON, xs[i], ys[i], 58f, bw = 116f, bh = 116f, form = Form.PILL, color = white, base = 0xFF7A2A10.toInt(), bit = 1 shl i, face = "${i + 1}", faceSize = 48f, faceColor = 0xFF20242C.toInt()) },
        leds = List(3) { Led(LedKind.DIGIT, it, 0, 520f + it * 180f, 420f, 120f, LIT) },
        drawBody = { c, p, s ->
            shell(c, p, s, box(16f, 16f, 1384f, 984f, 80f), 16f, 984f, body, 0xFF0E2A5A.toInt())
            p.color = clay; c.drawRoundRect(110f, 70f, 1290f, 900f, 330f, 330f, p); s.color = white; s.strokeWidth = 4f; c.drawRoundRect(110f, 70f, 1290f, 900f, 330f, 330f, s)
            p.color = grass; c.drawRoundRect(310f, 268f, 1090f, 700f, 190f, 190f, p); s.color = white; c.drawRoundRect(310f, 268f, 1090f, 700f, 190f, 190f, s)
            p.color = 0xFF14080A.toInt(); c.drawRoundRect(430f, 340f, 970f, 500f, 18f, 18f, p)
            for ((i, n) in listOf("EVENT", "SCORE", "PLAYER").withIndex()) c.drawText(n, 520f + i * 180f, 326f, type(24f, white))
            val ev = listOf("MILE RUN", "HURDLES", "RELAYS", "DISCUS", "WALKING RACE", "HOP SKIP JUMP", "POLE VAULT", "LONG JUMP")
            for ((i, n) in ev.withIndex()) c.drawText("${i + 1} $n", if (i < 4) 560f else 840f, 552f + i % 4 * 34f, type(25f, white))
            for ((i, n) in does.withIndex()) if (n.isNotEmpty()) c.drawText(n, xs[i], ys[i] + 82f, type(20f, white))
        },
    )
}
