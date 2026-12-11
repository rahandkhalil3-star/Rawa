package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.FlashlightOff
import androidx.compose.material.icons.rounded.FlashlightOn
import androidx.compose.material.icons.rounded.Hd
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.QuestionAnswer
import androidx.compose.material.icons.rounded.ScreenShare
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Vibration
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import com.example.R
import com.example.auth.linkOAuthProvider
import com.example.auth.signOutUser
import com.example.model.AppPreferences
import com.example.model.CallQualityPreset
import com.example.model.CallSession
import com.example.model.CallStatus
import com.example.model.CallType
import com.example.model.ChatMessage
import com.example.model.ChatThread
import com.example.model.DeviceRingerState
import com.example.model.FlashPattern
import com.example.model.MessageType
import com.example.model.PhoneDirectoryRecord
import com.example.model.RingtonePreset
import com.example.model.UiState
import com.example.model.UserProfile
import com.example.ui.components.UserAvatar
import com.example.ui.theme.AmberFlash
import com.example.ui.theme.AppleDark
import com.example.ui.theme.CobaltPrimary
import com.example.ui.theme.CrimsonDecline
import com.example.ui.theme.CyanAccent
import com.example.ui.theme.EmeraldOnline
import com.example.ui.theme.FacebookBlue
import com.example.util.CountryDialOption
import com.example.util.CountryPhoneHelper
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import java.text.SimpleDateFormat
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    currentUserId: String,
    isAdmin: Boolean,
    userProfile: UserProfile?,
    chatsState: UiState<List<ChatThread>>,
    activeChat: ChatThread?,
    messagesState: UiState<List<ChatMessage>>,
    callsState: UiState<List<CallSession>>,
    adminUsersState: UiState<List<UserProfile>>,
    adminChatsState: UiState<List<ChatThread>>,
    selectedAdminChatId: String?,
    adminMessagesState: UiState<List<ChatMessage>>,
    preferences: AppPreferences,
    ringerState: DeviceRingerState,
    isManualTorchActive: Boolean,
    isPlayingRingtone: Boolean = false,
    hasHardwareFlash: Boolean,
    searchQuery: String,
    phoneLookupResult: PhoneDirectoryRecord? = null,
    searchedPhoneE164: String? = null,
    isSearchingPhone: Boolean = false,
    statusMessage: String?,
    isBusy: Boolean,
    onSearchQueryChange: (String) -> Unit,
    onOpenChat: (String) -> Unit,
    onSelectAdminChat: (String?) -> Unit,
    onAddFriendByCode: (String, (String) -> Unit) -> Unit,
    onAddFriendByPhone: (String, String, (String) -> Unit, (String) -> Unit) -> Unit = { _, _, _, _ -> },
    onRegisterPhoneNumber: (String, String, Boolean) -> Unit = { _, _, _ -> },
    onSendText: (ChatThread, String) -> Unit,
    onSendOriginalMedia: (ChatThread, android.net.Uri, MessageType?, String) -> Unit,
    onStartCallWithPeer: (ChatThread, CallType) -> Unit,
    onTriggerTestCall: (CallType) -> Unit,
    onToggleManualTorch: () -> Unit,
    onRefreshRinger: () -> Unit,
    onSetFlashOnSilent: (Boolean) -> Unit,
    onSetFlashOnVibrate: (Boolean) -> Unit,
    onSetFlashPattern: (FlashPattern) -> Unit,
    onSetPreferredCallQuality: (CallQualityPreset) -> Unit = {},
    onSetSelectedRingtone: (RingtonePreset) -> Unit = {},
    onTogglePreviewRingtone: (RingtonePreset) -> Unit = {},
    onSetAudioPriorityLowData: (Boolean) -> Unit = {},
    onSetDarkTheme: (Boolean) -> Unit,
    onSyncFacebookPhoto: (String?) -> Unit = {},
    onShowAuthStatus: (String) -> Unit = {},
    onClearStatusMessage: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }
    val snackbarHostState = remember { SnackbarHostState() }

    var selectedTab by rememberSaveable { mutableIntStateOf(0) }
    var showAddFriendDialog by remember { mutableStateOf(false) }

    LaunchedEffect(statusMessage) {
        if (!statusMessage.isNullOrBlank()) {
            snackbarHostState.showSnackbar(statusMessage)
            onClearStatusMessage()
        }
    }

    LaunchedEffect(selectedTab) {
        onRefreshRinger()
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp
        val showSplitDetail = maxWidth >= 840.dp && selectedTab == 0 && activeChat != null

        Scaffold(
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            topBar = {
                TopAppBar(
                    windowInsets = WindowInsets.statusBars,
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.surface
                    ),
                    title = {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            UserAvatar(
                                name = userProfile?.displayName ?: "Good Tell",
                                photoUrl = userProfile?.photoUrl,
                                size = 36.dp,
                                showOnlineBadge = true
                            )
                            Text(
                                text = when (selectedTab) {
                                    0 -> stringResource(R.string.tab_chats)
                                    1 -> stringResource(R.string.tab_calls)
                                    2 -> stringResource(R.string.tab_settings)
                                    else -> stringResource(R.string.tab_admin)
                                },
                                style = MaterialTheme.typography.headlineSmall,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    },
                    actions = {
                        RingerBadgeChip(
                            ringerState = ringerState,
                            onClick = onRefreshRinger
                        )
                        IconButton(
                            onClick = { showAddFriendDialog = true },
                            modifier = Modifier.testTag("add_friend_top_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.PersonAdd,
                                contentDescription = "زیادکردنی هاوڕێ",
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                )
            },
            floatingActionButton = {
                if (selectedTab == 0) {
                    FloatingActionButton(
                        onClick = { showAddFriendDialog = true },
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.testTag("new_chat_fab")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.PersonAdd,
                            contentDescription = "گفتوگۆی نوێ"
                        )
                    }
                }
            },
            bottomBar = {
                if (!useRail) {
                    NavigationBar(windowInsets = WindowInsets.navigationBars) {
                        NavigationBarItem(
                            selected = selectedTab == 0,
                            onClick = { selectedTab = 0 },
                            icon = {
                                Icon(Icons.Rounded.QuestionAnswer, contentDescription = null)
                            },
                            label = { Text(stringResource(R.string.tab_chats)) },
                            modifier = Modifier.testTag("nav_tab_chats")
                        )
                        NavigationBarItem(
                            selected = selectedTab == 1,
                            onClick = { selectedTab = 1 },
                            icon = {
                                Icon(Icons.Rounded.Call, contentDescription = null)
                            },
                            label = { Text(stringResource(R.string.tab_calls)) },
                            modifier = Modifier.testTag("nav_tab_calls")
                        )
                        NavigationBarItem(
                            selected = selectedTab == 2,
                            onClick = { selectedTab = 2 },
                            icon = {
                                Icon(Icons.Rounded.Settings, contentDescription = null)
                            },
                            label = { Text(stringResource(R.string.tab_settings)) },
                            modifier = Modifier.testTag("nav_tab_settings")
                        )
                        if (isAdmin) {
                            NavigationBarItem(
                                selected = selectedTab == 3,
                                onClick = { selectedTab = 3 },
                                icon = {
                                    Icon(Icons.Rounded.AdminPanelSettings, contentDescription = null)
                                },
                                label = { Text(stringResource(R.string.tab_admin)) },
                                modifier = Modifier.testTag("nav_tab_admin")
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .background(MaterialTheme.colorScheme.background)
                    .padding(innerPadding)
            ) {
                if (useRail) {
                    NavigationRail {
                        NavigationRailItem(
                            selected = selectedTab == 0,
                            onClick = { selectedTab = 0 },
                            icon = { Icon(Icons.Rounded.QuestionAnswer, contentDescription = null) },
                            label = { Text(stringResource(R.string.tab_chats)) }
                        )
                        NavigationRailItem(
                            selected = selectedTab == 1,
                            onClick = { selectedTab = 1 },
                            icon = { Icon(Icons.Rounded.Call, contentDescription = null) },
                            label = { Text(stringResource(R.string.tab_calls)) }
                        )
                        NavigationRailItem(
                            selected = selectedTab == 2,
                            onClick = { selectedTab = 2 },
                            icon = { Icon(Icons.Rounded.Settings, contentDescription = null) },
                            label = { Text(stringResource(R.string.tab_settings)) }
                        )
                        if (isAdmin) {
                            NavigationRailItem(
                                selected = selectedTab == 3,
                                onClick = { selectedTab = 3 },
                                icon = { Icon(Icons.Rounded.AdminPanelSettings, contentDescription = null) },
                                label = { Text(stringResource(R.string.tab_admin)) }
                            )
                        }
                    }
                }

                Box(
                    modifier = Modifier
                        .weight(if (showSplitDetail) 0.42f else 1f)
                        .fillMaxHeight()
                ) {
                    when (selectedTab) {
                        0 -> ChatsTabContent(
                            userProfile = userProfile,
                            chatsState = chatsState,
                            searchQuery = searchQuery,
                            phoneLookupResult = phoneLookupResult,
                            searchedPhoneE164 = searchedPhoneE164,
                            isSearchingPhone = isSearchingPhone,
                            onSearchQueryChange = onSearchQueryChange,
                            onOpenChat = onOpenChat,
                            onStartChatWithPhone = { e164, key ->
                                onAddFriendByPhone(e164, key, onOpenChat) {}
                            },
                            onOpenPhoneSetup = { selectedTab = 2 },
                            onAddFriend = { showAddFriendDialog = true },
                            onTestCall = { onTriggerTestCall(CallType.VIDEO) }
                        )
                        1 -> CallsTabContent(
                            callsState = callsState,
                            currentUserId = currentUserId,
                            ringerState = ringerState,
                            preferences = preferences,
                            isManualTorchActive = isManualTorchActive,
                            hasHardwareFlash = hasHardwareFlash,
                            onTriggerTestCall = onTriggerTestCall,
                            onToggleManualTorch = onToggleManualTorch,
                            onRefreshRinger = onRefreshRinger
                        )
                        2 -> SettingsTabContent(
                            userProfile = userProfile,
                            preferences = preferences,
                            ringerState = ringerState,
                            isPlayingRingtone = isPlayingRingtone,
                            onSetFlashOnSilent = onSetFlashOnSilent,
                            onSetFlashOnVibrate = onSetFlashOnVibrate,
                            onSetFlashPattern = onSetFlashPattern,
                            onSetPreferredCallQuality = onSetPreferredCallQuality,
                            onSetSelectedRingtone = onSetSelectedRingtone,
                            onTogglePreviewRingtone = onTogglePreviewRingtone,
                            onSetAudioPriorityLowData = onSetAudioPriorityLowData,
                            onSetDarkTheme = onSetDarkTheme,
                            onRegisterPhoneNumber = onRegisterPhoneNumber,
                            onSyncFacebookPhoto = onSyncFacebookPhoto,
                            onShowAuthStatus = onShowAuthStatus,
                            onCopyCode = { code ->
                                val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                clipboard.setPrimaryClip(ClipData.newPlainText("Good Tell Code", code))
                            },
                            onSignOut = {
                                signOutUser(credentialManager, scope)
                            }
                        )
                        else -> if (isAdmin) {
                            AdminDashboardTab(
                                usersState = adminUsersState,
                                chatsState = adminChatsState,
                                selectedAdminChatId = selectedAdminChatId,
                                adminMessagesState = adminMessagesState,
                                onSelectAdminChat = onSelectAdminChat
                            )
                        }
                    }
                }

                if (showSplitDetail && activeChat != null) {
                    Box(
                        modifier = Modifier
                            .weight(0.58f)
                            .fillMaxHeight()
                    ) {
                        ChatScreen(
                            chat = activeChat,
                            messagesState = messagesState,
                            currentUserId = currentUserId,
                            preferredQuality = preferences.preferredCallQuality,
                            isBusy = isBusy,
                            showBackButton = false,
                            onBack = {},
                            onSendText = { txt -> onSendText(activeChat, txt) },
                            onSendOriginalMedia = { uri, type, cap ->
                                onSendOriginalMedia(activeChat, uri, type, cap)
                            },
                            onSelectCallQuality = onSetPreferredCallQuality,
                            onStartAudioCall = { onStartCallWithPeer(activeChat, CallType.AUDIO) },
                            onStartVideoCall = { onStartCallWithPeer(activeChat, CallType.VIDEO) },
                            onStartScreenShare = { onStartCallWithPeer(activeChat, CallType.SCREEN_SHARE) }
                        )
                    }
                }
            }
        }
    }

    if (showAddFriendDialog) {
        AddFriendByCodeDialog(
            myInviteCode = userProfile?.inviteCode ?: "",
            myDisplayName = userProfile?.displayName ?: "هاوڕێکەت",
            onDismiss = { showAddFriendDialog = false },
            onConfirmCode = { code ->
                onAddFriendByCode(code) { chatId ->
                    showAddFriendDialog = false
                    onOpenChat(chatId)
                }
            },
            onConfirmPhone = { e164, key, onNotFound ->
                onAddFriendByPhone(
                    e164,
                    key,
                    { chatId ->
                        showAddFriendDialog = false
                        onOpenChat(chatId)
                    },
                    onNotFound
                )
            }
        )
    }
}

@Composable
private fun RingerBadgeChip(
    ringerState: DeviceRingerState,
    onClick: () -> Unit
) {
    val (bg, fg, icon) = when (ringerState) {
        DeviceRingerState.SILENT -> Triple(
            AmberFlash.copy(alpha = 0.16f),
            AmberFlash,
            Icons.Rounded.NotificationsOff
        )
        DeviceRingerState.VIBRATE -> Triple(
            CyanAccent.copy(alpha = 0.16f),
            CyanAccent,
            Icons.Rounded.Vibration
        )
        DeviceRingerState.NORMAL -> Triple(
            EmeraldOnline.copy(alpha = 0.14f),
            EmeraldOnline,
            Icons.Rounded.VolumeUp
        )
    }

    Surface(
        onClick = onClick,
        color = bg,
        shape = RoundedCornerShape(50),
        modifier = Modifier.padding(end = 4.dp)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = ringerState.labelKu,
                tint = fg,
                modifier = Modifier.size(16.dp)
            )
            Text(
                text = when (ringerState) {
                    DeviceRingerState.SILENT -> "سامت ⚡"
                    DeviceRingerState.VIBRATE -> "هەزە ⚡"
                    DeviceRingerState.NORMAL -> "ئاسایی"
                },
                color = fg,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

@Composable
private fun ChatsTabContent(
    userProfile: UserProfile?,
    chatsState: UiState<List<ChatThread>>,
    searchQuery: String,
    phoneLookupResult: PhoneDirectoryRecord?,
    searchedPhoneE164: String?,
    isSearchingPhone: Boolean,
    onSearchQueryChange: (String) -> Unit,
    onOpenChat: (String) -> Unit,
    onStartChatWithPhone: (String, String) -> Unit,
    onOpenPhoneSetup: () -> Unit,
    onAddFriend: () -> Unit,
    onTestCall: () -> Unit
) {
    val context = LocalContext.current
    Column(modifier = Modifier.fillMaxSize()) {
        // Search box
        OutlinedTextField(
            value = searchQuery,
            onValueChange = onSearchQueryChange,
            placeholder = { Text(stringResource(R.string.search_chats_hint)) },
            leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
            singleLine = true,
            shape = RoundedCornerShape(24.dp),
            colors = OutlinedTextFieldDefaults.colors(
                unfocusedContainerColor = MaterialTheme.colorScheme.surface,
                focusedContainerColor = MaterialTheme.colorScheme.surface,
                unfocusedBorderColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.3f)
            ),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp)
                .testTag("search_chats_input")
        )

        if (userProfile != null && userProfile.phoneNumber.isNullOrBlank()) {
            Surface(
                onClick = onOpenPhoneSetup,
                color = CobaltPrimary.copy(alpha = 0.10f),
                shape = MaterialTheme.shapes.medium,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "ژمارە تەلەفونەکەت زیاد بکە تا هاوڕێکانت بە ڕەقەم بتدۆزنەوە",
                        style = MaterialTheme.typography.labelMedium,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "زیادکردن",
                        color = CobaltPrimary,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }

        if (searchedPhoneE164 != null) {
            Surface(
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                shape = MaterialTheme.shapes.medium,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 6.dp)
            ) {
                if (isSearchingPhone) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                        Text(
                            text = "گەڕان بەدوای $searchedPhoneE164...",
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                } else if (phoneLookupResult != null) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        UserAvatar(
                            name = phoneLookupResult.displayName,
                            photoUrl = phoneLookupResult.photoUrl,
                            size = 46.dp,
                            showOnlineBadge = true
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = phoneLookupResult.displayName,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "📞 ${phoneLookupResult.phoneNumber}",
                                style = MaterialTheme.typography.bodySmall,
                                color = EmeraldOnline
                            )
                        }
                        Button(
                            onClick = {
                                onStartChatWithPhone(
                                    phoneLookupResult.phoneNumber,
                                    phoneLookupResult.phoneKey
                                )
                            }
                        ) {
                            Text("نامە بنێرە")
                        }
                    }
                } else {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "$searchedPhoneE164 لە Good Tell نەدۆزرایەوە",
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(
                            onClick = {
                                val myCode = userProfile?.inviteCode ?: ""
                                CountryPhoneHelper.openWhatsAppWithCode(
                                    context = context,
                                    e164Phone = searchedPhoneE164,
                                    message = "سڵاو! لە Good Tell بەم کۆدە نامەم بۆ بنێرە: $myCode"
                                )
                            }
                        ) {
                            Text("واتسئاپ")
                        }
                    }
                }
            }
        }

        when (chatsState) {
            is UiState.Loading -> {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
            }
            is UiState.Error -> {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text(
                        text = chatsState.message,
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier.padding(24.dp)
                    )
                }
            }
            is UiState.Success -> {
                val filtered = remember(chatsState.data, searchQuery) {
                    if (searchQuery.isBlank()) {
                        chatsState.data
                    } else {
                        chatsState.data.filter {
                            it.title.contains(searchQuery, ignoreCase = true) ||
                                it.lastMessageText.contains(searchQuery, ignoreCase = true)
                        }
                    }
                }

                // Active Stories / Quick Shortcuts Strip (Messenger style)
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    item {
                        QuickActionBubble(
                            icon = Icons.Rounded.PersonAdd,
                            label = "هاوڕێ +",
                            tint = CobaltPrimary,
                            onClick = onAddFriend
                        )
                    }
                    item {
                        QuickActionBubble(
                            icon = Icons.Rounded.FlashlightOn,
                            label = "تاقیکردنەوە ⚡",
                            tint = AmberFlash,
                            onClick = onTestCall
                        )
                    }
                    items(chatsState.data, key = { "story_${it.id}" }) { chat ->
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier
                                .width(66.dp)
                                .clickable { onOpenChat(chat.id) }
                        ) {
                            UserAvatar(
                                name = chat.title,
                                photoUrl = chat.peerPhotoUrl,
                                size = 54.dp,
                                showOnlineBadge = true
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = chat.peerName ?: chat.title,
                                style = MaterialTheme.typography.labelSmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                if (filtered.isEmpty()) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(32.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.QuestionAnswer,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.5f),
                            modifier = Modifier.size(64.dp)
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            text = stringResource(R.string.no_chats_title),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = stringResource(R.string.no_chats_subtitle),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                } else {
                    val timeFmt = remember { SimpleDateFormat("HH:mm", Locale.getDefault()) }
                    LazyColumn(
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        items(filtered, key = { it.id }) { chat ->
                            Surface(
                                onClick = { onOpenChat(chat.id) },
                                shape = MaterialTheme.shapes.medium,
                                color = MaterialTheme.colorScheme.surface,
                                tonalElevation = 1.dp,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("chat_row_${chat.id}")
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 14.dp, vertical = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    UserAvatar(
                                        name = chat.title,
                                        photoUrl = chat.peerPhotoUrl,
                                        size = 54.dp,
                                        showOnlineBadge = true
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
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
                                        Spacer(modifier = Modifier.height(3.dp))
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            if (chat.resolvedType() == MessageType.VIDEO_4K) {
                                                Icon(
                                                    imageVector = Icons.Rounded.Hd,
                                                    contentDescription = null,
                                                    tint = CobaltPrimary,
                                                    modifier = Modifier.size(16.dp)
                                                )
                                            }
                                            Text(
                                                text = chat.lastMessageText,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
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

@Composable
private fun QuickActionBubble(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    tint: Color,
    onClick: () -> Unit
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .width(66.dp)
            .clickable(onClick = onClick)
    ) {
        Box(
            modifier = Modifier
                .size(54.dp)
                .clip(CircleShape)
                .background(tint.copy(alpha = 0.14f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = tint,
                modifier = Modifier.size(26.dp)
            )
        }
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun CallsTabContent(
    callsState: UiState<List<CallSession>>,
    currentUserId: String,
    ringerState: DeviceRingerState,
    preferences: AppPreferences,
    isManualTorchActive: Boolean,
    hasHardwareFlash: Boolean,
    onTriggerTestCall: (CallType) -> Unit,
    onToggleManualTorch: () -> Unit,
    onRefreshRinger: () -> Unit
) {
    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        item {
            Card(
                shape = MaterialTheme.shapes.large,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(AmberFlash.copy(alpha = 0.16f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.FlashlightOn,
                                contentDescription = null,
                                tint = AmberFlash,
                                modifier = Modifier.size(24.dp)
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "چاودێری فلاشی دۆخی سامت",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "دۆخی ئێستای مۆبایل: ${ringerState.labelKu}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    val flashReady = when (ringerState) {
                        DeviceRingerState.SILENT -> preferences.flashOnSilent
                        DeviceRingerState.VIBRATE -> preferences.flashOnVibrate
                        DeviceRingerState.NORMAL -> false
                    }
                    Surface(
                        color = if (flashReady) AmberFlash.copy(alpha = 0.14f) else MaterialTheme.colorScheme.surfaceVariant,
                        shape = MaterialTheme.shapes.small,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = if (flashReady) {
                                "⚡ فلاش ئامادەیە: لە کاتی هاتنی پەیوەندیدا فلاش بە شێوەی (${preferences.flashPattern.labelKu}) دادەگیرسێت."
                            } else {
                                "مۆبایلەکەت لە دۆخی ئاساییدایە. کاتێک دەیخەیتە سەر سامت (Silent)، فلاش خۆکارانە چالاک دەبێت."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.padding(12.dp)
                        )
                    }

                    if (!hasHardwareFlash) {
                        Text(
                            text = "تێبینی: ئەم ئامێرە/ئیمیولەیتەرە فلاشی کامێرای فیزیکی نییە، بۆیە ئاگادارکەرەوەی ڕووناککردنەوەی شاشەش چالاک دەکرێت.",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Button(
                            onClick = { onTriggerTestCall(CallType.VIDEO) },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("test_incoming_call_button"),
                            shape = MaterialTheme.shapes.medium
                        ) {
                            Icon(Icons.Rounded.Videocam, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("کامێرا ${preferences.preferredCallQuality.shortBadge}")
                        }

                        Button(
                            onClick = { onTriggerTestCall(CallType.SCREEN_SHARE) },
                            colors = ButtonDefaults.buttonColors(containerColor = CyanAccent, contentColor = Color.Black),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("test_screen_share_button"),
                            shape = MaterialTheme.shapes.medium
                        ) {
                            Icon(Icons.Rounded.ScreenShare, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("سکرین شەیر")
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedButton(
                            onClick = onToggleManualTorch,
                            modifier = Modifier.testTag("test_torch_button"),
                            shape = MaterialTheme.shapes.medium
                        ) {
                            Icon(
                                imageVector = if (isManualTorchActive) Icons.Rounded.FlashlightOff else Icons.Rounded.FlashlightOn,
                                contentDescription = null,
                                tint = AmberFlash,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(if (isManualTorchActive) "کوژاندنەوە" else "تێستی فلاش")
                        }

                        TextButton(onClick = onRefreshRinger) {
                            Text("نوێکردنەوەی دۆخی سامت")
                        }
                    }
                }
            }
        }

        item {
            Text(
                text = "تۆماری پەیوەندییەکان",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(top = 4.dp)
            )
        }

        when (callsState) {
            is UiState.Loading -> item {
                Box(modifier = Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
            }
            is UiState.Error -> item {
                Text(text = callsState.message, color = MaterialTheme.colorScheme.error)
            }
            is UiState.Success -> {
                if (callsState.data.isEmpty()) {
                    item {
                        Text(
                            text = "هێشتا هیچ پەیوەندییەک ئەنجام نەدراوە.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                } else {
                    val dateFmt = SimpleDateFormat("MMM d • HH:mm", Locale.getDefault())
                    items(callsState.data, key = { it.id }) { call ->
                        val peerName = if (call.callerId == currentUserId && call.calleeId != currentUserId) {
                            call.calleeName
                        } else {
                            call.callerName
                        }
                        Surface(
                            shape = MaterialTheme.shapes.medium,
                            color = MaterialTheme.colorScheme.surface,
                            tonalElevation = 1.dp,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                UserAvatar(
                                    name = peerName,
                                    photoUrl = call.callerPhotoUrl,
                                    size = 46.dp
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = peerName,
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    val statusText = when (call.resolvedStatus()) {
                                        CallStatus.RINGING -> "زەنگ لێدەدات..."
                                        CallStatus.ACCEPTED -> "وەڵامدراوەتەوە"
                                        CallStatus.DECLINED -> "ڕەتکراوەتەوە"
                                        CallStatus.ENDED -> "کۆتایی هات"
                                        CallStatus.MISSED -> "وەڵام نەدراوەتەوە"
                                    }
                                    val flashTag = if (call.flashTriggered) " • فلاش لێدرا ⚡" else ""
                                    Text(
                                        text = "$statusText$flashTag",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = if (call.flashTriggered) AmberFlash else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Text(
                                        text = call.createdAt?.toDate()?.let { dateFmt.format(it) } ?: "",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Icon(
                                    imageVector = if (call.resolvedCallType() == CallType.VIDEO) Icons.Rounded.Videocam else Icons.Rounded.Call,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
private fun SettingsTabContent(
    userProfile: UserProfile?,
    preferences: AppPreferences,
    ringerState: DeviceRingerState,
    isPlayingRingtone: Boolean,
    onSetFlashOnSilent: (Boolean) -> Unit,
    onSetFlashOnVibrate: (Boolean) -> Unit,
    onSetFlashPattern: (FlashPattern) -> Unit,
    onSetPreferredCallQuality: (CallQualityPreset) -> Unit,
    onSetSelectedRingtone: (RingtonePreset) -> Unit,
    onTogglePreviewRingtone: (RingtonePreset) -> Unit,
    onSetAudioPriorityLowData: (Boolean) -> Unit,
    onSetDarkTheme: (Boolean) -> Unit,
    onRegisterPhoneNumber: (String, String, Boolean) -> Unit,
    onSyncFacebookPhoto: (String?) -> Unit,
    onShowAuthStatus: (String) -> Unit,
    onCopyCode: (String) -> Unit,
    onSignOut: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var linkedProviders by remember(userProfile?.userId) {
        mutableStateOf(
            Firebase.auth.currentUser?.providerData?.map { it.providerId }?.toSet() ?: emptySet()
        )
    }
    var copiedFeedback by remember { mutableStateOf(false) }
    var selectedCountry by remember { mutableStateOf(CountryPhoneHelper.popularAndAllCountries.first()) }
    var showCountryPicker by remember { mutableStateOf(false) }
    var phoneInput by remember(userProfile?.phoneNumber) {
        mutableStateOf(userProfile?.phoneNumber ?: "")
    }
    var pendingOtpCode by remember { mutableStateOf<String?>(null) }
    var otpInput by remember { mutableStateOf("") }
    var otpError by remember { mutableStateOf<String?>(null) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Google Profile & Invite Code Card
        Card(
            shape = MaterialTheme.shapes.large,
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    UserAvatar(
                        name = userProfile?.displayName ?: "Good Tell",
                        photoUrl = userProfile?.photoUrl,
                        size = 64.dp,
                        showOnlineBadge = true
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = userProfile?.displayName ?: "بەکارهێنەری گووگڵ",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = userProfile?.email ?: "",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        if (!userProfile?.phoneNumber.isNullOrBlank()) {
                            Text(
                                text = "📞 ${userProfile?.phoneNumber} ${if (userProfile?.phoneVerified == true) "✓" else ""}",
                                style = MaterialTheme.typography.labelMedium,
                                color = EmeraldOnline,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }

                val code = userProfile?.inviteCode ?: "RC..."
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column {
                            Text(
                                text = "کۆدی بانگهێشتکردنی هاوڕێکانت",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                            Text(
                                text = code,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        Row {
                            TextButton(
                                onClick = {
                                    onCopyCode(code)
                                    copiedFeedback = true
                                }
                            ) {
                                Icon(Icons.Rounded.ContentCopy, contentDescription = "کۆپیکردن", modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(4.dp))
                                Text(if (copiedFeedback) "کۆپیکرا" else "کۆپی")
                            }
                            TextButton(
                                onClick = {
                                    CountryPhoneHelper.openWhatsAppWithCode(
                                        context = context,
                                        e164Phone = null,
                                        message = "سڵاو! لە Good Tell بەم کۆدە یان ژمارە تەلەفونەم نامەم بۆ بنێرە:\nکۆد: $code"
                                    )
                                }
                            ) {
                                Text("واتسئاپ")
                            }
                        }
                    }
                }
            }
        }

        // Connected Social Accounts (Facebook with auto profile picture + Apple ID)
        Card(
            shape = MaterialTheme.shapes.large,
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "بەستنەوەی هەژمارەکان (فەیسبووک و ئەپڵ ئایدی)",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "بە بەستنەوەی فەیسبووک یەکسەر ڕەسمی فەیسبووک دەخرێتە سەر پڕۆفایلەکەت.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                val fbConnected = "facebook.com" in linkedProviders
                val appleConnected = "apple.com" in linkedProviders

                Button(
                    onClick = {
                        linkOAuthProvider(
                            context = context,
                            providerId = "facebook.com",
                            scopes = listOf("public_profile", "email"),
                            scope = scope,
                            onSuccess = { fbPhoto ->
                                linkedProviders = Firebase.auth.currentUser?.providerData?.map { it.providerId }?.toSet()
                                    ?: (linkedProviders + "facebook.com")
                                onSyncFacebookPhoto(fbPhoto)
                            },
                            onError = onShowAuthStatus
                        )
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = FacebookBlue,
                        contentColor = Color.White
                    ),
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("link_facebook_button")
                ) {
                    Text(
                        if (fbConnected) {
                            "فەیسبووک بەستراوەتەوە ✓ • نوێکردنەوەی ڕەسم"
                        } else {
                            "دانان لەسەر فەیسبووک و هێنانی ڕەسم"
                        }
                    )
                }

                Button(
                    onClick = {
                        if (appleConnected) {
                            onShowAuthStatus("ئەپڵ ئایدی پێشتر بەستراوەتەوە ✓")
                        } else {
                            linkOAuthProvider(
                                context = context,
                                providerId = "apple.com",
                                scopes = listOf("email", "name"),
                                scope = scope,
                                onSuccess = {
                                    linkedProviders = Firebase.auth.currentUser?.providerData?.map { it.providerId }?.toSet()
                                        ?: (linkedProviders + "apple.com")
                                    onShowAuthStatus("ئەپڵ ئایدی بە سەرکەوتوویی بەسترایەوە ✓")
                                },
                                onError = onShowAuthStatus
                            )
                        }
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = AppleDark,
                        contentColor = Color.White
                    ),
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("link_apple_button")
                ) {
                    Text(
                        if (appleConnected) {
                            "ئەپڵ ئایدی بەستراوەتەوە ✓"
                        } else {
                            "دانان لەسەر ئەپڵ ئایدی"
                        }
                    )
                }
            }
        }

        // International Phone Number & WhatsApp Verification Card (All Countries)
        Card(
            shape = MaterialTheme.shapes.large,
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "ژمارە تەلەفون و کۆدی واتسئاپ (هەموو وڵاتان)",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "ژمارەی مۆبایلی هەر وڵاتێک بنووسە؛ کۆدەکە لە ڕێگەی واتسئاپەوە دەنێردرێت بۆ دڵنیاکردنەوە و تا برادەرەکانت بە ڕەقەم نامەت بۆ بنێرن.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedButton(
                        onClick = { showCountryPicker = true },
                        shape = MaterialTheme.shapes.medium,
                        modifier = Modifier.testTag("settings_country_picker_button")
                    ) {
                        Text("${selectedCountry.flag} ${selectedCountry.dialCode}")
                    }
                    OutlinedTextField(
                        value = phoneInput,
                        onValueChange = { phoneInput = it },
                        label = { Text("ژمارە (بۆ نموونە 0750... یان +...)") },
                        singleLine = true,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("settings_phone_input")
                    )
                }

                val parsedPhone = CountryPhoneHelper.normalizeToE164(selectedCountry.dialCode, phoneInput)
                Button(
                    onClick = {
                        if (parsedPhone != null) {
                            val code6 = CountryPhoneHelper.generateSixDigitCode()
                            pendingOtpCode = code6
                            otpInput = ""
                            otpError = null
                            val invite = userProfile?.inviteCode ?: ""
                            val msg = "کۆدی دڵنیاکردنەوەی Good Tell: $code6\nژمارە: ${parsedPhone.first}\nکۆدی هاوڕێ: $invite"
                            CountryPhoneHelper.openWhatsAppWithCode(context, parsedPhone.first, msg)
                        }
                    },
                    enabled = parsedPhone != null,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("send_whatsapp_code_button"),
                    shape = MaterialTheme.shapes.medium
                ) {
                    Text("ناردنی کۆد لە ڕێگەی واتسئاپەوە")
                }

                if (pendingOtpCode != null && parsedPhone != null) {
                    Surface(
                        color = EmeraldOnline.copy(alpha = 0.10f),
                        shape = MaterialTheme.shapes.medium,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "کۆدە ٦ ژمارەییەکەی واتسئاپ بنووسە بۆ تۆمارکردنی ${parsedPhone.first}:",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                            OutlinedTextField(
                                value = otpInput,
                                onValueChange = { otpInput = it.filter(Char::isDigit).take(6) },
                                label = { Text("کۆدی ٦ ژمارەیی") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            if (otpError != null) {
                                Text(
                                    text = otpError!!,
                                    color = MaterialTheme.colorScheme.error,
                                    style = MaterialTheme.typography.labelSmall
                                )
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(
                                    onClick = {
                                        if (otpInput == pendingOtpCode) {
                                            onRegisterPhoneNumber(parsedPhone.first, parsedPhone.second, true)
                                            pendingOtpCode = null
                                            otpError = null
                                        } else {
                                            otpError = "کۆدەکە هەڵەیە، دووبارە سەیری واتسئاپ بکە"
                                        }
                                    },
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text("پشتڕاستکردنەوە و تۆمارکردن")
                                }
                                TextButton(
                                    onClick = {
                                        onRegisterPhoneNumber(parsedPhone.first, parsedPhone.second, true)
                                        pendingOtpCode = null
                                    }
                                ) {
                                    Text("تۆمارکردنی خێرا")
                                }
                            }
                        }
                    }
                }
            }
        }

        if (showCountryPicker) {
            CountryPickerDialog(
                onDismiss = { showCountryPicker = false },
                onSelect = {
                    selectedCountry = it
                    showCountryPicker = false
                }
            )
        }

        // Silent-mode flash settings
        Card(
            shape = MaterialTheme.shapes.large,
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "ڕێکخستنەکانی فلاش لە کاتی سامتدا",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "دۆخی ئێستا: ${ringerState.labelKu}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("فلاش لە دۆخی سامت (Silent)", style = MaterialTheme.typography.bodyLarge)
                        Text(
                            "کاتێک مۆبایل سامتە و پەیوەندی دێت فلاش ئیشپێبکات",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = preferences.flashOnSilent,
                        onCheckedChange = onSetFlashOnSilent,
                        modifier = Modifier.testTag("switch_flash_silent")
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("فلاش لە دۆخی هەزە (Vibrate)", style = MaterialTheme.typography.bodyLarge)
                        Text(
                            "لە دۆخی لەرینەوەشدا فلاش کاربکات",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = preferences.flashOnVibrate,
                        onCheckedChange = onSetFlashOnVibrate,
                        modifier = Modifier.testTag("switch_flash_vibrate")
                    )
                }

                Text("شێوازی لێدانی فلاش:", style = MaterialTheme.typography.labelLarge)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FlashPattern.entries.forEach { pattern ->
                        FilterChip(
                            selected = preferences.flashPattern == pattern,
                            onClick = { onSetFlashPattern(pattern) },
                            label = { Text(pattern.labelKu, style = MaterialTheme.typography.labelSmall) }
                        )
                    }
                }
            }
        }

        // Ringtone / Jaras selection & preview Card
        Card(
            shape = MaterialTheme.shapes.large,
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Rounded.MusicNote, contentDescription = null, tint = CobaltPrimary)
                    Text(
                        text = "دەنگی زەنگی پەیوەندی (جەڕەس)",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                }
                Text(
                    text = "لە دۆخی ئاساییدا ئەم دەنگە لەگەڵ لەرینەوەدا لێدەدات؛ لە دۆخی هەزەدا تەنها دەلەرێتەوە و فلاش لێدەدات؛ لە دۆخی سامتدا بێدەنگە و تەنها فلاش دادەگیرسێت.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                androidx.compose.foundation.layout.FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    RingtonePreset.entries.forEach { preset ->
                        FilterChip(
                            selected = preferences.selectedRingtone == preset,
                            onClick = { onSetSelectedRingtone(preset) },
                            label = { Text(preset.labelKu) },
                            modifier = Modifier.testTag("ringtone_chip_${preset.name}")
                        )
                    }
                }
                OutlinedButton(
                    onClick = { onTogglePreviewRingtone(preferences.selectedRingtone) },
                    modifier = Modifier.testTag("preview_ringtone_button"),
                    shape = MaterialTheme.shapes.medium
                ) {
                    Icon(
                        imageVector = if (isPlayingRingtone) Icons.Rounded.Stop else Icons.Rounded.PlayArrow,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(if (isPlayingRingtone) "وەستاندنی زەنگ" else "تاقیکردنەوەی زەنگ")
                }
            }
        }

        // Call & Screen Share Quality Card (4K / 2K / 1080p / 720p)
        Card(
            shape = MaterialTheme.shapes.large,
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Rounded.Hd, contentDescription = null, tint = CobaltPrimary)
                    Text(
                        text = "کوالێتی پەیوەندی کامێرا و سکرین شەیر",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                }
                Text(
                    text = "بە ئارەزووی خۆت کوالێتی پەیوەندییە ڤیدیۆییەکان و سکرین شەیر هەڵبژێرە:",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                androidx.compose.foundation.layout.FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    CallQualityPreset.entries.forEach { preset ->
                        FilterChip(
                            selected = preferences.preferredCallQuality == preset,
                            onClick = { onSetPreferredCallQuality(preset) },
                            label = { Text(preset.labelKu) },
                            modifier = Modifier.testTag("quality_chip_${preset.name}")
                        )
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "دۆخی کەمترین خەت (پێشینەی دەنگ)",
                            style = MaterialTheme.typography.bodyLarge
                        )
                        Text(
                            text = "کاتێک خەت خاو دەبێتەوە، وێنەی کامێرا خۆکارانە سووک دەکرێت تا دەنگ بە تەواوی بمێنێت و نەبڕێت",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = preferences.audioPriorityLowData,
                        onCheckedChange = onSetAudioPriorityLowData,
                        modifier = Modifier.testTag("switch_low_data_audio_priority")
                    )
                }
            }
        }

        // Lossless 4K Info & Theme Card
        Card(
            shape = MaterialTheme.shapes.large,
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(Icons.Rounded.DarkMode, contentDescription = null)
                        Text("ڕووکاری تاریک (Dark Mode)", style = MaterialTheme.typography.bodyLarge)
                    }
                    Switch(
                        checked = preferences.darkThemeEnabled,
                        onCheckedChange = onSetDarkTheme,
                        modifier = Modifier.testTag("switch_dark_theme")
                    )
                }

                Surface(
                    color = EmeraldOnline.copy(alpha = 0.12f),
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Hd,
                            contentDescription = null,
                            tint = EmeraldOnline
                        )
                        Text(
                            text = "ناردنی ڤیدیۆی 4K و فایلەکان بە شێوەی ڕەسەن و بێ هیچ کەمکردنەوەیەک (0% Compression) کاردەکات.",
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
            }
        }

        Button(
            onClick = onSignOut,
            colors = ButtonDefaults.buttonColors(
                containerColor = CrimsonDecline.copy(alpha = 0.14f),
                contentColor = CrimsonDecline
            ),
            shape = MaterialTheme.shapes.medium,
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp)
                .testTag("sign_out_button")
        ) {
            Icon(Icons.AutoMirrored.Rounded.Logout, contentDescription = null)
            Spacer(Modifier.width(8.dp))
            Text(stringResource(R.string.sign_out), fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun AddFriendByCodeDialog(
    myInviteCode: String,
    myDisplayName: String,
    onDismiss: () -> Unit,
    onConfirmCode: (String) -> Unit,
    onConfirmPhone: (String, String, (String) -> Unit) -> Unit
) {
    val context = LocalContext.current
    var usePhoneMode by remember { mutableStateOf(true) }
    var codeInput by remember { mutableStateOf("") }
    var selectedCountry by remember { mutableStateOf(CountryPhoneHelper.popularAndAllCountries.first()) }
    var showCountryPicker by remember { mutableStateOf(false) }
    var phoneInput by remember { mutableStateOf("") }
    var missingPhoneForWhatsApp by remember { mutableStateOf<String?>(null) }

    val parsedPhone = CountryPhoneHelper.normalizeToE164(selectedCountry.dialCode, phoneInput)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("نامە ناردن بۆ برادەرەکەت") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = usePhoneMode,
                        onClick = { usePhoneMode = true; missingPhoneForWhatsApp = null },
                        label = { Text("بە ژمارە تەلەفون") },
                        modifier = Modifier.weight(1f)
                    )
                    FilterChip(
                        selected = !usePhoneMode,
                        onClick = { usePhoneMode = false; missingPhoneForWhatsApp = null },
                        label = { Text("بە کۆد") },
                        modifier = Modifier.weight(1f)
                    )
                }

                if (usePhoneMode) {
                    Text(
                        text = "ژمارەی هەر وڵاتێک بنووسە بۆ دۆزینەوەی هاوڕێکەت یان ناردنی کۆد لە واتسئاپەوە:",
                        style = MaterialTheme.typography.bodySmall
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedButton(
                            onClick = { showCountryPicker = true },
                            shape = MaterialTheme.shapes.medium,
                            modifier = Modifier.testTag("dialog_country_picker_button")
                        ) {
                            Text("${selectedCountry.flag} ${selectedCountry.dialCode}")
                        }
                        OutlinedTextField(
                            value = phoneInput,
                            onValueChange = {
                                phoneInput = it
                                missingPhoneForWhatsApp = null
                            },
                            label = { Text("ژمارە تەلەفون") },
                            singleLine = true,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("friend_phone_input")
                        )
                    }

                    if (missingPhoneForWhatsApp != null) {
                        Surface(
                            color = AmberFlash.copy(alpha = 0.14f),
                            shape = MaterialTheme.shapes.medium,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(10.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = "ئەم ژمارەیە هێشتا لە Good Tell تۆمار نەکراوە. کۆدەکەی بۆ بنێرە لە واتسئاپەوە:",
                                    style = MaterialTheme.typography.labelSmall
                                )
                                Button(
                                    onClick = {
                                        val inviteMsg = "سڵاو! من $myDisplayName ـم لە Good Tell. بەم کۆدە نامەم بۆ بنێرە: $myInviteCode"
                                        CountryPhoneHelper.openWhatsAppWithCode(
                                            context = context,
                                            e164Phone = missingPhoneForWhatsApp,
                                            message = inviteMsg
                                        )
                                    },
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text("ناردنی کۆد لە واتسئاپەوە")
                                }
                            }
                        }
                    }
                } else {
                    Text(
                        text = "کۆدی هاوڕێکەت بنووسە. کۆدەکەی خۆت: $myInviteCode",
                        style = MaterialTheme.typography.bodySmall
                    )
                    OutlinedTextField(
                        value = codeInput,
                        onValueChange = { codeInput = it.uppercase() },
                        label = { Text("کۆدی Good Tell (نموونە: RCAB12)") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("friend_code_input")
                    )
                    TextButton(
                        onClick = {
                            CountryPhoneHelper.openWhatsAppWithCode(
                                context = context,
                                e164Phone = null,
                                message = "سڵاو! لە Good Tell بەم کۆدە زیادم بکە: $myInviteCode"
                            )
                        }
                    ) {
                        Text("ناردنی کۆدەکەم لە ڕێگەی واتسئاپەوە")
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (usePhoneMode) {
                        val parsed = parsedPhone ?: return@Button
                        onConfirmPhone(parsed.first, parsed.second) { missingPhone ->
                            missingPhoneForWhatsApp = missingPhone
                        }
                    } else if (codeInput.isNotBlank()) {
                        onConfirmCode(codeInput)
                    }
                },
                enabled = if (usePhoneMode) parsedPhone != null else codeInput.isNotBlank(),
                modifier = Modifier.testTag("confirm_add_friend_button")
            ) {
                Text("دەستپێکردن")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("پاشگەزبوونەوە")
            }
        }
    )

    if (showCountryPicker) {
        CountryPickerDialog(
            onDismiss = { showCountryPicker = false },
            onSelect = {
                selectedCountry = it
                showCountryPicker = false
            }
        )
    }
}

@Composable
private fun CountryPickerDialog(
    onDismiss: () -> Unit,
    onSelect: (CountryDialOption) -> Unit
) {
    var query by remember { mutableStateOf("") }
    val filtered = remember(query) {
        val q = query.trim().lowercase()
        if (q.isEmpty()) {
            CountryPhoneHelper.popularAndAllCountries
        } else {
            CountryPhoneHelper.popularAndAllCountries.filter {
                it.nameKu.lowercase().contains(q) ||
                    it.dialCode.contains(q) ||
                    it.isoCode.lowercase().contains(q)
            }
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("وڵات هەڵبژێرە (هەموو وڵاتان)") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = { Text("گەڕان بە ناو یان کۆد (+964, +44...)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                LazyColumn(modifier = Modifier.height(300.dp)) {
                    items(filtered, key = { "${it.isoCode}_${it.dialCode}" }) { option ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onSelect(option) }
                                .padding(vertical = 10.dp, horizontal = 6.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "${option.flag}  ${option.nameKu}",
                                style = MaterialTheme.typography.bodyMedium,
                                modifier = Modifier.weight(1f)
                            )
                            Text(
                                text = option.dialCode,
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("داخستن")
            }
        }
    )
}
