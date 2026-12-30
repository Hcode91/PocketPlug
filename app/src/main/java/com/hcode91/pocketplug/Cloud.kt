package com.hcode91.pocketplug

import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.HandlerThread
import android.os.ParcelFileDescriptor
import android.os.ProxyFileDescriptorCallback
import android.os.storage.StorageManager
import android.system.ErrnoException
import android.system.Os
import android.system.OsConstants
import java.io.File
import java.io.InputStream
import java.util.zip.CRC32
import java.util.zip.ZipInputStream
import org.apache.commons.compress.archivers.sevenz.SevenZFile
import org.apache.commons.compress.utils.SeekableInMemoryByteChannel

/**
 * Files kept in the user's cloud storage instead of on the phone: ROM sets and games are fetched
 * when a machine starts and handed to it as memory files (memfd), so nothing is written to
 * storage. Big games (discs, whole-game zips) are streamed: the machine reads through a file
 * descriptor whose reads are answered from the network, a piece at a time.
 *
 * References: "drive:<content uri>" (Google Drive or any app in Android's file picker; the app keeps
 * only the permission to read it) and "mega:<folder>|<handle>|<key>|<name>" (see Mega).
 */
object Cloud {
    /** above this a game is streamed rather than held in memory */
    const val STREAM_OVER = 192L shl 20

    fun isMega(ref: String) = ref.startsWith("mega:")
    fun isDrive(ref: String) = ref.startsWith("drive:")
    fun driveUri(ref: String): Uri = Uri.parse(ref.removePrefix("drive:"))

    fun name(ctx: Context, ref: String): String = when {
        isMega(ref) -> Mega.fromRef(ref)?.name ?: "file"
        else -> runCatching {
            ctx.contentResolver.query(driveUri(ref), arrayOf(android.provider.OpenableColumns.DISPLAY_NAME), null, null, null)?.use {
                if (it.moveToFirst()) it.getString(0) else null
            }
        }.getOrNull() ?: "file"
    }

    fun size(ctx: Context, ref: String): Long = when {
        isMega(ref) -> Mega.fromRef(ref)?.let { Mega.downloadUrl(it).second } ?: -1
        else -> runCatching {
            ctx.contentResolver.query(driveUri(ref), arrayOf(android.provider.OpenableColumns.SIZE), null, null, null)?.use {
                if (it.moveToFirst() && !it.isNull(0)) it.getLong(0) else -1L
            }
        }.getOrNull() ?: -1
    }

    /** The whole file, in memory. */
    fun readAll(ctx: Context, ref: String, progress: (String) -> Unit): ByteArray {
        val name = name(ctx, ref)
        if (isMega(ref)) {
            val n = Mega.fromRef(ref) ?: throw IllegalStateException("A saved MEGA link is damaged: add it again")
            var last = 0L
            return Mega.readAll(n) { got, total ->
                if (got - last > (1 shl 20) || got == total) { last = got; progress("$name: ${got shr 20} of ${total shr 20} MB") }
            }
        }
        progress("$name…")
        return ctx.contentResolver.openInputStream(driveUri(ref))?.use { it.readBytes() }
            ?: throw IllegalStateException("$name can't be opened any more (was it moved or deleted?)")
    }

    // ---- memory files ----

    /** A file that exists only in memory, readable by the cores as /proc/self/fd/<fd>. */
    fun memFile(ctx: Context, name: String, data: ByteArray): ParcelFileDescriptor {
        if (Build.VERSION.SDK_INT >= 30) {
            val fd = Os.memfd_create(name.take(200), 0)
            try {
                var off = 0
                while (off < data.size) off += Os.write(fd, data, off, data.size - off)
                return ParcelFileDescriptor.dup(fd)
            } finally { Os.close(fd) }
        }
        // Android 8 to 10 have no memory files: a cache file, removed as soon as it's open
        val f = File(ctx.cacheDir, ".cloud-${System.nanoTime()}")
        try {
            f.writeBytes(data)
            return ParcelFileDescriptor.open(f, ParcelFileDescriptor.MODE_READ_ONLY)
        } finally { f.delete() }
    }

    fun path(pfd: ParcelFileDescriptor) = "/proc/self/fd/${pfd.fd}"

    // ---- streaming ----

    private val streamThread by lazy { HandlerThread("PocketPlug-cloud").apply { start() } }

    /** A read-only descriptor for a big file, fetched piece by piece as it's read. */
    fun stream(ctx: Context, ref: String): ParcelFileDescriptor {
        if (isDrive(ref)) {
            // the file picker's app (Drive) answers reads itself
            return ctx.contentResolver.openFileDescriptor(driveUri(ref), "r")
                ?: throw IllegalStateException("${name(ctx, ref)} can't be opened any more")
        }
        val n = Mega.fromRef(ref) ?: throw IllegalStateException("A saved MEGA link is damaged: add it again")
        var (url, size) = Mega.downloadUrl(n)
        val sm = ctx.getSystemService(StorageManager::class.java)
        val cb = object : ProxyFileDescriptorCallback() {
            private val BLOCK = 1 shl 20
            private val cache = object : LinkedHashMap<Long, ByteArray>(16, 0.75f, true) {
                override fun removeEldestEntry(e: MutableMap.MutableEntry<Long, ByteArray>) = size > 48
            }
            private fun block(i: Long): ByteArray = cache[i] ?: run {
                val off = i * BLOCK
                val len = minOf(BLOCK.toLong(), size - off).toInt()
                val b = try { Mega.readRange(url, n, off, len) } catch (e: Exception) {
                    // download links expire: get a fresh one and try once more
                    url = Mega.downloadUrl(n).first
                    Mega.readRange(url, n, off, len)
                }
                cache[i] = b
                b
            }
            override fun onGetSize() = size
            override fun onRead(offset: Long, want: Int, data: ByteArray): Int {
                try {
                    var done = 0
                    while (done < want && offset + done < size) {
                        val pos = offset + done
                        val b = block(pos / BLOCK)
                        val inBlock = (pos % BLOCK).toInt()
                        val take = minOf(want - done, b.size - inBlock)
                        if (take <= 0) break
                        System.arraycopy(b, inBlock, data, done, take)
                        done += take
                    }
                    return done
                } catch (e: Exception) {
                    throw ErrnoException("read", OsConstants.EIO)
                }
            }
            override fun onRelease() { cache.clear() }
        }
        return sm.openProxyFileDescriptor(ParcelFileDescriptor.MODE_READ_ONLY, cb, Handler(streamThread.looper))
    }

    // ---- ROM sets ----

    /**
     * The machine's files found in an archive (or a bare file), by the same rules as importing:
     * checksum first, then name, then a unique size. Returns spec name → contents.
     */
    fun matchSet(m: MachineDef, fileName: String, data: ByteArray, have: MutableMap<String, ByteArray>) {
        fun take(entry: String, bytes: ByteArray) {
            val base = entry.substringAfterLast('/').substringAfterLast('\\')
            if (base.endsWith(".zip", true)) {
                ZipInputStream(bytes.inputStream()).use { z ->
                    var e = z.nextEntry
                    while (e != null) { if (!e.isDirectory) take(e.name, z.readBytes()); e = z.nextEntry }
                }
                return
            }
            val crc = CRC32().apply { update(bytes) }.value
            val spec = m.roms.firstOrNull { it.crc == crc && it.size == bytes.size.toLong() && it.name !in have }
                ?: m.roms.firstOrNull { it.name.equals(base, true) && it.name !in have }
                ?: m.roms.filter { it.size == bytes.size.toLong() && it.name !in have }.singleOrNull()
                ?: return
            have[spec.name] = bytes
        }
        when {
            isZip(data) -> ZipInputStream(data.inputStream()).use { z ->
                var e = z.nextEntry
                while (e != null) { if (!e.isDirectory) take(e.name, z.readBytes()); e = z.nextEntry }
            }
            is7z(data) -> SevenZFile.builder().setSeekableByteChannel(SeekableInMemoryByteChannel(data)).get().use { z ->
                var e = z.nextEntry
                while (e != null) { if (!e.isDirectory) take(e.name, readAll(z.getInputStream(e))); e = z.nextEntry }
            }
            else -> take(fileName, data)
        }
    }

    private fun readAll(s: InputStream) = s.readBytes()
    fun isZip(b: ByteArray) = b.size > 4 && b[0] == 'P'.code.toByte() && b[1] == 'K'.code.toByte()
    fun is7z(b: ByteArray) = b.size > 6 && b[0] == 0x37.toByte() && b[1] == 0x7a.toByte() && b[2] == 0xbc.toByte() && b[3] == 0xaf.toByte()

    /** Fetches a machine's cloud sources and returns its files, in memory. */
    fun fetchSet(ctx: Context, m: MachineDef, progress: (String) -> Unit): Map<String, ByteArray> {
        val have = LinkedHashMap<String, ByteArray>()
        for (ref in RomStore.cloudRefs(ctx, m)) {
            val data = readAll(ctx, ref, progress)
            matchSet(m, name(ctx, ref), data, have)
        }
        return have
    }
}

/**
 * The memory files and streams for the machine about to start: made by the machine list (which
 * shows the download's progress) and taken over by the emulator screen, which closes them.
 */
object CloudSession {
    private val files = HashMap<String, ParcelFileDescriptor>()
    /** the cloud game's file name (its extension tells the core what kind of file it is) */
    @Volatile var cartName: String? = null

    @Synchronized fun clear() { files.values.forEach { runCatching { it.close() } }; files.clear(); cartName = null }
    @Synchronized fun put(key: String, pfd: ParcelFileDescriptor) { files.remove(key)?.let { runCatching { it.close() } }; files[key] = pfd }
    /** hands a file over to its new owner (null: none) */
    @Synchronized fun take(key: String): ParcelFileDescriptor? = files.remove(key)

    /** What a launch needs from the cloud: the set's files not on the phone, and a cloud game. */
    fun needs(ctx: Context, m: MachineDef, cart: File?): Boolean =
        (cart != null && cart.name.endsWith(".cloud")) || RomStore.cloudOnly(ctx, m).isNotEmpty()

    /** Fetches everything [needs] says, into memory files and streams. Runs on a background thread. */
    fun prepare(ctx: Context, m: MachineDef, cart: File?, progress: (String) -> Unit) {
        clear()
        val missing = RomStore.cloudOnly(ctx, m)
        if (missing.isNotEmpty()) {
            val got = Cloud.fetchSet(ctx, m, progress)
            for (spec in missing) {
                val b = got[spec.name] ?: if (spec.optional) continue else throw IllegalStateException("${spec.name} wasn't in the cloud files any more")
                put("rom:${spec.name}", Cloud.memFile(ctx, spec.name, b))
            }
        }
        if (cart != null && cart.name.endsWith(".cloud")) {
            val c = RomStore.cloudCart(cart) ?: throw IllegalStateException("This cloud game's entry is damaged: add it again")
            val fileName = Cloud.name(ctx, c.ref)
            if (m.cartDisc || m.cartWholeZip || c.size > Cloud.STREAM_OVER) {
                progress("Connecting to ${c.title}…")
                put("cart", Cloud.stream(ctx, c.ref))
                cartName = fileName
            } else {
                var data = Cloud.readAll(ctx, c.ref, progress)
                // a zip of one dump (as cartridges are often kept): the dump inside
                if (Cloud.isZip(data)) {
                    val inner = ArrayList<Pair<String, ByteArray>>()
                    ZipInputStream(data.inputStream()).use { z ->
                        var e = z.nextEntry
                        while (e != null) { if (!e.isDirectory) inner += e.name to z.readBytes(); e = z.nextEntry }
                    }
                    inner.sortBy { it.first }
                    data = when {
                        inner.size == 1 -> inner[0].second
                        // one cartridge on several chips: the dumps in their order, as importing does
                        m.cartJoin -> java.io.ByteArrayOutputStream().apply { RomStore.inChipOrder(inner).forEach { write(it.second) } }.toByteArray()
                        else -> inner.firstOrNull()?.second ?: data
                    }
                }
                put("cart", Cloud.memFile(ctx, c.title, data))
                cartName = if (Cloud.isZip(data)) fileName else fileName.substringBeforeLast('.') + ".bin"
            }
        }
    }
}
