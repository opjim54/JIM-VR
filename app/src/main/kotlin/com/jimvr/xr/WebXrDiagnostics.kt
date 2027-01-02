package com.jimvr.xr

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.util.Log
import kotlin.math.max
import kotlin.math.min

/**
 * Adaptive graphics quality tiers mapping to eye FBO resolution, anisotropic filtering,
 * shadow map resolution, and browser redraw cadence.
 */
enum class QualityTier(
    val index: Int,
    val labelEn: String,
    val labelBn: String,
    val eyeCapPx: Int,
    val maxAnisotropy: Float,
    val shadowSize: Int,
    val webDrawIntervalMs: Long,
) {
    LOW(0, "Low", "লো", 768, 1f, 256, 50L),
    MEDIUM(1, "Medium", "মিডিয়াম", 1024, 2f, 512, 33L),
    HIGH(2, "High", "হাই", 1280, 4f, 512, 24L),
    ULTRA(3, "Ultra", "আল্ট্রা", 1600, 8f, 1024, 16L);

    companion object {
        fun fromIndex(idx: Int): QualityTier = entries.getOrElse(idx) { MEDIUM }
    }
}

/**
 * User-selectable performance & thermal profiles.
 */
enum class PerfProfile(
    val index: Int,
    val labelEn: String,
    val labelBn: String,
    val suggestedTier: QualityTier,
    val allowHalfResFx: Boolean,
    val thermalThrottleTempC: Float,
) {
    BATTERY_SAVER(0, "Battery Saver", "ব্যাটারি সেভার", QualityTier.LOW, false, 41f),
    BALANCED(1, "Balanced", "ব্যালান্সড", QualityTier.MEDIUM, true, 43f),
    PERFORMANCE(2, "Performance", "পারফরম্যান্স", QualityTier.HIGH, true, 45f),
    HIGH_QUALITY(3, "High Quality", "হাই কোয়ালিটি", QualityTier.ULTRA, true, 45f);

    companion object {
        fun fromIndex(idx: Int): PerfProfile = entries.getOrElse(idx) { BALANCED }
    }
}

/**
 * Pure math helpers for 360°/180° Monoscopic & Stereoscopic (SBS / TB) UV mapping.
 * Unit-testable on JVM without EGL.
 */
object StereoVideoMath {
    const val STEREO_MONO = 0
    const val STEREO_SBS = 1
    const val STEREO_TB = 2

    const val PROJ_FLAT = 0
    const val PROJ_360 = 1
    const val PROJ_180 = 2

    fun stereoLabel(mode: Int): String = when (mode) {
        STEREO_SBS -> "SBS 3D"
        STEREO_TB -> "TB 3D"
        else -> "Mono"
    }

    fun projLabel(mode: Int): String = when (mode) {
        PROJ_360 -> "360°"
        PROJ_180 -> "180°"
        else -> "Flat"
    }

    /**
     * Maps normalized equirectangular UV `(u, v)` in `[0, 1]` to per-eye source texture UV.
     * - [eyeIndex] 0 = left eye, 1 = right eye.
     * - Returns `Pair(outU, outV)`.
     */
    fun mapEyeUv(u: Float, v: Float, stereoMode: Int, eyeIndex: Int): Pair<Float, Float> {
        val cu = u.coerceIn(0f, 1f)
        val cv = v.coerceIn(0f, 1f)
        val right = eyeIndex == 1
        return when (stereoMode) {
            STEREO_SBS -> (if (right) 0.5f + cu * 0.5f else cu * 0.5f) to cv
            STEREO_TB -> cu to (if (right) 0.5f + cv * 0.5f else cv * 0.5f)
            else -> cu to cv
        }
    }

    /** Computes dynamic eye render buffer width clamped safely for mobile GPUs. */
    fun computeEyeWidth(screenWidth: Int, tier: QualityTier): Int {
        val half = max(512, screenWidth / 2)
        return min(half, tier.eyeCapPx)
    }

    fun computeEyeHeight(screenHeight: Int, tier: QualityTier): Int {
        return screenHeight.coerceIn(512, tier.eyeCapPx)
    }
}

/**
 * Official WebXR sample entry verified against https://immersive-web.github.io/webxr-samples/.
 */
data class WebXrSample(
    val title: String,
    val url: String,
    val category: String,
)

/**
 * Honest WebXR runtime probe result returned from in-app WebView JS evaluation.
 * Never spoofs `navigator.xr` support.
 */
data class WebXrStatus(
    val url: String = "",
    val secureContext: Boolean = false,
    val hasNavigatorXr: Boolean = false,
    val immersiveVrSupported: Boolean = false,
    val inlineSupported: Boolean = false,
    val checked: Boolean = false,
) {
    fun summaryBadge(): String = when {
        !checked -> "WebXR: Checking…"
        !secureContext -> "WebXR: HTTPS Required"
        immersiveVrSupported -> "WebXR: Native VR READY"
        hasNavigatorXr -> "WebXR: API Only (No VR Runtime)"
        else -> "WebXR: WebView Lacks Native VR"
    }
}

/**
 * WebXR compatibility catalog, URL normalization, bookmark/history storage,
 * and Chrome for Android native WebXR handoff helper.
 */
object WebXrDiagnostics {
    val OFFICIAL_SAMPLES = listOf(
        WebXrSample("Immersive VR Session", "https://immersive-web.github.io/webxr-samples/immersive-vr-session.html", "VR"),
        WebXrSample("Barebones VR", "https://immersive-web.github.io/webxr-samples/vr-barebones.html", "VR"),
        WebXrSample("Inline Stereo", "https://immersive-web.github.io/webxr-samples/inline-stereo.html", "VR"),
        WebXrSample("360° Stereo Photos", "https://immersive-web.github.io/webxr-samples/360-photos.html", "Media"),
        WebXrSample("Stereo Video", "https://immersive-web.github.io/webxr-samples/stereo-video.html", "Media"),
        WebXrSample("Positional Audio", "https://immersive-web.github.io/webxr-samples/positional-audio.html", "Media"),
        WebXrSample("Input Tracking", "https://immersive-web.github.io/webxr-samples/input-tracking.html", "Input"),
        WebXrSample("Input Selection", "https://immersive-web.github.io/webxr-samples/input-selection.html", "Input"),
        WebXrSample("Hand Tracking", "https://immersive-web.github.io/webxr-samples/immersive-hands.html", "Hands"),
    )

    val DEFAULT_BOOKMARKS = listOf(
        "WebXR Samples" to "https://immersive-web.github.io/webxr-samples/",
        "YouTube 360°" to "https://m.youtube.com/results?search_query=4k+360+vr+video",
        "YouTube VR180" to "https://m.youtube.com/results?search_query=vr180+4k+video",
        "Google" to "https://www.google.com",
    )

    /** Pure-Kotlin URL normalization safe for unit tests (no android.net.Uri dependency). */
    fun normalizeUrl(raw: String): String {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return "https://www.google.com"
        return when {
            trimmed.startsWith("https://", ignoreCase = true) -> trimmed
            trimmed.startsWith("http://", ignoreCase = true) -> trimmed
            trimmed.contains(".") && !trimmed.contains(" ") -> "https://$trimmed"
            else -> "https://www.google.com/search?q=" + trimmed.replace(" ", "+")
        }
    }

    /** Serializes up to 12 bookmarks as `title|url\n...`. */
    fun encodeEntries(entries: List<Pair<String, String>>): String =
        entries.take(12).joinToString("\n") { (t, u) ->
            val safeT = t.replace("|", " ").replace("\n", " ").trim().take(32)
            val safeU = u.replace("|", "").replace("\n", "").trim()
            "$safeT|$safeU"
        }

    fun decodeEntries(raw: String): List<Pair<String, String>> {
        if (raw.isBlank()) return emptyList()
        return raw.lineSequence()
            .mapNotNull { line ->
                val parts = line.split("|", limit = 2)
                if (parts.size == 2 && parts[1].startsWith("http")) {
                    parts[0].ifBlank { parts[1].take(20) } to parts[1]
                } else null
            }
            .toList()
    }

    fun appendHistory(raw: String, title: String, url: String): String {
        if (!url.startsWith("http")) return raw
        val cur = decodeEntries(raw).filterNot { it.second == url }
        val next = listOf((title.ifBlank { url.removePrefix("https://").take(24) }) to url) + cur
        return encodeEntries(next.take(10))
    }

    /**
     * JavaScript snippet that honestly probes WebXR availability in the current browser context.
     * Does NOT modify or spoof `navigator.xr`.
     */
    const val PROBE_JS = """
        (function(){
          var out = {
            sec: !!window.isSecureContext,
            xr: !!navigator.xr,
            vr: false,
            inl: false
          };
          if (!navigator.xr || !navigator.xr.isSessionSupported) {
            return JSON.stringify(out);
          }
          window.__jimvrXrStatus = window.__jimvrXrStatus || out;
          Promise.all([
            navigator.xr.isSessionSupported('immersive-vr').catch(function(){ return false; }),
            navigator.xr.isSessionSupported('inline').catch(function(){ return false; })
          ]).then(function(r){
            window.__jimvrXrStatus = { sec: !!window.isSecureContext, xr: true, vr: !!r[0], inl: !!r[1] };
          });
          return JSON.stringify(window.__jimvrXrStatus);
        })();
    """

    /** Launches a URL directly in Chrome for Android (which provides native WebXR hardware hooks). */
    fun openInNativeWebXrBrowser(context: Context, url: String): Boolean {
        val safeUrl = normalizeUrl(url)
        return try {
            val chrome = Intent(Intent.ACTION_VIEW, Uri.parse(safeUrl)).apply {
                setPackage("com.android.chrome")
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(chrome)
            true
        } catch (_: Throwable) {
            try {
                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(safeUrl)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                true
            } catch (e: Throwable) {
                Log.w("JIM-VR", "No external browser found", e)
                false
            }
        }
    }
}
