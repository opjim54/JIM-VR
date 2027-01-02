package com.jimvr.xr

import android.graphics.Bitmap
import android.opengl.GLES11Ext
import android.opengl.GLES30.*
import android.opengl.GLUtils
import android.util.Log
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer

class Program(
    vertex: String,
    fragment: String,
    bindNormal: Boolean = false,
    bindPbrInstanced: Boolean = false,
) {
    val id: Int = glCreateProgram()
    private val locations = HashMap<String, Int>()

    init {
        val v = compile(GL_VERTEX_SHADER, vertex)
        val f = compile(GL_FRAGMENT_SHADER, fragment)
        glAttachShader(id, v)
        glAttachShader(id, f)
        glBindAttribLocation(id, 0, "aPos")
        when {
            bindPbrInstanced -> {
                glBindAttribLocation(id, 1, "aNorm")
                glBindAttribLocation(id, 2, "aCol")
                glBindAttribLocation(id, 3, "aUv")
                glBindAttribLocation(id, 4, "iModel0")
                glBindAttribLocation(id, 5, "iModel1")
                glBindAttribLocation(id, 6, "iModel2")
                glBindAttribLocation(id, 7, "iModel3")
                glBindAttribLocation(id, 8, "iColor")
                glBindAttribLocation(id, 9, "iMat")
            }
            bindNormal -> {
                glBindAttribLocation(id, 1, "aNorm")
                glBindAttribLocation(id, 2, "aUv")
            }
            else -> {
                glBindAttribLocation(id, 1, "aUv")
            }
        }
        glLinkProgram(id)
        val ok = IntArray(1)
        glGetProgramiv(id, GL_LINK_STATUS, ok, 0)
        check(ok[0] != 0) { "link: " + glGetProgramInfoLog(id) }
        glDeleteShader(v)
        glDeleteShader(f)
    }

    fun use() = glUseProgram(id)
    operator fun get(name: String): Int = locations.getOrPut(name) { glGetUniformLocation(id, name) }

    private fun compile(type: Int, source: String): Int {
        val shader = glCreateShader(type)
        glShaderSource(shader, source)
        glCompileShader(shader)
        val ok = IntArray(1)
        glGetShaderiv(shader, GL_COMPILE_STATUS, ok, 0)
        check(ok[0] != 0) { "compile: " + glGetShaderInfoLog(shader) }
        return shader
    }
}

/**
 * Render target backed by a color texture and optional depth attachment.
 * When [depthTexture] is true, attaches a real sampleable `GL_DEPTH_COMPONENT24` / `GL_DEPTH_COMPONENT16`
 * texture (`depthTex`) so half-res volumetric fog & bilateral upsampling can read scene depth!
 */
class Target(
    val width: Int,
    val height: Int,
    mipmaps: Boolean = false,
    repeat: Boolean = false,
    depth: Boolean = false,
    depthTexture: Boolean = false,
) {
    val tex = Gl.texture(mipmaps, repeat)
    val depthTex: Int
    private val fbo: Int
    private val depthRbo: Int

    init {
        val levels = if (mipmaps) 32 - Integer.numberOfLeadingZeros(maxOf(width, height)) else 1
        glTexStorage2D(GL_TEXTURE_2D, levels, GL_RGBA8, width, height)
        val ids = IntArray(1)
        glGenFramebuffers(1, ids, 0)
        fbo = ids[0]
        glBindFramebuffer(GL_FRAMEBUFFER, fbo)
        glFramebufferTexture2D(GL_FRAMEBUFFER, GL_COLOR_ATTACHMENT0, GL_TEXTURE_2D, tex, 0)

        var dTex = 0
        var dRbo = 0
        if (depthTexture) {
            val tids = IntArray(1)
            glGenTextures(1, tids, 0)
            dTex = tids[0]
            glBindTexture(GL_TEXTURE_2D, dTex)
            glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MIN_FILTER, GL_NEAREST)
            glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MAG_FILTER, GL_NEAREST)
            glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_WRAP_S, GL_CLAMP_TO_EDGE)
            glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_WRAP_T, GL_CLAMP_TO_EDGE)
            glTexImage2D(GL_TEXTURE_2D, 0, GL_DEPTH_COMPONENT16, width, height, 0, GL_DEPTH_COMPONENT, GL_UNSIGNED_SHORT, null)
            glFramebufferTexture2D(GL_FRAMEBUFFER, GL_DEPTH_ATTACHMENT, GL_TEXTURE_2D, dTex, 0)
        } else if (depth) {
            val rboIds = IntArray(1)
            glGenRenderbuffers(1, rboIds, 0)
            dRbo = rboIds[0]
            glBindRenderbuffer(GL_RENDERBUFFER, dRbo)
            glRenderbufferStorage(GL_RENDERBUFFER, GL_DEPTH_COMPONENT16, width, height)
            glFramebufferRenderbuffer(GL_FRAMEBUFFER, GL_DEPTH_ATTACHMENT, GL_RENDERBUFFER, dRbo)
            glBindRenderbuffer(GL_RENDERBUFFER, 0)
        }
        depthTex = dTex
        depthRbo = dRbo
        val status = glCheckFramebufferStatus(GL_FRAMEBUFFER)
        if (status != GL_FRAMEBUFFER_COMPLETE) Log.e("JIM-VR", "incomplete FBO: $status")
        glBindFramebuffer(GL_FRAMEBUFFER, 0)
    }

    fun bind() {
        glBindFramebuffer(GL_FRAMEBUFFER, fbo)
        glViewport(0, 0, width, height)
    }

    fun release() {
        if (depthTex != 0) Gl.delete(depthTex)
        if (depthRbo != 0) glDeleteRenderbuffers(1, intArrayOf(depthRbo), 0)
        glDeleteFramebuffers(1, intArrayOf(fbo), 0)
        Gl.delete(tex)
    }
}

/**
 * Step 2 — Cached Directional Shadow Map Target (depth-only FBO updated only when camera moves past threshold).
 */
class ShadowTarget(val size: Int = 512) {
    val depthTex: Int
    private val fbo: Int

    init {
        val tids = IntArray(1)
        glGenTextures(1, tids, 0)
        depthTex = tids[0]
        glBindTexture(GL_TEXTURE_2D, depthTex)
        glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MIN_FILTER, GL_NEAREST)
        glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MAG_FILTER, GL_NEAREST)
        glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_WRAP_S, GL_CLAMP_TO_EDGE)
        glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_WRAP_T, GL_CLAMP_TO_EDGE)
        glTexImage2D(GL_TEXTURE_2D, 0, GL_DEPTH_COMPONENT16, size, size, 0, GL_DEPTH_COMPONENT, GL_UNSIGNED_SHORT, null)

        val fids = IntArray(1)
        glGenFramebuffers(1, fids, 0)
        fbo = fids[0]
        glBindFramebuffer(GL_FRAMEBUFFER, fbo)
        glFramebufferTexture2D(GL_FRAMEBUFFER, GL_DEPTH_ATTACHMENT, GL_TEXTURE_2D, depthTex, 0)
        glDrawBuffers(1, intArrayOf(GL_NONE), 0)
        glReadBuffer(GL_NONE)
        val status = glCheckFramebufferStatus(GL_FRAMEBUFFER)
        if (status != GL_FRAMEBUFFER_COMPLETE) Log.e("JIM-VR", "incomplete shadow FBO: $status")
        glBindFramebuffer(GL_FRAMEBUFFER, 0)
    }

    fun bind() {
        glBindFramebuffer(GL_FRAMEBUFFER, fbo)
        glViewport(0, 0, size, size)
    }

    fun release() {
        glDeleteFramebuffers(1, intArrayOf(fbo), 0)
        Gl.delete(depthTex)
    }
}

object Gl {
    private const val GL_TEXTURE_MAX_ANISOTROPY_EXT = 0x84FE
    private const val GL_MAX_TEXTURE_MAX_ANISOTROPY_EXT = 0x84FF
    private var maxAnisoCached = -1f
    @Volatile var targetAnisotropy = 2f

    fun maxTextureSize(): Int {
        val v = IntArray(1)
        glGetIntegerv(GL_MAX_TEXTURE_SIZE, v, 0)
        return v[0].coerceAtLeast(2048)
    }

    /** Safely queries hardware max anisotropic filtering (returns 1f if unsupported). */
    fun maxAnisotropy(): Float {
        if (maxAnisoCached > 0f) return maxAnisoCached
        val exts = runCatching { glGetString(GL_EXTENSIONS) }.getOrNull().orEmpty()
        maxAnisoCached = if (exts.contains("GL_EXT_texture_filter_anisotropic")) {
            val f = FloatArray(1)
            glGetFloatv(GL_MAX_TEXTURE_MAX_ANISOTROPY_EXT, f, 0)
            f[0].coerceAtLeast(1f)
        } else {
            1f
        }
        return maxAnisoCached
    }

    fun applyAnisotropy(texId: Int, requested: Float = targetAnisotropy) {
        val cap = maxAnisotropy()
        if (cap <= 1f) return
        val level = requested.coerceIn(1f, cap)
        glBindTexture(GL_TEXTURE_2D, texId)
        glTexParameterf(GL_TEXTURE_2D, GL_TEXTURE_MAX_ANISOTROPY_EXT, level)
    }

    fun texture(mipmaps: Boolean = false, repeat: Boolean = false): Int {
        val ids = IntArray(1)
        glGenTextures(1, ids, 0)
        glBindTexture(GL_TEXTURE_2D, ids[0])
        glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MIN_FILTER, if (mipmaps) GL_LINEAR_MIPMAP_LINEAR else GL_LINEAR)
        glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MAG_FILTER, GL_LINEAR)
        glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_WRAP_S, if (repeat) GL_REPEAT else GL_CLAMP_TO_EDGE)
        glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_WRAP_T, GL_CLAMP_TO_EDGE)
        if (mipmaps) applyAnisotropy(ids[0])
        return ids[0]
    }

    fun texture(bitmap: Bitmap): Int {
        val id = texture(mipmaps = true)
        GLUtils.texImage2D(GL_TEXTURE_2D, 0, bitmap, 0)
        glGenerateMipmap(GL_TEXTURE_2D)
        return id
    }

    fun externalTexture(): Int {
        val ids = IntArray(1)
        glGenTextures(1, ids, 0)
        glBindTexture(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, ids[0])
        for (p in intArrayOf(GL_TEXTURE_MIN_FILTER, GL_TEXTURE_MAG_FILTER))
            glTexParameteri(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, p, GL_LINEAR)
        for (p in intArrayOf(GL_TEXTURE_WRAP_S, GL_TEXTURE_WRAP_T))
            glTexParameteri(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, p, GL_CLAMP_TO_EDGE)
        return ids[0]
    }

    fun delete(tex: Int) = glDeleteTextures(1, intArrayOf(tex), 0)

    fun bind(unit: Int, tex: Int, target: Int = GL_TEXTURE_2D) {
        glActiveTexture(GL_TEXTURE0 + unit)
        glBindTexture(target, tex)
    }

    fun floats(data: FloatArray): FloatBuffer =
        ByteBuffer.allocateDirect(data.size * 4).order(ByteOrder.nativeOrder()).asFloatBuffer().put(data).apply { position(0) }

    fun buffer(data: FloatArray): Int {
        val ids = IntArray(1)
        glGenBuffers(1, ids, 0)
        glBindBuffer(GL_ARRAY_BUFFER, ids[0])
        glBufferData(GL_ARRAY_BUFFER, data.size * 4, floats(data), GL_STATIC_DRAW)
        return ids[0]
    }
}
