package com.example

import com.example.core.RecordingMode
import com.example.core.ThermalGuard
import com.example.core.ThermalLevel
import com.example.engine.CompanionControllerEngine
import com.example.engine.CompanionPacket
import com.example.engine.ControllerAction
import com.example.engine.ControllerInputManager
import com.example.engine.ControllerKind
import com.example.engine.GazePinchDispatcher
import com.example.engine.HandGestureMath
import com.example.engine.HysteresisGate
import com.example.engine.OneEuroFilter
import com.example.engine.ProjectionSurfaceTranscoder
import com.example.engine.VrRecordingService
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TrackingAndGestureTests {

    @Test
    fun oneEuroFilterSmoothsJitterAndTracksFastMove() {
        val filter = OneEuroFilter(minCutoffHz = 1.0f, speedSlope = 0.05f)
        val fixed = OneEuroFilter(minCutoffHz = 1.0f, speedSlope = 0.0f)
        val a = filter.filter(0.50f, 0.016f)
        val b = filter.filter(0.52f, 0.016f)
        fixed.filter(0.50f, 0.016f)
        fixed.filter(0.52f, 0.016f)
        assertEquals(0.50f, a, 0.0001f)
        assertTrue(b > 0.50f && b < 0.52f)
        var cur = filter.filter(0.95f, 0.016f)
        var fixedCur = fixed.filter(0.95f, 0.016f)
        assertTrue(cur > 0.54f && cur < 0.95f)
        // Sustained fast motion increases adaptive cutoff and tracks closer than fixed low-pass
        repeat(4) {
            cur = filter.filter(0.95f, 0.016f)
            fixedCur = fixed.filter(0.95f, 0.016f)
        }
        assertTrue(cur > 0.70f)
        assertTrue(cur > fixedCur)
    }

    @Test
    fun hysteresisGatePreventsFlicker() {
        val gate = HysteresisGate(activateThreshold = 0.36f, releaseThreshold = 0.50f, activeBelow = true)
        assertFalse(gate.update(0.45f))
        assertTrue(gate.update(0.30f))
        assertTrue(gate.isActive)
        // stays active inside dead-band
        assertFalse(gate.update(0.44f))
        assertTrue(gate.isActive)
        // releases past upper threshold
        assertFalse(gate.update(0.55f))
        assertFalse(gate.isActive)
    }

    @Test
    fun handGestureMathPinchRatioAndStrength() {
        val pts = MutableList(21) { HandGestureMath.Point3(0f, 0f, 0f) }
        pts[HandGestureMath.WRIST] = HandGestureMath.Point3(0f, 0f, 0f)
        pts[HandGestureMath.MIDDLE_MCP] = HandGestureMath.Point3(0f, 1f, 0f)
        pts[HandGestureMath.THUMB_TIP] = HandGestureMath.Point3(0.1f, 0.5f, 0f)
        pts[HandGestureMath.INDEX_TIP] = HandGestureMath.Point3(0.3f, 0.5f, 0f)
        val ratio = HandGestureMath.computePinchRatio(pts)
        assertEquals(0.20f, ratio, 0.001f)
        assertEquals(1f, HandGestureMath.pinchStrengthFromRatio(ratio), 0.001f)
        assertEquals(0f, HandGestureMath.pinchStrengthFromRatio(1.2f), 0.001f)
    }

    @Test
    fun gazePinchDispatcherMapsMonoAndSbsCoordinates() {
        val mono = GazePinchDispatcher.mapNormalizedToRootPx(0.5f, 0.25f, 2000, 1000, sbsEnabled = false)
        assertEquals(1000f, mono.first, 0.1f)
        assertEquals(250f, mono.second, 0.1f)

        val sbs = GazePinchDispatcher.mapNormalizedToRootPx(0.5f, 0.25f, 2000, 1000, sbsEnabled = true)
        assertEquals(500f, sbs.first, 0.1f)
        assertEquals(250f, sbs.second, 0.1f)
    }

    @Test
    fun thermalGuardHysteresisClassifiesLevels() {
        assertEquals(ThermalLevel.COOL, ThermalGuard.classifyThermalLevel(0, 34f, ThermalLevel.COOL))
        assertEquals(ThermalLevel.WARM, ThermalGuard.classifyThermalLevel(0, 39.5f, ThermalLevel.COOL))
        // Hysteresis keeps WARM at 38.0°C (above 39 - 1.5 = 37.5)
        assertEquals(ThermalLevel.WARM, ThermalGuard.classifyThermalLevel(0, 38.0f, ThermalLevel.WARM))
        assertEquals(ThermalLevel.COOL, ThermalGuard.classifyThermalLevel(0, 37.0f, ThermalLevel.WARM))
        assertEquals(ThermalLevel.HOT, ThermalGuard.classifyThermalLevel(0, 44f, ThermalLevel.WARM))
        assertEquals(ThermalLevel.CRITICAL, ThermalGuard.classifyThermalLevel(4, 30f, ThermalLevel.COOL))
    }

    @Test
    fun controllerClassifierAndBindings() {
        assertEquals(ControllerKind.XBOX, ControllerInputManager.classifyDevice("Xbox Wireless Controller", 0x045E, true, false, false))
        assertEquals(ControllerKind.PLAYSTATION, ControllerInputManager.classifyDevice("DualSense Wireless", 0x054C, true, false, false))
        assertEquals(ControllerKind.VR_REMOTE, ControllerInputManager.classifyDevice("VR Box Shutter", 0, false, false, false))
        val parsed = ControllerInputManager.parseBindings(ControllerInputManager.DEFAULT_BINDINGS_CSV)
        assertEquals(ControllerAction.SELECT, parsed[96])
        assertEquals(ControllerAction.MENU, parsed[108])
    }

    @Test
    fun projectionCropUvAndOutputSizes() {
        val singleEye = ProjectionSurfaceTranscoder.computeCropUv(2400, 1080, 1280, 720, RecordingMode.SINGLE_EYE)
        assertTrue(singleEye.u1 <= 0.501f)
        val portrait = VrRecordingService.computeOutputSize(2400, 1080, 1280, RecordingMode.UPRIGHT_9_16)
        assertTrue(portrait.first < portrait.second)
        assertEquals(0, portrait.first % 2)
        assertEquals(0, portrait.second % 2)
    }

    @Test
    fun companionPacketParsing() {
        val move = CompanionControllerEngine.parsePacket("MOVE:0.12,-0.08")
        assertTrue(move is CompanionPacket.Move)
        assertEquals(0.12f, (move as CompanionPacket.Move).dx, 0.001f)

        val pinch = CompanionControllerEngine.parsePacket("PINCH:1")
        assertTrue(pinch is CompanionPacket.Pinch && pinch.down)

        val btn = CompanionControllerEngine.parsePacket("BTN:recenter")
        assertNotNull(btn)
        assertEquals("RECENTER", (btn as CompanionPacket.Button).name)

        assertNull(CompanionControllerEngine.parsePacket("INVALID"))
    }
}
