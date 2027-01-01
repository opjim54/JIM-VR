package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.core.AppLanguage
import com.example.core.DeviceCapabilitiesReport
import com.example.core.GraphicsQuality
import com.example.core.LocalStrings
import com.example.core.PlaceLightingMode
import com.example.core.SpatialRoomPreset
import com.example.core.UiCopy
import com.example.core.UiThemePreset
import com.example.core.VrDestination
import com.example.core.VrSettings
import com.example.engine.ConnectedControllerInfo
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

private enum class SettingsTab(val en: String, val bn: String) {
    DISPLAY("VR Display", "ডিসপ্লে"),
    TRACKING("Tracking", "ট্র্যাকিং"),
    AUDIO("Audio", "অডিও"),
    RECORDING("Recording", "রেকর্ডিং"),
    ENVIRONMENTS("Places", "পরিবেশ"),
    CONTROLLERS("Controllers", "কন্ট্রোলার"),
    APPEARANCE("Appearance", "থিম ও ভাষা"),
}

/**
 * Organized 7-category premium XR Settings screen preserving every existing setting & test tag.
 */
@Composable
fun SettingsScreen(
    settings: VrSettings,
    capabilities: DeviceCapabilitiesReport = DeviceCapabilitiesReport(),
    connectedControllers: List<ConnectedControllerInfo> = emptyList(),
    measuredFps: Int,
    onBack: () -> Unit,
    onSelectLanguage: (AppLanguage) -> Unit,
    onSetBrandName: (String) -> Unit,
    onToggleFpsLock: () -> Unit,
    onSetTargetFps: (Int) -> Unit = {},
    onSetQuality: (GraphicsQuality) -> Unit = {},
    onToggleAdaptiveQuality: () -> Unit = {},
    onToggleSbs: () -> Unit,
    onToggleAutoLandscape: () -> Unit,
    onSetIpd: (Float) -> Unit,
    onSetFov: (Float) -> Unit,
    onSetVignette: (Float) -> Unit,
    onSetBarrelDistortion: (Float) -> Unit,
    onSetChromatic: (Float) -> Unit = {},
    onSetBrightness: (Float) -> Unit = {},
    onToggleNoGyro: () -> Unit,
    onSetHeadSensitivity: (Float) -> Unit = {},
    onToggleDriftCorrection: () -> Unit = {},
    onToggleStabilization: () -> Unit = {},
    onToggleArCore6Dof: () -> Unit = {},
    onToggleHandTracking: () -> Unit,
    onToggleGazeClick: () -> Unit,
    onSetDwellMs: (Int) -> Unit = {},
    onToggleFrontCameraHands: () -> Unit = {},
    onTogglePalmMenu: () -> Unit = {},
    onTogglePassthrough: () -> Unit,
    onToggleHaptics: () -> Unit,
    onToggleKopaSound: () -> Unit,
    onSetMasterVolume: (Float) -> Unit = {},
    onSetAmbientVolume: (Float) -> Unit = {},
    onToggleSpatialAudio: () -> Unit,
    onSetReverbMix: (Float) -> Unit,
    onSetRoomPreset: (SpatialRoomPreset) -> Unit,
    onTestSpatialAudio: () -> Unit,
    onSetEnvironment: (com.example.core.VrEnvironment) -> Unit,
    onToggleAutoEnvByTime: () -> Unit,
    onSetLightingMode: (PlaceLightingMode) -> Unit = {},
    onSetAutoSwitchMinutes: (Int) -> Unit = {},
    onSelectViewerProfile: (String) -> Unit,
    onToggleDefaultKbBangla: () -> Unit,
    onSetUiTheme: (UiThemePreset) -> Unit = {},
    onSetMenuTransparency: (Float) -> Unit = {},
    onSetAnimationIntensity: (Float) -> Unit = {},
    onNavigate: (VrDestination) -> Unit = {},
) {
    BackHandler(onBack = onBack)
    val s = LocalStrings.current
    val lang = settings.language
    var tab by remember { mutableStateOf(SettingsTab.DISPLAY) }
    var brandDraft by remember(settings.brandName) { mutableStateOf(settings.brandName) }
    val accent = Color(settings.uiThemePreset.accentHex)

    Box(modifier = Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing), contentAlignment = Alignment.TopCenter) {
        Column(modifier = Modifier.fillMaxSize().widthIn(max = 780.dp)) {
            VrTopBar(
                title = s.settingsTitle,
                measuredFps = measuredFps,
                onBack = onBack,
                onToggleLanguage = { onSelectLanguage(if (lang == AppLanguage.EN) AppLanguage.BN else AppLanguage.EN) },
            )

            // 7 Category Tabs
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                SettingsTab.entries.forEach { t ->
                    val sel = tab == t
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = if (sel) accent.copy(alpha = 0.24f) else GlassSurfaceHigh,
                        border = BorderStroke(1.dp, if (sel) accent else GlassBorder),
                        modifier = Modifier.height(42.dp).clip(RoundedCornerShape(12.dp)).clickable { tab = t },
                    ) {
                        Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 14.dp)) {
                            Text(UiCopy.t(lang, t.en, t.bn), style = MaterialTheme.typography.labelLarge, color = if (sel) accent else IceWhite)
                        }
                    }
                }
            }

            LazyColumn(
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 98.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                when (tab) {
                    SettingsTab.DISPLAY -> {
                        item {
                            VrGlassCard(borderColor = accent.copy(alpha = 0.5f)) {
                                SettingSwitchRow(s.settingsSbsMode, s.settingsSbsModeDesc, settings.sbsVrMode, onToggleSbs)
                                SettingSwitchRow(s.settingsAutoLandscape, s.settingsAutoLandscapeDesc, settings.autoLandscapeInSbs, onToggleAutoLandscape)
                                SettingSwitchRow(s.settingsFpsLock, s.settingsFpsLockDesc, settings.fpsLock60, onToggleFpsLock)
                                SettingSwitchRow(UiCopy.t(lang, "Adaptive Thermal Quality", "অ্যাডাপটিভ থার্মাল কোয়ালিটি"), UiCopy.t(lang, "Lowers particles automatically if phone heats up.", "ফোন গরম হলে নিজে থেকে লোড কমাবে।"), settings.adaptiveQuality, onToggleAdaptiveQuality)
                                Spacer(Modifier.height(6.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    listOf(60, 90).forEach { hz ->
                                        val allowed = hz == 60 || capabilities.supports90Hz
                                        val sel = settings.targetFps == hz
                                        Surface(
                                            shape = RoundedCornerShape(10.dp),
                                            color = if (sel) EmeraldLive.copy(alpha = 0.24f) else GlassSurfaceHigh,
                                            border = BorderStroke(1.dp, if (sel) EmeraldLive else GlassBorder),
                                            modifier = Modifier.height(40.dp).clip(RoundedCornerShape(10.dp)).clickable(enabled = allowed) { onSetTargetFps(hz) },
                                        ) {
                                            Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 14.dp)) {
                                                Text(if (allowed) "$hz FPS" else "$hz Hz (N/A)", fontFamily = SpatialMonoFamily, color = if (sel) EmeraldLive else if (allowed) IceWhite else MistGrey)
                                            }
                                        }
                                    }
                                }
                                Spacer(Modifier.height(8.dp))
                                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    GraphicsQuality.entries.forEach { q ->
                                        val sel = settings.graphicsQuality == q
                                        Surface(
                                            shape = RoundedCornerShape(10.dp),
                                            color = if (sel) accent.copy(alpha = 0.22f) else GlassSurfaceHigh,
                                            border = BorderStroke(1.dp, if (sel) accent else GlassBorder),
                                            modifier = Modifier.height(38.dp).clip(RoundedCornerShape(10.dp)).clickable { onSetQuality(q) },
                                        ) {
                                            Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 12.dp)) {
                                                Text(UiCopy.t(lang, q.labelEn, q.labelBn), color = if (sel) accent else IceWhite)
                                            }
                                        }
                                    }
                                }
                                SettingSliderRow(s.settingsIpdLabel, "${settings.ipdMm.toInt()} mm", settings.ipdMm, 54f..74f, onSetIpd)
                                SettingSliderRow(s.settingsFovLabel, "${"%.2f".format(settings.fovScale)}x", settings.fovScale, 0.82f..1.18f, onSetFov)
                                SettingSliderRow(s.settingsBarrelLabel, "${(settings.barrelDistortion * 100).toInt()}%", settings.barrelDistortion, 0f..0.44f, onSetBarrelDistortion)
                                SettingSliderRow("Chromatic Correction", "${"%.3f".format(settings.chromaticCorrection)}", settings.chromaticCorrection, 0f..0.045f, onSetChromatic)
                                SettingSliderRow(s.settingsLensCurveLabel, "${(settings.lensVignette * 100).toInt()}%", settings.lensVignette, 0f..0.75f, onSetVignette)
                                SettingSliderRow(UiCopy.t(lang, "Brightness", "উজ্জ্বলতা"), "${(settings.placeBrightness * 100).toInt()}%", settings.placeBrightness, 0.3f..1.15f, onSetBrightness)
                                OutlinedButton(onClick = { onNavigate(VrDestination.CALIBRATION_CENTER) }, modifier = Modifier.fillMaxWidth().height(46.dp)) {
                                    Text(UiCopy.t(lang, "Open Calibration Center (46 Headsets)", "ক্যালিব্রেশন সেন্টার খুলুন"), color = accent)
                                }
                            }
                        }
                    }

                    SettingsTab.TRACKING -> {
                        item {
                            VrGlassCard(borderColor = EmeraldLive.copy(alpha = 0.5f)) {
                                SettingSwitchRow(s.settingsNoGyroMode, s.settingsNoGyroDesc, settings.noGyroMode, onToggleNoGyro)
                                SettingSwitchRow(UiCopy.t(lang, "Drift Correction", "ড্রিফট কারেকশন"), UiCopy.t(lang, "Uses clean magnetic North reference when steady.", "স্থির অবস্থায় কম্পাস রেফারেন্স দিয়ে ড্রিফট কমায়।"), settings.driftCorrectionEnabled, onToggleDriftCorrection)
                                SettingSwitchRow(UiCopy.t(lang, "Motion Stabilization", "মোশন স্টেবিলাইজেশন"), UiCopy.t(lang, "Applies One Euro adaptive smoothing.", "হ্যান্ড ও হেড কম্পন দূর করে।"), settings.motionStabilization, onToggleStabilization)
                                SettingSwitchRow(
                                    UiCopy.t(lang, "ARCore 6DoF (Optional)", "ARCore 6DoF (অপশনাল)"),
                                    if (capabilities.arCore6DofSupported) capabilities.arCoreStatus else "${capabilities.arCoreStatus} — 3DoF remains active",
                                    settings.arCore6DofEnabled && capabilities.arCore6DofSupported,
                                    onToggleArCore6Dof,
                                )
                                SettingSliderRow(UiCopy.t(lang, "Head Sensitivity", "হেড সেন্সিটিভিটি"), "${"%.2f".format(settings.headSensitivity)}x", settings.headSensitivity, 0.5f..2.0f, onSetHeadSensitivity)
                                SettingSwitchRow(s.settingsHandTracking, s.settingsHandTrackingDesc, settings.handTrackingEnabled, onToggleHandTracking)
                                SettingSwitchRow(UiCopy.t(lang, "Use Front Camera for Hands", "ফ্রন্ট ক্যামেরা দিয়ে হাত ট্র্যাকিং"), UiCopy.t(lang, "Mirrors preview horizontally for handheld testing.", "হাতে ফোন ধরে টেস্ট করার জন্য।"), settings.useFrontCameraHands, onToggleFrontCameraHands)
                                SettingSwitchRow(UiCopy.t(lang, "Open-Palm Menu Gesture", "পাম-ওপেন মেনু জেসচার"), UiCopy.t(lang, "Show open palm briefly to summon Quick Settings.", "হাতের তালু দেখালে কুইক সেটিংস খুলবে।"), settings.palmMenuEnabled, onTogglePalmMenu)
                                SettingSwitchRow(s.settingsGazeClick, s.settingsGazeClickDesc, settings.gazeClickEnabled, onToggleGazeClick)
                                SettingSliderRow(UiCopy.t(lang, "Gaze Dwell Duration", "গেজ ডুয়েল সময়"), "${settings.dwellDurationMs} ms", settings.dwellDurationMs.toFloat(), 400f..2000f) { onSetDwellMs(it.toInt()) }
                                SettingSwitchRow(s.settingsPassthrough, s.settingsPassthroughDesc, settings.passthroughEnabled, onTogglePassthrough)
                                SettingSwitchRow(s.settingsHaptics, s.settingsHapticsDesc, settings.hapticsEnabled, onToggleHaptics)
                            }
                        }
                    }

                    SettingsTab.AUDIO -> {
                        item {
                            VrGlassCard(borderColor = EmeraldLive.copy(alpha = 0.5f)) {
                                SettingSliderRow(UiCopy.t(lang, "Master Volume", "মাস্টার ভলিউম"), "${(settings.masterVolume * 100).toInt()}%", settings.masterVolume, 0f..1f, onSetMasterVolume)
                                SettingSliderRow(UiCopy.t(lang, "Place Ambient Sound", "পরিবেশের শব্দ"), "${(settings.ambientVolume * 100).toInt()}%", settings.ambientVolume, 0f..1f, onSetAmbientVolume)
                                SettingSwitchRow(s.settingsSpatialToggle, s.settingsSpatialDesc, settings.spatialAudioEnabled, onToggleSpatialAudio)
                                SettingSwitchRow(s.settingsKopaSound, s.settingsKopaSoundDesc, settings.kopaSoundEnabled, onToggleKopaSound)
                                SettingSliderRow(s.settingsReverbMixLabel, "${(settings.spatialReverbMix * 100).toInt()}%", settings.spatialReverbMix, 0f..1f, onSetReverbMix)
                                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    listOf(
                                        SpatialRoomPreset.IMAX to s.roomImax,
                                        SpatialRoomPreset.HALL to s.roomHall,
                                        SpatialRoomPreset.OPEN_AIR to s.roomOpenAir,
                                        SpatialRoomPreset.STUDIO to s.roomStudio,
                                    ).forEach { (preset, label) ->
                                        val sel = settings.spatialRoomPreset == preset
                                        Surface(
                                            shape = RoundedCornerShape(12.dp),
                                            color = if (sel) EmeraldLive.copy(alpha = 0.22f) else GlassSurfaceHigh,
                                            border = BorderStroke(1.dp, if (sel) EmeraldLive else GlassBorder),
                                            modifier = Modifier.height(44.dp).clip(RoundedCornerShape(12.dp)).clickable { onSetRoomPreset(preset) },
                                        ) {
                                            Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 14.dp)) {
                                                Text(label, color = if (sel) EmeraldLive else IceWhite)
                                            }
                                        }
                                    }
                                }
                                Spacer(Modifier.height(8.dp))
                                OutlinedButton(onClick = onTestSpatialAudio, modifier = Modifier.fillMaxWidth().height(46.dp)) {
                                    Text(s.spatialTestPing, color = EmeraldLive)
                                }
                            }
                        }
                    }

                    SettingsTab.RECORDING -> {
                        item {
                            VrGlassCard(borderColor = SunriseGold.copy(alpha = 0.5f)) {
                                Text(UiCopy.t(lang, "Current Recording Profile", "বর্তমান রেকর্ডিং সেটিংস"), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = IceWhite)
                                Spacer(Modifier.height(6.dp))
                                Text("${settings.recMode.labelEn} • ${settings.recResolutionHeight}p • ${settings.recFps} FPS • ${settings.recBitrateMbps} Mbps", fontFamily = SpatialMonoFamily, color = SunriseGold)
                                Text(UiCopy.t(lang, "Saved to Movies/JIM VR", "সেভ হবে Movies/JIM VR-এ"), style = MaterialTheme.typography.bodySmall, color = MistGrey)
                                Spacer(Modifier.height(10.dp))
                                Button(onClick = { onNavigate(VrDestination.RECORDING_DASHBOARD) }, colors = ButtonDefaults.buttonColors(containerColor = SunriseGold, contentColor = VoidBlack), modifier = Modifier.fillMaxWidth().height(48.dp)) {
                                    Text(UiCopy.t(lang, "Open Recording Studio", "রেকর্ডিং স্টুডিও খুলুন"), fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }

                    SettingsTab.ENVIRONMENTS -> {
                        item {
                            VrGlassCard(borderColor = EmeraldLive.copy(alpha = 0.45f)) {
                                SettingSwitchRow(UiCopy.t(lang, "Auto Environment by Time", "সময় অনুযায়ী অটো পরিবেশ"), UiCopy.t(lang, "Changes sky & lighting smoothly.", "দিন ও রাত অনুযায়ী পরিবেশ বদলাবে।"), settings.autoEnvByTime, onToggleAutoEnvByTime)
                                Spacer(Modifier.height(8.dp))
                                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    PlaceLightingMode.entries.forEach { m ->
                                        val sel = settings.placeLightingMode == m
                                        Surface(
                                            shape = RoundedCornerShape(10.dp),
                                            color = if (sel) accent.copy(alpha = 0.22f) else GlassSurfaceHigh,
                                            border = BorderStroke(1.dp, if (sel) accent else GlassBorder),
                                            modifier = Modifier.height(40.dp).clip(RoundedCornerShape(10.dp)).clickable { onSetLightingMode(m) },
                                        ) {
                                            Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 12.dp)) {
                                                Text(UiCopy.t(lang, m.labelEn, m.labelBn), color = if (sel) accent else IceWhite)
                                            }
                                        }
                                    }
                                }
                                Spacer(Modifier.height(10.dp))
                                Button(onClick = { onNavigate(VrDestination.PLACES) }, colors = ButtonDefaults.buttonColors(containerColor = EmeraldLive, contentColor = VoidBlack), modifier = Modifier.fillMaxWidth().height(48.dp)) {
                                    Text(UiCopy.t(lang, "Browse All 20 Animated Places", "২০টি অ্যানিমেটেড পরিবেশ দেখুন"), fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }

                    SettingsTab.CONTROLLERS -> {
                        item {
                            VrGlassCard(borderColor = accent.copy(alpha = 0.5f)) {
                                Text(UiCopy.t(lang, "Connected Input Devices (${connectedControllers.size})", "সংযুক্ত ডিভাইস (${connectedControllers.size})"), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = IceWhite)
                                Spacer(Modifier.height(6.dp))
                                if (connectedControllers.isEmpty()) {
                                    Text(UiCopy.t(lang, "No Bluetooth gamepad/remote connected yet. Pair one in Android Settings or use a 2nd phone over Wi-Fi.", "কোনো গেমপ্যাড যুক্ত নেই। ব্লুটুথ বা ২য় ফোন রিমোট ব্যবহার করুন।"), color = MistGrey)
                                } else {
                                    connectedControllers.forEach { dev ->
                                        Row(modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                                            Text(dev.name, color = IceWhite)
                                            Text(UiCopy.t(lang, dev.kind.labelEn, dev.kind.labelBn), fontFamily = SpatialMonoFamily, color = EmeraldLive)
                                        }
                                    }
                                }
                                Spacer(Modifier.height(10.dp))
                                Button(onClick = { onNavigate(VrDestination.COMPANION_CONTROLLER) }, colors = ButtonDefaults.buttonColors(containerColor = accent, contentColor = VoidBlack), modifier = Modifier.fillMaxWidth().height(48.dp)) {
                                    Text(UiCopy.t(lang, "2nd Phone Wi-Fi Controller", "২য় ফোন রিমোট চালু করুন"), fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }

                    SettingsTab.APPEARANCE -> {
                        item {
                            VrGlassCard(borderColor = accent.copy(alpha = 0.55f)) {
                                Text(s.settingsLanguageSection, style = MaterialTheme.typography.titleMedium, color = IceWhite)
                                Spacer(Modifier.height(8.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                                    AppLanguage.entries.forEach { l ->
                                        val sel = lang == l
                                        Surface(
                                            shape = RoundedCornerShape(12.dp),
                                            color = if (sel) accent.copy(alpha = 0.24f) else GlassSurfaceHigh,
                                            border = BorderStroke(1.dp, if (sel) accent else GlassBorder),
                                            modifier = Modifier.weight(1f).height(48.dp).testTag("lang_choice_${l.code}").clip(RoundedCornerShape(12.dp)).clickable { onSelectLanguage(l) },
                                        ) {
                                            Box(contentAlignment = Alignment.Center) {
                                                Text(l.displayLabel, fontWeight = FontWeight.Bold, color = if (sel) accent else IceWhite)
                                            }
                                        }
                                    }
                                }
                                Spacer(Modifier.height(10.dp))
                                Text(UiCopy.t(lang, "UI Color Theme", "UI থিম"), style = MaterialTheme.typography.labelMedium, color = MistGrey)
                                Spacer(Modifier.height(6.dp))
                                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    UiThemePreset.entries.forEach { preset ->
                                        val sel = settings.uiThemePreset == preset
                                        val c = Color(preset.accentHex)
                                        Surface(
                                            shape = RoundedCornerShape(12.dp),
                                            color = if (sel) c.copy(alpha = 0.24f) else GlassSurfaceHigh,
                                            border = BorderStroke(1.dp, if (sel) c else GlassBorder),
                                            modifier = Modifier.height(40.dp).clip(RoundedCornerShape(12.dp)).clickable { onSetUiTheme(preset) },
                                        ) {
                                            Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 12.dp)) {
                                                Text(UiCopy.t(lang, preset.labelEn, preset.labelBn), color = if (sel) c else IceWhite)
                                            }
                                        }
                                    }
                                }
                                SettingSliderRow(UiCopy.t(lang, "Menu Opacity", "মেনু স্বচ্ছতা"), "${(settings.menuTransparency * 100).toInt()}%", settings.menuTransparency, 0.45f..0.95f, onSetMenuTransparency)
                                SettingSliderRow(UiCopy.t(lang, "Animation Intensity", "অ্যানিমেশন মাত্রা"), "${(settings.animationIntensity * 100).toInt()}%", settings.animationIntensity, 0f..1f, onSetAnimationIntensity)
                                SettingSwitchRow(s.settingsDefaultKbBn, s.settingsDefaultKbBnDesc, settings.defaultKeyboardBangla, onToggleDefaultKbBangla)
                                Spacer(Modifier.height(8.dp))
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    OutlinedTextField(
                                        value = brandDraft,
                                        onValueChange = { brandDraft = it },
                                        label = { Text(s.settingsBrandLabel, color = MistGrey) },
                                        singleLine = true,
                                        colors = OutlinedTextFieldDefaults.colors(
                                            focusedBorderColor = accent, unfocusedBorderColor = GlassBorder,
                                            focusedTextColor = IceWhite, unfocusedTextColor = IceWhite,
                                            focusedContainerColor = GlassSurface.copy(alpha = 0.7f),
                                            unfocusedContainerColor = GlassSurface.copy(alpha = 0.5f),
                                        ),
                                        modifier = Modifier.weight(1f).testTag("brand_name_input"),
                                    )
                                    Button(onClick = { onSetBrandName(brandDraft) }, colors = ButtonDefaults.buttonColors(containerColor = accent, contentColor = VoidBlack), modifier = Modifier.height(52.dp).testTag("apply_brand_btn")) {
                                        Text(s.settingsApplyBrand, fontWeight = FontWeight.Bold)
                                    }
                                }
                                Spacer(Modifier.height(10.dp))
                                OutlinedButton(onClick = { onNavigate(VrDestination.SETUP_WIZARD) }, modifier = Modifier.fillMaxWidth().height(46.dp)) {
                                    Text(UiCopy.t(lang, "Re-run Setup Wizard", "সেটআপ গাইড আবার চালান"), color = accent)
                                }
                                Spacer(Modifier.height(6.dp))
                                OutlinedButton(onClick = { onNavigate(VrDestination.DEVICE_INFO) }, modifier = Modifier.fillMaxWidth().height(46.dp)) {
                                    Text(UiCopy.t(lang, "View Device Info", "ডিভাইস তথ্য দেখুন"), color = IceWhite)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SettingSwitchRow(title: String, subtitle: String, checked: Boolean, onToggle: () -> Unit) {
    Row(modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
        Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
            Text(title, style = MaterialTheme.typography.bodyLarge, color = IceWhite)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MistGrey)
        }
        Switch(checked = checked, onCheckedChange = { onToggle() }, colors = SwitchDefaults.colors(checkedThumbColor = VoidBlack, checkedTrackColor = AirCyan))
    }
}

@Composable
private fun SettingSliderRow(label: String, valueText: String, value: Float, range: ClosedFloatingPointRange<Float>, onChange: (Float) -> Unit) {
    Column {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(label, style = MaterialTheme.typography.bodyMedium, color = MistGrey)
            Text(valueText, fontFamily = SpatialMonoFamily, style = MaterialTheme.typography.labelMedium, color = AirCyan)
        }
        Slider(value = value, onValueChange = onChange, valueRange = range, colors = SliderDefaults.colors(thumbColor = AirCyan, activeTrackColor = AirCyan))
    }
}
