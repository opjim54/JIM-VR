package com.example.ui.components

import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import coil.compose.AsyncImage
import com.example.core.HandCursorState
import com.example.core.HeadPose
import com.example.core.VrAssets
import com.example.core.VrEnvironment
import com.example.engine.HandTrackingAnalyzer
import com.example.ui.theme.AirCyan
import com.example.ui.theme.AuroraViolet
import com.example.ui.theme.DeepObsidian
import com.example.ui.theme.VoidBlack
import java.util.concurrent.Executors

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
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(VoidBlack),
    ) {
        if (passthroughEnabled && hasCameraPermission && !LocalInspectionMode.current && !LocalIsSecondaryVrEye.current) {
            CameraPassthroughLayer(
                handTrackingEnabled = handTrackingEnabled,
                handSensitivity = handSensitivity,
                onHandState = onHandState,
                modifier = Modifier.fillMaxSize(),
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            listOf(
                                VoidBlack.copy(alpha = 0.55f),
                                VoidBlack.copy(alpha = 0.25f),
                                VoidBlack.copy(alpha = 0.65f),
                            ),
                        ),
                    ),
            )
        } else {
            val drawableRes = when (environment) {
                VrEnvironment.AURORA -> VrAssets.HeroHorizon
                VrEnvironment.CINEMA -> VrAssets.CinemaBackdrop
                VrEnvironment.RIVER -> VrAssets.KopaRiver
                VrEnvironment.OBSIDIAN -> null
            }

            if (drawableRes != null) {
                val previewPainter = if (LocalInspectionMode.current) painterResource(drawableRes) else null
                AsyncImage(
                    model = drawableRes,
                    contentDescription = null,
                    placeholder = previewPainter,
                    error = previewPainter,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            scaleX = 1.14f
                            scaleY = 1.14f
                            translationX = (-headPose.yawDeg * 1.4f).coerceIn(-68f, 68f)
                            translationY = (headPose.pitchDeg * 1.1f).coerceIn(-48f, 48f)
                        },
                )
            } else {
                ObsidianGridBackdrop(
                    headPose = headPose,
                    modifier = Modifier.fillMaxSize(),
                )
            }

            // Atmospheric depth scrim for crisp glass contrast
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            listOf(
                                VoidBlack.copy(alpha = 0.62f),
                                DeepObsidian.copy(alpha = 0.42f),
                                VoidBlack.copy(alpha = 0.88f),
                            ),
                        ),
                    ),
            )
        }
    }
}

@Composable
private fun ObsidianGridBackdrop(headPose: HeadPose, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        drawRect(
            brush = Brush.radialGradient(
                colors = listOf(AuroraViolet.copy(alpha = 0.20f), VoidBlack),
                center = Offset(size.width * 0.5f, size.height * 0.35f),
                radius = size.maxDimension * 0.72f,
            ),
        )
        val shiftX = (-headPose.yawDeg * 2f)
        val shiftY = (headPose.pitchDeg * 1.8f)
        val gridSpacing = 72f
        val lineColor = AirCyan.copy(alpha = 0.11f)
        var x = (shiftX % gridSpacing) - gridSpacing
        while (x < size.width + gridSpacing) {
            drawLine(lineColor, Offset(x, 0f), Offset(x, size.height), strokeWidth = 1f)
            x += gridSpacing
        }
        var y = (shiftY % gridSpacing) - gridSpacing
        while (y < size.height + gridSpacing) {
            drawLine(lineColor, Offset(0f, y), Offset(size.width, y), strokeWidth = 1f)
            y += gridSpacing
        }
    }
}

@Composable
fun CameraPassthroughLayer(
    handTrackingEnabled: Boolean,
    handSensitivity: Float,
    onHandState: (HandCursorState) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val executor = remember { Executors.newSingleThreadExecutor() }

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
                        val preview = Preview.Builder().build().also {
                            it.setSurfaceProvider(previewView.surfaceProvider)
                        }
                        cameraProvider.unbindAll()
                        if (handTrackingEnabled) {
                            val analysis = ImageAnalysis.Builder()
                                .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                                .build()
                                .also {
                                    it.setAnalyzer(
                                        executor,
                                        HandTrackingAnalyzer(
                                            sensitivityProvider = { handSensitivity },
                                            onHandState = onHandState,
                                        ),
                                    )
                                }
                            cameraProvider.bindToLifecycle(
                                lifecycleOwner,
                                CameraSelector.DEFAULT_BACK_CAMERA,
                                preview,
                                analysis,
                            )
                        } else {
                            cameraProvider.bindToLifecycle(
                                lifecycleOwner,
                                CameraSelector.DEFAULT_BACK_CAMERA,
                                preview,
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
