package com.example.ui.screens

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.PanTool
import androidx.compose.material.icons.filled.RemoveRedEye
import androidx.compose.material.icons.filled.RocketLaunch
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material.icons.filled.ViewInAr
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.core.AppLanguage
import com.example.core.DeviceCapabilitiesReport
import com.example.core.HandCursorState
import com.example.core.UiCopy
import com.example.core.ViewerCatalog
import com.example.core.VrSettings
import com.example.ui.components.VrGlassCard
import com.example.ui.theme.AirCyan
import com.example.ui.theme.EmeraldLive
import com.example.ui.theme.GlassBorder
import com.example.ui.theme.GlassSurfaceHigh
import com.example.ui.theme.IceWhite
import com.example.ui.theme.MistGrey
import com.example.ui.theme.SpatialDisplayFamily
import com.example.ui.theme.SpatialMonoFamily
import com.example.ui.theme.SunriseGold
import com.example.ui.theme.VoidBlack

/**
 * Friendly 4-step interactive first-run onboarding wizard (EN / বাংলা) so any user
 * can easily choose language, headset lenses, verify hand tracking / pinch, and review hardware readiness.
 */
@Composable
fun SetupWizardScreen(
    settings: VrSettings,
    capabilities: DeviceCapabilitiesReport,
    hasCameraPermission: Boolean,
    handCursor: HandCursorState,
    onSelectLanguage: (AppLanguage) -> Unit,
    onSelectViewerProfile: (String) -> Unit,
    onCameraGranted: (Boolean) -> Unit,
    onCompleteSetup: () -> Unit,
) {
    var step by remember { mutableIntStateOf(0) }
    var pinchCount by remember { mutableIntStateOf(0) }
    var prevPinch by remember { mutableStateOf(false) }
    val lang = settings.language

    LaunchedEffect(handCursor.isPinching) {
        if (step == 2 && handCursor.isPinching && !prevPinch) {
            pinchCount = (pinchCount + 1).coerceAtMost(3)
        }
        prevPinch = handCursor.isPinching
    }

    val camLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        onCameraGranted(granted)
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(16.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 560.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            // Header + Skip
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    (0..3).forEach { i ->
                        Box(
                            modifier = Modifier
                                .height(6.dp)
                                .width(if (i == step) 28.dp else 10.dp)
                                .clip(CircleShape)
                                .background(if (i <= step) AirCyan else GlassBorder),
                        )
                    }
                }
                TextButton(onClick = onCompleteSetup) {
                    Text(UiCopy.t(lang, "Skip Setup", "বাদ দিন"), color = MistGrey)
                }
            }

            VrGlassCard(borderColor = AirCyan.copy(alpha = 0.55f), backgroundAlpha = 0.88f) {
                when (step) {
                    0 -> {
                        Icon(Icons.Filled.ViewInAr, contentDescription = null, tint = AirCyan, modifier = Modifier.size(44.dp))
                        Spacer(Modifier.height(10.dp))
                        Text(UiCopy.t(lang, "Welcome to JIM-VR XR", "JIM-VR XR-এ স্বাগতম"), fontFamily = SpatialDisplayFamily, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold, color = IceWhite)
                        Spacer(Modifier.height(6.dp))
                        Text(
                            UiCopy.t(lang, "Choose your language. We'll help you set up your headset, hand tracking, and graphics in 30 seconds.", "আপনার ভাষা বেছে নিন। মাত্র ৩০ সেকেন্ডে হেডসেট, হ্যান্ড ট্র্যাকিং ও গ্রাফিক্স সেটআপ করুন।"),
                            style = MaterialTheme.typography.bodyLarge,
                            color = MistGrey,
                        )
                        Spacer(Modifier.height(16.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                            AppLanguage.entries.forEach { l ->
                                val sel = settings.language == l
                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    color = if (sel) AirCyan.copy(alpha = 0.24f) else GlassSurfaceHigh,
                                    border = BorderStroke(1.5.dp, if (sel) AirCyan else GlassBorder),
                                    modifier = Modifier.weight(1f).height(56.dp).clip(RoundedCornerShape(14.dp)).clickable { onSelectLanguage(l) },
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Text(l.displayLabel, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = if (sel) AirCyan else IceWhite)
                                    }
                                }
                            }
                        }
                    }

                    1 -> {
                        Icon(Icons.Filled.RemoveRedEye, contentDescription = null, tint = SunriseGold, modifier = Modifier.size(40.dp))
                        Spacer(Modifier.height(8.dp))
                        Text(UiCopy.t(lang, "Select Your Headset", "আপনার VR হেডসেট বাছাই করুন"), fontFamily = SpatialDisplayFamily, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, color = IceWhite)
                        Text(UiCopy.t(lang, "Applies calibrated IPD, FOV, and barrel distortion.", "সঠিক IPD, FOV ও লেন্স ডিস্টরশন সেট হবে।"), style = MaterialTheme.typography.bodyMedium, color = MistGrey)
                        Spacer(Modifier.height(12.dp))
                        listOf("vrbox-1", "vrbox-2", "shinecon-g10", "bobovr-z4", "cardboard-v2", "gearvr-2017", "daydream-2017").forEach { id ->
                            val p = remember(id) { ViewerCatalog.byId(id) }
                            val sel = settings.selectedViewerId == p.id
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = if (sel) EmeraldLive.copy(alpha = 0.2f) else GlassSurfaceHigh,
                                border = BorderStroke(1.dp, if (sel) EmeraldLive else GlassBorder),
                                modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp).clip(RoundedCornerShape(12.dp)).clickable { onSelectViewerProfile(p.id) },
                            ) {
                                Row(modifier = Modifier.padding(12.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                    Column {
                                        Text(p.title, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, color = if (sel) EmeraldLive else IceWhite)
                                        Text("FOV ${p.fovDeg.toInt()}° • IPD ${p.lensSeparationMm.toInt()}mm", style = MaterialTheme.typography.labelSmall, color = MistGrey)
                                    }
                                    if (sel) Icon(Icons.Filled.CheckCircle, contentDescription = null, tint = EmeraldLive)
                                }
                            }
                        }
                    }

                    2 -> {
                        Icon(Icons.Filled.PanTool, contentDescription = null, tint = EmeraldLive, modifier = Modifier.size(40.dp))
                        Spacer(Modifier.height(8.dp))
                        Text(UiCopy.t(lang, "Camera Hand Tracking", "ক্যামেরা হ্যান্ড ট্র্যাকিং"), fontFamily = SpatialDisplayFamily, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, color = IceWhite)
                        Text(
                            UiCopy.t(lang, "Raise your hand in front of the back camera. Pinch thumb + index finger together 3 times to test!", "ক্যামেরার সামনে হাত ধরুন এবং বৃদ্ধাঙ্গুলি ও তর্জনী ৩ বার একসাথে পিঞ্চ করুন।"),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MistGrey,
                        )
                        Spacer(Modifier.height(12.dp))
                        if (!hasCameraPermission) {
                            Button(
                                onClick = { camLauncher.launch(Manifest.permission.CAMERA) },
                                colors = ButtonDefaults.buttonColors(containerColor = EmeraldLive, contentColor = VoidBlack),
                                modifier = Modifier.fillMaxWidth().height(48.dp),
                            ) {
                                Text(UiCopy.t(lang, "Allow Camera Permission", "ক্যামেরা অনুমতি দিন"), fontWeight = FontWeight.Bold)
                            }
                        } else {
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = VoidBlack.copy(alpha = 0.6f),
                                border = BorderStroke(1.dp, if (pinchCount >= 3) EmeraldLive else AirCyan),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Column(modifier = Modifier.padding(14.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text(
                                        "${UiCopy.t(lang, "Pinch Test", "পিঞ্চ টেস্ট")}: $pinchCount / 3",
                                        fontFamily = SpatialMonoFamily,
                                        style = MaterialTheme.typography.titleLarge,
                                        fontWeight = FontWeight.Bold,
                                        color = if (pinchCount >= 3) EmeraldLive else AirCyan,
                                    )
                                    Text(
                                        if (handCursor.isDetected) "${UiCopy.t(lang, "Hand Detected", "হাত দেখা যাচ্ছে")} • ${(handCursor.confidence * 100).toInt()}%" else UiCopy.t(lang, "Good lighting helps tracking (or tap below to simulate)", "ভালো আলোতে হাত ধরুন (অথবা নিচে ট্যাপ করুন)"),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MistGrey,
                                    )
                                }
                            }
                            Spacer(Modifier.height(8.dp))
                            OutlinedButton(
                                onClick = { pinchCount = (pinchCount + 1).coerceAtMost(3) },
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Text(UiCopy.t(lang, "Tap to Count Test Pinch", "টেস্ট পিঞ্চ ট্যাপ করুন"), color = AirCyan)
                            }
                        }
                    }

                    else -> {
                        Icon(Icons.Filled.Verified, contentDescription = null, tint = EmeraldLive, modifier = Modifier.size(44.dp))
                        Spacer(Modifier.height(8.dp))
                        Text(UiCopy.t(lang, "Hardware Ready!", "ডিভাইস প্রস্তুত!"), fontFamily = SpatialDisplayFamily, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, color = IceWhite)
                        Spacer(Modifier.height(10.dp))
                        SetupSummaryRow(UiCopy.t(lang, "Tracking", "ট্র্যাকিং"), if (settings.language == AppLanguage.BN) capabilities.trackingSummaryBn else capabilities.trackingSummaryEn)
                        SetupSummaryRow(UiCopy.t(lang, "Display Max Hz", "ডিসপ্লে রিফ্রেশ"), "${capabilities.maxRefreshRate.toInt()} Hz")
                        SetupSummaryRow("MediaPipe 21-Joint", if (capabilities.mediaPipeModelReady) "Ready" else "Fallback")
                        SetupSummaryRow("ARCore 6DoF", capabilities.arCoreStatus)
                        SetupSummaryRow(UiCopy.t(lang, "Auto Quality", "প্রস্তাবিত কোয়ালিটি"), capabilities.recommendedQuality.labelEn)
                        SetupSummaryRow(UiCopy.t(lang, "AGSL Lens Shader", "AGSL লেন্স শেডার"), if (capabilities.supportsAgslShaders) "Enabled (API 33+)" else "Vignette Fallback")
                    }
                }

                Spacer(Modifier.height(18.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (step > 0) {
                        OutlinedButton(onClick = { step-- }, modifier = Modifier.weight(1f).height(50.dp)) {
                            Text(UiCopy.t(lang, "Back", "পেছনে"), color = IceWhite)
                        }
                    }
                    Button(
                        onClick = { if (step < 3) step++ else onCompleteSetup() },
                        colors = ButtonDefaults.buttonColors(containerColor = if (step == 3) EmeraldLive else AirCyan, contentColor = VoidBlack),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.weight(1.4f).height(50.dp),
                    ) {
                        if (step == 3) {
                            Icon(Icons.Filled.RocketLaunch, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                        }
                        Text(if (step < 3) UiCopy.t(lang, "Next", "পরবর্তী") else UiCopy.t(lang, "Enter JIM VR Home", "JIM VR হোমে ঢুকুন"), fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@Composable
private fun SetupSummaryRow(label: String, value: String) {
    Row(modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = MistGrey)
        Text(value, fontFamily = SpatialMonoFamily, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = EmeraldLive)
    }
}
