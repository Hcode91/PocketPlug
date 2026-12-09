package com.hcode91.pocketplug

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

/**
 * Box art for the games list, from the libretro thumbnail collection on GitHub
 * (no account needed). Each system's list of pictures is fetched once a month;
 * a game is matched by its title without the bracketed parts, so
 * "Donkey Kong (1983)(Atari)(US).atr" finds "Donkey Kong (USA)". Pictures are
 * kept small in PocketPlug's own folder; a game with none is not looked up
 * again for a week. Only systems the collection has are looked up.
 */
object Covers {
    private const val API = "https://api.github.com/repos/libretro-thumbnails/"
    private const val RAW = "https://raw.githubusercontent.com/libretro-thumbnails/"
    private const val MONTH = 30L * 24 * 3600 * 1000
    private const val WEEK = 7L * 24 * 3600 * 1000

    /** The collection's repository for a machine's games (most PocketPlug machines aren't in it). */
    fun repoFor(m: MachineDef): String? = when {
        m.skin == Skin.ATARI_XL -> "Atari_-_8-bit"
        m.id == "advision" -> "Entex_-_Adventure_Vision"
        else -> null
    }

    fun enabled(ctx: Context) = ctx.getSharedPreferences("settings", Context.MODE_PRIVATE).getBoolean("covers_online", true)

    private fun dir(ctx: Context) = File(ctx.filesDir, "covers/lists").apply { mkdirs() }

    private fun get(url: String): ByteArray? = runCatching {
        val c = URL(url).openConnection() as HttpURLConnection
        c.connectTimeout = 10000; c.readTimeout = 20000
        c.setRequestProperty("User-Agent", "PocketPlug")
        try { if (c.responseCode == 200) c.inputStream.use { it.readBytes() } else null } finally { c.disconnect() }
    }.getOrNull()

    /** The picture names in one folder of a repository; null when it can't be fetched now. */
    @Synchronized private fun names(ctx: Context, repo: String, folder: String): List<String>? {
        val f = File(dir(ctx), "$repo.$folder.txt")
        if (f.exists() && System.currentTimeMillis() - f.lastModified() < MONTH) return f.readLines().filter { it.isNotEmpty() }
        val stale = if (f.exists()) f.readLines().filter { it.isNotEmpty() } else null
        val root = get("$API$repo/git/trees/HEAD")?.let { runCatching { JSONObject(String(it)) }.getOrNull() } ?: return stale
        val tree = root.optJSONArray("tree") ?: return stale
        var sha: String? = null
        for (i in 0 until tree.length()) tree.getJSONObject(i).let { if (it.optString("path") == folder) sha = it.optString("sha") }
        val list = ArrayList<String>()
        if (sha != null) {
            val t = get("$API$repo/git/trees/$sha")?.let { runCatching { JSONObject(String(it)) }.getOrNull() }?.optJSONArray("tree") ?: return stale
            for (i in 0 until t.length()) t.getJSONObject(i).optString("path").let { if (it.endsWith(".png")) list += it.removeSuffix(".png") }
        }
        f.writeText(list.joinToString("\n"))
        return list
    }

    /** A title reduced to letters and digits, without bracketed parts or a leading / trailing "The". */
    fun norm(title: String): String {
        var t = title.replace(Regex("\\([^)]*\\)|\\[[^]]*]"), " ").replace('_', ' ').trim().lowercase()
        t = t.removeSuffix(", the").removePrefix("the ").replace("&", " and ")
        return t.replace(Regex("[^a-z0-9]"), "")
    }

    private fun best(names: List<String>, title: String): String? {
        val want = norm(title).ifEmpty { return null }
        val hits = names.filter { norm(it) == want }
        fun rank(n: String) = when {
            "(USA" in n || "(US)" in n -> 0; "(World" in n -> 1; "(Europe" in n || "(UK)" in n -> 2; else -> 3
        }
        // the plain dump before alternates and hacks ("[a]", "[h]")
        return hits.minWithOrNull(compareBy<String>({ if ('[' in it) 1 else 0 }, { rank(it) }, { it.length }))
    }

    /** Fetches a game's box art (or title screen) if the collection has it; off the main thread. */
    fun fetch(ctx: Context, m: MachineDef, g: GameLibrary.Game): File? {
        val out = GameLibrary.coverFile(ctx, m, g.key)
        if (out.exists()) return out
        val miss = File(out.path + ".miss")
        if (miss.exists() && System.currentTimeMillis() - miss.lastModified() < WEEK) return null
        if (!enabled(ctx)) return null
        val repo = repoFor(m) ?: return null
        for (folder in listOf("Named_Boxarts", "Named_Titles")) {
            val list = names(ctx, repo, folder) ?: return null      // offline: try again later
            val name = best(list, g.title) ?: best(list, g.file.nameWithoutExtension) ?: continue
            val bytes = get("$RAW$repo/HEAD/$folder/" + URLEncoder.encode("$name.png", "UTF-8").replace("+", "%20")) ?: return null
            val b = BitmapFactory.decodeByteArray(bytes, 0, bytes.size) ?: continue
            val scale = minOf(1f, 300f / maxOf(b.width, b.height))
            val s = if (scale < 1f) Bitmap.createScaledBitmap(b, (b.width * scale).toInt().coerceAtLeast(1), (b.height * scale).toInt().coerceAtLeast(1), true) else b
            val tmp = File(out.path + ".part")
            tmp.outputStream().use { s.compress(Bitmap.CompressFormat.PNG, 100, it) }
            tmp.renameTo(out)
            return out
        }
        miss.writeText("")
        return null
    }
}
