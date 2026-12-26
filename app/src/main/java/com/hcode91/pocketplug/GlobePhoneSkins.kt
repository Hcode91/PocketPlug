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
 * From photos: the carpet, the 200-in-1, the globe, the telephone, the French pocket console, the sudoku pad and the red pocket
 * console (model 8213). The other three pocket consoles had none to go by yet, their cases are our own.
 * No makers' names, game logos or characters.
 */
internal fun globePhoneSkin(id: String): HhSkin? = when (id) {
    "dnce2000" -> stepCarpet()
    "dnv200fs" -> beanPocket()
    "dorapdc" -> dreamPocket()
    "doraglob" -> tvGlobe()
    "doraphon" -> tvPhone()
    "doyousud" -> sudokuPad()
    "dphh8213" -> redPocket()
    "dphh8630" -> pocketSystem(0xFF1E5AC8, 0xFF103478)
    "dphh8633" -> pocketSystem(0xFFF2F2EE, 0xFFB8BAC0, dark = false)
    "dphh8661" -> pocketSystem(0xFF24262C, 0xFF0C0D10)
    else -> cardAndToySkin(id)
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

/** Paths shared by the buttons' outlines (HhView) and the prints round them. */
internal fun kidneyPath(l: Float, t: Float, r: Float, b: Float) = Path().apply {
    val w = r - l; val h = b - t
    moveTo(l + w * 0.14f, t); quadTo(l + w * 0.5f, t + h * 0.26f, r - w * 0.14f, t); cubicTo(r + w * 0.02f, t - h * 0.02f, r + w * 0.02f, t + h * 0.4f, r - w * 0.06f, t + h * 0.7f)
    quadTo(r - w * 0.16f, b, l + w * 0.5f, b); quadTo(l + w * 0.16f, b, l + w * 0.06f, t + h * 0.7f); cubicTo(l - w * 0.02f, t + h * 0.4f, l - w * 0.02f, t - h * 0.02f, l + w * 0.14f, t); close()
}

internal fun starPath(x: Float, y: Float, r: Float) = Path().apply {
    fun px(i: Int, d: Float) = x + d * Math.cos(Math.toRadians(-90.0 + i * 36)).toFloat()
    fun py(i: Int, d: Float) = y + d * Math.sin(Math.toRadians(-90.0 + i * 36)).toFloat()
    // each tip is rounded off between its two flanks
    for (i in 0 until 10 step 2) {
        val ax = px(i, r) + (px(i + 9, r * 0.58f) - px(i, r)) * 0.28f; val ay = py(i, r) + (py(i + 9, r * 0.58f) - py(i, r)) * 0.28f
        val bx = px(i, r) + (px(i + 1, r * 0.58f) - px(i, r)) * 0.28f; val by = py(i, r) + (py(i + 1, r * 0.58f) - py(i, r)) * 0.28f
        if (i == 0) moveTo(ax, ay) else lineTo(ax, ay)
        quadTo(px(i, r * 1.03f), py(i, r * 1.03f), bx, by); lineTo(px(i + 1, r * 0.58f), py(i + 1, r * 0.58f))
    }
    close()
}

/** an arrow pointing up, turned by [turn] degrees; the same outline as the ARROW_... buttons */
private fun arrowPath(x: Float, y: Float, w: Float, h: Float, turn: Float) = Path().apply {
    val l = x - w / 2; val r = x + w / 2; val t = y - h / 2; val i = w * 0.13f
    moveTo(x, t); lineTo(r, t + h * 0.48f); lineTo(r - i, t + h * 0.6f); lineTo(r - i, t + h); lineTo(l + i, t + h); lineTo(l + i, t + h * 0.6f); lineTo(l, t + h * 0.48f); close()
    transform(android.graphics.Matrix().apply { setRotate(turn, x, y) })
}

/** The TV carpet, from a photo: white vinyl in a purple hem with blue swirls, four white arrows outlined in black with pink
 *  pictures, four blue corner squares, SELECT and START printed above the upper two and the black box at the top. */
private fun stepCarpet(): HhSkin {
    val pink = 0xFFF84C9C.toInt(); val blue = 0xFF1C6CA8.toInt(); val white = 0xFFF0F1F2.toInt(); val black = 0xFF141416.toInt()
    val xs = floatArrayOf(182f, 500f, 818f); val ys = floatArrayOf(352f, 640f, 928f)
    fun way(form: Form, col: Int, row: Int, bit: Int) = Control(Kind.BUTTON, xs[col], ys[row], 105f, bw = 210f, bh = 210f, form = form, bit = bit, clear = true)
    fun box(x: Float, bit: Int) = Control(Kind.BUTTON, x, 156f, 45f, bw = 220f, bh = 90f, form = Form.SQUARE, bit = bit, clear = true)
    return HhSkin(
        1000f, 1090f, BACKDROP, screen = RectF(), bezel = 0, bezelPad = 0f, menu = PointF(500f, 98f),
        controls = listOf(
            way(Form.SOFT, 0, 0, 0x04), way(Form.ARROW_UP, 1, 0, 0x10), way(Form.SOFT, 2, 0, 0x08),
            way(Form.ARROW_LEFT, 0, 1, 0x40), way(Form.ARROW_RIGHT, 2, 1, 0x80),
            way(Form.SOFT, 0, 2, 0x01), way(Form.ARROW_DOWN, 1, 2, 0x20), way(Form.SOFT, 2, 2, 0x02), box(182f, 0x04), box(818f, 0x08)),
        drawBody = { c, p, s ->
            p.color = 0x55000000; c.drawRoundRect(24f, 60f, 990f, 1086f, 50f, 50f, p)
            p.color = 0xFF4A3490.toInt(); c.drawRoundRect(16f, 48f, 984f, 1076f, 50f, 50f, p)
            p.color = white; c.drawRoundRect(30f, 62f, 970f, 1062f, 40f, 40f, p)
            // the swirl behind everything
            c.save(); c.clipPath(Path().apply { addRoundRect(30f, 62f, 970f, 1062f, 40f, 40f, Path.Direction.CW) }); s.color = blue
            for (i in 0 until 9) { val q = 218f + i * 30f; s.strokeWidth = 5f + i % 3 * 7f
                c.drawArc(500f - q, 640f - q, 500f + q, 640f + q, 150f + i * 23f, 96f, false, s); c.drawArc(500f - q, 640f - q, 500f + q, 640f + q, 330f + i * 23f, 96f, false, s) }
            c.restore()
            // the round picture in the middle: a pink ring, stripes and notes
            p.color = black; c.drawCircle(506f, 646f, 178f, p); p.color = pink; c.drawCircle(500f, 640f, 176f, p); p.color = white; c.drawCircle(500f, 640f, 142f, p)
            c.save(); c.clipPath(Path().apply { addCircle(500f, 640f, 142f, Path.Direction.CW) }); c.rotate(-16f, 500f, 640f)
            for (i in 0 until 7) { p.color = if (i % 3 == 1) blue else black; c.drawRect(330f, 520f + i * 38f, 670f, 536f + i * 38f, p) }
            c.restore()
            s.color = pink; s.strokeWidth = 12f; p.color = pink; c.drawLine(474f, 690f, 474f, 570f, s); c.drawLine(560f, 666f, 560f, 546f, s); s.strokeWidth = 22f; c.drawLine(474f, 574f, 560f, 550f, s)
            c.drawOval(424f, 670f, 482f, 712f, p); c.drawOval(510f, 646f, 568f, 688f, p)
            // corner squares with an arrow outlined in white
            for ((n, w) in listOf(Triple(0, 0, -45f) to "KEEP MOVING", Triple(2, 0, 45f) to "LET'S DANCE", Triple(0, 2, -135f) to "HAPPY WORLD", Triple(2, 2, 135f) to "COME ON! GO!")) {
                val x = xs[n.first]; val y = ys[n.second]
                p.color = blue; c.drawRoundRect(x - 122f, y - 122f, x + 122f, y + 122f, 28f, 28f, p); s.color = black; s.strokeWidth = 8f; c.drawRoundRect(x - 106f, y - 106f, x + 106f, y + 106f, 22f, 22f, s)
                s.color = white; s.strokeWidth = 9f; c.drawPath(arrowPath(x, y, 176f, 172f, n.third), s)
                c.save(); c.rotate(if (n.first == n.second) 45f else -45f, x, y); c.drawText(w, x, y + 7f, ink(19f, pink)); c.restore()
            }
            // the four white arrows and what is printed on them
            for ((n, turn) in listOf((1 to 0) to 0f, (0 to 1) to -90f, (2 to 1) to 90f, (1 to 2) to 180f)) {
                val a = arrowPath(xs[n.first], ys[n.second], 210f, 210f, turn); p.color = white; c.drawPath(a, p); s.color = black; s.strokeWidth = 13f; c.drawPath(a, s) }
            fun foot(x: Float, y: Float, m: Float) { p.color = pink; c.drawOval(x - 28f, y - 30f, x + 28f, y + 24f, p); c.drawOval(x - 20f + m * 8f, y + 2f, x + 20f + m * 8f, y + 62f, p)
                for (i in 0 until 5) c.drawCircle(x + m * (-32f + i * 16f), y - 46f + Math.abs(i - 1) * 4f, 10f - i, p) }
            foot(176f, 640f, -1f); foot(824f, 640f, 1f)
            // two fingers up
            s.color = pink; s.strokeWidth = 24f; s.strokeCap = Paint.Cap.ROUND; c.drawLine(488f, 372f, 470f, 312f, s); c.drawLine(512f, 372f, 532f, 312f, s); s.strokeCap = Paint.Cap.BUTT
            p.color = pink; c.drawRoundRect(468f, 356f, 532f, 420f, 22f, 22f, p); s.color = white; s.strokeWidth = 4f; c.drawLine(500f, 380f, 500f, 402f, s); c.drawLine(516f, 380f, 516f, 402f, s)
            // sunglasses
            p.color = pink; c.drawRoundRect(434f, 890f, 494f, 938f, 20f, 20f, p); c.drawRoundRect(506f, 890f, 566f, 938f, 20f, 20f, p); c.drawRect(434f, 888f, 566f, 898f, p)
            for ((x, t) in listOf(182f to "SELECT", 818f to "START")) { s.color = black; s.strokeWidth = 14f; c.drawRect(x - 110f, 111f, x + 110f, 201f, s)
                s.color = white; s.strokeWidth = 5f; s.pathEffect = android.graphics.DashPathEffect(floatArrayOf(26f, 14f), 0f); c.drawRect(x - 110f, 111f, x + 110f, 201f, s); s.pathEffect = null; c.drawText(t, x, 171f, ink(42f, pink)) }
            // the box with the electronics
            p.color = 0xFF26272B.toInt(); c.drawPath(Path().apply { moveTo(340f, 62f); quadTo(500f, 4f, 660f, 62f); lineTo(636f, 150f); quadTo(500f, 206f, 364f, 150f); close() }, p)
            s.color = 0xFF0C0D0F.toInt(); s.strokeWidth = 5f; for (i in 0 until 4) { c.drawLine(372f + i * 18f, 74f, 384f + i * 18f, 124f, s); c.drawLine(628f - i * 18f, 74f, 616f - i * 18f, 124f, s) }
        },
    )
}

/** The 200-in-1, from a photo: a bean-shaped white case with a black face, a black rocking disc, RESET above it, START and the
 *  B and A buttons in a white dumbbell on the right. */
private fun beanPocket(): HhSkin {
    val black = 0xFF1A1A1C.toInt(); val white = 0xFFF4F5F7.toInt()
    fun bean(d: Float) = Path().apply {
        moveTo(40f + d, 470f); cubicTo(40f + d, 210f + d, 300f, 40f + d, 820f, 40f + d); cubicTo(1340f, 40f + d, 1620f - d, 260f + d, 1620f - d, 560f)
        cubicTo(1620f - d, 800f - d, 1430f, 890f - d, 1270f, 880f - d); cubicTo(1110f, 870f - d, 1010f, 790f - d, 860f, 790f - d); cubicTo(700f, 790f - d, 620f, 900f - d, 400f, 900f - d)
        cubicTo(180f, 900f - d, 40f + d, 730f - d, 40f + d, 470f); close() }
    fun round(x: Float, y: Float, r: Float, bit: Int, face: String) = Control(Kind.BUTTON, x, y, r, bw = r * 2, bh = r * 2, form = Form.OVAL, color = black, bit = bit, face = face, faceSize = r * 0.9f, faceColor = 0xFF6A6C72.toInt())
    return HhSkin(
        1660f, 930f, 0xFF0C0C10.toInt(), screen = RectF(500f, 180f, 1130f, 652f), bezel = 0xFF000000.toInt(), bezelPad = 20f, menu = PointF(1420f, 762f), landscape = true,
        controls = listOf(
            Control(Kind.STICK, 262f, 478f, 134f, color = 0xFF26272B.toInt(), base = 0xFF08080A.toInt(), pad = Pad.DISC, eightWay = true),
            Control(Kind.BUTTON, 392f, 252f, 36f, bw = 72f, bh = 72f, form = Form.OVAL, color = black, reset = true),
            round(1290f, 286f, 40f, 0x40, ""), round(1400f, 420f, 62f, 0x20, "B"), round(1290f, 588f, 62f, 0x10, "A")),
        drawBody = { c, p, s ->
            cast(c, p, s, bean(0f), 40f, 900f, white, 0xFFB4B8C0.toInt())
            p.color = black; c.drawPath(bean(44f), p)
            // the white cradle round the disc runs into the case
            c.save(); c.clipPath(bean(4f)); p.color = white; c.drawCircle(256f, 478f, 178f, p); c.drawPath(Path().apply { moveTo(66f, 330f); quadTo(150f, 330f, 240f, 306f); lineTo(240f, 650f); quadTo(150f, 640f, 74f, 640f); close() }, p); c.restore()
            p.color = 0xFF060607.toInt(); c.drawRoundRect(462f, 140f, 1168f, 694f, 26f, 26f, p)
            s.color = white; s.strokeWidth = 7f; c.drawCircle(392f, 252f, 46f, s); c.drawCircle(1290f, 286f, 50f, s)
            c.drawText("RESET", 392f, 188f, ink(30f, white)); c.drawText("START", 1290f, 216f, ink(30f, white))
            s.strokeWidth = 64f; s.color = white; c.drawLine(1400f, 420f, 1290f, 588f, s); p.color = white; c.drawCircle(1400f, 420f, 80f, p); c.drawCircle(1290f, 588f, 80f, p)
            p.color = 0xFFD8DADF.toInt(); for (i in 0 until 5) for (k in 0 until 4) c.drawCircle(356f + i * 18f + k * 3f, 748f + k * 16f, 5f, p)
        },
    )
}

/** The pocket games with the ST2302U: a compact case like a tiny console, the screen between a cross and two buttons. */
private fun pocketSystem(body: Long, edge: Long, dark: Boolean = true): HhSkin {
    val txt = if (dark) 0xFFE4E8F0.toInt() else 0xFF3A3E48.toInt(); val key = 0xFF14151A.toInt()
    return HhSkin(
        1500f, 720f, 0xFF0C0C10.toInt(), screen = RectF(400f, 92f, 1100f, 652f), bezel = 0xFF08080A.toInt(), bezelPad = 14f, menu = PointF(200f, 112f), landscape = true,
        controls = listOf(
            Control(Kind.STICK, 200f, 372f, 134f, color = 0xFF2A2C34.toInt(), base = key, pad = Pad.CROSS, eightWay = true),
            Control(Kind.BUTTON, 1228f, 430f, 72f, color = 0xFFD83A34.toInt(), base = key, bit = 0x20, label = "B", labelSize = 40f, labelColor = txt),
            Control(Kind.BUTTON, 1380f, 330f, 72f, color = 0xFFD83A34.toInt(), base = key, bit = 0x10, label = "A", labelSize = 40f, labelColor = txt),
            pill(1218f, 130f, 148f, 58f, 0xFF3A3E48.toInt(), 0x40, "START", 30f),
            pill(1386f, 130f, 148f, 58f, 0xFF3A3E48.toInt(), 0x80, "SOUND", 30f)),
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

/** Model 8213, from a photo: a red case with stepped ends, four separate direction keys, a silver frame with two rows of
 *  dents under the screen, START / PAUSE low on the left and four round buttons on the right (two each for A and B). */
private fun redPocket(): HhSkin {
    val red = 0xFFE01C18.toInt(); val dark = 0xFF9A0C0C.toInt(); val ink = 0xFFFFB4AC.toInt()
    fun round(x: Float, y: Float, bit: Int, t: String) = Control(Kind.BUTTON, x, y, 48f, bw = 96f, bh = 96f, form = Form.OVAL, color = 0xFFEC2A24.toInt(), bit = bit, face = t, faceSize = 40f, faceColor = ink)
    return HhSkin(
        1600f, 760f, 0xFF0C0C10.toInt(), screen = RectF(506f, 122f, 1064f, 540f), bezel = 0xFF050506.toInt(), bezelPad = 26f, menu = PointF(1420f, 512f), landscape = true,
        controls = listOf(
            Control(Kind.STICK, 246f, 280f, 134f, color = 0xFFEC2A24.toInt(), base = 0xFFC41410.toInt(), pad = Pad.KEYS, eightWay = true),
            Control(Kind.BUTTON, 254f, 536f, 58f, bw = 116f, bh = 116f, form = Form.OVAL, color = 0xFFEC2A24.toInt(), bit = 0x40, face = "S/P", faceSize = 38f, faceColor = ink),
            round(1354f, 172f, 0x20, "B"), round(1260f, 266f, 0x20, "B"), round(1448f, 266f, 0x10, "A"), round(1354f, 360f, 0x10, "A"),
            Control(Kind.BUTTON, 1330f, 594f, 18f, bw = 104f, bh = 36f, form = Form.PILL, color = 0xFFEC2A24.toInt(), reset = true)),
        drawBody = { c, p, s ->
            p.color = dark; c.drawRoundRect(120f, 24f, 400f, 200f, 40f, 40f, p); c.drawRoundRect(1230f, 24f, 1500f, 200f, 40f, 40f, p)
            val o = Path().apply { addRoundRect(24f, 64f, 1576f, 676f, 190f, 220f, Path.Direction.CW)
                op(Path().apply { moveTo(300f, 60f); lineTo(340f, 20f); lineTo(1250f, 20f); lineTo(1296f, 60f); lineTo(1400f, 676f); lineTo(1330f, 742f); lineTo(280f, 742f); lineTo(210f, 676f); close() }, Path.Op.UNION) }
            cast(c, p, s, o, 20f, 742f, red, dark)
            // the silver frame
            p.color = 0xFF8E9094.toInt(); c.drawRoundRect(398f, 60f, 1172f, 650f, 14f, 14f, p); p.color = 0xFFB2B4B8.toInt(); c.drawRoundRect(406f, 66f, 1164f, 642f, 12f, 12f, p)
            p.color = 0xFF7A7C80.toInt(); c.drawRoundRect(466f, 82f, 1104f, 580f, 8f, 8f, p)
            for (r in 0 until 2) for (i in 0 until 28) { p.color = 0xFF85878B.toInt(); c.drawCircle(488f + i * 22f, 600f + r * 24f, 8f, p); p.color = 0xFFC8CACE.toInt(); c.drawCircle(489f + i * 22f, 602f + r * 24f, 5f, p) }
            s.color = dark; s.strokeWidth = 4f; c.drawCircle(1354f, 266f, 118f, s)
            c.drawText("RESET", 1330f, 650f, ink(28f, ink))
        },
    )
}

/** The French pocket console, from a photo: a violet case with pink corners that are the shoulder buttons, a pink rocking
 *  disc, a small MENU button and the b and a buttons beside a black screen. */
private fun dreamPocket(): HhSkin {
    val violet = 0xFF7424E0.toInt(); val edge = 0xFF4410A0.toInt(); val pink = 0xFFF434D0.toInt(); val white = 0xFFFFF4FF.toInt()
    fun round(x: Float, y: Float, r: Float, bit: Int, t: String) = Control(Kind.BUTTON, x, y, r, bw = r * 2, bh = r * 2, form = Form.OVAL, color = pink, bit = bit, face = t, faceSize = r * 1.1f, faceColor = white)
    return HhSkin(
        1640f, 860f, 0xFF0C0C10.toInt(), screen = RectF(440f, 128f, 1200f, 698f), bezel = 0xFF000000.toInt(), bezelPad = 24f, menu = PointF(1404f, 748f), landscape = true,
        controls = listOf(
            Control(Kind.STICK, 226f, 428f, 138f, color = pink, base = 0xFF2A0868.toInt(), pad = Pad.DISC, eightWay = true),
            round(1318f, 260f, 42f, 0x40, ""), round(1482f, 366f, 70f, 0x20, "b"), round(1330f, 504f, 70f, 0x10, "a"),
            Control(Kind.BUTTON, 268f, 78f, 45f, bw = 270f, bh = 90f, form = Form.PILL, color = pink, bit = 0x80, face = "L", faceSize = 44f, faceColor = white),
            Control(Kind.BUTTON, 1372f, 78f, 45f, bw = 270f, bh = 90f, form = Form.PILL, color = pink, bit = 0x100, face = "R", faceSize = 44f, faceColor = white)),
        drawBody = { c, p, s ->
            val o = Path().apply { addRoundRect(20f, 60f, 1620f, 830f, 270f, 330f, Path.Direction.CW) }
            cast(c, p, s, o, 60f, 830f, violet, edge)
            // pink lower corners and the raised middle
            c.save(); c.clipPath(o); p.color = pink; c.drawCircle(1500f, 1010f, 300f, p); c.drawCircle(140f, 1010f, 300f, p); c.restore()
            val m = Path().apply { moveTo(404f, 40f); quadTo(820f, 70f, 1236f, 40f); lineTo(1236f, 838f); quadTo(820f, 800f, 404f, 838f); close() }
            p.color = violet; c.drawPath(m, p); s.color = edge; s.strokeWidth = 5f; c.drawPath(m, s)
            p.color = 0xFF040406.toInt(); c.drawRoundRect(408f, 96f, 1232f, 730f, 34f, 34f, p)
            p.color = edge; c.drawCircle(1318f, 260f, 50f, p); c.drawCircle(1482f, 366f, 80f, p); c.drawCircle(1330f, 504f, 80f, p)
            c.drawText("MENU", 1318f, 192f, ink(32f, 0xFFB48CF4.toInt()))
            for (r in 0 until 3) for (i in 0 until 6) { p.color = if (i in 1..2) 0xFF0C0418.toInt() else edge; c.drawCircle(1290f + i * 24f, 634f + r * 24f, 7f, p) }
        },
    )
}

/** The adventure globe, from a photo: a sea-blue ball with raised continents in a white bow, on a lime foot with a green panel:
 *  three stars for the games, a big ENTER arrow, two flowers, EXIT and the slide switch, and a little joystick in leaves.
 *  Inputs: MAME's five rows of four keys, and the joystick on 24-27. */
private fun tvGlobe(): HhSkin {
    fun k(row: Int, col: Int) = 1 shl (row * 4 + col)
    val lime = 0xFFD8E414.toInt(); val green = 0xFF46B81E.toInt(); val white = 0xFFF6F4EC.toInt(); val violet = 0xFFA444B4.toInt(); val navy = 0xFF2A34A8.toInt()
    fun land(x: Float, y: Float, w: Float, h: Float, bit: Int) = Control(Kind.BUTTON, x, y, h / 2, bw = w, bh = h, form = Form.OVAL, bit = bit, clear = true)
    fun shaped(form: Form, x: Float, y: Float, d: Float, col: Long, bit: Int, t: String, size: Float, inkCol: Int) =
        Control(Kind.BUTTON, x, y, d / 2, bw = d, bh = d, form = form, color = col.toInt(), bit = bit, face = t, faceSize = size, faceColor = inkCol)
    return HhSkin(
        1000f, 1330f, BACKDROP, screen = RectF(), bezel = 0, bezelPad = 0f, menu = PointF(930f, 70f),
        controls = listOf(
            land(232f, 262f, 210f, 170f, k(0, 1)), land(300f, 496f, 140f, 200f, k(1, 1)), land(444f, 208f, 150f, 110f, k(1, 0)), land(468f, 414f, 170f, 220f, k(2, 0)),
            land(648f, 278f, 240f, 200f, k(0, 0)), land(694f, 542f, 150f, 110f, k(3, 0)), land(460f, 690f, 270f, 70f, k(2, 1)),
            shaped(Form.STAR, 166f, 960f, 158f, 0xFF3CBCD8, k(2, 2), "ADVENTURE\nPLAY", 21f, navy), shaped(Form.STAR, 122f, 1120f, 158f, 0xFFF4801C, k(3, 3), "EXPLORE\n& FIND", 23f, navy),
            shaped(Form.STAR, 282f, 1126f, 158f, 0xFFDC2C24, k(0, 2), "LEARN &\nEXPLORE", 23f, white),
            Control(Kind.BUTTON, 356f, 960f, 68f, bw = 216f, bh = 136f, form = Form.ARROW_LEFT, color = navy, bit = k(1, 2), face = "ENTER", faceSize = 42f),
            shaped(Form.FLOWER, 556f, 950f, 128f, 0xFFF4DC24, k(2, 3), "ANSWER", 23f, 0xFFC42C6C.toInt()), shaped(Form.FLOWER, 466f, 1116f, 128f, 0xFFF47CB8, k(0, 3), "REPEAT", 24f, navy),
            Control(Kind.BUTTON, 602f, 1112f, 50f, bw = 96f, bh = 100f, form = Form.SQUARE, color = violet, bit = k(1, 3), face = "EXIT", faceSize = 32f, tilt = 8f),
            Control(Kind.STICK, 826f, 1062f, 118f, color = 0xFFF478B4.toInt(), base = 0xFF2C9C1C.toInt(), knob = 0.56f, stickShift = 24),
            Control(Kind.SWITCH, 344f, 1232f, 40f, color = 0xFFF47C24.toInt(), option = 0, positions = listOf("TV", "ALONE"), labelSize = 25f)),
        drawBody = { c, p, s ->
            // the foot, with a round shelf for the joystick
            val o = Path().apply { moveTo(120f, 800f); cubicTo(250f, 700f, 480f, 700f, 610f, 810f); cubicTo(680f, 880f, 690f, 910f, 740f, 896f)
                cubicTo(860f, 860f, 986f, 940f, 986f, 1080f); cubicTo(986f, 1230f, 860f, 1290f, 740f, 1270f); cubicTo(640f, 1260f, 560f, 1316f, 340f, 1316f); cubicTo(120f, 1316f, 16f, 1290f, 16f, 1180f); cubicTo(16f, 1020f, 40f, 880f, 120f, 800f); close() }
            cast(c, p, s, o, 740f, 1316f, lime, 0xFFA4AE08.toInt())
            // the bow and its cap
            s.color = 0xFFC8C6BC.toInt(); s.strokeWidth = 74f; c.drawArc(64f, 26f, 896f, 806f, -96f, 176f, false, s); s.color = white; s.strokeWidth = 62f; c.drawArc(64f, 26f, 896f, 806f, -96f, 176f, false, s)
            p.color = white; c.drawRoundRect(392f, 0f, 520f, 96f, 18f, 18f, p)
            p.shader = RadialGradient(340f, 260f, 520f, 0xFF7CDCF0.toInt(), 0xFF1C9CC0.toInt(), Shader.TileMode.CLAMP); c.drawCircle(460f, 400f, 356f, p); p.shader = null
            // the continents, as raised plastic: a darker rim, then the colour
            c.save(); c.clipPath(Path().apply { addCircle(460f, 400f, 356f, Path.Direction.CW) })
            fun plate(col: Long, t: String, tx: Float, ty: Float, size: Float, inkCol: Int, vararg q: Float) {
                val a = Path().apply { moveTo((q[0] + q[q.size - 2]) / 2, (q[1] + q[q.size - 1]) / 2)
                    for (i in 0 until q.size / 2) { val j = (i + 1) % (q.size / 2); quadTo(q[i * 2], q[i * 2 + 1], (q[i * 2] + q[j * 2]) / 2, (q[i * 2 + 1] + q[j * 2 + 1]) / 2) }; close() }
                c.save(); c.translate(0f, 7f); p.color = 0x50000000; c.drawPath(a, p); c.restore(); p.color = col.toInt(); c.drawPath(a, p); s.color = 0x40FFFFFF; s.strokeWidth = 5f; c.drawPath(a, s)
                val f = ink(size, inkCol); t.split("\n").forEachIndexed { i, w -> c.drawText(w, tx, ty + i * size * 1.05f, f) } }
            plate(0xFF9A4CC4, "NORTH\nAMERICA", 238f, 262f, 32f, white, 90f, 190f, 210f, 130f, 340f, 130f, 356f, 220f, 300f, 270f, 330f, 330f, 260f, 370f, 220f, 330f, 150f, 350f, 110f, 260f)
            plate(0xFFF4D024, "SOUTH\nAMERICA", 300f, 474f, 27f, navy, 236f, 390f, 330f, 390f, 384f, 460f, 340f, 540f, 316f, 620f, 280f, 610f, 270f, 520f, 214f, 460f)
            plate(0xFF66BC24, "EUROPE", 446f, 222f, 31f, navy, 376f, 190f, 420f, 130f, 520f, 130f, 540f, 210f, 510f, 262f, 450f, 250f, 400f, 280f, 366f, 240f)
            plate(0xFFD42820, "AFRICA", 466f, 396f, 36f, white, 376f, 320f, 470f, 290f, 560f, 320f, 572f, 390f, 530f, 440f, 520f, 530f, 460f, 550f, 440f, 450f, 372f, 410f)
            plate(0xFFF47A1C, "ASIA", 654f, 276f, 46f, white, 530f, 150f, 640f, 110f, 790f, 200f, 810f, 330f, 750f, 350f, 720f, 440f, 680f, 370f, 640f, 420f, 590f, 350f, 540f, 300f)
            plate(0xFFF070B4, "AUSTRALIA", 694f, 550f, 25f, navy, 620f, 520f, 680f, 480f, 760f, 480f, 784f, 560f, 720f, 610f, 670f, 580f, 616f, 600f)
            plate(0xFFF4F8FC, "ANTARCTICA", 460f, 704f, 33f, navy, 300f, 690f, 380f, 650f, 460f, 668f, 560f, 648f, 630f, 690f, 580f, 780f, 340f, 780f)
            p.color = 0x24FFFFFF; c.drawOval(200f, 80f, 480f, 210f, p); c.restore()
            // the green panel, the white rim of ENTER, the switch's plate
            p.color = green; c.drawPath(Path().apply { moveTo(120f, 850f); quadTo(340f, 780f, 560f, 836f); cubicTo(650f, 900f, 680f, 1040f, 668f, 1170f); quadTo(560f, 1286f, 340f, 1290f); quadTo(120f, 1286f, 36f, 1196f); cubicTo(36f, 1050f, 60f, 920f, 120f, 850f); close() }, p)
            p.color = white; c.drawPath(arrowPath(356f, 963f, 172f, 256f, -90f), p)
            p.color = violet; c.drawRoundRect(196f, 1196f, 492f, 1310f, 44f, 44f, p)
            // the joystick's dome: leaves and four arrows
            p.color = 0xFFE8F028.toInt(); c.drawCircle(826f, 1062f, 156f, p); p.color = 0xFF3CB428.toInt()
            for (i in 0 until 8) { c.save(); c.rotate(i * 45f + 22f, 826f, 1062f); c.drawOval(798f, 930f, 854f, 1062f, p); c.restore() }
            p.color = 0xFFC4349C.toInt(); for (i in 0 until 4) { c.save(); c.rotate(i * 90f, 826f, 1062f); c.drawPath(Path().apply { moveTo(826f, 908f); lineTo(846f, 936f); lineTo(806f, 936f); close() }, p); c.restore() }
        },
    )
}

/** The telephone for the TV, from a photo: a purple case with the pink handset on its left, gold hollowed keys, a mint flower for
 *  a joystick, the blue ENTER arrow and the picture board on top, whose pictures are keys too.
 *  Inputs: MAME's six rows of four keys, then the stick (bits 24-27) and the handset (28). */
private fun tvPhone(): HhSkin {
    fun k(row: Int, col: Int) = 1 shl (row * 4 + col)
    val purple = 0xFF7A2A94.toInt(); val deep = 0xFF4E1464.toInt(); val gold = 0xFFF4A414.toInt(); val pink = 0xFFE83C9C.toInt(); val ink = 0xFF5A2AA8.toInt(); val white = 0xFFF8F6FA.toInt()
    fun key(t: String, col: Int, row: Int, bit: Int, color: Int = gold, size: Float = 58f, inkCol: Int = ink) =
        Control(Kind.BUTTON, 326f + col * 160f, 624f + row * 134f, 52f, bw = 144f, bh = 104f, form = Form.KIDNEY, color = color, bit = bit, face = t, faceSize = size, faceColor = inkCol)
    fun star(x: Float, col: Long, bit: Int, t: String, d: Float = 130f, y: Float = 330f, size: Float = 21f) = Control(Kind.BUTTON, x, y, d / 2, bw = d, bh = d, form = Form.STAR, color = col.toInt(), bit = bit, face = t, faceSize = size)
    fun place(x: Float, y: Float, bit: Int) = Control(Kind.BUTTON, x, y, 66f, bw = 210f, bh = 132f, form = Form.SOFT, bit = bit, clear = true)
    val lime = 0xFF66BC14.toInt()
    return HhSkin(
        1000f, 1240f, BACKDROP, screen = RectF(), bezel = 0, bezelPad = 0f, menu = PointF(62f, 70f),
        controls = listOf(
            key("1", 0, 0, k(0, 0)), key("2", 1, 0, k(1, 0)), key("3", 2, 0, k(2, 0)), key("4", 0, 1, k(0, 1)), key("5", 1, 1, k(1, 1)), key("6", 2, 1, k(2, 1)),
            key("7", 0, 2, k(0, 2)), key("8", 1, 2, k(1, 2)), key("9", 2, 2, k(2, 2)), key("REPEAT", 0, 3, k(0, 3), lime, 28f, white), key("0", 1, 3, k(1, 3)), key("HELP!", 2, 3, k(2, 3), lime, 34f, white),
            place(268f, 180f, k(5, 3)), place(500f, 180f, k(5, 2)), place(732f, 180f, k(5, 0)),
            star(310f, 0xFFF07A28, k(4, 2), "ADVENTURE\nPLAY", 138f, 330f, 19f), star(460f, 0xFFE02C80, k(5, 1), "QUICK\nPLAY", 138f, 330f, 24f), star(610f, 0xFF7CBC28, k(4, 1), "EXIT", 138f, 330f, 28f),
            Control(Kind.BUTTON, 752f, 332f, 38f, bw = 124f, bh = 70f, form = Form.PILL, color = 0xFF3C9CDC.toInt(), bit = k(4, 0), face = "TITLE", faceSize = 32f),
            Control(Kind.BUTTON, 844f, 834f, 42f, bw = 104f, bh = 78f, form = Form.PILL, color = 0xFFF07AB4.toInt(), bit = k(3, 3), face = "HEAR\nHER", faceSize = 25f),
            Control(Kind.BUTTON, 934f, 916f, 42f, bw = 104f, bh = 78f, form = Form.PILL, color = 0xFF6C8CE0.toInt(), bit = k(4, 3), face = "HEAR\nHIM", faceSize = 25f),
            Control(Kind.STICK, 862f, 600f, 104f, color = 0xFF3CC49A.toInt(), base = 0x00000000, knob = 0.01f, stickShift = 24),
            star(760f, 0xFFF0567C, k(3, 0), "", 96f, 770f),
            Control(Kind.BUTTON, 846f, 1040f, 62f, bw = 212f, bh = 124f, form = Form.ARROW_LEFT, color = 0xFF1C8CC8.toInt(), bit = k(3, 1), face = "ENTER", faceSize = 40f, tilt = 38f),
            Control(Kind.BUTTON, 122f, 840f, 90f, bw = 180f, bh = 680f, form = Form.PILL, bit = 1 shl 28, clear = true),
            Control(Kind.SWITCH, 486f, 496f, 42f, color = gold, option = 0, positions = listOf("TV", "ALONE"), labelSize = 24f)),
        drawBody = { c, p, s ->
            val o = Path().apply { addRoundRect(14f, 440f, 990f, 1224f, 150f, 150f, Path.Direction.CW)
                op(Path().apply { addRoundRect(110f, 16f, 890f, 520f, 230f, 180f, Path.Direction.CW) }, Path.Op.UNION) }
            cast(c, p, s, o, 16f, 1224f, purple, deep)
            // the picture board
            p.color = 0xFFD05CB4.toInt(); c.drawRoundRect(138f, 48f, 862f, 432f, 180f, 150f, p); p.color = 0xFFF4E018.toInt(); c.drawRoundRect(156f, 66f, 844f, 414f, 164f, 134f, p)
            p.color = 0xFF38A4DC.toInt(); c.drawRoundRect(180f, 84f, 820f, 396f, 146f, 116f, p); p.color = 0xFFC8E8F8.toInt(); c.drawRoundRect(190f, 94f, 810f, 386f, 138f, 108f, p)
            // bananas
            p.color = 0xFF7A5020.toInt(); c.drawRect(262f, 164f, 274f, 236f, p); p.color = 0xFF3CA028.toInt()
            for (a in listOf(-70f, -35f, 0f, 35f, 70f)) { c.save(); c.rotate(a, 268f, 172f); c.drawOval(258f, 122f, 278f, 176f, p); c.restore() }
            p.color = 0xFFF4C81C.toInt(); c.drawOval(246f, 172f, 266f, 206f, p); c.drawOval(270f, 172f, 290f, 206f, p)
            // drums
            for ((x, col) in listOf(456f to 0xFFF4C020, 500f to 0xFF2C8CD0, 544f to 0xFF9A5CC8)) { p.color = col.toInt(); c.drawRoundRect(x - 20f, 150f, x + 20f, 204f, 8f, 8f, p); p.color = white; c.drawOval(x - 20f, 142f, x + 20f, 160f, p) }
            // the big wheel and a tent
            s.color = 0xFFE0702C.toInt(); s.strokeWidth = 5f; c.drawCircle(752f, 172f, 36f, s); for (i in 0 until 4) { c.save(); c.rotate(i * 45f, 752f, 172f); c.drawLine(752f, 136f, 752f, 208f, s); c.restore() }
            p.color = 0xFFE03C30.toInt(); c.drawPath(Path().apply { moveTo(690f, 138f); lineTo(718f, 172f); lineTo(712f, 210f); lineTo(668f, 210f); lineTo(662f, 172f); close() }, p)
            val f = ink(25f, ink); c.drawText("BANANA GROVE", 288f, 258f, ink(22f, ink)); c.drawText("DRUM PARADE", 500f, 236f, f); c.drawText("FUN PARK", 712f, 238f, f)
            // the panel of the keys
            s.color = deep; s.strokeWidth = 6f; c.drawRoundRect(236f, 556f, 736f, 1100f, 90f, 90f, s); p.color = 0x18FFFFFF; c.drawRoundRect(236f, 556f, 736f, 1100f, 90f, 90f, p)
            p.color = deep; c.drawRoundRect(384f, 466f, 588f, 526f, 30f, 30f, p)
            // the mint flower, with arrows round it
            p.color = 0xFF2A9474.toInt(); for (i in 0 until 4) { val x = 862f + (if (i == 1) 58f else if (i == 3) -58f else 0f); val y = 608f + (if (i == 2) 58f else if (i == 0) -58f else 0f); c.drawCircle(x, y, 48f, p) }
            p.color = 0xFF44C89C.toInt(); for (i in 0 until 4) { val x = 862f + (if (i == 1) 58f else if (i == 3) -58f else 0f); val y = 600f + (if (i == 2) 58f else if (i == 0) -58f else 0f); c.drawCircle(x, y, 48f, p) }
            c.drawCircle(862f, 600f, 50f, p); p.color = 0xFF2A7C62.toInt(); c.drawPath(starPath(862f, 600f, 44f), p)
            p.color = white; for (i in 0 until 4) { c.save(); c.rotate(i * 90f, 862f, 600f); c.drawPath(Path().apply { moveTo(862f, 478f); lineTo(874f, 494f); lineTo(850f, 494f); close() }, p); c.restore() }
            c.drawText("ANSWER", 772f, 714f, ink(24f, white))
            p.color = white; c.drawPath(arrowPath(846f, 1043f, 160f, 252f, -52f), p)
            // the handset and its cord
            s.color = 0xFFC8A414.toInt(); s.strokeWidth = 18f; c.drawPath(Path().apply { moveTo(122f, 1160f); quadTo(126f, 1230f, 210f, 1232f) }, s)
            val h = Path().apply { moveTo(122f, 480f); cubicTo(220f, 480f, 236f, 590f, 206f, 690f); cubicTo(186f, 760f, 186f, 850f, 210f, 930f); cubicTo(250f, 1080f, 210f, 1190f, 122f, 1190f)
                cubicTo(30f, 1190f, 0f, 1080f, 34f, 930f); cubicTo(56f, 850f, 56f, 760f, 38f, 690f); cubicTo(8f, 590f, 26f, 480f, 122f, 480f); close() }
            cast(c, p, s, h, 480f, 1190f, pink, 0xFFA01C68.toInt())
            c.save(); c.rotate(-90f, 122f, 840f); c.drawText("LIFT", 122f, 852f, ink(34f, 0xFFFFD0EC.toInt())); c.restore()
        },
    )
}

/** The sudoku pad, from a photo: a blue two-handled pad with a lilac direction pad, four lilac buttons, two yellow ones and a white
 *  disc in the middle. Which button does what follows the order of MAME's inputs. */
private fun sudokuPad(): HhSkin {
    val blue = 0xFF2458D8.toInt(); val edge = 0xFF1434A0.toInt(); val lilac = 0xFFA488D8.toInt(); val deep = 0xFF142C78.toInt(); val gold = 0xFFF4B81C.toInt(); val pale = 0xFFDCE6FF.toInt()
    fun round(x: Float, y: Float, bit: Int, t: String, above: Boolean) = Control(Kind.BUTTON, x, y, 44f, color = lilac, base = edge, bit = bit, label = t, labelSize = 25f, labelColor = pale, labelAbove = above)
    return HhSkin(
        1000f, 800f, BACKDROP, screen = RectF(), bezel = 0, bezelPad = 0f, menu = PointF(500f, 330f),
        controls = listOf(
            Control(Kind.STICK, 196f, 236f, 112f, color = lilac, base = deep, pad = Pad.WEDGES, eightWay = false),
            round(744f, 196f, 0x40, "HIGHER", true), round(876f, 196f, 0x80, "PENCIL", true), round(744f, 316f, 0x100, "LOWER", false), round(876f, 316f, 0x200, "OK", false),
            Control(Kind.BUTTON, 414f, 210f, 26f, bw = 104f, bh = 52f, form = Form.OVAL, color = gold, bit = 0x10, tilt = -30f)),
        drawBody = { c, p, s ->
            s.color = 0xFF0A0A0C.toInt(); s.strokeWidth = 18f; c.drawPath(Path().apply { moveTo(500f, 120f); quadTo(500f, 50f, 540f, 0f) }, s)
            val o = Path().apply { addOval(270f, 90f, 730f, 610f, Path.Direction.CW)
                op(Path().apply { moveTo(40f, 210f); cubicTo(60f, 420f, 0f, 560f, 24f, 690f); cubicTo(44f, 780f, 150f, 780f, 200f, 690f); cubicTo(250f, 590f, 290f, 480f, 340f, 420f); lineTo(340f, 200f); close() }, Path.Op.UNION)
                op(Path().apply { moveTo(960f, 210f); cubicTo(940f, 420f, 1000f, 560f, 976f, 690f); cubicTo(956f, 780f, 850f, 780f, 800f, 690f); cubicTo(750f, 590f, 710f, 480f, 660f, 420f); lineTo(660f, 200f); close() }, Path.Op.UNION)
                op(Path().apply { addCircle(196f, 236f, 176f, Path.Direction.CW) }, Path.Op.UNION); op(Path().apply { addCircle(810f, 250f, 176f, Path.Direction.CW) }, Path.Op.UNION) }
            cast(c, p, s, o, 60f, 780f, blue, edge)
            s.color = 0x50142C78; s.strokeWidth = 5f; c.drawCircle(196f, 236f, 150f, s); c.drawCircle(810f, 256f, 162f, s); c.drawCircle(500f, 330f, 150f, s)
            p.color = deep; for (i in 0 until 16) { val a = Math.toRadians(i * 22.5); c.drawCircle(500f + 196f * Math.cos(a).toFloat(), 340f + 210f * Math.sin(a).toFloat(), 5f, p) }
            p.color = 0xFFF6F8FC.toInt(); c.drawCircle(500f, 330f, 88f, p)
            // the power button: only drawn
            c.save(); c.rotate(30f, 586f, 210f); p.color = 0xFF94700C.toInt(); c.drawOval(534f, 190f, 638f, 242f, p); p.color = gold; c.drawOval(534f, 184f, 638f, 236f, p); c.restore()
            c.drawText("MENU", 394f, 164f, ink(26f, pale))
        },
    )
}
