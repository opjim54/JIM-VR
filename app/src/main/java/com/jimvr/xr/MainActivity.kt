package com.jimvr.xr

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.graphics.ImageDecoder
import android.media.projection.MediaProjectionManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.MediaStore
import android.speech.RecognizerIntent
import android.view.KeyEvent
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.core.content.ContextCompat
import androidx.lifecycle.lifecycleScope
import com.jimvr.core.arcade.ArcadeCatalog
import com.jimvr.core.arcade.GameDifficulty
import com.jimvr.core.manual.UserManualCatalog
import com.jimvr.core.phone.InstalledAppEntry
import com.jimvr.core.places.PlacesCatalog
import com.jimvr.core.spatial.SpatialAppKind
import com.jimvr.core.voice.BilingualVoiceParser
import com.jimvr.core.voice.VoiceIntent
import com.jimvr.xr.apps.PhoneLinkSenderService
import com.jimvr.xr.audio.SpatialSfx
import com.jimvr.xr.data.AppFolder
import com.jimvr.xr.data.AppLang
import com.jimvr.xr.data.GameHistoryRecord
import com.jimvr.xr.data.JimVrSettings
import com.jimvr.xr.data.OcrEntry
import com.jimvr.xr.data.SavedRecording
import com.jimvr.xr.data.SpatialNote
import com.jimvr.xr.recording.VrRecordingService
import com.jimvr.xr.ui.apps.PhoneEcosystemScreen
import com.jimvr.xr.ui.apps.PhoneLinkScreen
import com.jimvr.xr.ui.arcade.ArcadeHubScreen
import com.jimvr.xr.ui.home.BottomSpatialDock
import com.jimvr.xr.ui.home.JimVrRoute
import com.jimvr.xr.ui.home.QuickSettingsDialog
import com.jimvr.xr.ui.home.SpatialHomeScreen
import com.jimvr.xr.ui.home.SpatialWindowManagerScreen
import com.jimvr.xr.ui.home.TopTelemetryBar
import com.jimvr.xr.ui.onboarding.OnboardingWizardScreen
import com.jimvr.xr.ui.places.CinemaTheaterScreen
import com.jimvr.xr.ui.places.PlacesLibraryScreen
import com.jimvr.xr.ui.system.CalibrationCenterScreen
import com.jimvr.xr.ui.system.ControllerCenterScreen
import com.jimvr.xr.ui.system.DeviceCompatibilityScreen
import com.jimvr.xr.ui.system.NotificationsCenterScreen
import com.jimvr.xr.ui.system.RecordingCenterScreen
import com.jimvr.xr.ui.system.SettingsScreen
import com.jimvr.xr.ui.system.UserManualScreen
import com.jimvr.xr.ui.theme.JimVrColors
import com.jimvr.xr.ui.theme.JimVrSplashOverlay
import com.jimvr.xr.ui.theme.JimVrTheme
import com.jimvr.xr.xr.XrSpatialActivity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale

/**
 * Clean-Slate JIM-VR Main Spatial Shell Activity.
 * - Real runtime bilingual Locale provider (English <-> বাংলা switching without losing state)
 * - Guided Beginner Onboarding + Brief Animated Brand Splash
 * - Full routing across all 14 clean-slate modules + Immersive OpenGL ES 3.0 XrSpatialActivity
 * - Scoped Android Photo Picker, Media3 Cinema pickers, Android 14/15 MediaProjection Recording & Phone Link,
 *   ML Kit Image OCR, Bilingual Voice Commands, and Controller HID dispatch.
 */
class MainActivity : ComponentActivity() {
    private val container get() = (application as JimVrApp).container

    private var currentRoute by mutableStateOf(JimVrRoute.HOME)
    private var activeArcadeGameId by mutableStateOf<String?>(null)
    private var pendingManualGuideId by mutableStateOf<String?>(null)
    private var selectedCinemaVideoUri by mutableStateOf<String?>(null)
    private var selectedCinemaSubtitleLabel by mutableStateOf<String?>(null)
    private var selectedGalleryPhotos by mutableStateOf<List<Uri>>(emptyList())
    private var installedApps by mutableStateOf<List<InstalledAppEntry>>(emptyList())
    private var savedRecordings by mutableStateOf<List<SavedRecording>>(emptyList())
    private var notes by mutableStateOf<List<SpatialNote>>(emptyList())
    private var folders by mutableStateOf<List<AppFolder>>(emptyList())
    private var bestScores by mutableStateOf<Map<String, Int>>(emptyMap())
    private var achievements by mutableStateOf<Set<String>>(emptySet())
    private var gameHistory by mutableStateOf<List<GameHistoryRecord>>(emptyList())
    private var ocrHistory by mutableStateOf<List<OcrEntry>>(emptyList())
    private val systemAlerts = mutableStateListOf<Pair<String, String>>()

    private var pendingPhoneLinkTarget: Triple<String, Int, String>? = null
    private var pendingRecordingConfig: JimVrSettings? = null
    private var showCameraRationale by mutableStateOf(false)
    private var pendingVrLaunchAfterCam: Boolean? = null

    private val cameraPermLauncher = registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (!granted) {
            pushAlert("Camera Optional", "Hand tracking paused — Gaze, Touch & Controllers remain active.")
        }
        val launchMono = pendingVrLaunchAfterCam
        pendingVrLaunchAfterCam = null
        if (launchMono != null) launchSpatialActivity(cinemaMode = false, videoUri = null, forceMono = launchMono)
    }

    private val micPermLauncher = registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) launchRecordingConsent() else pushAlert("Microphone Denied", "Recording will capture video without mic audio.")
    }

    private val recordProjectionLauncher = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { res ->
        val cfg = pendingRecordingConfig
        pendingRecordingConfig = null
        if (res.resultCode == Activity.RESULT_OK && res.data != null && cfg != null) {
            val svc = Intent(this, VrRecordingService::class.java).apply {
                action = VrRecordingService.ACTION_START
                putExtra(VrRecordingService.EXTRA_RESULT_CODE, res.resultCode)
                putExtra(VrRecordingService.EXTRA_DATA, res.data)
                putExtra(VrRecordingService.EXTRA_MODE, cfg.recordMode.name)
                putExtra(VrRecordingService.EXTRA_RES_HEIGHT, cfg.recordResolutionHeight)
                putExtra(VrRecordingService.EXTRA_FPS, cfg.recordFps)
                putExtra(VrRecordingService.EXTRA_BITRATE_MBPS, cfg.recordBitrateMbps)
                putExtra(VrRecordingService.EXTRA_MIC, cfg.recordMicAudio && ContextCompat.checkSelfPermission(this@MainActivity, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED)
            }
            ContextCompat.startForegroundService(this, svc)
            pushAlert("VR Recording Started", "Capturing to Movies/JIM VR cleanly.")
        } else {
            pushAlert("Recording Cancelled", "Screen capture consent was not granted.")
        }
    }

    private val phoneLinkProjectionLauncher = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { res ->
        val target = pendingPhoneLinkTarget
        pendingPhoneLinkTarget = null
        if (res.resultCode == Activity.RESULT_OK && res.data != null && target != null) {
            val svc = Intent(this, PhoneLinkSenderService::class.java).apply {
                action = PhoneLinkSenderService.ACTION_START
                putExtra(PhoneLinkSenderService.EXTRA_RESULT_CODE, res.resultCode)
                putExtra(PhoneLinkSenderService.EXTRA_DATA, res.data)
                putExtra(PhoneLinkSenderService.EXTRA_HOST, target.first)
                putExtra(PhoneLinkSenderService.EXTRA_PORT, target.second)
                putExtra(PhoneLinkSenderService.EXTRA_PIN, target.third)
            }
            ContextCompat.startForegroundService(this, svc)
        }
    }

    private val pickVideoLauncher = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            runCatching { contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION) }
            selectedCinemaVideoUri = uri.toString()
        }
    }

    private val pickSubtitleLauncher = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            selectedCinemaSubtitleLabel = uri.lastPathSegment ?: "subtitle.srt"
        }
    }

    private val pickGalleryLauncher = registerForActivityResult(ActivityResultContracts.PickMultipleVisualMedia(12)) { uris ->
        if (uris.isNotEmpty()) selectedGalleryPhotos = uris
    }

    private val pickOcrImageLauncher = registerForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) runImageOcr(uri)
    }

    private val voiceCommandLauncher = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { res ->
        if (res.resultCode == Activity.RESULT_OK) {
            val spoken = res.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull() ?: return@registerForActivityResult
            handleVoiceIntent(BilingualVoiceParser.parse(spoken))
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        container.shizukuBridge.registerListeners()
        container.controllerHub.refreshDevices()

        lifecycleScope.launch {
            val initial = container.settingsStore.settingsFlow.first()
            if (initial.savedWorkspaceJson.isNotBlank()) {
                container.windowManager.restore(initial.savedWorkspaceJson)
            }
            reloadLocalData()
            refreshInstalledApps()
            refreshRecordings()
        }

        // Sync AudioMixer settings & monitor thermal/battery every 5s
        lifecycleScope.launch {
            container.settingsStore.settingsFlow.collect { s ->
                container.audioMixer.masterEnabled = s.masterSoundEnabled
                container.audioMixer.masterVolume = s.masterVolume
                container.audioMixer.ambienceVolume = s.ambienceVolume
                container.audioMixer.sfxVolume = s.sfxVolume
                container.audioMixer.reverbEnabled = s.spatialReverbEnabled
            }
        }
        lifecycleScope.launch {
            while (true) {
                val lvl = container.thermalMonitor.pollNow()
                if (lvl == com.jimvr.core.device.ThermalLevel.HOT || lvl == com.jimvr.core.device.ThermalLevel.CRITICAL) {
                    pushAlert("Thermal Governor Active", "Phone temperature elevated — scaling VR load to stay smooth.")
                }
                delay(5000L)
            }
        }

        setContent {
            val settings by container.settingsStore.settingsFlow.collectAsState(initial = JimVrSettings())
            val localizedContext = remember(settings.language) { createLocalizedContext(this, settings.language) }

            CompositionLocalProvider(LocalContext provides localizedContext) {
                JimVrTheme(lang = settings.language) {
                    JimVrRootShell(settings = settings)
                }
            }
        }
    }

    @Composable
    private fun JimVrRootShell(settings: JimVrSettings) {
        val scope = rememberCoroutineScope()
        var showSplash by remember { mutableStateOf(true) }
        var showQuickSettings by remember { mutableStateOf(false) }
        var workspace by remember { mutableStateOf(container.windowManager.snapshot) }

        val headPose by container.headTracker.pose.collectAsState()
        val handState by container.handTracker.state.collectAsState()
        val handAccel by container.handTracker.acceleratorLabel.collectAsState()
        val batteryPct by container.thermalMonitor.batteryPct.collectAsState()
        val tempC by container.thermalMonitor.tempC.collectAsState()
        val thermalLevel by container.thermalMonitor.level.collectAsState()
        val shizukuStatus by container.shizukuBridge.status.collectAsState()
        val phoneLinkState by container.phoneLinkReceiver.state.collectAsState()
        val phoneLinkSenderStatus by PhoneLinkSenderService.senderStatus.collectAsState()
        val recordingState by VrRecordingService.state.collectAsState()
        val controllers by container.controllerHub.controllers.collectAsState()
        val lastControllerInput by container.controllerHub.lastEventLabel.collectAsState()

        LaunchedEffect(Unit) {
            delay(if (settings.reducedMotion) 250L else 900L)
            showSplash = false
        }

        LaunchedEffect(recordingState.lastSavedUri) {
            if (recordingState.lastSavedUri != null) refreshRecordings()
        }

        fun updateSettings(block: (JimVrSettings) -> JimVrSettings) {
            scope.launch { container.settingsStore.update(block) }
        }

        fun persistWorkspace() {
            workspace = container.windowManager.snapshot
            val json = container.windowManager.serialize()
            updateSettings { it.copy(savedWorkspaceJson = json) }
        }

        fun openManualFor(contextKey: String) {
            pendingManualGuideId = UserManualCatalog.findForContext(contextKey).id
            currentRoute = JimVrRoute.MANUAL
        }

        if (showSplash) {
            JimVrSplashOverlay(reducedMotion = settings.reducedMotion)
            return
        }

        if (!settings.onboardingCompleted) {
            OnboardingWizardScreen(
                settings = settings,
                capabilities = container.capabilities,
                onSelectLanguage = { lang -> updateSettings { it.copy(language = lang) } },
                onSelectViewer = { id, ipd -> updateSettings { it.copy(viewerId = id, ipdMm = ipd) } },
                onFinish = { applyRec ->
                    updateSettings {
                        it.copy(
                            onboardingCompleted = true,
                            graphicsProfile = if (applyRec) container.capabilities.recommendedProfile else it.graphicsProfile
                        )
                    }
                }
            )
            return
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(Brush.verticalGradient(listOf(Color(0xFF0C162B), JimVrColors.ObsidianVoid)))
                .statusBarsPadding()
                .navigationBarsPadding()
        ) {
            TopTelemetryBar(
                settings = settings,
                trackingMode = headPose.mode,
                batteryPct = batteryPct,
                tempC = tempC,
                alertCount = systemAlerts.size,
                onToggleLanguage = {
                    val next = if (settings.language == AppLang.EN) AppLang.BN else AppLang.EN
                    updateSettings { it.copy(language = next) }
                    container.audioMixer.playSfx(SpatialSfx.UI_CLICK)
                },
                onOpenQuickSettings = { showQuickSettings = true },
                onOpenNotifications = { currentRoute = JimVrRoute.NOTIFICATIONS },
                onTriggerVoice = { launchVoiceRecognizer(settings.language) }
            )

            Box(modifier = Modifier.weight(1f)) {
                when (currentRoute) {
                    JimVrRoute.HOME -> SpatialHomeScreen(
                        settings = settings,
                        capabilities = container.capabilities,
                        workspace = workspace,
                        folders = folders,
                        onEnterStereoVr = { requestVrLaunch(forceMono = false) },
                        onEnterMonoVr = { requestVrLaunch(forceMono = true) },
                        onNavigate = { r -> activeArcadeGameId = null; currentRoute = r; container.audioMixer.playSfx(SpatialSfx.UI_CLICK) },
                        onSelectPlace = { placeId ->
                            updateSettings { it.copy(activePlaceId = placeId) }
                            requestVrLaunch(forceMono = !settings.sbsStereoEnabled)
                        },
                        onLaunchGame = { gId -> activeArcadeGameId = gId; currentRoute = JimVrRoute.ARCADE },
                        onCreateFolder = { name, appIds ->
                            scope.launch {
                                withContext(Dispatchers.IO) { container.localDb.createFolder(name, appIds) }
                                reloadLocalData()
                            }
                        },
                        onDeleteFolder = { id ->
                            scope.launch {
                                withContext(Dispatchers.IO) { container.localDb.deleteFolder(id) }
                                reloadLocalData()
                            }
                        },
                        onSearchQuerySubmit = { q ->
                            val placeHit = PlacesCatalog.all.firstOrNull { it.nameEn.contains(q, true) || it.nameBn.contains(q, true) }
                            val gameHit = ArcadeCatalog.all.firstOrNull { it.titleEn.contains(q, true) || it.titleBn.contains(q, true) }
                            val manualHit = UserManualCatalog.search(q).firstOrNull()
                            when {
                                gameHit != null -> { activeArcadeGameId = gameHit.id; currentRoute = JimVrRoute.ARCADE }
                                placeHit != null -> { updateSettings { it.copy(activePlaceId = placeHit.id) }; currentRoute = JimVrRoute.PLACES }
                                manualHit != null -> { pendingManualGuideId = manualHit.id; currentRoute = JimVrRoute.MANUAL }
                                else -> currentRoute = JimVrRoute.APPS
                            }
                        },
                        onOpenManualContext = { key -> openManualFor(key) }
                    )

                    JimVrRoute.PLACES -> PlacesLibraryScreen(
                        settings = settings,
                        onSelectAndEnterPlace = { id ->
                            updateSettings { it.copy(activePlaceId = id) }
                            requestVrLaunch(forceMono = !settings.sbsStereoEnabled)
                        },
                        onToggleFavorite = { id ->
                            updateSettings { s ->
                                val set = s.favoritePlaceIds.toMutableSet()
                                if (!set.add(id)) set.remove(id)
                                s.copy(favoritePlacesCsv = set.joinToString(","))
                            }
                        },
                        onSetDefaultHome = { id -> updateSettings { it.copy(defaultHomePlaceId = id, activePlaceId = id) } },
                        onUpdateSettings = ::updateSettings,
                        onOpenManualContext = { openManualFor("places") }
                    )

                    JimVrRoute.CINEMA -> CinemaTheaterScreen(
                        settings = settings,
                        selectedVideoUri = selectedCinemaVideoUri,
                        selectedSubtitleLabel = selectedCinemaSubtitleLabel,
                        onPickLocalVideo = { pickVideoLauncher.launch(arrayOf("video/*")) },
                        onPickSubtitle = { pickSubtitleLauncher.launch(arrayOf("*/*")) },
                        onLaunchCinemaVr = { uri ->
                            launchSpatialActivity(cinemaMode = true, videoUri = uri, forceMono = !settings.sbsStereoEnabled)
                        },
                        onUpdateSettings = ::updateSettings,
                        onOpenManualContext = { openManualFor("cinema") }
                    )

                    JimVrRoute.ARCADE -> ArcadeHubScreen(
                        settings = settings,
                        activeGameId = activeArcadeGameId,
                        bestScores = bestScores,
                        achievements = achievements,
                        history = gameHistory,
                        onSelectGame = { id -> activeArcadeGameId = id },
                        onToggleFavoriteGame = { id ->
                            updateSettings { s ->
                                val set = s.favoriteGameIds.toMutableSet()
                                if (!set.add(id)) set.remove(id)
                                s.copy(favoriteGamesCsv = set.joinToString(","))
                            }
                        },
                        onRecordScore = { gameId, score, diff ->
                            scope.launch {
                                val spec = ArcadeCatalog.findById(gameId)
                                val xpGain = (spec.xpReward * diff.xpMultiplier).toInt()
                                withContext(Dispatchers.IO) {
                                    container.localDb.recordGameScore(gameId, score, diff.name)
                                    container.localDb.unlockAchievement("first_game")
                                    if (score >= 500) container.localDb.unlockAchievement("score_500")
                                    if (gameId == "kopa_katana") container.localDb.unlockAchievement("katana_master")
                                    if (gameId == "spatial_chess") container.localDb.unlockAchievement("chess_thinker")
                                    if (gameId == "air_draw_studio") container.localDb.unlockAchievement("air_artist")
                                    if (container.localDb.getBestScores().size >= 3) container.localDb.unlockAchievement("multi_genre")
                                }
                                updateSettings { it.copy(xpTotal = it.xpTotal + xpGain) }
                                reloadLocalData()
                            }
                        },
                        onPlaySfx = { sfx -> container.audioMixer.playSfx(sfx) },
                        onOpenManualContext = { openManualFor("arcade") }
                    )

                    JimVrRoute.APPS -> PhoneEcosystemScreen(
                        settings = settings,
                        capabilities = container.capabilities,
                        installedApps = installedApps,
                        shizukuStatus = shizukuStatus,
                        notes = notes,
                        ocrHistory = ocrHistory,
                        selectedPhotoUris = selectedGalleryPhotos,
                        batteryPct = batteryPct,
                        tempC = tempC,
                        onAddNote = { t, b ->
                            scope.launch {
                                withContext(Dispatchers.IO) { container.localDb.addNote(t, b) }
                                reloadLocalData()
                            }
                        },
                        onDeleteNote = { id ->
                            scope.launch {
                                withContext(Dispatchers.IO) { container.localDb.deleteNote(id) }
                                reloadLocalData()
                            }
                        },
                        onTranslateText = { raw ->
                            val out = container.ocrEngine.translateOfflineEnToBn(raw)
                            if (raw.isNotBlank()) {
                                scope.launch {
                                    withContext(Dispatchers.IO) { container.localDb.addOcrTranslation(raw, out) }
                                    reloadLocalData()
                                }
                            }
                            out
                        },
                        onPickOcrImage = { pickOcrImageLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                        onPickGalleryPhotos = { pickGalleryLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                        onOpenSpatialWindow = { kind, title, url ->
                            container.windowManager.openWindow("win_${kind.name}_${System.currentTimeMillis() % 1000}", kind, title, targetUrl = url)
                            persistWorkspace()
                            container.audioMixer.playSfx(SpatialSfx.WINDOW_OPEN)
                        },
                        onLaunchExternalApp = { pkg ->
                            if (!container.installedAppsScanner.launchExternally(pkg)) {
                                pushAlert("Launch Failed", "Could not open $pkg externally.")
                            }
                        },
                        onRefreshInstalledApps = { scope.launch { refreshInstalledApps() } },
                        onToggleShizukuOptIn = { on ->
                            updateSettings { it.copy(shizukuOptInEnabled = on) }
                            container.shizukuBridge.refreshStatus()
                            scope.launch { refreshInstalledApps() }
                        },
                        onRefreshShizuku = { container.shizukuBridge.refreshStatus() },
                        onAuthorizeShizuku = { container.shizukuBridge.requestPermission() },
                        onOpenPhoneLink = { currentRoute = JimVrRoute.PHONE_LINK },
                        onPlayAmbientTrack = { id -> container.audioMixer.startSoundscape(id) },
                        onStopAmbientTrack = { container.audioMixer.stopSoundscape() },
                        onOpenManualContext = { openManualFor("apps") }
                    )

                    JimVrRoute.WINDOWS -> SpatialWindowManagerScreen(
                        settings = settings,
                        workspace = workspace,
                        onApplyLayout = { preset -> container.windowManager.applyLayout(preset); persistWorkspace() },
                        onOpenWindow = { kind, title ->
                            container.windowManager.openWindow("win_${kind.name}_${System.currentTimeMillis() % 1000}", kind, title)
                            persistWorkspace()
                        },
                        onResizeWindow = { id, scale -> container.windowManager.resizeWindow(id, scale); persistWorkspace() },
                        onToggleMin = { id -> container.windowManager.toggleMinimize(id); persistWorkspace() },
                        onToggleMax = { id -> container.windowManager.toggleMaximize(id); persistWorkspace() },
                        onCycleAnchor = { id, mode -> container.windowManager.setAnchorMode(id, mode); persistWorkspace() },
                        onCloseWindow = { id -> container.windowManager.closeWindow(id); persistWorkspace(); container.audioMixer.playSfx(SpatialSfx.WINDOW_CLOSE) },
                        onToggleHideAll = { container.windowManager.toggleHideAll(); persistWorkspace() },
                        onOpenManualContext = { openManualFor("windows") }
                    )

                    JimVrRoute.PHONE_LINK -> PhoneLinkScreen(
                        settings = settings,
                        receiverState = phoneLinkState,
                        senderStatus = phoneLinkSenderStatus,
                        onStartReceiver = { container.phoneLinkReceiver.startReceiver() },
                        onStopReceiver = { container.phoneLinkReceiver.stopReceiver() },
                        onStartSender = { host, port, pin ->
                            pendingPhoneLinkTarget = Triple(host, port, pin)
                            val mpm = getSystemService(Context.MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
                            phoneLinkProjectionLauncher.launch(mpm.createScreenCaptureIntent())
                        },
                        onStopSender = {
                            startService(Intent(this@MainActivity, PhoneLinkSenderService::class.java).setAction(PhoneLinkSenderService.ACTION_STOP))
                        },
                        onOpenManualContext = { openManualFor("phone_link") }
                    )

                    JimVrRoute.RECORDING -> RecordingCenterScreen(
                        settings = settings,
                        capabilities = container.capabilities,
                        recordingState = recordingState,
                        savedRecordings = savedRecordings,
                        onUpdateSettings = ::updateSettings,
                        onStartRecording = {
                            pendingRecordingConfig = settings
                            if (settings.recordMicAudio && ContextCompat.checkSelfPermission(this@MainActivity, Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
                                micPermLauncher.launch(Manifest.permission.RECORD_AUDIO)
                            } else {
                                launchRecordingConsent()
                            }
                        },
                        onPauseRecording = { startService(Intent(this@MainActivity, VrRecordingService::class.java).setAction(VrRecordingService.ACTION_PAUSE)) },
                        onResumeRecording = { startService(Intent(this@MainActivity, VrRecordingService::class.java).setAction(VrRecordingService.ACTION_RESUME)) },
                        onStopRecording = { startService(Intent(this@MainActivity, VrRecordingService::class.java).setAction(VrRecordingService.ACTION_STOP)) },
                        onRefreshRecordings = { scope.launch { refreshRecordings() } },
                        onPlayRecording = { uri -> launchSpatialActivity(cinemaMode = true, videoUri = uri.toString(), forceMono = true) },
                        onShareRecording = { uri ->
                            val share = Intent(Intent.ACTION_SEND).apply {
                                type = "video/mp4"
                                putExtra(Intent.EXTRA_STREAM, uri)
                                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                            }
                            startActivity(Intent.createChooser(share, "Share JIM-VR Clip"))
                        },
                        onDeleteRecording = { uri ->
                            scope.launch {
                                container.recordingRepo.deleteRecording(uri)
                                refreshRecordings()
                            }
                        },
                        onOpenManualContext = { openManualFor("recording") }
                    )

                    JimVrRoute.CALIBRATION -> CalibrationCenterScreen(
                        settings = settings,
                        headPose = headPose,
                        handState = handState,
                        handAccelerator = handAccel,
                        onUpdateSettings = ::updateSettings,
                        onRecenterHead = { container.headTracker.recenter(); container.audioMixer.playSfx(SpatialSfx.PINCH_CONFIRM) },
                        onOpenManualContext = { openManualFor("calibration") }
                    )

                    JimVrRoute.CONTROLLERS -> ControllerCenterScreen(
                        settings = settings,
                        controllers = controllers,
                        lastInputLabel = lastControllerInput,
                        onRefreshControllers = { container.controllerHub.refreshDevices() },
                        onTogglePauseHandOnController = { v -> updateSettings { it.copy(pauseHandOnController = v) } },
                        onOpenManualContext = { openManualFor("controllers") }
                    )

                    JimVrRoute.DEVICE_INFO -> DeviceCompatibilityScreen(
                        settings = settings,
                        capabilities = container.capabilities,
                        thermalLevel = thermalLevel,
                        tempC = tempC,
                        batteryPct = batteryPct,
                        onApplyRecommendedProfile = { p ->
                            updateSettings { it.copy(graphicsProfile = p, autoGraphicsProfile = true) }
                            container.audioMixer.playSfx(SpatialSfx.GOAL_SCORE)
                        },
                        onOpenManualContext = { openManualFor("device_info") }
                    )

                    JimVrRoute.MANUAL -> UserManualScreen(
                        settings = settings,
                        initialGuideId = pendingManualGuideId,
                        onClearInitialGuide = { pendingManualGuideId = null }
                    )

                    JimVrRoute.SETTINGS -> SettingsScreen(
                        settings = settings,
                        capabilities = container.capabilities,
                        onUpdateSettings = ::updateSettings,
                        onTestSpatialAudio = { container.audioMixer.playSpatialTestSweep() },
                        onResetSettingsConfirmed = {
                            scope.launch { container.settingsStore.resetToDefaultsKeepingLanguage() }
                            pushAlert("Settings Reset", "Calibration & preferences restored to safe defaults.")
                        },
                        onReplayOnboarding = { updateSettings { it.copy(onboardingCompleted = false) } },
                        onOpenManualContext = { openManualFor("settings") }
                    )

                    JimVrRoute.NOTIFICATIONS -> NotificationsCenterScreen(
                        settings = settings,
                        alerts = systemAlerts,
                        onClearAlerts = { systemAlerts.clear() },
                        onOpenManualContext = { openManualFor("home") }
                    )
                }
            }

            BottomSpatialDock(
                currentRoute = currentRoute,
                onNavigate = { route ->
                    activeArcadeGameId = null
                    currentRoute = route
                    container.audioMixer.playSfx(SpatialSfx.UI_HOVER)
                }
            )
        }

        if (showQuickSettings) {
            QuickSettingsDialog(
                settings = settings,
                onUpdate = ::updateSettings,
                onRecenter = { container.headTracker.recenter(); container.audioMixer.playSfx(SpatialSfx.PINCH_CONFIRM) },
                onDismiss = { showQuickSettings = false }
            )
        }

        if (showCameraRationale) {
            AlertDialog(
                onDismissRequest = { showCameraRationale = false },
                containerColor = Color(0xFF0E172A),
                title = { Text("Camera Permission (Optional)", color = JimVrColors.TextPrimary) },
                text = { Text(stringResource(R.string.perm_camera_rationale), color = JimVrColors.TextSecondary) },
                confirmButton = {
                    Button(onClick = {
                        showCameraRationale = false
                        cameraPermLauncher.launch(Manifest.permission.CAMERA)
                    }) { Text("Allow Camera") }
                },
                dismissButton = {
                    TextButton(onClick = {
                        showCameraRationale = false
                        val mono = pendingVrLaunchAfterCam ?: false
                        pendingVrLaunchAfterCam = null
                        launchSpatialActivity(cinemaMode = false, videoUri = null, forceMono = mono)
                    }) { Text("Continue Without Camera") }
                }
            )
        }
    }

    private fun requestVrLaunch(forceMono: Boolean) {
        val camOk = ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
        if (!camOk && container.capabilities.hasRearCamera) {
            pendingVrLaunchAfterCam = forceMono
            showCameraRationale = true
        } else {
            launchSpatialActivity(cinemaMode = false, videoUri = null, forceMono = forceMono)
        }
    }

    private fun launchSpatialActivity(cinemaMode: Boolean, videoUri: String?, forceMono: Boolean) {
        val i = Intent(this, XrSpatialActivity::class.java).apply {
            putExtra(XrSpatialActivity.EXTRA_CINEMA_MODE, cinemaMode)
            putExtra(XrSpatialActivity.EXTRA_FORCE_MONO, forceMono)
            if (videoUri != null) putExtra(XrSpatialActivity.EXTRA_VIDEO_URI, videoUri)
        }
        startActivity(i)
    }

    private fun launchRecordingConsent() {
        val mpm = getSystemService(Context.MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
        recordProjectionLauncher.launch(mpm.createScreenCaptureIntent())
    }

    private fun launchVoiceRecognizer(lang: AppLang) {
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, if (lang == AppLang.BN) "bn-BD" else "en-US")
            putExtra(RecognizerIntent.EXTRA_PROMPT, if (lang == AppLang.BN) "বলুন (যেমন: সিনেমা, অরোরা, বাংলা)…" else "Say a command (e.g., Open Cinema, Aurora, Recenter)…")
        }
        runCatching { voiceCommandLauncher.launch(intent) }.onFailure {
            pushAlert("Voice Unavailable", "Speech recognition service is not installed on this device.")
        }
    }

    private fun handleVoiceIntent(intent: VoiceIntent) {
        lifecycleScope.launch {
            when (intent) {
                VoiceIntent.OpenHome -> currentRoute = JimVrRoute.HOME
                VoiceIntent.OpenPlaces -> currentRoute = JimVrRoute.PLACES
                VoiceIntent.OpenCinema -> currentRoute = JimVrRoute.CINEMA
                VoiceIntent.OpenArcade -> currentRoute = JimVrRoute.ARCADE
                VoiceIntent.OpenApps -> currentRoute = JimVrRoute.APPS
                VoiceIntent.OpenWindows -> currentRoute = JimVrRoute.WINDOWS
                VoiceIntent.OpenPhoneLink -> currentRoute = JimVrRoute.PHONE_LINK
                VoiceIntent.OpenRecording -> currentRoute = JimVrRoute.RECORDING
                VoiceIntent.OpenCalibration -> currentRoute = JimVrRoute.CALIBRATION
                VoiceIntent.OpenManual -> currentRoute = JimVrRoute.MANUAL
                VoiceIntent.OpenSettings -> currentRoute = JimVrRoute.SETTINGS
                VoiceIntent.LaunchVrMode -> requestVrLaunch(forceMono = false)
                VoiceIntent.RecenterHead -> container.headTracker.recenter()
                VoiceIntent.SwitchLanguage -> container.settingsStore.update {
                    it.copy(language = if (it.language == AppLang.EN) AppLang.BN else AppLang.EN)
                }
                is VoiceIntent.SelectPlace -> {
                    container.settingsStore.update { it.copy(activePlaceId = intent.placeId) }
                    currentRoute = JimVrRoute.PLACES
                }
                is VoiceIntent.LaunchGame -> {
                    activeArcadeGameId = intent.gameId
                    currentRoute = JimVrRoute.ARCADE
                }
                is VoiceIntent.Unknown -> pushAlert("Voice Command", "Heard: \"${intent.rawText}\"")
            }
            container.audioMixer.playSfx(SpatialSfx.PINCH_CONFIRM)
        }
    }

    private fun runImageOcr(uri: Uri) {
        lifecycleScope.launch {
            val bmp = withContext(Dispatchers.IO) {
                runCatching {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                        ImageDecoder.decodeBitmap(ImageDecoder.createSource(contentResolver, uri)) { dec, _, _ ->
                            dec.isMutableRequired = false
                        }
                    } else {
                        @Suppress("DEPRECATION")
                        MediaStore.Images.Media.getBitmap(contentResolver, uri)
                    }
                }.getOrNull()
            } ?: return@launch
            container.ocrEngine.recognizeBitmap(bmp) { src, dst ->
                if (src.isNotBlank()) {
                    lifecycleScope.launch {
                        withContext(Dispatchers.IO) { container.localDb.addOcrTranslation(src, dst) }
                        reloadLocalData()
                        pushAlert("Onubad OCR", "$src → $dst")
                    }
                }
            }
        }
    }

    private suspend fun reloadLocalData() = withContext(Dispatchers.IO) {
        notes = container.localDb.getNotes()
        folders = container.localDb.getFolders()
        bestScores = container.localDb.getBestScores()
        achievements = container.localDb.getUnlockedAchievements()
        gameHistory = container.localDb.getGameHistory()
        ocrHistory = container.localDb.getOcrHistory()
    }

    private suspend fun refreshInstalledApps() {
        val shizukuOk = container.shizukuBridge.status.value.permissionGranted
        installedApps = container.installedAppsScanner.scanInstalled(shizukuOk)
    }

    private suspend fun refreshRecordings() {
        savedRecordings = container.recordingRepo.listRecordings()
    }

    private fun pushAlert(title: String, msg: String) {
        if (systemAlerts.size > 20) systemAlerts.removeAt(systemAlerts.lastIndex)
        systemAlerts.add(0, title to msg)
    }

    private fun createLocalizedContext(base: Context, lang: AppLang): Context {
        val locale = Locale(lang.code)
        Locale.setDefault(locale)
        val cfg = Configuration(base.resources.configuration)
        cfg.setLocale(locale)
        return base.createConfigurationContext(cfg)
    }

    override fun onKeyDown(keyCode: Int, event: KeyEvent): Boolean {
        val act = container.controllerHub.onKeyEvent(event)
        if (act == "RECENTER") {
            container.headTracker.recenter()
            return true
        }
        return super.onKeyDown(keyCode, event)
    }

    override fun onResume() {
        super.onResume()
        container.headTracker.start()
        container.controllerHub.refreshDevices()
    }

    override fun onPause() {
        container.headTracker.stop()
        super.onPause()
    }

    override fun onDestroy() {
        container.shizukuBridge.unregisterListeners()
        super.onDestroy()
    }
}
