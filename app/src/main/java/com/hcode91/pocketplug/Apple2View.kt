package com.hcode91.pocketplug

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.*
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.View
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.hypot

/**
 * The Apple //e family: a green-screen style monitor on top of a 5.25" disk drive
 * (tap: disks), the computer itself, from a photo: the beige case with its lid, the vents down both
 * sides and the black badge (blank, it opens the menu), and the taupe keys with small dark
 * legends (RESET at the top right, the two Apple-modifier keys either side of the space bar,
 * labelled OPEN and SOLID, no logo drawn) and a joystick pad in front.
 *
 * Keys report the character the //e keyboard sends (see apple2.h): the view applies
 * SHIFT, CONTROL and CAPS LOCK itself. RESET sends 0x80 only with CONTROL, as on the
 * real machine; OPEN / SOLID send 0x81 / 0x82 while held.
 * The pad sends [setInputs] bits: 0 up, 1 down, 2 left, 3 right, 4 button 0, 5 button 1.
 */
class Apple2View(ctx: Context) : View(ctx), SkinPicture {

    var onKey: ((Int, Boolean) -> Unit)? = null
    var onMenu: (() -> Unit)? = null
    var onDisks: (() -> Unit)? = null
    var onPad: ((Int) -> Unit)? = null
    /** drive light */
    var indicators = 0
        set(v) { if (v != field) { field = v; postInvalidate() } }
    var mediaLabel: String? = null
        set(v) { field = v; postInvalidate() }
    /** pad bits from a real gamepad, shown on the pad */
    var externalMask = 0
        set(v) { if (v != field) { field = v; postInvalidate() } }
    /** frame size from the core */
    var frameW = 560
    var frameH = 384

    companion object {
        const val UP = 1
        const val DOWN = 2
        const val LEFT = 4
        const val RIGHT = 8
        const val BTN0 = 16
        const val BTN1 = 32
        const val RESET = 0x80
        const val OPEN_APPLE = 0x81
        const val SOLID_APPLE = 0x82
        // modifier keys, handled here (never sent)
        private const val SHIFT = -2
        private const val CTRL = -3
        private const val CAPS = -4
    }

    private enum class Kind { CHAR, WIDE, ARROW }

    private class Key(val label: String, val code: Int, val shifted: Int, val kind: Kind, val shiftLabel: String, val units: Float) {
        val rect = RectF()
        var down = false
    }

    private fun k(label: String, code: Int, shifted: Int = code, units: Float = 1f, kind: Kind = Kind.CHAR, shiftLabel: String = "") =
        Key(label, code, shifted, kind, shiftLabel, units)
    private fun c(lower: Char, upper: Char) = k(upper.toString(), lower.code, upper.code, shiftLabel = "")
    private fun s(plain: Char, shift: Char) = k(plain.toString(), plain.code, shift.code, shiftLabel = shift.toString())

    private val w = Kind.WIDE
    private val rows: List<List<Key>> = listOf(
        listOf(k("esc", 0x1b, units = 1f, kind = w), s('1', '!'), s('2', '@'), s('3', '#'), s('4', '$'), s('5', '%'), s('6', '^'),
            s('7', '&'), s('8', '*'), s('9', '('), s('0', ')'), s('-', '_'), s('=', '+'), k("delete", 0x7f, units = 1.5f, kind = w)),
        listOf(k("tab", 0x09, units = 2.5f, kind = w)) + "qwertyuiop".map { c(it, it.uppercaseChar()) } + listOf(s('[', '{'), s(']', '}')),
        listOf(k("control", CTRL, units = 1.75f, kind = w)) + "asdfghjkl".map { c(it, it.uppercaseChar()) } + listOf(s(';', ':'), s('\'', '"'), k("return", 0x0d, units = 1.75f, kind = w)),
        listOf(k("shift", SHIFT, units = 2.25f, kind = w)) + "zxcvbnm".map { c(it, it.uppercaseChar()) } + listOf(s(',', '<'), s('.', '>'), s('/', '?'), k("shift", SHIFT, units = 2.25f, kind = w)),
        listOf(k("caps\nlock", CAPS, units = 1.25f, kind = w), s('`', '~'), k("open", OPEN_APPLE, units = 1.25f, kind = w), k("", 0x20, units = 4.75f, kind = w),
            k("solid", SOLID_APPLE, units = 1.25f, kind = w), s('\\', '|'), k("←", 0x08, units = 1f, kind = Kind.ARROW), k("→", 0x15, units = 1f, kind = Kind.ARROW),
            k("↓", 0x0a, units = 1f, kind = Kind.ARROW), k("↑", 0x0b, units = 1f, kind = Kind.ARROW)),
    )
    private val resetKey = k("reset", RESET, units = 1.3f, kind = w)
    private val keys = rows.flatten() + resetKey

    private var frame = Bitmap.createBitmap(frameW, frameH, Bitmap.Config.ARGB_8888)
    private var framePx = IntArray(frameW * frameH)
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val text = Paint(Paint.ANTI_ALIAS_FLAG).apply { textAlign = Paint.Align.CENTER }
    private val pixelPaint = Paint(Paint.FILTER_BITMAP_FLAG)

    private val monitor = RectF()
    private val screen = RectF()
    private val drive = RectF()
    private val case = RectF()
    private val plate = RectF()
    private val menuPlate = RectF()
    private val dpad = RectF()
    private val btnA = RectF()
    private val btnB = RectF()
    private var unit = 1f

    private val bodyTop = 0xFFDBCDAE.toInt()
    private val bodyBottom = 0xFFC4B28E.toInt()
    private val keyTop = 0xFF9A8C7C.toInt()
    private val keySide = 0xFF5E5346.toInt()
    private val keyInk = 0xFF2A231B.toInt()

    private val pointers = HashMap<Int, Key>()
    private var shiftLatch = false
    private var ctrlLatch = false
    private var caps = true
    private val heldMods = HashSet<Key>()
    private var padId = -1
    private var padDir = 0
    private val btnIds = HashMap<Int, Int>()

    fun updateFrame(px: IntArray) {
        if (px.size < frameW * frameH) return
        System.arraycopy(px, 0, framePx, 0, frameW * frameH)
        postInvalidate()
    }

    fun setFrameSize(fw: Int, fh: Int) {
        if (fw <= 0 || fh <= 0 || (fw == frameW && fh == frameH)) return
        frameW = fw; frameH = fh
        frame = Bitmap.createBitmap(fw, fh, Bitmap.Config.ARGB_8888)
        framePx = IntArray(fw * fh)
    }

    override fun onSizeChanged(vw: Int, vh: Int, ow: Int, oh: Int) {
        val wf = vw.toFloat()
        val mw = wf * 0.92f
        val sw = mw * 0.86f
        val sh = sw * 0.75f
        monitor.set((wf - mw) / 2, vh * 0.01f, (wf + mw) / 2, vh * 0.01f + sh + mw * 0.11f)
        screen.set(wf / 2 - sw / 2, monitor.top + mw * 0.05f, wf / 2 + sw / 2, monitor.top + mw * 0.05f + sh)
        drive.set(monitor.left + mw * 0.12f, monitor.bottom, monitor.right - mw * 0.12f, monitor.bottom + mw * 0.11f)

        val cw = wf * 0.99f
        val mainUnits = rows.maxOf { r -> r.sumOf { it.units.toDouble() }.toFloat() }
        unit = cw * 0.95f / mainUnits
        val kh = unit * 1.15f
        val topH = unit * 2.35f
        val caseH = topH + kh * rows.size + unit * 0.45f
        case.set((wf - cw) / 2, drive.bottom + vh * 0.012f, (wf + cw) / 2, drive.bottom + vh * 0.012f + caseH)
        val left = case.centerX() - unit * mainUnits / 2
        var y = case.top + topH
        for (r in rows) {
            var x = left
            for (key in r) {
                key.rect.set(x + unit * 0.04f, y + kh * 0.05f, x + key.units * unit - unit * 0.04f, y + kh * 0.95f)
                x += key.units * unit
            }
            y += kh
        }
        plate.set(left - unit * 0.12f, case.top + topH - unit * 0.1f, left + mainUnits * unit + unit * 0.12f, y + unit * 0.08f)
        // RESET on its own at the top right, the menu plate at the top left
        val ry = case.top + topH - unit * 0.92f
        resetKey.rect.set(plate.right - unit * 1.3f, ry, plate.right - unit * 0.05f, ry + unit * 0.74f)
        menuPlate.set(plate.left + unit * 0.9f, case.top + unit * 0.72f, plate.left + unit * 3.1f, case.top + unit * 1.3f)

        val below = vh - case.bottom
        val zoneTop = case.bottom + below * 0.06f
        val zoneH = below * 0.88f
        val ds = minOf(zoneH, wf * 0.42f)
        dpad.set(wf * 0.05f, zoneTop + (zoneH - ds) / 2, wf * 0.05f + ds, zoneTop + (zoneH + ds) / 2)
        val bs = minOf(ds * 0.48f, wf * 0.2f)
        btnA.set(wf * 0.95f - bs * 2.15f, dpad.centerY() - bs * 0.2f, wf * 0.95f - bs * 1.15f, dpad.centerY() + bs * 0.8f)
        btnB.set(wf * 0.95f - bs, dpad.centerY() - bs * 0.85f, wf * 0.95f, dpad.centerY() + bs * 0.15f)
    }

    override fun onDraw(cv: Canvas) {
        backdrop(cv, 0xFF1E1C19.toInt())
        drawMonitor(cv)
        drawDrive(cv)
        drawKeyboard(cv)
        drawPad(cv)
    }

    private fun drawMonitor(cv: Canvas) {
        val mw = monitor.width()
        paint.color = 0x66000000
        cv.drawRoundRect(monitor.left + mw * 0.01f, monitor.top + mw * 0.012f, monitor.right + mw * 0.01f, monitor.bottom + mw * 0.012f, mw * 0.03f, mw * 0.03f, paint)
        paint.color = Color.BLACK
        paint.shader = LinearGradient(0f, monitor.top, 0f, monitor.bottom, bodyTop, bodyBottom, Shader.TileMode.CLAMP)
        cv.drawRoundRect(monitor, mw * 0.03f, mw * 0.03f, paint)
        paint.shader = null
        paint.color = 0xFF2C2620.toInt()
        cv.drawRoundRect(screen.left - mw * 0.03f, screen.top - mw * 0.028f, screen.right + mw * 0.03f, screen.bottom + mw * 0.03f, mw * 0.04f, mw * 0.04f, paint)
        paint.color = 0xFF050505.toInt()
        cv.drawRect(screen, paint)
        frame.setPixels(framePx, 0, frameW, 0, 0, frameW, frameH)
        cv.drawBitmap(frame, null, screen, pixelPaint)
        paint.shader = RadialGradient(screen.centerX(), screen.centerY(), screen.width() * 0.75f, 0x00000000, 0x38000000, Shader.TileMode.CLAMP)
        cv.drawRect(screen, paint)
        paint.shader = null
        // power light and two knobs below the tube
        val by = (screen.bottom + mw * 0.03f + monitor.bottom) / 2
        paint.color = 0xFF3CD24A.toInt()
        cv.drawCircle(screen.left + mw * 0.02f, by, mw * 0.007f, paint)
        paint.color = 0xFF8A7E68.toInt()
        cv.drawCircle(screen.right - mw * 0.06f, by, mw * 0.014f, paint)
        cv.drawCircle(screen.right - mw * 0.015f, by, mw * 0.014f, paint)
    }

    private fun drawDrive(cv: Canvas) {
        val d = drive
        val dw = d.width()
        paint.color = Color.BLACK
        paint.shader = LinearGradient(0f, d.top, 0f, d.bottom, bodyTop, bodyBottom, Shader.TileMode.CLAMP)
        cv.drawRect(d, paint)
        paint.shader = null
        // the slot with its door lever, the drive light at the bottom left
        val sy = d.top + d.height() * 0.38f
        paint.color = 0xFF2A2420.toInt()
        cv.drawRoundRect(d.left + dw * 0.14f, sy - d.height() * 0.08f, d.right - dw * 0.08f, sy + d.height() * 0.08f, d.height() * 0.06f, d.height() * 0.06f, paint)
        paint.color = 0xFF9C8E74.toInt()
        cv.drawRoundRect(d.left + dw * 0.46f, sy - d.height() * 0.2f, d.left + dw * 0.56f, sy + d.height() * 0.2f, d.height() * 0.05f, d.height() * 0.05f, paint)
        paint.color = if (indicators != 0) 0xFFFF3B2E.toInt() else 0xFF4A2A22.toInt()
        cv.drawRoundRect(d.left + dw * 0.04f, d.bottom - d.height() * 0.34f, d.left + dw * 0.1f, d.bottom - d.height() * 0.22f, 4f, 4f, paint)
        text.typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
        text.color = 0xFF5A4E3C.toInt(); text.textSize = d.height() * 0.17f
        cv.drawText(mediaLabel ?: "tap: disks", d.centerX(), d.bottom - d.height() * 0.14f, text)
    }

    private fun drawKeyboard(cv: Canvas) {
        val r = unit * 0.3f
        paint.color = 0x77000000
        cv.drawRoundRect(case.left + unit * 0.1f, case.top + unit * 0.15f, case.right + unit * 0.1f, case.bottom + unit * 0.15f, r, r, paint)
        paint.color = Color.BLACK
        paint.shader = LinearGradient(0f, case.top, 0f, case.bottom, bodyTop, bodyBottom, Shader.TileMode.CLAMP)
        cv.drawRoundRect(case, r, r, paint)
        paint.shader = null
        // the lid: its seams, the step down to the keyboard, the vents along both sides
        val step = case.top + unit * 1.42f
        paint.color = 0xFFAB9A78.toInt()
        cv.drawRect(case.left, step, case.right, step + unit * 0.07f, paint)
        for (x in floatArrayOf(plate.left + unit * 0.7f, plate.right - unit * 0.7f)) cv.drawRect(x - unit * 0.02f, case.top, x + unit * 0.02f, step, paint)
        paint.color = 0xFF7E6F54.toInt()
        for (i in 0 until 6) { val y = case.top + unit * (0.18f + i * 0.2f)
            cv.drawRoundRect(case.left + unit * 0.04f, y, plate.left + unit * 0.5f, y + unit * 0.07f, 4f, 4f, paint)
            cv.drawRoundRect(plate.right - unit * 0.5f, y, case.right - unit * 0.04f, y + unit * 0.07f, 4f, 4f, paint) }
        paint.color = 0xFF4A4034.toInt()
        cv.drawRoundRect(plate, unit * 0.08f, unit * 0.08f, paint)
        for (key in keys) drawKey(cv, key)
        // the badge: opens the menu
        paint.color = 0xFF2A2622.toInt()
        cv.drawRoundRect(menuPlate, unit * 0.08f, unit * 0.08f, paint)
        text.color = 0xFFF4EEDF.toInt(); text.textSize = minOf(menuPlate.height() * 0.42f, menuPlate.width() * 0.26f)
        text.typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        cv.drawText("MENU", menuPlate.centerX(), menuPlate.centerY() + text.textSize * 0.36f, text)
        // caps lock light
        paint.color = if (caps) 0xFF3CD24A.toInt() else 0xFF2A3A2A.toInt()
        cv.drawCircle(resetKey.rect.left - unit * 0.4f, resetKey.rect.centerY(), unit * 0.08f, paint)
    }

    private fun isLatched(key: Key) = (key.code == SHIFT && shiftLatch) || (key.code == CTRL && ctrlLatch) || (key.code == CAPS && caps)

    private fun drawKey(cv: Canvas, key: Key) {
        val r = key.rect
        val down = key.down || isLatched(key)
        val rad = unit * 0.1f
        val sink = if (down) r.height() * 0.06f else 0f
        val top = keyTop
        paint.color = keySide
        cv.drawRoundRect(r.left, r.top + sink, r.right, r.bottom, rad, rad, paint)
        paint.color = if (down) 0xFF7C6F60.toInt() else top
        cv.drawRoundRect(r.left + unit * 0.06f, r.top + sink, r.right - unit * 0.06f, r.bottom - r.height() * 0.14f + sink * 0.5f, rad, rad, paint)
        text.color = keyInk
        text.typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
        val cy = (r.top + r.bottom - r.height() * 0.14f) / 2 + sink
        if (key.shiftLabel.isNotEmpty()) {
            text.textSize = unit * 0.26f
            cv.drawText(key.shiftLabel, r.centerX(), cy - unit * 0.06f, text)
            text.textSize = unit * 0.3f
            cv.drawText(key.label, r.centerX(), cy + unit * 0.27f, text)
            return
        }
        val lines = key.label.split('\n')
        if (lines.size > 1) {
            text.textSize = minOf(unit * 0.17f, r.width() * 0.9f / lines.maxOf { it.length } * 1.7f)
            cv.drawText(lines[0], r.centerX(), cy - text.textSize * 0.25f, text)
            cv.drawText(lines[1], r.centerX(), cy + text.textSize * 0.95f, text)
            return
        }
        text.textSize = if (key.label.length == 1) unit * 0.4f else minOf(unit * 0.2f, r.width() * 0.9f / maxOf(1, key.label.length) * 1.6f)
        cv.drawText(key.label, r.centerX(), cy + text.textSize * 0.36f, text)
    }

    private fun drawPad(cv: Canvas) {
        val d = dpad
        val s = d.width()
        val dir = padDir or (externalMask and 0x0f)
        paint.color = 0x77000000
        cv.drawOval(d.left + s * 0.02f, d.top + s * 0.03f, d.right + s * 0.02f, d.bottom + s * 0.03f, paint)
        paint.color = 0xFF2E2A26.toInt()
        cv.drawOval(d, paint)
        // the stick, leaning the way it's pushed
        var dx = 0f; var dy = 0f
        if (dir and LEFT != 0) dx -= 1f
        if (dir and RIGHT != 0) dx += 1f
        if (dir and UP != 0) dy -= 1f
        if (dir and DOWN != 0) dy += 1f
        val cx = d.centerX() + dx * s * 0.2f; val cy = d.centerY() + dy * s * 0.2f
        paint.color = 0xFF141210.toInt()
        cv.drawCircle(d.centerX(), d.centerY(), s * 0.14f, paint)
        paint.color = 0xFF4A443E.toInt()
        cv.drawCircle(cx, cy, s * 0.16f, paint)
        paint.color = 0xFF6A625A.toInt()
        cv.drawCircle(cx - s * 0.03f, cy - s * 0.03f, s * 0.08f, paint)
        drawButton(cv, btnA, "0", BTN0)
        drawButton(cv, btnB, "1", BTN1)
    }

    private fun drawButton(cv: Canvas, b: RectF, label: String, bit: Int) {
        val on = btnIds.values.contains(bit) || externalMask and bit != 0
        paint.color = 0xFF3A0D0A.toInt()
        cv.drawOval(b.left, b.top + b.height() * 0.06f, b.right, b.bottom + b.height() * 0.06f, paint)
        paint.color = if (on) 0xFFA0281E.toInt() else 0xFFD03A2C.toInt()
        cv.drawOval(b.left, b.top + (if (on) b.height() * 0.05f else 0f), b.right, b.bottom + (if (on) b.height() * 0.05f else 0f), paint)
        text.typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        text.color = 0xFFF5E6DA.toInt(); text.textSize = b.width() * 0.3f
        cv.drawText(label, b.centerX(), b.centerY() + text.textSize * 0.36f, text)
    }

    // ---- keyboard ----
    private fun keyAt(x: Float, y: Float): Key? {
        if (!case.contains(x, y)) return null
        for (key in keys) if (key.rect.contains(x, y)) return key
        var best: Key? = null; var bd = unit * unit * 0.2f
        for (key in keys) {
            val ex = maxOf(0f, abs(x - key.rect.centerX()) - key.rect.width() / 2)
            val ey = maxOf(0f, abs(y - key.rect.centerY()) - key.rect.height() / 2)
            val d = ex * ex + ey * ey
            if (d < bd) { bd = d; best = key }
        }
        return best
    }

    private fun shiftDown() = shiftLatch || heldMods.any { it.code == SHIFT }
    private fun ctrlDown() = ctrlLatch || heldMods.any { it.code == CTRL }

    /** the character a key sends with the current SHIFT / CONTROL / CAPS LOCK */
    private fun charFor(key: Key): Int {
        var ch = if (shiftDown()) key.shifted else key.code
        val letter = key.code in 'a'.code..'z'.code
        if (letter && caps) ch = key.shifted
        if (ctrlDown()) {
            if (letter) ch = key.code - 0x60
            else if (key.code in 0x40..0x5f) ch = key.code - 0x40
            else if (key.code == '['.code) ch = 0x1b
        }
        return ch
    }

    private fun press(key: Key) {
        key.down = true
        when (key.code) {
            SHIFT, CTRL -> heldMods.add(key)
            CAPS -> caps = !caps
            RESET -> if (ctrlDown()) { onKey?.invoke(RESET, true); usedMods() }
            OPEN_APPLE, SOLID_APPLE -> onKey?.invoke(key.code, true)
            else -> { onKey?.invoke(charFor(key), true); usedMods() }
        }
        invalidate()
    }

    private var modsUsed = false
    private fun usedMods() {
        modsUsed = true
        shiftLatch = false; ctrlLatch = false
    }

    private fun release(key: Key) {
        key.down = false
        when (key.code) {
            SHIFT, CTRL -> {
                heldMods.remove(key)
                // tapped on its own: stays down for the next key
                if (!modsUsed) { if (key.code == SHIFT) shiftLatch = !shiftLatch else ctrlLatch = !ctrlLatch }
                if (heldMods.isEmpty()) modsUsed = false
            }
            CAPS -> {}
            RESET -> onKey?.invoke(RESET, false)
            OPEN_APPLE, SOLID_APPLE -> onKey?.invoke(key.code, false)
            else -> { onKey?.invoke(charFor(key), false); if (heldMods.isEmpty()) modsUsed = false }
        }
        invalidate()
    }

    // ---- pad ----
    private fun dirFor(x: Float, y: Float): Int {
        val dx = x - dpad.centerX(); val dy = y - dpad.centerY()
        if (hypot(dx, dy) < dpad.width() * 0.1f) return 0
        val a = Math.toDegrees(atan2(dy.toDouble(), dx.toDouble()))
        val sector = (((a + 360 + 22.5) % 360) / 45).toInt()
        return intArrayOf(RIGHT, RIGHT or DOWN, DOWN, DOWN or LEFT, LEFT, LEFT or UP, UP, UP or RIGHT)[sector]
    }

    private fun sendPad() {
        var bits = padDir
        for (b in btnIds.values) bits = bits or b
        onPad?.invoke(bits)
        invalidate()
    }

    private fun buttonAt(x: Float, y: Float): Int {
        val grow = btnA.width() * 0.15f
        if (RectF(btnA).apply { inset(-grow, -grow) }.contains(x, y)) return BTN0
        if (RectF(btnB).apply { inset(-grow, -grow) }.contains(x, y)) return BTN1
        return 0
    }

    // ---- the screen at another size (SkinFrame) ----
    override fun pictureArea(): RectF? = screen
    override fun controlAt(x: Float, y: Float): Boolean = menuPlate.around(x, y, unit * 0.1f) || drive.around(x, y) || dpad.around(x, y, dpad.width() * 0.05f) || btnA.around(x, y, btnA.width() * 0.1f) || btnB.around(x, y, btnB.width() * 0.1f) || keys.any { it.rect.around(x, y, it.rect.height() * 0.1f) }

    @SuppressLint("ClickableViewAccessibility")
    override fun onTouchEvent(e: MotionEvent): Boolean {
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN, MotionEvent.ACTION_POINTER_DOWN -> {
                val i = e.actionIndex
                val id = e.getPointerId(i)
                val x = e.getX(i); val y = e.getY(i)
                if (e.actionMasked == MotionEvent.ACTION_DOWN) {
                    if (RectF(menuPlate).apply { inset(-unit * 0.1f, -unit * 0.1f) }.contains(x, y)) { onMenu?.invoke(); return true }
                    if (drive.contains(x, y) || monitor.contains(x, y) && y > screen.bottom) { onDisks?.invoke(); return true }
                }
                val b = buttonAt(x, y)
                if (b != 0) {
                    performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                    btnIds[id] = b; sendPad(); return true
                }
                if (padId < 0 && RectF(dpad).apply { inset(-dpad.width() * 0.08f, -dpad.width() * 0.08f) }.contains(x, y)) {
                    padId = id
                    padDir = dirFor(x, y); sendPad(); return true
                }
                val key = keyAt(x, y) ?: return true
                performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                pointers[id] = key
                press(key)
            }
            MotionEvent.ACTION_MOVE -> {
                if (padId >= 0) {
                    val i = e.findPointerIndex(padId)
                    if (i >= 0) {
                        val d = dirFor(e.getX(i), e.getY(i))
                        if (d != padDir) { padDir = d; sendPad() }
                    }
                }
                return true
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_POINTER_UP -> {
                val id = e.getPointerId(e.actionIndex)
                if (btnIds.remove(id) != null) { sendPad(); return true }
                if (id == padId) { padId = -1; padDir = 0; sendPad(); return true }
                pointers.remove(id)?.let { release(it) }
            }
            MotionEvent.ACTION_CANCEL -> {
                for (key in pointers.values) release(key)
                pointers.clear()
                btnIds.clear(); padId = -1; padDir = 0; sendPad()
            }
        }
        return true
    }
}
