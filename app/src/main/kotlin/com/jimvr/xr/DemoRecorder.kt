package com.jimvr.xr

import android.content.ContentValues
import android.content.Context
import android.media.MediaCodec
import android.media.MediaCodecInfo
import android.media.MediaFormat
import android.media.MediaMuxer
import android.net.Uri
import android.opengl.EGL14
import android.opengl.EGLConfig
import android.opengl.EGLExt
import android.opengl.EGLSurface
import android.os.Build
import android.os.Environment
import android.os.ParcelFileDescriptor
import android.provider.MediaStore
import android.util.Log
import android.view.Surface
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** API 26-36 hardware GPU-to-MP4 VR session recorder saving cleanly to Movies/JIM-VR. */
class DemoRecorder private constructor(
    private val context: Context,
    private val uri: Uri?,
    private val fd: ParcelFileDescriptor?,
    val name: String,
    private val codec: MediaCodec,
    private val input: Surface,
    private val muxer: MediaMuxer,
    private val surface: EGLSurface,
) {
    private var track = -1
    @Volatile private var muxing = false
    @Volatile private var stopping = false
    private var frames = 0
    @Volatile private var encoded = 0
    private var behindSince = 0L
    private val drainer = Thread(::drain, "jimvr-encoder").apply { start() }

    fun frame(timeNs: Long, draw: () -> Unit): Boolean {
        if (!drainer.isAlive) return false
        if (frames - encoded > MAX_IN_FLIGHT) {
            val now = android.os.SystemClock.uptimeMillis()
            if (behindSince == 0L) behindSince = now
            return now - behindSince < 2000
        }
        behindSince = 0L
        val display = EGL14.eglGetCurrentDisplay()
        val context = EGL14.eglGetCurrentContext()
        val drawSurface = EGL14.eglGetCurrentSurface(EGL14.EGL_DRAW)
        val readSurface = EGL14.eglGetCurrentSurface(EGL14.EGL_READ)
        if (!EGL14.eglMakeCurrent(display, surface, surface, context)) return false
        try {
            draw()
            EGLExt.eglPresentationTimeANDROID(display, surface, timeNs)
            EGL14.eglSwapBuffers(display, surface)
            frames++
        } finally {
            EGL14.eglMakeCurrent(display, drawSurface, readSurface, context)
        }
        return true
    }

    fun stop() {
        stopping = true
        runCatching { codec.signalEndOfInputStream() }
        drainer.join(3000)
        runCatching { codec.stop() }
        runCatching { codec.release() }
        if (muxing) runCatching { muxer.stop() }.onFailure { Log.w("JIM-VR", "finalize rec", it) }
        runCatching { muxer.release() }
        runCatching { fd?.close() }
        EGL14.eglDestroySurface(EGL14.eglGetCurrentDisplay(), surface)
        input.release()
        val savedUri = uri
        if (savedUri != null && Build.VERSION.SDK_INT >= 29) {
            val resolver = context.contentResolver
            if (muxing) {
                runCatching { resolver.update(savedUri, ContentValues().apply { put(MediaStore.MediaColumns.IS_PENDING, 0) }, null, null) }
            } else {
                runCatching { resolver.delete(savedUri, null, null) }
            }
        }
        Log.i("JIM-VR", "recording finished: $frames frames -> $name")
    }

    private fun drain() {
        val info = MediaCodec.BufferInfo()
        var errors = 0
        try {
            while (true) {
                val index = try {
                    codec.dequeueOutputBuffer(info, 20_000)
                } catch (e: IllegalStateException) {
                    if (stopping || ++errors > 200) throw e
                    Thread.sleep(5)
                    continue
                }
                when {
                    index == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                        track = muxer.addTrack(codec.outputFormat)
                        muxer.start()
                        muxing = true
                    }
                    index >= 0 -> {
                        val data = codec.getOutputBuffer(index)
                        if (data != null && muxing && info.size > 0 && info.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG == 0) {
                            data.position(info.offset)
                            data.limit(info.offset + info.size)
                            muxer.writeSampleData(track, data, info)
                            encoded++
                        }
                        codec.releaseOutputBuffer(index, false)
                        if (info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM != 0) return
                    }
                }
            }
        } catch (e: Exception) {
            Log.w("JIM-VR", "encoder", e)
        }
    }

    companion object {
        const val WIDTH = 1280
        const val HEIGHT = 720
        const val FPS = 30
        private const val MAX_IN_FLIGHT = 3

        fun start(context: Context): DemoRecorder? {
            var codec: MediaCodec? = null
            var input: Surface? = null
            var uri: Uri? = null
            var fd: ParcelFileDescriptor? = null
            val resolver = context.contentResolver
            return try {
                val name = "JIM-VR-${SimpleDateFormat("yyyyMMdd-HHmmss", Locale.US).format(Date())}.mp4"
                val muxer: MediaMuxer
                if (Build.VERSION.SDK_INT >= 29) {
                    val values = ContentValues().apply {
                        put(MediaStore.MediaColumns.DISPLAY_NAME, name)
                        put(MediaStore.MediaColumns.MIME_TYPE, "video/mp4")
                        put(MediaStore.MediaColumns.RELATIVE_PATH, "Movies/JIM-VR")
                        put(MediaStore.MediaColumns.IS_PENDING, 1)
                    }
                    uri = resolver.insert(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, values) ?: error("insert failed")
                    fd = resolver.openFileDescriptor(uri, "rw") ?: error("open fd failed")
                    muxer = MediaMuxer(fd.fileDescriptor, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
                } else {
                    val dir = File(context.getExternalFilesDir(Environment.DIRECTORY_MOVIES), "JIM-VR").apply { mkdirs() }
                    muxer = MediaMuxer(File(dir, name).absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
                }
                val format = MediaFormat.createVideoFormat(MediaFormat.MIMETYPE_VIDEO_AVC, WIDTH, HEIGHT).apply {
                    setInteger(MediaFormat.KEY_COLOR_FORMAT, MediaCodecInfo.CodecCapabilities.COLOR_FormatSurface)
                    setInteger(MediaFormat.KEY_BIT_RATE, 12_000_000)
                    setInteger(MediaFormat.KEY_FRAME_RATE, FPS)
                    setInteger(MediaFormat.KEY_I_FRAME_INTERVAL, 1)
                    if (Build.VERSION.SDK_INT >= 29) setInteger(MediaFormat.KEY_MAX_B_FRAMES, 0)
                    if (Build.VERSION.SDK_INT >= 30) setInteger(MediaFormat.KEY_LATENCY, 1)
                }
                codec = MediaCodec.createEncoderByType(MediaFormat.MIMETYPE_VIDEO_AVC)
                codec.configure(format, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
                input = codec.createInputSurface()
                codec.start()
                val display = EGL14.eglGetCurrentDisplay()
                val config = currentConfig(display) ?: error("EGL config not found")
                val surface = EGL14.eglCreateWindowSurface(display, config, input, intArrayOf(EGL14.EGL_NONE), 0)
                if (surface == null || surface == EGL14.EGL_NO_SURFACE) error("encoder surface error")
                DemoRecorder(context.applicationContext, uri, fd, name, codec, input, muxer, surface)
            } catch (e: Exception) {
                Log.e("JIM-VR", "start recording failed", e)
                runCatching { fd?.close() }
                if (uri != null && Build.VERSION.SDK_INT >= 29) runCatching { resolver.delete(uri, null, null) }
                runCatching { input?.release() }
                runCatching { codec?.stop() }
                runCatching { codec?.release() }
                null
            }
        }

        private fun currentConfig(display: android.opengl.EGLDisplay): EGLConfig? {
            val id = IntArray(1)
            EGL14.eglQueryContext(display, EGL14.eglGetCurrentContext(), EGL14.EGL_CONFIG_ID, id, 0)
            val configs = arrayOfNulls<EGLConfig>(1)
            val count = IntArray(1)
            EGL14.eglChooseConfig(display, intArrayOf(EGL14.EGL_CONFIG_ID, id[0], EGL14.EGL_NONE), 0, configs, 0, 1, count, 0)
            return if (count[0] > 0) configs[0] else null
        }
    }
}
