package com.example.engine

import android.graphics.SurfaceTexture
import android.opengl.EGL14
import android.opengl.EGLConfig
import android.opengl.EGLContext
import android.opengl.EGLDisplay
import android.opengl.EGLExt
import android.opengl.EGLSurface
import android.opengl.GLES11Ext
import android.opengl.GLES20
import android.os.Handler
import android.os.HandlerThread
import android.view.Surface
import com.example.core.RecordingMode
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer

/**
 * Offscreen EGL14 + OpenGL ES 2.0 Surface transcoder that sits between MediaProjection's
 * VirtualDisplay and MediaRecorder's encoder Surface. Performs crisp GPU-accelerated cropping
 * for Single-Eye, Landscape 16:9, SBS Stereo, Full Workspace, and Upright 9:16 social clips
 * with zero black borders, zero distortion, and zero upside-down output.
 */
class ProjectionSurfaceTranscoder(
    private val inputWidth: Int,
    private val inputHeight: Int,
    private val outputWidth: Int,
    private val outputHeight: Int,
    private val outputSurface: Surface,
    private val mode: RecordingMode,
) {
    private var thread: HandlerThread? = null
    private var handler: Handler? = null
    private var eglDisplay: EGLDisplay = EGL14.EGL_NO_DISPLAY
    private var eglContext: EGLContext = EGL14.EGL_NO_CONTEXT
    private var eglSurface: EGLSurface = EGL14.EGL_NO_SURFACE
    private var oesTextureId = 0
    private var program = 0
    private var inputSurfaceTexture: SurfaceTexture? = null
    var inputSurface: Surface? = null
        private set

    private val texMatrix = FloatArray(16)
    private var frameListenerActive = false

    fun start(): Boolean {
        val t = HandlerThread("vr-rec-gl").also { it.start(); thread = it }
        val h = Handler(t.looper)
        handler = h
        var ok = false
        val latch = java.util.concurrent.CountDownLatch(1)
        h.post {
            ok = runCatching { initGl() }.getOrDefault(false)
            latch.countDown()
        }
        latch.await()
        if (!ok) stop()
        return ok
    }

    private fun initGl(): Boolean {
        eglDisplay = EGL14.eglGetDisplay(EGL14.EGL_DEFAULT_DISPLAY)
        if (eglDisplay == EGL14.EGL_NO_DISPLAY) return false
        val vers = IntArray(2)
        if (!EGL14.eglInitialize(eglDisplay, vers, 0, vers, 1)) return false

        val configAttribs = intArrayOf(
            EGL14.EGL_RED_SIZE, 8,
            EGL14.EGL_GREEN_SIZE, 8,
            EGL14.EGL_BLUE_SIZE, 8,
            EGL14.EGL_ALPHA_SIZE, 8,
            EGL14.EGL_RENDERABLE_TYPE, EGL14.EGL_OPENGL_ES2_BIT,
            EGLExt.EGL_RECORDABLE_ANDROID, 1,
            EGL14.EGL_NONE,
        )
        val configs = arrayOfNulls<EGLConfig>(1)
        val numConfigs = IntArray(1)
        if (!EGL14.eglChooseConfig(eglDisplay, configAttribs, 0, configs, 0, 1, numConfigs, 0) || numConfigs[0] == null) {
            return false
        }
        val cfg = configs[0]!!
        eglContext = EGL14.eglCreateContext(
            eglDisplay, cfg, EGL14.EGL_NO_CONTEXT,
            intArrayOf(EGL14.EGL_CONTEXT_CLIENT_VERSION, 2, EGL14.EGL_NONE), 0,
        )
        eglSurface = EGL14.eglCreateWindowSurface(eglDisplay, cfg, outputSurface, intArrayOf(EGL14.EGL_NONE), 0)
        if (!EGL14.eglMakeCurrent(eglDisplay, eglSurface, eglSurface, eglContext)) return false

        val tex = IntArray(1)
        GLES20.glGenTextures(1, tex, 0)
        oesTextureId = tex[0]
        GLES20.glBindTexture(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, oesTextureId)
        GLES20.glTexParameteri(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, GLES20.GL_TEXTURE_MIN_FILTER, GLES20.GL_LINEAR)
        GLES20.glTexParameteri(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, GLES20.GL_TEXTURE_MAG_FILTER, GLES20.GL_LINEAR)
        GLES20.glTexParameteri(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, GLES20.GL_TEXTURE_WRAP_S, GLES20.GL_CLAMP_TO_EDGE)
        GLES20.glTexParameteri(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, GLES20.GL_TEXTURE_WRAP_T, GLES20.GL_CLAMP_TO_EDGE)

        val st = SurfaceTexture(oesTextureId)
        st.setDefaultBufferSize(inputWidth, inputHeight)
        inputSurfaceTexture = st
        inputSurface = Surface(st)

        val vs = GLES20.glCreateShader(GLES20.GL_VERTEX_SHADER).also {
            GLES20.glShaderSource(it, VS); GLES20.glCompileShader(it)
        }
        val fs = GLES20.glCreateShader(GLES20.GL_FRAGMENT_SHADER).also {
            GLES20.glShaderSource(it, FS); GLES20.glCompileShader(it)
        }
        program = GLES20.glCreateProgram().also {
            GLES20.glAttachShader(it, vs)
            GLES20.glAttachShader(it, fs)
            GLES20.glLinkProgram(it)
        }

        val quadVerts = floatBuf(floatArrayOf(-1f, -1f, 1f, -1f, -1f, 1f, 1f, 1f))
        val (u0, v0, u1, v1) = computeCropUv(inputWidth, inputHeight, outputWidth, outputHeight, mode)
        val quadUvs = floatBuf(floatArrayOf(u0, v0, u1, v0, u0, v1, u1, v1))

        val aPos = GLES20.glGetAttribLocation(program, "aPos")
        val aUv = GLES20.glGetAttribLocation(program, "aUv")
        val uTexMat = GLES20.glGetUniformLocation(program, "uTexMat")

        frameListenerActive = true
        st.setOnFrameAvailableListener({ texSurface ->
            if (!frameListenerActive) return@setOnFrameAvailableListener
            runCatching {
                texSurface.updateTexImage()
                texSurface.getTransformMatrix(texMatrix)
                GLES20.glViewport(0, 0, outputWidth, outputHeight)
                GLES20.glClearColor(0f, 0f, 0f, 1f)
                GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT)
                GLES20.glUseProgram(program)
                GLES20.glActiveTexture(GLES20.GL_TEXTURE0)
                GLES20.glBindTexture(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, oesTextureId)
                GLES20.glUniformMatrix4fv(uTexMat, 1, false, texMatrix, 0)
                GLES20.glEnableVertexAttribArray(aPos)
                GLES20.glVertexAttribPointer(aPos, 2, GLES20.GL_FLOAT, false, 0, quadVerts)
                GLES20.glEnableVertexAttribArray(aUv)
                GLES20.glVertexAttribPointer(aUv, 2, GLES20.GL_FLOAT, false, 0, quadUvs)
                GLES20.glDrawArrays(GLES20.GL_TRIANGLE_STRIP, 0, 4)
                EGLExt.eglPresentationTimeANDROID(eglDisplay, eglSurface, texSurface.timestamp)
                EGL14.eglSwapBuffers(eglDisplay, eglSurface)
            }
        }, handler)
        return true
    }

    fun stop() {
        frameListenerActive = false
        val h = handler
        if (h != null) {
            val latch = java.util.concurrent.CountDownLatch(1)
            h.post {
                runCatching { inputSurfaceTexture?.setOnFrameAvailableListener(null) }
                runCatching { inputSurface?.release() }
                runCatching { inputSurfaceTexture?.release() }
                inputSurface = null
                inputSurfaceTexture = null
                if (program != 0) GLES20.glDeleteProgram(program)
                if (oesTextureId != 0) GLES20.glDeleteTextures(1, intArrayOf(oesTextureId), 0)
                if (eglDisplay != EGL14.EGL_NO_DISPLAY) {
                    EGL14.eglMakeCurrent(eglDisplay, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_CONTEXT)
                    if (eglSurface != EGL14.EGL_NO_SURFACE) EGL14.eglDestroySurface(eglDisplay, eglSurface)
                    if (eglContext != EGL14.EGL_NO_CONTEXT) EGL14.eglDestroyContext(eglDisplay, eglContext)
                    EGL14.eglTerminate(eglDisplay)
                }
                eglDisplay = EGL14.EGL_NO_DISPLAY
                eglContext = EGL14.EGL_NO_CONTEXT
                eglSurface = EGL14.EGL_NO_SURFACE
                latch.countDown()
            }
            latch.await()
        }
        thread?.quitSafely()
        thread = null
        handler = null
    }

    private fun floatBuf(arr: FloatArray): FloatBuffer =
        ByteBuffer.allocateDirect(arr.size * 4).order(ByteOrder.nativeOrder()).asFloatBuffer().apply {
            put(arr); position(0)
        }

    companion object {
        data class CropRect(val u0: Float, val v0: Float, val u1: Float, val v1: Float)

        /** Computes aspect-matched UV crop rect (prevents stretching, black bars, and SBS mis-cropping). */
        fun computeCropUv(inW: Int, inH: Int, outW: Int, outH: Int, mode: RecordingMode): CropRect {
            val srcW = inW.coerceAtLeast(1).toFloat()
            val srcH = inH.coerceAtLeast(1).toFloat()
            val baseU0 = 0f
            val baseU1 = if (mode == RecordingMode.SINGLE_EYE) 0.5f else 1f
            val regionW = srcW * (baseU1 - baseU0)
            val regionAspect = regionW / srcH
            val outAspect = outW.coerceAtLeast(1).toFloat() / outH.coerceAtLeast(1).toFloat()

            var u0 = baseU0
            var u1 = baseU1
            var v0 = 0f
            var v1 = 1f
            if (regionAspect > outAspect) {
                // Crop horizontally within region
                val targetSpan = (outAspect / regionAspect) * (baseU1 - baseU0)
                val center = (baseU0 + baseU1) * 0.5f
                u0 = center - targetSpan * 0.5f
                u1 = center + targetSpan * 0.5f
            } else {
                // Crop vertically
                val targetV = regionAspect / outAspect
                val margin = (1f - targetV) * 0.5f
                v0 = margin
                v1 = 1f - margin
            }
            return CropRect(u0.coerceIn(0f, 1f), v0.coerceIn(0f, 1f), u1.coerceIn(0f, 1f), v1.coerceIn(0f, 1f))
        }

        private const val VS = """
            attribute vec4 aPos;
            attribute vec2 aUv;
            uniform mat4 uTexMat;
            varying vec2 vUv;
            void main() {
                gl_Position = aPos;
                vUv = (uTexMat * vec4(aUv, 0.0, 1.0)).xy;
            }
        """
        private const val FS = """
            #extension GL_OES_EGL_image_external : require
            precision mediump float;
            varying vec2 vUv;
            uniform samplerExternalOES sTex;
            void main() {
                gl_FragColor = texture2D(sTex, vUv);
            }
        """
    }
}
