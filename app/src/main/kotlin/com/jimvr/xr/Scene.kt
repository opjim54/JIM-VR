package com.jimvr.xr

import android.content.Context
import android.net.Uri
import android.opengl.GLES11Ext
import android.opengl.GLES30.*
import android.opengl.Matrix
import android.os.SystemClock
import android.view.KeyEvent
import android.widget.FrameLayout
import java.text.DateFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.asin
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.pow
import kotlin.math.sin

/**
 * Complete JIM-VR 3D Spatial OS Shell (OpenGL ES 3.0, zero per-frame allocations in draw loop).
 * - VisionOS / Meta Quest / Batash-inspired curved frosted-glass floating dock + white grab bar
 * - Floating More squircle panel, Places (26 animated 360 worlds + My Room), 3D Games, Apps, Settings, Lens
 * - Zero-Shizuku floating 3D YouTube & Browser (WebWindow3D) + Animated Luxury Cinema Hall (CinemaWindow3D)
 * - Built-in floating 3D Notes, Calculator, Big Clock & VisionOS Keyboard
 * - Real Stereo 3D Hand-Tracked VR Games (Kopa Katana 3D, Space Blaster 3D, Sky Ring Flight 3D, Neon Archery 3D)
 */
class Scene(
    private val context: Context,
    private val prefs: Prefs,
    private val shell: ShellClient,
    private val thermal: ThermalGuard,
    private val room: Room,
    private val host: Host,
) {
    interface Host {
        fun openWindow(window: AppWindow)
        fun closeWindow(window: AppWindow)
        fun launchOnPhone(component: String)
        fun webContainer(): FrameLayout
        fun pickCinemaVideo()
        fun settingsChanged()
        fun recenter()
        fun rescan()
        fun saveRoom(text: String)
        fun loadLayout(): String?
        fun saveLayout(text: String?)
        fun reconnect()
        fun volume(step: Int): String
        fun keySound(kind: Int)
        fun liveFps(): Int
        fun handLatencyMs(): Int
        fun exit()
        fun onGl(block: () -> Unit)
    }

    private enum class Sheet { NONE, MORE, PLACES, GAMES, APPS, SETTINGS, LENS, CALC, NOTES, CLOCK, ABOUT, PC }

    private val quad = Program(Shaders.QUAD_V, Shaders.quadF(false))
    private val quadExternal = Program(Shaders.QUAD_V, Shaders.quadF(true))
    private val unit = Gl.buffer(floatArrayOf(-.5f, -.5f, .5f, -.5f, -.5f, .5f, .5f, .5f))
    val environment = Environment(::drawUnit, context.applicationContext.assets)
    private val text = TextPainter(context)
    val gameAudio = GameAudio()
    val games3D = VrGames3D(gameAudio)
    private val kb = Keyboard(text, ::sendKeyToFocused, ::keyClick, ::toast)

    // Core floating 3D glass panels
    private val dock = Panel(pitch = -18.5f, dist = 1.62f).apply { pop = true; visible = true }
    private val sheet = Panel(pitch = 4.5f, dist = 1.72f).apply { pop = true }
    private val cinemaBar = Panel(pitch = -20.5f, dist = 1.62f).apply { pop = true }
    private val gameHud = Panel(pitch = 20f, dist = 2.05f).apply { pop = true }
    private val recallPill = Panel(pitch = -24f, dist = 1.55f).apply { pop = true }
    private val toast = Panel(pitch = -10f, dist = 1.45f).apply { pop = true }
    private val wrist = Panel(dist = 1.18f).apply { pop = true }

    private val allUiPanels = arrayOf(sheet, dock, cinemaBar, gameHud, recallPill, toast, wrist)
    private val drawPrograms = arrayOf(quad, quadExternal)
    private val panelList = ArrayList<Panel>(16)

    // State
    private var activeSheet = Sheet.MORE
    private var dockVisible = true
    private var placesPage = 0
    private var appsPage = 0
    private var apps: List<AppEntry> = emptyList()
    private val thumbnails = IntArray(Environment.MAX_KIND + 1)
    private val windows = ArrayList<Window3D>()
    private val closing = ArrayList<Window3D>()
    private var focused: Window3D? = null
    private var cinemaWin: CinemaWindow3D? = null
    private var cinemaActive = false
    private var envBeforeCinemaOrGame = Environment.DEFAULT
    private var pcWindow: PcWindow? = null
    private var pcHost = ""
    private var pcPort = PcStreamProtocol.DEFAULT_PORT

    // Built-in floating Calculator state
    private var calcDisplay = "0"
    private var calcAcc = 0.0
    private var calcOp: String? = null
    private var calcReset = false

    // Live telemetry / HUD rebuild throttles
    private var lastDockKey = ""
    private var lastGameHudKey = ""
    private var toastText = ""
    private var toastUntil = 0L
    private var wristUntil = 0L
    private var palmSince = 0L
    private val timeFmt = SimpleDateFormat("h:mm a", Locale.getDefault())
    private val dateFmt = SimpleDateFormat("EEEE, d MMM", Locale.getDefault())

    // Pointer, gaze dwell, hand tracking
    private class Hit(var panel: Panel, var element: Element?, var x: Float, var y: Float, var t: Float)
    private val ray = floatArrayOf(0f, 0f, -1f)
    private var pointerActive = true
    private val hitBuf = Hit(dock, null, 0f, 0f, 0f)
    private var hit: Hit? = null
    private var pressed: Hit? = null
    private var isDown = false
    private var downAt = 0L
    private var grabYaw = 0f
    private var grabPitch = 0f
    private var grabDistance = 1.8f
    private var pressYaw = 0f
    private var pressPitch = 0f
    private val eye = FloatArray(3)
    private val headNow = FloatArray(16).also { Matrix.setIdentityM(it, 0) }
    private val headInv = FloatArray(16)
    private val headRay = FloatArray(3)

    // Live hand tracking state (shared by floating UI AND 3D Katana Games!)
    private var handSeen = false
    private var handFresh = false
    private var handPressed = false
    private var closeness = 0f
    private val tipTarget = FloatArray(10)
    private val tips = FloatArray(10)
    private val handNow = FloatArray(2)
    private val handPressAt = FloatArray(2)
    private var handDepth = 0.48f
    private var depthAtPress = 0.48f
    private val aimAt = FloatArray(2)
    private var aimTime = 0L
    private val fingerTap = FingerTap()
    private val kbTmp = FloatArray(3)
    private val tipDir = FloatArray(3)

    // Gaze dwell click
    private var dwell = 0f
    private var dwellElement: Element? = null
    private val dwellRay = FloatArray(3)
    private var dwellSpent = false
    private var dwellBlockedUntil = SystemClock.uptimeMillis() + 2200L

    // GL state cache
    private val tmp = FloatArray(3)
    private val model = FloatArray(16)
    private val identity = FloatArray(16).also { Matrix.setIdentityM(it, 0) }
    private var curProgram = 0
    private var curTex1 = -1
    private var curTex1Ext = false

    val lookTyping: Boolean get() = kb.visible && prefs.stereo

    init {
        for (i in thumbnails.indices) {
            if (Environment.isValid(i) && i != Environment.CAMERA) {
                thumbnails[i] = environment.thumbnail(i)
            }
        }
        environment.selectInstant(prefs.environment)
        PcStreamProtocol.parseAddress(prefs.pcAddress)?.let { (h, p) -> pcHost = h; pcPort = p }
        buildDock()
        buildSheet()
        buildRecallPill()
        buildWrist()
        if (prefs.pcAuto && pcHost.isNotEmpty()) openPc()
    }

    private fun tr(en: String, bn: String): String = if (prefs.bangla) bn else en

    // =====================================================================
    //  UI Helpers
    // =====================================================================

    private fun label(
        panel: Panel,
        value: String,
        x: Float,
        y: Float,
        em: Float,
        weight: Int = 550,
        maxEm: Float = 28f,
        align: Float = 0f,
        alpha: Float = 1f,
    ): Element {
        val t = text.text(value, weight, maxEm)
        val h = em * t.height / TextPainter.PX
        val w = h * t.width / t.height
        return panel.add(Element(x - align * w / 2f, y, w, h, Shaders.IMAGE).apply {
            tex = t.id
            z = 0.010f
            color = floatArrayOf(1f, 1f, 1f, alpha)
        })
    }

    private fun circleBtn(
        panel: Panel,
        glyph: Glyph,
        x: Float,
        y: Float,
        size: Float,
        bgAlpha: Float = 0.16f,
        action: () -> Unit,
    ) {
        panel.add(Element(x, y, size, size, Shaders.SOLID).apply {
            radius = size / 2f
            z = 0.005f
            color = floatArrayOf(1f, 1f, 1f, bgAlpha)
            lift = 0.025f
            onClick = { gameAudio.play(GameAudio.Sfx.CLICK); action() }
        })
        panel.add(Element(x, y, size * 0.52f, size * 0.52f, Shaders.IMAGE).apply {
            tex = text.glyph(glyph).id
            z = 0.012f
        })
    }

    private fun pillBtn(
        panel: Panel,
        textStr: String,
        x: Float,
        y: Float,
        w: Float,
        h: Float,
        accent: FloatArray = floatArrayOf(1f, 1f, 1f, 0.14f),
        action: () -> Unit,
    ) {
        panel.add(Element(x, y, w, h, Shaders.SOLID).apply {
            radius = h / 2f
            z = 0.005f
            color = accent
            lift = 0.022f
            onClick = { gameAudio.play(GameAudio.Sfx.CLICK); action() }
        })
        label(panel, textStr, x, y, h * 0.42f, 600, maxEm = (w / (h * 0.42f)) * 1.6f)
    }

    private fun squircleTile(
        panel: Panel,
        icon: DockIcon,
        title: String,
        x: Float,
        y: Float,
        iconSize: Float,
        labelEm: Float = 0.028f,
        action: () -> Unit,
    ) {
        panel.add(Element(x, y + 0.018f, iconSize, iconSize, Shaders.IMAGE).apply {
            tex = text.dockIcon(icon).id
            radius = iconSize * 0.24f
            z = 0.008f
            lift = 0.045f
            grow = 0.03f
            hitPad = 0.02f
            onClick = { gameAudio.play(GameAudio.Sfx.CLICK); action() }
        })
        label(panel, title, x, y - iconSize * 0.5f - 0.012f, labelEm, 550, 7.5f)
    }

    // =====================================================================
    //  1. Curved Floating Bottom Pill Dock (Exact Match to User Screenshots!)
    // =====================================================================

    private fun buildDock(): Unit = dock.rebuild {
        val w = 1.44f
        val h = 0.255f
        // Translucent frosted VisionOS pill
        dock.add(Element(0f, 0f, w, h, Shaders.GLASS).apply {
            radius = h / 2f
            color = floatArrayOf(0.05f, 0.07f, 0.12f, 0.45f)
        })
        // Live clock + FPS & Hand latency telemetry on the left (matching screenshot!)
        val nowTime = timeFmt.format(Date())
        val fps = host.liveFps()
        val handInfo = if (handSeen) "hand ${host.handLatencyMs()} ms" else if (prefs.stereo) "gaze/pinch" else "phone mode"
        label(dock, nowTime, -0.53f, 0.030f, 0.040f, 700, 9f)
        label(dock, "$fps fps · $handInfo", -0.53f, -0.042f, 0.023f, 500, 14f, alpha = 0.78f)

        // 6 Glossy Colorful Squircle Dock Icons (YouTube, Browser, Cinema, Kopa, Apps, More)
        val items = listOf(
            Triple(DockIcon.YOUTUBE, "YouTube") { openWebApp("https://m.youtube.com", "YouTube") },
            Triple(DockIcon.BROWSER, tr("Browser", "ব্রাউজার")) { openWebApp("https://www.google.com", "Browser") },
            Triple(DockIcon.CINEMA, tr("Cinema", "সিনেমা")) { enterCinemaHall() },
            Triple(DockIcon.KOPA, tr("Kopa", "কোপা")) { start3DGame(VrGameMode.KOPA_KATANA) },
            Triple(DockIcon.APPS, tr("Apps", "অ্যাপস")) { toggleSheet(Sheet.APPS) },
            Triple(DockIcon.MORE, tr("More", "আরও")) { toggleSheet(Sheet.MORE) },
        )
        val startX = -0.25f
        val step = 0.148f
        items.forEachIndexed { idx, (icon, title, action) ->
            squircleTile(dock, icon, title, startX + idx * step, 0.005f, 0.112f, 0.024f, action)
        }

        // Right close/collapse button
        circleBtn(dock, Glyph.CLOSE, 0.625f, 0f, 0.080f, 0.14f) {
            dockVisible = false
            activeSheet = Sheet.NONE
            syncVisibility()
        }

        // Sleek white bottom floating grab bar (pinch & drag to move dock in 3D space!)
        dock.add(Element(0f, -h * 0.5f - 0.042f, 0.34f, 0.026f, Shaders.SOLID).apply {
            radius = 0.013f
            color = floatArrayOf(0.95f, 0.97f, 1f, 0.85f)
            grab = true
            hitPad = 0.03f
        })
    }

    private fun buildRecallPill() = recallPill.rebuild {
        recallPill.add(Element(0f, 0f, 0.42f, 0.095f, Shaders.GLASS).apply {
            radius = 0.0475f
            color = floatArrayOf(0.05f, 0.08f, 0.14f, 0.45f)
            onClick = {
                dockVisible = true
                activeSheet = Sheet.MORE
                buildSheet()
                syncVisibility()
            }
        })
        label(recallPill, tr("JIM-VR Menu", "JIM-VR মেনু"), 0f, 0f, 0.034f, 700)
    }

    // =====================================================================
    //  2. Floating Dynamic Sheet (More / Places / 3D Games / Apps / Mini-Apps / Settings)
    // =====================================================================

    private fun toggleSheet(target: Sheet) {
        activeSheet = if (activeSheet == target) Sheet.NONE else target
        if (activeSheet != Sheet.NONE) buildSheet()
        syncVisibility()
    }

    private fun buildSheet() = sheet.rebuild {
        when (activeSheet) {
            Sheet.NONE -> Unit
            Sheet.MORE -> buildMoreSheet()
            Sheet.PLACES -> buildPlacesSheet()
            Sheet.GAMES -> buildGamesSheet()
            Sheet.APPS -> buildAppsSheet()
            Sheet.SETTINGS -> buildSettingsSheet()
            Sheet.LENS -> buildLensSheet()
            Sheet.CALC -> buildCalcSheet()
            Sheet.NOTES -> buildNotesSheet()
            Sheet.CLOCK -> buildClockSheet()
            Sheet.ABOUT -> buildAboutSheet()
            Sheet.PC -> buildPcSheet()
        }
    }

    /** Exact VisionOS / Batash floating "More" squircle panel (Screenshots 4 & 5)! */
    private fun buildMoreSheet() {
        val w = 1.48f
        val h = 0.92f
        sheet.add(Element(0f, 0f, w, h, Shaders.GLASS).apply {
            radius = 0.095f
            color = floatArrayOf(0.05f, 0.07f, 0.12f, 0.50f)
        })
        label(sheet, tr("More", "আরও"), -w * 0.5f + 0.18f, h * 0.5f - 0.082f, 0.052f, 700)
        circleBtn(sheet, Glyph.CLOSE, w * 0.5f - 0.085f, h * 0.5f - 0.082f, 0.076f) {
            activeSheet = Sheet.NONE; syncVisibility()
        }

        val tiles = listOf(
            Triple(DockIcon.PLACES, tr("Places", "জায়গা")) { activeSheet = Sheet.PLACES; buildSheet(); syncVisibility() },
            Triple(DockIcon.GAMES_3D, tr("3D Games", "থ্রিডি গেম")) { activeSheet = Sheet.GAMES; buildSheet(); syncVisibility() },
            Triple(DockIcon.CINEMA, tr("Cinema Hall", "সিনেমা হল")) { enterCinemaHall() },
            Triple(DockIcon.NOTES, tr("Notes", "নোটস")) { activeSheet = Sheet.NOTES; buildSheet(); syncVisibility() },
            Triple(DockIcon.CALCULATOR, tr("Calculator", "ক্যালকুলেটর")) { activeSheet = Sheet.CALC; buildSheet(); syncVisibility() },
            Triple(DockIcon.CLOCK, tr("Clock", "ঘড়ি")) { activeSheet = Sheet.CLOCK; buildSheet(); syncVisibility() },
            Triple(DockIcon.KEYBOARD, tr("Keyboard", "কীবোর্ড")) { toggleKeyboard() },
            Triple(DockIcon.RECORD, if (prefs.demo) tr("Stop Rec", "রেকর্ড বন্ধ") else tr("Record", "রেকর্ড")) {
                prefs.demo = !prefs.demo
                toast(if (prefs.demo) "Recording to Movies/JIM-VR" else "Recording saved")
                buildSheet()
            },
            Triple(DockIcon.PC_SCREEN, tr("PC Screen", "পিসি স্ক্রিন")) { activeSheet = Sheet.PC; buildSheet(); syncVisibility() },
            Triple(DockIcon.LENS, tr("Lens", "লেন্স")) { activeSheet = Sheet.LENS; buildSheet(); syncVisibility() },
            Triple(DockIcon.LANG_BN, if (prefs.bangla) "English" else "বাংলা") {
                prefs.bangla = !prefs.bangla
                buildDock(); buildSheet(); buildRecallPill(); buildWrist()
                toast(if (prefs.bangla) "বাংলা চালু হয়েছে" else "English active")
            },
            Triple(DockIcon.ABOUT, tr("About", "সম্পর্কে")) { activeSheet = Sheet.ABOUT; buildSheet(); syncVisibility() },
        )

        val cols = 6
        val spacingX = 0.222f
        val startX = -spacingX * 2.5f
        tiles.forEachIndexed { idx, (icon, title, action) ->
            val col = idx % cols
            val row = idx / cols
            val x = startX + col * spacingX
            val y = 0.165f - row * 0.265f
            squircleTile(sheet, icon, title, x, y, 0.145f, 0.030f, action)
        }

        // Bottom 4 rounded VisionOS action pills (Recenter, Gather, Settings, Leave)
        val btnY = -h * 0.5f + 0.095f
        val btnW = 0.30f
        val btnH = 0.092f
        pillBtn(sheet, tr("◎ Recenter", "◎ সেন্টার"), -0.50f, btnY, btnW, btnH) { host.recenter(); toast(tr("View Recentered", "ভিউ সেন্টার হয়েছে")) }
        pillBtn(sheet, tr("⊞ Tidy Up", "⊞ সাজান"), -0.17f, btnY, btnW, btnH) { gatherAll() }
        pillBtn(sheet, tr("⚙ Settings", "⚙ সেটিংস"), 0.17f, btnY, btnW, btnH) { activeSheet = Sheet.SETTINGS; buildSheet(); syncVisibility() }
        pillBtn(sheet, tr("↪ Leave", "↪ প্রস্থান"), 0.50f, btnY, btnW, btnH, floatArrayOf(0.88f, 0.22f, 0.22f, 0.38f)) { host.exit() }
    }

    /** Exact floating "Places / Jayga" photo grid panel (Screenshot 2) — instant 360° switch! */
    private fun buildPlacesSheet() {
        val w = 1.62f
        val h = 0.96f
        sheet.add(Element(0f, 0f, w, h, Shaders.GLASS).apply {
            radius = 0.095f
            color = floatArrayOf(0.05f, 0.07f, 0.12f, 0.52f)
        })
        val totalItems = 1 + Environment.PLACES.size // My Room + 26 Photorealistic Animated Places
        val perPage = 8
        val pages = (totalItems + perPage - 1) / perPage
        placesPage = placesPage.coerceIn(0, pages - 1)

        label(sheet, tr("Places (${placesPage + 1}/$pages)", "জায়গা (${placesPage + 1}/$pages)"), -w * 0.5f + 0.28f, h * 0.5f - 0.078f, 0.050f, 700)
        circleBtn(sheet, Glyph.CLOSE, w * 0.5f - 0.085f, h * 0.5f - 0.078f, 0.074f) {
            activeSheet = Sheet.NONE; syncVisibility()
        }

        val startIdx = placesPage * perPage
        val endIdx = minOf(startIdx + perPage, totalItems)
        for (slot in 0 until (endIdx - startIdx)) {
            val globalIdx = startIdx + slot
            val col = slot % 4
            val row = slot / 4
            val cx = (-1.5f + col) * 0.365f
            val cy = 0.145f - row * 0.355f
            val kind = if (globalIdx == 0) Environment.CAMERA else Environment.PHOTO_BASE + (globalIdx - 1)
            val isSelected = prefs.environment == kind
            val title = if (globalIdx == 0) {
                tr("My Room", "আমার রুম")
            } else {
                val p = Environment.PLACES[globalIdx - 1]
                if (prefs.bangla) p.nameBn else p.nameEn
            }

            // Blue VisionOS selection glow frame
            if (isSelected) {
                sheet.add(Element(cx, cy + 0.02f, 0.332f, 0.236f, Shaders.SOLID).apply {
                    radius = 0.044f
                    z = 0.004f
                    color = floatArrayOf(0.22f, 0.74f, 0.98f, 0.95f)
                })
            }

            val card = if (kind == Environment.CAMERA) {
                Element(cx, cy + 0.02f, 0.315f, 0.22f, Shaders.IMAGE).apply { tex = text.dockIcon(DockIcon.MY_ROOM).id }
            } else {
                Element(cx, cy + 0.02f, 0.315f, 0.22f, Shaders.IMAGE).apply { tex = thumbnails[kind] }
            }
            card.radius = 0.038f
            card.z = 0.008f
            card.lift = 0.045f
            card.onClick = {
                gameAudio.play(GameAudio.Sfx.CLICK)
                prefs.environment = kind
                environment.overrideAnimMode = null
                environment.dim = 0f
                environment.cinemaGlow = 0f
                environment.selectInstant(kind)
                host.settingsChanged()
                toast(title)
                buildSheet()
            }
            sheet.add(card)
            label(sheet, title, cx, cy - 0.125f, 0.031f, if (isSelected) 700 else 550, 9.5f)
        }

        // Page navigation pills
        val navY = -h * 0.5f + 0.075f
        pillBtn(sheet, tr("◀ Prev", "◀ আগের"), -0.35f, navY, 0.28f, 0.078f) {
            placesPage = (placesPage - 1 + pages) % pages
            buildSheet()
        }
        pillBtn(sheet, tr("More", "আরও"), 0f, navY, 0.26f, 0.078f) {
            activeSheet = Sheet.MORE; buildSheet()
        }
        pillBtn(sheet, tr("Next ▶", "পরের ▶"), 0.35f, navY, 0.28f, 0.078f) {
            placesPage = (placesPage + 1) % pages
            buildSheet()
        }
    }

    /** Real Stereo 3D VR Games Selector (ZERO old 2D games!). */
    private fun buildGamesSheet() {
        val w = 1.56f
        val h = 0.86f
        sheet.add(Element(0f, 0f, w, h, Shaders.GLASS).apply {
            radius = 0.095f
            color = floatArrayOf(0.05f, 0.07f, 0.12f, 0.52f)
        })
        label(sheet, tr("JIM-VR 3D Games (Hand Tracked)", "JIM-VR থ্রিডি গেম (হ্যান্ড ট্র্যাকিং)"), -0.10f, h * 0.5f - 0.08f, 0.044f, 700)
        circleBtn(sheet, Glyph.CLOSE, w * 0.5f - 0.085f, h * 0.5f - 0.08f, 0.074f) {
            activeSheet = Sheet.NONE; syncVisibility()
        }

        data class GCard(val mode: VrGameMode, val nameEn: String, val nameBn: String, val descEn: String, val best: Int, val color: FloatArray)
        val cards = listOf(
            GCard(VrGameMode.KOPA_KATANA, "Kopa Katana 3D", "কোপা কাতানা থ্রিডি", "Slice flying 3D cubes with hand Katana", prefs.kopaBest, floatArrayOf(0.96f, 0.42f, 0.14f, 0.42f)),
            GCard(VrGameMode.SPACE_BLASTER, "Space Blaster 3D", "স্পেস ব্লাস্টার থ্রিডি", "Blast 3D asteroids in Deep Space", prefs.blasterBest, floatArrayOf(0.22f, 0.65f, 0.98f, 0.42f)),
            GCard(VrGameMode.SKY_FLIGHT, "Sky Ring Flight 3D", "স্কাই রিং ফ্লাইট থ্রিডি", "Fly through golden 3D sky rings", prefs.flightBest, floatArrayOf(0.95f, 0.74f, 0.15f, 0.42f)),
            GCard(VrGameMode.NEON_ARCHERY, "Neon Archery 3D", "নিয়ন তীরন্দাজি থ্রিডি", "Draw & fire 3D glowing arrows", prefs.archeryBest, floatArrayOf(0.20f, 0.85f, 0.52f, 0.42f)),
        )

        cards.forEachIndexed { i, g ->
            val col = i % 2
            val row = i / 2
            val cx = if (col == 0) -0.37f else 0.37f
            val cy = 0.11f - row * 0.31f
            sheet.add(Element(cx, cy, 0.68f, 0.255f, Shaders.SOLID).apply {
                radius = 0.048f
                z = 0.005f
                color = g.color
                lift = 0.045f
                onClick = { start3DGame(g.mode) }
            })
            label(sheet, if (prefs.bangla) g.nameBn else g.nameEn, cx, cy + 0.055f, 0.042f, 700)
            label(sheet, g.descEn, cx, cy - 0.015f, 0.026f, 500, 24f, alpha = 0.88f)
            label(sheet, "Best: ${g.best}   •   ▶ PLAY", cx, cy - 0.075f, 0.028f, 700)
        }
    }

    /** Phone Apps Grid (works with optional Shizuku windows OR opens externally + Zero-Shizuku quick web apps). */
    private fun buildAppsSheet() {
        val w = 1.56f
        val h = 0.94f
        sheet.add(Element(0f, 0f, w, h, Shaders.GLASS).apply {
            radius = 0.095f
            color = floatArrayOf(0.05f, 0.07f, 0.12f, 0.52f)
        })
        label(sheet, tr("Apps (${apps.size})", "অ্যাপস (${apps.size})"), -w * 0.5f + 0.22f, h * 0.5f - 0.075f, 0.048f, 700)
        circleBtn(sheet, Glyph.CLOSE, w * 0.5f - 0.08f, h * 0.5f - 0.075f, 0.074f) {
            activeSheet = Sheet.NONE; syncVisibility()
        }

        // Top quick zero-Shizuku web spatial shortcuts
        val quickY = h * 0.5f - 0.165f
        pillBtn(sheet, "YouTube", -0.54f, quickY, 0.24f, 0.068f, floatArrayOf(0.92f, 0.18f, 0.18f, 0.45f)) { openWebApp("https://m.youtube.com", "YouTube") }
        pillBtn(sheet, "WhatsApp", -0.27f, quickY, 0.24f, 0.068f, floatArrayOf(0.14f, 0.78f, 0.36f, 0.42f)) { openWebApp("https://web.whatsapp.com", "WhatsApp") }
        pillBtn(sheet, "Facebook", 0f, quickY, 0.24f, 0.068f, floatArrayOf(0.16f, 0.46f, 0.96f, 0.45f)) { openWebApp("https://m.facebook.com", "Facebook") }
        pillBtn(sheet, "Instagram", 0.27f, quickY, 0.24f, 0.068f, floatArrayOf(0.88f, 0.24f, 0.58f, 0.45f)) { openWebApp("https://www.instagram.com", "Instagram") }
        pillBtn(sheet, "Google", 0.54f, quickY, 0.24f, 0.068f, floatArrayOf(0.22f, 0.65f, 0.98f, 0.42f)) { openWebApp("https://www.google.com", "Google") }

        val perPage = 10
        val pages = maxOf(1, (apps.size + perPage - 1) / perPage)
        appsPage = appsPage.coerceIn(0, pages - 1)
        val slice = apps.drop(appsPage * perPage).take(perPage)
        slice.forEachIndexed { idx, app ->
            val col = idx % 5
            val row = idx / 5
            val cx = (-2f + col) * 0.28f
            val cy = 0.06f - row * 0.27f
            if (app.backTex == 0) {
                app.backTex = Gl.texture(app.back)
                app.frontTex = Gl.texture(app.front)
            }
            sheet.add(Element(cx, cy + 0.02f, 0.155f, 0.155f, Shaders.IMAGE).apply {
                radius = 0.0775f
                tex = app.backTex
                front = app.frontTex
                z = 0.008f
                lift = 0.05f
                onClick = { openInstalledApp(app) }
                onLong = { host.launchOnPhone(app.component) }
            })
            label(sheet, app.label, cx, cy - 0.095f, 0.027f, 550, 7.2f)
        }

        val navY = -h * 0.5f + 0.07f
        pillBtn(sheet, "◀", -0.28f, navY, 0.18f, 0.072f) { appsPage = (appsPage - 1 + pages) % pages; buildSheet() }
        label(sheet, "${appsPage + 1} / $pages", 0f, navY, 0.032f, 600)
        pillBtn(sheet, "▶", 0.28f, navY, 0.18f, 0.072f) { appsPage = (appsPage + 1) % pages; buildSheet() }
    }

    private fun buildSettingsSheet() {
        val w = 1.44f
        val h = 0.96f
        sheet.add(Element(0f, 0f, w, h, Shaders.GLASS).apply {
            radius = 0.095f; color = floatArrayOf(0.05f, 0.07f, 0.12f, 0.54f)
        })
        label(sheet, tr("JIM-VR Settings", "JIM-VR সেটিংস"), -0.18f, h * 0.5f - 0.078f, 0.048f, 700)
        circleBtn(sheet, Glyph.CLOSE, w * 0.5f - 0.08f, h * 0.5f - 0.078f, 0.072f) { activeSheet = Sheet.NONE; syncVisibility() }

        var y = 0.26f
        fun toggleRow(title: String, value: Boolean, onFlip: (Boolean) -> Unit) {
            label(sheet, title, -0.58f, y, 0.034f, 550, 18f, align = -1f)
            val col = if (value) floatArrayOf(0.14f, 0.80f, 0.45f, 0.85f) else floatArrayOf(1f, 1f, 1f, 0.18f)
            pillBtn(sheet, if (value) "ON" else "OFF", 0.44f, y, 0.20f, 0.072f, col) {
                onFlip(!value)
                host.settingsChanged()
                buildSheet()
            }
            y -= 0.115f
        }

        toggleRow(tr("Stereo VR Headset Mode (SBS)", "স্টেরিও ভিআর বক্স মোড (SBS)"), prefs.stereo) { prefs.stereo = it }
        toggleRow(tr("Hand Tracking (Katana & Pinch)", "হ্যান্ড ট্র্যাকিং (কাতানা ও পিন্চ)"), prefs.hands) { prefs.hands = it }
        toggleRow(tr("Gaze Dwell Click", "তাকিয়ে ক্লিক (গেজ)"), prefs.dwell) { prefs.dwell = it }
        toggleRow(tr("Open-Palm Wrist Menu", "হাতের তালু মেনু"), prefs.wristMenu) { prefs.wristMenu = it }
        toggleRow(tr("Sound Effects & Clicks", "সাউন্ড এফেক্ট"), prefs.keySound) { prefs.keySound = it; gameAudio.enabled = it }
        toggleRow(tr("Language: বাংলা", "ভাষা: বাংলা"), prefs.bangla) {
            prefs.bangla = it; buildDock(); buildRecallPill(); buildWrist()
        }
    }

    private fun buildLensSheet() {
        val w = 1.42f; val h = 0.78f
        sheet.add(Element(0f, 0f, w, h, Shaders.GLASS).apply {
            radius = 0.09f; color = floatArrayOf(0.05f, 0.07f, 0.12f, 0.54f)
        })
        label(sheet, tr("Optics & Lens Calibration", "লেন্স ক্যালিব্রেশন"), -0.15f, h * 0.5f - 0.08f, 0.046f, 700)
        circleBtn(sheet, Glyph.CLOSE, w * 0.5f - 0.08f, h * 0.5f - 0.08f, 0.072f) { activeSheet = Sheet.NONE; syncVisibility() }

        fun adjustRow(title: String, valueLabel: String, rowY: Float, onMinus: () -> Unit, onPlus: () -> Unit) {
            label(sheet, title, -0.58f, rowY, 0.034f, 550, 14f, align = -1f)
            circleBtn(sheet, Glyph.MINUS, 0.14f, rowY, 0.075f) { onMinus(); host.settingsChanged(); buildSheet() }
            label(sheet, valueLabel, 0.34f, rowY, 0.036f, 700)
            circleBtn(sheet, Glyph.PLUS, 0.54f, rowY, 0.075f) { onPlus(); host.settingsChanged(); buildSheet() }
        }
        adjustRow("IPD (Eye Distance)", "${prefs.ipdMm} mm", 0.14f, { prefs.ipdMm -= 1 }, { prefs.ipdMm += 1 })
        adjustRow("Lens Distance (FOV)", "${prefs.lensMm} mm", -0.02f, { prefs.lensMm -= 2 }, { prefs.lensMm += 2 })
        adjustRow("Barrel Distortion", "${prefs.distortion}%", -0.18f, { prefs.distortion -= 10 }, { prefs.distortion += 10 })
        pillBtn(sheet, tr("Reset Optics", "ডিফল্ট লেন্স"), 0f, -0.31f, 0.36f, 0.075f) {
            prefs.ipdMm = 63; prefs.lensMm = 42; prefs.distortion = 100; host.settingsChanged(); buildSheet()
        }
    }

    /** Zero-Shizuku Floating 3D Spatial Calculator! */
    private fun buildCalcSheet() {
        val w = 0.78f; val h = 0.94f
        sheet.add(Element(0f, 0f, w, h, Shaders.GLASS).apply {
            radius = 0.085f; color = floatArrayOf(0.05f, 0.07f, 0.12f, 0.58f)
        })
        label(sheet, tr("Calculator", "ক্যালকুলেটর"), -0.12f, h * 0.5f - 0.068f, 0.042f, 700)
        circleBtn(sheet, Glyph.CLOSE, w * 0.5f - 0.075f, h * 0.5f - 0.068f, 0.066f) { activeSheet = Sheet.NONE; syncVisibility() }

        sheet.add(Element(0f, 0.25f, w - 0.10f, 0.13f, Shaders.SOLID).apply {
            radius = 0.028f; z = 0.005f; color = floatArrayOf(0f, 0f, 0f, 0.45f)
        })
        label(sheet, calcDisplay, 0.28f, 0.25f, 0.058f, 700, 12f, align = 1f)

        val rows = listOf(
            listOf("C", "⌫", "÷", "×"),
            listOf("7", "8", "9", "-"),
            listOf("4", "5", "6", "+"),
            listOf("1", "2", "3", "="),
            listOf("0", ".", "00", "OK"),
        )
        rows.forEachIndexed { rIdx, r ->
            r.forEachIndexed { cIdx, key ->
                val kx = (-1.5f + cIdx) * 0.165f
                val ky = 0.09f - rIdx * 0.125f
                val col = when (key) {
                    "=", "+", "-", "×", "÷" -> floatArrayOf(0.95f, 0.56f, 0.12f, 0.78f)
                    "C", "⌫" -> floatArrayOf(0.85f, 0.22f, 0.22f, 0.50f)
                    else -> floatArrayOf(1f, 1f, 1f, 0.14f)
                }
                pillBtn(sheet, key, kx, ky, 0.145f, 0.105f, col) { onCalcKey(key) }
            }
        }
    }

    private fun onCalcKey(k: String) {
        fun fmt(v: Double) = if (v % 1.0 == 0.0) v.toLong().toString() else String.format(Locale.US, "%.4f", v).trimEnd('0').trimEnd('.')
        fun applyOp(cur: Double) = when (calcOp) {
            "+" -> calcAcc + cur; "-" -> calcAcc - cur; "×" -> calcAcc * cur
            "÷" -> if (cur != 0.0) calcAcc / cur else 0.0; else -> cur
        }
        when (k) {
            "C" -> { calcDisplay = "0"; calcAcc = 0.0; calcOp = null; calcReset = false }
            "⌫" -> calcDisplay = if (calcDisplay.length > 1) calcDisplay.dropLast(1) else "0"
            "+", "-", "×", "÷" -> {
                val c = calcDisplay.toDoubleOrNull() ?: 0.0
                calcAcc = if (calcOp != null && !calcReset) applyOp(c) else c
                calcDisplay = fmt(calcAcc); calcOp = k; calcReset = true
            }
            "=", "OK" -> {
                val res = applyOp(calcDisplay.toDoubleOrNull() ?: 0.0)
                calcDisplay = fmt(res); calcAcc = res; calcOp = null; calcReset = true
            }
            "." -> { if (calcReset) { calcDisplay = "0."; calcReset = false } else if (!calcDisplay.contains(".")) calcDisplay += "." }
            else -> { calcDisplay = if (calcReset || calcDisplay == "0") { calcReset = false; k } else (calcDisplay + k).take(12) }
        }
        buildSheet()
    }

    private fun buildNotesSheet() {
        val w = 1.32f; val h = 0.78f
        sheet.add(Element(0f, 0f, w, h, Shaders.GLASS).apply {
            radius = 0.085f; color = floatArrayOf(0.06f, 0.07f, 0.12f, 0.56f)
        })
        label(sheet, tr("Spatial Notes", "স্প্যাশাল নোটস"), -0.35f, h * 0.5f - 0.075f, 0.046f, 700)
        circleBtn(sheet, Glyph.CLOSE, w * 0.5f - 0.075f, h * 0.5f - 0.075f, 0.068f) { activeSheet = Sheet.NONE; syncVisibility() }
        val lines = prefs.notesText.chunked(38).take(5)
        lines.forEachIndexed { i, ln ->
            label(sheet, ln, -0.56f, 0.18f - i * 0.082f, 0.033f, 500, 26f, align = -1f)
        }
        pillBtn(sheet, tr("Type with Keyboard", "কীবোর্ড দিয়ে লিখুন"), -0.22f, -0.29f, 0.44f, 0.08f, floatArrayOf(0.22f, 0.70f, 0.96f, 0.45f)) {
            if (!kb.visible) kb.open(headYaw())
        }
        pillBtn(sheet, tr("Clear", "মুছুন"), 0.34f, -0.29f, 0.24f, 0.08f, floatArrayOf(0.85f, 0.22f, 0.22f, 0.42f)) {
            prefs.notesText = ""; buildSheet()
        }
    }

    private fun buildClockSheet() {
        val w = 0.92f; val h = 0.46f
        sheet.add(Element(0f, 0f, w, h, Shaders.GLASS).apply {
            radius = 0.085f; color = floatArrayOf(0.05f, 0.07f, 0.12f, 0.52f)
        })
        circleBtn(sheet, Glyph.CLOSE, w * 0.5f - 0.07f, h * 0.5f - 0.07f, 0.064f) { activeSheet = Sheet.NONE; syncVisibility() }
        val now = Date()
        label(sheet, timeFmt.format(now), 0f, 0.045f, 0.115f, 700)
        label(sheet, dateFmt.format(now), 0f, -0.105f, 0.040f, 500, alpha = 0.85f)
    }

    private fun buildPcSheet() {
        val w = 1.24f; val h = 0.58f
        sheet.add(Element(0f, 0f, w, h, Shaders.GLASS).apply {
            radius = 0.085f; color = floatArrayOf(0.05f, 0.07f, 0.12f, 0.54f)
        })
        label(sheet, tr("PC Screen Mirror", "পিসি স্ক্রিন"), -0.22f, h * 0.5f - 0.075f, 0.046f, 700)
        circleBtn(sheet, Glyph.CLOSE, w * 0.5f - 0.075f, h * 0.5f - 0.075f, 0.068f) { activeSheet = Sheet.NONE; syncVisibility() }
        val addr = prefs.pcAddress.ifEmpty { "Set IP or 'usb' on Start screen" }
        label(sheet, addr, 0f, 0.04f, 0.036f, 600)
        pillBtn(sheet, if (pcWindow != null) tr("Close PC Screen", "পিসি স্ক্রিন বন্ধ") else tr("Open PC Screen", "পিসি স্ক্রিন খুলুন"), 0f, -0.13f, 0.52f, 0.095f, floatArrayOf(0.22f, 0.65f, 0.98f, 0.55f)) {
            if (pcWindow != null) { close(pcWindow!!); pcWindow = null } else openPc()
            buildSheet()
        }
    }

    private fun buildAboutSheet() {
        val w = 1.38f; val h = 0.68f
        sheet.add(Element(0f, 0f, w, h, Shaders.GLASS).apply {
            radius = 0.085f; color = floatArrayOf(0.05f, 0.07f, 0.12f, 0.56f)
        })
        label(sheet, "JIM-VR v3.0 — Spatial XR", -0.15f, h * 0.5f - 0.075f, 0.048f, 700)
        circleBtn(sheet, Glyph.CLOSE, w * 0.5f - 0.075f, h * 0.5f - 0.075f, 0.068f) { activeSheet = Sheet.NONE; syncVisibility() }
        label(sheet, "26 Photorealistic Animated 360° Worlds • Animated Luxury Cinema Hall", 0f, 0.12f, 0.030f, 550)
        label(sheet, "Real 3D Hand-Tracked Katana & VR Games • Zero-Shizuku YouTube & Browser", 0f, 0.03f, 0.030f, 550)
        label(sheet, "Open-source spatial core based on Loomis VR (GPL-3.0) + CC0 Poly Haven HDRIs", 0f, -0.07f, 0.027f, 500, alpha = 0.80f)
        label(sheet, "English & বাংলা • Stereo VR Box & Single-Screen Phone Mode", 0f, -0.16f, 0.028f, 600)
    }

    // =====================================================================
    //  3. Animated Luxury Cinema Hall + Floating Cinema Control Bar (Screenshot 3!)
    // =====================================================================

    private fun enterCinemaHall() {
        if (games3D.mode != VrGameMode.NONE) exit3DGame()
        if (!cinemaActive) envBeforeCinemaOrGame = prefs.environment
        cinemaActive = true
        activeSheet = Sheet.NONE
        dockVisible = false
        // INSTANTLY switch 360 surroundings to Animated Luxury Cinema Hall!
        environment.selectInstant(Environment.CINEMA_KIND)
        environment.overrideAnimMode = Shaders.ANIM_CINEMA
        environment.dim = 0.25f
        environment.cinemaGlow = 0.9f

        val cw = cinemaWin ?: CinemaWindow3D(context).also { w ->
            cinemaWin = w
            w.size = 1.75f
            w.distance = 2.55f
            windows.add(w)
            placeInFront(w, 2.55f, 8.5f)
            buildWindowFrame(w)
        }
        focused = cw
        buildCinemaBar()
        syncVisibility()
        toast(tr("Luxury Cinema Hall Ready", "লাক্সারি সিনেমা হল চালু"))
    }

    private fun exitCinemaHall() {
        cinemaActive = false
        cinemaWin?.let { close(it) }
        cinemaWin = null
        environment.dim = 0f
        environment.cinemaGlow = 0f
        environment.overrideAnimMode = null
        environment.selectInstant(envBeforeCinemaOrGame)
        dockVisible = true
        activeSheet = Sheet.MORE
        buildSheet()
        syncVisibility()
    }

    fun onCinemaVideoPicked(uri: Uri, name: String) {
        if (!cinemaActive) enterCinemaHall()
        cinemaWin?.openVideoUri(uri, name)
        buildCinemaBar()
        toast("Playing: $name")
    }

    private fun buildCinemaBar(): Unit = cinemaBar.rebuild {
        val w = 1.52f; val h = 0.24f
        cinemaBar.add(Element(0f, 0f, w, h, Shaders.GLASS).apply {
            radius = 0.06f; color = floatArrayOf(0.05f, 0.07f, 0.12f, 0.58f)
        })
        val cw = cinemaWin
        val timeText = if (cw != null && cw.mediaLoaded) {
            "${fmtSec(cw.positionMs / 1000)} / ${fmtSec(cw.durationMs / 1000)}"
        } else {
            tr("Pick a movie or open YouTube in Theater", "মুভি বাছুন বা সিনেমা হলে ইউটিউব দেখুন")
        }
        label(cinemaBar, timeText, 0f, 0.065f, 0.028f, 600, 26f)

        val by = -0.028f
        circleBtn(cinemaBar, Glyph.VOLUME_DOWN, -0.60f, by, 0.080f) { toast("Vol ${host.volume(-1)}") }
        circleBtn(cinemaBar, Glyph.VOLUME_UP, -0.49f, by, 0.080f) { toast("Vol ${host.volume(+1)}") }
        pillBtn(cinemaBar, "-10", -0.35f, by, 0.13f, 0.078f) { cinemaWin?.seekDeltaMs(-10_000) }
        circleBtn(cinemaBar, if (cw?.isPlaying == true) Glyph.PAUSE else Glyph.PLAY, -0.19f, by, 0.095f, 0.28f) {
            if (cw?.mediaLoaded == true) { cw.togglePlayPause(); buildCinemaBar() }
            else host.pickCinemaVideo()
        }
        pillBtn(cinemaBar, "+10", -0.03f, by, 0.13f, 0.078f) { cinemaWin?.seekDeltaMs(+10_000) }
        pillBtn(cinemaBar, tr("Pick Video", "ভিডিও বাছুন"), 0.18f, by, 0.22f, 0.078f, floatArrayOf(0.95f, 0.62f, 0.10f, 0.68f)) {
            host.pickCinemaVideo()
        }
        pillBtn(cinemaBar, "YouTube", 0.41f, by, 0.19f, 0.078f, floatArrayOf(0.92f, 0.18f, 0.18f, 0.58f)) {
            if (cinemaWin != null && cinemaWin?.mediaLoaded == false) {
                cinemaWin?.let { close(it) }
                cinemaWin = null
            }
            openWebApp("https://m.youtube.com", "YouTube Cinema")
        }
        circleBtn(cinemaBar, Glyph.IMMERSE, 0.56f, by, 0.076f) {
            environment.dim = if (environment.dim > 0.4f) 0.12f else 0.72f
        }
        circleBtn(cinemaBar, Glyph.CLOSE, 0.66f, by, 0.076f, 0.35f) { exitCinemaHall() }

        // Bottom white grab handle
        cinemaBar.add(Element(0f, -h * 0.5f - 0.038f, 0.32f, 0.024f, Shaders.SOLID).apply {
            radius = 0.012f; color = floatArrayOf(1f, 1f, 1f, 0.85f); grab = true; hitPad = 0.03f
        })
    }

    private fun fmtSec(sec: Int): String = String.format(Locale.US, "%d:%02d", sec / 60, sec % 60)

    // =====================================================================
    //  4. Real 3D Hand-Tracked VR Games Control & HUD (Screenshot 1!)
    // =====================================================================

    private fun start3DGame(mode: VrGameMode) {
        if (cinemaActive) exitCinemaHall()
        if (games3D.mode == VrGameMode.NONE) envBeforeCinemaOrGame = prefs.environment
        // Hide floating windows cleanly while in 3D VR Game arena
        activeSheet = Sheet.NONE
        dockVisible = false
        val targetEnv = when (mode) {
            VrGameMode.KOPA_KATANA -> Environment.KOPA_KIND
            VrGameMode.SPACE_BLASTER -> Environment.SPACE_KIND
            VrGameMode.SKY_FLIGHT -> Environment.FLIGHT_KIND
            VrGameMode.NEON_ARCHERY -> Environment.ARCHERY_KIND
            VrGameMode.NONE -> envBeforeCinemaOrGame
        }
        environment.selectInstant(targetEnv)
        environment.overrideAnimMode = if (mode == VrGameMode.KOPA_KATANA) Shaders.ANIM_LANTERNS else null
        environment.dim = 0f
        games3D.start(mode)
        lastGameHudKey = ""
        buildGameHud()
        syncVisibility()
        toast(games3D.statusBanner)
    }

    private fun exit3DGame() {
        games3D.stop()
        environment.overrideAnimMode = null
        environment.selectInstant(envBeforeCinemaOrGame)
        dockVisible = true
        activeSheet = Sheet.MORE
        buildSheet()
        syncVisibility()
    }

    private fun buildGameHud(): Unit = gameHud.rebuild {
        val m = games3D.mode
        if (m == VrGameMode.NONE) return@rebuild
        val scoreStr = games3D.score.toString()
        val comboStr = "x${games3D.combo}"
        // Huge glowing score + golden x8 combo badge floating over horizon (exact vibe of Screenshot 1!)
        label(gameHud, scoreStr, -0.10f, 0.06f, 0.14f, 800)
        gameHud.add(Element(0.32f, 0.06f, 0.22f, 0.15f, Shaders.SOLID).apply {
            radius = 0.075f; z = 0.004f
            color = floatArrayOf(0.96f, 0.68f, 0.12f, 0.85f)
        })
        label(gameHud, comboStr, 0.32f, 0.06f, 0.082f, 800)
        val lifeLabel = if (games3D.gameOver) tr("GAME OVER — Tap Restart!", "গেম শেষ — রিস্টার্ট করুন") else "♥ ${games3D.lives}   ·   ${if (handSeen) "HAND KATANA ACTIVE" else "SWING / DRAG"}"
        label(gameHud, lifeLabel, 0f, -0.075f, 0.036f, 650)

        pillBtn(gameHud, tr("↻ Restart", "↻ রিস্টার্ট"), -0.22f, -0.18f, 0.34f, 0.082f, floatArrayOf(0.22f, 0.72f, 0.96f, 0.55f)) {
            games3D.start(m); lastGameHudKey = ""; buildGameHud()
        }
        pillBtn(gameHud, tr("✕ Exit VR Game", "✕ গেম থেকে বের হন"), 0.24f, -0.18f, 0.42f, 0.082f, floatArrayOf(0.88f, 0.22f, 0.22f, 0.60f)) {
            exit3DGame()
        }
    }

    // =====================================================================
    //  5. Zero-Shizuku WebView3D, Optional Shizuku AppWindow, PC Window
    // =====================================================================

    private fun openWebApp(url: String, title: String) {
        if (games3D.mode != VrGameMode.NONE) exit3DGame()
        // Reuse existing WebWindow3D if one is already open, or create a new floating 3D window!
        val existing = windows.filterIsInstance<WebWindow3D>().firstOrNull { !it.closed && it.title == title }
        if (existing != null) {
            existing.loadUrl(url)
            focused = existing
            activeSheet = Sheet.NONE
            syncVisibility()
            return
        }
        val w = WebWindow3D(context, host.webContainer(), url, title)
        w.size = if (cinemaActive) 1.50f else 1.24f
        windows.add(w)
        placeInFront(w, if (cinemaActive) 2.35f else 1.92f, if (cinemaActive) 7.5f else 6f)
        buildWindowFrame(w)
        focused = w
        activeSheet = Sheet.NONE
        syncVisibility()
    }

    private fun openInstalledApp(app: AppEntry) {
        if (!ShellClient.isReady()) {
            // Friendly zero-Shizuku fallback: web-enabled apps open in 3D WebWindow3D, others launch cleanly
            val webMap = mapOf(
                "youtube" to "https://m.youtube.com",
                "chrome" to "https://www.google.com",
                "facebook" to "https://m.facebook.com",
                "whatsapp" to "https://web.whatsapp.com",
                "instagram" to "https://www.instagram.com",
                "telegram" to "https://web.telegram.org",
            )
            val low = app.component.lowercase()
            val webUrl = webMap.entries.firstOrNull { low.contains(it.key) }?.value
            if (webUrl != null) {
                openWebApp(webUrl, app.label)
            } else {
                toast("Opening ${app.label} on phone (enable Shizuku for native 3D window)")
                host.launchOnPhone(app.component)
            }
            return
        }
        val win = AppWindow(app, app.landscape, shell)
        windows.add(win)
        placeInFront(win, 1.95f, 0.10f)
        buildWindowFrame(win)
        focused = win
        activeSheet = Sheet.NONE
        syncVisibility()
        host.openWindow(win)
    }

    private fun openPc() {
        if (pcHost.isEmpty()) {
            toast("Set your PC IP or 'usb' on the Start screen")
            return
        }
        if (pcWindow != null) return
        val w = PcWindow(pcHost, pcPort) { host.onGl(it) }
        pcWindow = w
        w.setActive(true)
        windows.add(w)
        placeInFront(w, 2.0f, 0.12f)
        buildWindowFrame(w)
        focused = w
        activeSheet = Sheet.NONE
        syncVisibility()
    }

    private fun placeInFront(w: Window3D, dist: Float, pitchOffsetDeg: Float) {
        val yaw = headYaw()
        w.distance = dist
        w.panel.targetYaw = yaw
        w.panel.targetPitch = pitchOffsetDeg
        Panel.direction(yaw, pitchOffsetDeg, tmp)
        for (i in 0..2) w.panel.targetPos[i] = eye[i] + tmp[i] * dist
        w.panel.settle()
        w.panel.visible = true
        w.pinned = true
    }

    private fun buildWindowFrame(w: Window3D): Unit = w.panel.rebuild {
        val ww = w.width
        val wh = w.height
        // Soft drop shadow
        w.panel.add(Element(0f, 0f, ww, wh, Shaders.SHADOW).apply {
            radius = 0.048f; z = -0.01f; color = floatArrayOf(0f, 0f, 0f, 0.55f)
        })
        // Live SurfaceTexture content quad (YouTube / Browser / Cinema / Shizuku App / PC Screen)
        w.panel.add(Element(0f, 0f, ww, wh, Shaders.IMAGE).apply {
            radius = 0.044f
            window = w
            blocks = true
        })

        // Top floating browser toolbar for WebWindow3D (EXACT match to Screenshot 3!)
        if (w is WebWindow3D) {
            val topY = wh * 0.5f + 0.068f
            w.panel.add(Element(0f, topY, ww, 0.105f, Shaders.GLASS).apply {
                radius = 0.052f; color = floatArrayOf(0.05f, 0.07f, 0.12f, 0.58f)
            })
            circleBtn(w.panel, Glyph.BACK, -ww * 0.5f + 0.068f, topY, 0.072f) { w.goBack() }
            circleBtn(w.panel, Glyph.RELOAD, -ww * 0.5f + 0.155f, topY, 0.072f) { w.reload() }
            label(w.panel, w.currentUrl.removePrefix("https://").removePrefix("http://").take(28), -0.02f, topY, 0.032f, 600, 18f)
            circleBtn(w.panel, Glyph.KEYBOARD, ww * 0.5f - 0.24f, topY, 0.072f) { focused = w; toggleKeyboard() }
            circleBtn(w.panel, Glyph.CINEMA, ww * 0.5f - 0.155f, topY, 0.072f) {
                environment.selectInstant(Environment.CINEMA_KIND)
                environment.overrideAnimMode = Shaders.ANIM_CINEMA
                environment.dim = 0.35f; environment.cinemaGlow = 0.85f
                w.size = (w.size * 1.25f).coerceAtMost(2.2f)
                buildWindowFrame(w)
            }
            circleBtn(w.panel, Glyph.ROTATE, ww * 0.5f - 0.068f, topY, 0.072f) { w.flip(true); buildWindowFrame(w) }
        }

        // Left side quick Zoom (+ / -) buttons (matching Screenshot 3!)
        val leftX = -ww * 0.5f - 0.075f
        circleBtn(w.panel, Glyph.PLUS, leftX, 0.11f, 0.082f, 0.26f) {
            w.size = (w.size * 1.16f).coerceAtMost(2.5f); buildWindowFrame(w)
        }
        circleBtn(w.panel, Glyph.MINUS, leftX, 0.0f, 0.082f, 0.26f) {
            w.size = (w.size * 0.86f).coerceAtLeast(0.55f); buildWindowFrame(w)
        }
        circleBtn(w.panel, Glyph.GRAB_HAND, leftX, -0.11f, 0.082f, 0.26f) {
            placeInFront(w, 1.95f, 0.12f)
        }

        // Bottom VisionOS ornament bar: Close ✕ + White Drag Grab Bar + Resize Corner
        val botY = -wh * 0.5f - 0.062f
        circleBtn(w.panel, Glyph.CLOSE, -0.26f, botY, 0.076f, 0.35f) {
            if (w === cinemaWin) exitCinemaHall() else close(w)
        }
        w.panel.add(Element(0f, botY, 0.34f, 0.028f, Shaders.SOLID).apply {
            radius = 0.014f; color = floatArrayOf(0.95f, 0.97f, 1f, 0.88f); grab = true; hitPad = 0.035f
        })
        circleBtn(w.panel, Glyph.FAR, 0.25f, botY, 0.072f, 0.20f) {
            w.distance = (w.distance + 0.45f).coerceAtMost(5.5f)
            placeInFront(w, w.distance, w.panel.targetPitch)
        }
        circleBtn(w.panel, Glyph.NEAR, 0.35f, botY, 0.072f, 0.20f) {
            w.distance = (w.distance - 0.45f).coerceAtLeast(0.85f)
            placeInFront(w, w.distance, w.panel.targetPitch)
        }
    }

    private fun gatherAll() {
        val yaw = headYaw()
        windows.forEachIndexed { idx, w ->
            val offset = (idx - (windows.size - 1) / 2f) * 32f
            w.panel.targetYaw = yaw + offset
            w.panel.targetPitch = 6f
            Panel.direction(w.panel.targetYaw, 6f, tmp)
            for (i in 0..2) w.panel.targetPos[i] = eye[i] + tmp[i] * w.distance
        }
        toast(tr("Windows gathered", "সব উইন্ডো সাজানো হয়েছে"))
    }

    // =====================================================================
    //  Wrist Palm Menu
    // =====================================================================

    private fun buildWrist() = wrist.rebuild {
        wrist.add(Element(0f, 0f, 0.78f, 0.145f, Shaders.GLASS).apply {
            radius = 0.072f; color = floatArrayOf(0.05f, 0.07f, 0.12f, 0.56f)
        })
        pillBtn(wrist, tr("Menu", "মেনু"), -0.27f, 0f, 0.18f, 0.088f) {
            dockVisible = true; activeSheet = Sheet.MORE; buildSheet(); syncVisibility(); wristUntil = 0L
        }
        pillBtn(wrist, tr("Places", "জায়গা"), -0.08f, 0f, 0.18f, 0.088f) {
            dockVisible = true; activeSheet = Sheet.PLACES; buildSheet(); syncVisibility(); wristUntil = 0L
        }
        pillBtn(wrist, tr("Recenter", "সেন্টার"), 0.12f, 0f, 0.20f, 0.088f) {
            host.recenter(); wristUntil = 0L
        }
        pillBtn(wrist, tr("Keys", "কীবোর্ড"), 0.30f, 0f, 0.14f, 0.088f) {
            toggleKeyboard(); wristUntil = 0L
        }
    }

    fun toggleKeyboard() {
        if (kb.visible) kb.close() else kb.open(headYaw())
    }

    private fun sendKeyToFocused(code: Int, meta: Int): Boolean {
        val f = focused
        if (f is WebWindow3D && !f.closed) {
            f.sendKey(code, meta)
            return true
        }
        if (f is AppWindow && !f.closed && f.displayId >= 0) {
            shell.call { it.key(f.displayId, KeyEvent.ACTION_DOWN, code, meta); it.key(f.displayId, KeyEvent.ACTION_UP, code, meta) }
            return true
        }
        if (activeSheet == Sheet.NOTES) {
            if (code == KeyEvent.KEYCODE_DEL) prefs.notesText = prefs.notesText.dropLast(1)
            else if (code == KeyEvent.KEYCODE_SPACE) prefs.notesText += " "
            else if (code == KeyEvent.KEYCODE_ENTER) prefs.notesText += "\n"
            else {
                val ch = KeyEvent(KeyEvent.ACTION_DOWN, code).getUnicodeChar(meta)
                if (ch in 32..126) prefs.notesText += ch.toChar()
            }
            buildSheet()
            return true
        }
        return false
    }

    private fun keyClick(kind: Int) {
        if (prefs.keySound) host.keySound(kind)
    }

    // =====================================================================
    //  Public Hooks called by VrActivity on GL thread
    // =====================================================================

    fun setApps(list: List<AppEntry>) {
        apps = list
        if (activeSheet == Sheet.APPS) buildSheet()
    }

    fun openWindows(): List<AppWindow> = windows.filterIsInstance<AppWindow>()

    fun close(w: Window3D) {
        if (w.closed) return
        w.closed = true
        w.panel.visible = false
        windows.remove(w)
        closing.add(w)
        if (w is AppWindow) host.closeWindow(w)
        if (w === pcWindow) pcWindow = null
        if (focused === w) focused = windows.lastOrNull()
    }

    fun closeAll() {
        ArrayList(windows).forEach(::close)
    }

    fun onDisplayRotated(displayId: Int) {
        windows.filterIsInstance<AppWindow>().firstOrNull { it.displayId == displayId }?.let { w ->
            if (w.flip(false)) buildWindowFrame(w)
        }
    }

    fun onShellReady() = Unit
    fun onPcPause() { pcWindow?.setActive(false) }
    fun onPcResume() { pcWindow?.setActive(true) }
    fun onVrPause() { cinemaWin?.pause() }
    fun onVrResume() { cinemaWin?.resume() }
    fun startLocate() = Unit
    fun startScan() = Unit
    fun resumeFind() = Unit
    fun cancelScan(msg: String) = toast(msg)

    fun recentered() {
        val y = headYaw()
        dock.targetYaw = y; sheet.targetYaw = y; cinemaBar.targetYaw = y; gameHud.targetYaw = y; recallPill.targetYaw = y
    }

    fun toast(message: String) {
        toastText = message
        toastUntil = SystemClock.uptimeMillis() + 3000L
        toast.rebuild {
            val t = text.text(message, 600, 26f)
            val h = 0.036f * t.height / TextPainter.PX
            val w = (h * t.width / t.height + 0.14f).coerceIn(0.36f, 1.35f)
            toast.add(Element(0f, 0f, w, h + 0.06f, Shaders.GLASS).apply {
                radius = (h + 0.06f) / 2f; color = floatArrayOf(0.05f, 0.08f, 0.14f, 0.65f)
            })
            label(toast, message, 0f, 0f, 0.036f, 600, 26f)
        }
        toast.visible = true
    }

    fun onHome() {
        if (games3D.mode != VrGameMode.NONE) exit3DGame()
        else if (cinemaActive) exitCinemaHall()
        else {
            dockVisible = true
            activeSheet = if (activeSheet == Sheet.NONE) Sheet.MORE else Sheet.NONE
            if (activeSheet != Sheet.NONE) buildSheet()
            syncVisibility()
        }
    }

    fun onBack() {
        when {
            games3D.mode != VrGameMode.NONE -> exit3DGame()
            kb.visible -> kb.close()
            activeSheet != Sheet.NONE -> { activeSheet = Sheet.NONE; syncVisibility() }
            cinemaActive -> exitCinemaHall()
            windows.isNotEmpty() -> {
                val f = focused
                if (f is WebWindow3D) f.goBack() else if (f != null) close(f)
            }
            else -> host.exit()
        }
    }

    fun onKey(action: Int, code: Int, meta: Int) {
        if (action == KeyEvent.ACTION_DOWN) sendKeyToFocused(code, meta)
    }

    fun onScroll(h: Float, v: Float) {
        val cur = hit?.element?.window ?: focused ?: return
        cur.scroll(0.5f, 0.5f, h, v)
    }

    fun setHead(position: FloatArray) = position.copyInto(eye)

    fun setRay(x: Float, y: Float, z: Float, active: Boolean) {
        ray[0] = x; ray[1] = y; ray[2] = z
        pointerActive = active
    }

    // =====================================================================
    //  Hand Tracking Input (feeds BOTH VisionOS UI AND Real 3D Katana Games!)
    // =====================================================================

    fun handAt(raw: FloatArray, close: Float, depth: Float, palm: Float) {
        raw.copyInto(tipTarget)
        closeness = close
        handDepth = depth
        if (!handSeen) {
            raw.copyInto(tips)
            handSeen = true
        }
        handFresh = true
        if (prefs.wristMenu && games3D.mode == VrGameMode.NONE && palm > 0.65f && close < 0.35f) {
            val now = SystemClock.uptimeMillis()
            if (palmSince == 0L) palmSince = now
            else if (now - palmSince > 480L && wristUntil < now) {
                wrist.targetYaw = headYaw()
                wrist.targetPitch = -8f
                wrist.settle()
                wristUntil = now + 5500L
            }
        } else {
            palmSince = 0L
        }
    }

    fun handPress() {
        handPressed = true
        if (games3D.mode == VrGameMode.NONE) press()
    }

    fun handRelease() {
        handPressed = false
        if (games3D.mode == VrGameMode.NONE) release()
    }

    fun handGone() {
        handSeen = false
        handFresh = false
        palmSince = 0L
        if (handPressed) handRelease()
    }

    fun pointWithHand(headM: FloatArray, dt: Float, stereo: Boolean, touching: Boolean) {
        headM.copyInto(headNow)
        headRay[0] = -headM[8]; headRay[1] = -headM[9]; headRay[2] = -headM[10]
        if (!handSeen || (!stereo && touching)) return

        val k = 1f - kotlin.math.exp(-dt * 24f)
        for (i in 0..9) tips[i] += (tipTarget[i] - tips[i]) * k

        // Use index fingertip (tips[2], tips[3]) for ultra-natural pointing & 3D Katana slashing!
        val tx = (tips[0] + tips[2]) * 0.5f
        val ty = (tips[1] + tips[3]) * 0.5f
        if (closeness < 0.38f) {
            aimAt[0] = tx; aimAt[1] = ty; aimTime = SystemClock.uptimeMillis()
        }
        val useX = if (games3D.mode != VrGameMode.NONE) tips[2] else if (closeness > 0.45f && SystemClock.uptimeMillis() - aimTime < 150L) aimAt[0] else tx
        val useY = if (games3D.mode != VrGameMode.NONE) tips[3] else if (closeness > 0.45f && SystemClock.uptimeMillis() - aimTime < 150L) aimAt[1] else ty

        if (prefs.handPointer || games3D.mode != VrGameMode.NONE) {
            val n = hypot(hypot(useX, useY), 1f)
            ray[0] = (headM[0] * useX + headM[4] * useY - headM[8]) / n
            ray[1] = (headM[1] * useX + headM[5] * useY - headM[9]) / n
            ray[2] = (headM[2] * useX + headM[6] * useY - headM[10]) / n
            pointerActive = true
        }
    }

    // =====================================================================
    //  Interaction: Press, Drag, Release & Gaze Dwell
    // =====================================================================

    fun press(): Boolean {
        val h = pick() ?: return false
        val el = h.element ?: return false
        isDown = true
        downAt = SystemClock.uptimeMillis()
        pressed = Hit(h.panel, el, h.x, h.y, h.t)
        el.press = 1f
        if (el.grab) {
            grabYaw = h.panel.targetYaw
            grabPitch = h.panel.targetPitch
            grabDistance = h.panel.dist
            pressYaw = rayYaw()
            pressPitch = rayPitch()
            depthAtPress = handDepth
            return true
        }
        el.window?.let { w ->
            focused = w
            val u = (h.x / w.width + 0.5f).coerceIn(0f, 1f)
            val v = (0.5f - h.y / w.height).coerceIn(0f, 1f)
            w.touchDown(u, v, handSeen)
            return true
        }
        return true
    }

    fun release() {
        val p = pressed
        pressed = null
        isDown = false
        if (p == null) return
        val el = p.element
        el?.press = 0f
        if (el == null || el.grab) return
        el.window?.let { w -> w.touchUp(); return }
        val held = SystemClock.uptimeMillis() - downAt
        if (held > 550L && el.onLong != null) el.onLong?.invoke()
        else el.onClick?.invoke()
    }

    private fun rayYaw() = Math.toDegrees(atan2(-ray[0].toDouble(), -ray[2].toDouble())).toFloat()
    private fun rayPitch() = Math.toDegrees(asin(ray[1].coerceIn(-1f, 1f).toDouble())).toFloat()
    private fun headYaw() = Math.toDegrees(atan2(headNow[8].toDouble(), headNow[10].toDouble())).toFloat()

    private fun syncVisibility() {
        val inGame = games3D.mode != VrGameMode.NONE
        dock.visible = dockVisible && !inGame && !cinemaActive
        sheet.visible = activeSheet != Sheet.NONE && !inGame
        cinemaBar.visible = cinemaActive && !inGame
        gameHud.visible = inGame
        recallPill.visible = !dockVisible && !inGame && !cinemaActive
    }

    // =====================================================================
    //  Per-Frame Update & Rendering
    // =====================================================================

    fun update(dt: Float) {
        val now = SystemClock.uptimeMillis()
        environment.update(dt)

        // Update 3D VR Games with live hand/pointer ray!
        if (games3D.mode != VrGameMode.NONE) {
            games3D.update(
                dt = dt,
                eye = eye,
                headM = headNow,
                rayDir = ray,
                handTracked = handSeen,
                handDepth = handDepth,
                pinchActive = handPressed || isDown,
            ) { finishedMode, finalScore ->
                when (finishedMode) {
                    VrGameMode.KOPA_KATANA -> if (finalScore > prefs.kopaBest) prefs.kopaBest = finalScore
                    VrGameMode.SPACE_BLASTER -> if (finalScore > prefs.blasterBest) prefs.blasterBest = finalScore
                    VrGameMode.SKY_FLIGHT -> if (finalScore > prefs.flightBest) prefs.flightBest = finalScore
                    VrGameMode.NEON_ARCHERY -> if (finalScore > prefs.archeryBest) prefs.archeryBest = finalScore
                    VrGameMode.NONE -> Unit
                }
            }
            val hudKey = "${games3D.score}|${games3D.combo}|${games3D.lives}|${games3D.gameOver}|$handSeen"
            if (hudKey != lastGameHudKey) {
                lastGameHudKey = hudKey
                buildGameHud()
            }
        }

        // Refresh dock telemetry once per second
        if (dock.visible) {
            val dk = "${timeFmt.format(Date())}|${host.liveFps() / 3}|$handSeen|${host.handLatencyMs() / 5}"
            if (dk != lastDockKey) {
                lastDockKey = dk
                buildDock()
            }
        }
        if (cinemaBar.visible && cinemaWin?.isPlaying == true && (now / 1000L) != ((now - 18L) / 1000L)) {
            buildCinemaBar()
        }

        // Keep dock / sheet smoothly following major head turns (VisionOS loose tether)
        val hy = headYaw()
        fun followLoose(p: Panel, maxDrift: Float) {
            val diff = (((hy - p.targetYaw + 540f) % 360f + 360f) % 360f - 180f)
            if (abs(diff) > maxDrift && !(isDown && pressed?.panel === p)) {
                p.targetYaw = hy
            }
        }
        followLoose(dock, 48f)
        followLoose(sheet, 52f)
        followLoose(cinemaBar, 52f)
        followLoose(gameHud, 36f)
        followLoose(recallPill, 42f)
        toast.targetYaw = hy
        toast.visible = now < toastUntil
        wrist.visible = now < wristUntil

        syncVisibility()

        // Active drag on floating grab bars or windows
        val pr = pressed
        if (isDown && pr != null) {
            val el = pr.element
            if (el != null && el.grab) {
                val dy = rayYaw() - pressYaw
                val dp = rayPitch() - pressPitch
                pr.panel.targetYaw = grabYaw + dy
                pr.panel.targetPitch = (grabPitch + dp).coerceIn(-45f, 45f)
                if (pr.panel.free) {
                    val newDist = (grabDistance + (handDepth - depthAtPress) * 2.5f).coerceIn(0.85f, 4.5f)
                    Panel.direction(pr.panel.targetYaw, pr.panel.targetPitch, tmp)
                    for (i in 0..2) pr.panel.targetPos[i] = eye[i] + tmp[i] * newDist
                }
            } else if (el?.window != null && pr.panel.intersect(eye, ray, tmp)) {
                val w = el.window!!
                val u = (tmp[0] / w.width + 0.5f).coerceIn(0f, 1f)
                val v = (0.5f - tmp[1] / w.height).coerceIn(0f, 1f)
                w.touchMove(u, v)
            }
        }

        // Update all open & closing 3D windows
        for (i in windows.indices) {
            val w = windows[i]
            w.updateTexture()
            w.panel.visible = games3D.mode == VrGameMode.NONE
            w.panel.update(1f - kotlin.math.exp(-dt * 12f), eye, dt)
        }
        val cIt = closing.iterator()
        while (cIt.hasNext()) {
            val w = cIt.next()
            w.panel.update(1f - kotlin.math.exp(-dt * 14f), eye, dt)
            if (w.panel.alpha < 0.02f) {
                w.releaseTexture()
                cIt.remove()
            }
        }

        val ease = 1f - kotlin.math.exp(-dt * 12f)
        for (p in allUiPanels) p.update(ease, eye, dt)
        val kbHeld = if (isDown && pressed?.panel === kb.panel) pressed?.element else null
        val kbGrab = kbHeld?.grab == true
        kb.update(dt, ease, eye, kbHeld, kbGrab, headYaw(), thermal.level)

        // Pick hovered element & drive smooth VisionOS hover animations + optional gaze dwell click
        hit = pick()
        val curEl = hit?.element
        if (kb.visible) {
            val kbNear = hit?.panel === kb.panel
            kb.updateHover(dt, kbNear, hit?.x ?: 0f, hit?.y ?: 0f, if (kbNear) curEl else null, kbHeld, thermal.level)
        }
        for (p in activePanels()) {
            if (p === kb.panel) continue
            for (el in p.elements) {
                val targetHover = if (el === curEl) 1f else 0f
                el.hover += (targetHover - el.hover) * (1f - kotlin.math.exp(-dt * 16f))
            }
        }

        // Gaze dwell click (Headset Stereo VR mode only, after startup/sheet grace period)
        if (prefs.stereo && prefs.dwell && now >= dwellBlockedUntil && pointerActive && !isDown && curEl != null && curEl.onClick != null && !handSeen) {
            if (curEl !== dwellElement) {
                dwellElement = curEl; dwell = 0f; dwellSpent = false; ray.copyInto(dwellRay)
            } else if (!dwellSpent) {
                dwell = (dwell + dt / 1.05f).coerceAtMost(1f)
                if (dwell >= 1f) {
                    dwellSpent = true
                    curEl.onClick?.invoke()
                }
            }
        } else {
            dwell = 0f; dwellElement = null; dwellSpent = false
        }
    }

    private fun activePanels(): List<Panel> {
        panelList.clear()
        for (w in windows) if (w.panel.alpha > 0.01f) panelList.add(w.panel)
        for (w in closing) if (w.panel.alpha > 0.01f) panelList.add(w.panel)
        for (p in allUiPanels) if (p.alpha > 0.01f) panelList.add(p)
        if (kb.panel.alpha > 0.01f) panelList.add(kb.panel)
        return panelList
    }

    private fun pick(): Hit? {
        if (!pointerActive) return null
        var bestT = Float.MAX_VALUE
        var bestPanel: Panel? = null
        var bestEl: Element? = null
        var bestX = 0f
        var bestY = 0f
        for (p in activePanels()) {
            if (!p.visible || p.alpha < 0.35f) continue
            if (!p.intersect(eye, ray, tmp)) continue
            val t = tmp[2]
            if (t >= bestT) continue
            var matched: Element? = null
            for (i in p.elements.size - 1 downTo 0) {
                val e = p.elements[i]
                if (!e.interactive && !e.blocks) continue
                val hw = e.w * 0.5f + e.hitPad
                val hh = e.h * 0.5f + e.hitPad
                if (abs(tmp[0] - e.x) <= hw && abs(tmp[1] - e.y) <= hh) {
                    matched = e
                    break
                }
            }
            if (matched != null) {
                bestT = t; bestPanel = p; bestEl = matched; bestX = tmp[0]; bestY = tmp[1]
            }
        }
        return bestPanel?.let {
            hitBuf.panel = it; hitBuf.element = bestEl; hitBuf.x = bestX; hitBuf.y = bestY; hitBuf.t = bestT
            hitBuf
        }
    }

    fun draw(head: FloatArray, viewProj: FloatArray, tans: FloatArray) {
        // 1. Draw Animated Photorealistic 360° Environment / Luxury Cinema Hall / Camera Passthrough
        environment.draw(head, tans, viewProj, eye)

        // 2. Draw Real Stereo 3D VR Games (with 16-bit depth testing & metallic lighting!)
        if (games3D.mode != VrGameMode.NONE) {
            games3D.draw(viewProj, eye)
        }

        // 3. Draw All Curved VisionOS Frosted-Glass Floating Panels, Windows & Reticle
        Matrix.transposeM(headInv, 0, head, 0)
        glEnable(GL_BLEND)
        glBlendFuncSeparate(GL_SRC_ALPHA, GL_ONE_MINUS_SRC_ALPHA, GL_ONE, GL_ONE_MINUS_SRC_ALPHA)
        curProgram = 0; curTex1 = -1; curTex1Ext = false

        val envTex = environment.texture
        val camFlag = if (environment.isCamera) 1 else if (environment.realWorld) 2 else 0
        for (p in drawPrograms) {
            p.use()
            Gl.bind(0, envTex)
            glUniform1i(p["uEnv"], 0)
            glUniformMatrix4fv(p["uViewProj"], 1, false, viewProj, 0)
            glUniformMatrix4fv(p["uHeadInv"], 1, false, headInv, 0)
            glUniform3fv(p["uEye"], 1, eye, 0)
            glUniform1f(p["uFade"], environment.fade)
            glUniform1i(p["uCamera"], camFlag)
            glUniform2f(p["uCamTan"], Environment.CAM_TAN_X, Environment.CAM_TAN_Y)
            glUniform1i(p["uTex"], 1)
        }

        // Sort panels back-to-front so glass translucency composites cleanly
        val list = activePanels().sortedByDescending { p ->
            val dx = p.matrix[12] - eye[0]; val dy = p.matrix[13] - eye[1]; val dz = p.matrix[14] - eye[2]
            dx * dx + dy * dy + dz * dz
        }
        for (p in list) drawPanel(p)

        // Draw Gaze/Hand Pointer Reticle Dot & Dwell Ring (hidden during Kopa sword swing so katana feels pure)
        if (pointerActive && (games3D.mode == VrGameMode.NONE || hit?.element != null)) {
            drawReticle(viewProj)
        }
    }

    private fun drawPanel(p: Panel) {
        val hovered = hit?.takeIf { it.panel === p }
        for (i in p.elements.indices) {
            val e = p.elements[i]
            val ext = e.window != null
            val prog = if (ext) quadExternal else quad
            if (curProgram != prog.id) {
                prog.use(); curProgram = prog.id
            }
            val ex = if (!e.xTarget.isNaN()) e.xNow else e.x
            val liftZ = e.z + e.lift * e.hover
            val scaleAdd = 1f + e.grow * e.hover
            Matrix.translateM(model, 0, p.matrix, 0, ex, e.y + e.rise, liftZ)
            glUniformMatrix4fv(prog["uModel"], 1, false, model, 0)
            glUniform1i(prog["uMode"], e.mode)
            glUniform2f(prog["uSize"], e.w * scaleAdd, e.h * scaleAdd)
            glUniform1f(prog["uRadius"], e.radius * scaleAdd)
            glUniform1f(prog["uAlpha"], p.alpha * e.alpha * e.appear * e.fade)
            glUniform1f(prog["uHover"], e.hover)
            glUniform1f(prog["uParam"], if (e.mode == Shaders.KEYCAP) e.press else e.fx)
            glUniform1f(prog["uPad"], if (e.mode == Shaders.SHADOW) 0.06f else 0f)
            glUniform4fv(prog["uColor"], 1, e.color, 0)
            glUniform2f(prog["uHit"], if (hovered != null) hovered.x - ex else 0f, if (hovered != null) hovered.y - e.y else 0f)

            val texId = e.window?.tex ?: e.tex
            val texMat = e.window?.texMatrix ?: identity
            glUniformMatrix4fv(prog["uTexM"], 1, false, texMat, 0)
            if (texId != 0 && (curTex1 != texId || curTex1Ext != ext)) {
                Gl.bind(1, texId, if (ext) GLES11Ext.GL_TEXTURE_EXTERNAL_OES else GL_TEXTURE_2D)
                curTex1 = texId; curTex1Ext = ext
            }
            drawUnit()

            if (e.front != 0) {
                Matrix.translateM(model, 0, p.matrix, 0, ex, e.y + e.rise, liftZ + 0.012f * e.hover + 0.004f)
                glUniformMatrix4fv(prog["uModel"], 1, false, model, 0)
                Gl.bind(1, e.front, GL_TEXTURE_2D)
                curTex1 = e.front; curTex1Ext = false
                drawUnit()
            }
        }
    }

    private fun drawReticle(viewProj: FloatArray) {
        val dist = (hit?.t ?: 1.75f) - 0.02f
        val px = eye[0] + ray[0] * dist
        val py = eye[1] + ray[1] * dist
        val pz = eye[2] + ray[2] * dist
        Matrix.setIdentityM(model, 0)
        Matrix.translateM(model, 0, px, py, pz)
        Matrix.rotateM(model, 0, rayYaw(), 0f, 1f, 0f)
        Matrix.rotateM(model, 0, rayPitch(), 1f, 0f, 0f)

        quad.use(); curProgram = quad.id
        glUniformMatrix4fv(quad["uModel"], 1, false, model, 0)
        glUniformMatrix4fv(quad["uViewProj"], 1, false, viewProj, 0)
        val dotSz = if (dwell > 0.02f) 0.064f else if (isDown || handPressed) 0.024f else 0.032f
        glUniform1i(quad["uMode"], if (dwell > 0.02f) Shaders.RING else Shaders.SOLID)
        glUniform2f(quad["uSize"], dotSz, dotSz)
        glUniform1f(quad["uRadius"], dotSz * 0.5f)
        glUniform1f(quad["uAlpha"], 0.95f)
        glUniform1f(quad["uHover"], 0f)
        glUniform1f(quad["uParam"], dwell)
        glUniform1f(quad["uPad"], 0f)
        if (handPressed || isDown) glUniform4f(quad["uColor"], 0.14f, 0.92f, 0.54f, 1f)
        else if (handSeen) glUniform4f(quad["uColor"], 0.24f, 0.78f, 1f, 0.95f)
        else glUniform4f(quad["uColor"], 1f, 1f, 1f, 0.92f)
        drawUnit()
    }

    private fun drawUnit() {
        glBindBuffer(GL_ARRAY_BUFFER, unit)
        glEnableVertexAttribArray(0)
        glVertexAttribPointer(0, 2, GL_FLOAT, false, 0, 0)
        glDrawArrays(GL_TRIANGLE_STRIP, 0, 4)
    }

    fun destroy() {
        closeAll()
        gameAudio.release()
    }
}
