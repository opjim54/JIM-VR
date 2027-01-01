package com.example.engine

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioTrack
import android.os.Build
import com.example.core.AmbientSoundProfile
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin
import kotlin.random.Random

/**
 * Low-CPU procedural stereo ambient soundscape engine for all 20 Virtual Places.
 * Handles Android AudioFocus, automatic pause when backgrounded, ducking during Cinema,
 * and smooth profile switching without bundling giant MP3 files.
 */
class AmbientAudioEngine(context: Context) {
    private val appContext = context.applicationContext
    private val audioManager = appContext.getSystemService(AudioManager::class.java)
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val sampleRate = 22050

    private var streamJob: Job? = null
    @Volatile private var activeProfile: AmbientSoundProfile? = null
    @Volatile private var masterVolume: Float = 0.9f
    @Volatile private var ambientVolume: Float = 0.45f
    @Volatile private var duckFactor: Float = 1f
    @Volatile private var paused: Boolean = false

    private val focusListener = AudioManager.OnAudioFocusChangeListener { change ->
        duckFactor = when (change) {
            AudioManager.AUDIOFOCUS_LOSS, AudioManager.AUDIOFOCUS_LOSS_TRANSIENT -> 0f
            AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK -> 0.25f
            else -> 1f
        }
    }
    private var focusRequest: AudioFocusRequest? = null

    fun setVolumes(master: Float, ambient: Float) {
        masterVolume = master.coerceIn(0f, 1f)
        ambientVolume = ambient.coerceIn(0f, 1f)
    }

    fun setDucked(ducked: Boolean) {
        duckFactor = if (ducked) 0.18f else 1f
    }

    fun startProfile(profile: AmbientSoundProfile) {
        if (activeProfile == profile && streamJob?.isActive == true) return
        activeProfile = profile
        if (paused) return
        restartStream(profile)
    }

    fun onPause() {
        paused = true
        stopStream()
    }

    fun onResume() {
        paused = false
        activeProfile?.let { restartStream(it) }
    }

    fun stop() {
        activeProfile = null
        stopStream()
    }

    private fun stopStream() {
        streamJob?.cancel()
        streamJob = null
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            focusRequest?.let { audioManager?.abandonAudioFocusRequest(it) }
        }
    }

    private fun requestFocus() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val req = focusRequest ?: AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                        .build(),
                )
                .setOnAudioFocusChangeListener(focusListener)
                .build()
                .also { focusRequest = it }
            audioManager?.requestAudioFocus(req)
        }
    }

    private fun restartStream(profile: AmbientSoundProfile) {
        stopStream()
        if (masterVolume * ambientVolume <= 0.01f) return
        requestFocus()
        streamJob = scope.launch {
            val chunkFrames = 2048
            val pcm = ShortArray(chunkFrames * 2)
            val minBuf = AudioTrack.getMinBufferSize(
                sampleRate,
                AudioFormat.CHANNEL_OUT_STEREO,
                AudioFormat.ENCODING_PCM_16BIT,
            ).coerceAtLeast(chunkFrames * 4)

            val track = runCatching {
                AudioTrack.Builder()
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
                    .setBufferSizeInBytes(minBuf)
                    .setTransferMode(AudioTrack.MODE_STREAM)
                    .build()
            }.getOrNull() ?: return@launch

            runCatching {
                track.play()
                var lpL = 0f
                var lpR = 0f
                var sampleIndex = 0L
                var birdEnv = 0f
                var birdPhase = 0.0
                var birdFreq = 2400.0
                var crackleEnv = 0f
                var thunderEnv = 0f
                val rng = Random(42)

                while (isActive && activeProfile == profile && !paused) {
                    val gain = (masterVolume * ambientVolume * duckFactor).coerceIn(0f, 1f) * 0.42f
                    if (gain <= 0.002f) {
                        pcm.fill(0)
                    } else {
                        for (i in 0 until chunkFrames) {
                            val t = sampleIndex.toDouble() / sampleRate.toDouble()
                            sampleIndex++
                            val whiteL = rng.nextFloat() * 2f - 1f
                            val whiteR = rng.nextFloat() * 2f - 1f
                            var outL = 0f
                            var outR = 0f

                            when (profile) {
                                AmbientSoundProfile.OCEAN_WAVES -> {
                                    val swell = (0.35 + 0.65 * (0.5 + 0.5 * sin(t * 0.45))).toFloat()
                                    val swell2 = (0.5 + 0.5 * sin(t * 0.28 + 1.1)).toFloat()
                                    lpL += (0.04f + 0.05f * swell) * (whiteL - lpL)
                                    lpR += (0.04f + 0.05f * swell2) * (whiteR - lpR)
                                    outL = lpL * (0.5f + swell * 0.6f)
                                    outR = lpR * (0.5f + swell2 * 0.6f)
                                }
                                AmbientSoundProfile.RAIN_THUNDER, AmbientSoundProfile.CYBER_RAIN -> {
                                    lpL += 0.24f * (whiteL - lpL)
                                    lpR += 0.24f * (whiteR - lpR)
                                    if (rng.nextInt(sampleRate * 14) == 0) thunderEnv = 0.9f
                                    thunderEnv *= 0.99985f
                                    val rumble = sin(t * 48.0 * 2.0 * PI).toFloat() * thunderEnv * 0.22f
                                    outL = lpL * 0.48f + rumble + whiteL * 0.04f
                                    outR = lpR * 0.48f + rumble + whiteR * 0.04f
                                    if (profile == AmbientSoundProfile.CYBER_RAIN) {
                                        val hum = (sin(t * 110.0) * 0.04 + sin(t * 165.0) * 0.025).toFloat()
                                        outL += hum
                                        outR += hum * 0.85f
                                    }
                                }
                                AmbientSoundProfile.FIREPLACE_CRACKLE -> {
                                    lpL += 0.06f * (whiteL - lpL)
                                    lpR += 0.06f * (whiteR - lpR)
                                    if (rng.nextInt(1400) == 0) crackleEnv = 0.7f + rng.nextFloat() * 0.3f
                                    crackleEnv *= 0.988f
                                    val pop = crackleEnv * (whiteL * 0.55f)
                                    outL = lpL * 0.42f + pop
                                    outR = lpR * 0.42f + pop * 0.8f
                                }
                                AmbientSoundProfile.SPACE_DRONE -> {
                                    val d1 = sin(t * 2.0 * PI * 55.0).toFloat()
                                    val d2 = sin(t * 2.0 * PI * 82.41 + sin(t * 0.2)).toFloat()
                                    val d3 = sin(t * 2.0 * PI * 110.12).toFloat()
                                    val lfo = (0.65 + 0.35 * sin(t * 0.18)).toFloat()
                                    outL = (d1 * 0.22f + d2 * 0.14f + d3 * 0.07f) * lfo
                                    outR = (d1 * 0.22f + d2 * 0.10f + d3 * 0.11f) * lfo
                                }
                                AmbientSoundProfile.UNDERWATER -> {
                                    lpL += 0.028f * (whiteL - lpL)
                                    lpR += 0.028f * (whiteR - lpR)
                                    val pulse = (0.6 + 0.4 * sin(t * 0.65)).toFloat()
                                    outL = lpL * 0.9f * pulse + sin(t * 72.0).toFloat() * 0.04f
                                    outR = lpR * 0.9f * pulse + sin(t * 73.5).toFloat() * 0.04f
                                }
                                AmbientSoundProfile.SNOW_WIND, AmbientSoundProfile.DESERT_WIND -> {
                                    val gust = (0.35 + 0.65 * (0.5 + 0.5 * sin(t * 0.24))).toFloat()
                                    lpL += (0.03f + 0.06f * gust) * (whiteL - lpL)
                                    lpR += (0.03f + 0.06f * gust) * (whiteR - lpR)
                                    outL = lpL * (0.45f + gust * 0.5f)
                                    outR = lpR * (0.45f + gust * 0.45f)
                                }
                                AmbientSoundProfile.WATERFALL -> {
                                    lpL += 0.18f * (whiteL - lpL)
                                    lpR += 0.18f * (whiteR - lpR)
                                    outL = lpL * 0.56f
                                    outR = lpR * 0.56f
                                }
                                AmbientSoundProfile.FOREST_BIRDS -> {
                                    lpL += 0.05f * (whiteL - lpL)
                                    lpR += 0.05f * (whiteR - lpR)
                                    if (rng.nextInt(sampleRate * 3) == 0 && birdEnv < 0.02f) {
                                        birdEnv = 0.26f
                                        birdFreq = 1900.0 + rng.nextDouble() * 1400.0
                                    }
                                    birdEnv *= 0.9992f
                                    birdPhase += 2.0 * PI * (birdFreq + sin(t * 28.0) * 260.0) / sampleRate
                                    val chirp = (sin(birdPhase) * birdEnv * exp(-birdEnv * 0.4)).toFloat()
                                    outL = lpL * 0.28f + chirp * 0.65f
                                    outR = lpR * 0.28f + chirp * 0.35f
                                }
                                AmbientSoundProfile.NIGHT_CRICKETS -> {
                                    val pulse = if (sin(t * 2.0 * PI * 3.1) > 0.25) 1f else 0f
                                    val cricket = (sin(t * 2.0 * PI * 3850.0) * 0.05 * pulse).toFloat()
                                    lpL += 0.03f * (whiteL - lpL)
                                    outL = lpL * 0.18f + cricket * 0.7f
                                    outR = lpL * 0.18f + cricket * 0.5f
                                }
                                AmbientSoundProfile.CITY_HUM -> {
                                    lpL += 0.025f * (whiteL - lpL)
                                    lpR += 0.025f * (whiteR - lpR)
                                    outL = lpL * 0.52f + sin(t * 60.0 * 2.0 * PI).toFloat() * 0.025f
                                    outR = lpR * 0.52f + sin(t * 62.0 * 2.0 * PI).toFloat() * 0.025f
                                }
                                AmbientSoundProfile.THEATER_AMBIENCE -> {
                                    lpL += 0.018f * (whiteL - lpL)
                                    outL = lpL * 0.26f + sin(t * 50.0 * 2.0 * PI).toFloat() * 0.015f
                                    outR = outL
                                }
                            }

                            pcm[i * 2] = ((outL * gain).coerceIn(-1f, 1f) * Short.MAX_VALUE).toInt().toShort()
                            pcm[i * 2 + 1] = ((outR * gain).coerceIn(-1f, 1f) * Short.MAX_VALUE).toInt().toShort()
                        }
                    }
                    track.write(pcm, 0, pcm.size)
                }
            }
            runCatching {
                track.stop()
                track.release()
            }
        }
    }
}
