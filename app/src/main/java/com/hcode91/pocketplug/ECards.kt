package com.hcode91.pocketplug

import java.io.File
import java.io.InputStream
import java.util.zip.ZipInputStream

/** Cards for the Game Boy Advance's e-Reader: the dotcodes of their strips (.raw, .bin), kept for all e-Reader cartridges together. */
class ECards(private val dir: File) {
    /** [files] are one card, or the strips of one program in their order */
    class Card(val title: String, val files: List<File>)

    companion object {
        private val SIZES = setOf(1308, 1344, 1871, 1872, 2076, 2111, 2112, 2911, 2912)
        private val PART = Regex(" \\((?:Card|Strip|Part) (\\d+)\\)", RegexOption.IGNORE_CASE)
        fun isEReader(rom: File?): Boolean = runCatching { rom!!.inputStream().use { s -> val b = ByteArray(0xb0); var n = 0; while (n < b.size) { val r = s.read(b, n, b.size - n); if (r <= 0) break; n += r }; n == b.size && String(b, 0xac, 4, Charsets.US_ASCII) in setOf("PSAE", "PSAJ", "PEAJ") } }.getOrDefault(false)
        /** what a card belongs to: "NES-e", "Pokemon-e TCG - Aquapolis" */
        fun series(title: String) = title.split(" - ").let { p -> if (p.size < 2) "Others" else if (p.size > 2) p[0] + " - " + p[1] else p[0] }
        fun group(names: List<String>): List<Pair<String, List<String>>> =
            names.groupBy { it.substringBeforeLast('.').replace(PART, "") }.map { (t, l) -> t to l.sortedBy { PART.findAll(it).fold(0) { a, m -> a * 100 + m.groupValues[1].toInt() } } }.sortedBy { it.first.lowercase() }
    }

    fun list(): List<Card> = group(dir.list()?.filter { !it.startsWith(".") }.orEmpty()).map { (t, l) -> Card(t, l.map { File(dir, it) }) }

    /** Adds a card, or every card in a .zip, also in zips within it. Returns how many there were. */
    fun add(name: String, s: InputStream, told: (Int) -> Unit = {}): Int {
        dir.mkdirs(); var n = 0
        fun take(path: String, data: ByteArray, depth: Int) {
            val file = path.replace('\\', '/').substringAfterLast('/'); val ext = file.substringAfterLast('.', "").lowercase()
            if (ext == "zip" && depth < 3) { ZipInputStream(data.inputStream()).use { z -> var e = z.nextEntry; while (e != null) { if (!e.isDirectory) take(e.name, z.readBytes(), depth + 1); e = z.nextEntry } }; return }
            if (ext !in setOf("raw", "bin") || data.size !in SIZES) return
            File(dir, file.replace(Regex("[\\\\/:*?\"<>|]"), "_")).writeBytes(data); n++; if (n % 50 == 0) told(n)
        }
        if (name.lowercase().endsWith(".zip")) ZipInputStream(s.buffered()).use { z -> var e = z.nextEntry; while (e != null) { if (!e.isDirectory && e.size < 1 shl 24) take(e.name, z.readBytes(), 1); e = z.nextEntry } }
        else take(name, s.readBytes(), 0)
        return n
    }
}
