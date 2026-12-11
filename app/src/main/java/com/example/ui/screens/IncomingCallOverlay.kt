package com.example.ui.screens

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.CallEnd
import androidx.compose.material.icons.rounded.FlashlightOn
import androidx.compose.material.icons.rounded.ScreenShare
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.CallSession
import com.example.model.CallStatus
import com.example.model.CallType
import com.example.model.DeviceRingerState
import com.example.ui.components.UserAvatar
import com.example.ui.theme.AmberFlash
import com.example.ui.theme.CobaltDark
import com.example.ui.theme.CrimsonDecline
import com.example.ui.theme.CyanAccent
import com.example.ui.theme.EmeraldOnline

@Composable
fun IncomingCallOverlay(
    call: CallSession,
    currentUserId: String,
    ringerState: DeviceRingerState,
    isFlashBlinking: Boolean,
    isTorchLitNow: Boolean,
    onAccept: () -> Unit,
    onDecline: () -> Unit,
    onEnd: () -> Unit
) {
    val isIncoming = call.calleeId == currentUserId && call.resolvedStatus() == CallStatus.RINGING
    val isRinging = call.resolvedStatus() == CallStatus.RINGING
    val peerName = if (call.callerId == currentUserId && call.calleeId != currentUserId) {
        call.calleeName
    } else {
        call.callerName
    }

    val pulseTransition = rememberInfiniteTransition(label = "call_pulse")
    val pulseScale by pulseTransition.animateFloat(
        initialValue = 1.0f,
        targetValue = 1.24f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 850),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulse_scale"
    )

    val flashGlowColor by animateColorAsState(
        targetValue = if (isTorchLitNow) AmberFlash.copy(alpha = 0.28f) else Color.Transparent,
        animationSpec = tween(durationMillis = 120),
        label = "flash_glow"
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(Color(0xFF07112B), CobaltDark, Color(0xFF050A18))
                )
            )
            .background(flashGlowColor)
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(horizontal = 24.dp, vertical = 32.dp)
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            // Top badge: Call type + Silent Flash Indicator
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Surface(
                    color = Color.White.copy(alpha = 0.12f),
                    shape = RoundedCornerShape(50)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = when (call.resolvedCallType()) {
                                CallType.VIDEO -> Icons.Rounded.Videocam
                                CallType.SCREEN_SHARE -> Icons.Rounded.ScreenShare
                                CallType.AUDIO -> Icons.Rounded.Call
                            },
                            contentDescription = null,
                            tint = CyanAccent,
                            modifier = Modifier.size(18.dp)
                        )
                        val qualityBadge = call.resolvedQualityPreset().shortBadge
                        Text(
                            text = when {
                                !isRinging -> "پەیوەندی چالاکە • $qualityBadge"
                                call.resolvedCallType() == CallType.SCREEN_SHARE -> "سکرین شەیری $qualityBadge"
                                call.resolvedCallType() == CallType.VIDEO -> "${stringResource(R.string.incoming_call_video)} • $qualityBadge"
                                else -> stringResource(R.string.incoming_call_audio)
                            },
                            color = Color.White,
                            style = MaterialTheme.typography.labelLarge
                        )
                    }
                }

                if (isFlashBlinking) {
                    Surface(
                        color = if (isTorchLitNow) AmberFlash else AmberFlash.copy(alpha = 0.25f),
                        shape = RoundedCornerShape(16.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.FlashlightOn,
                                contentDescription = stringResource(R.string.silent_flash_active),
                                tint = if (isTorchLitNow) Color(0xFF1E1300) else AmberFlash,
                                modifier = Modifier.size(20.dp)
                            )
                            Text(
                                text = "${stringResource(R.string.silent_flash_active)} (${ringerState.labelKu})",
                                color = if (isTorchLitNow) Color(0xFF1E1300) else Color.White,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }

            // Center pulsing avatar + caller name
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(20.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    if (isRinging) {
                        Box(
                            modifier = Modifier
                                .size(156.dp)
                                .scale(pulseScale)
                                .clip(CircleShape)
                                .background(CyanAccent.copy(alpha = 0.16f))
                        )
                    }
                    UserAvatar(
                        name = peerName,
                        photoUrl = call.callerPhotoUrl,
                        size = 124.dp
                    )
                }

                Text(
                    text = peerName,
                    color = Color.White,
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold
                )

                Text(
                    text = if (isRinging) {
                        "دۆخی مۆبایل: ${ringerState.labelKu}"
                    } else {
                        "پەیوەندیکردن بەردەوامە • Good Tell"
                    },
                    color = Color.White.copy(alpha = 0.78f),
                    style = MaterialTheme.typography.bodyMedium
                )
            }

            // Bottom action buttons
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 16.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (isIncoming) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        FloatingActionButton(
                            onClick = onDecline,
                            containerColor = CrimsonDecline,
                            contentColor = Color.White,
                            shape = CircleShape,
                            modifier = Modifier
                                .size(68.dp)
                                .testTag("decline_call_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.CallEnd,
                                contentDescription = stringResource(R.string.decline_call),
                                modifier = Modifier.size(30.dp)
                            )
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = stringResource(R.string.decline_call),
                            color = Color.White,
                            style = MaterialTheme.typography.labelMedium
                        )
                    }

                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        FloatingActionButton(
                            onClick = onAccept,
                            containerColor = EmeraldOnline,
                            contentColor = Color.White,
                            shape = CircleShape,
                            modifier = Modifier
                                .size(68.dp)
                                .testTag("accept_call_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Call,
                                contentDescription = stringResource(R.string.accept_call),
                                modifier = Modifier.size(30.dp)
                            )
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = stringResource(R.string.accept_call),
                            color = Color.White,
                            style = MaterialTheme.typography.labelMedium
                        )
                    }
                } else {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        FloatingActionButton(
                            onClick = onEnd,
                            containerColor = CrimsonDecline,
                            contentColor = Color.White,
                            shape = CircleShape,
                            modifier = Modifier
                                .size(72.dp)
                                .testTag("end_call_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.CallEnd,
                                contentDescription = stringResource(R.string.end_call),
                                modifier = Modifier.size(32.dp)
                            )
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = stringResource(R.string.end_call),
                            color = Color.White,
                            style = MaterialTheme.typography.labelMedium
                        )
                    }
                }
            }
        }
    }
}
