package com.jimvr.xr.ui.onboarding

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.PanTool
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.jimvr.core.device.DeviceCapabilitiesSnapshot
import com.jimvr.core.optics.ViewerCatalog
import com.jimvr.xr.R
import com.jimvr.xr.data.AppLang
import com.jimvr.xr.data.JimVrSettings
import com.jimvr.xr.ui.theme.JimVrBrandMark
import com.jimvr.xr.ui.theme.JimVrColors
import com.jimvr.xr.ui.theme.SpatialGlassCard

/**
 * Beginner-friendly bilingual 4-step Onboarding Wizard:
 * 1. Welcome & Instant English / বাংলা Language Choice
 * 2. Automatic Honest Hardware Compatibility Scan
 * 3. Headset Selection (46 Presets or Phone-in-Hand Mode) + Camera Cover Tip
 * 4. Quick Hand & Gaze Gestures Reference -> Enter JIM-VR
 */
@Composable
fun OnboardingWizardScreen(
    settings: JimVrSettings,
    capabilities: DeviceCapabilitiesSnapshot,
    onSelectLanguage: (AppLang) -> Unit,
    onSelectViewer: (String, Float) -> Unit,
    onFinish: (applyRecommendedProfile: Boolean) -> Unit
) {
    var step by remember { mutableIntStateOf(0) }
    val isBn = settings.language == AppLang.BN
    val popularViewers = remember {
        listOf("shinecon_g10", "vrbox_2", "bobovr_z4", "cardboard_v2", "gearvr_2017", "generic_open_visor")
            .map { ViewerCatalog.findById(it) }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(Color(0xFF0E1B33), JimVrColors.ObsidianVoid)))
            .padding(20.dp)
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Top step indicator & Skip
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    JimVrBrandMark(size = 36.dp)
                    Text("JIM-VR", style = MaterialTheme.typography.titleLarge, color = JimVrColors.TextPrimary)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    repeat(4) { i ->
                        Box(
                            modifier = Modifier
                                .width(if (i == step) 24.dp else 8.dp)
                                .height(6.dp)
                                .clip(RoundedCornerShape(999.dp))
                                .background(if (i <= step) JimVrColors.OpticCyan else Color.White.copy(alpha = 0.2f))
                        )
                    }
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = stringResource(R.string.onboarding_skip),
                        color = JimVrColors.TextMuted,
                        style = MaterialTheme.typography.labelLarge,
                        modifier = Modifier.clickable { onFinish(true) }.padding(6.dp)
                    )
                }
            }

            Spacer(Modifier.height(18.dp))

            Box(modifier = Modifier.weight(1f)) {
                when (step) {
                    0 -> {
                        LazyColumn(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                            item {
                                SpatialGlassCard(elevated = true, accentBorder = JimVrColors.OpticCyan) {
                                    Text(stringResource(R.string.onboarding_welcome_title), style = MaterialTheme.typography.displaySmall, color = JimVrColors.TextPrimary)
                                    Spacer(Modifier.height(8.dp))
                                    Text(stringResource(R.string.onboarding_welcome_body), style = MaterialTheme.typography.bodyLarge, color = JimVrColors.TextSecondary)
                                }
                            }
                            item {
                                SpatialGlassCard {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Icon(Icons.Rounded.Language, contentDescription = null, tint = JimVrColors.OpticCyan)
                                        Text(stringResource(R.string.onboarding_pick_language), style = MaterialTheme.typography.titleMedium, color = JimVrColors.TextPrimary)
                                    }
                                    Spacer(Modifier.height(12.dp))
                                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
                                        LangCard("English", "Global interface & 27 guides", settings.language == AppLang.EN, Modifier.weight(1f)) {
                                            onSelectLanguage(AppLang.EN)
                                        }
                                        LangCard("বাংলা", "সম্পূর্ণ বাংলা ইন্টারফেস ও ২৭টি গাইড", settings.language == AppLang.BN, Modifier.weight(1f)) {
                                            onSelectLanguage(AppLang.BN)
                                        }
                                    }
                                }
                            }
                        }
                    }

                    1 -> {
                        LazyColumn(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            item {
                                SpatialGlassCard(elevated = true, accentBorder = JimVrColors.SignalEmerald) {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                        Icon(Icons.Rounded.Memory, contentDescription = null, tint = JimVrColors.SignalEmerald)
                                        Text(stringResource(R.string.onboarding_scan_title), style = MaterialTheme.typography.titleLarge, color = JimVrColors.TextPrimary)
                                    }
                                    Spacer(Modifier.height(12.dp))
                                    ScanRow(if (isBn) "ডিভাইস" else "Phone", "${capabilities.manufacturer} ${capabilities.model} (Android API ${capabilities.apiLevel})")
                                    ScanRow(if (isBn) "মেমোরি ও সিপিইউ" else "RAM & CPU", "${capabilities.totalRamMb} MB RAM · ${capabilities.cpuCores} Cores · ${capabilities.maxRefreshRateHz.toInt()} Hz")
                                    ScanRow(if (isBn) "হেড ট্র্যাকিং" else "Head Tracking", capabilities.bestHeadTrackingMode.name.replace('_', ' '))
                                    ScanRow(if (isBn) "হ্যান্ড ট্র্যাকিং" else "Hand Tracking", capabilities.handTrackingSupport.name.replace('_', ' '))
                                    ScanRow(if (isBn) "প্রস্তাবিত মান" else "Recommended Profile", capabilities.recommendedProfile.name)
                                }
                            }
                            item {
                                SpatialGlassCard {
                                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.Top) {
                                        Icon(Icons.Rounded.Info, contentDescription = null, tint = JimVrColors.CinemaAmber)
                                        Text(
                                            text = if (isBn) {
                                                "আপনার ফোনে জাইরোস্কোপ বা ARCore না থাকলেও JIM-VR ক্র্যাশ করবে না—স্বয়ংক্রিয়ভাবে উপযুক্ত বিকল্প মোড চালু হবে।"
                                            } else {
                                                "Missing a gyroscope or ARCore never blocks JIM-VR — adaptive capability fallbacks keep every core feature usable."
                                            },
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = JimVrColors.TextSecondary
                                        )
                                    }
                                }
                            }
                        }
                    }

                    2 -> {
                        LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            item {
                                Text(stringResource(R.string.onboarding_headset_title), style = MaterialTheme.typography.titleLarge, color = JimVrColors.TextPrimary)
                                Spacer(Modifier.height(4.dp))
                                Text(stringResource(R.string.onboarding_headset_no_box), style = MaterialTheme.typography.bodyMedium, color = JimVrColors.TextSecondary)
                            }
                            items(popularViewers, key = { it.id }) { viewer ->
                                val selected = viewer.id == settings.viewerId
                                SpatialGlassCard(
                                    accentBorder = if (selected) JimVrColors.OpticCyan else null,
                                    onClick = { onSelectViewer(viewer.id, viewer.lensSeparationMm) }
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column {
                                            Text("${viewer.brand} ${viewer.name}", style = MaterialTheme.typography.titleMedium, color = JimVrColors.TextPrimary)
                                            Text("FOV ${viewer.fovDeg.toInt()}° · IPD ${viewer.lensSeparationMm.toInt()}mm · k1=${viewer.k1}", style = MaterialTheme.typography.labelSmall, color = JimVrColors.TextMuted)
                                        }
                                        if (selected) Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = JimVrColors.OpticCyan)
                                    }
                                }
                            }
                            item {
                                SpatialGlassCard(accentBorder = JimVrColors.CinemaAmber) {
                                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                                        Icon(Icons.Rounded.Visibility, contentDescription = null, tint = JimVrColors.CinemaAmber)
                                        Text(stringResource(R.string.onboarding_camera_tip), style = MaterialTheme.typography.bodyMedium, color = JimVrColors.TextPrimary)
                                    }
                                }
                            }
                        }
                    }

                    else -> {
                        LazyColumn(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            item {
                                SpatialGlassCard(elevated = true, accentBorder = JimVrColors.PrismIndigo) {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                        Icon(Icons.Rounded.PanTool, contentDescription = null, tint = JimVrColors.OpticCyan)
                                        Text(if (isBn) "সহজ কন্ট্রোল ও জেসচার" else "Simple Controls & Gestures", style = MaterialTheme.typography.titleLarge, color = JimVrColors.TextPrimary)
                                    }
                                    Spacer(Modifier.height(12.dp))
                                    GestureLine(if (isBn) "পিন্চ (Pinch)" else "Pinch", if (isBn) "বুড়ো আঙুল ও তর্জনী এক করে ক্লিক বা জানালা ধরুন" else "Touch thumb + index finger to click or grab")
                                    GestureLine(if (isBn) "পোক (Index Poke)" else "Index Poke", if (isBn) "তর্জনী দিয়ে কাছের বাটনে আলতো টোকা দিন" else "Extend index finger to directly tap controls")
                                    GestureLine(if (isBn) "পাম মেনু (Palm Menu)" else "Palm Menu", if (isBn) "খোলা তালু ০.৫ সেকেন্ড ধরে রেখে মূল মেনু খুলুন" else "Hold open palm toward camera for 0.5s for Navigator")
                                    GestureLine(if (isBn) "গেজ ও বাটন" else "Gaze & Keys", if (isBn) "তাকিয়ে থাকলে ক্লিক হবে; ভলিউম ডাউন ভিউ সেন্টার করে" else "Look steady to dwell-click; Volume Down recenters view")
                                }
                            }
                            item {
                                SpatialGlassCard {
                                    Text(
                                        text = if (isBn) {
                                            "যেকোনো সময় হোম বা মেনু থেকে 'USER MANUAL' খুলে ২৭টি বিস্তারিত বাংলা/ইংরেজি গাইড পড়তে পারবেন।"
                                        } else {
                                            "Tap USER MANUAL anytime from the dock or Settings to search all 27 offline step-by-step guides."
                                        },
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = JimVrColors.TextSecondary
                                    )
                                }
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(14.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                if (step > 0) {
                    OutlinedButton(
                        onClick = { step-- },
                        modifier = Modifier.weight(1f).height(52.dp),
                        shape = RoundedCornerShape(16.dp)
                    ) {
                        Text(stringResource(R.string.action_back))
                    }
                }
                Button(
                    onClick = { if (step < 3) step++ else onFinish(true) },
                    modifier = Modifier.weight(1.5f).height(52.dp),
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = JimVrColors.OpticCyan, contentColor = Color(0xFF04131E))
                ) {
                    Text(
                        text = if (step < 3) stringResource(R.string.onboarding_next) else stringResource(R.string.onboarding_finish),
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}

@Composable
private fun LangCard(title: String, sub: String, selected: Boolean, modifier: Modifier, onClick: () -> Unit) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(18.dp))
            .background(if (selected) JimVrColors.OpticCyan.copy(alpha = 0.22f) else Color.White.copy(alpha = 0.05f))
            .border(1.5.dp, if (selected) JimVrColors.OpticCyan else Color.White.copy(alpha = 0.14f), RoundedCornerShape(18.dp))
            .clickable(onClick = onClick)
            .padding(16.dp)
    ) {
        Text(title, style = MaterialTheme.typography.titleLarge, color = JimVrColors.TextPrimary)
        Spacer(Modifier.height(4.dp))
        Text(sub, style = MaterialTheme.typography.bodyMedium, color = JimVrColors.TextSecondary)
    }
}

@Composable
private fun ScanRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = JimVrColors.TextMuted)
        Text(value, style = MaterialTheme.typography.labelLarge, color = JimVrColors.TextPrimary)
    }
}

@Composable
private fun GestureLine(name: String, desc: String) {
    Column(modifier = Modifier.padding(vertical = 5.dp)) {
        Text(name, style = MaterialTheme.typography.titleMedium, color = JimVrColors.OpticCyan)
        Text(desc, style = MaterialTheme.typography.bodyMedium, color = JimVrColors.TextSecondary)
    }
}
