package com.hcode91.pocketplug

import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.HorizontalScrollView
import android.widget.ImageView
import android.widget.PopupMenu
import android.graphics.Bitmap
import android.os.Handler
import android.os.Looper
import android.text.Editable
import android.text.TextUtils
import android.text.TextWatcher
import android.view.inputmethod.EditorInfo
import kotlin.concurrent.thread

/**
 * Machine library. Home: search, category filters, favourites, recently
 * played, then "Ready to play" and "Needs ROMs" as a grid of tiles with a
 * picture of each machine (its own skin). Tapping a tile opens its page:
 * description, ROM status, import and play.
 */
class MainActivity : Activity() {

    private lateinit var home: LinearLayout
    private var pendingImport: MachineDef? = null
    private var pendingBios = false
    private var detail: MachineDef? = null
    private var query = ""
    private var filter = ALL
    private val chips = ArrayList<TextView>()

    /** machine pictures in memory: only as many as fit in a budget, the rest reload from their files */
    private val thumbs = object : android.util.LruCache<String, Bitmap>(
        (Runtime.getRuntime().maxMemory() / 8).coerceAtMost(96L shl 20).toInt()) {
        override fun sizeOf(key: String, value: Bitmap) = value.byteCount
    }
    private val thumbViews = HashMap<String, MutableList<java.lang.ref.WeakReference<ImageView>>>()
    private val toRender = ArrayDeque<MachineDef>()
    private val loading = HashSet<String>()
    private var rendering = false
    /** the list is being scrolled: pictures are drawn only once it stops */
    private var scrolling = false
    private lateinit var listView: androidx.recyclerview.widget.RecyclerView
    private val adapter = MachineAdapter()
    /** which machines are ready to play, worked out once per list update (it reads their files) */
    private val readyCache = HashMap<String, Boolean>()
    /** how many games each machine has (counted once per list update) */
    private val gameCounts = HashMap<String, Int>()
    /** game pictures in memory, and the threads that load and fetch them */
    private val gamePics = object : android.util.LruCache<String, Bitmap>(16 shl 20) {
        override fun sizeOf(key: String, value: Bitmap) = value.byteCount
    }
    private val picPool = java.util.concurrent.Executors.newFixedThreadPool(2)
    private val ui = Handler(Looper.getMainLooper())

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()
    private val prefs get() = getSharedPreferences("settings", MODE_PRIVATE)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = BG
        window.navigationBarColor = BG
        SkinPreview.prune(this)

        home = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(BG)
            setPadding(dp(16), dp(20), dp(16), 0)
        }
        // title bar with the overflow menu
        home.addView(LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            addView(TextView(this@MainActivity).apply {
                text = "PocketPlug"
                textSize = 28f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD_ITALIC)
                setTextColor(Color.WHITE)
                setShadowLayer(18f, 0f, 0f, ACCENT)
            }, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
            addView(TextView(this@MainActivity).apply {
                text = "⋮"
                textSize = 26f
                setTextColor(Color.WHITE)
                gravity = Gravity.CENTER
                setPadding(dp(14), dp(4), dp(6), dp(4))
                setOnClickListener { v -> overflow(v) }
            })
        })
        // search
        home.addView(EditText(this).apply {
            hint = "Search ${Machines.all.size} machines"
            setHintTextColor(MUTED)
            setTextColor(Color.WHITE)
            textSize = 16f
            isSingleLine = true
            imeOptions = EditorInfo.IME_ACTION_SEARCH
            setPadding(dp(16), dp(10), dp(16), dp(10))
            background = GradientDrawable().apply { cornerRadius = dp(22).toFloat(); setColor(0xFF1F1740.toInt()) }
            addTextChangedListener(object : TextWatcher {
                override fun beforeTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
                override fun onTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
                override fun afterTextChanged(e: Editable?) {
                    query = e?.toString()?.trim() ?: ""
                    ui.removeCallbacks(searchUpdate); ui.postDelayed(searchUpdate, 150)
                }
            })
        }, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { topMargin = dp(10) })
        // category filters
        val chipRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; setPadding(0, dp(10), 0, dp(10)) }
        for (name in listOf(ALL, FAVS, ACH) + CATEGORIES) {
            val t = TextView(this).apply {
                text = name
                textSize = 14f
                setPadding(dp(14), dp(7), dp(14), dp(7))
                setOnClickListener { filter = name; styleChips(); renderList() }
            }
            chips += t
            chipRow.addView(t, LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { marginEnd = dp(8) })
        }
        styleChips()
        home.addView(HorizontalScrollView(this).apply { isHorizontalScrollBarEnabled = false; addView(chipRow) })

        // the machines: a recycling grid, so only the tiles on screen exist however many machines there are
        val glm = androidx.recyclerview.widget.GridLayoutManager(this, columns())
        glm.spanSizeLookup = object : androidx.recyclerview.widget.GridLayoutManager.SpanSizeLookup() {
            override fun getSpanSize(position: Int) = if (adapter.rows[position] is Row.Tile) 1 else glm.spanCount
        }
        listView = androidx.recyclerview.widget.RecyclerView(this).apply {
            layoutManager = glm
            adapter = this@MainActivity.adapter
            setPadding(0, 0, 0, dp(24)); clipToPadding = false
            setItemViewCacheSize(12)
            addOnScrollListener(object : androidx.recyclerview.widget.RecyclerView.OnScrollListener() {
                override fun onScrollStateChanged(rv: androidx.recyclerview.widget.RecyclerView, state: Int) {
                    scrolling = state != androidx.recyclerview.widget.RecyclerView.SCROLL_STATE_IDLE
                    if (!scrolling) pumpThumbs()
                }
            })
        }
        home.addView(listView, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f))
        setContentView(home)

        // Started for a machine: go straight to it. When it can't start yet (files missing, or a
        // cartridge to choose), its page stays open instead.
        if (savedInstanceState == null && launchFrom(intent)) finish()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        if (launchFrom(intent)) finish()
    }

    private fun launchFrom(i: Intent?): Boolean {
        if (i?.action != ACTION_LAUNCH_GAME) return false
        val wanted = i.getStringExtra("game_id")?.trim().orEmpty()
        if (wanted.isEmpty()) return false
        val set = wanted.substringBefore('/').trim()
        val cartTitle = wanted.substringAfter('/', "").trim()
        val m = Machines.all.firstOrNull { it.id.equals(set, ignoreCase = true) }
        if (m == null) {
            AlertDialog.Builder(this).setTitle("Machine not found")
                .setMessage("There's no machine with the set name \"$set\".")
                .setPositiveButton("OK", null).show()
            return false
        }
        if (!RomStore.isReady(this, m)) {
            detail = m
            Toast.makeText(this, "Import ${m.title}'s files first", Toast.LENGTH_LONG).show()
            return false
        }
        if (m.media != MediaKind.CARTRIDGE)
            return launchEmu(Intent(this, EmulatorActivity::class.java).putExtra("machine", m.id), m, null, finishAfter = true)
        val carts = RomStore.listCarts(this, m)
        if (m.builtInGame.isNotEmpty() && (cartTitle.equals(m.builtInGame, ignoreCase = true) || (cartTitle.isEmpty() && carts.isEmpty()))) {
            return launchEmu(Intent(this, EmulatorActivity::class.java).putExtra("machine", m.id).putExtra("title", m.builtInGame), m, null, finishAfter = true)
        }
        val cart = when {
            cartTitle.isNotEmpty() -> carts.firstOrNull {
                it.title.equals(cartTitle, ignoreCase = true) || it.file.nameWithoutExtension.equals(cartTitle, ignoreCase = true)
            }
            carts.size == 1 -> carts[0]
            else -> null
        }
        if (cart == null) {
            // Show the machine's cartridges to pick from.
            detail = m
            if (cartTitle.isNotEmpty()) Toast.makeText(this, "No cartridge called \"$cartTitle\" for ${m.title}", Toast.LENGTH_LONG).show()
            return false
        }
        return launchEmu(Intent(this, EmulatorActivity::class.java)
            .putExtra("machine", m.id).putExtra("cart", cart.file.absolutePath).putExtra("title", cart.title), m, cart.file, finishAfter = true)
    }

    override fun onResume() {
        super.onResume()
        rebuild()
    }

    @Deprecated("Deprecated in Java")
    override fun onBackPressed() {
        if (detail != null) showHome() else @Suppress("DEPRECATION") super.onBackPressed()
    }

    private fun rebuild() {
        val d = detail
        if (d != null) showDetail(d) else renderList()
    }

    private fun styleChips() {
        for (c in chips) {
            val on = c.text == filter
            c.setTextColor(if (on) Color.BLACK else Color.WHITE)
            c.background = GradientDrawable().apply {
                cornerRadius = dp(18).toFloat()
                if (on) setColor(ACCENT) else { setColor(0x00000000); setStroke(dp(1), 0xFF4A3D80.toInt()) }
            }
        }
    }

    private fun overflow(anchor: View) {
        val pm = PopupMenu(this, anchor)
        pm.menu.add(0, 1, 0, "Find my ROMs and games")
        pm.menu.add(0, 2, 1, "Sort a folder")
        pm.menu.add(0, 4, 2, if (Covers.enabled(this)) "Box art downloads: on" else "Box art downloads: off")
        pm.menu.add(0, 3, 3, "About")
        pm.setOnMenuItemClickListener {
            when (it.itemId) {
                1 -> findRoms(); 2 -> pickSortFolder()
                4 -> {
                    val on = !Covers.enabled(this)
                    prefs.edit().putBoolean("covers_online", on).apply()
                    Toast.makeText(this, if (on) "Box art is fetched from the libretro thumbnails on GitHub, for the systems it has"
                                         else "No box art downloads: games show their last screen", Toast.LENGTH_LONG).show()
                }
                else -> about()
            }
            true
        }
        pm.show()
    }

    private fun about() {
        val ver = runCatching { packageManager.getPackageInfo(packageName, 0).versionName }.getOrDefault("")
        AlertDialog.Builder(this)
            .setTitle("PocketPlug $ver")
            .setMessage("Plug & play TV games, handhelds, pets and old computers, each in its own skin.\n\n" +
                "You need your own ROM and cartridge dumps (MAME sets and software-list zips work, as do .7z and raw .bin files). " +
                "\"Find my ROMs and games\" sets up every machine it can from one folder, and adds the games it recognises.\n\n" +
                "Free software under the GNU GPL; see the project's LICENSES folder for the parts it's built from.")
            .setPositiveButton("OK", null)
            .show()
    }

    // ---- favourites and recently played ----
    private fun favourites(): Set<String> = prefs.getStringSet("favourites", emptySet()) ?: emptySet()
    private fun isFav(m: MachineDef) = m.id in favourites()

    // ---- achievements: PocketPlug's own rules files, or RetroAchievements ----
    private val achMachines: Set<String> by lazy {
        (assets.list("achievements") ?: emptyArray()).filter { it.endsWith(".txt") }.map { it.removeSuffix(".txt") }.toSet()
    }
    private fun hasAchievements(m: MachineDef) = m.id in achMachines || RetroAch.console(m) != 0
    private fun toggleFav(m: MachineDef) {
        val f = favourites().toMutableSet()
        if (!f.remove(m.id)) f.add(m.id)
        prefs.edit().putStringSet("favourites", f).apply()
    }
    private fun recent(): List<MachineDef> =
        (prefs.getString("recent", "") ?: "").split(',').filter { it.isNotEmpty() }.mapNotNull { Machines.byId(it) }

    private fun playable(m: MachineDef): Boolean = readyCache.getOrPut(m.id) {
        if (m.media == MediaKind.CARTRIDGE) RomStore.isReady(this, m) && (m.builtInGame.isNotEmpty() || RomStore.cartDir(this, m).listFiles()?.any { it.isFile } == true)
        else RomStore.isReady(this, m)
    }

    private fun play(m: MachineDef) {
        if (m.media == MediaKind.CARTRIDGE) { showDetail(m); return }
        launchEmu(Intent(this, EmulatorActivity::class.java).putExtra("machine", m.id), m, null)
    }

    // ---- the list ----
    private fun matches(m: MachineDef): Boolean {
        if (filter == FAVS && !isFav(m)) return false
        if (filter == ACH && !hasAchievements(m)) return false
        if (filter != ALL && filter != FAVS && filter != ACH && m.category != filter) return false
        if (query.isEmpty()) return true
        val q = query.lowercase()
        if (listOf(m.title, m.subtitle, m.id, m.chip, m.year, m.category).any { it.lowercase().contains(q) }) return true
        // a game inside a multi-game unit finds the unit
        return q.length >= 3 && GameLists.forMachine(m.id)?.games?.any { !it.startsWith("# ") && it.lowercase().contains(q) } == true
    }

    private fun columns() = maxOf(2, resources.configuration.screenWidthDp / 180)

    private val searchUpdate = Runnable { renderList() }

    // ---- the list: rows of a recycling grid ----
    private sealed class Row {
        class Heading(val text: String, val top: Int) : Row()
        class Shelf(val title: String, val machines: List<MachineDef>) : Row()
        class Tile(val m: MachineDef) : Row()
        class Note(val text: String) : Row()
        class Games(val m: MachineDef) : Row()
    }

    private inner class Holder(val v: View) : androidx.recyclerview.widget.RecyclerView.ViewHolder(v)

    private inner class MachineAdapter : androidx.recyclerview.widget.RecyclerView.Adapter<Holder>() {
        var rows: List<Row> = emptyList()
        override fun getItemCount() = rows.size
        override fun getItemViewType(position: Int) = when (rows[position]) {
            is Row.Heading -> 0; is Row.Shelf -> 1; is Row.Tile -> 2; is Row.Note -> 3; is Row.Games -> 4
        }
        override fun onCreateViewHolder(parent: android.view.ViewGroup, type: Int): Holder {
            val v: View = when (type) {
                0, 3 -> TextView(this@MainActivity)
                1, 4 -> LinearLayout(this@MainActivity).apply { orientation = LinearLayout.VERTICAL }
                else -> FrameLayout(this@MainActivity).apply { setPadding(dp(5), 0, dp(5), dp(10)) }
            }
            v.layoutParams = androidx.recyclerview.widget.RecyclerView.LayoutParams(
                androidx.recyclerview.widget.RecyclerView.LayoutParams.MATCH_PARENT, androidx.recyclerview.widget.RecyclerView.LayoutParams.WRAP_CONTENT)
            return Holder(v)
        }
        override fun onBindViewHolder(h: Holder, position: Int) {
            when (val r = rows[position]) {
                is Row.Heading -> (h.v as TextView).apply {
                    text = r.text; textSize = 17f; typeface = Typeface.DEFAULT_BOLD; setTextColor(Color.WHITE)
                    setPadding(dp(7), dp(r.top), 0, dp(8))
                }
                is Row.Note -> (h.v as TextView).apply {
                    text = r.text; setTextColor(MUTED); textSize = 15f; setPadding(dp(8), dp(24), dp(8), dp(24))
                }
                is Row.Shelf -> (h.v as LinearLayout).apply {
                    removeAllViews()
                    addView(TextView(this@MainActivity).apply {
                        text = r.title; textSize = 17f; typeface = Typeface.DEFAULT_BOLD; setTextColor(Color.WHITE)
                        setPadding(dp(7), dp(6), 0, dp(8))
                    })
                    val row = LinearLayout(this@MainActivity).apply { orientation = LinearLayout.HORIZONTAL; setPadding(dp(5), 0, 0, 0) }
                    for (m in r.machines) row.addView(tile(m, compact = true), LinearLayout.LayoutParams(dp(132), LinearLayout.LayoutParams.WRAP_CONTENT).apply { marginEnd = dp(10) })
                    addView(HorizontalScrollView(this@MainActivity).apply { isHorizontalScrollBarEnabled = false; addView(row) })
                }
                is Row.Games -> bindGames(h.v as LinearLayout, r.m)
                is Row.Tile -> (h.v as FrameLayout).apply {
                    // tiles are small: building one is cheaper than keeping its parts in step
                    removeAllViews()
                    addView(tile(r.m, compact = false), FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.WRAP_CONTENT))
                }
            }
        }
    }

    private fun renderList() {
        readyCache.clear()
        gameCounts.clear()
        (listView.layoutManager as? androidx.recyclerview.widget.GridLayoutManager)?.spanCount = columns()
        val rows = ArrayList<Row>()
        val shown = Machines.all.filter { matches(it) }
        val (ready, needs) = shown.partition { playable(it) }
        if (query.isEmpty() && filter == ALL) {
            val favs = Machines.all.filter { isFav(it) }
            if (favs.isNotEmpty()) rows += Row.Shelf("★  Favourites", favs)
            val rec = recent()
            if (rec.isNotEmpty()) rows += Row.Shelf("Recently played", rec)
        }
        if (shown.isEmpty()) {
            rows += Row.Note(if (filter == FAVS && query.isEmpty()) "No favourites yet: tap the ☆ on a machine." else "Nothing matches.")
        } else {
            if (ready.isNotEmpty()) {
                rows += Row.Heading("Ready to play  ·  ${ready.size}", 14)
                // an open games list goes below the row of tiles its machine is in
                val open = openGames()
                for (chunk in ready.chunked(columns())) {
                    chunk.forEach { rows += Row.Tile(it) }
                    chunk.filter { it.id in open && gameCount(it) > 0 }.forEach { rows += Row.Games(it) }
                }
            }
            if (needs.isNotEmpty()) { rows += Row.Heading("Needs ROMs  ·  ${needs.size}", 14); needs.forEach { rows += Row.Tile(it) } }
        }
        adapter.rows = rows
        @Suppress("NotifyDataSetChanged") adapter.notifyDataSetChanged()
    }

    private fun tile(m: MachineDef, compact: Boolean): View {
        val ready = playable(m)
        val t = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = GradientDrawable().apply {
                cornerRadius = dp(16).toFloat()
                colors = intArrayOf(0xFF2A1B5C.toInt(), 0xFF1A1238.toInt())
                orientation = GradientDrawable.Orientation.TL_BR
                setStroke(dp(1), if (ready) 0xFF7A3FA8.toInt() else 0xFF3C2F6B.toInt())
            }
            setPadding(dp(6), dp(6), dp(6), dp(10))
            setOnClickListener { showDetail(m) }
        }
        val frame = FrameLayout(this)
        val img = ImageView(this).apply {
            scaleType = ImageView.ScaleType.FIT_CENTER
            setPadding(dp(4), dp(4), dp(4), dp(4))
            background = GradientDrawable().apply { cornerRadius = dp(12).toFloat(); setColor(0xFF120D24.toInt()) }
            clipToOutline = true
        }
        bindThumb(m, img)
        frame.addView(img, FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, dp(if (compact) 96 else 120)))
        // favourite star
        frame.addView(TextView(this).apply {
            text = if (isFav(m)) "★" else "☆"
            textSize = 20f
            setTextColor(if (isFav(m)) 0xFFFFD34F.toInt() else 0xCCFFFFFF.toInt())
            setShadowLayer(6f, 0f, 0f, Color.BLACK)
            setPadding(dp(8), dp(2), dp(8), dp(6))
            setOnClickListener { toggleFav(m); renderList() }
        }, FrameLayout.LayoutParams(FrameLayout.LayoutParams.WRAP_CONTENT, FrameLayout.LayoutParams.WRAP_CONTENT, Gravity.TOP or Gravity.END))
        if (m.incomplete != null) frame.addView(TextView(this).apply {
            text = "INCOMPLETE"
            textSize = 9f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.BLACK)
            setPadding(dp(6), dp(2), dp(6), dp(2))
            background = GradientDrawable().apply { cornerRadius = dp(6).toFloat(); setColor(0xFFFFB86B.toInt()) }
        }, FrameLayout.LayoutParams(FrameLayout.LayoutParams.WRAP_CONTENT, FrameLayout.LayoutParams.WRAP_CONTENT, Gravity.TOP or Gravity.START).apply {
            setMargins(dp(6), dp(6), 0, 0)
        })
        if (ready) frame.addView(TextView(this).apply {
            text = "▶"
            textSize = if (compact) 14f else 16f
            gravity = Gravity.CENTER
            setTextColor(Color.BLACK)
            background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(ACCENT) }
            setOnClickListener { play(m) }
        }, FrameLayout.LayoutParams(dp(if (compact) 34 else 42), dp(if (compact) 34 else 42), Gravity.BOTTOM or Gravity.END).apply {
            setMargins(0, 0, dp(6), dp(6))
        })
        t.addView(frame)
        t.addView(TextView(this).apply {
            text = m.title
            textSize = if (compact) 13f else 14f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.WHITE)
            maxLines = 2
            ellipsize = TextUtils.TruncateAt.END
            setPadding(dp(4), dp(8), dp(4), 0)
        })
        t.addView(TextView(this).apply {
            text = "${m.year} · ${m.category}"
            textSize = 11f
            setTextColor(MUTED)
            maxLines = 1
            ellipsize = TextUtils.TruncateAt.END
            setPadding(dp(4), dp(2), dp(4), 0)
        })
        if (!compact && ready && gameCount(m) > 0) t.addView(TextView(this).apply {
            val open = m.id in openGames()
            val n = gameCount(m)
            text = (if (open) "▴ " else "▾ ") + "$n game" + if (n == 1) "" else "s"
            textSize = 12f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(ACCENT)
            setPadding(dp(4), dp(6), dp(4), dp(2))
            setOnClickListener { toggleGames(m) }
        })
        if (!compact) t.addView(TextView(this).apply {
            text = if (ready) "● Ready" else if (m.media == MediaKind.CARTRIDGE && RomStore.isReady(this@MainActivity, m)) "○ Add games" else "○ Needs ROMs"
            textSize = 11f
            setTextColor(if (ready) 0xFF6CF0A8.toInt() else 0xFFFFB86B.toInt())
            setPadding(dp(4), dp(3), dp(4), 0)
        })
        return t
    }

    // ---- each machine's games, under its tile ----
    private fun openGames(): Set<String> = prefs.getStringSet("games_open", emptySet()) ?: emptySet()
    private fun toggleGames(m: MachineDef) {
        val s = openGames().toMutableSet()
        if (!s.remove(m.id)) s += m.id
        prefs.edit().putStringSet("games_open", s).apply()
        renderList()
    }
    private fun gameCount(m: MachineDef) = gameCounts.getOrPut(m.id) { runCatching { GameLibrary.count(this, m) }.getOrDefault(0) }

    private fun bindGames(box: LinearLayout, m: MachineDef) {
        box.removeAllViews()
        box.tag = m.id
        box.setPadding(dp(5), 0, 0, dp(14))
        box.addView(TextView(this).apply {
            text = "▴  ${m.title}'s games"
            textSize = 14f; typeface = Typeface.DEFAULT_BOLD; setTextColor(Color.WHITE)
            setPadding(dp(4), dp(2), 0, dp(8))
            setOnClickListener { toggleGames(m) }
        })
        val row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        box.addView(HorizontalScrollView(this).apply { isHorizontalScrollBarEnabled = false; addView(row) })
        row.addView(TextView(this).apply { text = "Loading…"; setTextColor(MUTED); setPadding(dp(6), dp(30), dp(6), dp(30)) })
        thread {
            val games = runCatching { GameLibrary.games(this, m) }.getOrDefault(emptyList())
            runOnUiThread {
                if (box.tag != m.id) return@runOnUiThread
                row.removeAllViews()
                if (games.isEmpty()) row.addView(TextView(this).apply { text = "No games yet."; setTextColor(MUTED); setPadding(dp(6), dp(20), dp(6), dp(20)) })
                for (g in games) row.addView(gameCard(m, g), LinearLayout.LayoutParams(dp(108), LinearLayout.LayoutParams.WRAP_CONTENT).apply { marginEnd = dp(10) })
            }
        }
    }

    private fun gameCard(m: MachineDef, g: GameLibrary.Game): View {
        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setOnClickListener {
                launchEmu(GameLibrary.intent(this@MainActivity, m, g), m, if (g.cart) g.file else null)
            }
            setOnLongClickListener { gameOptions(m, g); true }
        }
        val frame = FrameLayout(this).apply {
            background = GradientDrawable().apply { cornerRadius = dp(10).toFloat(); setColor(0xFF120D24.toInt()); setStroke(dp(1), 0xFF3C2F6B.toInt()) }
            clipToOutline = true
        }
        // no picture yet: the title's first letter
        val letter = TextView(this).apply {
            text = g.title.firstOrNull { it.isLetterOrDigit() }?.uppercase() ?: "?"
            textSize = 34f; typeface = Typeface.DEFAULT_BOLD; setTextColor(0xFF5A4A92.toInt()); gravity = Gravity.CENTER
        }
        val img = ImageView(this).apply { scaleType = ImageView.ScaleType.FIT_CENTER; setPadding(dp(3), dp(3), dp(3), dp(3)) }
        frame.addView(letter, FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT))
        frame.addView(img, FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT))
        card.addView(frame, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(112)))
        card.addView(TextView(this).apply {
            text = (if (g.file.name.endsWith(".cloud")) "☁ " else "") + g.title
            textSize = 12f; setTextColor(Color.WHITE); maxLines = 2; ellipsize = TextUtils.TruncateAt.END
            setPadding(dp(2), dp(5), dp(2), 0)
        })
        val key = "${m.id}/${g.key}"
        img.tag = key
        val cached = gamePics.get(key)
        if (cached != null) { img.setImageBitmap(cached); letter.visibility = View.INVISIBLE; return card }
        picPool.execute {
            val f = GameLibrary.picture(this, m, g) ?: runCatching { Covers.fetch(this, m, g) }.getOrNull()
            val b = f?.let { runCatching { android.graphics.BitmapFactory.decodeFile(it.path) }.getOrNull() } ?: return@execute
            gamePics.put(key, b)
            runOnUiThread { if (img.tag == key) { img.setImageBitmap(b); letter.visibility = View.INVISIBLE } }
        }
        return card
    }

    /** the game whose cover is being picked */
    private var pendingCover: Pair<MachineDef, GameLibrary.Game>? = null

    private fun gameOptions(m: MachineDef, g: GameLibrary.Game) {
        val lib = GameLibrary.libraryOf(m) ?: return
        val zodiac = lib.startsWith("zodiac_")
        val shared = !lib.startsWith("cart_") && !zodiac
        val key = "${m.id}/${g.key}"
        val items = ArrayList<Pair<String, () -> Unit>>()
        items += (if (zodiac) "Start ${m.title}" else "Play") to { launchEmu(GameLibrary.intent(this, m, g), m, if (g.cart) g.file else null); Unit }
        items += "Choose a cover picture…" to {
            pendingCover = m to g
            startActivityForResult(Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
                addCategory(Intent.CATEGORY_OPENABLE); type = "image/*"
            }, REQ_COVER)
        }
        if (GameLibrary.customFile(this, m, g.key).exists()) items += "Remove my cover picture" to {
            GameLibrary.customFile(this, m, g.key).delete()
            gamePics.remove(key); renderList()
        }
        if (Covers.repoFor(m) != null) items += "Look for box art again" to {
            GameLibrary.coverFile(this, m, g.key).delete()
            java.io.File(GameLibrary.coverFile(this, m, g.key).path + ".miss").delete()
            gamePics.remove(key); renderList()
        }
        if (zodiac) items += "Remove…" to {
            AlertDialog.Builder(this).setTitle(g.title)
                .setMessage("This app is on ${m.title}'s SD card. Start the machine and use the SD card menu to manage it.")
                .setPositiveButton("OK", null).show(); Unit
        } else items += "Remove…" to {
            AlertDialog.Builder(this)
                .setMessage(if (shared) "Remove ${g.title}? Every ${m.title.substringBefore(' ')} model shares this library."
                            else if (g.file.name.endsWith(".plink")) "Remove ${g.title} from ${m.title}? The file stays in your folder."
                            else "Remove ${g.title} from ${m.title}?")
                .setPositiveButton("Remove") { _, _ ->
                    g.file.delete(); java.io.File(g.file.path + ".d").deleteRecursively()
                    GameLibrary.coverFile(this, m, g.key).delete(); GameLibrary.shotFile(this, m, g.key).delete()
                    GameLibrary.customFile(this, m, g.key).delete()
                    gamePics.remove(key)
                    renderList()
                }
                .setNegativeButton("Cancel", null).show(); Unit
        }
        AlertDialog.Builder(this).setTitle(g.title)
            .setItems(items.map { it.first }.toTypedArray()) { _, w -> items[w].second() }
            .show()
    }

    // ---- machine pictures ----
    private fun bindThumb(m: MachineDef, img: ImageView) {
        val list = thumbViews.getOrPut(m.id) { ArrayList() }
        list.removeAll { it.get() == null || it.get() === img }
        // a recycled picture view may still be listed for another machine
        thumbViews.values.forEach { l -> l.removeAll { it.get() === img } }
        list.add(java.lang.ref.WeakReference(img))
        val b = thumbs.get(m.id)
        if (b != null) { img.setImageBitmap(b); return }
        img.setImageDrawable(null)
        loadThumb(m)
    }

    private fun showThumb(m: MachineDef, b: Bitmap) {
        thumbs.put(m.id, b)
        thumbViews[m.id]?.forEach { it.get()?.setImageBitmap(b) }
    }

    /** Reads a machine's saved picture off the main thread; draws it (later) if there's none for this version. */
    private fun loadThumb(m: MachineDef) {
        if (!loading.add(m.id)) return
        thread {
            val (b, current) = SkinPreview.load(this, m)
            ui.post {
                loading.remove(m.id)
                if (b != null) showThumb(m, b)
                if (!current && toRender.none { it.id == m.id }) { toRender.addLast(m); pumpThumbs() }
            }
        }
    }

    /**
     * Draws the pictures that are missing or out of date, one at a time, and only while the
     * list is still (drawing a skin takes a moment on the main thread).
     */
    private fun pumpThumbs() {
        if (rendering || scrolling) return
        val m = toRender.removeFirstOrNull() ?: return
        rendering = true
        ui.postDelayed({
            if (scrolling) { toRender.addFirst(m); rendering = false; return@postDelayed }
            val b = SkinPreview.render(this, m)
            if (b != null) showThumb(m, b)
            rendering = false
            ui.postDelayed({ pumpThumbs() }, 32L)
        }, 16L)
    }

    /** The games built into a multi-game unit, from its own menu. Long lists start folded, with a filter. */
    private fun gamesCard(m: MachineDef): View? {
        val e = GameLists.forMachine(m.id) ?: return null
        val total = e.games.count { !it.startsWith("# ") }
        val c = cardShell(false)
        c.addView(TextView(this).apply {
            text = "Games  ·  $total"; textSize = 20f; typeface = Typeface.DEFAULT_BOLD; setTextColor(Color.WHITE)
        })
        if (e.note.isNotEmpty()) c.addView(TextView(this).apply {
            text = e.note; textSize = 13f; setTextColor(MUTED); setPadding(0, dp(4), 0, 0)
        })
        val body = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(0, dp(8), 0, 0) }
        var q = ""
        var expanded = total <= 24
        fun fill() {
            body.removeAllViews()
            var n = 0; var shown = 0
            var section: String? = null; var sectionShown = false
            for (g in e.games) {
                if (g.startsWith("# ")) { section = g.substring(2); sectionShown = false; continue }
                n++
                if (q.isNotEmpty() && !g.lowercase().contains(q)) continue
                if (!expanded && q.isEmpty() && shown >= 24) break
                if (section != null && !sectionShown) {
                    val title = section
                    body.addView(TextView(this).apply {
                        text = title; textSize = 15f; typeface = Typeface.DEFAULT_BOLD; setTextColor(ACCENT)
                        setPadding(0, dp(10), 0, dp(2))
                    })
                    sectionShown = true
                }
                val label = if (e.numbered) "$n.  $g" else g
                body.addView(TextView(this).apply {
                    text = label
                    textSize = 14f; setTextColor(0xFFE6E0FF.toInt()); setPadding(0, dp(3), 0, dp(3))
                })
                shown++
            }
            if (shown == 0) body.addView(TextView(this).apply { text = "No game matches."; setTextColor(MUTED); textSize = 14f })
            if (!expanded && q.isEmpty() && total > shown) body.addView(button("Show all $total", false) { expanded = true; fill() },
                LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { topMargin = dp(10) })
        }
        if (total > 24) c.addView(EditText(this).apply {
            hint = "Find a game"
            setHintTextColor(MUTED); setTextColor(Color.WHITE); textSize = 15f; isSingleLine = true
            setPadding(dp(14), dp(8), dp(14), dp(8))
            background = GradientDrawable().apply { cornerRadius = dp(18).toFloat(); setColor(0xFF120D24.toInt()) }
            addTextChangedListener(object : TextWatcher {
                override fun beforeTextChanged(s: CharSequence?, a: Int, b: Int, c2: Int) {}
                override fun onTextChanged(s: CharSequence?, a: Int, b: Int, c2: Int) {}
                override fun afterTextChanged(ed: Editable?) { q = ed?.toString()?.trim()?.lowercase() ?: ""; fill() }
            })
        }, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { topMargin = dp(10) })
        fill()
        c.addView(body)
        return c
    }

    // ---- a machine's page ----
    private fun showHome() {
        detail = null
        setContentView(home)
        renderList()
    }

    private fun showDetail(m: MachineDef) {
        detail = m
        val page = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(16), dp(16), dp(24))
        }
        page.addView(LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            addView(TextView(this@MainActivity).apply {
                text = "‹  Back"
                textSize = 17f
                setTextColor(Color.WHITE)
                setPadding(dp(4), dp(8), dp(16), dp(8))
                setOnClickListener { showHome() }
            }, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
            addView(TextView(this@MainActivity).apply {
                text = if (isFav(m)) "★  Favourite" else "☆  Favourite"
                textSize = 15f
                setTextColor(if (isFav(m)) 0xFFFFD34F.toInt() else Color.WHITE)
                setPadding(dp(12), dp(8), dp(4), dp(8))
                setOnClickListener { toggleFav(m); showDetail(m) }
            })
        })
        val img = ImageView(this).apply {
            scaleType = ImageView.ScaleType.FIT_CENTER
            setPadding(dp(8), dp(8), dp(8), dp(8))
            background = GradientDrawable().apply { cornerRadius = dp(18).toFloat(); setColor(0xFF120D24.toInt()) }
        }
        bindThumb(m, img)
        page.addView(img, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(260)).apply { bottomMargin = dp(14) })
        page.addView(card(m))
        gamesCard(m)?.let { page.addView(it) }
        setContentView(ScrollView(this).apply { setBackgroundColor(BG); addView(page) })
    }

    private fun card(m: MachineDef): View {
        if (m.media == MediaKind.CARTRIDGE) return cartCard(m)
        val ready = RomStore.isReady(this, m)
        val c = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(18), dp(16), dp(18), dp(16))
            background = GradientDrawable().apply {
                cornerRadius = dp(18).toFloat()
                colors = intArrayOf(0xFF2A1B5C.toInt(), 0xFF1A1238.toInt())
                orientation = GradientDrawable.Orientation.TL_BR
                setStroke(dp(1), if (ready) ACCENT else 0xFF3C2F6B.toInt())
            }
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT)
                .apply { bottomMargin = dp(14) }
        }
        c.addView(TextView(this).apply {
            text = m.title
            textSize = 22f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.WHITE)
        })
        c.addView(TextView(this).apply {
            text = m.subtitle
            textSize = 14f
            setTextColor(0xFFCFC6F5.toInt())
        })
        c.addView(TextView(this).apply {
            text = "${m.chip} · ${m.region} · ${m.year} · ${m.id}"
            textSize = 12f
            setTextColor(MUTED)
            setPadding(0, dp(4), 0, dp(10))
        })
        incompleteNote(m)?.let { c.addView(it) }
        cloudNote(m)?.let { c.addView(it) }
        c.addView(TextView(this).apply {
            text = if (m.roms.isEmpty()) "● Built in - no ROM needed"
                else if (ready) "● ROM ready" else "○ ROM needed: ${m.roms.joinToString { it.name }}"
            textSize = 13f
            setTextColor(if (ready) 0xFF6CF0A8.toInt() else 0xFFFFB86B.toInt())
            setPadding(0, 0, 0, dp(12))
        })
        val row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.END }
        if (m.roms.isNotEmpty()) row.addView(button(if (ready) "Re-import" else "Import ROM", false) { startImport(m) })
        if (m.roms.isNotEmpty()) { row.addView(View(this), LinearLayout.LayoutParams(dp(10), 1)); row.addView(button("☁", false) { showCloudMenu(m, games = false) }) }
        if (ready) {
            if (m.roms.isNotEmpty()) row.addView(View(this), LinearLayout.LayoutParams(dp(10), 1))
            row.addView(button("▶  Play", true) {
                launchEmu(Intent(this, EmulatorActivity::class.java).putExtra("machine", m.id), m, null)
            })
        }
        c.addView(row)
        return c
    }

    /** "Incomplete: ..." for a machine that can't yet be used as intended */
    private fun incompleteNote(m: MachineDef): View? = m.incomplete?.let { why ->
        TextView(this).apply {
            text = "◐ Incomplete: $why"
            textSize = 13f
            setTextColor(0xFFFFB86B.toInt())
            setPadding(0, 0, 0, dp(10))
        }
    }

    private fun cardShell(highlight: Boolean) = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        setPadding(dp(18), dp(16), dp(18), dp(16))
        background = GradientDrawable().apply {
            cornerRadius = dp(18).toFloat()
            colors = intArrayOf(0xFF2A1B5C.toInt(), 0xFF1A1238.toInt())
            orientation = GradientDrawable.Orientation.TL_BR
            setStroke(dp(1), if (highlight) ACCENT else 0xFF3C2F6B.toInt())
        }
        layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT)
            .apply { bottomMargin = dp(14) }
    }

    /** Card for a cartridge console: its game library plus "Add games". */
    private fun cartCard(m: MachineDef): View {
        val carts = RomStore.listCarts(this, m)
        val c = cardShell(carts.isNotEmpty())
        c.addView(TextView(this).apply {
            text = m.title; textSize = 22f; typeface = Typeface.DEFAULT_BOLD; setTextColor(Color.WHITE)
        })
        c.addView(TextView(this).apply { text = m.subtitle; textSize = 14f; setTextColor(0xFFCFC6F5.toInt()) })
        c.addView(TextView(this).apply {
            text = "${m.chip} · ${m.region} · ${m.year} · ${m.id}"
            textSize = 12f; setTextColor(MUTED); setPadding(0, dp(4), 0, dp(10))
        })
        incompleteNote(m)?.let { c.addView(it) }
        val biosReady = RomStore.isReady(this, m)
        cloudNote(m)?.let { c.addView(it) }
        if (m.roms.isNotEmpty()) c.addView(TextView(this).apply {
            text = if (biosReady) "● BIOS ready" else "○ BIOS needed first: ${m.roms.joinToString { it.name }}"
            textSize = 13f
            setTextColor(if (biosReady) 0xFF6CF0A8.toInt() else 0xFFFFB86B.toInt())
            setPadding(0, 0, 0, dp(4))
        })
        c.addView(TextView(this).apply {
            text = if (carts.isEmpty() && m.builtInGame.isNotEmpty()) "○ Add cartridge dumps (.bin, .zip, .7z or a MAME software-list zip) for more games"
                   else if (carts.isEmpty() && m.cartDisc) "○ No games yet - add a game disc (.zip of its .cue and .bin, or a .bin / .iso)"
                   else if (carts.isEmpty() && m.cartWholeZip) "○ No games yet - add a game as a .zip of its files (its .exe and data folder)"
                   else if (carts.isEmpty()) "○ No games yet - add cartridge dumps (.bin, .zip, .7z or a MAME software-list zip)"
                   else "● ${carts.size} game${if (carts.size == 1) "" else "s"} · tap to play, hold to remove"
            textSize = 13f
            setTextColor(if (carts.isEmpty() && m.builtInGame.isEmpty()) 0xFFFFB86B.toInt() else 0xFF6CF0A8.toInt())
            setPadding(0, 0, 0, dp(8))
        })
        if (m.builtInGame.isNotEmpty()) c.addView(TextView(this).apply {
            text = "▶  ${m.builtInGame}   (built in)"
            textSize = 16f
            setTextColor(Color.WHITE)
            setPadding(dp(10), dp(11), dp(10), dp(11))
            background = GradientDrawable().apply { cornerRadius = dp(10).toFloat(); setColor(0x22FFFFFF) }
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT)
                .apply { bottomMargin = dp(6) }
            setOnClickListener {
                if (!biosReady) {
                    Toast.makeText(this@MainActivity, "Import the BIOS first (${m.roms.joinToString { it.name }})", Toast.LENGTH_LONG).show()
                    return@setOnClickListener
                }
                launchEmu(Intent(this@MainActivity, EmulatorActivity::class.java).putExtra("machine", m.id).putExtra("title", m.builtInGame), m, null)
            }
        })
        for (cart in carts) {
            c.addView(TextView(this).apply {
                text = (if (cart.file.name.endsWith(".cloud")) "☁  " else "▶  ") + cart.title + if (cart.known) "" else "   (unknown dump)"
                textSize = 16f
                setTextColor(Color.WHITE)
                setPadding(dp(10), dp(11), dp(10), dp(11))
                background = GradientDrawable().apply { cornerRadius = dp(10).toFloat(); setColor(0x22FFFFFF) }
                layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT)
                    .apply { bottomMargin = dp(6) }
                setOnClickListener {
                    if (!biosReady) {
                        Toast.makeText(this@MainActivity, "Import the BIOS first (${m.roms.joinToString { it.name }})", Toast.LENGTH_LONG).show()
                        return@setOnClickListener
                    }
                    launchEmu(Intent(this@MainActivity, EmulatorActivity::class.java)
                        .putExtra("machine", m.id).putExtra("cart", cart.file.absolutePath).putExtra("title", cart.title), m, cart.file)
                }
                setOnLongClickListener {
                    AlertDialog.Builder(this@MainActivity).setMessage("Remove ${cart.title}?")
                        .setPositiveButton("Remove") { _, _ -> cart.file.delete(); java.io.File(cart.file.path + ".d").deleteRecursively(); rebuild() }
                        .setNegativeButton("Cancel", null).show()
                    true
                }
            })
        }
        val row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.END; setPadding(0, dp(6), 0, 0) }
        if (m.roms.isNotEmpty()) {
            row.addView(button(if (biosReady) "Re-import BIOS" else "Import BIOS", !biosReady) { startImport(m, bios = true) })
            row.addView(View(this), LinearLayout.LayoutParams(dp(10), 1))
        }
        row.addView(button("Add games", biosReady && carts.isEmpty()) { startImport(m) })
        row.addView(View(this), LinearLayout.LayoutParams(dp(10), 1))
        row.addView(button("☁", false) { showCloudMenu(m, games = m.roms.isEmpty()) })
        c.addView(row)
        return c
    }

    private fun button(label: String, primary: Boolean, onClick: () -> Unit) = Button(this).apply {
        text = label
        isAllCaps = false
        textSize = 15f
        setTextColor(if (primary) Color.BLACK else Color.WHITE)
        background = GradientDrawable().apply {
            cornerRadius = dp(24).toFloat()
            if (primary) setColor(ACCENT) else { setColor(0x00000000); setStroke(dp(1), 0xFF8A7BD1.toInt()) }
        }
        setPadding(dp(20), 0, dp(20), 0)
        setOnClickListener { onClick() }
    }

    private fun startImport(m: MachineDef, bios: Boolean = false) {
        pendingImport = m
        pendingBios = bios
        val i = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
            addCategory(Intent.CATEGORY_OPENABLE)
            type = "*/*"
        }
        startActivityForResult(i, REQ_IMPORT)
    }

    // ---- files kept in cloud storage (Cloud, CloudSession) ----

    private var pendingCloud: MachineDef? = null
    private var pendingCloudGames = false

    private fun cloudNote(m: MachineDef): View? {
        val refs = RomStore.cloudRefs(this, m)
        if (refs.isEmpty()) return null
        return TextView(this).apply {
            text = "☁ ${RomStore.cloudHas(this@MainActivity, m).size} file(s) fetched from the cloud each time it starts - none kept on the phone"
            textSize = 13f
            setTextColor(0xFF8FC7FF.toInt())
            setPadding(0, 0, 0, dp(6))
        }
    }

    /** Starts a machine, first fetching what it keeps in the cloud. false: it starts later (or not). */
    private fun launchEmu(i: Intent, m: MachineDef, cart: java.io.File?, finishAfter: Boolean = false): Boolean {
        if (cart != null && !i.hasExtra("shot")) i.putExtra("shot", GameLibrary.shotFile(this, m, cart.name).absolutePath)
        if (!CloudSession.needs(this, m, cart)) { startActivity(i); return true }
        val status = TextView(this).apply { setPadding(dp(24), dp(20), dp(24), dp(8)); textSize = 15f; text = "Connecting…" }
        val dlg = AlertDialog.Builder(this).setTitle("Fetching from the cloud").setView(status).setCancelable(false).show()
        thread {
            val r = runCatching { CloudSession.prepare(this, m, cart) { msg -> runOnUiThread { status.text = msg } } }
            runOnUiThread {
                dlg.dismiss()
                r.fold(
                    onSuccess = { startActivity(i); if (finishAfter) finish() },
                    onFailure = {
                        CloudSession.clear()
                        AlertDialog.Builder(this).setMessage("Couldn't fetch from the cloud: ${it.message}").setPositiveButton("OK", null).show()
                    })
            }
        }
        return false
    }

    private fun showCloudMenu(m: MachineDef, games: Boolean) {
        val what = if (games) "games" else if (m.media == MediaKind.CARTRIDGE) "BIOS files" else "ROM set"
        val items = ArrayList<Pair<String, () -> Unit>>()
        items += "Google Drive (or another app)…" to {
            pendingCloud = m; pendingCloudGames = games
            startActivityForResult(Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
                addCategory(Intent.CATEGORY_OPENABLE); type = "*/*"
                putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION)
            }, REQ_CLOUD)
        }
        items += "MEGA link…" to { askMegaLink(m, games) }
        if (!games && RomStore.cloudRefs(this, m).isNotEmpty()) items += "Stop using the cloud for the $what" to {
            RomStore.setCloud(this, m, emptyList(), emptyList()); rebuild()
        }
        if (!games && m.media == MediaKind.CARTRIDGE) items += "Add games from the cloud…" to { showCloudMenu(m, games = true) }
        AlertDialog.Builder(this)
            .setTitle(if (games) "${m.title}: games from the cloud" else "${m.title}: $what from the cloud")
            .setItems(items.map { it.first }.toTypedArray()) { _, w -> items[w].second() }
            .setNegativeButton("Cancel", null)
            .show()
        if (!getSharedPreferences("settings", MODE_PRIVATE).getBoolean("cloud_told", false)) {
            getSharedPreferences("settings", MODE_PRIVATE).edit().putBoolean("cloud_told", true).apply()
            AlertDialog.Builder(this).setTitle("Files in the cloud")
                .setMessage("Files you pick here stay in your cloud storage: they're fetched into memory each time the machine starts, " +
                    "and nothing is saved on the phone (your save states and progress still are). The machine needs a connection to start, " +
                    "and big discs are read from the cloud while you play. MEGA links need their key (the part after #).")
                .setPositiveButton("OK", null).show()
        }
    }

    private fun askMegaLink(m: MachineDef, games: Boolean) {
        val edit = EditText(this).apply { hint = "https://mega.nz/file/… or /folder/…"; isSingleLine = true }
        AlertDialog.Builder(this).setTitle("MEGA link").setView(FrameLayout(this).apply { setPadding(dp(20), dp(8), dp(20), 0); addView(edit) })
            .setPositiveButton("Next") { _, _ ->
                val link = edit.text.toString().trim()
                val status = TextView(this).apply { setPadding(dp(24), dp(20), dp(24), dp(8)); textSize = 15f; text = "Reading the link…" }
                val dlg = AlertDialog.Builder(this).setTitle("MEGA").setView(status).setCancelable(false).show()
                thread {
                    val r = runCatching { Mega.list(link) }
                    runOnUiThread {
                        dlg.dismiss()
                        r.fold(onSuccess = { nodes ->
                            when {
                                nodes.isEmpty() -> AlertDialog.Builder(this).setMessage("That folder has no files.").setPositiveButton("OK", null).show()
                                nodes.size == 1 -> addCloud(m, games, listOf(nodes[0].ref()))
                                else -> {
                                    val pick = BooleanArray(nodes.size)
                                    AlertDialog.Builder(this).setTitle("Which files?")
                                        .setMultiChoiceItems(nodes.map { "${it.name}  (${sizeText(it.size)})" }.toTypedArray(), pick) { _, w, on -> pick[w] = on }
                                        .setPositiveButton("Add") { _, _ ->
                                            val refs = nodes.filterIndexed { k, _ -> pick[k] }.map { it.ref() }
                                            if (refs.isNotEmpty()) addCloud(m, games, refs)
                                        }
                                        .setNegativeButton("Cancel", null).show()
                                }
                            }
                        }, onFailure = { AlertDialog.Builder(this).setMessage("${it.message}").setPositiveButton("OK", null).show() })
                    }
                }
            }
            .setNegativeButton("Cancel", null).show()
    }

    private fun sizeText(b: Long) = when {
        b >= 1 shl 30 -> String.format("%.1f GB", b / 1073741824.0)
        b >= 1 shl 20 -> String.format("%.1f MB", b / 1048576.0)
        else -> "${(b + 1023) / 1024} KB"
    }

    /**
     * Checks cloud files once, in memory: for a ROM set, which of the machine's files they hold;
     * for games, what each one is. Then remembers them (only the references are kept).
     */
    private fun addCloud(m: MachineDef, games: Boolean, refs: List<String>) {
        val status = TextView(this).apply { setPadding(dp(24), dp(20), dp(24), dp(8)); textSize = 15f; text = "Checking…" }
        val dlg = AlertDialog.Builder(this).setTitle("Checking the cloud files").setView(status).setCancelable(false).show()
        thread {
            val r = runCatching {
                if (!games) {
                    val all = (RomStore.cloudRefs(this, m) + refs).distinct()
                    val have = LinkedHashMap<String, ByteArray>()
                    for (ref in all) Cloud.matchSet(m, Cloud.name(this, ref), Cloud.readAll(this, ref) { msg -> runOnUiThread { status.text = msg } }, have)
                    val bad = have.filter { (name, b) ->
                        val spec = m.roms.first { it.name == name }
                        spec.size != RomSpec.ANY_SIZE && java.util.zip.CRC32().apply { update(b) }.value != spec.crc
                    }.keys
                    if (have.isEmpty()) "None of ${m.title}'s files are in ${if (refs.size == 1) "that file" else "those files"}."
                    else {
                        RomStore.setCloud(this, m, all, have.keys)
                        val missing = m.roms.filter { !it.optional && it.name !in have && !RomStore.onPhone(this, m, it) }.map { it.name }
                        buildString {
                            append("Found ${have.size} file(s). They stay in the cloud and are fetched each time ${m.title} starts.")
                            if (missing.isNotEmpty()) append("\nStill missing: ${missing.joinToString()}")
                            if (bad.isNotEmpty()) append("\nThe checksum doesn't match MAME's for: ${bad.joinToString()}. It may be a different dump.")
                        }
                    }
                } else {
                    var added = 0
                    for (ref in refs) {
                        val name = Cloud.name(this, ref)
                        runOnUiThread { status.text = name }
                        val size = Cloud.size(this, ref)
                        var crc = size
                        if (!m.cartDisc && !m.cartWholeZip && size in 1..Cloud.STREAM_OVER) {
                            // small games: read once to recognise them (the same checksum as an imported dump)
                            var b = Cloud.readAll(this, ref) { msg -> runOnUiThread { status.text = msg } }
                            if (Cloud.isZip(b)) {
                                // a zip of a single dump: the dump inside
                                val inner = ArrayList<ByteArray>()
                                java.util.zip.ZipInputStream(b.inputStream()).use { z ->
                                    var e = z.nextEntry
                                    while (e != null) { if (!e.isDirectory) inner += z.readBytes(); e = z.nextEntry }
                                }
                                if (inner.size == 1) b = inner[0]
                            }
                            crc = java.util.zip.CRC32().apply { update(b) }.value
                        }
                        val title = m.knownCarts[crc] ?: name.substringBeforeLast('.')
                        RomStore.addCloudCart(this, m, ref, title, crc, size)
                        added++
                    }
                    "Added $added game${if (added == 1) "" else "s"}. They stay in the cloud (☁ in the list) and are fetched when you start one."
                }
            }
            runOnUiThread {
                dlg.dismiss()
                AlertDialog.Builder(this).setMessage(r.getOrElse { "Couldn't read the cloud files: ${it.message}" }).setPositiveButton("OK", null).show()
                rebuild()
            }
        }
    }

    // ---- finding every machine's files in a folder ----

    private fun savedRomFolder(): android.net.Uri? {
        val s = getSharedPreferences("settings", MODE_PRIVATE).getString(RomScanner.PREF_FOLDER, null) ?: return null
        val u = android.net.Uri.parse(s)
        return u.takeIf { contentResolver.persistedUriPermissions.any { p -> p.uri == u && p.isReadPermission } }
    }

    private fun findRoms() {
        val saved = savedRomFolder()
        if (saved == null) { pickRomFolder(); return }
        val name = saved.lastPathSegment?.substringAfterLast(':')?.ifEmpty { "your folder" } ?: "your folder"
        AlertDialog.Builder(this)
            .setTitle("Find my ROMs and games")
            .setMessage("Look through $name (and its subfolders) again? Only new or changed files are read.")
            .setPositiveButton("Rescan") { _, _ -> scanRomFolder(saved) }
            .setNeutralButton("Pick another folder") { _, _ -> pickRomFolder() }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun pickRomFolder() {
        AlertDialog.Builder(this)
            .setTitle("Find my ROMs and games")
            .setMessage("Pick the folder your ROMs are in. Every machine's files are found in it and its subfolders " +
                "by their checksums, so names and folders don't matter: MAME zips, 7z files, loose files and CHD images.\n\n" +
                "Games are found too: known cartridges by checksum, Apple II, Atari and BBC disks and tapes, and Palm apps for the Zodiac. " +
                "You see the list before anything is added.\n\n" +
                "Nothing in the folder changes. PocketPlug remembers it, so next time it's one tap to look again.")
            .setPositiveButton("Pick folder") { _, _ ->
                startActivityForResult(Intent(Intent.ACTION_OPEN_DOCUMENT_TREE).addFlags(
                    Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION), REQ_FIND)
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun scanRomFolder(tree: android.net.Uri) {
        val status = TextView(this).apply { setPadding(dp(24), dp(20), dp(24), dp(8)); textSize = 14f }
        val dlg = AlertDialog.Builder(this).setTitle("Finding ROMs").setView(status).setCancelable(false).show()
        thread {
            val sc = RomScanner(this, tree)
            val res = runCatching { sc.scan { msg -> status.post { status.text = msg } } }
            runOnUiThread {
                dlg.dismiss()
                res.onFailure { AlertDialog.Builder(this).setMessage("Couldn't read the folder: ${it.message}").setPositiveButton("OK", null).show() }
                res.onSuccess { showScanResult(sc, it) }
            }
        }
    }

    private fun showScanResult(sc: RomScanner, hits: List<RomScanner.MachineHits>) {
        // machines already set up only count if something of theirs changed place
        val fresh = hits.filter { !RomStore.isReady(this, it.machine) }
        val complete = fresh.filter { it.complete }
        val partial = fresh.filter { !it.complete }
        val ready = hits.filter { RomStore.isReady(this, it.machine) }
        val big = complete.flatMap { h -> h.found.values }.any { it.entry == null && it.docSize > RomScanner.LINK_ABOVE }
        val text = buildString {
            if (complete.isEmpty() && partial.isEmpty()) append("No new machines")
            append(if (hits.isEmpty()) ": no files for any machine were found.\n" else ".\n")
            if (complete.isNotEmpty()) {
                append("Ready to set up (${complete.size}):\n")
                for (h in complete) append("   ✓ ${h.machine.title}\n")
            }
            if (partial.isNotEmpty()) {
                append("\nFound some files, still missing others:\n")
                for (h in partial) {
                    append("   ◐ ${h.machine.title}\n")
                    append("        missing: ${h.missing.joinToString()}\n")
                }
            }
            if (ready.isNotEmpty()) append("\nAlready set up: ${ready.joinToString { it.machine.title }}\n")
            if (sc.games.isNotEmpty()) {
                append("\nGames found (${sc.games.size}):\n")
                for ((what, n) in sc.games.groupingBy { gameTarget(it) }.eachCount()) append("   🎮 $what: $n\n")
            }
            if (big) append("\nFiles over 100 MB can stay in your folder instead of being copied (saves space; the machine stops working if you move them).")
        }
        val tv = TextView(this).apply { this.text = text; textSize = 13f; setPadding(dp(20), dp(12), dp(20), dp(12)); setTextIsSelectable(true) }
        val b = AlertDialog.Builder(this).setTitle("Find my ROMs and games").setView(ScrollView(this).apply { addView(tv) })
        // partial machines get their files too, so a later folder can finish them
        val todo = complete + partial
        val games = sc.games
        if (todo.isNotEmpty()) {
            b.setPositiveButton("Set up ${complete.size}" + if (partial.isNotEmpty()) " (+${partial.size} partly)" else "") { _, _ ->
                installScan(sc, todo, big) { if (games.isNotEmpty()) pickGames(sc) }
            }
            b.setNegativeButton("Cancel", null)
        } else if (games.isNotEmpty()) {
            b.setPositiveButton("Choose games") { _, _ -> pickGames(sc) }
            b.setNegativeButton("Cancel", null)
        } else b.setPositiveButton("OK", null)
        b.show()
    }

    private fun gameTarget(g: RomScanner.GameHit) = when (g.kind) {
        RomScanner.GameKind.CART -> g.machines.first().title + if (g.machines.size > 1) " (+${g.machines.size - 1})" else ""
        RomScanner.GameKind.DISK -> when (g.library) { "apple2" -> "Apple II"; "atari8" -> "Atari 8-bit"; else -> "BBC Micro" }
        RomScanner.GameKind.PALM -> g.machines.first().title
    }

    /** The games a scan found, all ticked: untick any to leave out, then add. */
    private fun pickGames(sc: RomScanner) {
        val games = sc.games
        val checked = BooleanArray(games.size) { true }
        val labels = games.map { "${it.title}  ·  ${gameTarget(it)}" + if (it.linkable) "  (stays in your folder)" else "" }.toTypedArray()
        AlertDialog.Builder(this)
            .setTitle("Add ${games.size} game${if (games.size == 1) "" else "s"}")
            .setMultiChoiceItems(labels, checked) { _, i, on -> checked[i] = on }
            .setPositiveButton("Add") { _, _ ->
                val picked = games.filterIndexed { i, _ -> checked[i] }
                if (picked.isEmpty()) return@setPositiveButton
                val status = TextView(this).apply { setPadding(dp(24), dp(20), dp(24), dp(8)); textSize = 14f }
                val dlg = AlertDialog.Builder(this).setTitle("Adding games").setView(status).setCancelable(false).show()
                thread {
                    val r = runCatching { sc.installGames(picked) { msg -> status.post { status.text = msg } } }
                    runOnUiThread {
                        dlg.dismiss()
                        val msg = r.fold(onSuccess = { (n, failed) ->
                            buildString {
                                append("Added $n game${if (n == 1) "" else "s"}.")
                                if (picked.any { it.linkable }) append("\nCartridges stay in your folder: moving or deleting them there takes them out of PocketPlug.")
                                if (picked.any { it.kind == RomScanner.GameKind.PALM }) append("\nZodiac apps go onto its SD card the next time you start it.")
                                if (failed.isNotEmpty()) append("\n\nCouldn't add:\n" + failed.take(20).joinToString("\n"))
                            }
                        }, onFailure = { "Stopped: ${it.message}" })
                        // show the new games under their machines
                        val open = openGames().toMutableSet()
                        for (g in picked) for (m in g.machines) open += m.id
                        prefs.edit().putStringSet("games_open", open).apply()
                        AlertDialog.Builder(this).setTitle("Done").setMessage(msg).setPositiveButton("OK", null).show()
                        rebuild()
                    }
                }
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun installScan(sc: RomScanner, todo: List<RomScanner.MachineHits>, askLink: Boolean, then: () -> Unit = {}) {
        fun go(link: Boolean) {
            val status = TextView(this).apply { setPadding(dp(24), dp(20), dp(24), dp(8)); textSize = 14f }
            val dlg = AlertDialog.Builder(this).setTitle("Setting up").setView(status).setCancelable(false).show()
            thread {
                val res = runCatching { sc.install(todo, link) { msg -> status.post { status.text = msg } } }
                runOnUiThread {
                    dlg.dismiss()
                    val msg = res.fold(onSuccess = { r ->
                        buildString {
                            append(if (r.machines.isEmpty()) "No machine is complete yet." else "Ready to play: ${r.machines.joinToString()}.")
                            if (r.linked > 0) append("\n${r.linked} large file${if (r.linked == 1) "" else "s"} left in your folder.")
                            if (r.failed.isNotEmpty()) append("\n\nCouldn't set up:\n" + r.failed.take(20).joinToString("\n"))
                        }
                    }, onFailure = { "Stopped: ${it.message}" })
                    AlertDialog.Builder(this).setTitle("Done").setMessage(msg).setPositiveButton("OK") { _, _ -> then() }
                        .setOnCancelListener { then() }.show()
                    rebuild()
                }
            }
        }
        if (!askLink) { go(false); return }
        AlertDialog.Builder(this)
            .setTitle("Large files")
            .setMessage("Some files are over 100 MB. Copy them into PocketPlug too, or leave them in your folder?")
            .setPositiveButton("Leave in folder") { _, _ -> go(true) }
            .setNegativeButton("Copy them") { _, _ -> go(false) }
            .show()
    }

    @Deprecated("Deprecated in Java")
    // ---- sorting a folder of ROM files ----

    private fun pickSortFolder() {
        AlertDialog.Builder(this)
            .setTitle("Sort a folder of ROMs")
            .setMessage("Pick the folder your ROMs are in (Download, say). Each file is identified by what's inside it, " +
                "not its name: MAME sets by their chips, console games and discs by their headers.\n\n" +
                "Nothing moves until you've seen the list. Sorted files go into a Sorted folder inside the one you pick, " +
                "one folder per system; files it can't identify stay where they are.")
            .setPositiveButton("Pick folder") { _, _ ->
                startActivityForResult(Intent(Intent.ACTION_OPEN_DOCUMENT_TREE).addFlags(
                    Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION or Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION), REQ_SORT)
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun sortFolder(tree: android.net.Uri) {
        runCatching { contentResolver.takePersistableUriPermission(tree, Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION) }
        val status = TextView(this).apply { setPadding(dp(24), dp(20), dp(24), dp(8)); textSize = 14f }
        val dlg = AlertDialog.Builder(this).setTitle("Identifying files").setView(status).setCancelable(false).show()
        thread {
            val fs = FolderSorter(this, tree)
            val res = runCatching {
                status.post { status.text = "Loading the ROM index..." }
                val sorter = FolderSorter.sorter(this)
                fs.scan(sorter) { msg -> status.post { status.text = msg } }
            }
            runOnUiThread {
                dlg.dismiss()
                res.onFailure { AlertDialog.Builder(this).setMessage("Couldn't read the folder: ${it.message}").setPositiveButton("OK", null).show() }
                res.onSuccess { showSortPlan(fs, it) }
            }
        }
    }

    private fun showSortPlan(fs: FolderSorter, plans: List<FolderSorter.Plan>) {
        val known = plans.filter { it.result != null }
        val unknown = plans.filter { it.result == null }
        if (known.isEmpty()) {
            AlertDialog.Builder(this).setTitle("Nothing to sort")
                .setMessage(if (plans.isEmpty()) "The folder is empty." else "None of the ${plans.size} files could be identified.")
                .setPositiveButton("OK", null).show()
            return
        }
        val text = buildString {
            append("${known.size} file${if (known.size == 1) "" else "s"} identified")
            if (unknown.isNotEmpty()) append(", ${unknown.size} left where they are")
            append(".\n")
            // by folder, then each file and why
            for ((folder, ps) in known.groupBy { it.result!!.folder }.toSortedMap(String.CASE_INSENSITIVE_ORDER)) {
                append("\n${FolderSorter.SORTED}/$folder\n")
                for (p in ps.sortedBy { it.doc.name.lowercase() }) {
                    val r = p.result!!
                    append("   ${p.doc.name}")
                    if (r.title != null && !p.doc.name.startsWith(r.title)) append("  = ${r.title}")
                    if (p.companionOf != null) append("  (with ${p.companionOf.name})")
                    else if (r.machine != null && Machines.all.any { it.id == r.machine }) append("  ★ PocketPlug")
                    append("\n")
                }
            }
            if (unknown.isNotEmpty()) {
                append("\nNot identified (staying put):\n")
                for (p in unknown.sortedBy { it.doc.name.lowercase() }.take(300)) append("   ${p.doc.name}\n")
                if (unknown.size > 300) append("   ... and ${unknown.size - 300} more\n")
            }
        }
        val tv = TextView(this).apply { this.text = text; textSize = 12f; setPadding(dp(20), dp(12), dp(20), dp(12)); setTextIsSelectable(true) }
        AlertDialog.Builder(this)
            .setTitle("Where they'll go")
            .setView(ScrollView(this).apply { addView(tv) })
            .setPositiveButton("Move ${known.size}") { _, _ -> runSortMove(fs, plans) }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun runSortMove(fs: FolderSorter, plans: List<FolderSorter.Plan>) {
        val status = TextView(this).apply { setPadding(dp(24), dp(20), dp(24), dp(8)); textSize = 14f }
        val dlg = AlertDialog.Builder(this).setTitle("Sorting").setView(status).setCancelable(false).show()
        thread {
            val res = runCatching { fs.move(plans) { msg -> status.post { status.text = msg } } }
            runOnUiThread {
                dlg.dismiss()
                val msg = res.fold(onSuccess = { r ->
                    buildString {
                        append("Moved ${r.moved} file${if (r.moved == 1) "" else "s"} into ${FolderSorter.SORTED}.")
                        if (r.duplicates > 0) append("\n${r.duplicates} had the same name as a file already there: they're in ${FolderSorter.SORTED}/Duplicates.")
                        if (r.failed.isNotEmpty()) append("\n\nCouldn't move:\n" + r.failed.take(30).joinToString("\n"))
                    }
                }, onFailure = { "Sorting stopped: ${it.message}" })
                AlertDialog.Builder(this).setTitle("Done").setMessage(msg).setPositiveButton("OK", null).show()
            }
        }
    }

    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == REQ_COVER) {
            val (m, g) = pendingCover ?: return
            pendingCover = null
            val uri = data?.data ?: return
            if (resultCode != RESULT_OK) return
            thread {
                val r = runCatching { GameLibrary.setCustom(this, m, g.key, uri) }
                runOnUiThread {
                    r.onFailure { Toast.makeText(this, "Couldn't use that picture: ${it.message}", Toast.LENGTH_LONG).show() }
                    gamePics.remove("${m.id}/${g.key}")
                    renderList()
                }
            }
            return
        }
        if (requestCode == REQ_FIND) {
            val tree = data?.data
            if (resultCode == RESULT_OK && tree != null) {
                runCatching { contentResolver.takePersistableUriPermission(tree, Intent.FLAG_GRANT_READ_URI_PERMISSION) }
                getSharedPreferences("settings", MODE_PRIVATE).edit().putString(RomScanner.PREF_FOLDER, tree.toString()).apply()
                scanRomFolder(tree)
            }
            return
        }
        if (requestCode == REQ_CLOUD) {
            val m = pendingCloud ?: return
            if (resultCode != RESULT_OK || data == null) return
            val uris = ArrayList<android.net.Uri>()
            data.clipData?.let { c -> for (k in 0 until c.itemCount) uris += c.getItemAt(k).uri }
            if (uris.isEmpty()) data.data?.let { uris += it }
            // keep only the permission to read them: the files stay where they are
            for (u in uris) runCatching { contentResolver.takePersistableUriPermission(u, Intent.FLAG_GRANT_READ_URI_PERMISSION) }
            if (uris.isNotEmpty()) addCloud(m, pendingCloudGames, uris.map { "drive:$it" })
            return
        }
        if (requestCode == REQ_SORT) {
            if (resultCode == RESULT_OK) data?.data?.let { sortFolder(it) }
            return
        }
        val m = pendingImport ?: return
        val uri = data?.data
        if (requestCode != REQ_IMPORT || resultCode != RESULT_OK || uri == null) return

        val status = TextView(this).apply { setPadding(dp(24), dp(20), dp(24), dp(8)); textSize = 15f }
        val dlg = AlertDialog.Builder(this).setTitle("Importing ${m.title}").setView(status).setCancelable(false).show()
        thread {
            if (m.media == MediaKind.CARTRIDGE && !pendingBios) {
                val res = runCatching { RomStore.importCarts(this, m, uri) { msg -> runOnUiThread { status.text = msg } } }
                runOnUiThread {
                    dlg.dismiss()
                    val msg = res.fold(
                        onSuccess = { r ->
                            buildString {
                                append(if (r.added.isEmpty()) "No new games found." else "Added ${r.added.size} game${if (r.added.size == 1) "" else "s"}.")
                                if (r.duplicates > 0) append("\n${r.duplicates} already in your library.")
                                if (r.rejected > 0) append("\n${r.rejected} file(s) skipped (not a cartridge for this system).")
                            }
                        },
                        onFailure = { "Import failed: ${it.message}" })
                    AlertDialog.Builder(this).setMessage(msg).setPositiveButton("OK", null).show()
                    rebuild()
                }
                return@thread
            }
            val result = runCatching { RomStore.import(this, m, uri) { msg -> runOnUiThread { status.text = msg } } }
            runOnUiThread {
                dlg.dismiss()
                val msg = result.fold(
                    onSuccess = { r ->
                        when {
                            r.found.isEmpty() -> "None of the files for this machine were found in that file."
                            r.missing.isNotEmpty() -> "Still missing: ${r.missing.joinToString()}"
                            r.badCrc.isNotEmpty() -> "Imported, but the checksum doesn't match MAME's for: ${r.badCrc.joinToString()}. It may be a different dump and might not work."
                            else -> "ROM imported and verified."
                        }
                    },
                    onFailure = { "Import failed: ${it.message}" })
                AlertDialog.Builder(this).setMessage(msg).setPositiveButton("OK", null).show()
                rebuild()
            }
        }
    }

    companion object {
        /**
         * The request another app (a launcher or game tracker) sends to start a machine straight
         * away. Extra "game_id": the machine's set name (e.g. "168pcase"), and for a cartridge machine
         * optionally "/" and the cartridge's title (e.g. "1292apvs/Grand Prix").
         */
        const val ACTION_LAUNCH_GAME = "com.hcode91.pocket.LAUNCH_GAME"
        const val ALL = "All"
        const val FAVS = "★ Favourites"
        const val ACH = "🏆 Achievements"
        const val REQ_IMPORT = 1
        const val REQ_SORT = 2
        const val REQ_FIND = 3
        const val REQ_CLOUD = 4
        const val REQ_COVER = 5
        val BG = 0xFF0E0B1A.toInt()
        val ACCENT = 0xFFFF4FD8.toInt()
        val MUTED = 0xFF9A90C2.toInt()
    }
}
