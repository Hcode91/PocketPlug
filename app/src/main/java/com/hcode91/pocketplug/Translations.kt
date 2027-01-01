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

    /** the home computers, whose own letters are changed on the screen */
    const val SCREEN = "This translation was made by AI and hasn't been checked by a professional translator, so it may contain mistakes.\n\n" +
        "It changes the words on the screen while a program runs; the program and your files stay as they are. Words drawn as pictures and programs " +
        "that aren't in its list stay in the original language. The keys are the original's too: "

    const val TITLES = "This translation was made by AI and hasn't been checked by a professional translator, so it may contain mistakes.\n\n" +
        "It covers the titles in the menus of the cartridges it knows. The films themselves stay in Italian or Spanish: there is no English sound on them."

    fun about(machine: String) = when (machine) {
        "eptvglob" -> GLOBE
        "cgenie" -> SCREEN + "yes is J, for ja."
        "dai" -> SCREEN + "yes is O or OUI, no is N or NON."
        "galaxy" -> SCREEN + "yes is D, for da, no is N, for ne."
        "digiblast" -> TITLES
        else -> DISCLAIMER
    }

    fun text(ctx: Context, machine: String): String? =
        runCatching { ctx.assets.open("translations/$machine.txt").bufferedReader().use { it.readText() } }.getOrNull()

    fun available(ctx: Context, machine: String) = (ctx.assets.list("translations") ?: emptyArray()).contains("$machine.txt")

    private fun prefs(ctx: Context) = ctx.getSharedPreferences("settings", Context.MODE_PRIVATE)
    fun isOn(ctx: Context, machine: String) = prefs(ctx).getBoolean("english_$machine", false)
    fun set(ctx: Context, machine: String, on: Boolean) = prefs(ctx).edit().putBoolean("english_$machine", on).apply()
}
