package com.jimvr.xr

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import java.util.concurrent.Executors
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin
import kotlin.random.Random

/** Procedural low-latency 3D VR sound effects synthesizer (zero external audio files needed). */
class GameAudio {
    enum class Sfx {
        SLICE, COMBO, BOMB, LASER, RING, ARROW, CLICK,
        BOWLING_ROLL, PIN_STRIKE, HORROR_HEART, HORROR_STING, COASTER_CLACK, COASTER_WIND
    }

    private val exec = Executors.newSingleThreadExecutor { r -> Thread(r, "jimvr-sfx").apply { isDaemon = true } }
    private val rate = 22050
    @Volatile var enabled = true

    fun play(sfx: Sfx, pitch: Float = 1f) {
        if (!enabled) return
        runCatching {
            exec.execute {
                val samples = synthesize(sfx, pitch)
                playPcm(samples)
            }
        }
    }

    private fun synthesize(sfx: Sfx, pitch: Float): ShortArray {
        val dur = when (sfx) {
            Sfx.CLICK -> 0.045f
            Sfx.SLICE -> 0.14f
            Sfx.COMBO -> 0.24f
            Sfx.BOMB -> 0.36f
            Sfx.LASER -> 0.12f
            Sfx.RING -> 0.22f
            Sfx.ARROW -> 0.16f
            Sfx.BOWLING_ROLL -> 0.30f
            Sfx.PIN_STRIKE -> 0.32f
            Sfx.HORROR_HEART -> 0.28f
            Sfx.HORROR_STING -> 0.45f
            Sfx.COASTER_CLACK -> 0.11f
            Sfx.COASTER_WIND -> 0.38f
        }
        val n = (rate * dur).toInt()
        val out = ShortArray(n)
        for (i in 0 until n) {
            val t = i.toFloat() / rate
            val env = exp(-t * when (sfx) {
                Sfx.CLICK -> 55f
                Sfx.BOMB, Sfx.HORROR_STING -> 6.5f
                Sfx.BOWLING_ROLL -> 5f
                else -> 13f
            })
            val v = when (sfx) {
                Sfx.CLICK -> sin(2.0 * PI * 920.0 * pitch * t) * env * 0.42
                Sfx.SLICE -> {
                    val f = (1650.0 - 1150.0 * (t / dur)) * pitch
                    val noise = (Random.nextDouble() * 2.0 - 1.0) * 0.35
                    (sin(2.0 * PI * f * t) * 0.65 + noise) * env * 0.72
                }
                Sfx.COMBO -> {
                    val f1 = 523.25 * pitch
                    val f2 = 659.25 * pitch
                    val f3 = 783.99 * pitch
                    (sin(2.0 * PI * f1 * t) + sin(2.0 * PI * f2 * t) * (if (t > 0.05f) 1.0 else 0.0) +
                        sin(2.0 * PI * f3 * t) * (if (t > 0.10f) 1.0 else 0.0)) * env * 0.32
                }
                Sfx.BOMB -> {
                    val f = 140.0 * exp(-t * 5.0)
                    val noise = (Random.nextDouble() * 2.0 - 1.0) * 0.75
                    (sin(2.0 * PI * f * t) * 0.7 + noise) * env * 0.85
                }
                Sfx.LASER -> {
                    val f = (1400.0 * exp(-t * 14.0) + 220.0) * pitch
                    sin(2.0 * PI * f * t) * env * 0.55
                }
                Sfx.RING -> {
                    val f = (660.0 + 340.0 * (t / dur)) * pitch
                    (sin(2.0 * PI * f * t) + 0.4 * sin(4.0 * PI * f * t)) * env * 0.48
                }
                Sfx.ARROW -> {
                    val f = 540.0 + 320.0 * (t / dur)
                    val swish = (Random.nextDouble() * 2.0 - 1.0) * 0.4
                    (sin(2.0 * PI * f * t) * 0.5 + swish) * env * 0.6
                }
                Sfx.BOWLING_ROLL -> {
                    val rumble = sin(2.0 * PI * 72.0 * t) * 0.55 + (Random.nextDouble() * 2.0 - 1.0) * 0.25
                    rumble * env * 0.65
                }
                Sfx.PIN_STRIKE -> {
                    // Authentic crisp wooden bowling pin clatter!
                    val c1 = sin(2.0 * PI * 1180.0 * pitch * t) * exp(-t * 22.0)
                    val c2 = sin(2.0 * PI * 1740.0 * pitch * t) * (if (t > 0.04f) exp(-(t - 0.04f) * 20.0) else 0.0)
                    val c3 = sin(2.0 * PI * 890.0 * pitch * t) * (if (t > 0.09f) exp(-(t - 0.09f) * 16.0) else 0.0)
                    val clack = (Random.nextDouble() * 2.0 - 1.0) * 0.45 * exp(-t * 18.0)
                    (c1 + c2 * 0.8 + c3 * 0.7 + clack) * 0.65
                }
                Sfx.HORROR_HEART -> {
                    // Deep double lub-dub heartbeat!
                    val b1 = sin(2.0 * PI * 54.0 * t) * exp(-t * 26.0)
                    val b2 = if (t > 0.11f) sin(2.0 * PI * 48.0 * (t - 0.11f)) * exp(-(t - 0.11f) * 22.0) else 0.0
                    (b1 + b2 * 0.85) * 0.85
                }
                Sfx.HORROR_STING -> {
                    // Spine-chilling dissonant horror violin/sub sting!
                    val s1 = sin(2.0 * PI * 98.0 * t)
                    val s2 = sin(2.0 * PI * 104.5 * t)
                    val screech = sin(2.0 * PI * (680.0 + 180.0 * sin(t * 25.0)) * t) * 0.35
                    (s1 * 0.5 + s2 * 0.5 + screech) * env * 0.72
                }
                Sfx.COASTER_CLACK -> {
                    val cl = sin(2.0 * PI * 320.0 * pitch * t) + (Random.nextDouble() * 2.0 - 1.0) * 0.5
                    cl * env * 0.55
                }
                Sfx.COASTER_WIND -> {
                    val breath = sin(2.0 * PI * (120.0 + 95.0 * pitch) * t) * 0.25
                    val air = (Random.nextDouble() * 2.0 - 1.0) * (0.28 + 0.18 * pitch)
                    val swell = sin(PI * (t / dur))
                    (breath + air) * swell * 0.52
                }
            }
            out[i] = (v * 32767.0).toInt().coerceIn(-32767, 32767).toShort()
        }
        return out
    }

    private fun playPcm(pcm: ShortArray) {
        val bytes = pcm.size * 2
        val minBuf = AudioTrack.getMinBufferSize(rate, AudioFormat.CHANNEL_OUT_MONO, AudioFormat.ENCODING_PCM_16BIT)
        val track = AudioTrack.Builder()
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_GAME)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build()
            )
            .setAudioFormat(
                AudioFormat.Builder()
                    .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                    .setSampleRate(rate)
                    .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                    .build()
            )
            .setBufferSizeInBytes(maxOf(minBuf, bytes))
            .setTransferMode(AudioTrack.MODE_STATIC)
            .build()
        try {
            track.write(pcm, 0, pcm.size)
            track.play()
            Thread.sleep((pcm.size * 1000L / rate) + 30L)
        } catch (_: Throwable) {
        } finally {
            runCatching { track.stop() }
            runCatching { track.release() }
        }
    }

    fun release() {
        runCatching { exec.shutdownNow() }
    }
}
