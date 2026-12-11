import SwiftUI
import AVFoundation
import ReplayKit

struct Camera4KPreviewView: UIViewRepresentable {
    let quality: CallQualityPreset
    let useFrontCamera: Bool

    func makeCoordinator() -> Coordinator {
        Coordinator()
    }

    func makeUIView(context: Context) -> PreviewContainerView {
        let view = PreviewContainerView()
        context.coordinator.configure(in: view, quality: quality, useFront: useFrontCamera)
        return view
    }

    func updateUIView(_ uiView: PreviewContainerView, context: Context) {
        context.coordinator.configure(in: uiView, quality: quality, useFront: useFrontCamera)
    }

    final class PreviewContainerView: UIView {
        override class var layerClass: AnyClass { AVCaptureVideoPreviewLayer.self }
        var previewLayer: AVCaptureVideoPreviewLayer { layer as! AVCaptureVideoPreviewLayer }
    }

    final class Coordinator {
        private let session = AVCaptureSession()
        private var currentQuality: CallQualityPreset?
        private var currentFront: Bool?
        private let queue = DispatchQueue(label: "ronachat.camera.4k")

        func configure(in view: PreviewContainerView, quality: CallQualityPreset, useFront: Bool) {
            view.previewLayer.session = session
            view.previewLayer.videoGravity = .resizeAspectFill

            guard currentQuality != quality || currentFront != useFront else { return }
            currentQuality = quality
            currentFront = useFront

            queue.async { [weak self] in
                guard let self else { return }
                self.session.beginConfiguration()
                self.session.inputs.forEach { self.session.removeInput($0) }

                let desiredPreset: AVCaptureSession.Preset
                switch quality {
                case .UHD_4K, .QHD_2K: desiredPreset = .hd4K3840x2160
                case .FHD_1080P: desiredPreset = .hd1920x1080
                case .HD_720P: desiredPreset = .hd1280x720
                case .ECO_LOW_DATA: desiredPreset = .vga640x480
                }
                if self.session.canSetSessionPreset(desiredPreset) {
                    self.session.sessionPreset = desiredPreset
                } else if self.session.canSetSessionPreset(.hd1920x1080) {
                    self.session.sessionPreset = .hd1920x1080
                } else {
                    self.session.sessionPreset = .high
                }

                let position: AVCaptureDevice.Position = useFront ? .front : .back
                if let device = AVCaptureDevice.default(.builtInWideAngleCamera, for: .video, position: position),
                   let input = try? AVCaptureDeviceInput(device: device),
                   self.session.canAddInput(input) {
                    self.session.addInput(input)
                    if quality == .ECO_LOW_DATA {
                        try? device.lockForConfiguration()
                        let lowFps = CMTime(value: 1, timescale: 15)
                        device.activeVideoMinFrameDuration = lowFps
                        device.activeVideoMaxFrameDuration = lowFps
                        device.unlockForConfiguration()
                    }
                }

                self.session.commitConfiguration()
                if !self.session.isRunning {
                    self.session.startRunning()
                }
            }
        }

        deinit {
            session.stopRunning()
        }
    }
}

struct SystemScreenBroadcastButton: UIViewRepresentable {
    func makeUIView(context: Context) -> RPSystemBroadcastPickerView {
        let picker = RPSystemBroadcastPickerView(frame: CGRect(x: 0, y: 0, width: 64, height: 64))
        picker.showsMicrophoneButton = true
        return picker
    }

    func updateUIView(_ uiView: RPSystemBroadcastPickerView, context: Context) {}
}

struct LiveCallView: View {
    @EnvironmentObject private var store: MessengerStore
    let call: CallSession

    @State private var useFrontCamera = true
    @State private var isMuted = false
    @State private var showQualityMenu = false
    @State private var activeMode: CallType
    @State private var activeQuality: CallQualityPreset

    init(call: CallSession) {
        self.call = call
        _activeMode = State(initialValue: call.callType)
        _activeQuality = State(initialValue: call.qualityPreset)
    }

    private var effectiveQuality: CallQualityPreset {
        if activeQuality == .ECO_LOW_DATA {
            return .ECO_LOW_DATA
        }
        if store.audioPriorityLowData && store.networkMonitor.status == .slow {
            return .ECO_LOW_DATA
        }
        if store.audioPriorityLowData && store.networkMonitor.status == .moderate &&
            (activeQuality == .UHD_4K || activeQuality == .QHD_2K) {
            return .HD_720P
        }
        return activeQuality
    }

    var body: some View {
        ZStack {
            Color.black.ignoresSafeArea()

            if activeMode == .VIDEO {
                Camera4KPreviewView(quality: effectiveQuality, useFrontCamera: useFrontCamera)
                    .ignoresSafeArea()
            } else if activeMode == .SCREEN_SHARE {
                VStack(spacing: 18) {
                    Image(systemName: "rectangle.inset.filled.and.person.filled")
                        .font(.system(size: 64))
                        .foregroundStyle(.cyan)
                    Text("سکرین شەیری \(effectiveQuality.shortBadge)")
                        .font(.title.bold())
                        .foregroundStyle(.white)
                    Text("دوگمەی خوارەوە دابگرە بۆ دەستپێکردنی هاوبەشکردنی شاشەی ئایفۆن")
                        .font(.subheadline)
                        .foregroundStyle(.white.opacity(0.75))
                        .multilineTextAlignment(.center)
                    SystemScreenBroadcastButton()
                        .frame(width: 72, height: 72)
                        .background(.white, in: Circle())
                }
                .padding()
            } else {
                VStack(spacing: 14) {
                    Circle()
                        .fill(Color.blue.opacity(0.25))
                        .frame(width: 120, height: 120)
                        .overlay(
                            Text(String(call.callerName.prefix(1)).uppercased())
                                .font(.system(size: 46, weight: .bold))
                                .foregroundStyle(.white)
                        )
                    Text(call.callerId == store.currentUser?.uid ? call.calleeName : call.callerName)
                        .font(.title.bold())
                        .foregroundStyle(.white)
                    Text("پەیوەندیی چالاک • \(activeQuality.shortBadge)")
                        .foregroundStyle(.green)
                }
            }

            VStack {
                HStack {
                    VStack(alignment: .leading) {
                        Text(call.callerId == store.currentUser?.uid ? call.calleeName : call.callerName)
                            .font(.headline)
                            .foregroundStyle(.white)
                        Text(effectiveQuality == .ECO_LOW_DATA ? "پێشینەی دەنگ • 360p 15fps" : effectiveQuality.labelKu)
                            .font(.caption)
                            .foregroundStyle(effectiveQuality == .ECO_LOW_DATA ? .green : .cyan)
                    }
                    Spacer()
                    Button {
                        showQualityMenu.toggle()
                    } label: {
                        Label(effectiveQuality.shortBadge, systemImage: "4k.tv.fill")
                            .font(.caption.bold())
                            .padding(.horizontal, 12)
                            .padding(.vertical, 8)
                            .background(.orange.opacity(0.85), in: Capsule())
                            .foregroundStyle(.black)
                    }
                }
                .padding()
                .background(.black.opacity(0.45))

                if showQualityMenu {
                    VStack(alignment: .leading, spacing: 8) {
                        Toggle(isOn: $store.audioPriorityLowData) {
                            Text("دۆخی پێشینەی دەنگ لە خەتی خاو (\(store.networkMonitor.status.labelKu))")
                                .font(.caption.bold())
                                .foregroundStyle(.white)
                        }
                        Text("کوالێتی هەڵبژێرە:")
                            .font(.caption.bold())
                            .foregroundStyle(.white)
                        ForEach(CallQualityPreset.allCases) { preset in
                            Button {
                                activeQuality = preset
                                store.preferredCallQuality = preset
                                showQualityMenu = false
                                Task {
                                    await store.updateCallMediaMode(callId: call.id, callType: activeMode, quality: preset)
                                }
                            } label: {
                                HStack {
                                    Text(preset.labelKu)
                                    Spacer()
                                    if activeQuality == preset {
                                        Image(systemName: "checkmark.circle.fill")
                                    }
                                }
                                .padding(10)
                                .background(Color.white.opacity(0.12), in: RoundedRectangle(cornerRadius: 10))
                                .foregroundStyle(.white)
                            }
                        }
                    }
                    .padding()
                    .background(Color(red: 0.08, green: 0.14, blue: 0.28), in: RoundedRectangle(cornerRadius: 16))
                    .padding(.horizontal)
                }

                Spacer()

                VStack(spacing: 12) {
                    HStack(spacing: 10) {
                        ModeButton(title: "دەنگ", icon: "phone.fill", active: activeMode == .AUDIO) {
                            activeMode = .AUDIO
                            Task { await store.updateCallMediaMode(callId: call.id, callType: .AUDIO, quality: activeQuality) }
                        }
                        ModeButton(title: "کامێرا \(activeQuality.shortBadge)", icon: "video.fill", active: activeMode == .VIDEO) {
                            activeMode = .VIDEO
                            Task { await store.updateCallMediaMode(callId: call.id, callType: .VIDEO, quality: activeQuality) }
                        }
                        ModeButton(title: "سکرین شەیر", icon: "rectangle.on.rectangle", active: activeMode == .SCREEN_SHARE) {
                            activeMode = .SCREEN_SHARE
                            Task { await store.updateCallMediaMode(callId: call.id, callType: .SCREEN_SHARE, quality: activeQuality) }
                        }
                    }

                    HStack(spacing: 32) {
                        Button {
                            isMuted.toggle()
                        } label: {
                            Image(systemName: isMuted ? "mic.slash.fill" : "mic.fill")
                                .font(.title2)
                                .frame(width: 54, height: 54)
                                .background(.white.opacity(0.2), in: Circle())
                                .foregroundStyle(.white)
                        }

                        if activeMode == .VIDEO {
                            Button {
                                useFrontCamera.toggle()
                            } label: {
                                Image(systemName: "camera.rotate.fill")
                                    .font(.title2)
                                    .frame(width: 54, height: 54)
                                    .background(.white.opacity(0.2), in: Circle())
                                    .foregroundStyle(.white)
                            }
                        }

                        Button {
                            Task { await store.updateCallStatus(callId: call.id, status: .ENDED) }
                        } label: {
                            Image(systemName: "phone.down.fill")
                                .font(.title2)
                                .frame(width: 60, height: 60)
                                .background(Color.red, in: Circle())
                                .foregroundStyle(.white)
                        }
                    }
                }
                .padding()
                .background(.black.opacity(0.55))
            }
        }
    }
}

private struct ModeButton: View {
    let title: String
    let icon: String
    let active: Bool
    let action: () -> Void

    var body: some View {
        Button(action: action) {
            Label(title, systemImage: icon)
                .font(.caption.bold())
                .padding(.horizontal, 10)
                .padding(.vertical, 8)
                .background(active ? Color.cyan : Color.white.opacity(0.16), in: Capsule())
                .foregroundStyle(active ? .black : .white)
        }
    }
}
