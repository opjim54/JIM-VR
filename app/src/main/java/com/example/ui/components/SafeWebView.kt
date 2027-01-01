package com.example.ui.components

import android.annotation.SuppressLint
import android.os.Build
import android.view.View
import android.webkit.RenderProcessGoneDetail
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.core.LocalLanguage
import com.example.core.AppLanguage
import com.example.ui.theme.AirCyan
import com.example.ui.theme.CoralAlert
import com.example.ui.theme.GlassBorder
import com.example.ui.theme.IceWhite
import com.example.ui.theme.MistGrey
import com.example.ui.theme.VoidBlack

/**
 * True inside the mirrored right eye of SBS VR mode so heavy native platform views
 * (WebView, CameraX PreviewView, VideoView) never double-instantiate and crash the renderer.
 */
val LocalIsSecondaryVrEye = staticCompositionLocalOf { false }

private fun isSoftwareGpuLikely(): Boolean {
    val fingerprint = Build.FINGERPRINT.lowercase()
    val model = Build.MODEL.lowercase()
    val hardware = Build.HARDWARE.lowercase()
    val product = Build.PRODUCT.lowercase()
    return fingerprint.contains("generic") ||
        fingerprint.contains("emulator") ||
        model.contains("sdk_gphone") ||
        model.contains("emulator") ||
        model.contains("android sdk built for") ||
        hardware.contains("ranchu") ||
        hardware.contains("goldfish") ||
        product.contains("sdk_gphone") ||
        product.contains("vbox")
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun SafeWebView(
    url: String,
    mediaAutoplay: Boolean = false,
    onWebViewReady: (WebView?) -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val isSecondaryEye = LocalIsSecondaryVrEye.current
    val lang = LocalLanguage.current
    var crashed by remember { mutableStateOf(false) }
    var forceSoftwareLayer by remember { mutableStateOf(isSoftwareGpuLikely()) }
    var reloadNonce by remember { mutableIntStateOf(0) }
    var activeWebView by remember { mutableStateOf<WebView?>(null) }

    DisposableEffect(reloadNonce, isSecondaryEye) {
        onDispose {
            activeWebView?.let { wv ->
                runCatching {
                    wv.stopLoading()
                    wv.loadUrl("about:blank")
                    wv.clearHistory()
                    wv.removeAllViews()
                    wv.destroy()
                }
            }
            activeWebView = null
            onWebViewReady(null)
        }
    }

    if (isSecondaryEye) {
        Box(
            modifier = modifier
                .fillMaxSize()
                .background(VoidBlack),
            contentAlignment = Alignment.Center,
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(
                    imageVector = Icons.Filled.Public,
                    contentDescription = null,
                    tint = AirCyan.copy(alpha = 0.65f),
                    modifier = Modifier.size(34.dp),
                )
                Text(
                    text = if (lang == AppLanguage.BN) "SBS প্রাইমারি ভিউতে চালু" else "Active on primary VR lens",
                    style = MaterialTheme.typography.labelLarge,
                    color = MistGrey,
                    textAlign = TextAlign.Center,
                )
            }
        }
        return
    }

    if (crashed) {
        Surface(
            shape = RoundedCornerShape(18.dp),
            color = VoidBlack.copy(alpha = 0.92f),
            border = BorderStroke(1.dp, CoralAlert.copy(alpha = 0.55f)),
            modifier = modifier.fillMaxSize(),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                Icon(
                    imageVector = Icons.Filled.WarningAmber,
                    contentDescription = null,
                    tint = CoralAlert,
                    modifier = Modifier.size(36.dp),
                )
                Spacer(Modifier.height(10.dp))
                Text(
                    text = if (lang == AppLanguage.BN) {
                        "ওয়েব রেন্ডারার রিস্টার্ট হয়েছে"
                    } else {
                        "Web renderer recovered safely"
                    },
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = IceWhite,
                    textAlign = TextAlign.Center,
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = if (lang == AppLanguage.BN) {
                        "স্থিতিশীলতার জন্য সফটওয়্যার রেন্ডারিং চালু করা হয়েছে।"
                    } else {
                        "Switched to safe software rendering to prevent crashes."
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MistGrey,
                    textAlign = TextAlign.Center,
                )
                Spacer(Modifier.height(14.dp))
                Button(
                    onClick = {
                        forceSoftwareLayer = true
                        crashed = false
                        reloadNonce++
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = AirCyan, contentColor = VoidBlack),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("safe_webview_retry_btn"),
                ) {
                    Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = if (lang == AppLanguage.BN) "আবার লোড করুন" else "Reload Page",
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
        }
        return
    }

    androidx.compose.runtime.key(reloadNonce) {
        AndroidView(
            modifier = modifier
                .fillMaxSize()
                .clip(RoundedCornerShape(16.dp))
                .background(VoidBlack),
            factory = { ctx ->
                WebView(ctx).apply {
                    setLayerType(
                        if (forceSoftwareLayer) View.LAYER_TYPE_SOFTWARE else View.LAYER_TYPE_HARDWARE,
                        null,
                    )
                    getSettings().apply {
                        javaScriptEnabled = true
                        domStorageEnabled = true
                        databaseEnabled = false
                        setSupportZoom(true)
                        builtInZoomControls = true
                        displayZoomControls = false
                        useWideViewPort = true
                        loadWithOverviewMode = true
                        mediaPlaybackRequiresUserGesture = !mediaAutoplay
                    }
                    webViewClient = object : WebViewClient() {
                        override fun onRenderProcessGone(
                            view: WebView?,
                            detail: RenderProcessGoneDetail?,
                        ): Boolean {
                            runCatching {
                                view?.stopLoading()
                                view?.destroy()
                            }
                            activeWebView = null
                            onWebViewReady(null)
                            forceSoftwareLayer = true
                            crashed = true
                            // Returning true prevents Android from killing the whole app process
                            return true
                        }

                        override fun onReceivedError(
                            view: WebView?,
                            request: WebResourceRequest?,
                            error: WebResourceError?,
                        ) {
                            // Ignore benign sub-resource errors cleanly without crashing
                        }
                    }
                    webChromeClient = object : WebChromeClient() {
                        override fun onPermissionRequest(request: android.webkit.PermissionRequest?) {
                            // Grant WebGL / WebXR / media capture safely within WebView bounds when requested
                            runCatching { request?.grant(request.resources) }
                        }
                    }
                    loadUrl(url)
                    activeWebView = this
                    onWebViewReady(this)
                }
            },
            update = { wv ->
                if (wv.url != url && url.isNotBlank()) {
                    val current = wv.url ?: ""
                    if (current.isEmpty() || current == "about:blank") {
                        wv.loadUrl(url)
                    }
                }
            },
        )
    }
}
