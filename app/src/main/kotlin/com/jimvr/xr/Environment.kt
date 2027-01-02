package com.jimvr.xr

import android.content.res.AssetManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.SurfaceTexture
import android.opengl.GLES11Ext
import android.opengl.GLES30.*
import android.opengl.GLUtils
import android.opengl.Matrix
import android.util.Log
import android.view.Surface
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.acos
import kotlin.math.asin
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin

data class PlaceEntry(
    val id: String,
    val nameEn: String,
    val nameBn: String,
    val animMode: Int,
)

/**
 * Photorealistic Animated 360° Environments + Real-World Camera Passthrough + Animated Luxury Cinema Hall.
 * All 26 high-res 2048x1024 WebP environments load directly with real GPU atmospheric animations & instant switching!
 */
class Environment(private val drawQuad: () -> Unit, private val assets: AssetManager? = null) {
    private val sky = Program(Shaders.SCREEN_V, Shaders.SKY_F)
    private val videoSphere = runCatching { Program(Shaders.SCREEN_V, Shaders.VIDEO_SPHERE_F) }.getOrNull()
    private val panoW = if (Gl.maxTextureSize() >= 4096) 4096 else 2048
    private val panoH = panoW / 2
    private var pano: Target? = null
    private var cameraTex = 0
    private var cameraSize = 0 to 0

    // Immersive 360° / 180° Live VR Video Sphere (for Cinema local VR movies & YouTube/Browser VR videos!)
    var videoSphereTex = 0
    var videoSphereMatrix: FloatArray? = null
    /** 0 = off, 1 = 360° full sphere, 2 = 180° VR180 dome */
    var videoSphereMode = 0
    /** 0 = Mono, 1 = Side-by-Side (SBS), 2 = Top-Bottom (TB) */
    var videoStereoMode = 0
    var videoZoom = 1.0f
    var brightness = 1.0f
    var sharpness = 0.45f
    var comfortVignette = 0f
    val flashDir = floatArrayOf(0f, 0f, -1f)
    var speedLines = 0f
    private var loadedPanoW = 2048
    private var loadedPanoH = 1024

    private val camBlit = runCatching { Program(Shaders.SCREEN_V, Shaders.CAM_F) }.getOrNull()
    private var camExtTex = 0
    private var camSurfaceTexture: SurfaceTexture? = null
    private var camSurface: Surface? = null
    private var camTarget: Target? = null
    private var camBufW = 0
    private var camBufH = 0
    private val camFrame = AtomicBoolean(false)
    private val camMatrix = FloatArray(16)
    private val camRot = FloatArray(4)
    private var camMips = 0
    private var camAgeOffset = 0L
    private var camAgeCal = false
    private val camHead = FloatArray(16).also { Matrix.setIdentityM(it, 0) }
    private var camHeadValid = false
    private val camRel = FloatArray(16).also { Matrix.setIdentityM(it, 0) }
    private val camRelT = FloatArray(16)
    var cameraPoses: PoseHistory? = null

    private var shown = -1
    private var wanted = DEFAULT
    var fade = 0f
        private set
    private var panoKind = -1
    var dim = 0f
    private var dimNow = 0f
    var cinemaGlow = 0f
    var overrideAnimMode: Int? = null
    private var elapsedTime = 0f
    private val shade get() = fade * (1f - 0.78f * dimNow)

    private val roomPainter = runCatching { Program(Shaders.SCREEN_V, Shaders.ROOM_F) }.getOrNull()
    private val livePainter = runCatching { Program(Shaders.LIVE_V, Shaders.LIVE_F) }.getOrNull()
    private var liveTexture = 0
    private var roomPano: Target? = null
    private var roomFrames = 0
    private var paintTick = 0
    private val live = FloatArray(16)
    private val lens = FloatArray(4)

    val realWorld get() = shown == CAMERA
    val isCamera get() = shown == CAMERA && roomPano == null
    val currentKind get() = wanted
    val texture
        get() = when {
            shown == CAMERA -> roomPano?.tex ?: camTarget?.tex ?: cameraTex
            else -> pano?.tex ?: 0
        }

    fun select(kind: Int) {
        wanted = if (isValid(kind)) kind else DEFAULT
    }

    /** Instantly switches surroundings without waiting for slow fade-out when user picks a Place or Cinema. */
    fun selectInstant(kind: Int) {
        wanted = if (isValid(kind)) kind else DEFAULT
        if (wanted != CAMERA) {
            if (loadPhoto(wanted)) {
                shown = wanted
                fade = 1f
            }
        }
    }

    fun thumbnail(kind: Int): Int {
        val place = placeFor(kind) ?: return 0
        glBindFramebuffer(GL_FRAMEBUFFER, 0)
        val bmp = runCatching { assets?.open("previews/${place.id}.jpg")?.use { BitmapFactory.decodeStream(it) } }
            .onFailure { Log.e("JIM-VR", "thumb ${place.id}", it) }.getOrNull() ?: return 0
        return Gl.texture(bmp).also { bmp.recycle() }
    }

    fun update(dt: Float) {
        elapsedTime += dt
        if (shown != wanted) {
            fade = (fade - dt * 5.5f).coerceAtLeast(0f)
            if (fade > 0f) return
            if (wanted == CAMERA) {
                if (roomPano == null && camTarget == null && cameraTex == 0) return
                shown = CAMERA
                return
            }
            if (loadPhoto(wanted)) shown = wanted
        } else {
            fade = (fade + dt * 3.5f).coerceAtMost(1f)
        }
        dimNow += (dim - dimNow) * (1f - kotlin.math.exp(-dt * 4f))
    }

    private fun loadPhoto(kind: Int): Boolean {
        if (panoKind == kind) return true
        val place = placeFor(kind) ?: return false
        panoKind = -1
        glBindFramebuffer(GL_FRAMEBUFFER, 0)
        val bmp = runCatching {
            assets?.open("environments/${place.id}.webp")?.use { BitmapFactory.decodeStream(it) }
        }.onFailure { Log.e("JIM-VR", "env ${place.id}", it) }.getOrNull()
        if (bmp == null) {
            val target = pano ?: Target(panoW, panoH, mipmaps = true, repeat = true).also { pano = it }
            loadedPanoW = target.width; loadedPanoH = target.height
            target.bind()
            glDisable(GL_SCISSOR_TEST)
            glDisable(GL_BLEND)
            glClearColor(0.05f, 0.08f, 0.14f, 1f)
            glClear(GL_COLOR_BUFFER_BIT)
            glBindFramebuffer(GL_FRAMEBUFFER, 0)
            glEnable(GL_BLEND)
            Gl.bind(0, target.tex)
            glGenerateMipmap(GL_TEXTURE_2D)
        } else {
            // Preserve native source resolution up to GPU max texture cap (no artificial upscaling blur!).
            val srcW = bmp.width.coerceAtLeast(512).coerceAtMost(panoW)
            val srcH = bmp.height.coerceAtLeast(256).coerceAtMost(panoH)
            val full = if (bmp.width == srcW && bmp.height == srcH) bmp
            else Bitmap.createScaledBitmap(bmp, srcW, srcH, true).also { if (it !== bmp) bmp.recycle() }
            val existing = pano
            val target = if (existing != null && existing.width == srcW && existing.height == srcH) existing
            else {
                existing?.release()
                Target(srcW, srcH, mipmaps = true, repeat = true).also { pano = it }
            }
            loadedPanoW = srcW; loadedPanoH = srcH
            Gl.bind(0, target.tex)
            GLUtils.texSubImage2D(GL_TEXTURE_2D, 0, 0, 0, full)
            Gl.applyAnisotropy(target.tex)
            full.recycle()
            glGenerateMipmap(GL_TEXTURE_2D)
        }
        panoKind = kind
        return true
    }

    fun pauseVideo() = Unit
    fun resumeVideo() = Unit

    fun dropRoom() {
        roomPano = null
    }

    fun paintRoom(room: Room, motion: Float) {
        if (shown != CAMERA && wanted != CAMERA) return
        val rp = roomPainter ?: return
        val target = roomPano ?: Target(PANO_W, PANO_H, mipmaps = true, repeat = true).also {
            roomPano = it
            it.bind()
            glClearColor(0f, 0f, 0f, 0f)
            glClear(GL_COLOR_BUFFER_BIT)
        }
        room.cameraRotation.copyInto(live)
        room.lens.copyInto(lens)
        liveTexture = room.texture
        if (motion > 0.25f || paintTick++ % 2 != 0) {
            glBindFramebuffer(GL_FRAMEBUFFER, 0)
            return
        }
        target.bind()
        rp.use()
        Gl.bind(0, room.texture, GLES11Ext.GL_TEXTURE_EXTERNAL_OES)
        glUniform1i(rp["uTex"], 0)
        glUniformMatrix4fv(rp["uLive"], 1, false, live, 0)
        glUniform4fv(rp["uLens"], 1, lens, 0)
        glEnable(GL_BLEND)
        glBlendFunc(GL_ONE, GL_ONE_MINUS_SRC_ALPHA)
        glEnable(GL_SCISSOR_TEST)
        val pitch = asin((-live[9]).coerceIn(-1f, 1f))
        val yaw = atan2(-live[8], live[10])
        val half = 0.80f
        val y0 = (((pitch - half) / PI + 0.5) * PANO_H).toInt().coerceIn(0, PANO_H)
        val y1 = (((pitch + half) / PI + 0.5) * PANO_H).toInt().coerceIn(0, PANO_H)
        if (abs(pitch) > 0.6f) {
            glScissor(0, y0, PANO_W, y1 - y0)
            drawQuad()
        } else {
            val w = (half / cos(pitch + if (pitch > 0) 0.5f else -0.5f) / PI * PANO_W).toInt().coerceAtMost(PANO_W)
            val x0 = ((yaw / (2 * PI) + 0.5) * PANO_W).toInt() - w / 2
            for (shift in intArrayOf(-PANO_W, 0, PANO_W)) {
                val a = (x0 + shift).coerceIn(0, PANO_W)
                val c = (x0 + shift + w).coerceIn(0, PANO_W)
                if (c <= a) continue
                glScissor(a, y0, c - a, y1 - y0)
                drawQuad()
            }
        }
        glDisable(GL_SCISSOR_TEST)
        glBindFramebuffer(GL_FRAMEBUFFER, 0)
        if (shown == CAMERA && roomFrames++ % 120 == 0) {
            Gl.bind(0, target.tex)
            glGenerateMipmap(GL_TEXTURE_2D)
        }
    }

    private val handPainter = runCatching { Program(Shaders.SCREEN_V, Shaders.HAND_F) }.getOrNull()
    private var handTarget: Target? = null
    private val pbo = IntArray(2)
    private val fences = LongArray(2)
    private var pboNext = 0
    private var pboSize = 0

    fun startHands(room: Room, w: Int, h: Int, flip: Boolean) {
        val painter = handPainter ?: return
        if (fences[pboNext] != 0L) return
        val target = handTarget?.takeIf { it.width == w && it.height == h } ?: Target(w, h).also { handTarget?.release(); handTarget = it }
        if (pbo[0] == 0 || pboSize != w * h * 4) {
            if (pbo[0] != 0) glDeleteBuffers(2, pbo, 0)
            glGenBuffers(2, pbo, 0)
            pboSize = w * h * 4
            for (id in pbo) {
                glBindBuffer(GL_PIXEL_PACK_BUFFER, id)
                glBufferData(GL_PIXEL_PACK_BUFFER, pboSize, null, GL_STREAM_READ)
            }
        }
        target.bind()
        glDisable(GL_BLEND)
        painter.use()
        Gl.bind(0, room.texture, GLES11Ext.GL_TEXTURE_EXTERNAL_OES)
        glUniform1i(painter["uTex"], 0)
        glUniform1i(painter["uFlip"], if (flip) 1 else 0)
        drawQuad()
        glBindBuffer(GL_PIXEL_PACK_BUFFER, pbo[pboNext])
        glReadPixels(0, 0, w, h, GL_RGBA, GL_UNSIGNED_BYTE, 0)
        glBindBuffer(GL_PIXEL_PACK_BUFFER, 0)
        fences[pboNext] = glFenceSync(GL_SYNC_GPU_COMMANDS_COMPLETE, 0)
        pboNext = 1 - pboNext
        glBindFramebuffer(GL_FRAMEBUFFER, 0)
        glEnable(GL_BLEND)
    }

    fun takeHands(out: () -> java.nio.ByteBuffer?): Boolean {
        for (k in 0..1) {
            val i = (pboNext + k) % 2
            val f = fences[i]
            if (f == 0L) continue
            val state = glClientWaitSync(f, 0, 0)
            if (state != GL_ALREADY_SIGNALED && state != GL_CONDITION_SATISFIED) continue
            glDeleteSync(f)
            fences[i] = 0L
            val buffer = out() ?: return false
            glBindBuffer(GL_PIXEL_PACK_BUFFER, pbo[i])
            val mapped = glMapBufferRange(GL_PIXEL_PACK_BUFFER, 0, pboSize, GL_MAP_READ_BIT) as? java.nio.ByteBuffer
            val ok = mapped != null
            if (mapped != null) {
                buffer.clear(); buffer.put(mapped); buffer.flip()
            }
            glUnmapBuffer(GL_PIXEL_PACK_BUFFER)
            glBindBuffer(GL_PIXEL_PACK_BUFFER, 0)
            return ok
        }
        return false
    }

    fun uploadCamera(bitmap: Bitmap) {
        camTarget?.release()
        camTarget = null
        camHeadValid = false
        Matrix.setIdentityM(camRel, 0)
        val size = bitmap.width to bitmap.height
        if (cameraTex == 0 || size != cameraSize) {
            if (cameraTex != 0) Gl.delete(cameraTex)
            cameraTex = Gl.texture(bitmap)
            cameraSize = size
        } else {
            Gl.bind(0, cameraTex)
            GLUtils.texSubImage2D(GL_TEXTURE_2D, 0, 0, 0, bitmap)
            glGenerateMipmap(GL_TEXTURE_2D)
        }
    }

    val cameraPreviewSupported: Boolean get() = camBlit != null

    fun openCameraSurface(width: Int, height: Int): Surface? {
        if (camBlit == null || width <= 0 || height <= 0) return null
        closeCameraSurface(null)
        return try {
            camExtTex = Gl.externalTexture()
            val st = SurfaceTexture(camExtTex)
            st.setDefaultBufferSize(width, height)
            camFrame.set(false)
            st.setOnFrameAvailableListener { camFrame.set(true) }
            camSurfaceTexture = st
            camBufW = width; camBufH = height
            Surface(st).also { camSurface = it }
        } catch (e: Exception) {
            closeCameraSurface(null); null
        }
    }

    fun closeCameraSurface(surface: Surface?) {
        val open = camSurface ?: return
        if (surface != null && surface !== open) return
        camSurface = null
        runCatching { open.release() }
        val st = camSurfaceTexture
        camSurfaceTexture = null
        runCatching { st?.setOnFrameAvailableListener(null); st?.release() }
        if (camExtTex != 0) Gl.delete(camExtTex)
        camExtTex = 0
        camFrame.set(false)
        camHeadValid = false
        Matrix.setIdentityM(camRel, 0)
    }

    fun blitCamera(rotation: Int): Boolean {
        val st = camSurfaceTexture ?: return false
        val blit = camBlit ?: return false
        if (!camFrame.getAndSet(false)) return false
        return try {
            Gl.bind(0, camExtTex, GLES11Ext.GL_TEXTURE_EXTERNAL_OES)
            st.updateTexImage()
            st.getTransformMatrix(camMatrix)
            val nowNs = android.os.SystemClock.elapsedRealtimeNanos()
            if (!camAgeCal) {
                camAgeCal = true
                val raw = nowNs - st.timestamp
                camAgeOffset = if (raw in 0..2_000_000_000L) 0L else raw
            }
            val poses = cameraPoses
            camHeadValid = poses != null && poses.at(st.timestamp + camAgeOffset, camHead)
            val display = when (rotation) {
                Surface.ROTATION_90 -> 90; Surface.ROTATION_180 -> 180; Surface.ROTATION_270 -> 270; else -> 0
            }
            val net = (matrixRotation(camMatrix) - display + 360) % 360
            val side = net == 90 || net == 270
            val tw = if (side) camBufH else camBufW
            val th = if (side) camBufW else camBufH
            val target = camTarget?.takeIf { it.width == tw && it.height == th } ?: run {
                camTarget?.release()
                Target(tw, th, mipmaps = true).also { camTarget = it }
            }
            val rad = Math.toRadians(display.toDouble())
            val c = cos(rad).toFloat(); val s = sin(rad).toFloat()
            camRot[0] = c; camRot[1] = -s; camRot[2] = s; camRot[3] = c
            target.bind()
            glDisable(GL_BLEND); glDisable(GL_SCISSOR_TEST)
            blit.use()
            glUniform1i(blit["uTex"], 0)
            glUniformMatrix4fv(blit["uTexM"], 1, false, camMatrix, 0)
            glUniformMatrix2fv(blit["uRot"], 1, false, camRot, 0)
            drawQuad()
            glBindFramebuffer(GL_FRAMEBUFFER, 0)
            glEnable(GL_BLEND)
            if (camMips++ % 16 == 0) {
                Gl.bind(0, target.tex)
                glGenerateMipmap(GL_TEXTURE_2D)
            }
            if (cameraTex != 0) { Gl.delete(cameraTex); cameraTex = 0; cameraSize = 0 to 0 }
            true
        } catch (_: RuntimeException) { false }
    }

    fun cameraWarp(head: FloatArray) {
        if (!camHeadValid) { Matrix.setIdentityM(camRel, 0); return }
        Matrix.transposeM(camRelT, 0, camHead, 0)
        Matrix.multiplyMM(camRel, 0, camRelT, 0, head, 0)
        val tr = camRel[0] + camRel[5] + camRel[10]
        if (acos(((tr - 1f) * 0.5f).coerceIn(-1f, 1f)) > MAX_WARP) Matrix.setIdentityM(camRel, 0)
    }

    private fun matrixRotation(m: FloatArray): Int {
        val x = m[4]; val y = m[5]
        return if (abs(y) >= abs(x)) (if (y >= 0f) 0 else 180) else (if (x >= 0f) 90 else 270)
    }

    fun draw(head: FloatArray, tan: FloatArray, viewProj: FloatArray, eye: FloatArray, eyeIndex: Int = 0) {
        glDisable(GL_BLEND)
        glDisable(GL_DEPTH_TEST)

        // Live Immersive 360° / 180° Monoscopic & Stereoscopic (SBS / TB) VR Video Sphere Projection
        if (videoSphereMode != 0 && videoSphereTex != 0 && videoSphere != null) {
            videoSphere.use()
            Gl.bind(0, videoSphereTex, GLES11Ext.GL_TEXTURE_EXTERNAL_OES)
            glUniform1i(videoSphere["uTex"], 0)
            glUniformMatrix4fv(videoSphere["uHead"], 1, false, head, 0)
            glUniformMatrix4fv(videoSphere["uTexM"], 1, false, videoSphereMatrix ?: IDENTITY, 0)
            glUniform4fv(videoSphere["uTan"], 1, tan, 0)
            glUniform1i(videoSphere["uMode180"], if (videoSphereMode == 2) 1 else 0)
            glUniform1i(videoSphere["uStereoMode"], videoStereoMode)
            glUniform1i(videoSphere["uEyeIndex"], eyeIndex)
            glUniform1f(videoSphere["uZoom"], videoZoom)
            glUniform1f(videoSphere["uBrightness"], brightness)
            glUniform1f(videoSphere["uFade"], 1f)
            drawQuad()
            glEnable(GL_BLEND)
            return
        }

        sky.use()
        Gl.bind(0, texture)
        glUniform1i(sky["uEnv"], 0)
        glUniformMatrix4fv(sky["uHead"], 1, false, head, 0)
        glUniform4fv(sky["uTan"], 1, tan, 0)
        glUniform1f(sky["uFade"], shade)
        glUniform1i(sky["uCamera"], if (isCamera) 1 else if (realWorld) 2 else 0)
        glUniform2f(sky["uCamTan"], CAM_TAN_X, CAM_TAN_Y)
        glUniformMatrix4fv(sky["uCamRel"], 1, false, if (camHeadValid) camRel else IDENTITY, 0)
        glUniform1f(sky["uTime"], elapsedTime)
        val anim = overrideAnimMode ?: placeFor(shown)?.animMode ?: Shaders.ANIM_NONE
        glUniform1i(sky["uAnimMode"], anim)
        glUniform1f(sky["uCinemaGlow"], cinemaGlow)
        glUniform2f(sky["uEnvInvSize"], 1f / loadedPanoW, 1f / loadedPanoH)
        glUniform3fv(sky["uFlashDir"], 1, flashDir, 0)
        glUniform1f(sky["uSpeedLines"], speedLines)
        glUniform1f(sky["uSharpness"], if (loadedPanoW >= 3840) sharpness * 0.85f else sharpness * 0.55f)
        glUniform1f(sky["uBrightness"], brightness)
        glUniform1f(sky["uComfortVignette"], comfortVignette)
        drawQuad()
        glEnable(GL_BLEND)
        if (shown == CAMERA && roomPano != null && livePainter != null) {
            glBlendFuncSeparate(GL_SRC_ALPHA, GL_ONE_MINUS_SRC_ALPHA, GL_ONE, GL_ONE_MINUS_SRC_ALPHA)
            livePainter.use()
            Gl.bind(0, liveTexture, GLES11Ext.GL_TEXTURE_EXTERNAL_OES)
            glUniform1i(livePainter["uTex"], 0)
            glUniformMatrix4fv(livePainter["uViewProj"], 1, false, viewProj, 0)
            glUniform3fv(livePainter["uEye"], 1, eye, 0)
            glUniformMatrix4fv(livePainter["uLive"], 1, false, live, 0)
            glUniform4fv(livePainter["uLens"], 1, lens, 0)
            glUniform1f(livePainter["uFade"], shade)
            drawQuad()
        }
    }

    companion object {
        const val CAMERA = 3
        const val PHOTO_BASE = 4

        /** All 31 photorealistic 360° HD animated worlds (including 4K Cinema with Real People, 3 VR Horror worlds, Neon Dojo & Bowling Hall!). */
        val PLACES = listOf(
            PlaceEntry("mountain_valley", "Sunrise Valley", "সূর্যোদয় পাহাড়", Shaders.ANIM_NONE),
            PlaceEntry("night_sky", "Starry Night", "তারা ভরা রাত", Shaders.ANIM_STARS),
            PlaceEntry("aurora_borealis", "Aurora Sky", "অরোরা আকাশ", Shaders.ANIM_AURORA),
            PlaceEntry("luxury_cinema", "IMAX Cinema", "লাক্সারি সিনেমা", Shaders.ANIM_CINEMA),
            PlaceEntry("neon_dojo", "Neon Dojo", "নিয়ন ডোজো", Shaders.ANIM_LANTERNS),
            PlaceEntry("bowling_alley", "Cosmic Bowling", "বোলিং হল", Shaders.ANIM_NONE),
            PlaceEntry("horror_asylum", "Haunted Asylum", "ভৌতিক হাসপাতাল", Shaders.ANIM_HORROR_ASYLUM),
            PlaceEntry("horror_mansion", "Haunted Mansion", "ভৌতিক প্রাসাদ", Shaders.ANIM_HORROR_MANSION),
            PlaceEntry("horror_forest", "Cursed Forest", "অভিশপ্ত বন", Shaders.ANIM_HORROR_FOREST),
            PlaceEntry("sunset_beach", "Sunset Beach", "সূর্যাস্ত সৈকত", Shaders.ANIM_LANTERNS),
            PlaceEntry("tropical_beach", "Tropical Ocean", "সমুদ্র সৈকত", Shaders.ANIM_WATER),
            PlaceEntry("lakeside_cabin", "Lakeside", "হ্রদের পাড়", Shaders.ANIM_WATER),
            PlaceEntry("snow_forest", "Snow Forest", "বরফের বন", Shaders.ANIM_SNOW),
            PlaceEntry("rainy_night_room", "Rainy Room", "বৃষ্টির ঘর", Shaders.ANIM_RAIN),
            PlaceEntry("deep_space", "Deep Space", "গভীর মহাকাশ", Shaders.ANIM_STARS),
            PlaceEntry("space_station", "Orbit Station", "মহাকাশ স্টেশন", Shaders.ANIM_STARS),
            PlaceEntry("underwater_world", "Underwater", "সমুদ্রতল", Shaders.ANIM_UNDERWATER),
            PlaceEntry("cyberpunk_city", "Cyberpunk", "সাইবারপাঙ্ক", Shaders.ANIM_RAIN),
            PlaceEntry("neon_universe", "Neon Cosmos", "নিয়ন জগৎ", Shaders.ANIM_AURORA),
            PlaceEntry("japanese_garden", "Sakura Garden", "সাকুরা বাগান", Shaders.ANIM_PETALS),
            PlaceEntry("waterfall", "Waterfall", "জলপ্রপাত", Shaders.ANIM_WATER),
            PlaceEntry("thunderstorm", "Thunderstorm", "ঝড়ের রাত", Shaders.ANIM_RAIN),
            PlaceEntry("private_lounge", "Fireplace Lounge", "লাক্সারি লাউঞ্জ", Shaders.ANIM_NONE),
            PlaceEntry("rooftop_pool", "Rooftop Pool", "রুফটপ পুল", Shaders.ANIM_WATER),
            PlaceEntry("glass_house", "Glass Villa", "কাঁচের ভিলা", Shaders.ANIM_NONE),
            PlaceEntry("modern_apartment", "Sky Penthouse", "পেন্টহাউস", Shaders.ANIM_NONE),
            PlaceEntry("luxury_bedroom", "Suite Room", "লাক্সারি রুম", Shaders.ANIM_NONE),
            PlaceEntry("private_office", "Sky Office", "স্প্যাশাল অফিস", Shaders.ANIM_NONE),
            PlaceEntry("tropical_island", "Coral Island", "দ্বীপ সৈকত", Shaders.ANIM_WATER),
            PlaceEntry("desert_oasis", "Desert Dunes", "মরুভূমি", Shaders.ANIM_NONE),
            PlaceEntry("futuristic_city", "Future City", "ভবিষ্যৎ শহর", Shaders.ANIM_STARS),
        )

        val CINEMA_KIND = PHOTO_BASE + PLACES.indexOfFirst { it.id == "luxury_cinema" }
        val KOPA_KIND = PHOTO_BASE + PLACES.indexOfFirst { it.id == "neon_dojo" }
        val BOWLING_KIND = PHOTO_BASE + PLACES.indexOfFirst { it.id == "bowling_alley" }
        val COASTER_KIND = PHOTO_BASE + PLACES.indexOfFirst { it.id == "mountain_valley" }
        val HORROR_ASYLUM_KIND = PHOTO_BASE + PLACES.indexOfFirst { it.id == "horror_asylum" }
        val HORROR_MANSION_KIND = PHOTO_BASE + PLACES.indexOfFirst { it.id == "horror_mansion" }
        val HORROR_FOREST_KIND = PHOTO_BASE + PLACES.indexOfFirst { it.id == "horror_forest" }
        val SPACE_KIND = PHOTO_BASE + PLACES.indexOfFirst { it.id == "deep_space" }
        val FLIGHT_KIND = PHOTO_BASE + PLACES.indexOfFirst { it.id == "mountain_valley" }
        val ARCHERY_KIND = PHOTO_BASE + PLACES.indexOfFirst { it.id == "night_sky" }

        val MAX_KIND = PHOTO_BASE + PLACES.size - 1
        val DEFAULT = PHOTO_BASE // Sunrise Valley (matches user screenshot!)

        fun placeFor(kind: Int): PlaceEntry? = PLACES.getOrNull(kind - PHOTO_BASE)
        fun isValid(kind: Int): Boolean = kind == CAMERA || kind in PHOTO_BASE..MAX_KIND

        const val CAM_TAN_X = 0.694f
        const val CAM_TAN_Y = 0.521f
        private const val MAX_WARP = 0.5f
        private val IDENTITY = floatArrayOf(
            1f, 0f, 0f, 0f,
            0f, 1f, 0f, 0f,
            0f, 0f, 1f, 0f,
            0f, 0f, 0f, 1f,
        )
        private const val PANO_W = 2048
        private const val PANO_H = 1024
    }
}
