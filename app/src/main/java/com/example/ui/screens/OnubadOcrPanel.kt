package com.example.ui.screens

import android.Manifest
import android.annotation.SuppressLint
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.ImageSearch
import androidx.compose.material.icons.filled.StopCircle
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.core.LocalStrings
import com.example.engine.OnubadTranslator
import com.example.ui.components.StatusChip
import com.example.ui.theme.AirCyan
import com.example.ui.theme.CoralAlert
import com.example.ui.theme.EmeraldLive
import com.example.ui.theme.IceWhite
import com.example.ui.theme.MistGrey
import com.example.ui.theme.VoidBlack
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import java.util.concurrent.Executors

@SuppressLint("UnsafeOptInUsageError")
@Composable
fun OnubadOcrSection(
    hasCameraPermission: Boolean,
    onCameraGranted: (Boolean) -> Unit,
    onTextCaptured: (String, String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val s = LocalStrings.current
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    var liveOcrActive by remember { mutableStateOf(false) }
    var detectedText by remember { mutableStateOf("") }
    var translatedLive by remember { mutableStateOf("") }
    val recognizer = remember {
        TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
    }
    val executor = remember { Executors.newSingleThreadExecutor() }

    DisposableEffect(Unit) {
        onDispose {
            executor.shutdown()
            recognizer.close()
        }
    }

    val permLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        onCameraGranted(granted)
        if (granted) liveOcrActive = true
    }

    val photoOcrLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
    ) { uri ->
        if (uri != null) {
            runCatching {
                val image = InputImage.fromFilePath(context, uri)
                recognizer.process(image)
                    .addOnSuccessListener { visionText ->
                        val cleaned = visionText.text.lines()
                            .map { it.trim() }
                            .filter { it.isNotEmpty() }
                            .take(4)
                            .joinToString(" ")
                            .take(180)
                        if (cleaned.isNotEmpty()) {
                            val bn = OnubadTranslator.translate(cleaned, enToBn = true)
                            detectedText = cleaned
                            translatedLive = bn
                            onTextCaptured(cleaned, bn)
                        }
                    }
            }
        }
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Button(
                onClick = {
                    if (liveOcrActive) {
                        liveOcrActive = false
                    } else if (hasCameraPermission) {
                        liveOcrActive = true
                    } else {
                        permLauncher.launch(Manifest.permission.CAMERA)
                    }
                },
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (liveOcrActive) CoralAlert else AirCyan,
                    contentColor = VoidBlack,
                ),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .testTag("onubad_live_ocr_btn"),
            ) {
                Icon(
                    imageVector = if (liveOcrActive) Icons.Filled.StopCircle else Icons.Filled.CameraAlt,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = if (liveOcrActive) s.ocrStopCamera else s.ocrLiveCamera,
                    maxLines = 1,
                    fontWeight = FontWeight.Bold,
                )
            }
            OutlinedButton(
                onClick = {
                    photoOcrLauncher.launch(
                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
                    )
                },
                border = BorderStroke(1.dp, EmeraldLive.copy(alpha = 0.6f)),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = EmeraldLive),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .height(48.dp)
                    .testTag("onubad_photo_ocr_btn"),
            ) {
                Icon(Icons.Filled.ImageSearch, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text(s.ocrFromPhoto, maxLines = 1)
            }
        }

        if (liveOcrActive && !LocalInspectionMode.current) {
            Surface(
                shape = RoundedCornerShape(20.dp),
                border = BorderStroke(1.5.dp, AirCyan.copy(alpha = 0.7f)),
                color = VoidBlack,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(190.dp),
            ) {
                Box(modifier = Modifier.fillMaxSize()) {
                    var lastScanMs = remember { 0L }
                    AndroidView(
                        modifier = Modifier.fillMaxSize(),
                        factory = { ctx ->
                            val previewView = PreviewView(ctx).apply {
                                scaleType = PreviewView.ScaleType.FILL_CENTER
                                implementationMode = PreviewView.ImplementationMode.COMPATIBLE
                            }
                            val future = ProcessCameraProvider.getInstance(ctx)
                            future.addListener(
                                {
                                    runCatching {
                                        val provider = future.get()
                                        val preview = Preview.Builder().build().also {
                                            it.setSurfaceProvider(previewView.surfaceProvider)
                                        }
                                        val analysis = ImageAnalysis.Builder()
                                            .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                                            .build()
                                            .also { imageAnalysis ->
                                                imageAnalysis.setAnalyzer(executor) { proxy ->
                                                    val now = System.currentTimeMillis()
                                                    if (now - lastScanMs < 750L) {
                                                        proxy.close()
                                                        return@setAnalyzer
                                                    }
                                                    val mediaImage = proxy.image
                                                    if (mediaImage != null) {
                                                        lastScanMs = now
                                                        val input = InputImage.fromMediaImage(
                                                            mediaImage,
                                                            proxy.imageInfo.rotationDegrees,
                                                        )
                                                        recognizer.process(input)
                                                            .addOnSuccessListener { result ->
                                                                val txt = result.text.lines()
                                                                    .map { it.trim() }
                                                                    .filter { it.length >= 2 }
                                                                    .take(2)
                                                                    .joinToString(" ")
                                                                    .take(120)
                                                                if (txt.isNotEmpty() && txt != detectedText) {
                                                                    val bn = OnubadTranslator.translate(txt, enToBn = true)
                                                                    detectedText = txt
                                                                    translatedLive = bn
                                                                    onTextCaptured(txt, bn)
                                                                }
                                                            }
                                                            .addOnCompleteListener { proxy.close() }
                                                    } else {
                                                        proxy.close()
                                                    }
                                                }
                                            }
                                        provider.unbindAll()
                                        provider.bindToLifecycle(
                                            lifecycleOwner,
                                            CameraSelector.DEFAULT_BACK_CAMERA,
                                            preview,
                                            analysis,
                                        )
                                    }
                                },
                                ContextCompat.getMainExecutor(ctx),
                            )
                            previewView
                        },
                    )
                    // Subtle scanline HUD
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.verticalGradient(
                                    listOf(VoidBlack.copy(alpha = 0.25f), Color.Transparent, VoidBlack.copy(alpha = 0.85f)),
                                ),
                            ),
                    )
                    StatusChip(
                        label = s.ocrActiveBadge,
                        accent = EmeraldLive,
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(10.dp),
                    )
                    Column(
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .fillMaxWidth()
                            .padding(12.dp),
                    ) {
                        if (detectedText.isEmpty()) {
                            Text(s.ocrPointHint, style = MaterialTheme.typography.bodyMedium, color = MistGrey)
                        } else {
                            Text(
                                "${s.ocrDetectedLabel}: $detectedText",
                                style = MaterialTheme.typography.labelSmall,
                                color = AirCyan,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                translatedLive,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = IceWhite,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }
        }
    }
}
