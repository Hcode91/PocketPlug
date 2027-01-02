package com.hcode91.pocketplug

import java.io.File
import java.io.InputStream
import java.util.zip.ZipInputStream

/**
 * The Commodore 64's and 128's games: disk, tape, cartridge and program files in one folder of the app. Disks and tapes that
 * belong together by their names ("... (Disk 1)", "... (Side B)") are one game. No Android in here, so it can be tested.
 * With other file types it keeps the Acorn Electron's.
 */
class C64Games(val dir: File, private val disks: Set<String> = DISKS, private val tapes: Set<String> = TAPES, private val exts: Set<String> = EXTS,
               /** cartridges of this computer come as several chips in a zip: "crvision", "c16" */ private val chips: String = "") {
    class Game(val title: String, val files: List<File>) {
        val isTape get() = ext(files[0].name).let { it in TAPES || it == "uef" }
        val isDisk get() = ext(files[0].name).let { it in IIGS || it == "imd" || it in ST || it in DISKS || it in MORE_DISKS }
        val isCart get() = ext(files[0].name) == "crt"
    }

    companion object {
        val DISKS = setOf("d64", "g64", "d71", "g71", "d81", "x64", "nib")
        val TAPES = setOf("tap", "t64")
        val ELK_DISKS = setOf("ssd", "dsd", "adf", "adl", "adm", "ads")
        val ELK_TAPES = setOf("uef")
        fun electron(dir: File) = C64Games(dir, ELK_DISKS, ELK_TAPES, ELK_DISKS + ELK_TAPES)
        val MSX_EXTS = setOf("rom", "mx1", "mx2", "ri", "dsk", "di1", "di2", "cas")
        fun msx(dir: File) = C64Games(dir, setOf("dsk"), setOf("cas"), MSX_EXTS - setOf("di1", "di2"))

        /** all the disks of [home]: the Apple IIGS's kinds, and the others' */
        val IIGS = setOf("2mg", "2img", "po", "do", "dsk", "hdv", "woz", "nib", "sdk", "dc", "image", "img")
        val ST = setOf("st", "msa", "dim", "stx", "ipf")
        val MORE_DISKS = setOf("d80", "d82", "ccvf", "d77", "d88", "vdk", "dmk", "lif")
        /** the computers of [HomeLook] */
        fun homeExts(lib: String) = when (lib) {
            "alice" -> setOf("k7", "cas", "c10", "wav")
            "apple1" -> setOf("wav", "txt", "mon", "hex", "snp")
            "cpc" -> setOf("dsk", "cdt", "sna", "cpr")
            "iigs" -> IIGS
            "abc80" -> setOf("dsk", "img", "imd", "wav", "bac", "bas")
            "lynx" -> setOf("tap", "wav")
            "atom" -> setOf("uef", "tap", "wav", "atm")
            "rx78" -> setOf("bin", "rom", "wav")
            "atarist" -> ST
            "cgenie" -> setOf("cas", "wav")
            "c16" -> setOf("d64", "g64", "tap", "t64", "prg", "p00", "crt", "bin")
            "pet" -> setOf("d64", "g64", "d80", "d82", "tap", "t64", "wav", "prg", "p00")
            "compclr2" -> setOf("ccvf")
            "vip" -> setOf("ch8", "c8", "vip")
            "crvision" -> setOf("bin", "rom")
            "dai" -> setOf("wav")
            "ep" -> setOf("img", "bin", "rom")
            "dragon" -> setOf("cas", "wav", "rom", "bin", "vdk", "dsk", "dmk")
            "sorcerer" -> setOf("wav", "rom", "bin")
            "fm7" -> setOf("d77", "d88", "t77", "wav")
            "galaxy" -> setOf("gtp", "wav", "gal")
            "jupace" -> setOf("tap", "wav", "ace")
            "aquarius" -> setOf("bin", "rom", "caq", "wav")
            "exl100" -> setOf("bin", "rom", "wav")
            "interact" -> setOf("cin", "k7", "wav")
            "vz200" -> setOf("wav", "cas", "vz")
            "hp85" -> setOf("lif", "hti", "dsk", "img", "bin", "bas", "txt")
            "hp86" -> setOf("lif", "dsk", "img", "bin", "bas", "txt")
            "ibm5100" -> setOf("bas", "txt")
            "heath" -> setOf("h8d", "h8t", "wav")
            "h11" -> setOf("dsk", "img")
            "jr100" -> setOf("wav", "prg")
            "jr200" -> setOf("wav", "cjr")
            "mtx" -> setOf("wav", "mtx", "run")
            "meritum" -> setOf("wav", "cas", "cmd")
            "microbee" -> setOf("wav", "tap", "mwb", "bee", "com", "bin")
            "microtan" -> setOf("wav", "m65", "dmp")
            "multi8", "tk80bs" -> setOf("wav")
            "nascom" -> setOf("wav", "nas", "dsk")
            else -> setOf("dsk")
        }
        fun homeText(lib: String) = homeExts(lib).joinToString(" ") { ".$it" }
        fun home(lib: String, dir: File) = C64Games(dir, IIGS + "imd" + ST + DISKS + MORE_DISKS, setOf("k7", "cas", "wav", "cdt", "tap", "uef", "gtp", "caq", "t77", "cin", "hti", "cjr"), homeExts(lib), if (lib == "crvision" || lib == "c16" || lib == "dragon") lib else "")
        /** CP/M Plus disks among the PCW's (they have CP/M itself on them, and its PIP), or the Apple I's BASIC; the likeliest first */
        fun systemFiles(lib: String, dir: File): List<File> {
            val all = dir.listFiles()?.filter { it.isFile && !it.name.startsWith(".") && ext(it.name) in homeExts(lib) }.orEmpty().sortedBy { it.name.lowercase() }
            return when (lib) {
                "apple1" -> all.filter { f -> f.name.lowercase().let { ("basic" in it || "1bas" in it) && "applesoft" !in it && it.endsWith(".wav") } }.sortedBy { if ("1bas" in it.name.lowercase()) 0 else 1 }
                "pcw" -> all.filter { it.length() < 1L shl 20 && isCpmPlus(it.inputStream().use { i -> val b = ByteArray(0x6000); var n = 0; while (n < b.size) { val r = i.read(b, n, b.size - n); if (r <= 0) break; n += r }; b }) }.sortedBy { if (Regex("(1[.]4e|english|_en)", RegexOption.IGNORE_CASE).containsMatchIn(it.name)) 0 else if (Regex("cp.?m", RegexOption.IGNORE_CASE).containsMatchIn(it.name)) 1 else 2 }
                else -> emptyList()
            }
        }
        /** the BASIC programs on an HP disk (LIF), in the order of its directory, as the core counts them */
        fun hpPrograms(f: File): List<String> = runCatching {
            val d = f.readBytes()
            fun u(i: Int) = d[i].toInt() and 255
            fun w(i: Int) = u(i) shl 24 or (u(i + 1) shl 16) or (u(i + 2) shl 8) or u(i + 3)
            if (d.size < 1024 || u(0) != 0x80 || u(1) != 0) return@runCatching emptyList()
            val out = ArrayList<String>(); val dir = w(8) * 256
            for (i in 0 until w(16).coerceAtMost(4000) * 8) { val e = dir + i * 32; if (e < 0 || e + 32 > d.size) break
                val t = u(e + 10) shl 8 or u(e + 11); if (t == 0xffff) break
                if (t in 0xe020..0xe023) out += String(d, e, 10, Charsets.ISO_8859_1).trimEnd() }
            out
        }.getOrDefault(emptyList())
        /** an empty CPC disk, ready for SAVE" (the DATA format: 40 tracks of nine sectors C1 to C9) */
        fun blankCpcDisk(): ByteArray {
            val o = java.io.ByteArrayOutputStream()
            fun head(text: String, put: (ByteArray) -> Unit) { val b = ByteArray(256); text.toByteArray(Charsets.US_ASCII).copyInto(b); put(b); o.write(b) }
            head("MV - CPCEMU Disk-File\r\nDisk-Info\r\nPocketPlug") { it[0x30] = 40; it[0x31] = 1; it[0x33] = 0x13 }
            for (t in 0 until 40) {
                head("Track-Info\r\n") { b ->
                    b[0x10] = t.toByte(); b[0x14] = 2; b[0x15] = 9; b[0x16] = 0x4e; b[0x17] = 0xe5.toByte()
                    for ((i, n) in intArrayOf(1, 6, 2, 7, 3, 8, 4, 9, 5).withIndex()) { b[0x18 + i * 8] = t.toByte(); b[0x1a + i * 8] = (0xc0 + n).toByte(); b[0x1b + i * 8] = 2 }
                }
                o.write(ByteArray(9 * 512) { 0xe5.toByte() })
            }
            return o.toByteArray()
        }
        /** an empty 720 KB disk for the Atari ST: 80 tracks, two sides, nine sectors */
        fun blankSt(): ByteArray {
            val d = ByteArray(737280)
            fun w(at: Int, v: Int) { d[at] = v.toByte(); d[at + 1] = (v shr 8).toByte() }
            d[8] = 0x50; d[9] = 0x50; d[10] = 0x47
            w(11, 512); d[13] = 2; w(14, 1); d[16] = 2; w(17, 112); w(19, 1440); d[21] = 0xf9.toByte(); w(22, 5); w(24, 9); w(26, 2)
            for (f in intArrayOf(512, 512 * 6)) { d[f] = 0xf9.toByte(); d[f + 1] = 0xff.toByte(); d[f + 2] = 0xff.toByte() }
            return d
        }
        /** an empty 800 KB disk, formatted for ProDOS, called SAVES */
        fun blankProdos(): ByteArray {
            val d = ByteArray(1600 * 512)
            fun w(at: Int, v: Int) { d[at] = v.toByte(); d[at + 1] = (v shr 8).toByte() }
            for (b in 2..5) { w(b * 512, if (b == 2) 0 else b - 1); w(b * 512 + 2, if (b == 5) 0 else b + 1) }
            val h = 2 * 512 + 4; val name = "SAVES"
            d[h] = (0xf0 or name.length).toByte(); name.toByteArray(Charsets.US_ASCII).copyInto(d, h + 1)
            d[h + 0x1e] = 0xc3.toByte(); d[h + 0x1f] = 0x27; d[h + 0x20] = 0x0d; w(h + 0x23, 6); w(h + 0x25, 1600)
            // free blocks are 1s, block 0 the highest bit: 0 to 6 are taken
            for (b in 7 until 1600) d[6 * 512 + b / 8] = (d[6 * 512 + b / 8].toInt() or (0x80 shr (b % 8))).toByte()
            return d
        }
        private fun isCpmPlus(d: ByteArray): Boolean {
            // names in the directory: the top bits are marks. J14CPM3 .EMS, J14GCPM3.EMS ...
            val dir = CharArray(d.size) { (d[it].toInt() and 0x7f).toChar() }.concatToString()
            // (a game with CP/M on its disk has a start of its own as well)
            val ems = Regex("[A-Z0-9][A-Z0-9 ]{7}EMS").findAll(dir).map { it.value }.toSet()
            return ems.size == 1 && Regex("J[0-9]{2}[A-Z]?CPM3 ?EMS").matches(ems.first()) && "PIP     COM" in dir && "PROFILE SUB" !in dir
        }
        val EXTS = DISKS + TAPES + setOf("crt", "prg", "p00")

        fun ext(name: String) = name.substringAfterLast('.', "").lowercase()
        /** the cartridges by the short names of their zips */
        private val CARTS = ("airsea=Air Sea Attack|astropin=Astro Pinball|autochas=Auto Chase|basico2=CreatiVision BASIC (1982, release 2)|basico3=CreatiVision BASIC (1982, release 1)|basico1=CreatiVision BASIC (1983, release 1)|" +
            "basic=CreatiVision BASIC (1983, release 2)|chopper=Chopper Rescue|crazych=Crazy Chicky|crazypuc=Crazy Pucker|deepsea=Deep Sea Adventure|locomot=Locomotive|mousepuz=Mouse Puzzle|musicmak=Music Maker|" +
            "planetd=Planet Defender|policej=Police Jump|soccer=Soccer|sonicinv=Sonic Invader|stoneage=Stone Age|tankatk=Tank Attack|tennis=Tennis|hapmon=Hapmon|" +
            "atomicmi=Atomic Mission|jackattk=Jack Attack|piratead=Pirate Adventure|strngeod=Strange Odyssey|viduzzle=Viduzzles|calcplus=Calc Plus|c16kbtut=Commodore 16 Keyboard Tutorial|diag264p=Diag 264|" +
            "finadvis=Financial Advisor|logo=LOGO|basic7=Octasoft BASIC 7.0|scriptpl=Script Plus|speedy=Speedy|turbopls=TurboPlus|burnin=Burn In|diagtest=Diagnostic Test").split('|').associate { it.substringBefore('=') to it.substringAfter('=') }
        /**
         * The cartridges in a zip of chips, as (title, contents). What lies in folders is other versions of the same game: those only count when there is
         * nothing else. "game_01", "game_02" and "game-lo", "game-hi" and .u1, .u2 are parts.
         */
        internal fun joinChips(title: String, all: List<Pair<String, ByteArray>>): List<Pair<String, ByteArray>> {
            val own = all.filter { '/' !in it.first }
            if (own.isEmpty()) return all.groupBy { it.first.substringBefore('/') }.flatMap { (k, v) -> joinChips(if (v.size == all.size) title else k, v.map { it.first.substringAfter('/') to it.second }) }
            val groups = own.groupBy { (n, _) ->
                val m = Regex("^(.*)_0[1-9]$").find(n.substringBeforeLast('.'))
                if (m != null) m.groupValues[1] else if (ext(n) == "bin" || ext(n) == "rom") n else ""
            }
            val order = compareBy<Pair<String, ByteArray>> { it.first.lowercase().replace(Regex("-lo$"), "-1").replace(Regex("-hi$"), "-2") }
            return groups.map { (k, v) ->
                val o = java.io.ByteArrayOutputStream(); v.sortedWith(order).forEach { o.write(it.second) }
                (if (groups.size == 1) CARTS[title.lowercase()] ?: title else k.ifEmpty { title }.let { if (it == title) it else it.removeSuffix(".bin").removeSuffix(".rom") }) to o.toByteArray()
            }
        }
        fun clean(name: String) = name.substringAfterLast('/').substringAfterLast('\\').replace(Regex("[\\x00-\\x1f/\\\\:*?\"<>|]"), "_").trim().ifEmpty { "game" }

        // "(Disk 1 of 2)", "[Side A]", "Disk 2 Side B", "- Tape 1" ...
        private const val PART = "(?:disk|disc|side|tape|cassette|part)[ _.-]*(?:[0-9]{1,2}|[a-h])(?![a-z0-9])(?:[ _]*of[ _]*[0-9]{1,2})?"
        private val MARK = Regex("[ _-]*[(\\[]?[ _]*($PART(?:[ _,-]*$PART)*)[ _]*[)\\]]?", RegexOption.IGNORE_CASE)

        /** a file's name as (the game it belongs to, which part of it): the part is empty for a game of one file */
        fun split(name: String): Pair<String, String> {
            val base = name.substringBeforeLast('.')
            val m = MARK.find(base) ?: return base to ""
            return (base.substring(0, m.range.first) + base.substring(m.range.last + 1)).trim() to m.groupValues[1].lowercase()
        }

        /** a title without "(1985)(Maker)[tags]", punctuation and capitals; "Hobbit, The" is "the hobbit" */
        fun plain(name: String): String {
            val t = split("$name.x").first.replace(Regex("[(\\[].*"), "").trim()
            return Regex("^(.*), (the|a|an)$", RegexOption.IGNORE_CASE).replace(t) { "${it.groupValues[2]} ${it.groupValues[1]}" }.lowercase().filter { it.isLetterOrDigit() }
        }

        /** "[80 Column Mode]" and the like: a C128 game for the monitor */
        fun wants80(name: String) = Regex("80[ _-]?col", RegexOption.IGNORE_CASE).containsMatchIn(name)
        /** a file that says it's for the C128 */
        fun is128(name: String) = wants80(name) || Regex("(?<![0-9])c?128(?![0-9])", RegexOption.IGNORE_CASE).containsMatchIn(name.substringBeforeLast('.'))

        /** "side 10" after "side 9" */
        private fun natural(s: String) = Regex("[0-9]+").replace(s.lowercase()) { it.value.padStart(4, '0') }

        /** An empty formatted 1541 disk, for saved games */
        fun blankDisk(name: String = "SAVED GAMES"): ByteArray {
            fun sectors(t: Int) = if (t < 18) 21 else if (t < 25) 19 else if (t < 31) 18 else 17
            val d = ByteArray(174848)
            val bam = (1 until 18).sumOf { sectors(it) } * 256
            d[bam] = 18; d[bam + 1] = 1; d[bam + 2] = 0x41
            for (t in 1..35) {
                var free = (1 shl sectors(t)) - 1
                if (t == 18) free = free and 3.inv()
                val o = bam + 4 * t
                d[o] = Integer.bitCount(free).toByte()
                for (i in 0..2) d[o + 1 + i] = (free shr (8 * i)).toByte()
            }
            for (i in 0x90..0xaa) d[bam + i] = 0xa0.toByte()
            for ((i, c) in name.take(16).withIndex()) d[bam + 0x90 + i] = c.code.toByte()
            d[bam + 0xa2] = '6'.code.toByte(); d[bam + 0xa3] = '4'.code.toByte()
            d[bam + 0xa5] = '2'.code.toByte(); d[bam + 0xa6] = 'A'.code.toByte()
            d[bam + 257] = 0xff.toByte()   // the directory's one empty sector
            return d
        }
    }

    init { dir.mkdirs() }

    fun list(): List<Game> {
        val files = dir.listFiles()?.filter { it.isFile && !it.name.startsWith(".") && ext(it.name) in exts } ?: return emptyList()
        return files.groupBy { f -> split(f.name).let { (t, part) -> if (part.isEmpty()) f.name else t.lowercase() + "|" + ext(f.name) } }.values
            // (the 74 disks of a collection aren't the disks of one game)
            .flatMap { g -> if (g.size > 12) g.map { listOf(it) } else listOf(g) }.map { g ->
            val all = g.sortedBy { natural(split(it.name).second) }
            Game(if (all.size > 1) split(all[0].name).first.replace(Regex("(?<=[^ (\\[)])\\("), " (").ifEmpty { all[0].nameWithoutExtension } else all[0].nameWithoutExtension, all)
        }.let { l ->
            // the same game in several formats
            val twice = l.groupingBy { it.title.lowercase() }.eachCount().filter { it.value > 1 }.keys
            l.map { if (it.title.lowercase() in twice) Game("${it.title} (${ext(it.files[0].name).uppercase()})", it.files) else it }
        }.sortedBy { it.title.lowercase() }
    }

    /** the game a file belongs to, or one of that name */
    fun find(f: File): Game? = list().firstOrNull { g -> f in g.files }
    fun find(title: String): Game? = list().let { l -> l.firstOrNull { it.title.equals(title, true) } ?: l.firstOrNull { split(it.files[0].name).first.equals(title, true) }
        ?: l.firstOrNull { plain(it.files[0].nameWithoutExtension) == plain(title) } ?: l.firstOrNull { g -> g.files.any { it.nameWithoutExtension.equals(title, true) || it.name.equals(title, true) } } }

    /** what VICE is told to start: the file itself, or a list of the game's disks for swapping */
    fun startFile(g: Game): File {
        if (g.files.size == 1) return g.files[0]
        return File(dir, ".playing.m3u").apply { writeText(g.files.joinToString("\n") { it.absolutePath } + "\n") }
    }

    private fun save(ins: InputStream, name: String): File {
        val to = File(dir, name)
        val part = File(dir, ".$name.part")
        try {
            part.outputStream().use { ins.copyTo(it, 1 shl 16) }
            if (!part.renameTo(to)) { to.delete(); part.renameTo(to) }
        } finally { part.delete() }
        return to
    }

    /**
     * Adds a picked file; a .zip gives up every C64 file in it, also from zips inside it. Disks only called
     * "disk1" or "a" and "b" in there take the zip's name, so that they stay one game. A game that is already
     * there is kept as it is (it may have saved games on it). Returns what is now in the list from this file.
     */
    fun add(name: String, ins: InputStream): List<File> = if (ext(name) == "zip") unzip(ins, clean(name).substringBeforeLast('.'), 0) else {
        val n = clean(name)
        if (ext(n) !in exts) emptyList() else listOf(File(dir, n).takeIf { it.exists() } ?: save(ins, n))
    }

    private fun unzip(ins: InputStream, title: String, depth: Int): List<File> {
        val got = ArrayList<File>()
        val fresh = ArrayList<File>()
        val z = ZipInputStream(ins.buffered(1 shl 16)); val parts = ArrayList<Pair<String, ByteArray>>()
        while (true) {
            val e = z.nextEntry ?: break
            if (e.isDirectory || e.name.contains("__MACOSX/")) continue
            val n = clean(e.name)
            if (n.startsWith(".")) continue
            if (ext(n) == "zip" && depth < 3) got += unzip(object : java.io.FilterInputStream(z) { override fun close() {} }, n.substringBeforeLast('.'), depth + 1)
            else if (chips == "dragon" && ext(n) in setOf("1", "2")) parts += "${n.substringBeforeLast('.')}_0${ext(n)}.rom" to z.readBytes()   // two chips
            else if (chips.isNotEmpty() && chips != "dragon" && ext(n).let { it !in DISKS && it !in TAPES && it != "prg" && it != "p00" && it != "crt" }) {
                val b = z.readBytes()
                if (b.size in 0x800..0x8000 && b.size % 0x800 == 0) parts += (e.name.replace('\\', '/').substringBeforeLast('/', "").let { if (it.isEmpty()) n else "$it/$n" }) to b
            }
            else if (ext(n) in exts) {
                val old = File(dir, n)
                if (old.exists()) got += old else fresh += save(z, n)
            }
        }
        for ((t, b) in joinChips(title, parts).filter { it.second.size >= 0x1000 }) { val f = File(dir, clean("$t.bin")); got += if (f.exists()) f else save(b.inputStream(), f.name) }
        // several disks (or tapes) of one zip whose names say nothing but which one they are
        for (set in listOf(disks, tapes)) {
            val some = fresh.filter { ext(it.name) in set }
            if (some.size < 2) continue
            val bases = some.map { it.nameWithoutExtension }
            val marked = bases.map { split(it + ".x") }
            val named: List<String>? = when {
                marked.all { it.second.isNotEmpty() } -> if (marked.any { it.first.isEmpty() }) bases.map { b -> "$title ($b)" } else null
                // game1 / game2, gamea / gameb: the same but for the last character
                bases.all { it.isNotEmpty() && it.last().lowercaseChar() in "0123456789abcdefgh" } && bases.map { it.dropLast(1).lowercase() }.toSet().size == 1 &&
                    bases.map { it.last().lowercaseChar() }.toSet().size == bases.size && (bases[0].length == 1 || !bases[0][bases[0].length - 2].isDigit() || bases.all { it.last().isLetter() }) ->
                    bases.map { b -> "$title (Side ${b.last().uppercaseChar()})" }
                else -> null
            }
            if (named != null) for ((i, f) in some.withIndex()) {
                val to = File(dir, clean(named[i] + "." + ext(f.name)))
                fresh.remove(f)
                if (to.exists()) f.delete() else if (!f.renameTo(to)) { fresh += f; continue }
                got += to
            }
        }
        return got + fresh
    }

    fun newDisk(): File {
        var n = 1
        while (File(dir, "Save disk $n.d64").exists()) n++
        return File(dir, "Save disk $n.d64").apply { writeBytes(blankDisk()) }
    }
}
