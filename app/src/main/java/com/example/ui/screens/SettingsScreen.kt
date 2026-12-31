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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.SurroundSound
import androidx.compose.material.icons.filled.VerifiedUser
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.core.AppLanguage
import com.example.core.LocalStrings
import com.example.core.SpatialRoomPreset
import com.example.core.VrEnvironment
import com.example.core.VrSettings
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
import com.example.ui.theme.VoidBlack

@Composable
fun SettingsScreen(
    settings: VrSettings,
    measuredFps: Int,
    onBack: () -> Unit,
    onSelectLanguage: (AppLanguage) -> Unit,
    onSetBrandName: (String) -> Unit,
    onToggleFpsLock: () -> Unit,
    onToggleSbs: () -> Unit,
    onToggleAutoLandscape: () -> Unit,
    onSetIpd: (Float) -> Unit,
    onSetFov: (Float) -> Unit,
    onSetVignette: (Float) -> Unit,
    onSetBarrelDistortion: (Float) -> Unit,
    onToggleNoGyro: () -> Unit,
    onToggleHandTracking: () -> Unit,
    onToggleGazeClick: () -> Unit,
    onTogglePassthrough: () -> Unit,
    onToggleHaptics: () -> Unit,
    onToggleKopaSound: () -> Unit,
    onToggleSpatialAudio: () -> Unit,
    onSetReverbMix: (Float) -> Unit,
    onSetRoomPreset: (SpatialRoomPreset) -> Unit,
    onTestSpatialAudio: () -> Unit,
    onSetEnvironment: (VrEnvironment) -> Unit,
    onToggleDefaultKbBangla: () -> Unit,
) {
    BackHandler(onBack = onBack)
    val s = LocalStrings.current
    var brandDraft by remember(settings.brandName) { mutableStateOf(settings.brandName) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.safeDrawing),
        contentAlignment = Alignment.TopCenter,
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 720.dp),
        ) {
            VrTopBar(
                title = s.settingsTitle,
                measuredFps = measuredFps,
                onBack = onBack,
                onToggleLanguage = {
                    onSelectLanguage(if (settings.language == AppLanguage.EN) AppLanguage.BN else AppLanguage.EN)
                },
            )

            LazyColumn(
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                // Instant Language Switcher
                item {
                    VrGlassCard(borderColor = AirCyan.copy(alpha = 0.55f)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(Icons.Filled.Language, contentDescription = null, tint = AirCyan, modifier = Modifier.size(20.dp))
                            Text(s.settingsLanguageSection, style = MaterialTheme.typography.titleMedium, color = IceWhite)
                        }
                        Spacer(Modifier.height(4.dp))
                        Text(s.settingsLanguageDesc, style = MaterialTheme.typography.bodyMedium, color = MistGrey)
                        Spacer(Modifier.height(10.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            AppLanguage.entries.forEach { lang ->
                                val selected = settings.language == lang
                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    color = if (selected) AirCyan.copy(alpha = 0.22f) else GlassSurfaceHigh,
                                    border = BorderStroke(1.2.dp, if (selected) AirCyan else GlassBorder),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(50.dp)
                                        .testTag("lang_choice_${lang.code}")
                                        .clip(RoundedCornerShape(14.dp))
                                        .clickable { onSelectLanguage(lang) },
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.Center,
                                    ) {
                                        if (selected) {
                                            Icon(Icons.Filled.CheckCircle, contentDescription = null, tint = AirCyan, modifier = Modifier.size(18.dp))
                                            Spacer(Modifier.width(6.dp))
                                        }
                                        Text(
                                            text = lang.displayLabel,
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = if (selected) AirCyan else IceWhite,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // Custom Brand Name
                item {
                    VrGlassCard(borderColor = AuroraViolet.copy(alpha = 0.5f)) {
                        Text(s.settingsBrandSection, style = MaterialTheme.typography.titleMedium, color = IceWhite)
                        Spacer(Modifier.height(8.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            OutlinedTextField(
                                value = brandDraft,
                                onValueChange = { brandDraft = it },
                                label = { Text(s.settingsBrandLabel, color = MistGrey) },
                                placeholder = { Text(s.settingsBrandHint, color = MistGrey) },
                                singleLine = true,
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = AuroraViolet,
                                    unfocusedBorderColor = GlassBorder,
                                    focusedTextColor = IceWhite,
                                    unfocusedTextColor = IceWhite,
                                    focusedContainerColor = GlassSurface.copy(alpha = 0.7f),
                                    unfocusedContainerColor = GlassSurface.copy(alpha = 0.5f),
                                ),
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("brand_name_input"),
                            )
                            Button(
                                onClick = { onSetBrandName(brandDraft) },
                                colors = ButtonDefaults.buttonColors(containerColor = AuroraViolet, contentColor = IceWhite),
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .height(54.dp)
                                    .testTag("apply_brand_btn"),
                            ) {
                                Text(s.settingsApplyBrand)
                            }
                        }
                    }
                }

                // Display & 60 FPS VR
                item {
                    VrGlassCard(borderColor = GlassBorder) {
                        Text(s.settingsDisplaySection, style = MaterialTheme.typography.titleMedium, color = IceWhite)
                        Spacer(Modifier.height(8.dp))
                        SettingSwitchRow(s.settingsFpsLock, s.settingsFpsLockDesc, settings.fpsLock60) { onToggleFpsLock() }
                        SettingSwitchRow(s.settingsSbsMode, s.settingsSbsModeDesc, settings.sbsVrMode) { onToggleSbs() }
                        SettingSwitchRow(s.settingsAutoLandscape, s.settingsAutoLandscapeDesc, settings.autoLandscapeInSbs) { onToggleAutoLandscape() }
                        Spacer(Modifier.height(6.dp))
                        SettingSliderRow(s.settingsBarrelLabel, "${(settings.barrelDistortion * 100).toInt()}%", settings.barrelDistortion, 0f..0.42f, onSetBarrelDistortion)
                        SettingSliderRow(s.settingsIpdLabel, "${settings.ipdMm.toInt()} mm", settings.ipdMm, 54f..74f, onSetIpd)
                        SettingSliderRow(s.settingsFovLabel, "${"%.2f".format(settings.fovScale)}x", settings.fovScale, 0.82f..1.18f, onSetFov)
                        SettingSliderRow(s.settingsLensCurveLabel, "${(settings.lensVignette * 100).toInt()}%", settings.lensVignette, 0f..0.75f, onSetVignette)
                    }
                }

                // Sensors & Hand Tracking
                item {
                    VrGlassCard(borderColor = GlassBorder) {
                        Text(s.settingsTrackingSection, style = MaterialTheme.typography.titleMedium, color = IceWhite)
                        Spacer(Modifier.height(8.dp))
                        SettingSwitchRow(s.settingsNoGyroMode, s.settingsNoGyroDesc, settings.noGyroMode) { onToggleNoGyro() }
                        SettingSwitchRow(s.settingsHandTracking, s.settingsHandTrackingDesc, settings.handTrackingEnabled) { onToggleHandTracking() }
                        SettingSwitchRow(s.settingsGazeClick, s.settingsGazeClickDesc, settings.gazeClickEnabled) { onToggleGazeClick() }
                        SettingSwitchRow(s.settingsPassthrough, s.settingsPassthroughDesc, settings.passthroughEnabled) { onTogglePassthrough() }
                        SettingSwitchRow(s.settingsHaptics, s.settingsHapticsDesc, settings.hapticsEnabled) { onToggleHaptics() }
                        SettingSwitchRow(s.settingsKopaSound, s.settingsKopaSoundDesc, settings.kopaSoundEnabled) { onToggleKopaSound() }
                    }
                }

                // Spatial 3D Audio & Reverb Simulation
                item {
                    VrGlassCard(borderColor = EmeraldLive.copy(alpha = 0.55f)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(Icons.Filled.SurroundSound, contentDescription = null, tint = EmeraldLive, modifier = Modifier.size(20.dp))
                            Text(s.settingsSpatialSection, style = MaterialTheme.typography.titleMedium, color = IceWhite)
                        }
                        Spacer(Modifier.height(6.dp))
                        SettingSwitchRow(s.settingsSpatialToggle, s.settingsSpatialDesc, settings.spatialAudioEnabled) { onToggleSpatialAudio() }
                        SettingSliderRow(
                            s.settingsReverbMixLabel,
                            "${(settings.spatialReverbMix * 100).toInt()}%",
                            settings.spatialReverbMix,
                            0f..1f,
                            onSetReverbMix,
                        )
                        Text(s.settingsRoomPresetLabel, style = MaterialTheme.typography.bodyMedium, color = MistGrey)
                        Spacer(Modifier.height(6.dp))
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            listOf(
                                SpatialRoomPreset.IMAX to s.roomImax,
                                SpatialRoomPreset.HALL to s.roomHall,
                                SpatialRoomPreset.OPEN_AIR to s.roomOpenAir,
                                SpatialRoomPreset.STUDIO to s.roomStudio,
                            ).forEach { (preset, label) ->
                                val selected = settings.spatialRoomPreset == preset
                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    color = if (selected) EmeraldLive.copy(alpha = 0.22f) else GlassSurfaceHigh,
                                    border = BorderStroke(1.dp, if (selected) EmeraldLive else GlassBorder),
                                    modifier = Modifier
                                        .height(48.dp)
                                        .clip(RoundedCornerShape(14.dp))
                                        .clickable { onSetRoomPreset(preset) },
                                ) {
                                    Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 14.dp)) {
                                        Text(label, style = MaterialTheme.typography.labelLarge, color = if (selected) EmeraldLive else IceWhite)
                                    }
                                }
                            }
                        }
                        Spacer(Modifier.height(10.dp))
                        OutlinedButton(
                            onClick = onTestSpatialAudio,
                            border = BorderStroke(1.dp, EmeraldLive.copy(alpha = 0.6f)),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = EmeraldLive),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth().height(48.dp).testTag("settings_test_3d_audio"),
                        ) {
                            Icon(Icons.Filled.GraphicEq, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(s.spatialTestPing)
                        }
                    }
                }

                // Environment Picker
                item {
                    VrGlassCard(borderColor = GlassBorder) {
                        Text(s.settingsEnvironmentSection, style = MaterialTheme.typography.titleMedium, color = IceWhite)
                        Spacer(Modifier.height(10.dp))
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            listOf(
                                VrEnvironment.AURORA to s.envAurora,
                                VrEnvironment.CINEMA to s.envCinema,
                                VrEnvironment.RIVER to s.envRiver,
                                VrEnvironment.OBSIDIAN to s.envObsidian,
                            ).forEach { (env, label) ->
                                val selected = settings.environment == env
                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    color = if (selected) AirCyan.copy(alpha = 0.22f) else GlassSurfaceHigh,
                                    border = BorderStroke(1.dp, if (selected) AirCyan else GlassBorder),
                                    modifier = Modifier
                                        .height(48.dp)
                                        .clip(RoundedCornerShape(14.dp))
                                        .clickable { onSetEnvironment(env) },
                                ) {
                                    Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 14.dp)) {
                                        Text(
                                            text = label,
                                            style = MaterialTheme.typography.labelLarge,
                                            color = if (selected) AirCyan else IceWhite,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // Keyboard Default
                item {
                    VrGlassCard(borderColor = GlassBorder) {
                        Text(s.settingsKeyboardSection, style = MaterialTheme.typography.titleMedium, color = IceWhite)
                        Spacer(Modifier.height(6.dp))
                        SettingSwitchRow(s.settingsDefaultKbBn, s.settingsDefaultKbBnDesc, settings.defaultKeyboardBangla) { onToggleDefaultKbBangla() }
                    }
                }

                // Shizuku-Free Architecture Card
                item {
                    VrGlassCard(borderColor = EmeraldLive.copy(alpha = 0.55f)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(Icons.Filled.VerifiedUser, contentDescription = null, tint = EmeraldLive, modifier = Modifier.size(20.dp))
                            Text(s.settingsShizukuFreeTitle, style = MaterialTheme.typography.titleMedium, color = EmeraldLive)
                        }
                        Spacer(Modifier.height(4.dp))
                        Text(s.settingsShizukuFreeDesc, style = MaterialTheme.typography.bodyMedium, color = MistGrey)
                    }
                }
            }
        }
    }
}

@Composable
private fun SettingSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onToggle: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(title, style = MaterialTheme.typography.bodyLarge, color = IceWhite)
            Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = MistGrey)
        }
        Switch(
            checked = checked,
            onCheckedChange = { onToggle() },
            colors = SwitchDefaults.colors(checkedThumbColor = VoidBlack, checkedTrackColor = AirCyan),
        )
    }
}

@Composable
private fun SettingSliderRow(
    label: String,
    valueText: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    onChange: (Float) -> Unit,
) {
    Column {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(label, style = MaterialTheme.typography.bodyMedium, color = MistGrey)
            Text(valueText, fontFamily = SpatialMonoFamily, style = MaterialTheme.typography.labelMedium, color = AirCyan)
        }
        Slider(
            value = value,
            onValueChange = onChange,
            valueRange = range,
            colors = SliderDefaults.colors(thumbColor = AirCyan, activeTrackColor = AirCyan),
        )
    }
}
