package com.example.engine

import android.Manifest
import android.app.Activity
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.hardware.display.DisplayManager
import android.hardware.display.VirtualDisplay
import android.media.MediaRecorder
import android.media.projection.MediaProjection
import android.media.projection.MediaProjectionManager
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.os.IBinder
import android.os.ParcelFileDescriptor
import android.provider.MediaStore
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.example.core.RecordingMode
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class RecordingConfig(
    val mode: RecordingMode = RecordingMode.FULL_WORKSPACE,
    val targetHeight: Int = 720,
    val fps: Int = 30,
    val bitrateMbps: Int = 8,
    val captureMic: Boolean = false,
)

/**
 * Upgraded Play-policy compliant Foreground Service (mediaProjection | microphone when granted)
 * supporting:
 * - 5 output modes (Full, SBS Stereo, Single-Eye crop, Landscape 16:9, Social 9:16) via GL ES transcoder
 * - Start / Pause / Resume / Stop lifecycle with accurate elapsed timer
 * - Optional microphone AAC audio recording (gated safely on RECORD_AUDIO permission for Android 14+)
 * - Clean MediaStore saving to Movies/JIM VR/ with proper IS_PENDING finalization & error cleanup
 */
class VrRecordingService : Service() {

    private var mediaProjection: MediaProjection? = null
    private var virtualDisplay: VirtualDisplay? = null
    private var mediaRecorder: MediaRecorder? = null
    private var transcoder: ProjectionSurfaceTranscoder? = null
    private var outputPfd: ParcelFileDescriptor? = null
    private var outputUri: Uri? = null
    private var pausedAtMs = 0L
    private var accumulatedPauseMs = 0L

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_START -> {
                val resultCode = intent.getIntExtra(EXTRA_RESULT_CODE, Activity.RESULT_CANCELED)
                val resultData: Intent? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    intent.getParcelableExtra(EXTRA_RESULT_DATA, Intent::class.java)
                } else {
                    @Suppress("DEPRECATION")
                    intent.getParcelableExtra(EXTRA_RESULT_DATA)
                }
                val modeKey = intent.getStringExtra(EXTRA_MODE) ?: RecordingMode.FULL_WORKSPACE.key
                val mode = RecordingMode.entries.firstOrNull { it.key == modeKey } ?: RecordingMode.FULL_WORKSPACE
                val cfg = RecordingConfig(
                    mode = mode,
                    targetHeight = intent.getIntExtra(EXTRA_HEIGHT, 720).coerceIn(720, 1440),
                    fps = if (intent.getIntExtra(EXTRA_FPS, 30) >= 60) 60 else 30,
                    bitrateMbps = intent.getIntExtra(EXTRA_BITRATE, 8).coerceIn(2, 24),
                    captureMic = intent.getBooleanExtra(EXTRA_MIC, false),
                )
                val micGranted = ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
                val useMic = cfg.captureMic && micGranted

                if (resultCode == Activity.RESULT_OK && resultData != null) {
                    promoteToForeground(includeMic = useMic)
                    startProjectionRecording(resultCode, resultData, cfg.copy(captureMic = useMic))
                } else {
                    stopSelf()
                }
            }

            ACTION_PAUSE -> {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N && _isRecording.value && !_isPaused.value) {
                    runCatching {
                        mediaRecorder?.pause()
                        pausedAtMs = System.currentTimeMillis()
                        _isPaused.value = true
                    }
                }
            }

            ACTION_RESUME -> {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N && _isRecording.value && _isPaused.value) {
                    runCatching {
                        mediaRecorder?.resume()
                        if (pausedAtMs > 0L) accumulatedPauseMs += (System.currentTimeMillis() - pausedAtMs)
                        pausedAtMs = 0L
                        _isPaused.value = false
                    }
                }
            }

            ACTION_STOP -> {
                stopProjectionRecording(failed = false)
                stopSelf()
            }
        }
        return START_NOT_STICKY
    }

    private fun promoteToForeground(includeMic: Boolean) {
        val manager = getSystemService(NotificationManager::class.java)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                getString(R.string.recording_channel_name),
                NotificationManager.IMPORTANCE_LOW,
            )
            manager?.createNotificationChannel(channel)
        }
        val launchIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP
        }
        val pending = PendingIntent.getActivity(
            this, 0, launchIntent, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val stopIntent = Intent(this, VrRecordingService::class.java).apply { action = ACTION_STOP }
        val stopPending = PendingIntent.getService(
            this, 1, stopIntent, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val notification: Notification = NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(getString(R.string.recording_notification_title))
            .setContentText(getString(R.string.recording_notification_text))
            .setContentIntent(pending)
            .addAction(0, "Stop", stopPending)
            .setOngoing(true)
            .build()

        when {
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE -> {
                val type = if (includeMic) {
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION or ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE
                } else {
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION
                }
                startForeground(NOTIFICATION_ID, notification, type)
            }
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q -> {
                startForeground(NOTIFICATION_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION)
            }
            else -> startForeground(NOTIFICATION_ID, notification)
        }
    }

    private fun startProjectionRecording(resultCode: Int, data: Intent, cfg: RecordingConfig) {
        runCatching {
            _lastError.value = null
            val pm = getSystemService(MediaProjectionManager::class.java) ?: error("No MediaProjectionManager")
            val projection = pm.getMediaProjection(resultCode, data) ?: error("Projection denied")
            mediaProjection = projection
            projection.registerCallback(object : MediaProjection.Callback() {
                override fun onStop() {
                    stopProjectionRecording(failed = false)
                    stopSelf()
                }
            }, null)

            val metrics = resources.displayMetrics
            val srcW = metrics.widthPixels.coerceAtLeast(360)
            val srcH = metrics.heightPixels.coerceAtLeast(360)
            val (outW, outH) = computeOutputSize(srcW, srcH, cfg.targetHeight, cfg.mode)

            val fileName = "JIM_VR_${cfg.mode.key}_${SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())}.mp4"
            val values = ContentValues().apply {
                put(MediaStore.Video.Media.DISPLAY_NAME, fileName)
                put(MediaStore.Video.Media.MIME_TYPE, "video/mp4")
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    put(MediaStore.Video.Media.RELATIVE_PATH, "${Environment.DIRECTORY_MOVIES}/JIM VR")
                    put(MediaStore.Video.Media.IS_PENDING, 1)
                }
            }
            val uri = contentResolver.insert(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, values) ?: error("MediaStore insert failed")
            outputUri = uri
            val pfd = contentResolver.openFileDescriptor(uri, "rw") ?: error("FileDescriptor failed")
            outputPfd = pfd

            val recorder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) MediaRecorder(this) else @Suppress("DEPRECATION") MediaRecorder()
            recorder.apply {
                if (cfg.captureMic) {
                    setAudioSource(MediaRecorder.AudioSource.MIC)
                }
                setVideoSource(MediaRecorder.VideoSource.SURFACE)
                setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
                setOutputFile(pfd.fileDescriptor)
                setVideoEncoder(MediaRecorder.VideoEncoder.H264)
                if (cfg.captureMic) {
                    setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
                    setAudioEncodingBitRate(128_000)
                    setAudioSamplingRate(44_100)
                }
                setVideoSize(outW, outH)
                setVideoEncodingBitRate(cfg.bitrateMbps * 1_000_000)
                setVideoFrameRate(cfg.fps)
                setOrientationHint(0)
                prepare()
            }
            mediaRecorder = recorder

            // Attempt GPU crop/transform transcoder; safely fall back to direct surface if EGL rejects config
            val gl = ProjectionSurfaceTranscoder(srcW, srcH, outW, outH, recorder.surface, cfg.mode)
            val useGl = gl.start()
            val targetSurface = if (useGl && gl.inputSurface != null) {
                transcoder = gl
                gl.inputSurface!!
            } else {
                recorder.surface
            }

            virtualDisplay = projection.createVirtualDisplay(
                "JIM_VR_CAPTURE",
                srcW,
                srcH,
                metrics.densityDpi,
                DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR,
                targetSurface,
                null,
                null,
            )
            recorder.start()
            pausedAtMs = 0L
            accumulatedPauseMs = 0L
            _activeMode.value = cfg.mode
            _isPaused.value = false
            _isRecording.value = true
            _recordingStartMs.value = System.currentTimeMillis()
        }.onFailure { err ->
            _lastError.value = err.message ?: "Recording failed to start"
            stopProjectionRecording(failed = true)
            stopSelf()
        }
    }

    private fun stopProjectionRecording(failed: Boolean) {
        val wasRecording = _isRecording.value
        runCatching { transcoder?.stop() }
        transcoder = null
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

        val uri = outputUri
        if (uri != null) {
            if (failed) {
                runCatching { contentResolver.delete(uri, null, null) }
            } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                runCatching {
                    val values = ContentValues().apply { put(MediaStore.Video.Media.IS_PENDING, 0) }
                    contentResolver.update(uri, values, null, null)
                }
            }
            if (!failed && wasRecording) {
                _lastSavedUri.value = uri.toString()
                _lastSavedEvent.value = System.currentTimeMillis()
            }
        }
        outputUri = null
        _isPaused.value = false
        _isRecording.value = false
        _recordingStartMs.value = 0L
        pausedAtMs = 0L
        accumulatedPauseMs = 0L
    }

    override fun onDestroy() {
        stopProjectionRecording(failed = false)
        super.onDestroy()
    }

    companion object {
        const val ACTION_START = "com.example.jimvr.REC_START"
        const val ACTION_STOP = "com.example.jimvr.REC_STOP"
        const val ACTION_PAUSE = "com.example.jimvr.REC_PAUSE"
        const val ACTION_RESUME = "com.example.jimvr.REC_RESUME"
        const val EXTRA_RESULT_CODE = "result_code"
        const val EXTRA_RESULT_DATA = "result_data"
        const val EXTRA_MODE = "rec_mode"
        const val EXTRA_HEIGHT = "rec_height"
        const val EXTRA_FPS = "rec_fps"
        const val EXTRA_BITRATE = "rec_bitrate"
        const val EXTRA_MIC = "rec_mic"
        private const val CHANNEL_ID = "jim_vr_recording"
        private const val NOTIFICATION_ID = 4042

        private val _isRecording = MutableStateFlow(false)
        val isRecording: StateFlow<Boolean> = _isRecording.asStateFlow()

        private val _isPaused = MutableStateFlow(false)
        val isPaused: StateFlow<Boolean> = _isPaused.asStateFlow()

        private val _recordingStartMs = MutableStateFlow(0L)
        val recordingStartMs: StateFlow<Long> = _recordingStartMs.asStateFlow()

        private val _activeMode = MutableStateFlow(RecordingMode.FULL_WORKSPACE)
        val activeMode: StateFlow<RecordingMode> = _activeMode.asStateFlow()

        private val _lastSavedEvent = MutableStateFlow(0L)
        val lastSavedEvent: StateFlow<Long> = _lastSavedEvent.asStateFlow()

        private val _lastSavedUri = MutableStateFlow<String?>(null)
        val lastSavedUri: StateFlow<String?> = _lastSavedUri.asStateFlow()

        private val _lastError = MutableStateFlow<String?>(null)
        val lastError: StateFlow<String?> = _lastError.asStateFlow()

        fun computeOutputSize(srcW: Int, srcH: Int, targetHeight: Int, mode: RecordingMode): Pair<Int, Int> {
            val h = (targetHeight / 2 * 2).coerceIn(720, 1440)
            val (rawW, rawH) = when (mode) {
                RecordingMode.UPRIGHT_9_16 -> {
                    val w = ((h * 9f) / 16f).toInt()
                    w to h
                }
                RecordingMode.NORMAL_LANDSCAPE, RecordingMode.SINGLE_EYE -> {
                    val w = ((h * 16f) / 9f).toInt()
                    w to h
                }
                RecordingMode.SBS_STEREO, RecordingMode.FULL_WORKSPACE -> {
                    val aspect = srcW.toFloat() / srcH.coerceAtLeast(1).toFloat()
                    val w = (h * aspect).toInt()
                    w to h
                }
            }
            return (rawW / 2 * 2).coerceAtLeast(360) to (rawH / 2 * 2).coerceAtLeast(360)
        }

        fun start(context: Context, resultCode: Int, data: Intent, config: RecordingConfig = RecordingConfig()) {
            val intent = Intent(context, VrRecordingService::class.java).apply {
                action = ACTION_START
                putExtra(EXTRA_RESULT_CODE, resultCode)
                putExtra(EXTRA_RESULT_DATA, data)
                putExtra(EXTRA_MODE, config.mode.key)
                putExtra(EXTRA_HEIGHT, config.targetHeight)
                putExtra(EXTRA_FPS, config.fps)
                putExtra(EXTRA_BITRATE, config.bitrateMbps)
                putExtra(EXTRA_MIC, config.captureMic)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
        }

        fun pause(context: Context) {
            context.startService(Intent(context, VrRecordingService::class.java).apply { action = ACTION_PAUSE })
        }

        fun resume(context: Context) {
            context.startService(Intent(context, VrRecordingService::class.java).apply { action = ACTION_RESUME })
        }

        fun stop(context: Context) {
            context.startService(Intent(context, VrRecordingService::class.java).apply { action = ACTION_STOP })
        }
    }
}
