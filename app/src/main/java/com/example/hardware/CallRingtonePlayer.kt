package com.example.hardware

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.media.Ringtone
import android.media.RingtoneManager
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.util.Log
import com.example.model.DeviceRingerState
import com.example.model.RingtonePreset
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin

class CallRingtonePlayer(context: Context) {
    private val appContext = context.applicationContext
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val _isPlayingRingtone = MutableStateFlow(false)
    val isPlayingRingtone: StateFlow<Boolean> = _isPlayingRingtone.asStateFlow()

    private var ringtoneJob: Job? = null
    private var systemRingtone: Ringtone? = null

    fun startRinging(ringerState: DeviceRingerState, preset: RingtonePreset) {
        stopRinging()
        if (ringerState == DeviceRingerState.SILENT) {
            return
        }

        _isPlayingRingtone.value = true
        ringtoneJob = scope.launch {
            try {
                if (ringerState == DeviceRingerState.VIBRATE) {
                    while (isActive) {
                        vibratePulse(longArrayOf(0, 450, 550))
                        delay(1100L)
                    }
                    return@launch
                }

                // Normal ringer mode: play audio ringtone + gentle vibration
                if (preset == RingtonePreset.SYSTEM_DEFAULT) {
                    val uri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE)
                        ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
                    val rt = uri?.let { RingtoneManager.getRingtone(appContext, it) }
                    if (rt != null) {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                            rt.isLooping = true
                        }
                        rt.audioAttributes = AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_NOTIFICATION_RINGTONE)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                            .build()
                        systemRingtone = rt
                        rt.play()
                        while (isActive) {
                            vibratePulse(longArrayOf(0, 350, 850))
                            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P && !rt.isPlaying) {
                                rt.play()
                            }
                            delay(1300L)
                        }
                        return@launch
                    }
                }

                // Built-in synthesized pleasant Messenger-style / Crystal / Classic ringtones
                while (isActive) {
                    vibratePulse(longArrayOf(0, 320, 400))
                    playPresetChimeOnce(preset)
                    delay(950L)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "Ringtone playback error: ${e.message}")
            } finally {
                stopHardwareSide()
                _isPlayingRingtone.value = false
            }
        }
    }

    fun previewRingtone(preset: RingtonePreset) {
        stopRinging()
        _isPlayingRingtone.value = true
        ringtoneJob = scope.launch {
            try {
                if (preset == RingtonePreset.SYSTEM_DEFAULT) {
                    val uri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE)
                    val rt = uri?.let { RingtoneManager.getRingtone(appContext, it) }
                    if (rt != null) {
                        rt.audioAttributes = AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_NOTIFICATION_RINGTONE)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                            .build()
                        systemRingtone = rt
                        rt.play()
                        delay(3000L)
                        return@launch
                    }
                }
                playPresetChimeOnce(preset)
                delay(450L)
                if (isActive) {
                    playPresetChimeOnce(preset)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "Preview ringtone error: ${e.message}")
            } finally {
                stopHardwareSide()
                _isPlayingRingtone.value = false
            }
        }
    }

    fun stopRinging() {
        ringtoneJob?.cancel()
        ringtoneJob = null
        stopHardwareSide()
        _isPlayingRingtone.value = false
    }

    private fun stopHardwareSide() {
        try {
            systemRingtone?.stop()
        } catch (_: Exception) {
        }
        systemRingtone = null
        try {
            getVibrator()?.cancel()
        } catch (_: Exception) {
        }
    }

    private fun playPresetChimeOnce(preset: RingtonePreset) {
        val sampleRate = 22050
        val pcm = when (preset) {
            RingtonePreset.RONA_MELODY -> buildMelodyPcm(
                sampleRate = sampleRate,
                notesHz = listOf(587.33, 739.99, 880.00, 1174.66), // D5 - F#5 - A5 - D6
                noteMs = 155,
                gapMs = 35
            )
            RingtonePreset.CRYSTAL_CHIME -> buildMelodyPcm(
                sampleRate = sampleRate,
                notesHz = listOf(659.25, 830.61, 987.77, 1318.51), // E5 - G#5 - B5 - E6
                noteMs = 130,
                gapMs = 25
            )
            RingtonePreset.CLASSIC_BELL, RingtonePreset.SYSTEM_DEFAULT -> buildClassicBellPcm(sampleRate)
        }

        val minBuf = AudioTrack.getMinBufferSize(
            sampleRate,
            AudioFormat.CHANNEL_OUT_MONO,
            AudioFormat.ENCODING_PCM_16BIT
        ).coerceAtLeast(pcm.size * 2)

        val track = AudioTrack.Builder()
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_NOTIFICATION_RINGTONE)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build()
            )
            .setAudioFormat(
                AudioFormat.Builder()
                    .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                    .setSampleRate(sampleRate)
                    .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                    .build()
            )
            .setBufferSizeInBytes(minBuf)
            .setTransferMode(AudioTrack.MODE_STATIC)
            .build()

        try {
            track.write(pcm, 0, pcm.size)
            track.play()
            val durationMs = (pcm.size * 1000L) / sampleRate
            Thread.sleep(durationMs + 60L)
        } finally {
            try {
                track.stop()
            } catch (_: Exception) {
            }
            track.release()
        }
    }

    private fun buildMelodyPcm(
        sampleRate: Int,
        notesHz: List<Double>,
        noteMs: Int,
        gapMs: Int
    ): ShortArray {
        val noteSamples = (sampleRate * noteMs) / 1000
        val gapSamples = (sampleRate * gapMs) / 1000
        val total = notesHz.size * (noteSamples + gapSamples)
        val out = ShortArray(total)
        var offset = 0
        for (freq in notesHz) {
            for (i in 0 until noteSamples) {
                val t = i.toDouble() / sampleRate
                val attack = (i.toDouble() / (sampleRate * 0.015)).coerceAtMost(1.0)
                val decay = exp(-4.2 * t)
                val fundamental = sin(2.0 * PI * freq * t)
                val harmonic = 0.25 * sin(2.0 * PI * (freq * 2.0) * t)
                val sample = (fundamental + harmonic) * attack * decay * 0.65
                out[offset + i] = (sample * Short.MAX_VALUE).toInt()
                    .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
                    .toShort()
            }
            offset += noteSamples + gapSamples
        }
        return out
    }

    private fun buildClassicBellPcm(sampleRate: Int): ShortArray {
        val ringSamples = (sampleRate * 420) / 1000
        val gapSamples = (sampleRate * 160) / 1000
        val out = ShortArray(ringSamples * 2 + gapSamples)
        fun fillRing(start: Int) {
            for (i in 0 until ringSamples) {
                val t = i.toDouble() / sampleRate
                val modulation = 0.6 + 0.4 * sin(2.0 * PI * 20.0 * t)
                val carrier = 0.55 * sin(2.0 * PI * 880.0 * t) + 0.45 * sin(2.0 * PI * 1108.73 * t)
                val env = (i.toDouble() / (sampleRate * 0.01)).coerceAtMost(1.0) *
                    (((ringSamples - i).toDouble()) / (sampleRate * 0.03)).coerceAtMost(1.0)
                val sample = carrier * modulation * env * 0.6
                out[start + i] = (sample * Short.MAX_VALUE).toInt()
                    .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
                    .toShort()
            }
        }
        fillRing(0)
        fillRing(ringSamples + gapSamples)
        return out
    }

    private fun vibratePulse(timings: LongArray) {
        val vibrator = getVibrator() ?: return
        if (!vibrator.hasVibrator()) return
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                vibrator.vibrate(VibrationEffect.createWaveform(timings, -1))
            } else {
                @Suppress("DEPRECATION")
                vibrator.vibrate(timings, -1)
            }
        } catch (e: Exception) {
            Log.w(TAG, "Vibration failed: ${e.message}")
        }
    }

    private fun getVibrator(): Vibrator? {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val vm = appContext.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
            vm?.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            appContext.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        }
    }

    private companion object {
        const val TAG = "CallRingtonePlayer"
    }
}
