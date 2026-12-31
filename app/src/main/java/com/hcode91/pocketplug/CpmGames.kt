package com.hcode91.pocketplug

import java.io.File
import java.io.InputStream
import java.util.zip.ZipInputStream

/**
 * The CP/M computer's programs. Each game is a folder of its own, which is the computer's drive A: the program (.COM)
 * with the files it came with, and what it saves. No Android in here, so it can be tested.
 */
class CpmGames(val dir: File) {
    class Game(val title: String, val folder: File) {
        val files: List<File> get() = folder.listFiles()?.filter { it.isFile && !it.name.startsWith(".") }?.sortedBy { it.name.lowercase() } ?: emptyList()
        /** what can be started, without ".COM" */
        val programs: List<String> get() = files.filter { ext(it.name) == "com" }.map { it.name.substringBeforeLast('.').uppercase() }
    }

    companion object {
        private val BAD = "<>,;:=?*[]/\\"
        fun ext(name: String) = name.substringAfterLast('.', "").lowercase()
        fun last(name: String) = name.substringAfterLast('/').substringAfterLast('\\')
        fun clean(name: String) = last(name).replace(Regex("[\\x00-\\x1f/\\\\:*?\"<>|]"), "_").trim().trimStart('.').ifEmpty { "Game" }

        /** a name as CP/M has it, in capitals; null when it can't have it (longer than 8 + 3 letters, or odd ones) */
        fun cpmName(name: String): String? {
            val n = last(name); val a = n.substringBeforeLast('.', n); val b = if ('.' in n) n.substringAfterLast('.') else ""
            if (a.isEmpty() || a.length > 8 || b.length > 3 || '.' in a || n.any { it.code !in 33..126 || it in BAD }) return null
            return n.uppercase()
        }

        fun plain(s: String) = s.replace(Regex("[(\\[].*"), "").lowercase().filter { it.isLetterOrDigit() }

        /** the program that starts the game: the only one, or the one whose name is the title's; null = ask */
        fun start(g: Game): String? {
            val p = g.programs.ifEmpty { return null }
            if (p.size == 1) return p[0]
            val t = plain(g.title)
            return p.firstOrNull { plain(it) == t } ?: p.filter { it.length >= 4 && t.startsWith(plain(it)) }.singleOrNull() ?: p.filter { t.length >= 4 && plain(it).startsWith(t) }.singleOrNull()
        }

        /** the files in a .LBR library: one after the other, named in its first sectors */
        fun lbr(d: ByteArray): List<Pair<String, ByteArray>> {
            fun w(i: Int) = (d[i].toInt() and 255) or ((d[i + 1].toInt() and 255) shl 8)
            if (d.size < 128 || d[0].toInt() != 0 || (1..11).any { d[it] != 32.toByte() }) return emptyList()
            val out = ArrayList<Pair<String, ByteArray>>()
            for (i in 1 until minOf(w(14) * 4, d.size / 32)) {
                val o = i * 32
                if (d[o].toInt() != 0) continue
                val s = String(d, o + 1, 11, Charsets.ISO_8859_1)
                val n = cpmName(s.substring(0, 8).trim() + "." + s.substring(8).trim())?.removeSuffix(".") ?: continue
                val from = w(o + 12) * 128; val len = w(o + 14) * 128 - (d[o + 26].toInt() and 127)
                if (from <= 0 || len < 0 || from + len > d.size) continue
                out += n to d.copyOfRange(from, from + len)
            }
            return out
        }
    }

    init { dir.mkdirs() }

    fun list(): List<Game> = (dir.listFiles() ?: emptyArray()).filter { it.isDirectory && !it.name.startsWith(".") }.map { Game(it.name, it) }.sortedBy { it.title.lowercase() }
    fun find(title: String): Game? = list().let { l -> l.firstOrNull { it.title.equals(title, true) } ?: l.firstOrNull { plain(it.title).isNotEmpty() && plain(it.title) == plain(title) } }

    private fun put(folder: File, name: String, data: ByteArray) {
        folder.mkdirs()
        val to = File(folder, name)
        // what is there already may have been written by the game
        if (to.exists()) return
        val part = File(folder, ".part"); part.writeBytes(data)
        if (!part.renameTo(to)) { to.writeBytes(data); part.delete() }
    }

    /**
     * Adds picked files. A .zip or .lbr is one game under its own name; a .zip with several folders that each have a
     * program, or with more archives in it, is several. Loose files are one game, named after the first program among
     * them, or go to [current] when there's no program. Returns the games they went to.
     */
    fun add(files: List<Pair<String, InputStream>>, current: Game? = null): List<Game> {
        val got = LinkedHashSet<String>()
        val loose = ArrayList<Pair<String, ByteArray>>()
        for ((name, ins) in files) when (ext(name)) {
            "zip" -> got += unzip(ins, clean(name).substringBeforeLast('.'), 0)
            "lbr" -> got += store(clean(name).substringBeforeLast('.'), lbr(ins.readBytes()))
            else -> cpmName(name)?.let { loose += it to ins.readBytes() }
        }
        if (loose.isNotEmpty()) {
            val coms = loose.filter { ext(it.first) == "com" }.map { it.first.substringBeforeLast('.') }
            // programs without any data are a game each
            if (coms.size > 1 && coms.size == loose.size) for (f in loose) got += store(f.first.substringBeforeLast('.'), listOf(f))
            else (coms.firstOrNull() ?: current?.title)?.let { got += store(it, loose) }
        }
        return got.mapNotNull { t -> list().firstOrNull { it.title == t } }
    }

    private fun store(title: String, files: List<Pair<String, ByteArray>>): Set<String> {
        if (files.isEmpty()) return emptySet()
        val old = list().firstOrNull { it.title.equals(title, true) }
        val folder = old?.folder ?: File(dir, title)
        for ((n, d) in files) put(folder, n, d)
        return setOf(folder.name)
    }

    private fun unzip(ins: InputStream, title: String, depth: Int): Set<String> {
        val got = LinkedHashSet<String>()
        val folders = LinkedHashMap<String, ArrayList<Pair<String, ByteArray>>>()
        val z = ZipInputStream(ins.buffered(1 shl 16))
        var total = 0L
        while (true) {
            val e = z.nextEntry ?: break
            if (e.isDirectory || e.name.contains("__MACOSX/")) continue
            val n = clean(e.name)
            if (ext(n) == "zip" && depth < 3) { got += unzip(object : java.io.FilterInputStream(z) { override fun close() {} }, n.substringBeforeLast('.'), depth + 1); continue }
            val f = e.name.replace('\\', '/').substringBeforeLast('/', "")
            if (ext(n) == "lbr") { val l = lbr(z.readBytes()); if (l.isNotEmpty()) folders.getOrPut(f) { ArrayList() } += l; continue }
            val c = cpmName(e.name) ?: continue
            val d = z.readBytes(); total += d.size
            if (total > 64L shl 20) break
            folders.getOrPut(f) { ArrayList() } += c to d
        }
        val games = folders.filter { (_, l) -> l.any { ext(it.first) == "com" } }
        if (games.size > 1) for ((f, l) in games) got += store(clean(f).let { if (it == "Game") title else it }, l)
        else if (games.size == 1) {
            // one program: files in other folders belong to it as well, unless their names are taken
            val all = LinkedHashMap<String, ByteArray>(); for ((n, d) in games.values.first()) all.putIfAbsent(n, d)
            for (l in folders.values) for ((n, d) in l) all.putIfAbsent(n, d)
            got += store(title, all.toList())
        }
        return got
    }
}
