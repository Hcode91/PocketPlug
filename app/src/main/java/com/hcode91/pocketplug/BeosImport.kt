package com.hcode91.pocketplug

import android.content.Context
import android.net.Uri
import java.io.File
import java.io.InputStream
import java.io.PushbackInputStream
import java.io.SequenceInputStream
import java.util.Collections
import java.util.concurrent.atomic.AtomicLong
import java.util.zip.ZipInputStream

/** Copying the user's files for the BeOS PC. Off the main thread. */
object BeosImport {
    private fun save(ins: InputStream, to: File, copied: AtomicLong) {
        to.outputStream().use { o ->
            val buf = ByteArray(1 shl 17)
            while (true) { val n = ins.read(buf); if (n < 0) break; o.write(buf, 0, n); copied.addAndGet(n.toLong()) }
        }
    }

    fun copyFile(ctx: Context, u: Uri, to: File, copied: AtomicLong) {
        (ctx.contentResolver.openInputStream(u) ?: throw java.io.IOException("Can't open that file")).use { save(it, to, copied) }
    }

    /** the parts of a split .zip in their order: name.z01, name.z02 ... name.zip */
    fun <T> partOrder(files: List<Pair<T, String>>): List<Pair<T, String>> =
        files.sortedBy { (_, n) -> Regex("\\.z(\\d+)$", RegexOption.IGNORE_CASE).find(n)?.groupValues?.get(1)?.toInt() ?: Int.MAX_VALUE }

    /** the disc image among what was picked (loose, zipped, or in a .zip of several parts) into [to] */
    fun copyDisc(ctx: Context, files: List<Pair<Uri, String>>, to: File, copied: AtomicLong) {
        val zip = files.any { it.second.lowercase().endsWith(".zip") }
        if (!zip && files.any { Regex("\\.z\\d+$", RegexOption.IGNORE_CASE).containsMatchIn(it.second) }) throw java.io.IOException("The last part of the .zip is missing: pick the .zip together with its .z01, .z02 ... parts")
        if (!zip) {
            // a .cue comes with the .bin, which is the one that counts
            val best = files.firstOrNull { f -> listOf(".iso", ".img", ".image", ".bin", ".mdf", ".nrg", ".be").any { f.second.lowercase().endsWith(it) } } ?: files.first()
            copyFile(ctx, best.first, to, copied)
            return
        }
        val streams = partOrder(files.filter { Regex("\\.(zip|z\\d+)$", RegexOption.IGNORE_CASE).containsMatchIn(it.second) })
            .map { ctx.contentResolver.openInputStream(it.first) ?: throw java.io.IOException("Can't open ${it.second}") }
        SequenceInputStream(Collections.enumeration(streams)).use { if (!unzipDisc(it, to, copied, 0)) throw java.io.IOException("There's no disc image in that .zip") }
    }

    /** the first big file of a .zip */
    fun unzipDisc(raw: InputStream, to: File, copied: AtomicLong, depth: Int): Boolean {
        val ins = PushbackInputStream(raw.buffered(1 shl 17), 4)
        // a split .zip starts with a mark of its own
        val head = ByteArray(4); var have = 0
        while (have < 4) { val n = ins.read(head, have, 4 - have); if (n < 0) break; have += n }
        if (!(have == 4 && head[0] == 0x50.toByte() && head[1] == 0x4b.toByte() && head[2] == 7.toByte() && head[3] == 8.toByte())) ins.unread(head, 0, have)
        val z = ZipInputStream(ins)
        while (true) {
            val e = z.nextEntry ?: return false
            if (e.isDirectory) continue
            val n = e.name.lowercase()
            if (n.endsWith(".zip") && depth < 2) { if (unzipDisc(object : java.io.FilterInputStream(z) { override fun close() {} }, to, copied, depth + 1)) return true; continue }
            if (listOf(".txt", ".jpg", ".png", ".pdf", ".cue", ".ccd", ".sub", ".nfo", ".htm", ".html", ".url", ".gif").any { n.endsWith(it) }) continue
            save(z, to, copied)
            if (to.length() > 40_000_000) return true
        }
    }
}
