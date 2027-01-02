package com.jimvr.xr

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Rect
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.util.Log
import android.util.Size
import android.view.Surface
import androidx.activity.ComponentActivity
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.core.SurfaceRequest
import androidx.camera.core.UseCase
import androidx.camera.core.resolutionselector.AspectRatioStrategy
import androidx.camera.core.resolutionselector.ResolutionSelector
import androidx.camera.core.resolutionselector.ResolutionStrategy
import androidx.camera.lifecycle.ProcessCameraProvider
import com.google.mediapipe.framework.image.BitmapImageBuilder
import com.google.mediapipe.tasks.core.BaseOptions
import com.google.mediapipe.tasks.core.Delegate
import com.google.mediapipe.tasks.vision.core.RunningMode
import com.google.mediapipe.tasks.vision.handlandmarker.HandLandmarker
import com.google.mediapipe.tasks.vision.handlandmarker.HandLandmarkerResult
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.math.hypot
import kotlin.math.sqrt

/**
 * Rear camera passthrough & crash-guarded MediaPipe bare-hand tracker (API 26-36 safe).
 * Uses a persistent NativeCrashGuard flag so any native GPU driver failure cleanly switches to CPU XNNPACK.
 */
class CameraFeed(
    private val activity: ComponentActivity,
    private val pinch: PinchDetector,
    private val onFrame: () -> Unit,
    private val onError: (String) -> Unit,
) {
    private val busy = AtomicBoolean()
    @Volatile var handsPaused = false
    @Volatile var lastHandLatencyMs = 0
    @Volatile var handDetected = false
    @Volatile var useFrontCamera = false
    @Volatile var allowLeftHand = true
    @Volatile var allowRightHand = true
    @Volatile var gesturesEnabled = true
    @Volatile var sensitivity = 1.0f
    @Volatile var lastGestureLabel = "None"
    @Volatile var lastHandSide = ""

    private val worker = Executors.newSingleThreadExecutor()
    private var provider: ProcessCameraProvider? = null
    private var passthrough = false
    private var hands = false
    private var boundFront = false
    private var analysis: ImageAnalysis? = null
    private var preview: Preview? = null

    @Volatile var previewHost: PreviewHost? = null
    @Volatile var previewActive = false; private set

    interface PreviewHost {
        val previewSupported: Boolean
        fun openCameraSurface(width: Int, height: Int, ready: (Surface?) -> Unit)
        fun closeCameraSurface(surface: Surface)
    }

    private var activeSurface: Surface? = null
    private var activePreview: Preview? = null
    @Volatile private var generation = 0
    private val main = Handler(Looper.getMainLooper())
    private val mainExec = Compat.mainExecutor(activity)

    private val fallbackCheck = Runnable {
        if (preview != null && !previewActive) fallback()
    }

    val lock = Any()
    var frame: Bitmap? = null; private set

    private var landmarker: HandLandmarker? = null
    private var small: Bitmap? = null
    private var lastDetect = 0L
    @Volatile private var lastHand = 0L
    private var external: Bitmap? = null
    private var handBitmap: Bitmap? = null
    private var handsFailed = false
    private val paint = Paint(Paint.FILTER_BITMAP_FLAG)

    fun configure(passthrough: Boolean, hands: Boolean, frontCamera: Boolean = useFrontCamera) {
        val wantFront = !passthrough && frontCamera
        if (passthrough == this.passthrough && hands == this.hands && wantFront == this.boundFront) return
        this.passthrough = passthrough
        this.hands = hands
        this.useFrontCamera = frontCamera
        this.boundFront = wantFront
        if (!passthrough && !hands) {
            unbind()
            lastGestureLabel = "None"
            lastHandSide = ""
            runCatching { worker.execute { pinch.reset() } }
            return
        }
        val future = ProcessCameraProvider.getInstance(activity)
        future.addListener({
            try {
                provider = future.get()
                bind()
            } catch (e: Throwable) {
                Log.e("JIM-VR", "camera", e)
                onError("Camera unavailable — gaze & touch active")
            }
        }, mainExec)
    }

    fun onRotation(rotation: Int) {
        analysis?.targetRotation = rotation
        preview?.targetRotation = rotation
    }

    fun close() {
        unbind()
        runCatching {
            worker.execute {
                runCatching { landmarker?.close() }
                landmarker = null
            }
        }
        worker.shutdown()
    }

    private fun unbind() {
        val oldPreview = preview
        preview = null
        analysis = null
        activeSurface = null
        activePreview = null
        previewActive = false
        generation++
        main.removeCallbacks(fallbackCheck)
        synchronized(lock) { frame = null }
        oldPreview?.setSurfaceProvider(null)
        runCatching { provider?.unbindAll() }
    }

    private fun bind() {
        val p = provider ?: return
        val pass = passthrough
        val hnd = hands
        unbind()
        if (!pass && !hnd) return
        val host = previewHost
        if (pass && host != null && host.previewSupported) {
            bindGpu(p, host, hnd)
        } else {
            bindBitmap(p, pass, hnd)
        }
    }

    private fun bindGpu(p: ProcessCameraProvider, host: PreviewHost, hands: Boolean) {
        val rotation = Compat.displayRotation(activity)
        val preview = Preview.Builder()
            .setResolutionSelector(
                ResolutionSelector.Builder()
                    .setAspectRatioStrategy(AspectRatioStrategy.RATIO_4_3_FALLBACK_AUTO_STRATEGY)
                    .setResolutionStrategy(ResolutionStrategy(Size(1280, 960), ResolutionStrategy.FALLBACK_RULE_CLOSEST_HIGHER_THEN_LOWER))
                    .build(),
            )
            .setTargetRotation(rotation)
            .build()
        this.preview = preview
        preview.setSurfaceProvider(mainExec) { request -> onPreviewRequest(preview, request) }
        val useCases = ArrayList<UseCase>()
        useCases.add(preview)
        if (hands) {
            val handAnalysis = ImageAnalysis.Builder()
                .setOutputImageFormat(ImageAnalysis.OUTPUT_IMAGE_FORMAT_RGBA_8888)
                .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                .setResolutionSelector(
                    ResolutionSelector.Builder()
                        .setAspectRatioStrategy(AspectRatioStrategy.RATIO_4_3_FALLBACK_AUTO_STRATEGY)
                        .setResolutionStrategy(ResolutionStrategy(Size(640, 480), ResolutionStrategy.FALLBACK_RULE_CLOSEST_HIGHER_THEN_LOWER))
                        .build(),
                )
                .setTargetRotation(rotation)
                .build()
            val gen = generation
            handAnalysis.setAnalyzer(worker) { image ->
                image.use {
                    if (gen != generation || handsPaused || !due()) return@use
                    val f = upright(it) ?: return@use
                    detect(f) { x, y, out, i ->
                        out[i] = (x * 2 - 1) * Environment.CAM_TAN_X
                        out[i + 1] = (1 - y * 2) * Environment.CAM_TAN_Y
                    }
                }
            }
            this.analysis = handAnalysis
            useCases.add(handAnalysis)
        }
        try {
            p.bindToLifecycle(activity, CameraSelector.DEFAULT_BACK_CAMERA, *useCases.toTypedArray())
        } catch (e: Throwable) {
            Log.w("JIM-VR", "GPU camera preview fallback", e)
            unbind()
            bindBitmap(p, true, hands)
        }
    }

    private fun fallback() {
        val p = provider ?: return
        main.removeCallbacks(fallbackCheck)
        val pass = passthrough
        val hnd = hands
        unbind()
        if (!pass && !hnd) return
        try {
            bindBitmap(p, pass, hnd)
        } catch (e: Throwable) {
            Log.e("JIM-VR", "camera fallback", e)
            onError("Camera unavailable")
        }
    }

    private fun onPreviewRequest(p: Preview, request: SurfaceRequest) {
        main.removeCallbacks(fallbackCheck)
        val host = previewHost
        if (host == null || !host.previewSupported || p !== preview) {
            request.willNotProvideSurface()
            return
        }
        host.openCameraSurface(request.resolution.width, request.resolution.height) { surface ->
            if (p !== preview) {
                surface?.let(host::closeCameraSurface)
                request.willNotProvideSurface()
            } else if (surface == null) {
                request.willNotProvideSurface()
                fallback()
            } else {
                main.removeCallbacks(fallbackCheck)
                activeSurface = surface
                activePreview = p
                previewActive = true
                request.provideSurface(surface, mainExec) { result ->
                    if (activeSurface === surface) {
                        activeSurface = null
                        activePreview = null
                        previewActive = false
                    }
                    host.closeCameraSurface(surface)
                    if (p === preview && result.resultCode != SurfaceRequest.Result.RESULT_SURFACE_USED_SUCCESSFULLY) {
                        main.removeCallbacks(fallbackCheck)
                        main.postDelayed(fallbackCheck, 1500L)
                    }
                }
            }
        }
    }

    private fun upright(image: ImageProxy): Bitmap? {
        val source = try { image.toBitmap() } catch (_: Throwable) { return null }
        val rot = image.imageInfo.rotationDegrees
        val sideways = rot % 180 != 0
        val w = if (sideways) source.height else source.width
        val h = if (sideways) source.width else source.height
        val target = handBitmap?.takeIf { it.width == w && it.height == h }
            ?: Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888).also { handBitmap = it }
        val m = Matrix().apply {
            postTranslate(-source.width / 2f, -source.height / 2f)
            postRotate(rot.toFloat())
            postTranslate(w / 2f, h / 2f)
        }
        Canvas(target).drawBitmap(source, m, null)
        source.recycle()
        return target
    }

    private fun bindBitmap(p: ProcessCameraProvider, passthrough: Boolean, hands: Boolean) {
        val size = if (passthrough) Size(1280, 960) else Size(640, 480)
        val analysis = ImageAnalysis.Builder()
            .setOutputImageFormat(ImageAnalysis.OUTPUT_IMAGE_FORMAT_RGBA_8888)
            .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
            .setResolutionSelector(
                ResolutionSelector.Builder()
                    .setAspectRatioStrategy(AspectRatioStrategy.RATIO_4_3_FALLBACK_AUTO_STRATEGY)
                    .setResolutionStrategy(ResolutionStrategy(size, ResolutionStrategy.FALLBACK_RULE_CLOSEST_HIGHER_THEN_LOWER))
                    .build(),
            )
            .setTargetRotation(Compat.displayRotation(activity))
            .build()
        this.analysis = analysis
        val gen = generation
        analysis.setAnalyzer(worker) { image ->
            image.use {
                if (gen != generation) return@use
                store(it)
                if (passthrough) onFrame()
                if (hands && !handsPaused && due()) frame?.let { f ->
                    detect(f) { x, y, out, i ->
                        out[i] = (x * 2 - 1) * Environment.CAM_TAN_X
                        out[i + 1] = (1 - y * 2) * Environment.CAM_TAN_Y
                    }
                }
            }
        }
        val selector = if (boundFront) CameraSelector.DEFAULT_FRONT_CAMERA else CameraSelector.DEFAULT_BACK_CAMERA
        runCatching { p.bindToLifecycle(activity, selector, analysis) }
            .onFailure {
                Log.w("JIM-VR", "Preferred camera failed, falling back to back camera", it)
                runCatching { p.bindToLifecycle(activity, CameraSelector.DEFAULT_BACK_CAMERA, analysis) }
                    .onFailure { e -> Log.e("JIM-VR", "bindBitmap", e) }
            }
    }

    private fun store(image: ImageProxy) {
        val source = runCatching { image.toBitmap() }.getOrNull() ?: return
        val rot = image.imageInfo.rotationDegrees
        val sideways = rot % 180 != 0
        val w = if (sideways) source.height else source.width
        val h = if (sideways) source.width else source.height
        synchronized(lock) {
            val target = frame?.takeIf { it.width == w && it.height == h }
                ?: Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888).also { frame = it }
            val m = Matrix().apply {
                postTranslate(-source.width / 2f, -source.height / 2f)
                postRotate(rot.toFloat())
                postTranslate(w / 2f, h / 2f)
            }
            Canvas(target).drawBitmap(source, m, null)
        }
        source.recycle()
    }

    private fun due(): Boolean {
        val now = SystemClock.uptimeMillis()
        val idle = now - lastHand
        return now - lastDetect >= if (idle < 1500) 28 else if (idle < 4000) 55 else 120
    }

    private var handPixels: java.nio.ByteBuffer? = null
    fun wantsHands(): Boolean = due() && !busy.get()

    fun handBuffer(w: Int, h: Int): java.nio.ByteBuffer? {
        if (!due() || !busy.compareAndSet(false, true)) return null
        return handPixels?.takeIf { it.capacity() == w * h * 4 }
            ?: java.nio.ByteBuffer.allocateDirect(w * h * 4).also { handPixels = it }
    }

    fun submitBuffer(w: Int, h: Int, lens: FloatArray, flip: Boolean, filled: Boolean) {
        if (!filled) return busy.set(false)
        val l = lens.copyOf()
        val ok = runCatching {
            worker.execute {
                try {
                    if (handsPaused) {
                        pinch.lost()
                        return@execute
                    }
                    val bitmap = external?.takeIf { it.width == w && it.height == h }
                        ?: Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888).also { external = it }
                    handPixels!!.rewind()
                    bitmap.copyPixelsFromBuffer(handPixels!!)
                    detect(bitmap) { x, y, out, i ->
                        val u = if (flip) 1 - x else x
                        val v = if (flip) 1 - y else y
                        val s = if (flip) -1f else 1f
                        out[i] = s * (u - l[2]) / l[0]
                        out[i + 1] = s * (l[3] - v) / l[1]
                    }
                } catch (_: Throwable) {
                } finally {
                    busy.set(false)
                }
            }
        }.isSuccess
        if (!ok) busy.set(false)
    }

    fun handsStopped() {
        handDetected = false
        runCatching { worker.execute { pinch.reset() } }
    }

    private fun detect(source: Bitmap, project: (Float, Float, FloatArray, Int) -> Unit) {
        val t0 = SystemClock.uptimeMillis()
        lastDetect = t0
        if (handsFailed) return
        val target = if (source.width <= DETECT_W) source else
            (small ?: Bitmap.createBitmap(DETECT_W, DETECT_H, Bitmap.Config.ARGB_8888).also { small = it }).also {
                Canvas(it).drawBitmap(source, null, Rect(0, 0, DETECT_W, DETECT_H), paint)
            }
        try {
            val detector = landmarker ?: create().also { landmarker = it }
            val res = detector.detectForVideo(BitmapImageBuilder(target).build(), t0)
            lastHandLatencyMs = (SystemClock.uptimeMillis() - t0).toInt().coerceIn(1, 250)
            handle(res, project)
        } catch (e: Throwable) {
            Log.e("JIM-VR", "hand tracking error", e)
            handsFailed = true
            handDetected = false
            onError("Hand tracking fallback active — use gaze or touch")
        }
    }

    private fun handle(result: HandLandmarkerResult, project: (Float, Float, FloatArray, Int) -> Unit) {
        val hand = result.landmarks().firstOrNull()
        val world = result.worldLandmarks().firstOrNull()
        if (hand == null || world == null) {
            handDetected = false
            lastGestureLabel = "None"
            lastHandSide = ""
            return pinch.lost()
        }
        @Suppress("DEPRECATION")
        val label = result.handednesses().firstOrNull()?.firstOrNull()?.categoryName() ?: ""
        if ((label == "Left" && !allowLeftHand) || (label == "Right" && !allowRightHand)) {
            handDetected = false
            lastGestureLabel = "Filtered"
            return pinch.lost()
        }
        handDetected = true
        lastHandSide = label
        fun distance(a: Int, b: Int) = sqrt(
            (world[a].x() - world[b].x()).let { it * it } +
                (world[a].y() - world[b].y()).let { it * it } +
                (world[a].z() - world[b].z()).let { it * it },
        )
        val palmScale = distance(0, 9).coerceAtLeast(0.01f)
        val gap = (distance(4, 8) / palmScale) / sensitivity.coerceIn(0.5f, 1.5f)
        if (gesturesEnabled) {
            fun ext(tip: Int, pip: Int) = distance(0, tip) > distance(0, pip) * 1.12f
            val idxExt = ext(8, 6); val midExt = ext(12, 10); val rngExt = ext(16, 14); val pnkExt = ext(20, 18)
            val thbExt = distance(4, 17) > palmScale * 0.95f
            lastGestureLabel = when {
                gap < 0.36f -> "Pinch"
                idxExt && midExt && rngExt && pnkExt -> "Open Palm"
                !idxExt && !midExt && !rngExt && !pnkExt && thbExt -> "Thumbs Up"
                idxExt && !midExt && !rngExt && !pnkExt -> "Pointing"
                !idxExt && !midExt && !rngExt && !pnkExt -> "Fist / Grab"
                else -> "Tracking"
            }
        } else {
            lastGestureLabel = "OFF"
        }
        lastHand = SystemClock.uptimeMillis()
        val tips = FloatArray(10)
        for ((i, joint) in TIPS.withIndex()) {
            val rawX = if (boundFront) 1f - hand[joint].x() else hand[joint].x()
            project(rawX, hand[joint].y(), tips, i * 2)
        }
        var real = 0f
        var seen = 0f
        val a = FloatArray(2)
        val b = FloatArray(2)
        for ((p, q) in PALM) {
            real += hypot(world[p].x() - world[q].x(), world[p].y() - world[q].y())
            project(hand[p].x(), hand[p].y(), a, 0)
            project(hand[q].x(), hand[q].y(), b, 0)
            seen += hypot(a[0] - b[0], a[1] - b[1])
        }
        val w0 = FloatArray(2); project(hand[0].x(), hand[0].y(), w0, 0)
        project(hand[5].x(), hand[5].y(), a, 0)
        project(hand[17].x(), hand[17].y(), b, 0)
        val ax = a[0] - w0[0]; val ay = a[1] - w0[1]; val bx = b[0] - w0[0]; val by = b[1] - w0[1]
        val turn = (ax * by - ay * bx) / (hypot(ax, ay) * hypot(bx, by)).coerceAtLeast(1e-5f)
        val palm = when (label) { "Left" -> turn; "Right" -> -turn; else -> 0f }
        pinch.update(tips, gap, real / seen.coerceAtLeast(0.01f), palm)
    }

    private fun create(): HandLandmarker {
        fun build(delegate: Delegate) = HandLandmarker.createFromOptions(
            activity.applicationContext,
            HandLandmarker.HandLandmarkerOptions.builder()
                .setBaseOptions(BaseOptions.builder().setModelAssetPath("hand_landmarker.task").setDelegate(delegate).build())
                .setRunningMode(RunningMode.VIDEO)
                .setNumHands(1)
                .setMinHandDetectionConfidence(0.4f)
                .setMinHandPresenceConfidence(0.35f)
                .setMinTrackingConfidence(0.35f)
                .build(),
        )
        // NativeCrashGuard: if Delegate.GPU previously crashed the native process, stick with CPU XNNPACK
        val guard = activity.applicationContext.getSharedPreferences("jimvr_mp_guard", Context.MODE_PRIVATE)
        val skipGpu = guard.getBoolean("gpu_crash", false)
        if (!skipGpu) {
            guard.edit().putBoolean("gpu_crash", true).commit()
            try {
                val gpu = build(Delegate.GPU)
                guard.edit().putBoolean("gpu_crash", false).commit()
                return gpu
            } catch (e: Throwable) {
                Log.w("JIM-VR", "MediaPipe GPU fallback to CPU", e)
            }
        }
        return build(Delegate.CPU)
    }

    private companion object {
        const val DETECT_W = 640
        const val DETECT_H = 480
        val TIPS = intArrayOf(4, 8, 12, 16, 20)
        val PALM = listOf(0 to 5, 0 to 17, 5 to 17, 0 to 9)
    }
}
