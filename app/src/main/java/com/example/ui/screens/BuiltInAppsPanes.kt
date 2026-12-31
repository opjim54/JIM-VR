package com.example.ui.screens

import android.annotation.SuppressLint
import android.net.Uri
import android.webkit.WebChromeClient
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Keyboard
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import coil.compose.AsyncImage
import com.example.core.LocalStrings
import com.example.core.TranslationHistoryEntity
import com.example.core.VrNoteEntity
import com.example.engine.OnubadTranslator
import com.example.ui.components.VrGlassCard
import com.example.ui.components.VrKeyboardSheet
import com.example.ui.components.VrTopBar
import com.example.ui.theme.AirCyan
import com.example.ui.theme.AuroraViolet
import com.example.ui.theme.CoralAlert
import com.example.ui.theme.EmeraldLive
import com.example.ui.theme.GlassBorder
import com.example.ui.theme.GlassSurface
import com.example.ui.theme.GlassSurfaceHigh
import com.example.ui.theme.IceWhite
import com.example.ui.theme.MistGrey
import com.example.ui.theme.SkyGlow
import com.example.ui.theme.SpatialMonoFamily
import com.example.ui.theme.SunriseGold
import com.example.ui.theme.VoidBlack

// Reusable full-screen wrapper for any built-in VR app pane
@Composable
fun StandaloneToolScreen(
    title: String,
    measuredFps: Int,
    onBack: () -> Unit,
    onToggleLanguage: () -> Unit,
    content: @Composable () -> Unit,
) {
    BackHandler(onBack = onBack)
    Column(
        modifier = Modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.safeDrawing),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        VrTopBar(
            title = title,
            measuredFps = measuredFps,
            onBack = onBack,
            onToggleLanguage = onToggleLanguage,
        )
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .widthIn(max = 760.dp),
        ) {
            content()
        }
    }
}

@Composable
fun OnubadPane(
    history: List<TranslationHistoryEntity>,
    defaultBanglaKb: Boolean,
    hasCameraPermission: Boolean = false,
    onCameraGranted: (Boolean) -> Unit = {},
    onTranslate: (String, Boolean) -> String,
    onClearHistory: () -> Unit,
    compact: Boolean = false,
) {
    val s = LocalStrings.current
    val clipboard = LocalClipboardManager.current
    var enToBn by remember { mutableStateOf(true) }
    var input by remember { mutableStateOf("") }
    var result by remember { mutableStateOf("") }
    var showKeyboard by remember { mutableStateOf(false) }

    Column(modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(horizontal = if (compact) 10.dp else 16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = if (enToBn) s.onubadEnToBn else s.onubadBnToEn,
                        style = MaterialTheme.typography.titleMedium,
                        color = EmeraldLive,
                        fontWeight = FontWeight.Bold,
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        IconButton(onClick = { showKeyboard = !showKeyboard }) {
                            Icon(Icons.Filled.Keyboard, contentDescription = s.keyboardToggle, tint = AirCyan)
                        }
                        IconButton(onClick = {
                            enToBn = !enToBn
                            val oldRes = result
                            result = input
                            input = oldRes
                        }) {
                            Icon(Icons.Filled.SwapHoriz, contentDescription = s.onubadSwap, tint = EmeraldLive)
                        }
                    }
                }
            }
            if (!compact) {
                item {
                    OnubadOcrSection(
                        hasCameraPermission = hasCameraPermission,
                        onCameraGranted = onCameraGranted,
                        onTextCaptured = { src, _ ->
                            enToBn = true
                            input = src
                            result = onTranslate(src, true)
                        },
                    )
                }
            }
            item {
                OutlinedTextField(
                    value = input,
                    onValueChange = { input = it },
                    placeholder = { Text(s.onubadInputHint, color = MistGrey) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("onubad_input"),
                    colors = vrTextFieldColors(),
                    shape = RoundedCornerShape(16.dp),
                    maxLines = 3,
                )
            }
            item {
                Button(
                    onClick = { result = onTranslate(input, enToBn) },
                    colors = ButtonDefaults.buttonColors(containerColor = EmeraldLive, contentColor = VoidBlack),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("onubad_translate_btn"),
                ) {
                    Icon(Icons.Filled.Translate, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(s.onubadTranslate, fontWeight = FontWeight.Bold)
                }
            }
            if (result.isNotBlank()) {
                item {
                    VrGlassCard(borderColor = EmeraldLive.copy(alpha = 0.6f)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(s.onubadResultLabel, style = MaterialTheme.typography.labelSmall, color = EmeraldLive)
                            IconButton(onClick = { clipboard.setText(AnnotatedString(result)) }) {
                                Icon(Icons.Filled.ContentCopy, contentDescription = s.onubadCopied, tint = IceWhite, modifier = Modifier.size(18.dp))
                            }
                        }
                        Text(result, style = MaterialTheme.typography.headlineMedium, color = IceWhite)
                    }
                }
            }
            if (!compact) {
                item {
                    Text(s.onubadQuickPhrases, style = MaterialTheme.typography.titleMedium, color = IceWhite)
                    Spacer(Modifier.height(6.dp))
                    val phrases = if (enToBn) OnubadTranslator.quickEnPhrases else OnubadTranslator.quickBnPhrases
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        phrases.forEach { p ->
                            Surface(
                                shape = CircleShape,
                                color = GlassSurfaceHigh,
                                border = BorderStroke(1.dp, EmeraldLive.copy(alpha = 0.4f)),
                                modifier = Modifier
                                    .height(48.dp)
                                    .clip(CircleShape)
                                    .clickable {
                                        input = p
                                        result = onTranslate(p, enToBn)
                                    },
                            ) {
                                Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 14.dp)) {
                                    Text(p, style = MaterialTheme.typography.labelLarge, color = IceWhite)
                                }
                            }
                        }
                    }
                }
            }
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(s.onubadHistory, style = MaterialTheme.typography.titleMedium, color = IceWhite)
                    if (history.isNotEmpty()) {
                        OutlinedButton(
                            onClick = onClearHistory,
                            border = BorderStroke(1.dp, CoralAlert.copy(alpha = 0.5f)),
                            modifier = Modifier.height(48.dp),
                        ) {
                            Text(s.onubadClear, color = CoralAlert)
                        }
                    }
                }
            }
            if (history.isEmpty()) {
                item {
                    Text(s.onubadNoHistory, style = MaterialTheme.typography.bodyMedium, color = MistGrey)
                }
            } else {
                items(history, key = { it.id }) { item ->
                    VrGlassCard(borderColor = GlassBorder) {
                        Text(item.sourceText, style = MaterialTheme.typography.bodyMedium, color = MistGrey)
                        Text(item.translatedText, style = MaterialTheme.typography.titleMedium, color = IceWhite)
                    }
                }
            }
            item { Spacer(Modifier.height(16.dp)) }
        }
        if (showKeyboard) {
            VrKeyboardSheet(
                startBangla = defaultBanglaKb || !enToBn,
                onInsert = { input += it },
                onBackspace = { if (input.isNotEmpty()) input = input.dropLast(1) },
                onDone = {
                    showKeyboard = false
                    result = onTranslate(input, enToBn)
                },
            )
        }
    }
}

@Composable
fun NotesPane(
    notes: List<VrNoteEntity>,
    defaultBanglaKb: Boolean,
    onAddNote: (String, String) -> Unit,
    onDeleteNote: (Long) -> Unit,
    compact: Boolean = false,
) {
    val s = LocalStrings.current
    var title by remember { mutableStateOf("") }
    var body by remember { mutableStateOf("") }
    var showKeyboard by remember { mutableStateOf(false) }

    Column(modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(horizontal = if (compact) 10.dp else 16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            item {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    placeholder = { Text(s.notesNewTitleHint, color = MistGrey) },
                    singleLine = true,
                    colors = vrTextFieldColors(),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            item {
                OutlinedTextField(
                    value = body,
                    onValueChange = { body = it },
                    placeholder = { Text(s.notesBodyHint, color = MistGrey) },
                    colors = vrTextFieldColors(),
                    shape = RoundedCornerShape(14.dp),
                    maxLines = if (compact) 2 else 4,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Button(
                        onClick = {
                            if (title.isNotBlank() || body.isNotBlank()) {
                                onAddNote(title, body)
                                title = ""
                                body = ""
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = AirCyan, contentColor = VoidBlack),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("save_note_btn"),
                    ) {
                        Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(s.notesAdd, fontWeight = FontWeight.Bold)
                    }
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = if (showKeyboard) AirCyan.copy(alpha = 0.2f) else GlassSurfaceHigh,
                        border = BorderStroke(1.dp, AirCyan.copy(alpha = 0.5f)),
                    ) {
                        IconButton(onClick = { showKeyboard = !showKeyboard }) {
                            Icon(Icons.Filled.Keyboard, contentDescription = s.keyboardToggle, tint = AirCyan)
                        }
                    }
                }
            }
            if (!compact) {
                item {
                    Text(
                        "${notes.size} ${s.notesSavedCount}",
                        style = MaterialTheme.typography.labelMedium,
                        color = MistGrey,
                    )
                }
            }
            if (notes.isEmpty()) {
                item {
                    Text(s.notesEmpty, style = MaterialTheme.typography.bodyMedium, color = MistGrey)
                }
            } else {
                items(notes, key = { it.id }) { note ->
                    VrGlassCard(borderColor = AirCyan.copy(alpha = 0.35f)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                note.title,
                                style = MaterialTheme.typography.titleMedium,
                                color = IceWhite,
                                modifier = Modifier.weight(1f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            IconButton(onClick = { onDeleteNote(note.id) }) {
                                Icon(Icons.Filled.Delete, contentDescription = s.delete, tint = CoralAlert, modifier = Modifier.size(18.dp))
                            }
                        }
                        if (note.body.isNotBlank()) {
                            Text(note.body, style = MaterialTheme.typography.bodyMedium, color = MistGrey)
                        }
                    }
                }
            }
            item { Spacer(Modifier.height(14.dp)) }
        }
        if (showKeyboard) {
            VrKeyboardSheet(
                startBangla = defaultBanglaKb,
                onInsert = { body += it },
                onBackspace = { if (body.isNotEmpty()) body = body.dropLast(1) },
                onDone = { showKeyboard = false },
            )
        }
    }
}

@Composable
fun CalculatorPane(compact: Boolean = false) {
    val s = LocalStrings.current
    var display by remember { mutableStateOf("0") }
    var previous by remember { mutableStateOf<Double?>(null) }
    var op by remember { mutableStateOf<String?>(null) }
    var resetNext by remember { mutableStateOf(false) }
    var history by remember { mutableStateOf(s.calcHistoryEmpty) }

    fun pressDigit(d: String) {
        display = if (resetNext || display == "0") {
            resetNext = false
            if (d == ".") "0." else d
        } else if (d == "." && display.contains(".")) {
            display
        } else {
            display + d
        }
    }

    fun compute(a: Double, b: Double, operator: String): Double = when (operator) {
        "+" -> a + b
        "−" -> a - b
        "×" -> a * b
        "÷" -> if (b == 0.0) Double.NaN else a / b
        else -> b
    }

    fun formatNum(v: Double): String {
        if (v.isNaN() || v.isInfinite()) return "Error"
        return if (v % 1.0 == 0.0 && kotlin.math.abs(v) < 1e12) v.toLong().toString() else "%.4f".format(v).trimEnd('0').trimEnd('.')
    }

    fun pressOp(nextOp: String) {
        val current = display.toDoubleOrNull() ?: return
        previous = if (previous != null && op != null && !resetNext) {
            val res = compute(previous!!, current, op!!)
            display = formatNum(res)
            res
        } else {
            current
        }
        op = nextOp
        history = "${formatNum(previous!!)} $nextOp"
        resetNext = true
    }

    fun pressEquals() {
        val p = previous ?: return
        val o = op ?: return
        val current = display.toDoubleOrNull() ?: return
        val res = compute(p, current, o)
        history = "${formatNum(p)} $o ${formatNum(current)} ="
        display = formatNum(res)
        previous = null
        op = null
        resetNext = true
    }

    val keys = listOf(
        listOf("C", "±", "%", "÷"),
        listOf("7", "8", "9", "×"),
        listOf("4", "5", "6", "−"),
        listOf("1", "2", "3", "+"),
        listOf("0", ".", "="),
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(if (compact) 10.dp else 16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        VrGlassCard(borderColor = AuroraViolet.copy(alpha = 0.55f), modifier = Modifier.fillMaxWidth()) {
            Text(
                text = history,
                fontFamily = SpatialMonoFamily,
                style = MaterialTheme.typography.labelMedium,
                color = MistGrey,
                textAlign = TextAlign.End,
                modifier = Modifier.fillMaxWidth(),
            )
            Text(
                text = display,
                fontFamily = SpatialMonoFamily,
                fontSize = if (compact) 28.sp else 40.sp,
                fontWeight = FontWeight.Bold,
                color = IceWhite,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.End,
                modifier = Modifier.fillMaxWidth(),
            )
        }
        keys.forEach { row ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                row.forEach { key ->
                    val isOp = key in listOf("÷", "×", "−", "+", "=")
                    val bg = when (key) {
                        "=" -> AirCyan
                        "C" -> CoralAlert.copy(alpha = 0.28f)
                        in listOf("÷", "×", "−", "+") -> AuroraViolet.copy(alpha = 0.34f)
                        else -> GlassSurfaceHigh.copy(alpha = 0.92f)
                    }
                    val fg = when (key) {
                        "=" -> VoidBlack
                        "C" -> CoralAlert
                        else -> IceWhite
                    }
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = bg,
                        border = BorderStroke(1.dp, if (isOp) AirCyan.copy(alpha = 0.45f) else GlassBorder),
                        modifier = Modifier
                            .weight(if (key == "0") 2f else 1f)
                            .fillMaxSize()
                            .clip(RoundedCornerShape(16.dp))
                            .clickable {
                                when (key) {
                                    "C" -> {
                                        display = "0"
                                        previous = null
                                        op = null
                                        history = s.calcHistoryEmpty
                                    }
                                    "±" -> display = display.toDoubleOrNull()?.let { formatNum(-it) } ?: "0"
                                    "%" -> display = display.toDoubleOrNull()?.let { formatNum(it / 100.0) } ?: "0"
                                    "÷", "×", "−", "+" -> pressOp(key)
                                    "=" -> pressEquals()
                                    else -> pressDigit(key)
                                }
                            },
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = key,
                                fontFamily = SpatialMonoFamily,
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
                                color = fg,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun PhotosPane(
    photoUris: List<Uri>,
    onAddPhotos: (List<Uri>) -> Unit,
    compact: Boolean = false,
) {
    val s = LocalStrings.current
    val picker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(12),
    ) { uris -> if (uris.isNotEmpty()) onAddPhotos(uris) }

    var activeIndex by remember { mutableStateOf(0) }
    var zoom by remember { mutableFloatStateOf(1f) }
    var offsetX by remember { mutableFloatStateOf(0f) }
    var offsetY by remember { mutableFloatStateOf(0f) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(if (compact) 10.dp else 16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Button(
                onClick = {
                    picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                },
                colors = ButtonDefaults.buttonColors(containerColor = SunriseGold, contentColor = VoidBlack),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .height(48.dp)
                    .testTag("pick_photos_btn"),
            ) {
                Icon(Icons.Filled.PhotoLibrary, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text(s.photosPick, fontWeight = FontWeight.Bold)
            }
            if (photoUris.isNotEmpty()) {
                OutlinedButton(
                    onClick = {
                        zoom = 1f
                        offsetX = 0f
                        offsetY = 0f
                    },
                    border = BorderStroke(1.dp, AirCyan.copy(alpha = 0.5f)),
                    modifier = Modifier.height(48.dp),
                ) {
                    Text(s.photosResetZoom, color = AirCyan)
                }
            }
        }
        if (photoUris.isEmpty()) {
            VrGlassCard(borderColor = SunriseGold.copy(alpha = 0.45f), modifier = Modifier.fillMaxWidth()) {
                Text(s.photosEmpty, style = MaterialTheme.typography.bodyLarge, color = MistGrey)
            }
        } else {
            val safeIdx = activeIndex.coerceIn(0, photoUris.lastIndex)
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(20.dp))
                    .background(VoidBlack)
                    .pointerInput(Unit) {
                        detectTransformGestures { _, pan, z, _ ->
                            zoom = (zoom * z).coerceIn(1f, 3.5f)
                            offsetX = (offsetX + pan.x).coerceIn(-300f, 300f)
                            offsetY = (offsetY + pan.y).coerceIn(-300f, 300f)
                        }
                    },
                contentAlignment = Alignment.Center,
            ) {
                AsyncImage(
                    model = photoUris[safeIdx],
                    contentDescription = s.photosTitle,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            scaleX = zoom
                            scaleY = zoom
                            translationX = offsetX
                            translationY = offsetY
                        },
                )
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                photoUris.forEachIndexed { idx, uri ->
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(
                            width = if (idx == safeIdx) 2.dp else 1.dp,
                            color = if (idx == safeIdx) SunriseGold else GlassBorder,
                        ),
                        modifier = Modifier
                            .size(58.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .clickable {
                                activeIndex = idx
                                zoom = 1f
                                offsetX = 0f
                                offsetY = 0f
                            },
                    ) {
                        AsyncImage(
                            model = uri,
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize(),
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun TeleprompterPane(compact: Boolean = false) {
    val s = LocalStrings.current
    var script by remember(s.prompterDefaultScript) { mutableStateOf(s.prompterDefaultScript) }
    var isRunning by remember { mutableStateOf(false) }
    var isEditing by remember { mutableStateOf(false) }
    var speed by remember { mutableFloatStateOf(1.2f) }
    var fontSize by remember { mutableFloatStateOf(if (compact) 18f else 24f) }
    var mirror by remember { mutableStateOf(false) }
    val scrollState = rememberScrollState()

    LaunchedEffect(isRunning, speed) {
        if (!isRunning) return@LaunchedEffect
        var lastNanos = 0L
        while (isRunning) {
            withFrameNanos { now ->
                if (lastNanos == 0L) {
                    lastNanos = now
                    return@withFrameNanos
                }
                val dt = ((now - lastNanos) / 1_000_000_000f).coerceIn(0f, 0.05f)
                lastNanos = now
                val target = (scrollState.value + (speed * 70f * dt).toInt()).coerceAtMost(scrollState.maxValue)
                scrollState.dispatchRawDelta((target - scrollState.value).toFloat())
                if (scrollState.value >= scrollState.maxValue && scrollState.maxValue > 0) {
                    isRunning = false
                }
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(if (compact) 10.dp else 16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Button(
                onClick = {
                    isEditing = false
                    isRunning = !isRunning
                },
                colors = ButtonDefaults.buttonColors(containerColor = EmeraldLive, contentColor = VoidBlack),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .testTag("prompter_play_btn"),
            ) {
                Icon(if (isRunning) Icons.Filled.Pause else Icons.Filled.PlayArrow, contentDescription = null)
                Spacer(Modifier.width(4.dp))
                Text(if (isRunning) s.pause else s.prompterPreview, fontWeight = FontWeight.Bold)
            }
            OutlinedButton(
                onClick = {
                    isRunning = false
                    isEditing = !isEditing
                },
                border = BorderStroke(1.dp, AirCyan.copy(alpha = 0.55f)),
                modifier = Modifier.height(48.dp),
            ) {
                Text(if (isEditing) s.done else s.prompterEdit, color = AirCyan)
            }
        }

        if (isEditing) {
            OutlinedTextField(
                value = script,
                onValueChange = { script = it },
                colors = vrTextFieldColors(),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
            )
        } else {
            VrGlassCard(
                borderColor = EmeraldLive.copy(alpha = 0.45f),
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(scrollState)
                        .graphicsLayer { scaleX = if (mirror) -1f else 1f },
                ) {
                    Text(
                        text = script,
                        fontSize = fontSize.sp,
                        lineHeight = (fontSize * 1.48f).sp,
                        color = IceWhite,
                        fontWeight = FontWeight.Medium,
                    )
                    Spacer(Modifier.height(120.dp))
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(s.prompterSpeed, style = MaterialTheme.typography.labelSmall, color = MistGrey)
            Slider(
                value = speed,
                onValueChange = { speed = it },
                valueRange = 0.4f..3.5f,
                modifier = Modifier.weight(1f),
                colors = SliderDefaults.colors(thumbColor = EmeraldLive, activeTrackColor = EmeraldLive),
            )
            Text(s.prompterMirror, style = MaterialTheme.typography.labelSmall, color = MistGrey)
            Switch(
                checked = mirror,
                onCheckedChange = { mirror = it },
                colors = SwitchDefaults.colors(checkedThumbColor = VoidBlack, checkedTrackColor = AirCyan),
            )
        }
    }
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun BrowserPane(
    initialUrl: String,
    isYoutubeHub: Boolean = false,
    compact: Boolean = false,
) {
    val s = LocalStrings.current
    var urlInput by remember { mutableStateOf(initialUrl) }
    var activeUrl by remember { mutableStateOf(initialUrl) }
    var webViewRef by remember { mutableStateOf<WebView?>(null) }

    val bookmarks = if (isYoutubeHub) {
        listOf("YouTube" to "https://m.youtube.com", "Music" to "https://music.youtube.com", "Shorts" to "https://m.youtube.com/shorts")
    } else {
        listOf(
            "Wikipedia" to "https://www.wikipedia.org",
            "Google" to "https://www.google.com",
            "YouTube" to "https://m.youtube.com",
            "Prothom Alo" to "https://www.prothomalo.com",
        )
    }

    fun normalizeUrl(raw: String): String {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return initialUrl
        return when {
            trimmed.startsWith("https://") -> trimmed
            trimmed.startsWith("http://") -> trimmed.replaceFirst("http://", "https://")
            trimmed.contains(".") && !trimmed.contains(" ") -> "https://$trimmed"
            else -> "https://www.google.com/search?q=${Uri.encode(trimmed)}"
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = if (compact) 8.dp else 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            IconButton(onClick = { webViewRef?.goBack() }) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = s.back, tint = IceWhite, modifier = Modifier.size(18.dp))
            }
            OutlinedTextField(
                value = urlInput,
                onValueChange = { urlInput = it },
                placeholder = { Text(s.browserUrlHint, color = MistGrey, maxLines = 1) },
                singleLine = true,
                colors = vrTextFieldColors(),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.weight(1f),
            )
            IconButton(onClick = {
                val target = normalizeUrl(urlInput)
                urlInput = target
                activeUrl = target
                webViewRef?.loadUrl(target)
            }) {
                Icon(Icons.Filled.Refresh, contentDescription = s.browserGo, tint = AirCyan, modifier = Modifier.size(20.dp))
            }
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = if (compact) 8.dp else 12.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            bookmarks.forEach { (label, url) ->
                Surface(
                    shape = CircleShape,
                    color = GlassSurfaceHigh,
                    border = BorderStroke(1.dp, if (isYoutubeHub) CoralAlert.copy(alpha = 0.5f) else SkyGlow.copy(alpha = 0.45f)),
                    modifier = Modifier
                        .height(48.dp)
                        .clip(CircleShape)
                        .clickable {
                            urlInput = url
                            activeUrl = url
                            webViewRef?.loadUrl(url)
                        },
                ) {
                    Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 12.dp)) {
                        Text(label, style = MaterialTheme.typography.labelSmall, color = IceWhite)
                    }
                }
            }
        }
        com.example.ui.components.SafeWebView(
            url = activeUrl,
            mediaAutoplay = false,
            onWebViewReady = { webViewRef = it },
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(top = 4.dp),
        )
    }
}

@Composable
private fun vrTextFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedBorderColor = AirCyan,
    unfocusedBorderColor = GlassBorder,
    focusedTextColor = IceWhite,
    unfocusedTextColor = IceWhite,
    cursorColor = AirCyan,
    focusedContainerColor = GlassSurface.copy(alpha = 0.72f),
    unfocusedContainerColor = GlassSurface.copy(alpha = 0.55f),
)
