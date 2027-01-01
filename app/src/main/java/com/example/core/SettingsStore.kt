package com.example.core

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.airXrDataStore: DataStore<Preferences> by preferencesDataStore(name = "jimvr_prefs")

class SettingsStore(private val context: Context) {
    private object Keys {
        val BRAND_NAME = stringPreferencesKey("brand_name")
        val LANGUAGE = stringPreferencesKey("language")
        val SETUP_COMPLETED = booleanPreferencesKey("setup_completed")
        val FPS_LOCK_60 = booleanPreferencesKey("fps_lock_60")
        val TARGET_FPS = intPreferencesKey("target_fps")
        val GRAPHICS_QUALITY = stringPreferencesKey("graphics_quality")
        val ADAPTIVE_QUALITY = booleanPreferencesKey("adaptive_quality")
        val SBS_VR_MODE = booleanPreferencesKey("sbs_vr_mode")
        val AUTO_LANDSCAPE_SBS = booleanPreferencesKey("auto_landscape_sbs")
        val IPD_MM = floatPreferencesKey("ipd_mm")
        val FOV_SCALE = floatPreferencesKey("fov_scale")
        val LENS_VIGNETTE = floatPreferencesKey("lens_vignette")
        val BARREL_DISTORTION = floatPreferencesKey("barrel_distortion")
        val CHROMATIC_CORRECTION = floatPreferencesKey("chromatic_correction")
        val SCREEN_SEPARATION_DP = floatPreferencesKey("screen_separation_dp")
        val EYE_ALIGN_X = floatPreferencesKey("eye_align_x")
        val EYE_ALIGN_Y = floatPreferencesKey("eye_align_y")
        val NO_GYRO_MODE = booleanPreferencesKey("no_gyro_mode")
        val HEAD_SENSITIVITY = floatPreferencesKey("head_sensitivity")
        val DRIFT_CORRECTION = booleanPreferencesKey("drift_correction")
        val MOTION_STABILIZATION = booleanPreferencesKey("motion_stabilization")
        val ARCORE_6DOF = booleanPreferencesKey("arcore_6dof")
        val HAND_TRACKING = booleanPreferencesKey("hand_tracking")
        val GAZE_CLICK = booleanPreferencesKey("gaze_click")
        val GAZE_HOVER_FEEDBACK = booleanPreferencesKey("gaze_hover_feedback")
        val DWELL_DURATION_MS = intPreferencesKey("dwell_duration_ms")
        val HAND_SENSITIVITY = floatPreferencesKey("hand_sensitivity")
        val USE_FRONT_CAMERA_HANDS = booleanPreferencesKey("use_front_camera_hands")
        val PALM_MENU_ENABLED = booleanPreferencesKey("palm_menu_enabled")
        val PASSTHROUGH = booleanPreferencesKey("passthrough")
        val HAPTICS = booleanPreferencesKey("haptics")
        val KOPA_SOUND = booleanPreferencesKey("kopa_sound")
        val MASTER_VOLUME = floatPreferencesKey("master_volume")
        val AMBIENT_VOLUME = floatPreferencesKey("ambient_volume")
        val SPATIAL_AUDIO = booleanPreferencesKey("spatial_audio")
        val SPATIAL_REVERB_MIX = floatPreferencesKey("spatial_reverb_mix")
        val SPATIAL_ROOM_PRESET = stringPreferencesKey("spatial_room_preset")
        val CINEMA_ENV_PRESET = stringPreferencesKey("cinema_env_preset")
        val CINEMA_THEATER_PRESET = stringPreferencesKey("cinema_theater_preset")
        val CINEMA_AMBIENT_TONE = stringPreferencesKey("cinema_ambient_tone")
        val CINEMA_AMBIENT_INTENSITY = floatPreferencesKey("cinema_ambient_intensity")
        val SELECTED_VIEWER_ID = stringPreferencesKey("selected_viewer_id")
        val AUTO_ENV_BY_TIME = booleanPreferencesKey("auto_env_by_time")
        val AUTO_SWITCH_INTERVAL_MIN = intPreferencesKey("auto_switch_interval_min")
        val ENVIRONMENT = stringPreferencesKey("environment")
        val PLACE_LIGHTING_MODE = stringPreferencesKey("place_lighting_mode")
        val PLACE_BRIGHTNESS = floatPreferencesKey("place_brightness")
        val FAVORITE_PLACES_CSV = stringPreferencesKey("favorite_places_csv")
        val RECENT_APPS_CSV = stringPreferencesKey("recent_apps_csv")
        val FAVORITE_APPS_CSV = stringPreferencesKey("favorite_apps_csv")
        val DEFAULT_KB_BANGLA = booleanPreferencesKey("default_kb_bangla")
        val UI_THEME_PRESET = stringPreferencesKey("ui_theme_preset")
        val MENU_TRANSPARENCY = floatPreferencesKey("menu_transparency")
        val ANIMATION_INTENSITY = floatPreferencesKey("animation_intensity")
        val REC_MODE = stringPreferencesKey("rec_mode")
        val REC_RES_HEIGHT = intPreferencesKey("rec_res_height")
        val REC_FPS = intPreferencesKey("rec_fps")
        val REC_BITRATE_MBPS = intPreferencesKey("rec_bitrate_mbps")
        val REC_INTERNAL_AUDIO = booleanPreferencesKey("rec_internal_audio")
        val REC_MIC_AUDIO = booleanPreferencesKey("rec_mic_audio")
        val CONTROLLER_BINDINGS_CSV = stringPreferencesKey("controller_bindings_csv")
        val ARCADE_DIFFICULTY = stringPreferencesKey("arcade_difficulty")
        val RECENT_GAMES_CSV = stringPreferencesKey("recent_games_csv")
        val GAME_HISTORY_CSV = stringPreferencesKey("game_history_csv")
        val KOPA_BEST_SCORE = intPreferencesKey("kopa_best_score")
        val KOPA_MAX_LEVEL = intPreferencesKey("kopa_max_level")
        val XP_POINTS = intPreferencesKey("xp_points")
        val STREAK_DAYS = intPreferencesKey("streak_days")
        val LAST_ACTIVE_DAY = stringPreferencesKey("last_active_day")
        val DAILY_MISSIONS_DAY = stringPreferencesKey("daily_missions_day")
        val DAILY_GAMES_PLAYED = intPreferencesKey("daily_games_played")
        val DAILY_DRAW_STROKES = intPreferencesKey("daily_draw_strokes")
        val DAILY_TOOLS_USED = intPreferencesKey("daily_tools_used")
        val TOTAL_GAMES_PLAYED = intPreferencesKey("total_games_played")
        val FAVORITE_GAMES_CSV = stringPreferencesKey("favorite_games_csv")
        val GAME_BEST_SCORES_CSV = stringPreferencesKey("game_best_scores_csv")
        val ACHIEVEMENTS_CSV = stringPreferencesKey("achievements_csv")
    }

    val settingsFlow: Flow<VrSettings> = context.airXrDataStore.data.map { prefs -> readFrom(prefs) }

    suspend fun update(transform: (VrSettings) -> VrSettings) {
        context.airXrDataStore.edit { prefs ->
            val next = transform(readFrom(prefs))
            prefs[Keys.BRAND_NAME] = next.brandName.trim().ifEmpty { "JIM VR" }
            prefs[Keys.LANGUAGE] = next.language.code
            prefs[Keys.SETUP_COMPLETED] = next.setupCompleted
            prefs[Keys.FPS_LOCK_60] = next.fpsLock60
            prefs[Keys.TARGET_FPS] = if (next.targetFps >= 90) 90 else 60
            prefs[Keys.GRAPHICS_QUALITY] = next.graphicsQuality.key
            prefs[Keys.ADAPTIVE_QUALITY] = next.adaptiveQuality
            prefs[Keys.SBS_VR_MODE] = next.sbsVrMode
            prefs[Keys.AUTO_LANDSCAPE_SBS] = next.autoLandscapeInSbs
            prefs[Keys.SELECTED_VIEWER_ID] = next.selectedViewerId
            prefs[Keys.IPD_MM] = next.ipdMm.coerceIn(54f, 74f)
            prefs[Keys.FOV_SCALE] = next.fovScale.coerceIn(0.8f, 1.25f)
            prefs[Keys.LENS_VIGNETTE] = next.lensVignette.coerceIn(0f, 0.8f)
            prefs[Keys.BARREL_DISTORTION] = next.barrelDistortion.coerceIn(0f, 0.5f)
            prefs[Keys.CHROMATIC_CORRECTION] = next.chromaticCorrection.coerceIn(0f, 0.05f)
            prefs[Keys.SCREEN_SEPARATION_DP] = next.screenSeparationDp.coerceIn(0f, 18f)
            prefs[Keys.EYE_ALIGN_X] = next.eyeAlignOffsetX.coerceIn(-30f, 30f)
            prefs[Keys.EYE_ALIGN_Y] = next.eyeAlignOffsetY.coerceIn(-30f, 30f)
            prefs[Keys.NO_GYRO_MODE] = next.noGyroMode
            prefs[Keys.HEAD_SENSITIVITY] = next.headSensitivity.coerceIn(0.5f, 2.0f)
            prefs[Keys.DRIFT_CORRECTION] = next.driftCorrectionEnabled
            prefs[Keys.MOTION_STABILIZATION] = next.motionStabilization
            prefs[Keys.ARCORE_6DOF] = next.arCore6DofEnabled
            prefs[Keys.HAND_TRACKING] = next.handTrackingEnabled
            prefs[Keys.GAZE_CLICK] = next.gazeClickEnabled
            prefs[Keys.GAZE_HOVER_FEEDBACK] = next.gazeHoverFeedback
            prefs[Keys.DWELL_DURATION_MS] = next.dwellDurationMs.coerceIn(400, 2000)
            prefs[Keys.HAND_SENSITIVITY] = next.handSensitivity.coerceIn(0.5f, 2.2f)
            prefs[Keys.USE_FRONT_CAMERA_HANDS] = next.useFrontCameraHands
            prefs[Keys.PALM_MENU_ENABLED] = next.palmMenuEnabled
            prefs[Keys.PASSTHROUGH] = next.passthroughEnabled
            prefs[Keys.HAPTICS] = next.hapticsEnabled
            prefs[Keys.KOPA_SOUND] = next.kopaSoundEnabled
            prefs[Keys.MASTER_VOLUME] = next.masterVolume.coerceIn(0f, 1f)
            prefs[Keys.AMBIENT_VOLUME] = next.ambientVolume.coerceIn(0f, 1f)
            prefs[Keys.SPATIAL_AUDIO] = next.spatialAudioEnabled
            prefs[Keys.SPATIAL_REVERB_MIX] = next.spatialReverbMix.coerceIn(0f, 1f)
            prefs[Keys.SPATIAL_ROOM_PRESET] = next.spatialRoomPreset.key
            prefs[Keys.CINEMA_ENV_PRESET] = next.cinemaEnvPreset.key
            prefs[Keys.CINEMA_THEATER_PRESET] = next.cinemaTheaterPreset.key
            prefs[Keys.CINEMA_AMBIENT_TONE] = next.cinemaAmbientTone.key
            prefs[Keys.CINEMA_AMBIENT_INTENSITY] = next.cinemaAmbientIntensity.coerceIn(0f, 1f)
            prefs[Keys.ENVIRONMENT] = next.environment.key
            prefs[Keys.PLACE_LIGHTING_MODE] = next.placeLightingMode.key
            prefs[Keys.PLACE_BRIGHTNESS] = next.placeBrightness.coerceIn(0.2f, 1.2f)
            prefs[Keys.AUTO_ENV_BY_TIME] = next.autoEnvByTime
            prefs[Keys.AUTO_SWITCH_INTERVAL_MIN] = next.autoSwitchIntervalMin.coerceIn(0, 60)
            prefs[Keys.FAVORITE_PLACES_CSV] = next.favoritePlacesCsv
            prefs[Keys.RECENT_APPS_CSV] = next.recentAppsCsv
            prefs[Keys.FAVORITE_APPS_CSV] = next.favoriteAppsCsv
            prefs[Keys.DEFAULT_KB_BANGLA] = next.defaultKeyboardBangla
            prefs[Keys.UI_THEME_PRESET] = next.uiThemePreset.key
            prefs[Keys.MENU_TRANSPARENCY] = next.menuTransparency.coerceIn(0.35f, 0.96f)
            prefs[Keys.ANIMATION_INTENSITY] = next.animationIntensity.coerceIn(0f, 1f)
            prefs[Keys.REC_MODE] = next.recMode.key
            prefs[Keys.REC_RES_HEIGHT] = next.recResolutionHeight.coerceIn(720, 1440)
            prefs[Keys.REC_FPS] = if (next.recFps >= 60) 60 else 30
            prefs[Keys.REC_BITRATE_MBPS] = next.recBitrateMbps.coerceIn(2, 24)
            prefs[Keys.REC_INTERNAL_AUDIO] = next.recInternalAudio
            prefs[Keys.REC_MIC_AUDIO] = next.recMicAudio
            prefs[Keys.CONTROLLER_BINDINGS_CSV] = next.controllerBindingsCsv
            prefs[Keys.ARCADE_DIFFICULTY] = next.arcadeDifficulty.key
            prefs[Keys.RECENT_GAMES_CSV] = next.recentGamesCsv
            prefs[Keys.GAME_HISTORY_CSV] = next.gameHistoryCsv
            prefs[Keys.KOPA_BEST_SCORE] = next.kopaBestScore.coerceAtLeast(0)
            prefs[Keys.KOPA_MAX_LEVEL] = next.kopaMaxLevel.coerceAtLeast(1)
            prefs[Keys.XP_POINTS] = next.xpPoints.coerceAtLeast(0)
            prefs[Keys.STREAK_DAYS] = next.streakDays.coerceAtLeast(1)
            prefs[Keys.LAST_ACTIVE_DAY] = next.lastActiveDay
            prefs[Keys.DAILY_MISSIONS_DAY] = next.dailyMissionsDay
            prefs[Keys.DAILY_GAMES_PLAYED] = next.dailyGamesPlayed.coerceAtLeast(0)
            prefs[Keys.DAILY_DRAW_STROKES] = next.dailyDrawStrokes.coerceAtLeast(0)
            prefs[Keys.DAILY_TOOLS_USED] = next.dailyToolsUsed.coerceAtLeast(0)
            prefs[Keys.TOTAL_GAMES_PLAYED] = next.totalGamesPlayed.coerceAtLeast(0)
            prefs[Keys.FAVORITE_GAMES_CSV] = next.favoriteGameIdsCsv
            prefs[Keys.GAME_BEST_SCORES_CSV] = next.gameBestScoresCsv
            prefs[Keys.ACHIEVEMENTS_CSV] = next.achievementsCsv
        }
    }

    private fun readFrom(prefs: Preferences): VrSettings {
        val defaults = VrSettings()
        val langCode = prefs[Keys.LANGUAGE] ?: defaults.language.code
        val envKey = prefs[Keys.ENVIRONMENT] ?: defaults.environment.key
        val roomKey = prefs[Keys.SPATIAL_ROOM_PRESET] ?: defaults.spatialRoomPreset.key
        val cinemaEnvKey = prefs[Keys.CINEMA_ENV_PRESET] ?: defaults.cinemaEnvPreset.key
        val cinemaTheaterKey = prefs[Keys.CINEMA_THEATER_PRESET] ?: defaults.cinemaTheaterPreset.key
        val toneKey = prefs[Keys.CINEMA_AMBIENT_TONE] ?: defaults.cinemaAmbientTone.key
        val qualityKey = prefs[Keys.GRAPHICS_QUALITY] ?: defaults.graphicsQuality.key
        val lightingKey = prefs[Keys.PLACE_LIGHTING_MODE] ?: defaults.placeLightingMode.key
        val themeKey = prefs[Keys.UI_THEME_PRESET] ?: defaults.uiThemePreset.key
        val recModeKey = prefs[Keys.REC_MODE] ?: defaults.recMode.key
        val diffKey = prefs[Keys.ARCADE_DIFFICULTY] ?: defaults.arcadeDifficulty.key
        return VrSettings(
            brandName = prefs[Keys.BRAND_NAME]?.takeIf { it.isNotBlank() } ?: defaults.brandName,
            language = AppLanguage.entries.firstOrNull { it.code == langCode } ?: defaults.language,
            setupCompleted = prefs[Keys.SETUP_COMPLETED] ?: defaults.setupCompleted,
            fpsLock60 = prefs[Keys.FPS_LOCK_60] ?: defaults.fpsLock60,
            targetFps = prefs[Keys.TARGET_FPS] ?: defaults.targetFps,
            graphicsQuality = GraphicsQuality.entries.firstOrNull { it.key == qualityKey } ?: defaults.graphicsQuality,
            adaptiveQuality = prefs[Keys.ADAPTIVE_QUALITY] ?: defaults.adaptiveQuality,
            sbsVrMode = prefs[Keys.SBS_VR_MODE] ?: defaults.sbsVrMode,
            autoLandscapeInSbs = prefs[Keys.AUTO_LANDSCAPE_SBS] ?: defaults.autoLandscapeInSbs,
            selectedViewerId = prefs[Keys.SELECTED_VIEWER_ID] ?: defaults.selectedViewerId,
            ipdMm = prefs[Keys.IPD_MM] ?: defaults.ipdMm,
            fovScale = prefs[Keys.FOV_SCALE] ?: defaults.fovScale,
            lensVignette = prefs[Keys.LENS_VIGNETTE] ?: defaults.lensVignette,
            barrelDistortion = prefs[Keys.BARREL_DISTORTION] ?: defaults.barrelDistortion,
            chromaticCorrection = prefs[Keys.CHROMATIC_CORRECTION] ?: defaults.chromaticCorrection,
            screenSeparationDp = prefs[Keys.SCREEN_SEPARATION_DP] ?: defaults.screenSeparationDp,
            eyeAlignOffsetX = prefs[Keys.EYE_ALIGN_X] ?: defaults.eyeAlignOffsetX,
            eyeAlignOffsetY = prefs[Keys.EYE_ALIGN_Y] ?: defaults.eyeAlignOffsetY,
            noGyroMode = prefs[Keys.NO_GYRO_MODE] ?: defaults.noGyroMode,
            headSensitivity = prefs[Keys.HEAD_SENSITIVITY] ?: defaults.headSensitivity,
            driftCorrectionEnabled = prefs[Keys.DRIFT_CORRECTION] ?: defaults.driftCorrectionEnabled,
            motionStabilization = prefs[Keys.MOTION_STABILIZATION] ?: defaults.motionStabilization,
            arCore6DofEnabled = prefs[Keys.ARCORE_6DOF] ?: defaults.arCore6DofEnabled,
            handTrackingEnabled = prefs[Keys.HAND_TRACKING] ?: defaults.handTrackingEnabled,
            gazeClickEnabled = prefs[Keys.GAZE_CLICK] ?: defaults.gazeClickEnabled,
            gazeHoverFeedback = prefs[Keys.GAZE_HOVER_FEEDBACK] ?: defaults.gazeHoverFeedback,
            dwellDurationMs = prefs[Keys.DWELL_DURATION_MS] ?: defaults.dwellDurationMs,
            handSensitivity = prefs[Keys.HAND_SENSITIVITY] ?: defaults.handSensitivity,
            useFrontCameraHands = prefs[Keys.USE_FRONT_CAMERA_HANDS] ?: defaults.useFrontCameraHands,
            palmMenuEnabled = prefs[Keys.PALM_MENU_ENABLED] ?: defaults.palmMenuEnabled,
            passthroughEnabled = prefs[Keys.PASSTHROUGH] ?: defaults.passthroughEnabled,
            hapticsEnabled = prefs[Keys.HAPTICS] ?: defaults.hapticsEnabled,
            kopaSoundEnabled = prefs[Keys.KOPA_SOUND] ?: defaults.kopaSoundEnabled,
            masterVolume = prefs[Keys.MASTER_VOLUME] ?: defaults.masterVolume,
            ambientVolume = prefs[Keys.AMBIENT_VOLUME] ?: defaults.ambientVolume,
            spatialAudioEnabled = prefs[Keys.SPATIAL_AUDIO] ?: defaults.spatialAudioEnabled,
            spatialReverbMix = prefs[Keys.SPATIAL_REVERB_MIX] ?: defaults.spatialReverbMix,
            spatialRoomPreset = SpatialRoomPreset.entries.firstOrNull { it.key == roomKey } ?: defaults.spatialRoomPreset,
            cinemaEnvPreset = CinemaEnvPreset.entries.firstOrNull { it.key == cinemaEnvKey } ?: defaults.cinemaEnvPreset,
            cinemaTheaterPreset = CinemaTheaterPreset.entries.firstOrNull { it.key == cinemaTheaterKey } ?: defaults.cinemaTheaterPreset,
            cinemaAmbientTone = AmbientLightTone.entries.firstOrNull { it.key == toneKey } ?: defaults.cinemaAmbientTone,
            cinemaAmbientIntensity = prefs[Keys.CINEMA_AMBIENT_INTENSITY] ?: defaults.cinemaAmbientIntensity,
            environment = VrEnvironment.entries.firstOrNull { it.key == envKey } ?: defaults.environment,
            placeLightingMode = PlaceLightingMode.entries.firstOrNull { it.key == lightingKey } ?: defaults.placeLightingMode,
            placeBrightness = prefs[Keys.PLACE_BRIGHTNESS] ?: defaults.placeBrightness,
            autoEnvByTime = prefs[Keys.AUTO_ENV_BY_TIME] ?: defaults.autoEnvByTime,
            autoSwitchIntervalMin = prefs[Keys.AUTO_SWITCH_INTERVAL_MIN] ?: defaults.autoSwitchIntervalMin,
            favoritePlacesCsv = prefs[Keys.FAVORITE_PLACES_CSV] ?: defaults.favoritePlacesCsv,
            recentAppsCsv = prefs[Keys.RECENT_APPS_CSV] ?: defaults.recentAppsCsv,
            favoriteAppsCsv = prefs[Keys.FAVORITE_APPS_CSV] ?: defaults.favoriteAppsCsv,
            defaultKeyboardBangla = prefs[Keys.DEFAULT_KB_BANGLA] ?: defaults.defaultKeyboardBangla,
            uiThemePreset = UiThemePreset.entries.firstOrNull { it.key == themeKey } ?: defaults.uiThemePreset,
            menuTransparency = prefs[Keys.MENU_TRANSPARENCY] ?: defaults.menuTransparency,
            animationIntensity = prefs[Keys.ANIMATION_INTENSITY] ?: defaults.animationIntensity,
            recMode = RecordingMode.entries.firstOrNull { it.key == recModeKey } ?: defaults.recMode,
            recResolutionHeight = prefs[Keys.REC_RES_HEIGHT] ?: defaults.recResolutionHeight,
            recFps = prefs[Keys.REC_FPS] ?: defaults.recFps,
            recBitrateMbps = prefs[Keys.REC_BITRATE_MBPS] ?: defaults.recBitrateMbps,
            recInternalAudio = prefs[Keys.REC_INTERNAL_AUDIO] ?: defaults.recInternalAudio,
            recMicAudio = prefs[Keys.REC_MIC_AUDIO] ?: defaults.recMicAudio,
            controllerBindingsCsv = prefs[Keys.CONTROLLER_BINDINGS_CSV] ?: defaults.controllerBindingsCsv,
            arcadeDifficulty = ArcadeDifficulty.entries.firstOrNull { it.key == diffKey } ?: defaults.arcadeDifficulty,
            recentGamesCsv = prefs[Keys.RECENT_GAMES_CSV] ?: defaults.recentGamesCsv,
            gameHistoryCsv = prefs[Keys.GAME_HISTORY_CSV] ?: defaults.gameHistoryCsv,
            kopaBestScore = prefs[Keys.KOPA_BEST_SCORE] ?: defaults.kopaBestScore,
            kopaMaxLevel = prefs[Keys.KOPA_MAX_LEVEL] ?: defaults.kopaMaxLevel,
            xpPoints = prefs[Keys.XP_POINTS] ?: defaults.xpPoints,
            streakDays = prefs[Keys.STREAK_DAYS] ?: defaults.streakDays,
            lastActiveDay = prefs[Keys.LAST_ACTIVE_DAY] ?: defaults.lastActiveDay,
            dailyMissionsDay = prefs[Keys.DAILY_MISSIONS_DAY] ?: defaults.dailyMissionsDay,
            dailyGamesPlayed = prefs[Keys.DAILY_GAMES_PLAYED] ?: defaults.dailyGamesPlayed,
            dailyDrawStrokes = prefs[Keys.DAILY_DRAW_STROKES] ?: defaults.dailyDrawStrokes,
            dailyToolsUsed = prefs[Keys.DAILY_TOOLS_USED] ?: defaults.dailyToolsUsed,
            totalGamesPlayed = prefs[Keys.TOTAL_GAMES_PLAYED] ?: defaults.totalGamesPlayed,
            favoriteGameIdsCsv = prefs[Keys.FAVORITE_GAMES_CSV] ?: defaults.favoriteGameIdsCsv,
            gameBestScoresCsv = prefs[Keys.GAME_BEST_SCORES_CSV] ?: defaults.gameBestScoresCsv,
            achievementsCsv = prefs[Keys.ACHIEVEMENTS_CSV] ?: defaults.achievementsCsv,
        )
    }
}
