package com.hcode91.pocketplug

import android.content.Context
import android.net.Uri
import org.apache.commons.compress.archivers.sevenz.SevenZFile
import java.io.File
import java.io.FileOutputStream
import java.io.InputStream
import java.util.zip.CRC32
import java.util.zip.ZipInputStream

/** Stores imported ROM sets under files/roms/<machine>/ and save states under files/states/. */
object RomStore {

    data class ImportResult(val found: List<String>, val missing: List<String>, val badCrc: List<String>)

    fun romDir(ctx: Context, m: MachineDef) = File(ctx.filesDir, "roms/${m.id}").apply { mkdirs() }
    fun romFile(ctx: Context, m: MachineDef, spec: RomSpec) = File(romDir(ctx, m), spec.name)
    fun stateFile(ctx: Context, m: MachineDef, slot: Int = 0) =
        File(ctx.filesDir, "states").apply { mkdirs() }.let { File(it, "${m.id}_$slot.state") }

    fun isReady(ctx: Context, m: MachineDef) = m.roms.filter { !it.optional }.all { onPhone(ctx, m, it) || it.name in cloudHas(ctx, m) }

    /** the file is on the phone (imported, or linked in the user's folder) */
    fun onPhone(ctx: Context, m: MachineDef, spec: RomSpec): Boolean {
        val f = romFile(ctx, m, spec)
        return linkOf(ctx, m, spec) != null || (if (spec.size == RomSpec.ANY_SIZE) f.length() > 0 else f.length() == spec.size)
    }

    // ---- files kept in the cloud (see Cloud): roms/<id>/cloud.txt, "ref <ref>" and "has <file>" lines ----

    private fun cloudFile(ctx: Context, m: MachineDef) = File(romDir(ctx, m), "cloud.txt")
    private fun cloudLines(ctx: Context, m: MachineDef): List<String> =
        cloudFile(ctx, m).takeIf { it.exists() }?.readLines() ?: emptyList()
    fun cloudRefs(ctx: Context, m: MachineDef) = cloudLines(ctx, m).filter { it.startsWith("ref ") }.map { it.removePrefix("ref ") }
    fun cloudHas(ctx: Context, m: MachineDef) = cloudLines(ctx, m).filter { it.startsWith("has ") }.map { it.removePrefix("has ") }.toSet()
    fun setCloud(ctx: Context, m: MachineDef, refs: List<String>, has: Collection<String>) {
        if (refs.isEmpty()) { cloudFile(ctx, m).delete(); return }
        cloudFile(ctx, m).writeText((refs.map { "ref $it" } + has.map { "has $it" }).joinToString("\n", postfix = "\n"))
    }
    /** the set's files that only the cloud has: fetched when the machine starts */
    fun cloudOnly(ctx: Context, m: MachineDef): List<RomSpec> {
        val has = cloudHas(ctx, m)
        return m.roms.filter { it.name in has && !onPhone(ctx, m, it) }
    }

    // ---- files left in the user's folder (big ones), read through their document URI ----

    private fun linkFile(ctx: Context, m: MachineDef, spec: RomSpec) = File(romDir(ctx, m), spec.name + ".link")
    /** The ROM files to hand the core: every required one, and the optional ones that are there. */
    fun present(ctx: Context, m: MachineDef): List<RomSpec> {
        val cloud = cloudHas(ctx, m)
        return m.roms.filter { !it.optional || linkOf(ctx, m, it) != null || romFile(ctx, m, it).length() > 0 || it.name in cloud }
    }

    fun linkOf(ctx: Context, m: MachineDef, spec: RomSpec): Uri? =
        linkFile(ctx, m, spec).takeIf { it.exists() }?.readText()?.trim()?.let { Uri.parse(it) }
    fun link(ctx: Context, m: MachineDef, spec: RomSpec, uri: Uri) {
        romFile(ctx, m, spec).delete()
        linkFile(ctx, m, spec).writeText(uri.toString())
    }
    fun unlink(ctx: Context, m: MachineDef, spec: RomSpec) { linkFile(ctx, m, spec).delete() }

    fun delete(ctx: Context, m: MachineDef) { romDir(ctx, m).deleteRecursively() }

    /**
     * Imports a ROM set from a .zip, .7z or a raw ROM file. Files are matched by
     * name first, then by size. Runs on a background thread.
     */
    fun import(ctx: Context, m: MachineDef, uri: Uri, progress: (String) -> Unit): ImportResult {
        val tmp = File(ctx.cacheDir, "import.tmp")
        progress("Copying file…")
        ctx.contentResolver.openInputStream(uri).use { input ->
            requireNotNull(input) { "Could not open the selected file" }
            FileOutputStream(tmp).use { input.copyTo(it, 1 shl 20) }
        }
        try {
            val magic = ByteArray(6)
            tmp.inputStream().use { it.read(magic) }
            val found = mutableSetOf<String>()

            fun take(entryName: String, size: Long, stream: InputStream) {
                val base = entryName.substringAfterLast('/').substringAfterLast('\\')
                // sets that come as a zip of zips (a machine and its devices)
                if (base.endsWith(".zip", true) && (size == -1L || size in 1..(64L shl 20))) {
                    val inner = stream.readBytes()
                    ZipInputStream(inner.inputStream()).use { z ->
                        var e = z.nextEntry
                        while (e != null) { if (!e.isDirectory) take(e.name, e.size, z); e = z.nextEntry }
                    }
                    return
                }
                // small files: match by checksum first, so look-alike sizes don't land in the wrong slot
                if (size == -1L || size in 0..(64L shl 20)) {
                    val bytes = stream.readBytes()
                    val crc = java.util.zip.CRC32().apply { update(bytes) }.value
                    val spec = m.roms.firstOrNull { it.crc == crc && it.size == bytes.size.toLong() && it.name !in found }
                        ?: m.roms.firstOrNull { it.name.equals(base, true) && it.name !in found }
                        ?: m.roms.filter { it.size == bytes.size.toLong() && it.name !in found }.singleOrNull()
                        ?: return
                    progress("Extracting ${spec.name}…")
                    unlink(ctx, m, spec)
                    romFile(ctx, m, spec).writeBytes(bytes)
                    found += spec.name
                    return
                }
                val spec = m.roms.firstOrNull { it.name.equals(base, true) && it.name !in found }
                    ?: m.roms.firstOrNull { it.size == size && it.name !in found }
                    ?: return
                progress("Extracting ${spec.name}…")
                unlink(ctx, m, spec)
                FileOutputStream(romFile(ctx, m, spec)).use { stream.copyTo(it, 1 shl 20) }
                found += spec.name
            }

            when {
                magic[0] == 'P'.code.toByte() && magic[1] == 'K'.code.toByte() -> {
                    ZipInputStream(tmp.inputStream().buffered()).use { zip ->
                        var e = zip.nextEntry
                        while (e != null) {
                            if (!e.isDirectory) take(e.name, e.size, zip)
                            e = zip.nextEntry
                        }
                    }
                }
                magic.contentEquals(byteArrayOf(0x37, 0x7a, 0xbc.toByte(), 0xaf.toByte(), 0x27, 0x1c)) -> {
                    SevenZFile.builder().setFile(tmp).get().use { z ->
                        var e = z.nextEntry
                        while (e != null) {
                            if (!e.isDirectory) take(e.name, e.size, z.getInputStream(e))
                            e = z.nextEntry
                        }
                    }
                }
                else -> {
                    // A bare ROM file: accept it if it fits one of the set's files
                    var name = queryName(ctx, uri) ?: "rom.bin"
                    // a CHD image under another file name still goes to the set's .chd
                    if (String(magic, Charsets.ISO_8859_1) == "MCompr")
                        m.roms.firstOrNull { it.name.endsWith(".chd", true) }?.let { name = it.name }
                    tmp.inputStream().use { take(name, tmp.length(), it) }
                }
            }

            progress("Checking…")
            val bad = m.roms.filter { it.name in found && it.size != RomSpec.ANY_SIZE && !it.anyDump && crc32(romFile(ctx, m, it)) != it.crc }.map { it.name }
            val missing = m.roms.filter { !it.optional }.map { it.name }.filter { it !in found && !romFile(ctx, m, m.roms.first { r -> r.name == it }).exists() }
            return ImportResult(found.toList(), missing, bad)
        } finally {
            tmp.delete()
        }
    }

    // ---------------- cartridges ----------------

    data class Cart(val file: File, val title: String, val crc: Long, val known: Boolean)

    fun cartDir(ctx: Context, m: MachineDef): File {
        val dir = File(ctx.filesDir, "carts/${m.cartLibrary}")
        // 0.2.x kept the 1292's games under its own id: move them to the shared library
        val old = File(ctx.filesDir, "carts/${m.id}")
        if (m.cartLibrary != m.id && old.isDirectory && !dir.exists()) old.renameTo(dir)
        return dir.apply { mkdirs() }
    }

    fun cartStateFile(ctx: Context, m: MachineDef, cart: File) =
        File(ctx.filesDir, "states").apply { mkdirs() }.let { File(it, "${m.id}_${cart.nameWithoutExtension}.state") }

    // a game kept in the cloud: "<title>.cloud" in the game folder, lines: ref, checksum (or size), size
    data class CloudCart(val ref: String, val crc: Long, val size: Long, val title: String)
    fun cloudCart(f: File): CloudCart? = runCatching {
        val l = f.readLines()
        CloudCart(l[0], l[1].toLong(), l[2].toLong(), f.nameWithoutExtension)
    }.getOrNull()
    fun addCloudCart(ctx: Context, m: MachineDef, ref: String, title: String, crc: Long, size: Long): File {
        val base = title.substringBeforeLast('.').replace(Regex("[^A-Za-z0-9 _().-]"), "_").ifBlank { "game" }
        var f = File(cartDir(ctx, m), "$base.cloud")
        var n = 2
        while (f.exists()) { f = File(cartDir(ctx, m), "$base ($n).cloud"); n++ }
        f.writeText("$ref\n$crc\n$size\n")
        return f
    }

    // a game left in the user's folder: "<title>.plink" in the game folder, lines: document, checksum, size, file name
    data class LinkedCart(val uri: Uri, val crc: Long, val size: Long, val name: String)
    fun linkedCart(f: File): LinkedCart? = runCatching {
        val l = f.readLines()
        LinkedCart(Uri.parse(l[0]), l[1].toLong(), l[2].toLong(), l[3])
    }.getOrNull()
    fun addLinkedCart(ctx: Context, m: MachineDef, uri: Uri, title: String, crc: Long, size: Long, name: String): File {
        val base = title.replace(Regex("[^A-Za-z0-9 _().-]"), "_").ifBlank { "game" }
        var f = File(cartDir(ctx, m), "$base.plink")
        var n = 2
        while (f.exists()) { f = File(cartDir(ctx, m), "$base ($n).plink"); n++ }
        f.writeText("$uri\n$crc\n$size\n$name\n")
        return f
    }

    fun listCarts(ctx: Context, m: MachineDef): List<Cart> =
        (cartDir(ctx, m).listFiles() ?: emptyArray()).filter { it.isFile && it.extension != "jad" && (m.id != "arduboy" || !arduboyNeedsFx(it)) }.map { f ->
            // whole-game zips are big: tell them apart by size instead of reading them through
            val cc = if (f.name.endsWith(".cloud")) cloudCart(f) else null
            val lc = if (f.name.endsWith(".plink")) linkedCart(f) else null
            if (m.cartDs && cc == null && lc == null) return@map Cart(f, f.nameWithoutExtension, dsId(f), false)
            val crc = if ((m.skin == Skin.DIGIBLAST || m.id == "gp32") && cc == null && lc == null) f.name.hashCode().toLong() and 0xffffffffL else cc?.crc ?: lc?.let { if (m.cartWholeZip || m.cartDisc) it.size else it.crc } ?: if (m.cartWholeZip || m.cartDisc && f.extension != "cue") f.length() else crc32(f)
            val title = m.knownCarts[crc]
            Cart(f, title ?: (if (m.skin == Skin.STORY) StoryFile(f).title else if (m.skin == Skin.J2ME) J2me.manifest(f.inputStream().buffered())?.get("MIDlet-Name").orEmpty() else "").ifEmpty { f.nameWithoutExtension }, crc, title != null)
        }.sortedBy { it.title.lowercase() }

    // ---- Arduboy: a .hex, or an .arduboy archive that may hold an FX game's data ----
    private val fxGames = java.util.concurrent.ConcurrentHashMap<String, Boolean>()
    fun arduboyNeedsFx(f: File): Boolean = f.extension == "arduboy" && fxGames.getOrPut("${f.path}:${f.length()}") {
        runCatching { java.util.zip.ZipFile(f).use { z -> z.entries().asSequence().any { it.name.lowercase().endsWith(".bin") } } }.getOrDefault(false)
    }

    /** A .hex and its .bin as they come from some FX games' pages, made into the one file others come as. */
    fun arduboyPack(title: String, hex: ByteArray, bin: ByteArray, save: ByteArray? = null): ByteArray {
        val out = java.io.ByteArrayOutputStream()
        java.util.zip.ZipOutputStream(out).use { z ->
            val json = org.json.JSONObject().put("schemaVersion", 3).put("title", title).put("binaries", org.json.JSONArray().put(
                org.json.JSONObject().put("title", title).put("filename", "game.hex").put("flashdata", "game.bin").put("device", "ArduboyFX").apply { if (save != null) put("flashsave", "save.bin") }))
            for ((n, d) in listOf("info.json" to json.toString().toByteArray(), "game.hex" to hex, "game.bin" to bin) + listOfNotNull(save?.let { "save.bin" to it })) { z.putNextEntry(java.util.zip.ZipEntry(n).apply { time = 1_000_000_000_000L }); z.write(d); z.closeEntry() }
        }
        return out.toByteArray()
    }

    // ---- Nintendo DS games: big files, told apart by their header and size ----
    const val DS_HEADER = 0x1000
    fun dsId(header: ByteArray, size: Long): Long = CRC32().apply { update(header) }.value xor (size shl 32)
    private fun dsHead(f: File): ByteArray = f.inputStream().use { s ->
        val h = ByteArray(DS_HEADER); var n = 0
        while (n < h.size) { val r = s.read(h, n, h.size - n); if (r <= 0) break; n += r }
        h.copyOf(n)
    }
    private fun dsId(f: File) = dsId(dsHead(f), f.length())
    /** The start of a DS or DSi game: both processors' programs lie inside the file and load into the console's memory. */
    fun isDsGame(h: ByteArray, size: Long): Boolean {
        if (h.size < 0x200) return false
        fun u32(o: Int) = (0..3).fold(0L) { a, i -> a or ((h[o + i].toLong() and 0xff) shl (8 * i)) }
        return u32(0x20) in 0x200 until size && u32(0x30) in 0x200 until size && u32(0x2c) in 1..size && u32(0x3c) in 1..size &&
            u32(0x28) in 0x2000000L..0x2ffffffL
    }

    private fun importDs(ctx: Context, m: MachineDef, tmp: File, name: String, magic: ByteArray, progress: (String) -> Unit): CartImportResult {
        val dir = cartDir(ctx, m)
        val have = listCarts(ctx, m).map { it.crc }.toMutableSet()
        val added = mutableListOf<String>()
        var dup = 0; var rejected = 0
        val part = File(dir.parentFile, "ds.part")
        fun take(entry: String, s: InputStream, depth: Int) {
            val file = entry.substringAfterLast('/').substringAfterLast('\\')
            val ext = file.substringAfterLast('.', "").lowercase()
            if (ext == "zip" && depth == 0) {
                val z = ZipInputStream(s)
                var e = z.nextEntry
                while (e != null) { if (!e.isDirectory) take(e.name, z, 1); e = z.nextEntry }
                return
            }
            if (ext !in setOf("nds", "dsi", "srl", "app", "ids", "bin") && depth >= 0) return
            progress("Copying ${file.substringBeforeLast('.')}…")
            FileOutputStream(part).use { s.copyTo(it, 1 shl 20) }
            val h = dsHead(part); val id = dsId(h, part.length())
            when {
                part.length() > m.cartMaxSize || !isDsGame(h, part.length()) -> rejected++
                id in have -> dup++
                else -> {
                    val base = file.substringBeforeLast('.').replace(Regex("[^A-Za-z0-9 _().-]"), "_").ifBlank { "game" }
                    var f = File(dir, "$base.nds"); var n = 2
                    while (f.exists()) { f = File(dir, "$base ($n).nds"); n++ }
                    if (!part.renameTo(f)) { part.copyTo(f) }
                    have += id; added += base
                }
            }
        }
        try {
            if (magic[0] == 'P'.code.toByte() && magic[1] == 'K'.code.toByte()) ZipInputStream(tmp.inputStream().buffered()).use { z ->
                var e = z.nextEntry
                while (e != null) { if (!e.isDirectory) take(e.name, z, 0); e = z.nextEntry }
            } else if (magic.contentEquals(byteArrayOf(0x37, 0x7a, 0xbc.toByte(), 0xaf.toByte(), 0x27, 0x1c))) SevenZFile.builder().setFile(tmp).get().use { z ->
                var e = z.nextEntry
                while (e != null) { if (!e.isDirectory) take(e.name, z.getInputStream(e), 0); e = z.nextEntry }
            } else tmp.inputStream().use { take(name, it, -1) }
        } finally { part.delete() }
        if (added.isEmpty() && dup == 0 && rejected == 0) rejected++
        return CartImportResult(added, dup, rejected)
    }

    data class CartImportResult(val added: List<String>, val duplicates: Int, val rejected: Int)

    /**
     * Imports every cartridge found in a file: a raw dump, a .zip / .7z of dumps,
     * or a whole MAME software-list zip (zips inside a zip). Duplicates (same CRC)
     * are skipped; files larger than the machine's cartridge size are rejected.
     */
    fun importCarts(ctx: Context, m: MachineDef, uri: Uri, progress: (String) -> Unit): CartImportResult {
        val tmp = File(ctx.cacheDir, "import.tmp")
        progress("Copying file…")
        ctx.contentResolver.openInputStream(uri).use { input ->
            requireNotNull(input) { "Could not open the selected file" }
            FileOutputStream(tmp).use { input.copyTo(it, 1 shl 20) }
        }
        val dir = cartDir(ctx, m)
        val have = listCarts(ctx, m).map { it.crc }.toMutableSet()
        val added = mutableListOf<String>()
        var dup = 0
        var rejected = 0

        fun isZip(b: ByteArray) = b.size > 4 && b[0] == 'P'.code.toByte() && b[1] == 'K'.code.toByte()

        fun addCart(name: String, data: ByteArray) {
            if (m.skin == Skin.J2ME) {
                var n = 0
                J2me.games(name, data) { title, jar, jad ->
                    n++; val crc = CRC32().apply { update(jar) }.value
                    if (jar.size > m.cartMaxSize) rejected++ else if (crc in have) dup++ else {
                        val base = title.replace(Regex("[^\\p{L}\\p{N} _().-]"), "_").trim().ifBlank { "Game" }.take(80)
                        var f = File(dir, "$base.jar"); var k = 2
                        while (f.exists()) { f = File(dir, "$base ($k).jar"); k++ }
                        f.writeBytes(jar); if (jad != null) J2me.jad(f).writeText(jad)
                        have += crc; added += base; progress("Added ${added.size}…")
                    }
                }
                if (n == 0) rejected++
                return
            }
            if (data.isEmpty() || data.size > m.cartMaxSize) { rejected++; return }
            // text files and pictures that come in a game's archive aren't cartridges
            fun starts(s: String) = data.size >= s.length && s.indices.all { data[it].toInt() == s[it].code }
            if (m.skin == Skin.NES && !starts("NES\u001a") && !starts("UNIF")) { rejected++; return }
            if (m.skin == Skin.MASTER_SYSTEM && (data.size < 0x2000 || name.substringAfterLast('.', "").lowercase() in setOf("txt", "nfo", "jpg", "png", "pdf", "gg", "nes", "md", "gen", "32x"))) { rejected++; return }
            if (m.skin == Skin.GENESIS && (data.size < 0x4000 || name.substringAfterLast('.', "").lowercase() in setOf("txt", "nfo", "jpg", "png", "pdf", "sms", "gg", "nes", "32x"))) { rejected++; return }
            if (m.skin == Skin.GAME_BOY && (data.size < (if (m.id == "gba") 0x400 else 0x4000) || name.substringAfterLast('.', "").lowercase() in setOf("txt", "nfo", "jpg", "png", "pdf", "sav", "srm", "ips", "bps", "ups", "gg", "sms", "nes") + (if (m.id == "gba") setOf("gb", "gbc") else setOf("gba")))) { rejected++; return }
            if (m.skin == Skin.STORY && StoryFile.machine(data) != m.id) { rejected++; return }
            val ardu = m.skin == Skin.ARDUBOY
            if (ardu && !(data.size > 200 && (isZip(data) || data.take(64).firstOrNull { it > 32 } == ':'.code.toByte()))) { rejected++; return }
            val crc = CRC32().apply { update(data) }.value
            if (crc in have) { dup++; return }
            var base = (if (m.skin == Skin.STORY) StoryFile.titleIn(data) else "").ifBlank { name.substringAfterLast('/').substringAfterLast('\\').substringBeforeLast('.') }.ifBlank { "cart" }
            base = base.replace(Regex("[^A-Za-z0-9 _().-]"), "_")
            val ext = if (!ardu) "bin" else if (isZip(data)) "arduboy" else "hex"
            var f = File(dir, "$base.$ext")
            var n = 2
            while (f.exists()) { f = File(dir, "$base ($n).$ext"); n++ }
            f.writeBytes(data)
            have += crc
            added += m.knownCarts[crc] ?: base
            progress("Added ${added.size}…")
        }

        // A zip inside the archive is one software-list entry: name it after the zip.
        // an Arduboy game in an archive: files that belong to it but aren't it (its pictures, texts, source) are passed over
        fun handleArduboy(title: String, files: List<Pair<String, ByteArray>>) {
            fun of(e: String) = files.filter { !it.first.substringAfterLast('/').startsWith(".") && it.first.lowercase().endsWith(e) }
            val hex = of(".hex"); val bin = of(".bin"); val whole = of(".arduboy")
            whole.forEach { addCart(it.first, it.second) }
            // (the chip's data, and what the game keeps there when that is a file of its own)
            val (save, flash) = if (bin.size > 1) bin.partition { "save" in it.first.substringAfterLast('/').lowercase() } else emptyList<Pair<String, ByteArray>>() to bin
            if (hex.size == 1 && flash.size == 1) addCart(hex[0].first, arduboyPack(hex[0].first.substringAfterLast('/').substringBeforeLast('.'), hex[0].second, flash[0].second, save.firstOrNull()?.second))
            else hex.forEach { addCart(it.first, it.second) }
            for (z in of(".zip")) handleArduboy(z.first, unzip(z.second))
            if (whole.isEmpty() && hex.isEmpty() && of(".zip").isEmpty()) rejected++
        }

        fun handleEntry(name: String, data: ByteArray) {
            if (isZip(data)) {
                val inner = mutableListOf<Pair<String, ByteArray>>()
                ZipInputStream(data.inputStream()).use { z ->
                    var e = z.nextEntry
                    while (e != null) { if (!e.isDirectory) inner += e.name to z.readBytes(); e = z.nextEntry }
                }
                val zipName = name.substringAfterLast('/').substringBeforeLast('.')
                if (m.cartFolders) {
                    // a software-list entry: its chips (the Intellivision's are called after their addresses: 50, d0), and other versions in folders of their own
                    for ((folder, chips) in inner.groupBy { it.first.replace('\\', '/').substringBeforeLast('/', "") }) {
                        val out = java.io.ByteArrayOutputStream()
                        fun at(n: String) = n.substringAfterLast('.').toIntOrNull(16)
                        (if (chips.all { at(it.first) != null }) chips.sortedBy { at(it.first) } else inChipOrder(chips)).forEach { out.write(it.second) }
                        addCart(folder.ifEmpty { zipName }, out.toByteArray())
                    }
                }
                else if (inner.size == 1) addCart(zipName, inner[0].second)
                else if (m.cartJoin) {
                    // one cartridge on several chips (a software-list entry): the dumps in their order
                    val out = java.io.ByteArrayOutputStream()
                    inChipOrder(inner).forEach { out.write(it.second) }
                    addCart(zipName, out.toByteArray())
                }
                else inner.sortedBy { it.first }.forEach { addCart(it.first, it.second) }
            } else addCart(name, data)
        }

        try {
            val magic = ByteArray(6)
            tmp.inputStream().use { it.read(magic) }
            if (m.cartDs) return importDs(ctx, m, tmp, queryName(ctx, uri) ?: "game.nds", magic, progress)
            when {
                m.skin == Skin.J2ME && isZip(magic) -> addCart(queryName(ctx, uri) ?: "game.jar", tmp.readBytes())
                m.skin == Skin.ARDUBOY -> {
                    val name = queryName(ctx, uri) ?: "game.hex"
                    val seven = magic.contentEquals(byteArrayOf(0x37, 0x7a, 0xbc.toByte(), 0xaf.toByte(), 0x27, 0x1c))
                    val files = if (seven) SevenZFile.builder().setFile(tmp).get().use { z -> generateSequence { z.nextEntry }.filter { !it.isDirectory }.map { it.name to z.getInputStream(it).readBytes() }.toList() }
                        else if (isZip(magic)) unzip(tmp.readBytes()) else null
                    // (an .arduboy is a zip as well: it's told by its info.json, whatever the file is called)
                    if (files == null || (isZip(magic) && files.any { it.first.lowercase() == "info.json" })) addCart(name, tmp.readBytes()) else handleArduboy(name, files)
                }
                m.skin == Skin.DIGIBLAST || m.id == "gp32" -> {
                    val gp = m.id == "gp32" // (a card: 16.5 to 132 MB, usually after a header of 1 KB)
                    // dumps of up to 132 MB: they go from one file to the other in pieces
                    val part = File(dir, ".part")
                    fun take(name: String, ins: java.io.InputStream) {
                        var n = 0L
                        FileOutputStream(part).use { o -> val b = ByteArray(1 shl 18); while (n <= m.cartMaxSize) { val r = ins.read(b); if (r < 0) break; o.write(b, 0, r); n += r } }
                        val base = name.substringAfterLast('/').substringAfterLast('\\').substringBeforeLast('.').replace(Regex("[^A-Za-z0-9 _(),.+-]"), "_").ifBlank { "cartridge" }.let { b -> if (gp) gp32Titles.firstOrNull { it.replace(Regex("[^A-Za-z0-9 _(),.+-]"), "_").equals(b, true) }?.replace(Regex("[^A-Za-z0-9 _(),.+-]"), "_") ?: b else b }
                        val f = File(dir, "$base.bin")
                        if (n < 0x840000 || n > m.cartMaxSize || (if (gp) n % 16896 != 0L && n % 16896 != 1024L else n < 0x1000000 || n % 528 != 0L)) { rejected++; part.delete() }
                        else if (f.exists()) { dup++; part.delete() }
                        else { move(part, f); added += base; progress("Added ${added.size}…") }
                    }
                    fun unpack(ins: java.io.InputStream, depth: Int) {
                        val z = ZipInputStream(ins)
                        while (true) {
                            val e = z.nextEntry ?: break
                            if (e.isDirectory || e.name.substringAfterLast('/').startsWith(".")) continue
                            if (e.name.endsWith(".zip", true)) { if (depth < 2) unpack(object : java.io.FilterInputStream(z) { override fun close() {} }, depth + 1) }
                            else if (e.name.substringAfterLast('.').lowercase() in (if (gp) setOf("smc", "bin") else setOf("bin", "nand", "rom", "dmp"))) take(e.name, z)
                        }
                    }
                    if (isZip(magic)) tmp.inputStream().buffered(1 shl 16).use { unpack(it, 0) } else tmp.inputStream().use { take(queryName(ctx, uri) ?: "cartridge.bin", it) }
                }
                m.id == "cassvisn" -> {
                    val found = if (tmp.length() > 64L shl 20) emptyList() else CassetteVision.extract(queryName(ctx, uri) ?: "cassette.zip", tmp.readBytes())
                    if (found.isEmpty()) rejected++
                    for ((name, data) in found) addCart("$name.bin", data)
                }
                m.id == "cd32" || m.id == "cdi" || m.id == "cdtv" -> {
                    val name = queryName(ctx, uri) ?: "disc.chd"
                    var base = name.substringBeforeLast('.').replace(Regex("[^A-Za-z0-9 _().-]"), "_").ifBlank { "disc" }
                    if (dir.listFiles().orEmpty().any { it.isFile && it.nameWithoutExtension == base }) dup++
                    else if (tmp.length() > m.cartMaxSize) rejected++
                    else if (isZip(magic)) { if (unpackDisc(tmp, dir, base, m.cartMaxSize, progress)) added += base else rejected++ }
                    else {
                        val head = ByteArray(16); tmp.inputStream().use { it.read(head) }
                        val raw = head[0].toInt() == 0 && (1..10).all { head[it].toInt() == -1 }     // whole sectors of 2352 bytes
                        when {
                            String(head, 0, 8, Charsets.ISO_8859_1) == "MComprHD" -> { move(tmp, File(dir, "$base.chd")); added += base }
                            raw -> {
                                val f = File(dir, "$base.cue.d/disc.bin").apply { parentFile!!.mkdirs() }; move(tmp, f)
                                File(dir, "$base.cue").writeText("FILE \"${f.absolutePath}\" BINARY\n  TRACK 01 MODE${head[15].toInt().coerceIn(1, 2)}/2352\n    INDEX 01 00:00:00\n"); added += base
                            }
                            tmp.length() % 2048 == 0L && tmp.length() > 0x10000 -> { move(tmp, File(dir, "$base.iso")); added += base }
                            else -> rejected++
                        }
                    }
                }
                m.cartDisc -> {
                    // a CD image: kept as it is (a zip of .cue + .bin, a .bin or an .iso)
                    val name = queryName(ctx, uri) ?: "game.bin"
                    val ext = name.substringAfterLast('.', "").lowercase().let { e ->
                        if (isZip(magic)) "zip" else if (e == "iso" || e == "img") e else "bin"
                    }
                    val size = tmp.length()
                    when {
                        size > m.cartMaxSize || size < 2048 * 16 -> rejected++
                        size in have -> dup++
                        else -> {
                            var base = name.substringBeforeLast('.').replace(Regex("[^A-Za-z0-9 _().-]"), "_").ifBlank { "game" }
                            var f = File(dir, "$base.$ext")
                            var n = 2
                            while (f.exists()) { f = File(dir, "$base ($n).$ext"); n++ }
                            if (!tmp.renameTo(f)) { tmp.copyTo(f); tmp.delete() }
                            added += m.knownCarts[size] ?: base
                        }
                    }
                }
                m.cartWholeZip -> {
                    // the archive is the game: keep it as it is (it can be far bigger than memory allows to read)
                    val crc = tmp.length()
                    when {
                        !isZip(magic) || tmp.length() > m.cartMaxSize -> rejected++
                        crc in have -> dup++
                        else -> {
                            var base = (queryName(ctx, uri) ?: "game").substringBeforeLast('.')
                                .replace(Regex("[^A-Za-z0-9 _().-]"), "_").ifBlank { "game" }
                            var f = File(dir, "$base.zip")
                            var n = 2
                            while (f.exists()) { f = File(dir, "$base ($n).zip"); n++ }
                            if (!tmp.renameTo(f)) { tmp.copyTo(f); tmp.delete() }
                            added += m.knownCarts[crc] ?: base
                        }
                    }
                }
                // one cartridge's own zip: its chips, or versions of it, belong together
                m.cartFolders && isZip(magic) && java.util.zip.ZipFile(tmp).use { z -> z.entries().asSequence().none { it.name.endsWith(".zip", true) } && z.entries().asSequence().any { e -> e.name.substringAfterLast('/').substringAfterLast('.').let { it.length <= 2 && it.toIntOrNull(16) != null } } } ->
                    handleEntry(queryName(ctx, uri) ?: "cartridge.zip", tmp.readBytes())
                isZip(magic) -> ZipInputStream(tmp.inputStream().buffered()).use { zip ->
                    var e = zip.nextEntry
                    while (e != null) {
                        if (!e.isDirectory) handleEntry(e.name, zip.readBytes())
                        e = zip.nextEntry
                    }
                }
                magic.contentEquals(byteArrayOf(0x37, 0x7a, 0xbc.toByte(), 0xaf.toByte(), 0x27, 0x1c)) ->
                    SevenZFile.builder().setFile(tmp).get().use { z ->
                        var e = z.nextEntry
                        while (e != null) {
                            if (!e.isDirectory) handleEntry(e.name, z.getInputStream(e).readBytes())
                            e = z.nextEntry
                        }
                    }
                else -> addCart(queryName(ctx, uri) ?: "cart", tmp.readBytes())
            }
        } finally {
            tmp.delete()
        }
        return CartImportResult(added, dup, rejected)
    }

    private fun move(from: File, to: File) { if (!from.renameTo(to)) { from.copyTo(to, true); from.delete() } }

    /** A zipped CD becomes a folder "<game>.cue.d" with its files, and "<game>.cue" beside it, which names them by their full paths. */
    internal fun unpackDisc(zip: File, dir: File, base: String, max: Long, progress: (String) -> Unit): Boolean {
        val to = File(dir, "$base.cue.d"); to.deleteRecursively(); to.mkdirs()
        val files = HashMap<String, File>(); var cue: String? = null; var alone: File? = null
        try {
            var total = 0L
            ZipInputStream(zip.inputStream().buffered(1 shl 16)).use { z ->
                while (true) {
                    val e = z.nextEntry ?: break
                    val n = e.name.substringAfterLast('/').substringAfterLast('\\'); val ext = n.substringAfterLast('.', "").lowercase()
                    if (e.isDirectory || n.startsWith(".")) continue
                    if (ext == "cue") { cue = String(z.readBytes(), Charsets.UTF_8); continue }
                    if (ext !in setOf("bin", "iso", "wav", "mp3", "flac", "chd", "img")) continue
                    val f = File(to, "%02d.%s".format(files.size + 1, ext))
                    progress("Unpacking $n")
                    f.outputStream().use { o -> val b = ByteArray(1 shl 16); while (true) { val r = z.read(b); if (r < 0) break; total += r; if (total > max) return false.also { to.deleteRecursively() }; o.write(b, 0, r) } }
                    files[n.lowercase()] = f; alone = f
                }
            }
            val one = alone
            if (cue == null) {
                // a disc image on its own, or a .chd that was zipped
                if (files.size != 1 || one == null) { to.deleteRecursively(); return false }
                if (one.extension != "bin" && one.extension != "img") { move(one, File(dir, "$base.${one.extension}")); to.deleteRecursively(); return true }
                val h = ByteArray(16); one.inputStream().use { it.read(h) }
                if (h[1].toInt() != -1) { move(one, File(dir, "$base.iso")); to.deleteRecursively(); return true }
                cue = "FILE \"x\" BINARY\n  TRACK 01 MODE${h[15].toInt().coerceIn(1, 2)}/2352\n    INDEX 01 00:00:00\n"; files["x"] = one
            }
            var missing = false
            val text = Regex("(?im)^(\\s*FILE\\s+)(\"([^\"]*)\"|(\\S+))").replace(cue!!) { m ->
                val want = m.groupValues[3].ifEmpty { m.groupValues[4] }.substringAfterLast('/').substringAfterLast('\\').lowercase()
                // (a cue sheet whose file was renamed: with one file there it can only be that one)
                val f = files[want] ?: one.takeIf { files.size == 1 }
                if (f == null) missing = true
                m.groupValues[1] + "\"" + (f?.absolutePath ?: "") + "\""
            }
            if (missing || "FILE" !in text.uppercase()) { to.deleteRecursively(); return false }
            File(dir, "$base.cue").writeText(text)
            return true
        } catch (e: java.io.IOException) { to.deleteRecursively(); throw e }
    }

    private fun unzip(data: ByteArray): List<Pair<String, ByteArray>> = ZipInputStream(data.inputStream()).use { z ->
        generateSequence { z.nextEntry }.filter { !it.isDirectory }.map { it.name to z.readBytes() }.toList()
    }

    private fun queryName(ctx: Context, uri: Uri): String? =
        ctx.contentResolver.query(uri, arrayOf(android.provider.OpenableColumns.DISPLAY_NAME), null, null, null)?.use {
            if (it.moveToFirst()) it.getString(0) else null
        }

    /** The chips of one cartridge: by the number their names end in when those run 1, 2, 3..., otherwise by name. */
    fun inChipOrder(chips: List<Pair<String, ByteArray>>): List<Pair<String, ByteArray>> {
        fun no(name: String): Int {
            val ext = name.substringAfterLast('.', "")
            val from = if (ext.isNotEmpty() && ext.all { it.isDigit() }) ext else name.substringBeforeLast('.')
            return Regex("(\\d+)$").find(from)?.value?.toIntOrNull() ?: -1
        }
        return if (chips.map { no(it.first) }.sorted() == (1..chips.size).toList()) chips.sortedBy { no(it.first) } else chips.sortedBy { it.first }
    }

    fun crc32(f: File): Long {
        val crc = CRC32()
        val buf = ByteArray(1 shl 20)
        f.inputStream().use { s -> while (true) { val n = s.read(buf); if (n <= 0) break; crc.update(buf, 0, n) } }
        return crc.value
    }
}
