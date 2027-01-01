package com.hcode91.pocketplug

import com.android.dx.command.dexer.Main
import java.io.File
import java.io.InputStream
import java.util.zip.CRC32
import java.util.zip.ZipInputStream

/** A Java game for phones: a .jar with a manifest that names its MIDlets. Its programs are turned into Android's once ([ready]). */
object J2me {
    const val ENTRY = "META-INF/MANIFEST.MF"

    /** "Name: value" lines, as in a manifest or a .jad; a line that starts with a space goes on with the one before */
    fun attributes(text: String): LinkedHashMap<String, String> {
        val m = LinkedHashMap<String, String>(); var last: String? = null
        for (l in text.trimStart('\uFEFF').split('\n').map { it.trimEnd('\r') }) {
            if (l.startsWith(" ") && last != null) { m[last] = m[last] + l.drop(1); continue }
            val i = l.indexOf(':'); if (i <= 0) continue
            last = l.substring(0, i).trim(); m[last] = l.substring(i + 1).trim()
        }
        return m
    }

    /** the manifest of a phone game, or null if [jar] isn't one */
    fun manifest(jar: InputStream): Map<String, String>? = runCatching {
        ZipInputStream(jar).use { z -> generateSequence { z.nextEntry }.firstOrNull { it.name.equals(ENTRY, true) }?.let { attributes(String(z.readBytes(), Charsets.UTF_8)) } }
    }.getOrNull()?.takeIf { m -> m.keys.any { it.startsWith("MIDlet-") } }

    /** what the import makes of a file: games and the .jad files that go with them, also in archives in archives */
    fun games(name: String, data: ByteArray, depth: Int = 0, each: (title: String, jar: ByteArray, jad: String?) -> Unit) {
        if (data.size < 22 || data[0] != 'P'.code.toByte() || data[1] != 'K'.code.toByte()) return
        manifest(data.inputStream())?.let { m -> each(m["MIDlet-Name"].orEmpty().ifBlank { base(name) }, data, null); return }
        if (depth > 2) return
        val inner = ArrayList<Pair<String, ByteArray>>(); val jads = HashMap<String, String>()
        runCatching { ZipInputStream(data.inputStream()).use { z -> while (true) { val e = z.nextEntry ?: break; val ext = e.name.substringAfterLast('.').lowercase()
            if (!e.isDirectory && ext in setOf("jar", "zip")) inner += e.name to z.readBytes() else if (ext == "jad") jads[base(e.name).lowercase()] = String(z.readBytes(), Charsets.UTF_8) } } }
        for ((n, d) in inner) games(n, d, depth + 1) { t, j, jad -> each(t, j, jad ?: jads[base(n).lowercase()] ?: jads.values.singleOrNull()?.takeIf { inner.size == 1 }) }
    }
    private fun base(n: String) = n.substringAfterLast('/').substringAfterLast('\\').substringBeforeLast('.')

    /** the .jad's text is kept beside the game */
    fun jad(jar: File) = File(jar.path + ".jad")

    /** everything the game's manifest and .jad say, complete enough for the library */
    fun about(jar: File): Map<String, String> {
        val m = LinkedHashMap(manifest(jar.inputStream().buffered()).orEmpty())
        if (jad(jar).isFile) for ((k, v) in attributes(jad(jar).readText())) m.putIfAbsent(k, v)
        for ((k, v) in listOf("MIDlet-Name" to jar.nameWithoutExtension, "MIDlet-Vendor" to "Unknown", "MIDlet-Version" to "1.0")) if (m[k].isNullOrBlank()) m[k] = v
        return m
    }

    /** the screen a game was most likely made for */
    fun screen(name: String, about: Map<String, String>): Pair<Int, Int> {
        for (k in listOf("Nokia-MIDlet-Original-Display-Size", "MIDlet-ScreenSize", "MIDlet-Original-Display-Size")) about[k]?.split(',', 'x', ' ')?.mapNotNull { it.trim().toIntOrNull() }?.takeIf { it.size >= 2 && ok(it[0], it[1]) }?.let { return it[0] to it[1] }
        Regex("(?<!\\d)(\\d{3})\\s*[xX*_]\\s*(\\d{3})(?!\\d)").find(name)?.let { val (a, b) = it.destructured; if (ok(a.toInt(), b.toInt())) return a.toInt() to b.toInt() }
        return if (about["MIDlet-Screen-Mode"].equals("landscape", true) || about["Nokia-MIDlet-App-Orientation"].equals("landscape", true)) (if (about["MIDlet-Touch-Support"].equals("true", true)) 640 to 360 else 320 to 240) else 240 to 320
    }
    private fun ok(w: Int, h: Int) = w in 96..1080 && h in 65..1920

    /** the folder a game runs from: its .jar, its manifest, and its programs as Android's; made on the first start */
    fun folder(root: File, jar: File) = File(root, "converted/" + jar.nameWithoutExtension.replace(Regex("[^A-Za-z0-9 _().-]"), "_").trim())
    fun isReady(dir: File, jar: File) = File(dir, "converted.dex").isFile && File(dir, "from").let { it.isFile && it.readText() == stamp(jar) }
    private fun stamp(jar: File) = "$VERSION ${jar.length()} ${CRC32().apply { update(jar.readBytes()) }.value}"
    private const val VERSION = 1

    /** @throws Exception when the programs can't be converted */
    fun make(dir: File, jar: File) {
        dir.deleteRecursively(); dir.mkdirs()
        jar.copyTo(File(dir, "res.jar"), true)
        File(dir, "converted.dex.conf").writeText(about(jar).entries.joinToString("") { "${it.key}: ${it.value}\n" })
        if (!convert) return
        var bad: Throwable? = null
        Thread(null, { try { Main.main(arrayOf("--no-optimize", "--core-library", "--output=" + File(dir, "converted.dex").path, File(dir, "res.jar").path)) } catch (t: Throwable) { bad = t } }, "dx", 16L shl 20).apply { start(); join() }
        bad?.let { throw RuntimeException(it.message ?: it.toString(), it) }
        if (!File(dir, "converted.dex").isFile) throw RuntimeException("the game's programs can't be read")
        File(dir, "from").writeText(stamp(jar))
    }
    /** (not in tests, which run the game's own classes) */
    var convert = true
}
