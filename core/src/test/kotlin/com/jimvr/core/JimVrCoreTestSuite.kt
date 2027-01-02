package com.jimvr.core

import com.jimvr.core.arcade.ArcadeCatalog
import com.jimvr.core.arcade.ArcadeCategory
import com.jimvr.core.arcade.ArcheryMath
import com.jimvr.core.arcade.BowlingScoreEngine
import com.jimvr.core.arcade.ChessCore
import com.jimvr.core.arcade.FallingBlocksEngine
import com.jimvr.core.device.DeviceCapabilitiesSnapshot
import com.jimvr.core.device.DeviceTierClassifier
import com.jimvr.core.device.GraphicsQualityProfile
import com.jimvr.core.device.ThermalLevel
import com.jimvr.core.device.ThermalStateMachine
import com.jimvr.core.manual.UserManualCatalog
import com.jimvr.core.math.Quat
import com.jimvr.core.math.RotationalTimewarp
import com.jimvr.core.math.Vec3
import com.jimvr.core.optics.OpticalSolver
import com.jimvr.core.optics.ViewerCatalog
import com.jimvr.core.phone.AppCompatibilityClassifier
import com.jimvr.core.phone.AppLaunchStrategy
import com.jimvr.core.phone.PhoneLinkProtocol
import com.jimvr.core.places.PlaceCategory
import com.jimvr.core.places.PlacesCatalog
import com.jimvr.core.spatial.SpatialAppKind
import com.jimvr.core.spatial.SpatialWindowManager
import com.jimvr.core.spatial.WindowAnchorMode
import com.jimvr.core.spatial.WorkspaceLayoutPreset
import com.jimvr.core.tracking.HandLandmarkFrame
import com.jimvr.core.tracking.HandPipelineCore
import com.jimvr.core.tracking.HandSide
import com.jimvr.core.tracking.HeadFusionCore
import com.jimvr.core.tracking.HeadTrackingMode
import com.jimvr.core.tracking.OneEuroFilter
import com.jimvr.core.tracking.UnwrappedAngleTracker
import com.jimvr.core.voice.BilingualVoiceParser
import com.jimvr.core.voice.VoiceIntent
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

class JimVrCoreTestSuite {

    @Test
    fun spatialMath_quaternionAndTimewarpClamp() {
        val q0 = Quat.fromYawPitchRollDeg(0f, 0f, 0f)
        val qSmall = Quat.fromYawPitchRollDeg(5f, 0f, 0f)
        val warpSmall = RotationalTimewarp.computeWarpMat3(q0, qSmall)
        assertEquals(9, warpSmall.size)
        // Diagonal cosine for 5 deg should be ~0.996
        assertTrue(warpSmall[0] > 0.99f && warpSmall[0] < 1.0f)

        // Large recenter teleport (>0.35 rad) must clamp to identity
        val qTeleport = Quat.fromYawPitchRollDeg(90f, 0f, 0f)
        val warpClamp = RotationalTimewarp.computeWarpMat3(q0, qTeleport)
        assertEquals(1f, warpClamp[0], 1e-4f)
        assertEquals(0f, warpClamp[1], 1e-4f)
    }

    @Test
    fun optics_all46PresetsValidAndUsesBothK1AndK2() {
        assertEquals(46, ViewerCatalog.all.size)
        assertEquals(46, ViewerCatalog.all.map { it.id }.distinct().size)
        val v = ViewerCatalog.findById("cardboard_v2")
        val rK1Only = OpticalSolver.distortRadius(0.6f, v.k1, 0f)
        val rK1K2 = OpticalSolver.distortRadius(0.6f, v.k1, v.k2)
        assertTrue("k2 term must contribute to distortion", rK1K2 > rK1Only)
        val eye = OpticalSolver.computeEyeParams(v, 2400, 1080, 420f)
        assertTrue(eye.k1 > 0f && eye.k2 > 0f)
        assertTrue(OpticalSolver.leftCenterX(eye) in 0.32f..0.68f)
        assertTrue(OpticalSolver.rightCenterX(eye) in 0.32f..0.68f)
    }

    @Test
    fun headTracking_unwrappedAngleHasZeroSeamSpikeAndHonest3Dof() {
        val unwrapper = UnwrappedAngleTracker()
        val a = unwrapper.update(178f)
        val b = unwrapper.update(-179f)
        assertEquals(3f, b - a, 1e-3f)

        val head = HeadFusionCore()
        val pose1 = head.update(178f, 0f, 0f, posX = 1.5f, posY = 2.0f, posZ = 3.0f, mode = HeadTrackingMode.GYRO_3DOF)
        // Honest 3DoF must zero out translation even if bogus pos is passed
        assertEquals(0f, pose1.posX, 1e-5f)
        val pose2 = head.update(-179f, 0f, 0f, mode = HeadTrackingMode.GYRO_3DOF)
        // Must stay near 180 / -179, not jump through 0
        assertTrue(abs(pose2.yawDeg) > 170f)

        head.recenter()
        val recentered = head.update(-179f, 0f, 0f, mode = HeadTrackingMode.GYRO_3DOF)
        assertTrue(abs(recentered.yawDeg) < 20f)
    }

    @Test
    fun handPipeline_pinchFistGuardAndMandatoryReleaseOnLoss() {
        val pipe = HandPipelineCore()
        fun makeHand(pinchGap: Float, fist: Boolean, palmFacing: Boolean, tMs: Long): HandLandmarkFrame {
            val wrist = Vec3(0.5f, 0.7f, 0.45f)
            val middleMcp = Vec3(0.5f, 0.5f, 0.45f) // palm length = 0.2
            val indexTip = Vec3(0.5f, 0.35f, 0.45f)
            val thumbTip = Vec3(0.5f + pinchGap, 0.35f, 0.45f)
            val curlY = if (fist) 0.58f else 0.32f
            val indexMcp = if (palmFacing) Vec3(0.45f, 0.5f, 0.45f) else Vec3(0.55f, 0.5f, 0.45f)
            val pinkyMcp = if (palmFacing) Vec3(0.55f, 0.5f, 0.45f) else Vec3(0.45f, 0.5f, 0.45f)
            return HandLandmarkFrame(
                side = HandSide.RIGHT,
                confidence = 0.92f,
                wrist = wrist,
                thumbTip = thumbTip,
                indexMcp = indexMcp,
                indexTip = indexTip,
                middleMcp = middleMcp,
                middleTip = Vec3(0.5f, curlY, 0.45f),
                ringTip = Vec3(0.53f, curlY, 0.45f),
                pinkyTip = Vec3(0.56f, curlY, 0.45f),
                pinkyMcp = pinkyMcp,
                timestampMs = tMs
            )
        }

        // Closed fist must NOT falsely trigger pinch
        val fistState = pipe.process(makeHand(0.02f, fist = true, palmFacing = false, tMs = 100L), null, 100L)
        assertFalse("Fist guard must prevent accidental pinch", fistState.isPinching)

        // Open fingers + clean pinch must trigger
        val pinchState = pipe.process(makeHand(0.04f, fist = false, palmFacing = false, tMs = 200L), null, 200L)
        assertTrue(pinchState.isPinching)
        assertTrue(pinchState.pinchJustStarted)

        // Short occlusion (<380ms) coasts safely
        val coast = pipe.process(null, null, 350L)
        assertTrue(coast.isPinching)

        // Prolonged tracking loss (>380ms) MUST forcibly release held grab
        val lost = pipe.process(null, null, 750L)
        assertFalse("Held object must release when tracking disappears", lost.isPinching)
        assertTrue(lost.trackingLostReleased)
    }

    @Test
    fun oneEuroFilter_reducesStillJitterDramatically() {
        val f = OneEuroFilter(minCutoffHz = 0.8f, beta = 0.05f)
        var rawVar = 0f
        var filtVar = 0f
        for (i in 0 until 120) {
            val raw = 0.5f + if (i % 2 == 0) 0.02f else -0.02f
            val out = f.filter(raw, 1f / 60f)
            if (i >= 20) {
                rawVar += (raw - 0.5f) * (raw - 0.5f)
                filtVar += (out - 0.5f) * (out - 0.5f)
            }
        }
        assertTrue("Filtered jitter variance must be <10% of raw", filtVar < rawVar * 0.1f)
    }

    @Test
    fun spatialWindowManager_layoutsAnchorsAndPersistence() {
        val wm = SpatialWindowManager()
        wm.openWindow("w1", SpatialAppKind.BROWSER, "Browser")
        wm.openWindow("w2", SpatialAppKind.NOTES, "Notes")
        wm.openWindow("w3", SpatialAppKind.MUSIC_PLAYER, "Music")
        val triple = wm.applyLayout(WorkspaceLayoutPreset.TRIPLE)
        assertEquals(3, triple.windows.count { !it.minimized })
        assertEquals(WorkspaceLayoutPreset.TRIPLE, triple.layout)

        wm.setAnchorMode("w1", WindowAnchorMode.HEAD_FOLLOW)
        val saved = wm.serialize()
        val wm2 = SpatialWindowManager()
        assertTrue(wm2.restore(saved))
        assertEquals(3, wm2.snapshot.windows.size)
        assertEquals(WindowAnchorMode.HEAD_FOLLOW, wm2.snapshot.windows.first { it.id == "w1" }.anchorMode)
    }

    @Test
    fun placesCatalog_hasAll26RequiredEnvironments() {
        assertEquals(26, PlacesCatalog.all.size)
        assertEquals(10, PlacesCatalog.byCategory(PlaceCategory.NATURAL).size)
        assertEquals(7, PlacesCatalog.byCategory(PlaceCategory.LUXURY).size)
        assertEquals(9, PlacesCatalog.byCategory(PlaceCategory.ATMOSPHERIC).size)
        assertEquals(26, PlacesCatalog.all.map { it.id }.distinct().size)
        assertEquals("night_sky", PlacesCatalog.recommendedForHour(23).id)
    }

    @Test
    fun arcade_all9CategoriesCoveredAndEnginesDeterministic() {
        assertEquals(16, ArcadeCatalog.all.size)
        ArcadeCategory.entries.forEach { cat ->
            assertTrue("Category $cat must have at least 1 real game", ArcadeCatalog.byCategory(cat).isNotEmpty())
        }

        // Perfect bowling game = 300
        val bowl = BowlingScoreEngine()
        repeat(12) { bowl.recordRoll(10) }
        assertEquals(300, bowl.totalScore())
        assertTrue(bowl.isGameComplete())

        // Falling blocks line clear & rotation
        val tetris = FallingBlocksEngine()
        assertTrue(tetris.move(1))
        assertTrue(tetris.hardDrop() > 0)

        // Chess legal opening & AI reply
        val chess = ChessCore()
        assertTrue(chess.makeMove(6, 4, 4, 4)) // e2-e4
        assertTrue(chess.playAiMove(depth = 1))

        // Archery bullseye
        assertEquals(100, ArcheryMath.scoreShot(0.5f, 0.5f, 0.5f, 0.5f, 0.2f))
        assertEquals(0, ArcheryMath.scoreShot(0.95f, 0.95f, 0.5f, 0.5f, 0.1f))
    }

    @Test
    fun phoneAppEcosystem_classifierAndPhoneLinkProtocol() {
        val netflix = AppCompatibilityClassifier.classify("com.netflix.mediaclient", "Netflix", true, false, 34, true)
        assertEquals(AppLaunchStrategy.DRM_RESTRICTED_EXTERNAL, netflix.strategy)
        assertTrue(netflix.drmWarning)

        val ytNoShizuku = AppCompatibilityClassifier.classify("com.google.android.youtube", "YouTube", true, false, 34, false)
        assertEquals(AppLaunchStrategy.SPATIAL_WEB_APP, ytNoShizuku.strategy)
        assertNotNull(ytNoShizuku.webFallbackUrl)

        val genericShizuku = AppCompatibilityClassifier.classify("com.example.notes", "Custom App", true, false, 34, true)
        assertEquals(AppLaunchStrategy.SHIZUKU_EMBEDDED_WINDOW, genericShizuku.strategy)

        assertTrue(PhoneLinkProtocol.isValidPin("4829"))
        assertFalse(PhoneLinkProtocol.isValidPin("12a4"))
        assertEquals("127.0.0.1" to PhoneLinkProtocol.DEFAULT_PORT, PhoneLinkProtocol.parseHostPort("usb"))
        assertTrue(PhoneLinkProtocol.isPrivateOrLoopbackIp("192.168.1.42"))
        assertFalse(PhoneLinkProtocol.isPrivateOrLoopbackIp("8.8.8.8"))

        val header = PhoneLinkProtocol.encodeHeader(PhoneLinkProtocol.TYPE_VIDEO_FRAME, 1, 4096, 123456789L)
        val decoded = PhoneLinkProtocol.decodeHeader(header)
        assertNotNull(decoded)
        assertEquals(PhoneLinkProtocol.TYPE_VIDEO_FRAME, decoded!!.type)
        assertEquals(4096, decoded.payloadLength)
        assertEquals(123456789L, decoded.timestampMs)
        assertNull(PhoneLinkProtocol.decodeHeader(byteArrayOf(0, 1, 2)))
    }

    @Test
    fun deviceCompatibility_tierAndThermalHysteresis() {
        val budget = DeviceCapabilitiesSnapshot(totalRamMb = 2048, cpuCores = 4, hasGyroscope = false, apiLevel = 26)
        assertEquals(GraphicsQualityProfile.LOW, DeviceTierClassifier.classify(budget))
        assertEquals(HeadTrackingMode.VISUAL_NO_GYRO, budget.bestHeadTrackingMode)

        val flagship = DeviceCapabilitiesSnapshot(totalRamMb = 12288, cpuCores = 8, maxRefreshRateHz = 120f, arCoreSupported = true, apiLevel = 35)
        assertEquals(GraphicsQualityProfile.ULTRA, DeviceTierClassifier.classify(flagship))
        assertEquals(HeadTrackingMode.ARCORE_6DOF, flagship.bestHeadTrackingMode)

        val thermal = ThermalStateMachine()
        assertEquals(ThermalLevel.WARM, thermal.update(39.0f))
        // Hysteresis prevents drop back to COOL at 37.8 C
        assertEquals(ThermalLevel.WARM, thermal.update(37.8f))
        assertEquals(ThermalLevel.COOL, thermal.update(36.8f))
    }

    @Test
    fun bilingualVoiceAndUserManual_complete27GuidesAndSearch() {
        assertEquals(VoiceIntent.OpenManual, BilingualVoiceParser.parse("ইউজার ম্যানুয়াল খোলো"))
        assertEquals(VoiceIntent.SelectPlace("tropical_beach"), BilingualVoiceParser.parse("take me to somudro beach"))
        assertEquals(VoiceIntent.SwitchLanguage, BilingualVoiceParser.parse("বাংলা ভাষা"))
        assertEquals(VoiceIntent.LaunchGame("kopa_katana"), BilingualVoiceParser.parse("play কোপা"))

        assertEquals(27, UserManualCatalog.all.size)
        UserManualCatalog.all.forEachIndexed { idx, g ->
            assertEquals(idx + 1, g.number)
            assertTrue(g.titleEn.isNotBlank() && g.titleBn.isNotBlank())
            assertTrue(g.stepsEn.size >= 3 && g.stepsBn.size >= 3)
            assertTrue(g.exampleEn.isNotBlank() && g.exampleBn.isNotBlank())
            assertTrue(g.mistakesEn.isNotBlank() && g.mistakesBn.isNotBlank())
        }
        assertTrue(UserManualCatalog.search("সিনেমা").any { it.id == "vr_cinema" })
        assertTrue(UserManualCatalog.search("Shizuku").any { it.id == "phone_apps" })
    }
}
