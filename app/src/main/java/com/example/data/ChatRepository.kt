package com.example.data

import android.content.Context
import com.example.R
import com.example.auth.extractFacebookPhotoUrl
import com.example.media.MediaAttachmentMetadata
import com.example.model.ADMIN_EMAIL
import com.example.model.CallSession
import com.example.model.CallStatus
import com.example.model.CallType
import com.example.model.ChatMessage
import com.example.model.ChatThread
import com.example.model.ClientPlatform
import com.example.model.InviteRecord
import com.example.model.MessageType
import com.example.model.PhoneDirectoryRecord
import com.example.model.UserProfile
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class ChatRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")

    fun isCurrentUserAdmin(): Boolean {
        val user = auth.currentUser ?: return false
        return user.isEmailVerified && user.email.equals(ADMIN_EMAIL, ignoreCase = true)
    }

    private fun generateDeterministicInviteCode(uid: String): String {
        val clean = uid.replace(Regex("[^A-Za-z0-9]"), "").uppercase()
        val suffix = clean.take(6).padEnd(6, 'X')
        return "RC$suffix"
    }

    fun observeUserProfile(userId: String): Flow<UserProfile?> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Signed-in user mismatch" }
        val path = "users/$uid"
        emitAll(
            db.collection("users").document(uid)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.GET, path)
                    }
                    throw error
                }
        )
    }

    suspend fun ensureUserRegistered(): Result<UserProfile> {
        var currentPath = "users/unknown"
        return try {
            val user = auth.currentUser ?: error("User must be signed in with Google.")
            val uid = user.uid
            currentPath = "users/$uid"
            val displayName = (user.displayName?.takeIf { it.isNotBlank() }
                ?: user.email?.substringBefore("@")?.takeIf { it.isNotBlank() }
                ?: "بەکارهێنەری Good Tell").take(80)
            val email = (user.email?.takeIf { it.isNotBlank() } ?: "$uid@goodtell.app").take(120)
            val facebookPhoto = extractFacebookPhotoUrl(null, user)
            val photoUrl = (facebookPhoto ?: user.photoUrl?.toString())?.take(500)
            val inviteCode = generateDeterministicInviteCode(uid)

            val userRef = db.collection("users").document(uid)
            val existingUser = userRef.get().await()
            if (!existingUser.exists()) {
                val payload = mapOf(
                    "userId" to uid,
                    "displayName" to displayName,
                    "email" to email,
                    "photoUrl" to photoUrl,
                    "inviteCode" to inviteCode,
                    "platform" to ClientPlatform.ANDROID.name,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null } as Map<String, Any>
                userRef.set(payload).await()
            } else {
                val updatePayload = mapOf(
                    "displayName" to displayName,
                    "email" to email,
                    "photoUrl" to photoUrl,
                    "platform" to ClientPlatform.ANDROID.name,
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null } as Map<String, Any>
                userRef.update(updatePayload).await()
            }

            currentPath = "invites/$inviteCode"
            val inviteRef = db.collection("invites").document(inviteCode)
            val existingInvite = inviteRef.get().await()
            if (!existingInvite.exists()) {
                val invitePayload = mapOf(
                    "inviteCode" to inviteCode,
                    "ownerId" to uid,
                    "displayName" to displayName,
                    "photoUrl" to photoUrl,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null } as Map<String, Any>
                inviteRef.set(invitePayload).await()
            } else {
                val inviteUpdate = mapOf(
                    "displayName" to displayName,
                    "photoUrl" to photoUrl,
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null } as Map<String, Any>
                inviteRef.update(inviteUpdate).await()
            }

            // Ensure personal saved-media / self chat exists for instant 4K testing & personal cloud notes
            val selfChatId = "self_$uid"
            currentPath = "chats/$selfChatId"
            val selfChatRef = db.collection("chats").document(selfChatId)
            val existingSelfChat = selfChatRef.get().await()
            if (!existingSelfChat.exists()) {
                val selfChatPayload = mapOf(
                    "memberUids" to listOf(uid),
                    "createdBy" to uid,
                    "title" to "تێبینییەکانم و ڤیدیۆی 4K",
                    "peerName" to displayName,
                    "peerPhotoUrl" to photoUrl,
                    "lastMessageText" to "ئەم شوێنە بۆ پاشەکەوتکردن و تاقیکردنەوەی ڤیدیۆی 4K و فایلەکانە",
                    "lastMessageType" to MessageType.TEXT.name,
                    "selfChat" to true,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null } as Map<String, Any>
                selfChatRef.set(selfChatPayload).await()
            }

            val profile = userRef.get().await()
                .toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                ?: UserProfile(
                    id = uid,
                    userId = uid,
                    displayName = displayName,
                    email = email,
                    photoUrl = photoUrl,
                    inviteCode = inviteCode
                )
            Result.success(profile)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, currentPath)
            Result.failure(e)
        }
    }

    suspend fun syncProfilePhoto(explicitPhotoUrl: String? = null): Result<String?> {
        var currentPath = "users/unknown"
        return try {
            val user = auth.currentUser ?: error("User must be signed in.")
            val uid = user.uid
            val resolvedPhoto = (explicitPhotoUrl?.takeIf { it.isNotBlank() }
                ?: extractFacebookPhotoUrl(null, user)
                ?: user.photoUrl?.toString())?.take(500)
                ?: return Result.success(null)

            val inviteCode = generateDeterministicInviteCode(uid)
            currentPath = "users/$uid"
            val userRef = db.collection("users").document(uid)
            val userSnap = userRef.get().await()
            if (userSnap.exists()) {
                userRef.update(
                    mapOf(
                        "photoUrl" to resolvedPhoto,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }

            currentPath = "invites/$inviteCode"
            val inviteRef = db.collection("invites").document(inviteCode)
            if (inviteRef.get().await().exists()) {
                inviteRef.update(
                    mapOf(
                        "photoUrl" to resolvedPhoto,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }

            val registeredPhone = userSnap.getString("phoneNumber")
            val phoneKey = registeredPhone?.filter(Char::isDigit)
            if (!phoneKey.isNullOrBlank() && phoneKey.length in 6..18) {
                currentPath = "phone_directory/$phoneKey"
                val phoneRef = db.collection("phone_directory").document(phoneKey)
                if (phoneRef.get().await().exists()) {
                    phoneRef.update(
                        mapOf(
                            "photoUrl" to resolvedPhoto,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                }
            }

            val selfChatRef = db.collection("chats").document("self_$uid")
            if (selfChatRef.get().await().exists()) {
                selfChatRef.update(
                    mapOf(
                        "peerPhotoUrl" to resolvedPhoto,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }

            Result.success(resolvedPhoto)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, currentPath)
            Result.failure(e)
        }
    }

    fun observeChats(userId: String): Flow<List<ChatThread>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Signed-in user mismatch" }
        val path = "chats"
        emitAll(
            db.collection(path)
                .whereArrayContains("memberUids", uid)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(ChatThread::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.updatedAt ?: it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun startChatByInviteCode(rawCode: String): Result<String> {
        val code = rawCode.trim().uppercase()
        var currentPath = "invites/$code"
        return try {
            val uid = requireUserId()
            require(code.length in 4..16 && code.matches(Regex("^[a-zA-Z0-9_\\-]+$"))) {
                "کۆدی هاوڕێ دروست نییە (دەبێت پیت و ژمارە بێت)"
            }

            val inviteSnap = db.collection("invites").document(code).get().await()
            val invite = inviteSnap.toObject(InviteRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                ?: return Result.failure(IllegalStateException("هیچ بەکارهێنەرێک بەم کۆدە نەدۆزرایەوە"))

            val peerUid = invite.ownerId
            val isSelf = peerUid == uid
            val members = if (isSelf) listOf(uid) else listOf(uid, peerUid).sorted()
            val chatId = if (isSelf) "self_$uid" else "dm_${members[0]}_${members[1]}"

            currentPath = "chats/$chatId"
            val chatRef = db.collection("chats").document(chatId)
            val existing = chatRef.get().await()
            if (!existing.exists()) {
                val payload = mapOf(
                    "memberUids" to members,
                    "createdBy" to uid,
                    "title" to if (isSelf) "تێبینییەکانم و ڤیدیۆی 4K" else invite.displayName.take(100),
                    "peerName" to invite.displayName.take(100),
                    "peerPhotoUrl" to invite.photoUrl?.take(500),
                    "lastMessageText" to "گفتوگۆی نوێ دەستی پێکرد",
                    "lastMessageType" to MessageType.TEXT.name,
                    "selfChat" to isSelf,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null } as Map<String, Any>
                chatRef.set(payload).await()
            }
            Result.success(chatId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, currentPath)
            Result.failure(e)
        }
    }

    suspend fun registerPhoneNumber(
        e164Phone: String,
        phoneKey: String,
        verified: Boolean = true
    ): Result<Unit> {
        var currentPath = "users/unknown"
        return try {
            val user = auth.currentUser ?: error("User must be signed in with Google.")
            val uid = user.uid
            currentPath = "users/$uid"
            val userRef = db.collection("users").document(uid)
            val snap = userRef.get().await()
            val oldPhone = snap.getString("phoneNumber")
            val oldKey = oldPhone?.filter { it.isDigit() }
            val displayName = (snap.getString("displayName")
                ?: user.displayName
                ?: "بەکارهێنەری ڕۆنا").take(80)
            val inviteCode = snap.getString("inviteCode")
                ?: generateDeterministicInviteCode(uid)
            val photoUrl = snap.getString("photoUrl") ?: user.photoUrl?.toString()?.take(500)

            userRef.update(
                mapOf(
                    "phoneNumber" to e164Phone,
                    "phoneVerified" to verified,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()

            if (!oldKey.isNullOrBlank() && oldKey != phoneKey) {
                runCatching {
                    db.collection("phone_directory").document(oldKey).delete().await()
                }
            }

            currentPath = "phone_directory/$phoneKey"
            val dirRef = db.collection("phone_directory").document(phoneKey)
            val dirSnap = dirRef.get().await()
            if (!dirSnap.exists()) {
                val payload = mapOf(
                    "phoneKey" to phoneKey,
                    "phoneNumber" to e164Phone,
                    "ownerId" to uid,
                    "displayName" to displayName,
                    "inviteCode" to inviteCode,
                    "photoUrl" to photoUrl,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null } as Map<String, Any>
                dirRef.set(payload).await()
            } else {
                val update = mapOf(
                    "phoneNumber" to e164Phone,
                    "displayName" to displayName,
                    "inviteCode" to inviteCode,
                    "photoUrl" to photoUrl,
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null } as Map<String, Any>
                dirRef.update(update).await()
            }

            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, currentPath)
            Result.failure(e)
        }
    }

    suspend fun lookupUserByPhoneNumber(phoneKey: String): Result<PhoneDirectoryRecord?> {
        val currentPath = "phone_directory/$phoneKey"
        return try {
            requireUserId()
            if (phoneKey.length !in 6..18 || !phoneKey.all { it.isDigit() }) {
                return Result.success(null)
            }
            val snap = db.collection("phone_directory").document(phoneKey).get().await()
            val entry = snap.toObject(
                PhoneDirectoryRecord::class.java,
                DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
            )
            Result.success(entry)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, currentPath)
            Result.failure(e)
        }
    }

    suspend fun startChatByPhoneNumber(e164Phone: String, phoneKey: String): Result<String> {
        var currentPath = "phone_directory/$phoneKey"
        return try {
            val uid = requireUserId()
            require(phoneKey.length in 6..18 && phoneKey.all { it.isDigit() }) {
                "ژمارە تەلەفون دروست نییە"
            }

            val dirSnap = db.collection("phone_directory").document(phoneKey).get().await()
            val entry = dirSnap.toObject(
                PhoneDirectoryRecord::class.java,
                DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
            ) ?: return Result.failure(PhoneNotRegisteredException(e164Phone))

            val peerUid = entry.ownerId
            val isSelf = peerUid == uid
            val members = if (isSelf) listOf(uid) else listOf(uid, peerUid).sorted()
            val chatId = if (isSelf) "self_$uid" else "dm_${members[0]}_${members[1]}"

            currentPath = "chats/$chatId"
            val chatRef = db.collection("chats").document(chatId)
            val existing = chatRef.get().await()
            if (!existing.exists()) {
                val payload = mapOf(
                    "memberUids" to members,
                    "createdBy" to uid,
                    "title" to if (isSelf) "تێبینییەکانم و ڤیدیۆی 4K" else entry.displayName.take(100),
                    "peerName" to entry.displayName.take(100),
                    "peerPhotoUrl" to entry.photoUrl?.take(500),
                    "lastMessageText" to "گفتوگۆ لە ڕێگەی ژمارە تەلەفونەوە دەستی پێکرد",
                    "lastMessageType" to MessageType.TEXT.name,
                    "selfChat" to isSelf,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null } as Map<String, Any>
                chatRef.set(payload).await()
            }
            Result.success(chatId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (e !is PhoneNotRegisteredException) {
                handleFirestoreError(e, OperationType.WRITE, currentPath)
            }
            Result.failure(e)
        }
    }

    fun observeMessages(chatId: String, userId: String): Flow<List<ChatMessage>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Signed-in user mismatch" }
        require(chatId.isNotBlank()) { "Chat ID required" }
        val path = "chats/$chatId/messages"
        emitAll(
            db.collection("chats").document(chatId).collection("messages")
                .whereArrayContains("memberUids", uid)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(ChatMessage::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedBy { it.createdAt ?: Timestamp(Long.MAX_VALUE / 1000, 0) }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun sendTextMessage(
        chat: ChatThread,
        senderName: String,
        text: String
    ): Result<Unit> {
        val trimmed = text.trim()
        val path = "chats/${chat.id}/messages"
        return try {
            val uid = requireUserId()
            require(trimmed.isNotEmpty() && trimmed.length <= 2000) {
                "نامەکە نابێت بەتاڵ بێت"
            }
            val msgRef = db.collection("chats").document(chat.id).collection("messages").document()
            val payload = mapOf(
                "chatId" to chat.id,
                "senderId" to uid,
                "senderName" to senderName.ifBlank { "من" }.take(80),
                "memberUids" to chat.memberUids,
                "messageType" to MessageType.TEXT.name,
                "text" to trimmed,
                "losslessOriginal" to true,
                "createdAt" to FieldValue.serverTimestamp()
            )
            msgRef.set(payload).await()

            db.collection("chats").document(chat.id).update(
                mapOf(
                    "lastMessageText" to trimmed.take(500),
                    "lastMessageType" to MessageType.TEXT.name,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun sendAttachmentMessage(
        chat: ChatThread,
        senderName: String,
        caption: String,
        attachment: MediaAttachmentMetadata
    ): Result<Unit> {
        val path = "chats/${chat.id}/messages"
        return try {
            val uid = requireUserId()
            val msgRef = db.collection("chats").document(chat.id).collection("messages").document()
            val cleanCaption = caption.trim().ifBlank { attachment.fileName }.take(2000)
            val payload = mapOf(
                "chatId" to chat.id,
                "senderId" to uid,
                "senderName" to senderName.ifBlank { "من" }.take(80),
                "memberUids" to chat.memberUids,
                "messageType" to attachment.messageType.name,
                "text" to cleanCaption,
                "attachmentName" to attachment.fileName.take(200),
                "attachmentMimeType" to attachment.mimeType.take(120),
                "attachmentSizeBytes" to attachment.sizeBytes,
                "attachmentWidth" to attachment.width,
                "attachmentHeight" to attachment.height,
                "attachmentDurationMs" to attachment.durationMs,
                "attachmentLocalPath" to attachment.localFilePath.take(500),
                "losslessOriginal" to true,
                "createdAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null } as Map<String, Any>

            msgRef.set(payload).await()

            val summaryPrefix = when (attachment.messageType) {
                MessageType.VIDEO_4K -> if (attachment.is4k) "🎥 ڤیدیۆی 4K • " else "🎥 ڤیدیۆ • "
                MessageType.IMAGE -> "🖼 وێنەی ڕەسەن • "
                MessageType.FILE -> "📎 فایل • "
                else -> ""
            }
            db.collection("chats").document(chat.id).update(
                mapOf(
                    "lastMessageText" to "$summaryPrefix${attachment.fileName}".take(500),
                    "lastMessageType" to attachment.messageType.name,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    fun observeCalls(userId: String): Flow<List<CallSession>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Signed-in user mismatch" }
        val path = "calls"
        emitAll(
            db.collection(path)
                .whereArrayContains("participantUids", uid)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(CallSession::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.updatedAt ?: it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun startCall(
        calleeId: String,
        calleeName: String,
        callType: CallType,
        qualityPreset: com.example.model.CallQualityPreset = com.example.model.CallQualityPreset.UHD_4K
    ): Result<String> {
        val path = "calls"
        return try {
            val user = auth.currentUser ?: error("User must be signed in.")
            val uid = user.uid
            val callerName = (user.displayName?.takeIf { it.isNotBlank() } ?: "من").take(80)
            val callerPhoto = user.photoUrl?.toString()?.take(500)
            val participants = if (calleeId == uid) listOf(uid) else listOf(uid, calleeId).distinct()

            val callRef = db.collection(path).document()
            val payload = mapOf(
                "callerId" to uid,
                "callerName" to callerName,
                "callerPhotoUrl" to callerPhoto,
                "calleeId" to calleeId,
                "calleeName" to calleeName.ifBlank { "هاوڕێ" }.take(80),
                "participantUids" to participants,
                "callType" to callType.name,
                "qualityPreset" to qualityPreset.name,
                "status" to CallStatus.RINGING.name,
                "flashTriggered" to false,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null } as Map<String, Any>

            callRef.set(payload).await()
            Result.success(callRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateCallMediaMode(
        callId: String,
        callType: CallType,
        qualityPreset: com.example.model.CallQualityPreset
    ): Result<Unit> {
        val path = "calls/$callId"
        return try {
            requireUserId()
            require(callId.isNotBlank()) { "Call ID required" }
            db.collection("calls").document(callId).update(
                mapOf(
                    "callType" to callType.name,
                    "qualityPreset" to qualityPreset.name,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateCallStatus(
        callId: String,
        newStatus: CallStatus,
        flashTriggered: Boolean? = null
    ): Result<Unit> {
        val path = "calls/$callId"
        return try {
            requireUserId()
            require(callId.isNotBlank()) { "Call ID required" }
            val updateMap = mutableMapOf<String, Any>(
                "status" to newStatus.name,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (flashTriggered != null) {
                updateMap["flashTriggered"] = flashTriggered
            }
            db.collection("calls").document(callId).update(updateMap).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun markCallFlashTriggered(callId: String): Result<Unit> {
        val path = "calls/$callId"
        return try {
            requireUserId()
            db.collection("calls").document(callId).update(
                mapOf(
                    "flashTriggered" to true,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    // --- Admin Streams (strictly gated for verified admin rahand.plus1@gmail.com) ---
    fun observeAllUsersForAdmin(): Flow<List<UserProfile>> = flow {
        val uid = requireUserId()
        check(isCurrentUserAdmin()) { "Admin access restricted to verified owner email." }
        val path = "users"
        emitAll(
            db.collection(path)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeAllChatsForAdmin(): Flow<List<ChatThread>> = flow {
        val uid = requireUserId()
        check(isCurrentUserAdmin()) { "Admin access restricted to verified owner email." }
        val path = "chats"
        emitAll(
            db.collection(path)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(ChatThread::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.updatedAt ?: it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeChatMessagesForAdmin(chatId: String): Flow<List<ChatMessage>> = flow {
        val uid = requireUserId()
        check(isCurrentUserAdmin()) { "Admin access restricted to verified owner email." }
        require(chatId.isNotBlank()) { "Chat ID required" }
        val path = "chats/$chatId/messages"
        emitAll(
            db.collection("chats").document(chatId).collection("messages")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(ChatMessage::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedBy { it.createdAt ?: Timestamp(Long.MAX_VALUE / 1000, 0) }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }
}

class PhoneNotRegisteredException(val e164Phone: String) :
    IllegalStateException("ئەم ژمارەیە هێشتا لە Good Tell تۆمار نەکراوە: $e164Phone")

