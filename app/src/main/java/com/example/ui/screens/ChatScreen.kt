package com.example.ui.screens

import android.widget.MediaController
import android.widget.VideoView
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.AttachFile
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Hd
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.ScreenShare
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import com.example.R
import com.example.media.MediaAttachmentHelper
import com.example.model.CallQualityPreset
import com.example.model.CallType
import com.example.model.ChatMessage
import com.example.model.ChatThread
import com.example.model.MessageType
import com.example.model.UiState
import com.example.ui.components.UserAvatar
import com.example.ui.theme.CobaltPrimary
import com.example.ui.theme.CyanAccent
import com.example.ui.theme.EmeraldOnline
import com.example.ui.theme.IndigoBubble
import java.io.File
import java.text.SimpleDateFormat
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class, androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
fun ChatScreen(
    chat: ChatThread,
    messagesState: UiState<List<ChatMessage>>,
    currentUserId: String,
    preferredQuality: CallQualityPreset = CallQualityPreset.UHD_4K,
    isBusy: Boolean,
    showBackButton: Boolean = true,
    onBack: () -> Unit,
    onSendText: (String) -> Unit,
    onSendOriginalMedia: (android.net.Uri, MessageType?, String) -> Unit,
    onSelectCallQuality: (CallQualityPreset) -> Unit = {},
    onStartAudioCall: () -> Unit,
    onStartVideoCall: (CallQualityPreset) -> Unit,
    onStartScreenShare: (CallQualityPreset) -> Unit = {}
) {
    val context = LocalContext.current
    var messageText by remember { mutableStateOf("") }
    var playingVideoPath by remember { mutableStateOf<Pair<String, String>?>(null) }
    var pendingCallLaunchType by remember { mutableStateOf<CallType?>(null) }
    val listState = rememberLazyListState()

    val video4kPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            onSendOriginalMedia(uri, MessageType.VIDEO_4K, "")
        }
    }

    val imagePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            onSendOriginalMedia(uri, MessageType.IMAGE, "")
        }
    }

    val filePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            onSendOriginalMedia(uri, null, "")
        }
    }

    val messages = (messagesState as? UiState.Success)?.data ?: emptyList()
    LaunchedEffect(messages.size) {
        if (messages.isNotEmpty()) {
            listState.animateScrollToItem(messages.lastIndex)
        }
    }

    Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            TopAppBar(
                windowInsets = WindowInsets.statusBars,
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface
                ),
                navigationIcon = {
                    if (showBackButton) {
                        IconButton(
                            onClick = onBack,
                            modifier = Modifier.testTag("chat_back_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                contentDescription = "گەڕانەوە"
                            )
                        }
                    }
                },
                title = {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        UserAvatar(
                            name = chat.title,
                            photoUrl = chat.peerPhotoUrl,
                            size = 40.dp,
                            showOnlineBadge = true
                        )
                        Column {
                            Text(
                                text = chat.title,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = if (chat.selfChat) "فایلی ڕەسەن و 4K" else "سەرهێڵە • Good Tell",
                                style = MaterialTheme.typography.labelSmall,
                                color = EmeraldOnline
                            )
                        }
                    }
                },
                actions = {
                    IconButton(
                        onClick = onStartAudioCall,
                        modifier = Modifier.testTag("chat_audio_call_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Call,
                            contentDescription = "پەیوەندی دەنگی",
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                    IconButton(
                        onClick = { pendingCallLaunchType = CallType.VIDEO },
                        modifier = Modifier.testTag("chat_video_call_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Videocam,
                            contentDescription = "پەیوەندی ڤیدیۆیی 4K",
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                    IconButton(
                        onClick = { pendingCallLaunchType = CallType.SCREEN_SHARE },
                        modifier = Modifier.testTag("chat_screen_share_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.ScreenShare,
                            contentDescription = "سکرین شەیری 4K",
                            tint = CyanAccent
                        )
                    }
                }
            )
        },
        bottomBar = {
            Surface(
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 3.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .windowInsetsPadding(WindowInsets.navigationBars)
                    .imePadding()
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    if (isBusy) {
                        LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                    }
                    // Lossless 4K & File quick toolbar
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        AttachmentChip(
                            icon = Icons.Rounded.Hd,
                            label = "ڤیدیۆی 4K",
                            tint = CobaltPrimary,
                            testTag = "pick_4k_video_button",
                            onClick = {
                                video4kPicker.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly)
                                )
                            }
                        )
                        AttachmentChip(
                            icon = Icons.Rounded.Image,
                            label = "وێنەی ڕەسەن",
                            tint = CyanAccent,
                            testTag = "pick_image_button",
                            onClick = {
                                imagePicker.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            }
                        )
                        AttachmentChip(
                            icon = Icons.Rounded.AttachFile,
                            label = "هەر فایلێک",
                            tint = EmeraldOnline,
                            testTag = "pick_any_file_button",
                            onClick = { filePicker.launch(arrayOf("*/*")) }
                        )
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 12.dp, end = 12.dp, bottom = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = messageText,
                            onValueChange = { messageText = it },
                            placeholder = {
                                Text(
                                    text = stringResource(R.string.message_input_hint),
                                    style = MaterialTheme.typography.bodyMedium
                                )
                            },
                            singleLine = false,
                            maxLines = 4,
                            shape = RoundedCornerShape(24.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                unfocusedContainerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                                focusedContainerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.75f),
                                unfocusedBorderColor = Color.Transparent,
                                focusedBorderColor = MaterialTheme.colorScheme.primary
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("message_input_field")
                        )

                        FilledIconButton(
                            onClick = {
                                if (messageText.isNotBlank()) {
                                    onSendText(messageText)
                                    messageText = ""
                                }
                            },
                            enabled = messageText.isNotBlank(),
                            shape = CircleShape,
                            colors = IconButtonDefaults.filledIconButtonColors(
                                containerColor = MaterialTheme.colorScheme.primary,
                                contentColor = MaterialTheme.colorScheme.onPrimary
                            ),
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("send_message_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.Send,
                                contentDescription = "ناردن"
                            )
                        }
                    }
                }
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .padding(innerPadding)
        ) {
            when (messagesState) {
                is UiState.Loading -> {
                    CircularProgressIndicator(modifier = Modifier.align(Alignment.Center))
                }
                is UiState.Error -> {
                    Text(
                        text = messagesState.message,
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier
                            .align(Alignment.Center)
                            .padding(24.dp)
                    )
                }
                is UiState.Success -> {
                    if (messages.isEmpty()) {
                        Column(
                            modifier = Modifier
                                .align(Alignment.Center)
                                .padding(28.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Hd,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.65f),
                                modifier = Modifier.size(56.dp)
                            )
                            Text(
                                text = "ئامادەیە بۆ نامە و ڤیدیۆی 4K",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = "هەر فایلێک یان ڤیدیۆیەکی 4K بنێریت بە 100% کوالێتی ڕەسەن و بێ کەمکردنەوە دەپارێزرێت.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    } else {
                        LazyColumn(
                            state = listState,
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.fillMaxSize()
                        ) {
                            items(messages, key = { it.id }) { msg ->
                                val isMine = msg.senderId == currentUserId
                                MessageBubble(
                                    message = msg,
                                    isMine = isMine,
                                    onPlayVideo = { path, title -> playingVideoPath = path to title },
                                    onOpenFile = { path, mime ->
                                        MediaAttachmentHelper.openAttachmentWithSystem(context, path, mime)
                                    },
                                    onShareOriginal = { path, mime ->
                                        MediaAttachmentHelper.shareAttachmentOriginal(context, path, mime)
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    val videoToPlay = playingVideoPath
    if (videoToPlay != null) {
        FullscreenVideoPlayerDialog(
            filePath = videoToPlay.first,
            title = videoToPlay.second,
            onDismiss = { playingVideoPath = null }
        )
    }

    val launchType = pendingCallLaunchType
    if (launchType != null) {
        var chosenQuality by remember(launchType) { mutableStateOf(preferredQuality) }
        AlertDialog(
            onDismissRequest = { pendingCallLaunchType = null },
            title = {
                Text(
                    text = if (launchType == CallType.SCREEN_SHARE) {
                        "سکرین شەیر • هەڵبژاردنی کوالێتی"
                    } else {
                        "پەیوەندی کامێرا • هەڵبژاردنی کوالێتی"
                    }
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "کوالێتی و وردی پەخش هەڵبژێرە (تا 4K Ultra HD):",
                        style = MaterialTheme.typography.bodySmall
                    )
                    androidx.compose.foundation.layout.FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        CallQualityPreset.entries.forEach { preset ->
                            FilterChip(
                                selected = chosenQuality == preset,
                                onClick = { chosenQuality = preset },
                                label = { Text(preset.labelKu) }
                            )
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onSelectCallQuality(chosenQuality)
                        pendingCallLaunchType = null
                        if (launchType == CallType.SCREEN_SHARE) {
                            onStartScreenShare(chosenQuality)
                        } else {
                            onStartVideoCall(chosenQuality)
                        }
                    },
                    modifier = Modifier.testTag("confirm_call_quality_button")
                ) {
                    Text("دەستپێکردن (${chosenQuality.shortBadge})")
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingCallLaunchType = null }) {
                    Text("پاشگەزبوونەوە")
                }
            }
        )
    }
}

@Composable
private fun AttachmentChip(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    tint: Color,
    testTag: String,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        color = tint.copy(alpha = 0.12f),
        shape = RoundedCornerShape(50),
        modifier = Modifier.testTag(testTag)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = tint,
                modifier = Modifier.size(18.dp)
            )
            Text(
                text = label,
                color = tint,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}

@Composable
private fun MessageBubble(
    message: ChatMessage,
    isMine: Boolean,
    onPlayVideo: (String, String) -> Unit,
    onOpenFile: (String, String?) -> Unit,
    onShareOriginal: (String, String?) -> Unit
) {
    val alignment = if (isMine) Alignment.End else Alignment.Start
    val timeFormat = remember { SimpleDateFormat("HH:mm", Locale.getDefault()) }
    val timeText = message.createdAt?.toDate()?.let { timeFormat.format(it) } ?: "..."

    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = alignment
    ) {
        val bubbleShape = RoundedCornerShape(
            topStart = 20.dp,
            topEnd = 20.dp,
            bottomStart = if (isMine) 20.dp else 6.dp,
            bottomEnd = if (isMine) 6.dp else 20.dp
        )

        val modifier = Modifier
            .widthIn(max = 320.dp)
            .clip(bubbleShape)
            .then(
                if (isMine) {
                    Modifier.background(
                        Brush.linearGradient(colors = listOf(CobaltPrimary, IndigoBubble))
                    )
                } else {
                    Modifier.background(MaterialTheme.colorScheme.surface)
                }
            )
            .padding(12.dp)

        val contentColor = if (isMine) Color.White else MaterialTheme.colorScheme.onSurface
        val secondaryColor = if (isMine) Color.White.copy(alpha = 0.82f) else MaterialTheme.colorScheme.onSurfaceVariant

        Column(modifier = modifier) {
            when (message.resolvedType()) {
                MessageType.VIDEO_4K -> {
                    val localFile = message.attachmentLocalPath?.let { File(it) }?.takeIf { it.exists() }
                    val resText = if (message.attachmentWidth != null && message.attachmentHeight != null) {
                        "${message.attachmentWidth}×${message.attachmentHeight}"
                    } else {
                        "Original Video"
                    }
                    val sizeText = MediaAttachmentHelper.formatByteSize(message.attachmentSizeBytes)
                    val durText = MediaAttachmentHelper.formatDuration(message.attachmentDurationMs)

                    Surface(
                        color = Color.Black.copy(alpha = 0.28f),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(enabled = localFile != null) {
                                localFile?.let { onPlayVideo(it.absolutePath, message.attachmentName ?: "4K Video") }
                            }
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(48.dp)
                                        .clip(CircleShape)
                                        .background(CyanAccent.copy(alpha = 0.25f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.PlayArrow,
                                        contentDescription = "لێدانی ڤیدیۆ",
                                        tint = Color.White,
                                        modifier = Modifier.size(30.dp)
                                    )
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Hd,
                                            contentDescription = null,
                                            tint = CyanAccent,
                                            modifier = Modifier.size(20.dp)
                                        )
                                        Text(
                                            text = if (message.isUltraHd4K()) "4K UHD" else resText,
                                            color = Color.White,
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = FontWeight.Bold
                                        )
                                        if (durText.isNotEmpty()) {
                                            Text(
                                                text = "• $durText",
                                                color = Color.White.copy(alpha = 0.8f),
                                                style = MaterialTheme.typography.labelSmall
                                            )
                                        }
                                    }
                                    Text(
                                        text = message.attachmentName ?: "video.mp4",
                                        color = Color.White,
                                        style = MaterialTheme.typography.bodySmall,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "$resText • $sizeText",
                                        color = Color.White.copy(alpha = 0.78f),
                                        style = MaterialTheme.typography.labelSmall
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(8.dp))
                            LosslessQualityTag(localFile != null, onShare = {
                                localFile?.let { onShareOriginal(it.absolutePath, message.attachmentMimeType) }
                            })
                        }
                    }
                }

                MessageType.IMAGE -> {
                    val localFile = message.attachmentLocalPath?.let { File(it) }?.takeIf { it.exists() }
                    if (localFile != null) {
                        AsyncImage(
                            model = localFile,
                            contentDescription = message.attachmentName ?: "Original Photo",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(190.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .clickable { onOpenFile(localFile.absolutePath, message.attachmentMimeType) }
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                    }
                    val sizeText = MediaAttachmentHelper.formatByteSize(message.attachmentSizeBytes)
                    val dimText = if (message.attachmentWidth != null && message.attachmentHeight != null) {
                        "${message.attachmentWidth}×${message.attachmentHeight} • "
                    } else ""
                    Text(
                        text = "${message.attachmentName ?: "وێنە"} ($dimText$sizeText)",
                        color = contentColor,
                        style = MaterialTheme.typography.bodySmall
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    LosslessQualityTag(localFile != null, onShare = {
                        localFile?.let { onShareOriginal(it.absolutePath, message.attachmentMimeType) }
                    })
                }

                MessageType.FILE -> {
                    val localFile = message.attachmentLocalPath?.let { File(it) }?.takeIf { it.exists() }
                    val sizeText = MediaAttachmentHelper.formatByteSize(message.attachmentSizeBytes)
                    Surface(
                        color = if (isMine) Color.White.copy(alpha = 0.16f) else MaterialTheme.colorScheme.surfaceVariant,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(enabled = localFile != null) {
                                localFile?.let { onOpenFile(it.absolutePath, message.attachmentMimeType) }
                            }
                    ) {
                        Column(modifier = Modifier.padding(10.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Description,
                                    contentDescription = null,
                                    tint = contentColor,
                                    modifier = Modifier.size(30.dp)
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = message.attachmentName ?: "فایل",
                                        color = contentColor,
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "$sizeText • ${message.attachmentMimeType ?: "File"}",
                                        color = secondaryColor,
                                        style = MaterialTheme.typography.labelSmall,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(8.dp))
                            LosslessQualityTag(localFile != null, onShare = {
                                localFile?.let { onShareOriginal(it.absolutePath, message.attachmentMimeType) }
                            })
                        }
                    }
                }

                else -> {
                    Text(
                        text = message.text,
                        color = contentColor,
                        style = MaterialTheme.typography.bodyLarge
                    )
                }
            }

            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = timeText,
                color = secondaryColor,
                style = MaterialTheme.typography.labelSmall,
                modifier = Modifier.align(Alignment.End)
            )
        }
    }
}

@Composable
private fun LosslessQualityTag(
    canShare: Boolean,
    onShare: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.Verified,
                contentDescription = null,
                tint = EmeraldOnline,
                modifier = Modifier.size(14.dp)
            )
            Text(
                text = stringResource(R.string.lossless_badge),
                color = EmeraldOnline,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.SemiBold
            )
        }
        if (canShare) {
            Surface(
                onClick = onShare,
                color = Color.White.copy(alpha = 0.2f),
                shape = RoundedCornerShape(50)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Share,
                        contentDescription = "هاوبەشکردن",
                        tint = Color.White,
                        modifier = Modifier.size(13.dp)
                    )
                    Text(
                        text = "ناردن",
                        color = Color.White,
                        style = MaterialTheme.typography.labelSmall
                    )
                }
            }
        }
    }
}

@Composable
private fun FullscreenVideoPlayerDialog(
    filePath: String,
    title: String,
    onDismiss: () -> Unit
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black)
                .windowInsetsPadding(WindowInsets.safeDrawingCompat())
        ) {
            AndroidView(
                factory = { ctx ->
                    VideoView(ctx).apply {
                        setVideoPath(filePath)
                        val controller = MediaController(ctx)
                        controller.setAnchorView(this)
                        setMediaController(controller)
                        setOnPreparedListener { mp ->
                            mp.isLooping = false
                            start()
                        }
                    }
                },
                modifier = Modifier
                    .fillMaxSize()
                    .align(Alignment.Center)
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.TopCenter)
                    .background(Color.Black.copy(alpha = 0.55f))
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = title,
                    color = Color.White,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Spacer(modifier = Modifier.width(8.dp))
                IconButton(onClick = onDismiss) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "داخستن",
                        tint = Color.White
                    )
                }
            }
        }
    }
}

@Composable
private fun WindowInsets.Companion.safeDrawingCompat(): WindowInsets = WindowInsets.statusBars
