package com.hcode91.pocketplug

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.*
import android.view.HapticFeedbackConstants
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.View
import kotlin.math.*

/**
 * Control panels for the 2004-2007 Japanese "play in front of the TV" games,
 * drawn as themes around each game's colours and props (no characters,
 * names or logos):
 *
 *  - "tamagotchi": a pale-blue egg handheld with a yellow four-petal pad and
 *                  two yellow buttons, stars and a ribbon (SPG2xx P1 bits).
 *  - "onmyou":     a dark shrine board with paper talismans, a yin-yang seal,
 *                  red and black; O / X buttons.
 *  - "punch":      wooden deck planks under red speed lines; O button.
 *  - "drums":      deep metallic blue with two taiko drum heads and two
 *                  flame-tipped sticks as the four hit pads.
 *  - "rainbow":    a pastel rainbow with sparkles and butterflies.
 *  - "hero":       silver with red stripes over a night city skyline.
 *  - "ninja":      the blue unit itself: X and O keys, the camera window and
 *                  an orange label, plus up / down; orange swirl behind it.
 *  - "dragon", "aura", "aura2": the same in other colours; the last has one
 *                  red and one blue key.
 *  - "parade":     a music staff with notes and confetti: the unit's three
 *                  round keys, blue (IN0 bit 7), yellow (IN1 bit 0) and green
 *                  (IN0 bit 6).
 *  - "mirror":     broken mirror shards over dark red: the unit's four keys,
 *                  attack (bit 0), the second key (bit 1), next (bit 2) and OK
 *                  (bit 3).
 *  - "explorer":   an expedition map: the floor mat's two step pads (left /
 *                  right, bits 2 / 1) and the toy gun's trigger (bit 0).
 *
 * The camera games ("onmyou", "punch", "rainbow", "hero") have a camera
 * window: drag the two reflective stickers (gloves, sword, hands) around it,
 * and tap one (or flick it up) to punch / swing with it. Sticker positions
 * go out as analogue sticks 0 and 1, punches as input bits 9 and 10.
 */
class LetsTvView(ctx: Context, private val theme: String) : View(ctx) {

    var onInput: ((Int) -> Unit)? = null
    var onAnalog: ((Int, Float, Float) -> Unit)? = null
    var externalMask = 0
        set(v) { field = v; postInvalidate() }

    companion object {
        const val PUNCH_L = 1 shl 9
        const val PUNCH_R = 1 shl 10

        fun hasCamera(theme: String) = theme == "onmyou" || theme == "punch" || theme == "rainbow" || theme == "hero" || isUnit(theme)

        /** the camera games drawn as their own unit: Naruto's, Blue Dragon's and the two Dragon Ball Z ones */
        fun isUnit(theme: String) = theme == "ninja" || theme == "dragon" || theme == "aura" || theme == "aura2" || theme == "ham" || theme == "pom"

        fun keyBit(theme: String, code: Int): Int = when (theme) {
            "tamagotchi" -> when (code) {
                KeyEvent.KEYCODE_DPAD_UP, KeyEvent.KEYCODE_W -> 0x40
                KeyEvent.KEYCODE_DPAD_DOWN, KeyEvent.KEYCODE_S -> 0x20
                KeyEvent.KEYCODE_BUTTON_A, KeyEvent.KEYCODE_ENTER, KeyEvent.KEYCODE_Z -> 0x10
                KeyEvent.KEYCODE_BUTTON_B, KeyEvent.KEYCODE_ESCAPE, KeyEvent.KEYCODE_X -> 0x80
                else -> 0
            }
            "ham", "pom" -> when (code) {                         // the unit's own keys; the gloves work the menus too
                KeyEvent.KEYCODE_BUTTON_A, KeyEvent.KEYCODE_ENTER -> 1
                KeyEvent.KEYCODE_BUTTON_B, KeyEvent.KEYCODE_ESCAPE -> 2
                KeyEvent.KEYCODE_DPAD_UP -> 4
                KeyEvent.KEYCODE_DPAD_DOWN -> 8
                KeyEvent.KEYCODE_DPAD_RIGHT -> 0x10
                KeyEvent.KEYCODE_DPAD_LEFT -> 0x20
                KeyEvent.KEYCODE_BUTTON_L1, KeyEvent.KEYCODE_A -> PUNCH_L
                KeyEvent.KEYCODE_BUTTON_R1, KeyEvent.KEYCODE_D -> PUNCH_R
                else -> 0
            }
            "aura2" -> when (code) {                              // the red key and the blue one
                KeyEvent.KEYCODE_BUTTON_A, KeyEvent.KEYCODE_ENTER, KeyEvent.KEYCODE_Z -> 1 shl 16
                KeyEvent.KEYCODE_BUTTON_B, KeyEvent.KEYCODE_ESCAPE, KeyEvent.KEYCODE_X -> 1 shl 19
                KeyEvent.KEYCODE_BUTTON_L1, KeyEvent.KEYCODE_A -> PUNCH_L
                KeyEvent.KEYCODE_BUTTON_R1, KeyEvent.KEYCODE_D -> PUNCH_R
                else -> 0
            }
            "ninja", "dragon", "aura" -> when (code) {
                KeyEvent.KEYCODE_BUTTON_A, KeyEvent.KEYCODE_ENTER, KeyEvent.KEYCODE_Z -> 1 shl 16
                KeyEvent.KEYCODE_BUTTON_B, KeyEvent.KEYCODE_ESCAPE, KeyEvent.KEYCODE_X -> 1 shl 17
                KeyEvent.KEYCODE_DPAD_UP, KeyEvent.KEYCODE_W -> 1 shl 18
                KeyEvent.KEYCODE_DPAD_DOWN, KeyEvent.KEYCODE_S -> 1 shl 19
                KeyEvent.KEYCODE_BUTTON_L1, KeyEvent.KEYCODE_A -> PUNCH_L
                KeyEvent.KEYCODE_BUTTON_R1, KeyEvent.KEYCODE_D -> PUNCH_R
                else -> 0
            }
            "mirror" -> when (code) {
                KeyEvent.KEYCODE_BUTTON_A, KeyEvent.KEYCODE_Z, KeyEvent.KEYCODE_SPACE -> 0x01
                KeyEvent.KEYCODE_BUTTON_B, KeyEvent.KEYCODE_X -> 0x02
                KeyEvent.KEYCODE_DPAD_RIGHT, KeyEvent.KEYCODE_D, KeyEvent.KEYCODE_BUTTON_R1, KeyEvent.KEYCODE_BUTTON_X -> 0x04
                KeyEvent.KEYCODE_ENTER, KeyEvent.KEYCODE_BUTTON_START, KeyEvent.KEYCODE_DPAD_CENTER, KeyEvent.KEYCODE_BUTTON_Y -> 0x08
                else -> 0
            }
            "parade" -> when (code) {
                KeyEvent.KEYCODE_DPAD_LEFT, KeyEvent.KEYCODE_A, KeyEvent.KEYCODE_BUTTON_X, KeyEvent.KEYCODE_BUTTON_L1 -> 0x80
                KeyEvent.KEYCODE_DPAD_RIGHT, KeyEvent.KEYCODE_D, KeyEvent.KEYCODE_BUTTON_B, KeyEvent.KEYCODE_BUTTON_R1 -> 0x40
                KeyEvent.KEYCODE_BUTTON_A, KeyEvent.KEYCODE_ENTER, KeyEvent.KEYCODE_Z, KeyEvent.KEYCODE_SPACE, KeyEvent.KEYCODE_DPAD_CENTER -> 0x100
                else -> 0
            }
            "explorer" -> when (code) {
                KeyEvent.KEYCODE_DPAD_LEFT, KeyEvent.KEYCODE_A, KeyEvent.KEYCODE_BUTTON_L1 -> 0x04
                KeyEvent.KEYCODE_DPAD_RIGHT, KeyEvent.KEYCODE_D, KeyEvent.KEYCODE_BUTTON_R1 -> 0x02
                KeyEvent.KEYCODE_BUTTON_A, KeyEvent.KEYCODE_BUTTON_R2, KeyEvent.KEYCODE_ENTER, KeyEvent.KEYCODE_Z, KeyEvent.KEYCODE_SPACE -> 0x01
                else -> 0
            }
            "drums" -> when (code) {
                KeyEvent.KEYCODE_BUTTON_L1, KeyEvent.KEYCODE_A, KeyEvent.KEYCODE_DPAD_LEFT -> 0x02
                KeyEvent.KEYCODE_BUTTON_R1, KeyEvent.KEYCODE_D, KeyEvent.KEYCODE_DPAD_RIGHT -> 0x01
                KeyEvent.KEYCODE_BUTTON_X, KeyEvent.KEYCODE_Q -> 0x08
                KeyEvent.KEYCODE_BUTTON_Y, KeyEvent.KEYCODE_E -> 0x04
                else -> 0
            }
            else -> when (code) {
                KeyEvent.KEYCODE_BUTTON_A, KeyEvent.KEYCODE_ENTER, KeyEvent.KEYCODE_Z -> 0x01
                KeyEvent.KEYCODE_BUTTON_B, KeyEvent.KEYCODE_ESCAPE, KeyEvent.KEYCODE_X -> 0x02
                KeyEvent.KEYCODE_BUTTON_L1, KeyEvent.KEYCODE_A -> PUNCH_L
                KeyEvent.KEYCODE_BUTTON_R1, KeyEvent.KEYCODE_D -> PUNCH_R
                else -> 0
            }
        }
    }

    private class Btn(val bit: Int, val label: String, var cx: Float = 0f, var cy: Float = 0f, var r: Float = 0f, val fill: Int, val ink: Int, val square: Boolean = false)

    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    private val text = Paint(Paint.ANTI_ALIAS_FLAG).apply { textAlign = Paint.Align.CENTER; typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD) }
    private val path = Path()
    private val btns = mutableListOf<Btn>()
    private val cam = RectF()
    private val stickers = if (theme == "onmyou") arrayOf(PointF(0f, 0.1f), PointF(0f, 0.1f)) else arrayOf(PointF(-0.45f, 0.1f), PointF(0.45f, 0.1f))
    private val pointerBtn = HashMap<Int, Int>()
    private val pointerSticker = HashMap<Int, Int>()
    private val downAt = HashMap<Int, PointF>()
    private val downTime = HashMap<Int, Long>()
    private var touchMask = 0
    private val nStickers = if (theme == "onmyou") 1 else 2
    private var punchMask = 0
    private val punchEnd = LongArray(2)

    override fun onSizeChanged(w: Int, h: Int, ow: Int, oh: Int) {
        btns.clear()
        val W = w.toFloat(); val H = h.toFloat()
        when (theme) {
            "tamagotchi" -> {
                val cy = H * 0.55f
                val r = H * 0.075f
                btns += Btn(0x40, "▲", W * 0.3f, cy - r * 1.35f, r, 0xFFF6D44B.toInt(), 0xFF8A6A10.toInt())
                btns += Btn(0x20, "▼", W * 0.3f, cy + r * 1.35f, r, 0xFFF6D44B.toInt(), 0xFF8A6A10.toInt())
                btns += Btn(0x10, "", W * 0.68f, cy - H * 0.09f, H * 0.065f, 0xFFF6D44B.toInt(), 0)
                btns += Btn(0x80, "", W * 0.76f, cy + H * 0.08f, H * 0.065f, 0xFFF6D44B.toInt(), 0)
            }
            "ham", "pom" -> {
                cam.set(W * 0.06f, H * 0.05f, W * 0.94f, H * 0.62f)
                val key = if (theme == "ham") 0xFF3C94A8.toInt() else 0xFFF4DC40.toInt(); val mark = if (theme == "ham") Color.WHITE else 0xFF30384A.toInt()
                btns += Btn(0x20, "◀", W * 0.27f, H * 0.83f, H * 0.055f, key, mark); btns += Btn(0x10, "▶", W * 0.49f, H * 0.83f, H * 0.055f, key, mark)
                btns += Btn(4, "▲", W * 0.38f, H * 0.75f, H * 0.055f, key, mark); btns += Btn(8, "▼", W * 0.38f, H * 0.91f, H * 0.055f, key, mark)
                btns += Btn(2, "✕", W * 0.80f, H * 0.90f, H * 0.052f, if (theme == "ham") 0xFF3C70C8.toInt() else 0xFFF070A8.toInt(), Color.WHITE); btns += Btn(1, "○", W * 0.89f, H * 0.77f, H * 0.06f, if (theme == "ham") 0xFFF07830.toInt() else 0xFFF4DC40.toInt(), mark)
            }
            "aura2" -> {
                cam.set(W * 0.06f, H * 0.05f, W * 0.94f, H * 0.62f)
                btns += Btn(1 shl 16, "A", W * 0.34f, H * 0.83f, H * 0.085f, 0xFFD02828.toInt(), Color.WHITE)
                btns += Btn(1 shl 19, "B", W * 0.85f, H * 0.83f, H * 0.085f, 0xFF2A56C8.toInt(), Color.WHITE)
            }
            "ninja" -> {                                          // the box's two black keys, X above O
                cam.set(W * 0.06f, H * 0.05f, W * 0.94f, H * 0.62f)
                btns += Btn(1 shl 17, "✕", W * 0.3f, H * 0.79f, H * 0.062f, 0xFF14161C.toInt(), Color.WHITE, square = true)
                btns += Btn(1 shl 16, "○", W * 0.47f, H * 0.79f, H * 0.062f, 0xFF14161C.toInt(), Color.WHITE, square = true)
            }
            "dragon", "aura" -> {
                // camera window up top, the unit's keys along the bottom
                cam.set(W * 0.06f, H * 0.05f, W * 0.94f, H * 0.62f)
                btns += Btn(1 shl 17, "✕", W * 0.3f, H * 0.83f, H * 0.07f, 0xFF20304A.toInt(), 0xFFE8EEF8.toInt())
                btns += Btn(1 shl 16, "○", W * 0.5f, H * 0.83f, H * 0.07f, 0xFF20304A.toInt(), 0xFFE8EEF8.toInt())
                btns += Btn(1 shl 18, "▲", W * 0.8f, H * 0.75f, H * 0.055f, 0xFFF08A1C.toInt(), Color.WHITE)
                btns += Btn(1 shl 19, "▼", W * 0.8f, H * 0.91f, H * 0.055f, 0xFFF08A1C.toInt(), Color.WHITE)
            }
            "mirror" -> {
                val r = min(W * 0.1f, H * 0.17f)
                btns += Btn(0x04, "▶", W * 0.16f, H * 0.5f, r, 0xFF5A6270.toInt(), Color.WHITE)
                btns += Btn(0x08, "OK", W * 0.37f, H * 0.5f, r, 0xFFC8A030.toInt(), 0xFF2A1A00.toInt())
                btns += Btn(0x02, "■", W * 0.63f, H * 0.5f, r, 0xFF2A5CB8.toInt(), Color.WHITE)
                btns += Btn(0x01, "●", W * 0.84f, H * 0.5f, r, 0xFFC0242A.toInt(), Color.WHITE)
            }
            "parade" -> {
                val r = min(W * 0.12f, H * 0.2f)
                btns += Btn(0x80, "", W * 0.22f, H * 0.55f, r, 0xFF2F6FD8.toInt(), 0)
                btns += Btn(0x100, "", W * 0.5f, H * 0.55f, r, 0xFFF2C230.toInt(), 0)
                btns += Btn(0x40, "", W * 0.78f, H * 0.55f, r, 0xFF2FA84F.toInt(), 0)
            }
            "explorer" -> {
                // the mat's two pads on the left, the trigger on the right
                btns += Btn(0x04, "◀", W * 0.17f, H * 0.52f, min(W * 0.13f, H * 0.2f), 0xFF2F7D4A.toInt(), 0xFFF5ECD2.toInt())
                btns += Btn(0x02, "▶", W * 0.45f, H * 0.52f, min(W * 0.13f, H * 0.2f), 0xFF2F7D4A.toInt(), 0xFFF5ECD2.toInt())
                btns += Btn(0x01, "", W * 0.8f, H * 0.52f, min(W * 0.15f, H * 0.24f), 0xFFD0242A.toInt(), 0)
            }
            "drums" -> {
                btns += Btn(0x02, "", W * 0.27f, H * 0.5f, min(W * 0.2f, H * 0.32f), 0xFFE9DCC0.toInt(), 0)
                btns += Btn(0x01, "", W * 0.73f, H * 0.5f, min(W * 0.2f, H * 0.32f), 0xFFE9DCC0.toInt(), 0)
                btns += Btn(0x08, "", W * 0.08f, H * 0.86f, H * 0.075f, 0xFFD8381E.toInt(), 0)
                btns += Btn(0x04, "", W * 0.92f, H * 0.86f, H * 0.075f, 0xFFD8381E.toInt(), 0)
            }
            else -> {
                // camera window across the panel, buttons underneath
                cam.set(W * 0.08f, H * 0.08f, W * 0.92f, H * 0.7f)
                val by = H * 0.85f
                when (theme) {
                    "onmyou" -> {
                        btns += Btn(0x02, "✕", W * 0.24f, by, H * 0.07f, 0xFF1C1414.toInt(), 0xFFF2E8D0.toInt())
                        btns += Btn(0x01, "○", W * 0.76f, by, H * 0.07f, 0xFFB3201B.toInt(), 0xFFF2E8D0.toInt())
                        // hold: the drive raised up to the unit (opens the in-battle menu)
                        btns += Btn(PUNCH_L, "⇧", W * 0.5f, by, H * 0.06f, 0xFFF2E8D0.toInt(), 0xFF1C1414.toInt())
                    }
                    "punch" -> btns += Btn(0x01, "○", W * 0.5f, by, H * 0.075f, 0xFFF4C430.toInt(), 0xFF7A1E10.toInt())
                }
            }
        }
    }

    // ---- drawing ----

    override fun onDraw(c: Canvas) {
        paint.color = Color.BLACK     // what the last drawing left (a see-through colour) would dim the first shaded part
        val held = touchMask or externalMask or punchMask
        when (theme) {
            "tamagotchi" -> drawTamagotchi(c)
            "onmyou" -> drawOnmyou(c)
            "punch" -> drawPunch(c)
            "drums" -> drawDrums(c, held)
            "rainbow" -> drawRainbow(c)
            "hero" -> drawHero(c)
            "ninja" -> drawNinjaBox(c)
            "dragon" -> drawUnit(c, 0xFF0E1A3C.toInt(), 0xFF3FA0F0.toInt(), 0xFFF07828.toInt(), 0xFF4A5468.toInt(), 0xFF20283A.toInt())
            "ham" -> drawUnit(c, 0xFF2C8C94.toInt(), 0xFFF07830.toInt(), 0xFFF8D050.toInt(), 0xFFF8D4A8.toInt(), 0xFFF0B0D8.toInt())
            "pom" -> drawUnit(c, 0xFFF8E8A0.toInt(), 0xFFE0408C.toInt(), 0xFF50A898.toInt(), 0xFF8CDCE0.toInt(), 0xFF5CBCC8.toInt())
            "aura", "aura2" -> drawUnit(c, 0xFFFFF2C8.toInt(), 0xFFF6B41C.toInt(), 0xFFE8641C.toInt(), 0xFFF07A1C.toInt(), 0xFFB84A08.toInt())
            "explorer" -> drawExplorer(c)
            "parade" -> drawParade(c)
            "mirror" -> drawMirror(c)
        }
        if (hasCamera(theme)) drawCamera(c, held)
        if (theme != "drums") for (b in btns) drawButton(c, b, held and b.bit != 0)
        // punches fade out on their own
        val now = System.currentTimeMillis()
        if (punchMask != 0) {
            for (g in 0..1) if (punchMask and (PUNCH_L shl g) != 0 && now >= punchEnd[g]) { punchMask = punchMask and (PUNCH_L shl g).inv(); send() }
            postInvalidateDelayed(16)
        }
    }

    private fun star(c: Canvas, x: Float, y: Float, r: Float, color: Int) {
        path.reset()
        for (i in 0 until 10) {
            val a = -PI / 2 + i * PI / 5
            val rr = if (i % 2 == 0) r else r * 0.45f
            val px = x + (cos(a) * rr).toFloat(); val py = y + (sin(a) * rr).toFloat()
            if (i == 0) path.moveTo(px, py) else path.lineTo(px, py)
        }
        path.close(); paint.color = color; c.drawPath(path, paint)
    }

    private fun sparkle(c: Canvas, x: Float, y: Float, r: Float, color: Int) {
        path.reset()
        path.moveTo(x, y - r); path.quadTo(x, y, x + r, y); path.quadTo(x, y, x, y + r); path.quadTo(x, y, x - r, y); path.quadTo(x, y, x, y - r)
        paint.color = color; c.drawPath(path, paint)
    }

    private fun drawTamagotchi(c: Canvas) {
        val W = width.toFloat(); val H = height.toFloat()
        c.drawColor(0xFFF3E3C6.toInt())
        // the egg, wider than tall like the handheld
        val egg = RectF(W * 0.06f, H * 0.08f, W * 0.94f, H * 0.95f)
        paint.color = 0x33000000; c.drawOval(egg.left + 6, egg.top + 14, egg.right + 6, egg.bottom + 14, paint)
        paint.shader = RadialGradient(W * 0.4f, H * 0.35f, W * 0.6f, 0xFFB5DDF2.toInt(), 0xFF6FB1DC.toInt(), Shader.TileMode.CLAMP)
        c.drawOval(egg, paint); paint.shader = null
        stroke.color = 0xFF4F8EBA.toInt(); stroke.strokeWidth = W * 0.008f; c.drawOval(egg, stroke)
        // little window and ribbon
        paint.color = 0xFFF7F4EC.toInt()
        c.drawRoundRect(W * 0.42f, H * 0.2f, W * 0.58f, H * 0.38f, W * 0.02f, W * 0.02f, paint)
        paint.color = 0xFF8E9A86.toInt(); c.drawRect(W * 0.445f, H * 0.23f, W * 0.555f, H * 0.35f, paint)
        paint.color = 0xFFFAFAF6.toInt()
        path.reset(); path.moveTo(W * 0.3f, H * 0.83f); path.quadTo(W * 0.5f, H * 0.76f, W * 0.72f, H * 0.82f)
        path.lineTo(W * 0.72f, H * 0.89f); path.quadTo(W * 0.5f, H * 0.83f, W * 0.3f, H * 0.9f); path.close()
        c.drawPath(path, paint)
        star(c, W * 0.2f, H * 0.3f, W * 0.025f, 0xFFF7E26B.toInt())
        star(c, W * 0.82f, H * 0.32f, W * 0.022f, 0xFFF4B6C2.toInt())
        star(c, W * 0.88f, H * 0.6f, W * 0.02f, 0xFFF7E26B.toInt())
        star(c, W * 0.14f, H * 0.62f, W * 0.018f, 0xFFF4B6C2.toInt())
        star(c, W * 0.6f, H * 0.76f, W * 0.018f, 0xFFF7E26B.toInt())
        // the four-petal pad behind the up / down buttons
        val cx = W * 0.3f; val cy = H * 0.55f; val pr = H * 0.075f
        paint.color = 0xFFE2BE33.toInt()
        c.drawOval(cx - pr * 2.3f, cy - pr * 0.55f, cx - pr * 0.6f, cy + pr * 0.55f, paint)
        c.drawOval(cx + pr * 0.6f, cy - pr * 0.55f, cx + pr * 2.3f, cy + pr * 0.55f, paint)
    }

    private fun drawOnmyou(c: Canvas) {
        val W = width.toFloat(); val H = height.toFloat()
        paint.shader = LinearGradient(0f, 0f, 0f, H, 0xFF2A1612.toInt(), 0xFF120A08.toInt(), Shader.TileMode.CLAMP)
        c.drawRect(0f, 0f, W, H, paint); paint.shader = null
        // talismans hanging at the sides
        for ((i, x) in listOf(W * 0.015f, W * 0.94f).withIndex()) {
            paint.color = 0xFFF1E6C8.toInt(); c.drawRect(x, H * 0.05f, x + W * 0.045f, H * 0.62f, paint)
            paint.color = 0xFFB3201B.toInt()
            c.drawRect(x + W * 0.008f, H * 0.08f, x + W * 0.037f, H * 0.11f, paint)
            stroke.color = 0xFF1C1414.toInt(); stroke.strokeWidth = W * 0.004f
            for (k in 0 until 5) c.drawLine(x + W * 0.012f, H * (0.16f + k * 0.08f) + i * 4, x + W * 0.033f, H * (0.2f + k * 0.08f), stroke)
        }
        // yin-yang seal behind the buttons
        val cx = W * 0.5f; val cy = H * 0.85f; val r = H * 0.12f
        paint.color = 0xFFF2E8D0.toInt(); c.drawCircle(cx, cy, r, paint)
        paint.color = 0xFF1C1414.toInt(); c.drawArc(cx - r, cy - r, cx + r, cy + r, 90f, 180f, true, paint)
        c.drawCircle(cx, cy - r / 2, r / 2, paint)
        paint.color = 0xFFF2E8D0.toInt(); c.drawCircle(cx, cy + r / 2, r / 2, paint)
        c.drawCircle(cx, cy - r / 2, r / 7, paint)
        paint.color = 0xFF1C1414.toInt(); c.drawCircle(cx, cy + r / 2, r / 7, paint)
        stroke.color = 0xFFB3201B.toInt(); stroke.strokeWidth = r * 0.08f; c.drawCircle(cx, cy, r, stroke)
    }

    private fun drawPunch(c: Canvas) {
        val W = width.toFloat(); val H = height.toFloat()
        c.drawColor(0xFFF5A9A0.toInt())
        // red speed lines out from the centre
        paint.color = 0xFFE0281E.toInt()
        val cx = W / 2; val cy = H * 0.4f; val R = max(W, H)
        for (i in 0 until 36) {
            val a = i * PI * 2 / 36 + 0.04 * (i % 3)
            path.reset()
            path.moveTo(cx + (cos(a) * R * 0.35f).toFloat(), cy + (sin(a) * R * 0.35f).toFloat())
            path.lineTo(cx + (cos(a - 0.05) * R).toFloat(), cy + (sin(a - 0.05) * R).toFloat())
            path.lineTo(cx + (cos(a + 0.05) * R).toFloat(), cy + (sin(a + 0.05) * R).toFloat())
            path.close(); c.drawPath(path, paint)
        }
        // deck planks along the bottom
        val top = H * 0.74f
        paint.color = 0xFF8A5A2E.toInt(); c.drawRect(0f, top, W, H, paint)
        stroke.color = 0xFF5E3B1C.toInt(); stroke.strokeWidth = H * 0.006f
        for (k in 1 until 4) c.drawLine(0f, top + (H - top) * k / 4, W, top + (H - top) * k / 4, stroke)
        for (k in 0 until 6) c.drawLine(W * (k * 0.19f + 0.07f), top + (H - top) * (k % 4) / 4, W * (k * 0.19f + 0.07f), top + (H - top) * ((k % 4) + 1) / 4, stroke)
    }

    private fun drawDrums(c: Canvas, held: Int) {
        val W = width.toFloat(); val H = height.toFloat()
        paint.shader = LinearGradient(0f, 0f, W, H, intArrayOf(0xFF1D2A52.toInt(), 0xFF3B4C80.toInt(), 0xFF2A1F4A.toInt()), null, Shader.TileMode.CLAMP)
        c.drawRect(0f, 0f, W, H, paint); paint.shader = null
        paint.color = 0x22FFFFFF
        for (k in 0 until 40) c.drawCircle((k * 97 % 100) / 100f * W, (k * 53 % 100) / 100f * H, 1.5f + (k % 3), paint)
        for (b in btns) {
            val down = held and b.bit != 0
            if (b.bit == 0x01 || b.bit == 0x02) {
                // a taiko: red-lacquered rim, studs, skin
                paint.color = 0xFF7A1A12.toInt(); c.drawCircle(b.cx, b.cy, b.r * 1.12f, paint)
                paint.color = 0xFFC9A64A.toInt()
                for (k in 0 until 16) { val a = k * PI / 8; c.drawCircle(b.cx + (cos(a) * b.r * 1.06f).toFloat(), b.cy + (sin(a) * b.r * 1.06f).toFloat(), b.r * 0.025f, paint) }
                paint.shader = RadialGradient(b.cx, b.cy - b.r * 0.2f, b.r, if (down) 0xFFD8C9A6.toInt() else 0xFFF3E8CE.toInt(), 0xFFC9B48A.toInt(), Shader.TileMode.CLAMP)
                c.drawCircle(b.cx, b.cy, b.r * (if (down) 0.96f else 1f), paint); paint.shader = null
                // the three-comma crest, plain
                paint.color = 0x55A02018
                for (k in 0 until 3) { val a = k * 2 * PI / 3; c.drawCircle(b.cx + (cos(a) * b.r * 0.25f).toFloat(), b.cy + (sin(a) * b.r * 0.25f).toFloat(), b.r * 0.16f, paint) }
            } else {
                // a drumstick's flame tip (the rim hits)
                val dir = if (b.cx < W / 2) 1f else -1f
                stroke.color = 0xFF8C1C12.toInt(); stroke.strokeWidth = b.r * 0.35f; stroke.strokeCap = Paint.Cap.ROUND
                c.drawLine(b.cx, b.cy, b.cx + dir * b.r * 2.6f, b.cy - b.r * 1.6f, stroke)
                stroke.strokeCap = Paint.Cap.BUTT
                paint.shader = RadialGradient(b.cx, b.cy, b.r, if (down) 0xFFFFE08A.toInt() else 0xFFFF9A3C.toInt(), 0xFFD8381E.toInt(), Shader.TileMode.CLAMP)
                c.drawCircle(b.cx, b.cy, b.r, paint); paint.shader = null
            }
        }
    }

    private fun drawRainbow(c: Canvas) {
        val W = width.toFloat(); val H = height.toFloat()
        paint.shader = LinearGradient(0f, 0f, W, 0f, intArrayOf(0xFFA6E36B.toInt(), 0xFFF06EB4.toInt(), 0xFFFFF07A.toInt(), 0xFF7FD3F5.toInt()), null, Shader.TileMode.CLAMP)
        c.drawRect(0f, 0f, W, H, paint); paint.shader = null
        paint.color = 0x55FFFFFF; c.drawRect(0f, 0f, W, H, paint)
        for (k in 0 until 18) sparkle(c, (k * 61 % 100) / 100f * W, (k * 37 % 100) / 100f * H, 6f + (k % 4) * 4f, Color.WHITE)
        // two butterflies
        for ((x, y, s) in listOf(Triple(W * 0.18f, H * 0.84f, H * 0.07f), Triple(W * 0.82f, H * 0.84f, H * 0.07f))) {
            paint.color = 0xFFE83E8C.toInt()
            c.drawOval(x - s * 1.1f, y - s * 0.9f, x - s * 0.05f, y + s * 0.05f, paint)
            c.drawOval(x + s * 0.05f, y - s * 0.9f, x + s * 1.1f, y + s * 0.05f, paint)
            paint.color = 0xFFF7A8CF.toInt()
            c.drawOval(x - s * 0.8f, y, x - s * 0.05f, y + s * 0.7f, paint)
            c.drawOval(x + s * 0.05f, y, x + s * 0.8f, y + s * 0.7f, paint)
            paint.color = 0xFF7A2A5C.toInt(); c.drawRoundRect(x - s * 0.08f, y - s * 0.7f, x + s * 0.08f, y + s * 0.6f, s * 0.08f, s * 0.08f, paint)
            paint.color = 0xFF3FB07A.toInt(); c.drawCircle(x, y - s * 0.15f, s * 0.12f, paint)
        }
    }

    private fun drawHero(c: Canvas) {
        val W = width.toFloat(); val H = height.toFloat()
        paint.shader = LinearGradient(0f, 0f, 0f, H, 0xFF0E1530.toInt(), 0xFF2A3A6A.toInt(), Shader.TileMode.CLAMP)
        c.drawRect(0f, 0f, W, H, paint); paint.shader = null
        paint.color = 0x55FFFFFF
        for (k in 0 until 30) c.drawCircle((k * 89 % 100) / 100f * W, (k * 23 % 70) / 100f * H, 1.5f, paint)
        // skyline
        paint.color = 0xFF0A0F22.toInt()
        var x = 0f; var k = 0
        while (x < W) { val bw = W * (0.05f + (k * 7 % 5) * 0.012f); val bh = H * (0.12f + (k * 13 % 7) * 0.025f); c.drawRect(x, H - bh, x + bw, H, paint); x += bw + W * 0.005f; k++ }
        paint.color = 0xFFF2D46A.toInt()
        for (i in 0 until 25) c.drawRect((i * 41 % 100) / 100f * W, H * (0.88f + (i % 4) * 0.025f), (i * 41 % 100) / 100f * W + 4f, H * (0.88f + (i % 4) * 0.025f) + 5f, paint)
        // silver frame with red stripes round the camera window
        val f = RectF(cam).apply { inset(-W * 0.04f, -H * 0.04f) }
        paint.shader = LinearGradient(f.left, f.top, f.right, f.bottom, intArrayOf(0xFFE8ECF0.toInt(), 0xFF9AA4AE.toInt(), 0xFFDDE2E8.toInt()), null, Shader.TileMode.CLAMP)
        c.drawRoundRect(f, W * 0.04f, W * 0.04f, paint); paint.shader = null
        paint.color = 0xFFD0202A.toInt()
        c.drawRect(f.left, f.top + f.height() * 0.25f, f.left + W * 0.025f, f.bottom - f.height() * 0.25f, paint)
        c.drawRect(f.right - W * 0.025f, f.top + f.height() * 0.25f, f.right, f.bottom - f.height() * 0.25f, paint)
    }

    /** a camera game's unit: [paper] behind, two sweeps of colour and the case with its label and lens */
    private fun drawUnit(c: Canvas, paper: Int, sweep: Int, line: Int, top: Int, bottom: Int) {
        val W = width.toFloat(); val H = height.toFloat()
        c.drawColor(paper)
        // a swirl behind everything
        stroke.color = sweep; stroke.strokeWidth = H * 0.05f
        c.drawArc(-W * 0.2f, -H * 0.3f, W * 1.2f, H * 1.3f, 200f, 140f, false, stroke)
        stroke.color = line; stroke.strokeWidth = H * 0.02f
        c.drawArc(-W * 0.1f, -H * 0.1f, W * 1.1f, H * 1.4f, 190f, 100f, false, stroke)
        // the unit as the base the keys sit on, with its label and lens
        val u = RectF(W * 0.04f, H * 0.68f, W * 0.96f, H * 0.98f)
        paint.color = 0x44000000; c.drawRoundRect(u.left + 6, u.top + 8, u.right + 6, u.bottom + 8, W * 0.03f, W * 0.03f, paint)
        paint.color = Color.BLACK; paint.shader = LinearGradient(u.left, u.top, u.right, u.bottom, top, bottom, Shader.TileMode.CLAMP)
        c.drawRoundRect(u, W * 0.03f, W * 0.03f, paint); paint.shader = null
        paint.color = sweep; c.drawRoundRect(u.left + W * 0.03f, u.top + u.height() * 0.3f, u.left + W * 0.14f, u.bottom - u.height() * 0.3f, W * 0.01f, W * 0.01f, paint)
        val lx = u.left + W * 0.66f; val ly = u.centerY(); val lr = u.height() * 0.22f
        paint.color = 0xFF0C1426.toInt(); c.drawRoundRect(lx - lr, ly - lr, lx + lr, ly + lr, lr * 0.3f, lr * 0.3f, paint)
        paint.color = 0xFF3A4A6A.toInt(); c.drawCircle(lx, ly, lr * 0.55f, paint)
        paint.color = 0x88FFFFFF.toInt(); c.drawCircle(lx - lr * 0.2f, ly - lr * 0.2f, lr * 0.14f, paint)
    }

    /** Naruto's blue box: the lens with its four screws, the two keys, a seam, a plain lid label and the orange strip along the front */
    private fun drawNinjaBox(c: Canvas) {
        val W = width.toFloat(); val H = height.toFloat()
        c.drawColor(0xFFF4F1EA.toInt())
        stroke.color = 0xFFF08A1C.toInt(); stroke.strokeWidth = H * 0.05f; c.drawArc(-W * 0.2f, -H * 0.3f, W * 1.2f, H * 1.3f, 200f, 140f, false, stroke)
        val l = W * 0.04f; val t = H * 0.66f; val r = W * 0.96f; val b = H * 0.985f; val q = W * 0.015f
        paint.color = 0x44000000; c.drawRoundRect(l + 6, t + 8, r + 6, b + 8, q, q, paint)
        paint.color = 0xFF2C5EB8.toInt(); c.drawRoundRect(l, t, r, b, q, q, paint)
        paint.color = 0xFF1E4488.toInt(); c.drawRect(l, H * 0.885f, r, b - q, paint); c.drawRoundRect(l, b - q * 3, r, b, q, q, paint)
        stroke.color = 0xFF183870.toInt(); stroke.strokeWidth = H * 0.008f; c.drawLine(W * 0.575f, t, W * 0.575f, b, stroke)
        // the lens
        val x = W * 0.145f; val y = H * 0.79f; val s = H * 0.075f
        paint.color = 0xFF17181C.toInt(); c.drawRect(x - s, y - s, x + s, y + s, paint)
        paint.color = 0xFFC8B070.toInt(); for (sx in intArrayOf(-1, 1)) for (sy in intArrayOf(-1, 1)) c.drawCircle(x + sx * s * 0.72f, y + sy * s * 0.72f, s * 0.12f, paint)
        paint.color = 0xFF3A4A6A.toInt(); c.drawCircle(x, y, s * 0.42f, paint); paint.color = 0x99FFFFFF.toInt(); c.drawCircle(x - s * 0.14f, y - s * 0.14f, s * 0.1f, paint)
        // the lid's label, a plain whirl
        c.save(); c.clipRect(W * 0.61f, H * 0.695f, W * 0.925f, H * 0.86f); c.drawColor(0xFFD8431C.toInt())
        val cx = W * 0.77f; val cy = H * 0.778f
        for (k in 5 downTo 1) { paint.color = if (k % 2 == 0) 0xFFF6B41C.toInt() else 0xFF1C9C8C.toInt(); c.drawOval(cx - k * W * 0.045f, cy - k * H * 0.03f, cx + k * W * 0.045f, cy + k * H * 0.03f, paint) }
        c.restore()
        paint.color = 0xFFF08A1C.toInt(); c.drawRect(W * 0.61f, H * 0.905f, W * 0.94f, H * 0.965f, paint)
        paint.color = 0xFFF6C060.toInt(); for (k in 0 until 7) c.drawCircle(W * (0.64f + k * 0.045f), H * 0.935f, H * 0.012f, paint)
    }

    private fun drawExplorer(c: Canvas) {
        val W = width.toFloat(); val H = height.toFloat()
        // an old map: parchment, a dotted route, mountains and a compass rose
        paint.shader = RadialGradient(W * 0.5f, H * 0.45f, max(W, H) * 0.75f, 0xFFF1E2B8.toInt(), 0xFFC9A66B.toInt(), Shader.TileMode.CLAMP)
        c.drawRect(0f, 0f, W, H, paint); paint.shader = null
        stroke.color = 0x88A0522D.toInt(); stroke.strokeWidth = H * 0.012f
        stroke.pathEffect = DashPathEffect(floatArrayOf(H * 0.03f, H * 0.025f), 0f)
        path.reset(); path.moveTo(W * 0.04f, H * 0.9f)
        path.cubicTo(W * 0.3f, H * 0.7f, W * 0.55f, H * 0.98f, W * 0.96f, H * 0.82f)
        c.drawPath(path, stroke); stroke.pathEffect = null
        paint.color = 0x66805A30
        for ((mx, ms) in listOf(W * 0.62f to H * 0.1f, W * 0.7f to H * 0.07f, W * 0.08f to H * 0.08f)) {
            path.reset(); path.moveTo(mx - ms, H * 0.2f); path.lineTo(mx, H * 0.2f - ms * 1.4f); path.lineTo(mx + ms, H * 0.2f); path.close()
            c.drawPath(path, paint)
        }
        // compass rose, top right
        val cx = W * 0.9f; val cy = H * 0.16f; val r = H * 0.1f
        stroke.color = 0xFF7A4A22.toInt(); stroke.strokeWidth = 3f
        c.drawCircle(cx, cy, r, stroke)
        paint.color = 0xFF7A4A22.toInt()
        for (k in 0 until 4) {
            val a = k * PI / 2
            path.reset()
            path.moveTo(cx + (cos(a) * r * 1.25f).toFloat(), cy + (sin(a) * r * 1.25f).toFloat())
            path.lineTo(cx + (cos(a + PI / 2) * r * 0.18f).toFloat(), cy + (sin(a + PI / 2) * r * 0.18f).toFloat())
            path.lineTo(cx + (cos(a - PI / 2) * r * 0.18f).toFloat(), cy + (sin(a - PI / 2) * r * 0.18f).toFloat())
            path.close(); c.drawPath(path, paint)
        }
        // the mat under the two pads, and the trigger's guard
        val padL = btns.firstOrNull { it.bit == 0x04 }; val padR = btns.firstOrNull { it.bit == 0x02 }; val trig = btns.firstOrNull { it.bit == 0x01 }
        if (padL != null && padR != null) {
            paint.color = 0xFF1E3B2A.toInt()
            c.drawRoundRect(padL.cx - padL.r * 1.4f, padL.cy - padL.r * 1.5f, padR.cx + padR.r * 1.4f, padR.cy + padR.r * 1.5f, padL.r * 0.4f, padL.r * 0.4f, paint)
            stroke.color = 0xFFE0B040.toInt(); stroke.strokeWidth = 4f
            c.drawRoundRect(padL.cx - padL.r * 1.3f, padL.cy - padL.r * 1.4f, padR.cx + padR.r * 1.3f, padR.cy + padR.r * 1.4f, padL.r * 0.35f, padL.r * 0.35f, stroke)
        }
        if (trig != null) {
            paint.color = 0xFF3A3A40.toInt()
            c.drawCircle(trig.cx, trig.cy, trig.r * 1.22f, paint)
            stroke.color = 0xFFB8BCC4.toInt(); stroke.strokeWidth = 5f
            c.drawCircle(trig.cx, trig.cy, trig.r * 1.22f, stroke)
        }
        text.color = 0xFF5A3A1A.toInt(); text.textSize = H * 0.065f
        c.drawText("step ◀ ▶ to aim and choose  ·  trigger to shoot and pick", W * 0.5f, H * 0.94f, text)
        if (trig != null) { text.color = Color.WHITE; text.textSize = trig.r * 0.42f; c.drawText("FIRE", trig.cx, trig.cy + text.textSize * 0.36f, text) }
    }

    private fun drawMirror(c: Canvas) {
        val W = width.toFloat(); val H = height.toFloat()
        paint.shader = RadialGradient(W * 0.5f, H * 0.5f, max(W, H) * 0.7f, 0xFF4A0E12.toInt(), 0xFF120406.toInt(), Shader.TileMode.CLAMP)
        c.drawRect(0f, 0f, W, H, paint); paint.shader = null
        // shards of a broken mirror radiating from a point, with silver edges
        val ox = W * 0.62f; val oy = H * 0.38f
        stroke.color = 0x88D8E0EA.toInt(); stroke.strokeWidth = 2f
        for (k in 0 until 14) {
            val a1 = k * 2 * PI / 14 + 0.2 * sin(k * 1.7); val a2 = (k + 1) * 2 * PI / 14 + 0.2 * sin((k + 1) * 1.7)
            val r1 = max(W, H) * (0.5f + 0.25f * ((k * 7) % 5) / 5f)
            path.reset(); path.moveTo(ox, oy)
            path.lineTo(ox + (cos(a1) * r1).toFloat(), oy + (sin(a1) * r1).toFloat())
            path.lineTo(ox + (cos(a2) * r1 * 0.9f).toFloat(), oy + (sin(a2) * r1 * 0.9f).toFloat()); path.close()
            paint.color = if (k % 3 == 0) 0x22B8C4D4 else if (k % 3 == 1) 0x14FFFFFF else 0x0AFF4040
            c.drawPath(path, paint); c.drawPath(path, stroke)
        }
        // the keys sit on a dark metal plate
        val l = btns.firstOrNull { it.bit == 0x04 }; val r = btns.firstOrNull { it.bit == 0x01 }
        if (l != null && r != null) {
            paint.color = 0xEE1C1E24.toInt()
            c.drawRoundRect(l.cx - l.r * 1.5f, l.cy - l.r * 1.5f, r.cx + r.r * 1.5f, r.cy + r.r * 1.5f, l.r * 0.5f, l.r * 0.5f, paint)
            stroke.color = 0xFF9AA2AE.toInt(); stroke.strokeWidth = 4f
            c.drawRoundRect(l.cx - l.r * 1.5f, l.cy - l.r * 1.5f, r.cx + r.r * 1.5f, r.cy + r.r * 1.5f, l.r * 0.5f, l.r * 0.5f, stroke)
        }
        text.color = 0xFFE8D8C8.toInt(); text.textSize = H * 0.06f
        c.drawText("▶ next  ·  OK picks  ·  ● attacks in battle", W * 0.5f, H * 0.92f, text)
    }

    private fun drawParade(c: Canvas) {
        val W = width.toFloat(); val H = height.toFloat()
        // a light stage: a five-line staff with notes drifting along it, and confetti
        paint.shader = LinearGradient(0f, 0f, 0f, H, 0xFFFFF4D6.toInt(), 0xFFF7C6D9.toInt(), Shader.TileMode.CLAMP)
        c.drawRect(0f, 0f, W, H, paint); paint.shader = null
        stroke.color = 0x55803060; stroke.strokeWidth = 2.5f
        val top = H * 0.08f; val gap = H * 0.035f
        for (i in 0 until 5) c.drawLine(W * 0.04f, top + i * gap, W * 0.96f, top + i * gap, stroke)
        paint.color = 0xAA803060.toInt()
        for ((k, nx) in listOf(0.12f, 0.27f, 0.41f, 0.58f, 0.72f, 0.87f).withIndex()) {
            val ny = top + gap * (k % 4 + 0.5f); val x = W * nx
            c.drawOval(x - gap * 0.7f, ny - gap * 0.5f, x + gap * 0.7f, ny + gap * 0.5f, paint)
            c.drawRect(x + gap * 0.55f, ny - gap * 3f, x + gap * 0.7f, ny, paint)
        }
        val conf = intArrayOf(0xFF2F6FD8.toInt(), 0xFFF2C230.toInt(), 0xFF2FA84F.toInt(), 0xFFE04A6A.toInt())
        for (i in 0 until 26) {
            paint.color = conf[i % 4]
            val x = W * ((i * 37 % 100) / 100f); val y = H * (0.28f + (i * 53 % 60) / 100f)
            c.save(); c.rotate((i * 41 % 90).toFloat(), x, y); c.drawRect(x, y, x + H * 0.02f, y + H * 0.008f, paint); c.restore()
        }
        // the unit: a rounded white tray under the three keys
        val l = btns.firstOrNull { it.bit == 0x80 }; val rr = btns.firstOrNull { it.bit == 0x40 }
        if (l != null && rr != null) {
            paint.color = 0xFFFDFDFD.toInt()
            c.drawRoundRect(l.cx - l.r * 1.45f, l.cy - l.r * 1.4f, rr.cx + rr.r * 1.45f, rr.cy + rr.r * 1.4f, l.r * 0.7f, l.r * 0.7f, paint)
            stroke.color = 0xFFE04A6A.toInt(); stroke.strokeWidth = 5f
            c.drawRoundRect(l.cx - l.r * 1.45f, l.cy - l.r * 1.4f, rr.cx + rr.r * 1.45f, rr.cy + rr.r * 1.4f, l.r * 0.7f, l.r * 0.7f, stroke)
        }
        text.color = 0xFF803060.toInt(); text.textSize = H * 0.065f
        c.drawText("blue / green pick  ·  yellow decides  ·  tap in time with the notes", W * 0.5f, H * 0.93f, text)
    }

    private fun drawCamera(c: Canvas, held: Int) {
        val W = width.toFloat()
        val frame = when (theme) { "onmyou" -> 0xFFB3201B.toInt(); "punch" -> 0xFF5E3B1C.toInt(); "rainbow" -> 0xFFFFFFFF.toInt(); "ninja", "aura", "aura2" -> 0xFFF08A1C.toInt(); "dragon" -> 0xFF3FA0F0.toInt(); "ham" -> 0xFFF09030.toInt(); "pom" -> 0xFFC8203C.toInt(); else -> 0xFF9AA4AE.toInt() }
        paint.color = 0xCC0B0B12.toInt(); c.drawRoundRect(cam, W * 0.03f, W * 0.03f, paint)
        stroke.color = frame; stroke.strokeWidth = W * 0.008f; c.drawRoundRect(cam, W * 0.03f, W * 0.03f, stroke)
        // faint grid, the camera's 32 x 31 pixels in eights
        stroke.color = 0x22FFFFFF; stroke.strokeWidth = 1f
        for (k in 1 until 8) {
            c.drawLine(cam.left + cam.width() * k / 8, cam.top, cam.left + cam.width() * k / 8, cam.bottom, stroke)
            c.drawLine(cam.left, cam.top + cam.height() * k / 8, cam.right, cam.top + cam.height() * k / 8, stroke)
        }
        text.textSize = cam.height() * 0.07f; text.color = 0x88FFFFFF.toInt()
        c.drawText(when (theme) { "onmyou" -> "swing down to strike  ·  hold ⇧ for the menu"; "punch", "ninja", "dragon", "aura", "aura2" -> "drag the gloves  ·  tap to punch"; "ham", "pom" -> "drag your hands  ·  tap to reach"; else -> "drag your hands" }, cam.centerX(), cam.bottom - cam.height() * 0.05f, text)
        for (g in 0 until nStickers) {
            val p = stickers[g]
            val x = cam.centerX() + p.x * cam.width() / 2; val y = cam.centerY() + p.y * cam.height() / 2
            val hit = held and (PUNCH_L shl g) != 0
            val r = cam.height() * (if (hit) 0.13f else 0.1f)
            paint.shader = RadialGradient(x, y, r * 1.8f, 0xAAFFFFFF.toInt(), 0x00FFFFFF, Shader.TileMode.CLAMP)
            c.drawCircle(x, y, r * 1.8f, paint); paint.shader = null
            if (theme == "ham") {
                // a fluffy white glove with its lilac cuff
                paint.color = 0xFFA8A0C8.toInt(); c.drawRoundRect(x - r * 0.7f, y + r * 0.5f, x + r * 0.7f, y + r * 1.35f, r * 0.2f, r * 0.2f, paint)
                paint.color = 0xFFFDFBF4.toInt(); for (k in 0 until 12) { val a = Math.toRadians(k * 30.0); c.drawCircle(x + r * 0.78f * Math.cos(a).toFloat(), y + r * 0.78f * Math.sin(a).toFloat(), r * 0.3f, paint) }; c.drawCircle(x, y, r * 0.85f, paint)
            } else if (theme == "pom") {
                // a tinsel pom-pom, a white and a red one, on its ring
                stroke.color = 0xFFD8C8A8.toInt(); stroke.strokeWidth = r * 0.14f; c.drawCircle(x, y + r * 1.2f, r * 0.26f, stroke)
                for (k in 0 until 40) { val a = Math.toRadians(k * 9.0); stroke.strokeWidth = r * 0.13f; stroke.color = if (g == 0) (if (k % 2 == 0) 0xFFFFFFFF.toInt() else 0xFFD0D4DC.toInt()) else (if (k % 2 == 0) 0xFFD8203C.toInt() else 0xFF9C0C24.toInt()); val q = r * (if (k % 3 == 0) 1.22f else 1.05f); c.drawLine(x, y, x + q * Math.cos(a).toFloat(), y + q * Math.sin(a).toFloat(), stroke) }
                paint.color = 0xFFF4F0F0.toInt(); c.drawCircle(x, y, r * 0.42f, paint)
            } else {
                paint.color = if (g == 0) 0xFFE8E8F0.toInt() else 0xFFD8DCE6.toInt()
                c.drawRoundRect(x - r, y - r, x + r, y + r, r * 0.25f, r * 0.25f, paint)
                paint.color = 0x66FFFFFF; c.drawRect(x - r * 0.7f, y - r * 0.7f, x, y, paint)
            }
            text.textSize = r * 0.8f; text.color = 0xFF30384A.toInt()
            if (nStickers > 1) c.drawText(if (g == 0) "L" else "R", x, y + r * 0.3f, text)
        }
    }

    private fun drawButton(c: Canvas, b: Btn, down: Boolean) {
        if (b.square) {
            paint.color = 0x44000000; c.drawRoundRect(b.cx - b.r * 0.92f, b.cy - b.r * 0.86f, b.cx + b.r * 1.04f, b.cy + b.r * 1.08f, b.r * 0.2f, b.r * 0.2f, paint)
            paint.color = if (down) 0xFF3A3E4A.toInt() else b.fill; c.drawRoundRect(b.cx - b.r, b.cy - b.r, b.cx + b.r, b.cy + b.r, b.r * 0.2f, b.r * 0.2f, paint)
            text.textSize = b.r * 1.1f; text.color = b.ink; c.drawText(b.label, b.cx, b.cy + text.textSize * 0.36f, text)
            return
        }
        paint.color = 0x44000000; c.drawCircle(b.cx + b.r * 0.06f, b.cy + b.r * 0.1f, b.r, paint)
        val base = b.fill
        paint.color = Color.BLACK   // (the shadow's see-through colour would thin the key out)
        paint.shader = RadialGradient(b.cx - b.r * 0.3f, b.cy - b.r * 0.35f, b.r * 1.4f,
            if (down) darker(base) else lighter(base), if (down) darker(darker(base)) else base, Shader.TileMode.CLAMP)
        c.drawCircle(b.cx, b.cy + (if (down) b.r * 0.04f else 0f), b.r, paint); paint.shader = null
        if (b.label.isNotEmpty()) {
            text.textSize = b.r * 1.0f; text.color = b.ink
            c.drawText(b.label, b.cx, b.cy + text.textSize * 0.36f, text)
        }
    }

    private fun lighter(c: Int) = Color.rgb(min(255, Color.red(c) + 40), min(255, Color.green(c) + 40), min(255, Color.blue(c) + 40))
    private fun darker(c: Int) = Color.rgb(Color.red(c) * 3 / 4, Color.green(c) * 3 / 4, Color.blue(c) * 3 / 4)

    // ---- touch ----

    private fun btnAt(x: Float, y: Float): Int {
        for (b in btns) if (hypot(x - b.cx, y - b.cy) < b.r * 1.25f) return b.bit
        return 0
    }

    private fun stickerAt(x: Float, y: Float): Int {
        if (!hasCamera(theme) || !RectF(cam).apply { inset(-30f, -30f) }.contains(x, y)) return -1
        var best = -1; var bd = Float.MAX_VALUE
        for (g in 0 until nStickers) {
            val sx = cam.centerX() + stickers[g].x * cam.width() / 2; val sy = cam.centerY() + stickers[g].y * cam.height() / 2
            val d = hypot(x - sx, y - sy)
            if (d < bd) { bd = d; best = g }
        }
        return best
    }

    private fun moveSticker(g: Int, x: Float, y: Float) {
        stickers[g].x = ((x - cam.centerX()) / (cam.width() / 2)).coerceIn(-1f, 1f)
        stickers[g].y = ((y - cam.centerY()) / (cam.height() / 2)).coerceIn(-1f, 1f)
        onAnalog?.invoke(g, stickers[g].x, stickers[g].y)
    }

    private fun punch(g: Int) {
        if (theme == "onmyou") return
        punchMask = punchMask or (PUNCH_L shl g)
        punchEnd[g] = System.currentTimeMillis() + 180
        performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
        send()
        postInvalidate()
    }

    private fun send() {
        var m = 0
        for (v in pointerBtn.values) m = m or v
        if (m and touchMask.inv() != 0) performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
        touchMask = m
        onInput?.invoke(m or punchMask)
        invalidate()
    }

    @SuppressLint("ClickableViewAccessibility")
    override fun onTouchEvent(e: MotionEvent): Boolean {
        val i = e.actionIndex
        val id = e.getPointerId(i)
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN, MotionEvent.ACTION_POINTER_DOWN -> {
                val x = e.getX(i); val y = e.getY(i)
                val b = btnAt(x, y)
                if (b != 0) { pointerBtn[id] = b; send(); return true }
                val g = stickerAt(x, y)
                if (g >= 0) { pointerSticker[id] = g; downAt[id] = PointF(x, y); downTime[id] = e.eventTime; moveSticker(g, x, y); invalidate() }
            }
            MotionEvent.ACTION_MOVE -> {
                for (j in 0 until e.pointerCount) {
                    val pid = e.getPointerId(j)
                    val x = e.getX(j); val y = e.getY(j)
                    pointerSticker[pid]?.let { g ->
                        val d0 = downAt[pid]
                        // a quick flick upwards is a punch, wherever the sticker is
                        if (d0 != null && d0.y - y > cam.height() * 0.25f && e.eventTime - (downTime[pid] ?: 0L) < 250) { punch(g); downAt[pid] = PointF(x, y); downTime[pid] = e.eventTime }
                        moveSticker(g, x, y)
                    }
                    if (pointerBtn.containsKey(pid)) pointerBtn[pid] = btnAt(x, y)
                }
                send()
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_POINTER_UP, MotionEvent.ACTION_CANCEL -> {
                pointerSticker.remove(id)?.let { g ->
                    val d0 = downAt[id]
                    val t0 = downTime[id] ?: 0L
                    if (d0 != null && hypot(e.getX(i) - d0.x, e.getY(i) - d0.y) < 20f && e.eventTime - t0 < 300) punch(g)
                }
                downAt.remove(id); downTime.remove(id)
                pointerBtn.remove(id)
                if (e.actionMasked == MotionEvent.ACTION_CANCEL) { pointerBtn.clear(); pointerSticker.clear() }
                send()
            }
        }
        return true
    }
}
