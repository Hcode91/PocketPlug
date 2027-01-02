package com.hcode91.pocketplug

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.*
import android.view.HapticFeedbackConstants
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.View
import kotlin.math.abs
import kotlin.math.hypot

/** The home computers that share [HomeComputerView]: their keyboards, colours and what a pad can press on them. */
enum class HomeLook(val library: String, val hasPad: Boolean, val ascii: Boolean, val drives: Boolean = false) {
    ALICE32("alice", true, false), ALICE90("alice", true, false), APPLE1("apple1", false, true), ABC80("abc80", true, true),
    PCW8256("pcw", true, false, true), PCW9512("pcw", true, false, true),
    CPC464("cpc", true, false), CPC6128("cpc", true, false, true), APPLE2GS("iigs", true, false, true),
    LYNX("lynx", true, false), ATOM("atom", true, false), RX78("rx78", true, false), ATARI_ST("atarist", true, false, true),
    CGENIE("cgenie", true, false), C16("c16", true, false), PLUS4("c16", true, false), PET2001("pet", true, false), PET4032("pet", true, false), CBM8032("pet", true, false),
    COMPUCOLOR("compclr2", true, false, true), VIP("vip", true, false), CREATIVISION("crvision", true, false), DAI("dai", true, false), ENTERPRISE("ep", true, false, true),
    DRAGON32("dragon", true, false), DRAGON64("dragon", true, false), SORCERER("sorcerer", true, false), FM7("fm7", true, false, true), FM77AV("fm7", true, false, true),
    GALAKSIJA("galaxy", true, false), JUPITER_ACE("jupace", true, false), AQUARIUS("aquarius", true, false), EXL100("exl100", true, false),
    INTERACT("interact", true, false), LASER200("vz200", true, false), VZ200("vz200", true, false),
    HP85("hp85", true, false), HP86("hp86", true, false, true), IBM5100("ibm5100", true, false), IBM5110("ibm5100", true, false),
    JR100("jr100", true, false), JR200("jr200", true, false), MTX512("mtx", true, false), MERITUM("meritum", true, false), MICROBEE("microbee", true, false), MICROTAN("microtan", true, false),
    MULTI8("multi8", true, false), NASCOM1("nascom", true, false), NASCOM2("nascom", true, false), TK80BS("tk80bs", true, false),
    H8("heath", true, false), H88("heath", true, false), H89("heath", true, false, true), H11("h11", true, false, true);
    /** Heath's: an H19 terminal's keyboard, no joystick */
    val isHeath get() = ordinal >= H8.ordinal
    val isCpc get() = library == "cpc"
    /** machines for the desk: no joystick */
    val isDesk get() = this == HP85 || this == HP86 || isIbm
    val isIbm get() = library == "ibm5100"
    val isVz get() = library == "vz200"
    /** its picture is the mouse pad */
    val hasMouse get() = this == APPLE2GS || this == ATARI_ST
    /** the joystick is one of the things its pad can be */
    val hasJoy get() = isCpc || hasMouse || this == RX78 || this == CGENIE || this == C16 || this == PLUS4 || this == COMPUCOLOR || this == CREATIVISION || this == ENTERPRISE || isNew && !isHeath && !isDesk && !keysOnly
    /** had no joystick: the pad is its arrow keys */
    val keysOnly get() = this == MERITUM || this == MICROBEE || this == MULTI8 || isNascom || this == TK80BS
    val isNascom get() = library == "nascom"
    /** these share one recorder, and take left, right, up, down in that order */
    val isNew get() = ordinal >= DRAGON32.ordinal
    val isFm get() = library == "fm7"
    /** how many parts its joystick has: the Aquarius's hand controllers have six buttons */
    val joyParts get() = if (this == AQUARIUS) 10 else 6
    fun joyBits(m: Int) = if (isNew) (m shr 2 and 3) or (m and 3 shl 2) or (m and 15.inv()) else m
    /** the screen stands on the keyboard as one piece, green or white on black */
    val isPet get() = library == "pet"
    /** where a second player's joystick goes in the inputs */
    val joy2 get() = when (this) { CGENIE, C16, PLUS4, COMPUCOLOR, CREATIVISION, ENTERPRISE, DRAGON32, DRAGON64, FM7, FM77AV, EXL100, INTERACT, LASER200, VZ200, JR100, JR200, MTX512, MICROTAN -> 8; else -> 16 }

    /** One key: what it sends, what it sends with SHIFT (machines that take characters), its second legend and the word above it. */
    class K(val label: String, val code: Int, val units: Float = 1f, val top: String = "", val alt: Int = 0, val word: String = "", val tint: Int = 0) { val rect = RectF(); var down = false }

    val rows: List<List<K>> by lazy { when (this) {
        ALICE32, ALICE90 -> alice()
        APPLE1 -> apple1()
        ABC80 -> abc80()
        PCW8256, PCW9512 -> pcw()
        CPC464, CPC6128 -> cpc()
        APPLE2GS -> iigs()
        LYNX -> lynx()
        ATOM -> atom()
        RX78 -> rx78()
        ATARI_ST -> atariSt()
        CGENIE -> cgenie()
        C16, PLUS4 -> c16()
        PET2001, PET4032 -> pet()
        CBM8032 -> cbm()
        COMPUCOLOR -> compucolor()
        VIP -> vip()
        CREATIVISION -> creativision()
        DAI -> dai()
        ENTERPRISE -> enterprise()
        DRAGON32, DRAGON64 -> dragon()
        SORCERER -> sorcerer()
        FM7, FM77AV -> fm7()
        GALAKSIJA -> galaksija()
        JUPITER_ACE -> jupiterAce()
        AQUARIUS -> aquarius()
        EXL100 -> exl100()
        INTERACT -> interact()
        LASER200, VZ200 -> laser200()
        HP85 -> hp85()
        HP86 -> hp86()
        IBM5100, IBM5110 -> ibm5100()
        JR100 -> jr100()
        JR200 -> jr200()
        MTX512 -> mtx512()
        MERITUM -> meritum()
        MICROBEE -> microbee()
        MICROTAN -> microtan()
        MULTI8 -> multi8()
        NASCOM1, NASCOM2 -> nascom()
        TK80BS -> tk80bs()
        H8 -> heath8()
        H88, H89, H11 -> heath()
    } }
    /** how far each row starts from the left, in keys */
    val inset: FloatArray get() = when (this) {
        ALICE32 -> floatArrayOf(0.7f, 0.95f, 1.15f, 0f, 3.5f); ALICE90 -> floatArrayOf(0.5f, 0f, 0.25f, 0.25f, 3.3f)
        APPLE1 -> floatArrayOf(0f, 0f, 0f, 0.3f, 3f); ABC80 -> floatArrayOf(0.7f, 0f, 0.2f, 0f, 2.3f)
        LYNX -> floatArrayOf(0.95f, 0.9f, 0.6f, 0f, 4.1f); ATOM -> floatArrayOf(0.6f, 0f, 0.1f, 0.5f, 3.3f); RX78 -> floatArrayOf(0.5f, 0f, 0f, 0f, 2.2f); ATARI_ST -> floatArrayOf(0.6f, 0f, 0f, 0f, 0f, 1.7f)
        CGENIE -> floatArrayOf(0f, 0.1f, 0f, 0f, 1.6f); C16 -> floatArrayOf(0.5f, 0.1f, 0.2f, 0f, 3.1f); PLUS4 -> floatArrayOf(1.2f, 0.3f, 0.1f, 0.2f, 0f, 3.6f)
        PET4032 -> floatArrayOf(0f, 0f, 0f, 0f, 3.5f); CBM8032 -> floatArrayOf(0.3f, 0f, 0.1f, 0f, 2.2f); COMPUCOLOR -> floatArrayOf(0.2f, 0f, 0f, 0f, 0f, 1f)
        VIP -> floatArrayOf(4.3f, 4.3f, 4.3f, 4.3f); DAI -> floatArrayOf(0.5f, 0f, 0.3f, 0f, 3.2f); ENTERPRISE -> floatArrayOf(0.4f, 0f, 0f, 0f, 0f, 3f)
        DRAGON32, DRAGON64 -> floatArrayOf(0.3f, 0f, 0.15f, 0f, 2.6f); SORCERER -> floatArrayOf(0.5f, 0.5f, 0f, 0.35f, 3.1f); FM7, FM77AV -> floatArrayOf(0.6f, 0f, 0f, 0f, 0f, 1.6f)
        GALAKSIJA -> floatArrayOf(0.5f, 0f, 0.15f, 0.5f, 3.6f); JUPITER_ACE -> floatArrayOf(0f, 0.35f, 0.55f, 0f); AQUARIUS -> floatArrayOf(0.35f, 0f, 0.05f, 0.1f); EXL100 -> floatArrayOf(0.35f, 0f, 0.5f, 0.9f, 1.9f)
        INTERACT -> floatArrayOf(0.5f, 0f, 0.15f, 0f, 1.5f); LASER200, VZ200 -> floatArrayOf(0f, 0.35f, 0f, 0.25f); HP85, HP86 -> floatArrayOf(0f, 0.3f, 0f, 0.1f, 0f, 2.3f); IBM5100, IBM5110 -> floatArrayOf(0f, 0.4f, 0.6f, 0f, 1.6f)
        JR100 -> floatArrayOf(0.3f, 0.75f, 0f, 0.35f); JR200 -> floatArrayOf(0.3f, 0f, 0f, 0f, 0.6f); MTX512 -> floatArrayOf(0f, 0f, 0f, 0f, 3.5f); MERITUM -> floatArrayOf(0.7f, 0f, 0.3f, 0.5f, 2.4f); MICROBEE -> floatArrayOf(0f, 0f, 0f, 0f, 2.1f)
        MICROTAN -> floatArrayOf(0f, 0f, 0f, 0f, 3.5f); MULTI8 -> floatArrayOf(0.4f, 0f, 0f, 0f, 2.3f); NASCOM1, NASCOM2 -> floatArrayOf(0.5f, 0.9f, 0f, 0.25f, 0.1f); TK80BS -> floatArrayOf(0.3f, 0f, 0f, 0f, 2f)
        H8 -> floatArrayOf(0f, 0f, 0f, 0f, 0f, 0f, 3f); H88, H89, H11 -> floatArrayOf(0f, 0f, 0f, 0f, 0f, 3f)
        else -> floatArrayOf(0f, 0f, 0f, 0f, 0f, 0f)
    }
    val width: Float get() = if (this == VIP) 9f else rows.withIndex().maxOf { (i, r) -> inset[i] + r.sumOf { it.units.toDouble() }.toFloat() }
    /** keys that stay down for the next one */
    val mods: Set<Int> get() = when (this) { ALICE32, ALICE90 -> setOf(62, 6); PCW8256, PCW9512 -> setOf(21, 87, 73); CPC464, CPC6128 -> setOf(21, 23); APPLE2GS -> setOf(54, 55, 56, 58); LYNX -> setOf(7, 22); ATOM -> setOf(86, 87); RX78 -> setOf(72, 74); ATARI_ST -> setOf(29, 42, 54, 56); CGENIE -> setOf(56, 57, 60); C16, PLUS4 -> setOf(15, 58, 61); PET2001, PET4032 -> setOf(64, 69); CBM8032 -> setOf(48, 54); COMPUCOLOR -> setOf(132, 133); VIP -> emptySet(); CREATIVISION -> setOf(63, 127); DAI -> setOf(46, 62); ENTERPRISE -> setOf(7, 15, 63, 69); DRAGON32, DRAGON64 -> setOf(55); SORCERER -> setOf(1, 2, 4); FM7, FM77AV -> setOf(96, 97, 100); GALAKSIJA -> setOf(53); JUPITER_ACE -> setOf(0, 1); AQUARIUS -> setOf(60, 61); EXL100 -> setOf(32, 8, 15); INTERACT -> setOf(7, 6); LASER200, VZ200 -> setOf(18, 10); HP85, HP86 -> setOf(80, 82); IBM5100, IBM5110 -> setOf(72, 73); JR100 -> setOf(0, 1); JR200 -> setOf(57, 58, 59); MTX512 -> setOf(48, 54, 16); MERITUM -> setOf(56, 57); MICROBEE -> setOf(57, 63); MICROTAN -> setOf(30, 44); MULTI8, TK80BS -> setOf(96, 97); NASCOM1, NASCOM2 -> setOf(3, 4); H8, H88, H89, H11 -> setOf(96, 97); else -> setOf(SHIFT, CTRL) }

    val sets: List<Keys> by lazy { when (this) {
        ALICE32, ALICE90 -> listOf(set("Q S Z W", "Z", "W", "Q", "S", "SPACE", "ENTER"), set("S D", "E", "X", "S", "D", "SPACE", "ENTER"), set("K M O ;", "O", ";", "K", "M", "SPACE", "ENTER"))
        ABC80 -> listOf(set("W A S D", "W", "S", "A", "D", "SPACE", "RETURN"), set("8 2 4 6", "8", "2", "4", "6", "5", "RETURN"), set("A Z , .", "A", "Z", ",", ".", "SPACE", "RETURN"))
        PCW8256, PCW9512 -> listOf(set("Q A O P", "Q", "A", "O", "P", "SPACE", "RETURN"), set("Cursor keys", "↑", "↓", "←", "→", "SPACE", "RETURN"), set("A Z , .", "A", "Z", ",", ".", "SPACE", "RETURN"),
            Keys("Joystick", intArrayOf(JOY, JOY + 1, JOY + 2, JOY + 3, JOY + 4, codeOf("SPACE"))))
        CPC464, CPC6128 -> listOf(Keys("Joystick", IntArray(6) { JOY + it }), set("Q A O P", "Q", "A", "O", "P", "SPACE", "RETURN"), set("Cursor keys", "↑", "↓", "←", "→", "COPY", "SPACE"), set("Q A \\ Z", "Q", "A", "\\", "Z", "SPACE", "RETURN"))
        APPLE2GS -> listOf(Keys("Joystick", IntArray(6) { JOY + it }), set("Arrow keys", "↑", "↓", "←", "→", "SPACE", "RETURN"), set("I M J K", "I", "M", "J", "K", "SPACE", "RETURN"), set("A Z , .", "A", "Z", ",", ".", "SPACE", "RETURN"))
        APPLE1 -> listOf(Keys("", IntArray(6)))
        LYNX -> listOf(set("Arrow keys", "↑", "↓", "←", "→", "SPACE", "RETURN"), set("Q A O P", "Q", "A", "O", "P", "SPACE", "RETURN"), set("A Z , .", "A", "Z", ",", ".", "SPACE", "RETURN"))
        ATOM -> listOf(set("Z X ; .", ";", ".", "Z", "X", "RETURN", "SHIFT"), set("Q A Z X", "Q", "A", "Z", "X", "SHIFT", "SPACE"), set("SHIFT, REPT", "Q", "A", "SHIFT", "REPT", "SPACE", "RETURN"))
        RX78 -> listOf(Keys("Joystick", IntArray(6) { JOY + it }), set("Arrow keys", "↑", "↓", "←", "→", "SPACE", "RETURN"))
        ATARI_ST -> listOf(Keys("Joystick", intArrayOf(JOY, JOY + 1, JOY + 2, JOY + 3, JOY + 4, codeOf("SPACE"))), set("Arrow keys", "↑", "↓", "←", "→", "SPACE", "RETURN"), set("Q A O P", "Q", "A", "O", "P", "SPACE", "RETURN"))
        CGENIE -> listOf(Keys("Joystick", intArrayOf(JOY, JOY + 1, JOY + 2, JOY + 3, JOY + 4, codeOf("SPACE"))), set("Arrow keys", "↑", "↓", "←", "→", "SPACE", "RETURN"), set("A Z , .", "A", "Z", ",", ".", "SPACE", "RETURN"))
        C16, PLUS4 -> listOf(Keys("Joystick", intArrayOf(JOY, JOY + 1, JOY + 2, JOY + 3, JOY + 4, codeOf("SPACE"))), set("Cursor keys", "↑", "↓", "←", "→", "SPACE", "RETURN"), set("A Z : ;", "A", "Z", ":", ";", "SPACE", "RETURN"), set("Q A O P", "Q", "A", "O", "P", "SPACE", "RETURN"))
        PET2001, PET4032, CBM8032 -> listOf(pad("Number pad", "8", "2", "4", "6", "5", "SPACE"), pad("Number pad, 0 and RETURN", "8", "2", "4", "6", "0", "RETURN"), set("W X A D", "W", "X", "A", "D", "S", "SPACE"), set("A Z , .", "A", "Z", ",", if (this == CBM8032) "." else ";", "SPACE", "RETURN"))
        COMPUCOLOR -> listOf(set("Arrow keys", "↑", "↓", "←", "→", "SPACE", "RETURN"), Keys("Joystick", intArrayOf(JOY, JOY + 1, JOY + 2, JOY + 3, JOY + 4, codeOf("SPACE"))), set("8 2 4 6", "8", "2", "4", "6", "5", "RETURN"))
        VIP -> listOf(set("2 8 4 6", "2", "8", "4", "6", "5", "F"), set("5 8 7 9", "5", "8", "7", "9", "6", "4"), set("1 4 C D", "1", "4", "C", "D", "5", "6"))
        CREATIVISION -> listOf(Keys("Joystick", IntArray(6) { JOY + it }))
        DAI -> listOf(set("Cursor keys", "↑", "↓", "←", "→", "SPACE", "RETURN"), set("Q A O P", "Q", "A", "O", "P", "SPACE", "RETURN"))
        ENTERPRISE -> listOf(Keys("Joystick", intArrayOf(JOY, JOY + 1, JOY + 2, JOY + 3, JOY + 4, codeOf("ENTER"))), set("Q A O P", "Q", "A", "O", "P", "SPACE", "ENTER"), set("Q Z I P", "Q", "Z", "I", "P", "SPACE", "ENTER"))
        DRAGON32, DRAGON64 -> listOf(stick("SPACE"), set("Arrow keys", "↑", "↓", "←", "→", "SPACE", "ENTER"), set("A Z , .", "A", "Z", ",", ".", "SPACE", "ENTER"), set("Q A O P", "Q", "A", "O", "P", "SPACE", "ENTER"))
        SORCERER -> listOf(pad("Number pad", "8", "2", "4", "6", "5", "SPACE"), set("W Z A S", "W", "Z", "A", "S", "SPACE", "RETURN"), set("A Z , .", "A", "Z", ",", ".", "SPACE", "RETURN"))
        FM7, FM77AV -> listOf(Keys("Joystick", IntArray(6) { JOY + it }), set("Cursor keys", "↑", "↓", "←", "→", "SPACE", "RETURN"), set("A Z , .", "A", "Z", ",", ".", "SPACE", "RETURN"), set("Q A O P", "Q", "A", "O", "P", "SPACE", "RETURN"))
        GALAKSIJA -> listOf(set("Arrow keys", "↑", "↓", "←", "→", "SPACE", "ENTER"), set("Q A O P", "Q", "A", "O", "P", "SPACE", "ENTER"))
        JUPITER_ACE -> listOf(Keys("The game's own keys", intArrayOf(JOY, JOY + 1, JOY + 2, JOY + 3, JOY + 4, codeOf("SPACE"))), set("7 6 5 8", "7", "6", "5", "8", "0", "SPACE"), set("Q A O P", "Q", "A", "O", "P", "SPACE", "ENTER"))
        H8, H88, H89, H11 -> listOf(set("8 2 4 6", "8", "2", "4", "6", "5", "RETURN"), set("A Z , .", "A", "Z", ",", ".", "SPACE", "RETURN"), set("W X A D", "W", "X", "A", "D", "SPACE", "RETURN"), set("K J H L", "K", "J", "H", "L", "SPACE", "RETURN"))
        INTERACT -> listOf(Keys("Joystick", IntArray(6) { JOY + it }))
        LASER200, VZ200 -> listOf(Keys("Joystick", IntArray(6) { JOY + it }), set("Q A M ,", "Q", "A", "M", ",", "SPACE", "SHIFT"), set("M , SHIFT", "Q", "A", "M", ",", "SHIFT", "SPACE"), set("A Z , .", "A", "Z", ",", ".", "SPACE", "RETURN"))
        HP85, HP86 -> listOf(set("Arrow keys", "↑", "↓", "←", "→", "SPACE", "END LINE"), set("8 2 4 6", "8", "2", "4", "6", "5", "END LINE"), set("k1 to k4", "k1", "k2", "k3", "k4", "END LINE", "SPACE"))
        IBM5100, IBM5110 -> listOf(set("8 2 4 6", "8", "2", "4", "6", "5", "EXECUTE"), set("Arrow keys", "↑", "↓", "⇐", "⇒", "SPACE", "EXECUTE"))
        JR100 -> listOf(Keys("Joystick", IntArray(6) { JOY + it }), set("Q A O P", "Q", "A", "O", "P", "SPACE", "RETURN"), set("A Z , .", "A", "Z", ",", ".", "SPACE", "RETURN"))
        JR200 -> listOf(Keys("Joystick", IntArray(6) { JOY + it }), set("Arrow keys", "↑", "↓", "←", "→", "SPACE", "RETURN"), set("Q A O P", "Q", "A", "O", "P", "SPACE", "RETURN"))
        MTX512 -> listOf(Keys("Joystick", IntArray(6) { JOY + it }), set("Arrow keys", "↑", "↓", "←", "→", "SPACE", "RET"), set("Q A O P", "Q", "A", "O", "P", "SPACE", "RET"))
        MERITUM -> listOf(set("Arrow keys", "↑", "↓", "←", "→", "SPACE", "ENTER"), set("Q A O P", "Q", "A", "O", "P", "SPACE", "ENTER"), set("Arrow keys, CLEAR", "↑", "↓", "←", "→", "CLEAR", "SPACE"))
        MICROBEE -> listOf(set("Arrow keys", "↑", "↓", "←", "→", "SPACE", "RETURN"), set("A Z , .", "A", "Z", ",", ".", "SPACE", "RETURN"), set("Q A O P", "Q", "A", "O", "P", "SPACE", "RETURN"))
        MICROTAN -> listOf(Keys("Joystick", IntArray(6) { JOY + it }), set("Q A O P", "Q", "A", "O", "P", "SPACE", "RETURN"), set("A Z , .", "A", "Z", ",", ".", "SPACE", "RETURN"))
        MULTI8 -> listOf(set("Arrow keys", "↑", "↓", "←", "→", "SPACE", "RETURN"), set("8 2 4 6", "8", "2", "4", "6", "5", "RETURN"))
        NASCOM1, NASCOM2 -> listOf(set("Arrow keys", "↑", "↓", "←", "→", "SPACE", "ENTER"), set("← ↑ →, SPACE, H", "→", "↓", "←", "↑", "SPACE", "H"), set("Q A O P", "Q", "A", "O", "P", "SPACE", "ENTER"))
        TK80BS -> listOf(set("Arrow keys", "↑", "↓", "←", "→", "SPACE", "RETURN"), set("8 2 4 6", "8", "2", "4", "6", "5", "RETURN"))
        EXL100 -> listOf(Keys("Joystick", IntArray(6) { JOY + it }), set("Arrow keys", "↑", "↓", "←", "→", "SPACE", "ENTER"))
        AQUARIUS -> listOf(Keys("Hand controller", IntArray(6) { JOY + it }), set("W S A D", "W", "S", "A", "D", "SPACE", "RTN"))
    } }
    private fun stick(two: String) = Keys("Joystick", intArrayOf(JOY, JOY + 1, JOY + 2, JOY + 3, JOY + 4, codeOf(two)))
    /** the PET's digits are on its number pad, the business model's in both places: these are the pad's */
    private fun pad(name: String, vararg k: String) = Keys(name, IntArray(6) { i -> names.lastOrNull { it.first == k[i] }?.second ?: 0 })
    /** the three small keys by the pad */
    val small: List<String> get() = when (this) { ALICE32, ALICE90 -> listOf("1", "O", "N"); ABC80 -> listOf("1", "J", "N"); CPC464, CPC6128, APPLE2GS, ATOM -> listOf("1", "SPACE", "RETURN"); ATARI_ST -> listOf("1", "F1", "RETURN"); RX78 -> listOf("1", "SPACE", "RETURN"); LYNX -> listOf("1", "Y", "N"); CGENIE, C16, PLUS4, COMPUCOLOR -> listOf("1", "SPACE", "RETURN"); PET2001, PET4032, CBM8032 -> listOf("Y", "N", "RETURN")
        VIP -> listOf("1", "A", "F"); CREATIVISION -> listOf("RESET", "1", "R"); DAI -> listOf("1", "O", "N"); ENTERPRISE -> listOf("1", "SPACE", "ENTER"); DRAGON32, DRAGON64, GALAKSIJA -> listOf("1", "Y", "ENTER"); SORCERER -> listOf("1", "Y", "RETURN"); FM7, FM77AV -> listOf("1", "Y", "RETURN"); JUPITER_ACE -> listOf("1", "S", "ENTER"); AQUARIUS -> listOf("K3", "K4", "K5"); EXL100 -> listOf("1", "2", "ENTER"); INTERACT -> listOf("1", "Y", "RETURN"); LASER200, VZ200 -> listOf("S", "Y", "RETURN"); HP85, HP86 -> listOf("1", "RUN", "END LINE"); IBM5100, IBM5110 -> listOf("1", "ATTN", "EXECUTE"); JR100, JR200, MICROBEE, MICROTAN, MULTI8, TK80BS -> listOf("1", "Y", "RETURN"); MTX512 -> listOf("1", "Y", "RET"); MERITUM, NASCOM1, NASCOM2 -> listOf("1", "Y", "ENTER"); H8, H88, H89, H11 -> listOf("SPACE", "Y", "RETURN"); else -> listOf("1", "S", "N") }

    /** what the pad presses: up, down, left, right, the big button, the second one; JOY = the joystick instead */
    class Keys(val name: String, val codes: IntArray)
    private fun set(name: String, vararg k: String) = Keys(name, IntArray(6) { codeOf(k[it]) })

    val names: List<Pair<String, Int>> by lazy { rows.flatten().filter { it.code != SHIFT && it.code != CTRL && it.code != LOCK && it.code != GAP && it.label.isNotEmpty() || it.units > 4 }.map { (if (it.units > 4) "SPACE" else it.label) to it.code }.distinctBy { it.second } }
    fun codeOf(n: String) = if (this == AQUARIUS && n.length == 2 && n[0] == 'K') JOY + 3 + n[1].digitToInt() else names.firstOrNull { it.first == n }?.second ?: 0
    fun nameOf(code: Int) = if (this == AQUARIUS && code in JOY + 4..JOY + 9) "K${code - JOY - 3}" else if (this == JUPITER_ACE && code == JOY + 4) "the game's fire" else if (code in JOY..JOY + 5) listOf("↑", "↓", "←", "→", if (isCpc) "FIRE 1" else "FIRE", if (this == ATARI_ST) "RIGHT" else "FIRE 2")[code - JOY] else names.firstOrNull { it.second == code }?.first ?: "?"
    fun parse(s: String?): Keys? {
        s ?: return null
        sets.firstOrNull { it.name == s }?.let { return it }
        val c = s.split(',').mapNotNull { it.toIntOrNull() }
        return if (c.size == 6) Keys("My own", c.toIntArray()) else null
    }
    fun store(k: Keys) = if (sets.any { it === k }) k.name else k.codes.joinToString(",")

    // ---- the keyboards ----
    // Alice: line * 8 + bit of the matrix, the keys in the French order; the words are what CONTROL types
    private fun alice(): List<List<K>> {
        fun k(l: String, code: Int, top: String = "", word: String = "", u: Float = 1f) = K(l, code, u, top, word = word)
        val digits = listOf(k("1", 12, "!", "RUN"), k("2", 20, "\"", "CONT"), k("3", 28, "#", "CSAVE"), k("4", 36, "$", "CLOAD"), k("5", 44, "%", "NEW"), k("6", 52, "&", "LIST"), k("7", 60, "'", "CLEAR"),
            k("8", 5, "(", "CLS"), k("9", 13, ")", "PRINT"), k("0", 4), k(":", 21, "*", "END"), k("-", 45, "=", "STOP"))
        val top = listOf(k("A", 10, word = "L.DEL"), k("Z", 58, word = "↑"), k("E", 40, word = "SET"), k("R", 18, word = "RESET"), k("T", 34, word = "READ"), k("Y", 11, word = "RESTORE"), k("U", 42, word = "FOR"),
            k("I", 9, word = "NEXT"), k("O", 57, word = "STEP"), k("P", 2, word = "INKEY$"), k("@", 0, word = "INPUT"))
        val home = listOf(k("Q", 8, word = "←"), k("S", 26, word = "→"), k("D", 32, word = "GOSUB"), k("F", 48, word = "RETURN"), k("G", 56, word = "IF"), k("H", 1, word = "THEN"),
            k("J", 17, word = "GOTO"), k("K", 25, word = "SOUND"), k("L", 33, word = "PEEK"), k("M", 29, word = "POKE"))
        val low = listOf(k("W", 19, word = "↓"), k("X", 3, word = "SGN"), k("C", 24, word = "INT"), k("V", 50, word = "RND"), k("B", 16, word = "ABS"), k("N", 49, word = "SIN"),
            k("/", 41, "?", "COS"), k(",", 37, "<", "TAN"), k(".", 53, ">", "LOG"), k(";", 61, "+", "SQR"))
        fun d(l: String, code: Int, u: Float = 1f) = K(l, code, u, tint = 2)
        return if (this == ALICE32) listOf(digits, top + k("BREAK", 22), home + k("ENTER", 51, u = 1.3f), listOf(k("CONTROL", 6, u = 1.5f)) + low + k("SHIFT", 62, u = 1.4f), listOf(K("", 59, 6f)))
            // its arrow keys are CONTROL with the letters that have the arrows on the Alice 32
            else listOf(digits + k("↑", COMBO + 58), listOf(d("BREAK", 22)) + top + listOf(k("←", COMBO + 8), k("→", COMBO + 26)), listOf(d("CTRL", 6)) + home + listOf(d("ENTER", 51, 1.5f), k("↓", COMBO + 19)),
                listOf(d("SHIFT", 62, 1.6f)) + low + d("SHIFT", 62, 1.6f), listOf(K("", 59, 8.2f)))
    }

    private fun chars(s: String, alt: String = "") = s.mapIndexed { i, ch -> val b = alt.getOrNull(i)?.takeIf { it != ' ' }; K("$ch", ch.code, top = b?.toString() ?: "", alt = b?.code ?: 0) }
    // the Apple I takes the seven bits of a character from whatever keyboard was wired to it; shifted letters as on a Teletype
    private fun apple1() = listOf(
        listOf(K("ESC", 27, tint = 1)) + chars("1234567890:-", "!\"#$%&'() *=") + listOf(K("RESET", 200, 1.5f, tint = 3)),
        listOf(K("CTRL", CTRL, 1.4f, tint = 1)) + chars("QWERTYUIOP", "        _@") + listOf(K("RETURN", 13, 1.9f, tint = 1), K("CLEAR", 201, 1.2f, tint = 1)),
        listOf(K("_", 95, 1.7f, "RUB OUT", tint = 1)) + chars("ASDFGHJKL;", "       [\\+") + listOf(K("'", 39, alt = 34, top = "\"")),
        listOf(K("SHIFT", SHIFT, 1.8f, tint = 1)) + chars("ZXCVBNM,./", "     ^]<>?") + listOf(K("SHIFT", SHIFT, 1.8f, tint = 1)),
        listOf(K("", 32, 7.5f, tint = 1)),
    )
    // Swedish: Ä Ö Å Ü É are [ \ ] ^ @, their small letters { | } ~ `
    private fun abc80() = listOf(
        chars("1234567890+", "!\"#$%&/()=?").map { if (it.alt == '$'.code) K(it.label, it.code, 1f, "¤", it.alt) else it } + listOf(K("É", 64, alt = 96), K("<", 60, alt = 62, top = ">")),
        listOf(K("LOCK", LOCK, 1.15f, "UPPER", tint = 1)) + chars("QWERTYUIOP") + listOf(K("Å", 93), K("Ü", 94), K("RETURN", 13, 1.55f, tint = 1)),
        listOf(K("CTRL", CTRL, 1.05f, tint = 1)) + chars("ASDFGHJKL") + listOf(K("Ö", 92), K("Ä", 91), K("'", 39, alt = 42, top = "*"), K("←", 8, tint = 1)),
        listOf(K("SHIFT", SHIFT, 1.6f, tint = 1)) + chars("ZXCVBNM") + listOf(K(",", 44, alt = 59, top = ";"), K(".", 46, alt = 58, top = ":"), K("-", 45, alt = 95, top = "_"), K("SHIFT", SHIFT, 1.6f, tint = 1), K("→", 9, tint = 1)),
        listOf(K("", 32, 8.4f)),
    )
    // PCW: line * 8 + bit of the sixteen bytes of memory the keyboard is
    private fun pcw(): List<List<K>> {
        fun k(l: String, code: Int, top: String = "", u: Float = 1f, tint: Int = 0) = K(l, code, u, top, tint = tint)
        return listOf(
            listOf(k("f1 f2", 2, u = 1.25f, tint = 2), k("f3 f4", 0, u = 1.25f, tint = 2), k("f5 f6", 72, u = 1.25f, tint = 2), k("f7 f8", 76, u = 1.25f, tint = 2), k("PTR", 9, u = 1.2f, tint = 2), k("EXIT", 8, u = 1.2f, tint = 2),
                k("CUT", 10, u = 1.2f, tint = 2), k("COPY", 11, u = 1.2f, tint = 2), k("PASTE", 3, u = 1.25f, tint = 2), k("CAN", 74, u = 1.2f, tint = 2), k("EXTRA", 73, u = 1.35f, tint = 2), k("DEL →", 16, u = 1.4f, tint = 2)),
            listOf(k("STOP", 66, u = 1.1f, tint = 2), k("1", 64, "!"), k("2", 65, "\""), k("3", 57, "£"), k("4", 56, "$"), k("5", 49, "%"), k("6", 48, "'"), k("7", 41, "&"), k("8", 40, "*"), k("9", 33, "("), k("0", 32, ")"), k("-", 25, "_"), k("=", 24, "+"),
                k("← DEL", 79, u = 1.9f, tint = 2)),
            listOf(k("TAB", 68, u = 1.5f, tint = 2), k("Q", 67), k("W", 59), k("E", 58), k("R", 50), k("T", 51), k("Y", 43), k("U", 42), k("I", 35), k("O", 34), k("P", 27), k("[", 26, "{"), k("]", 17, "}"), k("RETURN", 18, u = 1.5f, tint = 2)),
            listOf(k("LOCK", 70, u = 1.7f, tint = 2), k("A", 69), k("S", 60), k("D", 61), k("F", 53), k("G", 52), k("H", 44), k("J", 45), k("K", 37), k("L", 36), k(";", 29, ":"), k("§", 28, "<"), k("#", 19, ">"), k("ENTER", 77, u = 1.3f, tint = 2)),
            listOf(k("SHIFT", 21, u = 2.1f, tint = 2), k("Z", 71), k("X", 63), k("C", 62), k("V", 55), k("B", 54), k("N", 46), k("M", 38), k(",", 39), k(".", 31), k("/", 30, "?"), k("½", 22, "@"), k("SHIFT", 21, u = 1.9f, tint = 2)),
            listOf(k("ALT", 87, u = 1.4f, tint = 2), k("[+]", 23, tint = 2), k("", 47, u = 6.2f), k("[-]", 75, tint = 2), k("←", 15, tint = 2), k("↓", 78, tint = 2), k("↑", 14, tint = 2), k("→", 6, tint = 2), k("0", 1, u = 1.4f, tint = 2)),
        )
    }

    // CPC: row * 8 + bit of the keyboard matrix; its number pad (the f keys) is a row of its own at the top
    private fun cpc(): List<List<K>> {
        fun k(l: String, code: Int, top: String = "", u: Float = 1f, tint: Int = 0) = K(l, code, u, top, tint = if (this == CPC464) tint else 0)
        return listOf(
            listOf(15, 13, 14, 5, 20, 12, 4, 10, 11, 3).mapIndexed { i, c -> k("f$i", c, u = 1.2f) } + listOf(k("f.", 7, u = 1.2f), k("ENTER", 6, u = 1.8f, tint = 5)),
            listOf(k("ESC", 66, tint = 3), k("1", 64, "!"), k("2", 65, "\""), k("3", 57, "#"), k("4", 56, "$"), k("5", 49, "%"), k("6", 48, "&"), k("7", 41, "'"), k("8", 40, "("), k("9", 33, ")"), k("0", 32, "_"), k("-", 25, "="), k("^", 24, "£"),
                k("CLR", 16), k("DEL", 79, tint = 4)),
            listOf(k("TAB", 68, u = 1.4f, tint = 4), k("Q", 67), k("W", 59), k("E", 58), k("R", 50), k("T", 51), k("Y", 43), k("U", 42), k("I", 35), k("O", 34), k("P", 27), k("@", 26, "|"), k("[", 17, "{"), k("RETURN", 18, u = 1.6f, tint = 5)),
            listOf(k("CAPS", 70, u = 1.7f, tint = 4), k("A", 69), k("S", 60), k("D", 61), k("F", 53), k("G", 52), k("H", 44), k("J", 45), k("K", 37), k("L", 36), k(":", 29, "*"), k(";", 28, "+"), k("]", 19, "}"), k("RETURN", 18, u = 1.3f, tint = 5)),
            listOf(k("SHIFT", 21, u = 2.1f, tint = 4), k("Z", 71), k("X", 63), k("C", 62), k("V", 55), k("B", 54), k("N", 46), k("M", 38), k(",", 39, "<"), k(".", 31, ">"), k("/", 30, "?"), k("\\", 22, "`"), k("SHIFT", 21, u = 1.9f, tint = 4)),
            listOf(k("CTRL", 23, u = 1.6f, tint = 4), k("COPY", 9, u = 1.4f, tint = 4), k("", 47, u = 6.4f), k("ENTER", 6, u = 1.6f, tint = 5), k("←", 8), k("↑", 0), k("↓", 2), k("→", 1)),
        )
    }

    // Apple IIGS: the codes of the Apple Desktop Bus
    private fun iigs(): List<List<K>> {
        fun k(l: String, code: Int, top: String = "", u: Float = 1f, tint: Int = 0) = K(l, code, u, top, tint = tint)
        return listOf(
            listOf(k("`", 50, "~")) + "1234567890".mapIndexed { i, ch -> k("$ch", intArrayOf(18, 19, 20, 21, 23, 22, 26, 28, 25, 29)[i], "!@#$%^&*()"[i].toString()) } + listOf(k("-", 27, "_"), k("=", 24, "+"), k("DELETE", 51, u = 1.5f)),
            listOf(k("TAB", 48, u = 1.5f), k("Q", 12), k("W", 13), k("E", 14), k("R", 15), k("T", 17), k("Y", 16), k("U", 32), k("I", 34), k("O", 31), k("P", 35), k("[", 33, "{"), k("]", 30, "}"), k("\\", 42, "|")),
            listOf(K("CAPS", LOCK, 1.75f), k("A", 0), k("S", 1), k("D", 2), k("F", 3), k("G", 5), k("H", 4), k("J", 38), k("K", 40), k("L", 37), k(";", 41, ":"), k("'", 39, "\""), k("RETURN", 36, u = 1.75f)),
            listOf(k("SHIFT", 56, u = 2.25f), k("Z", 6), k("X", 7), k("C", 8), k("V", 9), k("B", 11), k("N", 45), k("M", 46), k(",", 43, "<"), k(".", 47, ">"), k("/", 44, "?"), k("SHIFT", 56, u = 2.25f)),
            listOf(k("CTRL", 54, u = 1.25f), k("OPTION", 58, u = 1.25f), k("APPLE", 55, u = 1.25f), K("", 49, 5.75f), k("ESC", 53), k("←", 59), k("→", 60), k("↓", 61), k("↑", 62)),
        )
    }

    // the three that follow: line * 8 + bit of the matrix, as their cores have it
    private fun k(l: String, code: Int, top: String = "", u: Float = 1f, tint: Int = 0) = K(l, code, u, top, tint = tint)
    private fun run(s: String, codes: IntArray, tops: String = "") = s.mapIndexed { i, ch -> k("$ch", codes[i], tops.getOrNull(i)?.takeIf { it != ' ' }?.toString() ?: "") }
    private fun lynx() = listOf(
        listOf(k("ESC", 6, tint = 1)) + run("1234567890-@", intArrayOf(0, 16, 8, 9, 24, 32, 40, 41, 48, 56, 64, 65), "!\"#$%&'() =\\") + listOf(k("BREAK", 6, u = 1.3f, tint = 1)),
        listOf(k("CTRL", 22, u = 1.4f, tint = 1)) + run("QWERTYUIOP[]", intArrayOf(17, 18, 10, 25, 26, 33, 42, 49, 50, 57, 66, 73)) + listOf(k("DELETE", 72, tint = 1)),
        listOf(k("↓", 5, tint = 1), k("↑", 4, tint = 1)) + run("ASDFGHJKL;:", intArrayOf(21, 20, 12, 29, 28, 34, 45, 53, 58, 61, 69), "         +*") + listOf(k("←", 74, tint = 1), k("→", 77, tint = 1)),
        listOf(k("LOCK", 7, u = 1.3f, tint = 1), k("SHIFT", 7, u = 1.4f, tint = 1)) + run("ZXCVBNM,./", intArrayOf(19, 11, 13, 27, 37, 36, 43, 51, 59, 67), "       <>?") + listOf(k("SHIFT", 7, u = 1.4f, tint = 1), k("RETURN", 75, u = 1.5f, tint = 1)),
        listOf(k("", 35, u = 8f)),
    )
    private fun atom() = listOf(
        listOf(k("ESC", 5)) + run("1234567890-:↑", intArrayOf(17, 9, 1, 74, 66, 58, 50, 42, 34, 25, 2, 26, 40), "!\"#$%&'() =*") + listOf(k("BREAK", 96)),
        listOf(k("↔", 24), k("COPY", 41)) + run("QWERTYUIOP@\\", intArrayOf(4, 37, 19, 77, 61, 21, 53, 68, 20, 12, 59, 56)) + listOf(k("DELETE", 33)),
        listOf(k("↕", 16), k("CTRL", 86)) + run("ASDFGHJKL;[]", intArrayOf(51, 69, 27, 11, 3, 76, 60, 52, 44, 18, 64, 48), "         +") + listOf(k("RETURN", 49)),
        listOf(k("LOCK", 32), k("SHIFT", 87)) + run("ZXCVBNM,./", intArrayOf(13, 29, 35, 45, 43, 28, 36, 10, 75, 67), "       <>?") + listOf(k("SHIFT", 87), k("REPT", 94)),
        listOf(k("", 72, u = 8f)),
    )
    private fun rx78() = listOf(
        run("1234567890-", IntArray(11) { if (it < 9) 9 + it else if (it == 9) 8 else 21 }, "!\"#$%&'() =") + listOf(k("↕", 54), k("↔", 55), k("HOME", 61, tint = 1), k("DEL", 63, tint = 1)),
        listOf(k("STOP", 67, u = 1.5f, tint = 3)) + run("QWERTYUIOP@[", intArrayOf(41, 47, 29, 42, 44, 49, 45, 33, 39, 40, 24, 51), "          `{") + listOf(k("RETURN", 69, u = 1.9f, tint = 1)),
        listOf(k("CTRL", 72, u = 1.7f, tint = 1)) + run("ASDFGHJKL;:]", intArrayOf(25, 43, 28, 30, 31, 32, 34, 35, 36, 19, 18, 53), "         +*}") + listOf(k("LOCK", 71, u = 1.7f, tint = 1)),
        listOf(k("SHIFT", 74, u = 2.2f, tint = 1)) + run("ZXCVBNM,./\\", intArrayOf(50, 48, 27, 46, 26, 38, 37, 20, 22, 23, 52), "       <>?|") + listOf(k("SHIFT", 74, u = 2.2f, tint = 1)),
        listOf(k("", 56, u = 7f), k("←", 60, tint = 1), k("↑", 58, tint = 1), k("↓", 57, tint = 1), k("→", 59, tint = 1)),
    )
    // the Atari ST: the numbers its keyboard gives the keys, in the British order
    private fun atariSt() = listOf(
        (1..10).map { k("F$it", 58 + it, u = 1.2f, tint = 1) } + listOf(k("HELP", 98, u = 1.15f), k("UNDO", 97, u = 1.15f)),
        listOf(k("ESC", 1)) + run("1234567890-=`", IntArray(13) { if (it < 12) it + 2 else 41 }, "!\"£$%^&*()_+¯") + listOf(k("← BACK", 14, u = 1.5f)),
        listOf(k("TAB", 15, u = 1.5f)) + run("QWERTYUIOP[]", IntArray(12) { 16 + it }, "          {}") + listOf(k("RETURN", 28, u = 1f), k("DEL", 83)),
        listOf(k("CTRL", 29, u = 1.8f)) + run("ASDFGHJKL;'#", IntArray(12) { if (it < 11) 30 + it else 43 }, "         :@~") + listOf(k("RETURN", 28, u = 1.7f)),
        listOf(k("SHIFT", 42, u = 1.3f)) + run("\\ZXCVBNM,./", IntArray(11) { if (it == 0) 96 else 43 + it }, "|       <>?") + listOf(k("SHIFT", 54, u = 1.2f), k("↑", 72), k("HOME", 71)),
        listOf(k("ALT", 56, u = 1.4f), k("", 57, u = 6.4f), k("CAPS", 58, u = 1.2f), k("INS", 82), k("←", 75), k("↓", 80), k("→", 77)),
    )

    // the numbers of a row: what each of these lines and bits is, in their cores' headers
    private fun cgenie(): List<List<K>> {
        fun az(s: String) = run(s, IntArray(s.length) { s[it] - 'A' + 1 })
        fun t(l: String, code: Int, u: Float = 1f) = k(l, code, u = u)
        return listOf(
            listOf(t("RST", 64)) + run("1234567890:-", intArrayOf(33, 34, 35, 36, 37, 38, 39, 40, 41, 32, 42, 45), "!\"#$%&'() *=") + listOf(t("CLEAR", 49), t("BREAK", 50), t("F1", 28)),
            listOf(t("CTRL", 60, 1.2f), t("↑", 51)) + az("QWERTYUIOP") + listOf(k("@", 0), t("←", 53), t("→", 54), t("F2", 29)),
            listOf(t("RPT", 59, 1.5f), t("↓", 52)) + az("ASDFGHJKL") + listOf(k(";", 43, "+"), t("RETURN", 48, 2.5f), t("F3", 30)),
            listOf(t("SHIFT", 56, 2.4f)) + az("ZXCVBNM") + listOf(k(",", 44, "<"), k(".", 46, ">"), k("/", 47, "?"), t("SHIFT", 56, 2.6f), t("F4", 31)),
            listOf(t("MODSEL", 57, 1.5f), t("", 55, 8f)),
        )
    }
    private fun c16(): List<List<K>> {
        val digits = run("1234567890", intArrayOf(56, 59, 8, 11, 16, 19, 24, 27, 32, 35), "!\"#$%&'()^")
        val q = run("QWERTYUIOP@", intArrayOf(62, 9, 14, 17, 22, 25, 30, 33, 38, 41, 7)); val a = run("ASDFGHJKL:;", intArrayOf(10, 13, 18, 21, 26, 29, 34, 37, 42, 45, 50), "         []"); val z = run("ZXCVBNM,./", intArrayOf(12, 23, 20, 31, 28, 39, 36, 47, 44, 55), "       <>?")
        val edge = listOf(k("C=", 61), k("SHIFT", 15, u = 1.4f))
        return if (this == C16) listOf(
            listOf(k("ESC", 52)) + digits + listOf(k("←", 48), k("→", 51), k("↑", 43), k("↓", 40), k("DEL", 0, "INST"), k("F1", 4, tint = 1)),
            listOf(k("CTRL", 58, u = 1.4f)) + q + listOf(k("+", 54), k("-", 46), k("HOME", 57, "CLEAR"), k("F2", 5, tint = 1)),
            listOf(k("STOP", 63, "RUN"), K("LOCK", LOCK, 1f, "SHIFT")) + a + listOf(k("*", 49), k("RETURN", 1, u = 1.3f), k("F3", 6, tint = 1)),
            edge + z + listOf(k("SHIFT", 15, u = 1.4f), k("£", 2), k("=", 53), k("HELP", 3, tint = 1)),
            listOf(k("", 60, u = 9f)),
        ) else listOf(
            listOf(k("F1", 4, u = 2f, tint = 1), k("F2", 5, u = 2f, tint = 1), k("F3", 6, u = 2f, tint = 1), k("HELP", 3, u = 2f, tint = 1)),
            listOf(k("ESC", 52)) + digits + listOf(k("+", 54), k("-", 46), k("=", 53), k("HOME", 57, "CLEAR"), k("DEL", 0, "INST")),
            listOf(k("CTRL", 58, u = 1.5f)) + q + listOf(k("£", 2), k("*", 49), k("CTRL", 58, u = 1.5f)),
            listOf(k("STOP", 63, "RUN"), K("LOCK", LOCK, 1f, "SHIFT")) + a + listOf(k("RETURN", 1, u = 1.8f), k("↑", 43, u = 1.1f, tint = 2)),
            edge + z + listOf(k("SHIFT", 15, u = 1.4f), k("←", 48, tint = 2), k("↓", 40, tint = 2), k("→", 51, tint = 2)),
            listOf(k("", 60, u = 8f)),
        )
    }
    private fun pet(): List<List<K>> {
        val top = run("!\"#$%'&\\()", intArrayOf(0, 8, 1, 9, 2, 10, 3, 11, 4, 12)); val q = run("QWERTYUIOP^", intArrayOf(16, 24, 17, 25, 18, 26, 19, 27, 20, 28, 21)); val a = run("ASDFGHJKL:", intArrayOf(32, 40, 33, 41, 34, 42, 35, 43, 36, 44)); val z = run("ZXCVBNM,;?", intArrayOf(48, 56, 49, 57, 50, 58, 51, 59, 52, 60))
        fun n(s: String, c: IntArray) = s.mapIndexed { i, ch -> k("$ch", c[i], tint = if (ch.isDigit()) 0 else 2) }
        val edit = listOf(k("HOME", 6, "CLR", tint = 3), k("↓", 14, "↑", tint = 4), k("→", 7, "←", tint = 4), k("DEL", 15, "INST", tint = 3))
        val p7 = n("789/", intArrayOf(22, 30, 23, 31)); val p4 = n("456*", intArrayOf(38, 46, 39, 47)); val p1 = n("123+", intArrayOf(54, 62, 55, 63)); val p0 = n("0.-=", intArrayOf(70, 78, 71, 79))
        return if (this == PET2001) listOf(
            top + k("←", 5) + listOf(gap(0.4f)) + edit, q + listOf(gap(0.4f)) + p7, a + listOf(k("RETURN", 53, tint = 3), gap(0.4f)) + p4, z + listOf(k("RETURN", 53, tint = 3), gap(0.4f)) + p1,
            listOf(k("SHIFT", 64, tint = 4), k("RVS", 72, tint = 4), k("@", 65), k("[", 73), k("]", 66), k("SPACE", 74, tint = 3), k("<", 75), k(">", 68), k("STOP", 76, "RUN", tint = 3), k("SHIFT", 69, tint = 4), gap(1.4f)) + p0,
        ) else listOf(
            listOf(k("@", 65)) + top + listOf(k("←", 5), k("[", 73), k("]", 66), gap(0.4f)) + edit,
            listOf(k("RVS", 72, u = 1.5f)) + q + listOf(k("<", 75), k(">", 68, u = 0.5f + 0.0f), gap(0.4f)) + p7,
            listOf(K("LOCK", LOCK, 1.7f)) + a + listOf(k("STOP", 76, "RUN", u = 1f), k("RETURN", 53, u = 1.3f), gap(0.4f)) + p4,
            listOf(k("SHIFT", 64, u = 2.2f)) + z + listOf(k("SHIFT", 69, u = 1.8f), gap(0.4f)) + p1,
            listOf(k("", 74, u = 7f), gap(3.9f)) + p0,
        )
    }
    private fun cbm() = listOf(
        listOf(k("←", 72)) + run("1234567890:-", intArrayOf(8, 0, 73, 9, 1, 74, 10, 2, 75, 11, 77, 3), "!\"#$%&'() *=") + listOf(k("^", 13), k("→", 5, "←"), k("STOP", 76, "RUN"), gap(0.4f)) + run("789", intArrayOf(12, 4, 15)),
        listOf(k("TAB", 32, u = 1.5f)) + run("QWERTYUIOP[\\", intArrayOf(40, 33, 41, 34, 42, 35, 43, 37, 45, 38, 46, 36)) + listOf(k("↓", 44, "↑"), k("DEL", 39, "INST", u = 1.8f), gap(0.4f)) + run("456", intArrayOf(47, 23, 31)),
        listOf(k("ESC", 16), K("LOCK", LOCK, 1f, "SHIFT")) + run("ASDFGHJKL;@]", intArrayOf(24, 17, 25, 18, 26, 19, 27, 21, 29, 22, 30, 20), "         +") + listOf(k("RETURN", 28, u = 2.2f), gap(0.4f)) + run("123", intArrayOf(71, 63, 55)),
        listOf(k("RVS", 64, "OFF"), k("SHIFT", 48, u = 1.5f)) + run("ZXCVBNM,./", intArrayOf(56, 65, 49, 57, 50, 58, 67, 59, 51, 70), "       <>?") + listOf(k("SHIFT", 54, u = 1.4f), k("RPT", 62, "REPEAT"), k("HOME", 68, "CLEAR", u = 1.4f), gap(0.4f), k("0", 60, u = 2f), k(".", 52)),
        listOf(k("", 66, u = 9f)),
    )
    private fun compucolor(): List<List<K>> {
        // the colours on the letters that choose them
        fun c(s: String, codes: IntArray, tops: String = "") = run(s, codes, tops).map { q -> val i = "PQRSTUVW".indexOf(q.label); if (i >= 0) k(q.label, q.code, tint = 10 + i) else q }
        return listOf(
            (0..15).map { k("F$it", 123 - 8 * it, tint = 1) },
            listOf(k("AUTO", 84, tint = 1), k("ESC", 37)) + run("1234567890:-", intArrayOf(112, 104, 96, 88, 80, 72, 64, 56, 48, 120, 40, 16), "!\"#$%&'() *=") + listOf(k("BREAK", 124), k("RESET", 128, tint = 3)),
            listOf(k("TAB", 52, u = 1.5f)) + c("QWERTYUIOP@[]", intArrayOf(114, 66, 81, 106, 90, 50, 82, 49, 1, 122, 121, 34, 18)) + listOf(k("ERASE", 28, u = 1.5f)),
            listOf(k("CTRL", 132, u = 1.7f)) + c("ASDFGHJKL;\\", intArrayOf(113, 98, 89, 73, 65, 57, 41, 33, 25, 32, 26), "         +") + listOf(k("RETURN", 20, u = 2.3f, tint = 10), k("LOAD", 93)),
            listOf(k("SHIFT", 133, u = 2.2f)) + c("ZXCVBNM,./", intArrayOf(42, 58, 97, 74, 105, 9, 17, 24, 8, 0), "       <>?") + listOf(k("SHIFT", 133, u = 1.8f), k("SAVE", 101), k("HOME", 60)),
            listOf(k("CAPS", 135, u = 1.5f), k("", 126, u = 8f), k("RPT", 134), gap(0.5f), k("←", 45), k("↓", 44), k("↑", 29), k("→", 53)),
        )
    }
    private fun vip() = listOf("123C", "456D", "789E", "A0BF").map { r -> r.map { k("$it", it.digitToInt(16)) } }
    private fun creativision() = listOf(
        run("123456", intArrayOf(19, 101, 110, 93, 94, 102), "!\"#$%&").map { k(it.label, it.code, it.top, tint = 1) } + gap(0.4f) + run("7890:", intArrayOf(202, 206, 205, 204, 203), "'()@*").map { k(it.label, it.code, it.top, tint = 1) } + listOf(k("-", 255, "=", tint = 1), gap(0.3f), k("RESET", 112, u = 1.5f, tint = 3)),
        listOf(k("CTRL", 63, tint = 1)) + run("QWERT", intArrayOf(92, 83, 84, 85, 86)) + gap(0.4f) + run("YUIOP", intArrayOf(194, 193, 198, 197, 196)) + listOf(k("RETURN", 195, tint = 1)),
        listOf(k("←", 67, tint = 1)) + run("ASDFG", intArrayOf(68, 69, 70, 65, 66)) + gap(0.4f) + run("HJKL", intArrayOf(214, 213, 212, 211)) + listOf(k(";", 220, "+", tint = 1), k("→", 191, tint = 1)),
        listOf(k("SHIFT", 127, tint = 1)) + run("ZXCVB", intArrayOf(75, 76, 77, 78, 74)) + gap(0.4f) + run("NM", intArrayOf(230, 222)) + run(",./", intArrayOf(221, 238, 229), "<>?").map { k(it.label, it.code, it.top, tint = 1) } + listOf(k("SPACE", 147, tint = 1)),
    )
    private fun dai() = listOf(
        listOf(k("↑", 6, tint = 2)) + run("1234567890:-", intArrayOf(8, 16, 24, 32, 40, 48, 56, 1, 9, 0, 17, 41), "!\"#$%&'() *=") + listOf(k("TAB", 38), k("BREAK", 54)),
        listOf(k("←", 22, tint = 2), k("→", 30, tint = 2)) + run("QWERTYUIOP^", intArrayOf(12, 60, 42, 20, 36, 13, 44, 11, 59, 4, 37)) + listOf(k("RETURN", 2, u = 2.2f)),
        listOf(k("↓", 14, tint = 2), k("CTRL", 46)) + run("ASDFGHJKL;[", intArrayOf(10, 28, 34, 50, 58, 3, 19, 27, 35, 25, 29), "         +]") + listOf(k("DEL", 61, "CHAR"), k("RPT", 53, "REPEAT")),
        listOf(k("SHIFT", 62, u = 2.4f)) + run("ZXCVBNM,./", intArrayOf(21, 5, 26, 52, 18, 51, 43, 33, 49, 57), "       <>?") + listOf(k("SHIFT", 62, u = 2.4f)),
        listOf(k("", 45, u = 8.5f)),
    )
    private fun enterprise() = listOf(
        intArrayOf(39, 38, 34, 32, 36, 35, 37, 33).mapIndexed { i, c -> k("F${i + 1}", c, u = 1.6f, tint = 2) } + listOf(k("HOLD", 60, u = 1.1f, tint = 1), k("STOP", 56, u = 1.5f, tint = 3)),
        listOf(k("ESC", 31, tint = 1)) + run("1234567890-^", intArrayOf(25, 30, 29, 27, 28, 26, 24, 40, 42, 44, 43, 45), "!\"£$%&'()_=~") + listOf(k("ERASE", 46, u = 1.3f, tint = 1), k("DEL", 65, tint = 1), k("INS", 71, tint = 1)),
        listOf(k("TAB", 23, u = 1.5f, tint = 1)) + run("QWERTYUIOP@[", intArrayOf(17, 22, 21, 19, 20, 18, 16, 72, 74, 76, 75, 77)) + listOf(k("ENTER", 62, u = 1.3f, tint = 1)),
        listOf(k("CTRL", 15, tint = 1), k("LOCK", 9, tint = 1)) + run("ASDFGHJKL;:]", intArrayOf(14, 13, 11, 12, 10, 8, 48, 50, 52, 51, 53, 54), "         +*") + listOf(k("ENTER", 62, tint = 1)),
        listOf(k("SHIFT", 7, u = 1.5f, tint = 1)) + run("\\ZXCVBNM,./", intArrayOf(1, 6, 5, 3, 4, 2, 0, 64, 66, 68, 67), "|       <>?") + listOf(k("SHIFT", 69, u = 1.4f, tint = 1), k("ALT", 63, tint = 1)),
        listOf(k("", 70, u = 8.5f)),
    )
    // from here on the codes are MAME's rows * 8 + bit
    private fun dragon() = listOf(
        run("1234567890:-", intArrayOf(1, 2, 3, 4, 5, 6, 7, 8, 9, 0, 10, 13), "!\"#$%&'() *=") + listOf(k("BREAK", 50, u = 1.5f)),
        listOf(k("↑", 43, tint = 1)) + run("QWERTYUIOP@", intArrayOf(33, 39, 21, 34, 36, 41, 37, 25, 31, 32, 16)) + listOf(k("←", 45, tint = 1), k("→", 46, tint = 1)),
        listOf(k("↓", 44, tint = 1)) + run("ASDFGHJKL;", intArrayOf(17, 35, 20, 22, 23, 24, 26, 27, 28, 11), "         +") + listOf(k("ENTER", 48, u = 1.6f), k("CLEAR", 49, u = 1.2f)),
        listOf(k("SHIFT", 55, u = 1.9f)) + run("ZXCVBNM,./", intArrayOf(42, 40, 19, 38, 18, 30, 29, 12, 14, 15), "       <>?") + listOf(k("SHIFT", 55, u = 1.9f)),
        listOf(k("", 47, u = 8.5f)),
    )
    private fun sorcerer(): List<List<K>> {
        fun n(s: String, vararg c: Int) = s.mapIndexed { i, ch -> k("$ch", c[i]) }
        return listOf(
            listOf(k("ESC", 12, "SEL")) + run("1234567890:-^", intArrayOf(20, 28, 36, 35, 44, 52, 60, 68, 67, 76, 84, 92, 91), "!\"#$%&'() *=~") + listOf(k("RESET", 128, tint = 1), k("RESET", 128, tint = 1), gap(0.8f)) + n("-789", 99, 108, 107, 116),
            listOf(k("SKIP", 11, "TAB", u = 1.5f)) + run("QWERTYUIOP[]", intArrayOf(19, 27, 34, 33, 43, 51, 59, 57, 66, 75, 83, 82), "          {}") + listOf(k("FEED", 90, "LINE"), k("RETURN", 89, u = 1.5f), gap(0.8f)) + n("/456", 98, 106, 114, 115),
            listOf(k("GRAPHIC", 1, tint = 1), k("LOCK", 3, "SHIFT")) + run("ASDFGHJKL;@\\", intArrayOf(18, 26, 25, 32, 42, 50, 58, 56, 65, 74, 81, 80), "         +`|") + listOf(k("_", 88, "RUB"), k("CLEAR", 8, tint = 1), gap(1.3f)) + n("*123", 97, 105, 113, 124),
            listOf(k("CTRL", 2), k("SHIFT", 4, u = 1.4f)) + run("ZXCVBNM,./", intArrayOf(17, 16, 24, 41, 40, 49, 48, 64, 73, 72), "       <>?") + listOf(k("SHIFT", 4, u = 1.4f), k("REPEAT", 9), k("STOP", 0, "RUN", tint = 1), gap(1.15f)) + n("+0.=", 96, 104, 112, 123),
            listOf(k("", 10, u = 8.8f)),
        )
    }
    private fun fm7(): List<List<K>> {
        fun g(l: String, code: Int, u: Float = 1f, top: String = "") = k(l, code, top, u = u, tint = 1)
        fun n(s: String, from: Int) = s.mapIndexed { i, ch -> k("$ch", from + i) }
        return listOf(
            (1..10).map { g("PF$it", 82 + it, 1.3f) } + listOf(gap(1.4f), g("INS", 72), g("DEL", 75), g("↑", 77), g("HOME", 78), g("BREAK", 82)),
            listOf(g("ESC", 1)) + run("1234567890-^¥", IntArray(13) { 2 + it }, "!\"#$%&'()  =~|").mapIndexed { i, q -> if (i == 10) k("-", 12, "=") else if (i == 11) k("^", 13, "~") else if (i == 12) k("¥", 14, "|") else q } + listOf(g("BS", 15), gap(0.4f), g("CLS", 74), g("RESET", 128), g("←", 79), g("↓", 80), g("→", 81)),
            listOf(g("TAB", 16, 1.5f)) + run("QWERTYUIOP@[", IntArray(12) { 17 + it }, "          `{") + listOf(g("RETURN", 29, 1.5f), gap(0.4f)) + n("789", 58) + g("*", 54) + g("/", 55),
            listOf(g("CTRL", 96, 1.7f)) + run("ASDFGHJKL;:]", IntArray(12) { 30 + it }, "         +*}") + listOf(g("RETURN", 29, 1.3f), gap(0.4f)) + n("456", 62) + g("+", 56) + g("-", 57),
            listOf(g("SHIFT", 97, 2.1f)) + run("ZXCVBNM,./\"", IntArray(11) { 42 + it }, "       <>?_") + listOf(g("SHIFT", 97, 1.9f), gap(0.4f)) + n("123", 66) + g("=", 61) + g("RET", 69),
            listOf(g("CAP", 99, 1.2f), g("GRAPH", 100, 1.4f), g("", 53, 7.2f), g("カナ", 101, 1.4f, "KANA"), gap(2.6f), k("0", 70, u = 2f), g(".", 71), g(",", 65)),
        )
    }
    private fun galaksija() = listOf(
        run("1234567890;=", intArrayOf(33, 34, 35, 36, 37, 38, 39, 40, 41, 32, 42, 45), "!\"#$%&'()_+-") + listOf(k("BRK", 49, tint = 2)),
        listOf(k("↑", 27, tint = 2)) + run("QWERTYUIOP", intArrayOf(17, 23, 5, 18, 20, 25, 21, 9, 15, 16)) + listOf(k("←", 29, tint = 2), k("→", 30, tint = 2), k("DEL", 51, tint = 1)),
        listOf(k("↓", 28, tint = 2)) + run("ASDFGHJKL:", intArrayOf(1, 19, 4, 6, 7, 8, 10, 11, 12, 43), "         *") + listOf(k("LIST", 52, tint = 1), k("ENTER", 48, u = 1.9f, tint = 1)),
        listOf(k("SHIFT", 53, u = 1.2f, tint = 1)) + run("ZXCVBNM,./", intArrayOf(26, 24, 3, 22, 2, 14, 13, 44, 46, 47), "       <>?") + listOf(k("SHIFT", 53, u = 1.2f, tint = 1), k("REPT", 50, tint = 1)),
        listOf(k("", 31, u = 7.4f)),
    )
    private fun jupiterAce() = listOf(
        run("1234567890", intArrayOf(24, 25, 26, 27, 28, 36, 35, 34, 33, 32), "!@#$%&'()_"),
        run("QWERTYUIOP", intArrayOf(16, 17, 18, 19, 20, 44, 43, 42, 41, 40), "   <>[]©;\""),
        run("ASDFGHJKL", intArrayOf(8, 9, 10, 11, 12, 52, 51, 50, 49), "~|\\{}^-+=") + listOf(k("ENTER", 48, u = 1.1f)),
        listOf(k("SHIFT", 0, u = 1.1f)) + run("ZXCVBNM", intArrayOf(2, 3, 4, 60, 59, 58, 57), ":£?/*,.") + listOf(k("SYMBOL", 1, "SHIFT", u = 1f), k("SPACE", 56, "BREAK", u = 1.5f)),
    )
    /** French keys: AZERTY, and four orange ones in a column of their own */
    private fun exl100() = listOf(
        listOf(k("ESC", 12)) + run("1234567890", intArrayOf(20, 28, 29, 52, 60, 21, 53, 22, 30, 23), "&é\"'(\$è!çà") + listOf(k("#", 31, ")"), k("_", 7, "-"), gap(0.95f), k("FCT", 15, tint = 1)),
        listOf(k("TAB", 16)) + run("AZERTYUIOP", intArrayOf(24, 0, 5, 13, 36, 44, 41, 57, 33, 49)) + listOf(k("~", 51, "^"), k("*", 54, "\\"), k(">", 43, "]"), gap(0.3f), k("⌫", 25, tint = 1)),
        listOf(k("CTL", 8)) + run("QSDFGHJKLM", intArrayOf(56, 40, 47, 55, 39, 34, 50, 42, 58, 37)) + listOf(k("%", 61, "@"), k("ENTER", 59, u = 1.5f), gap(0.3f), k("↖", 17, tint = 1)),
        listOf(k("SHIFT", 32, u = 1.2f)) + run("WXCVBN", intArrayOf(48, 10, 26, 18, 46, 38)) + listOf(k("?", 14, ","), k(".", 27, ";"), k("/", 11, ":"), k("+", 19, "="), k("<", 35, "["), gap(1.1f), k("LOCK", 9, tint = 1)),
        listOf(k("←", 4), k("→", 2), k("", 6, u = 7f), gap(0.3f), k("↓", 3), k("↑", 1)),
    )
    private fun interact() = listOf(
        run("1234567890-+", intArrayOf(9, 8, 23, 22, 21, 20, 19, 18, 17, 10, 13, 15), ">\"'$%!:()<_^") + listOf(k("←", 4, tint = 1)),
        listOf(k("TAB", 3, u = 1.3f, tint = 1)) + run("QWERTYUIOP=*", intArrayOf(41, 51, 37, 40, 54, 49, 53, 33, 43, 42, 29, 0)),
        listOf(k("CTRL", 6, u = 1.5f, tint = 1)) + run("ASDFGHJKL;", intArrayOf(25, 55, 38, 36, 35, 34, 32, 47, 46, 31)) + listOf(k("RETURN", 2, u = 1.9f, tint = 3)),
        listOf(k("SHIFT", 7, u = 1.7f, tint = 1)) + run("ZXCVBNM,./?", intArrayOf(48, 50, 39, 52, 24, 44, 45, 14, 12, 11, 27), "       #&@") + listOf(k("SHIFT", 7, u = 1.3f, tint = 1)),
        listOf(k("CAPS", 5, u = 1.5f, tint = 1), gap(0.5f), k("", 1, u = 7.5f)),
    )
    /** rubber keys; SHIFT's signs are on them, the words of BASIC (CTRL) come from the computer's book */
    private fun laser200() = listOf(
        run("1234567890-", intArrayOf(28, 25, 27, 29, 24, 40, 45, 43, 41, 44, 42), "!\"#$%&'()@="),
        run("QWERTYUIOP", intArrayOf(4, 1, 3, 5, 0, 48, 53, 51, 49, 52), "        []") + listOf(k("RETURN", 50, u = 1.5f, tint = 1)),
        listOf(k("CTRL", 10, u = 1f, tint = 1)) + run("ASDFGHJKL;:", intArrayOf(12, 9, 11, 13, 8, 56, 61, 59, 57, 60, 58), "       /?+*"),
        listOf(k("SHIFT", 18, u = 1f, tint = 1)) + run("ZXCVBNM,.", intArrayOf(20, 17, 19, 21, 16, 32, 37, 35, 33), "     ^\\<>") + listOf(k("SPACE", 36, u = 1.7f)),
    )
    private fun hpMain(shiftRow: List<K>): List<List<K>> = listOf(
        run("1234567890-=\\", intArrayOf(15, 14, 13, 12, 11, 10, 9, 8, 64, 65, 66, 67, 68), "!@#$%^&*()_+|") + listOf(k("BACK", 69, "SPACE", u = 1.2f)),
        run("QWERTYUIOP()", intArrayOf(23, 22, 21, 20, 19, 18, 17, 16, 56, 57, 58, 59), "          []"),
        listOf(k("CTRL", 82, tint = 1)) + run("ASDFGHJKL;'", intArrayOf(31, 30, 29, 28, 27, 26, 25, 24, 48, 49, 50), "         :\"") + listOf(k("END LINE", 51, u = 1.7f, tint = 1)),
        shiftRow,
    )
    private val hpShift get() = listOf(k("SHIFT", 80, u = 1.6f, tint = 1)) + run("ZXCVBNM,./", intArrayOf(38, 37, 36, 35, 34, 33, 32, 40, 41, 42), "       <>?") + listOf(k("SHIFT", 80, u = 1.1f, tint = 1), k("LOCK", 81, tint = 1))
    /** the keys on the right are in two columns: what each does with SHIFT is above it */
    private fun hp85(): List<List<K>> {
        val m = hpMain(hpShift)
        return listOf(
            listOf(k("k1", 5, "k5", u = 1.35f, tint = 2), k("k2", 4, "k6", u = 1.35f, tint = 2), k("k3", 3, "k7", u = 1.35f, tint = 2), k("k4", 2, "k8", u = 1.35f, tint = 2), k("LABEL", 6, "KEY", u = 1.2f, tint = 1), gap(0.6f),
                k("↑", 1, "HOME", tint = 1), k("↓", 0, "AUTO", tint = 1), k("←", 72, "GRAPH", tint = 1), k("→", 73, "COPY", tint = 1), k("ROLL", 76, tint = 1), k("PAPER", 79, "ADV", tint = 4), gap(0.35f), k("PAUSE", 43, "STEP", u = 1.2f, tint = 1), k("RUN", 44, u = 1.2f, tint = 3)),
            m[0] + listOf(gap(0.3f), k("INS", 74, "RPL", tint = 1), k("DEL", 75, "-CHAR", tint = 1), k("CONT", 60, "SCRATCH", tint = 1)),
            m[1] + listOf(gap(1.2f), k("-LINE", 61, "CLEAR", tint = 1), k("LOAD", 77, "REW", tint = 3), k("STORE", 78, "TEST", tint = 3)),
            m[2] + listOf(gap(0.2f), k("LIST", 52, "P LST", tint = 1), k("RESET", 70, "(", tint = 1), k("INIT", 62, ")", tint = 1)),
            m[3] + listOf(gap(0.6f), k("+", 45, tint = 1), k("−", 46, tint = 1), k("×", 47, tint = 1)),
            listOf(k("", 39, u = 8.8f), gap(3.7f), k("÷", 55, tint = 1), k("RESLT", 71, "^", tint = 1)),
        )
    }
    private fun hp86(): List<List<K>> {
        val m = hpMain(hpShift)
        return listOf(
            listOf(5, 4, 3, 2, 1, 0, 72).mapIndexed { i, c -> k("k${i + 1}", c, "k${i + 8}", u = 1.2f, tint = 2) } + listOf(k("LABEL", 6, "KEY", u = 1.2f, tint = 4), gap(0.5f),
                k("↑", 74, "HOME", tint = 1), k("↓", 75, "A/G", tint = 1), k("←", 76, "I/R", tint = 1), k("→", 77, "-CHAR", tint = 1), k("ROLL", 78, tint = 1), k("-LINE", 73, "CLEAR", tint = 1)),
            m[0] + listOf(gap(0.3f), k("PAUSE", 43, "STEP", tint = 1), k("RUN", 44, tint = 3), k("CONT", 60, "TR/NORM", tint = 1)),
            m[1] + listOf(gap(1.2f), k("LIST", 52, "P LST", tint = 1), k("RESET", 70, "(", tint = 3), k("INIT", 62, ")", tint = 1)),
            m[2] + listOf(gap(0.2f), k("+", 45, tint = 1), k("−", 46, tint = 1), k("×", 54, tint = 1)),
            m[3] + listOf(gap(0.6f), k("÷", 55, tint = 1), k("RESLT", 71, "^", tint = 1), k("E", 61, "TEST", tint = 1)),
            listOf(k("", 39, u = 8.8f)),
        )
    }
    /** SHIFT gives APL's signs, which are above the letters, the number pad beside them */
    private fun ibm5100(): List<List<K>> {
        fun n(s: String, vararg c: Int) = s.mapIndexed { i, ch -> k("$ch", c[i], tint = 2) }
        val money = if (this == IBM5110) k("$", 54, "&") else k("&", 54, "$")
        return listOf(
            run("1234567890+×", intArrayOf(53, 60, 48, 40, 44, 32, 36, 4, 0, 56, 12, 8), "¨‾<≤=≥>≠∨∧-÷") + listOf(k("ATTN", 64, u = 1.5f, tint = 1), gap(0.4f)) + n("789", 20, 17, 28) + k("/", 24, tint = 2),
            run("QWERTYUIOP←", intArrayOf(61, 49, 41, 45, 33, 37, 5, 1, 57, 13, 9), "?⍵∊⍴~↑↓⍳○⋆→") + listOf(k("HOLD", 68, u = 1.3f, tint = 1), gap(0.8f)) + listOf(k("4", 21, tint = 2), k("5", 18, tint = 2), k("6", 29, tint = 2), k("*", 25, tint = 2)),
            run("ASDFGHJKL[]", intArrayOf(62, 50, 42, 46, 34, 38, 6, 2, 58, 14, 10), "⍺⌈⌊_∇∆∘'⎕()") + listOf(k("EXECUTE", 66, u = 1.7f, tint = 1), gap(0.2f)) + listOf(k("1", 22, tint = 2), k("2", 19, tint = 2), k("3", 30, tint = 2), k("-", 26, tint = 2)),
            listOf(k("SHIFT", 72, u = 1.1f, tint = 1)) + run("ZXCVBNM,./", intArrayOf(63, 51, 43, 47, 35, 39, 7, 3, 59, 11), "⊂⊃∩∪⊥⊤|;:\\") + listOf(k("SHIFT", 72, u = 1.1f, tint = 1), k("CMD", 73, tint = 1), gap(0.7f)) + listOf(k("0", 23, u = 2f, tint = 2), k(".", 31, tint = 2), k("+", 27, tint = 2)),
            listOf(money, k("#", 71, "@"), k("=", 70), k("", 15, u = 6.5f), gap(0.5f), k("⇐", 69, tint = 1), k("⇒", 65, tint = 1), k("↑", 16, tint = 1), k("↓", 52, tint = 1)),
        )
    }
    /** SHIFT and the signs beside the letters; CTRL stops a program with C */
    private fun jr100() = listOf(
        run("1234567890-", intArrayOf(24, 25, 26, 27, 28, 32, 33, 34, 35, 36, 68), "!\"#\$%&'()^="),
        run("QWERTYUIOP", intArrayOf(16, 17, 18, 19, 20, 40, 41, 42, 43, 44), "      @\\[]"),
        listOf(k("CTRL", 0, tint = 1)) + run("ASDFGHJKL;:", intArrayOf(8, 9, 10, 11, 12, 48, 49, 50, 51, 52, 66), "       ?/+*") + listOf(k("RETURN", 67, u = 1.5f, tint = 1)),
        listOf(k("SHIFT", 1, u = 1.5f, tint = 1)) + run("ZXCVBNM,.", intArrayOf(2, 3, 4, 56, 57, 58, 59, 60, 64), "      _<>") + listOf(k("SPACE", 65, u = 2.0f)),
    )
    private fun jr200() = listOf(
        run("1234567890-^\\", intArrayOf(0, 1, 2, 3, 4, 5, 6, 7, 8, 9, 10, 11, 15), "!\"#\$%&'() =_|") + listOf(k("BREAK", 63, u = 1.2f, tint = 1)),
        listOf(k("CTRL", 59, u = 1.4f, tint = 1)) + run("QWERTYUIOP@[", intArrayOf(16, 17, 18, 19, 20, 21, 22, 23, 24, 25, 26, 27), "          `{") + listOf(k("RETURN", 28, u = 1.8f, tint = 1)),
        listOf(k("GRAPH", 60, u = 1.6f, tint = 1)) + run("ASDFGHJKL;:]", intArrayOf(29, 30, 31, 32, 33, 34, 35, 36, 37, 38, 39, 40), "         +*}") + listOf(k("DEL", 13, tint = 1), k("INS", 14, tint = 1)),
        listOf(k("SHIFT", 57, u = 2.0f, tint = 1)) + run("ZXCVBNM,./", intArrayOf(41, 42, 43, 44, 45, 46, 47, 48, 49, 50), "       <>?") + listOf(k("SHIFT", 58, u = 1.5f, tint = 1), k("RUBOUT", 12, u = 1.3f, tint = 1)),
        listOf(k("LOCK", 56, u = 1.2f, tint = 1), k("KANA", 62, u = 1.2f, tint = 1), k("", 51, u = 7.0f), k("←", 53, tint = 1), k("↑", 52, tint = 1), k("↓", 54, tint = 1), k("→", 55, tint = 1)),
    )
    /** its number pad has the cursor keys on it, and beside that are the eight function keys */
    private fun mtx512() = listOf(
        listOf(k("ESC", 8, tint = 1)) + run("1234567890-^\\", intArrayOf(0, 9, 1, 10, 2, 11, 3, 12, 4, 13, 5, 14, 6), "!\"#\$%&'() =~|") + listOf(k("BS", 72, tint = 1), gap(0.3f), k("PAGE", 7, "7", tint = 1), k("EOL", 15, "8", tint = 1), k("BRK", 64, "9", tint = 1), gap(0.3f), k("F1", 65, tint = 1), k("F5", 73, tint = 1)),
        listOf(k("CTRL", 16, u = 1.5f, tint = 1)) + run("QWERTYUIOP@[", intArrayOf(24, 17, 25, 18, 26, 19, 27, 20, 28, 21, 29, 22), "          `{") + listOf(k("LF", 30, u = 1.5f, tint = 1), gap(0.3f), k("TAB", 80, "4", tint = 1), k("↑", 23, "5", tint = 1), k("DEL", 88, "6", tint = 1), gap(0.3f), k("F2", 81, tint = 1), k("F6", 89, tint = 1)),
        listOf(k("ALPHA", 32, u = 1.5f, tint = 1)) + run("ASDFGHJKL;:]", intArrayOf(40, 33, 41, 34, 42, 35, 43, 36, 44, 37, 45, 38), "         +*}") + listOf(k("RET", 46, u = 1.5f, tint = 1), gap(0.3f), k("←", 31, "1", tint = 1), k("HOME", 47, "2", tint = 1), k("→", 39, "3", tint = 1), gap(0.3f), k("F3", 105, tint = 1), k("F7", 97, tint = 1)),
        listOf(k("SHIFT", 48, u = 2.0f, tint = 1)) + run("ZXCVBNM,./_", intArrayOf(56, 49, 57, 50, 58, 51, 59, 52, 60, 53, 61), "       <>?") + listOf(k("SHIFT", 54, u = 2.0f, tint = 1), gap(0.3f), k("INS", 62, "0", tint = 1), k("↓", 55, ".", tint = 1), k("CLS", 63, tint = 1), gap(0.3f), k("F4", 121, tint = 1), k("F8", 113, tint = 1)),
        listOf(k("", 120, u = 8.0f)),
    )
    /** as on the TRS-80 */
    private fun meritum() = listOf(
        run("1234567890-;:", intArrayOf(33, 34, 35, 36, 37, 38, 39, 40, 41, 32, 45, 43, 42), "!\"#\$%&'() =+*"),
        listOf(k("↑", 51)) + run("QWERTYUIOP", intArrayOf(17, 23, 5, 18, 20, 25, 21, 9, 15, 16)) + listOf(k("←", 53), k("↓", 52), k("ENTER", 48, u = 1.4f)),
        listOf(k("CTRL", 57)) + run("ASDFGHJKL@", intArrayOf(1, 19, 4, 6, 7, 8, 10, 11, 12, 0)) + listOf(k("→", 54), k("CLEAR", 49), k("BREAK", 50)),
        listOf(k("SHIFT", 56)) + run("ZXCVBNM,./", intArrayOf(26, 24, 3, 22, 2, 14, 13, 44, 46, 47), "       <>?") + listOf(k("SHIFT", 56)),
        listOf(k("", 55, u = 8.6f)),
    )
    private fun microbee() = listOf(
        listOf(k("ESC", 48, tint = 1)) + run("1234567890:-^", intArrayOf(33, 34, 35, 36, 37, 38, 39, 40, 41, 32, 42, 45, 30), "!\"#\$%&'() *=~") + listOf(k("BS", 49, tint = 1)),
        listOf(k("TAB", 50, u = 1.4f, tint = 1)) + run("QWERTYUIOP@[", intArrayOf(17, 23, 5, 18, 20, 25, 21, 9, 15, 16, 0, 27), "          `{") + listOf(k("LF", 51, tint = 1), k("DEL", 31, tint = 1)),
        listOf(k("CTRL", 57, tint = 1), k("LOCK", 53, tint = 1)) + run("ASDFGHJKL;\\]", intArrayOf(1, 19, 4, 6, 7, 8, 10, 11, 12, 43, 28, 29), "         +|}") + listOf(k("RETURN", 52, u = 1.6f, tint = 1)),
        listOf(k("SHIFT", 63, u = 2.1f, tint = 1)) + run("ZXCVBNM,./", intArrayOf(26, 24, 3, 22, 2, 14, 13, 44, 46, 47), "       <>?") + listOf(k("SHIFT", 63, u = 1.7f, tint = 1), k("BREAK", 54, u = 1.2f, tint = 1)),
        listOf(k("", 55, u = 7.5f), k("←", 59, tint = 1), k("↑", 56, tint = 1), k("↓", 58, tint = 1), k("→", 62, tint = 1)),
    )
    private fun microtan() = listOf(
        listOf(k("ESC", 0, tint = 1)) + run("1234567890:-^", intArrayOf(1, 2, 3, 4, 5, 6, 7, 8, 9, 10, 11, 12, 15), "!\"#\$%&'()~*=_") + listOf(k("DEL", 14, tint = 1), gap(0.5f), k("7", 69), k("8", 70), k("9", 71)),
        listOf(k("CTRL", 30, u = 1.4f, tint = 1)) + run("QWERTYUIOP[]", intArrayOf(16, 17, 18, 19, 20, 21, 22, 23, 24, 25, 26, 27), "          {}") + listOf(k("RETURN", 28, u = 1.6f, tint = 1), gap(0.5f), k("4", 66), k("5", 67), k("6", 68)),
        listOf(k("LOCK", 31, u = 1.6f, tint = 1)) + run("ASDFGHJKL;@\\", intArrayOf(32, 33, 34, 35, 36, 37, 38, 39, 40, 41, 42, 43), "         +`|") + listOf(k("LF", 56, tint = 1), k("BREAK", 29, u = 1.4f, tint = 1), gap(0.5f), k("1", 63), k("2", 64), k("3", 65)),
        listOf(k("SHIFT", 44, u = 2.0f, tint = 1)) + run("ZXCVBNM,./", intArrayOf(45, 46, 47, 48, 49, 50, 51, 52, 53, 54), "       <>?") + listOf(k("SHIFT", 44, u = 1.7f, tint = 1), k("RESET", 72, u = 1.3f, tint = 3), gap(0.5f), k("0", 62, u = 2f), k(".", 61)),
        listOf(k("", 57, u = 8.0f)),
    )
    /** the codes are the characters */
    private fun multi8() = listOf(
        run("1234567890-^", intArrayOf(49, 50, 51, 52, 53, 54, 55, 56, 57, 48, 45, 94), "!\"#\$%&'()=/~") + listOf(k("DEL", 8, tint = 1), k("STOP", 3, tint = 1)),
        listOf(k("CTRL", 96, u = 1.4f, tint = 1)) + run("QWERTYUIOP@[", intArrayOf(81, 87, 69, 82, 84, 89, 85, 73, 79, 80, 64, 91), "          `+") + listOf(k("RETURN", 13, u = 1.6f, tint = 1)),
        listOf(k("CAPS", 99, u = 1.6f, tint = 1)) + run("ASDFGHJKL;:]", intArrayOf(65, 83, 68, 70, 71, 72, 74, 75, 76, 59, 58, 93), "         ,.}") + listOf(k("KANA", 98, u = 1.2f, tint = 1)),
        listOf(k("SHIFT", 97, u = 2.0f, tint = 1)) + run("ZXCVBNM<", intArrayOf(90, 88, 67, 86, 66, 78, 77, 60), "       >") + listOf(k("SHIFT", 97, u = 1.7f, tint = 1), k("↑", 23, tint = 1), k("↓", 24, tint = 1)),
        listOf(k("", 32, u = 7.5f), k("←", 22, tint = 1), k("→", 25, tint = 1)),
    )
    private fun nascom() = listOf(
        run("1234567890-[]", intArrayOf(52, 51, 43, 58, 10, 18, 26, 34, 42, 50, 2, 54, 62), "!\"#\$%&'()^=\\_"),
        run("QWERTYUIOP@", intArrayOf(44, 35, 27, 61, 13, 21, 29, 37, 45, 53, 5)) + listOf(k("BS", 0, u = 1.3f, tint = 1)),
        listOf(k("CTRL", 3, u = 1.2f, tint = 1)) + run("ASDFGHJKL;:", intArrayOf(36, 28, 19, 11, 56, 8, 16, 24, 32, 40, 48), "         +*") + listOf(k("ENTER", 1, u = 1.4f, tint = 1)),
        listOf(k("SHIFT", 4, u = 1.4f, tint = 1)) + run("ZXCVBNM,./", intArrayOf(20, 12, 59, 57, 9, 17, 25, 33, 41, 49), "       <>?") + listOf(k("SHIFT", 4, u = 1.4f, tint = 1)),
        listOf(k("←", 22, tint = 1), k("↑", 14, tint = 1), k("", 60, u = 7.8f), k("↓", 30, tint = 1), k("→", 38, tint = 1)),
    )
    /** the codes are the characters */
    private fun tk80bs() = listOf(
        run("1234567890-^\\", intArrayOf(49, 50, 51, 52, 53, 54, 55, 56, 57, 48, 45, 94, 92), "!\"#\$%&'()_=~|") + listOf(k("BS", 8, tint = 1)),
        listOf(k("CTRL", 96, u = 1.4f, tint = 1)) + run("QWERTYUIOP@[", intArrayOf(81, 87, 69, 82, 84, 89, 85, 73, 79, 80, 64, 91), "          `{") + listOf(k("RETURN", 13, u = 1.6f, tint = 1)),
        listOf(k("KANA", 98, u = 1.6f, tint = 1)) + run("ASDFGHJKL;:]", intArrayOf(65, 83, 68, 70, 71, 72, 74, 75, 76, 59, 58, 93), "         +*}") + listOf(k("STOP", 3, u = 1.3f, tint = 1)),
        listOf(k("SHIFT", 97, u = 2.0f, tint = 1)) + run("ZXCVBNM,./", intArrayOf(90, 88, 67, 86, 66, 78, 77, 44, 46, 47), "       <>?") + listOf(k("SHIFT", 97, u = 2.0f, tint = 1)),
        listOf(k("", 32, u = 7.0f), k("←", 29, tint = 1), k("↑", 30, tint = 1), k("↓", 31, tint = 1), k("→", 28, tint = 1)),
    )
    /** the H19 terminal's keys, without its number pad: the same digits are on top */
    private fun heath() = listOf(
        listOf(k("f1", 40, u = 1.3f, tint = 1), k("f2", 41, u = 1.3f, tint = 1), k("f3", 42, u = 1.3f, tint = 1), k("f4", 43, u = 1.3f, tint = 1), k("f5", 44, u = 1.3f, tint = 1), k("ERASE", 45, u = 1.3f, tint = 1),
            k("BLUE", 46, u = 1.3f, tint = 10 + 4), k("RED", 47, u = 1.3f, tint = 10 + 1), k("GRAY", 48, u = 1.3f, tint = 1), gap(0.3f), k("BREAK", 99, u = 1.3f, tint = 1), k("RESET", 120, u = 1.3f, tint = 1)),
        listOf(k("ESC", 89)) + run("1234567890-=", intArrayOf(80, 81, 82, 83, 84, 85, 86, 87, 88, 30, 31, 32), "!@#$%^&*()_+") + listOf(k("`", 33, "~"), k("BACK SPACE", 34, u = 1.1f)),
        listOf(k("TAB", 79, u = 1.1f)) + run("QWERTYUIOP", intArrayOf(70, 71, 72, 73, 74, 75, 76, 77, 78, 20)) + listOf(k("[", 21, "]"), k("\\", 22, "|"), k("LINE FEED", 23), k("DELETE", 24)),
        listOf(k("CTRL", 97), k("CAPS LOCK", 98)) + run("ASDFGHJKL", intArrayOf(60, 61, 62, 63, 64, 65, 66, 67, 68)) + listOf(k(";", 10, ":"), k("'", 11, "\""), k("{", 12, "}"), k("RETURN", 13, u = 1.1f)),
        listOf(k("SHIFT", 96, u = 1.9f)) + run("ZXCVBNM,./", intArrayOf(50, 51, 52, 53, 54, 55, 56, 57, 58, 0), "       <>?") + listOf(k("SCROLL", 69, u = 1.1f), k("SHIFT", 96, u = 1.9f)),
        listOf(k("", 59, u = 8.2f)),
    )
    /** over them the sixteen keys of the H8's own panel, with what PAM-8 does with them */
    private fun heath8() = listOf(run("0123456789", IntArray(10) { 104 + it }).mapIndexed { i, x -> k(x.label, x.code, listOf("", "SP", "AF", "BC", "GO", "IN", "OUT", "SI", "LOAD", "DUMP")[i], 0.9f, 2) } +
        listOf(k("+", 114, u = 0.85f, tint = 2), k("-", 115, u = 0.85f, tint = 2), k("*", 116, "CANCEL", 0.85f, 2), k("/", 117, "ALTER", 0.85f, 2), k("#", 118, "MEM", 0.85f, 2), k(".", 119, "REG", 0.85f, 2))) + heath()
    private fun aquarius() = listOf(
        listOf(k("RST", 64, tint = 1)) + run("1234567890-=", intArrayOf(58, 56, 48, 42, 40, 32, 26, 24, 16, 10, 8, 0), "!\"#$%&'()?_+"),
        listOf(k("CTL", 61)) + run("QWERTYUIOP/", intArrayOf(59, 57, 49, 43, 41, 33, 27, 25, 17, 11, 9), "          ^") + listOf(k("←", 1, "\\")),
        listOf(k("SHIFT", 60, u = 1.4f)) + run("ASDFGHJKL;:", intArrayOf(53, 50, 44, 37, 34, 28, 21, 18, 12, 4, 2), "         @*"),
        listOf(k("SPACE", 52, u = 1.6f)) + run("ZXCVBNM,.", intArrayOf(51, 45, 36, 35, 29, 20, 19, 13, 5), "       <>") + listOf(k("RTN", 3, u = 1.7f)),
    )

    companion object {
        /** room between two groups of keys */
        private fun gap(u: Float) = K("", GAP, u)
        const val GAP = -4
        const val JOY = 1000; const val SHIFT = -1; const val CTRL = -2; const val LOCK = -3
        /** plus a key of the Alice: that key with CONTROL */
        const val COMBO = 300
        const val MOUSE = 1 shl 8
        fun of(id: String) = when (id) { "alice32" -> ALICE32; "alice90" -> ALICE90; "apple1" -> APPLE1; "abc80" -> ABC80; "pcw9512" -> PCW9512; "cpc464" -> CPC464; "cpc6128" -> CPC6128; "apple2gs", "apple2gsr1" -> APPLE2GS; "lynx48k", "lynx96k", "lynx128k" -> LYNX; "atom" -> ATOM; "rx78" -> RX78; "atarist" -> ATARI_ST; "cgenie" -> CGENIE; "c16" -> C16; "plus4" -> PLUS4; "pet2001" -> PET2001; "pet4032" -> PET4032; "cbm8032" -> CBM8032; "compclr2" -> COMPUCOLOR; "vip" -> VIP; "crvision" -> CREATIVISION; "dai" -> DAI; "ep64", "ep128" -> ENTERPRISE; "dragon32" -> DRAGON32; "dragon64" -> DRAGON64; "sorcerer" -> SORCERER; "fm7" -> FM7; "fm77av" -> FM77AV; "galaxy" -> GALAKSIJA; "jupace" -> JUPITER_ACE; "aquarius" -> AQUARIUS; "exl100" -> EXL100; "interact" -> INTERACT; "laser200" -> LASER200; "vz200" -> VZ200; "hp85" -> HP85; "hp86b" -> HP86; "ibm5100" -> IBM5100; "ibm5110" -> IBM5110; "jr100", "jr100u" -> JR100; "jr200", "jr200u" -> JR200; "mtx512" -> MTX512; "meritum1", "meritum2" -> MERITUM; "mbee", "mbeeic", "mbeeppc" -> MICROBEE; "microtan65" -> MICROTAN; "multi8" -> MULTI8; "nascom1" -> NASCOM1; "nascom2" -> NASCOM2; "tk80bs" -> TK80BS; "h8" -> H8; "h88" -> H88; "h89" -> H89; "h11" -> H11; else -> PCW8256 }
        val PARTS = listOf("Up", "Down", "Left", "Right", "Big button", "Second button")
    }
}

/**
 * A home computer of around 1980: its screen, its recorder or disk drives (tap them for games), its keyboard, and
 * where it has any use a pad that presses the keys a game is steered with ([HomeLook.Keys], chosen for each game).
 * All after photos, with no maker's name on them. The Apple IIGS's picture is its mouse pad.
 *
 * Upright: screen, recorder, keyboard, and the pad as well when there's room, else keyboard or pad. Sideways: the
 * picture with the keyboard under it, or between the halves of the pad.
 */
@SuppressLint("ViewConstructor", "ClickableViewAccessibility")
class HomeComputerView(ctx: Context, private val fw: Int, private val fh: Int, val look: HomeLook) : View(ctx), SkinPicture {

    var onKey: ((Int, Boolean) -> Unit)? = null
    /** how far the mouse went, in dots of the computer's picture of 640 x 200 */
    var onMouse: ((Float, Float) -> Unit)? = null
    var onJoy: ((Int) -> Unit)? = null
    var onMenu: (() -> Unit)? = null
    var onGames: (() -> Unit)? = null
    var onKeys: (() -> Unit)? = null
    var onKeysShown: ((Boolean) -> Unit)? = null
    var label: String? = null
        set(v) { field = v; postInvalidate() }
    var isDisc = look.drives
        set(v) { field = v; postInvalidate() }
    var keys = look.sets[0]
        set(v) { letGo(); field = v; postInvalidate() }
    var keysShown = true
        set(v) { field = v || !look.hasPad; place(width, height); postInvalidate() }
    /** the core's mediaActivity: 1 tape running, 2 recording, 4 / 8 the drives, how far the tape is << 8 */
    var activity = 0
        set(v) { if (v != field) { field = v; postInvalidate() } }

    private val rows = look.rows
    private val all = rows.flatten().filter { it.code != HomeLook.GAP }
    private val latched = HashSet<Int>()
    /** the ABC 80's letters are capitals unless this is off */
    private var capitals = look == HomeLook.ABC80
    /** SHIFT LOCK: holds that key's code down */
    private val lockCode = when (look) { HomeLook.C16, HomeLook.PLUS4 -> 15; HomeLook.PET4032 -> 64; HomeLook.CBM8032 -> 48; HomeLook.APPLE2GS -> 57; HomeLook.DRAGON32, HomeLook.DRAGON64 -> -1; else -> -1 }

    private class Colors(val caseA: Long, val caseB: Long, val keyA: Long, val keyB: Long, val ink: Long, val tintA: Long, val tintB: Long, val tintInk: Long, val desk: Long, val fire: Long, val tv: Long)
    private val col = when (look) {
        HomeLook.ALICE32 -> Colors(0xFFDF2436, 0xFFB81526, 0xFFF6E6BC, 0xFFD9C28C, 0xFF2A2418, 0xFFF6E6BC, 0xFFD9C28C, 0xFF2A2418, 0xFFC9C6BE, 0xFF2B2B2D, 0xFF2A2A2C)
        HomeLook.ALICE90 -> Colors(0xFFA82C2C, 0xFF851E1F, 0xFFA6A7A9, 0xFF7E8083, 0xFFFFFFFF, 0xFF55575C, 0xFF35373B, 0xFFFFFFFF, 0xFF8F9094, 0xFF55575C, 0xFF2A2A2C)
        HomeLook.APPLE1 -> Colors(0xFFC47A35, 0xFF8E4E1C, 0xFFEDE8DC, 0xFFC6C0B2, 0xFF2A2722, 0xFF7A7268, 0xFF554E46, 0xFFFFFFFF, 0xFFE9E6E0, 0xFFD8302A, 0xFF9A5A26)
        HomeLook.ABC80 -> Colors(0xFFDDD2BC, 0xFFBFB196, 0xFFFFFDF6, 0xFFDDD5C4, 0xFF2B2B33, 0xFFEE5136, 0xFFBE3018, 0xFF2A0E08, 0xFF6F7F78, 0xFFE0462C, 0xFF35312C)
        HomeLook.PCW9512 -> Colors(0xFFE2DBB6, 0xFFC3BA92, 0xFFF1E7C4, 0xFFD6C99E, 0xFF22221E, 0xFFA39B7C, 0xFF7E775C, 0xFF22221E, 0xFFB9BDC0, 0xFF6F7F92, 0xFFDDD6B0)
        HomeLook.CPC464 -> Colors(0xFF46494B, 0xFF2A2C2E, 0xFF3C3E41, 0xFF1D1E20, 0xFFF2F2F2, 0xFF2F66BE, 0xFF1D4487, 0xFFFFFFFF, 0xFFBDB9B4, 0xFFD9283A, 0xFF46494B)
        HomeLook.CPC6128 -> Colors(0xFF494A48, 0xFF2C2D2C, 0xFFE2D9C2, 0xFFB9AE93, 0xFF2E2B24, 0xFFE2D9C2, 0xFFB9AE93, 0xFF2E2B24, 0xFFBDB9B4, 0xFFB9AE93, 0xFF494A48)
        HomeLook.APPLE2GS -> Colors(0xFFE6E0C9, 0xFFC6BFA4, 0xFFF3F0E6, 0xFFD5D0BF, 0xFF45433B, 0xFFF3F0E6, 0xFFD5D0BF, 0xFF45433B, 0xFF8C8A86, 0xFF8C897E, 0xFFE6E0C9)
        HomeLook.LYNX -> Colors(0xFF8E918F, 0xFF6C6F6D, 0xFFA6A7A4, 0xFF7B7C79, 0xFFFFFFFF, 0xFFB4B4B0, 0xFF8B8B87, 0xFFB01E2C, 0xFFD8D9DB, 0xFFC4303C, 0xFF4A4B4C)
        HomeLook.ATOM -> Colors(0xFFF4F1E4, 0xFFD8D4C2, 0xFF45474C, 0xFF26272B, 0xFFFFFFFF, 0xFF45474C, 0xFF26272B, 0xFFFFFFFF, 0xFF8C9298, 0xFF2FA36C, 0xFF35363A)
        HomeLook.RX78 -> Colors(0xFFF3F3EF, 0xFFD2D2CC, 0xFFE4E5E6, 0xFFB9BBBE, 0xFF24262C, 0xFF3A55A6, 0xFF24366E, 0xFFFFFFFF, 0xFF7F8CA6, 0xFFD8323A, 0xFFE6E6E2)
        HomeLook.CGENIE -> Colors(0xFFF1F1F2, 0xFFCFCFD2, 0xFFF4F1E4, 0xFFD3CEBA, 0xFF2A2620, 0xFFF4F1E4, 0xFFD3CEBA, 0xFF2A2620, 0xFFA9B4BC, 0xFFD23A34, 0xFF38383C)
        HomeLook.C16 -> Colors(0xFF504B4A, 0xFF322E2E, 0xFFD8D3CD, 0xFFACA69F, 0xFF25221F, 0xFF9A9791, 0xFF74716B, 0xFF1C1B19, 0xFFE2E2E4, 0xFFC23A34, 0xFF2B2B2D)
        HomeLook.PLUS4 -> Colors(0xFF55534F, 0xFF383632, 0xFFF3F0E6, 0xFFCAC6BA, 0xFF2A2824, 0xFF8C8A84, 0xFF63615C, 0xFF16140F, 0xFF8A4630, 0xFFC23A34, 0xFF2B2B2D)
        HomeLook.PET2001 -> Colors(0xFFF5F4EC, 0xFFD3D1C6, 0xFFECEAE2, 0xFFC6C3B8, 0xFF1F2226, 0xFFA8B0B8, 0xFF7E868E, 0xFF14161A, 0xFF4A4B4D, 0xFFC0342E, 0xFFF5F4EC)
        HomeLook.PET4032, HomeLook.CBM8032 -> Colors(0xFFEFE6D2, 0xFFD0C5AC, 0xFF3A3A3E, 0xFF1C1C1F, 0xFFF4F4F4, 0xFF3A3A3E, 0xFF1C1C1F, 0xFFF4F4F4, 0xFFB9BEC4, 0xFF2E8A4A, 0xFFEFE6D2)
        HomeLook.COMPUCOLOR -> Colors(0xFFB9B5A6, 0xFF918D7E, 0xFFA67A66, 0xFF7C5544, 0xFFFBF3EA, 0xFFD6C98E, 0xFFA99B62, 0xFF2A2518, 0xFFC9A878, 0xFFD83A30, 0xFF7E8085)
        HomeLook.VIP -> Colors(0xFF3F6576, 0xFF274552, 0xFFF1F1EC, 0xFFCBCBC4, 0xFF55585C, 0xFFF1F1EC, 0xFFCBCBC4, 0xFF55585C, 0xFFB8BCBE, 0xFF3F6576, 0xFF2A2A2C)
        HomeLook.CREATIVISION -> Colors(0xFF2C2C2E, 0xFF141415, 0xFF9A5524, 0xFF70390F, 0xFF2A1206, 0xFFF0D88E, 0xFFCBAE5E, 0xFF4A2A10, 0xFFB7AE9F, 0xFFD23A34, 0xFF242426)
        HomeLook.DAI -> Colors(0xFFF2EBCB, 0xFFD2C9A2, 0xFF34302B, 0xFF171411, 0xFFF4F1E6, 0xFF9E9B90, 0xFF74716A, 0xFF1B1A17, 0xFF5F6B70, 0xFF1F5A40, 0xFF2C2C2E)
        HomeLook.ENTERPRISE -> Colors(0xFF55595E, 0xFF35383D, 0xFF4A4D52, 0xFF2C2E32, 0xFFF2F2F2, 0xFF3DAE78, 0xFF217A50, 0xFFFFFFFF, 0xFF8E939A, 0xFFD8323A, 0xFF2A2B2E)
        HomeLook.DRAGON32 -> Colors(0xFFE0D9B8, 0xFFC2BA96, 0xFF34364A, 0xFF181A28, 0xFFFFFFFF, 0xFF34364A, 0xFF181A28, 0xFFFFFFFF, 0xFF9DA8A0, 0xFFD23A2E, 0xFF38342E)
        HomeLook.DRAGON64 -> Colors(0xFFD2D3D0, 0xFFABADAA, 0xFF3A3C44, 0xFF1C1D22, 0xFFFFFFFF, 0xFF3A3C44, 0xFF1C1D22, 0xFFFFFFFF, 0xFF8A94A0, 0xFFD23A2E, 0xFF34363A)
        HomeLook.SORCERER -> Colors(0xFFDDCFAE, 0xFFBBAC89, 0xFFC4B48A, 0xFF94845A, 0xFFFFFFFF, 0xFF2C2B2D, 0xFF121113, 0xFFFFFFFF, 0xFF8E8790, 0xFF4A4C5E, 0xFF3A332B)
        HomeLook.FM7 -> Colors(0xFFECE9C4, 0xFFCBC796, 0xFFF1EDDD, 0xFFCAC4B2, 0xFF2A2824, 0xFF8C877B, 0xFF615D53, 0xFF1A1916, 0xFF77828C, 0xFFCC3A30, 0xFF3A3A3E)
        HomeLook.FM77AV -> Colors(0xFF8D8C90, 0xFF6A696C, 0xFF4A4A4D, 0xFF26262A, 0xFFF4F4F4, 0xFF303033, 0xFF17171A, 0xFFF4F4F4, 0xFFC9A987, 0xFF3FA35A, 0xFF4E4D50)
        HomeLook.GALAKSIJA -> Colors(0xFF2390AE, 0xFF146B85, 0xFFEAE3C6, 0xFFC2BA9A, 0xFF2A2A26, 0xFF3B4246, 0xFF20262A, 0xFFFFFFFF, 0xFFD5D9DA, 0xFFF0602A, 0xFF2E2E31)
        HomeLook.JUPITER_ACE -> Colors(0xFFF8F8F5, 0xFFD4D4CF, 0xFF2B2B2E, 0xFF121214, 0xFFFFFFFF, 0xFF2B2B2E, 0xFF121214, 0xFFFFFFFF, 0xFFA9B6B0, 0xFFD83A30, 0xFF2A2A2C)
        HomeLook.EXL100 -> Colors(0xFF575650, 0xFF3A3935, 0xFFBEB19B, 0xFF8E8270, 0xFFFFFBF0, 0xFFF7A03C, 0xFFC8701C, 0xFFFFFBF0, 0xFFC9CCCB, 0xFFF08A2A, 0xFF33352F)
        HomeLook.INTERACT -> Colors(0xFFE4E5E3, 0xFFC4C6C4, 0xFF2C2C2E, 0xFF111113, 0xFFFFFFFF, 0xFF2C2C2E, 0xFF111113, 0xFFFFFFFF, 0xFFB98A5C, 0xFFD8282C, 0xFFE0E1DF)
        HomeLook.LASER200 -> Colors(0xFFEFE8D6, 0xFFD0C7AF, 0xFF8F6C4C, 0xFF634730, 0xFFFFF7E6, 0xFF8F6C4C, 0xFF634730, 0xFFFFF7E6, 0xFF7E8C94, 0xFFD8402E, 0xFF2E2C2A)
        HomeLook.VZ200 -> Colors(0xFFF6E8CC, 0xFFDBC6A0, 0xFFB8703F, 0xFF8A4A24, 0xFFFFF7E6, 0xFFB8703F, 0xFF8A4A24, 0xFFFFF7E6, 0xFF53636A, 0xFFE0602C, 0xFF2E2C2A)
        HomeLook.HP85 -> Colors(0xFFE6DBB8, 0xFFC4B78F, 0xFFE9E2CC, 0xFFC8BFA4, 0xFF26221C, 0xFF55504A, 0xFF35312C, 0xFFFFFFFF, 0xFF7E8084, 0xFFC8561E, 0xFF4E473E)
        HomeLook.HP86 -> Colors(0xFFECCD90, 0xFFC9A25E, 0xFFEDE5CC, 0xFFCCC1A0, 0xFF26221C, 0xFF5A554C, 0xFF3A362F, 0xFFFFFFFF, 0xFFB9BEC4, 0xFFC8561E, 0xFFE8C27E)
        HomeLook.IBM5100 -> Colors(0xFFBDBBAC, 0xFF98968A, 0xFFF7F6F1, 0xFFD2D1CA, 0xFF25231F, 0xFF45454A, 0xFF28282C, 0xFFFFFFFF, 0xFFD9DBE0, 0xFFC22A24, 0xFF2A2A2A)
        HomeLook.IBM5110 -> Colors(0xFFEAE1CC, 0xFFC6BCA2, 0xFF8E8C8B, 0xFF636160, 0xFFFFFFFF, 0xFF454245, 0xFF282629, 0xFFFFFFFF, 0xFF8A6A4C, 0xFFC22A24, 0xFF1F1B1C)
        HomeLook.JR100 -> Colors(0xFFE9E7DF, 0xFFC6C3B8, 0xFF55565C, 0xFF303136, 0xFFFFFFFF, 0xFF8A4A3C, 0xFF5E2C22, 0xFFFFFFFF, 0xFFA4B0AC, 0xFFD8402E, 0xFF2C2C2E)
        HomeLook.JR200 -> Colors(0xFFBFC2C6, 0xFF92969C, 0xFF3E4148, 0xFF202228, 0xFFFFFFFF, 0xFF5A6E96, 0xFF384868, 0xFFFFFFFF, 0xFFC9BFA9, 0xFFD8402E, 0xFF2A2B2E)
        HomeLook.MTX512 -> Colors(0xFF3A3234, 0xFF1E191B, 0xFF333134, 0xFF141315, 0xFFFFFFFF, 0xFF333134, 0xFF141315, 0xFFFFFFFF, 0xFFC9CCCF, 0xFFC8302C, 0xFF262326)
        HomeLook.MERITUM -> Colors(0xFF2A486A, 0xFF1A3049, 0xFF2C3A80, 0xFF171F4E, 0xFFFFFFFF, 0xFF2C3A80, 0xFF171F4E, 0xFFFFFFFF, 0xFFC4C8CC, 0xFFC8302C, 0xFF2A486A)
        HomeLook.MICROBEE -> Colors(0xFFEFE9DA, 0xFFD3CAB4, 0xFFF0EBDC, 0xFFCCC4AE, 0xFF2A2824, 0xFF3A3A3E, 0xFF1A1A1D, 0xFFFFFFFF, 0xFF7FA890, 0xFFE0702A, 0xFFE8DAA8)
        HomeLook.MICROTAN -> Colors(0xFF2C2D2F, 0xFF131415, 0xFF4A5558, 0xFF283134, 0xFFFFFFFF, 0xFF4A5558, 0xFF283134, 0xFFFFFFFF, 0xFFC8C4BC, 0xFFE0702A, 0xFF2C2D2F)
        HomeLook.MULTI8 -> Colors(0xFFF1EFF0, 0xFFCFCCCE, 0xFFF4F2F0, 0xFFCFCBC8, 0xFF2A2A30, 0xFFA9AEB6, 0xFF7E848E, 0xFF25262C, 0xFF6A5E58, 0xFF3A5E9E, 0xFF2E3033)
        HomeLook.NASCOM1 -> Colors(0xFFD6C8C2, 0xFFAE9E98, 0xFF6A6884, 0xFF413F58, 0xFFFFFFFF, 0xFF6A6884, 0xFF413F58, 0xFFFFFFFF, 0xFF8E8794, 0xFF6A6884, 0xFFE4DCD8)
        HomeLook.NASCOM2 -> Colors(0xFF5FA6D6, 0xFF3A7DB0, 0xFFC6BA9C, 0xFF95886A, 0xFFFFFFFF, 0xFFC6BA9C, 0xFF95886A, 0xFFFFFFFF, 0xFFD9DCDE, 0xFFD82A30, 0xFF3A7DB0)
        HomeLook.TK80BS -> Colors(0xFFDE4028, 0xFFB02A16, 0xFFD6CFBC, 0xFFA39B86, 0xFF2A2620, 0xFFD8B84E, 0xFFA88A26, 0xFF2A2210, 0xFFC9C2B4, 0xFFD8342E, 0xFFEFE9DA)
        HomeLook.H8 -> Colors(0xFFCFCFCA, 0xFFAEAEA8, 0xFF3A3A3E, 0xFF1C1C1F, 0xFFF2F2EE, 0xFF6A6C70, 0xFF46484C, 0xFFFFFFFF, 0xFF8E9A86, 0xFF8A2A24, 0xFF434B54)
        HomeLook.H88, HomeLook.H89 -> Colors(0xFF6F8296, 0xFF4B5C6E, 0xFF3A3A3E, 0xFF1C1C1F, 0xFFF2F2EE, 0xFF6A6C70, 0xFF46484C, 0xFFFFFFFF, 0xFFBDB6AA, 0xFF8A2A24, 0xFF64778B)
        HomeLook.H11 -> Colors(0xFFC9C5BD, 0xFFA5A098, 0xFFEDE7D9, 0xFFC2B8A4, 0xFF38342C, 0xFF9A9282, 0xFF70685A, 0xFFFFFFFF, 0xFF9C6A48, 0xFFD8402E, 0xFFDCCBAA)
        HomeLook.AQUARIUS -> Colors(0xFFEFEFEA, 0xFFC6C4BC, 0xFF4D85D8, 0xFF2C5CB0, 0xFFFFFFFF, 0xFFF4F4F0, 0xFFCBCBC6, 0xFF3A3A3E, 0xFFB7A790, 0xFF4D85D8, 0xFF2C2C30)
        HomeLook.ATARI_ST -> Colors(0xFFC9C6B8, 0xFFA29F90, 0xFFEAE7DB, 0xFFC6C2B3, 0xFF2C2B28, 0xFFB5B2A3, 0xFF95917F, 0xFF2C2B28, 0xFFDDE0E2, 0xFF6E6B60, 0xFFC4C2B4)
        else -> Colors(0xFFE3E1D6, 0xFFC2BFB2, 0xFFF3F2EA, 0xFFD5D3C8, 0xFF22221E, 0xFFC9C7BB, 0xFFA5A397, 0xFF22221E, 0xFF7C858C, 0xFF3E8E54, 0xFFDBD8CC)
    }

    /** keys of their own colours: by the look and its tint, and the Compucolor's eight */
    private val tints = HashMap<Int, Triple<Long, Long, Long>>().apply {
        fun of(l: HomeLook, t: Int, a: Long, b: Long, ink: Long = 0xFFFFFFFF) { this[t * 100 + l.ordinal] = Triple(a, b, ink) }
        of(HomeLook.PET2001, 3, 0xFFD0403A, 0xFF9C2621); of(HomeLook.PET2001, 4, 0xFF4FA3D8, 0xFF2C74A6)
        of(HomeLook.COMPUCOLOR, 3, 0xFFE0452E, 0xFFA82A18); of(HomeLook.CREATIVISION, 3, 0xFF4A4A4E, 0xFF2A2A2D)
        of(HomeLook.ENTERPRISE, 2, 0xFF4666D8, 0xFF2A3F9E); of(HomeLook.ENTERPRISE, 3, 0xFFF03A38, 0xFFB81E1E)
        of(HomeLook.PLUS4, 2, 0xFF6E6C66, 0xFF4C4A45, 0xFFF3F0E6)
        for (l in listOf(HomeLook.HP85, HomeLook.HP86)) { of(l, 2, 0xFF55504A, 0xFF35312C); of(l, 3, 0xFFCF5C22, 0xFF9A3C0E); of(l, 4, 0xFFF2B02E, 0xFFC07E10, 0xFF2A2008) }
        of(HomeLook.INTERACT, 3, 0xFFE0282C, 0xFFA01418); of(HomeLook.MICROTAN, 3, 0xFF4A5558, 0xFF283134)
        of(HomeLook.IBM5100, 2, 0xFFF7F6F1, 0xFFD2D1CA, 0xFF25231F); of(HomeLook.IBM5110, 2, 0xFF8E8C8B, 0xFF636160)
        of(HomeLook.H8, 2, 0xFF3A3A3D, 0xFF161618, 0xFFF4F4F2)
        of(HomeLook.GALAKSIJA, 2, 0xFFF4672E, 0xFFBE3F12, 0xFF2A1408)
        for ((i, k) in listOf(0xFF2A2A30 to 0xFF101014, 0xFFE0322C to 0xFFA01A16, 0xFF1F8A48 to 0xFF0E5A2A, 0xFFF2D21E to 0xFFBE9E08, 0xFF2E62C8 to 0xFF173C8A, 0xFFB83A8E to 0xFF7E1E5C, 0xFF9AD2CE to 0xFF6AA49E, 0xFFF2F0E8 to 0xFFC6C2B4).withIndex())
            this[9010 + i] = Triple(k.first, k.second, if (i == 3 || i >= 6) 0xFF2A2620 else 0xFFFFFFFF)
    }

    private fun c(v: Long) = v.toInt()
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val pen = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    private val text = Paint(Paint.ANTI_ALIAS_FLAG).apply { textAlign = Paint.Align.CENTER; typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD) }
    private val smooth = Paint(Paint.FILTER_BITMAP_FLAG)
    private val frame = Bitmap.createBitmap(fw, fh, Bitmap.Config.ARGB_8888)
    private val px = IntArray(fw * fh)

    private var wide = false; private var boardOn = true; private var padOn = true; private var u = 1f
    private val tv = RectF(); private val screen = RectF(); private val deck = RectF(); private val cassette = RectF(); private val board = RectF(); private val padBase = RectF()
    private val menuKey = RectF(); private val swapKey = RectF()
    private val small = Array(4) { RectF() }
    private val smallCodes = IntArray(3) { look.codeOf(look.small[it]) }
    private var dx = 0f; private var dy = 0f; private var dr = 0f
    private val fire = PointF(); private val two = PointF(); private var br = 0f

    // what each finger holds: a key of the keyboard, parts of the pad (a mask), or a small key
    private val fingers = HashMap<Int, HomeLook.K>(); private val sent = HashMap<HomeLook.K, Int>(); private val padAt = HashMap<Int, Int>(); private val smallAt = HashMap<Int, Int>()
    private var padMask = 0
    /** a gamepad's part of it */
    var externalMask = 0
        set(v) { if (v != field) { field = v; press() } }
    private val down = HashSet<Int>(); private var joy = 0

    /** how much of the frame is the picture now (the Atari ST changes it) */
    private var pw = fw; private var ph = fh
    fun updateFrame(f: IntArray, w: Int = fw, h: Int = fh) { if (f.size < px.size || w !in 1..fw || h !in 1..fh) return; System.arraycopy(f, 0, px, 0, h * fw); pw = w; ph = h; postInvalidate() }

    override fun onSizeChanged(w: Int, h: Int, ow: Int, oh: Int) = place(w, h)

    private fun place(vw: Int, vh: Int) {
        if (vw <= 0 || vh <= 0) return
        val w = vw.toFloat(); val h = vh.toFloat(); val g = minOf(w, h) * 0.014f
        wide = w > h * 1.3f
        letGo(); padBase.setEmpty(); board.setEmpty(); tv.setEmpty()
        // more rows need a taller board
        val shape = if (look == HomeLook.VIP || look == HomeLook.DAI) 0.62f else if (rows.size > 5) 0.6f else if (look == HomeLook.ALICE32) 0.68f else if (rows.size > 4) 0.56f else 0.46f
        if (!wide) {
            val sw = minOf(w * 0.92f, h * 0.42f / 0.75f); val sh = sw * 0.75f; val e = sw * 0.04f
            screen.set(w / 2 - sw / 2, g + e, w / 2 + sw / 2, g + e + sh); tv.set(screen.left - e, g, screen.right + e, screen.bottom + e * 1.3f)
            deck.set(g, tv.bottom + g, w - g, tv.bottom + g + minOf(w * 0.17f, h * 0.085f))
            val top = deck.bottom + g; val room = h - top - g
            val both = look.hasPad && room > w * (shape + 0.42f)
            boardOn = both || keysShown || !look.hasPad; padOn = look.hasPad && (both || !keysShown)
            if (both) { val kh = w * shape; placeBoard(RectF(g, top, w - g, top + kh)); placePad(RectF(g, top + kh + g, w - g, h - g)) }
            else if (boardOn) placeBoard(RectF(g, top, w - g, top + minOf(room, w * (shape + 0.1f)))) else placePad(RectF(g, top, w - g, h - g))
        } else if (keysShown || !look.hasPad) {
            boardOn = true; padOn = false
            val sh = h * 0.5f; val sw = sh / 0.75f; val e = sh * 0.035f
            val right = w * 0.93f; val left = w * 0.07f
            screen.set(left + e, g + e, left + e + sw, g + e + sh); tv.set(left, g, screen.right + e, screen.bottom + e * 1.2f)
            deck.set(tv.right + g * 2, tv.top + sh * 0.12f, right, tv.bottom)
            placeBoard(RectF(left, tv.bottom + g, right, h - g * 0.5f))
        } else {
            boardOn = false; padOn = true
            val dh = h * 0.125f; val sh = minOf(h - dh - g * 6, w * 0.62f * 0.75f); val sw = sh / 0.75f; val e = g * 1.4f
            screen.set(w / 2 - sw / 2, g + e, w / 2 + sw / 2, g + e + sh); tv.set(screen.left - e, g, screen.right + e, screen.bottom + e)
            deck.set(tv.left, tv.bottom + g, tv.right, h - g)
            val s = tv.left
            dr = minOf(s * 0.45f, h * 0.31f); dx = s / 2; dy = h * 0.6f
            br = minOf(s * 0.215f, h * 0.15f); two.set(w - s * 0.73f, h * 0.7f); fire.set(w - s * 0.28f, h * 0.52f)
            val kw = s * 0.45f; val kh = minOf(h * 0.12f, kw * 0.55f)
            fun at(i: Int, x: Float) = small[i].set(x - kw / 2, g * 2, x + kw / 2, g * 2 + kh)
            at(0, s * 0.26f); at(3, s * 0.74f); at(1, w - s * 0.74f); at(2, w - s * 0.26f)
        }
        val dw = deck.width(); val dh = deck.height()
        if (wide && boardOn) {
            cassette.set(deck.left + dw * 0.06f, deck.top + dh * 0.1f, deck.right - dw * 0.06f, deck.top + dh * 0.6f)
            menuKey.set(deck.left + dw * 0.06f, deck.top + dh * 0.7f, deck.left + dw * 0.48f, deck.bottom - dh * 0.07f); swapKey.set(deck.left + dw * 0.52f, menuKey.top, deck.right - dw * 0.06f, menuKey.bottom)
        } else {
            val b = dh * 0.12f
            menuKey.set(deck.left + b, deck.top + b, deck.left + dw * 0.16f, deck.bottom - b); swapKey.set(deck.right - dw * 0.16f, deck.top + b, deck.right - b, deck.bottom - b)
            cassette.set(menuKey.right + b, deck.top + b, swapKey.left - b, deck.bottom - b)
        }
    }

    private fun placeBoard(r: RectF) {
        board.set(r)
        // how much of the case shows round the keys: at the sides, above, below
        val (sd, up, dn) = when (look) {
            HomeLook.ALICE32 -> Triple(0.05f, 0.19f, 0.07f); HomeLook.ALICE90 -> Triple(0.045f, 0.09f, 0.08f); HomeLook.APPLE1 -> Triple(0.045f, 0.08f, 0.08f)
            HomeLook.LYNX -> Triple(0.045f, 0.2f, 0.07f); HomeLook.ATOM -> Triple(0.055f, 0.2f, 0.11f); HomeLook.RX78 -> Triple(0.03f, 0.13f, 0.07f); HomeLook.ATARI_ST -> Triple(0.02f, 0.14f, 0.05f)
            HomeLook.CGENIE -> Triple(0.05f, 0.3f, 0.11f); HomeLook.C16 -> Triple(0.035f, 0.17f, 0.08f); HomeLook.PLUS4 -> Triple(0.035f, 0.18f, 0.06f); HomeLook.PET2001 -> Triple(0.045f, 0.2f, 0.07f); HomeLook.PET4032, HomeLook.CBM8032 -> Triple(0.045f, 0.2f, 0.07f)
            HomeLook.COMPUCOLOR -> Triple(0.03f, 0.055f, 0.06f); HomeLook.VIP -> Triple(0.03f, 0.2f, 0.16f); HomeLook.CREATIVISION -> Triple(0.055f, 0.2f, 0.09f); HomeLook.DAI -> Triple(0.05f, 0.27f, 0.08f); HomeLook.ENTERPRISE -> Triple(0.045f, 0.16f, 0.07f)
            HomeLook.DRAGON32, HomeLook.DRAGON64 -> Triple(0.07f, 0.34f, 0.09f); HomeLook.SORCERER -> Triple(0.05f, 0.27f, 0.11f); HomeLook.FM7, HomeLook.FM77AV -> Triple(0.03f, 0.17f, 0.06f); HomeLook.GALAKSIJA -> Triple(0.07f, 0.19f, 0.13f); HomeLook.JUPITER_ACE -> Triple(0.05f, 0.27f, 0.09f); HomeLook.AQUARIUS -> Triple(0.06f, 0.31f, 0.13f); HomeLook.EXL100 -> Triple(0.04f, 0.14f, 0.1f); HomeLook.INTERACT -> Triple(0.05f, 0.24f, 0.1f); HomeLook.LASER200, HomeLook.VZ200 -> Triple(0.075f, 0.32f, 0.15f); HomeLook.HP85 -> Triple(0.02f, 0.06f, 0.09f); HomeLook.HP86 -> Triple(0.025f, 0.17f, 0.09f); HomeLook.IBM5100, HomeLook.IBM5110 -> Triple(0.035f, 0.26f, 0.09f);
            HomeLook.JR100 -> Triple(0.07f, 0.3f, 0.14f); HomeLook.JR200 -> Triple(0.04f, 0.2f, 0.09f); HomeLook.MTX512 -> Triple(0.035f, 0.25f, 0.13f); HomeLook.MERITUM -> Triple(0.15f, 0.28f, 0.2f); HomeLook.MICROBEE -> Triple(0.07f, 0.29f, 0.12f)
            HomeLook.MICROTAN -> Triple(0.045f, 0.26f, 0.13f); HomeLook.MULTI8 -> Triple(0.05f, 0.29f, 0.12f); HomeLook.NASCOM1 -> Triple(0.13f, 0.2f, 0.17f); HomeLook.NASCOM2 -> Triple(0.13f, 0.3f, 0.17f); HomeLook.TK80BS -> Triple(0.06f, 0.3f, 0.13f); HomeLook.H8, HomeLook.H88, HomeLook.H89, HomeLook.H11 -> Triple(0.03f, 0.07f, 0.05f)
            HomeLook.CPC464, HomeLook.CPC6128 -> Triple(0.03f, 0.12f, 0.06f); HomeLook.APPLE2GS -> Triple(0.035f, 0.07f, 0.06f)
            HomeLook.ABC80 -> Triple(0.05f, 0.13f, 0.12f); HomeLook.PCW8256, HomeLook.PCW9512 -> Triple(0.025f, 0.085f, 0.05f); else -> Triple(0.025f, 0.045f, 0.04f)
        }
        val m = r.width() * sd
        u = (r.width() - m * 2) / look.width
        val top = r.top + r.height() * up; val kh = (r.bottom - r.height() * dn - top) / rows.size
        for ((n, row) in rows.withIndex()) {
            var x = r.left + m + look.inset[n] * u
            for (k in row) { k.rect.set(x + u * 0.03f, top + kh * (n + 0.03f), x + (k.units - 0.03f) * u, top + kh * (n + 0.97f)); x += k.units * u }
        }
    }

    private fun placePad(r: RectF) {
        val h = minOf(r.height(), r.width() * 0.62f)
        padBase.set(r.left, r.centerY() - h / 2, r.right, r.centerY() + h / 2)
        val w = padBase.width(); val kh = minOf(h * 0.17f, w * 0.09f); val kw = w * 0.22f; val g = (w * 0.95f - kw * 4) / 3
        for (i in 0..3) { val l = padBase.left + w * 0.025f + (kw + g) * i; small[i].set(l, padBase.bottom - h * 0.04f - kh, l + kw, padBase.bottom - h * 0.04f) }
        val free = small[0].top - padBase.top
        dr = minOf(free * 0.46f, w * 0.23f); dx = padBase.left + maxOf(dr * 1.1f, w * 0.26f); dy = padBase.top + free * 0.52f
        br = minOf(free * 0.27f, w * 0.105f); two.set(padBase.right - w * 0.355f, dy + br * 0.55f); fire.set(padBase.right - w * 0.125f, dy - br * 0.55f)
    }

    // ---- drawing ----
    private fun shade(r: RectF, a: Int, b: Int) { paint.color = Color.BLACK; paint.shader = LinearGradient(0f, r.top, 0f, r.bottom, a, b, Shader.TileMode.CLAMP) }
    private fun slab(cv: Canvas, r: RectF, rad: Float, a: Int, b: Int) { shade(r, a, b); cv.drawRoundRect(r, rad, rad, paint); paint.shader = null }
    private fun fit(cv: Canvas, s: String, r: RectF, size: Float, cy: Float = r.centerY()) {
        text.textSize = size
        val w = text.measureText(s); if (w > r.width() * 0.92f) text.textSize *= r.width() * 0.92f / w
        cv.drawText(s, r.centerX(), cy + text.textSize * 0.36f, text)
    }

    override fun onDraw(cv: Canvas) {
        cv.drawColor(c(col.desk))
        frame.setPixels(px, 0, fw, 0, 0, pw, ph)
        val e = tv.width() * 0.03f
        paint.color = 0x50000000; cv.drawRoundRect(RectF(tv).apply { offset(0f, e * 0.4f) }, e, e, paint)
        if (look == HomeLook.APPLE1) wood(cv, tv, e * 0.4f) else slab(cv, tv, e, c(col.tv), if (look.isCpc || look.drives || look == HomeLook.INTERACT || look == HomeLook.HP86 || look == HomeLook.MICROBEE || look == HomeLook.NASCOM1 || look == HomeLook.TK80BS) c(col.caseB) else c(0xFF141414))
        paint.color = Color.BLACK; cv.drawRoundRect(RectF(screen).apply { inset(-e * 0.35f, -e * 0.35f) }, e * 0.6f, e * 0.6f, paint)
        cv.drawBitmap(frame, Rect(0, 0, pw, ph), screen, smooth)
        drawDeck(cv)
        if (boardOn) drawBoard(cv)
        if (padOn) drawPad(cv)
    }

    private fun drawDeck(cv: Canvas) {
        val rad = deck.height().coerceAtMost(deck.width()) * 0.06f
        slab(cv, deck, rad, if (look == HomeLook.APPLE1) c(0xFF2A2A2B) else c(col.caseA), if (look == HomeLook.APPLE1) c(0xFF161617) else c(col.caseB))
        if (look == HomeLook.ALICE32 || look == HomeLook.ALICE90) { line(cv, 0x30000000, deck.height() * 0.012f); var x = deck.left + deck.width() * 0.01f; while (x < deck.right) { cv.drawLine(x, deck.top, x, deck.top + deck.height() * 0.07f, pen); x += deck.width() * 0.012f } }
        if (look == HomeLook.H8 || look == HomeLook.H11) { cheeks(cv, deck, minOf(board.width(), deck.width()).let { if (it > 0) it else deck.width() } * 0.01f); paint.color = c(0xFF2C3238); cv.drawRect(deck.left, deck.top, deck.right, deck.top + deck.height() * 0.05f, paint) }
        for ((r, s) in listOf(menuKey to "MENU", swapKey to (if (!look.hasPad || boardOn && padOn) "GAMES" else if (keysShown) "PAD" else "KEYS"))) {
            paint.color = c(0xFF1C1C1E); cv.drawRoundRect(r, rad, rad, paint)
            text.color = Color.WHITE; fit(cv, s, r, minOf(r.height() * 0.4f, r.width() * 0.26f))
        }
        val t = cassette; val h = t.height(); val w = t.width(); val on = activity and 3 != 0
        paint.color = c(0xFF101011); cv.drawRoundRect(t, rad, rad, paint)
        if (isDisc) {
            // a drive's front: slot, latch, light, and the disk's label showing in it
            val slot = RectF(t.left + w * 0.05f, t.top + h * 0.52f, t.right - w * 0.05f, t.top + h * 0.66f)
            if (look == HomeLook.APPLE2GS) slab(cv, RectF(t).apply { inset(h * 0.03f, h * 0.03f) }, rad, c(col.caseA), c(col.caseB)) else { paint.color = c(0xFF2E2E30); cv.drawRoundRect(RectF(t).apply { inset(h * 0.05f, h * 0.05f) }, rad, rad, paint) }
            paint.color = Color.BLACK; cv.drawRoundRect(slot, h * 0.03f, h * 0.03f, paint)
            label?.let { s ->
                val l = RectF(t.left + w * 0.08f, t.top + h * 0.12f, t.right - w * 0.08f, slot.centerY())
                paint.color = c(0xFFF4F0E4); cv.drawRoundRect(l, h * 0.03f, h * 0.03f, paint)
                text.color = c(0xFF222222); fit(cv, short(s, l), l, l.height() * 0.62f)
            }
            paint.color = if (activity and 12 != 0) c(0xFFFF3A2C) else c(0xFF5A1A14); cv.drawRoundRect(RectF(t.left + w * 0.06f, t.top + h * 0.76f, t.left + w * 0.06f + h * 0.2f, t.top + h * 0.86f), h * 0.02f, h * 0.02f, paint)
            paint.color = c(0xFF4A4A4E); cv.drawRoundRect(RectF(t.right - w * 0.06f - h * 0.35f, t.top + h * 0.74f, t.right - w * 0.06f, t.top + h * 0.88f), h * 0.03f, h * 0.03f, paint)
            if (label == null) { text.color = if (look == HomeLook.APPLE2GS) c(col.ink) else c(0xFFB8B8B8); fit(cv, "Tap to add a game", RectF(t.left, t.top, t.right, slot.top), h * 0.28f) }
            return
        }
        if (label == null) { text.color = c(0xFFD0D0D0); fit(cv, if (look == HomeLook.APPLE1) "Tap to add a program" else "Tap to add a game", t, h * 0.3f); return }
        val far = (activity shr 8 and 255) / 100f
        slab(cv, RectF(t).apply { inset(h * 0.04f, h * 0.04f) }, rad, c(0xFF55555A), c(0xFF303034))
        val l = RectF(t.left + w * 0.04f, t.top + h * 0.09f, t.right - w * 0.04f, t.top + h * 0.4f); paint.color = c(0xFFF4F0E4); cv.drawRoundRect(l, h * 0.03f, h * 0.03f, paint)
        text.color = c(0xFF222222); fit(cv, short(label!!, l), l, l.height() * 0.72f)
        val y = t.top + h * 0.67f; val full = h * 0.2f; val turn = if (on) System.currentTimeMillis() / 6 % 360 else 0L
        for (i in 0..1) {
            val x = t.centerX() + (if (i == 0) -1 else 1) * minOf(w * 0.17f, h * 0.75f); val much = if (i == 0) 1 - far else far
            paint.color = c(0xFF5B3A2A); cv.drawCircle(x, y, h * 0.1f + (full - h * 0.1f) * much.coerceIn(0f, 1f), paint)
            paint.color = c(0xFFEDE8DA); cv.drawCircle(x, y, h * 0.085f, paint)
            pen.color = c(0xFF24211F); pen.strokeWidth = h * 0.022f
            cv.save(); cv.rotate(-turn.toFloat(), x, y); for (k in 0..2) { cv.rotate(60f, x, y); cv.drawLine(x - h * 0.06f, y, x + h * 0.06f, y, pen) }; cv.restore()
        }
        paint.color = if (activity and 2 != 0) c(0xFFFF3A2C) else if (on) c(0xFF48C84A) else c(0xFF4A4A40); cv.drawCircle(t.right - w * 0.06f, y, h * 0.045f, paint)
        if (on) postInvalidateDelayed(40)
    }
    private fun short(name: String, l: RectF): String {
        var s = name; text.textSize = l.height() * 0.72f
        while (s.length > 5 && text.measureText(s) > l.width() * 1.35f) s = s.dropLast(2) + "…"
        return s
    }

    /** the computer's case round its keyboard, after the photos */
    private fun case(cv: Canvas, rad: Float) {
        val w = board.width(); val h = board.height(); val first = all[0].rect; val last = all.last().rect
        fun plate(by: Float, a: Long) { // the dark opening the keys stand in, row by row
            paint.color = c(a); for (row in rows) cv.drawRect(row[0].rect.left - by, row[0].rect.top - by, row.last().rect.right + by, row[0].rect.bottom + by, paint)
        }
        when (look) {
            HomeLook.ALICE32 -> {
                slab(cv, board, rad * 1.6f, c(col.caseA), c(col.caseB))
                // the ribs over the back, and the black panel with the words
                val top = first.top - h * 0.03f; line(cv, 0x30000000, h * 0.004f)
                for (i in 1..9) { val y = board.top + (top - board.top) * i / 11f; cv.drawLine(board.left + w * 0.02f, y, board.right - w * 0.02f, y, pen) }
                paint.color = c(0xFF17161A); cv.drawRoundRect(RectF(board.left + w * 0.035f, top, board.right - w * 0.035f, board.bottom - h * 0.045f), rad * 0.5f, rad * 0.5f, paint)
            }
            HomeLook.ALICE90 -> {
                // a long hexagon with two corners cut away
                val p = Path().apply { moveTo(board.left + w * 0.05f, board.top); lineTo(board.right - w * 0.012f, board.top); lineTo(board.right, board.top + h * 0.05f); lineTo(board.right, board.bottom - h * 0.2f); lineTo(board.right - w * 0.09f, board.bottom)
                    lineTo(board.left + w * 0.012f, board.bottom); lineTo(board.left, board.bottom - h * 0.05f); lineTo(board.left, board.top + h * 0.13f); close() }
                paint.color = Color.BLACK; paint.shader = LinearGradient(0f, board.top, 0f, board.bottom, c(col.caseA), c(col.caseB), Shader.TileMode.CLAMP); cv.drawPath(p, paint); paint.shader = null
                line(cv, c(0x40FFFFFF), h * 0.008f); cv.drawPath(p, pen)
                plate(u * 0.05f, 0xFF3A0E0F)
            }
            HomeLook.APPLE1 -> { wood(cv, board, rad); plate(u * 0.06f, 0xFF3A2210) }
            HomeLook.ABC80 -> {
                slab(cv, board, rad * 2.2f, c(col.caseA), c(col.caseB))
                // the black grille at the back, the hollow round the keys, and the white line along the front
                val g = RectF(board.left + w * 0.2f, board.top, board.right - w * 0.2f, board.top + h * 0.075f)
                paint.color = c(0xFF14141C); cv.drawRect(g, paint); line(cv, c(0xFF5A5A70), h * 0.004f); for (i in 1..5) cv.drawLine(g.left, g.top + g.height() * i / 6, g.right, g.top + g.height() * i / 6, pen)
                line(cv, 0x28000000, h * 0.012f); cv.drawRoundRect(RectF(board.left + w * 0.025f, first.top - h * 0.03f, board.right - w * 0.025f, last.bottom + h * 0.03f), rad * 2, rad * 2, pen)
                line(cv, c(0xFFFDFCF8), h * 0.008f); val y = board.bottom - h * 0.03f
                cv.drawPath(Path().apply { moveTo(board.left + w * 0.05f, y - h * 0.05f); lineTo(board.left + w * 0.05f, y); lineTo(board.right - w * 0.05f, y); lineTo(board.right - w * 0.05f, y - h * 0.05f) }, pen)
                plate(u * 0.05f, 0xFF15151C)
            }
            HomeLook.PCW8256, HomeLook.PCW9512 -> {
                slab(cv, board, rad, c(col.caseA), c(col.caseB))
                paint.color = if (look == HomeLook.PCW9512) c(0xFF7F8C9C) else c(0xFF2B2E2C)
                val y = board.top + h * 0.018f; cv.drawRect(board.left + w * 0.02f, y, if (look == HomeLook.PCW9512) board.right - w * 0.02f else board.left + w * 0.36f, y + h * 0.042f, paint)
            }
            HomeLook.CPC464, HomeLook.CPC6128 -> {
                // the comb of cooling ribs along the back, the thin line round the name plate and its three coloured bars, the light
                paint.color = c(0xFF37393B); var x = board.left + w * 0.01f; while (x < board.right - w * 0.01f) { cv.drawRect(x, board.top - h * 0.012f, x + w * 0.007f, board.top + h * 0.03f, paint); x += w * 0.0125f }
                slab(cv, board, rad * 0.8f, c(col.caseA), c(col.caseB))
                val p = RectF(first.left, board.top + h * 0.035f, last.right, first.top - h * 0.022f); line(cv, 0x40FFFFFF, h * 0.003f); cv.drawRect(p, pen)
                for ((i, k) in longArrayOf(0xFFD9283A, 0xFF35A55A, 0xFF2F66BE).withIndex()) { paint.color = c(k); val l = p.left + p.width() * (0.62f + 0.045f * i); cv.drawRect(l, p.centerY() - p.height() * 0.16f, l + p.width() * 0.04f, p.centerY() + p.height() * 0.16f, paint) }
                paint.color = c(0xFFFF3A5C); cv.drawCircle(p.right - p.width() * 0.03f, p.centerY(), p.height() * 0.12f, paint)
                plate(u * 0.05f, 0xFF18191A)
            }
            HomeLook.APPLE2GS -> { slab(cv, board, rad * 1.3f, c(col.caseA), c(col.caseB)); line(cv, 0x24000000, h * 0.006f)
                cv.drawRoundRect(RectF(first.left - u * 0.12f, first.top - h * 0.025f, last.right + u * 0.12f, last.bottom + h * 0.025f), rad * 0.6f, rad * 0.6f, pen); plate(u * 0.03f, 0xFFA8A28C) }
            HomeLook.LYNX -> {
                slab(cv, board, rad * 1.6f, c(col.caseA), c(col.caseB))
                // the comb of ribs along the back, the dark name plate with its coloured paw, the fold
                line(cv, 0x60303232, w * 0.004f); var x = board.left + w * 0.04f; while (x < board.right - w * 0.03f) { cv.drawLine(x, board.top + h * 0.01f, x, board.top + h * 0.085f, pen); x += w * 0.0165f }
                val p = RectF(board.left + w * 0.045f, board.top + h * 0.1f, board.left + w * 0.19f, board.top + h * 0.172f); paint.color = c(0xFF17181A); cv.drawRect(p, paint)
                val q = p.height()
                for ((i, k) in longArrayOf(0xFFE8A13A, 0xFFE07A78, 0xFF3FA58C, 0xFFD9384A).withIndex()) { paint.color = c(k); val l = p.right - q * (1.55f - 0.4f * i.coerceAtMost(2) + (if (i == 3) 0.95f else 0f)); val t = p.top + q * floatArrayOf(0.16f, 0.12f, 0.24f, 0.36f)[i]; cv.drawRect(l, t, l + q * 0.24f, t + q * 0.24f, paint) }
                paint.color = c(0xFF2F6FD0); cv.drawRect(p.right - q * 1.35f, p.top + q * 0.5f, p.right - q * 0.95f, p.top + q * 0.9f, paint)
                line(cv, 0x40FFFFFF, h * 0.004f); cv.drawLine(board.left + w * 0.01f, first.top - h * 0.018f, board.right - w * 0.01f, first.top - h * 0.018f, pen)
                plate(u * 0.05f, 0xFF2A2C2C)
            }
            HomeLook.ATOM -> {
                slab(cv, board, rad * 1.4f, c(col.caseA), c(col.caseB))
                val p = RectF(board.left + w * 0.035f, first.top - h * 0.05f, board.right - w * 0.035f, last.bottom + h * 0.035f)
                line(cv, 0x28808060, h * 0.006f); var x = board.left + w * 0.04f; while (x < board.right - w * 0.03f) { cv.drawLine(x, board.top + h * 0.01f, x, p.top - h * 0.012f, pen); cv.drawLine(x, p.bottom + h * 0.012f, x, board.bottom - h * 0.012f, pen); x += w * 0.011f }
                paint.color = c(0xFF1A2030); cv.drawRect(p, paint)
                paint.color = c(0xFF2FA36C); cv.drawRect(last.right + u * 0.4f, last.centerY() + u * 0.1f, last.right + u * 2.2f, last.centerY() + u * 0.16f, paint)
            }
            HomeLook.RX78 -> {
                slab(cv, board, rad, c(col.caseA), c(col.caseB))
                // the three colours of the giant robot it's named after, as bars
                for ((i, k) in longArrayOf(0xFF2F4FA8, 0xFFD8323A, 0xFFF2C230).withIndex()) { paint.color = c(k); cv.drawRect(board.left + w * (0.04f + 0.05f * i), board.top + h * 0.035f, board.left + w * (0.085f + 0.05f * i), board.top + h * 0.085f, paint) }
                line(cv, 0x30000000, h * 0.004f); cv.drawLine(board.left + w * 0.02f, first.top - h * 0.025f, board.right - w * 0.02f, first.top - h * 0.025f, pen); plate(u * 0.05f, 0xFF2A2C32)
            }
            HomeLook.ATARI_ST -> {
                slab(cv, board, rad, c(col.caseA), c(col.caseB))
                // the slanting ribs over the back
                val t = first.top - h * 0.02f; cv.save(); cv.clipRect(board.left + w * 0.03f, board.top + h * 0.01f, board.right - w * 0.03f, t); line(cv, 0x30303020, h * 0.006f)
                var x = board.left - w * 0.2f; while (x < board.right) { cv.drawLine(x, t, x + w * 0.24f, board.top, pen); x += w * 0.014f }; cv.restore()
                paint.color = c(0xFF46D24A); cv.drawRect(board.left + w * 0.03f, board.bottom - h * 0.028f, board.left + w * 0.055f, board.bottom - h * 0.018f, paint)
                for (row in rows.drop(1)) { paint.color = c(0xFF4A483F); cv.drawRect(row[0].rect.left - u * 0.03f, row[0].rect.top - u * 0.02f, row.last().rect.right + u * 0.03f, row[0].rect.bottom + u * 0.02f, paint) }
            }
            HomeLook.CGENIE -> {
                slab(cv, board, rad * 1.2f, c(col.caseA), c(col.caseB))
                // the white back with its round loudspeaker and ribs, and the dark brown panel of the keys
                val t = first.top - h * 0.075f; val x0 = board.right - w * 0.2f; val cy = (board.top + t) / 2
                line(cv, 0x38000000, h * 0.005f); for (i in 0..11) { val x = x0 + w * 0.0125f * i; cv.drawLine(x, board.top + h * 0.01f, x, t - h * 0.01f, pen); cv.drawLine(x, board.bottom - h * 0.065f, x, board.bottom - h * 0.012f, pen) }
                paint.color = c(0xFFE4E4E6); cv.drawCircle(x0 + w * 0.069f, cy, (t - board.top) * 0.36f, paint); cv.drawCircle(x0 + w * 0.069f, cy, (t - board.top) * 0.36f, pen)
                paint.color = c(0xFF3A211C); cv.drawRect(board.left, t, board.right, board.bottom - h * 0.075f, paint)
                for ((i, k) in longArrayOf(0xFF2F57B8, 0xFF2F9E4C, 0xFFF2C22E, 0xFFD8342E).withIndex()) { paint.color = c(k); cv.drawRect(board.left + w * (0.05f + 0.035f * i), cy, board.left + w * (0.08f + 0.035f * i), cy + h * 0.022f, paint) }
                paint.color = c(0xFFFF3A2C); cv.drawCircle(board.left + w * 0.03f, t + h * 0.035f, h * 0.011f, paint)
            }
            HomeLook.C16 -> {
                slab(cv, board, rad * 2.4f, c(col.caseA), c(col.caseB))
                // the grooves along the back, the coloured stripes between them, the red light
                line(cv, 0x60000000, h * 0.006f); for (i in 0..5) { val y = board.top + h * (0.03f + 0.018f * i); cv.drawLine(board.left + w * 0.02f, y, board.right - w * 0.02f, y, pen) }
                rainbow(cv, RectF(board.left + w * 0.16f, board.top + h * 0.045f, board.left + w * 0.25f, board.top + h * 0.085f)); paint.color = c(0xFFD8302A); cv.drawCircle(board.right - w * 0.1f, board.top + h * 0.065f, h * 0.014f, paint)
                plate(u * 0.05f, 0xFF242020)
            }
            HomeLook.PLUS4 -> {
                slab(cv, board, rad * 0.8f, c(col.caseA), c(col.caseB))
                // the comb over the back, the strip with the stripes, and the dark square of the cursor keys
                line(cv, 0x90201E1A.toInt(), w * 0.004f); var x = board.left + w * 0.035f; while (x < board.right - w * 0.1f) { cv.drawLine(x, board.top + h * 0.008f, x, board.top + h * 0.11f, pen); x += w * 0.0125f }
                rainbow(cv, RectF(board.left + w * 0.2f, board.top + h * 0.125f, board.left + w * 0.32f, board.top + h * 0.155f)); plate(u * 0.04f, 0xFF2A2825)
            }
            HomeLook.PET2001, HomeLook.PET4032, HomeLook.CBM8032 -> {
                slab(cv, board, rad * 0.8f, c(col.caseA), c(col.caseB))
                // the black band under the screen
                val p = RectF(board.left + w * 0.03f, board.top + h * 0.035f, board.right - w * 0.03f, board.top + h * 0.13f); paint.color = c(0xFF1B1B1E); cv.drawRect(p, paint); line(cv, 0x30FFFFFF, h * 0.003f); cv.drawRect(p, pen)
                paint.color = c(0xFFE9E7DE); cv.drawRect(p.left + w * 0.03f, p.centerY() - h * 0.008f, p.left + w * 0.16f, p.centerY() + h * 0.008f, paint)
                if (look == HomeLook.PET2001) { // two black plates of small square keys
                    val gapAt = rows[0][11].rect; paint.color = c(0xFF1B1B1E); val m = u * 0.14f
                    cv.drawRect(first.left - m, first.top - m, rows[0][10].rect.right + m, last.bottom + m, paint); cv.drawRect(gapAt.right - m * 0.4f, first.top - m, last.right + m, last.bottom + m, paint)
                } else { paint.color = c(0xFF141416); for (row in rows) for (k in row) if (k.code != HomeLook.GAP) cv.drawRect(RectF(k.rect).apply { inset(-u * 0.05f, -u * 0.05f) }, paint) }
            }
            HomeLook.COMPUCOLOR -> { slab(cv, board, rad * 1.6f, c(col.caseA), c(col.caseB)); paint.color = c(0xFF3A3028); for (row in rows) for (k in row) if (k.code != HomeLook.GAP) cv.drawRect(RectF(k.rect).apply { inset(-u * 0.04f, -u * 0.04f) }, paint) }
            HomeLook.VIP -> {
                slab(cv, board, rad * 0.8f, c(col.caseA), c(col.caseB))
                // eight slots, the lights and the switch in their groove, the lines under the keys
                for (i in 0..7) { val y = board.top + h * (0.13f + 0.09f * i); val x = board.left + w * (0.17f - 0.006f * i); paint.color = c(0xFF10191E); cv.drawRoundRect(RectF(x, y, x + w * 0.1f, y + h * 0.024f), h * 0.012f, h * 0.012f, paint); line(cv, 0x40FFFFFF, h * 0.003f); cv.drawLine(x + h * 0.01f, y + h * 0.028f, x + w * 0.1f - h * 0.01f, y + h * 0.028f, pen) }
                val g = RectF(first.left - u * 0.75f, first.top, first.left - u * 0.3f, last.bottom - h * 0.1f); slab(cv, g, g.width() / 2, c(0xFF1E3844), c(0xFF2C4E5C))
                text.color = Color.WHITE; val ts = minOf(u * 0.24f, g.height() * 0.11f)
                for ((i, n) in listOf("PWR", "Q", "TAPE").withIndex()) { val y = g.top + g.height() * (0.17f + 0.2f * i); paint.color = if (i == 0) c(0xFFFF3030) else c(0xFF5A1818); cv.drawCircle(g.centerX(), y, minOf(u * 0.1f, g.height() * 0.045f), paint); fit(cv, n, RectF(g.left - u * 0.95f, y - u * 0.2f, g.left - u * 0.1f, y + u * 0.2f), ts) }
                for ((i, n) in listOf("RUN", "RESET").withIndex()) { val y = g.bottom - g.height() * (0.24f - 0.14f * i); fit(cv, n, RectF(g.left - u * 0.95f, y - u * 0.2f, g.left - u * 0.1f, y + u * 0.2f), ts) }
                line(cv, c(0xFFD9DCDE), u * 0.09f); cv.drawLine(g.centerX(), g.bottom - g.height() * 0.14f, g.centerX(), g.bottom - g.height() * 0.28f, pen); paint.color = c(0xFFF2F4F5); cv.drawCircle(g.centerX(), g.bottom - g.height() * 0.28f, u * 0.1f, paint)
                val k = RectF(first.left - u * 0.12f, first.top - u * 0.12f, last.right + u * 0.12f, last.bottom + u * 0.12f); paint.color = c(0xFF152A34); cv.drawRoundRect(k, u * 0.1f, u * 0.1f, paint); paint.color = c(0xFFE2E2DC); cv.drawRoundRect(RectF(k).apply { inset(u * 0.07f, u * 0.07f) }, u * 0.08f, u * 0.08f, paint)
                for ((i, n) in listOf("MR", "MW", "TR", "TW").withIndex()) { val q = rows[3][i].rect; fit(cv, n, RectF(q.left, q.bottom + h * 0.03f, q.right, q.bottom + h * 0.1f), h * 0.05f) }
            }
            HomeLook.CREATIVISION -> {
                slab(cv, board, rad * 0.8f, c(col.caseA), c(col.caseB))
                // wooden ends, the slots along the back, the three coloured tiles, the two keypads
                for (x in floatArrayOf(board.left, board.right - w * 0.022f)) { val e = RectF(x, board.top, x + w * 0.022f, board.bottom); slab(cv, e, rad * 0.3f, c(0xFFC79566), c(0xFF8C5E38)) }
                paint.color = c(0xFF08080A); var x = board.left + w * 0.06f; while (x < board.right - w * 0.06f) { cv.drawRect(x, board.top + h * 0.015f, x + w * 0.012f, board.top + h * 0.06f, paint); x += w * 0.024f }
                for ((i, k) in longArrayOf(0xFFE03A2E, 0xFF3FB24E, 0xFF2F86D8).withIndex()) { paint.color = c(k); val l = board.right - w * (0.2f - 0.025f * i); cv.drawRoundRect(RectF(l, board.top + h * 0.09f, l + w * 0.021f, board.top + h * 0.145f), h * 0.01f, h * 0.01f, paint) }
                for (q in listOf(0 to 5, 7 to 12)) { val p = RectF(rows[0][q.first].rect.left, first.top, rows[0][q.second].rect.right, last.bottom).apply { inset(-u * 0.13f, -u * 0.13f) }; paint.color = c(0xFF050506); cv.drawRoundRect(p, u * 0.1f, u * 0.1f, paint); line(cv, 0x40FFFFFF, h * 0.004f); cv.drawRoundRect(p, u * 0.1f, u * 0.1f, pen) }
            }
            HomeLook.DAI -> {
                slab(cv, board, rad * 2f, c(col.caseA), c(col.caseB))
                // the black grille at the back, the green line under the name, the black keyboard
                val g = RectF(board.left + w * 0.3f, board.top, board.right - w * 0.24f, board.top + h * 0.07f); paint.color = c(0xFF1C1A18); cv.drawRect(g, paint); line(cv, c(0xFF55504A), w * 0.003f); var x = g.left + w * 0.01f; while (x < g.right) { cv.drawLine(x, g.top + h * 0.012f, x - w * 0.008f, g.bottom - h * 0.012f, pen); x += w * 0.014f }
                paint.color = c(0xFF1F5A40); cv.drawRect(board.left + w * 0.08f, board.top + h * 0.15f, board.left + w * 0.2f, board.top + h * 0.17f, paint)
                paint.color = c(0xFF1A1714); cv.drawRoundRect(RectF(board.left + w * 0.03f, first.top - h * 0.03f, board.right - w * 0.03f, last.bottom + h * 0.03f), rad, rad, paint)
            }
            HomeLook.ENTERPRISE -> {
                slab(cv, board, rad * 2.2f, c(col.caseA), c(col.caseB))
                // the flat back with its comb at the left, and the clear strip over the function keys
                val t = first.top - h * 0.05f; paint.color = c(0xFF3F4348); cv.drawRect(board.left + w * 0.02f, board.top, board.right - w * 0.02f, t, paint)
                line(cv, c(0xFF1E2023), w * 0.005f); for (i in 0..13) { val x = board.left + w * (0.03f + 0.01f * i); cv.drawLine(x, board.top + h * 0.005f, x, board.top + h * 0.04f, pen) }
                paint.color = c(0xFF777C80); cv.drawRect(first.left, t + h * 0.008f, rows[0][7].rect.right, first.top - h * 0.008f, paint); plate(u * 0.04f, 0xFF202225)
            }
            HomeLook.DRAGON32, HomeLook.DRAGON64 -> {
                slab(cv, board, rad, c(col.caseA), c(col.caseB))
                // the grille at the very back, the broad ribs, the black plate with its colours, the step down to the keys
                paint.color = 0x70303020; cv.drawRect(board.left + w * 0.06f, board.top, board.right - w * 0.06f, board.top + h * 0.018f, paint)
                for (i in 0..6) { val y = board.top + h * (0.05f + 0.019f * i); line(cv, 0x48403820, h * 0.005f); cv.drawLine(board.left, y, board.right, y, pen); line(cv, 0x60FFFFFF, h * 0.004f); cv.drawLine(board.left, y + h * 0.006f, board.right, y + h * 0.006f, pen) }
                val p = RectF(board.left + w * 0.05f, board.top + h * 0.19f, board.left + w * 0.5f, board.top + h * 0.25f); paint.color = c(0xFF15151C); cv.drawRoundRect(p, rad * 0.3f, rad * 0.3f, paint)
                for ((i, q) in longArrayOf(0xFFE8322A, 0xFFF0802A, 0xFFF2D02A, 0xFF35A04A, 0xFF2F86D8).withIndex()) { paint.color = c(q); cv.drawRect(p.left + p.width() * (0.4f + 0.085f * i), p.top + p.height() * 0.3f, p.left + p.width() * (0.47f + 0.085f * i), p.bottom - p.height() * 0.3f, paint) }
                paint.color = c(0xFFE8322A); cv.drawCircle(p.left + p.width() * 0.16f, p.centerY(), p.height() * 0.28f, paint)
                paint.color = 0x22302810; cv.drawRect(board.left, board.top + h * 0.268f, board.right, board.top + h * 0.3f, paint)
                line(cv, 0x40504830, h * 0.003f); cv.drawRoundRect(RectF(board.left + w * 0.03f, first.top - h * 0.022f, board.right - w * 0.03f, last.bottom + h * 0.035f), rad * 0.3f, rad * 0.3f, pen)
                plate(u * 0.06f, 0xFF111118)
            }
            HomeLook.SORCERER -> {
                slab(cv, board, rad * 1.1f, c(col.caseA), c(col.caseB))
                // two black grilles at the back, the blue-black tile on the right, and the slate band that goes round the keys
                for (x in floatArrayOf(0.04f, 0.54f)) { paint.color = c(0xFF151416); cv.drawRoundRect(RectF(board.left + w * x, board.top + h * 0.015f, board.left + w * (x + 0.42f), board.top + h * 0.05f), rad * 0.25f, rad * 0.25f, paint) }
                paint.color = c(0xFF1F2430); cv.drawRoundRect(RectF(board.right - w * 0.22f, board.top + h * 0.068f, board.right - w * 0.08f, board.top + h * 0.165f), rad * 0.2f, rad * 0.2f, paint)
                line(cv, c(0xFFE9E4D6), h * 0.006f); for (i in 0..2) { val y = board.top + h * (0.092f + 0.024f * i); cv.drawLine(board.right - w * 0.2f, y, board.right - w * (0.1f + 0.02f * i), y, pen) }
                paint.color = c(0xFF53566A); cv.drawRoundRect(RectF(board.left + w * 0.015f, board.top + h * 0.18f, board.right - w * 0.015f, board.bottom - h * 0.02f), rad * 0.4f, rad * 0.4f, paint)
                slab(cv, RectF(board.left + w * 0.032f, first.top - h * 0.03f, board.right - w * 0.032f, last.bottom + h * 0.03f), rad * 0.5f, c(0xFFE3D6B6), c(0xFFC9BA96))
                for (row in rows) for (k in row) if (k.code != HomeLook.GAP) { paint.color = c(0xFF2B2418); cv.drawRect(RectF(k.rect).apply { inset(-u * 0.05f, -u * 0.05f) }, paint) }
            }
            HomeLook.FM7, HomeLook.FM77AV -> {
                slab(cv, board, rad * 0.9f, c(col.caseA), c(col.caseB))
                if (look == HomeLook.FM7) {
                    // the mustard back with its ribs and the dark window
                    val b = RectF(board.left + w * 0.012f, board.top, board.right - w * 0.012f, board.top + h * 0.13f); slab(cv, b, rad * 0.4f, c(0xFFD8B94A), c(0xFFB39124))
                    for (i in 0..4) { line(cv, 0x60604808, h * 0.005f); val y = b.top + h * (0.014f + 0.016f * i); cv.drawLine(b.left + w * 0.25f, y, b.right - w * 0.02f, y, pen) }
                    val q = RectF(b.right - w * 0.17f, b.top + h * 0.012f, b.right - w * 0.06f, b.top + h * 0.075f); paint.color = c(0xFF17171B); cv.drawRect(q, paint); paint.color = c(0xFFE0452E); cv.drawCircle(q.centerX(), q.bottom - h * 0.018f, h * 0.007f, paint)
                } else {
                    // the black front of the computer behind its keyboard: two slots and the green switch
                    val b = RectF(board.left, board.top, board.right, board.top + h * 0.12f); slab(cv, b, rad * 0.5f, c(0xFF2C2B2E), c(0xFF161517))
                    for (x in floatArrayOf(0.38f, 0.67f)) { paint.color = c(0xFF050506); cv.drawRect(b.left + w * x, b.top + h * 0.035f, b.left + w * (x + 0.25f), b.top + h * 0.055f, paint); paint.color = c(0xFF3E3D41); cv.drawRect(b.left + w * (x + 0.19f), b.top + h * 0.065f, b.left + w * (x + 0.24f), b.top + h * 0.085f, paint) }
                    paint.color = c(0xFF35B45A); cv.drawRect(b.left + w * 0.04f, b.top + h * 0.06f, b.left + w * 0.1f, b.top + h * 0.09f, paint)
                    // speckled plastic
                    paint.color = 0x30FFFFFF; var n = 7L; for (i in 0..260) { n = n * 1103515245L + 12345L and 0x7fffffffL; val x = board.left + w * (n % 997) / 997f; n = n * 1103515245L + 12345L and 0x7fffffffL; val y = b.bottom + (board.bottom - b.bottom) * (n % 991) / 991f; cv.drawCircle(x, y, h * 0.0022f, paint) }
                }
                for (row in rows) for (k in row) if (k.code != HomeLook.GAP) { paint.color = c(0xFF1F2023); cv.drawRect(RectF(k.rect).apply { inset(-u * 0.05f, -u * 0.05f) }, paint) }
            }
            HomeLook.GALAKSIJA -> {
                slab(cv, board, rad * 0.3f, c(col.caseA), c(col.caseB))
                // the blue-green box with its thin white lines, one round the edge and one that follows the keys
                line(cv, 0xE0FFFFFF.toInt(), h * 0.004f); cv.drawRect(RectF(board).apply { inset(w * 0.014f, h * 0.025f) }, pen)
                paint.color = Color.WHITE; cv.drawRect(board.left + w * 0.06f, board.top + h * 0.085f, board.left + w * 0.24f, board.top + h * 0.1f, paint)
                plate(u * 0.2f, 0xFFFFFFFF); plate(u * 0.17f, 0xFF1C7E99); plate(u * 0.05f, 0xFF12202A)
            }
            HomeLook.JUPITER_ACE -> {
                slab(cv, board, rad * 1.3f, c(col.caseA), c(col.caseB))
                // the red stripes to the edge, and the short ones over the raised middle
                paint.color = c(0xFFD0383E); for (i in 0..6) cv.drawRect(board.left + w * (0.56f - 0.02f * i), board.top + h * (0.035f + 0.018f * i), board.right - w * 0.005f, board.top + h * (0.043f + 0.018f * i), paint)
                line(cv, 0x24000000, h * 0.006f); cv.drawRoundRect(RectF(board.left + w * 0.06f, board.top + h * 0.175f, board.right - w * 0.06f, last.bottom + h * 0.05f), rad, rad, pen)
                for (i in 0..3) cv.drawRect(board.left + w * 0.44f, board.top + h * (0.19f + 0.015f * i), board.left + w * 0.56f, board.top + h * (0.197f + 0.015f * i), paint)
                for (k in all) { paint.color = c(0xFFC9C9C4); cv.drawRoundRect(RectF(k.rect).apply { inset(-u * 0.02f, -u * 0.02f) }, u * 0.1f, u * 0.1f, paint) }
            }
            HomeLook.AQUARIUS -> {
                slab(cv, board, rad * 1.1f, c(col.caseA), c(col.caseB))
                // the ribs of the back, the grey strip, the dark field of the keys, and the cartridge's lid with the green light
                line(cv, c(0xFF6E5A4E), h * 0.006f); for (i in 0..5) { val y = board.top + h * (0.03f + 0.022f * i); cv.drawLine(board.left + w * 0.06f, y, board.right - w * 0.3f, y, pen) }
                slab(cv, RectF(board.right - w * 0.24f, board.top + h * 0.02f, board.right - w * 0.04f, board.top + h * 0.2f), rad * 0.3f, c(0xFF2A2A30), c(0xFF3A332A))
                for ((i, k) in longArrayOf(0xFFE8452E, 0xFFF2C230, 0xFF35A04A).withIndex()) { paint.color = c(k); cv.drawRect(board.right - w * (0.22f - 0.035f * i), board.top + h * 0.155f, board.right - w * (0.19f - 0.035f * i), board.top + h * 0.175f, paint) }
                paint.color = c(0xFF35B04A); cv.drawRect(board.right - w * 0.08f, board.top + h * 0.15f, board.right - w * 0.05f, board.top + h * 0.185f, paint)
                paint.color = c(0xFFC4C4CC); cv.drawRect(board.left + w * 0.03f, board.top + h * 0.215f, board.right - w * 0.03f, first.top - h * 0.03f, paint)
                slab(cv, RectF(board.left + w * 0.03f, first.top - h * 0.05f, board.right - w * 0.03f, board.bottom - h * 0.03f), rad * 0.4f, c(0xFF2A2A32), c(0xFF17171C))
            }
            HomeLook.H8, HomeLook.H11 -> {
                // the pale front between two black cheeks; the H8's own sixteen keys in their black frame, the H11's three switches
                slab(cv, board, rad, c(col.caseA), c(col.caseB)); cheeks(cv, board, w * 0.016f)
                if (look == HomeLook.H8) { val q = RectF(rows[0][0].rect.left - u * 0.08f, rows[0][0].rect.top - u * 0.08f, rows[0].last().rect.right + u * 0.08f, rows[0][0].rect.bottom + u * 0.06f); paint.color = c(0xFF0C0C0D); cv.drawRect(q, paint) }
            }
            HomeLook.INTERACT -> {
                slab(cv, board, rad * 1.1f, c(col.caseA), c(col.caseB))
                // a pale box: the vents behind the keys, two black switches, the loudspeaker's slots, and the white shelf with the black field of the keys
                paint.color = c(0xFF4A4C4C); for (i in 0..19) { val x = board.left + w * (0.06f + 0.021f * i); cv.save(); cv.rotate(20f, x, board.top + h * 0.05f); cv.drawRect(x, board.top + h * 0.03f, x + w * 0.009f, board.top + h * 0.075f, paint); cv.restore() }
                for (i in 0..1) { val x = board.left + w * (0.4f + 0.07f * i); paint.color = c(0xFF17171A); cv.drawRoundRect(RectF(x, board.top + h * 0.115f, x + w * 0.055f, board.top + h * 0.17f), rad * 0.2f, rad * 0.2f, paint); if (i == 0) { paint.color = c(0xFFE0282C); cv.drawCircle(x + w * 0.012f, board.top + h * 0.135f, h * 0.006f, paint) } }
                val q = RectF(board.right - w * 0.34f, board.top + h * 0.03f, board.right - w * 0.05f, board.top + h * 0.175f); line(cv, c(0xFFA9ACAA), h * 0.005f); cv.drawRoundRect(q, rad * 0.3f, rad * 0.3f, pen)
                paint.color = c(0xFF2A2B2C); for (i in 0..16) { val x = q.left + q.width() * (0.06f + 0.053f * i); cv.drawRect(x, q.top + q.height() * 0.14f, x + q.width() * 0.022f, q.bottom - q.height() * 0.14f, paint) }
                slab(cv, RectF(board.left + w * 0.022f, first.top - h * 0.05f, board.right - w * 0.022f, last.bottom + h * 0.055f), rad * 0.5f, c(0xFFF2F3F1), c(0xFFDCDEDC))
                paint.color = c(0xFF0C0C0D); cv.drawRect(board.left + w * 0.042f, first.top - h * 0.018f, board.right - w * 0.042f, last.bottom + h * 0.02f, paint)
            }
            HomeLook.LASER200, HomeLook.VZ200 -> {
                slab(cv, board, rad * 1.6f, c(col.caseA), c(col.caseB))
                // the vents in the raised back at the right, the dark brown field of the rubber keys with the colours over 1 to 8, and the light
                for (i in 0..11) { val x = board.right - w * (0.08f + 0.026f * i); paint.color = c(0x50806030); cv.drawRoundRect(RectF(x, board.top + h * 0.03f, x + w * 0.016f, board.top + h * 0.15f), w * 0.006f, w * 0.006f, paint); paint.color = 0x50FFFFFF; cv.drawRect(x + w * 0.016f, board.top + h * 0.035f, x + w * 0.02f, board.top + h * 0.145f, paint) }
                slab(cv, RectF(board.left + w * 0.03f, board.top + h * 0.185f, board.right - w * 0.03f, board.bottom - h * 0.06f), rad * 0.7f, c(0xFFFFFBF0), c(0xFFE6DBC2))
                paint.color = c(if (look == HomeLook.VZ200) 0xFF3A2A25 else 0xFF4A3B30); cv.drawRoundRect(RectF(board.left + w * 0.042f, board.top + h * 0.2f, board.right - w * 0.042f, board.bottom - h * 0.075f), rad * 0.4f, rad * 0.4f, paint)
                for ((i, k) in longArrayOf(0xFF2E8A56, 0xFFD8D03A, 0xFF2F62C8, 0xFFD8342E, 0xFFEDE6D0, 0xFF3FA8C0, 0xFFB83A8E, 0xFFE0802E).withIndex()) { val r = rows[0][i].rect; paint.color = c(k); cv.drawRect(r.left + r.width() * 0.16f, r.top - h * 0.045f, r.right - r.width() * 0.16f, r.top - h * 0.02f, paint) }
                paint.color = c(0xFFFF4A34); cv.drawCircle(board.right - w * 0.065f, board.top + h * 0.235f, h * 0.009f, paint)
            }
            HomeLook.HP85, HomeLook.HP86 -> {
                slab(cv, board, rad * 1.1f, c(col.caseA), c(col.caseB))
                // the HP-86's black panel under its monitor; the light at the front and the dark plate for the name
                if (look == HomeLook.HP86) { val p = RectF(board.left + w * 0.02f, board.top + h * 0.02f, board.right - w * 0.02f, board.top + h * 0.13f); paint.color = c(0xFFE9DFC0); cv.drawRect(RectF(p).apply { inset(-w * 0.003f, -h * 0.005f) }, paint); paint.color = c(0xFF35312D); cv.drawRect(p, paint); paint.color = c(0xFFF0EBDD); cv.drawRect(p.right - w * 0.05f, p.top + h * 0.035f, p.right - w * 0.03f, p.top + h * 0.075f, paint) }
                paint.color = c(0xFF2A2724); cv.drawRect(board.left + w * 0.03f, board.bottom - h * 0.06f, board.left + w * 0.24f, board.bottom - h * 0.025f, paint); paint.color = c(0xFFF2A82E); cv.drawCircle(board.right - w * 0.24f, board.bottom - h * 0.045f, h * 0.01f, paint)
                for (row in rows) for (k in row) if (k.code != HomeLook.GAP) { paint.color = c(0xFF4A4232); cv.drawRect(RectF(k.rect).apply { inset(-u * 0.04f, -u * 0.04f) }, paint) }
            }
            HomeLook.IBM5100, HomeLook.IBM5110 -> {
                val old = look == HomeLook.IBM5100
                slab(cv, board, rad * 0.8f, c(col.caseA), c(col.caseB))
                // the front over the keys: knob, switches with their words, the red one for the mains, and the slot of the tape; cream on the 5100, black on the 5110
                val p = RectF(board.left + w * 0.02f, board.top + h * 0.025f, board.right - w * 0.02f, first.top - h * 0.06f); paint.color = c(0xFF1B1919); cv.drawRect(p, paint)
                val m = RectF(p.left + p.width() * 0.02f, p.top + p.height() * 0.06f, p.left + p.width() * 0.44f, p.bottom - p.height() * 0.06f); if (old) slab(cv, m, rad * 0.1f, c(0xFFD6C9A4), c(0xFFC0B188))
                val t = RectF(p.left + p.width() * 0.47f, p.top + p.height() * 0.06f, p.right - p.width() * 0.01f, p.bottom - p.height() * 0.06f); if (old) slab(cv, RectF(t.left, t.top, t.right, t.centerY()), rad * 0.1f, c(0xFFD6C9A4), c(0xFFC6B890))
                fun toggle(x: Float, y: Float, k: Long) { val a = p.width() * 0.032f; val b = p.height() * 0.3f; paint.color = c(0xFF26211C); cv.drawRect(x - a * 0.6f, y - b * 0.56f, x + a * 0.6f, y + b * 0.56f, paint); paint.color = c(k); cv.drawRect(x - a * 0.5f, y - b * 0.5f, x + a * 0.5f, y + b * 0.08f, paint); paint.color = c(if (k == 0xFFC22A24) 0xFF7A1410 else 0xFFC9C4B6); cv.drawRect(x - a * 0.5f, y + b * 0.08f, x + a * 0.5f, y + b * 0.5f, paint) }
                paint.color = c(if (old) 0xFFF2EEE2 else 0xFF35302F); cv.drawCircle(m.left + m.width() * 0.13f, m.top + m.height() * 0.3f, p.height() * 0.1f, paint)
                toggle(m.left + m.width() * 0.36f, m.top + m.height() * 0.3f, 0xFFF6F4EC); toggle(m.left + m.width() * 0.36f, m.top + m.height() * 0.74f, 0xFFC22A24)
                paint.color = c(0xFF181616); for (y in floatArrayOf(0.22f, 0.4f)) cv.drawCircle(m.left + m.width() * 0.62f, m.top + m.height() * y, p.height() * 0.035f, paint)
                for (x in if (old) floatArrayOf(0.34f, 0.72f, 0.92f) else floatArrayOf(0.1f, 0.34f, 0.58f, 0.84f)) toggle(t.left + t.width() * x, t.top + t.height() * 0.25f, 0xFFF6F4EC)
                val q = RectF(t.left + t.width() * 0.02f, t.top + t.height() * 0.58f, t.right - t.width() * 0.02f, t.bottom - t.height() * 0.06f); paint.color = c(if (old) 0xFF2E2C2C else 0xFF262223); cv.drawRect(q, paint); if (old) { paint.color = 0x50DDE4EA; cv.drawRect(RectF(q).apply { inset(q.width() * 0.03f, q.height() * 0.2f) }, paint) }
                // the line of small words over the keys
                paint.color = c(if (old) 0xFFCDCBBE else 0xFF3A3434); cv.drawRect(p.left, first.top - h * 0.052f, p.right, first.top - h * 0.02f, paint); line(cv, c(if (old) 0xFF8A8878 else 0xFF8A8280), h * 0.0025f); for (i in 0..11) { val x = first.left + u * (i + 0.1f); cv.drawRect(x, first.top - h * 0.046f, x + u * 0.8f, first.top - h * 0.026f, pen) }
                if (old) plate(u * 0.05f, 0xFF6E6C62) else { paint.color = c(0xFF2C2526); cv.drawRect(board.left + w * 0.02f, first.top - h * 0.018f, board.right - w * 0.02f, last.bottom + h * 0.025f, paint) }
            }
            HomeLook.JR100 -> {
                // a small pale box with a dark field for its keys
                slab(cv, board, rad * 1.2f, c(col.caseA), c(col.caseB)); line(cv, 0x38000000, h * 0.006f); for (i in 0..7) { val y = board.top + h * (0.05f + 0.022f * i); cv.drawLine(board.right - w * 0.36f, y, board.right - w * 0.06f, y, pen) }
                paint.color = c(0xFF8A3A2E); cv.drawRect(board.left + w * 0.06f, board.top + h * 0.2f, board.right - w * 0.06f, board.top + h * 0.215f, paint)
                paint.color = c(0xFF26272B); cv.drawRoundRect(RectF(board.left + w * 0.04f, first.top - h * 0.04f, board.right - w * 0.04f, last.bottom + h * 0.04f), rad * 0.5f, rad * 0.5f, paint)
            }
            HomeLook.JR200 -> {
                slab(cv, board, rad, c(col.caseA), c(col.caseB)); paint.color = c(0xFF2C2F36); cv.drawRect(board.left + w * 0.03f, board.top + h * 0.035f, board.right - w * 0.03f, board.top + h * 0.13f, paint)
                for ((i, k) in longArrayOf(0xFF3A6EC8, 0xFFD8342E, 0xFFB83A8E, 0xFF35A05A, 0xFF3FB0C8, 0xFFE8D23A).withIndex()) { paint.color = c(k); cv.drawRect(board.right - w * (0.24f - 0.028f * i), board.top + h * 0.07f, board.right - w * (0.216f - 0.028f * i), board.top + h * 0.095f, paint) }
                plate(u * 0.06f, 0xFF25272C)
            }
            HomeLook.MTX512 -> {
                // the black metal case: the fold at the back, and the red line under it
                slab(cv, board, rad * 0.5f, c(col.caseA), c(col.caseB)); paint.color = 0x50000000; cv.drawRect(board.left, board.top + h * 0.085f, board.right, board.top + h * 0.095f, paint)
                paint.color = 0x28FFFFFF; cv.drawRect(board.left, board.top + h * 0.095f, board.right, board.top + h * 0.1f, paint); paint.color = c(0xFFC8302C); cv.drawRect(board.left + w * 0.015f, board.top + h * 0.17f, board.right - w * 0.015f, board.top + h * 0.179f, paint)
                for (row in rows) for (k in row) if (k.code != HomeLook.GAP) { paint.color = c(0xFF0A0A0B); cv.drawRect(RectF(k.rect).apply { inset(-u * 0.05f, -u * 0.05f) }, paint) }
            }
            HomeLook.MERITUM -> {
                // the navy blue case on its grey tray, the sunk panel at the back, the hole for the reset
                slab(cv, board, rad * 1.3f, c(0xFFC9CCCE), c(0xFF9EA2A6)); slab(cv, RectF(board.left, board.top, board.right, board.bottom - h * 0.07f), rad * 1.3f, c(col.caseA), c(col.caseB))
                line(cv, 0x50000000, h * 0.005f); cv.drawRoundRect(RectF(board.left + w * 0.1f, board.top + h * 0.045f, board.right - w * 0.1f, board.top + h * 0.215f), rad * 0.3f, rad * 0.3f, pen)
                paint.color = c(0xFFE8EAEC); for (i in 0..8) cv.drawRect(board.right - w * (0.2f - 0.008f * i), board.top + h * 0.085f, board.right - w * (0.195f - 0.008f * i), board.top + h * 0.145f, paint)
                paint.color = c(0xFF0A1420); cv.drawCircle(first.left - u * 0.38f, first.centerY(), u * 0.17f, paint); plate(u * 0.07f, 0xFF0A1226)
            }
            HomeLook.MICROBEE -> {
                // cream at the back with its vents, and the black front the keys stand in
                slab(cv, board, rad * 0.9f, c(col.caseA), c(col.caseB)); paint.color = c(0xFF4A463E); for (i in 0..13) cv.drawRect(board.left + w * (0.36f + 0.02f * i), board.top + h * 0.03f, board.left + w * (0.37f + 0.02f * i), board.top + h * 0.07f, paint)
                slab(cv, RectF(board.left, board.top + h * 0.2f, board.right, board.bottom - h * 0.035f), rad * 0.7f, c(0xFF3A3C40), c(0xFF202124)); plate(u * 0.08f, 0xFF101012)
            }
            HomeLook.MICROTAN -> {
                // the black keyboard, and behind it the front of its rack: the orange line, the two sockets for tapes, a handle at each end
                slab(cv, board, rad * 0.5f, c(col.caseA), c(col.caseB)); val r = RectF(board.left + w * 0.05f, board.top, board.right - w * 0.05f, board.top + h * 0.17f); paint.color = c(0xFF232529); cv.drawRect(r, paint)
                for (x in floatArrayOf(board.left + w * 0.012f, board.right - w * 0.042f)) { paint.color = c(0xFFC4C6C8); cv.drawRoundRect(RectF(x, r.top, x + w * 0.03f, r.bottom), rad * 0.2f, rad * 0.2f, paint); paint.color = c(0xFF232529); cv.drawRect(x + w * 0.01f, r.top + h * 0.025f, x + w * 0.02f, r.bottom - h * 0.025f, paint) }
                line(cv, c(0xFFE0702A), h * 0.007f); cv.drawRoundRect(RectF(r).apply { inset(w * 0.015f, h * 0.018f) }, rad * 0.4f, rad * 0.4f, pen)
                for (i in 0..1) { val x = r.left + w * (0.09f + 0.08f * i); paint.color = c(0xFFD2D4D6); cv.drawCircle(x, r.centerY(), h * 0.034f, paint); paint.color = c(0xFF0C0C0D); cv.drawCircle(x, r.centerY(), h * 0.024f, paint) }
                paint.color = c(0xFFC8302C); cv.drawCircle(board.left + w * 0.06f, last.bottom - h * 0.03f, h * 0.009f, paint)
                for (row in rows) for (k in row) if (k.code != HomeLook.GAP) { paint.color = c(0xFF08090A); cv.drawRect(RectF(k.rect).apply { inset(-u * 0.05f, -u * 0.05f) }, paint) }
            }
            HomeLook.MULTI8 -> {
                // white: the ribs at the back left, the cartridge's smoky window at the right, the blue line under both
                slab(cv, board, rad * 0.8f, c(col.caseA), c(col.caseB)); line(cv, c(0xFFC2BFC2), h * 0.005f); for (i in 0..8) { val y = board.top + h * (0.035f + 0.016f * i); cv.drawLine(board.left + w * 0.04f, y, board.left + w * 0.62f, y, pen) }
                paint.color = c(0xFF35588E); cv.drawRect(board.left + w * 0.03f, board.top + h * 0.185f, board.right - w * 0.03f, board.top + h * 0.195f, paint)
                slab(cv, RectF(board.right - w * 0.35f, board.top + h * 0.015f, board.right - w * 0.04f, board.top + h * 0.18f), rad * 0.2f, c(0xFF3A3C42), c(0xFF17181B)); paint.color = 0x30FFFFFF; cv.drawRect(board.right - w * 0.35f, board.top + h * 0.06f, board.right - w * 0.04f, board.top + h * 0.065f, paint)
                line(cv, c(0xFFB6B3B6), h * 0.004f); cv.drawRect(board.left + w * 0.03f, first.top - h * 0.03f, board.right - w * 0.03f, last.bottom + h * 0.035f, pen); plate(u * 0.05f, 0xFF77787E)
            }
            HomeLook.NASCOM1 -> {
                // the cream case with its grain, the keys low in the middle, the black edge of the screen's box at the back
                slab(cv, board, rad * 1.5f, c(col.caseA), c(col.caseB)); paint.color = c(0xFF17151A); cv.drawRoundRect(RectF(board.left, board.top, board.right, board.top + h * 0.04f), rad * 0.4f, rad * 0.4f, paint)
                paint.color = 0x1C402830; var n = 7L; for (i in 0..220) { n = n * 1103515245L + 12345L and 0x7fffffffL; val x = board.left + w * (n % 997) / 997f; n = n * 1103515245L + 12345L and 0x7fffffffL; val y = board.top + h * (0.05f + 0.93f * (n % 991) / 991f); cv.drawCircle(x, y, h * 0.0035f, paint) }
                plate(u * 0.06f, 0xFF1E1C26)
            }
            HomeLook.NASCOM2 -> {
                // the blue metal case: its lid held by two screws, three lights, the red reset button
                slab(cv, board, rad * 0.3f, c(col.caseA), c(col.caseB)); paint.color = 0x30FFFFFF; cv.drawRect(board.left, board.top, board.right, board.top + h * 0.09f, paint); paint.color = 0x50102840; cv.drawRect(board.left, board.top + h * 0.09f, board.right, board.top + h * 0.1f, paint)
                for (x in floatArrayOf(0.12f, 0.88f)) { paint.color = c(0xFF8E9092); cv.drawCircle(board.left + w * x, board.top + h * 0.05f, h * 0.018f, paint); paint.color = c(0xFFD2D4D6); cv.drawCircle(board.left + w * x, board.top + h * 0.046f, h * 0.012f, paint) }
                for ((i, t) in listOf("HALT", "LOAD", "POWER").withIndex()) { val x = board.left + w * (0.36f + 0.12f * i); paint.color = c(0xFF9AA0A4); cv.drawCircle(x, board.top + h * 0.165f, h * 0.015f, paint); paint.color = c(if (i == 2) 0xFFFF4434 else 0xFF6A1418); cv.drawCircle(x, board.top + h * 0.165f, h * 0.011f, paint); text.color = Color.WHITE; fit(cv, t, RectF(x - w * 0.05f, board.top, x + w * 0.05f, board.bottom), h * 0.026f, board.top + h * 0.21f) }
                paint.color = c(0xFF8E1218); cv.drawCircle(board.right - w * 0.08f, board.top + h * 0.19f, h * 0.034f, paint); paint.color = c(0xFFE0303A); cv.drawCircle(board.right - w * 0.08f, board.top + h * 0.183f, h * 0.031f, paint)
                plate(u * 0.06f, 0xFF10202C)
            }
            HomeLook.TK80BS -> {
                // the case it was sold in as one piece: cream at the back and round the edge, the red front, its key and the recorder's black lid
                slab(cv, board, rad * 1.4f, c(0xFFF2ECDC), c(0xFFD2CAB4)); val r = RectF(board.left + w * 0.025f, board.top + h * 0.09f, board.right - w * 0.025f, board.bottom - h * 0.05f); slab(cv, r, rad * 0.6f, c(col.caseA), c(col.caseB))
                paint.color = c(0xFF1C1A1A); cv.drawRoundRect(RectF(r.right - w * 0.3f, r.top + h * 0.02f, r.right - w * 0.03f, r.top + h * 0.17f), rad * 0.3f, rad * 0.3f, paint); paint.color = c(0xFF3A3838); cv.drawRoundRect(RectF(r.right - w * 0.28f, r.top + h * 0.035f, r.right - w * 0.1f, r.top + h * 0.125f), rad * 0.2f, rad * 0.2f, paint); paint.color = c(0xFF8E8C8A); for (i in 0..4) cv.drawRect(r.right - w * (0.28f - 0.046f * i), r.top + h * 0.14f, r.right - w * (0.245f - 0.046f * i), r.top + h * 0.16f, paint)
                paint.color = c(0xFF17171A); cv.drawRect(r.left + w * 0.03f, r.top + h * 0.03f, r.left + w * 0.1f, r.top + h * 0.15f, paint); paint.color = c(0xFFC6C8CA); cv.drawCircle(r.left + w * 0.065f, r.top + h * 0.09f, h * 0.03f, paint); paint.color = c(0xFF3A3C3E); cv.drawRect(r.left + w * 0.062f, r.top + h * 0.07f, r.left + w * 0.068f, r.top + h * 0.11f, paint)
                plate(u * 0.06f, 0xFF3A120A)
            }
            HomeLook.EXL100 -> {
                slab(cv, board, rad * 0.8f, c(col.caseA), c(col.caseB))
                // the fold along the front, and the computer's ribbed lid behind it with its two switches
                paint.color = 0x22FFFFFF; cv.drawRect(board.left + w * 0.006f, board.bottom - h * 0.075f, board.right - w * 0.006f, board.bottom - h * 0.01f, paint)
                val q = RectF(board.left + w * 0.05f, board.top + h * 0.025f, board.left + w * 0.5f, board.top + h * 0.1f); paint.color = c(0xFFB3A58B); cv.drawRect(q, paint); line(cv, 0x50302818, h * 0.004f); for (n in 1..6) cv.drawLine(q.left, q.top + q.height() * n / 7, q.right, q.top + q.height() * n / 7, pen)
                paint.color = c(0xFF1B1C18); cv.drawRect(board.left + w * 0.56f, board.top + h * 0.045f, board.left + w * 0.8f, board.top + h * 0.08f, paint)
                for ((n, k) in longArrayOf(0xFFF1E8C8, 0xFFF08A2A).withIndex()) { paint.color = c(k); val x = board.right - w * (0.1f - 0.035f * n); cv.drawRect(x, board.top + h * 0.025f, x + w * 0.016f, board.top + h * 0.1f, paint) }
            }
            else -> slab(cv, board, rad, c(col.caseA), c(col.caseB))
        }
    }
    private fun cheeks(cv: Canvas, r: RectF, t: Float) { paint.color = c(0xFF1E2021); cv.drawRect(r.left, r.top, r.left + t, r.bottom, paint); cv.drawRect(r.right - t, r.top, r.right, r.bottom, paint) }
    private fun rainbow(cv: Canvas, r: RectF) { for ((i, k) in longArrayOf(0xFF2F7FC8, 0xFF3FB56A, 0xFFF0D23A, 0xFFEE8A2E, 0xFFD8342E).withIndex()) { paint.color = c(k); cv.drawRect(r.left + r.width() * i / 5, r.top, r.left + r.width() * (i + 0.9f) / 5, r.bottom, paint) } }
    private fun line(@Suppress("UNUSED_PARAMETER") cv: Canvas, color: Int, w: Float) { pen.color = color; pen.strokeWidth = maxOf(1f, w) }
    /** planks of varnished wood */
    private fun wood(cv: Canvas, r: RectF, rad: Float) {
        slab(cv, r, rad, c(col.caseA), c(col.caseB))
        cv.save(); cv.clipRect(r); line(cv, c(0x30502000), minOf(width, height) * 0.0016f)
        val n = 15
        for (i in 0 until n) { val y = r.top + r.height() * (i + 0.5f) / n; val b = r.height() / n * (if (i % 3 == 0) 0.9f else 0.4f)
            cv.drawPath(Path().apply { moveTo(r.left, y); cubicTo(r.left + r.width() * 0.3f, y - b, r.left + r.width() * (0.45f + 0.03f * (i % 5)), y + b, r.right, y - b * 0.3f) }, pen) }
        cv.restore()
    }

    private fun drawBoard(cv: Canvas) {
        val rad = board.width() * 0.014f
        if (look != HomeLook.ALICE90) {
            paint.color = 0x50000000; cv.drawRoundRect(RectF(board).apply { offset(0f, board.height() * 0.014f) }, rad, rad, paint)
        }
        case(cv, rad)
        val words = look == HomeLook.ALICE32
        for (k in all) {
            val held = k.down || k.code in latched || (k.code == HomeLook.LOCK && capitals)
            // the Alice 32 has its words on the case, above flat keys
            val r = if (words) RectF(k.rect).apply { top += height() * 0.24f; inset(u * 0.05f, 0f) } else k.rect
            if (words && k.word.isNotEmpty()) { text.color = Color.WHITE; fit(cv, k.word, RectF(k.rect).apply { bottom = r.top }, k.rect.height() * 0.2f) }
            paint.color = c(0xFF151515); cv.drawRoundRect(r, u * 0.1f, u * 0.1f, paint)
            val d = if (held) r.height() * 0.05f else 0f
            val f = RectF(r.left + u * 0.05f, r.top + r.height() * 0.03f + d, r.right - u * 0.05f, r.bottom - r.height() * (if (words) 0.08f else 0.14f) + d)
            // the CPC 464's keys are red, green and blue
            val bright = look == HomeLook.CPC464
            val red = (bright || look == HomeLook.APPLE1 || look == HomeLook.RX78) && k.tint == 3
            val dyed = tints[k.tint * 100 + look.ordinal] ?: if (k.tint >= 10) tints[9000 + k.tint] else null
            val a = dyed?.first ?: if (red) 0xFFDE2F3C else if (bright && k.tint == 4) 0xFF3DAE62 else if (k.tint != 0) col.tintA else col.keyA
            val b = dyed?.second ?: if (red) 0xFF9A1B26 else if (bright && k.tint == 4) 0xFF257A40 else if (k.tint != 0) col.tintB else col.keyB
            slab(cv, f, u * 0.09f, if (held) c(0xFFE5C65A) else c(a), if (held) c(0xFFC7A63C) else c(b))
            if (k.label.isEmpty()) continue
            text.color = if (held) c(0xFF22221E) else if (dyed != null) c(dyed.third) else if (k.tint != 0) c(col.tintInk) else c(col.ink)
            val s = minOf(u, f.height()); val name = if (look == HomeLook.CPC464 && k.label == "RETURN") "ENTER" else if (k.label == "CTRL" && look == HomeLook.CPC6128) "CONTROL" else k.label
            val main = if (k.top.isNotEmpty()) f.top + f.height() * 0.7f else f.centerY()
            if (k.top.isNotEmpty()) fit(cv, k.top, f, s * (if (k.top.length > 1) 0.26f else 0.38f), f.top + f.height() * 0.27f)
            fit(cv, name, f, s * (if (k.label.length > 1) 0.32f else if (k.top.isNotEmpty()) 0.46f else 0.56f), main)
        }
    }

    private fun drawPad(cv: Canvas) {
        if (!padBase.isEmpty) slab(cv, padBase, padBase.height() * 0.05f, c(col.caseA), c(col.caseB))
        val on = padMask or externalMask; val gold = c(0xFFE5C65A); val dark = c(0xFF1E1E20); val pale = c(0xFFEDEAE0)
        paint.color = dark; cv.drawCircle(dx, dy, dr, paint)
        val a = dr * 0.3f
        paint.color = pale
        cv.drawRoundRect(RectF(dx - a, dy - dr * 0.88f, dx + a, dy + dr * 0.88f), a * 0.35f, a * 0.35f, paint); cv.drawRoundRect(RectF(dx - dr * 0.88f, dy - a, dx + dr * 0.88f, dy + a), a * 0.35f, a * 0.35f, paint)
        for (d in 0..3) {
            val ox = if (d == 2) -1 else if (d == 3) 1 else 0; val oy = if (d == 0) -1 else if (d == 1) 1 else 0
            val r = RectF(dx + ox * dr * 0.6f - a, dy + oy * dr * 0.6f - a, dx + ox * dr * 0.6f + a, dy + oy * dr * 0.6f + a)
            if (on and (1 shl d) != 0) { paint.color = gold; cv.drawRoundRect(r, a * 0.35f, a * 0.35f, paint) }
            text.color = dark; fit(cv, look.nameOf(keys.codes[d]), r, a * 0.9f)
        }
        for ((p, i) in listOf(fire to 4, two to 5)) {
            val h = on and (1 shl i) != 0
            paint.color = dark; cv.drawCircle(p.x, p.y, br * 1.1f, paint)
            paint.color = if (h) gold else if (i == 4) c(col.fire) else c(0xFF5C5A55); cv.drawCircle(p.x, p.y, br, paint)
            pen.color = 0x60FFFFFF; pen.strokeWidth = br * 0.05f; cv.drawCircle(p.x, p.y, br * 0.92f, pen)
            text.color = Color.WHITE; fit(cv, look.nameOf(keys.codes[i]), RectF(p.x - br * 0.85f, p.y - br, p.x + br * 0.85f, p.y + br), br * 0.5f)
        }
        for ((i, s) in (look.small + keys.name).withIndex()) {
            val r = small[i]; val h = r.height()
            paint.color = dark; cv.drawRoundRect(r, h * 0.24f, h * 0.24f, paint)
            paint.color = if (smallAt.containsValue(i)) gold else if (i == 3) c(0xFF3C3A36) else pale; cv.drawRoundRect(RectF(r).apply { inset(h * 0.07f, h * 0.07f) }, h * 0.2f, h * 0.2f, paint)
            text.color = if (i == 3) Color.WHITE else dark; fit(cv, s, r, minOf(h * 0.42f, r.width() * 0.24f))
        }
    }

    // ---- touch ----
    /** what a key sends now, with SHIFT, CTRL and the capitals of the machines that take characters */
    private fun codeNow(k: HomeLook.K): Int {
        if (!look.ascii) return k.code
        val shift = HomeLook.SHIFT in latched || fingers.values.any { it.code == HomeLook.SHIFT }; val ctrl = HomeLook.CTRL in latched || fingers.values.any { it.code == HomeLook.CTRL }
        if (ctrl && k.code in 64..95) return k.code and 31
        if (shift && k.alt != 0) return k.alt
        // ABC 80: small letters, also Ä Ö Å Ü É
        if (look == HomeLook.ABC80 && k.code in 64..94 && capitals == shift) return k.code + 32
        return k.code
    }

    /** works out every key that's held, and sends what changed */
    private fun press() {
        val now = HashSet<Int>(); var j = 0
        val m = padMask or externalMask
        if (look.hasPad) for (i in 0..5) if (m and (1 shl i) != 0) { val k = keys.codes[i]; if (k >= HomeLook.JOY) j = j or (1 shl (k - HomeLook.JOY)) else now += k }
        for (k in fingers.values) if (k.code >= HomeLook.COMBO) { now += 6; now += k.code - HomeLook.COMBO } else if (k.code >= 0) now += sent.getOrPut(k) { codeNow(k) }
        sent.keys.retainAll(fingers.values.toSet())
        if (!look.ascii) now += latched
        if (capitals && lockCode >= 0) now += lockCode
        if (look.hasMouse) { if (mouseHeld) j = j or HomeLook.MOUSE }
        for (i in smallAt.values) if (i < 3) { if (smallCodes[i] >= HomeLook.JOY) j = j or (1 shl (smallCodes[i] - HomeLook.JOY)) else now += smallCodes[i] }
        // letting go first: a slide from one key to the next never holds both
        for (k in down.toList()) if (k !in now) { down.remove(k); onKey?.invoke(k, false) }
        for (k in now) if (down.add(k)) onKey?.invoke(k, true)
        if (j != joy) { joy = j; onJoy?.invoke(j) }
        postInvalidate()
    }
    private fun letGo() { for (k in fingers.values) k.down = false; fingers.clear(); padAt.clear(); smallAt.clear(); latched.clear(); padMask = 0; mouseId = -1; mouseHeld = false; removeCallbacks(holdMouse); press() }

    private fun parts(x: Float, y: Float): Int {
        val ax = x - dx; val ay = y - dy; val d = hypot(ax, ay)
        if (d < dr * 1.25f) {
            if (d < dr * 0.18f) return 0
            return (if (abs(ax) > d * 0.4f) (if (ax > 0) 8 else 4) else 0) or (if (abs(ay) > d * 0.4f) (if (ay > 0) 2 else 1) else 0)
        }
        val a = hypot(x - fire.x, y - fire.y); val b = hypot(x - two.x, y - two.y)
        return if (minOf(a, b) > br * 1.45f) -1 else if (a < b) 16 else 32
    }
    private fun near(r: RectF, x: Float, y: Float) = r.around(x, y, r.height() * 0.08f)
    private fun keyAt(x: Float, y: Float) = if (boardOn) all.firstOrNull { it.rect.around(x, y, u * 0.04f) } else null

    // ---- the mouse: drag over the picture to move it, tap to click, hold still (or put a second finger down) to press its button and drag ----
    private var mouseId = -1; private var mx = 0f; private var my = 0f; private var far = 0f; private var mouseHeld = false; private var second = -1
    private val holdMouse = Runnable { if (mouseId >= 0 && far < width * 0.02f) { mouseHeld = true; performHapticFeedback(HapticFeedbackConstants.LONG_PRESS); press() } }
    private val freeMouse = Runnable { mouseHeld = false; press() }
    private fun mouse(e: MotionEvent): Boolean {
        val i = e.actionIndex; val id = e.getPointerId(i)
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN, MotionEvent.ACTION_POINTER_DOWN -> {
                if (!screen.contains(e.getX(i), e.getY(i))) return false
                removeCallbacks(freeMouse)
                if (mouseId < 0) { mouseId = id; mx = e.getX(i); my = e.getY(i); far = 0f; mouseHeld = false; press(); postDelayed(holdMouse, 380) }
                else if (second < 0) { second = id; removeCallbacks(holdMouse); mouseHeld = true; press() }
                return true
            }
            MotionEvent.ACTION_MOVE -> {
                val n = e.findPointerIndex(mouseId); if (mouseId < 0 || n < 0) return false
                val x = e.getX(n); val y = e.getY(n); far += hypot(x - mx, y - my)
                if (far > width * 0.012f) if (look == HomeLook.ATARI_ST) onMouse?.invoke((x - mx) * pw / screen.width(), (y - my) * ph / screen.height()) else onMouse?.invoke((x - mx) * fw / screen.width(), (y - my) * fh / 2 / screen.height())
                mx = x; my = y
                return e.pointerCount == 1
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_POINTER_UP -> {
                if (id == second) { second = -1; mouseHeld = false; press(); return true }
                if (id != mouseId) return false
                mouseId = -1; second = -1; removeCallbacks(holdMouse)
                if (mouseHeld) { mouseHeld = false; press() } else if (far < width * 0.012f) { mouseHeld = true; press(); postDelayed(freeMouse, 90) }
                return true
            }
        }
        return false
    }

    override fun pictureArea(): RectF = screen
    override fun controlAt(x: Float, y: Float) = near(menuKey, x, y) || near(swapKey, x, y) || cassette.contains(x, y) || keyAt(x, y) != null || padOn && (parts(x, y) >= 0 || small.any { near(it, x, y) })

    override fun onTouchEvent(e: MotionEvent): Boolean {
        if (look.hasMouse && mouse(e)) return true
        val i = e.actionIndex; val id = e.getPointerId(i); val x = e.getX(i); val y = e.getY(i)
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN, MotionEvent.ACTION_POINTER_DOWN -> {
                if (near(menuKey, x, y)) { onMenu?.invoke(); return true }
                if (near(swapKey, x, y)) { if (!look.hasPad || boardOn && padOn) onGames?.invoke() else { keysShown = !keysShown; onKeysShown?.invoke(keysShown) }; return true }
                if (cassette.contains(x, y)) { onGames?.invoke(); return true }
                val k = keyAt(x, y); val s = if (padOn) small.indexOfFirst { near(it, x, y) } else -1
                if (k != null) {
                    tick()
                    if (k.code == HomeLook.LOCK) { capitals = !capitals; if (lockCode >= 0) press(); postInvalidate(); return true }
                    k.down = true; fingers[id] = k
                    if (k.code in look.mods && !latched.remove(k.code)) latched += k.code
                } else if (s == 3) { tick(); onKeys?.invoke(); return true }
                else if (s >= 0) { tick(); smallAt[id] = s }
                else if (padOn) { val p = parts(x, y); if (p >= 0) { tick(); padAt[id] = p } }
                hold()
            }
            MotionEvent.ACTION_MOVE -> {
                for (n in 0 until e.pointerCount) { val p = e.getPointerId(n); val old = padAt[p] ?: continue
                    val v = parts(e.getX(n), e.getY(n)); if (v >= 0 && v != old) { padAt[p] = v; if (v and old.inv() != 0) tick() } }
                hold()
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_POINTER_UP -> {
                fingers.remove(id)?.let { k ->
                    k.down = false
                    if (k.code !in look.mods) latched.clear()        // it was for this key
                    else if (typed) latched -= k.code                // held while others were typed
                    if (fingers.isEmpty()) typed = false
                }
                padAt.remove(id); smallAt.remove(id); hold()
            }
            MotionEvent.ACTION_CANCEL -> letGo()
        }
        return true
    }
    private var typed = false
    private fun hold() {
        if (fingers.values.any { it.code !in look.mods } && fingers.values.any { it.code in look.mods }) typed = true
        padMask = padAt.values.fold(0) { a, v -> a or v }; press()
    }
    private fun tick() { performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP) }

    /** The code for a key of a real keyboard, or -1. */
    fun physicalCode(keyCode: Int, event: KeyEvent): Int {
        val n = if ((look == HomeLook.ATARI_ST || look.ordinal >= HomeLook.CGENIE.ordinal) && keyCode in KeyEvent.KEYCODE_F1..KeyEvent.KEYCODE_F10) "F${keyCode - KeyEvent.KEYCODE_F1 + 1}".let { if (look.isFm) "P$it" else it } else when (keyCode) {
            KeyEvent.KEYCODE_ENTER, KeyEvent.KEYCODE_NUMPAD_ENTER, KeyEvent.KEYCODE_BUTTON_START -> if (look == HomeLook.ALICE32 || look == HomeLook.ALICE90 || look == HomeLook.ENTERPRISE || look == HomeLook.DRAGON32 || look == HomeLook.DRAGON64 || look == HomeLook.GALAKSIJA || look == HomeLook.JUPITER_ACE || look == HomeLook.EXL100 || look == HomeLook.MERITUM || look.isNascom) "ENTER" else if (look == HomeLook.MTX512) "RET" else if (look == HomeLook.AQUARIUS) "RTN" else if (look == HomeLook.HP85 || look == HomeLook.HP86) "END LINE" else if (look.isIbm) "EXECUTE" else "RETURN"
            KeyEvent.KEYCODE_SPACE -> "SPACE"
            KeyEvent.KEYCODE_DEL -> when (look) { HomeLook.EXL100 -> "⌫"; HomeLook.JR100 -> return -1; HomeLook.JR200 -> "RUBOUT"; HomeLook.MERITUM -> "←"; HomeLook.MICROTAN, HomeLook.MULTI8 -> "DEL"; HomeLook.MTX512, HomeLook.MICROBEE, HomeLook.NASCOM1, HomeLook.NASCOM2, HomeLook.TK80BS -> "BS"; HomeLook.INTERACT -> "←"; HomeLook.LASER200, HomeLook.VZ200 -> "M"; HomeLook.HP85, HomeLook.HP86 -> "BACK"; HomeLook.IBM5100, HomeLook.IBM5110 -> "⇐"; HomeLook.H8, HomeLook.H88, HomeLook.H89, HomeLook.H11 -> "BACK SPACE"; HomeLook.DRAGON32, HomeLook.DRAGON64, HomeLook.AQUARIUS -> "←"; HomeLook.SORCERER -> "_"; HomeLook.FM7, HomeLook.FM77AV -> "BS"; HomeLook.GALAKSIJA -> "DEL"; HomeLook.APPLE1 -> "_"; HomeLook.ABC80 -> "←"; HomeLook.PCW8256, HomeLook.PCW9512 -> "← DEL"; HomeLook.CPC464, HomeLook.CPC6128 -> "DEL"; HomeLook.APPLE2GS, HomeLook.LYNX, HomeLook.ATOM -> "DELETE"; HomeLook.RX78 -> "DEL"; HomeLook.ATARI_ST -> "← BACK"; HomeLook.C16, HomeLook.PLUS4, HomeLook.PET2001, HomeLook.PET4032, HomeLook.CBM8032, HomeLook.DAI -> "DEL"; HomeLook.ENTERPRISE -> "ERASE"; HomeLook.CGENIE, HomeLook.COMPUCOLOR, HomeLook.CREATIVISION -> "←"; else -> return 8 }
            KeyEvent.KEYCODE_FORWARD_DEL -> if (look.isCpc) "CLR" else if (look == HomeLook.ATARI_ST) "DEL" else "DEL →"
            KeyEvent.KEYCODE_ALT_LEFT, KeyEvent.KEYCODE_ALT_RIGHT -> if (look.isCpc) "COPY" else if (look == HomeLook.APPLE2GS) "OPTION" else if (look == HomeLook.ATARI_ST) "ALT" else return -1
            KeyEvent.KEYCODE_META_LEFT, KeyEvent.KEYCODE_META_RIGHT -> if (look == HomeLook.APPLE2GS) "APPLE" else return -1
            KeyEvent.KEYCODE_CAPS_LOCK -> if (look.isCpc || look == HomeLook.ATARI_ST) "CAPS" else "LOCK"
            KeyEvent.KEYCODE_SHIFT_LEFT, KeyEvent.KEYCODE_SHIFT_RIGHT -> if (look.ascii) return -1 else "SHIFT"
            KeyEvent.KEYCODE_CTRL_LEFT, KeyEvent.KEYCODE_CTRL_RIGHT -> if (look.ascii) return -1 else if (look.library == "pcw") "ALT" else if (look == HomeLook.AQUARIUS || look == HomeLook.EXL100) "CTL" else if (look == HomeLook.JUPITER_ACE) "SYMBOL" else if (look.isIbm) "CMD" else "CTRL"
            KeyEvent.KEYCODE_ESCAPE, KeyEvent.KEYCODE_BUTTON_SELECT -> when { look.library == "pcw" || look == HomeLook.RX78 -> "STOP"; look.isVz -> "-"; look == HomeLook.HP85 || look == HomeLook.HP86 -> "PAUSE"; look.isIbm -> "ATTN"; look == HomeLook.INTERACT -> "CAPS"; look == HomeLook.MTX512 || look == HomeLook.MICROBEE || look == HomeLook.MICROTAN -> "ESC"; look == HomeLook.JR100 || look.isNascom -> "CTRL"; look == HomeLook.MULTI8 || look == HomeLook.TK80BS -> "STOP"; look == HomeLook.LYNX || look == HomeLook.ATOM || look == HomeLook.ATARI_ST || look == HomeLook.EXL100 || look.isHeath -> "ESC"; look.isCpc || look == HomeLook.APPLE2GS -> "ESC"; look == HomeLook.APPLE1 -> "ESC"; look.ascii -> return 3; look == HomeLook.C16 || look == HomeLook.PLUS4 || look == HomeLook.ENTERPRISE || look == HomeLook.COMPUCOLOR -> "ESC"; look.isPet -> "STOP"; look.isFm -> "ESC"; look == HomeLook.SORCERER -> "STOP"; look == HomeLook.GALAKSIJA -> "BRK"; look == HomeLook.JUPITER_ACE -> return 64; look == HomeLook.AQUARIUS -> return 64; else -> "BREAK" }
            KeyEvent.KEYCODE_TAB -> "TAB"; KeyEvent.KEYCODE_INSERT -> "EXTRA"; KeyEvent.KEYCODE_MOVE_HOME -> if (look.ordinal >= HomeLook.CGENIE.ordinal) "HOME" else "CAN"; KeyEvent.KEYCODE_MOVE_END -> "EXIT"
            KeyEvent.KEYCODE_F1, KeyEvent.KEYCODE_F2 -> if (look.isCpc) "f${keyCode - KeyEvent.KEYCODE_F1 + 1}" else "f1 f2"; KeyEvent.KEYCODE_F3, KeyEvent.KEYCODE_F4 -> if (look.isCpc) "f${keyCode - KeyEvent.KEYCODE_F1 + 1}" else "f3 f4"; KeyEvent.KEYCODE_F5, KeyEvent.KEYCODE_F6 -> if (look.isCpc) "f${keyCode - KeyEvent.KEYCODE_F1 + 1}" else "f5 f6"; KeyEvent.KEYCODE_F7, KeyEvent.KEYCODE_F8 -> if (look.isCpc) "f${keyCode - KeyEvent.KEYCODE_F1 + 1}" else "f7 f8"
            KeyEvent.KEYCODE_F12 -> "RESET"
            KeyEvent.KEYCODE_DPAD_UP -> "↑"; KeyEvent.KEYCODE_DPAD_DOWN -> "↓"; KeyEvent.KEYCODE_DPAD_LEFT -> if (look.isIbm) "⇐" else "←"; KeyEvent.KEYCODE_DPAD_RIGHT -> if (look.isIbm) "⇒" else "→"
            else -> null
        }
        if (n != null) return look.names.firstOrNull { it.first == n }?.second ?: -1
        if (look.ascii) {
            val ch = event.unicodeChar and 0xffff
            if (event.isCtrlPressed) return event.getUnicodeChar(0).let { if (it in 97..122) it and 31 else -1 }
            return when {
                look == HomeLook.ABC80 -> "ÄÖÅÜÉäöåüé".indexOf(ch.toChar()).let { i -> if (i >= 0) intArrayOf(91, 92, 93, 94, 64, 123, 124, 125, 126, 96)[i] else if (ch in 97..122 && !event.isShiftPressed) ch - 32 else if (ch in 32..126) ch else -1 }
                ch in 97..122 -> ch - 32
                ch in 32..95 -> ch
                else -> -1
            }
        }
        val ch = event.getUnicodeChar(0); if (ch <= 0) return -1
        return look.names.firstOrNull { it.first == ch.toChar().uppercaseChar().toString() }?.second ?: -1
    }
}
