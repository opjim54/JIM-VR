package com.jimvr.xr

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import kotlin.math.abs
import kotlin.math.sqrt

class JimVrSpatialTests {

    @Test
    fun lensGeometry_distortionIsSymmetricMonotonicAndBounded() {
        val lens = LensGeometry(
            screenWidth = 0.145f,
            screenHeight = 0.068f,
            ipd = 0.063f,
            screenToLens = 0.042f,
            strength = 1.0f,
        )
        assertEquals(0f, lens.distort(0f), 1e-6f)
        assertTrue(lens.distort(0.5f) > 0.5f)
        assertTrue(lens.distort(0.8f) > lens.distort(0.5f))
        assertTrue(lens.outer <= LensGeometry.MAX_OUTER)
        assertTrue(lens.inner <= LensGeometry.MAX_TAN)
        assertTrue(lens.vertical <= LensGeometry.MAX_TAN)

        val flat = LensGeometry(0.145f, 0.068f, 0.063f, 0.042f, strength = 0f)
        assertEquals(0.42f, flat.distort(0.42f), 1e-6f)

        val uv = FloatArray(2)
        for (u in listOf(0f, 0.25f, 0.5f, 0.75f, 1f)) {
            for (v in listOf(0f, 0.25f, 0.5f, 0.75f, 1f)) {
                lens.leftEyeUv(u, v, uv)
                assertTrue("u=$u v=$v produced non-finite U", uv[0].isFinite())
                assertTrue("u=$u v=$v produced non-finite V", uv[1].isFinite())
                assertTrue("U out of bounds: ${uv[0]}", uv[0] in -0.01f..1.01f)
                assertTrue("V out of bounds: ${uv[1]}", uv[1] in -0.01f..1.01f)
            }
        }
    }

    @Test
    fun pinchDetector_requiresTwoFramesHysteresisAndToleratesBriefLoss() {
        var downs = 0
        var ups = 0
        var lostCount = 0
        var lastCloseness = -1f
        val detector = PinchDetector(object : PinchDetector.Sink {
            override fun onHand(tips: FloatArray, closeness: Float, depth: Float, palm: Float) {
                lastCloseness = closeness
            }
            override fun onPinchDown() { downs++ }
            override fun onPinchUp() { ups++ }
            override fun onHandLost() { lostCount++ }
        })
        val tips = FloatArray(10)

        // Single closed frame should NOT latch (anti-jitter)
        detector.update(tips, gap = 0.25f, depth = 0.45f)
        assertEquals(0, downs)
        assertEquals(1f, lastCloseness, 1e-4f)

        // Second consecutive closed frame latches pinch down
        detector.update(tips, gap = 0.25f, depth = 0.45f)
        assertEquals(1, downs)
        assertEquals(0, ups)

        // Hysteresis band (0.34..0.48) stays pinched
        detector.update(tips, gap = 0.42f, depth = 0.45f)
        detector.update(tips, gap = 0.44f, depth = 0.45f)
        assertEquals(0, ups)

        // Brief occlusion while pinched (11 frames) does not drop drag
        repeat(11) { detector.lost() }
        assertEquals(0, ups)
        assertEquals(0, lostCount)

        // 12th lost frame releases cleanly
        detector.lost()
        assertEquals(1, ups)
        assertEquals(1, lostCount)

        // Re-pinch and verify 2-frame open release
        detector.update(tips, gap = 0.20f, depth = 0.45f)
        detector.update(tips, gap = 0.20f, depth = 0.45f)
        assertEquals(2, downs)
        detector.update(tips, gap = 0.60f, depth = 0.45f)
        assertEquals(1, ups)
        detector.update(tips, gap = 0.60f, depth = 0.45f)
        assertEquals(2, ups)
    }

    @Test
    fun headTracker_quaternionIntegrationAndMatrixOrthonormality() {
        val identityQ = floatArrayOf(0f, 0f, 0f, 1f)
        val outQ = FloatArray(4)
        val mat = FloatArray(16)

        // Zero angular velocity keeps identity
        HeadTracker.integrate(identityQ, floatArrayOf(0f, 0f, 0f), 0.02f, outQ)
        HeadTracker.quatToMatrix(outQ, mat)
        assertEquals(1f, mat[0], 1e-5f)
        assertEquals(1f, mat[5], 1e-5f)
        assertEquals(1f, mat[10], 1e-5f)
        assertEquals(1f, mat[15], 1e-5f)

        // Non-zero multi-axis rate produces unit quaternion & orthonormal 3x3 rotation matrix
        HeadTracker.integrate(identityQ, floatArrayOf(0.8f, -1.5f, 0.4f), 0.03f, outQ)
        val qLen = sqrt(outQ[0] * outQ[0] + outQ[1] * outQ[1] + outQ[2] * outQ[2] + outQ[3] * outQ[3])
        assertEquals(1f, qLen, 1e-5f)

        HeadTracker.quatToMatrix(outQ, mat)
        // Column lengths = 1
        for (c in 0..2) {
            val len = sqrt(mat[c * 4] * mat[c * 4] + mat[c * 4 + 1] * mat[c * 4 + 1] + mat[c * 4 + 2] * mat[c * 4 + 2])
            assertEquals("Column $c not unit length", 1f, len, 1e-4f)
        }
        // Columns 0 and 1 orthogonal
        val dot01 = mat[0] * mat[4] + mat[1] * mat[5] + mat[2] * mat[6]
        assertTrue("Columns not orthogonal: $dot01", abs(dot01) < 1e-4f)
    }

    @Test
    fun thermalGuard_hysteresisAndStatusEscalation() {
        assertEquals(ThermalGuard.Level.COOL, ThermalGuard.classify(0, 35.0f, ThermalGuard.Level.COOL))
        assertEquals(ThermalGuard.Level.WARM, ThermalGuard.classify(0, 39.6f, ThermalGuard.Level.COOL))
        // Hysteresis keeps WARM at 38.5 C (threshold - 1.5 = 38.0 C)
        assertEquals(ThermalGuard.Level.WARM, ThermalGuard.classify(0, 38.5f, ThermalGuard.Level.WARM))
        assertEquals(ThermalGuard.Level.COOL, ThermalGuard.classify(0, 37.9f, ThermalGuard.Level.WARM))
        assertEquals(ThermalGuard.Level.HOT, ThermalGuard.classify(0, 44.2f, ThermalGuard.Level.WARM))
        assertEquals(ThermalGuard.Level.CRITICAL, ThermalGuard.classify(0, 48.6f, ThermalGuard.Level.HOT))
        // Android thermal status override
        assertEquals(ThermalGuard.Level.CRITICAL, ThermalGuard.classify(4, 30.0f, ThermalGuard.Level.COOL))
        assertEquals(ThermalGuard.Level.HOT, ThermalGuard.classify(3, 30.0f, ThermalGuard.Level.COOL))
        assertEquals(ThermalGuard.Level.WARM, ThermalGuard.classify(2, 30.0f, ThermalGuard.Level.COOL))
    }

    @Test
    fun pcStreamProtocol_addressParsingSizingAndNalScanning() {
        val usb = PcStreamProtocol.parseAddress("usb")
        assertEquals(PcStreamProtocol.USB_HOST to PcStreamProtocol.DEFAULT_PORT, usb)
        assertTrue(PcStreamProtocol.isUsb(usb!!.first))

        assertEquals("192.168.1.42" to PcStreamProtocol.DEFAULT_PORT, PcStreamProtocol.parseAddress("192.168.1.42"))
        assertEquals("192.168.1.42" to 50000, PcStreamProtocol.parseAddress("192.168.1.42:50000"))
        assertEquals("::1" to 9000, PcStreamProtocol.parseAddress("[::1]:9000"))
        assertNull(PcStreamProtocol.parseAddress(""))
        assertNull(PcStreamProtocol.parseAddress("192.168.1.1:99999"))
        assertNull(PcStreamProtocol.parseAddress("[::1"))
        assertNull(PcStreamProtocol.parseAddress("bad host name"))

        assertEquals(1440 to 810, PcStreamProtocol.logicalSize(1920, 1080))
        assertEquals(810 to 1440, PcStreamProtocol.logicalSize(1080, 1920))

        // Annex-B stream containing SPS (type 7) and PPS (type 8)
        val annexB = byteArrayOf(
            0, 0, 0, 1, 0x67, 0x42, 0x00, 0x1E,
            0, 0, 1, 0x68, 0x11, 0x22,
        )
        val sps = PcStreamProtocol.findNal(annexB, 7)
        val pps = PcStreamProtocol.findNal(annexB, 8)
        assertNotNull(sps)
        assertNotNull(pps)
        assertEquals(4, sps!!.length)
        assertEquals(3, pps!!.length)
    }

    @Test
    fun environmentCatalogAndBundledAssetsAreCompleteAndLicenseClean() {
        assertEquals(26, Environment.PLACES.size)
        val ids = Environment.PLACES.map { it.id }
        assertEquals(26, ids.toSet().size)

        for (place in Environment.PLACES) {
            assertTrue("Blank English name for ${place.id}", place.nameEn.isNotBlank())
            assertTrue("Blank Bangla name for ${place.id}", place.nameBn.isNotBlank())
        }

        assertTrue(Environment.isValid(Environment.CAMERA))
        assertTrue(Environment.isValid(Environment.DEFAULT))
        assertTrue(Environment.isValid(Environment.CINEMA_KIND))
        assertTrue(Environment.isValid(Environment.KOPA_KIND))
        assertTrue(Environment.isValid(Environment.SPACE_KIND))
        assertTrue(Environment.isValid(Environment.FLIGHT_KIND))
        assertTrue(Environment.isValid(Environment.ARCHERY_KIND))
        assertFalse(Environment.isValid(Environment.MAX_KIND + 1))

        // Verify all 26 panoramas, 26 thumbnails, MediaPipe model & open-source fonts exist in app/src/main
        val moduleRoot = listOf(File("src/main"), File("app/src/main")).firstOrNull { it.isDirectory }
        assertNotNull("Could not locate app/src/main directory", moduleRoot)
        val assetsDir = File(moduleRoot, "assets")

        for (place in Environment.PLACES) {
            val envFile = File(assetsDir, "environments/${place.id}.webp")
            val prevFile = File(assetsDir, "previews/${place.id}.jpg")
            assertTrue("Missing 360 panorama: ${envFile.path}", envFile.exists() && envFile.length() > 10_000L)
            assertTrue("Missing thumbnail: ${prevFile.path}", prevFile.exists() && prevFile.length() > 2_000L)
        }

        val handModel = File(assetsDir, "hand_landmarker.task")
        assertTrue("Missing hand_landmarker.task", handModel.exists() && handModel.length() > 5_000_000L)

        val fontDir = File(moduleRoot, "res/font")
        assertTrue(File(fontDir, "inter.ttf").exists())
        assertTrue(File(fontDir, "hind_siliguri.ttf").exists())
        assertTrue(File(fontDir, "space_grotesk.ttf").exists())
        val forbidden = fontDir.listFiles()?.filter { it.name.contains("sf_pro", ignoreCase = true) }.orEmpty()
        assertTrue("Proprietary sf_pro font found: $forbidden", forbidden.isEmpty())
    }

    @Test
    fun vrGameModesIncludeAllFourStereo3dGames() {
        val modes = VrGameMode.entries.toSet()
        assertEquals(5, modes.size)
        assertTrue(VrGameMode.NONE in modes)
        assertTrue(VrGameMode.KOPA_KATANA in modes)
        assertTrue(VrGameMode.SPACE_BLASTER in modes)
        assertTrue(VrGameMode.SKY_FLIGHT in modes)
        assertTrue(VrGameMode.NEON_ARCHERY in modes)
    }
}
