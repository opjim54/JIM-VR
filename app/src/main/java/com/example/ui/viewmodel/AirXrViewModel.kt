package com.example.ui.viewmodel

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.core.AirXrDatabase
import com.example.core.AmbientLightTone
import com.example.core.AppLanguage
import com.example.core.CinemaEnvPreset
import com.example.core.HandCursorState
import com.example.core.HeadPose
import com.example.core.SettingsStore
import com.example.core.SpatialRoomPreset
import com.example.core.SpatialWindowState
import com.example.core.TranslationHistoryEntity
import com.example.core.ViewerCatalog
import com.example.core.VrAppId
import com.example.core.VrDestination
import com.example.core.VrEnvironment
import com.example.core.VrGameInfo
import com.example.core.VrNoteEntity
import com.example.core.VrSettings
import com.example.engine.HeadTrackerEngine
import com.example.engine.OnubadTranslator
import com.example.engine.SpatialAudioEngine
import com.example.engine.VrHaptics
import java.util.Calendar
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.util.UUID

class AirXrViewModel(application: Application) : AndroidViewModel(application) {
    private val settingsStore = SettingsStore(application)
    private val db = AirXrDatabase.getInstance(application)
    private val dao = db.vrDao()
    val headTracker = HeadTrackerEngine(application)
    val haptics = VrHaptics(application)
    val spatialAudio = SpatialAudioEngine()

    val settings: StateFlow<VrSettings> = settingsStore.settingsFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, VrSettings())

    val notes: StateFlow<List<VrNoteEntity>> = dao.observeNotes()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val translationHistory: StateFlow<List<TranslationHistoryEntity>> = dao.observeTranslations()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val headPose: StateFlow<HeadPose> = headTracker.pose

    private val _destination = MutableStateFlow(VrDestination.LAUNCHER)
    val destination: StateFlow<VrDestination> = _destination.asStateFlow()

    private val _handCursor = MutableStateFlow(HandCursorState())
    val handCursor: StateFlow<HandCursorState> = _handCursor.asStateFlow()

    private val _measuredFps = MutableStateFlow(60)
    val measuredFps: StateFlow<Int> = _measuredFps.asStateFlow()

    private val _hasCameraPermission = MutableStateFlow(false)
    val hasCameraPermission: StateFlow<Boolean> = _hasCameraPermission.asStateFlow()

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

    private val _activeArcadeGameId = MutableStateFlow("rhythm")
    val activeArcadeGameId: StateFlow<String> = _activeArcadeGameId.asStateFlow()

    private var nextZ = 10

    init {
        headTracker.start()
        viewModelScope.launch {
            settings.collect { s ->
                headTracker.setNoGyroPreferred(s.noGyroMode)
            }
        }
    }

    fun navigate(dest: VrDestination) {
        haptics.click(settings.value.hapticsEnabled)
        _destination.value = dest
        if (dest != VrDestination.LAUNCHER && dest != VrDestination.SETTINGS && dest != VrDestination.MISSIONS) {
            recordToolUsed()
        }
    }

    fun navigateBack() {
        haptics.click(settings.value.hapticsEnabled)
        _destination.value = when (_destination.value) {
            VrDestination.ARCADE_GAME -> VrDestination.VR_ARCADE
            else -> VrDestination.LAUNCHER
        }
    }

    fun launchArcadeGame(game: VrGameInfo) {
        haptics.click(settings.value.hapticsEnabled)
        if (game.id == "kopa") {
            _destination.value = VrDestination.KOPA_GAME
        } else {
            _activeArcadeGameId.value = game.id
            _destination.value = VrDestination.ARCADE_GAME
        }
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

    fun toggleAutoEnvByTime() {
        haptics.click(settings.value.hapticsEnabled)
        val nowHour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
        val timeEnv = when (nowHour) {
            in 5..7 -> VrEnvironment.RIVER
            in 8..16 -> VrEnvironment.FUTURE_PLAZA
            in 17..19 -> VrEnvironment.SUNSET_PENTHOUSE
            else -> VrEnvironment.NIGHT_STREET
        }
        viewModelScope.launch {
            settingsStore.update {
                val nextAuto = !it.autoEnvByTime
                it.copy(
                    autoEnvByTime = nextAuto,
                    environment = if (nextAuto) timeEnv else it.environment,
                )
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
                val sameDay = current.dailyMissionsDay == today
                current.copy(
                    xpPoints = current.xpPoints + earnedXp,
                    totalGamesPlayed = current.totalGamesPlayed + 1,
                    dailyMissionsDay = today,
                    dailyGamesPlayed = (if (sameDay) current.dailyGamesPlayed else 0) + 1,
                    gameBestScoresCsv = scoresMap.entries.joinToString(",") { "${it.key}:${it.value}" },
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

    fun updateMeasuredFps(fps: Int) {
        _measuredFps.value = fps.coerceIn(1, 144)
    }

    fun setCameraPermissionGranted(granted: Boolean) {
        _hasCameraPermission.value = granted
    }

    fun updateHandCursor(state: HandCursorState) {
        _handCursor.value = state
    }

    fun toggleLanguage() {
        val next = if (settings.value.language == AppLanguage.EN) AppLanguage.BN else AppLanguage.EN
        setLanguage(next)
    }

    fun setLanguage(language: AppLanguage) {
        haptics.click(settings.value.hapticsEnabled)
        viewModelScope.launch {
            settingsStore.update { it.copy(language = language) }
        }
    }

    fun setBrandName(name: String) {
        haptics.click(settings.value.hapticsEnabled)
        viewModelScope.launch {
            settingsStore.update { it.copy(brandName = name.trim().ifEmpty { "JIM VR" }) }
        }
    }

    fun updateDwellProgress(progress: Float) {
        val current = _handCursor.value
        if (kotlin.math.abs(current.dwellProgress - progress) > 0.02f) {
            _handCursor.value = current.copy(dwellProgress = progress)
        }
    }

    fun toggleAutoLandscapeInSbs() {
        haptics.click(settings.value.hapticsEnabled)
        viewModelScope.launch {
            settingsStore.update { it.copy(autoLandscapeInSbs = !it.autoLandscapeInSbs) }
        }
    }

    fun toggleGazeClick() {
        haptics.click(settings.value.hapticsEnabled)
        viewModelScope.launch {
            settingsStore.update { it.copy(gazeClickEnabled = !it.gazeClickEnabled) }
        }
    }

    fun toggleKopaSound() {
        haptics.click(settings.value.hapticsEnabled)
        viewModelScope.launch {
            settingsStore.update { it.copy(kopaSoundEnabled = !it.kopaSoundEnabled) }
        }
    }

    fun toggleSpatialAudio() {
        haptics.click(settings.value.hapticsEnabled)
        val nextEnabled = !settings.value.spatialAudioEnabled
        viewModelScope.launch {
            settingsStore.update { it.copy(spatialAudioEnabled = nextEnabled) }
        }
        spatialAudio.updateMediaEffect(nextEnabled, settings.value.spatialReverbMix, settings.value.spatialRoomPreset)
        if (nextEnabled) {
            testSpatialAudioPing()
        }
    }

    fun setSpatialReverbMix(mix: Float) {
        viewModelScope.launch {
            settingsStore.update { it.copy(spatialReverbMix = mix) }
        }
        spatialAudio.updateMediaEffect(settings.value.spatialAudioEnabled, mix, settings.value.spatialRoomPreset)
    }

    fun setSpatialRoomPreset(preset: SpatialRoomPreset) {
        haptics.click(settings.value.hapticsEnabled)
        viewModelScope.launch {
            settingsStore.update { it.copy(spatialRoomPreset = preset) }
        }
        spatialAudio.updateMediaEffect(settings.value.spatialAudioEnabled, settings.value.spatialReverbMix, preset)
    }

    fun testSpatialAudioPing() {
        val s = settings.value
        spatialAudio.playSpatialTestPing(
            enabled = s.spatialAudioEnabled,
            mix = s.spatialReverbMix,
            preset = s.spatialRoomPreset,
            headYawDeg = headPose.value.yawDeg,
        )
    }

    fun setCinemaEnvPreset(preset: CinemaEnvPreset) {
        haptics.click(settings.value.hapticsEnabled)
        viewModelScope.launch {
            settingsStore.update { it.copy(cinemaEnvPreset = preset) }
        }
    }

    fun setCinemaAmbientTone(tone: AmbientLightTone) {
        haptics.click(settings.value.hapticsEnabled)
        viewModelScope.launch {
            settingsStore.update { it.copy(cinemaAmbientTone = tone) }
        }
    }

    fun setCinemaAmbientIntensity(intensity: Float) {
        viewModelScope.launch {
            settingsStore.update { it.copy(cinemaAmbientIntensity = intensity) }
        }
    }

    fun setBarrelDistortion(value: Float) {
        viewModelScope.launch {
            settingsStore.update { it.copy(barrelDistortion = value) }
        }
    }

    fun toggleSbsMode() {
        haptics.click(settings.value.hapticsEnabled)
        viewModelScope.launch { settingsStore.update { it.copy(sbsVrMode = !it.sbsVrMode) } }
    }

    fun togglePassthrough() {
        haptics.click(settings.value.hapticsEnabled)
        viewModelScope.launch { settingsStore.update { it.copy(passthroughEnabled = !it.passthroughEnabled) } }
    }

    fun toggleFpsLock() {
        haptics.click(settings.value.hapticsEnabled)
        viewModelScope.launch { settingsStore.update { it.copy(fpsLock60 = !it.fpsLock60) } }
    }

    fun toggleNoGyro() {
        haptics.click(settings.value.hapticsEnabled)
        viewModelScope.launch { settingsStore.update { it.copy(noGyroMode = !it.noGyroMode) } }
    }

    fun toggleHandTracking() {
        haptics.click(settings.value.hapticsEnabled)
        viewModelScope.launch { settingsStore.update { it.copy(handTrackingEnabled = !it.handTrackingEnabled) } }
    }

    fun toggleHaptics() {
        viewModelScope.launch { settingsStore.update { it.copy(hapticsEnabled = !it.hapticsEnabled) } }
    }

    fun toggleDefaultKeyboardBangla() {
        haptics.click(settings.value.hapticsEnabled)
        viewModelScope.launch {
            settingsStore.update { it.copy(defaultKeyboardBangla = !it.defaultKeyboardBangla) }
        }
    }

    fun setIpdMm(value: Float) {
        viewModelScope.launch { settingsStore.update { it.copy(ipdMm = value) } }
    }

    fun setFovScale(value: Float) {
        viewModelScope.launch { settingsStore.update { it.copy(fovScale = value) } }
    }

    fun setLensVignette(value: Float) {
        viewModelScope.launch { settingsStore.update { it.copy(lensVignette = value) } }
    }

    fun setHandSensitivity(value: Float) {
        viewModelScope.launch { settingsStore.update { it.copy(handSensitivity = value) } }
    }

    fun setEnvironment(env: VrEnvironment) {
        haptics.click(settings.value.hapticsEnabled)
        viewModelScope.launch { settingsStore.update { it.copy(environment = env) } }
    }

    fun recenterGaze() {
        haptics.slice(settings.value.hapticsEnabled)
        headTracker.recenter()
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

    // Floating Spatial Windows
    fun openWindow(appId: VrAppId) {
        haptics.click(settings.value.hapticsEnabled)
        val existing = _windows.value.firstOrNull { it.appId == appId }
        if (existing != null) {
            bringWindowToFront(existing.id)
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
        _windows.value = _windows.value.map {
            if (it.id == windowId) it.copy(zIndex = ++nextZ) else it
        }
    }

    fun moveWindow(windowId: String, dx: Float, dy: Float) {
        _windows.value = _windows.value.map {
            if (it.id == windowId) {
                it.copy(
                    offsetX = (it.offsetX + dx).coerceIn(-160f, 360f),
                    offsetY = (it.offsetY + dy).coerceIn(12f, 680f),
                )
            } else {
                it
            }
        }
    }

    fun resizeWindow(windowId: String, dw: Float, dh: Float) {
        _windows.value = _windows.value.map {
            if (it.id == windowId) {
                it.copy(
                    widthDp = (it.widthDp + dw).coerceIn(220f, 520f),
                    heightDp = (it.heightDp + dh).coerceIn(200f, 580f),
                )
            } else {
                it
            }
        }
    }

    fun resetWindows() {
        haptics.slice(settings.value.hapticsEnabled)
        _windows.value = defaultWindows()
    }

    private fun defaultWindows(): List<SpatialWindowState> = listOf(
        SpatialWindowState(
            id = "win_notes",
            appId = VrAppId.NOTES,
            offsetX = 16f,
            offsetY = 82f,
            widthDp = 320f,
            heightDp = 330f,
            zIndex = 2,
        ),
        SpatialWindowState(
            id = "win_calc",
            appId = VrAppId.CALCULATOR,
            offsetX = 48f,
            offsetY = 178f,
            widthDp = 290f,
            heightDp = 360f,
            zIndex = 3,
        ),
    )

    // Notes CRUD
    fun addNote(title: String, body: String) {
        val t = title.trim()
        val b = body.trim()
        if (t.isEmpty() && b.isEmpty()) return
        haptics.click(settings.value.hapticsEnabled)
        viewModelScope.launch {
            dao.insertNote(VrNoteEntity(title = t.ifEmpty { "Note" }, body = b))
        }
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
                dao.insertTranslation(
                    TranslationHistoryEntity(
                        sourceText = input.trim(),
                        translatedText = result,
                        enToBn = enToBn,
                    ),
                )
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
        if (uris.isNotEmpty()) {
            _selectedPhotoUris.value = (uris + _selectedPhotoUris.value).distinct()
        }
    }

    fun setCinemaMedia(uri: Uri?, isVideo: Boolean) {
        _cinemaMediaUri.value = uri
        _cinemaIsVideo.value = isVideo
    }

    override fun onCleared() {
        headTracker.stop()
        spatialAudio.releaseSessionEffects()
        super.onCleared()
    }
}
