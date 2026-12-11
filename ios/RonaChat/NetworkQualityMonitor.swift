import Foundation
import Network

enum NetworkStatus {
    case fast
    case moderate
    case slow
    case offline

    var labelKu: String {
        switch self {
        case .fast: return "خێرا (گونجاو بۆ 4K)"
        case .moderate: return "مامناوەند"
        case .slow: return "خەتی خاو (پێشینەی دەنگ)"
        case .offline: return "پچڕانی ئینتەرنێت"
        }
    }
}

@MainActor
final class NetworkQualityMonitor: ObservableObject {
    @Published var status: NetworkStatus = .fast

    private let monitor = NWPathMonitor()
    private let queue = DispatchQueue(label: "ronachat.network.monitor")

    init() {
        monitor.pathUpdateHandler = { [weak self] path in
            let next: NetworkStatus
            if path.status != .satisfied {
                next = .offline
            } else if path.isConstrained {
                next = .slow
            } else if path.isExpensive && !path.usesInterfaceType(.wifi) {
                next = .moderate
            } else {
                next = .fast
            }
            Task { @MainActor [weak self] in
                self?.status = next
            }
        }
        monitor.start(queue: queue)
    }

    deinit {
        monitor.cancel()
    }
}
