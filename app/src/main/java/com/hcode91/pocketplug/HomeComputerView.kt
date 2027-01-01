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
    LYNX("lynx", true, false), ATOM("atom", true, false), RX78("rx78", true, false), ATARI_ST("atarist", true, false, true);
    val isCpc get() = library == "cpc"
    /** its picture is the mouse pad */
    val hasMouse get() = this == APPLE2GS || this == ATARI_ST
    /** the joystick is one of the things its pad can be */
    val hasJoy get() = isCpc || hasMouse || this == RX78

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
    } }
    /** how far each row starts from the left, in keys */
    val inset: FloatArray get() = when (this) {
        ALICE32 -> floatArrayOf(0.7f, 0.95f, 1.15f, 0f, 3.5f); ALICE90 -> floatArrayOf(0.5f, 0f, 0.25f, 0.25f, 3.3f)
        APPLE1 -> floatArrayOf(0f, 0f, 0f, 0.3f, 3f); ABC80 -> floatArrayOf(0.7f, 0f, 0.2f, 0f, 2.3f)
        LYNX -> floatArrayOf(0.95f, 0.9f, 0.6f, 0f, 4.1f); ATOM -> floatArrayOf(0.6f, 0f, 0.1f, 0.5f, 3.3f); RX78 -> floatArrayOf(0.5f, 0f, 0f, 0f, 2.2f); ATARI_ST -> floatArrayOf(0.6f, 0f, 0f, 0f, 0f, 1.7f)
        else -> floatArrayOf(0f, 0f, 0f, 0f, 0f, 0f)
    }
    val width: Float get() = rows.withIndex().maxOf { (i, r) -> inset[i] + r.sumOf { it.units.toDouble() }.toFloat() }
    /** keys that stay down for the next one */
    val mods: Set<Int> get() = when (this) { ALICE32, ALICE90 -> setOf(62, 6); PCW8256, PCW9512 -> setOf(21, 87, 73); CPC464, CPC6128 -> setOf(21, 23); APPLE2GS -> setOf(54, 55, 56, 58); LYNX -> setOf(7, 22); ATOM -> setOf(86, 87); RX78 -> setOf(72, 74); ATARI_ST -> setOf(29, 42, 54, 56); else -> setOf(SHIFT, CTRL) }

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
    } }
    /** the three small keys by the pad */
    val small: List<String> get() = when (this) { ALICE32, ALICE90 -> listOf("1", "O", "N"); ABC80 -> listOf("1", "J", "N"); CPC464, CPC6128, APPLE2GS, ATOM -> listOf("1", "SPACE", "RETURN"); ATARI_ST -> listOf("1", "F1", "RETURN"); RX78 -> listOf("1", "SPACE", "RETURN"); LYNX -> listOf("1", "Y", "N"); else -> listOf("1", "S", "N") }

    /** what the pad presses: up, down, left, right, the big button, the second one; JOY = the joystick instead */
    class Keys(val name: String, val codes: IntArray)
    private fun set(name: String, vararg k: String) = Keys(name, IntArray(6) { codeOf(k[it]) })

    val names: List<Pair<String, Int>> by lazy { rows.flatten().filter { it.code != SHIFT && it.code != CTRL && it.code != LOCK && it.label.isNotEmpty() || it.units > 4 }.map { (if (it.units > 4) "SPACE" else it.label) to it.code }.distinctBy { it.second } }
    fun codeOf(n: String) = names.firstOrNull { it.first == n }?.second ?: 0
    fun nameOf(code: Int) = if (code in JOY..JOY + 5) listOf("↑", "↓", "←", "→", if (isCpc) "FIRE 1" else "FIRE", if (this == ATARI_ST) "RIGHT" else "FIRE 2")[code - JOY] else names.firstOrNull { it.second == code }?.first ?: "?"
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

    companion object {
        const val JOY = 1000; const val SHIFT = -1; const val CTRL = -2; const val LOCK = -3
        /** plus a key of the Alice: that key with CONTROL */
        const val COMBO = 300
        const val MOUSE = 1 shl 8
        fun of(id: String) = when (id) { "alice32" -> ALICE32; "alice90" -> ALICE90; "apple1" -> APPLE1; "abc80" -> ABC80; "pcw9512" -> PCW9512; "cpc464" -> CPC464; "cpc6128" -> CPC6128; "apple2gs", "apple2gsr1" -> APPLE2GS; "lynx48k", "lynx96k", "lynx128k" -> LYNX; "atom" -> ATOM; "rx78" -> RX78; "atarist" -> ATARI_ST; else -> PCW8256 }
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
    private val all = rows.flatten()
    private val latched = HashSet<Int>()
    /** the ABC 80's letters are capitals unless this is off */
    private var capitals = look == HomeLook.ABC80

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
        HomeLook.ATARI_ST -> Colors(0xFFC9C6B8, 0xFFA29F90, 0xFFEAE7DB, 0xFFC6C2B3, 0xFF2C2B28, 0xFFB5B2A3, 0xFF95917F, 0xFF2C2B28, 0xFFDDE0E2, 0xFF6E6B60, 0xFFC4C2B4)
        else -> Colors(0xFFE3E1D6, 0xFFC2BFB2, 0xFFF3F2EA, 0xFFD5D3C8, 0xFF22221E, 0xFFC9C7BB, 0xFFA5A397, 0xFF22221E, 0xFF7C858C, 0xFF3E8E54, 0xFFDBD8CC)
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
        val shape = if (rows.size > 5) 0.6f else if (look == HomeLook.ALICE32) 0.68f else if (rows.size > 4) 0.56f else 0.46f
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
        if (look == HomeLook.APPLE1) wood(cv, tv, e * 0.4f) else slab(cv, tv, e, c(col.tv), if (look.isCpc || look.drives) c(col.caseB) else c(0xFF141414))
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
            else -> slab(cv, board, rad, c(col.caseA), c(col.caseB))
        }
    }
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
            val a = if (red) 0xFFDE2F3C else if (bright && k.tint == 4) 0xFF3DAE62 else if (k.tint != 0) col.tintA else col.keyA
            val b = if (red) 0xFF9A1B26 else if (bright && k.tint == 4) 0xFF257A40 else if (k.tint != 0) col.tintB else col.keyB
            slab(cv, f, u * 0.09f, if (held) c(0xFFE5C65A) else c(a), if (held) c(0xFFC7A63C) else c(b))
            if (k.label.isEmpty()) continue
            text.color = if (held) c(0xFF22221E) else if (k.tint != 0) c(col.tintInk) else c(col.ink)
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
        if (look.hasMouse) { if (capitals && look == HomeLook.APPLE2GS) now += 57; if (mouseHeld) j = j or HomeLook.MOUSE }
        for (i in smallAt.values) if (i < 3) now += smallCodes[i]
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
                    if (k.code == HomeLook.LOCK) { capitals = !capitals; postInvalidate(); return true }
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
        val n = if (look == HomeLook.ATARI_ST && keyCode in KeyEvent.KEYCODE_F1..KeyEvent.KEYCODE_F10) "F${keyCode - KeyEvent.KEYCODE_F1 + 1}" else when (keyCode) {
            KeyEvent.KEYCODE_ENTER, KeyEvent.KEYCODE_NUMPAD_ENTER, KeyEvent.KEYCODE_BUTTON_START -> if (look == HomeLook.ALICE32 || look == HomeLook.ALICE90) "ENTER" else "RETURN"
            KeyEvent.KEYCODE_SPACE -> "SPACE"
            KeyEvent.KEYCODE_DEL -> when (look) { HomeLook.APPLE1 -> "_"; HomeLook.ABC80 -> "←"; HomeLook.PCW8256, HomeLook.PCW9512 -> "← DEL"; HomeLook.CPC464, HomeLook.CPC6128 -> "DEL"; HomeLook.APPLE2GS, HomeLook.LYNX, HomeLook.ATOM -> "DELETE"; HomeLook.RX78 -> "DEL"; HomeLook.ATARI_ST -> "← BACK"; else -> return 8 }
            KeyEvent.KEYCODE_FORWARD_DEL -> if (look.isCpc) "CLR" else if (look == HomeLook.ATARI_ST) "DEL" else "DEL →"
            KeyEvent.KEYCODE_ALT_LEFT, KeyEvent.KEYCODE_ALT_RIGHT -> if (look.isCpc) "COPY" else if (look == HomeLook.APPLE2GS) "OPTION" else if (look == HomeLook.ATARI_ST) "ALT" else return -1
            KeyEvent.KEYCODE_META_LEFT, KeyEvent.KEYCODE_META_RIGHT -> if (look == HomeLook.APPLE2GS) "APPLE" else return -1
            KeyEvent.KEYCODE_CAPS_LOCK -> if (look.isCpc || look == HomeLook.ATARI_ST) "CAPS" else "LOCK"
            KeyEvent.KEYCODE_SHIFT_LEFT, KeyEvent.KEYCODE_SHIFT_RIGHT -> if (look.ascii) return -1 else "SHIFT"
            KeyEvent.KEYCODE_CTRL_LEFT, KeyEvent.KEYCODE_CTRL_RIGHT -> if (look.ascii) return -1 else if (look.library == "pcw") "ALT" else "CTRL"
            KeyEvent.KEYCODE_ESCAPE, KeyEvent.KEYCODE_BUTTON_SELECT -> when { look.library == "pcw" || look == HomeLook.RX78 -> "STOP"; look == HomeLook.LYNX || look == HomeLook.ATOM || look == HomeLook.ATARI_ST -> "ESC"; look.isCpc || look == HomeLook.APPLE2GS -> "ESC"; look == HomeLook.APPLE1 -> "ESC"; look.ascii -> return 3; else -> "BREAK" }
            KeyEvent.KEYCODE_TAB -> "TAB"; KeyEvent.KEYCODE_INSERT -> "EXTRA"; KeyEvent.KEYCODE_MOVE_HOME -> "CAN"; KeyEvent.KEYCODE_MOVE_END -> "EXIT"
            KeyEvent.KEYCODE_F1, KeyEvent.KEYCODE_F2 -> if (look.isCpc) "f${keyCode - KeyEvent.KEYCODE_F1 + 1}" else "f1 f2"; KeyEvent.KEYCODE_F3, KeyEvent.KEYCODE_F4 -> if (look.isCpc) "f${keyCode - KeyEvent.KEYCODE_F1 + 1}" else "f3 f4"; KeyEvent.KEYCODE_F5, KeyEvent.KEYCODE_F6 -> if (look.isCpc) "f${keyCode - KeyEvent.KEYCODE_F1 + 1}" else "f5 f6"; KeyEvent.KEYCODE_F7, KeyEvent.KEYCODE_F8 -> if (look.isCpc) "f${keyCode - KeyEvent.KEYCODE_F1 + 1}" else "f7 f8"
            KeyEvent.KEYCODE_F12 -> "RESET"
            KeyEvent.KEYCODE_DPAD_UP -> "↑"; KeyEvent.KEYCODE_DPAD_DOWN -> "↓"; KeyEvent.KEYCODE_DPAD_LEFT -> "←"; KeyEvent.KEYCODE_DPAD_RIGHT -> "→"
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
