package com.example.ui.screens

import android.annotation.SuppressLint
import android.net.Uri
import android.webkit.WebChromeClient
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.VideoView
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.SurroundSound
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.VideoLibrary
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import coil.compose.AsyncImage
import com.example.core.AmbientLightTone
import com.example.core.CinemaEnvPreset
import com.example.core.HeadPose
import com.example.core.LocalBrandName
import com.example.core.LocalStrings
import com.example.core.VrAssets
import com.example.core.VrSettings
import com.example.engine.SpatialAudioEngine
import com.example.ui.components.VrGlassCard
import com.example.ui.components.VrTopBar
import com.example.ui.theme.AirCyan
import com.example.ui.theme.AuroraViolet
import com.example.ui.theme.EmeraldLive
import com.example.ui.theme.GlassBorder
import com.example.ui.theme.GlassSurface
import com.example.ui.theme.GlassSurfaceHigh
import com.example.ui.theme.IceWhite
import com.example.ui.theme.MistGrey
import com.example.ui.theme.SpatialMonoFamily
import com.example.ui.theme.SunriseGold
import com.example.ui.theme.VoidBlack

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun CinemaModeScreen(
    settings: VrSettings,
    headPose: HeadPose,
    mediaUri: Uri?,
    isVideo: Boolean,
    measuredFps: Int,
    spatialAudio: SpatialAudioEngine,
    onBack: () -> Unit,
    onToggleLanguage: () -> Unit,
    onSetMedia: (Uri?, Boolean) -> Unit,
    onToggleSpatialAudio: () -> Unit,
    onTestSpatialAudio: () -> Unit,
    onSetCinemaEnv: (CinemaEnvPreset) -> Unit,
    onSetAmbientTone: (AmbientLightTone) -> Unit,
    onSetAmbientIntensity: (Float) -> Unit,
) {
    BackHandler(onBack = onBack)
    val s = LocalStrings.current
    val brand = LocalBrandName.current

    var screenScale by remember { mutableFloatStateOf(0.95f) }
    var dimmer by remember { mutableFloatStateOf(0.28f) }
    var curved by remember { mutableStateOf(true) }
    var playing by remember { mutableStateOf(true) }
    var showControls by remember { mutableStateOf(true) }
    var streamMode by remember { mutableStateOf(false) }
    var streamInput by remember { mutableStateOf("https://m.youtube.com") }
    var activeStreamUrl by remember { mutableStateOf("https://m.youtube.com") }
    var webViewRef by remember { mutableStateOf<WebView?>(null) }

    LaunchedEffect(settings.spatialAudioEnabled, settings.spatialReverbMix, settings.spatialRoomPreset) {
        spatialAudio.updateMediaEffect(
            enabled = settings.spatialAudioEnabled,
            mix = settings.spatialReverbMix,
            preset = settings.spatialRoomPreset,
        )
    }

    DisposableEffect(Unit) {
        onDispose {
            spatialAudio.releaseSessionEffects()
        }
    }

    val imagePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
    ) { uri ->
        if (uri != null) {
            streamMode = false
            onSetMedia(uri, false)
        }
    }

    val videoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
    ) { uri ->
        if (uri != null) {
            streamMode = false
            onSetMedia(uri, true)
            playing = true
        }
    }

    val ambientColor = Color(settings.cinemaAmbientTone.colorHex)
    val pulseTransition = rememberInfiniteTransition(label = "cinema_ambient")
    val ambientPulse by pulseTransition.animateFloat(
        initialValue = 0.78f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(tween(2800, easing = LinearEasing), RepeatMode.Reverse),
        label = "ambient_pulse",
    )

    fun normalizeStreamUrl(raw: String): String {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return "https://m.youtube.com"
        return when {
            trimmed.startsWith("https://") -> trimmed
            trimmed.startsWith("http://") -> trimmed.replaceFirst("http://", "https://")
            trimmed.contains(".") && !trimmed.contains(" ") -> "https://$trimmed"
            else -> "https://m.youtube.com/results?search_query=${Uri.encode(trimmed)}"
        }
    }

    Box(modifier = Modifier.fillMaxSize().background(VoidBlack)) {
        // Theater Environment Backdrop
        when (settings.cinemaEnvPreset) {
            CinemaEnvPreset.IMAX_THEATER, CinemaEnvPreset.AURORA_LAKE -> {
                val res = if (settings.cinemaEnvPreset == CinemaEnvPreset.IMAX_THEATER) {
                    VrAssets.CinemaBackdrop
                } else {
                    VrAssets.HeroHorizon
                }
                val bgPainter = if (LocalInspectionMode.current) painterResource(res) else null
                AsyncImage(
                    model = res,
                    contentDescription = null,
                    placeholder = bgPainter,
                    error = bgPainter,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            scaleX = 1.14f
                            scaleY = 1.14f
                            translationX = (-headPose.yawDeg * 1.2f).coerceIn(-56f, 56f)
                            translationY = (headPose.pitchDeg * 0.85f).coerceIn(-34f, 34f)
                        },
                )
            }
            CinemaEnvPreset.VOID_OLED -> {
                Box(modifier = Modifier.fillMaxSize().background(Color.Black))
            }
        }

        // Spatial Ambient Lighting Halo reacting to glow tone & intensity
        Canvas(modifier = Modifier.fillMaxSize()) {
            val strength = (settings.cinemaAmbientIntensity * ambientPulse).coerceIn(0f, 1f)
            if (strength > 0.02f) {
                drawRect(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            ambientColor.copy(alpha = 0.42f * strength),
                            ambientColor.copy(alpha = 0.14f * strength),
                            Color.Transparent,
                        ),
                        center = Offset(size.width * 0.5f, size.height * 0.36f),
                        radius = size.maxDimension * 0.62f,
                    ),
                )
                drawRect(
                    brush = Brush.verticalGradient(
                        colors = listOf(Color.Transparent, ambientColor.copy(alpha = 0.18f * strength)),
                        startY = size.height * 0.62f,
                        endY = size.height,
                    ),
                )
            }
        }

        // Theater dimmer overlay
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(VoidBlack.copy(alpha = dimmer.coerceIn(0.05f, 0.90f))),
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            VrTopBar(
                title = s.cinemaTitle,
                measuredFps = measuredFps,
                onBack = onBack,
                onToggleLanguage = onToggleLanguage,
                trailing = {
                    Surface(
                        shape = CircleShape,
                        color = if (showControls) ambientColor.copy(alpha = 0.24f) else GlassSurfaceHigh.copy(alpha = 0.85f),
                        border = BorderStroke(1.dp, if (showControls) ambientColor else GlassBorder),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("cinema_controls_toggle")
                            .clip(CircleShape)
                            .clickable { showControls = !showControls },
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                        ) {
                            Icon(Icons.Filled.Tune, contentDescription = null, tint = if (showControls) ambientColor else IceWhite, modifier = Modifier.size(18.dp))
                            Text(
                                text = if (showControls) s.cinemaControlsHide else s.cinemaControlsShow,
                                style = MaterialTheme.typography.labelLarge,
                                color = if (showControls) ambientColor else IceWhite,
                            )
                        }
                    }
                },
            )

            // Giant Curved Virtual Screen
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                contentAlignment = Alignment.Center,
            ) {
                Surface(
                    shape = RoundedCornerShape(if (curved) 26.dp else 10.dp),
                    border = BorderStroke(
                        width = 1.8.dp,
                        color = ambientColor.copy(alpha = (0.35f + settings.cinemaAmbientIntensity * 0.5f) * ambientPulse),
                    ),
                    shadowElevation = 24.dp,
                    color = VoidBlack,
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 720.dp)
                        .aspectRatio(16f / 9f)
                        .graphicsLayer {
                            scaleX = screenScale
                            scaleY = screenScale
                            rotationY = if (curved) (-headPose.yawDeg * 0.26f).coerceIn(-15f, 15f) else 0f
                            rotationX = (headPose.pitchDeg * 0.14f).coerceIn(-8f, 8f)
                            cameraDistance = 16f * density
                        },
                ) {
                    when {
                        streamMode -> {
                            com.example.ui.components.SafeWebView(
                                url = activeStreamUrl,
                                mediaAutoplay = true,
                                onWebViewReady = { webViewRef = it },
                                modifier = Modifier.fillMaxSize(),
                            )
                        }
                        mediaUri != null && isVideo && !com.example.ui.components.LocalIsSecondaryVrEye.current -> {
                            AndroidView(
                                modifier = Modifier.fillMaxSize(),
                                factory = { ctx ->
                                    VideoView(ctx).apply {
                                        setVideoURI(mediaUri)
                                        setOnPreparedListener { mp ->
                                            mp.isLooping = true
                                            spatialAudio.attachToMediaSession(
                                                audioSessionId = mp.audioSessionId,
                                                enabled = settings.spatialAudioEnabled,
                                                mix = settings.spatialReverbMix,
                                                preset = settings.spatialRoomPreset,
                                            )
                                            if (playing) start()
                                        }
                                    }
                                },
                                update = { vv ->
                                    if (playing && !vv.isPlaying) vv.start()
                                    if (!playing && vv.isPlaying) vv.pause()
                                },
                            )
                        }
                        mediaUri != null -> {
                            AsyncImage(
                                model = mediaUri,
                                contentDescription = s.cinemaNowPlaying,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize(),
                            )
                        }
                        else -> {
                            Box(modifier = Modifier.fillMaxSize()) {
                                val showcasePainter = if (LocalInspectionMode.current) {
                                    painterResource(VrAssets.HeroHorizon)
                                } else {
                                    null
                                }
                                AsyncImage(
                                    model = VrAssets.HeroHorizon,
                                    contentDescription = s.cinemaShowcaseTitle,
                                    placeholder = showcasePainter,
                                    error = showcasePainter,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize(),
                                )
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .background(
                                            Brush.verticalGradient(
                                                listOf(Color.Transparent, VoidBlack.copy(alpha = 0.80f)),
                                            ),
                                        ),
                                )
                                Column(
                                    modifier = Modifier
                                        .align(Alignment.BottomStart)
                                        .padding(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    Text(
                                        text = "$brand • ${s.cinemaShowcaseTitle}",
                                        style = MaterialTheme.typography.titleLarge,
                                        fontWeight = FontWeight.Bold,
                                        color = IceWhite,
                                    )
                                    Text(
                                        text = s.cinemaShowcaseHint,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MistGrey,
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Collapsible Immersive Control Deck
            AnimatedVisibility(visible = showControls) {
                VrGlassCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 720.dp)
                        .height(310.dp)
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    borderColor = ambientColor.copy(alpha = 0.45f),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        // Source Switch: Local Media vs Live Stream
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            SourceModePill(
                                label = s.cinemaLocalTab,
                                active = !streamMode,
                                accent = ambientColor,
                                modifier = Modifier.weight(1f).testTag("cinema_local_tab"),
                                onClick = { streamMode = false },
                            )
                            SourceModePill(
                                label = s.cinemaStreamTab,
                                active = streamMode,
                                accent = ambientColor,
                                modifier = Modifier.weight(1f).testTag("cinema_stream_tab"),
                                onClick = { streamMode = true },
                            )
                        }

                        if (streamMode) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                OutlinedTextField(
                                    value = streamInput,
                                    onValueChange = { streamInput = it },
                                    placeholder = { Text(s.cinemaStreamUrlHint, color = MistGrey) },
                                    singleLine = true,
                                    colors = OutlinedTextFieldDefaults.colors(
                                        focusedBorderColor = ambientColor,
                                        unfocusedBorderColor = GlassBorder,
                                        focusedTextColor = IceWhite,
                                        unfocusedTextColor = IceWhite,
                                        focusedContainerColor = GlassSurface.copy(alpha = 0.7f),
                                        unfocusedContainerColor = GlassSurface.copy(alpha = 0.5f),
                                    ),
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.weight(1f),
                                )
                                Button(
                                    onClick = {
                                        val next = normalizeStreamUrl(streamInput)
                                        streamInput = next
                                        activeStreamUrl = next
                                        webViewRef?.loadUrl(next)
                                    },
                                    colors = ButtonDefaults.buttonColors(containerColor = ambientColor, contentColor = VoidBlack),
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.height(50.dp).testTag("cinema_stream_load_btn"),
                                ) {
                                    Icon(Icons.Filled.Public, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text(s.cinemaStreamLoad, fontWeight = FontWeight.Bold)
                                }
                            }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                listOf(
                                    "YouTube" to "https://m.youtube.com",
                                    "Shorts" to "https://m.youtube.com/shorts",
                                    "NASA Live" to "https://m.youtube.com/@NASA/live",
                                    "Blender Films" to "https://studio.blender.org/films/",
                                ).forEach { (label, url) ->
                                    Surface(
                                        shape = CircleShape,
                                        color = GlassSurfaceHigh,
                                        border = BorderStroke(1.dp, ambientColor.copy(alpha = 0.45f)),
                                        modifier = Modifier
                                            .height(48.dp)
                                            .clip(CircleShape)
                                            .clickable {
                                                streamInput = url
                                                activeStreamUrl = url
                                                webViewRef?.loadUrl(url)
                                            },
                                    ) {
                                        Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 14.dp)) {
                                            Text(label, style = MaterialTheme.typography.labelLarge, color = IceWhite)
                                        }
                                    }
                                }
                            }
                        } else {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Button(
                                    onClick = {
                                        videoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly))
                                    },
                                    colors = ButtonDefaults.buttonColors(containerColor = ambientColor, contentColor = VoidBlack),
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier.weight(1f).height(48.dp).testTag("cinema_pick_video_btn"),
                                ) {
                                    Icon(Icons.Filled.VideoLibrary, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text(s.cinemaPickVideo, maxLines = 1, fontWeight = FontWeight.Bold)
                                }
                                OutlinedButton(
                                    onClick = {
                                        imagePicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                                    },
                                    border = BorderStroke(1.dp, IceWhite.copy(alpha = 0.4f)),
                                    colors = ButtonDefaults.outlinedButtonColors(contentColor = IceWhite),
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier.weight(1f).height(48.dp).testTag("cinema_pick_image_btn"),
                                ) {
                                    Icon(Icons.Filled.Image, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text(s.cinemaPickMedia, maxLines = 1)
                                }
                                if (isVideo && mediaUri != null) {
                                    Button(
                                        onClick = { playing = !playing },
                                        colors = ButtonDefaults.buttonColors(containerColor = SunriseGold, contentColor = VoidBlack),
                                        shape = RoundedCornerShape(14.dp),
                                        modifier = Modifier.height(48.dp),
                                    ) {
                                        Icon(if (playing) Icons.Filled.Pause else Icons.Filled.PlayArrow, contentDescription = if (playing) s.pause else s.play)
                                    }
                                }
                            }
                        }

                        // Theater Environment Selector
                        Text(s.cinemaEnvLabel, style = MaterialTheme.typography.labelSmall, color = MistGrey)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            listOf(
                                CinemaEnvPreset.IMAX_THEATER to s.cinemaEnvImax,
                                CinemaEnvPreset.AURORA_LAKE to s.cinemaEnvAurora,
                                CinemaEnvPreset.VOID_OLED to s.cinemaEnvVoid,
                            ).forEach { (preset, label) ->
                                val selected = settings.cinemaEnvPreset == preset
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = if (selected) ambientColor.copy(alpha = 0.22f) else GlassSurfaceHigh,
                                    border = BorderStroke(1.dp, if (selected) ambientColor else GlassBorder),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .clickable { onSetCinemaEnv(preset) },
                                ) {
                                    Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 6.dp)) {
                                        Text(label, style = MaterialTheme.typography.labelLarge, color = if (selected) ambientColor else IceWhite, maxLines = 1)
                                    }
                                }
                            }
                        }

                        // Spatial Ambient Light Tone Swatches
                        Text(s.cinemaAmbientToneLabel, style = MaterialTheme.typography.labelSmall, color = MistGrey)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            AmbientLightTone.entries.forEach { tone ->
                                val swatch = Color(tone.colorHex)
                                val selected = settings.cinemaAmbientTone == tone
                                Surface(
                                    shape = CircleShape,
                                    color = swatch.copy(alpha = if (selected) 0.95f else 0.45f),
                                    border = BorderStroke(if (selected) 2.5.dp else 1.dp, if (selected) IceWhite else swatch),
                                    modifier = Modifier
                                        .size(48.dp)
                                        .clip(CircleShape)
                                        .clickable { onSetAmbientTone(tone) },
                                ) {}
                            }
                        }

                        // Screen Size, Ambient Glow, Dimmer Sliders
                        CinemaSliderRow(s.cinemaScreenSize, "${(screenScale * 260).toInt()}\"", screenScale, 0.55f..1.18f, ambientColor) { screenScale = it }
                        CinemaSliderRow(s.cinemaAmbientGlowLabel, "${(settings.cinemaAmbientIntensity * 100).toInt()}%", settings.cinemaAmbientIntensity, 0f..1f, ambientColor, onSetAmbientIntensity)
                        CinemaSliderRow(s.cinemaAmbientLight, "${((1f - dimmer) * 100).toInt()}%", dimmer, 0.05f..0.88f, AuroraViolet) { dimmer = it }

                        // Spatial 3D Reverb Audio Toggle + Curved Toggle
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.weight(1f),
                            ) {
                                Icon(Icons.Filled.SurroundSound, contentDescription = null, tint = EmeraldLive, modifier = Modifier.size(20.dp))
                                Text(s.cinemaSpatialAudioLabel, style = MaterialTheme.typography.bodyLarge, color = IceWhite)
                            }
                            Switch(
                                checked = settings.spatialAudioEnabled,
                                onCheckedChange = { onToggleSpatialAudio() },
                                colors = SwitchDefaults.colors(checkedThumbColor = VoidBlack, checkedTrackColor = EmeraldLive),
                            )
                        }
                        OutlinedButton(
                            onClick = onTestSpatialAudio,
                            border = BorderStroke(1.dp, EmeraldLive.copy(alpha = 0.55f)),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = EmeraldLive),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth().height(48.dp).testTag("cinema_test_3d_audio"),
                        ) {
                            Icon(Icons.Filled.GraphicEq, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(s.spatialTestPing)
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(s.cinemaCurvedScreen, style = MaterialTheme.typography.bodyLarge, color = IceWhite)
                            Switch(
                                checked = curved,
                                onCheckedChange = { curved = it },
                                colors = SwitchDefaults.colors(checkedThumbColor = VoidBlack, checkedTrackColor = ambientColor),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SourceModePill(
    label: String,
    active: Boolean,
    accent: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = if (active) accent.copy(alpha = 0.22f) else GlassSurfaceHigh,
        border = BorderStroke(1.dp, if (active) accent else GlassBorder),
        modifier = modifier
            .height(48.dp)
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick),
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(label, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, color = if (active) accent else IceWhite)
        }
    }
}

@Composable
private fun CinemaSliderRow(
    label: String,
    valueText: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    accent: Color,
    onChange: (Float) -> Unit,
) {
    Column {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(label, style = MaterialTheme.typography.bodyMedium, color = MistGrey)
            Text(valueText, fontFamily = SpatialMonoFamily, style = MaterialTheme.typography.labelMedium, color = accent)
        }
        Slider(
            value = value,
            onValueChange = onChange,
            valueRange = range,
            colors = SliderDefaults.colors(thumbColor = accent, activeTrackColor = accent),
        )
    }
}
