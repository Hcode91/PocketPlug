package com.hcode91.pocketplug

import android.app.Activity
import android.app.AlertDialog
import android.app.Presentation
import android.content.ClipData
import android.content.ClipboardManager
import android.content.res.Configuration
import android.graphics.Point
import android.hardware.display.DisplayManager
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.text.Editable
import android.text.InputType
import android.text.TextWatcher
import android.view.*
import android.view.accessibility.AccessibilityManager
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputMethodManager
import android.widget.*
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * Plays interactive fiction: text adventures that are programs for a machine that never was a real one (Glulx and its
 * like). The interpreter says what its windows hold, this draws them. It has a process to itself, see [StoryEngine].
 */
class StoryActivity : Activity() {
    private val ui = Handler(Looper.getMainLooper())
    private val prefs by lazy { getSharedPreferences("story", MODE_PRIVATE) }
    private lateinit var look: StoryLook
    private lateinit var root: FrameLayout
    private lateinit var stage: FrameLayout
    private lateinit var input: EditText
    private lateinit var title: TextView
    private lateinit var line: LinearLayout
    private lateinit var quick: HorizontalScrollView
    private lateinit var machine: MachineDef
    private lateinit var story: File
    private lateinit var dir: File
    private lateinit var book: StoryFile
    private var name = ""

    private var engine: StoryEngine? = null
    private val panes = LinkedHashMap<Int, View>()
    private var gen = 0
    /** the story is working on what it was sent */
    private var busy = true
    private var over = false
    private var restored = false
    private var turns = 0
    private var wants: List<JSONObject> = emptyList()
    private var told = ""
    private var timer = 0L
    private val history = ArrayList<String>(); private var at = 0

    private fun dp(v: Int) = (v * resources.displayMetrics.density).roundToInt()
    private val char get() = wants.firstOrNull { it.optString("type") == "char" }
    private val typing get() = wants.firstOrNull { it.optString("type") == "line" }

    override fun onCreate(state: Bundle?) {
        super.onCreate(state)
        // the interpreters run once in a process: a second time (the system remade the screen, say) needs a new one
        if (used) { startActivity(android.content.Intent(this, StoryAgain::class.java).putExtras(intent)); again = true; finish(); return }
        used = true
        machine = Machines.byId(intent.getStringExtra("machine") ?: "") ?: run { finish(); return }
        story = File(intent.getStringExtra("cart") ?: ""); if (!story.isFile) { finish(); return }
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        @Suppress("DEPRECATION") window.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE)
        window.statusBarColor = BAR; window.navigationBarColor = BAR
        book = StoryFile(story); name = book.title.ifEmpty { intent.getStringExtra("title") ?: machine.title }
        dir = File(filesDir, "story/${machine.id}/${story.nameWithoutExtension}").apply { mkdirs() }
        look = StoryLook(this).apply {
            prefs.getFloat("letters", 0f).let { if (it > 0) size = it }
            tint = StoryLook.Tint.entries.getOrElse(prefs.getInt("tint", 0)) { StoryLook.Tint.PAPER }
            font = StoryLook.Font.entries.getOrElse(prefs.getInt("font", 0)) { StoryLook.Font.SERIF }
            picture = { book.picture(it) }
        }
        input = EditText(this).apply {
            setTextColor(0xFFFFFFFF.toInt()); setHintTextColor(0xFF7F879C.toInt()); textSize = 17f; background = null
            setPadding(dp(14), dp(10), dp(8), dp(10)); setSingleLine()
            imeOptions = EditorInfo.IME_ACTION_SEND or EditorInfo.IME_FLAG_NO_FULLSCREEN or EditorInfo.IME_FLAG_NO_EXTRACT_UI
            setOnEditorActionListener { _, a, e -> if (a == EditorInfo.IME_ACTION_SEND || e?.action == KeyEvent.ACTION_DOWN) { if (char != null) key("return") else submit() }; true }
            addTextChangedListener(object : TextWatcher {
                override fun beforeTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
                override fun onTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
                override fun afterTextChanged(s: Editable) { if (char != null && s.isNotEmpty()) { val c = s.toString(); s.clear(); key(String(Character.toChars(c.codePointAt(0)))) } }
            })
        }
        title = TextView(this).apply { setTextColor(0xFFE9ECF5.toInt()); textSize = 15f; setPadding(dp(14), 0, dp(8), 0); gravity = Gravity.CENTER_VERTICAL; maxLines = 1; ellipsize = android.text.TextUtils.TruncateAt.END; text = name }
        root = FrameLayout(this).apply { setBackgroundColor(BAR) }
        stage = object : FrameLayout(this) { override fun onSizeChanged(w: Int, h: Int, ow: Int, oh: Int) { super.onSizeChanged(w, h, ow, oh); resized() } }
        stage.setBackgroundColor(look.tint.back)
        line = LinearLayout(this); quick = HorizontalScrollView(this).apply { isHorizontalScrollBarEnabled = false }
        setContentView(root)
        arrange()
    }

    // ---- layout ----
    private fun button(s: String, colour: Int = 0xFF2C3346.toInt(), run: () -> Unit) = TextView(this).apply {
        text = s; setTextColor(0xFFE9ECF5.toInt()); textSize = 14f; gravity = Gravity.CENTER; minWidth = dp(46)
        setPadding(dp(12), 0, dp(12), 0); background = android.graphics.drawable.GradientDrawable().apply { cornerRadius = dp(9).toFloat(); setColor(colour) }
        setOnClickListener { it.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP); run() }
    }
    private val wide get() = resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE

    private fun arrange() {
        for (v in listOf<View>(stage, input, title, quick, line)) (v.parent as? ViewGroup)?.removeView(v)
        root.removeAllViews(); line.removeAllViews()
        val col = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        val bar = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL; setPadding(0, dp(3), dp(6), dp(3)) }
        bar.addView(title, LinearLayout.LayoutParams(0, dp(if (wide) 30 else 38), 1f))
        bar.addView(button("≡") { menu() }, LinearLayout.LayoutParams(-2, dp(if (wide) 28 else 34)))
        col.addView(bar)
        col.addView(stage, LinearLayout.LayoutParams(-1, 0, 1f))
        col.addView(quick, LinearLayout.LayoutParams(-1, -2))
        line.gravity = Gravity.CENTER_VERTICAL; line.setPadding(dp(4), dp(2), dp(4), dp(4))
        line.addView(input, LinearLayout.LayoutParams(0, -2, 1f))
        line.addView(button("▲") { recall(-1) }, LinearLayout.LayoutParams(-2, dp(38)).apply { rightMargin = dp(5) })
        line.addView(button("▼") { recall(1) }, LinearLayout.LayoutParams(-2, dp(38)).apply { rightMargin = dp(5) })
        line.addView(button("SEND") { if (char != null) key("return") else submit() }, LinearLayout.LayoutParams(-2, dp(38)))
        col.addView(line)
        if (wide && pads == null) {
            val all = LinearLayout(this)
            all.addView(col, LinearLayout.LayoutParams(0, -1, 1f))
            all.addView(TelnetKeys(this, false, true).apply { onCommand = { command(it) } }, LinearLayout.LayoutParams((resources.displayMetrics.widthPixels * 0.24f).toInt(), -1))
            root.addView(all)
        } else root.addView(col)
        shown = ""; asks()
    }
    override fun onConfigurationChanged(c: Configuration) { super.onConfigurationChanged(c); arrange() }

    private var shown = ""
    /** What the story is waiting for decides what is under it. */
    private fun asks() {
        val kind = when { over -> "over"; char != null -> "char"; typing != null -> "line"; wants.any { it.optBoolean("hyperlink") } -> "link"; else -> shown.substringBefore('/').ifEmpty { "line" } }
        val now = "$kind/$wide/${pads != null}"
        if (now == shown) return
        val was = shown.substringBefore('/'); shown = now
        line.visibility = if (kind == "link" || kind == "over") View.GONE else View.VISIBLE
        input.hint = if (kind == "char") "Press a key" else "What next?"
        input.inputType = if (kind == "char") InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD or InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS else InputType.TYPE_CLASS_TEXT
        if (kind == "char" && was != "char") input.text.clear()
        val keys: List<Pair<String, () -> Unit>> = when (kind) {
            "over" -> listOf("START AGAIN" to { restart() }, "LEAVE" to { finish() })
            "char" -> listOf("ENTER" to { key("return") }, "SPACE" to { key(" ") }, "↑" to { key("up") }, "↓" to { key("down") }, "←" to { key("left") }, "→" to { key("right") }, "ESC" to { key("escape") }, "⌫" to { key("delete") }, "PAGE ↑" to { key("pageup") }, "PAGE ↓" to { key("pagedown") })
            "link" -> emptyList()
            else -> (if (pads == null && !wide) WORDS else VERBS).map { (a, b) -> a to { command(b) } }
        }
        val r = LinearLayout(this).apply { setPadding(dp(4), dp(4), dp(4), dp(2)) }
        for ((a, run) in keys) r.addView(button(a, if (a.length <= 2 || a == "UP" || a == "DOWN") 0xFF2C3B5C.toInt() else 0xFF3B3350.toInt(), run), LinearLayout.LayoutParams(-2, dp(38)).apply { rightMargin = dp(5) })
        quick.removeAllViews(); quick.addView(r); quick.scrollTo(0, 0)
        quick.visibility = if (keys.isEmpty()) View.GONE else View.VISIBLE
    }

    // ---- the interpreter ----
    private fun metrics() = JSONObject().apply {
        // in the phone's "dp", so that pictures made for a desktop screen are of a sensible size
        val d = look.density.toDouble()
        look.measure(stage.width, if (wide) 80 else 50)
        put("width", (stage.width / d).toInt()); put("height", (stage.height / d).toInt())
        put("gridcharwidth", look.cw / d); put("gridcharheight", look.ch / d)
        put("buffercharwidth", look.size * 0.5 / d); put("buffercharheight", look.size * 1.38 / d)
        put("buffermargin", look.pad * 2 / d)
    }

    private fun start(restore: Boolean) {
        restored = restore
        val (lib, args) = StoryEngine.of(machine.id, dir, restore)
        val e = StoryEngine(lib, args + story.path, { turn(it) }, { ended() })
        engine = e; e.start(); busy = true
        measured = stage.width to stage.height
        e.send(JSONObject().put("type", "init").put("gen", 0).put("metrics", metrics()).put("support", JSONArray(listOf("timer", "hyperlinks", "graphics", "graphicswin"))))
        // a restored story waits where it was, without a word: this has it say everything again
        if (restore && lib == "glulxe") e.send(JSONObject().put("type", "refresh").put("gen", 0))
    }

    private var measured = 0 to 0
    private val fit = Runnable {
        if (stage.width <= 0 || stage.height <= 0) return@Runnable
        if (engine == null) { start(File(dir, StoryEngine.KEPT[1]).exists()); return@Runnable }
        if (measured == stage.width to stage.height || over) return@Runnable
        if (busy || asking != null) { later = true; return@Runnable }
        measured = stage.width to stage.height
        send(JSONObject().put("type", "arrange").put("metrics", metrics()))
    }
    private var later = false
    private fun resized() { ui.removeCallbacks(fit); ui.postDelayed(fit, if (engine == null) 0 else 180) }

    private fun send(o: JSONObject) { if (over) return; busy = true; engine?.send(o.put("gen", gen)) }

    private fun turn(u: JSONObject) {
        if (isFinishing) return
        if (u.optString("type") == "error") { failed(u.optString("message")); return }
        if (u.optString("type") != "update") return
        gen = u.optInt("gen", gen); busy = false; turns++
        u.optJSONArray("windows")?.let { windows(it) }
        val said = StringBuilder()
        u.optJSONArray("content")?.let { a -> for (i in 0 until a.length()) { val c = a.getJSONObject(i)
            (panes[c.optInt("id")] as? StoryPane)?.content(c)
            if (panes[c.optInt("id")] is StoryText) c.optJSONArray("text")?.let { t -> for (k in 0 until t.length()) t.getJSONObject(k).optJSONArray("content")?.let { q -> for (n in 0 until q.length()) said.append(q.getJSONObject(n).optString("text")); said.append('\n') } } } }
        if (reader?.isTouchExplorationEnabled == true && said.isNotBlank()) stage.announceForAccessibility(said)
        // (no "input" at all: as it was)
        u.optJSONArray("input")?.let { a -> wants = (0 until a.length()).map { a.getJSONObject(it) } }
        for (v in panes.values) if (v is StoryGrid) v.cursor = wants.firstOrNull { it.optInt("id") == v.win && it.has("xpos") }?.let { Point(it.optInt("xpos"), it.optInt("ypos")) }
        typing?.optString("initial")?.takeIf { it.isNotEmpty() && it != told }?.let { told = it; input.setText(it); input.setSelection(it.length) } ?: run { if (typing?.has("initial") != true) told = "" }
        if (u.has("timer")) { timer = if (u.isNull("timer")) 0 else max(10, u.optInt("timer")).toLong(); ui.removeCallbacks(tick); if (timer > 0) ui.postDelayed(tick, timer) }
        if (u.optBoolean("exit")) { end(); return }
        if (restored && turns <= 2) ui.postDelayed({ text()?.toEnd() }, 120) // on from the last words, not the first
        asks()
        u.optJSONObject("specialinput")?.let { files(it) }
        if (later || measured != stage.width to stage.height) { later = false; resized() }
        else if (restored && turns == 1) { measured = 0 to 0; resized() } // the screen may be another than when it was left
    }
    private val reader by lazy { getSystemService(AccessibilityManager::class.java) }
    private val tick = object : Runnable { override fun run() { if (timer <= 0 || over) return; if (!busy && asking == null) send(JSONObject().put("type", "timer")); ui.postDelayed(this, timer) } }

    private fun windows(a: JSONArray) {
        val seen = HashSet<Int>(); val d = look.density
        for (i in 0 until a.length()) {
            val o = a.getJSONObject(i); val id = o.optInt("id"); seen += id
            val v = panes.getOrPut(id) { when (o.optString("type")) {
                "grid" -> StoryGrid(this, id, look).apply { onCell = { w, x, y, l -> touched(w, x, y, l) } }
                "graphics" -> StoryPicture(this, id, look).apply { onPoint = { w, x, y -> touched(w, x, y, 0) } }
                else -> StoryText(this, id, look).apply { onWord = { word(it) }; onLink = { w, l -> link(w, l) }; onHold = { copy(it) }; onSize = { done -> sized(done) } }
            }.also { stage.addView(it) } }
            if (v is StoryGrid) v.rows(o.optInt("gridheight")); if (v is StoryPicture) v.points(o.optInt("graphwidth"), o.optInt("graphheight"))
            val x = (o.optInt("left") * d).roundToInt(); val y = (o.optInt("top") * d).roundToInt()
            val r = ((o.optInt("left") + o.optInt("width")) * d).roundToInt(); val b = ((o.optInt("top") + o.optInt("height")) * d).roundToInt()
            // what is left of a point at the right and the bottom goes to the window there
            val w = if (stage.width - r < d * 2) stage.width - x else r - x; val h = if (stage.height - b < d * 2) stage.height - y else b - y
            v.layoutParams = FrameLayout.LayoutParams(max(0, w), max(0, h)).apply { leftMargin = x; topMargin = y }
        }
        for (k in panes.keys.filter { it !in seen }) stage.removeView(panes.remove(k))
    }

    private fun sized(done: Boolean) { for (v in panes.values) (v as? StoryPane)?.look(); if (done) { prefs.edit().putFloat("letters", look.size).apply(); measured = 0 to 0; resized() } }

    private fun text() = panes.values.filterIsInstance<StoryText>().firstOrNull()

    private fun end() {
        over = true; timer = 0; wants = emptyList(); StoryEngine.KEPT.forEach { File(dir, it).delete() }
        text()?.note("\nThe story has ended."); asks(); keyboard(false)
    }
    private fun ended() { if (!over && !isFinishing) end() }
    private fun failed(why: String) {
        over = true; timer = 0; asks()
        if (restored && turns == 0) AlertDialog.Builder(this).setMessage("The story couldn't go on from where you left it. What you saved yourself is still there: start it and type RESTORE.\n\n($why)")
            .setPositiveButton("Start the story") { _, _ -> restart() }.setNegativeButton("Leave") { _, _ -> finish() }.setCancelable(false).show()
        else AlertDialog.Builder(this).setMessage("The story stopped: $why").setPositiveButton("OK", null).show()
    }

    /** From the beginning. The interpreter can't start twice in a process, so this one goes and the next takes over. */
    private fun restart() {
        StoryEngine.KEPT.forEach { File(dir, it).delete() }
        again = true
        startActivity(android.content.Intent(this, StoryAgain::class.java).putExtras(intent)); finish()
    }
    private var again = false

    // ---- what the player does ----
    private fun submit() {
        val s = input.text.toString().trim(); if (busy || typing == null) return
        input.setText("")
        if (s.isNotEmpty() && history.lastOrNull() != s) { history += s; if (history.size > 200) history.removeAt(0) }
        at = history.size; say(s)
    }
    private fun say(s: String) { val w = typing ?: return; if (busy) return; send(JSONObject().put("type", "line").put("window", w.optInt("id")).put("value", s.take(w.optInt("maxlen", 255).coerceAtLeast(1)))) }
    private fun key(k: String) { val w = char ?: return; if (busy) return; send(JSONObject().put("type", "char").put("window", w.optInt("id")).put("value", k)) }

    /** A button or a word of the pads: "examine " with a space waits for a word. */
    private fun command(c: String) {
        if (char != null) { key(when (c) { "n" -> "up"; "s" -> "down"; "w" -> "left"; "e" -> "right"; "look" -> "return"; "up" -> "pageup"; "down" -> "pagedown"; "out" -> "escape"; else -> return }); return }
        if (typing == null) return
        if (c.endsWith(" ")) { input.setText(c); input.setSelection(c.length); input.requestFocus() } else { history += c; at = history.size; say(c) }
    }
    /** A word tapped in the story completes the line; after a lone verb it is all that was missing. */
    private fun word(w: String) {
        if (over) return
        val t = text()
        if (char != null) { if (t?.more() == true) t.page(1) else key(" "); return }
        if (typing == null) return
        if (w.isEmpty()) { keyboard(true); return }
        val s = input.text.toString(); val v = VERBS.any { it.second == s }
        if (v) { input.setText(s + w.lowercase()); submit() }
        else { val n = (if (s.isEmpty() || s.endsWith(" ")) s else "$s ") + w.lowercase(); input.setText(n); input.setSelection(n.length) }
    }
    private fun link(id: Int, l: Int) { if (!busy && wants.any { it.optInt("id") == id && it.optBoolean("hyperlink") }) send(JSONObject().put("type", "hyperlink").put("window", id).put("value", l)) }
    private fun touched(id: Int, x: Int, y: Int, l: Int) {
        val w = wants.firstOrNull { it.optInt("id") == id }
        if (busy) return
        if (l != 0) link(id, l) else if (w?.optBoolean("mouse") == true) send(JSONObject().put("type", "mouse").put("window", id).put("x", x).put("y", y)) else if (char != null) key(" ")
    }
    private fun recall(d: Int) {
        if (history.isEmpty() || char != null) return
        at = (at + d).coerceIn(0, history.size); val s = history.getOrElse(at) { "" }; input.setText(s); input.setSelection(s.length)
    }
    private fun typed(c: Char) {
        when (c) {
            TelnetKeys.ENTER -> if (char != null) key("return") else submit()
            TelnetKeys.ERASE -> if (char != null) key("delete") else if (input.text.isNotEmpty()) { val e = max(1, input.selectionEnd); input.text.delete(e - 1, e) }
            TelnetKeys.OLDER -> recall(-1)
            TelnetKeys.NEWER -> recall(1)
            else -> input.text.insert(max(0, input.selectionEnd), c.toString())
        }
    }
    private fun keyboard(on: Boolean) {
        val m = getSystemService(InputMethodManager::class.java)
        if (!on) { m.hideSoftInputFromWindow(input.windowToken, 0); return }
        input.requestFocus(); if (pads == null) m.showSoftInput(input, 0)
    }
    private fun copy(s: String) { getSystemService(ClipboardManager::class.java).setPrimaryClip(ClipData.newPlainText("text", s)); Toast.makeText(this, "Copied", Toast.LENGTH_SHORT).show() }

    // ---- saved games and other files ----
    private var asking: AlertDialog? = null
    private fun files(q: JSONObject) {
        val ext = when (q.optString("filetype")) { "save" -> "glksave"; "data" -> "glkdata"; else -> "txt" }
        val what = when (q.optString("filetype")) { "save" -> "saved game"; "transcript" -> "transcript"; "command" -> "list of commands"; else -> "file" }
        val l = dir.listFiles().orEmpty().filter { it.extension == ext && it.name !in StoryEngine.KEPT }.sortedByDescending { it.lastModified() }
        fun answer(n: String?) { asking = null; send(JSONObject().put("type", "specialresponse").put("response", "fileref_prompt").put("value", n ?: JSONObject.NULL)) }
        var given = false
        fun give(n: String?) { if (!given) { given = true; asking?.dismiss(); answer(n) } }
        val b = AlertDialog.Builder(this).setOnDismissListener { give(null) }.setNegativeButton("Cancel", null)
        val names = l.map { it.nameWithoutExtension + "\n" + android.text.format.DateUtils.getRelativeTimeSpanString(it.lastModified()) }
        if (q.optString("filemode") == "read") {
            if (l.isEmpty()) b.setMessage("There is no $what yet.") else b.setTitle("Which $what?").setItems(names.toTypedArray()) { _, i -> give(l[i].nameWithoutExtension) }
        } else {
            val box = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(22), dp(6), dp(22), 0) }
            var n = l.size + 1; while (File(dir, "Save $n.$ext").exists()) n++
            val e = EditText(this).apply { setText(if (ext == "glksave") "Save $n" else what.replaceFirstChar { it.uppercase() }); setSingleLine(); selectAll() }
            box.addView(e)
            if (l.isNotEmpty()) { box.addView(TextView(this).apply { text = "Or write over:"; setPadding(0, dp(10), 0, dp(4)) })
                val inner = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
                l.forEachIndexed { i, f -> inner.addView(TextView(this).apply { text = names[i]; textSize = 16f; setPadding(0, dp(8), 0, dp(8)); setOnClickListener { give(f.nameWithoutExtension) } }) }
                box.addView(ScrollView(this).apply { addView(inner) }, LinearLayout.LayoutParams(-1, if (l.size > 3) dp(190) else -2)) }
            b.setTitle("Name of the $what").setView(box).setPositiveButton("Save") { _, _ -> give(e.text.toString().replace(Regex("[^\\p{L}\\p{N} _-]"), "").trim().ifEmpty { "Save" }) }
        }
        asking = b.show()
    }

    // ---- menu ----
    private fun menu() {
        val items = ArrayList<Pair<String, () -> Unit>>()
        if (typing != null) { items += "Save" to { say("save") }; items += "Restore" to { say("restore") }; items += "Take back the last move" to { say("undo") } }
        items += "Start again from the beginning" to { AlertDialog.Builder(this).setMessage("Start ${name} again? Where you are now is forgotten; the games you saved stay.").setPositiveButton("Start again") { _, _ -> restart() }.setNegativeButton("Cancel", null).show() }
        items += "Page: ${look.tint.label} (tap for the next)" to { look.tint = StoryLook.Tint.entries[(look.tint.ordinal + 1) % StoryLook.Tint.entries.size]; prefs.edit().putInt("tint", look.tint.ordinal).apply(); stage.setBackgroundColor(look.tint.back); sized(false) }
        items += "Letters: ${look.font.label} (tap for the next)" to { look.font = StoryLook.Font.entries[(look.font.ordinal + 1) % StoryLook.Font.entries.size]; prefs.edit().putInt("font", look.font.ordinal).apply(); sized(false) }
        items += "Bigger letters" to { look.size *= 1.12f; sized(true) }
        items += "Smaller letters" to { look.size /= 1.12f; sized(true) }
        items += "Copy all the text" to { text()?.let { copy(it.all()) } }
        if (book.about.isNotEmpty() || book.author.isNotEmpty()) items += "About this story" to { about() }
        if (other() != null) items += (if (prefs.getBoolean("dual", true)) "Second screen: keyboard (tap to switch off)" else "Second screen: off (tap for a keyboard there)") to { prefs.edit().putBoolean("dual", !prefs.getBoolean("dual", true)).apply(); dual() }
        items += "How it works" to { AlertDialog.Builder(this).setMessage(HOW).setPositiveButton("OK", null).show() }
        items += "Leave" to { finish() }
        AlertDialog.Builder(this).setTitle(name).setItems(items.map { it.first }.toTypedArray()) { _, i -> items[i].second() }.show()
    }
    private fun about() {
        val box = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(22), dp(10), dp(22), 0) }
        book.cover()?.let { c -> runCatching { android.graphics.BitmapFactory.decodeByteArray(c, 0, c.size) }.getOrNull()?.let { box.addView(ImageView(this).apply { setImageBitmap(it); adjustViewBounds = true }, LinearLayout.LayoutParams(-1, dp(260))) } }
        box.addView(TextView(this).apply { text = (if (book.author.isEmpty()) "" else "By ${book.author}\n\n") + book.about; textSize = 15f; setPadding(0, dp(10), 0, 0) })
        AlertDialog.Builder(this).setTitle(name).setView(ScrollView(this).apply { addView(box) }).setPositiveButton("OK", null).show()
    }

    // (where the story is is kept after every move, so there is nothing to ask)
    @Deprecated("Deprecated in Java") override fun onBackPressed() = finish()
    override fun onDestroy() {
        super.onDestroy(); ui.removeCallbacksAndMessages(null)
        if (isFinishing) ui.postDelayed({ android.os.Process.killProcess(android.os.Process.myPid()) }, if (again) 0 else 50)
    }

    // ---- gamepads and keyboards ----
    private var hatX = 0; private var hatY = 0
    override fun dispatchKeyEvent(e: KeyEvent): Boolean {
        val pad = e.isFromSource(InputDevice.SOURCE_GAMEPAD) || (e.isFromSource(InputDevice.SOURCE_DPAD) && !e.isFromSource(InputDevice.SOURCE_KEYBOARD))
        val c = if (!pad) null else when (e.keyCode) {
            KeyEvent.KEYCODE_DPAD_UP -> "n"; KeyEvent.KEYCODE_DPAD_DOWN -> "s"; KeyEvent.KEYCODE_DPAD_LEFT -> "w"; KeyEvent.KEYCODE_DPAD_RIGHT -> "e"
            KeyEvent.KEYCODE_BUTTON_L1 -> "up"; KeyEvent.KEYCODE_BUTTON_R1 -> "down"; KeyEvent.KEYCODE_BUTTON_A -> "look"; KeyEvent.KEYCODE_BUTTON_X -> "inventory"; KeyEvent.KEYCODE_BUTTON_Y -> "undo"
            else -> null
        }
        if (c != null) { if (e.action == KeyEvent.ACTION_DOWN && e.repeatCount == 0) command(c); return true }
        if (e.action == KeyEvent.ACTION_DOWN) {
            when (e.keyCode) {
                KeyEvent.KEYCODE_BUTTON_L2 -> { text()?.page(-1); return true }
                KeyEvent.KEYCODE_BUTTON_R2 -> { text()?.page(1); return true }
            }
            if (char != null) {
                val k = when (e.keyCode) { KeyEvent.KEYCODE_DPAD_UP -> "up"; KeyEvent.KEYCODE_DPAD_DOWN -> "down"; KeyEvent.KEYCODE_DPAD_LEFT -> "left"; KeyEvent.KEYCODE_DPAD_RIGHT -> "right"; KeyEvent.KEYCODE_ENTER -> "return"
                    KeyEvent.KEYCODE_ESCAPE -> "escape"; KeyEvent.KEYCODE_DEL -> "delete"; KeyEvent.KEYCODE_TAB -> "tab"; KeyEvent.KEYCODE_PAGE_UP -> "pageup"; KeyEvent.KEYCODE_PAGE_DOWN -> "pagedown"; KeyEvent.KEYCODE_MOVE_HOME -> "home"; KeyEvent.KEYCODE_MOVE_END -> "end"
                    in KeyEvent.KEYCODE_F1..KeyEvent.KEYCODE_F12 -> "func${e.keyCode - KeyEvent.KEYCODE_F1 + 1}"; else -> null }
                if (k != null) { key(k); return true }
            } else when (e.keyCode) {
                KeyEvent.KEYCODE_PAGE_UP -> { text()?.page(-1); return true }
                KeyEvent.KEYCODE_PAGE_DOWN -> { text()?.page(1); return true }
                KeyEvent.KEYCODE_DPAD_UP -> { recall(-1); return true }
                KeyEvent.KEYCODE_DPAD_DOWN -> { recall(1); return true }
            }
            if (e.unicodeChar > 32 && !input.hasFocus()) input.requestFocus()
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

    // ---- a second screen: the story here, a whole keyboard there ----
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
    override fun onStart() { super.onStart(); if (!::root.isInitialized) return; started = true; dm.registerDisplayListener(displays, ui); dual() }
    override fun onStop() { started = false; if (::root.isInitialized) { dm.unregisterDisplayListener(displays); if (pads != null && !isFinishing) dual() else pads?.dismiss() }; super.onStop() }
    private fun dual() {
        val d = if (started && prefs.getBoolean("dual", true)) other() else null
        if (d?.displayId == pads?.display?.displayId) return
        pads?.let { pads = null; it.dismiss() }
        if (d != null) {
            val q = object : Presentation(this, d) {
                override fun onCreate(b: Bundle?) {
                    super.onCreate(b)
                    window?.addFlags(WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                    setContentView(TelnetKeys(context, true, true).apply { onCommand = { command(it) }; onChar = { typed(it) } })
                }
            }
            try { q.show(); pads = q; keyboard(false) } catch (e: WindowManager.InvalidDisplayException) { pads = null }
        }
        input.showSoftInputOnFocus = pads == null
        arrange()
    }

    companion object {
        private var used = false
        /** for the machine's picture in the list */
        const val SAMPLE = """{"text":[{"content":[{"style":"subheader","text":"The lighthouse"}]},{"content":[{"style":"normal","text":"A round room at the top of too many stairs. The great lamp is dark, and a ladder goes up to the balcony."}]},{},{"content":[{"style":"normal","text":"You can see a brass key and a logbook here."}]},{},{"content":[{"style":"normal","text":"> "},{"style":"input","text":"read logbook"}]},{"content":[{"style":"emphasized","text":"Third night of fog. Somebody is ringing the bell, and it is not me."}]},{},{"content":[{"style":"normal","text":"> "}]}]}"""
        private const val BAR = 0xFF15171E.toInt()
        private val VERBS = listOf("LOOK AT" to "examine ", "TAKE" to "take ", "OPEN" to "open ", "ITEMS" to "inventory", "WAIT" to "wait", "TALK TO" to "talk to ", "PUSH" to "push ", "READ" to "read ", "SEARCH" to "search ", "DROP" to "drop ", "WEAR" to "wear ", "CLOSE" to "close ", "UNDO" to "undo")
        private val WORDS = listOf("LOOK" to "look", "N" to "n", "S" to "s", "E" to "e", "W" to "w") + VERBS + listOf("UP" to "up", "DOWN" to "down", "NE" to "ne", "NW" to "nw", "SE" to "se", "SW" to "sw", "IN" to "in", "OUT" to "out", "HELP" to "help")
        const val HOW = "You read, and type what to do: look, north, take lamp, examine the clock, ask the guard about the key. Most stories answer to HELP or ABOUT.\n\n" +
            "Without typing: tap a verb such as LOOK AT, then a word in the story. Coloured, underlined words are links. When the story waits for a key, a tap goes on.\n\n" +
            "Pinch to size the letters, drag to read back, hold a paragraph to copy it. ▲ and ▼ bring back what you typed before.\n\n" +
            "You can leave at any time and go on later from the same place. SAVE keeps a place of your own to go back to.\n\n" +
            "With a gamepad: the D-pad walks, L1 and R1 go up and down, A looks, X lists what you carry, Y takes the last move back, L2 and R2 turn the page."
    }
}

/** Starts a story over: in the app's own process, as [StoryActivity]'s has to end first. */
class StoryAgain : Activity() {
    override fun onCreate(state: Bundle?) {
        super.onCreate(state)
        Handler(Looper.getMainLooper()).postDelayed({ startActivity(android.content.Intent(this, StoryActivity::class.java).putExtras(intent)); finish() }, 450)
    }
}
