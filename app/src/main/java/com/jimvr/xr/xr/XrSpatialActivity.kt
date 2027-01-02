package com.jimvr.xr.xr

import android.Manifest
import android.content.pm.PackageManager
import android.net.Uri
import android.opengl.GLSurfaceView
import android.os.Build
import android.os.Bundle
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.Surface
import android.view.View
import android.view.WindowInsets
import android.view.WindowInsetsController
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.resolutionselector.ResolutionSelector
import androidx.camera.core.resolutionselector.ResolutionStrategy
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CenterFocusStrong
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.lifecycleScope
import androidx.media3.common.MediaItem
import androidx.media3.exoplayer.ExoPlayer
import com.jimvr.core.places.PlacesCatalog
import com.jimvr.core.tracking.HeadTrackingMode
import com.jimvr.xr.JimVrApp
import com.jimvr.xr.audio.SpatialSfx
import com.jimvr.xr.data.AppLang
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.util.concurrent.Executors

/**
 * Dedicated Immersive OpenGL ES 3.0 Stereo / Mono Spatial Activity.
 * Runs the photorealistic 360° Places, Cinema Theater ExoPlayer surface,
 * 6DoF/3DoF/No-Gyro head tracking, live MediaPipe hand tracking, and optical distortion pass.
 */
class XrSpatialActivity : ComponentActivity() {
    private val container get() = (application as JimVrApp).container
    private lateinit var glView: GLSurfaceView
    private lateinit var renderer: XrSpatialRenderer

    private var exoPlayer: ExoPlayer? = null
    private var cameraExecutor = Executors.newSingleThreadExecutor()
    private var lastTouchX = 0f
    private var lastTouchY = 0f

    private var liveFps by mutableIntStateOf(60)
    private var hudVisible by mutableStateOf(true)
    private var isCinemaPlaying by mutableStateOf(false)
    private var activeCinemaUri: String? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        applyImmersiveFullscreen()

        val startCinema = intent.getBooleanExtra(EXTRA_CINEMA_MODE, false)
        activeCinemaUri = intent.getStringExtra(EXTRA_VIDEO_URI)
        val forceMono = intent.getBooleanExtra(EXTRA_FORCE_MONO, false)

        renderer = XrSpatialRenderer(
            context = this,
            headTracker = container.headTracker,
            onCinemaSurfaceReady = { surface ->
                runOnUiThread { attachExoPlayerSurface(surface) }
            },
            onFpsSample = { fps -> liveFps = fps }
        )
        renderer.cinemaModeActive = startCinema

        glView = GLSurfaceView(this).apply {
            setEGLContextClientVersion(3)
            setRenderer(renderer)
            renderMode = GLSurfaceView.RENDERMODE_CONTINUOUSLY
        }

        lifecycleScope.launch {
            val initial = container.settingsStore.settingsFlow.first()
            renderer.settings = if (forceMono) initial.copy(sbsStereoEnabled = false) else initial
            if (initial.prefer90Fps && container.capabilities.maxRefreshRateHz >= 89.5f) {
                runCatching {
                    val lp = window.attributes
                    lp.preferredRefreshRate = 90f
                    window.attributes = lp
                }
            }
            val place = PlacesCatalog.findById(initial.activePlaceId)
            container.audioMixer.setDucking(startCinema)
            container.audioMixer.startSoundscape(place.soundscapeId)

            container.settingsStore.settingsFlow.collect { s ->
                val effective = if (forceMono) s.copy(sbsStereoEnabled = false) else s
                renderer.settings = effective
                container.handTracker.enabled = effective.handTrackingEnabled
                container.handTracker.sensitivity = effective.handSensitivity
                container.handTracker.palmMenuEnabled = effective.palmMenuEnabled
            }
        }

        // Observe live hand tracking -> update GL reticle & palm-menu trigger
        lifecycleScope.launch {
            container.handTracker.state.collect { hs ->
                renderer.cursorX = hs.cursorX
                renderer.cursorY = hs.cursorY
                renderer.isPinching = hs.isPinching
                if (hs.palmMenuTriggered) {
                    hudVisible = !hudVisible
                    container.audioMixer.playSfx(SpatialSfx.WINDOW_OPEN)
                }
                if (hs.pinchJustStarted) {
                    container.audioMixer.playSfx(SpatialSfx.PINCH_CONFIRM)
                }
            }
        }

        // Periodic thermal polling updating hand tracker rate dynamically (fixes legacy stale capture bug!)
        lifecycleScope.launch {
            while (true) {
                val lvl = container.thermalMonitor.pollNow()
                val baseProfile = renderer.settings.graphicsProfile
                container.handTracker.minIntervalMs = when (lvl) {
                    com.jimvr.core.device.ThermalLevel.COOL -> baseProfile.handIntervalMs
                    com.jimvr.core.device.ThermalLevel.WARM -> 50L
                    com.jimvr.core.device.ThermalLevel.HOT -> 90L
                    com.jimvr.core.device.ThermalLevel.CRITICAL -> 150L
                }
                delay(4000L)
            }
        }

        setContent {
            SpatialOverlayScaffold(
                glView = glView,
                startCinema = startCinema,
                onExit = { finish() }
            )
        }

        if (ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) {
            startCameraHandPipeline()
        }
    }

    @Composable
    private fun SpatialOverlayScaffold(
        glView: GLSurfaceView,
        startCinema: Boolean,
        onExit: () -> Unit
    ) {
        val settings by container.settingsStore.settingsFlow.collectAsState(initial = renderer.settings)
        val pose by container.headTracker.pose.collectAsState()
        val hand by container.handTracker.state.collectAsState()
        val tempC by container.thermalMonitor.tempC.collectAsState()
        val batt by container.thermalMonitor.batteryPct.collectAsState()
        val isBn = settings.language == AppLang.BN
        val place = PlacesCatalog.findById(settings.activePlaceId)

        Box(modifier = Modifier.fillMaxSize().background(Color.Black)) {
            AndroidView(
                factory = { glView },
                modifier = Modifier.fillMaxSize()
            )

            // Subtle vertical physical lens divider line in SBS mode so users align phone cleanly in VR Box
            if (settings.sbsStereoEnabled) {
                Box(
                    modifier = Modifier
                        .align(Alignment.Center)
                        .width(1.dp)
                        .fillMaxSize()
                        .background(Color.White.copy(alpha = 0.22f))
                )
            }

            // Compact Top Floating Glass Telemetry Pill (inspired by visionOS/Loomis ergonomics)
            if (hudVisible) {
                val trackBadge = when (pose.mode) {
                    HeadTrackingMode.ARCORE_6DOF -> "6DoF"
                    HeadTrackingMode.GYRO_3DOF -> "3DoF"
                    HeadTrackingMode.VISUAL_NO_GYRO -> "No-Gyro"
                    HeadTrackingMode.TOUCH_FALLBACK -> "Touch"
                }
                Row(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .padding(top = 14.dp)
                        .clip(RoundedCornerShape(999.dp))
                        .background(Color(0xCC0D1424))
                        .border(1.dp, Color.White.copy(alpha = 0.18f), RoundedCornerShape(999.dp))
                        .padding(horizontal = 16.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = if (isBn) place.nameBn else place.nameEn,
                        color = Color(0xFFF8FAFC),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text("$liveFps FPS", color = Color(0xFF38BDF8), fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    Text("$trackBadge · ${tempC.toInt()}°C · $batt%", color = Color(0xFFCBD5E1), fontSize = 11.sp)
                    if (hand.tracked) {
                        Text(if (isBn) "হাত সক্রিয়" else "Hand OK", color = Color(0xFF10B981), fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    }
                }

                // Bottom Vision-style Floating Control Bar
                Row(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = 16.dp)
                        .clip(RoundedCornerShape(999.dp))
                        .background(Color(0xD90D1424))
                        .border(1.dp, Color.White.copy(alpha = 0.2f), RoundedCornerShape(999.dp))
                        .padding(horizontal = 14.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    SpatialHudPillButton(
                        icon = Icons.Rounded.CenterFocusStrong,
                        label = if (isBn) "সেন্টার" else "Recenter"
                    ) {
                        container.headTracker.recenter()
                        container.audioMixer.playSfx(SpatialSfx.UI_CLICK)
                    }

                    SpatialHudPillButton(
                        icon = Icons.Rounded.Visibility,
                        label = if (settings.sbsStereoEnabled) "SBS" else "Mono"
                    ) {
                        lifecycleScope.launch {
                            container.settingsStore.update { it.copy(sbsStereoEnabled = !it.sbsStereoEnabled) }
                        }
                        container.audioMixer.playSfx(SpatialSfx.UI_CLICK)
                    }

                    SpatialHudPillButton(
                        icon = Icons.Rounded.Public,
                        label = if (isBn) "পরের প্লেস" else "Next Place"
                    ) {
                        val all = PlacesCatalog.all
                        val idx = all.indexOfFirst { it.id == settings.activePlaceId }.coerceAtLeast(0)
                        val next = all[(idx + 1) % all.size]
                        lifecycleScope.launch {
                            container.settingsStore.update { it.copy(activePlaceId = next.id) }
                            container.audioMixer.startSoundscape(next.soundscapeId)
                        }
                        container.audioMixer.playSfx(SpatialSfx.WINDOW_OPEN)
                    }

                    if (startCinema && exoPlayer != null) {
                        SpatialHudPillButton(
                            icon = if (isCinemaPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                            label = if (isCinemaPlaying) (if (isBn) "পজ" else "Pause") else (if (isBn) "চালান" else "Play")
                        ) {
                            exoPlayer?.let { p ->
                                if (p.isPlaying) { p.pause(); isCinemaPlaying = false }
                                else { p.play(); isCinemaPlaying = true }
                            }
                        }
                    }

                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(Color(0xFFEF4444).copy(alpha = 0.85f))
                            .clickable { onExit() }
                            .padding(8.dp)
                    ) {
                        Icon(Icons.Rounded.Close, contentDescription = "Exit VR", tint = Color.White)
                    }
                }
            }
        }
    }

    @Composable
    private fun SpatialHudPillButton(
        icon: androidx.compose.ui.graphics.vector.ImageVector,
        label: String,
        onClick: () -> Unit
    ) {
        Row(
            modifier = Modifier
                .clip(RoundedCornerShape(999.dp))
                .background(Color.White.copy(alpha = 0.10f))
                .clickable(onClick = onClick)
                .padding(horizontal = 12.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(icon, contentDescription = label, tint = Color(0xFF38BDF8))
            Text(label, color = Color(0xFFF8FAFC), fontSize = 12.sp, fontWeight = FontWeight.Medium)
        }
    }

    private fun attachExoPlayerSurface(surface: Surface) {
        val uriStr = activeCinemaUri
        if (uriStr.isNullOrBlank()) return
        runCatching {
            val player = ExoPlayer.Builder(this).build().apply {
                setVideoSurface(surface)
                setMediaItem(MediaItem.fromUri(Uri.parse(uriStr)))
                repeatMode = ExoPlayer.REPEAT_MODE_ONE
                prepare()
                playWhenReady = true
            }
            exoPlayer = player
            renderer.cinemaVideoPlaying = true
            isCinemaPlaying = true
            container.audioMixer.attachCinemaAcoustics(player.audioSessionId, renderer.settings.audioRoomPreset)
        }
    }

    private fun startCameraHandPipeline() {
        container.handTracker.initialize()
        val future = ProcessCameraProvider.getInstance(this)
        future.addListener({
            runCatching {
                val provider = future.get()
                provider.unbindAll()
                val resSelector = ResolutionSelector.Builder()
                    .setResolutionStrategy(ResolutionStrategy(android.util.Size(640, 480), ResolutionStrategy.FALLBACK_RULE_CLOSEST_LOWER_THEN_HIGHER))
                    .build()
                val analysis = ImageAnalysis.Builder()
                    .setResolutionSelector(resSelector)
                    .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                    .build()
                analysis.setAnalyzer(cameraExecutor, container.handTracker)
                provider.bindToLifecycle(this, CameraSelector.DEFAULT_BACK_CAMERA, analysis)
            }
        }, ContextCompat.getMainExecutor(this))
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                lastTouchX = event.x; lastTouchY = event.y
            }
            MotionEvent.ACTION_MOVE -> {
                val dx = (event.x - lastTouchX) * 0.14f
                val dy = (event.y - lastTouchY) * 0.14f
                lastTouchX = event.x; lastTouchY = event.y
                container.headTracker.nudgeManualLook(-dx, dy)
            }
            MotionEvent.ACTION_UP -> {
                if (kotlin.math.abs(event.x - lastTouchX) < 6f) {
                    hudVisible = !hudVisible
                }
            }
        }
        return true
    }

    override fun onKeyDown(keyCode: Int, event: KeyEvent): Boolean {
        val action = container.controllerHub.onKeyEvent(event)
        return when (action) {
            "RECENTER" -> { container.headTracker.recenter(); true }
            "NAVIGATOR" -> { hudVisible = !hudVisible; true }
            "BACK" -> { finish(); true }
            else -> super.onKeyDown(keyCode, event)
        }
    }

    override fun onResume() {
        super.onResume()
        container.headTracker.start()
        glView.onResume()
    }

    override fun onPause() {
        glView.onPause()
        container.headTracker.stop()
        exoPlayer?.pause()
        super.onPause()
    }

    override fun onDestroy() {
        container.audioMixer.detachCinemaAcoustics()
        container.audioMixer.setDucking(false)
        runCatching { exoPlayer?.release() }
        exoPlayer = null
        renderer.release()
        cameraExecutor.shutdownNow()
        super.onDestroy()
    }

    private fun applyImmersiveFullscreen() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            window.setDecorFitsSystemWindows(false)
            window.insetsController?.let {
                it.hide(WindowInsets.Type.statusBars() or WindowInsets.Type.navigationBars())
                it.systemBarsBehavior = WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            }
        } else {
            @Suppress("DEPRECATION")
            window.decorView.systemUiVisibility = (
                View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY or
                    View.SYSTEM_UI_FLAG_FULLSCREEN or
                    View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                )
        }
    }

    companion object {
        const val EXTRA_CINEMA_MODE = "cinema_mode"
        const val EXTRA_VIDEO_URI = "video_uri"
        const val EXTRA_FORCE_MONO = "force_mono"
    }
}
