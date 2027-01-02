package com.jimvr.xr.data

import android.content.ContentUris
import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.jimvr.core.device.GraphicsQualityProfile
import com.jimvr.core.optics.ViewerCatalog
import com.jimvr.core.places.EnvLightingMode
import com.jimvr.core.places.PlacesCatalog
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import java.util.Locale

private val Context.jimVrDataStore by preferencesDataStore(name = "jimvr_v2_prefs")

enum class AppLang(val code: String) {
    EN("en"),
    BN("bn");

    companion object {
        fun fromCode(code: String?): AppLang = if (code == "bn") BN else EN
        fun defaultForDevice(): AppLang =
            if (Locale.getDefault().language.equals("bn", ignoreCase = true)) BN else EN
    }
}

enum class CinemaTheaterStyle { LUXURY_HALL, CURVED_GIANT, PRIVATE_DARK }
enum class CinemaProjectionMode { FLAT_2D, CURVED_2D, SBS_3D, OU_3D, VR_180, VR_360 }
enum class AudioRoomPreset { IMAX_HALL, CONCERT_HALL, STUDIO, OPEN_AIR }
enum class RecordOutputMode { SBS_STEREO, SINGLE_EYE, LANDSCAPE_16_9, UPRIGHT_9_16 }

data class JimVrSettings(
    val language: AppLang = AppLang.defaultForDevice(),
    val onboardingCompleted: Boolean = false,
    val sbsStereoEnabled: Boolean = true,
    val passthroughEnabled: Boolean = false,
    val handTrackingEnabled: Boolean = true,
    val gazeDwellEnabled: Boolean = true,
    val palmMenuEnabled: Boolean = true,
    val pauseHandOnController: Boolean = true,
    val arCore6DofEnabled: Boolean = false,
    val reducedMotion: Boolean = false,
    val prefer90Fps: Boolean = false,
    val graphicsProfile: GraphicsQualityProfile = GraphicsQualityProfile.MEDIUM,
    val autoGraphicsProfile: Boolean = true,
    val viewerId: String = ViewerCatalog.defaultProfile.id,
    val ipdMm: Float = 64f,
    val fovScale: Float = 1.0f,
    val barrelScale: Float = 1.0f,
    val chromaticCorrection: Float = 0.006f,
    val handSensitivity: Float = 1.0f,
    val activePlaceId: String = PlacesCatalog.defaultPlace.id,
    val defaultHomePlaceId: String = PlacesCatalog.defaultPlace.id,
    val envLightingMode: EnvLightingMode = EnvLightingMode.DAY,
    val envImmersion: Float = 1.0f,
    val masterSoundEnabled: Boolean = true,
    val masterVolume: Float = 0.85f,
    val ambienceVolume: Float = 0.55f,
    val sfxVolume: Float = 0.80f,
    val spatialReverbEnabled: Boolean = true,
    val audioRoomPreset: AudioRoomPreset = AudioRoomPreset.IMAX_HALL,
    val cinemaStyle: CinemaTheaterStyle = CinemaTheaterStyle.LUXURY_HALL,
    val cinemaProjection: CinemaProjectionMode = CinemaProjectionMode.CURVED_2D,
    val cinemaScreenSize: Float = 1.0f,
    val cinemaDistance: Float = 3.0f,
    val cinemaCurvature: Float = 0.35f,
    val cinemaDimming: Float = 0.82f,
    val recordMode: RecordOutputMode = RecordOutputMode.UPRIGHT_9_16,
    val recordResolutionHeight: Int = 1080,
    val recordFps: Int = 30,
    val recordBitrateMbps: Int = 10,
    val recordMicAudio: Boolean = true,
    val shizukuOptInEnabled: Boolean = false,
    val savedWorkspaceJson: String = "",
    val favoritePlacesCsv: String = "aurora_borealis,tropical_beach,rainy_night_room",
    val favoriteGamesCsv: String = "kopa_katana,rhythm_prism,spatial_chess",
    val recentAppsCsv: String = "browser,cinema,places,arcade",
    val xpTotal: Int = 0
) {
    val level: Int get() = (xpTotal / 250) + 1
    val favoritePlaceIds: Set<String> get() = favoritePlacesCsv.split(",").filter { it.isNotBlank() }.toSet()
    val favoriteGameIds: Set<String> get() = favoriteGamesCsv.split(",").filter { it.isNotBlank() }.toSet()
    val recentAppIds: List<String> get() = recentAppsCsv.split(",").filter { it.isNotBlank() }
}

class JimVrSettingsStore(private val context: Context) {
    private object K {
        val LANG = stringPreferencesKey("lang")
        val ONBOARD = booleanPreferencesKey("onboarding_done")
        val SBS = booleanPreferencesKey("sbs_stereo")
        val PASSTHROUGH = booleanPreferencesKey("passthrough")
        val HAND = booleanPreferencesKey("hand_tracking")
        val GAZE = booleanPreferencesKey("gaze_dwell")
        val PALM = booleanPreferencesKey("palm_menu")
        val PAUSE_HAND_CTRL = booleanPreferencesKey("pause_hand_ctrl")
        val ARCORE = booleanPreferencesKey("arcore_6dof")
        val REDUCED_MOTION = booleanPreferencesKey("reduced_motion")
        val PREFER_90 = booleanPreferencesKey("prefer_90fps")
        val QUALITY = stringPreferencesKey("graphics_profile")
        val AUTO_QUALITY = booleanPreferencesKey("auto_quality")
        val VIEWER = stringPreferencesKey("viewer_id")
        val IPD = floatPreferencesKey("ipd_mm")
        val FOV = floatPreferencesKey("fov_scale")
        val BARREL = floatPreferencesKey("barrel_scale")
        val CHROMA = floatPreferencesKey("chroma_corr")
        val HAND_SENS = floatPreferencesKey("hand_sens")
        val PLACE = stringPreferencesKey("active_place")
        val HOME_PLACE = stringPreferencesKey("home_place")
        val LIGHTING = stringPreferencesKey("env_lighting")
        val IMMERSION = floatPreferencesKey("env_immersion")
        val MASTER_SOUND = booleanPreferencesKey("master_sound")
        val MASTER_VOL = floatPreferencesKey("master_vol")
        val AMB_VOL = floatPreferencesKey("amb_vol")
        val SFX_VOL = floatPreferencesKey("sfx_vol")
        val REVERB = booleanPreferencesKey("spatial_reverb")
        val ROOM_PRESET = stringPreferencesKey("audio_room")
        val CIN_STYLE = stringPreferencesKey("cin_style")
        val CIN_PROJ = stringPreferencesKey("cin_proj")
        val CIN_SIZE = floatPreferencesKey("cin_size")
        val CIN_DIST = floatPreferencesKey("cin_dist")
        val CIN_CURVE = floatPreferencesKey("cin_curve")
        val CIN_DIM = floatPreferencesKey("cin_dim")
        val REC_MODE = stringPreferencesKey("rec_mode")
        val REC_RES = intPreferencesKey("rec_res")
        val REC_FPS = intPreferencesKey("rec_fps")
        val REC_BITRATE = intPreferencesKey("rec_bitrate")
        val REC_MIC = booleanPreferencesKey("rec_mic")
        val SHIZUKU_OPT = booleanPreferencesKey("shizuku_opt")
        val WORKSPACE = stringPreferencesKey("workspace_json")
        val FAV_PLACES = stringPreferencesKey("fav_places")
        val FAV_GAMES = stringPreferencesKey("fav_games")
        val RECENT_APPS = stringPreferencesKey("recent_apps")
        val XP = intPreferencesKey("xp_total")
    }

    val settingsFlow: Flow<JimVrSettings> = context.jimVrDataStore.data.map { p ->
        JimVrSettings(
            language = p[K.LANG]?.let { AppLang.fromCode(it) } ?: AppLang.defaultForDevice(),
            onboardingCompleted = p[K.ONBOARD] ?: false,
            sbsStereoEnabled = p[K.SBS] ?: true,
            passthroughEnabled = p[K.PASSTHROUGH] ?: false,
            handTrackingEnabled = p[K.HAND] ?: true,
            gazeDwellEnabled = p[K.GAZE] ?: true,
            palmMenuEnabled = p[K.PALM] ?: true,
            pauseHandOnController = p[K.PAUSE_HAND_CTRL] ?: true,
            arCore6DofEnabled = p[K.ARCORE] ?: false,
            reducedMotion = p[K.REDUCED_MOTION] ?: false,
            prefer90Fps = p[K.PREFER_90] ?: false,
            graphicsProfile = p[K.QUALITY]?.let { runCatching { GraphicsQualityProfile.valueOf(it) }.getOrNull() } ?: GraphicsQualityProfile.MEDIUM,
            autoGraphicsProfile = p[K.AUTO_QUALITY] ?: true,
            viewerId = p[K.VIEWER] ?: ViewerCatalog.defaultProfile.id,
            ipdMm = p[K.IPD] ?: 64f,
            fovScale = p[K.FOV] ?: 1.0f,
            barrelScale = p[K.BARREL] ?: 1.0f,
            chromaticCorrection = p[K.CHROMA] ?: 0.006f,
            handSensitivity = p[K.HAND_SENS] ?: 1.0f,
            activePlaceId = p[K.PLACE] ?: PlacesCatalog.defaultPlace.id,
            defaultHomePlaceId = p[K.HOME_PLACE] ?: PlacesCatalog.defaultPlace.id,
            envLightingMode = p[K.LIGHTING]?.let { runCatching { EnvLightingMode.valueOf(it) }.getOrNull() } ?: EnvLightingMode.DAY,
            envImmersion = p[K.IMMERSION] ?: 1.0f,
            masterSoundEnabled = p[K.MASTER_SOUND] ?: true,
            masterVolume = p[K.MASTER_VOL] ?: 0.85f,
            ambienceVolume = p[K.AMB_VOL] ?: 0.55f,
            sfxVolume = p[K.SFX_VOL] ?: 0.80f,
            spatialReverbEnabled = p[K.REVERB] ?: true,
            audioRoomPreset = p[K.ROOM_PRESET]?.let { runCatching { AudioRoomPreset.valueOf(it) }.getOrNull() } ?: AudioRoomPreset.IMAX_HALL,
            cinemaStyle = p[K.CIN_STYLE]?.let { runCatching { CinemaTheaterStyle.valueOf(it) }.getOrNull() } ?: CinemaTheaterStyle.LUXURY_HALL,
            cinemaProjection = p[K.CIN_PROJ]?.let { runCatching { CinemaProjectionMode.valueOf(it) }.getOrNull() } ?: CinemaProjectionMode.CURVED_2D,
            cinemaScreenSize = p[K.CIN_SIZE] ?: 1.0f,
            cinemaDistance = p[K.CIN_DIST] ?: 3.0f,
            cinemaCurvature = p[K.CIN_CURVE] ?: 0.35f,
            cinemaDimming = p[K.CIN_DIM] ?: 0.82f,
            recordMode = p[K.REC_MODE]?.let { runCatching { RecordOutputMode.valueOf(it) }.getOrNull() } ?: RecordOutputMode.UPRIGHT_9_16,
            recordResolutionHeight = p[K.REC_RES] ?: 1080,
            recordFps = p[K.REC_FPS] ?: 30,
            recordBitrateMbps = p[K.REC_BITRATE] ?: 10,
            recordMicAudio = p[K.REC_MIC] ?: true,
            shizukuOptInEnabled = p[K.SHIZUKU_OPT] ?: false,
            savedWorkspaceJson = p[K.WORKSPACE] ?: "",
            favoritePlacesCsv = p[K.FAV_PLACES] ?: "aurora_borealis,tropical_beach,rainy_night_room",
            favoriteGamesCsv = p[K.FAV_GAMES] ?: "kopa_katana,rhythm_prism,spatial_chess",
            recentAppsCsv = p[K.RECENT_APPS] ?: "browser,cinema,places,arcade",
            xpTotal = p[K.XP] ?: 0
        )
    }

    suspend fun update(transform: (JimVrSettings) -> JimVrSettings) {
        context.jimVrDataStore.edit { prefs ->
            val current = JimVrSettings(
                language = prefs[K.LANG]?.let { AppLang.fromCode(it) } ?: AppLang.defaultForDevice(),
                onboardingCompleted = prefs[K.ONBOARD] ?: false,
                sbsStereoEnabled = prefs[K.SBS] ?: true,
                passthroughEnabled = prefs[K.PASSTHROUGH] ?: false,
                handTrackingEnabled = prefs[K.HAND] ?: true,
                gazeDwellEnabled = prefs[K.GAZE] ?: true,
                palmMenuEnabled = prefs[K.PALM] ?: true,
                pauseHandOnController = prefs[K.PAUSE_HAND_CTRL] ?: true,
                arCore6DofEnabled = prefs[K.ARCORE] ?: false,
                reducedMotion = prefs[K.REDUCED_MOTION] ?: false,
                prefer90Fps = prefs[K.PREFER_90] ?: false,
                graphicsProfile = prefs[K.QUALITY]?.let { runCatching { GraphicsQualityProfile.valueOf(it) }.getOrNull() } ?: GraphicsQualityProfile.MEDIUM,
                autoGraphicsProfile = prefs[K.AUTO_QUALITY] ?: true,
                viewerId = prefs[K.VIEWER] ?: ViewerCatalog.defaultProfile.id,
                ipdMm = prefs[K.IPD] ?: 64f,
                fovScale = prefs[K.FOV] ?: 1.0f,
                barrelScale = prefs[K.BARREL] ?: 1.0f,
                chromaticCorrection = prefs[K.CHROMA] ?: 0.006f,
                handSensitivity = prefs[K.HAND_SENS] ?: 1.0f,
                activePlaceId = prefs[K.PLACE] ?: PlacesCatalog.defaultPlace.id,
                defaultHomePlaceId = prefs[K.HOME_PLACE] ?: PlacesCatalog.defaultPlace.id,
                envLightingMode = prefs[K.LIGHTING]?.let { runCatching { EnvLightingMode.valueOf(it) }.getOrNull() } ?: EnvLightingMode.DAY,
                envImmersion = prefs[K.IMMERSION] ?: 1.0f,
                masterSoundEnabled = prefs[K.MASTER_SOUND] ?: true,
                masterVolume = prefs[K.MASTER_VOL] ?: 0.85f,
                ambienceVolume = prefs[K.AMB_VOL] ?: 0.55f,
                sfxVolume = prefs[K.SFX_VOL] ?: 0.80f,
                spatialReverbEnabled = prefs[K.REVERB] ?: true,
                audioRoomPreset = prefs[K.ROOM_PRESET]?.let { runCatching { AudioRoomPreset.valueOf(it) }.getOrNull() } ?: AudioRoomPreset.IMAX_HALL,
                cinemaStyle = prefs[K.CIN_STYLE]?.let { runCatching { CinemaTheaterStyle.valueOf(it) }.getOrNull() } ?: CinemaTheaterStyle.LUXURY_HALL,
                cinemaProjection = prefs[K.CIN_PROJ]?.let { runCatching { CinemaProjectionMode.valueOf(it) }.getOrNull() } ?: CinemaProjectionMode.CURVED_2D,
                cinemaScreenSize = prefs[K.CIN_SIZE] ?: 1.0f,
                cinemaDistance = prefs[K.CIN_DIST] ?: 3.0f,
                cinemaCurvature = prefs[K.CIN_CURVE] ?: 0.35f,
                cinemaDimming = prefs[K.CIN_DIM] ?: 0.82f,
                recordMode = prefs[K.REC_MODE]?.let { runCatching { RecordOutputMode.valueOf(it) }.getOrNull() } ?: RecordOutputMode.UPRIGHT_9_16,
                recordResolutionHeight = prefs[K.REC_RES] ?: 1080,
                recordFps = prefs[K.REC_FPS] ?: 30,
                recordBitrateMbps = prefs[K.REC_BITRATE] ?: 10,
                recordMicAudio = prefs[K.REC_MIC] ?: true,
                shizukuOptInEnabled = prefs[K.SHIZUKU_OPT] ?: false,
                savedWorkspaceJson = prefs[K.WORKSPACE] ?: "",
                favoritePlacesCsv = prefs[K.FAV_PLACES] ?: "aurora_borealis,tropical_beach,rainy_night_room",
                favoriteGamesCsv = prefs[K.FAV_GAMES] ?: "kopa_katana,rhythm_prism,spatial_chess",
                recentAppsCsv = prefs[K.RECENT_APPS] ?: "browser,cinema,places,arcade",
                xpTotal = prefs[K.XP] ?: 0
            )
            val next = transform(current)
            prefs[K.LANG] = next.language.code
            prefs[K.ONBOARD] = next.onboardingCompleted
            prefs[K.SBS] = next.sbsStereoEnabled
            prefs[K.PASSTHROUGH] = next.passthroughEnabled
            prefs[K.HAND] = next.handTrackingEnabled
            prefs[K.GAZE] = next.gazeDwellEnabled
            prefs[K.PALM] = next.palmMenuEnabled
            prefs[K.PAUSE_HAND_CTRL] = next.pauseHandOnController
            prefs[K.ARCORE] = next.arCore6DofEnabled
            prefs[K.REDUCED_MOTION] = next.reducedMotion
            prefs[K.PREFER_90] = next.prefer90Fps
            prefs[K.QUALITY] = next.graphicsProfile.name
            prefs[K.AUTO_QUALITY] = next.autoGraphicsProfile
            prefs[K.VIEWER] = next.viewerId
            prefs[K.IPD] = next.ipdMm
            prefs[K.FOV] = next.fovScale
            prefs[K.BARREL] = next.barrelScale
            prefs[K.CHROMA] = next.chromaticCorrection
            prefs[K.HAND_SENS] = next.handSensitivity
            prefs[K.PLACE] = next.activePlaceId
            prefs[K.HOME_PLACE] = next.defaultHomePlaceId
            prefs[K.LIGHTING] = next.envLightingMode.name
            prefs[K.IMMERSION] = next.envImmersion
            prefs[K.MASTER_SOUND] = next.masterSoundEnabled
            prefs[K.MASTER_VOL] = next.masterVolume
            prefs[K.AMB_VOL] = next.ambienceVolume
            prefs[K.SFX_VOL] = next.sfxVolume
            prefs[K.REVERB] = next.spatialReverbEnabled
            prefs[K.ROOM_PRESET] = next.audioRoomPreset.name
            prefs[K.CIN_STYLE] = next.cinemaStyle.name
            prefs[K.CIN_PROJ] = next.cinemaProjection.name
            prefs[K.CIN_SIZE] = next.cinemaScreenSize
            prefs[K.CIN_DIST] = next.cinemaDistance
            prefs[K.CIN_CURVE] = next.cinemaCurvature
            prefs[K.CIN_DIM] = next.cinemaDimming
            prefs[K.REC_MODE] = next.recordMode.name
            prefs[K.REC_RES] = next.recordResolutionHeight
            prefs[K.REC_FPS] = next.recordFps
            prefs[K.REC_BITRATE] = next.recordBitrateMbps
            prefs[K.REC_MIC] = next.recordMicAudio
            prefs[K.SHIZUKU_OPT] = next.shizukuOptInEnabled
            prefs[K.WORKSPACE] = next.savedWorkspaceJson
            prefs[K.FAV_PLACES] = next.favoritePlacesCsv
            prefs[K.FAV_GAMES] = next.favoriteGamesCsv
            prefs[K.RECENT_APPS] = next.recentAppsCsv
            prefs[K.XP] = next.xpTotal
        }
    }

    suspend fun resetToDefaultsKeepingLanguage() {
        update { cur ->
            JimVrSettings(language = cur.language, onboardingCompleted = true)
        }
    }
}

// =====================================================================
//  Clean-Slate SQLite Repository (Notes, Folders, Game Scores/History/Achievements, OCR)
// =====================================================================

data class SpatialNote(val id: Long, val title: String, val body: String, val updatedMs: Long)
data class AppFolder(val id: Long, val name: String, val appIds: List<String>)
data class GameHistoryRecord(val id: Long, val gameId: String, val score: Int, val difficulty: String, val playedAtMs: Long)
data class AchievementRecord(val id: String, val unlockedAtMs: Long)
data class OcrEntry(val id: Long, val sourceText: String, val translatedText: String, val createdMs: Long)

class JimVrLocalDb(context: Context) : SQLiteOpenHelper(context, "jimvr_spatial_v2.db", null, 1) {
    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL("CREATE TABLE notes (id INTEGER PRIMARY KEY AUTOINCREMENT, title TEXT NOT NULL, body TEXT NOT NULL, updated_ms INTEGER NOT NULL)")
        db.execSQL("CREATE TABLE app_folders (id INTEGER PRIMARY KEY AUTOINCREMENT, name TEXT NOT NULL, apps_csv TEXT NOT NULL)")
        db.execSQL("CREATE TABLE game_scores (game_id TEXT PRIMARY KEY, best_score INTEGER NOT NULL, plays INTEGER NOT NULL)")
        db.execSQL("CREATE TABLE game_history (id INTEGER PRIMARY KEY AUTOINCREMENT, game_id TEXT NOT NULL, score INTEGER NOT NULL, difficulty TEXT NOT NULL, played_ms INTEGER NOT NULL)")
        db.execSQL("CREATE TABLE achievements (id TEXT PRIMARY KEY, unlocked_ms INTEGER NOT NULL)")
        db.execSQL("CREATE TABLE ocr_history (id INTEGER PRIMARY KEY AUTOINCREMENT, src TEXT NOT NULL, dst TEXT NOT NULL, created_ms INTEGER NOT NULL)")

        // Seed helpful initial folders
        db.execSQL("INSERT INTO app_folders(name, apps_csv) VALUES('Media & Web', 'browser,youtube_web,cinema,music_player')")
        db.execSQL("INSERT INTO app_folders(name, apps_csv) VALUES('Productivity', 'notes,calculator,calendar,file_manager')")
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        // Clean future schema migrations without silent corruption
    }

    fun getNotes(): List<SpatialNote> {
        val out = mutableListOf<SpatialNote>()
        readableDatabase.rawQuery("SELECT id, title, body, updated_ms FROM notes ORDER BY updated_ms DESC", null).use { c ->
            while (c.moveToNext()) out.add(SpatialNote(c.getLong(0), c.getString(1), c.getString(2), c.getLong(3)))
        }
        return out
    }

    fun addNote(title: String, body: String): Long {
        val cv = ContentValues().apply {
            put("title", title.ifBlank { "Spatial Note" })
            put("body", body)
            put("updated_ms", System.currentTimeMillis())
        }
        return writableDatabase.insert("notes", null, cv)
    }

    fun deleteNote(id: Long) {
        writableDatabase.delete("notes", "id=?", arrayOf(id.toString()))
    }

    fun getFolders(): List<AppFolder> {
        val out = mutableListOf<AppFolder>()
        readableDatabase.rawQuery("SELECT id, name, apps_csv FROM app_folders ORDER BY id ASC", null).use { c ->
            while (c.moveToNext()) {
                val ids = c.getString(2).split(",").filter { it.isNotBlank() }
                out.add(AppFolder(c.getLong(0), c.getString(1), ids))
            }
        }
        return out
    }

    fun createFolder(name: String, appIds: List<String>): Long {
        val cv = ContentValues().apply {
            put("name", name.trim().ifBlank { "Folder" })
            put("apps_csv", appIds.joinToString(","))
        }
        return writableDatabase.insert("app_folders", null, cv)
    }

    fun deleteFolder(id: Long) {
        writableDatabase.delete("app_folders", "id=?", arrayOf(id.toString()))
    }

    fun recordGameScore(gameId: String, score: Int, difficulty: String): Boolean {
        val now = System.currentTimeMillis()
        var prevBest = 0
        var prevPlays = 0
        readableDatabase.rawQuery("SELECT best_score, plays FROM game_scores WHERE game_id=?", arrayOf(gameId)).use { c ->
            if (c.moveToFirst()) {
                prevBest = c.getInt(0)
                prevPlays = c.getInt(1)
            }
        }
        val newBest = maxOf(prevBest, score)
        val scoreCv = ContentValues().apply {
            put("game_id", gameId)
            put("best_score", newBest)
            put("plays", prevPlays + 1)
        }
        writableDatabase.insertWithOnConflict("game_scores", null, scoreCv, SQLiteDatabase.CONFLICT_REPLACE)
        val cv = ContentValues().apply {
            put("game_id", gameId)
            put("score", score)
            put("difficulty", difficulty)
            put("played_ms", now)
        }
        writableDatabase.insert("game_history", null, cv)
        return score > prevBest
    }

    fun getBestScores(): Map<String, Int> {
        val map = mutableMapOf<String, Int>()
        readableDatabase.rawQuery("SELECT game_id, best_score FROM game_scores", null).use { c ->
            while (c.moveToNext()) map[c.getString(0)] = c.getInt(1)
        }
        return map
    }

    fun getGameHistory(limit: Int = 25): List<GameHistoryRecord> {
        val out = mutableListOf<GameHistoryRecord>()
        readableDatabase.rawQuery("SELECT id, game_id, score, difficulty, played_ms FROM game_history ORDER BY played_ms DESC LIMIT ?", arrayOf(limit.toString())).use { c ->
            while (c.moveToNext()) out.add(GameHistoryRecord(c.getLong(0), c.getString(1), c.getInt(2), c.getString(3), c.getLong(4)))
        }
        return out
    }

    fun unlockAchievement(id: String) {
        writableDatabase.execSQL("INSERT OR IGNORE INTO achievements(id, unlocked_ms) VALUES(?, ?)", arrayOf<Any>(id, System.currentTimeMillis()))
    }

    fun getUnlockedAchievements(): Set<String> {
        val out = mutableSetOf<String>()
        readableDatabase.rawQuery("SELECT id FROM achievements", null).use { c ->
            while (c.moveToNext()) out.add(c.getString(0))
        }
        return out
    }

    fun addOcrTranslation(src: String, dst: String) {
        val cv = ContentValues().apply {
            put("src", src); put("dst", dst); put("created_ms", System.currentTimeMillis())
        }
        writableDatabase.insert("ocr_history", null, cv)
    }

    fun getOcrHistory(limit: Int = 20): List<OcrEntry> {
        val out = mutableListOf<OcrEntry>()
        readableDatabase.rawQuery("SELECT id, src, dst, created_ms FROM ocr_history ORDER BY created_ms DESC LIMIT ?", arrayOf(limit.toString())).use { c ->
            while (c.moveToNext()) out.add(OcrEntry(c.getLong(0), c.getString(1), c.getString(2), c.getLong(3)))
        }
        return out
    }
}

// =====================================================================
//  MediaStore Saved Recordings Repository (Movies/JIM VR)
// =====================================================================

data class SavedRecording(
    val id: Long,
    val uri: Uri,
    val displayName: String,
    val durationMs: Long,
    val sizeBytes: Long,
    val dateAddedSec: Long
)

class RecordingRepository(private val context: Context) {
    suspend fun listRecordings(): List<SavedRecording> = withContext(Dispatchers.IO) {
        val out = mutableListOf<SavedRecording>()
        val projection = arrayOf(
            MediaStore.Video.Media._ID,
            MediaStore.Video.Media.DISPLAY_NAME,
            MediaStore.Video.Media.DURATION,
            MediaStore.Video.Media.SIZE,
            MediaStore.Video.Media.DATE_ADDED
        )
        val selection = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            "${MediaStore.Video.Media.RELATIVE_PATH} LIKE ? OR ${MediaStore.Video.Media.DISPLAY_NAME} LIKE ?"
        } else {
            "${MediaStore.Video.Media.DISPLAY_NAME} LIKE ?"
        }
        val args = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            arrayOf("%JIM VR%", "JIM_VR_%")
        } else {
            arrayOf("JIM_VR_%")
        }
        runCatching {
            context.contentResolver.query(
                MediaStore.Video.Media.EXTERNAL_CONTENT_URI,
                projection,
                selection,
                args,
                "${MediaStore.Video.Media.DATE_ADDED} DESC"
            )?.use { c ->
                while (c.moveToNext()) {
                    val id = c.getLong(0)
                    val uri = ContentUris.withAppendedId(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, id)
                    out.add(SavedRecording(id, uri, c.getString(1) ?: "JIM_VR.mp4", c.getLong(2), c.getLong(3), c.getLong(4)))
                }
            }
        }
        out
    }

    suspend fun deleteRecording(uri: Uri): Boolean = withContext(Dispatchers.IO) {
        runCatching { context.contentResolver.delete(uri, null, null) > 0 }.getOrDefault(false)
    }
}
