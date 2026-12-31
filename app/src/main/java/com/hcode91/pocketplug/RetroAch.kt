package com.hcode91.pocketplug

import android.content.Context
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.Executors

/**
 * RetroAchievements, softcore only, through rcheevos in the native library (common/retroach.h).
 * The native side queues the requests; they're sent from here and the answers handed back.
 * The sign-in keeps the user name and the token RetroAchievements gives back, never the password.
 */
object RetroAch {
    private val http = Executors.newFixedThreadPool(2)
    private var started = false

    /** RetroAchievements' console id for a machine, 0 if it has none */
    fun console(m: MachineDef): Int = when (m.skin) {
        Skin.APPLE2 -> 38
        Skin.DS -> 18
        Skin.COLECO -> 44
        Skin.GAME_GEAR -> 15
        Skin.MASTER_SYSTEM -> 11
        Skin.GENESIS -> 1
        Skin.NES -> 7
        Skin.MSX_HOME -> 29
        else -> 0
    }

    /** Nintendo DSi (78) for a DSiWare title or a DSi-only game, Nintendo DS (18) for everything else */
    fun dsConsole(f: java.io.File): Int = runCatching {
        f.inputStream().use { s ->
            val h = ByteArray(0x238)
            var n = 0
            while (n < h.size) { val r = s.read(h, n, h.size - n); if (r <= 0) break; n += r }
            if (n == h.size && (h[0x12].toInt() and 3) == 3) 78 else 18
        }
    }.getOrDefault(18)

    private fun prefs(ctx: Context) = ctx.getSharedPreferences("retroachievements", Context.MODE_PRIVATE)
    fun user(ctx: Context): String? = prefs(ctx).getString("user", null)
    fun displayName(ctx: Context): String? = prefs(ctx).getString("display", null) ?: user(ctx)
    private fun token(ctx: Context): String? = prefs(ctx).getString("token", null)

    /** Starts rc_client once per process and signs in with the saved token, if any. */
    fun start(ctx: Context) {
        if (!started) {
            val v = runCatching { ctx.packageManager.getPackageInfo(ctx.packageName, 0).versionName }.getOrNull() ?: "0"
            Native.raInit("PocketPlug/$v")
            started = true
            val u = user(ctx); val t = token(ctx)
            if (u != null && t != null) Native.raLogin(u, null, t)
        }
    }

    fun signIn(user: String, password: String) = Native.raLogin(user, password, null)

    fun signOut(ctx: Context) {
        Native.raLogout()
        prefs(ctx).edit().clear().apply()
    }

    /** Sends whatever rc_client is waiting to send. Call often (every frame is fine). */
    fun pump() {
        val r = Native.raRequests() ?: return
        var i = 0
        while (i + 3 < r.size) {
            val id = r[i].toInt(); val url = r[i + 1]; val post = r[i + 2]; val type = r[i + 3]
            http.execute { send(id, url, post, type) }
            i += 4
        }
    }

    private fun send(id: Int, url: String, post: String, type: String) {
        var status = 0
        var body = ""
        runCatching {
            val c = URL(url).openConnection() as HttpURLConnection
            c.connectTimeout = 15000; c.readTimeout = 30000
            c.setRequestProperty("User-Agent", Native.raUserAgent())
            if (post.isNotEmpty()) {
                c.requestMethod = "POST"; c.doOutput = true
                c.setRequestProperty("Content-Type", type.ifEmpty { "application/x-www-form-urlencoded" })
                c.outputStream.use { it.write(post.toByteArray()) }
            }
            status = c.responseCode
            body = (if (status >= 400) c.errorStream else c.inputStream)?.use { it.readBytes().toString(Charsets.UTF_8) } ?: ""
            c.disconnect()
        }
        Native.raHttpDone(id, status, body)
    }

    /** Called with each event; saves the sign-in. Returns the event's fields. */
    fun handle(ctx: Context, e: String): List<String> {
        val f = e.split('\u001f')
        if (f.getOrNull(0) == "login") {
            if (f.getOrNull(1) == "ok") prefs(ctx).edit().putString("display", f.getOrNull(2)).putString("user", f.getOrNull(3)).putString("token", f.getOrNull(4)).apply()
            else prefs(ctx).edit().remove("token").apply()
        }
        return f
    }
}
