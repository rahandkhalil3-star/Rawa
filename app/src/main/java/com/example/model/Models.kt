package com.example.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

enum class MessageType {
    TEXT, VIDEO_4K, IMAGE, FILE, CALL;

    companion object {
        fun fromRaw(raw: String?): MessageType =
            entries.firstOrNull { it.name == raw } ?: TEXT
    }
}

enum class CallType {
    AUDIO, VIDEO;

    companion object {
        fun fromRaw(raw: String?): CallType =
            entries.firstOrNull { it.name == raw } ?: AUDIO
    }
}

enum class CallStatus {
    RINGING, ACCEPTED, DECLINED, ENDED, MISSED;

    companion object {
        fun fromRaw(raw: String?): CallStatus =
            entries.firstOrNull { it.name == raw } ?: ENDED
    }
}

enum class FlashPattern(val labelKu: String, val onMs: Long, val offMs: Long) {
    PULSE("لێدانی هێواش", 350L, 350L),
    RAPID("لێدانی خێرا", 140L, 140L),
    SOS("ئاگادارکەرەوەی SOS", 180L, 120L);

    companion object {
        fun fromRaw(raw: String?): FlashPattern =
            entries.firstOrNull { it.name == raw } ?: PULSE
    }
}

enum class DeviceRingerState(val labelKu: String) {
    SILENT("سامت (بێدەنگ)"),
    VIBRATE("لەرینەوە (هەزە)"),
    NORMAL("ئاسایی (زەنگ)")
}

data class AppPreferences(
    val flashOnSilent: Boolean = true,
    val flashOnVibrate: Boolean = true,
    val flashPattern: FlashPattern = FlashPattern.PULSE,
    val darkThemeEnabled: Boolean = false
)

const val ADMIN_EMAIL = "rahand.plus1@gmail.com"

enum class ClientPlatform(val labelKu: String) {
    ANDROID("ئەندرۆید"),
    IOS("ئایفۆن (iOS)");

    companion object {
        fun fromRaw(raw: String?): ClientPlatform =
            entries.firstOrNull { it.name == raw } ?: ANDROID
    }
}

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "",
    val email: String = "",
    val photoUrl: String? = null,
    val inviteCode: String = "",
    val platform: String = ClientPlatform.ANDROID.name,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun resolvedPlatform(): ClientPlatform = ClientPlatform.fromRaw(platform)
}

@Keep
@IgnoreExtraProperties
data class InviteRecord(
    @DocumentId val id: String = "",
    val inviteCode: String = "",
    val ownerId: String = "",
    val displayName: String = "",
    val photoUrl: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ChatThread(
    @DocumentId val id: String = "",
    val memberUids: List<String> = emptyList(),
    val createdBy: String = "",
    val title: String = "",
    val peerName: String? = null,
    val peerPhotoUrl: String? = null,
    val lastMessageText: String = "",
    val lastMessageType: String = MessageType.TEXT.name,
    val selfChat: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun resolvedType(): MessageType = MessageType.fromRaw(lastMessageType)
}

@Keep
@IgnoreExtraProperties
data class ChatMessage(
    @DocumentId val id: String = "",
    val chatId: String = "",
    val senderId: String = "",
    val senderName: String = "",
    val memberUids: List<String> = emptyList(),
    val messageType: String = MessageType.TEXT.name,
    val text: String = "",
    val attachmentName: String? = null,
    val attachmentMimeType: String? = null,
    val attachmentSizeBytes: Long? = null,
    val attachmentWidth: Long? = null,
    val attachmentHeight: Long? = null,
    val attachmentDurationMs: Long? = null,
    val attachmentLocalPath: String? = null,
    val losslessOriginal: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null
) {
    fun resolvedType(): MessageType = MessageType.fromRaw(messageType)

    fun isUltraHd4K(): Boolean {
        val w = attachmentWidth ?: 0L
        val h = attachmentHeight ?: 0L
        return maxOf(w, h) >= 3840L || minOf(w, h) >= 2160L
    }
}

@Keep
@IgnoreExtraProperties
data class CallSession(
    @DocumentId val id: String = "",
    val callerId: String = "",
    val callerName: String = "",
    val callerPhotoUrl: String? = null,
    val calleeId: String = "",
    val calleeName: String = "",
    val participantUids: List<String> = emptyList(),
    val callType: String = CallType.AUDIO.name,
    val status: String = CallStatus.RINGING.name,
    val flashTriggered: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun resolvedCallType(): CallType = CallType.fromRaw(callType)
    fun resolvedStatus(): CallStatus = CallStatus.fromRaw(status)
}
