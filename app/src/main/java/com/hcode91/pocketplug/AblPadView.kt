package com.hcode91.pocketplug

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.*
import android.view.HapticFeedbackConstants
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.View
import kotlin.math.atan2
import kotlin.math.hypot

/**
 * The controllers of the 2000s plug-into-the-TV sports and joystick games
 * (the TV above shows the game). One view, drawn per [style]:
 *
 *  - "pinball":  a pinball front panel: two flipper buttons on the sides, a
 *                spring plunger in the middle (hold to pull it back), NUDGE,
 *                START and SELECT. NES pad bits.
 *  - "pingpong": a table-tennis bat; tap the rubber to swing (and to choose),
 *                arrows and cancel on the handle. NES pad bits.
 *  - "baseball": the sensor baseball set: a home-plate base with red keys along
 *                its top (arrows, SELECT, START), a ball-shaped B button (medium
 *                swing) and a black bat to tap for a full swing (A). NES pad bits.
 *  - "gear":     the motion gear for the Elan EU3A14 fighting games: two black
 *                gauntlets with two strike pads each (guard/punch, jab/kick), the
 *                chest plate (spin) and the base unit's round blue PAUSE key. Bits: pause 0, punch 4, kick 5,
 *                guard 6, jab 7, spin 9.
 *  - "minijoy":  two teal-and-white mini joysticks with grey-green ball tops,
 *                one per player (player 2 in bits 8-15).
 *  - "tennis":   a racket (tap or swipe the strings to swing, the handle button
 *                tosses the ball to serve) and the receiver's own buttons for the menus.
 *  - "kickbox":  two gloves (punch), two foot pads (kick), a guard button and
 *                the receiver's buttons for the menus.
 *  - "fourplay": four pads for the 4 Player System, two by two; player 1's
 *                has START and SELECT.
 *  - "flashback": the 2004 retro console's joystick (black base and stick,
 *                orange fire buttons on both top corners, PAUSE and SELECT)
 *                beside the console itself (red label band, POWER light,
 *                RESET). NES pad bits; RESET restarts the machine.
 *
 *  - "backyard": a chunky green pad with a yellow D-pad, A/B/X/Y and PAUSE
 *                (SPG2xx bits: directions 0-3, A 4, B 5, X 6, Y 7, pause 8).
 *  - "mattore":  two floor mats side by side, each four coloured panels
 *                (blue, yellow, red, green) and a SELECT button; player 1 in
 *                bits 4-8, player 2 in bits 9-13.
 *  - "keroro":   a green octagonal floor mat with four round pads in a row:
 *                X (cancel), red (left), green (right) and O (OK); XaviX IN0
 *                bits 0-3.
 *  - "bistro":   the toy kitchen, from a photo: pink worktop with the basket, the sink and
 *                its light blue tap (the yellow lever), the yellow chopping board, the yellow
 *                and blue hand buttons, the four selection keys, the red burner and the oven
 *                strip with the gas knob. The food lies on the shelf above: tap it to put it on
 *                the board. Tapping the burner changes the pan, tapping the knob the flame.
 *
 * No maker's name or logo is drawn.
 */
class AblPadView(ctx: Context, private val style: String) : View(ctx) {

    var onInput: ((Int) -> Unit)? = null
    var onReset: (() -> Unit)? = null
    var externalMask = 0
        set(v) { val rise = v and field.inv(); field = v; if (style == "bistro" && rise and BK_TOGGLES != 0) kitchen(rise and BK_TOGGLES); postInvalidate() }

    companion object {
        // NES-style pad (VT cores)
        const val A = 0x01; const val B = 0x02; const val SELECT = 0x04; const val START = 0x08
        const val UP = 0x10; const val DOWN = 0x20; const val LEFT = 0x40; const val RIGHT = 0x80
        // SPG2xx boards: receiver pad, then the wireless sensors
        const val S_UP = 0x01; const val S_DOWN = 0x02; const val S_LEFT = 0x04; const val S_RIGHT = 0x08
        const val S_OK = 0x10; const val S_BACK = 0x20
        const val SWING = 0x80; const val RACKET_BUTTON = 0x100
        // 4 Player System: player 1 in bits 0-7, players 2-4 in bits 8-13 / 16-21 / 24-29
        const val F_START = 0x01; const val F_SELECT = 0x02; const val F_UP = 0x04; const val F_DOWN = 0x08
        const val F_LEFT = 0x10; const val F_RIGHT = 0x20; const val F_B1 = 0x40; const val F_B2 = 0x80
        const val RESET_KEY = 0x40000000      // console RESET (not an input bit)
        const val G_PAUSE = 0x01; const val G_PUNCH = 0x10; const val G_KICK = 0x20; const val G_GUARD = 0x40; const val G_JAB = 0x80; const val G_SPIN = 0x200
        const val Y_A = 0x10; const val Y_B = 0x20; const val Y_X = 0x40; const val Y_Y = 0x80; const val Y_PAUSE = 0x100
        const val K_X = 0x01; const val K_RED = 0x02; const val K_GREEN = 0x04; const val K_O = 0x08
        // Bistro Kids: XaviX IN0 / IN1; the food on the board goes in bits 16-19
        const val BK_BLUE = 0x01; const val BK_YELLOW = 0x02; const val BK_BOARD = 0x400; const val BK_LEVER = 0x800
        const val BK_UP = 0x10; const val BK_DOWN = 0x20; const val BK_LEFT = 0x40; const val BK_RIGHT = 0x80
        private const val BK_DIRECT = 0x0CF3
        // things that stay put (handled here, never sent as they are): food 1-9, next food, pan, gas
        private const val BK_FOOD1 = 1 shl 17
        const val BK_NEXT_FOOD = 1 shl 26; const val BK_PAN = 1 shl 27; const val BK_GAS = 1 shl 28
        private const val BK_TOGGLES = 0x1FFE0000
        const val M_BLUE = 0x10; const val M_YELLOW = 0x20; const val M_RED = 0x40; const val M_GREEN = 0x80; const val M_SELECT = 0x100
        const val L_PUNCH = 0x80; const val R_PUNCH = 0x100; const val L_KICK = 0x200; const val R_KICK = 0x400; const val GUARD = 0x800

        /** Gamepad / keyboard mapping for each style. */
        fun keyBit(style: String, code: Int): Int {
            if (style == "fourplay") return when (code) {
                KeyEvent.KEYCODE_DPAD_UP, KeyEvent.KEYCODE_W -> F_UP
                KeyEvent.KEYCODE_DPAD_DOWN, KeyEvent.KEYCODE_S -> F_DOWN
                KeyEvent.KEYCODE_DPAD_LEFT, KeyEvent.KEYCODE_A -> F_LEFT
                KeyEvent.KEYCODE_DPAD_RIGHT, KeyEvent.KEYCODE_D -> F_RIGHT
                KeyEvent.KEYCODE_BUTTON_A, KeyEvent.KEYCODE_Z -> F_B1
                KeyEvent.KEYCODE_BUTTON_B, KeyEvent.KEYCODE_X -> F_B2
                KeyEvent.KEYCODE_BUTTON_START, KeyEvent.KEYCODE_ENTER -> F_START
                KeyEvent.KEYCODE_BUTTON_SELECT, KeyEvent.KEYCODE_SHIFT_RIGHT -> F_SELECT
                else -> 0
            }
            if (style == "gear") return when (code) {
                KeyEvent.KEYCODE_BUTTON_A, KeyEvent.KEYCODE_Z -> G_PUNCH
                KeyEvent.KEYCODE_BUTTON_B, KeyEvent.KEYCODE_X -> G_KICK
                KeyEvent.KEYCODE_BUTTON_X, KeyEvent.KEYCODE_C -> G_GUARD
                KeyEvent.KEYCODE_BUTTON_Y, KeyEvent.KEYCODE_V -> G_JAB
                KeyEvent.KEYCODE_BUTTON_R1, KeyEvent.KEYCODE_BUTTON_L1, KeyEvent.KEYCODE_SPACE -> G_SPIN
                KeyEvent.KEYCODE_BUTTON_START, KeyEvent.KEYCODE_ENTER, KeyEvent.KEYCODE_ESCAPE -> G_PAUSE
                else -> 0
            }
            if (style == "keroro") return when (code) {
                KeyEvent.KEYCODE_BUTTON_B, KeyEvent.KEYCODE_ESCAPE, KeyEvent.KEYCODE_X -> K_X
                KeyEvent.KEYCODE_DPAD_LEFT, KeyEvent.KEYCODE_A, KeyEvent.KEYCODE_BUTTON_L1 -> K_RED
                KeyEvent.KEYCODE_DPAD_RIGHT, KeyEvent.KEYCODE_D, KeyEvent.KEYCODE_BUTTON_R1 -> K_GREEN
                KeyEvent.KEYCODE_BUTTON_A, KeyEvent.KEYCODE_ENTER, KeyEvent.KEYCODE_BUTTON_START, KeyEvent.KEYCODE_Z -> K_O
                else -> 0
            }
            if (style == "bistro") return when (code) {
                KeyEvent.KEYCODE_BUTTON_A, KeyEvent.KEYCODE_ENTER, KeyEvent.KEYCODE_BUTTON_START, KeyEvent.KEYCODE_Z -> BK_BLUE
                KeyEvent.KEYCODE_BUTTON_B, KeyEvent.KEYCODE_X -> BK_YELLOW
                KeyEvent.KEYCODE_BUTTON_X, KeyEvent.KEYCODE_SPACE -> BK_BOARD
                KeyEvent.KEYCODE_BUTTON_Y, KeyEvent.KEYCODE_C -> BK_LEVER
                KeyEvent.KEYCODE_DPAD_UP, KeyEvent.KEYCODE_W -> BK_UP
                KeyEvent.KEYCODE_DPAD_DOWN, KeyEvent.KEYCODE_S -> BK_DOWN
                KeyEvent.KEYCODE_DPAD_LEFT, KeyEvent.KEYCODE_A -> BK_LEFT
                KeyEvent.KEYCODE_DPAD_RIGHT, KeyEvent.KEYCODE_D -> BK_RIGHT
                KeyEvent.KEYCODE_BUTTON_L1, KeyEvent.KEYCODE_F -> BK_NEXT_FOOD
                KeyEvent.KEYCODE_BUTTON_R1, KeyEvent.KEYCODE_P -> BK_PAN
                KeyEvent.KEYCODE_BUTTON_SELECT, KeyEvent.KEYCODE_G -> BK_GAS
                else -> 0
            }
            if (style == "mattore") return when (code) {
                KeyEvent.KEYCODE_BUTTON_X, KeyEvent.KEYCODE_DPAD_UP, KeyEvent.KEYCODE_Q -> M_BLUE
                KeyEvent.KEYCODE_BUTTON_Y, KeyEvent.KEYCODE_DPAD_RIGHT, KeyEvent.KEYCODE_W -> M_YELLOW
                KeyEvent.KEYCODE_BUTTON_A, KeyEvent.KEYCODE_DPAD_LEFT, KeyEvent.KEYCODE_A -> M_RED
                KeyEvent.KEYCODE_BUTTON_B, KeyEvent.KEYCODE_DPAD_DOWN, KeyEvent.KEYCODE_S -> M_GREEN
                KeyEvent.KEYCODE_BUTTON_START, KeyEvent.KEYCODE_BUTTON_SELECT, KeyEvent.KEYCODE_ENTER -> M_SELECT
                else -> 0
            }
            val spg = style == "tennis" || style == "kickbox" || style == "backyard"
            val dir = when (code) {
                KeyEvent.KEYCODE_DPAD_UP, KeyEvent.KEYCODE_W -> if (spg) S_UP else UP
                KeyEvent.KEYCODE_DPAD_DOWN, KeyEvent.KEYCODE_S -> if (spg) S_DOWN else DOWN
                KeyEvent.KEYCODE_DPAD_LEFT, KeyEvent.KEYCODE_A -> if (spg) S_LEFT else LEFT
                KeyEvent.KEYCODE_DPAD_RIGHT, KeyEvent.KEYCODE_D -> if (spg) S_RIGHT else RIGHT
                else -> 0
            }
            if (dir != 0) return dir
            return when (style) {
                "tennis" -> when (code) {
                    KeyEvent.KEYCODE_BUTTON_A, KeyEvent.KEYCODE_Z -> SWING
                    KeyEvent.KEYCODE_BUTTON_B, KeyEvent.KEYCODE_X -> RACKET_BUTTON
                    KeyEvent.KEYCODE_BUTTON_START, KeyEvent.KEYCODE_ENTER -> S_OK
                    KeyEvent.KEYCODE_BUTTON_SELECT, KeyEvent.KEYCODE_ESCAPE -> S_BACK
                    else -> 0
                }
                "kickbox" -> when (code) {
                    KeyEvent.KEYCODE_BUTTON_X, KeyEvent.KEYCODE_Q -> L_PUNCH
                    KeyEvent.KEYCODE_BUTTON_Y, KeyEvent.KEYCODE_E -> R_PUNCH
                    KeyEvent.KEYCODE_BUTTON_A, KeyEvent.KEYCODE_Z -> L_KICK
                    KeyEvent.KEYCODE_BUTTON_B, KeyEvent.KEYCODE_C -> R_KICK
                    KeyEvent.KEYCODE_BUTTON_L1, KeyEvent.KEYCODE_BUTTON_R1, KeyEvent.KEYCODE_SPACE -> GUARD
                    KeyEvent.KEYCODE_BUTTON_START, KeyEvent.KEYCODE_ENTER -> S_OK
                    KeyEvent.KEYCODE_BUTTON_SELECT, KeyEvent.KEYCODE_ESCAPE -> S_BACK
                    else -> 0
                }
                "backyard" -> when (code) {
                    KeyEvent.KEYCODE_BUTTON_A, KeyEvent.KEYCODE_Z -> Y_A
                    KeyEvent.KEYCODE_BUTTON_B, KeyEvent.KEYCODE_X -> Y_B
                    KeyEvent.KEYCODE_BUTTON_X, KeyEvent.KEYCODE_C -> Y_X
                    KeyEvent.KEYCODE_BUTTON_Y, KeyEvent.KEYCODE_V -> Y_Y
                    KeyEvent.KEYCODE_BUTTON_START, KeyEvent.KEYCODE_ENTER, KeyEvent.KEYCODE_ESCAPE -> Y_PAUSE
                    else -> 0
                }
                "pinball" -> when (code) {
                    KeyEvent.KEYCODE_BUTTON_L1, KeyEvent.KEYCODE_BUTTON_X, KeyEvent.KEYCODE_Z -> B
                    KeyEvent.KEYCODE_BUTTON_R1, KeyEvent.KEYCODE_BUTTON_B, KeyEvent.KEYCODE_SLASH -> A
                    KeyEvent.KEYCODE_BUTTON_A, KeyEvent.KEYCODE_SPACE -> DOWN
                    KeyEvent.KEYCODE_BUTTON_Y, KeyEvent.KEYCODE_N -> UP
                    KeyEvent.KEYCODE_BUTTON_START, KeyEvent.KEYCODE_ENTER -> START
                    KeyEvent.KEYCODE_BUTTON_SELECT, KeyEvent.KEYCODE_SHIFT_RIGHT -> SELECT
                    else -> 0
                }
                else -> when (code) {
                    KeyEvent.KEYCODE_BUTTON_B, KeyEvent.KEYCODE_BUTTON_Y, KeyEvent.KEYCODE_X -> A
                    KeyEvent.KEYCODE_BUTTON_A, KeyEvent.KEYCODE_BUTTON_X, KeyEvent.KEYCODE_Z -> B
                    KeyEvent.KEYCODE_BUTTON_SELECT, KeyEvent.KEYCODE_SHIFT_RIGHT -> SELECT
                    KeyEvent.KEYCODE_BUTTON_START, KeyEvent.KEYCODE_ENTER -> START
                    else -> 0
                }
            }
        }
    }

    /** A touch target: a circle (r > 0) or a rectangle, or a stick. */
    private class Ctl(val bit: Int, val label: String = "") {
        val rect = RectF()
        var cx = 0f; var cy = 0f; var r = 0f
        var stick = false
        var stickBits = intArrayOf(0, 0, 0, 0)     // up, down, left, right
        var knobDx = 0f; var knobDy = 0f
        fun hit(x: Float, y: Float): Boolean =
            if (r > 0f) hypot(x - cx, y - cy) < r * (if (stick) 1.7f else 1.3f) else RectF(rect).apply { inset(-rect.width() * 0.08f, -rect.height() * 0.15f) }.contains(x, y)
    }

    private val ctls = mutableListOf<Ctl>()
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    private val text = Paint(Paint.ANTI_ALIAS_FLAG).apply { textAlign = Paint.Align.CENTER; typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD) }
    private val pointers = HashMap<Int, Ctl?>()
    private val stickOf = HashMap<Int, Int>()   // pointer -> stick bits
    private var mask = 0
    private val body = RectF()
    private val path = Path()

    private fun circle(bit: Int, label: String, x: Float, y: Float, r: Float) = Ctl(bit, label).also { it.cx = x; it.cy = y; it.r = r; ctls += it }
    private fun rect(bit: Int, label: String, l: Float, t: Float, rr: Float, b: Float) = Ctl(bit, label).also { it.rect.set(l, t, rr, b); ctls += it }
    private fun stick(x: Float, y: Float, r: Float, shift: Int, bits: IntArray = intArrayOf(UP, DOWN, LEFT, RIGHT)) = Ctl(0).also {
        it.cx = x; it.cy = y; it.r = r; it.stick = true
        it.stickBits = IntArray(4) { i -> bits[i] shl shift }; ctls += it
    }

    override fun onSizeChanged(w: Int, h: Int, ow: Int, oh: Int) {
        ctls.clear()
        val bw = w * 0.94f
        val bh = if (style == "bistro") minOf(h * 0.97f, bw * 0.82f) else minOf(h * 0.9f, bw * 0.62f)
        val l = (w - bw) / 2; val t = (h - bh) / 2
        body.set(l, t, l + bw, t + bh)
        when (style) {
            "pinball" -> {
                circle(B, "", l + bw * 0.035f, t + bh * 0.5f, bh * 0.13f)
                circle(A, "", l + bw * 0.965f, t + bh * 0.5f, bh * 0.13f)
                rect(DOWN, "PULL", l + bw * 0.42f, t + bh * 0.3f, l + bw * 0.58f, t + bh * 0.88f)
                circle(UP, "NUDGE", l + bw * 0.22f, t + bh * 0.68f, bh * 0.085f)
                circle(START, "START", l + bw * 0.78f, t + bh * 0.68f, bh * 0.085f)
                circle(SELECT, "SELECT", l + bw * 0.78f, t + bh * 0.33f, bh * 0.06f)
            }
            "pingpong" -> {
                // the bat lies across: blade on the right, handle to the left
                circle(A, "", l + bw * 0.66f, t + bh * 0.5f, bh * 0.42f)
                circle(UP, "▲", l + bw * 0.13f, t + bh * 0.5f, bh * 0.07f)
                circle(DOWN, "▼", l + bw * 0.24f, t + bh * 0.5f, bh * 0.07f)
                circle(B, "✕", l + bw * 0.35f, t + bh * 0.5f, bh * 0.07f)
            }
            "baseball" -> {
                // home-plate base on the left (red keys along its top edge), the ball-shaped
                // button below it, and the bat standing on the right: tap the bat to swing
                circle(A, "", l + bw * 0.79f, t + bh * 0.45f, bh * 0.42f)
                val kw = bw * 0.062f; val ky = t + bh * 0.16f
                val keys = listOf(LEFT to "◀", UP to "▲", DOWN to "▼", RIGHT to "▶", SELECT to "SEL", START to "START")
                for ((n, k) in keys.withIndex()) {
                    val kx = l + bw * 0.045f + n * (kw + bw * 0.008f)
                    rect(k.first, k.second, kx, ky, kx + kw, ky + bh * 0.13f)
                }
                circle(B, "B", l + bw * 0.5f, t + bh * 0.8f, bh * 0.1f)
            }
            "gear" -> {
                // a gauntlet each side (two strike pads on each), the chest plate (spin) between
                // them and the base unit's round PAUSE key below it
                val r = bh * 0.12f
                circle(G_GUARD, "GUARD", l + bw * 0.19f, t + bh * 0.36f, r)
                circle(G_PUNCH, "PUNCH", l + bw * 0.19f, t + bh * 0.66f, r)
                circle(G_JAB, "JAB", l + bw * 0.81f, t + bh * 0.36f, r)
                circle(G_KICK, "KICK", l + bw * 0.81f, t + bh * 0.66f, r)
                circle(G_SPIN, "SPIN", l + bw * 0.5f, t + bh * 0.27f, bh * 0.15f)
                circle(G_PAUSE, "PAUSE", l + bw * 0.5f, t + bh * 0.76f, bh * 0.075f)
            }
            "minijoy" -> {
                for (p in 0..1) {
                    val ox = l + bw * (if (p == 0) 0f else 0.5f)
                    val s = p * 8
                    stick(ox + bw * 0.14f, t + bh * 0.48f, bh * 0.15f, s)
                    circle(B shl s, "B", ox + bw * 0.32f, t + bh * 0.58f, bh * 0.065f)
                    circle(A shl s, "A", ox + bw * 0.41f, t + bh * 0.44f, bh * 0.065f)
                    rect(SELECT shl s, "SEL", ox + bw * 0.17f, t + bh * 0.8f, ox + bw * 0.25f, t + bh * 0.86f)
                    rect(START shl s, "START", ox + bw * 0.28f, t + bh * 0.8f, ox + bw * 0.36f, t + bh * 0.86f)
                }
            }
            "tennis" -> {
                circle(SWING, "", l + bw * 0.62f, t + bh * 0.4f, bh * 0.36f)
                circle(RACKET_BUTTON, "", l + bw * 0.315f, t + bh * 0.78f, bh * 0.055f)
                receiverPad(l, t, bw, bh)
            }
            "fourplay" -> {
                // the pads sit two by two, filling the space under the TV
                val gw = w * 0.47f; val gh = h * 0.46f
                for (p in 0..3) {
                    val ox = w * 0.02f + (p % 2) * (gw + w * 0.02f)
                    val oy = h * 0.03f + (p / 2) * (gh + h * 0.03f)
                    val r = minOf(gw, gh) * 0.2f
                    if (p == 0) {
                        stick(ox + gw * 0.25f, oy + gh * 0.5f, r, 0, intArrayOf(F_UP, F_DOWN, F_LEFT, F_RIGHT))
                        circle(F_B1, "1", ox + gw * 0.66f, oy + gh * 0.58f, r * 0.45f)
                        circle(F_B2, "2", ox + gw * 0.84f, oy + gh * 0.42f, r * 0.45f)
                        rect(F_SELECT, "SELECT", ox + gw * 0.4f, oy + gh * 0.16f, ox + gw * 0.52f, oy + gh * 0.23f)
                        rect(F_START, "START", ox + gw * 0.56f, oy + gh * 0.16f, ox + gw * 0.68f, oy + gh * 0.23f)
                    } else {
                        val s = 8 * p
                        stick(ox + gw * 0.25f, oy + gh * 0.5f, r, s, intArrayOf(0x01, 0x02, 0x04, 0x08))
                        circle(0x10 shl s, "1", ox + gw * 0.66f, oy + gh * 0.58f, r * 0.45f)
                        circle(0x20 shl s, "2", ox + gw * 0.84f, oy + gh * 0.42f, r * 0.45f)
                    }
                }
            }
            "flashback" -> {
                // the joystick stands on the left, the console sits on the right
                val jl = l + bw * 0.03f; val jw = bw * 0.36f
                stick(jl + jw * 0.5f, t + bh * 0.3f, bh * 0.15f, 0)
                circle(A, "", jl + jw * 0.12f, t + bh * 0.1f, bh * 0.075f)
                circle(A, "", jl + jw * 0.88f, t + bh * 0.1f, bh * 0.075f)
                rect(START, "PAUSE", jl + jw * 0.33f, t + bh * 0.56f, jl + jw * 0.67f, t + bh * 0.63f)
                rect(SELECT, "SELECT", jl + jw * 0.33f, t + bh * 0.69f, jl + jw * 0.67f, t + bh * 0.76f)
                rect(RESET_KEY, "RESET", l + bw * 0.84f, t + bh * 0.66f, l + bw * 0.93f, t + bh * 0.71f)
            }
            "backyard" -> {
                stick(l + bw * 0.24f, t + bh * 0.52f, bh * 0.2f, 0, intArrayOf(S_UP, S_DOWN, S_LEFT, S_RIGHT))
                val cx = l + bw * 0.76f; val cy = t + bh * 0.52f; val d = bh * 0.15f; val r = bh * 0.085f
                circle(Y_Y, "Y", cx, cy - d, r); circle(Y_A, "A", cx, cy + d, r)
                circle(Y_X, "X", cx - d, cy, r); circle(Y_B, "B", cx + d, cy, r)
                rect(Y_PAUSE, "PAUSE", l + bw * 0.44f, t + bh * 0.3f, l + bw * 0.56f, t + bh * 0.37f)
            }
            "bistro" -> {
                // design space 1000 x 820
                fun x(v: Float) = l + bw * v / 1000f
                fun y(v: Float) = t + bh * v / 820f
                for (i in 0 until 9) rect(BK_FOOD1 shl i, "", x(35f + i * 104f), y(8f), x(133f + i * 104f), y(108f))
                rect(BK_LEVER, "", x(325f), y(140f), x(455f), y(300f))
                rect(BK_BOARD, "", x(195f), y(420f), x(600f), y(630f))
                circle(BK_YELLOW, "", x(103f), y(535f), bw * 0.062f)
                circle(BK_BLUE, "", x(712f), y(520f), bw * 0.062f)
                circle(BK_UP, "", x(877f), y(464f), bw * 0.033f); circle(BK_DOWN, "", x(877f), y(576f), bw * 0.033f)
                circle(BK_LEFT, "", x(821f), y(520f), bw * 0.033f); circle(BK_RIGHT, "", x(933f), y(520f), bw * 0.033f)
                rect(BK_PAN, "", x(655f), y(160f), x(950f), y(395f))
                rect(BK_GAS, "", x(655f), y(660f), x(970f), y(805f))
            }
            "keroro" -> {
                val cy = t + bh * 0.55f; val r = bh * 0.17f
                circle(K_X, "✕", l + bw * 0.2f, cy, r)
                circle(K_RED, "", l + bw * 0.4f, cy, r)
                circle(K_GREEN, "", l + bw * 0.6f, cy, r)
                circle(K_O, "○", l + bw * 0.8f, cy, r)
            }
            "mattore" -> {
                for (p in 0..1) {
                    val ox = l + bw * (if (p == 0) 0.02f else 0.52f); val mw = bw * 0.46f
                    val s = p * 5
                    val px = ox + mw * 0.08f; val py = t + bh * 0.1f; val pw = mw * 0.4f; val ph = bh * 0.32f; val g = mw * 0.04f
                    rect(M_BLUE shl s, "", px, py, px + pw, py + ph)
                    rect(M_YELLOW shl s, "", px + pw + g, py, px + 2 * pw + g, py + ph)
                    rect(M_RED shl s, "", px, py + ph + g, px + pw, py + 2 * ph + g)
                    rect(M_GREEN shl s, "", px + pw + g, py + ph + g, px + 2 * pw + g, py + 2 * ph + g)
                    rect(M_SELECT shl s, "SELECT", ox + mw * 0.35f, t + bh * 0.8f, ox + mw * 0.65f, t + bh * 0.87f)
                }
            }
            "kickbox" -> {
                circle(L_PUNCH, "", l + bw * 0.36f, t + bh * 0.25f, bh * 0.2f)
                circle(R_PUNCH, "", l + bw * 0.64f, t + bh * 0.25f, bh * 0.2f)
                rect(L_KICK, "", l + bw * 0.28f, t + bh * 0.58f, l + bw * 0.44f, t + bh * 0.95f)
                rect(R_KICK, "", l + bw * 0.56f, t + bh * 0.58f, l + bw * 0.72f, t + bh * 0.95f)
                circle(GUARD, "GUARD", l + bw * 0.5f, t + bh * 0.52f, bh * 0.075f)
                receiverPad(l, t, bw, bh)
            }
        }
    }

    /** The receiver box's own buttons on the left (menus). */
    private fun receiverPad(l: Float, t: Float, bw: Float, bh: Float) {
        val cx = l + bw * 0.1f; val cy = t + bh * 0.3f; val d = bh * 0.085f; val r = bh * 0.05f
        circle(S_UP, "▲", cx, cy - d, r); circle(S_DOWN, "▼", cx, cy + d, r)
        circle(S_LEFT, "◀", cx - d, cy, r); circle(S_RIGHT, "▶", cx + d, cy, r)
        circle(S_OK, "OK", l + bw * 0.06f, t + bh * 0.58f, bh * 0.055f)
        circle(S_BACK, "✕", l + bw * 0.15f, t + bh * 0.58f, bh * 0.055f)
    }

    // ---- drawing ----
    override fun onDraw(c: Canvas) {
        c.drawColor(0xFF0B0814.toInt())
        val held = mask or externalMask
        val bw = body.width(); val bh = body.height()
        // cable up to the TV
        stroke.color = 0xFF202020.toInt(); stroke.strokeWidth = bw * 0.01f
        c.drawLine(body.centerX(), body.top + bh * 0.1f, body.centerX(), 0f, stroke)
        when (style) {
            "pinball" -> drawPinball(c, held)
            "pingpong" -> drawPingPong(c, held)
            "baseball" -> drawBat(c, held)
            "gear" -> drawGear(c, held)
            "minijoy" -> drawMiniJoy(c, held)
            "tennis" -> { drawReceiver(c, held); drawRacket(c, held) }
            "kickbox" -> { drawReceiver(c, held); drawKickBox(c, held) }
            "fourplay" -> drawFourPlay(c, held)
            "flashback" -> drawFlashback(c, held)
            "backyard" -> drawBackyard(c, held)
            "mattore" -> drawMattore(c, held)
            "keroro" -> drawKeroro(c, held)
            "bistro" -> drawBistro(c, held)
        }
    }

    private fun shade(c: Canvas, x: Float, y: Float, r: Float, light: Int, dark: Int, down: Boolean) {
        paint.color = 0x55000000; c.drawCircle(x, y + r * 0.12f, r * 1.04f, paint)
        paint.color = Color.WHITE
        paint.shader = RadialGradient(x - r * 0.3f, y - r * 0.35f, r * 1.3f, if (down) dark else light, dark, Shader.TileMode.CLAMP)
        c.drawCircle(x, y + (if (down) r * 0.06f else 0f), r, paint)
        paint.shader = null
    }

    private fun label(c: Canvas, s: String, x: Float, y: Float, size: Float, color: Int) {
        text.color = color; text.textSize = size
        c.drawText(s, x, y + size * 0.36f, text)
    }

    private fun drawButtons(c: Canvas, held: Int, light: Int, dark: Int, ink: Int, skip: Set<Int> = emptySet()) {
        for (k in ctls) {
            if (k.stick || k.bit in skip) continue
            val down = held and k.bit != 0
            if (k.r > 0f) {
                shade(c, k.cx, k.cy, k.r, light, dark, down)
                if (k.label.isNotEmpty()) label(c, k.label, k.cx, k.cy, k.r * (if (k.label.length > 2) 0.42f else 0.8f), ink)
            } else {
                paint.color = if (down) dark else light
                c.drawRoundRect(k.rect, k.rect.height() / 2, k.rect.height() / 2, paint)
                if (k.label.isNotEmpty()) label(c, k.label, k.rect.centerX(), k.rect.bottom + k.rect.height() * 0.9f, k.rect.height() * 0.7f, ink)
            }
        }
    }

    private fun drawPinball(c: Canvas, held: Int) {
        val bw = body.width(); val bh = body.height()
        // front panel: a slanted cabinet face in deep blue with chrome trim
        path.reset()
        path.moveTo(body.left + bw * 0.06f, body.top + bh * 0.08f); path.lineTo(body.right - bw * 0.06f, body.top + bh * 0.08f)
        path.lineTo(body.right, body.bottom); path.lineTo(body.left, body.bottom); path.close()
        paint.shader = LinearGradient(0f, body.top, 0f, body.bottom, 0xFF1F3C9A.toInt(), 0xFF0E1C52.toInt(), Shader.TileMode.CLAMP)
        c.drawPath(path, paint); paint.shader = null
        stroke.color = 0xFFC9CFD8.toInt(); stroke.strokeWidth = bw * 0.012f; c.drawPath(path, stroke)
        // star field decoration
        paint.color = 0x33FFE07A
        for (i in 0 until 14) c.drawCircle(body.left + bw * (0.12f + (i * 37 % 76) / 100f), body.top + bh * (0.15f + (i * 53 % 60) / 100f), bw * 0.006f, paint)
        // flipper buttons: red domes on the side walls
        for (k in ctls.filter { it.bit == A || it.bit == B }) shade(c, k.cx, k.cy, k.r, 0xFFFF5A4A.toInt(), 0xFFA0140E.toInt(), held and k.bit != 0)
        // plunger: chrome rod with a knob, pulled down while held
        val p = ctls.first { it.bit == DOWN }.rect
        val pull = if (held and DOWN != 0) p.height() * 0.28f else 0f
        paint.color = 0xFF0A1236.toInt(); c.drawRoundRect(p, p.width() * 0.2f, p.width() * 0.2f, paint)
        paint.shader = LinearGradient(p.left, 0f, p.right, 0f, intArrayOf(0xFF8C939E.toInt(), 0xFFF2F4F7.toInt(), 0xFF7A808A.toInt()), null, Shader.TileMode.CLAMP)
        c.drawRect(p.centerX() - p.width() * 0.08f, p.top + p.height() * 0.05f, p.centerX() + p.width() * 0.08f, p.top + p.height() * 0.62f + pull, paint)
        paint.shader = null
        // spring coils
        stroke.color = 0xFFB0B6C0.toInt(); stroke.strokeWidth = p.width() * 0.04f
        val coils = 6; val top = p.top + p.height() * 0.12f; val bot = p.top + p.height() * 0.55f + pull * 0.6f
        for (i in 0 until coils) { val y = top + (bot - top) * i / (coils - 1); c.drawLine(p.centerX() - p.width() * 0.2f, y, p.centerX() + p.width() * 0.2f, y + p.height() * 0.02f, stroke) }
        shade(c, p.centerX(), p.top + p.height() * 0.72f + pull, p.width() * 0.32f, 0xFFF0F0F0.toInt(), 0xFF8A8A8A.toInt(), false)
        label(c, "PULL", p.centerX(), p.bottom + bh * 0.06f, bh * 0.05f, 0xFFC9D4FF.toInt())
        drawButtons(c, held, 0xFFFFD34A.toInt(), 0xFFB07A06.toInt(), 0xFF3A2400.toInt(), setOf(A, B, DOWN))
        label(c, "FLIPPER", body.left + bw * 0.1f, body.top + bh * 0.28f, bh * 0.045f, 0xFFC9D4FF.toInt())
        label(c, "FLIPPER", body.right - bw * 0.1f, body.top + bh * 0.28f, bh * 0.045f, 0xFFC9D4FF.toInt())
    }

    private fun drawPingPong(c: Canvas, held: Int) {
        val bw = body.width(); val bh = body.height()
        val blade = ctls.first { it.bit == A }
        // wooden handle with flared grip
        val hr = RectF(body.left + bw * 0.04f, body.top + bh * 0.4f, blade.cx - blade.r * 0.7f, body.top + bh * 0.6f)
        paint.shader = LinearGradient(0f, hr.top, 0f, hr.bottom, intArrayOf(0xFFE2B57A.toInt(), 0xFFB98444.toInt(), 0xFF8A5A26.toInt()), null, Shader.TileMode.CLAMP)
        c.drawRoundRect(hr, hr.height() * 0.4f, hr.height() * 0.4f, paint); paint.shader = null
        stroke.color = 0xFF6E4318.toInt(); stroke.strokeWidth = bw * 0.004f
        c.drawRoundRect(hr, hr.height() * 0.4f, hr.height() * 0.4f, stroke)
        // blade: wooden edge then red rubber with pimples
        val down = held and A != 0
        val r = blade.r * (if (down) 0.96f else 1f)
        paint.color = 0xFFB98444.toInt(); c.drawOval(blade.cx - r * 1.05f, blade.cy - r, blade.cx + r * 1.05f, blade.cy + r, paint)
        paint.shader = RadialGradient(blade.cx - r * 0.3f, blade.cy - r * 0.3f, r * 1.4f, 0xFFE8342E.toInt(), 0xFF8E0F0C.toInt(), Shader.TileMode.CLAMP)
        c.drawOval(blade.cx - r * 0.98f, blade.cy - r * 0.93f, blade.cx + r * 0.98f, blade.cy + r * 0.93f, paint); paint.shader = null
        paint.color = 0x22000000
        var y = blade.cy - r * 0.8f
        while (y < blade.cy + r * 0.8f) { var x = blade.cx - r * 0.85f; while (x < blade.cx + r * 0.85f) { if (hypot((x - blade.cx) / 0.98f, (y - blade.cy) / 0.93f) < r * 0.85f) c.drawCircle(x, y, r * 0.018f, paint); x += r * 0.09f }; y += r * 0.09f }
        label(c, "TAP TO SWING / OK", blade.cx, blade.cy + r * 0.05f, bh * 0.055f, 0x99FFFFFF.toInt())
        drawButtons(c, held, 0xFF3A3A3A.toInt(), 0xFF101010.toInt(), 0xFFF2F2F2.toInt(), setOf(A))
    }

    private fun drawBat(c: Canvas, held: Int) {
        val bw = body.width(); val bh = body.height()
        val l = body.left; val t = body.top
        // home plate: white top, dark rim, pointing down
        path.reset()
        path.moveTo(l + bw * 0.02f, t + bh * 0.08f); path.lineTo(l + bw * 0.47f, t + bh * 0.08f)
        path.lineTo(l + bw * 0.47f, t + bh * 0.5f); path.lineTo(l + bw * 0.245f, t + bh * 0.78f)
        path.lineTo(l + bw * 0.02f, t + bh * 0.5f); path.close()
        paint.color = 0x55000000; c.save(); c.translate(bw * 0.006f, bh * 0.03f); c.drawPath(path, paint); c.restore()
        paint.color = 0xFF3B3B42.toInt(); c.drawPath(path, paint)
        c.save(); c.translate(0f, -bh * 0.025f)
        paint.shader = LinearGradient(0f, t, 0f, t + bh * 0.75f, 0xFFF7F7F9.toInt(), 0xFFD9DAE0.toInt(), Shader.TileMode.CLAMP)
        c.drawPath(path, paint); paint.shader = null; c.restore()
        // the hole for the bat's cable and a red swoosh, no lettering
        paint.color = 0xFF1C1C22.toInt(); c.drawCircle(l + bw * 0.245f, t + bh * 0.55f, bh * 0.035f, paint)
        stroke.color = 0xFFD8322A.toInt(); stroke.strokeWidth = bh * 0.025f
        c.drawArc(l + bw * 0.08f, t + bh * 0.34f, l + bw * 0.41f, t + bh * 0.5f, 200f, 140f, false, stroke)
        // the ball: white with red stitching, the B key in its blue centre
        val ball = ctls.first { it.bit == B }
        paint.color = 0x55000000; c.drawCircle(ball.cx, ball.cy + ball.r * 0.12f, ball.r * 1.35f, paint)
        paint.color = 0xFFF4F4F0.toInt(); c.drawCircle(ball.cx, ball.cy, ball.r * 1.3f, paint)
        stroke.color = 0xFFC8302A.toInt(); stroke.strokeWidth = ball.r * 0.08f
        c.drawArc(ball.cx - ball.r * 2.1f, ball.cy - ball.r * 1.2f, ball.cx - ball.r * 0.5f, ball.cy + ball.r * 1.2f, -50f, 100f, false, stroke)
        c.drawArc(ball.cx + ball.r * 0.5f, ball.cy - ball.r * 1.2f, ball.cx + ball.r * 2.1f, ball.cy + ball.r * 1.2f, 130f, 100f, false, stroke)
        // the bat: black, leaning, knob at the bottom
        val bat = ctls.first { it.bit == A }
        val down = held and A != 0
        c.save()
        c.rotate(if (down) 32f else 18f, bat.cx, bat.cy + bat.r * 0.95f)
        val cx = bat.cx; val top = bat.cy - bat.r * 1.05f; val bot = bat.cy + bat.r * 0.95f
        path.reset()
        path.moveTo(cx - bh * 0.03f, bot); path.lineTo(cx - bh * 0.075f, top + bh * 0.12f)
        path.quadTo(cx - bh * 0.08f, top, cx, top); path.quadTo(cx + bh * 0.08f, top, cx + bh * 0.075f, top + bh * 0.12f)
        path.lineTo(cx + bh * 0.03f, bot); path.close()
        paint.shader = LinearGradient(cx - bh * 0.08f, 0f, cx + bh * 0.08f, 0f, intArrayOf(0xFF111114.toInt(), 0xFF4A4A52.toInt(), 0xFF141417.toInt()), null, Shader.TileMode.CLAMP)
        c.drawPath(path, paint); paint.shader = null
        paint.color = 0xFF2A2A30.toInt(); c.drawRoundRect(cx - bh * 0.06f, top + bh * 0.42f, cx + bh * 0.06f, top + bh * 0.5f, bh * 0.02f, bh * 0.02f, paint)
        paint.color = 0xFF18181C.toInt(); c.drawOval(cx - bh * 0.05f, bot - bh * 0.01f, cx + bh * 0.05f, bot + bh * 0.04f, paint)
        c.restore()
        label(c, "TAP THE BAT TO SWING", bat.cx, body.bottom - bh * 0.03f, bh * 0.05f, 0x99FFFFFF.toInt())
        drawButtons(c, held, 0xFFEF5340.toInt(), 0xFFA8231A.toInt(), 0xFFFFFFFF.toInt(), setOf(A, B))
        if (held and B != 0) { paint.color = 0x33000000; c.drawCircle(ball.cx, ball.cy, ball.r * 1.3f, paint) }
        paint.color = 0xFF2C4FA8.toInt(); c.drawCircle(ball.cx, ball.cy, ball.r * 0.55f, paint)
        label(c, "B", ball.cx, ball.cy, ball.r * 0.6f, 0xFFFFFFFF.toInt())
    }

    private fun drawGear(c: Canvas, held: Int) {
        val bw = body.width(); val bh = body.height()
        val l = body.left; val t = body.top
        // the two gauntlets: black, tapering to the wrist, with three fins on the outer edge
        for (side in 0..1) {
            val m = if (side == 0) 1f else -1f
            val cx = if (side == 0) l + bw * 0.19f else l + bw * 0.81f
            path.reset()
            path.moveTo(cx - m * bw * 0.13f, t + bh * 0.06f)
            path.lineTo(cx + m * bw * 0.12f, t + bh * 0.06f)
            path.lineTo(cx + m * bw * 0.09f, t + bh * 0.95f)
            path.lineTo(cx - m * bw * 0.09f, t + bh * 0.95f)
            path.close()
            // fins
            for (f in 0 until 3) {
                val fy = t + bh * (0.22f + f * 0.24f)
                val fx = cx - m * (bw * 0.13f - f * bw * 0.012f)
                path.moveTo(fx, fy); path.lineTo(fx - m * bw * 0.06f, fy + bh * 0.1f); path.lineTo(fx + m * bw * 0.01f, fy + bh * 0.13f); path.close()
            }
            paint.color = 0x55000000; c.save(); c.translate(bw * 0.006f, bh * 0.02f); c.drawPath(path, paint); c.restore()
            paint.shader = LinearGradient(cx - bw * 0.12f, 0f, cx + bw * 0.12f, 0f, intArrayOf(0xFF1A1A1E.toInt(), 0xFF45454C.toInt(), 0xFF141417.toInt()), null, Shader.TileMode.CLAMP)
            c.drawPath(path, paint); paint.shader = null
            stroke.color = 0xFF55555E.toInt(); stroke.strokeWidth = bw * 0.003f; c.drawPath(path, stroke)
            // two straps across the wrist
            paint.color = 0xFF0C0C0E.toInt()
            for (y in floatArrayOf(0.5f, 0.86f)) c.drawRect(cx - bw * 0.105f, t + bh * y, cx + bw * 0.105f, t + bh * (y + 0.045f), paint)
        }
        // the chest plate: a dark oval with a lit ring round the spin pad, on its straps
        val spin = ctls.first { it.bit == G_SPIN }
        stroke.color = 0xFF101012.toInt(); stroke.strokeWidth = bh * 0.025f
        c.drawLine(spin.cx - bw * 0.2f, spin.cy - bh * 0.12f, spin.cx + bw * 0.2f, spin.cy + bh * 0.12f, stroke)
        c.drawLine(spin.cx + bw * 0.2f, spin.cy - bh * 0.12f, spin.cx - bw * 0.2f, spin.cy + bh * 0.12f, stroke)
        paint.color = 0xFF202024.toInt(); c.drawOval(spin.cx - spin.r * 1.6f, spin.cy - spin.r * 1.15f, spin.cx + spin.r * 1.6f, spin.cy + spin.r * 1.15f, paint)
        stroke.color = 0xFF4A4A52.toInt(); stroke.strokeWidth = bw * 0.003f
        c.drawOval(spin.cx - spin.r * 1.6f, spin.cy - spin.r * 1.15f, spin.cx + spin.r * 1.6f, spin.cy + spin.r * 1.15f, stroke)
        paint.color = if (held and G_SPIN != 0) 0xFFFFD84A.toInt() else 0xFFE0B820.toInt()
        c.drawOval(spin.cx - spin.r * 1.3f, spin.cy - spin.r * 0.85f, spin.cx + spin.r * 1.3f, spin.cy + spin.r * 0.85f, paint)
        label(c, "SPIN", spin.cx, spin.cy, spin.r * 0.45f, 0xFF1A1A1A.toInt())
        // the base unit: a black wedge with the round blue key
        val pause = ctls.first { it.bit == G_PAUSE }
        path.reset()
        path.moveTo(pause.cx - bw * 0.07f, pause.cy - bh * 0.13f); path.lineTo(pause.cx + bw * 0.07f, pause.cy - bh * 0.13f)
        path.lineTo(pause.cx + bw * 0.11f, pause.cy + bh * 0.2f); path.lineTo(pause.cx - bw * 0.11f, pause.cy + bh * 0.2f); path.close()
        paint.shader = LinearGradient(0f, pause.cy - bh * 0.13f, 0f, pause.cy + bh * 0.2f, 0xFF3A3A40.toInt(), 0xFF111114.toInt(), Shader.TileMode.CLAMP)
        c.drawPath(path, paint); paint.shader = null
        paint.color = 0xFF0A0A0C.toInt(); c.drawCircle(pause.cx, pause.cy, pause.r * 1.25f, paint)
        shade(c, pause.cx, pause.cy, pause.r, 0xFF4FC3E8.toInt(), 0xFF1A6A88.toInt(), held and G_PAUSE != 0)
        paint.color = 0xFF0A0A0C.toInt(); c.drawCircle(pause.cx, pause.cy, pause.r * 0.35f, paint)
        label(c, "PAUSE", pause.cx, pause.cy + pause.r * 1.75f, pause.r * 0.55f, 0xCCFFFFFF.toInt())
        // the strike pads: silver
        drawButtons(c, held, 0xFFD6D8DE.toInt(), 0xFF7A7C84.toInt(), 0xFF141418.toInt(), setOf(G_SPIN, G_PAUSE))
    }

    private fun drawMiniJoy(c: Canvas, held: Int) {
        val bw = body.width(); val bh = body.height()
        for (p in 0..1) {
            val ox = body.left + bw * (if (p == 0) 0f else 0.5f)
            val r = RectF(ox + bw * 0.02f, body.top + bh * 0.12f, ox + bw * 0.48f, body.bottom - bh * 0.02f)
            // teal base, white top plate
            paint.color = 0x55000000; c.drawRoundRect(r.left + bw * 0.006f, r.top + bw * 0.01f, r.right + bw * 0.006f, r.bottom + bw * 0.01f, bh * 0.12f, bh * 0.12f, paint)
            paint.shader = LinearGradient(0f, r.top, 0f, r.bottom, 0xFF22B3B0.toInt(), 0xFF0E7B7A.toInt(), Shader.TileMode.CLAMP)
            c.drawRoundRect(r, bh * 0.12f, bh * 0.12f, paint); paint.shader = null
            val top = RectF(r).apply { inset(bw * 0.018f, bh * 0.05f); bottom -= bh * 0.2f }
            paint.color = 0xFFF4F6F6.toInt(); c.drawRoundRect(top, bh * 0.09f, bh * 0.09f, paint)
            stroke.color = 0xFFBFC9C9.toInt(); stroke.strokeWidth = bw * 0.003f; c.drawRoundRect(top, bh * 0.09f, bh * 0.09f, stroke)
            label(c, if (p == 0) "1P" else "2P", r.right - bw * 0.04f, r.bottom - bh * 0.1f, bh * 0.06f, 0xFFE8FFFF.toInt())
        }
        // sticks: teal collar, black shaft, grey-green ball top
        for (k in ctls.filter { it.stick }) {
            paint.color = 0xFF0E7B7A.toInt(); c.drawCircle(k.cx, k.cy, k.r, paint)
            paint.color = 0xFF16999A.toInt(); c.drawCircle(k.cx, k.cy, k.r * 0.72f, paint)
            val kx = k.cx + k.knobDx * k.r * 0.45f; val ky = k.cy + k.knobDy * k.r * 0.45f
            stroke.color = 0xFF1A1A1A.toInt(); stroke.strokeWidth = k.r * 0.24f; stroke.strokeCap = Paint.Cap.ROUND
            c.drawLine(k.cx, k.cy, kx, ky, stroke); stroke.strokeCap = Paint.Cap.BUTT
            paint.shader = RadialGradient(kx - k.r * 0.15f, ky - k.r * 0.18f, k.r * 0.6f, 0xFF6F8579.toInt(), 0xFF2B3A33.toInt(), Shader.TileMode.CLAMP)
            c.drawCircle(kx, ky, k.r * 0.44f, paint); paint.shader = null
        }
        drawButtons(c, held, 0xFF2CC7C4.toInt(), 0xFF0B6E6C.toInt(), 0xFFFFFFFF.toInt())
    }

    private fun drawFlashback(c: Canvas, held: Int) {
        val bw = body.width(); val bh = body.height(); val l = body.left; val t = body.top
        // console: black textured box with the red label band and a rainbow stripe
        val box = RectF(l + bw * 0.45f, t + bh * 0.2f, l + bw * 0.98f, t + bh * 0.78f)
        paint.color = 0x55000000; c.drawRoundRect(box.left + bw * 0.008f, box.top + bw * 0.012f, box.right + bw * 0.008f, box.bottom + bw * 0.012f, bw * 0.012f, bw * 0.012f, paint)
        paint.shader = LinearGradient(0f, box.top, 0f, box.bottom, 0xFF2A2A2C.toInt(), 0xFF141415.toInt(), Shader.TileMode.CLAMP)
        c.drawRoundRect(box, bw * 0.012f, bw * 0.012f, paint); paint.shader = null
        val band = RectF(box.left, box.top + box.height() * 0.3f, box.right, box.top + box.height() * 0.58f)
        paint.color = 0xFFD7261E.toInt(); c.drawRect(band, paint)
        paint.shader = LinearGradient(band.left + band.width() * 0.25f, 0f, band.right - band.width() * 0.2f, 0f,
            intArrayOf(0xFFE53935.toInt(), 0xFFFFB300.toInt(), 0xFFFFEB3B.toInt(), 0xFF43A047.toInt(), 0xFF1E88E5.toInt(), 0xFF8E24AA.toInt()), null, Shader.TileMode.CLAMP)
        c.drawRect(band.left + band.width() * 0.25f, band.top + band.height() * 0.55f, band.right - band.width() * 0.2f, band.top + band.height() * 0.66f, paint)
        paint.shader = null
        // front strip: POWER with its LED, RESET
        val strip = RectF(box.left + box.width() * 0.04f, box.bottom - box.height() * 0.22f, box.right - box.width() * 0.04f, box.bottom - box.height() * 0.08f)
        paint.color = 0xFF0C0C0D.toInt(); c.drawRoundRect(strip, strip.height() * 0.3f, strip.height() * 0.3f, paint)
        label(c, "POWER", strip.left + strip.width() * 0.14f, strip.centerY(), strip.height() * 0.42f, 0xFFDADADA.toInt())
        paint.color = 0xFFFF2A1E.toInt(); c.drawCircle(strip.left + strip.width() * 0.29f, strip.centerY(), strip.height() * 0.13f, paint)
        // cables
        stroke.color = 0xFF1A1A1A.toInt(); stroke.strokeWidth = bw * 0.008f
        c.drawLine(l + bw * 0.21f, t + bh * 0.97f, box.left + box.width() * 0.1f, box.top + box.height() * 0.12f, stroke)
        // joystick: long black base, plain panel where the badge would be
        val jl = l + bw * 0.03f; val jw = bw * 0.36f
        val base = RectF(jl, t + bh * 0.04f, jl + jw, body.bottom - bh * 0.01f)
        paint.color = 0x55000000; c.drawRoundRect(base.left + bw * 0.008f, base.top + bw * 0.012f, base.right + bw * 0.008f, base.bottom + bw * 0.012f, jw * 0.12f, jw * 0.12f, paint)
        paint.shader = LinearGradient(base.left, 0f, base.right, 0f, intArrayOf(0xFF151516.toInt(), 0xFF2C2C2E.toInt(), 0xFF151516.toInt()), null, Shader.TileMode.CLAMP)
        c.drawRoundRect(base, jw * 0.12f, jw * 0.12f, paint); paint.shader = null
        stroke.color = 0xFF3A3A3C.toInt(); stroke.strokeWidth = bw * 0.003f
        c.drawRoundRect(RectF(base).apply { inset(jw * 0.05f, jw * 0.05f) }, jw * 0.09f, jw * 0.09f, stroke)
        paint.color = 0xFF0E0E0F.toInt()
        c.drawRoundRect(base.left + jw * 0.22f, base.bottom - bh * 0.17f, base.right - jw * 0.22f, base.bottom - bh * 0.05f, jw * 0.04f, jw * 0.04f, paint)
        // orange fire buttons on the corners
        for (k in ctls) if (!k.stick && k.bit == A) {
            val down = held and A != 0
            paint.color = 0xFF111111.toInt(); c.drawCircle(k.cx, k.cy, k.r * 1.12f, paint)
            shade(c, k.cx, k.cy, k.r, 0xFFFF7A2E.toInt(), 0xFFC0400E.toInt(), down)
        }
        // stick: black boot, shaft and the ribbed knob
        for (k in ctls.filter { it.stick }) {
            paint.color = 0xFF0A0A0B.toInt(); c.drawCircle(k.cx, k.cy, k.r * 0.95f, paint)
            stroke.color = 0xFF262628.toInt(); stroke.strokeWidth = k.r * 0.06f
            c.drawCircle(k.cx, k.cy, k.r * 0.7f, stroke)
            val kx = k.cx + k.knobDx * k.r * 0.5f; val ky = k.cy + k.knobDy * k.r * 0.5f
            stroke.color = 0xFF1C1C1E.toInt(); stroke.strokeWidth = k.r * 0.3f; stroke.strokeCap = Paint.Cap.ROUND
            c.drawLine(k.cx, k.cy, kx, ky, stroke); stroke.strokeCap = Paint.Cap.BUTT
            paint.shader = RadialGradient(kx - k.r * 0.15f, ky - k.r * 0.18f, k.r * 0.7f, 0xFF3A3A3D.toInt(), 0xFF0E0E10.toInt(), Shader.TileMode.CLAMP)
            c.drawCircle(kx, ky, k.r * 0.5f, paint); paint.shader = null
            stroke.color = 0xFF050505.toInt(); stroke.strokeWidth = k.r * 0.03f
            for (i in 0 until 12) {
                val a = i * Math.PI / 6
                c.drawLine(kx + (k.r * 0.38f * Math.cos(a)).toFloat(), ky + (k.r * 0.38f * Math.sin(a)).toFloat(),
                    kx + (k.r * 0.5f * Math.cos(a)).toFloat(), ky + (k.r * 0.5f * Math.sin(a)).toFloat(), stroke)
            }
            paint.color = 0xFF2E2E31.toInt(); c.drawCircle(kx, ky, k.r * 0.3f, paint)
        }
        // PAUSE / SELECT on the base, RESET on the console
        for (k in ctls) if (!k.stick && k.r == 0f) {
            val down = held and k.bit != 0
            paint.color = if (down) 0xFF050505.toInt() else 0xFF1E1E20.toInt()
            stroke.color = 0xFF4A4A4D.toInt(); stroke.strokeWidth = bw * 0.002f
            c.drawRoundRect(k.rect, k.rect.height() / 2, k.rect.height() / 2, paint)
            c.drawRoundRect(k.rect, k.rect.height() / 2, k.rect.height() / 2, stroke)
            label(c, k.label, k.rect.centerX(), k.rect.centerY(), k.rect.height() * 0.5f, 0xFFE0E0E0.toInt())
        }
    }

    private val playerColours = intArrayOf(0xFF2F6FE0.toInt(), 0xFFE0402F.toInt(), 0xFF2FA84A.toInt(), 0xFFE0B02F.toInt())

    private fun drawFourPlay(c: Canvas, held: Int) {
        val sticks = ctls.filter { it.stick }
        for ((p, k) in sticks.withIndex()) {
            // pad body: a rounded grey controller with a coloured player stripe
            val gw = width * 0.47f; val gh = height * 0.46f
            val ox = width * 0.02f + (p % 2) * (gw + width * 0.02f)
            val oy = height * 0.03f + (p / 2) * (gh + height * 0.03f)
            val r = RectF(ox, oy + gh * 0.08f, ox + gw, oy + gh * 0.95f)
            paint.color = 0x55000000; c.drawRoundRect(r.left + 4f, r.top + 6f, r.right + 4f, r.bottom + 6f, gh * 0.3f, gh * 0.3f, paint)
            paint.shader = LinearGradient(0f, r.top, 0f, r.bottom, 0xFFD9DCE2.toInt(), 0xFF9A9FA8.toInt(), Shader.TileMode.CLAMP)
            c.drawRoundRect(r, gh * 0.3f, gh * 0.3f, paint); paint.shader = null
            paint.color = playerColours[p]
            c.drawRoundRect(r.centerX() - gw * 0.12f, r.bottom - gh * 0.16f, r.centerX() + gw * 0.12f, r.bottom - gh * 0.07f, gh * 0.04f, gh * 0.04f, paint)
            label(c, "${p + 1}P", r.centerX(), r.bottom - gh * 0.115f, gh * 0.07f, 0xFFFFFFFF.toInt())
            // D-pad cross that tilts toward the thumb
            val a = k.r * 0.95f; val t = k.r * 0.34f
            paint.color = 0xFF2A2D33.toInt()
            c.drawRoundRect(k.cx - a, k.cy - t, k.cx + a, k.cy + t, t * 0.3f, t * 0.3f, paint)
            c.drawRoundRect(k.cx - t, k.cy - a, k.cx + t, k.cy + a, t * 0.3f, t * 0.3f, paint)
            paint.color = 0xFF4A4E57.toInt()
            val bits = k.stickBits
            val dx = (if (held and bits[3] != 0) 1 else 0) - (if (held and bits[2] != 0) 1 else 0)
            val dy = (if (held and bits[1] != 0) 1 else 0) - (if (held and bits[0] != 0) 1 else 0)
            c.drawCircle(k.cx + dx * a * 0.6f, k.cy + dy * a * 0.6f, t * 0.55f, paint)
        }
        drawButtons(c, held, 0xFFE8473A.toInt(), 0xFF8E1A12.toInt(), 0xFFFFFFFF.toInt())
    }

    private fun drawReceiver(c: Canvas, held: Int) {
        val bw = body.width(); val bh = body.height()
        val r = RectF(body.left, body.top + bh * 0.1f, body.left + bw * 0.21f, body.top + bh * 0.72f)
        paint.shader = LinearGradient(0f, r.top, 0f, r.bottom, 0xFF3A3F49.toInt(), 0xFF1C1F25.toInt(), Shader.TileMode.CLAMP)
        c.drawRoundRect(r, bh * 0.05f, bh * 0.05f, paint); paint.shader = null
        // IR window
        paint.color = 0xFF5A0A12.toInt(); c.drawRoundRect(r.left + bw * 0.03f, r.top + bh * 0.03f, r.right - bw * 0.03f, r.top + bh * 0.08f, bh * 0.02f, bh * 0.02f, paint)
        for (k in ctls.filter { it.bit in setOf(S_UP, S_DOWN, S_LEFT, S_RIGHT, S_OK, S_BACK) })
            shade(c, k.cx, k.cy, k.r, 0xFF9AA3B2.toInt(), 0xFF4A5160.toInt(), held and k.bit != 0)
        for (k in ctls.filter { it.bit in setOf(S_UP, S_DOWN, S_LEFT, S_RIGHT, S_OK, S_BACK) })
            label(c, k.label, k.cx, k.cy, k.r * (if (k.label.length > 1) 0.6f else 0.8f), 0xFF1A1C22.toInt())
    }

    private fun drawRacket(c: Canvas, held: Int) {
        val bh = body.height()
        val head = ctls.first { it.bit == SWING }
        val swing = held and SWING != 0
        c.save()
        c.rotate(if (swing) -28f else -12f, head.cx - head.r * 1.4f, head.cy + head.r * 1.3f)
        // handle: white grip with a blue band and the button
        val btn = ctls.first { it.bit == RACKET_BUTTON }
        stroke.color = 0xFFE9EDF2.toInt(); stroke.strokeWidth = head.r * 0.22f; stroke.strokeCap = Paint.Cap.ROUND
        c.drawLine(head.cx - head.r * 0.7f, head.cy + head.r * 0.7f, btn.cx - head.r * 0.15f, btn.cy + head.r * 0.12f, stroke)
        stroke.color = 0xFF2B57C8.toInt(); stroke.strokeWidth = head.r * 0.24f
        c.drawLine(btn.cx + head.r * 0.12f, btn.cy - head.r * 0.08f, btn.cx - head.r * 0.4f, btn.cy + head.r * 0.32f, stroke)
        stroke.strokeCap = Paint.Cap.BUTT
        // frame and strings
        stroke.color = 0xFF2B57C8.toInt(); stroke.strokeWidth = head.r * 0.12f
        c.drawOval(head.cx - head.r * 0.8f, head.cy - head.r, head.cx + head.r * 0.8f, head.cy + head.r, stroke)
        stroke.color = 0xFFFFFFFF.toInt(); stroke.strokeWidth = head.r * 0.03f
        c.drawOval(head.cx - head.r * 0.72f, head.cy - head.r * 0.92f, head.cx + head.r * 0.72f, head.cy + head.r * 0.92f, stroke)
        stroke.color = 0xCCE6E6E6.toInt(); stroke.strokeWidth = head.r * 0.012f
        c.save()
        path.reset(); path.addOval(head.cx - head.r * 0.72f, head.cy - head.r * 0.92f, head.cx + head.r * 0.72f, head.cy + head.r * 0.92f, Path.Direction.CW)
        c.clipPath(path)
        var x = head.cx - head.r; while (x < head.cx + head.r) { c.drawLine(x, head.cy - head.r, x, head.cy + head.r, stroke); x += head.r * 0.12f }
        var y = head.cy - head.r; while (y < head.cy + head.r) { c.drawLine(head.cx - head.r, y, head.cx + head.r, y, stroke); y += head.r * 0.12f }
        c.restore()
        c.restore()
        shade(c, btn.cx, btn.cy, btn.r, 0xFFFFD34A.toInt(), 0xFFB07A06.toInt(), held and RACKET_BUTTON != 0)
        label(c, "TAP / SWIPE TO SWING", head.cx, head.cy + head.r * 1.18f, bh * 0.05f, 0xFFB8C4D8.toInt())
        label(c, "SERVE", btn.cx, btn.cy + btn.r * 1.9f, bh * 0.045f, 0xFFB8C4D8.toInt())
    }

    private fun drawKickBox(c: Canvas, held: Int) {
        // gloves
        for (k in ctls.filter { it.bit == L_PUNCH || it.bit == R_PUNCH }) {
            val down = held and k.bit != 0
            val r = k.r * (if (down) 1.12f else 1f)
            val dir = if (k.bit == L_PUNCH) -1 else 1
            paint.color = 0x55000000; c.drawCircle(k.cx, k.cy + r * 0.1f, r, paint)
            paint.shader = RadialGradient(k.cx - r * 0.3f, k.cy - r * 0.35f, r * 1.4f, 0xFFF0453A.toInt(), 0xFF8C0E0A.toInt(), Shader.TileMode.CLAMP)
            c.drawOval(k.cx - r, k.cy - r * 0.9f, k.cx + r, k.cy + r * 0.95f, paint)
            // thumb and white cuff
            c.drawOval(k.cx - dir * r * 1.05f - r * 0.32f, k.cy - r * 0.1f, k.cx - dir * r * 1.05f + r * 0.32f, k.cy + r * 0.6f, paint)
            paint.shader = null
            paint.color = 0xFFF4F4F4.toInt(); c.drawRoundRect(k.cx - r * 0.62f, k.cy + r * 0.8f, k.cx + r * 0.62f, k.cy + r * 1.22f, r * 0.12f, r * 0.12f, paint)
            label(c, "PUNCH", k.cx, k.cy, r * 0.28f, 0xCCFFFFFF.toInt())
        }
        // foot pads: dark soles with a red strap
        for (k in ctls.filter { it.bit == L_KICK || it.bit == R_KICK }) {
            val down = held and k.bit != 0
            val r = RectF(k.rect).apply { if (down) inset(width() * 0.04f, height() * 0.03f) }
            paint.color = if (down) 0xFF14161A.toInt() else 0xFF2A2E36.toInt()
            c.drawRoundRect(r, r.width() * 0.45f, r.width() * 0.45f, paint)
            paint.color = 0xFFD8231C.toInt(); c.drawRect(r.left, r.top + r.height() * 0.42f, r.right, r.top + r.height() * 0.55f, paint)
            label(c, "KICK", r.centerX(), r.top + r.height() * 0.25f, r.width() * 0.22f, 0xFFC0C6D0.toInt())
        }
        val g = ctls.first { it.bit == GUARD }
        shade(c, g.cx, g.cy, g.r, 0xFF5D8BFF.toInt(), 0xFF1D3C9A.toInt(), held and GUARD != 0)
        label(c, "GUARD", g.cx, g.cy, g.r * 0.4f, 0xFFFFFFFF.toInt())
    }

    private fun drawBackyard(c: Canvas, held: Int) {
        val bw = body.width(); val bh = body.height()
        // a fat green pad with two round grips and a yellow face plate
        path.reset()
        path.addRoundRect(RectF(body.left + bw * 0.1f, body.top + bh * 0.16f, body.right - bw * 0.1f, body.bottom - bh * 0.18f), bh * 0.2f, bh * 0.2f, Path.Direction.CW)
        path.addCircle(body.left + bw * 0.22f, body.top + bh * 0.58f, bh * 0.36f, Path.Direction.CW)
        path.addCircle(body.right - bw * 0.22f, body.top + bh * 0.58f, bh * 0.36f, Path.Direction.CW)
        paint.color = 0x55000000; c.save(); c.translate(0f, bh * 0.025f); c.drawPath(path, paint); c.restore()
        paint.shader = LinearGradient(0f, body.top, 0f, body.bottom, 0xFF5CC23A.toInt(), 0xFF2E7E1A.toInt(), Shader.TileMode.CLAMP)
        c.drawPath(path, paint); paint.shader = null
        // yellow rings round the D-pad and buttons
        val st = ctls.first { it.stick }
        paint.color = 0xFFF5D12A.toInt(); c.drawCircle(st.cx, st.cy, st.r * 1.35f, paint)
        c.drawCircle(body.left + bw * 0.76f, st.cy, bh * 0.3f, paint)
        paint.color = 0xFF2E7E1A.toInt(); c.drawCircle(body.left + bw * 0.76f, st.cy, bh * 0.27f, paint)
        // the D-pad: a dark cross tilted by the finger
        val r = st.r; val a = r * 0.36f
        val down = held and 0x0f
        paint.color = 0xFF1E2A14.toInt()
        c.drawRoundRect(st.cx - a, st.cy - r, st.cx + a, st.cy + r, a * 0.3f, a * 0.3f, paint)
        c.drawRoundRect(st.cx - r, st.cy - a, st.cx + r, st.cy + a, a * 0.3f, a * 0.3f, paint)
        paint.color = 0x33FFFFFF
        if (down and S_UP != 0) c.drawRect(st.cx - a, st.cy - r, st.cx + a, st.cy - a, paint)
        if (down and S_DOWN != 0) c.drawRect(st.cx - a, st.cy + a, st.cx + a, st.cy + r, paint)
        if (down and S_LEFT != 0) c.drawRect(st.cx - r, st.cy - a, st.cx - a, st.cy + a, paint)
        if (down and S_RIGHT != 0) c.drawRect(st.cx + a, st.cy - a, st.cx + r, st.cy + a, paint)
        label(c, "▲", st.cx, st.cy - r * 0.68f, r * 0.3f, 0xFF6A7A5A.toInt())
        label(c, "▼", st.cx, st.cy + r * 0.68f, r * 0.3f, 0xFF6A7A5A.toInt())
        label(c, "◀", st.cx - r * 0.68f, st.cy, r * 0.3f, 0xFF6A7A5A.toInt())
        label(c, "▶", st.cx + r * 0.68f, st.cy, r * 0.3f, 0xFF6A7A5A.toInt())
        for (k in ctls) {
            if (k.stick) continue
            val d = held and k.bit != 0
            if (k.r > 0f) {
                val (lt, dk) = when (k.bit) {
                    Y_A -> 0xFFFF5A4A.toInt() to 0xFFA0140E.toInt()
                    Y_B -> 0xFFFFD34A.toInt() to 0xFFB07A06.toInt()
                    Y_X -> 0xFF5D8BFF.toInt() to 0xFF1D3C9A.toInt()
                    else -> 0xFFF2F2F2.toInt() to 0xFF9A9A9A.toInt()
                }
                shade(c, k.cx, k.cy, k.r, lt, dk, d)
                label(c, k.label, k.cx, k.cy, k.r * 0.8f, 0xFF202020.toInt())
            } else {
                paint.color = if (d) 0xFF1E2A14.toInt() else 0xFF3A4A2A.toInt()
                c.drawRoundRect(k.rect, k.rect.height() / 2, k.rect.height() / 2, paint)
                label(c, k.label, k.rect.centerX(), k.rect.bottom + k.rect.height() * 0.9f, k.rect.height() * 0.7f, 0xFFF5F5E0.toInt())
            }
        }
    }

    // the kitchen's things that stay where they're put
    private var food = 0; private var pan = 0; private var gas = 0

    private fun kitchen(b: Int) {
        for (i in 0 until 9) if (b and (BK_FOOD1 shl i) != 0) food = if (food == i + 1) 0 else i + 1
        if (b and BK_NEXT_FOOD != 0) food = (food + 1) % 10
        if (b and BK_PAN != 0) pan = (pan + 1) % 3
        if (b and BK_GAS != 0) gas = (gas + 1) % 3
        send(); invalidate()
    }

    private fun send() = onInput?.invoke(if (style == "bistro")
        (mask and BK_DIRECT) or intArrayOf(0, 0x04, 0x0C)[pan] or intArrayOf(0, 0x1000, 0x2000)[gas] or (food shl 16) else mask and RESET_KEY.inv())

    private fun drawBistro(c: Canvas, held: Int) {
        val p = paint
        c.save(); c.translate(body.left, body.top); c.scale(body.width() / 1000f, body.height() / 820f)
        fun rr(l: Float, t: Float, r: Float, b: Float, q: Float, k: Int) { p.color = k; c.drawRoundRect(l, t, r, b, q, q, p) }
        val pink = 0xFFF0A8C0.toInt(); val deep = 0xFFD9849F.toInt(); val pale = 0xFFF8C2D3.toInt()
        // the shelf with the food
        rr(10f, 0f, 990f, 124f, 14f, 0xFF9A6236.toInt()); rr(18f, 6f, 982f, 110f, 10f, 0xFFC08A52.toInt())
        for (i in 0 until 9) {
            val cx = 84f + i * 104f
            rr(cx - 46f, 12f, cx + 46f, 104f, 12f, if (food == i + 1) 0xFFFFF0B0.toInt() else 0xFFE2BC8A.toInt())
            drawFood(c, i + 1, cx, 58f, 1f)
        }
        // the worktop
        rr(8f, 148f, 992f, 760f, 60f, 0xFFB86480.toInt()); rr(8f, 136f, 992f, 742f, 60f, pink)
        rr(20f, 136f, 980f, 160f, 12f, pale)
        // basket
        rr(34f, 172f, 180f, 400f, 22f, pale); rr(52f, 190f, 162f, 382f, 14f, deep); rr(64f, 230f, 150f, 372f, 10f, 0xFFE592AC.toInt())
        // sink, its drain, and the tap with the yellow lever
        rr(208f, 168f, 606f, 404f, 40f, deep); rr(224f, 196f, 590f, 392f, 34f, 0xFFE897B1.toInt())
        p.color = deep; c.drawCircle(407f, 350f, 26f, p); p.color = pale; for (a in 0 until 6) c.drawCircle(407f + 14f * kotlin.math.cos(a * 1.047f), 350f + 14f * kotlin.math.sin(a * 1.047f), 4f, p)
        val sky = 0xFF5FB8E4.toInt(); val lever = held and BK_LEVER != 0
        rr(352f, 226f, 428f, 300f, 26f, 0xFF3C8EBC.toInt()); rr(350f, 134f, 430f, 280f, 40f, sky)
        p.color = 0xFF8ED2F2.toInt(); c.drawCircle(390f, 280f, 38f, p); p.color = 0xFFC8ECFB.toInt(); c.drawCircle(378f, 268f, 12f, p)
        val ly = if (lever) 12f else 0f
        rr(362f, 158f + ly, 418f, 206f + ly, 10f, 0xFFB08A10.toInt()); rr(362f, 154f + ly, 418f, 196f + ly, 10f, 0xFFF4CC28.toInt())
        // the chopping board
        val bd = if (held and BK_BOARD != 0) 8f else 0f
        rr(192f, 432f, 604f, 644f, 24f, 0xFFA89A10.toInt()); rr(192f, 418f + bd, 604f, 628f + bd, 24f, 0xFFF0E022.toInt())
        rr(212f, 460f + bd, 226f, 560f + bd, 7f, 0xFFC8BA18.toInt())
        if (food > 0) drawFood(c, food, 408f, 523f + bd, 1.9f)
        else { text.color = 0xFF9A8E14.toInt(); text.textSize = 30f; c.drawText("PICK A FOOD,", 412f, 518f, text); c.drawText("THEN TAP TO CHOP", 412f, 556f, text) }
        // the hand buttons
        fun hand(x: Float, y: Float, k: Int, side: Int, on: Boolean) {
            val o = if (on) 6f else 0f
            p.color = pale; c.drawCircle(x, y, 74f, p); p.color = side; c.drawCircle(x, y + 8f, 62f, p); p.color = k; c.drawCircle(x, y + o - 2f, 60f, p)
            p.color = 0xFFC8301E.toInt(); val by = y + o
            c.drawRoundRect(x - 19f, by - 4f, x + 21f, by + 32f, 14f, 14f, p)
            for (i in 0 until 4) { val fx = x - 15f + i * 11.5f; c.drawRoundRect(fx - 5f, by - 32f + intArrayOf(7, 0, 0, 8)[i], fx + 5f, by + 8f, 5f, 5f, p) }
            c.save(); c.rotate(-42f, x - 14f, by + 12f); c.drawRoundRect(x - 20f, by - 18f, x - 9f, by + 14f, 5f, 5f, p); c.restore()
        }
        hand(103f, 535f, 0xFFF8C030.toInt(), 0xFFB07A10.toInt(), held and BK_YELLOW != 0)
        hand(712f, 520f, sky, 0xFF2E7AA8.toInt(), held and BK_BLUE != 0)
        // the four selection keys
        p.color = pale; c.drawCircle(877f, 520f, 104f, p); p.color = pink; c.drawCircle(877f, 520f, 97f, p)
        for ((bit, x, y) in listOf(Triple(BK_UP, 877f, 464f), Triple(BK_DOWN, 877f, 576f), Triple(BK_LEFT, 821f, 520f), Triple(BK_RIGHT, 933f, 520f))) {
            val red = bit == BK_LEFT || bit == BK_RIGHT; val o = if (held and bit != 0) 5f else 0f
            p.color = if (red) 0xFF8E1418.toInt() else 0xFFB07A10.toInt(); c.drawCircle(x, y + 6f, 33f, p)
            p.color = if (red) 0xFFDC2A2E.toInt() else 0xFFF8C030.toInt(); c.drawCircle(x, y + o, 32f, p)
        }
        // the burner, with whatever stands on it
        rr(652f, 164f, 954f, 404f, 26f, 0xFF8E1418.toInt()); rr(652f, 154f, 954f, 394f, 26f, 0xFFD8262A.toInt()); rr(670f, 172f, 936f, 376f, 20f, 0xFFB81C20.toInt())
        for (a in 0 until 4) { c.save(); c.rotate(45f + a * 90f, 803f, 274f); rr(853f, 262f, 928f, 286f, 12f, 0xFFD8262A.toInt()); c.restore() }
        stroke.color = 0xFFD8262A.toInt(); stroke.strokeWidth = 14f; c.drawCircle(803f, 274f, 72f, stroke)
        p.color = 0xFFD8262A.toInt(); c.drawCircle(803f, 274f, 34f, p)
        if (gas > 0) { val n = 16; for (i in 0 until n) { c.save(); c.rotate(i * 360f / n, 803f, 274f); val q = if (gas == 2) 116f else 104f
            p.color = 0xFFF08A1E.toInt(); c.drawPath(Path().apply { moveTo(793f, 274f - 80f); lineTo(803f, 274f - q); lineTo(813f, 274f - 80f); close() }, p); c.restore() } }
        if (pan == 1) {
            rr(664f, 256f, 942f, 292f, 16f, 0xFF3C8EBC.toInt()); p.color = 0xFF3C8EBC.toInt(); c.drawCircle(803f, 274f, 98f, p); p.color = sky; c.drawCircle(803f, 270f, 92f, p); p.color = 0xFF2F6E96.toInt(); c.drawCircle(803f, 274f, 76f, p)
        } else if (pan == 2) {
            c.save(); c.rotate(38f, 803f, 274f); rr(880f, 258f, 960f, 290f, 14f, 0xFFF4CC28.toInt()); c.restore()
            p.color = 0xFF2A2C32.toInt(); c.drawCircle(803f, 274f, 98f, p); p.color = 0xFF50545E.toInt(); c.drawCircle(803f, 274f, 82f, p)
        }
        text.color = 0xFFFFE8E8.toInt(); text.textSize = 24f
        c.drawText(arrayOf("TAP: POT / PAN", "POT", "FRYING PAN")[pan], 803f, 368f, text)
        // the front: a blank name window and the oven strip with the gas knob
        rr(236f, 672f, 572f, 728f, 12f, deep); rr(244f, 678f, 564f, 722f, 10f, 0xFF9CD4F0.toInt())
        rr(640f, 662f, 984f, 814f, 22f, 0xFF8E1418.toInt()); rr(640f, 652f, 984f, 804f, 22f, 0xFFD8262A.toInt()); rr(664f, 668f, 926f, 788f, 14f, 0xFF2E4FA0.toInt())
        text.textSize = 25f
        for ((i, s) in listOf("OFF" to 700f, "LOW" to 700f, "HIGH" to 890f).withIndex()) { text.color = if (i == gas) 0xFFFFE070.toInt() else 0xFF9AB0E0.toInt(); c.drawText(s.first, s.second, if (i == 1) 768f else if (i == 0) 704f else 736f, text) }
        p.color = 0xFFB07A10.toInt(); c.drawCircle(796f, 734f, 56f, p); p.color = 0xFFF8C830.toInt(); c.drawCircle(796f, 728f, 54f, p)
        c.save(); c.rotate(floatArrayOf(0f, -55f, -120f)[gas], 796f, 728f); rr(782f, 676f, 810f, 780f, 12f, 0xFFFFDE68.toInt()); rr(792f, 680f, 800f, 706f, 4f, 0xFFB0301E.toInt()); c.restore()
        p.color = 0xFFF8C830.toInt(); c.drawCircle(954f, 740f, 11f, p)
        c.restore()
    }

    /** potato, onion, green pepper, tomato, carrot, green onion, meat, egg, cucumber */
    private fun drawFood(c: Canvas, id: Int, cx: Float, cy: Float, k: Float) {
        val p = paint
        c.save(); c.translate(cx, cy); c.scale(k, k)
        fun oval(l: Float, t: Float, r: Float, b: Float, col: Int) { p.color = col; c.drawOval(l, t, r, b, p) }
        fun rr(l: Float, t: Float, r: Float, b: Float, q: Float, col: Int) { p.color = col; c.drawRoundRect(l, t, r, b, q, q, p) }
        when (id) {
            1 -> { oval(-36f, -26f, 36f, 28f, 0xFFB98A4A.toInt()); oval(-33f, -26f, 32f, 23f, 0xFFD9AE6C.toInt()); for ((x, y) in listOf(-14f to -8f, 10f to 4f, 16f to -12f, -6f to 12f)) oval(x - 3f, y - 2f, x + 3f, y + 2f, 0xFF9A7038.toInt()) }
            2 -> { p.color = 0xFFC88A3A.toInt(); c.drawPath(Path().apply { moveTo(0f, -38f); quadTo(6f, -24f, 28f, -10f); quadTo(40f, 14f, 14f, 30f); lineTo(-14f, 30f); quadTo(-40f, 14f, -28f, -10f); quadTo(-6f, -24f, 0f, -38f); close() }, p)
                stroke.color = 0xFF9A6424.toInt(); stroke.strokeWidth = 2.5f; c.drawLine(0f, -28f, 0f, 28f, stroke); c.drawArc(-18f, -28f, 18f, 32f, 90f, 180f, false, stroke); c.drawArc(-18f, -28f, 18f, 32f, 270f, 180f, false, stroke) }
            3 -> { rr(-4f, -40f, 5f, -20f, 4f, 0xFF3E7A28.toInt()); oval(-32f, -26f, 4f, 32f, 0xFF2C8A3A.toInt()); oval(-4f, -26f, 32f, 32f, 0xFF2C8A3A.toInt()); oval(-15f, -28f, 15f, 36f, 0xFF3FAE50.toInt()) }
            4 -> { oval(-33f, -28f, 33f, 32f, 0xFFD8261E.toInt()); oval(-22f, -18f, -6f, -6f, 0xFFF27A6E.toInt()); p.color = 0xFF3C8A34.toInt(); for (a in 0 until 5) { c.save(); c.rotate(a * 72f, 0f, -24f); c.drawOval(-4f, -40f, 4f, -22f, p); c.restore() } }
            5 -> { c.rotate(-24f); p.color = 0xFF3C9A3C.toInt(); for (a in -1..1) { c.save(); c.rotate(a * 24f, -28f, 0f); c.drawOval(-46f, -5f, -24f, 5f, p); c.restore() }
                p.color = 0xFFEE7E22.toInt(); c.drawPath(Path().apply { moveTo(-26f, -15f); quadTo(10f, -14f, 42f, 0f); quadTo(10f, 14f, -26f, 15f); quadTo(-34f, 0f, -26f, -15f); close() }, p); stroke.color = 0xFFB85A10.toInt(); stroke.strokeWidth = 2.5f; c.drawLine(-14f, -12f, -10f, -4f, stroke); c.drawLine(4f, 10f, 6f, 3f, stroke) }
            6 -> { c.rotate(-24f); rr(-42f, -9f, 14f, 9f, 8f, 0xFFF4F6E8.toInt()); rr(0f, -9f, 22f, 9f, 4f, 0xFFA8D070.toInt()); p.color = 0xFF3C9A3C.toInt(); c.drawPath(Path().apply { moveTo(16f, -9f); lineTo(46f, -18f); lineTo(38f, -4f); lineTo(48f, 3f); lineTo(38f, 8f); lineTo(44f, 18f); lineTo(16f, 9f); close() }, p) }
            7 -> { oval(-38f, -24f, 38f, 28f, 0xFFF4DCD0.toInt()); oval(-32f, -19f, 32f, 22f, 0xFFC03A34.toInt()); stroke.color = 0xFFF4DCD0.toInt(); stroke.strokeWidth = 4f; c.drawLine(-12f, -16f, 0f, 4f, stroke); c.drawLine(0f, 4f, 22f, 8f, stroke); oval(-6f, -2f, 8f, 10f, 0xFFF4DCD0.toInt()) }
            8 -> { p.color = 0xFFD8CCBA.toInt(); c.drawOval(-27f, -34f, 27f, 34f, p); oval(-25f, -34f, 23f, 29f, 0xFFFBF6EC.toInt()) }
            9 -> { c.rotate(-24f); rr(-42f, -12f, 42f, 12f, 12f, 0xFF1F6E30.toInt()); rr(-38f, -10f, 38f, 4f, 7f, 0xFF36964A.toInt()); for (i in 0 until 6) oval(-32f + i * 12f, -5f + i % 2 * 5f, -28f + i * 12f, -1f + i % 2 * 5f, 0xFFA8DCA0.toInt()) }
        }
        c.restore()
    }

    private fun drawKeroro(c: Canvas, held: Int) {
        val bw = body.width(); val bh = body.height()
        // the octagonal mat, green with a lighter rim
        val cx = body.centerX(); val cy = body.centerY()
        val hw = bw * 0.47f; val hh = bh * 0.47f; val k = 0.42f
        path.reset()
        path.moveTo(cx - hw * k, cy - hh); path.lineTo(cx + hw * k, cy - hh)
        path.lineTo(cx + hw, cy - hh * k); path.lineTo(cx + hw, cy + hh * k)
        path.lineTo(cx + hw * k, cy + hh); path.lineTo(cx - hw * k, cy + hh)
        path.lineTo(cx - hw, cy + hh * k); path.lineTo(cx - hw, cy - hh * k); path.close()
        paint.color = 0x55000000; c.save(); c.translate(0f, bh * 0.02f); c.drawPath(path, paint); c.restore()
        paint.shader = LinearGradient(0f, body.top, 0f, body.bottom, 0xFF4FB548.toInt(), 0xFF2E8A2C.toInt(), Shader.TileMode.CLAMP)
        c.drawPath(path, paint); paint.shader = null
        stroke.color = 0xFFB8E68A.toInt(); stroke.strokeWidth = bw * 0.012f; c.drawPath(path, stroke)
        // a yellow band behind the pads
        paint.color = 0xFFF4D23C.toInt()
        val cyPads = ctls.firstOrNull()?.cy ?: cy
        c.drawRoundRect(body.left + bw * 0.1f, cyPads - bh * 0.24f, body.right - bw * 0.1f, cyPads + bh * 0.24f, bh * 0.24f, bh * 0.24f, paint)
        for (kk in ctls) {
            val d = held and kk.bit != 0
            val (lt, dk) = when (kk.bit) {
                K_RED -> 0xFFFF5A4A.toInt() to 0xFFA0140E.toInt()
                K_GREEN -> 0xFF5ED35A.toInt() to 0xFF1F7A1C.toInt()
                else -> 0xFFF2F2F2.toInt() to 0xFF9A9A9A.toInt()
            }
            shade(c, kk.cx, kk.cy, kk.r, lt, dk, d)
            when (kk.bit) {
                K_RED -> label(c, "◀", kk.cx, kk.cy, kk.r * 0.7f, 0xFFFFFFFF.toInt())
                K_GREEN -> label(c, "▶", kk.cx, kk.cy, kk.r * 0.7f, 0xFFFFFFFF.toInt())
                K_X -> label(c, kk.label, kk.cx, kk.cy, kk.r * 0.9f, 0xFF2D5BD8.toInt())
                else -> label(c, kk.label, kk.cx, kk.cy, kk.r * 0.9f, 0xFFE0352B.toInt())
            }
        }
    }

    private fun drawMattore(c: Canvas, held: Int) {
        val bw = body.width(); val bh = body.height()
        for (p in 0..1) {
            val ox = body.left + bw * (if (p == 0) 0.02f else 0.52f); val mw = bw * 0.46f
            val mat = RectF(ox, body.top + bh * 0.03f, ox + mw, body.bottom - bh * 0.03f)
            paint.color = 0x55000000; c.drawRoundRect(mat.left, mat.top + bh * 0.02f, mat.right, mat.bottom + bh * 0.02f, bh * 0.05f, bh * 0.05f, paint)
            paint.color = 0xFFF4F1E6.toInt(); c.drawRoundRect(mat, bh * 0.05f, bh * 0.05f, paint)
            stroke.color = 0xFFD4CFBE.toInt(); stroke.strokeWidth = bw * 0.004f; c.drawRoundRect(mat, bh * 0.05f, bh * 0.05f, stroke)
            label(c, if (p == 0) "1P" else "2P", ox + mw * 0.92f, body.top + bh * 0.1f, bh * 0.05f, 0xFF8A8270.toInt())
        }
        for (k in ctls) {
            val d = held and k.bit != 0
            val b = (k.bit shr 4).let { if (it >= 0x20) it shr 5 else it }
            if (b == 0x10) {
                paint.color = if (d) 0xFF606060.toInt() else 0xFF909090.toInt()
                c.drawRoundRect(k.rect, k.rect.height() / 2, k.rect.height() / 2, paint)
                label(c, k.label, k.rect.centerX(), k.rect.centerY(), k.rect.height() * 0.5f, Color.WHITE)
                continue
            }
            val col = when (b) { 1 -> 0xFF2F6BE0.toInt(); 2 -> 0xFFF2C81E.toInt(); 4 -> 0xFFE23A2E.toInt(); else -> 0xFF2FA845.toInt() }
            val r = RectF(k.rect).apply { if (d) inset(width() * 0.03f, height() * 0.03f) }
            paint.color = col; c.drawRoundRect(r, r.width() * 0.12f, r.width() * 0.12f, paint)
            if (d) { paint.color = 0x44000000; c.drawRoundRect(r, r.width() * 0.12f, r.width() * 0.12f, paint) }
            paint.color = 0x55FFFFFF; c.drawCircle(r.centerX(), r.centerY(), r.height() * 0.22f, paint)
        }
    }

    // ---- touch ----
    private fun stickBits(k: Ctl, x: Float, y: Float): Int {
        val dx = x - k.cx; val dy = y - k.cy
        k.knobDx = (dx / k.r).coerceIn(-1f, 1f); k.knobDy = (dy / k.r).coerceIn(-1f, 1f)
        if (hypot(dx, dy) < k.r * 0.25f) return 0
        val a = Math.toDegrees(atan2(dy.toDouble(), dx.toDouble()))
        var b = 0
        if (a > -67.5 && a < 67.5) b = b or k.stickBits[3]
        if (a > 112.5 || a < -112.5) b = b or k.stickBits[2]
        if (a > 22.5 && a < 157.5) b = b or k.stickBits[1]
        if (a < -22.5 && a > -157.5) b = b or k.stickBits[0]
        return b
    }

    private fun at(x: Float, y: Float): Ctl? = ctls.firstOrNull { it.hit(x, y) }

    private fun update() {
        var m = 0
        for ((id, k) in pointers) m = m or if (k == null) 0 else if (k.stick) (stickOf[id] ?: 0) else k.bit
        if (m != mask) {
            if (m and mask.inv() != 0) performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
            if (m and RESET_KEY != 0 && mask and RESET_KEY == 0) onReset?.invoke()
            mask = m
            send()
        }
        invalidate()
    }

    @SuppressLint("ClickableViewAccessibility")
    override fun onTouchEvent(e: MotionEvent): Boolean {
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN, MotionEvent.ACTION_POINTER_DOWN -> {
                val i = e.actionIndex; val id = e.getPointerId(i)
                val k = at(e.getX(i), e.getY(i))
                pointers[id] = k
                if (style == "bistro" && k != null && k.bit and BK_TOGGLES != 0) kitchen(k.bit)
                if (k?.stick == true) stickOf[id] = stickBits(k, e.getX(i), e.getY(i))
                update()
            }
            MotionEvent.ACTION_MOVE -> {
                for (i in 0 until e.pointerCount) {
                    val id = e.getPointerId(i)
                    val k = pointers[id]
                    if (k?.stick == true) stickOf[id] = stickBits(k, e.getX(i), e.getY(i))
                    else if (style != "bistro" && pointers.containsKey(id)) {
                        // a finger sliding onto the racket head counts as a swing too
                        val n = at(e.getX(i), e.getY(i))
                        if (n?.stick != true) pointers[id] = n
                    }
                }
                update()
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_POINTER_UP -> {
                val id = e.getPointerId(e.actionIndex)
                pointers.remove(id)?.let { if (it.stick) { it.knobDx = 0f; it.knobDy = 0f } }
                stickOf.remove(id)
                update()
            }
            MotionEvent.ACTION_CANCEL -> {
                pointers.clear(); stickOf.clear(); ctls.forEach { it.knobDx = 0f; it.knobDy = 0f }; update()
            }
        }
        return true
    }
}
