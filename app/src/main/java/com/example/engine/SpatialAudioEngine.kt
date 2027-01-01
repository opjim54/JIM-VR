package com.example.engine

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.media.audiofx.EnvironmentalReverb
import android.media.audiofx.PresetReverb
import com.example.core.SpatialRoomPreset
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin

/**
 * Real Spatial 3D Audio Reverb engine supporting:
 * 1) Hardware Android EnvironmentalReverb / PresetReverb attached directly to media playback sessions.
 * 2) Zero-asset stereo binaural multi-tap reverb synthesizer for instant 3D head-tracked test pings
 *    and Kopa/VR environment feedback.
 */
class SpatialAudioEngine {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val sampleRate = 22050

    private var envReverb: EnvironmentalReverb? = null
    private var presetReverb: PresetReverb? = null
    private var attachedSessionId: Int = -1

    fun attachToMediaSession(
        audioSessionId: Int,
        enabled: Boolean,
        mix: Float,
        preset: SpatialRoomPreset,
    ) {
        if (audioSessionId <= 0) return
        if (attachedSessionId != audioSessionId) {
            releaseSessionEffects()
            attachedSessionId = audioSessionId
            runCatching {
                envReverb = EnvironmentalReverb(1, audioSessionId)
            }.onFailure {
                runCatching {
                    presetReverb = PresetReverb(1, audioSessionId)
                }
            }
        }
        updateMediaEffect(enabled, mix, preset)
    }

    fun updateMediaEffect(enabled: Boolean, mix: Float, preset: SpatialRoomPreset) {
        val clampedMix = mix.coerceIn(0f, 1f)
        envReverb?.let { fx ->
            runCatching {
                when (preset) {
                    SpatialRoomPreset.IMAX -> {
                        fx.decayTime = 2100
                        fx.decayHFRatio = 720.toShort()
                        fx.roomLevel = (-1000 + (clampedMix * 800)).toInt().toShort()
                        fx.reverbLevel = (-1400 + (clampedMix * 1600)).toInt().toShort()
                        fx.diffusion = 900.toShort()
                        fx.density = 880.toShort()
                    }
                    SpatialRoomPreset.HALL -> {
                        fx.decayTime = 2800
                        fx.decayHFRatio = 800.toShort()
                        fx.roomLevel = (-800 + (clampedMix * 650)).toInt().toShort()
                        fx.reverbLevel = (-1200 + (clampedMix * 1700)).toInt().toShort()
                        fx.diffusion = 950.toShort()
                        fx.density = 920.toShort()
                    }
                    SpatialRoomPreset.OPEN_AIR -> {
                        fx.decayTime = 1400
                        fx.decayHFRatio = 880.toShort()
                        fx.roomLevel = (-1400 + (clampedMix * 700)).toInt().toShort()
                        fx.reverbLevel = (-1800 + (clampedMix * 1400)).toInt().toShort()
                        fx.diffusion = 650.toShort()
                        fx.density = 520.toShort()
                    }
                    SpatialRoomPreset.STUDIO -> {
                        fx.decayTime = 780
                        fx.decayHFRatio = 650.toShort()
                        fx.roomLevel = (-1200 + (clampedMix * 700)).toInt().toShort()
                        fx.reverbLevel = (-1600 + (clampedMix * 1200)).toInt().toShort()
                        fx.diffusion = 800.toShort()
                        fx.density = 850.toShort()
                    }
                }
                fx.enabled = enabled
            }
        }
        presetReverb?.let { fx ->
            runCatching {
                fx.preset = when (preset) {
                    SpatialRoomPreset.IMAX -> PresetReverb.PRESET_LARGEROOM
                    SpatialRoomPreset.HALL -> PresetReverb.PRESET_LARGEHALL
                    SpatialRoomPreset.OPEN_AIR -> PresetReverb.PRESET_PLATE
                    SpatialRoomPreset.STUDIO -> PresetReverb.PRESET_MEDIUMROOM
                }
                fx.enabled = enabled
            }
        }
    }

    /**
     * Plays a lush stereo-panned binaural test chime processed through a real multi-tap
     * Schroeder-style delay reverb tail modulated by the listener's head yaw angle.
     */
    fun playSpatialTestPing(
        enabled: Boolean,
        mix: Float,
        preset: SpatialRoomPreset,
        headYawDeg: Float,
    ) {
        scope.launch {
            val pan = (headYawDeg / 45f).coerceIn(-0.85f, 0.85f)
            val tailMs = when (preset) {
                SpatialRoomPreset.IMAX -> 1100
                SpatialRoomPreset.HALL -> 1400
                SpatialRoomPreset.OPEN_AIR -> 780
                SpatialRoomPreset.STUDIO -> 450
            }
            val totalMs = if (enabled) 420 + tailMs else 420
            val frames = (sampleRate * totalMs) / 1000
            val left = FloatArray(frames)
            val right = FloatArray(frames)

            val gainL = ((1f - pan) * 0.5f).coerceIn(0.12f, 0.95f)
            val gainR = ((1f + pan) * 0.5f).coerceIn(0.12f, 0.95f)
            val itdSamples = (kotlin.math.abs(pan) * 0.0006f * sampleRate).toInt()
            val delayL = if (pan > 0f) itdSamples else 0
            val delayR = if (pan < 0f) itdSamples else 0

            val toneFrames = (sampleRate * 420) / 1000
            for (i in 0 until toneFrames) {
                val t = i.toDouble() / sampleRate
                val env = exp(-t * 6.5) * (1.0 - if (t < 0.012) (1.0 - t / 0.012) else 0.0)
                val sig = (
                    0.55 * sin(2.0 * PI * 523.25 * t) +
                        0.32 * sin(2.0 * PI * 659.25 * t) +
                        0.20 * sin(2.0 * PI * 783.99 * t)
                    ) * env * 0.42
                val li = i + delayL
                val ri = i + delayR
                if (li < frames) left[li] += (sig * gainL).toFloat()
                if (ri < frames) right[ri] += (sig * gainR).toFloat()
            }

            if (enabled && mix > 0.01f) {
                applyStereoReverbTail(left, right, mix.coerceIn(0f, 1f), preset)
            }

            val stereoPcm = ShortArray(frames * 2)
            for (i in 0 until frames) {
                stereoPcm[i * 2] = (left[i].coerceIn(-1f, 1f) * Short.MAX_VALUE).toInt().toShort()
                stereoPcm[i * 2 + 1] = (right[i].coerceIn(-1f, 1f) * Short.MAX_VALUE).toInt().toShort()
            }
            playStereoPcm(stereoPcm)
        }
    }

    fun applyStereoReverbTail(
        left: FloatArray,
        right: FloatArray,
        mix: Float,
        preset: SpatialRoomPreset,
    ) {
        val (tapsMs, feedback) = when (preset) {
            SpatialRoomPreset.IMAX -> intArrayOf(68, 127, 211, 317) to 0.56f
            SpatialRoomPreset.HALL -> intArrayOf(92, 163, 257, 389) to 0.62f
            SpatialRoomPreset.OPEN_AIR -> intArrayOf(53, 118, 199) to 0.44f
            SpatialRoomPreset.STUDIO -> intArrayOf(29, 57, 94) to 0.36f
        }
        val wetScale = mix * 0.55f
        for (tapIdx in tapsMs.indices) {
            val delay = (tapsMs[tapIdx] * sampleRate) / 1000
            val tapGain = wetScale * (feedback * (1f - tapIdx * 0.14f)).coerceAtLeast(0.12f)
            for (i in delay until left.size) {
                // Cross-feed stereo reflections for spacious 3D immersion
                val srcL = left[i - delay]
                val srcR = right[i - delay]
                left[i] += (srcL * 0.65f + srcR * 0.35f) * tapGain
                right[i] += (srcR * 0.65f + srcL * 0.35f) * tapGain
            }
        }
    }

    private fun playStereoPcm(pcm: ShortArray) {
        runCatching {
            val track = AudioTrack.Builder()
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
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
            Thread.sleep((pcm.size / 2 * 1000L / sampleRate) + 40L)
            track.stop()
            track.release()
        }
    }

    fun playDirectionalSfx(
        freqStart: Double,
        freqEnd: Double,
        durationMs: Int,
        sourceAzimuthDeg: Float,
        headYawDeg: Float,
        enabled: Boolean,
        reverbMix: Float,
        preset: SpatialRoomPreset,
        masterVolume: Float = 0.9f,
    ) {
        if (!enabled && masterVolume <= 0.01f) return
        scope.launch {
            val relDeg = ((sourceAzimuthDeg - headYawDeg + 540f) % 360f) - 180f
            val pan = (relDeg / 75f).coerceIn(-0.88f, 0.88f)
            val tailMs = if (enabled && reverbMix > 0.04f) 380 else 0
            val totalFrames = (sampleRate * (durationMs + tailMs)) / 1000
            val toneFrames = ((sampleRate * durationMs) / 1000).coerceAtLeast(1)
            val left = FloatArray(totalFrames)
            val right = FloatArray(totalFrames)
            val gainL = ((1f - pan) * 0.5f).coerceIn(0.10f, 0.95f)
            val gainR = ((1f + pan) * 0.5f).coerceIn(0.10f, 0.95f)
            var phase = 0.0
            for (i in 0 until toneFrames) {
                val t = i.toDouble() / toneFrames.toDouble()
                val freq = freqStart + (freqEnd - freqStart) * t
                val env = exp(-t * 4.5) * (if (t < 0.05) t / 0.05 else 1.0)
                phase += 2.0 * PI * freq / sampleRate
                val sample = (sin(phase) * env * 0.34 * masterVolume.coerceIn(0f, 1f)).toFloat()
                left[i] = sample * gainL
                right[i] = sample * gainR
            }
            if (enabled && reverbMix > 0.04f) {
                applyStereoReverbTail(left, right, reverbMix.coerceIn(0f, 1f), preset)
            }
            val pcm = ShortArray(totalFrames * 2)
            for (i in 0 until totalFrames) {
                pcm[i * 2] = (left[i].coerceIn(-1f, 1f) * Short.MAX_VALUE).toInt().toShort()
                pcm[i * 2 + 1] = (right[i].coerceIn(-1f, 1f) * Short.MAX_VALUE).toInt().toShort()
            }
            playStereoPcm(pcm)
        }
    }

    fun releaseSessionEffects() {
        runCatching { envReverb?.release() }
        envReverb = null
        runCatching { presetReverb?.release() }
        presetReverb = null
        attachedSessionId = -1
    }
}
