package com.hcode91.pocketplug

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.*
import android.view.HapticFeedbackConstants
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.View
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min

/** Input bits of the Nintendo DS / DSi core (cores/nds/nds.h). */
object DsBits {
    const val A = 0x001; const val B = 0x002; const val SELECT = 0x004; const val START = 0x008
    const val RIGHT = 0x010; const val LEFT = 0x020; const val UP = 0x040; const val DOWN = 0x080
    const val R = 0x100; const val L = 0x200; const val X = 0x400; const val Y = 0x800
    /** blow into the microphone */
    const val BLOW = 0x1000
    const val LID = 0x2000

    fun keyBit(code: Int): Int = when (code) {
        KeyEvent.KEYCODE_DPAD_UP, KeyEvent.KEYCODE_W -> UP
        KeyEvent.KEYCODE_DPAD_DOWN, KeyEvent.KEYCODE_S -> DOWN
        KeyEvent.KEYCODE_DPAD_LEFT, KeyEvent.KEYCODE_A -> LEFT
        KeyEvent.KEYCODE_DPAD_RIGHT, KeyEvent.KEYCODE_D -> RIGHT
        // by position, as on the console: A right, B bottom, X top, Y left
        KeyEvent.KEYCODE_BUTTON_B, KeyEvent.KEYCODE_L -> A
        KeyEvent.KEYCODE_BUTTON_A, KeyEvent.KEYCODE_K -> B
        KeyEvent.KEYCODE_BUTTON_Y, KeyEvent.KEYCODE_I -> X
        KeyEvent.KEYCODE_BUTTON_X, KeyEvent.KEYCODE_J -> Y
        KeyEvent.KEYCODE_BUTTON_L1, KeyEvent.KEYCODE_Q -> L
        KeyEvent.KEYCODE_BUTTON_R1, KeyEvent.KEYCODE_E -> R
        KeyEvent.KEYCODE_BUTTON_START, KeyEvent.KEYCODE_ENTER -> START
        KeyEvent.KEYCODE_BUTTON_SELECT, KeyEvent.KEYCODE_SHIFT_RIGHT -> SELECT
        KeyEvent.KEYCODE_BUTTON_L2, KeyEvent.KEYCODE_M -> BLOW
        else -> 0
    }
}

/**
 * The Nintendo DS and DSi: a clamshell with a screen in each half. [part] says which of the screens this
 * view shows: both on a phone; on a device with two displays each gets its own, the lower one with the
 * stylus (and the buttons, unless the device has real ones).
 *
 * Normally there is no console around them: both screens are the same size and as big as they go, one above
 * the other or, held sideways, next to each other, with see-through buttons in the room that's left (and over
 * the picture where there is none). [stretch] gives each screen exactly half of the display. [layout] can also
 * make one screen larger, or draw the console: the DSi matt black, the DS silver, without name or logo.
 * With [pads] off (a gamepad, or a stylus game) only the menu key and the key that brings the buttons back stay.
 */
class DsView(ctx: Context, private val dsi: Boolean, private val part: Part = Part.BOTH) : View(ctx) {
    enum class Part { BOTH, TOP, BOTTOM }

    companion object {
        val LAYOUTS = arrayOf("Full screen, both the same size", "With the console around them", "Large upper screen (sideways)", "Large lower screen (sideways)")
        const val W = 256
        const val H = 192
    }

    var onInput: ((Int) -> Unit)? = null
    /** the stylus at a pixel of the lower screen; x < 0: lifted */
    var onStylus: ((Float, Float) -> Unit)? = null
    var onMenu: (() -> Unit)? = null
    var externalMask = 0
        set(v) { if (field != v) { field = v; postInvalidate() } }
    /** the buttons on the screen */
    var pads = true
        set(v) { field = v; arrange(); invalidate() }
    /** index into [LAYOUTS] */
    var layout = 0
        set(v) { field = v; arrange(); invalidate() }
    /** the two screens fill the display completely, half each, whatever that does to their shape */
    var stretch = false
        set(v) { field = v; arrange(); invalidate() }
    /** the key that shows and hides the buttons */
    var onPads: (() -> Unit)? = null
    var smoothing = false
        set(v) { field = v; invalidate() }

    private val upper = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888).apply { eraseColor(Color.BLACK) }
    private val lower = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888).apply { eraseColor(Color.BLACK) }
    private val px = IntArray(W * H * 2)

    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val line = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    private val text = Paint(Paint.ANTI_ALIAS_FLAG).apply { textAlign = Paint.Align.CENTER; typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD) }
    private val picture = Paint()

    // where things are; an empty rectangle is not shown
    private val top = RectF()
    private val bottom = RectF()
    private val hinge = RectF()
    private val lid = RectF()
    private val base = RectF()
    private val dpad = PointF(); private var dpadR = 0f
    private val face = Array(4) { PointF() }; private var faceR = 0f    // A right, B bottom, X top, Y left
    private val shoulderL = RectF(); private val shoulderR = RectF()
    private val start = PointF(); private val select = PointF(); private var smallR = 0f
    private val blow = RectF(); private val menu = RectF(); private val toggle = RectF()
    /** the console is drawn (else: see-through buttons on black) */
    private var shell = true

    private val body = if (dsi) 0xFF1D1E21.toInt() else 0xFFB9BDC6.toInt()
    private val bodyLight = if (dsi) 0xFF2B2D31.toInt() else 0xFFD0D3DA.toInt()
    private val edge get() = if (!shell) 0xFF8A9099.toInt() else if (dsi) 0xFF3C3F45.toInt() else 0xFF8D919B.toInt()
    private val key get() = if (!shell) 0xFF3A3E46.toInt() else if (dsi) 0xFF0F1012.toInt() else 0xFFE4E6EA.toInt()
    private val keyText get() = if (!shell) Color.WHITE else if (dsi) 0xFFC9CCD2.toInt() else 0xFF5A5E68.toInt()

    fun updateFrame(p: IntArray) {
        if (p.size < px.size) return
        synchronized(px) { System.arraycopy(p, 0, px, 0, px.size) }
        postInvalidateOnAnimation()
    }

    override fun onSizeChanged(w: Int, h: Int, ow: Int, oh: Int) = arrange()

    // ---- each screen where the player wants it (ScreenEditor) ----

    /** one of the two screens, to be moved and resized on its own */
    inner class Slot(private val r: RectF, private val name: String) : ResizableScreen {
        /** the place belongs to one way of arranging the screens */
        val mode get() = "ds${if (part == Part.BOTH) layout else part.ordinal + 10}_$name"
        override var placeOf: ((wide: Boolean) -> RectF?)? = null
        override val host: View get() = this@DsView
        override fun pictureNow() = RectF(r)
        override fun placeChanged() { arrange(); invalidate() }
        val shown get() = !r.isEmpty
        internal fun apply(): Boolean {
            if (r.isEmpty) return false
            r.set(placed(placeOf?.invoke(width > height) ?: return false, width.toFloat(), height.toFloat()))
            return true
        }
    }
    val topSlot = Slot(top, "top")
    val bottomSlot = Slot(bottom, "bottom")
    /** a screen has been moved: it may lie under the buttons */
    private var moved = false

    // ---- layout ----

    /** What a way of arranging the screens gives: the upper and the lower one, relative to nothing yet. */
    private fun screens(area: RectF, how: Int, space: Float = -1f): Pair<RectF, RectF> {
        val aw = area.width(); val ah = area.height(); val gap = if (space >= 0) space else min(aw, ah) * 0.02f
        fun at(cx: Float, cy: Float, sw: Float) = RectF(cx - sw / 2, cy - sw * 0.375f, cx + sw / 2, cy + sw * 0.375f)
        val cx = area.centerX(); val cy = area.centerY()
        if (part != Part.BOTH) {
            val s = at(cx, cy, min(aw, ah / 0.75f))
            return if (part == Part.TOP) s to RectF() else RectF() to s
        }
        return when (how) {
            1 -> { val hg = if (space >= 0) gap else gap * 2.5f; val sw = min(aw, (ah - hg) / 1.5f); at(cx, cy - hg / 2 - sw * 0.375f, sw) to at(cx, cy + hg / 2 + sw * 0.375f, sw) }
            2 -> { val sw = min((aw - gap) / 2, ah / 0.75f); at(cx - gap / 2 - sw / 2, cy, sw) to at(cx + gap / 2 + sw / 2, cy, sw) }
            else -> {
                val big = min(ah / 0.75f, (aw - gap) * 0.7f)
                val small = min(aw - gap - big, big * 0.7f)
                val l = cx - (big + gap + small) / 2
                val b = at(l + big / 2, cy, big)
                val s = at(l + big + gap + small / 2, cy - big * 0.375f + small * 0.375f, small)
                if (how == 3) b to s else s to b
            }
        }
    }

    private fun arrange() {
        arrangeAll()
        moved = false
        if (width > 0 && height > 0) for (s in arrayOf(topSlot, bottomSlot)) if (s.apply()) moved = true
    }

    private fun arrangeAll() {
        val w = width.toFloat(); val h = height.toFloat()
        if (w <= 0 || h <= 0) return
        for (r in arrayOf(top, bottom, hinge, lid, base, shoulderL, shoulderR, blow, menu, toggle)) r.setEmpty()
        dpadR = 0f; faceR = 0f; smallR = 0f
        val m = min(w, h)
        val pad = m * 0.02f
        val buttons = pads && part != Part.TOP
        shell = buttons && (layout == 1 || part == Part.BOTTOM)
        if (part == Part.BOTH && layout != 1) { full(w, h, m, buttons); return }
        if (!buttons) {
            val how = if (w > h) 2 else 1
            val (t, b) = screens(RectF(pad / 2, pad / 2, w - pad / 2, h - pad / 2), if (h > w) 1 else how)
            top.set(t); bottom.set(b)
            val r = max(m * 0.045f, 26f)
            // the menu key in a corner off the touch screen; with two displays the other one has it
            if (part != Part.BOTTOM) for ((x, y) in listOf(w - r * 2.4f to h - r * 2.4f, r * 0.4f to h - r * 2.4f, w - r * 2.4f to r * 0.4f, r * 0.4f to r * 0.4f)) {
                menu.set(x, y, x + r * 2f, y + r * 2f)
                if (!RectF.intersects(menu, bottom)) break
            }
            return
        }
        // the buttons below the screens, or at both sides: whichever leaves the bigger picture
        val underH = min(w * 0.66f, h * 0.42f)
        val under = screens(RectF(pad * 2, pad * 2, w - pad * 2, h - underH), 1)
        val sideW = min(h * 0.46f, w * 0.27f)
        val side = screens(RectF(sideW, pad, w - sideW, h - pad), 1)
        fun area(p: Pair<RectF, RectF>) = p.first.width() * p.first.height() + p.second.width() * p.second.height()
        val sideways = if (part == Part.BOTH) w > h * 1.15f else area(side) > area(under)
        val (t, b) = if (sideways) side else under
        top.set(t); bottom.set(b)

        if (!sideways) {
            if (part == Part.BOTH) {
                val g = b.top - t.bottom
                hinge.set(pad, t.bottom + g * 0.12f, w - pad, b.top - g * 0.12f)
                lid.set(pad, t.top - pad * 1.5f, w - pad, hinge.centerY())
                base.set(pad, hinge.centerY(), w - pad, h - pad)
            } else base.set(pad, pad, w - pad, h - pad)
            val y0 = b.bottom; val uh = h - pad - y0
            val sh = uh * 0.15f
            shoulderL.set(pad * 2.5f, y0 + uh * 0.05f, w * 0.27f, y0 + uh * 0.05f + sh)
            shoulderR.set(w * 0.73f, shoulderL.top, w - pad * 2.5f, shoulderL.bottom)
            menu.set(w * 0.52f, shoulderL.top, w * 0.70f, shoulderL.bottom)
            blow.set(w * 0.30f, shoulderL.top, w * 0.48f, shoulderL.bottom)
            val cy = y0 + uh * 0.60f
            dpadR = min(w * 0.17f, uh * 0.33f)
            dpad.set(w * 0.22f, cy)
            placeFace(w * 0.78f, cy, dpadR)
            smallR = dpadR * 0.23f
            select.set(w * 0.44f, y0 + uh * 0.84f); start.set(w * 0.56f, y0 + uh * 0.84f)
        } else {
            base.set(pad / 2, pad / 2, w - pad / 2, h - pad / 2)
            val cw = min(t.left.takeIf { !t.isEmpty } ?: b.left, b.left.takeIf { !b.isEmpty } ?: t.left)
            val c = max(cw, sideW * 0.8f)
            val sh = h * 0.12f
            shoulderL.set(pad * 1.5f, pad * 1.5f, c - pad, pad * 1.5f + sh)
            shoulderR.set(w - c + pad, pad * 1.5f, w - pad * 1.5f, pad * 1.5f + sh)
            dpadR = min(c * 0.42f, h * 0.23f)
            dpad.set(c / 2, h * 0.52f)
            placeFace(w - c / 2, h * 0.52f, dpadR)
            smallR = dpadR * 0.24f
            select.set(w - c * 0.70f, h * 0.89f); start.set(w - c * 0.30f, h * 0.89f)
            menu.set(c * 0.10f, h * 0.84f, c * 0.47f, h * 0.95f)
            blow.set(c * 0.53f, h * 0.84f, c * 0.90f, h * 0.95f)
        }
    }

    /** Both screens as large as they go, the buttons in what is left or over the picture. */
    private fun full(w: Float, h: Float, m: Float, buttons: Boolean) {
        val wide = w > h
        val gap = m * 0.006f
        if (stretch && layout == 0) {
            if (wide) { top.set(0f, 0f, w / 2 - gap / 2, h); bottom.set(w / 2 + gap / 2, 0f, w, h) }
            else { top.set(0f, 0f, w, h / 2 - gap / 2); bottom.set(0f, h / 2 + gap / 2, w, h) }
        } else {
            val (t, b) = screens(RectF(0f, 0f, w, h), if (!wide) 1 else if (layout == 2) 3 else if (layout == 3) 4 else 2, gap)
            // to the top, so what is left over is one piece for the buttons
            val up = if (buttons) min(t.top, b.top) else 0f
            t.offset(0f, -up); b.offset(0f, -up)
            top.set(t); bottom.set(b)
        }
        val k = m * 0.085f     // a small key
        fun key(r: RectF, cx: Float, cy: Float, kw: Float = 1f) = r.set(cx - k * kw / 2, cy - k / 2, cx + k * kw / 2, cy + k / 2)
        if (!buttons) {
            // the corner away from the touch screen
            val x = if (wide) k * 0.8f else w - k * 0.8f
            val y = if (wide || !RectF.intersects(RectF(w - k * 3f, h - k * 1.6f, w, h), bottom)) h - k * 0.8f else k * 0.8f
            val d = if (wide) 1 else -1
            key(menu, x, y); key(toggle, x + d * k * 1.25f, y)
            return
        }
        if (wide) {
            dpadR = h * 0.17f
            dpad.set(dpadR * 1.2f, h - dpadR * 1.2f)
            placeFace(w - dpadR * 1.2f, h - dpadR * 1.2f, dpadR)
            smallR = k * 0.42f
            val y = h - k * 0.8f
            val l = dpadR * 2.5f; val r = w - l; val sw = min(k * 2.4f, (r - l) * 0.17f)
            shoulderL.set(l, y - k * 0.6f, l + sw, y + k * 0.6f); shoulderR.set(r - sw, y - k * 0.6f, r, y + k * 0.6f)
            val a = shoulderL.right; val span = shoulderR.left - a
            key(menu, a + span * 0.12f, y); key(toggle, a + span * 0.30f, y); key(blow, a + span * 0.50f, y, 1.3f)
            select.set(a + span * 0.72f, y + k * 0.15f); start.set(a + span * 0.90f, y + k * 0.15f)
        } else {
            // at least this much, over the lower screen's end if need be
            val uh = max(h - bottom.bottom, w * 0.52f)
            val y0 = h - uh; val sh = min(uh * 0.17f, w * 0.12f); val y = y0 + uh * 0.03f
            shoulderL.set(w * 0.02f, y, w * 0.25f, y + sh); shoulderR.set(w * 0.75f, y, w * 0.98f, y + sh)
            blow.set(w * 0.28f, y, w * 0.42f, y + sh); menu.set(w * 0.44f, y, w * 0.56f, y + sh); toggle.set(w * 0.58f, y, w * 0.72f, y + sh)
            dpadR = min(w * 0.19f, uh * 0.35f)
            val cy = y0 + sh + uh * 0.05f + (uh - sh - uh * 0.05f) / 2
            dpad.set(w * 0.22f, cy); placeFace(w * 0.78f, cy, dpadR)
            smallR = dpadR * 0.23f
            select.set(w * 0.44f, h - uh * 0.12f); start.set(w * 0.56f, h - uh * 0.12f)
        }
    }

    private fun placeFace(cx: Float, cy: Float, r: Float) {
        faceR = r * 0.36f
        val d = r * 0.68f
        face[0].set(cx + d, cy); face[1].set(cx, cy + d); face[2].set(cx, cy - d); face[3].set(cx - d, cy)
    }

    // ---- drawing ----

    override fun onDraw(c: Canvas) {
        c.drawColor(if (!shell) Color.BLACK else if (dsi) 0xFF08090A.toInt() else 0xFF14161B.toInt())
        val held = mask or externalMask
        val m = min(width, height).toFloat()
        if (!lid.isEmpty) shell(c, lid, m * 0.05f)
        if (!base.isEmpty) shell(c, base, m * 0.05f)
        if (!hinge.isEmpty) hinge(c)
        synchronized(px) {
            upper.setPixels(px, 0, W, 0, 0, W, H)
            lower.setPixels(px, W * H, W, 0, 0, W, H)
        }
        picture.isFilterBitmap = smoothing
        screen(c, upper, top, m); screen(c, lower, bottom, m)
        // over the picture the buttons are see-through
        val layer = if (pads && ((!shell && part == Part.BOTH) || moved)) c.saveLayerAlpha(0f, 0f, width.toFloat(), height.toFloat(), 150) else -1
        if (dpadR > 0) cross(c, held)
        if (faceR > 0) {
            val names = arrayOf("A", "B", "X", "Y"); val bits = intArrayOf(DsBits.A, DsBits.B, DsBits.X, DsBits.Y)
            for (i in 0..3) round(c, face[i], faceR, names[i], held and bits[i] != 0)
        }
        if (smallR > 0) {
            small(c, select, "SELECT", held and DsBits.SELECT != 0); small(c, start, "START", held and DsBits.START != 0)
        }
        pill(c, shoulderL, "L", held and DsBits.L != 0); pill(c, shoulderR, "R", held and DsBits.R != 0)
        pill(c, blow, "MIC", held and DsBits.BLOW != 0)
        if (dpadR > 0) { pill(c, menu, "≡", false); pill(c, toggle, "HIDE", false) }
        else for ((r, s) in listOf(menu to "≡", toggle to "✚")) if (!r.isEmpty) {
            paint.color = 0x66000000; c.drawOval(r, paint)
            text.color = 0x99FFFFFF.toInt(); text.textSize = r.height() * 0.6f
            c.drawText(s, r.centerX(), r.centerY() + text.textSize * 0.35f, text)
        }
        if (layer >= 0) c.restoreToCount(layer)
    }

    private fun shell(c: Canvas, r: RectF, rad: Float) {
        paint.shader = LinearGradient(0f, r.top, 0f, r.bottom, bodyLight, body, Shader.TileMode.CLAMP)
        c.drawRoundRect(r, rad, rad, paint)
        paint.shader = null
        line.color = edge; line.strokeWidth = rad * 0.06f
        c.drawRoundRect(r, rad, rad, line)
    }

    private fun hinge(c: Canvas) {
        val rad = hinge.height() / 2
        paint.shader = LinearGradient(0f, hinge.top, 0f, hinge.bottom, intArrayOf(edge, body, edge), null, Shader.TileMode.CLAMP)
        c.drawRoundRect(hinge, rad, rad, paint)
        paint.shader = null
        line.color = 0x55000000; line.strokeWidth = rad * 0.12f
        for (f in floatArrayOf(0.2f, 0.8f)) { val x = hinge.left + hinge.width() * f; c.drawLine(x, hinge.top, x, hinge.bottom, line) }
        // the lights: power, and on the DSi charging and wireless
        val lights = if (dsi) intArrayOf(0xFF3B4048.toInt(), 0xFF3B4048.toInt(), 0xFF56B7FF.toInt()) else intArrayOf(0xFF58D858.toInt())
        for ((i, col) in lights.withIndex()) { paint.color = col; c.drawCircle(hinge.left + hinge.width() * (0.86f + i * 0.035f), hinge.centerY(), rad * 0.28f, paint) }
    }

    private fun screen(c: Canvas, b: Bitmap, r: RectF, m: Float) {
        if (r.isEmpty) return
        if (shell) {
            val e = m * 0.014f
            paint.color = 0xFF050506.toInt()
            c.drawRoundRect(r.left - e, r.top - e, r.right + e, r.bottom + e, e, e, paint)
        }
        c.drawBitmap(b, null, r, picture)
    }

    private fun cross(c: Canvas, held: Int) {
        val r = dpadR; val a = r * 0.34f
        paint.color = if (shell) 0x40000000 else 0x20000000; c.drawCircle(dpad.x, dpad.y, r * 1.08f, paint)
        val p = Path().apply {
            addRoundRect(dpad.x - a, dpad.y - r, dpad.x + a, dpad.y + r, a * 0.3f, a * 0.3f, Path.Direction.CW)
            val q = Path().apply { addRoundRect(dpad.x - r, dpad.y - a, dpad.x + r, dpad.y + a, a * 0.3f, a * 0.3f, Path.Direction.CW) }
            op(q, Path.Op.UNION)
        }
        paint.color = key; c.drawPath(p, paint)
        line.color = edge; line.strokeWidth = r * 0.025f; c.drawPath(p, line)
        val t = r * 0.13f
        val dirs = arrayOf(Triple(0f, -1f, DsBits.UP), Triple(0f, 1f, DsBits.DOWN), Triple(-1f, 0f, DsBits.LEFT), Triple(1f, 0f, DsBits.RIGHT))
        for ((dx, dy, bit) in dirs) {
            val x = dpad.x + dx * r * 0.72f; val y = dpad.y + dy * r * 0.72f
            paint.color = if (held and bit != 0) 0xFF56B7FF.toInt() else keyText
            val tri = Path().apply {
                moveTo(x + dx * t, y + dy * t); lineTo(x - dx * t * 0.6f + dy * t, y - dy * t * 0.6f + dx * t)
                lineTo(x - dx * t * 0.6f - dy * t, y - dy * t * 0.6f - dx * t); close()
            }
            c.drawPath(tri, paint)
        }
    }

    private fun round(c: Canvas, p: PointF, r: Float, s: String, on: Boolean) {
        paint.color = 0x40000000; c.drawCircle(p.x, p.y + r * 0.06f, r * 1.12f, paint)
        paint.color = if (on) 0xFF56B7FF.toInt() else key; c.drawCircle(p.x, p.y, r, paint)
        line.color = edge; line.strokeWidth = r * 0.06f; c.drawCircle(p.x, p.y, r, line)
        text.color = if (on) Color.BLACK else keyText; text.textSize = r * 0.95f
        c.drawText(s, p.x, p.y + text.textSize * 0.35f, text)
    }

    private fun small(c: Canvas, p: PointF, s: String, on: Boolean) {
        paint.color = if (on) 0xFF56B7FF.toInt() else key; c.drawCircle(p.x, p.y, smallR, paint)
        line.color = edge; line.strokeWidth = smallR * 0.1f; c.drawCircle(p.x, p.y, smallR, line)
        text.color = keyText; text.textSize = smallR * 0.75f
        c.drawText(s, p.x, p.y - smallR * 1.35f, text)
    }

    private fun pill(c: Canvas, r: RectF, s: String, on: Boolean) {
        if (r.isEmpty) return
        val rad = r.height() * 0.38f
        paint.color = if (on) 0xFF56B7FF.toInt() else key; c.drawRoundRect(r, rad, rad, paint)
        line.color = edge; line.strokeWidth = r.height() * 0.03f; c.drawRoundRect(r, rad, rad, line)
        text.color = if (on) Color.BLACK else keyText; text.textSize = min(r.height() * if (s.length > 1) 0.36f else 0.5f, r.width() * if (s.length > 1) 0.26f else 0.6f)
        c.drawText(s, r.centerX(), r.centerY() + text.textSize * 0.35f, text)
    }

    // ---- touch ----

    private var stylus = -1
    private val fingers = HashMap<Int, Int>()
    private var mask = 0

    private fun hit(r: RectF, x: Float, y: Float, grow: Float) = !r.isEmpty && x >= r.left - grow && x <= r.right + grow && y >= r.top - grow && y <= r.bottom + grow

    private fun buttonsAt(x: Float, y: Float): Int {
        if (dpadR > 0) {
            val dx = x - dpad.x; val dy = y - dpad.y; val d = hypot(dx, dy)
            if (d < dpadR * 1.35f) {
                if (d < dpadR * 0.2f) return 0
                // eight directions, the diagonals a little narrower
                val a = Math.toDegrees(atan2(dy, dx).toDouble()).toFloat()
                var b = 0
                if (abs(a) < 65f) b = b or DsBits.RIGHT
                if (abs(a) > 115f) b = b or DsBits.LEFT
                if (a > 25f && a < 155f) b = b or DsBits.DOWN
                if (a < -25f && a > -155f) b = b or DsBits.UP
                return b
            }
        }
        if (faceR > 0) {
            // a thumb between two buttons presses both
            var b = 0; var best = Float.MAX_VALUE; var bestBit = 0
            val bits = intArrayOf(DsBits.A, DsBits.B, DsBits.X, DsBits.Y)
            for (i in 0..3) {
                val d = hypot(x - face[i].x, y - face[i].y)
                if (d < faceR * 1.42f) b = b or bits[i]
                if (d < best) { best = d; bestBit = bits[i] }
            }
            if (b != 0) return b
            if (best < faceR * 1.9f) return bestBit
        }
        if (smallR > 0) {
            if (hypot(x - select.x, y - select.y) < smallR * 2.1f) return DsBits.SELECT
            if (hypot(x - start.x, y - start.y) < smallR * 2.1f) return DsBits.START
        }
        val g = shoulderL.height() * 0.2f
        if (hit(shoulderL, x, y, g)) return DsBits.L
        if (hit(shoulderR, x, y, g)) return DsBits.R
        if (hit(blow, x, y, 0f)) return DsBits.BLOW
        return 0
    }

    private fun stylusAt(x: Float, y: Float) {
        val sx = ((x - bottom.left) / bottom.width() * W).coerceIn(0f, W - 1f)
        val sy = ((y - bottom.top) / bottom.height() * H).coerceIn(0f, H - 1f)
        onStylus?.invoke(sx, sy)
    }

    @SuppressLint("ClickableViewAccessibility")
    override fun onTouchEvent(e: MotionEvent): Boolean {
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN, MotionEvent.ACTION_POINTER_DOWN -> {
                val i = e.actionIndex; val id = e.getPointerId(i); val x = e.getX(i); val y = e.getY(i)
                val b = buttonsAt(x, y)
                if (b == 0 && hit(menu, x, y, 0f)) { onMenu?.invoke(); return true }
                if (b == 0 && hit(toggle, x, y, 0f)) { release(); onPads?.invoke(); return true }
                if (b == 0 && stylus < 0 && hit(bottom, x, y, 0f)) { stylus = id; stylusAt(x, y) }
                else fingers[id] = b
            }
            MotionEvent.ACTION_MOVE -> for (i in 0 until e.pointerCount) {
                val id = e.getPointerId(i)
                if (id == stylus) stylusAt(e.getX(i), e.getY(i))
                else if (id in fingers) fingers[id] = buttonsAt(e.getX(i), e.getY(i))
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_POINTER_UP -> {
                val id = e.getPointerId(e.actionIndex)
                if (id == stylus) { stylus = -1; onStylus?.invoke(-1f, -1f) }
                fingers.remove(id)
            }
            MotionEvent.ACTION_CANCEL -> release()
        }
        press(fingers.values.fold(0) { a, b -> a or b })
        return true
    }

    private fun press(m: Int) {
        if (m == mask) return
        if (m and mask.inv() != 0) performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
        mask = m
        onInput?.invoke(m)
        invalidate()
    }

    /** lets go of everything (the view is about to go, or the menu opens) */
    fun release() {
        if (stylus >= 0) { stylus = -1; onStylus?.invoke(-1f, -1f) }
        fingers.clear()
        press(0)
    }
}
