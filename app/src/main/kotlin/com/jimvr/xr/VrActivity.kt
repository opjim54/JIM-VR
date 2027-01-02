package com.jimvr.xr

import android.Manifest
import android.annotation.SuppressLint
import android.content.ComponentName
import android.content.Intent
import android.content.pm.PackageManager
import android.hardware.display.DisplayManager
import android.media.AudioManager
import android.opengl.GLES30.*
import android.opengl.GLSurfaceView
import android.opengl.Matrix
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.util.Log
import android.view.InputDevice
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.Surface
import android.view.View
import android.view.WindowInsets
import android.view.WindowInsetsController
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.OnBackPressedCallback
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import javax.microedition.khronos.egl.EGL10
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.egl.EGLDisplay
import javax.microedition.khronos.opengles.GL10
import kotlin.math.PI
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.tan

/**
 * Crash-proof 60 FPS OpenGL ES 3.0 Stereo VR & Single-Screen Phone Mode Host Activity.
 * - Fallback EGLConfigChooser with 16-bit depth buffer (never crashes on any GPU!)
 * - Hosts offscreen WebView container for Zero-Shizuku floating 3D YouTube & Browser
 * - Hosts local video picker for Animated Luxury Cinema Hall
 * - Drives MediaPipe live bare-hand tracking directly into 3D floating menus AND 3D Katana VR!
 */
class VrActivity : ComponentActivity(), GLSurfaceView.Renderer, Scene.Host {
    private lateinit var glView: GLSurfaceView
    private lateinit var webHost: FrameLayout
    private lateinit var prefs: Prefs
    private lateinit var head: HeadTracker
    private lateinit var thermal: ThermalGuard
    private lateinit var shell: ShellClient
    private lateinit var camera: CameraFeed
    private lateinit var audio: AudioManager
    private lateinit var room: Room
    private var roomOpened = false
    private var roomPending = false
    private var started = false
    private var motion = 0f

    private var statFrames = 0
    private var statSince = 0L
    @Volatile private var currentFps = 60

    private val io = Executors.newSingleThreadScheduledExecutor()
    private val main = Handler(Looper.getMainLooper())

    @Volatile private var scene: Scene? = null
    @Volatile private var apps: List<AppEntry> = emptyList()
    @Volatile private var level = ThermalGuard.Level.COOL
    @Volatile private var stereo = true
    @Volatile private var rotation = Surface.ROTATION_90
    @Volatile private var lensDirty = true

    private val poses = PoseHistory()
    private val headLocked = FloatArray(16)
    private val clicks = KeySound()

    private val pickVideoLauncher = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            runCatching { contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION) }
            val name = uri.lastPathSegment?.substringAfterLast('/') ?: "Local Video"
            post { it.onCinemaVideoPicked(uri, name) }
        }
    }

    private val displayListener = object : DisplayManager.DisplayListener {
        override fun onDisplayAdded(id: Int) = Unit
        override fun onDisplayRemoved(id: Int) = Unit
        override fun onDisplayChanged(id: Int) {
            val dm = getSystemService(DisplayManager::class.java) ?: return
            val display = dm.getDisplay(id) ?: return
            if (id == Compat.displayId(this@VrActivity)) {
                rotation = display.rotation
                camera.onRotation(display.rotation)
            } else if (display.rotation % 2 == 1) {
                post { it.onDisplayRotated(id) }
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        prefs = Prefs(this)
        stereo = prefs.stereo
        head = HeadTracker(this)
        audio = getSystemService(AudioManager::class.java)
        volumeControlStream = AudioManager.STREAM_MUSIC

        shell = ShellClient(this, onReady = { post { it.onShellReady() } }) {
            post { it.toast("Shizuku disconnected") }
        }
        runCatching { shell.bind() }

        room = Room(this)
        runCatching { window.attributes = window.attributes.apply { preferredRefreshRate = 60f } }
        thermal = ThermalGuard(this, ::onHeat)
        camera = CameraFeed(this, PinchDetector(pinchSink), { }, { m -> post { it.toast(m) } })
        camera.previewHost = object : CameraFeed.PreviewHost {
            override val previewSupported: Boolean get() = scene?.environment?.cameraPreviewSupported == true
            override fun openCameraSurface(width: Int, height: Int, ready: (Surface?) -> Unit) {
                glView.queueEvent {
                    val surface = scene?.environment?.openCameraSurface(width, height)
                    runOnUiThread { ready(surface) }
                }
            }
            override fun closeCameraSurface(surface: Surface) {
                glView.queueEvent { scene?.environment?.closeCameraSurface(surface) }
            }
        }

        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)

        // Root container holds invisible offscreen WebView host BEHIND full-screen 3D GLSurfaceView
        val root = FrameLayout(this)
        webHost = FrameLayout(this).apply { alpha = 0f; isFocusable = false }
        root.addView(webHost, FrameLayout.LayoutParams(1, 1))

        glView = GLSurfaceView(this).apply {
            setEGLContextClientVersion(3)
            setEGLConfigChooser(SafeEglConfigChooser)
            preserveEGLContextOnPause = true
            setRenderer(this@VrActivity)
        }
        root.addView(glView, FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT))
        setContentView(root)

        hideBars()
        rotation = Compat.displayRotation(this)
        runCatching { getSystemService(DisplayManager::class.java)?.registerDisplayListener(displayListener, main) }

        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                if (scene == null) exit() else post { it.onBack() }
            }
        })

        io.execute {
            apps = runCatching { AppRepository.load(this) }.getOrDefault(emptyList())
            post { it.setApps(apps) }
        }

        if (prefs.room && cameraAllowed()) {
            roomPending = true
            io.execute {
                val ok = runCatching { room.open() }.getOrDefault(false)
                runOnUiThread {
                    roomPending = false
                    roomOpened = ok
                    if (!ok) post { it.toast("Using smooth 3DoF tracking") }
                    applyCamera()
                }
            }
        }
    }

    override fun onStart() {
        super.onStart()
        started = true
        head.start()
        thermal.start()
        glView.onResume()
        applyCamera()
        post { s -> s.openWindows().forEach { w -> shell.call { it.setSurface(w.displayId, w.surface) } } }
        post { it.onPcResume() }
        post { it.onVrResume() }
    }

    override fun onStop() {
        post { s -> s.openWindows().forEach { w -> shell.call { it.setSurface(w.displayId, null) } } }
        post { it.onPcPause() }
        post { it.onVrPause() }
        glView.queueEvent(::stopDemo)
        camera.configure(passthrough = false, hands = false)
        head.stop()
        thermal.stop()
        clicks.stop()
        glView.onPause()
        started = false
        runCatching { room.pause() }
        super.onStop()
    }

    override fun onDestroy() {
        runCatching { getSystemService(DisplayManager::class.java)?.unregisterDisplayListener(displayListener) }
        runCatching { scene?.destroy() }
        camera.close()
        io.shutdownNow()
        Thread { if (io.awaitTermination(3, TimeUnit.SECONDS)) runCatching { room.close() } }.start()
        runCatching { shell.unbind() }
        super.onDestroy()
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) hideBars()
    }

    private fun hideBars() {
        if (Build.VERSION.SDK_INT >= 30) {
            runCatching {
                window.insetsController?.run {
                    systemBarsBehavior = WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
                    hide(WindowInsets.Type.systemBars())
                }
            }
        } else {
            @Suppress("DEPRECATION")
            window.decorView.systemUiVisibility = (
                View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY or
                    View.SYSTEM_UI_FLAG_FULLSCREEN or
                    View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                )
        }
    }

    private fun post(block: (Scene) -> Unit) {
        if (::glView.isInitialized) glView.queueEvent { scene?.let(block) }
    }

    private fun onHeat(next: ThermalGuard.Level) {
        level = next
        when (next) {
            ThermalGuard.Level.HOT -> {
                post { it.toast("Phone is warm — pausing camera briefly") }
                applyCamera()
            }
            ThermalGuard.Level.CRITICAL -> {
                Toast.makeText(this, "Phone got very hot — closing VR safely", Toast.LENGTH_LONG).show()
                finish()
            }
            else -> applyCamera()
        }
    }

    private fun cameraAllowed(): Boolean =
        ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED

    private fun applyCamera() {
        if (roomPending || !started || scene == null) return
        camera.allowLeftHand = prefs.handLeft
        camera.allowRightHand = prefs.handRight
        camera.gesturesEnabled = prefs.handGestures
        camera.sensitivity = prefs.handSensitivity / 100f
        val allowed = level < ThermalGuard.Level.HOT && cameraAllowed()
        if (roomOpened) {
            if (!allowed) {
                if (room.active) glView.queueEvent { runCatching { room.pause() } }
                camera.handsStopped()
                return
            }
            camera.configure(passthrough = false, hands = false, frontCamera = prefs.handFrontCamera)
            if (room.active || room.resume()) {
                if (!prefs.hands) camera.handsStopped()
                return
            }
            roomOpened = false
        }
        val passthrough = prefs.environment == Environment.CAMERA
        if (!allowed && passthrough) post { it.environment.select(Environment.DEFAULT) }
        camera.configure(allowed && passthrough, allowed && prefs.hands, prefs.handFrontCamera)
    }

    private val pinchSink = object : PinchDetector.Sink {
        override fun onPinchDown() = post { it.handPress() }
        override fun onHand(tips: FloatArray, closeness: Float, depth: Float, palm: Float) = post { it.handAt(tips, closeness, depth, palm) }
        override fun onHandLost() = post { it.handGone() }
        override fun onPinchUp() = post { it.handRelease() }
    }

    // ---- Scene.Host ----

    override fun webContainer(): FrameLayout = webHost

    override fun pickCinemaVideo() = runOnUiThread {
        runCatching { pickVideoLauncher.launch(arrayOf("video/*")) }
            .onFailure { post { it.toast("Video picker unavailable") } }
    }

    override fun openWindow(window: AppWindow) {
        val w = window.pixelW
        val h = window.pixelH
        io.execute {
            if (window.closed) return@execute
            val error = try {
                val service = shell.service ?: error("Shizuku is not connected")
                window.displayId = service.createDisplay("JIM-VR: ${window.app.label}", w, h, AppWindow.DPI, window.surface)
                service.launch(window.displayId, window.app.component)
            } catch (e: Exception) {
                e.message ?: e.javaClass.simpleName
            }
            if (window.closed) shell.call { it.releaseDisplay(window.displayId) }
            else if (error != null) {
                post {
                    it.close(window)
                    it.toast("Opening ${window.app.label} on phone instead")
                }
                launchOnPhone(window.app.component)
            }
        }
    }

    override fun closeWindow(window: AppWindow) {
        if (window.displayId >= 0) runCatching { io.execute { shell.call { it.releaseDisplay(window.displayId) } } }
    }

    override fun launchOnPhone(component: String) = runOnUiThread {
        runCatching {
            startActivity(
                Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
                    .setComponent(ComponentName.unflattenFromString(component))
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            )
        }.onFailure { post { it.toast("Could not launch app") } }
    }

    override fun settingsChanged() {
        stereo = prefs.stereo
        val tier = QualityTier.fromIndex(prefs.qualityTier)
        Gl.targetAnisotropy = tier.maxAnisotropy
        lensDirty = true
        post { s ->
            s.syncVisualSettings()
        }
        runOnUiThread(::applyCamera)
    }

    override fun reconnect() = runOnUiThread { runCatching { shell.bind() } }
    override fun rescan() = Unit
    override fun saveRoom(text: String) = Unit
    override fun loadLayout(): String? = null
    override fun saveLayout(text: String?) = Unit

    override fun recenter() {
        if (!room.active) head.recenter()
        lookYaw = 0f; lookPitch = 0f
        poses.clear()
        scene?.recentered()
    }

    override fun volume(step: Int): String {
        if (step != 0) audio.adjustStreamVolume(
            AudioManager.STREAM_MUSIC, if (step > 0) AudioManager.ADJUST_RAISE else AudioManager.ADJUST_LOWER, 0,
        )
        return "${audio.getStreamVolume(AudioManager.STREAM_MUSIC) * 100 / audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)}%"
    }

    override fun keySound(kind: Int) = clicks.play(kind)
    override fun liveFps(): Int = currentFps
    override fun handLatencyMs(): Int = camera.lastHandLatencyMs
    override fun sensorModeLabel(): String = head.sensorModeLabel
    override fun handGestureLabel(): String = if (camera.handDetected) "${camera.lastHandSide} ${camera.lastGestureLabel}".trim() else if (prefs.hands) "Searching…" else "OFF"
    override fun openInChrome(url: String) = runOnUiThread {
        if (!WebXrDiagnostics.openInNativeWebXrBrowser(this, url)) {
            Toast.makeText(this, "No external browser found", Toast.LENGTH_SHORT).show()
        }
    }
    override fun exit() = runOnUiThread(::finish)
    override fun onGl(block: () -> Unit) { glView.queueEvent(block) }

    // ---- Touch / Drag / Controller Input ----

    private var touching = false
    private var looking = false
    private var touchX = 0f
    private var touchY = 0f
    private var lookYaw = 0f
    private var lookPitch = 0f

    override fun onTouchEvent(e: MotionEvent): Boolean {
        val action = e.actionMasked
        val x = e.x
        val y = e.y
        post { s ->
            if (stereo) {
                if (action == MotionEvent.ACTION_DOWN) s.press()
                else if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL) s.release()
                return@post
            }
            when (action) {
                MotionEvent.ACTION_DOWN -> {
                    touching = true; touchX = x; touchY = y
                    aim(s)
                    // In 3D games (e.g. Kopa Katana), dragging directly swings the 3D sword!
                    looking = if (s.games3D.mode != VrGameMode.NONE) false else !s.press()
                }
                MotionEvent.ACTION_MOVE -> {
                    if (looking) {
                        lookYaw += (x - touchX) * MONO_FOV / height.coerceAtLeast(1)
                        lookPitch = (lookPitch + (y - touchY) * MONO_FOV / height.coerceAtLeast(1)).coerceIn(-80f, 80f)
                    }
                    touchX = x; touchY = y
                    aim(s)
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    aim(s)
                    s.release()
                    touching = false; looking = false
                }
            }
        }
        return true
    }

    override fun onGenericMotionEvent(e: MotionEvent): Boolean {
        if (e.actionMasked != MotionEvent.ACTION_SCROLL) return super.onGenericMotionEvent(e)
        post { it.onScroll(e.getAxisValue(MotionEvent.AXIS_HSCROLL), e.getAxisValue(MotionEvent.AXIS_VSCROLL)) }
        return true
    }

    @SuppressLint("RestrictedApi")
    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        val down = event.action == KeyEvent.ACTION_DOWN
        val gamepad = event.isFromSource(InputDevice.SOURCE_GAMEPAD)
        when (event.keyCode) {
            KeyEvent.KEYCODE_VOLUME_UP, KeyEvent.KEYCODE_BUTTON_A, KeyEvent.KEYCODE_HEADSETHOOK -> {
                if (!stereo && event.keyCode == KeyEvent.KEYCODE_VOLUME_UP) return super.dispatchKeyEvent(event)
                if (event.repeatCount == 0) post { if (down) it.press() else it.release() }
            }
            KeyEvent.KEYCODE_VOLUME_DOWN, KeyEvent.KEYCODE_BUTTON_START, KeyEvent.KEYCODE_BUTTON_Y -> {
                if (!stereo && event.keyCode == KeyEvent.KEYCODE_VOLUME_DOWN) return super.dispatchKeyEvent(event)
                if (down && event.repeatCount == 0) post { it.onHome() }
            }
            KeyEvent.KEYCODE_BUTTON_B -> if (down && event.repeatCount == 0) post { it.onBack() }
            KeyEvent.KEYCODE_BACK -> return super.dispatchKeyEvent(event)
            else -> {
                if (gamepad || event.isSystem) return super.dispatchKeyEvent(event)
                post { it.onKey(event.action, event.keyCode, event.metaState) }
            }
        }
        return true
    }

    // ---- OpenGL ES 3.0 Stereo & Mono Renderer ----

    private var width = 1
    private var height = 1
    private var lastFrame = 0L
    private var smoothedFrameMs = 16.6f
    private lateinit var lens: LensGeometry
    private lateinit var lensProgram: Program
    private var halfFxProgram: Program? = null
    private var bilateralProgram: Program? = null
    private var quadVbo = 0
    private var lensMesh = 0
    private var eyes: Target? = null
    private var monoSceneTarget: Target? = null
    private var halfFxTarget: Target? = null
    private val headM = FloatArray(16).also { Matrix.setIdentityM(it, 0) }
    private val sensorHeadM = FloatArray(16).also { Matrix.setIdentityM(it, 0) }
    private val touchOffsetM = FloatArray(16).also { Matrix.setIdentityM(it, 0) }
    private val view4 = FloatArray(16)
    private val proj = FloatArray(16)
    private val viewProj = FloatArray(16)
    private val tans = FloatArray(4)

    override fun onSurfaceCreated(gl: GL10?, config: EGLConfig?) {
        try {
            lensProgram = Program(Shaders.LENS_V, Shaders.LENS_F)
            halfFxProgram = runCatching { Program(Shaders.SCREEN_V, Shaders.HALFRES_FX_F) }.getOrNull()
            bilateralProgram = runCatching { Program(Shaders.SCREEN_V, Shaders.BILATERAL_COMP_F) }.getOrNull()
            quadVbo = Gl.buffer(floatArrayOf(-.5f, -.5f, .5f, -.5f, -.5f, .5f, .5f, .5f))
            scene = Scene(this, prefs, shell, thermal, room, this).also { s ->
                if (apps.isNotEmpty()) s.setApps(apps)
                // Measure real installed APK download size in MB for the live Performance HUD!
                val apkBytes = runCatching { java.io.File(applicationInfo.sourceDir).length() }.getOrDefault(0L)
                if (apkBytes > 0L) s.perfStats.apkDownloadMb = apkBytes / (1024f * 1024f)
                s.openInitialMode(intent.getStringExtra("open_mode"))
            }
            runOnUiThread(::applyCamera)
        } catch (t: Throwable) {
            Log.e("JIM-VR", "GL init failed", t)
            runOnUiThread {
                Toast.makeText(this, "OpenGL ES 3.0 error: ${t.message}", Toast.LENGTH_LONG).show()
                finish()
            }
        }
    }

    override fun onSurfaceChanged(gl: GL10?, w: Int, h: Int) {
        width = w.coerceAtLeast(1)
        height = h.coerceAtLeast(1)
        lensDirty = true
    }

    override fun onDrawFrame(gl: GL10?) {
        val s = scene ?: return
        val now = System.nanoTime()
        val dt = ((now - lastFrame) * 1e-9f).coerceIn(0.001f, 0.05f)
        lastFrame = now
        val frameMsNow = dt * 1000f
        smoothedFrameMs += (frameMsNow - smoothedFrameMs) * 0.12f
        statFrames++
        if (statSince == 0L) statSince = now
        if (now - statSince >= 1_000_000_000L) {
            currentFps = (statFrames * 1_000_000_000L / (now - statSince)).toInt().coerceIn(1, 120)
            statFrames = 0; statSince = now
        }
        s.perfStats.fps = currentFps
        s.perfStats.frameMs = smoothedFrameMs
        s.perfStats.beginFrame()

        // LIVE 360° PHONE MOTION TRACKING in BOTH Stereo VR AND Single Screen mode!
        val useSensor = head.available && (stereo || room.active || prefs.motionLook)
        if (useSensor) {
            head.read(sensorHeadM, rotation)
            if (stereo || room.active) {
                sensorHeadM.copyInto(headM)
                poses.add(android.os.SystemClock.elapsedRealtimeNanos() + HeadTracker.AHEAD_NANOS, headM)
            } else {
                // Single Screen: combine live 360° phone gyro/sensor motion WITH optional finger drag offset!
                Matrix.setRotateM(touchOffsetM, 0, lookYaw, 0f, 1f, 0f)
                Matrix.rotateM(touchOffsetM, 0, lookPitch, 1f, 0f, 0f)
                Matrix.multiplyMM(headM, 0, touchOffsetM, 0, sensorHeadM, 0)
            }
        } else if (!room.active) {
            Matrix.setRotateM(headM, 0, lookYaw, 0f, 1f, 0f)
            Matrix.rotateM(headM, 0, lookPitch, 1f, 0f, 0f)
        }
        s.environment.cameraPoses = if (stereo || room.active) poses else null
        if (!room.active) {
            s.environment.blitCamera(rotation)
            if (prefs.environment == Environment.CAMERA && !camera.previewActive) {
                synchronized(camera.lock) { camera.frame?.let(s.environment::uploadCamera) }
            }
        }
        s.environment.cameraWarp(headM)
        motion = max(head.turnRate, motion - dt * 2.5f)
        camera.handsPaused = s.lookTyping

        if (room.active) {
            runCatching {
                if (room.update(headM, rotation, width, height)) s.environment.paintRoom(room, if (room.fresh) motion else 99f)
                if (room.newFrame && prefs.hands && room.lens[0] > 0f) {
                    val flip = rotation == Surface.ROTATION_270
                    val paused = camera.handsPaused
                    var taken = false
                    if (s.environment.takeHands { camera.handBuffer(HAND_W, HAND_H).also { taken = it != null } })
                        camera.submitBuffer(HAND_W, HAND_H, room.lens, flip, !paused)
                    else if (taken) camera.submitBuffer(HAND_W, HAND_H, room.lens, flip, false)
                    if (!paused && camera.wantsHands()) s.environment.startHands(room, HAND_W, HAND_H, flip)
                }
            }.onFailure {
                room.pause()
                s.environment.dropRoom()
                runOnUiThread { roomOpened = false; applyCamera() }
            }
        }
        if (room.active && room.lockedHead(headM, poses, headLocked)) headLocked.copyInto(headM)

        s.setHead(room.position)
        if (stereo) s.setRay(-headM[8], -headM[9], -headM[10], true) else aim(s)
        s.pointWithHand(headM, dt, stereo, touching)
        s.update(dt)
        // Step 2: Update cached directional shadow map once per frame if camera moved past threshold
        s.prepareShadows()
        if (stereo) drawStereo(s) else drawMono(s)
        recordDemo(s)
    }

    private fun aim(s: Scene) {
        val t = tan(MONO_FOV / 2 * PI / 180).toFloat()
        val x = if (touching) (touchX / width * 2 - 1) * t * width / height else 0f
        val y = if (touching) (1 - touchY / height * 2) * t else 0f
        val n = hypot(hypot(x, y), 1f)
        fun axis(i: Int) = (headM[i] * x + headM[4 + i] * y - headM[8 + i]) / n
        s.setRay(axis(0), axis(1), axis(2), true)
    }

    private fun ensureHalfResTargets(w: Int, h: Int): Boolean {
        if (halfFxProgram == null || bilateralProgram == null) return false
        val rw = w.coerceIn(320, 1920)
        val rh = h.coerceIn(240, 1080)
        val hw = (rw / 2).coerceAtLeast(160)
        val hh = (rh / 2).coerceAtLeast(120)
        if (monoSceneTarget == null || monoSceneTarget!!.width != rw || monoSceneTarget!!.height != rh) {
            monoSceneTarget?.release()
            monoSceneTarget = Target(rw, rh, mipmaps = false, repeat = false, depth = true, depthTexture = true)
        }
        if (halfFxTarget == null || halfFxTarget!!.width != hw || halfFxTarget!!.height != hh) {
            halfFxTarget?.release()
            halfFxTarget = Target(hw, hh, mipmaps = false, repeat = false, depth = false)
        }
        return monoSceneTarget!!.depthTex != 0
    }

    private fun drawFullQuad() {
        glBindBuffer(GL_ARRAY_BUFFER, quadVbo)
        glEnableVertexAttribArray(0)
        glVertexAttribPointer(0, 2, GL_FLOAT, false, 0, 0)
        glDrawArrays(GL_TRIANGLE_STRIP, 0, 4)
    }

    private fun drawMono(s: Scene) {
        val t = tan(MONO_FOV / 2 * PI / 180).toFloat()
        val a = t * width / height
        // Step 4: Half-resolution depth-aware volumetric fog & emissive bloom pass when 3D Games/Coaster/Horror active!
        if (s.games3D.mode != VrGameMode.NONE && s.perfStats.optHalfResFogBloom && ensureHalfResTargets(width, height)) {
            val full = monoSceneTarget!!
            val half = halfFxTarget!!
            // 1. Render razor-sharp 3D world + depth into full-res target
            full.bind()
            drawEye(s, -a, -t, a, t, 0f, drawUi = false)
            // 2. Render soft volumetric fog + emissive bloom at HALF resolution (W/2 x H/2)
            half.bind()
            glDisable(GL_DEPTH_TEST)
            glDisable(GL_BLEND)
            val fx = halfFxProgram!!
            fx.use()
            Gl.bind(0, full.tex)
            Gl.bind(1, full.depthTex)
            glUniform1i(fx["uColor"], 0)
            glUniform1i(fx["uDepth"], 1)
            glUniform2f(fx["uInvSize"], 1f / full.width, 1f / full.height)
            val fog = s.games3D.currentFogColor()
            glUniform3f(fx["uFogCol"], fog[0], fog[1], fog[2])
            glUniform1f(fx["uFogStrength"], s.games3D.currentFogStrength())
            glUniform1f(fx["uBloomStrength"], 0.42f)
            drawFullQuad()
            // 3. Depth-aware bilateral upsample & composite onto screen, then draw razor-sharp UI panels on top!
            glBindFramebuffer(GL_FRAMEBUFFER, 0)
            glViewport(0, 0, width, height)
            val comp = bilateralProgram!!
            comp.use()
            Gl.bind(0, full.tex)
            Gl.bind(1, full.depthTex)
            Gl.bind(2, half.tex)
            glUniform1i(comp["uSharpColor"], 0)
            glUniform1i(comp["uSharpDepth"], 1)
            glUniform1i(comp["uHalfFx"], 2)
            glUniform2f(comp["uHalfInv"], 1f / half.width, 1f / half.height)
            glUniform3f(comp["uFogCol"], fog[0], fog[1], fog[2])
            drawFullQuad()
            // Overlay crisp VisionOS HUD panels cleanly above post-FX
            s.drawUiOnly(headM, viewProj)
        } else {
            glBindFramebuffer(GL_FRAMEBUFFER, 0)
            glViewport(0, 0, width, height)
            drawEye(s, -a, -t, a, t, 0f, drawUi = true)
        }
    }

    private fun drawStereo(s: Scene) {
        if (lensDirty) rebuildLens()
        val target = eyes ?: return
        val half = prefs.ipdMm / 2000f
        target.bind()
        val w = target.width / 2
        for (eye in 0..1) {
            glViewport(eye * w, 0, w, target.height)
            if (eye == 0) drawEye(s, -lens.outer, -lens.vertical, lens.inner, lens.vertical, -half, eyeIndex = 0)
            else drawEye(s, -lens.inner, -lens.vertical, lens.outer, lens.vertical, half, eyeIndex = 1)
        }
        glBindFramebuffer(GL_FRAMEBUFFER, 0)
        glViewport(0, 0, width, height)
        glDisable(GL_BLEND)
        glDisable(GL_DEPTH_TEST)
        glClearColor(0f, 0f, 0f, 1f)
        glClear(GL_COLOR_BUFFER_BIT)
        lensProgram.use()
        Gl.bind(0, target.tex)
        glUniform1i(lensProgram["uTex"], 0)
        glBindBuffer(GL_ARRAY_BUFFER, lensMesh)
        glEnableVertexAttribArray(0)
        glEnableVertexAttribArray(1)
        glVertexAttribPointer(0, 2, GL_FLOAT, false, 20, 0)
        glVertexAttribPointer(1, 3, GL_FLOAT, false, 20, 8)
        glDrawArrays(GL_TRIANGLES, 0, MESH * MESH * 6 * 2)
        glDisableVertexAttribArray(1)
    }

    private fun drawEye(s: Scene, l: Float, b: Float, r: Float, t: Float, eyeX: Float, drawUi: Boolean = true, eyeIndex: Int = 0) {
        tans[0] = l; tans[1] = b; tans[2] = r; tans[3] = t
        Matrix.frustumM(proj, 0, l * NEAR, r * NEAR, b * NEAR, t * NEAR, NEAR, 85f)
        Matrix.transposeM(view4, 0, headM, 0)
        // Add live 3D camera ride offset (e.g. Roller Coaster cart position along the 3D spline track!)
        val camOff = s.games3D.cameraOffset
        Matrix.translateM(
            view4, 0,
            -(room.position[0] + camOff[0]),
            -(room.position[1] + camOff[1]),
            -(room.position[2] + camOff[2]),
        )
        view4[12] -= eyeX
        Matrix.multiplyMM(viewProj, 0, proj, 0, view4, 0)
        s.draw(headM, viewProj, tans, drawUi, eyeIndex)
    }

    private var recorder: DemoRecorder? = null
    private var demoFailed = false
    private var demoLast = 0L

    private fun recordDemo(s: Scene) {
        if (!prefs.demo || !started) return stopDemo()
        if (recorder == null && !demoFailed) {
            recorder = DemoRecorder.start(this)
            if (recorder == null) { demoFailed = true; s.toast("Recording unavailable on this GPU") }
        }
        val r = recorder ?: return
        val now = System.nanoTime()
        if (now - demoLast < 1_000_000_000L / DemoRecorder.FPS - 3_000_000L) return
        demoLast = now
        val ok = r.frame(now) {
            glBindFramebuffer(GL_FRAMEBUFFER, 0)
            glViewport(0, 0, DemoRecorder.WIDTH, DemoRecorder.HEIGHT)
            val ty = tan(35.0 * PI / 180.0).toFloat()
            val tx = ty * 16f / 9f
            drawEye(s, -tx, -ty, tx, ty, 0f)
        }
        if (!ok) { stopDemo(); demoFailed = true }
    }

    private fun stopDemo() {
        val r = recorder ?: return
        recorder = null
        r.stop()
    }

    private fun rebuildLens() {
        lensDirty = false
        val metrics = resources.displayMetrics
        val w = width / metrics.xdpi.coerceAtLeast(160f) * 0.0254f
        val h = height / metrics.ydpi.coerceAtLeast(160f) * 0.0254f
        lens = LensGeometry(w, h, prefs.ipdMm / 1000f, prefs.lensMm / 1000f, prefs.distortion / 100f)

        val data = FloatArray(MESH * MESH * 6 * 2 * 5)
        val uv = FloatArray(2)
        var n = 0
        for (eye in 0..1) for (j in 0 until MESH) for (i in 0 until MESH)
            for ((di, dj) in CORNERS) {
                val u = (i + di) / MESH.toFloat()
                val v = (j + dj) / MESH.toFloat()
                lens.leftEyeUv(u, v, uv)
                data[n++] = if (eye == 0) u - 1f else 1f - u
                data[n++] = v * 2f - 1f
                data[n++] = if (eye == 0) uv[0] else 1f - uv[0]
                data[n++] = uv[1]
                data[n++] = eye.toFloat()
            }
        if (lensMesh != 0) glDeleteBuffers(1, intArrayOf(lensMesh), 0)
        lensMesh = Gl.buffer(data)

        // Stereo FBO WITH 16-bit depth renderbuffer scaled by user QualityTier (Low/Medium/High/Ultra)!
        val tier = QualityTier.fromIndex(prefs.qualityTier)
        val eyeW = StereoVideoMath.computeEyeWidth(width, tier)
        val eyeH = StereoVideoMath.computeEyeHeight(height, tier)
        if (eyes == null || eyes!!.width != eyeW * 2 || eyes!!.height != eyeH) {
            eyes?.release()
            eyes = Target(eyeW * 2, eyeH, mipmaps = false, repeat = false, depth = true)
        }
    }

    /** Crash-proof EGLConfigChooser: RGBA8888 + Depth16 + Recordable -> fallback without Recordable -> fallback minimal. */
    private object SafeEglConfigChooser : GLSurfaceView.EGLConfigChooser {
        private const val RECORDABLE = 0x3142

        override fun chooseConfig(egl: EGL10, display: EGLDisplay): EGLConfig {
            return pick(egl, display, recordable = true, depth = 16)
                ?: pick(egl, display, recordable = false, depth = 16)
                ?: pick(egl, display, recordable = false, depth = 0)
                ?: error("No compatible OpenGL ES 3.0 EGLConfig found")
        }

        private fun pick(egl: EGL10, display: EGLDisplay, recordable: Boolean, depth: Int): EGLConfig? {
            val attrs = mutableListOf(
                EGL10.EGL_RED_SIZE, 8,
                EGL10.EGL_GREEN_SIZE, 8,
                EGL10.EGL_BLUE_SIZE, 8,
                EGL10.EGL_ALPHA_SIZE, 8,
                EGL10.EGL_DEPTH_SIZE, depth,
                EGL10.EGL_RENDERABLE_TYPE, 0x0040, // EGL_OPENGL_ES3_BIT
            )
            if (recordable) { attrs += RECORDABLE; attrs += 1 }
            attrs += EGL10.EGL_NONE
            val arr = attrs.toIntArray()
            val out = arrayOfNulls<EGLConfig>(1)
            val n = IntArray(1)
            return if (egl.eglChooseConfig(display, arr, out, 1, n) && n[0] > 0) out[0] else null
        }
    }

    companion object {
        private const val NEAR = 0.05f
        private const val MONO_FOV = 68f
        private const val MESH = 24
        private const val HAND_W = 480
        private const val HAND_H = 360
        private val CORNERS = arrayOf(0 to 0, 1 to 0, 0 to 1, 1 to 0, 1 to 1, 0 to 1)
    }
}
