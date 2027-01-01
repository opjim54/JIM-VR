package com.example.ui.places

import android.graphics.RuntimeShader
import android.os.Build
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import com.example.core.GraphicsQuality
import com.example.core.HeadPose
import com.example.core.PlaceLightingMode
import com.example.core.VrEnvironment
import java.util.Calendar
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

// Optional AGSL RuntimeShader for rich undulating Aurora / Nebula / Ocean sky sheen (API 33+)
private const val AURORA_SKY_AGSL = """
uniform float2 resolution;
uniform float time;
uniform float yawShift;
uniform float brightness;
half4 main(float2 fragCoord) {
    float2 uv = fragCoord / resolution;
    float x = uv.x + yawShift * 0.25;
    float wave1 = sin(x * 7.5 + time * 0.55) * 0.08 + sin(x * 13.0 - time * 0.35) * 0.04;
    float wave2 = cos(x * 5.2 - time * 0.42) * 0.09 + sin(x * 11.0 + time * 0.6) * 0.03;
    float band1 = exp(-pow((uv.y - (0.30 + wave1)) * 7.5, 2.0));
    float band2 = exp(-pow((uv.y - (0.38 + wave2)) * 9.0, 2.0));
    half3 base = mix(half3(0.015, 0.028, 0.068), half3(0.008, 0.016, 0.042), half(uv.y));
    half3 c1 = half3(0.14, 0.96, 0.64) * half(band1 * 0.62);
    half3 c2 = half3(0.55, 0.38, 0.98) * half(band2 * 0.50);
    return half4((base + c1 + c2) * half(brightness), 1.0);
}
"""

private class PlaceParticlePool(count: Int, seed: Int) {
    val x = FloatArray(count)
    val y = FloatArray(count)
    val z = FloatArray(count)
    val speed = FloatArray(count)
    val phase = FloatArray(count)

    init {
        var s = seed.toLong() * 1103515245L + 12345L
        fun nextF(): Float {
            s = (s * 1664525L + 1013904223L) and 0x7FFFFFFFL
            return (s.toFloat() / 0x7FFFFFFFL.toFloat())
        }
        for (i in 0 until count) {
            x[i] = nextF()
            y[i] = nextF()
            z[i] = 0.25f + nextF() * 0.9f
            speed[i] = 0.4f + nextF() * 1.2f
            phase[i] = nextF() * 6.28318f
        }
    }
}

/**
 * Real-time 60 FPS animated 360°-parallax environment renderer covering ALL 20 Virtual Places
 * plus legacy environments. Uses zero-allocation pooled particles, optional AGSL shaders (API 33+),
 * Day/Sunset/Night/Auto lighting, brightness control, and adaptive quality tiers (LOW..ULTRA).
 */
@Composable
fun AnimatedPlaceRenderer(
    environment: VrEnvironment,
    headPose: HeadPose,
    lightingMode: PlaceLightingMode = PlaceLightingMode.AUTO,
    brightness: Float = 0.85f,
    quality: GraphicsQuality = GraphicsQuality.HIGH,
    animationScale: Float = 1.0f,
    modifier: Modifier = Modifier,
) {
    var timeSec by remember { mutableFloatStateOf(0f) }

    LaunchedEffect(animationScale) {
        if (animationScale <= 0.01f) return@LaunchedEffect
        var lastNs = 0L
        while (true) {
            withFrameNanos { now ->
                if (lastNs == 0L) {
                    lastNs = now
                    return@withFrameNanos
                }
                val dt = ((now - lastNs) / 1_000_000_000f).coerceIn(0f, 0.05f)
                lastNs = now
                timeSec += dt * animationScale.coerceIn(0.1f, 1.5f)
            }
        }
    }

    val effectiveLighting = remember(lightingMode, environment) {
        if (lightingMode != PlaceLightingMode.AUTO) {
            lightingMode
        } else {
            when (environment) {
                VrEnvironment.CINEMA, VrEnvironment.RAINY_ROOM, VrEnvironment.SPACE_STATION,
                VrEnvironment.NIGHT_SKY, VrEnvironment.CYBERPUNK_CITY, VrEnvironment.FIREPLACE_LOUNGE,
                VrEnvironment.AURORA, VrEnvironment.ROOFTOP_POOL, VrEnvironment.FUTURISTIC_CITY,
                VrEnvironment.NIGHT_STREET, VrEnvironment.OBSIDIAN -> PlaceLightingMode.NIGHT
                VrEnvironment.SUNSET_BEACH, VrEnvironment.JAPANESE_GARDEN, VrEnvironment.LAKESIDE_CABIN,
                VrEnvironment.DESERT_OASIS, VrEnvironment.LUXURY_APARTMENT, VrEnvironment.SUNSET_PENTHOUSE -> PlaceLightingMode.SUNSET
                else -> {
                    val h = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
                    when (h) {
                        in 6..15 -> PlaceLightingMode.DAY
                        in 16..18 -> PlaceLightingMode.SUNSET
                        else -> PlaceLightingMode.NIGHT
                    }
                }
            }
        }
    }

    val pool = remember(environment) { PlaceParticlePool(count = 160, seed = environment.ordinal + 7) }
    val pCount = (64 * quality.particleScale).toInt().coerceIn(20, pool.x.size)

    val auroraShader = remember {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            runCatching { RuntimeShader(AURORA_SKY_AGSL) }.getOrNull()
        } else {
            null
        }
    }

    val dimOverlay = (1f - brightness.coerceIn(0.25f, 1.2f)).coerceIn(0f, 0.72f)
    val bScale = brightness.coerceIn(0.35f, 1.18f)

    Box(modifier = modifier.fillMaxSize()) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            val yawFrac = (headPose.yawDeg / 180f) // wraps smoothly across 360°
            val shiftX = -yawFrac * w * 0.42f
            val shiftY = (headPose.pitchDeg / 65f) * h * 0.22f
            val horizonY = (h * 0.56f + shiftY).coerceIn(h * 0.22f, h * 0.85f)

            when (environment) {
                VrEnvironment.AURORA -> {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && auroraShader != null && quality != GraphicsQuality.LOW) {
                        auroraShader.setFloatUniform("resolution", w, h)
                        auroraShader.setFloatUniform("time", timeSec)
                        auroraShader.setFloatUniform("yawShift", yawFrac)
                        auroraShader.setFloatUniform("brightness", bScale)
                        drawRect(brush = ShaderBrush(auroraShader), size = size)
                    } else {
                        drawSkyGradient(Color(0xFF040B1A), Color(0xFF0C1F3A), Color(0xFF071326))
                        drawAuroraRibbons(timeSec, shiftX, horizonY)
                    }
                    drawStars(pool, pCount, timeSec, shiftX, horizonY * 0.9f, Color(0xFFE6F7FF))
                    drawMountainRange(horizonY, shiftX * 0.45f, Color(0xFF0A162B), 0.14f)
                    drawWaterReflection(horizonY, timeSec, Color(0xFF0E2B3D), Color(0xFF34F5A4), 0.35f)
                }

                VrEnvironment.TROPICAL_BEACH, VrEnvironment.SUNSET_BEACH, VrEnvironment.TROPICAL_ISLAND -> {
                    val isSunset = environment == VrEnvironment.SUNSET_BEACH || effectiveLighting == PlaceLightingMode.SUNSET
                    val isNight = effectiveLighting == PlaceLightingMode.NIGHT && environment != VrEnvironment.SUNSET_BEACH
                    val skyTop = when {
                        isNight -> Color(0xFF061026)
                        isSunset -> Color(0xFF2B1B4E)
                        else -> Color(0xFF0E6BB5)
                    }
                    val skyMid = when {
                        isNight -> Color(0xFF0E224A)
                        isSunset -> Color(0xFFD94F6D)
                        else -> Color(0xFF42B6E6)
                    }
                    val skyBot = when {
                        isNight -> Color(0xFF1A3A63)
                        isSunset -> Color(0xFFFFB25A)
                        else -> Color(0xFFA7E8F8)
                    }
                    drawSkyGradient(skyTop, skyMid, skyBot)
                    if (isNight) {
                        drawStars(pool, pCount / 2, timeSec, shiftX, horizonY * 0.85f, Color.White)
                    }
                    val sunColor = if (isNight) Color(0xFFD8E9FF) else if (isSunset) Color(0xFFFFD166) else Color(0xFFFFF6D6)
                    val sunX = wrapX(w * 0.52f + shiftX * 0.5f, w)
                    val sunY = horizonY - h * (if (isSunset) 0.08f else 0.24f)
                    drawCircle(
                        brush = Brush.radialGradient(
                            listOf(sunColor.copy(alpha = 0.9f), sunColor.copy(alpha = 0.25f), Color.Transparent),
                            center = Offset(sunX, sunY),
                            radius = h * 0.20f,
                        ),
                        radius = h * 0.20f,
                        center = Offset(sunX, sunY),
                    )
                    drawCircle(sunColor, radius = h * 0.048f, center = Offset(sunX, sunY))
                    drawClouds(pool, (pCount / 14).coerceAtLeast(3), timeSec, shiftX * 0.3f, horizonY * 0.58f, if (isSunset) Color(0xFFFFC1A6) else Color.White)
                    if (environment == VrEnvironment.TROPICAL_ISLAND) {
                        drawIslandSilhouette(horizonY, wrapX(w * 0.65f + shiftX * 0.55f, w), Color(0xFF0E3C37))
                    }
                    drawOceanWaves(
                        horizonY = horizonY,
                        timeSec = timeSec,
                        deepColor = if (isNight) Color(0xFF061B38) else if (isSunset) Color(0xFF193556) else Color(0xFF04799B),
                        shallowColor = if (isNight) Color(0xFF0E406B) else if (isSunset) Color(0xFFD96D6B) else Color(0xFF1BC7CE),
                        sunX = sunX,
                        glintColor = sunColor,
                    )
                    drawSandyShore(horizonY + h * 0.26f, timeSec, if (isNight) Color(0xFF1E2430) else if (isSunset) Color(0xFF6B4236) else Color(0xFFCFA572))
                    drawSwayingPalm(w * 0.14f + shiftX * 0.7f, h, h * 0.64f, timeSec, 0.25f, Color(0xFF091B18))
                    drawSwayingPalm(w * 0.88f + shiftX * 0.7f, h, h * 0.58f, timeSec + 1.4f, -0.3f, Color(0xFF091B18))
                    drawBirds(timeSec, shiftX * 0.45f, horizonY * 0.55f, Color(0xFF102030).copy(alpha = 0.72f))
                }

                VrEnvironment.SNOWY_FOREST -> {
                    val isNight = effectiveLighting == PlaceLightingMode.NIGHT
                    drawSkyGradient(
                        if (isNight) Color(0xFF081428) else Color(0xFF6C8FB8),
                        if (isNight) Color(0xFF172C4C) else Color(0xFFB5CBE2),
                        if (isNight) Color(0xFF284366) else Color(0xFFE6EFF7),
                    )
                    drawMountainRange(horizonY, shiftX * 0.35f, if (isNight) Color(0xFF1C304E) else Color(0xFF9EB4CE), 0.24f)
                    drawMountainRange(horizonY + h * 0.05f, shiftX * 0.55f, if (isNight) Color(0xFF253C5C) else Color(0xFFC9D9E8), 0.16f)
                    drawRect(
                        brush = Brush.verticalGradient(
                            listOf(if (isNight) Color(0xFF1E324D) else Color(0xFFDDE8F2), if (isNight) Color(0xFF0F1A2B) else Color(0xFFAAC1D6)),
                            startY = horizonY,
                            endY = h,
                        ),
                        topLeft = Offset(0f, horizonY),
                        size = Size(w, h - horizonY),
                    )
                    drawPineForest(horizonY + h * 0.08f, shiftX * 0.8f, timeSec, if (isNight) Color(0xFF0D2030) else Color(0xFF244354), snowCap = Color(0xFFEBF5FF))
                    drawFogBand(horizonY, timeSec, Color.White.copy(alpha = if (isNight) 0.12f else 0.26f))
                    drawFallingParticles(pool, pCount, timeSec, shiftX * 0.2f, windX = 28f, fallY = 65f, color = Color(0xFFF4FAFF), maxRadius = 4.6f, streak = false)
                }

                VrEnvironment.RAINY_ROOM -> {
                    // Cozy luxury night room looking out tall rain-streaked glass window
                    drawSkyGradient(Color(0xFF0B1322), Color(0xFF12233C), Color(0xFF1A2B45))
                    // Distant city lights outside
                    drawCitySkyline(horizonY, shiftX * 0.35f, Color(0xFF080E1A), Color(0xFFFFCA6C), 0.55f)
                    // Lightning occasional soft flash
                    val flashCycle = (timeSec * 0.19f) % 1f
                    if (flashCycle > 0.96f) {
                        val alpha = ((flashCycle - 0.96f) / 0.04f) * 0.28f
                        drawRect(Color(0xFFDCEEFF).copy(alpha = alpha))
                    }
                    // Slanted exterior rain streaks
                    drawFallingParticles(pool, pCount, timeSec, shiftX * 0.25f, windX = -32f, fallY = 390f, color = Color(0xFF9CD4FF).copy(alpha = 0.55f), maxRadius = 2.1f, streak = true)
                    // Glass droplets sliding slowly
                    for (i in 0 until (pCount / 3).coerceAtLeast(10)) {
                        val gx = wrapX(pool.x[i] * w + shiftX * 0.08f, w)
                        val gy = ((pool.y[i] * h + timeSec * (12f + pool.speed[i] * 18f)) % h)
                        drawCircle(Color(0xFFCDE9FF).copy(alpha = 0.34f), radius = 2.2f + pool.z[i] * 3.2f, center = Offset(gx, gy))
                    }
                    // Window frame & mullions
                    drawRect(Color(0xFF151214), Offset(0f, 0f), Size(w * 0.08f, h))
                    drawRect(Color(0xFF151214), Offset(w * 0.92f, 0f), Size(w * 0.08f, h))
                    drawRect(Color(0xFF1B1516), Offset(0f, h * 0.72f), Size(w, h * 0.28f))
                    drawLine(Color(0xFF1B1618), Offset(w * 0.35f + shiftX * 0.1f, 0f), Offset(w * 0.35f + shiftX * 0.1f, h * 0.72f), strokeWidth = 10f)
                    drawLine(Color(0xFF1B1618), Offset(w * 0.65f + shiftX * 0.1f, 0f), Offset(w * 0.65f + shiftX * 0.1f, h * 0.72f), strokeWidth = 10f)
                    // Warm flickering hearth glow on lower right corner
                    drawFireplaceHearth(w * 0.78f, h * 0.88f, timeSec, scale = 0.65f)
                }

                VrEnvironment.SPACE_STATION -> {
                    drawSkyGradient(Color(0xFF02040A), Color(0xFF060B1A), Color(0xFF03060E))
                    // Subtle nebula wash
                    drawCircle(
                        brush = Brush.radialGradient(
                            listOf(Color(0xFF7B4BFF).copy(alpha = 0.25f), Color.Transparent),
                            center = Offset(wrapX(w * 0.28f + shiftX * 0.3f, w), h * 0.30f + shiftY * 0.2f),
                            radius = w * 0.42f,
                        ),
                        radius = w * 0.42f,
                        center = Offset(wrapX(w * 0.28f + shiftX * 0.3f, w), h * 0.30f + shiftY * 0.2f),
                    )
                    drawStars(pool, pCount, timeSec, shiftX * 0.4f, h, Color(0xFFEAF4FF))
                    // Rotating Earth visible outside observation deck
                    val earthX = wrapX(w * 0.56f + shiftX * 0.5f, w)
                    val earthY = horizonY + h * 0.18f
                    val earthR = h * 0.46f
                    drawCircle(
                        brush = Brush.radialGradient(
                            listOf(Color(0xFF3FA9F5).copy(alpha = 0.45f), Color.Transparent),
                            center = Offset(earthX, earthY),
                            radius = earthR * 1.18f,
                        ),
                        radius = earthR * 1.18f,
                        center = Offset(earthX, earthY),
                    )
                    drawCircle(
                        brush = Brush.linearGradient(
                            listOf(Color(0xFF145DA0), Color(0xFF2E8BC0), Color(0xFF0B2545)),
                            start = Offset(earthX - earthR, earthY - earthR),
                            end = Offset(earthX + earthR, earthY + earthR),
                        ),
                        radius = earthR,
                        center = Offset(earthX, earthY),
                    )
                    // Drifting cloud bands over Earth
                    for (i in 0..4) {
                        val cy = earthY - earthR * 0.55f + i * earthR * 0.22f
                        val cx = earthX + sin(timeSec * 0.15f + i * 1.7f) * earthR * 0.28f
                        drawRoundRect(
                            Color.White.copy(alpha = 0.22f),
                            topLeft = Offset(cx - earthR * 0.26f, cy),
                            size = Size(earthR * 0.52f, earthR * 0.06f),
                            cornerRadius = CornerRadius(12f, 12f),
                        )
                    }
                    // Observation deck metallic ribs
                    val frameColor = Color(0xFF111827)
                    drawRect(frameColor, Offset(0f, h * 0.80f), Size(w, h * 0.20f))
                    drawLine(frameColor, Offset(0f, h * 0.06f), Offset(w, h * 0.06f), strokeWidth = 18f)
                    drawLine(frameColor, Offset(w * 0.22f + shiftX * 0.15f, 0f), Offset(w * 0.14f + shiftX * 0.15f, h * 0.80f), strokeWidth = 14f)
                    drawLine(frameColor, Offset(w * 0.78f + shiftX * 0.15f, 0f), Offset(w * 0.86f + shiftX * 0.15f, h * 0.80f), strokeWidth = 14f)
                    drawLine(Color(0xFF22E5FF).copy(alpha = 0.35f), Offset(0f, h * 0.80f), Offset(w, h * 0.80f), strokeWidth = 3f)
                    // Zero-G floating dust motes
                    drawFallingParticles(pool, pCount / 4, timeSec, shiftX * 0.1f, windX = 8f, fallY = -10f, color = Color(0xFF7BE8FF).copy(alpha = 0.45f), maxRadius = 2.6f, streak = false)
                }

                VrEnvironment.UNDERWATER_WORLD -> {
                    drawSkyGradient(Color(0xFF00557A), Color(0xFF00385E), Color(0xFF001428))
                    // Shimmering sun caustic beams from surface
                    for (i in 0..5) {
                        val bx = wrapX(w * (0.1f + i * 0.17f) + shiftX * 0.35f + sin(timeSec * 0.7f + i) * 24f, w)
                        val ray = Path().apply {
                            moveTo(bx - 16f, 0f)
                            lineTo(bx + 26f, 0f)
                            lineTo(bx + 90f, h * 0.85f)
                            lineTo(bx - 55f, h * 0.85f)
                            close()
                        }
                        drawPath(ray, Color(0xFF5AE8FF).copy(alpha = 0.08f + 0.04f * sin(timeSec * 1.1f + i)))
                    }
                    // Swaying kelp ribbons
                    for (k in 0..7) {
                        val baseX = wrapX(w * (k / 7.5f) + shiftX * 0.7f, w)
                        val path = Path().apply {
                            moveTo(baseX, h)
                            val sway = sin(timeSec * 1.4f + k) * 22f
                            quadraticTo(baseX + sway, h * 0.76f, baseX - sway * 0.6f, h * 0.56f + (k % 3) * 24f)
                        }
                        drawPath(path, Color(0xFF0A6B5D).copy(alpha = 0.75f), style = Stroke(width = 9f, cap = StrokeCap.Round))
                    }
                    // Schools of animated fish
                    for (f in 0 until (pCount / 5).coerceAtLeast(6)) {
                        val dir = if (f % 2 == 0) 1f else -1f
                        val fx = ((pool.x[f] * w + timeSec * (28f + pool.speed[f] * 30f) * dir + shiftX * 0.4f) % w + w) % w
                        val fy = h * (0.18f + pool.y[f] * 0.58f) + sin(timeSec * 2.1f + pool.phase[f]) * 12f
                        val col = if (f % 3 == 0) Color(0xFFFFA74D) else if (f % 3 == 1) Color(0xFF42F5C8) else Color(0xFFFFD166)
                        drawCircle(col.copy(alpha = 0.85f), radius = 4f + pool.z[f] * 4f, center = Offset(fx, fy))
                        drawLine(col.copy(alpha = 0.7f), Offset(fx, fy), Offset(fx - dir * 10f, fy + sin(timeSec * 10f + f) * 3f), strokeWidth = 4f, cap = StrokeCap.Round)
                    }
                    // Rising bubbles
                    drawFallingParticles(pool, pCount / 2, timeSec, shiftX * 0.2f, windX = 6f, fallY = -55f, color = Color(0xFFC2F7FF).copy(alpha = 0.55f), maxRadius = 5f, streak = false)
                }

                VrEnvironment.JAPANESE_GARDEN -> {
                    drawSkyGradient(Color(0xFF281E3E), Color(0xFF9C4A68), Color(0xFFFFB28A))
                    drawMountainRange(horizonY, shiftX * 0.3f, Color(0xFF4A2E4D), 0.14f)
                    // Torii gate silhouette
                    val tx = wrapX(w * 0.5f + shiftX * 0.55f, w)
                    drawLine(Color(0xFFB52B34), Offset(tx - 44f, horizonY + 18f), Offset(tx - 38f, horizonY - 62f), strokeWidth = 10f)
                    drawLine(Color(0xFFB52B34), Offset(tx + 44f, horizonY + 18f), Offset(tx + 38f, horizonY - 62f), strokeWidth = 10f)
                    drawRoundRect(Color(0xFFD63842), Offset(tx - 62f, horizonY - 68f), Size(124f, 12f), CornerRadius(6f, 6f))
                    drawRoundRect(Color(0xFF961E26), Offset(tx - 48f, horizonY - 46f), Size(96f, 8f), CornerRadius(4f, 4f))
                    // Rippling koi pond
                    drawWaterReflection(horizonY + 16f, timeSec, Color(0xFF262A40), Color(0xFFFFA0C5), 0.42f)
                    // Falling sakura petals
                    drawFallingParticles(pool, pCount, timeSec, shiftX * 0.25f, windX = 34f, fallY = 42f, color = Color(0xFFFFC1DC), maxRadius = 4.2f, streak = false)
                }

                VrEnvironment.WATERFALL -> {
                    drawSkyGradient(Color(0xFF2B6F99), Color(0xFF72BFE0), Color(0xFFC2ECFA))
                    drawMountainRange(horizonY, shiftX * 0.35f, Color(0xFF1F4E44), 0.28f)
                    val cx = wrapX(w * 0.5f + shiftX * 0.5f, w)
                    val fallW = w * 0.22f
                    // Multi-ribbon cascading water
                    drawRect(
                        brush = Brush.verticalGradient(listOf(Color(0xFFE0F8FF), Color(0xFF4DD0E1), Color(0xFF1E8FA8))),
                        topLeft = Offset(cx - fallW * 0.5f, horizonY - h * 0.22f),
                        size = Size(fallW, h * 0.44f),
                    )
                    for (r in 0..8) {
                        val rx = cx - fallW * 0.44f + (r / 8f) * fallW * 0.88f
                        val ryOff = (timeSec * (180f + r * 24f)) % (h * 0.42f)
                        drawLine(Color.White.copy(alpha = 0.6f), Offset(rx, horizonY - h * 0.22f + ryOff), Offset(rx, horizonY - h * 0.14f + ryOff), strokeWidth = 5f, cap = StrokeCap.Round)
                    }
                    // Pool + rising mist
                    drawWaterReflection(horizonY + h * 0.20f, timeSec, Color(0xFF0A4D5E), Color(0xFF8BF0FF), 0.38f)
                    drawFogBand(horizonY + h * 0.18f, timeSec, Color.White.copy(alpha = 0.32f))
                    // Subtle rainbow sheen
                    drawArc(
                        color = Color(0xFFFFA726).copy(alpha = 0.18f),
                        startAngle = 200f, sweepAngle = 140f, useCenter = false,
                        topLeft = Offset(cx - 110f, horizonY - 20f), size = Size(220f, 160f),
                        style = Stroke(width = 6f),
                    )
                }

                VrEnvironment.FIREPLACE_LOUNGE -> {
                    drawSkyGradient(Color(0xFF1A0D0A), Color(0xFF2E140B), Color(0xFF140907))
                    // Warm flickering ambient wall wash
                    val flick = 0.85f + 0.15f * sin(timeSec * 9.3f) * cos(timeSec * 5.7f)
                    drawCircle(
                        brush = Brush.radialGradient(
                            listOf(Color(0xFFFF8A2B).copy(alpha = 0.42f * flick), Color.Transparent),
                            center = Offset(w * 0.5f + shiftX * 0.3f, h * 0.68f),
                            radius = w * 0.62f,
                        ),
                        radius = w * 0.62f,
                        center = Offset(w * 0.5f + shiftX * 0.3f, h * 0.68f),
                    )
                    drawFireplaceHearth(w * 0.5f + shiftX * 0.4f, h * 0.82f, timeSec, scale = 1.25f)
                    drawFallingParticles(pool, pCount / 2, timeSec, shiftX * 0.15f, windX = 12f, fallY = -68f, color = Color(0xFFFFB74D).copy(alpha = 0.8f), maxRadius = 3.2f, streak = false)
                }

                VrEnvironment.CYBERPUNK_CITY, VrEnvironment.NIGHT_STREET -> {
                    drawSkyGradient(Color(0xFF0A051A), Color(0xFF1F0936), Color(0xFF0E142E))
                    drawCitySkyline(horizonY, shiftX * 0.45f, Color(0xFF090614), Color(0xFFFF4DA6), 0.85f)
                    drawCitySkyline(horizonY + 18f, shiftX * 0.72f, Color(0xFF0C0A1E), Color(0xFF22E5FF), 0.70f)
                    // Flying light trails
                    for (t in 0..7) {
                        val dir = if (t % 2 == 0) 1f else -1f
                        val lx = ((timeSec * (160f + t * 28f) * dir + t * 140f) % (w + 160f) + (w + 160f)) % (w + 160f) - 80f
                        val ly = horizonY - h * (0.05f + (t % 4) * 0.08f)
                        val col = if (dir > 0) Color(0xFF22E5FF) else Color(0xFFFF4DA6)
                        drawLine(col.copy(alpha = 0.8f), Offset(lx, ly), Offset(lx - dir * 56f, ly), strokeWidth = 3.5f, cap = StrokeCap.Round)
                    }
                    // Wet reflective ground
                    drawWaterReflection(horizonY + 24f, timeSec * 1.4f, Color(0xFF0B0718), Color(0xFFFF4DA6), 0.44f)
                    drawFallingParticles(pool, pCount, timeSec, shiftX * 0.2f, windX = -18f, fallY = 420f, color = Color(0xFF7BE8FF).copy(alpha = 0.38f), maxRadius = 1.9f, streak = true)
                }

                VrEnvironment.FUTURISTIC_CITY, VrEnvironment.FUTURE_PLAZA -> {
                    drawSkyGradient(Color(0xFF02111D), Color(0xFF062940), Color(0xFF0C4866))
                    drawCitySkyline(horizonY, shiftX * 0.45f, Color(0xFF041C2B), Color(0xFF22E5FF), 0.75f)
                    drawGridHorizon(horizonY, timeSec, shiftX, Color(0xFF22E5FF).copy(alpha = 0.25f))
                    drawFallingParticles(pool, pCount / 3, timeSec, shiftX * 0.25f, windX = 20f, fallY = -12f, color = Color(0xFF34F5A4).copy(alpha = 0.6f), maxRadius = 2.5f, streak = false)
                }

                VrEnvironment.ROOFTOP_POOL -> {
                    drawSkyGradient(Color(0xFF09122A), Color(0xFF1D244D), Color(0xFF3C2D63))
                    drawStars(pool, pCount / 2, timeSec, shiftX * 0.2f, horizonY * 0.8f, Color.White)
                    drawCitySkyline(horizonY, shiftX * 0.45f, Color(0xFF0D1126), Color(0xFFFFCA6C), 0.65f)
                    // Glowing infinity pool
                    drawWaterReflection(horizonY + 12f, timeSec, Color(0xFF074C6B), Color(0xFF22E5FF), 0.62f)
                }

                VrEnvironment.LUXURY_APARTMENT, VrEnvironment.SUNSET_PENTHOUSE -> {
                    drawSkyGradient(Color(0xFF26122E), Color(0xFF8C3654), Color(0xFFFF9B54))
                    drawCitySkyline(horizonY + 8f, shiftX * 0.42f, Color(0xFF170D21), Color(0xFFFFD166), 0.72f)
                    drawWaterReflection(horizonY + 26f, timeSec * 0.5f, Color(0xFF1D1020), Color(0xFFFFB25A), 0.28f)
                    drawFallingParticles(pool, pCount / 5, timeSec, shiftX * 0.1f, windX = 6f, fallY = -8f, color = Color(0xFFFFE0A3).copy(alpha = 0.35f), maxRadius = 2.4f, streak = false)
                }

                VrEnvironment.NIGHT_SKY -> {
                    drawSkyGradient(Color(0xFF02040E), Color(0xFF0A1130), Color(0xFF131D47))
                    // Milky Way glow band
                    drawLine(Color(0xFF9172FF).copy(alpha = 0.14f), Offset(0f, h * 0.62f), Offset(w, h * 0.08f), strokeWidth = h * 0.28f, cap = StrokeCap.Round)
                    drawStars(pool, pCount, timeSec, shiftX * 0.5f, horizonY, Color(0xFFF3F8FF))
                    // Shooting star
                    val meteorT = (timeSec * 0.25f) % 1f
                    if (meteorT < 0.25f) {
                        val p = meteorT / 0.25f
                        val mx = w * (0.15f + p * 0.6f)
                        val my = h * (0.08f + p * 0.26f)
                        drawLine(Color.White.copy(alpha = 1f - p), Offset(mx, my), Offset(mx - 42f, my - 18f), strokeWidth = 3f, cap = StrokeCap.Round)
                    }
                    drawMountainRange(horizonY + 12f, shiftX * 0.4f, Color(0xFF060914), 0.15f)
                }

                VrEnvironment.LAKESIDE_CABIN -> {
                    drawSkyGradient(Color(0xFF1B1A3C), Color(0xFF6B3E5E), Color(0xFFE6915B))
                    drawMountainRange(horizonY, shiftX * 0.35f, Color(0xFF1D2436), 0.20f)
                    drawPineForest(horizonY + 6f, shiftX * 0.62f, timeSec, Color(0xFF0E1C22), snowCap = null)
                    drawWaterReflection(horizonY + 16f, timeSec * 0.6f, Color(0xFF162238), Color(0xFFFFBC52), 0.38f)
                    // Glowing fireflies
                    for (i in 0 until (pCount / 3).coerceAtLeast(8)) {
                        val fx = wrapX(pool.x[i] * w + sin(timeSec * 0.9f + pool.phase[i]) * 26f + shiftX * 0.3f, w)
                        val fy = horizonY * 0.72f + pool.y[i] * h * 0.4f + cos(timeSec * 1.1f + pool.phase[i]) * 18f
                        val pulse = (0.35f + 0.65f * sin(timeSec * 3.2f + pool.phase[i])).coerceAtLeast(0f)
                        drawCircle(Color(0xFFFFEE75).copy(alpha = pulse * 0.85f), radius = 3.2f, center = Offset(fx, fy))
                    }
                }

                VrEnvironment.DESERT_OASIS -> {
                    drawSkyGradient(Color(0xFF3E3B6B), Color(0xFFE68345), Color(0xFFFFD07A))
                    val sunX = wrapX(w * 0.48f + shiftX * 0.3f, w)
                    drawCircle(Color(0xFFFFF0C2), radius = h * 0.055f, center = Offset(sunX, horizonY - h * 0.14f))
                    drawMountainRange(horizonY, shiftX * 0.42f, Color(0xFFB36B36), 0.12f)
                    drawRect(Color(0xFFD6934C), Offset(0f, horizonY), Size(w, h - horizonY))
                    // Shimmering oasis water
                    drawWaterReflection(horizonY + h * 0.22f, timeSec * 0.9f, Color(0xFF0E6C7A), Color(0xFFFFD57A), 0.35f)
                    drawSwayingPalm(w * 0.24f + shiftX * 0.65f, horizonY + h * 0.26f, h * 0.34f, timeSec, 0.2f, Color(0xFF2D2212))
                    drawFallingParticles(pool, pCount / 3, timeSec, shiftX * 0.2f, windX = 56f, fallY = 8f, color = Color(0xFFFFE1A8).copy(alpha = 0.28f), maxRadius = 2.6f, streak = false)
                }

                VrEnvironment.MOUNTAIN_VALLEY, VrEnvironment.RIVER -> {
                    drawSkyGradient(Color(0xFF1F66A3), Color(0xFF69B0DC), Color(0xFFCDE9F5))
                    drawClouds(pool, (pCount / 14).coerceAtLeast(3), timeSec, shiftX * 0.28f, horizonY * 0.55f, Color.White)
                    drawMountainRange(horizonY, shiftX * 0.3f, Color(0xFF2D4F6E), 0.28f)
                    drawMountainRange(horizonY + 24f, shiftX * 0.5f, Color(0xFF205E47), 0.18f)
                    drawFogBand(horizonY + 10f, timeSec, Color.White.copy(alpha = 0.22f))
                    drawWaterReflection(horizonY + h * 0.14f, timeSec, Color(0xFF165F7A), Color(0xFF9EEFFF), 0.32f)
                    drawBirds(timeSec, shiftX * 0.4f, horizonY * 0.48f, Color(0xFF1E2D3B).copy(alpha = 0.65f))
                }

                VrEnvironment.CINEMA -> {
                    drawSkyGradient(Color(0xFF08060C), Color(0xFF130D19), Color(0xFF050408))
                    // Volumetric projector beam glow
                    val beam = Path().apply {
                        moveTo(w * 0.5f, h * 0.08f)
                        lineTo(w * 0.12f, h * 0.56f)
                        lineTo(w * 0.88f, h * 0.56f)
                        close()
                    }
                    drawPath(beam, Color(0xFF7B9CFF).copy(alpha = 0.07f + 0.02f * sin(timeSec * 1.8f)))
                    // Glowing theater aisle LEDs
                    for (i in 0..8) {
                        val frac = i / 8f
                        val y = h * (0.58f + frac * 0.40f)
                        val xOff = (frac * 0.34f + 0.12f) * w
                        drawCircle(Color(0xFFFF6178).copy(alpha = 0.5f), radius = 3.5f + frac * 3f, center = Offset(w * 0.5f - xOff, y))
                        drawCircle(Color(0xFFFF6178).copy(alpha = 0.5f), radius = 3.5f + frac * 3f, center = Offset(w * 0.5f + xOff, y))
                    }
                }

                VrEnvironment.OBSIDIAN -> {
                    drawSkyGradient(Color(0xFF04070F), Color(0xFF0B1326), Color(0xFF050811))
                    drawGridHorizon(horizonY, timeSec * 0.6f, shiftX, Color(0xFF9172FF).copy(alpha = 0.2f))
                    drawStars(pool, pCount / 3, timeSec, shiftX * 0.25f, horizonY, Color(0xFF7CE8FF))
                }
            }
        }

        // Gentle atmospheric brightness & legibility scrim
        if (dimOverlay > 0.01f) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0xFF04070F).copy(alpha = dimOverlay)),
            )
        }
    }
}

private fun wrapX(x: Float, width: Float): Float = ((x % width) + width) % width

private fun DrawScope.drawSkyGradient(top: Color, mid: Color, bot: Color) {
    drawRect(brush = Brush.verticalGradient(listOf(top, mid, bot)))
}

private fun DrawScope.drawStars(pool: PlaceParticlePool, count: Int, timeSec: Float, shiftX: Float, maxY: Float, color: Color) {
    for (i in 0 until count) {
        val sx = wrapX(pool.x[i] * size.width + shiftX, size.width)
        val sy = pool.y[i] * maxY
        val twinkle = 0.35f + 0.65f * (0.5f + 0.5f * sin(timeSec * (1.2f + pool.speed[i]) + pool.phase[i]))
        drawCircle(color.copy(alpha = twinkle), radius = 0.9f + pool.z[i] * 2.1f, center = Offset(sx, sy))
    }
}

private fun DrawScope.drawAuroraRibbons(timeSec: Float, shiftX: Float, horizonY: Float) {
    val colors = listOf(Color(0xFF34F5A4), Color(0xFF22E5FF), Color(0xFF9172FF))
    colors.forEachIndexed { idx, col ->
        val path = Path()
        val baseY = horizonY * (0.34f + idx * 0.14f)
        path.moveTo(0f, baseY)
        val steps = 16
        for (s in 0..steps) {
            val fx = s / steps.toFloat()
            val x = fx * size.width
            val y = baseY + sin(fx * 6.28f + timeSec * (0.5f + idx * 0.15f) + shiftX * 0.008f) * 34f
            path.lineTo(x, y)
        }
        drawPath(path, col.copy(alpha = 0.24f), style = Stroke(width = 36f, cap = StrokeCap.Round))
    }
}

private fun DrawScope.drawClouds(pool: PlaceParticlePool, count: Int, timeSec: Float, shiftX: Float, maxY: Float, color: Color) {
    for (i in 0 until count) {
        val cx = wrapX(pool.x[i] * size.width + timeSec * (8f + pool.speed[i] * 10f) + shiftX, size.width)
        val cy = maxY * (0.22f + (i % 3) * 0.25f)
        val rw = size.width * (0.12f + pool.z[i] * 0.08f)
        drawRoundRect(
            color = color.copy(alpha = 0.28f),
            topLeft = Offset(cx - rw * 0.5f, cy),
            size = Size(rw, rw * 0.22f),
            cornerRadius = CornerRadius(rw * 0.15f, rw * 0.15f),
        )
    }
}

private fun DrawScope.drawBirds(timeSec: Float, shiftX: Float, baseY: Float, color: Color) {
    for (i in 0..4) {
        val bx = wrapX(size.width * (0.1f + i * 0.18f) + timeSec * (26f + i * 5f) + shiftX, size.width)
        val by = baseY + sin(timeSec * 1.4f + i * 1.9f) * 18f + (i % 3) * 16f
        val wing = sin(timeSec * 8f + i * 2.1f) * 6f
        drawLine(color, Offset(bx - 10f, by + wing), Offset(bx, by), strokeWidth = 2.2f, cap = StrokeCap.Round)
        drawLine(color, Offset(bx, by), Offset(bx + 10f, by + wing), strokeWidth = 2.2f, cap = StrokeCap.Round)
    }
}

private fun DrawScope.drawMountainRange(horizonY: Float, shiftX: Float, color: Color, heightFrac: Float) {
    val path = Path().apply {
        moveTo(0f, size.height)
        val segs = 12
        for (i in 0..segs) {
            val fx = i / segs.toFloat()
            val x = fx * size.width
            val peak = (sin(fx * 11.5f + shiftX * 0.012f) * 0.5f + 0.5f) * (size.height * heightFrac)
            lineTo(x, horizonY - peak)
        }
        lineTo(size.width, size.height)
        close()
    }
    drawPath(path, color)
}

private fun DrawScope.drawIslandSilhouette(horizonY: Float, cx: Float, color: Color) {
    val path = Path().apply {
        moveTo(cx - 110f, horizonY + 4f)
        quadraticTo(cx, horizonY - 46f, cx + 110f, horizonY + 4f)
        close()
    }
    drawPath(path, color)
}

private fun DrawScope.drawOceanWaves(horizonY: Float, timeSec: Float, deepColor: Color, shallowColor: Color, sunX: Float, glintColor: Color) {
    drawRect(
        brush = Brush.verticalGradient(listOf(deepColor, shallowColor), startY = horizonY, endY = size.height),
        topLeft = Offset(0f, horizonY),
        size = Size(size.width, size.height - horizonY),
    )
    // Animated shimmering sun path & rolling foam lines
    for (i in 0..9) {
        val f = i / 9f
        val y = horizonY + f * f * (size.height * 0.30f)
        val glintW = 24f + f * 120f + sin(timeSec * 3.2f + i) * 14f
        drawLine(glintColor.copy(alpha = (0.38f - f * 0.22f).coerceAtLeast(0.08f)), Offset(sunX - glintW * 0.5f, y), Offset(sunX + glintW * 0.5f, y), strokeWidth = 2.5f + f * 2f)
        val foamShift = sin(timeSec * 1.6f + i * 0.8f) * 24f
        drawLine(Color.White.copy(alpha = 0.16f + f * 0.22f), Offset(0f, y + 6f + foamShift * 0.15f), Offset(size.width, y + 6f - foamShift * 0.15f), strokeWidth = 1.6f + f * 2.4f)
    }
}

private fun DrawScope.drawSandyShore(startY: Float, timeSec: Float, sandColor: Color) {
    val sway = sin(timeSec * 1.4f) * 10f
    val path = Path().apply {
        moveTo(0f, startY + sway)
        quadraticTo(size.width * 0.5f, startY - 18f - sway, size.width, startY + sway)
        lineTo(size.width, size.height)
        lineTo(0f, size.height)
        close()
    }
    drawPath(path, sandColor)
    drawLine(Color.White.copy(alpha = 0.45f), Offset(0f, startY + sway), Offset(size.width, startY + sway), strokeWidth = 5f)
}

private fun DrawScope.drawSwayingPalm(baseX: Float, baseY: Float, trunkH: Float, timeSec: Float, lean: Float, color: Color) {
    val sway = sin(timeSec * 1.25f) * 14f
    val topX = baseX + trunkH * lean + sway
    val topY = baseY - trunkH
    val trunk = Path().apply {
        moveTo(baseX, baseY)
        quadraticTo(baseX + trunkH * lean * 0.4f, baseY - trunkH * 0.55f, topX, topY)
    }
    drawPath(trunk, color, style = Stroke(width = 16f, cap = StrokeCap.Round))
    for (i in 0..5) {
        val ang = -2.6f + i * 0.92f + sin(timeSec * 1.9f + i) * 0.08f
        val len = 68f + (i % 2) * 18f
        val ex = topX + cos(ang) * len
        val ey = topY + sin(ang) * len + 26f
        val leaf = Path().apply {
            moveTo(topX, topY)
            quadraticTo(topX + cos(ang) * len * 0.55f, topY + sin(ang) * len * 0.4f - 18f, ex, ey)
        }
        drawPath(leaf, color, style = Stroke(width = 8f, cap = StrokeCap.Round))
    }
}

private fun DrawScope.drawWaterReflection(horizonY: Float, timeSec: Float, baseColor: Color, highlightColor: Color, alpha: Float) {
    drawRect(
        brush = Brush.verticalGradient(listOf(baseColor, Color(0xFF030812)), startY = horizonY, endY = size.height),
        topLeft = Offset(0f, horizonY),
        size = Size(size.width, size.height - horizonY),
    )
    for (i in 0..7) {
        val f = i / 7f
        val y = horizonY + f * (size.height - horizonY) * 0.85f
        val xOff = sin(timeSec * 1.8f + i * 1.1f) * 32f
        drawLine(highlightColor.copy(alpha = alpha * (1f - f * 0.6f)), Offset(size.width * 0.2f + xOff, y), Offset(size.width * 0.8f + xOff, y), strokeWidth = 2.2f + f * 1.8f)
    }
}

private fun DrawScope.drawPineForest(baseY: Float, shiftX: Float, timeSec: Float, treeColor: Color, snowCap: Color?) {
    val count = 14
    for (i in 0 until count) {
        val tx = wrapX((i / count.toFloat()) * size.width + shiftX, size.width)
        val th = size.height * (0.18f + (i % 3) * 0.08f)
        val sway = sin(timeSec * 1.1f + i * 0.7f) * 4f
        val p = Path().apply {
            moveTo(tx + sway, baseY - th)
            lineTo(tx - th * 0.28f, baseY)
            lineTo(tx + th * 0.28f, baseY)
            close()
        }
        drawPath(p, treeColor)
        if (snowCap != null) {
            val cap = Path().apply {
                moveTo(tx + sway, baseY - th)
                lineTo(tx - th * 0.14f, baseY - th * 0.56f)
                lineTo(tx + th * 0.14f, baseY - th * 0.56f)
                close()
            }
            drawPath(cap, snowCap.copy(alpha = 0.85f))
        }
    }
}

private fun DrawScope.drawCitySkyline(horizonY: Float, shiftX: Float, bodyColor: Color, windowColor: Color, glowAlpha: Float) {
    val count = 16
    val bw = size.width / count
    for (i in 0 until count) {
        val bx = wrapX(i * bw + shiftX, size.width)
        val bh = size.height * (0.12f + ((i * 37) % 10) * 0.025f)
        drawRect(bodyColor, Offset(bx, horizonY - bh), Size(bw + 2f, bh + 18f))
        // Lit windows
        val rows = (bh / 16f).toInt().coerceAtMost(8)
        for (r in 1..rows) {
            if ((i + r) % 2 == 0) {
                drawRect(windowColor.copy(alpha = glowAlpha * 0.6f), Offset(bx + bw * 0.24f, horizonY - bh + r * 14f), Size(bw * 0.18f, 5f))
            }
            if ((i * 2 + r) % 3 == 0) {
                drawRect(windowColor.copy(alpha = glowAlpha * 0.5f), Offset(bx + bw * 0.58f, horizonY - bh + r * 14f), Size(bw * 0.18f, 5f))
            }
        }
    }
}

private fun DrawScope.drawFogBand(centerY: Float, timeSec: Float, color: Color) {
    val drift = sin(timeSec * 0.35f) * 32f
    drawRect(
        brush = Brush.verticalGradient(listOf(Color.Transparent, color, Color.Transparent), startY = centerY - 60f + drift * 0.2f, endY = centerY + 60f),
        topLeft = Offset(0f, centerY - 60f),
        size = Size(size.width, 120f),
    )
}

private fun DrawScope.drawGridHorizon(horizonY: Float, timeSec: Float, shiftX: Float, color: Color) {
    val vanishX = size.width * 0.5f + shiftX * 0.15f
    for (i in -6..6) {
        drawLine(color, Offset(vanishX, horizonY), Offset(vanishX + i * size.width * 0.18f, size.height), strokeWidth = 1.6f)
    }
    val scroll = (timeSec * 0.45f) % 1f
    for (r in 0..7) {
        val f = ((r + scroll) / 8f)
        val y = horizonY + f * f * (size.height - horizonY)
        drawLine(color.copy(alpha = f * 0.85f), Offset(0f, y), Offset(size.width, y), strokeWidth = 1.4f)
    }
}

private fun DrawScope.drawFireplaceHearth(cx: Float, baseY: Float, timeSec: Float, scale: Float) {
    val flick1 = sin(timeSec * 11f) * 6f * scale
    val flick2 = cos(timeSec * 14.5f) * 8f * scale
    // Dark wood log base
    drawRoundRect(Color(0xFF3E2216), Offset(cx - 48f * scale, baseY - 12f * scale), Size(96f * scale, 18f * scale), CornerRadius(8f, 8f))
    // Outer orange flame
    val outer = Path().apply {
        moveTo(cx - 34f * scale, baseY - 8f * scale)
        quadraticTo(cx - 28f * scale, baseY - 62f * scale, cx + flick1, baseY - 98f * scale)
        quadraticTo(cx + 28f * scale, baseY - 62f * scale, cx + 34f * scale, baseY - 8f * scale)
        close()
    }
    drawPath(outer, Color(0xFFFF6A00).copy(alpha = 0.85f))
    // Inner bright gold core
    val inner = Path().apply {
        moveTo(cx - 18f * scale, baseY - 10f * scale)
        quadraticTo(cx - 12f * scale, baseY - 40f * scale, cx + flick2 * 0.6f, baseY - 62f * scale)
        quadraticTo(cx + 12f * scale, baseY - 40f * scale, cx + 18f * scale, baseY - 10f * scale)
        close()
    }
    drawPath(inner, Color(0xFFFFE066).copy(alpha = 0.92f))
}

private fun DrawScope.drawFallingParticles(
    pool: PlaceParticlePool,
    count: Int,
    timeSec: Float,
    shiftX: Float,
    windX: Float,
    fallY: Float,
    color: Color,
    maxRadius: Float,
    streak: Boolean,
) {
    val w = size.width
    val h = size.height
    for (i in 0 until count) {
        val px = wrapX(pool.x[i] * w + timeSec * windX * pool.speed[i] + shiftX, w)
        val rawY = pool.y[i] * h + timeSec * fallY * pool.speed[i]
        val py = ((rawY % h) + h) % h
        if (streak) {
            drawLine(color, Offset(px, py), Offset(px - windX * 0.08f, py - 16f), strokeWidth = maxRadius, cap = StrokeCap.Round)
        } else {
            drawCircle(color.copy(alpha = (0.35f + pool.z[i] * 0.6f).coerceIn(0f, 1f)), radius = 1.2f + pool.z[i] * maxRadius, center = Offset(px, py))
        }
    }
}
