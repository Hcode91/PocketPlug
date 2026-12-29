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
 * [touchScreen]: the older pink one, worked by touching its picture; it has a round HOME button and a lock with a toy key.
 */
class CameraToyView(ctx: Context, private val touchScreen: Boolean = false) : View(ctx) {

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
        }
        bezel.set(screen.left - starR * 0.18f, screen.top - starR * 0.18f, screen.right + starR * 0.18f, screen.bottom + starR * 0.18f)
        menuR = starR * 0.3f
        menuDot.set(if (wf > hf * 1.15f) body.right - bodyR * 0.75f else body.left + bodyR * 0.75f, body.bottom - bodyR * 0.75f)
    }

    override fun onDraw(c: Canvas) {
        c.drawColor(0xFF1B1626.toInt())
        val held = touchMask or externalMask
        val u = min(body.width(), body.height())

        // shutter on the top edge
        val sDown = held and CamToyBits.SHUTTER != 0
        if (!touchScreen) paint.color = if (sDown) 0xFFD9C3F7.toInt() else 0xFFEFE3FF.toInt()
        if (!touchScreen) c.drawRoundRect(shutter.left, shutter.top + (if (sDown) u * 0.015f else 0f), shutter.right, shutter.bottom + u * 0.04f, u * 0.03f, u * 0.03f, paint)

        // body
        paint.color = 0x55000000
        c.drawRoundRect(body.left + u * 0.012f, body.top + u * 0.02f, body.right + u * 0.012f, body.bottom + u * 0.02f, bodyR, bodyR, paint)
        paint.color = Color.BLACK
        paint.shader = LinearGradient(0f, body.top, 0f, body.bottom, if (touchScreen) 0xFFFFC4DC.toInt() else 0xFFC9B2F5.toInt(), if (touchScreen) 0xFFF088B4.toInt() else 0xFF9F84DE.toInt(), Shader.TileMode.CLAMP)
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

    /** the lock with the toy key in it: hold it and the key turns */
    private fun drawLock(c: Canvas, p: PointF, down: Boolean) {
        val r = starR
        paint.color = 0x44000000; c.drawCircle(p.x, p.y + r * 0.1f, r, paint)
        paint.color = 0xFFFFF2F8.toInt(); c.drawCircle(p.x, p.y, r, paint); paint.color = 0xFFF4C84C.toInt(); c.drawCircle(p.x, p.y, r * 0.82f, paint)
        c.save(); c.rotate(if (down) 90f else 0f, p.x, p.y)
        paint.color = 0xFF8A3A64.toInt(); c.drawRoundRect(p.x - r * 0.09f, p.y - r * 0.1f, p.x + r * 0.09f, p.y + r * 0.62f, r * 0.05f, r * 0.05f, paint)
        c.drawRect(p.x, p.y + r * 0.34f, p.x + r * 0.26f, p.y + r * 0.44f, paint); c.drawRect(p.x, p.y + r * 0.5f, p.x + r * 0.2f, p.y + r * 0.6f, paint)
        // a heart for the key's bow
        starPath.reset(); starPath.moveTo(p.x, p.y + r * 0.04f)
        starPath.cubicTo(p.x - r * 0.62f, p.y - r * 0.34f, p.x - r * 0.26f, p.y - r * 0.72f, p.x, p.y - r * 0.42f)
        starPath.cubicTo(p.x + r * 0.26f, p.y - r * 0.72f, p.x + r * 0.62f, p.y - r * 0.34f, p.x, p.y + r * 0.04f); starPath.close(); c.drawPath(starPath, paint)
        c.restore()
        text.color = 0xFF8A3A64.toInt(); text.textSize = r * 0.32f; c.drawText("TURN THE KEY", p.x, p.y + r * 1.42f, text)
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
