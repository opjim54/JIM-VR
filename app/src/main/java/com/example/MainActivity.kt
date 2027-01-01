package com.example

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.ActivityInfo
import android.content.pm.PackageManager
import android.media.projection.MediaProjectionManager
import android.os.Build
import android.os.Bundle
import android.speech.RecognizerIntent
import android.view.KeyEvent
import android.view.MotionEvent
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.AppLanguage
import com.example.core.LocalBrandName
import com.example.core.LocalLanguage
import com.example.core.LocalStrings
import com.example.core.ThermalLevel
import com.example.core.VrDestination
import com.example.core.VrGameCatalog
import com.example.core.stringsFor
import com.example.engine.ControllerAction
import com.example.engine.GazePinchDispatcher
import com.example.engine.RecordingConfig
import com.example.engine.VoiceAction
import com.example.engine.VoiceCommandParser
import com.example.engine.VrRecordingService
import com.example.ui.components.SpatialBackdrop
import com.example.ui.components.StereoVrFrame
import com.example.ui.places.ImmersivePlaceScreen
import com.example.ui.places.PlacesLibraryScreen
import com.example.ui.screens.AirDrawScreen
import com.example.ui.screens.AppLibraryScreen
import com.example.ui.screens.ArcadeGameScreen
import com.example.ui.screens.BrowserPane
import com.example.ui.screens.CalculatorPane
import com.example.ui.screens.CalibrationCenterScreen
import com.example.ui.screens.CameraPane
import com.example.ui.screens.CinemaModeScreen
import com.example.ui.screens.ClockPane
import com.example.ui.screens.CompanionControllerScreen
import com.example.ui.screens.DeviceInfoScreen
import com.example.ui.screens.DownloadsScreen
import com.example.ui.screens.FileManagerPane
import com.example.ui.screens.FloatingRoomScreen
import com.example.ui.screens.HandGuideScreen
import com.example.ui.screens.KopaGameScreen
import com.example.ui.screens.MediaPlayerPane
import com.example.ui.screens.MissionsScreen
import com.example.ui.screens.NotesPane
import com.example.ui.screens.NotificationsScreen
import com.example.ui.screens.OnubadPane
import com.example.ui.screens.PhotosPane
import com.example.ui.screens.RecordingDashboardScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.SetupWizardScreen
import com.example.ui.screens.SpatialLauncherScreen
import com.example.ui.screens.StandaloneToolScreen
import com.example.ui.screens.TeleprompterPane
import com.example.ui.screens.VrArcadeScreen
import com.example.ui.spatial.QuickSettingsSheet
import com.example.ui.spatial.UniversalFloatingDock
import com.example.ui.theme.AirXrTheme
import com.example.ui.viewmodel.AirXrViewModel
import kotlinx.coroutines.delay

class MainActivity : ComponentActivity() {
    private val viewModel: AirXrViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        WindowCompat.getInsetsController(window, window.decorView).apply {
            isAppearanceLightStatusBars = false
            isAppearanceLightNavigationBars = false
        }
        setContent {
            AirXrTheme {
                AirXrRoot(
                    viewModel = viewModel,
                    onUpdateOrientation = { lockLandscape ->
                        requestedOrientation = if (lockLandscape) {
                            ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
                        } else {
                            ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
                        }
                    },
                    onUpdateRefreshRate = { hz ->
                        window.attributes = window.attributes.apply {
                            preferredRefreshRate = hz
                        }
                    },
                )
            }
        }
    }

    override fun onResume() {
        super.onResume()
        viewModel.headTracker.start()
        viewModel.ambientAudio.onResume()
        viewModel.thermalGuard.start()
        viewModel.controllerManager.start()
        if (viewModel.settings.value.arCore6DofEnabled && viewModel.capabilities.arCore6DofSupported) {
            viewModel.arCoreTracker.startIfSupported(this)
        }
    }

    override fun onPause() {
        viewModel.headTracker.stop()
        viewModel.ambientAudio.onPause()
        viewModel.thermalGuard.stop()
        viewModel.controllerManager.stop()
        viewModel.arCoreTracker.stop()
        super.onPause()
    }

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        if (viewModel.controllerManager.handleKeyEvent(event)) return true
        return super.dispatchKeyEvent(event)
    }

    override fun dispatchGenericMotionEvent(event: MotionEvent): Boolean {
        if (viewModel.controllerManager.handleMotionEvent(event)) return true
        return super.dispatchGenericMotionEvent(event)
    }
}

@Composable
fun AirXrRoot(
    viewModel: AirXrViewModel,
    onUpdateOrientation: (Boolean) -> Unit = {},
    onUpdateRefreshRate: (Float) -> Unit = {},
) {
    val context = LocalContext.current
    val rootView = LocalView.current
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val destination by viewModel.destination.collectAsStateWithLifecycle()
    val headPose by viewModel.headPose.collectAsStateWithLifecycle()
    val handCursor by viewModel.handCursor.collectAsStateWithLifecycle()
    val measuredFps by viewModel.measuredFps.collectAsStateWithLifecycle()
    val hasCameraPermission by viewModel.hasCameraPermission.collectAsStateWithLifecycle()
    val windows by viewModel.windows.collectAsStateWithLifecycle()
    val notes by viewModel.notes.collectAsStateWithLifecycle()
    val translationHistory by viewModel.translationHistory.collectAsStateWithLifecycle()
    val selectedPhotos by viewModel.selectedPhotoUris.collectAsStateWithLifecycle()
    val cinemaUri by viewModel.cinemaMediaUri.collectAsStateWithLifecycle()
    val cinemaIsVideo by viewModel.cinemaIsVideo.collectAsStateWithLifecycle()
    val activeArcadeGameId by viewModel.activeArcadeGameId.collectAsStateWithLifecycle()
    val thermalStatus by viewModel.thermalStatus.collectAsStateWithLifecycle()
    val connectedControllers by viewModel.controllerManager.devices.collectAsStateWithLifecycle()
    val recordings by viewModel.recordings.collectAsStateWithLifecycle()
    val notifications by viewModel.notifications.collectAsStateWithLifecycle()
    val showQuickSettings by viewModel.showQuickSettings.collectAsStateWithLifecycle()
    val companionListening by viewModel.companionEngine.isListening.collectAsStateWithLifecycle()
    val companionStatus by viewModel.companionEngine.status.collectAsStateWithLifecycle()
    val browserUrl by viewModel.browserInitialUrl.collectAsStateWithLifecycle()
    val controllerAction by viewModel.controllerEvents.collectAsStateWithLifecycle()

    val isRecording by VrRecordingService.isRecording.collectAsStateWithLifecycle()
    val isRecPaused by VrRecordingService.isPaused.collectAsStateWithLifecycle()
    val recordingStartMs by VrRecordingService.recordingStartMs.collectAsStateWithLifecycle()
    val lastSavedEvent by VrRecordingService.lastSavedEvent.collectAsStateWithLifecycle()
    val lastRecError by VrRecordingService.lastError.collectAsStateWithLifecycle()

    var recordingSeconds by remember { mutableIntStateOf(0) }
    var pendingRecStartAfterPerm by remember { mutableStateOf(false) }
    val strings = stringsFor(settings.language)
    val effectiveQuality = viewModel.effectiveGraphicsQuality()
    val throttleMs = when (thermalStatus.level) {
        ThermalLevel.CRITICAL -> 100L
        ThermalLevel.HOT -> 66L
        else -> 34L
    }

    // Apply supported refresh rate honestly (only 90Hz when hardware reports support)
    LaunchedEffect(settings.targetFps) {
        val hz = if (settings.targetFps >= 90 && viewModel.capabilities.supports90Hz) 90f else 60f
        onUpdateRefreshRate(hz)
    }

    // Auto landscape lock when SBS VR headset mode is enabled
    LaunchedEffect(settings.sbsVrMode, settings.autoLandscapeInSbs) {
        onUpdateOrientation(settings.sbsVrMode && settings.autoLandscapeInSbs)
    }

    // Live recording timer (ignores paused time)
    LaunchedEffect(isRecording, isRecPaused, recordingStartMs) {
        if (!isRecording || recordingStartMs == 0L) {
            recordingSeconds = 0
            return@LaunchedEffect
        }
        while (isRecording) {
            if (!isRecPaused) {
                recordingSeconds = ((System.currentTimeMillis() - recordingStartMs) / 1000L).toInt().coerceAtLeast(0)
            }
            delay(500L)
        }
    }

    LaunchedEffect(lastSavedEvent) {
        if (lastSavedEvent > 0L) {
            Toast.makeText(context, strings.recSaved, Toast.LENGTH_SHORT).show()
            viewModel.refreshRecordings()
        }
    }

    val screenCaptureLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult(),
    ) { result ->
        val data = result.data
        if (result.resultCode == Activity.RESULT_OK && data != null) {
            val cfg = RecordingConfig(
                mode = settings.recMode,
                targetHeight = settings.recResolutionHeight,
                fps = settings.recFps,
                bitrateMbps = settings.recBitrateMbps,
                captureMic = settings.recMicAudio,
            )
            VrRecordingService.start(context, result.resultCode, data, cfg)
        } else {
            Toast.makeText(context, strings.recDenied, Toast.LENGTH_SHORT).show()
        }
    }

    fun launchProjectionPrompt() {
        val pm = context.getSystemService(MediaProjectionManager::class.java)
        if (pm != null) {
            screenCaptureLauncher.launch(pm.createScreenCaptureIntent())
        }
    }

    val recPermissionsLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions(),
    ) {
        if (pendingRecStartAfterPerm) {
            pendingRecStartAfterPerm = false
            launchProjectionPrompt()
        }
    }

    val toggleRecording: () -> Unit = {
        if (isRecording) {
            VrRecordingService.stop(context)
        } else {
            val needed = mutableListOf<String>()
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
            ) {
                needed.add(Manifest.permission.POST_NOTIFICATIONS)
            }
            if (settings.recMicAudio &&
                ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED
            ) {
                needed.add(Manifest.permission.RECORD_AUDIO)
            }
            if (needed.isNotEmpty()) {
                pendingRecStartAfterPerm = true
                recPermissionsLauncher.launch(needed.toTypedArray())
            } else {
                launchProjectionPrompt()
            }
        }
    }

    val cameraLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        viewModel.setCameraPermissionGranted(granted)
        if (granted && !settings.passthroughEnabled) {
            viewModel.togglePassthrough()
        }
    }

    val gazeDispatcher = remember {
        GazePinchDispatcher(
            onDwellProgress = viewModel::updateDwellProgress,
            onClickHaptic = { viewModel.haptics.click(settings.hapticsEnabled) },
        )
    }

    // Dispatch controller actions
    LaunchedEffect(controllerAction) {
        val act = controllerAction ?: return@LaunchedEffect
        when (act) {
            ControllerAction.SELECT -> gazeDispatcher.clickNow(rootView, handCursor.normX, handCursor.normY, settings.sbsVrMode)
            ControllerAction.BACK -> viewModel.navigateBack()
            ControllerAction.MENU -> viewModel.toggleQuickSettings()
            ControllerAction.RECENTER -> viewModel.recenterGaze()
            ControllerAction.SCROLL_UP -> gazeDispatcher.scrollBy(rootView, handCursor.normX, handCursor.normY, 2.2f, settings.sbsVrMode)
            ControllerAction.SCROLL_DOWN -> gazeDispatcher.scrollBy(rootView, handCursor.normX, handCursor.normY, -2.2f, settings.sbsVrMode)
            ControllerAction.TOGGLE_SBS -> viewModel.toggleSbsMode()
            ControllerAction.RECORD -> toggleRecording()
        }
        viewModel.consumeControllerAction()
    }

    // Dispatch gaze dwell & pinch MotionEvents across UI (including SBS mapping & head-gaze fallback)
    LaunchedEffect(handCursor.normX, handCursor.normY, handCursor.isPinching, handCursor.isDetected, settings.gazeClickEnabled, settings.sbsVrMode, settings.dwellDurationMs, destination) {
        if (destination != VrDestination.KOPA_GAME && destination != VrDestination.HAND_GUIDE) {
            val activeCursor = if (handCursor.isDetected) {
                handCursor
            } else if (settings.sbsVrMode && settings.gazeClickEnabled) {
                handCursor.copy(normX = 0.5f, normY = 0.5f, isDetected = true, sourceLabel = "GAZE")
            } else {
                handCursor
            }
            val allow = (settings.handTrackingEnabled || settings.gazeClickEnabled) &&
                (activeCursor.sourceLabel.startsWith("CAM") || activeCursor.sourceLabel == "PAD" || activeCursor.sourceLabel == "PHONE" || activeCursor.sourceLabel == "GAZE")
            gazeDispatcher.process(
                rootView = rootView,
                cursor = activeCursor,
                enabled = allow && settings.gazeClickEnabled,
                sbsEnabled = settings.sbsVrMode,
                dwellDurationMs = settings.dwellDurationMs,
            )
        }
    }

    LaunchedEffect(Unit) {
        val granted = ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
        viewModel.setCameraPermissionGranted(granted)
    }

    // Real VSync FPS meter + ARCore frame pump when active
    LaunchedEffect(settings.targetFps) {
        var frames = 0
        var windowStart = 0L
        while (true) {
            withFrameNanos { now ->
                if (windowStart == 0L) windowStart = now
                frames++
                if (viewModel.arCoreTracker.isRunning) {
                    viewModel.arCoreTracker.updateFrame()
                }
                val elapsed = now - windowStart
                if (elapsed >= 1_000_000_000L) {
                    viewModel.updateMeasuredFps(((frames * 1_000_000_000L) / elapsed).toInt())
                    frames = 0
                    windowStart = now
                }
            }
        }
    }

    val voiceLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult(),
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val spoken = result.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()
            if (!spoken.isNullOrBlank()) {
                when (val action = VoiceCommandParser.parse(spoken)) {
                    is VoiceAction.OpenDestination -> viewModel.navigate(action.destination)
                    is VoiceAction.OpenGame -> viewModel.launchArcadeGame(VrGameCatalog.byId(action.gameId))
                    is VoiceAction.SetEnvironment -> viewModel.setEnvironment(action.environment)
                    is VoiceAction.SetLanguage -> viewModel.setLanguage(action.language)
                    VoiceAction.ToggleSbs -> viewModel.toggleSbsMode()
                    VoiceAction.ToggleSpatialAudio -> viewModel.toggleSpatialAudio()
                    VoiceAction.ToggleRecording -> toggleRecording()
                    VoiceAction.Recenter -> viewModel.recenterGaze()
                    is VoiceAction.Unknown -> Toast.makeText(context, "\"${action.rawText}\"", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    val launchVoiceCommand: () -> Unit = {
        runCatching {
            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                putExtra(
                    RecognizerIntent.EXTRA_PROMPT,
                    if (settings.language == AppLanguage.BN) "বলুন: সিনেমা, গেম, প্লেসেস, আঁকো, বাংলা..."
                    else "Say: Cinema, Games, Places, Draw, Bangla...",
                )
            }
            voiceLauncher.launch(intent)
        }.onFailure {
            Toast.makeText(
                context,
                if (settings.language == AppLanguage.BN) "এই ডিভাইসে ভয়েস সার্ভিস নেই।" else "Speech service unavailable on this device.",
                Toast.LENGTH_SHORT,
            ).show()
        }
    }

    val togglePassthroughWithPermission: () -> Unit = {
        if (!settings.passthroughEnabled && !hasCameraPermission) {
            cameraLauncher.launch(Manifest.permission.CAMERA)
        } else {
            viewModel.togglePassthrough()
        }
    }

    val showDock = destination !in setOf(
        VrDestination.SETUP_WIZARD,
        VrDestination.IMMERSIVE_PLACE,
        VrDestination.KOPA_GAME,
        VrDestination.ARCADE_GAME,
        VrDestination.CINEMA,
    )

    CompositionLocalProvider(
        LocalStrings provides strings,
        LocalLanguage provides settings.language,
        LocalBrandName provides settings.brandName,
    ) {
        StereoVrFrame(
            sbsEnabled = settings.sbsVrMode,
            ipdMm = settings.ipdMm,
            fovScale = settings.fovScale,
            lensVignette = settings.lensVignette,
            barrelDistortion = settings.barrelDistortion,
            handCursor = handCursor,
            showHandReticle = settings.handTrackingEnabled,
            chromaticCorrection = settings.chromaticCorrection,
            screenSeparationDp = settings.screenSeparationDp,
            eyeAlignOffsetX = settings.eyeAlignOffsetX,
            eyeAlignOffsetY = settings.eyeAlignOffsetY,
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                if (destination != VrDestination.CINEMA && destination != VrDestination.KOPA_GAME) {
                    SpatialBackdrop(
                        environment = settings.environment,
                        headPose = headPose,
                        passthroughEnabled = settings.passthroughEnabled,
                        hasCameraPermission = hasCameraPermission,
                        handTrackingEnabled = settings.handTrackingEnabled,
                        handSensitivity = settings.handSensitivity,
                        onHandState = viewModel::updateHandCursor,
                        lightingMode = settings.placeLightingMode,
                        brightness = settings.placeBrightness,
                        quality = effectiveQuality,
                        animationIntensity = settings.animationIntensity,
                        useFrontCameraHands = settings.useFrontCameraHands,
                        palmMenuEnabled = settings.palmMenuEnabled,
                        throttleIntervalMs = throttleMs,
                        onPalmMenuToggle = viewModel::toggleQuickSettings,
                        onLumaFrame = viewModel.headTracker::feedCameraLuma,
                        suppressCameraForController = connectedControllers.isNotEmpty() && !settings.passthroughEnabled,
                    )
                }

                Crossfade(targetState = destination, animationSpec = tween(220), label = "vr_route") { dest ->
                    when (dest) {
                        VrDestination.SETUP_WIZARD -> SetupWizardScreen(
                            settings = settings,
                            capabilities = viewModel.capabilities,
                            hasCameraPermission = hasCameraPermission,
                            handCursor = handCursor,
                            onSelectLanguage = viewModel::setLanguage,
                            onSelectViewerProfile = viewModel::applyViewerProfile,
                            onCameraGranted = viewModel::setCameraPermissionGranted,
                            onCompleteSetup = viewModel::completeSetup,
                        )

                        VrDestination.LAUNCHER -> SpatialLauncherScreen(
                            settings = settings,
                            headPose = headPose,
                            handCursor = handCursor,
                            measuredFps = measuredFps,
                            isRecording = isRecording,
                            recordingSeconds = recordingSeconds,
                            onNavigate = viewModel::navigate,
                            onToggleLanguage = viewModel::toggleLanguage,
                            onToggleSbs = viewModel::toggleSbsMode,
                            onTogglePassthrough = togglePassthroughWithPermission,
                            onToggleSpatialAudio = viewModel::toggleSpatialAudio,
                            onToggleRecording = toggleRecording,
                            onVoiceCommand = launchVoiceCommand,
                            onRecenter = viewModel::recenterGaze,
                        )

                        VrDestination.APP_LIBRARY -> AppLibraryScreen(
                            settings = settings,
                            measuredFps = measuredFps,
                            onBack = viewModel::navigateBack,
                            onToggleLanguage = viewModel::toggleLanguage,
                            onNavigate = viewModel::navigate,
                            onToggleFavoriteApp = viewModel::toggleFavoriteApp,
                            onOpenWebUrl = viewModel::openWebUrl,
                        )

                        VrDestination.PLACES -> PlacesLibraryScreen(
                            settings = settings,
                            headPose = headPose,
                            measuredFps = measuredFps,
                            onBack = viewModel::navigateBack,
                            onToggleLanguage = viewModel::toggleLanguage,
                            onSelectPlace = viewModel::setEnvironment,
                            onEnterImmersive = { env ->
                                viewModel.setEnvironment(env)
                                viewModel.navigate(VrDestination.IMMERSIVE_PLACE)
                            },
                            onToggleFavorite = viewModel::toggleFavoritePlace,
                            onSetLighting = viewModel::setPlaceLightingMode,
                            onSetBrightness = viewModel::setPlaceBrightness,
                            onSetAmbientVolume = viewModel::setAmbientVolume,
                            onSetQuality = viewModel::setGraphicsQuality,
                            onSetAutoSwitchMinutes = viewModel::setAutoSwitchIntervalMin,
                        )

                        VrDestination.IMMERSIVE_PLACE -> ImmersivePlaceScreen(
                            settings = settings,
                            headPose = headPose,
                            onExitHome = { viewModel.navigate(VrDestination.LAUNCHER) },
                            onNextPlace = viewModel::nextPlace,
                            onSetLighting = viewModel::setPlaceLightingMode,
                            onSetAmbientVolume = viewModel::setAmbientVolume,
                        )

                        VrDestination.VR_ARCADE -> VrArcadeScreen(
                            settings = settings,
                            measuredFps = measuredFps,
                            onBack = viewModel::navigateBack,
                            onToggleLanguage = viewModel::toggleLanguage,
                            onPlayGame = viewModel::launchArcadeGame,
                            onToggleFavorite = viewModel::toggleFavoriteGame,
                            onOpenMissions = { viewModel.navigate(VrDestination.MISSIONS) },
                            onSetDifficulty = viewModel::setArcadeDifficulty,
                        )

                        VrDestination.ARCADE_GAME -> {
                            val activeGame = VrGameCatalog.byId(activeArcadeGameId)
                            val savedBest = remember(settings.gameBestScoresCsv, activeGame.id) {
                                settings.gameBestScoresCsv.split(',')
                                    .firstOrNull { it.startsWith("${activeGame.id}:") }
                                    ?.substringAfter(':')?.toIntOrNull() ?: 0
                            }
                            ArcadeGameScreen(
                                game = activeGame,
                                bestScore = savedBest,
                                soundEnabled = settings.kopaSoundEnabled,
                                spatialEnabled = settings.spatialAudioEnabled,
                                reverbMix = settings.spatialReverbMix,
                                roomPreset = settings.spatialRoomPreset,
                                headPose = headPose,
                                measuredFps = measuredFps,
                                onBack = viewModel::navigateBack,
                                onToggleLanguage = viewModel::toggleLanguage,
                                onSessionFinished = viewModel::recordArcadeSession,
                                onDrawStrokeCount = viewModel::recordDrawStrokes,
                                onHitHaptic = { viewModel.haptics.slice(settings.hapticsEnabled) },
                                onHazardHaptic = { viewModel.haptics.heavy(settings.hapticsEnabled) },
                                difficulty = settings.arcadeDifficulty,
                                handCursor = handCursor,
                            )
                        }

                        VrDestination.AIR_DRAW -> AirDrawScreen(
                            measuredFps = measuredFps,
                            headPose = headPose,
                            onBack = viewModel::navigateBack,
                            onToggleLanguage = viewModel::toggleLanguage,
                            onStrokeAdded = viewModel::recordDrawStrokes,
                            handCursor = handCursor,
                        )

                        VrDestination.MISSIONS -> MissionsScreen(
                            settings = settings,
                            measuredFps = measuredFps,
                            onBack = viewModel::navigateBack,
                            onToggleLanguage = viewModel::toggleLanguage,
                        )

                        VrDestination.FLOATING_ROOM -> FloatingRoomScreen(
                            settings = settings,
                            headPose = headPose,
                            windows = windows,
                            notes = notes,
                            translationHistory = translationHistory,
                            selectedPhotoUris = selectedPhotos,
                            recordings = recordings,
                            hasCameraPermission = hasCameraPermission,
                            measuredFps = measuredFps,
                            onBack = viewModel::navigateBack,
                            onToggleLanguage = viewModel::toggleLanguage,
                            onCameraGranted = viewModel::setCameraPermissionGranted,
                            onOpenWindow = viewModel::openWindow,
                            onCloseWindow = viewModel::closeWindow,
                            onBringToFront = viewModel::bringWindowToFront,
                            onMoveWindow = viewModel::moveWindow,
                            onResizeWindow = viewModel::resizeWindow,
                            onToggleMinimize = viewModel::toggleMinimizeWindow,
                            onToggleMaximize = viewModel::toggleMaximizeWindow,
                            onTogglePinWorld = viewModel::togglePinWorldWindow,
                            onResetWindows = viewModel::resetWindows,
                            onAddNote = viewModel::addNote,
                            onDeleteNote = viewModel::deleteNote,
                            onTranslate = viewModel::translateText,
                            onClearTranslations = viewModel::clearTranslationHistory,
                            onAddPhotos = viewModel::addPhotos,
                            onOpenInCinema = { uri ->
                                viewModel.setCinemaMedia(uri, isVideo = true)
                                viewModel.navigate(VrDestination.CINEMA)
                            },
                            onRefreshRecordings = viewModel::refreshRecordings,
                            onDeleteRecording = viewModel::deleteRecording,
                        )

                        VrDestination.CINEMA -> CinemaModeScreen(
                            settings = settings,
                            headPose = headPose,
                            mediaUri = cinemaUri,
                            isVideo = cinemaIsVideo,
                            measuredFps = measuredFps,
                            spatialAudio = viewModel.spatialAudio,
                            onBack = viewModel::navigateBack,
                            onToggleLanguage = viewModel::toggleLanguage,
                            onSetMedia = viewModel::setCinemaMedia,
                            onToggleSpatialAudio = viewModel::toggleSpatialAudio,
                            onTestSpatialAudio = viewModel::testSpatialAudioPing,
                            onSetCinemaEnv = viewModel::setCinemaEnvPreset,
                            onSetAmbientTone = viewModel::setCinemaAmbientTone,
                            onSetAmbientIntensity = viewModel::setCinemaAmbientIntensity,
                            onSetTheaterPreset = viewModel::setCinemaTheaterPreset,
                        )

                        VrDestination.MEDIA_PLAYER -> StandaloneToolScreen("Media Player", measuredFps, viewModel::navigateBack, viewModel::toggleLanguage) {
                            MediaPlayerPane(onOpenInCinema = { uri ->
                                viewModel.setCinemaMedia(uri, isVideo = true)
                                viewModel.navigate(VrDestination.CINEMA)
                            })
                        }

                        VrDestination.KOPA_GAME -> KopaGameScreen(
                            bestScore = settings.kopaBestScore,
                            maxLevel = settings.kopaMaxLevel,
                            soundEnabled = settings.kopaSoundEnabled,
                            spatialAudioEnabled = settings.spatialAudioEnabled,
                            spatialReverbMix = settings.spatialReverbMix,
                            spatialRoomPreset = settings.spatialRoomPreset,
                            handCursor = handCursor,
                            measuredFps = measuredFps,
                            onBack = viewModel::navigateBack,
                            onToggleLanguage = viewModel::toggleLanguage,
                            onToggleSound = viewModel::toggleKopaSound,
                            onNewProgress = viewModel::saveKopaProgress,
                            onSliceHaptic = { viewModel.haptics.slice(settings.hapticsEnabled) },
                            onBombHaptic = { viewModel.haptics.heavy(settings.hapticsEnabled) },
                        )

                        VrDestination.ONUBAD -> StandaloneToolScreen(strings.onubadTitle, measuredFps, viewModel::navigateBack, viewModel::toggleLanguage) {
                            OnubadPane(translationHistory, settings.defaultKeyboardBangla, hasCameraPermission, viewModel::setCameraPermissionGranted, viewModel::translateText, viewModel::clearTranslationHistory)
                        }

                        VrDestination.NOTES -> StandaloneToolScreen(strings.notesTitle, measuredFps, viewModel::navigateBack, viewModel::toggleLanguage) {
                            NotesPane(notes, settings.defaultKeyboardBangla, viewModel::addNote, viewModel::deleteNote)
                        }

                        VrDestination.CALCULATOR -> StandaloneToolScreen(strings.calcTitle, measuredFps, viewModel::navigateBack, viewModel::toggleLanguage) {
                            CalculatorPane()
                        }

                        VrDestination.PHOTOS -> StandaloneToolScreen(strings.photosTitle, measuredFps, viewModel::navigateBack, viewModel::toggleLanguage) {
                            PhotosPane(selectedPhotos, viewModel::addPhotos)
                        }

                        VrDestination.TELEPROMPTER -> StandaloneToolScreen(strings.prompterTitle, measuredFps, viewModel::navigateBack, viewModel::toggleLanguage) {
                            TeleprompterPane()
                        }

                        VrDestination.CLOCK -> StandaloneToolScreen("Clock & Timer", measuredFps, viewModel::navigateBack, viewModel::toggleLanguage) {
                            ClockPane()
                        }

                        VrDestination.CAMERA_APP -> StandaloneToolScreen("VR Camera", measuredFps, viewModel::navigateBack, viewModel::toggleLanguage) {
                            CameraPane(hasCameraPermission, viewModel::setCameraPermissionGranted)
                        }

                        VrDestination.FILE_MANAGER -> StandaloneToolScreen("File Manager", measuredFps, viewModel::navigateBack, viewModel::toggleLanguage) {
                            FileManagerPane(
                                recordings = recordings,
                                onRefresh = viewModel::refreshRecordings,
                                onOpenVideo = { uri ->
                                    viewModel.setCinemaMedia(uri, isVideo = true)
                                    viewModel.navigate(VrDestination.CINEMA)
                                },
                                onDelete = viewModel::deleteRecording,
                            )
                        }

                        VrDestination.BROWSER -> StandaloneToolScreen(strings.browserTitle, measuredFps, viewModel::navigateBack, viewModel::toggleLanguage) {
                            BrowserPane(initialUrl = browserUrl)
                        }

                        VrDestination.YOUTUBE -> StandaloneToolScreen(strings.youtubeTitle, measuredFps, viewModel::navigateBack, viewModel::toggleLanguage) {
                            BrowserPane(initialUrl = "https://m.youtube.com", isYoutubeHub = true)
                        }

                        VrDestination.RECORDING_DASHBOARD -> RecordingDashboardScreen(
                            settings = settings,
                            capabilities = viewModel.capabilities,
                            isRecording = isRecording,
                            isPaused = isRecPaused,
                            recordingSeconds = recordingSeconds,
                            lastError = lastRecError,
                            recordings = recordings,
                            measuredFps = measuredFps,
                            onBack = viewModel::navigateBack,
                            onToggleLanguage = viewModel::toggleLanguage,
                            onSetMode = viewModel::setRecMode,
                            onSetResolution = viewModel::setRecResolution,
                            onSetFps = viewModel::setRecFps,
                            onSetBitrate = viewModel::setRecBitrate,
                            onToggleMic = viewModel::toggleRecMic,
                            onStartOrStop = toggleRecording,
                            onPauseOrResume = {
                                if (isRecPaused) VrRecordingService.resume(context) else VrRecordingService.pause(context)
                            },
                            onRefreshHistory = viewModel::refreshRecordings,
                            onPlayRecording = { uri ->
                                viewModel.setCinemaMedia(uri, isVideo = true)
                                viewModel.navigate(VrDestination.CINEMA)
                            },
                            onDeleteRecording = viewModel::deleteRecording,
                        )

                        VrDestination.DOWNLOADS -> DownloadsScreen(
                            recordings = recordings,
                            measuredFps = measuredFps,
                            onBack = viewModel::navigateBack,
                            onToggleLanguage = viewModel::toggleLanguage,
                            onPlayMedia = { uri ->
                                viewModel.setCinemaMedia(uri, isVideo = true)
                                viewModel.navigate(VrDestination.CINEMA)
                            },
                            onDeleteMedia = viewModel::deleteRecording,
                        )

                        VrDestination.NOTIFICATIONS -> NotificationsScreen(
                            notifications = notifications,
                            measuredFps = measuredFps,
                            onBack = viewModel::navigateBack,
                            onToggleLanguage = viewModel::toggleLanguage,
                            onMarkAllRead = viewModel::markAllNotificationsRead,
                            onClearAll = viewModel::clearNotifications,
                        )

                        VrDestination.CALIBRATION_CENTER -> CalibrationCenterScreen(
                            settings = settings,
                            capabilities = viewModel.capabilities,
                            measuredFps = measuredFps,
                            onBack = viewModel::navigateBack,
                            onToggleLanguage = viewModel::toggleLanguage,
                            onSelectViewerProfile = viewModel::applyViewerProfile,
                            onSetIpd = viewModel::setIpdMm,
                            onSetFov = viewModel::setFovScale,
                            onSetBarrel = viewModel::setBarrelDistortion,
                            onSetChromatic = viewModel::setChromaticCorrection,
                            onSetVignette = viewModel::setLensVignette,
                            onSetSeparationDp = viewModel::setScreenSeparationDp,
                            onSetEyeAlignX = viewModel::setEyeAlignOffsetX,
                            onSetEyeAlignY = viewModel::setEyeAlignOffsetY,
                            onToggleSbs = viewModel::toggleSbsMode,
                            onResetCalibration = viewModel::resetCalibration,
                        )

                        VrDestination.DEVICE_INFO -> DeviceInfoScreen(
                            capabilities = viewModel.capabilities,
                            thermalStatus = thermalStatus,
                            measuredFps = measuredFps,
                            onBack = viewModel::navigateBack,
                            onToggleLanguage = viewModel::toggleLanguage,
                        )

                        VrDestination.COMPANION_CONTROLLER -> CompanionControllerScreen(
                            engine = viewModel.companionEngine,
                            isListening = companionListening,
                            statusText = companionStatus,
                            measuredFps = measuredFps,
                            onBack = viewModel::navigateBack,
                            onToggleLanguage = viewModel::toggleLanguage,
                            onToggleHost = viewModel::toggleCompanionHost,
                        )

                        VrDestination.HAND_GUIDE -> HandGuideScreen(
                            settings = settings,
                            hasCameraPermission = hasCameraPermission,
                            handCursor = handCursor,
                            measuredFps = measuredFps,
                            onBack = viewModel::navigateBack,
                            onToggleLanguage = viewModel::toggleLanguage,
                            onCameraPermissionResult = viewModel::setCameraPermissionGranted,
                            onSensitivityChange = viewModel::setHandSensitivity,
                            onRecenter = viewModel::recenterGaze,
                            onUpdateCursor = viewModel::updateHandCursor,
                            onToggleFrontCamera = viewModel::toggleFrontCameraHands,
                        )

                        VrDestination.SETTINGS -> SettingsScreen(
                            settings = settings,
                            capabilities = viewModel.capabilities,
                            connectedControllers = connectedControllers,
                            measuredFps = measuredFps,
                            onBack = viewModel::navigateBack,
                            onSelectLanguage = viewModel::setLanguage,
                            onSetBrandName = viewModel::setBrandName,
                            onToggleFpsLock = viewModel::toggleFpsLock,
                            onSetTargetFps = viewModel::setTargetFps,
                            onSetQuality = viewModel::setGraphicsQuality,
                            onToggleAdaptiveQuality = viewModel::toggleAdaptiveQuality,
                            onToggleSbs = viewModel::toggleSbsMode,
                            onToggleAutoLandscape = viewModel::toggleAutoLandscapeInSbs,
                            onSetIpd = viewModel::setIpdMm,
                            onSetFov = viewModel::setFovScale,
                            onSetVignette = viewModel::setLensVignette,
                            onSetBarrelDistortion = viewModel::setBarrelDistortion,
                            onSetChromatic = viewModel::setChromaticCorrection,
                            onSetBrightness = viewModel::setPlaceBrightness,
                            onToggleNoGyro = viewModel::toggleNoGyro,
                            onSetHeadSensitivity = viewModel::setHeadSensitivity,
                            onToggleDriftCorrection = viewModel::toggleDriftCorrection,
                            onToggleStabilization = viewModel::toggleStabilization,
                            onToggleArCore6Dof = viewModel::toggleArCore6Dof,
                            onToggleHandTracking = viewModel::toggleHandTracking,
                            onToggleGazeClick = viewModel::toggleGazeClick,
                            onSetDwellMs = viewModel::setDwellDurationMs,
                            onToggleFrontCameraHands = viewModel::toggleFrontCameraHands,
                            onTogglePalmMenu = viewModel::togglePalmMenu,
                            onTogglePassthrough = togglePassthroughWithPermission,
                            onToggleHaptics = viewModel::toggleHaptics,
                            onToggleKopaSound = viewModel::toggleKopaSound,
                            onSetMasterVolume = viewModel::setMasterVolume,
                            onSetAmbientVolume = viewModel::setAmbientVolume,
                            onToggleSpatialAudio = viewModel::toggleSpatialAudio,
                            onSetReverbMix = viewModel::setSpatialReverbMix,
                            onSetRoomPreset = viewModel::setSpatialRoomPreset,
                            onTestSpatialAudio = viewModel::testSpatialAudioPing,
                            onSetEnvironment = viewModel::setEnvironment,
                            onToggleAutoEnvByTime = viewModel::toggleAutoEnvByTime,
                            onSetLightingMode = viewModel::setPlaceLightingMode,
                            onSetAutoSwitchMinutes = viewModel::setAutoSwitchIntervalMin,
                            onSelectViewerProfile = viewModel::applyViewerProfile,
                            onToggleDefaultKbBangla = viewModel::toggleDefaultKeyboardBangla,
                            onSetUiTheme = viewModel::setUiTheme,
                            onSetMenuTransparency = viewModel::setMenuTransparency,
                            onSetAnimationIntensity = viewModel::setAnimationIntensity,
                            onNavigate = viewModel::navigate,
                        )
                    }
                }

                // Floating Horizon-style Quick Settings sheet (summonable via dock or palm menu)
                QuickSettingsSheet(
                    visible = showQuickSettings,
                    settings = settings,
                    isRecording = isRecording,
                    onDismiss = viewModel::dismissQuickSettings,
                    onToggleSbs = viewModel::toggleSbsMode,
                    onTogglePassthrough = togglePassthroughWithPermission,
                    onToggleHandTracking = viewModel::toggleHandTracking,
                    onToggleSpatialAudio = viewModel::toggleSpatialAudio,
                    onRecenter = viewModel::recenterGaze,
                    onSetBrightness = viewModel::setPlaceBrightness,
                    onSetMasterVolume = viewModel::setMasterVolume,
                    onOpenSettings = { viewModel.navigate(VrDestination.SETTINGS) },
                    onOpenCalibration = { viewModel.navigate(VrDestination.CALIBRATION_CENTER) },
                    onOpenRecording = { viewModel.navigate(VrDestination.RECORDING_DASHBOARD) },
                    modifier = Modifier.align(Alignment.BottomCenter),
                )

                // Floating Universal Navigation Dock
                UniversalFloatingDock(
                    currentDest = destination,
                    settings = settings,
                    thermalStatus = thermalStatus,
                    measuredFps = measuredFps,
                    unreadNotifications = notifications.count { !it.isRead },
                    isRecording = isRecording,
                    visible = showDock,
                    onNavigate = viewModel::navigate,
                    onToggleQuickSettings = viewModel::toggleQuickSettings,
                    modifier = Modifier.align(Alignment.BottomCenter),
                )
            }
        }
    }
}
