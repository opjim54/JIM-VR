package com.example.ui.cinema

import android.content.Context
import android.graphics.SurfaceTexture
import android.opengl.GLES11Ext
import android.opengl.GLES20
import android.opengl.GLSurfaceView
import android.opengl.Matrix
import android.view.Surface
import com.example.core.CinemaProjectionMode
import com.example.core.HeadPose
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import java.nio.ShortBuffer
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * OpenGL ES 2.0 virtual cinema surface driven by a single shared Media3 ExoPlayer Surface.
 * Renders:
 * - FLAT_2D & CURVED_2D (adjustable cylindrical curvature, viewing distance, scale, X/Y offset)
 * - SBS_3D & OU_3D (proper per-eye UV half-frame sampling in synchronized stereo pass)
 * - VR_180 (hemisphere mesh panned by headPose yaw/pitch/roll)
 * - VR_360 (full equirectangular sphere mesh panned by headPose yaw/pitch/roll)
 */
class VrVideoSurfaceView(
    context: Context,
    private val onSurfaceReady: (Surface) -> Unit,
) : GLSurfaceView(context) {

    private val renderer = VrVideoGlRenderer(onSurfaceReady)

    init {
        setEGLContextClientVersion(2)
        setRenderer(renderer)
        renderMode = RENDERMODE_CONTINUOUSLY
        preserveEGLContextOnPause = true
    }

    fun updateParams(
        projection: CinemaProjectionMode,
        sbsOutput: Boolean,
        headPose: HeadPose,
        curvature: Float,
        distance: Float,
        screenScale: Float,
        offsetX: Float,
        offsetY: Float,
    ) {
        renderer.projection = projection
        renderer.sbsOutput = sbsOutput
        renderer.headYawDeg = headPose.yawDeg
        renderer.headPitchDeg = headPose.pitchDeg
        renderer.headRollDeg = headPose.rollDeg
        renderer.curvature = curvature.coerceIn(0f, 1f)
        renderer.distance = distance.coerceIn(1.5f, 6.0f)
        renderer.screenScale = screenScale.coerceIn(0.45f, 2.2f)
        renderer.offsetX = offsetX.coerceIn(-1.5f, 1.5f)
        renderer.offsetY = offsetY.coerceIn(-1.2f, 1.2f)
    }

    fun releaseResources() {
        queueEvent { renderer.release() }
    }
}

private class VrVideoGlRenderer(
    private val onSurfaceReady: (Surface) -> Unit,
) : GLSurfaceView.Renderer {

    @Volatile var projection: CinemaProjectionMode = CinemaProjectionMode.CURVED_2D
    @Volatile var sbsOutput: Boolean = false
    @Volatile var headYawDeg: Float = 0f
    @Volatile var headPitchDeg: Float = 0f
    @Volatile var headRollDeg: Float = 0f
    @Volatile var curvature: Float = 0.55f
    @Volatile var distance: Float = 3.0f
    @Volatile var screenScale: Float = 1.0f
    @Volatile var offsetX: Float = 0f
    @Volatile var offsetY: Float = 0f

    private var program = 0
    private var textureId = 0
    private var surfaceTexture: SurfaceTexture? = null
    private var videoSurface: Surface? = null
    @Volatile private var frameAvailable = false

    private var viewW = 1
    private var viewH = 1
    private val texMatrix = FloatArray(16)
    private val projMatrix = FloatArray(16)
    private val viewMatrix = FloatArray(16)
    private val modelMatrix = FloatArray(16)
    private val mvpMatrix = FloatArray(16)
    private val tmpMatrix = FloatArray(16)

    private var uMvpLoc = 0
    private var uTexMatLoc = 0
    private var uUvOffsetLoc = 0
    private var uUvScaleLoc = 0
    private var aPosLoc = 0
    private var aUvLoc = 0

    // Curved screen mesh (regenerated only when curvature changes)
    private var lastCurvature = -1f
    private var curvedVerts: FloatBuffer? = null
    private var curvedUvs: FloatBuffer? = null
    private var curvedIdx: ShortBuffer? = null
    private var curvedIdxCount = 0

    // 180° hemisphere mesh & 360° sphere mesh
    private var sphere360Verts: FloatBuffer? = null
    private var sphere360Uvs: FloatBuffer? = null
    private var sphere360Idx: ShortBuffer? = null
    private var sphere360IdxCount = 0

    private var hemi180Verts: FloatBuffer? = null
    private var hemi180Uvs: FloatBuffer? = null
    private var hemi180Idx: ShortBuffer? = null
    private var hemi180IdxCount = 0

    override fun onSurfaceCreated(gl: GL10?, config: EGLConfig?) {
        GLES20.glClearColor(0.015f, 0.025f, 0.05f, 1f)
        GLES20.glDisable(GLES20.GL_DEPTH_TEST)

        program = buildProgram(VERTEX_SHADER, FRAGMENT_SHADER)
        aPosLoc = GLES20.glGetAttribLocation(program, "aPosition")
        aUvLoc = GLES20.glGetAttribLocation(program, "aTexCoord")
        uMvpLoc = GLES20.glGetUniformLocation(program, "uMvpMatrix")
        uTexMatLoc = GLES20.glGetUniformLocation(program, "uTexMatrix")
        uUvOffsetLoc = GLES20.glGetUniformLocation(program, "uUvOffset")
        uUvScaleLoc = GLES20.glGetUniformLocation(program, "uUvScale")

        val tex = IntArray(1)
        GLES20.glGenTextures(1, tex, 0)
        textureId = tex[0]
        GLES20.glBindTexture(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, textureId)
        GLES20.glTexParameteri(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, GLES20.GL_TEXTURE_MIN_FILTER, GLES20.GL_LINEAR)
        GLES20.glTexParameteri(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, GLES20.GL_TEXTURE_MAG_FILTER, GLES20.GL_LINEAR)
        GLES20.glTexParameteri(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, GLES20.GL_TEXTURE_WRAP_S, GLES20.GL_CLAMP_TO_EDGE)
        GLES20.glTexParameteri(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, GLES20.GL_TEXTURE_WRAP_T, GLES20.GL_CLAMP_TO_EDGE)

        val st = SurfaceTexture(textureId)
        st.setOnFrameAvailableListener { frameAvailable = true }
        surfaceTexture = st
        val surf = Surface(st)
        videoSurface = surf
        Matrix.setIdentityM(texMatrix, 0)

        buildCurvedScreenMesh(curvature)
        val s360 = buildSphereMesh(radius = 12f, isHemi = false)
        sphere360Verts = s360.verts; sphere360Uvs = s360.uvs; sphere360Idx = s360.idx; sphere360IdxCount = s360.count
        val h180 = buildSphereMesh(radius = 12f, isHemi = true)
        hemi180Verts = h180.verts; hemi180Uvs = h180.uvs; hemi180Idx = h180.idx; hemi180IdxCount = h180.count

        onSurfaceReady(surf)
    }

    override fun onSurfaceChanged(gl: GL10?, width: Int, height: Int) {
        viewW = width.coerceAtLeast(1)
        viewH = height.coerceAtLeast(1)
    }

    override fun onDrawFrame(gl: GL10?) {
        GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT)
        val st = surfaceTexture ?: return
        if (frameAvailable) {
            frameAvailable = false
            runCatching {
                st.updateTexImage()
                st.getTransformMatrix(texMatrix)
            }
        }

        val targetCurvature = if (projection == CinemaProjectionMode.FLAT_2D) 0f else curvature
        if (kotlin.math.abs(targetCurvature - lastCurvature) > 0.02f) {
            buildCurvedScreenMesh(targetCurvature)
        }

        GLES20.glUseProgram(program)
        GLES20.glActiveTexture(GLES20.GL_TEXTURE0)
        GLES20.glBindTexture(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, textureId)
        GLES20.glUniformMatrix4fv(uTexMatLoc, 1, false, texMatrix, 0)

        if (sbsOutput) {
            val halfW = viewW / 2
            drawEye(0, 0, halfW, viewH)
            drawEye(1, halfW, viewW - halfW, viewH)
        } else {
            drawEye(0, 0, viewW, viewH)
        }
    }

    private fun drawEye(eyeIdx: Int, vx: Int, vw: Int, vh: Int) {
        GLES20.glViewport(vx, 0, vw, vh)
        val aspect = vw.toFloat() / vh.coerceAtLeast(1).toFloat()
        Matrix.perspectiveM(projMatrix, 0, 72f, aspect, 0.1f, 40f)

        // Stereo eye offset & UV slicing for 3D SBS / 3D OU
        val uvOffX = if (projection == CinemaProjectionMode.SBS_3D && eyeIdx == 1) 0.5f else 0f
        val uvOffY = if (projection == CinemaProjectionMode.OU_3D && eyeIdx == 1) 0.5f else 0f
        val uvScaleX = if (projection == CinemaProjectionMode.SBS_3D) 0.5f else 1f
        val uvScaleY = if (projection == CinemaProjectionMode.OU_3D) 0.5f else 1f
        GLES20.glUniform2f(uUvOffsetLoc, uvOffX, uvOffY)
        GLES20.glUniform2f(uUvScaleLoc, uvScaleX, uvScaleY)

        Matrix.setIdentityM(viewMatrix, 0)
        Matrix.rotateM(viewMatrix, 0, -headRollDeg * 0.6f, 0f, 0f, 1f)
        Matrix.rotateM(viewMatrix, 0, headPitchDeg * 0.85f, 1f, 0f, 0f)
        Matrix.rotateM(viewMatrix, 0, headYawDeg * 0.95f, 0f, 1f, 0f)

        Matrix.setIdentityM(modelMatrix, 0)
        when (projection) {
            CinemaProjectionMode.VR_360 -> {
                Matrix.multiplyMM(tmpMatrix, 0, viewMatrix, 0, modelMatrix, 0)
                Matrix.multiplyMM(mvpMatrix, 0, projMatrix, 0, tmpMatrix, 0)
                GLES20.glUniformMatrix4fv(uMvpLoc, 1, false, mvpMatrix, 0)
                drawMesh(sphere360Verts, sphere360Uvs, sphere360Idx, sphere360IdxCount)
            }
            CinemaProjectionMode.VR_180 -> {
                Matrix.multiplyMM(tmpMatrix, 0, viewMatrix, 0, modelMatrix, 0)
                Matrix.multiplyMM(mvpMatrix, 0, projMatrix, 0, tmpMatrix, 0)
                GLES20.glUniformMatrix4fv(uMvpLoc, 1, false, mvpMatrix, 0)
                drawMesh(hemi180Verts, hemi180Uvs, hemi180Idx, hemi180IdxCount)
            }
            else -> {
                val eyeShift = if (sbsOutput) (if (eyeIdx == 0) -0.032f else 0.032f) else 0f
                Matrix.translateM(modelMatrix, 0, offsetX + eyeShift, offsetY, -distance)
                Matrix.scaleM(modelMatrix, 0, screenScale, screenScale, 1f)
                Matrix.multiplyMM(tmpMatrix, 0, viewMatrix, 0, modelMatrix, 0)
                Matrix.multiplyMM(mvpMatrix, 0, projMatrix, 0, tmpMatrix, 0)
                GLES20.glUniformMatrix4fv(uMvpLoc, 1, false, mvpMatrix, 0)
                drawMesh(curvedVerts, curvedUvs, curvedIdx, curvedIdxCount)
            }
        }
    }

    private fun drawMesh(v: FloatBuffer?, uv: FloatBuffer?, idx: ShortBuffer?, count: Int) {
        if (v == null || uv == null || idx == null || count <= 0) return
        GLES20.glEnableVertexAttribArray(aPosLoc)
        GLES20.glVertexAttribPointer(aPosLoc, 3, GLES20.GL_FLOAT, false, 0, v)
        GLES20.glEnableVertexAttribArray(aUvLoc)
        GLES20.glVertexAttribPointer(aUvLoc, 2, GLES20.GL_FLOAT, false, 0, uv)
        GLES20.glDrawElements(GLES20.GL_TRIANGLES, count, GLES20.GL_UNSIGNED_SHORT, idx)
        GLES20.glDisableVertexAttribArray(aPosLoc)
        GLES20.glDisableVertexAttribArray(aUvLoc)
    }

    private fun buildCurvedScreenMesh(curveAmt: Float) {
        lastCurvature = curveAmt
        val cols = 28
        val rows = 10
        val screenW = 4.6f
        val screenH = screenW * (9f / 16f)
        val vertList = FloatArray((cols + 1) * (rows + 1) * 3)
        val uvList = FloatArray((cols + 1) * (rows + 1) * 2)
        var vi = 0
        var ui = 0
        val maxAngle = (curveAmt * 1.15f).coerceIn(0f, 1.2f)

        for (r in 0..rows) {
            val v = r.toFloat() / rows.toFloat()
            val y = (0.5f - v) * screenH
            for (c in 0..cols) {
                val u = c.toFloat() / cols.toFloat()
                val xNorm = (u - 0.5f) * 2f // -1..1
                val x: Float
                val z: Float
                if (maxAngle < 0.02f) {
                    x = xNorm * screenW * 0.5f
                    z = 0f
                } else {
                    val radius = (screenW * 0.5f) / maxAngle
                    val ang = xNorm * maxAngle
                    x = sin(ang) * radius
                    z = radius * (1f - cos(ang))
                }
                vertList[vi++] = x
                vertList[vi++] = y
                vertList[vi++] = z
                uvList[ui++] = u
                uvList[ui++] = 1f - v
            }
        }
        val indices = ShortArray(cols * rows * 6)
        var ii = 0
        val stride = cols + 1
        for (r in 0 until rows) {
            for (c in 0 until cols) {
                val a = (r * stride + c).toShort()
                val b = (a + 1).toShort()
                val d = ((r + 1) * stride + c).toShort()
                val e = (d + 1).toShort()
                indices[ii++] = a; indices[ii++] = d; indices[ii++] = b
                indices[ii++] = b; indices[ii++] = d; indices[ii++] = e
            }
        }
        curvedVerts = floatBuffer(vertList)
        curvedUvs = floatBuffer(uvList)
        curvedIdx = shortBuffer(indices)
        curvedIdxCount = indices.size
    }

    private data class MeshBuffers(val verts: FloatBuffer, val uvs: FloatBuffer, val idx: ShortBuffer, val count: Int)

    private fun buildSphereMesh(radius: Float, isHemi: Boolean): MeshBuffers {
        val latSegs = 20
        val lonSegs = 36
        val maxLon = if (isHemi) PI.toFloat() else (2f * PI.toFloat())
        val startLon = if (isHemi) (-PI.toFloat() * 0.5f) else (-PI.toFloat())

        val verts = FloatArray((latSegs + 1) * (lonSegs + 1) * 3)
        val uvs = FloatArray((latSegs + 1) * (lonSegs + 1) * 2)
        var vi = 0
        var ui = 0
        for (lat in 0..latSegs) {
            val v = lat.toFloat() / latSegs.toFloat()
            val phi = v * PI.toFloat() // 0..PI (top to bottom)
            val sinPhi = sin(phi)
            val cosPhi = cos(phi)
            for (lon in 0..lonSegs) {
                val u = lon.toFloat() / lonSegs.toFloat()
                val theta = startLon + u * maxLon
                // Looking down -Z axis at u=0.5
                val x = radius * sinPhi * sin(theta)
                val y = radius * cosPhi
                val z = -radius * sinPhi * cos(theta)
                verts[vi++] = x; verts[vi++] = y; verts[vi++] = z
                uvs[ui++] = u; uvs[ui++] = 1f - v
            }
        }
        val indices = ShortArray(latSegs * lonSegs * 6)
        var ii = 0
        val stride = lonSegs + 1
        for (lat in 0 until latSegs) {
            for (lon in 0 until lonSegs) {
                val a = (lat * stride + lon).toShort()
                val b = (a + 1).toShort()
                val d = ((lat + 1) * stride + lon).toShort()
                val e = (d + 1).toShort()
                indices[ii++] = a; indices[ii++] = b; indices[ii++] = d
                indices[ii++] = b; indices[ii++] = e; indices[ii++] = d
            }
        }
        return MeshBuffers(floatBuffer(verts), floatBuffer(uvs), shortBuffer(indices), indices.size)
    }

    private fun floatBuffer(data: FloatArray): FloatBuffer =
        ByteBuffer.allocateDirect(data.size * 4).order(ByteOrder.nativeOrder()).asFloatBuffer().apply {
            put(data); position(0)
        }

    private fun shortBuffer(data: ShortArray): ShortBuffer =
        ByteBuffer.allocateDirect(data.size * 2).order(ByteOrder.nativeOrder()).asShortBuffer().apply {
            put(data); position(0)
        }

    private fun buildProgram(vsSrc: String, fsSrc: String): Int {
        val vs = compileShader(GLES20.GL_VERTEX_SHADER, vsSrc)
        val fs = compileShader(GLES20.GL_FRAGMENT_SHADER, fsSrc)
        return GLES20.glCreateProgram().also { prog ->
            GLES20.glAttachShader(prog, vs)
            GLES20.glAttachShader(prog, fs)
            GLES20.glLinkProgram(prog)
        }
    }

    private fun compileShader(type: Int, src: String): Int =
        GLES20.glCreateShader(type).also { s ->
            GLES20.glShaderSource(s, src)
            GLES20.glCompileShader(s)
        }

    fun release() {
        runCatching { videoSurface?.release() }
        runCatching { surfaceTexture?.release() }
        videoSurface = null
        surfaceTexture = null
        if (textureId != 0) {
            GLES20.glDeleteTextures(1, intArrayOf(textureId), 0)
            textureId = 0
        }
        if (program != 0) {
            GLES20.glDeleteProgram(program)
            program = 0
        }
    }

    companion object {
        private const val VERTEX_SHADER = """
            uniform mat4 uMvpMatrix;
            uniform mat4 uTexMatrix;
            uniform vec2 uUvOffset;
            uniform vec2 uUvScale;
            attribute vec4 aPosition;
            attribute vec2 aTexCoord;
            varying vec2 vTexCoord;
            void main() {
                gl_Position = uMvpMatrix * aPosition;
                vec2 scaled = uUvOffset + aTexCoord * uUvScale;
                vTexCoord = (uTexMatrix * vec4(scaled, 0.0, 1.0)).xy;
            }
        """

        private const val FRAGMENT_SHADER = """
            #extension GL_OES_EGL_image_external : require
            precision mediump float;
            varying vec2 vTexCoord;
            uniform samplerExternalOES sTexture;
            void main() {
                gl_FragColor = texture2D(sTexture, vTexCoord);
            }
        """
    }
}
