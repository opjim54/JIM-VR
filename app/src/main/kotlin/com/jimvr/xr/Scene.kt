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
        fun sensorModeLabel(): String
        fun handGestureLabel(): String
        fun openInChrome(url: String)
        fun exit()
        fun onGl(block: () -> Unit)
    }

    private enum class Sheet { NONE, MORE, PLACES, GAMES, COASTER, HORROR, WEBXR, PERF, APPS, SETTINGS, LENS, CALC, NOTES, CLOCK, ABOUT, PC }
    private enum class SettingsTab(val labelEn: String, val labelBn: String) {
        DISPLAY("Display", "ডিসপ্লে"),
        VR("VR", "ভিআর"),
        HANDS("Hands", "হাত"),
        VIDEO("Video", "ভিডিও"),
        BROWSER("Browser", "ব্রাউজার"),
        PERF("Perf", "স্পিড"),
    }

    private val quad = Program(Shaders.QUAD_V, Shaders.quadF(false))
    private val quadExternal = Program(Shaders.QUAD_V, Shaders.quadF(true))
    private val unit = Gl.buffer(floatArrayOf(-.5f, -.5f, .5f, -.5f, -.5f, .5f, .5f, .5f))
    val environment = Environment(::drawUnit, context.applicationContext.assets)
    private val text = TextPainter(context)
    val gameAudio = GameAudio().also { it.enabled = prefs.keySound }
    val perfStats = PerfStats()
    val games3D = VrGames3D(gameAudio, perfStats)
    private val kb = Keyboard(text, ::sendKeyToFocused, ::keyClick, ::toast)

    // Core floating 3D glass panels
    private val dock = Panel(pitch = -19.5f, dist = 1.72f).apply { pop = true; visible = true }
    private val sheet = Panel(pitch = 4.0f, dist = 2.02f).apply { pop = true }
    private val cinemaBar = Panel(pitch = -20.5f, dist = 1.72f).apply { pop = true }
    private val gameHud = Panel(pitch = 20f, dist = 2.05f).apply { pop = true }
    private val recallPill = Panel(pitch = -24f, dist = 1.55f).apply { pop = true }
    private val toast = Panel(pitch = -10f, dist = 1.45f).apply { pop = true }
    private val wrist = Panel(dist = 1.18f).apply { pop = true }

    private val allUiPanels = arrayOf(sheet, dock, cinemaBar, gameHud, recallPill, toast, wrist)
    private val drawPrograms = arrayOf(quad, quadExternal)
    private val panelList = ArrayList<Panel>(16)

    // State
    private var activeSheet = Sheet.MORE
    private var activeSettingsTab = SettingsTab.DISPLAY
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
    private var resizeWin: Window3D? = null
    private var resizeStartSize = 1f
    private var resizeStartYaw = 0f
    private var vrVideoWin: Window3D? = null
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
        syncVisualSettings()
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
        // Live clock + FPS + ms/frame + Download Size telemetry on the left!
        val nowTime = timeFmt.format(Date())
        val fps = perfStats.fps
        val msStr = String.format(Locale.US, "%.1fms", perfStats.frameMs)
        val mbStr = String.format(Locale.US, "%.1fMB", perfStats.apkDownloadMb)
        val statLine = if (prefs.perfHud) "$fps fps · $msStr · $mbStr" else if (handSeen) "$fps fps · hand ${host.handLatencyMs()}ms" else "$fps fps · ${if (prefs.stereo) "VR" else "360°"}"
        label(dock, nowTime, -0.52f, 0.032f, 0.040f, 700, 9f)
        label(dock, statLine, -0.52f, -0.040f, 0.022f, 550, 18f, alpha = 0.85f)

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
        dwellBlockedUntil = SystemClock.uptimeMillis() + 1400L
        if (activeSheet != Sheet.NONE) buildSheet()
        syncVisibility()
    }

    private fun buildSheet(): Unit = sheet.rebuild {
        when (activeSheet) {
            Sheet.NONE -> Unit
            Sheet.MORE -> buildMoreSheet()
            Sheet.PLACES -> buildPlacesSheet()
            Sheet.GAMES -> buildGamesSheet()
            Sheet.COASTER -> buildCoasterSheet()
            Sheet.HORROR -> buildHorrorSheet()
            Sheet.WEBXR -> buildWebXrSheet()
            Sheet.PERF -> buildPerfSheet()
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

    /** Premium VisionOS / Meta Quest floating "More" 3x6 app launcher panel! */
    private fun buildMoreSheet() {
        val w = 1.56f
        val h = 1.04f
        sheet.add(Element(0f, 0f, w, h, Shaders.GLASS).apply {
            radius = 0.095f
            color = floatArrayOf(0.05f, 0.07f, 0.12f, 0.52f)
        })
        label(sheet, tr("JIM-VR Hub", "JIM-VR মেনু"), -w * 0.5f + 0.24f, h * 0.5f - 0.075f, 0.048f, 700)
        circleBtn(sheet, Glyph.CLOSE, w * 0.5f - 0.085f, h * 0.5f - 0.075f, 0.072f) {
            activeSheet = Sheet.NONE; syncVisibility()
        }

        val tiles = listOf(
            Triple(DockIcon.PLACES, tr("4K Places", "৪কে জায়গা")) { activeSheet = Sheet.PLACES; buildSheet(); syncVisibility() },
            Triple(DockIcon.GAMES_3D, tr("3D Games", "থ্রিডি গেম")) { activeSheet = Sheet.GAMES; buildSheet(); syncVisibility() },
            Triple(DockIcon.CINEMA, tr("IMAX Cinema", "সিনেমা হল")) { enterCinemaHall() },
            Triple(DockIcon.HORROR, tr("VR Horror", "ভিআর হরর")) { activeSheet = Sheet.HORROR; buildSheet(); syncVisibility() },
            Triple(DockIcon.COASTER, tr("Coaster 3D", "রোলার কোস্টার")) { activeSheet = Sheet.COASTER; buildSheet(); syncVisibility() },
            Triple(DockIcon.BOWLING, tr("Bowling 3D", "বোলিং থ্রিডি")) { start3DGame(VrGameMode.BOWLING_3D) },

            Triple(DockIcon.WEBXR, tr("WebXR VR", "ওয়েব-এক্সআর")) { activeSheet = Sheet.WEBXR; buildSheet(); syncVisibility() },
            Triple(DockIcon.PERF, tr("GPU Lab", "পারফরম্যান্স")) { activeSheet = Sheet.PERF; buildSheet(); syncVisibility() },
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
            Triple(DockIcon.APPS, tr("Phone Apps", "ফোন অ্যাপ")) { activeSheet = Sheet.APPS; buildSheet(); syncVisibility() },
            Triple(DockIcon.ABOUT, tr("About", "সম্পর্কে")) { activeSheet = Sheet.ABOUT; buildSheet(); syncVisibility() },
        )

        val cols = 6
        val spacingX = 0.232f
        val startX = -spacingX * 2.5f
        tiles.forEachIndexed { idx, (icon, title, action) ->
            val col = idx % cols
            val row = idx / cols
            val x = startX + col * spacingX
            val y = 0.27f - row * 0.232f
            squircleTile(sheet, icon, title, x, y, 0.130f, 0.026f, action)
        }

        // Bottom 4 rounded VisionOS action pills (Recenter, Tidy Up, Settings, Leave)
        val btnY = -h * 0.5f + 0.082f
        val btnW = 0.31f
        val btnH = 0.084f
        pillBtn(sheet, tr("◎ Recenter", "◎ সেন্টার"), -0.52f, btnY, btnW, btnH) { host.recenter(); toast(tr("View Recentered", "ভিউ সেন্টার হয়েছে")) }
        pillBtn(sheet, tr("⊞ Tidy Up", "⊞ সাজান"), -0.175f, btnY, btnW, btnH) { gatherAll() }
        pillBtn(sheet, tr("⚙ Settings", "⚙ সেটিংস"), 0.175f, btnY, btnW, btnH) { activeSheet = Sheet.SETTINGS; buildSheet(); syncVisibility() }
        pillBtn(sheet, tr("↪ Leave", "↪ প্রস্থান"), 0.52f, btnY, btnW, btnH, floatArrayOf(0.88f, 0.22f, 0.22f, 0.42f)) { host.exit() }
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

    /** Real Stereo 3D PBR VR Games & Rides (6 Full 3D Experiences!). */
    private fun buildGamesSheet() {
        val w = 1.66f
        val h = 0.94f
        sheet.add(Element(0f, 0f, w, h, Shaders.GLASS).apply {
            radius = 0.095f
            color = floatArrayOf(0.05f, 0.07f, 0.12f, 0.54f)
        })
        label(sheet, tr("JIM-VR 3D Games & Rides (PBR + Hand Tracked)", "JIM-VR থ্রিডি গেম ও রোলার কোস্টার"), -0.12f, h * 0.5f - 0.075f, 0.042f, 700)
        circleBtn(sheet, Glyph.CLOSE, w * 0.5f - 0.085f, h * 0.5f - 0.075f, 0.072f) {
            activeSheet = Sheet.NONE; syncVisibility()
        }

        data class GCard(val mode: VrGameMode, val nameEn: String, val nameBn: String, val descEn: String, val best: Int, val color: FloatArray)
        val cards = listOf(
            GCard(VrGameMode.KOPA_KATANA, "Kopa Katana 3D", "কোপা কাতানা", "Neon Dojo Beat-Cubes rush at you!", prefs.kopaBest, floatArrayOf(0.96f, 0.38f, 0.14f, 0.48f)),
            GCard(VrGameMode.BOWLING_3D, "Cosmic Bowling 3D", "বোলিং থ্রিডি", "Reflective wood lane & 10 real pins!", prefs.bowlingBest, floatArrayOf(0.62f, 0.26f, 0.96f, 0.48f)),
            GCard(VrGameMode.ROLLER_COASTER, "Coaster VR (8 Worlds)", "রোলার কোস্টার (৮ জগৎ)", "Pick Mountain, Snow, Space & more!", prefs.coasterBest, floatArrayOf(0.08f, 0.72f, 0.92f, 0.48f)),
            GCard(VrGameMode.SPACE_BLASTER, "Space Blaster 3D", "স্পেস ব্লাস্টার", "Blast 3D metallic asteroids in space", prefs.blasterBest, floatArrayOf(0.22f, 0.52f, 0.98f, 0.46f)),
            GCard(VrGameMode.SKY_FLIGHT, "Sky Ring Flight 3D", "স্কাই রিং ফ্লাইট", "Fly through golden 3D octagonal rings", prefs.flightBest, floatArrayOf(0.95f, 0.72f, 0.14f, 0.46f)),
            GCard(VrGameMode.NEON_ARCHERY, "Neon Archery 3D", "নিয়ন তীরন্দাজি", "Draw 3D bow & hit moving bullseyes", prefs.archeryBest, floatArrayOf(0.16f, 0.85f, 0.52f, 0.46f)),
        )

        cards.forEachIndexed { i, g ->
            val col = i % 3
            val row = i / 3
            val cx = (-1 + col) * 0.51f
            val cy = 0.14f - row * 0.34f
            sheet.add(Element(cx, cy, 0.465f, 0.285f, Shaders.SOLID).apply {
                radius = 0.044f; z = 0.005f; color = g.color; lift = 0.045f
                onClick = {
                    if (g.mode == VrGameMode.ROLLER_COASTER) {
                        activeSheet = Sheet.COASTER; buildSheet(); syncVisibility()
                    } else {
                        start3DGame(g.mode)
                    }
                }
            })
            label(sheet, if (prefs.bangla) g.nameBn else g.nameEn, cx, cy + 0.072f, 0.036f, 700, 14f)
            label(sheet, g.descEn, cx, cy - 0.005f, 0.024f, 500, 18f, alpha = 0.90f)
            label(sheet, "Best: ${g.best}  •  ▶ PLAY", cx, cy - 0.082f, 0.026f, 700)
        }
    }

    /** 8-World First-Person Roller Coaster VR Selector with Comfort & Speed controls! */
    private fun buildCoasterSheet() {
        val w = 1.66f; val h = 0.98f
        sheet.add(Element(0f, 0f, w, h, Shaders.GLASS).apply {
            radius = 0.095f; color = floatArrayOf(0.04f, 0.08f, 0.14f, 0.62f)
        })
        label(sheet, tr("Roller Coaster VR — 8 Worlds", "রোলার কোস্টার ভিআর — ৮টি জগৎ"), -0.14f, h * 0.5f - 0.072f, 0.044f, 700)
        circleBtn(sheet, Glyph.CLOSE, w * 0.5f - 0.08f, h * 0.5f - 0.072f, 0.070f) { activeSheet = Sheet.NONE; syncVisibility() }

        CoasterWorld.entries.forEachIndexed { idx, cw ->
            val col = idx % 4
            val row = idx / 4
            val cx = (-1.5f + col) * 0.38f
            val cy = 0.16f - row * 0.28f
            val selected = prefs.coasterWorld == cw.index
            val envIdx = Environment.PHOTO_BASE + Environment.PLACES.indexOfFirst { it.id == cw.envId }.coerceAtLeast(0)
            if (selected) {
                sheet.add(Element(cx, cy + 0.02f, 0.352f, 0.205f, Shaders.SOLID).apply {
                    radius = 0.040f; z = 0.004f; color = floatArrayOf(0.18f, 0.85f, 1.0f, 0.95f)
                })
            }
            sheet.add(Element(cx, cy + 0.02f, 0.335f, 0.19f, Shaders.IMAGE).apply {
                tex = thumbnails[envIdx]; radius = 0.036f; z = 0.008f; lift = 0.045f
                onClick = {
                    gameAudio.play(GameAudio.Sfx.CLICK)
                    prefs.coasterWorld = cw.index
                    games3D.coasterWorld = cw
                    start3DGame(VrGameMode.ROLLER_COASTER)
                }
            })
            label(sheet, if (prefs.bangla) cw.nameBn else cw.nameEn, cx, cy - 0.105f, 0.025f, if (selected) 700 else 550, 14f)
        }

        val botY = -h * 0.5f + 0.088f
        val vigCol = if (prefs.coasterComfortVignette) floatArrayOf(0.14f, 0.80f, 0.45f, 0.78f) else floatArrayOf(1f, 1f, 1f, 0.18f)
        pillBtn(sheet, tr("Comfort: ${if (prefs.coasterComfortVignette) "ON" else "OFF"}", "কমফোর্ট: ${if (prefs.coasterComfortVignette) "ON" else "OFF"}"), -0.46f, botY, 0.34f, 0.078f, vigCol) {
            prefs.coasterComfortVignette = !prefs.coasterComfortVignette; syncVisualSettings(); buildSheet()
        }
        pillBtn(sheet, tr("Speed: ${prefs.coasterSpeedScale}%", "গতি: ${prefs.coasterSpeedScale}%"), 0f, botY, 0.30f, 0.078f) {
            prefs.coasterSpeedScale = when (prefs.coasterSpeedScale) { 60 -> 80; 80 -> 100; 100 -> 120; 120 -> 140; else -> 60 }
            syncVisualSettings(); buildSheet()
        }
        pillBtn(sheet, tr("▶ Ride Now", "▶ চড়ুন"), 0.46f, botY, 0.34f, 0.078f, floatArrayOf(0.08f, 0.72f, 0.94f, 0.82f)) {
            games3D.coasterWorld = CoasterWorld.fromIndex(prefs.coasterWorld)
            start3DGame(VrGameMode.ROLLER_COASTER)
        }
    }

    /** Dedicated VR Horror Section (3 Terrifying 4K 360° + 3D Flashlight & Shadow Entity Experiences!). */
    private fun buildHorrorSheet() {
        val w = 1.56f; val h = 0.82f
        sheet.add(Element(0f, 0f, w, h, Shaders.GLASS).apply {
            radius = 0.095f; color = floatArrayOf(0.12f, 0.03f, 0.04f, 0.64f)
        })
        label(sheet, tr("VR Horror Experiences (360° Flashlight)", "ভিআর হরর জোন (৩৬০° ফ্ল্যাশলাইট)"), -0.10f, h * 0.5f - 0.08f, 0.044f, 700)
        circleBtn(sheet, Glyph.CLOSE, w * 0.5f - 0.085f, h * 0.5f - 0.08f, 0.072f) { activeSheet = Sheet.NONE; syncVisibility() }

        val items = listOf(
            Triple(VrGameMode.HORROR_ASYLUM, tr("Haunted Asylum", "ভৌতিক হাসপাতাল"), Environment.HORROR_ASYLUM_KIND),
            Triple(VrGameMode.HORROR_MANSION, tr("Haunted Mansion", "ভৌতিক প্রাসাদ"), Environment.HORROR_MANSION_KIND),
            Triple(VrGameMode.HORROR_FOREST, tr("Cursed Forest", "অভিশপ্ত বন"), Environment.HORROR_FOREST_KIND),
        )
        items.forEachIndexed { idx, (mode, title, kind) ->
            val cx = (-1 + idx) * 0.48f
            val cy = 0.02f
            sheet.add(Element(cx, cy + 0.04f, 0.42f, 0.30f, Shaders.IMAGE).apply {
                tex = thumbnails[kind]; radius = 0.040f; z = 0.008f; lift = 0.05f
                onClick = { start3DGame(mode) }
            })
            label(sheet, title, cx, cy - 0.16f, 0.034f, 700)
            pillBtn(sheet, tr("▶ Enter Horror", "▶ প্রবেশ করুন"), cx, cy - 0.255f, 0.34f, 0.074f, floatArrayOf(0.86f, 0.14f, 0.16f, 0.72f)) {
                start3DGame(mode)
            }
        }
    }

    /** WebXR & Immersive 360°/180° VR Video Portal Hub with honest WebXR status & Chrome native handoff! */
    private fun buildWebXrSheet() {
        val w = 1.62f; val h = 0.96f
        sheet.add(Element(0f, 0f, w, h, Shaders.GLASS).apply {
            radius = 0.095f; color = floatArrayOf(0.04f, 0.08f, 0.14f, 0.62f)
        })
        label(sheet, tr("WebXR & 360°/180° VR Browser", "ওয়েব-এক্সআর ও ৩৬০°/১৮০° ব্রাউজার"), -0.14f, h * 0.5f - 0.072f, 0.042f, 700)
        circleBtn(sheet, Glyph.CLOSE, w * 0.5f - 0.085f, h * 0.5f - 0.072f, 0.070f) { activeSheet = Sheet.NONE; syncVisibility() }

        val webWin = windows.filterIsInstance<WebWindow3D>().firstOrNull { !it.closed }
        val statusText = webWin?.xrStatus?.summaryBadge()
            ?: "WebView: No Native OpenXR  •  Use Chrome button for native immersive-vr"
        label(sheet, statusText, 0f, 0.30f, 0.025f, 600, 52f, alpha = 0.92f)

        val portals = listOf(
            Triple("WebXR Index", "https://immersive-web.github.io/webxr-samples/", floatArrayOf(0.14f, 0.78f, 0.62f, 0.62f)),
            Triple("Immersive VR Sample", "https://immersive-web.github.io/webxr-samples/immersive-vr-session.html", floatArrayOf(0.12f, 0.64f, 0.95f, 0.62f)),
            Triple("360° Stereo Photos", "https://immersive-web.github.io/webxr-samples/360-photos.html", floatArrayOf(0.62f, 0.32f, 0.95f, 0.60f)),
            Triple("Stereo Video Sample", "https://immersive-web.github.io/webxr-samples/stereo-video.html", floatArrayOf(0.92f, 0.54f, 0.16f, 0.60f)),
            Triple("Hand Tracking Sample", "https://immersive-web.github.io/webxr-samples/immersive-hands.html", floatArrayOf(0.16f, 0.80f, 0.44f, 0.58f)),
            Triple("YouTube 360° VR", "https://m.youtube.com/results?search_query=4k+360+vr+video", floatArrayOf(0.92f, 0.18f, 0.20f, 0.62f)),
        )
        portals.forEachIndexed { idx, (name, url, col) ->
            val colIdx = idx % 3
            val rowIdx = idx / 3
            val cx = (-1 + colIdx) * 0.49f
            val cy = 0.12f - rowIdx * 0.19f
            pillBtn(sheet, name, cx, cy, 0.45f, 0.135f, col) { openWebApp(url, name) }
        }

        val botY = -0.26f
        pillBtn(sheet, tr("Open Active in Chrome (WebXR)", "Chrome-এ খুলুন (Native WebXR)"), -0.34f, botY, 0.64f, 0.090f, floatArrayOf(0.12f, 0.56f, 0.96f, 0.78f)) {
            val targetUrl = webWin?.currentUrl ?: prefs.browserHomeUrl
            host.openInChrome(targetUrl)
            toast("Opening in Chrome for native WebXR")
        }
        pillBtn(sheet, tr("YouTube VR180", "YouTube VR180"), 0.36f, botY, 0.44f, 0.090f, floatArrayOf(0.88f, 0.22f, 0.24f, 0.68f)) {
            openWebApp("https://m.youtube.com/results?search_query=vr180+4k+video", "YouTube VR180")
        }
        label(sheet, tr("Tip: Tap '360°' on any window toolbar to wrap live video around you (Mono / SBS / TB)!", "টিপস: যেকোনো ভিডিও উইন্ডোর '360°' বাটনে চাপলে ভিডিওর ভেতরে চলে যাবেন (Mono / SBS / TB)!"), 0f, -0.39f, 0.024f, 550, 56f, alpha = 0.88f)
    }

    /** Live 10-Stage GPU Optimization & Real-Time Performance Benchmark Lab! */
    private fun buildPerfSheet() {
        val w = 1.60f; val h = 0.96f
        sheet.add(Element(0f, 0f, w, h, Shaders.GLASS).apply {
            radius = 0.095f; color = floatArrayOf(0.03f, 0.09f, 0.08f, 0.62f)
        })
        label(sheet, "JIM-VR 10-Stage 3D Engine & Live Benchmark", -0.10f, h * 0.5f - 0.072f, 0.040f, 700)
        circleBtn(sheet, Glyph.CLOSE, w * 0.5f - 0.08f, h * 0.5f - 0.072f, 0.068f) { activeSheet = Sheet.NONE; syncVisibility() }

        val p = perfStats
        val fpsLine = String.format(Locale.US, "FPS: %d   |   Frame: %.2f ms   |   Download Size: %.2f MB", p.fps, p.frameMs, p.apkDownloadMb)
        val dcLine = "Draw Calls: ${p.drawCalls}  |  GPU Instanced: ${p.instancedCalls} (${p.totalInstances} objs)  |  Culled: ${p.culledCount}"
        val meshLine = "Step 6 Corners: ${p.totalRawVertices} -> ${p.totalIndexedVertices}   |   Step 8+9 Mesh: ${p.totalRawMeshBytes / 1024}KB -> ${p.totalCompressedBytes / 1024}KB (${p.totalMeshDecodeUs}us)"
        val lodLine = "Step 3 LOD0/1/2: ${p.lod0Draws}/${p.lod1Draws}/${p.lod2Draws}  |  Step 2 Shadow Cache Hits: ${p.shadowCacheHits} (Rebakes: ${p.shadowCacheRebakes})"

        label(sheet, fpsLine, 0f, 0.28f, 0.034f, 700, 44f)
        label(sheet, dcLine, 0f, 0.19f, 0.027f, 600, 48f, alpha = 0.90f)
        label(sheet, meshLine, 0f, 0.11f, 0.025f, 550, 52f, alpha = 0.88f)
        label(sheet, lodLine, 0f, 0.03f, 0.025f, 550, 52f, alpha = 0.88f)
        label(sheet, "Shaders: Noise · NormalMap · Roughness · AO · SoftShadow · SSS · PlanarRefl · Caustics · Fresnel · VolFog · Bloom · ACES", 0f, -0.05f, 0.022f, 500, 62f, alpha = 0.85f)

        // Interactive live toggle switches for Steps 1-5 so user can test FPS before/after live!
        val toggles = listOf(
            Triple("1. Instancing", p.optInstancing) { p.optInstancing = !p.optInstancing },
            Triple("2. ShadowCache", p.optShadowCache) { p.optShadowCache = !p.optShadowCache },
            Triple("3. 3-Tier LOD", p.optLod) { p.optLod = !p.optLod },
            Triple("4. HalfRes Fog", p.optHalfResFogBloom) { p.optHalfResFogBloom = !p.optHalfResFogBloom },
            Triple("5. FrustumCull", p.optFrustumCull) { p.optFrustumCull = !p.optFrustumCull },
            Triple("HUD Telemetry", prefs.perfHud) { prefs.perfHud = !prefs.perfHud; buildDock() },
        )
        toggles.forEachIndexed { idx, (name, on, flip) ->
            val col = idx % 3; val row = idx / 3
            val bx = (-1 + col) * 0.50f
            val by = -0.18f - row * 0.145f
            val bg = if (on) floatArrayOf(0.10f, 0.78f, 0.48f, 0.72f) else floatArrayOf(0.55f, 0.18f, 0.22f, 0.52f)
            pillBtn(sheet, "$name: ${if (on) "ON" else "OFF"}", bx, by, 0.46f, 0.098f, bg) { flip(); buildSheet() }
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

    fun syncVisualSettings() {
        val profile = PerfProfile.fromIndex(prefs.perfProfile)
        perfStats.optHalfResFogBloom = profile.allowHalfResFx
        environment.brightness = prefs.brightness / 100f
        environment.sharpness = prefs.sharpness / 100f
        environment.videoStereoMode = prefs.videoStereoMode
        environment.videoZoom = prefs.videoZoom / 100f
        environment.comfortVignette = if (prefs.coasterComfortVignette) 1f else 0f
        games3D.coasterWorld = CoasterWorld.fromIndex(prefs.coasterWorld)
        games3D.coasterSpeedScale = prefs.coasterSpeedScale / 100f
        cinemaWin?.setSpeed(prefs.videoSpeed / 100f)
    }

    /** Organized 6-Tab Premium Settings Panel (Display, VR, Hands, Video, Browser, Performance). */
    private fun buildSettingsSheet() {
        val w = 1.62f
        val h = 1.04f
        sheet.add(Element(0f, 0f, w, h, Shaders.GLASS).apply {
            radius = 0.095f; color = floatArrayOf(0.05f, 0.07f, 0.12f, 0.58f)
        })
        label(sheet, tr("JIM-VR Settings", "JIM-VR সেটিংস"), -0.50f, h * 0.5f - 0.070f, 0.044f, 700, align = -1f)
        circleBtn(sheet, Glyph.CLOSE, w * 0.5f - 0.08f, h * 0.5f - 0.070f, 0.070f) { activeSheet = Sheet.NONE; syncVisibility() }

        // 6 Category Tabs Row
        val tabY = h * 0.5f - 0.165f
        val tabW = 0.235f
        SettingsTab.entries.forEachIndexed { idx, tab ->
            val tx = (-2.5f + idx) * (tabW + 0.015f)
            val isAct = tab == activeSettingsTab
            val col = if (isAct) floatArrayOf(0.16f, 0.62f, 0.98f, 0.88f) else floatArrayOf(1f, 1f, 1f, 0.12f)
            pillBtn(sheet, tr(tab.labelEn, tab.labelBn), tx, tabY, tabW, 0.068f, col) {
                activeSettingsTab = tab; buildSheet()
            }
        }

        var y = 0.20f
        fun toggleRow(title: String, value: Boolean, onFlip: (Boolean) -> Unit) {
            label(sheet, title, -0.66f, y, 0.031f, 550, 24f, align = -1f)
            val col = if (value) floatArrayOf(0.14f, 0.80f, 0.45f, 0.85f) else floatArrayOf(1f, 1f, 1f, 0.18f)
            pillBtn(sheet, if (value) "ON" else "OFF", 0.50f, y, 0.20f, 0.066f, col) {
                onFlip(!value)
                syncVisualSettings()
                host.settingsChanged()
                buildSheet()
            }
            y -= 0.105f
        }

        fun cycleRow(title: String, valueText: String, onNext: () -> Unit) {
            label(sheet, title, -0.66f, y, 0.031f, 550, 24f, align = -1f)
            pillBtn(sheet, valueText, 0.44f, y, 0.34f, 0.066f, floatArrayOf(0.20f, 0.52f, 0.88f, 0.58f)) {
                onNext()
                syncVisualSettings()
                host.settingsChanged()
                buildSheet()
            }
            y -= 0.105f
        }

        when (activeSettingsTab) {
            SettingsTab.DISPLAY -> {
                val tier = QualityTier.fromIndex(prefs.qualityTier)
                cycleRow(tr("Graphics Quality", "গ্রাফিক্স কোয়ালিটি"), tr(tier.labelEn, tier.labelBn)) {
                    prefs.qualityTier = (prefs.qualityTier + 1) % 4
                }
                cycleRow(tr("Adaptive Sharpness (CAS)", "শার্পনেস (CAS)"), "${prefs.sharpness}%") {
                    prefs.sharpness = when (prefs.sharpness) { 0 -> 25; 25 -> 45; 45 -> 65; 65 -> 85; 85 -> 100; else -> 0 }
                }
                cycleRow(tr("Display Brightness", "ব্রাইটনেস"), "${prefs.brightness}%") {
                    prefs.brightness = when (prefs.brightness) { 70 -> 85; 85 -> 100; 100 -> 115; 115 -> 130; else -> 70 }
                }
                cycleRow("IPD (Eye Separation)", "${prefs.ipdMm} mm") {
                    prefs.ipdMm = if (prefs.ipdMm >= 72) 56 else prefs.ipdMm + 2
                }
                cycleRow("Lens Distance (FOV)", "${prefs.lensMm} mm") {
                    prefs.lensMm = if (prefs.lensMm >= 56) 36 else prefs.lensMm + 4
                }
            }
            SettingsTab.VR -> {
                toggleRow(tr("Stereo VR Headset Mode (SBS)", "স্টেরিও ভিআর বক্স মোড (SBS)"), prefs.stereo) { prefs.stereo = it }
                toggleRow(tr("360° Phone Motion Tracking", "৩৬০° ফোন মোশন ট্র্যাকিং"), prefs.motionLook) { prefs.motionLook = it }
                toggleRow(tr("Gaze Dwell Click (Hands-Free)", "তাকিয়ে ক্লিক (গেজ)"), prefs.dwell) { prefs.dwell = it }
                toggleRow(tr("Coaster Comfort Vignette", "কোস্টার কমফোর্ট ভিগনেট"), prefs.coasterComfortVignette) { prefs.coasterComfortVignette = it }
                toggleRow(tr("Language: বাংলা", "ভাষা: বাংলা"), prefs.bangla) {
                    prefs.bangla = it; buildDock(); buildRecallPill(); buildWrist()
                }
                label(sheet, "Sensor: ${host.sensorModeLabel()}", 0f, -0.34f, 0.025f, 600, 46f, alpha = 0.85f)
            }
            SettingsTab.HANDS -> {
                toggleRow(tr("Show Hands / Tracking", "হ্যান্ড ট্র্যাকিং চালু"), prefs.hands) { prefs.hands = it }
                toggleRow(tr("Left Hand", "বাম হাত"), prefs.handLeft) { prefs.handLeft = it }
                toggleRow(tr("Right Hand", "ডান হাত"), prefs.handRight) { prefs.handRight = it }
                toggleRow(tr("Gesture Recognition", "জেসচার রিকগনিশন"), prefs.handGestures) { prefs.handGestures = it }
                cycleRow(tr("Camera: Front / Rear", "ক্যামেরা (ফ্রন্ট/রিয়ার)"), if (prefs.handFrontCamera) "Front 8MP" else "Rear Cam") {
                    prefs.handFrontCamera = !prefs.handFrontCamera
                }
                cycleRow(tr("Tracking Sensitivity", "সেনসিটিভিটি"), "${prefs.handSensitivity}%") {
                    prefs.handSensitivity = when (prefs.handSensitivity) { 70 -> 100; 100 -> 125; 125 -> 150; else -> 70 }
                }
                label(sheet, "Live Gesture: ${host.handGestureLabel()} · Note: Camera tracking < IR depth", 0f, -0.44f, 0.022f, 550, 52f, alpha = 0.85f)
            }
            SettingsTab.VIDEO -> {
                cycleRow(tr("Projection Mode", "প্রজেকশন মোড"), StereoVideoMath.projLabel(prefs.videoProjMode)) {
                    prefs.videoProjMode = (prefs.videoProjMode + 1) % 3
                }
                cycleRow(tr("Stereo Format (Mono/SBS/TB)", "স্টেরিও ফরম্যাট"), StereoVideoMath.stereoLabel(prefs.videoStereoMode)) {
                    prefs.videoStereoMode = (prefs.videoStereoMode + 1) % 3
                }
                cycleRow(tr("Video Zoom", "ভিডিও জুম"), "${prefs.videoZoom}%") {
                    prefs.videoZoom = when (prefs.videoZoom) { 80 -> 100; 100 -> 120; 120 -> 140; else -> 80 }
                }
                cycleRow(tr("Playback Speed", "প্লেব্যাক স্পিড"), "${String.format(Locale.US, "%.2fx", prefs.videoSpeed / 100f)}") {
                    prefs.videoSpeed = when (prefs.videoSpeed) { 50 -> 75; 75 -> 100; 100 -> 125; 125 -> 150; 150 -> 200; else -> 50 }
                }
                cycleRow(tr("Brightness", "ব্রাইটনেস"), "${prefs.brightness}%") {
                    prefs.brightness = when (prefs.brightness) { 70 -> 85; 85 -> 100; 100 -> 115; 115 -> 130; else -> 70 }
                }
            }
            SettingsTab.BROWSER -> {
                val webWin = windows.filterIsInstance<WebWindow3D>().firstOrNull { !it.closed }
                toggleRow(tr("JavaScript Enabled", "জাভাস্ক্রিপ্ট চালু"), prefs.browserJsEnabled) {
                    prefs.browserJsEnabled = it
                    webWin?.setJavaScriptEnabled(it)
                }
                cycleRow("WebXR Hub", tr("Open Samples", "নমুনা খুলুন")) {
                    activeSheet = Sheet.WEBXR
                }
                cycleRow(tr("Clear Cookies & Cache", "কুকি ও ক্যাশ মুছুন"), tr("Clear Now", "মুছুন")) {
                    webWin?.clearData()
                    prefs.browserHistory = ""
                    toast(tr("Browser data cleared", "ব্রাউজার ডেটা মুছে ফেলা হয়েছে"))
                }
                cycleRow(tr("Native WebXR Handoff", "Chrome-এ খুলুন"), "Chrome") {
                    host.openInChrome(webWin?.currentUrl ?: prefs.browserHomeUrl)
                }
                label(sheet, webWin?.xrStatus?.summaryBadge() ?: "WebView lacks native OpenXR; Chrome handoff available", 0f, -0.32f, 0.024f, 600, 50f, alpha = 0.88f)
            }
            SettingsTab.PERF -> {
                val prof = PerfProfile.fromIndex(prefs.perfProfile)
                cycleRow(tr("Performance Profile", "পারফরম্যান্স প্রোফাইল"), tr(prof.labelEn, prof.labelBn)) {
                    prefs.perfProfile = (prefs.perfProfile + 1) % 4
                    val nextProf = PerfProfile.fromIndex(prefs.perfProfile)
                    prefs.qualityTier = nextProf.suggestedTier.index
                }
                toggleRow(tr("FPS & Frame Telemetry HUD", "FPS ও পারফরম্যান্স HUD"), prefs.perfHud) {
                    prefs.perfHud = it; buildDock()
                }
                toggleRow(tr("Half-Res Fog & Bloom FX", "হাফ-রেস ফগ ও ব্লুম"), perfStats.optHalfResFogBloom) {
                    perfStats.optHalfResFogBloom = it
                }
                toggleRow(tr("Sound Effects & Clicks", "সাউন্ড এফেক্ট"), prefs.keySound) {
                    prefs.keySound = it; gameAudio.enabled = it
                }
                label(sheet, "Live: ${perfStats.fps} FPS · ${String.format(Locale.US, "%.1f", perfStats.frameMs)} ms · Thermal: ${thermal.level}", 0f, -0.32f, 0.026f, 650, 48f, alpha = 0.90f)
            }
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
        label(sheet, "JIM-VR v4.0 — 4K Spatial XR OS", -0.15f, h * 0.5f - 0.075f, 0.048f, 700)
        circleBtn(sheet, Glyph.CLOSE, w * 0.5f - 0.075f, h * 0.5f - 0.075f, 0.068f) { activeSheet = Sheet.NONE; syncVisibility() }
        label(sheet, "31 4K Photorealistic 360° Worlds • IMAX Cinema with Real Audience • 3 VR Horror Rooms", 0f, 0.12f, 0.028f, 550)
        label(sheet, "10-Stage GPU 3D Engine (Instancing, LOD, Shadow Cache, Bloom, ACES) • Bowling, Coaster & Katana", 0f, 0.03f, 0.026f, 550)
        label(sheet, "Open-source spatial core based on Loomis VR (GPL-3.0) + 4K CC0 Poly Haven HDRIs", 0f, -0.07f, 0.026f, 500, alpha = 0.80f)
        label(sheet, "360° Live Motion Tracking • 360°/180° VR Video Immersion • English & বাংলা", 0f, -0.16f, 0.027f, 600)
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
        val w = 1.84f; val h = 0.26f
        cinemaBar.add(Element(0f, 0f, w, h, Shaders.GLASS).apply {
            radius = 0.062f; color = floatArrayOf(0.05f, 0.07f, 0.12f, 0.64f)
        })
        val cw = cinemaWin
        val vrLabel = when (environment.videoSphereMode) { 1 -> "360°"; 2 -> "180°"; else -> "Flat" }
        val stLabel = StereoVideoMath.stereoLabel(prefs.videoStereoMode)
        val spdLabel = String.format(Locale.US, "%.2gx", prefs.videoSpeed / 100f)
        val timeText = if (cw != null && cw.mediaLoaded) {
            "${fmtSec(cw.positionMs / 1000)} / ${fmtSec(cw.durationMs / 1000)}  ·  ${cw.videoResolutionLabel}  ·  $stLabel  ·  $spdLabel"
        } else {
            tr("Play Device Video (360°/180°/SBS/TB), YouTube, or Browser inside IMAX Cinema", "ফোনের ভিডিও (360°/180°/SBS/TB), ইউটিউব বা ব্রাউজার সিনেমা হলে দেখুন")
        }
        label(cinemaBar, timeText, 0f, 0.072f, 0.025f, 600, 42f)

        val by = -0.032f
        circleBtn(cinemaBar, Glyph.VOLUME_DOWN, -0.82f, by, 0.072f) { toast("Vol ${host.volume(-1)}") }
        circleBtn(cinemaBar, Glyph.VOLUME_UP, -0.73f, by, 0.072f) { toast("Vol ${host.volume(+1)}") }
        pillBtn(cinemaBar, "-10", -0.61f, by, 0.10f, 0.072f) { cinemaWin?.seekDeltaMs(-10_000) }
        circleBtn(cinemaBar, if (cw?.isPlaying == true) Glyph.PAUSE else Glyph.PLAY, -0.49f, by, 0.086f, 0.28f) {
            if (cw?.mediaLoaded == true) { cw.togglePlayPause(); buildCinemaBar() }
            else host.pickCinemaVideo()
        }
        pillBtn(cinemaBar, "+10", -0.37f, by, 0.10f, 0.072f) { cinemaWin?.seekDeltaMs(+10_000) }
        pillBtn(cinemaBar, tr("Device", "ভিডিও"), -0.20f, by, 0.16f, 0.072f, floatArrayOf(0.95f, 0.62f, 0.10f, 0.72f)) {
            host.pickCinemaVideo()
        }
        pillBtn(cinemaBar, "YouTube", -0.02f, by, 0.16f, 0.072f, floatArrayOf(0.92f, 0.18f, 0.18f, 0.68f)) {
            if (cinemaWin != null && cinemaWin?.mediaLoaded == false) { cinemaWin?.let { close(it) }; cinemaWin = null }
            openWebApp("https://m.youtube.com", "YouTube Cinema")
        }
        pillBtn(cinemaBar, stLabel, 0.16f, by, 0.14f, 0.072f, floatArrayOf(0.45f, 0.32f, 0.92f, 0.72f)) {
            prefs.videoStereoMode = (prefs.videoStereoMode + 1) % 3
            syncVisualSettings()
            toast("Stereo: ${StereoVideoMath.stereoLabel(prefs.videoStereoMode)}")
            buildCinemaBar()
        }
        pillBtn(cinemaBar, spdLabel, 0.31f, by, 0.12f, 0.072f) {
            prefs.videoSpeed = when (prefs.videoSpeed) { 50 -> 75; 75 -> 100; 100 -> 125; 125 -> 150; 150 -> 200; else -> 50 }
            syncVisualSettings()
            buildCinemaBar()
        }
        val vrCol = if (environment.videoSphereMode != 0) floatArrayOf(0.14f, 0.85f, 0.52f, 0.78f) else floatArrayOf(1f, 1f, 1f, 0.18f)
        pillBtn(cinemaBar, vrLabel, 0.47f, by, 0.14f, 0.072f, vrCol) {
            toggleVrVideoSphere(focused ?: cinemaWin)
            buildCinemaBar()
        }
        pillBtn(cinemaBar, "Z${prefs.videoZoom}%", 0.63f, by, 0.13f, 0.072f) {
            prefs.videoZoom = when (prefs.videoZoom) { 80 -> 100; 100 -> 120; 120 -> 140; else -> 80 }
            syncVisualSettings()
            buildCinemaBar()
        }
        circleBtn(cinemaBar, Glyph.IMMERSE, 0.75f, by, 0.068f) {
            environment.dim = if (environment.dim > 0.4f) 0.12f else 0.72f
        }
        circleBtn(cinemaBar, Glyph.CLOSE, 0.83f, by, 0.068f, 0.38f) {
            clearVrVideoSphere(); exitCinemaHall()
        }

        // Bottom white grab handle
        cinemaBar.add(Element(0f, -h * 0.5f - 0.038f, 0.34f, 0.024f, Shaders.SOLID).apply {
            radius = 0.012f; color = floatArrayOf(1f, 1f, 1f, 0.85f); grab = true; hitPad = 0.03f
        })
    }

    private fun toggleVrVideoSphere(target: Window3D?) {
        if (target == null) {
            toast("Open a video or YouTube 360 first!")
            return
        }
        val next = (environment.videoSphereMode + 1) % 3
        environment.videoSphereMode = next
        if (next == 0) {
            vrVideoWin = null
            environment.videoSphereTex = 0
            toast(tr("Returned to Cinema Screen", "সিনেমা স্ক্রিনে ফিরে এসেছেন"))
        } else {
            vrVideoWin = target
            environment.videoSphereTex = target.tex
            environment.videoSphereMatrix = target.texMatrix
            toast(if (next == 1) tr("360° VR Video Immersion ON — Look all around!", "৩৬০° ভিআর ভিডিও চালু — চারদিকে তাকান!") else tr("180° VR180 Immersion ON!", "১৮০° ভিআর মোড চালু!"))
        }
    }

    private fun clearVrVideoSphere() {
        vrVideoWin = null
        environment.videoSphereMode = 0
        environment.videoSphereTex = 0
    }

    private fun fmtSec(sec: Int): String = String.format(Locale.US, "%d:%02d", sec / 60, sec % 60)

    // =====================================================================
    //  4. Real 3D Hand-Tracked VR Games Control & HUD (Screenshot 1!)
    // =====================================================================

    private fun start3DGame(mode: VrGameMode) {
        if (cinemaActive) exitCinemaHall()
        clearVrVideoSphere()
        if (games3D.mode == VrGameMode.NONE) envBeforeCinemaOrGame = prefs.environment
        activeSheet = Sheet.NONE
        dockVisible = false
        val targetEnv = when (mode) {
            VrGameMode.KOPA_KATANA -> Environment.KOPA_KIND
            VrGameMode.BOWLING_3D -> Environment.BOWLING_KIND
            VrGameMode.ROLLER_COASTER -> {
                val cw = CoasterWorld.fromIndex(prefs.coasterWorld)
                games3D.coasterWorld = cw
                Environment.PHOTO_BASE + Environment.PLACES.indexOfFirst { it.id == cw.envId }.coerceAtLeast(0)
            }
            VrGameMode.HORROR_ASYLUM -> Environment.HORROR_ASYLUM_KIND
            VrGameMode.HORROR_MANSION -> Environment.HORROR_MANSION_KIND
            VrGameMode.HORROR_FOREST -> Environment.HORROR_FOREST_KIND
            VrGameMode.SPACE_BLASTER -> Environment.SPACE_KIND
            VrGameMode.SKY_FLIGHT -> Environment.FLIGHT_KIND
            VrGameMode.NEON_ARCHERY -> Environment.ARCHERY_KIND
            VrGameMode.NONE -> envBeforeCinemaOrGame
        }
        environment.selectInstant(targetEnv)
        environment.overrideAnimMode = when (mode) {
            VrGameMode.KOPA_KATANA -> Shaders.ANIM_LANTERNS
            VrGameMode.ROLLER_COASTER -> Shaders.ANIM_COASTER
            VrGameMode.HORROR_ASYLUM -> Shaders.ANIM_HORROR_ASYLUM
            VrGameMode.HORROR_MANSION -> Shaders.ANIM_HORROR_MANSION
            VrGameMode.HORROR_FOREST -> Shaders.ANIM_HORROR_FOREST
            else -> null
        }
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
        environment.speedLines = 0f
        environment.selectInstant(envBeforeCinemaOrGame)
        dockVisible = true
        activeSheet = Sheet.MORE
        buildSheet()
        syncVisibility()
    }

    private fun buildGameHud(): Unit = gameHud.rebuild {
        val m = games3D.mode
        if (m == VrGameMode.NONE) return@rebuild
        val scoreStr = if (m == VrGameMode.ROLLER_COASTER) "${games3D.score} km/h" else games3D.score.toString()
        val comboStr = "x${games3D.combo}"
        // Huge glowing score + golden combo badge + live FPS / ms / Download MB telemetry!
        label(gameHud, scoreStr, -0.10f, 0.08f, 0.125f, 800)
        gameHud.add(Element(0.35f, 0.08f, 0.22f, 0.14f, Shaders.SOLID).apply {
            radius = 0.070f; z = 0.004f
            color = floatArrayOf(0.96f, 0.68f, 0.12f, 0.88f)
        })
        label(gameHud, comboStr, 0.35f, 0.08f, 0.078f, 800)
        val statusText = when {
            games3D.gameOver -> tr("GAME OVER — Tap Restart!", "গেম শেষ — রিস্টার্ট করুন")
            m == VrGameMode.ROLLER_COASTER -> "360° RIDE · ${perfStats.fps} FPS · ${String.format(Locale.US, "%.1f", perfStats.frameMs)}ms · ${String.format(Locale.US, "%.1f", perfStats.apkDownloadMb)}MB"
            games3D.isHorrorMode -> "360° FLASHLIGHT · ${perfStats.fps} FPS · ${String.format(Locale.US, "%.1f", perfStats.frameMs)}ms · SPOT THE SHADOW!"
            else -> "♥ ${games3D.lives} · ${perfStats.fps} FPS · ${String.format(Locale.US, "%.1f", perfStats.frameMs)}ms · ${String.format(Locale.US, "%.1f", perfStats.apkDownloadMb)}MB · DC:${perfStats.drawCalls} Inst:${perfStats.totalInstances}"
        }
        label(gameHud, statusText, 0f, -0.055f, 0.030f, 650, 46f)

        if (m == VrGameMode.ROLLER_COASTER) {
            pillBtn(gameHud, if (games3D.coasterPaused) tr("▶ Resume", "▶ চালু") else tr("❚❚ Pause", "❚❚ বিরতি"), -0.44f, -0.16f, 0.28f, 0.080f, floatArrayOf(0.14f, 0.78f, 0.45f, 0.68f)) {
                games3D.toggleCoasterPause(); lastGameHudKey = ""; buildGameHud()
            }
            pillBtn(gameHud, tr("↻ Restart", "↻ রিস্টার্ট"), -0.14f, -0.16f, 0.26f, 0.080f, floatArrayOf(0.22f, 0.72f, 0.96f, 0.60f)) {
                games3D.restartCoaster(); lastGameHudKey = ""; buildGameHud()
            }
            pillBtn(gameHud, tr("Worlds", "জগৎ"), 0.14f, -0.16f, 0.24f, 0.080f, floatArrayOf(0.62f, 0.32f, 0.94f, 0.62f)) {
                exit3DGame(); activeSheet = Sheet.COASTER; buildSheet(); syncVisibility()
            }
            pillBtn(gameHud, tr("✕ Exit", "✕ প্রস্থান"), 0.42f, -0.16f, 0.26f, 0.080f, floatArrayOf(0.88f, 0.22f, 0.22f, 0.64f)) {
                exit3DGame()
            }
        } else {
            pillBtn(gameHud, tr("↻ Restart", "↻ রিস্টার্ট"), -0.22f, -0.16f, 0.34f, 0.080f, floatArrayOf(0.22f, 0.72f, 0.96f, 0.60f)) {
                games3D.start(m); lastGameHudKey = ""; buildGameHud()
            }
            pillBtn(gameHud, tr("✕ Exit", "✕ প্রস্থান"), 0.24f, -0.16f, 0.36f, 0.080f, floatArrayOf(0.88f, 0.22f, 0.22f, 0.64f)) {
                exit3DGame()
            }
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
        val tier = QualityTier.fromIndex(prefs.qualityTier)
        val w = WebWindow3D(
            context = context,
            hostContainer = host.webContainer(),
            initialUrl = url,
            labelTitle = title,
            drawIntervalMs = tier.webDrawIntervalMs,
            initialJsEnabled = prefs.browserJsEnabled,
            onHistoryEntry = { t, u -> prefs.browserHistory = WebXrDiagnostics.appendHistory(prefs.browserHistory, t, u) },
        )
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

        // Top floating browser toolbar for WebWindow3D (draggable header + 360 VR button + Cinema + Keyboard!)
        if (w is WebWindow3D) {
            val topY = wh * 0.5f + 0.068f
            w.panel.add(Element(0f, topY, ww, 0.105f, Shaders.GLASS).apply {
                radius = 0.052f; color = floatArrayOf(0.05f, 0.07f, 0.12f, 0.62f); grab = true
            })
            circleBtn(w.panel, Glyph.BACK, -ww * 0.5f + 0.068f, topY, 0.072f) { w.goBack() }
            pillBtn(w.panel, "▶", -ww * 0.5f + 0.145f, topY, 0.064f, 0.064f) { w.goForward() }
            circleBtn(w.panel, Glyph.RELOAD, -ww * 0.5f + 0.225f, topY, 0.072f) { w.reload() }
            label(w.panel, w.currentUrl.removePrefix("https://").removePrefix("http://").take(20), -0.06f, topY, 0.028f, 600, 14f)
            pillBtn(w.panel, "XR", ww * 0.5f - 0.49f, topY, 0.10f, 0.068f, floatArrayOf(0.18f, 0.52f, 0.96f, 0.72f)) {
                host.openInChrome(w.currentUrl)
                toast("Opening in Chrome (Native WebXR)")
            }
            pillBtn(w.panel, "360°", ww * 0.5f - 0.36f, topY, 0.13f, 0.068f, floatArrayOf(0.14f, 0.80f, 0.58f, 0.65f)) {
                toggleVrVideoSphere(w)
            }
            circleBtn(w.panel, Glyph.KEYBOARD, ww * 0.5f - 0.23f, topY, 0.072f) { focused = w; toggleKeyboard() }
            circleBtn(w.panel, Glyph.CINEMA, ww * 0.5f - 0.145f, topY, 0.072f) {
                environment.selectInstant(Environment.CINEMA_KIND)
                environment.overrideAnimMode = Shaders.ANIM_CINEMA
                environment.dim = 0.25f; environment.cinemaGlow = 0.90f
                w.size = (w.size * 1.20f).coerceAtMost(2.3f)
                buildWindowFrame(w)
            }
            circleBtn(w.panel, Glyph.ROTATE, ww * 0.5f - 0.062f, topY, 0.072f) { w.flip(true); buildWindowFrame(w) }
        }

        // Left side quick Zoom (+ / -) & Snap-to-Front buttons
        val leftX = -ww * 0.5f - 0.075f
        circleBtn(w.panel, Glyph.PLUS, leftX, 0.11f, 0.082f, 0.28f) {
            w.size = (w.size * 1.16f).coerceAtMost(2.6f); buildWindowFrame(w)
        }
        circleBtn(w.panel, Glyph.MINUS, leftX, 0.0f, 0.082f, 0.28f) {
            w.size = (w.size * 0.86f).coerceAtLeast(0.55f); buildWindowFrame(w)
        }
        circleBtn(w.panel, Glyph.GRAB_HAND, leftX, -0.11f, 0.082f, 0.28f) {
            placeInFront(w, 1.95f, 6f)
        }

        // Bottom VisionOS ornament bar: Close ✕ + White Drag Grab Bar + Near/Far + Live Corner Resize Handle!
        val botY = -wh * 0.5f - 0.062f
        circleBtn(w.panel, Glyph.CLOSE, -0.26f, botY, 0.076f, 0.35f) {
            if (vrVideoWin === w) clearVrVideoSphere()
            if (w === cinemaWin) exitCinemaHall() else close(w)
        }
        w.panel.add(Element(0f, botY, 0.34f, 0.028f, Shaders.SOLID).apply {
            radius = 0.014f; color = floatArrayOf(0.95f, 0.97f, 1f, 0.90f); grab = true; hitPad = 0.038f
        })
        circleBtn(w.panel, Glyph.FAR, 0.24f, botY, 0.072f, 0.22f) {
            w.distance = (w.distance + 0.45f).coerceAtMost(5.5f)
            placeInFront(w, w.distance, w.panel.targetPitch)
        }
        circleBtn(w.panel, Glyph.NEAR, 0.34f, botY, 0.072f, 0.22f) {
            w.distance = (w.distance - 0.45f).coerceAtLeast(0.85f)
            placeInFront(w, w.distance, w.panel.targetPitch)
        }
        // Interactive VisionOS Bottom-Right Corner Resize Handle (drag smoothly to resize any window live!)
        w.panel.add(Element(ww * 0.5f + 0.048f, -wh * 0.5f - 0.048f, 0.082f, 0.082f, Shaders.SOLID).apply {
            radius = 0.041f; z = 0.006f; color = floatArrayOf(0.24f, 0.78f, 1.0f, 0.72f)
            corner = true; window = w; hitPad = 0.045f; lift = 0.03f
        })
        w.panel.add(Element(ww * 0.5f + 0.048f, -wh * 0.5f - 0.048f, 0.050f, 0.050f, Shaders.IMAGE).apply {
            tex = text.glyph(Glyph.CORNER).id; z = 0.012f
        })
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
    fun openInitialMode(modeKey: String?) {
        when (modeKey) {
            "cinema" -> enterCinemaHall()
            "kopa" -> start3DGame(VrGameMode.KOPA_KATANA)
            "bowling" -> start3DGame(VrGameMode.BOWLING_3D)
            "coaster" -> start3DGame(VrGameMode.ROLLER_COASTER)
            "horror_asylum" -> start3DGame(VrGameMode.HORROR_ASYLUM)
            "horror_mansion" -> start3DGame(VrGameMode.HORROR_MANSION)
            "perf" -> { activeSheet = Sheet.PERF; buildSheet(); syncVisibility() }
        }
    }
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
            environment.videoSphereMode != 0 -> clearVrVideoSphere()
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
        if (el.corner && el.window != null) {
            resizeWin = el.window
            resizeStartSize = el.window!!.size
            resizeStartYaw = rayYaw()
            return true
        }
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
        resizeWin = null
        if (p == null) return
        val el = p.element
        el?.press = 0f
        if (el == null || el.grab || el.corner) return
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

        // Keep flashlight & speed-lines synchronized with live head/hand ray & Roller Coaster velocity!
        environment.flashDir[0] = ray[0]; environment.flashDir[1] = ray[1]; environment.flashDir[2] = ray[2]
        environment.speedLines = games3D.speedLinesStrength
        if (vrVideoWin != null && !vrVideoWin!!.closed) {
            environment.videoSphereTex = vrVideoWin!!.tex
            environment.videoSphereMatrix = vrVideoWin!!.texMatrix
        }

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
                    VrGameMode.BOWLING_3D -> if (finalScore > prefs.bowlingBest) prefs.bowlingBest = finalScore
                    VrGameMode.ROLLER_COASTER -> if (finalScore > prefs.coasterBest) prefs.coasterBest = finalScore
                    VrGameMode.SPACE_BLASTER -> if (finalScore > prefs.blasterBest) prefs.blasterBest = finalScore
                    VrGameMode.SKY_FLIGHT -> if (finalScore > prefs.flightBest) prefs.flightBest = finalScore
                    VrGameMode.NEON_ARCHERY -> if (finalScore > prefs.archeryBest) prefs.archeryBest = finalScore
                    else -> Unit
                }
            }
            val hudKey = "${games3D.score}|${games3D.combo}|${games3D.lives}|${games3D.gameOver}|${perfStats.fps / 2}|${perfStats.drawCalls}"
            if (hudKey != lastGameHudKey) {
                lastGameHudKey = hudKey
                buildGameHud()
            }
        }
        if (activeSheet == Sheet.PERF && (now / 500L) != ((now - 18L) / 500L)) {
            buildSheet()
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

        // Active drag on floating grab bars, corner resize handles, or window content
        val pr = pressed
        if (isDown && pr != null) {
            val el = pr.element
            val rw = resizeWin
            if (rw != null && el?.corner == true) {
                val dYaw = rayYaw() - resizeStartYaw
                val newSize = (resizeStartSize - dYaw * 0.045f).coerceIn(0.55f, 2.75f)
                if (abs(newSize - rw.size) > 0.03f) {
                    rw.size = newSize
                    buildWindowFrame(rw)
                }
            } else if (el != null && el.grab) {
                val dy = rayYaw() - pressYaw
                val dp = rayPitch() - pressPitch
                pr.panel.targetYaw = grabYaw + dy
                pr.panel.targetPitch = (grabPitch + dp).coerceIn(-45f, 45f)
                if (pr.panel.free) {
                    val newDist = (grabDistance + (handDepth - depthAtPress) * 2.5f).coerceIn(0.85f, 4.8f)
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

        // Update all open & closing 3D windows (hide flat panel while its texture is projected 360° around you!)
        for (i in windows.indices) {
            val w = windows[i]
            w.updateTexture()
            w.panel.visible = games3D.mode == VrGameMode.NONE && !(environment.videoSphereMode != 0 && vrVideoWin === w)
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

    fun prepareShadows() {
        games3D.updateCachedShadowMap(eye)
    }

    fun draw(head: FloatArray, viewProj: FloatArray, tans: FloatArray, drawUi: Boolean = true, eyeIndex: Int = 0) {
        // 1. Draw Ultra-Sharp 4K Animated 360° Environment / Luxury IMAX Cinema / 360°/180° Mono+SBS+TB VR Video / Camera Passthrough
        environment.draw(head, tans, viewProj, eye, eyeIndex)

        // 2. Draw Real Stereo 3D PBR VR Games / Bowling / Roller Coaster / VR Horror!
        if (games3D.mode != VrGameMode.NONE) {
            games3D.draw(viewProj, eye)
        }

        if (drawUi) drawUiOnly(head, viewProj)
    }

    fun drawUiOnly(head: FloatArray, viewProj: FloatArray) {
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

        // Draw Gaze/Hand Pointer Reticle Dot & Dwell Ring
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
        games3D.release()
        gameAudio.release()
    }
}
