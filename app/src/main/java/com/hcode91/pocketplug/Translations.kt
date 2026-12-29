package com.hcode91.pocketplug

import android.content.Context

/**
 * English for games in other languages: assets/translations/<machine id>.txt (format in
 * cpp/common/translate.h), drawn into the picture while it plays. The ROM isn't changed. Off until the
 * player turns it on, per machine.
 */
object Translations {
    const val DISCLAIMER = "This translation was made by AI and hasn't been checked by a professional translator, so it may " +
        "contain mistakes.\n\nIt is drawn over the picture while you play: your ROM isn't changed, voices stay in the original " +
        "language and some logos do too. You can switch it off here at any time."

    const val GLOBE = "This translation was made by AI and hasn't been checked by a professional translator, so it may contain " +
        "mistakes.\n\nMenus, names, titles and the facts pages are in English. The longer articles, the O-X Game's questions, the " +
        "kana search and the voices stay in Japanese.\n\nThe TV Globe starts again when you turn this on or off. Your files aren't changed."

    fun text(ctx: Context, machine: String): String? =
        runCatching { ctx.assets.open("translations/$machine.txt").bufferedReader().use { it.readText() } }.getOrNull()

    fun available(ctx: Context, machine: String) = (ctx.assets.list("translations") ?: emptyArray()).contains("$machine.txt")

    private fun prefs(ctx: Context) = ctx.getSharedPreferences("settings", Context.MODE_PRIVATE)
    fun isOn(ctx: Context, machine: String) = prefs(ctx).getBoolean("english_$machine", false)
    fun set(ctx: Context, machine: String, on: Boolean) = prefs(ctx).edit().putBoolean("english_$machine", on).apply()
}
