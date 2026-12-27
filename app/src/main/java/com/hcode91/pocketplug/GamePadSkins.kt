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
import com.hcode91.pocketplug.HhSkin.Pad

/*
 * Controllers with the games inside that plug into a TV ([Skin.PAD_TV]), and pocket consoles held sideways. Drawn from
 * photos of the real ones, except the 140-game pocket console (dgun2561) and the colour of the 25-in-1 (dgun806). No makers' names or logos.
 */
internal fun gamePadSkin(id: String): HhSkin = when (id) {
    "dgun806" -> gripPad(0xFF4A4E58, 0xFF24262C, 0xFF6A6E78)
    "dgun851" -> gripPad(0xFF1C2C9C, 0xFF0E1650, 0xFFB4BCD4, keys = 0xFF3A50C8)
    "dgun853" -> gripPad(0xFF3E3F42, 0xFF1A1B1D, 0xFF2A2B2D)
    "dgun2959" -> gripPad(0xFF1D1F25, 0xFF0B0C0F, 0xFF55608C, side = 0xFF2A86D8, ball = 0xFF1E4C9A, gear = true)
    "dgun2869" -> microPad()
    "dgun2500" -> swingRemote()
    "dvnimbus" -> blackPocket()
    "dgun2561" -> sidePocket(0xFF1E2026, 0xFF08090C, 0xFF2A7CE0, round = 200f)
    "dgun2573" -> barPocket()
    "dgun2953" -> miniPocket()
    else -> bubblePocket()
}

private const val STICK = 4        // NES order: the pad's bits start at 0x10
private const val A = 0x01
private const val B = 0x02
private const val SELECT = 0x04
private const val START = 0x08

private fun round(x: Float, y: Float, r: Float, col: Int, bit: Int, face: String, size: Float, ink: Int = Color.WHITE) =
    Control(Kind.BUTTON, x, y, r, bw = 2 * r, bh = 2 * r, form = Form.PILL, color = col, bit = bit, face = face, faceSize = size, faceColor = ink)

private fun bar(x: Float, y: Float, w: Float, h: Float, col: Int, bit: Int, label: String, ink: Int) =
    Control(Kind.BUTTON, x, y, h / 2, bw = w, bh = h, form = Form.PILL, color = col, bit = bit, label = label, labelSize = 26f, labelColor = ink)

private fun shell(c: Canvas, p: Paint, s: Paint, o: Path, top: Float, bottom: Float, body: Int, edge: Int) {
    c.save(); c.translate(8f, 14f); p.color = 0x55000000; c.drawPath(o, p); c.restore()
    p.color = body; c.drawPath(o, p)
    p.color = Color.BLACK; p.shader = LinearGradient(0f, top, 0f, bottom, intArrayOf(0x34FFFFFF, 0x00FFFFFF, 0x30000000), null, Shader.TileMode.CLAMP); c.drawPath(o, p); p.shader = null
    s.color = edge; s.strokeWidth = 6f; c.drawPath(o, s)
}

/** The Plug 'N' Play pads: a stick over a direction disc on the left, two joined keys in the middle and a diamond of four
 *  buttons on the right (the two without letters repeat A and B). [gear]: the 220-game pad, with a cog on top and coloured buttons. */
private fun gripPad(body: Long, edge: Long, grip: Long, keys: Long = 0xFF17181B, side: Long = 0, ball: Long = 0xFF121316, gear: Boolean = false): HhSkin {
    val key = keys.toInt(); val black = 0xFF111215.toInt(); val txt = 0xFFD8DCE4.toInt()
    fun col(c: Long) = if (gear) c.toInt() else key
    return HhSkin(
        1000f, 900f, 0xFF0B0814.toInt(), screen = RectF(), bezel = 0, bezelPad = 0f, menu = PointF(500f, 225f),
        controls = listOf(
            round(890f, 330f, 58f, col(0xFF2F9E44), B, "B", 58f), round(815f, 465f, 58f, col(0xFFD2283C), A, "A", 58f),
            round(765f, 262f, 50f, col(0xFF2F62D0), B, "", 40f), round(692f, 392f, 50f, col(0xFFE4BE3C), A, "", 40f),
            Control(Kind.BUTTON, 438f, 480f, 36f, bw = 108f, bh = 72f, color = black, bit = SELECT, label = "SELECT", labelSize = 25f, labelColor = txt),
            Control(Kind.BUTTON, 562f, 480f, 36f, bw = 108f, bh = 72f, color = black, bit = START, label = "START", labelSize = 25f, labelColor = txt),
            Control(Kind.STICK, 172f, 262f, 104f, color = ball.toInt(), base = 0xFF0C0D10.toInt(), knob = 0.68f, stickShift = STICK),
            Control(Kind.STICK, 165f, 500f, 108f, color = black, base = 0xFF08090B.toInt(), pad = Pad.DISC, stickShift = STICK)),
        drawBody = { c, p, s ->
            p.color = 0xFF0A0A0C.toInt(); c.drawRect(476f, 0f, 524f, 60f, p)                    // the lead to the TV
            val o = Path().apply {
                moveTo(500f, 44f); cubicTo(620f, 44f, 690f, 80f, 760f, 120f); cubicTo(900f, 140f, 975f, 260f, 984f, 420f); cubicTo(990f, 560f, 975f, 720f, 950f, 850f)
                cubicTo(940f, 890f, 860f, 895f, 835f, 860f); cubicTo(780f, 790f, 740f, 680f, 690f, 610f); cubicTo(630f, 570f, 370f, 570f, 310f, 610f)
                cubicTo(260f, 680f, 220f, 790f, 165f, 860f); cubicTo(140f, 895f, 60f, 890f, 50f, 850f); cubicTo(25f, 720f, 10f, 560f, 16f, 420f)
                cubicTo(25f, 260f, 100f, 140f, 240f, 120f); cubicTo(310f, 80f, 380f, 44f, 500f, 44f); close()
            }
            shell(c, p, s, o, 44f, 890f, body.toInt(), edge.toInt())
            c.save(); c.clipPath(o)
            if (side != 0L) { p.color = side.toInt()
                c.drawPath(Path().apply { moveTo(0f, 560f); lineTo(24f, 560f); cubicTo(34f, 640f, 44f, 740f, 62f, 860f); lineTo(0f, 860f); close() }, p)
                c.drawPath(Path().apply { moveTo(1000f, 560f); lineTo(976f, 560f); cubicTo(966f, 640f, 956f, 740f, 938f, 860f); lineTo(1000f, 860f); close() }, p) }
            // the softer panels inside the grips
            p.color = grip.toInt()
            c.drawPath(Path().apply { moveTo(300f, 622f); cubicTo(250f, 640f, 150f, 740f, 120f, 850f); cubicTo(135f, 872f, 150f, 868f, 165f, 850f); cubicTo(215f, 780f, 255f, 690f, 300f, 622f); close() }, p)
            c.drawPath(Path().apply { moveTo(700f, 622f); cubicTo(750f, 640f, 850f, 740f, 880f, 850f); cubicTo(865f, 872f, 850f, 868f, 835f, 850f); cubicTo(785f, 780f, 745f, 690f, 700f, 622f); close() }, p)
            c.restore()
            p.color = 0x2A000000; c.drawCircle(172f, 262f, 126f, p); c.drawCircle(165f, 500f, 128f, p)
            if (gear) {
                p.color = 0xFF14151A.toInt(); c.drawCircle(500f, 225f, 142f, p)
                for (i in 0 until 8) { c.save(); c.rotate(i * 45f, 500f, 225f); c.drawRoundRect(472f, 62f, 528f, 110f, 8f, 8f, p); c.restore() }
                s.color = 0x30FFFFFF; s.strokeWidth = 4f; c.drawCircle(500f, 225f, 142f, s); p.color = 0x18FFFFFF; c.drawCircle(500f, 225f, 116f, p)
            } else {
                p.color = 0xFF0D0D10.toInt(); c.drawRoundRect(376f, 58f, 624f, 392f, 96f, 124f, p)
                s.color = 0x38FFFFFF; s.strokeWidth = 4f; c.drawRoundRect(376f, 58f, 624f, 392f, 96f, 124f, s)
                p.color = 0x1CFFFFFF; c.drawRoundRect(410f, 78f, 590f, 150f, 36f, 36f, p)
            }
            p.color = 0xFFF03028.toInt(); c.drawCircle(500f, 415f, 10f, p)
        },
    )
}

/** The little red TV pad: a clear red case in a black rim, a ball-top stick, small RESET and START buttons and two big red ones */
private fun microPad(): HhSkin {
    val red = 0xFFB8281C.toInt(); val rim = 0xFF0C0C0E.toInt(); val ink = 0xFFF4F0EC.toInt()
    return HhSkin(
        1000f, 560f, 0xFF0B0814.toInt(), screen = RectF(), bezel = 0, bezelPad = 0f, menu = PointF(500f, 120f),
        controls = listOf(
            round(850f, 190f, 78f, red, A, "A", 58f), round(668f, 345f, 78f, red, B, "B", 58f),
            Control(Kind.BUTTON, 480f, 268f, 32f, bw = 64f, bh = 64f, form = Form.PILL, color = red, label = "RESET", labelAbove = true, labelSize = 26f, labelColor = ink, reset = true),
            Control(Kind.BUTTON, 480f, 412f, 32f, bw = 64f, bh = 64f, form = Form.PILL, color = red, bit = START, label = "START", labelAbove = true, labelSize = 26f, labelColor = ink),
            Control(Kind.STICK, 220f, 280f, 124f, color = 0xFFC42A1E.toInt(), base = 0xFF101012.toInt(), knob = 0.72f, stickShift = STICK)),
        drawBody = { c, p, s ->
            val o = Path().apply { addRoundRect(14f, 14f, 986f, 540f, 66f, 66f, Path.Direction.CW) }
            shell(c, p, s, o, 14f, 540f, rim, 0xFF2A2A2E.toInt())
            p.color = 0xFFC8241E.toInt(); c.drawRoundRect(42f, 40f, 958f, 508f, 44f, 44f, p)
            p.color = Color.BLACK; p.shader = LinearGradient(0f, 40f, 0f, 508f, intArrayOf(0x38FFFFFF, 0x00FFFFFF, 0x38000000), null, Shader.TileMode.CLAMP); c.drawRoundRect(42f, 40f, 958f, 508f, 44f, 44f, p); p.shader = null
            p.color = rim; c.drawCircle(850f, 194f, 94f, p); c.drawCircle(668f, 349f, 94f, p); c.drawCircle(480f, 271f, 40f, p); c.drawCircle(480f, 415f, 40f, p)
        },
    )
}

/** The motion remote on its side: a white wand with a blue pad of four keys, two slanted grey keys and a blue and a grey
 *  button, and the wrist strap. A direction and A together is a swing that way. */
private fun swingRemote(): HhSkin {
    val white = 0xFFF2F3F5.toInt(); val edge = 0xFFB4B8C0.toInt(); val grey = 0xFF9A9CA0.toInt(); val ink = 0xFF50565F.toInt(); val blue = 0xFF1F5FA8.toInt()
    fun slant(x: Float, y: Float, bit: Int) = Control(Kind.BUTTON, x, y, 40f, bw = 104f, bh = 50f, form = Form.PILL, color = grey, bit = bit, tilt = -38f)
    return HhSkin(
        1000f, 520f, 0xFF0B0814.toInt(), screen = RectF(), bezel = 0, bezelPad = 0f, menu = PointF(500f, 90f),
        controls = listOf(
            slant(458f, 306f, SELECT), slant(578f, 214f, START),
            round(728f, 300f, 74f, blue, A, "A", 60f), round(890f, 196f, 62f, grey, B, "B", 50f),
            Control(Kind.STICK, 248f, 262f, 132f, color = blue, base = 0, pad = Pad.KEYS, stickShift = STICK)),
        drawBody = { c, p, s ->
            s.color = 0xFFC8CCD2.toInt(); s.strokeWidth = 13f; c.drawPath(Path().apply { moveTo(975f, 330f); cubicTo(1010f, 420f, 960f, 500f, 840f, 512f) }, s)
            val o = Path().apply { addRoundRect(14f, 40f, 986f, 478f, 44f, 44f, Path.Direction.CW) }
            shell(c, p, s, o, 40f, 478f, white, edge)
            s.color = 0x30000000; s.strokeWidth = 4f; c.drawLine(20f, 428f, 980f, 428f, s)
            p.color = 0xFFD02828.toInt(); c.drawCircle(64f, 120f, 11f, p); p.color = 0x50000000; c.drawCircle(64f, 160f, 5f, p)
            // the oval the two slanted keys sit in
            c.save(); c.rotate(-38f, 518f, 260f); s.color = 0x40000000; s.strokeWidth = 5f; c.drawRoundRect(378f, 214f, 658f, 306f, 46f, 46f, s); c.restore()
            val t = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = ink; textSize = 25f; textAlign = Paint.Align.CENTER; typeface = Typeface.DEFAULT_BOLD }
            c.drawText("SELECT", 458f, 408f, t); c.drawText("START", 578f, 150f, t)
        },
    )
}

/** The 220-game pocket console: a black face in a light grey frame, bars above and below the screen, a black cross and two
 *  red buttons in white squares */
private fun barPocket(): HhSkin {
    val frame = 0xFFD8D9DB.toInt(); val face = 0xFF17171A.toInt(); val red = 0xFFD2242C.toInt(); val white = 0xFFF0F0F0.toInt(); val grey = 0xFF55575C.toInt()
    return HhSkin(
        1640f, 900f, 0xFF0C0C10.toInt(), screen = RectF(452f, 160f, 1188f, 712f), bezel = 0xFF050506.toInt(), bezelPad = 14f, menu = PointF(820f, 92f), landscape = true,
        controls = listOf(
            round(1430f, 412f, 82f, red, A, "A", 80f), round(1430f, 638f, 82f, red, B, "B", 80f),
            Control(Kind.BUTTON, 1318f, 190f, 26f, bw = 120f, bh = 52f, form = Form.PILL, color = grey, label = "RESET", labelAbove = true, labelSize = 32f, labelColor = red, reset = true),
            Control(Kind.BUTTON, 1510f, 190f, 26f, bw = 120f, bh = 52f, form = Form.PILL, color = grey, bit = START, label = "START", labelAbove = true, labelSize = 32f, labelColor = red),
            Control(Kind.STICK, 232f, 430f, 142f, color = 0xFF34363A.toInt(), base = frame, pad = Pad.CROSS, stickShift = STICK)),
        drawBody = { c, p, s ->
            p.color = 0xFF4A4C50.toInt(); c.drawRoundRect(1250f, 4f, 1350f, 40f, 14f, 14f, p); c.drawRoundRect(1390f, 4f, 1490f, 40f, 14f, 14f, p)
            p.color = red; c.drawRoundRect(150f, 6f, 210f, 40f, 10f, 10f, p)
            val o = Path().apply { addRoundRect(14f, 20f, 1626f, 880f, 130f, 130f, Path.Direction.CW) }
            shell(c, p, s, o, 20f, 880f, frame, 0xFF9A9CA0.toInt())
            p.color = face; c.drawRoundRect(40f, 46f, 1600f, 854f, 106f, 106f, p)
            p.color = 0xFF85878B.toInt(); c.drawRect(438f, 62f, 1202f, 126f, p); c.drawRect(438f, 746f, 1202f, 778f, p); c.drawRect(438f, 794f, 1202f, 826f, p)
            p.color = white; c.drawRoundRect(1322f, 304f, 1538f, 520f, 26f, 26f, p); c.drawRoundRect(1322f, 530f, 1538f, 746f, 26f, 26f, p)
            s.color = red; s.strokeWidth = 7f; c.drawArc(RectF(206f, 138f, 258f, 190f), -60f, 300f, false, s); c.drawLine(232f, 130f, 232f, 162f, s)
            p.color = 0xFF30D860.toInt(); c.drawCircle(232f, 226f, 5f, p)
            p.color = 0xFF3A3B40.toInt(); for (i in 0 until 9) for (j in 0 until 5) c.drawCircle(144f + i * 22f, 690f + j * 20f, 5f, p)
        },
    )
}

/** The 160-game mini: a palm-sized upright console, a grey face with a black surround and a thin red line round the screen,
 *  a red cross, a white A and a red B. START and SOUND are drawn as two small keys. */
private fun miniPocket(): HhSkin {
    val red = 0xFFD8303A.toInt(); val white = 0xFFF2F2F2.toInt(); val black = 0xFF101012.toInt(); val txt = 0xFFD0D2D6.toInt()
    fun pill(x: Float, bit: Int, label: String) = Control(Kind.BUTTON, x, 1490f, 28f, bw = 140f, bh = 52f, form = Form.PILL, color = 0xFF2A2B2F.toInt(), bit = bit, label = label, labelSize = 28f, labelColor = txt)
    return HhSkin(
        1000f, 1640f, 0xFF0B0814.toInt(), screen = RectF(120f, 176f, 880f, 746f), bezel = 0xFF050506.toInt(), bezelPad = 12f, menu = PointF(500f, 96f),
        controls = listOf(
            Control(Kind.BUTTON, 770f, 1030f, 92f, bw = 184f, bh = 184f, form = Form.PILL, color = white, bit = 0x10, face = "A", faceSize = 92f, faceColor = red),
            Control(Kind.BUTTON, 770f, 1262f, 92f, bw = 184f, bh = 184f, form = Form.PILL, color = red, bit = 0x20, face = "B", faceSize = 92f),
            pill(500f, 0x80, "SOUND"), pill(700f, 0x40, "START"),
            Control(Kind.STICK, 280f, 1110f, 156f, color = red, base = 0xFF2C2D31.toInt(), pad = Pad.CROSS)),
        drawBody = { c, p, s ->
            val o = Path().apply { addRoundRect(20f, 16f, 980f, 1620f, 120f, 120f, Path.Direction.CW) }
            shell(c, p, s, o, 16f, 1620f, 0xFFC4C6CA.toInt(), 0xFF8A8C92.toInt())
            p.color = black; c.drawRoundRect(42f, 38f, 958f, 1598f, 102f, 102f, p)
            p.color = 0xFF5E6066.toInt(); c.drawRoundRect(64f, 866f, 936f, 1576f, 84f, 84f, p); c.drawRect(64f, 866f, 936f, 1000f, p)
            s.color = red; s.strokeWidth = 7f
            c.drawPath(Path().apply { moveTo(330f, 132f); lineTo(106f, 132f); quadTo(80f, 132f, 80f, 158f); lineTo(80f, 772f); quadTo(80f, 804f, 112f, 804f); lineTo(330f, 804f) }, s)
            c.drawPath(Path().apply { moveTo(670f, 132f); lineTo(894f, 132f); quadTo(920f, 132f, 920f, 158f); lineTo(920f, 772f); quadTo(920f, 804f, 888f, 804f); lineTo(670f, 804f) }, s)
            p.color = red; for (i in 0 until 8) c.drawRect(388f + i * 29f, 796f, 406f + i * 29f, 812f, p)
            p.color = 0xFF1A1B1E.toInt(); for (i in 0 until 6) for (j in 0 until 5) c.drawCircle(150f + i * 34f, 1410f + j * 30f, 9f, p)
        },
    )
}

/** The Denver pocket console: a glossy white bubble with a waist, four black wedges round a hub, two small keys at the top
 *  and two round buttons on the right */
private fun bubblePocket(): HhSkin {
    val white = 0xFFF2F2F2.toInt(); val edge = 0xFFB8BABE.toInt(); val key = 0xFF26272B.toInt(); val ink = 0xFF6A6D73.toInt()
    fun small(x: Float, bit: Int, label: String) = Control(Kind.BUTTON, x, 190f, 36f, bw = 72f, bh = 72f, form = Form.PILL, color = key, bit = bit, label = label, labelSize = 27f, labelColor = ink)
    return HhSkin(
        1640f, 860f, 0xFF0C0C10.toInt(), screen = RectF(452f, 130f, 1188f, 682f), bezel = 0xFF1A1B1E.toInt(), bezelPad = 8f, menu = PointF(820f, 752f), landscape = true,
        controls = listOf(
            round(1500f, 392f, 72f, key, B, "B", 56f), round(1372f, 566f, 82f, key, A, "A", 64f),
            small(330f, SELECT, "SELECT"), small(1310f, START, "START"),
            Control(Kind.STICK, 232f, 470f, 156f, color = key, base = 0, pad = Pad.WEDGES, stickShift = STICK)),
        drawBody = { c, p, s ->
            val o = Path().apply {
                moveTo(820f, 34f); cubicTo(1000f, 34f, 1160f, 40f, 1290f, 56f); cubicTo(1500f, 80f, 1622f, 240f, 1622f, 440f); cubicTo(1622f, 660f, 1520f, 836f, 1360f, 836f)
                cubicTo(1250f, 836f, 1060f, 800f, 820f, 800f); cubicTo(580f, 800f, 390f, 836f, 280f, 836f); cubicTo(120f, 836f, 18f, 660f, 18f, 440f)
                cubicTo(18f, 240f, 140f, 80f, 350f, 56f); cubicTo(480f, 40f, 640f, 34f, 820f, 34f); close()
            }
            shell(c, p, s, o, 34f, 836f, white, edge)
            s.color = 0x30000000; s.strokeWidth = 5f; c.drawRoundRect(412f, 70f, 1228f, 786f, 70f, 70f, s)
            p.color = 0x0C000000; c.drawRoundRect(412f, 70f, 1228f, 786f, 70f, 70f, p)
        },
    )
}

/** Pocket consoles held sideways: the pad, a colour screen, and four buttons of which two repeat */
private fun sidePocket(body: Long, edge: Long, accent: Long, round: Float): HhSkin {
    val b = body.toInt(); val acc = accent.toInt(); val light = Color.luminance(b) > 0.5f
    val key = if (light) 0xFF3A3E46.toInt() else 0xFF3C3F48.toInt(); val txt = if (light) 0xFF3A3E46.toInt() else 0xFFC8CCD4.toInt()
    return HhSkin(
        1640f, 860f, 0xFF0C0C10.toInt(), screen = RectF(452f, 130f, 1188f, 682f), bezel = 0xFF050506.toInt(), bezelPad = 30f, menu = PointF(820f, 772f), landscape = true,
        controls = listOf(
            Control(Kind.STICK, 226f, 380f, 130f, color = key, base = 0xFF14151A.toInt(), arrows = true, stickShift = STICK),
            round(1516f, 380f, 60f, acc, A, "A", 52f), round(1408f, 488f, 60f, acc, B, "B", 52f),
            round(1408f, 272f, 52f, key, A, "A", 42f), round(1300f, 380f, 52f, key, B, "B", 42f),
            bar(226f, 660f, 160f, 52f, key, SELECT, "SELECT", txt), bar(1408f, 660f, 160f, 52f, key, START, "START", txt)),
        drawBody = { c, p, s ->
            val o = Path().apply { addRoundRect(26f, 36f, 1614f, 822f, round, round, Path.Direction.CW) }
            shell(c, p, s, o, 36f, 822f, b, edge.toInt())
            if (light) { p.color = 0xFF2A2D34.toInt(); c.drawCircle(226f, 380f, 180f, p) }
            s.color = acc; s.strokeWidth = 8f
            c.drawPath(Path().apply { moveTo(400f, 60f); cubicTo(360f, 250f, 360f, 600f, 400f, 798f) }, s); c.drawPath(Path().apply { moveTo(1240f, 60f); cubicTo(1280f, 250f, 1280f, 600f, 1240f, 798f) }, s)
            p.color = 0xFF08080A.toInt(); c.drawRoundRect(412f, 84f, 1228f, 724f, 26f, 26f, p)
            p.color = 0x55000000; for (i in 0 until 5) { c.drawCircle(176f + i * 26f, 140f, 7f, p); c.drawCircle(1356f + i * 26f, 140f, 7f, p) }
            p.color = 0xFF30D860.toInt(); c.drawCircle(1180f, 772f, 8f, p)
        },
    )
}

/** The Nimbus, from a photo: a black shell with silver shoulders, both key groups on silver discs, three small keys under the screen. */
private fun blackPocket(): HhSkin {
    val grey = 0xFF7C7E82.toInt(); val silver = 0xFFD4D6DA.toInt(); val ink = 0xFF2A2B2E.toInt(); val pale = 0xFFB4B6BC.toInt()
    fun small(x: Float, bit: Int, n: String) = bar(x, 740f, 130f, 50f, grey, bit, n, pale)
    return HhSkin(
        1760f, 860f, 0xFF1C1C20.toInt(), screen = RectF(540f, 170f, 1220f, 640f), bezel = 0xFF050506.toInt(), bezelPad = 14f, menu = PointF(880f, 762f), landscape = true,
        controls = listOf(
            Control(Kind.STICK, 240f, 420f, 132f, color = grey, base = 0, pad = HhSkin.Pad.KEYS, stickShift = STICK),
            round(1520f, 534f, 58f, grey, A, "A", 54f, ink), round(1634f, 420f, 58f, grey, B, "B", 54f, ink),
            round(1520f, 306f, 58f, grey, A, "A", 42f, ink), round(1406f, 420f, 58f, grey, B, "B", 42f, ink),
            small(620f, SELECT, "SELECT"), small(1140f, START, "START")),
        drawBody = { c, p, s ->
            val back = Path().apply { addRoundRect(120f, 40f, 1640f, 800f, 90f, 90f, Path.Direction.CW) }
            p.color = silver; c.drawPath(back, p); s.color = 0xFF8A8D94.toInt(); s.strokeWidth = 5f; c.drawPath(back, s)
            val o = Path().apply { moveTo(300f, 92f); lineTo(1460f, 92f); cubicTo(1640f, 100f, 1736f, 220f, 1736f, 420f); cubicTo(1736f, 640f, 1640f, 790f, 1500f, 806f); lineTo(260f, 806f); cubicTo(120f, 790f, 24f, 640f, 24f, 420f); cubicTo(24f, 220f, 120f, 100f, 300f, 92f); close() }
            shell(c, p, s, o, 92f, 806f, 0xFF17171A.toInt(), 0xFF050506.toInt())
            p.color = 0xFF08080A.toInt(); c.drawRoundRect(486f, 128f, 1274f, 692f, 18f, 18f, p)
            for (i in 0 until 44) for (r in 0 until 2) c.drawCircle(500f + i * 17.6f, 104f + r * 12f, 3.4f, p)
            p.color = silver; c.drawCircle(240f, 420f, 176f, p); c.drawPath(Path().apply { addRoundRect(1388f, 288f, 1652f, 552f, 90f, 90f, Path.Direction.CW); addCircle(1520f, 306f, 76f, Path.Direction.CW); addCircle(1520f, 534f, 76f, Path.Direction.CW); addCircle(1634f, 420f, 76f, Path.Direction.CW); addCircle(1406f, 420f, 76f, Path.Direction.CW) }, p)
        },
    )
}
