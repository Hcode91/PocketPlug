package com.hcode91.pocketplug

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.*
import android.view.HapticFeedbackConstants
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.View

/**
 * The BT Merlin M2105 under a small amber monitor, from a photo (no maker's name or logo): the long flat
 * expansion box with its two rows of vents, joined to an Acorn Electron, all in cream with cream keys. The
 * Electron's own layout: ESCAPE, the numbers, - and the left and right arrows, BREAK; FUNC, the letters, the up
 * and down arrows and COPY; CTRL, RETURN; SHIFT, SHIFT and DELETE; the space bar.
 *
 * Keys send keyEvent(line * 4 + bit) of MAME's LINE.0-13; 56 = BREAK. SHIFT, CTRL and FUNC latch
 * for the next key. Tap the monitor for the menu.
 */
@SuppressLint("ViewConstructor")
class ElectronView(ctx: Context, private val fw: Int, private val fh: Int) : View(ctx), SkinPicture {

    var onKey: ((Int, Boolean) -> Unit)? = null
    var onMenu: (() -> Unit)? = null

    private class K(val label: String, val code: Int, val units: Float = 1f, val top: String = "") {
        val rect = RectF(); var down = false
    }
    private val mods = setOf(53, 54, 55)
    private val rows: List<List<K>> = listOf(
        listOf(K("ESC", 52, 1f), K("1", 48, top = "!"), K("2", 44, top = "\""), K("3", 40, top = "#"), K("4", 36, top = "$"), K("5", 32, top = "%"),
            K("6", 28, top = "&"), K("7", 24, top = "'"), K("8", 20, top = "("), K("9", 16, top = ")"), K("0", 12, top = "@"), K("-", 8, top = "="),
            K("◀", 4), K("▶", 0), K("BREAK", 56, 1.15f)),
        listOf(K("", -100, 0.4f), K("FUNC", 53, 1.1f), K("Q", 49), K("W", 45), K("E", 41), K("R", 37), K("T", 33), K("Y", 29), K("U", 25), K("I", 21),
            K("O", 17), K("P", 13), K("▲", 9), K("▼", 5), K("COPY", 1, 1.1f)),
        listOf(K("", -100, 0.55f), K("CTRL", 54, 1.2f), K("A", 50), K("S", 46), K("D", 42), K("F", 38), K("G", 34), K("H", 30), K("J", 26), K("K", 22),
            K("L", 18), K(";", 14, top = "+"), K(":", 10, top = "*"), K("RETURN", 6, 1.8f)),
        listOf(K("", -100, 0.4f), K("SHIFT", 55, 1.6f), K("Z", 51), K("X", 47), K("C", 43), K("V", 39), K("B", 35), K("N", 31), K("M", 27),
            K(",", 23, top = "<"), K(".", 19, top = ">"), K("/", 15, top = "?"), K("SHIFT", 55, 1.6f), K("DEL", 7, 1.2f)),
        listOf(K("", -100, 3.4f), K("SPACE", 3, 8.2f), K("", -100, 3.4f)),
    )
    private val cursor = emptyList<K>()
    private val all = (rows.flatten() + cursor).filter { it.code != -100 }
    private val latched = HashSet<Int>()

    private val frame = Bitmap.createBitmap(fw, fh, Bitmap.Config.ARGB_8888)
    private val framePx = IntArray(fw * fh)
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val text = Paint(Paint.ANTI_ALIAS_FLAG).apply { textAlign = Paint.Align.CENTER; typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD) }
    private val smooth = Paint(Paint.FILTER_BITMAP_FLAG)
    private val tv = RectF(); private val screen = RectF(); private val body = RectF(); private val well = RectF()
    private val pointers = HashMap<Int, K>()

    fun updateFrame(px: IntArray) {
        if (px.size < framePx.size) return
        System.arraycopy(px, 0, framePx, 0, framePx.size)
        postInvalidate()
    }

    /** The key code for a hardware keyboard key, or -1. */
    fun physicalCode(keyCode: Int, event: KeyEvent): Int {
        val label = when (keyCode) {
            KeyEvent.KEYCODE_ENTER -> "RETURN"
            KeyEvent.KEYCODE_SPACE -> "SPACE"
            KeyEvent.KEYCODE_DEL -> "DEL"
            KeyEvent.KEYCODE_SHIFT_LEFT, KeyEvent.KEYCODE_SHIFT_RIGHT -> "SHIFT"
            KeyEvent.KEYCODE_CTRL_LEFT, KeyEvent.KEYCODE_CTRL_RIGHT -> "CTRL"
            KeyEvent.KEYCODE_ALT_LEFT, KeyEvent.KEYCODE_ALT_RIGHT, KeyEvent.KEYCODE_CAPS_LOCK -> "FUNC"
            KeyEvent.KEYCODE_ESCAPE -> "ESC"
            KeyEvent.KEYCODE_BREAK -> "BREAK"
            KeyEvent.KEYCODE_MOVE_END -> "COPY"
            KeyEvent.KEYCODE_DPAD_UP -> "▲"
            KeyEvent.KEYCODE_DPAD_DOWN -> "▼"
            KeyEvent.KEYCODE_DPAD_LEFT -> "◀"
            KeyEvent.KEYCODE_DPAD_RIGHT -> "▶"
            else -> {
                val ch = event.getUnicodeChar(0)
                if (ch <= 0) return -1
                ch.toChar().uppercaseChar().toString()
            }
        }
        return all.firstOrNull { it.label == label }?.code ?: -1
    }

    override fun onSizeChanged(w: Int, h: Int, ow: Int, oh: Int) {
        val tw = w * 0.86f; val th = tw * 0.7f
        tv.set((w - tw) / 2, h * 0.012f, (w + tw) / 2, h * 0.012f + th)
        val sh = th * 0.84f; val sw = sh * 4f / 3f   // 640 x 256 fills a 4:3 tube
        screen.set(tv.centerX() - sw / 2, tv.top + th * 0.06f, tv.centerX() + sw / 2, tv.top + th * 0.06f + sh)
        body.set(w * 0.01f, tv.bottom + h * 0.025f, w * 0.99f, h * 0.99f)
        val bw = body.width(); val bh = body.height()
        well.set(body.left + bw * 0.025f, body.top + bh * 0.3f, body.right - bw * 0.025f, body.bottom - bh * 0.05f)
        val mainUnits = rows.maxOf { r -> r.sumOf { it.units.toDouble() } }.toFloat()
        val unit = well.width() / (mainUnits + 0.2f)
        val rowH = well.height() / rows.size
        var y = well.top
        for (r in rows) {
            var x = well.left
            for (k in r) {
                k.rect.set(x + unit * 0.05f, y + rowH * 0.07f, x + k.units * unit - unit * 0.05f, y + rowH * 0.93f)
                x += k.units * unit
            }
            y += rowH
        }
        // the cursor cross, right of the main block, level with its last three rows
        val cx = well.left + (mainUnits + 1.9f) * unit; val cy = well.top + rowH * 4.5f
        val pos = listOf(0f to -1f, -1f to 0f, 1f to 0f, 0f to 1f)
        for ((i, k) in cursor.withIndex()) {
            val (dx, dy) = pos[i]
            val kx = cx + dx * unit * 1.05f; val ky = cy + dy * rowH * 0.95f
            k.rect.set(kx - unit * 0.48f, ky - rowH * 0.43f, kx + unit * 0.48f, ky + rowH * 0.43f)
        }
    }

    override fun onDraw(c: Canvas) {
        backdrop(c, 0xFF161618.toInt())
        // the monitor
        paint.shader = LinearGradient(0f, tv.top, 0f, tv.bottom, 0xFFD8D2C2.toInt(), 0xFFB8B2A2.toInt(), Shader.TileMode.CLAMP)
        c.drawRoundRect(tv, tv.width() * 0.04f, tv.width() * 0.04f, paint); paint.shader = null
        paint.color = 0xFF050505.toInt(); c.drawRoundRect(screen.left - 8f, screen.top - 8f, screen.right + 8f, screen.bottom + 8f, 16f, 16f, paint)
        frame.setPixels(framePx, 0, fw, 0, 0, fw, fh)
        c.drawBitmap(frame, null, screen, smooth)
        // the expansion box, the seam with its vents, and the keyboard
        val bw = body.width(); val bh = body.height()
        paint.shader = LinearGradient(0f, body.top, 0f, body.bottom, 0xFFDCD3B4.toInt(), 0xFFCFC5A3.toInt(), Shader.TileMode.CLAMP)
        c.drawRoundRect(body, bw * 0.015f, bw * 0.015f, paint); paint.shader = null
        val lip = body.top + bh * 0.17f; val seam = body.top + bh * 0.225f
        paint.color = 0xFFB4AA88.toInt()
        c.drawRect(body.left + bw * 0.06f, body.top, body.left + bw * 0.063f, seam, paint); c.drawRect(body.right - bw * 0.063f, body.top, body.right - bw * 0.06f, seam, paint)
        c.drawRect(body.left, lip, body.right, lip + bh * 0.004f, paint)
        paint.color = 0xFF8E8466.toInt(); c.drawRect(body.left, seam, body.right, seam + bh * 0.006f, paint)
        paint.color = 0xFF2E2A20.toInt()
        for (i in 0 until 9) for (x in floatArrayOf(body.left + bw * 0.075f, body.right - bw * 0.19f))
            c.drawRoundRect(x + i * bw * 0.013f, lip + bh * 0.014f, x + i * bw * 0.013f + bw * 0.007f, seam - bh * 0.008f, 3f, 3f, paint)
        for (k in all) drawKey(c, k)
    }

    private fun drawKey(c: Canvas, k: K) {
        val r = k.rect
        val down = k.down || k.code in latched
        paint.color = 0xFF9C9272.toInt(); c.drawRoundRect(r.left, r.top, r.right, r.bottom, 8f, 8f, paint)
        val off = if (down) r.height() * 0.05f else 0f
        paint.color = if (down) 0xFFC4B992.toInt() else 0xFFDCD3B4.toInt()
        c.drawRoundRect(r.left + r.height() * 0.02f, r.top + off, r.right - r.height() * 0.02f, r.bottom - r.height() * 0.08f + off, 8f, 8f, paint)
        paint.color = if (down) 0xFFD6CCA6.toInt() else 0xFFEBE3C8.toInt()
        c.drawRoundRect(r.left + r.height() * 0.06f, r.top + off + r.height() * 0.02f, r.right - r.height() * 0.06f, r.bottom - r.height() * 0.2f + off, 8f, 8f, paint)
        paint.alpha = 255
        text.color = 0xFF3A352A.toInt()
        val h = r.height()
        if (k.top.isNotEmpty()) {
            text.textSize = minOf(h * 0.27f, r.width() * 0.5f)
            c.drawText(k.top, r.centerX(), r.top + h * 0.36f + off, text)
            text.textSize = minOf(h * 0.32f, r.width() * 0.55f)
            c.drawText(k.label, r.centerX(), r.top + h * 0.7f + off, text)
        } else {
            text.textSize = minOf(h * 0.36f, r.width() * (if (k.label.length > 1) 1.35f / k.label.length else 0.6f))
            if (k.code != 3) c.drawText(k.label, r.centerX(), r.centerY() - h * 0.05f + off + text.textSize * 0.36f, text)
        }
    }

    private fun keyDown(k: K) {
        performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
        if (k.code in mods) {
            if (k.code in latched) { latched.remove(k.code); onKey?.invoke(k.code, false) }
            else { latched.add(k.code); onKey?.invoke(k.code, true) }
            return
        }
        onKey?.invoke(k.code, true)
    }

    private fun keyUp(k: K) {
        if (k.code in mods) return
        onKey?.invoke(k.code, false)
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
