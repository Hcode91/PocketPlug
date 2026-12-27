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
 * Skins of the two card-reading consoles, the camera sword, the dream-life consoles, the drum kit, the racing pad and the two
 * LED sports handhelds. Drawn after photos, except the drum kit, which had none to go by yet:
 * its keys are the real ones, the case our own.
 * No makers' names, game logos or characters.
 */
internal fun cardAndToySkin(id: String): HhSkin? = when (id) {
    "duelmast" -> duelStation()
    "dressmtv" -> dressReader()
    "drgqst" -> cameraSword()
    "dreamlif" -> limeRemote()
    "dreamlss" -> purpleRemote()
    "dsgnwrld" -> designerConsole()
    "drumsups" -> drumKit()
    "dturbogt" -> racingPad()
    "dunksunk" -> dunkOrSink()
    "drdunk" -> pocketHoops()
    else -> null
}

/** The slot where a card goes in: opens the list of cards instead of pressing a key of the machine. */
internal const val CARD_SLOT = 1 shl 30

private const val ROOM = 0xFF0B0814.toInt()
private const val PAPER = 0xFFF6F2EA.toInt()
private fun type(size: Float, color: Int = Color.WHITE) = Paint(Paint.ANTI_ALIAS_FLAG).apply { textAlign = Paint.Align.CENTER; typeface = Typeface.DEFAULT_BOLD; textSize = size; this.color = color }

private fun shell(c: Canvas, p: Paint, s: Paint, o: Path, top: Float, bottom: Float, body: Int, edge: Int) {
    c.save(); c.translate(8f, 14f); p.color = 0x55000000; c.drawPath(o, p); c.restore()
    p.color = body; c.drawPath(o, p)
    p.color = Color.BLACK; p.shader = LinearGradient(0f, top, 0f, bottom, intArrayOf(0x34FFFFFF, 0x00FFFFFF, 0x30000000), null, Shader.TileMode.CLAMP); c.drawPath(o, p); p.shader = null
    s.color = edge; s.strokeWidth = 6f; c.drawPath(o, s)
}
private fun box(l: Float, t: Float, r: Float, b: Float, k: Float) = Path().apply { addRoundRect(l, t, r, b, k, k, Path.Direction.CW) }
private fun cable(c: Canvas, p: Paint, x: Float, to: Float) { p.color = 0xFF08080A.toInt(); c.drawRoundRect(x - 20f, -20f, x + 20f, to, 16f, 16f, p); p.color = 0x28FFFFFF; c.drawRect(x - 10f, 0f, x - 5f, to, p) }
private fun round(x: Float, y: Float, r: Float, col: Int, bit: Int, label: String, ink: Int = Color.WHITE, base: Int = 0xFF17181C.toInt(), size: Float = 34f) =
    Control(Kind.BUTTON, x, y, r, color = col, base = base, bit = bit, label = label, labelSize = size, labelColor = ink)
private fun lozenge(x: Float, y: Float, w: Float, h: Float, col: Int, bit: Int, face: String, size: Float = 30f, ink: Int = Color.WHITE) =
    Control(Kind.BUTTON, x, y, h / 2, bw = w, bh = h, form = Form.PILL, color = col, bit = bit, face = face, faceSize = size, faceColor = ink)

/** A card standing in the slot, its back towards you: tap it to choose another. */
private fun card(c: Canvas, p: Paint, s: Paint, x: Float, y: Float, w: Float, h: Float, a: Int, b: Int) {
    c.save(); c.rotate(-4f, x, y)
    p.color = 0x55000000; c.drawRoundRect(x - w / 2 + 8f, y - h / 2 + 8f, x + w / 2 + 8f, y + h / 2, 14f, 14f, p)
    p.color = PAPER; c.drawRoundRect(x - w / 2, y - h / 2, x + w / 2, y + h / 2, 14f, 14f, p)
    p.color = a; c.drawRoundRect(x - w / 2 + 12f, y - h / 2 + 12f, x + w / 2 - 12f, y + h / 2, 8f, 8f, p)
    p.color = b; c.drawCircle(x, y - h * 0.06f, w * 0.27f, p); s.color = PAPER; s.strokeWidth = 5f; c.drawCircle(x, y - h * 0.06f, w * 0.2f, s)
    c.restore()
}

/** The duel station: a dark case with a grey scanner bridge across its back, a card lying face down in the gate, a yellow cross on the left, a big yellow SCAN on the right and two blue keys between them. */
private fun duelStation(): HhSkin {
    val dark = 0xFF45453E.toInt(); val deep = 0xFF1E1E1B.toInt(); val grey = 0xFF9A9DA6.toInt(); val greyEdge = 0xFF565A64.toInt(); val yellow = 0xFFE8C81C.toInt(); val brown = 0xFF6A5608.toInt(); val blue = 0xFF7CB4E4.toInt(); val ink = 0xFF22242A.toInt()
    return HhSkin(
        1000f, 1020f, ROOM, screen = RectF(), bezel = 0, bezelPad = 0f, menu = PointF(500f, 944f),
        controls = listOf(
            Control(Kind.STICK, 205f, 740f, 136f, color = yellow, base = deep, pad = Pad.DISC, eightWay = false, dirs = intArrayOf(4, 8, 0x20, 0x10)),
            Control(Kind.BUTTON, 800f, 720f, 90f, bw = 290f, bh = 200f, form = Form.OVAL, color = yellow, base = brown, bit = 1, face = "SCAN / OK", faceSize = 40f, faceColor = ink),
            Control(Kind.BUTTON, 500f, 700f, 44f, bw = 156f, bh = 88f, color = blue, bit = 0x40, face = "PAUSE", faceSize = 34f, faceColor = 0xFF1E6A34.toInt()),
            Control(Kind.BUTTON, 500f, 816f, 44f, bw = 156f, bh = 88f, color = blue, bit = 2, face = "CANCEL", faceSize = 31f, faceColor = 0xFFB01C28.toInt()),
            Control(Kind.BUTTON, 500f, 450f, 120f, bw = 330f, bh = 320f, clear = true, bit = CARD_SLOT)),
        drawBody = { c, p, s ->
            cable(c, p, 240f, 120f)
            // the case, wider at the back, its front block for the batteries
            shell(c, p, s, Path().apply { moveTo(130f, 90f); lineTo(870f, 90f); lineTo(960f, 190f); lineTo(975f, 640f); lineTo(960f, 860f); lineTo(860f, 910f); lineTo(740f, 1000f); lineTo(260f, 1000f); lineTo(140f, 910f); lineTo(40f, 860f); lineTo(25f, 640f); lineTo(40f, 190f); close() }, 90f, 1000f, dark, deep)
            s.color = 0x50000000; s.strokeWidth = 6f; c.drawLine(150f, 906f, 850f, 906f, s); for (g in listOf(-1f, 1f)) for (i in 0..3) c.drawLine(500f + g * 452f, 250f + i * 40f, 500f + g * 410f, 250f + i * 40f, s)
            // the grey deck, running down to the two keys
            shell(c, p, s, Path().apply { moveTo(120f, 330f); lineTo(880f, 330f); lineTo(850f, 560f); lineTo(650f, 610f); lineTo(620f, 890f); lineTo(380f, 890f); lineTo(350f, 610f); lineTo(150f, 560f); close() }, 330f, 890f, grey, greyEdge)
            // the gate and the card in it, face down
            p.color = 0xFF2A2C34.toInt(); c.drawRoundRect(340f, 300f, 660f, 628f, 16f, 16f, p)
            p.color = 0xFF10131C.toInt(); c.drawRoundRect(368f, 300f, 632f, 612f, 12f, 12f, p); p.color = 0xFF1E54A8.toInt(); c.drawRoundRect(380f, 300f, 620f, 600f, 8f, 8f, p)
            c.save(); c.clipRect(380f, 300f, 620f, 600f)
            s.color = 0x707CC0F4; s.strokeWidth = 5f; for (i in 0 until 24) { val a = Math.toRadians(i * 15.0); c.drawLine(500f + 78f * Math.cos(a).toFloat(), 490f + 78f * Math.sin(a).toFloat(), 500f + 190f * Math.cos(a + 0.25).toFloat(), 490f + 190f * Math.sin(a + 0.25).toFloat(), s) }
            c.restore()
            p.color = 0xFFE4C45C.toInt(); c.drawCircle(500f, 490f, 74f, p); p.color = 0xFF163C80.toInt(); c.drawCircle(512f, 482f, 58f, p)
            c.drawText("CARD", 500f, 486f, type(34f)); c.drawText("tap to choose", 500f, 584f, type(25f))
            // the scanner bridge with its two corner towers and the cartridge slot
            shell(c, p, s, Path().apply { moveTo(90f, 40f); lineTo(330f, 40f); lineTo(360f, 130f); lineTo(640f, 130f); lineTo(670f, 40f); lineTo(910f, 40f); lineTo(940f, 130f); lineTo(910f, 340f); lineTo(700f, 400f); lineTo(660f, 360f); lineTo(340f, 360f); lineTo(300f, 400f); lineTo(90f, 340f); lineTo(60f, 130f); close() }, 40f, 400f, grey, greyEdge)
            p.color = 0xFF17181C.toInt(); c.drawRoundRect(372f, 62f, 628f, 128f, 8f, 8f, p); c.drawRect(430f, 216f, 570f, 296f, p); s.color = greyEdge; s.strokeWidth = 6f; c.drawRect(414f, 200f, 586f, 312f, s)
            for (g in listOf(-1f, 1f)) { for ((dx, dy) in listOf(330f to 78f, 268f to 78f, 330f to 128f, 268f to 128f)) { p.color = greyEdge; c.drawCircle(500f + g * dx, dy, 17f, p); p.color = 0xFF2A2C34.toInt(); c.drawCircle(500f + g * dx, dy, 10f, p) }
                c.drawLine(500f + g * 400f, 190f, 500f + g * 220f, 190f, s) }
            // the two small round lamps at the left
            for ((x, col) in listOf(170f to 0xFFF0E8E8, 236f to 0xFF3CB83C)) { p.color = greyEdge; c.drawCircle(x, 276f, 26f, p); p.color = col.toInt(); c.drawCircle(x, 274f, 20f, p) }
        },
    )
}

/** The dress-up reader: a pink heart framed in jewels, four heart-shaped keys, a round gem, a small oval key and the slit at its right for the cards. */
private fun dressReader(): HhSkin {
    val pink = 0xFFF2A0BC.toInt(); val rim = 0xFFC8688C.toInt(); val deep = 0xFF9C3464.toInt(); val glass = 0xFFF8D4DE.toInt()
    fun heart(x: Float, y: Float, r: Float) = Path().apply { moveTo(x, y + r); cubicTo(x - r * 1.75f, y - r * 0.05f, x - r * 0.95f, y - r * 1.35f, x, y - r * 0.45f); cubicTo(x + r * 0.95f, y - r * 1.35f, x + r * 1.75f, y - r * 0.05f, x, y + r); close() }
    val keys = listOf(Triple(380f, 330f, 1), Triple(380f, 590f, 2), Triple(245f, 460f, 4), Triple(515f, 460f, 8))
    return HhSkin(
        1000f, 940f, ROOM, screen = RectF(), bezel = 0, bezelPad = 0f, menu = PointF(120f, 860f),
        controls = keys.map { (x, y, b) -> Control(Kind.BUTTON, x, y, 66f, clear = true, bit = b) } + listOf(
            Control(Kind.BUTTON, 690f, 520f, 70f, clear = true, bit = 0x10, label = "OK", labelColor = deep, labelSize = 34f),
            Control(Kind.BUTTON, 668f, 340f, 28f, bw = 96f, bh = 54f, form = Form.PILL, color = 0xFFF8B8CC.toInt(), bit = 0x20, label = "BACK", labelColor = deep, labelSize = 28f),
            Control(Kind.BUTTON, 880f, 330f, 100f, bw = 230f, bh = 330f, clear = true, bit = CARD_SLOT)),
        drawBody = { c, p, s ->
            cable(c, p, 500f, 220f)
            card(c, p, s, 890f, 190f, 170f, 260f, 0xFFF078B0.toInt(), 0xFFFFD0E4.toInt())
            val o = Path().apply { moveTo(500f, 920f); cubicTo(180f, 800f, -10f, 560f, 20f, 340f); cubicTo(50f, 100f, 360f, 60f, 500f, 220f); cubicTo(640f, 60f, 950f, 100f, 980f, 340f); cubicTo(1010f, 560f, 820f, 800f, 500f, 920f); close() }
            shell(c, p, s, o, 100f, 920f, pink, rim)
            // the slit the cards are drawn through, down the right side
            s.color = 0xFF5A1834.toInt(); s.strokeWidth = 16f; c.drawPath(Path().apply { moveTo(822f, 128f); cubicTo(850f, 300f, 856f, 480f, 820f, 690f) }, s)
            s.color = 0x60FFFFFF; s.strokeWidth = 4f; c.drawPath(Path().apply { moveTo(836f, 134f); cubicTo(864f, 300f, 870f, 480f, 834f, 684f) }, s)
            // the picture plate, a string of jewels round it
            val plate = Path().apply { moveTo(456f, 800f); cubicTo(230f, 720f, 92f, 540f, 104f, 380f); cubicTo(118f, 190f, 340f, 160f, 470f, 290f); cubicTo(560f, 190f, 700f, 170f, 770f, 230f); cubicTo(800f, 420f, 790f, 560f, 752f, 640f); cubicTo(680f, 730f, 570f, 780f, 456f, 800f); close() }
            p.color = 0xFFFCE0EA.toInt(); c.drawPath(plate, p); s.color = 0xFFB04C7C.toInt(); s.strokeWidth = 26f; c.drawPath(plate, s)
            val pm = android.graphics.PathMeasure(plate, false); val at = FloatArray(2); val n = 56
            for (i in 0 until n) { pm.getPosTan(pm.length * i / n, at, null); p.color = if (i % 7 == 0) 0xFFE8407C.toInt() else 0xFFF4F6FF.toInt(); c.drawCircle(at[0], at[1], if (i % 7 == 0) 12f else 9f, p) }
            for ((x, y) in listOf(170f to 330f, 600f to 640f, 540f to 712f, 290f to 690f, 590f to 270f)) { p.color = 0x90FFFFFF.toInt(); c.drawPath(starPath(x, y, 22f), p) }
            // the four hearts, cut like glass, round a small stud
            p.color = 0xFFF0A8C0.toInt(); c.drawCircle(380f, 460f, 70f, p); for ((x, y, _) in keys) c.drawCircle(x, y, 92f, p)
            for ((x, y, b) in keys) {
                p.color = deep; c.drawPath(heart(x, y + 6f, 74f), p); p.color = glass; c.drawPath(heart(x, y + 6f, 66f), p)
                s.color = 0x80B8607C.toInt(); s.strokeWidth = 3f; for ((dx, dy) in listOf(-52f to -22f, 52f to -22f, 0f to 62f, 0f to -24f, -34f to 26f, 34f to 26f)) c.drawLine(x, y + 6f, x + dx, y + 6f + dy, s)
                c.drawText(when (b) { 1 -> "▲"; 2 -> "▼"; 4 -> "◀"; else -> "▶" }, x, y + 18f, type(36f, deep)) }
            p.color = deep; c.drawCircle(380f, 460f, 12f, p)
            p.color = rim; c.drawCircle(690f, 520f, 74f, p); p.color = 0xFFF8B4C8.toInt(); c.drawCircle(690f, 518f, 64f, p)
            s.color = 0x90FFFFFF.toInt(); s.strokeWidth = 4f; c.drawPath(Path().apply { for (i in 0..8) { val a = Math.toRadians(i * 45.0 + 22.5); val x = 690f + 38f * Math.cos(a).toFloat(); val y = 518f + 38f * Math.sin(a).toFloat(); if (i == 0) moveTo(x, y) else lineTo(x, y) } }, s)
            c.drawText("CARD", 906f, 420f, type(30f, deep)); c.drawText("tap here", 906f, 452f, type(22f, deep))
        },
    )
}

/** The camera sword: the violet unit with its eye, and the sword in front of it: a silver blade with a gold rib, a gold guard and red stones. The cross cuts that way. */
private fun cameraSword(): HhSkin {
    val violet = 0xFF35247C.toInt(); val dark = 0xFF1C1248.toInt(); val gold = 0xFFD8BC50.toInt(); val shade = 0xFF9A7E24.toInt(); val red = 0xFF9C1420.toInt()
    fun stone(c: Canvas, p: Paint, x: Float, y: Float, r: Float) { p.color = shade; c.drawCircle(x, y, r * 1.25f, p); p.color = red; c.drawCircle(x, y, r, p); p.color = 0xC0FFFFFF.toInt(); c.drawCircle(x - r * 0.35f, y - r * 0.35f, r * 0.25f, p) }
    return HhSkin(
        1000f, 1000f, ROOM, screen = RectF(), bezel = 0, bezelPad = 0f, menu = PointF(500f, 930f),
        controls = listOf(
            Control(Kind.STICK, 240f, 760f, 165f, color = 0xFFECEFF6.toInt(), base = violet, pad = Pad.KEYS, eightWay = true),
            round(840f, 690f, 80f, 0xFFC02430.toInt(), 0x10, "GO ON", PAPER, shade), round(660f, 800f, 66f, 0xFF4A3AA8.toInt(), 0x200, "POINT", PAPER, shade)),
        drawBody = { c, p, s ->
            cable(c, p, 700f, 60f)
            // the unit: violet, a white plate with a red stone on top, the camera's dark eye in front
            shell(c, p, s, Path().apply { moveTo(330f, 30f); lineTo(670f, 30f); lineTo(760f, 170f); lineTo(700f, 290f); lineTo(300f, 290f); lineTo(240f, 170f); close() }, 30f, 290f, violet, dark)
            s.color = PAPER; s.strokeWidth = 8f; c.drawPath(Path().apply { moveTo(346f, 48f); lineTo(654f, 48f); lineTo(734f, 166f); lineTo(266f, 166f); close() }, s)
            for (g in listOf(-1f, 1f)) for (i in 0..2) { p.color = PAPER; val y = 74f + i * 28f; c.drawPath(Path().apply { moveTo(500f + g * 48f, y); lineTo(500f + g * (150f + i * 22f), y - 8f); lineTo(500f + g * (140f + i * 22f), y + 12f); lineTo(500f + g * 48f, y + 14f); close() }, p) }
            stone(c, p, 500f, 104f, 24f)
            p.color = 0xFF08080C.toInt(); c.drawRoundRect(440f, 196f, 560f, 264f, 14f, 14f, p); p.color = 0xFF3A1420.toInt(); c.drawCircle(500f, 230f, 22f, p); p.color = 0x90FFFFFF.toInt(); c.drawCircle(494f, 224f, 5f, p)
            // the sword, lying across: grip at the left, point at the right
            c.save(); c.rotate(-5f, 500f, 430f)
            p.color = 0x55000000; c.drawRoundRect(60f, 440f, 950f, 480f, 20f, 20f, p)
            val blade = Path().apply { moveTo(300f, 388f); cubicTo(400f, 392f, 470f, 402f, 560f, 386f); cubicTo(680f, 366f, 850f, 376f, 975f, 430f); cubicTo(850f, 484f, 680f, 494f, 560f, 474f); cubicTo(470f, 458f, 400f, 468f, 300f, 472f); close() }
            p.color = 0xFFF2F4F8.toInt(); c.drawPath(blade, p); p.color = 0x30303848; c.drawPath(Path().apply { moveTo(320f, 430f); lineTo(975f, 430f); cubicTo(850f, 484f, 680f, 494f, 560f, 474f); cubicTo(470f, 458f, 400f, 468f, 320f, 472f); close() }, p)
            s.color = 0xFF9AA0AC.toInt(); s.strokeWidth = 4f; c.drawPath(blade, s)
            p.color = gold; c.drawPath(Path().apply { moveTo(310f, 418f); lineTo(640f, 426f); lineTo(690f, 420f); lineTo(740f, 430f); lineTo(690f, 440f); lineTo(640f, 434f); lineTo(310f, 442f); close() }, p)
            p.color = 0xFF2A1C58.toInt(); c.drawRoundRect(96f, 402f, 290f, 458f, 14f, 14f, p); s.color = 0xFF5A48A0.toInt(); s.strokeWidth = 5f; for (i in 0..7) c.drawLine(112f + i * 22f, 404f, 128f + i * 22f, 456f, s)
            val guard = Path().apply { moveTo(290f, 392f); cubicTo(270f, 340f, 290f, 310f, 370f, 296f); cubicTo(340f, 350f, 350f, 380f, 384f, 400f); lineTo(384f, 460f); cubicTo(350f, 480f, 340f, 510f, 370f, 564f); cubicTo(290f, 550f, 270f, 520f, 290f, 468f); close() }
            p.color = gold; c.drawPath(guard, p); s.color = shade; s.strokeWidth = 5f; c.drawPath(guard, s)
            stone(c, p, 332f, 430f, 26f); p.color = gold; c.drawCircle(84f, 430f, 42f, p); stone(c, p, 84f, 430f, 22f)
            c.restore()
            c.drawText("CUT", 240f, 972f, type(30f, 0xFFC8D0E4.toInt())); c.drawText("or draw your cuts on the TV", 690f, 582f, type(26f, 0xFF98A2BC.toInt()))
        },
    )
}

/** The first life console's remote: lime in a blue frame, YES and NO either side of a silver ring with SELECT in its middle, and three silver keys. */
private fun limeRemote(): HhSkin {
    val blue = 0xFF1E9CD8.toInt(); val dark = 0xFF0E5C88.toInt(); val lime = 0xFFB8DC22.toInt(); val silver = 0xFFD8DADC.toInt(); val ink = 0xFF3A4048.toInt()
    fun long(y: Float, t: String, b: Int) = Control(Kind.BUTTON, 500f, y, 48f, bw = 380f, bh = 96f, form = Form.OVAL, color = silver, bit = b, face = t, faceSize = 46f, faceColor = ink)
    return HhSkin(
        1000f, 1180f, ROOM, screen = RectF(), bezel = 0, bezelPad = 0f, menu = PointF(730f, 1080f),
        controls = listOf(
            Control(Kind.STICK, 500f, 350f, 190f, color = silver, base = blue, pad = Pad.WEDGES, eightWay = false, dirs = intArrayOf(4, 8, 1, 2)),
            Control(Kind.BUTTON, 500f, 350f, 66f, bw = 132f, bh = 132f, form = Form.PILL, color = 0xFFC4C8CC.toInt(), base = dark, bit = 0x10, face = "SELECT", faceSize = 27f, faceColor = ink),
            Control(Kind.BUTTON, 195f, 240f, 80f, bw = 210f, bh = 190f, clear = true, bit = 0x100), Control(Kind.BUTTON, 805f, 240f, 80f, bw = 210f, bh = 190f, clear = true, bit = 0x200),
            long(640f, "A", 0x20), long(775f, "B", 0x40), long(910f, "C", 0x80),
            lozenge(450f, 1050f, 190f, 68f, dark, 0x800, "PAUSE", 32f)),
        drawBody = { c, p, s ->
            val o = Path().apply { moveTo(150f, 60f); quadTo(500f, -10f, 850f, 60f); quadTo(960f, 90f, 960f, 210f); cubicTo(960f, 560f, 900f, 800f, 830f, 1060f); quadTo(800f, 1160f, 690f, 1164f); lineTo(310f, 1164f); quadTo(200f, 1160f, 170f, 1060f); cubicTo(100f, 800f, 40f, 560f, 40f, 210f); quadTo(40f, 90f, 150f, 60f); close() }
            shell(c, p, s, o, 20f, 1164f, blue, dark)
            p.color = 0xFF16181C.toInt(); c.drawPath(Path().apply { moveTo(330f, 26f); quadTo(500f, 6f, 670f, 26f); quadTo(640f, 90f, 500f, 92f); quadTo(360f, 90f, 330f, 26f); close() }, p)
            val face = Path().apply { moveTo(92f, 400f); lineTo(908f, 400f); cubicTo(896f, 660f, 850f, 850f, 786f, 1050f); quadTo(764f, 1116f, 690f, 1118f); lineTo(310f, 1118f); quadTo(236f, 1116f, 214f, 1050f); cubicTo(150f, 850f, 104f, 660f, 92f, 400f); close() }
            p.color = lime; c.drawPath(face, p); s.color = 0xFF88A810.toInt(); s.strokeWidth = 5f; c.drawPath(face, s)
            for ((g, t) in listOf(-1f to "YES", 1f to "NO")) {
                val k = Path().apply { moveTo(500f + g * 205f, 110f); lineTo(500f + g * 350f, 104f); quadTo(500f + g * 416f, 120f, 500f + g * 414f, 200f); lineTo(500f + g * 408f, 372f); lineTo(500f + g * 225f, 372f); quadTo(500f + g * 215f, 230f, 500f + g * 130f, 150f); close() }
                p.color = silver; c.drawPath(k, p); s.color = dark; s.strokeWidth = 6f; c.drawPath(k, s); c.drawText(t, 500f + g * 312f, 262f, type(48f, ink)) }
            p.color = blue; c.drawCircle(500f, 350f, 214f, p)
        },
    )
}

/** The second one's remote: a purple egg with three silver keys along the top and an amber ring round a silver disc. */
private fun purpleRemote(): HhSkin {
    val purple = 0xFF9A1FB4.toInt(); val dark = 0xFF5C0C70.toInt(); val light = 0xFFC060D4.toInt(); val amber = 0xFFE09028.toInt(); val silver = 0xFFC8CCD6.toInt(); val ink = 0xFF33363E.toInt()
    fun oval(x: Float, y: Float, tilt: Float, t: String, b: Int) = Control(Kind.BUTTON, x, y, 48f, bw = 170f, bh = 98f, form = Form.OVAL, tilt = tilt, color = silver, bit = b, face = t, faceSize = 46f, faceColor = ink)
    return HhSkin(
        1000f, 1160f, ROOM, screen = RectF(), bezel = 0, bezelPad = 0f, menu = PointF(500f, 1050f),
        controls = listOf(
            Control(Kind.STICK, 500f, 600f, 250f, color = amber, base = 0xFF7A3C08.toInt(), pad = Pad.WEDGES, eightWay = false, dirs = intArrayOf(4, 8, 1, 2)),
            Control(Kind.BUTTON, 500f, 600f, 104f, bw = 208f, bh = 208f, form = Form.PILL, color = silver, base = dark, bit = 0x10, face = "SELECT", faceSize = 40f, faceColor = ink),
            oval(268f, 268f, -22f, "A", 0x20), oval(500f, 212f, 0f, "B", 0x40), oval(732f, 268f, 22f, "C", 0x80)),
        drawBody = { c, p, s ->
            val o = Path().apply { moveTo(500f, 30f); cubicTo(800f, 30f, 970f, 300f, 970f, 570f); cubicTo(970f, 900f, 740f, 1140f, 500f, 1140f); cubicTo(260f, 1140f, 30f, 900f, 30f, 570f); cubicTo(30f, 300f, 200f, 30f, 500f, 30f); close() }
            shell(c, p, s, o, 30f, 1140f, purple, dark)
            p.color = light; c.drawOval(90f, 100f, 910f, 960f, p)
            p.color = 0xFF16181C.toInt(); c.drawPath(Path().apply { moveTo(300f, 88f); quadTo(500f, -20f, 700f, 88f); quadTo(690f, 124f, 664f, 128f); quadTo(500f, 70f, 336f, 128f); quadTo(310f, 124f, 300f, 88f); close() }, p)
            s.color = dark; s.strokeWidth = 14f; c.drawPath(Path().apply { moveTo(268f, 268f); quadTo(500f, 160f, 732f, 268f) }, s)
            p.color = 0xFF4A1E04.toInt(); c.drawCircle(500f, 600f, 272f, p)
        },
    )
}

/** The designer's console: a silver and raspberry base like a painter's palette, and lying in it the remote with its striped face, a disc for the arrows and SELECT, MENU and CANCEL. */
private fun designerConsole(): HhSkin {
    val silver = 0xFFC4C8CE.toInt(); val grey = 0xFF7C808A.toInt(); val berry = 0xFFA81058.toInt(); val pink = 0xFFF07098.toInt(); val red = 0xFFD01848.toInt(); val ink = 0xFF2A2C32.toInt()
    fun chrome(x: Float, y: Float, t: String, b: Int) = Control(Kind.BUTTON, x, y, 58f, color = 0xFFDCE0E6.toInt(), base = grey, bit = b, label = t, labelColor = 0xFF5A1230.toInt(), labelSize = 32f)
    return HhSkin(
        1000f, 1080f, ROOM, screen = RectF(), bezel = 0, bezelPad = 0f, menu = PointF(860f, 1000f),
        controls = listOf(
            Control(Kind.STICK, 392f, 490f, 138f, color = red, base = 0xFF8C0C30.toInt(), pad = Pad.DISC, eightWay = false, dirs = intArrayOf(4, 8, 1, 2)),
            Control(Kind.BUTTON, 500f, 250f, 40f, bw = 330f, bh = 84f, form = Form.OVAL, color = 0xFFE4E8EC.toInt(), bit = 0x10, face = "SELECT", faceSize = 34f, faceColor = ink),
            chrome(670f, 420f, "MENU", 0x40), chrome(670f, 600f, "CANCEL", 0x20),
            lozenge(140f, 1000f, 190f, 66f, 0xFF3A3C44.toInt(), 0x800, "PAUSE", 32f)),
        drawBody = { c, p, s ->
            cable(c, p, 860f, 200f)
            val o = Path().apply { moveTo(500f, 40f); cubicTo(820f, 40f, 985f, 260f, 980f, 520f); cubicTo(975f, 800f, 800f, 940f, 600f, 1000f); quadTo(460f, 1080f, 300f, 1050f); cubicTo(300f, 960f, 200f, 900f, 120f, 800f); cubicTo(-60f, 560f, 60f, 40f, 500f, 40f); close() }
            shell(c, p, s, o, 40f, 1050f, silver, grey)
            p.color = 0xFF141418.toInt(); c.drawPath(Path().apply { moveTo(230f, 104f); quadTo(500f, 0f, 770f, 104f); lineTo(740f, 150f); quadTo(500f, 60f, 260f, 150f); close() }, p)
            p.color = berry; c.drawOval(90f, 110f, 920f, 960f, p)
            // the remote: a leaf with its point at the bottom, silver round a striped face, the dark window at the top
            val leaf = Path().apply { moveTo(500f, 900f); cubicTo(250f, 800f, 150f, 600f, 170f, 400f); cubicTo(185f, 250f, 300f, 150f, 500f, 150f); cubicTo(700f, 150f, 815f, 250f, 830f, 400f); cubicTo(850f, 600f, 750f, 800f, 500f, 900f); close() }
            shell(c, p, s, leaf, 150f, 900f, silver, grey)
            p.color = 0xFF141418.toInt(); c.drawPath(Path().apply { moveTo(330f, 178f); quadTo(500f, 120f, 670f, 178f); quadTo(500f, 210f, 330f, 178f); close() }, p)
            val face = Path().apply { moveTo(500f, 856f); cubicTo(290f, 770f, 200f, 600f, 206f, 420f); quadTo(220f, 340f, 262f, 312f); quadTo(500f, 330f, 738f, 312f); quadTo(780f, 340f, 794f, 420f); cubicTo(800f, 600f, 710f, 770f, 500f, 856f); close() }
            c.save(); c.clipPath(face); p.color = pink; c.drawRect(190f, 300f, 810f, 870f, p)
            for ((x, w, col) in listOf(Triple(250f, 34f, 0xFFF8B0C4), Triple(330f, 16f, 0xFFF8D040), Triple(430f, 60f, 0xFFF490AC), Triple(560f, 16f, 0xFFF8D040), Triple(610f, 40f, 0xFFF8B0C4), Triple(740f, 16f, 0xFFF8D040))) { p.color = col.toInt(); c.drawRect(x, 300f, x + w, 870f, p) }
            c.restore(); s.color = 0xFFB03060.toInt(); s.strokeWidth = 5f; c.drawPath(face, s)
        },
    )
}

/** The drum kit: five pads, each in its colour, and START. */
private fun drumKit(): HhSkin {
    fun pad(x: Float, y: Float, r: Float, col: Int, bit: Int) = Control(Kind.BUTTON, x, y, r, color = col, base = 0xFF26282E.toInt(), bit = bit)
    return HhSkin(
        1000f, 820f, ROOM, screen = RectF(), bezel = 0, bezelPad = 0f, menu = PointF(500f, 750f),
        controls = listOf(
            pad(200f, 250f, 118f, 0xFFD83434.toInt(), 0x2000), pad(800f, 250f, 118f, 0xFF38A850.toInt(), 0x4000),
            pad(180f, 560f, 126f, 0xFF3470D8.toInt(), 0x40), pad(500f, 480f, 126f, 0xFFEEC632.toInt(), 0x80), pad(820f, 560f, 126f, 0xFF8E4CC8.toInt(), 0x200),
            lozenge(500f, 230f, 190f, 76f, 0xFF50545E.toInt(), 0x20, "START", 34f)),
        drawBody = { c, p, s ->
            cable(c, p, 500f, 120f)
            val o = Path().apply { moveTo(200f, 80f); lineTo(800f, 80f); quadTo(980f, 90f, 985f, 260f); lineTo(985f, 600f); quadTo(960f, 800f, 760f, 790f); quadTo(500f, 700f, 240f, 790f); quadTo(40f, 800f, 15f, 600f); lineTo(15f, 260f); quadTo(20f, 90f, 200f, 80f); close() }
            shell(c, p, s, o, 80f, 800f, 0xFF3A3D46.toInt(), 0xFF15161A.toInt())
            // the rims of the pads and the speaker's slots
            for ((x, y, r) in listOf(Triple(200f, 250f, 150f), Triple(800f, 250f, 150f), Triple(180f, 560f, 158f), Triple(500f, 480f, 158f), Triple(820f, 560f, 158f))) {
                p.color = 0xFFC8CCD4.toInt(); c.drawCircle(x, y, r, p); p.color = 0xFF8A8E98.toInt(); c.drawCircle(x, y, r - 8f, p)
                for (i in 0 until 6) { val a = Math.toRadians(i * 60.0 + 30); p.color = 0xFFF0F2F6.toInt(); c.drawCircle(x + (r - 7f) * Math.cos(a).toFloat(), y + (r - 7f) * Math.sin(a).toFloat(), 9f, p) } }
            p.color = 0xFF17181C.toInt(); for (i in 0 until 5) c.drawRoundRect(420f + i * 36f, 118f, 432f + i * 36f, 168f, 6f, 6f, p)
        },
    )
}

/** The racing pad: a steering wheel with silver grips on a dark foot, all its keys on the round hub. The two extra colours repeat A and B. */
private fun racingPad(): HhSkin {
    val dark = 0xFF33363A.toInt(); val black = 0xFF141518.toInt(); val silver = 0xFFD0D2D6.toInt(); val hub = 0xFF2C3432.toInt()
    fun key(x: Float, y: Float, col: Long, b: Int, t: String) = Control(Kind.BUTTON, x, y, 46f, bw = 92f, bh = 92f, form = Form.PILL, color = col.toInt(), base = black, bit = b, face = t, faceSize = 42f)
    fun small(x: Float, y: Float, t: String, b: Int) = Control(Kind.BUTTON, x, y, 34f, color = 0xFF202226.toInt(), base = black, bit = b, label = t, labelAbove = true, labelSize = 25f)
    return HhSkin(
        1000f, 900f, ROOM, screen = RectF(), bezel = 0, bezelPad = 0f, menu = PointF(500f, 820f),
        controls = listOf(
            Control(Kind.STICK, 336f, 340f, 104f, color = silver, base = 0xFF9A9EA4.toInt(), pad = Pad.CROSS, eightWay = true, stickShift = 4),
            key(660f, 258f, 0xFFF0A020, 2, ""), key(742f, 340f, 0xFFD03028, 2, "B"), key(660f, 422f, 0xFF38A848, 1, "A"), key(578f, 340f, 0xFF3878D8, 1, ""),
            small(610f, 540f, "START", 8), small(500f, 580f, "SELECT", 4)),
        drawBody = { c, p, s ->
            // the foot and the neck
            shell(c, p, s, Path().apply { moveTo(250f, 520f); lineTo(750f, 520f); lineTo(860f, 760f); quadTo(870f, 870f, 760f, 876f); lineTo(240f, 876f); quadTo(130f, 870f, 140f, 760f); close() }, 520f, 876f, 0xFF1E2024.toInt(), black)
            s.color = 0x30FFFFFF; s.strokeWidth = 6f; c.drawLine(156f, 744f, 844f, 744f, s)
            // spokes, then the grips: silver, their ends black
            for (g in listOf(-1f, 1f)) {
                fun x(v: Float) = 500f + g * v
                s.strokeCap = Paint.Cap.ROUND
                s.color = 0xFFA8ACB2.toInt(); s.strokeWidth = 60f; c.drawLine(x(250f), 340f, x(400f), 300f, s); c.drawLine(x(240f), 430f, x(380f), 500f, s)
                val grip = Path().apply { moveTo(x(190f), 100f); cubicTo(x(300f), 20f, x(430f), 100f, x(440f), 280f); cubicTo(x(450f), 420f, x(400f), 560f, x(330f), 620f) }
                s.color = 0xFF0C0D10.toInt(); s.strokeWidth = 104f; c.drawPath(grip, s); s.color = dark; s.strokeWidth = 92f; c.drawPath(grip, s)
                s.strokeCap = Paint.Cap.BUTT; s.color = silver; c.drawPath(Path().apply { moveTo(x(424f), 170f); cubicTo(x(455f), 300f, x(440f), 440f, x(372f), 560f) }, s)
                s.color = 0x70FFFFFF; s.strokeWidth = 14f; c.drawPath(Path().apply { moveTo(x(440f), 190f); cubicTo(x(470f), 300f, x(454f), 430f, x(392f), 540f) }, s)
            }
            c.save(); c.translate(0f, 12f); p.color = 0x66000000; c.drawCircle(500f, 360f, 318f, p); c.restore()
            p.color = hub; c.drawCircle(500f, 360f, 312f, p); s.color = black; s.strokeWidth = 10f; c.drawCircle(500f, 360f, 312f, s)
            s.color = 0x28FFFFFF; s.strokeWidth = 5f; c.drawArc(200f, 60f, 800f, 660f, 200f, 140f, false, s)
            p.color = black; c.drawOval(376f, 108f, 624f, 178f, p); p.color = 0xFF90949A.toInt(); c.drawRoundRect(408f, 126f, 592f, 160f, 8f, 8f, p)
            p.color = 0x50000000; c.drawCircle(336f, 340f, 118f, p); p.color = 0xFFC02020.toInt(); c.drawRect(488f, 464f, 512f, 484f, p)
            for ((x, y) in listOf(500f to 86f, 226f to 480f, 774f to 480f)) { p.color = black; c.drawCircle(x, y, 9f, p) }
            // the paddles' dark buttons, for looks
            for (g in listOf(-1f, 1f)) { p.color = black; c.drawOval(500f + g * 190f - 50f, 122f, 500f + g * 190f + 50f, 174f, p) }
        },
    )
}

private fun octagon(l: Float, t: Float, r: Float, b: Float, k: Float, m: Float = k) = Path().apply { moveTo(l + k, t); lineTo(r - k, t); lineTo(r, t + k); lineTo(r, b - m); lineTo(r - m, b); lineTo(l + m, b); lineTo(l, b - m); lineTo(l, t + k); close() }
/** The white plate the four red keys sit in. */
private fun diamond(c: Canvas, p: Paint, s: Paint, x: Float, y: Float, r: Float) { val d = Path().apply { moveTo(x, y - r); lineTo(x + r, y); lineTo(x, y + r); lineTo(x - r, y); close() }; p.color = 0xFFF2F2F0.toInt(); c.drawPath(d, p); s.color = 0xFF202226.toInt(); s.strokeWidth = 6f; c.drawPath(d, s) }
private fun arrows(x: Float, y: Float, r: Float) = Control(Kind.STICK, x, y, r, color = 0xFFCC2430.toInt(), base = 0, pad = Pad.KEYS, eightWay = false)
private fun orangeKey(x: Float, y: Float, w: Float, h: Float) = Control(Kind.BUTTON, x, y, 50f, bw = w, bh = h, form = Form.SQUARE, color = 0xFFF08A28.toInt(), base = 0xFF5A3010.toInt(), bit = 0x10)

/** Basketball or submarines: a black eight-sided case, two score boards over the hoop and the court in a red-brown frame, and a silver panel with the orange key and four red ones. */
private fun dunkOrSink(): HhSkin {
    val body = 0xFF2A2C30.toInt(); val e = 0xFF0C0D0F.toInt(); val black = 0xFF0C0C0E.toInt(); val white = 0xFFEAEAEA.toInt(); val brown = 0xFF8C4A3C.toInt(); val ink = 0xFF2A2C32.toInt()
    val rows = listOf(6, 2, 5, 1, 4, 0)
    val leds = mutableListOf<Led>()
    for (x in 0 until 5) for ((i, b) in rows.withIndex()) leds += Led(LedKind.ROUND, x, b, 290f + x * 105f, 556f + i * 80f, 16f)
    leds += Led(LedKind.ROUND, 2, 3, 500f, 432f, 19f, 0xFFFF6A20.toInt())
    for ((i, r) in listOf(5, 6, 7, 8).withIndex()) leds += Led(LedKind.DIGIT, r, 0, listOf(292f, 368f, 632f, 708f)[i], 244f, 84f)
    return HhSkin(
        1000f, 1840f, 0xFF15130F.toInt(), screen = RectF(), bezel = 0, bezelPad = 0f, menu = PointF(500f, 1760f), leds = leds,
        controls = listOf(
            arrows(500f, 1426f, 135f), orangeKey(500f, 1186f, 170f, 84f),
            Control(Kind.SWITCH, 300f, 1726f, 34f, color = 0xFFF08A28.toInt(), option = 0, positions = listOf("1", "2", "3"), label = "SKILL", labelAbove = true, labelSize = 28f),
            Control(Kind.SWITCH, 700f, 1726f, 46f, color = 0xFFF08A28.toInt(), option = 1, positions = listOf("DUNK", "SUNK"), label = "GAME", labelAbove = true, labelSize = 28f)),
        drawBody = { c, p, s ->
            // the lower part, ribbed at its sides, then the eight-sided head
            shell(c, p, s, octagon(110f, 1000f, 890f, 1820f, 60f, 70f), 1000f, 1820f, body, e)
            shell(c, p, s, octagon(30f, 40f, 970f, 1110f, 200f), 40f, 1110f, body, e)
            s.color = 0xFF14161A.toInt(); s.strokeWidth = 7f; for (g in listOf(-1f, 1f)) for (i in 0..4) c.drawLine(500f + g * (404f + i * 13f), 300f, 500f + g * (404f + i * 13f), 860f, s)
            p.color = 0xFFD8DADC.toInt(); c.drawRoundRect(330f, 62f, 670f, 104f, 6f, 6f, p)
            val glass = octagon(110f, 126f, 890f, 1064f, 150f, 96f); p.color = black; c.drawPath(glass, p); s.color = 0xFF4A4E54.toInt(); s.strokeWidth = 7f; c.drawPath(glass, s)
            // the two score boards and their captions: above for one game, below for the other
            for ((x, a, b) in listOf(Triple(330f, "PERIOD", "HOME / SUBMARINE"), Triple(670f, "TIME", "VISITOR / DESTROYER"))) {
                s.color = white; s.strokeWidth = 4f; c.drawPath(octagon(x - 116f, 180f, x + 116f, 308f, 34f, 12f), s)
                c.drawText(a, x, 170f, type(24f, white)); c.drawText(b, x, 334f, type(21f, white)) }
            // backboard and hoop
            s.color = white; s.strokeWidth = 5f; c.drawPath(Path().apply { moveTo(380f, 350f); lineTo(620f, 350f); lineTo(580f, 476f); lineTo(420f, 476f); close() }, s)
            c.drawRect(440f, 376f, 560f, 446f, s); s.color = 0xFFF08A28.toInt(); c.drawOval(458f, 408f, 542f, 456f, s)
            // the court in its frame; waves at the bottom for the boats
            s.color = brown; s.strokeWidth = 22f; c.drawRect(226f, 500f, 774f, 1016f, s); s.color = white; s.strokeWidth = 5f; c.drawRect(242f, 516f, 758f, 1000f, s)
            c.drawRect(430f, 516f, 570f, 700f, s); c.drawCircle(500f, 700f, 70f, s); c.drawArc(430f, 930f, 570f, 1070f, 180f, 180f, false, s)
            for (g in listOf(-1f, 1f)) for (i in 0..3) c.drawLine(500f + g * 70f, 566f + i * 34f, 500f + g * 88f, 566f + i * 34f, s)
            s.color = 0xFF3C78B8.toInt(); s.strokeWidth = 4f; c.drawPath(Path().apply { moveTo(248f, 984f); for (i in 0 until 12) { val x = 248f + i * 42f; quadTo(x + 10.5f, 972f, x + 21f, 984f); quadTo(x + 31.5f, 996f, x + 42f, 984f) } }, s)
            // the panel
            val panel = octagon(200f, 1136f, 800f, 1624f, 26f); p.color = 0xFFC4C8CC.toInt(); c.drawPath(panel, p); s.color = e; s.strokeWidth = 8f; c.drawPath(panel, s)
            diamond(c, p, s, 500f, 1428f, 190f); c.drawText("SHOOT", 304f, 1200f, type(34f, ink)); c.drawText("FIRE", 696f, 1200f, type(34f, ink))
        },
    )
}

/** One-on-one basketball: a cream case, a brown eight-sided window with the score board, the hoop and the court, and a silver panel with an orange SHOOT either side and four red keys. */
private fun pocketHoops(): HhSkin {
    val body = 0xFFE2DED0.toInt(); val e = 0xFFA09A88.toInt(); val black = 0xFF0E0E10.toInt(); val white = 0xFFF0EEE6.toInt(); val brown = 0xFF6A4228.toInt(); val ink = 0xFF2A2824.toInt()
    val leds = mutableListOf<Led>()
    for ((i, r) in listOf(3, 2, 1, 0).withIndex()) for (b in 0 until 5) leds += Led(LedKind.ROUND, r, b, 292f + b * 104f, 610f + i * 118f, 17f)
    leds += Led(LedKind.ROUND, 0, 5, 500f, 448f, 19f, 0xFFFF6A20.toInt())
    leds += Led(LedKind.DIGIT, 5, 0, 462f, 252f, 70f); leds += Led(LedKind.DIGIT, 4, 0, 538f, 252f, 70f)
    return HhSkin(
        1000f, 1800f, 0xFF15100C.toInt(), screen = RectF(), bezel = 0, bezelPad = 0f, menu = PointF(760f, 1715f), leds = leds,
        controls = listOf(
            arrows(500f, 1440f, 140f), orangeKey(240f, 1262f, 124f, 120f), orangeKey(760f, 1262f, 124f, 120f),
            Control(Kind.SWITCH, 450f, 1706f, 34f, color = 0xFFF08A28.toInt(), option = 0, positions = listOf("1", "2"), labelColor = ink)),
        drawBody = { c, p, s ->
            shell(c, p, s, octagon(60f, 30f, 940f, 1780f, 130f, 60f), 30f, 1780f, body, e)
            p.color = 0xFFB4B6C0.toInt(); c.drawRoundRect(320f, 62f, 680f, 112f, 6f, 6f, p)
            // the raised frame round the window
            p.color = 0xFFF0ECE0.toInt(); c.drawPath(octagon(120f, 140f, 880f, 1140f, 150f, 90f), p); s.color = 0xFFC4BEAC.toInt(); s.strokeWidth = 6f; c.drawPath(octagon(120f, 140f, 880f, 1140f, 150f, 90f), s)
            p.color = brown; c.drawPath(octagon(190f, 190f, 810f, 1090f, 120f, 44f), p)
            // the score board with its grilles
            p.color = black; c.drawRect(330f, 206f, 670f, 298f, p); s.color = white; s.strokeWidth = 5f; c.drawRect(330f, 206f, 670f, 298f, s)
            s.strokeWidth = 3f; for (g in listOf(-1f, 1f)) for (i in 0..6) c.drawLine(500f + g * (96f + i * 11f), 212f, 500f + g * (96f + i * 11f), 292f, s)
            // backboard, hoop and net
            val board = Path().apply { moveTo(330f, 316f); lineTo(670f, 316f); lineTo(604f, 492f); lineTo(396f, 492f); close() }; p.color = black; c.drawPath(board, p); s.strokeWidth = 5f; c.drawPath(board, s)
            c.drawRect(418f, 350f, 582f, 446f, s); c.drawOval(446f, 414f, 554f, 476f, s); s.strokeWidth = 3f; for (i in 0..4) c.drawLine(454f + i * 23f, 456f, 470f + i * 15f, 512f, s)
            // the court
            p.color = black; c.drawRect(240f, 520f, 760f, 1040f, p); s.strokeWidth = 6f; c.drawRect(240f, 520f, 760f, 1040f, s)
            s.strokeWidth = 5f; c.drawLine(424f, 520f, 424f, 740f, s); c.drawLine(576f, 520f, 576f, 740f, s); c.drawLine(424f, 740f, 576f, 740f, s); c.drawCircle(500f, 740f, 76f, s); c.drawArc(430f, 970f, 570f, 1110f, 180f, 180f, false, s)
            for (g in listOf(-1f, 1f)) for (i in 0..3) c.drawLine(500f + g * 76f, 580f + i * 36f, 500f + g * 96f, 580f + i * 36f, s)
            for ((l, t) in listOf(240f to "HOME", 610f to "VISITOR")) { p.color = white; c.drawRect(l, 1036f, l + 150f, 1072f, p); c.drawText(t, l + 75f, 1064f, type(27f, ink)) }
            // the panel
            p.color = 0xFFB4AFA4.toInt(); c.drawRoundRect(120f, 1170f, 880f, 1652f, 20f, 20f, p); s.color = 0x28000000; s.strokeWidth = 2f; for (i in 0..46) c.drawLine(126f, 1180f + i * 10f, 874f, 1180f + i * 10f, s)
            s.color = 0xFF6A665C.toInt(); s.strokeWidth = 6f; c.drawRoundRect(120f, 1170f, 880f, 1652f, 20f, 20f, s)
            diamond(c, p, s, 500f, 1442f, 198f); for (x in listOf(240f, 760f)) c.drawText("SHOOT", x, 1364f, type(34f, ink)); c.drawText("SKILL", 310f, 1716f, type(30f, ink))
        },
    )
}
