package com.hcode91.pocketplug

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.*
import android.view.HapticFeedbackConstants
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.View

/**
 * The two Hitachi BASIC computers, from photos (a TV / monitor above them):
 *
 *  - "jr": the 1981 Basic Master Jr. - a champagne case with a black deck, a
 *    vent strip along the back, the power slide top right, the orange BREAK
 *    key and RESET button on the left and yellow keys with grey shift keys.
 *  - "l3": the Basic Master Level 3 Mark II - a cream one-piece case with a
 *    blue-grey lid, a navy name band, the orange BREAK key and dark PF1-PF5
 *    keys above the cream keyboard (dark edge keys) and the numeric pad with
 *    its dark cursor keys on the right.
 *
 * Keys send keyEvent(code, down): Jr codes are row * 4 + bit of MAME's KEY0-KEY12
 * (64-67 NORMAL / SHIFT / KANA SHIFT / KANA, 80 BREAK); Level 3 codes are MAME's
 * scancodes (0x60 BREAK). SHIFT, CTRL and the kana shifts latch for the next key.
 * Tap the screen for the menu. No maker's name or logo is drawn.
 */
@SuppressLint("ViewConstructor")
class BasicMasterView(ctx: Context, private val style: String, private val fw: Int, private val fh: Int) : View(ctx), SkinPicture {

    var onKey: ((Int, Boolean) -> Unit)? = null
    var onMenu: (() -> Unit)? = null
    var onReset: (() -> Unit)? = null

    private class K(val label: String, val code: Int, val units: Float = 1f, val top: String = "") {
        val rect = RectF(); var down = false
    }
    private val rst = -2
    private val l3 = style == "l3"
    private val mods: Set<Int> = if (l3) setOf(0x06, 0x07, 0x0b) else setOf(64, 65, 66, 67)

    private val rows: List<List<K>> = if (l3) listOf(
        listOf(K("BREAK", 0x60, 1.3f), K("", -100, 0.9f), K("PF1", 0x50, 1.9f), K("PF2", 0x51, 1.9f), K("PF3", 0x52, 1.9f), K("PF4", 0x53, 1.9f),
            K("PF5", 0x54, 1.9f), K("", -100, 1.6f), K("RESET", rst, 1.6f)),
        listOf(K("ESC", 0x0c), K("1", 0x1a, top = "!"), K("2", 0x1b, top = "\""), K("3", 0x17, top = "#"), K("4", 0x11, top = "$"), K("5", 0x19, top = "%"),
            K("6", 0x12, top = "&"), K("7", 0x10, top = "'"), K("8", 0x13, top = "("), K("9", 0x1c, top = ")"), K("0", 0x14), K("-", 0x16, top = "="),
            K("^", 0x15), K("¥", 0x1f), K("DEL", 0x18)),
        listOf(K("CAPS", 0x09, 1.4f), K("Q", 0x28), K("W", 0x2a), K("E", 0x2b), K("R", 0x21), K("T", 0x29), K("Y", 0x22), K("U", 0x20), K("I", 0x23),
            K("O", 0x2c), K("P", 0x24), K("@", 0x26), K("[", 0x25), K("RET", 0x2f, 1.6f)),
        listOf(K("CTRL", 0x06, 1.7f), K("A", 0x38), K("S", 0x3a), K("D", 0x3b), K("F", 0x31), K("G", 0x39), K("H", 0x32), K("J", 0x30), K("K", 0x33),
            K("L", 0x3c), K(";", 0x34, top = "+"), K(":", 0x36, top = "*"), K("]", 0x35), K("KANA", 0x0a, 1.3f)),
        listOf(K("SHIFT", 0x07, 2.1f), K("Z", 0x48), K("X", 0x4a), K("C", 0x4b), K("V", 0x41), K("B", 0x49), K("N", 0x42), K("M", 0x40),
            K(",", 0x43, top = "<"), K(".", 0x4c, top = ">"), K("/", 0x44, top = "?"), K("_", 0x46), K("SHIFT", 0x07, 1.9f)),
        listOf(K("KANA\nSHIFT", 0x0b, 2.2f), K("SPACE", 0x00, 9f), K("", -100, 3.8f)),
    ) else listOf(
        listOf(K("1", 3, top = "!"), K("2", 7, top = "\""), K("3", 11, top = "#"), K("4", 15, top = "$"), K("5", 19, top = "%"), K("6", 23, top = "&"),
            K("7", 27, top = "'"), K("8", 31, top = "("), K("9", 35, top = ")"), K("0", 39), K("-", 43, top = "="), K("^", 47, top = "→"),
            K("¥", 51, top = "←"), K("DEL", 50, 1.3f)),
        listOf(K("Q", 2), K("W", 6), K("E", 10), K("R", 14), K("T", 18), K("Y", 22), K("U", 26), K("I", 30), K("O", 34), K("P", 38),
            K("@", 42, top = "↑"), K("[", 46, top = "↓"), K("RETURN", 49, 2.2f)),
        listOf(K("NORMAL", 64, 1.5f), K("A", 1), K("S", 5), K("D", 9), K("F", 13), K("G", 17), K("H", 21), K("J", 25), K("K", 29), K("L", 33),
            K(";", 37, top = "+"), K(":", 41, top = "*"), K("]", 45), K("KANA", 67, 1.3f)),
        listOf(K("SHIFT", 65, 1.9f), K("Z", 0), K("X", 4), K("C", 8), K("V", 12), K("B", 16), K("N", 20), K("M", 24),
            K(",", 28, top = "<"), K(".", 32, top = ">"), K("/", 36, top = "?"), K("_", 40), K("KANA\nSHIFT", 66, 1.6f)),
        listOf(K("", -100, 3f), K("SPACE", 44, 8f), K("", -100, 3f)),
    )
    // the Level 3's numeric pad (its top rows are the dark cursor keys)
    private val pad: List<List<K>> = if (l3) listOf(
        listOf(K("HOME", 0x2e), K("↑", 0x01), K("↓", 0x04), K("DEL", 0x1e)),
        listOf(K("←", 0x03), K("→", 0x05), K("/", 0x45), K("*", 0x0f)),
        listOf(K("7", 0x1d), K("8", 0x0d), K("9", 0x0e), K("-", 0x3f)),
        listOf(K("4", 0x37), K("5", 0x3d), K("6", 0x3e), K("+", 0x4f)),
        listOf(K("1", 0x47), K("2", 0x4d), K("3", 0x4e), K("?", 0x02)),
        listOf(K("0", 0x27, 2f), K(".", 0x2d), K("RET", 0x2f)),
    ) else emptyList()
    // the Jr's BREAK key and RESET button sit on the deck left of the keyboard
    private val side: List<K> = if (l3) emptyList() else listOf(K("BREAK", 80, 1.2f), K("RESET", rst, 1.2f))
    private val all = (rows.flatten() + pad.flatten() + side).filter { it.code != -100 }
    private val latched = HashSet<Int>()

    private val frame = Bitmap.createBitmap(fw, fh, Bitmap.Config.ARGB_8888)
    private val framePx = IntArray(fw * fh)
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    private val text = Paint(Paint.ANTI_ALIAS_FLAG).apply { textAlign = Paint.Align.CENTER; typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD) }
    private val smooth = Paint(Paint.FILTER_BITMAP_FLAG)
    private val tv = RectF(); private val screen = RectF(); private val body = RectF(); private val well = RectF(); private val box = RectF()
    private val pointers = HashMap<Int, K>()

    fun updateFrame(px: IntArray) {
        if (px.size < framePx.size) return
        System.arraycopy(px, 0, framePx, 0, framePx.size)
        postInvalidate()
    }

    /** The key code for a hardware keyboard key, or -1. */
    fun physicalCode(keyCode: Int, event: KeyEvent): Int {
        val label = when (keyCode) {
            KeyEvent.KEYCODE_ENTER -> if (l3) "RET" else "RETURN"
            KeyEvent.KEYCODE_SPACE -> "SPACE"
            KeyEvent.KEYCODE_DEL -> "DEL"
            KeyEvent.KEYCODE_SHIFT_LEFT, KeyEvent.KEYCODE_SHIFT_RIGHT -> "SHIFT"
            KeyEvent.KEYCODE_CTRL_LEFT, KeyEvent.KEYCODE_CTRL_RIGHT -> if (l3) "CTRL" else "NORMAL"
            KeyEvent.KEYCODE_ESCAPE -> if (l3) "ESC" else "BREAK"
            KeyEvent.KEYCODE_MOVE_END, KeyEvent.KEYCODE_BREAK -> "BREAK"
            KeyEvent.KEYCODE_MOVE_HOME -> "HOME"
            KeyEvent.KEYCODE_DPAD_UP -> if (l3) "↑" else "@"
            KeyEvent.KEYCODE_DPAD_DOWN -> if (l3) "↓" else "["
            KeyEvent.KEYCODE_DPAD_LEFT -> if (l3) "←" else "¥"
            KeyEvent.KEYCODE_DPAD_RIGHT -> if (l3) "→" else "^"
            in KeyEvent.KEYCODE_F1..KeyEvent.KEYCODE_F5 -> "PF${keyCode - KeyEvent.KEYCODE_F1 + 1}"
            else -> {
                val ch = event.getUnicodeChar(0)
                if (ch <= 0) return -1
                ch.toChar().uppercaseChar().toString()
            }
        }
        return all.firstOrNull { it.label == label && it.code != rst }?.code ?: -1
    }

    override fun onSizeChanged(w: Int, h: Int, ow: Int, oh: Int) {
        val tw = w * (if (l3) 0.8f else 0.86f); val th = tw * 0.66f
        tv.set((w - tw) / 2, h * 0.012f, (w + tw) / 2, h * 0.012f + th)
        val sw = tw * 0.88f; val sh = sw * 0.625f
        screen.set(tv.centerX() - sw / 2, tv.top + (th - sh) * 0.4f, tv.centerX() + sw / 2, tv.top + (th - sh) * 0.4f + sh)
        body.set(w * 0.01f, tv.bottom + h * 0.02f, w * 0.99f, h * 0.99f)
        val bw = body.width(); val bh = body.height()
        if (l3) {
            box.set(body.left + bw * 0.02f, body.top, body.right - bw * 0.02f, body.top + bh * 0.2f)    // the lid
            well.set(body.left + bw * 0.03f, body.top + bh * 0.3f, body.right - bw * 0.03f, body.bottom - bh * 0.06f)
        } else {
            well.set(body.left + bw * 0.16f, body.top + bh * 0.2f, body.right - bw * 0.05f, body.bottom - bh * 0.08f)
        }
        val mainUnits = rows.maxOf { r -> r.sumOf { it.units.toDouble() } }.toFloat()
        val padUnits = if (pad.isEmpty()) 0f else 4.6f
        val unit = well.width() / (mainUnits + padUnits)
        val rowH = well.height() / rows.size
        var y = well.top
        for ((ri, r) in rows.withIndex()) {
            val rw = r.sumOf { it.units.toDouble() }.toFloat() * unit
            var x = well.left + (mainUnits * unit - rw) / 2f + (if (!l3 && ri in 1..3) (ri - 2) * unit * 0.25f else 0f)
            for (k in r) {
                k.rect.set(x + unit * 0.05f, y + rowH * 0.07f, x + k.units * unit - unit * 0.05f, y + rowH * 0.93f)
                x += k.units * unit
            }
            y += rowH
        }
        if (pad.isNotEmpty()) {
            val px0 = well.left + (mainUnits + 0.6f) * unit
            val prH = well.height() / pad.size
            for ((ri, r) in pad.withIndex()) {
                var x = px0
                for (k in r) {
                    k.rect.set(x + unit * 0.05f, well.top + ri * prH + prH * 0.07f, x + k.units * unit - unit * 0.05f, well.top + (ri + 1) * prH - prH * 0.07f)
                    x += k.units * unit
                }
            }
        }
        if (side.isNotEmpty()) {
            val sx = body.left + bw * 0.035f; val swd = bw * 0.09f
            side[0].rect.set(sx, well.top + rowH * 1.3f, sx + swd, well.top + rowH * 2.2f)
            side[1].rect.set(sx + swd * 0.15f, well.top + rowH * 2.5f, sx + swd * 0.85f, well.top + rowH * 3.1f)
        }
    }

    override fun onDraw(c: Canvas) {
        backdrop(c, 0xFF1B1A18.toInt())
        // display: a grey TV for the Jr, a cream monitor for the Level 3
        paint.color = if (l3) 0xFFD9D1BA.toInt() else 0xFF3A3A3C.toInt()
        c.drawRoundRect(tv, tv.width() * 0.03f, tv.width() * 0.03f, paint)
        paint.color = 0xFF050505.toInt(); c.drawRoundRect(screen.left - 8f, screen.top - 8f, screen.right + 8f, screen.bottom + 8f, 16f, 16f, paint)
        frame.setPixels(framePx, 0, fw, 0, 0, fw, fh)
        c.drawBitmap(frame, null, screen, smooth)
        paint.color = 0xFF56565A.toInt(); c.drawCircle(tv.right - tv.width() * 0.05f, tv.bottom - tv.width() * 0.03f, tv.width() * 0.01f, paint)
        val bw = body.width(); val bh = body.height()
        if (l3) {
            paint.shader = LinearGradient(0f, body.top, 0f, body.bottom, 0xFFE4DAC0.toInt(), 0xFFD2C6A6.toInt(), Shader.TileMode.CLAMP)
            c.drawRoundRect(body, bw * 0.015f, bw * 0.015f, paint); paint.shader = null
            // blue-grey lid with its pinstripe, the front lip with the program slot
            paint.color = 0xFFAAB0B4.toInt(); c.drawRect(box, paint)
            stroke.color = 0xFF3A4A86.toInt(); stroke.strokeWidth = 4f; c.drawLine(box.left, box.bottom, box.right, box.bottom, stroke)
            paint.color = 0xFFCFC4A6.toInt(); c.drawRect(box.left, box.bottom + 4f, box.right, box.bottom + bh * 0.06f, paint)
            paint.color = 0xFFB9AE90.toInt(); c.drawRect(box.left + bw * 0.45f, box.bottom + bh * 0.012f, box.right - bw * 0.04f, box.bottom + bh * 0.05f, paint)
            // navy name band and the lamp
            val band = RectF(body.left + bw * 0.03f, box.bottom + bh * 0.07f, body.right - bw * 0.03f, box.bottom + bh * 0.095f)
            paint.color = 0xFF27305A.toInt(); c.drawRect(band, paint)
            paint.color = 0xFF2A2A2A.toInt(); c.drawRect(band.left + bw * 0.33f, band.top - bh * 0.018f, band.left + bw * 0.345f, band.top - bh * 0.004f, paint)
            // keyboard recess
            paint.color = 0xFFC4B89A.toInt(); c.drawRoundRect(well.left - 8f, well.top - 6f, well.right + 8f, well.bottom + 8f, 10f, 10f, paint)
        } else {
            paint.shader = LinearGradient(0f, body.top, 0f, body.bottom, intArrayOf(0xFFD8D2C2.toInt(), 0xFFE8E3D6.toInt(), 0xFFBDB6A4.toInt()), floatArrayOf(0f, 0.2f, 1f), Shader.TileMode.CLAMP)
            c.drawRoundRect(body, bw * 0.02f, bw * 0.02f, paint); paint.shader = null
            // back vent strip and the black deck
            paint.color = 0xFF1E1E20.toInt(); c.drawRect(body.left + bw * 0.03f, body.top + bh * 0.015f, body.right - bw * 0.03f, body.top + bh * 0.06f, paint)
            val deck = RectF(body.left + bw * 0.025f, body.top + bh * 0.07f, body.right - bw * 0.025f, body.bottom - bh * 0.035f)
            paint.color = 0xFF1A1A1C.toInt(); c.drawRoundRect(deck, 8f, 8f, paint)
            // power slide
            paint.color = 0xFF0C0C0C.toInt(); c.drawRect(deck.right - bw * 0.2f, deck.top + bh * 0.03f, deck.right - bw * 0.12f, deck.top + bh * 0.1f, paint)
            paint.color = 0xFFDADADA.toInt(); c.drawRect(deck.right - bw * 0.15f, deck.top + bh * 0.04f, deck.right - bw * 0.13f, deck.top + bh * 0.09f, paint)
            text.color = 0xFFBFBFBF.toInt(); text.textSize = bh * 0.025f
            c.drawText("OFF   POWER   ON", deck.right - bw * 0.16f, deck.top + bh * 0.135f, text)
            c.drawText("BREAK", side[0].rect.centerX(), side[0].rect.top - bh * 0.012f, text)
        }
        for (k in all) drawKey(c, k)
    }

    private fun drawKey(c: Canvas, k: K) {
        val r = k.rect
        val down = k.down || k.code in latched
        val special = k.code == rst || (l3 && k.code == 0x60) || (!l3 && k.code == 80)
        val func = l3 && k.code in 0x50..0x54
        paint.color = 0xFF0C0C0C.toInt(); c.drawRoundRect(r.left, r.top + r.height() * 0.05f, r.right, r.bottom + r.height() * 0.04f, 6f, 6f, paint)
        val face = when {
            k.code == rst -> if (l3) 0xFF2E3238.toInt() else 0xFF0E0E0E.toInt()
            special -> 0xFFF08A1E.toInt()
            func -> 0xFF2E3644.toInt()
            l3 && (k.code in mods || (k.label.length > 1 && k.code != 0x00) || k.label in setOf("↑", "↓", "←", "→")) -> 0xFF333A46.toInt()
            l3 -> 0xFFEEE7D4.toInt()
            k.code in mods || (k.label.length > 1 && k.code != 44) -> 0xFF8E8676.toInt()
            else -> 0xFFF0D458.toInt()
        }
        paint.color = face
        if (down) paint.alpha = 170
        val off = if (down) r.height() * 0.04f else 0f
        c.drawRoundRect(r.left, r.top + off, r.right, r.bottom - r.height() * 0.04f + off, 6f, 6f, paint)
        paint.alpha = 255
        val light = face == 0xFFEEE7D4.toInt() || face == 0xFFF0D458.toInt() || face == 0xFFF08A1E.toInt()
        text.color = if (light) 0xFF222222.toInt() else 0xFFF2F2F0.toInt()
        val h = r.height()
        val lines = k.label.split("\n")
        if (k.top.isNotEmpty()) {
            text.textSize = h * 0.27f
            c.drawText(k.top, r.left + r.width() * 0.3f, r.top + h * 0.36f + off, text)
            text.textSize = h * 0.4f
            c.drawText(k.label, r.centerX(), r.top + h * 0.8f + off, text)
        } else {
            text.textSize = h * (if (lines.size > 1) 0.22f else if (k.label.length > 2) 0.28f else 0.42f)
            for ((i, l) in lines.withIndex())
                c.drawText(l, r.centerX(), r.centerY() + off + text.textSize * (0.36f + (i - (lines.size - 1) / 2f) * 1.1f), text)
        }
    }

    private fun keyDown(k: K) {
        performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
        if (k.code == rst) { onReset?.invoke(); return }
        if (k.code in mods) {
            if (k.code in latched) { latched.remove(k.code); onKey?.invoke(k.code, false) }
            else { latched.add(k.code); onKey?.invoke(k.code, true) }
            return
        }
        onKey?.invoke(k.code, true)
    }

    private fun keyUp(k: K) {
        if (k.code == rst || k.code in mods) return
        onKey?.invoke(k.code, false)
        // a latched modifier lasts for one key
        for (m in latched) onKey?.invoke(m, false)
        latched.clear()
    }

    // ---- the screen at another size (SkinFrame) ----
    override fun pictureArea(): RectF? = screen
    override fun controlAt(x: Float, y: Float): Boolean = all.any { it.rect.around(x, y, it.rect.height() * 0.1f) }

    @SuppressLint("ClickableViewAccessibility")
    override fun onTouchEvent(e: MotionEvent): Boolean {
        val i = e.actionIndex
        val id = e.getPointerId(i)
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN, MotionEvent.ACTION_POINTER_DOWN -> {
                val x = e.getX(i); val y = e.getY(i)
                if (tv.contains(x, y)) { if (e.actionMasked == MotionEvent.ACTION_DOWN) onMenu?.invoke(); return true }
                val k = all.firstOrNull { it.rect.contains(x, y) } ?: return true
                k.down = true; pointers[id] = k; keyDown(k); invalidate()
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_POINTER_UP -> {
                pointers.remove(id)?.let { it.down = false; keyUp(it); invalidate() }
            }
            MotionEvent.ACTION_CANCEL -> {
                for (k in pointers.values) { k.down = false; keyUp(k) }
                pointers.clear(); invalidate()
            }
        }
        return true
    }
}
