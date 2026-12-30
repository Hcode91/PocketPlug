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
import kotlin.math.min

/** Input bits of the Classic Max Pocket (the VT1682 core's UIO B pad, vt1682.cpp). */
object CmpBits {
    const val RIGHT = 0x01; const val LEFT = 0x02; const val DOWN = 0x04; const val UP = 0x08
    const val MENU = 0x20; const val B2 = 0x40; const val B1 = 0x80

    fun keyBit(code: Int): Int = when (code) {
        KeyEvent.KEYCODE_DPAD_UP, KeyEvent.KEYCODE_W -> UP
        KeyEvent.KEYCODE_DPAD_DOWN, KeyEvent.KEYCODE_S -> DOWN
        KeyEvent.KEYCODE_DPAD_LEFT, KeyEvent.KEYCODE_A -> LEFT
        KeyEvent.KEYCODE_DPAD_RIGHT, KeyEvent.KEYCODE_D -> RIGHT
        KeyEvent.KEYCODE_BUTTON_A, KeyEvent.KEYCODE_X, KeyEvent.KEYCODE_ENTER, KeyEvent.KEYCODE_SPACE -> B1
        KeyEvent.KEYCODE_BUTTON_B, KeyEvent.KEYCODE_Z -> B2
        KeyEvent.KEYCODE_BUTTON_START, KeyEvent.KEYCODE_BUTTON_SELECT, KeyEvent.KEYCODE_M -> MENU
        else -> 0
    }
}

/**
 * Jungle Soft's Classic Max Pocket, after a photo of the horizontal PCMX11: a navy body with
 * rounded ends, a black screen in the middle and a silver panel either side. The left panel has
 * the round menu key with two speaker slots beside it and a black D-pad below; the right panel
 * has two rectangular black buttons, one above the other (button 1 on top). "Classic Max Pocket"
 * is printed in white italics above the screen.
 *
 * The vertical Mx-10 ([vertical]) wears the same colours with its screen standing upright.
 *
 * The layout follows the view's shape rather than the machine's: on a wide view the panels sit
 * either side of the screen (as the PCMX11 is held), on a tall one the screen goes on top and
 * the controls below it, so either unit fits a phone held either way, a landscape handheld, or
 * one screen of a dual-screen device. The emulator's menu opens from the small "≡" by the
 * speaker slots (the round key is the console's own Menu key, back to its game list).
 */
class ClassicMaxView(ctx: Context, private val fw: Int, private val fh: Int, private val vertical: Boolean) : View(ctx), SkinPicture {

    var onInput: ((Int) -> Unit)? = null
    var onMenu: (() -> Unit)? = null
    var externalMask = 0
        set(v) { field = v; postInvalidate() }

    private val frame = Bitmap.createBitmap(fw, fh, Bitmap.Config.ARGB_8888)
    private val framePx = IntArray(fw * fh)
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    private val text = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
        typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD_ITALIC)
    }
    private val smooth = Paint(Paint.FILTER_BITMAP_FLAG)

    private val body = RectF()
    private val panelA = RectF()     // the D-pad's panel
    private val panelB = RectF()     // the buttons' panel
    private val bezel = RectF()
    private val screen = RectF()
    private val dpad = PointF(); private var dpadR = 0f
    private val btn1 = RectF(); private val btn2 = RectF()
    private val menuKey = PointF(); private var menuR = 0f
    private val slots = PointF()
    private val emuMenu = PointF(); private var emuMenuR = 0f
    private var bodyR = 0f
    private var wide = true
    private val logo = PointF(); private var logoSize = 0f

    private val pointers = HashMap<Int, Int>()
    private var touchMask = 0

    fun updateFrame(px: IntArray) {
        if (px.size < framePx.size) return
        synchronized(framePx) { System.arraycopy(px, 0, framePx, 0, framePx.size) }
        postInvalidate()
    }

    /** the screen's shape: the PCMX11's LCD is 4:3 landscape, the Mx-10's 3:4 upright */
    private val screenAspect get() = if (vertical) 3f / 4f else 4f / 3f

    override fun onSizeChanged(w: Int, h: Int, ow: Int, oh: Int) {
        wide = w >= h
        if (wide) layoutWide(w.toFloat(), h.toFloat()) else layoutTall(w.toFloat(), h.toFloat())
    }

    /** held sideways: panel | screen | panel, as on the PCMX11 photo */
    private fun layoutWide(w: Float, h: Float) {
        val ratio = if (vertical) 1.55f else 1.78f
        var bw = w * 0.98f; var bh = bw / ratio
        if (bh > h * 0.96f) { bh = h * 0.96f; bw = bh * ratio }
        val l = (w - bw) / 2; val t = (h - bh) / 2
        body.set(l, t, l + bw, t + bh)
        bodyR = bh * 0.22f
        // the screen: as tall as the panels allow, its own shape
        val sh = bh * 0.56f; val sw = sh * screenAspect
        val sx = body.centerX(); val sy = t + bh * 0.47f
        screen.set(sx - sw / 2, sy - sh / 2, sx + sw / 2, sy + sh / 2)
        bezel.set(screen.left - bh * 0.012f, screen.top - bh * 0.012f, screen.right + bh * 0.012f, screen.bottom + bh * 0.012f)
        val gap = bh * 0.02f
        panelA.set(l + bw * 0.07f, t + bh * 0.2f, bezel.left - gap, t + bh * 0.77f)
        panelB.set(bezel.right + gap, t + bh * 0.2f, l + bw * 0.93f, t + bh * 0.77f)
        logo.set(body.centerX(), t + bh * 0.135f); logoSize = bh * 0.055f
        placeControls(bh)
    }

    /** held upright: screen on top, the two panels side by side below it */
    private fun layoutTall(w: Float, h: Float) {
        val ratio = if (vertical) 0.6f else 0.66f
        var bw = w * 0.96f; var bh = bw / ratio
        if (bh > h * 0.97f) { bh = h * 0.97f; bw = bh * ratio }
        val l = (w - bw) / 2; val t = (h - bh) / 2
        body.set(l, t, l + bw, t + bh)
        bodyR = bw * 0.14f
        logo.set(body.centerX(), t + bh * 0.06f); logoSize = bw * 0.06f
        var sw = bw * 0.84f; var sh = sw / screenAspect
        if (sh > bh * 0.52f) { sh = bh * 0.52f; sw = sh * screenAspect }
        val sx = body.centerX(); val st = t + bh * 0.09f
        screen.set(sx - sw / 2, st, sx + sw / 2, st + sh)
        bezel.set(screen.left - bw * 0.015f, screen.top - bw * 0.015f, screen.right + bw * 0.015f, screen.bottom + bw * 0.015f)
        val pt = bezel.bottom + bh * 0.035f; val pb = body.bottom - bh * 0.05f
        panelA.set(l + bw * 0.06f, pt, body.centerX() - bw * 0.015f, pb)
        panelB.set(body.centerX() + bw * 0.015f, pt, l + bw * 0.94f, pb)
        placeControls(bw * 0.56f)
    }

    private fun placeControls(unit: Float) {
        // left panel: the menu key and speaker slots along the top, the D-pad in the middle
        menuR = unit * 0.035f
        menuKey.set(panelA.left + panelA.width() * 0.24f, panelA.top + panelA.height() * 0.14f)
        slots.set(panelA.left + panelA.width() * 0.6f, menuKey.y)
        emuMenuR = unit * 0.03f
        emuMenu.set(panelA.right - panelA.width() * 0.12f, menuKey.y)
        dpadR = min(panelA.width() * 0.36f, panelA.height() * 0.3f)
        dpad.set(panelA.centerX(), panelA.top + panelA.height() * 0.58f)
        // right panel: two rectangular buttons, button 1 above button 2
        val bw = min(panelB.width() * 0.4f, dpadR * 1.15f); val bh = bw * 0.62f
        val cx = panelB.centerX()
        val c1 = panelB.top + panelB.height() * 0.42f; val c2 = panelB.top + panelB.height() * 0.66f
        btn1.set(cx - bw / 2, c1 - bh / 2, cx + bw / 2, c1 + bh / 2)
        btn2.set(cx - bw / 2, c2 - bh / 2, cx + bw / 2, c2 + bh / 2)
    }

    override fun onDraw(c: Canvas) {
        backdrop(c, 0xFF101418.toInt())
        val held = touchMask or externalMask
        val u = min(body.width(), body.height())

        // navy body with a soft top light
        paint.color = 0x66000000
        c.drawRoundRect(body.left + u * 0.012f, body.top + u * 0.02f, body.right + u * 0.012f, body.bottom + u * 0.02f, bodyR, bodyR, paint)
        paint.shader = LinearGradient(0f, body.top, 0f, body.bottom,
            intArrayOf(0xFF3A4C7E.toInt(), 0xFF26366A.toInt(), 0xFF1D2A57.toInt()), null, Shader.TileMode.CLAMP)
        c.drawRoundRect(body, bodyR, bodyR, paint)
        paint.shader = null
        stroke.color = 0xFF51639A.toInt(); stroke.strokeWidth = u * 0.005f
        c.drawRoundRect(body, bodyR, bodyR, stroke)

        // the silver panels
        drawPanel(c, panelA, u); drawPanel(c, panelB, u)

        // name above the screen
        text.color = 0xFFF2F3F6.toInt(); text.textSize = logoSize
        val nameW = text.measureText("Classic Max ")
        val small = logoSize * 0.62f
        text.textSize = small
        val pocketW = text.measureText("Pocket")
        val x0 = logo.x - (nameW + pocketW) / 2
        text.textAlign = Paint.Align.LEFT
        text.textSize = logoSize; c.drawText("Classic Max ", x0, logo.y + logoSize * 0.35f, text)
        text.textSize = small; c.drawText("Pocket", x0 + nameW, logo.y + logoSize * 0.55f, text)
        text.textAlign = Paint.Align.CENTER

        // screen
        paint.color = 0xFF0A0B0E.toInt(); c.drawRect(bezel, paint)
        synchronized(framePx) { frame.setPixels(framePx, 0, fw, 0, 0, fw, fh) }
        c.drawBitmap(frame, null, screen, smooth)

        // menu key: a small dark square key with the power ring on it
        val down = held and CmpBits.MENU != 0
        paint.color = if (down) 0xFF2A2C31.toInt() else 0xFF3C3F45.toInt()
        c.drawRoundRect(menuKey.x - menuR * 1.3f, menuKey.y - menuR * 1.1f, menuKey.x + menuR * 1.3f, menuKey.y + menuR * 1.1f, menuR * 0.35f, menuR * 0.35f, paint)
        stroke.color = 0xFFB8BCC4.toInt(); stroke.strokeWidth = menuR * 0.16f
        c.drawArc(menuKey.x - menuR * 0.55f, menuKey.y - menuR * 0.55f, menuKey.x + menuR * 0.55f, menuKey.y + menuR * 0.55f, -60f, 300f, false, stroke)
        c.drawLine(menuKey.x, menuKey.y - menuR * 0.75f, menuKey.x, menuKey.y - menuR * 0.15f, stroke)
        // speaker slots
        stroke.color = 0xFF55585F.toInt(); stroke.strokeWidth = menuR * 0.32f; stroke.strokeCap = Paint.Cap.ROUND
        val sl = menuR * 1.6f
        c.drawLine(slots.x - sl, slots.y - menuR * 0.5f, slots.x + sl, slots.y - menuR * 0.5f, stroke)
        c.drawLine(slots.x - sl, slots.y + menuR * 0.6f, slots.x + sl, slots.y + menuR * 0.6f, stroke)
        stroke.strokeCap = Paint.Cap.BUTT
        // the emulator's menu
        paint.color = 0x33000000; c.drawCircle(emuMenu.x, emuMenu.y, emuMenuR * 1.3f, paint)
        text.color = 0xAA2A2D33.toInt(); text.textSize = emuMenuR * 1.9f
        c.drawText("≡", emuMenu.x, emuMenu.y + emuMenuR * 0.65f, text)

        drawDpad(c, held)
        drawButton(c, btn1, held and CmpBits.B1 != 0)
        drawButton(c, btn2, held and CmpBits.B2 != 0)
    }

    private fun drawPanel(c: Canvas, r: RectF, u: Float) {
        val rad = u * 0.035f
        paint.shader = LinearGradient(r.left, r.top, r.right, r.bottom,
            intArrayOf(0xFFE3E5E9.toInt(), 0xFFC9CCD2.toInt(), 0xFFB3B7BE.toInt()), null, Shader.TileMode.CLAMP)
        c.drawRoundRect(r, rad, rad, paint)
        paint.shader = null
        stroke.color = 0xFF9EA2AA.toInt(); stroke.strokeWidth = u * 0.004f
        c.drawRoundRect(r, rad, rad, stroke)
    }

    private fun drawDpad(c: Canvas, held: Int) {
        val r = dpadR
        // the round silver well
        paint.shader = RadialGradient(dpad.x, dpad.y, r * 1.12f, 0xFFB6B9C0.toInt(), 0xFFD6D8DD.toInt(), Shader.TileMode.CLAMP)
        c.drawCircle(dpad.x, dpad.y, r * 1.12f, paint)
        paint.shader = null
        stroke.color = 0xFFA2A6AE.toInt(); stroke.strokeWidth = r * 0.03f
        c.drawCircle(dpad.x, dpad.y, r * 1.12f, stroke)
        var ox = 0f; var oy = 0f
        if (held and CmpBits.LEFT != 0) ox -= 1f
        if (held and CmpBits.RIGHT != 0) ox += 1f
        if (held and CmpBits.UP != 0) oy -= 1f
        if (held and CmpBits.DOWN != 0) oy += 1f
        val cx = dpad.x + ox * r * 0.04f; val cy = dpad.y + oy * r * 0.04f
        val arm = r * 0.36f
        val p = Path().apply {
            addRoundRect(cx - arm, cy - r, cx + arm, cy + r, arm * 0.4f, arm * 0.4f, Path.Direction.CW)
            addRoundRect(cx - r, cy - arm, cx + r, cy + arm, arm * 0.4f, arm * 0.4f, Path.Direction.CW)
        }
        p.fillType = Path.FillType.WINDING
        paint.color = 0x55000000
        c.save(); c.translate(r * 0.03f, r * 0.05f); c.drawPath(p, paint); c.restore()
        paint.shader = LinearGradient(cx - r, cy - r, cx + r, cy + r, 0xFF3A3D44.toInt(), 0xFF0C0D10.toInt(), Shader.TileMode.CLAMP)
        c.drawPath(p, paint)
        paint.shader = null
        // the glossy centre
        paint.shader = RadialGradient(cx - arm * 0.3f, cy - arm * 0.4f, arm * 1.3f, 0xFF6A6E77.toInt(), 0xFF15171B.toInt(), Shader.TileMode.CLAMP)
        c.drawCircle(cx, cy, arm * 0.85f, paint)
        paint.shader = null
        paint.color = 0x66FFFFFF
        c.drawCircle(cx - arm * 0.3f, cy - arm * 0.35f, arm * 0.16f, paint)
    }

    private fun drawButton(c: Canvas, r: RectF, down: Boolean) {
        val rad = r.height() * 0.18f
        // silver frame
        paint.color = 0xFF8F939B.toInt()
        c.drawRoundRect(r.left - r.height() * 0.1f, r.top - r.height() * 0.1f, r.right + r.height() * 0.1f, r.bottom + r.height() * 0.1f, rad * 1.4f, rad * 1.4f, paint)
        val dy = if (down) r.height() * 0.05f else 0f
        paint.shader = LinearGradient(0f, r.top, 0f, r.bottom,
            if (down) 0xFF26282D.toInt() else 0xFF4A4E56.toInt(), 0xFF0E0F12.toInt(), Shader.TileMode.CLAMP)
        c.drawRoundRect(r.left, r.top + dy, r.right, r.bottom + dy, rad, rad, paint)
        paint.shader = null
        paint.color = if (down) 0x22FFFFFF else 0x44FFFFFF
        c.drawRoundRect(r.left + r.width() * 0.08f, r.top + dy + r.height() * 0.1f, r.right - r.width() * 0.08f, r.top + dy + r.height() * 0.32f, rad * 0.5f, rad * 0.5f, paint)
    }

    private fun hit(x: Float, y: Float): Int {
        val dx = x - dpad.x; val dy = y - dpad.y
        val d = hypot(dx, dy)
        if (d < dpadR * 1.45f) {
            if (d < dpadR * 0.18f) return 0
            var b = 0
            // eight-way: a diagonal when the touch is near 45 degrees
            val ax = abs(dx); val ay = abs(dy)
            if (ax > ay * 0.45f) b = b or (if (dx > 0) CmpBits.RIGHT else CmpBits.LEFT)
            if (ay > ax * 0.45f) b = b or (if (dy > 0) CmpBits.DOWN else CmpBits.UP)
            return b
        }
        val pad = btn1.height() * 0.35f
        if (x > btn1.left - pad && x < btn1.right + pad && y > btn1.top - pad && y < (btn1.bottom + btn2.top) / 2) return CmpBits.B1
        if (x > btn2.left - pad && x < btn2.right + pad && y >= (btn1.bottom + btn2.top) / 2 && y < btn2.bottom + pad) return CmpBits.B2
        if (hypot(x - menuKey.x, y - menuKey.y) < menuR * 2.2f) return CmpBits.MENU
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
    override fun controlAt(x: Float, y: Float): Boolean = dpad.around(x, y, dpadR * 1.2f) || hit(x, y) != 0 || emuMenu.around(x, y, emuMenuR * 1.8f)

    @SuppressLint("ClickableViewAccessibility")
    override fun onTouchEvent(e: MotionEvent): Boolean {
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN, MotionEvent.ACTION_POINTER_DOWN -> {
                val i = e.actionIndex
                val x = e.getX(i); val y = e.getY(i)
                if (e.actionMasked == MotionEvent.ACTION_DOWN && hypot(x - emuMenu.x, y - emuMenu.y) < emuMenuR * 2.4f) { onMenu?.invoke(); return true }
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
