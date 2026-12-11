package com.example.ui.screens

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.pm.PackageManager
import android.hardware.camera2.CaptureRequest
import android.media.projection.MediaProjectionManager
import android.os.Build
import android.util.Range
import android.util.Size
import android.view.SurfaceHolder
import android.view.SurfaceView
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.OptIn as AndroidXOptIn
import androidx.camera.camera2.interop.Camera2Interop
import androidx.camera.camera2.interop.ExperimentalCamera2Interop
import androidx.camera.core.CameraSelector
import androidx.camera.core.Preview
import androidx.camera.core.resolutionselector.ResolutionSelector
import androidx.camera.core.resolutionselector.ResolutionStrategy
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.CallEnd
import androidx.compose.material.icons.rounded.Cameraswitch
import androidx.compose.material.icons.rounded.Hd
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MicOff
import androidx.compose.material.icons.rounded.ScreenShare
import androidx.compose.material.icons.rounded.StopScreenShare
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material.icons.rounded.VideocamOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.call.ScreenShareService
import com.example.call.ScreenShareState
import com.example.hardware.NetworkStatus
import com.example.model.CallQualityPreset
import com.example.model.CallSession
import com.example.model.CallType
import com.example.ui.components.UserAvatar
import com.example.ui.theme.AmberFlash
import com.example.ui.theme.CobaltDark
import com.example.ui.theme.CrimsonDecline
import com.example.ui.theme.CyanAccent
import com.example.ui.theme.EmeraldOnline

@AndroidXOptIn(ExperimentalCamera2Interop::class)
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ActiveCallScreen(
    call: CallSession,
    currentUserId: String,
    preferredQuality: CallQualityPreset,
    networkStatus: NetworkStatus = NetworkStatus.FAST,
    audioPriorityLowData: Boolean = true,
    onToggleAudioPriorityLowData: (Boolean) -> Unit = {},
    onSelectQuality: (CallQualityPreset) -> Unit,
    onSwitchCallMode: (CallType, CallQualityPreset) -> Unit,
    onEndCall: () -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val isSharingScreen by ScreenShareState.isSharing.collectAsStateWithLifecycle()
    val shareResolutionLabel by ScreenShareState.activeResolutionLabel.collectAsStateWithLifecycle()

    val peerName = if (call.callerId == currentUserId && call.calleeId != currentUserId) {
        call.calleeName
    } else {
        call.callerName
    }

    var activeMode by remember(call.id, call.callType) { mutableStateOf(call.resolvedCallType()) }
    var activeQuality by remember(call.id, call.qualityPreset) {
        mutableStateOf(
            if (call.qualityPreset.isNotBlank()) call.resolvedQualityPreset() else preferredQuality
        )
    }
    val effectiveQuality = when {
        activeQuality == CallQualityPreset.ECO_LOW_DATA -> CallQualityPreset.ECO_LOW_DATA
        audioPriorityLowData && networkStatus == NetworkStatus.SLOW -> CallQualityPreset.ECO_LOW_DATA
        audioPriorityLowData && networkStatus == NetworkStatus.MODERATE &&
            (activeQuality == CallQualityPreset.UHD_4K || activeQuality == CallQualityPreset.QHD_2K) ->
            CallQualityPreset.HD_720P
        else -> activeQuality
    }
    var useFrontCamera by remember { mutableStateOf(true) }
    var isMicMuted by remember { mutableStateOf(false) }
    var isCameraPaused by remember { mutableStateOf(false) }
    var showQualitySheet by remember { mutableStateOf(false) }
    var actualCameraResolution by remember { mutableStateOf("") }

    var hasCameraPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                PackageManager.PERMISSION_GRANTED
        )
    }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasCameraPermission = granted
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { _ -> }

    val screenCaptureLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK && result.data != null) {
            ScreenShareService.start(context, result.resultCode, result.data!!, effectiveQuality)
            activeMode = CallType.SCREEN_SHARE
            onSwitchCallMode(CallType.SCREEN_SHARE, effectiveQuality)
        }
    }

    fun launchScreenShare() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
        val mgr = context.getSystemService(Context.MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
        screenCaptureLauncher.launch(mgr.createScreenCaptureIntent())
    }

    LaunchedEffect(activeMode) {
        if (activeMode == CallType.VIDEO && !hasCameraPermission) {
            cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
        }
    }

    DisposableEffect(call.id) {
        onDispose {
            if (ScreenShareState.isSharing.value) {
                ScreenShareService.stop(context)
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(Color(0xFF060E24), CobaltDark, Color(0xFF040814))
                )
            )
            .windowInsetsPadding(WindowInsets.safeDrawing)
    ) {
        // Video / Screen-Share Live Surface
        when {
            activeMode == CallType.SCREEN_SHARE -> {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    if (isSharingScreen) {
                        AndroidView(
                            factory = { ctx ->
                                SurfaceView(ctx).apply {
                                    holder.addCallback(object : SurfaceHolder.Callback {
                                        override fun surfaceCreated(holder: SurfaceHolder) {
                                            ScreenShareState.previewSurface = holder.surface
                                        }

                                        override fun surfaceChanged(
                                            holder: SurfaceHolder,
                                            format: Int,
                                            width: Int,
                                            height: Int
                                        ) {
                                            ScreenShareState.previewSurface = holder.surface
                                        }

                                        override fun surfaceDestroyed(holder: SurfaceHolder) {
                                            ScreenShareState.previewSurface = null
                                        }
                                    })
                                }
                            },
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(top = 84.dp, bottom = 148.dp, start = 16.dp, end = 16.dp)
                                .clip(RoundedCornerShape(24.dp))
                        )
                    } else {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(14.dp),
                            modifier = Modifier.padding(24.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.ScreenShare,
                                contentDescription = null,
                                tint = CyanAccent,
                                modifier = Modifier.size(64.dp)
                            )
                            Text(
                                text = "سکرین شەیر بە کوالێتی ${activeQuality.shortBadge}",
                                color = Color.White,
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "ئامادەیە بۆ هاوبەشکردنی شاشە بە وردی ${activeQuality.width}×${activeQuality.height}",
                                color = Color.White.copy(alpha = 0.78f),
                                style = MaterialTheme.typography.bodyMedium
                            )
                            Button(
                                onClick = { launchScreenShare() },
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier.testTag("start_screen_share_button")
                            ) {
                                Icon(Icons.Rounded.ScreenShare, contentDescription = null)
                                Spacer(Modifier.width(8.dp))
                                Text("دەستپێکردنی سکرین شەیر")
                            }
                        }
                    }
                }
            }

            activeMode == CallType.VIDEO && !isCameraPaused -> {
                if (hasCameraPermission) {
                    val previewView = remember { PreviewView(context) }
                    AndroidView(
                        factory = { previewView },
                        modifier = Modifier.fillMaxSize()
                    )

                    LaunchedEffect(useFrontCamera, effectiveQuality) {
                        val cameraProviderFuture = ProcessCameraProvider.getInstance(context)
                        cameraProviderFuture.addListener({
                            runCatching {
                                val provider = cameraProviderFuture.get()
                                val selector = if (useFrontCamera) {
                                    CameraSelector.DEFAULT_FRONT_CAMERA
                                } else {
                                    CameraSelector.DEFAULT_BACK_CAMERA
                                }
                                val resSelector = ResolutionSelector.Builder()
                                    .setResolutionStrategy(
                                        ResolutionStrategy(
                                            Size(effectiveQuality.width, effectiveQuality.height),
                                            ResolutionStrategy.FALLBACK_RULE_CLOSEST_HIGHER_THEN_LOWER
                                        )
                                    )
                                    .build()
                                val previewBuilder = Preview.Builder()
                                    .setResolutionSelector(resSelector)

                                // In Low-Data / Slow-Net mode, cap camera to 15fps so voice bandwidth never starves
                                if (effectiveQuality == CallQualityPreset.ECO_LOW_DATA) {
                                    runCatching {
                                        Camera2Interop.Extender(previewBuilder)
                                            .setCaptureRequestOption(
                                                CaptureRequest.CONTROL_AE_TARGET_FPS_RANGE,
                                                Range(12, 15)
                                            )
                                    }
                                }

                                val preview = previewBuilder
                                    .build()
                                    .also { it.surfaceProvider = previewView.surfaceProvider }

                                provider.unbindAll()
                                provider.bindToLifecycle(lifecycleOwner, selector, preview)
                                val res = preview.resolutionInfo?.resolution
                                actualCameraResolution = if (res != null) {
                                    "${res.width}×${res.height}"
                                } else {
                                    "${effectiveQuality.width}×${effectiveQuality.height}"
                                }
                            }
                        }, ContextCompat.getMainExecutor(context))
                    }
                } else {
                    Column(
                        modifier = Modifier
                            .align(Alignment.Center)
                            .padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Videocam,
                            contentDescription = null,
                            tint = CyanAccent,
                            modifier = Modifier.size(60.dp)
                        )
                        Text(
                            text = "ڕێگەپێدانی کامێرا پێویستە بۆ پەیوەندیی 4K",
                            color = Color.White,
                            style = MaterialTheme.typography.titleMedium
                        )
                        Button(
                            onClick = { cameraPermissionLauncher.launch(Manifest.permission.CAMERA) }
                        ) {
                            Text("ڕێگەدان بە کامێرا")
                        }
                    }
                }
            }

            else -> {
                Column(
                    modifier = Modifier.align(Alignment.Center),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    UserAvatar(
                        name = peerName,
                        photoUrl = call.callerPhotoUrl,
                        size = 128.dp,
                        showOnlineBadge = true
                    )
                    Text(
                        text = peerName,
                        color = Color.White,
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "پەیوەندیی چالاک • ${activeQuality.shortBadge}",
                        color = EmeraldOnline,
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
            }
        }

        // Top Bar: Peer Name + Live Quality Selector Chip
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.TopCenter)
                .background(Color.Black.copy(alpha = 0.45f))
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = peerName,
                    color = Color.White,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                val detail = when {
                    effectiveQuality == CallQualityPreset.ECO_LOW_DATA && activeQuality != CallQualityPreset.ECO_LOW_DATA ->
                        "پێشینەی دەنگ (خەتی خاو) • $actualCameraResolution • 15fps"
                    isSharingScreen -> "سکرین شەیر: $shareResolutionLabel"
                    activeMode == CallType.VIDEO && actualCameraResolution.isNotEmpty() ->
                        "کامێرا: $actualCameraResolution"
                    else -> effectiveQuality.labelKu
                }
                Text(
                    text = detail,
                    color = if (effectiveQuality == CallQualityPreset.ECO_LOW_DATA) EmeraldOnline else CyanAccent,
                    style = MaterialTheme.typography.labelSmall
                )
            }

            Surface(
                onClick = { showQualitySheet = !showQualitySheet },
                color = AmberFlash.copy(alpha = 0.22f),
                shape = RoundedCornerShape(50),
                modifier = Modifier.testTag("call_quality_chip")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Hd,
                        contentDescription = "هەڵبژاردنی کوالێتی",
                        tint = AmberFlash,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = effectiveQuality.shortBadge,
                        color = Color.White,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }

        // Expandable Quality Chooser Overlay
        if (showQualitySheet) {
            Surface(
                color = Color(0xFF0E1A36),
                shape = RoundedCornerShape(20.dp),
                tonalElevation = 8.dp,
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 74.dp, start = 16.dp, end = 16.dp)
                    .fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "کوالێتی پەیوەندی و دۆخی خەتی خاو:",
                        color = Color.White,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Surface(
                        onClick = { onToggleAudioPriorityLowData(!audioPriorityLowData) },
                        color = if (audioPriorityLowData) EmeraldOnline.copy(alpha = 0.22f) else Color.White.copy(alpha = 0.12f),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "دۆخی پێشینەی دەنگ لە خەتی خاودا (${networkStatus.labelKu})",
                                color = Color.White,
                                style = MaterialTheme.typography.labelMedium,
                                modifier = Modifier.weight(1f)
                            )
                            Text(
                                text = if (audioPriorityLowData) "چالاک ✓" else "ناچالاک",
                                color = if (audioPriorityLowData) EmeraldOnline else Color.White.copy(alpha = 0.7f),
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        CallQualityPreset.entries.forEach { preset ->
                            FilterChip(
                                selected = activeQuality == preset,
                                onClick = {
                                    activeQuality = preset
                                    onSelectQuality(preset)
                                    onSwitchCallMode(activeMode, preset)
                                    showQualitySheet = false
                                    if (isSharingScreen) {
                                        ScreenShareService.stop(context)
                                        launchScreenShare()
                                    }
                                },
                                label = { Text(preset.labelKu) },
                                colors = FilterChipDefaults.filterChipColors(
                                    labelColor = Color.White,
                                    selectedContainerColor = CyanAccent,
                                    selectedLabelColor = Color.Black
                                )
                            )
                        }
                    }
                }
            }
        }

        // Bottom Controls Bar
        Surface(
            color = Color.Black.copy(alpha = 0.6f),
            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.BottomCenter)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Mode tabs: Audio / 4K Camera / 4K Screen Share
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    CallModePill(
                        icon = Icons.Rounded.Call,
                        label = "دەنگ",
                        selected = activeMode == CallType.AUDIO,
                        onClick = {
                            if (isSharingScreen) ScreenShareService.stop(context)
                            activeMode = CallType.AUDIO
                            onSwitchCallMode(CallType.AUDIO, activeQuality)
                        }
                    )
                    CallModePill(
                        icon = Icons.Rounded.Videocam,
                        label = "کامێرا ${activeQuality.shortBadge}",
                        selected = activeMode == CallType.VIDEO,
                        onClick = {
                            if (isSharingScreen) ScreenShareService.stop(context)
                            activeMode = CallType.VIDEO
                            isCameraPaused = false
                            onSwitchCallMode(CallType.VIDEO, activeQuality)
                        }
                    )
                    CallModePill(
                        icon = if (isSharingScreen) Icons.Rounded.StopScreenShare else Icons.Rounded.ScreenShare,
                        label = if (isSharingScreen) "وەستانی شەیر" else "سکرین شەیر",
                        selected = activeMode == CallType.SCREEN_SHARE || isSharingScreen,
                        onClick = {
                            if (isSharingScreen) {
                                ScreenShareService.stop(context)
                                activeMode = CallType.VIDEO
                                onSwitchCallMode(CallType.VIDEO, activeQuality)
                            } else {
                                launchScreenShare()
                            }
                        }
                    )
                }

                // Action row: Mute, Flip Camera, Camera On/Off, End Call
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = { isMicMuted = !isMicMuted },
                        colors = IconButtonDefaults.iconButtonColors(
                            containerColor = if (isMicMuted) Color.White else Color.White.copy(alpha = 0.16f),
                            contentColor = if (isMicMuted) Color.Black else Color.White
                        ),
                        modifier = Modifier.size(52.dp)
                    ) {
                        Icon(
                            imageVector = if (isMicMuted) Icons.Rounded.MicOff else Icons.Rounded.Mic,
                            contentDescription = "مایکرۆفۆن"
                        )
                    }

                    if (activeMode == CallType.VIDEO) {
                        IconButton(
                            onClick = { useFrontCamera = !useFrontCamera },
                            colors = IconButtonDefaults.iconButtonColors(
                                containerColor = Color.White.copy(alpha = 0.16f),
                                contentColor = Color.White
                            ),
                            modifier = Modifier.size(52.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Cameraswitch,
                                contentDescription = "گۆڕینی کامێرا"
                            )
                        }

                        IconButton(
                            onClick = { isCameraPaused = !isCameraPaused },
                            colors = IconButtonDefaults.iconButtonColors(
                                containerColor = if (isCameraPaused) Color.White else Color.White.copy(alpha = 0.16f),
                                contentColor = if (isCameraPaused) Color.Black else Color.White
                            ),
                            modifier = Modifier.size(52.dp)
                        ) {
                            Icon(
                                imageVector = if (isCameraPaused) Icons.Rounded.VideocamOff else Icons.Rounded.Videocam,
                                contentDescription = "کامێرا"
                            )
                        }
                    }

                    FloatingActionButton(
                        onClick = {
                            if (isSharingScreen) ScreenShareService.stop(context)
                            onEndCall()
                        },
                        containerColor = CrimsonDecline,
                        contentColor = Color.White,
                        shape = CircleShape,
                        modifier = Modifier
                            .size(58.dp)
                            .testTag("active_end_call_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.CallEnd,
                            contentDescription = "کۆتاییهێنان بە پەیوەندی"
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CallModePill(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        color = if (selected) CyanAccent else Color.White.copy(alpha = 0.14f),
        shape = RoundedCornerShape(50)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = if (selected) Color.Black else Color.White,
                modifier = Modifier.size(16.dp)
            )
            Text(
                text = label,
                color = if (selected) Color.Black else Color.White,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}
