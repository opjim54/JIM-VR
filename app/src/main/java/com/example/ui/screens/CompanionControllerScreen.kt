package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.core.LocalLanguage
import com.example.core.UiCopy
import com.example.engine.CompanionControllerEngine
import com.example.ui.components.VrGlassCard
import com.example.ui.components.VrTopBar
import com.example.ui.theme.AirCyan
import com.example.ui.theme.CoralAlert
import com.example.ui.theme.EmeraldLive
import com.example.ui.theme.GlassBorder
import com.example.ui.theme.GlassSurface
import com.example.ui.theme.IceWhite
import com.example.ui.theme.MistGrey
import com.example.ui.theme.SpatialMonoFamily
import com.example.ui.theme.SunriseGold
import com.example.ui.theme.VoidBlack

/**
 * Use a second Android phone on the same Wi-Fi LAN as a low-latency touchpad,
 * VR game button remote, or motion sword controller (UDP port 47821).
 */
@Composable
fun CompanionControllerScreen(
    engine: CompanionControllerEngine,
    isListening: Boolean,
    statusText: String,
    measuredFps: Int,
    onBack: () -> Unit,
    onToggleLanguage: () -> Unit,
    onToggleHost: () -> Unit,
) {
    BackHandler(onBack = onBack)
    val lang = LocalLanguage.current
    val myIp = remember { engine.getLocalIpAddress() }
    var targetIp by remember { mutableStateOf("") }

    Box(modifier = Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing), contentAlignment = Alignment.TopCenter) {
        Column(modifier = Modifier.fillMaxSize().widthIn(max = 760.dp)) {
            VrTopBar(
                title = UiCopy.t(lang, "2nd Phone Controller", "২য় ফোন কন্ট্রোলার"),
                measuredFps = measuredFps,
                onBack = onBack,
                onToggleLanguage = onToggleLanguage,
            )
            LazyColumn(
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 98.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                // Mode 1: Host Headset Phone
                item {
                    VrGlassCard(borderColor = if (isListening) EmeraldLive else AirCyan.copy(alpha = 0.55f)) {
                        Text(UiCopy.t(lang, "Headset Receiver Mode", "হেডসেট রিসিভার মোড"), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = IceWhite)
                        Spacer(Modifier.height(4.dp))
                        Text(
                            UiCopy.t(lang, "Run this on the phone inside your VR Box. Enter this IP on your 2nd phone.", "VR বক্সের ফোনে এটি চালু করুন এবং নিচের IP দ্বিতীয় ফোনে দিন।"),
                            style = MaterialTheme.typography.bodySmall,
                            color = MistGrey,
                        )
                        Spacer(Modifier.height(8.dp))
                        Text("IP: $myIp:${CompanionControllerEngine.PORT}", fontFamily = SpatialMonoFamily, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = EmeraldLive)
                        Text(statusText, style = MaterialTheme.typography.labelSmall, color = MistGrey)
                        Spacer(Modifier.height(10.dp))
                        Button(
                            onClick = onToggleHost,
                            colors = ButtonDefaults.buttonColors(containerColor = if (isListening) CoralAlert else EmeraldLive, contentColor = VoidBlack),
                            modifier = Modifier.fillMaxWidth().height(48.dp),
                        ) {
                            Text(if (isListening) UiCopy.t(lang, "Stop Receiver", "বন্ধ করুন") else UiCopy.t(lang, "Start Listening", "রিসিভার চালু করুন"), fontWeight = FontWeight.Bold)
                        }
                    }
                }

                // Mode 2: Handheld Remote / Touchpad Sender
                item {
                    VrGlassCard(borderColor = SunriseGold.copy(alpha = 0.55f)) {
                        Text(UiCopy.t(lang, "Handheld Remote Mode", "রিমোট / টাচপ্যাড মোড"), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = IceWhite)
                        Spacer(Modifier.height(6.dp))
                        OutlinedTextField(
                            value = targetIp,
                            onValueChange = { targetIp = it },
                            placeholder = { Text("192.168.0.x", color = MistGrey) },
                            singleLine = true,
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = SunriseGold, unfocusedBorderColor = GlassBorder,
                                focusedTextColor = IceWhite, unfocusedTextColor = IceWhite,
                                focusedContainerColor = GlassSurface.copy(alpha = 0.7f),
                                unfocusedContainerColor = GlassSurface.copy(alpha = 0.45f),
                            ),
                            modifier = Modifier.fillMaxWidth(),
                        )
                        Spacer(Modifier.height(10.dp))
                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = VoidBlack.copy(alpha = 0.85f),
                            border = BorderStroke(1.dp, AirCyan.copy(alpha = 0.5f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(160.dp)
                                .clip(RoundedCornerShape(18.dp))
                                .pointerInput(targetIp) {
                                    detectTapGestures {
                                        engine.sendPacket(targetIp, "BTN:SELECT")
                                    }
                                }
                                .pointerInput(targetIp) {
                                    detectDragGestures(
                                        onDragStart = { engine.sendPacket(targetIp, "PINCH:1") },
                                        onDragEnd = { engine.sendPacket(targetIp, "PINCH:0") },
                                    ) { change, drag ->
                                        change.consume()
                                        val dx = drag.x / size.width.toFloat()
                                        val dy = drag.y / size.height.toFloat()
                                        engine.sendPacket(targetIp, "MOVE:$dx,$dy")
                                    }
                                },
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(UiCopy.t(lang, "Touchpad • Drag to move, Tap to click", "টাচপ্যাড • ড্র্যাগ করুন বা ট্যাপ করুন"), color = MistGrey)
                            }
                        }
                        Spacer(Modifier.height(10.dp))
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(onClick = { engine.sendPacket(targetIp, "BTN:BACK") }, modifier = Modifier.weight(1f).height(46.dp)) {
                                Text("Back", color = IceWhite)
                            }
                            OutlinedButton(onClick = { engine.sendPacket(targetIp, "BTN:MENU") }, modifier = Modifier.weight(1f).height(46.dp)) {
                                Text("Menu", color = AirCyan)
                            }
                            OutlinedButton(onClick = { engine.sendPacket(targetIp, "BTN:RECENTER") }, modifier = Modifier.weight(1f).height(46.dp)) {
                                Text("Center", color = EmeraldLive)
                            }
                        }
                    }
                }
            }
        }
    }
}
