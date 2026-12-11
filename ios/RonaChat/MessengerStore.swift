import Foundation
import SwiftUI
import UIKit
import FirebaseCore
import FirebaseAuth
import FirebaseFirestore
import GoogleSignIn

@MainActor
final class MessengerStore: ObservableObject {
    @Published var isFirebaseConfigured: Bool
    @Published var currentUser: FirebaseAuth.User?
    @Published var userProfile: UserProfile?
    @Published var isAdmin: Bool = false
    @Published var chats: [ChatThread] = []
    @Published var messages: [ChatMessage] = []
    @Published var calls: [CallSession] = []
    @Published var activeCall: CallSession?

    // Admin read-only streams (populated only when isAdmin == true)
    @Published var adminUsers: [UserProfile] = []
    @Published var adminChats: [ChatThread] = []
    @Published var adminMessages: [ChatMessage] = []

    // Flash & UI Preferences
    @AppStorage("flashOnSilent") var flashOnSilent: Bool = true
    @AppStorage("flashPattern") var flashPatternRaw: String = FlashPattern.PULSE.rawValue
    @AppStorage("preferredCallQuality") var preferredCallQualityRaw: String = CallQualityPreset.UHD_4K.rawValue
    @AppStorage("selectedRingtone") var selectedRingtoneRaw: String = RingtonePreset.RONA_MELODY.rawValue
    @AppStorage("audioPriorityLowData") var audioPriorityLowData: Bool = true
    @Published var errorMessage: String?
    @Published var statusBanner: String?
    @Published var isBusy: Bool = false

    let torchController = SilentTorchController()
    let ringtonePlayer = CallRingtonePlayer()
    let networkMonitor = NetworkQualityMonitor()

    private var authHandle: AuthStateDidChangeListenerHandle?
    private var profileListener: ListenerRegistration?
    private var chatsListener: ListenerRegistration?
    private var messagesListener: ListenerRegistration?
    private var callsListener: ListenerRegistration?
    private var adminUsersListener: ListenerRegistration?
    private var adminChatsListener: ListenerRegistration?
    private var adminMessagesListener: ListenerRegistration?

    private var lastTriggeredCallId: String?

    var flashPattern: FlashPattern {
        get { FlashPattern(rawValue: flashPatternRaw) ?? .PULSE }
        set { flashPatternRaw = newValue.rawValue }
    }

    var preferredCallQuality: CallQualityPreset {
        get { CallQualityPreset(rawValue: preferredCallQualityRaw) ?? .UHD_4K }
        set { preferredCallQualityRaw = newValue.rawValue }
    }

    var selectedRingtone: RingtonePreset {
        get { RingtonePreset(rawValue: selectedRingtoneRaw) ?? .RONA_MELODY }
        set { selectedRingtoneRaw = newValue.rawValue }
    }

    private var db: Firestore? {
        guard isFirebaseConfigured else { return nil }
        return Firestore.firestore(database: RonaConfig.databaseId)
    }

    init() {
        let configured = FirebaseApp.app() != nil
        self.isFirebaseConfigured = configured
        if configured {
            attachAuthListener()
        }
    }

    private func attachAuthListener() {
        authHandle = Auth.auth().addStateDidChangeListener { [weak self] _, user in
            Task { @MainActor [weak self] in
                guard let self else { return }
                self.currentUser = user
                let verifiedAdmin = (user?.isEmailVerified == true) &&
                    (user?.email?.caseInsensitiveCompare(RonaConfig.adminEmail) == .orderedSame)
                self.isAdmin = verifiedAdmin

                self.clearDataListeners()
                if let user {
                    await self.ensureUserRegistered(user: user)
                    self.startUserListeners(uid: user.uid, isAdmin: verifiedAdmin)
                } else {
                    self.userProfile = nil
                    self.chats = []
                    self.messages = []
                    self.calls = []
                    self.activeCall = nil
                    self.adminUsers = []
                    self.adminChats = []
                    self.adminMessages = []
                    self.torchController.stopFlashing()
                    self.ringtonePlayer.stopRinging()
                }
            }
        }
    }

    private func clearDataListeners() {
        profileListener?.remove(); profileListener = nil
        chatsListener?.remove(); chatsListener = nil
        messagesListener?.remove(); messagesListener = nil
        callsListener?.remove(); callsListener = nil
        adminUsersListener?.remove(); adminUsersListener = nil
        adminChatsListener?.remove(); adminChatsListener = nil
        adminMessagesListener?.remove(); adminMessagesListener = nil
    }

    private var rootViewController: UIViewController? {
        UIApplication.shared.connectedScenes
            .compactMap { $0 as? UIWindowScene }
            .flatMap { $0.windows }
            .first { $0.isKeyWindow }?
            .rootViewController
    }

    private let appleSignInCoordinator = AppleSignInCoordinator()

    var linkedProviderIds: Set<String> {
        Set(currentUser?.providerData.map(\.providerID) ?? [])
    }

    private func upgradeFacebookPhotoURL(_ raw: String?) -> String? {
        guard let trimmed = raw?.trimmingCharacters(in: .whitespacesAndNewlines), !trimmed.isEmpty else {
            return nil
        }
        if trimmed.contains("graph.facebook.com"),
           !trimmed.contains("type="),
           !trimmed.contains("height=") {
            let sep = trimmed.contains("?") ? "&" : "?"
            return "\(trimmed)\(sep)type=large"
        }
        return trimmed
    }

    private func extractFacebookPhotoURL(result: AuthDataResult?, user: FirebaseAuth.User?) -> String? {
        if let profile = result?.additionalUserInfo?.profile,
           let picture = profile["picture"] as? [String: Any],
           let data = picture["data"] as? [String: Any],
           let url = data["url"] as? String,
           !url.isEmpty {
            return upgradeFacebookPhotoURL(url)
        }
        if let fbProvider = user?.providerData.first(where: { $0.providerID == "facebook.com" }),
           let url = fbProvider.photoURL?.absoluteString,
           !url.isEmpty {
            return upgradeFacebookPhotoURL(url)
        }
        if let photo = user?.photoURL?.absoluteString,
           photo.localizedCaseInsensitiveContains("facebook") {
            return upgradeFacebookPhotoURL(photo)
        }
        return nil
    }

    private func getOAuthCredential(providerID: String, scopes: [String]) async throws -> AuthCredential {
        let provider = OAuthProvider(providerID: providerID)
        provider.scopes = scopes
        return try await withCheckedThrowingContinuation { continuation in
            provider.getCredentialWith(nil) { credential, error in
                if let error {
                    continuation.resume(throwing: error)
                } else if let credential {
                    continuation.resume(returning: credential)
                } else {
                    continuation.resume(throwing: NSError(
                        domain: "GoodTellAuth",
                        code: -1,
                        userInfo: [NSLocalizedDescriptionKey: "نەتوانرا باوەڕپێکراوی چوونەژوورەوە وەربگیرێت"]
                    ))
                }
            }
        }
    }

    private func obtainAppleCredential() async throws -> AuthCredential {
        do {
            let payload = try await appleSignInCoordinator.startSignIn()
            return OAuthProvider.appleCredential(
                withIDToken: payload.idToken,
                rawNonce: payload.rawNonce,
                fullName: payload.fullName
            )
        } catch AppleSignInError.canceled {
            throw AppleSignInError.canceled
        } catch {
            // Fallback to Firebase Apple web OAuth when running an unsigned IPA or without native entitlement
            return try await getOAuthCredential(providerID: "apple.com", scopes: ["email", "name"])
        }
    }

    func signInWithGoogle() async {
        guard isFirebaseConfigured else {
            errorMessage = "فایلی GoogleService-Info.plist بۆ iOS هێشتا زیاد نەکراوە."
            return
        }
        guard let rootVC = rootViewController else {
            errorMessage = "نەتوانرا پەنجەرەی چوونەژوورەوە بکرێتەوە."
            return
        }
        guard let clientID = FirebaseApp.app()?.options.clientID, !clientID.isEmpty else {
            errorMessage = "Client ID لە GoogleService-Info.plist نەدۆزرایەوە."
            return
        }

        isBusy = true
        defer { isBusy = false }

        do {
            GIDSignIn.sharedInstance.configuration = GIDConfiguration(clientID: clientID)
            let result = try await GIDSignIn.sharedInstance.signIn(withPresenting: rootVC)
            guard let idToken = result.user.idToken?.tokenString else {
                errorMessage = "تۆکنی Google بەدەست نەهات."
                return
            }
            let accessToken = result.user.accessToken.tokenString
            let credential = GoogleAuthProvider.credential(withIDToken: idToken, accessToken: accessToken)
            _ = try await Auth.auth().signIn(with: credential)
            errorMessage = nil
        } catch {
            errorMessage = error.localizedDescription
        }
    }

    func signInWithFacebook() async {
        guard isFirebaseConfigured else {
            errorMessage = "فایلی GoogleService-Info.plist بۆ iOS هێشتا زیاد نەکراوە."
            return
        }
        isBusy = true
        defer { isBusy = false }

        do {
            let credential = try await getOAuthCredential(
                providerID: "facebook.com",
                scopes: ["public_profile", "email"]
            )
            let result = try await Auth.auth().signIn(with: credential)
            if let fbPhoto = extractFacebookPhotoURL(result: result, user: result.user) {
                await applyProfilePhoto(fbPhoto, to: result.user)
            }
            errorMessage = nil
        } catch {
            if !error.localizedDescription.localizedCaseInsensitiveContains("cancel") {
                errorMessage = error.localizedDescription
            }
        }
    }

    func signInWithApple() async {
        guard isFirebaseConfigured else {
            errorMessage = "فایلی GoogleService-Info.plist بۆ iOS هێشتا زیاد نەکراوە."
            return
        }
        isBusy = true
        defer { isBusy = false }

        do {
            let credential = try await obtainAppleCredential()
            _ = try await Auth.auth().signIn(with: credential)
            errorMessage = nil
        } catch AppleSignInError.canceled {
            // User canceled cleanly
        } catch {
            if !error.localizedDescription.localizedCaseInsensitiveContains("cancel") {
                errorMessage = error.localizedDescription
            }
        }
    }

    func linkFacebookAccount() async {
        guard let user = Auth.auth().currentUser else { return }
        isBusy = true
        defer { isBusy = false }

        do {
            if linkedProviderIds.contains("facebook.com"),
               let existingPhoto = extractFacebookPhotoURL(result: nil, user: user) {
                await applyProfilePhoto(existingPhoto, to: user)
                statusBanner = "ڕەسمی فەیسبووک خرایە سەر پڕۆفایلەکەت ✓"
                return
            }

            let credential = try await getOAuthCredential(
                providerID: "facebook.com",
                scopes: ["public_profile", "email"]
            )
            let result = try await user.link(with: credential)
            self.currentUser = result.user
            if let fbPhoto = extractFacebookPhotoURL(result: result, user: result.user) {
                await applyProfilePhoto(fbPhoto, to: result.user)
                statusBanner = "فەیسبووک بەسترایەوە و ڕەسمی پڕۆفایلەکەت دانرا ✓"
            } else {
                statusBanner = "هەژماری فەیسبووک بەسترایەوە ✓"
            }
        } catch {
            if !error.localizedDescription.localizedCaseInsensitiveContains("cancel") {
                errorMessage = error.localizedDescription
            }
        }
    }

    func linkAppleAccount() async {
        guard let user = Auth.auth().currentUser else { return }
        if linkedProviderIds.contains("apple.com") {
            statusBanner = "ئەپڵ ئایدی پێشتر بەستراوەتەوە ✓"
            return
        }
        isBusy = true
        defer { isBusy = false }

        do {
            let credential = try await obtainAppleCredential()
            let result = try await user.link(with: credential)
            self.currentUser = result.user
            statusBanner = "ئەپڵ ئایدی بە سەرکەوتوویی بەسترایەوە ✓"
        } catch AppleSignInError.canceled {
            // User canceled cleanly
        } catch {
            if !error.localizedDescription.localizedCaseInsensitiveContains("cancel") {
                errorMessage = error.localizedDescription
            }
        }
    }

    private func applyProfilePhoto(_ photoUrl: String, to user: FirebaseAuth.User) async {
        let trimmed = String(photoUrl.prefix(500))
        if let url = URL(string: trimmed), user.photoURL?.absoluteString != trimmed {
            let changeReq = user.createProfileChangeRequest()
            changeReq.photoURL = url
            try? await changeReq.commitChanges()
        }
        guard let db else { return }
        let uid = user.uid
        let inviteCode = deterministicInviteCode(uid: uid)
        let userRef = db.collection("users").document(uid)
        if let snap = try? await userRef.getDocument(), snap.exists {
            try? await userRef.updateData([
                "photoUrl": trimmed,
                "updatedAt": FieldValue.serverTimestamp()
            ])
            if let phone = snap.data()?["phoneNumber"] as? String {
                let phoneKey = phone.filter(\.isNumber)
                if phoneKey.count >= 6 && phoneKey.count <= 18 {
                    let phoneRef = db.collection("phone_directory").document(phoneKey)
                    if let phoneSnap = try? await phoneRef.getDocument(), phoneSnap.exists {
                        try? await phoneRef.updateData([
                            "photoUrl": trimmed,
                            "updatedAt": FieldValue.serverTimestamp()
                        ])
                    }
                }
            }
        }
        let inviteRef = db.collection("invites").document(inviteCode)
        if let invSnap = try? await inviteRef.getDocument(), invSnap.exists {
            try? await inviteRef.updateData([
                "photoUrl": trimmed,
                "updatedAt": FieldValue.serverTimestamp()
            ])
        }
        let selfChatRef = db.collection("chats").document("self_\(uid)")
        if let selfSnap = try? await selfChatRef.getDocument(), selfSnap.exists {
            try? await selfChatRef.updateData([
                "peerPhotoUrl": trimmed,
                "updatedAt": FieldValue.serverTimestamp()
            ])
        }
    }

    func signOut() {
        do {
            GIDSignIn.sharedInstance.signOut()
            try Auth.auth().signOut()
        } catch {
            errorMessage = error.localizedDescription
        }
    }

    private func deterministicInviteCode(uid: String) -> String {
        let allowed = uid.uppercased().filter { $0.isLetter || $0.isNumber }
        let suffix = String(allowed.prefix(6)).padding(toLength: 6, withPad: "X", startingAt: 0)
        return "RC\(suffix)"
    }

    private func ensureUserRegistered(user: FirebaseAuth.User) async {
        guard let db else { return }
        let uid = user.uid
        let email = String((user.email?.isEmpty == false ? user.email! : "\(uid)@goodtell.app").prefix(120))
        let displayName = String((user.displayName?.isEmpty == false ? user.displayName! : email.components(separatedBy: "@").first ?? "بەکارهێنەری Good Tell").prefix(80))
        let fbPhoto = extractFacebookPhotoURL(result: nil, user: user)
        let photoUrl = (fbPhoto ?? user.photoURL?.absoluteString).map { String($0.prefix(500)) }
        let inviteCode = deterministicInviteCode(uid: uid)

        let userRef = db.collection("users").document(uid)
        do {
            let snap = try await userRef.getDocument()
            if !snap.exists {
                var payload: [String: Any] = [
                    "userId": uid,
                    "displayName": displayName,
                    "email": email,
                    "inviteCode": inviteCode,
                    "platform": ClientPlatform.IOS.rawValue,
                    "createdAt": FieldValue.serverTimestamp(),
                    "updatedAt": FieldValue.serverTimestamp()
                ]
                if let photoUrl { payload["photoUrl"] = photoUrl }
                try await userRef.setData(payload)
            } else {
                var update: [String: Any] = [
                    "displayName": displayName,
                    "email": email,
                    "platform": ClientPlatform.IOS.rawValue,
                    "updatedAt": FieldValue.serverTimestamp()
                ]
                if let photoUrl { update["photoUrl"] = photoUrl }
                try await userRef.updateData(update)
            }

            let inviteRef = db.collection("invites").document(inviteCode)
            let inviteSnap = try await inviteRef.getDocument()
            if !inviteSnap.exists {
                var invitePayload: [String: Any] = [
                    "inviteCode": inviteCode,
                    "ownerId": uid,
                    "displayName": displayName,
                    "createdAt": FieldValue.serverTimestamp(),
                    "updatedAt": FieldValue.serverTimestamp()
                ]
                if let photoUrl { invitePayload["photoUrl"] = photoUrl }
                try await inviteRef.setData(invitePayload)
            } else if let photoUrl {
                try? await inviteRef.updateData([
                    "displayName": displayName,
                    "photoUrl": photoUrl,
                    "updatedAt": FieldValue.serverTimestamp()
                ])
            }

            let selfChatId = "self_\(uid)"
            let selfChatRef = db.collection("chats").document(selfChatId)
            let selfSnap = try await selfChatRef.getDocument()
            if !selfSnap.exists {
                var selfPayload: [String: Any] = [
                    "memberUids": [uid],
                    "createdBy": uid,
                    "title": "تێبینییەکانم و ڤیدیۆی 4K",
                    "peerName": displayName,
                    "lastMessageText": "ئەم شوێنە بۆ پاشەکەوتکردن و تاقیکردنەوەی ڤیدیۆی 4K و فایلەکانە",
                    "lastMessageType": MessageType.TEXT.rawValue,
                    "selfChat": true,
                    "createdAt": FieldValue.serverTimestamp(),
                    "updatedAt": FieldValue.serverTimestamp()
                ]
                if let photoUrl { selfPayload["peerPhotoUrl"] = photoUrl }
                try await selfChatRef.setData(selfPayload)
            }
        } catch {
            errorMessage = error.localizedDescription
        }
    }

    private func startUserListeners(uid: String, isAdmin: Bool) {
        guard let db else { return }

        profileListener = db.collection("users").document(uid)
            .addSnapshotListener { [weak self] snap, _ in
                guard let snap else { return }
                Task { @MainActor in
                    self?.userProfile = UserProfile(document: snap)
                }
            }

        chatsListener = db.collection("chats")
            .whereField("memberUids", arrayContains: uid)
            .addSnapshotListener { [weak self] snap, _ in
                guard let docs = snap?.documents else { return }
                let items = docs.compactMap { ChatThread(document: $0) }
                    .sorted { $0.updatedAt > $1.updatedAt }
                Task { @MainActor in
                    self?.chats = items
                }
            }

        callsListener = db.collection("calls")
            .whereField("participantUids", arrayContains: uid)
            .addSnapshotListener { [weak self] snap, _ in
                guard let docs = snap?.documents else { return }
                let items = docs.compactMap { CallSession(document: $0) }
                    .sorted { $0.updatedAt > $1.updatedAt }
                Task { @MainActor in
                    self?.handleCallsUpdate(items, myUid: uid)
                }
            }

        if isAdmin {
            adminUsersListener = db.collection("users")
                .addSnapshotListener { [weak self] snap, _ in
                    guard let docs = snap?.documents else { return }
                    let users = docs.compactMap { UserProfile(document: $0) }
                        .sorted { $0.createdAt > $1.createdAt }
                    Task { @MainActor in
                        self?.adminUsers = users
                    }
                }

            adminChatsListener = db.collection("chats")
                .addSnapshotListener { [weak self] snap, _ in
                    guard let docs = snap?.documents else { return }
                    let threads = docs.compactMap { ChatThread(document: $0) }
                        .sorted { $0.updatedAt > $1.updatedAt }
                    Task { @MainActor in
                        self?.adminChats = threads
                    }
                }
        }
    }

    private func handleCallsUpdate(_ items: [CallSession], myUid: String) {
        self.calls = items
        let liveCall = items.first {
            ($0.status == .RINGING || $0.status == .ACCEPTED) &&
            ($0.calleeId == myUid || $0.callerId == myUid)
        }
        self.activeCall = liveCall

        if let ringing = liveCall, ringing.status == .RINGING {
            if lastTriggeredCallId != ringing.id {
                lastTriggeredCallId = ringing.id
                if ringing.calleeId == myUid {
                    ringtonePlayer.startRinging(preset: selectedRingtone)
                }
                if flashOnSilent {
                    torchController.startFlashing(pattern: flashPattern)
                    Task {
                        await markCallFlashTriggered(callId: ringing.id)
                    }
                }
            }
        } else {
            lastTriggeredCallId = nil
            torchController.stopFlashing()
            ringtonePlayer.stopRinging()
        }
    }

    func observeMessages(chatId: String) {
        messagesListener?.remove()
        messagesListener = nil
        guard let db, let uid = currentUser?.uid else { return }

        messagesListener = db.collection("chats").document(chatId).collection("messages")
            .whereField("memberUids", arrayContains: uid)
            .addSnapshotListener { [weak self] snap, _ in
                guard let docs = snap?.documents else { return }
                let list = docs.compactMap { ChatMessage(document: $0) }
                    .sorted { $0.createdAt < $1.createdAt }
                Task { @MainActor in
                    self?.messages = list
                }
            }
    }

    func observeAdminChatMessages(chatId: String) {
        adminMessagesListener?.remove()
        adminMessagesListener = nil
        guard isAdmin, let db else { return }

        adminMessagesListener = db.collection("chats").document(chatId).collection("messages")
            .addSnapshotListener { [weak self] snap, _ in
                guard let docs = snap?.documents else { return }
                let list = docs.compactMap { ChatMessage(document: $0) }
                    .sorted { $0.createdAt < $1.createdAt }
                Task { @MainActor in
                    self?.adminMessages = list
                }
            }
    }

    func startChatByInviteCode(_ rawCode: String) async -> String? {
        guard let db, let uid = currentUser?.uid else { return nil }
        let code = rawCode.trimmingCharacters(in: .whitespacesAndNewlines).uppercased()
        guard code.count >= 4 else {
            errorMessage = "کۆدی هاوڕێ دروست نییە"
            return nil
        }

        do {
            let snap = try await db.collection("invites").document(code).getDocument()
            guard let data = snap.data(), let peerUid = data["ownerId"] as? String else {
                errorMessage = "هیچ بەکارهێنەرێک بەم کۆدە نەدۆزرایەوە"
                return nil
            }
            let peerName = data["displayName"] as? String ?? "هاوڕێ"
            let peerPhoto = data["photoUrl"] as? String
            let isSelf = peerUid == uid
            let members = isSelf ? [uid] : [uid, peerUid].sorted()
            let chatId = isSelf ? "self_\(uid)" : "dm_\(members[0])_\(members[1])"

            let chatRef = db.collection("chats").document(chatId)
            let existing = try await chatRef.getDocument()
            if !existing.exists {
                var payload: [String: Any] = [
                    "memberUids": members,
                    "createdBy": uid,
                    "title": isSelf ? "تێبینییەکانم و ڤیدیۆی 4K" : peerName,
                    "peerName": peerName,
                    "lastMessageText": "گفتوگۆی نوێ دەستی پێکرد",
                    "lastMessageType": MessageType.TEXT.rawValue,
                    "selfChat": isSelf,
                    "createdAt": FieldValue.serverTimestamp(),
                    "updatedAt": FieldValue.serverTimestamp()
                ]
                if let peerPhoto { payload["peerPhotoUrl"] = peerPhoto }
                try await chatRef.setData(payload)
            }
            return chatId
        } catch {
            errorMessage = error.localizedDescription
            return nil
        }
    }

    func registerPhoneNumber(e164Phone: String, phoneKey: String) async {
        guard let db, let user = currentUser else { return }
        let uid = user.uid
        do {
            let userRef = db.collection("users").document(uid)
            let snap = try await userRef.getDocument()
            let oldPhone = snap.data()?["phoneNumber"] as? String
            let oldKey = oldPhone?.filter(\.isNumber)

            try await userRef.updateData([
                "phoneNumber": e164Phone,
                "phoneVerified": true,
                "updatedAt": FieldValue.serverTimestamp()
            ])

            if let oldKey, !oldKey.isEmpty, oldKey != phoneKey {
                try? await db.collection("phone_directory").document(oldKey).delete()
            }

            let displayName = String((userProfile?.displayName ?? user.displayName ?? "بەکارهێنەری ڕۆنا").prefix(80))
            let inviteCode = userProfile?.inviteCode ?? deterministicInviteCode(uid: uid)
            let dirRef = db.collection("phone_directory").document(phoneKey)
            let dirSnap = try await dirRef.getDocument()
            if !dirSnap.exists {
                var payload: [String: Any] = [
                    "phoneKey": phoneKey,
                    "phoneNumber": e164Phone,
                    "ownerId": uid,
                    "displayName": displayName,
                    "inviteCode": inviteCode,
                    "createdAt": FieldValue.serverTimestamp(),
                    "updatedAt": FieldValue.serverTimestamp()
                ]
                if let photo = userProfile?.photoUrl { payload["photoUrl"] = photo }
                try await dirRef.setData(payload)
            } else {
                var update: [String: Any] = [
                    "phoneNumber": e164Phone,
                    "displayName": displayName,
                    "inviteCode": inviteCode,
                    "updatedAt": FieldValue.serverTimestamp()
                ]
                if let photo = userProfile?.photoUrl { update["photoUrl"] = photo }
                try await dirRef.updateData(update)
            }
            statusBanner = "ژمارە تەلەفونەکەت (\(e164Phone)) تۆمار کرا ✓"
        } catch {
            errorMessage = error.localizedDescription
        }
    }

    func lookupUserByPhoneNumber(phoneKey: String) async -> PhoneDirectoryRecord? {
        guard let db, currentUser != nil else { return nil }
        guard (6...18).contains(phoneKey.count), phoneKey.allSatisfy(\.isNumber) else { return nil }
        do {
            let snap = try await db.collection("phone_directory").document(phoneKey).getDocument()
            return PhoneDirectoryRecord(document: snap)
        } catch {
            return nil
        }
    }

    func startChatByPhoneNumber(e164Phone: String, phoneKey: String) async -> (chatId: String?, notFound: Bool) {
        guard let db, let uid = currentUser?.uid else { return (nil, false) }
        do {
            let snap = try await db.collection("phone_directory").document(phoneKey).getDocument()
            guard let data = snap.data(), let peerUid = data["ownerId"] as? String else {
                return (nil, true)
            }
            let peerName = data["displayName"] as? String ?? "هاوڕێ"
            let peerPhoto = data["photoUrl"] as? String
            let isSelf = peerUid == uid
            let members = isSelf ? [uid] : [uid, peerUid].sorted()
            let chatId = isSelf ? "self_\(uid)" : "dm_\(members[0])_\(members[1])"

            let chatRef = db.collection("chats").document(chatId)
            let existing = try await chatRef.getDocument()
            if !existing.exists {
                var payload: [String: Any] = [
                    "memberUids": members,
                    "createdBy": uid,
                    "title": isSelf ? "تێبینییەکانم و ڤیدیۆی 4K" : peerName,
                    "peerName": peerName,
                    "lastMessageText": "گفتوگۆ لە ڕێگەی ژمارە تەلەفونەوە دەستی پێکرد",
                    "lastMessageType": MessageType.TEXT.rawValue,
                    "selfChat": isSelf,
                    "createdAt": FieldValue.serverTimestamp(),
                    "updatedAt": FieldValue.serverTimestamp()
                ]
                if let peerPhoto { payload["peerPhotoUrl"] = peerPhoto }
                try await chatRef.setData(payload)
            }
            return (chatId, false)
        } catch {
            errorMessage = error.localizedDescription
            return (nil, false)
        }
    }

    func sendTextMessage(chat: ChatThread, text: String) async {
        let trimmed = text.trimmingCharacters(in: .whitespacesAndNewlines)
        guard !trimmed.isEmpty, let db, let user = currentUser else { return }
        let senderName = user.displayName ?? userProfile?.displayName ?? "من"

        do {
            let msgRef = db.collection("chats").document(chat.id).collection("messages").document()
            try await msgRef.setData([
                "chatId": chat.id,
                "senderId": user.uid,
                "senderName": String(senderName.prefix(80)),
                "memberUids": chat.memberUids,
                "messageType": MessageType.TEXT.rawValue,
                "text": String(trimmed.prefix(2000)),
                "losslessOriginal": true,
                "createdAt": FieldValue.serverTimestamp()
            ])
            try await db.collection("chats").document(chat.id).updateData([
                "lastMessageText": String(trimmed.prefix(500)),
                "lastMessageType": MessageType.TEXT.rawValue,
                "updatedAt": FieldValue.serverTimestamp()
            ])
        } catch {
            errorMessage = error.localizedDescription
        }
    }

    func sendAttachmentMessage(chat: ChatThread, attachment: LosslessAttachmentMeta) async {
        guard let db, let user = currentUser else { return }
        let senderName = user.displayName ?? userProfile?.displayName ?? "من"

        do {
            let msgRef = db.collection("chats").document(chat.id).collection("messages").document()
            var payload: [String: Any] = [
                "chatId": chat.id,
                "senderId": user.uid,
                "senderName": String(senderName.prefix(80)),
                "memberUids": chat.memberUids,
                "messageType": attachment.messageType.rawValue,
                "text": String(attachment.fileName.prefix(2000)),
                "attachmentName": String(attachment.fileName.prefix(200)),
                "attachmentMimeType": String(attachment.mimeType.prefix(120)),
                "attachmentSizeBytes": attachment.sizeBytes,
                "attachmentLocalPath": String(attachment.localFilePath.prefix(500)),
                "losslessOriginal": true,
                "createdAt": FieldValue.serverTimestamp()
            ]
            if let w = attachment.width { payload["attachmentWidth"] = w }
            if let h = attachment.height { payload["attachmentHeight"] = h }
            if let d = attachment.durationMs { payload["attachmentDurationMs"] = d }

            try await msgRef.setData(payload)

            let prefix: String
            switch attachment.messageType {
            case .VIDEO_4K: prefix = attachment.is4k ? "🎥 ڤیدیۆی 4K • " : "🎥 ڤیدیۆ • "
            case .IMAGE: prefix = "🖼 وێنەی ڕەسەن • "
            case .FILE: prefix = "📎 فایل • "
            default: prefix = ""
            }

            try await db.collection("chats").document(chat.id).updateData([
                "lastMessageText": String("\(prefix)\(attachment.fileName)".prefix(500)),
                "lastMessageType": attachment.messageType.rawValue,
                "updatedAt": FieldValue.serverTimestamp()
            ])
        } catch {
            errorMessage = error.localizedDescription
        }
    }

    func startCall(
        calleeId: String,
        calleeName: String,
        callType: CallType,
        quality: CallQualityPreset? = nil
    ) async {
        guard let db, let user = currentUser else { return }
        let callerName = user.displayName ?? userProfile?.displayName ?? "من"
        let participants = calleeId == user.uid ? [user.uid] : [user.uid, calleeId]
        let chosenQuality = quality ?? preferredCallQuality

        do {
            var payload: [String: Any] = [
                "callerId": user.uid,
                "callerName": String(callerName.prefix(80)),
                "calleeId": calleeId,
                "calleeName": String((calleeName.isEmpty ? "هاوڕێ" : calleeName).prefix(80)),
                "participantUids": participants,
                "callType": callType.rawValue,
                "qualityPreset": chosenQuality.rawValue,
                "status": CallStatus.RINGING.rawValue,
                "flashTriggered": false,
                "createdAt": FieldValue.serverTimestamp(),
                "updatedAt": FieldValue.serverTimestamp()
            ]
            if let photo = user.photoURL?.absoluteString {
                payload["callerPhotoUrl"] = String(photo.prefix(500))
            }
            try await db.collection("calls").document().setData(payload)
        } catch {
            errorMessage = error.localizedDescription
        }
    }

    func updateCallMediaMode(callId: String, callType: CallType, quality: CallQualityPreset) async {
        guard let db else { return }
        try? await db.collection("calls").document(callId).updateData([
            "callType": callType.rawValue,
            "qualityPreset": quality.rawValue,
            "updatedAt": FieldValue.serverTimestamp()
        ])
    }

    func updateCallStatus(callId: String, status: CallStatus) async {
        guard let db else { return }
        torchController.stopFlashing()
        ringtonePlayer.stopRinging()
        do {
            try await db.collection("calls").document(callId).updateData([
                "status": status.rawValue,
                "updatedAt": FieldValue.serverTimestamp()
            ])
        } catch {
            errorMessage = error.localizedDescription
        }
    }

    private func markCallFlashTriggered(callId: String) async {
        guard let db else { return }
        try? await db.collection("calls").document(callId).updateData([
            "flashTriggered": true,
            "updatedAt": FieldValue.serverTimestamp()
        ])
    }
}
