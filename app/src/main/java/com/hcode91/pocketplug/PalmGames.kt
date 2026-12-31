package com.hcode91.pocketplug

import java.io.File
import java.io.InputStream
import java.io.RandomAccessFile
import java.util.zip.ZipInputStream

/**
 * The Palms' games. Each is a folder with its program (.prc) and data (.pdb); beside them the core keeps the memory of the
 * Palm it runs on, one hidden file for each model. No Android in here, so it can be tested.
 */
class PalmGames(val dir: File) {
    /** a Palm file: [name] is its database's own, by which it's started */
    class Db(val file: String, val name: String, val type: String, val creator: String, val size: Long)

    class Game(val title: String, val folder: File) {
        val files: List<File> get() = folder.listFiles()?.filter { it.isFile && !it.name.startsWith(".") }?.sortedBy { it.name.lowercase() } ?: emptyList()
        /** what can be started, the biggest first */
        val programs: List<Db> get() = files.mapNotNull { f -> db(f.name, f.inputStream().use { i -> ByteArray(78).also { b -> var n = 0; while (n < 78) { val r = i.read(b, n, 78 - n); if (r < 0) break; n += r } } }, f.length()) }
            .filter { it.type == "appl" }.sortedByDescending { it.size }
    }

    companion object {
        private val GREY = Regex("gr[ae]y|mono|b&w|bw(?![a-z])", RegexOption.IGNORE_CASE); private val COLOUR = Regex("colou?r", RegexOption.IGNORE_CASE)
        val EXTS = setOf("prc", "pdb", "pqa")
        fun ext(name: String) = name.substringAfterLast('.', "").lowercase()
        fun last(name: String) = name.substringAfterLast('/').substringAfterLast('\\')
        fun clean(name: String) = last(name).replace(Regex("[\\x00-\\x1f/\\\\:*?\"<>|]"), "_").trim().trimStart('.').ifEmpty { "Game" }
        /** a file's name as a title */
        fun title(name: String) = clean(name).let { if (ext(it).length in 2..4) it.substringBeforeLast('.') else it }.replace('_', ' ').replace(Regex(" +"), " ").trim().ifEmpty { "Game" }
        fun plain(s: String) = s.replace(Regex("[(\\[].*"), "").lowercase().filter { it.isLetterOrDigit() }

        fun db(file: String, head: ByteArray, size: Long): Db? {
            val n = GameLibrary.palmName(head) ?: return null
            return Db(file, n, GameLibrary.palmType(head), GameLibrary.palmCreator(head), size)      // (types can be shorter than four letters)
        }

        /** the program that starts the game: the one named as the game is, or the biggest */
        fun start(g: Game): String? {
            val p = g.programs.ifEmpty { return null }; val t = plain(g.title)
            return (p.firstOrNull { plain(it.name) == t || plain(it.file.substringBeforeLast('.')) == t } ?: p[0]).name
        }
    }

    private class F(val path: String, val data: ByteArray) { val db = db(last(path), data, data.size.toLong()); val folder get() = path.substringBeforeLast('/', "") }

    init { dir.mkdirs() }

    fun list(): List<Game> = (dir.listFiles() ?: emptyArray()).filter { it.isDirectory && !it.name.startsWith(".") }.map { Game(it.name, it) }.sortedBy { it.title.lowercase() }
    /** the game of this title; a name that goes on after it will do. With a colour and a grey version, the one for this Palm's screen */
    fun find(title: String, grey: Boolean = false): Game? {
        val l = list(); val t = plain(title)
        l.firstOrNull { it.title.equals(title, true) }?.let { return it }
        if (t.isEmpty()) return null
        val same = l.filter { plain(it.title) == t }.ifEmpty { if (t.length < 5) emptyList() else l.filter { val p = plain(it.title); p.startsWith(t) || p.length >= 5 && t.startsWith(p) } }
        val g = GREY; val c = COLOUR
        return same.firstOrNull { (if (grey) g else c).containsMatchIn(it.title) } ?: same.firstOrNull { !(if (grey) c else g).containsMatchIn(it.title) } ?: same.firstOrNull()
    }
    /** a Palm with nothing added to it */
    val bare: File get() = File(dir, ".bare").apply { mkdirs() }

    /**
     * Adds picked files. An archive or a disc is one game under its own name, or several when more than one of its folders
     * has a program (a colour and a grey version, a collection). Loose programs are a game each, with the data files that
     * have the same creator code; data alone goes to [current]. Returns the games they went to.
     */
    fun add(files: List<Pair<String, InputStream>>, current: Game? = null): List<Game> {
        val got = LinkedHashSet<String>()
        val loose = ArrayList<F>()
        for ((name, ins) in files) when (ext(name)) {
            "zip" -> { val l = ArrayList<F>(); unzip(ins, "", l, 0); got += sort(title(name), l) }
            "iso", "bin", "img" -> { val l = ArrayList<F>(); disc(ins, "", l); got += sort(title(name), l) }
            in EXTS -> F(clean(name), ins.readBytes()).let { if (it.db != null) loose += it }
        }
        if (loose.isNotEmpty()) got += each(loose, title(loose.firstOrNull { it.db!!.type == "appl" }?.path ?: loose[0].path), current)
        return got.mapNotNull { t -> list().firstOrNull { it.title == t } }
    }

    /** programs with their data by creator; data that belongs to none goes with all of them */
    private fun each(l: List<F>, name: String, current: Game?): Set<String> {
        val apps = l.filter { it.db!!.type == "appl" }.groupBy { it.db!!.creator }
        if (apps.isEmpty()) return current?.let { store(it.title, l) } ?: emptySet()
        if (apps.size == 1) return store(name, l)
        val rest = l.filter { it.db!!.creator !in apps }
        return apps.flatMap { (c, a) -> store(title(a.maxByOrNull { it.data.size }!!.path), l.filter { it.db!!.creator == c } + rest) }.toSet()
    }

    private fun sort(name: String, l: List<F>): Set<String> {
        val good = l.filter { it.db != null }
        val folders = good.filter { it.db!!.type == "appl" }.map { it.folder }.distinct()
        if (folders.isEmpty()) return emptySet()
        // the same program twice beside itself (one for colour, one for black and white): two games, named by their files
        if (folders.size == 1) { val apps = good.filter { it.db!!.type == "appl" }
            if (apps.size > 1 && apps.map { it.db!!.creator }.distinct().size == 1 && (apps.map { it.db!!.name.lowercase() }.distinct().size < apps.size || apps.any { COLOUR.containsMatchIn(last(it.path)) } && apps.any { GREY.containsMatchIn(last(it.path)) }))
                return apps.flatMap { a -> store("$name (${title(a.path)})", good.filter { it === a || it.db!!.type != "appl" }) }.toSet() }
        // many programs side by side are a collection; one or two are a game and its tool
        if (folders.size == 1) return if (good.filter { it.db!!.type == "appl" }.map { it.db!!.creator }.distinct().size > 3) each(good, name, null) else store(name, good)
        return folders.flatMap { f ->
            val mine = good.filter { it.folder == f } + good.filter { it.folder !in folders && (it.folder.isEmpty() || f.startsWith(it.folder) || it.folder.startsWith("$f/")) }
            // two versions of one game keep its name; games of their own have theirs
            val names = folders.map { x -> good.first { it.folder == x && it.db!!.type == "appl" }.db!!.name }.distinct()
            store(if (names.size == 1) "$name (${title(f)})" else title(f), mine)
        }.toSet()
    }

    private fun store(title: String, files: List<F>): Set<String> {
        if (files.isEmpty()) return emptySet()
        val folder = list().firstOrNull { it.title.equals(title, true) }?.folder ?: File(dir, title)
        folder.mkdirs()
        for (f in files) File(folder, clean(f.path)).writeBytes(f.data)
        return setOf(folder.name)
    }

    private fun unzip(ins: InputStream, at: String, out: ArrayList<F>, depth: Int) {
        val z = ZipInputStream(ins.buffered(1 shl 16)); var total = 0L
        while (true) {
            val e = z.nextEntry ?: break
            if (e.isDirectory || e.name.contains("__MACOSX/")) continue
            val p = at + e.name.replace('\\', '/').trimStart('/')
            when (ext(p)) {
                "zip" -> if (depth < 3) unzip(object : java.io.FilterInputStream(z) { override fun close() {} }, p.substringBeforeLast('.') + "/", out, depth + 1)
                "iso", "bin", "img" -> disc(z, at, out)
                in EXTS -> { val d = z.readBytes(); total += d.size; if (total > 64L shl 20) return; out += F(p, d) }
            }
        }
    }

    /** the Palm files on a CD image: plain sectors (.iso) or whole ones (.bin) */
    private fun disc(ins: InputStream, at: String, out: ArrayList<F>) {
        val tmp = File(dir, ".disc")
        try {
            tmp.outputStream().use { o -> ins.copyTo(o, 1 shl 16) }
            RandomAccessFile(tmp, "r").use { f -> iso(f, at, out) }
        } finally { tmp.delete() }
    }

    private fun iso(f: RandomAccessFile, at: String, out: ArrayList<F>) {
        val h = ByteArray(16); if (f.length() < 17 * 2048) return
        f.readFully(h)
        val raw = h[0].toInt() == 0 && (1..10).all { h[it] == 0xff.toByte() } && h[11].toInt() == 0
        val step = if (raw) 2352L else 2048L; val off = if (!raw) 0 else if (h[15].toInt() == 2) 24 else 16
        fun read(sector: Long, size: Int): ByteArray? {
            if (size < 0 || size > 64 shl 20 || sector < 0 || (sector + (size + 2047) / 2048) * step > f.length() + step) return null
            val b = ByteArray((size + 2047) / 2048 * 2048)
            for (i in 0 until b.size / 2048) { f.seek((sector + i) * step + off); val n = f.read(b, i * 2048, 2048); if (n <= 0) return null }
            return b.copyOf(size)
        }
        fun le(b: ByteArray, i: Int) = (b[i].toLong() and 255) or ((b[i + 1].toLong() and 255) shl 8) or ((b[i + 2].toLong() and 255) shl 16) or ((b[i + 3].toLong() and 255) shl 24)
        var root: ByteArray? = null; var joliet = false
        for (s in 16L..31L) {
            val d = read(s, 2048) ?: break
            if (String(d, 1, 5, Charsets.ISO_8859_1) != "CD001" || d[0].toInt() == -1) break
            val j = d[0].toInt() == 2 && d[88].toInt() == 0x25 && d[89].toInt() == 0x2f
            if (d[0].toInt() == 1 && root == null || j) { root = d.copyOfRange(156, 190); joliet = j }
        }
        val seen = HashSet<Long>(); var total = 0L
        fun walk(rec: ByteArray, path: String, depth: Int) {
            if (depth > 12 || !seen.add(le(rec, 2))) return
            val d = read(le(rec, 2), le(rec, 10).toInt()) ?: return
            var i = 0
            while (i < d.size) {
                val n = d[i].toInt() and 255
                if (n < 34 || i + n > d.size) { i = (i / 2048 + 1) * 2048; continue }
                val r = d.copyOfRange(i, i + n); i += n
                val nl = r[32].toInt() and 255; if (33 + nl > r.size || nl == 1 && r[33] in 0..1) continue
                val name = String(r, 33, nl, if (joliet) Charsets.UTF_16BE else Charsets.ISO_8859_1).substringBefore(';').trimEnd('.')
                if (r[25].toInt() and 2 != 0) walk(r, "$path$name/", depth + 1)
                else if (ext(name) in EXTS) read(le(r, 2), le(r, 10).toInt())?.let { b -> total += b.size; if (total < 64L shl 20) out += F(path + name, b) }
            }
        }
        root?.let { walk(it, at, 0) }
    }
}
