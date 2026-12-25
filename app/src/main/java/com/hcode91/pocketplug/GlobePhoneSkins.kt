package com.hcode91.pocketplug

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PointF
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import com.hcode91.pocketplug.HhSkin.Control
import com.hcode91.pocketplug.HhSkin.Form
import com.hcode91.pocketplug.HhSkin.Kind
import com.hcode91.pocketplug.HhSkin.Pad

/*
 * Skins of the globe and the telephone for the TV, the sudoku pad, the SY-2000 dance carpet and six pocket consoles.
 * None of them had a photo to go by yet: which key is where follows the manuals and MAME's descriptions, the cases are our own.
 * No makers' names, game logos or characters.
 */
internal fun globePhoneSkin(id: String): HhSkin? = when (id) {
    "dnce2000" -> stepCarpet()
    "dnv200fs" -> sidePad(0xFF23262E, 0xFF0E1015, 0xFF7AC043, 0xFF17191F, listOf(SideKey("A", 0x10, 0xFF7AC043), SideKey("B", 0x20, 0xFFE8A22A)), listOf(Triple("MENU", 0x40, 0)))
    "dorapdc" -> dreamPocket()
    "doraglob" -> tvGlobe()
    "doraphon" -> tvPhone()
    "doyousud" -> sudokuPad()
    "dphh8213" -> pocketSystem(0xFFC8242C, 0xFF7E1016, sound = false)
    "dphh8630" -> pocketSystem(0xFF1E5AC8, 0xFF103478)
    "dphh8633" -> pocketSystem(0xFFF2F2EE, 0xFFB8BAC0, dark = false)
    "dphh8661" -> pocketSystem(0xFF24262C, 0xFF0C0D10)
    else -> null
}

private const val BACKDROP = 0xFF0B0814.toInt()
private fun ink(size: Float, color: Int = Color.WHITE) = Paint(Paint.ANTI_ALIAS_FLAG).apply { textAlign = Paint.Align.CENTER; typeface = Typeface.DEFAULT_BOLD; textSize = size; this.color = color }

private fun cast(c: Canvas, p: Paint, s: Paint, o: Path, top: Float, bottom: Float, body: Int, edge: Int) {
    c.save(); c.translate(8f, 14f); p.color = 0x55000000; c.drawPath(o, p); c.restore()
    p.color = body; c.drawPath(o, p)
    p.color = Color.BLACK; p.shader = LinearGradient(0f, top, 0f, bottom, intArrayOf(0x34FFFFFF, 0x00FFFFFF, 0x30000000), null, Shader.TileMode.CLAMP); c.drawPath(o, p); p.shader = null
    s.color = edge; s.strokeWidth = 6f; c.drawPath(o, s)
}

private fun pill(x: Float, y: Float, w: Float, h: Float, col: Int, bit: Int, face: String, size: Float, inkCol: Int = Color.WHITE) =
    Control(Kind.BUTTON, x, y, h / 2, bw = w, bh = h, form = Form.PILL, color = col, bit = bit, face = face, faceSize = size, faceColor = inkCol)

/** The TV carpet: eight arrows round a middle square; the two upper corners are SELECT and START as well. */
private fun stepCarpet(): HhSkin {
    val xs = floatArrayOf(190f, 500f, 810f); val ys = floatArrayOf(250f, 535f, 820f)
    val pink = 0xFFE83C8C.toInt(); val cyan = 0xFF28B4D8.toInt(); val gold = 0xFFF0B428.toInt()
    fun pad(form: Form, col: Int, row: Int, color: Int, bit: Int) = Control(Kind.BUTTON, xs[col], ys[row], 95f, bw = 190f, bh = 190f, form = form, color = color, bit = bit)
    return HhSkin(
        1000f, 1000f, BACKDROP, screen = RectF(), bezel = 0, bezelPad = 0f, menu = PointF(500f, 535f),
        controls = listOf(
            pad(Form.ARROW_UL, 0, 0, gold, 0x04), pad(Form.ARROW_UP, 1, 0, pink, 0x10), pad(Form.ARROW_UR, 2, 0, gold, 0x08),
            pad(Form.ARROW_LEFT, 0, 1, cyan, 0x40), pad(Form.ARROW_RIGHT, 2, 1, cyan, 0x80),
            pad(Form.ARROW_DL, 0, 2, gold, 0x01), pad(Form.ARROW_DOWN, 1, 2, pink, 0x20), pad(Form.ARROW_DR, 2, 2, gold, 0x02)),
        drawBody = { c, p, s ->
            p.color = 0x55000000; c.drawRoundRect(28f, 32f, 988f, 992f, 30f, 30f, p)
            p.color = 0xFF3A2E78.toInt(); c.drawRoundRect(20f, 20f, 980f, 980f, 30f, 30f, p)
            p.shader = LinearGradient(20f, 20f, 980f, 980f, 0xFF241C50.toInt(), 0xFF140F30.toInt(), Shader.TileMode.CLAMP); c.drawRoundRect(38f, 38f, 962f, 962f, 22f, 22f, p); p.shader = null
            c.drawText("SELECT", xs[0], 104f, ink(38f, gold)); c.drawText("START", xs[2], 104f, ink(38f, gold))
            for ((r, y) in ys.withIndex()) for ((k, x) in xs.withIndex()) {
                p.color = if ((r + k) % 2 == 0) 0xFF2E2560.toInt() else 0xFF1C1640.toInt(); c.drawRoundRect(x - 143f, y - 130f, x + 143f, y + 130f, 18f, 18f, p) }
            s.color = 0xFF8C7CE0.toInt(); s.strokeWidth = 7f; c.drawCircle(500f, 535f, 104f, s); s.color = pink; c.drawCircle(500f, 535f, 88f, s)
        },
    )
}

private class SideKey(val face: String, val bit: Int, val color: Long)

/** A pocket console held sideways: a cross on the left, two round buttons on the right, the small keys under the screen. */
private fun sidePad(body: Long, edge: Long, trim: Long, panel: Long, keys: List<SideKey>, small: List<Triple<String, Int, Int>>): HhSkin {
    val pan = panel.toInt(); val tr = trim.toInt()
    return HhSkin(
        1640f, 800f, 0xFF0C0C10.toInt(), screen = RectF(440f, 96f, 1200f, 666f), bezel = 0xFF08080A.toInt(), bezelPad = 12f, menu = PointF(960f, 728f), landscape = true,
        controls = listOf(
            Control(Kind.STICK, 224f, 380f, 140f, color = 0xFF3A3E48.toInt(), base = 0xFF0C0D11.toInt(), pad = Pad.CROSS, eightWay = true),
            Control(Kind.BUTTON, 1348f, 474f, 82f, color = keys[1].color.toInt(), base = 0xFF0C0D11.toInt(), bit = keys[1].bit, label = keys[1].face, labelSize = 44f, labelColor = tr),
            Control(Kind.BUTTON, 1500f, 300f, 82f, color = keys[0].color.toInt(), base = 0xFF0C0D11.toInt(), bit = keys[0].bit, label = keys[0].face, labelSize = 44f, labelColor = tr)) +
            small.map { (t, bit, dx) -> pill(680f + dx, 728f, 200f, 62f, 0xFF3A3E48.toInt(), bit, t, 32f, tr) },
        drawBody = { c, p, s ->
            val o = Path().apply { addRoundRect(18f, 24f, 1622f, 780f, 170f, 170f, Path.Direction.CW) }
            cast(c, p, s, o, 24f, 780f, body.toInt(), edge.toInt())
            p.color = pan; c.drawRoundRect(406f, 58f, 1234f, 776f, 44f, 44f, p); s.color = tr; s.strokeWidth = 6f; c.drawRoundRect(406f, 58f, 1234f, 776f, 44f, 44f, s)
            for (k in 0 until 6) { p.color = edge.toInt(); c.drawCircle(1380f + k % 3 * 40f, 640f + k / 3 * 36f, 10f, p) }
        },
    )
}

/** The pocket games with the ST2302U: a compact case like a tiny console, the screen between a cross and two buttons. */
private fun pocketSystem(body: Long, edge: Long, sound: Boolean = true, dark: Boolean = true): HhSkin {
    val txt = if (dark) 0xFFE4E8F0.toInt() else 0xFF3A3E48.toInt(); val key = 0xFF14151A.toInt()
    return HhSkin(
        1500f, 720f, 0xFF0C0C10.toInt(), screen = RectF(400f, 92f, 1100f, 652f), bezel = 0xFF08080A.toInt(), bezelPad = 14f, menu = PointF(200f, 112f), landscape = true,
        controls = listOf(
            Control(Kind.STICK, 200f, 372f, 134f, color = 0xFF2A2C34.toInt(), base = key, pad = Pad.CROSS, eightWay = true),
            Control(Kind.BUTTON, 1228f, 430f, 72f, color = 0xFFD83A34.toInt(), base = key, bit = 0x20, label = "B", labelSize = 40f, labelColor = txt),
            Control(Kind.BUTTON, 1380f, 330f, 72f, color = 0xFFD83A34.toInt(), base = key, bit = 0x10, label = "A", labelSize = 40f, labelColor = txt),
            pill(if (sound) 1218f else 1300f, 130f, 148f, 58f, 0xFF3A3E48.toInt(), 0x40, "START", 30f)) +
            (if (sound) listOf(pill(1386f, 130f, 148f, 58f, 0xFF3A3E48.toInt(), 0x80, "SOUND", 30f)) else emptyList()),
        drawBody = { c, p, s ->
            val o = Path().apply { addRoundRect(16f, 20f, 1484f, 704f, 96f, 96f, Path.Direction.CW) }
            cast(c, p, s, o, 20f, 704f, body.toInt(), edge.toInt())
            p.color = 0xFF101116.toInt(); c.drawRoundRect(364f, 52f, 1136f, 692f, 36f, 36f, p)
            s.color = edge.toInt(); s.strokeWidth = 6f; c.drawRoundRect(364f, 52f, 1136f, 692f, 36f, 36f, s)
            p.color = edge.toInt(); for (i in 0 until 5) c.drawRoundRect(1190f + i * 48f, 590f, 1210f + i * 48f, 650f, 10f, 10f, p)
            p.color = 0xFF48D860.toInt(); c.drawCircle(300f, 620f, 11f, p)
        },
    )
}

/** Conny's pocket console: a rounded pink case with two buttons, a pause key and two shoulder buttons. */
private fun dreamPocket(): HhSkin {
    val pink = 0xFFF078B4.toInt(); val plum = 0xFF7A2A78.toInt(); val cream = 0xFFFFF2FA.toInt()
    return HhSkin(
        1640f, 860f, 0xFF0C0C10.toInt(), screen = RectF(440f, 150f, 1200f, 720f), bezel = 0xFF08080A.toInt(), bezelPad = 12f, menu = PointF(980f, 790f), landscape = true,
        controls = listOf(
            Control(Kind.STICK, 224f, 440f, 140f, color = plum, base = 0xFFB84A88.toInt(), pad = Pad.CROSS, eightWay = true),
            Control(Kind.BUTTON, 1354f, 530f, 82f, color = plum, base = 0xFFB84A88.toInt(), bit = 0x20, label = "B", labelSize = 44f, labelColor = cream),
            Control(Kind.BUTTON, 1494f, 356f, 82f, color = plum, base = 0xFFB84A88.toInt(), bit = 0x10, label = "A", labelSize = 44f, labelColor = cream),
            pill(680f, 790f, 200f, 62f, plum, 0x40, "PAUSE", 32f),
            pill(224f, 82f, 300f, 84f, plum, 0x80, "L", 44f), pill(1416f, 82f, 300f, 84f, plum, 0x100, "R", 44f)),
        drawBody = { c, p, s ->
            val o = Path().apply { addRoundRect(18f, 96f, 1622f, 846f, 230f, 230f, Path.Direction.CW)
                op(Path().apply { addRoundRect(330f, 66f, 1310f, 846f, 70f, 70f, Path.Direction.CW) }, Path.Op.UNION) }
            cast(c, p, s, o, 66f, 846f, pink, 0xFFB84A88.toInt())
            p.color = plum; c.drawRoundRect(400f, 108f, 1240f, 750f, 50f, 50f, p); s.color = 0xFFFFD24A.toInt(); s.strokeWidth = 7f; c.drawRoundRect(400f, 108f, 1240f, 750f, 50f, 50f, s)
            // a little star either side
            for ((x, y) in listOf(110f to 640f, 1290f to 700f)) { p.color = 0xFFFFD24A.toInt(); c.drawPath(Path().apply {
                for (i in 0 until 10) { val a = Math.toRadians(-90.0 + i * 36); val d = if (i % 2 == 0) 40f else 18f
                    val px = x + d * Math.cos(a).toFloat(); val py = y + d * Math.sin(a).toFloat(); if (i == 0) moveTo(px, py) else lineTo(px, py) }; close() }, p) }
        },
    )
}

/** The adventure globe: seven continents to touch on a blue ball in a stand, the three games on the left of its foot, the
 *  arrow keys and ENTER on the right. Inputs: MAME's five rows of four keys. */
private fun tvGlobe(): HhSkin {
    fun k(row: Int, col: Int) = 1 shl (row * 4 + col)
    val foot = 0xFF7A3CB4.toInt(); val gold = 0xFFFFC83A.toInt(); val navy = 0xFF20245A.toInt()
    fun land(x: Float, y: Float, w: Float, h: Float, col: Long, bit: Int, t: String, size: Float = 30f) =
        Control(Kind.BUTTON, x, y, h / 2, bw = w, bh = h, form = Form.SOFT, color = col.toInt(), bit = bit, face = t, faceSize = size, faceColor = navy, shine = false)
    fun way(form: Form, x: Float, y: Float, bit: Int) = Control(Kind.BUTTON, x, y, 48f, bw = 96f, bh = 96f, form = form, color = gold, bit = bit)
    return HhSkin(
        1000f, 1240f, BACKDROP, screen = RectF(), bezel = 0, bezelPad = 0f, menu = PointF(108f, 92f),
        controls = listOf(
            land(270f, 262f, 214f, 118f, 0xFFB78AE8, k(0, 1), "N. AMERICA"), land(348f, 470f, 176f, 128f, 0xFFF2D048, k(1, 1), "S. AMERICA", 28f),
            land(520f, 226f, 170f, 92f, 0xFF66C860, k(1, 0), "EUROPE"), land(540f, 392f, 170f, 138f, 0xFFF07A5A, k(2, 0), "AFRICA"),
            land(730f, 268f, 214f, 136f, 0xFFF4A44A, k(0, 0), "ASIA"), land(738f, 480f, 186f, 104f, 0xFFF08CC0, k(3, 0), "AUSTRALIA"),
            land(520f, 616f, 270f, 70f, 0xFFF2F8FF, k(2, 1), "ANTARCTICA"),
            pill(214f, 868f, 330f, 92f, 0xFFF0508C.toInt(), k(2, 2), "ADVENTURE PLAY", 32f), pill(214f, 982f, 330f, 92f, 0xFF3AA8E0.toInt(), k(3, 3), "EXPLORE & FIND", 32f),
            pill(214f, 1096f, 330f, 92f, 0xFF4CB850.toInt(), k(0, 2), "LEARN & EXPLORE", 32f),
            way(Form.ARROW_UP, 770f, 862f, k(4, 0)), way(Form.ARROW_LEFT, 664f, 968f, k(4, 1)), way(Form.ARROW_RIGHT, 876f, 968f, k(4, 2)), way(Form.ARROW_DOWN, 770f, 1074f, k(4, 3)),
            pill(770f, 968f, 108f, 96f, 0xFFE8342E.toInt(), k(1, 2), "ENTER", 30f),
            pill(492f, 868f, 172f, 74f, navy, k(0, 3), "REPEAT", 29f), pill(492f, 962f, 172f, 74f, navy, k(2, 3), "ANSWER", 29f), pill(492f, 1056f, 172f, 74f, navy, k(1, 3), "BACK", 29f),
            Control(Kind.SWITCH, 880f, 98f, 44f, color = gold, base = 0xFF14151A.toInt(), option = 0, positions = listOf("TV", "ALONE"), labelSize = 26f)),
        drawBody = { c, p, s ->
            val o = Path().apply { addRoundRect(18f, 780f, 982f, 1210f, 110f, 110f, Path.Direction.CW) }
            cast(c, p, s, o, 780f, 1210f, foot, 0xFF4A1E78.toInt())
            // the stand's arm and the ball
            s.color = gold; s.strokeWidth = 34f; c.drawArc(130f, 40f, 890f, 800f, 20f, 140f, false, s)
            p.shader = RadialGradient(400f, 260f, 520f, 0xFF9ADCFF.toInt(), 0xFF2468C8.toInt(), Shader.TileMode.CLAMP); c.drawCircle(510f, 400f, 356f, p); p.shader = null
            c.save(); c.clipPath(Path().apply { addCircle(510f, 400f, 356f, Path.Direction.CW) }); s.color = 0x38FFFFFF; s.strokeWidth = 4f
            for (i in 1 until 4) { c.drawOval(510f - i * 118f, 44f, 510f + i * 118f, 756f, s) }; for (y in listOf(220f, 400f, 580f)) c.drawLine(140f, y, 880f, y, s)
            c.restore(); s.color = 0xFF1A4A94.toInt(); s.strokeWidth = 8f; c.drawCircle(510f, 400f, 356f, s)
        },
    )
}

/** The telephone for the TV: a dial pad under a joystick, picture keys for the games and a handset that can be lifted.
 *  Inputs: MAME's six rows of four keys, then the stick (bits 24-27) and the handset (28). */
private fun tvPhone(): HhSkin {
    fun k(row: Int, col: Int) = 1 shl (row * 4 + col)
    val body = 0xFFF07AB4.toInt(); val navy = 0xFF20245A.toInt(); val gold = 0xFFFFC83A.toInt(); val white = 0xFFFFF8FC.toInt()
    fun num(t: String, col: Int, row: Int, bit: Int) = Control(Kind.BUTTON, 560f + col * 142f, 392f + row * 128f, 54f, bw = 122f, bh = 106f, color = white, bit = bit, face = t, faceSize = 58f, faceColor = navy, shine = false)
    return HhSkin(
        1000f, 1330f, BACKDROP, screen = RectF(), bezel = 0, bezelPad = 0f, menu = PointF(886f, 262f),
        controls = listOf(
            num("1", 0, 0, k(0, 0)), num("2", 1, 0, k(1, 0)), num("3", 2, 0, k(2, 0)), num("4", 0, 1, k(0, 1)), num("5", 1, 1, k(1, 1)), num("6", 2, 1, k(2, 1)),
            num("7", 0, 2, k(0, 2)), num("8", 1, 2, k(1, 2)), num("9", 2, 2, k(2, 2)), num("0", 1, 3, k(1, 3)),
            Control(Kind.BUTTON, 560f, 776f, 54f, bw = 122f, bh = 106f, color = 0xFF3AA8E0.toInt(), bit = k(0, 3), face = "REPEAT", faceSize = 27f),
            Control(Kind.BUTTON, 844f, 776f, 54f, bw = 122f, bh = 106f, color = 0xFF3AA8E0.toInt(), bit = k(2, 3), face = "HELP", faceSize = 34f),
            Control(Kind.STICK, 246f, 468f, 134f, color = gold, base = 0xFF8A2A70.toInt(), knob = 0.6f, stickShift = 24),
            pill(246f, 702f, 270f, 96f, 0xFFE8342E.toInt(), k(3, 1), "ENTER", 42f),
            pill(156f, 810f, 170f, 74f, navy, k(4, 1), "EXIT", 32f), pill(342f, 810f, 170f, 74f, navy, k(3, 0), "ANSWER", 32f),
            pill(204f, 924f, 300f, 90f, 0xFF8A4CC8.toInt(), k(4, 2), "ADVENTURE", 36f), pill(204f, 1032f, 300f, 90f, 0xFF4CB850.toInt(), k(5, 1), "QUICK PLAY", 36f),
            pill(204f, 1140f, 300f, 90f, 0xFFF08A2A.toInt(), k(5, 3), "BANANA GROVE", 32f),
            pill(538f, 924f, 300f, 90f, 0xFF2CA8A0.toInt(), k(5, 2), "DRUM PARADE", 32f), pill(538f, 1032f, 300f, 90f, 0xFFE0508C.toInt(), k(5, 0), "AMUSEMENT PARK", 29f),
            pill(538f, 1140f, 300f, 90f, 0xFF4A6CD8.toInt(), k(4, 0), "TITLE", 36f),
            pill(840f, 924f, 230f, 90f, gold, k(3, 3), "HEAR THE GIRL", 25f, navy), pill(840f, 1032f, 230f, 90f, gold, k(4, 3), "HEAR THE MONKEY", 21f, navy),
            pill(840f, 1140f, 230f, 90f, 0xFF5A5E78.toInt(), 1 shl 28, "LIFT HANDSET", 25f),
            Control(Kind.SWITCH, 124f, 262f, 42f, color = gold, base = 0xFF14151A.toInt(), option = 0, positions = listOf("TV", "ALONE"), labelSize = 26f)),
        drawBody = { c, p, s ->
            val o = Path().apply { addRoundRect(18f, 180f, 982f, 1300f, 130f, 130f, Path.Direction.CW) }
            cast(c, p, s, o, 180f, 1300f, body, 0xFFB03C84.toInt())
            // the handset resting on top
            val h = Path().apply { addRoundRect(190f, 60f, 810f, 142f, 40f, 40f, Path.Direction.CW)
                op(Path().apply { addRoundRect(130f, 40f, 330f, 206f, 60f, 60f, Path.Direction.CW) }, Path.Op.UNION)
                op(Path().apply { addRoundRect(670f, 40f, 870f, 206f, 60f, 60f, Path.Direction.CW) }, Path.Op.UNION) }
            cast(c, p, s, h, 40f, 206f, 0xFF8A4CC8.toInt(), 0xFF5A2A90.toInt())
            p.color = 0xFFD85C9C.toInt(); c.drawRoundRect(478f, 318f, 926f, 850f, 40f, 40f, p)
            p.color = 0xFFD85C9C.toInt(); c.drawCircle(246f, 468f, 164f, p)
            p.color = 0xFFB03C84.toInt(); for (i in 0 until 7) c.drawRoundRect(410f + i * 28f, 226f, 422f + i * 28f, 286f, 6f, 6f, p)
        },
    )
}

/** The sudoku pad: four arrows, a pair of keys for the next and the last number, pencil, menu and OK. */
private fun sudokuPad(): HhSkin {
    val blue = 0xFF1C3C9C.toInt(); val gold = 0xFFF4C430.toInt(); val dark = 0xFF101428.toInt()
    fun way(form: Form, x: Float, y: Float, bit: Int) = Control(Kind.BUTTON, x, y, 58f, bw = 116f, bh = 116f, form = form, color = gold, bit = bit)
    return HhSkin(
        1000f, 720f, BACKDROP, screen = RectF(), bezel = 0, bezelPad = 0f, menu = PointF(500f, 118f),
        controls = listOf(
            way(Form.TRI_UP, 220f, 262f, 0x08), way(Form.TRI_LEFT, 104f, 378f, 0x02), way(Form.TRI_RIGHT, 336f, 378f, 0x04), way(Form.TRI_DOWN, 220f, 494f, 0x01),
            Control(Kind.BUTTON, 726f, 262f, 58f, bw = 130f, bh = 116f, color = 0xFFF2F2EC.toInt(), bit = 0x40, face = "+", faceSize = 84f, faceColor = dark, label = "HIGHER", labelSize = 27f, labelAbove = true),
            Control(Kind.BUTTON, 726f, 470f, 58f, bw = 130f, bh = 116f, color = 0xFFF2F2EC.toInt(), bit = 0x100, face = "\u2212", faceSize = 84f, faceColor = dark, label = "LOWER", labelSize = 27f),
            Control(Kind.BUTTON, 888f, 366f, 74f, color = 0xFFE03A34.toInt(), base = dark, bit = 0x200, label = "OK", labelSize = 40f),
            pill(500f, 336f, 190f, 80f, 0xFF3C6CE0.toInt(), 0x10, "MENU", 36f), pill(500f, 446f, 190f, 80f, 0xFF3C6CE0.toInt(), 0x80, "PENCIL", 36f)),
        drawBody = { c, p, s ->
            p.color = 0xFF0A0A0C.toInt(); c.drawRect(478f, 0f, 522f, 60f, p)
            val o = Path().apply { addRoundRect(14f, 40f, 986f, 690f, 150f, 150f, Path.Direction.CW) }
            cast(c, p, s, o, 40f, 690f, blue, 0xFF0C1C54.toInt())
            // a row of nine squares along the foot
            for (i in 0 until 9) { val x = 218f + i * 64f; p.color = if (i / 3 % 2 == 0) 0xFFF2F2EC.toInt() else 0xFFC8D0E4.toInt(); c.drawRoundRect(x, 596f, x + 54f, 650f, 8f, 8f, p)
                c.drawText("${i + 1}", x + 27f, 637f, ink(38f, dark)) }
            p.color = 0x24000000; c.drawCircle(220f, 378f, 190f, p)
        },
    )
}
