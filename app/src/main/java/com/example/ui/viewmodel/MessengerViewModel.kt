package com.example.ui.viewmodel

import android.content.Context
import android.net.Uri
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.ChatRepository
import com.example.data.PhoneNotRegisteredException
import com.example.data.PreferencesRepository
import com.example.hardware.CallRingtonePlayer
import com.example.hardware.NetworkQualityMonitor
import com.example.hardware.NetworkStatus
import com.example.hardware.SilentFlashController
import com.example.media.MediaAttachmentHelper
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
import com.example.util.CountryPhoneHelper
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@OptIn(ExperimentalCoroutinesApi::class)
class MessengerViewModel(
    private val chatRepository: ChatRepository,
    private val preferencesRepository: PreferencesRepository,
    private val silentFlashController: SilentFlashController,
    private val callRingtonePlayer: CallRingtonePlayer,
    private val networkQualityMonitor: NetworkQualityMonitor,
    private val appContext: Context,
    val currentUserId: String,
    val isAdmin: Boolean = chatRepository.isCurrentUserAdmin()
) : ViewModel() {

    private val _statusMessage = MutableStateFlow<String?>(null)
    val statusMessage: StateFlow<String?> = _statusMessage.asStateFlow()

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    private val _selectedChatId = MutableStateFlow<String?>(null)
    val selectedChatId: StateFlow<String?> = _selectedChatId.asStateFlow()

    private val _selectedAdminChatId = MutableStateFlow<String?>(null)
    val selectedAdminChatId: StateFlow<String?> = _selectedAdminChatId.asStateFlow()

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _phoneLookupResult = MutableStateFlow<PhoneDirectoryRecord?>(null)
    val phoneLookupResult: StateFlow<PhoneDirectoryRecord?> = _phoneLookupResult.asStateFlow()

    private val _searchedPhoneE164 = MutableStateFlow<String?>(null)
    val searchedPhoneE164: StateFlow<String?> = _searchedPhoneE164.asStateFlow()

    private val _isSearchingPhone = MutableStateFlow(false)
    val isSearchingPhone: StateFlow<Boolean> = _isSearchingPhone.asStateFlow()

    val ringerState: StateFlow<DeviceRingerState> = silentFlashController.ringerState
    val isFlashBlinking: StateFlow<Boolean> = silentFlashController.isFlashBlinking
    val isTorchLitNow: StateFlow<Boolean> = silentFlashController.isTorchLitNow
    val isManualTorchActive: StateFlow<Boolean> = silentFlashController.isManualTestActive
    val isPlayingRingtone: StateFlow<Boolean> = callRingtonePlayer.isPlayingRingtone
    val networkStatus: StateFlow<NetworkStatus> = networkQualityMonitor.networkStatus
    val estimatedDownKbps: StateFlow<Int> = networkQualityMonitor.estimatedDownKbps
    val hasHardwareFlash: Boolean = silentFlashController.hasHardwareFlash

    val preferences: StateFlow<AppPreferences> = preferencesRepository.preferencesFlow
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = AppPreferences()
        )

    val userProfile: StateFlow<UserProfile?> = chatRepository.observeUserProfile(currentUserId)
        .catch { error ->
            val firestoreError = unwrapFirestoreError(error) ?: return@catch
            Log.w(TAG, "Profile stream error", firestoreError)
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = null
        )

    val chatsState: StateFlow<UiState<List<ChatThread>>> = chatRepository.observeChats(currentUserId)
        .map<List<ChatThread>, UiState<List<ChatThread>>> { UiState.Success(it) }
        .catch { error ->
            val firestoreError = unwrapFirestoreError(error)
            if (firestoreError == null && error is CancellationException) throw error
            val rootError = firestoreError ?: error
            Log.w(TAG, "Error observing chats", rootError)
            emit(UiState.Error(rootError.message ?: "نەتوانرا گفتوگۆکان بهێنرێن"))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = UiState.Loading
        )

    val activeChat: StateFlow<ChatThread?> = combine(chatsState, _selectedChatId) { state, chatId ->
        val list = (state as? UiState.Success)?.data ?: emptyList()
        list.firstOrNull { it.id == chatId }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
        initialValue = null
    )

    val messagesState: StateFlow<UiState<List<ChatMessage>>> = _selectedChatId
        .flatMapLatest { chatId ->
            if (chatId.isNullOrBlank()) {
                flowOf(UiState.Success(emptyList()))
            } else {
                chatRepository.observeMessages(chatId, currentUserId)
                    .map<List<ChatMessage>, UiState<List<ChatMessage>>> { UiState.Success(it) }
                    .catch { error ->
                        val firestoreError = unwrapFirestoreError(error)
                        if (firestoreError == null && error is CancellationException) throw error
                        val rootError = firestoreError ?: error
                        Log.w(TAG, "Error observing messages", rootError)
                        emit(UiState.Error(rootError.message ?: "نەتوانرا نامەکان بهێنرێن"))
                    }
            }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = UiState.Loading
        )

    val callsState: StateFlow<UiState<List<CallSession>>> = chatRepository.observeCalls(currentUserId)
        .map<List<CallSession>, UiState<List<CallSession>>> { UiState.Success(it) }
        .catch { error ->
            val firestoreError = unwrapFirestoreError(error)
            if (firestoreError == null && error is CancellationException) throw error
            val rootError = firestoreError ?: error
            Log.w(TAG, "Error observing calls", rootError)
            emit(UiState.Error(rootError.message ?: "نەتوانرا پەیوەندییەکان بهێنرێن"))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = UiState.Loading
        )

    val activeCall: StateFlow<CallSession?> = callsState.map { state ->
        val calls = (state as? UiState.Success)?.data ?: emptyList()
        calls.firstOrNull { call ->
            val st = call.resolvedStatus()
            st == CallStatus.RINGING || st == CallStatus.ACCEPTED
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
        initialValue = null
    )

    val adminUsersState: StateFlow<UiState<List<UserProfile>>> = if (isAdmin) {
        chatRepository.observeAllUsersForAdmin()
            .map<List<UserProfile>, UiState<List<UserProfile>>> { UiState.Success(it) }
            .catch { error ->
                val firestoreError = unwrapFirestoreError(error)
                if (firestoreError == null && error is CancellationException) throw error
                val rootError = firestoreError ?: error
                Log.w(TAG, "Error observing admin users", rootError)
                emit(UiState.Error(rootError.message ?: "نەتوانرا هەژمارەکان بهێنرێن"))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = UiState.Loading
            )
    } else {
        MutableStateFlow(UiState.Success(emptyList()))
    }

    val adminChatsState: StateFlow<UiState<List<ChatThread>>> = if (isAdmin) {
        chatRepository.observeAllChatsForAdmin()
            .map<List<ChatThread>, UiState<List<ChatThread>>> { UiState.Success(it) }
            .catch { error ->
                val firestoreError = unwrapFirestoreError(error)
                if (firestoreError == null && error is CancellationException) throw error
                val rootError = firestoreError ?: error
                Log.w(TAG, "Error observing admin chats", rootError)
                emit(UiState.Error(rootError.message ?: "نەتوانرا چاتەکان بهێنرێن"))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = UiState.Loading
            )
    } else {
        MutableStateFlow(UiState.Success(emptyList()))
    }

    val adminMessagesState: StateFlow<UiState<List<ChatMessage>>> = if (isAdmin) {
        _selectedAdminChatId
            .flatMapLatest { chatId ->
                if (chatId.isNullOrBlank()) {
                    flowOf(UiState.Success(emptyList()))
                } else {
                    chatRepository.observeChatMessagesForAdmin(chatId)
                        .map<List<ChatMessage>, UiState<List<ChatMessage>>> { UiState.Success(it) }
                        .catch { error ->
                            val firestoreError = unwrapFirestoreError(error)
                            if (firestoreError == null && error is CancellationException) throw error
                            val rootError = firestoreError ?: error
                            Log.w(TAG, "Error observing admin messages", rootError)
                            emit(UiState.Error(rootError.message ?: "نەتوانرا نامەکان بهێنرێن"))
                        }
                }
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = UiState.Loading
            )
    } else {
        MutableStateFlow(UiState.Success(emptyList()))
    }

    private var flashedCallId: String? = null
    private var activeRingingSignature: String? = null

    init {
        viewModelScope.launch {
            chatRepository.ensureUserRegistered().onFailure { err ->
                _statusMessage.value = err.localizedMessage ?: "هەڵە لە تۆمارکردنی هەژمار"
            }
        }

        // Automatically trigger camera flash and ringtone/vibration when an incoming call arrives
        viewModelScope.launch {
            combine(activeCall, preferences, ringerState) { call, prefs, currentRinger ->
                Triple(call, prefs, currentRinger)
            }.collectLatest { (call, prefs, currentRinger) ->
                val isIncomingRinging = call != null &&
                    call.resolvedStatus() == CallStatus.RINGING &&
                    call.calleeId == currentUserId

                if (isIncomingRinging && call != null) {
                    val refreshedRinger = silentFlashController.refreshRingerState()
                    val shouldFlash = silentFlashController.shouldFlashForIncomingCall(prefs)
                    if (shouldFlash) {
                        silentFlashController.startIncomingCallFlash(prefs.flashPattern)
                        if (!call.flashTriggered && flashedCallId != call.id) {
                            flashedCallId = call.id
                            chatRepository.markCallFlashTriggered(call.id)
                        }
                    } else {
                        silentFlashController.stopIncomingCallFlash()
                    }

                    val signature = "${call.id}|${refreshedRinger.name}|${prefs.selectedRingtone.name}|${currentRinger.name}"
                    if (activeRingingSignature != signature) {
                        activeRingingSignature = signature
                        callRingtonePlayer.startRinging(refreshedRinger, prefs.selectedRingtone)
                    }
                } else {
                    if (activeRingingSignature != null) {
                        activeRingingSignature = null
                        callRingtonePlayer.stopRinging()
                    }
                    if (!silentFlashController.isManualTestActive.value) {
                        silentFlashController.stopIncomingCallFlash()
                    }
                }
            }
        }
    }

    fun selectChat(chatId: String?) {
        _selectedChatId.value = chatId
    }

    fun selectAdminChat(chatId: String?) {
        _selectedAdminChatId.value = chatId
    }

    fun updateSearchQuery(query: String) {
        _searchQuery.value = query
        val digitsOnly = query.filter(Char::isDigit)
        if (digitsOnly.length >= 6) {
            val parsed = CountryPhoneHelper.normalizeToE164("+964", query)
            if (parsed != null) {
                _searchedPhoneE164.value = parsed.first
                _isSearchingPhone.value = true
                viewModelScope.launch {
                    val result = chatRepository.lookupUserByPhoneNumber(parsed.second)
                    if (_searchQuery.value == query) {
                        _phoneLookupResult.value = result.getOrNull()
                        _isSearchingPhone.value = false
                    }
                }
                return
            }
        }
        _searchedPhoneE164.value = null
        _phoneLookupResult.value = null
        _isSearchingPhone.value = false
    }

    fun clearStatusMessage() {
        _statusMessage.value = null
    }

    fun postStatusMessage(message: String) {
        _statusMessage.value = message
    }

    fun syncConnectedFacebookPhoto(photoUrl: String?) {
        viewModelScope.launch {
            chatRepository.syncProfilePhoto(photoUrl)
                .onSuccess { updated ->
                    _statusMessage.value = if (!updated.isNullOrBlank()) {
                        "فەیسبووک بەسترایەوە و ڕەسمی پڕۆفایلەکەت بە سەرکەوتوویی دانرا"
                    } else {
                        "هەژماری فەیسبووک بەسترایەوە"
                    }
                }
                .onFailure { err ->
                    _statusMessage.value = err.localizedMessage ?: "هەڵە لە نوێکردنەوەی ڕەسمی فەیسبووک"
                }
        }
    }

    fun addFriendByCode(code: String, onChatReady: (String) -> Unit) {
        viewModelScope.launch {
            _isBusy.value = true
            chatRepository.startChatByInviteCode(code)
                .onSuccess { chatId ->
                    _isBusy.value = false
                    onChatReady(chatId)
                }
                .onFailure { err ->
                    _isBusy.value = false
                    _statusMessage.value = err.message ?: "هەڵە لە دۆزینەوەی هاوڕێ"
                }
        }
    }

    fun addFriendByPhoneNumber(
        e164Phone: String,
        phoneKey: String,
        onChatReady: (String) -> Unit,
        onPhoneNotFoundOfferWhatsApp: (String) -> Unit
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            chatRepository.startChatByPhoneNumber(e164Phone, phoneKey)
                .onSuccess { chatId ->
                    _isBusy.value = false
                    onChatReady(chatId)
                }
                .onFailure { err ->
                    _isBusy.value = false
                    if (err is PhoneNotRegisteredException) {
                        onPhoneNotFoundOfferWhatsApp(err.e164Phone)
                    } else {
                        _statusMessage.value = err.message ?: "هەڵە لە گەڕان بەدوای ژمارەدا"
                    }
                }
        }
    }

    fun registerUserPhoneNumber(e164Phone: String, phoneKey: String, verified: Boolean = true) {
        viewModelScope.launch {
            _isBusy.value = true
            chatRepository.registerPhoneNumber(e164Phone, phoneKey, verified)
                .onSuccess {
                    _statusMessage.value = "ژمارەکەت ($e164Phone) بە سەرکەوتوویی تۆمار کرا و هاوڕێکانت دەتوانن نامەت بۆ بنێرن"
                }
                .onFailure { err ->
                    _statusMessage.value = err.message ?: "نەتوانرا ژمارە تەلەفون تۆمار بکرێت"
                }
            _isBusy.value = false
        }
    }

    fun sendTextMessage(chat: ChatThread, text: String) {
        val senderName = userProfile.value?.displayName ?: "من"
        viewModelScope.launch {
            chatRepository.sendTextMessage(chat, senderName, text)
                .onFailure { err ->
                    _statusMessage.value = err.message ?: "نەتوانرا نامەکە بنێردرێت"
                }
        }
    }

    fun sendOriginalMedia(
        chat: ChatThread,
        uri: Uri,
        requestedType: MessageType? = null,
        caption: String = ""
    ) {
        val senderName = userProfile.value?.displayName ?: "من"
        viewModelScope.launch {
            _isBusy.value = true
            MediaAttachmentHelper.importOriginalQuality(appContext, uri, requestedType)
                .onSuccess { metadata ->
                    chatRepository.sendAttachmentMessage(chat, senderName, caption, metadata)
                        .onSuccess {
                            val sizeLabel = MediaAttachmentHelper.formatByteSize(metadata.sizeBytes)
                            _statusMessage.value = if (metadata.is4k) {
                                "ڤیدیۆی 4K بە کوالێتی ڕەسەن نێردرا ($sizeLabel)"
                            } else {
                                "بە کوالێتی ڕەسەن و بێ کەمکردنەوە نێردرا ($sizeLabel)"
                            }
                        }
                        .onFailure { err ->
                            _statusMessage.value = err.message ?: "نەتوانرا فایلەکە بنێردرێت"
                        }
                }
                .onFailure { err ->
                    _statusMessage.value = err.message ?: "نەتوانرا فایلەکە بخوێنرێتەوە"
                }
            _isBusy.value = false
        }
    }

    fun startCallWithChatPeer(
        chat: ChatThread,
        callType: CallType,
        qualityPreset: CallQualityPreset = preferences.value.preferredCallQuality
    ) {
        val peerUid = if (chat.selfChat) {
            currentUserId
        } else {
            chat.memberUids.firstOrNull { it != currentUserId } ?: currentUserId
        }
        val peerName = if (chat.selfChat) {
            userProfile.value?.displayName ?: "تاقیکردنەوەی پەیوەندی"
        } else {
            chat.peerName ?: chat.title
        }
        viewModelScope.launch {
            silentFlashController.refreshRingerState()
            chatRepository.startCall(peerUid, peerName, callType, qualityPreset)
                .onSuccess { callId ->
                    // If testing on self-chat with VIDEO or SCREEN_SHARE, enter active call immediately if desired?
                    // Keeping RINGING allows silent flash test; user taps Accept to open 4K Camera / 4K Screen Share.
                }
                .onFailure { err ->
                    _statusMessage.value = err.message ?: "نەتوانرا پەیوەندی دەست پێبکرێت"
                }
        }
    }

    fun triggerIncomingCallTest(
        callType: CallType = CallType.VIDEO,
        qualityPreset: CallQualityPreset = preferences.value.preferredCallQuality
    ) {
        val myName = userProfile.value?.displayName ?: "پەیوەندی تاقیکردنەوە"
        viewModelScope.launch {
            silentFlashController.refreshRingerState()
            chatRepository.startCall(currentUserId, myName, callType, qualityPreset)
                .onFailure { err ->
                    _statusMessage.value = err.message ?: "هەڵە لە دروستکردنی پەیوەندی تاقیکردنەوە"
                }
        }
    }

    fun switchCallMediaMode(callId: String, callType: CallType, qualityPreset: CallQualityPreset) {
        viewModelScope.launch {
            chatRepository.updateCallMediaMode(callId, callType, qualityPreset)
        }
    }

    fun acceptCall(callId: String) {
        activeRingingSignature = null
        callRingtonePlayer.stopRinging()
        silentFlashController.stopIncomingCallFlash()
        viewModelScope.launch {
            chatRepository.updateCallStatus(callId, CallStatus.ACCEPTED)
        }
    }

    fun declineCall(callId: String) {
        activeRingingSignature = null
        callRingtonePlayer.stopRinging()
        silentFlashController.stopIncomingCallFlash()
        viewModelScope.launch {
            chatRepository.updateCallStatus(callId, CallStatus.DECLINED)
        }
    }

    fun endCall(callId: String) {
        activeRingingSignature = null
        callRingtonePlayer.stopRinging()
        silentFlashController.stopIncomingCallFlash()
        viewModelScope.launch {
            chatRepository.updateCallStatus(callId, CallStatus.ENDED)
        }
    }

    fun setFlashOnSilent(enabled: Boolean) {
        viewModelScope.launch { preferencesRepository.setFlashOnSilent(enabled) }
    }

    fun setFlashOnVibrate(enabled: Boolean) {
        viewModelScope.launch { preferencesRepository.setFlashOnVibrate(enabled) }
    }

    fun setFlashPattern(pattern: FlashPattern) {
        viewModelScope.launch { preferencesRepository.setFlashPattern(pattern) }
    }

    fun setPreferredCallQuality(quality: CallQualityPreset) {
        viewModelScope.launch { preferencesRepository.setPreferredCallQuality(quality) }
    }

    fun setSelectedRingtone(preset: RingtonePreset) {
        viewModelScope.launch { preferencesRepository.setSelectedRingtone(preset) }
    }

    fun togglePreviewRingtone(preset: RingtonePreset) {
        if (callRingtonePlayer.isPlayingRingtone.value) {
            callRingtonePlayer.stopRinging()
        } else {
            callRingtonePlayer.previewRingtone(preset)
        }
    }

    fun setAudioPriorityLowData(enabled: Boolean) {
        viewModelScope.launch { preferencesRepository.setAudioPriorityLowData(enabled) }
    }

    fun setDarkThemeEnabled(enabled: Boolean) {
        viewModelScope.launch { preferencesRepository.setDarkThemeEnabled(enabled) }
    }

    fun toggleManualTorchTest() {
        silentFlashController.toggleManualTorchTest()
    }

    fun refreshRingerMode() {
        silentFlashController.refreshRingerState()
    }

    private fun unwrapFirestoreError(error: Throwable): FirebaseFirestoreException? =
        generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()

    override fun onCleared() {
        super.onCleared()
        callRingtonePlayer.stopRinging()
        networkQualityMonitor.release()
        silentFlashController.release()
    }

    private companion object {
        const val TAG = "MessengerVM"
        const val STOP_TIMEOUT_MILLIS = 5000L
    }
}
