package com.example.ui.screens

import android.content.Intent
import android.net.Uri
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
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.LocalLanguage
import com.example.core.RecordingItem
import com.example.core.UiCopy
import com.example.core.VrNotificationItem
import com.example.ui.components.VrGlassCard
import com.example.ui.components.VrTopBar
import com.example.ui.theme.AirCyan
import com.example.ui.theme.CoralAlert
import com.example.ui.theme.EmeraldLive
import com.example.ui.theme.GlassBorder
import com.example.ui.theme.IceWhite
import com.example.ui.theme.MistGrey
import com.example.ui.theme.SpatialMonoFamily
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun NotificationsScreen(
    notifications: List<VrNotificationItem>,
    measuredFps: Int,
    onBack: () -> Unit,
    onToggleLanguage: () -> Unit,
    onMarkAllRead: () -> Unit,
    onClearAll: () -> Unit,
) {
    BackHandler(onBack = onBack)
    val lang = LocalLanguage.current
    val fmt = SimpleDateFormat("HH:mm", Locale.US)

    Box(modifier = Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing), contentAlignment = Alignment.TopCenter) {
        Column(modifier = Modifier.fillMaxSize().widthIn(max = 760.dp)) {
            VrTopBar(
                title = UiCopy.t(lang, "Notifications", "নোটিফিকেশন"),
                measuredFps = measuredFps,
                onBack = onBack,
                onToggleLanguage = onToggleLanguage,
                trailing = {
                    IconButton(onClick = onMarkAllRead) { Icon(Icons.Filled.DoneAll, contentDescription = "Read all", tint = EmeraldLive) }
                },
            )
            LazyColumn(
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 98.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                if (notifications.isNotEmpty()) {
                    item {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                            TextButton(onClick = onClearAll) {
                                Text(UiCopy.t(lang, "Clear All", "সব মুছুন"), color = CoralAlert)
                            }
                        }
                    }
                    items(notifications, key = { it.id }) { n ->
                        VrGlassCard(borderColor = if (!n.isRead) AirCyan else GlassBorder) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Text(UiCopy.t(lang, n.titleEn, n.titleBn), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = IceWhite)
                                Text(fmt.format(Date(n.timestampMs)), fontFamily = SpatialMonoFamily, style = MaterialTheme.typography.labelSmall, color = MistGrey)
                            }
                            Spacer(Modifier.height(4.dp))
                            Text(UiCopy.t(lang, n.messageEn, n.messageBn), style = MaterialTheme.typography.bodyMedium, color = MistGrey)
                        }
                    }
                } else {
                    item {
                        VrGlassCard(borderColor = GlassBorder) {
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Filled.Notifications, contentDescription = null, tint = MistGrey)
                                Text(UiCopy.t(lang, "No notifications right now.", "এই মুহূর্তে কোনো নোটিফিকেশন নেই।"), color = MistGrey)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun DownloadsScreen(
    recordings: List<RecordingItem>,
    measuredFps: Int,
    onBack: () -> Unit,
    onToggleLanguage: () -> Unit,
    onPlayMedia: (Uri) -> Unit,
    onDeleteMedia: (String) -> Unit,
) {
    BackHandler(onBack = onBack)
    val context = LocalContext.current
    val lang = LocalLanguage.current

    Box(modifier = Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing), contentAlignment = Alignment.TopCenter) {
        Column(modifier = Modifier.fillMaxSize().widthIn(max = 760.dp)) {
            VrTopBar(
                title = UiCopy.t(lang, "Downloads & Saved Media", "ডাউনলোডস ও সেভড ফাইল"),
                measuredFps = measuredFps,
                onBack = onBack,
                onToggleLanguage = onToggleLanguage,
            )
            LazyColumn(
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 98.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                item {
                    VrGlassCard(borderColor = AirCyan.copy(alpha = 0.45f)) {
                        Text(UiCopy.t(lang, "Local Storage Folders", "লোকাল স্টোরেজ ফোল্ডার"), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = IceWhite)
                        Text(UiCopy.t(lang, "Movies/JIM VR (Recordings) • Pictures/JIM VR (Snapshots & Air Draw)", "Movies/JIM VR • Pictures/JIM VR"), style = MaterialTheme.typography.bodySmall, color = MistGrey)
                    }
                }
                if (recordings.isEmpty()) {
                    item {
                        VrGlassCard(borderColor = GlassBorder) {
                            Text(UiCopy.t(lang, "No saved VR recordings or downloads found yet.", "কোনো সেভ করা ফাইল পাওয়া যায়নি।"), color = MistGrey)
                        }
                    }
                } else {
                    items(recordings, key = { it.id }) { item ->
                        VrGlassCard(borderColor = GlassBorder) {
                            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(item.displayName, style = MaterialTheme.typography.titleSmall, color = IceWhite, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    val mb = item.sizeBytes / (1024f * 1024f)
                                    Text("${item.width}×${item.height} • %.1f MB".format(mb), fontFamily = SpatialMonoFamily, style = MaterialTheme.typography.labelSmall, color = MistGrey)
                                }
                                IconButton(onClick = { onPlayMedia(Uri.parse(item.uriString)) }) { Icon(Icons.Filled.PlayArrow, contentDescription = "Open", tint = EmeraldLive) }
                                IconButton(onClick = {
                                    val share = Intent(Intent.ACTION_SEND).apply {
                                        type = item.mimeType
                                        putExtra(Intent.EXTRA_STREAM, Uri.parse(item.uriString))
                                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                    }
                                    runCatching { context.startActivity(Intent.createChooser(share, "Share")) }
                                }) { Icon(Icons.Filled.Share, contentDescription = "Share", tint = AirCyan) }
                                IconButton(onClick = { onDeleteMedia(item.uriString) }) { Icon(Icons.Filled.Delete, contentDescription = "Delete", tint = CoralAlert) }
                            }
                        }
                    }
                }
            }
        }
    }
}
