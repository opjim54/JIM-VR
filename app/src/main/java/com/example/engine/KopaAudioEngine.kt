package com.example.engine

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import com.example.core.SpatialRoomPreset
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin

/**
 * Zero-asset procedural PCM AudioTrack synthesizer for Kopa katana slicing game.
 * Supports optional Spatial 3D Reverb tail processing via SpatialAudioEngine.
 */
class KopaAudioEngine(private val spatialAudio: SpatialAudioEngine = SpatialAudioEngine()) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val sampleRate = 22050

    fun playSlice(
        enabled: Boolean,
        combo: Int,
        spatialEnabled: Boolean = true,
        reverbMix: Float = 0.55f,
        preset: SpatialRoomPreset = SpatialRoomPreset.OPEN_AIR,
    ) {
        if (!enabled) return
        val baseFreq = 480.0 + (combo.coerceAtMost(10) * 52.0)
        playTone(baseFreq * 1.4, baseFreq * 0.72, 110, 0.28, spatialEnabled, reverbMix, preset)
    }

    fun playGolden(
        enabled: Boolean,
        spatialEnabled: Boolean = true,
        reverbMix: Float = 0.55f,
        preset: SpatialRoomPreset = SpatialRoomPreset.OPEN_AIR,
    ) {
        if (!enabled) return
        scope.launch {
            playStereoBuffer(synthesizeSweep(660.0, 990.0, 120, 0.28), spatialEnabled, reverbMix, preset)
            playStereoBuffer(synthesizeSweep(990.0, 1320.0, 160, 0.25), spatialEnabled, reverbMix, preset)
        }
    }

    fun playBomb(
        enabled: Boolean,
        spatialEnabled: Boolean = true,
        reverbMix: Float = 0.55f,
        preset: SpatialRoomPreset = SpatialRoomPreset.OPEN_AIR,
    ) {
        if (!enabled) return
        playTone(165.0, 48.0, 240, 0.40, spatialEnabled, reverbMix, preset)
    }

    fun playLevelUp(
        enabled: Boolean,
        spatialEnabled: Boolean = true,
        reverbMix: Float = 0.55f,
        preset: SpatialRoomPreset = SpatialRoomPreset.OPEN_AIR,
    ) {
        if (!enabled) return
        scope.launch {
            playStereoBuffer(synthesizeSweep(523.25, 523.25, 90, 0.25), spatialEnabled, reverbMix, preset)
            playStereoBuffer(synthesizeSweep(659.25, 659.25, 90, 0.25), spatialEnabled, reverbMix, preset)
            playStereoBuffer(synthesizeSweep(783.99, 1046.5, 220, 0.28), spatialEnabled, reverbMix, preset)
        }
    }

    private fun playTone(
        startFreq: Double,
        endFreq: Double,
        durationMs: Int,
        volume: Double,
        spatialEnabled: Boolean,
        reverbMix: Float,
        preset: SpatialRoomPreset,
    ) {
        scope.launch {
            playStereoBuffer(
                synthesizeSweep(startFreq, endFreq, durationMs, volume),
                spatialEnabled,
                reverbMix,
                preset,
            )
        }
    }

    private fun synthesizeSweep(
        startFreq: Double,
        endFreq: Double,
        durationMs: Int,
        volume: Double,
    ): FloatArray {
        val count = ((sampleRate * durationMs) / 1000).coerceAtLeast(1)
        val out = FloatArray(count)
        var phase = 0.0
        for (i in 0 until count) {
            val t = i.toDouble() / count.toDouble()
            val freq = startFreq + (endFreq - startFreq) * t
            val env = exp(-t * 4.2) * (1.0 - (if (t < 0.04) (1.0 - t / 0.04) else 0.0))
            phase += 2.0 * PI * freq / sampleRate
            out[i] = (sin(phase) * env * volume).toFloat()
        }
        return out
    }

    private fun playStereoBuffer(
        mono: FloatArray,
        spatialEnabled: Boolean,
        reverbMix: Float,
        preset: SpatialRoomPreset,
    ) {
        runCatching {
            val tailFrames = if (spatialEnabled && reverbMix > 0.05f) (sampleRate * 420) / 1000 else 0
            val total = mono.size + tailFrames
            val left = FloatArray(total)
            val right = FloatArray(total)
            for (i in mono.indices) {
                left[i] = mono[i]
                right[i] = mono[i]
            }
            if (spatialEnabled && reverbMix > 0.05f) {
                spatialAudio.applyStereoReverbTail(left, right, reverbMix.coerceIn(0f, 1f), preset)
            }
            val pcm = ShortArray(total * 2)
            for (i in 0 until total) {
                pcm[i * 2] = (left[i].coerceIn(-1f, 1f) * Short.MAX_VALUE).toInt().toShort()
                pcm[i * 2 + 1] = (right[i].coerceIn(-1f, 1f) * Short.MAX_VALUE).toInt().toShort()
            }
            val track = AudioTrack.Builder()
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_GAME)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build(),
                )
                .setAudioFormat(
                    AudioFormat.Builder()
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setSampleRate(sampleRate)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_STEREO)
                        .build(),
                )
                .setBufferSizeInBytes(pcm.size * 2)
                .setTransferMode(AudioTrack.MODE_STATIC)
                .build()
            track.write(pcm, 0, pcm.size)
            track.play()
            Thread.sleep((total * 1000L / sampleRate) + 40L)
            track.stop()
            track.release()
        }
    }
}
