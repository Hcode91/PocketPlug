package com.hcode91.pocketplug

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import java.io.File

/**
 * The games installed for each machine, for the list under its tile: a console's
 * cartridges (copied or left in the user's folder), the shared disk libraries of
 * the Apple II, Atari and BBC machines, and the Palm apps put on a Zodiac's SD card.
 * Each game has a picture: its box art when one was found online (see [Covers]),
 * otherwise the screen as it was when the game was last left.
 */
object GameLibrary {

    class Game(val title: String, val file: File, val key: String, val cart: Boolean)

    val appleExts = setOf("woz", "nib", "dsk", "do", "po", "2mg")
    val atariExts = setOf("atr", "atx", "xfd", "xex", "car", "cas")
    val bbcExts = setOf("ssd", "dsd", "uef")

    /** Where a machine's games live: one disk library shared by every model of a computer, or the machine's own. */
    fun libraryOf(m: MachineDef): String? = when {
        m.skin == Skin.APPLE2 -> "apple2"
        m.skin == Skin.ATARI_XL -> "atari8"
        m.skin == Skin.BBC -> "bbcmicro"
        m.skin == Skin.ZODIAC -> "zodiac_${m.id}"
        m.media == MediaKind.CARTRIDGE -> "cart_${m.id}"
        else -> null
    }

    /** The folder of a shared disk library (the same ones the machines' disk menus use). */
    fun diskDir(ctx: Context, lib: String) = File(ctx.filesDir, lib).apply { mkdirs() }
    fun extsOf(lib: String): Set<String> = when (lib) {
        "apple2" -> appleExts; "atari8" -> atariExts; "bbcmicro" -> bbcExts; else -> emptySet()
    }

    // ---- Zodiac: Palm apps wait in a folder until the machine next starts, then go onto its card ----
    fun zodiacPending(ctx: Context, m: MachineDef) = File(ctx.filesDir, "disks/${m.id}/pending").apply { mkdirs() }
    private fun zodiacList(ctx: Context, m: MachineDef) = File(ctx.filesDir, "disks/${m.id}/games.txt")
    fun zodiacAdd(ctx: Context, m: MachineDef, title: String, fileName: String) {
        val f = zodiacList(ctx, m).apply { parentFile?.mkdirs() }
        val lines = if (f.exists()) f.readLines() else emptyList()
        if (lines.none { it.substringAfter('\t') == fileName }) f.appendText("$title\t$fileName\n")
    }
    /** The apps on the card, and those waiting to go on it (named by file until then). */
    private fun zodiacGames(ctx: Context, m: MachineDef): List<Game> {
        val f = zodiacList(ctx, m)
        val on = if (!f.exists()) emptyList() else f.readLines().filter { it.isNotBlank() }.map { l ->
            val name = l.substringAfter('\t', l)
            Game(l.substringBefore('\t'), File(name), name, false)
        }
        val waiting = (zodiacPending(ctx, m).listFiles() ?: emptyArray())
            .filter { it.isFile && (it.extension.equals("prc", true) || it.extension.equals("zip", true)) }
            .map { Game(it.nameWithoutExtension, it, it.name, false) }
        return (on + waiting).sortedBy { it.title.lowercase() }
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

    /** How many games a machine has, without reading any of them (for its tile). */
    fun count(ctx: Context, m: MachineDef): Int {
        val lib = libraryOf(m) ?: return 0
        return when {
            lib.startsWith("cart_") -> (RomStore.cartDir(ctx, m).listFiles() ?: emptyArray()).count { it.isFile }
            lib.startsWith("zodiac_") -> zodiacGames(ctx, m).size
            else -> (diskDir(ctx, lib).listFiles() ?: emptyArray()).count { it.isFile && it.extension.lowercase() in extsOf(lib) }
        }
    }

    /** The machine's games, by title (reads cartridges to name them: call it off the main thread). */
    fun games(ctx: Context, m: MachineDef): List<Game> {
        val lib = libraryOf(m) ?: return emptyList()
        return when {
            lib.startsWith("cart_") -> RomStore.listCarts(ctx, m).map { Game(it.title, it.file, it.file.name, true) }
            lib.startsWith("zodiac_") -> zodiacGames(ctx, m)
            else -> (diskDir(ctx, lib).listFiles() ?: emptyArray()).filter { it.isFile && it.extension.lowercase() in extsOf(lib) }
                .map { Game(it.nameWithoutExtension, it, it.name, false) }.sortedBy { it.title.lowercase() }
        }
    }

    private fun safe(s: String) = s.replace(Regex("[^A-Za-z0-9._()-]"), "_")
    private fun picDir(ctx: Context, m: MachineDef) = File(ctx.filesDir, "covers/${libraryOf(m) ?: m.id}").apply { mkdirs() }
    fun coverFile(ctx: Context, m: MachineDef, key: String) = File(picDir(ctx, m), "box_${safe(key)}.png")
    fun shotFile(ctx: Context, m: MachineDef, key: String) = File(picDir(ctx, m), "shot_${safe(key)}.png")
    fun customFile(ctx: Context, m: MachineDef, key: String) = File(picDir(ctx, m), "own_${safe(key)}.png")
    /** The picture to show: the user's own, else box art, else the last screen, else none yet. */
    fun picture(ctx: Context, m: MachineDef, g: Game): File? =
        customFile(ctx, m, g.key).takeIf { it.exists() } ?: coverFile(ctx, m, g.key).takeIf { it.exists() }
            ?: shotFile(ctx, m, g.key).takeIf { it.exists() }

    /** Saves a picture the user picked as a game's cover (scaled down to list size). */
    fun setCustom(ctx: Context, m: MachineDef, key: String, uri: android.net.Uri) {
        val opts = android.graphics.BitmapFactory.Options().apply { inJustDecodeBounds = true }
        ctx.contentResolver.openInputStream(uri)?.use { android.graphics.BitmapFactory.decodeStream(it, null, opts) }
        if (opts.outWidth <= 0) throw java.io.IOException("not a picture")
        var sample = 1
        while (maxOf(opts.outWidth, opts.outHeight) / (sample * 2) >= 600) sample *= 2
        val b = ctx.contentResolver.openInputStream(uri)?.use {
            android.graphics.BitmapFactory.decodeStream(it, null, android.graphics.BitmapFactory.Options().apply { inSampleSize = sample })
        } ?: throw java.io.IOException("not a picture")
        val scale = minOf(1f, 400f / maxOf(b.width, b.height))
        val s = if (scale < 1f) Bitmap.createScaledBitmap(b, (b.width * scale).toInt().coerceAtLeast(1), (b.height * scale).toInt().coerceAtLeast(1), true) else b
        val out = customFile(ctx, m, key)
        val tmp = File(out.path + ".part")
        tmp.outputStream().use { s.compress(Bitmap.CompressFormat.PNG, 100, it) }
        if (!tmp.renameTo(out)) throw java.io.IOException("can't save the picture")
    }

    /** Starts a game: a cartridge goes in at power on, a disk is booted, a Zodiac shows its launcher. */
    fun intent(ctx: Context, m: MachineDef, g: Game): Intent {
        val i = Intent(ctx, EmulatorActivity::class.java).putExtra("machine", m.id)
        if (g.cart) i.putExtra("cart", g.file.absolutePath).putExtra("title", g.title)
        else if (!(libraryOf(m) ?: "").startsWith("zodiac_")) i.putExtra("disk", g.file.absolutePath)
        if (!(libraryOf(m) ?: "").startsWith("zodiac_")) i.putExtra("shot", shotFile(ctx, m, g.key).absolutePath)
        return i
    }

    /** Saves the last screen of a game as its picture (scaled down; pixels are the core's 0xRRGGBB). */
    fun saveShot(pixels: IntArray, w: Int, h: Int, out: File) {
        if (w <= 0 || h <= 0 || pixels.size < w * h) return
        // a blank screen says nothing about the game
        val first = pixels[0] and 0xffffff
        if ((0 until w * h step 97).all { pixels[it] and 0xffffff == first }) return
        val px = IntArray(w * h) { pixels[it] or 0xff000000.toInt() }
        val b = Bitmap.createBitmap(px, w, h, Bitmap.Config.ARGB_8888)
        val scale = minOf(1f, 320f / w)
        val s = if (scale < 1f) Bitmap.createScaledBitmap(b, (w * scale).toInt().coerceAtLeast(1), (h * scale).toInt().coerceAtLeast(1), true) else b
        out.parentFile?.mkdirs()
        val tmp = File(out.path + ".part")
        tmp.outputStream().use { s.compress(Bitmap.CompressFormat.PNG, 100, it) }
        tmp.renameTo(out)
    }
}
