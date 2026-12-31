package com.example.ui.components

import android.graphics.RenderEffect
import android.graphics.RuntimeShader
import android.os.Build
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.example.core.HandCursorState
import com.example.ui.theme.AirCyan
import com.example.ui.theme.EmeraldLive
import com.example.ui.theme.SunriseGold
import com.example.ui.theme.VoidBlack

// Real AGSL Barrel Distortion + Subtle Chromatic Dispersion VR Lens Shader (Android 13+ / API 33+)
private const val BARREL_LENS_AGSL = """
uniform shader content;
uniform float2 resolution;
uniform float strength;

half4 main(float2 fragCoord) {
    float2 uv = (fragCoord / resolution) * 2.0 - 1.0;
    float r2 = dot(uv, uv);
    float k = 1.0 + strength * r2 + (strength * 0.35) * r2 * r2;
    float2 warped = uv * k;
    if (abs(warped.x) > 1.0 || abs(warped.y) > 1.0) {
        return half4(0.02, 0.035, 0.067, 1.0);
    }
    float ca = strength * 0.018 * r2;
    float2 uvR = (uv * (k + ca) * 0.5 + 0.5) * resolution;
    float2 uvG = (warped * 0.5 + 0.5) * resolution;
    float2 uvB = (uv * (k - ca) * 0.5 + 0.5) * resolution;
    half r = content.eval(uvR).r;
    half g = content.eval(uvG).g;
    half b = content.eval(uvB).b;
    return half4(r, g, b, 1.0);
}
"""

/**
 * Renders stereoscopic side-by-side (SBS) lens framing with real AGSL barrel distortion
 * (on API 33+) and crisp curved vignette fallback on older Android versions.
 */
@Composable
fun StereoVrFrame(
    sbsEnabled: Boolean,
    ipdMm: Float,
    fovScale: Float,
    lensVignette: Float,
    barrelDistortion: Float,
    handCursor: HandCursorState,
    showHandReticle: Boolean,
    content: @Composable () -> Unit,
) {
    val ipdShift = (ipdMm - 63f) * 0.9f
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(VoidBlack),
    ) {
        if (sbsEnabled) {
            Row(modifier = Modifier.fillMaxSize()) {
                androidx.compose.runtime.CompositionLocalProvider(LocalIsSecondaryVrEye provides false) {
                    LensEyeViewport(
                        ipdShift = -ipdShift,
                        fovScale = fovScale,
                        lensVignette = lensVignette,
                        barrelDistortion = barrelDistortion,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight(),
                        content = content,
                    )
                }
                Box(
                    modifier = Modifier
                        .width(3.dp)
                        .fillMaxHeight()
                        .background(VoidBlack),
                )
                androidx.compose.runtime.CompositionLocalProvider(LocalIsSecondaryVrEye provides true) {
                    LensEyeViewport(
                        ipdShift = ipdShift,
                        fovScale = fovScale,
                        lensVignette = lensVignette,
                        barrelDistortion = barrelDistortion,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight(),
                        content = content,
                    )
                }
            }
        } else {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        scaleX = fovScale.coerceIn(0.9f, 1.1f)
                        scaleY = fovScale.coerceIn(0.9f, 1.1f)
                    },
            ) {
                content()
                if (lensVignette > 0.05f) {
                    LensVignetteOverlay(strength = lensVignette * 0.35f)
                }
            }
        }

        if (showHandReticle && handCursor.isDetected) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val cx = handCursor.normX * size.width
                val cy = handCursor.normY * size.height
                val color = when {
                    handCursor.isPinching -> EmeraldLive
                    handCursor.dwellProgress > 0.08f -> SunriseGold
                    else -> AirCyan
                }
                val radius = if (handCursor.isPinching) 18f else 26f
                drawCircle(
                    color = color.copy(alpha = 0.22f),
                    radius = radius * 1.9f,
                    center = Offset(cx, cy),
                )
                drawCircle(
                    color = color,
                    radius = radius,
                    center = Offset(cx, cy),
                    style = Stroke(width = if (handCursor.isPinching) 5f else 3f),
                )
                if (handCursor.dwellProgress > 0.02f) {
                    drawArc(
                        color = SunriseGold,
                        startAngle = -90f,
                        sweepAngle = (handCursor.dwellProgress.coerceIn(0f, 1f)) * 360f,
                        useCenter = false,
                        topLeft = Offset(cx - radius - 10f, cy - radius - 10f),
                        size = Size((radius + 10f) * 2f, (radius + 10f) * 2f),
                        style = Stroke(width = 6f, cap = StrokeCap.Round),
                    )
                }
                drawCircle(
                    color = color,
                    radius = 5f,
                    center = Offset(cx, cy),
                )
            }
        }
    }
}

@Composable
private fun LensEyeViewport(
    ipdShift: Float,
    fovScale: Float,
    lensVignette: Float,
    barrelDistortion: Float,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    var eyeSize by remember { mutableStateOf(IntSize.Zero) }
    val runtimeShader = remember {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            runCatching { RuntimeShader(BARREL_LENS_AGSL) }.getOrNull()
        } else {
            null
        }
    }

    val composeEffect = remember(runtimeShader, eyeSize, barrelDistortion) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            runtimeShader != null &&
            eyeSize.width > 16 &&
            eyeSize.height > 16 &&
            barrelDistortion > 0.01f
        ) {
            runCatching {
                runtimeShader.setFloatUniform("resolution", eyeSize.width.toFloat(), eyeSize.height.toFloat())
                runtimeShader.setFloatUniform("strength", barrelDistortion.coerceIn(0f, 0.45f))
                RenderEffect.createRuntimeShaderEffect(runtimeShader, "content").asComposeRenderEffect()
            }.getOrNull()
        } else {
            null
        }
    }

    Box(
        modifier = modifier
            .onSizeChanged { eyeSize = it }
            .clip(RoundedCornerShape(if (barrelDistortion > 0.08f) 42.dp else 18.dp))
            .graphicsLayer {
                scaleX = fovScale.coerceIn(0.84f, 1.15f)
                scaleY = fovScale.coerceIn(0.84f, 1.15f)
                translationX = ipdShift
                renderEffect = composeEffect
            },
    ) {
        content()
        LensVignetteOverlay(strength = lensVignette)
    }
}

@Composable
private fun LensVignetteOverlay(strength: Float) {
    Canvas(modifier = Modifier.fillMaxSize()) {
        val clamped = strength.coerceIn(0f, 0.85f)
        drawRect(
            brush = Brush.radialGradient(
                colors = listOf(Color.Transparent, VoidBlack.copy(alpha = clamped)),
                center = center,
                radius = size.maxDimension * 0.56f,
            ),
        )
    }
}
