package com.jimvr.xr.ui.theme

import android.graphics.BitmapFactory
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.HelpOutline
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jimvr.xr.R
import com.jimvr.xr.data.AppLang
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Original JIM-VR "Optic Obsidian & Astral Glass" Design Token System.
 */
object JimVrColors {
    val ObsidianVoid = Color(0xFF070B12)
    val DeepSapphire = Color(0xFF0D1526)
    val GlassSlate = Color(0xD6111A2E)
    val ElevatedGlass = Color(0xE01A2742)
    val OpticCyan = Color(0xFF38BDF8)
    val PrismIndigo = Color(0xFF818CF8)
    val CinemaAmber = Color(0xFFF59E0B)
    val SignalEmerald = Color(0xFF10B981)
    val AlertCrimson = Color(0xFFEF4444)
    val TextPrimary = Color(0xFFF8FAFC)
    val TextSecondary = Color(0xFFCBD5E1)
    val TextMuted = Color(0xFF94A3B8)
    val SpecularTop = Color(0x38FFFFFF)
    val SpecularBottom = Color(0x0DFFFFFF)
}

val SpaceGroteskFont = FontFamily(Font(R.font.space_grotesk, FontWeight.Normal))
val HindSiliguriFont = FontFamily(Font(R.font.hind_siliguri, FontWeight.Normal))
val JetBrainsMonoFont = FontFamily(Font(R.font.jetbrains_mono, FontWeight.Normal))

fun jimVrTypography(lang: AppLang): Typography {
    // Use Hind Siliguri everywhere in Bangla so Bengali script never falls back to mismatched system fonts
    val display = if (lang == AppLang.BN) HindSiliguriFont else SpaceGroteskFont
    val body = HindSiliguriFont
    return Typography(
        displaySmall = TextStyle(fontFamily = display, fontWeight = FontWeight.Bold, fontSize = 28.sp, lineHeight = 36.sp),
        headlineSmall = TextStyle(fontFamily = display, fontWeight = FontWeight.Bold, fontSize = 22.sp, lineHeight = 30.sp),
        titleLarge = TextStyle(fontFamily = display, fontWeight = FontWeight.SemiBold, fontSize = 18.sp, lineHeight = 26.sp),
        titleMedium = TextStyle(fontFamily = body, fontWeight = FontWeight.SemiBold, fontSize = 15.sp, lineHeight = 22.sp),
        bodyLarge = TextStyle(fontFamily = body, fontWeight = FontWeight.Normal, fontSize = 15.sp, lineHeight = 23.sp),
        bodyMedium = TextStyle(fontFamily = body, fontWeight = FontWeight.Normal, fontSize = 13.sp, lineHeight = 20.sp),
        labelLarge = TextStyle(fontFamily = body, fontWeight = FontWeight.SemiBold, fontSize = 13.sp, lineHeight = 18.sp),
        labelSmall = TextStyle(fontFamily = JetBrainsMonoFont, fontWeight = FontWeight.Medium, fontSize = 11.sp, lineHeight = 15.sp)
    )
}

private val JimVrDarkScheme = darkColorScheme(
    primary = JimVrColors.OpticCyan,
    onPrimary = Color(0xFF04131E),
    secondary = JimVrColors.PrismIndigo,
    onSecondary = Color.White,
    tertiary = JimVrColors.CinemaAmber,
    background = JimVrColors.ObsidianVoid,
    onBackground = JimVrColors.TextPrimary,
    surface = JimVrColors.DeepSapphire,
    onSurface = JimVrColors.TextPrimary,
    surfaceVariant = Color(0xFF1A253D),
    onSurfaceVariant = JimVrColors.TextSecondary,
    error = JimVrColors.AlertCrimson
)

@Composable
fun JimVrTheme(
    lang: AppLang,
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = JimVrDarkScheme,
        typography = jimVrTypography(lang),
        content = content
    )
}

/**
 * Vision-inspired frosted glass card with directional top-lit specular border.
 */
@Composable
fun SpatialGlassCard(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 22.dp,
    elevated: Boolean = false,
    accentBorder: Color? = null,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val shape = RoundedCornerShape(cornerRadius)
    val borderBrush = if (accentBorder != null) {
        Brush.linearGradient(listOf(accentBorder.copy(alpha = 0.72f), accentBorder.copy(alpha = 0.22f)))
    } else {
        Brush.verticalGradient(listOf(JimVrColors.SpecularTop, JimVrColors.SpecularBottom))
    }
    val fillBrush = Brush.verticalGradient(
        if (elevated) listOf(Color(0xE81E2D4C), Color(0xDC111B30))
        else listOf(Color(0xDC142038), Color(0xD40C1424))
    )

    Column(
        modifier = modifier
            .clip(shape)
            .background(fillBrush)
            .border(1.dp, borderBrush, shape)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(16.dp),
        content = content
    )
}

/**
 * Original JIM-VR Optic Horizon Vector Brand Mark composable (scalable, razor-sharp, dark/light safe).
 */
@Composable
fun JimVrBrandMark(
    modifier: Modifier = Modifier,
    size: Dp = 44.dp
) {
    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        // Ambient optical halo
        drawCircle(
            brush = Brush.radialGradient(
                listOf(JimVrColors.OpticCyan.copy(alpha = 0.28f), Color.Transparent),
                center = Offset(w * 0.5f, h * 0.5f),
                radius = w * 0.55f
            )
        )
        // Curved sleek visor shell
        val visor = Path().apply {
            moveTo(w * 0.16f, h * 0.34f)
            quadraticTo(w * 0.50f, h * 0.24f, w * 0.84f, h * 0.34f)
            cubicTo(w * 0.94f, h * 0.38f, w * 0.94f, h * 0.66f, w * 0.82f, h * 0.70f)
            lineTo(w * 0.64f, h * 0.70f)
            quadraticTo(w * 0.50f, h * 0.56f, w * 0.36f, h * 0.70f)
            lineTo(w * 0.18f, h * 0.70f)
            cubicTo(w * 0.06f, h * 0.66f, w * 0.06f, h * 0.38f, w * 0.16f, h * 0.34f)
            close()
        }
        drawPath(
            path = visor,
            brush = Brush.linearGradient(listOf(Color(0xFF172C4D), Color(0xFF0C1629)))
        )
        drawPath(
            path = visor,
            brush = Brush.horizontalGradient(listOf(JimVrColors.OpticCyan, Color(0xFFE0F2FE), JimVrColors.PrismIndigo)),
            style = Stroke(width = w * 0.045f)
        )
        // Intersecting stereoscopic horizon light waves
        val waveA = Path().apply {
            moveTo(w * 0.22f, h * 0.50f)
            cubicTo(w * 0.36f, h * 0.38f, w * 0.44f, h * 0.44f, w * 0.50f, h * 0.50f)
            cubicTo(w * 0.56f, h * 0.56f, w * 0.64f, h * 0.62f, w * 0.78f, h * 0.50f)
        }
        val waveB = Path().apply {
            moveTo(w * 0.22f, h * 0.50f)
            cubicTo(w * 0.36f, h * 0.62f, w * 0.44f, h * 0.56f, w * 0.50f, h * 0.50f)
            cubicTo(w * 0.56f, h * 0.44f, w * 0.64f, h * 0.38f, w * 0.78f, h * 0.50f)
        }
        drawPath(waveB, color = JimVrColors.PrismIndigo, style = Stroke(width = w * 0.042f, cap = StrokeCap.Round))
        drawPath(waveA, color = JimVrColors.OpticCyan, style = Stroke(width = w * 0.042f, cap = StrokeCap.Round))
        drawCircle(color = Color.White, radius = w * 0.055f, center = Offset(w * 0.50f, h * 0.50f))
    }
}

/**
 * Animated clean-slate JIM-VR Launch Splash identity.
 */
@Composable
fun JimVrSplashOverlay(reducedMotion: Boolean) {
    val inf = rememberInfiniteTransition(label = "splash")
    val pulse by inf.animateFloat(
        initialValue = 0.85f,
        targetValue = if (reducedMotion) 0.90f else 1.08f,
        animationSpec = infiniteRepeatable(tween(1100, easing = LinearEasing), RepeatMode.Reverse),
        label = "pulse"
    )
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.radialGradient(
                    listOf(Color(0xFF122645), JimVrColors.ObsidianVoid)
                )
            ),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            JimVrBrandMark(size = (92 * pulse).dp)
            Spacer(Modifier.height(18.dp))
            Text(
                text = "JIM-VR",
                color = JimVrColors.TextPrimary,
                fontFamily = SpaceGroteskFont,
                fontSize = 32.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 4.sp
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = stringResource(R.string.brand_tagline),
                color = JimVrColors.OpticCyan,
                style = MaterialTheme.typography.bodyMedium
            )
        }
    }
}

/**
 * Asynchronous cached asset image loader for bundled photorealistic 512x256 previews
 * (never blocks the UI thread during LazyColumn/LazyVerticalGrid scrolling!).
 */
@Composable
fun AssetPreviewImage(
    assetPath: String,
    contentDescription: String,
    modifier: Modifier = Modifier,
    contentScale: ContentScale = ContentScale.Crop
) {
    val context = LocalContext.current
    val bmp by produceState<ImageBitmap?>(initialValue = null, key1 = assetPath) {
        value = withContext(Dispatchers.IO) {
            runCatching {
                context.assets.open(assetPath).use { BitmapFactory.decodeStream(it)?.asImageBitmap() }
            }.getOrNull()
        }
    }
    if (bmp != null) {
        Image(bitmap = bmp!!, contentDescription = contentDescription, modifier = modifier, contentScale = contentScale)
    } else {
        Box(modifier = modifier.background(Color(0xFF142038)))
    }
}

/**
 * Standardized screen header with contextual "How to use this" manual link on every major screen.
 */
@Composable
fun ScreenHeaderWithHelp(
    title: String,
    subtitle: String,
    onOpenManualContext: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.headlineSmall, color = JimVrColors.TextPrimary)
            Spacer(Modifier.height(2.dp))
            Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = JimVrColors.TextSecondary)
        }
        Spacer(Modifier.width(8.dp))
        Row(
            modifier = Modifier
                .clip(RoundedCornerShape(999.dp))
                .background(JimVrColors.OpticCyan.copy(alpha = 0.14f))
                .border(1.dp, JimVrColors.OpticCyan.copy(alpha = 0.45f), RoundedCornerShape(999.dp))
                .clickable(onClick = onOpenManualContext)
                .padding(horizontal = 12.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Icon(Icons.AutoMirrored.Rounded.HelpOutline, contentDescription = null, tint = JimVrColors.OpticCyan, modifier = Modifier.size(16.dp))
            Text(stringResource(R.string.action_how_to_use), color = JimVrColors.OpticCyan, style = MaterialTheme.typography.labelLarge)
        }
    }
}
