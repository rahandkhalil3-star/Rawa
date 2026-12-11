import Foundation
import AVFoundation

@MainActor
final class SilentTorchController: ObservableObject {
    @Published var isFlashing: Bool = false
    @Published var isTorchAvailable: Bool = AVCaptureDevice.default(for: .video)?.hasTorch ?? false

    private var flashTask: Task<Void, Never>?

    func startFlashing(pattern: FlashPattern, maxDurationSeconds: TimeInterval = 25) {
        stopFlashing()
        isFlashing = true

        flashTask = Task { [weak self] in
            let deadline = Date().addingTimeInterval(maxDurationSeconds)
            while !Task.isCancelled && Date() < deadline {
                self?.setTorch(enabled: true)
                try? await Task.sleep(nanoseconds: pattern.onNanoseconds)
                if Task.isCancelled { break }
                self?.setTorch(enabled: false)
                try? await Task.sleep(nanoseconds: pattern.offNanoseconds)
            }
            await MainActor.run {
                self?.setTorch(enabled: false)
                self?.isFlashing = false
            }
        }
    }

    func triggerTestBurst(pattern: FlashPattern) {
        startFlashing(pattern: pattern, maxDurationSeconds: 3.5)
    }

    func stopFlashing() {
        flashTask?.cancel()
        flashTask = nil
        setTorch(enabled: false)
        isFlashing = false
    }

    private func setTorch(enabled: Bool) {
        guard let device = AVCaptureDevice.default(for: .video), device.hasTorch else {
            return
        }
        do {
            try device.lockForConfiguration()
            if enabled {
                try device.setTorchModeOn(level: 1.0)
            } else {
                device.torchMode = .off
            }
            device.unlockForConfiguration()
        } catch {
            // Device may temporarily deny torch access in background or thermal throttle
        }
    }
}
