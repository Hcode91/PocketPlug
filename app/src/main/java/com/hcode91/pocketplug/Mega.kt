package com.hcode91.pocketplug

import java.io.ByteArrayOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.util.Base64
import javax.crypto.Cipher
import javax.crypto.spec.IvParameterSpec
import javax.crypto.spec.SecretKeySpec
import org.json.JSONArray
import org.json.JSONObject

/**
 * Reads files from MEGA share links without MEGA's app: file links (mega.nz/file/H#K, or the
 * old #!H!K form) and folder links (mega.nz/folder/H#K). MEGA encrypts every file with AES-128
 * in counter mode, keyed by the link, so any byte range can be fetched and decrypted on its own;
 * nothing is written to storage.
 */
object Mega {
    private const val API = "https://g.api.mega.co.nz/cs"

    /** One file: [folder] is the folder link's handle for files reached through a folder link. */
    data class Node(val handle: String, val name: String, val size: Long, val key: ByteArray, val nonce: ByteArray, val folder: String? = null) {
        /** "mega:" reference kept by the app (see Cloud) */
        fun ref(): String = "mega:" + listOf(folder ?: "", handle, b64(key + nonce), name.replace('|', '_')).joinToString("|")
    }

    class MegaException(msg: String) : Exception(msg)

    // ---- links ----
    data class Link(val folder: Boolean, val handle: String, val key: ByteArray)

    fun parseLink(url: String): Link? {
        val u = url.trim()
        Regex("""mega\.(?:nz|co\.nz)/(file|folder)/([A-Za-z0-9_-]+)#([A-Za-z0-9_,-]+)""").find(u)?.let {
            return Link(it.groupValues[1] == "folder", it.groupValues[2], unb64(it.groupValues[3]))
        }
        Regex("""mega\.(?:nz|co\.nz)/#(F?)!([A-Za-z0-9_-]+)!([A-Za-z0-9_,-]+)""").find(u)?.let {
            return Link(it.groupValues[1] == "F", it.groupValues[2], unb64(it.groupValues[3]))
        }
        return null
    }

    /** The files a link points at: the file itself, or every file in the folder and its subfolders. */
    fun list(url: String): List<Node> {
        val link = parseLink(url) ?: throw MegaException("That isn't a MEGA file or folder link (with its key)")
        return if (link.folder) listFolder(link) else listOf(fileInfo(link))
    }

    private fun fileInfo(link: Link): Node {
        if (link.key.size != 32) throw MegaException("The link's key is incomplete")
        val (k, nonce) = splitKey(link.key)
        val r = api(JSONObject().put("a", "g").put("p", link.handle), null)
        val name = attrName(unb64(r.getString("at")), k) ?: "file"
        return Node(link.handle, name, r.getLong("s"), k, nonce)
    }

    private fun listFolder(link: Link): List<Node> {
        if (link.key.size != 16) throw MegaException("The folder link's key is incomplete")
        val r = api(JSONObject().put("a", "f").put("c", 1).put("r", 1).put("ca", 1), link.handle)
        val f = r.getJSONArray("f")
        val out = ArrayList<Node>()
        for (i in 0 until f.length()) {
            val n = f.getJSONObject(i)
            if (n.optInt("t", -1) != 0) continue   // files only
            // "k" is "<owner>:<node key encrypted with the folder key>" (sometimes several, '/'-separated)
            val enc = n.optString("k").split('/').firstNotNullOfOrNull { part -> part.substringAfter(':', "").takeIf { it.isNotEmpty() } } ?: continue
            val nodeKey = aesEcbDecrypt(unb64(enc), link.key)
            if (nodeKey.size < 32) continue
            val (k, nonce) = splitKey(nodeKey.copyOf(32))
            val name = attrName(unb64(n.getString("a")), k) ?: continue
            out += Node(n.getString("h"), name, n.optLong("s"), k, nonce, folder = link.handle)
        }
        return out.sortedBy { it.name.lowercase() }
    }

    /** a "mega:" reference back to a node */
    fun fromRef(ref: String): Node? {
        val p = ref.removePrefix("mega:").split('|')
        if (p.size < 4) return null
        val kn = runCatching { unb64(p[2]) }.getOrNull() ?: return null
        if (kn.size != 24) return null
        return Node(p[1], p[3], -1, kn.copyOfRange(0, 16), kn.copyOfRange(16, 24), p[0].ifEmpty { null })
    }

    /** where the node's (encrypted) bytes are, and its size */
    fun downloadUrl(n: Node): Pair<String, Long> {
        val req = JSONObject().put("a", "g").put("g", 1).put("ssl", 2)
        if (n.folder != null) req.put("n", n.handle) else req.put("p", n.handle)
        val r = api(req, n.folder)
        if (!r.has("g")) throw MegaException("MEGA says this file isn't available")
        return r.getString("g") to r.getLong("s")
    }

    /** The whole file, decrypted, in memory. */
    fun readAll(n: Node, progress: (Long, Long) -> Unit = { _, _ -> }): ByteArray {
        val (url, size) = downloadUrl(n)
        if (size > Int.MAX_VALUE - 64) throw MegaException("${n.name} is too big to hold in memory")
        val c = URL(url).openConnection() as HttpURLConnection
        c.connectTimeout = 20000; c.readTimeout = 60000
        val out = ByteArrayOutputStream(size.toInt())
        c.inputStream.use { inp ->
            val buf = ByteArray(1 shl 16)
            var got = 0L
            while (true) {
                val r = inp.read(buf)
                if (r < 0) break
                out.write(buf, 0, r)
                got += r
                progress(got, size)
            }
        }
        c.disconnect()
        val data = out.toByteArray()
        if (data.size.toLong() != size) throw MegaException("${n.name}: the download stopped early")
        return ctr(data, 0, n.key, n.nonce)
    }

    /** [len] bytes at [offset], decrypted (for streaming big files). */
    fun readRange(url: String, n: Node, offset: Long, len: Int): ByteArray {
        // MEGA's download links take a byte range as "/<first>-<last>" on the end
        val c = URL("$url/$offset-${offset + len - 1}").openConnection() as HttpURLConnection
        c.connectTimeout = 20000; c.readTimeout = 60000
        val data = c.inputStream.use { it.readBytes() }
        c.disconnect()
        return ctr(data, offset, n.key, n.nonce)
    }

    // ---- crypto ----
    /** a 32-byte node key: AES key = first half XOR second half, counter nonce = bytes 16-23 */
    fun splitKey(k32: ByteArray): Pair<ByteArray, ByteArray> {
        val k = ByteArray(16) { (k32[it].toInt() xor k32[it + 16].toInt()).toByte() }
        return k to k32.copyOfRange(16, 24)
    }

    /** AES-CTR from a byte offset: counter block = nonce (8 bytes) + block number (64-bit big-endian) */
    fun ctr(data: ByteArray, offset: Long, key: ByteArray, nonce: ByteArray): ByteArray {
        val block = offset / 16
        val skip = (offset % 16).toInt()
        val iv = ByteArray(16)
        System.arraycopy(nonce, 0, iv, 0, 8)
        for (i in 0 until 8) iv[15 - i] = (block ushr (8 * i)).toByte()
        val c = Cipher.getInstance("AES/CTR/NoPadding")
        c.init(Cipher.DECRYPT_MODE, SecretKeySpec(key, "AES"), IvParameterSpec(iv))
        if (skip > 0) c.update(ByteArray(skip))
        return c.doFinal(data)
    }

    private fun aesEcbDecrypt(data: ByteArray, key: ByteArray): ByteArray {
        val c = Cipher.getInstance("AES/ECB/NoPadding")
        c.init(Cipher.DECRYPT_MODE, SecretKeySpec(key, "AES"))
        return c.doFinal(data.copyOf((data.size + 15) / 16 * 16))
    }

    /** a node's attributes: AES-CBC (zero IV), "MEGA{...json...}" */
    fun attrName(enc: ByteArray, key: ByteArray): String? {
        val c = Cipher.getInstance("AES/CBC/NoPadding")
        c.init(Cipher.DECRYPT_MODE, SecretKeySpec(key, "AES"), IvParameterSpec(ByteArray(16)))
        val s = String(c.doFinal(enc.copyOf((enc.size + 15) / 16 * 16)), Charsets.UTF_8).trimEnd('\u0000')
        if (!s.startsWith("MEGA{")) return null
        return runCatching { JSONObject(s.substring(4)).optString("n") }.getOrNull()?.ifEmpty { null }
    }

    fun unb64(s: String): ByteArray = Base64.getUrlDecoder().decode(s.replace(",", "").trimEnd('='))
    fun b64(b: ByteArray): String = Base64.getUrlEncoder().withoutPadding().encodeToString(b)

    // ---- the API ----
    private var seq = (System.nanoTime() and 0x7fffffff)

    private fun api(req: JSONObject, folder: String?): JSONObject {
        var delay = 500L
        repeat(5) {
            val url = "$API?id=${seq++}" + (folder?.let { "&n=$it" } ?: "")
            val c = URL(url).openConnection() as HttpURLConnection
            c.connectTimeout = 20000; c.readTimeout = 30000
            c.requestMethod = "POST"; c.doOutput = true
            c.setRequestProperty("Content-Type", "application/json")
            c.outputStream.use { it.write(JSONArray().put(req).toString().toByteArray()) }
            val body = c.inputStream.use { it.readBytes().toString(Charsets.UTF_8) }.trim()
            c.disconnect()
            // errors come back as a bare negative number, or as one inside the array
            val err = body.toIntOrNull() ?: runCatching { JSONArray(body).get(0) as? Int }.getOrNull()
            if (err == null) return JSONArray(body).getJSONObject(0)
            if (err != -3) throw MegaException(errorText(err))
            Thread.sleep(delay); delay *= 2   // -3: try again
        }
        throw MegaException("MEGA is busy, try again in a moment")
    }

    private fun errorText(e: Int) = when (e) {
        -2 -> "MEGA rejected the request"
        -9 -> "That file or folder isn't on MEGA any more"
        -11 -> "That link needs a password or isn't shared"
        -16 -> "That MEGA account is blocked"
        -17 -> "MEGA's download quota is used up for now"
        -18 -> "MEGA is temporarily unavailable"
        else -> "MEGA error $e"
    }
}
