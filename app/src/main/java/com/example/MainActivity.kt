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
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.LocalBrandName
import com.example.core.LocalLanguage
import com.example.core.LocalStrings
import com.example.core.VrDestination
import com.example.core.VrGameCatalog
import com.example.core.stringsFor
import com.example.engine.GazePinchDispatcher
import com.example.engine.VoiceAction
import com.example.engine.VoiceCommandParser
import com.example.engine.VrRecordingService
import com.example.ui.components.SpatialBackdrop
import com.example.ui.components.StereoVrFrame
import com.example.ui.screens.AirDrawScreen
import com.example.ui.screens.ArcadeGameScreen
import com.example.ui.screens.BrowserPane
import com.example.ui.screens.CalculatorPane
import com.example.ui.screens.CinemaModeScreen
import com.example.ui.screens.FloatingRoomScreen
import com.example.ui.screens.HandGuideScreen
import com.example.ui.screens.KopaGameScreen
import com.example.ui.screens.MissionsScreen
import com.example.ui.screens.NotesPane
import com.example.ui.screens.OnubadPane
import com.example.ui.screens.PhotosPane
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.SpatialLauncherScreen
import com.example.ui.screens.StandaloneToolScreen
import com.example.ui.screens.TeleprompterPane
import com.example.ui.screens.VrArcadeScreen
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
        window.attributes = window.attributes.apply {
            preferredRefreshRate = 60f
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
                )
            }
        }
    }

    override fun onResume() {
        super.onResume()
        viewModel.headTracker.start()
    }

    override fun onPause() {
        viewModel.headTracker.stop()
        super.onPause()
    }
}

@Composable
fun AirXrRoot(
    viewModel: AirXrViewModel,
    onUpdateOrientation: (Boolean) -> Unit = {},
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
    val isRecording by VrRecordingService.isRecording.collectAsStateWithLifecycle()
    val recordingStartMs by VrRecordingService.recordingStartMs.collectAsStateWithLifecycle()
    val lastSavedEvent by VrRecordingService.lastSavedEvent.collectAsStateWithLifecycle()

    var recordingSeconds by remember { mutableIntStateOf(0) }
    val strings = stringsFor(settings.language)

    // Auto landscape lock when SBS VR headset mode is enabled
    LaunchedEffect(settings.sbsVrMode, settings.autoLandscapeInSbs) {
        onUpdateOrientation(settings.sbsVrMode && settings.autoLandscapeInSbs)
    }

    // Live recording timer
    LaunchedEffect(isRecording, recordingStartMs) {
        if (!isRecording || recordingStartMs == 0L) {
            recordingSeconds = 0
            return@LaunchedEffect
        }
        while (isRecording) {
            recordingSeconds = ((System.currentTimeMillis() - recordingStartMs) / 1000L).toInt().coerceAtLeast(0)
            delay(500L)
        }
    }

    // Toast confirmation when VR screen recording finishes saving
    LaunchedEffect(lastSavedEvent) {
        if (lastSavedEvent > 0L) {
            Toast.makeText(context, strings.recSaved, Toast.LENGTH_SHORT).show()
        }
    }

    val notificationLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { /* optional notification permission on Android 13+ */ }

    val screenCaptureLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult(),
    ) { result ->
        val data = result.data
        if (result.resultCode == Activity.RESULT_OK && data != null) {
            VrRecordingService.start(context, result.resultCode, data)
        } else {
            Toast.makeText(context, strings.recDenied, Toast.LENGTH_SHORT).show()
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

    // Dispatch real gaze dwell & pinch MotionEvents everywhere across the app
    LaunchedEffect(handCursor.normX, handCursor.normY, handCursor.isPinching, handCursor.isDetected, settings.gazeClickEnabled, destination) {
        if (destination != VrDestination.KOPA_GAME && destination != VrDestination.HAND_GUIDE) {
            gazeDispatcher.process(
                rootView = rootView,
                cursor = handCursor,
                enabled = settings.handTrackingEnabled && settings.gazeClickEnabled && handCursor.sourceLabel.startsWith("CAM"),
            )
        }
    }

    LaunchedEffect(Unit) {
        val granted = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.CAMERA,
        ) == PackageManager.PERMISSION_GRANTED
        viewModel.setCameraPermissionGranted(granted)
    }

    // Real VSync FPS meter
    LaunchedEffect(settings.fpsLock60) {
        var frames = 0
        var windowStart = 0L
        while (true) {
            withFrameNanos { now ->
                if (windowStart == 0L) windowStart = now
                frames++
                val elapsed = now - windowStart
                if (elapsed >= 1_000_000_000L) {
                    val fps = ((frames * 1_000_000_000L) / elapsed).toInt()
                    viewModel.updateMeasuredFps(fps)
                    frames = 0
                    windowStart = now
                }
            }
        }
    }

    val toggleRecording: () -> Unit = {
        if (isRecording) {
            VrRecordingService.stop(context)
        } else {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
            ) {
                notificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
            val pm = context.getSystemService(MediaProjectionManager::class.java)
            if (pm != null) {
                screenCaptureLauncher.launch(pm.createScreenCaptureIntent())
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
                    if (settings.language == com.example.core.AppLanguage.BN) {
                        "বলুন: সিনেমা, গেম, আঁকো, মিশন, বাংলা..."
                    } else {
                        "Say: Cinema, Games, Draw, Missions, Bangla..."
                    },
                )
            }
            voiceLauncher.launch(intent)
        }.onFailure {
            Toast.makeText(
                context,
                if (settings.language == com.example.core.AppLanguage.BN) "এই ডিভাইসে ভয়েস সার্ভিস নেই।" else "Speech service unavailable on this device.",
                Toast.LENGTH_SHORT,
            ).show()
        }
    }

    CompositionLocalProvider(
        LocalStrings provides strings,
        LocalLanguage provides settings.language,
        LocalBrandName provides settings.brandName,
    ) {
        val togglePassthroughWithPermission: () -> Unit = {
            if (!settings.passthroughEnabled && !hasCameraPermission) {
                cameraLauncher.launch(Manifest.permission.CAMERA)
            } else {
                viewModel.togglePassthrough()
            }
        }

        StereoVrFrame(
            sbsEnabled = settings.sbsVrMode,
            ipdMm = settings.ipdMm,
            fovScale = settings.fovScale,
            lensVignette = settings.lensVignette,
            barrelDistortion = settings.barrelDistortion,
            handCursor = handCursor,
            showHandReticle = settings.handTrackingEnabled,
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
                    )
                }

                Crossfade(
                    targetState = destination,
                    animationSpec = tween(220),
                    label = "vr_route",
                ) { dest ->
                    when (dest) {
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

                        VrDestination.VR_ARCADE -> VrArcadeScreen(
                            settings = settings,
                            measuredFps = measuredFps,
                            onBack = viewModel::navigateBack,
                            onToggleLanguage = viewModel::toggleLanguage,
                            onPlayGame = viewModel::launchArcadeGame,
                            onToggleFavorite = viewModel::toggleFavoriteGame,
                            onOpenMissions = { viewModel.navigate(VrDestination.MISSIONS) },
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
                            )
                        }

                        VrDestination.AIR_DRAW -> AirDrawScreen(
                            measuredFps = measuredFps,
                            headPose = headPose,
                            onBack = viewModel::navigateBack,
                            onToggleLanguage = viewModel::toggleLanguage,
                            onStrokeAdded = viewModel::recordDrawStrokes,
                        )

                        VrDestination.MISSIONS -> MissionsScreen(
                            settings = settings,
                            measuredFps = measuredFps,
                            onBack = viewModel::navigateBack,
                            onToggleLanguage = viewModel::toggleLanguage,
                        )

                        VrDestination.FLOATING_ROOM -> FloatingRoomScreen(
                            settings = settings,
                            windows = windows,
                            notes = notes,
                            translationHistory = translationHistory,
                            selectedPhotoUris = selectedPhotos,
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
                            onResetWindows = viewModel::resetWindows,
                            onAddNote = viewModel::addNote,
                            onDeleteNote = viewModel::deleteNote,
                            onTranslate = viewModel::translateText,
                            onClearTranslations = viewModel::clearTranslationHistory,
                            onAddPhotos = viewModel::addPhotos,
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
                        )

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

                        VrDestination.ONUBAD -> StandaloneToolScreen(
                            title = strings.onubadTitle,
                            measuredFps = measuredFps,
                            onBack = viewModel::navigateBack,
                            onToggleLanguage = viewModel::toggleLanguage,
                        ) {
                            OnubadPane(
                                history = translationHistory,
                                defaultBanglaKb = settings.defaultKeyboardBangla,
                                hasCameraPermission = hasCameraPermission,
                                onCameraGranted = viewModel::setCameraPermissionGranted,
                                onTranslate = viewModel::translateText,
                                onClearHistory = viewModel::clearTranslationHistory,
                            )
                        }

                        VrDestination.NOTES -> StandaloneToolScreen(
                            title = strings.notesTitle,
                            measuredFps = measuredFps,
                            onBack = viewModel::navigateBack,
                            onToggleLanguage = viewModel::toggleLanguage,
                        ) {
                            NotesPane(
                                notes = notes,
                                defaultBanglaKb = settings.defaultKeyboardBangla,
                                onAddNote = viewModel::addNote,
                                onDeleteNote = viewModel::deleteNote,
                            )
                        }

                        VrDestination.CALCULATOR -> StandaloneToolScreen(
                            title = strings.calcTitle,
                            measuredFps = measuredFps,
                            onBack = viewModel::navigateBack,
                            onToggleLanguage = viewModel::toggleLanguage,
                        ) {
                            CalculatorPane()
                        }

                        VrDestination.PHOTOS -> StandaloneToolScreen(
                            title = strings.photosTitle,
                            measuredFps = measuredFps,
                            onBack = viewModel::navigateBack,
                            onToggleLanguage = viewModel::toggleLanguage,
                        ) {
                            PhotosPane(
                                photoUris = selectedPhotos,
                                onAddPhotos = viewModel::addPhotos,
                            )
                        }

                        VrDestination.TELEPROMPTER -> StandaloneToolScreen(
                            title = strings.prompterTitle,
                            measuredFps = measuredFps,
                            onBack = viewModel::navigateBack,
                            onToggleLanguage = viewModel::toggleLanguage,
                        ) {
                            TeleprompterPane()
                        }

                        VrDestination.BROWSER -> StandaloneToolScreen(
                            title = strings.browserTitle,
                            measuredFps = measuredFps,
                            onBack = viewModel::navigateBack,
                            onToggleLanguage = viewModel::toggleLanguage,
                        ) {
                            BrowserPane(initialUrl = "https://www.wikipedia.org")
                        }

                        VrDestination.YOUTUBE -> StandaloneToolScreen(
                            title = strings.youtubeTitle,
                            measuredFps = measuredFps,
                            onBack = viewModel::navigateBack,
                            onToggleLanguage = viewModel::toggleLanguage,
                        ) {
                            BrowserPane(initialUrl = "https://m.youtube.com", isYoutubeHub = true)
                        }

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
                        )

                        VrDestination.SETTINGS -> SettingsScreen(
                            settings = settings,
                            measuredFps = measuredFps,
                            onBack = viewModel::navigateBack,
                            onSelectLanguage = viewModel::setLanguage,
                            onSetBrandName = viewModel::setBrandName,
                            onToggleFpsLock = viewModel::toggleFpsLock,
                            onToggleSbs = viewModel::toggleSbsMode,
                            onToggleAutoLandscape = viewModel::toggleAutoLandscapeInSbs,
                            onSetIpd = viewModel::setIpdMm,
                            onSetFov = viewModel::setFovScale,
                            onSetVignette = viewModel::setLensVignette,
                            onSetBarrelDistortion = viewModel::setBarrelDistortion,
                            onToggleNoGyro = viewModel::toggleNoGyro,
                            onToggleHandTracking = viewModel::toggleHandTracking,
                            onToggleGazeClick = viewModel::toggleGazeClick,
                            onTogglePassthrough = togglePassthroughWithPermission,
                            onToggleHaptics = viewModel::toggleHaptics,
                            onToggleKopaSound = viewModel::toggleKopaSound,
                            onToggleSpatialAudio = viewModel::toggleSpatialAudio,
                            onSetReverbMix = viewModel::setSpatialReverbMix,
                            onSetRoomPreset = viewModel::setSpatialRoomPreset,
                            onTestSpatialAudio = viewModel::testSpatialAudioPing,
                            onSetEnvironment = viewModel::setEnvironment,
                            onToggleAutoEnvByTime = viewModel::toggleAutoEnvByTime,
                            onSelectViewerProfile = viewModel::applyViewerProfile,
                            onToggleDefaultKbBangla = viewModel::toggleDefaultKeyboardBangla,
                        )
                    }
                }
            }
        }
    }
}
