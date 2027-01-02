package com.hcode91.pocketplug

import android.app.Activity
import android.app.AlertDialog
import android.content.Context
import android.os.SystemClock
import android.text.InputType
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.Toast
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.Executors

/**
 * RetroAchievements, softcore only, through rcheevos in the native library (common/retroach.h).
 * The native side queues the requests; they're sent from here and the answers handed back.
 * One sign-in serves every machine; the main screen and each machine's menu show the same one. It's kept until the
 * user signs out or RetroAchievements itself turns it down: with no connection it's only tried again later.
 * The sign-in keeps the user name and the token RetroAchievements gives back, never the password.
 */
object RetroAch {
    private val http = Executors.newFixedThreadPool(2)
    private var started = false
    /** a sign-in is on its way */
    @Volatile var working = false
        private set
    @Volatile private var byPassword = false
    @Volatile private var retryAt = 0L
    private var wait = 15_000L
    private var toldOffline = false
    /** the saved sign-in, for trying again from the emulation thread */
    @Volatile private var saved: Pair<String, String>? = null

    /** RetroAchievements' console id for a machine, 0 if it has none */
    fun console(m: MachineDef): Int = when (m.skin) {
        Skin.APPLE2 -> 38
        Skin.DS -> 18
        Skin.COLECO -> 44
        Skin.GAME_GEAR -> 15
        Skin.GAME_BOY -> when (m.id) { "gp32" -> 0; "gba" -> 5; "gbcolor" -> 6; else -> 4 }
        Skin.MASTER_SYSTEM -> 11
        Skin.ARDUBOY -> 71
        Skin.CART_HANDHELD -> if (m.id == "atarilynx") 13 else 0
        Skin.GENESIS -> 1
        Skin.NES -> 7
        Skin.MSX_HOME -> 29
        Skin.ARCADIA -> 73
        Skin.HOME_COMPUTER -> if (m.id.startsWith("cpc")) 37 else 0
        Skin.RETRO_CONSOLE -> when (m.id) { "a2600" -> 25; "a7800" -> 51; "channelf" -> 57; "intv", "intv2", "intvecs" -> 45; "scv" -> 55; "jaguar" -> 17; else -> 0 }
        Skin.APVS_1292 -> 74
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
    // (a name without its token is no sign-in: earlier versions lost the token when there was no connection)
    fun user(ctx: Context): String? = if (token(ctx) == null) null else prefs(ctx).getString("user", null)
    fun displayName(ctx: Context): String? = user(ctx)?.let { prefs(ctx).getString("display", null) ?: it }
    private fun token(ctx: Context): String? = prefs(ctx).getString("token", null)

    /** Starts rc_client once per process, and signs in with the saved token if that isn't done yet. */
    fun start(ctx: Context) {
        if (!started) {
            val v = runCatching { ctx.packageManager.getPackageInfo(ctx.packageName, 0).versionName }.getOrNull() ?: "0"
            Native.raInit("PocketPlug/$v")
            started = true
        }
        val u = user(ctx); val t = token(ctx)
        saved = if (u != null && t != null) u to t else null
        if (!working && !Native.raLoggedIn()) again()
    }

    private fun again() {
        val s = saved ?: return
        working = true; byPassword = false; retryAt = 0
        Native.raLogin(s.first, null, s.second)
    }

    fun signIn(ctx: Context, user: String, password: String) {
        start(ctx)
        if (working) return
        working = true; byPassword = true; retryAt = 0
        Native.raLogin(user, password, null)
    }

    fun signOut(ctx: Context) {
        Native.raLogout()
        saved = null; working = false; retryAt = 0
        prefs(ctx).edit().clear().apply()
    }

    /** Sends whatever rc_client is waiting to send. Call often (every frame is fine). */
    fun pump() {
        if (retryAt != 0L && !working && SystemClock.elapsedRealtime() >= retryAt) again()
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

    /** Called with each event, on the main thread; keeps the sign-in. Returns the event's fields. */
    fun handle(ctx: Context, e: String): List<String> {
        val f = e.split('\u001f')
        if (f.getOrNull(0) == "login") {
            working = false
            when (f.getOrNull(1)) {
                "ok" -> {
                    prefs(ctx).edit().putString("display", f.getOrNull(2)).putString("user", f.getOrNull(3)).putString("token", f.getOrNull(4)).apply()
                    saved = (f.getOrNull(3) ?: "") to (f.getOrNull(4) ?: "")
                    wait = 15_000L; retryAt = 0; toldOffline = false
                }
                "rejected" -> if (!byPassword) { saved = null; prefs(ctx).edit().clear().apply() }
                "offline" -> if (!byPassword && saved != null) { retryAt = SystemClock.elapsedRealtime() + wait; wait = minOf(wait * 2, 240_000L) }
            }
        }
        return f
    }

    /** what to tell the user about a "login" event; null for nothing new */
    fun loginText(f: List<String>): String? = when (f.getOrNull(1)) {
        "ok" -> "RetroAchievements: signed in as ${f.getOrNull(2)}"
        "offline" -> if (byPassword) "RetroAchievements: couldn't get through. Check the connection and try again." else if (toldOffline) null
            else { toldOffline = true; "RetroAchievements: no connection. You stay signed in, and it's tried again later." }
        "rejected" -> if (byPassword) "RetroAchievements: ${f.getOrNull(2)}" else "RetroAchievements: the sign-in has run out. Please sign in again."
        else -> "RetroAchievements: ${f.getOrNull(2)}"
    }

    /** the names of the machines it works on */
    fun machines(): List<String> = Machines.all.filter { console(it) != 0 }.map { it.title }.distinct()

    /** Signing in, or who is signed in; the same from the main screen and from a machine. */
    fun showDialog(a: Activity, about: String, signedOut: () -> Unit = {}, closed: () -> Unit = {}) {
        val name = displayName(a)
        val b = AlertDialog.Builder(a).setOnDismissListener { closed() }
        if (name != null) {
            b.setTitle("RetroAchievements: $name").setMessage(about)
                .setPositiveButton("Close", null)
                .setNegativeButton("Sign out") { _, _ -> signOut(a); signedOut(); Toast.makeText(a, "Signed out on every machine", Toast.LENGTH_SHORT).show() }
                .show()
            return
        }
        val d = a.resources.displayMetrics.density
        val user = EditText(a).apply { hint = "User name"; isSingleLine = true }
        val pass = EditText(a).apply { hint = "Password"; isSingleLine = true; inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD }
        b.setTitle("RetroAchievements")
            .setMessage("Sign in once with your retroachievements.org account, for every machine that has them. Achievements are softcore: save states and the rest stay on. Only the sign-in token is kept on the phone.")
            .setView(LinearLayout(a).apply { orientation = LinearLayout.VERTICAL; val p = (20 * d).toInt(); setPadding(p, p / 3, p, 0); addView(user); addView(pass) })
            .setPositiveButton("Sign in") { _, _ -> if (user.text.isNotBlank() && pass.text.isNotEmpty()) signIn(a, user.text.toString().trim(), pass.text.toString()) }
            .setNegativeButton("Cancel", null)
            .show()
    }
}
