package com.hcode91.pocketplug

import android.content.ContentResolver
import android.content.Context
import android.net.Uri
import android.provider.DocumentsContract
import android.provider.DocumentsContract.Document
import org.apache.commons.compress.archivers.sevenz.SevenZFile
import org.apache.commons.compress.archivers.zip.ZipFile
import java.io.File
import java.io.FileInputStream
import java.io.InputStream
import java.nio.ByteBuffer
import java.nio.channels.SeekableByteChannel
import java.util.zip.CRC32

/**
 * Finds the files every machine needs anywhere under a folder the user picked
 * (subfolders too), by checksum and size rather than by name:
 *  - zips and 7z files are listed (their headers carry each file's CRC), and a
 *    zip inside a zip is opened too;
 *  - loose files are only read when their size is one a machine needs;
 *  - CHD images (whose bytes differ with the tool that made them) are matched
 *    by name and a CHD header.
 * What each file held is cached by (document, size, date), so a rescan only
 * reads files that are new or have changed.
 *
 * [install] copies what was found into PocketPlug. Loose files over
 * [LINK_ABOVE] can instead stay where they are: the machine then reads them
 * from the folder (see RomStore links).
 */
class RomScanner(private val ctx: Context, private val tree: Uri) {

    /** Where a needed file is: a loose file, or an entry of an archive (inner = an archive inside it). */
    data class Location(val docId: String, val docName: String, val docSize: Long, val entry: String? = null, val inner: String? = null)

    class MachineHits(val machine: MachineDef, val found: Map<String, Location>) {
        val missing get() = machine.roms.filter { it.name !in found }.map { it.name }
        val complete get() = missing.isEmpty()
    }

    private val cr: ContentResolver = ctx.contentResolver
    private val rootId = DocumentsContract.getTreeDocumentId(tree)
    private fun uri(id: String) = DocumentsContract.buildDocumentUriUsingTree(tree, id)
    private val tempDir = File(ctx.cacheDir, "scan").apply { mkdirs() }

    private class Doc(val id: String, val name: String, val size: Long, val modified: Long)

    // (crc, size) -> files that machines need; names of CHD-style files
    private val byCrc = HashMap<Long, MutableList<Pair<MachineDef, RomSpec>>>()
    private val sizes = HashSet<Long>()
    private val byName = HashMap<String, MutableList<Pair<MachineDef, RomSpec>>>()

    // games: cartridges by checksum (machine, title)
    private val cartsByCrc = HashMap<Long, MutableList<Pair<MachineDef, String>>>()
    private var maxCart = 0L

    init {
        for (m in Machines.all) {
            if (m.media == MediaKind.CARTRIDGE && !m.cartDisc && !m.cartWholeZip && !m.cartDs) {
                for ((crc, title) in m.knownCarts) cartsByCrc.getOrPut(crc and 0xffffffffL) { ArrayList() } += m to title
                if (m.knownCarts.isNotEmpty()) maxCart = maxOf(maxCart, if (m.cartMaxSize > 0) m.cartMaxSize else 1L shl 20)
            }
            for (r in m.roms) {   // cartridge consoles' BIOS files too
                // a console's own dump (a DSi's NAND) has no checksum to go by: its name and size
                if (r.anyDump && r.crc == 0L) byName.getOrPut(r.name.lowercase()) { ArrayList() } += m to r
                else if (r.size == RomSpec.ANY_SIZE) byName.getOrPut(r.name.lowercase()) { ArrayList() } += m to r
                else { byCrc.getOrPut(key(r.crc, r.size)) { ArrayList() } += m to r; sizes += r.size }
            }
        }
    }

    private fun key(crc: Long, size: Long) = ((crc and 0xffffffffL) shl 32) xor size

    // ---- the folder ----

    private fun walk(progress: (String) -> Unit): List<Doc> {
        val out = ArrayList<Doc>()
        val stack = ArrayDeque<String>().apply { add(rootId) }
        while (stack.isNotEmpty()) {
            val dir = stack.removeLast()
            cr.query(DocumentsContract.buildChildDocumentsUriUsingTree(tree, dir),
                arrayOf(Document.COLUMN_DOCUMENT_ID, Document.COLUMN_DISPLAY_NAME, Document.COLUMN_MIME_TYPE,
                    Document.COLUMN_SIZE, Document.COLUMN_LAST_MODIFIED), null, null, null)?.use { c ->
                while (c.moveToNext()) {
                    val id = c.getString(0)
                    if (c.getString(2) == Document.MIME_TYPE_DIR) stack += id
                    else out += Doc(id, c.getString(1) ?: "", if (c.isNull(3)) 0L else c.getLong(3), if (c.isNull(4)) 0L else c.getLong(4))
                }
            }
            progress("Looking through folders: ${out.size} files")
        }
        return out
    }

    private fun channel(id: String): SeekableByteChannel {
        val pfd = cr.openFileDescriptor(uri(id), "r") ?: throw java.io.IOException("can't open")
        val ch = FileInputStream(pfd.fileDescriptor).channel
        return object : SeekableByteChannel by ch {
            override fun close() { try { ch.close() } finally { pfd.close() } }
            override fun read(dst: ByteBuffer) = ch.read(dst)
        }
    }

    private fun stream(id: String): InputStream = cr.openInputStream(uri(id)) ?: throw java.io.IOException("can't open")

    // ---- what a file holds: "crc size entry [inner]" lines (cached) ----

    private class Item(val crc: Long, val size: Long, val entry: String?, val inner: String?)

    private fun listArchive(ch: SeekableByteChannel, zip: Boolean, depth: Int, out: MutableList<Item>, outer: String?) {
        fun nested(name: String, size: Long, open: () -> InputStream) {
            val ext = name.lowercase().substringAfterLast('.', "")
            val tmp = File.createTempFile("scan", ".$ext", tempDir)
            try {
                open().use { i -> tmp.outputStream().use { i.copyTo(it, 1 shl 16) } }
                java.nio.file.Files.newByteChannel(tmp.toPath()).use { c -> listArchive(c, ext == "zip", depth + 1, out, name) }
            } catch (_: Exception) {
            } finally { tmp.delete() }
        }
        fun isArchive(n: String) = n.lowercase().let { it.endsWith(".zip") || it.endsWith(".7z") }
        if (zip) {
            ZipFile.builder().setSeekableByteChannel(ch).get().use { z ->
                for (e in z.entries) {
                    if (e.isDirectory) continue
                    if (depth == 0 && isArchive(e.name) && e.size in 1..(512L shl 20)) nested(e.name, e.size) { z.getInputStream(e) }
                    else if (e.crc >= 0) out += Item(e.crc, e.size, if (outer == null) e.name else outer, if (outer == null) null else e.name)
                }
            }
        } else {
            SevenZFile.builder().setSeekableByteChannel(ch).get().use { z ->
                for (e in z.entries) {
                    if (e.isDirectory) continue
                    if (depth == 0 && isArchive(e.name) && e.size in 1..(512L shl 20)) {
                        // 7z entries are read in order: copy this one out now
                        nested(e.name, e.size) { z.getInputStream(e) }
                    } else if (e.hasCrc) out += Item(e.crcValue, e.size, if (outer == null) e.name else outer, if (outer == null) null else e.name)
                }
            }
        }
    }

    private fun contents(d: Doc, cache: MutableMap<String, String>): List<Item> {
        val ck = "${d.id}\u0001${d.size}\u0001${d.modified}"
        cache[ck]?.let { return parse(it) }
        val lower = d.name.lowercase()
        val items = ArrayList<Item>()
        try {
            when {
                lower.endsWith(".zip") -> channel(d.id).use { listArchive(it, true, 0, items, null) }
                lower.endsWith(".7z") -> channel(d.id).use { listArchive(it, false, 0, items, null) }
                d.size in sizes || cartCandidate(d) -> {
                    val crc = CRC32()
                    stream(d.id).use { s -> val buf = ByteArray(1 shl 16); while (true) { val n = s.read(buf); if (n <= 0) break; crc.update(buf, 0, n) } }
                    items += Item(crc.value, d.size, null, null)
                }
            }
        } catch (_: Exception) { return emptyList() }
        cache[ck] = items.joinToString("\u0002") { "${it.crc}\u0003${it.size}\u0003${it.entry ?: ""}\u0003${it.inner ?: ""}" }
        return items
    }

    private fun parse(s: String): List<Item> = if (s.isEmpty()) emptyList() else s.split('\u0002').map {
        val p = it.split('\u0003')
        Item(p[0].toLong(), p[1].toLong(), p[2].ifEmpty { null }, p[3].ifEmpty { null })
    }

    private fun isChd(d: Doc): Boolean = try {
        stream(d.id).use { s -> val h = ByteArray(8); s.read(h) == 8 && String(h, Charsets.US_ASCII) == "MComprHD" }
    } catch (_: Exception) { false }

    // ---- scan ----

    fun scan(progress: (String) -> Unit): List<MachineHits> {
        // (v2: loose files that might be cartridges are read too)
        File(ctx.filesDir, "scan_cache.txt").delete()
        val cacheFile = File(ctx.filesDir, "scan_cache2.txt")
        val cache = HashMap<String, String>()
        if (cacheFile.exists()) cacheFile.readLines().forEach { l -> val i = l.indexOf('\u0004'); if (i > 0) cache[l.substring(0, i)] = l.substring(i + 1) }
        val docs = walk(progress)
        diskDocs.clear(); looseCrcs.clear(); archived.clear()
        val found = HashMap<String, HashMap<String, Location>>()   // machine -> spec -> where
        for ((i, d) in docs.withIndex()) {
            val lower = d.name.lowercase()
            val disk = diskLibrary(d)
            if (disk != null) diskDocs += d to disk
            if (!(lower.endsWith(".zip") || lower.endsWith(".7z") || d.size in sizes || lower in byName || cartCandidate(d))) continue
            progress("Checking ${i + 1} of ${docs.size}: ${d.name}")
            byName[lower]?.let { needs ->
                if (!lower.endsWith(".chd") || isChd(d))
                    for ((m, r) in needs) if (r.size == RomSpec.ANY_SIZE || r.size == d.size) found.getOrPut(m.id) { HashMap() }.putIfAbsent(r.name, Location(d.id, d.name, d.size))
            }
            val items = contents(d, cache)
            archiveGames(d, items)
            for (it in items) {
                if (it.entry == null || !isArchiveName(d.name)) looseCrcs += Triple(d, it.crc, it.size)
                val needs = byCrc[key(it.crc, it.size)] ?: continue
                for ((m, r) in needs) {
                    val loc = Location(d.id, d.name, d.size, it.entry, it.inner)
                    val have = found.getOrPut(m.id) { HashMap() }
                    // prefer a loose file over one in an archive (it can be linked)
                    if (r.name !in have || (have[r.name]!!.entry != null && loc.entry == null)) have[r.name] = loc
                }
            }
        }
        findGames(found)
        // keep only cache entries for files still there
        val live = docs.map { "${it.id}\u0001${it.size}\u0001${it.modified}" }.toHashSet()
        cacheFile.writeText(cache.filterKeys { it in live }.entries.joinToString("\n") { "${it.key}\u0004${it.value}" })
        return Machines.all.mapNotNull { m -> found[m.id]?.let { MachineHits(m, it) } }
    }

    // ---- games ----

    enum class GameKind { CART, DISK, PALM }

    /** A game found: [machines] get it (cartridges); [library] is a shared disk library or a Zodiac. */
    class GameHit(val title: String, val kind: GameKind, val loc: Location, val machines: List<MachineDef>,
                  val library: String, val crc: Long = 0, val size: Long = 0, val fileName: String) {
        val linkable get() = kind == GameKind.CART && loc.entry == null
    }

    /** What the last scan found, not already installed. */
    var games: List<GameHit> = emptyList(); private set

    private val diskDocs = ArrayList<Pair<Doc, String>>()            // loose disks, Palm files
    private val looseCrcs = ArrayList<Triple<Doc, Long, Long>>()      // loose files read whole
    private val archived = ArrayList<Pair<Location, String>>()        // archive entries: where, library or "cart:crc"

    private val skipExts = setOf("txt", "nfo", "jpg", "jpeg", "png", "gif", "bmp", "webp", "pdf", "htm", "html", "xml", "dat", "ini",
        "exe", "dll", "mp3", "ogg", "wav", "flac", "mp4", "mkv", "avi", "srm", "sav", "state", "cfg", "json", "md", "doc", "docx", "apk")
    private fun isArchiveName(n: String) = n.lowercase().let { it.endsWith(".zip") || it.endsWith(".7z") }
    private fun cartCandidate(d: Doc) = d.size in 1..maxCart && d.name.substringAfterLast('.', "").lowercase() !in skipExts && !isArchiveName(d.name)

    private fun head(d: Doc, n: Int): ByteArray = try {
        stream(d.id).use { s -> val b = ByteArray(n); var got = 0; while (got < n) { val r = s.read(b, got, n - got); if (r <= 0) break; got += r }; b.copyOf(got) }
    } catch (_: Exception) { ByteArray(0) }

    /** A computer's disk, tape or program, or a Palm file, by extension and (loose files) header. */
    private fun libraryFor(name: String, size: Long, head: (() -> ByteArray)?): String? {
        val ext = name.substringAfterLast('.', "").lowercase()
        fun starts(vararg b: Int) = head?.invoke()?.let { h -> h.size >= b.size && b.indices.all { (h[it].toInt() and 0xff) == b[it] } } ?: true
        fun magic(s: String) = starts(*s.map { it.code }.toIntArray())
        // the names of Commodore files for the other computers have to say it
        val low = name.lowercase(); val cbmExt = ext in setOf("d64", "g64", "tap", "t64", "prg")
        if (cbmExt && (Regex("plus[ _/-]?4|(?<![a-z0-9])c16(?![0-9])").containsMatchIn(low) || ext == "tap" && head != null && magic("C16-TAPE-RAW"))) return "c16"
        // a C128 disk says so in its first sector, or in its name
        val cbm = if (C64Games.is128(name.substringAfterLast('/')) || head != null && ext in setOf("d64", "d71", "d81") && magic("CBM")) "c128" else "c64"
        // the Electron's files look like the BBC's: the name has to say it
        val acorn = if ("electron" in name.lowercase()) "electron" else "bbcmicro"
        return when (ext) {
            "woz" -> if (magic("WOZ")) "apple2" else null
            "2mg", "2img" -> if (magic("2IMG")) { if (size > 200_000L) "iigs" else if (ext == "2mg") "apple2" else null } else null
            "hdv" -> if (size >= 200_000L) "iigs" else null
            "nib" -> if (size == 232960L) "apple2" else null
            "dsk", "do", "po" -> if (ext == "dsk" && (size == 655360L || size == 327680L) && "nas" in low) "nascom" else if (size == 143360L) "apple2" else if (ext == "po" && size >= 819200L) "iigs" else if (ext == "dsk" && (size == 81920L || size == 163840L) && "abc" in name.lowercase()) "abc80"
                // a .dsk with Amstrad's header: the PCW numbers its sectors from 1, the CPC from 41 or C1
                else if (ext == "dsk" && head != null && (magic("MV - CPC") || magic("EXTENDED CPC DSK"))) { if (head.invoke().let { it.size > 0x11a && it[0x11a].toInt() in 1..9 }) "pcw" else "cpc" }
                else if (ext == "dsk" && head == null && "pcw" in name.lowercase()) "pcw"
                else if (ext == "dsk" && head == null && Regex("cpc|amstrad").containsMatchIn(name.lowercase())) "cpc"
                else if (ext == "dsk" && (size == 737280L || size == 368640L)) "msx" else null
            "st" -> if (size in 300_000L..950_000L) "atarist" else null
            "msa" -> if (starts(0x0e, 0x0f)) "atarist" else null
            "stx" -> if (magic("RSY")) "atarist" else null
            "ipf" -> if (magic("CAPS") && size > 50_000L) "atarist" else null
            "d80" -> if (size == 533248L) "pet" else null
            "d82" -> if (size == 1066496L) "pet" else null
            "ccvf" -> if (magic("Compucolor")) "compclr2" else null
            "ch8", "c8" -> if (size in 20L..3232L) "vip" else null
            "img" -> if (size == 737280L && ("enterprise" in low || "exdos" in low)) "ep" else null
            "gtp" -> if (size in 20..60_000L) "galaxy" else null
            "caq" -> if (size in 20..60_000L) "aquarius" else null
            "d77" -> "fm7"
            "d88" -> if (Regex("fm[-_ ]?7").containsMatchIn(low)) "fm7" else null
            "t77" -> if (magic("XM7 TAPE")) "fm7" else null
            "h8d" -> if (size == 102400L || size == 204800L) "heath" else null
            "h8t" -> "heath"
            "cin" -> if (size in 1000..60_000L) "interact" else null
            "vz" -> if (size in 30..50_000L) "vz200" else null
            "hti" -> "hp85"
            "cjr" -> if (size in 30..70_000L) "jr200" else null
            "mtx" -> if (size in 1000..65_536L) "mtx" else null
            "mwb" -> if (size in 20..40_000L) "microbee" else null
            "m65" -> if (size in 1000..70_000L) "microtan" else null
            "nas" -> if (size in 30..250_000L) "nascom" else null
            "lnx", "lyx" -> if (size in 0x400..0x200040L) "cart_atarilynx" else null
            "lif" -> if (starts(0x80, 0x00)) "hp85" else null
            "j64", "jag" -> if (size in 0x2000..0x600000L) "cart_jaguar" else null
            "kim" -> if (magic("KIM1")) "cart_kim1" else null
            "vdk" -> if (starts(0x64, 0x6b)) "dragon" else null
            "ace" -> if (size in 100..30_000L) "jupace" else null
            "int", "itv" -> if (size in 0x1000..0x20000L) "cart_intv" else null
            "tgc" -> if (size in 0x8000..0x200000L) "cart_gamecom" else null
            "chf" -> if (size in 0x400L..0x40000L) "channelf" else null
            "atm" -> if (size in 30L..40_000L) "atom" else null
            "atr" -> if (starts(0x96, 0x02)) "atari8" else null
            "xex" -> if (starts(0xff, 0xff)) "atari8" else null
            "atx" -> if (magic("AT8X")) "atari8" else null
            "car" -> if (magic("CART")) "atari8" else null
            "cas" -> if (magic("FUJI")) "atari8" else if (head != null && starts(0x1f, 0xa6, 0xde, 0xba)) "msx" else if ("dragon" in low && (head == null || starts(0x55, 0x55))) "dragon" else null
            "xfd" -> if (size % 128 == 0L && size in 1..(1L shl 20)) "atari8" else null
            "ssd", "dsd" -> if (size % 256 == 0L && size in 1..(800L shl 10)) acorn else null
            "uef" -> if (head == null || magic("UEF File!") || starts(0x1f, 0x8b)) acorn else null
            "d64" -> if (size in setOf(174848L, 175531L, 196608L, 197376L)) cbm else null
            "g64" -> if (magic("GCR-1541")) cbm else null
            "d71" -> if (size == 349696L || size == 351062L) cbm else null
            "d81" -> if (size in 819200L..822400L) cbm else null
            "tap" -> if (magic("C64-TAPE-RAW")) cbm else if (Regex("jup(iter)?[ _]?ace").containsMatchIn(low) && size < 60_000L) "jupace" else null
            "t64" -> if (magic("C64")) cbm else null
            "crt" -> if (magic("C64 CARTRIDGE")) cbm else null
            // a BASIC-startable program; the PET's and VIC-20's load elsewhere
            "prg" -> if (head != null && starts(0x01, 0x08)) "c64" else if (head != null && starts(0x01, 0x1c)) "c128" else null
            "prc", "pdb" -> "palm"
            "cdt" -> if (magic("ZXTape!")) "cpc" else null
            "sna" -> if (head != null && magic("MV - SNA")) "cpc" else null
            "k7" -> if (size in 100..200_000L) "alice" else null
            "bac" -> if (size in 100..100_000L) "abc80" else null
            "nes" -> if (head == null || magic("NES\u001a")) "cart_nes" else null
            "arduboy" -> if (size in 200..(20L shl 20)) "cart_arduboy" else null
            // other programs come as .hex as well: an Arduboy's is 2 to 90 KB of text lines that each start with a colon
            "hex" -> if (size in 2000..90_000L && head != null && starts(0x3a, 0x31, 0x30, 0x30, 0x30, 0x30)) "cart_arduboy"
                else if (size > 1024 && head != null && StoryFile.machine(head().copyOf(1025)) == "hugo") "cart_hugo" else null
            "sms" -> if (size in 0x2000..(8L shl 20)) "cart_sms" else null
            "md", "gen", "smd" -> if (size in 0x8000..(16L shl 20)) "cart_genesis" else null
            "jar" -> if (size in 1000..(64L shl 20)) "cart_j2me" else null
            "ulx", "gblorb", "glb", "gblb" -> if (head == null || magic("Glul") || magic("FORM")) "cart_glulx" else null
            "smc" -> if (size > 0x1000000 && (size % 16896 == 1024L || size % 16896 == 0L)) "cart_gp32" else null // (a Super Nintendo's are 8 MB at most)
            "gb" -> if (size in 0x4000..(8L shl 20)) "cart_gameboy" else null
            "gbc", "cgb" -> if (size in 0x4000..(8L shl 20)) "cart_gbcolor" else null
            "gba", "agb" -> if (size in 0x400..(32L shl 20)) "cart_gba" else null
            "nds", "dsi" -> if (size in 0x200..(1L shl 29)) "ds" else null
            else -> null
        }
    }
    private fun diskLibrary(d: Doc): String? {
        var h: ByteArray? = null
        return libraryFor(d.name, d.size) { h ?: head(d, 0x120).also { h = it } }
    }

    /** Disks and Palm apps inside an archive; cartridges are matched by checksum later. */
    private fun archiveGames(d: Doc, items: List<Item>) {
        if (!isArchiveName(d.name)) return
        // a zip with a Palm app in it is installed whole (it may carry data files and an installer .ini);
        // so is a small one of Zodiac content files (.cfl, a game's add-on with its installer .ini)
        if (d.name.lowercase().endsWith(".zip")) {
            val top = items.filter { it.inner == null && !macJunk(it.entry ?: "") }.map { (it.entry ?: "").lowercase() }
            if (top.any { it.endsWith(".prc") }) { archived += Location(d.id, d.name, d.size) to "palm"; return }
            if (top.size <= 12 && top.any { it.endsWith(".cfl") } && top.any { it.endsWith(".ini") }) { archived += Location(d.id, d.name, d.size) to "palm-addon"; return }
        }
        for (it in items) {
            val n = it.inner ?: it.entry ?: continue
            if (macJunk(n)) continue
            val lib = libraryFor(n.substringAfterLast('/').let { b -> if (!b.endsWith(".dsk", true)) b else if ("pcw" in (d.name + n).lowercase()) "pcw $b" else if (Regex("cpc|amstrad").containsMatchIn((d.name + n).lowercase())) "cpc $b" else b }, it.size, null)?.let { l -> if (l == "bbcmicro" && "electron" in (d.name + n).lowercase()) "electron" else l } ?: continue
            if (lib != "palm") archived += Location(d.id, d.name, d.size, it.entry, it.inner) to lib
        }
        for (it in items) if (cartsByCrc.containsKey(it.crc) && byCrc[key(it.crc, it.size)] == null)
            archived += Location(d.id, d.name, d.size, it.entry, it.inner) to "cart:${it.crc}:${it.size}"
    }

    /** Mac Finder leftovers in zips made on a Mac (AppleDouble "._" copies, .DS_Store). */
    private fun macJunk(path: String) = path.contains("__MACOSX/") || path.substringAfterLast('/').let { it.startsWith("._") || it == ".DS_Store" }

    private fun findGames(found: Map<String, Map<String, Location>>) {
        // machines that are set up, or will be by this scan
        val ready = Machines.all.filter { m -> RomStore.isReady(ctx, m) || found[m.id]?.let { f -> m.roms.filter { !it.optional }.all { it.name in f } } == true }
        val readyIds = ready.map { it.id }.toSet()
        fun libMachines(lib: String) = ready.filter { GameLibrary.libraryOf(it) == lib }
        val zodiacs = ready.filter { it.skin == Skin.ZODIAC } + listOfNotNull(ready.firstOrNull { it.skin == Skin.PALM })   // the Palms share their games
        val out = ArrayList<GameHit>()
        val seen = HashSet<String>()

        // cartridges: loose ones are left where they are, archived ones copied
        val haveCarts = HashMap<String, Set<Long>>()
        fun cartHit(loc: Location, crc: Long, size: Long, name: String) {
            val ms = cartsByCrc[crc]?.filter { it.first.id in readyIds } ?: return
            val machines = ms.map { it.first }.filter { m -> crc !in haveCarts.getOrPut(m.id) { RomStore.listCarts(ctx, m).map { it.crc and 0xffffffffL }.toSet() } }
            if (machines.isEmpty() || !seen.add("cart:$crc")) return
            out += GameHit(ms.first().second, GameKind.CART, loc, machines, "cart", crc, size, name)
        }
        for ((d, crc, size) in looseCrcs) if (byCrc[key(crc, size)] == null) cartHit(Location(d.id, d.name, d.size), crc, size, d.name)
        for ((loc, tag) in archived) if (tag.startsWith("cart:")) {
            val p = tag.split(':')
            cartHit(loc, p[1].toLong(), p[2].toLong(), (loc.inner ?: loc.entry ?: loc.docName).substringAfterLast('/'))
        }

        // Nintendo DS games: the DS and DSi share them; loose ones stay where they are
        val dsMachine = ready.firstOrNull { it.id == "nds" }
        if (dsMachine != null) {
            val have = RomStore.listCarts(ctx, dsMachine)
            val ids = have.map { it.crc }.toHashSet(); val names = have.map { it.title.lowercase() }.toHashSet()
            fun dsHit(loc: Location, size: Long, name: String, id: Long) {
                val title = name.substringBeforeLast('.')
                if (id in ids || title.replace(Regex("[^A-Za-z0-9 _().-]"), "_").lowercase() in names || !seen.add("ds:${title.lowercase()}")) return
                out += GameHit(title, GameKind.CART, loc, listOf(dsMachine), "cart", id, size, name)
            }
            for ((d, lib) in diskDocs) if (lib == "ds") {
                val h = head(d, RomStore.DS_HEADER)
                if (RomStore.isDsGame(h, d.size)) dsHit(Location(d.id, d.name, d.size), d.size, d.name, RomStore.dsId(h, d.size))
            }
            for ((loc, lib) in archived) if (lib == "ds") dsHit(loc, 0, (loc.inner ?: loc.entry!!).substringAfterLast('/'), -1)
        }

        // computer disks go to the library every model of that computer shares
        fun diskHit(loc: Location, lib: String, name: String) {
            val machines = libMachines(lib).ifEmpty { return }
            if (diskPlace(lib, name).exists() || !seen.add("$lib:${name.lowercase()}")) return
            out += GameHit(name.substringBeforeLast('.'), GameKind.DISK, loc, machines, lib, fileName = name)
        }
        for ((d, lib) in diskDocs) if (lib != "palm" && lib != "ds") diskHit(Location(d.id, d.name, d.size), lib, d.name)
        for ((loc, lib) in archived) if (!lib.startsWith("cart:") && !lib.startsWith("palm") && lib != "ds")
            diskHit(loc, lib, (loc.inner ?: loc.entry!!).substringAfterLast('/'))

        // Palm apps (and the data files of the ones found) go onto a Zodiac's card
        if (zodiacs.isNotEmpty()) {
            val creators = HashSet<String>()
            val pdbs = ArrayList<Pair<Doc, ByteArray>>()
            for ((d, lib) in diskDocs) if (lib == "palm") {
                val h = head(d, 78)
                val name = GameLibrary.palmName(h) ?: continue
                if (d.name.lowercase().endsWith(".prc") && GameLibrary.palmType(h) == "appl") {
                    creators += GameLibrary.palmCreator(h)
                    // the file's name: what the user knows it by (the database name can be anything)
                    if (seen.add("palm:${d.name.lowercase()}")) out += GameHit(d.name.substringBeforeLast('.').ifBlank { name }, GameKind.PALM, Location(d.id, d.name, d.size), zodiacs, "palm", fileName = d.name)
                } else if (d.name.lowercase().endsWith(".pdb")) pdbs += d to h
            }
            for ((d, h) in pdbs) if (GameLibrary.palmCreator(h) in creators && seen.add("palm:${d.name.lowercase()}"))
                out += GameHit("${GameLibrary.palmName(h) ?: d.name} (data)", GameKind.PALM, Location(d.id, d.name, d.size), zodiacs, "palm", fileName = d.name)
            for ((loc, lib) in archived) if ((lib == "palm" || lib == "palm-addon") && seen.add("palm:${loc.docName.lowercase()}"))
                out += GameHit(loc.docName.substringBeforeLast('.') + if (lib == "palm-addon") " (add-on)" else "",
                    GameKind.PALM, loc, zodiacs, "palm", fileName = loc.docName)
        }
        games = out.sortedWith(compareBy({ it.kind }, { it.title.lowercase() }))
    }

    /** Adds the games picked: cartridges left in the folder are linked, everything else copied. */
    fun installGames(picked: List<GameHit>, progress: (String) -> Unit): Pair<Int, List<String>> {
        var added = 0
        val failed = ArrayList<String>()
        for ((n, g) in picked.withIndex()) {
            progress("Adding game ${n + 1} of ${picked.size}: ${g.title}")
            try {
                when (g.kind) {
                    GameKind.CART -> for (m in g.machines) {
                        if (g.linkable) RomStore.addLinkedCart(ctx, m, uri(g.loc.docId), g.title, g.crc, g.size, g.fileName)
                        else copyTo(g.loc, File(RomStore.cartDir(ctx, m), g.fileName.replace(Regex("[^A-Za-z0-9 _().-]"), "_")).let { uniq(it) })
                    }
                    GameKind.DISK -> copyTo(g.loc, diskPlace(g.library, g.fileName))
                    GameKind.PALM -> for (m in g.machines) {
                        copyTo(g.loc, File(if (m.skin == Skin.PALM) File(GameLibrary.diskDir(ctx, "palm"), ".found").apply { mkdirs() } else GameLibrary.zodiacPending(ctx, m), g.fileName))
                    }
                }
                added++
            } catch (e: Exception) {
                failed += "${g.title} (${e.message ?: e.javaClass.simpleName})"
            }
        }
        return added to failed
    }

    /** where a found file goes: a computer's library, or a console's cartridges */
    private fun diskPlace(lib: String, name: String): File =
        if (lib.startsWith("cart_")) File(RomStore.cartDir(ctx, Machines.byId(lib.removePrefix("cart_"))!!), name.substringBeforeLast('.').replace(Regex("[^A-Za-z0-9 _().-]"), "_") + (if (lib == "cart_arduboy") "." + name.substringAfterLast('.').lowercase() else ".bin"))
        else File(GameLibrary.diskDir(ctx, lib), name)

    private fun uniq(f: File): File {
        var o = f; var i = 2
        while (o.exists()) { o = File(f.parentFile, "${f.nameWithoutExtension} ($i).${f.extension}"); i++ }
        return o
    }

    private fun copyTo(loc: Location, dest: File) {
        dest.parentFile?.mkdirs()
        val tmp = File(dest.path + ".part")
        if (loc.entry == null) stream(loc.docId).use { i -> tmp.outputStream().use { i.copyTo(it, 1 shl 20) } } else extract(loc, tmp)
        if (!tmp.renameTo(dest)) { tmp.delete(); throw java.io.IOException("can't write ${dest.name}") }
    }

    // ---- install ----

    class Installed(val machines: List<String>, val failed: List<String>, val linked: Int)

    fun install(hits: List<MachineHits>, linkLarge: Boolean, progress: (String) -> Unit): Installed {
        val done = ArrayList<String>(); val failed = ArrayList<String>()
        var linked = 0
        val todo = hits.flatMap { h -> h.found.map { Triple(h.machine, it.key, it.value) } }
        for ((n, t) in todo.withIndex()) {
            val (m, specName, loc) = t
            val spec = m.roms.first { it.name == specName }
            progress("Setting up ${n + 1} of ${todo.size}: ${m.title} - $specName")
            try {
                val dest = RomStore.romFile(ctx, m, spec)
                if (loc.entry == null && linkLarge && loc.docSize > LINK_ABOVE) {
                    RomStore.link(ctx, m, spec, uri(loc.docId))
                    linked++
                    continue
                }
                RomStore.unlink(ctx, m, spec)
                val tmp = File(dest.path + ".part")
                when {
                    loc.entry == null -> stream(loc.docId).use { i -> tmp.outputStream().use { i.copyTo(it, 1 shl 20) } }
                    else -> extract(loc, tmp)
                }
                if (!tmp.renameTo(dest)) throw java.io.IOException("can't write $specName")
            } catch (e: Exception) {
                failed += "${m.title}: $specName (${e.message ?: e.javaClass.simpleName})"
            }
        }
        for (h in hits) if (RomStore.isReady(ctx, h.machine)) done += h.machine.title
        return Installed(done, failed, linked)
    }

    private fun extract(loc: Location, out: File) {
        val zip = loc.docName.lowercase().endsWith(".zip")
        channel(loc.docId).use { ch -> extractFrom(ch, zip, loc.entry!!, loc.inner, out) }
    }

    private fun extractFrom(ch: SeekableByteChannel, zip: Boolean, entry: String, inner: String?, out: File) {
        fun take(open: () -> InputStream) {
            if (inner == null) open().use { i -> out.outputStream().use { i.copyTo(it, 1 shl 20) } }
            else {
                val ext = entry.lowercase().substringAfterLast('.', "")
                val tmp = File.createTempFile("scan", ".$ext", tempDir)
                try {
                    open().use { i -> tmp.outputStream().use { i.copyTo(it, 1 shl 16) } }
                    java.nio.file.Files.newByteChannel(tmp.toPath()).use { c -> extractFrom(c, ext == "zip", inner, null, out) }
                } finally { tmp.delete() }
            }
        }
        if (zip) ZipFile.builder().setSeekableByteChannel(ch).get().use { z ->
            val e = z.getEntry(entry) ?: throw java.io.IOException("$entry is gone")
            take { z.getInputStream(e) }
        } else SevenZFile.builder().setSeekableByteChannel(ch).get().use { z ->
            val e = z.entries.firstOrNull { it.name == entry } ?: throw java.io.IOException("$entry is gone")
            take { z.getInputStream(e) }
        }
    }

    companion object {
        const val LINK_ABOVE = 100L shl 20
        const val PREF_FOLDER = "rom_folder"
    }
}
