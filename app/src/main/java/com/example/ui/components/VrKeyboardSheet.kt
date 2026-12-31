package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Backspace
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.core.LocalStrings
import com.example.ui.theme.AirCyan
import com.example.ui.theme.GlassBorder
import com.example.ui.theme.GlassSurface
import com.example.ui.theme.GlassSurfaceHigh
import com.example.ui.theme.IceWhite
import com.example.ui.theme.VoidBlack

private val banglaRows = listOf(
    listOf("অ", "আ", "ই", "ঈ", "উ", "ঊ", "এ", "ঐ", "ও", "ঔ"),
    listOf("ক", "খ", "গ", "ঘ", "চ", "ছ", "জ", "ঝ", "ট", "ঠ"),
    listOf("ত", "থ", "দ", "ধ", "ন", "প", "ফ", "ব", "ভ", "ম"),
    listOf("য", "র", "ল", "শ", "স", "হ", "া", "ি", "ু", "ে"),
)

private val englishRows = listOf(
    listOf("Q", "W", "E", "R", "T", "Y", "U", "I", "O", "P"),
    listOf("A", "S", "D", "F", "G", "H", "J", "K", "L"),
    listOf("Z", "X", "C", "V", "B", "N", "M", ".", "?"),
)

@Composable
fun VrKeyboardSheet(
    startBangla: Boolean,
    onInsert: (String) -> Unit,
    onBackspace: () -> Unit,
    onDone: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val s = LocalStrings.current
    var isBangla by remember(startBangla) { mutableStateOf(startBangla) }
    val rows = if (isBangla) banglaRows else englishRows

    Surface(
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
        color = VoidBlack.copy(alpha = 0.94f),
        border = BorderStroke(1.dp, AirCyan.copy(alpha = 0.4f)),
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            rows.forEach { row ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterHorizontally),
                ) {
                    row.forEach { key ->
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(GlassSurfaceHigh.copy(alpha = 0.92f))
                                .clickable { onInsert(if (isBangla) key else key.lowercase()) },
                        ) {
                            Text(
                                text = key,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = IceWhite,
                            )
                        }
                    }
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = AirCyan.copy(alpha = 0.22f),
                    border = BorderStroke(1.dp, AirCyan.copy(alpha = 0.6f)),
                    modifier = Modifier
                        .height(48.dp)
                        .weight(1.3f)
                        .testTag("kb_lang_switch")
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { isBangla = !isBangla },
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            text = if (isBangla) "EN" else "বাং",
                            style = MaterialTheme.typography.labelLarge,
                            color = AirCyan,
                        )
                    }
                }
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = GlassSurface,
                    border = BorderStroke(1.dp, GlassBorder),
                    modifier = Modifier
                        .height(48.dp)
                        .weight(3.2f)
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { onInsert(" ") },
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(s.kbSpace, style = MaterialTheme.typography.labelLarge, color = IceWhite)
                    }
                }
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = GlassSurfaceHigh,
                    border = BorderStroke(1.dp, GlassBorder),
                    modifier = Modifier
                        .height(48.dp)
                        .weight(1.2f)
                        .clip(RoundedCornerShape(12.dp))
                        .clickable(onClick = onBackspace),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.Backspace,
                            contentDescription = "Backspace",
                            tint = IceWhite,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = AirCyan,
                    modifier = Modifier
                        .height(48.dp)
                        .weight(1.5f)
                        .testTag("kb_done_button")
                        .clip(RoundedCornerShape(12.dp))
                        .clickable(onClick = onDone),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            text = s.kbDone,
                            style = MaterialTheme.typography.labelLarge,
                            color = VoidBlack,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
            }
            Spacer(Modifier.height(4.dp))
        }
    }
}
