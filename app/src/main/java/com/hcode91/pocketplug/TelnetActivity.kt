package com.hcode91.pocketplug

import android.app.Activity
import android.app.AlertDialog
import android.app.Presentation
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.res.Configuration
import android.graphics.Color
import android.hardware.display.DisplayManager
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.text.InputType
import android.view.Display
import android.view.Gravity
import android.view.InputDevice
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.view.accessibility.AccessibilityManager
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputMethodManager
import android.widget.*
import org.json.JSONArray
import org.json.JSONObject

/** The online text games the terminal knows, and the ones its user added. */
object TelnetGames {
    class Game(val name: String, val host: String, val port: Int, val about: String = "", val pc: Boolean = false, val own: Boolean = false)

    val known = listOf(
        Game("Avalon", "avalon-rpg.com", 23, "Avalon: The Legend Lives, running since 1989. Cities, guilds and gods, all played by people."),
        Game("Discworld MUD", "discworld.starturtle.net", 4242, "Terry Pratchett's Discworld, from Ankh-Morpork outwards. Since 1992."),
        Game("Materia Magica", "materiamagica.com", 4000, "A large fantasy world called Alyria. Since 1996."),
        Game("MUD1 (British Legends)", "british-legends.com", 27750, "The first multi-user dungeon, from 1978. A new player gives a name and an e-mail address; the password comes by e-mail."),
        Game("MUD2", "mudii.co.uk", 23, "MUD1's successor, from 1985, on its British server. Make a free account at mudii.co.uk first."),
        Game("MUD2 (mud2.com)", "mud2.com", 27723, "The same game on its North American server. Accounts and guest play are explained at mud2.com."),
        Game("The Two Towers", "t2tmud.org", 9999, "Tolkien's Middle-earth during the War of the Ring. Since 1994."),
        Game("8BitMUSH", "8bit.fansi.org", 4201, "A world built by its players out of letters and colours, 80 columns wide. Since 2001.", pc = true),
    )

    private fun prefs(ctx: Context) = ctx.getSharedPreferences("telnet", Context.MODE_PRIVATE)
    fun own(ctx: Context): List<Game> = runCatching {
        val a = JSONArray(prefs(ctx).getString("own", "[]"))
        (0 until a.length()).map { a.getJSONObject(it) }.map { Game(it.getString("name"), it.getString("host"), it.getInt("port"), pc = it.optBoolean("pc"), own = true) }
    }.getOrDefault(emptyList())
    fun save(ctx: Context, l: List<Game>) {
        val a = JSONArray(); for (g in l) a.put(JSONObject().put("name", g.name).put("host", g.host).put("port", g.port).put("pc", g.pc))
        prefs(ctx).edit().putString("own", a.toString()).apply()
    }
    fun all(ctx: Context) = known + own(ctx)
}

/** The telnet terminal: text games that run on their own servers and are played over the internet. */
class TelnetActivity : Activity() {
    private lateinit var screen: TelnetView
    private lateinit var input: EditText
    private lateinit var title: TextView
    private lateinit var root: FrameLayout
    private val ui = Handler(Looper.getMainLooper())
    private var link: TelnetLink? = null
    private var game: TelnetGames.Game? = null
    private var hidden = false
    private var serverEchoes = false
    private val history = ArrayList<String>()
    private var at = 0
    private val prefs by lazy { getSharedPreferences("telnet", MODE_PRIVATE) }

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

    override fun onCreate(state: Bundle?) {
        super.onCreate(state)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        @Suppress("DEPRECATION") window.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE)
        window.statusBarColor = BAR; window.navigationBarColor = BAR
        screen = TelnetView(this).apply {
            text = TelnetText()
            prefs.getFloat("letters", 0f).let { if (it > 0) letters = it }
            tint = TelnetView.Tint.entries.getOrElse(prefs.getInt("tint", 0)) { TelnetView.Tint.COLOUR }
            onLetters = { prefs.edit().putFloat("letters", it).apply() }
            onSize = { c, r -> link?.resize(c, r) }
            onTap = { if (link != null) keyboard(true) }
            onHold = { copy(it) }
        }
        input = EditText(this).apply {
            setTextColor(Color.WHITE); setHintTextColor(0xFF7F879C.toInt()); textSize = 17f; background = null
            setPadding(dp(14), dp(10), dp(8), dp(10)); setSingleLine()
            imeOptions = EditorInfo.IME_ACTION_SEND or EditorInfo.IME_FLAG_NO_FULLSCREEN or EditorInfo.IME_FLAG_NO_EXTRACT_UI
            setOnEditorActionListener { _, a, e -> if (a == EditorInfo.IME_ACTION_SEND || e?.action == KeyEvent.ACTION_DOWN) submit(); true }
        }
        plain()
        title = TextView(this).apply { setTextColor(0xFFE9ECF5.toInt()); textSize = 15f; setPadding(dp(14), 0, dp(8), 0); gravity = Gravity.CENTER_VERTICAL; maxLines = 1; ellipsize = android.text.TextUtils.TruncateAt.END }
        root = FrameLayout(this).apply { setBackgroundColor(BAR) }
        setContentView(root)
        arrange()
        val wanted = intent.getStringExtra("title").orEmpty()
        val g = TelnetGames.all(this).firstOrNull { it.name.equals(wanted, true) }
        if (g != null) connect(g) else choose()
    }

    // ---- layout ----
    private fun button(s: String, run: () -> Unit) = TextView(this).apply {
        text = s; setTextColor(0xFFE9ECF5.toInt()); textSize = 14f; gravity = Gravity.CENTER; minWidth = dp(46)
        setPadding(dp(12), 0, dp(12), 0); background = android.graphics.drawable.GradientDrawable().apply { cornerRadius = dp(9).toFloat(); setColor(0xFF2C3346.toInt()) }
        setOnClickListener { it.performHapticFeedback(android.view.HapticFeedbackConstants.KEYBOARD_TAP); run() }
    }

    private fun arrange() {
        for (v in listOf<View>(screen, input, title)) (v.parent as? ViewGroup)?.removeView(v)
        root.removeAllViews()
        val wide = resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
        val col = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        val bar = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL; setPadding(0, dp(3), dp(6), dp(3)) }
        bar.addView(title, LinearLayout.LayoutParams(0, dp(if (wide) 30 else 38), 1f))
        bar.addView(button("GAMES") { choose() }, LinearLayout.LayoutParams(-2, dp(if (wide) 28 else 34)).apply { rightMargin = dp(6) })
        bar.addView(button("≡") { menu() }, LinearLayout.LayoutParams(-2, dp(if (wide) 28 else 34)))
        col.addView(bar)
        col.addView(screen, LinearLayout.LayoutParams(-1, 0, 1f))
        if (!wide && pads == null) {
            val r = LinearLayout(this).apply { setPadding(dp(4), dp(4), dp(4), dp(2)) }
            for (c in QUICK) r.addView(button(c.first) { command(c.second) }, LinearLayout.LayoutParams(-2, dp(38)).apply { rightMargin = dp(5) })
            col.addView(HorizontalScrollView(this).apply { isHorizontalScrollBarEnabled = false; addView(r) }, LinearLayout.LayoutParams(-1, -2))
        }
        val line = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL; setPadding(dp(4), dp(2), dp(4), dp(4)) }
        line.addView(input, LinearLayout.LayoutParams(0, -2, 1f))
        line.addView(button("▲") { recall(-1) }, LinearLayout.LayoutParams(-2, dp(38)).apply { rightMargin = dp(5) })
        line.addView(button("▼") { recall(1) }, LinearLayout.LayoutParams(-2, dp(38)).apply { rightMargin = dp(5) })
        line.addView(button("SEND") { submit() }, LinearLayout.LayoutParams(-2, dp(38)))
        col.addView(line)
        if (wide && pads == null) {
            val all = LinearLayout(this)
            all.addView(col, LinearLayout.LayoutParams(0, -1, 1f))
            all.addView(TelnetKeys(this, false).apply { onCommand = { command(it) } }, LinearLayout.LayoutParams((resources.displayMetrics.widthPixels * 0.24f).toInt(), -1))
            root.addView(all)
        } else root.addView(col)
    }

    override fun onConfigurationChanged(c: Configuration) { super.onConfigurationChanged(c); arrange() }

    // ---- the games ----
    private fun choose() {
        val l = TelnetGames.all(this)
        val list = ListView(this)
        val names = l.map { it.name } + "Add a game..."
        val dlg = AlertDialog.Builder(this).setTitle("Online text games").setView(list).setNegativeButton("Close", null).create()
        list.adapter = object : ArrayAdapter<String>(this, android.R.layout.simple_list_item_2, android.R.id.text1, names) {
            override fun getView(i: Int, v: View?, g: ViewGroup): View = super.getView(i, v, g).apply {
                findViewById<TextView>(android.R.id.text2).text = l.getOrNull(i)?.let { it.about.ifEmpty { "${it.host}, port ${it.port}" } } ?: "Any game with a telnet address"
            }
        }
        list.setOnItemClickListener { _, _, i, _ -> dlg.dismiss(); l.getOrNull(i)?.let { connect(it) } ?: edit(null) }
        list.setOnItemLongClickListener { _, _, i, _ -> val g = l.getOrNull(i); if (g?.own == true) { dlg.dismiss(); edit(g) }; g?.own == true }
        dlg.show()
    }

    private fun edit(old: TelnetGames.Game?) {
        val box = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(22), dp(8), dp(22), 0) }
        fun field(h: String, s: String, t: Int) = EditText(this).apply { hint = h; setText(s); inputType = t; setSingleLine(); box.addView(this) }
        val name = field("Name", old?.name.orEmpty(), InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_CAP_WORDS)
        val host = field("Address (such as example.org)", old?.host.orEmpty(), InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_URI)
        val port = field("Port", old?.port?.toString() ?: "", InputType.TYPE_CLASS_NUMBER)
        val pc = CheckBox(this).apply { text = "Pictures in letters: 80 columns, PC characters"; isChecked = old?.pc == true; box.addView(this) }
        val b = AlertDialog.Builder(this).setTitle(if (old == null) "Add a game" else "Change ${old.name}").setView(box)
            .setPositiveButton("Save", null).setNegativeButton("Cancel", null)
        if (old != null) b.setNeutralButton("Remove") { _, _ ->
            AlertDialog.Builder(this).setMessage("Remove ${old.name} from the list?").setPositiveButton("Remove") { _, _ -> TelnetGames.save(this, TelnetGames.own(this).filter { it.name != old.name }) }.setNegativeButton("Cancel", null).show()
        }
        val dlg = b.create()
        dlg.setOnShowListener { dlg.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
            // "example.org 4000" and "example.org:4000" are how lists of games write it
            val m = Regex("""^(?:telnet://)?([^\s:/]+)(?:[\s:]+(\d+))?/?$""").find(host.text.toString().trim())
            val h = m?.groupValues?.get(1).orEmpty(); val n = (port.text.toString().toIntOrNull() ?: m?.groupValues?.get(2)?.toIntOrNull() ?: 23)
            val t = name.text.toString().trim().ifEmpty { h }
            when {
                h.isEmpty() -> host.error = "The game's address"
                n !in 1..65535 -> port.error = "1 to 65535"
                TelnetGames.all(this).any { it.name.equals(t, true) && it.name != old?.name } -> name.error = "There is one with this name"
                else -> { val g = TelnetGames.Game(t, h, n, pc = pc.isChecked, own = true)
                    TelnetGames.save(this, TelnetGames.own(this).filter { it.name != old?.name } + g); dlg.dismiss(); connect(g) }
            }
        } }
        dlg.show()
    }

    // ---- the connection ----
    private fun connect(g: TelnetGames.Game) {
        link?.close()
        game = g
        screen.picture = g.pc
        screen.text = TelnetText(if (g.pc) 80 else 0, g.pc)
        title.text = g.name; plain(); serverEchoes = false; history.clear(); at = 0
        say("Connecting to ${g.host}, port ${g.port} ...\n")
        lateinit var l: TelnetLink
        fun here(run: () -> Unit) = ui.post { if (link === l && !isFinishing) run() }
        l = TelnetLink(g.host, g.port, g.pc,
            onText = { t -> here { arrived(t) } },
            onEcho = { e -> here { serverEchoes = e; secret() } },
            onOpen = { here {
                say("Connected. Telnet isn't encrypted: use a password you don't use anywhere else.\n\n"); keyboard(true) } },
            onClosed = { why -> here { link = null; plain(); say("\n${why ?: "The game closed the connection."}\nTap SEND to connect again, or GAMES for another.\n") } })
        link = l
        l.resize(screen.cols, screen.rows)
        l.start()
    }

    private fun say(s: String) { screen.text.note(s, 0x1000000 or 0x7F8FC0); screen.changed() }

    private val reader by lazy { getSystemService(AccessibilityManager::class.java) }
    private fun arrived(t: String) {
        val from = screen.text.lines.size + screen.text.dropped - 1
        screen.text.feed(t)
        screen.changed()
        if (screen.text.bell) { screen.text.bell = false; screen.performHapticFeedback(android.view.HapticFeedbackConstants.LONG_PRESS) }
        if (serverEchoes) secret()
        if (reader?.isTouchExplorationEnabled == true) {
            val x = screen.text
            val s = (maxOf(0L, from - x.dropped).toInt() until x.lines.size).joinToString("\n") { x.lines[it].toString() }
            if (s.isNotBlank()) screen.announceForAccessibility(s)
        }
    }

    /** The server echoing means a hidden password, unless it echoes everything; then the prompt tells. */
    private fun secret() {
        val h = serverEchoes && Regex("pass|secret|\\bpw\\b", RegexOption.IGNORE_CASE).containsMatchIn(screen.text.prompt())
        if (h == hidden) return
        hidden = h; val s = input.text.toString(); kind(); input.setText(s); input.setSelection(s.length)
    }
    private fun plain() { hidden = false; kind() }
    private fun kind() {
        input.inputType = if (hidden) InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD else InputType.TYPE_CLASS_TEXT
        input.hint = if (hidden) "Password" else "Type a command"
    }

    private fun submit() {
        val s = input.text.toString(); input.setText("")
        val l = link
        if (l == null) { game?.let { connect(it) } ?: choose(); return }
        if (!hidden && s.isNotBlank() && history.lastOrNull() != s) { history += s; if (history.size > 200) history.removeAt(0) }
        at = history.size
        send(l, s)
    }

    private fun send(l: TelnetLink, s: String) {
        l.send(s)
        // our own copy of the line, unless the server sends one back
        if (!serverEchoes) screen.text.note(s + "\n", 0x1000000 or 0xE8C15A) else if (hidden) screen.text.note("\n", TelnetText.NONE)
        if (hidden) secret()
        screen.toEnd(); screen.changed()
    }

    private fun command(c: String) { val l = link; if (l != null) send(l, c) else submit() }

    private fun recall(d: Int) {
        if (hidden || history.isEmpty()) return
        at = (at + d).coerceIn(0, history.size)
        val s = history.getOrElse(at) { "" }; input.setText(s); input.setSelection(s.length)
    }

    private fun typed(c: Char) {
        when (c) {
            TelnetKeys.ENTER -> submit()
            TelnetKeys.ERASE -> if (input.text.isNotEmpty()) { val e = maxOf(1, input.selectionEnd); input.text.delete(e - 1, e) }
            TelnetKeys.OLDER -> recall(-1)
            TelnetKeys.NEWER -> recall(1)
            else -> input.text.insert(maxOf(0, input.selectionEnd), c.toString())
        }
    }

    private fun keyboard(on: Boolean) {
        input.requestFocus()
        if (pads != null) return
        val m = getSystemService(InputMethodManager::class.java)
        if (on) m.showSoftInput(input, 0) else m.hideSoftInputFromWindow(input.windowToken, 0)
    }

    private fun copy(s: String) {
        getSystemService(ClipboardManager::class.java).setPrimaryClip(ClipData.newPlainText("text", s))
        Toast.makeText(this, "Copied", Toast.LENGTH_SHORT).show()
    }

    // ---- menu ----
    private fun menu() {
        val items = ArrayList<Pair<String, () -> Unit>>()
        items += "Games..." to { choose() }
        if (link != null) items += "Disconnect" to { link?.close(); link = null; plain(); say("\nDisconnected.\n") }
        else game?.let { g -> items += "Connect to ${g.name} again" to { connect(g) } }
        items += "Colours: ${when (screen.tint) { TelnetView.Tint.GREEN -> "green screen"; TelnetView.Tint.AMBER -> "amber screen"; TelnetView.Tint.PAPER -> "paper"; else -> "the game's own" }} (tap for the next)" to {
            val t = TelnetView.Tint.entries[(screen.tint.ordinal + 1) % TelnetView.Tint.entries.size]; screen.tint = t; prefs.edit().putInt("tint", t.ordinal).apply() }
        items += "Bigger letters" to { screen.letters *= 1.15f; prefs.edit().putFloat("letters", screen.letters).apply() }
        items += "Smaller letters" to { screen.letters /= 1.15f; prefs.edit().putFloat("letters", screen.letters).apply() }
        items += "Copy all the text" to { copy(screen.text.lines.joinToString("\n") { it.toString().trimEnd() }) }
        if (other() != null) items += (if (prefs.getBoolean("dual", true)) "Second screen: keyboard (tap to switch off)" else "Second screen: off (tap for a keyboard there)") to {
            prefs.edit().putBoolean("dual", !prefs.getBoolean("dual", true)).apply(); dual() }
        items += "How it works" to { AlertDialog.Builder(this).setMessage(HOW).setPositiveButton("OK", null).show() }
        items += "Leave" to { leave() }
        AlertDialog.Builder(this).setTitle(game?.name ?: "Telnet terminal").setItems(items.map { it.first }.toTypedArray()) { _, i -> items[i].second() }.show()
    }

    private fun leave() {
        if (link?.open != true) { finish(); return }
        AlertDialog.Builder(this).setMessage("Leave ${game?.name}? Most games want you to type quit first, so that your character is kept safe.")
            .setPositiveButton("Leave") { _, _ -> finish() }.setNegativeButton("Stay", null).show()
    }
    @Deprecated("Deprecated in Java") override fun onBackPressed() = leave()
    override fun onDestroy() { link?.close(); link = null; super.onDestroy() }

    // ---- gamepads and keyboards ----
    private var hatX = 0; private var hatY = 0
    override fun dispatchKeyEvent(e: KeyEvent): Boolean {
        val pad = e.isFromSource(InputDevice.SOURCE_GAMEPAD) || (e.isFromSource(InputDevice.SOURCE_DPAD) && !e.isFromSource(InputDevice.SOURCE_KEYBOARD))
        val c = if (!pad) null else when (e.keyCode) {
            KeyEvent.KEYCODE_DPAD_UP -> "n"; KeyEvent.KEYCODE_DPAD_DOWN -> "s"; KeyEvent.KEYCODE_DPAD_LEFT -> "w"; KeyEvent.KEYCODE_DPAD_RIGHT -> "e"
            KeyEvent.KEYCODE_BUTTON_L1 -> "up"; KeyEvent.KEYCODE_BUTTON_R1 -> "down"; KeyEvent.KEYCODE_BUTTON_A -> "look"; KeyEvent.KEYCODE_BUTTON_X -> "inventory"; KeyEvent.KEYCODE_BUTTON_Y -> "score"
            else -> null
        }
        if (c != null) { if (e.action == KeyEvent.ACTION_DOWN && e.repeatCount == 0) command(c); return true }
        if (e.action == KeyEvent.ACTION_DOWN) when (e.keyCode) {
            KeyEvent.KEYCODE_PAGE_UP, KeyEvent.KEYCODE_BUTTON_L2 -> { screen.page(1); return true }
            KeyEvent.KEYCODE_PAGE_DOWN, KeyEvent.KEYCODE_BUTTON_R2 -> { screen.page(-1); return true }
            KeyEvent.KEYCODE_DPAD_UP -> { recall(-1); return true }
            KeyEvent.KEYCODE_DPAD_DOWN -> { recall(1); return true }
        }
        return super.dispatchKeyEvent(e)
    }
    override fun dispatchGenericMotionEvent(e: MotionEvent): Boolean {
        if (e.isFromSource(InputDevice.SOURCE_JOYSTICK) && e.action == MotionEvent.ACTION_MOVE) {
            val x = Math.round(e.getAxisValue(MotionEvent.AXIS_HAT_X)); val y = Math.round(e.getAxisValue(MotionEvent.AXIS_HAT_Y))
            if (x != hatX) { hatX = x; if (x != 0) command(if (x < 0) "w" else "e") }
            if (y != hatY) { hatY = y; if (y != 0) command(if (y < 0) "n" else "s") }
            return true
        }
        return super.dispatchGenericMotionEvent(e)
    }

    // ---- a second screen: the text here, a whole keyboard there ----
    private var pads: Presentation? = null
    private val dm by lazy { getSystemService(DisplayManager::class.java) }
    private val displays = object : DisplayManager.DisplayListener {
        override fun onDisplayAdded(id: Int) = dual(); override fun onDisplayRemoved(id: Int) = dual(); override fun onDisplayChanged(id: Int) {}
    }
    private fun other(): Display? {
        @Suppress("DEPRECATION") val here = windowManager.defaultDisplay.displayId
        return dm.getDisplays(DisplayManager.DISPLAY_CATEGORY_PRESENTATION).firstOrNull { it.displayId != here && it.isValid }
    }
    private var started = false
    override fun onStart() { super.onStart(); started = true; dm.registerDisplayListener(displays, ui); dual() }
    override fun onStop() { started = false; dm.unregisterDisplayListener(displays); dual(); super.onStop() }

    private fun dual() {
        val d = if (started && prefs.getBoolean("dual", true)) other() else null
        if (d?.displayId == pads?.display?.displayId) return
        pads?.let { pads = null; it.dismiss() }
        if (d != null) {
            val q = object : Presentation(this, d) {
                override fun onCreate(b: Bundle?) {
                    super.onCreate(b)
                    window?.addFlags(WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                    setContentView(TelnetKeys(context, true).apply { onCommand = { command(it) }; onChar = { typed(it) } })
                }
            }
            try { q.show(); pads = q; getSystemService(InputMethodManager::class.java).hideSoftInputFromWindow(input.windowToken, 0) } catch (e: WindowManager.InvalidDisplayException) { pads = null }
        }
        input.showSoftInputOnFocus = pads == null
        arrange()
    }

    companion object {
        private const val BAR = 0xFF15171E.toInt()
        private val QUICK = listOf("LOOK" to "look", "N" to "n", "S" to "s", "E" to "e", "W" to "w", "UP" to "up", "DOWN" to "down", "NE" to "ne", "NW" to "nw", "SE" to "se", "SW" to "sw",
            "IN" to "in", "OUT" to "out", "ITEMS" to "inventory", "SCORE" to "score", "WHO" to "who", "HELP" to "help", "QUIT" to "quit")
        const val HOW = "These games run on their own servers and are played by typing: look, north, get lamp, say hello. Other players are there too.\n\n" +
            "GAMES lists the ones the terminal knows; \"Add a game\" takes any other with a telnet address, and holding one you added changes or removes it.\n\n" +
            "Pinch to size the letters, drag to read back, hold a line to copy it. ▲ and ▼ bring back what you typed before.\n\n" +
            "With a gamepad: the D-pad walks, L1 and R1 go up and down, A looks, X lists what you carry, Y shows the score, L2 and R2 turn the page.\n\n" +
            "Telnet isn't encrypted, so use a password you don't use anywhere else. Type quit before leaving."
    }
}
