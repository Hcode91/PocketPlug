package com.hcode91.pocketplug

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.*
import android.view.HapticFeedbackConstants
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.View
import kotlin.math.abs
import kotlin.math.hypot

/** Input bits of the Palm core (cores/palm/palm.h): the buttons, then what's printed beside the writing area. */
object PalmBits {
    const val APP1 = 0x01; const val APP2 = 0x02; const val APP3 = 0x04; const val APP4 = 0x08
    const val UP = 0x10; const val DOWN = 0x20; const val POWER = 0x40
    const val HOME = 0x80; const val MENU = 0x100; const val CALC = 0x200; const val FIND = 0x400; const val AREA = 0x800
}

/**
 * A Palm: the metal one with a colour screen after the user's photo, the older three from pictures of them (no maker's
 * names or logos). The screen is touched as with the stylus; under it are the four icons and the area to write in, then the
 * four application buttons with the scroll keys between them. A Palm's games are played with those six, each its own way, so
 * a pad with two buttons stands beside them, and what it presses can be chosen for each game.
 *
 * Upright all of it is there. Sideways and on small square screens the screen is in the middle with the pad and the buttons
 * at its sides; the writing area can be left out there ([area]), its icons are keys then.
 */
@SuppressLint("ViewConstructor", "ClickableViewAccessibility")
class PalmView(ctx: Context, private val id: String) : View(ctx), SkinPicture {
    /** what the pad presses: left, right, up, down, A, B */
    class Keys(val name: String, val bits: IntArray)

    companion object {
        private const val PAD = 1 shl 16                    // left, right, up, down, A, B of the pad, from here
        val PARTS = listOf("Left", "Right", "Up", "Down", "Button A", "Button B")
        val NAMES = listOf("Date Book button" to PalmBits.APP1, "Address button" to PalmBits.APP2, "To Do button" to PalmBits.APP3, "Memo / Note Pad button" to PalmBits.APP4,
            "Scroll up" to PalmBits.UP, "Scroll down" to PalmBits.DOWN, "Applications icon" to PalmBits.HOME, "Menu icon" to PalmBits.MENU, "Calculator icon" to PalmBits.CALC,
            "Find icon" to PalmBits.FIND, "Tap in the writing area" to PalmBits.AREA, "Nothing" to 0)
        val SETS = listOf(
            Keys("Date Book and Address steer", intArrayOf(1, 2, 0x10, 0x20, 4, 8)),
            Keys("Date Book and Memo steer", intArrayOf(1, 8, 0x10, 0x20, 4, 2)),
            Keys("To Do and Memo steer", intArrayOf(4, 8, 0x10, 0x20, 1, 2)),
            Keys("Address and To Do steer", intArrayOf(2, 4, 0x10, 0x20, 8, 1)),
        )
        fun nameOf(b: Int) = NAMES.firstOrNull { it.second == b }?.first ?: "Nothing"
        fun store(k: Keys) = k.bits.joinToString(",")
        fun parse(s: String?): Keys? { val b = s?.split(',')?.mapNotNull { it.toIntOrNull() } ?: return null
            if (b.size != 6 || b.any { v -> NAMES.none { it.second == v } }) return null
            return SETS.firstOrNull { it.bits.toList() == b } ?: Keys("My own", b.toIntArray()) }
    }

    var onInput: ((Int) -> Unit)? = null
    /** the stylus, both in screen widths (the writing area goes on to 1.375); below 0 = lifted */
    var onPen: ((Float, Float) -> Unit)? = null
    var onMenu: (() -> Unit)? = null
    var onGames: (() -> Unit)? = null
    var onKeys: (() -> Unit)? = null
    var externalMask = 0
        set(v) { if (v != field) { field = v; postInvalidate() } }
    var keys = SETS[0]
    var label: String? = null
        set(v) { field = v; postInvalidate() }
    /** the writing area is shown sideways as well */
    var area = false
        set(v) { if (v != field) { field = v; if (width > 0) { place(); invalidate() } } }

    /** a gamepad's buttons, as [keys] has them */
    fun keyBit(code: Int): Int = when (code) {
        KeyEvent.KEYCODE_DPAD_LEFT -> keys.bits[0]; KeyEvent.KEYCODE_DPAD_RIGHT -> keys.bits[1]
        KeyEvent.KEYCODE_DPAD_UP -> keys.bits[2]; KeyEvent.KEYCODE_DPAD_DOWN -> keys.bits[3]
        KeyEvent.KEYCODE_BUTTON_A, KeyEvent.KEYCODE_BUTTON_R2 -> keys.bits[4]; KeyEvent.KEYCODE_BUTTON_B, KeyEvent.KEYCODE_BUTTON_L2 -> keys.bits[5]
        KeyEvent.KEYCODE_BUTTON_X -> PalmBits.AREA; KeyEvent.KEYCODE_BUTTON_Y -> PalmBits.FIND
        KeyEvent.KEYCODE_BUTTON_START -> PalmBits.MENU; KeyEvent.KEYCODE_BUTTON_SELECT -> PalmBits.HOME
        else -> 0
    }
    fun stick(x: Float, y: Float) = (if (x < -0.5f) keys.bits[0] else 0) or (if (x > 0.5f) keys.bits[1] else 0) or (if (y < -0.5f) keys.bits[2] else 0) or (if (y > 0.5f) keys.bits[3] else 0)

    private val metal = id == "palmm515"
    private val colour = metal || id == "palmiiic"
    private fun c(v: Long) = v.toInt()
    private val caseA = c(when (id) { "palmm515" -> 0xFFA3A4A0; "palmvx" -> 0xFFB4B8BB; "palmiiic" -> 0xFF43474D; else -> 0xFF565B5C })
    private val caseB = c(when (id) { "palmm515" -> 0xFF5C5D5A; "palmvx" -> 0xFF7E8387; "palmiiic" -> 0xFF1E2024; else -> 0xFF33373A })
    private val printed = if (id == "palmiiic" || id == "palmiii") c(0xFFD5DAD6) else c(0xFF26282A)
    private val under = c(if (colour) 0xFF6E7664 else 0xFF97A286); private val panel = c(if (colour) 0xFF7F8773 else 0xFFA4AE92)

    private val frame = Bitmap.createBitmap(160, 160, Bitmap.Config.ARGB_8888)
    private val px = IntArray(160 * 160)
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG); private val sharp = Paint()
    private val line = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeCap = Paint.Cap.ROUND; strokeJoin = Paint.Join.ROUND }
    private val text = Paint(Paint.ANTI_ALIAS_FLAG).apply { textAlign = Paint.Align.CENTER; typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD) }

    private class Key(val bit: Int) { var x = 0f; var y = 0f; var r = 0f }
    private val apps = listOf(Key(1), Key(2), Key(4), Key(8))
    private val rock = listOf(Key(0x10), Key(0x20))
    /** what's beside the writing area, as keys where the area isn't shown */
    private val icons = listOf(Key(0x80), Key(0x100), Key(0x200), Key(0x400), Key(0x800))
    private val fire = listOf(Key(PAD shl 4), Key(PAD shl 5))
    private val round get() = apps + rock + icons + fire
    private val body = RectF(); private val screen = RectF(); private val write = RectF(); private val glass = RectF()
    private val menu = RectF(); private val games = RectF(); private val choose = RectF()
    private var dx = 0f; private var dy = 0f; private var dr = 0f
    private var tall = false; private var u = 1f
    private var shape = Path()

    private val held = HashMap<Int, Int>(); private var mask = 0; private var pen = -1

    fun updateFrame(f: IntArray) { if (f.size < px.size) return; System.arraycopy(f, 0, px, 0, px.size); postInvalidate() }

    override fun onSizeChanged(w: Int, h: Int, ow: Int, oh: Int) { held.clear(); update(); if (pen >= 0) { pen = -1; onPen?.invoke(-1f, -1f) }; place() }

    private fun at(k: Key, x: Float, y: Float, r: Float) { k.x = x; k.y = y; k.r = r }
    private fun hideRound() { for (k in round) k.r = 0f }

    private fun place() {
        val w = width.toFloat(); val h = height.toFloat()
        tall = h > w * 1.5f; hideRound(); write.setEmpty(); choose.setEmpty(); shape = Path()
        if (tall) {
            // the Palm fills the width; what's under its buttons is the pad's
            val s = minOf(w * 0.84f, h * 0.6f / 1.375f); u = s
            val top = maxOf(h * 0.012f, w * 0.02f) + s * 0.115f
            screen.set(w / 2 - s / 2, top, w / 2 + s / 2, top + s); write.set(screen.left, screen.bottom, screen.right, screen.bottom + s * 0.375f)
            val rowY = write.bottom + s * 0.165f; val br = s * 0.075f
            for ((i, x) in floatArrayOf(-0.42f, -0.215f, 0.215f, 0.42f).withIndex()) at(apps[i], w / 2 + x * s * 1.05f, rowY - (if (i == 1 || i == 2) 0f else s * 0.02f), br)
            at(rock[0], w / 2, rowY - s * 0.052f, s * 0.05f); at(rock[1], w / 2, rowY + s * 0.06f, s * 0.05f)
            val plate = s * 0.085f; val y = screen.top - s * 0.105f
            menu.set(screen.left, y, screen.left + s * 0.24f, y + plate); games.set(screen.left + s * 0.3f, y, screen.right, y + plate)
            val low = rowY + s * 0.16f; val room = h - low
            body.set(screen.left - s * 0.085f, h * 0.004f, screen.right + s * 0.085f, low)
            if (room > w * 0.25f) {
                val my = low + room * 0.5f
                dr = minOf(w * 0.22f, room * 0.4f); dx = w * 0.27f; dy = my
                val fr = minOf(w * 0.1f, room * 0.21f)
                at(fire[0], w * 0.86f, my - fr * 0.55f, fr); at(fire[1], w * 0.63f, my + fr * 0.35f, fr)
                choose.set(w * 0.6f, my + fr * 1.55f, w * 0.96f, my + fr * 1.55f + minOf(w * 0.08f, room * 0.13f)); if (choose.bottom > h) choose.offset(0f, h - choose.bottom)
            } else { dr = 0f }
        } else {
            val tallness = if (area) 1.375f else 1f
            val s = minOf(h * 0.94f / tallness, w * 0.52f); u = minOf(s, h * 0.9f)
            val top = (h - s * tallness) / 2
            screen.set(w / 2 - s / 2, top, w / 2 + s / 2, top + s); if (area) write.set(screen.left, screen.bottom, screen.right, screen.bottom + s * 0.375f)
            body.set(w * 0.004f, h * 0.006f, w * 0.996f, h * 0.994f)
            val side = screen.left - s * 0.035f; val r = w - side; val m = side * 0.07f; val pl = minOf(h * 0.09f, side * 0.24f)
            // left: the two plates, the pad, the icons of the left; right: the application buttons, A and B, the icons of the right
            menu.set(m * 1.6f, h * 0.035f, side * 0.45f, h * 0.035f + pl); games.set(side * 0.5f, h * 0.035f, side - m, h * 0.035f + pl)
            dr = minOf(side * 0.4f, h * 0.24f); dx = side * 0.5f; dy = h * 0.47f
            val br = minOf(side * 0.105f, h * 0.06f)
            for (i in 0..3) at(apps[i], r + side * (0.14f + 0.24f * i), h * 0.1f, br)
            val fr = minOf(side * 0.17f, h * 0.105f)
            at(fire[0], r + side * 0.74f, h * 0.42f, fr); at(fire[1], r + side * 0.3f, h * 0.5f, fr)
            choose.set(r + side * 0.22f, h * 0.645f, w - side * 0.22f, h * 0.645f + pl * 0.8f)
            val ir = minOf(side * 0.12f, h * 0.065f); val iy = h * 0.87f
            at(rock[0], side * 0.2f, iy, ir); at(rock[1], side * 0.45f, iy, ir)
            if (!area) { at(icons[0], side * 0.8f, iy, ir); for (i in 1..4) at(icons[i], r + side * (0.14f + 0.24f * (i - 1)), iy, minOf(ir, side * 0.105f)) }
        }
        glass.set(screen); if (!write.isEmpty) glass.bottom = write.bottom
        val e = screen.width() * 0.028f; glass.inset(-e, -e)
        // the case: its long sides curve in towards the middle on the metal ones
        val b = body; val q = if (tall && (metal || id == "palmvx")) b.width() * 0.018f else 0f; val rr = b.width() * (if (tall) 0.06f else 0.03f); val foot = if (tall) b.height() * 0.02f else 0f
        shape.apply {
            moveTo(b.left + rr, b.top); lineTo(b.right - rr, b.top); quadTo(b.right, b.top, b.right, b.top + rr)
            quadTo(b.right - q * 2, b.centerY(), b.right, b.bottom - rr - foot); quadTo(b.right, b.bottom - foot, b.right - rr, b.bottom - foot * 0.8f)
            quadTo(b.centerX(), b.bottom + foot, b.left + rr, b.bottom - foot * 0.8f); quadTo(b.left, b.bottom - foot, b.left, b.bottom - rr - foot)
            quadTo(b.left + q * 2, b.centerY(), b.left, b.top + rr); quadTo(b.left, b.top, b.left + rr, b.top); close()
        }
    }

    override fun onDraw(cv: Canvas) {
        if (width == 0) return
        backdrop(cv, c(0xFF2B2A29))
        paint.color = Color.BLACK
        paint.shader = LinearGradient(body.left, body.top, body.right, body.bottom, intArrayOf(caseA, caseB, caseA), floatArrayOf(0f, 0.62f, 1f), Shader.TileMode.CLAMP)
        cv.drawPath(shape, paint); paint.shader = null
        line.color = c(0x55FFFFFF); line.strokeWidth = u * 0.005f; cv.drawPath(shape, line)
        val gr = u * 0.02f
        paint.color = c(0xFF17181A); cv.drawRoundRect(glass, gr, gr, paint)
        line.color = c(0x66000000); cv.drawRoundRect(glass, gr, gr, line)
        frame.setPixels(px, 0, 160, 0, 0, 160, 160)
        cv.drawBitmap(frame, null, screen, sharp)
        if (!write.isEmpty) drawWriting(cv)
        plate(cv, menu, "MENU"); plate(cv, games, label ?: "GAMES")
        val on = mask or externalMask
        for ((i, k) in apps.withIndex()) if (k.r > 0) { button(cv, k, on and k.bit != 0); glyph(cv, i, k.x, k.y, k.r * 0.55f, c(0xFF1C1E20)) }
        for ((i, k) in rock.withIndex()) if (k.r > 0) { button(cv, k, on and k.bit != 0); arrow(cv, k.x, k.y, k.r * 0.4f, if (i == 0) 0f else 180f, c(0xFF1C1E20)) }
        for ((i, k) in icons.withIndex()) if (k.r > 0) icon(cv, i, k.x, k.y, k.r, on and k.bit != 0)
        if (dr > 0) drawPad(cv, on)
    }

    private fun drawWriting(cv: Canvas) {
        val s = screen.width() / 160f; val x0 = write.left; val y0 = write.top
        paint.color = under; cv.drawRect(write, paint)
        val p = RectF(x0 + 29 * s, y0 + 3 * s, x0 + 131 * s, y0 + 57 * s)
        paint.color = panel; cv.drawRoundRect(p, 3 * s, 3 * s, paint)
        val ink = if (colour) Color.WHITE else c(0xFF2B3024)
        line.color = ink; line.strokeWidth = s * 0.7f; cv.drawRoundRect(p, 3 * s, 3 * s, line)
        // letters on the left of the two marks, numbers on the right
        paint.color = ink; val mx = x0 + 91 * s
        for (d in intArrayOf(0, 1)) { val y = if (d == 0) p.top else p.bottom; val k = if (d == 0) 1 else -1
            cv.drawPath(Path().apply { moveTo(mx - 2.2f * s, y); lineTo(mx + 2.2f * s, y); lineTo(mx, y + k * 3.4f * s); close() }, paint) }
        text.color = ink; text.textSize = 7 * s; cv.drawText("abc", p.left + 9 * s, p.bottom - 3.5f * s, text); cv.drawText("123", p.right - 9 * s, p.bottom - 3.5f * s, text)
        val on = mask or externalMask
        for (i in 0..3) icon(cv, i, x0 + (if (i < 2) 14f else 146f) * s, y0 + (if (i % 2 == 0) 16f else 45f) * s, 10.5f * s, on and icons[i].bit != 0)
    }

    private fun button(cv: Canvas, k: Key, down: Boolean) {
        paint.color = c(0x88000000); cv.drawCircle(k.x, k.y, k.r * 1.12f, paint)
        paint.color = Color.BLACK
        val a = if (metal || id == "palmvx") c(0xFFE8E9E6) else c(0xFF9AA39B); val b = if (metal || id == "palmvx") c(0xFF8B8D8A) else c(0xFF59625B)
        paint.shader = LinearGradient(k.x, k.y - k.r, k.x, k.y + k.r, if (down) b else a, if (down) a else b, Shader.TileMode.CLAMP)
        cv.drawCircle(k.x, k.y, k.r, paint); paint.shader = null
    }

    private fun arrow(cv: Canvas, x: Float, y: Float, r: Float, turn: Float, col: Int) {
        cv.save(); cv.rotate(turn, x, y); paint.color = col
        cv.drawPath(Path().apply { moveTo(x, y - r); lineTo(x + r, y + r * 0.6f); lineTo(x - r, y + r * 0.6f); close() }, paint); cv.restore()
    }

    /** diary, telephone, things to do, notes */
    private fun glyph(cv: Canvas, i: Int, x: Float, y: Float, r: Float, col: Int) {
        line.color = col; line.strokeWidth = r * 0.17f; paint.color = col
        when (i) {
            0 -> { cv.drawRoundRect(RectF(x - r * 0.8f, y - r * 0.7f, x + r * 0.8f, y + r * 0.8f), r * 0.15f, r * 0.15f, line); cv.drawRect(x - r * 0.8f, y - r * 0.7f, x + r * 0.8f, y - r * 0.3f, paint)
                for (a in -1..1) for (b in 0..1) cv.drawCircle(x + a * r * 0.42f, y + r * (0.05f + b * 0.42f), r * 0.11f, paint) }
            1 -> { cv.save(); cv.rotate(-45f, x, y); line.strokeWidth = r * 0.3f; cv.drawArc(RectF(x - r * 0.75f, y - r * 0.55f, x + r * 0.75f, y + r * 0.95f), 195f, 150f, false, line)
                for (d in intArrayOf(-1, 1)) cv.drawRoundRect(RectF(x + d * r * 0.68f - r * 0.27f, y - r * 0.1f, x + d * r * 0.68f + r * 0.27f, y + r * 0.38f), r * 0.1f, r * 0.1f, paint); cv.restore() }
            2 -> for (b in -1..1) { val yy = y + b * r * 0.58f; cv.drawLine(x - r * 0.05f, yy, x + r * 0.85f, yy, line)
                cv.drawPath(Path().apply { moveTo(x - r * 0.85f, yy); lineTo(x - r * 0.62f, yy + r * 0.2f); lineTo(x - r * 0.3f, yy - r * 0.25f) }, line) }
            else -> cv.drawPath(Path().apply { moveTo(x - r * 0.85f, y - r * 0.2f); cubicTo(x - r * 0.7f, y - r, x - r * 0.1f, y - r * 0.7f, x - r * 0.45f, y); cubicTo(x - r * 0.8f, y + r * 0.7f, x - r * 0.1f, y + r * 0.8f, x + r * 0.05f, y + r * 0.1f)
                moveTo(x + r * 0.1f, y + r * 0.75f); lineTo(x + r * 0.85f, y - r * 0.75f) }, line)
        }
    }

    /** house, menu, calculator, magnifying glass, and the pen for the area itself */
    private fun icon(cv: Canvas, i: Int, x: Float, y: Float, rr: Float, down: Boolean) {
        val bright = colour || write.isEmpty
        paint.color = if (down) c(0xFFFFC860) else if (bright) c(0xFFF1F2EE) else c(0xFF2B3024); cv.drawCircle(x, y, rr, paint)
        val col = if (bright || down) c(0xFF2C3029) else c(0xFFC4CDB2); val r = rr * 0.62f
        paint.color = col; line.color = col; line.strokeWidth = r * 0.18f
        when (i) {
            0 -> { cv.drawPath(Path().apply { moveTo(x - r, y + r * 0.05f); lineTo(x, y - r * 0.85f); lineTo(x + r, y + r * 0.05f) }, line)
                cv.drawPath(Path().apply { moveTo(x - r * 0.68f, y + r * 0.1f); lineTo(x, y - r * 0.55f); lineTo(x + r * 0.68f, y + r * 0.1f); lineTo(x + r * 0.68f, y + r * 0.85f); lineTo(x + r * 0.2f, y + r * 0.85f); lineTo(x + r * 0.2f, y + r * 0.3f); lineTo(x - r * 0.2f, y + r * 0.3f); lineTo(x - r * 0.2f, y + r * 0.85f); lineTo(x - r * 0.68f, y + r * 0.85f); close() }, paint) }
            1 -> { cv.drawRect(x - r * 0.85f, y - r * 0.8f, x + r * 0.5f, y - r * 0.4f, paint); cv.drawRect(RectF(x - r * 0.5f, y - r * 0.4f, x + r * 0.5f, y + r * 0.85f), line)
                for (b in 0..2) cv.drawLine(x - r * 0.22f, y + r * (-0.08f + b * 0.32f), x + r * 0.22f, y + r * (-0.08f + b * 0.32f), line) }
            2 -> { text.color = col; text.textSize = r * 1.05f; for ((n, t) in listOf("+", "−", "×", "=").withIndex()) cv.drawText(t, x + (if (n % 2 == 0) -1 else 1) * r * 0.45f, y + (if (n < 2) -0.08f else 0.82f) * r, text) }
            3 -> { cv.drawCircle(x + r * 0.22f, y - r * 0.22f, r * 0.55f, line); line.strokeWidth = r * 0.32f; cv.drawLine(x - r * 0.3f, y + r * 0.3f, x - r * 0.75f, y + r * 0.75f, line) }
            else -> glyph(cv, 3, x, y, r, col)
        }
    }

    private fun plate(cv: Canvas, r: RectF, s: String) {
        if (r.isEmpty) return
        val h = r.height()
        paint.color = c(0x33000000); cv.drawRoundRect(r, h * 0.3f, h * 0.3f, paint)
        line.color = c(0x44FFFFFF); line.strokeWidth = maxOf(1f, h * 0.03f); cv.drawRoundRect(r, h * 0.3f, h * 0.3f, line)
        text.color = printed; text.textSize = h * 0.46f
        var t = s
        while (t.length > 4 && text.measureText(t) > r.width() * 0.9f) t = t.dropLast(2) + "…"
        val f = minOf(1f, r.width() * 0.9f / text.measureText(t)); text.textSize *= f
        cv.drawText(t, r.centerX(), r.centerY() + text.textSize * 0.36f, text)
    }

    private fun drawPad(cv: Canvas, on: Int) {
        fun lit(i: Int) = mask and (PAD shl i) != 0 || externalMask and keys.bits[i] != 0
        paint.color = c(0x66000000); cv.drawCircle(dx, dy, dr, paint)
        val a = dr * 0.31f; val l = dr * 0.9f; val rr = a * 0.35f
        paint.color = c(0xFF1D1F22)
        cv.drawRoundRect(RectF(dx - a, dy - l, dx + a, dy + l), rr, rr, paint); cv.drawRoundRect(RectF(dx - l, dy - a, dx + l, dy + a), rr, rr, paint)
        for ((i, t) in floatArrayOf(-90f, 90f, 0f, 180f).withIndex()) {
            val x = dx + (if (i == 0) -1 else if (i == 1) 1 else 0) * dr * 0.62f; val y = dy + (if (i == 2) -1 else if (i == 3) 1 else 0) * dr * 0.62f
            arrow(cv, x, y, dr * 0.13f, t, if (lit(i)) c(0xFFFFC860) else c(0xFF8D9297))
        }
        for ((i, k) in fire.withIndex()) {
            paint.color = c(0x66000000); cv.drawCircle(k.x, k.y, k.r * 1.1f, paint)
            paint.color = if (lit(4 + i)) c(0xFFE0A33A) else c(0xFF1D1F22); cv.drawCircle(k.x, k.y, k.r, paint)
            text.color = Color.WHITE; text.textSize = k.r * 0.8f; cv.drawText(if (i == 0) "A" else "B", k.x, k.y + text.textSize * 0.36f, text)
        }
        if (!choose.isEmpty) { val old = printed; plateOn(cv, choose, "PAD KEYS", if (tall) c(0xFFC9CCCE) else old) }
    }
    private fun plateOn(cv: Canvas, r: RectF, s: String, col: Int) {
        val h = r.height(); paint.color = c(0x33000000); cv.drawRoundRect(r, h * 0.3f, h * 0.3f, paint)
        line.color = c(0x55FFFFFF); line.strokeWidth = maxOf(1f, h * 0.03f); cv.drawRoundRect(r, h * 0.3f, h * 0.3f, line)
        text.color = col; text.textSize = h * 0.46f; cv.drawText(s, r.centerX(), r.centerY() + text.textSize * 0.36f, text)
    }

    /** the pad's part in bits of its own, so that two parts sending the same are told apart */
    private fun hit(x: Float, y: Float): Int {
        if (dr > 0) { val ax = x - dx; val ay = y - dy; val d = hypot(ax, ay)
            if (d < dr * 1.15f) {
                if (d < dr * 0.14f) return 0
                return (if (abs(ax) > d * 0.38f) (if (ax < 0) PAD else PAD shl 1) else 0) or (if (abs(ay) > d * 0.38f) (if (ay < 0) PAD shl 2 else PAD shl 3) else 0)
            } }
        return round.filter { it.r > 0 }.map { it to hypot(x - it.x, y - it.y) / it.r }.filter { it.second < 1.45f }.minByOrNull { it.second }?.first?.bit ?: 0
    }

    private fun update() {
        val m = held.values.fold(0) { a, v -> a or v }
        if (m == mask) return
        if (m and mask.inv() != 0) performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
        mask = m
        var o = m and 0xffff
        for (i in 0..5) if (m and (PAD shl i) != 0) o = o or keys.bits[i]
        onInput?.invoke(o); invalidate()
    }

    override fun pictureArea(): RectF = screen
    override fun controlAt(x: Float, y: Float) = menu.around(x, y) || games.around(x, y) || choose.around(x, y) || write.around(x, y) || hit(x, y) != 0

    private fun touchable(x: Float, y: Float) = screen.around(x, y, screen.width() * 0.02f) || write.around(x, y, screen.width() * 0.02f)
    private fun sendPen(x: Float, y: Float) {
        val s = screen.width(); val low = if (write.isEmpty) 0.999f else 1.374f
        onPen?.invoke(((x - screen.left) / s).coerceIn(0f, 0.999f), ((y - screen.top) / s).coerceIn(0f, low))
    }

    override fun onTouchEvent(e: MotionEvent): Boolean {
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN, MotionEvent.ACTION_POINTER_DOWN -> {
                val i = e.actionIndex; val x = e.getX(i); val y = e.getY(i); val p = e.getPointerId(i)
                if (touchable(x, y)) { if (pen < 0) { pen = p; sendPen(x, y) }; return true }
                when { menu.around(x, y, u * 0.01f) -> { onMenu?.invoke(); return true }; games.around(x, y, u * 0.01f) -> { onGames?.invoke(); return true }; choose.around(x, y, u * 0.01f) -> { onKeys?.invoke(); return true } }
                held[p] = hit(x, y); update()
            }
            MotionEvent.ACTION_MOVE -> {
                for (i in 0 until e.pointerCount) { val p = e.getPointerId(i)
                    if (p == pen) {
                        // every point in between, so that writing is seen whole
                        for (n in 0 until e.historySize) sendPen(e.getHistoricalX(i, n), e.getHistoricalY(i, n))
                        sendPen(e.getX(i), e.getY(i))
                    } else if (p in held) held[p] = hit(e.getX(i), e.getY(i)) }
                update()
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_POINTER_UP -> { val p = e.getPointerId(e.actionIndex); if (p == pen) { pen = -1; onPen?.invoke(-1f, -1f) }; held.remove(p); update() }
            MotionEvent.ACTION_CANCEL -> { held.clear(); if (pen >= 0) { pen = -1; onPen?.invoke(-1f, -1f) }; update() }
        }
        return true
    }
}
