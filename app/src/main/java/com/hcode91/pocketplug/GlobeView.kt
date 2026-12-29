package com.hcode91.pocketplug

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.*
import android.view.HapticFeedbackConstants
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.View
import kotlin.math.*

/** Input bits of the TV Globe's pads (zevio.h). */
object GlobeBits {
    const val UP = 1; const val DOWN = 2; const val LEFT = 4; const val RIGHT = 8
    const val OK = 0x10; const val BACK = 0x20; const val NEAR = 0x40; const val FAR = 0x80
    const val OPTIONS = 0x100; const val HERITAGE = 0x200; const val DINOSAUR = 0x400; const val BEETLE = 0x800
    const val CHANNEL_UP = 0x1000; const val CHANNEL_DOWN = 0x2000; const val SPIN_LEFT = 0x4000; const val SPIN_RIGHT = 0x8000

    /** gamepad: A is O and B is X, L1/R1 turn the dial, X/Y zoom, Start the options, L3/R3 turn the globe */
    fun keyBit(code: Int): Int = when (code) {
        KeyEvent.KEYCODE_DPAD_UP -> UP
        KeyEvent.KEYCODE_DPAD_DOWN -> DOWN
        KeyEvent.KEYCODE_DPAD_LEFT -> LEFT
        KeyEvent.KEYCODE_DPAD_RIGHT -> RIGHT
        KeyEvent.KEYCODE_BUTTON_A, KeyEvent.KEYCODE_ENTER, KeyEvent.KEYCODE_DPAD_CENTER, KeyEvent.KEYCODE_O -> OK
        KeyEvent.KEYCODE_BUTTON_B, KeyEvent.KEYCODE_X -> BACK
        KeyEvent.KEYCODE_BUTTON_X, KeyEvent.KEYCODE_PLUS, KeyEvent.KEYCODE_EQUALS -> NEAR
        KeyEvent.KEYCODE_BUTTON_Y, KeyEvent.KEYCODE_MINUS -> FAR
        KeyEvent.KEYCODE_BUTTON_START -> OPTIONS
        KeyEvent.KEYCODE_BUTTON_SELECT -> HERITAGE
        KeyEvent.KEYCODE_BUTTON_L1, KeyEvent.KEYCODE_PAGE_DOWN -> CHANNEL_DOWN
        KeyEvent.KEYCODE_BUTTON_R1, KeyEvent.KEYCODE_PAGE_UP -> CHANNEL_UP
        KeyEvent.KEYCODE_BUTTON_THUMBL, KeyEvent.KEYCODE_COMMA -> SPIN_LEFT
        KeyEvent.KEYCODE_BUTTON_THUMBR, KeyEvent.KEYCODE_PERIOD -> SPIN_RIGHT
        else -> 0
    }
}

/**
 * The Epoch TV Globe's globe and keyboard. The globe turns under a finger (its angle goes to the picture on the TV, as the
 * real one's sensor does), pinches larger, and a tap is the pen: it touches whatever place is there. The real globe carries
 * printed dot codes; here a map drawn from Natural Earth's public-domain outlines (assets/tvglobe_map.png, red * 256 + green
 * = the pen's code) takes their place, in colours of its own.
 *
 * Beside or below it: the dial for the channels, the arrow pad, O and X, zoom, the pads for heritage, dinosaurs and beetles,
 * and the kana keys. "Find" lists the places by name in English and touches the one chosen. Drawn without a photo of the
 * real one; no maker's name is on it. "≡" opens the emulator's menu.
 */
class GlobeView(ctx: Context) : View(ctx) {
    class Place(val code: Int, val name: String, val lon: Float, val lat: Float)

    /** the pen touches a dot code */
    var onTouchCode: ((Int) -> Unit)? = null
    /** 0-4095, once round */
    var onAngle: ((Int) -> Unit)? = null
    var onInput: ((Int) -> Unit)? = null
    var onChannel: ((Int) -> Unit)? = null
    var onChannelList: (() -> Unit)? = null
    var onFind: (() -> Unit)? = null
    var onMenu: (() -> Unit)? = null
    var externalMask = 0
        set(v) { if (field != v) { field = v; postInvalidate() } }

    val places: List<Place> = runCatching {
        ctx.assets.open("tvglobe_places.txt").bufferedReader().readLines().mapNotNull { l ->
            val f = l.split('|'); if (f.size < 4) null else Place(f[0].toInt(), f[1], f[2].toFloat(), f[3].toFloat())
        }
    }.getOrDefault(emptyList())
    private val names = places.associateBy { it.code }
    private val capitals = places.filter { it.code in 201..394 }

    companion object {
        val CHANNELS = listOf(
            "Continents (globe only)", "Countries (globe only)", "Capitals (globe only)", "Continents and oceans", "Countries and regions",
            "Capitals", "Prefectures of Japan", "World top tens", "Flags", "World heritage", "Beetles", "Dinosaurs", "World quiz", "Challenge games",
        )
        private const val SIZE = 360                    // of the globe's picture
        private const val KANA = "アイウエオカキクケコサシスセソタチツテトナニヌネノハヒフヘホマミムメモヤ ユ ヨラリルレロワヲンー"
        private val ROMAJI = ("A I U E O KA KI KU KE KO SA SHI SU SE SO TA CHI TSU TE TO NA NI NU NE NO HA HI FU HE HO MA MI MU ME MO " +
            "YA - YU - YO RA RI RU RE RO WA WO N -").split(' ')
        private const val BACK_CODE = 1067
    }

    private class Key(val label: String, val bit: Int, val code: Int, val colour: Int, val small: String = "") { val rect = RectF() }

    private val pads = listOf(
        Key("▲", GlobeBits.UP, 0, 0xFFF2B705.toInt()), Key("▼", GlobeBits.DOWN, 0, 0xFFF2B705.toInt()),
        Key("◀", GlobeBits.LEFT, 0, 0xFFF2B705.toInt()), Key("▶", GlobeBits.RIGHT, 0, 0xFFF2B705.toInt()),
        Key("O", GlobeBits.OK, 0, 0xFF19C2B2.toInt()), Key("X", GlobeBits.BACK, 0, 0xFF2AA5E0.toInt()),
        Key("+", GlobeBits.NEAR, 0, 0xFF23C552.toInt(), "zoom"), Key("−", GlobeBits.FAR, 0, 0xFF23C552.toInt(), "zoom"),
    )
    private val extra = listOf(
        Key("Heritage", GlobeBits.HERITAGE, 0, 0xFFD63AB6.toInt()), Key("Dinosaurs", GlobeBits.DINOSAUR, 0, 0xFF13B5A3.toInt()),
        Key("Beetles", GlobeBits.BEETLE, 0, 0xFFF39A3C.toInt()), Key("Options", GlobeBits.OPTIONS, 0, 0xFF8A93A6.toInt()),
        Key("End", 0, BACK_CODE, 0xFF8A93A6.toInt()), Key("アイウ", 0, -1, 0xFFE8ECF4.toInt()), Key("Find", 0, -2, 0xFFE8ECF4.toInt()),
    )
    private val kana = KANA.indices.filter { KANA[it] != ' ' }.map { Key(KANA[it].toString(), 0, 1010 + it, 0xFFF7F8FB.toInt(), ROMAJI[it].takeIf { r -> r != "-" } ?: "") }
    private var showKana = false

    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    private val text = Paint(Paint.ANTI_ALIAS_FLAG).apply { textAlign = Paint.Align.CENTER; typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD) }
    private val smooth = Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG)

    // ---- the map ----
    private val mapW: Int; private val mapH: Int
    private val codes: ShortArray
    private val colours: IntArray

    init {
        val b = ctx.assets.open("tvglobe_map.png").use { BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inPreferredConfig = Bitmap.Config.ARGB_8888; inScaled = false; inPremultiplied = false })!! }
        mapW = b.width; mapH = b.height
        val px = IntArray(mapW * mapH); b.getPixels(px, 0, mapW, 0, 0, mapW, mapH); b.recycle()
        codes = ShortArray(px.size) { (px[it] shr 8 and 0xffff).toShort() }
        val land = intArrayOf(0xFFF4D98B.toInt(), 0xFFF2A97E.toInt(), 0xFFA9D18E.toInt(), 0xFFF7C6C6.toInt(), 0xFFC9B6E4.toInt(), 0xFFE8E07A.toInt(), 0xFF9BD6C4.toInt())
        colours = IntArray(px.size) { i ->
            val c = codes[i].toInt(); val x = i % mapW; val y = i / mapW
            val sea = c == 0 || c >= 600
            val right = codes[y * mapW + (x + 1) % mapW].toInt(); val below = if (y + 1 < mapH) codes[i + mapW].toInt() else c
            if (sea) (if (c == 0) 0xFF7FB9E6 else if (c and 1 == 0) 0xFF79B4E3 else 0xFF86BEE9).toInt()
            else if (right != c || below != c) 0xFF7A6A55.toInt()
            else land[(c * 5 + c / 7) % land.size]
        }
    }

    private val ball = Bitmap.createBitmap(SIZE, SIZE, Bitmap.Config.ARGB_8888)
    private val ballPx = IntArray(SIZE * SIZE)
    private var lon = 0f; private var lat = 0f; private var zoom = 1f
    private var stale = true
    var channel = 5
        private set

    private val globe = RectF(); private var radius = 0f
    private val dial = RectF(); private val dialDown = RectF(); private val dialUp = RectF()
    private val menuDot = PointF(); private var menuR = 0f
    private var label = ""; private var labelUntil = 0L

    /** what the machine says: the channel and the globe's angle (a gamepad can change both) */
    fun update(state: Int) {
        val c = state and 0xff; val a = state shr 8 and 0xfff
        if (c != channel && c in 1..15) { channel = c; postInvalidate() }
        if (dragId < 0 && a != angle()) { lon = wrap(-a * 360f / 4096f); stale = true; postInvalidate() }
    }

    private fun wrap(d: Float): Float { var x = d % 360f; if (x > 180f) x -= 360f; if (x < -180f) x += 360f; return x }
    private fun angle() = ((-lon * 4096f / 360f).roundToInt() % 4096 + 4096) % 4096

    /** turns the globe to a place and touches it */
    fun touch(p: Place) {
        lon = p.lon; lat = p.lat.coerceIn(-70f, 70f); stale = true
        onAngle?.invoke(angle()); onTouchCode?.invoke(p.code); show(p.name)
    }

    private fun show(s: String) { label = s; labelUntil = android.os.SystemClock.uptimeMillis() + 1600; invalidate(); postDelayed({ invalidate() }, 1650) }

    /** longitude and latitude under a point of the globe's picture (-1..1), or null beside it */
    private fun place(nx: Float, ny: Float, out: FloatArray): Boolean {
        val x = nx / zoom; val y = -ny / zoom
        val r2 = x * x + y * y
        if (r2 > 1f) return false
        val z = sqrt(1f - r2); val t = Math.toRadians(lat.toDouble()).toFloat()
        val sy = y * cos(t) + z * sin(t); val sz = z * cos(t) - y * sin(t)
        out[0] = lon + Math.toDegrees(atan2(x, sz).toDouble()).toFloat(); out[1] = Math.toDegrees(asin(sy.coerceIn(-1f, 1f)).toDouble()).toFloat()
        return true
    }

    private fun mapAt(lo: Float, la: Float): Int {
        val x = (((lo + 180f) / 360f * mapW).toInt() % mapW + mapW) % mapW
        val y = ((90f - la) / 180f * mapH).toInt().coerceIn(0, mapH - 1)
        return y * mapW + x
    }

    private fun drawBall() {
        stale = false
        val o = FloatArray(2)
        for (j in 0 until SIZE) for (i in 0 until SIZE) {
            val nx = (i + 0.5f) / SIZE * 2 - 1; val ny = (j + 0.5f) / SIZE * 2 - 1
            val r2 = nx * nx + ny * ny
            ballPx[j * SIZE + i] = if (r2 > 1f || !place(nx, ny, o)) 0 else {
                val c = colours[mapAt(o[0], o[1])]
                // light from the upper left
                val s = (0.62f + 0.42f * sqrt(1f - r2 * 0.92f) - 0.10f * (nx + ny)).coerceIn(0.45f, 1.08f)
                0xFF000000.toInt() or (min(255, (Color.red(c) * s).toInt()) shl 16) or (min(255, (Color.green(c) * s).toInt()) shl 8) or min(255, (Color.blue(c) * s).toInt())
            }
        }
        ball.setPixels(ballPx, 0, SIZE, 0, 0, SIZE, SIZE)
    }

    /** where a place is on the globe's picture (-1..1), or false when it is round the back or outside */
    private fun spot(p: Place, out: FloatArray): Boolean {
        val a = Math.toRadians((p.lon - lon).toDouble()).toFloat(); val b = Math.toRadians(p.lat.toDouble()).toFloat(); val t = Math.toRadians(lat.toDouble()).toFloat()
        val x = cos(b) * sin(a); val y0 = sin(b); val z0 = cos(b) * cos(a)
        val y = y0 * cos(t) - z0 * sin(t); val z = z0 * cos(t) + y0 * sin(t)
        out[0] = x * zoom; out[1] = -y * zoom
        return z > 0.05f && hypot(out[0], out[1]) < 0.98f
    }

    // ---- layout ----
    override fun onSizeChanged(w: Int, h: Int, ow: Int, oh: Int) = arrange()

    private fun arrange() {
        val w = width.toFloat(); val h = height.toFloat()
        if (w <= 0 || h <= 0) return
        val wide = w > h * 1.15f
        val area = if (wide) RectF(w * 0.5f, h * 0.03f, w * 0.99f, h * 0.97f) else RectF(w * 0.03f, h * 0.6f, w * 0.97f, h * 0.99f)
        val space = if (wide) RectF(w * 0.01f, h * 0.02f, w * 0.49f, h * 0.98f) else RectF(w * 0.02f, h * 0.01f, w * 0.98f, h * 0.59f)
        radius = min(space.width(), space.height()) * 0.47f
        globe.set(space.centerX() - radius, space.centerY() - radius, space.centerX() + radius, space.centerY() + radius)
        menuR = min(w, h) * 0.032f
        menuDot.set(space.left + menuR * 1.8f, space.top + menuR * 1.8f)

        // the dial along the top of the keys, then the keys
        val dh = min(area.height() * 0.17f, area.width() * 0.13f)
        dial.set(area.left, area.top, area.right, area.top + dh)
        dialDown.set(dial.left, dial.top, dial.left + dh * 1.3f, dial.bottom); dialUp.set(dial.right - dh * 1.3f, dial.top, dial.right, dial.bottom)
        val top = dial.bottom + dh * 0.18f
        val eh = min((area.bottom - top) * 0.24f, dh)
        val keysBottom = area.bottom - eh * 1.15f
        val ew = area.width() / extra.size
        for ((i, k) in extra.withIndex()) k.rect.set(area.left + i * ew + ew * 0.05f, area.bottom - eh, area.left + (i + 1) * ew - ew * 0.05f, area.bottom)
        val kh = keysBottom - top
        val c = min(kh / 3f, area.width() / 8.2f)
        val x0 = area.left + (area.width() - c * 8f) / 2; val y0 = top + (kh - c * 3f) / 2
        fun at(k: Key, cx: Float, cy: Float, s: Float = 0.92f) = k.rect.set(x0 + cx * c - c * s / 2, y0 + cy * c - c * s / 2, x0 + cx * c + c * s / 2, y0 + cy * c + c * s / 2)
        at(pads[0], 1.5f, 0.5f); at(pads[1], 1.5f, 2.5f); at(pads[2], 0.5f, 1.5f); at(pads[3], 2.5f, 1.5f)
        at(pads[4], 5.4f, 1.0f, 1.25f); at(pads[5], 5.4f, 2.4f, 1.0f); at(pads[6], 7.2f, 0.8f, 1.05f); at(pads[7], 7.2f, 2.2f, 1.05f)
        // kana: columns of five, as on the real keys' order, from the left
        val cols = 10; val kw = area.width() / cols; val kr = kh / 5f
        for (k in kana) { val i = k.code - 1010; k.rect.set(area.left + i / 5 * kw + kw * 0.04f, top + i % 5 * kr + kr * 0.05f, area.left + (i / 5 + 1) * kw - kw * 0.04f, top + (i % 5 + 1) * kr - kr * 0.05f) }
    }

    // ---- drawing ----
    override fun onDraw(c: Canvas) {
        c.drawColor(0xFF101828.toInt())
        // the stand's ring behind the globe
        stroke.color = 0xFF3B4A66.toInt(); stroke.strokeWidth = radius * 0.05f
        c.drawCircle(globe.centerX(), globe.centerY(), radius * 1.03f, stroke)
        if (stale) drawBall()
        c.drawBitmap(ball, null, globe, smooth)
        // the capitals are dots of their own
        val o = FloatArray(2); val dot = radius * (0.007f + 0.004f * zoom)
        for (p in capitals) if (spot(p, o)) {
            paint.color = 0xFFFFFFFF.toInt(); c.drawCircle(globe.centerX() + o[0] * radius, globe.centerY() + o[1] * radius, dot * 1.35f, paint)
            paint.color = 0xFFD42B2B.toInt(); c.drawCircle(globe.centerX() + o[0] * radius, globe.centerY() + o[1] * radius, dot, paint)
        }

        text.color = 0xCCFFFFFF.toInt(); text.textSize = menuR * 1.8f
        paint.color = 0x55000000; c.drawCircle(menuDot.x, menuDot.y, menuR * 1.3f, paint)
        c.drawText("≡", menuDot.x, menuDot.y + menuR * 0.6f, text)

        paint.color = 0xFF1D2A44.toInt(); val rr = dial.height() * 0.3f
        c.drawRoundRect(dial, rr, rr, paint)
        text.color = Color.WHITE; text.textSize = dial.height() * 0.5f
        c.drawText("◀", dialDown.centerX(), dial.centerY() + text.textSize * 0.36f, text); c.drawText("▶", dialUp.centerX(), dial.centerY() + text.textSize * 0.36f, text)
        val name = if (channel in 1..CHANNELS.size) "$channel  ${CHANNELS[channel - 1]}" else "$channel  Off"
        text.textSize = dial.height() * 0.42f
        val room = dialUp.left - dialDown.right
        val tw = text.measureText(name); if (tw > room) text.textSize *= room / tw
        c.drawText(name, dial.centerX(), dial.centerY() + text.textSize * 0.36f, text)

        if (showKana) for (k in kana) key(c, k, k.rect.height() * 0.5f, 0.25f)
        else for (k in pads) key(c, k, k.rect.height() * 0.5f, if (k.bit == GlobeBits.OK || k.bit == GlobeBits.BACK) 0.5f else 0.25f)
        for (k in extra) key(c, k, k.rect.height() * 0.4f, 0.25f)

        if (label.isNotEmpty() && android.os.SystemClock.uptimeMillis() < labelUntil) {
            text.textSize = radius * 0.13f; val lw = text.measureText(label) + radius * 0.16f; val y = globe.top + radius * 0.2f
            paint.color = 0xDD101828.toInt(); c.drawRoundRect(globe.centerX() - lw / 2, y - radius * 0.11f, globe.centerX() + lw / 2, y + radius * 0.11f, radius * 0.06f, radius * 0.06f, paint)
            text.color = Color.WHITE; c.drawText(label, globe.centerX(), y + text.textSize * 0.35f, text)
        }
    }

    private fun key(c: Canvas, k: Key, size: Float, round: Float) {
        val r = k.rect; val on = k in held.values || (k.bit != 0 && externalMask and k.bit != 0) || (k.code == -1 && showKana)
        paint.color = 0x66000000; val q = min(r.width(), r.height()) * round
        c.drawRoundRect(r.left, r.top + r.height() * 0.06f, r.right, r.bottom + r.height() * 0.06f, q, q, paint)
        paint.color = if (on) Color.rgb((Color.red(k.colour) * 0.7f).toInt(), (Color.green(k.colour) * 0.7f).toInt(), (Color.blue(k.colour) * 0.7f).toInt()) else k.colour
        c.drawRoundRect(r, q, q, paint)
        text.color = 0xFF14203A.toInt(); text.textSize = size
        val tw = text.measureText(k.label); if (tw > r.width() * 0.9f) text.textSize *= r.width() * 0.9f / tw
        if (k.small.isEmpty()) c.drawText(k.label, r.centerX(), r.centerY() + text.textSize * 0.36f, text)
        else {
            c.drawText(k.label, r.centerX(), r.centerY() + text.textSize * 0.14f, text)
            text.textSize = size * 0.46f; c.drawText(k.small, r.centerX(), r.bottom - r.height() * 0.1f, text)
        }
    }

    // ---- touch ----
    private val held = HashMap<Int, Key>()
    private var dragId = -1; private var dragX = 0f; private var dragY = 0f; private var moved = false
    private var pinchId = -1; private var pinchFrom = 0f; private var pinchZoom = 1f

    private fun bits() = held.values.fold(0) { a, k -> a or k.bit }

    private fun turn(dx: Float, dy: Float) {
        val s = 57.3f / (radius * zoom)
        lon = wrap(lon - dx * s / max(0.35f, cos(Math.toRadians(lat.toDouble()).toFloat()))); lat = (lat + dy * s).coerceIn(-80f, 80f)
        stale = true; onAngle?.invoke(angle()); invalidate()
    }

    @SuppressLint("ClickableViewAccessibility")
    override fun onTouchEvent(e: MotionEvent): Boolean {
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN, MotionEvent.ACTION_POINTER_DOWN -> {
                val i = e.actionIndex; val id = e.getPointerId(i); val x = e.getX(i); val y = e.getY(i)
                if (hypot(x - menuDot.x, y - menuDot.y) < menuR * 2.2f) { onMenu?.invoke(); return true }
                if (hypot(x - globe.centerX(), y - globe.centerY()) <= radius) {
                    if (dragId < 0) { dragId = id; dragX = x; dragY = y; moved = false }
                    else if (pinchId < 0) { pinchId = id; val d = e.findPointerIndex(dragId); if (d >= 0) pinchFrom = hypot(x - e.getX(d), y - e.getY(d)); pinchZoom = zoom; moved = true }
                    return true
                }
                if (dial.contains(x, y)) {
                    performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                    when { dialDown.contains(x, y) -> dialTo(channel - 1); dialUp.contains(x, y) -> dialTo(channel + 1); else -> onChannelList?.invoke() }
                    return true
                }
                val k = (extra + if (showKana) kana else pads).minByOrNull { hypot(it.rect.centerX() - x, it.rect.centerY() - y) } ?: return true
                val m = min(k.rect.width(), k.rect.height()) * 0.12f
                if (x < k.rect.left - m || x > k.rect.right + m || y < k.rect.top - m || y > k.rect.bottom + m) return true
                performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                when (k.code) {
                    -1 -> { showKana = !showKana; invalidate() }
                    -2 -> onFind?.invoke()
                    0 -> { held[id] = k; onInput?.invoke(bits()); invalidate() }
                    else -> { held[id] = k; onTouchCode?.invoke(k.code); invalidate() }
                }
            }
            MotionEvent.ACTION_MOVE -> if (dragId >= 0) {
                val i = e.findPointerIndex(dragId); val p = if (pinchId >= 0) e.findPointerIndex(pinchId) else -1
                if (i >= 0 && p >= 0 && pinchFrom > 0f) {
                    val z = (pinchZoom * hypot(e.getX(p) - e.getX(i), e.getY(p) - e.getY(i)) / pinchFrom).coerceIn(1f, 6f)
                    if (z != zoom) { zoom = z; stale = true; invalidate() }
                    dragX = e.getX(i); dragY = e.getY(i)
                } else if (i >= 0) {
                    val dx = e.getX(i) - dragX; val dy = e.getY(i) - dragY
                    if (!moved && hypot(dx, dy) > radius * 0.05f) { moved = true; dragX = e.getX(i); dragY = e.getY(i) }
                    else if (moved) { turn(dx, dy); dragX = e.getX(i); dragY = e.getY(i) }
                }
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_POINTER_UP -> {
                val i = e.actionIndex; val id = e.getPointerId(i)
                if (id == pinchId) pinchId = -1
                else if (id == dragId) {
                    dragId = -1; if (pinchId >= 0) { dragId = pinchId; pinchId = -1; val d = e.findPointerIndex(dragId); if (d >= 0) { dragX = e.getX(d); dragY = e.getY(d) } }
                    else if (!moved) tap(e.getX(i), e.getY(i))
                } else if (held.remove(id) != null) { onInput?.invoke(bits()); invalidate() }
            }
            MotionEvent.ACTION_CANCEL -> { dragId = -1; pinchId = -1; held.clear(); onInput?.invoke(0); invalidate() }
        }
        return true
    }

    private fun dialTo(n: Int) { val c = if (n < 1) CHANNELS.size else if (n > CHANNELS.size) 1 else n; channel = c; onChannel?.invoke(c); invalidate() }
    fun setChannel(n: Int) = dialTo(n)

    private fun tap(x: Float, y: Float) {
        val o = FloatArray(2)
        if (!place((x - globe.centerX()) / radius, (y - globe.centerY()) / radius, o)) return
        val at = mapAt(o[0], o[1]); var code = codes[at].toInt()
        // a finger is wide: a small country or island close by counts before the sea
        if (code == 0 || code >= 600) {
            val reach = (6 / zoom).roundToInt().coerceAtLeast(1); var best = Int.MAX_VALUE
            for (dy in -reach..reach) for (dx in -reach..reach) {
                val yy = at / mapW + dy; if (yy !in 0 until mapH) continue
                val c = codes[yy * mapW + ((at % mapW + dx) % mapW + mapW) % mapW].toInt(); val d = dx * dx + dy * dy
                if (c in 1..599 && d < best) { best = d; code = c }
            }
        }
        // right on a capital's dot: the capital (it counts as its country too)
        val q = FloatArray(2); val px = (x - globe.centerX()) / radius; val py = (y - globe.centerY()) / radius
        capitals.filter { spot(it, q) }.minByOrNull { spot(it, q); hypot(q[0] - px, q[1] - py) }?.let { spot(it, q); if (hypot(q[0] - px, q[1] - py) < 0.05f) code = it.code }
        if (code == 0) return
        performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
        names[code]?.let { show(it.name) }
        onTouchCode?.invoke(code)
    }
}
