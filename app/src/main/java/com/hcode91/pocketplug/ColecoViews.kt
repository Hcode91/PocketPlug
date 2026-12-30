package com.hcode91.pocketplug

import android.content.Context
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.view.HapticFeedbackConstants
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.View
import android.widget.LinearLayout
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.min
import kotlin.math.sin

/** Input bits of the ColecoVision core (coleco.h): 16 per controller. */
object ColecoBits {
    const val UP = 0x01; const val DOWN = 0x02; const val LEFT = 0x04; const val RIGHT = 0x08
    const val FIRE_L = 0x10; const val FIRE_R = 0x20
    const val HAND = 0; const val SUPER_ACTION = 2; const val WHEEL = 3; const val ROLLER = 4
    val KIND_NAMES = arrayOf("Hand controllers", "Super Action Controllers", "Steering wheel and pedal", "Roller Controller")
    val KINDS = intArrayOf(HAND, SUPER_ACTION, WHEEL, ROLLER)

    /** the four lines a keypad key pulls down, as the controller's own wiring has them: 0-9, *, # */
    private val codes = intArrayOf(0x0a, 0x0d, 0x07, 0x0c, 0x02, 0x03, 0x0e, 0x05, 0x01, 0x0b, 0x09, 0x06)
    private fun lines(code: Int) = (code.inv() and 0x0f) shl 6
    fun key(n: Int) = lines(codes[n])
    val STAR = key(10); val HASH = key(11)
    val PURPLE = lines(0x08); val BLUE = lines(0x04)

    /** With the steering wheel in port 1, the hand controller (gear lever and keypad) is in port 2. */
    fun forKind(bits: Int, kind: Int) = if (kind == WHEEL) (bits and FIRE_L) or ((bits and FIRE_L.inv() and 0xffff) shl 16) else bits

    fun keyBit(code: Int, kind: Int): Int = forKind(when (code) {
        KeyEvent.KEYCODE_DPAD_UP, KeyEvent.KEYCODE_W -> UP
        KeyEvent.KEYCODE_DPAD_DOWN, KeyEvent.KEYCODE_S -> DOWN
        KeyEvent.KEYCODE_DPAD_LEFT, KeyEvent.KEYCODE_A -> LEFT
        KeyEvent.KEYCODE_DPAD_RIGHT, KeyEvent.KEYCODE_D -> RIGHT
        KeyEvent.KEYCODE_BUTTON_A, KeyEvent.KEYCODE_SPACE, KeyEvent.KEYCODE_Z -> FIRE_L
        KeyEvent.KEYCODE_BUTTON_B, KeyEvent.KEYCODE_X -> FIRE_R
        KeyEvent.KEYCODE_BUTTON_X -> key(1)
        KeyEvent.KEYCODE_BUTTON_Y -> key(2)
        KeyEvent.KEYCODE_BUTTON_L1 -> if (kind == SUPER_ACTION) PURPLE else key(3)
        KeyEvent.KEYCODE_BUTTON_R1 -> if (kind == SUPER_ACTION) BLUE else key(4)
        KeyEvent.KEYCODE_BUTTON_START, KeyEvent.KEYCODE_STAR, KeyEvent.KEYCODE_NUMPAD_MULTIPLY -> STAR
        KeyEvent.KEYCODE_BUTTON_SELECT, KeyEvent.KEYCODE_POUND, KeyEvent.KEYCODE_ENTER -> HASH
        in KeyEvent.KEYCODE_0..KeyEvent.KEYCODE_9 -> key(code - KeyEvent.KEYCODE_0)
        in KeyEvent.KEYCODE_NUMPAD_0..KeyEvent.KEYCODE_NUMPAD_9 -> key(code - KeyEvent.KEYCODE_NUMPAD_0)
        else -> 0
    }, kind)

    /** the controllers a game was made for, going by its title */
    fun kindFor(title: String): Int {
        val t = title.lowercase()
        if ("standard controller" in t || "s.c.e" in t || "sce" in t.split(' ', '(', ')', '-')) return HAND
        return when {
            t.startsWith("front line") || t.startsWith("rocky") || t.startsWith("super action") || t.startsWith("spy hunter") || t.startsWith("star trek") -> SUPER_ACTION
            t.startsWith("turbo") || t.startsWith("destructor") || "dukes of hazzard" in t -> WHEEL
            t.startsWith("slither") || t.startsWith("victory") || t.startsWith("war games") || t.startsWith("wargames") -> ROLLER
            else -> HAND
        }
    }
}

private fun Paint.label(size: Float, color: Int) = apply {
    textSize = size; this.color = color; textAlign = Paint.Align.CENTER; style = Paint.Style.FILL
    typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
}

/**
 * The console from above, its front edge below: the tray the controllers rest in, the ribbed panel, the
 * power switch, the silver and black strip, RESET, and the cartridge standing in its slot.
 */
class ColecoConsoleView(ctx: Context, private val cartTitle: String) : View(ctx) {
    var onReset: (() -> Unit)? = null
    var onPower: (() -> Unit)? = null

    private val body = RectF(); private val slot = RectF(); private val reset = RectF(); private val power = RectF(); private val strip = RectF()
    private var pressed = 0
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    private val t = Paint(Paint.ANTI_ALIAS_FLAG)
    private val serif = Typeface.create(Typeface.SERIF, Typeface.NORMAL)

    private fun area(l: Float, top: Float, r: Float, b: Float) =
        RectF(body.left + body.width() * l, body.top + body.height() * top, body.left + body.width() * r, body.top + body.height() * b)

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        body.set(w * 0.03f, h * 0.03f, w * 0.97f, h * 0.97f)
        slot.set(area(0.5f, 0.31f, 0.83f, 0.49f))
        power.set(area(0.355f, 0.54f, 0.425f, 0.74f))
        strip.set(area(0.44f, 0.53f, 0.875f, 0.75f))
        reset.set(area(0.895f, 0.54f, 0.965f, 0.74f))
    }

    private fun words(c: Canvas, text: String, x: Float, y: Float, size: Float, color: Int, align: Paint.Align) {
        t.style = Paint.Style.FILL; t.typeface = serif; t.textSize = size; t.color = color; t.textAlign = align
        c.drawText(text, x, y, t)
    }

    override fun onDraw(c: Canvas) {
        backdrop(c, 0xFF0B0814.toInt())
        p.style = Paint.Style.FILL; p.color = 0xFF000000.toInt()
        val bw = body.width(); val bh = body.height(); val r = bh * 0.03f
        p.shader = LinearGradient(0f, body.top, 0f, body.bottom, 0xFF2A2A2C.toInt(), 0xFF171718.toInt(), Shader.TileMode.CLAMP)
        c.drawRoundRect(body, r, r, p); p.shader = null
        // the controllers' tray: deep, empty but for the leads
        val tray = area(0.02f, 0.05f, 0.425f, 0.47f)
        p.shader = LinearGradient(0f, tray.top, 0f, tray.bottom, 0xFF030303.toInt(), 0xFF141415.toInt(), Shader.TileMode.CLAMP)
        c.drawRoundRect(tray, r, r, p); p.shader = null
        p.style = Paint.Style.STROKE; p.strokeWidth = bh * 0.014f; p.color = 0xFF3A3A3D.toInt()
        for (i in 0..1) for (k in 0 until 16) {
            val x = tray.left + tray.width() * (0.06f + k * 0.05f); val y = tray.top + tray.height() * (0.2f + i * 0.42f)
            c.drawOval(x, y, x + tray.width() * 0.075f, y + tray.height() * 0.2f, p)
        }
        p.style = Paint.Style.FILL
        // ribs: the vent in front of the tray, and along the back of the lid
        fun ribs(a: RectF, n: Int) {
            p.color = 0xFF050506.toInt(); c.drawRect(a, p)
            for (k in 0 until n) { val x = a.left + a.width() * k / n; p.color = 0xFF303033.toInt(); c.drawRect(x, a.top, x + a.width() / n * 0.55f, a.bottom, p) }
        }
        ribs(area(0.02f, 0.53f, 0.27f, 0.75f), 22)
        ribs(area(0.46f, 0.04f, 0.97f, 0.1f), 40)
        // the lid, cut out around the slot
        p.color = 0xFF202022.toInt(); c.drawRoundRect(area(0.45f, 0.12f, 0.98f, 0.5f), r, r, p)
        p.style = Paint.Style.STROKE; p.strokeWidth = 2f; p.color = 0xFF050506.toInt(); c.drawRoundRect(area(0.45f, 0.12f, 0.98f, 0.5f), r, r, p)
        p.style = Paint.Style.FILL
        p.color = 0xFF08080A.toInt(); c.drawRect(slot.left - bw * 0.012f, slot.top - bh * 0.03f, slot.right + bw * 0.012f, strip.top, p)
        if (cartTitle.isNotEmpty()) {
            val cart = RectF(slot.left, slot.top - bh * 0.14f, slot.right, slot.bottom)
            p.shader = LinearGradient(0f, cart.top, 0f, cart.bottom, 0xFF3A3A3E.toInt(), 0xFF1D1D20.toInt(), Shader.TileMode.CLAMP)
            c.drawRoundRect(cart, r, r, p); p.shader = null
            val lab = RectF(cart).apply { inset(cart.width() * 0.05f, cart.height() * 0.16f) }
            p.color = 0xFFE9E7DF.toInt(); c.drawRect(lab, p)
            t.label(lab.height() * 0.5f, 0xFF1A1A1A.toInt())
            while (t.measureText(cartTitle) > lab.width() * 0.94f && t.textSize > 6f) t.textSize *= 0.92f
            c.drawText(cartTitle, lab.centerX(), lab.centerY() + t.textSize * 0.36f, t)
        } else {   // the clear dust door
            p.color = 0xFFB9BABC.toInt(); c.drawRoundRect(slot, r, r, p)
            p.color = 0x55FFFFFF; c.drawRect(slot.left + 4, slot.top + slot.height() * 0.2f, slot.right - 4, slot.top + slot.height() * 0.45f, p)
        }
        // the strip between the switch and the button: silver above, black below
        p.color = 0xFFD9DADB.toInt(); c.drawRoundRect(strip, r * 0.6f, r * 0.6f, p)
        val black = RectF(strip.left + 3, strip.top + strip.height() * 0.58f, strip.right - 3, strip.bottom - 3)
        p.color = 0xFF0B0B0C.toInt(); c.drawRect(black, p)
        val ts = strip.height() * 0.3f; val up = strip.top + strip.height() * 0.42f; val low = black.centerY() + ts * 0.34f
        words(c, "ON", strip.left + bw * 0.012f, up, ts, 0xFF1A1A1A.toInt(), Paint.Align.LEFT)
        words(c, "OFF", strip.left + bw * 0.012f, low, ts, 0xFFD9573A.toInt(), Paint.Align.LEFT)
        words(c, "INSERT CARTRIDGE HERE", strip.right - bw * 0.03f, up, ts * 0.9f, 0xFF1A1A1A.toInt(), Paint.Align.RIGHT)
        words(c, "RESET", strip.right - bw * 0.012f, low, ts, 0xFFD9573A.toInt(), Paint.Align.RIGHT)
        // the power switch slides away from you for ON
        p.color = 0xFF040405.toInt(); c.drawRoundRect(power, r * 0.6f, r * 0.6f, p)
        val kt = if (pressed == 1) power.centerY() else power.top + power.height() * 0.08f
        val knob = RectF(power.left + power.width() * 0.14f, kt, power.right - power.width() * 0.14f, kt + power.height() * 0.42f)
        p.shader = LinearGradient(0f, knob.top, 0f, knob.bottom, 0xFF55555A.toInt(), 0xFF242427.toInt(), Shader.TileMode.CLAMP)
        c.drawRoundRect(knob, 4f, 4f, p); p.shader = null
        p.color = 0xFF111112.toInt(); c.drawRoundRect(reset, r * 0.6f, r * 0.6f, p)
        val rk = RectF(reset).apply { inset(reset.width() * 0.08f, reset.height() * 0.1f) }
        p.color = if (pressed == 2) 0xFF1B1B1D.toInt() else 0xFF2F2F33.toInt(); c.drawRoundRect(rk, r * 0.5f, r * 0.5f, p)
        p.shader = RadialGradient(rk.centerX(), rk.centerY(), rk.height() * 0.3f, 0xFF0D0D0E.toInt(), 0xFF3A3A3E.toInt(), Shader.TileMode.CLAMP)
        c.drawCircle(rk.centerX(), rk.centerY(), rk.height() * 0.26f, p); p.shader = null
        // the front edge: a white and black band framed in black, with the expansion port's flap under it
        val front = area(0.012f, 0.8f, 0.988f, 0.96f)
        p.color = 0xFF000000.toInt(); c.drawRect(body.left, front.top - bh * 0.025f, body.right, front.top, p)
        p.color = 0xFFDFE0E1.toInt(); c.drawRoundRect(front, r * 0.6f, r * 0.6f, p)
        val dark = RectF(front.left + 3, front.top + front.height() * 0.5f, front.right - 3, front.bottom - 3)
        p.color = 0xFF0B0B0C.toInt(); c.drawRect(dark, p)
        words(c, "VIDEO GAME SYSTEM", front.left + bw * 0.03f, dark.centerY() + front.height() * 0.14f, front.height() * 0.4f, 0xFFE4E5E6.toInt(), Paint.Align.LEFT)
        words(c, "EXPANSION MODULE INTERFACE", body.left + bw * 0.77f, front.top + front.height() * 0.39f, front.height() * 0.34f, 0xFF1A1A1A.toInt(), Paint.Align.CENTER)
        val flap = RectF(body.left + bw * 0.6f, front.top + front.height() * 0.5f, body.left + bw * 0.94f, body.bottom)
        p.color = 0xFF050506.toInt(); c.drawRect(flap, p)
        p.color = 0xFF242427.toInt(); c.drawRect(flap.left + 6, flap.top + 5, flap.right - 6, flap.bottom - 4, p)
    }

    override fun onTouchEvent(e: MotionEvent): Boolean {
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                // the words beside the switch and the button belong to them
                pressed = if (e.y < strip.top - body.height() * 0.05f || e.y > strip.bottom + body.height() * 0.2f) 0
                    else if (e.x > power.left - power.width() * 0.5f && e.x < strip.left + strip.width() * 0.2f) 1
                    else if (e.x > strip.right - strip.width() * 0.2f) 2 else 0
                if (pressed != 0) {
                    performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
                    if (pressed == 1) onPower?.invoke() else onReset?.invoke()
                    invalidate()
                }
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> if (pressed != 0) { pressed = 0; invalidate() }
        }
        return true
    }
}

private val SERIF: Typeface = Typeface.create(Typeface.SERIF, Typeface.NORMAL)

/**
 * A hand controller (short stick, a fire button on each side, 12-key keypad) or, with [superAction],
 * the big one with a ball-top stick, four coloured buttons and the speed roller. [wide] lays one
 * controller out over the whole width: stick on the left, buttons on the right. Multi-touch.
 */
class ColecoPadView(ctx: Context, private val player: Int, private val superAction: Boolean, private val wide: Boolean) : View(ctx) {
    var onInput: ((Int) -> Unit)? = null
    /** steps the speed roller turned, + = right */
    var onRoll: ((Float) -> Unit)? = null
    /** which bits of the core's 32 are this controller's */
    var externalMask = 0
        set(v) { field = v; invalidate() }

    private class Key(val label: String, val bits: Int, val color: Int) { val r = RectF() }
    private val keys = listOf("1", "2", "3", "4", "5", "6", "7", "8", "9", "*", "0", "#").map {
        Key(it, when (it) { "*" -> ColecoBits.STAR; "#" -> ColecoBits.HASH; else -> ColecoBits.key(it.toInt()) }, if (it == "*" || it == "#") 0xFF1E1E20.toInt() else 0xFFE4E5E7.toInt())
    }
    private val fires = if (superAction) listOf(
        Key("", ColecoBits.FIRE_L, 0xFFE8C22B.toInt()), Key("", ColecoBits.FIRE_R, 0xFFE0762A.toInt()),
        Key("", ColecoBits.PURPLE, 0xFF7D4FA8.toInt()), Key("", ColecoBits.BLUE, 0xFF2F6FC4.toInt()))
    else listOf(Key("L", ColecoBits.FIRE_L, 0xFF77787C.toInt()), Key("R", ColecoBits.FIRE_R, 0xFF77787C.toInt()))
    private val body = RectF(); private val base = RectF(); private val drum = RectF()
    private var stickR = 0f; private var knobX = 0f; private var knobY = 0f
    private var stickPointer = -1; private var drumPointer = -1; private var drumX = 0f; private var drumTurn = 0f
    private var stickBits = 0
    private var mask = 0
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    private val t = Paint(Paint.ANTI_ALIAS_FLAG)

    private fun pad(l: Float, top: Float, r: Float, b: Float) {
        val gap = (r - l) * 0.05f; val kw = (r - l - gap * 2) / 3; val kh = min(kw * (if (wide) 1.15f else 0.85f), (b - top - gap * 3) / 4)
        val y0 = top + ((b - top) - (kh * 4 + gap * 3)) / 2
        keys.forEachIndexed { i, k -> val x = l + (i % 3) * (kw + gap); val y = y0 + (i / 3) * (kh + gap); k.r.set(x, y, x + kw, y + kh) }
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        if (wide) {
            body.set(w * 0.02f, h * 0.03f, w * 0.98f, h * 0.97f)
            val bw = body.width(); val bh = body.height()
            val s = min(bw * 0.36f, bh * (if (superAction) 0.66f else 0.86f))
            val cy = body.top + (if (superAction) bh * 0.4f else bh * 0.5f)
            base.set(body.left + bw * 0.01f, cy - s / 2, body.left + bw * 0.01f + s, cy + s / 2)
            drum.set(body.left + bw * 0.03f, body.bottom - bh * 0.22f, body.left + bw * 0.37f, body.bottom - bh * 0.05f)
            pad(body.left + bw * 0.375f, body.top + bh * 0.05f, body.left + bw * 0.695f, body.bottom - bh * 0.05f)
            val fw = bw * 0.13f; val fh = min(fw * 1.9f, bh * 0.4f); val fx = body.left + bw * 0.71f; val fy = body.centerY()
            if (superAction) fires.forEachIndexed { i, k -> val x = fx + (i % 2) * (fw * 1.06f); val y = fy + (if (i < 2) -fh * 1.05f else fh * 0.05f); k.r.set(x, y, x + fw, y + fh) }
            else fires.forEachIndexed { i, k -> val x = fx + i * fw * 1.06f; val y = fy - fh * (if (i == 0) 0.2f else 0.8f); k.r.set(x, y, x + fw, y + fh) }
        } else {
            val bw = min(w * 0.94f, h * 0.56f)
            body.set((w - bw) / 2, h * 0.02f, (w + bw) / 2, h * 0.98f)
            val bh = body.height()
            val s = bw * 0.52f
            base.set(body.centerX() - s / 2, body.top + bh * 0.05f, body.centerX() + s / 2, body.top + bh * 0.05f + s)
            val fw = bw * 0.19f
            if (superAction) fires.forEachIndexed { i, k ->
                val x = if (i % 2 == 0) body.left + bw * 0.025f else body.right - bw * 0.025f - fw
                val y = base.top + (if (i < 2) 0f else s * 0.52f); k.r.set(x, y, x + fw, y + s * 0.46f)
            } else fires.forEachIndexed { i, k ->
                val x = if (i == 0) body.left + bw * 0.025f else body.right - bw * 0.025f - fw
                k.r.set(x, base.top + s * 0.12f, x + fw, base.bottom - s * 0.12f)
            }
            drum.set(body.left + bw * 0.1f, base.bottom + bh * 0.02f, body.right - bw * 0.1f, base.bottom + bh * 0.1f)
            pad(body.left + bw * 0.1f, (if (superAction) drum.bottom else base.bottom) + bh * 0.02f, body.right - bw * 0.1f, body.bottom - bh * 0.03f)
        }
        stickR = base.width() * 0.34f
        knobX = base.centerX(); knobY = base.centerY()
    }

    override fun onDraw(c: Canvas) {
        backdrop(c, 0xFF0B0814.toInt())
        p.style = Paint.Style.FILL; p.color = 0xFF000000.toInt()
        val lit = ((mask or externalMask) ushr (16 * player)) and 0xffff
        val r = min(body.width(), body.height()) * 0.07f
        p.shader = LinearGradient(body.left, body.top, body.left, body.bottom, 0xFF2D2D31.toInt(), 0xFF151517.toInt(), Shader.TileMode.CLAMP)
        c.drawRoundRect(body, r, r, p); p.shader = null
        for (k in fires) drawButton(c, k, if (k.bits and 0x3c0 != 0) lit and 0x3c0 == k.bits else lit and k.bits != 0)
        // the stick
        p.shader = RadialGradient(base.centerX(), base.centerY(), base.width() / 2, 0xFF08080A.toInt(), 0xFF303035.toInt(), Shader.TileMode.CLAMP)
        c.drawOval(base, p); p.shader = null
        var kx = knobX; var ky = knobY
        if (stickPointer < 0) {   // a gamepad leans it too
            if (lit and ColecoBits.LEFT != 0) kx -= stickR * 0.7f; if (lit and ColecoBits.RIGHT != 0) kx += stickR * 0.7f
            if (lit and ColecoBits.UP != 0) ky -= stickR * 0.7f; if (lit and ColecoBits.DOWN != 0) ky += stickR * 0.7f
        }
        p.strokeWidth = stickR * 0.45f; p.strokeCap = Paint.Cap.ROUND; p.color = 0xFF0F0F11.toInt()
        c.drawLine(base.centerX(), base.centerY(), kx, ky, p)
        val br = stickR * (if (superAction) 0.62f else 0.78f)
        p.shader = RadialGradient(kx - br * 0.3f, ky - br * 0.35f, br * 1.4f, 0xFF66666D.toInt(), 0xFF131316.toInt(), Shader.TileMode.CLAMP)
        c.drawCircle(kx, ky, br, p); p.shader = null
        if (!superAction) {   // the brushed metal disc set in the knob
            p.shader = android.graphics.SweepGradient(kx, ky, intArrayOf(0xFFE6E6E8.toInt(), 0xFFB4B5B8.toInt(), 0xFFF2F2F3.toInt(), 0xFFB0B1B4.toInt(), 0xFFE6E6E8.toInt()), null)
            c.drawCircle(kx, ky, br * 0.76f, p); p.shader = null
        }
        if (superAction) {
            p.color = 0xFF050506.toInt(); c.drawRoundRect(drum.left - 3, drum.top - 3, drum.right + 3, drum.bottom + 3, 6f, 6f, p)
            p.shader = LinearGradient(drum.left, 0f, drum.right, 0f, intArrayOf(0xFF1A1A1C.toInt(), 0xFF6C6C72.toInt(), 0xFF1A1A1C.toInt()), null, Shader.TileMode.CLAMP)
            c.drawRect(drum, p); p.shader = null
            // ridges on a drum seen from the side: closer together towards its ends
            p.color = 0xB0000000.toInt()
            for (i in 0 until 14) {
                val a = Math.PI * (((i + drumTurn) % 14 + 14) % 14) / 14
                val x = drum.centerX() - (cos(a) * drum.width() / 2).toFloat()
                c.drawRect(x - drum.width() * 0.008f, drum.top, x + drum.width() * 0.008f, drum.bottom, p)
            }
        }
        for (k in keys) drawButton(c, k, lit and 0x3c0 == k.bits)
    }

    private fun drawButton(c: Canvas, k: Key, on: Boolean) {
        val rr = min(k.r.width(), k.r.height()) * 0.18f
        p.color = 0xFF000000.toInt(); c.drawRoundRect(k.r.left, k.r.top + 3, k.r.right, k.r.bottom + 3, rr, rr, p)
        fun part(s: Int, f: Float): Int = (((k.color ushr s) and 0xff) * f).toInt().coerceIn(0, 255) shl s
        fun shade(f: Float): Int = 0xFF000000.toInt() or part(16, f) or part(8, f) or part(0, f)
        p.shader = LinearGradient(0f, k.r.top, 0f, k.r.bottom, shade(if (on) 0.7f else 1.05f), shade(0.72f), Shader.TileMode.CLAMP)
        c.drawRoundRect(k.r, rr, rr, p); p.shader = null
        if (on) { p.style = Paint.Style.STROKE; p.strokeWidth = 3f; p.color = 0xFFFFE14D.toInt(); c.drawRoundRect(k.r, rr, rr, p); p.style = Paint.Style.FILL }
        if (k.label.isNotEmpty()) {
            val small = k.label.length == 1 && k.label[0] in "LR"
            t.label(min(k.r.width(), k.r.height()) * (if (small) 0.4f else 0.6f), if (small || k.label[0] in "*#") 0xFFF0F0F2.toInt() else 0xFF1D1D20.toInt())
            if (!small) t.typeface = SERIF
            c.drawText(k.label, k.r.centerX(), k.r.centerY() + t.textSize * (if (k.label == "*") 0.56f else 0.36f), t)
        }
    }

    private fun bitsAt(x: Float, y: Float): Int {
        for (k in fires) if (RectF(k.r).apply { inset(-k.r.width() * 0.02f, -k.r.height() * (if (superAction) 0.02f else 0.12f)) }.contains(x, y)) return k.bits
        for (k in keys) if (RectF(k.r).apply { inset(-4f, -4f) }.contains(x, y)) return k.bits
        return 0
    }

    private fun moveStick(x: Float, y: Float) {
        var dx = x - base.centerX(); var dy = y - base.centerY()
        val d = hypot(dx, dy)
        if (d > stickR) { dx *= stickR / d; dy *= stickR / d }
        knobX = base.centerX() + dx; knobY = base.centerY() + dy
        var b = 0
        if (d > stickR * 0.3f) {
            if (dy < 0 && abs(dy) > abs(dx) * 0.42f) b = b or ColecoBits.UP
            if (dy > 0 && abs(dy) > abs(dx) * 0.42f) b = b or ColecoBits.DOWN
            if (dx < 0 && abs(dx) > abs(dy) * 0.42f) b = b or ColecoBits.LEFT
            if (dx > 0 && abs(dx) > abs(dy) * 0.42f) b = b or ColecoBits.RIGHT
        }
        stickBits = b
    }

    override fun onTouchEvent(e: MotionEvent): Boolean {
        val action = e.actionMasked; val idx = e.actionIndex
        if (action == MotionEvent.ACTION_DOWN || action == MotionEvent.ACTION_POINTER_DOWN) {
            val x = e.getX(idx); val y = e.getY(idx)
            if (bitsAt(x, y) == 0) {
                if (superAction && drumPointer < 0 && RectF(drum).apply { inset(-10f, -12f) }.contains(x, y)) { drumPointer = e.getPointerId(idx); drumX = x }
                else if (stickPointer < 0 && hypot(x - base.centerX(), y - base.centerY()) < base.width() * 0.62f) { stickPointer = e.getPointerId(idx); moveStick(x, y) }
            }
        }
        if (action == MotionEvent.ACTION_MOVE) {
            if (stickPointer >= 0) { val i = e.findPointerIndex(stickPointer); if (i >= 0) moveStick(e.getX(i), e.getY(i)) }
            if (drumPointer >= 0) {
                val i = e.findPointerIndex(drumPointer)
                if (i >= 0) { val d = (e.getX(i) - drumX) / drum.width() * 24f; drumX = e.getX(i); drumTurn += d * 0.3f; if (d != 0f) onRoll?.invoke(d) }
            }
        }
        val upId = when (action) {
            MotionEvent.ACTION_UP, MotionEvent.ACTION_POINTER_UP -> e.getPointerId(idx)
            MotionEvent.ACTION_CANCEL -> -2
            else -> -1
        }
        if (upId == -2 || (upId >= 0 && upId == stickPointer)) { stickPointer = -1; stickBits = 0; knobX = base.centerX(); knobY = base.centerY() }
        if (upId == -2 || (upId >= 0 && upId == drumPointer)) drumPointer = -1
        var m = stickBits
        if (upId != -2) for (i in 0 until e.pointerCount) {
            val id = e.getPointerId(i)
            if (id == upId || id == stickPointer || id == drumPointer) continue
            m = m or bitsAt(e.getX(i), e.getY(i))
        }
        val full = m shl (16 * player)
        if (full != mask) {
            if ((full and mask.inv()) != 0) performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
            mask = full
            onInput?.invoke(full)
        }
        invalidate()
        return true
    }
}

/** The steering wheel (turn it with a finger, it stays where you leave it) and its foot pedal. */
class ColecoWheelView(ctx: Context) : View(ctx) {
    var onInput: ((Int) -> Unit)? = null
    var onTurn: ((Float) -> Unit)? = null
    var externalMask = 0
        set(v) { field = v; invalidate() }

    private var cx = 0f; private var cy = 0f; private var radius = 0f
    private val pedal = RectF()
    private var angle = 0f
    private var wheelPointer = -1; private var last = 0f
    private var down = false
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    private val t = Paint(Paint.ANTI_ALIAS_FLAG)

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        radius = min(w * 0.46f, h * 0.32f)
        cx = w / 2f; cy = h * 0.03f + radius
        pedal.set(w * 0.2f, cy + radius + h * 0.05f, w * 0.8f, h * 0.97f)
    }

    /** a gamepad's stick turns the drawn wheel as well */
    fun turnBy(steps: Float) { angle += steps * DEG; postInvalidateOnAnimation() }

    override fun onDraw(c: Canvas) {
        backdrop(c, 0xFF0B0814.toInt())
        p.style = Paint.Style.FILL; p.shader = null
        c.save(); c.rotate(angle, cx, cy)
        p.style = Paint.Style.STROKE; p.strokeCap = Paint.Cap.BUTT
        p.strokeWidth = radius * 0.2f; p.color = 0xFF0E0E10.toInt(); c.drawCircle(cx, cy, radius * 0.88f, p)
        p.strokeWidth = radius * 0.13f; p.color = 0xFF3B3B41.toInt(); c.drawCircle(cx, cy, radius * 0.88f, p)
        p.strokeWidth = radius * 0.16f; p.color = 0xFF2A2A2E.toInt()
        for (a in intArrayOf(90, 210, 330)) c.drawLine(cx, cy, cx + radius * 0.8f * cos(Math.toRadians(a.toDouble())).toFloat(), cy + radius * 0.8f * sin(Math.toRadians(a.toDouble())).toFloat(), p)
        p.strokeWidth = radius * 0.13f; p.color = 0xFFC9CACF.toInt()
        c.drawArc(cx - radius * 0.88f, cy - radius * 0.88f, cx + radius * 0.88f, cy + radius * 0.88f, -94f, 8f, false, p)
        p.style = Paint.Style.FILL
        p.shader = RadialGradient(cx, cy, radius * 0.32f, 0xFF55555C.toInt(), 0xFF1C1C1F.toInt(), Shader.TileMode.CLAMP)
        c.drawCircle(cx, cy, radius * 0.3f, p); p.shader = null
        c.restore()
        val on = down || externalMask and ColecoBits.FIRE_L != 0
        p.color = 0xFF000000.toInt(); c.drawRoundRect(pedal.left - 4, pedal.top - 4, pedal.right + 4, pedal.bottom + 6, 14f, 14f, p)
        p.shader = LinearGradient(0f, pedal.top, 0f, pedal.bottom, if (on) 0xFF2A2A2E.toInt() else 0xFF4C4C53.toInt(), 0xFF202023.toInt(), Shader.TileMode.CLAMP)
        c.drawRoundRect(pedal, 12f, 12f, p); p.shader = null
        p.color = 0x66000000
        for (i in 1..5) { val y = pedal.top + pedal.height() * i / 6; c.drawRect(pedal.left + pedal.width() * 0.08f, y - 2, pedal.right - pedal.width() * 0.08f, y + 2, p) }
        if (on) { p.style = Paint.Style.STROKE; p.strokeWidth = 4f; p.color = 0xFFFFE14D.toInt(); c.drawRoundRect(pedal, 12f, 12f, p); p.style = Paint.Style.FILL }
        t.label(pedal.height() * 0.2f, 0xFFD6D7DB.toInt())
        c.drawText("GAS", pedal.centerX(), pedal.centerY() + t.textSize * 0.36f, t)
    }

    private fun at(x: Float, y: Float) = Math.toDegrees(atan2((y - cy).toDouble(), (x - cx).toDouble())).toFloat()

    override fun onTouchEvent(e: MotionEvent): Boolean {
        val action = e.actionMasked; val idx = e.actionIndex
        if ((action == MotionEvent.ACTION_DOWN || action == MotionEvent.ACTION_POINTER_DOWN) && wheelPointer < 0 && hypot(e.getX(idx) - cx, e.getY(idx) - cy) < radius * 1.1f) {
            wheelPointer = e.getPointerId(idx); last = at(e.getX(idx), e.getY(idx))
        }
        if (action == MotionEvent.ACTION_MOVE && wheelPointer >= 0) {
            val i = e.findPointerIndex(wheelPointer)
            if (i >= 0 && hypot(e.getX(i) - cx, e.getY(i) - cy) > radius * 0.15f) {
                val a = at(e.getX(i), e.getY(i)); var d = a - last; last = a
                if (d > 180) d -= 360; if (d < -180) d += 360
                angle += d
                if (d != 0f) onTurn?.invoke(d / DEG)
            }
        }
        val upId = when (action) {
            MotionEvent.ACTION_UP, MotionEvent.ACTION_POINTER_UP -> e.getPointerId(idx)
            MotionEvent.ACTION_CANCEL -> -2
            else -> -1
        }
        if (upId == -2 || (upId >= 0 && upId == wheelPointer)) wheelPointer = -1
        var on = false
        if (upId != -2) for (i in 0 until e.pointerCount) {
            val id = e.getPointerId(i)
            if (id != upId && id != wheelPointer && e.getY(i) > cy + radius) on = true
        }
        if (on != down) { down = on; if (on) performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY); onInput?.invoke(if (on) ColecoBits.FIRE_L else 0) }
        invalidate()
        return true
    }

    companion object { /** degrees of turn for one step of the spinner */ const val DEG = 5f }
}

/** The Roller Controller: its ball, rolled with a finger (a flick keeps it rolling), and a fire button on either side. */
class ColecoBallView(ctx: Context) : View(ctx) {
    var onInput: ((Int) -> Unit)? = null
    var onRoll: ((Float, Float) -> Unit)? = null
    var externalMask = 0
        set(v) { field = v; invalidate() }

    private val body = RectF(); private val fires = arrayOf(RectF(), RectF())
    private var cx = 0f; private var cy = 0f; private var radius = 0f
    private var ballPointer = -1; private var lx = 0f; private var ly = 0f
    private var vx = 0f; private var vy = 0f; private var px = 0f; private var py = 0f
    private var mask = 0
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    private val t = Paint(Paint.ANTI_ALIAS_FLAG)

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        body.set(w * 0.04f, h * 0.02f, w * 0.98f, h * 0.98f)
        radius = min(body.width() * 0.42f, body.height() * 0.32f)
        cx = body.centerX(); cy = body.top + body.height() * 0.05f + radius * 1.08f
        val top = cy + radius * 1.18f; val fw = body.width() * 0.42f
        for (i in 0..1) { val x = body.left + body.width() * (if (i == 0) 0.05f else 0.53f); fires[i].set(x, top + body.height() * 0.02f, x + fw, body.bottom - body.height() * 0.05f) }
    }

    /** a gamepad's stick rolls the drawn ball as well */
    fun rollBy(x: Float, y: Float) { px += x * STEP * radius; py += y * STEP * radius; postInvalidateOnAnimation() }

    private fun roll(dx: Float, dy: Float) {
        px += dx; py += dy
        if (radius > 0f && (dx != 0f || dy != 0f)) onRoll?.invoke(dx / (radius * STEP), dy / (radius * STEP))
    }

    override fun onDraw(c: Canvas) {
        backdrop(c, 0xFF0B0814.toInt())
        p.style = Paint.Style.FILL; p.color = 0xFF000000.toInt()
        if (ballPointer < 0 && hypot(vx, vy) > 0.4f) { roll(vx, vy); vx *= 0.93f; vy *= 0.93f; postInvalidateOnAnimation() }
        val r = body.width() * 0.05f
        p.shader = LinearGradient(0f, body.top, 0f, body.bottom, 0xFF2D2D31.toInt(), 0xFF151517.toInt(), Shader.TileMode.CLAMP)
        c.drawRoundRect(body, r, r, p); p.shader = null
        p.color = 0xFF050506.toInt(); c.drawCircle(cx, cy, radius * 1.07f, p)
        p.shader = RadialGradient(cx - radius * 0.35f, cy - radius * 0.4f, radius * 1.5f, 0xFFF4F2EA.toInt(), 0xFF8C8A84.toInt(), Shader.TileMode.CLAMP)
        c.drawCircle(cx, cy, radius, p); p.shader = null
        // specks on the ball, so that its turning shows
        p.color = 0x50504E48
        for (i in 0 until 14) for (j in 0 until 7) {
            val a = i * 0.449 + px / radius + j * 0.37; val b = j * 0.449 - Math.PI / 2 + py / radius
            val x = sin(a) * cos(b); val y = sin(b); val z = cos(a) * cos(b)
            if (z > 0.05) c.drawCircle(cx + (x * radius * 0.96).toFloat(), cy + (y * radius * 0.96).toFloat(), radius * 0.035f * z.toFloat(), p)
        }
        for (i in 0..1) {
            val on = (mask or externalMask) and (ColecoBits.FIRE_L shl i) != 0; val b = fires[i]
            p.color = 0xFF000000.toInt(); c.drawRoundRect(b.left, b.top + 3, b.right, b.bottom + 3, r, r, p)
            p.shader = LinearGradient(0f, b.top, 0f, b.bottom, if (on) 0xFF9C2A20.toInt() else 0xFFD8402F.toInt(), 0xFF8E231A.toInt(), Shader.TileMode.CLAMP)
            c.drawRoundRect(b, r, r, p); p.shader = null
            if (on) { p.style = Paint.Style.STROKE; p.strokeWidth = 3f; p.color = 0xFFFFE14D.toInt(); c.drawRoundRect(b, r, r, p); p.style = Paint.Style.FILL }
            t.label(min(b.width(), b.height()) * 0.36f, 0xFFFFFFFF.toInt())
            c.drawText(if (i == 0) "L" else "R", b.centerX(), b.centerY() + t.textSize * 0.36f, t)
        }
    }

    override fun onTouchEvent(e: MotionEvent): Boolean {
        val action = e.actionMasked; val idx = e.actionIndex
        if ((action == MotionEvent.ACTION_DOWN || action == MotionEvent.ACTION_POINTER_DOWN) && ballPointer < 0 && hypot(e.getX(idx) - cx, e.getY(idx) - cy) < radius * 1.1f) {
            ballPointer = e.getPointerId(idx); lx = e.getX(idx); ly = e.getY(idx); vx = 0f; vy = 0f
        }
        if (action == MotionEvent.ACTION_MOVE && ballPointer >= 0) {
            val i = e.findPointerIndex(ballPointer)
            if (i >= 0) { val dx = e.getX(i) - lx; val dy = e.getY(i) - ly; lx = e.getX(i); ly = e.getY(i); vx = vx * 0.5f + dx * 0.5f; vy = vy * 0.5f + dy * 0.5f; roll(dx, dy) }
        }
        val upId = when (action) {
            MotionEvent.ACTION_UP, MotionEvent.ACTION_POINTER_UP -> e.getPointerId(idx)
            MotionEvent.ACTION_CANCEL -> -2
            else -> -1
        }
        if (upId == -2 || (upId >= 0 && upId == ballPointer)) ballPointer = -1
        var m = 0
        if (upId != -2) for (i in 0 until e.pointerCount) {
            val id = e.getPointerId(i)
            if (id == upId || id == ballPointer) continue
            for (f in 0..1) if (fires[f].contains(e.getX(i), e.getY(i))) m = m or (ColecoBits.FIRE_L shl f)
        }
        if (m != mask) { if (m and mask.inv() != 0) performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY); mask = m; onInput?.invoke(m) }
        invalidate()
        return true
    }

    companion object { /** the part of the ball's radius one step is */ const val STEP = 0.06f }
}

/** The controllers plugged in, side by side; [set] changes them. Player 1 is on the left. */
class ColecoPadsView(ctx: Context) : LinearLayout(ctx) {
    /** (source 0 or 1, bits) */
    var onInput: ((Int, Int) -> Unit)? = null
    /** (port, x steps, y steps) */
    var onTurn: ((Int, Float, Float) -> Unit)? = null
    var kind = ColecoBits.HAND; private set
    var externalMask = 0
        set(v) {
            field = v
            for (i in 0 until childCount) when (val c = getChildAt(i)) { is ColecoPadView -> c.externalMask = v; is ColecoWheelView -> c.externalMask = v; is ColecoBallView -> c.externalMask = v }
        }

    init { orientation = HORIZONTAL }

    fun set(newKind: Int, two: Boolean) {
        kind = newKind
        removeAllViews()
        onInput?.invoke(0, 0); onInput?.invoke(1, 0)
        fun pad(player: Int, wide: Boolean = false) = ColecoPadView(context, player, kind == ColecoBits.SUPER_ACTION, wide).apply {
            onInput = { this@ColecoPadsView.onInput?.invoke(if (kind == ColecoBits.ROLLER) 1 else player, it) }
            onRoll = { onTurn?.invoke(player, it, 0f) }
        }
        val list: List<View> = when {
            kind == ColecoBits.WHEEL -> listOf(ColecoWheelView(context).apply { onInput = { this@ColecoPadsView.onInput?.invoke(0, it) }; onTurn = { this@ColecoPadsView.onTurn?.invoke(0, it, 0f) } }, pad(1))
            kind == ColecoBits.ROLLER -> listOf(pad(0), ColecoBallView(context).apply { onInput = { this@ColecoPadsView.onInput?.invoke(0, it) }; onRoll = { x, y -> onTurn?.invoke(0, x, y) } })
            two -> listOf(pad(0), pad(1))
            else -> listOf(pad(0, true))
        }
        for (v in list) addView(v, LayoutParams(0, LayoutParams.MATCH_PARENT, 1f))
        externalMask = externalMask
    }

    /** a gamepad's stick turned what is plugged in: draw it */
    fun show(x: Float, y: Float) {
        for (i in 0 until childCount) when (val c = getChildAt(i)) { is ColecoWheelView -> c.turnBy(x); is ColecoBallView -> c.rollBy(x, y) }
    }
}
