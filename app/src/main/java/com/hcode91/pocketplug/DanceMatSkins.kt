package com.hcode91.pocketplug

import android.graphics.Canvas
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

/*
 * Dance mats that plug into a TV, drawn as the pad under the picture ([Skin.PAD_TV]). After photos of the real
 * mats where there are any (colours, arrows, the SELECT / START corners); the characters, logos and makers' names
 * printed on them are left out. Several fingers can step at once.
 */
internal fun danceMatSkin(id: String): HhSkin = when (id) {
    "dancmix3" -> eightArrowMat()
    "dbdancem" -> lightStreakMat()
    "ddmmeg12" -> ringMats()
    "ddmsup" -> dottedMat()
    "ddr33v" -> blackMat()
    "ddrdismx" -> flowerMat(0xFFE01880, listOf(0xFF2E5AD8, 0xFFF08A1E, 0xFF3AA84C, 0xFFE8C81E, 0xFF8A3CC8), 0xFFF03C96, 0xFF2AA0F0, 0xFFFFD21E)
    "ddrstraw" -> flowerMat(0xFFD83C86, listOf(0xFFF26CA8, 0xFFF584B8, 0xFFF26CA8, 0xFFF584B8, 0xFFF26CA8), 0xFF6CCBF0, 0xFF6CCBF0, 0xFFF0D040)
    "ddrfammt" -> familyMats()
    else -> athleticsMats()
}

private fun Long.argb() = toInt()
private const val BACK = 0xFF0B0814L

private fun word(size: Float, color: Long) = Paint(Paint.ANTI_ALIAS_FLAG).apply { textAlign = Paint.Align.CENTER; typeface = Typeface.DEFAULT_BOLD; textSize = size; this.color = color.toInt() }

private fun arrow(form: Form, x: Float, y: Float, size: Float, color: Long, bit: Int) =
    Control(Kind.BUTTON, x, y, size / 2, bw = size, bh = size, form = form, color = color.toInt(), bit = bit)

private fun oval(x: Float, y: Float, w: Float, h: Float, color: Long, bit: Int, face: String, faceColor: Long = 0xFFFFFFFF, size: Float = 34f) =
    Control(Kind.BUTTON, x, y, h / 2, bw = w, bh = h, form = Form.PILL, color = color.toInt(), bit = bit, face = face, faceSize = size, faceColor = faceColor.toInt())

/** the vinyl sheet: a coloured hem round a printed middle, with a shine across it */
private fun sheet(c: Canvas, p: Paint, r: RectF, rad: Float, hem: Long, top: Long, bottom: Long) {
    p.color = 0x55000000; c.drawRoundRect(r.left + 8f, r.top + 12f, r.right + 8f, r.bottom + 12f, rad, rad, p)
    p.color = hem.toInt(); c.drawRoundRect(r, rad, rad, p)
    p.shader = LinearGradient(r.left, r.top, r.right, r.bottom, top.toInt(), bottom.toInt(), Shader.TileMode.CLAMP)
    c.drawRoundRect(r.left + 16f, r.top + 16f, r.right - 16f, r.bottom - 16f, rad * 0.8f, rad * 0.8f, p); p.shader = null
    p.color = 0x12FFFFFF; val shine = Path().apply { moveTo(r.left + r.width() * 0.2f, r.top + 16f); lineTo(r.left + r.width() * 0.42f, r.top + 16f); lineTo(r.left + r.width() * 0.2f, r.bottom - 16f); lineTo(r.left + 16f, r.bottom - 16f); lineTo(r.left + 16f, r.top + r.height() * 0.6f); close() }
    c.drawPath(shine, p)
}

/** Venom's mat for Mix Party 3 (no photo yet, so a plain one): all nine squares are used by the games. */
private fun eightArrowMat(): HhSkin {
    val xs = floatArrayOf(190f, 500f, 810f); val ys = floatArrayOf(300f, 565f, 830f)
    val hot = 0xFFF03060L; val blue = 0xFF2C9CF0L; val lime = 0xFF8AD02CL
    return HhSkin(
        1000f, 1010f, BACK.argb(), screen = RectF(), bezel = 0, bezelPad = 0f, menu = PointF(500f, 90f),
        controls = listOf(
            oval(200f, 90f, 230f, 76f, 0xFF5A6070, 0x200, "SELECT"), oval(800f, 90f, 230f, 76f, 0xFFE8A01E, 0x100, "START"),
            arrow(Form.ARROW_UL, xs[0], ys[0], 196f, lime, 0x20), arrow(Form.ARROW_UP, xs[1], ys[0], 190f, hot, 0x02), arrow(Form.ARROW_UR, xs[2], ys[0], 196f, lime, 0x40),
            arrow(Form.ARROW_LEFT, xs[0], ys[1], 190f, blue, 0x10), Control(Kind.BUTTON, xs[1], ys[1], 80f, bw = 160f, bh = 160f, form = Form.PILL, color = 0xFF3A3F4C.toInt(), bit = 0x400), arrow(Form.ARROW_RIGHT, xs[2], ys[1], 190f, blue, 0x80),
            arrow(Form.ARROW_DL, xs[0], ys[2], 196f, lime, 0x08), arrow(Form.ARROW_DOWN, xs[1], ys[2], 190f, hot, 0x04), arrow(Form.ARROW_DR, xs[2], ys[2], 196f, lime, 0x01)),
        drawBody = { c, p, _ ->
            sheet(c, p, RectF(20f, 20f, 980f, 985f), 40f, 0xFF15171E, 0xFF2A2E3A, 0xFF1A1C24)
            for (y in ys) for (x in xs) { p.color = 0xFF10121A.toInt(); c.drawRoundRect(x - 142f, y - 122f, x + 142f, y + 122f, 26f, 26f, p) }
        },
    )
}

/** Double Dance Mania - Techno Light Edition, from the photo: one wide blue and purple sheet full of light streaks for two
 *  dancers, with a red, a yellow, a green and a light-blue arrow each; the two ovals and the control box sit in front. */
private fun lightStreakMat(): HhSkin {
    fun side(x: Float, shift: Int) = listOf(
        arrow(Form.ARROW_UP, x, 205f, 205f, 0xFFF4D22C, 0x10 shl shift), arrow(Form.ARROW_LEFT, x - 215f, 420f, 205f, 0xFFF0502C, 0x40 shl shift),
        arrow(Form.ARROW_RIGHT, x + 215f, 420f, 205f, 0xFF5AC83C, 0x80 shl shift), arrow(Form.ARROW_DOWN, x, 635f, 205f, 0xFF4CC8F0, 0x20 shl shift))
    return HhSkin(
        1400f, 960f, BACK.argb(), screen = RectF(), bezel = 0, bezelPad = 0f, menu = PointF(700f, 90f),
        controls = side(355f, 0) + side(1045f, 8) + listOf(oval(560f, 852f, 220f, 84f, 0xFF2E6CE0, 0x04, "SELECT"), oval(840f, 852f, 220f, 84f, 0xFF2EB45A, 0x08, "START")),
        drawBody = { c, p, _ ->
            sheet(c, p, RectF(16f, 16f, 1384f, 940f), 36f, 0xFF1C1A5A, 0xFF1C3CB4, 0xFF6A1EA0)
            c.save(); c.clipRect(32f, 32f, 1368f, 924f)
            for (i in 0 until 26) {                                        // the streaks of light
                val a = Math.toRadians(i * 360.0 / 26 + (i * 37 % 11)); val r0 = 120f + i * 53 % 160; val r1 = 520f + i * 91 % 420
                p.color = (listOf(0x44FFFFFF, 0x4466D8FF, 0x44FF7AE8, 0x33FFF08A)[i % 4]); p.strokeWidth = 4f + i % 5 * 4f
                c.drawLine(700f + r0 * Math.cos(a).toFloat(), 420f + r0 * 0.7f * Math.sin(a).toFloat(), 700f + r1 * Math.cos(a).toFloat(), 420f + r1 * 0.7f * Math.sin(a).toFloat(), p)
            }
            c.restore()
            for (x in listOf(355f, 1045f)) { p.shader = RadialGradient(x, 420f, 130f, 0xAAE8F4FF.toInt(), 0x00FFFFFF, Shader.TileMode.CLAMP); c.drawCircle(x, 420f, 130f, p); p.shader = null }
            p.color = 0xFF141418.toInt(); c.drawRoundRect(395f, 786f, 1005f, 918f, 60f, 60f, p); p.color = 0xFF2C2D34.toInt(); c.drawRoundRect(405f, 792f, 995f, 906f, 54f, 54f, p)
        },
    )
}

/** the eight arrows of a Senario mat round (x, y); [p2] for the second dancer's bits */
private fun senario(x: Float, y: Float, gap: Float, size: Float, straight: Long, corner: Long, p2: Boolean): List<Control> {
    val b = if (p2) intArrayOf(16, 19, 17, 18, 20, 21, 22, 23) else intArrayOf(0, 3, 1, 2, 6, 7, 8, 9)
    val f = listOf(Form.ARROW_UP to (0f to -1f), Form.ARROW_DOWN to (0f to 1f), Form.ARROW_LEFT to (-1f to 0f), Form.ARROW_RIGHT to (1f to 0f),
        Form.ARROW_UL to (-1f to -1f), Form.ARROW_UR to (1f to -1f), Form.ARROW_DL to (-1f to 1f), Form.ARROW_DR to (1f to 1f))
    return f.mapIndexed { i, (form, d) -> arrow(form, x + d.first * gap, y + d.second * gap, if (i < 4) size else size * 1.04f, if (i < 4) straight else corner, 1 shl b[i]) }
}

/** Double Dance Mania: Mega 12, from the box: two blue mats, each with an orange-red ring in the middle and silver
 *  triangles round it. */
private fun ringMats(): HhSkin = HhSkin(
    1400f, 900f, BACK.argb(), screen = RectF(), bezel = 0, bezelPad = 0f, menu = PointF(700f, 70f),
    controls = senario(350f, 510f, 212f, 176f, 0xFFE8604A, 0xFF4A8CE8, false) + senario(1050f, 510f, 212f, 176f, 0xFFE8604A, 0xFF4A8CE8, true) +
        listOf(oval(560f, 78f, 190f, 66f, 0xFF3C6A9C, 0x10, "BACK"), oval(840f, 78f, 190f, 66f, 0xFFE8522C, 0x20, "START")),
    drawBody = { c, p, s ->
        sheet(c, p, RectF(16f, 16f, 1384f, 885f), 34f, 0xFF0A2C50, 0xFF155E92, 0xFF0C3258)
        s.color = 0x55A8DCFF; s.strokeWidth = 3f; c.drawLine(700f, 150f, 700f, 870f, s)
        for (x in listOf(350f, 1050f)) {
            p.color = 0xFFC4CCD6.toInt()
            for (i in 0 until 8) { c.save(); c.rotate(i * 45f, x, 510f); val far = if (i % 2 == 0) 318f else 402f
                c.drawPath(Path().apply { moveTo(x, 510f - 88f); lineTo(x - 112f, 510f - far + 46f); lineTo(x - 78f, 510f - far); lineTo(x + 78f, 510f - far); lineTo(x + 112f, 510f - far + 46f); close() }, p); c.restore() }
            p.color = 0xFF0C3258.toInt(); c.drawCircle(x, 510f, 104f, p); p.color = 0xFFE8522C.toInt(); c.drawCircle(x, 510f, 92f, p); p.color = 0xFFF6E8DC.toInt(); c.drawCircle(x, 510f, 58f, p); p.color = 0xFFE8522C.toInt(); c.drawCircle(x, 510f, 44f, p)
        }
    },
)

/** Double Dance Mania: Supreme, from the photo: a wide dark-blue dotted sheet, SELECT and START at the top left, white
 *  chevrons for the four ways and pink arrows on blue squares in the corners. */
private fun dottedMat(): HhSkin = HhSkin(
    1400f, 900f, BACK.argb(), screen = RectF(), bezel = 0, bezelPad = 0f, menu = PointF(1310f, 78f),
    controls = senario(350f, 510f, 212f, 176f, 0xFFF2F6FF, 0xFFF08CB4, false) + senario(1050f, 510f, 212f, 176f, 0xFFF2F6FF, 0xFFF08CB4, true) +
        listOf(oval(190f, 78f, 210f, 66f, 0xFF2A56C8, 0x10, "SELECT"), oval(450f, 78f, 210f, 66f, 0xFF2A56C8, 0x20, "START")),
    drawBody = { c, p, s ->
        sheet(c, p, RectF(16f, 16f, 1384f, 885f), 60f, 0xFF10122E, 0xFF1A2280, 0xFF14185C)
        for (iy in 0 until 26) for (ix in 0 until 42) { val g = (iy * 7 + ix * 3) % 9; p.color = ((0x14 + g * 5) shl 24) or 0x6A8CFF; c.drawCircle(48f + ix * 32f + (iy % 2) * 16f, 44f + iy * 32f, 5f + g * 0.6f, p) }
        for (x in listOf(350f, 1050f)) {
            for (d in listOf(-1f to -1f, 1f to -1f, -1f to 1f, 1f to 1f)) { val cx = x + d.first * 212f; val cy = 510f + d.second * 212f
                p.color = 0xFF5AA0F0.toInt(); c.drawRoundRect(cx - 104f, cy - 104f, cx + 104f, cy + 104f, 28f, 28f, p); p.color = 0xFF2A60D0.toInt(); c.drawRoundRect(cx - 94f, cy - 94f, cx + 94f, cy + 94f, 22f, 22f, p) }
            s.color = 0x889AB8FF.toInt(); s.strokeWidth = 5f; c.drawCircle(x, 510f, 88f, s)
        }
    },
)

/** The DDR Game "16 bit" pad with 15 songs, from the photo: a black square with a light-blue hem, four blue arrows, BACK /
 *  SELECT and START in the top corners and little signs in the others. */
private fun blackMat(): HhSkin = HhSkin(
    1000f, 1000f, BACK.argb(), screen = RectF(), bezel = 0, bezelPad = 0f, menu = PointF(500f, 78f),
    controls = listOf(
        oval(196f, 84f, 270f, 70f, 0xFF4AB4DC, 0x10, "BACK / SELECT", 0xFF0C2430, 28f), oval(804f, 84f, 270f, 70f, 0xFF4AB4DC, 0x20, "START", 0xFF0C2430, 30f),
        arrow(Form.ARROW_UP, 500f, 268f, 250f, 0xFF2E9CD8, 0x01), arrow(Form.ARROW_LEFT, 205f, 560f, 250f, 0xFF2E9CD8, 0x02),
        arrow(Form.ARROW_RIGHT, 795f, 560f, 250f, 0xFF2E9CD8, 0x04), arrow(Form.ARROW_DOWN, 500f, 850f, 250f, 0xFF2E9CD8, 0x08)),
    drawBody = { c, p, s ->
        sheet(c, p, RectF(18f, 18f, 982f, 982f), 30f, 0xFF5ABCE0, 0xFF26261E, 0xFF14140F)
        s.color = 0x55D8D8C0; s.strokeWidth = 3f; s.pathEffect = android.graphics.DashPathEffect(floatArrayOf(10f, 9f), 0f)
        for (v in listOf(352f, 648f)) c.drawLine(v, 140f, v, 964f, s); for (v in listOf(412f, 706f)) c.drawLine(36f, v, 964f, v, s); s.pathEffect = null
        s.color = 0xFF8AD0EC.toInt(); s.strokeWidth = 12f; c.drawCircle(800f, 280f, 52f, s); c.drawCircle(800f, 280f, 20f, s)
        c.drawLine(155f, 235f, 245f, 325f, s); c.drawLine(245f, 235f, 155f, 325f, s)
        p.color = 0xFF8AD0EC.toInt(); c.drawPath(Path().apply { moveTo(200f, 795f); lineTo(262f, 902f); lineTo(138f, 902f); close() }, p)
        p.color = 0xFF33332A.toInt(); c.drawRoundRect(712f, 770f, 936f, 930f, 10f, 10f, p); p.color = 0xFF6A6A58.toInt(); for (i in 0 until 6) c.drawRect(730f, 792f + i * 22f, 918f - i % 3 * 26f, 799f + i * 22f, p)
        p.color = 0xFF0E4A6A.toInt(); c.drawCircle(500f, 560f, 132f, p); p.color = 0xFFD8542C.toInt(); c.drawCircle(500f, 560f, 112f, p); p.color = 0xFF14140F.toInt(); c.drawCircle(500f, 560f, 92f, p)
        s.color = 0xFFF2F2EA.toInt(); s.strokeWidth = 16f; c.drawArc(450f, 510f, 550f, 610f, 30f, 260f, false, s)
    },
)

/** The Majesco mats, from photos: a five-petalled flower with a coloured hem, four arrows and two stars at the top for
 *  SELECT and START. */
private fun flowerMat(hem: Long, petals: List<Long>, upDown: Long, leftRight: Long, star: Long): HhSkin {
    fun starPath(x: Float, y: Float, r: Float) = Path().apply {
        for (i in 0 until 10) {
            val a = Math.toRadians(-90.0 + i * 36); val d = if (i % 2 == 0) r else r * 0.5f
            val px = x + d * Math.cos(a).toFloat(); val py = y + d * Math.sin(a).toFloat()
            if (i == 0) moveTo(px, py) else lineTo(px, py)
        }
        close()
    }
    return HhSkin(
        1000f, 1010f, BACK.argb(), screen = RectF(), bezel = 0, bezelPad = 0f, menu = PointF(500f, 505f),
        controls = listOf(
            Control(Kind.BUTTON, 228f, 236f, 100f, bw = 200f, bh = 200f, form = Form.PILL, color = star.toInt(), bit = 0x04, clear = true),
            Control(Kind.BUTTON, 772f, 236f, 100f, bw = 200f, bh = 200f, form = Form.PILL, color = star.toInt(), bit = 0x08, clear = true),
            arrow(Form.ARROW_UP, 500f, 245f, 230f, upDown, 0x10), arrow(Form.ARROW_LEFT, 215f, 520f, 230f, leftRight, 0x40),
            arrow(Form.ARROW_RIGHT, 785f, 520f, 230f, leftRight, 0x80), arrow(Form.ARROW_DOWN, 500f, 790f, 230f, upDown, 0x20)),
        drawBody = { c, p, _ ->
            val at = (0 until 5).map { val a = Math.toRadians(-90.0 + it * 72); 500f + 262f * Math.cos(a).toFloat() to 520f + 250f * Math.sin(a).toFloat() }
            p.color = 0xFF3A3C46.toInt(); c.drawRoundRect(420f, 8f, 580f, 90f, 26f, 26f, p); p.color = 0xFFF08A1E.toInt(); c.drawRoundRect(440f, 14f, 560f, 44f, 14f, 14f, p)     // the control box
            p.color = hem.toInt(); at.forEach { (x, y) -> c.drawCircle(x, y, 238f, p) }; c.drawCircle(500f, 520f, 300f, p)
            at.forEachIndexed { i, (x, y) -> p.shader = RadialGradient(x, y, 222f, petals[i].toInt(), blend(petals[i], hem), Shader.TileMode.CLAMP); c.drawCircle(x, y, 218f, p); p.shader = null }
            p.shader = RadialGradient(500f, 520f, 260f, intArrayOf(0xFFFFF4E0.toInt(), 0x00FFF4E0), null, Shader.TileMode.CLAMP); c.drawCircle(500f, 520f, 260f, p); p.shader = null
            for ((x, t) in listOf(228f to "SELECT", 772f to "START")) { p.color = 0x44000000; c.drawPath(starPath(x + 5f, 244f, 104f), p); p.color = star.toInt(); c.drawPath(starPath(x, 236f, 104f), p); c.drawText(t, x, 250f, word(28f, 0xFF7A3A00)) }
        },
    )
}

private fun blend(a: Long, b: Long): Int {
    fun mix(sh: Int): Int { val x = (a shr sh) and 0xFF; val y = (b shr sh) and 0xFF; return ((x * 6 + y * 4) / 10).toInt() shl sh }
    return 0xFF000000.toInt() or mix(16) or mix(8) or mix(0)
}

/** The Family Mat (no photo of the real one yet, so it borrows the look of the home mat of the time): white with a green
 *  hem, pink arrows up and down, blue ones left and right. A second mat plugs in with the switch. */
private fun familyMats(): HhSkin {
    fun side(x: Float, shift: Int) = listOf(
        arrow(Form.ARROW_UP, x, 215f, 205f, 0xFFE8287C, 0x01 shl shift), arrow(Form.ARROW_LEFT, x - 215f, 430f, 205f, 0xFF2C9CE0, 0x04 shl shift),
        arrow(Form.ARROW_RIGHT, x + 215f, 430f, 205f, 0xFF2C9CE0, 0x08 shl shift), arrow(Form.ARROW_DOWN, x, 645f, 205f, 0xFFE8287C, 0x02 shl shift))
    return HhSkin(
        1400f, 960f, BACK.argb(), screen = RectF(), bezel = 0, bezelPad = 0f, menu = PointF(1000f, 865f),
        controls = side(355f, 0) + side(1045f, 4) + listOf(Control(Kind.SWITCH, 700f, 868f, 44f, color = 0xFF2EA45A.toInt(), option = 0, positions = listOf("1", "2"), initial = 0, label = "MATS", labelSize = 30f)),
        drawBody = { c, p, s ->
            for (x in listOf(355f, 1045f)) {
                sheet(c, p, RectF(x - 335f, 18f, x + 335f, 800f), 34f, 0xFF2EA45A, 0xFFF4F4F2, 0xFFDCDCDA)
                p.color = 0xFF26262A.toInt()
                for (d in listOf(0f to -1f, 0f to 1f, -1f to 0f, 1f to 0f)) c.drawRoundRect(x + d.first * 215f - 104f, 430f + d.second * 215f - 104f, x + d.first * 215f + 104f, 430f + d.second * 215f + 104f, 20f, 20f, p)
                s.color = 0xFFE8287C.toInt(); s.strokeWidth = 14f; c.drawCircle(x, 430f, 84f, s); p.color = 0xFFF4F4F2.toInt(); c.drawCircle(x, 430f, 78f, p)
            }
            c.drawText("1", 355f, 450f, word(64f, 0xFFE8287C)); c.drawText("2", 1045f, 450f, word(64f, 0xFF2C9CE0))
        },
    )
}

/** Advance Bright's Decathlon (no photo yet, so a plain one): a running track with four arrows for each of two athletes. */
private fun athleticsMats(): HhSkin {
    fun side(x: Float, up: Int, left: Int, right: Int, down: Int) = listOf(
        arrow(Form.ARROW_UP, x, 205f, 205f, 0xFFF6C62C, up), arrow(Form.ARROW_LEFT, x - 215f, 420f, 205f, 0xFFF6F2EA, left),
        arrow(Form.ARROW_RIGHT, x + 215f, 420f, 205f, 0xFFF6F2EA, right), arrow(Form.ARROW_DOWN, x, 635f, 205f, 0xFFF6C62C, down))
    return HhSkin(
        1400f, 960f, BACK.argb(), screen = RectF(), bezel = 0, bezelPad = 0f, menu = PointF(700f, 90f),
        controls = side(355f, 0x01, 0x02, 0x04, 0x08) + side(1045f, 0x10, 0x20, 0x40, 0x180) + listOf(oval(700f, 852f, 260f, 84f, 0xFF2A4AA0, 0x200, "START")),
        drawBody = { c, p, _ ->
            sheet(c, p, RectF(16f, 16f, 1384f, 940f), 36f, 0xFF2A4AA0, 0xFFD0603A, 0xFFB44A2A)
            p.color = 0x66FFFFFF; for (i in 1 until 6) c.drawRect(32f, 32f + i * 150f, 1368f, 38f + i * 150f, p)
            for (x in listOf(355f, 1045f)) { p.color = 0xFFB44A2A.toInt(); c.drawCircle(x, 420f, 96f, p) }
            c.drawText("1P", 355f, 444f, word(70f, 0xFFF6F2EA)); c.drawText("2P", 1045f, 444f, word(70f, 0xFFF6F2EA))
        },
    )
}
