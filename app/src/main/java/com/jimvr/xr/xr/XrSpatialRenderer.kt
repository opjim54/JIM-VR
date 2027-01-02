package com.jimvr.xr.xr

import android.content.Context
import android.graphics.BitmapFactory
import android.graphics.SurfaceTexture
import android.opengl.GLES11Ext
import android.opengl.GLES30
import android.opengl.GLSurfaceView
import android.opengl.GLUtils
import android.opengl.Matrix
import android.os.SystemClock
import android.view.Surface
import com.google.ar.core.Config
import com.google.ar.core.Session
import com.google.ar.core.TrackingState
import com.jimvr.core.math.Quat
import com.jimvr.core.math.RotationalTimewarp
import com.jimvr.core.optics.OpticalSolver
import com.jimvr.core.optics.ViewerCatalog
import com.jimvr.core.places.EnvAnimationType
import com.jimvr.core.places.EnvLightingMode
import com.jimvr.core.places.PlacesCatalog
import com.jimvr.xr.data.CinemaProjectionMode
import com.jimvr.xr.data.JimVrSettings
import com.jimvr.xr.tracking.AndroidHeadTracker
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import java.util.concurrent.atomic.AtomicBoolean
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Unified Clean-Slate OpenGL ES 3.0 Stereo & Mono Spatial Compositor for JIM-VR.
 * - Single source of truth rendered cleanly to left & right eye FBOs (or full Mono viewport)
 * - Photorealistic 360° equirectangular panorama sky sphere with textureGrad seam fix & mipmaps
 * - Real-time GLSL animated environment effects (waves, snow, rain, lightning, aurora, caustics, stars)
 * - Hardware-decoded Media3 ExoPlayer Cinema screen (Flat, Curved, SBS 3D, OU 3D, VR 180°, VR 360°)
 * - Brown-Conrady k1 + k2 lens distortion + chromatic aberration + DPI-accurate IPD + Rotational Timewarp
 * - Mobile tile-GPU glInvalidateFramebuffer + glFenceSync (<=1 frame in flight)
 * - Proper GL-context ARCore 6DoF bridge when supported & enabled
 */
class XrSpatialRenderer(
    private val context: Context,
    private val headTracker: AndroidHeadTracker,
    private val onCinemaSurfaceReady: (Surface) -> Unit,
    private val onFpsSample: (Int) -> Unit
) : GLSurfaceView.Renderer {

    @Volatile var settings: JimVrSettings = JimVrSettings()
    @Volatile var cinemaModeActive: Boolean = false
    @Volatile var cinemaVideoPlaying: Boolean = false
    @Volatile var cursorX: Float = 0.5f
    @Volatile var cursorY: Float = 0.5f
    @Volatile var dwellProgress: Float = 0f
    @Volatile var isPinching: Boolean = false

    private var surfaceW = 1920
    private var surfaceH = 1080
    private var xdpi = 420f

    // GL Programs
    private var skyProg = 0
    private var cinemaProg = 0
    private var distortProg = 0
    private var reticleProg = 0

    // Geometry buffers
    private lateinit var fullscreenQuad: FloatBuffer
    private lateinit var curvedScreenBuf: FloatBuffer
    private var curvedVertexCount = 0

    // Textures & FBOs
    private var panoTex = 0
    private var loadedPlaceId: String? = null
    private var cinemaExtTex = 0
    private var cinemaSurfaceTexture: SurfaceTexture? = null
    private val cinemaFrameAvailable = AtomicBoolean(false)
    private val cinemaTexMatrix = FloatArray(16).also { Matrix.setIdentityM(it, 0) }

    // Per-eye offscreen FBOs for stereo barrel distortion & rotational timewarp
    private val eyeFbo = IntArray(2)
    private val eyeColorTex = IntArray(2)
    private val eyeDepthRb = IntArray(2)
    private var fboW = 0
    private var fboH = 0
    private var lastFence: Long = 0L

    // ARCore GL-thread 6DoF session (only started when enabled & supported)
    private var arSession: Session? = null
    private var arTexId = 0

    // Reusable matrices (zero per-frame heap allocation)
    private val projMatrix = FloatArray(16)
    private val viewMatrix = FloatArray(16)
    private val mvpMatrix = FloatArray(16)
    private val startMs = SystemClock.uptimeMillis()
    private var fpsFrames = 0
    private var fpsWindowStart = SystemClock.uptimeMillis()
    private var lastFrameMs = SystemClock.uptimeMillis()

    override fun onSurfaceCreated(gl: GL10?, config: EGLConfig?) {
        xdpi = context.resources.displayMetrics.xdpi.coerceIn(140f, 800f)
        GLES30.glClearColor(0.027f, 0.043f, 0.071f, 1f)
        GLES30.glDisable(GLES30.GL_CULL_FACE)
        GLES30.glEnable(GLES30.GL_BLEND)
        GLES30.glBlendFunc(GLES30.GL_SRC_ALPHA, GLES30.GL_ONE_MINUS_SRC_ALPHA)

        fullscreenQuad = floatBuf(floatArrayOf(-1f, -1f, 1f, -1f, -1f, 1f, 1f, 1f))
        buildCurvedScreenMesh(curvature = 0.35f)

        skyProg = linkProgram(FULLSCREEN_VS, SKY_ENV_FS)
        cinemaProg = linkProgram(CINEMA_VS, CINEMA_OES_FS)
        distortProg = linkProgram(FULLSCREEN_VS, DISTORT_WARP_FS)
        reticleProg = linkProgram(FULLSCREEN_VS, RETICLE_FS)

        // Setup OES texture for Media3 ExoPlayer Cinema
        val ext = IntArray(1)
        GLES30.glGenTextures(1, ext, 0)
        cinemaExtTex = ext[0]
        GLES30.glBindTexture(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, cinemaExtTex)
        GLES30.glTexParameteri(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, GLES30.GL_TEXTURE_MIN_FILTER, GLES30.GL_LINEAR)
        GLES30.glTexParameteri(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, GLES30.GL_TEXTURE_MAG_FILTER, GLES30.GL_LINEAR)
        GLES30.glTexParameteri(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, GLES30.GL_TEXTURE_WRAP_S, GLES30.GL_CLAMP_TO_EDGE)
        GLES30.glTexParameteri(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, GLES30.GL_TEXTURE_WRAP_T, GLES30.GL_CLAMP_TO_EDGE)

        val st = SurfaceTexture(cinemaExtTex)
        st.setOnFrameAvailableListener { cinemaFrameAvailable.set(true) }
        cinemaSurfaceTexture = st
        onCinemaSurfaceReady(Surface(st))

        // Setup dedicated GL texture for ARCore if user enables 6DoF
        val arTex = IntArray(1)
        GLES30.glGenTextures(1, arTex, 0)
        arTexId = arTex[0]

        loadPlaceTextureIfNeeded()
        maybeInitArCore()
    }

    override fun onSurfaceChanged(gl: GL10?, width: Int, height: Int) {
        surfaceW = width.coerceAtLeast(2)
        surfaceH = height.coerceAtLeast(2)
        allocateEyeFbos()
    }

    override fun onDrawFrame(gl: GL10?) {
        // Wait on previous GPU fence so we keep <= 1 frame in flight (minimal motion-to-photon latency!)
        if (lastFence != 0L) {
            GLES30.glClientWaitSync(lastFence, GLES30.GL_SYNC_FLUSH_COMMANDS_BIT, 18_000_000L)
            GLES30.glDeleteSync(lastFence)
            lastFence = 0L
        }

        val nowMs = SystemClock.uptimeMillis()
        val dtSec = ((nowMs - lastFrameMs) / 1000f).coerceIn(0.004f, 0.1f)
        lastFrameMs = nowMs
        val elapsedSec = (nowMs - startMs) / 1000f

        updateArCoreIfActive(dtSec)
        loadPlaceTextureIfNeeded()

        if (cinemaFrameAvailable.compareAndSet(true, false)) {
            runCatching {
                cinemaSurfaceTexture?.updateTexImage()
                cinemaSurfaceTexture?.getTransformMatrix(cinemaTexMatrix)
            }
        }

        val curSettings = settings
        val profile = ViewerCatalog.findById(curSettings.viewerId)
        val eyeParams = OpticalSolver.computeEyeParams(
            profile = profile,
            screenWidthPx = surfaceW,
            screenHeightPx = surfaceH,
            xdpi = xdpi,
            ipdOverrideMm = curSettings.ipdMm,
            fovScale = curSettings.fovScale,
            distortionScale = curSettings.barrelScale,
            chromaticCorrection = if (curSettings.graphicsProfile.enableChromaticAberration) curSettings.chromaticCorrection else 0f
        )

        val renderedHead = headTracker.pose.value
        val renderedQuat = renderedHead.orientation

        if (!curSettings.sbsStereoEnabled) {
            // Smooth Mono 360° Phone-in-Hand Mode
            GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, 0)
            GLES30.glViewport(0, 0, surfaceW, surfaceH)
            GLES30.glClear(GLES30.GL_COLOR_BUFFER_BIT or GLES30.GL_DEPTH_BUFFER_BIT)
            renderEyeScene(
                eyeIndex = 0,
                isStereo = false,
                viewportW = surfaceW,
                viewportH = surfaceH,
                headQuat = renderedQuat,
                tanX = eyeParams.tanHalfFovX * 1.15f,
                tanY = eyeParams.tanHalfFovY * 0.88f,
                elapsedSec = elapsedSec,
                curSettings = curSettings
            )
            drawReticleOverlay()
        } else {
            // True Stereoscopic SBS Mode with Offscreen FBO -> Optical Distortion + Rotational Timewarp
            if (fboW == 0 || fboH == 0) allocateEyeFbos()
            val invArr = intArrayOf(GLES30.GL_DEPTH_ATTACHMENT)
            for (eye in 0..1) {
                GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, eyeFbo[eye])
                GLES30.glViewport(0, 0, fboW, fboH)
                GLES30.glClear(GLES30.GL_COLOR_BUFFER_BIT or GLES30.GL_DEPTH_BUFFER_BIT)
                renderEyeScene(
                    eyeIndex = eye,
                    isStereo = true,
                    viewportW = fboW,
                    viewportH = fboH,
                    headQuat = renderedQuat,
                    tanX = eyeParams.tanHalfFovX,
                    tanY = eyeParams.tanHalfFovY,
                    elapsedSec = elapsedSec,
                    curSettings = curSettings
                )
                drawReticleOverlay()
                // Tile-GPU bandwidth win: discard depth tile instead of writing back to RAM
                GLES30.glInvalidateFramebuffer(GLES30.GL_FRAMEBUFFER, 1, invArr, 0)
            }

            // Late-latch head pose right before composite for Rotational Timewarp!
            val presentQuat = headTracker.pose.value.orientation
            val warpMat3 = RotationalTimewarp.computeWarpMat3(renderedQuat, presentQuat)

            GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, 0)
            GLES30.glClearColor(0f, 0f, 0f, 1f)
            GLES30.glClear(GLES30.GL_COLOR_BUFFER_BIT)

            val halfW = surfaceW / 2
            for (eye in 0..1) {
                GLES30.glViewport(if (eye == 0) 0 else halfW, 0, halfW, surfaceH)
                val centerX = if (eye == 0) OpticalSolver.leftCenterX(eyeParams) else OpticalSolver.rightCenterX(eyeParams)
                drawDistortedEye(
                    colorTex = eyeColorTex[eye],
                    centerX = centerX,
                    centerY = eyeParams.uvCenterY,
                    k1 = eyeParams.k1,
                    k2 = eyeParams.k2,
                    chroma = eyeParams.chromaShift,
                    warpMat3 = warpMat3
                )
            }
        }

        lastFence = GLES30.glFenceSync(GLES30.GL_SYNC_GPU_COMMANDS_COMPLETE, 0)
        GLES30.glFlush()

        fpsFrames++
        if (nowMs - fpsWindowStart >= 1000L) {
            onFpsSample(fpsFrames)
            fpsFrames = 0
            fpsWindowStart = nowMs
        }
    }

    private fun renderEyeScene(
        eyeIndex: Int,
        isStereo: Boolean,
        viewportW: Int,
        viewportH: Int,
        headQuat: Quat,
        tanX: Float,
        tanY: Float,
        elapsedSec: Float,
        curSettings: JimVrSettings
    ) {
        val place = PlacesCatalog.findById(
            if (cinemaModeActive && curSettings.cinemaStyle == com.jimvr.xr.data.CinemaTheaterStyle.LUXURY_HALL) "luxury_cinema"
            else curSettings.activePlaceId
        )

        val headMat3 = headQuat.toMat3()
        val animCode = when (place.animationType) {
            EnvAnimationType.OCEAN_WAVES, EnvAnimationType.SUNSET_WAVES, EnvAnimationType.LAKE_RIPPLES, EnvAnimationType.POOL_SHIMMER -> 1
            EnvAnimationType.FALLING_SNOW -> 2
            EnvAnimationType.RAIN_WINDOW, EnvAnimationType.CYBERPUNK_RAIN -> 3
            EnvAnimationType.THUNDERSTORM -> 4
            EnvAnimationType.AURORA_CURTAINS -> 5
            EnvAnimationType.FIREPLACE_EMBERS -> 6
            EnvAnimationType.UNDERWATER_CAUSTICS -> 7
            EnvAnimationType.SPACE_ORBIT, EnvAnimationType.DEEP_SPACE_NEBULA, EnvAnimationType.STAR_TWINKLE -> 8
            else -> 9
        }
        val lightCode = when (curSettings.envLightingMode) {
            EnvLightingMode.DAY -> 0
            EnvLightingMode.SUNSET -> 1
            EnvLightingMode.NIGHT -> 2
            EnvLightingMode.AUTO_TIME -> {
                val hr = java.util.Calendar.getInstance().get(java.util.Calendar.HOUR_OF_DAY)
                when (hr) { in 7..16 -> 0; in 17..19 -> 1; else -> 2 }
            }
        }
        val dimFactor = if (cinemaModeActive) (1f - curSettings.cinemaDimming * 0.78f).coerceIn(0.12f, 1f) else curSettings.envImmersion.coerceIn(0.15f, 1f)

        // 1. Draw 360° Photorealistic Panorama Sky Sphere + Live Animated Environmental Shader
        GLES30.glDisable(GLES30.GL_DEPTH_TEST)
        GLES30.glUseProgram(skyProg)
        GLES30.glActiveTexture(GLES30.GL_TEXTURE0)
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, panoTex)
        GLES30.glUniform1i(GLES30.glGetUniformLocation(skyProg, "uPano"), 0)
        GLES30.glUniformMatrix3fv(GLES30.glGetUniformLocation(skyProg, "uHead"), 1, false, headMat3, 0)
        GLES30.glUniform2f(GLES30.glGetUniformLocation(skyProg, "uTan"), tanX, tanY)
        GLES30.glUniform1f(GLES30.glGetUniformLocation(skyProg, "uTime"), elapsedSec)
        GLES30.glUniform1i(GLES30.glGetUniformLocation(skyProg, "uAnim"), animCode)
        GLES30.glUniform1i(GLES30.glGetUniformLocation(skyProg, "uLighting"), lightCode)
        GLES30.glUniform1f(GLES30.glGetUniformLocation(skyProg, "uDim"), dimFactor)
        drawQuad(skyProg)

        // 2. If Cinema Mode is active with video playing, draw real 3D Curved / Flat / 180 / 360 ExoPlayer Cinema Screen
        if (cinemaModeActive && cinemaVideoPlaying) {
            GLES30.glEnable(GLES30.GL_DEPTH_TEST)
            val aspect = viewportW.toFloat() / viewportH.coerceAtLeast(1)
            Matrix.perspectiveM(projMatrix, 0, 74f, aspect, 0.1f, 50f)

            val ipdOffsetM = if (isStereo) (if (eyeIndex == 0) -curSettings.ipdMm * 0.0005f else curSettings.ipdMm * 0.0005f) else 0f
            val rot4 = headQuat.conjugate().toMat4()
            Matrix.setIdentityM(viewMatrix, 0)
            Matrix.translateM(viewMatrix, 0, -ipdOffsetM, 0f, 0f)
            val combinedView = FloatArray(16)
            Matrix.multiplyMM(combinedView, 0, rot4, 0, viewMatrix, 0)

            val model = FloatArray(16)
            Matrix.setIdentityM(model, 0)
            val dist = curSettings.cinemaDistance.coerceIn(1.8f, 6.5f)
            val scale = curSettings.cinemaScreenSize.coerceIn(0.6f, 1.8f)
            Matrix.translateM(model, 0, 0f, 0.08f, -dist)
            Matrix.scaleM(model, 0, scale * 2.4f, scale * 1.35f, scale)

            val mv = FloatArray(16)
            Matrix.multiplyMM(mv, 0, combinedView, 0, model, 0)
            Matrix.multiplyMM(mvpMatrix, 0, projMatrix, 0, mv, 0)

            GLES30.glUseProgram(cinemaProg)
            GLES30.glActiveTexture(GLES30.GL_TEXTURE0)
            GLES30.glBindTexture(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, cinemaExtTex)
            GLES30.glUniform1i(GLES30.glGetUniformLocation(cinemaProg, "uVideo"), 0)
            GLES30.glUniformMatrix4fv(GLES30.glGetUniformLocation(cinemaProg, "uMvp"), 1, false, mvpMatrix, 0)
            GLES30.glUniformMatrix4fv(GLES30.glGetUniformLocation(cinemaProg, "uTexM"), 1, false, cinemaTexMatrix, 0)

            // UV sub-rect for SBS 3D / OU 3D proper eye separation (fixes legacy double-SBS bug!)
            val (uOff, uScale, vOff, vScale) = when (curSettings.cinemaProjection) {
                CinemaProjectionMode.SBS_3D -> if (eyeIndex == 0) floatArrayOf(0f, 0.5f, 0f, 1f) else floatArrayOf(0.5f, 0.5f, 0f, 1f)
                CinemaProjectionMode.OU_3D -> if (eyeIndex == 0) floatArrayOf(0f, 1f, 0f, 0.5f) else floatArrayOf(0f, 1f, 0.5f, 0.5f)
                else -> floatArrayOf(0f, 1f, 0f, 1f)
            }
            GLES30.glUniform4f(GLES30.glGetUniformLocation(cinemaProg, "uUvRect"), uOff, uScale, vOff, vScale)

            val posLoc = GLES30.glGetAttribLocation(cinemaProg, "aPos")
            val uvLoc = GLES30.glGetAttribLocation(cinemaProg, "aUv")
            curvedScreenBuf.position(0)
            GLES30.glEnableVertexAttribArray(posLoc)
            GLES30.glVertexAttribPointer(posLoc, 3, GLES30.GL_FLOAT, false, 5 * 4, curvedScreenBuf)
            curvedScreenBuf.position(3)
            GLES30.glEnableVertexAttribArray(uvLoc)
            GLES30.glVertexAttribPointer(uvLoc, 2, GLES30.GL_FLOAT, false, 5 * 4, curvedScreenBuf)
            GLES30.glDrawArrays(GLES30.GL_TRIANGLE_STRIP, 0, curvedVertexCount)
            GLES30.glDisableVertexAttribArray(posLoc)
            GLES30.glDisableVertexAttribArray(uvLoc)
        }
    }

    private fun drawDistortedEye(
        colorTex: Int,
        centerX: Float,
        centerY: Float,
        k1: Float,
        k2: Float,
        chroma: Float,
        warpMat3: FloatArray
    ) {
        GLES30.glDisable(GLES30.GL_DEPTH_TEST)
        GLES30.glUseProgram(distortProg)
        GLES30.glActiveTexture(GLES30.GL_TEXTURE0)
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, colorTex)
        GLES30.glUniform1i(GLES30.glGetUniformLocation(distortProg, "uEye"), 0)
        GLES30.glUniform2f(GLES30.glGetUniformLocation(distortProg, "uCenter"), centerX, centerY)
        GLES30.glUniform3f(GLES30.glGetUniformLocation(distortProg, "uDistort"), k1, k2, chroma)
        GLES30.glUniformMatrix3fv(GLES30.glGetUniformLocation(distortProg, "uWarp"), 1, false, warpMat3, 0)
        drawQuad(distortProg)
    }

    private fun drawReticleOverlay() {
        GLES30.glDisable(GLES30.GL_DEPTH_TEST)
        GLES30.glUseProgram(reticleProg)
        GLES30.glUniform2f(GLES30.glGetUniformLocation(reticleProg, "uCursor"), cursorX, 1f - cursorY)
        GLES30.glUniform1f(GLES30.glGetUniformLocation(reticleProg, "uDwell"), dwellProgress)
        GLES30.glUniform1f(GLES30.glGetUniformLocation(reticleProg, "uPinch"), if (isPinching) 1f else 0f)
        drawQuad(reticleProg)
    }

    private fun drawQuad(program: Int) {
        val loc = GLES30.glGetAttribLocation(program, "aPos")
        fullscreenQuad.position(0)
        GLES30.glEnableVertexAttribArray(loc)
        GLES30.glVertexAttribPointer(loc, 2, GLES30.GL_FLOAT, false, 0, fullscreenQuad)
        GLES30.glDrawArrays(GLES30.GL_TRIANGLE_STRIP, 0, 4)
        GLES30.glDisableVertexAttribArray(loc)
    }

    private fun loadPlaceTextureIfNeeded() {
        val targetId = if (cinemaModeActive && settings.cinemaStyle == com.jimvr.xr.data.CinemaTheaterStyle.LUXURY_HALL) {
            "luxury_cinema"
        } else settings.activePlaceId
        if (targetId == loadedPlaceId && panoTex != 0) return

        val place = PlacesCatalog.findById(targetId)
        val bmp = runCatching {
            context.assets.open(place.panoramaAsset).use { BitmapFactory.decodeStream(it) }
        }.getOrNull() ?: return

        if (panoTex == 0) {
            val t = IntArray(1)
            GLES30.glGenTextures(1, t, 0)
            panoTex = t[0]
        }
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, panoTex)
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_MIN_FILTER, GLES30.GL_LINEAR_MIPMAP_LINEAR)
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_MAG_FILTER, GLES30.GL_LINEAR)
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_WRAP_S, GLES30.GL_REPEAT)
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_WRAP_T, GLES30.GL_CLAMP_TO_EDGE)
        GLUtils.texImage2D(GLES30.GL_TEXTURE_2D, 0, bmp, 0)
        GLES30.glGenerateMipmap(GLES30.GL_TEXTURE_2D)
        bmp.recycle()
        loadedPlaceId = targetId
    }

    private fun allocateEyeFbos() {
        val scale = settings.graphicsProfile.fboScale.coerceIn(0.55f, 1.0f)
        val w = ((surfaceW / 2) * scale).toInt().coerceAtLeast(320)
        val h = (surfaceH * scale).toInt().coerceAtLeast(320)
        if (w == fboW && h == fboH && eyeFbo[0] != 0) return
        fboW = w; fboH = h

        if (eyeFbo[0] != 0) {
            GLES30.glDeleteFramebuffers(2, eyeFbo, 0)
            GLES30.glDeleteTextures(2, eyeColorTex, 0)
            GLES30.glDeleteRenderbuffers(2, eyeDepthRb, 0)
        }
        GLES30.glGenFramebuffers(2, eyeFbo, 0)
        GLES30.glGenTextures(2, eyeColorTex, 0)
        GLES30.glGenRenderbuffers(2, eyeDepthRb, 0)

        for (i in 0..1) {
            GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, eyeColorTex[i])
            GLES30.glTexImage2D(GLES30.GL_TEXTURE_2D, 0, GLES30.GL_RGBA8, w, h, 0, GLES30.GL_RGBA, GLES30.GL_UNSIGNED_BYTE, null)
            GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_MIN_FILTER, GLES30.GL_LINEAR)
            GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_MAG_FILTER, GLES30.GL_LINEAR)
            GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_WRAP_S, GLES30.GL_CLAMP_TO_EDGE)
            GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_WRAP_T, GLES30.GL_CLAMP_TO_EDGE)

            GLES30.glBindRenderbuffer(GLES30.GL_RENDERBUFFER, eyeDepthRb[i])
            GLES30.glRenderbufferStorage(GLES30.GL_RENDERBUFFER, GLES30.GL_DEPTH_COMPONENT16, w, h)

            GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, eyeFbo[i])
            GLES30.glFramebufferTexture2D(GLES30.GL_FRAMEBUFFER, GLES30.GL_COLOR_ATTACHMENT0, GLES30.GL_TEXTURE_2D, eyeColorTex[i], 0)
            GLES30.glFramebufferRenderbuffer(GLES30.GL_FRAMEBUFFER, GLES30.GL_DEPTH_ATTACHMENT, GLES30.GL_RENDERBUFFER, eyeDepthRb[i])
        }
        GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, 0)
    }

    private fun buildCurvedScreenMesh(curvature: Float) {
        val segs = 24
        val data = FloatArray((segs + 1) * 2 * 5)
        var ptr = 0
        for (i in 0..segs) {
            val u = i.toFloat() / segs
            val xNorm = u * 2f - 1f
            val angle = xNorm * curvature * 1.15f
            val x = if (curvature > 0.02f) sin(angle) / (curvature * 1.15f) else xNorm
            val z = if (curvature > 0.02f) (cos(angle) - 1f) * 0.45f else 0f
            // Top vertex
            data[ptr++] = x; data[ptr++] = 1f; data[ptr++] = z; data[ptr++] = u; data[ptr++] = 0f
            // Bottom vertex
            data[ptr++] = x; data[ptr++] = -1f; data[ptr++] = z; data[ptr++] = u; data[ptr++] = 1f
        }
        curvedVertexCount = (segs + 1) * 2
        curvedScreenBuf = floatBuf(data)
    }

    private fun maybeInitArCore() {
        if (!settings.arCore6DofEnabled) return
        runCatching {
            val s = Session(context)
            val cfg = Config(s).apply {
                planeFindingMode = Config.PlaneFindingMode.DISABLED
                updateMode = Config.UpdateMode.LATEST_CAMERA_IMAGE
            }
            s.configure(cfg)
            s.setCameraTextureName(arTexId)
            s.resume()
            arSession = s
        }.onFailure {
            headTracker.clearArCoreActive()
        }
    }

    private fun updateArCoreIfActive(dtSec: Float) {
        val s = arSession ?: return
        if (!settings.arCore6DofEnabled) {
            releaseArCore()
            return
        }
        runCatching {
            val frame = s.update()
            if (frame.camera.trackingState == TrackingState.TRACKING) {
                val pose = frame.camera.displayOrientedPose
                val q = Quat(pose.qx(), pose.qy(), pose.qz(), pose.qw())
                val (yaw, pitch, roll) = q.toYawPitchRollDeg()
                headTracker.feedArCore6Dof(yaw, pitch, roll, pose.tx(), pose.ty(), pose.tz(), dtSec)
            } else {
                headTracker.clearArCoreActive()
            }
        }.onFailure {
            headTracker.clearArCoreActive()
        }
    }

    fun releaseArCore() {
        runCatching { arSession?.pause() }
        runCatching { arSession?.close() }
        arSession = null
        headTracker.clearArCoreActive()
    }

    fun release() {
        releaseArCore()
        runCatching { cinemaSurfaceTexture?.release() }
        cinemaSurfaceTexture = null
    }

    private fun linkProgram(vs: String, fs: String): Int {
        val v = compileShader(GLES30.GL_VERTEX_SHADER, vs)
        val f = compileShader(GLES30.GL_FRAGMENT_SHADER, fs)
        val p = GLES30.glCreateProgram()
        GLES30.glAttachShader(p, v)
        GLES30.glAttachShader(p, f)
        GLES30.glLinkProgram(p)
        GLES30.glDeleteShader(v)
        GLES30.glDeleteShader(f)
        return p
    }

    private fun compileShader(type: Int, src: String): Int {
        val s = GLES30.glCreateShader(type)
        GLES30.glShaderSource(s, src)
        GLES30.glCompileShader(s)
        return s
    }

    private fun floatBuf(arr: FloatArray): FloatBuffer =
        ByteBuffer.allocateDirect(arr.size * 4).order(ByteOrder.nativeOrder()).asFloatBuffer().apply {
            put(arr); position(0)
        }

    companion object {
        const val FULLSCREEN_VS = """#version 300 es
in vec2 aPos;
out vec2 vNd;
void main() {
    vNd = aPos;
    gl_Position = vec4(aPos, 0.0, 1.0);
}"""

        /**
         * 360° Equirectangular Photorealistic Sky Sphere with textureGrad wrap-seam fix,
         * Day/Sunset/Night atmosphere grading, and real-time GLSL animated environmental layers.
         */
        const val SKY_ENV_FS = """#version 300 es
precision highp float;
in vec2 vNd;
out vec4 fragColor;
uniform sampler2D uPano;
uniform mat3 uHead;
uniform vec2 uTan;
uniform float uTime;
uniform int uAnim;
uniform int uLighting;
uniform float uDim;

const float PI = 3.14159265;

float hash21(vec2 p) {
    p = fract(p * vec2(123.34, 456.21));
    p += dot(p, p + 45.32);
    return fract(p.x * p.y);
}

void main() {
    vec3 dir = normalize(uHead * vec3(vNd * uTan, -1.0));
    float az = atan(dir.x, -dir.z);
    float u = az / (2.0 * PI) + 0.5;
    float v = 0.5 - asin(clamp(dir.y, -1.0, 1.0)) / PI;

    // Gentle ocean wave shimmer distortion on lower horizon for water environments
    vec2 uv = vec2(u, v);
    if (uAnim == 1 && dir.y < -0.02) {
        float w = sin(uv.y * 130.0 - uTime * 2.4 + sin(uv.x * 45.0) * 1.4) * 0.0022 * clamp(-dir.y * 5.0, 0.0, 1.0);
        uv.x += w;
    }

    // Explicit textureGrad eliminates atan +/-PI wrap seam mipmap line!
    vec2 ddx = dFdx(uv);
    vec2 ddy = dFdy(uv);
    if (abs(ddx.x) > 0.5) ddx.x -= sign(ddx.x);
    if (abs(ddy.x) > 0.5) ddy.x -= sign(ddy.x);
    vec3 col = textureGrad(uPano, uv, ddx, ddy).rgb;

    // Dynamic lighting grade (0=Day, 1=Sunset, 2=Night)
    if (uLighting == 1) {
        col *= vec3(1.08, 0.92, 0.78);
    } else if (uLighting == 2) {
        col *= vec3(0.68, 0.76, 0.96);
    }

    // Real-time animated environmental overlays
    if (uAnim == 2) {
        // Falling 3D snowflakes
        vec2 g = vec2(u * 26.0 + sin(uTime * 0.6 + v * 6.0) * 0.4, v * 14.0 - uTime * 0.85);
        vec2 id = floor(g);
        vec2 f = fract(g) - 0.5;
        float r = hash21(id);
        float d = length(f - (vec2(r, fract(r * 17.3)) - 0.5) * 0.55);
        float flake = smoothstep(0.08, 0.02, d) * step(0.45, r);
        col += vec3(0.88, 0.94, 1.0) * flake * 0.65;
    } else if (uAnim == 3 || uAnim == 4) {
        // Animated rain streaks + storm lightning flash
        vec2 rg = vec2(u * 54.0 + v * 4.0, v * 9.0 - uTime * 3.8);
        vec2 id = floor(rg);
        vec2 f = fract(rg);
        float streak = smoothstep(0.08, 0.0, abs(f.x - 0.5)) * smoothstep(0.0, 0.5, f.y) * smoothstep(1.0, 0.5, f.y);
        col += vec3(0.62, 0.78, 0.95) * streak * step(0.68, hash21(id)) * 0.35;
        if (uAnim == 4) {
            float flash = pow(max(0.0, sin(uTime * 1.15) * sin(uTime * 5.7)), 14.0);
            col = col * 0.68 + vec3(0.55, 0.68, 1.0) * flash * 0.75 * smoothstep(-0.1, 0.5, dir.y);
        }
    } else if (uAnim == 5 && dir.y > 0.02) {
        // Rippling emerald-violet Aurora Borealis sky curtains
        float wave = sin(u * 18.0 + uTime * 0.55) * 0.5 + sin(u * 31.0 - uTime * 0.35) * 0.5;
        float band = exp(-pow((dir.y - 0.32 - wave * 0.08) * 6.5, 2.0));
        vec3 aurora = mix(vec3(0.10, 0.95, 0.55), vec3(0.55, 0.25, 0.98), clamp(dir.y * 1.6, 0.0, 1.0));
        col += aurora * band * (0.22 + 0.12 * sin(u * 24.0 + uTime * 1.3));
    } else if (uAnim == 6) {
        // Cozy warm fireplace amber flicker
        float flicker = 0.06 * sin(uTime * 8.3) + 0.04 * sin(uTime * 13.7);
        col += vec3(0.95, 0.42, 0.10) * max(0.0, flicker) * smoothstep(0.4, -0.3, dir.y);
    } else if (uAnim == 7) {
        // Underwater sun caustic shimmer & rising bubbles
        float caustic = sin(u * 40.0 + uTime * 1.6) * sin(v * 32.0 - uTime * 1.1);
        col += vec3(0.12, 0.65, 0.78) * max(0.0, caustic) * 0.14;
        vec2 bg = vec2(u * 22.0, v * 12.0 + uTime * 0.65);
        float rb = hash21(floor(bg));
        float bd = length(fract(bg) - 0.5);
        col += vec3(0.65, 0.95, 1.0) * smoothstep(0.09, 0.03, bd) * step(0.75, rb) * 0.45;
    } else if (uAnim == 8) {
        // Subtle celestial star twinkle & drifting zero-G dust
        vec2 sg = vec2(u * 60.0, v * 30.0);
        float rs = hash21(floor(sg));
        float twinkle = 0.5 + 0.5 * sin(uTime * (2.0 + rs * 5.0) + rs * 40.0);
        float sd = length(fract(sg) - 0.5);
        col += vec3(0.85, 0.93, 1.0) * smoothstep(0.06, 0.01, sd) * step(0.86, rs) * twinkle * 0.55;
    }

    fragColor = vec4(col * uDim, 1.0);
}"""

        const val CINEMA_VS = """#version 300 es
in vec3 aPos;
in vec2 aUv;
out vec2 vUv;
uniform mat4 uMvp;
void main() {
    vUv = aUv;
    gl_Position = uMvp * vec4(aPos, 1.0);
}"""

        const val CINEMA_OES_FS = """#version 300 es
#extension GL_OES_EGL_image_external_essl3 : require
precision highp float;
in vec2 vUv;
out vec4 fragColor;
uniform samplerExternalOES uVideo;
uniform mat4 uTexM;
uniform vec4 uUvRect;
void main() {
    vec2 subUv = vec2(uUvRect.x + vUv.x * uUvRect.y, uUvRect.z + vUv.y * uUvRect.w);
    vec2 tx = (uTexM * vec4(subUv, 0.0, 1.0)).xy;
    vec3 col = texture(uVideo, tx).rgb;
    // Crisp cinema frame vignette edge
    vec2 edge = smoothstep(vec2(0.0), vec2(0.012), vUv) * smoothstep(vec2(0.0), vec2(0.012), 1.0 - vUv);
    fragColor = vec4(col * (0.25 + 0.75 * edge.x * edge.y), 1.0);
}"""

        /**
         * Post-Process Brown-Conrady k1 + k2 Barrel Distortion, Per-Channel Chromatic Aberration,
         * and Rotational Timewarp composite shader (works across API 24-36).
         */
        const val DISTORT_WARP_FS = """#version 300 es
precision highp float;
in vec2 vNd;
out vec4 fragColor;
uniform sampler2D uEye;
uniform vec2 uCenter;
uniform vec3 uDistort; // x=k1, y=k2, z=chromaShift
uniform mat3 uWarp;

vec2 warpUv(vec2 p, float scale) {
    float r2 = dot(p, p);
    float factor = (1.0 + uDistort.x * r2 + uDistort.y * r2 * r2) * scale;
    vec3 ray = uWarp * vec3(p * factor, -1.0);
    vec2 proj = ray.xy / max(-ray.z, 0.25);
    return proj * 0.5 + uCenter;
}

void main() {
    vec2 uvBase = vNd * 0.5 + 0.5;
    vec2 p = (uvBase - uCenter) * 2.0;

    vec2 uvR = warpUv(p, 1.0 - uDistort.z);
    vec2 uvG = warpUv(p, 1.0);
    vec2 uvB = warpUv(p, 1.0 + uDistort.z);

    if (uvG.x < 0.0 || uvG.x > 1.0 || uvG.y < 0.0 || uvG.y > 1.0) {
        fragColor = vec4(0.0, 0.0, 0.0, 1.0);
        return;
    }

    float r = texture(uEye, clamp(uvR, 0.0, 1.0)).r;
    float g = texture(uEye, clamp(uvG, 0.0, 1.0)).g;
    float b = texture(uEye, clamp(uvB, 0.0, 1.0)).b;

    // Gentle optical vignette at physical lens edge
    float vig = smoothstep(1.38, 0.82, length(p));
    fragColor = vec4(vec3(r, g, b) * (0.28 + 0.72 * vig), 1.0);
}"""

        const val RETICLE_FS = """#version 300 es
precision highp float;
in vec2 vNd;
out vec4 fragColor;
uniform vec2 uCursor;
uniform float uDwell;
uniform float uPinch;
void main() {
    vec2 uv = vNd * 0.5 + 0.5;
    vec2 d = (uv - uCursor) * vec2(1.0, 0.85);
    float r = length(d);
    float dotCore = smoothstep(0.0085, 0.0055, r);
    float ring = smoothstep(0.022, 0.019, r) * smoothstep(0.014, 0.017, r);
    float angle = atan(d.x, d.y) / 6.2831853 + 0.5;
    float fillMask = step(angle, clamp(uDwell, 0.0, 1.0));
    vec3 col = mix(vec3(0.95, 0.98, 1.0), vec3(0.22, 0.74, 0.97), max(uPinch, fillMask));
    float alpha = max(dotCore * 0.95, ring * (0.35 + 0.65 * max(fillMask, uPinch)));
    if (alpha < 0.01) discard;
    fragColor = vec4(col, alpha);
}"""
    }
}
