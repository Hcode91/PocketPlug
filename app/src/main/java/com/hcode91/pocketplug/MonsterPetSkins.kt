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
 * Skins of the monster-raising pets and the other machines added with them. From photos: the four pets and the pink heart-shaped
 * console. The others had none to go by yet: their layouts follow descriptions and MAME's, the cases are our own.
 * No makers' names, game logos or characters.
 */
internal fun monsterPetSkin(id: String): HhSkin? = when (id) {
    "digimon" -> cagePet(0xFF8A2C2C, 0xFF4E1414, 0xFF3A302E, 0xFF221E20)
    "digimonv2" -> cagePet(0xFFE0DED2, 0xFF9C9A8C, 0xFF2C2624, 0xFF1C1C20)
    "digimonv3" -> cagePet(0xFFF06A18, 0xFFA03C04, 0xFF2024A4, 0xFF22B464)
    "digicolr" -> cagePet(0xFF56758E, 0xFF2E4558, 0xFF2E2C2C, 0xFF1E1E22, colour = true)
    "discpal" -> friendsPocket(0xFFD8262C, 0xFF8E1016, 0xFF17181C, 0xFFF6C62A, "A", "B")
    "disppal" -> heartPocket()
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

/** The monster pets, from a photo: a wide little case of stone bricks, a cage door with a lock over the window on the left, and
 *  the keys A, B and C under each other on the right with the reset hole beside them (only drawn: it would wipe the pet). */
private fun cagePet(body: Long, edge: Long, bars: Long, key: Long, colour: Boolean = false): HhSkin {
    val e = edge.toInt(); val b = bars.toInt()
    val screen = if (colour) RectF(104f, 142f, 564f, 602f) else RectF(104f, 149f, 564f, 595f)
    val at = listOf(196f, 372f, 548f)
    return HhSkin(
        1000f, 750f, 0xFF15121C.toInt(), screen = screen, bezel = 0xFF0E1012.toInt(), bezelPad = 12f, menu = PointF(684f, 372f),
        controls = at.mapIndexed { i, y -> Control(Kind.BUTTON, 846f, y, 50f, color = key.toInt(), base = e, bit = 1 shl i) },
        drawBody = { c, p, s ->
            val o = Path().apply { moveTo(48f, 18f); lineTo(918f, 18f); lineTo(962f, 58f); lineTo(962f, 560f); lineTo(992f, 640f); quadTo(996f, 676f, 962f, 672f); lineTo(962f, 690f); lineTo(918f, 732f); lineTo(48f, 732f); lineTo(14f, 700f); lineTo(14f, 52f); close() }
            moulded(c, p, s, o, 18f, 732f, body.toInt(), e)
            // the stones: every joint is a groove with a lit edge, a little crooked
            fun joint(vararg q: Float) { for ((d, col) in listOf(0f to e, 4f to 0x60FFFFFF)) { s.color = col; s.strokeWidth = if (d == 0f) 5f else 3f
                c.drawPath(Path().apply { moveTo(q[0] + d, q[1] + d); for (k in 2 until q.size step 2) lineTo(q[k] + d, q[k + 1] + d) }, s) } }
            c.save(); c.clipPath(o)
            joint(14f, 62f, 180f, 58f, 330f, 66f, 520f, 60f, 700f, 66f, 962f, 60f); joint(14f, 688f, 200f, 692f, 420f, 684f, 640f, 692f, 962f, 686f)
            joint(130f, 62f, 122f, 104f); joint(372f, 62f, 384f, 104f); joint(612f, 62f, 606f, 240f); joint(230f, 648f, 224f, 688f); joint(480f, 648f, 492f, 688f)
            joint(606f, 240f, 962f, 236f); joint(730f, 240f, 736f, 460f); joint(736f, 460f, 962f, 456f); joint(724f, 460f, 730f, 690f); joint(640f, 560f, 730f, 556f); joint(730f, 640f, 962f, 636f)
            joint(640f, 180f, 690f, 128f); joint(662f, 212f, 640f, 236f); joint(760f, 520f, 744f, 560f); joint(930f, 300f, 962f, 330f); joint(900f, 62f, 912f, 110f, 962f, 122f); joint(780f, 640f, 770f, 688f)
            c.restore()
            // the window's well and the cage door: four bars, four teeth, the lock
            p.color = 0x40000000; c.drawRect(60f, 112f, 640f, 636f, p); p.color = body.toInt(); c.drawRect(72f, 124f, 610f, 620f, p); p.color = 0x18000000; c.drawRect(72f, 124f, 610f, 620f, p)
            fun bar(l: Float, t: Float, r: Float, d: Float, round: Float = 6f) { p.color = 0x50000000; c.drawRoundRect(l + 6f, t + 8f, r + 6f, d + 8f, round, round, p); p.color = b; c.drawRoundRect(l, t, r, d, round, round, p)
                p.color = 0x30FFFFFF; c.drawRoundRect(l + 3f, t + 3f, r - 3f, t + 9f, 3f, 3f, p) }
            bar(20f, 86f, 68f, 658f); bar(604f, 86f, 652f, 658f); bar(12f, 86f, 660f, 128f); bar(12f, 616f, 660f, 658f)
            bar(612f, 288f, 736f, 456f, 22f); s.color = 0x50000000; s.strokeWidth = 5f; c.drawRoundRect(630f, 306f, 718f, 438f, 12f, 12f, s)
            // the wells of the keys, with their letters, and the reset hole
            for ((i, y) in at.withIndex()) { p.color = body.toInt(); c.drawCircle(846f, y, 74f, p); s.color = e; s.strokeWidth = 5f; c.drawCircle(846f, y, 74f, s); p.color = 0x28000000; c.drawCircle(846f, y, 70f, p)
                c.drawText("ABC"[i].toString(), 938f, y + 12f, print(34f, if (Color.red(body.toInt()) > 200 && Color.blue(body.toInt()) > 150) 0xFF5A584E.toInt() else 0xD0FFFFFF.toInt())) }
            p.color = 0xFF101012.toInt(); c.drawCircle(766f, 462f, 15f, p)
        },
    )
}

/** The princesses' pocket console, from a photo: a broad pink heart with a small tiara, a white flower for a stick, a clear
 *  button with a star and one above it (the games call it the heart), and a white oval either side of the screen. */
private fun heartPocket(): HhSkin {
    val pale = 0xFFF0A8CC.toInt(); val rim = 0xFFC46C9C.toInt(); val rose = 0xFFE4649C.toInt(); val deep = 0xFFD03C86.toInt(); val white = 0xFFF8F4F8.toInt()
    fun gem(x: Float, y: Float, bit: Int, t: String, col: Int) = Control(Kind.BUTTON, x, y, 68f, bw = 136f, bh = 136f, form = Form.OVAL, color = 0xFFEFE6EE.toInt(), bit = bit, face = t, faceSize = 96f, faceColor = col)
    fun heart(d: Float) = Path().apply { val m = 822f
        for (g in listOf(-1f, 1f)) { val h = Path().apply { moveTo(m, 150f + d); cubicTo(m + g * 150f, 60f + d, m + g * 480f, 30f + d, m + g * (650f - d * 0.6f), 160f + d * 0.6f)
            cubicTo(m + g * (840f - d), 290f + d * 0.3f, m + g * (850f - d), 560f, m + g * (690f - d), 720f - d * 0.5f); cubicTo(m + g * (560f - d), 840f - d, m + g * 220f, 930f - d, m + g * 60f, 1016f - d * 1.3f); lineTo(m - g * 4f, 1020f - d * 1.3f); lineTo(m - g * 4f, 150f + d); close() }
            op(h, Path.Op.UNION) } }
    return HhSkin(
        1644f, 1050f, 0xFF0C0C10.toInt(), screen = RectF(434f, 222f, 1184f, 785f), bezel = 0xFF141416.toInt(), bezelPad = 9f, menu = PointF(286f, 236f), landscape = true,
        controls = listOf(
            Control(Kind.STICK, 226f, 488f, 124f, color = white, base = 0x00000000, knob = 0.66f, eightWay = true),
            gem(1346f, 600f, 0x10, "\u2605", 0xFFECC818.toInt()), gem(1448f, 408f, 0x20, "\u2665", 0xFFE050A8.toInt()),
            Control(Kind.BUTTON, 1340f, 232f, 34f, bw = 116f, bh = 68f, form = Form.OVAL, color = white, bit = 0x40, face = "II", faceSize = 32f, faceColor = 0xFFB88AA4.toInt())),
        drawBody = { c, p, s ->
            // the tiara: two curls and a heart-shaped stone
            s.color = rim; for (w in listOf(30f to rim, 22f to pale)) { s.strokeWidth = w.first; s.color = w.second
                for (g in listOf(-1f, 1f)) c.drawPath(Path().apply { moveTo(822f + g * 60f, 96f); cubicTo(822f + g * 130f, 20f, 822f + g * 190f, 50f, 822f + g * 150f, 78f); moveTo(822f + g * 130f, 104f); cubicTo(822f + g * 210f, 100f, 822f + g * 230f, 40f, 822f + g * 290f, 56f) }, s) }
            moulded(c, p, s, heart(0f), 60f, 1020f, pale, rim)
            fun stone(k: Float) = Path().apply { moveTo(822f, 40f + 100f * k); cubicTo(822f - 90f * k, 40f + 40f * k, 822f - 60f * k, 40f - 45f * k, 822f, 40f - 5f * k); cubicTo(822f + 60f * k, 40f - 45f * k, 822f + 90f * k, 40f + 40f * k, 822f, 40f + 100f * k); close() }
            p.color = pale; c.drawPath(stone(1f), p); s.color = rim; s.strokeWidth = 5f; c.drawPath(stone(1f), s); p.color = 0xFFF4ECF2.toInt(); c.drawPath(stone(0.62f), p)
            val face = heart(52f); p.color = rose; c.drawPath(face, p); s.color = rim; s.strokeWidth = 5f; c.drawPath(face, s)
            // blossoms and tendrils in a darker pink
            c.save(); c.clipPath(face); s.color = deep; s.strokeWidth = 7f
            fun curl(x: Float, y: Float, k: Float, turn: Float) { c.save(); c.rotate(turn, x, y); c.drawPath(Path().apply { moveTo(x, y); cubicTo(x + 60f * k, y - 60f * k, x + 150f * k, y - 40f * k, x + 140f * k, y + 14f * k); cubicTo(x + 130f * k, y + 46f * k, x + 90f * k, y + 30f * k, x + 104f * k, y + 6f * k) }, s); c.restore() }
            fun blossom(x: Float, y: Float, q: Float) { p.color = deep; for (i in 0 until 5) { c.save(); c.rotate(i * 72f, x, y); c.drawOval(x - q * 0.3f, y - q, x + q * 0.3f, y - q * 0.12f, p); c.restore() } }
            curl(330f, 170f, 1.2f, 0f); curl(560f, 150f, 1f, 160f); curl(980f, 180f, 1.2f, -20f); curl(1150f, 150f, 1.1f, 20f); curl(1250f, 740f, 1.2f, 200f); curl(1420f, 720f, 1f, -70f); curl(520f, 850f, 1.3f, 10f); curl(900f, 850f, 1.3f, -10f); curl(200f, 660f, 1.1f, 60f); curl(1220f, 330f, 0.9f, 90f)
            for ((x, y, q) in listOf(Triple(170f, 260f, 34f), Triple(350f, 390f, 40f), Triple(360f, 560f, 30f), Triple(350f, 745f, 48f), Triple(470f, 170f, 38f), Triple(990f, 185f, 48f), Triple(1130f, 170f, 40f), Triple(1240f, 230f, 32f), Triple(1230f, 480f, 34f), Triple(1290f, 750f, 44f), Triple(1520f, 540f, 38f), Triple(620f, 860f, 40f), Triple(1040f, 860f, 44f), Triple(820f, 900f, 36f))) blossom(x, y, q)
            c.restore()
            // the flower under the stick, the rings of the clear buttons, the left oval (the app's menu sits on it), the sound slots
            p.color = 0x38000000; for (i in 0 until 8) { val a = Math.toRadians(i * 45.0); c.drawCircle(230f + 92f * Math.cos(a).toFloat(), 496f + 92f * Math.sin(a).toFloat(), 46f, p) }
            p.color = 0xFFE6DDE6.toInt(); for (i in 0 until 8) { val a = Math.toRadians(i * 45.0); c.drawCircle(226f + 92f * Math.cos(a).toFloat(), 488f + 92f * Math.sin(a).toFloat(), 44f, p) }; c.drawCircle(226f, 488f, 104f, p)
            for ((x, y) in listOf(1346f to 600f, 1448f to 408f)) { p.color = 0xFF9A8C98.toInt(); c.drawCircle(x, y, 80f, p); p.color = 0xFFD8CCD6.toInt(); c.drawCircle(x - 2f, y - 2f, 75f, p) }
            p.color = 0xFFB8A8B4.toInt(); c.drawOval(228f, 206f, 344f, 274f, p); p.color = white; c.drawOval(228f, 200f, 344f, 268f, p)
            s.color = 0xFF6A2A4C.toInt(); s.strokeWidth = 7f; for (i in -1..1) c.drawLine(822f + i * 22f, 968f, 820f + i * 20f, 990f, s)
        },
    )
}

/** The farm animals' pocket console with twelve games: a stick on the left, two buttons on the right, a pause key. */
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
