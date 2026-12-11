package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.data.ChatRepository
import com.example.data.PreferencesRepository
import com.example.hardware.CallRingtonePlayer
import com.example.hardware.NetworkQualityMonitor
import com.example.hardware.SilentFlashController
import com.example.model.CallStatus
import com.example.model.CallType
import com.example.ui.screens.ActiveCallScreen
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.ChatScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.IncomingCallOverlay
import com.example.ui.theme.RonaChatTheme
import com.example.ui.viewmodel.MessengerViewModel
import com.google.firebase.Firebase
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore

private const val ROUTE_HOME = "home"
private const val ROUTE_CHAT = "chat/{chatId}"

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            AppContent()
        }
    }
}

@Composable
fun AppContent(auth: FirebaseAuth? = null) {
    val context = LocalContext.current
    val firebaseReady = remember(context) {
        auth != null || FirebaseApp.getApps(context).isNotEmpty() || FirebaseApp.initializeApp(context) != null
    }
    if (!firebaseReady) {
        RonaChatTheme(darkTheme = isSystemInDarkTheme()) {
            Surface(modifier = Modifier.fillMaxSize()) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(24.dp),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = "ڕێکخستنی Firebase تەواو نییە",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center
                    )
                    Text(
                        text = "فایلی google-services.json لەم بڵاوکراوەیەدا نییە. تکایە لە GitHub فایلی app/google-services.json دابنێ.",
                        style = MaterialTheme.typography.bodyMedium,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(top = 12.dp)
                    )
                }
            }
        }
        return
    }

    val resolvedAuth = remember(auth) { auth ?: Firebase.auth }
    var currentUser by remember { mutableStateOf(resolvedAuth.currentUser) }
    DisposableEffect(resolvedAuth) {
        val listener = FirebaseAuth.AuthStateListener { firebaseAuth ->
            currentUser = firebaseAuth.currentUser
        }
        resolvedAuth.addAuthStateListener(listener)
        onDispose { resolvedAuth.removeAuthStateListener(listener) }
    }

    val user = currentUser
    if (user == null) {
        RonaChatTheme(darkTheme = isSystemInDarkTheme()) {
            AuthScreen(onAuthSuccess = { currentUser = resolvedAuth.currentUser })
        }
    } else {
        val uid = user.uid
        key(uid) {
            AuthenticatedMessengerApp(currentUserId = uid)
        }
    }
}

@Composable
private fun AuthenticatedMessengerApp(currentUserId: String) {
    val viewModel: MessengerViewModel = viewModel(
        key = currentUserId,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                val databaseId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(databaseId)
                MessengerViewModel(
                    chatRepository = ChatRepository(db),
                    preferencesRepository = PreferencesRepository(app.applicationContext),
                    silentFlashController = SilentFlashController(app.applicationContext),
                    callRingtonePlayer = CallRingtonePlayer(app.applicationContext),
                    networkQualityMonitor = NetworkQualityMonitor(app.applicationContext),
                    appContext = app.applicationContext,
                    currentUserId = currentUserId
                )
            }
        }
    )

    val preferences by viewModel.preferences.collectAsStateWithLifecycle()
    val userProfile by viewModel.userProfile.collectAsStateWithLifecycle()
    val chatsState by viewModel.chatsState.collectAsStateWithLifecycle()
    val activeChat by viewModel.activeChat.collectAsStateWithLifecycle()
    val messagesState by viewModel.messagesState.collectAsStateWithLifecycle()
    val callsState by viewModel.callsState.collectAsStateWithLifecycle()
    val activeCall by viewModel.activeCall.collectAsStateWithLifecycle()
    val adminUsersState by viewModel.adminUsersState.collectAsStateWithLifecycle()
    val adminChatsState by viewModel.adminChatsState.collectAsStateWithLifecycle()
    val selectedAdminChatId by viewModel.selectedAdminChatId.collectAsStateWithLifecycle()
    val adminMessagesState by viewModel.adminMessagesState.collectAsStateWithLifecycle()
    val ringerState by viewModel.ringerState.collectAsStateWithLifecycle()
    val isFlashBlinking by viewModel.isFlashBlinking.collectAsStateWithLifecycle()
    val isTorchLitNow by viewModel.isTorchLitNow.collectAsStateWithLifecycle()
    val isManualTorchActive by viewModel.isManualTorchActive.collectAsStateWithLifecycle()
    val isPlayingRingtone by viewModel.isPlayingRingtone.collectAsStateWithLifecycle()
    val networkStatus by viewModel.networkStatus.collectAsStateWithLifecycle()
    val searchQuery by viewModel.searchQuery.collectAsStateWithLifecycle()
    val phoneLookupResult by viewModel.phoneLookupResult.collectAsStateWithLifecycle()
    val searchedPhoneE164 by viewModel.searchedPhoneE164.collectAsStateWithLifecycle()
    val isSearchingPhone by viewModel.isSearchingPhone.collectAsStateWithLifecycle()
    val statusMessage by viewModel.statusMessage.collectAsStateWithLifecycle()
    val isBusy by viewModel.isBusy.collectAsStateWithLifecycle()

    val navController = rememberNavController()

    RonaChatTheme(darkTheme = preferences.darkThemeEnabled || isSystemInDarkTheme()) {
        Box(modifier = Modifier.fillMaxSize()) {
            NavHost(
                navController = navController,
                startDestination = ROUTE_HOME
            ) {
                composable(ROUTE_HOME) {
                    HomeScreen(
                        currentUserId = currentUserId,
                        isAdmin = viewModel.isAdmin,
                        userProfile = userProfile,
                        chatsState = chatsState,
                        activeChat = activeChat,
                        messagesState = messagesState,
                        callsState = callsState,
                        adminUsersState = adminUsersState,
                        adminChatsState = adminChatsState,
                        selectedAdminChatId = selectedAdminChatId,
                        adminMessagesState = adminMessagesState,
                        preferences = preferences,
                        ringerState = ringerState,
                        isManualTorchActive = isManualTorchActive,
                        isPlayingRingtone = isPlayingRingtone,
                        hasHardwareFlash = viewModel.hasHardwareFlash,
                        searchQuery = searchQuery,
                        phoneLookupResult = phoneLookupResult,
                        searchedPhoneE164 = searchedPhoneE164,
                        isSearchingPhone = isSearchingPhone,
                        statusMessage = statusMessage,
                        isBusy = isBusy,
                        onSearchQueryChange = viewModel::updateSearchQuery,
                        onOpenChat = { chatId ->
                            viewModel.selectChat(chatId)
                            navController.navigate("chat/$chatId") {
                                launchSingleTop = true
                            }
                        },
                        onSelectAdminChat = viewModel::selectAdminChat,
                        onAddFriendByCode = viewModel::addFriendByCode,
                        onAddFriendByPhone = viewModel::addFriendByPhoneNumber,
                        onRegisterPhoneNumber = viewModel::registerUserPhoneNumber,
                        onSendText = viewModel::sendTextMessage,
                        onSendOriginalMedia = viewModel::sendOriginalMedia,
                        onStartCallWithPeer = { chat, type -> viewModel.startCallWithChatPeer(chat, type) },
                        onTriggerTestCall = { type -> viewModel.triggerIncomingCallTest(type) },
                        onToggleManualTorch = viewModel::toggleManualTorchTest,
                        onRefreshRinger = viewModel::refreshRingerMode,
                        onSetFlashOnSilent = viewModel::setFlashOnSilent,
                        onSetFlashOnVibrate = viewModel::setFlashOnVibrate,
                        onSetFlashPattern = viewModel::setFlashPattern,
                        onSetPreferredCallQuality = viewModel::setPreferredCallQuality,
                        onSetSelectedRingtone = viewModel::setSelectedRingtone,
                        onTogglePreviewRingtone = viewModel::togglePreviewRingtone,
                        onSetAudioPriorityLowData = viewModel::setAudioPriorityLowData,
                        onSetDarkTheme = viewModel::setDarkThemeEnabled,
                        onSyncFacebookPhoto = viewModel::syncConnectedFacebookPhoto,
                        onShowAuthStatus = viewModel::postStatusMessage,
                        onClearStatusMessage = viewModel::clearStatusMessage
                    )
                }

                composable(
                    route = ROUTE_CHAT,
                    arguments = listOf(navArgument("chatId") { type = NavType.StringType })
                ) { backStackEntry ->
                    val chatId = backStackEntry.arguments?.getString("chatId") ?: ""
                    LaunchedEffect(chatId) {
                        viewModel.selectChat(chatId)
                    }
                    val chat = activeChat
                    if (chat == null) {
                        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            CircularProgressIndicator()
                        }
                    } else {
                        ChatScreen(
                            chat = chat,
                            messagesState = messagesState,
                            currentUserId = currentUserId,
                            preferredQuality = preferences.preferredCallQuality,
                            isBusy = isBusy,
                            showBackButton = true,
                            onBack = { navController.popBackStack() },
                            onSendText = { text -> viewModel.sendTextMessage(chat, text) },
                            onSendOriginalMedia = { uri, type, caption ->
                                viewModel.sendOriginalMedia(chat, uri, type, caption)
                            },
                            onSelectCallQuality = viewModel::setPreferredCallQuality,
                            onStartAudioCall = { viewModel.startCallWithChatPeer(chat, CallType.AUDIO) },
                            onStartVideoCall = { quality ->
                                viewModel.startCallWithChatPeer(chat, CallType.VIDEO, quality)
                            },
                            onStartScreenShare = { quality ->
                                viewModel.startCallWithChatPeer(chat, CallType.SCREEN_SHARE, quality)
                            }
                        )
                    }
                }
            }

            val call = activeCall
            if (call != null) {
                if (call.resolvedStatus() == CallStatus.ACCEPTED) {
                    ActiveCallScreen(
                        call = call,
                        currentUserId = currentUserId,
                        preferredQuality = preferences.preferredCallQuality,
                        networkStatus = networkStatus,
                        audioPriorityLowData = preferences.audioPriorityLowData,
                        onToggleAudioPriorityLowData = viewModel::setAudioPriorityLowData,
                        onSelectQuality = viewModel::setPreferredCallQuality,
                        onSwitchCallMode = { mode, quality ->
                            viewModel.switchCallMediaMode(call.id, mode, quality)
                        },
                        onEndCall = { viewModel.endCall(call.id) }
                    )
                } else {
                    IncomingCallOverlay(
                        call = call,
                        currentUserId = currentUserId,
                        ringerState = ringerState,
                        isFlashBlinking = isFlashBlinking,
                        isTorchLitNow = isTorchLitNow,
                        onAccept = { viewModel.acceptCall(call.id) },
                        onDecline = { viewModel.declineCall(call.id) },
                        onEnd = { viewModel.endCall(call.id) }
                    )
                }
            }
        }
    }
}
