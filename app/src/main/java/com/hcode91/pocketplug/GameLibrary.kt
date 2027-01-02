package com.hcode91.pocketplug

import android.content.Context
import java.io.File

/**
 * Where each machine's games are kept: a console's cartridges, the shared disk
 * libraries of the Apple II, Atari, BBC and Commodore 64 machines, and the Palm apps waiting to
 * go onto a Zodiac's SD card (with a list of the apps put on it).
 */
object GameLibrary {

    val appleExts = setOf("woz", "nib", "dsk", "do", "po", "2mg")
    val atariExts = setOf("atr", "atx", "xfd", "xex", "car", "cas")
    val bbcExts = setOf("ssd", "dsd", "uef")

    val c64Exts = C64Games.EXTS
    val electronExts = C64Games.ELK_DISKS + C64Games.ELK_TAPES

    /** Where a machine's games live: one disk library shared by every model of a computer, or the machine's own. */
    fun libraryOf(m: MachineDef): String? = when {
        m.skin == Skin.APPLE2 -> "apple2"
        m.skin == Skin.ATARI_XL -> "atari8"
        m.skin == Skin.BBC -> "bbcmicro"
        m.skin == Skin.C64 -> "c64"
        m.skin == Skin.C128 -> "c128"
        m.skin == Skin.ACORN_ELECTRON -> "electron"
        m.skin == Skin.HOME_COMPUTER -> HomeLook.of(m.id).library
        m.skin == Skin.PALM -> "palm"
        m.skin == Skin.CALCULATOR -> if (m.id == "hp49g") "hp49" else "hp48"
        m.skin == Skin.MSX_HOME -> "msx"
        m.skin == Skin.ZODIAC -> "zodiac_${m.id}"
        m.skin == Skin.ARDUBOY -> "cart_arduboy"
        m.media == MediaKind.CARTRIDGE -> "cart_${m.id}"
        else -> null
    }

    /** The folder of a shared disk library (the same ones the machines' disk menus use). */
    fun diskDir(ctx: Context, lib: String) = File(ctx.filesDir, lib).apply { mkdirs() }
    fun extsOf(lib: String): Set<String> = when (lib) {
        "apple2" -> appleExts; "atari8" -> atariExts; "bbcmicro" -> bbcExts; "c64", "c128" -> c64Exts; "electron" -> electronExts; "msx" -> C64Games.MSX_EXTS; "alice", "apple1", "abc80", "pcw", "cpc", "iigs", "lynx", "atom", "rx78", "atarist", "cgenie", "c16", "pet", "compclr2", "vip", "crvision", "dai", "ep", "dragon", "sorcerer", "fm7", "galaxy", "jupace", "aquarius", "exl100", "interact", "vz200", "hp85", "hp86", "ibm5100", "heath", "h11", "jr100", "jr200", "mtx", "meritum", "microbee", "microtan", "multi8", "nascom", "tk80bs" -> C64Games.homeExts(lib); else -> emptySet()
    }

    // ---- Zodiac: Palm apps wait in a folder until the machine next starts, then go onto its card ----
    fun zodiacPending(ctx: Context, m: MachineDef) = File(ctx.filesDir, "disks/${m.id}/pending").apply { mkdirs() }
    private fun zodiacList(ctx: Context, m: MachineDef) = File(ctx.filesDir, "disks/${m.id}/games.txt")
    fun zodiacAdd(ctx: Context, m: MachineDef, title: String, fileName: String) {
        val f = zodiacList(ctx, m).apply { parentFile?.mkdirs() }
        val lines = if (f.exists()) f.readLines() else emptyList()
        if (lines.none { it.substringAfter('\t') == fileName }) f.appendText("$title\t$fileName\n")
    }
    fun zodiacClear(ctx: Context, m: MachineDef) { zodiacList(ctx, m).delete() }

    /** A Palm database's own name (the first 32 bytes of a .prc / .pdb), or null if it isn't one. */
    fun palmName(head: ByteArray): String? {
        if (head.size < 78) return null
        val n = head.indexOfFirst { it == 0.toByte() }.let { if (it in 1..31) it else return null }
        val s = String(head, 0, n, Charsets.ISO_8859_1).trim()
        return s.takeIf { it.isNotEmpty() && it.all { c -> c >= ' ' } }
    }
    fun palmType(head: ByteArray) = if (head.size >= 68) String(head, 60, 4, Charsets.ISO_8859_1) else ""
    fun palmCreator(head: ByteArray) = if (head.size >= 68) String(head, 64, 4, Charsets.ISO_8859_1) else ""
}
