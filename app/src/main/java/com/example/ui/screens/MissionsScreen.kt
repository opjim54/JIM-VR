package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.core.AppLanguage
import com.example.core.LocalLanguage
import com.example.core.VrSettings
import com.example.ui.components.VrGlassCard
import com.example.ui.components.VrTopBar
import com.example.ui.theme.AirCyan
import com.example.ui.theme.AuroraViolet
import com.example.ui.theme.EmeraldLive
import com.example.ui.theme.GlassBorder
import com.example.ui.theme.GlassSurfaceHigh
import com.example.ui.theme.IceWhite
import com.example.ui.theme.MistGrey
import com.example.ui.theme.SpatialDisplayFamily
import com.example.ui.theme.SpatialMonoFamily
import com.example.ui.theme.SunriseGold

private data class MissionItem(val title: String, val progress: Int, val goal: Int, val xp: Int)
private data class AchievementItem(val id: String, val titleEn: String, val titleBn: String, val descEn: String, val descBn: String, val unlocked: Boolean)

@Composable
fun MissionsScreen(
    settings: VrSettings,
    measuredFps: Int,
    onBack: () -> Unit,
    onToggleLanguage: () -> Unit,
) {
    BackHandler(onBack = onBack)
    val isBn = LocalLanguage.current == AppLanguage.BN
    val level = (settings.xpPoints / 250) + 1
    val xpInLevel = settings.xpPoints % 250
    val progressFrac = xpInLevel / 250f

    val missions = listOf(
        MissionItem(
            title = if (isBn) "আর্কেডে ২টি গেম খেলুন" else "Play 2 VR Arcade games",
            progress = settings.dailyGamesPlayed.coerceAtMost(2),
            goal = 2,
            xp = 80,
        ),
        MissionItem(
            title = if (isBn) "এয়ার ড্র-তে ৩টি স্ট্রোক আঁকুন" else "Paint 3 strokes in Air Draw 3D",
            progress = settings.dailyDrawStrokes.coerceAtMost(3),
            goal = 3,
            xp = 50,
        ),
        MissionItem(
            title = if (isBn) "৩টি VR টুল বা মোড ব্যবহার করুন" else "Open 3 VR modes or tools",
            progress = settings.dailyToolsUsed.coerceAtMost(3),
            goal = 3,
            xp = 60,
        ),
    )

    val achievements = listOf(
        AchievementItem("first_game", "First Blade", "প্রথম খেলা", "Play any arcade game", "যেকোনো গেম খেলুন", settings.totalGamesPlayed >= 1),
        AchievementItem("five_games", "VR Gamer", "VR গেমার", "Play 5 sessions", "৫ বার গেম খেলুন", settings.totalGamesPlayed >= 5),
        AchievementItem("kopa_pro", "Kopa Master", "কোপা মাস্টার", "Reach 250+ in Kopa", "কোপায় ২৫০+ স্কোর", settings.kopaBestScore >= 250),
        AchievementItem("artist", "Light Painter", "আলোর শিল্পী", "Paint in Air Draw 3D", "এয়ার ড্র-তে আঁকুন", settings.dailyDrawStrokes >= 1),
        AchievementItem("audio3d", "Spatial Ears", "3D শ্রোতা", "Enable 3D Audio Reverb", "3D অডিও চালু রাখুন", settings.spatialAudioEnabled),
        AchievementItem("sbs_pro", "Headset Explorer", "হেডসেট এক্সপ্লোরার", "Try SBS VR Mode", "SBS VR চালু করুন", settings.sbsVrMode || settings.selectedViewerId != "vrbox-1"),
        AchievementItem("bilingual", "Bilingual VR", "দ্বিভাষিক VR", "Switch to বাংলা", "বাংলা ভাষা চালু করুন", settings.language == AppLanguage.BN),
        AchievementItem("level3", "XP Climber", "XP ক্লাইম্বার", "Reach Level 3", "লেভেল ৩-এ উঠুন", level >= 3),
        AchievementItem("streak", "Daily Visitor", "নিয়মিত অভিযাত্রী", "Keep a 1+ day streak", "১+ দিনের স্ট্রিক", settings.streakDays >= 1),
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.safeDrawing),
        contentAlignment = Alignment.TopCenter,
    ) {
        Column(modifier = Modifier.fillMaxSize().widthIn(max = 720.dp)) {
            VrTopBar(
                title = if (isBn) "মিশন ও অর্জন" else "Missions & Achievements",
                measuredFps = measuredFps,
                onBack = onBack,
                onToggleLanguage = onToggleLanguage,
            )

            LazyColumn(
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                item {
                    VrGlassCard(borderColor = AirCyan.copy(alpha = 0.6f)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column {
                                Text(
                                    text = if (isBn) "লেভেল $level" else "Level $level",
                                    fontFamily = SpatialDisplayFamily,
                                    style = MaterialTheme.typography.headlineMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = IceWhite,
                                )
                                Text(
                                    text = "${settings.xpPoints} XP • ${250 - xpInLevel} XP ${if (isBn) "পরবর্তী লেভেলে" else "to next level"}",
                                    fontFamily = SpatialMonoFamily,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = AirCyan,
                                )
                            }
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = SunriseGold.copy(alpha = 0.18f),
                                border = BorderStroke(1.dp, SunriseGold),
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                                ) {
                                    Icon(Icons.Filled.LocalFireDepartment, contentDescription = null, tint = SunriseGold, modifier = Modifier.size(18.dp))
                                    Text(
                                        text = "${settings.streakDays}d",
                                        fontFamily = SpatialMonoFamily,
                                        fontWeight = FontWeight.Bold,
                                        color = SunriseGold,
                                    )
                                }
                            }
                        }
                        Spacer(Modifier.height(12.dp))
                        LinearProgressIndicator(
                            progress = { progressFrac },
                            color = AirCyan,
                            trackColor = GlassSurfaceHigh,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(10.dp)
                                .clip(RoundedCornerShape(6.dp)),
                        )
                    }
                }

                item {
                    Text(
                        text = if (isBn) "আজকের মিশন" else "Daily Missions",
                        style = MaterialTheme.typography.titleMedium,
                        color = IceWhite,
                        fontWeight = FontWeight.Bold,
                    )
                }

                missions.forEach { m ->
                    val done = m.progress >= m.goal
                    item {
                        VrGlassCard(borderColor = if (done) EmeraldLive.copy(alpha = 0.7f) else GlassBorder) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Icon(
                                        imageVector = if (done) Icons.Filled.CheckCircle else Icons.Filled.Star,
                                        contentDescription = null,
                                        tint = if (done) EmeraldLive else AuroraViolet,
                                        modifier = Modifier.size(20.dp),
                                    )
                                    Text(m.title, style = MaterialTheme.typography.bodyLarge, color = IceWhite)
                                }
                                Text(
                                    text = "${m.progress}/${m.goal} • +${m.xp} XP",
                                    fontFamily = SpatialMonoFamily,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (done) EmeraldLive else MistGrey,
                                )
                            }
                            Spacer(Modifier.height(8.dp))
                            LinearProgressIndicator(
                                progress = { (m.progress.toFloat() / m.goal).coerceIn(0f, 1f) },
                                color = if (done) EmeraldLive else AuroraViolet,
                                trackColor = GlassSurfaceHigh,
                                modifier = Modifier.fillMaxWidth().height(7.dp).clip(RoundedCornerShape(4.dp)),
                            )
                        }
                    }
                }

                item {
                    Text(
                        text = "${if (isBn) "অর্জন" else "Achievements"} (${achievements.count { it.unlocked }}/${achievements.size})",
                        style = MaterialTheme.typography.titleMedium,
                        color = IceWhite,
                        fontWeight = FontWeight.Bold,
                    )
                }

                achievements.chunked(2).forEach { pair ->
                    item {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            pair.forEach { a ->
                                Surface(
                                    shape = RoundedCornerShape(16.dp),
                                    color = if (a.unlocked) EmeraldLive.copy(alpha = 0.16f) else GlassSurfaceHigh.copy(alpha = 0.6f),
                                    border = BorderStroke(1.dp, if (a.unlocked) EmeraldLive else GlassBorder),
                                    modifier = Modifier.weight(1f),
                                ) {
                                    Column(
                                        modifier = Modifier.padding(12.dp),
                                        verticalArrangement = Arrangement.spacedBy(4.dp),
                                    ) {
                                        Icon(
                                            Icons.Filled.EmojiEvents,
                                            contentDescription = null,
                                            tint = if (a.unlocked) SunriseGold else MistGrey,
                                            modifier = Modifier.size(20.dp),
                                        )
                                        Text(
                                            text = if (isBn) a.titleBn else a.titleEn,
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = FontWeight.Bold,
                                            color = if (a.unlocked) IceWhite else MistGrey,
                                        )
                                        Text(
                                            text = if (isBn) a.descBn else a.descEn,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MistGrey,
                                        )
                                    }
                                }
                            }
                            if (pair.size == 1) Spacer(Modifier.weight(1f))
                        }
                    }
                }
            }
        }
    }
}
