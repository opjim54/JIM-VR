package com.jimvr.xr

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import java.util.concurrent.Executors
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin
import kotlin.random.Random

/**
 * Lightweight zero-dependency procedural stereo game sound synthesizer for JIM-VR 3D VR Games
 * (Katana slice whoosh, combo chime, bomb boom, laser zap, ring boost, arrow release).
 */
class GameAudio {
    enum class Sfx { SLICE, COMBO, BOMB, LASER, RING, ARROW, CLICK }

    private val exec = Executors.newSingleThreadExecutor { r -> Thread(r, "jimvr-sfx").apply { isDaemon = true } }
    @Volatile var enabled = true

    fun play(sfx: Sfx, pitchBoost: Float = 1f) {
        if (!enabled) return
        runCatching {
            exec.execute { synthesizeAndPlay(sfx, pitchBoost.coerceIn(0.6f, 2.2f)) }
        }
    }

    private fun synthesizeAndPlay(sfx: Sfx, pitch: Float) {
        val sr = 22050
        val dur = when (sfx) {
            Sfx.CLICK -> 0.05f
            Sfx.SLICE -> 0.16f
            Sfx.COMBO -> 0.24f
            Sfx.BOMB -> 0.34f
            Sfx.LASER -> 0.13f
            Sfx.RING -> 0.22f
            Sfx.ARROW -> 0.14f
        }
        val n = (sr * dur).toInt()
        val pcm = ShortArray(n)
        val rng = Random(System.nanoTime().toInt())
        for (i in 0 until n) {
            val t = i.toFloat() / sr
            val p = i.toFloat() / n
            val env = exp(-p * 4.8f) * (1f - exp(-p * 45f))
            val s = when (sfx) {
                Sfx.CLICK -> sin(2f * PI.toFloat() * 920f * pitch * t) * 0.45f
                Sfx.SLICE -> ((rng.nextFloat() * 2f - 1f) * 0.50f + sin(2f * PI.toFloat() * (1450f - 950f * p) * pitch * t) * 0.55f)
                Sfx.COMBO -> (sin(2f * PI.toFloat() * 660f * pitch * t) + 0.6f * sin(2f * PI.toFloat() * 990f * pitch * t) + 0.4f * sin(2f * PI.toFloat() * 1320f * pitch * t)) * 0.42f
                Sfx.BOMB -> ((rng.nextFloat() * 2f - 1f) * 0.72f + sin(2f * PI.toFloat() * (120f - 75f * p) * t) * 0.65f)
                Sfx.LASER -> sin(2f * PI.toFloat() * (1600f - 1250f * p) * pitch * t) * 0.55f
                Sfx.RING -> (sin(2f * PI.toFloat() * 523.25f * pitch * t) + 0.55f * sin(2f * PI.toFloat() * 784f * pitch * t)) * 0.5f
                Sfx.ARROW -> ((rng.nextFloat() * 2f - 1f) * 0.35f + sin(2f * PI.toFloat() * (520f + 380f * p) * t) * 0.45f)
            } * env
            pcm[i] = (s * 24000f).toInt().coerceIn(-32767, 32767).toShort()
        }
        val track = runCatching {
            AudioTrack.Builder()
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_GAME)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build()
                )
                .setAudioFormat(
                    AudioFormat.Builder()
                        .setSampleRate(sr)
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                        .build()
                )
                .setTransferMode(AudioTrack.MODE_STATIC)
                .setBufferSizeInBytes(pcm.size * 2)
                .build()
        }.getOrNull() ?: return
        try {
            track.write(pcm, 0, pcm.size)
            track.setNotificationMarkerPosition(pcm.size)
            track.setPlaybackPositionUpdateListener(object : AudioTrack.OnPlaybackPositionUpdateListener {
                override fun onMarkerReached(t: AudioTrack) { runCatching { t.release() } }
                override fun onPeriodicNotification(t: AudioTrack) = Unit
            })
            track.play()
        } catch (_: Throwable) {
            runCatching { track.release() }
        }
    }

    fun release() {
        exec.shutdownNow()
    }
}
