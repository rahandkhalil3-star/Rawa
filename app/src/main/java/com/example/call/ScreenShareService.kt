package com.example.call

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.hardware.display.DisplayManager
import android.hardware.display.VirtualDisplay
import android.media.projection.MediaProjection
import android.media.projection.MediaProjectionManager
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.view.Surface
import androidx.core.app.NotificationCompat
import com.example.R
import com.example.model.CallQualityPreset
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

object ScreenShareState {
    private val _isSharing = MutableStateFlow(false)
    val isSharing: StateFlow<Boolean> = _isSharing.asStateFlow()

    private val _activeResolutionLabel = MutableStateFlow("")
    val activeResolutionLabel: StateFlow<String> = _activeResolutionLabel.asStateFlow()

    @Volatile
    var pendingResultCode: Int? = null

    @Volatile
    var pendingResultData: Intent? = null

    @Volatile
    var pendingQuality: CallQualityPreset = CallQualityPreset.UHD_4K

    @Volatile
    var previewSurface: Surface? = null
        set(value) {
            field = value
            onSurfaceUpdated?.invoke(value)
        }

    @Volatile
    internal var onSurfaceUpdated: ((Surface?) -> Unit)? = null

    internal fun setSharing(sharing: Boolean, label: String = "") {
        _isSharing.value = sharing
        _activeResolutionLabel.value = label
    }
}

class ScreenShareService : Service() {

    private var mediaProjection: MediaProjection? = null
    private var virtualDisplay: VirtualDisplay? = null
    private var currentQuality: CallQualityPreset = CallQualityPreset.UHD_4K

    private val projectionCallback = object : MediaProjection.Callback() {
        override fun onStop() {
            stopProjectionAndSelf()
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            stopProjectionAndSelf()
            return START_NOT_STICKY
        }

        currentQuality = ScreenShareState.pendingQuality
        ensureNotificationChannel()
        val notification = buildNotification(currentQuality)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(
                NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION
            )
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }

        val resultCode = ScreenShareState.pendingResultCode
        val resultData = ScreenShareState.pendingResultData
        if (resultCode != null && resultData != null) {
            startProjection(resultCode, resultData)
        } else {
            stopProjectionAndSelf()
        }

        return START_NOT_STICKY
    }

    private fun startProjection(resultCode: Int, resultData: Intent) {
        val mgr = getSystemService(Context.MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
        val projection = mgr.getMediaProjection(resultCode, resultData)
        if (projection == null) {
            stopProjectionAndSelf()
            return
        }
        mediaProjection?.unregisterCallback(projectionCallback)
        mediaProjection?.stop()

        mediaProjection = projection
        projection.registerCallback(projectionCallback, Handler(Looper.getMainLooper()))

        ScreenShareState.onSurfaceUpdated = { surface ->
            updateVirtualDisplaySurface(surface)
        }

        val (width, height) = computeTargetSize(currentQuality)
        val density = resources.displayMetrics.densityDpi
        virtualDisplay?.release()
        virtualDisplay = projection.createVirtualDisplay(
            "RonaChatScreenShare",
            width,
            height,
            density,
            DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR,
            ScreenShareState.previewSurface,
            null,
            Handler(Looper.getMainLooper())
        )
        ScreenShareState.setSharing(true, "${currentQuality.shortBadge} (${width}×${height})")
    }

    private fun updateVirtualDisplaySurface(surface: Surface?) {
        val vd = virtualDisplay ?: return
        vd.surface = surface
    }

    private fun computeTargetSize(quality: CallQualityPreset): Pair<Int, Int> {
        val metrics = resources.displayMetrics
        val isPortrait = metrics.heightPixels >= metrics.widthPixels
        // Preserve orientation while hitting the requested resolution tier (up to 4K 2160x3840 / 3840x2160)
        return if (isPortrait) {
            quality.height to quality.width
        } else {
            quality.width to quality.height
        }
    }

    private fun stopProjectionAndSelf() {
        ScreenShareState.onSurfaceUpdated = null
        virtualDisplay?.release()
        virtualDisplay = null
        mediaProjection?.unregisterCallback(projectionCallback)
        mediaProjection?.stop()
        mediaProjection = null
        ScreenShareState.pendingResultCode = null
        ScreenShareState.pendingResultData = null
        ScreenShareState.setSharing(false, "")
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    override fun onDestroy() {
        super.onDestroy()
        virtualDisplay?.release()
        virtualDisplay = null
        mediaProjection?.unregisterCallback(projectionCallback)
        mediaProjection?.stop()
        mediaProjection = null
        ScreenShareState.onSurfaceUpdated = null
        ScreenShareState.setSharing(false, "")
    }

    private fun ensureNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            if (nm.getNotificationChannel(CHANNEL_ID) == null) {
                val channel = NotificationChannel(
                    CHANNEL_ID,
                    "هاوبەشکردنی شاشەی 4K",
                    NotificationManager.IMPORTANCE_LOW
                )
                nm.createNotificationChannel(channel)
            }
        }
    }

    private fun buildNotification(quality: CallQualityPreset): Notification {
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle("Good Tell • سکرین شەیر")
            .setContentText("هاوبەشکردنی شاشە بە کوالێتی ${quality.shortBadge} چالاکە")
            .setOngoing(true)
            .build()
    }

    companion object {
        private const val CHANNEL_ID = "ronachat_screen_share"
        private const val NOTIFICATION_ID = 4401
        private const val ACTION_STOP = "com.example.call.ACTION_STOP_SCREEN_SHARE"

        fun start(
            context: Context,
            resultCode: Int,
            data: Intent,
            quality: CallQualityPreset
        ) {
            ScreenShareState.pendingResultCode = resultCode
            ScreenShareState.pendingResultData = data
            ScreenShareState.pendingQuality = quality
            val intent = Intent(context, ScreenShareService::class.java)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
        }

        fun stop(context: Context) {
            val intent = Intent(context, ScreenShareService::class.java).apply {
                action = ACTION_STOP
            }
            context.startService(intent)
        }
    }
}
