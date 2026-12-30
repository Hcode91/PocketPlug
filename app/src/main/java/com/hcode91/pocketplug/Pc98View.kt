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
 * A NEC PC-98 desk, drawn after the first PC-9801 (no maker's name or logo): the light grey monitor
 * with its dark surround standing on the low system unit, the separate twin 8" floppy drive box beside
 * it, the long cream keyboard with grey keys (darker grey for the function and editing keys) and the
 * two-button mouse. "pc9821" draws the later beige case with two 3.5" slots in the unit instead.
 *
 * Keys send PC-98 key codes (keystat refs 0x00-0x7f). SHIFT, CTRL and GRPH latch for the next key when
 * tapped on their own; CAPS and KANA lock like the real ones. The screen is the mouse pad: drag to move
 * the pointer, tap to click the left button. The drives open the disk menu, the unit's front plate the
 * emulator menu.
 */
@SuppressLint("ViewConstructor")
class Pc98View(ctx: Context, private val style: String) : View(ctx), SkinPicture {

    var onKey: ((Int, Boolean) -> Unit)? = null
    var onMenu: (() -> Unit)? = null
    var onDisks: (() -> Unit)? = null
    var onMouseMove: ((Float, Float) -> Unit)? = null
    /** bit 0 left, bit 2 right */
    var onMouseButtons: ((Int) -> Unit)? = null
    /** bit 0 / 1: floppy drive 1 / 2 busy */
    var indicators = 0
        set(v) { if (v != field) { field = v; postInvalidate() } }
    var diskLabel: String? = null
        set(v) { field = v; postInvalidate() }

    companion object {
        const val W = 640
        const val H = 480
        const val SHIFT = 0x70
        const val CAPS = 0x71
        const val KANA = 0x72
        const val GRPH = 0x73
        const val CTRL = 0x74

        /** A real keyboard: Android key -> PC-98 key code, or -1 */
        fun physicalCode(code: Int): Int = when (code) {
            KeyEvent.KEYCODE_ESCAPE -> 0x00
            KeyEvent.KEYCODE_1 -> 0x01; KeyEvent.KEYCODE_2 -> 0x02; KeyEvent.KEYCODE_3 -> 0x03; KeyEvent.KEYCODE_4 -> 0x04
            KeyEvent.KEYCODE_5 -> 0x05; KeyEvent.KEYCODE_6 -> 0x06; KeyEvent.KEYCODE_7 -> 0x07; KeyEvent.KEYCODE_8 -> 0x08
            KeyEvent.KEYCODE_9 -> 0x09; KeyEvent.KEYCODE_0 -> 0x0a
            KeyEvent.KEYCODE_MINUS -> 0x0b; KeyEvent.KEYCODE_EQUALS -> 0x0c; KeyEvent.KEYCODE_BACKSLASH -> 0x0d
            KeyEvent.KEYCODE_DEL -> 0x0e; KeyEvent.KEYCODE_TAB -> 0x0f
            KeyEvent.KEYCODE_Q -> 0x10; KeyEvent.KEYCODE_W -> 0x11; KeyEvent.KEYCODE_E -> 0x12; KeyEvent.KEYCODE_R -> 0x13
            KeyEvent.KEYCODE_T -> 0x14; KeyEvent.KEYCODE_Y -> 0x15; KeyEvent.KEYCODE_U -> 0x16; KeyEvent.KEYCODE_I -> 0x17
            KeyEvent.KEYCODE_O -> 0x18; KeyEvent.KEYCODE_P -> 0x19; KeyEvent.KEYCODE_GRAVE -> 0x1a
            KeyEvent.KEYCODE_LEFT_BRACKET -> 0x1b; KeyEvent.KEYCODE_ENTER -> 0x1c
            KeyEvent.KEYCODE_A -> 0x1d; KeyEvent.KEYCODE_S -> 0x1e; KeyEvent.KEYCODE_D -> 0x1f; KeyEvent.KEYCODE_F -> 0x20
            KeyEvent.KEYCODE_G -> 0x21; KeyEvent.KEYCODE_H -> 0x22; KeyEvent.KEYCODE_J -> 0x23; KeyEvent.KEYCODE_K -> 0x24
            KeyEvent.KEYCODE_L -> 0x25; KeyEvent.KEYCODE_SEMICOLON -> 0x26; KeyEvent.KEYCODE_APOSTROPHE -> 0x27
            KeyEvent.KEYCODE_RIGHT_BRACKET -> 0x28
            KeyEvent.KEYCODE_Z -> 0x29; KeyEvent.KEYCODE_X -> 0x2a; KeyEvent.KEYCODE_C -> 0x2b; KeyEvent.KEYCODE_V -> 0x2c
            KeyEvent.KEYCODE_B -> 0x2d; KeyEvent.KEYCODE_N -> 0x2e; KeyEvent.KEYCODE_M -> 0x2f
            KeyEvent.KEYCODE_COMMA -> 0x30; KeyEvent.KEYCODE_PERIOD -> 0x31; KeyEvent.KEYCODE_SLASH -> 0x32
            KeyEvent.KEYCODE_SPACE -> 0x34
            KeyEvent.KEYCODE_PAGE_UP -> 0x36; KeyEvent.KEYCODE_PAGE_DOWN -> 0x37
            KeyEvent.KEYCODE_INSERT -> 0x38; KeyEvent.KEYCODE_FORWARD_DEL -> 0x39
            KeyEvent.KEYCODE_DPAD_UP -> 0x3a; KeyEvent.KEYCODE_DPAD_LEFT -> 0x3b; KeyEvent.KEYCODE_DPAD_RIGHT -> 0x3c
            KeyEvent.KEYCODE_DPAD_DOWN -> 0x3d; KeyEvent.KEYCODE_MOVE_HOME -> 0x3e; KeyEvent.KEYCODE_MOVE_END -> 0x3f
            KeyEvent.KEYCODE_NUMPAD_SUBTRACT -> 0x40; KeyEvent.KEYCODE_NUMPAD_DIVIDE -> 0x41
            KeyEvent.KEYCODE_NUMPAD_7 -> 0x42; KeyEvent.KEYCODE_NUMPAD_8 -> 0x43; KeyEvent.KEYCODE_NUMPAD_9 -> 0x44
            KeyEvent.KEYCODE_NUMPAD_MULTIPLY -> 0x45; KeyEvent.KEYCODE_NUMPAD_4 -> 0x46; KeyEvent.KEYCODE_NUMPAD_5 -> 0x47
            KeyEvent.KEYCODE_NUMPAD_6 -> 0x48; KeyEvent.KEYCODE_NUMPAD_ADD -> 0x49; KeyEvent.KEYCODE_NUMPAD_1 -> 0x4a
            KeyEvent.KEYCODE_NUMPAD_2 -> 0x4b; KeyEvent.KEYCODE_NUMPAD_3 -> 0x4c; KeyEvent.KEYCODE_NUMPAD_EQUALS -> 0x4d
            KeyEvent.KEYCODE_NUMPAD_0 -> 0x4e; KeyEvent.KEYCODE_NUMPAD_COMMA -> 0x4f; KeyEvent.KEYCODE_NUMPAD_DOT -> 0x50
            KeyEvent.KEYCODE_NUMPAD_ENTER -> 0x1c
            KeyEvent.KEYCODE_MUHENKAN -> 0x51; KeyEvent.KEYCODE_HENKAN -> 0x35
            KeyEvent.KEYCODE_BREAK -> 0x60; KeyEvent.KEYCODE_SYSRQ -> 0x61
            KeyEvent.KEYCODE_F1 -> 0x62; KeyEvent.KEYCODE_F2 -> 0x63; KeyEvent.KEYCODE_F3 -> 0x64; KeyEvent.KEYCODE_F4 -> 0x65
            KeyEvent.KEYCODE_F5 -> 0x66; KeyEvent.KEYCODE_F6 -> 0x67; KeyEvent.KEYCODE_F7 -> 0x68; KeyEvent.KEYCODE_F8 -> 0x69
            KeyEvent.KEYCODE_F9 -> 0x6a; KeyEvent.KEYCODE_F10 -> 0x6b; KeyEvent.KEYCODE_F11 -> 0x52; KeyEvent.KEYCODE_F12 -> 0x53
            KeyEvent.KEYCODE_SHIFT_LEFT, KeyEvent.KEYCODE_SHIFT_RIGHT -> SHIFT
            KeyEvent.KEYCODE_CAPS_LOCK -> CAPS
            KeyEvent.KEYCODE_KATAKANA_HIRAGANA -> KANA
            KeyEvent.KEYCODE_ALT_LEFT, KeyEvent.KEYCODE_ALT_RIGHT -> GRPH
            KeyEvent.KEYCODE_CTRL_LEFT, KeyEvent.KEYCODE_CTRL_RIGHT -> CTRL
            else -> -1
        }
    }

    private class K(val label: String, val code: Int, val units: Float = 1f, val top: String = "", val dark: Boolean = false) {
        val rect = RectF(); var down = false
    }

    private val rows: List<List<K>> = listOf(
        listOf(K("STOP", 0x60, 1.2f, dark = true), K("COPY", 0x61, 1.2f, dark = true), K("", -1, 0.3f)) +
            (1..10).map { K("f·$it", 0x61 + it, 1f, dark = true) } + listOf(K("", -1, 0.3f), K("HELP", 0x3f, 1.2f, dark = true)),
        listOf(K("ROLL UP", 0x36, 1.7f, dark = true), K("ROLL DN", 0x37, 1.7f, dark = true), K("INS", 0x38, 1.3f, dark = true),
            K("DEL", 0x39, 1.3f, dark = true), K("HOME CLR", 0x3e, 1.9f, dark = true), K("", -1, 0.3f),
            K("vf·1", 0x52, 1f, dark = true), K("vf·2", 0x53, 1f, dark = true), K("vf·3", 0x54, 1f, dark = true),
            K("vf·4", 0x55, 1f, dark = true), K("vf·5", 0x56, 1f, dark = true)),
        listOf(K("ESC", 0x00, dark = true), K("1", 0x01, top = "!"), K("2", 0x02, top = "\""), K("3", 0x03, top = "#"),
            K("4", 0x04, top = "$"), K("5", 0x05, top = "%"), K("6", 0x06, top = "&"), K("7", 0x07, top = "'"),
            K("8", 0x08, top = "("), K("9", 0x09, top = ")"), K("0", 0x0a), K("-", 0x0b, top = "="), K("^", 0x0c, top = "`"),
            K("¥", 0x0d, top = "|"), K("BS", 0x0e, 1.3f, dark = true)),
        listOf(K("TAB", 0x0f, 1.5f, dark = true), K("Q", 0x10), K("W", 0x11), K("E", 0x12), K("R", 0x13), K("T", 0x14),
            K("Y", 0x15), K("U", 0x16), K("I", 0x17), K("O", 0x18), K("P", 0x19), K("@", 0x1a, top = "~"),
            K("[", 0x1b, top = "{"), K("RETURN", 0x1c, 1.8f, dark = true)),
        listOf(K("CTRL", CTRL, 1.8f, dark = true), K("A", 0x1d), K("S", 0x1e), K("D", 0x1f), K("F", 0x20), K("G", 0x21),
            K("H", 0x22), K("J", 0x23), K("K", 0x24), K("L", 0x25), K(";", 0x26, top = "+"), K(":", 0x27, top = "*"),
            K("]", 0x28, top = "}"), K("↑", 0x3a, 1.5f, dark = true)),
        listOf(K("SHIFT", SHIFT, 2.2f, dark = true), K("Z", 0x29), K("X", 0x2a), K("C", 0x2b), K("V", 0x2c), K("B", 0x2d),
            K("N", 0x2e), K("M", 0x2f), K(",", 0x30, top = "<"), K(".", 0x31, top = ">"), K("/", 0x32, top = "?"),
            K("_", 0x33), K("←", 0x3b, 1.1f, dark = true), K("→", 0x3c, 1.1f, dark = true)),
        listOf(K("CAPS", CAPS, 1.4f, dark = true), K("KANA", KANA, 1.4f, dark = true), K("GRPH", GRPH, 1.4f, dark = true),
            K("NFER", 0x51, 1.3f, dark = true), K("", 0x34, 5.4f), K("XFER", 0x35, 1.3f, dark = true),
            K("↓", 0x3d, 2.2f, dark = true)),
    )
    private val all = rows.flatten().filter { it.code >= 0 }
    private val latched = HashSet<Int>()
    private val locked = HashSet<Int>()
    private val usedWhileHeld = HashSet<K>()

    private val later = style == "pc9821"
    private fun c(v: Long) = v.toInt()
    private val caseLight = if (later) c(0xFFE4DECD) else c(0xFFDAD8D1)
    private val caseShade = if (later) c(0xFFC9C1AC) else c(0xFFB9B6AE)
    private val bezel = c(0xFF3B3C3E)
    private val boardTop = c(0xFFE6E0CF)
    private val boardBottom = c(0xFFCFC6AF)
    private val keyLight = c(0xFFD3D0C8)
    private val keyLightSide = c(0xFFA9A59C)
    private val keyDark = c(0xFF8E8B85)
    private val keyDarkSide = c(0xFF6B6964)
    private val legendColor = c(0xFF2A2927)

    private val frame = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888)
    private val framePx = IntArray(W * H)
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val text = Paint(Paint.ANTI_ALIAS_FLAG).apply { textAlign = Paint.Align.CENTER; typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD) }
    private val pixelPaint = Paint(Paint.FILTER_BITMAP_FLAG)

    private val monitor = RectF(); private val screen = RectF(); private val unit = RectF(); private val plate = RectF()
    private val drives = RectF(); private val slots = Array(2) { RectF() }; private val lights = Array(2) { RectF() }
    private val board = RectF(); private val mouse = RectF(); private val mouseButtons = Array(2) { RectF() }
    private var u = 1f

    private var padId = -1; private var padX = 0f; private var padY = 0f; private var padMoved = false; private var padDownAt = 0L
    private var buttons = 0
    private val buttonIds = HashMap<Int, Int>()
    private val pointers = HashMap<Int, K>()

    fun updateFrame(px: IntArray) {
        if (px.size < W * H) return
        System.arraycopy(px, 0, framePx, 0, W * H)
        postInvalidate()
    }

    override fun onSizeChanged(vw: Int, vh: Int, ow: Int, oh: Int) {
        val wf = vw.toFloat()
        // the monitor (4:3 picture) on the system unit, the drive box to the right of the unit
        val mw = wf * 0.97f
        val sw = mw * 0.88f
        val sh = sw * 0.75f
        monitor.set((wf - mw) / 2, vh * 0.008f, (wf + mw) / 2, vh * 0.008f + sh + mw * 0.1f)
        screen.set(wf / 2 - sw / 2, monitor.top + mw * 0.045f, wf / 2 + sw / 2, monitor.top + mw * 0.045f + sh)
        val uh = wf * 0.12f
        unit.set(wf * 0.015f, monitor.bottom + wf * 0.008f, if (later) wf * 0.985f else wf * 0.66f, monitor.bottom + wf * 0.008f + uh)
        plate.set(unit.left + unit.width() * 0.05f, unit.top + uh * 0.35f, unit.left + unit.width() * 0.3f, unit.top + uh * 0.72f)
        drives.set(wf * 0.68f, unit.top - uh * 0.12f, wf * 0.985f, unit.bottom)
        if (later) {
            // two 3.5" slots in the unit itself
            drives.set(unit.left + unit.width() * 0.42f, unit.top + uh * 0.2f, unit.right - unit.width() * 0.04f, unit.bottom - uh * 0.15f)
            val sh2 = drives.height() * 0.32f
            for (i in 0..1) {
                val y = drives.top + drives.height() * (0.14f + i * 0.48f)
                slots[i].set(drives.left + drives.width() * 0.08f, y, drives.right - drives.width() * 0.22f, y + sh2)
                lights[i].set(drives.right - drives.width() * 0.15f, y + sh2 * 0.25f, drives.right - drives.width() * 0.07f, y + sh2 * 0.75f)
            }
        } else {
            // the 8" drive box: two tall doors side by side, each with its slot and light
            val dw = drives.width() / 2
            for (i in 0..1) {
                val x = drives.left + dw * i
                slots[i].set(x + dw * 0.42f, drives.top + drives.height() * 0.12f, x + dw * 0.58f, drives.bottom - drives.height() * 0.12f)
                lights[i].set(x + dw * 0.14f, drives.top + drives.height() * 0.12f, x + dw * 0.28f, drives.top + drives.height() * 0.2f)
            }
        }

        val maxUnits = rows.maxOf { r -> r.sumOf { it.units.toDouble() }.toFloat() }
        u = wf * 0.95f / maxUnits
        val top = maxOf(unit.bottom, drives.bottom) + wf * 0.02f
        // taller keys when the screen has room, leaving a strip for the mouse
        val kh = ((vh - top - wf * 0.26f) / (rows.size - 0.36f + 0.85f)).coerceIn(u * 1.12f, u * 1.75f)
        val left = (wf - u * maxUnits) / 2
        board.set(wf * 0.01f, top, wf * 0.99f, top + kh * (rows.size - 0.36f) + u * 0.75f)
        var y = board.top + u * 0.3f
        for ((ri, r) in rows.withIndex()) {
            val rh = if (ri < 2) kh * 0.82f else kh
            var x = left
            for (k in r) {
                k.rect.set(x + u * 0.05f, y + rh * 0.07f, x + k.units * u - u * 0.05f, y + rh * 0.93f)
                x += k.units * u
            }
            y += rh + if (ri == 1) u * 0.12f else 0f
        }
        // the mouse under the keyboard, if there's room
        val room = vh - board.bottom
        val mh = minOf(room * 0.8f, wf * 0.24f)
        if (mh > u * 1.5f) {
            val mwid = mh * 0.62f
            mouse.set(wf / 2 - mwid / 2, board.bottom + (room - mh) / 2, wf / 2 + mwid / 2, board.bottom + (room - mh) / 2 + mh)
            mouseButtons[0].set(mouse.left + mwid * 0.08f, mouse.top + mh * 0.06f, mouse.centerX() - mwid * 0.02f, mouse.top + mh * 0.38f)
            mouseButtons[1].set(mouse.centerX() + mwid * 0.02f, mouse.top + mh * 0.06f, mouse.right - mwid * 0.08f, mouse.top + mh * 0.38f)
        } else {
            mouse.setEmpty(); mouseButtons.forEach { it.setEmpty() }
        }
    }

    override fun onDraw(canvas: Canvas) {
        backdrop(canvas, c(0xFF2B2A28))
        // monitor
        paint.shader = LinearGradient(0f, monitor.top, 0f, monitor.bottom, caseLight, caseShade, Shader.TileMode.CLAMP)
        canvas.drawRoundRect(monitor, u * 0.4f, u * 0.4f, paint)
        paint.shader = null
        paint.color = bezel
        val bz = RectF(screen).apply { inset(-u * 0.35f, -u * 0.3f) }
        canvas.drawRoundRect(bz, u * 0.3f, u * 0.3f, paint)
        paint.color = Color.BLACK
        canvas.drawRect(screen, paint)
        frame.setPixels(framePx, 0, W, 0, 0, W, H)
        canvas.drawBitmap(frame, null, screen, pixelPaint)
        // a power switch and knobs under the screen
        paint.color = caseShade
        for (i in 0..2) canvas.drawCircle(monitor.right - u * (0.8f + i * 0.75f), (bz.bottom + monitor.bottom) / 2, u * 0.18f, paint)

        // system unit: light top, a grey band along the front with ribs
        paint.shader = LinearGradient(0f, unit.top, 0f, unit.bottom, caseLight, caseShade, Shader.TileMode.CLAMP)
        canvas.drawRoundRect(unit, u * 0.2f, u * 0.2f, paint)
        paint.shader = null
        paint.color = if (later) c(0xFFB3AA94) else c(0xFF9E9B94)
        val band = RectF(unit.left, unit.top + unit.height() * 0.28f, unit.right, unit.bottom - unit.height() * 0.1f)
        canvas.drawRect(band, paint)
        paint.color = c(0x33000000)
        var rx = plate.right + u * 0.3f
        while (rx < (if (later) drives.left else unit.right) - u * 0.3f) { canvas.drawRect(rx, band.top + u * 0.12f, rx + u * 0.08f, band.bottom - u * 0.12f, paint); rx += u * 0.25f }
        paint.color = caseLight
        canvas.drawRoundRect(plate, u * 0.1f, u * 0.1f, paint)
        text.color = legendColor; text.textSize = plate.height() * 0.42f
        canvas.drawText("MENU", plate.centerX(), plate.centerY() + text.textSize * 0.36f, text)
        paint.color = c(0xFF57D16A)   // power
        canvas.drawCircle(plate.right + u * 0.25f, plate.centerY(), u * 0.08f, paint)

        // drives
        if (!later) {
            paint.shader = LinearGradient(0f, drives.top, 0f, drives.bottom, caseLight, caseShade, Shader.TileMode.CLAMP)
            canvas.drawRoundRect(drives, u * 0.2f, u * 0.2f, paint)
            paint.shader = null
            paint.color = c(0x22000000)
            canvas.drawRect(drives.centerX() - u * 0.03f, drives.top + u * 0.1f, drives.centerX() + u * 0.03f, drives.bottom - u * 0.1f, paint)
        } else {
            paint.color = c(0xFF8F8775)
            canvas.drawRoundRect(drives, u * 0.1f, u * 0.1f, paint)
        }
        for (i in 0..1) {
            paint.color = c(0xFF1E1E1E)
            canvas.drawRoundRect(slots[i], u * 0.05f, u * 0.05f, paint)
            paint.color = if (indicators and (1 shl i) != 0) c(0xFFFF4A3A) else c(0xFF5A2620)
            canvas.drawRect(lights[i], paint)
        }
        diskLabel?.let {
            text.color = c(0xFFEDEAE2); text.textSize = u * 0.34f
            val shown = if (it.length > 18) it.take(17) + "…" else it
            val lx = if (later) drives.centerX() else (unit.left + plate.right) / 2 + unit.width() * 0.3f
            canvas.drawText(shown, lx, unit.bottom - unit.height() * 0.02f - text.textSize * 0.3f, text)
        }

        // keyboard
        paint.shader = LinearGradient(0f, board.top, 0f, board.bottom, boardTop, boardBottom, Shader.TileMode.CLAMP)
        canvas.drawRoundRect(board, u * 0.35f, u * 0.35f, paint)
        paint.shader = null
        for (k in all) drawKey(canvas, k)

        // mouse
        if (!mouse.isEmpty) {
            paint.color = caseLight
            canvas.drawRoundRect(mouse, mouse.width() * 0.4f, mouse.width() * 0.4f, paint)
            for (i in 0..1) {
                val held = buttons and (if (i == 0) 1 else 4) != 0
                paint.color = if (held) keyDarkSide else keyDark
                canvas.drawRoundRect(mouseButtons[i], u * 0.2f, u * 0.2f, paint)
            }
            paint.color = c(0xFF555350)
            canvas.drawRect(mouse.centerX() - u * 0.04f, mouse.top - u * 0.6f, mouse.centerX() + u * 0.04f, mouse.top, paint)
        }
    }

    private fun drawKey(canvas: Canvas, k: K) {
        val held = k.down || k.code in latched || k.code in locked
        val r = RectF(k.rect)
        val depth = u * 0.1f
        paint.color = if (k.dark) keyDarkSide else keyLightSide
        canvas.drawRoundRect(r, u * 0.12f, u * 0.12f, paint)
        val face = RectF(r.left + u * 0.05f, r.top + (if (held) depth else 0f), r.right - u * 0.05f, r.bottom - (if (held) 0f else depth))
        paint.color = if (k.dark) keyDark else keyLight
        canvas.drawRoundRect(face, u * 0.1f, u * 0.1f, paint)
        if (k.code in locked) {
            paint.color = c(0xFFFF4A3A)
            canvas.drawCircle(face.left + u * 0.15f, face.top + u * 0.15f, u * 0.06f, paint)
        }
        text.color = if (k.dark) c(0xFFF1EFEA) else legendColor
        val label = k.label.replace('·', ' ')
        if (label.isEmpty()) return
        if (k.top.isNotEmpty()) {
            text.textSize = u * 0.3f
            canvas.drawText(k.top, face.centerX() - face.width() * 0.2f, face.top + face.height() * 0.38f, text)
            text.textSize = u * 0.36f
            canvas.drawText(label, face.centerX() + face.width() * 0.15f, face.bottom - face.height() * 0.18f, text)
            return
        }
        val words = if (label.contains(' ') && !label.startsWith("f ") && !label.startsWith("vf ")) label.split(' ') else listOf(label)
        text.textSize = minOf(u * (if (label.length <= 2) 0.42f else 0.28f), face.width() * 0.9f / maxOf(3, words.maxOf { it.length }) * 1.6f)
        val lh = text.textSize * 1.05f
        var ty = face.centerY() - lh * (words.size - 1) / 2 + text.textSize * 0.36f
        for (w in words) { canvas.drawText(w, face.centerX(), ty, text); ty += lh }
    }

    private fun keyAt(x: Float, y: Float): K? = all.firstOrNull { RectF(it.rect).apply { inset(-u * 0.05f, -u * 0.05f) }.contains(x, y) }

    private fun isLatch(code: Int) = code == SHIFT || code == CTRL || code == GRPH

    private fun press(k: K) {
        k.down = true
        when {
            k.code == CAPS || k.code == KANA -> {
                // lock keys: down stays down until the next press
                if (locked.remove(k.code)) onKey?.invoke(k.code, false) else { locked += k.code; onKey?.invoke(k.code, true) }
            }
            isLatch(k.code) -> {
                if (k.code in latched) { latched -= k.code; onKey?.invoke(k.code, false) }
                else { latched += k.code; onKey?.invoke(k.code, true) }
                usedWhileHeld.clear()
            }
            else -> {
                onKey?.invoke(k.code, true)
                for (p in pointers.values) if (isLatch(p.code)) usedWhileHeld += p
            }
        }
    }

    private fun release(k: K) {
        k.down = false
        if (k.code == CAPS || k.code == KANA) return
        if (isLatch(k.code)) {
            // a modifier held while another key went down is released with it; tapped alone it stays latched
            if (k in usedWhileHeld) { usedWhileHeld -= k; latched -= k.code; onKey?.invoke(k.code, false) }
            return
        }
        onKey?.invoke(k.code, false)
        if (latched.isNotEmpty() && pointers.values.none { isLatch(it.code) }) {
            for (code in latched) onKey?.invoke(code, false)
            latched.clear()
        }
    }

    private fun setButtons(b: Int) {
        if (b == buttons) return
        buttons = b
        onMouseButtons?.invoke(b)
        invalidate()
    }

    // ---- the screen at another size (SkinFrame) ----
    override fun pictureArea(): RectF? = screen
    override fun controlAt(x: Float, y: Float): Boolean = plate.around(x, y, u * 0.3f) || drives.around(x, y, u * 0.2f) || mouseButtons.any { it.around(x, y, u * 0.1f) } || all.any { it.rect.around(x, y, u * 0.08f) }

    override fun onTouchEvent(e: MotionEvent): Boolean {
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN, MotionEvent.ACTION_POINTER_DOWN -> {
                val i = e.actionIndex
                val id = e.getPointerId(i)
                val x = e.getX(i); val y = e.getY(i)
                if (e.actionMasked == MotionEvent.ACTION_DOWN) {
                    if (RectF(plate).apply { inset(-u * 0.3f, -u * 0.3f) }.contains(x, y)) { onMenu?.invoke(); return true }
                    if (RectF(drives).apply { inset(-u * 0.2f, -u * 0.2f) }.contains(x, y)) { onDisks?.invoke(); return true }
                }
                for (bi in 0..1) if (!mouseButtons[bi].isEmpty && RectF(mouseButtons[bi]).apply { inset(-u * 0.15f, -u * 0.15f) }.contains(x, y)) {
                    performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                    val bit = if (bi == 0) 1 else 4
                    buttonIds[id] = bit
                    setButtons(buttons or bit)
                    return true
                }
                if (padId < 0 && RectF(screen).apply { inset(-u * 0.3f, -u * 0.3f) }.contains(x, y)) {
                    padId = id; padX = x; padY = y; padMoved = false; padDownAt = e.eventTime
                    return true
                }
                val k = keyAt(x, y) ?: return true
                performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                pointers[id] = k
                press(k)
            }
            MotionEvent.ACTION_MOVE -> {
                if (padId >= 0) {
                    val i = e.findPointerIndex(padId)
                    if (i >= 0) {
                        val dx = e.getX(i) - padX; val dy = e.getY(i) - padY
                        if (!padMoved && hypot(dx, dy) > u * 0.25f) padMoved = true
                        if (padMoved) {
                            val s = W / screen.width()
                            onMouseMove?.invoke(dx * s, dy * s)
                            padX = e.getX(i); padY = e.getY(i)
                        }
                    }
                }
                return true
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_POINTER_UP -> {
                val id = e.getPointerId(e.actionIndex)
                buttonIds.remove(id)?.let { setButtons(buttons and it.inv()); return true }
                if (id == padId) {
                    padId = -1
                    if (!padMoved && e.eventTime - padDownAt < 400) {
                        setButtons(buttons or 1)
                        postDelayed({ setButtons(buttons and 1.inv()) }, 90)
                    }
                    return true
                }
                pointers.remove(id)?.let { release(it) }
            }
            MotionEvent.ACTION_CANCEL -> {
                for (k in pointers.values) release(k)
                pointers.clear(); buttonIds.clear(); padId = -1
                setButtons(0)
            }
        }
        invalidate()
        return true
    }
}
