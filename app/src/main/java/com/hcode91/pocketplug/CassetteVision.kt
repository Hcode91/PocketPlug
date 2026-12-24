// PocketPlug - Epoch Cassette Vision cassettes, in the shapes they come in
// SPDX-License-Identifier: GPL-2.0-or-later

package com.hcode91.pocketplug

import java.io.ByteArrayOutputStream
import java.util.zip.ZipInputStream

/**
 * A cassette is two ROMs in one chip: 0x4d0 bytes of patterns and 0xf00 of program. Here it is one file, patterns
 * first. They are found in MAME's zips (two files a game), and as C++ source in the packs made for the PD777 emulator.
 */
object CassetteVision {
    const val PATTERNS = 0x4d0
    const val PROGRAM = 0xf00
    const val SIZE = PATTERNS + PROGRAM

    /** Every cassette in a file: a zip (zips inside it too), a .cpp or a joined dump. Names are without extensions. */
    fun extract(name: String, data: ByteArray, depth: Int = 0): List<Pair<String, ByteArray>> {
        val base = name.substringAfterLast('/').substringAfterLast('\\').substringBeforeLast('.')
        if (data.size == SIZE) return listOf(base to data)
        if (name.endsWith(".cpp", ignoreCase = true)) return listOfNotNull(fromSource(String(data, Charsets.UTF_8))?.let { base to it })
        if (depth > 3 || data.size < 4 || data[0] != 'P'.code.toByte() || data[1] != 'K'.code.toByte()) return emptyList()
        val out = ArrayList<Pair<String, ByteArray>>()
        val programs = ArrayList<Pair<String, ByteArray>>(); val patterns = ArrayList<Pair<String, ByteArray>>()
        ZipInputStream(data.inputStream()).use { z ->
            var e = z.nextEntry
            while (e != null) {
                if (!e.isDirectory) {
                    val b = z.readBytes()
                    when (b.size) {
                        PROGRAM -> programs += e.name to b
                        PATTERNS -> patterns += e.name to b
                        else -> out += extract(e.name, b, depth + 1)
                    }
                }
                e = z.nextEntry
            }
        }
        // the two halves of a game share the start of their names (d777c005prog.s01, d777c005_pat.s01)
        for ((n, prog) in programs) {
            val pat = if (programs.size == 1 && patterns.size == 1) patterns[0] else patterns.maxByOrNull { it.first.commonPrefixWith(n).length } ?: continue
            out += (if (programs.size == 1) base else n.substringAfterLast('/').substringBeforeLast('.')) to pat.second + prog
        }
        return out
    }

    /** PD777's rom.cpp: address, code pairs and binary pattern rows, back to the two ROMs as they are in the chip */
    fun fromSource(text: String): ByteArray? {
        fun body(array: String): String? = Regex(Regex.escape(array) + "\\[[^\\]]*\\]\\s*=\\s*\\{([^}]*)\\}").find(text)?.groupValues?.get(1)?.replace(Regex("//[^\n]*"), "")
        fun numbers(s: String) = Regex("0[xX][0-9a-fA-F]+|0b[01]+|\\d+").findAll(s).map { m ->
            val v = m.value
            when { v.startsWith("0b") -> v.drop(2).toInt(2); v.startsWith("0x") || v.startsWith("0X") -> v.drop(2).toInt(16); else -> v.toInt() }
        }.toList()
        val raw = numbers(body("rawRom") ?: return null); val p7 = numbers(body("patternRom") ?: return null); val p8 = numbers(body("patternRom8") ?: return null)
        if (raw.size < 2 * 0x700 || p7.size != 686 || p8.size != 98) return null
        val rom = IntArray(0x800) { 0xffff }      // the 128th word of each page doesn't exist
        for (i in 0 until raw.size / 2) rom[raw[2 * i] and 0x7ff] = raw[2 * i + 1]
        val bits = ByteArray(PATTERNS)
        var i7 = 0; var i8 = 0
        for (n in 0 until 0x80) {
            if (n and 7 == 7) continue
            val wide = n >= 0x70; val w = if (wide) 8 else 7
            for (y in 0 until 7) {
                val v = if (wide) p8[i8++] else p7[i7++]
                for (x in 0 until w) if (v shr (w - 1 - x) and 1 != 0) {
                    val at = (if (wide) 3 else 4) + x + 11 * y + n * 77
                    bits[at / 8] = (bits[at / 8].toInt() or (0x80 shr (at % 8))).toByte()
                }
            }
        }
        return ByteArrayOutputStream(SIZE).apply {
            write(bits)
            for (a in 0 until PROGRAM / 2) { write(rom[a] shr 8); write(rom[a] and 0xff) }
        }.toByteArray()
    }
}
