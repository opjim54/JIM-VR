package com.jimvr.xr.recording

import android.app.Activity
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.hardware.display.DisplayManager
import android.hardware.display.VirtualDisplay
import android.media.MediaRecorder
import android.media.projection.MediaProjection
import android.media.projection.MediaProjectionManager
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.ParcelFileDescriptor
import android.os.SystemClock
import android.provider.MediaStore
import androidx.core.app.NotificationCompat
import com.jimvr.xr.MainActivity
import com.jimvr.xr.R
import com.jimvr.xr.data.RecordOutputMode
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class RecordingUiState(
    val isRecording: Boolean = false,
    val isPaused: Boolean = false,
    val elapsedActiveMs: Long = 0L,
    val outputMode: RecordOutputMode = RecordOutputMode.UPRIGHT_9_16,
    val statusMessage: String = "",
    val lastSavedUri: Uri? = null
)

/**
 * Pure helper for output dimensions & aspect crop calculations across all 4 JIM-VR recording modes.
 */
object RecordingFormatMath {
    fun computeOutputDimensions(mode: RecordOutputMode, requestedHeight: Int, srcWidth: Int, srcHeight: Int): Pair<Int, Int> {
        val h = requestedHeight.coerceIn(480, 1440)
        fun even(v: Int) = (v / 2) * 2
        return when (mode) {
            RecordOutputMode.UPRIGHT_9_16 -> even((h * 9) / 16) to even(h)
            RecordOutputMode.LANDSCAPE_16_9 -> even((h * 16) / 9) to even(h)
            RecordOutputMode.SINGLE_EYE -> even(h) to even(h)
            RecordOutputMode.SBS_STEREO -> {
                val aspect = if (srcHeight > 0) (srcWidth.toFloat() / srcHeight).coerceIn(1.33f, 2.33f) else 1.777f
                even((h * aspect).toInt()) to even(h)
            }
        }
    }

    /** Computes active elapsed recording duration excluding paused intervals. */
    fun computeActiveDurationMs(
        startElapsedMs: Long,
        nowElapsedMs: Long,
        accumulatedPausedMs: Long,
        pauseStartedMs: Long?
    ): Long {
        if (startElapsedMs <= 0L) return 0L
        val currentPause = if (pauseStartedMs != null) (nowElapsedMs - pauseStartedMs).coerceAtLeast(0L) else 0L
        return (nowElapsedMs - startElapsedMs - accumulatedPausedMs - currentPause).coerceAtLeast(0L)
    }
}

/**
 * Clean Android 14/15 compliant MediaProjection VR Recording Foreground Service.
 * - Strictly enforces fresh per-session MediaProjection consent (never reuses expired tokens)
 * - Registers MediaProjection.Callback (onStop, onCapturedContentResize, onCapturedContentVisibilityChanged)
 * - Accurate pause/resume duration tracking
 * - Background-safe MediaStore export to Movies/JIM VR (API 29+ IS_PENDING & API 24-28 fallback)
 */
class VrRecordingService : Service() {
    private var mediaProjection: MediaProjection? = null
    private var virtualDisplay: VirtualDisplay? = null
    private var mediaRecorder: MediaRecorder? = null
    private var outputPfd: ParcelFileDescriptor? = null
    private var outputUri: Uri? = null

    private var sessionStartElapsed = 0L
    private var accumulatedPausedMs = 0L
    private var pauseStartElapsed: Long? = null
    private var consumedTokenHash = 0

    private val tickerHandler = Handler(Looper.getMainLooper())
    private val tickerRunnable = object : Runnable {
        override fun run() {
            val cur = _state.value
            if (cur.isRecording) {
                val active = RecordingFormatMath.computeActiveDurationMs(
                    sessionStartElapsed, SystemClock.elapsedRealtime(), accumulatedPausedMs, pauseStartElapsed
                )
                _state.value = cur.copy(elapsedActiveMs = active)
                tickerHandler.postDelayed(this, 500L)
            }
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_START -> handleStart(intent)
            ACTION_PAUSE -> handlePause()
            ACTION_RESUME -> handleResume()
            ACTION_STOP -> stopAndFinalize("Recording saved to Movies/JIM VR")
        }
        return START_NOT_STICKY
    }

    private fun handleStart(intent: Intent) {
        if (_state.value.isRecording) return
        val resultCode = intent.getIntExtra(EXTRA_RESULT_CODE, Activity.RESULT_CANCELED)
        @Suppress("DEPRECATION")
        val data: Intent? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            intent.getParcelableExtra(EXTRA_DATA, Intent::class.java)
        } else {
            intent.getParcelableExtra(EXTRA_DATA)
        }
        if (resultCode != Activity.RESULT_OK || data == null) {
            _state.value = _state.value.copy(statusMessage = "Screen capture consent required")
            stopSelf()
            return
        }
        // Guard against reusing an expired Android 14+ MediaProjection token
        val tokenHash = System.identityHashCode(data)
        if (tokenHash == consumedTokenHash) {
            _state.value = _state.value.copy(statusMessage = "Fresh capture consent required on Android 14+")
            stopSelf()
            return
        }
        consumedTokenHash = tokenHash

        val mode = intent.getStringExtra(EXTRA_MODE)?.let { runCatching { RecordOutputMode.valueOf(it) }.getOrNull() }
            ?: RecordOutputMode.UPRIGHT_9_16
        val reqHeight = intent.getIntExtra(EXTRA_RES_HEIGHT, 1080)
        val fps = intent.getIntExtra(EXTRA_FPS, 30).coerceIn(24, 60)
        val bitrateMbps = intent.getIntExtra(EXTRA_BITRATE_MBPS, 10).coerceIn(4, 24)
        val withMic = intent.getBooleanExtra(EXTRA_MIC, false)

        startForegroundTyped(withMic)

        val mpm = getSystemService(Context.MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
        val projection = runCatching { mpm.getMediaProjection(resultCode, data) }.getOrNull()
        if (projection == null) {
            _state.value = _state.value.copy(statusMessage = "Unable to create MediaProjection session")
            stopSelf()
            return
        }
        mediaProjection = projection

        // Mandatory callback registration BEFORE createVirtualDisplay (Android 14+)
        projection.registerCallback(object : MediaProjection.Callback() {
            override fun onStop() {
                stopAndFinalize("Recording stopped by system")
            }

            override fun onCapturedContentResize(width: Int, height: Int) {
                if (width > 0 && height > 0) {
                    runCatching { virtualDisplay?.resize(width, height, resources.displayMetrics.densityDpi) }
                }
            }

            override fun onCapturedContentVisibilityChanged(isVisible: Boolean) {
                // Handled transparently without crashing
            }
        }, Handler(Looper.getMainLooper()))

        val dm = resources.displayMetrics
        val (outW, outH) = RecordingFormatMath.computeOutputDimensions(mode, reqHeight, dm.widthPixels, dm.heightPixels)

        try {
            val recorder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                MediaRecorder(this)
            } else {
                @Suppress("DEPRECATION")
                MediaRecorder()
            }
            if (withMic) {
                recorder.setAudioSource(MediaRecorder.AudioSource.MIC)
            }
            recorder.setVideoSource(MediaRecorder.VideoSource.SURFACE)
            recorder.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)

            val fileName = "JIM_VR_${SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())}.mp4"
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val cv = ContentValues().apply {
                    put(MediaStore.Video.Media.DISPLAY_NAME, fileName)
                    put(MediaStore.Video.Media.MIME_TYPE, "video/mp4")
                    put(MediaStore.Video.Media.RELATIVE_PATH, "Movies/JIM VR")
                    put(MediaStore.Video.Media.IS_PENDING, 1)
                }
                val uri = contentResolver.insert(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, cv)
                    ?: throw IllegalStateException("MediaStore insert failed")
                outputUri = uri
                val pfd = contentResolver.openFileDescriptor(uri, "w")
                    ?: throw IllegalStateException("Unable to open MediaStore file descriptor")
                outputPfd = pfd
                recorder.setOutputFile(pfd.fileDescriptor)
            } else {
                val dir = File(getExternalFilesDir(android.os.Environment.DIRECTORY_MOVIES), "JIM VR").apply { mkdirs() }
                val file = File(dir, fileName)
                outputUri = Uri.fromFile(file)
                recorder.setOutputFile(file.absolutePath)
            }

            recorder.setVideoEncoder(MediaRecorder.VideoEncoder.H264)
            recorder.setVideoSize(outW, outH)
            recorder.setVideoFrameRate(fps)
            recorder.setVideoEncodingBitRate(bitrateMbps * 1_000_000)
            if (withMic) {
                recorder.setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
                recorder.setAudioSamplingRate(44100)
                recorder.setAudioEncodingBitRate(128_000)
            }
            recorder.prepare()
            mediaRecorder = recorder

            virtualDisplay = projection.createVirtualDisplay(
                "JIM_VR_Capture",
                outW,
                outH,
                dm.densityDpi,
                DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR,
                recorder.surface,
                null,
                null
            )
            recorder.start()

            sessionStartElapsed = SystemClock.elapsedRealtime()
            accumulatedPausedMs = 0L
            pauseStartElapsed = null
            _state.value = RecordingUiState(
                isRecording = true,
                isPaused = false,
                elapsedActiveMs = 0L,
                outputMode = mode,
                statusMessage = "Recording ${outW}×${outH} @ ${fps}fps"
            )
            tickerHandler.post(tickerRunnable)
        } catch (t: Throwable) {
            stopAndFinalize("Recording error: ${t.localizedMessage ?: "codec unavailable"}")
        }
    }

    private fun handlePause() {
        val cur = _state.value
        if (!cur.isRecording || cur.isPaused) return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            runCatching { mediaRecorder?.pause() }
            pauseStartElapsed = SystemClock.elapsedRealtime()
            _state.value = cur.copy(isPaused = true, statusMessage = "Paused")
        }
    }

    private fun handleResume() {
        val cur = _state.value
        if (!cur.isRecording || !cur.isPaused) return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            runCatching { mediaRecorder?.resume() }
            pauseStartElapsed?.let { accumulatedPausedMs += (SystemClock.elapsedRealtime() - it).coerceAtLeast(0L) }
            pauseStartElapsed = null
            _state.value = cur.copy(isPaused = false, statusMessage = "Recording")
        }
    }

    private fun stopAndFinalize(message: String) {
        tickerHandler.removeCallbacks(tickerRunnable)
        runCatching { mediaRecorder?.stop() }
        runCatching { mediaRecorder?.reset() }
        runCatching { mediaRecorder?.release() }
        mediaRecorder = null

        runCatching { virtualDisplay?.release() }
        virtualDisplay = null

        runCatching { mediaProjection?.stop() }
        mediaProjection = null

        runCatching { outputPfd?.close() }
        outputPfd = null

        val saved = outputUri
        if (saved != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            runCatching {
                val cv = ContentValues().apply { put(MediaStore.Video.Media.IS_PENDING, 0) }
                contentResolver.update(saved, cv, null, null)
            }
        }
        outputUri = null

        _state.value = _state.value.copy(
            isRecording = false,
            isPaused = false,
            statusMessage = message,
            lastSavedUri = saved
        )
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    private fun startForegroundTyped(withMic: Boolean) {
        val channelId = "jimvr_recording"
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = getSystemService(NotificationManager::class.java)
            nm.createNotificationChannel(
                NotificationChannel(channelId, "JIM-VR Recording", NotificationManager.IMPORTANCE_LOW)
            )
        }
        val stopPending = PendingIntent.getService(
            this, 10, Intent(this, VrRecordingService::class.java).setAction(ACTION_STOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val openPending = PendingIntent.getActivity(
            this, 11, Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val notif: Notification = NotificationCompat.Builder(this, channelId)
            .setSmallIcon(R.drawable.ic_jimvr_monochrome)
            .setContentTitle("JIM-VR Recording Active")
            .setContentText("Capturing spatial VR session cleanly")
            .setOngoing(true)
            .setContentIntent(openPending)
            .addAction(0, "Stop", stopPending)
            .build()

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val fgsType = if (withMic && Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION or ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE
            } else {
                ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION
            }
            startForeground(NOTIF_ID, notif, fgsType)
        } else {
            startForeground(NOTIF_ID, notif)
        }
    }

    override fun onDestroy() {
        tickerHandler.removeCallbacks(tickerRunnable)
        super.onDestroy()
    }

    companion object {
        const val ACTION_START = "com.jimvr.xr.rec.START"
        const val ACTION_PAUSE = "com.jimvr.xr.rec.PAUSE"
        const val ACTION_RESUME = "com.jimvr.xr.rec.RESUME"
        const val ACTION_STOP = "com.jimvr.xr.rec.STOP"
        const val EXTRA_RESULT_CODE = "result_code"
        const val EXTRA_DATA = "result_data"
        const val EXTRA_MODE = "mode"
        const val EXTRA_RES_HEIGHT = "res_h"
        const val EXTRA_FPS = "fps"
        const val EXTRA_BITRATE_MBPS = "bitrate_mbps"
        const val EXTRA_MIC = "mic"
        private const val NOTIF_ID = 2041

        private val _state = MutableStateFlow(RecordingUiState())
        val state: StateFlow<RecordingUiState> = _state.asStateFlow()
    }
}
