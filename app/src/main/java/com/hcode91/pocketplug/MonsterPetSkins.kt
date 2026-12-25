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
 * Skins of the monster-raising pets and the other machines added with them. None of them had a photo to go by yet: the
 * layouts (which button is where, and its colour) follow descriptions and MAME's layouts, the cases are our own.
 * No makers' names, game logos or characters.
 */
internal fun monsterPetSkin(id: String): HhSkin? = when (id) {
    "digimon" -> cagePet(0xFF7C4A2E, 0xFF4E2C1A, 0xFFC9A56A, 0xFFE8B83A)
    "digimonv2" -> cagePet(0xFF4A4E58, 0xFF24262C, 0xFFB9BEC8, 0xFFD8DCE4)
    "digimonv3" -> cagePet(0xFF2348A8, 0xFF122660, 0xFFF0C82A, 0xFFF0C82A)
    "digicolr" -> cagePet(0xFF8E9298, 0xFF585C64, 0xFFD8DCE2, 0xFFD8443A, colour = true)
    "discpal" -> friendsPocket(0xFFD8262C, 0xFF8E1016, 0xFF17181C, 0xFFF6C62A, "A", "B")
    "disppal" -> friendsPocket(0xFFF08CC0, 0xFFB85A90, 0xFF8A5AB4, 0xFFFFF0FA, "\u2605", "\u2665")
    "dinothun" -> blasterSaber()
    "dmbtjunc" -> junctionConsole()
    "ditto" -> fourCorners()
    "dimension" -> feetAndInches()
    else -> globePhoneSkin(id)
}

private fun print(size: Float, color: Int = Color.WHITE, align: Paint.Align = Paint.Align.CENTER) =
    Paint(Paint.ANTI_ALIAS_FLAG).apply { textAlign = align; typeface = Typeface.DEFAULT_BOLD; textSize = size; this.color = color }

private fun moulded(c: Canvas, p: Paint, s: Paint, o: Path, top: Float, bottom: Float, body: Int, edge: Int) {
    c.save(); c.translate(8f, 14f); p.color = 0x55000000; c.drawPath(o, p); c.restore()
    p.color = body; c.drawPath(o, p)
    p.color = Color.BLACK; p.shader = LinearGradient(0f, top, 0f, bottom, intArrayOf(0x34FFFFFF, 0x00FFFFFF, 0x30000000), null, Shader.TileMode.CLAMP); c.drawPath(o, p); p.shader = null
    s.color = edge; s.strokeWidth = 6f; c.drawPath(o, s)
}

/** The monster pets: a wide little case built like a brick cage, the window in the middle and the keys A, B and C under
 *  each other on its right. */
private fun cagePet(body: Long, edge: Long, bars: Long, key: Long, colour: Boolean = false): HhSkin {
    val e = edge.toInt(); val b = bars.toInt()
    val screen = if (colour) RectF(262f, 142f, 742f, 622f) else RectF(262f, 149f, 742f, 615f)
    val at = listOf(205f, 370f, 535f)
    return HhSkin(
        1000f, 760f, 0xFF15121C.toInt(), screen = screen, bezel = 0xFF121214.toInt(), bezelPad = 14f, menu = PointF(120f, 122f),
        controls = at.mapIndexed { i, y -> Control(Kind.BUTTON, 872f, y, 54f, color = key.toInt(), base = e, bit = 1 shl i, label = "ABC"[i].toString(), labelSize = 34f, labelColor = b) },
        drawBody = { c, p, s ->
            val o = Path().apply { addRoundRect(18f, 40f, 982f, 730f, 70f, 70f, Path.Direction.CW)
                op(Path().apply { addRoundRect(200f, 14f, 800f, 90f, 24f, 24f, Path.Direction.CW) }, Path.Op.UNION) }
            moulded(c, p, s, o, 14f, 730f, body.toInt(), e)
            // the brickwork
            c.save(); c.clipPath(o); s.color = e; s.strokeWidth = 5f
            for (r in 0 until 10) { val y = 50f + r * 70f; c.drawLine(0f, y, 1000f, y, s)
                for (k in 0 until 9) { val x = (if (r % 2 == 0) 0f else 62f) + k * 125f; c.drawLine(x, y, x, y + 70f, s) } }
            c.restore()
            // the frame round the window with the bars of the cage either side of it
            p.color = e; c.drawRoundRect(212f, 92f, 792f, 672f, 34f, 34f, p)
            s.color = b; s.strokeWidth = 7f; c.drawRoundRect(212f, 92f, 792f, 672f, 34f, 34f, s)
            p.color = e; c.drawRoundRect(808f, 128f, 936f, 652f, 40f, 40f, p)
            p.color = e; c.drawRoundRect(66f, 176f, 190f, 640f, 30f, 30f, p)
            for (i in 0 until 3) { val x = 88f + i * 32f; p.color = b; c.drawRoundRect(x, 190f, x + 16f, 626f, 8f, 8f, p); p.color = 0x50000000; c.drawRect(x + 10f, 194f, x + 16f, 622f, p) }
            // the loop of the ball chain and the two contacts it links up with
            s.color = b; s.strokeWidth = 12f; c.drawCircle(120f, 122f, 34f, s)
            for (x in listOf(440f, 520f)) { p.color = 0xFFC8A040.toInt(); c.drawRoundRect(x, 6f, x + 40f, 30f, 5f, 5f, p) }
        },
    )
}

/** The two pocket consoles with twelve games and a colour screen: a stick on the left, two buttons on the right, a pause key. */
private fun friendsPocket(body: Long, edge: Long, panel: Long, trim: Long, first: String, second: String): HhSkin {
    val pan = panel.toInt(); val tr = trim.toInt()
    return HhSkin(
        1640f, 860f, 0xFF0C0C10.toInt(), screen = RectF(440f, 130f, 1200f, 700f), bezel = 0xFF08080A.toInt(), bezelPad = 12f, menu = PointF(820f, 776f), landscape = true,
        controls = listOf(
            Control(Kind.STICK, 226f, 430f, 138f, color = tr, base = 0xFF101116.toInt(), knob = 0.62f, eightWay = true),
            Control(Kind.BUTTON, 1366f, 520f, 84f, bw = 168f, bh = 168f, form = Form.PILL, color = tr, base = 0xFF101116.toInt(), bit = 0x10, face = first, faceSize = 78f, faceColor = pan),
            Control(Kind.BUTTON, 1500f, 340f, 74f, bw = 148f, bh = 148f, form = Form.PILL, color = tr, base = 0xFF101116.toInt(), bit = 0x20, face = second, faceSize = 68f, faceColor = pan),
            Control(Kind.BUTTON, 1354f, 716f, 30f, bw = 170f, bh = 60f, form = Form.PILL, color = pan, bit = 0x40, label = "PAUSE", labelSize = 28f, labelAbove = false)),
        drawBody = { c, p, s ->
            val o = Path().apply { addOval(RectF(16f, 30f, 640f, 830f), Path.Direction.CW)
                op(Path().apply { addOval(RectF(1000f, 30f, 1624f, 830f), Path.Direction.CW) }, Path.Op.UNION)
                op(Path().apply { addRoundRect(300f, 30f, 1340f, 830f, 60f, 60f, Path.Direction.CW) }, Path.Op.UNION) }
            moulded(c, p, s, o, 30f, 830f, body.toInt(), edge.toInt())
            p.color = pan; c.drawRoundRect(398f, 84f, 1242f, 822f, 70f, 70f, p)
            s.color = tr; s.strokeWidth = 7f; c.drawRoundRect(398f, 84f, 1242f, 822f, 70f, 70f, s)
            p.color = edge.toInt(); c.drawCircle(226f, 430f, 168f, p)
            for (i in 0 until 5) c.drawRoundRect(140f + i * 38f, 650f, 158f + i * 38f, 740f - abs2(i) * 14f, 9f, 9f, p)
        },
    )
}
private fun abs2(i: Int) = kotlin.math.abs(i - 2)

/** Thunder Action's weapon: a blaster that unfolds into a saber. The TV is what it is aimed at. */
private fun blasterSaber(): HhSkin = HhSkin(
    1000f, 660f, 0xFF0B0814.toInt(), screen = RectF(), bezel = 0, bezelPad = 0f, menu = PointF(-1f, -1f),
    controls = listOf(
        Control(Kind.SWITCH, 175f, 330f, 56f, color = 0xFFE8C22A.toInt(), base = 0xFF14151A.toInt(), option = 0, positions = listOf("GUN", "SABER"), labelSize = 28f),
        Control(Kind.BUTTON, 175f, 520f, 60f, bw = 260f, bh = 110f, color = 0xFFD8482A.toInt(), bit = 4, face = "RELOAD", faceSize = 46f),
        Control(Kind.BUTTON, 500f, 520f, 60f, bw = 280f, bh = 150f, form = Form.ARROW_LEFT, color = 0xFF3AA0E8.toInt(), bit = 0x20, face = "CUT", faceSize = 44f),
        Control(Kind.BUTTON, 815f, 520f, 60f, bw = 280f, bh = 150f, form = Form.ARROW_RIGHT, color = 0xFF3AA0E8.toInt(), bit = 0x80, face = "CUT", faceSize = 44f),
        Control(Kind.BUTTON, 500f, 360f, 38f, bw = 250f, bh = 76f, form = Form.PILL, color = 0xFF2E7A48.toInt(), bit = 1, face = "START", faceSize = 34f),
        Control(Kind.BUTTON, 815f, 360f, 38f, bw = 250f, bh = 76f, form = Form.PILL, color = 0xFF4A4E5A.toInt(), bit = 2, face = "MUSIC", faceSize = 34f)),
    drawBody = { c, p, s ->
        c.drawText("BLASTER: TAP THE TV TO SHOOT", 500f, 40f, print(38f, 0xFFE8E4F0.toInt()))
        // the weapon lying across the top: a blade, a guard and the grip
        val red = 0xFFC8242C.toInt(); val gold = 0xFFE8C22A.toInt()
        val blade = Path().apply { moveTo(60f, 160f); lineTo(150f, 112f); lineTo(600f, 112f); lineTo(600f, 208f); lineTo(150f, 208f); close() }
        p.color = 0xFFCDD4DE.toInt(); c.drawPath(blade, p); p.color = 0xFF97A0AE.toInt(); c.drawRect(150f, 160f, 600f, 208f, p); s.color = 0xFF5C6472.toInt(); s.strokeWidth = 5f; c.drawPath(blade, s)
        p.color = red; c.drawRoundRect(570f, 84f, 740f, 236f, 26f, 26f, p); p.color = gold; c.drawRoundRect(594f, 70f, 634f, 250f, 14f, 14f, p)
        p.color = 0xFF22242A.toInt(); c.drawRoundRect(730f, 122f, 940f, 198f, 30f, 30f, p); p.color = 0xFF3C4048.toInt(); for (i in 0 until 6) c.drawRect(760f + i * 28f, 126f, 772f + i * 28f, 194f, p)
        p.color = gold; c.drawCircle(690f, 160f, 24f, p); p.color = red; c.drawRoundRect(930f, 108f, 966f, 212f, 14f, 14f, p)
    },
)

/** Battle Junction: a console between two players with three coloured keys each. */
private fun junctionConsole(): HhSkin {
    val cols = intArrayOf(0xFFE03A34.toInt(), 0xFF36B45A.toInt(), 0xFF3478E0.toInt())
    fun key(x: Float, y: Float, bit: Int, n: Int, label: String) = Control(Kind.BUTTON, x, y, 62f, color = cols[n], base = 0xFF14161C.toInt(), bit = bit, label = label, labelSize = 32f, labelColor = 0xFFE8ECF4.toInt())
    return HhSkin(
        1000f, 720f, 0xFF0B0814.toInt(), screen = RectF(), bezel = 0, bezelPad = 0f, menu = PointF(500f, 128f),
        controls = listOf(
            key(132f, 380f, 2, 1, "\u25C0"), key(263f, 480f, 1, 0, "OK"), key(394f, 380f, 4, 2, "\u25B6"),
            key(606f, 380f, 0x20, 1, "\u25C0"), key(737f, 480f, 0x10, 0, "OK"), key(868f, 380f, 0x40, 2, "\u25B6")),
        drawBody = { c, p, s ->
            p.color = 0xFF0A0A0C.toInt(); c.drawRect(478f, 0f, 522f, 60f, p)
            val o = Path().apply { addRoundRect(14f, 40f, 986f, 690f, 90f, 90f, Path.Direction.CW) }
            moulded(c, p, s, o, 40f, 690f, 0xFF3A4660.toInt(), 0xFF1C2438.toInt())
            for ((k, l) in listOf(36f, 510f).withIndex()) { p.color = 0xFF242C40.toInt(); c.drawRoundRect(l, 210f, l + 454f, 640f, 70f, 70f, p)
                s.color = 0xFFE89A2A.toInt(); s.strokeWidth = 6f; c.drawRoundRect(l, 210f, l + 454f, 640f, 70f, 70f, s)
                c.drawText("PLAYER ${k + 1}", l + 227f, 272f, print(32f, 0xFFE89A2A.toInt())) }
            // the place for the pocket monster it can be linked with
            p.color = 0xFF1A2030.toInt(); c.drawRoundRect(400f, 70f, 600f, 186f, 24f, 24f, p); s.color = 0xFF5A6884.toInt(); s.strokeWidth = 5f; c.drawRoundRect(400f, 70f, 600f, 186f, 24f, 24f, s)
        },
    )
}

/** The pocket pattern game: a small square with a big coloured button and a light in each corner. */
private fun fourCorners(): HhSkin {
    class K(val x: Float, val y: Float, val col: Int, val a: String, val b: String)
    val ks = listOf(K(270f, 300f, 0xFFE8C820.toInt(), "GAME 1", "BEGINNER"), K(270f, 740f, 0xFF3458C8.toInt(), "GAME 2", "AMATEUR"),
        K(730f, 740f, 0xFFE07820.toInt(), "LAST", "EXPERT"), K(730f, 300f, 0xFFD02838.toInt(), "AGAIN", "CHAMP"))
    return HhSkin(
        1000f, 1060f, 0xFF20222A.toInt(), screen = RectF(), bezel = 0, bezelPad = 0f, menu = PointF(500f, 520f),
        controls = ks.mapIndexed { i, k -> Control(Kind.BUTTON, k.x, k.y, 128f, color = k.col, base = 0xFF0E0F12.toInt(), bit = 0x10 shl i) },
        leds = ks.mapIndexed { i, k -> Led(LedKind.ROUND, 0, i, if (k.x < 500f) 434f else 566f, if (k.y < 500f) 420f else 620f, 24f) },
        drawBody = { c, p, s ->
            val o = Path().apply { addRoundRect(24f, 60f, 976f, 1020f, 150f, 150f, Path.Direction.CW) }
            s.color = 0xFFB4B8C0.toInt(); s.strokeWidth = 16f; c.drawCircle(500f, 50f, 36f, s)
            moulded(c, p, s, o, 60f, 1020f, 0xFF1B1C22.toInt(), 0xFF44474F.toInt())
            s.color = 0xFF9A9EA8.toInt(); s.strokeWidth = 5f; c.drawRoundRect(62f, 98f, 938f, 982f, 122f, 122f, s)
            for (k in ks) { val y = if (k.y < 500f) k.y - 150f else k.y + 172f
                c.drawText("${k.a} / ${k.b}", k.x + (if (k.x < 500f) 14f else -14f), y, print(29f, 0xFFD8DCE4.toInt())) }
            p.color = 0xFF2A2C34.toInt(); c.drawRoundRect(400f, 380f, 600f, 660f, 40f, 40f, p)
        },
    )
}

/** The Dimension: a builder's calculator that counts in feet, inches and sixteenths, with eight red digits. */
private fun feetAndInches(): HhSkin {
    val dark = 0xFF1C1E22.toInt(); val cream = 0xFFEDE6D2.toInt(); val brown = 0xFF6A4A2E.toInt(); val orange = 0xFFE07A24.toInt()
    val faces = listOf(listOf("0", ".", "+/\u2212", "="), listOf("1", "2", "3", "+"), listOf("4", "5", "6", "\u2212"), listOf("7", "8", "9", "\u00D7"), listOf("\u03C0", "\u221A", "x\u00B2", "\u00F7"), listOf("FDM", "STO", "RCL", "CE/C"))
    return HhSkin(
        1000f, 1780f, 0xFF16181C.toInt(), screen = RectF(), bezel = 0, bezelPad = 0f, menu = PointF(500f, 90f),
        controls = faces.flatMapIndexed { row, f -> f.mapIndexed { col, t ->
            val num = row in 0..3 && col < 3
            Control(Kind.BUTTON, 185f + col * 210f, 1600f - row * 185f, 60f, bw = 168f, bh = 126f, color = if (num) cream else if (row == 5) brown else orange, bit = 1 shl (row * 4 + col),
                face = t, faceSize = if (t.length > 2) 42f else 66f, faceColor = if (num) dark else Color.WHITE, shine = false) } },
        leds = (0 until 8).flatMap { r -> val x = 850f - r * 100f; listOf(Led(LedKind.DIGIT, r, 0, x, 330f, 118f), Led(LedKind.ROUND, r, 7, x + 48f, 384f, 8f)) },
        drawBody = { c, p, s ->
            val o = Path().apply { addRoundRect(24f, 24f, 976f, 1756f, 70f, 70f, Path.Direction.CW) }
            moulded(c, p, s, o, 24f, 1756f, 0xFF3A3D44.toInt(), 0xFF6A6E78.toInt())
            p.color = 0xFF120406.toInt(); c.drawRoundRect(70f, 220f, 930f, 440f, 24f, 24f, p); s.color = 0xFF0A0A0C.toInt(); s.strokeWidth = 8f; c.drawRoundRect(70f, 220f, 930f, 440f, 24f, 24f, s)
            c.drawText("FEET  \u00B7  INCHES  \u00B7  16THS", 500f, 192f, print(36f, 0xFFD8B070.toInt()))
            // a rule along the foot of the display
            p.color = 0xFFD8B070.toInt(); c.drawRect(70f, 470f, 930f, 526f, p); p.color = dark
            for (i in 0..64) { val x = 90f + i * 12.8f; c.drawRect(x, 470f, x + 3f, 470f + (if (i % 16 == 0) 44f else if (i % 8 == 0) 34f else if (i % 4 == 0) 26f else 16f), p) }
        },
    )
}
