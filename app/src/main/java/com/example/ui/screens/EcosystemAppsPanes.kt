package com.example.ui.screens

import android.Manifest
import android.content.ContentValues
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.media3.common.MediaItem
import androidx.media3.exoplayer.ExoPlayer
import com.example.core.LocalLanguage
import com.example.core.RecordingItem
import com.example.core.UiCopy
import com.example.ui.components.LocalIsSecondaryVrEye
import com.example.ui.components.VrGlassCard
import com.example.ui.theme.AirCyan
import com.example.ui.theme.CoralAlert
import com.example.ui.theme.EmeraldLive
import com.example.ui.theme.GlassBorder
import com.example.ui.theme.IceWhite
import com.example.ui.theme.MistGrey
import com.example.ui.theme.SpatialDisplayFamily
import com.example.ui.theme.SpatialMonoFamily
import com.example.ui.theme.SunriseGold
import com.example.ui.theme.VoidBlack
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

/** Media Player pane backed by Media3 ExoPlayer for audio & video playback. */
@Composable
fun MediaPlayerPane(
    onOpenInCinema: (Uri) -> Unit = {},
    compact: Boolean = false,
) {
    val context = LocalContext.current
    val lang = LocalLanguage.current
    val isSecondary = LocalIsSecondaryVrEye.current
    var currentUri by remember { mutableStateOf<Uri?>(null) }
    var playing by remember { mutableStateOf(false) }
    var posMs by remember { mutableLongStateOf(0L) }
    var durMs by remember { mutableLongStateOf(0L) }

    val player = remember(isSecondary) {
        if (isSecondary) null else ExoPlayer.Builder(context).build()
    }
    DisposableEffect(player) {
        onDispose { player?.release() }
    }
    LaunchedEffect(player, playing) {
        val p = player ?: return@LaunchedEffect
        while (true) {
            posMs = p.currentPosition.coerceAtLeast(0L)
            durMs = p.duration.takeIf { it > 0 } ?: 0L
            playing = p.isPlaying
            delay(400L)
        }
    }

    val mediaPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            currentUri = uri
            player?.apply {
                setMediaItem(MediaItem.fromUri(uri))
                prepare()
                playWhenReady = true
            }
        }
    }
    val videoPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            currentUri = uri
            player?.apply {
                setMediaItem(MediaItem.fromUri(uri))
                prepare()
                playWhenReady = true
            }
        }
    }

    Column(
        modifier = Modifier.fillMaxSize().padding(if (compact) 10.dp else 16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            Button(
                onClick = { videoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly)) },
                colors = ButtonDefaults.buttonColors(containerColor = EmeraldLive, contentColor = VoidBlack),
                modifier = Modifier.weight(1f).height(46.dp),
            ) {
                Text(UiCopy.t(lang, "Pick Video", "ভিডিও নিন"), fontWeight = FontWeight.Bold)
            }
            OutlinedButton(
                onClick = { mediaPicker.launch(arrayOf("audio/*", "video/*")) },
                border = BorderStroke(1.dp, AirCyan),
                modifier = Modifier.weight(1f).height(46.dp),
            ) {
                Icon(Icons.Filled.MusicNote, contentDescription = null, tint = AirCyan, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text(UiCopy.t(lang, "Pick Audio", "অডিও নিন"), color = AirCyan)
            }
        }
        VrGlassCard(borderColor = EmeraldLive.copy(alpha = 0.45f), modifier = Modifier.fillMaxWidth()) {
            Text(
                currentUri?.lastPathSegment ?: UiCopy.t(lang, "No media selected", "কোনো ফাইল নির্বাচন করা হয়নি"),
                style = MaterialTheme.typography.titleMedium,
                color = IceWhite,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            val safeDur = durMs.coerceAtLeast(1L)
            Slider(
                value = posMs.toFloat().coerceIn(0f, safeDur.toFloat()),
                onValueChange = { player?.seekTo(it.toLong()) },
                valueRange = 0f..safeDur.toFloat(),
                colors = SliderDefaults.colors(thumbColor = EmeraldLive, activeTrackColor = EmeraldLive),
            )
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("%02d:%02d / %02d:%02d".format((posMs / 1000) / 60, (posMs / 1000) % 60, (durMs / 1000) / 60, (durMs / 1000) % 60), fontFamily = SpatialMonoFamily, style = MaterialTheme.typography.labelSmall, color = MistGrey)
                Row {
                    IconButton(onClick = { if (player?.isPlaying == true) player.pause() else player?.play() }) {
                        Icon(if (playing) Icons.Filled.Pause else Icons.Filled.PlayArrow, contentDescription = "Play/Pause", tint = EmeraldLive)
                    }
                    val u = currentUri
                    if (u != null) {
                        OutlinedButton(onClick = { onOpenInCinema(u) }, modifier = Modifier.height(38.dp)) {
                            Text(UiCopy.t(lang, "VR Cinema", "VR সিনেমা"), style = MaterialTheme.typography.labelSmall, color = AirCyan)
                        }
                    }
                }
            }
        }
    }
}

/** File Manager pane browsing Movies/JIM VR + SAF picker. */
@Composable
fun FileManagerPane(
    recordings: List<RecordingItem>,
    onRefresh: () -> Unit,
    onOpenVideo: (Uri) -> Unit,
    onDelete: (String) -> Unit,
    compact: Boolean = false,
) {
    val context = LocalContext.current
    val lang = LocalLanguage.current
    var pickedName by remember { mutableStateOf<String?>(null) }
    val docPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            pickedName = uri.lastPathSegment ?: uri.toString()
            onOpenVideo(uri)
        }
    }

    Column(modifier = Modifier.fillMaxSize().padding(if (compact) 10.dp else 16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(
                onClick = { docPicker.launch(arrayOf("*/*")) },
                colors = ButtonDefaults.buttonColors(containerColor = SunriseGold, contentColor = VoidBlack),
                modifier = Modifier.weight(1f).height(44.dp),
            ) {
                Icon(Icons.Filled.FolderOpen, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text(UiCopy.t(lang, "Browse Device", "ফাইল ব্রাউজ করুন"), fontWeight = FontWeight.Bold)
            }
            IconButton(onClick = onRefresh) { Icon(Icons.Filled.Refresh, contentDescription = "Refresh", tint = AirCyan) }
        }
        pickedName?.let { Text("Opened: $it", style = MaterialTheme.typography.labelSmall, color = EmeraldLive) }
        LazyColumn(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            items(recordings, key = { it.id }) { item ->
                VrGlassCard(borderColor = GlassBorder) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(item.displayName, style = MaterialTheme.typography.labelLarge, color = IceWhite, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text("%.1f MB • ${item.width}×${item.height}".format(item.sizeBytes / (1024f * 1024f)), fontFamily = SpatialMonoFamily, style = MaterialTheme.typography.labelSmall, color = MistGrey)
                        }
                        IconButton(onClick = { onOpenVideo(Uri.parse(item.uriString)) }) { Icon(Icons.Filled.PlayArrow, contentDescription = "Play", tint = EmeraldLive) }
                        IconButton(onClick = {
                            val share = Intent(Intent.ACTION_SEND).apply {
                                type = item.mimeType
                                putExtra(Intent.EXTRA_STREAM, Uri.parse(item.uriString))
                                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                            }
                            runCatching { context.startActivity(Intent.createChooser(share, "Share")) }
                        }) { Icon(Icons.Filled.Share, contentDescription = "Share", tint = AirCyan) }
                        IconButton(onClick = { onDelete(item.uriString) }) { Icon(Icons.Filled.Delete, contentDescription = "Delete", tint = CoralAlert) }
                    }
                }
            }
        }
    }
}

/** Clock, Stopwatch & World Clocks pane. */
@Composable
fun ClockPane(compact: Boolean = false) {
    val lang = LocalLanguage.current
    var nowMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var swRunning by remember { mutableStateOf(false) }
    var swElapsedMs by remember { mutableLongStateOf(0L) }

    LaunchedEffect(swRunning) {
        var last = System.currentTimeMillis()
        while (true) {
            delay(200L)
            val cur = System.currentTimeMillis()
            nowMs = cur
            if (swRunning) swElapsedMs += (cur - last)
            last = cur
        }
    }

    val localFmt = remember { SimpleDateFormat("HH:mm:ss", Locale.US) }
    val dateFmt = remember { SimpleDateFormat("EEE, dd MMM yyyy", Locale.US) }
    val swSec = (swElapsedMs / 1000L).toInt()

    Column(modifier = Modifier.fillMaxSize().padding(if (compact) 10.dp else 16.dp), verticalArrangement = Arrangement.spacedBy(10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        VrGlassCard(borderColor = AirCyan.copy(alpha = 0.55f), modifier = Modifier.fillMaxWidth()) {
            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
                Text(localFmt.format(Date(nowMs)), fontFamily = SpatialMonoFamily, fontSize = if (compact) 30.sp else 42.sp, fontWeight = FontWeight.Bold, color = AirCyan)
                Text(dateFmt.format(Date(nowMs)), style = MaterialTheme.typography.labelMedium, color = MistGrey)
            }
        }
        VrGlassCard(borderColor = EmeraldLive.copy(alpha = 0.45f), modifier = Modifier.fillMaxWidth()) {
            Text(UiCopy.t(lang, "Stopwatch", "স্টপওয়াচ"), style = MaterialTheme.typography.labelSmall, color = MistGrey)
            Text("%02d:%02d.%d".format(swSec / 60, swSec % 60, (swElapsedMs % 1000L) / 100L), fontFamily = SpatialDisplayFamily, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold, color = EmeraldLive)
            Spacer(Modifier.height(6.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = { swRunning = !swRunning }, colors = ButtonDefaults.buttonColors(containerColor = EmeraldLive, contentColor = VoidBlack), modifier = Modifier.weight(1f)) {
                    Text(if (swRunning) "Pause" else "Start", fontWeight = FontWeight.Bold)
                }
                OutlinedButton(onClick = { swRunning = false; swElapsedMs = 0L }, modifier = Modifier.weight(1f)) {
                    Text("Reset", color = IceWhite)
                }
            }
        }
        if (!compact) {
            VrGlassCard(borderColor = GlassBorder, modifier = Modifier.fillMaxWidth()) {
                listOf("Dhaka" to "Asia/Dhaka", "UTC" to "UTC", "London" to "Europe/London", "Tokyo" to "Asia/Tokyo").forEach { (city, tz) ->
                    val f = SimpleDateFormat("HH:mm", Locale.US).apply { timeZone = TimeZone.getTimeZone(tz) }
                    Row(modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(city, color = MistGrey)
                        Text(f.format(Date(nowMs)), fontFamily = SpatialMonoFamily, color = IceWhite, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

/** Real CameraX viewfinder + photo capture saved to Pictures/JIM VR via MediaStore. */
@Composable
fun CameraPane(
    hasCameraPermission: Boolean,
    onCameraGranted: (Boolean) -> Unit,
    compact: Boolean = false,
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val lang = LocalLanguage.current
    val isSecondary = LocalIsSecondaryVrEye.current
    val permLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { onCameraGranted(it) }
    var imageCapture by remember { mutableStateOf<ImageCapture?>(null) }

    if (!hasCameraPermission) {
        Box(modifier = Modifier.fillMaxSize().padding(16.dp), contentAlignment = Alignment.Center) {
            Button(onClick = { permLauncher.launch(Manifest.permission.CAMERA) }, colors = ButtonDefaults.buttonColors(containerColor = AirCyan, contentColor = VoidBlack)) {
                Text(UiCopy.t(lang, "Allow Camera", "ক্যামেরা অনুমতি দিন"), fontWeight = FontWeight.Bold)
            }
        }
        return
    }
    if (isSecondary || LocalInspectionMode.current) {
        Box(modifier = Modifier.fillMaxSize().background(VoidBlack), contentAlignment = Alignment.Center) {
            Text("Camera Active", color = MistGrey)
        }
        return
    }

    Column(modifier = Modifier.fillMaxSize().padding(if (compact) 8.dp else 12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Box(modifier = Modifier.weight(1f).fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(VoidBlack)) {
            AndroidView(
                modifier = Modifier.fillMaxSize(),
                factory = { ctx ->
                    val pv = PreviewView(ctx)
                    val fut = ProcessCameraProvider.getInstance(ctx)
                    fut.addListener({
                        runCatching {
                            val provider = fut.get()
                            val prev = Preview.Builder().build().also { it.setSurfaceProvider(pv.surfaceProvider) }
                            val cap = ImageCapture.Builder().build()
                            imageCapture = cap
                            provider.unbindAll()
                            provider.bindToLifecycle(lifecycleOwner, CameraSelector.DEFAULT_BACK_CAMERA, prev, cap)
                        }
                    }, ContextCompat.getMainExecutor(ctx))
                    pv
                },
            )
        }
        Button(
            onClick = {
                val cap = imageCapture ?: return@Button
                val name = "JIM_VR_${SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())}.jpg"
                val values = ContentValues().apply {
                    put(MediaStore.MediaColumns.DISPLAY_NAME, name)
                    put(MediaStore.MediaColumns.MIME_TYPE, "image/jpeg")
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                        put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/JIM VR")
                    }
                }
                val opts = ImageCapture.OutputFileOptions.Builder(
                    context.contentResolver,
                    MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
                    values,
                ).build()
                cap.takePicture(
                    opts,
                    ContextCompat.getMainExecutor(context),
                    object : ImageCapture.OnImageSavedCallback {
                        override fun onImageSaved(out: ImageCapture.OutputFileResults) {
                            Toast.makeText(context, "Saved to Pictures/JIM VR", Toast.LENGTH_SHORT).show()
                        }
                        override fun onError(exc: ImageCaptureException) {
                            Toast.makeText(context, "Capture failed", Toast.LENGTH_SHORT).show()
                        }
                    },
                )
            },
            colors = ButtonDefaults.buttonColors(containerColor = EmeraldLive, contentColor = VoidBlack),
            modifier = Modifier.fillMaxWidth().height(48.dp),
        ) {
            Icon(Icons.Filled.CameraAlt, contentDescription = null)
            Spacer(Modifier.width(6.dp))
            Text(UiCopy.t(lang, "Capture Photo", "ছবি তুলুন"), fontWeight = FontWeight.Bold)
        }
    }
}
