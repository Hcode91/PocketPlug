package com.hcode91.pocketplug

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.view.View
import android.widget.LinearLayout
import java.io.File
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * Pictures for the machine list: each machine's own skin (the one it plays
 * in), drawn off screen with nothing on its display, cropped to the device
 * and cached as a PNG at about tile size. After an update the old picture is
 * shown until the new one has been drawn (in the background, while the list
 * is still).
 */
object SkinPreview {
    private const val MAX_SIDE = 420

    private fun landscape(s: Skin) = s == Skin.ALTAIR || s == Skin.AIM65 || s == Skin.KIT || s == Skin.WIDE_HANDHELD || s == Skin.BEIJUE || s == Skin.ARCADE_GENIUS || s == Skin.GIZMONDO || s == Skin.CLASSIC_MAX || s == Skin.ZODIAC || s == Skin.BACKGAMMON

    private fun version(ctx: Context): Long =
        runCatching { ctx.packageManager.getPackageInfo(ctx.packageName, 0).longVersionCode }.getOrDefault(0L)

    fun cacheFile(ctx: Context, m: MachineDef): File =
        File(File(ctx.filesDir, "thumbs").apply { mkdirs() }, "${m.id}_${version(ctx)}.png")

    /** Removes pictures of machines that are gone (older versions stay until replaced). */
    fun prune(ctx: Context) {
        val ids = Machines.all.map { it.id }.toSet()
        File(ctx.filesDir, "thumbs").listFiles()?.forEach { f ->
            if (f.name.substringBeforeLast('_') !in ids) f.delete()
        }
    }

    /** this version's picture if there is one */
    fun cached(ctx: Context, m: MachineDef): Bitmap? = load(ctx, m).let { if (it.second) it.first else null }

    /**
     * The saved picture: this version's (second = true), or else an older version's to show
     * until it's redrawn (second = false). Safe off the main thread.
     */
    fun load(ctx: Context, m: MachineDef): Pair<Bitmap?, Boolean> {
        val f = cacheFile(ctx, m)
        if (f.exists()) return android.graphics.BitmapFactory.decodeFile(f.absolutePath) to true
        val old = File(ctx.filesDir, "thumbs").listFiles()
            ?.filter { it.name.substringBeforeLast('_') == m.id && it.name.endsWith(".png") }
            ?.maxByOrNull { it.lastModified() }
        return (old?.let { android.graphics.BitmapFactory.decodeFile(it.absolutePath) }) to false
    }

    private fun tv(ctx: Context) = TvView(ctx, 256, 240)

    private fun stack(ctx: Context, vararg parts: Pair<View, Float>) = StackLayout(ctx).apply {
        setBackgroundColor(0xFF0B0814.toInt())
        for ((v, r) in parts) add(v, r)
    }

    /** The skin's view, built as the emulator builds it (without any of its callbacks). */
    private fun build(ctx: Context, m: MachineDef): View = when (m.skin) {
        Skin.DANCE_MAT -> stack(ctx, tv(ctx) to 0.92f, DanceMatView(ctx) to 1.12f)
        Skin.ABL_TV -> stack(ctx, tv(ctx) to 0.92f, AblPadView(ctx, m.badge) to 0.8f)
        Skin.LETS_TV -> stack(ctx, tv(ctx) to 0.92f, LetsTvView(ctx, m.badge) to 0.8f)
        Skin.JOYSTICK_TV -> stack(ctx, tv(ctx) to 0.92f, JoystickPadView(ctx) to 0.8f)
        Skin.C64DTV -> stack(ctx, tv(ctx) to 0.92f, DtvJoystickView(ctx) to 0.8f)
        Skin.HAND_CAMERA -> stack(ctx, tv(ctx) to 0.92f, HandCameraView(ctx, m.id == "dbzscout") to 0.8f)
        Skin.CAMERA_TOY -> CameraToyView(ctx, m.id == "fairicam")
        Skin.PAD_TV -> HhSkin.forMachine(m.id)!!.let { sk -> stack(ctx, tv(ctx) to 0.92f, HhView(ctx, sk, 8, 8) to sk.h / sk.w) }
        Skin.GLOBE -> stack(ctx, tv(ctx) to 0.75f, GlobeView(ctx) to 1.3f)
        Skin.CLICKSTART -> stack(ctx, tv(ctx) to 0.75f, ClickStartView(ctx) to 0.9f)
        Skin.KEYCHAIN -> KeychainGameView(ctx)
        Skin.HH -> HhView(ctx, HhSkin.forMachine(m.id)!!, 960, 350)
        Skin.FLIGHT_STICK -> stack(ctx, tv(ctx) to 0.875f, FlightStickView(ctx) to 1.1f)
        Skin.APVS_1292 -> {
            val console: View = if (m.badge == "1392") Apvs1392ConsoleView(ctx, m.badge, "")
                else ApvsConsoleView(ctx, m.badge.ifEmpty { "1292" }, "")
            val row = LinearLayout(ctx).apply {
                orientation = LinearLayout.HORIZONTAL
                for (pl in 0..1) addView(ApvsControllerView(ctx, pl, greyBody = m.badge != "1392"),
                    LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 1f))
            }
            stack(ctx, tv(ctx) to 0.92f, console to 0.34f, row to 0.92f)
        }
        Skin.COLECO -> stack(ctx, tv(ctx) to 0.75f, ColecoConsoleView(ctx, "") to 0.3f, ColecoPadsView(ctx).apply { set(ColecoBits.HAND, false) } to 0.9f)
        Skin.APF -> {
            val row = LinearLayout(ctx).apply {
                orientation = LinearLayout.HORIZONTAL
                for (pl in 0..1) addView(ApfControllerView(ctx, pl), LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 1f))
            }
            stack(ctx, tv(ctx) to 0.75f, ApfConsoleView(ctx, "") to 0.34f, row to 0.95f)
        }
        Skin.ASTROCADE -> stack(ctx, tv(ctx) to 0.75f, AstrocadeConsoleView(ctx, "") to 0.62f, AstrocadeControllerView(ctx) to 0.55f)
        Skin.PLUG_PAD -> stack(ctx, tv(ctx) to 0.85f, Arcade3dPadView(ctx, blue = true) to 0.6f)
        Skin.MSX -> MsxView(ctx, 272, 208)
        Skin.ELECTRON -> ElectronView(ctx, 640, 256)
        Skin.BUSICOM -> BusicomView(ctx, 680, 524)
        Skin.APPLE2 -> Apple2View(ctx)
        Skin.C64 -> C64View(ctx)
        Skin.NES -> ClassicConsoleView(ctx, false, 256, 240)
        Skin.MASTER_SYSTEM -> ClassicConsoleView(ctx, false, 256, 224, true)
        Skin.GENESIS -> ClassicConsoleView(ctx, true, 640, 576)
        Skin.MSX_HOME -> MsxHomeView(ctx, 640, 480, m.id == "hbf1xv")
        Skin.PALM -> PalmView(ctx, m.id)
        Skin.CALCULATOR -> CalculatorView(ctx, 548, 300, CalculatorView.of(m.id))
        Skin.GAME_BOY -> when (m.id) { "gp32" -> GameBoyView(ctx, GameBoyView.GP32, 320, 240); "gba" -> GameBoyView(ctx, if (ctx.getSharedPreferences("settings", Context.MODE_PRIVATE).getInt("gba_sp", 0) == 1) GameBoyView.SP else GameBoyView.ADVANCE, 240, 160); "gbcolor" -> GameBoyView(ctx, GameBoyView.COLOUR, 160, 144); else -> GameBoyView(ctx, GameBoyView.GREY, 256, 224) }
        Skin.CART_HANDHELD -> if (m.id == "atarilynx") CartHandheldView(ctx, true, 160, 160) else CartHandheldView(ctx, false, 193, 193)
        Skin.GAME_GEAR -> GameGearView(ctx, 160, 144)
        Skin.ARDUBOY -> ArduboyView(ctx, 128, 64, m.id == "arduboyfx")
        Skin.CPM_PORTABLE -> CpmView(ctx)
        Skin.RETRO_CONSOLE -> TvConsoleView(ctx, ConsoleLook.of(m.id), 320, 240)
        Skin.CD32 -> Cd32View(ctx, 720, 576, m.id == "cdtv")
        Skin.POCKET_LCD -> if (m.id == "gamecom") PocketLcdView(ctx, PocketLook.GAMECOM, 200, 160) else PocketLcdView(ctx, PocketLook.GAMEPOCK, 75, 64)
        Skin.DIGIBLAST -> DigiblastView(ctx, 240, 160)
        Skin.CDI -> CdiView(ctx, 768, 560)
        Skin.HOME_COMPUTER -> HomeLook.of(m.id).let { HomeComputerView(ctx, 320, 240, it) }
        Skin.ARCADIA -> {
            val row = LinearLayout(ctx).apply {
                orientation = LinearLayout.HORIZONTAL
                for (pl in 0..1) addView(ArcadiaControllerView(ctx, pl), LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 1f))
            }
            stack(ctx, tv(ctx) to 0.75f, ArcadiaConsoleView(ctx, "") to 0.32f, row to 0.92f)
        }
        Skin.ACORN_ELECTRON -> AcornElectronView(ctx, 640, 256)
        Skin.C128 -> C64View(ctx, c128 = true)
        Skin.PC98 -> Pc98View(ctx, m.badge)
        Skin.FM_TOWNS -> TownsView(ctx)
        Skin.PLATO -> PlatoView(ctx)
        Skin.TELNET -> TelnetView(ctx)
        Skin.J2ME -> PhoneView(ctx, View(ctx).apply { setBackgroundColor(0xFF2F5E9E.toInt()) }, 240, 320)
        Skin.STORY -> StoryText(ctx, 0, StoryLook(ctx)).apply { content(org.json.JSONObject(StoryActivity.SAMPLE)) }
        Skin.BEOS_PC -> BeosView(ctx)
        Skin.PHONE_PAD -> stack(ctx, tv(ctx) to 0.85f, PhonePadView(ctx) to 0.8f)
        Skin.TV_CONSOLE -> stack(ctx, tv(ctx) to 0.85f, Arcade3dConsoleView(ctx) to 0.42f, Arcade3dPadView(ctx) to 0.5f)
        Skin.EGG_PET -> EggPetView(ctx, if (m.badge == "angel" || m.badge == "umino") m.badge else "gen1")
        Skin.PHONE_CASE -> PhoneCaseView(ctx, m.id == "36pcase")
        Skin.BASIC_FUN -> BasicFunCabinetView(ctx, BasicFunCabinetView.styleFor(m.id))
        Skin.ARCADE_CABINET -> ArcadeCabinetView(ctx, a6 = m.id == "a6plus", fw = if (m.id.startsWith("bf")) 320 else 256)
        Skin.HANDHELD -> HandheldView(ctx)
        Skin.KARAOKE -> KaraokeMicView(ctx)
        Skin.MINI_ARCADE -> MiniArcadeView(ctx)
        Skin.WIDE_HANDHELD -> WideHandheldView(ctx, m.id == "bl339")
        Skin.MINI_FC -> MiniFcView(ctx)
        Skin.BIT90 -> Bit90View(ctx)
        Skin.BEIJUE -> BeijueView(ctx, m.id == "bkid218", m.id == "bornkidh")
        Skin.ARCADE_GENIUS -> ArcadeGeniusView(ctx)
        Skin.GIZMONDO -> GizmondoView(ctx)
        Skin.DS -> DsView(ctx, m.id == "dsi")
        Skin.CLASSIC_MAX -> if (m.badge == "vertical") ClassicMaxView(ctx, 240, 256, true) else ClassicMaxView(ctx, 256, 240, false)
        Skin.ZODIAC -> ZodiacView(ctx)
        Skin.GAME_WAVE -> stack(ctx, tv(ctx) to 0.75f, GameWaveConsoleView(ctx) to 0.22f, GameWaveRemoteView(ctx) to 1.0f)
        Skin.PLAYDIA -> stack(ctx, tv(ctx) to 0.85f, PlaydiaConsoleView(ctx) to 0.3f, PlaydiaPadView(ctx) to 0.65f)
        Skin.LOOPY -> stack(ctx, tv(ctx) to 0.85f, LoopyConsoleView(ctx) to 0.3f, LoopyPadView(ctx) to 0.65f)
        Skin.CHALLENGE_GEAR -> stack(ctx, tv(ctx) to 0.62f, ChallengeGearPadView(ctx) to 1.0f)
        Skin.VSMILE -> stack(ctx, tv(ctx) to 0.85f, VSmileConsoleView(ctx, false) to 0.3f, VSmilePadView(ctx) to 0.65f)
        Skin.VSMILE_BABY -> stack(ctx, tv(ctx) to 0.85f, VSmileConsoleView(ctx, true) to 0.3f, VSmileBabyPadView(ctx) to 0.65f)
        Skin.HYPERSCAN -> stack(ctx, tv(ctx) to 0.85f, HyperScanConsoleView(ctx) to 0.3f, HyperScanPadView(ctx) to 0.65f)
        Skin.BACKGAMMON -> BackgammonView(ctx)
        Skin.CHESS -> ChessComputerView(ctx, m.badge)
        Skin.NIXIE_CLOCK -> NixieClockView(ctx)
        Skin.ADAM -> AdamView(ctx, 272, 208)
        Skin.TABLETOP -> TabletopView(ctx, 480, 160)
        Skin.ALTAIR -> AltairView(ctx, m.id == "al8800bt")
        Skin.AIM65 -> AimView(ctx)
        Skin.KIT -> KitBoardView(ctx, m.badge)
        Skin.UNIVERSITY_BOARD -> UniversityBoardView(ctx, m.id == "990189v")
        Skin.WORKSTATION -> WorkstationView(ctx)
        Skin.DESKTOP_3B1 -> Desktop3b1View(ctx)
        Skin.BK -> BkView(ctx, m.id.startsWith("bk0011"))
        Skin.FID_CARD -> FidCardView(ctx, m.badge)
        Skin.BRAIN_BAFFLER -> BrainBafflerView(ctx)
        Skin.BORIS -> BorisView(ctx, m.badge == "dpl")
        Skin.BASIC_MASTER -> BasicMasterView(ctx, m.badge, if (m.badge == "l3") 640 else 256, if (m.badge == "l3") 400 else 192)
        Skin.CPM -> CpmTerminalView(ctx, if (m.id.startsWith("bitgrp")) 768 else if (m.id == "blit") 800 else if (m.id == "bigbord2") 640 else 560,
            if (m.id.startsWith("bitgrp") || m.id == "blit") 1024 else if (m.id == "bigbord2") 288 else 240, CpmTerminalView.styleFor(m.id))
        Skin.ATARI_XL -> AtariXlView(ctx, when (m.badge) {
            "130xe", "65xe", "800xe" -> AtariXlView.MODEL_XE
            "400" -> AtariXlView.MODEL_400
            "800" -> AtariXlView.MODEL_800
            "800xl" -> AtariXlView.MODEL_800XL
            "600xl" -> AtariXlView.MODEL_600XL
            else -> AtariXlView.MODEL_1200XL
        })
        Skin.ACORN -> AcornView(ctx, m.badge)
        Skin.BRIDGE -> stack(ctx, tv(ctx) to 0.85f, BridgeCompanionView(ctx) to 0.75f)
        Skin.BEENA -> stack(ctx, tv(ctx) to 0.68f, BeenaView(ctx) to 0.9f)
        Skin.BBC -> BbcView(ctx, when (m.badge) {
            "m128", "mt", "m512", "met" -> BbcView.MODEL_MASTER
            "mc" -> BbcView.MODEL_COMPACT
            else -> BbcView.MODEL_MICRO
        })
        Skin.KIDS_LAPTOP -> KidsLaptopView(ctx, m.badge)
    }

    /** Draws, crops and caches the picture. Call on the main thread; null if the skin can't be drawn. */
    fun render(ctx: Context, m: MachineDef): Bitmap? = runCatching {
        val short = 720; val long = 1560
        val wideSkin = landscape(m.skin) && m.badge != "vertical"
        val w = if (wideSkin) long else short
        val h = if (wideSkin) short else long
        val v = build(ctx, m)
        v.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(h, View.MeasureSpec.EXACTLY))
        v.layout(0, 0, w, h)
        val full = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        v.draw(Canvas(full))
        val out = crop(full)
        if (out !== full) full.recycle()
        val file = cacheFile(ctx, m)
        runCatching {
            file.outputStream().use { out.compress(Bitmap.CompressFormat.PNG, 100, it) }
            // older versions' pictures of this machine are no longer needed
            File(ctx.filesDir, "thumbs").listFiles()?.forEach { if (it != file && it.name.substringBeforeLast('_') == m.id) it.delete() }
        }
        out
    }.getOrNull()

    /** Trims the plain background around the device, then scales down. */
    private fun crop(b: Bitmap): Bitmap {
        val w = b.width; val h = b.height
        val px = IntArray(w * h)
        b.getPixels(px, 0, w, 0, 0, w, h)
        val bg = px[0]
        fun differs(c: Int) = abs(Color.red(c) - Color.red(bg)) > 20 || abs(Color.green(c) - Color.green(bg)) > 20 ||
            abs(Color.blue(c) - Color.blue(bg)) > 20
        var l = w; var t = h; var r = -1; var bt = -1
        var y = 0
        while (y < h) {
            var x = 0
            val row = y * w
            while (x < w) {
                if (differs(px[row + x])) {
                    if (x < l) l = x; if (x > r) r = x
                    if (y < t) t = y; if (y > bt) bt = y
                }
                x += 2
            }
            y += 2
        }
        if (r < 0) { l = 0; t = 0; r = w - 1; bt = h - 1 }
        val pad = (max(r - l, bt - t) * 0.03f).roundToInt()
        l = (l - pad).coerceAtLeast(0); t = (t - pad).coerceAtLeast(0)
        r = (r + pad).coerceAtMost(w - 1); bt = (bt + pad).coerceAtMost(h - 1)
        val cw = r - l + 1; val ch = bt - t + 1
        val s = minOf(1f, MAX_SIDE.toFloat() / max(cw, ch))
        val cropped = Bitmap.createBitmap(b, l, t, cw, ch)
        if (s >= 1f) return cropped
        val scaled = Bitmap.createScaledBitmap(cropped, (cw * s).roundToInt().coerceAtLeast(1), (ch * s).roundToInt().coerceAtLeast(1), true)
        if (scaled !== cropped) cropped.recycle()
        return scaled
    }

    /** Background colour of the picture (its top-left corner), to fill around it in a tile. */
    fun background(b: Bitmap): Int = b.getPixel(0, 0)
}
