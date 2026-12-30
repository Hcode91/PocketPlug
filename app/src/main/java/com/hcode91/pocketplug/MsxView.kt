package com.hcode91.pocketplug

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.*
import android.view.HapticFeedbackConstants
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.View

/**
 * An MSX1 computer under a small monitor, drawn from a photo of the Bruc 100 (no maker's name or
 * logo): the long cream keyboard case with a blue line along its top, cream keys with the darker
 * beige ones for the function and editing keys (F1-F5 with F6-F10 printed above them, STOP, SELECT,
 * HOME, INS, DEL), the main block with RETURN, CTRL, SHIFT, CAPS, GRAPH and CODE, and the cursor keys
 * on the right. The real case's number pad and editing block are left off to keep the keys big
 * enough to hit on a phone.
 *
 * Keys send keyEvent(code, down) with code = row * 8 + bit of MAME's KEY0-KEY8. SHIFT, CTRL, GRAPH
 * and CODE latch for the next key. Tap the TV for the menu.
 */
@SuppressLint("ViewConstructor")
class MsxView(ctx: Context, private val fw: Int, private val fh: Int) : View(ctx), SkinPicture {

    var onKey: ((Int, Boolean) -> Unit)? = null
    var onMenu: (() -> Unit)? = null

    private class K(val label: String, val code: Int, val units: Float = 1f, val top: String = "") {
        val rect = RectF(); var down = false
    }
    private val mods = setOf(48, 49, 50, 52)
    private val rows: List<List<K>> = listOf(
        listOf(K("F1", 53, 1.6f, top = "F6"), K("F2", 54, 1.6f, top = "F7"), K("F3", 55, 1.6f, top = "F8"), K("F4", 56, 1.6f, top = "F9"), K("F5", 57, 1.6f, top = "F10"), K("", -100, 0.6f),
            K("STOP", 60, 1.3f), K("SELECT", 62, 1.4f), K("HOME", 65, 1.3f), K("INS", 66), K("DEL", 67)),
        listOf(K("ESC", 58), K("1", 1, top = "!"), K("2", 2, top = "@"), K("3", 3, top = "#"), K("4", 4, top = "$"), K("5", 5, top = "%"),
            K("6", 6, top = "^"), K("7", 7, top = "&"), K("8", 8, top = "*"), K("9", 9, top = "("), K("0", 0, top = ")"), K("-", 10, top = "_"),
            K("=", 11, top = "+"), K("\\", 12, top = "|"), K("BS", 61)),
        listOf(K("TAB", 59, 1.4f), K("Q", 38), K("W", 44), K("E", 26), K("R", 39), K("T", 41), K("Y", 46), K("U", 42), K("I", 30),
            K("O", 36), K("P", 37), K("[", 13, top = "{"), K("]", 14, top = "}"), K("RETURN", 63, 1.6f)),
        listOf(K("CTRL", 49, 1.7f), K("A", 22), K("S", 40), K("D", 25), K("F", 27), K("G", 28), K("H", 29), K("J", 31), K("K", 32),
            K("L", 33), K(";", 15, top = ":"), K("'", 16, top = "\""), K("`", 17, top = "~"), K("", -100, 1.3f)),
        listOf(K("SHIFT", 48, 2.1f), K("Z", 47), K("X", 45), K("C", 24), K("V", 43), K("B", 23), K("N", 35), K("M", 34),
            K(",", 18, top = "<"), K(".", 19, top = ">"), K("/", 20, top = "?"), K("DEAD", 21), K("SHIFT", 48, 1.9f)),
        listOf(K("CAPS", 51, 1.5f), K("GRAPH", 50, 1.6f), K("SPACE", 64, 7.4f), K("CODE", 52, 1.6f), K("", -100, 2.9f)),
    )
    private val cursor = listOf(K("▲", 69), K("◀", 68), K("▶", 71), K("▼", 70))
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
            KeyEvent.KEYCODE_DEL -> "BS"
            KeyEvent.KEYCODE_FORWARD_DEL -> "DEL"
            KeyEvent.KEYCODE_TAB -> "TAB"
            KeyEvent.KEYCODE_SHIFT_LEFT, KeyEvent.KEYCODE_SHIFT_RIGHT -> "SHIFT"
            KeyEvent.KEYCODE_CTRL_LEFT, KeyEvent.KEYCODE_CTRL_RIGHT -> "CTRL"
            KeyEvent.KEYCODE_ALT_LEFT -> "GRAPH"
            KeyEvent.KEYCODE_ALT_RIGHT -> "CODE"
            KeyEvent.KEYCODE_CAPS_LOCK -> "CAPS"
            KeyEvent.KEYCODE_ESCAPE -> "ESC"
            KeyEvent.KEYCODE_BREAK -> "STOP"
            KeyEvent.KEYCODE_MOVE_HOME -> "HOME"
            KeyEvent.KEYCODE_INSERT -> "INS"
            KeyEvent.KEYCODE_DPAD_UP -> "▲"
            KeyEvent.KEYCODE_DPAD_DOWN -> "▼"
            KeyEvent.KEYCODE_DPAD_LEFT -> "◀"
            KeyEvent.KEYCODE_DPAD_RIGHT -> "▶"
            in KeyEvent.KEYCODE_F1..KeyEvent.KEYCODE_F5 -> "F${keyCode - KeyEvent.KEYCODE_F1 + 1}"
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
        val sh = th * 0.84f; val sw = sh * fw / fh
        screen.set(tv.centerX() - sw / 2, tv.top + th * 0.06f, tv.centerX() + sw / 2, tv.top + th * 0.06f + sh)
        body.set(w * 0.01f, tv.bottom + h * 0.025f, w * 0.99f, h * 0.99f)
        val bw = body.width(); val bh = body.height()
        well.set(body.left + bw * 0.025f, body.top + bh * 0.16f, body.right - bw * 0.025f, body.bottom - bh * 0.05f)
        val mainUnits = rows.maxOf { r -> r.sumOf { it.units.toDouble() } }.toFloat()
        val unit = well.width() / (mainUnits + 3.4f)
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
        backdrop(c, 0xFF1A1A1C.toInt())
        // the little grey monitor with its row of small buttons
        paint.shader = LinearGradient(0f, tv.top, 0f, tv.bottom, 0xFFB8BCC2.toInt(), 0xFF8A8E94.toInt(), Shader.TileMode.CLAMP)
        c.drawRoundRect(tv, tv.width() * 0.04f, tv.width() * 0.04f, paint); paint.shader = null
        paint.color = 0xFF050505.toInt(); c.drawRoundRect(screen.left - 8f, screen.top - 8f, screen.right + 8f, screen.bottom + 8f, 16f, 16f, paint)
        frame.setPixels(framePx, 0, fw, 0, 0, fw, fh)
        c.drawBitmap(frame, null, screen, smooth)
        val by = (screen.bottom + 8f + tv.bottom) / 2
        paint.color = 0xFF3A3C40.toInt()
        for (i in 0 until 4) c.drawRoundRect(tv.left + tv.width() * (0.2f + i * 0.07f), by - 8f, tv.left + tv.width() * (0.25f + i * 0.07f), by + 8f, 4f, 4f, paint)
        paint.color = 0xFFE8D84A.toInt(); c.drawCircle(tv.left + tv.width() * 0.62f, by, 7f, paint)
        // keyboard case: cream with a blue line along the top
        val bw = body.width(); val bh = body.height()
        paint.shader = LinearGradient(0f, body.top, 0f, body.bottom, 0xFFF2EFE6.toInt(), 0xFFDCD8CC.toInt(), Shader.TileMode.CLAMP)
        c.drawRoundRect(body, bw * 0.02f, bw * 0.02f, paint); paint.shader = null
        paint.color = 0xFF4A8AD8.toInt(); c.drawRect(body.left + bw * 0.03f, body.top + bh * 0.06f, body.right - bw * 0.03f, body.top + bh * 0.075f, paint)
        paint.color = 0xFF2A5AA8.toInt(); c.drawRect(body.right - bw * 0.16f, body.top + bh * 0.03f, body.right - bw * 0.09f, body.top + bh * 0.075f, paint)
        paint.color = 0xFFC8C2B2.toInt(); c.drawRoundRect(well.left - 6f, well.top - 6f, well.right + 6f, well.bottom + 6f, 10f, 10f, paint)
        for (k in all) drawKey(c, k)
    }

    private fun drawKey(c: Canvas, k: K) {
        val r = k.rect
        val down = k.down || k.code in latched
        val grey = (k.label.length > 1 && k.code != 64 && k.code !in 53..57) || k.code in 68..71
        paint.color = 0xFF8A8474.toInt(); c.drawRoundRect(r.left, r.top + r.height() * 0.05f, r.right, r.bottom + r.height() * 0.04f, 6f, 6f, paint)
        val face = if (grey || k.code in 53..57) 0xFFDCD3BE.toInt() else 0xFFF1EBDA.toInt()
        paint.color = face
        if (down) paint.alpha = 170
        val off = if (down) r.height() * 0.04f else 0f
        c.drawRoundRect(r.left, r.top + off, r.right, r.bottom - r.height() * 0.04f + off, 6f, 6f, paint)
        paint.alpha = 255
        text.color = 0xFF2A2A2A.toInt()
        val h = r.height()
        if (k.top.isNotEmpty()) {
            text.textSize = h * 0.27f
            c.drawText(k.top, r.left + r.width() * 0.3f, r.top + h * 0.36f + off, text)
            text.textSize = h * (if (k.label.length > 1) 0.3f else 0.38f)
            c.drawText(k.label, r.centerX(), r.top + h * 0.8f + off, text)
        } else {
            text.textSize = h * (if (k.label.length > 4) 0.24f else if (k.label.length > 2) 0.28f else 0.42f)
            c.drawText(k.label, r.centerX(), r.centerY() + off + text.textSize * 0.36f, text)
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
