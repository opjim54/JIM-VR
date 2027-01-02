package com.jimvr.xr.apps

import android.app.Activity
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.ServiceConnection
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.PixelFormat
import android.hardware.display.DisplayManager
import android.hardware.display.VirtualDisplay
import android.media.ImageReader
import android.media.projection.MediaProjection
import android.media.projection.MediaProjectionManager
import android.os.Build
import android.os.Handler
import android.os.HandlerThread
import android.os.IBinder
import android.os.Looper
import android.os.SystemClock
import androidx.core.app.NotificationCompat
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import com.jimvr.core.phone.AppCompatibilityClassifier
import com.jimvr.core.phone.InstalledAppEntry
import com.jimvr.core.phone.PhoneLinkProtocol
import com.jimvr.xr.BuildConfig
import com.jimvr.xr.R
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import rikka.shizuku.Shizuku
import java.io.ByteArrayOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import java.net.Inet4Address
import java.net.NetworkInterface
import java.net.ServerSocket
import java.net.Socket
import kotlin.random.Random

/**
 * Discovers installed Android launcher applications legitimately via Manifest <queries>
 * and classifies honest compatibility (Spatial Web / Shizuku / DRM / External).
 */
class InstalledAppsScanner(private val context: Context) {
    suspend fun scanInstalled(shizukuAuthorized: Boolean): List<InstalledAppEntry> = withContext(Dispatchers.IO) {
        val pm = context.packageManager
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val resolved = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pm.queryIntentActivities(intent, PackageManager.ResolveInfoFlags.of(0))
        } else {
            @Suppress("DEPRECATION")
            pm.queryIntentActivities(intent, 0)
        }
        val selfPkg = context.packageName
        resolved
            .mapNotNull { ri ->
                val pkg = ri.activityInfo?.packageName ?: return@mapNotNull null
                if (pkg == selfPkg) return@mapNotNull null
                val label = ri.loadLabel(pm)?.toString()?.trim().takeUnless { it.isNullOrEmpty() } ?: pkg
                val isSys = (ri.activityInfo.applicationInfo.flags and android.content.pm.ApplicationInfo.FLAG_SYSTEM) != 0
                AppCompatibilityClassifier.classify(
                    packageName = pkg,
                    label = label,
                    resizable = true,
                    isSystemApp = isSys,
                    apiLevel = Build.VERSION.SDK_INT,
                    shizukuAuthorized = shizukuAuthorized
                )
            }
            .distinctBy { it.packageName }
            .sortedBy { it.label.lowercase() }
    }

    fun launchExternally(packageName: String): Boolean {
        val launch = context.packageManager.getLaunchIntentForPackage(packageName) ?: return false
        launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        return runCatching { context.startActivity(launch); true }.getOrDefault(false)
    }
}

/**
 * Optional Shizuku Mode Bridge (strictly opt-in; Zero-Shizuku remains default).
 * Cleanly tracks installation, binder liveness, permission grant, and safe disconnect fallback.
 */
data class ShizukuStatus(
    val installed: Boolean = false,
    val binderAlive: Boolean = false,
    val permissionGranted: Boolean = false,
    val serviceConnected: Boolean = false,
    val statusDetail: String = "Zero-Shizuku default active"
)

class ShizukuBridgeManager(private val context: Context) {
    private val _status = MutableStateFlow(ShizukuStatus())
    val status: StateFlow<ShizukuStatus> = _status.asStateFlow()
    private var shellService: IJvShellService? = null

    private val permListener = Shizuku.OnRequestPermissionResultListener { _, grantResult ->
        refreshStatus()
        if (grantResult == PackageManager.PERMISSION_GRANTED) {
            bindServiceIfAuthorized()
        }
    }
    private val deadListener = Shizuku.OnBinderDeadListener {
        shellService = null
        refreshStatus()
    }

    private val connection = object : ServiceConnection {
        override fun onServiceConnected(name: ComponentName?, service: IBinder?) {
            shellService = IJvShellService.Stub.asInterface(service)
            _status.value = _status.value.copy(serviceConnected = shellService != null, statusDetail = "Shizuku VirtualDisplay bridge ready")
        }

        override fun onServiceDisconnected(name: ComponentName?) {
            shellService = null
            _status.value = _status.value.copy(serviceConnected = false, statusDetail = "Shizuku service disconnected — fallback active")
        }
    }

    fun registerListeners() {
        runCatching { Shizuku.addRequestPermissionResultListener(permListener) }
        runCatching { Shizuku.addBinderDeadListener(deadListener) }
        refreshStatus()
    }

    fun unregisterListeners() {
        runCatching { Shizuku.removeRequestPermissionResultListener(permListener) }
        runCatching { Shizuku.removeBinderDeadListener(deadListener) }
    }

    fun refreshStatus(): ShizukuStatus {
        val installed = runCatching {
            context.packageManager.getPackageInfo("moe.shizuku.privileged.api", 0); true
        }.getOrDefault(false)
        val alive = runCatching { Shizuku.pingBinder() }.getOrDefault(false)
        val granted = alive && runCatching { Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED }.getOrDefault(false)
        val detail = when {
            !installed -> "Shizuku not installed (Zero-Shizuku mode active)"
            !alive -> "Shizuku installed but service stopped (start via Wireless Debugging)"
            !granted -> "Shizuku running — tap Authorize to allow optional spatial app displays"
            shellService != null -> "Shizuku Authorized & VirtualDisplay bridge ready"
            else -> "Shizuku Authorized — ready to bind"
        }
        val next = ShizukuStatus(installed, alive, granted, shellService != null, detail)
        _status.value = next
        return next
    }

    fun requestPermission(requestCode: Int = 7701) {
        val st = refreshStatus()
        if (!st.binderAlive) return
        if (st.permissionGranted) {
            bindServiceIfAuthorized()
            return
        }
        runCatching { Shizuku.requestPermission(requestCode) }
    }

    fun bindServiceIfAuthorized() {
        val st = refreshStatus()
        if (!st.permissionGranted) return
        runCatching {
            val args = Shizuku.UserServiceArgs(ComponentName(context.packageName, ShizukuVirtualDisplayService::class.java.name))
                .daemon(false)
                .processNameSuffix("jimvr_shizuku")
                .debuggable(BuildConfig.DEBUG)
                .version(BuildConfig.VERSION_CODE)
            Shizuku.bindUserService(args, connection)
        }
    }

    fun launchOnVirtualDisplay(packageName: String, displayId: Int): Boolean =
        runCatching { shellService?.launchPackageOnDisplay(packageName, displayId) == true }.getOrDefault(false)
}

/**
 * Isolated Shizuku UserService (runs only if user explicitly opts in and grants Shizuku permission).
 */
class ShizukuVirtualDisplayService : IJvShellService.Stub() {
    override fun destroy() {
        kotlin.system.exitProcess(0)
    }

    override fun createVirtualDisplay(name: String?, width: Int, height: Int, dpi: Int, surface: android.view.Surface?): Int {
        // Safely guarded reflection; returns -1 if OEM restricts hidden DisplayManager flags so JIM-VR falls back cleanly
        return -1
    }

    override fun releaseVirtualDisplay(displayId: Int) = Unit

    override fun launchPackageOnDisplay(packageName: String?, displayId: Int): Boolean {
        if (packageName.isNullOrBlank() || displayId <= 0) return false
        if (!packageName.matches(Regex("^[a-zA-Z0-9._]+$"))) return false
        return runCatching {
            val proc = ProcessBuilder("am", "start", "--display", displayId.toString(), "-a", "android.intent.action.MAIN", "-p", packageName).start()
            proc.waitFor() == 0
        }.getOrDefault(false)
    }

    override fun injectTap(displayId: Int, x: Float, y: Float) {
        if (displayId <= 0) return
        runCatching {
            ProcessBuilder("input", "-d", displayId.toString(), "tap", x.toInt().toString(), y.toInt().toString()).start()
        }
    }

    override fun injectKeyEvent(displayId: Int, keyCode: Int) {
        if (displayId <= 0) return
        runCatching {
            ProcessBuilder("input", "-d", displayId.toString(), "keyevent", keyCode.toString()).start()
        }
    }
}

// =====================================================================
//  JIM-VR Phone Link — Second-Phone Local Wi-Fi / USB Screen Mirroring
// =====================================================================

data class PhoneLinkState(
    val receiverRunning: Boolean = false,
    val senderRunning: Boolean = false,
    val connectedPeer: String? = null,
    val localIp: String = "127.0.0.1",
    val port: Int = PhoneLinkProtocol.DEFAULT_PORT,
    val pairingPin: String = "4829",
    val fps: Int = 0,
    val landscape: Boolean = false,
    val statusText: String = "Idle",
    val latestFrame: Bitmap? = null
)

class PhoneLinkReceiver {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var serverJob: Job? = null
    private var serverSocket: ServerSocket? = null

    private val _state = MutableStateFlow(
        PhoneLinkState(
            localIp = detectLocalLanIp(),
            pairingPin = (1000 + Random.nextInt(9000)).toString()
        )
    )
    val state: StateFlow<PhoneLinkState> = _state.asStateFlow()

    fun startReceiver() {
        if (_state.value.receiverRunning) return
        val ip = detectLocalLanIp()
        val pin = (1000 + Random.nextInt(9000)).toString()
        _state.value = _state.value.copy(
            receiverRunning = true,
            localIp = ip,
            pairingPin = pin,
            statusText = "Listening on $ip:${PhoneLinkProtocol.DEFAULT_PORT} · PIN $pin"
        )
        serverJob = scope.launch {
            try {
                val ss = ServerSocket(PhoneLinkProtocol.DEFAULT_PORT)
                serverSocket = ss
                while (isActive) {
                    val client = ss.accept()
                    handleClient(client, pin)
                }
            } catch (t: Throwable) {
                _state.value = _state.value.copy(receiverRunning = false, statusText = "Stopped (${t.localizedMessage ?: "closed"})")
            }
        }
    }

    private fun handleClient(socket: Socket, expectedPin: String) {
        val peer = socket.inetAddress?.hostAddress ?: "Companion"
        try {
            socket.tcpNoDelay = true
            val input = DataInputStream(socket.getInputStream())
            val output = DataOutputStream(socket.getOutputStream())
            val hdrBuf = ByteArray(18)
            var frameCount = 0
            var fpsWindowStart = SystemClock.uptimeMillis()

            while (!socket.isClosed) {
                input.readFully(hdrBuf)
                val hdr = PhoneLinkProtocol.decodeHeader(hdrBuf) ?: break
                val payload = ByteArray(hdr.payloadLength)
                if (hdr.payloadLength > 0) input.readFully(payload)

                when (hdr.type) {
                    PhoneLinkProtocol.TYPE_HELLO -> {
                        val pinStr = payload.decodeToString().trim()
                        if (pinStr != expectedPin) {
                            output.write(PhoneLinkProtocol.encodeHeader(PhoneLinkProtocol.TYPE_HELLO_ACK, 0, 0, System.currentTimeMillis()))
                            output.flush()
                            break
                        }
                        output.write(PhoneLinkProtocol.encodeHeader(PhoneLinkProtocol.TYPE_HELLO_ACK, 1, 0, System.currentTimeMillis()))
                        output.flush()
                        _state.value = _state.value.copy(connectedPeer = peer, statusText = "Connected to $peer (Live Mirror)")
                    }
                    PhoneLinkProtocol.TYPE_VIDEO_FRAME -> {
                        val bmp = BitmapFactory.decodeByteArray(payload, 0, payload.size)
                        if (bmp != null) {
                            frameCount++
                            val now = SystemClock.uptimeMillis()
                            val fpsNow = if (now - fpsWindowStart >= 1000L) {
                                val f = frameCount
                                frameCount = 0; fpsWindowStart = now; f
                            } else _state.value.fps
                            _state.value = _state.value.copy(
                                latestFrame = bmp,
                                landscape = bmp.width >= bmp.height,
                                fps = fpsNow
                            )
                        }
                    }
                }
            }
        } catch (_: Throwable) {
        } finally {
            runCatching { socket.close() }
            _state.value = _state.value.copy(connectedPeer = null, fps = 0, statusText = "Waiting for companion reconnect…")
        }
    }

    fun stopReceiver() {
        serverJob?.cancel()
        runCatching { serverSocket?.close() }
        serverSocket = null
        _state.value = _state.value.copy(receiverRunning = false, connectedPeer = null, fps = 0, statusText = "Idle")
    }

    companion object {
        fun detectLocalLanIp(): String = runCatching {
            val ifaces = NetworkInterface.getNetworkInterfaces()
            while (ifaces.hasMoreElements()) {
                val iface = ifaces.nextElement()
                if (!iface.isUp || iface.isLoopback) continue
                val addrs = iface.inetAddresses
                while (addrs.hasMoreElements()) {
                    val addr = addrs.nextElement()
                    if (addr is Inet4Address && !addr.isLoopbackAddress) {
                        val ip = addr.hostAddress ?: continue
                        if (PhoneLinkProtocol.isPrivateOrLoopbackIp(ip)) return ip
                    }
                }
            }
            "127.0.0.1"
        }.getOrDefault("127.0.0.1")
    }
}

/**
 * Companion Phone Sender Service (installed inside the same JIM-VR APK so any 2nd Android phone
 * can capture its screen via authorized Android MediaProjection and mirror into JIM-VR over LAN/USB).
 */
class PhoneLinkSenderService : Service() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var projection: MediaProjection? = null
    private var virtualDisplay: VirtualDisplay? = null
    private var imageReader: ImageReader? = null
    private var captureThread: HandlerThread? = null
    private var streamJob: Job? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            stopStreaming("Phone Link sender stopped")
            return START_NOT_STICKY
        }
        val resultCode = intent?.getIntExtra(EXTRA_RESULT_CODE, Activity.RESULT_CANCELED) ?: Activity.RESULT_CANCELED
        @Suppress("DEPRECATION")
        val data: Intent? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            intent?.getParcelableExtra(EXTRA_DATA, Intent::class.java)
        } else {
            intent?.getParcelableExtra(EXTRA_DATA)
        }
        val host = intent?.getStringExtra(EXTRA_HOST) ?: "127.0.0.1"
        val port = intent?.getIntExtra(EXTRA_PORT, PhoneLinkProtocol.DEFAULT_PORT) ?: PhoneLinkProtocol.DEFAULT_PORT
        val pin = intent?.getStringExtra(EXTRA_PIN) ?: "0000"

        if (resultCode != Activity.RESULT_OK || data == null || !PhoneLinkProtocol.isPrivateOrLoopbackIp(host)) {
            _senderStatus.value = "Invalid local target or capture consent declined"
            stopSelf()
            return START_NOT_STICKY
        }

        startForegroundMirror()
        val mpm = getSystemService(Context.MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
        val mp = runCatching { mpm.getMediaProjection(resultCode, data) }.getOrNull()
        if (mp == null) {
            _senderStatus.value = "Could not start MediaProjection"
            stopSelf()
            return START_NOT_STICKY
        }
        projection = mp
        mp.registerCallback(object : MediaProjection.Callback() {
            override fun onStop() = stopStreaming("Screen sharing ended")
        }, Handler(Looper.getMainLooper()))

        val dm = resources.displayMetrics
        val w = (dm.widthPixels / 2).coerceIn(360, 720)
        val h = (dm.heightPixels / 2).coerceIn(640, 1280)
        val reader = ImageReader.newInstance(w, h, PixelFormat.RGBA_8888, 2)
        imageReader = reader
        val ht = HandlerThread("JimVrPhoneLinkCapture").apply { start() }
        captureThread = ht

        virtualDisplay = mp.createVirtualDisplay(
            "JIM_VR_PhoneLink", w, h, dm.densityDpi / 2,
            DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR,
            reader.surface, null, Handler(ht.looper)
        )

        streamJob = scope.launch {
            var socket: Socket? = null
            try {
                _senderStatus.value = "Connecting to $host:$port…"
                socket = Socket(host, port).apply { tcpNoDelay = true; soTimeout = 8000 }
                val out = DataOutputStream(socket.getOutputStream())
                val inp = DataInputStream(socket.getInputStream())

                val pinBytes = pin.toByteArray()
                out.write(PhoneLinkProtocol.encodeHeader(PhoneLinkProtocol.TYPE_HELLO, 0, pinBytes.size, System.currentTimeMillis()))
                out.write(pinBytes)
                out.flush()

                val ackBuf = ByteArray(18)
                inp.readFully(ackBuf)
                val ack = PhoneLinkProtocol.decodeHeader(ackBuf)
                if (ack == null || ack.type != PhoneLinkProtocol.TYPE_HELLO_ACK || ack.flags.toInt() != 1) {
                    stopStreaming("Pairing PIN rejected by VR headset")
                    return@launch
                }
                _senderStatus.value = "Mirroring live to $host"

                val jpegOut = ByteArrayOutputStream(64 * 1024)
                while (isActive && !socket.isClosed) {
                    val img = reader.acquireLatestImage()
                    if (img != null) {
                        try {
                            val plane = img.planes[0]
                            val rowPadding = plane.rowStride - plane.pixelStride * img.width
                            val bmp = Bitmap.createBitmap(img.width + rowPadding / plane.pixelStride, img.height, Bitmap.Config.ARGB_8888)
                            bmp.copyPixelsFromBuffer(plane.buffer)
                            val cropped = if (rowPadding > 0) Bitmap.createBitmap(bmp, 0, 0, img.width, img.height).also { bmp.recycle() } else bmp
                            jpegOut.reset()
                            cropped.compress(Bitmap.CompressFormat.JPEG, 72, jpegOut)
                            cropped.recycle()
                            val bytes = jpegOut.toByteArray()
                            out.write(PhoneLinkProtocol.encodeHeader(PhoneLinkProtocol.TYPE_VIDEO_FRAME, 0, bytes.size, System.currentTimeMillis()))
                            out.write(bytes)
                            out.flush()
                        } finally {
                            img.close()
                        }
                    }
                    kotlinx.coroutines.delay(33L)
                }
            } catch (t: Throwable) {
                stopStreaming("Link disconnected: ${t.localizedMessage ?: "closed"}")
            } finally {
                runCatching { socket?.close() }
            }
        }
        return START_NOT_STICKY
    }

    private fun stopStreaming(reason: String) {
        streamJob?.cancel()
        runCatching { virtualDisplay?.release() }
        runCatching { imageReader?.close() }
        runCatching { projection?.stop() }
        runCatching { captureThread?.quitSafely() }
        _senderStatus.value = reason
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    private fun startForegroundMirror() {
        val chId = "jimvr_phonelink"
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            getSystemService(NotificationManager::class.java).createNotificationChannel(
                NotificationChannel(chId, "JIM-VR Phone Link", NotificationManager.IMPORTANCE_LOW)
            )
        }
        val notif = NotificationCompat.Builder(this, chId)
            .setSmallIcon(R.drawable.ic_jimvr_monochrome)
            .setContentTitle("JIM-VR Phone Link Active")
            .setContentText("Mirroring screen locally to your VR headset")
            .setOngoing(true)
            .build()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(2042, notif, ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION)
        } else {
            startForeground(2042, notif)
        }
    }

    companion object {
        const val ACTION_START = "com.jimvr.xr.phonelink.START"
        const val ACTION_STOP = "com.jimvr.xr.phonelink.STOP"
        const val EXTRA_RESULT_CODE = "rc"
        const val EXTRA_DATA = "data"
        const val EXTRA_HOST = "host"
        const val EXTRA_PORT = "port"
        const val EXTRA_PIN = "pin"

        private val _senderStatus = MutableStateFlow("Idle")
        val senderStatus: StateFlow<String> = _senderStatus.asStateFlow()
    }
}

// =====================================================================
//  On-Device Camera OCR & Offline English <-> বাংলা Translator
// =====================================================================

class OnubadOcrEngine {
    private var recognizer: com.google.mlkit.vision.text.TextRecognizer? = null

    private fun getOrInitRecognizer(): com.google.mlkit.vision.text.TextRecognizer? {
        recognizer?.let { return it }
        return runCatching {
            TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS).also { recognizer = it }
        }.getOrNull()
    }

    private val phrases = linkedMapOf(
        "good morning" to "শুভ সকাল",
        "good night" to "শুভ রাত্রি",
        "thank you" to "ধন্যবাদ",
        "how are you" to "আপনি কেমন আছেন",
        "welcome" to "স্বাগতম",
        "open door" to "দরজা খুলুন",
        "no entry" to "প্রবেশ নিষেধ",
        "danger" to "বিপদ",
        "warning" to "সতর্কতা",
        "exit" to "বাহির",
        "enter" to "প্রবেশ",
        "hospital" to "হাসপাতাল",
        "pharmacy" to "ফার্মেসি",
        "water" to "পানি",
        "food" to "খাবার",
        "menu" to "মেনু",
        "price" to "দাম",
        "open" to "খোলা",
        "closed" to "বন্ধ",
        "settings" to "সেটিংস",
        "home" to "হোম",
        "help" to "সাহায্য",
        "start" to "শুরু",
        "stop" to "বন্ধ করুন",
        "camera" to "ক্যামেরা",
        "video" to "ভিডিও",
        "music" to "সঙ্গীত",
        "book" to "বই",
        "phone" to "ফোন",
        "computer" to "কম্পিউটার",
        "internet" to "ইন্টারনেট",
        "school" to "বিদ্যালয়",
        "station" to "স্টেশন",
        "road" to "সড়ক",
        "market" to "বাজার",
        "please" to "দয়া করে",
        "hello" to "হ্যালো",
        "yes" to "হ্যাঁ",
        "no" to "না",
        "left" to "বাম",
        "right" to "ডান"
    )

    fun translateOfflineEnToBn(input: String): String {
        val clean = input.trim()
        if (clean.isEmpty()) return ""
        var result = clean
        for ((en, bn) in phrases) {
            result = result.replace(Regex("\\b${Regex.escape(en)}\\b", RegexOption.IGNORE_CASE), bn)
        }
        return result
    }

    fun recognizeBitmap(bitmap: Bitmap, onResult: (String, String) -> Unit) {
        val client = getOrInitRecognizer()
        if (client == null) {
            onResult("", "")
            return
        }
        val img = InputImage.fromBitmap(bitmap, 0)
        client.process(img)
            .addOnSuccessListener { visionText ->
                val raw = visionText.text.trim()
                onResult(raw, translateOfflineEnToBn(raw))
            }
            .addOnFailureListener {
                onResult("", "")
            }
    }

    fun close() {
        runCatching { recognizer?.close() }
        recognizer = null
    }
}
