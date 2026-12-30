package com.hcode91.pocketplug

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.*
import android.view.HapticFeedbackConstants
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.View
import kotlin.math.hypot
import kotlin.math.min

/** Input bits of the GP327902 camera toys (GplCore: GPIO 0x38 / 0x39 / 0x3a / 0x3c). */
object CamToyBits {
    const val YELLOW = 0x01     // the yellow star: next / change
    const val BACK = 0x02
    const val SHUTTER = 0x04
    const val PURPLE = 0x08     // the purple star: OK (held: power)

    const val KEY = 0x01        // the touch-screen camera: its toy key is turned in the lock
    const val TOUCH = 0x200     // a finger on the picture (where: analogue stick 2)

    /** The touch-screen camera on a gamepad: the pad and A press the middle of each side and of the picture, B its top left corner. */
    fun touchKeyBit(code: Int): Int = when (code) {
        KeyEvent.KEYCODE_BUTTON_X, KeyEvent.KEYCODE_BUTTON_R1, KeyEvent.KEYCODE_BUTTON_L1, KeyEvent.KEYCODE_K -> KEY
        KeyEvent.KEYCODE_BUTTON_START, KeyEvent.KEYCODE_BUTTON_SELECT, KeyEvent.KEYCODE_BUTTON_Y, KeyEvent.KEYCODE_ESCAPE -> PURPLE
        KeyEvent.KEYCODE_BUTTON_B, KeyEvent.KEYCODE_DEL -> 1 shl 24
        KeyEvent.KEYCODE_DPAD_UP -> 1 shl 21
        KeyEvent.KEYCODE_DPAD_LEFT -> 1 shl 23
        KeyEvent.KEYCODE_BUTTON_A, KeyEvent.KEYCODE_DPAD_CENTER, KeyEvent.KEYCODE_ENTER -> 1 shl 20
        KeyEvent.KEYCODE_DPAD_RIGHT -> 1 shl 17
        KeyEvent.KEYCODE_DPAD_DOWN -> 1 shl 19
        else -> 0
    }

    fun keyBit(code: Int): Int = when (code) {
        KeyEvent.KEYCODE_BUTTON_X, KeyEvent.KEYCODE_BUTTON_Y, KeyEvent.KEYCODE_DPAD_RIGHT, KeyEvent.KEYCODE_DPAD_DOWN, KeyEvent.KEYCODE_Z -> YELLOW
        KeyEvent.KEYCODE_BUTTON_A, KeyEvent.KEYCODE_ENTER, KeyEvent.KEYCODE_DPAD_CENTER, KeyEvent.KEYCODE_X -> PURPLE
        KeyEvent.KEYCODE_BUTTON_B, KeyEvent.KEYCODE_DPAD_LEFT, KeyEvent.KEYCODE_DPAD_UP, KeyEvent.KEYCODE_DEL, KeyEvent.KEYCODE_C -> BACK
        KeyEvent.KEYCODE_BUTTON_R1, KeyEvent.KEYCODE_BUTTON_L1, KeyEvent.KEYCODE_SPACE -> SHUTTER
        else -> 0
    }
}

/**
 * A toy camera like the ones built on GeneralPlus's GP327902: a rounded, softly coloured body with a
 * square 128 x 128 screen, two big star buttons under it (yellow: next / change, purple: OK, held to
 * switch on and off), a small back button and the shutter on the top edge. No characters, names or
 * logos are drawn.
 *
 * On a tall view the buttons sit under the screen; on a wide one (a landscape phone, or one screen
 * of a dual-screen handheld) beside it. The emulator's menu opens from the small "≡".
 *
 * [touchScreen]: the older pink one, worked by touching its picture, after a photo: a small arched door with white scrolls, hearts
 * and stars in relief, a heart-shaped lens in a ring of holes at the top and a keyhole beside the screen for its golden toy key.
 * The heart at the bottom is HOME.
 */
class CameraToyView(ctx: Context, private val touchScreen: Boolean = false) : View(ctx), SkinPicture {

    /** a finger on the picture, 0-1 across and down */
    var onPicture: ((Float, Float) -> Unit)? = null

    var onInput: ((Int) -> Unit)? = null
    var onMenu: (() -> Unit)? = null
    var externalMask = 0
        set(v) { field = v; postInvalidate() }

    private val frame = Bitmap.createBitmap(128, 128, Bitmap.Config.ARGB_8888)
    private val framePx = IntArray(128 * 128)
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    private val text = Paint(Paint.ANTI_ALIAS_FLAG).apply { textAlign = Paint.Align.CENTER; typeface = Typeface.DEFAULT_BOLD }
    private val crisp = Paint()   // nearest-neighbour: the panel's pixels stay sharp

    private val body = RectF()
    private val bezel = RectF()
    private val screen = RectF()
    private val shutter = RectF()
    private val yellow = PointF(); private val purple = PointF(); private var starR = 0f
    private val back = PointF(); private var backR = 0f
    private val menuDot = PointF(); private var menuR = 0f
    private var bodyR = 0f

    private val pointers = HashMap<Int, Int>()
    private var touchMask = 0

    fun updateFrame(px: IntArray) {
        if (px.size < framePx.size) return
        synchronized(framePx) { System.arraycopy(px, 0, framePx, 0, framePx.size) }
        postInvalidate()
    }

    override fun onSizeChanged(w: Int, h: Int, ow: Int, oh: Int) {
        val wf = w.toFloat(); val hf = h.toFloat()
        if (wf > hf * 1.15f) {
            // wide: screen on the left, the buttons in a column on the right
            var bh = hf * 0.9f; var bw = bh * 1.55f
            if (bw > wf * 0.96f) { bw = wf * 0.96f; bh = bw / 1.55f }
            body.set((wf - bw) / 2, (hf - bh) / 2 + bh * 0.04f, (wf + bw) / 2, (hf + bh) / 2)
            bodyR = bh * 0.16f
            val s = bh * 0.72f
            screen.set(body.left + bh * 0.14f, body.centerY() - s / 2 + bh * 0.02f, body.left + bh * 0.14f + s, body.centerY() + s / 2 + bh * 0.02f)
            starR = bh * 0.12f
            val cx = (screen.right + body.right) / 2
            yellow.set(cx - starR * 1.15f, body.centerY() + bh * 0.1f)
            purple.set(cx + starR * 1.15f, body.centerY() + bh * 0.1f)
            backR = bh * 0.06f
            back.set(cx, body.top + bh * 0.3f)
            shutter.set(body.right - bh * 0.42f, body.top - bh * 0.05f, body.right - bh * 0.16f, body.top + bh * 0.02f)
        } else {
            var bw = wf * 0.92f; var bh = bw * 1.45f
            if (bh > hf * 0.94f) { bh = hf * 0.94f; bw = bh / 1.45f }
            body.set((wf - bw) / 2, (hf - bh) / 2 + bh * 0.03f, (wf + bw) / 2, (hf + bh) / 2)
            bodyR = bw * 0.16f
            val s = bw * 0.74f
            screen.set(body.centerX() - s / 2, body.top + bw * 0.14f, body.centerX() + s / 2, body.top + bw * 0.14f + s)
            starR = bw * 0.12f
            val cy = (screen.bottom + body.bottom) / 2 + bw * 0.02f
            yellow.set(body.centerX() - bw * 0.2f, cy)
            purple.set(body.centerX() + bw * 0.2f, cy)
            backR = bw * 0.055f
            back.set(body.centerX(), cy + starR * 0.95f)
            shutter.set(body.right - bw * 0.36f, body.top - bw * 0.05f, body.right - bw * 0.12f, body.top + bw * 0.02f)
            if (touchScreen) {
                bw = min(wf * 0.96f, hf * 0.96f / 1.36f); bh = bw * 1.36f
                body.set((wf - bw) / 2, (hf - bh) / 2, (wf + bw) / 2, (hf + bh) / 2)
                val q = bw * 0.56f; val l = body.left + bw * 0.17f; val t = body.top + bw * 0.52f
                screen.set(l, t, l + q, t + q)
                starR = bw * 0.085f; yellow.set(body.left + bw * 0.875f, screen.centerY() + bw * 0.02f); purple.set(body.centerX(), body.bottom - bw * 0.155f)
            }
        }
        bezel.set(screen.left - starR * 0.18f, screen.top - starR * 0.18f, screen.right + starR * 0.18f, screen.bottom + starR * 0.18f)
        menuR = starR * 0.3f
        if (touchScreen && wf <= hf * 1.15f) { menuR = starR * 0.4f; menuDot.set(menuR * 2f, menuR * 2f) } else menuDot.set(if (wf > hf * 1.15f) body.right - bodyR * 0.75f else body.left + bodyR * 0.75f, body.bottom - bodyR * 0.75f)
    }

    override fun onDraw(c: Canvas) {
        backdrop(c, 0xFF1B1626.toInt())
        val held = touchMask or externalMask
        val u = min(body.width(), body.height())

        // shutter on the top edge
        val sDown = held and CamToyBits.SHUTTER != 0
        if (!touchScreen) paint.color = if (sDown) 0xFFD9C3F7.toInt() else 0xFFEFE3FF.toInt()
        if (!touchScreen) c.drawRoundRect(shutter.left, shutter.top + (if (sDown) u * 0.015f else 0f), shutter.right, shutter.bottom + u * 0.04f, u * 0.03f, u * 0.03f, paint)

        if (touchScreen && width <= height * 1.15f) { drawDoor(c, held); return }

        // body
        paint.color = 0x55000000
        c.drawRoundRect(body.left + u * 0.012f, body.top + u * 0.02f, body.right + u * 0.012f, body.bottom + u * 0.02f, bodyR, bodyR, paint)
        paint.color = Color.BLACK
        paint.shader = LinearGradient(0f, body.top, 0f, body.bottom, if (touchScreen) 0xFFF6B4E6.toInt() else 0xFFC9B2F5.toInt(), if (touchScreen) 0xFFE28AD2.toInt() else 0xFF9F84DE.toInt(), Shader.TileMode.CLAMP)
        c.drawRoundRect(body, bodyR, bodyR, paint)
        paint.shader = null
        stroke.color = 0xFFE4D8FF.toInt(); stroke.strokeWidth = u * 0.012f
        c.drawRoundRect(body.left + u * 0.01f, body.top + u * 0.01f, body.right - u * 0.01f, body.bottom - u * 0.01f, bodyR, bodyR, stroke)

        // screen
        paint.color = 0xFFF7F3FF.toInt()
        c.drawRoundRect(bezel, u * 0.04f, u * 0.04f, paint)
        paint.color = 0xFF101014.toInt()
        c.drawRect(screen, paint)
        synchronized(framePx) { frame.setPixels(framePx, 0, 128, 0, 0, 128, 128) }
        c.drawBitmap(frame, null, screen, crisp)

        if (touchScreen) { drawLock(c, yellow, held and CamToyBits.KEY != 0); drawHome(c, purple, held and CamToyBits.PURPLE != 0); drawMenuDot(c); return }

        drawStar(c, yellow, 0xFFF4DE6A.toInt(), 0xFFD6B937.toInt(), held and CamToyBits.YELLOW != 0)
        drawStar(c, purple, 0xFFD39BF0.toInt(), 0xFFA76BCB.toInt(), held and CamToyBits.PURPLE != 0)

        // back: a small round button with a return arrow
        val bDown = held and CamToyBits.BACK != 0
        paint.color = if (bDown) 0xFFCFC2E8.toInt() else 0xFFF2ECFF.toInt()
        c.drawCircle(back.x, back.y, backR, paint)
        stroke.color = 0xFF7A63B5.toInt(); stroke.strokeWidth = backR * 0.18f; stroke.strokeCap = Paint.Cap.ROUND
        val r = backR * 0.45f
        c.drawArc(back.x - r, back.y - r, back.x + r, back.y + r, 200f, 250f, false, stroke)
        c.drawLine(back.x - r * 0.95f, back.y - r * 0.35f, back.x - r * 0.95f, back.y - r * 1.05f, stroke)
        c.drawLine(back.x - r * 0.95f, back.y - r * 0.35f, back.x - r * 0.3f, back.y - r * 0.35f, stroke)
        stroke.strokeCap = Paint.Cap.BUTT

        drawMenuDot(c)
    }

    private fun drawMenuDot(c: Canvas) {
        // emulator menu
        paint.color = 0x33000000; c.drawCircle(menuDot.x, menuDot.y, menuR * 1.3f, paint)
        text.color = 0xCCFFFFFF.toInt(); text.textSize = menuR * 1.8f
        c.drawText("≡", menuDot.x, menuDot.y + menuR * 0.6f, text)
    }

    /** the keyhole with the golden toy key in it: hold it and the key turns */
    private fun drawLock(c: Canvas, p: PointF, down: Boolean) {
        val r = starR
        paint.color = 0xFFB85AA4.toInt(); c.drawCircle(p.x, p.y - r * 0.1f, r * 0.72f, paint); c.drawRect(p.x - r * 0.32f, p.y, p.x + r * 0.32f, p.y + r * 1.05f, paint)
        paint.color = 0xFF7E3A70.toInt(); c.drawCircle(p.x, p.y - r * 0.1f, r * 0.56f, paint)
        c.save(); c.rotate(if (down) 90f else 0f, p.x, p.y)
        // a heart for the bow, two wings, the shaft and its bit
        for ((k, g) in listOf(0xFF7A5A34.toInt() to 0.07f, 0xFFE2BE8A.toInt() to 0f)) {
            paint.color = k
            heart(p.x, p.y - r * 0.5f, r * (0.92f + g)); c.drawPath(starPath, paint)
            for (m in listOf(-1f, 1f)) { c.save(); c.rotate(m * 24f, p.x + m * r * 0.5f, p.y + r * 0.26f); c.drawOval(p.x + m * r * 0.5f - r * (0.42f + g), p.y + r * 0.26f - r * (0.15f + g), p.x + m * r * 0.5f + r * (0.42f + g), p.y + r * 0.26f + r * (0.15f + g), paint); c.restore() }
            c.drawRoundRect(p.x - r * (0.14f + g), p.y, p.x + r * (0.14f + g), p.y + r * (1.4f + g), r * 0.12f, r * 0.12f, paint)
            c.drawRect(p.x, p.y + r * (0.86f - g), p.x + r * (0.36f + g), p.y + r * (1.0f + g), paint); c.drawRect(p.x, p.y + r * (1.12f - g), p.x + r * (0.36f + g), p.y + r * (1.26f + g), paint)
        }
        paint.color = 0xFFF7E6C4.toInt(); heart(p.x, p.y - r * 0.5f, r * 0.42f); c.drawPath(starPath, paint)
        c.restore()
        text.color = 0xFF8A3A7A.toInt(); text.textSize = r * 0.36f; c.drawText("TURN", p.x, p.y + r * 1.86f, text)
    }

    private fun heart(x: Float, y: Float, k: Float) {
        starPath.reset(); starPath.moveTo(x, y + k * 0.62f)
        starPath.cubicTo(x - k * 1.25f, y - k * 0.22f, x - k * 0.62f, y - k * 0.98f, x, y - k * 0.42f)
        starPath.cubicTo(x + k * 0.62f, y - k * 0.98f, x + k * 1.25f, y - k * 0.22f, x, y + k * 0.62f); starPath.close()
    }

    /** the arched pink one, standing up */
    private fun drawDoor(c: Canvas, held: Int) {
        val l = body.left; val t = body.top; val u = body.width()
        fun x(v: Float) = l + v * u
        fun y(v: Float) = t + v * u
        val door = Path().apply { moveTo(x(0.09f), y(1.30f)); cubicTo(x(0.03f), y(1.0f), x(0f), y(0.8f), x(0f), y(0.6f)); cubicTo(x(0f), y(0.22f), x(0.2f), y(0f), x(0.5f), y(0f)); cubicTo(x(0.8f), y(0f), x(1f), y(0.22f), x(1f), y(0.6f))
            cubicTo(x(1f), y(0.8f), x(0.97f), y(1.0f), x(0.91f), y(1.30f)); quadTo(x(0.9f), y(1.35f), x(0.84f), y(1.35f)); lineTo(x(0.16f), y(1.35f)); quadTo(x(0.1f), y(1.35f), x(0.09f), y(1.30f)); close() }
        c.save(); c.translate(u * 0.014f, u * 0.018f); paint.color = 0xFFA84E96.toInt(); c.drawPath(door, paint); c.restore()
        paint.color = Color.BLACK; paint.shader = LinearGradient(0f, y(0f), 0f, y(1.35f), 0xFFF7B2E8.toInt(), 0xFFEB92DA.toInt(), Shader.TileMode.CLAMP); c.drawPath(door, paint); paint.shader = null
        // white scrolls, the right side mirroring the left
        stroke.strokeCap = Paint.Cap.ROUND
        val white = 0xFFFBF6F0.toInt()
        fun both(w: Float, build: Path.(Float, (Float) -> Float) -> Unit) = listOf(false, true).forEach { m ->
            val q = Path(); q.build(1f) { v -> if (m) x(1f - v) else x(v) }
            c.save(); c.translate(0f, u * 0.006f); stroke.color = 0x66A04A90; stroke.strokeWidth = u * w; c.drawPath(q, stroke); c.restore(); stroke.color = white; stroke.strokeWidth = u * w; c.drawPath(q, stroke) }
        both(0.024f) { _, X -> moveTo(X(0.5f), y(0.075f)); cubicTo(X(0.42f), y(0.04f), X(0.3f), y(0.1f), X(0.31f), y(0.21f)); cubicTo(X(0.24f), y(0.19f), X(0.16f), y(0.25f), X(0.18f), y(0.36f)) }
        both(0.02f) { _, X -> moveTo(X(0.05f), y(0.56f)); cubicTo(X(0.06f), y(0.46f), X(0.14f), y(0.43f), X(0.13f), y(0.51f)) }
        both(0.02f) { _, X -> moveTo(X(0.46f), y(0.475f)); cubicTo(X(0.36f), y(0.42f), X(0.26f), y(0.42f), X(0.21f), y(0.475f)) }
        both(0.02f) { _, X -> moveTo(X(0.5f), y(1.155f)); cubicTo(X(0.4f), y(1.1f), X(0.34f), y(1.17f), X(0.22f), y(1.115f)) }
        both(0.018f) { _, X -> moveTo(X(0.4f), y(1.27f)); cubicTo(X(0.32f), y(1.28f), X(0.3f), y(1.21f), X(0.22f), y(1.2f)); moveTo(X(0.31f), y(1.24f)); cubicTo(X(0.27f), y(1.25f), X(0.26f), y(1.29f), X(0.29f), y(1.3f)) }
        both(0.018f) { _, X -> moveTo(X(0.36f), y(0.3f)); cubicTo(X(0.27f), y(0.25f), X(0.26f), y(0.34f), X(0.33f), y(0.39f)) }
        stroke.strokeWidth = u * 0.02f; stroke.color = white
        c.drawPath(Path().apply { moveTo(x(0.105f), y(0.56f)); cubicTo(x(0.13f), y(0.66f), x(0.08f), y(0.7f), x(0.11f), y(0.8f)); cubicTo(x(0.08f), y(0.9f), x(0.13f), y(0.95f), x(0.11f), y(1.05f)) }, stroke)
        stroke.strokeCap = Paint.Cap.BUTT
        paint.color = white
        for ((a, b, k) in listOf(Triple(0.5f, 0.36f, 0.105f), Triple(0.055f, 0.85f, 0.034f), Triple(0.17f, 1.29f, 0.04f), Triple(0.83f, 1.29f, 0.04f))) { heart(x(a), y(b), u * k); c.drawPath(starPath, paint) }
        paint.color = 0xFFF2A4E2.toInt(); heart(x(0.5f), y(0.365f), u * 0.07f); c.drawPath(starPath, paint); paint.color = white
        for ((a, b) in listOf(0.24f to 0.14f, 0.76f to 0.14f, 0.09f to 0.36f, 0.91f to 0.36f, 0.055f to 0.7f, 0.92f to 1.06f, 0.09f to 1.1f, 0.94f to 0.5f)) { spark(x(a), y(b), u * 0.03f); c.drawPath(starPath, paint) }
        // the lens in its ring of holes
        paint.color = 0xFFA04A90.toInt(); for (i in 0 until 12) { val a = Math.PI * 2 * i / 12; c.drawCircle(x(0.5f) + (Math.cos(a) * u * 0.088).toFloat(), y(0.2f) + (Math.sin(a) * u * 0.088).toFloat(), u * 0.011f, paint) }
        paint.color = white; heart(x(0.5f), y(0.205f), u * 0.056f); c.drawPath(starPath, paint); paint.color = 0xFF4A4458.toInt(); heart(x(0.5f), y(0.205f), u * 0.036f); c.drawPath(starPath, paint); paint.color = 0xFFB8C4DC.toInt(); c.drawCircle(x(0.49f), y(0.195f), u * 0.008f, paint)
        // the screen
        paint.color = 0xFFC468B2.toInt(); c.drawRect(bezel, paint); paint.color = 0xFF101014.toInt(); c.drawRect(screen, paint)
        synchronized(framePx) { frame.setPixels(framePx, 0, 128, 0, 0, 128, 128) }
        c.drawBitmap(frame, null, screen, crisp)
        drawLock(c, yellow, held and CamToyBits.KEY != 0)
        // HOME: the heart at the bottom
        val down = held and CamToyBits.PURPLE != 0
        paint.color = white; heart(purple.x, purple.y, starR * 1.25f); c.drawPath(starPath, paint); paint.color = if (down) 0xFFD070C0.toInt() else 0xFFF2A4E2.toInt(); heart(purple.x, purple.y, starR * 0.95f); c.drawPath(starPath, paint)
        text.color = 0xFF8A3A7A.toInt(); text.textSize = starR * 0.36f; c.drawText("HOME", purple.x, purple.y + starR * 0.04f, text)
        drawMenuDot(c)
    }

    private fun spark(x: Float, y: Float, r: Float) {
        starPath.reset(); starPath.moveTo(x, y - r); starPath.quadTo(x, y, x + r, y); starPath.quadTo(x, y, x, y + r); starPath.quadTo(x, y, x - r, y); starPath.quadTo(x, y, x, y - r); starPath.close()
    }

    private fun drawHome(c: Canvas, p: PointF, down: Boolean) {
        val r = starR
        paint.color = 0x44000000; c.drawCircle(p.x, p.y + r * 0.1f, r, paint)
        paint.color = if (down) 0xFFD8A4F0.toInt() else 0xFFFFF2F8.toInt(); c.drawCircle(p.x, p.y, r, paint)
        stroke.color = 0xFF9A5AC0.toInt(); stroke.strokeWidth = r * 0.09f; c.drawCircle(p.x, p.y, r * 0.78f, stroke)
        paint.color = 0xFF9A5AC0.toInt(); starPath.reset(); starPath.moveTo(p.x, p.y - r * 0.44f); starPath.lineTo(p.x + r * 0.46f, p.y); starPath.lineTo(p.x - r * 0.46f, p.y); starPath.close(); c.drawPath(starPath, paint)
        c.drawRect(p.x - r * 0.3f, p.y - r * 0.02f, p.x + r * 0.3f, p.y + r * 0.38f, paint)
        text.color = 0xFF8A3A64.toInt(); text.textSize = r * 0.32f; c.drawText("HOME", p.x, p.y + r * 1.42f, text)
    }

    private val starPath = Path()

    private fun drawStar(c: Canvas, p: PointF, top: Int, bottom: Int, down: Boolean) {
        val r = starR
        val dy = if (down) r * 0.06f else 0f
        paint.color = 0x44000000; c.drawCircle(p.x, p.y + r * 0.1f, r, paint)
        paint.color = Color.BLACK
        paint.shader = LinearGradient(0f, p.y - r, 0f, p.y + r, if (down) bottom else top, bottom, Shader.TileMode.CLAMP)
        c.drawCircle(p.x, p.y + dy, r, paint)
        paint.shader = null
        // a soft five-pointed star embossed on the cap
        starPath.reset()
        for (i in 0 until 10) {
            val a = Math.PI * 2 * i / 10 - Math.PI / 2
            val rr = if (i % 2 == 0) r * 0.55f else r * 0.26f
            val x = p.x + (Math.cos(a) * rr).toFloat(); val y = p.y + dy + (Math.sin(a) * rr).toFloat()
            if (i == 0) starPath.moveTo(x, y) else starPath.lineTo(x, y)
        }
        starPath.close()
        paint.color = 0x55FFFFFF
        c.drawPath(starPath, paint)
        stroke.color = 0x33000000; stroke.strokeWidth = r * 0.05f
        c.drawPath(starPath, stroke)
    }

    private fun hit(x: Float, y: Float): Int {
        if (hypot(x - yellow.x, y - yellow.y) < starR * 1.3f) return CamToyBits.YELLOW
        if (hypot(x - purple.x, y - purple.y) < starR * 1.3f) return CamToyBits.PURPLE
        if (touchScreen) {
            // a little past the edge still counts, for swipes
            val m = screen.width() * 0.06f
            if (x < screen.left - m || x > screen.right + m || y < screen.top - m || y > screen.bottom + m) return 0
            onPicture?.invoke(((x - screen.left) / screen.width()).coerceIn(0f, 1f), ((y - screen.top) / screen.height()).coerceIn(0f, 1f))
            return CamToyBits.TOUCH
        }
        if (hypot(x - back.x, y - back.y) < backR * 1.8f) return CamToyBits.BACK
        val pad = starR * 0.4f
        if (x > shutter.left - pad && x < shutter.right + pad && y > shutter.top - pad && y < shutter.bottom + pad) return CamToyBits.SHUTTER
        return 0
    }

    private fun update() {
        var m = 0
        for (v in pointers.values) m = m or v
        if (m != touchMask) {
            if (m and touchMask.inv() != 0) performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
            touchMask = m
            onInput?.invoke(m)
            invalidate()
        }
    }

    // ---- the screen at another size (SkinFrame) ----
    override fun pictureArea(): RectF? = screen
    override fun controlAt(x: Float, y: Float): Boolean = yellow.around(x, y, starR * 1.2f) || purple.around(x, y, starR * 1.2f) || back.around(x, y, backR * 1.4f) || shutter.around(x, y, starR * 0.3f) || menuDot.around(x, y, menuR * 1.6f)

    @SuppressLint("ClickableViewAccessibility")
    override fun onTouchEvent(e: MotionEvent): Boolean {
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN, MotionEvent.ACTION_POINTER_DOWN -> {
                val i = e.actionIndex
                val x = e.getX(i); val y = e.getY(i)
                if (e.actionMasked == MotionEvent.ACTION_DOWN && hypot(x - menuDot.x, y - menuDot.y) < menuR * 2.6f) { onMenu?.invoke(); return true }
                pointers[e.getPointerId(i)] = hit(x, y)
                update()
            }
            MotionEvent.ACTION_MOVE -> {
                for (i in 0 until e.pointerCount) {
                    val id = e.getPointerId(i)
                    if (pointers.containsKey(id)) pointers[id] = hit(e.getX(i), e.getY(i))
                }
                update()
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_POINTER_UP -> { pointers.remove(e.getPointerId(e.actionIndex)); update() }
            MotionEvent.ACTION_CANCEL -> { pointers.clear(); update() }
        }
        return true
    }
}
