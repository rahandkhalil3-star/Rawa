package com.example.ui.screens

import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.Android
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Group
import androidx.compose.material.icons.rounded.PhoneIphone
import androidx.compose.material.icons.rounded.QuestionAnswer
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.media.MediaAttachmentHelper
import com.example.model.ADMIN_EMAIL
import com.example.model.ChatMessage
import com.example.model.ChatThread
import com.example.model.ClientPlatform
import com.example.model.MessageType
import com.example.model.UiState
import com.example.model.UserProfile
import com.example.ui.components.UserAvatar
import com.example.ui.theme.CobaltPrimary
import com.example.ui.theme.CyanAccent
import com.example.ui.theme.EmeraldOnline
import java.text.SimpleDateFormat
import java.util.Locale

@Composable
fun AdminDashboardTab(
    usersState: UiState<List<UserProfile>>,
    chatsState: UiState<List<ChatThread>>,
    selectedAdminChatId: String?,
    adminMessagesState: UiState<List<ChatMessage>>,
    onSelectAdminChat: (String?) -> Unit
) {
    var subTab by rememberSaveable { mutableIntStateOf(0) }
    var filterQuery by rememberSaveable { mutableStateOf("") }

    val usersList = (usersState as? UiState.Success)?.data ?: emptyList()
    val chatsList = (chatsState as? UiState.Success)?.data ?: emptyList()
    val androidCount = usersList.count { it.resolvedPlatform() == ClientPlatform.ANDROID }
    val iosCount = usersList.count { it.resolvedPlatform() == ClientPlatform.IOS }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp)
    ) {
        Spacer(modifier = Modifier.height(10.dp))

        // Verified Admin Banner
        Card(
            shape = MaterialTheme.shapes.large,
            colors = CardDefaults.cardColors(
                containerColor = CobaltPrimary.copy(alpha = 0.12f)
            ),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(CobaltPrimary),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AdminPanelSettings,
                            contentDescription = null,
                            tint = Color.White
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "پانێڵی ئەدمین • چاودێری گشتی",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Text(
                            text = "تایبەت بە: $ADMIN_EMAIL",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    Icon(
                        imageVector = Icons.Rounded.VerifiedUser,
                        contentDescription = null,
                        tint = EmeraldOnline
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    AdminStatChip(
                        label = "هەژمار: ${usersList.size}",
                        tint = CobaltPrimary,
                        modifier = Modifier.weight(1f)
                    )
                    AdminStatChip(
                        label = "چات: ${chatsList.size}",
                        tint = CyanAccent,
                        modifier = Modifier.weight(1f)
                    )
                    AdminStatChip(
                        label = "Android: $androidCount • iOS: $iosCount",
                        tint = EmeraldOnline,
                        modifier = Modifier.weight(1.3f)
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        // Sub-tab selector: Accounts vs All Chats
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            FilterChip(
                selected = subTab == 0,
                onClick = { subTab = 0 },
                leadingIcon = { Icon(Icons.Rounded.Group, contentDescription = null, modifier = Modifier.size(18.dp)) },
                label = { Text("هەژمارەکان (${usersList.size})") },
                modifier = Modifier.testTag("admin_subtab_accounts")
            )
            FilterChip(
                selected = subTab == 1,
                onClick = { subTab = 1 },
                leadingIcon = { Icon(Icons.Rounded.QuestionAnswer, contentDescription = null, modifier = Modifier.size(18.dp)) },
                label = { Text("هەموو چاتەکان (${chatsList.size})") },
                modifier = Modifier.testTag("admin_subtab_chats")
            )
        }

        OutlinedTextField(
            value = filterQuery,
            onValueChange = { filterQuery = it },
            placeholder = {
                Text(if (subTab == 0) "گەڕان بە ناو یان جیمەیڵ..." else "گەڕان لە چاتەکاندا...")
            },
            leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
            singleLine = true,
            shape = RoundedCornerShape(20.dp),
            colors = OutlinedTextFieldDefaults.colors(
                unfocusedContainerColor = MaterialTheme.colorScheme.surface,
                focusedContainerColor = MaterialTheme.colorScheme.surface,
                unfocusedBorderColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.3f)
            ),
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 8.dp)
                .testTag("admin_search_input")
        )

        if (subTab == 0) {
            when (usersState) {
                is UiState.Loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
                is UiState.Error -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text(text = usersState.message, color = MaterialTheme.colorScheme.error)
                }
                is UiState.Success -> {
                    val filteredUsers = remember(usersState.data, filterQuery) {
                        if (filterQuery.isBlank()) usersState.data
                        else usersState.data.filter {
                            it.displayName.contains(filterQuery, ignoreCase = true) ||
                                it.email.contains(filterQuery, ignoreCase = true) ||
                                it.inviteCode.contains(filterQuery, ignoreCase = true)
                        }
                    }
                    if (filteredUsers.isEmpty()) {
                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            Text("هیچ هەژمارێک نەدۆزرایەوە", color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    } else {
                        val dateFmt = remember { SimpleDateFormat("yyyy/MM/dd HH:mm", Locale.getDefault()) }
                        LazyColumn(
                            contentPadding = PaddingValues(bottom = 16.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxSize()
                        ) {
                            items(filteredUsers, key = { it.userId.ifBlank { it.id } }) { account ->
                                val platform = account.resolvedPlatform()
                                Surface(
                                    shape = MaterialTheme.shapes.medium,
                                    color = MaterialTheme.colorScheme.surface,
                                    tonalElevation = 1.dp,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(12.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                                    ) {
                                        UserAvatar(
                                            name = account.displayName,
                                            photoUrl = account.photoUrl,
                                            size = 48.dp,
                                            showOnlineBadge = true
                                        )
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = account.displayName,
                                                style = MaterialTheme.typography.titleMedium,
                                                fontWeight = FontWeight.SemiBold,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = account.email,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.primary,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = "کۆد: ${account.inviteCode} • ${account.createdAt?.toDate()?.let { dateFmt.format(it) } ?: ""}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        Surface(
                                            color = (if (platform == ClientPlatform.IOS) CobaltPrimary else EmeraldOnline).copy(alpha = 0.12f),
                                            shape = RoundedCornerShape(50)
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                                            ) {
                                                Icon(
                                                    imageVector = if (platform == ClientPlatform.IOS) Icons.Rounded.PhoneIphone else Icons.Rounded.Android,
                                                    contentDescription = null,
                                                    tint = if (platform == ClientPlatform.IOS) CobaltPrimary else EmeraldOnline,
                                                    modifier = Modifier.size(14.dp)
                                                )
                                                Text(
                                                    text = platform.labelKu,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = if (platform == ClientPlatform.IOS) CobaltPrimary else EmeraldOnline
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        } else {
            when (chatsState) {
                is UiState.Loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
                is UiState.Error -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text(text = chatsState.message, color = MaterialTheme.colorScheme.error)
                }
                is UiState.Success -> {
                    val filteredChats = remember(chatsState.data, filterQuery) {
                        if (filterQuery.isBlank()) chatsState.data
                        else chatsState.data.filter {
                            it.title.contains(filterQuery, ignoreCase = true) ||
                                it.lastMessageText.contains(filterQuery, ignoreCase = true) ||
                                (it.peerName?.contains(filterQuery, ignoreCase = true) == true)
                        }
                    }
                    if (filteredChats.isEmpty()) {
                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            Text("هیچ گفتوگۆیەک نییە", color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    } else {
                        val timeFmt = remember { SimpleDateFormat("MM/dd HH:mm", Locale.getDefault()) }
                        LazyColumn(
                            contentPadding = PaddingValues(bottom = 16.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxSize()
                        ) {
                            items(filteredChats, key = { it.id }) { chat ->
                                Surface(
                                    onClick = { onSelectAdminChat(chat.id) },
                                    shape = MaterialTheme.shapes.medium,
                                    color = MaterialTheme.colorScheme.surface,
                                    tonalElevation = 1.dp,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("admin_chat_row_${chat.id}")
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(12.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                                    ) {
                                        UserAvatar(
                                            name = chat.title,
                                            photoUrl = chat.peerPhotoUrl,
                                            size = 46.dp
                                        )
                                        Column(modifier = Modifier.weight(1f)) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween
                                            ) {
                                                Text(
                                                    text = chat.title,
                                                    style = MaterialTheme.typography.titleMedium,
                                                    fontWeight = FontWeight.SemiBold,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                    modifier = Modifier.weight(1f)
                                                )
                                                Text(
                                                    text = chat.updatedAt?.toDate()?.let { timeFmt.format(it) } ?: "",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                            Text(
                                                text = chat.lastMessageText,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = "بەشداربووان: ${chat.memberUids.size} • کرتە بکە بۆ بینینی نامەکان",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.primary
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    val inspectedChat = chatsList.firstOrNull { it.id == selectedAdminChatId }
    if (selectedAdminChatId != null) {
        AdminChatInspectionDialog(
            chatTitle = inspectedChat?.title ?: "پشکنینی گفتوگۆ",
            messagesState = adminMessagesState,
            onDismiss = { onSelectAdminChat(null) }
        )
    }
}

@Composable
private fun AdminStatChip(
    label: String,
    tint: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        color = tint.copy(alpha = 0.14f),
        shape = RoundedCornerShape(10.dp),
        modifier = modifier
    ) {
        Text(
            text = label,
            color = tint,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AdminChatInspectionDialog(
    chatTitle: String,
    messagesState: UiState<List<ChatMessage>>,
    onDismiss: () -> Unit
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Scaffold(
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            topBar = {
                TopAppBar(
                    windowInsets = WindowInsets.statusBars,
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.surface
                    ),
                    title = {
                        Column {
                            Text(
                                text = chatTitle,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "بینینی نامەکان لەلایەن ئەدمینەوە (Read-Only)",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    },
                    navigationIcon = {
                        IconButton(
                            onClick = onDismiss,
                            modifier = Modifier.testTag("close_admin_chat_dialog")
                        ) {
                            Icon(Icons.Rounded.Close, contentDescription = "داخستن")
                        }
                    }
                )
            }
        ) { innerPadding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(MaterialTheme.colorScheme.background)
                    .padding(innerPadding)
            ) {
                when (messagesState) {
                    is UiState.Loading -> CircularProgressIndicator(Modifier.align(Alignment.Center))
                    is UiState.Error -> Text(
                        text = messagesState.message,
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier.align(Alignment.Center).padding(24.dp)
                    )
                    is UiState.Success -> {
                        if (messagesState.data.isEmpty()) {
                            Text(
                                text = "هیچ نامەیەک لەم چاتەدا نییە",
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.align(Alignment.Center)
                            )
                        } else {
                            val timeFmt = remember { SimpleDateFormat("MM/dd HH:mm", Locale.getDefault()) }
                            LazyColumn(
                                contentPadding = PaddingValues(16.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.fillMaxSize()
                            ) {
                                items(messagesState.data, key = { it.id }) { msg ->
                                    Surface(
                                        shape = MaterialTheme.shapes.medium,
                                        color = MaterialTheme.colorScheme.surface,
                                        tonalElevation = 1.dp,
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Column(
                                            modifier = Modifier.padding(12.dp),
                                            verticalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween
                                            ) {
                                                Text(
                                                    text = msg.senderName,
                                                    style = MaterialTheme.typography.labelLarge,
                                                    fontWeight = FontWeight.Bold,
                                                    color = MaterialTheme.colorScheme.primary
                                                )
                                                Text(
                                                    text = msg.createdAt?.toDate()?.let { timeFmt.format(it) } ?: "",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                            Text(
                                                text = msg.text,
                                                style = MaterialTheme.typography.bodyMedium
                                            )
                                            if (msg.resolvedType() != MessageType.TEXT && !msg.attachmentName.isNullOrBlank()) {
                                                val size = MediaAttachmentHelper.formatByteSize(msg.attachmentSizeBytes)
                                                val dims = if (msg.attachmentWidth != null && msg.attachmentHeight != null) {
                                                    " • ${msg.attachmentWidth}×${msg.attachmentHeight}"
                                                } else ""
                                                Text(
                                                    text = "📎 ${msg.attachmentName} ($size$dims • کوالێتی ڕەسەن)",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = EmeraldOnline
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
