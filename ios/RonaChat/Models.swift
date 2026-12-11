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
    case SCREEN_SHARE
}

enum CallQualityPreset: String, CaseIterable, Identifiable {
    case UHD_4K
    case QHD_2K
    case FHD_1080P
    case HD_720P
    case ECO_LOW_DATA

    var id: String { rawValue }

    var shortBadge: String {
        switch self {
        case .UHD_4K: return "4K UHD"
        case .QHD_2K: return "2K QHD"
        case .FHD_1080P: return "1080p"
        case .HD_720P: return "720p"
        case .ECO_LOW_DATA: return "کەمترین خەت"
        }
    }

    var labelKu: String {
        switch self {
        case .UHD_4K: return "4K Ultra HD (3840×2160)"
        case .QHD_2K: return "2K QHD (2560×1440)"
        case .FHD_1080P: return "Full HD (1920×1080)"
        case .HD_720P: return "HD (1280×720)"
        case .ECO_LOW_DATA: return "دۆخی کەمترین خەت (360p • پێشینەی دەنگ)"
        }
    }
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

enum RingtonePreset: String, CaseIterable, Identifiable {
    case RONA_MELODY
    case CRYSTAL_CHIME
    case CLASSIC_BELL
    case SYSTEM_DEFAULT

    var id: String { rawValue }

    var labelKu: String {
        switch self {
        case .RONA_MELODY: return "ئاوازی Good Tell (مێلۆدی)"
        case .CRYSTAL_CHIME: return "زەنگی کریستاڵی"
        case .CLASSIC_BELL: return "زەنگی تەلەفۆنی کلاسیک"
        case .SYSTEM_DEFAULT: return "زەنگی سەرەکی مۆبایل"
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
    let phoneNumber: String?
    let phoneVerified: Bool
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
        self.phoneNumber = data["phoneNumber"] as? String
        self.phoneVerified = data["phoneVerified"] as? Bool ?? false
        if let ts = data["createdAt"] as? Timestamp {
            self.createdAt = ts.dateValue()
        } else {
            self.createdAt = Date(timeIntervalSince1970: 0)
        }
    }
}

struct PhoneDirectoryRecord: Identifiable, Hashable {
    let id: String
    let phoneKey: String
    let phoneNumber: String
    let ownerId: String
    let displayName: String
    let inviteCode: String
    let photoUrl: String?

    init?(document: DocumentSnapshot) {
        guard let data = document.data() else { return nil }
        self.id = document.documentID
        self.phoneKey = data["phoneKey"] as? String ?? document.documentID
        self.phoneNumber = data["phoneNumber"] as? String ?? ""
        self.ownerId = data["ownerId"] as? String ?? ""
        self.displayName = data["displayName"] as? String ?? "هاوڕێ"
        self.inviteCode = data["inviteCode"] as? String ?? ""
        self.photoUrl = data["photoUrl"] as? String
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
    let qualityPreset: CallQualityPreset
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
        self.qualityPreset = CallQualityPreset(rawValue: data["qualityPreset"] as? String ?? "UHD_4K") ?? .UHD_4K
        self.status = CallStatus(rawValue: data["status"] as? String ?? "ENDED") ?? .ENDED
        self.flashTriggered = data["flashTriggered"] as? Bool ?? false
        if let ts = (data["updatedAt"] as? Timestamp) ?? (data["createdAt"] as? Timestamp) {
            self.updatedAt = ts.dateValue()
        } else {
            self.updatedAt = Date(timeIntervalSince1970: 0)
        }
    }
}
