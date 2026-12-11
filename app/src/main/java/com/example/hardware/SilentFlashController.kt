package com.example.hardware

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.media.AudioManager
import android.util.Log
import com.example.model.AppPreferences
import com.example.model.DeviceRingerState
import com.example.model.FlashPattern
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

class SilentFlashController(context: Context) {
    private val appContext = context.applicationContext
    private val audioManager = appContext.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    private val cameraManager = appContext.getSystemService(Context.CAMERA_SERVICE) as CameraManager
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    private val rearFlashCameraId: String? = resolveFlashCameraId()
    val hasHardwareFlash: Boolean = rearFlashCameraId != null

    private val _ringerState = MutableStateFlow(readCurrentRingerState())
    val ringerState: StateFlow<DeviceRingerState> = _ringerState.asStateFlow()

    private val _isFlashBlinking = MutableStateFlow(false)
    val isFlashBlinking: StateFlow<Boolean> = _isFlashBlinking.asStateFlow()

    private val _isTorchLitNow = MutableStateFlow(false)
    val isTorchLitNow: StateFlow<Boolean> = _isTorchLitNow.asStateFlow()

    private val _isManualTestActive = MutableStateFlow(false)
    val isManualTestActive: StateFlow<Boolean> = _isManualTestActive.asStateFlow()

    private var blinkJob: Job? = null
    private var receiverRegistered = false

    private val ringerReceiver = object : BroadcastReceiver() {
        override fun onReceive(ctx: Context?, intent: Intent?) {
            if (intent?.action == AudioManager.RINGER_MODE_CHANGED_ACTION) {
                _ringerState.value = readCurrentRingerState()
            }
        }
    }

    init {
        registerRingerReceiver()
    }

    private fun registerRingerReceiver() {
        if (receiverRegistered) return
        try {
            appContext.registerReceiver(
                ringerReceiver,
                IntentFilter(AudioManager.RINGER_MODE_CHANGED_ACTION)
            )
            receiverRegistered = true
        } catch (e: Exception) {
            Log.w(TAG, "Unable to register ringer mode receiver: ${e.message}")
        }
    }

    fun refreshRingerState(): DeviceRingerState {
        val current = readCurrentRingerState()
        _ringerState.value = current
        return current
    }

    private fun readCurrentRingerState(): DeviceRingerState =
        when (audioManager.ringerMode) {
            AudioManager.RINGER_MODE_SILENT -> DeviceRingerState.SILENT
            AudioManager.RINGER_MODE_VIBRATE -> DeviceRingerState.VIBRATE
            else -> DeviceRingerState.NORMAL
        }

    fun shouldFlashForIncomingCall(preferences: AppPreferences): Boolean {
        val state = refreshRingerState()
        return when (state) {
            DeviceRingerState.SILENT -> preferences.flashOnSilent
            DeviceRingerState.VIBRATE -> preferences.flashOnVibrate
            DeviceRingerState.NORMAL -> false
        }
    }

    fun startIncomingCallFlash(pattern: FlashPattern) {
        if (blinkJob?.isActive == true) return
        _isFlashBlinking.value = true
        blinkJob = scope.launch {
            try {
                while (isActive) {
                    when (pattern) {
                        FlashPattern.SOS -> {
                            repeat(3) { pulse(150L, 120L) }
                            delay(220L)
                            repeat(3) { pulse(420L, 140L) }
                            delay(220L)
                            repeat(3) { pulse(150L, 120L) }
                            delay(450L)
                        }
                        else -> pulse(pattern.onMs, pattern.offMs)
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } finally {
                setTorchSafe(false)
                _isFlashBlinking.value = false
            }
        }
    }

    private suspend fun pulse(onMs: Long, offMs: Long) {
        setTorchSafe(true)
        delay(onMs)
        setTorchSafe(false)
        delay(offMs)
    }

    fun stopIncomingCallFlash() {
        blinkJob?.cancel()
        blinkJob = null
        setTorchSafe(false)
        _isFlashBlinking.value = false
    }

    fun toggleManualTorchTest() {
        val next = !_isManualTestActive.value
        _isManualTestActive.value = next
        if (next) {
            startIncomingCallFlash(FlashPattern.PULSE)
        } else {
            stopIncomingCallFlash()
        }
    }

    private fun setTorchSafe(enabled: Boolean) {
        _isTorchLitNow.value = enabled
        val id = rearFlashCameraId ?: return
        try {
            cameraManager.setTorchMode(id, enabled)
        } catch (e: Exception) {
            Log.w(TAG, "setTorchMode($enabled) unavailable on device: ${e.message}")
        }
    }

    private fun resolveFlashCameraId(): String? = try {
        cameraManager.cameraIdList.firstOrNull { id ->
            val chars = cameraManager.getCameraCharacteristics(id)
            val hasFlash = chars.get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
            val lensFacing = chars.get(CameraCharacteristics.LENS_FACING)
            hasFlash && (lensFacing == CameraCharacteristics.LENS_FACING_BACK || lensFacing == null)
        } ?: cameraManager.cameraIdList.firstOrNull { id ->
            cameraManager.getCameraCharacteristics(id).get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
        }
    } catch (e: Exception) {
        Log.w(TAG, "Failed to inspect camera flash hardware: ${e.message}")
        null
    }

    fun release() {
        stopIncomingCallFlash()
        if (receiverRegistered) {
            try {
                appContext.unregisterReceiver(ringerReceiver)
            } catch (_: Exception) {
            }
            receiverRegistered = false
        }
    }

    private companion object {
        const val TAG = "SilentFlashController"
    }
}
