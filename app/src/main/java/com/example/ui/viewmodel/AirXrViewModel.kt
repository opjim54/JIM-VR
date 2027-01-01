package com.example.ui.viewmodel

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.core.AirXrDatabase
import com.example.core.AmbientLightTone
import com.example.core.AppLanguage
import com.example.core.ArcadeDifficulty
import com.example.core.CinemaEnvPreset
import com.example.core.CinemaTheaterPreset
import com.example.core.DeviceCapabilitiesReport
import com.example.core.DeviceCapabilityProbe
import com.example.core.GraphicsQuality
import com.example.core.HandCursorState
import com.example.core.HeadPose
import com.example.core.PlaceLightingMode
import com.example.core.PlacesCatalog
import com.example.core.RecordingItem
import com.example.core.RecordingMode
import com.example.core.RecordingRepository
import com.example.core.SettingsStore
import com.example.core.SpatialRoomPreset
import com.example.core.SpatialWindowState
import com.example.core.ThermalGuard
import com.example.core.ThermalLevel
import com.example.core.ThermalStatus
import com.example.core.TranslationHistoryEntity
import com.example.core.UiThemePreset
import com.example.core.ViewerCatalog
import com.example.core.VrAppId
import com.example.core.VrDestination
import com.example.core.VrEnvironment
import com.example.core.VrGameInfo
import com.example.core.VrNoteEntity
import com.example.core.VrNotificationItem
import com.example.core.VrSettings
import com.example.engine.AmbientAudioEngine
import com.example.engine.ArCoreSixDofTracker
import com.example.engine.CompanionControllerEngine
import com.example.engine.CompanionPacket
import com.example.engine.ControllerAction
import com.example.engine.ControllerInputManager
import com.example.engine.HeadTrackerEngine
import com.example.engine.OnubadTranslator
import com.example.engine.SpatialAudioEngine
import com.example.engine.VrHaptics
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.util.Calendar
import java.util.UUID

class AirXrViewModel(application: Application) : AndroidViewModel(application) {
    private val settingsStore = SettingsStore(application)
    private val db = AirXrDatabase.getInstance(application)
    private val dao = db.vrDao()

    val headTracker = HeadTrackerEngine(application)
    val arCoreTracker = ArCoreSixDofTracker(headTracker)
    val haptics = VrHaptics(application)
    val spatialAudio = SpatialAudioEngine()
    val ambientAudio = AmbientAudioEngine(application)
    val thermalGuard = ThermalGuard(application)
    val companionEngine = CompanionControllerEngine()

    val capabilities: DeviceCapabilitiesReport = runCatching {
        DeviceCapabilityProbe.probe(application)
    }.getOrDefault(DeviceCapabilitiesReport())

    private val _controllerEvents = MutableStateFlow<ControllerAction?>(null)
    val controllerEvents: StateFlow<ControllerAction?> = _controllerEvents.asStateFlow()

    val controllerManager = ControllerInputManager(
        context = application,
        onAction = { action -> _controllerEvents.value = action },
        onCursorDelta = { dx, dy, pinching ->
            val cur = _handCursor.value
            _handCursor.value = cur.copy(
                normX = (cur.normX + dx).coerceIn(0.03f, 0.97f),
                normY = (cur.normY + dy).coerceIn(0.03f, 0.97f),
                isDetected = true,
                isPinching = pinching,
                sourceLabel = "PAD",
                confidence = 1f,
            )
        },
    )

    val settings: StateFlow<VrSettings> = settingsStore.settingsFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, VrSettings())

    val notes: StateFlow<List<VrNoteEntity>> = dao.observeNotes()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val translationHistory: StateFlow<List<TranslationHistoryEntity>> = dao.observeTranslations()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val headPose: StateFlow<HeadPose> = headTracker.pose
    val thermalStatus: StateFlow<ThermalStatus> = thermalGuard.status

    private val _destination = MutableStateFlow(VrDestination.LAUNCHER)
    val destination: StateFlow<VrDestination> = _destination.asStateFlow()

    private val _handCursor = MutableStateFlow(HandCursorState())
    val handCursor: StateFlow<HandCursorState> = _handCursor.asStateFlow()

    private val _measuredFps = MutableStateFlow(60)
    val measuredFps: StateFlow<Int> = _measuredFps.asStateFlow()

    private val _hasCameraPermission = MutableStateFlow(false)
    val hasCameraPermission: StateFlow<Boolean> = _hasCameraPermission.asStateFlow()

    private val _showQuickSettings = MutableStateFlow(false)
    val showQuickSettings: StateFlow<Boolean> = _showQuickSettings.asStateFlow()

    private val _windows = MutableStateFlow<List<SpatialWindowState>>(defaultWindows())
    val windows: StateFlow<List<SpatialWindowState>> = _windows.asStateFlow()

    private val _selectedPhotoUris = MutableStateFlow<List<Uri>>(emptyList())
    val selectedPhotoUris: StateFlow<List<Uri>> = _selectedPhotoUris.asStateFlow()

    private val _cinemaMediaUri = MutableStateFlow<Uri?>(null)
    val cinemaMediaUri: StateFlow<Uri?> = _cinemaMediaUri.asStateFlow()

    private val _cinemaIsVideo = MutableStateFlow(false)
    val cinemaIsVideo: StateFlow<Boolean> = _cinemaIsVideo.asStateFlow()

    private val _lastTranslation = MutableStateFlow("")
    val lastTranslation: StateFlow<String> = _lastTranslation.asStateFlow()

    private val _activeArcadeGameId = MutableStateFlow("bowling")
    val activeArcadeGameId: StateFlow<String> = _activeArcadeGameId.asStateFlow()

    private val _recordings = MutableStateFlow<List<RecordingItem>>(emptyList())
    val recordings: StateFlow<List<RecordingItem>> = _recordings.asStateFlow()

    private val _notifications = MutableStateFlow(defaultNotifications())
    val notifications: StateFlow<List<VrNotificationItem>> = _notifications.asStateFlow()

    private val _browserInitialUrl = MutableStateFlow("https://www.wikipedia.org")
    val browserInitialUrl: StateFlow<String> = _browserInitialUrl.asStateFlow()

    private var nextZ = 10
    private var lastAutoSwitchMs = System.currentTimeMillis()
    private var routedInitialSetup = false

    init {
        headTracker.start()
        thermalGuard.start()
        controllerManager.start()
        refreshRecordings()

        viewModelScope.launch {
            settingsStore.settingsFlow.collect { s ->
                if (!routedInitialSetup) {
                    routedInitialSetup = true
                    if (!s.setupCompleted && s.lastActiveDay.isEmpty() && _destination.value == VrDestination.LAUNCHER) {
                        _destination.value = VrDestination.SETUP_WIZARD
                    }
                }
                headTracker.setNoGyroPreferred(s.noGyroMode)
                headTracker.configure(
                    sensitivity = s.headSensitivity,
                    stabilization = s.motionStabilization,
                    driftCorrection = s.driftCorrectionEnabled,
                )
                controllerManager.setBindingsCsv(s.controllerBindingsCsv)
                ambientAudio.setVolumes(s.masterVolume, s.ambientVolume)
                val profile = PlacesCatalog.ambientProfileFor(s.environment)
                if (s.ambientVolume > 0.02f) {
                    ambientAudio.startProfile(profile)
                } else {
                    ambientAudio.stop()
                }
            }
        }

        // Duck ambient environment audio smoothly during Cinema & Arcade play
        viewModelScope.launch {
            _destination.collect { dest ->
                val shouldDuck = dest == VrDestination.CINEMA ||
                    dest == VrDestination.MEDIA_PLAYER ||
                    dest == VrDestination.KOPA_GAME ||
                    dest == VrDestination.ARCADE_GAME
                ambientAudio.setDucked(shouldDuck)
            }
        }

        // Auto-switch virtual Place environment when configured
        viewModelScope.launch {
            while (true) {
                delay(30_000L)
                val intervalMin = settings.value.autoSwitchIntervalMin
                if (intervalMin > 0) {
                    val elapsed = System.currentTimeMillis() - lastAutoSwitchMs
                    if (elapsed >= intervalMin * 60_000L) {
                        lastAutoSwitchMs = System.currentTimeMillis()
                        nextPlace()
                    }
                }
            }
        }
    }

    fun consumeControllerAction() {
        _controllerEvents.value = null
    }

    fun toggleQuickSettings() {
        _showQuickSettings.value = !_showQuickSettings.value
    }

    fun dismissQuickSettings() {
        _showQuickSettings.value = false
    }

    fun toggleCompanionHost() {
        if (companionEngine.isListening.value) {
            companionEngine.stopHostReceiver()
        } else {
            companionEngine.startHostReceiver { pkt ->
                when (pkt) {
                    is CompanionPacket.Move -> {
                        val cur = _handCursor.value
                        _handCursor.value = cur.copy(
                            normX = (cur.normX + pkt.dx).coerceIn(0.03f, 0.97f),
                            normY = (cur.normY + pkt.dy).coerceIn(0.03f, 0.97f),
                            isDetected = true,
                            sourceLabel = "PHONE",
                            confidence = 1f,
                        )
                    }
                    is CompanionPacket.Pinch -> {
                        _handCursor.value = _handCursor.value.copy(isPinching = pkt.down, isDetected = true, sourceLabel = "PHONE")
                    }
                    is CompanionPacket.SwordSwing -> {
                        _handCursor.value = _handCursor.value.copy(
                            normX = pkt.normX.coerceIn(0.02f, 0.98f),
                            normY = pkt.normY.coerceIn(0.02f, 0.98f),
                            velocity = pkt.velocity,
                            isDetected = true,
                            isPinching = true,
                            sourceLabel = "PHONE_SWORD",
                        )
                    }
                    is CompanionPacket.Button -> {
                        when (pkt.name.uppercase()) {
                            "MENU" -> _showQuickSettings.value = !_showQuickSettings.value
                            "BACK" -> navigateBack()
                            "RECENTER" -> recenterGaze()
                            "SBS" -> toggleSbsMode()
                            "SELECT" -> _controllerEvents.value = ControllerAction.SELECT
                        }
                    }
                }
            }
        }
    }

    fun refreshRecordings() {
        viewModelScope.launch {
            _recordings.value = RecordingRepository.loadRecordings(getApplication())
        }
    }

    fun deleteRecording(uriString: String) {
        viewModelScope.launch {
            RecordingRepository.deleteRecording(getApplication(), uriString)
            refreshRecordings()
        }
    }

    fun pushNotification(titleEn: String, titleBn: String, msgEn: String, msgBn: String, category: String = "system") {
        val item = VrNotificationItem(
            id = UUID.randomUUID().toString(),
            titleEn = titleEn,
            titleBn = titleBn,
            messageEn = msgEn,
            messageBn = msgBn,
            category = category,
        )
        _notifications.value = listOf(item) + _notifications.value.take(24)
    }

    fun markAllNotificationsRead() {
        _notifications.value = _notifications.value.map { it.copy(isRead = true) }
    }

    fun clearNotifications() {
        _notifications.value = emptyList()
    }

    fun completeSetup() {
        haptics.slice(settings.value.hapticsEnabled)
        viewModelScope.launch {
            settingsStore.update { it.copy(setupCompleted = true, lastActiveDay = currentDayKey()) }
        }
        _destination.value = VrDestination.LAUNCHER
    }

    fun openWebUrl(url: String) {
        _browserInitialUrl.value = url
        navigate(VrDestination.BROWSER)
    }

    fun navigate(dest: VrDestination) {
        haptics.click(settings.value.hapticsEnabled)
        _showQuickSettings.value = false
        _destination.value = dest
        if (dest != VrDestination.LAUNCHER && dest != VrDestination.SETTINGS && dest != VrDestination.MISSIONS && dest != VrDestination.SETUP_WIZARD) {
            recordToolUsed()
            trackRecentApp(dest)
        }
        if (dest == VrDestination.RECORDING_DASHBOARD || dest == VrDestination.DOWNLOADS) {
            refreshRecordings()
        }
    }

    private fun trackRecentApp(dest: VrDestination) {
        viewModelScope.launch {
            settingsStore.update { s ->
                val list = s.recentAppsCsv.split(',').filter { it.isNotBlank() }.toMutableList()
                list.remove(dest.name)
                list.add(0, dest.name)
                s.copy(recentAppsCsv = list.take(8).joinToString(","))
            }
        }
    }

    fun toggleFavoriteApp(dest: VrDestination) {
        haptics.click(settings.value.hapticsEnabled)
        viewModelScope.launch {
            settingsStore.update { s ->
                val set = s.favoriteAppsCsv.split(',').filter { it.isNotBlank() }.toMutableSet()
                if (!set.add(dest.name)) set.remove(dest.name)
                s.copy(favoriteAppsCsv = set.joinToString(","))
            }
        }
    }

    fun navigateBack() {
        haptics.click(settings.value.hapticsEnabled)
        _showQuickSettings.value = false
        _destination.value = when (_destination.value) {
            VrDestination.ARCADE_GAME -> VrDestination.VR_ARCADE
            VrDestination.IMMERSIVE_PLACE -> VrDestination.PLACES
            VrDestination.SETUP_WIZARD -> VrDestination.LAUNCHER
            else -> VrDestination.LAUNCHER
        }
    }

    fun launchArcadeGame(game: VrGameInfo) {
        haptics.click(settings.value.hapticsEnabled)
        viewModelScope.launch {
            settingsStore.update { s ->
                val list = s.recentGamesCsv.split(',').filter { it.isNotBlank() }.toMutableList()
                list.remove(game.id)
                list.add(0, game.id)
                s.copy(recentGamesCsv = list.take(10).joinToString(","))
            }
        }
        if (game.id == "kopa") {
            _destination.value = VrDestination.KOPA_GAME
        } else {
            _activeArcadeGameId.value = game.id
            _destination.value = VrDestination.ARCADE_GAME
        }
    }

    fun setArcadeDifficulty(diff: ArcadeDifficulty) {
        haptics.click(settings.value.hapticsEnabled)
        viewModelScope.launch { settingsStore.update { it.copy(arcadeDifficulty = diff) } }
    }

    fun applyViewerProfile(viewerId: String) {
        val profile = ViewerCatalog.byId(viewerId)
        haptics.click(settings.value.hapticsEnabled)
        viewModelScope.launch {
            settingsStore.update {
                it.copy(
                    selectedViewerId = profile.id,
                    ipdMm = profile.recommendedIpd,
                    fovScale = profile.recommendedFovScale,
                    barrelDistortion = profile.recommendedBarrel,
                )
            }
        }
    }

    fun resetCalibration() {
        haptics.click(settings.value.hapticsEnabled)
        viewModelScope.launch {
            settingsStore.update {
                it.copy(
                    ipdMm = 63f,
                    fovScale = 1.0f,
                    barrelDistortion = 0.22f,
                    chromaticCorrection = 0.018f,
                    lensVignette = 0.35f,
                    screenSeparationDp = 3f,
                    eyeAlignOffsetX = 0f,
                    eyeAlignOffsetY = 0f,
                )
            }
        }
    }

    fun toggleAutoEnvByTime() {
        haptics.click(settings.value.hapticsEnabled)
        val nowHour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
        val timeEnv = when (nowHour) {
            in 5..7 -> VrEnvironment.LAKESIDE_CABIN
            in 8..16 -> VrEnvironment.TROPICAL_BEACH
            in 17..19 -> VrEnvironment.SUNSET_BEACH
            else -> VrEnvironment.AURORA
        }
        viewModelScope.launch {
            settingsStore.update {
                val nextAuto = !it.autoEnvByTime
                it.copy(autoEnvByTime = nextAuto, environment = if (nextAuto) timeEnv else it.environment)
            }
        }
    }

    fun nextPlace() {
        val list = PlacesCatalog.all
        val idx = list.indexOfFirst { it.env == settings.value.environment }
        val nextEnv = list[(idx + 1).mod(list.size)].env
        setEnvironment(nextEnv)
    }

    fun toggleFavoritePlace(env: VrEnvironment) {
        haptics.click(settings.value.hapticsEnabled)
        viewModelScope.launch {
            settingsStore.update { s ->
                val set = s.favoritePlacesCsv.split(',').filter { it.isNotBlank() }.toMutableSet()
                if (!set.add(env.key)) set.remove(env.key)
                s.copy(favoritePlacesCsv = set.joinToString(","))
            }
        }
    }

    fun toggleFavoriteGame(gameId: String) {
        haptics.click(settings.value.hapticsEnabled)
        viewModelScope.launch {
            settingsStore.update { current ->
                val set = current.favoriteGameIdsCsv.split(',').filter { it.isNotBlank() }.toMutableSet()
                if (!set.add(gameId)) set.remove(gameId)
                current.copy(favoriteGameIdsCsv = set.joinToString(","))
            }
        }
    }

    fun recordArcadeSession(gameId: String, score: Int) {
        val earnedXp = (score / 4).coerceAtLeast(15)
        viewModelScope.launch {
            val today = currentDayKey()
            settingsStore.update { current ->
                val scoresMap = current.gameBestScoresCsv
                    .split(',')
                    .mapNotNull { entry ->
                        val parts = entry.split(':')
                        if (parts.size == 2) parts[1].toIntOrNull()?.let { parts[0] to it } else null
                    }
                    .toMap()
                    .toMutableMap()
                val prevBest = scoresMap[gameId] ?: 0
                if (score > prevBest) scoresMap[gameId] = score
                val hist = current.gameHistoryCsv.split('|').filter { it.isNotBlank() }.toMutableList()
                hist.add(0, "$gameId:$score")
                val sameDay = current.dailyMissionsDay == today
                current.copy(
                    xpPoints = current.xpPoints + earnedXp,
                    totalGamesPlayed = current.totalGamesPlayed + 1,
                    dailyMissionsDay = today,
                    dailyGamesPlayed = (if (sameDay) current.dailyGamesPlayed else 0) + 1,
                    gameBestScoresCsv = scoresMap.entries.joinToString(",") { "${it.key}:${it.value}" },
                    gameHistoryCsv = hist.take(25).joinToString("|"),
                    kopaBestScore = if (gameId == "kopa") maxOf(current.kopaBestScore, score) else current.kopaBestScore,
                )
            }
        }
    }

    fun recordDrawStrokes(count: Int) {
        viewModelScope.launch {
            val today = currentDayKey()
            settingsStore.update { current ->
                val sameDay = current.dailyMissionsDay == today
                val prev = if (sameDay) current.dailyDrawStrokes else 0
                current.copy(
                    dailyMissionsDay = today,
                    dailyDrawStrokes = maxOf(prev, count),
                    xpPoints = current.xpPoints + if (count > prev && count <= 5) 10 else 0,
                )
            }
        }
    }

    private fun recordToolUsed() {
        viewModelScope.launch {
            val today = currentDayKey()
            settingsStore.update { current ->
                val sameDay = current.dailyMissionsDay == today
                val nextCount = (if (sameDay) current.dailyToolsUsed else 0) + 1
                current.copy(
                    dailyMissionsDay = today,
                    dailyToolsUsed = nextCount.coerceAtMost(10),
                    xpPoints = current.xpPoints + if (nextCount <= 3) 8 else 0,
                )
            }
        }
    }

    private fun currentDayKey(): String {
        val cal = Calendar.getInstance()
        return "${cal.get(Calendar.YEAR)}-${cal.get(Calendar.DAY_OF_YEAR)}"
    }

    fun updateMeasuredFps(fps: Int) { _measuredFps.value = fps.coerceIn(1, 144) }
    fun setCameraPermissionGranted(granted: Boolean) { _hasCameraPermission.value = granted }
    fun updateHandCursor(state: HandCursorState) { _handCursor.value = state }

    fun effectiveGraphicsQuality(): GraphicsQuality {
        val base = settings.value.graphicsQuality
        if (!settings.value.adaptiveQuality) return base
        return when (thermalStatus.value.level) {
            ThermalLevel.CRITICAL -> GraphicsQuality.LOW
            ThermalLevel.HOT -> if (base.ordinal > GraphicsQuality.MEDIUM.ordinal) GraphicsQuality.MEDIUM else base
            else -> base
        }
    }

    fun toggleLanguage() {
        val next = if (settings.value.language == AppLanguage.EN) AppLanguage.BN else AppLanguage.EN
        setLanguage(next)
    }

    fun setLanguage(language: AppLanguage) {
        haptics.click(settings.value.hapticsEnabled)
        viewModelScope.launch { settingsStore.update { it.copy(language = language) } }
    }

    fun setBrandName(name: String) {
        haptics.click(settings.value.hapticsEnabled)
        viewModelScope.launch { settingsStore.update { it.copy(brandName = name.trim().ifEmpty { "JIM VR" }) } }
    }

    fun updateDwellProgress(progress: Float) {
        val current = _handCursor.value
        if (kotlin.math.abs(current.dwellProgress - progress) > 0.02f) {
            _handCursor.value = current.copy(dwellProgress = progress)
        }
    }

    // Settings mutators
    fun toggleAutoLandscapeInSbs() = toggleBool { it.copy(autoLandscapeInSbs = !it.autoLandscapeInSbs) }
    fun toggleGazeClick() = toggleBool { it.copy(gazeClickEnabled = !it.gazeClickEnabled) }
    fun toggleKopaSound() = toggleBool { it.copy(kopaSoundEnabled = !it.kopaSoundEnabled) }
    fun toggleSbsMode() = toggleBool { it.copy(sbsVrMode = !it.sbsVrMode) }
    fun togglePassthrough() = toggleBool { it.copy(passthroughEnabled = !it.passthroughEnabled) }
    fun toggleFpsLock() = toggleBool { it.copy(fpsLock60 = !it.fpsLock60) }
    fun toggleNoGyro() = toggleBool { it.copy(noGyroMode = !it.noGyroMode) }
    fun toggleHandTracking() = toggleBool { it.copy(handTrackingEnabled = !it.handTrackingEnabled) }
    fun toggleHaptics() { viewModelScope.launch { settingsStore.update { it.copy(hapticsEnabled = !it.hapticsEnabled) } } }
    fun toggleDefaultKeyboardBangla() = toggleBool { it.copy(defaultKeyboardBangla = !it.defaultKeyboardBangla) }
    fun toggleAdaptiveQuality() = toggleBool { it.copy(adaptiveQuality = !it.adaptiveQuality) }
    fun toggleDriftCorrection() = toggleBool { it.copy(driftCorrectionEnabled = !it.driftCorrectionEnabled) }
    fun toggleStabilization() = toggleBool { it.copy(motionStabilization = !it.motionStabilization) }
    fun toggleArCore6Dof() = toggleBool { it.copy(arCore6DofEnabled = !it.arCore6DofEnabled) }
    fun toggleFrontCameraHands() = toggleBool { it.copy(useFrontCameraHands = !it.useFrontCameraHands) }
    fun togglePalmMenu() = toggleBool { it.copy(palmMenuEnabled = !it.palmMenuEnabled) }
    fun toggleRecMic() = toggleBool { it.copy(recMicAudio = !it.recMicAudio) }

    private fun toggleBool(transform: (VrSettings) -> VrSettings) {
        haptics.click(settings.value.hapticsEnabled)
        viewModelScope.launch { settingsStore.update(transform) }
    }

    fun setTargetFps(fps: Int) { viewModelScope.launch { settingsStore.update { it.copy(targetFps = fps) } } }
    fun setGraphicsQuality(q: GraphicsQuality) { viewModelScope.launch { settingsStore.update { it.copy(graphicsQuality = q) } } }
    fun setIpdMm(v: Float) { viewModelScope.launch { settingsStore.update { it.copy(ipdMm = v) } } }
    fun setFovScale(v: Float) { viewModelScope.launch { settingsStore.update { it.copy(fovScale = v) } } }
    fun setLensVignette(v: Float) { viewModelScope.launch { settingsStore.update { it.copy(lensVignette = v) } } }
    fun setBarrelDistortion(v: Float) { viewModelScope.launch { settingsStore.update { it.copy(barrelDistortion = v) } } }
    fun setChromaticCorrection(v: Float) { viewModelScope.launch { settingsStore.update { it.copy(chromaticCorrection = v) } } }
    fun setScreenSeparationDp(v: Float) { viewModelScope.launch { settingsStore.update { it.copy(screenSeparationDp = v) } } }
    fun setEyeAlignOffsetX(v: Float) { viewModelScope.launch { settingsStore.update { it.copy(eyeAlignOffsetX = v) } } }
    fun setEyeAlignOffsetY(v: Float) { viewModelScope.launch { settingsStore.update { it.copy(eyeAlignOffsetY = v) } } }
    fun setHeadSensitivity(v: Float) { viewModelScope.launch { settingsStore.update { it.copy(headSensitivity = v) } } }
    fun setDwellDurationMs(ms: Int) { viewModelScope.launch { settingsStore.update { it.copy(dwellDurationMs = ms) } } }
    fun setHandSensitivity(v: Float) { viewModelScope.launch { settingsStore.update { it.copy(handSensitivity = v) } } }
    fun setMasterVolume(v: Float) { viewModelScope.launch { settingsStore.update { it.copy(masterVolume = v) } } }
    fun setAmbientVolume(v: Float) { viewModelScope.launch { settingsStore.update { it.copy(ambientVolume = v) } } }
    fun setPlaceBrightness(v: Float) { viewModelScope.launch { settingsStore.update { it.copy(placeBrightness = v) } } }
    fun setPlaceLightingMode(m: PlaceLightingMode) { viewModelScope.launch { settingsStore.update { it.copy(placeLightingMode = m) } } }
    fun setAutoSwitchIntervalMin(m: Int) { lastAutoSwitchMs = System.currentTimeMillis(); viewModelScope.launch { settingsStore.update { it.copy(autoSwitchIntervalMin = m) } } }
    fun setUiTheme(t: UiThemePreset) { viewModelScope.launch { settingsStore.update { it.copy(uiThemePreset = t) } } }
    fun setMenuTransparency(v: Float) { viewModelScope.launch { settingsStore.update { it.copy(menuTransparency = v) } } }
    fun setAnimationIntensity(v: Float) { viewModelScope.launch { settingsStore.update { it.copy(animationIntensity = v) } } }
    fun setRecMode(m: RecordingMode) { viewModelScope.launch { settingsStore.update { it.copy(recMode = m) } } }
    fun setRecResolution(h: Int) { viewModelScope.launch { settingsStore.update { it.copy(recResolutionHeight = h) } } }
    fun setRecFps(f: Int) { viewModelScope.launch { settingsStore.update { it.copy(recFps = f) } } }
    fun setRecBitrate(b: Int) { viewModelScope.launch { settingsStore.update { it.copy(recBitrateMbps = b) } } }

    fun toggleSpatialAudio() {
        haptics.click(settings.value.hapticsEnabled)
        val nextEnabled = !settings.value.spatialAudioEnabled
        viewModelScope.launch { settingsStore.update { it.copy(spatialAudioEnabled = nextEnabled) } }
        spatialAudio.updateMediaEffect(nextEnabled, settings.value.spatialReverbMix, settings.value.spatialRoomPreset)
        if (nextEnabled) testSpatialAudioPing()
    }

    fun setSpatialReverbMix(mix: Float) {
        viewModelScope.launch { settingsStore.update { it.copy(spatialReverbMix = mix) } }
        spatialAudio.updateMediaEffect(settings.value.spatialAudioEnabled, mix, settings.value.spatialRoomPreset)
    }

    fun setSpatialRoomPreset(preset: SpatialRoomPreset) {
        haptics.click(settings.value.hapticsEnabled)
        viewModelScope.launch { settingsStore.update { it.copy(spatialRoomPreset = preset) } }
        spatialAudio.updateMediaEffect(settings.value.spatialAudioEnabled, settings.value.spatialReverbMix, preset)
    }

    fun testSpatialAudioPing() {
        val s = settings.value
        spatialAudio.playSpatialTestPing(s.spatialAudioEnabled, s.spatialReverbMix, s.spatialRoomPreset, headPose.value.yawDeg)
    }

    fun setCinemaEnvPreset(preset: CinemaEnvPreset) {
        haptics.click(settings.value.hapticsEnabled)
        viewModelScope.launch { settingsStore.update { it.copy(cinemaEnvPreset = preset) } }
    }

    fun setCinemaTheaterPreset(preset: CinemaTheaterPreset) {
        haptics.click(settings.value.hapticsEnabled)
        viewModelScope.launch { settingsStore.update { it.copy(cinemaTheaterPreset = preset) } }
    }

    fun setCinemaAmbientTone(tone: AmbientLightTone) {
        haptics.click(settings.value.hapticsEnabled)
        viewModelScope.launch { settingsStore.update { it.copy(cinemaAmbientTone = tone) } }
    }

    fun setCinemaAmbientIntensity(intensity: Float) {
        viewModelScope.launch { settingsStore.update { it.copy(cinemaAmbientIntensity = intensity) } }
    }

    fun setEnvironment(env: VrEnvironment) {
        haptics.click(settings.value.hapticsEnabled)
        lastAutoSwitchMs = System.currentTimeMillis()
        viewModelScope.launch { settingsStore.update { it.copy(environment = env) } }
    }

    fun recenterGaze() {
        haptics.slice(settings.value.hapticsEnabled)
        headTracker.recenter()
        arCoreTracker.recenterOrigin()
    }

    fun saveKopaProgress(score: Int, level: Int) {
        val s = settings.value
        recordArcadeSession("kopa", score)
        if (score > s.kopaBestScore || level > s.kopaMaxLevel) {
            viewModelScope.launch {
                settingsStore.update {
                    it.copy(
                        kopaBestScore = maxOf(it.kopaBestScore, score),
                        kopaMaxLevel = maxOf(it.kopaMaxLevel, level),
                    )
                }
            }
        }
    }

    // Floating Spatial Windows (Move / Resize / Minimize / Maximize / World-Pin)
    fun openWindow(appId: VrAppId) {
        haptics.click(settings.value.hapticsEnabled)
        val existing = _windows.value.firstOrNull { it.appId == appId }
        if (existing != null) {
            _windows.value = _windows.value.map {
                if (it.id == existing.id) it.copy(isMinimized = false, zIndex = ++nextZ) else it
            }
            return
        }
        val count = _windows.value.size
        val nextWindow = SpatialWindowState(
            id = UUID.randomUUID().toString(),
            appId = appId,
            offsetX = 18f + (count % 3) * 26f,
            offsetY = 76f + (count % 4) * 32f,
            widthDp = 316f,
            heightDp = 360f,
            zIndex = ++nextZ,
        )
        _windows.value = _windows.value + nextWindow
    }

    fun closeWindow(windowId: String) {
        haptics.click(settings.value.hapticsEnabled)
        _windows.value = _windows.value.filterNot { it.id == windowId }
    }

    fun bringWindowToFront(windowId: String) {
        _windows.value = _windows.value.map { if (it.id == windowId) it.copy(zIndex = ++nextZ) else it }
    }

    fun moveWindow(windowId: String, dx: Float, dy: Float) {
        _windows.value = _windows.value.map {
            if (it.id == windowId) it.copy(offsetX = (it.offsetX + dx).coerceIn(-160f, 360f), offsetY = (it.offsetY + dy).coerceIn(12f, 680f))
            else it
        }
    }

    fun resizeWindow(windowId: String, dw: Float, dh: Float) {
        _windows.value = _windows.value.map {
            if (it.id == windowId) it.copy(widthDp = (it.widthDp + dw).coerceIn(220f, 520f), heightDp = (it.heightDp + dh).coerceIn(200f, 580f))
            else it
        }
    }

    fun toggleMinimizeWindow(windowId: String) {
        haptics.click(settings.value.hapticsEnabled)
        _windows.value = _windows.value.map { if (it.id == windowId) it.copy(isMinimized = !it.isMinimized) else it }
    }

    fun toggleMaximizeWindow(windowId: String) {
        haptics.click(settings.value.hapticsEnabled)
        _windows.value = _windows.value.map {
            if (it.id == windowId) it.copy(isMaximized = !it.isMaximized, isMinimized = false, zIndex = ++nextZ) else it
        }
    }

    fun togglePinWorldWindow(windowId: String) {
        haptics.click(settings.value.hapticsEnabled)
        val pose = headPose.value
        _windows.value = _windows.value.map {
            if (it.id == windowId) it.copy(
                isPinnedWorld = !it.isPinnedWorld,
                anchorYaw = pose.yawDeg,
                anchorPitch = pose.pitchDeg,
            ) else it
        }
    }

    fun resetWindows() {
        haptics.slice(settings.value.hapticsEnabled)
        _windows.value = defaultWindows()
    }

    private fun defaultWindows(): List<SpatialWindowState> = listOf(
        SpatialWindowState("win_notes", VrAppId.NOTES, 16f, 82f, 320f, 330f, 2),
        SpatialWindowState("win_calc", VrAppId.CALCULATOR, 48f, 178f, 290f, 360f, 3),
    )

    private fun defaultNotifications(): List<VrNotificationItem> = listOf(
        VrNotificationItem(
            id = "welcome_xr",
            titleEn = "Welcome to JIM-VR XR",
            titleBn = "JIM-VR XR-এ স্বাগতম",
            messageEn = "Explore 20 animated Virtual Places, Cinema GL theater, ${com.example.core.VrGameCatalog.count} Arcade games & MediaPipe hand tracking.",
            messageBn = "২০টি অ্যানিমেটেড ভার্চুয়াল প্লেস, সিনেমা থিয়েটার, ${com.example.core.VrGameCatalog.count}টি আর্কেড গেম ও হ্যান্ড ট্র্যাকিং উপভোগ করুন।",
            category = "system",
        ),
        VrNotificationItem(
            id = "tip_palm",
            titleEn = "Quick Tip: Palm Menu",
            titleBn = "টিপস: পাম মেনু",
            messageEn = "Show an open palm toward the camera for half a second to summon the Quick Settings panel.",
            messageBn = "কুইক সেটিংস খুলতে ক্যামেরার সামনে আধা সেকেন্ড হাতের তালু মেলে ধরুন।",
            category = "tip",
        ),
    )

    // Notes CRUD
    fun addNote(title: String, body: String) {
        val t = title.trim(); val b = body.trim()
        if (t.isEmpty() && b.isEmpty()) return
        haptics.click(settings.value.hapticsEnabled)
        viewModelScope.launch { dao.insertNote(VrNoteEntity(title = t.ifEmpty { "Note" }, body = b)) }
    }

    fun deleteNote(id: Long) {
        haptics.click(settings.value.hapticsEnabled)
        viewModelScope.launch { dao.deleteNote(id) }
    }

    // Onubad Translator
    fun translateText(input: String, enToBn: Boolean): String {
        val result = OnubadTranslator.translate(input, enToBn)
        _lastTranslation.value = result
        if (input.isNotBlank() && result.isNotBlank()) {
            haptics.click(settings.value.hapticsEnabled)
            viewModelScope.launch {
                dao.insertTranslation(TranslationHistoryEntity(sourceText = input.trim(), translatedText = result, enToBn = enToBn))
            }
        }
        return result
    }

    fun clearTranslationHistory() {
        haptics.click(settings.value.hapticsEnabled)
        viewModelScope.launch { dao.clearTranslations() }
    }

    // Media Pickers
    fun addPhotos(uris: List<Uri>) {
        if (uris.isNotEmpty()) _selectedPhotoUris.value = (uris + _selectedPhotoUris.value).distinct()
    }

    fun setCinemaMedia(uri: Uri?, isVideo: Boolean) {
        _cinemaMediaUri.value = uri
        _cinemaIsVideo.value = isVideo
    }

    override fun onCleared() {
        headTracker.stop()
        arCoreTracker.stop()
        ambientAudio.stop()
        thermalGuard.stop()
        controllerManager.stop()
        companionEngine.stopHostReceiver()
        spatialAudio.releaseSessionEffects()
        super.onCleared()
    }
}
