package com.hcode91.pocketplug

import android.content.ContentProvider
import android.content.ContentValues
import android.content.Context
import android.database.Cursor
import android.database.MatrixCursor
import android.net.Uri

/**
 * Achievements: each machine's rules live in assets/achievements/<machine id>.txt (format in
 * cpp/common/achievements.h). The native side checks them every frame; this keeps the list and
 * remembers what has been unlocked, with when.
 */
object Achievements {
    class Def(val machine: String, val id: String, val title: String, val desc: String, val xp: Int)

    private const val PREFS = "achievements"

    fun rules(ctx: Context, machine: String): String? =
        runCatching { ctx.assets.open("achievements/$machine.txt").bufferedReader().use { it.readText() } }.getOrNull()

    fun defs(ctx: Context, machine: String): List<Def> {
        val text = rules(ctx, machine) ?: return emptyList()
        return parse(machine, text)
    }

    fun parse(machine: String, text: String): List<Def> = text.lineSequence()
        .map { it.trim() }
        .filter { it.isNotEmpty() && !it.startsWith("#") }
        .mapNotNull { line ->
            val f = line.split("|", limit = 5).map { it.trim() }
            if (f.size != 5) null else Def(machine, f[0], f[1], f[2], f[3].toIntOrNull() ?: 0)
        }.toList()

    fun machinesWithAchievements(ctx: Context): List<String> =
        (ctx.assets.list("achievements") ?: emptyArray()).filter { it.endsWith(".txt") }.map { it.removeSuffix(".txt") }.sorted()

    /** id -> unlock time (ms) */
    fun unlocked(ctx: Context, machine: String): Map<String, Long> =
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getStringSet(machine, emptySet())!!
            .mapNotNull { e -> e.split("@").let { if (it.size == 2) it[0] to (it[1].toLongOrNull() ?: 0L) else null } }.toMap()

    fun unlock(ctx: Context, machine: String, id: String) {
        val p = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val set = HashSet(p.getStringSet(machine, emptySet())!!)
        if (set.any { it.startsWith("$id@") }) return
        set += "$id@${System.currentTimeMillis()}"
        p.edit().putStringSet(machine, set).apply()
        ctx.contentResolver.notifyChange(AchievementsProvider.URI, null)
    }
}

/**
 * Read-only list of every machine's achievements and which are unlocked, for other apps:
 * content://com.hcode91.pocketplug.achievements/achievements (optionally ?machine=<id>).
 * Columns: machine, id, title, description, xp, unlocked (0 / 1), unlocked_at (ms, 0 if locked).
 */
class AchievementsProvider : ContentProvider() {
    companion object {
        const val AUTHORITY = "com.hcode91.pocketplug.achievements"
        val URI: Uri = Uri.parse("content://$AUTHORITY/achievements")
        val COLUMNS = arrayOf("machine", "id", "title", "description", "xp", "unlocked", "unlocked_at")
    }

    override fun onCreate() = true

    override fun query(uri: Uri, projection: Array<out String>?, selection: String?, selectionArgs: Array<out String>?, sortOrder: String?): Cursor {
        val ctx = context!!
        val only = uri.getQueryParameter("machine")
        val cur = MatrixCursor(COLUMNS)
        val machines = if (only != null) listOf(only) else Achievements.machinesWithAchievements(ctx)
        for (m in machines) {
            val got = Achievements.unlocked(ctx, m)
            for (d in Achievements.defs(ctx, m)) {
                val t = got[d.id]
                cur.addRow(arrayOf<Any>(m, d.id, d.title, d.desc, d.xp, if (t != null) 1 else 0, t ?: 0L))
            }
        }
        cur.setNotificationUri(ctx.contentResolver, URI)
        return cur
    }

    override fun getType(uri: Uri) = "vnd.android.cursor.dir/vnd.${AUTHORITY}.achievement"
    override fun insert(uri: Uri, values: ContentValues?): Uri? = null
    override fun delete(uri: Uri, selection: String?, selectionArgs: Array<out String>?) = 0
    override fun update(uri: Uri, values: ContentValues?, selection: String?, selectionArgs: Array<out String>?) = 0
}
