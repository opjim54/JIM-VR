package com.example.ui.screens

import android.annotation.SuppressLint
import android.net.Uri
import android.webkit.WebView
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.OptIn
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
import androidx.compose.material.icons.filled.ClosedCaption
import androidx.compose.material.icons.filled.Forward10
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Replay10
import androidx.compose.material.icons.filled.SurroundSound
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.VideoLibrary
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.common.TrackSelectionOverride
import androidx.media3.common.Tracks
import androidx.media3.common.text.CueGroup
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.analytics.AnalyticsListener
import coil.compose.AsyncImage
import com.example.core.AmbientLightTone
import com.example.core.CinemaEnvPreset
import com.example.core.CinemaProjectionMode
import com.example.core.CinemaTheaterPreset
import com.example.core.HeadPose
import com.example.core.LocalLanguage
import com.example.core.LocalStrings
import com.example.core.UiCopy
import com.example.core.VrAssets
import com.example.core.VrSettings
import com.example.engine.SpatialAudioEngine
import com.example.ui.cinema.VrVideoSurfaceView
import com.example.ui.components.LocalIsSecondaryVrEye
import com.example.ui.components.SafeWebView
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
import kotlinx.coroutines.delay

/**
 * Upgraded Premium VR Cinema powered by Media3 ExoPlayer + OpenGL ES curved/stereo/180°/360° mesh.
 * Preserves existing streaming WebView hub, ambient glow tones, and spatial reverb controls.
 */
@OptIn(UnstableApi::class)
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
    onSetTheaterPreset: (CinemaTheaterPreset) -> Unit = {},
) {
    BackHandler(onBack = onBack)
    val context = LocalContext.current
    val s = LocalStrings.current
    val lang = LocalLanguage.current
    val isSecondaryEye = LocalIsSecondaryVrEye.current

    var projectionMode by remember { mutableStateOf(CinemaProjectionMode.CURVED_2D) }
    var screenSize by remember { mutableFloatStateOf(1.0f) }
    var screenDistance by remember { mutableFloatStateOf(3.1f) }
    var screenCurvature by remember { mutableFloatStateOf(0.55f) }
    var offsetX by remember { mutableFloatStateOf(0f) }
    var offsetY by remember { mutableFloatStateOf(0f) }
    var dimmer by remember { mutableFloatStateOf(0.24f) }
    var playbackSpeed by remember { mutableFloatStateOf(1.0f) }
    var cinemaVolume by remember { mutableFloatStateOf(settings.masterVolume) }
    var showControls by remember { mutableStateOf(true) }
    var fullscreenTheater by remember { mutableStateOf(false) }

    var streamMode by remember { mutableStateOf(false) }
    var streamInput by remember { mutableStateOf("https://m.youtube.com") }
    var activeStreamUrl by remember { mutableStateOf("https://m.youtube.com") }
    var webViewRef by remember { mutableStateOf<WebView?>(null) }

    var subtitleUri by remember { mutableStateOf<Uri?>(null) }
    var activeSubtitleText by remember { mutableStateOf("") }
    var isPlaying by remember { mutableStateOf(false) }
    var positionMs by remember { mutableLongStateOf(0L) }
    var durationMs by remember { mutableLongStateOf(0L) }
    var audioTracks by remember { mutableStateOf<List<Pair<String, Tracks.Group>>>(emptyList()) }
    var subtitleTracks by remember { mutableStateOf<List<Pair<String, Tracks.Group>>>(emptyList()) }
    var glSurfaceRef by remember { mutableStateOf<VrVideoSurfaceView?>(null) }

    val exoPlayer = remember(isSecondaryEye) {
        if (isSecondaryEye) null else ExoPlayer.Builder(context).build()
    }

    // Track ExoPlayer cues, tracks, and state
    DisposableEffect(exoPlayer) {
        val player = exoPlayer ?: return@DisposableEffect onDispose {}
        val analyticsListener = object : AnalyticsListener {
            override fun onAudioSessionIdChanged(eventTime: AnalyticsListener.EventTime, audioSessionId: Int) {
                spatialAudio.attachToMediaSession(
                    audioSessionId = audioSessionId,
                    enabled = settings.spatialAudioEnabled,
                    mix = settings.spatialReverbMix,
                    preset = settings.spatialRoomPreset,
                )
            }
        }
        val listener = object : Player.Listener {
            override fun onIsPlayingChanged(playing: Boolean) {
                isPlaying = playing
            }

            override fun onTracksChanged(tracks: Tracks) {
                val aud = mutableListOf<Pair<String, Tracks.Group>>()
                val subs = mutableListOf<Pair<String, Tracks.Group>>()
                for (group in tracks.groups) {
                    val label = runCatching {
                        val fmt = group.getTrackFormat(0)
                        fmt.label ?: fmt.language?.uppercase() ?: "Track ${aud.size + subs.size + 1}"
                    }.getOrDefault("Track")
                    if (group.type == C.TRACK_TYPE_AUDIO) aud.add(label to group)
                    if (group.type == C.TRACK_TYPE_TEXT) subs.add(label to group)
                }
                audioTracks = aud
                subtitleTracks = subs
            }

            override fun onCues(cueGroup: CueGroup) {
                activeSubtitleText = cueGroup.cues.mapNotNull { it.text?.toString() }.joinToString("\n")
            }
        }
        player.addListener(listener)
        player.addAnalyticsListener(analyticsListener)
        onDispose {
            player.removeListener(listener)
            player.removeAnalyticsListener(analyticsListener)
            spatialAudio.releaseSessionEffects()
            player.release()
        }
    }

    // Reload media item when URI or subtitle changes
    LaunchedEffect(exoPlayer, mediaUri, isVideo, subtitleUri) {
        val player = exoPlayer ?: return@LaunchedEffect
        if (mediaUri != null && isVideo && !streamMode) {
            val builder = MediaItem.Builder().setUri(mediaUri)
            val sub = subtitleUri
            if (sub != null) {
                val mime = if (sub.toString().lowercase().endsWith(".vtt")) MimeTypes.TEXT_VTT else MimeTypes.APPLICATION_SUBRIP
                builder.setSubtitleConfigurations(
                    listOf(
                        MediaItem.SubtitleConfiguration.Builder(sub)
                            .setMimeType(mime)
                            .setLanguage("en")
                            .setSelectionFlags(C.SELECTION_FLAG_DEFAULT)
                            .build(),
                    ),
                )
            }
            player.setMediaItem(builder.build())
            player.repeatMode = Player.REPEAT_MODE_ONE
            player.prepare()
            player.playWhenReady = true
            player.volume = cinemaVolume
            player.playbackParameters = PlaybackParameters(playbackSpeed)
        }
    }

    LaunchedEffect(exoPlayer, cinemaVolume, playbackSpeed) {
        exoPlayer?.volume = cinemaVolume
        exoPlayer?.playbackParameters = PlaybackParameters(playbackSpeed)
    }

    LaunchedEffect(settings.spatialAudioEnabled, settings.spatialReverbMix, settings.spatialRoomPreset) {
        spatialAudio.updateMediaEffect(settings.spatialAudioEnabled, settings.spatialReverbMix, settings.spatialRoomPreset)
    }

    // Poll timeline position smoothly while playing
    LaunchedEffect(exoPlayer, isPlaying) {
        val player = exoPlayer ?: return@LaunchedEffect
        while (true) {
            positionMs = player.currentPosition.coerceAtLeast(0L)
            durationMs = player.duration.takeIf { it > 0 } ?: 0L
            delay(350L)
        }
    }

    // Push live headPose + screen geometry into GL surface renderer
    LaunchedEffect(projectionMode, settings.sbsVrMode, headPose, screenCurvature, screenDistance, screenSize, offsetX, offsetY) {
        glSurfaceRef?.updateParams(
            projection = projectionMode,
            sbsOutput = settings.sbsVrMode,
            headPose = headPose,
            curvature = screenCurvature,
            distance = screenDistance,
            screenScale = screenSize,
            offsetX = offsetX,
            offsetY = offsetY,
        )
    }

    val videoPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            streamMode = false
            onSetMedia(uri, true)
        }
    }
    val imagePicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            streamMode = false
            onSetMedia(uri, false)
        }
    }
    val subtitlePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) subtitleUri = uri
    }

    val ambientColor = Color(settings.cinemaAmbientTone.colorHex)
    val pulseTransition = rememberInfiniteTransition(label = "cinema_ambient")
    val ambientPulse by pulseTransition.animateFloat(
        initialValue = 0.80f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(tween(2600, easing = LinearEasing), RepeatMode.Reverse),
        label = "ambient_pulse",
    )

    fun normalizeStreamUrl(raw: String): String {
        val t = raw.trim()
        if (t.isEmpty()) return "https://m.youtube.com"
        return when {
            t.startsWith("https://") -> t
            t.startsWith("http://") -> t.replaceFirst("http://", "https://")
            t.contains(".") && !t.contains(" ") -> "https://$t"
            else -> "https://m.youtube.com/results?search_query=${Uri.encode(t)}"
        }
    }

    fun isDirectMediaStream(url: String): Boolean {
        val l = url.lowercase()
        return l.endsWith(".mp4") || l.endsWith(".m3u8") || l.endsWith(".mpd") || l.endsWith(".webm")
    }

    Box(modifier = Modifier.fillMaxSize().background(Color.Black)) {
        // 5 Rich Theater Environments Backdrop
        CinemaTheaterBackdrop(
            preset = settings.cinemaTheaterPreset,
            ambientColor = ambientColor,
            glowStrength = settings.cinemaAmbientIntensity * ambientPulse,
            headPose = headPose,
        )

        // Dimmer overlay
        Box(modifier = Modifier.fillMaxSize().background(VoidBlack.copy(alpha = dimmer.coerceIn(0f, 0.88f))))

        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            if (!fullscreenTheater) {
                VrTopBar(
                    title = s.cinemaTitle,
                    measuredFps = measuredFps,
                    onBack = onBack,
                    onToggleLanguage = onToggleLanguage,
                    trailing = {
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Surface(
                                shape = CircleShape,
                                color = GlassSurfaceHigh.copy(alpha = 0.85f),
                                border = BorderStroke(1.dp, ambientColor.copy(alpha = 0.55f)),
                                modifier = Modifier.height(44.dp).clip(CircleShape).clickable {
                                    fullscreenTheater = true
                                    showControls = false
                                },
                            ) {
                                Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 10.dp)) {
                                    Icon(Icons.Filled.Fullscreen, contentDescription = "Fullscreen", tint = IceWhite, modifier = Modifier.size(18.dp))
                                }
                            }
                            Surface(
                                shape = CircleShape,
                                color = if (showControls) ambientColor.copy(alpha = 0.24f) else GlassSurfaceHigh.copy(alpha = 0.85f),
                                border = BorderStroke(1.dp, if (showControls) ambientColor else GlassBorder),
                                modifier = Modifier.height(44.dp).testTag("cinema_controls_toggle").clip(CircleShape).clickable { showControls = !showControls },
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    Icon(Icons.Filled.Tune, contentDescription = null, tint = if (showControls) ambientColor else IceWhite, modifier = Modifier.size(18.dp))
                                    Text(if (showControls) s.cinemaControlsHide else s.cinemaControlsShow, style = MaterialTheme.typography.labelLarge, color = if (showControls) ambientColor else IceWhite)
                                }
                            }
                        }
                    },
                )
            }

            // Giant Virtual Curved / Stereo / 180° / 360° Screen Viewport
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .clickable {
                        if (fullscreenTheater) {
                            fullscreenTheater = false
                            showControls = true
                        }
                    },
                contentAlignment = Alignment.Center,
            ) {
                when {
                    streamMode && !isDirectMediaStream(activeStreamUrl) -> {
                        Box(modifier = Modifier.fillMaxWidth(0.95f).height(260.dp).clip(RoundedCornerShape(20.dp))) {
                            SafeWebView(
                                url = activeStreamUrl,
                                mediaAutoplay = true,
                                onWebViewReady = { webViewRef = it },
                                modifier = Modifier.fillMaxSize(),
                            )
                        }
                    }
                    mediaUri != null && isVideo && !isSecondaryEye -> {
                        AndroidView(
                            modifier = Modifier.fillMaxSize(),
                            factory = { ctx ->
                                VrVideoSurfaceView(ctx) { surf ->
                                    exoPlayer?.setVideoSurface(surf)
                                }.also { view ->
                                    glSurfaceRef = view
                                    view.updateParams(projectionMode, settings.sbsVrMode, headPose, screenCurvature, screenDistance, screenSize, offsetX, offsetY)
                                }
                            },
                            onRelease = { view ->
                                exoPlayer?.setVideoSurface(null)
                                view.releaseResources()
                                glSurfaceRef = null
                            },
                        )
                    }
                    mediaUri != null && !isVideo -> {
                        AsyncImage(
                            model = mediaUri,
                            contentDescription = s.cinemaNowPlaying,
                            contentScale = ContentScale.Fit,
                            modifier = Modifier.fillMaxSize().padding(18.dp),
                        )
                    }
                    else -> {
                        // Curated Theater Preview Screen
                        Surface(
                            shape = RoundedCornerShape(22.dp),
                            border = BorderStroke(1.6.dp, ambientColor.copy(alpha = 0.65f)),
                            color = VoidBlack,
                            modifier = Modifier.fillMaxWidth(0.92f).height(220.dp),
                        ) {
                            Box(modifier = Modifier.fillMaxSize()) {
                                AsyncImage(
                                    model = VrAssets.CinemaBackdrop,
                                    contentDescription = s.cinemaShowcaseTitle,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize(),
                                )
                                Box(modifier = Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color.Transparent, VoidBlack.copy(alpha = 0.85f)))))
                                Column(modifier = Modifier.align(Alignment.BottomStart).padding(16.dp)) {
                                    Text(
                                        UiCopy.t(lang, "JIM VR IMAX • ${projectionMode.labelEn}", "JIM VR IMAX • ${projectionMode.labelBn}"),
                                        style = MaterialTheme.typography.titleLarge,
                                        fontWeight = FontWeight.Bold,
                                        color = IceWhite,
                                    )
                                    Text(
                                        UiCopy.t(lang, "Pick a local video, .srt subtitle, or paste an MP4/HLS/YouTube link.", "ভিডিও, সাবটাইটেল অথবা MP4/HLS/YouTube লিংক নির্বাচন করুন।"),
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MistGrey,
                                    )
                                }
                            }
                        }
                    }
                }

                // Live Subtitle Overlay
                if (activeSubtitleText.isNotBlank()) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = Color.Black.copy(alpha = 0.72f),
                        modifier = Modifier.align(Alignment.BottomCenter).padding(horizontal = 24.dp, vertical = 14.dp),
                    ) {
                        Text(
                            text = activeSubtitleText,
                            style = MaterialTheme.typography.titleMedium,
                            color = Color.White,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                        )
                    }
                }
            }

            // Collapsible Full Control Deck
            AnimatedVisibility(visible = showControls && !fullscreenTheater) {
                VrGlassCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 780.dp)
                        .height(330.dp)
                        .padding(horizontal = 14.dp, vertical = 8.dp),
                    borderColor = ambientColor.copy(alpha = 0.48f),
                ) {
                    Column(
                        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        // Local vs Stream Tabs
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            CinemaPill(s.cinemaLocalTab, !streamMode, ambientColor, Modifier.weight(1f)) { streamMode = false }
                            CinemaPill(s.cinemaStreamTab, streamMode, ambientColor, Modifier.weight(1f)) { streamMode = true }
                        }

                        if (streamMode) {
                            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedTextField(
                                    value = streamInput,
                                    onValueChange = { streamInput = it },
                                    placeholder = { Text(s.cinemaStreamUrlHint, color = MistGrey) },
                                    singleLine = true,
                                    colors = OutlinedTextFieldDefaults.colors(
                                        focusedBorderColor = ambientColor, unfocusedBorderColor = GlassBorder,
                                        focusedTextColor = IceWhite, unfocusedTextColor = IceWhite,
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
                                        if (isDirectMediaStream(next)) {
                                            streamMode = false
                                            onSetMedia(Uri.parse(next), true)
                                        } else {
                                            webViewRef?.loadUrl(next)
                                        }
                                    },
                                    colors = ButtonDefaults.buttonColors(containerColor = ambientColor, contentColor = VoidBlack),
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.height(50.dp),
                                ) {
                                    Icon(Icons.Filled.Public, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text(s.cinemaStreamLoad, fontWeight = FontWeight.Bold)
                                }
                            }
                        } else {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(
                                    onClick = { videoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly)) },
                                    colors = ButtonDefaults.buttonColors(containerColor = ambientColor, contentColor = VoidBlack),
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.weight(1f).height(44.dp),
                                ) {
                                    Icon(Icons.Filled.VideoLibrary, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(5.dp))
                                    Text(s.cinemaPickVideo, maxLines = 1, fontWeight = FontWeight.Bold)
                                }
                                OutlinedButton(
                                    onClick = { imagePicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                                    border = BorderStroke(1.dp, IceWhite.copy(alpha = 0.4f)),
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.height(44.dp),
                                ) {
                                    Icon(Icons.Filled.Image, contentDescription = null, tint = IceWhite, modifier = Modifier.size(18.dp))
                                }
                                OutlinedButton(
                                    onClick = { subtitlePicker.launch(arrayOf("*/*")) },
                                    border = BorderStroke(1.dp, SunriseGold.copy(alpha = 0.55f)),
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.height(44.dp),
                                ) {
                                    Icon(Icons.Filled.ClosedCaption, contentDescription = "Subtitles", tint = SunriseGold, modifier = Modifier.size(18.dp))
                                }
                            }
                        }

                        // Playback Timeline & Transport
                        if (exoPlayer != null && mediaUri != null && isVideo && !streamMode) {
                            val dur = durationMs.coerceAtLeast(1L)
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                IconButton(onClick = { exoPlayer.seekTo((positionMs - 10_000L).coerceAtLeast(0L)) }) {
                                    Icon(Icons.Filled.Replay10, contentDescription = "-10s", tint = IceWhite)
                                }
                                IconButton(onClick = { if (isPlaying) exoPlayer.pause() else exoPlayer.play() }) {
                                    Icon(if (isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow, contentDescription = "Play/Pause", tint = ambientColor)
                                }
                                IconButton(onClick = { exoPlayer.seekTo((positionMs + 10_000L).coerceAtMost(dur)) }) {
                                    Icon(Icons.Filled.Forward10, contentDescription = "+10s", tint = IceWhite)
                                }
                                Text(formatTime(positionMs), fontFamily = SpatialMonoFamily, style = MaterialTheme.typography.labelSmall, color = MistGrey)
                                Slider(
                                    value = positionMs.toFloat().coerceIn(0f, dur.toFloat()),
                                    onValueChange = { exoPlayer.seekTo(it.toLong()) },
                                    valueRange = 0f..dur.toFloat(),
                                    modifier = Modifier.weight(1f),
                                    colors = SliderDefaults.colors(thumbColor = ambientColor, activeTrackColor = ambientColor),
                                )
                                Text(formatTime(durationMs), fontFamily = SpatialMonoFamily, style = MaterialTheme.typography.labelSmall, color = MistGrey)
                            }
                            // Playback Speed + Volume
                            Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                listOf(0.5f, 0.75f, 1.0f, 1.25f, 1.5f, 2.0f).forEach { spd ->
                                    CinemaPill("${spd}x", playbackSpeed == spd, SunriseGold, Modifier) { playbackSpeed = spd }
                                }
                            }
                            CinemaSliderRow(UiCopy.t(lang, "Volume", "ভলিউম"), "${(cinemaVolume * 100).toInt()}%", cinemaVolume, 0f..1f, EmeraldLive) { cinemaVolume = it }
                            // Track Selectors
                            if (audioTracks.size > 1) {
                                Text(UiCopy.t(lang, "Audio Track", "অডিও ট্র্যাক"), style = MaterialTheme.typography.labelSmall, color = MistGrey)
                                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    audioTracks.forEach { (label, group) ->
                                        CinemaPill(label, group.isSelected, EmeraldLive, Modifier) {
                                            exoPlayer.trackSelectionParameters = exoPlayer.trackSelectionParameters.buildUpon()
                                                .setOverrideForType(TrackSelectionOverride(group.mediaTrackGroup, 0))
                                                .build()
                                        }
                                    }
                                }
                            }
                            if (subtitleTracks.isNotEmpty()) {
                                Text(UiCopy.t(lang, "Subtitles", "সাবটাইটেল"), style = MaterialTheme.typography.labelSmall, color = MistGrey)
                                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    subtitleTracks.forEach { (label, group) ->
                                        CinemaPill(label, group.isSelected, SunriseGold, Modifier) {
                                            exoPlayer.trackSelectionParameters = exoPlayer.trackSelectionParameters.buildUpon()
                                                .setOverrideForType(TrackSelectionOverride(group.mediaTrackGroup, 0))
                                                .build()
                                        }
                                    }
                                }
                            }
                        }

                        // Projection Mode (2D / Curved / 3D SBS / 3D OU / 180° / 360°)
                        Text(UiCopy.t(lang, "Projection Format", "প্রজেকশন ফরম্যাট"), style = MaterialTheme.typography.labelSmall, color = MistGrey)
                        Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            CinemaProjectionMode.entries.forEach { mode ->
                                CinemaPill(UiCopy.t(lang, mode.labelEn, mode.labelBn), projectionMode == mode, ambientColor, Modifier) { projectionMode = mode }
                            }
                        }

                        // 5 Theater Environments
                        Text(s.cinemaEnvLabel, style = MaterialTheme.typography.labelSmall, color = MistGrey)
                        Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            CinemaTheaterPreset.entries.forEach { tp ->
                                CinemaPill(UiCopy.t(lang, tp.labelEn, tp.labelBn), settings.cinemaTheaterPreset == tp, ambientColor, Modifier) {
                                    onSetTheaterPreset(tp)
                                    val legacy = when (tp) {
                                        CinemaTheaterPreset.AURORA_LAKE -> CinemaEnvPreset.AURORA_LAKE
                                        CinemaTheaterPreset.VOID_OLED -> CinemaEnvPreset.VOID_OLED
                                        else -> CinemaEnvPreset.IMAX_THEATER
                                    }
                                    onSetCinemaEnv(legacy)
                                }
                            }
                        }

                        // Screen Geometry Sliders
                        CinemaSliderRow(s.cinemaScreenSize, "${(screenSize * 240).toInt()}\"", screenSize, 0.5f..1.8f, ambientColor) { screenSize = it }
                        CinemaSliderRow(UiCopy.t(lang, "Viewing Distance", "দূরত্ব"), "${"%.1f".format(screenDistance)} m", screenDistance, 1.8f..5.5f, ambientColor) { screenDistance = it }
                        CinemaSliderRow(UiCopy.t(lang, "Screen Curvature", "কার্ভেচার"), "${(screenCurvature * 100).toInt()}%", screenCurvature, 0f..1f, AuroraViolet) { screenCurvature = it }
                        CinemaSliderRow(UiCopy.t(lang, "Vertical Position", "উপরে-নিচে"), "${"%.2f".format(offsetY)}", offsetY, -0.8f..0.8f, AirCyan) { offsetY = it }
                        CinemaSliderRow(UiCopy.t(lang, "Horizontal Position", "ডানে-বামে"), "${"%.2f".format(offsetX)}", offsetX, -1.0f..1.0f, AirCyan) { offsetX = it }
                        CinemaSliderRow(s.cinemaAmbientGlowLabel, "${(settings.cinemaAmbientIntensity * 100).toInt()}%", settings.cinemaAmbientIntensity, 0f..1f, ambientColor, onSetAmbientIntensity)
                        CinemaSliderRow(s.cinemaAmbientLight, "${((1f - dimmer) * 100).toInt()}%", dimmer, 0.0f..0.85f, AuroraViolet) { dimmer = it }

                        // Ambient Light Color Swatches
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            AmbientLightTone.entries.forEach { tone ->
                                val sw = Color(tone.colorHex)
                                val sel = settings.cinemaAmbientTone == tone
                                Surface(
                                    shape = CircleShape,
                                    color = sw.copy(alpha = if (sel) 0.95f else 0.45f),
                                    border = BorderStroke(if (sel) 2.5.dp else 1.dp, if (sel) IceWhite else sw),
                                    modifier = Modifier.size(40.dp).clip(CircleShape).clickable { onSetAmbientTone(tone) },
                                ) {}
                            }
                        }

                        // Spatial Audio
                        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Icon(Icons.Filled.SurroundSound, contentDescription = null, tint = EmeraldLive, modifier = Modifier.size(20.dp))
                                Text(s.cinemaSpatialAudioLabel, style = MaterialTheme.typography.bodyLarge, color = IceWhite)
                            }
                            Switch(checked = settings.spatialAudioEnabled, onCheckedChange = { onToggleSpatialAudio() }, colors = SwitchDefaults.colors(checkedThumbColor = VoidBlack, checkedTrackColor = EmeraldLive))
                        }
                        OutlinedButton(
                            onClick = onTestSpatialAudio,
                            border = BorderStroke(1.dp, EmeraldLive.copy(alpha = 0.55f)),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth().height(44.dp),
                        ) {
                            Icon(Icons.Filled.GraphicEq, contentDescription = null, tint = EmeraldLive, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(s.spatialTestPing, color = EmeraldLive)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CinemaTheaterBackdrop(
    preset: CinemaTheaterPreset,
    ambientColor: Color,
    glowStrength: Float,
    headPose: HeadPose,
) {
    Canvas(modifier = Modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        val sx = (-headPose.yawDeg * 1.4f).coerceIn(-60f, 60f)

        when (preset) {
            CinemaTheaterPreset.VOID_OLED -> drawRect(Color.Black)
            CinemaTheaterPreset.AURORA_LAKE -> {
                drawRect(Brush.verticalGradient(listOf(Color(0xFF040D1F), Color(0xFF0B243A), Color(0xFF040914))))
                drawCircle(Brush.radialGradient(listOf(EmeraldLive.copy(alpha = 0.30f), Color.Transparent), Offset(w * 0.5f + sx, h * 0.25f), w * 0.55f), radius = w * 0.55f, center = Offset(w * 0.5f + sx, h * 0.25f))
            }
            CinemaTheaterPreset.CLASSIC_RED_HALL -> {
                drawRect(Brush.verticalGradient(listOf(Color(0xFF14070B), Color(0xFF280B12), Color(0xFF0D0406))))
                // Luxury curved red seat rows
                for (row in 0..3) {
                    val ry = h * (0.70f + row * 0.08f)
                    for (seat in 0..9) {
                        val rx = w * (0.04f + seat * 0.095f) + sx * (0.2f + row * 0.1f)
                        drawRoundRect(Color(0xFF8C1929).copy(alpha = 0.72f), Offset(rx, ry), Size(w * 0.075f, h * 0.055f), CornerRadius(10f, 10f))
                    }
                }
            }
            CinemaTheaterPreset.LUXURY_PRIVATE -> {
                drawRect(Brush.verticalGradient(listOf(Color(0xFF0A0D18), Color(0xFF14182B), Color(0xFF090B14))))
                // Warm curtain side drapes & star ceiling
                val drapeL = Path().apply { moveTo(0f, 0f); lineTo(w * 0.12f, 0f); lineTo(w * 0.06f, h); lineTo(0f, h); close() }
                val drapeR = Path().apply { moveTo(w, 0f); lineTo(w * 0.88f, 0f); lineTo(w * 0.94f, h); lineTo(w, h); close() }
                drawPath(drapeL, Color(0xFF3E2D1D).copy(alpha = 0.8f))
                drawPath(drapeR, Color(0xFF3E2D1D).copy(alpha = 0.8f))
                drawLine(Color(0xFFFFCA6C).copy(alpha = 0.35f), Offset(w * 0.12f, h * 0.14f), Offset(w * 0.88f, h * 0.14f), strokeWidth = 4f)
            }
            CinemaTheaterPreset.FUTURISTIC_CURVED -> {
                drawRect(Brush.verticalGradient(listOf(Color(0xFF030714), Color(0xFF09142B), Color(0xFF03060E))))
                // Futuristic neon aisle ribs & floor glow
                for (i in 0..7) {
                    val f = i / 7f
                    val y = h * (0.58f + f * 0.40f)
                    drawLine(ambientColor.copy(alpha = 0.25f * f), Offset(w * 0.5f - f * w * 0.48f, y), Offset(w * 0.5f + f * w * 0.48f, y), strokeWidth = 2.5f)
                }
            }
        }
        // Dynamic screen glow halo
        if (glowStrength > 0.02f) {
            drawCircle(
                brush = Brush.radialGradient(
                    listOf(ambientColor.copy(alpha = 0.34f * glowStrength), Color.Transparent),
                    center = Offset(w * 0.5f, h * 0.38f),
                    radius = w * 0.58f,
                ),
                radius = w * 0.58f,
                center = Offset(w * 0.5f, h * 0.38f),
            )
        }
    }
}

@Composable
private fun CinemaPill(
    label: String,
    active: Boolean,
    accent: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = if (active) accent.copy(alpha = 0.24f) else GlassSurfaceHigh,
        border = BorderStroke(1.dp, if (active) accent else GlassBorder),
        modifier = modifier
            .height(42.dp)
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick),
    ) {
        Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 12.dp)) {
            Text(label, style = MaterialTheme.typography.labelLarge, fontWeight = if (active) FontWeight.Bold else FontWeight.Medium, color = if (active) accent else IceWhite, maxLines = 1)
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
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(label, style = MaterialTheme.typography.bodyMedium, color = MistGrey)
            Text(valueText, fontFamily = SpatialMonoFamily, style = MaterialTheme.typography.labelMedium, color = accent)
        }
        Slider(value = value, onValueChange = onChange, valueRange = range, colors = SliderDefaults.colors(thumbColor = accent, activeTrackColor = accent))
    }
}

private fun formatTime(ms: Long): String {
    val sec = (ms / 1000L).coerceAtLeast(0L)
    val m = sec / 60L
    val s = sec % 60L
    return "%02d:%02d".format(m, s)
}
