package com.hcode91.pocketplug

import java.io.File
import java.io.RandomAccessFile

/**
 * A story file: what it is, and what a Blorb packs around it (pictures, title, cover).
 * Blorb: http://www.eblong.com/zarf/blorb/ - an IFF file with an index of numbered resources.
 */
class StoryFile(private val file: File) {
    /** picture number -> where its data is in the file */
    private val pictures = HashMap<Int, LongArray>()
    var title = ""; private set
    var author = ""; private set
    var about = ""; private set
    private var cover = -1

    init {
        runCatching {
            RandomAccessFile(file, "r").use { f ->
                val head = ByteArray(12); f.readFully(head)
                if (isBlorb(head)) chunks(f) { id, at, size ->
                    fun bytes() = ByteArray(size.toInt()).also { f.seek(at); f.readFully(it) }
                    when (id) {
                        "RIdx" -> { val b = bytes()
                            for (i in 0 until be(b, 0).coerceAtMost((b.size - 4) / 12)) if (String(b, 4 + i * 12, 4, Charsets.ISO_8859_1) == "Pict") {
                                val start = be(b, 12 + i * 12).toLong(); val h = ByteArray(8); f.seek(start); f.readFully(h)
                                pictures[be(b, 8 + i * 12)] = longArrayOf(start + 8, be(h, 4).toLong())
                            } }
                        "Fspc" -> cover = be(bytes(), 0)
                        "IFmd" -> { val x = String(bytes(), Charsets.UTF_8); title = tag(x, "title"); author = tag(x, "author"); about = tag(x, "description") }
                    }
                }
            }
        }
    }

    fun picture(n: Int): ByteArray? = pictures[n]?.let { (at, size) ->
        if (size !in 1..(64L shl 20)) null else runCatching { RandomAccessFile(file, "r").use { f -> f.seek(at); ByteArray(size.toInt()).also { f.readFully(it) } } }.getOrNull()
    }
    fun cover(): ByteArray? = if (cover >= 0) picture(cover) else null

    companion object {
        private fun be(b: ByteArray, o: Int) = (b[o].toInt() and 255 shl 24) or (b[o + 1].toInt() and 255 shl 16) or (b[o + 2].toInt() and 255 shl 8) or (b[o + 3].toInt() and 255)
        private fun isBlorb(h: ByteArray) = h.size >= 12 && String(h, 0, 4, Charsets.ISO_8859_1) == "FORM" && String(h, 8, 4, Charsets.ISO_8859_1) == "IFRS"

        private fun chunks(f: RandomAccessFile, each: (String, Long, Long) -> Unit) {
            var at = 12L; val h = ByteArray(8)
            while (at + 8 <= f.length()) {
                f.seek(at); f.readFully(h)
                val size = be(h, 4).toLong() and 0xffffffffL
                if (at + 8 + size > f.length()) break
                each(String(h, 0, 4, Charsets.ISO_8859_1), at + 8, size)
                at += 8 + size + (size and 1)
            }
        }

        /** The machine a story file is for, by what's in it, or null if it isn't one. */
        fun machine(d: ByteArray): String? {
            fun at(o: Int) = if (d.size >= o + 4) String(d, o, 4, Charsets.ISO_8859_1) else ""
            if (at(0) == "Glul") return "glulx"
            // Hugo: the version, two letters, and the date it was compiled as its serial number
            if (d.size > 1024 && d[0] in 20..39 && d[5] == '-'.code.toByte() && d[8] == '-'.code.toByte() && (3..10).all { it == 5 || it == 8 || d[it] in 32..57 }) return "hugo"
            if (!isBlorb(d)) return null
            var o = 12
            while (o + 8 <= d.size) {
                when (at(o)) { "GLUL" -> return "glulx"; "ZCOD" -> return "zmachine" }
                val n = be(d, o + 4); if (n < 0 || n > d.size - o - 8) break
                o += 8 + n + (n and 1)
            }
            return null
        }

        /** The title a Blorb gives its story, in memory (for the import). */
        fun titleIn(d: ByteArray): String {
            if (!isBlorb(d)) return ""
            var o = 12
            while (o + 8 <= d.size) {
                val n = be(d, o + 4); if (n < 0 || n > d.size - o - 8) break
                if (String(d, o, 4, Charsets.ISO_8859_1) == "IFmd") return tag(String(d, o + 8, n, Charsets.UTF_8), "title")
                o += 8 + n + (n and 1)
            }
            return ""
        }

        private fun tag(x: String, t: String): String = Regex("<$t>(.*?)</$t>", setOf(RegexOption.DOT_MATCHES_ALL)).find(x)?.groupValues?.get(1).orEmpty()
            .replace(Regex("<br\\s*/?>"), "\n").replace(Regex("<[^>]+>"), "").replace("&lt;", "<").replace("&gt;", ">").replace("&quot;", "\"").replace("&apos;", "'").replace("&amp;", "&").trim()
    }
}
