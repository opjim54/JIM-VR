package com.jimvr.xr

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Color
import android.graphics.SurfaceTexture
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.Surface
import android.view.ViewGroup
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.FrameLayout
import java.util.concurrent.atomic.AtomicBoolean

/**
 * ZERO-SHIZUKU Interactive 3D Spatial YouTube & Web Browser Window!
 * Renders a live Android WebView straight onto a floating 3D Window3D SurfaceTexture,
 * forwarding 3D hand pinch, gaze click, drag scroll, and floating keyboard input directly.
 */
class WebWindow3D(
    private val context: Context,
    private val hostContainer: FrameLayout,
    initialUrl: String,
    private val labelTitle: String,
) : Window3D() {
    private val st = SurfaceTexture(tex)
    private val surface = Surface(st)
    private val frameReady = AtomicBoolean()
    private val main = Handler(Looper.getMainLooper())
    @Volatile private var webView: WebView? = null
    @Volatile var currentUrl: String = initialUrl
        private set
    private var lastDrawMs = 0L
    private var downTime = 0L
    private var startX = 0f
    private var startY = 0f
    private var lastX = 0f
    private var lastY = 0f
    private var dragging = false

    override val title: String get() = labelTitle

    private val drawPump = object : Runnable {
        override fun run() {
            if (closed) return
            val wv = webView ?: return
            if (surface.isValid) {
                runCatching {
                    val canvas = surface.lockHardwareCanvas()
                    try {
                        canvas.drawColor(Color.WHITE)
                        wv.draw(canvas)
                    } finally {
                        surface.unlockCanvasAndPost(canvas)
                    }
                    frameReady.set(true)
                }.onFailure {
                    runCatching {
                        val canvas = surface.lockCanvas(null)
                        try {
                            canvas.drawColor(Color.WHITE)
                            wv.draw(canvas)
                        } finally {
                            surface.unlockCanvasAndPost(canvas)
                        }
                        frameReady.set(true)
                    }
                }
            }
            main.postDelayed(this, 36L) // ~28 fps silky live WebView & YouTube playback!
        }
    }

    init {
        pixelW = 1080
        pixelH = 680
        st.setDefaultBufferSize(pixelW, pixelH)
        st.setOnFrameAvailableListener { frameReady.set(true) }
        createWebView(initialUrl)
    }

    @SuppressLint("SetJavaScriptEnabled")
    private fun createWebView(url: String) {
        main.post {
            if (closed) return@post
            val wv = WebView(context).apply {
                layoutParams = ViewGroup.LayoutParams(pixelW, pixelH)
                setBackgroundColor(Color.BLACK)
                settings.javaScriptEnabled = true
                settings.domStorageEnabled = true
                settings.mediaPlaybackRequiresUserGesture = false
                settings.loadWithOverviewMode = true
                settings.useWideViewPort = true
                settings.userAgentString =
                    "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Mobile Safari/537.36"
                webChromeClient = WebChromeClient()
                webViewClient = object : WebViewClient() {
                    override fun shouldOverrideUrlLoading(view: WebView?, request: WebResourceRequest?): Boolean {
                        val u = request?.url?.toString() ?: return false
                        return !(u.startsWith("https://") || u.startsWith("http://"))
                    }

                    override fun onPageFinished(view: WebView?, finishedUrl: String?) {
                        if (!finishedUrl.isNullOrBlank()) currentUrl = finishedUrl
                    }
                }
                loadUrl(url)
            }
            hostContainer.addView(wv)
            wv.measure(
                android.view.View.MeasureSpec.makeMeasureSpec(pixelW, android.view.View.MeasureSpec.EXACTLY),
                android.view.View.MeasureSpec.makeMeasureSpec(pixelH, android.view.View.MeasureSpec.EXACTLY),
            )
            wv.layout(0, 0, pixelW, pixelH)
            webView = wv
            main.postDelayed(drawPump, 60L)
        }
    }

    fun loadUrl(url: String) {
        val norm = when {
            url.startsWith("http://") || url.startsWith("https://") -> url
            url.contains(".") && !url.contains(" ") -> "https://$url"
            else -> "https://www.google.com/search?q=${android.net.Uri.encode(url)}"
        }
        currentUrl = norm
        main.post { webView?.loadUrl(norm) }
    }

    fun goBack() = main.post { webView?.let { if (it.canGoBack()) it.goBack() } }
    fun reload() = main.post { webView?.reload() }

    fun sendKey(keyCode: Int, metaState: Int) {
        main.post {
            val wv = webView ?: return@post
            val now = SystemClock.uptimeMillis()
            wv.dispatchKeyEvent(KeyEvent(now, now, KeyEvent.ACTION_DOWN, keyCode, 0, metaState))
            wv.dispatchKeyEvent(KeyEvent(now, now, KeyEvent.ACTION_UP, keyCode, 0, metaState))
        }
    }

    override fun updateTexture() {
        if (frameReady.getAndSet(false)) {
            runCatching {
                st.updateTexImage()
                st.getTransformMatrix(texMatrix)
                hasFrame = true
                lastDrawMs = SystemClock.uptimeMillis()
            }
        }
    }

    override fun resizeTo(widthM: Float, heightM: Float) {
        val w = pixelsFor(widthM).coerceIn(540, 1440)
        val h = pixelsFor(heightM).coerceIn(480, 1280)
        if (w == pixelW && h == pixelH) return
        pixelW = w; pixelH = h
        st.setDefaultBufferSize(pixelW, pixelH)
        main.post {
            webView?.let { wv ->
                wv.layoutParams = ViewGroup.LayoutParams(pixelW, pixelH)
                wv.measure(
                    android.view.View.MeasureSpec.makeMeasureSpec(pixelW, android.view.View.MeasureSpec.EXACTLY),
                    android.view.View.MeasureSpec.makeMeasureSpec(pixelH, android.view.View.MeasureSpec.EXACTLY),
                )
                wv.layout(0, 0, pixelW, pixelH)
            }
        }
    }

    override fun flip(force: Boolean): Boolean {
        pixelW = pixelH.also { pixelH = pixelW }
        st.setDefaultBufferSize(pixelW, pixelH)
        main.post {
            webView?.let { wv ->
                wv.layoutParams = ViewGroup.LayoutParams(pixelW, pixelH)
                wv.measure(
                    android.view.View.MeasureSpec.makeMeasureSpec(pixelW, android.view.View.MeasureSpec.EXACTLY),
                    android.view.View.MeasureSpec.makeMeasureSpec(pixelH, android.view.View.MeasureSpec.EXACTLY),
                )
                wv.layout(0, 0, pixelW, pixelH)
            }
        }
        return true
    }

    override fun touchDown(u: Float, v: Float, hand: Boolean) {
        downTime = SystemClock.uptimeMillis()
        startX = (u * pixelW).coerceIn(0f, pixelW - 1f)
        startY = (v * pixelH).coerceIn(0f, pixelH - 1f)
        lastX = startX; lastY = startY; dragging = false
        dispatchTouch(MotionEvent.ACTION_DOWN, startX, startY)
    }

    override fun touchMove(u: Float, v: Float) {
        val x = (u * pixelW).coerceIn(0f, pixelW - 1f)
        val y = (v * pixelH).coerceIn(0f, pixelH - 1f)
        if (!dragging && kotlin.math.hypot(x - startX, y - startY) < 18f) return
        dragging = true; lastX = x; lastY = y
        dispatchTouch(MotionEvent.ACTION_MOVE, x, y)
    }

    override fun touchUp() {
        dispatchTouch(MotionEvent.ACTION_UP, if (dragging) lastX else startX, if (dragging) lastY else startY)
    }

    override fun scroll(u: Float, v: Float, h: Float, amount: Float) {
        main.post { webView?.scrollBy(0, (-amount * 140f).toInt()) }
    }

    private fun dispatchTouch(action: Int, x: Float, y: Float) {
        val dt = downTime
        main.post {
            val wv = webView ?: return@post
            val ev = MotionEvent.obtain(dt, SystemClock.uptimeMillis(), action, x, y, 0)
            wv.dispatchTouchEvent(ev)
            ev.recycle()
        }
    }

    override fun releaseTexture() {
        closed = true
        main.removeCallbacks(drawPump)
        val wv = webView
        webView = null
        main.post {
            if (wv != null) {
                runCatching { hostContainer.removeView(wv) }
                runCatching { wv.onPause(); wv.destroy() }
            }
        }
        runCatching { surface.release() }
        runCatching { st.release() }
        super.releaseTexture()
    }
}
