package com.jimvr.xr

import org.junit.Assert.assertArrayEquals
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
        val lens = LensGeometry(0.145f, 0.068f, 0.063f, 0.042f, strength = 1.0f)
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
                assertTrue(uv[0].isFinite() && uv[1].isFinite())
                assertTrue(uv[0] in -0.01f..1.01f && uv[1] in -0.01f..1.01f)
            }
        }
    }

    @Test
    fun pinchDetector_requiresTwoFramesHysteresisAndToleratesBriefLoss() {
        var downs = 0; var ups = 0; var lostCount = 0
        val detector = PinchDetector(object : PinchDetector.Sink {
            override fun onHand(tips: FloatArray, closeness: Float, depth: Float, palm: Float) = Unit
            override fun onPinchDown() { downs++ }
            override fun onPinchUp() { ups++ }
            override fun onHandLost() { lostCount++ }
        })
        val tips = FloatArray(10)
        detector.update(tips, gap = 0.25f, depth = 0.45f)
        assertEquals(0, downs)
        detector.update(tips, gap = 0.25f, depth = 0.45f)
        assertEquals(1, downs)
        detector.update(tips, gap = 0.43f, depth = 0.45f)
        assertEquals(0, ups)
        repeat(11) { detector.lost() }
        assertEquals(0, ups)
        detector.lost()
        assertEquals(1, ups)
        assertEquals(1, lostCount)
    }

    @Test
    fun headTracker_quaternionIntegrationAndMatrixOrthonormality() {
        val identityQ = floatArrayOf(0f, 0f, 0f, 1f)
        val outQ = FloatArray(4)
        val mat = FloatArray(16)
        HeadTracker.integrate(identityQ, floatArrayOf(0.8f, -1.5f, 0.4f), 0.03f, outQ)
        val qLen = sqrt(outQ[0] * outQ[0] + outQ[1] * outQ[1] + outQ[2] * outQ[2] + outQ[3] * outQ[3])
        assertEquals(1f, qLen, 1e-5f)
        HeadTracker.quatToMatrix(outQ, mat)
        for (c in 0..2) {
            val len = sqrt(mat[c * 4] * mat[c * 4] + mat[c * 4 + 1] * mat[c * 4 + 1] + mat[c * 4 + 2] * mat[c * 4 + 2])
            assertEquals(1f, len, 1e-4f)
        }
        val dot01 = mat[0] * mat[4] + mat[1] * mat[5] + mat[2] * mat[6]
        assertTrue(abs(dot01) < 1e-4f)
    }

    @Test
    fun thermalGuard_hysteresisAndStatusEscalation() {
        assertEquals(ThermalGuard.Level.COOL, ThermalGuard.classify(0, 35.0f, ThermalGuard.Level.COOL))
        assertEquals(ThermalGuard.Level.WARM, ThermalGuard.classify(0, 39.6f, ThermalGuard.Level.COOL))
        assertEquals(ThermalGuard.Level.WARM, ThermalGuard.classify(0, 38.5f, ThermalGuard.Level.WARM))
        assertEquals(ThermalGuard.Level.COOL, ThermalGuard.classify(0, 37.9f, ThermalGuard.Level.WARM))
        assertEquals(ThermalGuard.Level.HOT, ThermalGuard.classify(0, 44.2f, ThermalGuard.Level.WARM))
        assertEquals(ThermalGuard.Level.CRITICAL, ThermalGuard.classify(4, 30.0f, ThermalGuard.Level.COOL))
    }

    @Test
    fun pcStreamProtocol_addressParsingSizingAndNalScanning() {
        val usb = PcStreamProtocol.parseAddress("usb")
        assertEquals(PcStreamProtocol.USB_HOST to PcStreamProtocol.DEFAULT_PORT, usb)
        assertTrue(PcStreamProtocol.isUsb(usb!!.first))
        assertEquals("192.168.1.42" to 50000, PcStreamProtocol.parseAddress("192.168.1.42:50000"))
        assertNull(PcStreamProtocol.parseAddress("bad host"))
        assertEquals(1440 to 810, PcStreamProtocol.logicalSize(1920, 1080))
        val annexB = byteArrayOf(0, 0, 0, 1, 0x67, 0x42, 0x00, 0x1E, 0, 0, 1, 0x68, 0x11, 0x22)
        assertNotNull(PcStreamProtocol.findNal(annexB, 7))
        assertNotNull(PcStreamProtocol.findNal(annexB, 8))
    }

    @Test
    fun meshPipeline_indexingQuantizationCompressionLodCullingAndSeededRng() {
        // Step 6: Hard-edge-safe vertex indexing (cube has 36 raw corners -> 24 unique corners, hard normals kept!)
        val cube = ProceduralMeshCatalog.buildCube()
        assertEquals(36, cube.rawVertexCount)
        assertEquals(24, cube.indexedVertexCount)
        assertEquals(36, cube.indexCount)

        // Step 8: 16-bit/8-bit quantization reduces GPU buffer bytes >50%
        assertTrue("Quantized ${cube.quantizedBytes} must be < raw ${cube.rawUnquantizedBytes}", cube.quantizedBytes < cube.rawUnquantizedBytes / 2)

        // Step 3: 3-Tier LOD triangle count drops monotonically (LOD0 > LOD1 > LOD2)
        val pin0 = ProceduralMeshCatalog.buildBowlingPinLod(0)
        val pin1 = ProceduralMeshCatalog.buildBowlingPinLod(1)
        val pin2 = ProceduralMeshCatalog.buildBowlingPinLod(2)
        assertTrue(pin0.indexCount > pin1.indexCount && pin1.indexCount > pin2.indexCount)
        val tree0 = ProceduralMeshCatalog.buildTreeLod(0)
        val tree1 = ProceduralMeshCatalog.buildTreeLod(1)
        val tree2 = ProceduralMeshCatalog.buildTreeLod(2)
        assertTrue(tree0.indexCount > tree1.indexCount && tree1.indexCount > tree2.indexCount)

        // Step 9: Lossless Delta+ZigZag mesh compression round-trip
        val compressed = CompactMeshCodec.encode(pin0)
        assertTrue("Compressed ${compressed.size} should be smaller than quantized ${pin0.quantizedBytes}", compressed.size < pin0.quantizedBytes)
        val decoded = CompactMeshCodec.decode(
            compressed, pin0.name, pin0.rawVertexCount,
            pin0.originX, pin0.originY, pin0.originZ,
            pin0.scaleX, pin0.scaleY, pin0.scaleZ, pin0.boundRadius,
        )
        assertEquals(pin0.indexedVertexCount, decoded.indexedVertexCount)
        assertEquals(pin0.indexCount, decoded.indexCount)
        assertArrayEquals(pin0.packedVertices, decoded.packedVertices)
        assertArrayEquals(pin0.indices, decoded.indices)

        // Step 5: 6-Plane Frustum Culling with unit orthographic VP [-1..1]^3
        val culler = FrustumCuller()
        val orthoIdentity = floatArrayOf(
            1f, 0f, 0f, 0f,
            0f, 1f, 0f, 0f,
            0f, 0f, -1f, 0f,
            0f, 0f, 0f, 1f,
        )
        culler.extract(orthoIdentity)
        assertTrue(culler.isSphereVisible(0f, 0f, 0f, 0.2f))
        assertFalse(culler.isSphereVisible(5f, 0f, 0f, 0.5f))
        assertFalse(culler.isSphereVisible(0f, 0f, -5f, 0.5f))

        // Step 10: Seeded Deterministic PRNG produces exact reproducible worlds
        val rngA = SeededRng(VrGames3D.WORLD_SEED)
        val rngB = SeededRng(VrGames3D.WORLD_SEED)
        for (i in 0 until 64) {
            assertEquals(rngA.nextLong(), rngB.nextLong())
        }
    }

    @Test
    fun environmentCatalogAndAll31Bundled4kAssetsAreCompleteAndLicenseClean() {
        assertEquals(31, Environment.PLACES.size)
        assertEquals(31, Environment.PLACES.map { it.id }.toSet().size)
        for (place in Environment.PLACES) {
            assertTrue(place.nameEn.isNotBlank() && place.nameBn.isNotBlank())
        }

        assertTrue(Environment.isValid(Environment.CAMERA))
        assertTrue(Environment.isValid(Environment.CINEMA_KIND))
        assertTrue(Environment.isValid(Environment.KOPA_KIND))
        assertTrue(Environment.isValid(Environment.BOWLING_KIND))
        assertTrue(Environment.isValid(Environment.COASTER_KIND))
        assertTrue(Environment.isValid(Environment.HORROR_ASYLUM_KIND))
        assertTrue(Environment.isValid(Environment.HORROR_MANSION_KIND))
        assertTrue(Environment.isValid(Environment.HORROR_FOREST_KIND))

        val moduleRoot = listOf(File("src/main"), File("app/src/main")).firstOrNull { it.isDirectory }
        assertNotNull(moduleRoot)
        val assetsDir = File(moduleRoot, "assets")
        for (place in Environment.PLACES) {
            val envFile = File(assetsDir, "environments/${place.id}.webp")
            val prevFile = File(assetsDir, "previews/${place.id}.jpg")
            assertTrue("Missing 360 panorama: ${envFile.path}", envFile.exists() && envFile.length() > 10_000L)
            assertTrue("Missing thumbnail: ${prevFile.path}", prevFile.exists() && prevFile.length() > 2_000L)
        }
        assertTrue(File(assetsDir, "hand_landmarker.task").length() > 5_000_000L)
        val fontDir = File(moduleRoot, "res/font")
        assertTrue(File(fontDir, "inter.ttf").exists() && File(fontDir, "hind_siliguri.ttf").exists())
        val forbidden = fontDir.listFiles()?.filter { it.name.contains("sf_pro", ignoreCase = true) }.orEmpty()
        assertTrue("Proprietary sf_pro font found: $forbidden", forbidden.isEmpty())
    }

    @Test
    fun vrGameModesIncludeAll9Playable3dGamesRidesAndHorrorExperiences() {
        val modes = VrGameMode.entries.toSet()
        assertEquals(10, modes.size)
        assertTrue(VrGameMode.KOPA_KATANA in modes)
        assertTrue(VrGameMode.BOWLING_3D in modes)
        assertTrue(VrGameMode.ROLLER_COASTER in modes)
        assertTrue(VrGameMode.HORROR_ASYLUM in modes)
        assertTrue(VrGameMode.HORROR_MANSION in modes)
        assertTrue(VrGameMode.HORROR_FOREST in modes)
        assertTrue(VrGameMode.SPACE_BLASTER in modes)
        assertTrue(VrGameMode.SKY_FLIGHT in modes)
        assertTrue(VrGameMode.NEON_ARCHERY in modes)
    }

    @Test
    fun coasterWorldsAreCompleteAndBackedByBundledEnvironments() {
        assertEquals(8, CoasterWorld.entries.size)
        val envIds = Environment.PLACES.map { it.id }.toSet()
        for ((idx, cw) in CoasterWorld.entries.withIndex()) {
            assertEquals(idx, cw.index)
            assertTrue("Missing coaster env ${cw.envId}", cw.envId in envIds)
            assertTrue(cw.heightAmp >= 10f)
        }
        assertEquals(CoasterWorld.MOUNTAIN, CoasterWorld.fromIndex(99))
    }

    @Test
    fun stereoVideoMathMapsMonoSbsTbCorrectly() {
        assertEquals(0.4f to 0.6f, StereoVideoMath.mapEyeUv(0.4f, 0.6f, StereoVideoMath.STEREO_MONO, 0))
        val (sbsL, _) = StereoVideoMath.mapEyeUv(0.5f, 0.5f, StereoVideoMath.STEREO_SBS, 0)
        val (sbsR, _) = StereoVideoMath.mapEyeUv(0.5f, 0.5f, StereoVideoMath.STEREO_SBS, 1)
        assertEquals(0.25f, sbsL, 1e-5f)
        assertEquals(0.75f, sbsR, 1e-5f)
        val (_, tbL) = StereoVideoMath.mapEyeUv(0.5f, 0.5f, StereoVideoMath.STEREO_TB, 0)
        val (_, tbR) = StereoVideoMath.mapEyeUv(0.5f, 0.5f, StereoVideoMath.STEREO_TB, 1)
        assertEquals(0.25f, tbL, 1e-5f)
        assertEquals(0.75f, tbR, 1e-5f)
    }

    @Test
    fun qualityTiersAndPerfProfilesScaleMonotonically() {
        assertTrue(QualityTier.LOW.eyeCapPx < QualityTier.MEDIUM.eyeCapPx)
        assertTrue(QualityTier.MEDIUM.eyeCapPx < QualityTier.HIGH.eyeCapPx)
        assertTrue(QualityTier.HIGH.eyeCapPx < QualityTier.ULTRA.eyeCapPx)
        assertTrue(QualityTier.LOW.maxAnisotropy <= QualityTier.ULTRA.maxAnisotropy)
        assertEquals(768, StereoVideoMath.computeEyeWidth(2400, QualityTier.LOW))
        assertEquals(1200, StereoVideoMath.computeEyeWidth(2400, QualityTier.HIGH))
        assertEquals(QualityTier.LOW, PerfProfile.BATTERY_SAVER.suggestedTier)
        assertEquals(QualityTier.ULTRA, PerfProfile.HIGH_QUALITY.suggestedTier)
    }

    @Test
    fun webXrDiagnosticsNormalizesUrlsSerializesHistoryAndListsSamples() {
        assertEquals("https://example.com", WebXrDiagnostics.normalizeUrl("example.com"))
        assertEquals("https://immersive-web.github.io/webxr-samples/", WebXrDiagnostics.normalizeUrl("https://immersive-web.github.io/webxr-samples/"))
        assertTrue(WebXrDiagnostics.OFFICIAL_SAMPLES.size >= 9)
        val h1 = WebXrDiagnostics.appendHistory("", "Samples", "https://immersive-web.github.io/webxr-samples/")
        val h2 = WebXrDiagnostics.appendHistory(h1, "Google", "https://www.google.com")
        val decoded = WebXrDiagnostics.decodeEntries(h2)
        assertEquals(2, decoded.size)
        assertEquals("Google", decoded[0].first)
        assertTrue(WebXrStatus(checked = true, secureContext = true, hasNavigatorXr = false).summaryBadge().contains("WebView"))
        assertTrue(WebXrStatus(checked = true, secureContext = true, hasNavigatorXr = true, immersiveVrSupported = true).summaryBadge().contains("READY"))
    }
}
