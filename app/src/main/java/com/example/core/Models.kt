package com.example.core

import androidx.compose.runtime.Immutable

enum class VrDestination {
    LAUNCHER,
    SETUP_WIZARD,
    APP_LIBRARY,
    PLACES,
    IMMERSIVE_PLACE,
    FLOATING_ROOM,
    CINEMA,
    MEDIA_PLAYER,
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
    CLOCK,
    CAMERA_APP,
    FILE_MANAGER,
    DOWNLOADS,
    NOTIFICATIONS,
    RECORDING_DASHBOARD,
    CALIBRATION_CENTER,
    DEVICE_INFO,
    COMPANION_CONTROLLER,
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
    MEDIA_PLAYER,
    FILE_MANAGER,
    CLOCK,
    CAMERA,
    GALLERY,
}

enum class VrEnvironment(val key: String) {
    // Original 7 keys preserved 100% for backward DataStore compatibility
    AURORA("aurora"),
    CINEMA("cinema"),
    RIVER("river"),
    OBSIDIAN("obsidian"),
    NIGHT_STREET("night_street"),
    FUTURE_PLAZA("future_plaza"),
    SUNSET_PENTHOUSE("sunset_penthouse"),
    // Expanded 20 Places Library environments
    TROPICAL_BEACH("tropical_beach"),
    SUNSET_BEACH("sunset_beach"),
    MOUNTAIN_VALLEY("mountain_valley"),
    SNOWY_FOREST("snowy_forest"),
    RAINY_ROOM("rainy_room"),
    SPACE_STATION("space_station"),
    UNDERWATER_WORLD("underwater_world"),
    JAPANESE_GARDEN("japanese_garden"),
    LUXURY_APARTMENT("luxury_apartment"),
    ROOFTOP_POOL("rooftop_pool"),
    FUTURISTIC_CITY("futuristic_city"),
    NIGHT_SKY("night_sky"),
    LAKESIDE_CABIN("lakeside_cabin"),
    DESERT_OASIS("desert_oasis"),
    TROPICAL_ISLAND("tropical_island"),
    WATERFALL("waterfall"),
    CYBERPUNK_CITY("cyberpunk_city"),
    FIREPLACE_LOUNGE("fireplace_lounge"),
}

enum class PlaceCategory(val labelEn: String, val labelBn: String) {
    ALL("All", "সব"),
    FAVORITES("Favorites", "পছন্দ"),
    NATURE("Nature", "প্রকৃতি"),
    COZY("Cozy", "আরামদায়ক"),
    COSMIC("Space", "মহাকাশ"),
    URBAN("City & Tech", "শহর ও টেক"),
    CINEMA("Theater", "থিয়েটার"),
}

enum class GraphicsQuality(val key: String, val labelEn: String, val labelBn: String, val particleScale: Float) {
    LOW("low", "Low", "লো", 0.35f),
    MEDIUM("medium", "Medium", "মিডিয়াম", 0.65f),
    HIGH("high", "High", "হাই", 1.0f),
    ULTRA("ultra", "Ultra", "আল্ট্রা", 1.4f),
}

enum class PlaceLightingMode(val key: String, val labelEn: String, val labelBn: String) {
    AUTO("auto", "Auto", "অটো"),
    DAY("day", "Day", "দিন"),
    SUNSET("sunset", "Sunset", "সূর্যাস্ত"),
    NIGHT("night", "Night", "রাত"),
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

enum class CinemaTheaterPreset(val key: String, val labelEn: String, val labelBn: String) {
    FUTURISTIC_CURVED("futuristic_curved", "Sci-Fi Curved", "সাই-ফাই কার্ভড"),
    LUXURY_PRIVATE("luxury_private", "Luxury Private", "লাক্সারি প্রাইভেট"),
    CLASSIC_RED_HALL("classic_red", "Classic Red Hall", "ক্লাসিক রেড হল"),
    AURORA_LAKE("aurora_lake", "Aurora Lake", "অরোরা লেক"),
    VOID_OLED("void_oled", "OLED Void", "OLED ভয়েড"),
}

enum class CinemaProjectionMode(val key: String, val labelEn: String, val labelBn: String) {
    FLAT_2D("2d", "2D Flat", "2D ফ্ল্যাট"),
    CURVED_2D("curved", "Curved 2D", "কার্ভড 2D"),
    SBS_3D("sbs_3d", "3D SBS", "3D SBS"),
    OU_3D("ou_3d", "3D OU", "3D OU"),
    VR_180("vr_180", "180° VR", "180° VR"),
    VR_360("vr_360", "360° VR", "360° VR"),
}

enum class AmbientLightTone(val key: String, val colorHex: Long) {
    CYAN("cyan", 0xFF22E5FF),
    AMBER("amber", 0xFFFFBC52),
    VIOLET("violet", 0xFF9172FF),
    EMERALD("emerald", 0xFF34F5A4),
    CORAL("coral", 0xFFFF6178),
}

enum class RecordingMode(val key: String, val labelEn: String, val labelBn: String, val descEn: String, val descBn: String) {
    FULL_WORKSPACE("full", "Full Workspace", "ফুল ওয়ার্কস্পেস", "Captures the complete VR view as displayed", "স্ক্রিনে যা দেখাচ্ছে তার সম্পূর্ণ রেকর্ডিং"),
    SBS_STEREO("sbs", "SBS Stereo", "SBS স্টেরিও", "Side-by-side dual lens headset recording", "দুই চোখের SBS হেডসেট রেকর্ডিং"),
    SINGLE_EYE("single_eye", "Single Eye", "এক চোখ", "Cleanly crops the left eye viewport without stretch", "বিকৃতি ছাড়াই বাম চোখের পরিষ্কার ভিডিও"),
    NORMAL_LANDSCAPE("landscape", "Landscape 16:9", "ল্যান্ডস্কেপ 16:9", "Standard widescreen video for YouTube", "ইউটিউবের জন্য স্বাভাবিক ওয়াইডস্ক্রিন ভিডিও"),
    UPRIGHT_9_16("upright_9_16", "Social 9:16", "রিলস 9:16", "Upright portrait crop for Reels/TikTok/Shorts", "রিলস/শর্টসের জন্য খাড়া পোর্ট্রেট ভিডিও"),
}

enum class TrackingCapability(val key: String, val labelEn: String, val labelBn: String) {
    SIX_DOF_ARCORE("6dof_arcore", "6DoF (ARCore)", "6DoF (ARCore)"),
    THREE_DOF_GYRO("3dof_gyro", "3DoF (Gyro)", "3DoF (জাইরো)"),
    THREE_DOF_VISUAL_ACCEL("3dof_visual", "3DoF (Camera+Accel)", "3DoF (ক্যামেরা+অ্যাক্সেল)"),
    THREE_DOF_ACCEL_MAG("3dof_accel_mag", "3DoF (Accel+Mag)", "3DoF (অ্যাক্সেল+ম্যাগ)"),
}

enum class ArcadeDifficulty(val key: String, val labelEn: String, val labelBn: String, val multiplier: Float) {
    EASY("easy", "Easy", "সহজ", 0.75f),
    NORMAL("normal", "Normal", "নরমাল", 1.0f),
    HARD("hard", "Hard", "কঠিন", 1.35f),
}

enum class UiThemePreset(val key: String, val labelEn: String, val labelBn: String, val accentHex: Long, val secondaryHex: Long) {
    HORIZON_OBSIDIAN("horizon", "Horizon Obsidian", "হরাইজন অবসিডিয়ান", 0xFF22E5FF, 0xFF9172FF),
    MIDNIGHT_VIOLET("violet", "Midnight Violet", "মিডনাইট ভায়োলেট", 0xFFB088FF, 0xFFFF59C7),
    EMERALD_GLASS("emerald", "Emerald Glass", "এমেরাল্ড গ্লাস", 0xFF34F5A4, 0xFF22E5FF),
    SOLAR_AMBER("amber", "Solar Amber", "সোলার অ্যাম্বার", 0xFFFFBC52, 0xFFFF6178),
}

enum class AmbientSoundProfile(val key: String) {
    OCEAN_WAVES("ocean"),
    SNOW_WIND("snow_wind"),
    RAIN_THUNDER("rain_thunder"),
    FIREPLACE_CRACKLE("fireplace"),
    SPACE_DRONE("space"),
    UNDERWATER("underwater"),
    FOREST_BIRDS("forest"),
    WATERFALL("waterfall"),
    CITY_HUM("city"),
    CYBER_RAIN("cyber_rain"),
    THEATER_AMBIENCE("theater"),
    DESERT_WIND("desert"),
    NIGHT_CRICKETS("crickets"),
}

@Immutable
data class VrSettings(
    val brandName: String = "JIM VR",
    val language: AppLanguage = AppLanguage.EN,
    val setupCompleted: Boolean = false,
    val fpsLock60: Boolean = true,
    val targetFps: Int = 60,
    val graphicsQuality: GraphicsQuality = GraphicsQuality.HIGH,
    val adaptiveQuality: Boolean = true,
    val sbsVrMode: Boolean = false,
    val autoLandscapeInSbs: Boolean = true,
    val selectedViewerId: String = "vrbox-1",
    val ipdMm: Float = 63f,
    val fovScale: Float = 1.0f,
    val lensVignette: Float = 0.35f,
    val barrelDistortion: Float = 0.22f,
    val chromaticCorrection: Float = 0.018f,
    val screenSeparationDp: Float = 3f,
    val eyeAlignOffsetX: Float = 0f,
    val eyeAlignOffsetY: Float = 0f,
    val noGyroMode: Boolean = false,
    val headSensitivity: Float = 1.0f,
    val driftCorrectionEnabled: Boolean = true,
    val motionStabilization: Boolean = true,
    val arCore6DofEnabled: Boolean = false,
    val handTrackingEnabled: Boolean = true,
    val gazeClickEnabled: Boolean = true,
    val gazeHoverFeedback: Boolean = true,
    val dwellDurationMs: Int = 950,
    val handSensitivity: Float = 1.15f,
    val useFrontCameraHands: Boolean = false,
    val palmMenuEnabled: Boolean = true,
    val passthroughEnabled: Boolean = false,
    val hapticsEnabled: Boolean = true,
    val kopaSoundEnabled: Boolean = true,
    val masterVolume: Float = 0.9f,
    val ambientVolume: Float = 0.45f,
    val spatialAudioEnabled: Boolean = true,
    val spatialReverbMix: Float = 0.62f,
    val spatialRoomPreset: SpatialRoomPreset = SpatialRoomPreset.IMAX,
    val cinemaEnvPreset: CinemaEnvPreset = CinemaEnvPreset.IMAX_THEATER,
    val cinemaTheaterPreset: CinemaTheaterPreset = CinemaTheaterPreset.FUTURISTIC_CURVED,
    val cinemaAmbientTone: AmbientLightTone = AmbientLightTone.CYAN,
    val cinemaAmbientIntensity: Float = 0.65f,
    val environment: VrEnvironment = VrEnvironment.AURORA,
    val placeLightingMode: PlaceLightingMode = PlaceLightingMode.AUTO,
    val placeBrightness: Float = 0.85f,
    val autoEnvByTime: Boolean = false,
    val autoSwitchIntervalMin: Int = 0,
    val favoritePlacesCsv: String = "tropical_beach,space_station,rainy_room,snowy_forest,aurora",
    val recentAppsCsv: String = "PLACES,CINEMA,VR_ARCADE,FLOATING_ROOM",
    val favoriteAppsCsv: String = "PLACES,CINEMA,VR_ARCADE,FLOATING_ROOM,RECORDING_DASHBOARD,CALIBRATION_CENTER",
    val defaultKeyboardBangla: Boolean = false,
    val uiThemePreset: UiThemePreset = UiThemePreset.HORIZON_OBSIDIAN,
    val menuTransparency: Float = 0.78f,
    val animationIntensity: Float = 1.0f,
    val recMode: RecordingMode = RecordingMode.FULL_WORKSPACE,
    val recResolutionHeight: Int = 720,
    val recFps: Int = 30,
    val recBitrateMbps: Int = 8,
    val recInternalAudio: Boolean = true,
    val recMicAudio: Boolean = false,
    val controllerBindingsCsv: String = "SELECT:96,BACK:97,MENU:108,RECENTER:102,SCROLL_UP:19,SCROLL_DOWN:20,TOGGLE_SBS:100,RECORD:99",
    val arcadeDifficulty: ArcadeDifficulty = ArcadeDifficulty.NORMAL,
    val recentGamesCsv: String = "bowling,rhythm,archery,golf,kopa",
    val gameHistoryCsv: String = "",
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
    val favoriteGameIdsCsv: String = "kopa,bowling,rhythm,archery,golf,chess",
    val gameBestScoresCsv: String = "",
    val achievementsCsv: String = "",
)

@Immutable
data class HeadPose(
    val yawDeg: Float = 0f,
    val pitchDeg: Float = 0f,
    val rollDeg: Float = 0f,
    val posX: Float = 0f,
    val posY: Float = 0f,
    val posZ: Float = 0f,
    val usingGyro: Boolean = false,
    val capability: TrackingCapability = TrackingCapability.THREE_DOF_ACCEL_MAG,
    val driftStatus: String = "Stable",
)

@Immutable
data class HandCursorState(
    val normX: Float = 0.5f,
    val normY: Float = 0.5f,
    val velocity: Float = 0f,
    val scrollDeltaY: Float = 0f,
    val isDetected: Boolean = false,
    val isPinching: Boolean = false,
    val pinchStrength: Float = 0f,
    val dwellProgress: Float = 0f,
    val confidence: Float = 0f,
    val palmFacing: Boolean = false,
    val palmMenuProgress: Float = 0f,
    val gestureLabel: String = "",
    val usingMediaPipe: Boolean = false,
    val landmarks: List<Pair<Float, Float>> = emptyList(),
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
    val isMinimized: Boolean = false,
    val isMaximized: Boolean = false,
    val isPinnedWorld: Boolean = false,
    val anchorYaw: Float = 0f,
    val anchorPitch: Float = 0f,
    val depthScale: Float = 1f,
)

@Immutable
data class VrNotificationItem(
    val id: String,
    val titleEn: String,
    val titleBn: String,
    val messageEn: String,
    val messageBn: String,
    val timestampMs: Long = System.currentTimeMillis(),
    val category: String = "system",
    val isRead: Boolean = false,
)

@Immutable
data class RecordingItem(
    val id: Long,
    val uriString: String,
    val displayName: String,
    val sizeBytes: Long,
    val durationMs: Long,
    val width: Int,
    val height: Int,
    val dateAddedSec: Long,
    val mimeType: String = "video/mp4",
)
