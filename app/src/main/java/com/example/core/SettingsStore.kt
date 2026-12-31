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
        val FPS_LOCK_60 = booleanPreferencesKey("fps_lock_60")
        val SBS_VR_MODE = booleanPreferencesKey("sbs_vr_mode")
        val AUTO_LANDSCAPE_SBS = booleanPreferencesKey("auto_landscape_sbs")
        val IPD_MM = floatPreferencesKey("ipd_mm")
        val FOV_SCALE = floatPreferencesKey("fov_scale")
        val LENS_VIGNETTE = floatPreferencesKey("lens_vignette")
        val BARREL_DISTORTION = floatPreferencesKey("barrel_distortion")
        val NO_GYRO_MODE = booleanPreferencesKey("no_gyro_mode")
        val HAND_TRACKING = booleanPreferencesKey("hand_tracking")
        val GAZE_CLICK = booleanPreferencesKey("gaze_click")
        val HAND_SENSITIVITY = floatPreferencesKey("hand_sensitivity")
        val PASSTHROUGH = booleanPreferencesKey("passthrough")
        val HAPTICS = booleanPreferencesKey("haptics")
        val KOPA_SOUND = booleanPreferencesKey("kopa_sound")
        val SPATIAL_AUDIO = booleanPreferencesKey("spatial_audio")
        val SPATIAL_REVERB_MIX = floatPreferencesKey("spatial_reverb_mix")
        val SPATIAL_ROOM_PRESET = stringPreferencesKey("spatial_room_preset")
        val CINEMA_ENV_PRESET = stringPreferencesKey("cinema_env_preset")
        val CINEMA_AMBIENT_TONE = stringPreferencesKey("cinema_ambient_tone")
        val CINEMA_AMBIENT_INTENSITY = floatPreferencesKey("cinema_ambient_intensity")
        val SELECTED_VIEWER_ID = stringPreferencesKey("selected_viewer_id")
        val AUTO_ENV_BY_TIME = booleanPreferencesKey("auto_env_by_time")
        val ENVIRONMENT = stringPreferencesKey("environment")
        val DEFAULT_KB_BANGLA = booleanPreferencesKey("default_kb_bangla")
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
            prefs[Keys.FPS_LOCK_60] = next.fpsLock60
            prefs[Keys.SBS_VR_MODE] = next.sbsVrMode
            prefs[Keys.AUTO_LANDSCAPE_SBS] = next.autoLandscapeInSbs
            prefs[Keys.SELECTED_VIEWER_ID] = next.selectedViewerId
            prefs[Keys.IPD_MM] = next.ipdMm.coerceIn(54f, 74f)
            prefs[Keys.FOV_SCALE] = next.fovScale.coerceIn(0.8f, 1.25f)
            prefs[Keys.LENS_VIGNETTE] = next.lensVignette.coerceIn(0f, 0.8f)
            prefs[Keys.BARREL_DISTORTION] = next.barrelDistortion.coerceIn(0f, 0.5f)
            prefs[Keys.NO_GYRO_MODE] = next.noGyroMode
            prefs[Keys.HAND_TRACKING] = next.handTrackingEnabled
            prefs[Keys.GAZE_CLICK] = next.gazeClickEnabled
            prefs[Keys.HAND_SENSITIVITY] = next.handSensitivity.coerceIn(0.5f, 2.2f)
            prefs[Keys.PASSTHROUGH] = next.passthroughEnabled
            prefs[Keys.HAPTICS] = next.hapticsEnabled
            prefs[Keys.KOPA_SOUND] = next.kopaSoundEnabled
            prefs[Keys.SPATIAL_AUDIO] = next.spatialAudioEnabled
            prefs[Keys.SPATIAL_REVERB_MIX] = next.spatialReverbMix.coerceIn(0f, 1f)
            prefs[Keys.SPATIAL_ROOM_PRESET] = next.spatialRoomPreset.key
            prefs[Keys.CINEMA_ENV_PRESET] = next.cinemaEnvPreset.key
            prefs[Keys.CINEMA_AMBIENT_TONE] = next.cinemaAmbientTone.key
            prefs[Keys.CINEMA_AMBIENT_INTENSITY] = next.cinemaAmbientIntensity.coerceIn(0f, 1f)
            prefs[Keys.ENVIRONMENT] = next.environment.key
            prefs[Keys.AUTO_ENV_BY_TIME] = next.autoEnvByTime
            prefs[Keys.DEFAULT_KB_BANGLA] = next.defaultKeyboardBangla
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
        val langCode = prefs[Keys.LANGUAGE] ?: AppLanguage.EN.code
        val envKey = prefs[Keys.ENVIRONMENT] ?: VrEnvironment.AURORA.key
        val roomKey = prefs[Keys.SPATIAL_ROOM_PRESET] ?: SpatialRoomPreset.IMAX.key
        val cinemaEnvKey = prefs[Keys.CINEMA_ENV_PRESET] ?: CinemaEnvPreset.IMAX_THEATER.key
        val toneKey = prefs[Keys.CINEMA_AMBIENT_TONE] ?: AmbientLightTone.CYAN.key
        return VrSettings(
            brandName = prefs[Keys.BRAND_NAME]?.takeIf { it.isNotBlank() } ?: "JIM VR",
            language = AppLanguage.entries.firstOrNull { it.code == langCode } ?: AppLanguage.EN,
            fpsLock60 = prefs[Keys.FPS_LOCK_60] ?: true,
            sbsVrMode = prefs[Keys.SBS_VR_MODE] ?: false,
            autoLandscapeInSbs = prefs[Keys.AUTO_LANDSCAPE_SBS] ?: true,
            selectedViewerId = prefs[Keys.SELECTED_VIEWER_ID] ?: "vrbox-1",
            ipdMm = prefs[Keys.IPD_MM] ?: 63f,
            fovScale = prefs[Keys.FOV_SCALE] ?: 1.0f,
            lensVignette = prefs[Keys.LENS_VIGNETTE] ?: 0.35f,
            barrelDistortion = prefs[Keys.BARREL_DISTORTION] ?: 0.22f,
            noGyroMode = prefs[Keys.NO_GYRO_MODE] ?: true,
            handTrackingEnabled = prefs[Keys.HAND_TRACKING] ?: true,
            gazeClickEnabled = prefs[Keys.GAZE_CLICK] ?: true,
            handSensitivity = prefs[Keys.HAND_SENSITIVITY] ?: 1.15f,
            passthroughEnabled = prefs[Keys.PASSTHROUGH] ?: false,
            hapticsEnabled = prefs[Keys.HAPTICS] ?: true,
            kopaSoundEnabled = prefs[Keys.KOPA_SOUND] ?: true,
            spatialAudioEnabled = prefs[Keys.SPATIAL_AUDIO] ?: true,
            spatialReverbMix = prefs[Keys.SPATIAL_REVERB_MIX] ?: 0.62f,
            spatialRoomPreset = SpatialRoomPreset.entries.firstOrNull { it.key == roomKey } ?: SpatialRoomPreset.IMAX,
            cinemaEnvPreset = CinemaEnvPreset.entries.firstOrNull { it.key == cinemaEnvKey } ?: CinemaEnvPreset.IMAX_THEATER,
            cinemaAmbientTone = AmbientLightTone.entries.firstOrNull { it.key == toneKey } ?: AmbientLightTone.CYAN,
            cinemaAmbientIntensity = prefs[Keys.CINEMA_AMBIENT_INTENSITY] ?: 0.65f,
            environment = VrEnvironment.entries.firstOrNull { it.key == envKey } ?: VrEnvironment.AURORA,
            autoEnvByTime = prefs[Keys.AUTO_ENV_BY_TIME] ?: false,
            defaultKeyboardBangla = prefs[Keys.DEFAULT_KB_BANGLA] ?: false,
            kopaBestScore = prefs[Keys.KOPA_BEST_SCORE] ?: 0,
            kopaMaxLevel = prefs[Keys.KOPA_MAX_LEVEL] ?: 1,
            xpPoints = prefs[Keys.XP_POINTS] ?: 0,
            streakDays = prefs[Keys.STREAK_DAYS] ?: 1,
            lastActiveDay = prefs[Keys.LAST_ACTIVE_DAY] ?: "",
            dailyMissionsDay = prefs[Keys.DAILY_MISSIONS_DAY] ?: "",
            dailyGamesPlayed = prefs[Keys.DAILY_GAMES_PLAYED] ?: 0,
            dailyDrawStrokes = prefs[Keys.DAILY_DRAW_STROKES] ?: 0,
            dailyToolsUsed = prefs[Keys.DAILY_TOOLS_USED] ?: 0,
            totalGamesPlayed = prefs[Keys.TOTAL_GAMES_PLAYED] ?: 0,
            favoriteGameIdsCsv = prefs[Keys.FAVORITE_GAMES_CSV] ?: "kopa,rhythm,fruit,slowtime,fallingblocks,archery",
            gameBestScoresCsv = prefs[Keys.GAME_BEST_SCORES_CSV] ?: "",
            achievementsCsv = prefs[Keys.ACHIEVEMENTS_CSV] ?: "",
        )
    }
}
