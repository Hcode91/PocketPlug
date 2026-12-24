package com.hcode91.pocketplug

import android.content.Context
import android.net.Uri
import java.io.File
import java.io.InputStream
import java.util.zip.ZipInputStream

/**
 * The FM TOWNS's disks: CDs, floppies and hard disks the user has added, kept in the app's own folder so
 * games can save to them. A CD made of several files (.cue + .bin) is a folder; everything else is one file.
 */
class TownsDisks(private val ctx: Context) {
    enum class Kind(val folder: String) { CD("cd"), FLOPPY("floppy"), HARD_DISK("harddisk") }

    companion object {
        val CD_SHEETS = listOf("cue", "ccd", "mds")
        val CD_FILES = setOf("cue", "ccd", "mds", "chd", "iso", "bin", "img", "mdf", "sub")
        val FLOPPIES = setOf("d77", "d88", "rdd", "hdm", "xdf", "fdi0", "dup", "flp", "fd0")
        val HARD_DISKS = setOf("h0", "h1", "h2", "h3", "h4", "hd0", "hd", "hdd", "hda", "hds", "hdimg")
        /** sizes of raw floppy images (1.44 MB, 1.23 MB, 1.2 MB, 720 KB, 640 KB) */
        val FLOPPY_SIZES = setOf(1474560L, 1261568L, 1228800L, 737280L, 655360L)

        fun ext(name: String) = name.substringAfterLast('.', "").lowercase()
        fun clean(name: String) = name.substringAfterLast('/').substringAfterLast('\\').replace(Regex("[\\x00-\\x1f/\\\\:*?\"<>|]"), "_").ifEmpty { "disk" }

        /** What a file is, by its name and size (null: not a disk) */
        fun kindOf(name: String, size: Long): Kind? {
            val e = ext(name)
            return when {
                e in FLOPPIES -> Kind.FLOPPY
                e in HARD_DISKS -> Kind.HARD_DISK
                e == "chd" || e == "iso" || e in CD_SHEETS || e == "mdf" -> Kind.CD
                e == "bin" || e == "img" || e == "ima" -> if (size in FLOPPY_SIZES) Kind.FLOPPY else Kind.CD
                else -> null
            }
        }

        /** A formatted 1.23 MB floppy (FAT12, 1024-byte sectors, the FM TOWNS's own format) for saved games */
        fun blankFloppy(): ByteArray {
            val d = ByteArray(1261568)
            val boot = intArrayOf(0xeb, 0x3c, 0x90, 'P'.code, 'P'.code, 'L'.code, 'U'.code, 'G'.code, ' '.code, ' '.code, ' '.code,
                0x00, 0x04, 1, 1, 0, 2, 192, 0, 0xd0, 0x04, 0xfe, 2, 0, 8, 0, 2, 0, 0, 0, 0, 0)
            for ((i, b) in boot.withIndex()) d[i] = b.toByte()
            d[510] = 0x55; d[511] = 0xaa.toByte()
            for (fat in 0..1) { val o = 1024 * (1 + fat * 2); d[o] = 0xfe.toByte(); d[o + 1] = -1; d[o + 2] = -1 }
            return d
        }
    }

    val root = File(ctx.filesDir, "fmtowns").apply { mkdirs() }
    fun dir(k: Kind) = File(root, k.folder).apply { mkdirs() }
    val settings = File(root, "cmos.bin")

    /** the added disks, by name */
    fun list(k: Kind): List<File> = dir(k).listFiles()?.filter { !it.name.startsWith(".") && (it.isFile || image(it) != null) }?.sortedBy { it.name.lowercase() } ?: emptyList()
    fun find(k: Kind, name: String?): File? = name?.let { File(dir(k), it) }?.takeIf { it.exists() }
    fun label(f: File): String = if (f.isDirectory) f.name else f.nameWithoutExtension

    /** the file the machine opens for an entry of the list: a CD folder's sheet */
    fun image(f: File): File? {
        if (f.isFile) return f
        val files = f.listFiles()?.filter { it.isFile && !it.name.endsWith(".fixed.cue") && !it.name.endsWith(".made.cue") } ?: return null
        for (e in CD_SHEETS) files.firstOrNull { ext(it.name) == e }?.let { return it }
        return files.filter { ext(it.name) in CD_FILES }.maxByOrNull { it.length() }
    }

    fun delete(f: File) { f.deleteRecursively() }

    class Added(val kind: Kind, val file: File)

    /** a free name in the folder */
    private fun free(k: Kind, name: String): File {
        var f = File(dir(k), name)
        val base = name.substringBeforeLast('.'); val e = name.substringAfterLast('.', "")
        var n = 2
        while (f.exists()) { f = File(dir(k), if (e.isEmpty()) "$base ($n)" else "$base ($n).$e"); n++ }
        return f
    }

    /**
     * Files picked together, or a .zip (also a zip inside a zip): each floppy, hard disk, .chd and .iso becomes an
     * entry of its own; a .cue / .ccd / .mds goes into one folder with the tracks that came with it.
     * [progress] gets the megabytes copied so far. Runs off the main thread.
     */
    fun add(uris: List<Uri>, nameOf: (Uri) -> String, progress: (Long) -> Unit): List<Added> {
        val added = ArrayList<Added>()
        val temp = File(root, ".adding").apply { deleteRecursively(); mkdirs() }
        var total = 0L
        var shown = 0L
        fun save(ins: InputStream, to: File) {
            to.outputStream().use { o ->
                val buf = ByteArray(1 shl 16)
                while (true) {
                    val n = ins.read(buf)
                    if (n < 0) break
                    o.write(buf, 0, n)
                    total += n
                    if (total - shown > 4_000_000) { shown = total; progress(total / 1_000_000) }
                }
            }
        }
        /** what came together: loose files of one zip (or one pick) */
        fun settle(group: File, title: String) {
            val files = group.listFiles()?.filter { it.isFile } ?: return
            val sheets = files.filter { ext(it.name) in CD_SHEETS }
            var rest = files
            if (sheets.isNotEmpty()) {
                val parts = files.filter { ext(it.name) in CD_FILES && ext(it.name) != "chd" && ext(it.name) != "iso" && it.length() !in FLOPPY_SIZES }
                val name = if (sheets.size == 1) sheets[0].nameWithoutExtension else title
                if (sheets.size == 1) {
                    val to = free(Kind.CD, clean(name))
                    to.mkdirs()
                    for (p in parts) p.renameTo(File(to, p.name))
                    added += Added(Kind.CD, to)
                } else for (s in sheets) {
                    // several discs: each sheet takes the tracks it names (or that share its name)
                    val text = if (ext(s.name) == "cue") s.readText(Charsets.ISO_8859_1).lowercase() else ""
                    val mine = parts.filter { it != s && ext(it.name) !in CD_SHEETS && (text.contains(it.name.lowercase()) || it.nameWithoutExtension.equals(s.nameWithoutExtension, true)) }
                    val to = free(Kind.CD, clean(s.nameWithoutExtension))
                    to.mkdirs()
                    s.renameTo(File(to, s.name))
                    for (p in mine) p.renameTo(File(to, p.name))
                    added += Added(Kind.CD, to)
                }
                rest = files.filter { it.exists() && it !in parts }
            }
            for (f in rest) {
                val k = kindOf(f.name, f.length()) ?: continue
                if (k == Kind.CD && f.length() < 2048 * 16) continue
                val to = free(k, clean(f.name))
                if (f.renameTo(to)) added += Added(k, to)
            }
        }
        var groups = 0
        fun unzip(ins: InputStream, title: String, depth: Int) {
            val group = File(temp, "g${groups++}").apply { mkdirs() }
            val z = ZipInputStream(ins.buffered(1 shl 16))
            while (true) {
                val e = z.nextEntry ?: break
                if (e.isDirectory) continue
                val name = clean(e.name)
                if (ext(name) == "zip" && depth < 3) unzip(object : java.io.FilterInputStream(z) { override fun close() {} }, name.substringBeforeLast('.'), depth + 1)
                else if (ext(name) in CD_FILES || ext(name) in FLOPPIES || ext(name) in HARD_DISKS || ext(name) == "ima") {
                    // the same name in two folders of the zip mustn't overwrite the first
                    var to = File(group, name); var n = 2
                    while (to.exists()) { to = File(group, "${name.substringBeforeLast('.')} ($n).${ext(name)}"); n++ }
                    save(z, to)
                }
            }
            settle(group, title)
        }
        try {
            val loose = File(temp, "loose").apply { mkdirs() }
            for (u in uris) {
                val name = clean(nameOf(u))
                ctx.contentResolver.openInputStream(u)?.use { ins ->
                    if (ext(name) == "zip") unzip(ins, name.substringBeforeLast('.'), 0) else save(ins, File(loose, name))
                }
            }
            settle(loose, "Disc")
        } finally {
            temp.deleteRecursively()
        }
        return added
    }

    fun newFloppy(): File {
        var n = 1
        while (File(dir(Kind.FLOPPY), "Blank disk $n.hdm").exists()) n++
        return File(dir(Kind.FLOPPY), "Blank disk $n.hdm").apply { writeBytes(blankFloppy()) }
    }
}
