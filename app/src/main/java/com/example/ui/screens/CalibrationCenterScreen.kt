package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.RemoveRedEye
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.WarningAmber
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
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.core.DeviceCapabilitiesReport
import com.example.core.LocalLanguage
import com.example.core.UiCopy
import com.example.core.ViewerCatalog
import com.example.core.VrSettings
import com.example.ui.components.VrGlassCard
import com.example.ui.components.VrTopBar
import com.example.ui.theme.AirCyan
import com.example.ui.theme.EmeraldLive
import com.example.ui.theme.GlassBorder
import com.example.ui.theme.GlassSurface
import com.example.ui.theme.GlassSurfaceHigh
import com.example.ui.theme.IceWhite
import com.example.ui.theme.MistGrey
import com.example.ui.theme.SpatialMonoFamily
import com.example.ui.theme.SunriseGold
import com.example.ui.theme.VoidBlack

@Composable
fun CalibrationCenterScreen(
    settings: VrSettings,
    capabilities: DeviceCapabilitiesReport,
    measuredFps: Int,
    onBack: () -> Unit,
    onToggleLanguage: () -> Unit,
    onSelectViewerProfile: (String) -> Unit,
    onSetIpd: (Float) -> Unit,
    onSetFov: (Float) -> Unit,
    onSetBarrel: (Float) -> Unit,
    onSetChromatic: (Float) -> Unit,
    onSetVignette: (Float) -> Unit,
    onSetSeparationDp: (Float) -> Unit,
    onSetEyeAlignX: (Float) -> Unit,
    onSetEyeAlignY: (Float) -> Unit,
    onToggleSbs: () -> Unit,
    onResetCalibration: () -> Unit,
) {
    BackHandler(onBack = onBack)
    val lang = LocalLanguage.current
    var search by remember { mutableStateOf("") }
    val active = remember(settings.selectedViewerId) { ViewerCatalog.byId(settings.selectedViewerId) }
    val popularIds = remember { listOf("cardboard-v2", "vrbox-1", "vrbox-2", "shinecon-g10", "bobovr-z4", "gearvr-2017", "daydream-2017") }
    val matches = remember(search) { ViewerCatalog.search(search, null) }

    Box(modifier = Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing), contentAlignment = Alignment.TopCenter) {
        Column(modifier = Modifier.fillMaxSize().widthIn(max = 780.dp)) {
            VrTopBar(
                title = UiCopy.t(lang, "VR Calibration Center", "VR ক্যালিব্রেশন সেন্টার"),
                measuredFps = measuredFps,
                onBack = onBack,
                onToggleLanguage = onToggleLanguage,
            )

            LazyColumn(
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 98.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                // Live Dual-Eye Alignment & Barrel Distortion Test Preview
                item {
                    VrGlassCard(borderColor = AirCyan.copy(alpha = 0.6f)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text(UiCopy.t(lang, "Live Dual-Eye Alignment Test", "লাইভ আই-অ্যালাইনমেন্ট টেস্ট"), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = IceWhite)
                            Button(
                                onClick = onToggleSbs,
                                colors = ButtonDefaults.buttonColors(containerColor = if (settings.sbsVrMode) EmeraldLive else AirCyan, contentColor = VoidBlack),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.height(36.dp),
                                contentPadding = PaddingValues(horizontal = 12.dp),
                            ) {
                                Text(if (settings.sbsVrMode) "SBS ON" else "Test SBS", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                            }
                        }
                        Spacer(Modifier.height(10.dp))
                        Box(modifier = Modifier.fillMaxWidth().height(150.dp).clip(RoundedCornerShape(16.dp)).background(VoidBlack)) {
                            Canvas(modifier = Modifier.fillMaxSize()) {
                                val mid = size.width * 0.5f
                                val gap = settings.screenSeparationDp * 1.4f
                                val ipdPx = (settings.ipdMm - 63f) * 1.4f
                                val drawCross: (Float, Color) -> Unit = { cx, col ->
                                    val cy = size.height * 0.5f + settings.eyeAlignOffsetY
                                    val rBase = size.height * 0.34f * settings.fovScale.coerceIn(0.8f, 1.2f)
                                    drawCircle(col.copy(alpha = 0.35f), radius = rBase, center = Offset(cx, cy), style = Stroke(2f))
                                    drawCircle(col.copy(alpha = 0.7f), radius = rBase * 0.55f, center = Offset(cx, cy), style = Stroke(2.5f))
                                    drawLine(col, Offset(cx - rBase, cy), Offset(cx + rBase, cy), 2f)
                                    drawLine(col, Offset(cx, cy - rBase), Offset(cx, cy + rBase), 2f)
                                    drawCircle(IceWhite, radius = 5f, center = Offset(cx, cy))
                                }
                                drawRect(Color(0xFF0A1424), Offset(mid - gap * 0.5f, 0f), androidx.compose.ui.geometry.Size(gap.coerceAtLeast(2f), size.height))
                                drawCross(mid * 0.5f - ipdPx + settings.eyeAlignOffsetX, AirCyan)
                                drawCross(mid * 1.5f + ipdPx + settings.eyeAlignOffsetX, EmeraldLive)
                            }
                        }
                        Spacer(Modifier.height(6.dp))
                        Text(
                            UiCopy.t(lang, "Active Profile: ${active.title} • FOV ${active.fovDeg.toInt()}° • K1=${active.k1}", "সক্রিয় প্রোফাইল: ${active.title} • FOV ${active.fovDeg.toInt()}°"),
                            fontFamily = SpatialMonoFamily,
                            style = MaterialTheme.typography.labelSmall,
                            color = AirCyan,
                        )
                    }
                }

                // Quick Headset Brand Presets
                item {
                    VrGlassCard(borderColor = GlassBorder) {
                        Text(UiCopy.t(lang, "Popular Headset Presets", "জনপ্রিয় হেডসেট প্রিসেট"), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = IceWhite)
                        Spacer(Modifier.height(8.dp))
                        Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            popularIds.forEach { id ->
                                val p = ViewerCatalog.byId(id)
                                val sel = settings.selectedViewerId == p.id
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = if (sel) EmeraldLive.copy(alpha = 0.22f) else GlassSurfaceHigh,
                                    border = BorderStroke(1.dp, if (sel) EmeraldLive else GlassBorder),
                                    modifier = Modifier.clip(RoundedCornerShape(12.dp)).clickable { onSelectViewerProfile(p.id) },
                                ) {
                                    Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
                                        Text(p.title, style = MaterialTheme.typography.labelLarge, color = if (sel) EmeraldLive else IceWhite)
                                        Text("IPD ${p.lensSeparationMm.toInt()}mm • ${p.fovDeg.toInt()}°", style = MaterialTheme.typography.labelSmall, color = MistGrey)
                                    }
                                }
                            }
                        }
                        Spacer(Modifier.height(10.dp))
                        OutlinedTextField(
                            value = search,
                            onValueChange = { search = it },
                            singleLine = true,
                            placeholder = { Text(UiCopy.t(lang, "Search all 46 RealityLenses headsets…", "৪৬টি হেডসেট খুঁজুন…"), color = MistGrey) },
                            leadingIcon = { Icon(Icons.Filled.RemoveRedEye, contentDescription = null, tint = AirCyan) },
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = AirCyan, unfocusedBorderColor = GlassBorder,
                                focusedTextColor = IceWhite, unfocusedTextColor = IceWhite,
                                focusedContainerColor = GlassSurface.copy(alpha = 0.7f),
                                unfocusedContainerColor = GlassSurface.copy(alpha = 0.45f),
                            ),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth(),
                        )
                        if (search.isNotBlank()) {
                            Spacer(Modifier.height(6.dp))
                            Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                matches.take(12).forEach { p ->
                                    Surface(
                                        shape = RoundedCornerShape(10.dp),
                                        color = GlassSurfaceHigh,
                                        border = BorderStroke(1.dp, AirCyan.copy(alpha = 0.4f)),
                                        modifier = Modifier.clip(RoundedCornerShape(10.dp)).clickable { onSelectViewerProfile(p.id); search = "" },
                                    ) {
                                        Text(p.title, style = MaterialTheme.typography.labelMedium, color = IceWhite, modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp))
                                    }
                                }
                            }
                        }
                    }
                }

                // Precision Optics Tuning Sliders
                item {
                    VrGlassCard(borderColor = GlassBorder) {
                        Text(UiCopy.t(lang, "Custom Optics Tuning", "কাস্টম অপটিক্স টিউনিং"), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = IceWhite)
                        Spacer(Modifier.height(6.dp))
                        CalibSlider("IPD", "${settings.ipdMm.toInt()} mm", settings.ipdMm, 54f..74f, onSetIpd)
                        CalibSlider("FOV Scale", "${"%.2f".format(settings.fovScale)}x", settings.fovScale, 0.82f..1.18f, onSetFov)
                        CalibSlider("Barrel Distortion", "${(settings.barrelDistortion * 100).toInt()}%", settings.barrelDistortion, 0f..0.44f, onSetBarrel)
                        CalibSlider("Chromatic Correction", "${"%.3f".format(settings.chromaticCorrection)}", settings.chromaticCorrection, 0f..0.045f, onSetChromatic)
                        CalibSlider("Lens Vignette", "${(settings.lensVignette * 100).toInt()}%", settings.lensVignette, 0f..0.78f, onSetVignette)
                        CalibSlider("Screen Separation", "${settings.screenSeparationDp.toInt()} dp", settings.screenSeparationDp, 0f..16f, onSetSeparationDp)
                        CalibSlider("Eye Align X", "${settings.eyeAlignOffsetX.toInt()} px", settings.eyeAlignOffsetX, -24f..24f, onSetEyeAlignX)
                        CalibSlider("Eye Align Y", "${settings.eyeAlignOffsetY.toInt()} px", settings.eyeAlignOffsetY, -24f..24f, onSetEyeAlignY)
                        Spacer(Modifier.height(8.dp))
                        OutlinedButton(onClick = onResetCalibration, border = BorderStroke(1.dp, SunriseGold), modifier = Modifier.fillMaxWidth().height(46.dp)) {
                            Icon(Icons.Filled.Restore, contentDescription = null, tint = SunriseGold, modifier = Modifier.size(18.dp))
                            Text("  " + UiCopy.t(lang, "Reset to Recommended Defaults", "ডিফল্টে রিসেট করুন"), color = SunriseGold)
                        }
                    }
                }

                // Headset Compatibility Self-Test
                item {
                    VrGlassCard(borderColor = EmeraldLive.copy(alpha = 0.5f)) {
                        Text(UiCopy.t(lang, "Headset Compatibility Test", "হেডসেট কমপ্যাটিবিলিটি টেস্ট"), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = IceWhite)
                        Spacer(Modifier.height(8.dp))
                        CompatRow("Gyroscope / Rotation Vector", capabilities.hasGyro || capabilities.hasRotationVector, if (capabilities.hasGyro) "PASS" else "FALLBACK")
                        CompatRow("Accelerometer", capabilities.hasAccel, if (capabilities.hasAccel) "PASS" else "MISSING")
                        CompatRow("AGSL Distortion Shader (API 33+)", capabilities.supportsAgslShaders, if (capabilities.supportsAgslShaders) "PASS" else "VIGNETTE")
                        CompatRow("Back Camera (Hand Tracking)", capabilities.hasBackCamera, if (capabilities.hasBackCamera) "PASS" else "MISSING")
                        CompatRow("MediaPipe 21-Joint Model", capabilities.mediaPipeModelReady, if (capabilities.mediaPipeModelReady) "PASS" else "FALLBACK")
                        CompatRow("90 Hz Display", capabilities.supports90Hz, "${capabilities.maxRefreshRate.toInt()} Hz")
                        CompatRow("ARCore 6DoF", capabilities.arCore6DofSupported, if (capabilities.arCore6DofSupported) "READY" else "3DoF ONLY")
                    }
                }
            }
        }
    }
}

@Composable
private fun CalibSlider(label: String, valText: String, value: Float, range: ClosedFloatingPointRange<Float>, onChange: (Float) -> Unit) {
    Column {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(label, style = MaterialTheme.typography.bodyMedium, color = MistGrey)
            Text(valText, fontFamily = SpatialMonoFamily, style = MaterialTheme.typography.labelMedium, color = AirCyan)
        }
        Slider(value = value, onValueChange = onChange, valueRange = range, colors = SliderDefaults.colors(thumbColor = AirCyan, activeTrackColor = AirCyan))
    }
}

@Composable
private fun CompatRow(label: String, ok: Boolean, badge: String) {
    Row(modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Icon(if (ok) Icons.Filled.CheckCircle else Icons.Filled.WarningAmber, contentDescription = null, tint = if (ok) EmeraldLive else SunriseGold, modifier = Modifier.size(18.dp))
            Text(label, style = MaterialTheme.typography.bodyMedium, color = IceWhite)
        }
        Text(badge, fontFamily = SpatialMonoFamily, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = if (ok) EmeraldLive else SunriseGold)
    }
}
