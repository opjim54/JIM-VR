package com.example.core

import androidx.compose.runtime.Immutable

enum class VrDestination {
    LAUNCHER,
    FLOATING_ROOM,
    CINEMA,
    VR_ARCADE,
    ARCADE_GAME,
    KOPA_GAME,
    AIR_DRAW,
    MISSIONS,
    ONUBAD,
    BROWSER,
    YOUTUBE,
    NOTES,
    CALCULATOR,
    PHOTOS,
    TELEPROMPTER,
    HAND_GUIDE,
    SETTINGS,
}

enum class VrAppId {
    NOTES,
    CALCULATOR,
    ONUBAD,
    BROWSER,
    YOUTUBE,
    PHOTOS,
    TELEPROMPTER,
}

enum class VrEnvironment(val key: String) {
    AURORA("aurora"),
    CINEMA("cinema"),
    RIVER("river"),
    OBSIDIAN("obsidian"),
    NIGHT_STREET("night_street"),
    FUTURE_PLAZA("future_plaza"),
    SUNSET_PENTHOUSE("sunset_penthouse"),
}

enum class SpatialRoomPreset(val key: String) {
    IMAX("imax"),
    HALL("hall"),
    OPEN_AIR("open_air"),
    STUDIO("studio"),
}

enum class CinemaEnvPreset(val key: String) {
    IMAX_THEATER("imax"),
    AURORA_LAKE("aurora"),
    VOID_OLED("void"),
}

enum class AmbientLightTone(val key: String, val colorHex: Long) {
    CYAN("cyan", 0xFF22E5FF),
    AMBER("amber", 0xFFFFBC52),
    VIOLET("violet", 0xFF9172FF),
    EMERALD("emerald", 0xFF34F5A4),
    CORAL("coral", 0xFFFF6178),
}

@Immutable
data class VrSettings(
    val brandName: String = "JIM VR",
    val language: AppLanguage = AppLanguage.EN,
    val fpsLock60: Boolean = true,
    val sbsVrMode: Boolean = false,
    val autoLandscapeInSbs: Boolean = true,
    val selectedViewerId: String = "vrbox-1",
    val ipdMm: Float = 63f,
    val fovScale: Float = 1.0f,
    val lensVignette: Float = 0.35f,
    val barrelDistortion: Float = 0.22f,
    val noGyroMode: Boolean = true,
    val handTrackingEnabled: Boolean = true,
    val gazeClickEnabled: Boolean = true,
    val handSensitivity: Float = 1.15f,
    val passthroughEnabled: Boolean = false,
    val hapticsEnabled: Boolean = true,
    val kopaSoundEnabled: Boolean = true,
    val spatialAudioEnabled: Boolean = true,
    val spatialReverbMix: Float = 0.62f,
    val spatialRoomPreset: SpatialRoomPreset = SpatialRoomPreset.IMAX,
    val cinemaEnvPreset: CinemaEnvPreset = CinemaEnvPreset.IMAX_THEATER,
    val cinemaAmbientTone: AmbientLightTone = AmbientLightTone.CYAN,
    val cinemaAmbientIntensity: Float = 0.65f,
    val environment: VrEnvironment = VrEnvironment.AURORA,
    val autoEnvByTime: Boolean = false,
    val defaultKeyboardBangla: Boolean = false,
    val kopaBestScore: Int = 0,
    val kopaMaxLevel: Int = 1,
    val xpPoints: Int = 0,
    val streakDays: Int = 1,
    val lastActiveDay: String = "",
    val dailyMissionsDay: String = "",
    val dailyGamesPlayed: Int = 0,
    val dailyDrawStrokes: Int = 0,
    val dailyToolsUsed: Int = 0,
    val totalGamesPlayed: Int = 0,
    val favoriteGameIdsCsv: String = "kopa,rhythm,fruit,slowtime,fallingblocks,archery",
    val gameBestScoresCsv: String = "",
    val achievementsCsv: String = "",
)

@Immutable
data class HeadPose(
    val yawDeg: Float = 0f,
    val pitchDeg: Float = 0f,
    val rollDeg: Float = 0f,
    val usingGyro: Boolean = false,
)

@Immutable
data class HandCursorState(
    val normX: Float = 0.5f,
    val normY: Float = 0.5f,
    val velocity: Float = 0f,
    val isDetected: Boolean = false,
    val isPinching: Boolean = false,
    val dwellProgress: Float = 0f,
    val confidence: Float = 0f,
    val sourceLabel: String = "IDLE",
)

@Immutable
data class SpatialWindowState(
    val id: String,
    val appId: VrAppId,
    val offsetX: Float,
    val offsetY: Float,
    val widthDp: Float,
    val heightDp: Float,
    val zIndex: Int,
)
