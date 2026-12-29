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
 * and the kana keys. "Find" lists the places by name in English and touches the one chosen. After a photo of the real one: a
 * glossy globe on a black arm over a round black foot, with a four-way pad, a dial with a ring of numbers and round keys, all
 * pale pink. No maker's name is on it. "≡" opens the emulator's menu.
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
        private val PALE = 0xFFD8C8C8.toInt()
        private const val FIRST = 126f                  // where the dial's channel 1 is, and how far apart they are
        private const val STEP = 24f
    }

    private class Key(val label: String, val bit: Int, val code: Int, val colour: Int, val small: String = "") { val rect = RectF() }

    private val pads = listOf(
        Key("▲", GlobeBits.UP, 0, PALE), Key("▼", GlobeBits.DOWN, 0, PALE), Key("◀", GlobeBits.LEFT, 0, PALE), Key("▶", GlobeBits.RIGHT, 0, PALE),
        Key("○", GlobeBits.OK, 0, 0xFFD9AEB4.toInt()), Key("×", GlobeBits.BACK, 0, 0xFFC9C6D4.toInt()),
        Key("+", GlobeBits.NEAR, 0, PALE), Key("−", GlobeBits.FAR, 0, PALE),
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
    private val knob = PointF(); private var knobR = 0f
    private val padMid = PointF(); private var padR = 0f
    private val foot = RectF()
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
        radius = min(space.width(), space.height()) * 0.445f
        globe.set(space.centerX() - radius * 1.06f, space.centerY() - radius, space.centerX() + radius * 0.94f, space.centerY() + radius)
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
        val c = min(kh / 3.1f, area.width() / 9.7f)
        val x0 = area.left + (area.width() - c * 9.5f) / 2; val y0 = top + kh / 2
        fun at(k: Key, cx: Float, cy: Float, s: Float) = k.rect.set(x0 + cx * c - c * s / 2, y0 + cy * c - c * s / 2, x0 + cx * c + c * s / 2, y0 + cy * c + c * s / 2)
        padMid.set(x0 + 1.4f * c, y0); padR = c * 1.4f
        at(pads[0], 1.4f, -0.9f, 1.1f); at(pads[1], 1.4f, 0.9f, 1.1f); at(pads[2], 0.5f, 0f, 1.1f); at(pads[3], 2.3f, 0f, 1.1f)
        knob.set(x0 + 4.65f * c, y0); knobR = c * 1.5f
        at(pads[4], 7.15f, 0.72f, 1.4f); at(pads[5], 8.6f, 0.05f, 1.1f); at(pads[7], 6.85f, -0.95f, 0.95f); at(pads[6], 7.9f, -1.05f, 0.95f)
        foot.set(area.left - area.width() * 0.02f, top - dh * 0.1f, area.right + area.width() * 0.02f, keysBottom + eh * 0.06f)
        // kana: columns of five, as on the real keys' order, from the left
        val cols = 10; val kw = area.width() / cols; val kr = kh / 5f
        for (k in kana) { val i = k.code - 1010; k.rect.set(area.left + i / 5 * kw + kw * 0.04f, top + i % 5 * kr + kr * 0.05f, area.left + (i / 5 + 1) * kw - kw * 0.04f, top + (i % 5 + 1) * kr - kr * 0.05f) }
    }

    // ---- drawing ----
    override fun onDraw(c: Canvas) {
        c.drawColor(0xFF101828.toInt())
        // the black arm, from the top round the right-hand side to the foot
        val gx = globe.centerX(); val gy = globe.centerY(); val ring = radius * 1.075f
        stroke.strokeCap = Paint.Cap.ROUND
        stroke.color = 0xFF050608.toInt(); stroke.strokeWidth = radius * 0.115f; c.drawArc(gx - ring, gy - ring, gx + ring, gy + ring, -72f, 178f, false, stroke)
        stroke.color = 0xFF2A2D33.toInt(); stroke.strokeWidth = radius * 0.05f; c.drawArc(gx - ring, gy - ring, gx + ring, gy + ring, -72f, 178f, false, stroke)
        stroke.strokeCap = Paint.Cap.BUTT
        c.save(); c.rotate(19f, gx, gy); paint.color = 0xFF16181C.toInt(); c.drawRoundRect(gx - radius * 0.07f, gy - radius * 1.13f, gx + radius * 0.07f, gy - radius * 0.95f, radius * 0.02f, radius * 0.02f, paint); c.restore()
        if (stale) drawBall()
        c.drawBitmap(ball, null, globe, smooth)
        // a lamp's shine on its varnish
        stroke.color = 0x38FFFFFF; stroke.strokeWidth = radius * 0.045f; stroke.strokeCap = Paint.Cap.ROUND
        c.drawArc(gx - radius * 0.8f, gy - radius * 0.8f, gx + radius * 0.8f, gy + radius * 0.8f, -150f, 48f, false, stroke); stroke.strokeCap = Paint.Cap.BUTT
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

        if (showKana) for (k in kana) key(c, k, k.rect.height() * 0.5f, 0.25f) else panel(c)
        for (k in extra) key(c, k, k.rect.height() * 0.4f, 0.25f)

        if (label.isNotEmpty() && android.os.SystemClock.uptimeMillis() < labelUntil) {
            text.textSize = radius * 0.13f; val lw = text.measureText(label) + radius * 0.16f; val y = globe.top + radius * 0.2f
            paint.color = 0xDD101828.toInt(); c.drawRoundRect(globe.centerX() - lw / 2, y - radius * 0.11f, globe.centerX() + lw / 2, y + radius * 0.11f, radius * 0.06f, radius * 0.06f, paint)
            text.color = Color.WHITE; c.drawText(label, globe.centerX(), y + text.textSize * 0.35f, text)
        }
    }

    /** the foot: the four-way pad, the dial and the round keys */
    private fun panel(c: Canvas) {
        val rr = foot.height() * 0.5f
        paint.color = 0xFF2B2E33.toInt(); c.drawRoundRect(foot.left, foot.top + foot.height() * 0.05f, foot.right, foot.bottom + foot.height() * 0.05f, rr, rr, paint)
        paint.color = 0xFF15151A.toInt(); c.drawRoundRect(foot, rr, rr, paint); stroke.color = 0xFF44474E.toInt(); stroke.strokeWidth = rr * 0.03f; c.drawRoundRect(foot, rr, rr, stroke)
        // four quarters of a disc, split by a diagonal cross
        val from = floatArrayOf(-135f, 45f, 135f, -45f)
        for (i in 0..3) { val k = pads[i]; val on = k in held.values || externalMask and k.bit != 0
            paint.color = if (on) 0xFFA08C8E.toInt() else k.colour; c.drawArc(padMid.x - padR, padMid.y - padR, padMid.x + padR, padMid.y + padR, from[i], 90f, true, paint)
            text.color = 0xFF8A6A70.toInt(); text.textSize = padR * 0.3f; c.drawText(k.label, k.rect.centerX(), k.rect.centerY() + text.textSize * 0.36f, text) }
        stroke.color = 0xFF15151A.toInt(); stroke.strokeWidth = padR * 0.09f; val d = padR * 0.72f
        c.drawLine(padMid.x - d, padMid.y - d, padMid.x + d, padMid.y + d, stroke); c.drawLine(padMid.x - d, padMid.y + d, padMid.x + d, padMid.y - d, stroke)
        // the dial: a ring of numbers and a black knob with a red mark
        paint.color = PALE; c.drawCircle(knob.x, knob.y, knobR, paint)
        for (n in 1..CHANNELS.size) { val a = Math.toRadians((FIRST + (n - 1) * STEP).toDouble()); text.color = if (n == channel) 0xFFC02028.toInt() else 0xFF5A484C.toInt(); text.textSize = knobR * (if (n == channel) 0.26f else 0.21f)
            c.drawText("$n", knob.x + (cos(a) * knobR * 0.82).toFloat(), knob.y + (sin(a) * knobR * 0.82).toFloat() + text.textSize * 0.36f, text) }
        paint.color = 0xFF0C0D10.toInt(); c.drawCircle(knob.x, knob.y, knobR * 0.63f, paint); paint.color = 0xFF25282E.toInt(); c.drawCircle(knob.x, knob.y, knobR * 0.55f, paint)
        c.save(); c.rotate(FIRST + (channel - 1) * STEP, knob.x, knob.y); paint.color = 0xFF0C0D10.toInt(); c.drawRoundRect(knob.x - knobR * 0.56f, knob.y - knobR * 0.15f, knob.x + knobR * 0.6f, knob.y + knobR * 0.15f, knobR * 0.1f, knobR * 0.1f, paint)
        paint.color = 0xFFE03038.toInt(); c.drawCircle(knob.x + knobR * 0.48f, knob.y, knobR * 0.06f, paint); c.restore()
        // zoom, two keys on one plate, then O and X
        val a = pads[7].rect; val b = pads[6].rect; stroke.strokeCap = Paint.Cap.ROUND; stroke.color = 0xFF7E7276.toInt(); stroke.strokeWidth = a.width() * 1.12f; c.drawLine(a.centerX(), a.centerY(), b.centerX(), b.centerY(), stroke); stroke.strokeCap = Paint.Cap.BUTT
        for (i in 4..7) key(c, pads[i], pads[i].rect.height() * 0.62f, 0.5f)
    }

    /** the channel at a point of the dial, 0 at its middle, -1 outside */
    private fun dialAt(x: Float, y: Float): Int {
        val r = hypot(x - knob.x, y - knob.y)
        if (r > knobR * 1.1f) return -1
        if (r < knobR * 0.4f) return 0
        val a = ((Math.toDegrees(atan2(y - knob.y, x - knob.x).toDouble()).toFloat() - FIRST + STEP / 2) % 360f + 360f) % 360f
        return (a / STEP).toInt() + 1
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
    private var knobId = -1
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
                if (!showKana) {
                    val n = dialAt(x, y)
                    if (n >= 0) { performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP); if (n == 0) onChannelList?.invoke() else { knobId = id; if (n in 1..CHANNELS.size && n != channel) dialTo(n) }; return true }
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
            MotionEvent.ACTION_MOVE -> if (knobId >= 0) {
                val i = e.findPointerIndex(knobId); val n = if (i >= 0) dialAt(knob.x + (e.getX(i) - knob.x) * 0.8f / max(0.01f, hypot(e.getX(i) - knob.x, e.getY(i) - knob.y) / knobR), knob.y + (e.getY(i) - knob.y) * 0.8f / max(0.01f, hypot(e.getX(i) - knob.x, e.getY(i) - knob.y) / knobR)) else -1
                if (n in 1..CHANNELS.size && n != channel) { performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK); dialTo(n) }
            } else if (dragId >= 0) {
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
                if (id == knobId) { knobId = -1; return true }
                if (id == pinchId) pinchId = -1
                else if (id == dragId) {
                    dragId = -1; if (pinchId >= 0) { dragId = pinchId; pinchId = -1; val d = e.findPointerIndex(dragId); if (d >= 0) { dragX = e.getX(d); dragY = e.getY(d) } }
                    else if (!moved) tap(e.getX(i), e.getY(i))
                } else if (held.remove(id) != null) { onInput?.invoke(bits()); invalidate() }
            }
            MotionEvent.ACTION_CANCEL -> { dragId = -1; pinchId = -1; knobId = -1; held.clear(); onInput?.invoke(0); invalidate() }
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
