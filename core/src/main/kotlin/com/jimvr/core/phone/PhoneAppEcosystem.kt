package com.jimvr.core.phone

import kotlinx.serialization.Serializable
import java.nio.ByteBuffer
import java.nio.ByteOrder

@Serializable
enum class AppLaunchStrategy {
    NATIVE_SPATIAL,
    SHIZUKU_EMBEDDED_WINDOW,
    SPATIAL_WEB_APP,
    PHONE_LINK_MIRROR,
    EXTERNAL_WITH_RETURN,
    DRM_RESTRICTED_EXTERNAL
}

@Serializable
data class InstalledAppEntry(
    val packageName: String,
    val label: String,
    val resizable: Boolean = true,
    val isSystemApp: Boolean = false,
    val strategy: AppLaunchStrategy = AppLaunchStrategy.EXTERNAL_WITH_RETURN,
    val webFallbackUrl: String? = null,
    val drmWarning: Boolean = false
)

/**
 * Honest compatibility classifier for installed Android applications.
 * Never pretends an unembeddable or DRM-protected app can render inside an unprivileged VR window.
 */
object AppCompatibilityClassifier {
    private val drmPackages = setOf(
        "com.netflix.mediaclient",
        "com.disney.disneyplus",
        "com.amazon.avod.thirdpartyclient",
        "com.hbo.hbonow",
        "com.wbd.stream",
        "com.bKash.customerapp",
        "com.konasl.nagad",
        "com.google.android.apps.walletnfcrel",
        "com.paypal.android.p2pmobile"
    )

    private val webSpatialMap = mapOf(
        "com.google.android.youtube" to "https://m.youtube.com",
        "com.android.chrome" to "https://www.google.com",
        "com.facebook.katana" to "https://m.facebook.com",
        "com.facebook.orca" to "https://www.messenger.com",
        "com.whatsapp" to "https://web.whatsapp.com",
        "com.instagram.android" to "https://www.instagram.com",
        "org.telegram.messenger" to "https://web.telegram.org",
        "com.twitter.android" to "https://x.com",
        "com.reddit.frontpage" to "https://www.reddit.com",
        "com.google.android.gm" to "https://mail.google.com",
        "com.spotify.music" to "https://open.spotify.com",
        "com.zhiliaoapp.musically" to "https://www.tiktok.com",
        "com.linkedin.android" to "https://www.linkedin.com",
        "com.discord" to "https://discord.com/app",
        "com.pinterest" to "https://www.pinterest.com",
        "com.wikipedia" to "https://en.m.wikipedia.org"
    )

    fun webUrlFor(packageName: String): String? = webSpatialMap[packageName]

    fun isLikelyDrmProtected(packageName: String): Boolean {
        val low = packageName.lowercase()
        return packageName in drmPackages ||
            low.contains("bank") ||
            low.contains("wallet") ||
            low.contains("pay") ||
            low.contains("drm")
    }

    fun classify(
        packageName: String,
        label: String,
        resizable: Boolean,
        isSystemApp: Boolean,
        apiLevel: Int,
        shizukuAuthorized: Boolean
    ): InstalledAppEntry {
        val webUrl = webSpatialMap[packageName]
        val drm = isLikelyDrmProtected(packageName)
        val strategy = when {
            drm -> AppLaunchStrategy.DRM_RESTRICTED_EXTERNAL
            shizukuAuthorized && apiLevel >= 30 && resizable -> AppLaunchStrategy.SHIZUKU_EMBEDDED_WINDOW
            webUrl != null -> AppLaunchStrategy.SPATIAL_WEB_APP
            else -> AppLaunchStrategy.EXTERNAL_WITH_RETURN
        }
        return InstalledAppEntry(
            packageName = packageName,
            label = label,
            resizable = resizable,
            isSystemApp = isSystemApp,
            strategy = strategy,
            webFallbackUrl = webUrl,
            drmWarning = drm
        )
    }
}

/**
 * Binary framing & PIN-paired LAN/USB protocol for JIM-VR Phone Link
 * (Second-Phone Android Screen Mirroring into a floating JIM-VR spatial window).
 */
object PhoneLinkProtocol {
    const val DEFAULT_PORT = 48720
    const val DISCOVERY_UDP_PORT = 48721
    const val USB_HOST = "127.0.0.1"
    const val MAGIC = 0x4A565232 // "JVR2"

    const val TYPE_HELLO: Byte = 1
    const val TYPE_HELLO_ACK: Byte = 2
    const val TYPE_VIDEO_FRAME: Byte = 3
    const val TYPE_AUDIO_PCM: Byte = 4
    const val TYPE_TOUCH_EVENT: Byte = 5
    const val TYPE_KEY_EVENT: Byte = 6
    const val TYPE_HEARTBEAT: Byte = 7

    data class PacketHeader(
        val type: Byte,
        val flags: Byte,
        val payloadLength: Int,
        val timestampMs: Long
    )

    fun isValidPin(pin: String): Boolean = pin.length == 4 && pin.all { it.isDigit() }

    fun encodeHeader(type: Byte, flags: Byte, payloadLength: Int, timestampMs: Long): ByteArray {
        val buf = ByteBuffer.allocate(18).order(ByteOrder.BIG_ENDIAN)
        buf.putInt(MAGIC)
        buf.put(type)
        buf.put(flags)
        buf.putInt(payloadLength)
        buf.putLong(timestampMs)
        return buf.array()
    }

    fun decodeHeader(bytes: ByteArray): PacketHeader? {
        if (bytes.size < 18) return null
        val buf = ByteBuffer.wrap(bytes, 0, 18).order(ByteOrder.BIG_ENDIAN)
        val magic = buf.int
        if (magic != MAGIC) return null
        val type = buf.get()
        val flags = buf.get()
        val len = buf.int
        val ts = buf.long
        if (len < 0 || len > 8 * 1024 * 1024) return null
        return PacketHeader(type, flags, len, ts)
    }

    fun parseHostPort(raw: String, defaultPort: Int = DEFAULT_PORT): Pair<String, Int>? {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return null
        if (trimmed.equals("usb", ignoreCase = true)) return USB_HOST to defaultPort
        val parts = trimmed.split(":")
        if (parts.size > 2) return null
        val host = parts[0].trim()
        val port = if (parts.size == 2) parts[1].toIntOrNull() ?: return null else defaultPort
        if (port !in 1..65535) return null
        if (host.isEmpty() || host.length > 128) return null
        if (!host.all { it.isLetterOrDigit() || it == '.' || it == '-' }) return null
        return host to port
    }

    fun isPrivateOrLoopbackIp(host: String): Boolean {
        if (host == "127.0.0.1" || host == "localhost") return true
        val octets = host.split(".").mapNotNull { it.toIntOrNull() }
        if (octets.size != 4 || octets.any { it !in 0..255 }) return false
        return octets[0] == 10 ||
            (octets[0] == 172 && octets[1] in 16..31) ||
            (octets[0] == 192 && octets[1] == 168)
    }
}
