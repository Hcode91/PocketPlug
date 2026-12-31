package com.hcode91.pocketplug

import android.app.Service
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Binder
import android.os.IBinder
import java.io.BufferedOutputStream
import java.io.File
import java.io.FilterInputStream
import java.io.InputStream
import java.io.OutputStream
import java.util.concurrent.atomic.AtomicLong
import java.util.zip.Deflater
import java.util.zip.ZipInputStream

/**
 * Runs the CDC mainframe with PLATO (DtCyber, third_party/dtcyber) in a process of its own, for as long as it's
 * bound. It stops by itself when the terminal lets go: the disks are kept and the process ends.
 */
class PlatoHostService : Service() {
    private external fun hostRun(dir: String, port: Int)
    private external fun hostStop()

    override fun onCreate() {
        super.onCreate()
        System.loadLibrary("dtcyber")
        // one that is still stopping ends its process, and this service comes back in a fresh one
        Thread({ hostRun(PlatoHost.dir(this).absolutePath, PlatoHost.PORT); android.os.Process.killProcess(android.os.Process.myPid()) }, "dtcyber").start()
    }

    override fun onBind(intent: Intent?): IBinder = Binder()
    override fun onUnbind(intent: Intent?): Boolean { hostStop(); return false }
}

/** The mainframe's files on the phone, and what it's doing. */
object PlatoHost {
    const val PORT = 18705
    private const val PIECE = 65536
    val DISKS = listOf("DQ10", "DQ11", "DQ12", "DQ13", "DQ20_BINARY", "DQ21_CYB0", "DQ22_CYB1", "DQ23_PUB0", "DQ24_PUB1", "DQ25_UOL")

    fun dir(ctx: Context) = File(ctx.filesDir, "plato").apply { mkdirs() }
    fun installed(ctx: Context) = File(dir(ctx), "installed").exists()

    /** "starting <stage> <seconds>", "ready", "stopped" or "error <why>" */
    fun status(ctx: Context): String = runCatching { File(dir(ctx), "status").readText() }.getOrDefault("")
    fun clearStatus(ctx: Context) { File(dir(ctx), "status").delete() }

    fun remove(ctx: Context) { dir(ctx).deleteRecursively() }

    /** Takes the ready-to-run system out of its .zip: the disks in deflated pieces (host.c), the rest as it is. The error, or null. */
    fun install(raw: InputStream, to: File, read: AtomicLong): String? {
        File(to, "installed").delete()
        for (n in listOf("base", "state", "work")) File(to, n).deleteRecursively()
        to.listFiles()?.filter { it.name.endsWith(".ovl") }?.forEach { it.delete() }
        val base = File(to, "base").apply { mkdirs() }
        val memory = File(to, "state/persistence").apply { mkdirs() }
        val got = HashSet<String>()
        val counted = object : FilterInputStream(raw) {
            override fun read(): Int = super.read().also { if (it >= 0) read.addAndGet(1) }
            override fun read(b: ByteArray, o: Int, l: Int): Int = super.read(b, o, l).also { if (it > 0) read.addAndGet(it.toLong()) }
        }
        val z = ZipInputStream(counted.buffered(1 shl 17))
        while (true) {
            val e = z.nextEntry ?: break
            if (e.isDirectory) continue
            val name = e.name.substringAfterLast('/')
            val folder = e.name.substringBeforeLast('/', "").substringAfterLast('/')
            when {
                folder == "disks" && name in DISKS -> { BufferedOutputStream(File(base, "$name.pz").outputStream(), 1 shl 17).use { pack(z, it) }; got += name }
                name == "ds.tap" -> { File(to, "ds.tap").outputStream().use { z.copyTo(it, 1 shl 17) }; got += name }
                folder == "persistence" -> { File(memory, name).outputStream().use { z.copyTo(it, 1 shl 17) }; got += name }
            }
        }
        val missing = (DISKS + "ds.tap" + "cmStore" + "ecsStore" + "ppStore") - got
        if (missing.isNotEmpty()) return if (got.isEmpty()) "That isn't the ready-to-run system: the .zip has disks named DQ10, DQ11 ... in it" else "The .zip is incomplete: ${missing.joinToString()} missing"
        File(to, "installed").writeText("1")
        return null
    }

    /** a disk as pieces of 64 KB, each deflated, then where each one is (offset, length; 0 = empty), their number, the table's place, "PPZ1" */
    internal fun pack(ins: InputStream, out: OutputStream) {
        val d = Deflater(1)
        val piece = ByteArray(PIECE); val packed = ByteArray(PIECE + 1024)
        val table = java.io.ByteArrayOutputStream()
        fun le(v: Long, n: Int) = ByteArray(n) { (v shr (8 * it)).toByte() }
        var at = 0L; var count = 0
        while (true) {
            var have = 0
            while (have < PIECE) { val n = ins.read(piece, have, PIECE - have); if (n < 0) break; have += n }
            if (have == 0) break
            piece.fill(0, have, PIECE)
            var len = 0
            if (piece.any { it != 0.toByte() }) {
                d.reset(); d.setInput(piece); d.finish()
                while (!d.finished()) len += d.deflate(packed, len, packed.size - len)
                out.write(packed, 0, len)
            }
            table.write(le(if (len == 0) 0 else at, 8)); table.write(le(len.toLong(), 4))
            at += len; count++
            if (have < PIECE) break
        }
        d.end()
        out.write(table.toByteArray()); out.write(le(count.toLong(), 4)); out.write(le(at, 8)); out.write("PPZ1".toByteArray())
    }

    fun install(ctx: Context, uri: Uri, read: AtomicLong): String? {
        val ins = ctx.contentResolver.openInputStream(uri) ?: return "Can't open that file"
        return ins.use { install(it, dir(ctx), read) }
    }

    // ---- lessons ----
    class Lesson(val file: String, val title: String, val group: String)

    fun lessons(ctx: Context): List<Lesson> = ctx.assets.open("plato_lessons.txt").bufferedReader().readLines()
        .mapNotNull { l -> l.split('|').takeIf { it.size == 3 && !l.startsWith("#") }?.let { Lesson(it[0], it[1], it[2]) } }

    private fun signOn(label: String, user: String, group: String, password: String, ok: String, bad: String) = """
        :$label
        clear
        wait 60 to begin|user name
        quiet 60
        if 2 un$label
        key 0d
        wait 40 user name
        if 0 $bad
        :un$label
        quiet 60
        clear
        type $user
        key 0d
        wait 30 user group
        if 0 $bad
        quiet 30
        type $group
        key 0d
        wait 30 password
        if 0 $bad
        quiet 30
        clear
        type $password
        key 0d
        wait 60 NEXT to continue|Choose a lesson
        if 2 $ok
        if 0 $bad
        quiet 40
        key 0d
        wait 90 Choose a lesson
        if 0 $bad
        goto $ok
    """

    private fun choose(label: String, file: String, then: String) = """
        :$label
        quiet 40
        clear
        type $file
        key 12
        quiet 90
        wait 2 condense
        if 0 $then
        clear
        key 12
        goto $then
    """

    /** What the terminal does by itself: signs on as the system's guest and starts [file] (null: stops at the list of lessons). */
    fun script(file: String?, port: Int = PORT): String {
        val s = StringBuilder("connect 127.0.0.1:$port\n")
        s.append(signOn("start", "guest", "guests", "public", if (file == null) "end" else "pick", "again"))
        s.append("""
            :again
            connect 127.0.0.1:$port
            quiet 300
            upto 2 start
            say PLATO didn't let us in. Try again in a moment.
            goto end
        """)
        if (file != null) s.append(choose("pick", file, if (file == "0empire") "empire" else "opened"))
        // some old lessons don't compile cleanly on this release; PLATO asks, and they run all the same
        if (file != null && file != "0empire") s.append("""
            :opened
            wait 40 CONDENSE errors
            if 0 end
            quiet 40
            key 12
            goto end
        """)
        // Empire wants its files matched to the system's name once: its own page for the administrator does it
        if (file == "0empire") {
            s.append("""
                :empire
                wait 60 not available now|seudonym
                if 1 fix
                goto end
                :fix
                upto 1 fix2
                goto end
                :fix2
                connect 127.0.0.1:$port
            """)
            s.append(signOn("admin", "admin", "s", "passme", "adminpick", "end"))
            s.append(choose("adminpick", file, "adminkeys"))
            s.append("""
                :adminkeys
                wait 60 SHIFT-LAB
                if 0 back
                quiet 60
                key 0f
                quiet 90
                key 1d
                quiet 120
                :back
                connect 127.0.0.1:$port
                goto start
            """)
        }
        s.append("\n:end\n")
        return s.lines().map { it.trim() }.filter { it.isNotEmpty() }.joinToString("\n")
    }
}
