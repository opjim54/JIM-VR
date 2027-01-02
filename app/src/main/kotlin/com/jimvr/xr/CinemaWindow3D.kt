package com.jimvr.xr

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Shader
import android.graphics.SurfaceTexture
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.net.Uri
import android.util.Log
import android.view.Surface
import java.util.concurrent.atomic.AtomicBoolean

/**
 * ZERO-SHIZUKU Giant 3D Cinema Screen backed by hardware-accelerated Android MediaPlayer -> SurfaceTexture!
 * Plays local videos or streams right inside the Animated Luxury Cinema Hall with -10s / Play / Pause / +10s / Dim controls.
 */
class CinemaWindow3D(private val context: Context) : Window3D() {
    private val st = SurfaceTexture(tex)
    private val surface = Surface(st)
    private val frameReady = AtomicBoolean()
    private var player: MediaPlayer? = null

    @Volatile var isPlaying = false; private set
    @Volatile var durationMs = 0; private set
    @Volatile var positionMs = 0; private set
    @Volatile var mediaLoaded = false; private set
    @Volatile var mediaName = "JIM-VR Luxury Cinema"; private set
    @Volatile var videoResolutionLabel = "HD"; private set
    @Volatile var playbackSpeed = 1.0f; private set

    override val title: String get() = mediaName

    init {
        pixelW = 1280
        pixelH = 720
        st.setDefaultBufferSize(pixelW, pixelH)
        st.setOnFrameAvailableListener { frameReady.set(true) }
        drawWelcomeCurtain()
    }

    /** Paints a crisp Luxury Cinema welcome screen before the user picks a local video. */
    private fun drawWelcomeCurtain() {
        runCatching {
            val c: Canvas = surface.lockCanvas(null)
            try {
                val bg = Paint().apply {
                    shader = LinearGradient(0f, 0f, 0f, pixelH.toFloat(), 0xFF0E172A.toInt(), 0xFF04070E.toInt(), Shader.TileMode.CLAMP)
                }
                c.drawRect(0f, 0f, pixelW.toFloat(), pixelH.toFloat(), bg)
                val border = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = 0xFFF59E0B.toInt(); style = Paint.Style.STROKE; strokeWidth = 5f
                }
                c.drawRect(36f, 36f, pixelW - 36f, pixelH - 36f, border)
                val titleP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.WHITE; textSize = 72f; textAlign = Paint.Align.CENTER; isFakeBoldText = true
                }
                val subP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = 0xFFCBD5E1.toInt(); textSize = 36f; textAlign = Paint.Align.CENTER
                }
                val hintP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = 0xFF38BDF8.toInt(); textSize = 32f; textAlign = Paint.Align.CENTER
                }
                c.drawText("JIM-VR LUXURY CINEMA", pixelW / 2f, pixelH * 0.40f, titleP)
                c.drawText("Giant 3D Theater · Dynamic Hall Lighting", pixelW / 2f, pixelH * 0.52f, subP)
                c.drawText("Tap 'Pick Video' below to play any movie from your phone  •  Or tap YouTube", pixelW / 2f, pixelH * 0.65f, hintP)
            } finally {
                surface.unlockCanvasAndPost(c)
            }
            frameReady.set(true)
        }
    }

    fun openVideoUri(uri: Uri, displayLabel: String = "Local Movie") {
        releasePlayer()
        mediaName = displayLabel
        try {
            val mp = MediaPlayer().apply {
                setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_MOVIE)
                        .build()
                )
                setDataSource(context, uri)
                setSurface(surface)
                isLooping = true
                setOnPreparedListener { p ->
                    durationMs = p.duration.coerceAtLeast(0)
                    mediaLoaded = true
                    p.start()
                    this@CinemaWindow3D.isPlaying = true
                }
                setOnVideoSizeChangedListener { _, w, h ->
                    if (w > 0 && h > 0) {
                        videoResolutionLabel = "${w}×${h}"
                        // Preserve native source resolution up to 3840x2160 (no forced 720p downscale!)
                        val maxH = h.coerceIn(360, 2160)
                        val maxW = w.coerceIn(360, 3840)
                        st.setDefaultBufferSize(maxW, maxH)
                        val ratio = (w.toFloat() / h).coerceIn(0.6f, 2.35f)
                        pixelH = maxH
                        pixelW = (((maxH * ratio).toInt() / 2) * 2).coerceIn(360, 3840)
                    }
                }
                setOnErrorListener { _, what, extra ->
                    Log.e("JIM-VR", "Cinema player error $what/$extra")
                    this@CinemaWindow3D.isPlaying = false
                    true
                }
                prepareAsync()
            }
            player = mp
        } catch (e: Throwable) {
            Log.e("JIM-VR", "openVideoUri", e)
        }
    }

    fun togglePlayPause() {
        val p = player ?: return
        runCatching {
            if (p.isPlaying) { p.pause(); isPlaying = false }
            else { p.start(); isPlaying = true }
        }
    }

    fun seekDeltaMs(deltaMs: Int) {
        val p = player ?: return
        runCatching {
            val target = (p.currentPosition + deltaMs).coerceIn(0, p.duration.coerceAtLeast(0))
            p.seekTo(target)
            positionMs = target
        }
    }

    fun setSpeed(speed: Float) {
        val clamped = speed.coerceIn(0.5f, 2.0f)
        playbackSpeed = clamped
        val p = player ?: return
        runCatching {
            val params = p.playbackParams
            params.speed = clamped
            p.playbackParams = params
            if (!isPlaying) {
                p.pause()
            }
        }
    }

    fun pause() {
        runCatching { player?.let { if (it.isPlaying) { it.pause(); isPlaying = false } } }
    }

    fun resume() {
        runCatching { player?.let { if (mediaLoaded && !it.isPlaying) { it.start(); isPlaying = true } } }
    }

    override fun updateTexture() {
        if (frameReady.getAndSet(false)) {
            runCatching {
                st.updateTexImage()
                st.getTransformMatrix(texMatrix)
                hasFrame = true
            }
        }
        player?.let { p ->
            if (mediaLoaded) runCatching { positionMs = p.currentPosition }
        }
    }

    override fun resizeTo(widthM: Float, heightM: Float) {
        size = (widthM / (pixelW * METERS_PER_PX)).coerceIn(0.6f, 2.8f)
    }

    private fun releasePlayer() {
        val p = player
        player = null
        mediaLoaded = false
        isPlaying = false
        if (p != null) {
            runCatching { p.stop() }
            runCatching { p.setSurface(null) }
            runCatching { p.release() }
        }
    }

    override fun releaseTexture() {
        closed = true
        releasePlayer()
        runCatching { surface.release() }
        runCatching { st.release() }
        super.releaseTexture()
    }
}
