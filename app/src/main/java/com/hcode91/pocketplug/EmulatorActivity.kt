package com.hcode91.pocketplug

import android.app.Activity
import android.app.AlertDialog
import android.content.pm.ActivityInfo
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.Bundle
import android.os.SystemClock
import android.annotation.SuppressLint
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.View
import android.view.WindowInsets
import android.view.WindowInsetsController
import android.view.WindowManager
import android.widget.Toast

class EmulatorActivity : Activity() {

    companion object {
        /** Longest absence we fast-forward (a neglected pet won't survive it anyway). */
        const val MAX_CATCH_UP = 14 * 86400.0
        /** The arcade cabinet's VOLUME button steps through these. */
        val VOLUME_STEPS = floatArrayOf(1f, 0.55f, 0.25f, 0f)
    }

    private lateinit var machine: MachineDef
    private var handle = 0L
    private var achDefs: List<Achievements.Def> = emptyList()
    private var achToast: android.widget.TextView? = null
    private lateinit var tv: TvView
    private var mat: DanceMatView? = null
    private val pads = arrayOfNulls<ApvsControllerView>(2)
    private val apfPads = arrayOfNulls<ApfControllerView>(2)
    private var coleco: ColecoPadsView? = null
    @Volatile private var colecoStickX = 0f; @Volatile private var colecoStickY = 0f
    private var astroPad: AstrocadeControllerView? = null
    private var astroConsole: AstrocadeConsoleView? = null
    private var a3dPad: Arcade3dPadView? = null
    private var bridge: BridgeCompanionView? = null
    private var beena: BeenaView? = null
    private var mini: MiniArcadeView? = null
    private var pet: EggPetView? = null
    private var phone: PhoneCaseView? = null
    private var arcade: ArcadeCabinetView? = null
    private var bfCab: BasicFunCabinetView? = null
    private var handheld: HandheldView? = null
    private var karaoke: KaraokeMicView? = null
    private var nixie: NixieClockView? = null
    private var joypad: JoystickPadView? = null
    private var ablPad: AblPadView? = null
    private var letsTv: LetsTvView? = null
    private var flightStick: FlightStickView? = null
    private var keychain: KeychainGameView? = null
    private var hh: HhView? = null
    private var padTv: HhView? = null
    private var rolled = 0
    private val linkedFds = ArrayList<android.os.ParcelFileDescriptor>()
    private var chess: ChessComputerView? = null
    private var kit: KitBoardView? = null
    private var tabletop: TabletopView? = null
    private var adam: AdamView? = null
    private var bit90: Bit90View? = null
    private var bmaster: BasicMasterView? = null
    private var msx: MsxView? = null
    private var electron: ElectronView? = null
    private var busicom: BusicomView? = null
    private var boris: BorisView? = null
    private var baffler: BrainBafflerView? = null
    private var fidCard: FidCardView? = null
    private var aim: AimView? = null
    private var altair: AltairView? = null
    private var wide: WideHandheldView? = null
    private var miniFc: MiniFcView? = null
    private var beijue: BeijueView? = null
    private var genius: ArcadeGeniusView? = null
    private var giz: GizmondoView? = null
    /** Nintendo DS / DSi: the view in this window, and the one on a second display */
    @Volatile private var ds: DsView? = null
    @Volatile private var ds2: DsView? = null
    private var cmp: ClassicMaxView? = null
    private var zod: ZodiacView? = null
    private var hsPad: HyperScanPadView? = null
    private var pdPad: PlaydiaPadView? = null
    private var lpPad: LoopyPadView? = null
    private var cgPad: ChallengeGearPadView? = null
    private var vsPad: MultiTouchPad? = null
    private var gwRemote: GameWaveRemoteView? = null
    private var backgammon: BackgammonView? = null
    private var uboard: UniversityBoardView? = null
    private var workstation: DesktopSkin? = null
    private var atari: AtariXlView? = null
    private var acorn: AcornView? = null
    private var bbc: BbcView? = null
    /** the app's settings (several functions also keep a local copy) */
    private val prefs: android.content.SharedPreferences get() = getSharedPreferences("settings", MODE_PRIVATE)
    private var apple2: Apple2View? = null
    private var pc98: Pc98View? = null
    private var towns: TownsView? = null
    private var c64: C64View? = null
    private var cpmPc: CpmView? = null
    private var gear: GameGearView? = null
    private var gameBoy: GameBoyView? = null
    private var ardu: ArduboyView? = null
    private var palm: PalmView? = null
    private var calculator: CalculatorView? = null
    private var classic: ClassicConsoleView? = null
    private var cd32: Cd32View? = null
    private var digi: DigiblastView? = null
    private var pocketLcd: PocketLcdView? = null
    private var heldCart: CartHandheldView? = null
    private var cdi: CdiView? = null
    /** 50 or 60 Hz: as chosen, otherwise by the name of the disc */
    private fun cdiNtsc() = getSharedPreferences("settings", MODE_PRIVATE).getInt("cdi_ntsc_${cartFile?.name}", if (Regex("(?i)[(\\[,_ ](usa?|japan|ntsc)[)\\],_ ]").containsMatchIn(cartFile?.nameWithoutExtension?.plus(" ") ?: "")) 1 else 0)
    private var retro: TvConsoleView? = null
    /** which tape is in the KIM-1's recorder */
    private var kimOwn = false
    private var msx2: MsxHomeView? = null
    private var elk: AcornElectronView? = null
    private var home: HomeComputerView? = null
    private val arcadiaPads = arrayOfNulls<ArcadiaControllerView>(2)
    /** the two controllers of the Arcadia 2001 changed over, remembered for each game */
    private val arcadiaKey get() = "arcadia_swap_${cartFile?.name}"
    private val arcadiaSwap get() = getSharedPreferences("settings", MODE_PRIVATE).getInt(arcadiaKey, 0)
    private var beos: BeosView? = null
    private var plato: PlatoView? = null
    /** touches for the BeOS PC, in order: what (the core's stick), x, y */
    private val beosActs = java.util.concurrent.ConcurrentLinkedQueue<FloatArray>()
    private var beosHat = 0
    private var beosW = 0; private var beosH = 0
    private var townsStickX = 0f; private var townsStickY = 0f
    private var apple2Pad = 0
    private var apple2Ext = 0
    private var bbcPad = 0
    private var laptop: KidsLaptopView? = null
    private var cstart: ClickStartView? = null
    private var tvGlobe: GlobeView? = null
    private var camToy: CameraToyView? = null
    /** The phone's camera, used as a camera toy's lens while the game is on screen. */
    private var toyCam: ToyCamera? = null
    private var atariStick = 0
    /** Atari models without BASIC inside: the menu plugs a BASIC cartridge in */
    private val atariNoBasic = setOf("1200xl", "400", "800")
    // 3B1 mouse: motion gathered between frames
    private val mouseLock = Any()
    private var mouseDx = 0f
    private var mouseDy = 0f
    // computer keyboards: key events go to the core between frames
    private val keyQueue = java.util.concurrent.ConcurrentLinkedQueue<Int>()
    private var floppyFile: java.io.File? = null
    /** CP/M boards: the disk in drive B */
    private var floppyFileB: java.io.File? = null
    @Volatile private var volume = 1f
    private var stickMask = 0
    // LCD pets keep living while the app is closed: the clock is fast-forwarded on return
    private var liveSavedAt = 0L
    @Volatile private var catchUpSeconds = 0.0
    private var cartFile: java.io.File? = null
    private var title = ""

    // inputs from the on-screen controls, one slot per control surface
    private val touchSources = IntArray(4)
    @Volatile private var touchInputs = 0
    @Volatile private var keyInputs = 0
    private val sheetKeys get() = machine.id == "epo_mail" || machine.id == "epo_kabj" || machine.id == "epo_ntpj" || machine.id == "epo_pabj"
    @Volatile private var running = false
    @Volatile private var paused = false
    private var thread: Thread? = null
    private val coreLock = Any()

    private var width = 256
    private var height = 240
    /** the view given to setContentView (the TV + controller stack, on those machines) */
    private var rootView: View? = null
    /** TV on this screen, controller on a second one (see DualScreen) */
    private var dual: DualScreen? = null
    private var refresh = 50.0
    private var sampleRate = 44100
    private var channels = 1

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        machine = Machines.byId(intent.getStringExtra("machine") ?: "") ?: run { finish(); return }
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)

        handle = Native.create(machine.id)
        title = intent.getStringExtra("title") ?: machine.title
        val names: Array<String>
        val paths: Array<String>
        if (machine.media == MediaKind.CARTRIDGE) {
            val cartPath = intent.getStringExtra("cart") ?: ""
            val f = java.io.File(cartPath)
            cartFile = if (cartPath.isEmpty()) null else f
            // consoles with a BIOS get its files first, then the cartridge (none: the built-in game)
            val extra = if (cartPath.isEmpty()) emptyList() else listOf(f)
            val specs = RomStore.present(this, machine)
            // a game kept in the cloud arrives as a memory file or a stream (CloudSession)
            // a game left in the user's folder is read through its document
            val linked = if (cartPath.endsWith(".plink")) RomStore.linkedCart(f) else null
            val linkedPath = if (linked == null) null else {
                val pfd = runCatching { contentResolver.openFileDescriptor(linked.uri, "r") }.getOrNull()
                if (pfd == null) { Toast.makeText(this, "${linked.name} isn't in your folder any more - scan it again", Toast.LENGTH_LONG).show(); finish(); return }
                linkedFds += pfd
                "/proc/self/fd/${pfd.fd}"
            }
            val cloudGame = if (cartPath.endsWith(".cloud")) CloudSession.take("cart")?.also { linkedFds += it } else null
            if (cartPath.endsWith(".cloud") && cloudGame == null) { Toast.makeText(this, "Start the game from the machine list", Toast.LENGTH_LONG).show(); finish(); return }
            names = (specs.map { it.name } + extra.map { if (cloudGame != null) CloudSession.cartName ?: it.name else linked?.name ?: it.name }).toTypedArray()
            paths = (specs.map { spec -> romPath(spec) ?: return } + extra.map { if (cloudGame != null) Cloud.path(cloudGame) else linkedPath ?: it.absolutePath }).toTypedArray()
        } else {
            val specs = RomStore.present(this, machine)
            names = specs.map { it.name }.toTypedArray()
            paths = specs.map { spec -> romPath(spec) ?: return }.toTypedArray()
        }
        // cores that keep temporary files (AppleWin's save states) put them in the cache folder
        runCatching { android.system.Os.setenv("TMPDIR", cacheDir.absolutePath, true) }
        // which country's console it is has to be known when it starts
        if (handle != 0L && (machine.skin == Skin.NES || machine.skin == Skin.GENESIS || machine.skin == Skin.MASTER_SYSTEM)) Native.setOption(handle, 0, getSharedPreferences("settings", MODE_PRIVATE).getInt("region_${machine.id}", 0))
        if (handle != 0L && machine.id == "gameboy") Native.setOption(handle, 0, getSharedPreferences("settings", MODE_PRIVATE).getInt("gb_on_${cartFile?.name}", 0))
        if (handle != 0L && machine.skin == Skin.CD32) {
            Native.mediaInsert(handle, 8, java.io.File(filesDir, "saves/${machine.id}").apply { mkdirs() }.absolutePath)
            Native.setOption(handle, 1, getSharedPreferences("settings", MODE_PRIVATE).getInt("cd32_ntsc_${cartFile?.name}", 0)); if (machine.id == "cdtv") Native.setOption(handle, 4, getSharedPreferences("settings", MODE_PRIVATE).getInt("cdtv_mouse_${cartFile?.name}", 0)) else Native.setOption(handle, 3, getSharedPreferences("settings", MODE_PRIVATE).getInt("cd32_fast_${cartFile?.name}", 0))
        }
        if (handle != 0L && machine.skin == Skin.CDI) {
            Native.mediaInsert(handle, 8, java.io.File(filesDir, "saves/cdi").apply { mkdirs() }.absolutePath)
            Native.setOption(handle, 1, cdiNtsc()); Native.setOption(handle, 2, getSharedPreferences("settings", MODE_PRIVATE).getInt("cdi_speed_${cartFile?.name}", 4))
            Native.setOption(handle, 3, getSharedPreferences("settings", MODE_PRIVATE).getInt("cdi_auto", 1))
        }
        val err = if (handle != 0L) Native.load(handle, names, paths) else "This machine isn't supported by the core"
        if (err != null) {
            Toast.makeText(this, err, Toast.LENGTH_LONG).show()
            finish(); return
        }
        Native.videoInfo(handle).let { width = it[0]; height = it[1]; refresh = it[2] / 1000.0; sampleRate = it[3]; channels = it[4] }
        if (raOn) RetroAch.start(this)
        achDefs = Achievements.defs(this, machine.id)
        Achievements.rules(this, machine.id)?.let { txt ->
            Native.achLoad(handle, txt, Achievements.unlocked(this, machine.id).keys.toTypedArray())?.let { e -> android.util.Log.e("PocketPlug", "achievements: $e") }
        }

        if (Translations.isOn(this, machine.id)) applyTranslation(true)
        if (machine.skin == Skin.DS) startDs(if (machine.media == MediaKind.CARTRIDGE && paths.size > RomStore.present(this, machine).size) paths.last() else null)
        if (hasSaveChip && saveChipFile().exists()) Native.mediaInsert(handle, saveChipSlot, saveChipFile().absolutePath)
        if (machine.id == "flufflav") setZodiacClock()
        if (machine.id == "ewalk2tv") setZodiacClock()            // the pedometer's clock goes on while the app is closed
        if (machine.id == "epo_mail") getSharedPreferences("settings", MODE_PRIVATE).getInt("epo_mail_mascot", 0).let { if (it in 1..12) plugMascot(it) }

        val prefs = getSharedPreferences("settings", MODE_PRIVATE)
        // recently played, newest first, for the machine list
        val recent = (prefs.getString("recent", "") ?: "").split(',').filter { it.isNotEmpty() && it != machine.id }
        prefs.edit().putString("recent", (listOf(machine.id) + recent).take(8).joinToString(",")).apply()
        tv = TvView(this, width, height).apply {
            scanlines = prefs.getBoolean("scanlines", true)
            onMenu = { showMenu() }
            if (lightGun || cameraSword || rollsBall || airCannon) onAim = ::aimGun
            if (handCamera) hands = newHands()
            placeOf = { wide -> placeFor(modeOf(this), wide) }
        }

        when (machine.skin) {
            Skin.PHONE_CASE -> {
                requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_PORTRAIT
                val classic = machine.id == "36pcase"
                val v = PhoneCaseView(this, classic).apply {
                    onInput = { setTouch(0, it) }
                    onMenu = { showMenu() }
                    onReset = { synchronized(coreLock) { Native.reset(handle) } }
                    soundOn = prefs.getBoolean("sound_${machine.id}", true)
                    onSound = { on ->
                        volume = if (on) 1f else 0f
                        prefs.edit().putBoolean("sound_${machine.id}", on).apply()
                    }
                }
                if (classic) volume = if (v.soundOn) 1f else 0f
                phone = v
                setContentView(v)
            }
            Skin.WORKSTATION -> {
                requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_PORTRAIT
                val v = WorkstationView(this).apply {
                    onKey = { code, down -> keyQueue.add(code or (if (down) 0x100 else 0)) }
                    onMenu = { showMenu() }
                    onDisks = { showDiskMenu() }
                }
                workstation = v
                setContentView(v)
                attachDisks()
            }
            Skin.BK -> {
                requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_PORTRAIT
                Native.setOption(handle, 0, if (prefs.getBoolean("bk_colour", true)) 1 else 0)
                val v = BkView(this, machine.id.startsWith("bk0011")).apply {
                    onKey = { code, down -> keyQueue.add(code or (if (down) 0x100 else 0)) }
                    onMenu = { showMenu() }
                    onDisks = { showBkMenu() }
                }
                workstation = v
                setContentView(v)
            }
            Skin.CPM -> {
                requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_PORTRAIT
                val big2 = machine.id == "bigbord2"
                val bitg = machine.id.startsWith("bitgrp")
                val blit = machine.id == "blit"
                if (bitg) Native.setOption(handle, 0, if (prefs.getBoolean("bitgraph_loop", true)) 1 else 0)
                if (blit) Native.setOption(handle, 0, if (prefs.getBoolean("blit_loop", true)) 1 else 0)
                val v = CpmTerminalView(this, if (bitg) 768 else if (blit) 800 else if (big2) 640 else 560,
                    if (bitg || blit) 1024 else if (big2) 288 else 240, CpmTerminalView.styleFor(machine.id)).apply {
                    onKey = { code, down -> keyQueue.add(code or (if (down) 0x100 else 0)) }
                    onMenu = { showMenu() }
                    onDisks = { showDiskMenu() }
                    onMouse = { x, y -> synchronized(coreLock) { Native.setAnalog(handle, 0, x, y) } }
                    onMouseButtons = { setTouch(0, it) }
                }
                workstation = v
                setContentView(v)
                attachDisks()
            }
            Skin.ACORN -> {
                requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_PORTRAIT
                val v = AcornView(this, machine.badge).apply {
                    onKey = { code, down -> keyQueue.add(code or (if (down) 0x100 else 0)) }
                    onMenu = { showMenu() }
                    onDisks = { showAcornMenu() }
                    onMouseMove = { dx, dy -> synchronized(mouseLock) { mouseDx += dx; mouseDy += dy } }
                    onMouseButtons = { setTouch(0, it) }
                }
                acorn = v
                setContentView(v)
                // an Archimedes started with another of its operating systems
                archiOs[machine.id]?.let { (_, def) ->
                    val os = prefs.getInt("os_${machine.id}", def)
                    if (os != def) Native.setOption(handle, 1, os)
                }
                // the core starts with 4 MB; "as sold" goes back to the original memory
                if (machine.id in archiAsSold && !prefs.getBoolean("mem4_${machine.id}", true))
                    Native.setOption(handle, 2, 0)
            }
            Skin.CAMERA_TOY -> {
                // the skin lays itself out for whichever way the phone is held
                requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_FULL_USER
                val v = CameraToyView(this, machine.id == "fairicam").apply {
                    onInput = { setTouch(0, it) }
                    onPicture = { x, y -> Native.setAnalog(handle, 2, x, y) }
                    onMenu = { showMenu() }
                }
                camToy = v
                setContentView(v)
                // the toy's flash as it was left (settings, progress, photos) and the phone's time for its clock
                synchronized(coreLock) {
                    Native.mediaInsert(handle, 0, camToyFlash().absolutePath)
                    setZodiacClock()
                }
            }
            Skin.GLOBE -> {
                requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_PORTRAIT
                val v = GlobeView(this).apply {
                    onTouchCode = { code -> synchronized(coreLock) { Native.keyEvent(handle, code, true); Native.keyEvent(handle, code, false) } }
                    onAngle = { a -> synchronized(coreLock) { Native.setOption(handle, 101, a) } }
                    onInput = { setTouch(0, it) }
                    onChannel = { c -> globeChannel(c) }
                    onChannelList = { pickGlobeChannel() }
                    onFind = { findOnGlobe() }
                    onMenu = { showMenu() }
                }
                tvGlobe = v
                globeChannel(prefs.getInt("tvglobe_channel", 5))
                setContentView(StackLayout(this).apply {
                    setBackgroundColor(0xFF101828.toInt())
                    add(tv, 0.75f)
                    add(v, 1.3f)
                })
            }
            Skin.CLICKSTART -> {
                requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_PORTRAIT
                val v = ClickStartView(this).apply {
                    onKey = { code, down -> keyQueue.add(code or (if (down) 0x100 else 0)) }
                    onMenu = { showMenu() }
                    onMouseMove = { dx, dy -> synchronized(mouseLock) { mouseDx += dx; mouseDy += dy } }
                    onMouseButtons = { setTouch(0, it) }
                }
                cstart = v
                setContentView(StackLayout(this).apply {
                    setBackgroundColor(0xFF0E1530.toInt())
                    add(tv, 0.75f)
                    add(v, 0.9f)
                })
            }
            Skin.KIDS_LAPTOP -> {
                requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_PORTRAIT
                val v = KidsLaptopView(this, machine.badge).apply {
                    onKey = { code, down -> keyQueue.add(code or (if (down) 0x100 else 0)) }
                    onMenu = { showMenu() }
                    onMouseMove = { dx, dy -> synchronized(mouseLock) { mouseDx += dx; mouseDy += dy } }
                    onMouseButtons = { setTouch(0, it) }
                }
                laptop = v
                setContentView(v)
            }
            Skin.DESKTOP_3B1 -> {
                requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_PORTRAIT
                val v = Desktop3b1View(this).apply {
                    onKey = { code, down -> keyQueue.add(code or (if (down) 0x100 else 0)) }
                    onMenu = { showMenu() }
                    onDisks = { showDiskMenu() }
                    onMouseMove = { dx, dy -> synchronized(mouseLock) { mouseDx += dx; mouseDy += dy } }
                    onMouseButtons = { setTouch(0, it) }
                }
                workstation = v
                setContentView(v)
                attachDisks()
            }
            Skin.ATARI_XL -> {
                requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_PORTRAIT
                val v = AtariXlView(this, when (machine.badge) {
                    "130xe", "65xe", "800xe" -> AtariXlView.MODEL_XE
                    "400" -> AtariXlView.MODEL_400
                    "800" -> AtariXlView.MODEL_800
                    "800xl" -> AtariXlView.MODEL_800XL
                    "600xl" -> AtariXlView.MODEL_600XL
                    else -> AtariXlView.MODEL_1200XL
                }).apply {
                    onKey = { code, down -> keyQueue.add(code or (if (down) 0x100 else 0)) }
                    onMenu = { showMenu() }
                    onDisks = { showAtariMenu() }
                    onJoy = { setTouch(0, it) }
                }
                atari = v
                setContentView(v)
                if (machine.badge in atariNoBasic && prefs.getBoolean("basic_${machine.id}", false))
                    Native.setOption(handle, 1, 1)
                startDisk()?.let { loadAtari(it, 2) }
            }
            Skin.BBC -> {
                requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_PORTRAIT
                val v = BbcView(this, bbcStyle(machine)).apply {
                    onKey = { code, down -> keyQueue.add(code or (if (down) 0x100 else 0)) }
                    onMenu = { showMenu() }
                    onDisks = { showBbcMenu() }
                    onPad = { setTouch(0, it or keyPadBits()) ; bbcPad = it }
                }
                bbc = v
                setContentView(v)
                if (prefs.getBoolean("bbc_cursor_${machine.id}", false)) {
                    Native.setOption(handle, 1, 1)
                    v.padLabels = arrayOf("←", "→", "↑", "↓")
                }
                startDisk()?.let { loadBbc(it, true, 0) }
            }
            Skin.CPM_PORTABLE -> {
                requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_FULL_USER
                val v = CpmView(this).apply {
                    onKey = { keyQueue.add(it or 0x100) }
                    onMenu = { showMenu() }
                    onGames = { showCpmGames() }
                    onWays = { w -> cpmGame?.let { prefs.edit().putInt("cpm_ways_${it.title}", w).apply() } }
                    onKeysShown = { on -> prefs.edit().putBoolean("cpm_keys", on).apply() }
                    keysShown = prefs.getBoolean("cpm_keys", true)
                    tint = prefs.getInt("cpm_tint", 0)
                }
                cpmPc = v
                setContentView(v)
                Native.setOption(handle, 1, CPM_CLOCK[prefs.getInt("cpm_speed", 0)])
                (intent.getStringExtra("title")?.let { cpmGames.find(it) } ?: prefs.getString("cpm_game", null)?.let { t -> cpmGames.list().firstOrNull { it.title == t } })?.let { playCpm(it) }
            }
            Skin.RETRO_CONSOLE -> {
                requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_FULL_USER
                val v = TvConsoleView(this, ConsoleLook.of(machine.id), width, height).apply {
                    onInput = { setTouch(0, it) }
                    onAnalog = { x, y -> synchronized(coreLock) { if (handle != 0L) Native.setAnalog(handle, 0, x, y) } }
                    onKey = { k, down -> keyQueue.add((if (kind == 3 && k < 12) k + 12 else k) or (if (down) 0x100 else 0)) }
                    onMenu = { showMenu() }
                    label = if (cartFile != null) title.toString() else null
                }
                retro = v
                setContentView(v)
                if (v.look.isIntv) synchronized(coreLock) { Native.setOption(handle, 10, prefs.getInt("intv_swap_${cartFile?.name}", 0)) }
                retroOptions()
            }
            Skin.CD32 -> {
                requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_FULL_USER
                val v = Cd32View(this, width, height, machine.id == "cdtv").apply {
                    onInput = { setTouch(0, it) }
                    onMenu = { showMenu() }
                    onReset = { synchronized(coreLock) { if (handle != 0L) Native.reset(handle) } }
                    label = if (cartFile != null) title.toString() else null
                }
                cd32 = v
                setContentView(v)
            }
            Skin.POCKET_LCD -> {
                requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_FULL_USER
                val v = PocketLcdView(this, PocketLook.of(machine.id), width, height).apply {
                    onInput = { setTouch(0, it) }
                    onPen = { p -> synchronized(coreLock) { if (handle != 0L) Native.setAnalog(handle, 9, p?.x ?: -2f, p?.y ?: 0f) } }
                    onMenu = { showMenu() }
                    label = if (cartFile != null) title.toString() else null
                }
                pocketLcd = v
                if (machine.id == "gamecom") Native.setOption(handle, 7, prefs.getInt("gamecom_grey", 0))
                setContentView(v)
            }
            Skin.CART_HANDHELD -> {
                requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_FULL_USER
                val v = CartHandheldView(this, machine.id == "atarilynx", width, height).apply {
                    onInput = { setTouch(0, it) }
                    onKnob = { x -> if (x != null) synchronized(coreLock) { if (handle != 0L) Native.setAnalog(handle, 0, x, 0f) } }
                    onMenu = { showMenu() }
                    label = if (cartFile != null) title.toString() else null
                }
                heldCart = v
                if (v.lynx) { Native.setOption(handle, 0, prefs.getInt("lynx_turn_${cartFile?.name}", 0)); Native.setOption(handle, 1, prefs.getInt("lynx_glow", 0)) } else Native.setOption(handle, 1, prefs.getInt("microvision_keys", 0))
                setContentView(v)
            }
            Skin.DIGIBLAST -> {
                requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_FULL_USER
                val v = DigiblastView(this, width, height).apply {
                    onInput = { setTouch(0, it) }
                    onMenu = { showMenu() }
                    label = if (cartFile != null) title.toString() else null
                }
                digi = v
                Native.setOption(handle, 1, prefs.getInt("digiblast_tv", 0)); Native.setOption(handle, 2, prefs.getInt("digiblast_cpi", 3))
                setContentView(v)
            }
            Skin.CDI -> {
                requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_FULL_USER
                val v = CdiView(this, width, height).apply {
                    onInput = { setTouch(0, it) }
                    onMove = { x, y -> synchronized(coreLock) { if (handle != 0L) Native.setAnalog(handle, 9, x, y) } }
                    onMenu = { showMenu() }
                    onReset = { synchronized(coreLock) { if (handle != 0L) Native.reset(handle) } }
                    label = if (cartFile != null) title.toString() else null
                }
                cdi = v
                setContentView(v)
            }
            Skin.NES, Skin.GENESIS, Skin.MASTER_SYSTEM -> {
                requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_FULL_USER
                val v = ClassicConsoleView(this, machine.skin == Skin.GENESIS, width, height, machine.skin == Skin.MASTER_SYSTEM).apply {
                    onInput = { setTouch(0, it) }
                    onMenu = { showMenu() }
                    onReset = { synchronized(coreLock) { if (handle != 0L) Native.reset(handle) } }
                    onAim = { x, y -> synchronized(coreLock) { if (handle != 0L) Native.setAnalog(handle, 0, x, y) } }
                    label = if (cartFile != null) title.toString() else null
                    six = prefs.getInt("gen_three", 0) == 0
                }
                classic = v
                setContentView(v)
                if (machine.skin == Skin.GENESIS) Native.setOption(handle, 1, prefs.getInt("gen_three", 0))
                else if (machine.skin == Skin.MASTER_SYSTEM) { Native.setOption(handle, 2, prefs.getInt("sms_fm", 0)); Native.setOption(handle, 1, prefs.getInt(nesPortKey(), 0)); Native.setOption(handle, 3, prefs.getInt("sms_glasses", 0)) }
                else { Native.setOption(handle, 1, prefs.getInt(nesPortKey(), 0)); Native.setOption(handle, 2, prefs.getInt("nes_sprites", 0)) }
                if (cartFile != null) raGameFile(java.io.File(paths.last()))
            }
            Skin.MSX_HOME -> {
                requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_FULL_USER
                val v = MsxHomeView(this, width, height, machine.id == "hbf1xv").apply {
                    onKey = { code, down -> keyQueue.add(code or (if (down) 0x100 else 0)) }
                    onJoy = { setTouch(0, it) }
                    onMenu = { showMenu() }
                    onGames = { showMsxGames() }
                    onKeys = { chooseMsxKeys() }
                    onKeysShown = { on -> prefs.edit().putBoolean("msx_keys", on).apply() }
                    keysShown = prefs.getBoolean("msx_keys", false)
                }
                msx2 = v
                setContentView(v)
                Native.setOption(handle, 1, prefs.getInt("msx_hz", 0))
                Native.mediaInsert(handle, 8, java.io.File(filesDir, "saves/${machine.id}").apply { mkdirs() }.absolutePath)
                (startDisk()?.let { msxGames.find(it) } ?: prefs.getString("msx_game_${machine.id}", null)?.let { msxGames.find(java.io.File(msxGames.dir, it)) })?.let { playMsx(it) }
            }
            Skin.CALCULATOR -> {
                requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_FULL_USER
                val v = CalculatorView(this, width, height, CalculatorView.of(machine.id)).apply {
                    onKey = { code, down -> keyQueue.add(code or (if (down) 0x100 else 0)) }
                    onMenu = { showMenu() }
                    onPrograms = { showCalculatorFiles() }
                }
                calculator = v
                setContentView(v)
                startCalculator()
            }
            Skin.PALM -> {
                requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_FULL_USER
                val v = PalmView(this, machine.id).apply {
                    onInput = { setTouch(0, it) }
                    onPen = { x, y -> synchronized(coreLock) { if (handle != 0L) Native.setAnalog(handle, 0, x, y) } }
                    onMenu = { showMenu() }
                    onGames = { showPalmGames() }
                    onKeys = { choosePalmKeys() }
                    area = prefs.getBoolean("palm_area", false)
                }
                palm = v
                setContentView(v)
                Native.setOption(handle, 0, prefs.getInt("palm_os_${machine.id}", 0))
                Native.setOption(handle, 2, prefs.getInt("palm_white", 0))
                // games found by a folder scan
                val found = java.io.File(palmGames.dir, ".found").listFiles()?.filter { it.isFile }.orEmpty()
                if (found.isNotEmpty()) { val open = found.map { it.name to it.inputStream() }; runCatching { palmGames.add(open) }; open.forEach { it.second.close() }; found.forEach { it.delete() } }
                val g = intent.getStringExtra("title")?.let { palmGames.find(it) } ?: prefs.getString("palm_game_${machine.id}", null)?.let { t -> palmGames.list().firstOrNull { it.title == t } }
                playPalm(g)
            }
            Skin.ACORN_ELECTRON -> {
                requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_FULL_USER
                val v = AcornElectronView(this, width, height).apply {
                    onKey = { code, down -> keyQueue.add(code or (if (down) 0x100 else 0)) }
                    onJoy = { setTouch(0, it) }
                    onMenu = { showMenu() }
                    onGames = { showElkGames() }
                    onKeys = { chooseElkKeys() }
                    onKeysShown = { on -> prefs.edit().putBoolean("elk_keys", on).apply() }
                    keysShown = prefs.getBoolean("elk_keys", true)
                }
                elk = v
                setContentView(v)
                Native.setOption(handle, 3, prefs.getInt("elk_fast", 1))
                Native.setOption(handle, 1, prefs.getInt("elk_plus1", 0))
                (startDisk()?.let { elkGames.find(it) } ?: prefs.getString("elk_game", null)?.let { elkGames.find(java.io.File(elkGames.dir, it)) })?.let { playElk(it) }
            }
            Skin.HOME_COMPUTER -> {
                requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_FULL_USER
                val v = HomeComputerView(this, width, height, HomeLook.of(machine.id)).apply {
                    onKey = { code, down -> keyQueue.add(code or (if (down) 0x100 else 0)) }
                    onJoy = { setTouch(0, look.joyBits(it)) }
                    onMenu = { showMenu() }
                    onGames = { showHomeGames() }
                    onKeys = { chooseHomeKeys() }
                    onMouse = { dx, dy -> synchronized(mouseLock) { mouseDx += dx; mouseDy += dy } }
                    onKeysShown = { on -> prefs.edit().putBoolean("${homeLib}_keys", on).apply() }
                    keysShown = prefs.getBoolean("${homeLib}_keys", true)
                }
                home = v
                setContentView(v)
                homeOptions()
                homeSystem()
                if (homeLib == "hp85") synchronized(coreLock) { hpTape() }
                (startDisk()?.let { homeGames.find(it) } ?: prefs.getString("${homeLib}_game", null)?.let { homeGames.find(java.io.File(homeGames.dir, it)) })?.let { playHome(it) }
            }
            Skin.C64, Skin.C128 -> {
                // the skin lays itself out for whichever way the phone is held
                requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_FULL_USER
                val v = C64View(this, c128).apply {
                    onKey = { code, down -> keyQueue.add(code or (if (down) 0x100 else 0)) }
                    onInput = { setTouch(0, it) }
                    onMenu = { showMenu() }
                    onGames = { showC64Games() }
                    onSwapDisk = { swapC64Next() }
                    onTape = { t -> synchronized(coreLock) { Native.setOption(handle, 6, t) } }
                    onPort = { swapC64Port() }
                    onKeysShown = { on -> prefs.edit().putBoolean("${c64Lib}_keys", on).apply() }
                }
                c64 = v
                setContentView(v)
                startC64(v)
            }
            Skin.PC98 -> {
                requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_PORTRAIT
                val v = Pc98View(this, machine.badge).apply {
                    onKey = { code, down -> keyQueue.add(code or (if (down) 0x100 else 0)) }
                    onMenu = { showMenu() }
                    onDisks = { showPc98Menu() }
                    onMouseMove = { dx, dy -> synchronized(mouseLock) { mouseDx += dx; mouseDy += dy } }
                    onMouseButtons = { setTouch(0, it) }
                }
                pc98 = v
                setContentView(v)
                Native.setOption(handle, 0, prefs.getInt("pc98_speed_${machine.id}", if (machine.id == "pc9801") 0 else 1))
                Native.setOption(handle, 1, prefs.getInt("pc98_sound_${machine.id}", 0))
                // the disks left in the drives last time go back in before the machine starts
                for (d in 0..2) prefs.getString("pc98_disk${d}_${machine.id}", null)?.let { n ->
                    val f = java.io.File(pc98Dir(), n)
                    if (f.exists() && Native.mediaInsert(handle, d, f.absolutePath) == null && d == 0) v.diskLabel = f.nameWithoutExtension
                }
                startDisk()?.let { f ->
                    if (Native.mediaInsert(handle, 0, f.absolutePath) == null) v.diskLabel = f.nameWithoutExtension
                }
            }
            Skin.FM_TOWNS -> {
                // the skin lays itself out for whichever way the phone is held
                requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_FULL_USER
                val v = TownsView(this).apply {
                    onKey = { code, down -> keyQueue.add(code or (if (down) 0x100 else 0)) }
                    onInput = { setTouch(0, it) }
                    onMenu = { showMenu() }
                    onDisks = { showTownsDisks() }
                    onMouseMove = { dx, dy -> synchronized(mouseLock) { mouseDx += dx; mouseDy += dy } }
                    onKeysShown = { on -> prefs.edit().putBoolean("fmtowns_keys", on).apply() }
                    keysShown = prefs.getBoolean("fmtowns_keys", false)
                    sixButtons = prefs.getInt("fmtowns_pad", 0) == 1
                }
                towns = v
                setContentView(v)
                Native.setOption(handle, 0, prefs.getInt("fmtowns_speed", 1))
                Native.setOption(handle, 1, prefs.getInt("fmtowns_pad", 0))
                Native.setOption(handle, 2, prefs.getInt("fmtowns_boot", 0))
                Native.setOption(handle, 3, prefs.getInt("fmtowns_ram", 2))
                Native.setOption(handle, 4, prefs.getInt("fmtowns_model", 0))
                Native.mediaInsert(handle, 8, townsDisks.settings.absolutePath)
                // the disks left in last time go back in before it starts
                for (d in 0..3) townsDisks.find(townsKind(d), prefs.getString("fmtowns_disk$d", null))?.let { f ->
                    val img = townsDisks.image(f)
                    if (img != null && Native.mediaInsert(handle, d, img.absolutePath) == null && d == 3) v.discLabel = townsDisks.label(f)
                }
            }
            Skin.TELNET, Skin.STORY, Skin.J2ME -> finish() // played in TelnetActivity, StoryActivity
            Skin.PLATO -> {
                requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_FULL_USER
                val v = PlatoView(this).apply {
                    plasma = getSharedPreferences("settings", MODE_PRIVATE).getBoolean("plato_plasma", false)
                    onKey = { code -> keyQueue.add(code or 0x100) }
                    onTouch = { x, y -> synchronized(coreLock) { Native.setAnalog(handle, 0, x, y) } }
                    onMenu = { showMenu() }
                    onLessons = { showPlatoLessons() }
                }
                plato = v
                setContentView(v)
                startPlato()
            }
            Skin.BEOS_PC -> {
                requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_FULL_USER
                val v = BeosView(this).apply {
                    onKey = { code, down -> keyQueue.add(code or (if (down) 0x100 else 0)) }
                    onPoint = { x, y -> beosActs.add(floatArrayOf(8f, x, y)) }
                    onButtons = { b -> beosActs.add(floatArrayOf(11f, ((b shr 16 and 1) or (b shr 18 and 1 shl 1)).toFloat(), 0f)) }
                    onMouseMove = { dx, dy -> beosActs.add(floatArrayOf(9f, dx, dy)) }
                    onMenu = { showMenu() }
                    onFiles = { showBeosFiles() }
                    onKeysShown = { on -> prefs.edit().putBoolean("beos_keys", on).apply() }
                    keysShown = prefs.getBoolean("beos_keys", false)
                    trackpad = prefs.getInt("beos_touch", 0) == 1
                    placeOf = { wide -> placeFor("skin", wide) }
                }
                beos = v
                setContentView(v)
                Native.setOption(handle, 0, prefs.getInt("beos_speed", 1))
                Native.setOption(handle, 1, prefs.getInt("beos_ram", 1))
                if (beosHd.exists() && (bsd || beosBoot.exists())) {
                    if (!bsd) Native.mediaInsert(handle, 0, beosBoot.absolutePath)
                    Native.mediaInsert(handle, 2, beosHd.absolutePath)
                } else v.postDelayed({ if (!isFinishing) showBeosFiles() }, 400)
            }
            Skin.APPLE2 -> {
                requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_PORTRAIT
                val v = Apple2View(this).apply {
                    setFrameSize(width, height)
                    onKey = { code, down -> keyQueue.add(code or (if (down) 0x100 else 0)) }
                    onMenu = { showMenu() }
                    onDisks = { showApple2Menu() }
                    onPad = { apple2Pad = it; setTouch(0, apple2Pad or apple2Ext) }
                }
                apple2 = v
                setContentView(v)
                Native.setOption(handle, 0, prefs.getInt("a2_monitor", 0))
                // the disks left in the drives last time go back in (no restart: the //e is waiting for one)
                for (d in 0..1) prefs.getString("a2_disk$d", null)?.let { n ->
                    val f = java.io.File(apple2Dir(), n)
                    if (f.exists() && Native.mediaInsert(handle, d, apple2Work(f).absolutePath) == null && d == 0) { v.mediaLabel = f.nameWithoutExtension; raGameFile(f) }
                }
                startDisk()?.let { loadApple2(it, 0, true) }
            }
            Skin.NIXIE_CLOCK -> {
                requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_PORTRAIT
                val v = NixieClockView(this).apply {
                    tickTock = prefs.getBoolean("ticktock_${machine.id}", true)
                    mainsHz = prefs.getInt("mains_${machine.id}", 50)
                    onInput = { setTouch(0, it) }
                    onMenu = { showMenu() }
                    onTickTock = { on ->
                        prefs.edit().putBoolean("ticktock_${machine.id}", on).apply()
                        synchronized(coreLock) { Native.setOption(handle, 1, if (on) 1 else 0) }
                    }
                    onMains = { hz ->
                        prefs.edit().putInt("mains_${machine.id}", hz).apply()
                        synchronized(coreLock) { Native.setOption(handle, 2, hz) }
                    }
                }
                nixie = v
                setContentView(v)
                // the chosen display and retirement date stay as they were left
                val live = liveFile()
                if (live.exists()) Native.loadState(handle, live.absolutePath)
            }
            Skin.C64DTV -> {
                requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_PORTRAIT
                val m = DtvJoystickView(this).apply { onInput = { setTouch(0, it) } }
                setContentView(StackLayout(this).apply {
                    setBackgroundColor(0xFF0B0814.toInt())
                    add(tv, 0.92f)
                    add(m, 0.8f)
                })
            }
            Skin.JOYSTICK_TV -> {
                requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_PORTRAIT
                val m = JoystickPadView(this).apply { onInput = { setTouch(0, it) } }
                joypad = m
                setContentView(StackLayout(this).apply {
                    setBackgroundColor(0xFF0B0814.toInt())
                    add(tv, 0.92f)
                    add(m, 0.8f)
                })
            }
            Skin.PAD_TV -> {
                // a TV over a controller described by an HhSkin (no screen of its own)
                requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_PORTRAIT
                val sk = HhSkin.forMachine(machine.id)!!
                val m = HhView(this, sk, 8, 8).apply {
                    // on a sheet of keys the slot's bit is part of the key's number, except on the board that has a slot
                    onInput = {
                        if (it and CODE_BITS == MASCOT_PLUG && machine.id == "epo_mail") { setTouch(0, 0); if (!paused) pickMascot() }
                        else if (!hasCards) setTouch(0, it)
                        else { setTouch(0, it and CARD_SLOT.inv()); if (it and CARD_SLOT != 0) pickCard() }
                    }
                    onOption = { id, value -> synchronized(coreLock) { Native.setOption(handle, id, value) } }
                    onMenu = { showMenu() }
                    onReset = { synchronized(coreLock) { Native.reset(handle) } }
                }
                for ((id, value) in m.initialOptions()) Native.setOption(handle, id, value)
                padTv = m
                setContentView(StackLayout(this).apply {
                    setBackgroundColor(0xFF0B0814.toInt())
                    add(tv, 0.92f)
                    add(m, sk.h / sk.w)
                })
            }
            Skin.CHESS -> {
                requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_PORTRAIT
                val v = ChessComputerView(this, machine.badge).apply {
                    onInput = { setTouch(0, it) }
                    onBoard = { code -> keyQueue.add(code or 0x100) }
                    onMenu = { showMenu() }
                }
                chess = v
                setContentView(v)
            }
            Skin.ADAM -> {
                requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_PORTRAIT
                val v = AdamView(this, width, height).apply {
                    onKey = { code, down -> keyQueue.add(code or (if (down) 0x100 else 0)) }
                    onPad = { setTouch(0, it) }
                    onMenu = { showMenu() }
                    onMedia = { showAdamMenu() }
                }
                adam = v
                setContentView(v)
            }
            Skin.FID_CARD -> {
                requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_PORTRAIT
                val v = FidCardView(this, machine.badge).apply {
                    onKey = { code, down -> keyQueue.add(code or (if (down) 0x100 else 0)) }
                    onMenu = { showMenu() }
                }
                fidCard = v
                setContentView(v)
            }
            Skin.BRAIN_BAFFLER -> {
                requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
                val v = BrainBafflerView(this).apply {
                    onKey = { code, down -> keyQueue.add(code or (if (down) 0x100 else 0)) }
                    onMenu = { showMenu() }
                }
                baffler = v
                setContentView(v)
            }
            Skin.BORIS -> {
                requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_PORTRAIT
                val v = BorisView(this, machine.badge == "dpl").apply {
                    onInput = { setTouch(0, it) }
                    onMenu = { showMenu() }
                }
                boris = v
                setContentView(v)
            }
            Skin.MSX -> {
                requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_PORTRAIT
                if (machine.id == "bruc100a") Native.setOption(handle, 0, prefs.getInt("bruc100a_fw", 0))
                val v = MsxView(this, width, height).apply {
                    onKey = { code, down -> keyQueue.add(code or (if (down) 0x100 else 0)) }
                    onMenu = { showMenu() }
                }
                msx = v
                setContentView(v)
            }
            Skin.ELECTRON -> {
                requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_PORTRAIT
                Native.setOption(handle, 0, prefs.getInt("m2105_rom", 0))
                val v = ElectronView(this, width, height).apply {
                    onKey = { code, down -> keyQueue.add(code or (if (down) 0x100 else 0)) }
                    onMenu = { showMenu() }
                }
                electron = v
                setContentView(v)
            }
            Skin.BUSICOM -> {
                requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_PORTRAIT
                val v = BusicomView(this, width, height).apply {
                    decimals = prefs.getInt("busicom_dp", 0); rounding = prefs.getInt("busicom_round", 0)
                    onKey = { code, down -> keyQueue.add(code or (if (down) 0x100 else 0)) }
                    onOption = { id, value ->
                        prefs.edit().putInt(if (id == 0) "busicom_dp" else "busicom_round", if (id == 0) decimals else rounding).apply()
                        synchronized(coreLock) { Native.setOption(handle, id, value) }
                    }
                    onMenu = { showMenu() }
                }
                val dps = intArrayOf(0, 1, 2, 3, 4, 5, 6, 8); val rnd = intArrayOf(0, 1, 8)
                Native.setOption(handle, 0, dps[v.decimals.coerceIn(0, 7)]); Native.setOption(handle, 1, rnd[v.rounding.coerceIn(0, 2)])
                busicom = v
                setContentView(v)
            }
            Skin.BASIC_MASTER -> {
                requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_PORTRAIT
                if (machine.badge == "l3") {
                    Native.setOption(handle, 0, prefs.getInt("bml3_40col", 0))
                    Native.setOption(handle, 1, prefs.getInt("bml3_interlace", 1))
                }
                val v = BasicMasterView(this, machine.badge, width, height).apply {
                    onKey = { code, down -> keyQueue.add(code or (if (down) 0x100 else 0)) }
                    onMenu = { showMenu() }
                    onReset = { synchronized(coreLock) { Native.reset(handle) } }
                }
                bmaster = v
                setContentView(v)
            }
            Skin.BIT90 -> {
                requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_PORTRAIT
                Native.setOption(handle, 0, prefs.getInt("bit90_basic", 1))
                val v = Bit90View(this).apply {
                    onKey = { code, down -> keyQueue.add(code or (if (down) 0x100 else 0)) }
                    onInput = { setTouch(0, it) }
                    onMenu = { showMenu() }
                    onReset = { synchronized(coreLock) { Native.reset(handle) } }
                }
                bit90 = v
                setContentView(v)
            }
            Skin.ALTAIR -> {
                requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
                val vt = prefs.getInt("altair_term", 0)
                Native.setOption(handle, 0, vt)
                val v = AltairView(this, machine.id == "al8800bt").apply {
                    vtMode = vt
                    onKey = { code -> keyQueue.add(code or 0x100) }
                    onInput = { setTouch(0, it) }
                    onMenu = { showMenu() }
                    onDisks = { showAltairMenu() }
                    onPower = {
                        synchronized(coreLock) { Native.reset(handle) }
                        Toast.makeText(this@EmulatorActivity, "Power off and on: memory is cleared", Toast.LENGTH_SHORT).show()
                    }
                }
                altair = v
                setContentView(v)
            }
            Skin.AIM65 -> {
                requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
                val v = AimView(this).apply {
                    onKey = { code, down -> keyQueue.add(code or (if (down) 0x100 else 0)) }
                    onReset = { setTouch(0, if (it) 1 else 0) }
                    onMenu = { showMenu() }
                }
                aim = v
                setContentView(v)
            }
            Skin.TABLETOP -> {
                requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_PORTRAIT
                val muted = prefs.getBoolean("mute_${machine.id}", false)
                if (muted) volume = 0f
                val v = TabletopView(this, width, height).apply {
                    this.muted = muted
                    onInput = { setTouch(0, it) }
                    onMenu = { showMenu() }
                    onMute = { m ->
                        volume = if (m) 0f else 1f
                        prefs.edit().putBoolean("mute_${machine.id}", m).apply()
                    }
                }
                tabletop = v
                setContentView(v)
            }
            Skin.KIT -> {
                requestedOrientation = if (machine.id == "kim1" || machine.id == "tk80") ActivityInfo.SCREEN_ORIENTATION_FULL_USER else ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
                val v = KitBoardView(this, machine.badge).apply {
                    onInput = { setTouch(0, it) }
                    onMenu = { showMenu() }
                }
                kit = v
                setContentView(v)
                if (machine.id == "kim1") synchronized(coreLock) { Native.setOption(handle, 4, prefs.getInt("kim_fast", 1)); Native.setOption(handle, 11, prefs.getInt("kim_more", 0)) }
            }
            Skin.HH -> {
                val hhSkin = HhSkin.forMachine(machine.id)!!
                requestedOrientation = if (hhSkin.landscape) ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE else ActivityInfo.SCREEN_ORIENTATION_SENSOR_PORTRAIT
                val v = HhView(this, hhSkin, width, height).apply {
                    onInput = { setTouch(0, it) }
                    onOption = { id, value -> synchronized(coreLock) { Native.setOption(handle, id, value) } }
                    onMenu = { showMenu() }
                    onReset = { synchronized(coreLock) { Native.reset(handle) } }
                }
                for ((id, value) in v.initialOptions()) Native.setOption(handle, id, value)
                hh = v
                setContentView(v)
                if (machine.id == "cutepet") {   // the pet is picked up where it was left
                    val live = liveFile()
                    if (live.exists()) synchronized(coreLock) { Native.loadState(handle, live.absolutePath); setZodiacClock() }
                }
                if (livePet) {                   // and these live on by their own clock (see start)
                    val live = liveFile()
                    if (live.exists() && Native.loadState(handle, live.absolutePath)) liveSavedAt = prefs.getLong("live_${machine.id}", 0L)
                }
            }
            Skin.KEYCHAIN -> {
                requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_PORTRAIT
                val v = KeychainGameView(this).apply {
                    onInput = { setTouch(0, it) }
                    onMenu = { showMenu() }
                }
                keychain = v
                setContentView(v)
            }
            Skin.FLIGHT_STICK -> {
                requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_PORTRAIT
                val m = FlightStickView(this).apply { onInput = { setTouch(0, it) } }
                flightStick = m
                setContentView(StackLayout(this).apply {
                    setBackgroundColor(0xFF0E0F12.toInt())
                    add(tv, 0.875f)
                    add(m, 1.1f)
                })
            }
            Skin.ABL_TV -> {
                requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_PORTRAIT
                val m = AblPadView(this, machine.badge).apply {
                    onInput = { setTouch(0, it) }
                    onReset = { synchronized(coreLock) { Native.reset(handle) } }
                }
                ablPad = m
                setContentView(StackLayout(this).apply {
                    setBackgroundColor(0xFF0B0814.toInt())
                    add(tv, 0.92f)
                    add(m, 0.8f)
                })
            }
            Skin.HAND_CAMERA -> {
                requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_PORTRAIT
                val m = HandCameraView(this, machine.id == "dbzscout").apply { onHand = ::handAt; onSeen = { setTouch(0, it) } }
                handCam = m
                setContentView(StackLayout(this).apply {
                    setBackgroundColor(0xFF0B0814.toInt())
                    add(tv, 0.92f)
                    add(m, 0.8f)
                })
            }
            Skin.LETS_TV -> {
                requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_PORTRAIT
                val m = LetsTvView(this, machine.badge).apply {
                    onInput = { setTouch(0, it) }
                    onAnalog = { g, x, y -> synchronized(coreLock) { Native.setAnalog(handle, g, x, y) } }
                }
                letsTv = m
                setContentView(StackLayout(this).apply {
                    setBackgroundColor(0xFF0B0814.toInt())
                    add(tv, 0.92f)
                    add(m, 0.8f)
                })
            }
            Skin.BEIJUE -> {
                requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
                val v = BeijueView(this, machine.id == "bkid218", machine.id == "bornkidh").apply {
                    onInput = { setTouch(0, it) }
                    onMenu = { showMenu() }
                    onReset = { synchronized(coreLock) { Native.reset(handle) } }
                }
                beijue = v
                setContentView(v)
            }
            Skin.MINI_FC -> {
                requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_PORTRAIT
                val v = MiniFcView(this).apply {
                    onInput = { setTouch(0, it) }
                    onMenu = { showMenu() }
                }
                miniFc = v
                setContentView(v)
            }
            Skin.WIDE_HANDHELD -> {
                requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
                val v = WideHandheldView(this, machine.id == "bl339").apply {
                    onInput = { setTouch(0, it) }
                    onMenu = { showMenu() }
                    onReset = { synchronized(coreLock) { Native.reset(handle) } }
                }
                wide = v
                setContentView(v)
            }
            Skin.BACKGAMMON -> {
                requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
                val v = BackgammonView(this).apply {
                    onInput = { setTouch(0, it) }
                    onMenu = { showMenu() }
                }
                backgammon = v
                setContentView(v)
            }
            Skin.ARCADE_GENIUS -> {
                requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
                val v = ArcadeGeniusView(this).apply {
                    onInput = { setTouch(0, it) }
                    onMenu = { showMenu() }
                }
                genius = v
                setContentView(v)
            }
            Skin.CLASSIC_MAX -> {
                // the skin lays itself out for whichever way the screen is held
                requestedOrientation = if (machine.badge == "vertical") ActivityInfo.SCREEN_ORIENTATION_FULL_USER
                    else ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
                val v = ClassicMaxView(this, width, height, machine.badge == "vertical").apply {
                    onInput = { setTouch(0, it) }
                    onMenu = { showMenu() }
                }
                cmp = v
                setContentView(v)
            }
            Skin.DS -> {
                // the view lays itself out for whichever way the phone is held
                requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_FULL_USER
                val v = newDsView(DsView.Part.BOTH)
                ds = v
                setContentView(v)
            }
            Skin.GIZMONDO -> {
                requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
                val v = GizmondoView(this).apply {
                    onInput = { setTouch(0, it) }
                    onMenu = { showMenu() }
                }
                giz = v
                setContentView(v)
            }
            Skin.HYPERSCAN -> {
                requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_PORTRAIT
                val pad = HyperScanPadView(this).apply {
                    onInput = { setTouch(1, it) }
                    onAnalog = { stick, x, y -> synchronized(coreLock) { Native.setAnalog(handle, stick, x, y) } }
                }
                hsPad = pad
                val console = HyperScanConsoleView(this).apply {
                    onReset = { synchronized(coreLock) { Native.reset(handle) } }
                    onPower = { powerCycle() }
                }
                setContentView(StackLayout(this).apply {
                    setBackgroundColor(0xFF0B0B0E.toInt())
                    add(tv, 0.85f)
                    add(console, 0.3f)
                    add(pad, 0.65f)
                })
            }
            Skin.GAME_WAVE -> {
                requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_PORTRAIT
                val remote = GameWaveRemoteView(this).apply { onInput = { setTouch(1, it) } }
                gwRemote = remote
                val console = GameWaveConsoleView(this).apply {
                    onReset = { synchronized(coreLock) { Native.reset(handle) } }
                    onPower = { powerCycle() }
                }
                setContentView(StackLayout(this).apply {
                    setBackgroundColor(0xFF101114.toInt())
                    add(tv, 0.75f)
                    add(console, 0.22f)
                    add(remote, 1.0f)
                })
            }
            Skin.VSMILE, Skin.VSMILE_BABY -> {
                requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_PORTRAIT
                val baby = machine.skin == Skin.VSMILE_BABY
                val pad: MultiTouchPad = (if (baby) VSmileBabyPadView(this) else VSmilePadView(this)).apply { onInput = { setTouch(1, it) } }
                vsPad = pad
                val console = VSmileConsoleView(this, baby).apply {
                    onReset = { synchronized(coreLock) { Native.reset(handle) } }
                    onPower = { powerCycle() }
                }
                setContentView(StackLayout(this).apply {
                    setBackgroundColor(0xFF0E1A2E.toInt())
                    add(tv, 0.85f)
                    add(console, 0.3f)
                    add(pad, 0.65f)
                })
            }
            Skin.CHALLENGE_GEAR -> {
                requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_PORTRAIT
                val grade = prefs.getInt("cg_grade_${machine.id}", 0)
                synchronized(coreLock) { Native.setOption(handle, 0, grade) }
                val pad = ChallengeGearPadView(this).apply {
                    grade4 = grade == 1
                    onInput = { setTouch(1, it) }
                    onGrade = { g ->
                        prefs.edit().putInt("cg_grade_${machine.id}", g).apply()
                        synchronized(coreLock) { Native.setOption(handle, 0, g) }
                    }
                }
                cgPad = pad
                setContentView(StackLayout(this).apply {
                    setBackgroundColor(0xFF1C1430.toInt())
                    add(tv, 0.62f)
                    add(pad, 1.0f)
                })
            }
            Skin.LOOPY -> {
                requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_PORTRAIT
                val pad = LoopyPadView(this).apply { onInput = { setTouch(1, it) } }
                lpPad = pad
                val console = LoopyConsoleView(this).apply {
                    onReset = { synchronized(coreLock) { Native.reset(handle) } }
                    onPower = { powerCycle() }
                }
                setContentView(StackLayout(this).apply {
                    setBackgroundColor(0xFF1A1418.toInt())
                    add(tv, 0.85f)
                    add(console, 0.3f)
                    add(pad, 0.65f)
                })
            }
            Skin.PLAYDIA -> {
                requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_PORTRAIT
                val pad = PlaydiaPadView(this).apply { onInput = { setTouch(1, it) } }
                pdPad = pad
                val console = PlaydiaConsoleView(this).apply {
                    onReset = { synchronized(coreLock) { Native.reset(handle) } }
                    onPower = { powerCycle() }
                }
                setContentView(StackLayout(this).apply {
                    setBackgroundColor(0xFF0D0E1A.toInt())
                    add(tv, 0.85f)
                    add(console, 0.3f)
                    add(pad, 0.65f)
                })
            }
            Skin.ZODIAC -> {
                requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
                val v = ZodiacView(this).apply {
                    onInput = { setTouch(0, it) }
                    onMenu = { showMenu() }
                    onAnalog = { stick, x, y -> synchronized(coreLock) { Native.setAnalog(handle, stick, x, y) } }
                }
                zod = v
                setContentView(v)
                // Palm OS picks up its storage heap (apps, settings, calibration) where it was left
                val live = liveFile()
                if (live.exists()) synchronized(coreLock) { setZodiacClock(); Native.loadState(handle, live.absolutePath) }
                synchronized(coreLock) { Native.mediaInsert(handle, 0, zodiacCard().absolutePath) }
                // games found by a folder scan go onto the card now
                val pending = GameLibrary.zodiacPending(this, machine).listFiles()?.filter { it.isFile }.orEmpty()
                if (pending.isNotEmpty()) {
                    // kept for next time if the card couldn't take them all
                    if (addToZodiacCardFiles(pending.map { f -> f.name to { f.inputStream() } })) pending.forEach { it.delete() }
                }
            }
            Skin.UNIVERSITY_BOARD -> {
                requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_PORTRAIT
                val v = UniversityBoardView(this, machine.id == "990189v").apply {
                    onKey = { code, down -> keyQueue.add(code or (if (down) 0x100 else 0)) }
                    onMenu = { showMenu() }
                    onJoy = { setTouch(0, it) }
                }
                uboard = v
                setContentView(v)
            }
            Skin.KARAOKE -> {
                requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_PORTRAIT
                val v = KaraokeMicView(this, width, height).apply {
                    onInput = { setTouch(0, it) }
                    onMenu = { showMenu() }
                }
                karaoke = v
                setContentView(v)
            }
            Skin.HANDHELD -> {
                requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_PORTRAIT
                val v = HandheldView(this).apply {
                    onInput = { setTouch(0, it) }
                    onMenu = { showMenu() }
                }
                handheld = v
                setContentView(v)
            }
            Skin.BASIC_FUN -> {
                requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_PORTRAIT
                val level = prefs.getInt("volume_${machine.id}", 0).coerceIn(0, BasicFunCabinetView.VOLUME_LEVELS - 1)
                volume = VOLUME_STEPS[level]
                val style = BasicFunCabinetView.styleFor(machine.id)
                val v = BasicFunCabinetView(this, style).apply {
                    volumeLevel = level
                    onInput = { setTouch(0, it) }
                    onMenu = { showMenu() }
                    onReset = { synchronized(coreLock) { Native.reset(handle) } }
                    onVolume = {
                        volume = VOLUME_STEPS[it]
                        prefs.edit().putInt("volume_${machine.id}", it).apply()
                    }
                }
                bfCab = v
                setContentView(v)
            }
            Skin.ARCADE_CABINET -> {
                requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_PORTRAIT
                val level = prefs.getInt("volume_${machine.id}", 0).coerceIn(0, ArcadeCabinetView.VOLUME_LEVELS - 1)
                volume = VOLUME_STEPS[level]
                val v = ArcadeCabinetView(this, a6 = machine.id == "a6plus", fw = if (machine.id.startsWith("bf")) 320 else 256).apply {
                    volumeLevel = level
                    onInput = { setTouch(0, it) }
                    onMenu = { showMenu() }
                    onReset = { synchronized(coreLock) { Native.reset(handle) } }
                    onVolume = {
                        volume = VOLUME_STEPS[it]
                        prefs.edit().putInt("volume_${machine.id}", it).apply()
                    }
                }
                arcade = v
                setContentView(v)
            }
            Skin.EGG_PET -> {
                requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_PORTRAIT
                val p = EggPetView(this, petStyle()).apply {
                    onInput = { setTouch(0, it) }
                    onMenu = { showMenu() }
                }
                pet = p
                setContentView(p)
                // pick up the pet where it was left
                val live = liveFile()
                if (live.exists() && Native.loadState(handle, live.absolutePath))
                    liveSavedAt = prefs.getLong("live_${machine.id}", 0L)
            }
            Skin.DANCE_MAT -> {
                requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_PORTRAIT
                val m = DanceMatView(this).apply { onInput = { setTouch(0, it) } }
                mat = m
                setContentView(StackLayout(this).apply {
                    setBackgroundColor(0xFF0B0814.toInt())
                    add(tv, 0.92f)   // TV cabinet incl. margins
                    add(m, 1.12f)    // mat incl. its SELECT/START strip
                })
            }
            Skin.BEENA -> {
                requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_PORTRAIT
                val v = BeenaView(this).apply {
                    onInput = { setTouch(1, it) }
                    onPen = { stick, x, y -> synchronized(coreLock) { Native.setAnalog(handle, stick, x, y) } }
                    onPage = { n -> synchronized(coreLock) { Native.setOption(handle, 0, n) } }
                    onMenu = { showMenu() }
                }
                beena = v
                setContentView(StackLayout(this).apply {
                    setBackgroundColor(0xFF0B0814.toInt())
                    add(tv, 0.68f)
                    add(v, 0.9f)
                })
            }
            Skin.BRIDGE -> {
                requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_PORTRAIT
                val v = BridgeCompanionView(this).apply {
                    onInput = { setTouch(1, it) }
                    onMenu = { showMenu() }
                }
                bridge = v
                setContentView(StackLayout(this).apply {
                    setBackgroundColor(0xFF0B0814.toInt())
                    add(tv, 0.85f)
                    add(v, 0.75f)
                })
            }
            Skin.ARDUBOY -> {
                requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_FULL_USER
                val v = ArduboyView(this, width, height, machine.id == "arduboyfx").apply {
                    onInput = { setTouch(0, it) }
                    onMenu = { showMenu() }
                }
                ardu = v
                setContentView(v)
                if (cartFile != null) raGameFile(java.io.File(paths.last()))
            }
            Skin.GAME_BOY -> {
                requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_FULL_USER
                val v = GameBoyView(this, if (machine.id == "gp32") GameBoyView.GP32 else if (machine.id == "gba") (if (prefs.getInt("gba_sp", 0) == 1) GameBoyView.SP else GameBoyView.ADVANCE) else if (machine.id == "gbcolor") GameBoyView.COLOUR else GameBoyView.GREY, width, height).apply {
                    onInput = { setTouch(0, it) }
                    onMenu = { showMenu() }
                    onLight = { val n = 1 - prefs.getInt("gba_dull", 0); prefs.edit().putInt("gba_dull", n).apply(); synchronized(coreLock) { if (handle != 0L) Native.setOption(handle, 3, n) } }
                    label = if (cartFile != null) title.toString() else null
                }
                gameBoy = v
                if (machine.id == "gameboy") Native.setOption(handle, 1, prefs.getInt("gb_shades", 0))
                if (machine.id == "gp32") { Native.setOption(handle, 1, prefs.getInt("gp32_cpi", 3)); Native.setOption(handle, 2, 1 - prefs.getInt("gp32_menu", 0)); if (cartFile != null) Native.mediaInsert(handle, 1, gpOwner().absolutePath) }
                else { Native.setOption(handle, 2, prefs.getInt("${machine.id}_ghost", 0)); Native.setOption(handle, 3, prefs.getInt("${machine.id}_dull", 0)); Native.setOption(handle, 4, prefs.getInt("gba_sun", 5)) }
                setContentView(v)
                if (cartFile != null && machine.id != "gp32") raGameFile(java.io.File(paths.last()))
            }
            Skin.GAME_GEAR -> {
                requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_FULL_USER
                if (prefs.getInt("gg_japan", 0) == 1) Native.setOption(handle, 0, 1)
                val v = GameGearView(this, width, height).apply {
                    onInput = { setTouch(0, it) }
                    onMenu = { showMenu() }
                }
                gear = v
                setContentView(v)
                if (cartFile != null) raGameFile(java.io.File(paths.last()))
            }
            Skin.COLECO -> {
                requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_PORTRAIT
                val console = ColecoConsoleView(this, if (cartFile != null) title.toString() else "").apply {
                    onReset = { synchronized(coreLock) { Native.reset(handle) } }
                    onPower = { powerCycle() }
                }
                coleco = ColecoPadsView(this).apply {
                    onInput = { source, bits -> setTouch(1 + source, bits) }
                    onTurn = { port, x, y -> synchronized(coreLock) { Native.setAnalog(handle, port, x, y) } }
                }
                plugColeco()
                setContentView(StackLayout(this).apply {
                    setBackgroundColor(0xFF0B0814.toInt())
                    add(tv, 0.75f)
                    add(console, 0.3f)
                    add(coleco!!, 0.9f)
                })
                if (cartFile != null) raGameFile(java.io.File(paths.last()))
            }
            Skin.ARCADIA -> {
                requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_FULL_USER
                val console = ArcadiaConsoleView(this, if (cartFile != null) title.toString() else "").apply {
                    onInput = { setTouch(0, it) }
                    onPower = { powerCycle() }
                }
                val row = android.widget.LinearLayout(this).apply { orientation = android.widget.LinearLayout.HORIZONTAL }
                val middle = View(this)
                for (pl in 0..1) {
                    if (pl == 1) row.addView(middle, android.widget.LinearLayout.LayoutParams(0, android.widget.LinearLayout.LayoutParams.MATCH_PARENT))
                    val v = ArcadiaControllerView(this, pl).apply {
                        onInput = { setTouch(1 + pl, it) }
                        onAnalog = { x, y -> Native.setAnalog(handle, pl, x, y) }
                    }
                    arcadiaPads[pl] = v
                    row.addView(v, android.widget.LinearLayout.LayoutParams(0, android.widget.LinearLayout.LayoutParams.MATCH_PARENT, 1f))
                }
                Native.setOption(handle, 0, arcadiaSwap)
                setContentView(StackLayout(this).apply {
                    setBackgroundColor(0xFF0B0814.toInt())
                    add(tv, 0.75f)
                    add(console, 0.32f)
                    add(row, 0.92f)
                    sides = middle
                })
                if (cartFile != null) raGameFile(java.io.File(paths.last()))
            }
            Skin.APF -> {
                requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_PORTRAIT
                val console = ApfConsoleView(this, if (cartFile != null) title.toString() else "").apply {
                    onReset = { synchronized(coreLock) { Native.reset(handle) } }
                    onPower = { powerCycle() }
                }
                val row = android.widget.LinearLayout(this).apply { orientation = android.widget.LinearLayout.HORIZONTAL }
                for (pl in 0..1) {
                    val v = ApfControllerView(this, pl).apply { onInput = { setTouch(1 + pl, it) } }
                    apfPads[pl] = v
                    row.addView(v, android.widget.LinearLayout.LayoutParams(0, android.widget.LinearLayout.LayoutParams.MATCH_PARENT, 1f))
                }
                setContentView(StackLayout(this).apply {
                    setBackgroundColor(0xFF0B0814.toInt())
                    add(tv, 0.75f)
                    add(console, 0.34f)
                    add(row, 0.95f)
                })
            }
            Skin.ASTROCADE -> {
                requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_PORTRAIT
                val console = AstrocadeConsoleView(this, if (cartFile != null) title.toString() else "").apply {
                    onKeys = { setTouch(2, it) }
                    onReset = { synchronized(coreLock) { Native.reset(handle) } }
                }
                val pad = AstrocadeControllerView(this).apply {
                    onInput = { setTouch(1, it) }
                    onKnob = { x -> synchronized(coreLock) { Native.setAnalog(handle, 0, x, 0f) } }
                }
                astroConsole = console; astroPad = pad
                setContentView(StackLayout(this).apply {
                    setBackgroundColor(0xFF0B0814.toInt())
                    add(tv, 0.75f)
                    add(console, 0.62f)
                    add(pad, 0.55f)
                })
            }
            Skin.MINI_ARCADE -> {
                requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_PORTRAIT
                val v = MiniArcadeView(this).apply {
                    onInput = { setTouch(0, it) }
                    onMenu = { showMenu() }
                    onReset = { synchronized(coreLock) { Native.reset(handle) } }
                }
                mini = v
                setContentView(v)
            }
            Skin.PLUG_PAD -> {
                requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_PORTRAIT
                val pad = Arcade3dPadView(this, blue = true).apply {
                    onInput = { setTouch(1, it) }
                    onReset = { synchronized(coreLock) { Native.reset(handle) } }
                }
                a3dPad = pad
                setContentView(StackLayout(this).apply {
                    setBackgroundColor(0xFF0B0814.toInt())
                    add(tv, 0.85f)
                    add(pad, 0.6f)
                })
            }
            Skin.PHONE_PAD -> {
                requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_PORTRAIT
                val pad = PhonePadView(this).apply { onInput = { setTouch(1, it) } }
                setContentView(StackLayout(this).apply {
                    setBackgroundColor(0xFF0B0814.toInt())
                    add(tv, 0.85f)
                    add(pad, 0.8f)
                })
            }
            Skin.TV_CONSOLE -> {
                requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_PORTRAIT
                val console = Arcade3dConsoleView(this).apply {
                    onReset = { synchronized(coreLock) { Native.reset(handle) } }
                    onPower = { powerCycle() }
                }
                val pad = Arcade3dPadView(this).apply { onInput = { setTouch(1, it) } }
                a3dPad = pad
                setContentView(StackLayout(this).apply {
                    setBackgroundColor(0xFF0B0814.toInt())
                    add(tv, 0.85f)
                    add(console, 0.42f)
                    add(pad, 0.5f)
                })
            }
            Skin.APVS_1292 -> {
                requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_PORTRAIT
                val console: View = if (machine.badge == "1392") {
                    Apvs1392ConsoleView(this, machine.badge, title).apply {
                        onInput = { setTouch(0, it) }
                        onTap = { Native.tapInputs(handle, it) }
                        onReset = { synchronized(coreLock) { Native.reset(handle) } }
                        onPower = { powerCycle() }
                    }
                } else {
                    ApvsConsoleView(this, machine.badge.ifEmpty { "1292" }, title).apply {
                        onInput = { setTouch(0, it) }
                        onTap = { Native.tapInputs(handle, it) }
                        onReset = { synchronized(coreLock) { Native.reset(handle) } }
                        onPower = { powerCycle() }
                    }
                }
                val row = android.widget.LinearLayout(this).apply { orientation = android.widget.LinearLayout.HORIZONTAL }
                for (pl in 0..1) {
                    val v = ApvsControllerView(this, pl, greyBody = machine.badge != "1392").apply {
                        onInput = { setTouch(1 + pl, it) }
                        onAnalog = { x, y -> Native.setAnalog(handle, pl, x, y) }
                    }
                    pads[pl] = v
                    row.addView(v, android.widget.LinearLayout.LayoutParams(0, android.widget.LinearLayout.LayoutParams.MATCH_PARENT, 1f))
                }
                setContentView(StackLayout(this).apply {
                    setBackgroundColor(0xFF0B0814.toInt())
                    add(tv, 0.92f)
                    add(console, 0.34f)
                    add(row, 0.92f)
                })
                if (cartFile != null) raGameFile(java.io.File(paths.last()))
            }
        }
        attachSetupBubble()
        attachFastForwardButton()
        hideSystemBars()
        // TV + controller machines: the controller can go on a second screen
        (rootView as? StackLayout)?.let { s ->
            if (s.childCount > 1 && s.entries().any { it.first === tv }) {
                val bg = (s.background as? android.graphics.drawable.ColorDrawable)?.color ?: 0xFF0B0814.toInt()
                dual = DualScreen(this, tv, s, bg)
            }
        }
        // after DualScreen, so the machines it splits are left to it
        setupScreens()
    }

    override fun setContentView(view: View?) {
        rootView = view
        if (view is SkinPicture) super.setContentView(SkinFrame(this, view).also { f ->
            // on a second display it is there for its controls
            f.placeOf = { wide -> if (f.isAttachedToWindow && f.rootView !== window.decorView) null else placeFor("skin", wide) }
            skinFrame = f
        }) else super.setContentView(view)
    }

    override fun onStart() {
        super.onStart()
        dual?.start()
    }

    override fun onStop() {
        dual?.stop()
        super.onStop()
    }

    // ---- getting-started steps (machines that need more than loading the ROM) ----
    private var setupBubble: SetupBubble? = null

    private fun attachSetupBubble() {
        if (machine.setup.isEmpty()) return
        val prefs = getSharedPreferences("settings", MODE_PRIVATE)
        // open the first time; afterwards just the "?" bubble
        val seen = prefs.getBoolean("setup_seen_${machine.id}", false)
        val b = SetupBubble(this, machine.title, machine.setup, startOpen = !seen) {
            prefs.edit().putBoolean("setup_hidden_${machine.id}", true).apply()
        }
        if (prefs.getBoolean("setup_hidden_${machine.id}", false)) b.visibility = android.view.View.GONE
        prefs.edit().putBoolean("setup_seen_${machine.id}", true).apply()
        addContentView(b, android.view.ViewGroup.LayoutParams(
            android.view.ViewGroup.LayoutParams.MATCH_PARENT, android.view.ViewGroup.LayoutParams.MATCH_PARENT))
        setupBubble = b
    }

    /** OFF/ON switch: the TV goes dark for a moment and the console restarts. */
    private fun powerCycle() {
        paused = true
        tv.powered = false
        tv.invalidate()
        tv.postDelayed({
            synchronized(coreLock) { Native.reset(handle) }
            tv.powered = true
            paused = false
        }, 700)
    }

    private fun setTouch(source: Int, mask: Int) {
        touchSources[source] = mask
        touchInputs = touchSources.fold(0) { a, b -> a or b }
    }

    /** the game is played by tapping what you shoot at */
    private val lightGun get() = machine.id == "cpatrolm" || machine.id == "dinothun" || cassetteGun
    // Big Sports 12 has shooting games: tapping the TV is the gun, everything else is on the pad
    private val cassetteGun get() = machine.id == "cassvisn" && cartFile != null && title.toString().contains("Big Sports", ignoreCase = true)

    /** the finger is the sword: the camera sees it only while it's on the picture */
    private val cameraSword get() = machine.id == "drgqst"

    /** the ball is the finger: a flick up the picture rolls it, a slow slide aims */
    private val rollsBall get() = machine.id == "epo_bowl"

    /** the air cannon: a finger on the picture aims it, pulls its trigger and shouts */
    private val airCannon get() = machine.id == "epo_dmon"

    /** the potty doors: calling the pet by its name */
    private val callsPet get() = machine.id == "flufflav"

    /** the karaoke microphones; the first has no songs of its own */
    private val singMic get() = machine.id == "ekara" || machine.id == "ekarag" || machine.id == "ekaraphs"

    /** Consoles that read cards: choose one, and it goes through the reader (a second time too). */
    private val hasCards by lazy { ScanCards.forMachine(machine.id).isNotEmpty() }

    // the mail computer's memory mascots: each keeps its letters in a file of its own
    private val MASCOTS = listOf("Charuru", "Kurau", "Petchi", "Clouds & Stars", "Charuru (pink ears)", "Kurau (light blue ears)", "Kurumiguma", "Clouds & Stars (second)", "Pucchi", "Kurau (green hat)", "Chuta", "Upyo")
    private fun mascotFile(n: Int) = java.io.File(liveFile().parentFile, "epo_mail_mascot$n.sav")
    private var mascotIn = 0
    private fun plugMascot(n: Int) {
        val err = synchronized(coreLock) {
            if (mascotIn > 0) Native.mediaSave(handle, 1, mascotFile(mascotIn).absolutePath)
            Native.mediaEject(handle, 1); mascotIn = 0
            if (n == 0) null else { Native.setOption(handle, 2, n); Native.mediaInsert(handle, 1, if (mascotFile(n).exists()) mascotFile(n).absolutePath else "").also { if (it == null) mascotIn = n } }
        }
        if (err != null) Toast.makeText(this, err, Toast.LENGTH_LONG).show()
        getSharedPreferences("settings", MODE_PRIVATE).edit().putInt("epo_mail_mascot", mascotIn).apply()
    }
    private fun pickMascot() {
        paused = true
        val names = listOf("None") + MASCOTS.mapIndexed { i, m -> if (mascotFile(i + 1).exists()) "$m (used before)" else m }
        AlertDialog.Builder(this).setTitle("Plug in a memory mascot")
            .setSingleChoiceItems(names.toTypedArray(), mascotIn) { d, w -> plugMascot(w); d.dismiss(); paused = false }
            .setNegativeButton("Cancel") { _, _ -> paused = false }
            .setOnCancelListener { paused = false }.show()
    }

    private fun pickCard() {
        val groups = ScanCards.forMachine(machine.id)
        if (groups.isEmpty() || paused) return
        paused = true
        fun insert(card: Int) {
            paused = false
            synchronized(coreLock) { Native.setOption(handle, 1, 0) }
            tv.postDelayed({ if (handle != 0L) synchronized(coreLock) { Native.setOption(handle, 1, card) } }, 80)
            // the duel station reads the card in its slot when SCAN is pressed
            if (machine.id == "duelmast" && card > 0) { tv.postDelayed({ setTouch(1, 1) }, 320); tv.postDelayed({ setTouch(1, 0) }, 520) }
        }
        fun cards(g: ScanCards.Group) {
            AlertDialog.Builder(this).setTitle(g.name)
                .setItems(g.cards.map { it.first }.toTypedArray()) { _, w -> insert(g.cards[w].second) }
                .setNegativeButton("Back") { _, _ -> paused = false; pickCard() }
                .setOnCancelListener { paused = false }.show()
        }
        val names = groups.map { g -> if (g.name.length > 1) g.name else g.name + "   " + g.cards.joinToString(", ") { it.first.substringBefore(',') } }
        AlertDialog.Builder(this).setTitle("Choose a card")
            .setItems((names + "Take the card out").toTypedArray()) { _, w -> if (w < groups.size) cards(groups[w]) else insert(0) }
            .setOnCancelListener { paused = false }.show()
    }

    /** the battle toys: a camera looks for the player's hands, which are the fingers on the picture or on the sensor's window */
    private val handCamera get() = machine.skin == Skin.HAND_CAMERA
    private var handCam: HandCameraView? = null
    private val handAxis = FloatArray(6)
    private val padHand = floatArrayOf(0.35f, 0.5f, 0.65f, 0.5f)
    private fun newHands() = HandTracker({ h, x, y -> handAt(h, x, y); handCam?.show(h, x, y) }, { m -> setTouch(1, m) })
    private fun handAt(h: Int, x: Float, y: Float) { padHand[h * 2] = x; padHand[h * 2 + 1] = y; if (handle != 0L) Native.setAnalog(handle, h, x, y) }

    private fun aimGun(down: Boolean, x: Float, y: Float) {
        if (airCannon) {
            if (handle != 0L) Native.setAnalog(handle, 0, 2 * x - 1, 2 * y - 1)
            setTouch(1, if (down) 0x10001 else 0)
            return
        }
        if (cameraSword || rollsBall) {
            if (handle != 0L) Native.setAnalog(handle, 0, if (down) 2 * x - 1 else 4f, if (down) 2 * y - 1 else 4f)
            return
        }
        tv.cross = null; picture?.cross = null; secondPicture?.cross = null
        if (handle != 0L) Native.setAnalog(handle, 2, x, y)
        setTouch(1, if (!down) 0 else if (cassetteGun) 0x2000 else 1)
    }

    private fun hideSystemBars() {
        window.insetsController?.let {
            it.hide(WindowInsets.Type.systemBars())
            it.systemBarsBehavior = WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        }
    }

    /** pets in a case drawn by [HhView]: kept when you leave, and their clock runs on while the app is closed */
    private val livePet get() = machine.id == "digimon" || machine.id == "digimonv2" || machine.id == "digimonv3" || machine.id == "digicolr"

    /** plug-in games whose own memory chip keeps their save */
    private val hasSaveChip get() = machine.id == "dmbtjunc" || machine.id == "cybrtvbb" || machine.id == "doyousud" ||
        machine.id == "easports" || machine.id == "dreamlif" || machine.id == "dsgnwrld" || machine.id == "dreamlss" || machine.id == "dressmtv" ||
        machine.id == "drgqst" || machine.id == "duelmast" || machine.id == "epo_dtcj" || machine.id == "epo_doka" || machine.id == "epo_bowl" ||
        machine.id == "epo_crok" || machine.id == "epo_dmon" || machine.id == "epo_golf" || machine.id == "epo_mini" || machine.id == "epo_guru" || machine.id == "epo_mail" ||
        machine.id == "epo_tetr" || machine.id == "epo_tfit" || machine.id == "epo_tfp2" || machine.id == "epo_tp2s" || machine.id == "epo_tp2p" ||
        machine.id == "epo_quiz" || machine.id == "epo_sdb" || machine.id == "epo_rgfj" || machine.id == "epo_ntpj" || machine.id == "epo_sskj" || machine.id == "epo_ssk2" ||
        machine.id == "epo_mj" || machine.id == "epo_mms" || machine.id == "epo_mmsp" || machine.id == "epo_efdx" || machine.id == "epo_ebox" || machine.id == "epo_esdx" || machine.id == "epo_esht" ||
        machine.id == "ban_naru" || machine.id == "ban_bldj" || machine.id == "ban_dbz" || machine.id == "ban_db2j" || machine.id == "evio" || machine.id == "ewalk2tv" || machine.id == "eptvglob" ||
        machine.id == "poemgolf" || machine.id == "marimba" || machine.id == "flufflav" || machine.id == "dbzscout" || machine.id == "dbzonep" ||
        ((machine.id == "scv" || machine.id == "gamecom" || machine.skin == Skin.DIGIBLAST || machine.skin == Skin.COLECO || machine.skin == Skin.ARDUBOY || machine.skin == Skin.GAME_GEAR || machine.skin == Skin.GAME_BOY || machine.skin == Skin.NES || machine.skin == Skin.GENESIS || machine.skin == Skin.MASTER_SYSTEM || machine.id == "jaguar" || machine.id == "atarilynx") && cartFile != null) || machine.id == "kim1"
    private val saveChipSlot get() = if (machine.id == "scv" || machine.id == "gamecom" || machine.id == "kim1") 1 else 0
    private fun saveChipFile() =
        if (machine.id == "scv" || machine.id == "gamecom" || machine.skin == Skin.DIGIBLAST || machine.skin == Skin.COLECO || machine.skin == Skin.ARDUBOY || machine.skin == Skin.GAME_GEAR || machine.skin == Skin.GAME_BOY || machine.skin == Skin.NES || machine.skin == Skin.GENESIS || machine.skin == Skin.MASTER_SYSTEM || machine.id == "jaguar" || machine.id == "atarilynx" || machine.id == "kim1") java.io.File(java.io.File(filesDir, "saves/${machine.cartLibrary}").apply { mkdirs() }, "${cartFile?.nameWithoutExtension ?: "own"}.sav")   // each cartridge has its own
        else java.io.File(liveFile().parentFile, "${machine.id}.sav")

    /** the GP32's own memory, with its settings: one for all its cards */
    private fun gpOwner() = java.io.File(java.io.File(filesDir, "saves/gp32").apply { mkdirs() }, "gp32.eeprom")

    private fun liveFile() = java.io.File(filesDir, "live").apply { mkdirs() }.let { java.io.File(it, "${machine.id}.state") }

    private fun realTime() = getSharedPreferences("settings", MODE_PRIVATE).getBoolean("realtime_${machine.id}", true)

    /** LCD pets: remember the exact state and when we left it. */
    private fun setZodiacClock() {
        val now = System.currentTimeMillis()
        Native.setWallClock(handle, (now + java.util.TimeZone.getDefault().getOffset(now)) / 1000)
    }

    private fun saveLive() {
        if (zod != null && handle != 0L) {
            synchronized(coreLock) {
                setZodiacClock()
                Native.saveState(handle, liveFile().absolutePath)
                Native.mediaSave(handle, 0, zodiacCard().absolutePath)
            }
            return
        }
        if (elk != null && handle != 0L) { keepElk(); return }
        if (home != null && handle != 0L) { keepHome(); return }
        if (palm != null && handle != 0L) { synchronized(coreLock) { Native.mediaSave(handle, 0, "") }; return }
        if (calculator != null && handle != 0L) { synchronized(coreLock) { Native.mediaSave(handle, 8, calculatorMemory().absolutePath) }; return }
        if (beos != null && handle != 0L) { synchronized(coreLock) { Native.mediaSave(handle, 2, "") }; return }
        if (ds != null && handle != 0L) { synchronized(coreLock) { Native.mediaSave(handle, 0, dsSaveFile().absolutePath) }; return }
        if ((nixie != null || machine.id == "cutepet") && handle != 0L) { synchronized(coreLock) { Native.saveState(handle, liveFile().absolutePath) }; return }
        if (hasSaveChip && handle != 0L) { synchronized(coreLock) { Native.mediaSave(handle, saveChipSlot, saveChipFile().absolutePath); if (machine.id == "gp32") Native.mediaSave(handle, 1, gpOwner().absolutePath); if (mascotIn > 0) Native.mediaSave(handle, 1, mascotFile(mascotIn).absolutePath) }; return }
        if ((pet == null && !livePet) || handle == 0L) return
        if (synchronized(coreLock) { Native.saveState(handle, liveFile().absolutePath) }) {
            // time not yet fast-forwarded (app left mid catch-up) still counts next time
            liveSavedAt = System.currentTimeMillis() - (catchUpSeconds * 1000).toLong()
            getSharedPreferences("settings", MODE_PRIVATE).edit().putLong("live_${machine.id}", liveSavedAt).apply()
        }
    }

    // the angel model's vibration sensor: a real shake of the phone pulses K03
    private val shakeListener = object : SensorEventListener {
        private var lastShake = 0L
        override fun onSensorChanged(e: SensorEvent) {
            val g = Math.sqrt((e.values[0] * e.values[0] + e.values[1] * e.values[1] + e.values[2] * e.values[2]).toDouble()) / SensorManager.GRAVITY_EARTH
            val now = SystemClock.uptimeMillis()
            if (g > 1.8 && now - lastShake > 250) {
                lastShake = now
                setTouch(3, EggPetBits.SHAKE)
                pet?.externalMask = keyInputs or EggPetBits.SHAKE
                pet?.postDelayed({ setTouch(3, 0); pet?.externalMask = keyInputs }, 120)
            }
        }
        override fun onAccuracyChanged(s: Sensor?, a: Int) {}
    }

    /** Racket games: a swing of the phone counts as a swing of the racket, soft, medium or hard. */
    private val swingListener = object : SensorEventListener {
        private var peak = 0.0
        private var since = 0L
        private var quietUntil = 0L
        private var left = false
        override fun onSensorChanged(e: SensorEvent) {
            val g = Math.sqrt((e.values[0] * e.values[0] + e.values[1] * e.values[1] + e.values[2] * e.values[2]).toDouble()) / SensorManager.GRAVITY_EARTH
            val now = SystemClock.uptimeMillis()
            if (now < quietUntil) return
            if (since == 0L) { if (g > if (walks) 1.22 else 1.6) { since = now; peak = g } else return }
            peak = maxOf(peak, g)
            // decided 60 ms into the swing, so the hit stays in time with the ball
            if (now - since >= 60) {
                since = 0L; quietUntil = now + if (machine.id == "epo_hamd") 160 else if (walks) 230 else 350
                val n = if (peak > 3.2) 2 else if (peak > 2.2) 1 else 0
                val b = when (machine.id) {
                    "epo_epp", "epo_epps", "epo_epp2", "epo_epp3" -> 1 shl if (n > 0) 16 else 20
                    "epo_golf", "epo_rgfj" -> 1 shl (16 + n)
                    "poemgolf" -> 1 shl (19 + n)
                    "epo_stad" -> 1 shl 16
                    "ewalk2tv" -> 1 shl 17                     // a step
                    "epo_tfit" -> 1 shl (18 + n)
                    "epo_strk", "epo_tenn" -> 1 shl if (n > 0) 16 else 20
                    "epo_sskj", "epo_ssk2" -> 16 shl 24
                    "epo_hamd" -> { left = !left; 1 shl if (left) 16 else 17 }
                    "epo_ebox" -> { left = !left; 1 shl if (left) 16 else 17 }
                    "epo_esdx", "epo_esht" -> 1 shl 23 or (1 shl 20 + n)   // the bat, or a pitch, whichever is held
                    "epo_fish", "epo_efdx" -> 1 shl if (n > 0) 19 else 18
                    else -> 1 shl (16 + 2 * n)
                }
                setTouch(2, b); padTv?.externalMask = keyInputs or stickMask or b
                padTv?.postDelayed({ setTouch(2, 0); padTv?.externalMask = keyInputs or stickMask }, 90)
            }
        }
        override fun onAccuracyChanged(s: Sensor?, a: Int) {}
    }

    /** the golf club dragged on the pad: it hits when it is quickest, harder the quicker, to the side it leans to */
    private var clubPeak = 0f
    private var clubLean = 0f
    private var clubWait = 0
    private fun swingClub(v: HhView) {
        val (dx, dy) = v.takeRoll(0)
        if (clubWait > 0) { if (--clubWait == 26) setTouch(2, 0); return }
        val up = -dy
        if (up > clubPeak) { clubPeak = up; clubLean = dx / up }
        else if (clubPeak > 14f && up < clubPeak * 0.6f) {
            Native.setAnalog(handle, 0, (clubLean * 1.6f).coerceIn(-1f, 1f), ((clubPeak - 14f) / 90f).coerceIn(0f, 1f))
            setTouch(2, 1 shl 18); clubPeak = 0f; clubWait = 30
        } else if (up <= 0f) clubPeak = 0f
    }

    private val racketGame get() = machine.id == "poemgolf" || machine.id == "conyteni" || machine.id == "conyping" || machine.id.startsWith("epo_epp") || machine.id == "epo_ebox" ||
        machine.id == "epo_esdx" || machine.id == "epo_esht" || machine.id == "epo_fish" || machine.id == "epo_efdx" || machine.id == "epo_golf" || machine.id == "epo_hamd" ||
        machine.id == "epo_rgfj" || machine.id == "epo_stad" || machine.id == "epo_strk" || machine.id == "epo_tenn" || machine.id == "epo_tfit" || machine.id == "epo_sskj" || machine.id == "epo_ssk2" || walks
    private val walks get() = machine.id == "ewalk2tv"
    private fun swingOn() = racketGame && getSharedPreferences("settings", MODE_PRIVATE).getBoolean("swing_${machine.id}", false)
    private fun updateSwing() {
        val sm = getSystemService(SENSOR_SERVICE) as SensorManager
        sm.unregisterListener(swingListener)
        if (swingOn()) sm.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)?.let { sm.registerListener(swingListener, it, SensorManager.SENSOR_DELAY_GAME) }
    }

    /** The camera toys' tilt sensor follows the phone's (gravity in g along the screen's axes). */
    private val tiltListener = object : SensorEventListener {
        override fun onSensorChanged(e: SensorEvent) {
            if (handle == 0L) return
            val g = SensorManager.GRAVITY_EARTH
            // the phone's axes turned to match the screen, so "up" is up on the toy however it's held
            val px = e.values[0] / g; val py = e.values[1] / g
            @Suppress("DEPRECATION")
            val rot = windowManager.defaultDisplay.rotation
            val (sx, sy) = when (rot) {
                android.view.Surface.ROTATION_90 -> -py to px
                android.view.Surface.ROTATION_180 -> -px to -py
                android.view.Surface.ROTATION_270 -> py to -px
                else -> px to py
            }
            // the toy's accelerometer: X runs up the toy (+1 held upright), Y across it. Tipped right, both
            // the phone's X and the toy's Y go negative
            Native.setAnalog(handle, 7, sy, sx)
            Native.setAnalog(handle, 6, e.values[2] / g, 0f)
        }
        override fun onAccuracyChanged(s: Sensor?, a: Int) {}
    }

    private fun camToyFlash() = java.io.File(diskDir(), "flash.bin")

    private val CAM_REQUEST = 41

    private fun camAllowed() = checkSelfPermission(android.Manifest.permission.CAMERA) == android.content.pm.PackageManager.PERMISSION_GRANTED

    private fun camFront() = getSharedPreferences("settings", MODE_PRIVATE).getBoolean("camfront_${machine.id}", false)

    /** Point the phone's camera into the toy (asking for the permission the first time). */
    private fun startToyCamera() {
        if (machine.skin != Skin.CAMERA_TOY || handle == 0L || toyCam != null) return
        val prefs = getSharedPreferences("settings", MODE_PRIVATE)
        if (!camAllowed()) {
            // ask once by ourselves; after a "no" the menu has an item to ask again
            if (!prefs.getBoolean("camasked", false)) {
                prefs.edit().putBoolean("camasked", true).apply()
                requestPermissions(arrayOf(android.Manifest.permission.CAMERA), CAM_REQUEST)
            }
            return
        }
        val cam = ToyCamera(this, camFront(), {
            @Suppress("DEPRECATION")
            when (windowManager.defaultDisplay.rotation) { android.view.Surface.ROTATION_90 -> 90; android.view.Surface.ROTATION_180 -> 180; android.view.Surface.ROTATION_270 -> 270; else -> 0 }
        }) { px, w, h ->
            if (handle != 0L) synchronized(coreLock) { if (handle != 0L) Native.cameraFrame(handle, px, w, h) }
        }
        if (cam.start()) toyCam = cam
    }

    private fun stopToyCamera() { toyCam?.stop(); toyCam = null }

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == DS_MIC_REQUEST) {
            if (grantResults.firstOrNull() == android.content.pm.PackageManager.PERMISSION_GRANTED) { if (ds != null) startDsMic() else startSingMic() }
            else if (ds != null) Toast.makeText(this, "Without the microphone, the MIC button still blows into it for you.", Toast.LENGTH_LONG).show()
            return
        }
        if (requestCode == CAM_REQUEST && ds != null) {
            dsCamera(dsCameraWanted)
            return
        }
        if (requestCode == CAM_REQUEST) {
            if (grantResults.firstOrNull() == android.content.pm.PackageManager.PERMISSION_GRANTED) startToyCamera()
            else Toast.makeText(this, "Without the camera the toy's lens shows test bars. You can allow it from the ≡ menu.", Toast.LENGTH_LONG).show()
        }
    }

    override fun onResume() {
        super.onResume()
        if (handle != 0L) start()
        if (machine.skin == Skin.CAMERA_TOY) {
            val sm = getSystemService(SENSOR_SERVICE) as SensorManager
            sm.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)?.let { sm.registerListener(tiltListener, it, SensorManager.SENSOR_DELAY_GAME) }
            if (handle != 0L) synchronized(coreLock) { setZodiacClock() }
            startToyCamera()
        }
        if (walks && handle != 0L) synchronized(coreLock) { setZodiacClock() }
        if (skinRoot != null) updateScreens()
        if (ds != null) startDsMic()
        startSingMic()
        if (racketGame) updateSwing()
        if (machine.badge == "angel" || machine.badge == "umino") {
            val sm = getSystemService(SENSOR_SERVICE) as SensorManager
            sm.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)?.let { sm.registerListener(shakeListener, it, SensorManager.SENSOR_DELAY_GAME) }
        }
    }

    override fun onPause() {
        closeSecondScreen()
        (getSystemService(SENSOR_SERVICE) as SensorManager).unregisterListener(shakeListener)
        (getSystemService(SENSOR_SERVICE) as SensorManager).unregisterListener(swingListener)
        (getSystemService(SENSOR_SERVICE) as SensorManager).unregisterListener(tiltListener)
        stopToyCamera()
        stopDsPeripherals()
        stop()
        saveDisks()
        // what a C64 game saved goes into its disk's file now, in case the app is closed
        if (c64 != null) synchronized(coreLock) { Native.setOption(handle, 9, 1) }
        // and the CD-i's memory into its own
        if (cdi != null) synchronized(coreLock) { if (handle != 0L) Native.mediaSave(handle, 8, "") }
        super.onPause()
    }

    // ---- disks (computers) ----
    private fun diskDir() = java.io.File(filesDir, "disks/${machine.id}").apply { mkdirs() }
    private fun floppyDir() = java.io.File(diskDir(), "floppies").apply { mkdirs() }
    private fun hardDiskExt() = if (machine.skin == Skin.DESKTOP_3B1) "img" else "ngenhd"
    private fun hardDiskFile() = java.io.File(diskDir(), "harddisk.${hardDiskExt()}")

    /** Winchester drive 0 always attached (a new one starts unformatted); the last floppy goes back in. */
    private fun attachDisks() {
        if (machine.skin != Skin.CPM) Native.mediaInsert(handle, 1, hardDiskFile().absolutePath)?.let {
            Toast.makeText(this, "Hard disk: $it", Toast.LENGTH_LONG).show()
        }
        val last = getSharedPreferences("settings", MODE_PRIVATE).getString("floppy_${machine.id}", null)
        val f = last?.let { java.io.File(floppyDir(), it) }
        if (f != null && f.exists()) insertFloppy(f, quiet = true)
        if (machine.skin == Skin.CPM) {
            val lastB = getSharedPreferences("settings", MODE_PRIVATE).getString("floppyB_${machine.id}", null)
            val fb = lastB?.let { java.io.File(floppyDir(), it) }
            if (fb != null && fb.exists()) insertFloppyB(fb, quiet = true)
        }
    }

    private fun insertFloppy(f: java.io.File, quiet: Boolean = false) {
        saveDisks()
        val err = synchronized(coreLock) { Native.mediaInsert(handle, 0, f.absolutePath) }
        if (err != null) {
            Toast.makeText(this, err, Toast.LENGTH_LONG).show()
            if (!quiet && f.parentFile == floppyDir() && f != floppyFile) f.delete()
            return
        }
        floppyFile = f
        workstation?.floppyLabel = f.nameWithoutExtension
        getSharedPreferences("settings", MODE_PRIVATE).edit().putString("floppy_${machine.id}", f.name).apply()
        if (!quiet) Toast.makeText(this, "Inserted ${f.nameWithoutExtension}", Toast.LENGTH_SHORT).show()
    }

    private fun insertFloppyB(f: java.io.File, quiet: Boolean = false) {
        saveDisks()
        val err = synchronized(coreLock) { Native.mediaInsert(handle, 1, f.absolutePath) }
        if (err != null) { Toast.makeText(this, err, Toast.LENGTH_LONG).show(); return }
        floppyFileB = f
        getSharedPreferences("settings", MODE_PRIVATE).edit().putString("floppyB_${machine.id}", f.name).apply()
        if (!quiet) Toast.makeText(this, "${f.nameWithoutExtension} is in drive B", Toast.LENGTH_SHORT).show()
    }

    private fun ejectFloppyB() {
        saveDisks()
        synchronized(coreLock) { Native.mediaEject(handle, 1) }
        floppyFileB = null
        getSharedPreferences("settings", MODE_PRIVATE).edit().remove("floppyB_${machine.id}").apply()
    }

    private fun ejectFloppy() {
        saveDisks()
        synchronized(coreLock) { Native.mediaEject(handle, 0) }
        floppyFile = null
        workstation?.floppyLabel = null
        getSharedPreferences("settings", MODE_PRIVATE).edit().remove("floppy_${machine.id}").apply()
    }

    /** Changed disks are written back (floppies as .imd copies in the app's storage). */
    private fun saveDisks() {
        if (camToy != null && handle != 0L) {
            synchronized(coreLock) { Native.mediaSave(handle, 0, camToyFlash().absolutePath) }
            return
        }
        if (altair != null && handle != 0L) {
            synchronized(coreLock) { for (d in 0 until 2) altairDisk[d]?.let { Native.mediaSave(handle, d, it.absolutePath) } }
            return
        }
        if (adam != null && handle != 0L) {
            adamDisk?.let { f -> synchronized(coreLock) { Native.mediaSave(handle, 0, f.absolutePath) } }
            return
        }
        if (workstation == null || handle == 0L || machine.skin == Skin.BK) return
        synchronized(coreLock) {
            floppyFile?.let { Native.mediaSave(handle, 0, it.absolutePath) }
            if (machine.skin == Skin.CPM) floppyFileB?.let { Native.mediaSave(handle, 1, it.absolutePath) }
            else Native.mediaSave(handle, 1, hardDiskFile().absolutePath)
        }
    }

    // ---- Atari: disks, programs, cartridges, tapes ----
    /** Both Atari models share one library of imported files. */
    private fun atariDir() = java.io.File(filesDir, "atari8").apply { mkdirs() }
    private var atariLoaded: java.io.File? = null
    private var atariDisk2: java.io.File? = null

    private fun loadAtari(f: java.io.File, drive: Int) {
        val err = synchronized(coreLock) { Native.mediaInsert(handle, drive, f.absolutePath) }
        if (err != null) { Toast.makeText(this, err, Toast.LENGTH_LONG).show(); return }
        if (drive == 2) {
            atariLoaded = f
            atari?.mediaLabel = f.nameWithoutExtension
            Toast.makeText(this, "Loading ${f.nameWithoutExtension}", Toast.LENGTH_SHORT).show()
        } else {
            atariDisk2 = f
            Toast.makeText(this, "${f.nameWithoutExtension} in drive ${drive + 1}", Toast.LENGTH_SHORT).show()
        }
    }

    private fun pickAtari(request: Int) {
        val i = android.content.Intent(android.content.Intent.ACTION_OPEN_DOCUMENT).apply {
            addCategory(android.content.Intent.CATEGORY_OPENABLE); type = "*/*"
        }
        startActivityForResult(i, request)
    }

    private fun showAtariMenu() {
        paused = true
        val files = atariDir().listFiles()?.filter { it.isFile }?.sortedBy { it.name.lowercase() } ?: emptyList()
        val items = ArrayList<Pair<String, () -> Unit>>()
        items += "Load a game or program (.atr .xex .car .rom .cas)..." to { pickAtari(PICK_ATARI) }
        for (f in files) items += "Load ${f.nameWithoutExtension}" to { loadAtari(f, 2) }
        items += "Swap the disk in drive 1 (no restart)..." to { pickAtari(PICK_ATARI_D1) }
        if (atariLoaded != null) items += "Remove the cartridge (restarts)" to {
            synchronized(coreLock) { Native.mediaEject(handle, 2) }
            atariLoaded = null; atari?.mediaLabel = null
        }
        items += "Eject drive 1" to { synchronized(coreLock) { Native.mediaEject(handle, 0) } }
        if (files.isNotEmpty()) items += "Delete a file from the list..." to {
            paused = true
            AlertDialog.Builder(this)
                .setTitle("Delete which file?")
                .setItems(files.map { it.name }.toTypedArray()) { _, w -> files[w].delete(); paused = false }
                .setOnCancelListener { paused = false }
                .show()
        }
        AlertDialog.Builder(this)
            .setTitle("Disks & cartridges")
            .setItems(items.map { it.first }.toTypedArray()) { _, which ->
                paused = false
                items[which].second()
            }
            .setOnCancelListener { paused = false }
            .show()
    }

    // ---- PC-98: floppies and hard disks ----
    private val PC98_SPEEDS_9801 = arrayOf<CharSequence>("5 MHz (as sold)", "10 MHz", "20 MHz", "39 MHz")
    private val PC98_SPEEDS_9821 = arrayOf<CharSequence>("i486DX 20 MHz", "i486DX 39 MHz", "Pentium 74 MHz", "Pentium 98 MHz")
    private val PC98_BOARDS_9801 = arrayOf<CharSequence>("PC-9801-26K (FM)", "PC-9801-86 (FM + PCM)", "PC-9801-26K + 86", "None (beeper)")
    private val PC98_BOARDS_9821 = arrayOf<CharSequence>("PC-9801-86 (FM + PCM)", "PC-9801-26K (FM)", "PC-9801-26K + 86", "None (beeper)")
    private val PC98_FLOPPY = setOf("d88", "88d", "d98", "98d", "fdi", "hdm", "xdf", "dup", "2hd", "tfd", "nfd", "fdd", "hd4", "hd5", "hd9", "h1", "h2", "h4", "h5", "h9")
    private val PC98_HDD = setOf("hdi", "nhd", "thd", "vhd", "hdd", "hdn")
    private val PICK_PC98_D1 = 67
    private val PICK_PC98_D2 = 68
    private val PICK_PC98_HDD = 69
    private fun pc98Dir() = java.io.File(filesDir, "pc98").apply { mkdirs() }
    private fun pc98Pref(d: Int) = "pc98_disk${d}_${machine.id}"

    private fun showPc98Menu() {
        paused = true
        val prefs = getSharedPreferences("settings", MODE_PRIVATE)
        val files = pc98Dir().listFiles()?.filter { it.isFile }?.sortedBy { it.name.lowercase() } ?: emptyList()
        val floppies = files.filter { it.extension.lowercase() in PC98_FLOPPY }
        val hdds = files.filter { it.extension.lowercase() in PC98_HDD }
        val hddNow = prefs.getString(pc98Pref(2), null)
        val items = ArrayList<Pair<String, () -> Unit>>()
        items += "Load a floppy into drive 1 and restart (.d88 .fdi .hdm .fdd .nfd .zip)..." to { pickAtari(PICK_PC98_D1) }
        for (f in floppies) items += "Boot ${f.nameWithoutExtension}" to { loadPc98(f, 0, restart = true) }
        items += "Put a floppy in drive 2..." to { pickAtari(PICK_PC98_D2) }
        if (floppies.isNotEmpty()) items += "Swap: put a listed floppy in drive 1 or 2..." to {
            paused = true
            AlertDialog.Builder(this)
                .setTitle("Which floppy?")
                .setItems(floppies.map { it.nameWithoutExtension }.toTypedArray()) { _, w ->
                    AlertDialog.Builder(this)
                        .setTitle(floppies[w].nameWithoutExtension)
                        .setItems(arrayOf("Drive 1", "Drive 2")) { _, d -> paused = false; loadPc98(floppies[w], d, restart = false) }
                        .setOnCancelListener { paused = false }
                        .show()
                }
                .setOnCancelListener { paused = false }
                .show()
        }
        items += "Eject drive 1" to { ejectPc98(0) }
        items += "Eject drive 2" to { ejectPc98(1) }
        items += (if (hddNow != null) "Hard disk: ${hddNow.substringBeforeLast('.')} (tap to change)..." else "Hard disk: none (tap to add)...") to {
            paused = true
            val opts = ArrayList<Pair<String, () -> Unit>>()
            for (h in hdds) opts += "Use ${h.name} (restarts)" to { loadPc98(h, 2, restart = true) }
            opts += "Load a hard disk image (.hdi .nhd .thd)..." to { pickAtari(PICK_PC98_HDD) }
            opts += "Make a blank 40 MB hard disk (restarts)" to { newPc98Hdd() }
            if (hddNow != null) opts += "Remove the hard disk (restarts)" to { ejectPc98(2) }
            AlertDialog.Builder(this)
                .setTitle("Hard disk")
                .setItems(opts.map { it.first }.toTypedArray()) { _, w -> paused = false; opts[w].second() }
                .setOnCancelListener { paused = false }
                .show()
        }
        if (files.isNotEmpty()) items += "Delete a file from the list..." to {
            paused = true
            AlertDialog.Builder(this)
                .setTitle("Delete which file?")
                .setItems(files.map { it.name }.toTypedArray()) { _, w ->
                    for (d in 0..2) if (prefs.getString(pc98Pref(d), null) == files[w].name) ejectPc98(d)
                    files[w].delete(); paused = false
                }
                .setOnCancelListener { paused = false }
                .show()
        }
        AlertDialog.Builder(this)
            .setTitle("Disks")
            .setItems(items.map { it.first }.toTypedArray()) { _, which -> paused = false; items[which].second() }
            .setOnCancelListener { paused = false }
            .show()
    }

    /** drive 0 / 1 floppy, 2 hard disk (always restarts) */
    private fun loadPc98(f: java.io.File, drive: Int, restart: Boolean) {
        val err = synchronized(coreLock) {
            val e = Native.mediaInsert(handle, drive, f.absolutePath)
            if (e == null && restart && drive < 2) Native.reset(handle)
            e
        }
        if (err != null) { Toast.makeText(this, err, Toast.LENGTH_LONG).show(); return }
        getSharedPreferences("settings", MODE_PRIVATE).edit().putString(pc98Pref(drive), f.name).apply()
        if (drive == 0) pc98?.diskLabel = f.nameWithoutExtension
        Toast.makeText(this, if (drive == 2) "Hard disk: ${f.nameWithoutExtension}" else "${f.nameWithoutExtension} in drive ${drive + 1}", Toast.LENGTH_SHORT).show()
    }

    private fun ejectPc98(drive: Int) {
        synchronized(coreLock) { Native.mediaEject(handle, drive) }
        getSharedPreferences("settings", MODE_PRIVATE).edit().remove(pc98Pref(drive)).apply()
        if (drive == 0) pc98?.diskLabel = null
    }

    private fun newPc98Hdd() {
        var n = 1
        while (java.io.File(pc98Dir(), "harddisk$n.hdi").exists()) n++
        val f = java.io.File(pc98Dir(), "harddisk$n.hdi")
        val err = synchronized(coreLock) { Native.mediaInsert(handle, 4, f.absolutePath) }
        if (err != null) { Toast.makeText(this, err, Toast.LENGTH_LONG).show(); return }
        loadPc98(f, 2, restart = true)
        Toast.makeText(this, "${f.name}: a blank hard disk. Boot an MS-DOS floppy and FORMAT it.", Toast.LENGTH_LONG).show()
    }

    /** A picked file goes into the list; a .zip gives up every disk image inside it (the first is used) */
    private fun importPc98(uri: android.net.Uri, request: Int) {
        var name = "disk"
        contentResolver.query(uri, arrayOf(android.provider.OpenableColumns.DISPLAY_NAME), null, null, null)?.use {
            if (it.moveToFirst()) name = it.getString(0) ?: name
        }
        fun safe(n: String) = n.substringAfterLast('/').replace(Regex("[^A-Za-z0-9._ ()\\[\\],-]"), "_").ifEmpty { "disk" }
        val want = if (request == PICK_PC98_HDD) PC98_HDD else PC98_FLOPPY
        val got = ArrayList<java.io.File>()
        runCatching {
            if (name.lowercase().endsWith(".zip")) {
                contentResolver.openInputStream(uri)?.use { ins ->
                    java.util.zip.ZipInputStream(ins).use { z ->
                        while (true) {
                            val e = z.nextEntry ?: break
                            if (e.isDirectory || e.name.substringAfterLast('.').lowercase() !in want) continue
                            val dest = java.io.File(pc98Dir(), safe(e.name))
                            dest.outputStream().use { z.copyTo(it) }
                            got += dest
                        }
                    }
                }
            } else {
                val dest = java.io.File(pc98Dir(), safe(name))
                contentResolver.openInputStream(uri)?.use { i -> dest.outputStream().use { i.copyTo(it) } }
                got += dest
            }
        }
        val first = got.minByOrNull { it.name.lowercase() }
        if (first == null) { Toast.makeText(this, "No PC-98 disk image in $name", Toast.LENGTH_LONG).show(); return }
        if (got.size > 1) Toast.makeText(this, "${got.size} disks added to the list", Toast.LENGTH_SHORT).show()
        when (request) {
            PICK_PC98_D1 -> loadPc98(first, 0, restart = true)
            PICK_PC98_D2 -> loadPc98(first, 1, restart = false)
            else -> loadPc98(first, 2, restart = true)
        }
    }

    // ---- FM TOWNS: CDs, floppies, hard disk ----
    private val PICK_TOWNS = 76
    private val townsDisks by lazy { TownsDisks(this) }
    /** drive 0 / 1 floppy, 2 hard disk, 3 CD */
    private fun townsKind(drive: Int) = when (drive) { 2 -> TownsDisks.Kind.HARD_DISK; 3 -> TownsDisks.Kind.CD; else -> TownsDisks.Kind.FLOPPY }
    private val TOWNS_SPEEDS = arrayOf<CharSequence>("16 MHz (the 1989 models)", "25 MHz", "33 MHz", "50 MHz", "66 MHz")
    private val TOWNS_RAM = arrayOf<CharSequence>("2 MB", "4 MB", "6 MB", "10 MB", "16 MB")
    private val TOWNS_MODELS = arrayOf<CharSequence>("Any (best for most games)", "FM TOWNS 1F / 2F (386DX)", "FM TOWNS II MX (486DX2)")
    private val TOWNS_BOOT = arrayOf<CharSequence>("The machine's own choice", "CD", "Floppy", "Hard disk")
    private val TOWNS_PADS = arrayOf<CharSequence>("Two buttons (as sold)", "Six buttons (for games that use one)")

    private fun showTownsDisks() {
        paused = true
        val prefs = getSharedPreferences("settings", MODE_PRIVATE)
        fun inDrive(d: Int) = townsDisks.find(townsKind(d), prefs.getString("fmtowns_disk$d", null))
        val items = ArrayList<Pair<String, () -> Unit>>()
        items += "Add CDs or disks (.chd .cue .iso .d77 .zip ...)..." to { pickTowns() }
        val cds = townsDisks.list(TownsDisks.Kind.CD)
        for (f in cds) items += "Start ${townsDisks.label(f)}" to { putTowns(f, 3, start = true) }
        if (cds.size > 1) items += "Change the CD without restarting..." to { chooseTowns("Which CD?", cds) { putTowns(it, 3, start = false) } }
        inDrive(3)?.let { items += "Take out the CD" to { takeTowns(3) } }
        for (d in 0..1) {
            val now = inDrive(d)
            items += "Floppy drive ${d + 1}: ${now?.let { townsDisks.label(it) } ?: "empty"}..." to { showTownsFloppy(d) }
        }
        val hd = inDrive(2)
        items += "Hard disk: ${hd?.let { townsDisks.label(it) } ?: "none"}..." to {
            val hds = townsDisks.list(TownsDisks.Kind.HARD_DISK)
            val opts = ArrayList<Pair<String, () -> Unit>>()
            for (f in hds) opts += "Use ${townsDisks.label(f)} (restarts)" to { putTowns(f, 2, start = true) }
            if (hd != null) opts += "Remove the hard disk (restarts)" to { takeTowns(2) }
            if (hds.isEmpty()) Toast.makeText(this, "Add a hard disk image (.h0 .hd0 .hdd) first", Toast.LENGTH_LONG).show()
            else townsMenu("Hard disk", opts)
        }
        val all = TownsDisks.Kind.values().flatMap { townsDisks.list(it) }
        if (all.isNotEmpty()) items += "Delete a disk from the app..." to {
            chooseTowns("Delete which?", all) { f ->
                paused = true
                AlertDialog.Builder(this)
                    .setTitle("Delete ${townsDisks.label(f)}?")
                    .setMessage("Its copy in PocketPlug goes, with any saved games on it. The file you added it from stays.")
                    .setPositiveButton("Delete") { _, _ ->
                        for (d in 0..3) if (inDrive(d) == f) takeTowns(d)
                        townsDisks.delete(f)
                        paused = false
                    }
                    .setNegativeButton("Keep") { _, _ -> paused = false }
                    .setOnCancelListener { paused = false }
                    .show()
            }
        }
        townsMenu("Disks", items)
    }

    private fun showTownsFloppy(d: Int) {
        val prefs = getSharedPreferences("settings", MODE_PRIVATE)
        val items = ArrayList<Pair<String, () -> Unit>>()
        val list = townsDisks.list(TownsDisks.Kind.FLOPPY)
        for (f in list) items += "Put in ${townsDisks.label(f)}" to { putTowns(f, d, start = false) }
        if (d == 0) for (f in list) items += "Start from ${townsDisks.label(f)}" to { putTowns(f, 0, start = true) }
        if (townsDisks.find(TownsDisks.Kind.FLOPPY, prefs.getString("fmtowns_disk$d", null)) != null) items += "Eject" to { takeTowns(d) }
        items += "Make a blank formatted disk (for saved games)" to { putTowns(townsDisks.newFloppy(), d, start = false) }
        townsMenu("Floppy drive ${d + 1}", items)
    }

    private fun townsMenu(title: String, items: List<Pair<String, () -> Unit>>) {
        paused = true
        AlertDialog.Builder(this)
            .setTitle(title)
            .setItems(items.map { it.first }.toTypedArray()) { _, w -> paused = false; items[w].second() }
            .setOnCancelListener { paused = false }
            .show()
    }

    private fun chooseTowns(title: String, files: List<java.io.File>, then: (java.io.File) -> Unit) =
        townsMenu(title, files.map { f -> townsDisks.label(f) to { then(f) } })

    private fun putTowns(f: java.io.File, drive: Int, start: Boolean) {
        val img = townsDisks.image(f)
        if (img == null) { Toast.makeText(this, "There's no disc image in ${f.name}", Toast.LENGTH_LONG).show(); return }
        val prefs = getSharedPreferences("settings", MODE_PRIVATE)
        // a floppy can only be in one drive
        if (drive < 2 && prefs.getString("fmtowns_disk${1 - drive}", null) == f.name) takeTowns(1 - drive)
        val err = synchronized(coreLock) {
            val e = Native.mediaInsert(handle, drive, img.absolutePath)
            if (e == null && start && drive != 2) Native.reset(handle)
            e
        }
        if (err != null) { Toast.makeText(this, err, Toast.LENGTH_LONG).show(); return }
        prefs.edit().putString("fmtowns_disk$drive", f.name).apply()
        if (drive == 3) towns?.discLabel = townsDisks.label(f)
        val where = when (drive) { 2 -> "Hard disk: "; 3 -> "CD: "; else -> "Drive ${drive + 1}: " }
        Toast.makeText(this, where + townsDisks.label(f), Toast.LENGTH_SHORT).show()
    }

    private fun takeTowns(drive: Int) {
        synchronized(coreLock) { Native.mediaEject(handle, drive) }
        getSharedPreferences("settings", MODE_PRIVATE).edit().remove("fmtowns_disk$drive").apply()
        if (drive == 3) towns?.discLabel = null
    }

    private fun pickTowns() {
        paused = true
        val i = android.content.Intent(android.content.Intent.ACTION_OPEN_DOCUMENT).apply {
            addCategory(android.content.Intent.CATEGORY_OPENABLE); type = "*/*"
            putExtra(android.content.Intent.EXTRA_ALLOW_MULTIPLE, true)
        }
        startActivityForResult(i, PICK_TOWNS)
    }

    private fun addTowns(uris: List<android.net.Uri>) {
        paused = true
        val dlg = AlertDialog.Builder(this).setTitle("Adding...").setMessage("Copying").setCancelable(false).show()
        fun nameOf(u: android.net.Uri): String = contentResolver.query(u, arrayOf(android.provider.OpenableColumns.DISPLAY_NAME), null, null, null)?.use {
            if (it.moveToFirst()) it.getString(0) else null
        } ?: "disk"
        Thread {
            val res = runCatching { townsDisks.add(uris, ::nameOf) { mb -> runOnUiThread { dlg.setMessage("Copying: $mb MB") } } }
            runOnUiThread {
                if (isFinishing || isDestroyed) return@runOnUiThread
                dlg.dismiss()
                paused = false
                val got = res.getOrNull()
                if (got == null) Toast.makeText(this, "Couldn't add that: ${res.exceptionOrNull()?.message}", Toast.LENGTH_LONG).show()
                else if (got.isEmpty()) Toast.makeText(this, "No CD or disk image in there. CDs: .chd, .iso, or a .zip of the .cue and .bin; floppies: .d77, .d88, .hdm", Toast.LENGTH_LONG).show()
                else if (got.size == 1 && got[0].kind == TownsDisks.Kind.CD) putTowns(got[0].file, 3, start = true)
                else { Toast.makeText(this, "${got.size} added", Toast.LENGTH_SHORT).show(); showTownsDisks() }
            }
        }.start()
    }

    /** a one-of-several setting: [id] is the core's option; [restarts] = it counts from the next start */
    private fun townsChoice(title: String, names: Array<CharSequence>, key: String, def: Int, id: Int, restarts: Boolean) {
        val prefs = getSharedPreferences("settings", MODE_PRIVATE)
        paused = true
        AlertDialog.Builder(this)
            .setTitle(title)
            .setSingleChoiceItems(names, prefs.getInt(key, def)) { d, w ->
                prefs.edit().putInt(key, w).apply()
                synchronized(coreLock) { Native.setOption(handle, id, w); if (restarts) Native.reset(handle) }
                if (id == 1) towns?.sixButtons = w == 1
                d.dismiss(); paused = false
            }
            .setOnCancelListener { paused = false }
            .show()
    }

    // ---- the CP/M computer: every game is a folder, which is its drive A ----
    private val PICK_CPM = 89
    private val CPM_SPEEDS = arrayOf<CharSequence>("4 MHz (as it was)", "10 MHz", "40 MHz", "as fast as it goes")
    private val CPM_CLOCK = intArrayOf(40, 100, 400, 1500)
    private val cpmGames by lazy { CpmGames(GameLibrary.diskDir(this, "cpm")) }
    private var cpmGame: CpmGames.Game? = null

    private fun playCpm(g: CpmGames.Game) {
        val start = prefs.getString("cpm_start_${g.title}", null) ?: CpmGames.start(g)
        val err = synchronized(coreLock) { Native.mediaInsert(handle, 0, g.folder.absolutePath) }
        if (err != null) { Toast.makeText(this, err, Toast.LENGTH_LONG).show(); return }
        cpmGame = g
        prefs.edit().putString("cpm_game", g.title).apply()
        val b = prefs.getString("cpm_b_${g.title}", null)?.let { t -> cpmGames.list().firstOrNull { it.title == t } }
        synchronized(coreLock) { if (b != null) Native.mediaInsert(handle, 1, b.folder.absolutePath) else Native.mediaEject(handle, 1) }
        cpmPc?.label = g.title; cpmPc?.labelB = b?.title
        cpmPc?.ways = prefs.getInt("cpm_ways_${g.title}", if (g.title.contains("rogue", true)) 1 else 0).coerceIn(0, CpmView.WAYS.size - 1)
        if (start != null) runCpm(start) else if (g.programs.isNotEmpty()) chooseCpm(g) else runCpm("DIR")
    }
    private fun runCpm(line: String) { synchronized(coreLock) { Native.mediaInsert(handle, 9, line) } }

    /** which of its programs starts a game, or any command line */
    private fun chooseCpm(g: CpmGames.Game) {
        fun keep(line: String) { prefs.edit().putString("cpm_start_${g.title}", line).apply(); runCpm(line) }
        townsMenu("What starts ${g.title}?", g.programs.map { p -> p to { keep(p) } } + ("Something else..." to {
            paused = true
            val e = android.widget.EditText(this).apply { setSingleLine(); setText(prefs.getString("cpm_start_${g.title}", "")); hint = "as typed after A>" }
            AlertDialog.Builder(this).setTitle("Command").setView(e)
                .setPositiveButton("Start") { _, _ -> paused = false; if (e.text.isNotBlank()) keep(e.text.toString().trim()) }
                .setNegativeButton("Cancel") { _, _ -> paused = false }.setOnCancelListener { paused = false }.show()
        }))
    }

    private fun showCpmGames() {
        val games = cpmGames.list()
        val items = ArrayList<Pair<String, () -> Unit>>()
        items += "Add a game (.com with its files, .zip, .lbr)..." to { pickCpm() }
        for (g in games) items += "Play ${g.title}" to { playCpm(g) }
        cpmGame?.let { g ->
            items += "Drive B: ${cpmPc?.labelB ?: "empty"}..." to {
                townsMenu("In drive B", listOf("Nothing" to { prefs.edit().remove("cpm_b_${g.title}").apply(); synchronized(coreLock) { Native.mediaEject(handle, 1) }; cpmPc?.labelB = null }) +
                    games.filter { it.title != g.title }.map { o -> o.title to { prefs.edit().putString("cpm_b_${g.title}", o.title).apply(); synchronized(coreLock) { Native.mediaInsert(handle, 1, o.folder.absolutePath) }; cpmPc?.labelB = o.title } })
            }
        }
        if (games.isNotEmpty()) items += "Delete a game from the app..." to {
            townsMenu("Delete which?", games.map { g -> g.title to {
                paused = true
                AlertDialog.Builder(this).setTitle("Delete ${g.title}?")
                    .setMessage("Its copy in PocketPlug goes, with any games saved on its disk. The file you added it from stays.")
                    .setPositiveButton("Delete") { _, _ -> if (cpmGame?.title == g.title) { cpmGame = null; cpmPc?.label = null; prefs.edit().remove("cpm_game").apply(); synchronized(coreLock) { Native.mediaEject(handle, 0); Native.reset(handle) } }; g.folder.deleteRecursively(); paused = false }
                    .setNegativeButton("Keep") { _, _ -> paused = false }.setOnCancelListener { paused = false }.show()
            } })
        }
        townsMenu("Games", items)
    }

    private fun pickCpm() {
        paused = true
        startActivityForResult(android.content.Intent(android.content.Intent.ACTION_OPEN_DOCUMENT).apply {
            addCategory(android.content.Intent.CATEGORY_OPENABLE); type = "*/*"; putExtra(android.content.Intent.EXTRA_ALLOW_MULTIPLE, true)
        }, PICK_CPM)
    }

    private fun addCpm(uris: List<android.net.Uri>) {
        paused = true
        val dlg = AlertDialog.Builder(this).setTitle("Adding...").setMessage("Copying").setCancelable(false).show()
        Thread {
            val res = runCatching {
                val open = uris.mapNotNull { u -> contentResolver.openInputStream(u)?.let { nameOfUri(u) to it } }
                try { cpmGames.add(open, cpmGame) } finally { open.forEach { runCatching { it.second.close() } } }
            }
            runOnUiThread {
                if (isFinishing || isDestroyed) return@runOnUiThread
                dlg.dismiss(); paused = false
                val games = res.getOrNull()
                if (games == null) Toast.makeText(this, "Couldn't add that: ${res.exceptionOrNull()?.message}", Toast.LENGTH_LONG).show()
                else if (games.isEmpty()) Toast.makeText(this, "No CP/M program in there. It needs a .COM file; disk images go into the Altair, Big Board or Xerox 820.", Toast.LENGTH_LONG).show()
                else if (games.size == 1) playCpm(games[0])
                else { Toast.makeText(this, "${games.size} games added", Toast.LENGTH_SHORT).show(); showCpmGames() }
            }
        }.start()
    }

    // ---- the MSX computers: cartridges, disks and tapes in one list ----
    private val PICK_MSX = 92
    private val msxGames by lazy { C64Games.msx(GameLibrary.diskDir(this, "msx")) }
    private var msxGame: C64Games.Game? = null
    private var msxDisk: java.io.File? = null
    private val nesPortKey: () -> String = { "nes_port_" + (cartFile?.nameWithoutExtension ?: "") }

    private fun playMsx(g: C64Games.Game?) {
        if (g != null && machine.id == "hb75p" && C64Games.ext(g.files[0].name) == "dsk") { Toast.makeText(this, "This MSX has no disk drive: disks play on the Sony HB-F700P and HB-F1XV", Toast.LENGTH_LONG).show(); return }
        val err = synchronized(coreLock) { Native.mediaInsert(handle, 0, g?.files?.get(0)?.absolutePath ?: "") }
        if (err != null) { Toast.makeText(this, err, Toast.LENGTH_LONG).show(); return }
        msxGame = g; msxDisk = g?.files?.get(0)
        prefs.edit().putString("msx_game_${machine.id}", g?.files?.get(0)?.name).apply()
        msx2?.label = g?.title
        msx2?.keys = MsxHomeView.parse(g?.let { prefs.getString("msx_pad_${it.files[0].name}", null) }) ?: MsxHomeView.SETS[0]
        if (g != null) raGameFile(g.files[0]) else if (raOn) synchronized(coreLock) { Native.raUnloadGame(handle) }
    }
    private fun setMsxKeys(k: MsxHomeView.Keys) { msx2?.keys = k; msxGame?.let { prefs.edit().putString("msx_pad_${it.files[0].name}", MsxHomeView.store(k)).apply() } }
    private fun chooseMsxKeys() {
        val now = msx2?.keys ?: return
        townsMenu("What the pad presses", MsxHomeView.SETS.map { k -> (if (k === now) "● " else "") + k.name to { setMsxKeys(k) } } + ("Choose each key..." to { oneMsxKey() }))
    }
    private fun oneMsxKey() {
        val now = msx2?.keys ?: return
        townsMenu("Which part of the pad?", MsxHomeView.PARTS.mapIndexed { i, p -> "$p: ${MsxHomeView.nameOf(now.codes[i])}" to {
            townsMenu("$p presses", MsxHomeView.NAMES.map { (n, code) -> n to { setMsxKeys(MsxHomeView.Keys("My own", now.codes.copyOf().also { it[i] = code })); oneMsxKey() } })
        } } + ("Done" to {}))
    }
    private fun swapMsx(f: java.io.File) {
        val err = synchronized(coreLock) { Native.mediaInsert(handle, 1, f.absolutePath) }
        if (err != null) Toast.makeText(this, err, Toast.LENGTH_LONG).show() else { msxDisk = f; msx2?.label = f.nameWithoutExtension }
    }
    private fun showMsxGames(find: String = "") {
        val games = msxGames.list(); val items = ArrayList<Pair<String, () -> Unit>>()
        if (find.isEmpty()) {
            items += "Add games (.rom .dsk .cas .zip)..." to { pickMsx() }
            msxGame?.let { g -> if (g.files.size > 1 && C64Games.ext(g.files[0].name) == "dsk") for (f in g.files) items += (if (f == msxDisk) "● " else "Put in ") + f.nameWithoutExtension to { swapMsx(f) } }
        }
        if (games.size > 20) items += "Find a game..." to {
            paused = true
            val e = android.widget.EditText(this).apply { setSingleLine(); setText(find) }
            AlertDialog.Builder(this).setTitle("Find").setView(e).setPositiveButton("Find") { _, _ -> paused = false; showMsxGames(e.text.toString().trim()) }
                .setNegativeButton("Cancel") { _, _ -> paused = false }.setOnCancelListener { paused = false }.show()
        }
        for (g in games) if (g.title.contains(find, true)) items += "Play ${g.title}" to { playMsx(g) }
        if (find.isEmpty()) {
            if (msxGame != null) items += "Take everything out (back to BASIC)" to { playMsx(null) }
            if (games.isNotEmpty()) items += "Delete a game from the app..." to {
                townsMenu("Delete which?", games.map { g -> g.title to {
                    paused = true
                    AlertDialog.Builder(this).setTitle("Delete ${g.title}?").setMessage("Its copy in PocketPlug goes. The file you added it from stays.")
                        .setPositiveButton("Delete") { _, _ -> if (msxGame?.files == g.files) playMsx(null); g.files.forEach { it.delete() }; paused = false }
                        .setNegativeButton("Keep") { _, _ -> paused = false }.setOnCancelListener { paused = false }.show()
                } })
            }
        }
        townsMenu(if (find.isEmpty()) "Cartridges, disks and tapes" else "\"$find\"", items)
    }
    private fun pickMsx() {
        paused = true
        startActivityForResult(android.content.Intent(android.content.Intent.ACTION_OPEN_DOCUMENT).apply {
            addCategory(android.content.Intent.CATEGORY_OPENABLE); type = "*/*"; putExtra(android.content.Intent.EXTRA_ALLOW_MULTIPLE, true)
        }, PICK_MSX)
    }
    private fun addMsx(uris: List<android.net.Uri>) {
        paused = true
        val dlg = AlertDialog.Builder(this).setTitle("Adding...").setMessage("Copying").setCancelable(false).show()
        Thread {
            val res = runCatching { uris.flatMap { u -> contentResolver.openInputStream(u)?.use { msxGames.add(nameOfUri(u), it) } ?: emptyList() }.distinct() }
            val files = res.getOrNull()?.toSet()
            val games = files?.let { f -> msxGames.list().filter { g -> g.files.any { it in f } } } ?: emptyList()
            runOnUiThread {
                if (isFinishing || isDestroyed) return@runOnUiThread
                dlg.dismiss(); paused = false
                if (files == null) Toast.makeText(this, "Couldn't add that: ${res.exceptionOrNull()?.message}", Toast.LENGTH_LONG).show()
                else if (games.isEmpty()) Toast.makeText(this, "No MSX games in there. Cartridges: .rom, disks: .dsk, tapes: .cas", Toast.LENGTH_LONG).show()
                else if (games.size == 1) playMsx(games[0])
                else { Toast.makeText(this, "${games.size} games added", Toast.LENGTH_SHORT).show(); showMsxGames() }
            }
        }.start()
    }

    // ---- the Palms: every game has a Palm of its own, which goes on where it was left ----
    private val PICK_PALM = 91
    private val palmGames by lazy { PalmGames(GameLibrary.diskDir(this, "palm")) }
    private var palmGame: PalmGames.Game? = null
    /** the memory of this model's Palm in a game's folder (the core's file) */
    private fun palmMemory(folder: java.io.File) = java.io.File(folder, when (machine.id) { "palmm515" -> ".PalmM515"; "palmiiic" -> ".PalmIIIc"; "palmvx" -> ".PalmVx"; else -> ".PalmIII" })
    private fun palmStart(g: PalmGames.Game) = prefs.getString("palm_start_${g.title}", null)?.takeIf { s -> g.programs.any { it.name == s } } ?: PalmGames.start(g)

    /** null: the Palm with nothing on it */
    private fun playPalm(g: PalmGames.Game?) {
        val folder = g?.folder ?: palmGames.bare
        val fresh = !palmMemory(folder).exists()
        val err = synchronized(coreLock) {
            if (palmLoaded) Native.mediaSave(handle, 0, "")
            Native.mediaInsert(handle, 0, folder.absolutePath)
        }
        palmLoaded = true; palmGame = g
        prefs.edit().putString("palm_game_${machine.id}", g?.title).apply()
        palm?.label = g?.title
        palm?.keys = PalmView.parse(g?.let { prefs.getString("palm_pad_${it.title}", null) }) ?: PalmView.SETS[0]
        if (err != null) Toast.makeText(this, "$err. Games for a newer Palm OS (5) or with big data files may not suit this Palm.", Toast.LENGTH_LONG).show()
        else if (fresh && g != null) startPalm(g)
    }
    private var palmLoaded = false
    private fun startPalm(g: PalmGames.Game) {
        val n = palmStart(g) ?: return
        synchronized(coreLock) { Native.mediaInsert(handle, 9, n) }?.let { Toast.makeText(this, it, Toast.LENGTH_LONG).show() }
    }

    private fun setPalmKeys(k: PalmView.Keys) {
        palm?.keys = k
        palmGame?.let { prefs.edit().putString("palm_pad_${it.title}", PalmView.store(k)).apply() }
    }
    private fun choosePalmKeys() {
        val now = palm?.keys ?: return
        townsMenu("What the pad presses", PalmView.SETS.map { k -> (if (k === now) "● " else "") + k.name + "\nA: ${PalmView.nameOf(k.bits[4])}, B: ${PalmView.nameOf(k.bits[5])}" to { setPalmKeys(k) } } +
            ("Choose each one..." to { onePalmKey() }))
    }
    private fun onePalmKey() {
        val now = palm?.keys ?: return
        townsMenu("Which part of the pad?", PalmView.PARTS.mapIndexed { i, p -> "$p: ${PalmView.nameOf(now.bits[i])}" to {
            townsMenu("$p presses", PalmView.NAMES.map { (n, b) -> n to { setPalmKeys(PalmView.Keys("My own", now.bits.copyOf().also { it[i] = b })); onePalmKey() } })
        } } + ("Done" to {}))
    }

    private fun showPalmGames() {
        val games = palmGames.list()
        val items = ArrayList<Pair<String, () -> Unit>>()
        items += "Add games (.prc with its .pdb files, .zip, a disc's .bin or .iso)..." to { pickPalm() }
        for (g in games) items += (if (g.title == palmGame?.title) "● ${g.title}" else "Play ${g.title}") to { if (g.title != palmGame?.title) playPalm(g) else startPalm(g) }
        items += (if (palmGame == null) "● The Palm on its own" else "The Palm on its own (no game)") to { if (palmGame != null) playPalm(null) }
        if (games.isNotEmpty()) items += "Delete a game from the app..." to {
            townsMenu("Delete which?", games.map { g -> g.title to {
                paused = true
                AlertDialog.Builder(this).setTitle("Delete ${g.title}?").setMessage("Its copy in PocketPlug goes, with its saved games and scores on all four Palms. The file you added it from stays.")
                    .setPositiveButton("Delete") { _, _ -> if (palmGame?.title == g.title) playPalm(null); g.folder.deleteRecursively(); paused = false }
                    .setNegativeButton("Keep") { _, _ -> paused = false }.setOnCancelListener { paused = false }.show()
            } })
        }
        townsMenu("Games", items)
    }

    /** keys typed into the Palm, for those who'd rather not write in its area */
    private fun typePalm() {
        paused = true
        val e = android.widget.EditText(this).apply { setSingleLine() }
        AlertDialog.Builder(this).setTitle("Type into the Palm").setView(e)
            .setPositiveButton("Type") { _, _ -> paused = false; for (ch in e.text) if (ch.code in 32..255) keyQueue.add(ch.code or 0x100) }
            .setNeutralButton("Return key") { _, _ -> paused = false; keyQueue.add(10 or 0x100) }
            .setNegativeButton("Cancel") { _, _ -> paused = false }.setOnCancelListener { paused = false }.show()
    }

    private fun pickPalm() {
        paused = true
        startActivityForResult(android.content.Intent(android.content.Intent.ACTION_OPEN_DOCUMENT).apply {
            addCategory(android.content.Intent.CATEGORY_OPENABLE); type = "*/*"; putExtra(android.content.Intent.EXTRA_ALLOW_MULTIPLE, true)
        }, PICK_PALM)
    }
    private fun addPalm(uris: List<android.net.Uri>) {
        paused = true
        val dlg = AlertDialog.Builder(this).setTitle("Adding...").setMessage("Copying").setCancelable(false).show()
        val before = palmGame; val had = before?.files?.map { it.name }.orEmpty()
        Thread {
            val res = runCatching {
                val open = uris.mapNotNull { u -> contentResolver.openInputStream(u)?.let { nameOfUri(u) to it } }
                try { palmGames.add(open, before) } finally { open.forEach { runCatching { it.second.close() } } }
            }
            runOnUiThread {
                if (isFinishing || isDestroyed) return@runOnUiThread
                dlg.dismiss(); paused = false
                val games = res.getOrNull()
                if (games == null) Toast.makeText(this, "Couldn't add that: ${res.exceptionOrNull()?.message}", Toast.LENGTH_LONG).show()
                else if (games.isEmpty()) Toast.makeText(this, "No Palm program in there. It needs a .prc file" + (if (before == null) "" else ", or a .pdb for the game that's running"), Toast.LENGTH_LONG).show()
                else if (games.size == 1 && games[0].title == before?.title) {
                    // more files for the Palm that's running
                    var bad: String? = null
                    for (f in games[0].files) if (f.name !in had) synchronized(coreLock) { Native.mediaInsert(handle, 1, f.absolutePath) }?.let { bad = it }
                    Toast.makeText(this, bad ?: "Added to ${games[0].title}", Toast.LENGTH_LONG).show()
                }
                else if (games.size == 1) playPalm(games[0])
                else { Toast.makeText(this, "${games.size} games added", Toast.LENGTH_SHORT).show(); showPalmGames() }
            }
        }.start()
    }

    // ---- Hewlett-Packard's calculators: what's in their memory stays, as in the real ones ----
    private val PICK_CALC = 96
    private val calculatorDir by lazy { GameLibrary.diskDir(this, GameLibrary.libraryOf(machine) ?: "hp48") }
    private fun calculatorMemory() = java.io.File(java.io.File(filesDir, "saves/${machine.id}").apply { mkdirs() }, "memory.bin")
    private fun startCalculator() = synchronized(coreLock) {
        Native.setOption(handle, 8, prefs.getInt("calc_card_${machine.id}", 0))
        if (calculatorMemory().exists()) Native.mediaInsert(handle, 8, calculatorMemory().absolutePath)
        Native.setOption(handle, 8, prefs.getInt("calc_card_${machine.id}", 0))
        // its clock goes by the phone's
        val t = System.currentTimeMillis(); Native.setOption(handle, 7, ((t + java.util.TimeZone.getDefault().getOffset(t)) / 1000).toInt())
    }
    private fun showCalculatorFiles() {
        val files = CalculatorFiles.list(calculatorDir); val items = ArrayList<Pair<String, () -> Unit>>()
        items += "Add programs (files that begin with ${if (machine.id == "hp49g") "HPHP49" else "HPHP48"}, .zip)..." to {
            paused = true
            startActivityForResult(android.content.Intent(android.content.Intent.ACTION_OPEN_DOCUMENT).apply {
                addCategory(android.content.Intent.CATEGORY_OPENABLE); type = "*/*"; putExtra(android.content.Intent.EXTRA_ALLOW_MULTIPLE, true)
            }, PICK_CALC)
        }
        for (f in files) items += "Put ${f.name} on the calculator" to { putOnCalculator(f) }
        if (files.isNotEmpty()) items += "Delete a file from the app..." to {
            townsMenu("Delete which?", files.map { f -> f.name to {
                paused = true
                AlertDialog.Builder(this).setTitle("Delete ${f.name}?").setMessage("Its copy in PocketPlug goes. What's already on the calculator stays there.")
                    .setPositiveButton("Delete") { _, _ -> f.delete(); paused = false }
                    .setNegativeButton("Keep") { _, _ -> paused = false }.setOnCancelListener { paused = false }.show()
            } })
        }
        townsMenu("Programs and games", items)
    }
    private fun putOnCalculator(f: java.io.File) {
        val err = synchronized(coreLock) { Native.mediaInsert(handle, 0, f.absolutePath) }
        if (err != null) { Toast.makeText(this, err, Toast.LENGTH_LONG).show(); return }
        val d = f.inputStream().use { s -> ByteArray(13).also { s.read(it) } }
        val library = d[8].toInt() == 0x40 && d[9].toInt() == 0x2b.toByte().toInt() && d[10].toInt() and 15 == 0
        Toast.makeText(this, if (!library) "It's stored under VAR: its name is over the first menu key. Press that to start it." else when (machine.id) {
            "hp48sx" -> "A library: when the calculator is back, press the orange shift and LIBRARY (the up key) to find it."
            "hp48gx" -> "A library: when the calculator is back, press the purple shift and LIBRARY (the 2) to find it."
            else -> "A library: when the calculator is back, press the red shift and LIB (the 2) to find it." }, Toast.LENGTH_LONG).show()
    }
    private fun addCalculatorFiles(uris: List<android.net.Uri>) {
        val open = uris.mapNotNull { u -> runCatching { contentResolver.openInputStream(u) }.getOrNull()?.let { nameOfUri(u) to it } }
        val res = runCatching { CalculatorFiles.add(calculatorDir, open, machine.id == "hp49g") }; open.forEach { runCatching { it.second.close() } }
        paused = false
        val (added, asText) = res.getOrNull() ?: run { Toast.makeText(this, "Couldn't add that: ${res.exceptionOrNull()?.message}", Toast.LENGTH_LONG).show(); return }
        if (added.isEmpty()) Toast.makeText(this, if (asText > 0) "Those are programs as text. PocketPlug takes them in the calculator's own form, which begins with HPHP48 or HPHP49." else "No program for this calculator in there.", Toast.LENGTH_LONG).show()
        else if (added.size == 1) putOnCalculator(added[0]) else { Toast.makeText(this, "${added.size} files added", Toast.LENGTH_SHORT).show(); showCalculatorFiles() }
    }

    // ---- Acorn Electron ----
    private val PICK_ELK = 90
    private val elkGames by lazy { C64Games.electron(GameLibrary.diskDir(this, "electron")) }
    private var elkGame: C64Games.Game? = null
    private var elkFile: java.io.File? = null
    private var elkSaves = false
    /** a tape game's own tape for saving */
    private fun elkTape(g: C64Games.Game) = java.io.File(elkGames.dir, ".${g.files[0].name}.saves")

    /** what was saved to tape or disc goes into the app's files */
    private fun keepElk() {
        val g = elkGame ?: return
        synchronized(coreLock) {
            if (g.isTape) Native.mediaSave(handle, 1, elkTape(g).absolutePath) else elkFile?.let { Native.mediaSave(handle, 0, it.absolutePath) }
        }
    }

    private fun playElk(g: C64Games.Game) {
        keepElk()
        val err = synchronized(coreLock) {
            Native.mediaInsert(handle, 1, if (g.isTape && elkTape(g).exists()) elkTape(g).absolutePath else "")
            Native.mediaInsert(handle, 0, g.files[0].absolutePath)
        }
        if (err != null) { Toast.makeText(this, err, Toast.LENGTH_LONG).show(); elkGame = null; return }
        elkGame = g; elkFile = g.files[0]; elkSaves = false
        prefs.edit().putString("elk_game", g.files[0].name).apply()
        elk?.let { v ->
            v.isDisc = !g.isTape; v.label = g.title
            v.keys = AcornElectronView.parse(prefs.getString("elk_pad_${g.files[0].name}", null)) ?: AcornElectronView.SETS[if (C64Games.plain(g.title).startsWith("chuckieegg")) 1 else 0]
        }
    }
    private fun swapElk(f: java.io.File) {
        keepElk()
        val err = synchronized(coreLock) { Native.mediaInsert(handle, 2, f.absolutePath) }
        if (err != null) { Toast.makeText(this, err, Toast.LENGTH_LONG).show(); return }
        elkFile = f; elkSaves = false; elk?.label = f.nameWithoutExtension
    }

    private fun setElkKeys(k: AcornElectronView.Keys) {
        elk?.keys = k
        elkGame?.let { prefs.edit().putString("elk_pad_${it.files[0].name}", AcornElectronView.store(k)).apply() }
        val s = k.codes.map { AcornElectronView.nameOf(it) }
        Toast.makeText(this, "Up ${s[0]}, down ${s[1]}, left ${s[2]}, right ${s[3]}, buttons ${s[4]} and ${s[5]}", Toast.LENGTH_LONG).show()
    }
    private fun chooseElkKeys() {
        val now = elk?.keys ?: return
        townsMenu("What the pad presses", AcornElectronView.SETS.map { k -> (if (k === now) "● " else "") + k.name + "  (" + k.codes.drop(4).joinToString(", ") { AcornElectronView.nameOf(it) } + ")" to { setElkKeys(k) } } +
            ("Choose each key..." to { oneElkKey() }))
    }
    private fun oneElkKey() {
        val now = elk?.keys ?: return
        townsMenu("Which part of the pad?", AcornElectronView.PARTS.mapIndexed { i, p -> "$p: ${AcornElectronView.nameOf(now.codes[i])}" to {
            val sorted = AcornElectronView.NAMES
            townsMenu("$p presses", sorted.map { (n, code) -> n to { setElkKeys(AcornElectronView.Keys("My own", now.codes.copyOf().also { it[i] = code })); oneElkKey() } })
        } } + ("Done" to {}))
    }

    private fun showElkGames(find: String = "") {
        val games = elkGames.list()
        val items = ArrayList<Pair<String, () -> Unit>>()
        if (find.isEmpty()) {
            items += "Add games (.uef .ssd .dsd .adf .adl .zip)..." to { pickElk() }
            elkGame?.let { g -> if (g.files.size > 1) for (f in g.files) items += "Put in ${f.nameWithoutExtension}" to { swapElk(f) } }
        }
        if (games.size > 20) items += "Find a game..." to {
            paused = true
            val e = android.widget.EditText(this).apply { setSingleLine(); setText(find) }
            AlertDialog.Builder(this).setTitle("Find").setView(e).setPositiveButton("Find") { _, _ -> paused = false; showElkGames(e.text.toString().trim()) }
                .setNegativeButton("Cancel") { _, _ -> paused = false }.setOnCancelListener { paused = false }.show()
        }
        for (g in games) if (g.title.contains(find, true)) items += ("Play ${g.title}" + if (g.files.size > 1) "  (${g.files.size} ${if (g.isTape) "tapes" else "discs"})" else "") to { playElk(g) }
        if (find.isEmpty()) {
            if (elkGame != null) items += "Take everything out (back to BASIC)" to {
                keepElk(); synchronized(coreLock) { Native.mediaEject(handle, 0); Native.mediaEject(handle, 1); Native.reset(handle) }
                elkGame = null; elkFile = null; elk?.label = null; prefs.edit().remove("elk_game").apply()
            }
            if (games.isNotEmpty()) items += "Delete a game from the app..." to {
                townsMenu("Delete which?", games.map { g -> g.title to {
                    paused = true
                    AlertDialog.Builder(this).setTitle("Delete ${g.title}?").setMessage("Its copy in PocketPlug goes, with anything you saved in it. The file you added it from stays.")
                        .setPositiveButton("Delete") { _, _ -> if (elkGame?.files == g.files) { elkGame = null; elkFile = null; elk?.label = null; prefs.edit().remove("elk_game").apply() }; elkTape(g).delete(); g.files.forEach { it.delete() }; paused = false }
                        .setNegativeButton("Keep") { _, _ -> paused = false }.setOnCancelListener { paused = false }.show()
                } })
            }
        }
        townsMenu(if (find.isEmpty()) "Games, tapes and discs" else "\"$find\"", items)
    }

    private fun pickElk() {
        paused = true
        startActivityForResult(android.content.Intent(android.content.Intent.ACTION_OPEN_DOCUMENT).apply {
            addCategory(android.content.Intent.CATEGORY_OPENABLE); type = "*/*"; putExtra(android.content.Intent.EXTRA_ALLOW_MULTIPLE, true)
        }, PICK_ELK)
    }
    private fun addElk(uris: List<android.net.Uri>) {
        paused = true
        val dlg = AlertDialog.Builder(this).setTitle("Adding...").setMessage("Copying").setCancelable(false).show()
        Thread {
            val res = runCatching { uris.flatMap { u -> contentResolver.openInputStream(u)?.use { elkGames.add(nameOfUri(u), it) } ?: emptyList() }.distinct() }
            val files = res.getOrNull()?.toSet()
            val games = files?.let { f -> elkGames.list().filter { g -> g.files.any { it in f } } } ?: emptyList()
            runOnUiThread {
                if (isFinishing || isDestroyed) return@runOnUiThread
                dlg.dismiss(); paused = false
                if (files == null) Toast.makeText(this, "Couldn't add that: ${res.exceptionOrNull()?.message}", Toast.LENGTH_LONG).show()
                else if (games.isEmpty()) Toast.makeText(this, "No Electron games in there. Tapes: .uef, discs: .ssd .dsd .adf .adl", Toast.LENGTH_LONG).show()
                else if (games.size == 1) playElk(games[0])
                else { Toast.makeText(this, "${games.size} games added", Toast.LENGTH_SHORT).show(); showElkGames() }
            }
        }.start()
    }

    // ---- Alice, Apple I, ABC 80, Amstrad PCW ----
    private val PICK_HOME = 94
    // ---- the Game Boy Advance's e-Reader ----
    private val PICK_ECARD = 95
    private val eCards by lazy { ECards(java.io.File(filesDir, "ecards")) }
    private val isEReader by lazy { machine.id == "gba" && ECards.isEReader(cartFile) }
    /** every strip waits its turn: the e-Reader takes one each time it looks for a card */
    private fun swipe(c: ECards.Card) {
        val err = synchronized(coreLock) { Native.mediaInsert(handle, 5, ""); c.files.take(16).firstNotNullOfOrNull { Native.mediaInsert(handle, 5, it.absolutePath) } }
        Toast.makeText(this, err ?: if (c.files.size > 1) "${c.files.size} strips are ready: choose Scan Card, then press A for each of them (B on the first Japanese e-Reader)" else "The card is ready: choose Scan Card in the e-Reader", Toast.LENGTH_LONG).show()
    }
    private fun showECards(find: String = "") {
        val all = eCards.list(); val items = ArrayList<Pair<String, () -> Unit>>()
        fun line(c: ECards.Card, cut: String = "") = c.title.removePrefix(cut).removePrefix(" - ") + (if (c.files.size > 1) "  (${c.files.size} strips)" else "") to { swipe(c) }
        if (find.isNotEmpty()) { townsMenu("\"$find\"", all.filter { it.title.contains(find, true) }.take(400).map { line(it) }); return }
        items += "Add cards (.raw .bin .zip)..." to {
            paused = true
            startActivityForResult(android.content.Intent(android.content.Intent.ACTION_OPEN_DOCUMENT).apply {
                addCategory(android.content.Intent.CATEGORY_OPENABLE); type = "*/*"; putExtra(android.content.Intent.EXTRA_ALLOW_MULTIPLE, true)
            }, PICK_ECARD)
        }
        if (all.size > 20) items += "Find a card..." to {
            paused = true
            val e = android.widget.EditText(this).apply { setSingleLine() }
            AlertDialog.Builder(this).setTitle("Find").setView(e).setPositiveButton("Find") { _, _ -> paused = false; e.text.toString().trim().let { if (it.isNotEmpty()) showECards(it) } }
                .setNegativeButton("Cancel") { _, _ -> paused = false }.setOnCancelListener { paused = false }.show()
        }
        if (all.size <= 20) items += all.map { line(it) }
        else for ((s, l) in all.groupBy { ECards.series(it.title) }.toSortedMap(String.CASE_INSENSITIVE_ORDER)) items += "$s (${l.size})..." to { townsMenu(s, l.map { line(it, if (s == "Others") "" else s) }) }
        townsMenu("Swipe which card?", items)
    }
    private fun addECards(uris: List<android.net.Uri>) {
        paused = true
        val dlg = AlertDialog.Builder(this).setTitle("Adding cards...").setMessage("Copying").setCancelable(false).show()
        Thread {
            var n = 0
            val res = runCatching { for (u in uris) contentResolver.openInputStream(u)?.use { s -> val had = n; n += eCards.add(nameOfUri(u), s) { k -> runOnUiThread { if (dlg.isShowing) dlg.setMessage("${had + k} cards") } } } }
            runOnUiThread {
                if (isFinishing || isDestroyed) return@runOnUiThread
                dlg.dismiss(); paused = false
                Toast.makeText(this, if (n > 0) "$n cards added" else res.exceptionOrNull()?.let { "Couldn't add that: ${it.message}" } ?: "No cards in there: the e-Reader takes .raw and .bin dotcodes", Toast.LENGTH_LONG).show()
                if (n > 0) showECards()
            }
        }.start()
    }
    private val homeLib by lazy { HomeLook.of(machine.id).library }
    private val homeGames by lazy { C64Games.home(homeLib, GameLibrary.diskDir(this, homeLib)) }
    private var homeGame: C64Games.Game? = null
    private var homeFile: java.io.File? = null
    /** the disk in the second drive */
    private var homeSecond: java.io.File? = null
    private var heldKnob = false
    private var homeSaves = false
    /** the Commodore 16, Plus/4 and PET, which are VICE's as the C64 is: they write to their disks themselves */
    private val homeVice get() = homeLib == "c16" || homeLib == "pet"
    /** two drives that a disk just goes into; the computer is started again to run it */
    private val homeBoots get() = homeLib == "ep" || homeLib == "compclr2"
    /** cartridges and programs: nothing turns */
    private val homeCarts get() = homeLib == "vip" || homeLib == "crvision"
    /** cartridges, tapes and disks each have a slot of their own, one recorder is common to all of them (common/homecore.h) */
    private val homeNew get() = homeLib in setOf("dragon", "sorcerer", "fm7", "galaxy", "jupace", "aquarius", "exl100", "interact", "vz200", "hp85", "hp86", "ibm5100", "heath", "h11", "jr100", "jr200", "mtx", "meritum", "microbee", "microtan", "multi8", "nascom", "tk80bs")
    private val homeTwo get() = homeLib == "dragon" || homeLib == "fm7" || machine.id == "nascom2" || homeHeath || homeHp
    /** HP Series 80: disk, tape or BASIC text, the computer sees what it is */
    private val homeHp get() = homeLib == "hp85" || homeLib == "hp86"
    /** Heath's with disks: no recorder */
    private val homeHeath get() = homeLib == "h11" || machine.id == "h89"
    private fun homeSlot(f: java.io.File): Int { val x = C64Games.ext(f.name); return if (!homeNew || homeHp || homeLib == "microbee") 0 else if (x == "rom" || x == "bin") 3 else if (homeTwo && x in setOf("d77", "d88", "vdk", "dsk", "dmk", "h8d", "img")) 4 else 0 }
    private val homeDrive2 get() = if (homeTwo) 5 else if (homeBoots) 1 else if (homeLib == "pcw" || homeOwnDisk) 3 else 4
    private val homeSwap get() = if (homeTwo) 4 else if (homeBoots) 0 else if (homeOwnDisk || homeVice) 1 else 2
    private val homeFast get() = if (homeVice) 3 else if (homeLib in setOf("alice", "cpc", "lynx", "atom", "rx78", "cgenie", "dai") || homeNew) 4 else 5
    /** has a recorder that saves */
    private val homeRec get() = homeLib != "pcw" && !homeOwnDisk && !homeVice && !homeBoots && !homeCarts && !homeHeath && homeLib != "hp86" && homeLib != "ibm5100"
    /** the Apple IIGS keeps whole copies of the disks that were written to, under the same names */
    private fun iigsSaves() = java.io.File(filesDir, "saves/apple2gs").apply { mkdirs() }
    /** makes disk files of its own for saving */
    private val homeOwnDisk get() = homeLib == "cpc" || homeLib == "iigs" || homeLib == "atarist"
    /** the switches of the 2600 and 7800, kept for each game */
    private fun retroOptions() {
        if (retro?.look == ConsoleLook.JAGUAR) synchronized(coreLock) { Native.setOption(handle, 0, prefs.getInt("jaguar_pal_${cartFile?.name}", 0)); Native.setOption(handle, 1, prefs.getInt("jaguar_logo", 0)); Native.setOption(handle, 2, prefs.getInt("jaguar_fine", 0)); Native.setOption(handle, 3, prefs.getInt("jaguar_fast_${cartFile?.name}", 0)); refresh = Native.videoInfo(handle)[2] / 1000.0 }
        if (retro?.look == ConsoleLook.CHANNELF) synchronized(coreLock) { for ((i, k) in listOf(1 to "pal", 2 to "left")) Native.setOption(handle, i, prefs.getInt("channelf_${k}_${cartFile?.name}", 0)); refresh = Native.videoInfo(handle)[2] / 1000.0 }
        for (i in 0..2) if (retro?.look == ConsoleLook.A2600 || retro?.look == ConsoleLook.A7800 && i < 2) synchronized(coreLock) { Native.setOption(handle, i, prefs.getInt("${machine.id}_sw${i}_${cartFile?.name}", if (machine.id == "a7800" && i == 1) 1 else 0)) }
    }
    /** where the CPC keeps what was written to a disk */
    private fun cpcSaves() = java.io.File(filesDir, "saves/cpc").apply { mkdirs() }
    private val PCW_SCREEN = arrayOf<CharSequence>("the machine's own", "green", "white")

    private fun homeTape(f: java.io.File?) = java.io.File(homeGames.dir, ".${f?.name ?: "BASIC"}.saves")
    /** the HP-85 has a tape of its own in the drive while no game is */
    private fun hpTape() = homeTape(null).let { f -> Native.mediaInsert(handle, 1, if (f.exists()) f.absolutePath else "") }
    private fun homeOption(id: Int, v: Int) = synchronized(coreLock) { Native.setOption(handle, id, v) }

    private fun homeOptions() {
        if (homeLib != "pcw" && homeLib != "iigs" && homeLib != "atarist" && !homeBoots && !homeCarts) homeOption(homeFast, prefs.getInt("${homeLib}_fast", 1))
        when (homeLib) {
            "alice" -> homeOption(5, prefs.getInt("alice_small", 0))
            "apple1" -> homeOption(4, prefs.getInt("apple1_quick", 0))
            "atom" -> homeOption(5, prefs.getInt("atom_mono", 0))
            "atarist" -> {
                for ((k, id) in listOf("st_tos" to 2, "st_mono" to 3, "st_mem" to 4, "st_borders" to 5, "st_quiet" to 7, "st_fast" to 8)) homeOption(id, prefs.getInt(k, 0))
                synchronized(coreLock) { Native.mediaInsert(handle, 8, java.io.File(filesDir, "saves/atarist").apply { mkdirs() }.absolutePath) }
            }
            "abc80" -> homeOption(7, prefs.getInt("abc80_ram", 0))
            "cgenie" -> homeOption(7, prefs.getInt("cgenie_german", 0))
            "galaxy" -> homeOption(7, prefs.getInt("galaxy_letters", 0))
            "heath", "h11" -> homeOption(10, prefs.getInt("heath_ink", 0))
            "interact" -> homeOption(13, prefs.getInt("interact_knob", 0))
            "vz200" -> homeOption(12, prefs.getInt("vz_keys", 0))
            "hp85", "hp86" -> { homeOption(10, prefs.getInt("${homeLib}_ink", 0)); homeOption(11, prefs.getInt("hp85_paper", 0)) }
            "ibm5100" -> { homeOption(9, prefs.getInt("ibm_apl", 0)); homeOption(10, prefs.getInt("ibm_light", 0)) }
            "jr100" -> homeOption(10, prefs.getInt("jr100_paper", 0))
            "jr200" -> homeOption(12, prefs.getInt("jr200_keys", 0))
            "mtx" -> homeOption(12, prefs.getInt("mtx_swap", 0))
            "meritum", "microbee", "microtan", "nascom" -> { homeOption(10, prefs.getInt("${homeLib}_ink", 0)); if (machine.id == "nascom2") { homeOption(11, prefs.getInt("nascom_zeap", 0)); homeOption(12, prefs.getInt("nascom_view", 0)) } }
            "tk80bs" -> homeOption(11, prefs.getInt("tk80bs_basic", 0))
            "fm7" -> homeOption(9, 1 - prefs.getInt("fm7_nostop", 0))
            "c16" -> { homeOption(1, prefs.getInt("c16_ntsc", 0)); homeOption(0, prefs.getInt("c16_port", 0)); homeOption(5, 1 - prefs.getInt("c16_quiet", 0)); homeOption(12, if (prefs.getInt("c16_1551", 0) == 1) 1551 else 1541); refresh = Native.videoInfo(handle)[2] / 1000.0 }
            "pet" -> { homeOption(13, petScreen()); homeOption(5, 1 - prefs.getInt("pet_quiet", 0)) }
            "compclr2" -> homeOption(5, prefs.getInt("compclr2_old", 0))
            "ep" -> { homeOption(5, prefs.getInt("ep_more_${machine.id}", 0)); homeOption(8, prefs.getInt("ep_outside", 0)) }
            "cpc" -> { synchronized(coreLock) { Native.mediaInsert(handle, 8, cpcSaves().absolutePath) }; homeOption(2, prefs.getInt("cpc_green", 0)) }
            "iigs" -> { homeOption(3, prefs.getInt("iigs_mb", 4)); synchronized(coreLock) { Native.mediaInsert(handle, 8, iigsSaves().absolutePath) } }
            "pcw" -> homeOption(8, prefs.getInt("pcw_screen_${machine.id}", 0))
        }
    }

    /** the first PETs had a white picture, the later ones a green one */
    private fun petScreen() = prefs.getInt("pet_screen_${machine.id}", if (machine.id == "pet2001") 2 else 0)

    /** what games need besides themselves: a CP/M Plus disk for the PCW, BASIC for the Apple I. Both are found among the games. */
    private fun homeSystem(): Boolean {
        val drive = when (homeLib) { "pcw" -> 4; "apple1" -> 3; else -> return true }
        for (f in C64Games.systemFiles(homeLib, homeGames.dir)) {
            if (synchronized(coreLock) { Native.mediaInsert(handle, drive, f.absolutePath) } == null) return true
        }
        return false
    }

    /** what was saved goes into the app's files */
    private fun keepHome() {
        if (homeVice) { homeOption(9, 1); return }
        synchronized(coreLock) {
            if (homeRec) Native.mediaSave(handle, 1, homeTape(homeFile?.takeIf { homeGame?.isDisk == false }).absolutePath)
            if (homeGame?.isDisk == true || homeHp) homeFile?.let { Native.mediaSave(handle, homeSlot(it), it.absolutePath) }
            homeSecond?.let { Native.mediaSave(handle, homeDrive2, it.absolutePath) }
        }
    }

    private fun playHome(g: C64Games.Game) {
        keepHome()
        if (homeGame?.files != g.files) homeSystem()
        val f = g.files[0]
        if (homeLib == "ep") synchronized(coreLock) { Native.mediaEject(handle, 2) }
        val err = synchronized(coreLock) {
            if (homeRec) Native.mediaInsert(handle, 1, homeTape(f.takeIf { !g.isDisk }).let { if (it.exists()) it.absolutePath else "" })
            if (homeRec) Native.setOption(handle, 2, 0)
            if (homeNew) {
                for (i in listOf(3, 4, 5, 0)) if (i == 0 || i == 3 && homeLib in setOf("dragon", "sorcerer", "aquarius", "exl100") || i > 3 && homeTwo) Native.mediaEject(handle, i)
                if (homeLib == "fm7") Native.setOption(handle, 7, prefs.getInt("fm7_dos_${f.name}", 0))
                if (homeLib == "dragon") Native.setOption(handle, 10, prefs.getInt("dragon_left_${f.name}", 0))
            }
            // a tape is loaded by the ExelBASIC cartridge
            if (homeLib == "exl100" && homeSlot(f) == 0) (homeGames.list().flatMap { it.files }.firstOrNull { it.length() == 32256L && java.util.zip.CRC32().apply { update(it.readBytes()) }.value == 0x1e92fe55L }
                ?.let { Native.mediaInsert(handle, 3, it.absolutePath) } ?: if (homeGames.list().none { g2 -> g2.files.any { it.length() == 32256L } }) "Tapes are loaded by the ExelBASIC cartridge: add that one first (exelbas.zip in MAME's list)." else null)?.let { return@synchronized it }
            Native.mediaInsert(handle, homeSlot(f), f.absolutePath)
        }
        if (err != null) {
            homeGame = null; homeFile = null; home?.label = null
            paused = true
            AlertDialog.Builder(this).setTitle(g.title).setMessage(err).setPositiveButton("OK", null).setOnDismissListener { paused = false }.show()
            return
        }
        homeGame = g; homeFile = f; homeSaves = false
        if (homeTwo) {
            // a game's second disk waits in the second drive
            homeSecond = null
            if (g.isDisk) { g.files.getOrNull(1)?.let { b -> if (synchronized(coreLock) { Native.mediaInsert(handle, 5, b.absolutePath) } == null) homeSecond = b }; homeOption(1, 1) }
        }
        if (homeBoots) homeOption(1, 1)
        if (homeLib == "crvision") startCreativision()
        if (homeLib == "iigs") {
            // a game's second disk waits in the second drive
            homeOption(2, prefs.getInt("iigs_slow_${f.name}", 0)); homeSecond = null
            g.files.getOrNull(1)?.let { b -> if (synchronized(coreLock) { Native.mediaInsert(handle, 3, b.absolutePath) } == null) homeSecond = b }
        }
        prefs.edit().putString("${homeLib}_game", f.name).apply()
        raGameFile(f)
        home?.let { v -> v.isDisc = g.isDisk; v.label = g.title; v.keys = v.look.parse(prefs.getString("${homeLib}_pad_${f.name}", null)) ?: v.look.sets[0] }
    }
    private fun swapHome(f: java.io.File) {
        keepHome()
        val err = synchronized(coreLock) { Native.mediaInsert(handle, homeSwap, f.absolutePath) }
        if (err != null) { Toast.makeText(this, err, Toast.LENGTH_LONG).show(); return }
        if (homeGame?.files?.contains(f) != true) homeGame = homeGames.find(f)
        homeFile = f; homeSaves = false; home?.label = f.nameWithoutExtension
        if (homeSecond == f) homeSecond = null
    }
    private fun secondHome(f: java.io.File?) {
        keepHome()
        if (f == null) { synchronized(coreLock) { Native.mediaEject(handle, homeDrive2) }; homeSecond = null; return }
        val err = synchronized(coreLock) { Native.mediaInsert(handle, homeDrive2, f.absolutePath) }
        if (err != null) { Toast.makeText(this, err, Toast.LENGTH_LONG).show(); return }
        homeSecond = f
        Toast.makeText(this, "${f.nameWithoutExtension} is in the second drive", Toast.LENGTH_SHORT).show()
    }
    /** a new disk of its own for saving; its file appears when something is saved on it */
    private fun newHomeDisk(second: Boolean) {
        var n = 1; val x = if (homeVice) "d64" else if (homeLib == "ep") "img" else if (homeLib == "compclr2") "ccvf" else if (homeLib == "fm7") "d77" else if (homeLib == "heath") "h8d" else if (homeHp) "lif" else if (homeLib == "iigs") "po" else if (homeLib == "atarist") "st" else "dsk"; while (java.io.File(homeGames.dir, "Save disk $n.$x").exists()) n++
        val f = java.io.File(homeGames.dir, "Save disk $n.$x")
        keepHome()
        if (homeOwnDisk || homeVice) f.writeBytes(if (homeVice) C64Games.blankDisk() else if (homeLib == "atarist") C64Games.blankSt() else if (homeLib == "iigs") C64Games.blankProdos() else C64Games.blankCpcDisk())
        val err = synchronized(coreLock) { Native.mediaInsert(handle, if (second) homeDrive2 else homeSwap, if (homeOwnDisk || homeVice) f.absolutePath else "") }
        if (err != null) { Toast.makeText(this, err, Toast.LENGTH_LONG).show(); return }
        if (second) homeSecond = f else { homeFile = f; homeGame = C64Games.Game(f.nameWithoutExtension, listOf(f)); home?.label = f.nameWithoutExtension; home?.isDisc = true }
        Toast.makeText(this, if (homeLib == "iigs") "${f.nameWithoutExtension} is in: an empty ProDOS disk called SAVES" else if (homeLib == "atarist") "${f.nameWithoutExtension} is in: an empty, formatted disk" else if (homeLib == "cpc") "${f.nameWithoutExtension} is in, ready for SAVE" else if (homeVice) "${f.nameWithoutExtension} is in, ready for SAVE or DSAVE" else if (homeLib == "ep" || homeHp) "A new, formatted disk is in. It's kept once something is saved on it." else if (homeLib == "dragon") "A new disk is in: DSKINIT 1 formats it. It's kept once something is saved on it." else if (homeLib == "fm7") "A new disk is in: disk BASIC formats it with DSKINI 0. It's kept once something is saved on it." else if (homeLib == "compclr2") "A new disk is in: FCS formats it with INI CD0:NAME 04. It's kept once something is saved on it." else "A new disk is in. It's kept once something is saved on it.", Toast.LENGTH_LONG).show()
    }

    /** every cartridge waits for RESET first, which counts once the title is up */
    private fun startCreativision() { home?.postDelayed({ keyQueue.add(112 or 0x100); keyQueue.add(112) }, 4200) }

    private fun setHomeKeys(k: HomeLook.Keys) {
        val v = home ?: return
        v.keys = k
        homeGame?.let { prefs.edit().putString("${homeLib}_pad_${it.files[0].name}", v.look.store(k)).apply() }
        val s = k.codes.map { v.look.nameOf(it) }
        Toast.makeText(this, "Up ${s[0]}, down ${s[1]}, left ${s[2]}, right ${s[3]}, buttons ${s[4]} and ${s[5]}", Toast.LENGTH_LONG).show()
    }
    private fun chooseHomeKeys() {
        val v = home ?: return; val now = v.keys
        townsMenu("What the pad presses", v.look.sets.map { k -> (if (k === now) "● " else "") + k.name + "  (" + k.codes.drop(4).joinToString(", ") { v.look.nameOf(it) } + ")" to { setHomeKeys(k) } } +
            ("Choose each key..." to { oneHomeKey() }))
    }
    private fun oneHomeKey() {
        val v = home ?: return; val now = v.keys
        val more = if (v.look.hasJoy) (0 until v.look.joyParts).map { "Joystick " + v.look.nameOf(HomeLook.JOY + it) to HomeLook.JOY + it } else if (v.look.drives) (0..4).map { "Joystick " + v.look.nameOf(HomeLook.JOY + it) to HomeLook.JOY + it } else emptyList()
        townsMenu("Which part of the pad?", HomeLook.PARTS.mapIndexed { i, p -> "$p: ${v.look.nameOf(now.codes[i])}" to {
            townsMenu("$p presses", (v.look.names + more).map { (n, code) -> n to { setHomeKeys(HomeLook.Keys("My own", now.codes.copyOf().also { it[i] = code })); oneHomeKey() } })
        } } + ("Done" to {}))
    }

    private fun showHomeGames(find: String = "") {
        val games = homeGames.list()
        val items = ArrayList<Pair<String, () -> Unit>>()
        val disks = homeLib == "pcw" || homeLib == "iigs" || homeLib == "atarist" || homeVice || homeLib == "compclr2" || homeLib == "fm7" || homeHeath || homeHp || machine.id == "nascom2" && RomStore.present(this, machine).any { it.name == "nasdos.rom" } || homeLib == "dragon" && RomStore.present(this, machine).any { it.name == "ddos10.rom" } || homeLib == "ep" && RomStore.present(this, machine).any { it.name == "exdos13.rom" } || homeLib == "cpc" && RomStore.present(this, machine).any { it.name == "cpcados.rom" } || homeLib == "abc80" && RomStore.present(this, machine).any { it.name == "abcdos.3d" }
        if (find.isEmpty()) {
            items += "Add ${if (homeLib == "apple1") "programs" else if (homeLib == "crvision") "cartridges" else if (homeLib == "iigs" || homeLib == "atarist" || homeLib == "h11") "disks" else if (homeLib == "heath") (if (homeHeath) "disks" else "tapes") else if (homeLib == "rx78" || homeLib == "aquarius" || homeLib == "exl100" || homeLib == "sorcerer") "cartridges and tapes" else "games"} (${C64Games.homeText(homeLib)} .zip)..." to { pickHome() }
            if (homeLib == "pcw" && C64Games.systemFiles("pcw", homeGames.dir).isEmpty()) items += "Many games need a CP/M Plus disk: add one here" to { pickHome() }
            if (homeLib == "apple1" && Native.mediaActivity(handle) and 16 == 0) items += "Most programs need Apple I BASIC: add its tape here" to { pickHome() }
            homeGame?.let { g -> if (g.files.size > 1) for (f in g.files) items += "Put in ${f.nameWithoutExtension}" to { swapHome(f) } }
            if (disks) items += "Disks..." to { showHomeDisks(games) }
        }
        if (games.size > 20) items += "Find a game..." to {
            paused = true
            val e = android.widget.EditText(this).apply { setSingleLine(); setText(find) }
            AlertDialog.Builder(this).setTitle("Find").setView(e).setPositiveButton("Find") { _, _ -> paused = false; showHomeGames(e.text.toString().trim()) }
                .setNegativeButton("Cancel") { _, _ -> paused = false }.setOnCancelListener { paused = false }.show()
        }
        for (g in games) if (g.title.contains(find, true)) items += ("Play ${g.title}" + if (g.files.size > 1) "  (${g.files.size} ${if (g.isDisk) "disks" else "tapes"})" else "") to { playHome(g) }
        if (find.isEmpty()) {
            if (homeGame != null) items += "Take everything out" to {
                keepHome(); synchronized(coreLock) { if (homeOwnDisk) Native.mediaInsert(handle, 0, "") else if (homeVice) Native.mediaEject(handle, 0) else { if (homeLib == "ep") Native.mediaEject(handle, 2); if (homeTwo) { Native.mediaEject(handle, 4); Native.mediaEject(handle, 5); homeSecond = null }; if (homeNew && homeLib in setOf("dragon", "sorcerer", "aquarius", "exl100")) Native.mediaEject(handle, 3); Native.mediaEject(handle, 0); if (homeRec) Native.mediaEject(handle, 1); Native.reset(handle); if (homeLib == "hp85") hpTape() }; if (raOn) Native.raUnloadGame(handle) }
                homeGame = null; homeFile = null; home?.label = null; if (homeLib == "iigs") homeSecond = null; prefs.edit().remove("${homeLib}_game").apply()
            }
            if (homeLib == "iigs") homeGame?.takeIf { g -> g.files.any { java.io.File(iigsSaves(), it.name).exists() } }?.let { g -> items += "Put this game's disks back as they were..." to {
                paused = true
                AlertDialog.Builder(this).setTitle(g.title).setMessage("Everything that was saved on its disks goes, and it starts again from the files you added.")
                    .setPositiveButton("Put them back") { _, _ -> synchronized(coreLock) { Native.mediaInsert(handle, 0, "") }; homeSecond = null; homeGame = null; g.files.forEach { java.io.File(iigsSaves(), it.name).delete() }; playHome(g); paused = false }
                    .setNegativeButton("Keep them") { _, _ -> paused = false }.setOnCancelListener { paused = false }.show()
            } }
            if (games.isNotEmpty()) items += "Delete a game from the app..." to {
                townsMenu("Delete which?", games.map { g -> g.title to {
                    paused = true
                    AlertDialog.Builder(this).setTitle("Delete ${g.title}?").setMessage("Its copy in PocketPlug goes, with anything you saved in it. The file you added it from stays.")
                        .setPositiveButton("Delete") { _, _ ->
                            if (homeGame?.files == g.files) { if (homeLib == "iigs") { synchronized(coreLock) { Native.mediaInsert(handle, 0, "") }; homeSecond = null }; homeGame = null; homeFile = null; home?.label = null; prefs.edit().remove("${homeLib}_game").apply() }
                            if (homeSecond in g.files) { if (homeLib == "iigs") synchronized(coreLock) { Native.mediaEject(handle, 3) }; homeSecond = null }
                            g.files.forEach { if (homeLib == "cpc") java.io.File(cpcSaves(), it.name + ".sav").delete() else if (homeLib == "iigs") java.io.File(iigsSaves(), it.name).delete() else if (!g.isDisk) homeTape(it).delete(); it.delete() }; paused = false
                        }
                        .setNegativeButton("Keep") { _, _ -> paused = false }.setOnCancelListener { paused = false }.show()
                } })
            }
        }
        townsMenu(if (find.isNotEmpty()) "\"$find\"" else if (homeLib == "apple1") "Programs and tapes" else "Games and ${if (homeLib in setOf("alice", "lynx", "atom", "galaxy", "jupace", "sorcerer", "aquarius", "interact", "vz200", "jr100", "jr200", "mtx", "meritum", "microbee", "microtan", "multi8", "tk80bs") || machine.id == "nascom1") "tapes" else if (homeLib == "ibm5100") "programs" else if (homeLib == "rx78" || homeLib == "crvision") "cartridges" else if (homeLib == "vip") "programs" else if (homeLib == "cgenie" || homeLib == "dai") "tapes" else "disks"}", items)
    }
    private fun showHomeDisks(games: List<C64Games.Game>) {
        val all = games.filter { it.isDisk }.flatMap { it.files }
        val b = if (homeLib == "iigs" || homeLib == "dragon") "2" else if (homeLib == "compclr2" || homeLib == "fm7" || homeLib == "nascom" || homeHeath || homeHp) "1" else if (homeLib != "abc80") "B" else "1"; val a = if (homeVice) "8" else if (homeLib == "iigs" || homeLib == "dragon") "1" else if (homeLib == "compclr2" || homeLib == "fm7" || homeLib == "nascom" || homeHeath || homeHp) "0" else if (homeLib != "abc80") "A" else "0"
        townsMenu("Disks", listOf<Pair<String, () -> Unit>>(
            "Change the disk in drive $a..." to { townsMenu("Drive $a", all.map { f -> f.nameWithoutExtension to { swapHome(f) } }) },
            "New disk in drive $a" to { newHomeDisk(false) },
            "Drive $b: ${homeSecond?.nameWithoutExtension ?: "empty"}..." to { townsMenu("Drive $b", listOf("Take the disk out" to { secondHome(null) }) + all.map { f -> f.nameWithoutExtension to { secondHome(f) } }) },
            "New disk in drive $b" to { newHomeDisk(true) },
        ).let { if (homeVice) it.take(2) else it })
    }

    private fun pickHome() {
        paused = true
        startActivityForResult(android.content.Intent(android.content.Intent.ACTION_OPEN_DOCUMENT).apply {
            addCategory(android.content.Intent.CATEGORY_OPENABLE); type = "*/*"; putExtra(android.content.Intent.EXTRA_ALLOW_MULTIPLE, true)
        }, PICK_HOME)
    }
    private fun addHome(uris: List<android.net.Uri>) {
        paused = true
        val dlg = AlertDialog.Builder(this).setTitle("Adding...").setMessage("Copying").setCancelable(false).show()
        Thread {
            val res = runCatching { uris.flatMap { u -> contentResolver.openInputStream(u)?.use { homeGames.add(nameOfUri(u), it) } ?: emptyList() }.distinct() }
            val files = res.getOrNull()?.toSet()
            val games = files?.let { f -> homeGames.list().filter { g -> g.files.any { it in f } } } ?: emptyList()
            runOnUiThread {
                if (isFinishing || isDestroyed) return@runOnUiThread
                dlg.dismiss(); paused = false
                val system = C64Games.systemFiles(homeLib, homeGames.dir).any { files?.contains(it) == true }
                if (system) homeSystem()
                if (files == null) Toast.makeText(this, "Couldn't add that: ${res.exceptionOrNull()?.message}", Toast.LENGTH_LONG).show()
                else if (games.isEmpty()) Toast.makeText(this, "Nothing for this computer in there: it takes ${C64Games.homeText(homeLib)}", Toast.LENGTH_LONG).show()
                else if (games.size == 1 && !system) playHome(games[0])
                else {
                    Toast.makeText(this, if (!system) "${games.size} added" else if (homeLib == "pcw") "CP/M Plus is there now for the games that need it" else "BASIC is there now for the programs that need it", Toast.LENGTH_LONG).show()
                    showHomeGames()
                }
            }
        }.start()
    }

    // ---- Commodore 64 ----
    private val PICK_C64 = 88
    private val C64_BORDERS = arrayOf<CharSequence>("all of it", "a little", "none")
    private val C64_TV = arrayOf<CharSequence>("PAL (Europe, 50 Hz)", "NTSC (America, 60 Hz)")
    private val C64_SID = arrayOf<CharSequence>("6581 (the first C64s)", "8580 (the later C64C)")
    private val C64_DOS = arrayOf<CharSequence>("original", "JiffyDOS (faster loading)")
    private val C64_LOAD = arrayOf<CharSequence>("original speed", "fast (hurries while the disk or tape turns)")
    private val C64_REU = arrayOf<CharSequence>("none", "512 KB")
    private val C128_START = arrayOf<CharSequence>("40 columns (the TV)", "80 columns (the monitor)", "C64 mode")
    /** the C128 shares all of this, with games and settings of its own */
    private val c128 get() = machine.skin == Skin.C128
    private val c64Lib get() = if (c128) "c128" else "c64"
    private val c64Games by lazy { C64Games(GameLibrary.diskDir(this, c64Lib)) }
    private var c64Game: C64Games.Game? = null
    private var c64Disk = 0
    /** the first gamepad to be used is player 1, another one player 2 (their bits are 8 higher) */
    private val c64Pads = ArrayList<Int>()
    private fun c64Player(device: Int): Int {
        var i = c64Pads.indexOf(device)
        if (i < 0) { c64Pads += device; i = c64Pads.size - 1 }
        return if (i == 0) 0 else 8
    }
    private fun c64HasJiffy() = RomStore.present(this, machine).let { p -> 
        if (c128) p.any { it.name == "jiffydos c128.u35" } && p.any { it.name == "jiffydos 1571.u2" }
        else p.any { it.name == "jiffydos c64.u4" } && p.any { it.name == "jiffydos 1541.uab5" }
    }

    /** how a C128 game wants the computer to be switched on: 0 40 columns, 1 80 columns, 2 as a C64 */
    private fun c128Start(g: C64Games.Game) = prefs.getInt("c128_start_${g.files[0].name}", if (C64Games.wants80(g.title)) 1 else 0)
    private fun c128Choice() {
        val g = c64Game ?: return
        paused = true
        AlertDialog.Builder(this)
            .setTitle("Start ${g.title} in")
            .setSingleChoiceItems(C128_START, c128Start(g)) { d, w ->
                prefs.edit().putInt("c128_start_${g.files[0].name}", w).apply()
                d.dismiss(); paused = false
                playC64(g)
            }
            .setOnCancelListener { paused = false }
            .show()
    }

    private fun startC64(v: C64View) {
        for ((id, k, d) in listOf(Triple(0, "${c64Lib}_port", 2), Triple(1, "${c64Lib}_tv", 0), Triple(3, "${c64Lib}_quick", 1), Triple(4, "${c64Lib}_sid", 0), Triple(5, "${c64Lib}_drivesound", 1), Triple(8, "${c64Lib}_reu", 0)))
            Native.setOption(handle, id, prefs.getInt(k, d))
        refresh = Native.videoInfo(handle)[2] / 1000.0
        if (c64HasJiffy()) Native.setOption(handle, 2, prefs.getInt("${c64Lib}_jiffy", 0))
        v.port = prefs.getInt("${c64Lib}_port", 2)
        v.border = prefs.getInt("${c64Lib}_border", 1)
        v.keysShown = prefs.getBoolean("${c64Lib}_keys", false)
        // the game asked for, or the one that was in last time
        val g = startDisk()?.let { c64Games.find(it) } ?: prefs.getString("${c64Lib}_game", null)?.let { c64Games.find(java.io.File(c64Games.dir, it)) }
        if (g != null) playC64(g)
    }

    private fun playC64(g: C64Games.Game) {
        if (c128) c128Start(g).let { w -> synchronized(coreLock) { Native.setOption(handle, 11, if (w == 2) 1 else 0); Native.setOption(handle, 10, if (w == 1) 1 else 0) } }
        val err = synchronized(coreLock) { Native.mediaInsert(handle, 0, c64Games.startFile(g).absolutePath) }
        if (err != null) { Toast.makeText(this, err, Toast.LENGTH_LONG).show(); return }
        c64Game = g; c64Disk = 0
        prefs.edit().putString("${c64Lib}_game", g.files[0].name).apply()
        c64?.mediaLabel = g.title
        c64?.disks = if (g.isTape || g.isCart) 1 else g.files.size
    }

    /** another disk of the game, or any disk, into the drive while it runs */
    private fun swapC64(f: java.io.File) {
        val err = synchronized(coreLock) { Native.mediaInsert(handle, if (C64Games.ext(f.name) in C64Games.DISKS) 1 else 2, f.absolutePath) }
        if (err != null) { Toast.makeText(this, err, Toast.LENGTH_LONG).show(); return }
        c64Game?.files?.indexOf(f)?.let { if (it >= 0) c64Disk = it }
        Toast.makeText(this, "Now in: ${f.nameWithoutExtension}", Toast.LENGTH_SHORT).show()
    }

    private fun swapC64Next() {
        val g = c64Game ?: return
        if (g.files.size == 2) { swapC64(g.files[1 - c64Disk.coerceIn(0, 1)]); return }
        townsMenu("Which disk?", g.files.mapIndexed { i, f -> ((if (i == c64Disk) "● " else "") + f.nameWithoutExtension) to { swapC64(f) } })
    }

    private fun swapC64Port() {
        val p = 3 - prefs.getInt("${c64Lib}_port", 2)
        prefs.edit().putInt("${c64Lib}_port", p).apply()
        synchronized(coreLock) { Native.setOption(handle, 0, p) }
        c64?.port = p
        Toast.makeText(this, "Joystick in port $p", Toast.LENGTH_SHORT).show()
    }

    private fun c64Choice(title: String, names: Array<CharSequence>, key: String, def: Int, id: Int) {
        paused = true
        AlertDialog.Builder(this)
            .setTitle(title)
            .setSingleChoiceItems(names, prefs.getInt(key, def)) { d, w ->
                val changed = w != prefs.getInt(key, def)
                prefs.edit().putInt(key, w).apply()
                if (id < 0) c64?.border = w
                else if (changed) {
                    synchronized(coreLock) { Native.setOption(handle, id, w); if (id == 1 || id == 8) Native.reset(handle); refresh = Native.videoInfo(handle)[2] / 1000.0 }
                }
                d.dismiss(); paused = false
            }
            .setOnCancelListener { paused = false }
            .show()
    }

    private fun showC64Games() {
        val games = c64Games.list()
        val items = ArrayList<Pair<String, () -> Unit>>()
        items += "Add games (.d64 .tap .crt .prg .zip ...)..." to { pickC64() }
        c64Game?.let { g ->
            if (g.files.size > 1 && !g.isCart) for (f in g.files) items += "Put in ${f.nameWithoutExtension}" to { swapC64(f) }
        }
        for (g in games) items += ("Play ${g.title}" + if (g.files.size > 1) "  (${g.files.size} ${if (g.isTape) "tapes" else "disks"})" else "") to { playC64(g) }
        val disks = games.filter { !it.isCart && !it.isTape && C64Games.ext(it.files[0].name) in C64Games.DISKS }.flatMap { it.files }
        if (disks.isNotEmpty() && c64Game != null) items += "Put another disk in the drive (no restart)..." to { townsMenu("Which disk?", disks.map { f -> f.nameWithoutExtension to { swapC64(f) } }) }
        items += "Make an empty formatted disk (for saved games)" to { swapC64(c64Games.newDisk()) }
        if (c64Game != null) items += "Take everything out (back to BASIC)" to {
            synchronized(coreLock) { Native.mediaEject(handle, 0) }
            c64Game = null; c64?.mediaLabel = null; c64?.disks = 1
            prefs.edit().remove("${c64Lib}_game").apply()
        }
        if (games.isNotEmpty()) items += "Delete a game from the app..." to {
            townsMenu("Delete which?", games.map { g -> g.title to {
                paused = true
                AlertDialog.Builder(this).setTitle("Delete ${g.title}?")
                    .setMessage("Its copy in PocketPlug goes, with any saved games on its disks. The file you added it from stays.")
                    .setPositiveButton("Delete") { _, _ -> g.files.forEach { it.delete() }; paused = false }
                    .setNegativeButton("Keep") { _, _ -> paused = false }
                    .setOnCancelListener { paused = false }
                    .show()
            } })
        }
        townsMenu("Games, disks and tapes", items)
    }

    private fun pickC64() {
        paused = true
        startActivityForResult(android.content.Intent(android.content.Intent.ACTION_OPEN_DOCUMENT).apply {
            addCategory(android.content.Intent.CATEGORY_OPENABLE); type = "*/*"
            putExtra(android.content.Intent.EXTRA_ALLOW_MULTIPLE, true)
        }, PICK_C64)
    }

    private fun addC64(uris: List<android.net.Uri>) {
        paused = true
        val dlg = AlertDialog.Builder(this).setTitle("Adding...").setMessage("Copying").setCancelable(false).show()
        Thread {
            val res = runCatching { uris.flatMap { u -> contentResolver.openInputStream(u)?.use { c64Games.add(nameOfUri(u), it) } ?: emptyList() }.distinct() }
            runOnUiThread {
                if (isFinishing || isDestroyed) return@runOnUiThread
                dlg.dismiss()
                paused = false
                val got = res.getOrNull()
                val games = got?.mapNotNull { c64Games.find(it) }?.distinctBy { it.title } ?: emptyList()
                if (got == null) Toast.makeText(this, "Couldn't add that: ${res.exceptionOrNull()?.message}", Toast.LENGTH_LONG).show()
                else if (games.isEmpty()) Toast.makeText(this, "No Commodore ${if (c128) "128" else "64"} games in there. Disks: .d64 .g64 .d71 .d81, tapes: .tap .t64, cartridges: .crt, programs: .prg", Toast.LENGTH_LONG).show()
                else if (games.size == 1) playC64(games[0])
                else { Toast.makeText(this, "${games.size} games added", Toast.LENGTH_SHORT).show(); showC64Games() }
            }
        }.start()
    }

    // ---- BeOS: its PC's hard disk, made from the user's CD, and the files that go into it ----
    private val PICK_BEOS_CD = 77
    private val PICK_PLATO = 87
    private val PICK_BEOS_FILES = 78
    private val PICK_BEOS_DISC = 79
    /** the same PC with FreeBSD on it */
    private val bsd get() = machine.id == "freebsd"
    private val pcSystem get() = if (bsd) "FreeBSD" else "BeOS"
    private val beosDir by lazy { java.io.File(filesDir, machine.id).apply { mkdirs() } }
    private val beosHd get() = java.io.File(beosDir, "${machine.id}.hd")
    private val beosBoot get() = java.io.File(beosDir, "start.img")
    private val BEOS_SPEEDS = arrayOf<CharSequence>("Pentium 100 MHz", "Pentium MMX 166 MHz", "Pentium MMX 200 MHz", "Pentium MMX 233 MHz")
    private val BEOS_RAM = arrayOf<CharSequence>("64 MB", "128 MB", "256 MB")
    private val BEOS_TOUCH = arrayOf<CharSequence>("The pointer goes where you touch", "Trackpad: slide to push the pointer")

    private fun nameOfUri(u: android.net.Uri): String = contentResolver.query(u, arrayOf(android.provider.OpenableColumns.DISPLAY_NAME), null, null, null)?.use {
        if (it.moveToFirst()) it.getString(0) else null
    } ?: "file"

    // ---- PLATO: the mainframe in its own process (PlatoHost.kt) and what the terminal does with it ----
    @Volatile private var platoState = 0
    private var platoBound = false
    private var platoReady = false
    private var platoShown = ""
    private var platoLesson: PlatoHost.Lesson? = null
    private val platoHere get() = android.os.Process.is64Bit()
    private val platoCyber1 get() = !platoHere || getSharedPreferences("settings", MODE_PRIVATE).getInt("plato_host", 0) == 1
    private val platoLink = object : android.content.ServiceConnection {
        override fun onServiceConnected(n: android.content.ComponentName?, b: android.os.IBinder?) {}
        // its process ended (an earlier one that was still stopping, or the phone took it): it is started again by itself
        override fun onServiceDisconnected(n: android.content.ComponentName?) { platoReady = false; platoShown = "" }
    }
    private val platoTick = object : Runnable {
        override fun run() {
            if (plato == null || isFinishing || isDestroyed) return
            if (platoBound && !platoReady) {
                val st = PlatoHost.status(this@EmulatorActivity)
                val say = when {
                    st == "ready" -> { platoReady = true; runPlato(); "" }
                    st.startsWith("error ") -> "\n" + st.removePrefix("error ").chunked(60).joinToString("\n")
                    else -> {
                        val f = st.split(' '); val sec = f.getOrNull(2)?.toIntOrNull() ?: 0
                        "\nSTARTING THE MAINFRAME\n\n" + (if (f.getOrNull(1) == "1") "The system is up. Starting PLATO ..." else "Loading the NOS operating system ...") +
                            "\n\n%d:%02d   (this takes a few minutes)".format(sec / 60, sec % 60) + (platoLesson?.let { "\n\nNext: ${it.title}" } ?: "\n\nTap GAMES to choose what to play.")
                    }
                }
                if (say.isNotEmpty() && say != platoShown) { platoShown = say; synchronized(coreLock) { Native.mediaInsert(handle, 2, say) } }
            }
            window.decorView.postDelayed(this, 500)
        }
    }

    private fun startPlato() {
        if (platoCyber1) { dialCyber1(); return }
        if (!PlatoHost.installed(this)) {
            synchronized(coreLock) { Native.mediaInsert(handle, 2, "\nPLATO\n\nThe mainframe's system isn't here yet.\nTap MENU to add it.") }
            plato?.postDelayed({ if (!isFinishing) askPlato() }, 400)
            return
        }
        if (!platoBound) {
            PlatoHost.clearStatus(this)
            platoReady = false; platoShown = ""
            platoBound = bindService(android.content.Intent(this, PlatoHostService::class.java), platoLink, BIND_AUTO_CREATE)
            window.addFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            window.decorView.removeCallbacks(platoTick); platoTick.run()
        }
    }

    private fun stopPlato() {
        window.decorView.removeCallbacks(platoTick)
        if (platoBound) { platoBound = false; platoReady = false; runCatching { unbindService(platoLink) } }
    }

    private fun runPlato() { synchronized(coreLock) { Native.mediaInsert(handle, 1, PlatoHost.script(platoLesson?.file)) } }

    private fun dialCyber1() {
        Thread {
            val err = synchronized(coreLock) { if (handle != 0L) Native.mediaInsert(handle, 0, "cyberserv.org:8005") else null }
            if (err != null) runOnUiThread { Toast.makeText(this, "Cyber1: $err", Toast.LENGTH_LONG).show() }
        }.start()
    }

    private fun askPlato() {
        paused = true
        AlertDialog.Builder(this)
            .setTitle("Add the PLATO system")
            .setMessage("Pick nos287rtr-full-865.zip: the ready-to-run NOS 2.8.7 system with CYBIS (PLATO) that DtCyber's installer downloads (650 MB). It takes about 730 MB on the phone, and a few minutes to unpack.")
            .setPositiveButton("Pick the file") { _, _ -> pickBeos(PICK_PLATO, false) }
            .setNegativeButton("Not now") { _, _ -> paused = false }
            .setOnCancelListener { paused = false }
            .show()
    }

    private fun addPlato(u: android.net.Uri) {
        val read = java.util.concurrent.atomic.AtomicLong()
        if (filesDir.usableSpace < 1_100_000_000L) {
            paused = false
            AlertDialog.Builder(this).setTitle("Not enough room").setMessage("PLATO needs about 1.1 GB free: 730 MB for the system, the rest for what you do on it.").setPositiveButton("OK", null).show()
            return
        }
        beosWork("Unpacking the mainframe", { "${read.get() / 1_000_000} MB read" }, { PlatoHost.install(this, u, read) }) { startPlato() }
    }

    private fun showPlatoLessons() {
        if (platoCyber1) { Toast.makeText(this, "On Cyber1 you choose lessons on the screen, after signing on", Toast.LENGTH_LONG).show(); return }
        if (!PlatoHost.installed(this)) { askPlato(); return }
        val all = PlatoHost.lessons(this)
        paused = true
        val box = android.widget.LinearLayout(this).apply { orientation = android.widget.LinearLayout.VERTICAL; setPadding(40, 8, 40, 0) }
        val find = android.widget.EditText(this).apply { hint = "Search ${all.size} games and lessons"; isSingleLine = true }
        val list = android.widget.ListView(this)
        box.addView(find); box.addView(list, android.widget.LinearLayout.LayoutParams(-1, 0, 1f))
        var shown = all
        fun fill() {
            val q = find.text.toString().trim().lowercase()
            shown = if (q.isEmpty()) all else all.filter { it.title.lowercase().contains(q) || it.group.lowercase().contains(q) || it.file.contains(q) }
            list.adapter = android.widget.ArrayAdapter(this, android.R.layout.simple_list_item_1, shown.map { "${it.title}\n${it.group}" })
        }
        fill()
        find.addTextChangedListener(object : android.text.TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
            override fun onTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
            override fun afterTextChanged(s: android.text.Editable?) { fill() }
        })
        val dlg = AlertDialog.Builder(this).setTitle("PLATO").setView(box).setNegativeButton("Close") { _, _ -> paused = false }.setOnCancelListener { paused = false }.show()
        list.setOnItemClickListener { _, _, i, _ ->
            dlg.dismiss(); paused = false
            platoLesson = shown[i]; platoShown = ""
            if (platoReady) runPlato() else startPlato()
        }
    }

    private fun platoMenu(items: MutableList<Pair<String, () -> Unit>>) {
        val prefs = getSharedPreferences("settings", MODE_PRIVATE)
        items += "Games and lessons..." to { showPlatoLessons() }
        val orange = prefs.getBoolean("plato_plasma", false)
        items += (if (orange) "Screen: orange plasma, like the PLATO V (tap for colour)" else "Screen: colour (tap for the PLATO V's orange plasma)") to {
            prefs.edit().putBoolean("plato_plasma", !orange).apply(); plato?.plasma = !orange
        }
        if (platoCyber1) items += "Connect to Cyber1 again" to { dialCyber1() }
        else if (platoReady) items += "Sign on again" to { platoLesson = null; runPlato() }
        if (platoHere) items += (if (platoCyber1) "System: Cyber1, online (tap for this phone's)" else "System: this phone's (tap for Cyber1, online: needs your own account)") to {
            val on = !platoCyber1
            prefs.edit().putInt("plato_host", if (on) 1 else 0).apply()
            stopPlato()
            synchronized(coreLock) { Native.mediaInsert(handle, 0, "") }
            startPlato()
        }
        if (!platoCyber1 && !PlatoHost.installed(this)) items += "Add the PLATO system (.zip)..." to { askPlato() }
        if (!platoCyber1 && PlatoHost.installed(this)) items += "Delete the PLATO system..." to {
            paused = true
            AlertDialog.Builder(this)
                .setTitle("Delete the PLATO system?")
                .setMessage("Its disks go, with your characters and scores. You'll need nos287rtr-full-865.zip to add it again.")
                .setPositiveButton("Delete") { _, _ -> stopPlato(); beosWork("Deleting", { "One moment" }, { Thread.sleep(6000); PlatoHost.remove(this); null }) { finish() } }
                .setNegativeButton("Keep it") { _, _ -> paused = false }
                .setOnCancelListener { paused = false }
                .show()
        }
    }

    private fun showBeosFiles() {
        val items = ArrayList<Pair<String, () -> Unit>>()
        if (!beosHd.exists()) {
            paused = true
            AlertDialog.Builder(this)
                .setTitle(if (bsd) "Add FreeBSD's disc" else "Add your BeOS CD")
                .setMessage(if (bsd) "Pick disc 2 of FreeBSD 4.11 for PCs: 4.11-RELEASE-i386-disc2.iso, or a .zip of it. It's free, from archive.freebsd.org: old-releases, i386, ISO-IMAGES, 4.11.\n\nPocketPlug makes the PC's hard disk from it, with 600 MB of free space (it only takes up what FreeBSD uses). That takes a minute and needs about 750 MB free for a moment." else "Pick the image of your BeOS 5 (or 4.5) CD: an .iso, .img, .image or .bin, or a .zip of it. If the .zip is in parts (.z01, .z02 ... .zip), pick all the parts together.\n\nPocketPlug makes the PC's hard disk from it, with 1.7 GB of free space (it only takes up what BeOS uses). That takes a minute or two and needs about 1.5 GB free for a moment.")
                .setPositiveButton("Pick the file") { _, _ -> pickBeos(PICK_BEOS_CD, true) }
                .setNegativeButton("Not now") { _, _ -> paused = false }
                .setOnCancelListener { paused = false }
                .show()
            return
        }
        items += (if (bsd) "Hand files over on a CD..." else "Put games and files into BeOS (.zip ...)...") to { pickBeos(PICK_BEOS_FILES, true) }
        items += "Put in a CD image (.iso .bin ...)..." to { pickBeos(PICK_BEOS_DISC, false) }
        if (beos?.discIn == true) items += "Take out the CD" to { synchronized(coreLock) { Native.mediaEject(handle, 3) }; beos?.discIn = false }
        items += "Start over with a fresh $pcSystem..." to {
            paused = true
            AlertDialog.Builder(this)
                .setTitle("Delete this $pcSystem?")
                .setMessage("The PC's hard disk goes, with every game and file you put on it. You'll need your $pcSystem CD image to make a new one.")
                .setPositiveButton("Delete") { _, _ ->
                    beosHd.delete(); beosBoot.delete()
                    Toast.makeText(this, "Deleted. Open $pcSystem again to add your CD.", Toast.LENGTH_LONG).show()
                    finish()
                }
                .setNegativeButton("Keep it") { _, _ -> paused = false }
                .setOnCancelListener { paused = false }
                .show()
        }
        townsMenu(pcSystem, items)
    }

    private fun pickBeos(code: Int, many: Boolean) {
        paused = true
        startActivityForResult(android.content.Intent(android.content.Intent.ACTION_OPEN_DOCUMENT).apply {
            addCategory(android.content.Intent.CATEGORY_OPENABLE); type = "*/*"
            putExtra(android.content.Intent.EXTRA_ALLOW_MULTIPLE, many)
        }, code)
    }

    /** Runs [work] off the main thread behind a dialog; it returns the error, or null */
    private fun beosWork(title: String, progress: () -> String, work: () -> String?, done: () -> Unit) {
        paused = true
        val dlg = AlertDialog.Builder(this).setTitle(title).setMessage(progress()).setCancelable(false).show()
        window.addFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        val tick = object : Runnable { override fun run() { if (dlg.isShowing) { dlg.setMessage(progress()); window.decorView.postDelayed(this, 300) } } }
        tick.run()
        Thread {
            val err = try { work() } catch (e: Exception) { e.message ?: "It couldn't be read" }
            runOnUiThread {
                if (isFinishing || isDestroyed) return@runOnUiThread
                dlg.dismiss()
                paused = false
                if (err != null) AlertDialog.Builder(this).setTitle("That didn't work").setMessage(err).setPositiveButton("OK", null).show() else done()
            }
        }.start()
    }

    /** the user's BeOS CD: copied (out of its .zip), then made into the hard disk */
    private fun addBeosCd(uris: List<android.net.Uri>) {
        val temp = java.io.File(beosDir, "adding.img")
        val copied = java.util.concurrent.atomic.AtomicLong()
        var step = 0
        beosWork("Making $pcSystem's hard disk", { if (step == 0) "Copying: ${copied.get() / 1_000_000} MB" else "Building: ${Native.beosProgress()}%" }, {
            try {
                BeosImport.copyDisc(this, uris.map { it to nameOfUri(it) }, temp, copied)
                step = 1
                val fresh = java.io.File(beosDir, "beos.new")
                (if (bsd) Native.freebsdDisk(temp.absolutePath, fresh.absolutePath) else Native.beosDisk(temp.absolutePath, fresh.absolutePath, beosBoot.absolutePath, 2000))
                    ?: if (fresh.renameTo(beosHd)) null else "No room on the phone"
            } finally { temp.delete() }
        }) {
            synchronized(coreLock) {
                if (!bsd) Native.mediaInsert(handle, 0, beosBoot.absolutePath)
                Native.mediaInsert(handle, 2, beosHd.absolutePath)
            }
            Toast.makeText(this, "$pcSystem is starting", Toast.LENGTH_SHORT).show()
        }
    }

    private fun addBeosFiles(uris: List<android.net.Uri>) {
        val dir = java.io.File(beosDir, "put")
        val copied = java.util.concurrent.atomic.AtomicLong()
        beosWork(if (bsd) "Putting the files on a CD" else "Putting files into BeOS", { "Copying: ${copied.get() / 1_000_000} MB" }, {
            dir.deleteRecursively(); dir.mkdirs()
            for (u in uris) BeosImport.copyFile(this, u, java.io.File(dir, TownsDisks.clean(nameOfUri(u))), copied)
            val err = synchronized(coreLock) { Native.mediaInsert(handle, 4, dir.absolutePath) }
            dir.deleteRecursively()
            err
        }) {
            beos?.discIn = true
            Toast.makeText(this, if (bsd) "The CD is in. Type mount /cdrom, then ls /cdrom" else "BeOS is unpacking them into the Games folder on its desktop", Toast.LENGTH_LONG).show()
        }
    }

    private fun putBeosDisc(uri: android.net.Uri) {
        val copied = java.util.concurrent.atomic.AtomicLong()
        val name = nameOfUri(uri)
        val to = java.io.File(beosDir, "cd." + TownsDisks.ext(name).ifEmpty { "iso" })
        beosWork("Adding the CD", { "Copying: ${copied.get() / 1_000_000} MB" }, {
            synchronized(coreLock) { Native.mediaEject(handle, 3) }
            beosDir.listFiles()?.filter { it.name.startsWith("cd.") }?.forEach { it.delete() }
            BeosImport.copyFile(this, uri, to, copied)
            synchronized(coreLock) { Native.mediaInsert(handle, 3, to.absolutePath) }
        }) {
            beos?.discIn = true
            Toast.makeText(this, if (bsd) "The CD is in. Type mount /cdrom, then ls /cdrom" else "The CD is in. In BeOS: hold a finger on the desktop, then Mount.", Toast.LENGTH_LONG).show()
        }
    }

    // ---- Apple II: disks ----
    private val A2_MONITORS = arrayOf<CharSequence>("Colour", "Colour (RGB card)", "Colour monitor", "Colour TV", "Black & white TV", "Amber", "Green", "White")
    private fun apple2Dir() = java.io.File(filesDir, "apple2").apply { mkdirs() }
    /** Disks run from a copy in apple2/work, so a game that saves to its disk never changes the file in the list. */
    private fun apple2Work(f: java.io.File): java.io.File {
        val w = java.io.File(apple2Dir(), "work").apply { mkdirs() }
        val c = java.io.File(w, f.name)
        if (!c.exists()) runCatching { f.copyTo(c) }
        return c
    }
    private val PICK_A2 = 65
    private val PICK_A2_D2 = 66

    private fun showApple2Menu() {
        paused = true
        val files = apple2Dir().listFiles()?.filter { it.isFile }?.sortedBy { it.name.lowercase() } ?: emptyList()
        val items = ArrayList<Pair<String, () -> Unit>>()
        items += "Load a disk (.dsk .do .po .nib .woz)..." to { pickAtari(PICK_A2) }
        for (f in files) items += "Boot ${f.nameWithoutExtension}" to { loadApple2(f, drive = 0, boot = true) }
        items += "Put a disk in drive 2..." to { pickAtari(PICK_A2_D2) }
        if (files.isNotEmpty()) items += "Swap: put a listed disk in drive 1 or 2..." to {
            paused = true
            AlertDialog.Builder(this)
                .setTitle("Which disk?")
                .setItems(files.map { it.nameWithoutExtension }.toTypedArray()) { _, w ->
                    AlertDialog.Builder(this)
                        .setTitle(files[w].nameWithoutExtension)
                        .setItems(arrayOf("Drive 1", "Drive 2")) { _, d -> paused = false; loadApple2(files[w], drive = d, boot = false) }
                        .setOnCancelListener { paused = false }
                        .show()
                }
                .setOnCancelListener { paused = false }
                .show()
        }
        items += "Eject the disks" to {
            synchronized(coreLock) { Native.mediaEject(handle, 0); Native.mediaEject(handle, 1) }
            prefs.edit().remove("a2_disk0").remove("a2_disk1").apply()
            apple2?.mediaLabel = null
        }
        if (files.isNotEmpty()) items += "Delete a disk from the list..." to {
            paused = true
            AlertDialog.Builder(this)
                .setTitle("Delete which disk? (its saved changes go too)")
                .setItems(files.map { it.name }.toTypedArray()) { _, w ->
                    files[w].delete(); java.io.File(java.io.File(apple2Dir(), "work"), files[w].name).delete(); paused = false
                }
                .setOnCancelListener { paused = false }
                .show()
        }
        AlertDialog.Builder(this)
            .setTitle("Disks")
            .setItems(items.map { it.first }.toTypedArray()) { _, which -> paused = false; items[which].second() }
            .setOnCancelListener { paused = false }
            .show()
    }

    private fun loadApple2(f: java.io.File, drive: Int, boot: Boolean) {
        val path = apple2Work(f).absolutePath + if (boot) "|boot" else ""
        val err = synchronized(coreLock) { Native.mediaInsert(handle, drive, path) }
        if (err != null) { Toast.makeText(this, err, Toast.LENGTH_LONG).show(); return }
        prefs.edit().putString("a2_disk$drive", f.name).apply()
        if (drive == 0) apple2?.mediaLabel = f.nameWithoutExtension
        // a boot starts a game; swapping disks mid-game keeps the one RetroAchievements identified
        if (drive == 0 && boot) raGameFile(f)
        Toast.makeText(this, if (boot) "Starting ${f.nameWithoutExtension}" else "${f.nameWithoutExtension} in drive ${drive + 1}", Toast.LENGTH_SHORT).show()
    }

    /** A real keyboard on the Apple II: the character it types; arrows and the gamepad go to the joystick. */
    private fun apple2PadBit(code: Int): Int = when (code) {
        KeyEvent.KEYCODE_DPAD_UP -> Apple2View.UP
        KeyEvent.KEYCODE_DPAD_DOWN -> Apple2View.DOWN
        KeyEvent.KEYCODE_DPAD_LEFT -> Apple2View.LEFT
        KeyEvent.KEYCODE_DPAD_RIGHT -> Apple2View.RIGHT
        KeyEvent.KEYCODE_BUTTON_A -> Apple2View.BTN0
        KeyEvent.KEYCODE_BUTTON_B -> Apple2View.BTN1
        else -> 0
    }
    private fun apple2Char(code: Int, e: KeyEvent): Int = when (code) {
        KeyEvent.KEYCODE_ENTER, KeyEvent.KEYCODE_NUMPAD_ENTER -> 0x0d
        KeyEvent.KEYCODE_DEL -> 0x08          // backspace moves left, as on the //e
        KeyEvent.KEYCODE_FORWARD_DEL -> 0x7f
        KeyEvent.KEYCODE_ESCAPE -> 0x1b
        KeyEvent.KEYCODE_TAB -> 0x09
        KeyEvent.KEYCODE_ALT_LEFT -> Apple2View.OPEN_APPLE
        KeyEvent.KEYCODE_ALT_RIGHT -> Apple2View.SOLID_APPLE
        KeyEvent.KEYCODE_BREAK -> if (e.isCtrlPressed) Apple2View.RESET else -1
        else -> {
            val u = e.getUnicodeChar(e.metaState and (KeyEvent.META_CTRL_MASK).inv())
            when {
                u <= 0 || u >= 0x80 -> -1
                e.isCtrlPressed && u.toChar().isLetter() -> u.toChar().uppercaseChar().code - 0x40
                else -> u
            }
        }
    }
    private fun applyApple2Pad() {
        setTouch(0, apple2Pad or apple2Ext)
        apple2?.externalMask = apple2Ext
    }

    // ---- BBC Micro family: discs and tapes ----
    private fun bbcStyle(m: MachineDef) = when (m.badge) {
        "m128", "mt", "m512", "met" -> BbcView.MODEL_MASTER
        "mc" -> BbcView.MODEL_COMPACT
        else -> BbcView.MODEL_MICRO
    }
    private fun bbcDir() = java.io.File(filesDir, "bbcmicro").apply { mkdirs() }
    private val PICK_BBC = 61
    private val PICK_BBC_D1 = 62
    private fun isBbcTape(f: java.io.File) = f.extension.lowercase() in setOf("uef", "csw")

    private fun showBbcMenu() {
        paused = true
        val files = bbcDir().listFiles()?.filter { it.isFile }?.sortedBy { it.name.lowercase() } ?: emptyList()
        val items = ArrayList<Pair<String, () -> Unit>>()
        val formats = when (bbcStyle(machine)) {
            BbcView.MODEL_COMPACT -> ".adf .adl"
            BbcView.MODEL_MASTER -> ".ssd .dsd .adf .adl .img .uef .csw"
            else -> ".ssd .dsd .uef .csw"
        }
        items += "Load a disc or tape ($formats)..." to { pickAtari(PICK_BBC) }
        for (f in files) items += "Load ${f.nameWithoutExtension}" to { loadBbc(f, boot = true, drive = 0) }
        items += "Put a disc in drive 1 (no restart)..." to { pickAtari(PICK_BBC_D1) }
        items += "Eject the discs" to {
            synchronized(coreLock) { Native.mediaEject(handle, 0); Native.mediaEject(handle, 1) }
            bbc?.mediaLabel = null
        }
        if (files.isNotEmpty()) items += "Delete a file from the list..." to {
            paused = true
            AlertDialog.Builder(this)
                .setTitle("Delete which file?")
                .setItems(files.map { it.name }.toTypedArray()) { _, w -> files[w].delete(); paused = false }
                .setOnCancelListener { paused = false }
                .show()
        }
        AlertDialog.Builder(this)
            .setTitle("Discs & tapes")
            .setItems(items.map { it.first }.toTypedArray()) { _, which -> paused = false; items[which].second() }
            .setOnCancelListener { paused = false }
            .show()
    }

    private fun loadBbc(f: java.io.File, boot: Boolean, drive: Int) {
        val tape = isBbcTape(f)
        val d = if (tape) 2 else drive
        val path = f.absolutePath + if (boot) "|boot" else ""
        val err = synchronized(coreLock) { Native.mediaInsert(handle, d, path) }
        if (err != null) { Toast.makeText(this, err, Toast.LENGTH_LONG).show(); return }
        if (drive == 0 || tape) bbc?.mediaLabel = f.nameWithoutExtension
        Toast.makeText(this, when {
            tape && boot -> "${f.nameWithoutExtension}: loading from tape (CHAIN\"\"), it takes a few minutes"
            boot -> "Starting ${f.nameWithoutExtension} (SHIFT+BREAK)"
            else -> "${f.nameWithoutExtension} in drive ${drive}"
        }, Toast.LENGTH_SHORT).show()
    }

    // ---- Acorn: floppies (.adf) and files copied into HostFS ----
    /** Archimedes operating systems per machine, in the core's order, and the default */
    private val archiOs: Map<String, Pair<List<String>, Int>> by lazy {
        val early = listOf("Arthur 0.30", "Arthur 1.20", "RISC OS 2.00", "RISC OS 2.01")
        val ro = listOf("RISC OS 2.00", "RISC OS 2.01", "RISC OS 3.00", "RISC OS 3.10", "RISC OS 3.11")
        mapOf(
            "aa305" to (early to 2), "aa310" to (early to 3), "aa440" to (early to 3),
            "aa4101" to (ro to 1), "aa540" to (ro.drop(1) to 3), "aa3000" to (ro to 4),
            "aa5000" to (ro.drop(2) to 2), "aa500" to (listOf("RISC OS 3.10", "RISC OS 2.00") to 0),
        )
    }

    /** Archimedes sold with less than 4 MB: their original memory */
    private val archiAsSold = mapOf(
        "aa305" to "512 KB", "aa310" to "1 MB", "aa4101" to "1 MB", "aa3000" to "1 MB",
        "aa3010" to "1 MB", "aa3010_de" to "1 MB", "aa3020" to "2 MB", "aa4000" to "2 MB", "aa4" to "2 MB",
    )

    private fun acornDir() = java.io.File(filesDir, "acorn").apply { mkdirs() }

    private fun showAcornMenu() {
        paused = true
        val floppies = acornDir().listFiles()?.filter { it.isFile }?.sortedBy { it.name.lowercase() } ?: emptyList()
        val items = ArrayList<Pair<String, () -> Unit>>()
        items += "Insert a floppy image (.adf)..." to { pickAtari(PICK_ACORN_FLOPPY) }
        for (f in floppies) items += "Insert ${f.nameWithoutExtension}" to { insertAcornFloppy(f) }
        items += "Eject the floppy" to {
            synchronized(coreLock) { Native.mediaEject(handle, 0) }
            acorn?.floppyLabel = null
        }
        items += "Copy a file into HostFS..." to { pickAtari(PICK_ACORN_HOSTFS) }
        if (floppies.isNotEmpty()) items += "Delete a floppy from the list..." to {
            paused = true
            AlertDialog.Builder(this)
                .setTitle("Delete which floppy?")
                .setItems(floppies.map { it.name }.toTypedArray()) { _, w -> floppies[w].delete(); paused = false }
                .setOnCancelListener { paused = false }
                .show()
        }
        AlertDialog.Builder(this)
            .setTitle("Disks & files")
            .setItems(items.map { it.first }.toTypedArray()) { _, which -> paused = false; items[which].second() }
            .setOnCancelListener { paused = false }
            .show()
    }

    private fun insertAcornFloppy(f: java.io.File) {
        val err = synchronized(coreLock) { Native.mediaInsert(handle, 0, f.absolutePath) }
        if (err != null) { Toast.makeText(this, err, Toast.LENGTH_LONG).show(); return }
        acorn?.floppyLabel = f.nameWithoutExtension
    }

    // ---- Zodiac: the SD card ----
    private val PICK_ZODIAC = 60
    private val PICK_DS_SAVE = 71
    private val EXPORT_DS_SAVE = 72
    private fun zodiacCard() = java.io.File(diskDir(), "sdcard.img")
    /** A disk picked in the machine list's games, booted at power on. */
    private fun startDisk(): java.io.File? = intent.getStringExtra("disk")?.let { java.io.File(it) }?.takeIf { it.exists() }

    private fun showZodiacCardMenu() {
        paused = true
        val items = arrayOf("Add games or files (.prc, .pdb, .zip)...", "Erase the card")
        AlertDialog.Builder(this)
            .setTitle("SD card")
            .setItems(items) { _, which ->
                when (which) {
                    0 -> {
                        val i = android.content.Intent(android.content.Intent.ACTION_OPEN_DOCUMENT).apply {
                            addCategory(android.content.Intent.CATEGORY_OPENABLE); type = "*/*"
                            putExtra(android.content.Intent.EXTRA_ALLOW_MULTIPLE, true)
                        }
                        startActivityForResult(i, PICK_ZODIAC)
                    }
                    1 -> AlertDialog.Builder(this)
                        .setMessage("Erase the SD card? Everything on it is lost.")
                        .setPositiveButton("Erase") { _, _ ->
                            synchronized(coreLock) {
                                zodiacCard().delete()
                                GameLibrary.zodiacClear(this, machine)
                                Native.mediaEject(handle, 0)
                                Native.mediaInsert(handle, 0, zodiacCard().absolutePath)
                                Native.mediaSave(handle, 0, zodiacCard().absolutePath)
                            }
                            paused = false
                        }
                        .setNegativeButton("Cancel") { _, _ -> paused = false }
                        .setOnCancelListener { paused = false }
                        .show()
                }
            }
            .setOnCancelListener { paused = false }
            .show()
    }

    /** Copies picked files onto the card: Palm files go to /PALM/Launcher; a zip is unpacked,
     *  following a Zodiac "SimpleInstaller" .ini when it has one. */
    private fun addToZodiacCard(uris: List<android.net.Uri>) {
        addToZodiacCardFiles(uris.map { uri ->
            var name = "file"
            contentResolver.query(uri, arrayOf(android.provider.OpenableColumns.DISPLAY_NAME), null, null, null)?.use {
                if (it.moveToFirst()) name = it.getString(0) ?: name
            }
            name to { contentResolver.openInputStream(uri) }
        })
    }

    /** false if something couldn't go on the card */
    private fun addToZodiacCardFiles(sources: List<Pair<String, () -> java.io.InputStream?>>): Boolean {
        val tmpDir = java.io.File(cacheDir, "zodcard").apply { deleteRecursively(); mkdirs() }
        val adds = mutableListOf<Pair<java.io.File, String?>>()   // file, path on the card (null: by type)
        var n = 0
        for ((name, open) in sources) {
            val safe = name.replace(Regex("[^A-Za-z0-9._ ,()-]"), "_").ifEmpty { "file" }
            if (safe.endsWith(".zip", true)) {
                val dir = java.io.File(tmpDir, "z${n++}").apply { mkdirs() }
                val files = mutableMapOf<String, java.io.File>()      // zip path (lower case, '/') -> file
                val paths = mutableMapOf<String, String>()            // lower case -> as in the zip
                open()?.use { ins ->
                    java.util.zip.ZipInputStream(ins).use { zip ->
                        while (true) {
                            val e = zip.nextEntry ?: break
                            if (e.isDirectory || e.name.contains("..")) continue
                            // zips made on a Mac carry Finder files ("._name.prc" copies, .DS_Store): not for the card
                            val base = e.name.replace('\\', '/').substringAfterLast('/')
                            if (e.name.replace('\\', '/').contains("__MACOSX/") || base.startsWith("._") || base == ".DS_Store") continue
                            val f = java.io.File(dir, e.name).apply { parentFile?.mkdirs() }
                            f.outputStream().use { zip.copyTo(it) }
                            val p = e.name.replace('\\', '/')
                            files[p.lowercase()] = f
                            paths[p.lowercase()] = p
                        }
                    }
                }
                val ini = files.entries.firstOrNull { it.key.endsWith(".ini") && it.value.readText().contains("[SimpleInstaller]") }
                if (ini != null) {
                    // [PalmFileN] Source=dir\file, Target=RAM|CARD, Folder=PALM\programs\...
                    val base = ini.key.substringBeforeLast('/', "")
                    var src: String? = null; var target: String? = null; var folder: String? = null
                    fun flush() {
                        val s = src ?: return
                        val key = (if (base.isEmpty()) "" else "$base/") + s.replace('\\', '/').lowercase()
                        val f = files[key]
                        if (f != null) {
                            val dest = if (target.equals("CARD", true) && folder != null)
                                "/" + folder!!.replace('\\', '/').trim('/') + "/" + f.name else null
                            adds += f to dest
                        }
                        src = null; target = null; folder = null
                    }
                    for (line in ini.value.readLines()) {
                        val l = line.trim()
                        if (l.startsWith("[")) { flush(); continue }
                        val k = l.substringBefore('=').trim().lowercase(); val v = l.substringAfter('=', "").trim()
                        when (k) { "source" -> src = v; "target" -> target = v; "folder" -> folder = v }
                    }
                    flush()
                } else {
                    // Palm files by type; anything else keeps its place in the zip
                    for ((path, f) in files) {
                        val ext = f.extension.lowercase()
                        if (ext == "prc" || ext == "pdb" || ext == "pqa") adds += f to null
                        else if (ext != "txt" && ext != "exe" && ext != "ini" && ext != "html" && ext != "htm" && ext != "pdf")
                            adds += f to "/" + (paths[path] ?: path)
                    }
                }
            } else {
                val f = java.io.File(java.io.File(tmpDir, "f${n++}").apply { mkdirs() }, safe)
                open()?.use { ins -> f.outputStream().use { ins.copyTo(it) } }
                adds += f to null
            }
        }
        var ok = 0; var err: String? = null
        synchronized(coreLock) {
            for ((f, dest) in adds) {
                val e = Native.mediaInsert(handle, 1, if (dest == null) f.absolutePath else f.absolutePath + "|" + dest)
                if (e == null) ok++ else { err = e; break }
                if (f.extension.equals("prc", true)) {
                    val head = runCatching { f.inputStream().use { i -> ByteArray(78).also { i.read(it) } } }.getOrNull()
                    if (head != null && GameLibrary.palmType(head) == "appl")
                        GameLibrary.zodiacAdd(this, machine, GameLibrary.palmName(head) ?: f.nameWithoutExtension, f.name)
                }
            }
            Native.mediaSave(handle, 0, zodiacCard().absolutePath)
        }
        tmpDir.deleteRecursively()
        Toast.makeText(this, when {
            err != null && ok > 0 -> "Copied $ok file${if (ok == 1) "" else "s"} to the card, then: $err"
            err != null -> err
            ok == 0 -> "Nothing to add"
            else -> "Copied $ok file${if (ok == 1) "" else "s"} to the card"
        }, Toast.LENGTH_LONG).show()
        return err == null
    }

    private val PICK_ACORN_FLOPPY = 46
    private val PICK_ACORN_HOSTFS = 47

    private val PICK_ADAM = 48

    // ---- BK: .bin programs, loaded into memory and started (drive 2) ----
    private val PICK_BK = 63
    private fun bkDir() = java.io.File(filesDir, "bk").apply { mkdirs() }
    private fun showBkMenu() {
        paused = true
        val files = bkDir().listFiles()?.filter { it.isFile }?.sortedBy { it.name.lowercase() } ?: emptyList()
        val items = ArrayList<Pair<String, () -> Unit>>()
        items += "Add a program (.bin)..." to {
            startActivityForResult(android.content.Intent(android.content.Intent.ACTION_OPEN_DOCUMENT).apply {
                addCategory(android.content.Intent.CATEGORY_OPENABLE); type = "*/*"
            }, PICK_BK)
        }
        for (f in files) items += "Run: ${f.nameWithoutExtension}" to { loadBkProgram(f) }
        if (files.isNotEmpty()) items += "Delete a program from the list..." to {
            paused = true
            AlertDialog.Builder(this)
                .setTitle("Delete which program?")
                .setItems(files.map { it.name }.toTypedArray()) { _, w -> files[w].delete(); paused = false }
                .setOnCancelListener { paused = false }
                .show()
        }
        AlertDialog.Builder(this)
            .setTitle("Programs")
            .setItems(items.map { it.first }.toTypedArray()) { _, which -> paused = false; items[which].second() }
            .setOnCancelListener { paused = false }
            .show()
    }
    private fun loadBkProgram(f: java.io.File) {
        val err = synchronized(coreLock) { Native.mediaInsert(handle, 2, f.absolutePath) }
        if (err != null) { Toast.makeText(this, err, Toast.LENGTH_LONG).show(); return }
        workstation?.floppyLabel = f.nameWithoutExtension
        Toast.makeText(this, "${f.nameWithoutExtension} loaded and started", Toast.LENGTH_SHORT).show()
    }

    // ---- ADAM: disks (.dsk) and ColecoVision cartridges; tapes to come ----
    private fun adamDir() = java.io.File(filesDir, "adam").apply { mkdirs() }
    private var adamCart: java.io.File? = null
    private var adamDisk: java.io.File? = null
    private fun isAdamDisk(f: java.io.File) = f.extension.equals("dsk", true)

    private fun showAdamMenu() {
        paused = true
        val files = adamDir().listFiles()?.filter { it.isFile }?.sortedBy { it.name.lowercase() } ?: emptyList()
        val items = ArrayList<Pair<String, () -> Unit>>()
        val cartsOnly = machine.skin == Skin.BIT90
        items += (if (cartsOnly) "Add a ColecoVision cartridge (.col .rom .bin)..." else "Add a disk (.dsk) or cartridge (.col .rom .bin)...") to {
            startActivityForResult(android.content.Intent(android.content.Intent.ACTION_OPEN_DOCUMENT).apply {
                addCategory(android.content.Intent.CATEGORY_OPENABLE); type = "*/*"
            }, PICK_ADAM)
        }
        if (!cartsOnly) for (f in files.filter { isAdamDisk(it) }) items += "Disk: ${f.nameWithoutExtension}" to { loadAdamDisk(f, restart = true) }
        for (f in files.filter { !isAdamDisk(it) }) items += "Cartridge: ${f.nameWithoutExtension}" to { loadAdamCart(f) }
        if (adamDisk != null) items += "Eject the disk" to {
            saveDisks()
            synchronized(coreLock) { Native.mediaEject(handle, 0) }
            adamDisk = null; updateAdamLabel()
        }
        if (adamCart != null) items += "Pull the cartridge out (back to the computer)" to {
            synchronized(coreLock) { Native.mediaEject(handle, 2) }
            adamCart = null; adam?.showPad = false; updateAdamLabel()
        }
        if (files.isNotEmpty()) items += "Delete a file from the list..." to {
            paused = true
            AlertDialog.Builder(this)
                .setTitle("Delete which file?")
                .setItems(files.map { it.name }.toTypedArray()) { _, w -> files[w].delete(); paused = false }
                .setOnCancelListener { paused = false }
                .show()
        }
        AlertDialog.Builder(this)
            .setTitle("Disks & cartridges")
            .setItems(items.map { it.first }.toTypedArray()) { _, which -> paused = false; items[which].second() }
            .setOnCancelListener { paused = false }
            .show()
    }

    private fun updateAdamLabel() {
        adam?.mediaLabel = listOfNotNull(adamDisk?.nameWithoutExtension, adamCart?.nameWithoutExtension).joinToString(" · ").ifEmpty { null }
    }

    /** A disk goes in drive 1; the computer restarts to boot it (as pulling the reset switch would). */
    private fun loadAdamDisk(f: java.io.File, restart: Boolean) {
        saveDisks()
        val err = synchronized(coreLock) { Native.mediaInsert(handle, 0, f.absolutePath) }
        if (err != null) { Toast.makeText(this, err, Toast.LENGTH_LONG).show(); return }
        adamDisk = f
        if (restart && adamCart == null) synchronized(coreLock) { Native.reset(handle) }
        updateAdamLabel()
        Toast.makeText(this, "${f.nameWithoutExtension} is in the disk drive" + if (restart && adamCart == null) "; restarting" else "", Toast.LENGTH_SHORT).show()
    }

    private fun loadAdamCart(f: java.io.File) {
        val err = synchronized(coreLock) { Native.mediaInsert(handle, 2, f.absolutePath) }
        if (err != null) { Toast.makeText(this, err, Toast.LENGTH_LONG).show(); return }
        adamCart = f
        updateAdamLabel()
        adam?.showPad = true
    }

    // ADAM keyboard matrix codes (row * 8 + bit, as MAME's adam_kb)
    // ---- Altair: terminal keys from a hardware keyboard (ASCII), disks, programs ----
    private fun altairKey(code: Int, e: KeyEvent): IntArray {
        val vt = altair?.vtMode == 0
        fun arrow(c: Char, adm: Int) = if (vt) intArrayOf(27, '['.code, c.code) else intArrayOf(adm)
        return when (code) {
            KeyEvent.KEYCODE_ENTER, KeyEvent.KEYCODE_NUMPAD_ENTER -> intArrayOf(13)
            KeyEvent.KEYCODE_DEL -> intArrayOf(8)
            KeyEvent.KEYCODE_FORWARD_DEL -> intArrayOf(127)
            KeyEvent.KEYCODE_ESCAPE -> intArrayOf(27)
            KeyEvent.KEYCODE_TAB -> intArrayOf(9)
            KeyEvent.KEYCODE_DPAD_UP -> arrow('A', 11)
            KeyEvent.KEYCODE_DPAD_DOWN -> arrow('B', 10)
            KeyEvent.KEYCODE_DPAD_RIGHT -> arrow('C', 12)
            KeyEvent.KEYCODE_DPAD_LEFT -> arrow('D', 8)
            else -> {
                val u = e.getUnicodeChar(e.metaState and KeyEvent.META_CTRL_MASK.inv())
                if (u <= 0 || u > 0x7e) intArrayOf()
                else if (e.isCtrlPressed && u.toChar().uppercaseChar() in '@'..'_') intArrayOf(u.toChar().uppercaseChar().code and 0x1f)
                else intArrayOf(u)
            }
        }
    }

    private val PICK_ALTAIR = 49
    private fun altairDir() = java.io.File(filesDir, "altair").apply { mkdirs() }
    private val altairDisk = arrayOfNulls<java.io.File>(2)

    private fun showAltairMenu() {
        paused = true
        val prefs = getSharedPreferences("settings", MODE_PRIVATE)
        val turnkey = machine.id == "al8800bt"
        val files = altairDir().listFiles()?.filter { it.isFile }?.sortedBy { it.name.lowercase() } ?: emptyList()
        val items = ArrayList<Pair<String, () -> Unit>>()
        items += "Add disk images (.dsk) or programs (.bin)..." to {
            startActivityForResult(android.content.Intent(android.content.Intent.ACTION_OPEN_DOCUMENT).apply {
                addCategory(android.content.Intent.CATEGORY_OPENABLE); type = "*/*"
            }, PICK_ALTAIR)
        }
        for (f in files.filter { it.extension.equals("dsk", true) }) items += "Disk: ${f.nameWithoutExtension}" to { pickAltairDrive(f) }
        for (f in files.filter { !it.extension.equals("dsk", true) }) items += "Program: ${f.nameWithoutExtension} (load at 0 and run)" to { loadAltairProgram(f) }
        if (!turnkey) items += "Kill the Bit (Dean McDaniel, 1975)" to {
            val f = java.io.File(cacheDir, "killbit.bin")
            f.writeBytes(byteArrayOf(0x21, 0, 0, 0x16, 0x80.toByte(), 0x01, 0x0e, 0, 0x1a, 0x1a, 0x1a, 0x1a, 0x09,
                0xd2.toByte(), 0x08, 0, 0xdb.toByte(), 0xff.toByte(), 0xaa.toByte(), 0x0f, 0x57, 0xc3.toByte(), 0x08, 0))
            loadAltairProgram(f, quiet = true)
            altair?.showTerminal = false
            Toast.makeText(this, "A lit bit runs along A15-A8. Flip the switch under it (then back) to kill it; a wrong switch adds a bit", Toast.LENGTH_LONG).show()
        }
        if (altairDisk[0] != null) items += "Boot from drive A" to { bootAltair() }
        for (d in 0 until 2) altairDisk[d]?.let { f ->
            items += "Eject ${'A' + d}: ${f.nameWithoutExtension}" to {
                saveDisks()
                synchronized(coreLock) { Native.mediaEject(handle, d) }
                altairDisk[d] = null; updateAltairLabels()
            }
        }
        val vt = prefs.getInt("altair_term", 0)
        items += (if (vt == 0) "Terminal codes: VT100 (tap for ADM-3A)" else "Terminal codes: ADM-3A (tap for VT100)") to {
            val n = 1 - vt
            prefs.edit().putInt("altair_term", n).apply()
            synchronized(coreLock) { Native.setOption(handle, 0, n) }
            altair?.vtMode = n
        }
        if (files.isNotEmpty()) items += "Delete a file from the list..." to {
            paused = true
            AlertDialog.Builder(this)
                .setTitle("Delete which file?")
                .setItems(files.map { it.name }.toTypedArray()) { _, w -> files[w].delete(); paused = false }
                .setOnCancelListener { paused = false }
                .show()
        }
        AlertDialog.Builder(this)
            .setTitle("Disks & programs")
            .setItems(items.map { it.first }.toTypedArray()) { _, which -> paused = false; items[which].second() }
            .setOnCancelListener { paused = false }
            .show()
    }

    private fun pickAltairDrive(f: java.io.File) {
        paused = true
        AlertDialog.Builder(this)
            .setTitle(f.nameWithoutExtension)
            .setItems(arrayOf("Drive A and boot it", "Drive A", "Drive B")) { _, w ->
                paused = false
                if (insertAltairDisk(f, if (w == 2) 1 else 0) && w == 0) bootAltair()
            }
            .setOnCancelListener { paused = false }
            .show()
    }

    private fun insertAltairDisk(f: java.io.File, drive: Int): Boolean {
        saveDisks()
        val err = synchronized(coreLock) { Native.mediaInsert(handle, drive, f.absolutePath) }
        if (err != null) { Toast.makeText(this, err, Toast.LENGTH_LONG).show(); return false }
        if (altairDisk[1 - drive]?.absolutePath == f.absolutePath) {
            synchronized(coreLock) { Native.mediaEject(handle, 1 - drive) }
            altairDisk[1 - drive] = null
        }
        altairDisk[drive] = f
        updateAltairLabels()
        return true
    }

    private fun updateAltairLabels() {
        altair?.diskLabels = arrayOf(altairDisk[0]?.nameWithoutExtension, altairDisk[1]?.nameWithoutExtension)
    }

    /** Turnkey: restart into the monitor and jump to the disk boot loader. Front panel: the boot loader
     *  PROM comes from the turnkey's ROM set, if it's been imported. */
    private fun bootAltair() {
        if (machine.id == "al8800bt") {
            synchronized(coreLock) { Native.reset(handle) }
            for (ch in "J177400 ") keyQueue.add(ch.code or 0x100)
            altair?.showTerminal = true
            return
        }
        val tk = Machines.byId("al8800bt")
        val rom = tk?.roms?.firstOrNull { it.name == "88dskrom.bin" }?.let { RomStore.romFile(this, tk, it) }
        if (rom == null || !rom.exists()) {
            Toast.makeText(this, "Booting disks needs the disk boot loader PROM: import the al8800bt (Turnkey) ROMs too", Toast.LENGTH_LONG).show()
            return
        }
        val err = synchronized(coreLock) { Native.mediaInsert(handle, 10, rom.absolutePath) }
        if (err != null) Toast.makeText(this, err, Toast.LENGTH_LONG).show()
        altair?.showTerminal = true
    }

    private fun loadAltairProgram(f: java.io.File, quiet: Boolean = false) {
        val err = synchronized(coreLock) { Native.mediaInsert(handle, 8, f.absolutePath) }
        if (err != null) { Toast.makeText(this, err, Toast.LENGTH_LONG).show(); return }
        if (!quiet) { altair?.showTerminal = true; Toast.makeText(this, "${f.nameWithoutExtension} is running from 0000", Toast.LENGTH_SHORT).show() }
    }

    // AIM 65 keyboard: row * 8 + bit of MAME's KEY.0-7
    private fun aimKey(code: Int): Int = when (code) {
        KeyEvent.KEYCODE_SPACE -> 0; KeyEvent.KEYCODE_PERIOD -> 2; KeyEvent.KEYCODE_M -> 3; KeyEvent.KEYCODE_B -> 4
        KeyEvent.KEYCODE_C -> 5; KeyEvent.KEYCODE_Z -> 6
        KeyEvent.KEYCODE_APOSTROPHE -> 9; KeyEvent.KEYCODE_L -> 10; KeyEvent.KEYCODE_J -> 11; KeyEvent.KEYCODE_G -> 12
        KeyEvent.KEYCODE_D -> 13; KeyEvent.KEYCODE_A -> 14
        KeyEvent.KEYCODE_SYSRQ, KeyEvent.KEYCODE_INSERT -> 17; KeyEvent.KEYCODE_P -> 18; KeyEvent.KEYCODE_I -> 19
        KeyEvent.KEYCODE_Y -> 20; KeyEvent.KEYCODE_R -> 21; KeyEvent.KEYCODE_W -> 22; KeyEvent.KEYCODE_ESCAPE -> 23
        KeyEvent.KEYCODE_ENTER -> 24; KeyEvent.KEYCODE_MINUS -> 26; KeyEvent.KEYCODE_O -> 27; KeyEvent.KEYCODE_U -> 28
        KeyEvent.KEYCODE_T -> 29; KeyEvent.KEYCODE_E -> 30; KeyEvent.KEYCODE_Q -> 31
        KeyEvent.KEYCODE_CTRL_LEFT, KeyEvent.KEYCODE_CTRL_RIGHT -> 32; KeyEvent.KEYCODE_SEMICOLON -> 50
        KeyEvent.KEYCODE_9 -> 35; KeyEvent.KEYCODE_7 -> 36; KeyEvent.KEYCODE_5 -> 37; KeyEvent.KEYCODE_3 -> 38
        KeyEvent.KEYCODE_1 -> 39; KeyEvent.KEYCODE_SHIFT_LEFT -> 40; KeyEvent.KEYCODE_0 -> 42; KeyEvent.KEYCODE_8 -> 43
        KeyEvent.KEYCODE_6 -> 44; KeyEvent.KEYCODE_4 -> 45; KeyEvent.KEYCODE_2 -> 46; KeyEvent.KEYCODE_F3 -> 47
        KeyEvent.KEYCODE_SHIFT_RIGHT -> 48; KeyEvent.KEYCODE_DEL, KeyEvent.KEYCODE_FORWARD_DEL -> 49
        KeyEvent.KEYCODE_K -> 51; KeyEvent.KEYCODE_H -> 52; KeyEvent.KEYCODE_F -> 53; KeyEvent.KEYCODE_S -> 54
        KeyEvent.KEYCODE_F2 -> 55; KeyEvent.KEYCODE_SLASH -> 58; KeyEvent.KEYCODE_COMMA -> 59; KeyEvent.KEYCODE_N -> 60
        KeyEvent.KEYCODE_V -> 61; KeyEvent.KEYCODE_X -> 62; KeyEvent.KEYCODE_F1 -> 63
        KeyEvent.KEYCODE_EQUALS -> 34   // the ':  *' key
        KeyEvent.KEYCODE_F4 -> 17       // PRINT
        else -> -1
    }

    private fun adamKey(code: Int): Int = when (code) {
        KeyEvent.KEYCODE_F7 -> 0
        in KeyEvent.KEYCODE_F1..KeyEvent.KEYCODE_F6 -> 1 + code - KeyEvent.KEYCODE_F1
        KeyEvent.KEYCODE_F8 -> 7
        in KeyEvent.KEYCODE_1..KeyEvent.KEYCODE_8 -> 8 + code - KeyEvent.KEYCODE_1
        KeyEvent.KEYCODE_TAB -> 16
        KeyEvent.KEYCODE_Q -> 17; KeyEvent.KEYCODE_W -> 18; KeyEvent.KEYCODE_E -> 19; KeyEvent.KEYCODE_R -> 20
        KeyEvent.KEYCODE_T -> 21; KeyEvent.KEYCODE_Y -> 22; KeyEvent.KEYCODE_U -> 23
        KeyEvent.KEYCODE_A -> 24; KeyEvent.KEYCODE_S -> 25; KeyEvent.KEYCODE_D -> 26; KeyEvent.KEYCODE_F -> 27
        KeyEvent.KEYCODE_G -> 28; KeyEvent.KEYCODE_H -> 29; KeyEvent.KEYCODE_J -> 30; KeyEvent.KEYCODE_K -> 31
        KeyEvent.KEYCODE_Z -> 32; KeyEvent.KEYCODE_X -> 33; KeyEvent.KEYCODE_C -> 34; KeyEvent.KEYCODE_V -> 35
        KeyEvent.KEYCODE_B -> 36; KeyEvent.KEYCODE_N -> 37; KeyEvent.KEYCODE_M -> 38; KeyEvent.KEYCODE_COMMA -> 39
        KeyEvent.KEYCODE_9 -> 40; KeyEvent.KEYCODE_0 -> 41; KeyEvent.KEYCODE_MINUS -> 42; KeyEvent.KEYCODE_EQUALS -> 43
        KeyEvent.KEYCODE_GRAVE -> 44; KeyEvent.KEYCODE_L -> 45; KeyEvent.KEYCODE_SEMICOLON -> 46; KeyEvent.KEYCODE_APOSTROPHE -> 47
        KeyEvent.KEYCODE_I -> 48; KeyEvent.KEYCODE_O -> 49; KeyEvent.KEYCODE_P -> 50
        KeyEvent.KEYCODE_LEFT_BRACKET -> 51; KeyEvent.KEYCODE_RIGHT_BRACKET -> 52
        KeyEvent.KEYCODE_PERIOD -> 53; KeyEvent.KEYCODE_SLASH -> 54; KeyEvent.KEYCODE_ENTER -> 55
        KeyEvent.KEYCODE_BACKSLASH -> 56; KeyEvent.KEYCODE_ESCAPE -> 57; KeyEvent.KEYCODE_SPACE -> 60
        KeyEvent.KEYCODE_INSERT -> 69; KeyEvent.KEYCODE_MOVE_HOME -> 96
        KeyEvent.KEYCODE_PAGE_UP -> 63; KeyEvent.KEYCODE_PAGE_DOWN -> 71; KeyEvent.KEYCODE_MOVE_END -> 70
        KeyEvent.KEYCODE_DPAD_UP -> 64; KeyEvent.KEYCODE_DPAD_RIGHT -> 65; KeyEvent.KEYCODE_DPAD_DOWN -> 66; KeyEvent.KEYCODE_DPAD_LEFT -> 67
        KeyEvent.KEYCODE_DEL -> 68; KeyEvent.KEYCODE_FORWARD_DEL -> 71
        KeyEvent.KEYCODE_CTRL_LEFT, KeyEvent.KEYCODE_CTRL_RIGHT -> 72
        KeyEvent.KEYCODE_SHIFT_LEFT, KeyEvent.KEYCODE_SHIFT_RIGHT -> 80
        KeyEvent.KEYCODE_CAPS_LOCK -> 88
        else -> -1
    }

    private val PICK_ATARI = 44
    private val PICK_ATARI_D1 = 45

    private val PICK_FLOPPY = 41
    private val IMPORT_HD = 42
    private val EXPORT_HD = 43

    private fun showDiskMenu() {
        paused = true
        val floppies = floppyDir().listFiles()?.filter { it.isFile }?.sortedBy { it.name.lowercase() } ?: emptyList()
        val items = ArrayList<Pair<String, () -> Unit>>()
        items += "Insert a floppy image (.imd / .img)..." to {
            val i = android.content.Intent(android.content.Intent.ACTION_OPEN_DOCUMENT).apply {
                addCategory(android.content.Intent.CATEGORY_OPENABLE); type = "*/*"
            }
            startActivityForResult(i, PICK_FLOPPY)
        }
        val cpm = machine.skin == Skin.CPM
        for (f in floppies) if (f != floppyFile && f != floppyFileB) items += (if (cpm) "Drive A: insert ${f.nameWithoutExtension}" else "Insert ${f.nameWithoutExtension}") to { insertFloppy(f) }
        if (floppyFile != null) items += (if (cpm) "Drive A: eject ${floppyFile?.nameWithoutExtension}" else "Eject ${floppyFile?.nameWithoutExtension}") to { ejectFloppy() }
        if (cpm) {
            for (f in floppies) if (f != floppyFile && f != floppyFileB) items += "Drive B: insert ${f.nameWithoutExtension}" to { insertFloppyB(f) }
            if (floppyFileB != null) items += "Drive B: eject ${floppyFileB?.nameWithoutExtension}" to { ejectFloppyB() }
        }
        if (machine.skin != Skin.CPM) items += "Hard disk: save a copy..." to {
            saveDisks()
            val i = android.content.Intent(android.content.Intent.ACTION_CREATE_DOCUMENT).apply {
                addCategory(android.content.Intent.CATEGORY_OPENABLE); type = "application/octet-stream"
                putExtra(android.content.Intent.EXTRA_TITLE, "${machine.id}-harddisk.${hardDiskExt()}")
            }
            startActivityForResult(i, EXPORT_HD)
        }
        if (machine.skin != Skin.CPM) items += "Hard disk: load a saved copy..." to {
            val i = android.content.Intent(android.content.Intent.ACTION_OPEN_DOCUMENT).apply {
                addCategory(android.content.Intent.CATEGORY_OPENABLE); type = "*/*"
            }
            startActivityForResult(i, IMPORT_HD)
        }
        if (machine.skin != Skin.CPM) items += "Hard disk: erase (start over)" to {
            paused = true
            AlertDialog.Builder(this)
                .setMessage("Erase the hard disk? Everything installed on it is lost and the machine restarts.")
                .setPositiveButton("Erase") { _, _ ->
                    hardDiskFile().delete()
                    synchronized(coreLock) { Native.mediaInsert(handle, 1, hardDiskFile().absolutePath); Native.reset(handle) }
                    paused = false
                }
                .setNegativeButton("Cancel") { _, _ -> paused = false }
                .setOnCancelListener { paused = false }
                .show()
        }
        AlertDialog.Builder(this)
            .setTitle("Disks")
            .setItems(items.map { it.first }.toTypedArray()) { _, which ->
                paused = false
                items[which].second()
            }
            .setOnCancelListener { paused = false }
            .show()
    }

    @Deprecated("Deprecated in Java")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: android.content.Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == PICK_ZODIAC) {
            paused = false
            if (resultCode != RESULT_OK || data == null) return
            val uris = mutableListOf<android.net.Uri>()
            data.clipData?.let { c -> for (i in 0 until c.itemCount) uris += c.getItemAt(i).uri }
            if (uris.isEmpty()) data.data?.let { uris += it }
            if (uris.isNotEmpty()) addToZodiacCard(uris)
            return
        }
        if (requestCode == PICK_PLATO) {
            val u = data?.data?.takeIf { resultCode == RESULT_OK }
            if (u == null) paused = false else addPlato(u)
            return
        }
        if (requestCode == PICK_BEOS_CD || requestCode == PICK_BEOS_FILES || requestCode == PICK_BEOS_DISC) {
            paused = false
            if (resultCode != RESULT_OK || data == null) return
            val uris = mutableListOf<android.net.Uri>()
            data.clipData?.let { c -> for (i in 0 until c.itemCount) uris += c.getItemAt(i).uri }
            if (uris.isEmpty()) data.data?.let { uris += it }
            if (uris.isEmpty()) return
            when (requestCode) { PICK_BEOS_CD -> addBeosCd(uris); PICK_BEOS_FILES -> addBeosFiles(uris); else -> putBeosDisc(uris[0]) }
            return
        }
        if (requestCode == PICK_CPM) {
            val u = data?.clipData?.let { c -> (0 until c.itemCount).map { c.getItemAt(it).uri } } ?: listOfNotNull(data?.data)
            if (resultCode == RESULT_OK && u.isNotEmpty()) addCpm(u) else paused = false
            return
        }
        if (requestCode == PICK_MSX) {
            val u = data?.clipData?.let { c -> (0 until c.itemCount).map { c.getItemAt(it).uri } } ?: listOfNotNull(data?.data)
            if (resultCode == RESULT_OK && u.isNotEmpty()) addMsx(u) else paused = false
            return
        }
        if (requestCode == PICK_CALC) {
            val u = data?.clipData?.let { c -> (0 until c.itemCount).map { c.getItemAt(it).uri } } ?: listOfNotNull(data?.data)
            if (resultCode == RESULT_OK && u.isNotEmpty()) addCalculatorFiles(u) else paused = false
            return
        }
        if (requestCode == PICK_PALM) {
            val u = data?.clipData?.let { c -> (0 until c.itemCount).map { c.getItemAt(it).uri } } ?: listOfNotNull(data?.data)
            if (resultCode == RESULT_OK && u.isNotEmpty()) addPalm(u) else paused = false
            return
        }
        if (requestCode == PICK_ECARD) {
            val u = data?.clipData?.let { c -> (0 until c.itemCount).map { c.getItemAt(it).uri } } ?: listOfNotNull(data?.data)
            if (resultCode == RESULT_OK && u.isNotEmpty()) addECards(u) else paused = false
            return
        }
        if (requestCode == PICK_HOME) {
            val u = data?.clipData?.let { c -> (0 until c.itemCount).map { c.getItemAt(it).uri } } ?: listOfNotNull(data?.data)
            if (resultCode == RESULT_OK && u.isNotEmpty()) addHome(u) else paused = false
            return
        }
        if (requestCode == PICK_ELK) {
            val u = data?.clipData?.let { c -> (0 until c.itemCount).map { c.getItemAt(it).uri } } ?: listOfNotNull(data?.data)
            if (resultCode == RESULT_OK && u.isNotEmpty()) addElk(u) else paused = false
            return
        }
        if (requestCode == PICK_C64) {
            val u = ArrayList<android.net.Uri>()
            data?.clipData?.let { c -> for (i in 0 until c.itemCount) u += c.getItemAt(i).uri } ?: data?.data?.let { u += it }
            if (resultCode == RESULT_OK && u.isNotEmpty()) addC64(u) else paused = false
            return
        }
        if (requestCode == PICK_TOWNS) {
            paused = false
            if (resultCode != RESULT_OK || data == null) return
            val uris = mutableListOf<android.net.Uri>()
            data.clipData?.let { c -> for (i in 0 until c.itemCount) uris += c.getItemAt(i).uri }
            if (uris.isEmpty()) data.data?.let { uris += it }
            if (uris.isNotEmpty()) addTowns(uris)
            return
        }
        val uri = data?.data
        if (resultCode != RESULT_OK || uri == null) return
        when (requestCode) {
            PICK_DS_SAVE -> dsSaveChosen(false, uri)
            EXPORT_DS_SAVE -> dsSaveChosen(true, uri)
            PICK_ACORN_FLOPPY, PICK_ACORN_HOSTFS -> {
                var name = "file"
                contentResolver.query(uri, arrayOf(android.provider.OpenableColumns.DISPLAY_NAME), null, null, null)?.use {
                    if (it.moveToFirst()) name = it.getString(0) ?: name
                }
                val safe = name.replace(Regex("[^A-Za-z0-9._ ,()-]"), "_").ifEmpty { "file" }
                if (requestCode == PICK_ACORN_FLOPPY) {
                    // RPCEmu tells the floppy format by the extension
                    val dest = java.io.File(acornDir(), if (safe.contains('.')) safe else "$safe.adf")
                    runCatching { contentResolver.openInputStream(uri)?.use { i -> dest.outputStream().use { i.copyTo(it) } } }
                    insertAcornFloppy(dest)
                } else {
                    val tmp = java.io.File(cacheDir, safe)
                    runCatching { contentResolver.openInputStream(uri)?.use { i -> tmp.outputStream().use { i.copyTo(it) } } }
                    val err = synchronized(coreLock) { Native.mediaInsert(handle, 2, tmp.absolutePath) }
                    tmp.delete()
                    Toast.makeText(this, err ?: "Copied into HostFS: click the HostFS icon on the icon bar", Toast.LENGTH_LONG).show()
                }
            }
            PICK_ALTAIR -> {
                var name = "disk"
                contentResolver.query(uri, arrayOf(android.provider.OpenableColumns.DISPLAY_NAME), null, null, null)?.use {
                    if (it.moveToFirst()) name = it.getString(0) ?: name
                }
                val safe = name.replace(Regex("[^A-Za-z0-9._ ()-]"), "_").ifEmpty { "disk" }
                var dest = java.io.File(altairDir(), safe)
                runCatching { contentResolver.openInputStream(uri)?.use { i -> dest.outputStream().use { i.copyTo(it) } } }
                // 8" images without the .dsk extension
                if (!dest.extension.equals("dsk", true) && dest.length() in 330000L..342000L)
                    dest = java.io.File(altairDir(), dest.nameWithoutExtension + ".dsk").also { dest.renameTo(it) }
                if (dest.extension.equals("dsk", true)) pickAltairDrive(dest) else loadAltairProgram(dest)
            }
            PICK_BK -> {
                var name = "program.bin"
                contentResolver.query(uri, arrayOf(android.provider.OpenableColumns.DISPLAY_NAME), null, null, null)?.use {
                    if (it.moveToFirst()) name = it.getString(0) ?: name
                }
                val safe = name.replace(Regex("[^A-Za-z0-9._ ()-]"), "_").ifEmpty { "program.bin" }
                val dest = java.io.File(bkDir(), safe)
                runCatching { contentResolver.openInputStream(uri)?.use { i -> dest.outputStream().use { i.copyTo(it) } } }
                loadBkProgram(dest)
            }
            PICK_ADAM -> {
                var name = "cartridge"
                contentResolver.query(uri, arrayOf(android.provider.OpenableColumns.DISPLAY_NAME), null, null, null)?.use {
                    if (it.moveToFirst()) name = it.getString(0) ?: name
                }
                val safe = name.replace(Regex("[^A-Za-z0-9._ ()-]"), "_").ifEmpty { "cartridge" }
                val dest = java.io.File(adamDir(), safe)
                runCatching { contentResolver.openInputStream(uri)?.use { i -> dest.outputStream().use { i.copyTo(it) } } }
                if (isAdamDisk(dest) || dest.length() == 163840L) {
                    val disk = if (isAdamDisk(dest)) dest else java.io.File(adamDir(), dest.nameWithoutExtension + ".dsk").also { dest.renameTo(it) }
                    loadAdamDisk(disk, restart = true)
                } else loadAdamCart(dest)
            }
            PICK_PC98_D1, PICK_PC98_D2, PICK_PC98_HDD -> importPc98(uri, requestCode)
            PICK_A2, PICK_A2_D2 -> {
                var name = "disk"
                contentResolver.query(uri, arrayOf(android.provider.OpenableColumns.DISPLAY_NAME), null, null, null)?.use {
                    if (it.moveToFirst()) name = it.getString(0) ?: name
                }
                val safe = name.replace(Regex("[^A-Za-z0-9._ ()-]"), "_").ifEmpty { "disk" }
                val dest = java.io.File(apple2Dir(), safe)
                runCatching { contentResolver.openInputStream(uri)?.use { i -> dest.outputStream().use { i.copyTo(it) } } }
                // a newly picked file replaces any old working copy of the same name
                java.io.File(java.io.File(apple2Dir(), "work"), safe).delete()
                if (requestCode == PICK_A2) loadApple2(dest, drive = 0, boot = true) else loadApple2(dest, drive = 1, boot = false)
            }
            PICK_BBC, PICK_BBC_D1 -> {
                var name = "disc"
                contentResolver.query(uri, arrayOf(android.provider.OpenableColumns.DISPLAY_NAME), null, null, null)?.use {
                    if (it.moveToFirst()) name = it.getString(0) ?: name
                }
                val safe = name.replace(Regex("[^A-Za-z0-9._ ()-]"), "_").ifEmpty { "disc" }
                val dest = java.io.File(bbcDir(), safe)
                runCatching { contentResolver.openInputStream(uri)?.use { i -> dest.outputStream().use { i.copyTo(it) } } }
                if (requestCode == PICK_BBC) loadBbc(dest, boot = true, drive = 0) else loadBbc(dest, boot = false, drive = 1)
            }
            PICK_ATARI, PICK_ATARI_D1 -> {
                var name = "game"
                contentResolver.query(uri, arrayOf(android.provider.OpenableColumns.DISPLAY_NAME), null, null, null)?.use {
                    if (it.moveToFirst()) name = it.getString(0) ?: name
                }
                val safe = name.replace(Regex("[^A-Za-z0-9._ ()-]"), "_").ifEmpty { "game" }
                // a copy lives in the app's storage; disks are written back to it
                val dest = java.io.File(atariDir(), safe)
                runCatching { contentResolver.openInputStream(uri)?.use { i -> dest.outputStream().use { i.copyTo(it) } } }
                loadAtari(dest, if (requestCode == PICK_ATARI) 2 else 0)
            }
            PICK_FLOPPY -> {
                var name = "floppy"
                contentResolver.query(uri, arrayOf(android.provider.OpenableColumns.DISPLAY_NAME), null, null, null)?.use {
                    if (it.moveToFirst()) name = it.getString(0) ?: name
                }
                val safe = name.replace(Regex("[^A-Za-z0-9._ -]"), "_").ifEmpty { "floppy.imd" }
                val dest = java.io.File(floppyDir(), safe)
                runCatching { contentResolver.openInputStream(uri)?.use { i -> dest.outputStream().use { i.copyTo(it) } } }
                // a copy lives in the app's storage; changes are written back to it (in .imd format)
                insertFloppy(dest)
            }
            IMPORT_HD -> {
                val tmp = java.io.File(cacheDir, "hd.tmp")
                runCatching { contentResolver.openInputStream(uri)?.use { i -> tmp.outputStream().use { i.copyTo(it) } } }
                val err = synchronized(coreLock) { Native.mediaInsert(handle, 1, tmp.absolutePath) }
                if (err != null) {
                    tmp.delete()
                    synchronized(coreLock) { Native.mediaInsert(handle, 1, hardDiskFile().absolutePath) }
                    Toast.makeText(this, err, Toast.LENGTH_LONG).show(); return
                }
                synchronized(coreLock) {
                    tmp.copyTo(hardDiskFile(), overwrite = true)
                    tmp.delete()
                    Native.mediaInsert(handle, 1, hardDiskFile().absolutePath)
                    Native.reset(handle)
                }
                Toast.makeText(this, "Hard disk loaded; the machine restarted", Toast.LENGTH_SHORT).show()
            }
            EXPORT_HD -> {
                val ok = runCatching {
                    contentResolver.openOutputStream(uri)?.use { o -> hardDiskFile().inputStream().use { it.copyTo(o) } } != null
                }.getOrDefault(false)
                Toast.makeText(this, if (ok && hardDiskFile().exists()) "Hard disk saved" else "Nothing to save yet", Toast.LENGTH_SHORT).show()
            }
        }
    }

    override fun onDestroy() {
        runCatching { (getSystemService(DISPLAY_SERVICE) as android.hardware.display.DisplayManager).unregisterDisplayListener(displayListener) }
        closeSecondScreen()
        stopToyCamera()
        stopPlato()
        stop()
        if (handle != 0L) { Native.destroy(handle); handle = 0L }
        linkedFds.forEach { runCatching { it.close() } }
        super.onDestroy()
    }

    private fun start() {
        if (running) return
        if ((pet != null || livePet) && liveSavedAt > 0 && realTime())
            catchUpSeconds = ((System.currentTimeMillis() - liveSavedAt) / 1000.0).coerceIn(0.0, MAX_CATCH_UP)
        running = true
        thread = Thread({ emuLoop() }, "PocketPlug-emu").apply { priority = Thread.MAX_PRIORITY; start() }
    }

    private fun stop() {
        running = false
        thread?.join(4000)
        thread = null
        saveLive()
    }

    /** Fast-forwards the pet's clock in one-minute steps, showing progress on its screen. */
    private fun catchUp() {
        val total = catchUpSeconds
        var left = total
        while (running && left > 0.5) {
            val step = minOf(left, 60.0)
            synchronized(coreLock) { Native.advanceTime(handle, step) }
            left -= step
            catchUpSeconds = left
            val status = "Time passes...\n${formatSpan(total - left)} of ${formatSpan(total)}"
            pet?.status = status; hh?.status = status
        }
        catchUpSeconds = 0.0
        pet?.status = null; hh?.status = null
    }

    /** Built-in pets keep the phone's local time and the chosen difficulty. */
    private fun syncPetClock() {
        if (machine.skin == Skin.NIXIE_CLOCK) {
            // the clock keeps running while the app is closed: set it from the phone each time
            val now = System.currentTimeMillis()
            val prefs = getSharedPreferences("settings", MODE_PRIVATE)
            synchronized(coreLock) {
                Native.setOption(handle, 1, if (prefs.getBoolean("ticktock_${machine.id}", true)) 1 else 0)
                Native.setOption(handle, 2, prefs.getInt("mains_${machine.id}", 50))
                Native.setWallClock(handle, (now + java.util.TimeZone.getDefault().getOffset(now)) / 1000)
            }
            return
        }
        if (machine.id != "oceanpet") return
        val now = System.currentTimeMillis()
        val local = (now + java.util.TimeZone.getDefault().getOffset(now)) / 1000
        synchronized(coreLock) {
            Native.setWallClock(handle, local)
            Native.setOption(handle, 1, if (gentle()) 1 else 0)
        }
    }

    private fun gentle() = getSharedPreferences("settings", MODE_PRIVATE).getBoolean("gentle_${machine.id}", false)

    private fun petStyle(): String = when (machine.badge) {
        "angel", "umino" -> machine.badge
        else -> getSharedPreferences("settings", MODE_PRIVATE).getString("shell_${machine.id}", "gen1") ?: "gen1"
    }

    private fun formatSpan(sec: Double): String {
        val s = sec.toLong()
        return when {
            s >= 86400 -> "${s / 86400}d ${s % 86400 / 3600}h"
            s >= 3600 -> "${s / 3600}h ${s % 3600 / 60}m"
            s >= 60 -> "${s / 60}m"
            else -> "${s}s"
        }
    }

    private var picBits = 0; private var picTurn = 0
    private fun emuLoop() {
        val pixels = IntArray(width * height)
        val audio = ShortArray(8192)
        val out = if (channels == 2) AudioFormat.CHANNEL_OUT_STEREO else AudioFormat.CHANNEL_OUT_MONO
        val minBuf = AudioTrack.getMinBufferSize(sampleRate, out, AudioFormat.ENCODING_PCM_16BIT)
        val track = runCatching {
            AudioTrack.Builder()
                .setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_GAME)
                    .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build())
                .setAudioFormat(AudioFormat.Builder().setSampleRate(sampleRate)
                    .setEncoding(AudioFormat.ENCODING_PCM_16BIT).setChannelMask(out).build())
                .setBufferSizeInBytes(maxOf(minBuf, sampleRate / 10 * 2 * channels))
                .setTransferMode(AudioTrack.MODE_STREAM)
                .build().also { it.play() }
        }.getOrNull()

        if (catchUpSeconds > 1.0) catchUp()
        syncPetClock()

        var frameNs = (1_000_000_000.0 / refresh).toLong()
        var next = SystemClock.elapsedRealtimeNanos()
        var appliedVolume = -1f
        while (running) {
            if (c64 != null || msx2 != null) frameNs = (1_000_000_000.0 / refresh).toLong()   // PAL and NTSC can change on the way
            if (track != null && volume != appliedVolume) { appliedVolume = volume; track.setVolume(volume) }
            if (paused) {
                if (raOn) { synchronized(coreLock) { Native.raFrame(false) }; raPump() }
                Thread.sleep(16); next = SystemClock.elapsedRealtimeNanos(); continue
            }
            // fast forward: several frames per screen refresh (as many as fit in one at "max"), shown and checked
            // as usual but without sound
            val ff = ffOn || ffHeld
            val reps = if (!ff) 1 else if (ffSpeed == 0) 64 else ffSpeed
            val ffStart = SystemClock.elapsedRealtimeNanos()
            var n = 0
            for (rep in 0 until reps) {
            if (rep > 0 && ffSpeed == 0 && SystemClock.elapsedRealtimeNanos() - ffStart > frameNs * 3 / 4) break
            n = synchronized(coreLock) {
                while (true) {
                    val ev = keyQueue.poll() ?: break
                    Native.keyEvent(handle, ev and 0xff, ev and 0x100 != 0)
                }
                if (machine.skin == Skin.CLICKSTART) {
                    // a gamepad's D-pad or stick moves the pointer
                    val held = keyInputs or stickMask
                    val sp = 3f
                    if (held and 0x100 != 0) synchronized(mouseLock) { mouseDy -= sp }
                    if (held and 0x200 != 0) synchronized(mouseLock) { mouseDy += sp }
                    if (held and 0x400 != 0) synchronized(mouseLock) { mouseDx -= sp }
                    if (held and 0x800 != 0) synchronized(mouseLock) { mouseDx += sp }
                }
                if (machine.skin == Skin.DESKTOP_3B1 || machine.skin == Skin.ACORN || machine.skin == Skin.KIDS_LAPTOP || machine.skin == Skin.PC98 || machine.skin == Skin.CLICKSTART || towns != null || home?.look?.hasMouse == true) {
                    // a gamepad's right stick moves the FM TOWNS's mouse
                    if (townsStickX != 0f || townsStickY != 0f) synchronized(mouseLock) { mouseDx += townsStickX * 6f; mouseDy += townsStickY * 6f }
                    val (dx, dy) = synchronized(mouseLock) { (mouseDx to mouseDy).also { mouseDx = 0f; mouseDy = 0f } }
                    if (dx != 0f || dy != 0f) Native.setAnalog(handle, 9, dx, dy)
                }
                if (machine.id == "epo_sdb" || machine.id == "epo_ntpj" || machine.id == "evio") padTv?.let { v ->
                    // the balls and the mouse that are dragged on the picture of the toy
                    val full = when (machine.id) { "epo_sdb" -> 40f; "evio" -> 60f; else -> 14f }
                    for (b in 0 until if (machine.id == "epo_ntpj") 1 else 2) {
                        val (dx, dy) = v.takeRoll(b); val on = dx != 0f || dy != 0f
                        if (on || rolled and (1 shl b) != 0) Native.setAnalog(handle, b, (dx / full).coerceIn(-1f, 1f), (dy / full).coerceIn(-1f, 1f))
                        rolled = if (on) rolled or (1 shl b) else rolled and (1 shl b).inv()
                    }
                }
                coleco?.let { v ->
                    // a gamepad turns the wheel, the ball or the speed roller for as long as its stick is held
                    var x = colecoStickX; val y = colecoStickY
                    if (v.kind == ColecoBits.WHEEL) {
                        if (keyInputs and (ColecoBits.LEFT shl 16) != 0) x = -1f
                        if (keyInputs and (ColecoBits.RIGHT shl 16) != 0) x = 1f
                    }
                    if (v.kind != ColecoBits.HAND && (x != 0f || y != 0f)) { Native.setAnalog(handle, 0, x * 1.5f, y * 1.5f); v.show(x * 1.5f, y * 1.5f) }
                }
                if (handCamera) for (h in 0..1) {
                    val ax = if (h == 0) handAxis[0] + handAxis[4] else handAxis[2]; val ay = if (h == 0) handAxis[1] + handAxis[5] else handAxis[3]
                    if (ax * ax + ay * ay > 0.04f) { val x = (padHand[h * 2] + ax * 0.018f).coerceIn(0f, 1f); val y = (padHand[h * 2 + 1] + ay * 0.024f).coerceIn(0f, 1f); handAt(h, x, y); handCam?.show(h, x, y) }
                    if (handCam?.padHands != keyInputs and 3) handCam?.padHands = keyInputs and 3
                }
                if (machine.id == "poemgolf") padTv?.let { v -> swingClub(v) }
                if (beos != null) {
                    while (true) { val a = beosActs.poll() ?: break; Native.setAnalog(handle, a[0].toInt(), a[1], a[2]) }
                    if (townsStickX != 0f || townsStickY != 0f) Native.setAnalog(handle, 9, townsStickX * 6f, townsStickY * 6f)
                }
                val r = Native.runFrame(handle, if (msx2 != null || home != null) touchInputs else touchInputs or keyInputs, pixels, audio)
                if (ds != null) dsAfterFrame(Native.mediaActivity(handle))
                if (plato != null) platoState = Native.mediaActivity(handle)
                if (achDefs.isNotEmpty()) Native.achCheck(handle)?.let { hits -> runOnUiThread { for (i in hits) achUnlocked(i) } }
                if (raOn) Native.raFrame(true)
                tvGlobe?.update(Native.mediaActivity(handle))
                workstation?.indicators = Native.mediaActivity(handle)
                atari?.indicators = Native.mediaActivity(handle)
                acorn?.indicators = Native.mediaActivity(handle)
                bbc?.indicators = Native.mediaActivity(handle)
                apple2?.indicators = Native.mediaActivity(handle)
                pc98?.indicators = Native.mediaActivity(handle)
                towns?.indicators = Native.mediaActivity(handle)
                c64?.indicators = Native.mediaActivity(handle)
                elk?.activity = Native.mediaActivity(handle)
                home?.let { v -> val a = Native.mediaActivity(handle); v.activity = if (homeBoots) (a and 3) shl 2 else if (homeVice) (a and 1 shl 2) or (a shr 1 and 1) or ((a shr 8 and 1023) / 10 shl 8) else if (v.look.isCpc || v.look.hasMouse) (a shr 30 and 1) or (a shr 29 and 1 shl 2) else a }
                if (retro != null || home?.look == HomeLook.ATARI_ST || classic != null || cd32 != null || cdi != null || msx2 != null || ardu != null || gameBoy != null || heldCart != null) picBits = Native.mediaActivity(handle)
                // MSX games change between 50 and 60 pictures a second
                if (msx2 != null && picTurn++ % 30 == 0) refresh = Native.videoInfo(handle)[2] / 1000.0
                beos?.let { v ->
                    val a = Native.mediaActivity(handle)
                    v.indicators = a and 7
                    beosW = a shr 8 and 0x7ff; beosH = a shr 19 and 0x7ff
                    if (a and 8 != 0) runOnUiThread { v.discIn = false; Toast.makeText(this, "Unpacked: look in Games on the BeOS desktop", Toast.LENGTH_LONG).show() }
                }
                adam?.diskLight = Native.mediaActivity(handle) != 0
                if (singMic || machine.id == "evio") Native.mediaActivity(handle).let { d -> for (i in 0 until 7) { micDigits[i] = d shr i and 1; micDigits[8 + i] = d shr (8 + i) and 1 }; padTv?.updateFrame(micDigits) }
                r
            }
            }
            if (raOn) raPump()
            if (workstation != null) workstation?.updateFrame(pixels)
            else if (atari != null) atari?.updateFrame(pixels)
            else if (acorn != null) acorn?.updateFrame(pixels)
            else if (bbc != null) bbc?.updateFrame(pixels)
            else if (apple2 != null) apple2?.updateFrame(pixels)
            else if (pc98 != null) pc98?.updateFrame(pixels)
            else if (towns != null) towns?.updateFrame(pixels)
            else if (c64 != null) c64?.updateFrame(pixels)
            else if (cpmPc != null) cpmPc?.updateFrame(pixels)
            else if (gear != null) gear?.updateFrame(pixels)
            else if (gameBoy != null) gameBoy?.updateFrame(pixels, picBits and 2047, picBits shr 11 and 1023)
            else if (ardu != null) ardu?.updateFrame(pixels, picBits)
            else if (palm != null) palm?.updateFrame(pixels)
            else if (calculator != null) calculator?.updateFrame(pixels)
            else if (retro != null) retro?.let { v ->
                if (v.look == ConsoleLook.A2600 || v.look == ConsoleLook.A7800 || v.look == ConsoleLook.JAGUAR) v.updateFrame(pixels, picBits and 2047, picBits shr 11 and 1023) else v.updateFrame(pixels, width, height)
                if (v.look == ConsoleLook.A2600) (picBits ushr 29 and 3).let { k -> v.kind = if (k == 0 && picBits < 0) 3 else k }
            }
            else if (digi != null) digi?.updateFrame(pixels)
            else if (pocketLcd != null) pocketLcd?.updateFrame(pixels)
            else if (heldCart != null) heldCart?.let { if (it.lynx) it.updateFrame(pixels, picBits and 2047, picBits shr 11 and 1023) else { it.state = picBits; it.updateFrame(pixels) } }
            else if (cd32 != null) cd32?.updateFrame(pixels, picBits and 2047, picBits shr 11 and 1023)
            else if (cdi != null) cdi?.let { it.reading = picBits and (1 shl 29) != 0; it.updateFrame(pixels, picBits and 2047, picBits shr 11 and 1023) }
            else if (classic != null) classic?.let { it.aiming = picBits and (1 shl 29) != 0; it.updateFrame(pixels, picBits and 2047, picBits shr 11 and 1023) }
            else if (msx2 != null) msx2?.updateFrame(pixels, picBits and 2047, picBits shr 11 and 1023)
            else if (elk != null) elk?.updateFrame(pixels)
            else if (home?.look == HomeLook.ATARI_ST) home?.updateFrame(pixels, picBits and 2047, picBits shr 11 and 1023)
            else if (home != null) home?.updateFrame(pixels)
            else if (beos != null) beos?.updateFrame(pixels, beosW, beosH)
            else if (plato != null) plato?.let { it.updateFrame(pixels); it.state = platoState }
            else if (laptop != null) laptop?.updateFrame(pixels)
            else if (pet != null) pet?.updateFrame(pixels)
            else if (phone != null) phone?.updateFrame(pixels)
            else if (arcade != null) arcade?.updateFrame(pixels)
            else if (bfCab != null) bfCab?.updateFrame(pixels)
            else if (handheld != null) handheld?.updateFrame(pixels)
            else if (karaoke != null) karaoke?.updateFrame(pixels)
            else if (mini != null) mini?.updateFrame(pixels)
            else if (nixie != null) nixie?.updateFrame(pixels)
            else if (chess != null) chess?.updateFrame(pixels)
            else if (keychain != null) keychain?.updateFrame(pixels)
            else if (hh != null) hh?.updateFrame(pixels)
            else if (kit != null) kit?.updateFrame(pixels)
            else if (tabletop != null) tabletop?.updateFrame(pixels)
            else if (adam != null) adam?.updateFrame(pixels)
            else if (bit90 != null) bit90?.updateFrame(pixels)
            else if (bmaster != null) bmaster?.updateFrame(pixels)
            else if (msx != null) msx?.updateFrame(pixels)
            else if (electron != null) electron?.updateFrame(pixels)
            else if (busicom != null) busicom?.updateFrame(pixels)
            else if (boris != null) boris?.updateFrame(pixels)
            else if (baffler != null) baffler?.updateFrame(pixels)
            else if (fidCard != null) fidCard?.updateFrame(pixels)
            else if (aim != null) aim?.updateFrame(pixels)
            else if (altair != null) altair?.updateFrame(pixels)
            else if (wide != null) wide?.updateFrame(pixels)
            else if (miniFc != null) miniFc?.updateFrame(pixels)
            else if (beijue != null) beijue?.updateFrame(pixels)
            else if (genius != null) genius?.updateFrame(pixels)
            else if (ds != null) { ds?.updateFrame(pixels); ds2?.updateFrame(pixels) }
            else if (giz != null) giz?.updateFrame(pixels)
            else if (cmp != null) cmp?.updateFrame(pixels)
            else if (camToy != null) camToy?.updateFrame(pixels)
            else if (zod != null) zod?.updateFrame(pixels)
            else if (backgammon != null) backgammon?.updateFrame(pixels)
            else if (uboard != null) uboard?.updateFrame(pixels)
            else tv.updateFrame(pixels)
            if (beos != null) { picture?.use(beosW, beosH); secondPicture?.use(beosW, beosH) }
            if ((gameBoy != null || heldCart?.lynx == true) && picBits != 0) { val w = picBits and 2047; val h = picBits shr 11 and 1023; picture?.use(w, h); secondPicture?.use(w, h) }
            picture?.updateFrame(pixels)
            secondPicture?.updateFrame(pixels)
            if (track != null && n > 0 && !ff) {
                // a blocking write paces emulation to the audio clock
                track.write(audio, 0, n)
            } else {
                next += frameNs
                val wait = next - SystemClock.elapsedRealtimeNanos()
                if (wait > 0) Thread.sleep(wait / 1_000_000, (wait % 1_000_000).toInt())
                else if (wait < -frameNs * 5) next = SystemClock.elapsedRealtimeNanos()
            }
        }
        track?.run { pause(); flush(); release() }
    }

    /**
     * Where the core reads a ROM file: the imported copy, the user's folder (through an open
     * descriptor) or a memory file fetched from the cloud. null: it's gone (the screen closes).
     */
    private fun romPath(spec: RomSpec): String? {
        RomStore.linkOf(this, machine, spec)?.let { u ->
            val pfd = runCatching { contentResolver.openFileDescriptor(u, "r") }.getOrNull()
            if (pfd == null) {
                Toast.makeText(this, "${spec.name} isn't in your ROM folder any more - rescan it", Toast.LENGTH_LONG).show()
                finish(); return null
            }
            linkedFds += pfd
            return "/proc/self/fd/${pfd.fd}"
        }
        if (!RomStore.onPhone(this, machine, spec) && spec.name in RomStore.cloudHas(this, machine)) {
            val pfd = CloudSession.take("rom:${spec.name}")
            if (pfd == null) {
                Toast.makeText(this, "Start ${machine.title} from the machine list to fetch its files", Toast.LENGTH_LONG).show()
                finish(); return null
            }
            linkedFds += pfd
            return Cloud.path(pfd)
        }
        return RomStore.romFile(this, machine, spec).absolutePath
    }

    // ---- Nintendo DS / DSi ----
    private val DS_MIC_REQUEST = 42
    private var dsMic: PhoneMic? = null
    @Volatile private var dsCameraWanted = 0          // 0 none, 1 the outer, 2 the inner camera
    private var dsWasOff = false
    private var dsLidClosed = false
    private val dsPrefs get() = getSharedPreferences("settings", MODE_PRIVATE)

    /** The game's own save, next to nothing else: a .sav as other DS emulators use it (cartridges). */
    private fun dsSaveFile() = java.io.File(java.io.File(filesDir, "saves/nds").apply { mkdirs() },
        (cartFile?.nameWithoutExtension ?: "DSi Menu") + ".sav")

    private fun startDs(game: String?) {
        if (dsSaveFile().exists()) Native.mediaInsert(handle, 0, dsSaveFile().absolutePath)?.let { Toast.makeText(this, it, Toast.LENGTH_LONG).show() }
        setZodiacClock()
        if (game != null) raGameFile(java.io.File(game))
    }

    private fun dsPads() = if (dsPrefs.contains("ds_pads")) dsPrefs.getBoolean("ds_pads", true) else !hasGamepad()

    private fun newDsView(part: DsView.Part) = DsView(this, machine.id == "dsi", part).apply {
        onInput = { setTouch(if (part == DsView.Part.BOTTOM) 1 else 0, it) }
        onStylus = { x, y -> if (handle != 0L) Native.setAnalog(handle, 0, x, y) }
        onMenu = { release(); showMenu() }
        pads = dsPads()
        layout = dsPrefs.getInt("ds_layout", 0)
        stretch = dsPrefs.getBoolean("ds_stretch", false)
        onPads = { dsPrefs.edit().putBoolean("ds_pads", !dsPads()).apply(); applyDsLook() }
        smoothing = dsPrefs.getBoolean("ds_smooth", false)
        externalMask = keyInputs or stickMask
        for (sl in arrayOf(topSlot, bottomSlot)) sl.placeOf = { wide -> if (isAttachedToWindow && rootView !== window.decorView) null else placeFor(sl.mode, wide) }
    }

    /** Each screen on its own display when there are two (the lower one, with the stylus, on the second). */
    private fun updateDsScreens() {
        val p = dsPrefs
        val second = if (p.getBoolean(DualScreen.PREF, true)) secondDisplay() else null
        val swap = p.getBoolean(DualScreen.SWAP, false)
        endResize()
        closeSecondScreen()
        val content = findViewById<android.view.ViewGroup>(android.R.id.content)
        fun show(part: DsView.Part) {
            ds?.release(); detach(ds)
            val v = newDsView(part)
            ds = v; skinRoot = v
            content.addView(v, 0, android.widget.FrameLayout.LayoutParams(-1, -1))
        }
        if (second == null) { show(DsView.Part.BOTH); return }
        val other = newDsView(if (swap) DsView.Part.TOP else DsView.Part.BOTTOM)
        val pres = object : android.app.Presentation(this, second) {
            override fun onCreate(savedInstanceState: Bundle?) {
                super.onCreate(savedInstanceState)
                window?.addFlags(android.view.WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            }
            override fun dispatchKeyEvent(event: KeyEvent): Boolean = this@EmulatorActivity.dispatchKeyEvent(event)
            override fun dispatchGenericMotionEvent(ev: MotionEvent): Boolean = this@EmulatorActivity.dispatchGenericMotionEvent(ev)
        }
        pres.setContentView(other)
        pres.setOnDismissListener { if (presentation === pres) { presentation = null; ds2 = null; if (running) updateDsScreens() } }
        val ok = runCatching { pres.show() }.isSuccess
        if (ok) { presentation = pres; presentationDisplay = second.displayId; ds2 = other }
        show(if (!ok) DsView.Part.BOTH else if (swap) DsView.Part.BOTTOM else DsView.Part.TOP)
    }

    /** Emulation thread, after every frame: what the console reports (see nds.h). */
    private fun dsAfterFrame(bits: Int) {
        if (bits and 4 != 0) Native.mediaSave(handle, 0, dsSaveFile().absolutePath)
        val cam = bits and 3
        if (cam != dsCameraWanted) { dsCameraWanted = cam; runOnUiThread { dsCamera(cam) } }
        val off = bits and 8 != 0
        if (off && !dsWasOff) runOnUiThread { Toast.makeText(this, "The console switched itself off. Reset (≡) starts it again.", Toast.LENGTH_LONG).show() }
        dsWasOff = off
    }

    /** The phone's camera stands in for the console's while a program uses it: the back one outside, the selfie one inside. */
    private fun dsCamera(which: Int) {
        stopToyCamera()
        if (which == 0 || !running) return
        if (!camAllowed()) {
            if (!dsPrefs.getBoolean("camasked", false)) {
                dsPrefs.edit().putBoolean("camasked", true).apply()
                requestPermissions(arrayOf(android.Manifest.permission.CAMERA), CAM_REQUEST)
            }
            return
        }
        val cam = ToyCamera(this, which == 2, {
            @Suppress("DEPRECATION")
            when (windowManager.defaultDisplay.rotation) { android.view.Surface.ROTATION_90 -> 90; android.view.Surface.ROTATION_180 -> 180; android.view.Surface.ROTATION_270 -> 270; else -> 0 }
        }) { px, w, h -> if (handle != 0L) synchronized(coreLock) { if (handle != 0L) Native.cameraFrame(handle, px, w, h) } }
        if (cam.start()) toyCam = cam
    }

    private fun startDsMic() {
        if (dsMic != null || !dsPrefs.getBoolean("ds_mic", false)) return
        if (checkSelfPermission(android.Manifest.permission.RECORD_AUDIO) != android.content.pm.PackageManager.PERMISSION_GRANTED) return
        openMic()
    }

    private fun openMic() {
        val rate = 44100
        val mic = PhoneMic(rate) { b, n -> synchronized(coreLock) { if (handle != 0L) Native.micInput(handle, b, n, rate) } }
        if (mic.start()) dsMic = mic else Toast.makeText(this, "The phone's microphone isn't available", Toast.LENGTH_LONG).show()
    }

    /** the e-kara's two digits as an 8 x 8 lamp picture for its skin */
    private val micDigits = IntArray(64)

    /** The e-kara is a microphone: with a song cartridge in, the phone's stands in for it (asking the first time). */
    private fun startSingMic() {
        if (!(singMic || airCannon || callsPet) || (machine.id == "ekara" && cartFile == null) || dsMic != null || handle == 0L) return
        if (checkSelfPermission(android.Manifest.permission.RECORD_AUDIO) == android.content.pm.PackageManager.PERMISSION_GRANTED) { openMic(); return }
        val prefs = getSharedPreferences("settings", MODE_PRIVATE)
        if (prefs.getBoolean("singmic_asked", false)) return
        prefs.edit().putBoolean("singmic_asked", true).apply()
        requestPermissions(arrayOf(android.Manifest.permission.RECORD_AUDIO), DS_MIC_REQUEST)
    }

    private fun stopDsPeripherals() {
        dsMic?.stop(); dsMic = null
        ds?.release(); ds2?.release()
        dsCameraWanted = 0
    }

    private fun applyDsLook() {
        val p = dsPrefs
        for (v in listOfNotNull(ds, ds2)) { v.pads = dsPads(); v.layout = p.getInt("ds_layout", 0); v.stretch = p.getBoolean("ds_stretch", false); v.smoothing = p.getBoolean("ds_smooth", false) }
    }

    private fun dsMenu(items: MutableList<Pair<String, () -> Unit>>) {
        val p = dsPrefs
        if (secondDisplay() != null) {
            val on = p.getBoolean(DualScreen.PREF, true)
            items += (if (on) "Dual screen: on (turn off)" else "Dual screen: off (turn on)") to { p.edit().putBoolean(DualScreen.PREF, !on).apply(); updateScreens() }
            if (on) items += "Swap the screens" to { p.edit().putBoolean(DualScreen.SWAP, !p.getBoolean(DualScreen.SWAP, false)).apply(); updateScreens() }
        }
        ds?.takeIf { it.isAttachedToWindow && it.width > 0 }?.let { v ->
            if (v.topSlot.shown) items += "Resize the upper screen" to { startResize(v.topSlot) }
            if (v.bottomSlot.shown) items += "Resize the lower screen" to { startResize(v.bottomSlot) }
        }
        val full = p.getInt("ds_layout", 0) == 0
        if (presentation == null) items += "Screens: ${DsView.LAYOUTS[p.getInt("ds_layout", 0)]}..." to {
            paused = true
            AlertDialog.Builder(this).setTitle("Screens")
                .setSingleChoiceItems(DsView.LAYOUTS, p.getInt("ds_layout", 0)) { d, w -> p.edit().putInt("ds_layout", w).apply(); applyDsLook(); d.dismiss(); paused = false }
                .setOnCancelListener { paused = false }.show()
        }
        val st = p.getBoolean("ds_stretch", false)
        if (presentation == null && full) items += (if (st) "Shape: stretched to half the display each (tap for the real shape)" else "Shape: as on the console (tap to stretch each to half the display)") to { p.edit().putBoolean("ds_stretch", !st).apply(); applyDsLook() }
        items += (if (dsPads()) "On-screen buttons: on (hide)" else "On-screen buttons: hidden (show)") to { p.edit().putBoolean("ds_pads", !dsPads()).apply(); applyDsLook() }
        val smooth = p.getBoolean("ds_smooth", false)
        items += (if (smooth) "Picture: smooth (tap for sharp)" else "Picture: sharp (tap for smooth)") to { p.edit().putBoolean("ds_smooth", !smooth).apply(); applyDsLook() }
        val mic = p.getBoolean("ds_mic", false)
        items += (if (mic) "Microphone: the phone's (tap for the MIC button only)" else "Microphone: MIC button only (tap to use the phone's)") to {
            p.edit().putBoolean("ds_mic", !mic).apply()
            if (mic) { dsMic?.stop(); dsMic = null }
            else if (checkSelfPermission(android.Manifest.permission.RECORD_AUDIO) != android.content.pm.PackageManager.PERMISSION_GRANTED)
                requestPermissions(arrayOf(android.Manifest.permission.RECORD_AUDIO), DS_MIC_REQUEST)
            else startDsMic()
        }
        items += (if (dsLidClosed) "Open the lid" else "Close the lid") to { dsLidClosed = !dsLidClosed; setTouch(2, if (dsLidClosed) DsBits.LID else 0) }
        if (cartFile != null) {
            items += "Import a save file (.sav)..." to {
                startActivityForResult(android.content.Intent(android.content.Intent.ACTION_OPEN_DOCUMENT).apply { addCategory(android.content.Intent.CATEGORY_OPENABLE); type = "*/*" }, PICK_DS_SAVE)
            }
            items += "Export the save file..." to {
                startActivityForResult(android.content.Intent(android.content.Intent.ACTION_CREATE_DOCUMENT).apply {
                    addCategory(android.content.Intent.CATEGORY_OPENABLE); type = "application/octet-stream"
                    putExtra(android.content.Intent.EXTRA_TITLE, dsSaveFile().name)
                }, EXPORT_DS_SAVE)
            }
        }
    }

    private fun dsSaveChosen(export: Boolean, uri: android.net.Uri) {
        val msg = runCatching {
            if (export) {
                synchronized(coreLock) { Native.mediaSave(handle, 0, dsSaveFile().absolutePath) }
                if (!dsSaveFile().exists()) return@runCatching "This game hasn't saved anything yet"
                contentResolver.openOutputStream(uri, "wt")!!.use { o -> dsSaveFile().inputStream().use { it.copyTo(o) } }
                "Save file exported"
            } else {
                val d = contentResolver.openInputStream(uri)!!.use { it.readBytes() }
                if (d.isEmpty() || d.size > 64 shl 20) return@runCatching "That doesn't look like a save file"
                dsSaveFile().writeBytes(d)
                synchronized(coreLock) { Native.mediaInsert(handle, 0, dsSaveFile().absolutePath).also { Native.reset(handle) } } ?: "Save file imported, the game starts again"
            }
        }.getOrElse { "Couldn't ${if (export) "export" else "import"} it: ${it.message}" }
        Toast.makeText(this, msg, Toast.LENGTH_LONG).show()
    }

    // ---- the picture on its own: filling a landscape screen, or on a second display ----
    /** the picture in this window (fill the screen, or the screens swapped) */
    @Volatile private var picture: PictureView? = null
    /** the picture on the second screen (screens swapped) */
    @Volatile private var secondPicture: PictureView? = null
    private var presentation: android.app.Presentation? = null
    private var presentationDisplay = -1
    /** the skin (with its controls), as built for this machine */
    private var skinRoot: View? = null
    /** round the skin of a machine that has its own screen: shows that screen at another size */
    private var skinFrame: SkinFrame? = null
    private var skinParams: android.view.ViewGroup.LayoutParams? = null
    private var skinOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
    private val pictureOk get() = PictureView.isPicture(width, height)

    private val displayListener = object : android.hardware.display.DisplayManager.DisplayListener {
        override fun onDisplayAdded(id: Int) { runOnUiThread { updateScreens() } }
        override fun onDisplayRemoved(id: Int) { runOnUiThread { updateScreens() } }
        override fun onDisplayChanged(id: Int) {}
    }

    private fun setupScreens() {
        val content = findViewById<android.view.ViewGroup>(android.R.id.content)
        skinRoot = content.getChildAt(0)
        skinParams = skinRoot?.layoutParams
        skinOrientation = requestedOrientation
        (getSystemService(DISPLAY_SERVICE) as android.hardware.display.DisplayManager).registerDisplayListener(displayListener, android.os.Handler(android.os.Looper.getMainLooper()))
        updateScreens()
    }

    /** another screen to put the picture (or the controls) on */
    private fun secondDisplay(): android.view.Display? {
        val dm = getSystemService(DISPLAY_SERVICE) as android.hardware.display.DisplayManager
        val own = window.decorView.display?.displayId ?: android.view.Display.DEFAULT_DISPLAY
        val candidates = dm.getDisplays(android.hardware.display.DisplayManager.DISPLAY_CATEGORY_PRESENTATION).toList() + dm.displays.toList()
        return candidates.firstOrNull { it.displayId != own && it.state != android.view.Display.STATE_OFF && it.isValid }
    }

    private fun hasGamepad() = android.view.InputDevice.getDeviceIds().any { id ->
        val d = android.view.InputDevice.getDevice(id) ?: return@any false
        !d.isVirtual && (d.sources and android.view.InputDevice.SOURCE_GAMEPAD) == android.view.InputDevice.SOURCE_GAMEPAD
    }

    /** a screen whose natural way up is landscape (a handheld like the Retroid Pocket), not a phone */
    private fun naturallyLandscape(): Boolean {
        val d = window.decorView.display ?: return false
        val m = android.util.DisplayMetrics().also { @Suppress("DEPRECATION") d.getRealMetrics(it) }
        val r = d.rotation
        val wide = m.widthPixels > m.heightPixels
        return if (r == android.view.Surface.ROTATION_0 || r == android.view.Surface.ROTATION_180) wide else !wide
    }

    /** "fill the screen": the user's choice for this machine, or on by itself on a landscape handheld with buttons */
    private fun fillOn(): Boolean {
        val p = getSharedPreferences("settings", MODE_PRIVATE)
        val key = "fill_${machine.id}"
        return if (p.contains(key)) p.getBoolean(key, false) else naturallyLandscape() && hasGamepad()
    }

    private fun newPicture(): PictureView {
        val fw = width; val fh = height   // the machine's frame (inside apply, width would be the view's)
        return PictureView(this, fw, fh).apply {
            aspect = PictureView.defaultAspect(fw, fh)
            onTap = { showMenu() }
            if (lightGun || cameraSword || rollsBall || airCannon) onAim = ::aimGun
            if (handCamera) hands = newHands()
            if (plato != null) {
                var down = false
                onAim = { on, x, y -> if (on && !down) synchronized(coreLock) { Native.setAnalog(handle, 0, x, y) }; down = on }
            }
            if (beos != null) {
                // the desktop is a touch screen here too
                var down = false
                onAim = { on, x, y ->
                    if (on) beosActs.add(floatArrayOf(8f, x, y))
                    if (on != down) { down = on; beosActs.add(floatArrayOf(11f, if (on) 1f else 0f, 0f)) }
                }
            }
            placeOf = { wide -> placeFor(modeOf(this), wide) }
        }
    }

    // ---- the picture's size and place, as the player wants it ----
    private var editor: ScreenEditor? = null

    /** each machine has its own, for each way of showing it, upright and sideways */
    private fun placeKey(mode: String, wide: Boolean) = "screen_${machine.id}_${mode}_${if (wide) "wide" else "tall"}"
    private val places = HashMap<String, android.graphics.RectF?>()

    private fun placeFor(mode: String, wide: Boolean): android.graphics.RectF? = places.getOrPut(placeKey(mode, wide)) {
        prefs.getString(placeKey(mode, wide), null)?.split(' ')?.mapNotNull { it.toFloatOrNull() }
            ?.takeIf { it.size == 4 && it[2] > it[0] && it[3] > it[1] }?.let { android.graphics.RectF(it[0], it[1], it[2], it[3]) }
    }

    /** how the machine is shown now: its skin, the picture alone, or either with a second screen */
    private fun modeOf(v: ResizableScreen) = when {
        v is DsView.Slot -> v.mode
        v is PictureView -> if (presentation != null || secondDisplay() != null) "picture2" else "picture"
        v === tv && dual?.active == true -> "tv2"
        else -> "skin"
    }

    /** the picture that can be resized on this screen, if there is one */
    private fun resizable(): ResizableScreen? = listOf<View?>(picture, beos, tv, skinFrame?.takeIf { it.resizable })
        .firstOrNull { it != null && it.isAttachedToWindow && it.rootView === window.decorView && it.width > 0 } as? ResizableScreen

    private fun startResize(v: ResizableScreen? = resizable()) {
        if (v == null) return
        paused = true
        val content = findViewById<android.view.ViewGroup>(android.R.id.content)
        val ed = ScreenEditor(this, v, prefs.getBoolean("screen_shape_${machine.id}", (v as? SkinFrame)?.keepsShape == true)).apply {
            onKeepShape = { on -> prefs.edit().putBoolean("screen_shape_${machine.id}", on).apply() }
            onPlace = { r -> places[placeKey(modeOf(v), v.host.width > v.host.height)] = r; v.placeChanged() }
            onDone = { endResize() }
        }
        editor = ed
        content.addView(ed, android.widget.FrameLayout.LayoutParams(-1, -1))
    }

    private fun endResize() {
        val ed = editor ?: return
        editor = null
        detach(ed)
        prefs.edit().apply { for ((k, r) in places) if (r == null) remove(k) else putString(k, "${r.left} ${r.top} ${r.right} ${r.bottom}") }.apply()
        paused = false
    }

    private fun detach(v: View?) { (v?.parent as? android.view.ViewGroup)?.removeView(v) }

    /**
     * Puts the skin and the picture where they belong for the screens there are now. With a second
     * screen: the picture fills this one and the skin with its controls goes on the other (as
     * DualScreen does for the TV + controller machines, which it handles itself). With one screen:
     * the skin, or the picture alone when filling the screen.
     */
    private fun updateScreens() {
        if (ds != null) { updateDsScreens(); return }
        val root = skinRoot ?: return
        if (!pictureOk) return
        val p = getSharedPreferences("settings", MODE_PRIVATE)
        val second = secondDisplay()
        // TV + controller machines: DualScreen splits them; only "fill the screen" is ours, with one screen
        val dualHere = second != null && dual == null && p.getBoolean(DualScreen.PREF, true)
        // swapped: the skin stays here and the picture goes there (a TV, or a screen you can't touch)
        val swap = dualHere && p.getBoolean(DualScreen.SWAP, false)
        val fill = second == null && fillOn()
        closeSecondScreen()
        val content = findViewById<android.view.ViewGroup>(android.R.id.content)
        detach(picture); picture = null
        if (fill || (dualHere && !swap)) {
            detach(root)
            val pv = newPicture()
            picture = pv
            content.addView(pv, 0, android.widget.FrameLayout.LayoutParams(android.widget.FrameLayout.LayoutParams.MATCH_PARENT, android.widget.FrameLayout.LayoutParams.MATCH_PARENT))
            requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        } else {
            if (root.parent == null) content.addView(root, 0, skinParams ?: android.widget.FrameLayout.LayoutParams(-1, -1))
            if (requestedOrientation != skinOrientation) requestedOrientation = skinOrientation
        }
        if (!dualHere) return
        val pres = object : android.app.Presentation(this, second!!) {
            override fun onCreate(savedInstanceState: Bundle?) {
                super.onCreate(savedInstanceState)
                // never takes focus, so the device's buttons keep going to the machine; anything
                // that still arrives here is handed over
                window?.addFlags(android.view.WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            }
            override fun dispatchKeyEvent(event: KeyEvent): Boolean = this@EmulatorActivity.dispatchKeyEvent(event)
            override fun dispatchGenericMotionEvent(ev: MotionEvent): Boolean = this@EmulatorActivity.dispatchGenericMotionEvent(ev)
        }
        if (swap) {
            val pv = newPicture()
            secondPicture = pv
            pres.setContentView(pv)
        } else {
            detach(root)
            pres.setContentView(root)
        }
        pres.setOnDismissListener { if (presentation === pres) { presentation = null; secondPicture = null } }
        runCatching { pres.show(); presentation = pres; presentationDisplay = second.displayId }.onFailure {
            // the display went away, or won't take a window: back to the skin here
            if (!swap) detach(root)
            detach(picture); picture = null; secondPicture = null
            if (root.parent == null) content.addView(root, 0, skinParams ?: android.widget.FrameLayout.LayoutParams(-1, -1))
            requestedOrientation = skinOrientation
        }
    }

    /** Takes the second screen down, bringing the skin back to this window if it was there. */
    private fun closeSecondScreen() {
        val pres = presentation ?: return
        presentation = null
        secondPicture = null
        ds2 = null
        val root = skinRoot
        if (root != null && root.parent != null && root.rootView === pres.window?.decorView) {
            detach(root)
            detach(picture); picture = null
            findViewById<android.view.ViewGroup>(android.R.id.content).addView(root, 0, skinParams ?: android.widget.FrameLayout.LayoutParams(-1, -1))
            requestedOrientation = skinOrientation
        }
        runCatching { pres.dismiss() }
    }

    // ---- fast forward ----
    @Volatile private var ffOn = false
    @Volatile private var ffHeld = false
    /** frames per screen refresh while fast-forwarding; 0 = as many as the phone manages */
    @Volatile private var ffSpeed = 4
    private var ffButton: android.widget.TextView? = null
    private val FF_SPEEDS = intArrayOf(2, 4, 8, 0)
    private fun ffLabel(sp: Int) = if (sp == 0) "max" else "${sp}×"

    private fun setFastForward(on: Boolean) {
        ffOn = on
        updateFfButton()
    }

    private fun updateFfButton() {
        val b = ffButton ?: return
        val on = ffOn || ffHeld
        b.text = if (on) "» ${ffLabel(ffSpeed)}" else "»"
        b.setTextColor(if (on) 0xFF000000.toInt() else 0xFFFFFFFF.toInt())
        (b.background as? android.graphics.drawable.GradientDrawable)?.setColor(if (on) 0xE6FFD34F.toInt() else 0x80000000.toInt())
    }

    /** A small button over the machine: tap to turn fast forward on and off; drag to move it (remembered per machine). */
    @SuppressLint("ClickableViewAccessibility")
    private fun attachFastForwardButton() {
        val prefs = getSharedPreferences("settings", MODE_PRIVATE)
        ffSpeed = prefs.getInt("ff_speed", 4)
        if (!prefs.getBoolean("ff_button", true)) return
        val dm = resources.displayMetrics
        val size = (44 * dm.density).toInt()
        val b = android.widget.TextView(this).apply {
            gravity = android.view.Gravity.CENTER
            textSize = 15f
            typeface = android.graphics.Typeface.DEFAULT_BOLD
            setPadding((8 * dm.density).toInt(), 0, (8 * dm.density).toInt(), 0)
            minWidth = size
            background = android.graphics.drawable.GradientDrawable().apply { cornerRadius = size / 2f; setColor(0x80000000.toInt()) }
            alpha = 0.85f
        }
        ffButton = b
        updateFfButton()
        addContentView(b, android.widget.FrameLayout.LayoutParams(android.widget.FrameLayout.LayoutParams.WRAP_CONTENT, size))
        // position: saved as fractions of the screen; default near the top right
        b.post {
            val root = b.parent as? View ?: return@post
            val fx = prefs.getFloat("ff_x_${machine.id}", 0.84f)
            val fy = prefs.getFloat("ff_y_${machine.id}", 0.02f)
            b.x = (fx * root.width).coerceIn(0f, (root.width - b.width).toFloat().coerceAtLeast(0f))
            b.y = (fy * root.height).coerceIn(0f, (root.height - b.height).toFloat().coerceAtLeast(0f))
        }
        var downX = 0f; var downY = 0f; var startX = 0f; var startY = 0f; var moved = false
        b.setOnTouchListener { v, e ->
            val root = v.parent as View
            when (e.actionMasked) {
                MotionEvent.ACTION_DOWN -> { downX = e.rawX; downY = e.rawY; startX = v.x; startY = v.y; moved = false }
                MotionEvent.ACTION_MOVE -> {
                    val dx = e.rawX - downX; val dy = e.rawY - downY
                    if (moved || dx * dx + dy * dy > 400f) {
                        moved = true
                        v.x = (startX + dx).coerceIn(0f, (root.width - v.width).toFloat())
                        v.y = (startY + dy).coerceIn(0f, (root.height - v.height).toFloat())
                    }
                }
                MotionEvent.ACTION_UP -> {
                    if (moved) prefs.edit().putFloat("ff_x_${machine.id}", v.x / root.width).putFloat("ff_y_${machine.id}", v.y / root.height).apply()
                    else { v.performHapticFeedback(android.view.HapticFeedbackConstants.KEYBOARD_TAP); setFastForward(!ffOn) }
                }
            }
            true
        }
    }

    private fun showFastForwardMenu() {
        paused = true
        val prefs = getSharedPreferences("settings", MODE_PRIVATE)
        val names = FF_SPEEDS.map { if (it == 0) "As fast as possible" else "${it}× speed" }.toMutableList<CharSequence>()
        val shown = prefs.getBoolean("ff_button", true)
        names += if (shown) "Hide the » button" else "Show the » button"
        AlertDialog.Builder(this)
            .setTitle("Fast forward (now ${if (ffOn) "on" else "off"}, ${ffLabel(ffSpeed)})")
            .setItems(names.toTypedArray()) { _, w ->
                paused = false
                if (w < FF_SPEEDS.size) {
                    ffSpeed = FF_SPEEDS[w]
                    prefs.edit().putInt("ff_speed", ffSpeed).apply()
                    setFastForward(true)
                } else {
                    prefs.edit().putBoolean("ff_button", !shown).apply()
                    if (shown) { (ffButton?.parent as? android.view.ViewGroup)?.removeView(ffButton); ffButton = null }
                    else attachFastForwardButton()
                }
            }
            .setNeutralButton(if (ffOn) "Turn off" else "Turn on") { _, _ -> paused = false; setFastForward(!ffOn) }
            .setOnCancelListener { paused = false }
            .show()
    }

    private fun globeChannel(c: Int) {
        synchronized(coreLock) { Native.setOption(handle, 100, c) }
        getSharedPreferences("settings", MODE_PRIVATE).edit().putInt("tvglobe_channel", c).apply()
    }

    private fun pickGlobeChannel() {
        val v = tvGlobe ?: return
        AlertDialog.Builder(this).setTitle("Channel")
            .setItems(Array(GlobeView.CHANNELS.size) { "${it + 1}  ${GlobeView.CHANNELS[it]}" }) { _, i -> v.setChannel(i + 1) }
            .show()
    }

    /** the places on the globe by their English names; the one chosen is touched with the pen */
    private fun findOnGlobe() {
        val v = tvGlobe ?: return
        val all = v.places.distinctBy { it.name }.sortedBy { it.name }          // a capital named like its country is the country
        val adapter = android.widget.ArrayAdapter(this, android.R.layout.simple_list_item_1, all.map { it.name }.toMutableList())
        val box = android.widget.LinearLayout(this).apply { orientation = android.widget.LinearLayout.VERTICAL; setPadding(48, 16, 48, 0) }
        val field = android.widget.EditText(this).apply { hint = "Name of a country, capital, island or sea"; isSingleLine = true }
        val list = android.widget.ListView(this).apply { this.adapter = adapter }
        box.addView(field); box.addView(list)
        val dialog = AlertDialog.Builder(this).setTitle("Find a place").setView(box).setNegativeButton("Cancel", null).create()
        field.addTextChangedListener(object : android.text.TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
            override fun onTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {
                adapter.clear(); adapter.addAll(all.map { it.name }.filter { it.contains(s?.toString()?.trim() ?: "", true) })
            }
            override fun afterTextChanged(s: android.text.Editable?) {}
        })
        list.setOnItemClickListener { _, _, i, _ -> adapter.getItem(i)?.let { n -> all.firstOrNull { it.name == n }?.let { v.touch(it) } }; dialog.dismiss() }
        dialog.show()
    }

    /** draws the game's text in English, or leaves it alone; false if the translation couldn't be read */
    private fun applyTranslation(on: Boolean): Boolean {
        val text = if (on) Translations.text(this, machine.id) ?: return false else null
        val err = synchronized(coreLock) { Native.translate(handle, text) } ?: return true
        android.util.Log.e("PocketPlug", "translation: $err")
        Toast.makeText(this, "The translation couldn't be loaded", Toast.LENGTH_LONG).show()
        return false
    }

    private fun showMenu() {
        paused = true
        val prefs = getSharedPreferences("settings", MODE_PRIVATE)
        // a C64 or CP/M state belongs to the game that is in
        val stateFile = cartFile?.let { RomStore.cartStateFile(this, machine, it) } ?: RomStore.stateFile(this, machine).let { f ->
            c64Game?.let { g -> java.io.File(f.parentFile, "${c64Lib}_${Integer.toHexString(g.files[0].name.hashCode())}.state") } ?: elkGame?.let { g -> java.io.File(f.parentFile, "electron_${Integer.toHexString(g.files[0].name.hashCode())}.state") } ?: homeGame?.let { g -> java.io.File(f.parentFile, "${machine.id}_${Integer.toHexString(g.files[0].name.hashCode())}.state") } ?: palmGame?.let { g -> java.io.File(f.parentFile, "${machine.id}_${Integer.toHexString(g.title.hashCode())}.state") } ?: msxGame?.let { g -> java.io.File(f.parentFile, "${machine.id}_${Integer.toHexString(g.files[0].name.hashCode())}.state") } ?: cpmGame?.let { g -> java.io.File(f.parentFile, "cpm_${Integer.toHexString(g.title.hashCode())}.state") } ?: f
        }
        val items = ArrayList<Pair<String, () -> Unit>>()
        items += "Resume" to {}
        items += "Fast forward: ${if (ffOn) "on" else "off"} (${ffLabel(ffSpeed)})..." to { showFastForwardMenu() }
        if (resizable() != null) items += "Resize the screen" to { startResize() }
        if (Translations.available(this, machine.id)) {
            val on = Translations.isOn(this, machine.id)
            items += (if (on) "English translation (by AI): on (turn off)" else "Translate to English (by AI)...") to {
                if (on) { Translations.set(this, machine.id, false); applyTranslation(false) }
                else {
                    paused = true
                    AlertDialog.Builder(this)
                        .setTitle("Translate to English?")
                        .setMessage(Translations.about(machine.id))
                        .setPositiveButton("Turn on") { _, _ -> if (applyTranslation(true)) Translations.set(this, machine.id, true); paused = false }
                        .setNegativeButton("Cancel") { _, _ -> paused = false }
                        .setOnCancelListener { paused = false }
                        .show()
                }
            }
        }
        if (machine.skin == Skin.CAMERA_TOY) {
            if (!camAllowed()) items += "Use the phone's camera as the lens" to {
                requestPermissions(arrayOf(android.Manifest.permission.CAMERA), CAM_REQUEST)
            } else items += "Lens: ${if (camFront()) "front (selfie) camera" else "back camera"} (switch)" to {
                getSharedPreferences("settings", MODE_PRIVATE).edit().putBoolean("camfront_${machine.id}", !camFront()).apply()
                stopToyCamera(); startToyCamera()
            }
        }
        if (machine.id == "epo_mail") items += "Memory mascot: ${if (mascotIn > 0) MASCOTS[mascotIn - 1] else "none"}..." to { pickMascot() }
        if (ScanCards.forMachine(machine.id).isNotEmpty()) items += "Choose a card to scan..." to { paused = false; pickCard() }
        if (racketGame) items += ((if (walks) "Count steps with the phone" else "Swing the phone to play") + if (swingOn()) ": on" else ": off") to {
            val on = !swingOn()
            getSharedPreferences("settings", MODE_PRIVATE).edit().putBoolean("swing_${machine.id}", on).apply()
            updateSwing()
            if (on) Toast.makeText(this, "Hold on tight: a short flick is enough. It's best with the picture on another screen.", Toast.LENGTH_LONG).show()
        }
        // a second screen: machines split by DualScreen have their own item (below); the rest use this one
        if (ds != null) dsMenu(items)
        else if (pictureOk && dual == null) {
            if (presentation != null || secondDisplay() != null) {
                val p = getSharedPreferences("settings", MODE_PRIVATE)
                val on = p.getBoolean(DualScreen.PREF, true)
                items += (if (on) "Dual screen: on (turn off)" else "Dual screen: off (turn on)") to {
                    p.edit().putBoolean(DualScreen.PREF, !on).apply(); updateScreens()
                }
                if (on) items += "Swap the screens" to {
                    p.edit().putBoolean(DualScreen.SWAP, !p.getBoolean(DualScreen.SWAP, false)).apply(); updateScreens()
                }
            } else {
                items += (if (fillOn()) "Show the skin and its controls" else "Fill the screen (play with buttons)") to {
                    getSharedPreferences("settings", MODE_PRIVATE).edit().putBoolean("fill_${machine.id}", !fillOn()).apply(); updateScreens()
                }
            }
        } else if (pictureOk && dual != null && secondDisplay() == null) {
            items += (if (fillOn()) "Show the skin and its controls" else "Fill the screen (play with buttons)") to {
                getSharedPreferences("settings", MODE_PRIVATE).edit().putBoolean("fill_${machine.id}", !fillOn()).apply(); updateScreens()
            }
        }
        if (machine.skin != Skin.DESKTOP_3B1 && machine.skin != Skin.ACORN && machine.skin != Skin.KIDS_LAPTOP && machine.skin != Skin.BBC && machine.skin != Skin.CPM && machine.skin != Skin.BK) items += (if (stateFile.exists()) "Load state" else "Load state (none saved)") to {
            if (stateFile.exists()) {
                val ok = synchronized(coreLock) { Native.loadState(handle, stateFile.absolutePath) }
                Toast.makeText(this, if (ok) "State loaded" else "Couldn't load state", Toast.LENGTH_SHORT).show()
            }
        }
        if (pet != null || livePet) {
            items += (if (livePet) "Reset (the pin hole)" else "Reset (pin hole on the back)") to {
                paused = true
                AlertDialog.Builder(this)
                    .setMessage("Reset the pet? A new egg will appear and the current pet is gone.")
                    .setPositiveButton("Reset") { _, _ -> synchronized(coreLock) { Native.reset(handle) }; saveLive(); paused = false }
                    .setNegativeButton("Cancel") { _, _ -> paused = false }
                    .setOnCancelListener { paused = false }
                    .show()
            }
            if (machine.id == "tama") {
                items += (if (petStyle() == "reef") "Shell: deep-sea reef" else "Shell: classic teal") to {
                    prefs.edit().putString("shell_${machine.id}", if (petStyle() == "reef") "gen1" else "reef").apply()
                    saveLive()
                    recreate()
                }
            }
            if (machine.id == "oceanpet") {
                items += (if (gentle()) "Mode: gentle (never dies)" else "Mode: classic (can die)") to {
                    prefs.edit().putBoolean("gentle_${machine.id}", !gentle()).apply()
                    synchronized(coreLock) { Native.setOption(handle, 1, if (gentle()) 1 else 0) }
                    Toast.makeText(this, if (gentle()) "Gentle: neglect makes it sad or sick, but it never dies"
                        else "Classic: like the original, neglect can be fatal", Toast.LENGTH_LONG).show()
                }
            }
            items += (if (realTime()) "While closed: time keeps running" else "While closed: time stops") to {
                prefs.edit().putBoolean("realtime_${machine.id}", !realTime()).apply()
                Toast.makeText(this, if (realTime()) "Your pet lives on while the app is closed"
                    else "Your pet's time stops while the app is closed", Toast.LENGTH_LONG).show()
            }
        } else {
            items += "Reset" to { synchronized(coreLock) { Native.reset(handle) } }
            if (workstation == null && nixie == null && ds == null) items += (if (tv.scanlines) "Scanlines: on" else "Scanlines: off") to {
                tv.scanlines = !tv.scanlines
                prefs.edit().putBoolean("scanlines", tv.scanlines).apply()
                tv.invalidate()
            }
        }
        dual?.let { d ->
            if (d.available) items += (if (d.enabled) "Dual screen: on (turn off)" else "Dual screen: off (turn on)") to {
                d.enabled = !d.enabled
            }
            if (d.available && d.enabled) items += "Swap the screens" to { d.swapped = !d.swapped }
        }
        if (machine.setup.isNotEmpty()) items += "Getting started steps" to {
            prefs.edit().putBoolean("setup_hidden_${machine.id}", false).apply()
            setupBubble?.show(true)
        }
        if (workstation != null && !machine.id.startsWith("bitgrp") && machine.id != "blit" && machine.skin != Skin.BK) items += "Disks..." to { showDiskMenu() }
        if (machine.skin == Skin.BK) {
            items += "Programs (.bin)..." to { showBkMenu() }
            val col = prefs.getBoolean("bk_colour", true)
            items += (if (col) "Monitor: colour (tap for black and white)" else "Monitor: black and white (tap for colour)") to {
                prefs.edit().putBoolean("bk_colour", !col).apply()
                synchronized(coreLock) { Native.setOption(handle, 0, if (!col) 1 else 0) }
            }
        }
        if (machine.id.startsWith("bitgrp") || machine.id == "blit") {
            val key = if (machine.id == "blit") "blit_loop" else "bitgraph_loop"
            val loop = prefs.getBoolean(key, true)
            items += (if (loop) "Host port: loopback plug (tap for nothing)" else "Host port: nothing (tap for a loopback plug)") to {
                prefs.edit().putBoolean(key, !loop).apply()
                synchronized(coreLock) { Native.setOption(handle, 0, if (!loop) 1 else 0) }
            }
        }
        if (atari != null) items += "Disks & cartridges..." to { showAtariMenu() }
        if (bmaster != null && machine.badge == "l3") {
            val col40 = prefs.getInt("bml3_40col", 0)
            items += (if (col40 == 1) "Power-on mode: 40 columns (tap for 80, restarts)" else "Power-on mode: 80 columns (tap for 40, restarts)") to {
                val n = 1 - col40
                prefs.edit().putInt("bml3_40col", n).apply()
                synchronized(coreLock) { Native.setOption(handle, 0, n); Native.reset(handle) }
            }
            val il = prefs.getInt("bml3_interlace", 1)
            items += (if (il == 1) "Interlace: on, 400 lines (tap for off, restarts)" else "Interlace: off, 200 lines (tap for on, restarts)") to {
                val n = 1 - il
                prefs.edit().putInt("bml3_interlace", n).apply()
                synchronized(coreLock) { Native.setOption(handle, 1, n); Native.reset(handle) }
            }
        }
        if (electron != null) {
            val names = listOf("V3.50 (1987)", "V3.41 (1985)", "V2.07 (1985)")
            val v = prefs.getInt("m2105_rom", 0)
            items += "Terminal ROMs: ${names[v]} (tap for ${names[(v + 1) % 3]}, restarts)" to {
                val n = (v + 1) % 3
                prefs.edit().putInt("m2105_rom", n).apply()
                synchronized(coreLock) { Native.setOption(handle, 0, n) }
            }
        }
        if (msx != null && machine.id == "bruc100a") {
            val names = listOf("v1.3", "v1.2", "v1.1")
            val fw = prefs.getInt("bruc100a_fw", 0)
            items += "Firmware: ${names[fw]} (tap for ${names[(fw + 1) % 3]}, restarts)" to {
                val n = (fw + 1) % 3
                prefs.edit().putInt("bruc100a_fw", n).apply()
                synchronized(coreLock) { Native.setOption(handle, 0, n) }
            }
        }
        if (bit90 != null) {
            items += "Cartridges..." to { showAdamMenu() }
            val basic = prefs.getInt("bit90_basic", 1)
            items += (if (basic == 1) "BASIC 3.1 (tap for 3.0, restarts)" else "BASIC 3.0 (tap for 3.1, restarts)") to {
                val nb = 1 - basic
                prefs.edit().putInt("bit90_basic", nb).apply()
                synchronized(coreLock) { Native.setOption(handle, 0, nb) }
            }
        }
        coleco?.let { v ->
            items += "Controllers: ${ColecoBits.KIND_NAMES[ColecoBits.KINDS.indexOf(v.kind)]}..." to { pickColecoControls() }
            if (v.kind == ColecoBits.HAND || v.kind == ColecoBits.SUPER_ACTION) {
                val two = prefs.getBoolean("coleco_two", false)
                items += (if (two) "Show one controller" else "Show two controllers") to { prefs.edit().putBoolean("coleco_two", !two).apply(); plugColeco() }
            }
        }
        if (acorn != null) items += "Disks & files..." to { showAcornMenu() }
        if (bbc != null) {
            items += "Discs & tapes..." to { showBbcMenu() }
            val cur = prefs.getBoolean("bbc_cursor_${machine.id}", false)
            items += (if (cur) "Pad presses: the cursor keys" else "Pad presses: Z X : /") to {
                prefs.edit().putBoolean("bbc_cursor_${machine.id}", !cur).apply()
                synchronized(coreLock) { Native.setOption(handle, 1, if (cur) 0 else 1) }
                bbc?.padLabels = if (cur) arrayOf("Z", "X", ":", "/") else arrayOf("←", "→", "↑", "↓")
            }
        }
        if (raOn) items += (RetroAch.displayName(this)?.let { "RetroAchievements: $it..." } ?: "RetroAchievements: sign in...") to { showRetroAchMenu() }
        if (pc98 != null) {
            items += "Disks..." to { showPc98Menu() }
            val speedNames = if (machine.id == "pc9801") PC98_SPEEDS_9801 else PC98_SPEEDS_9821
            val sp = prefs.getInt("pc98_speed_${machine.id}", if (machine.id == "pc9801") 0 else 1)
            items += "CPU speed: ${speedNames[sp]}... (restarts)" to {
                paused = true
                AlertDialog.Builder(this)
                    .setTitle("CPU speed")
                    .setSingleChoiceItems(speedNames, sp) { d, w ->
                        prefs.edit().putInt("pc98_speed_${machine.id}", w).apply()
                        synchronized(coreLock) { Native.setOption(handle, 0, w) }
                        d.dismiss(); paused = false
                    }
                    .setOnCancelListener { paused = false }
                    .show()
            }
            val sb = prefs.getInt("pc98_sound_${machine.id}", 0)
            val boards = if (machine.id == "pc9801") PC98_BOARDS_9801 else PC98_BOARDS_9821
            items += "Sound board: ${boards[sb]}... (restarts)" to {
                paused = true
                AlertDialog.Builder(this)
                    .setTitle("Sound board")
                    .setSingleChoiceItems(boards, sb) { d, w ->
                        prefs.edit().putInt("pc98_sound_${machine.id}", w).apply()
                        synchronized(coreLock) { Native.setOption(handle, 1, w) }
                        d.dismiss(); paused = false
                    }
                    .setOnCancelListener { paused = false }
                    .show()
            }
        }
        if (gameBoy != null && machine.id == "gp32") {
            val names = listOf(2 to "faster, for a fast phone", 3 to "normal", 4 to "lighter", 5 to "lightest"); val cpi = prefs.getInt("gp32_cpi", 3)
            items += "Speed of its processor: ${names.firstOrNull { it.first == cpi }?.second}..." to { townsMenu("Speed of its processor", names.map { (n, s) -> (if (n == cpi) "● " else "") + s.replaceFirstChar { it.uppercase() } to { prefs.edit().putInt("gp32_cpi", n).apply(); synchronized(coreLock) { Native.setOption(handle, 1, n) }; Unit } }) }
            val mn = prefs.getInt("gp32_menu", 0)
            items += (if (mn == 1) "Starts with: the GP32's own menu (tap to go straight to the game)" else "Starts with: the game (tap for the GP32's own menu, restarts)") to { prefs.edit().putInt("gp32_menu", 1 - mn).apply(); if (mn == 0) recreate() }
        } else if (gameBoy != null) {
            if (machine.id == "gameboy") {
                val on = listOf("a Game Boy", "a Super Game Boy, with borders and colours where the game has them", "a Game Boy Color", "a Game Boy Advance"); val key = "gb_on_${cartFile?.name}"; val now = prefs.getInt(key, 0)
                items += "Played on: ${on[now].substringBefore(',')}... (restarts)" to { townsMenu("Play this game on", on.mapIndexed { i, n -> (if (i == now) "● " else "") + n.replaceFirstChar { it.uppercase() } to { prefs.edit().putInt(key, i).apply(); recreate() } }) }
                val shades = listOf("green", "the Pocket's grey", "lit in blue-green", "black and white"); val sh = prefs.getInt("gb_shades", 0)
                if (now == 0) items += "Screen: ${shades[sh]}..." to { townsMenu("Screen", shades.mapIndexed { i, n -> (if (i == sh) "● " else "") + n.replaceFirstChar { it.uppercase() } to { prefs.edit().putInt("gb_shades", i).apply(); synchronized(coreLock) { Native.setOption(handle, 1, i) }; Unit } }) }
            }
            fun flip(key: String, option: Int, on: String, off: String) { val n = prefs.getInt(key, 0); items += (if (n == 1) on else off) to { prefs.edit().putInt(key, 1 - n).apply(); synchronized(coreLock) { Native.setOption(handle, option, 1 - n) }; Unit } }
            flip("${machine.id}_ghost", 2, "Moving things leave a trail, as on the real screen (tap for a clear one)", "Screen: clear (tap for the real one's trails, which a few games blink for)")
            if (machine.id != "gameboy") flip("${machine.id}_dull", 3, "Colours: soft, as on the real screen (tap for bright ones)", "Colours: bright (tap for the real screen's softer ones)")
            if (machine.id == "gba") { val sp = prefs.getInt("gba_sp", 0)
                items += (if (sp == 1) "Looks like: the Game Boy Advance SP (tap for the original)" else "Looks like: the original Game Boy Advance (tap for the SP)") to { prefs.edit().putInt("gba_sp", 1 - sp).apply(); SkinPreview.cacheFile(this, machine).delete(); gameBoy?.kind = if (sp == 1) GameBoyView.ADVANCE else GameBoyView.SP }
                if (isEReader) {
                    items.add(0, "Swipe a card..." to { showECards() })
                    if (picBits and (1 shl 29) != 0) items.add(1, "Take back the cards that are waiting" to { synchronized(coreLock) { Native.mediaInsert(handle, 5, "") }; Unit })
                }
                val sun = prefs.getInt("gba_sun", 5)
                items += "Sunlight for cartridges that feel it: ${sun * 10}%..." to { townsMenu("Sunlight", (0..10).map { i -> (if (i == sun) "● " else "") + "${i * 10}%" to { prefs.edit().putInt("gba_sun", i).apply(); synchronized(coreLock) { Native.setOption(handle, 4, i) }; Unit } }) } }
        }
        heldCart?.let { v ->
            if (v.lynx) {
                val key = "lynx_turn_${cartFile?.name}"; val now = prefs.getInt(key, 0); val names = listOf("as the game says", "lying", "upright, turned right", "upside down", "upright, turned left")
                items += "Picture: ${names[now]}..." to { townsMenu("Which way up (starts again)", names.mapIndexed { i, n -> (if (i == now) "● " else "") + n to { prefs.edit().putInt(key, i).apply(); synchronized(coreLock) { Native.setOption(handle, 0, i); Native.reset(handle) }; Unit } }) }
                val glow = prefs.getInt("lynx_glow", 0)
                items += (if (glow == 1) "Screen: with the old display's afterglow (tap for clear)" else "Screen: clear (tap for the old display's afterglow)") to { prefs.edit().putInt("lynx_glow", 1 - glow).apply(); synchronized(coreLock) { Native.setOption(handle, 1, 1 - glow) } }
            } else {
                val all = prefs.getInt("microvision_keys", 0)
                items += (if (all == 1) "Keys: all twelve (tap for the ones this game has)" else "Keys: the ones this game has (tap for all twelve)") to { prefs.edit().putInt("microvision_keys", 1 - all).apply(); synchronized(coreLock) { Native.setOption(handle, 1, 1 - all) } }
            }
        }
        if (gear != null) {
            val jp = prefs.getInt("gg_japan", 0)
            items += (if (jp == 1) "Console: Japanese (tap for European / American, restarts)" else "Console: European / American (tap for Japanese, restarts)") to {
                prefs.edit().putInt("gg_japan", 1 - jp).apply()
                synchronized(coreLock) { Native.setOption(handle, 0, 1 - jp); Native.reset(handle) }
            }
        }
        if (machine.id == "kim1") {
            items += "Load the program again" to { synchronized(coreLock) { Native.setOption(handle, 2, 0); Native.setOption(handle, 1, 1) }; kimOwn = false }
            items += (if (kimOwn) "Tape in the recorder: your own (tap for the program's)" else "Tape in the recorder: the program's (tap for your own)") to { kimOwn = !kimOwn; synchronized(coreLock) { Native.setOption(handle, 2, if (kimOwn) 1 else 0) } }
            items += "Rewind the tape" to { synchronized(coreLock) { Native.setOption(handle, 3, 1) } }
            val fast = prefs.getInt("kim_fast", 1); val more = prefs.getInt("kim_more", 0)
            items += (if (fast == 1) "Tapes: high speed (tap for the real speed)" else "Tapes: real speed (tap for high speed)") to { prefs.edit().putInt("kim_fast", 1 - fast).apply(); synchronized(coreLock) { Native.setOption(handle, 4, 1 - fast) } }
            items += (if (more == 1) "Memory: 5 KB (tap for 1 KB, as it was sold)" else "Memory: 1 KB (tap for 5 KB)") to { prefs.edit().putInt("kim_more", 1 - more).apply(); synchronized(coreLock) { Native.setOption(handle, 11, 1 - more) } }
        }
        retro?.let { v ->
            if (v.look == ConsoleLook.CHANNELF) for ((id, k, off, on) in listOf(listOf("2", "left", "Controller: the right one (use the left one)", "Controller: the left one (use the right one)"),
                listOf("1", "pal", "Console: American, 60 Hz (change to European)", "Console: European, 50 Hz (change to American)"))) {
                val key = "channelf_${k}_${cartFile?.name}"; val now = prefs.getInt(key, 0)
                items += (if (now == 1) on else off) to { prefs.edit().putInt(key, 1 - now).apply(); synchronized(coreLock) { Native.setOption(handle, id.toInt(), 1 - now); refresh = Native.videoInfo(handle)[2] / 1000.0 } }
            }
            if (v.look.isIntv) { val key = "intv_swap_${cartFile?.name}"; val now = prefs.getInt(key, 0)
                items += (if (now == 1) "Controllers: changed over, you have the right one (put them back)" else "Change the two controllers over (some games use the right one)") to { prefs.edit().putInt(key, 1 - now).apply(); synchronized(coreLock) { Native.setOption(handle, 10, 1 - now) } } }
            if (v.look == ConsoleLook.JAGUAR) {
                fun set(id: Int, n: Int) { synchronized(coreLock) { Native.setOption(handle, id, n); refresh = Native.videoInfo(handle)[2] / 1000.0 } }
                val pal = prefs.getInt("jaguar_pal_${cartFile?.name}", 0); val logo = prefs.getInt("jaguar_logo", 0); val fine = prefs.getInt("jaguar_fine", 0); val fast = prefs.getInt("jaguar_fast_${cartFile?.name}", 0); val names = listOf("as made", "1.5 x", "2 x")
                items += (if (pal == 1) "Console: European, 50 Hz (change to American, starts again)" else "Console: American, 60 Hz (change to European, starts again)") to { prefs.edit().putInt("jaguar_pal_${cartFile?.name}", 1 - pal).apply(); set(0, 1 - pal) }
                items += (if (logo == 1) "Start: with the console's own (tap for straight into the game)" else "Start: straight into the game (tap for the console's own, which a few games need)") to { prefs.edit().putInt("jaguar_logo", 1 - logo).apply(); set(1, 1 - logo) }
                items += (if (fine == 1) "Shading: smoother than the real one (change back)" else "Shading: as on the real one (tap for smoother)") to { prefs.edit().putInt("jaguar_fine", 1 - fine).apply(); set(2, 1 - fine) }
                items += "Graphics processor: ${names[fast]} (tap for ${names[(fast + 1) % 3]}; faster helps some 3D games)" to { prefs.edit().putInt("jaguar_fast_${cartFile?.name}", (fast + 1) % 3).apply(); set(3, (fast + 1) % 3) }
            }
            if (v.look == ConsoleLook.A2600 || v.look == ConsoleLook.A7800) {
                val names = listOf("Left difficulty" to listOf("B (easier)", "A (harder)"), "Right difficulty" to listOf("B (easier)", "A (harder)"), "TV" to listOf("colour", "black and white"))
                for ((i, n) in names.withIndex()) if (i < 2 || v.look == ConsoleLook.A2600) { val key = "${machine.id}_sw${i}_${cartFile?.name}"; val now = prefs.getInt(key, if (machine.id == "a7800" && i == 1) 1 else 0)
                    items += "${n.first} switch: ${n.second[now]}" to { prefs.edit().putInt(key, 1 - now).apply(); synchronized(coreLock) { Native.setOption(handle, i, 1 - now) } } }
            }
        }
        if (cdi != null) {
            val n = cdiNtsc(); val speed = prefs.getInt("cdi_speed_${cartFile?.name}", 4); val auto = prefs.getInt("cdi_auto", 1)
            items += (if (n == 1) "Player: American, 60 Hz (change to European, restarts)" else "Player: European, 50 Hz (change to American, restarts)") to {
                prefs.edit().putInt("cdi_ntsc_${cartFile?.name}", 1 - n).apply(); synchronized(coreLock) { Native.setOption(handle, 1, 1 - n); Native.reset(handle); refresh = Native.videoInfo(handle)[2] / 1000.0 } }
            items += "The pad's speed: $speed of 9" to {
                android.app.AlertDialog.Builder(this).setTitle("How fast the pad moves the pointer").setSingleChoiceItems(Array(9) { "${it + 1}" }, speed - 1) { d, w ->
                    prefs.edit().putInt("cdi_speed_${cartFile?.name}", w + 1).apply(); synchronized(coreLock) { Native.setOption(handle, 2, w + 1) }; d.dismiss() }.show() }
            items += (if (auto == 1) "Discs start by themselves (show the player's own screen instead)" else "The player's own screen comes first (start discs by themselves instead)") to {
                prefs.edit().putInt("cdi_auto", 1 - auto).apply(); synchronized(coreLock) { Native.setOption(handle, 3, 1 - auto); Native.reset(handle) } }
        }
        if (machine.id == "gamecom") { val n = prefs.getInt("gamecom_grey", 0)
            items += (if (n == 1) "Screen: shades of grey (tap for the real one's green)" else "Screen: green, as the real one (tap for shades of grey)") to { prefs.edit().putInt("gamecom_grey", 1 - n).apply(); synchronized(coreLock) { Native.setOption(handle, 7, 1 - n) } } }
        if (digi != null) {
            val tv = prefs.getInt("digiblast_tv", 0)
            items += (if (tv == 1) "Picture: as on a television (tap for its own screen)" else "Picture: its own screen (tap for the television's)") to { prefs.edit().putInt("digiblast_tv", 1 - tv).apply(); synchronized(coreLock) { Native.setOption(handle, 1, 1 - tv) } }
            val names = listOf(2 to "smoother films, needs a fast phone", 3 to "normal", 4 to "lighter", 5 to "lightest"); val cpi = prefs.getInt("digiblast_cpi", 3)
            items += "Speed of its processor: ${names.firstOrNull { it.first == cpi }?.second}..." to { townsMenu("Speed of its processor", names.map { (n, s) -> (if (n == cpi) "● " else "") + s to { prefs.edit().putInt("digiblast_cpi", n).apply(); synchronized(coreLock) { Native.setOption(handle, 2, n) }; Unit } }) }
        }
        if (cd32 != null && machine.id == "cdtv") {
            val key = "cdtv_mouse_${cartFile?.name}"; val n = prefs.getInt(key, 0)
            items += (if (n == 1) "Remote control: a mouse (tap for the joystick)" else "Remote control: a joystick (tap for the mouse)") to { prefs.edit().putInt(key, 1 - n).apply(); synchronized(coreLock) { Native.setOption(handle, 4, 1 - n) } }
        }
        if (cd32 != null) {
            for ((key, on, off) in listOf(Triple("cd32_ntsc_${cartFile?.name}", "Console: American, NTSC (change to PAL, restarts)", "Console: European, PAL (change to NTSC, restarts)"),
                Triple("cd32_fast_${cartFile?.name}", "Memory: 8 MB added (take it out, restarts)", "Memory: 2 MB (add 8 MB, restarts)")).take(if (machine.id == "cdtv") 1 else 2)) {
                val n = prefs.getInt(key, 0)
                items += (if (n == 1) on else off) to { prefs.edit().putInt(key, 1 - n).apply(); synchronized(coreLock) { Native.setOption(handle, if (key.startsWith("cd32_ntsc")) 1 else 3, 1 - n); Native.reset(handle) } }
            }
        }
        if (classic != null) {
            val names = arrayOf<CharSequence>("As the game says", "American", if (machine.skin != Skin.GENESIS) "European" else "Japanese", if (machine.skin == Skin.NES) "Famicom (Japan)" else if (machine.skin == Skin.MASTER_SYSTEM) "Japanese" else "European")
            val now = prefs.getInt("region_${machine.id}", 0)
            items += "Console: ${names[now]}... (restarts)" to { townsMenu("Console", names.mapIndexed { i, n -> (if (i == now) "● " else "") + n to { prefs.edit().putInt("region_${machine.id}", i).apply(); recreate() } }) }
            if (machine.skin == Skin.GENESIS) {
                val three = prefs.getInt("gen_three", 0)
                items += (if (three == 1) "Pads: three buttons (tap for six)" else "Pads: six buttons (tap for three, which a few old games want)") to {
                    prefs.edit().putInt("gen_three", 1 - three).apply(); classic?.six = three == 1; synchronized(coreLock) { Native.setOption(handle, 1, 1 - three); Native.reset(handle) }
                }
            } else if (machine.skin == Skin.MASTER_SYSTEM) {
                fun pick(title: String, key: String, option: Int, all: List<String>, note: String = "") {
                    val v = prefs.getInt(key, 0)
                    items += "$title: ${all[v]}...$note" to { townsMenu(title, all.mapIndexed { i, n -> (if (i == v) "● " else "") + n.replaceFirstChar { it.uppercase() } to { prefs.edit().putInt(key, i).apply(); synchronized(coreLock) { Native.setOption(handle, option, i) } } }) }
                }
                pick("First port", nesPortKey(), 1, listOf("as the game wants", "a pad", "the light gun (touch the picture)", "the paddle (touch the picture)"))
                pick("FM sound", "sms_fm", 2, listOf("in a Japanese console", "always", "never"), " (restarts)")
                pick("3-D glasses", "sms_glasses", 3, listOf("one eye's picture", "red and cyan glasses", "both pictures, flickering"))
            } else {
                val ports = listOf("as the game says", "a second pad", "the light gun", "the paddle"); val port = prefs.getInt(nesPortKey(), 0)
                items += "Second port: ${ports[port]}..." to { townsMenu("Second port (gun and paddle: touch the picture)", ports.mapIndexed { i, n -> (if (i == port) "● " else "") + n.replaceFirstChar { it.uppercase() } to { prefs.edit().putInt(nesPortKey(), i).apply(); synchronized(coreLock) { Native.setOption(handle, 1, i) } } }) }
                val sp = prefs.getInt("nes_sprites", 0)
                items += (if (sp == 1) "Sprites: no flicker (tap for the real console's)" else "Sprites: flicker as on the console (tap to stop it)") to { prefs.edit().putInt("nes_sprites", 1 - sp).apply(); synchronized(coreLock) { Native.setOption(handle, 2, 1 - sp) } }
            }
        }
        if (msx2 != null) {
            items += "Cartridges, disks and tapes..." to { showMsxGames() }
            msxGame?.let { g -> items += "Start ${g.title} again" to { playMsx(g) } }
            items += "What the pad presses..." to { chooseMsxKeys() }
            val hz = prefs.getInt("msx_hz", 0); val hzs = listOf("as the game sets it", "always 50 Hz", "always 60 Hz")
            items += "Speed: ${hzs[hz]}... (restarts)" to { townsMenu("Pictures a second", hzs.mapIndexed { i, n -> n.replaceFirstChar { it.uppercase() } to { prefs.edit().putInt("msx_hz", i).apply(); synchronized(coreLock) { Native.setOption(handle, 1, i) }; playMsx(msxGame) } }) }
        }
        if (calculator != null) {
            items += "Programs and games..." to { showCalculatorFiles() }
            items += "Stop a program (ON with the third menu key)" to { synchronized(coreLock) { Native.setOption(handle, 9, 1) } }
            if (machine.id != "hp49g") {
                val card = prefs.getInt("calc_card_${machine.id}", 0)
                items += (if (card == 1) "Memory card in port 1: 128 KB (take it out)" else "Memory card in port 1: none (put in one of 128 KB)") to {
                    prefs.edit().putInt("calc_card_${machine.id}", 1 - card).apply(); synchronized(coreLock) { Native.setOption(handle, 8, 1 - card); Native.setOption(handle, 9, 1) }
                }
            }
            items += "Empty its memory (start over)..." to {
                paused = true
                AlertDialog.Builder(this).setTitle("Empty its memory?").setMessage("Everything on the calculator goes: programs, games and what they saved. The files you added stay in the app.")
                    .setPositiveButton("Empty it") { _, _ -> synchronized(coreLock) { Native.setOption(handle, 10, 1) }; calculatorMemory().delete(); startCalculator(); paused = false }
                    .setNegativeButton("Keep it") { _, _ -> paused = false }.setOnCancelListener { paused = false }.show()
            }
        }
        if (palm != null) {
            items += "Games..." to { showPalmGames() }
            palmGame?.let { g ->
                items += "Start ${g.title} again" to { startPalm(g) }
                val p = g.programs
                if (p.size > 1) items += "What starts it: ${palmStart(g)}..." to { townsMenu("What starts ${g.title}?", p.map { d -> d.name to { prefs.edit().putString("palm_start_${g.title}", d.name).apply(); startPalm(g) } }) }
            }
            items += "Type text..." to { typePalm() }
            items += "What the pad presses..." to { choosePalmKeys() }
            items += (if (palm?.area == true) "Sideways: writing area shown (tap for a bigger screen)" else "Sideways: big screen (tap to show the writing area)") to {
                palm?.let { v -> v.area = !v.area; prefs.edit().putBoolean("palm_area", v.area).apply() }
            }
            if (machine.id == "palmvx" || machine.id == "palmiii") {
                val w = prefs.getInt("palm_white", 0)
                items += (if (w == 1) "Screen: black on white (tap for the real green)" else "Screen: the real green (tap for black on white)") to { prefs.edit().putInt("palm_white", 1 - w).apply(); synchronized(coreLock) { Native.setOption(handle, 2, 1 - w) } }
            }
            val os = RomStore.present(this, machine)
            if (os.size > 1) {
                fun nm(s: RomSpec) = Regex("(\\d)(\\d)").find(s.name)?.let { "Palm OS ${it.groupValues[1]}.${it.groupValues[2]}" } ?: s.name
                val now = prefs.getInt("palm_os_${machine.id}", 0).coerceIn(0, os.size - 1)
                items += "New games get: ${nm(os[now])}..." to { townsMenu("Palm OS for games started from now on", os.mapIndexed { i, s -> nm(s) to { prefs.edit().putInt("palm_os_${machine.id}", i).apply(); synchronized(coreLock) { Native.setOption(handle, 0, i) } } }) }
            }
            items += "Erase this Palm (start over)..." to {
                paused = true
                AlertDialog.Builder(this).setTitle("Erase this Palm?").setMessage("${palmGame?.title ?: "The Palm on its own"} starts on a new one: what it saved on this model is gone.")
                    .setPositiveButton("Erase") { _, _ -> val g = palmGame; palmLoaded = false; palmMemory(g?.folder ?: palmGames.bare).delete(); playPalm(g); paused = false }
                    .setNegativeButton("Keep") { _, _ -> paused = false }.setOnCancelListener { paused = false }.show()
            }
        }
        if (cpmPc != null) {
            items += "Games..." to { showCpmGames() }
            cpmGame?.let { g ->
                items += "Start ${g.title} again" to { playCpm(g) }
                items += "What starts it: ${prefs.getString("cpm_start_${g.title}", null) ?: CpmGames.start(g) ?: "not chosen"}..." to { chooseCpm(g) }
            }
            fun pick(title: String, names: Array<CharSequence>, key: String, then: (Int) -> Unit) {
                paused = true
                AlertDialog.Builder(this).setTitle(title).setSingleChoiceItems(names, prefs.getInt(key, 0)) { d, w -> prefs.edit().putInt(key, w).apply(); then(w); d.dismiss(); paused = false }
                    .setOnCancelListener { paused = false }.show()
            }
            items += "Speed: ${CPM_SPEEDS[prefs.getInt("cpm_speed", 0)]}..." to { pick("Speed", CPM_SPEEDS, "cpm_speed") { w -> synchronized(coreLock) { Native.setOption(handle, 1, CPM_CLOCK[w]) } } }
            items += "Screen: ${CpmView.TINTS[prefs.getInt("cpm_tint", 0)]}..." to { pick("Screen", CpmView.TINTS, "cpm_tint") { w -> cpmPc?.tint = w } }
        }
        if (elk != null) {
            items += "Games, tapes and discs..." to { showElkGames() }
            elkGame?.let { g ->
                items += "Start ${g.title} again" to { playElk(g) }
                if (g.isTape) {
                    items += (if (elkSaves) "Tape in the recorder: your saves (tap for the game's)" else "Tape in the recorder: the game's (tap for your saves tape)") to {
                        elkSaves = !elkSaves; synchronized(coreLock) { Native.setOption(handle, 2, if (elkSaves) 1 else 0) }
                        elk?.label = if (elkSaves) "Your saves: ${g.title}" else g.title
                    }
                    items += "Rewind the tape" to { synchronized(coreLock) { Native.setOption(handle, 5, 1) } }
                }
            }
            val fast = prefs.getInt("elk_fast", 1)
            items += (if (fast == 1) "Tapes: high speed (tap for the real speed)" else "Tapes: real speed (tap for high speed)") to { prefs.edit().putInt("elk_fast", 1 - fast).apply(); synchronized(coreLock) { Native.setOption(handle, 3, 1 - fast) } }
            items += "What the pad presses..." to { chooseElkKeys() }
            if (RomStore.present(this, machine).any { it.name == "plus1.rom" }) {
                val p = prefs.getInt("elk_plus1", 0)
                items += "Plus 1 with its joystick: ${if (p == 1) "on" else "off"} (restarts)" to { prefs.edit().putInt("elk_plus1", 1 - p).apply(); synchronized(coreLock) { Native.setOption(handle, 1, 1 - p) }; elkGame?.let { playElk(it) } }
            }
        }
        if (machine.skin == Skin.ARCADIA && cartFile != null) items += (if (arcadiaSwap == 1) "Controllers: changed over (put them back)" else "Change the two controllers over") to {
            prefs.edit().putInt(arcadiaKey, 1 - arcadiaSwap).apply(); synchronized(coreLock) { Native.setOption(handle, 0, arcadiaSwap) }
        }
        home?.let { v ->
            items += (if (homeLib == "apple1") "Programs and tapes..." else if (homeLib in setOf("alice", "lynx", "atom", "galaxy", "jupace", "interact", "vz200", "jr100", "jr200", "mtx", "meritum", "microbee", "microtan", "multi8", "tk80bs") || machine.id == "nascom1") "Games and tapes..." else if (homeLib == "ibm5100") "Programs..." else if (homeLib == "hp85") "Disks, tapes and programs..." else if (homeLib == "hp86") "Disks and programs..." else if (homeHeath) "Disks..." else if (homeLib == "heath") "Programs and tapes..." else if (homeLib == "dragon") "Games..." else if (homeLib == "rx78" || homeLib == "aquarius" || homeLib == "exl100" || homeLib == "sorcerer") "Cartridges and tapes..." else if (homeLib == "crvision") "Cartridges..." else if (homeLib == "vip") "Games..." else if (homeLib == "cgenie" || homeLib == "dai") "Games and tapes..." else "Games and disks...") to { showHomeGames() }
            homeGame?.let { g -> items += "Start ${g.title} again" to { if (homeVice || homeNew && homeSlot(g.files[0]) == 3) playHome(g) else { homeOption(1, 1); if (homeLib == "crvision") startCreativision() } } }
            if (homeHp) {
                homeFile?.let { f -> val l = C64Games.hpPrograms(f)
                    if (l.isNotEmpty()) items += "Programs on this disk (${l.size})..." to { townsMenu("Start which? (the computer starts again)", l.mapIndexed { i, n -> n to { homeOption(12, i) } }) } }
                val ink = prefs.getInt("${homeLib}_ink", 0); val names = listOf(if (homeLib == "hp85") "white" else "green", if (homeLib == "hp85") "green" else "bright green", "amber")
                items += "Screen: ${names[ink]} (tap for ${names[(ink + 1) % 3]})" to { prefs.edit().putInt("${homeLib}_ink", (ink + 1) % 3).apply(); homeOption(10, (ink + 1) % 3) }
                if (homeLib == "hp85") { val n = prefs.getInt("hp85_paper", 0)
                    items += (if (n == 1) "Printer's paper: stays on the screen (tap to let it go by itself)" else "Printer's paper: goes by itself (tap to keep it)") to { prefs.edit().putInt("hp85_paper", 1 - n).apply(); homeOption(11, 1 - n) } }
            }
            if (homeLib == "ibm5100") {
                val apl = prefs.getInt("ibm_apl", 0); val light = prefs.getInt("ibm_light", 0)
                items += (if (apl == 1) "Language: APL (tap for BASIC, starts again)" else "Language: BASIC (tap for APL, starts again)") to { prefs.edit().putInt("ibm_apl", 1 - apl).apply(); homeOption(9, 1 - apl) }
                items += (if (light == 1) "Screen: black on white (change over)" else "Screen: white on black (change over)") to { prefs.edit().putInt("ibm_light", 1 - light).apply(); homeOption(10, 1 - light) }
            }
            fun turn(key: String, id: Int, off: String, on: String) { val n = prefs.getInt(key, 0); items += (if (n == 1) on else off) to { prefs.edit().putInt(key, 1 - n).apply(); homeOption(id, 1 - n) } }
            if (homeLib == "jr100") turn("jr100_paper", 10, "Picture: white on black (change over)", "Picture: black on white (change over)")
            if (homeLib == "jr200") turn("jr200_keys", 12, "A joystick is: a joystick (tap for the arrow keys and SPACE)", "A joystick is: the arrow keys and SPACE (tap for a joystick)")
            if (homeLib == "mtx") turn("mtx_swap", 12, "Joystick: as plugged in (tap for the other socket)", "Joystick: in the other socket (put it back)")
            if (homeLib in setOf("meritum", "microbee", "microtan", "nascom")) {
                val ink = prefs.getInt("${homeLib}_ink", 0); val names = if (homeLib == "microbee") listOf("as the machine has it", "green", "amber", "white") else listOf("white", "green", "amber"); val next = (ink + 1) % names.size
                items += "Screen: ${names[ink]} (tap for ${names[next]})" to { prefs.edit().putInt("${homeLib}_ink", next).apply(); homeOption(10, next) }
            }
            if (machine.id == "nascom2") {
                val see = prefs.getInt("nascom_view", 0); val names = listOf("colour graphics when there are some", "always the text", "text over graphics")
                items += "Picture: ${names[see]} (tap for: ${names[(see + 1) % 3]})" to { prefs.edit().putInt("nascom_view", (see + 1) % 3).apply(); homeOption(12, (see + 1) % 3) }
                if (RomStore.present(this, machine).any { it.name == "zeap.rom" }) { val z = prefs.getInt("nascom_zeap", 0)
                    items += (if (z == 1) "Socket at D000: ZEAP, the assembler (tap for NAS-DOS, starts again)" else "Socket at D000: NAS-DOS (tap for ZEAP, the assembler, starts again)") to { prefs.edit().putInt("nascom_zeap", 1 - z).apply(); homeOption(11, 1 - z); homeOption(1, 1) } }
            }
            if (homeLib == "tk80bs") {
                val b = prefs.getInt("tk80bs_basic", 0); val names = listOf("level 2, version 1.1", "level 2, version 1.0", "level 1")
                items += "BASIC: ${names[b]}..." to { townsMenu("Which BASIC? (starts again)", names.mapIndexed { i, n -> (if (i == b) "● " else "") + n to { prefs.edit().putInt("tk80bs_basic", i).apply(); homeOption(11, i) } }) }
            }
            if (homeLib == "interact") { val n = prefs.getInt("interact_knob", 0)
                items += (if (n == 1) "The joystick's knob: second button with ← → (tap for ← → alone)" else "The joystick's knob: turns with ← → (tap for the second button with ← →)") to { prefs.edit().putInt("interact_knob", 1 - n).apply(); homeOption(13, 1 - n) } }
            if (homeLib == "vz200") { val n = prefs.getInt("vz_keys", 0)
                items += (if (n == 1) "A gamepad is: the keys Q A M , SPACE SHIFT (tap for a joystick)" else "A gamepad is: a joystick (tap for the keys Q A M , SPACE SHIFT)") to { prefs.edit().putInt("vz_keys", 1 - n).apply(); homeOption(12, 1 - n) } }
            if (homeLib == "heath" || homeLib == "h11") {
                val ink = prefs.getInt("heath_ink", 0); val names = listOf("green", "amber", "white")
                items += "Screen: ${names[ink]} (tap for ${names[(ink + 1) % 3]})" to { prefs.edit().putInt("heath_ink", (ink + 1) % 3).apply(); homeOption(10, (ink + 1) % 3) }
            }
            if (homeLib == "iigs") {
                items += "Open the Control Panel (Control-Apple-Escape)" to { for (k in intArrayOf(54, 55, 53)) keyQueue.add(k or 0x100); v.postDelayed({ for (k in intArrayOf(53, 55, 54)) keyQueue.add(k) }, 120) }
                items += "Control-Reset" to { homeOption(4, 1) }
                homeFile?.let { f -> val slow = prefs.getInt("iigs_slow_${f.name}", 0)
                    items += (if (slow == 1) "Speed: 1 MHz, as an Apple II (tap for 2.8 MHz)" else "Speed: 2.8 MHz (tap for 1 MHz, for games that run too fast)") to { prefs.edit().putInt("iigs_slow_${f.name}", 1 - slow).apply(); homeOption(2, 1 - slow) } }
                val mb = prefs.getInt("iigs_mb", 4)
                items += "Added memory: $mb MB..." to { townsMenu("Added memory (starts again)", listOf(0, 1, 2, 4, 8).map { n -> (if (n == mb) "● " else "") + "$n MB" to { prefs.edit().putInt("iigs_mb", n).apply(); homeOption(3, n) } }) }
            }
            if (homeLib == "atarist") {
                fun pick(key: String, id: Int, what: String, names: List<String>) { val now = prefs.getInt(key, 0)
                    items += "$what: ${names[now]}..." to { townsMenu("$what (starts again)", names.mapIndexed { i, n -> (if (i == now) "● " else "") + n to { prefs.edit().putInt(key, i).apply(); keepHome(); homeOption(id, i); homeOption(1, 1) } }) } }
                val fast = prefs.getInt("st_fast", 0)
                items += (if (fast == 1) "Disks: fast (tap for the real speed, which some games need)" else "Disks: real speed (tap for fast)") to { prefs.edit().putInt("st_fast", 1 - fast).apply(); homeOption(8, 1 - fast) }
                pick("st_tos", 2, "TOS", listOf("1.02 (suits most games)", "1.00", "1.04"))
                pick("st_mem", 4, "Memory", listOf("1 MB", "512 KB", "4 MB"))
                pick("st_mono", 3, "Monitor", listOf("colour", "black and white, 640 x 400"))
                val edge = prefs.getInt("st_borders", 0)
                items += (if (edge == 1) "Screen edges: shown (hide them)" else "Screen edges: hidden (show them, for demos)") to { prefs.edit().putInt("st_borders", 1 - edge).apply(); homeOption(5, 1 - edge) }
                val quiet = prefs.getInt("st_quiet", 0)
                items += (if (quiet == 1) "Drive noises: off (tap for on)" else "Drive noises: on (tap for off)") to { prefs.edit().putInt("st_quiet", 1 - quiet).apply(); homeOption(7, 1 - quiet) }
            }
            if (homeLib == "cpc") {
                if (homeGame?.let { C64Games.ext(it.files[0].name) } == "cdt") {
                    items += "Tape: press PLAY" to { homeOption(3, 1) }
                    items += "Tape: press STOP" to { homeOption(3, 0) }
                    items += "Rewind the tape" to { homeOption(3, 2) }
                }
                val fast = prefs.getInt("cpc_fast", 1)
                items += (if (fast == 1) "Tapes: high speed (tap for the real speed)" else "Tapes: real speed (tap for high speed)") to { prefs.edit().putInt("cpc_fast", 1 - fast).apply(); homeOption(4, 1 - fast) }
                val green = prefs.getInt("cpc_green", 0)
                items += (if (green == 1) "Monitor: green (tap for colour)" else "Monitor: colour (tap for green)") to { prefs.edit().putInt("cpc_green", 1 - green).apply(); homeOption(2, 1 - green) }
            }
            if (homeRec && !homeHp) {
                items += (if (homeSaves) "Tape in the recorder: your saves (tap for the game's)" else "Tape in the recorder: the game's (tap for your saves tape)") to {
                    homeSaves = !homeSaves; homeOption(2, if (homeSaves) 1 else 0)
                    v.isDisc = false; v.label = if (homeSaves) "Your saves" else homeGame?.title
                    if (!homeSaves) v.isDisc = homeGame?.isDisk == true
                }
                items += "Rewind the tape" to { homeOption(3, 1) }
                val fast = prefs.getInt("${homeLib}_fast", 1)
                items += (if (fast == 1) "Tapes: high speed (tap for the real speed)" else "Tapes: real speed (tap for high speed)") to { prefs.edit().putInt("${homeLib}_fast", 1 - fast).apply(); homeOption(homeFast, 1 - fast) }
            }
            if (homeVice) {
                if (Native.mediaActivity(handle) and 8 != 0) {
                    items += "Tape: press PLAY" to { homeOption(6, 1) }
                    items += "Tape: press STOP" to { homeOption(6, 0) }
                    items += "Rewind the tape" to { homeOption(6, 3) }
                }
                val fast = prefs.getInt("${homeLib}_fast", 1)
                items += (if (fast == 1) "Loading: high speed (tap for the real speed)" else "Loading: real speed (tap for high speed)") to { prefs.edit().putInt("${homeLib}_fast", 1 - fast).apply(); homeOption(homeFast, 1 - fast) }
                val quiet = prefs.getInt("${homeLib}_quiet", 0)
                items += (if (quiet == 1) "Drive noises: off (tap for on)" else "Drive noises: on (tap for off)") to { prefs.edit().putInt("${homeLib}_quiet", 1 - quiet).apply(); homeOption(5, quiet) }
            }
            if (v.look.hasPad) items += "What the pad presses..." to { chooseHomeKeys() }
            fun flip(key: String, id: Int, on: String, off: String) {
                val n = prefs.getInt(key, 0)
                items += (if (n == 1) on else off) to { prefs.edit().putInt(key, 1 - n).apply(); homeOption(id, 1 - n) }
            }
            when (machine.id) {
                "c16", "plus4" -> {
                    flip("c16_port", 0, "Joystick: in port 1 (tap for port 2)", "Joystick: in port 2 (tap for port 1)")
                    val n = prefs.getInt("c16_ntsc", 0)
                    items += (if (n == 1) "TV: American, NTSC (tap for PAL)" else "TV: European, PAL (tap for NTSC)") to { prefs.edit().putInt("c16_ntsc", 1 - n).apply(); homeOption(1, 1 - n); refresh = Native.videoInfo(handle)[2] / 1000.0 }
                    val have = RomStore.present(this, machine).map { it.name }
                    if ("318001-01.u4" in have && "325302-01.uab4" in have) { val d = prefs.getInt("c16_1551", 0)
                        items += (if (d == 1) "Disk drive: 1551, the fast one (tap for the 1541)" else "Disk drive: 1541 (tap for the 1551, the fast one)") to { prefs.edit().putInt("c16_1551", 1 - d).apply(); homeOption(12, if (d == 1) 1541 else 1551); homeGame?.let { playHome(it) } } }
                }
                "pet2001", "pet4032", "cbm8032" -> items += "Screen: ${listOf("green", "amber", "white")[petScreen()]} (change)" to { val n = (petScreen() + 1) % 3; prefs.edit().putInt("pet_screen_${machine.id}", n).apply(); homeOption(13, n) }
                "dragon32", "dragon64" -> {
                    homeFile?.let { f -> val key = "dragon_left_${f.name}"; val n = prefs.getInt(key, 0)
                        items += (if (n == 1) "Joystick: the left one (tap for the right one)" else "Joystick: the right one (tap for the left one)") to { prefs.edit().putInt(key, 1 - n).apply(); homeOption(10, 1 - n) } }
                    items += "Press RESET" to { keyQueue.add(64 or 0x100); keyQueue.add(64) }
                }
                "fm7", "fm77av" -> {
                    homeFile?.let { f -> val key = "fm7_dos_${f.name}"; val n = prefs.getInt(key, 0)
                        items += (if (n == 1) "Starts in: DOS mode (tap for BASIC mode, starts again)" else "Starts in: BASIC mode (tap for DOS mode: OS-9, CP/M, Wizardry 4)") to { prefs.edit().putInt(key, 1 - n).apply(); homeGame?.let { playHome(it) } } }
                    val n = prefs.getInt("fm7_nostop", 0)
                    items += (if (n == 0) "Letting go of the pad presses 5, which stops most heroes (tap to leave it out)" else "Letting go of the pad: nothing (tap to press 5, which stops most heroes)") to { prefs.edit().putInt("fm7_nostop", 1 - n).apply(); homeOption(9, n) }
                }
                "galaxy" -> flip("galaxy_letters", 7, "Letters: Elektronika inzenjering's (tap for the others)", "Letters: the magazine's (tap for Elektronika inzenjering's)")
                "cgenie" -> { flip("cgenie_german", 7, "Characters: German, with umlauts (tap for English)", "Characters: English (tap for German, with umlauts)"); items += "Press RST" to { keyQueue.add(64 or 0x100); keyQueue.add(64) } }
                "compclr2" -> {
                    items += "Press AUTO: runs the disk's menu" to { homeOption(1, 1) }
                    if (RomStore.present(this, machine).any { it.name == "v678.rom" }) flip("compclr2_old", 5, "ROM: 1977, version 6.78 (tap for 8.79, restarts)", "ROM: version 8.79 (tap for 6.78 of 1977, restarts)")
                }
                "ep64", "ep128" -> {
                    flip("ep_more_${machine.id}", 5, "Memory: 384 KB added (take it out, restarts)", "Memory: as sold (add 384 KB, restarts)")
                    flip("ep_outside", 8, "Joystick: one that was plugged in (tap for the built-in one)", "Joystick: the built-in one and SPACE (tap for one that was plugged in)")
                }
                "crvision" -> items += "Start: RESET, then button 1 picks the game and R starts it" to { startCreativision() }
                "atom" -> flip("atom_mono", 5, "Picture: black and white, as without the colour card (tap for colour)", "Picture: colour (tap for black and white)")
                "alice32" -> flip("alice_small", 5, "16 KB module: out (put it in, restarts)", "16 KB module: in (take it out, restarts)")
                "apple1" -> {
                    if (Native.mediaActivity(handle) and 16 != 0) items += "Start BASIC" to { homeOption(8, 1) }
                    flip("apple1_quick", 4, "Terminal: fast (tap for the real 60 characters a second)", "Terminal: 60 characters a second, as it was (tap for fast)")
                }
                "abc80" -> { items += "Press RESET" to { keyQueue.add(200 or 0x100); keyQueue.add(200) }; flip("abc80_ram", 7, "Memory: 32 KB (tap for 16 KB, restarts)", "Memory: 16 KB (tap for 32 KB, restarts)") }
                "pcw8256", "pcw9512" -> {
                    val k = "pcw_screen_${machine.id}"; val n = prefs.getInt(k, 0)
                    items += "Screen: ${PCW_SCREEN[n]} (change)" to { prefs.edit().putInt(k, (n + 1) % 3).apply(); homeOption(8, (n + 1) % 3) }
                }
            }
        }
        if (c64 != null) {
            items += "Games, disks and tapes..." to { showC64Games() }
            if (c128) {
                val on80 = Native.mediaActivity(handle) and 0x40000 != 0
                items += "Show the ${if (on80) "40" else "80"}-column screen (the 40/80 DISPLAY key)" to { keyQueue.add(C64View.DISPLAY or 0x100); keyQueue.add(C64View.DISPLAY) }
                c64Game?.let { g -> items += "This game starts in: ${C128_START[c128Start(g)]}... (restarts)" to { c128Choice() } }
            }
            fun cur(k: String, d: Int) = prefs.getInt(k, d)
            items += "Joystick port: ${cur("${c64Lib}_port", 2)} (change to ${3 - cur("${c64Lib}_port", 2)})" to { swapC64Port() }
            items += "Border: ${C64_BORDERS[cur("${c64Lib}_border", 1)]}..." to { c64Choice("Border", C64_BORDERS, "${c64Lib}_border", 1, -1) }
            items += "TV system: ${C64_TV[cur("${c64Lib}_tv", 0)]}... (restarts)" to { c64Choice("TV system", C64_TV, "${c64Lib}_tv", 0, 1) }
            items += "Sound chip: ${C64_SID[cur("${c64Lib}_sid", 0)]}..." to { c64Choice("Sound chip", C64_SID, "${c64Lib}_sid", 0, 4) }
            if (c64HasJiffy()) items += "Drive ROM: ${C64_DOS[cur("${c64Lib}_jiffy", 0)]}... (restarts)" to { c64Choice("Drive ROM", C64_DOS, "${c64Lib}_jiffy", 0, 2) }
            items += "Loading: ${C64_LOAD[cur("${c64Lib}_quick", 1)]}..." to { c64Choice("Loading", C64_LOAD, "${c64Lib}_quick", 1, 3) }
            items += "Drive sounds: ${if (cur("${c64Lib}_drivesound", 1) == 1) "on (turn off)" else "off (turn on)"}" to {
                val n = 1 - prefs.getInt("${c64Lib}_drivesound", 1)
                prefs.edit().putInt("${c64Lib}_drivesound", n).apply(); synchronized(coreLock) { Native.setOption(handle, 5, n) }
            }
            items += "Memory expansion: ${C64_REU[cur("${c64Lib}_reu", 0)]}... (restarts)" to { c64Choice("Memory expansion", C64_REU, "${c64Lib}_reu", 0, 8) }
        }
        if (towns != null) {
            items += "Disks..." to { showTownsDisks() }
            fun cur(k: String, d: Int) = prefs.getInt(k, d)
            items += "CPU speed: ${TOWNS_SPEEDS[cur("fmtowns_speed", 1)]}..." to { townsChoice("CPU speed", TOWNS_SPEEDS, "fmtowns_speed", 1, 0, false) }
            items += "Gamepad: ${if (cur("fmtowns_pad", 0) == 1) "six buttons" else "two buttons"}... (restarts)" to { townsChoice("Gamepad", TOWNS_PADS, "fmtowns_pad", 0, 1, true) }
            items += "Model: ${TOWNS_MODELS[cur("fmtowns_model", 0)]}... (restarts)" to { townsChoice("Model", TOWNS_MODELS, "fmtowns_model", 0, 4, true) }
            items += "Memory: ${TOWNS_RAM[cur("fmtowns_ram", 2)]}... (restarts)" to { townsChoice("Memory", TOWNS_RAM, "fmtowns_ram", 2, 3, true) }
            items += "Start from: ${TOWNS_BOOT[cur("fmtowns_boot", 0)]}... (restarts)" to { townsChoice("Start from", TOWNS_BOOT, "fmtowns_boot", 0, 2, true) }
        }
        if (plato != null) platoMenu(items)
        if (beos != null) {
            items += "Files and CDs..." to { showBeosFiles() }
            fun cur(k: String, d: Int) = prefs.getInt(k, d)
            items += "Touch: ${if (cur("beos_touch", 0) == 1) "trackpad" else "the pointer goes where you touch"}..." to {
                paused = true
                AlertDialog.Builder(this).setTitle("Touch")
                    .setSingleChoiceItems(BEOS_TOUCH, cur("beos_touch", 0)) { d, w -> prefs.edit().putInt("beos_touch", w).apply(); beos?.trackpad = w == 1; d.dismiss(); paused = false }
                    .setOnCancelListener { paused = false }
                    .show()
            }
            items += "Processor: ${BEOS_SPEEDS[cur("beos_speed", 1)]}... (restarts)" to { townsChoice("Processor", BEOS_SPEEDS, "beos_speed", 1, 0, true) }
            items += "Memory: ${BEOS_RAM[cur("beos_ram", 1)]}... (restarts)" to { townsChoice("Memory", BEOS_RAM, "beos_ram", 1, 1, true) }
        }
        if (apple2 != null) {
            items += "Disks..." to { showApple2Menu() }
            val mon = prefs.getInt("a2_monitor", 0)
            items += "Monitor: ${A2_MONITORS[mon]}..." to {
                paused = true
                AlertDialog.Builder(this)
                    .setTitle("Monitor")
                    .setSingleChoiceItems(A2_MONITORS, mon) { d, w ->
                        prefs.edit().putInt("a2_monitor", w).apply()
                        synchronized(coreLock) { Native.setOption(handle, 0, w) }
                        d.dismiss(); paused = false
                    }
                    .setOnCancelListener { paused = false }
                    .show()
            }
        }
        if (zod != null) items += "SD card..." to { showZodiacCardMenu() }
        archiAsSold[machine.id]?.let { sold ->
            val up = prefs.getBoolean("mem4_${machine.id}", true)
            items += (if (up) "Memory: 4 MB (upgraded)" else "Memory: $sold (as sold)") to {
                prefs.edit().putBoolean("mem4_${machine.id}", !up).apply()
                synchronized(coreLock) { Native.setOption(handle, 2, if (up) 0 else 1) }
                Toast.makeText(this, (if (up) "$sold, as sold" else "4 MB") + ": the computer restarted", Toast.LENGTH_SHORT).show()
            }
        }
        archiOs[machine.id]?.let { (names, def) ->
            if (names.size > 1) {
                val cur = prefs.getInt("os_${machine.id}", def).coerceIn(0, names.size - 1)
                items += "Operating system: ${names[cur]}..." to {
                    paused = true
                    AlertDialog.Builder(this)
                        .setTitle("Operating system")
                        .setSingleChoiceItems(names.toTypedArray(), cur) { d, w ->
                            d.dismiss()
                            paused = false
                            if (w != cur) {
                                prefs.edit().putInt("os_${machine.id}", w).apply()
                                synchronized(coreLock) { Native.setOption(handle, 1, w) }
                                Toast.makeText(this, "${names[w]}: the computer restarted", Toast.LENGTH_SHORT).show()
                            }
                        }
                        .setOnCancelListener { paused = false }
                        .show()
                }
            }
        }
        if (atari != null && machine.badge in atariNoBasic) {
            val on = prefs.getBoolean("basic_${machine.id}", false)
            items += (if (on) "BASIC cartridge: plugged in" else "BASIC cartridge: not plugged in") to {
                prefs.edit().putBoolean("basic_${machine.id}", !on).apply()
                synchronized(coreLock) { Native.setOption(handle, 1, if (on) 0 else 1) }
                Toast.makeText(this, if (on) "BASIC removed; the computer restarted"
                    else "BASIC plugged in (a free stand-in for the real cartridge); the computer restarted", Toast.LENGTH_LONG).show()
            }
        }
        if (achDefs.isNotEmpty()) {
            val got = Achievements.unlocked(this, machine.id)
            items += "Achievements (${achDefs.count { it.id in got }} / ${achDefs.size})" to { showAchievements() }
        }
        items += "Quit to library" to { finish() }
        AlertDialog.Builder(this)
            .setTitle(title)
            .setItems(items.map { it.first }.toTypedArray()) { _, which ->
                paused = false
                items[which].second()
            }
            .setOnCancelListener { paused = false }
            .show()
    }

    @Deprecated("Deprecated in Java")
    override fun onBackPressed() { if (editor != null) endResize() else showMenu() }

    // an achievement unlocked: save it and slide a banner in at the top for a few seconds
    private fun achUnlocked(i: Int) {
        val d = achDefs.getOrNull(i) ?: return
        Achievements.unlock(this, machine.id, d.id)
        banner("🏆  ${d.title}  ·  ${d.xp} XP\n${d.desc}")
    }

    private fun banner(text: String) {
        val t = achToast ?: android.widget.TextView(this).apply {
            setTextColor(android.graphics.Color.WHITE); textSize = 15f
            setPadding(36, 24, 36, 24)
            background = android.graphics.drawable.GradientDrawable().apply { cornerRadius = 28f; setColor(0xE0182230.toInt()); setStroke(3, 0xFFE8B830.toInt()) }
            elevation = 20f
            addContentView(this, android.widget.FrameLayout.LayoutParams(android.view.ViewGroup.LayoutParams.WRAP_CONTENT, android.view.ViewGroup.LayoutParams.WRAP_CONTENT,
                android.view.Gravity.TOP or android.view.Gravity.CENTER_HORIZONTAL).apply { topMargin = 48 })
            achToast = this
        }
        t.text = text
        t.bringToFront(); t.visibility = android.view.View.VISIBLE
        t.alpha = 0f; t.translationY = -60f
        t.animate().alpha(1f).translationY(0f).setDuration(250).withEndAction {
            t.animate().alpha(0f).setStartDelay(3500).setDuration(400).withEndAction { t.visibility = android.view.View.GONE }.start()
        }.start()
    }

    private fun showAchievements() {
        paused = true
        val got = Achievements.unlocked(this, machine.id)
        val fmt = java.text.DateFormat.getDateInstance(java.text.DateFormat.MEDIUM)
        val earned = achDefs.filter { it.id in got }.sumOf { it.xp }
        val lines = achDefs.map { d ->
            val t = got[d.id]
            (if (t != null) "🏆 " else "🔒 ") + "${d.title} (${d.xp} XP)\n${d.desc}" + (if (t != null) "\nUnlocked ${fmt.format(java.util.Date(t))}" else "")
        }
        AlertDialog.Builder(this)
            .setTitle("Achievements: ${got.size} / ${achDefs.size}, $earned XP")
            .setItems(lines.toTypedArray(), null)
            .setPositiveButton("Close") { _, _ -> paused = false }
            .setOnCancelListener { paused = false }
            .show()
    }

    // ---- ColecoVision: what is plugged into its two ports ----
    private fun colecoKindKey() = "coleco_kind_" + (cartFile?.nameWithoutExtension ?: "")

    private fun plugColeco() {
        val prefs = getSharedPreferences("settings", MODE_PRIVATE)
        val kind = prefs.getInt(colecoKindKey(), if (cartFile != null) ColecoBits.kindFor(title.toString()) else ColecoBits.HAND)
        coleco?.set(kind, prefs.getBoolean("coleco_two", false))
        keyInputs = 0; stickMask = 0; colecoStickX = 0f; colecoStickY = 0f; setTouch(3, 0)
        synchronized(coreLock) {
            Native.setOption(handle, 1, if (kind == ColecoBits.ROLLER) ColecoBits.HAND else kind)
            Native.setOption(handle, 2, if (kind == ColecoBits.SUPER_ACTION) kind else ColecoBits.HAND)
            Native.setOption(handle, 3, if (kind == ColecoBits.ROLLER) 1 else 0)
        }
    }

    private fun pickColecoControls() {
        paused = true
        AlertDialog.Builder(this)
            .setTitle("Controllers for this game")
            .setSingleChoiceItems(ColecoBits.KIND_NAMES, ColecoBits.KINDS.indexOf(coleco?.kind ?: 0)) { d, w ->
                getSharedPreferences("settings", MODE_PRIVATE).edit().putInt(colecoKindKey(), ColecoBits.KINDS[w]).apply()
                plugColeco()
                d.dismiss(); paused = false
            }
            .setOnCancelListener { paused = false }
            .show()
    }

    // ---- RetroAchievements (softcore) ----
    private val raConsole by lazy { RetroAch.console(machine) }
    private val raOn get() = raConsole != 0
    private var raGame: String? = null

    /** Sends rc_client's requests and shows what it reports. Emulation thread. */
    private fun raPump() {
        RetroAch.pump()
        val ev = Native.raEvents() ?: return
        runOnUiThread { for (e in ev) raEvent(e) }
    }

    private fun raEvent(e: String) {
        val f = RetroAch.handle(this, e)
        when (f.getOrNull(0)) {
            "login" -> RetroAch.loginText(f)?.let { Toast.makeText(this, it, Toast.LENGTH_LONG).show() }
            "game" -> if (f.getOrNull(1) == "ok") {
                raGame = "${f.getOrNull(2)}: ${f.getOrNull(3)} of ${f.getOrNull(4)} achievements, ${f.getOrNull(5)} points (softcore)"
                Toast.makeText(this, "RetroAchievements: $raGame", Toast.LENGTH_LONG).show()
            } else {
                raGame = null
                if (RetroAch.user(this) != null) Toast.makeText(this, "RetroAchievements: ${f.getOrNull(2)?.ifBlank { null } ?: "no connection. It's tried again while you play."}", Toast.LENGTH_LONG).show()
            }
            "unlock" -> banner("🏆  ${f.getOrNull(1)}  ·  ${f.getOrNull(3)} points\n${f.getOrNull(2)}")
            "mastered" -> banner("⭐  ${f.getOrNull(1)} mastered (softcore)")
            "message" -> Toast.makeText(this, f.getOrNull(1) ?: "", Toast.LENGTH_SHORT).show()
        }
    }

    /** a game file went in: RetroAchievements identifies it by its contents */
    private fun raGameFile(f: java.io.File) {
        if (!raOn) return
        synchronized(coreLock) { Native.raLoadGame(handle, if (ds != null || machine.skin == Skin.DS) RetroAch.dsConsole(f) else raConsole, f.absolutePath) }
    }

    private fun showRetroAchMenu() {
        paused = true
        RetroAch.showDialog(this, (raGame ?: (if (machine.skin == Skin.APPLE2) "No game recognised yet: boot a disk." else "No game recognised yet.")) + "\n\nSoftcore: unlocks count on your softcore score. The sign-in is the same on every machine.",
            signedOut = { raGame = null }) { paused = false }
    }

    // ---- gamepad / keyboard ----
    private fun keyBit(code: Int): Int = when (machine.skin) {
        Skin.APVS_1292 -> apvsKeyBit(code)
        Skin.ARCADIA -> when (code) {
            KeyEvent.KEYCODE_BUTTON_SELECT -> ArcadiaBits.SELECT
            KeyEvent.KEYCODE_BUTTON_L1, KeyEvent.KEYCODE_O -> ArcadiaBits.OPTION
            KeyEvent.KEYCODE_BUTTON_R1 -> ApvsBits.key(0, ApvsBits.K5)
            else -> apvsKeyBit(code)
        }
        Skin.EGG_PET -> petKeyBit(code)
        Skin.PHONE_CASE, Skin.ARCADE_CABINET, Skin.BASIC_FUN -> caseKeyBit(code)
        Skin.HANDHELD, Skin.KARAOKE -> handheldKeyBit(code)
        Skin.JOYSTICK_TV, Skin.WIDE_HANDHELD, Skin.MINI_FC -> caseKeyBit(code)
        Skin.C64DTV -> when (code) {
            KeyEvent.KEYCODE_BUTTON_A, KeyEvent.KEYCODE_BUTTON_B, KeyEvent.KEYCODE_BUTTON_X, KeyEvent.KEYCODE_BUTTON_Y,
            KeyEvent.KEYCODE_SPACE, KeyEvent.KEYCODE_Z, KeyEvent.KEYCODE_X -> DtvJoystickView.FIRE
            KeyEvent.KEYCODE_DPAD_UP, KeyEvent.KEYCODE_W -> DtvJoystickView.UP
            KeyEvent.KEYCODE_DPAD_DOWN, KeyEvent.KEYCODE_S -> DtvJoystickView.DOWN
            KeyEvent.KEYCODE_DPAD_LEFT, KeyEvent.KEYCODE_A -> DtvJoystickView.LEFT
            KeyEvent.KEYCODE_DPAD_RIGHT, KeyEvent.KEYCODE_D -> DtvJoystickView.RIGHT
            else -> 0
        }
        Skin.BIT90 -> when (code) {
            KeyEvent.KEYCODE_DPAD_UP -> 0x01; KeyEvent.KEYCODE_DPAD_DOWN -> 0x02
            KeyEvent.KEYCODE_DPAD_LEFT -> 0x04; KeyEvent.KEYCODE_DPAD_RIGHT -> 0x08
            KeyEvent.KEYCODE_BUTTON_A -> 0x10; KeyEvent.KEYCODE_BUTTON_B -> 0x20
            KeyEvent.KEYCODE_BUTTON_START -> 1 shl 9; KeyEvent.KEYCODE_BUTTON_SELECT -> 1 shl 10
            else -> 0
        }
        Skin.ABL_TV -> AblPadView.keyBit(machine.badge, code)
        Skin.LETS_TV -> LetsTvView.keyBit(machine.badge, code)
        Skin.HAND_CAMERA -> when (code) {                          // the shoulders or X and A open the hands; the sticks move them
            KeyEvent.KEYCODE_BUTTON_L1, KeyEvent.KEYCODE_BUTTON_L2, KeyEvent.KEYCODE_BUTTON_X, KeyEvent.KEYCODE_Z -> 1
            KeyEvent.KEYCODE_BUTTON_R1, KeyEvent.KEYCODE_BUTTON_R2, KeyEvent.KEYCODE_BUTTON_A, KeyEvent.KEYCODE_X -> 2
            KeyEvent.KEYCODE_BUTTON_Y, KeyEvent.KEYCODE_SPACE -> 3
            else -> 0
        }
        Skin.FLIGHT_STICK -> FlightStickView.keyBit(code)
        Skin.KEYCHAIN -> KeychainGameView.keyBit(code)
        Skin.HH, Skin.PAD_TV -> HhView.keyBit(machine.id, code)
        Skin.APF -> ApfBits.keyBit(code)
        Skin.GAME_GEAR -> GgBits.keyBit(code)
        Skin.GAME_BOY -> GbBits.keyBit(code)
        Skin.ARDUBOY -> ArduBits.keyBit(code)
        Skin.PALM -> palm?.keyBit(code) ?: 0
        Skin.COLECO -> ColecoBits.keyBit(code, coleco?.kind ?: 0)
        Skin.ASTROCADE -> AstroBits.keyBit(code)
        Skin.MINI_ARCADE -> MiniArcadeView.keyBit(code)
        Skin.TV_CONSOLE, Skin.PLUG_PAD, Skin.PHONE_PAD -> A3dBits.keyBit(code)
        Skin.BRIDGE -> BridgeCompanionView.keyBit(code)
        Skin.BEENA -> BeenaView.keyBit(code)
        Skin.BEIJUE -> BeijueView.keyBit(code)
        Skin.ARCADE_GENIUS -> GeniusBits.keyBit(code)
        Skin.GIZMONDO -> GizBits.keyBit(code)
        Skin.DS -> DsBits.keyBit(code)
        Skin.CLASSIC_MAX -> CmpBits.keyBit(code)
        Skin.CLICKSTART -> ClickStartView.keyBit(code)
        Skin.GLOBE -> GlobeBits.keyBit(code)
        Skin.CAMERA_TOY -> if (machine.id == "fairicam") CamToyBits.touchKeyBit(code) else CamToyBits.keyBit(code)
        Skin.ZODIAC -> ZodBits.keyBit(code)
        Skin.HYPERSCAN -> HsBits.keyBit(code)
        Skin.PLAYDIA -> PdBits.keyBit(code)
        Skin.LOOPY -> LpBits.keyBit(code)
        Skin.CHALLENGE_GEAR -> CgBits.keyBit(code)
        Skin.VSMILE -> VsBits.keyBit(code)
        Skin.VSMILE_BABY -> VsBits.babyKeyBit(code)
        Skin.GAME_WAVE -> GwBits.keyBit(code)
        Skin.BACKGAMMON -> when (code) {
            KeyEvent.KEYCODE_ENTER, KeyEvent.KEYCODE_NUMPAD_ENTER -> 1 shl 0
            KeyEvent.KEYCODE_DEL -> 1 shl 4
            KeyEvent.KEYCODE_G -> 1 shl 8
            KeyEvent.KEYCODE_R -> 1 shl 12
            KeyEvent.KEYCODE_P -> 1 shl 13
            KeyEvent.KEYCODE_V -> 1 shl 14
            in KeyEvent.KEYCODE_0..KeyEvent.KEYCODE_9 -> 1 shl intArrayOf(15, 11, 7, 3, 10, 6, 2, 9, 5, 1)[code - KeyEvent.KEYCODE_0]
            else -> 0
        }
        Skin.KIT -> kitKeyBit(code)
        Skin.BORIS -> borisKeyBit(code)
        Skin.TABLETOP -> when (code) {
            KeyEvent.KEYCODE_DPAD_UP, KeyEvent.KEYCODE_W -> 0x01
            KeyEvent.KEYCODE_DPAD_DOWN, KeyEvent.KEYCODE_S -> 0x02
            KeyEvent.KEYCODE_DPAD_LEFT, KeyEvent.KEYCODE_A -> 0x04
            KeyEvent.KEYCODE_DPAD_RIGHT, KeyEvent.KEYCODE_D -> 0x08
            KeyEvent.KEYCODE_BUTTON_A, KeyEvent.KEYCODE_1, KeyEvent.KEYCODE_SPACE -> 0x10
            KeyEvent.KEYCODE_BUTTON_B, KeyEvent.KEYCODE_2 -> 0x20
            KeyEvent.KEYCODE_BUTTON_X, KeyEvent.KEYCODE_3 -> 0x40
            KeyEvent.KEYCODE_BUTTON_Y, KeyEvent.KEYCODE_4 -> 0x80
            else -> 0
        }
        Skin.NIXIE_CLOCK -> when (code) {
            KeyEvent.KEYCODE_1, KeyEvent.KEYCODE_S, KeyEvent.KEYCODE_BUTTON_A -> NixieClockView.SELECT
            KeyEvent.KEYCODE_2, KeyEvent.KEYCODE_B, KeyEvent.KEYCODE_BUTTON_B -> NixieClockView.BROWSE
            else -> 0
        }
        else -> danceKeyBit(code)
    }

    // Acorn System 1 keypad: 0-9 a-f, M (memory, also '-'), G (go), P, S, L, R, arrows, F3 = rst
    // Boris pad: letters A-H and digits 0-9, with the side keys on Enter / Backspace / B / R / T / S
    private fun borisKeyBit(code: Int): Int {
        val pos = when (code) {
            KeyEvent.KEYCODE_G, KeyEvent.KEYCODE_7 -> 0
            KeyEvent.KEYCODE_H, KeyEvent.KEYCODE_8 -> 1
            KeyEvent.KEYCODE_9, KeyEvent.KEYCODE_S -> 2
            KeyEvent.KEYCODE_DEL, KeyEvent.KEYCODE_ESCAPE -> 3
            KeyEvent.KEYCODE_D, KeyEvent.KEYCODE_4 -> 4
            KeyEvent.KEYCODE_E, KeyEvent.KEYCODE_5 -> 5
            KeyEvent.KEYCODE_F, KeyEvent.KEYCODE_6 -> 6
            KeyEvent.KEYCODE_T -> 7
            KeyEvent.KEYCODE_A, KeyEvent.KEYCODE_1 -> 8
            KeyEvent.KEYCODE_B, KeyEvent.KEYCODE_2 -> 9
            KeyEvent.KEYCODE_C, KeyEvent.KEYCODE_3 -> 10
            KeyEvent.KEYCODE_R -> 11
            KeyEvent.KEYCODE_0 -> 12
            KeyEvent.KEYCODE_MINUS -> 13
            KeyEvent.KEYCODE_W -> 14
            KeyEvent.KEYCODE_ENTER -> 15
            else -> return 0
        }
        return 1 shl pos
    }

    private fun kitKeyBit(code: Int): Int {
        if (machine.id == "kim1" || machine.id == "tk80") return 0
        val bit = when (code) {
            in KeyEvent.KEYCODE_0..KeyEvent.KEYCODE_9 -> code - KeyEvent.KEYCODE_0
            in KeyEvent.KEYCODE_A..KeyEvent.KEYCODE_F -> 10 + code - KeyEvent.KEYCODE_A
            KeyEvent.KEYCODE_M, KeyEvent.KEYCODE_MINUS -> if (machine.id == "bob85") 17 else 16
            KeyEvent.KEYCODE_G, KeyEvent.KEYCODE_X -> if (machine.id == "bob85") 16 else 17
            KeyEvent.KEYCODE_N, KeyEvent.KEYCODE_ENTER -> if (machine.id == "bob85") 21 else return 0
            KeyEvent.KEYCODE_Q -> if (machine.id == "bob85") 19 else return 0
            KeyEvent.KEYCODE_W -> if (machine.id == "bob85") 20 else return 0
            KeyEvent.KEYCODE_P -> 18
            KeyEvent.KEYCODE_S -> 19
            KeyEvent.KEYCODE_L -> 20
            KeyEvent.KEYCODE_R -> if (machine.id == "bob85") 18 else 21
            KeyEvent.KEYCODE_DPAD_UP -> if (machine.id == "bob85") 21 else 22
            KeyEvent.KEYCODE_DPAD_DOWN -> 23
            KeyEvent.KEYCODE_F3 -> 24
            else -> return 0
        }
        return 1 shl bit
    }

    private fun petKeyBit(code: Int): Int = when (code) {
        KeyEvent.KEYCODE_BUTTON_X, KeyEvent.KEYCODE_DPAD_LEFT, KeyEvent.KEYCODE_1, KeyEvent.KEYCODE_Z -> EggPetBits.A
        KeyEvent.KEYCODE_BUTTON_A, KeyEvent.KEYCODE_DPAD_CENTER, KeyEvent.KEYCODE_ENTER, KeyEvent.KEYCODE_2, KeyEvent.KEYCODE_X -> EggPetBits.B
        KeyEvent.KEYCODE_BUTTON_B, KeyEvent.KEYCODE_DPAD_RIGHT, KeyEvent.KEYCODE_3, KeyEvent.KEYCODE_C -> EggPetBits.C
        KeyEvent.KEYCODE_BUTTON_Y, KeyEvent.KEYCODE_DPAD_UP, KeyEvent.KEYCODE_4, KeyEvent.KEYCODE_S -> EggPetBits.SHAKE
        else -> 0
    }

    private fun apvsKeyBit(code: Int): Int = when (code) {
        KeyEvent.KEYCODE_BUTTON_A, KeyEvent.KEYCODE_BUTTON_B, KeyEvent.KEYCODE_SPACE -> ApvsBits.fire(0)
        KeyEvent.KEYCODE_BUTTON_START -> ApvsBits.START
        KeyEvent.KEYCODE_BUTTON_SELECT -> ApvsBits.SELECT
        KeyEvent.KEYCODE_1, KeyEvent.KEYCODE_NUMPAD_1 -> ApvsBits.key(0, ApvsBits.K1)
        KeyEvent.KEYCODE_2, KeyEvent.KEYCODE_NUMPAD_2 -> ApvsBits.key(0, ApvsBits.K2)
        KeyEvent.KEYCODE_3, KeyEvent.KEYCODE_NUMPAD_3 -> ApvsBits.key(0, ApvsBits.K3)
        KeyEvent.KEYCODE_4, KeyEvent.KEYCODE_NUMPAD_4 -> ApvsBits.key(0, ApvsBits.K4)
        KeyEvent.KEYCODE_5, KeyEvent.KEYCODE_NUMPAD_5 -> ApvsBits.key(0, ApvsBits.K5)
        KeyEvent.KEYCODE_6, KeyEvent.KEYCODE_NUMPAD_6 -> ApvsBits.key(0, ApvsBits.K6)
        KeyEvent.KEYCODE_7, KeyEvent.KEYCODE_NUMPAD_7 -> ApvsBits.key(0, ApvsBits.K7)
        KeyEvent.KEYCODE_8, KeyEvent.KEYCODE_NUMPAD_8 -> ApvsBits.key(0, ApvsBits.K8)
        KeyEvent.KEYCODE_9, KeyEvent.KEYCODE_NUMPAD_9 -> ApvsBits.key(0, ApvsBits.K9)
        KeyEvent.KEYCODE_0, KeyEvent.KEYCODE_NUMPAD_0 -> ApvsBits.key(0, ApvsBits.K0)
        KeyEvent.KEYCODE_DEL, KeyEvent.KEYCODE_BUTTON_X -> ApvsBits.key(0, ApvsBits.KCLEAR)
        KeyEvent.KEYCODE_ENTER, KeyEvent.KEYCODE_NUMPAD_ENTER, KeyEvent.KEYCODE_BUTTON_Y -> ApvsBits.key(0, ApvsBits.KENTER)
        else -> 0
    }

    // d-pad / arrow keys steer player 1's stick fully
    private var dpad = 0
    private fun dpadBit(code: Int) = when (code) {
        KeyEvent.KEYCODE_DPAD_LEFT -> 1; KeyEvent.KEYCODE_DPAD_RIGHT -> 2
        KeyEvent.KEYCODE_DPAD_UP -> 4; KeyEvent.KEYCODE_DPAD_DOWN -> 8
        else -> 0
    }
    private fun applyDpad() {
        val x = (if (dpad and 2 != 0) 1f else 0f) - (if (dpad and 1 != 0) 1f else 0f)
        val y = (if (dpad and 8 != 0) 1f else 0f) - (if (dpad and 4 != 0) 1f else 0f)
        Native.setAnalog(handle, 0, x, y)
    }

    override fun onGenericMotionEvent(event: android.view.MotionEvent): Boolean {
        if (beos != null && event.action == android.view.MotionEvent.ACTION_MOVE &&
            (event.source and android.view.InputDevice.SOURCE_JOYSTICK) == android.view.InputDevice.SOURCE_JOYSTICK) {
            // the sticks push the mouse, the D-pad is the arrow keys
            fun dead(a: Float) = if (kotlin.math.abs(a) < 0.15f) 0f else a
            townsStickX = (dead(event.getAxisValue(android.view.MotionEvent.AXIS_X)) + dead(event.getAxisValue(android.view.MotionEvent.AXIS_Z))).coerceIn(-1f, 1f)
            townsStickY = (dead(event.getAxisValue(android.view.MotionEvent.AXIS_Y)) + dead(event.getAxisValue(android.view.MotionEvent.AXIS_RZ))).coerceIn(-1f, 1f)
            val hx = event.getAxisValue(android.view.MotionEvent.AXIS_HAT_X); val hy = event.getAxisValue(android.view.MotionEvent.AXIS_HAT_Y)
            val hat = (if (hy < -0.5f) 1 else 0) or (if (hy > 0.5f) 2 else 0) or (if (hx < -0.5f) 4 else 0) or (if (hx > 0.5f) 8 else 0)
            for ((i, k) in intArrayOf(0xc8, 0xd0, 0xcb, 0xcd).withIndex()) if ((hat xor beosHat) and (1 shl i) != 0) keyQueue.add(k or (if (hat and (1 shl i) != 0) 0x100 else 0))
            beosHat = hat
            return true
        }
        cpmPc?.let { v ->
            if (event.action == android.view.MotionEvent.ACTION_MOVE && event.isFromSource(android.view.InputDevice.SOURCE_JOYSTICK)) {
                val x = event.getAxisValue(android.view.MotionEvent.AXIS_X) + event.getAxisValue(android.view.MotionEvent.AXIS_HAT_X)
                val y = event.getAxisValue(android.view.MotionEvent.AXIS_Y) + event.getAxisValue(android.view.MotionEvent.AXIS_HAT_Y)
                // one key for each push of the stick
                val m = if (y < -0.5f) 1 else if (y > 0.5f) 2 else if (x < -0.5f) 3 else if (x > 0.5f) 4 else 0
                if (m != stickMask) { stickMask = m; if (m > 0) keyQueue.add(CpmView.WAYS[v.ways].keys[m - 1] or 0x100) }
                return true
            }
        }
        retro?.let { v ->
            if (event.action == android.view.MotionEvent.ACTION_MOVE && event.isFromSource(android.view.InputDevice.SOURCE_JOYSTICK)) {
                val x = event.getAxisValue(android.view.MotionEvent.AXIS_X) + event.getAxisValue(android.view.MotionEvent.AXIS_HAT_X); val y = event.getAxisValue(android.view.MotionEvent.AXIS_Y) + event.getAxisValue(android.view.MotionEvent.AXIS_HAT_Y)
                val by = c64Player(event.deviceId)
                if (v.look.analog || v.look == ConsoleLook.A2600 && v.kind == 1) {
                    fun dead(a: Float) = if (kotlin.math.abs(a) < 0.12f) 0f else a.coerceIn(-1f, 1f)
                    Native.setAnalog(handle, if (by == 0) 0 else 1, dead(x), dead(y))
                    return true
                }
                val m = (if (y < -0.5f) v.look.up else 0) or (if (y > 0.5f) v.look.down else 0) or (if (x < -0.5f) v.look.left else 0) or (if (x > 0.5f) v.look.right else 0)
                val now = (stickMask and (0xff shl by).inv()) or (m shl by)
                if (now != stickMask) { stickMask = now; setTouch(3, now); v.externalMask = keyInputs or now }
                return true
            }
        }
        if (cdi != null && event.action == android.view.MotionEvent.ACTION_MOVE && event.isFromSource(android.view.InputDevice.SOURCE_JOYSTICK)) {
            fun ax(a: Int) = event.getAxisValue(a).let { if (kotlin.math.abs(it) < 0.15f) 0f else it }
            val x = (ax(android.view.MotionEvent.AXIS_X) + ax(android.view.MotionEvent.AXIS_Z) + ax(android.view.MotionEvent.AXIS_HAT_X)).coerceIn(-1f, 1f)
            val y = (ax(android.view.MotionEvent.AXIS_Y) + ax(android.view.MotionEvent.AXIS_RZ) + ax(android.view.MotionEvent.AXIS_HAT_Y)).coerceIn(-1f, 1f)
            synchronized(coreLock) { if (handle != 0L) Native.setAnalog(handle, 0, x, y) }
            return true
        }
        digi?.let { v ->
            if (event.action == android.view.MotionEvent.ACTION_MOVE && event.isFromSource(android.view.InputDevice.SOURCE_JOYSTICK)) {
                val x = event.getAxisValue(android.view.MotionEvent.AXIS_X) + event.getAxisValue(android.view.MotionEvent.AXIS_HAT_X)
                val y = event.getAxisValue(android.view.MotionEvent.AXIS_Y) + event.getAxisValue(android.view.MotionEvent.AXIS_HAT_Y)
                stickMask = (if (y < -0.5f) 1 else 0) or (if (y > 0.5f) 2 else 0) or (if (x < -0.5f) 4 else 0) or (if (x > 0.5f) 8 else 0)
                v.externalMask = keyInputs or stickMask; setTouch(3, stickMask)
                return true
            }
        }
        pocketLcd?.let { v ->
            if (event.action == android.view.MotionEvent.ACTION_MOVE && event.isFromSource(android.view.InputDevice.SOURCE_JOYSTICK)) {
                val x = event.getAxisValue(android.view.MotionEvent.AXIS_X) + event.getAxisValue(android.view.MotionEvent.AXIS_HAT_X)
                val y = event.getAxisValue(android.view.MotionEvent.AXIS_Y) + event.getAxisValue(android.view.MotionEvent.AXIS_HAT_Y)
                stickMask = (if (x < -0.5f) 1 else 0) or (if (x > 0.5f) 2 else 0) or (if (y < -0.5f) 4 else 0) or (if (y > 0.5f) 8 else 0)
                v.externalMask = keyInputs or stickMask; setTouch(3, stickMask)
                return true
            }
        }
        heldCart?.let { v ->
            if (event.action == android.view.MotionEvent.ACTION_MOVE && event.isFromSource(android.view.InputDevice.SOURCE_JOYSTICK)) {
                val sx = event.getAxisValue(android.view.MotionEvent.AXIS_X); val x = sx + event.getAxisValue(android.view.MotionEvent.AXIS_HAT_X)
                val y = event.getAxisValue(android.view.MotionEvent.AXIS_Y) + event.getAxisValue(android.view.MotionEvent.AXIS_HAT_Y)
                if (v.lynx) stickMask = (if (y < -0.5f) 1 else 0) or (if (y > 0.5f) 2 else 0) or (if (x < -0.5f) 4 else 0) or (if (x > 0.5f) 8 else 0)
                else {
                    // the stick is the knob, if the game has one; the cross turns it as well, or presses the keys round the middle
                    val hx = event.getAxisValue(android.view.MotionEvent.AXIS_HAT_X)
                    if (v.usesKnob && (kotlin.math.abs(sx) > 0.12f || heldKnob)) { heldKnob = kotlin.math.abs(sx) > 0.12f; synchronized(coreLock) { if (handle != 0L) Native.setAnalog(handle, 0, (sx * 1.1f).coerceIn(-1f, 1f), 0f) } }
                    stickMask = (if (y < -0.5f) 1 shl 1 else 0) or (if (y > 0.5f) 1 shl 7 else 0) or (if (v.usesKnob) (if (hx < -0.5f) 1 shl 12 else 0) or (if (hx > 0.5f) 1 shl 13 else 0) else (if (x < -0.5f) 1 shl 3 else 0) or (if (x > 0.5f) 1 shl 5 else 0))
                }
                v.externalMask = keyInputs or stickMask; setTouch(3, stickMask)
                return true
            }
        }
        if (cd32 != null && event.action == android.view.MotionEvent.ACTION_MOVE && event.isFromSource(android.view.InputDevice.SOURCE_JOYSTICK)) {
            val x = event.getAxisValue(android.view.MotionEvent.AXIS_X) + event.getAxisValue(android.view.MotionEvent.AXIS_HAT_X); val y = event.getAxisValue(android.view.MotionEvent.AXIS_Y) + event.getAxisValue(android.view.MotionEvent.AXIS_HAT_Y)
            val by = c64Player(event.deviceId) * 2
            val m = (if (y < -0.5f) Cd32View.UP else 0) or (if (y > 0.5f) Cd32View.DOWN else 0) or (if (x < -0.5f) Cd32View.LEFT else 0) or (if (x > 0.5f) Cd32View.RIGHT else 0)
            val now = (stickMask and (0xffff shl by).inv()) or (m shl by)
            if (now != stickMask) { stickMask = now; setTouch(3, now); cd32?.externalMask = (keyInputs or now) and 0xffff }
            return true
        }
        if (classic != null && event.action == android.view.MotionEvent.ACTION_MOVE && event.isFromSource(android.view.InputDevice.SOURCE_JOYSTICK)) {
            val x = event.getAxisValue(android.view.MotionEvent.AXIS_X) + event.getAxisValue(android.view.MotionEvent.AXIS_HAT_X)
            val y = event.getAxisValue(android.view.MotionEvent.AXIS_Y) + event.getAxisValue(android.view.MotionEvent.AXIS_HAT_Y)
            val sh = c64Player(event.deviceId) * 2
            val m = ((if (y < -0.5f) 1 else 0) or (if (y > 0.5f) 2 else 0) or (if (x < -0.5f) 4 else 0) or (if (x > 0.5f) 8 else 0)) shl sh
            val now = stickMask and (0xffff shl sh).inv() or m
            if (now != stickMask) { stickMask = now; setTouch(3, now); classic?.externalMask = (keyInputs or now) and 0xffff }
            return true
        }
        msx2?.let { v ->
            if (event.action == android.view.MotionEvent.ACTION_MOVE && event.isFromSource(android.view.InputDevice.SOURCE_JOYSTICK)) {
                val x = event.getAxisValue(android.view.MotionEvent.AXIS_X) + event.getAxisValue(android.view.MotionEvent.AXIS_HAT_X)
                val y = event.getAxisValue(android.view.MotionEvent.AXIS_Y) + event.getAxisValue(android.view.MotionEvent.AXIS_HAT_Y)
                val m = (if (y < -0.5f) 1 else 0) or (if (y > 0.5f) 2 else 0) or (if (x < -0.5f) 4 else 0) or (if (x > 0.5f) 8 else 0)
                // a second gamepad is the second joystick
                if (c64Player(event.deviceId) != 0) { msxPad2 = msxPad2 and 0x30 or m; setTouch(2, msxPad2 shl 16) } else { stickMask = m; v.externalMask = keyInputs or stickMask }
                return true
            }
        }
        elk?.let { v ->
            if (event.action == android.view.MotionEvent.ACTION_MOVE && event.isFromSource(android.view.InputDevice.SOURCE_JOYSTICK)) {
                val x = event.getAxisValue(android.view.MotionEvent.AXIS_X) + event.getAxisValue(android.view.MotionEvent.AXIS_HAT_X)
                val y = event.getAxisValue(android.view.MotionEvent.AXIS_Y) + event.getAxisValue(android.view.MotionEvent.AXIS_HAT_Y)
                stickMask = (if (y < -0.5f) 1 else 0) or (if (y > 0.5f) 2 else 0) or (if (x < -0.5f) 4 else 0) or (if (x > 0.5f) 8 else 0)
                v.externalMask = keyInputs or stickMask
                return true
            }
        }
        home?.let { v ->
            if (event.action == android.view.MotionEvent.ACTION_MOVE && event.isFromSource(android.view.InputDevice.SOURCE_JOYSTICK)) {
                val x = event.getAxisValue(android.view.MotionEvent.AXIS_X) + event.getAxisValue(android.view.MotionEvent.AXIS_HAT_X)
                val y = event.getAxisValue(android.view.MotionEvent.AXIS_Y) + event.getAxisValue(android.view.MotionEvent.AXIS_HAT_Y)
                if (v.look.hasMouse) {
                    // the right stick is the mouse; the left one the joystick, all of its way, while the pad is one
                    fun dead(a: Float) = if (kotlin.math.abs(a) < 0.15f) 0f else a
                    townsStickX = dead(event.getAxisValue(android.view.MotionEvent.AXIS_Z)); townsStickY = dead(event.getAxisValue(android.view.MotionEvent.AXIS_RZ)) * 0.5f
                    if (v.keys.codes[0] == HomeLook.JOY) { Native.setAnalog(handle, 0, dead(x), dead(y)); stickMask = 0; v.externalMask = keyInputs; return true }
                }
                val m = (if (y < -0.5f) 1 else 0) or (if (y > 0.5f) 2 else 0) or (if (x < -0.5f) 4 else 0) or (if (x > 0.5f) 8 else 0)
                if (v.look.hasJoy && c64Player(event.deviceId) != 0) { msxPad2 = msxPad2 and 0x30 or m; setTouch(2, v.look.joyBits(msxPad2) shl v.look.joy2) } else { stickMask = m; v.externalMask = keyInputs or stickMask }
                return true
            }
        }
        c64?.let { v ->
            if (event.action == android.view.MotionEvent.ACTION_MOVE &&
                (event.source and android.view.InputDevice.SOURCE_JOYSTICK) == android.view.InputDevice.SOURCE_JOYSTICK) {
                val x = event.getAxisValue(android.view.MotionEvent.AXIS_X) + event.getAxisValue(android.view.MotionEvent.AXIS_HAT_X)
                val y = event.getAxisValue(android.view.MotionEvent.AXIS_Y) + event.getAxisValue(android.view.MotionEvent.AXIS_HAT_Y)
                val m = ((if (y < -0.5f) C64Bits.UP else 0) or (if (y > 0.5f) C64Bits.DOWN else 0) or (if (x < -0.5f) C64Bits.LEFT else 0) or (if (x > 0.5f) C64Bits.RIGHT else 0)) shl c64Player(event.deviceId)
                val mask = 0xff shl c64Player(event.deviceId)
                val now = stickMask and mask.inv() or m
                if (now != stickMask) { stickMask = now; setTouch(3, now); v.externalMask = (keyInputs or now) and 0xff }
                return true
            }
        }
        towns?.let { v ->
            if (event.action == android.view.MotionEvent.ACTION_MOVE &&
                (event.source and android.view.InputDevice.SOURCE_JOYSTICK) == android.view.InputDevice.SOURCE_JOYSTICK) {
                // left stick and hat: the pad; right stick: the mouse
                val x = event.getAxisValue(android.view.MotionEvent.AXIS_X) + event.getAxisValue(android.view.MotionEvent.AXIS_HAT_X)
                val y = event.getAxisValue(android.view.MotionEvent.AXIS_Y) + event.getAxisValue(android.view.MotionEvent.AXIS_HAT_Y)
                var m = 0
                if (y < -0.5f) m = m or TownsBits.UP
                if (y > 0.5f) m = m or TownsBits.DOWN
                if (x < -0.5f) m = m or TownsBits.LEFT
                if (x > 0.5f) m = m or TownsBits.RIGHT
                if (m != stickMask) { stickMask = m; setTouch(3, m); v.externalMask = keyInputs or m }
                fun dead(a: Float) = if (kotlin.math.abs(a) < 0.15f) 0f else a
                townsStickX = dead(event.getAxisValue(android.view.MotionEvent.AXIS_Z))
                townsStickY = dead(event.getAxisValue(android.view.MotionEvent.AXIS_RZ))
                return true
            }
        }
        if (atari != null && event.action == android.view.MotionEvent.ACTION_MOVE &&
            (event.source and android.view.InputDevice.SOURCE_JOYSTICK) == android.view.InputDevice.SOURCE_JOYSTICK) {
            val x = event.getAxisValue(android.view.MotionEvent.AXIS_X) + event.getAxisValue(android.view.MotionEvent.AXIS_HAT_X)
            val y = event.getAxisValue(android.view.MotionEvent.AXIS_Y) + event.getAxisValue(android.view.MotionEvent.AXIS_HAT_Y)
            var m = atariStick and AtariXlView.FIRE
            if (y < -0.5f) m = m or AtariXlView.UP
            if (y > 0.5f) m = m or AtariXlView.DOWN
            if (x < -0.5f) m = m or AtariXlView.LEFT
            if (x > 0.5f) m = m or AtariXlView.RIGHT
            if (m != atariStick) setAtariStick(m)
            return true
        }
        if ((machine.skin == Skin.HANDHELD || machine.skin == Skin.KARAOKE) && event.action == android.view.MotionEvent.ACTION_MOVE &&
            (event.source and android.view.InputDevice.SOURCE_JOYSTICK) == android.view.InputDevice.SOURCE_JOYSTICK) {
            val x = event.getAxisValue(android.view.MotionEvent.AXIS_X) + event.getAxisValue(android.view.MotionEvent.AXIS_HAT_X)
            val y = event.getAxisValue(android.view.MotionEvent.AXIS_Y) + event.getAxisValue(android.view.MotionEvent.AXIS_HAT_Y)
            var m = 0
            if (y < -0.5f) m = m or HandheldView.UP
            if (y > 0.5f) m = m or HandheldView.DOWN
            if (x < -0.5f) m = m or HandheldView.LEFT
            if (x > 0.5f) m = m or HandheldView.RIGHT
            if (m != stickMask) { stickMask = m; setTouch(3, m); handheld?.externalMask = keyInputs or m; karaoke?.externalMask = keyInputs or m }
            return true
        }
        if ((machine.skin == Skin.PHONE_CASE || machine.skin == Skin.ARCADE_CABINET || machine.skin == Skin.BASIC_FUN) && event.action == android.view.MotionEvent.ACTION_MOVE &&
            (event.source and android.view.InputDevice.SOURCE_JOYSTICK) == android.view.InputDevice.SOURCE_JOYSTICK) {
            // left stick and hat both drive the D-pad
            val x = event.getAxisValue(android.view.MotionEvent.AXIS_X) + event.getAxisValue(android.view.MotionEvent.AXIS_HAT_X)
            val y = event.getAxisValue(android.view.MotionEvent.AXIS_Y) + event.getAxisValue(android.view.MotionEvent.AXIS_HAT_Y)
            var m = 0
            if (y < -0.5f) m = m or 0x10
            if (y > 0.5f) m = m or 0x20
            if (x < -0.5f) m = m or 0x40
            if (x > 0.5f) m = m or 0x80
            if (m != stickMask) { stickMask = m; setTouch(3, m); phone?.externalMask = keyInputs or m; arcade?.externalMask = keyInputs or m; bfCab?.externalMask = keyInputs or m }
            return true
        }
        if (machine.skin == Skin.GAME_WAVE && event.action == android.view.MotionEvent.ACTION_MOVE &&
            (event.source and android.view.InputDevice.SOURCE_JOYSTICK) == android.view.InputDevice.SOURCE_JOYSTICK) {
            // left stick and hat both drive the remote's arrow keys
            val x = event.getAxisValue(android.view.MotionEvent.AXIS_X) + event.getAxisValue(android.view.MotionEvent.AXIS_HAT_X)
            val y = event.getAxisValue(android.view.MotionEvent.AXIS_Y) + event.getAxisValue(android.view.MotionEvent.AXIS_HAT_Y)
            var m = 0
            if (y < -0.5f) m = m or GwBits.UP
            if (y > 0.5f) m = m or GwBits.DOWN
            if (x < -0.5f) m = m or GwBits.LEFT
            if (x > 0.5f) m = m or GwBits.RIGHT
            if (m != stickMask) { stickMask = m; setTouch(3, m); gwRemote?.externalMask = keyInputs or m }
            return true
        }
        if (machine.skin == Skin.VSMILE && event.action == android.view.MotionEvent.ACTION_MOVE &&
            (event.source and android.view.InputDevice.SOURCE_JOYSTICK) == android.view.InputDevice.SOURCE_JOYSTICK) {
            // the left stick and hat drive the V.Smile's joystick
            val x = event.getAxisValue(android.view.MotionEvent.AXIS_X) + event.getAxisValue(android.view.MotionEvent.AXIS_HAT_X)
            val y = event.getAxisValue(android.view.MotionEvent.AXIS_Y) + event.getAxisValue(android.view.MotionEvent.AXIS_HAT_Y)
            var m = 0
            if (y < -0.5f) m = m or VsBits.UP
            if (y > 0.5f) m = m or VsBits.DOWN
            if (x < -0.5f) m = m or VsBits.LEFT
            if (x > 0.5f) m = m or VsBits.RIGHT
            if (m != stickMask) { stickMask = m; setTouch(3, m); vsPad?.externalMask = keyInputs or m }
            return true
        }
        if (coleco != null && event.action == android.view.MotionEvent.ACTION_MOVE &&
            (event.source and android.view.InputDevice.SOURCE_JOYSTICK) == android.view.InputDevice.SOURCE_JOYSTICK) {
            // the left stick and hat lean the joystick; what turns or rolls is on the right stick,
            // and on the left one too for the steering wheel and the ball
            val kind = coleco!!.kind
            fun axis(a: Int) = event.getAxisValue(a).let { if (kotlin.math.abs(it) < 0.15f) 0f else it }
            val lx = axis(android.view.MotionEvent.AXIS_X); val ly = axis(android.view.MotionEvent.AXIS_Y)
            val hx = axis(android.view.MotionEvent.AXIS_HAT_X); val hy = axis(android.view.MotionEvent.AXIS_HAT_Y)
            val x = if (kind == ColecoBits.WHEEL || kind == ColecoBits.ROLLER) hx else lx + hx
            val y = if (kind == ColecoBits.ROLLER) hy else ly + hy
            var m = 0
            if (y < -0.5f) m = m or ColecoBits.UP
            if (y > 0.5f) m = m or ColecoBits.DOWN
            if (x < -0.5f) m = m or ColecoBits.LEFT
            if (x > 0.5f) m = m or ColecoBits.RIGHT
            m = ColecoBits.forKind(m, kind)
            if (m != stickMask) { stickMask = m; setTouch(3, m); coleco?.externalMask = keyInputs or m }
            val rx = axis(android.view.MotionEvent.AXIS_Z); val ry = axis(android.view.MotionEvent.AXIS_RZ)
            colecoStickX = (rx + if (kind == ColecoBits.WHEEL) lx + hx else if (kind == ColecoBits.ROLLER) lx else 0f).coerceIn(-1f, 1f)
            colecoStickY = (ry + if (kind == ColecoBits.ROLLER) ly else 0f).coerceIn(-1f, 1f)
            return true
        }
        if (machine.skin == Skin.LOOPY && event.action == android.view.MotionEvent.ACTION_MOVE &&
            (event.source and android.view.InputDevice.SOURCE_JOYSTICK) == android.view.InputDevice.SOURCE_JOYSTICK) {
            // left stick and hat both drive the cross key
            val x = event.getAxisValue(android.view.MotionEvent.AXIS_X) + event.getAxisValue(android.view.MotionEvent.AXIS_HAT_X)
            val y = event.getAxisValue(android.view.MotionEvent.AXIS_Y) + event.getAxisValue(android.view.MotionEvent.AXIS_HAT_Y)
            var m = 0
            if (y < -0.5f) m = m or LpBits.UP
            if (y > 0.5f) m = m or LpBits.DOWN
            if (x < -0.5f) m = m or LpBits.LEFT
            if (x > 0.5f) m = m or LpBits.RIGHT
            if (m != stickMask) { stickMask = m; setTouch(3, m); lpPad?.externalMask = keyInputs or m }
            return true
        }
        palm?.let { v ->
            if (event.action == android.view.MotionEvent.ACTION_MOVE && event.isFromSource(android.view.InputDevice.SOURCE_JOYSTICK)) {
                val m = v.stick(event.getAxisValue(android.view.MotionEvent.AXIS_X) + event.getAxisValue(android.view.MotionEvent.AXIS_HAT_X), event.getAxisValue(android.view.MotionEvent.AXIS_Y) + event.getAxisValue(android.view.MotionEvent.AXIS_HAT_Y))
                if (m != stickMask) { stickMask = m; setTouch(3, m); v.externalMask = keyInputs or m }
                return true
            }
        }
        if ((machine.skin == Skin.GAME_GEAR || machine.skin == Skin.GAME_BOY || machine.skin == Skin.ARDUBOY) && event.action == android.view.MotionEvent.ACTION_MOVE && event.isFromSource(android.view.InputDevice.SOURCE_JOYSTICK)) {
            val x = event.getAxisValue(android.view.MotionEvent.AXIS_X) + event.getAxisValue(android.view.MotionEvent.AXIS_HAT_X)
            val y = event.getAxisValue(android.view.MotionEvent.AXIS_Y) + event.getAxisValue(android.view.MotionEvent.AXIS_HAT_Y)
            val m = (if (y < -0.5f) GgBits.UP else 0) or (if (y > 0.5f) GgBits.DOWN else 0) or (if (x < -0.5f) GgBits.LEFT else 0) or (if (x > 0.5f) GgBits.RIGHT else 0)
            if (m != stickMask) { stickMask = m; setTouch(3, m); gear?.externalMask = keyInputs or m; gameBoy?.externalMask = keyInputs or m; ardu?.externalMask = keyInputs or m }
            return true
        }
        if (machine.skin == Skin.PLAYDIA && event.action == android.view.MotionEvent.ACTION_MOVE &&
            (event.source and android.view.InputDevice.SOURCE_JOYSTICK) == android.view.InputDevice.SOURCE_JOYSTICK) {
            // left stick and hat both drive the cross pad
            val x = event.getAxisValue(android.view.MotionEvent.AXIS_X) + event.getAxisValue(android.view.MotionEvent.AXIS_HAT_X)
            val y = event.getAxisValue(android.view.MotionEvent.AXIS_Y) + event.getAxisValue(android.view.MotionEvent.AXIS_HAT_Y)
            var m = 0
            if (y < -0.5f) m = m or PdBits.UP
            if (y > 0.5f) m = m or PdBits.DOWN
            if (x < -0.5f) m = m or PdBits.LEFT
            if (x > 0.5f) m = m or PdBits.RIGHT
            if (m != stickMask) { stickMask = m; setTouch(3, m); pdPad?.externalMask = keyInputs or m }
            return true
        }
        if (machine.skin == Skin.HYPERSCAN && event.action == android.view.MotionEvent.ACTION_MOVE &&
            (event.source and android.view.InputDevice.SOURCE_JOYSTICK) == android.view.InputDevice.SOURCE_JOYSTICK) {
            // a real stick is the controller's analog stick; the hat moves it all the way
            var x = event.getAxisValue(android.view.MotionEvent.AXIS_X) + event.getAxisValue(android.view.MotionEvent.AXIS_HAT_X)
            var y = event.getAxisValue(android.view.MotionEvent.AXIS_Y) + event.getAxisValue(android.view.MotionEvent.AXIS_HAT_Y)
            x = x.coerceIn(-1f, 1f); y = y.coerceIn(-1f, 1f)
            synchronized(coreLock) { Native.setAnalog(handle, 0, x, y) }
            return true
        }
        if (machine.skin == Skin.CLICKSTART && event.action == android.view.MotionEvent.ACTION_MOVE &&
            (event.source and android.view.InputDevice.SOURCE_JOYSTICK) == android.view.InputDevice.SOURCE_JOYSTICK) {
            val x = event.getAxisValue(android.view.MotionEvent.AXIS_X) + event.getAxisValue(android.view.MotionEvent.AXIS_HAT_X)
            val y = event.getAxisValue(android.view.MotionEvent.AXIS_Y) + event.getAxisValue(android.view.MotionEvent.AXIS_HAT_Y)
            var m = 0
            if (y < -0.5f) m = m or 0x100
            if (y > 0.5f) m = m or 0x200
            if (x < -0.5f) m = m or 0x400
            if (x > 0.5f) m = m or 0x800
            stickMask = m
            return true
        }
        if (machine.skin == Skin.GLOBE && event.action == android.view.MotionEvent.ACTION_MOVE &&
            (event.source and android.view.InputDevice.SOURCE_JOYSTICK) == android.view.InputDevice.SOURCE_JOYSTICK) {
            // left stick or hat: the arrow pad; the right stick turns the globe
            val x = event.getAxisValue(android.view.MotionEvent.AXIS_X) + event.getAxisValue(android.view.MotionEvent.AXIS_HAT_X)
            val y = event.getAxisValue(android.view.MotionEvent.AXIS_Y) + event.getAxisValue(android.view.MotionEvent.AXIS_HAT_Y)
            val r = event.getAxisValue(android.view.MotionEvent.AXIS_Z)
            var m = 0
            if (y < -0.5f) m = m or GlobeBits.UP
            if (y > 0.5f) m = m or GlobeBits.DOWN
            if (x < -0.5f) m = m or GlobeBits.LEFT
            if (x > 0.5f) m = m or GlobeBits.RIGHT
            if (r < -0.4f) m = m or GlobeBits.SPIN_LEFT
            if (r > 0.4f) m = m or GlobeBits.SPIN_RIGHT
            if (m != stickMask) { stickMask = m; setTouch(3, m); tvGlobe?.externalMask = keyInputs or m }
            return true
        }
        if (machine.skin == Skin.CLASSIC_MAX && event.action == android.view.MotionEvent.ACTION_MOVE &&
            (event.source and android.view.InputDevice.SOURCE_JOYSTICK) == android.view.InputDevice.SOURCE_JOYSTICK) {
            // left stick or hat: the D-pad
            val x = event.getAxisValue(android.view.MotionEvent.AXIS_X) + event.getAxisValue(android.view.MotionEvent.AXIS_HAT_X)
            val y = event.getAxisValue(android.view.MotionEvent.AXIS_Y) + event.getAxisValue(android.view.MotionEvent.AXIS_HAT_Y)
            var m = 0
            if (y < -0.5f) m = m or CmpBits.UP
            if (y > 0.5f) m = m or CmpBits.DOWN
            if (x < -0.5f) m = m or CmpBits.LEFT
            if (x > 0.5f) m = m or CmpBits.RIGHT
            if (m != stickMask) { stickMask = m; setTouch(3, m); cmp?.externalMask = keyInputs or m }
            return true
        }
        if (machine.skin == Skin.DS && event.action == android.view.MotionEvent.ACTION_MOVE &&
            (event.source and android.view.InputDevice.SOURCE_JOYSTICK) == android.view.InputDevice.SOURCE_JOYSTICK) {
            // left stick and hat both drive the cross; L2 as an analog trigger blows into the microphone
            val x = event.getAxisValue(android.view.MotionEvent.AXIS_X) + event.getAxisValue(android.view.MotionEvent.AXIS_HAT_X)
            val y = event.getAxisValue(android.view.MotionEvent.AXIS_Y) + event.getAxisValue(android.view.MotionEvent.AXIS_HAT_Y)
            var m = 0
            if (y < -0.4f) m = m or DsBits.UP
            if (y > 0.4f) m = m or DsBits.DOWN
            if (x < -0.4f) m = m or DsBits.LEFT
            if (x > 0.4f) m = m or DsBits.RIGHT
            if (maxOf(event.getAxisValue(android.view.MotionEvent.AXIS_LTRIGGER), event.getAxisValue(android.view.MotionEvent.AXIS_BRAKE)) > 0.5f) m = m or DsBits.BLOW
            if (m != stickMask) { stickMask = m; setTouch(3, m); ds?.externalMask = keyInputs or m; ds2?.externalMask = keyInputs or m }
            return true
        }
        if (machine.skin == Skin.GIZMONDO && event.action == android.view.MotionEvent.ACTION_MOVE &&
            (event.source and android.view.InputDevice.SOURCE_JOYSTICK) == android.view.InputDevice.SOURCE_JOYSTICK) {
            val x = event.getAxisValue(android.view.MotionEvent.AXIS_X) + event.getAxisValue(android.view.MotionEvent.AXIS_HAT_X)
            val y = event.getAxisValue(android.view.MotionEvent.AXIS_Y) + event.getAxisValue(android.view.MotionEvent.AXIS_HAT_Y)
            var m = 0
            if (y < -0.5f) m = m or GizBits.UP
            if (y > 0.5f) m = m or GizBits.DOWN
            if (x < -0.5f) m = m or GizBits.LEFT
            if (x > 0.5f) m = m or GizBits.RIGHT
            if (m != stickMask) { stickMask = m; setTouch(3, m); giz?.externalMask = keyInputs or m; zod?.externalMask = keyInputs or m }
            return true
        }
        if (machine.skin == Skin.ARCADE_GENIUS && event.action == android.view.MotionEvent.ACTION_MOVE &&
            (event.source and android.view.InputDevice.SOURCE_JOYSTICK) == android.view.InputDevice.SOURCE_JOYSTICK) {
            val x = event.getAxisValue(android.view.MotionEvent.AXIS_X) + event.getAxisValue(android.view.MotionEvent.AXIS_HAT_X)
            val y = event.getAxisValue(android.view.MotionEvent.AXIS_Y) + event.getAxisValue(android.view.MotionEvent.AXIS_HAT_Y)
            var m = 0
            if (y < -0.5f) m = m or GeniusBits.UP
            if (y > 0.5f) m = m or GeniusBits.DOWN
            if (x < -0.5f) m = m or GeniusBits.LEFT
            if (x > 0.5f) m = m or GeniusBits.RIGHT
            if (m != stickMask) { stickMask = m; setTouch(3, m); genius?.externalMask = keyInputs or m }
            return true
        }
        if (machine.skin == Skin.FLIGHT_STICK && event.action == android.view.MotionEvent.ACTION_MOVE &&
            (event.source and android.view.InputDevice.SOURCE_JOYSTICK) == android.view.InputDevice.SOURCE_JOYSTICK) {
            val x = event.getAxisValue(android.view.MotionEvent.AXIS_X) + event.getAxisValue(android.view.MotionEvent.AXIS_HAT_X)
            val y = event.getAxisValue(android.view.MotionEvent.AXIS_Y) + event.getAxisValue(android.view.MotionEvent.AXIS_HAT_Y)
            var m = 0
            if (y < -0.5f) m = m or FlightStickView.UP
            if (y > 0.5f) m = m or FlightStickView.DOWN
            if (x < -0.5f) m = m or FlightStickView.LEFT
            if (x > 0.5f) m = m or FlightStickView.RIGHT
            if (m != stickMask) { stickMask = m; setTouch(3, m); flightStick?.externalMask = keyInputs or m }
            return true
        }
        if (lightGun && !cassetteGun && event.action == android.view.MotionEvent.ACTION_MOVE &&
            (event.source and android.view.InputDevice.SOURCE_JOYSTICK) == android.view.InputDevice.SOURCE_JOYSTICK) {
            // either stick aims, straight at the spot (the edges are within reach)
            val sx = event.getAxisValue(android.view.MotionEvent.AXIS_X); val sy = event.getAxisValue(android.view.MotionEvent.AXIS_Y)
            val rx = event.getAxisValue(android.view.MotionEvent.AXIS_Z); val ry = event.getAxisValue(android.view.MotionEvent.AXIS_RZ)
            val left = sx * sx + sy * sy >= rx * rx + ry * ry
            val at = android.graphics.PointF((0.5f + 0.6f * (if (left) sx else rx)).coerceIn(0f, 1f), (0.5f + 0.6f * (if (left) sy else ry)).coerceIn(0f, 1f))
            Native.setAnalog(handle, 2, at.x, at.y)
            tv.cross = at; picture?.cross = at; secondPicture?.cross = at
            return true
        }
        if (handCamera && event.action == android.view.MotionEvent.ACTION_MOVE &&
            (event.source and android.view.InputDevice.SOURCE_JOYSTICK) == android.view.InputDevice.SOURCE_JOYSTICK) {
            // the left stick or the pad moves the left hand, the right stick the right one
            for (i in 0..5) handAxis[i] = event.getAxisValue(intArrayOf(android.view.MotionEvent.AXIS_X, android.view.MotionEvent.AXIS_Y, android.view.MotionEvent.AXIS_Z, android.view.MotionEvent.AXIS_RZ, android.view.MotionEvent.AXIS_HAT_X, android.view.MotionEvent.AXIS_HAT_Y)[i])
            return true
        }
        if (airCannon && event.action == android.view.MotionEvent.ACTION_MOVE &&
            (event.source and android.view.InputDevice.SOURCE_JOYSTICK) == android.view.InputDevice.SOURCE_JOYSTICK) {
            // either stick aims
            val sx = event.getAxisValue(android.view.MotionEvent.AXIS_X); val sy = event.getAxisValue(android.view.MotionEvent.AXIS_Y)
            val rx = event.getAxisValue(android.view.MotionEvent.AXIS_Z); val ry = event.getAxisValue(android.view.MotionEvent.AXIS_RZ)
            val left = sx * sx + sy * sy >= rx * rx + ry * ry
            Native.setAnalog(handle, 0, (1.2f * (if (left) sx else rx)).coerceIn(-1f, 1f), (1.2f * (if (left) sy else ry)).coerceIn(-1f, 1f))
            return true
        }
        if ((machine.skin == Skin.ABL_TV || machine.skin == Skin.PAD_TV || machine.skin == Skin.HH) && event.action == android.view.MotionEvent.ACTION_MOVE &&
            (event.source and android.view.InputDevice.SOURCE_JOYSTICK) == android.view.InputDevice.SOURCE_JOYSTICK) {
            val x = event.getAxisValue(android.view.MotionEvent.AXIS_X) + event.getAxisValue(android.view.MotionEvent.AXIS_HAT_X)
            val y = event.getAxisValue(android.view.MotionEvent.AXIS_Y) + event.getAxisValue(android.view.MotionEvent.AXIS_HAT_Y)
            fun bit(code: Int) = keyBit(code)
            var m = 0
            if (y < -0.5f) m = m or bit(KeyEvent.KEYCODE_DPAD_UP)
            if (y > 0.5f) m = m or bit(KeyEvent.KEYCODE_DPAD_DOWN)
            if (x < -0.5f) m = m or bit(KeyEvent.KEYCODE_DPAD_LEFT)
            if (x > 0.5f) m = m or bit(KeyEvent.KEYCODE_DPAD_RIGHT)
            if (m != stickMask) { stickMask = m; setTouch(3, m); ablPad?.externalMask = keyInputs or m; padTv?.externalMask = keyInputs or m; hh?.externalMask = keyInputs or m }
            return true
        }
        if ((machine.skin == Skin.APVS_1292 || machine.skin == Skin.ARCADIA) && event.action == android.view.MotionEvent.ACTION_MOVE &&
            (event.source and android.view.InputDevice.SOURCE_JOYSTICK) == android.view.InputDevice.SOURCE_JOYSTICK) {
            fun both(a: Int, hat: Int) = (event.getAxisValue(a) + event.getAxisValue(hat)).coerceIn(-1f, 1f)
            Native.setAnalog(handle, 0, both(android.view.MotionEvent.AXIS_X, android.view.MotionEvent.AXIS_HAT_X), both(android.view.MotionEvent.AXIS_Y, android.view.MotionEvent.AXIS_HAT_Y))
            Native.setAnalog(handle, 1, event.getAxisValue(android.view.MotionEvent.AXIS_Z), event.getAxisValue(android.view.MotionEvent.AXIS_RZ))
            return true
        }
        return super.onGenericMotionEvent(event)
    }

    // NES-style pad: A 0x01, B 0x02, Select 0x04, Start 0x08, Up 0x10, Down 0x20, Left 0x40, Right 0x80
    private fun caseKeyBit(code: Int): Int = when (code) {
        KeyEvent.KEYCODE_BUTTON_B, KeyEvent.KEYCODE_BUTTON_Y, KeyEvent.KEYCODE_X -> 0x01
        KeyEvent.KEYCODE_BUTTON_A, KeyEvent.KEYCODE_BUTTON_X, KeyEvent.KEYCODE_Z -> 0x02
        KeyEvent.KEYCODE_BUTTON_SELECT, KeyEvent.KEYCODE_SPACE, KeyEvent.KEYCODE_SHIFT_RIGHT -> 0x04
        KeyEvent.KEYCODE_BUTTON_START, KeyEvent.KEYCODE_ENTER -> 0x08
        KeyEvent.KEYCODE_DPAD_UP, KeyEvent.KEYCODE_W -> 0x10
        KeyEvent.KEYCODE_DPAD_DOWN, KeyEvent.KEYCODE_S -> 0x20
        KeyEvent.KEYCODE_DPAD_LEFT, KeyEvent.KEYCODE_A -> 0x40
        KeyEvent.KEYCODE_DPAD_RIGHT, KeyEvent.KEYCODE_D -> 0x80
        else -> 0
    }

    private fun handheldKeyBit(code: Int): Int = when (code) {
        KeyEvent.KEYCODE_BUTTON_B, KeyEvent.KEYCODE_BUTTON_Y, KeyEvent.KEYCODE_X -> HandheldView.A
        KeyEvent.KEYCODE_BUTTON_A, KeyEvent.KEYCODE_BUTTON_X, KeyEvent.KEYCODE_Z -> HandheldView.B
        KeyEvent.KEYCODE_BUTTON_START, KeyEvent.KEYCODE_ENTER -> HandheldView.START
        KeyEvent.KEYCODE_DPAD_UP, KeyEvent.KEYCODE_W -> HandheldView.UP
        KeyEvent.KEYCODE_DPAD_DOWN, KeyEvent.KEYCODE_S -> HandheldView.DOWN
        KeyEvent.KEYCODE_DPAD_LEFT, KeyEvent.KEYCODE_A -> HandheldView.LEFT
        KeyEvent.KEYCODE_DPAD_RIGHT, KeyEvent.KEYCODE_D -> HandheldView.RIGHT
        else -> 0
    }

    private fun danceKeyBit(code: Int): Int = when (code) {
        KeyEvent.KEYCODE_DPAD_UP, KeyEvent.KEYCODE_W -> DanceMatBits.UP
        KeyEvent.KEYCODE_DPAD_DOWN, KeyEvent.KEYCODE_S -> DanceMatBits.DOWN
        KeyEvent.KEYCODE_DPAD_LEFT, KeyEvent.KEYCODE_A -> DanceMatBits.LEFT
        KeyEvent.KEYCODE_DPAD_RIGHT, KeyEvent.KEYCODE_D -> DanceMatBits.RIGHT
        KeyEvent.KEYCODE_BUTTON_L1, KeyEvent.KEYCODE_Q -> DanceMatBits.UP_LEFT
        KeyEvent.KEYCODE_BUTTON_R1, KeyEvent.KEYCODE_E -> DanceMatBits.UP_RIGHT
        KeyEvent.KEYCODE_BUTTON_A, KeyEvent.KEYCODE_BUTTON_START, KeyEvent.KEYCODE_ENTER -> DanceMatBits.START
        KeyEvent.KEYCODE_BUTTON_B, KeyEvent.KEYCODE_BUTTON_SELECT, KeyEvent.KEYCODE_ESCAPE -> DanceMatBits.BACK
        else -> 0
    }

    private fun deskKey(code: Int): Int = if (machine.skin == Skin.DESKTOP_3B1) key3b1(code) else if (machine.skin == Skin.BK) bkKey(code) else ngenKey(code)

    /** A real keyboard on the BK: KOI-7 codes (capitals), BK control keys on the spare PC keys. */
    private fun bkKey(code: Int): Int = when (code) {
        in KeyEvent.KEYCODE_A..KeyEvent.KEYCODE_Z -> 0x41 + (code - KeyEvent.KEYCODE_A)
        in KeyEvent.KEYCODE_0..KeyEvent.KEYCODE_9 -> 0x30 + (code - KeyEvent.KEYCODE_0)
        KeyEvent.KEYCODE_SPACE -> 0x20
        KeyEvent.KEYCODE_ENTER, KeyEvent.KEYCODE_NUMPAD_ENTER -> 0x0a
        KeyEvent.KEYCODE_DEL -> 0x18                      // ЗБ
        KeyEvent.KEYCODE_TAB -> 0x09
        KeyEvent.KEYCODE_ESCAPE -> 0x03                   // КТ
        KeyEvent.KEYCODE_BREAK, KeyEvent.KEYCODE_F12 -> 0x80   // СТОП
        KeyEvent.KEYCODE_DPAD_LEFT -> 0x08; KeyEvent.KEYCODE_DPAD_RIGHT -> 0x19
        KeyEvent.KEYCODE_DPAD_UP -> 0x1a; KeyEvent.KEYCODE_DPAD_DOWN -> 0x1b
        KeyEvent.KEYCODE_PAGE_UP -> 0x0e; KeyEvent.KEYCODE_PAGE_DOWN -> 0x0f   // РУС / ЛАТ
        KeyEvent.KEYCODE_F1 -> 0x01; KeyEvent.KEYCODE_F2 -> 0x0b; KeyEvent.KEYCODE_F3 -> 0x16; KeyEvent.KEYCODE_F4 -> 0x17
        KeyEvent.KEYCODE_F5 -> 0x02; KeyEvent.KEYCODE_F6 -> 0x04; KeyEvent.KEYCODE_F7 -> 0x00; KeyEvent.KEYCODE_F8 -> 0x0c
        KeyEvent.KEYCODE_INSERT -> 0x13
        KeyEvent.KEYCODE_MINUS -> 0x2d; KeyEvent.KEYCODE_EQUALS -> 0x3d; KeyEvent.KEYCODE_SEMICOLON -> 0x3b
        KeyEvent.KEYCODE_COMMA -> 0x2c; KeyEvent.KEYCODE_PERIOD -> 0x2e; KeyEvent.KEYCODE_SLASH -> 0x2f
        KeyEvent.KEYCODE_LEFT_BRACKET -> 0x5b; KeyEvent.KEYCODE_RIGHT_BRACKET -> 0x5d; KeyEvent.KEYCODE_BACKSLASH -> 0x5c
        KeyEvent.KEYCODE_APOSTROPHE -> 0x27
        else -> -1
    }

    /** A real keyboard on the 3B1's (scan codes as freebee/keyboard.c; office keys on the spare PC keys). */
    private fun key3b1(code: Int): Int = when (code) {
        in KeyEvent.KEYCODE_A..KeyEvent.KEYCODE_Z -> 0x61 + (code - KeyEvent.KEYCODE_A)
        in KeyEvent.KEYCODE_0..KeyEvent.KEYCODE_9 -> 0x30 + (code - KeyEvent.KEYCODE_0)
        KeyEvent.KEYCODE_SPACE -> 0x20
        KeyEvent.KEYCODE_ENTER -> 0x0d
        KeyEvent.KEYCODE_NUMPAD_ENTER -> 0x0a
        KeyEvent.KEYCODE_TAB -> 0x09
        KeyEvent.KEYCODE_DEL -> 0x08
        KeyEvent.KEYCODE_FORWARD_DEL -> 0x7f
        KeyEvent.KEYCODE_ESCAPE -> 0x1b
        KeyEvent.KEYCODE_SHIFT_LEFT -> 0x48
        KeyEvent.KEYCODE_SHIFT_RIGHT -> 0x49
        KeyEvent.KEYCODE_CTRL_LEFT -> 0x4c
        KeyEvent.KEYCODE_CTRL_RIGHT -> 0x4d
        KeyEvent.KEYCODE_CAPS_LOCK -> 0x45
        KeyEvent.KEYCODE_NUM_LOCK -> 0x7e
        KeyEvent.KEYCODE_BREAK -> 0x25
        KeyEvent.KEYCODE_DPAD_UP -> 0x01
        KeyEvent.KEYCODE_DPAD_DOWN -> 0x0b
        KeyEvent.KEYCODE_DPAD_LEFT -> 0x0e
        KeyEvent.KEYCODE_DPAD_RIGHT -> 0x0f
        KeyEvent.KEYCODE_PAGE_UP -> 0x2a          // Help
        KeyEvent.KEYCODE_PAGE_DOWN -> 0x46        // Page
        KeyEvent.KEYCODE_MOVE_HOME -> 0x4a
        KeyEvent.KEYCODE_MOVE_END -> 0x4b
        KeyEvent.KEYCODE_INSERT -> 0x41           // Cmd
        KeyEvent.KEYCODE_F1 -> 0x15; KeyEvent.KEYCODE_F2 -> 0x16; KeyEvent.KEYCODE_F3 -> 0x17
        KeyEvent.KEYCODE_F4 -> 0x18; KeyEvent.KEYCODE_F5 -> 0x19; KeyEvent.KEYCODE_F6 -> 0x1a
        KeyEvent.KEYCODE_F7 -> 0x1c; KeyEvent.KEYCODE_F8 -> 0x1d
        KeyEvent.KEYCODE_F9 -> 0x1e               // Suspd
        KeyEvent.KEYCODE_F10 -> 0x04              // Exit
        KeyEvent.KEYCODE_F11 -> 0x07              // Cancl
        KeyEvent.KEYCODE_F12 -> 0x13              // Opts
        KeyEvent.KEYCODE_MINUS -> 0x2d
        KeyEvent.KEYCODE_EQUALS -> 0x3d
        KeyEvent.KEYCODE_LEFT_BRACKET -> 0x5b
        KeyEvent.KEYCODE_RIGHT_BRACKET -> 0x5d
        KeyEvent.KEYCODE_BACKSLASH -> 0x5c
        KeyEvent.KEYCODE_SEMICOLON -> 0x3b
        KeyEvent.KEYCODE_APOSTROPHE -> 0x27
        KeyEvent.KEYCODE_COMMA -> 0x2c
        KeyEvent.KEYCODE_PERIOD -> 0x2e
        KeyEvent.KEYCODE_SLASH -> 0x2f
        KeyEvent.KEYCODE_GRAVE -> 0x60
        else -> -1
    }

    /** A real keyboard on the phone types on the emulated one (CTOS keys on the spare PC keys). */
    private fun ngenKey(code: Int): Int = when (code) {
        in KeyEvent.KEYCODE_A..KeyEvent.KEYCODE_Z -> 0x61 + (code - KeyEvent.KEYCODE_A)
        in KeyEvent.KEYCODE_0..KeyEvent.KEYCODE_9 -> 0x30 + (code - KeyEvent.KEYCODE_0)
        KeyEvent.KEYCODE_SPACE -> 0x20
        KeyEvent.KEYCODE_ENTER -> 0x0a
        KeyEvent.KEYCODE_NUMPAD_ENTER -> 0x0d
        KeyEvent.KEYCODE_TAB -> 0x09
        KeyEvent.KEYCODE_DEL -> 0x08
        KeyEvent.KEYCODE_FORWARD_DEL -> 0x7f
        KeyEvent.KEYCODE_SHIFT_LEFT -> 0x48
        KeyEvent.KEYCODE_SHIFT_RIGHT -> 0x49
        KeyEvent.KEYCODE_CTRL_LEFT -> 0x4c
        KeyEvent.KEYCODE_CTRL_RIGHT -> 0x4d
        KeyEvent.KEYCODE_ALT_LEFT, KeyEvent.KEYCODE_ALT_RIGHT -> 0x43
        KeyEvent.KEYCODE_CAPS_LOCK -> 0x45
        KeyEvent.KEYCODE_INSERT -> 0x44
        KeyEvent.KEYCODE_ESCAPE -> 0x07
        KeyEvent.KEYCODE_DPAD_UP -> 0x01
        KeyEvent.KEYCODE_DPAD_DOWN -> 0x0b
        KeyEvent.KEYCODE_DPAD_LEFT -> 0x0e
        KeyEvent.KEYCODE_DPAD_RIGHT -> 0x0f
        KeyEvent.KEYCODE_PAGE_UP -> 0x05
        KeyEvent.KEYCODE_PAGE_DOWN -> 0x0c
        KeyEvent.KEYCODE_MOVE_HOME -> 0x02
        KeyEvent.KEYCODE_MOVE_END -> 0x04
        KeyEvent.KEYCODE_F1 -> 0x15; KeyEvent.KEYCODE_F2 -> 0x16; KeyEvent.KEYCODE_F3 -> 0x17
        KeyEvent.KEYCODE_F4 -> 0x18; KeyEvent.KEYCODE_F5 -> 0x19; KeyEvent.KEYCODE_F6 -> 0x1a
        KeyEvent.KEYCODE_F7 -> 0x1c; KeyEvent.KEYCODE_F8 -> 0x1d; KeyEvent.KEYCODE_F9 -> 0x1e
        KeyEvent.KEYCODE_F10 -> 0x1f
        KeyEvent.KEYCODE_F11 -> 0x00          // HELP
        KeyEvent.KEYCODE_F12 -> 0x1b          // GO
        KeyEvent.KEYCODE_MINUS -> 0x2d
        KeyEvent.KEYCODE_EQUALS -> 0x2b
        KeyEvent.KEYCODE_LEFT_BRACKET -> 0x5b
        KeyEvent.KEYCODE_RIGHT_BRACKET -> 0x5d
        KeyEvent.KEYCODE_SEMICOLON -> 0x3b
        KeyEvent.KEYCODE_APOSTROPHE -> 0x27
        KeyEvent.KEYCODE_COMMA -> 0x2c
        KeyEvent.KEYCODE_PERIOD -> 0x2e
        KeyEvent.KEYCODE_SLASH -> 0x2f
        KeyEvent.KEYCODE_GRAVE -> 0x5e
        KeyEvent.KEYCODE_NUMPAD_0 -> 0x4a; KeyEvent.KEYCODE_NUMPAD_1 -> 0x60; KeyEvent.KEYCODE_NUMPAD_2 -> 0x46
        KeyEvent.KEYCODE_NUMPAD_3 -> 0x47; KeyEvent.KEYCODE_NUMPAD_4 -> 0x7b; KeyEvent.KEYCODE_NUMPAD_5 -> 0x7d
        KeyEvent.KEYCODE_NUMPAD_6 -> 0x41; KeyEvent.KEYCODE_NUMPAD_7 -> 0x5c; KeyEvent.KEYCODE_NUMPAD_8 -> 0x7c
        KeyEvent.KEYCODE_NUMPAD_9 -> 0x21; KeyEvent.KEYCODE_NUMPAD_DOT -> 0x4b; KeyEvent.KEYCODE_NUMPAD_SUBTRACT -> 0x42
        else -> -1
    }

    /** A real keyboard on the TM 990/189's (codes: row * 8 + bit, MAME's LINE0-8). */
    private fun boardKey(code: Int, e: KeyEvent): Int {
        val ch = e.getUnicodeChar(0).toChar().uppercaseChar()
        if (ch in 'A'..'Z') {
            val i = ch - 'A'
            return when {
                i == 0 -> 0x1c
                i <= 5 -> 0x20 + (i - 1)          // B-F
                i <= 10 -> 0x28 + (i - 6)         // G-K
                i <= 15 -> 0x30 + (i - 11)        // L-P
                i <= 20 -> 0x38 + (i - 16)        // Q-U
                else -> 0x40 + (i - 21)           // V-Z
            }
        }
        return when (code) {
            KeyEvent.KEYCODE_0 -> 0x0c
            in KeyEvent.KEYCODE_1..KeyEvent.KEYCODE_5 -> 0x10 + (code - KeyEvent.KEYCODE_1)
            in KeyEvent.KEYCODE_6..KeyEvent.KEYCODE_9 -> 0x18 + (code - KeyEvent.KEYCODE_6)
            KeyEvent.KEYCODE_SHIFT_LEFT, KeyEvent.KEYCODE_SHIFT_RIGHT -> 0x00
            KeyEvent.KEYCODE_SPACE -> 0x01
            KeyEvent.KEYCODE_ENTER, KeyEvent.KEYCODE_NUMPAD_ENTER -> 0x02
            KeyEvent.KEYCODE_PERIOD -> 0x03          // $ =
            KeyEvent.KEYCODE_COMMA -> 0x04
            KeyEvent.KEYCODE_LEFT_BRACKET -> 0x08    // + (
            KeyEvent.KEYCODE_RIGHT_BRACKET -> 0x09   // - )
            KeyEvent.KEYCODE_MINUS -> 0x0a           // @ /
            KeyEvent.KEYCODE_EQUALS -> 0x0b          // > %
            KeyEvent.KEYCODE_SYSRQ -> UniversityBoardView.LOAD
            else -> -1
        }
    }

    /** A real keyboard on the BBC family: keys as matrix codes (bbc.h); arrows and gamepad go to the pad. */
    private var bbcExt = 0
    private fun keyPadBits() = bbcExt
    private fun applyBbcPad() {
        setTouch(0, bbcPad or bbcExt)
        bbc?.externalMask = bbcExt
    }
    private fun bbcPadBit(code: Int): Int = when (code) {
        KeyEvent.KEYCODE_DPAD_LEFT -> BbcView.LEFT
        KeyEvent.KEYCODE_DPAD_RIGHT -> BbcView.RIGHT
        KeyEvent.KEYCODE_DPAD_UP -> BbcView.UP
        KeyEvent.KEYCODE_DPAD_DOWN -> BbcView.DOWN
        KeyEvent.KEYCODE_BUTTON_A, KeyEvent.KEYCODE_DPAD_CENTER -> BbcView.RETURN
        KeyEvent.KEYCODE_BUTTON_B -> BbcView.SPACE
        else -> 0
    }
    private fun bbcKey(code: Int): Int = when (code) {
        in KeyEvent.KEYCODE_A..KeyEvent.KEYCODE_Z -> intArrayOf(0x41, 0x64, 0x52, 0x32, 0x22, 0x43, 0x53, 0x54, 0x25,
            0x45, 0x46, 0x56, 0x65, 0x55, 0x36, 0x37, 0x10, 0x33, 0x51, 0x23, 0x35, 0x63, 0x21, 0x42, 0x44, 0x61)[code - KeyEvent.KEYCODE_A]
        in KeyEvent.KEYCODE_0..KeyEvent.KEYCODE_9 -> intArrayOf(0x27, 0x30, 0x31, 0x11, 0x12, 0x13, 0x34, 0x24, 0x15, 0x26)[code - KeyEvent.KEYCODE_0]
        in KeyEvent.KEYCODE_F1..KeyEvent.KEYCODE_F10 -> intArrayOf(0x71, 0x72, 0x73, 0x14, 0x74, 0x75, 0x16, 0x76, 0x77, 0x20)[code - KeyEvent.KEYCODE_F1]
        KeyEvent.KEYCODE_F12, KeyEvent.KEYCODE_BREAK -> BbcView.BREAK
        KeyEvent.KEYCODE_ESCAPE, KeyEvent.KEYCODE_BUTTON_SELECT -> 0x70
        KeyEvent.KEYCODE_ENTER, KeyEvent.KEYCODE_NUMPAD_ENTER, KeyEvent.KEYCODE_BUTTON_START -> 0x49
        KeyEvent.KEYCODE_SPACE -> 0x62
        KeyEvent.KEYCODE_DEL, KeyEvent.KEYCODE_FORWARD_DEL -> 0x59
        KeyEvent.KEYCODE_TAB -> 0x60
        KeyEvent.KEYCODE_SHIFT_LEFT, KeyEvent.KEYCODE_SHIFT_RIGHT -> BbcView.SHIFT
        KeyEvent.KEYCODE_CTRL_LEFT, KeyEvent.KEYCODE_CTRL_RIGHT -> BbcView.CTRL
        KeyEvent.KEYCODE_CAPS_LOCK -> 0x40
        KeyEvent.KEYCODE_MOVE_END -> 0x69          // COPY
        KeyEvent.KEYCODE_MINUS -> 0x17
        KeyEvent.KEYCODE_EQUALS -> 0x18            // ^ ~
        KeyEvent.KEYCODE_LEFT_BRACKET -> 0x38
        KeyEvent.KEYCODE_RIGHT_BRACKET -> 0x58
        KeyEvent.KEYCODE_SEMICOLON -> 0x57
        KeyEvent.KEYCODE_APOSTROPHE -> 0x48        // : *
        KeyEvent.KEYCODE_COMMA -> 0x66
        KeyEvent.KEYCODE_PERIOD -> 0x67
        KeyEvent.KEYCODE_SLASH -> 0x68
        KeyEvent.KEYCODE_BACKSLASH -> 0x78
        KeyEvent.KEYCODE_GRAVE -> 0x28             // _ £
        KeyEvent.KEYCODE_AT -> 0x47
        else -> -1
    }

    /** A real keyboard / gamepad on the Atari: keys as POKEY codes, arrows and pad steer the joystick. */
    private fun atariKey(code: Int): Int = when (code) {
        KeyEvent.KEYCODE_A -> 0x3f; KeyEvent.KEYCODE_B -> 0x15; KeyEvent.KEYCODE_C -> 0x12; KeyEvent.KEYCODE_D -> 0x3a
        KeyEvent.KEYCODE_E -> 0x2a; KeyEvent.KEYCODE_F -> 0x38; KeyEvent.KEYCODE_G -> 0x3d; KeyEvent.KEYCODE_H -> 0x39
        KeyEvent.KEYCODE_I -> 0x0d; KeyEvent.KEYCODE_J -> 0x01; KeyEvent.KEYCODE_K -> 0x05; KeyEvent.KEYCODE_L -> 0x00
        KeyEvent.KEYCODE_M -> 0x25; KeyEvent.KEYCODE_N -> 0x23; KeyEvent.KEYCODE_O -> 0x08; KeyEvent.KEYCODE_P -> 0x0a
        KeyEvent.KEYCODE_Q -> 0x2f; KeyEvent.KEYCODE_R -> 0x28; KeyEvent.KEYCODE_S -> 0x3e; KeyEvent.KEYCODE_T -> 0x2d
        KeyEvent.KEYCODE_U -> 0x0b; KeyEvent.KEYCODE_V -> 0x10; KeyEvent.KEYCODE_W -> 0x2e; KeyEvent.KEYCODE_X -> 0x16
        KeyEvent.KEYCODE_Y -> 0x2b; KeyEvent.KEYCODE_Z -> 0x17
        KeyEvent.KEYCODE_1 -> 0x1f; KeyEvent.KEYCODE_2 -> 0x1e; KeyEvent.KEYCODE_3 -> 0x1a; KeyEvent.KEYCODE_4 -> 0x18
        KeyEvent.KEYCODE_5 -> 0x1d; KeyEvent.KEYCODE_6 -> 0x1b; KeyEvent.KEYCODE_7 -> 0x33; KeyEvent.KEYCODE_8 -> 0x35
        KeyEvent.KEYCODE_9 -> 0x30; KeyEvent.KEYCODE_0 -> 0x32
        KeyEvent.KEYCODE_SPACE -> 0x21
        KeyEvent.KEYCODE_ENTER, KeyEvent.KEYCODE_NUMPAD_ENTER -> 0x0c
        KeyEvent.KEYCODE_DEL -> 0x34
        KeyEvent.KEYCODE_ESCAPE -> 0x1c
        KeyEvent.KEYCODE_TAB -> 0x2c
        KeyEvent.KEYCODE_CAPS_LOCK -> 0x3c
        KeyEvent.KEYCODE_MINUS -> 0x0e
        KeyEvent.KEYCODE_EQUALS -> 0x0f
        KeyEvent.KEYCODE_SEMICOLON -> 0x02
        KeyEvent.KEYCODE_APOSTROPHE -> 0x06          // +
        KeyEvent.KEYCODE_BACKSLASH -> 0x07           // *
        KeyEvent.KEYCODE_LEFT_BRACKET -> 0x36        // <
        KeyEvent.KEYCODE_RIGHT_BRACKET -> 0x37       // >
        KeyEvent.KEYCODE_COMMA -> 0x20
        KeyEvent.KEYCODE_PERIOD -> 0x22
        KeyEvent.KEYCODE_SLASH -> 0x26
        KeyEvent.KEYCODE_GRAVE -> 0x27               // inverse
        KeyEvent.KEYCODE_SHIFT_LEFT, KeyEvent.KEYCODE_SHIFT_RIGHT -> AtariXlView.SHIFT
        KeyEvent.KEYCODE_CTRL_LEFT, KeyEvent.KEYCODE_CTRL_RIGHT -> AtariXlView.CONTROL
        KeyEvent.KEYCODE_F1 -> 0x03; KeyEvent.KEYCODE_F2 -> 0x04; KeyEvent.KEYCODE_F3 -> 0x13; KeyEvent.KEYCODE_F4 -> 0x14
        KeyEvent.KEYCODE_F5, KeyEvent.KEYCODE_BUTTON_START -> AtariXlView.START
        KeyEvent.KEYCODE_F6, KeyEvent.KEYCODE_BUTTON_SELECT -> AtariXlView.SELECT
        KeyEvent.KEYCODE_F7, KeyEvent.KEYCODE_BUTTON_Y -> AtariXlView.OPTION
        KeyEvent.KEYCODE_F8 -> AtariXlView.HELP
        KeyEvent.KEYCODE_F9, KeyEvent.KEYCODE_BREAK -> AtariXlView.BREAK
        KeyEvent.KEYCODE_F10 -> AtariXlView.RESET
        else -> -1
    }

    private fun atariStickBit(code: Int): Int = when (code) {
        KeyEvent.KEYCODE_DPAD_UP -> AtariXlView.UP
        KeyEvent.KEYCODE_DPAD_DOWN -> AtariXlView.DOWN
        KeyEvent.KEYCODE_DPAD_LEFT -> AtariXlView.LEFT
        KeyEvent.KEYCODE_DPAD_RIGHT -> AtariXlView.RIGHT
        KeyEvent.KEYCODE_BUTTON_A, KeyEvent.KEYCODE_BUTTON_B, KeyEvent.KEYCODE_BUTTON_X,
        KeyEvent.KEYCODE_ALT_LEFT, KeyEvent.KEYCODE_ALT_RIGHT, KeyEvent.KEYCODE_DPAD_CENTER -> AtariXlView.FIRE
        else -> 0
    }

    private fun setAtariStick(bits: Int) {
        atariStick = bits
        setTouch(3, bits)
        atari?.externalMask = bits
    }

    /** A real keyboard on the Acorn: Android key -> PS/2 set-2 code (0x90+ = E0 keys) */
    private fun acornKey(code: Int): Int = when (code) {
        KeyEvent.KEYCODE_ESCAPE -> 0x76
        KeyEvent.KEYCODE_F1 -> 0x05; KeyEvent.KEYCODE_F2 -> 0x06; KeyEvent.KEYCODE_F3 -> 0x04; KeyEvent.KEYCODE_F4 -> 0x0c
        KeyEvent.KEYCODE_F5 -> 0x03; KeyEvent.KEYCODE_F6 -> 0x0b; KeyEvent.KEYCODE_F7 -> 0x83; KeyEvent.KEYCODE_F8 -> 0x0a
        KeyEvent.KEYCODE_F9 -> 0x01; KeyEvent.KEYCODE_F10 -> 0x09; KeyEvent.KEYCODE_F11 -> 0x78; KeyEvent.KEYCODE_F12 -> 0x07
        KeyEvent.KEYCODE_GRAVE -> 0x0e
        KeyEvent.KEYCODE_1 -> 0x16; KeyEvent.KEYCODE_2 -> 0x1e; KeyEvent.KEYCODE_3 -> 0x26; KeyEvent.KEYCODE_4 -> 0x25
        KeyEvent.KEYCODE_5 -> 0x2e; KeyEvent.KEYCODE_6 -> 0x36; KeyEvent.KEYCODE_7 -> 0x3d; KeyEvent.KEYCODE_8 -> 0x3e
        KeyEvent.KEYCODE_9 -> 0x46; KeyEvent.KEYCODE_0 -> 0x45
        KeyEvent.KEYCODE_MINUS -> 0x4e; KeyEvent.KEYCODE_EQUALS -> 0x55; KeyEvent.KEYCODE_DEL -> 0x66
        KeyEvent.KEYCODE_TAB -> 0x0d
        KeyEvent.KEYCODE_Q -> 0x15; KeyEvent.KEYCODE_W -> 0x1d; KeyEvent.KEYCODE_E -> 0x24; KeyEvent.KEYCODE_R -> 0x2d
        KeyEvent.KEYCODE_T -> 0x2c; KeyEvent.KEYCODE_Y -> 0x35; KeyEvent.KEYCODE_U -> 0x3c; KeyEvent.KEYCODE_I -> 0x43
        KeyEvent.KEYCODE_O -> 0x44; KeyEvent.KEYCODE_P -> 0x4d
        KeyEvent.KEYCODE_LEFT_BRACKET -> 0x54; KeyEvent.KEYCODE_RIGHT_BRACKET -> 0x5b
        KeyEvent.KEYCODE_ENTER -> 0x5a; KeyEvent.KEYCODE_NUMPAD_ENTER -> 0x9d
        KeyEvent.KEYCODE_CAPS_LOCK -> 0x58
        KeyEvent.KEYCODE_A -> 0x1c; KeyEvent.KEYCODE_S -> 0x1b; KeyEvent.KEYCODE_D -> 0x23; KeyEvent.KEYCODE_F -> 0x2b
        KeyEvent.KEYCODE_G -> 0x34; KeyEvent.KEYCODE_H -> 0x33; KeyEvent.KEYCODE_J -> 0x3b; KeyEvent.KEYCODE_K -> 0x42
        KeyEvent.KEYCODE_L -> 0x4b
        KeyEvent.KEYCODE_SEMICOLON -> 0x4c; KeyEvent.KEYCODE_APOSTROPHE -> 0x52; KeyEvent.KEYCODE_POUND -> 0x5d
        KeyEvent.KEYCODE_SHIFT_LEFT -> 0x12; KeyEvent.KEYCODE_SHIFT_RIGHT -> 0x59
        KeyEvent.KEYCODE_BACKSLASH -> 0x61
        KeyEvent.KEYCODE_Z -> 0x1a; KeyEvent.KEYCODE_X -> 0x22; KeyEvent.KEYCODE_C -> 0x21; KeyEvent.KEYCODE_V -> 0x2a
        KeyEvent.KEYCODE_B -> 0x32; KeyEvent.KEYCODE_N -> 0x31; KeyEvent.KEYCODE_M -> 0x3a
        KeyEvent.KEYCODE_COMMA -> 0x41; KeyEvent.KEYCODE_PERIOD -> 0x49; KeyEvent.KEYCODE_SLASH -> 0x4a
        KeyEvent.KEYCODE_CTRL_LEFT -> 0x14; KeyEvent.KEYCODE_CTRL_RIGHT -> 0x91
        KeyEvent.KEYCODE_ALT_LEFT -> 0x11; KeyEvent.KEYCODE_ALT_RIGHT -> 0x90
        KeyEvent.KEYCODE_SPACE -> 0x29
        KeyEvent.KEYCODE_INSERT -> 0x92; KeyEvent.KEYCODE_MOVE_HOME -> 0x93; KeyEvent.KEYCODE_PAGE_UP -> 0x94
        KeyEvent.KEYCODE_FORWARD_DEL -> 0x95; KeyEvent.KEYCODE_MOVE_END -> 0x96; KeyEvent.KEYCODE_PAGE_DOWN -> 0x97
        KeyEvent.KEYCODE_DPAD_UP -> 0x98; KeyEvent.KEYCODE_DPAD_LEFT -> 0x99
        KeyEvent.KEYCODE_DPAD_DOWN -> 0x9a; KeyEvent.KEYCODE_DPAD_RIGHT -> 0x9b
        else -> -1
    }

    private fun c64PlayerOf(code: Int, event: KeyEvent) = if (C64Bits.padBit(code) == 0) 0 else c64Player(event.deviceId)

    /** a gamepad's buttons are the FM TOWNS pad; a keyboard's arrow keys stay keys */
    private fun townsPadBit(code: Int, event: KeyEvent): Int {
        val arrows = code in KeyEvent.KEYCODE_DPAD_UP..KeyEvent.KEYCODE_DPAD_RIGHT
        if (arrows && event.device?.keyboardType == android.view.InputDevice.KEYBOARD_TYPE_ALPHABETIC) return 0
        return TownsBits.padBit(code, towns?.sixButtons == true)
    }

    private var msxPad2 = 0
    override fun onKeyDown(keyCode: Int, event: KeyEvent): Boolean {
        // a gamepad's right trigger fast-forwards while held
        if (keyCode == KeyEvent.KEYCODE_BUTTON_R2) { ffHeld = true; runOnUiThread { updateFfButton() }; return true }
        if (cstart != null) {
            val k = ClickStartView.physicalCode(keyCode)
            if (k >= 0) { if (event.repeatCount == 0) keyQueue.add(k or 0x100); return true }
        }
        baffler?.let { v ->
            val k = v.physicalCode(keyCode, event)
            if (k < 0) return super.onKeyDown(keyCode, event)
            if (event.repeatCount == 0) keyQueue.add(k or 0x100)
            return true
        }
        bmaster?.let { v ->
            val k = v.physicalCode(keyCode, event)
            if (k < 0) return super.onKeyDown(keyCode, event)
            if (event.repeatCount == 0) keyQueue.add(k or 0x100)
            return true
        }
        msx?.let { v ->
            val k = v.physicalCode(keyCode, event)
            if (k < 0) return super.onKeyDown(keyCode, event)
            if (event.repeatCount == 0) keyQueue.add(k or 0x100)
            return true
        }
        retro?.let { v ->
            val k = v.boardKey(keyCode); if (k >= 0) { if (event.repeatCount == 0) keyQueue.add(k or 0x100); return true }
            val q = v.keypadKey(keyCode); if (q >= 0) { if (event.repeatCount == 0) keyQueue.add((if (v.kind == 3) q + 12 else q) or 0x100); return true }
            val b = v.keyBit(keyCode)
            if (b != 0) { val b2 = if (b > 0xff) b else b shl c64Player(event.deviceId); keyInputs = keyInputs or b2; v.externalMask = keyInputs or stickMask; return true }
        }
        kit?.let { v -> val b = v.keyBit(keyCode); if (b != 0) { keyInputs = keyInputs or b; return true } }
        if (cdi != null) {
            val b = CdiView.keyBit(keyCode)
            if (b != 0) { keyInputs = keyInputs or b; cdi?.externalMask = keyInputs; return true }
        }
        digi?.let { v -> val b = DigiblastView.keyBit(keyCode); if (b != 0) { keyInputs = keyInputs or b; v.externalMask = keyInputs or stickMask; return true } }
        pocketLcd?.let { v -> val b = v.keyBit(keyCode); if (b != 0) { keyInputs = keyInputs or b; v.externalMask = keyInputs or stickMask; return true } }
        heldCart?.let { v -> val b = v.keyBit(keyCode); if (b != 0) { keyInputs = keyInputs or b; v.externalMask = keyInputs or stickMask; return true } }
        if (cd32 != null) {
            val b = Cd32View.keyBit(keyCode)
            if (b != 0) { keyInputs = keyInputs or (b shl c64Player(event.deviceId) * 2); cd32?.externalMask = (keyInputs or stickMask) and 0xffff; return true }
        }
        if (classic != null) {
            val b = ClassicConsoleView.keyBit(machine.skin == Skin.GENESIS, keyCode, machine.skin == Skin.MASTER_SYSTEM)
            if (b != 0) { keyInputs = keyInputs or (b shl c64Player(event.deviceId) * 2); classic?.externalMask = (keyInputs or stickMask) and 0xffff; return true }
        }
        msx2?.let { v ->
            val p = if (keyCode in KeyEvent.KEYCODE_DPAD_UP..KeyEvent.KEYCODE_DPAD_RIGHT && event.device?.keyboardType == android.view.InputDevice.KEYBOARD_TYPE_ALPHABETIC) -1 else AcornElectronView.padPart(keyCode)
            if (p >= 0) { if (c64Player(event.deviceId) != 0) { msxPad2 = msxPad2 or (1 shl p); setTouch(2, msxPad2 shl 16) } else { keyInputs = keyInputs or (1 shl p); v.externalMask = keyInputs or stickMask }; return true }
            val k = v.physicalCode(keyCode, event)
            if (k < 0) return super.onKeyDown(keyCode, event)
            if (event.repeatCount == 0) keyQueue.add(k or 0x100)
            return true
        }
        elk?.let { v ->
            // the arrow keys of a keyboard are the Electron's own; a gamepad's are the pad
            val p = if (keyCode in KeyEvent.KEYCODE_DPAD_UP..KeyEvent.KEYCODE_DPAD_RIGHT && event.device?.keyboardType == android.view.InputDevice.KEYBOARD_TYPE_ALPHABETIC) -1 else AcornElectronView.padPart(keyCode)
            if (p >= 0) { keyInputs = keyInputs or (1 shl p); v.externalMask = keyInputs or stickMask; return true }
            val k = v.physicalCode(keyCode, event)
            if (k < 0) return super.onKeyDown(keyCode, event)
            if (event.repeatCount == 0) keyQueue.add(k or 0x100)
            return true
        }
        calculator?.let { v ->
            val k = v.physicalCode(keyCode)
            if (k < 0) return super.onKeyDown(keyCode, event)
            if (event.repeatCount == 0) keyQueue.add(k or 0x100)
            return true
        }
        home?.let { v ->
            // the arrow keys of a keyboard are the computer's own; a gamepad's are the pad
            val p = if (keyCode in KeyEvent.KEYCODE_DPAD_UP..KeyEvent.KEYCODE_DPAD_RIGHT && event.device?.keyboardType == android.view.InputDevice.KEYBOARD_TYPE_ALPHABETIC) -1 else if (!v.look.hasPad) -1 else AcornElectronView.padPart(keyCode)
            if (p >= 0 && v.look.hasJoy && c64Player(event.deviceId) != 0) { msxPad2 = msxPad2 or (1 shl p); setTouch(2, v.look.joyBits(msxPad2) shl v.look.joy2); return true }
            if (p >= 0) { keyInputs = keyInputs or (1 shl p); v.externalMask = keyInputs or stickMask; return true }
            val k = v.physicalCode(keyCode, event)
            if (k < 0) return super.onKeyDown(keyCode, event)
            if (event.repeatCount == 0) keyQueue.add(k or 0x100)
            return true
        }
        electron?.let { v ->
            val k = v.physicalCode(keyCode, event)
            if (k < 0) return super.onKeyDown(keyCode, event)
            if (event.repeatCount == 0) keyQueue.add(k or 0x100)
            return true
        }
        if (acorn != null) {
            val k = acornKey(keyCode)
            if (k < 0) return super.onKeyDown(keyCode, event)
            if (event.repeatCount == 0) keyQueue.add(k or 0x100)
            return true
        }
        if (altair != null) {
            val seq = altairKey(keyCode, event)
            if (seq.isEmpty()) return super.onKeyDown(keyCode, event)
            for (ch in seq) keyQueue.add(ch or 0x100)
            return true
        }
        if (aim != null) {
            val k = aimKey(keyCode)
            if (k < 0) return super.onKeyDown(keyCode, event)
            if (event.repeatCount == 0) keyQueue.add(k or 0x100)
            return true
        }
        if (adam != null) {
            val k = adamKey(keyCode)
            if (k < 0) return super.onKeyDown(keyCode, event)
            if (event.repeatCount == 0) keyQueue.add(k or 0x100)
            return true
        }
        if (palm != null && event.device?.keyboardType == android.view.InputDevice.KEYBOARD_TYPE_ALPHABETIC && !event.isFromSource(android.view.InputDevice.SOURCE_GAMEPAD)) {
            val k = when (keyCode) { KeyEvent.KEYCODE_ENTER -> 10; KeyEvent.KEYCODE_DEL -> 8; KeyEvent.KEYCODE_TAB -> 9; else -> event.unicodeChar }
            if (k in 1..255) { keyQueue.add(k or 0x100); return true }
        }
        cpmPc?.let { v ->
            val k = CpmView.code(keyCode, event)
            if (k < 0) return super.onKeyDown(keyCode, event)
            keyQueue.add(v.sends(k) or 0x100)
            return true
        }
        c64?.let { v ->
            // arrow keys of a keyboard are the C64's cursor keys; a gamepad's are the joystick
            val typed = keyCode in KeyEvent.KEYCODE_DPAD_UP..KeyEvent.KEYCODE_DPAD_RIGHT && event.device?.keyboardType == android.view.InputDevice.KEYBOARD_TYPE_ALPHABETIC
            val p = if (typed) 0 else C64Bits.padBit(keyCode) shl c64PlayerOf(keyCode, event)
            if (p != 0) { keyInputs = keyInputs or p; v.externalMask = (keyInputs or stickMask) and 0xff; return true }
            val k = C64Bits.padKey(keyCode).let { if (it >= 0) intArrayOf(it) else v.codes(keyCode) }
            if (k.isEmpty()) return super.onKeyDown(keyCode, event)
            if (event.repeatCount == 0) for (c in k) keyQueue.add(c or 0x100)
            return true
        }
        towns?.let { v ->
            val p = townsPadBit(keyCode, event)
            if (p != 0) { keyInputs = keyInputs or p; v.externalMask = keyInputs or stickMask; return true }
            val k = TownsView.physicalCode(keyCode)
            if (k < 0) return super.onKeyDown(keyCode, event)
            if (event.repeatCount == 0) keyQueue.add(k or 0x100)
            return true
        }
        if (plato != null) {
            val k = PlatoView.code(keyCode, event)
            if (k < 0) return super.onKeyDown(keyCode, event)
            keyQueue.add(k or 0x100)
            return true
        }
        if (beos != null) {
            // the shoulder keys are the mouse's buttons
            val mb = when (keyCode) { KeyEvent.KEYCODE_BUTTON_L1, KeyEvent.KEYCODE_BUTTON_L2 -> BeosView.RIGHT; KeyEvent.KEYCODE_BUTTON_R1, KeyEvent.KEYCODE_BUTTON_R2 -> BeosView.LEFT; else -> 0 }
            if (mb != 0) { keyInputs = keyInputs or mb; return true }
            val k = BeosView.physicalCode(keyCode)
            if (k < 0) return super.onKeyDown(keyCode, event)
            if (event.repeatCount == 0) keyQueue.add(k or 0x100)
            return true
        }
        if (pc98 != null) {
            val k = Pc98View.physicalCode(keyCode)
            if (k < 0) return super.onKeyDown(keyCode, event)
            if (event.repeatCount == 0) keyQueue.add(k or 0x100)
            return true
        }
        if (apple2 != null) {
            val p = apple2PadBit(keyCode)
            if (p != 0) { apple2Ext = apple2Ext or p; applyApple2Pad(); return true }
            val k = apple2Char(keyCode, event)
            if (k < 0) return super.onKeyDown(keyCode, event)
            if (event.repeatCount == 0 || k < 0x80) keyQueue.add(k or 0x100)
            return true
        }
        if (bbc != null) {
            val p = bbcPadBit(keyCode)
            if (p != 0) { bbcExt = bbcExt or p; applyBbcPad(); return true }
            val k = bbcKey(keyCode)
            if (k < 0) return super.onKeyDown(keyCode, event)
            if (event.repeatCount == 0) keyQueue.add(k or 0x100)
            return true
        }
        if (atari != null) {
            val s = atariStickBit(keyCode)
            if (s != 0) { setAtariStick(atariStick or s); return true }
            val k = atariKey(keyCode)
            if (k < 0) return super.onKeyDown(keyCode, event)
            if (event.repeatCount == 0) keyQueue.add(k or 0x100)
            return true
        }
        if (uboard != null) {
            val k = boardKey(keyCode, event)
            if (k < 0) return super.onKeyDown(keyCode, event)
            if (event.repeatCount == 0) keyQueue.add(k or 0x100)
            return true
        }
        if (workstation != null) {
            val k = deskKey(keyCode)
            if (k < 0) return super.onKeyDown(keyCode, event)
            if (event.repeatCount == 0) keyQueue.add(k or 0x100)
            return true
        }
        if ((machine.skin == Skin.APVS_1292 || machine.skin == Skin.ARCADIA) && dpadBit(keyCode) != 0) { dpad = dpad or dpadBit(keyCode); applyDpad(); return true }
        val b = keyBit(keyCode)
        if (b == 0) return super.onKeyDown(keyCode, event)
        if (machine.skin == Skin.APVS_1292 && event.repeatCount == 0 && (b and (ApvsBits.START or ApvsBits.SELECT)) != 0)
            Native.tapInputs(handle, b)
        if (b == CARD_SLOT && hasCards) { if (event.repeatCount == 0) pickCard(); return true }
        // a key sheet sends the number of one key at a time
        keyInputs = if (sheetKeys && b and CODE_BITS != 0) keyInputs and CODE_BITS.inv() or b else keyInputs or b
        mat?.externalMask = keyInputs
        pet?.externalMask = keyInputs
        phone?.externalMask = keyInputs or stickMask
        arcade?.externalMask = keyInputs or stickMask
        bfCab?.externalMask = keyInputs or stickMask
        handheld?.externalMask = keyInputs or stickMask
        karaoke?.externalMask = keyInputs or stickMask
        joypad?.externalMask = keyInputs or stickMask
        ablPad?.externalMask = keyInputs or stickMask
        letsTv?.externalMask = keyInputs
        flightStick?.externalMask = keyInputs or stickMask
        keychain?.externalMask = keyInputs
        hh?.externalMask = keyInputs or stickMask
        padTv?.externalMask = keyInputs or stickMask
        wide?.externalMask = keyInputs or stickMask
        gear?.externalMask = keyInputs or stickMask
        gameBoy?.externalMask = keyInputs or stickMask
        ardu?.externalMask = keyInputs or stickMask
        palm?.externalMask = keyInputs or stickMask
        miniFc?.externalMask = keyInputs or stickMask
        bit90?.externalMask = keyInputs or stickMask
        beijue?.externalMask = keyInputs or stickMask
        genius?.externalMask = keyInputs or stickMask
        giz?.externalMask = keyInputs or stickMask
        ds?.externalMask = keyInputs or stickMask; ds2?.externalMask = keyInputs or stickMask
        cmp?.externalMask = keyInputs or stickMask
        tvGlobe?.externalMask = keyInputs or stickMask
        camToy?.externalMask = keyInputs or stickMask
        zod?.externalMask = keyInputs or stickMask
        hsPad?.externalMask = keyInputs or stickMask
        pdPad?.externalMask = keyInputs or stickMask
        lpPad?.externalMask = keyInputs or stickMask
        cgPad?.externalMask = keyInputs or stickMask
        vsPad?.externalMask = keyInputs or stickMask
        gwRemote?.externalMask = keyInputs or stickMask
        backgammon?.externalMask = keyInputs
        pads.forEach { it?.externalMask = keyInputs }
        apfPads.forEach { it?.externalMask = keyInputs }
        arcadiaPads.forEach { it?.externalMask = keyInputs }
        coleco?.externalMask = keyInputs or stickMask
        astroPad?.externalMask = keyInputs
        astroConsole?.externalMask = keyInputs
        a3dPad?.externalMask = keyInputs
        bridge?.externalMask = keyInputs
        beena?.externalMask = keyInputs
        mini?.externalMask = keyInputs
        return true
    }

    override fun onKeyUp(keyCode: Int, event: KeyEvent): Boolean {
        if (keyCode == KeyEvent.KEYCODE_BUTTON_R2) { ffHeld = false; runOnUiThread { updateFfButton() }; return true }
        if (cstart != null) {
            val k = ClickStartView.physicalCode(keyCode)
            if (k >= 0) { keyQueue.add(k); return true }
        }
        baffler?.let { v ->
            val k = v.physicalCode(keyCode, event)
            if (k < 0) return super.onKeyUp(keyCode, event)
            keyQueue.add(k)
            return true
        }
        bmaster?.let { v ->
            val k = v.physicalCode(keyCode, event)
            if (k < 0) return super.onKeyUp(keyCode, event)
            keyQueue.add(k)
            return true
        }
        msx?.let { v ->
            val k = v.physicalCode(keyCode, event)
            if (k < 0) return super.onKeyUp(keyCode, event)
            keyQueue.add(k)
            return true
        }
        retro?.let { v ->
            val k = v.boardKey(keyCode); if (k >= 0) { keyQueue.add(k); return true }
            val q = v.keypadKey(keyCode); if (q >= 0) { keyQueue.add(if (v.kind == 3) q + 12 else q); return true }
            val b = v.keyBit(keyCode)
            if (b != 0) { val b2 = if (b > 0xff) b else b shl c64Player(event.deviceId); keyInputs = keyInputs and b2.inv(); v.externalMask = keyInputs or stickMask; return true }
        }
        kit?.let { v -> val b = v.keyBit(keyCode); if (b != 0) { keyInputs = keyInputs and b.inv(); return true } }
        if (cdi != null) {
            val b = CdiView.keyBit(keyCode)
            if (b != 0) { keyInputs = keyInputs and b.inv(); cdi?.externalMask = keyInputs; return true }
        }
        digi?.let { v -> val b = DigiblastView.keyBit(keyCode); if (b != 0) { keyInputs = keyInputs and b.inv(); v.externalMask = keyInputs or stickMask; return true } }
        pocketLcd?.let { v -> val b = v.keyBit(keyCode); if (b != 0) { keyInputs = keyInputs and b.inv(); v.externalMask = keyInputs or stickMask; return true } }
        heldCart?.let { v -> val b = v.keyBit(keyCode); if (b != 0) { keyInputs = keyInputs and b.inv(); v.externalMask = keyInputs or stickMask; return true } }
        if (cd32 != null) {
            val b = Cd32View.keyBit(keyCode)
            if (b != 0) { keyInputs = keyInputs and (b shl c64Player(event.deviceId) * 2).inv(); cd32?.externalMask = (keyInputs or stickMask) and 0xffff; return true }
        }
        if (classic != null) {
            val b = ClassicConsoleView.keyBit(machine.skin == Skin.GENESIS, keyCode, machine.skin == Skin.MASTER_SYSTEM)
            if (b != 0) { keyInputs = keyInputs and (b shl c64Player(event.deviceId) * 2).inv(); classic?.externalMask = (keyInputs or stickMask) and 0xffff; return true }
        }
        msx2?.let { v ->
            val p = if (keyCode in KeyEvent.KEYCODE_DPAD_UP..KeyEvent.KEYCODE_DPAD_RIGHT && event.device?.keyboardType == android.view.InputDevice.KEYBOARD_TYPE_ALPHABETIC) -1 else AcornElectronView.padPart(keyCode)
            if (p >= 0) { if (c64Player(event.deviceId) != 0) { msxPad2 = msxPad2 and (1 shl p).inv(); setTouch(2, msxPad2 shl 16) } else { keyInputs = keyInputs and (1 shl p).inv(); v.externalMask = keyInputs or stickMask }; return true }
            val k = v.physicalCode(keyCode, event)
            if (k < 0) return super.onKeyUp(keyCode, event)
            keyQueue.add(k)
            return true
        }
        elk?.let { v ->
            val p = if (keyCode in KeyEvent.KEYCODE_DPAD_UP..KeyEvent.KEYCODE_DPAD_RIGHT && event.device?.keyboardType == android.view.InputDevice.KEYBOARD_TYPE_ALPHABETIC) -1 else AcornElectronView.padPart(keyCode)
            if (p >= 0) { keyInputs = keyInputs and (1 shl p).inv(); v.externalMask = keyInputs or stickMask; return true }
            val k = v.physicalCode(keyCode, event)
            if (k < 0) return super.onKeyUp(keyCode, event)
            keyQueue.add(k)
            return true
        }
        calculator?.let { v ->
            val k = v.physicalCode(keyCode)
            if (k < 0) return super.onKeyUp(keyCode, event)
            keyQueue.add(k)
            return true
        }
        home?.let { v ->
            val p = if (keyCode in KeyEvent.KEYCODE_DPAD_UP..KeyEvent.KEYCODE_DPAD_RIGHT && event.device?.keyboardType == android.view.InputDevice.KEYBOARD_TYPE_ALPHABETIC) -1 else if (!v.look.hasPad) -1 else AcornElectronView.padPart(keyCode)
            if (p >= 0 && v.look.hasJoy && c64Player(event.deviceId) != 0) { msxPad2 = msxPad2 and (1 shl p).inv(); setTouch(2, v.look.joyBits(msxPad2) shl v.look.joy2); return true }
            if (p >= 0) { keyInputs = keyInputs and (1 shl p).inv(); v.externalMask = keyInputs or stickMask; return true }
            val k = v.physicalCode(keyCode, event)
            if (k < 0) return super.onKeyUp(keyCode, event)
            keyQueue.add(k)
            return true
        }
        electron?.let { v ->
            val k = v.physicalCode(keyCode, event)
            if (k < 0) return super.onKeyUp(keyCode, event)
            keyQueue.add(k)
            return true
        }
        if (acorn != null) {
            val k = acornKey(keyCode)
            if (k < 0) return super.onKeyUp(keyCode, event)
            keyQueue.add(k)
            return true
        }
        if (altair != null) {
            return if (altairKey(keyCode, event).isEmpty()) super.onKeyUp(keyCode, event) else true
        }
        if (aim != null) {
            val k = aimKey(keyCode)
            if (k < 0) return super.onKeyUp(keyCode, event)
            keyQueue.add(k)
            return true
        }
        if (adam != null) {
            val k = adamKey(keyCode)
            if (k < 0) return super.onKeyUp(keyCode, event)
            keyQueue.add(k)
            return true
        }
        if (cpmPc != null && CpmView.code(keyCode, event) >= 0) return true
        c64?.let { v ->
            // arrow keys of a keyboard are the C64's cursor keys; a gamepad's are the joystick
            val typed = keyCode in KeyEvent.KEYCODE_DPAD_UP..KeyEvent.KEYCODE_DPAD_RIGHT && event.device?.keyboardType == android.view.InputDevice.KEYBOARD_TYPE_ALPHABETIC
            val p = if (typed) 0 else C64Bits.padBit(keyCode) shl c64PlayerOf(keyCode, event)
            if (p != 0) { keyInputs = keyInputs and p.inv(); v.externalMask = (keyInputs or stickMask) and 0xff; return true }
            val k = C64Bits.padKey(keyCode).let { if (it >= 0) intArrayOf(it) else v.codes(keyCode) }
            if (k.isEmpty()) return super.onKeyUp(keyCode, event)
            for (c in k.reversed()) keyQueue.add(c)
            return true
        }
        towns?.let { v ->
            val p = townsPadBit(keyCode, event)
            if (p != 0) { keyInputs = keyInputs and p.inv(); v.externalMask = keyInputs or stickMask; return true }
            val k = TownsView.physicalCode(keyCode)
            if (k < 0) return super.onKeyUp(keyCode, event)
            keyQueue.add(k)
            return true
        }
        if (plato != null) return if (PlatoView.code(keyCode, event) < 0) super.onKeyUp(keyCode, event) else true
        if (beos != null) {
            val mb = when (keyCode) { KeyEvent.KEYCODE_BUTTON_L1, KeyEvent.KEYCODE_BUTTON_L2 -> BeosView.RIGHT; KeyEvent.KEYCODE_BUTTON_R1, KeyEvent.KEYCODE_BUTTON_R2 -> BeosView.LEFT; else -> 0 }
            if (mb != 0) { keyInputs = keyInputs and mb.inv(); return true }
            val k = BeosView.physicalCode(keyCode)
            if (k < 0) return super.onKeyUp(keyCode, event)
            keyQueue.add(k)
            return true
        }
        if (pc98 != null) {
            val k = Pc98View.physicalCode(keyCode)
            if (k < 0) return super.onKeyUp(keyCode, event)
            keyQueue.add(k)
            return true
        }
        if (apple2 != null) {
            val p = apple2PadBit(keyCode)
            if (p != 0) { apple2Ext = apple2Ext and p.inv(); applyApple2Pad(); return true }
            val k = apple2Char(keyCode, event)
            if (k < 0) return super.onKeyUp(keyCode, event)
            keyQueue.add(k)
            return true
        }
        if (bbc != null) {
            val p = bbcPadBit(keyCode)
            if (p != 0) { bbcExt = bbcExt and p.inv(); applyBbcPad(); return true }
            val k = bbcKey(keyCode)
            if (k < 0) return super.onKeyUp(keyCode, event)
            keyQueue.add(k)
            return true
        }
        if (atari != null) {
            val s = atariStickBit(keyCode)
            if (s != 0) { setAtariStick(atariStick and s.inv()); return true }
            val k = atariKey(keyCode)
            if (k < 0) return super.onKeyUp(keyCode, event)
            keyQueue.add(k)
            return true
        }
        if (uboard != null) {
            val k = boardKey(keyCode, event)
            if (k < 0) return super.onKeyUp(keyCode, event)
            keyQueue.add(k)
            return true
        }
        if (workstation != null) {
            val k = deskKey(keyCode)
            if (k < 0) return super.onKeyUp(keyCode, event)
            keyQueue.add(k)
            return true
        }
        if ((machine.skin == Skin.APVS_1292 || machine.skin == Skin.ARCADIA) && dpadBit(keyCode) != 0) { dpad = dpad and dpadBit(keyCode).inv(); applyDpad(); return true }
        val b = keyBit(keyCode)
        if (b == 0) return super.onKeyUp(keyCode, event)
        if (sheetKeys && b and CODE_BITS != 0) { if (keyInputs and CODE_BITS == b) keyInputs = keyInputs and CODE_BITS.inv() } else keyInputs = keyInputs and b.inv()
        mat?.externalMask = keyInputs
        pet?.externalMask = keyInputs
        phone?.externalMask = keyInputs or stickMask
        arcade?.externalMask = keyInputs or stickMask
        bfCab?.externalMask = keyInputs or stickMask
        handheld?.externalMask = keyInputs or stickMask
        karaoke?.externalMask = keyInputs or stickMask
        joypad?.externalMask = keyInputs or stickMask
        ablPad?.externalMask = keyInputs or stickMask
        letsTv?.externalMask = keyInputs
        flightStick?.externalMask = keyInputs or stickMask
        keychain?.externalMask = keyInputs
        hh?.externalMask = keyInputs or stickMask
        padTv?.externalMask = keyInputs or stickMask
        wide?.externalMask = keyInputs or stickMask
        gear?.externalMask = keyInputs or stickMask
        gameBoy?.externalMask = keyInputs or stickMask
        ardu?.externalMask = keyInputs or stickMask
        palm?.externalMask = keyInputs or stickMask
        miniFc?.externalMask = keyInputs or stickMask
        bit90?.externalMask = keyInputs or stickMask
        beijue?.externalMask = keyInputs or stickMask
        genius?.externalMask = keyInputs or stickMask
        giz?.externalMask = keyInputs or stickMask
        ds?.externalMask = keyInputs or stickMask; ds2?.externalMask = keyInputs or stickMask
        cmp?.externalMask = keyInputs or stickMask
        tvGlobe?.externalMask = keyInputs or stickMask
        camToy?.externalMask = keyInputs or stickMask
        zod?.externalMask = keyInputs or stickMask
        hsPad?.externalMask = keyInputs or stickMask
        pdPad?.externalMask = keyInputs or stickMask
        lpPad?.externalMask = keyInputs or stickMask
        cgPad?.externalMask = keyInputs or stickMask
        vsPad?.externalMask = keyInputs or stickMask
        gwRemote?.externalMask = keyInputs or stickMask
        backgammon?.externalMask = keyInputs
        pads.forEach { it?.externalMask = keyInputs }
        apfPads.forEach { it?.externalMask = keyInputs }
        arcadiaPads.forEach { it?.externalMask = keyInputs }
        coleco?.externalMask = keyInputs or stickMask
        astroPad?.externalMask = keyInputs
        astroConsole?.externalMask = keyInputs
        a3dPad?.externalMask = keyInputs
        bridge?.externalMask = keyInputs
        beena?.externalMask = keyInputs
        mini?.externalMask = keyInputs
        return true
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) hideSystemBars()
    }
}
