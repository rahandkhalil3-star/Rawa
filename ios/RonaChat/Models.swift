import Foundation
import FirebaseFirestore

enum RonaConfig {
    static let databaseId = "ai-studio-android-ronachat-20c3ebdc-9c41-482a-92e5-814a0ab0f2ee"
    static let adminEmail = "rahand.plus1@gmail.com"
}

enum MessageType: String {
    case TEXT
    case VIDEO_4K
    case IMAGE
    case FILE
    case CALL
}

enum CallType: String {
    case AUDIO
    case VIDEO
}

enum CallStatus: String {
    case RINGING
    case ACCEPTED
    case DECLINED
    case ENDED
    case MISSED
}

enum FlashPattern: String, CaseIterable, Identifiable {
    case PULSE
    case RAPID
    case SOS

    var id: String { rawValue }

    var labelKu: String {
        switch self {
        case .PULSE: return "لێدانی هێواش"
        case .RAPID: return "لێدانی خێرا"
        case .SOS: return "ئاگادارکەرەوەی SOS"
        }
    }

    var onNanoseconds: UInt64 {
        switch self {
        case .PULSE: return 350_000_000
        case .RAPID: return 140_000_000
        case .SOS: return 180_000_000
        }
    }

    var offNanoseconds: UInt64 {
        switch self {
        case .PULSE: return 350_000_000
        case .RAPID: return 140_000_000
        case .SOS: return 120_000_000
        }
    }
}

enum ClientPlatform: String {
    case ANDROID
    case IOS

    var labelKu: String {
        switch self {
        case .ANDROID: return "ئەندرۆید"
        case .IOS: return "ئایفۆن (iOS)"
        }
    }
}

struct UserProfile: Identifiable, Hashable {
    let id: String
    let userId: String
    let displayName: String
    let email: String
    let photoUrl: String?
    let inviteCode: String
    let platform: ClientPlatform
    let createdAt: Date

    init?(document: DocumentSnapshot) {
        guard let data = document.data() else { return nil }
        self.id = document.documentID
        self.userId = data["userId"] as? String ?? document.documentID
        self.displayName = data["displayName"] as? String ?? "بەکارهێنەری ڕۆنا"
        self.email = data["email"] as? String ?? ""
        self.photoUrl = data["photoUrl"] as? String
        self.inviteCode = data["inviteCode"] as? String ?? ""
        self.platform = ClientPlatform(rawValue: data["platform"] as? String ?? "ANDROID") ?? .ANDROID
        if let ts = data["createdAt"] as? Timestamp {
            self.createdAt = ts.dateValue()
        } else {
            self.createdAt = Date(timeIntervalSince1970: 0)
        }
    }
}

struct ChatThread: Identifiable, Hashable {
    let id: String
    let memberUids: [String]
    let createdBy: String
    let title: String
    let peerName: String?
    let peerPhotoUrl: String?
    let lastMessageText: String
    let lastMessageType: MessageType
    let selfChat: Bool
    let updatedAt: Date

    init?(document: DocumentSnapshot) {
        guard let data = document.data() else { return nil }
        self.id = document.documentID
        self.memberUids = data["memberUids"] as? [String] ?? []
        self.createdBy = data["createdBy"] as? String ?? ""
        self.title = data["title"] as? String ?? ""
        self.peerName = data["peerName"] as? String
        self.peerPhotoUrl = data["peerPhotoUrl"] as? String
        self.lastMessageText = data["lastMessageText"] as? String ?? ""
        self.lastMessageType = MessageType(rawValue: data["lastMessageType"] as? String ?? "TEXT") ?? .TEXT
        self.selfChat = data["selfChat"] as? Bool ?? false
        if let ts = (data["updatedAt"] as? Timestamp) ?? (data["createdAt"] as? Timestamp) {
            self.updatedAt = ts.dateValue()
        } else {
            self.updatedAt = Date(timeIntervalSince1970: 0)
        }
    }
}

struct ChatMessage: Identifiable, Hashable {
    let id: String
    let chatId: String
    let senderId: String
    let senderName: String
    let memberUids: [String]
    let messageType: MessageType
    let text: String
    let attachmentName: String?
    let attachmentMimeType: String?
    let attachmentSizeBytes: Int64?
    let attachmentWidth: Int64?
    let attachmentHeight: Int64?
    let attachmentDurationMs: Int64?
    let attachmentLocalPath: String?
    let losslessOriginal: Bool
    let createdAt: Date

    var isUltraHd4K: Bool {
        let w = attachmentWidth ?? 0
        let h = attachmentHeight ?? 0
        return max(w, h) >= 3840 || min(w, h) >= 2160
    }

    init?(document: DocumentSnapshot) {
        guard let data = document.data() else { return nil }
        self.id = document.documentID
        self.chatId = data["chatId"] as? String ?? ""
        self.senderId = data["senderId"] as? String ?? ""
        self.senderName = data["senderName"] as? String ?? ""
        self.memberUids = data["memberUids"] as? [String] ?? []
        self.messageType = MessageType(rawValue: data["messageType"] as? String ?? "TEXT") ?? .TEXT
        self.text = data["text"] as? String ?? ""
        self.attachmentName = data["attachmentName"] as? String
        self.attachmentMimeType = data["attachmentMimeType"] as? String
        self.attachmentSizeBytes = (data["attachmentSizeBytes"] as? NSNumber)?.int64Value
        self.attachmentWidth = (data["attachmentWidth"] as? NSNumber)?.int64Value
        self.attachmentHeight = (data["attachmentHeight"] as? NSNumber)?.int64Value
        self.attachmentDurationMs = (data["attachmentDurationMs"] as? NSNumber)?.int64Value
        self.attachmentLocalPath = data["attachmentLocalPath"] as? String
        self.losslessOriginal = data["losslessOriginal"] as? Bool ?? true
        if let ts = data["createdAt"] as? Timestamp {
            self.createdAt = ts.dateValue()
        } else {
            self.createdAt = Date()
        }
    }
}

struct CallSession: Identifiable, Hashable {
    let id: String
    let callerId: String
    let callerName: String
    let callerPhotoUrl: String?
    let calleeId: String
    let calleeName: String
    let participantUids: [String]
    let callType: CallType
    let status: CallStatus
    let flashTriggered: Bool
    let updatedAt: Date

    init?(document: DocumentSnapshot) {
        guard let data = document.data() else { return nil }
        self.id = document.documentID
        self.callerId = data["callerId"] as? String ?? ""
        self.callerName = data["callerName"] as? String ?? ""
        self.callerPhotoUrl = data["callerPhotoUrl"] as? String
        self.calleeId = data["calleeId"] as? String ?? ""
        self.calleeName = data["calleeName"] as? String ?? ""
        self.participantUids = data["participantUids"] as? [String] ?? []
        self.callType = CallType(rawValue: data["callType"] as? String ?? "AUDIO") ?? .AUDIO
        self.status = CallStatus(rawValue: data["status"] as? String ?? "ENDED") ?? .ENDED
        self.flashTriggered = data["flashTriggered"] as? Bool ?? false
        if let ts = (data["updatedAt"] as? Timestamp) ?? (data["createdAt"] as? Timestamp) {
            self.updatedAt = ts.dateValue()
        } else {
            self.updatedAt = Date(timeIntervalSince1970: 0)
        }
    }
}
