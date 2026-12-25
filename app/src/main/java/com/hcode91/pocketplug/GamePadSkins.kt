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

/*
 * Controllers with the games inside that plug into a TV ([Skin.PAD_TV]), and pocket consoles held sideways. Drawn from
 * their descriptions, not from photos yet. No makers' names or logos.
 */
internal fun gamePadSkin(id: String): HhSkin = when (id) {
    "dgun806" -> gripPad(0xFF3A3D48, 0xFF1C1E26, 0xFF2A6CD0)
    "dgun851" -> gripPad(0xFF7A828E, 0xFF4A505A, 0xFFC82A2A)
    "dgun853" -> gripPad(0xFF26282E, 0xFF0C0D10, 0xFFC87A1E)
    "dgun2869" -> brickPad(0xFFD6D4CE, 0xFF9A978E, 0xFF2A2B30, 0xFFC0202A)
    "dgun2959" -> brickPad(0xFF2C2D32, 0xFF101114, 0xFF8C9098, 0xFFD0202A)
    "dgun2500" -> swingRemote()
    "dgun2561" -> sidePocket(0xFF1E2026, 0xFF08090C, 0xFF2A7CE0, round = 200f)
    "dgun2573" -> sidePocket(0xFF24252A, 0xFF0A0A0C, 0xFFD0202A, round = 120f)
    else -> sidePocket(0xFFF0F0EE, 0xFFB4B6BA, 0xFF2A9CC8, round = 90f)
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

/** dreamGEAR's Plug 'N' Play pads: two grips, the pad on the left, four buttons on the right (two of them repeat) */
private fun gripPad(body: Long, edge: Long, accent: Long): HhSkin {
    val acc = accent.toInt(); val key = 0xFF17181C.toInt(); val txt = 0xFFD8DCE4.toInt()
    return HhSkin(
        1000f, 720f, 0xFF0B0814.toInt(), screen = RectF(), bezel = 0, bezelPad = 0f, menu = PointF(500f, 130f),
        controls = listOf(
            Control(Kind.STICK, 235f, 285f, 118f, color = key, base = 0xFF0B0C0F.toInt(), arrows = true, stickShift = STICK),
            round(870f, 285f, 58f, acc, A, "A", 54f), round(765f, 385f, 58f, acc, B, "B", 54f),
            round(765f, 185f, 50f, key, A, "A", 42f, txt), round(660f, 285f, 50f, key, B, "B", 42f, txt),
            bar(497f, 210f, 104f, 46f, key, SELECT, "SELECT", txt), bar(497f, 310f, 104f, 46f, key, START, "START", txt)),
        drawBody = { c, p, s ->
            val o = Path().apply {
                moveTo(170f, 70f); lineTo(830f, 70f); cubicTo(960f, 80f, 990f, 260f, 988f, 400f); cubicTo(990f, 560f, 960f, 700f, 880f, 700f)
                cubicTo(800f, 700f, 760f, 560f, 690f, 510f); cubicTo(620f, 480f, 380f, 480f, 310f, 510f); cubicTo(240f, 560f, 200f, 700f, 120f, 700f)
                cubicTo(40f, 700f, 10f, 560f, 12f, 400f); cubicTo(10f, 260f, 40f, 80f, 170f, 70f); close()
            }
            shell(c, p, s, o, 70f, 700f, body.toInt(), edge.toInt())
            p.color = 0x30000000; c.drawCircle(235f, 285f, 172f, p); c.drawCircle(765f, 285f, 178f, p)
            s.color = acc; s.strokeWidth = 6f; c.drawCircle(235f, 285f, 172f, s); c.drawCircle(765f, 285f, 178f, s)
            p.color = 0xFF0A0A0C.toInt(); c.drawRect(470f, 20f, 530f, 72f, p)                    // the lead to the TV
            p.color = 0xFFE02020.toInt(); c.drawCircle(497f, 400f, 9f, p)
        },
    )
}

/** My Arcade's small rectangular pads with the games inside */
private fun brickPad(body: Long, edge: Long, panel: Long, accent: Long): HhSkin {
    val acc = accent.toInt(); val pan = panel.toInt(); val key = 0xFF16171A.toInt()
    val onPanel = if (Color.luminance(pan) > 0.2f) 0xFF16171A.toInt() else 0xFFE4E6EA.toInt()
    return HhSkin(
        1000f, 560f, 0xFF0B0814.toInt(), screen = RectF(), bezel = 0, bezelPad = 0f, menu = PointF(500f, 125f),
        controls = listOf(
            Control(Kind.STICK, 215f, 320f, 118f, color = key, base = 0xFF08090B.toInt(), arrows = true, stickShift = STICK),
            bar(430f, 345f, 104f, 48f, key, SELECT, "SELECT", onPanel), bar(560f, 345f, 104f, 48f, key, START, "START", onPanel),
            round(866f, 335f, 64f, acc, A, "A", 58f), round(718f, 335f, 64f, acc, B, "B", 58f)),
        drawBody = { c, p, s ->
            val o = Path().apply { addRoundRect(18f, 60f, 982f, 530f, 46f, 46f, Path.Direction.CW) }
            p.color = 0xFF0A0A0C.toInt(); c.drawRect(470f, 10f, 530f, 62f, p)
            shell(c, p, s, o, 60f, 530f, body.toInt(), edge.toInt())
            p.color = pan; c.drawRoundRect(50f, 170f, 950f, 496f, 24f, 24f, p)
            p.color = 0x22000000; for (i in 0 until 3) c.drawRoundRect(372f, 200f + i * 34f, 618f, 218f + i * 34f, 9f, 9f, p)
            p.color = 0x33000000; c.drawRoundRect(636f, 250f, 948f, 420f, 30f, 30f, p)
            p.color = 0xFFE02020.toInt(); c.drawCircle(80f, 115f, 10f, p)
        },
    )
}

/** The dreamGEAR motion remote on its side: a white wand with a wrist strap. A direction and A together is a swing that way. */
private fun swingRemote(): HhSkin {
    val white = 0xFFF2F3F5.toInt(); val edge = 0xFFB4B8C0.toInt(); val key = 0xFFDADDE3.toInt(); val ink = 0xFF50565F.toInt(); val blue = 0xFF2A8CE0.toInt()
    return HhSkin(
        1000f, 560f, 0xFF0B0814.toInt(), screen = RectF(), bezel = 0, bezelPad = 0f, menu = PointF(500f, 175f),
        controls = listOf(
            Control(Kind.STICK, 205f, 300f, 118f, color = key, base = 0xFFC4C8D0.toInt(), arrows = true, stickShift = STICK),
            bar(430f, 300f, 100f, 50f, key, SELECT, "SELECT", ink), bar(560f, 300f, 100f, 50f, key, START, "START", ink),
            round(880f, 300f, 70f, blue, A, "A", 60f), round(715f, 300f, 60f, key, B, "B", 50f, ink)),
        drawBody = { c, p, s ->
            s.color = 0xFF8A9099.toInt(); s.strokeWidth = 12f; c.drawPath(Path().apply { moveTo(985f, 300f); cubicTo(1010f, 420f, 960f, 520f, 860f, 545f) }, s)
            val o = Path().apply { addRoundRect(14f, 110f, 986f, 490f, 110f, 110f, Path.Direction.CW) }
            shell(c, p, s, o, 110f, 490f, white, edge)
            p.color = 0xFF7C848F.toInt(); c.drawCircle(205f, 300f, 164f, p)
            p.color = 0x14000000; c.drawRoundRect(40f, 420f, 960f, 432f, 6f, 6f, p)
            p.color = blue; for (i in 0 until 4) c.drawRoundRect(420f + i * 44f, 392f, 446f + i * 44f, 404f, 5f, 5f, p)
            p.color = 0x40000000; for (i in 0 until 5) c.drawCircle(448f + i * 26f, 236f, 6f, p)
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
