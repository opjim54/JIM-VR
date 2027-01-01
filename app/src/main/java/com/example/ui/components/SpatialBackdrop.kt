package com.example.ui.components

import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.core.GraphicsQuality
import com.example.core.HandCursorState
import com.example.core.HeadPose
import com.example.core.PlaceLightingMode
import com.example.core.VrEnvironment
import com.example.engine.MediaPipeHandTracker
import com.example.ui.places.AnimatedPlaceRenderer
import com.example.ui.theme.DeepObsidian
import com.example.ui.theme.VoidBlack
import java.util.concurrent.Executors

/**
 * Unified VR world backdrop + decoupled headless CameraX hand tracking.
 *
 * Key upgrades:
 * - Hand tracking works in BOTH normal animated Place mode AND Passthrough mode!
 *   (Previously CameraX only started when Passthrough was toggled ON.)
 * - Uses real MediaPipe 21-landmark hand tracker with One Euro Filter smoothing
 *   and automatic lightweight fallback if initialization fails.
 * - Feeds compact luma frames to HeadTrackerEngine optical-flow yaw fallback on gyro-less phones.
 */
@Composable
fun SpatialBackdrop(
    environment: VrEnvironment,
    headPose: HeadPose,
    passthroughEnabled: Boolean,
    hasCameraPermission: Boolean,
    handTrackingEnabled: Boolean,
    handSensitivity: Float,
    onHandState: (HandCursorState) -> Unit,
    modifier: Modifier = Modifier,
    lightingMode: PlaceLightingMode = PlaceLightingMode.AUTO,
    brightness: Float = 0.85f,
    quality: GraphicsQuality = GraphicsQuality.HIGH,
    animationIntensity: Float = 1.0f,
    useFrontCameraHands: Boolean = false,
    palmMenuEnabled: Boolean = true,
    throttleIntervalMs: Long = 34L,
    onPalmMenuToggle: () -> Unit = {},
    onLumaFrame: ((ByteArray, Int, Int, Long) -> Unit)? = null,
    suppressCameraForController: Boolean = false,
) {
    val isSecondaryEye = LocalIsSecondaryVrEye.current
    val inInspection = LocalInspectionMode.current

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(VoidBlack),
    ) {
        val wantVisiblePassthrough = passthroughEnabled && hasCameraPermission && !inInspection && !isSecondaryEye
        val wantHeadlessCamera = !wantVisiblePassthrough && handTrackingEnabled && hasCameraPermission && !suppressCameraForController && !inInspection && !isSecondaryEye

        if (wantVisiblePassthrough) {
            CameraPassthroughLayer(
                handTrackingEnabled = handTrackingEnabled && !suppressCameraForController,
                handSensitivity = handSensitivity,
                useFrontCamera = useFrontCameraHands,
                palmMenuEnabled = palmMenuEnabled,
                showPreview = true,
                throttleIntervalMs = throttleIntervalMs,
                onHandState = onHandState,
                onPalmMenuToggle = onPalmMenuToggle,
                onLumaFrame = onLumaFrame,
                modifier = Modifier.fillMaxSize(),
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            listOf(
                                VoidBlack.copy(alpha = 0.45f),
                                Color.Transparent,
                                VoidBlack.copy(alpha = 0.62f),
                            ),
                        ),
                    ),
            )
        } else {
            AnimatedPlaceRenderer(
                environment = environment,
                headPose = headPose,
                lightingMode = lightingMode,
                brightness = brightness,
                quality = quality,
                animationScale = animationIntensity,
                modifier = Modifier.fillMaxSize(),
            )

            // Crisp atmospheric scrim so floating glass UI panels pop with high contrast
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            listOf(
                                VoidBlack.copy(alpha = 0.44f),
                                DeepObsidian.copy(alpha = 0.24f),
                                VoidBlack.copy(alpha = 0.72f),
                            ),
                        ),
                    ),
            )

            // Headless CameraX MediaPipe hand tracking while viewing animated virtual places
            if (wantHeadlessCamera) {
                CameraPassthroughLayer(
                    handTrackingEnabled = true,
                    handSensitivity = handSensitivity,
                    useFrontCamera = useFrontCameraHands,
                    palmMenuEnabled = palmMenuEnabled,
                    showPreview = false,
                    throttleIntervalMs = throttleIntervalMs,
                    onHandState = onHandState,
                    onPalmMenuToggle = onPalmMenuToggle,
                    onLumaFrame = onLumaFrame,
                    modifier = Modifier
                        .size(1.dp)
                        .alpha(0f),
                )
            }
        }
    }
}

@Composable
fun CameraPassthroughLayer(
    handTrackingEnabled: Boolean,
    handSensitivity: Float,
    onHandState: (HandCursorState) -> Unit,
    modifier: Modifier = Modifier,
    useFrontCamera: Boolean = false,
    palmMenuEnabled: Boolean = true,
    showPreview: Boolean = true,
    throttleIntervalMs: Long = 34L,
    onPalmMenuToggle: () -> Unit = {},
    onLumaFrame: ((ByteArray, Int, Int, Long) -> Unit)? = null,
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val executor = remember { Executors.newSingleThreadExecutor() }
    val tracker = remember(useFrontCamera) {
        MediaPipeHandTracker(
            context = context,
            sensitivityProvider = { handSensitivity },
            mirrorHorizontalProvider = { useFrontCamera },
            palmMenuEnabledProvider = { palmMenuEnabled },
            throttleIntervalMsProvider = { throttleIntervalMs },
            onHandState = onHandState,
            onPalmMenuToggle = onPalmMenuToggle,
            onLumaFrame = onLumaFrame,
        )
    }

    DisposableEffect(tracker) {
        onDispose {
            runCatching {
                ProcessCameraProvider.getInstance(context).get().unbindAll()
            }
            tracker.close()
        }
    }
    DisposableEffect(Unit) {
        onDispose {
            executor.shutdown()
        }
    }

    AndroidView(
        modifier = modifier,
        factory = { ctx ->
            val previewView = PreviewView(ctx).apply {
                scaleType = PreviewView.ScaleType.FILL_CENTER
                implementationMode = PreviewView.ImplementationMode.COMPATIBLE
            }
            val cameraProviderFuture = ProcessCameraProvider.getInstance(ctx)
            cameraProviderFuture.addListener(
                {
                    runCatching {
                        val cameraProvider = cameraProviderFuture.get()
                        val selector = if (useFrontCamera) {
                            CameraSelector.DEFAULT_FRONT_CAMERA
                        } else {
                            CameraSelector.DEFAULT_BACK_CAMERA
                        }
                        cameraProvider.unbindAll()
                        val useCases = mutableListOf<androidx.camera.core.UseCase>()
                        if (showPreview) {
                            val preview = Preview.Builder().build().also {
                                it.setSurfaceProvider(previewView.surfaceProvider)
                            }
                            useCases.add(preview)
                        }
                        if (handTrackingEnabled) {
                            val analysis = ImageAnalysis.Builder()
                                .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                                .build()
                                .also { it.setAnalyzer(executor, tracker) }
                            useCases.add(analysis)
                        }
                        if (useCases.isNotEmpty()) {
                            cameraProvider.bindToLifecycle(
                                lifecycleOwner,
                                selector,
                                *useCases.toTypedArray(),
                            )
                        }
                    }
                },
                ContextCompat.getMainExecutor(ctx),
            )
            previewView
        },
    )
}
