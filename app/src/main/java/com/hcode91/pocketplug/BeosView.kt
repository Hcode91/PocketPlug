package com.hcode91.pocketplug

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.*
import android.view.HapticFeedbackConstants
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.View
import kotlin.math.hypot

/**
 * A late-1990s beige PC (no maker's name or logo): its monitor, the front of its case (the MENU key, the floppy slot, the CD tray,
 * the two mouse buttons) and a 104-key keyboard without the number block.
 *
 * It lays itself out for the room it has. Upright: monitor, case, keyboard. Sideways, or on the wide screen of a dual-screen handheld:
 * the picture as big as it goes with the keys at its sides, and the keyboard under it when it's asked for.
 *
 * The picture is a touch screen: the pointer goes where the finger is. A tap clicks, a second tap double-clicks, moving drags,
 * holding still (or a two-finger tap) is the right button. As a [trackpad] the finger pushes the pointer instead, for games
 * that hide it. SHIFT, CTRL, ALT and the Windows key stay down for the next key when tapped on their own.
 */
@SuppressLint("ViewConstructor")
class BeosView(ctx: Context) : View(ctx), ResizableScreen {

    override var placeOf: ((wide: Boolean) -> RectF?)? = null
    override val host: View get() = this
    override fun pictureNow(): RectF { fit(); return RectF(shown) }
    override fun placeChanged() { place(width, height); invalidate() }
    /** the picture is where the player put it; the keys lie over it */
    private var custom = false

    /** PC set 1 scan codes, extended keys + 0x80 */
    var onKey: ((Int, Boolean) -> Unit)? = null
    var onButtons: ((Int) -> Unit)? = null
    var onMenu: (() -> Unit)? = null
    var onFiles: (() -> Unit)? = null
    /** the pointer's new place, 0..1 across and down the picture */
    var onPoint: ((Float, Float) -> Unit)? = null
    /** a push of the mouse, in the PC's pixels */
    var onMouseMove: ((Float, Float) -> Unit)? = null
    var onKeysShown: ((Boolean) -> Unit)? = null
    /** bit 0 floppy, 1 hard disk, 2 CD */
    var indicators = 0
        set(v) { if (v != field) { field = v; postInvalidate() } }
    var discIn = false
        set(v) { field = v; postInvalidate() }
    var trackpad = false
    /** sideways: the keyboard under the picture */
    var keysShown = false
        set(v) { field = v; place(width, height); postInvalidate() }

    companion object {
        const val W = 1024
        const val H = 768
        const val LEFT = 0x10000
        const val RIGHT = 0x40000
        private const val SHIFT = 0x2a
        private const val CTRL = 0x1d
        private const val ALT = 0x38
        private const val WIN = 0xdb

        /** A real keyboard: Android key -> scan code, or -1 */
        fun physicalCode(code: Int): Int = when (code) {
            KeyEvent.KEYCODE_ESCAPE -> 0x01
            in KeyEvent.KEYCODE_1..KeyEvent.KEYCODE_9 -> 0x02 + (code - KeyEvent.KEYCODE_1); KeyEvent.KEYCODE_0 -> 0x0b
            KeyEvent.KEYCODE_MINUS -> 0x0c; KeyEvent.KEYCODE_EQUALS -> 0x0d; KeyEvent.KEYCODE_DEL -> 0x0e; KeyEvent.KEYCODE_TAB -> 0x0f
            KeyEvent.KEYCODE_Q -> 0x10; KeyEvent.KEYCODE_W -> 0x11; KeyEvent.KEYCODE_E -> 0x12; KeyEvent.KEYCODE_R -> 0x13; KeyEvent.KEYCODE_T -> 0x14
            KeyEvent.KEYCODE_Y -> 0x15; KeyEvent.KEYCODE_U -> 0x16; KeyEvent.KEYCODE_I -> 0x17; KeyEvent.KEYCODE_O -> 0x18; KeyEvent.KEYCODE_P -> 0x19
            KeyEvent.KEYCODE_LEFT_BRACKET -> 0x1a; KeyEvent.KEYCODE_RIGHT_BRACKET -> 0x1b; KeyEvent.KEYCODE_ENTER -> 0x1c
            KeyEvent.KEYCODE_CTRL_LEFT -> CTRL; KeyEvent.KEYCODE_CTRL_RIGHT -> 0x9d
            KeyEvent.KEYCODE_A -> 0x1e; KeyEvent.KEYCODE_S -> 0x1f; KeyEvent.KEYCODE_D -> 0x20; KeyEvent.KEYCODE_F -> 0x21; KeyEvent.KEYCODE_G -> 0x22
            KeyEvent.KEYCODE_H -> 0x23; KeyEvent.KEYCODE_J -> 0x24; KeyEvent.KEYCODE_K -> 0x25; KeyEvent.KEYCODE_L -> 0x26
            KeyEvent.KEYCODE_SEMICOLON -> 0x27; KeyEvent.KEYCODE_APOSTROPHE -> 0x28; KeyEvent.KEYCODE_GRAVE -> 0x29
            KeyEvent.KEYCODE_SHIFT_LEFT -> SHIFT; KeyEvent.KEYCODE_SHIFT_RIGHT -> 0x36; KeyEvent.KEYCODE_BACKSLASH -> 0x2b
            KeyEvent.KEYCODE_Z -> 0x2c; KeyEvent.KEYCODE_X -> 0x2d; KeyEvent.KEYCODE_C -> 0x2e; KeyEvent.KEYCODE_V -> 0x2f; KeyEvent.KEYCODE_B -> 0x30
            KeyEvent.KEYCODE_N -> 0x31; KeyEvent.KEYCODE_M -> 0x32; KeyEvent.KEYCODE_COMMA -> 0x33; KeyEvent.KEYCODE_PERIOD -> 0x34; KeyEvent.KEYCODE_SLASH -> 0x35
            KeyEvent.KEYCODE_ALT_LEFT -> ALT; KeyEvent.KEYCODE_ALT_RIGHT -> 0xb8; KeyEvent.KEYCODE_SPACE -> 0x39; KeyEvent.KEYCODE_CAPS_LOCK -> 0x3a
            in KeyEvent.KEYCODE_F1..KeyEvent.KEYCODE_F10 -> 0x3b + (code - KeyEvent.KEYCODE_F1); KeyEvent.KEYCODE_F11 -> 0x57; KeyEvent.KEYCODE_F12 -> 0x58
            KeyEvent.KEYCODE_NUM_LOCK -> 0x45; KeyEvent.KEYCODE_SCROLL_LOCK -> 0x46
            KeyEvent.KEYCODE_NUMPAD_7 -> 0x47; KeyEvent.KEYCODE_NUMPAD_8 -> 0x48; KeyEvent.KEYCODE_NUMPAD_9 -> 0x49; KeyEvent.KEYCODE_NUMPAD_SUBTRACT -> 0x4a
            KeyEvent.KEYCODE_NUMPAD_4 -> 0x4b; KeyEvent.KEYCODE_NUMPAD_5 -> 0x4c; KeyEvent.KEYCODE_NUMPAD_6 -> 0x4d; KeyEvent.KEYCODE_NUMPAD_ADD -> 0x4e
            KeyEvent.KEYCODE_NUMPAD_1 -> 0x4f; KeyEvent.KEYCODE_NUMPAD_2 -> 0x50; KeyEvent.KEYCODE_NUMPAD_3 -> 0x51; KeyEvent.KEYCODE_NUMPAD_0 -> 0x52
            KeyEvent.KEYCODE_NUMPAD_DOT -> 0x53; KeyEvent.KEYCODE_NUMPAD_MULTIPLY -> 0x37; KeyEvent.KEYCODE_NUMPAD_DIVIDE -> 0xb5; KeyEvent.KEYCODE_NUMPAD_ENTER -> 0x9c
            KeyEvent.KEYCODE_MOVE_HOME -> 0xc7; KeyEvent.KEYCODE_DPAD_UP -> 0xc8; KeyEvent.KEYCODE_PAGE_UP -> 0xc9; KeyEvent.KEYCODE_DPAD_LEFT -> 0xcb
            KeyEvent.KEYCODE_DPAD_RIGHT -> 0xcd; KeyEvent.KEYCODE_MOVE_END -> 0xcf; KeyEvent.KEYCODE_DPAD_DOWN -> 0xd0; KeyEvent.KEYCODE_PAGE_DOWN -> 0xd1
            KeyEvent.KEYCODE_INSERT -> 0xd2; KeyEvent.KEYCODE_FORWARD_DEL -> 0xd3; KeyEvent.KEYCODE_META_LEFT -> WIN; KeyEvent.KEYCODE_META_RIGHT -> 0xdc
            // a gamepad: enough to play with
            KeyEvent.KEYCODE_BUTTON_A -> 0x39; KeyEvent.KEYCODE_BUTTON_B -> 0x1d; KeyEvent.KEYCODE_BUTTON_X -> 0x38; KeyEvent.KEYCODE_BUTTON_Y -> SHIFT
            KeyEvent.KEYCODE_BUTTON_START -> 0x1c; KeyEvent.KEYCODE_BUTTON_SELECT -> 0x01
            else -> -1
        }
    }

    private class K(val label: String, val code: Int, val units: Float = 1f, val top: String = "", val dark: Boolean = false) {
        val rect = RectF(); var down = false
    }

    private val rows: List<List<K>> = listOf(
        listOf(K("ESC", 0x01, dark = true)) + (1..10).map { K("F$it", 0x3a + it, dark = true) } +
            listOf(K("F11", 0x57, dark = true), K("F12", 0x58, dark = true), K("INS", 0xd2, dark = true), K("DEL", 0xd3, dark = true)),
        listOf(K("`", 0x29, top = "~"), K("1", 0x02, top = "!"), K("2", 0x03, top = "@"), K("3", 0x04, top = "#"), K("4", 0x05, top = "$"),
            K("5", 0x06, top = "%"), K("6", 0x07, top = "^"), K("7", 0x08, top = "&"), K("8", 0x09, top = "*"), K("9", 0x0a, top = "("),
            K("0", 0x0b, top = ")"), K("-", 0x0c, top = "_"), K("=", 0x0d, top = "+"), K("BACK", 0x0e, 2f, dark = true)),
        listOf(K("TAB", 0x0f, 1.5f, dark = true), K("Q", 0x10), K("W", 0x11), K("E", 0x12), K("R", 0x13), K("T", 0x14), K("Y", 0x15), K("U", 0x16),
            K("I", 0x17), K("O", 0x18), K("P", 0x19), K("[", 0x1a, top = "{"), K("]", 0x1b, top = "}"), K("\\", 0x2b, 1.5f, top = "|")),
        listOf(K("CAPS", 0x3a, 1.75f, dark = true), K("A", 0x1e), K("S", 0x1f), K("D", 0x20), K("F", 0x21), K("G", 0x22), K("H", 0x23), K("J", 0x24),
            K("K", 0x25), K("L", 0x26), K(";", 0x27, top = ":"), K("'", 0x28, top = "\""), K("ENTER", 0x1c, 2.25f, dark = true)),
        listOf(K("SHIFT", SHIFT, 2.1f, dark = true), K("Z", 0x2c), K("X", 0x2d), K("C", 0x2e), K("V", 0x2f), K("B", 0x30), K("N", 0x31), K("M", 0x32),
            K(",", 0x33, top = "<"), K(".", 0x34, top = ">"), K("/", 0x35, top = "?"), K("PGUP", 0xc9, 1f, dark = true), K("↑", 0xc8, dark = true), K("PGDN", 0xd1, 1f, dark = true)),
        listOf(K("CTRL", CTRL, 1.4f, dark = true), K("WIN", WIN, 1.2f, dark = true), K("ALT", ALT, 1.4f, dark = true), K("", 0x39, 5.4f),
            K("HOME", 0xc7, 1.15f, dark = true), K("END", 0xcf, 1.15f, dark = true), K("←", 0xcb, dark = true), K("↓", 0xd0, dark = true), K("→", 0xcd, dark = true)),
    )
    private val all = rows.flatten()
    private val latched = HashSet<Int>()
    private val usedWhileHeld = HashSet<K>()
    private fun isLatch(code: Int) = code == SHIFT || code == CTRL || code == ALT || code == WIN

    private fun c(v: Long) = v.toInt()
    private val caseLight = c(0xFFE4DFCF)
    private val caseMid = c(0xFFD3CCB8)
    private val caseShade = c(0xFFB3AB96)
    private val desk = c(0xFF23252B)
    private val keyLight = c(0xFFEFEBDD)
    private val keyDark = c(0xFFC9C3B2)
    private val ink = c(0xFF2B2A27)

    private val frame = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888)
    private val framePx = IntArray(W * H)
    private var fw = 640; private var fh = 480
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val text = Paint(Paint.ANTI_ALIAS_FLAG).apply { textAlign = Paint.Align.CENTER; typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD) }
    private val pixelPaint = Paint(Paint.FILTER_BITMAP_FLAG)
    private val src = Rect()

    private var wide = false
    private var boardOn = true
    private val monitor = RectF(); private val screen = RectF(); private val case = RectF()
    private val menuKey = RectF(); private val filesKey = RectF(); private val keysKey = RectF()
    private val slot = RectF(); private val tray = RectF()
    private val mouseKeys = Array(2) { RectF() }
    private val board = RectF()
    private var u = 1f

    // a finger on the picture
    private var fingerId = -1; private var sx = 0f; private var sy = 0f; private var mx = 0f; private var my = 0f
    private var moved = false; private var dragging = false; private var second = false; private var held = false; private var downAt = 0L
    private val pointers = HashMap<Int, K>()
    private val buttonIds = HashMap<Int, Int>()
    private var clicks = 0
    private var sent = 0
    private val hold = Runnable {
        if (fingerId >= 0 && !moved && !second) { held = true; performHapticFeedback(HapticFeedbackConstants.LONG_PRESS); click(RIGHT) }
    }

    /** the PC's picture: [w] x [h] of the frame are in use */
    fun updateFrame(px: IntArray, w: Int, h: Int) {
        if (px.size < W * H || w < 16 || h < 16 || w > W || h > H) return
        synchronized(framePx) { for (y in 0 until h) System.arraycopy(px, y * W, framePx, y * W, w); fw = w; fh = h }
        postInvalidate()
    }

    override fun onSizeChanged(vw: Int, vh: Int, ow: Int, oh: Int) = place(vw, vh)

    private fun place(vw: Int, vh: Int) {
        if (vw <= 0 || vh <= 0) return
        val w = vw.toFloat(); val h = vh.toFloat()
        releaseAll()
        wide = w > h * 1.15f
        if (wide) placeWide(w, h) else placeTall(w, h)
        val f = placeOf?.invoke(w > h)
        custom = f != null
        if (f != null) { screen.set(placed(f, w, h)); monitor.set(screen); monitor.inset(-minOf(w, h) * 0.012f, -minOf(w, h) * 0.012f) }
    }

    private fun placeTall(w: Float, h: Float) {
        boardOn = true
        val mw = minOf(w * 0.99f, h * 0.55f / 0.8f)
        val sw = mw * 0.955f; val sh = sw * 0.75f
        val gap = w * 0.012f
        val ch = minOf(w * 0.15f, h * 0.085f)
        val kh = minOf(w * 0.62f, h - (sh + mw * 0.06f) - ch - gap * 4)
        // what's over goes above the monitor and below the keyboard
        val spare = maxOf(0f, h - (sh + mw * 0.06f) - ch - kh - gap * 4)
        val top = gap + spare * 0.35f
        monitor.set((w - mw) / 2, top, (w + mw) / 2, top + sh + mw * 0.06f)
        screen.set((w - sw) / 2, top + mw * 0.022f, (w + sw) / 2, top + mw * 0.022f + sh)
        case.set(w * 0.006f, monitor.bottom + gap, w * 0.994f, monitor.bottom + gap + ch)
        val a = case.top + ch * 0.15f; val b = case.bottom - ch * 0.15f; val cw = case.width()
        menuKey.set(case.left + cw * 0.015f, a, case.left + cw * 0.165f, b)
        filesKey.set(case.left + cw * 0.18f, a, case.left + cw * 0.33f, b)
        keysKey.setEmpty()
        slot.set(case.left + cw * 0.35f, a, case.left + cw * 0.53f, b)
        tray.set(case.left + cw * 0.545f, a, case.left + cw * 0.765f, b)
        mouseKeys[0].set(case.left + cw * 0.785f, a, case.left + cw * 0.88f, b)
        mouseKeys[1].set(case.left + cw * 0.89f, a, case.right - cw * 0.015f, b)
        placeBoard(w * 0.006f, case.bottom + gap, w * 0.988f, kh)
    }

    private fun placeWide(w: Float, h: Float) {
        boardOn = keysShown
        case.setEmpty(); slot.setEmpty(); tray.setEmpty()
        val m = h * 0.012f
        val ph = if (boardOn) h * 0.56f else h
        val side = w * 0.095f
        var sh = ph - m * 2; var sw = sh / 0.75f
        if (sw > w - side * 2) { sw = w - side * 2; sh = sw * 0.75f }
        screen.set((w - sw) / 2, (ph - sh) / 2, (w + sw) / 2, (ph + sh) / 2)
        monitor.set(screen); monitor.inset(-m, -m)
        val kw = minOf(side * 0.86f, (w - sw) / 2 * 0.9f)
        val kh = minOf(ph * 0.17f, kw * 0.9f)
        val lx = (screen.left - m) / 2; val rx = w - lx
        fun at(r: RectF, cx: Float, cy: Float, k: Float = 1f) = r.set(cx - kw / 2, cy - kh * k / 2, cx + kw / 2, cy + kh * k / 2)
        at(menuKey, lx, ph * 0.14f); at(filesKey, lx, ph * 0.36f); at(keysKey, lx, ph * 0.58f)
        at(mouseKeys[0], rx, ph * 0.42f, 1.5f); at(mouseKeys[1], rx, ph * 0.76f, 1.5f)
        if (boardOn) placeBoard(w * 0.06f, ph + m, w * 0.88f, h - ph - m * 2) else board.setEmpty()
    }

    private fun placeBoard(x: Float, y: Float, w: Float, h: Float) {
        board.set(x, y, x + w, y + h)
        val full = rows.maxOf { r -> r.sumOf { it.units.toDouble() }.toFloat() }
        u = w * 0.98f / full
        val kh = h * 0.965f / (rows.size - 0.2f)
        var ky = y + h * 0.018f
        for ((ri, r) in rows.withIndex()) {
            val rh = if (ri == 0) kh * 0.8f else kh
            val s = full / r.sumOf { it.units.toDouble() }.toFloat()
            var kx = x + w * 0.01f
            for (k in r) {
                val kw = k.units * u * s
                k.rect.set(kx + u * 0.04f, ky + rh * 0.04f, kx + kw - u * 0.04f, ky + rh * 0.96f)
                kx += kw
            }
            ky += rh
        }
    }

    override fun onDraw(canvas: Canvas) {
        canvas.drawColor(desk)
        val m = minOf(width, height).toFloat()
        shade(canvas, monitor, m * 0.02f, caseLight, caseMid)
        paint.color = c(0xFF101113)
        canvas.drawRoundRect(RectF(screen).apply { inset(-m * 0.008f, -m * 0.008f) }, m * 0.012f, m * 0.012f, paint)
        synchronized(framePx) { frame.setPixels(framePx, 0, W, 0, 0, fw, fh); src.set(0, 0, fw, fh) }
        fit()
        canvas.drawBitmap(frame, src, shown, pixelPaint)
        if (!wide && !custom) {
            // the monitor's light
            paint.color = c(0xFF5BD46A)
            canvas.drawCircle(monitor.right - monitor.width() * 0.05f, (screen.bottom + monitor.bottom) / 2 + m * 0.004f, m * 0.005f, paint)
        }
        // keys over the picture let it through
        val layer = if (custom && RectF.intersects(screen, case)) canvas.saveLayerAlpha(case, 150) else -1
        if (!case.isEmpty) {
            shade(canvas, case, m * 0.012f, caseLight, caseShade)
            // floppy drive: slot, button and light
            paint.color = caseMid; canvas.drawRoundRect(slot, m * 0.008f, m * 0.008f, paint)
            paint.color = c(0xFF1C1D1F)
            canvas.drawRoundRect(RectF(slot.left + slot.width() * 0.07f, slot.top + slot.height() * 0.3f, slot.right - slot.width() * 0.07f, slot.top + slot.height() * 0.44f), m * 0.004f, m * 0.004f, paint)
            paint.color = caseShade
            canvas.drawRoundRect(RectF(slot.right - slot.width() * 0.3f, slot.top + slot.height() * 0.6f, slot.right - slot.width() * 0.1f, slot.top + slot.height() * 0.82f), m * 0.003f, m * 0.003f, paint)
            light(canvas, slot.left + slot.width() * 0.16f, slot.top + slot.height() * 0.71f, indicators and 1 != 0, 0xFF6BE07A, m)
            // CD drive: tray, button and light
            paint.color = keyLight; canvas.drawRoundRect(tray, m * 0.008f, m * 0.008f, paint)
            paint.color = caseShade; paint.style = Paint.Style.STROKE; paint.strokeWidth = m * 0.003f
            canvas.drawRoundRect(RectF(tray.left + tray.width() * 0.05f, tray.top + tray.height() * 0.14f, tray.right - tray.width() * 0.05f, tray.top + tray.height() * 0.58f), m * 0.004f, m * 0.004f, paint)
            paint.style = Paint.Style.FILL
            text.color = if (discIn) ink else c(0xFF9A937F); text.textSize = tray.height() * 0.28f
            canvas.drawText(if (discIn) "DISC" else "CD", tray.centerX(), tray.top + tray.height() * 0.46f, text)
            paint.color = caseShade
            canvas.drawRoundRect(RectF(tray.right - tray.width() * 0.25f, tray.top + tray.height() * 0.7f, tray.right - tray.width() * 0.08f, tray.top + tray.height() * 0.86f), m * 0.003f, m * 0.003f, paint)
            light(canvas, tray.left + tray.width() * 0.12f, tray.top + tray.height() * 0.78f, indicators and 4 != 0, 0xFF6BE07A, m)
            light(canvas, tray.left + tray.width() * 0.26f, tray.top + tray.height() * 0.78f, indicators and 2 != 0, 0xFFFFB03A, m)
        } else {
            light(canvas, menuKey.left + m * 0.012f, menuKey.top - m * 0.018f, indicators and 1 != 0, 0xFF6BE07A, m)
            light(canvas, menuKey.left + m * 0.036f, menuKey.top - m * 0.018f, indicators and 2 != 0, 0xFFFFB03A, m)
            light(canvas, menuKey.left + m * 0.060f, menuKey.top - m * 0.018f, indicators and 4 != 0, 0xFF6BE07A, m)
        }
        val plates = if (custom && layer < 0) canvas.saveLayerAlpha(0f, 0f, width.toFloat(), height.toFloat(), if (platesOver()) 170 else 255) else -1
        plate(canvas, menuKey, "MENU", false)
        plate(canvas, filesKey, "FILES", false)
        plate(canvas, keysKey, "KEYS", boardOn)
        plate(canvas, mouseKeys[0], if (wide) "LEFT" else "L", sent and LEFT != 0)
        plate(canvas, mouseKeys[1], if (wide) "RIGHT" else "R", sent and RIGHT != 0)
        if (plates >= 0) canvas.restoreToCount(plates)
        if (layer >= 0) canvas.restoreToCount(layer)
        if (boardOn) {
            val b = if (custom && RectF.intersects(screen, board)) canvas.saveLayerAlpha(board, 150) else -1
            shade(canvas, board, u * 0.2f, caseLight, caseMid)
            for (kk in all) drawKey(canvas, kk)
            if (b >= 0) canvas.restoreToCount(b)
        }
    }

    private fun platesOver() = listOf(menuKey, filesKey, keysKey, mouseKeys[0], mouseKeys[1]).any { !it.isEmpty && RectF.intersects(screen, it) }
    private val shown = RectF()

    /** the picture keeps its shape inside the glass, unless the player gave it another */
    private fun fit() {
        if (custom) { shown.set(screen); return }
        val k = minOf(screen.width() / fw, screen.height() / fh)
        shown.set(screen.centerX() - fw * k / 2, screen.centerY() - fh * k / 2, screen.centerX() + fw * k / 2, screen.centerY() + fh * k / 2)
    }

    private fun shade(canvas: Canvas, r: RectF, rad: Float, a: Int, b: Int) {
        paint.color = Color.BLACK
        paint.shader = LinearGradient(0f, r.top, 0f, r.bottom, a, b, Shader.TileMode.CLAMP)
        canvas.drawRoundRect(r, rad, rad, paint)
        paint.shader = null
    }

    private fun light(canvas: Canvas, x: Float, y: Float, on: Boolean, colour: Long, m: Float) {
        paint.color = if (on) c(colour) else c(0xFF5D5A4C)
        canvas.drawCircle(x, y, m * 0.006f, paint)
    }

    private fun plate(canvas: Canvas, r: RectF, label: String, on: Boolean) {
        if (r.isEmpty) return
        paint.color = if (on) c(0xFFFFFFFF) else keyLight
        canvas.drawRoundRect(r, r.height() * 0.14f, r.height() * 0.14f, paint)
        text.color = ink
        text.textSize = minOf(r.height() * 0.36f, r.width() / maxOf(1, label.length) * 1.35f)
        canvas.drawText(label, r.centerX(), r.centerY() + text.textSize * 0.36f, text)
    }

    private fun drawKey(canvas: Canvas, k: K) {
        val on = k.down || k.code in latched
        val r = k.rect
        val depth = minOf(u * 0.12f, r.height() * 0.1f)
        paint.color = caseShade
        canvas.drawRoundRect(r, u * 0.12f, u * 0.12f, paint)
        val face = RectF(r.left + u * 0.03f, r.top + (if (on) depth else 0f), r.right - u * 0.03f, r.bottom - (if (on) 0f else depth))
        paint.color = if (on) c(0xFFFFFFFF) else if (k.dark) keyDark else keyLight
        canvas.drawRoundRect(face, u * 0.1f, u * 0.1f, paint)
        if (k.label.isEmpty()) return
        text.color = ink
        val fs = minOf(u, face.height() * 0.95f)
        if (k.top.isNotEmpty()) {
            text.textSize = fs * 0.36f
            canvas.drawText(k.top, face.centerX() - minOf(face.width() * 0.2f, fs * 0.25f), face.top + face.height() * 0.4f, text)
            text.textSize = fs * 0.42f
            canvas.drawText(k.label, face.centerX() + minOf(face.width() * 0.14f, fs * 0.2f), face.bottom - face.height() * 0.15f, text)
            return
        }
        text.textSize = fs * (if (k.label.length <= 1) 0.5f else 0.36f)
        val tw = text.measureText(k.label)
        if (tw > face.width() * 0.92f) text.textSize *= face.width() * 0.92f / tw
        canvas.drawText(k.label, face.centerX(), face.centerY() + text.textSize * 0.36f, text)
    }

    // ---- touch ----

    private fun send() {
        val b = buttonIds.values.fold(clicks or (if (dragging) LEFT else 0)) { a, v -> a or v }
        if (b == sent) return
        sent = b
        onButtons?.invoke(b)
        invalidate()
    }

    private fun click(bit: Int) {
        clicks = clicks or bit
        send()
        postDelayed({ clicks = clicks and bit.inv(); send() }, 70)
    }

    private fun press(k: K) {
        k.down = true
        if (isLatch(k.code)) {
            if (k.code in latched) { latched -= k.code; onKey?.invoke(k.code, false) } else { latched += k.code; onKey?.invoke(k.code, true) }
            usedWhileHeld.clear()
        } else {
            onKey?.invoke(k.code, true)
            for (p in pointers.values) if (isLatch(p.code)) usedWhileHeld += p
        }
    }

    private fun release(k: K) {
        k.down = false
        if (isLatch(k.code)) {
            if (k in usedWhileHeld) { usedWhileHeld -= k; latched -= k.code; onKey?.invoke(k.code, false) }
            return
        }
        onKey?.invoke(k.code, false)
        if (latched.isNotEmpty() && pointers.values.none { isLatch(it.code) }) {
            for (code in latched) onKey?.invoke(code, false)
            latched.clear()
        }
    }

    private fun releaseAll() {
        removeCallbacks(hold)
        for (k in pointers.values.toList()) release(k)
        pointers.clear(); buttonIds.clear(); fingerId = -1; dragging = false
        send()
    }

    private fun point(x: Float, y: Float) {
        if (shown.isEmpty) return
        onPoint?.invoke(((x - shown.left) / shown.width()).coerceIn(0f, 1f), ((y - shown.top) / shown.height()).coerceIn(0f, 1f))
    }

    private fun near(r: RectF, x: Float, y: Float) = !r.isEmpty && x >= r.left - r.height() * 0.08f && x <= r.right + r.height() * 0.08f && y >= r.top - r.height() * 0.15f && y <= r.bottom + r.height() * 0.15f

    @SuppressLint("ClickableViewAccessibility")
    override fun onTouchEvent(e: MotionEvent): Boolean {
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN, MotionEvent.ACTION_POINTER_DOWN -> {
                val i = e.actionIndex
                val id = e.getPointerId(i)
                val x = e.getX(i); val y = e.getY(i)
                if (e.actionMasked == MotionEvent.ACTION_DOWN) {
                    if (near(menuKey, x, y)) { onMenu?.invoke(); return true }
                    if (near(filesKey, x, y) || slot.contains(x, y) || tray.contains(x, y)) { onFiles?.invoke(); return true }
                    if (near(keysKey, x, y)) { keysShown = !keysShown; onKeysShown?.invoke(keysShown); return true }
                }
                for (b in 0..1) if (near(mouseKeys[b], x, y)) {
                    performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                    buttonIds[id] = if (b == 0) LEFT else RIGHT
                    send()
                    return true
                }
                if (screen.contains(x, y) && !(custom && boardOn && board.contains(x, y))) {
                    if (fingerId < 0) {
                        fingerId = id; sx = x; sy = y; mx = x; my = y; moved = false; second = false; held = false; dragging = false; downAt = e.eventTime
                        if (!trackpad) point(x, y)
                        postDelayed(hold, 550)
                    } else { second = true; removeCallbacks(hold) }
                    return true
                }
                if (boardOn) all.firstOrNull { it.rect.contains(x, y) }?.let { k ->
                    performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                    pointers[id] = k
                    press(k)
                    invalidate()
                }
            }
            MotionEvent.ACTION_MOVE -> {
                val i = e.findPointerIndex(fingerId)
                if (fingerId >= 0 && i >= 0) {
                    val x = e.getX(i); val y = e.getY(i)
                    if (!moved && hypot(x - sx, y - sy) > screen.width() * 0.014f) {
                        moved = true
                        removeCallbacks(hold)
                        // a finger that moves drags with the left button, from where it came down (unless a mouse key is held)
                        if (!trackpad && !held && !second && buttonIds.isEmpty()) { dragging = true; send() }
                    }
                    if (moved) {
                        if (trackpad) { val s = 800f / screen.width(); onMouseMove?.invoke((x - mx) * s, (y - my) * s) } else point(x, y)
                        mx = x; my = y
                    }
                }
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_POINTER_UP -> {
                val id = e.getPointerId(e.actionIndex)
                if (id == fingerId) {
                    fingerId = -1
                    removeCallbacks(hold)
                    if (dragging) { dragging = false; send() }
                    else if (!moved && !held) click(if (second) RIGHT else LEFT)
                } else if (buttonIds.remove(id) != null) send()
                else pointers.remove(id)?.let { release(it); invalidate() }
            }
            MotionEvent.ACTION_CANCEL -> { releaseAll(); invalidate() }
        }
        return true
    }
}
