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
import androidx.compose.runtime.CompositionLocalProvider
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
import com.example.ui.theme.AuroraViolet
import com.example.ui.theme.EmeraldLive
import com.example.ui.theme.SunriseGold
import com.example.ui.theme.VoidBlack

// Upgraded AGSL Barrel Distortion + Configurable Chromatic Aberration Correction Shader (API 33+)
private const val BARREL_LENS_AGSL = """
uniform shader content;
uniform float2 resolution;
uniform float strength;
uniform float caStrength;

half4 main(float2 fragCoord) {
    float2 uv = (fragCoord / resolution) * 2.0 - 1.0;
    float r2 = dot(uv, uv);
    float k = 1.0 + strength * r2 + (strength * 0.35) * r2 * r2;
    float2 warped = uv * k;
    if (abs(warped.x) > 1.0 || abs(warped.y) > 1.0) {
        return half4(0.015, 0.025, 0.052, 1.0);
    }
    float ca = caStrength * r2;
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
 * Renders stereoscopic side-by-side (SBS) lens framing with AGSL barrel distortion + chromatic
 * aberration correction (API 33+), eye alignment X/Y offsets, adjustable screen separation,
 * and synchronized hand/gaze reticle INSIDE BOTH eye viewports!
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
    chromaticCorrection: Float = 0.018f,
    screenSeparationDp: Float = 3f,
    eyeAlignOffsetX: Float = 0f,
    eyeAlignOffsetY: Float = 0f,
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
                CompositionLocalProvider(LocalIsSecondaryVrEye provides false) {
                    LensEyeViewport(
                        ipdShift = -ipdShift + eyeAlignOffsetX,
                        offsetY = eyeAlignOffsetY,
                        fovScale = fovScale,
                        lensVignette = lensVignette,
                        barrelDistortion = barrelDistortion,
                        chromaticCorrection = chromaticCorrection,
                        handCursor = handCursor,
                        showHandReticle = showHandReticle,
                        modifier = Modifier.weight(1f).fillMaxHeight(),
                        content = content,
                    )
                }
                Box(
                    modifier = Modifier
                        .width(screenSeparationDp.coerceIn(0f, 18f).dp)
                        .fillMaxHeight()
                        .background(VoidBlack),
                )
                CompositionLocalProvider(LocalIsSecondaryVrEye provides true) {
                    LensEyeViewport(
                        ipdShift = ipdShift + eyeAlignOffsetX,
                        offsetY = eyeAlignOffsetY,
                        fovScale = fovScale,
                        lensVignette = lensVignette,
                        barrelDistortion = barrelDistortion,
                        chromaticCorrection = chromaticCorrection,
                        handCursor = handCursor,
                        showHandReticle = showHandReticle,
                        modifier = Modifier.weight(1f).fillMaxHeight(),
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
                    LensVignetteOverlay(strength = lensVignette * 0.28f)
                }
                if (showHandReticle && handCursor.isDetected) {
                    SpatialReticleOverlay(handCursor = handCursor)
                }
            }
        }
    }
}

@Composable
private fun LensEyeViewport(
    ipdShift: Float,
    offsetY: Float,
    fovScale: Float,
    lensVignette: Float,
    barrelDistortion: Float,
    chromaticCorrection: Float,
    handCursor: HandCursorState,
    showHandReticle: Boolean,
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

    val composeEffect = remember(runtimeShader, eyeSize, barrelDistortion, chromaticCorrection) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            runtimeShader != null &&
            eyeSize.width > 16 &&
            eyeSize.height > 16 &&
            barrelDistortion > 0.01f
        ) {
            runCatching {
                runtimeShader.setFloatUniform("resolution", eyeSize.width.toFloat(), eyeSize.height.toFloat())
                runtimeShader.setFloatUniform("strength", barrelDistortion.coerceIn(0f, 0.45f))
                runtimeShader.setFloatUniform("caStrength", chromaticCorrection.coerceIn(0f, 0.05f))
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
                translationY = offsetY
                renderEffect = composeEffect
            },
    ) {
        content()
        LensVignetteOverlay(strength = lensVignette)
        if (showHandReticle && handCursor.isDetected) {
            SpatialReticleOverlay(handCursor = handCursor)
        }
    }
}

@Composable
private fun SpatialReticleOverlay(handCursor: HandCursorState) {
    Canvas(modifier = Modifier.fillMaxSize()) {
        val cx = handCursor.normX * size.width
        val cy = handCursor.normY * size.height
        val color = when {
            handCursor.isPinching -> EmeraldLive
            handCursor.palmMenuProgress > 0.05f -> AuroraViolet
            handCursor.dwellProgress > 0.08f -> SunriseGold
            else -> AirCyan
        }
        val radius = if (handCursor.isPinching) 15f else 22f
        drawCircle(color = color.copy(alpha = 0.22f), radius = radius * 1.9f, center = Offset(cx, cy))
        drawCircle(color = color, radius = radius, center = Offset(cx, cy), style = Stroke(width = if (handCursor.isPinching) 5f else 3f))
        if (handCursor.dwellProgress > 0.02f) {
            drawArc(
                color = SunriseGold,
                startAngle = -90f,
                sweepAngle = handCursor.dwellProgress.coerceIn(0f, 1f) * 360f,
                useCenter = false,
                topLeft = Offset(cx - radius - 9f, cy - radius - 9f),
                size = Size((radius + 9f) * 2f, (radius + 9f) * 2f),
                style = Stroke(width = 5f, cap = StrokeCap.Round),
            )
        }
        if (handCursor.palmMenuProgress > 0.04f) {
            drawArc(
                color = AuroraViolet,
                startAngle = -90f,
                sweepAngle = handCursor.palmMenuProgress.coerceIn(0f, 1f) * 360f,
                useCenter = false,
                topLeft = Offset(cx - radius - 16f, cy - radius - 16f),
                size = Size((radius + 16f) * 2f, (radius + 16f) * 2f),
                style = Stroke(width = 4f, cap = StrokeCap.Round),
            )
        }
        drawCircle(color = color, radius = 4.5f, center = Offset(cx, cy))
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
