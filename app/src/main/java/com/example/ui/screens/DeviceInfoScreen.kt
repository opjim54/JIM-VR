package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.core.DeviceCapabilitiesReport
import com.example.core.LocalLanguage
import com.example.core.ThermalStatus
import com.example.core.UiCopy
import com.example.ui.components.VrGlassCard
import com.example.ui.components.VrTopBar
import com.example.ui.theme.AirCyan
import com.example.ui.theme.EmeraldLive
import com.example.ui.theme.GlassBorder
import com.example.ui.theme.IceWhite
import com.example.ui.theme.MistGrey
import com.example.ui.theme.SpatialMonoFamily
import com.example.ui.theme.SunriseGold

@Composable
fun DeviceInfoScreen(
    capabilities: DeviceCapabilitiesReport,
    thermalStatus: ThermalStatus,
    measuredFps: Int,
    onBack: () -> Unit,
    onToggleLanguage: () -> Unit,
) {
    BackHandler(onBack = onBack)
    val lang = LocalLanguage.current

    Box(modifier = Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing), contentAlignment = Alignment.TopCenter) {
        Column(modifier = Modifier.fillMaxSize().widthIn(max = 760.dp)) {
            VrTopBar(
                title = UiCopy.t(lang, "Device Information", "ডিভাইস তথ্য"),
                measuredFps = measuredFps,
                onBack = onBack,
                onToggleLanguage = onToggleLanguage,
            )
            LazyColumn(
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 98.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                item {
                    VrGlassCard(borderColor = AirCyan.copy(alpha = 0.5f)) {
                        Text(UiCopy.t(lang, "Hardware & OS", "হার্ডওয়্যার ও সিস্টেম"), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = IceWhite)
                        Spacer(Modifier.height(6.dp))
                        InfoKv("Model", "${capabilities.manufacturer} ${capabilities.model}", AirCyan)
                        InfoKv("Android", "${capabilities.androidVersion} (API ${capabilities.sdkInt})", IceWhite)
                        InfoKv("ABIs", capabilities.supportedAbis, MistGrey)
                        InfoKv("CPU Cores", "${capabilities.cpuCores}", EmeraldLive)
                        InfoKv("RAM (Free / Total)", "${capabilities.availRamMb} / ${capabilities.totalRamMb} MB", AirCyan)
                        InfoKv("Display", "${capabilities.screenWidthPx}×${capabilities.screenHeightPx} @ ${capabilities.maxRefreshRate.toInt()} Hz", if (capabilities.supports90Hz) EmeraldLive else SunriseGold)
                    }
                }
                item {
                    VrGlassCard(borderColor = EmeraldLive.copy(alpha = 0.45f)) {
                        Text(UiCopy.t(lang, "XR Sensors & Tracking", "XR সেন্সর ও ট্র্যাকিং"), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = IceWhite)
                        Spacer(Modifier.height(6.dp))
                        InfoKv("Capability", if (UiCopy.isBn(lang)) capabilities.trackingSummaryBn else capabilities.trackingSummaryEn, EmeraldLive)
                        InfoKv("Gyroscope", if (capabilities.hasGyro) "Present" else "Absent", if (capabilities.hasGyro) EmeraldLive else SunriseGold)
                        InfoKv("Rotation Vector", if (capabilities.hasRotationVector) "Present" else "Absent", if (capabilities.hasRotationVector) EmeraldLive else SunriseGold)
                        InfoKv("Accelerometer", if (capabilities.hasAccel) "Present" else "Absent", if (capabilities.hasAccel) EmeraldLive else SunriseGold)
                        InfoKv("Magnetometer", if (capabilities.hasMag) "Present" else "Absent", if (capabilities.hasMag) EmeraldLive else SunriseGold)
                        InfoKv("ARCore 6DoF", capabilities.arCoreStatus, if (capabilities.arCore6DofSupported) EmeraldLive else SunriseGold)
                        InfoKv("Cameras", "${capabilities.cameraCount} (Back: ${capabilities.hasBackCamera}, Front: ${capabilities.hasFrontCamera})", AirCyan)
                        InfoKv("MediaPipe Model", if (capabilities.mediaPipeModelReady) "Bundled (7.5 MB)" else "Fallback", if (capabilities.mediaPipeModelReady) EmeraldLive else SunriseGold)
                    }
                }
                item {
                    VrGlassCard(borderColor = GlassBorder) {
                        Text(UiCopy.t(lang, "Encoding & Thermals", "রেকর্ডিং ও তাপমাত্রা"), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = IceWhite)
                        Spacer(Modifier.height(6.dp))
                        InfoKv("Thermal State", UiCopy.t(lang, thermalStatus.level.labelEn, thermalStatus.level.labelBn), EmeraldLive)
                        InfoKv("Battery Temp", if (thermalStatus.batteryTempC > 0f) "${thermalStatus.batteryTempC}°C" else "N/A", SunriseGold)
                        InfoKv("Battery Level", if (thermalStatus.batteryPercent >= 0) "${thermalStatus.batteryPercent}%" else "N/A", AirCyan)
                        InfoKv("H.264 Max Size", "${capabilities.maxEncoderWidth}×${capabilities.maxEncoderHeight}", AirCyan)
                        InfoKv("1080p / 1440p Rec", "${capabilities.supports1080pRec} / ${capabilities.supports1440pRec}", EmeraldLive)
                        InfoKv("AGSL Lens Shader", if (capabilities.supportsAgslShaders) "API 33+ Active" else "Legacy Vignette", AirCyan)
                        InfoKv("Recommended Quality", capabilities.recommendedQuality.labelEn, EmeraldLive)
                    }
                }
            }
        }
    }
}

@Composable
private fun InfoKv(label: String, value: String, accent: Color) {
    Row(modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = MistGrey)
        Text(value, fontFamily = SpatialMonoFamily, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = accent)
    }
}
