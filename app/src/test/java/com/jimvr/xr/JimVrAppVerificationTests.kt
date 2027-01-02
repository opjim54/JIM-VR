package com.jimvr.xr

import androidx.test.core.app.ApplicationProvider
import com.jimvr.core.arcade.ArcadeCatalog
import com.jimvr.core.arcade.ArcadeCategory
import com.jimvr.core.manual.UserManualCatalog
import com.jimvr.core.optics.ViewerCatalog
import com.jimvr.core.places.PlacesCatalog
import com.jimvr.xr.apps.OnubadOcrEngine
import com.jimvr.xr.audio.SpatialAudioMixer
import com.jimvr.xr.data.JimVrLocalDb
import com.jimvr.xr.data.RecordOutputMode
import com.jimvr.xr.recording.RecordingFormatMath
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import javax.xml.parsers.DocumentBuilderFactory

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class JimVrAppVerificationTests {

    private fun resolveAppMainDir(): File {
        val candidates = listOf(
            File("src/main"),
            File("app/src/main")
        )
        return candidates.first { it.exists() }
    }

    private fun parseStringsXml(file: File): Map<String, String> {
        val doc = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(file)
        val nodes = doc.getElementsByTagName("string")
        val map = linkedMapOf<String, String>()
        for (i in 0 until nodes.length) {
            val el = nodes.item(i)
            val name = el.attributes.getNamedItem("name").nodeValue
            map[name] = el.textContent.trim()
        }
        return map
    }

    @Test
    fun enAndBnStringsHave100PercentKeyAndFormatParity() {
        val mainDir = resolveAppMainDir()
        val enFile = File(mainDir, "res/values/strings.xml")
        val bnFile = File(mainDir, "res/values-bn/strings.xml")
        assertTrue("values/strings.xml must exist", enFile.exists())
        assertTrue("values-bn/strings.xml must exist", bnFile.exists())

        val en = parseStringsXml(enFile)
        val bn = parseStringsXml(bnFile)

        assertEquals("Brand name must remain JIM-VR in English", "JIM-VR", en["app_name"])
        assertEquals("Brand name must remain JIM-VR in Bangla", "JIM-VR", bn["app_name"])

        val missingInBn = en.keys - bn.keys
        val extraInBn = bn.keys - en.keys
        assertTrue("Keys missing in Bangla: $missingInBn", missingInBn.isEmpty())
        assertTrue("Extra keys in Bangla: $extraInBn", extraInBn.isEmpty())

        val formatRegex = Regex("%\\d+\\$[dsf]")
        en.forEach { (k, vEn) ->
            val vBn = bn[k] ?: ""
            assertTrue("Empty English string for $k", vEn.isNotEmpty())
            assertTrue("Empty Bangla string for $k", vBn.isNotEmpty())
            val enFmt = formatRegex.findAll(vEn).map { it.value }.toList()
            val bnFmt = formatRegex.findAll(vBn).map { it.value }.toList()
            assertEquals("Format specifiers mismatch for key $k", enFmt, bnFmt)
        }
    }

    @Test
    fun bundledPhotorealisticAssetsAndManifestAreCompleteAndNonEmpty() {
        val assetsDir = File(resolveAppMainDir(), "assets")
        assertTrue("asset_manifest.json must exist", File(assetsDir, "asset_manifest.json").length() > 500)
        assertTrue("hand_landmarker.task must exist", File(assetsDir, "hand_landmarker.task").length() > 1_000_000)

        assertEquals("Expected 26 photorealistic places", 26, PlacesCatalog.all.size)
        for (place in PlacesCatalog.all) {
            val envFile = File(assetsDir, place.panoramaAsset)
            val thumbFile = File(assetsDir, place.thumbnailAsset)
            assertTrue("Missing panorama ${place.panoramaAsset}", envFile.exists() && envFile.length() > 20_000)
            assertTrue("Missing preview ${place.thumbnailAsset}", thumbFile.exists() && thumbFile.length() > 2_000)
        }

        val modelsDir = File(assetsDir, "models")
        listOf("Lantern_01", "rock_moss_set_01", "sofa_02").forEach { model ->
            val dir = File(modelsDir, model)
            assertTrue("Missing CC0 3D photogrammetry model dir $model", dir.isDirectory && (dir.listFiles()?.isNotEmpty() == true))
        }
    }

    @Test
    fun recordingFormatMathHandlesAllFourModesAndPauseDuration() {
        val (w916, h916) = RecordingFormatMath.computeOutputDimensions(RecordOutputMode.UPRIGHT_9_16, 1080, 2400, 1080)
        assertEquals(0, w916 % 2)
        assertEquals(0, h916 % 2)
        assertTrue("9:16 width should be smaller than height", w916 < h916)

        val (w169, h169) = RecordingFormatMath.computeOutputDimensions(RecordOutputMode.LANDSCAPE_16_9, 1080, 2400, 1080)
        assertEquals(1920, w169)
        assertEquals(1080, h169)

        val (wEye, hEye) = RecordingFormatMath.computeOutputDimensions(RecordOutputMode.SINGLE_EYE, 720, 2400, 1080)
        assertEquals(720, wEye)
        assertEquals(720, hEye)

        val (wSbs, hSbs) = RecordingFormatMath.computeOutputDimensions(RecordOutputMode.SBS_STEREO, 1080, 2400, 1080)
        assertTrue(wSbs > hSbs && wSbs % 2 == 0)

        // Pause exclusion math: 10s wall time with 3s prior pause and 2s active pause = 5s active
        val activeMs = RecordingFormatMath.computeActiveDurationMs(
            startElapsedMs = 1000L,
            nowElapsedMs = 11_000L,
            accumulatedPausedMs = 3_000L,
            pauseStartedMs = 9_000L
        )
        assertEquals(5_000L, activeMs)
    }

    @Test
    fun spatialAudioMixerMasterMuteSilencesSfxAndAmbienceCompletely() {
        val ctx = ApplicationProvider.getApplicationContext<android.content.Context>()
        val mixer = SpatialAudioMixer(ctx)
        mixer.masterEnabled = true
        mixer.masterVolume = 0.8f
        mixer.sfxVolume = 0.75f
        mixer.ambienceVolume = 0.5f
        assertTrue(mixer.effectiveSfxGain() > 0.5f)
        assertTrue(mixer.effectiveAmbienceGain() > 0.3f)

        // Master mute MUST zero both SFX and Ambience completely (regression fix for legacy && bug)
        mixer.masterEnabled = false
        assertEquals(0f, mixer.effectiveSfxGain(), 0.0001f)
        assertEquals(0f, mixer.effectiveAmbienceGain(), 0.0001f)

        // Ducking reduces ambience gain safely without killing SFX
        mixer.masterEnabled = true
        mixer.setDucking(true)
        assertTrue(mixer.effectiveAmbienceGain() < 0.1f)
        assertTrue(mixer.effectiveSfxGain() > 0.5f)
        mixer.release()
    }

    @Test
    fun onubadOcrEngineTranslatesCommonEnglishPhrasesOfflineToBangla() {
        val engine = OnubadOcrEngine()
        val translated = engine.translateOfflineEnToBn("Good morning, welcome! Open door.")
        assertTrue("Expected Bengali greeting in '$translated'", translated.contains("শুভ সকাল"))
        assertTrue("Expected Bengali welcome in '$translated'", translated.contains("স্বাগতম"))
        assertTrue("Expected Bengali open door in '$translated'", translated.contains("দরজা খুলুন"))
        assertEquals("", engine.translateOfflineEnToBn("   "))
    }

    @Test
    fun localSqliteDbPersistsNotesFoldersScoresAchievementsAndOcrHistory() {
        val ctx = ApplicationProvider.getApplicationContext<android.content.Context>()
        val db = JimVrLocalDb(ctx)

        // Initial seeded folders exist
        assertTrue(db.getFolders().size >= 2)
        val fId = db.createFolder("My VR", listOf("cinema", "arcade"))
        assertTrue(db.getFolders().any { it.id == fId && it.name == "My VR" })
        db.deleteFolder(fId)
        assertFalse(db.getFolders().any { it.id == fId })

        // Notes CRUD
        val nId = db.addNote("Test Note", "Clean-slate spatial note")
        assertTrue(db.getNotes().any { it.id == nId && it.body.contains("Clean-slate") })
        db.deleteNote(nId)
        assertFalse(db.getNotes().any { it.id == nId })

        // Scores, History & Achievements
        assertTrue(db.recordGameScore("kopa_katana", 420, "NORMAL"))
        assertFalse(db.recordGameScore("kopa_katana", 300, "NORMAL"))
        assertEquals(420, db.getBestScores()["kopa_katana"])
        assertEquals(2, db.getGameHistory().size)
        db.unlockAchievement("first_game")
        assertTrue("first_game" in db.getUnlockedAchievements())

        // OCR History
        db.addOcrTranslation("Thank you", "ধন্যবাদ")
        assertEquals("ধন্যবাদ", db.getOcrHistory().first().translatedText)
        db.close()
    }

    @Test
    fun catalogCompletenessChecksAcrossViewersManualAndArcade() {
        assertEquals(46, ViewerCatalog.all.size)
        assertEquals(27, UserManualCatalog.all.size)
        assertEquals(16, ArcadeCatalog.all.size)
        assertEquals(ArcadeCategory.entries.toSet(), ArcadeCatalog.all.map { it.category }.toSet())

        // Verify every screen context resolves cleanly to a User Manual guide
        listOf("onboarding", "home", "calibration", "windows", "apps", "phone_link", "places", "cinema", "arcade", "recording", "controllers", "device_info", "settings").forEach { ctxKey ->
            val guide = UserManualCatalog.findForContext(ctxKey)
            assertTrue("Guide ${guide.id} missing English steps", guide.stepsEn.isNotEmpty())
            assertTrue("Guide ${guide.id} missing Bangla steps", guide.stepsBn.isNotEmpty())
        }
    }
}
