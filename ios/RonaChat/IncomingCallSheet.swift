import SwiftUI

struct IncomingCallSheet: View {
    @EnvironmentObject private var store: MessengerStore
    let call: CallSession

    @State private var pulse = false

    var body: some View {
        ZStack {
            LinearGradient(
                colors: [Color(red: 0.04, green: 0.12, blue: 0.28), Color(red: 0.08, green: 0.30, blue: 0.65)],
                startPoint: .top,
                endPoint: .bottom
            )
            .ignoresSafeArea()

            VStack(spacing: 28) {
                Spacer()

                HStack(spacing: 8) {
                    Image(systemName: store.torchController.isFlashing ? "flashlight.on.fill" : "phone.badge.waveform.fill")
                    Text(store.torchController.isFlashing ? "فلاشی سامت کاردەکات" : "پەیوەندی هاتوو")
                        .font(.subheadline.bold())
                }
                .padding(.horizontal, 16)
                .padding(.vertical, 8)
                .background(.white.opacity(0.18), in: Capsule())
                .foregroundStyle(.white)

                ZStack {
                    Circle()
                        .stroke(.white.opacity(0.25), lineWidth: 3)
                        .frame(width: 150, height: 150)
                        .scaleEffect(pulse ? 1.25 : 0.95)
                        .opacity(pulse ? 0.1 : 0.7)
                    Circle()
                        .fill(.white.opacity(0.2))
                        .frame(width: 118, height: 118)
                    Text(String(call.callerName.prefix(1)).uppercased())
                        .font(.system(size: 46, weight: .bold))
                        .foregroundStyle(.white)
                }
                .onAppear {
                    withAnimation(.easeInOut(duration: 1.0).repeatForever(autoreverses: false)) {
                        pulse = true
                    }
                }

                VStack(spacing: 8) {
                    Text(call.callerName)
                        .font(.largeTitle.bold())
                        .foregroundStyle(.white)
                    Text(
                        call.callType == .SCREEN_SHARE
                        ? "سکرین شەیری \(call.qualityPreset.shortBadge)"
                        : (call.callType == .VIDEO ? "پەیوەندیی ڤیدیۆیی \(call.qualityPreset.shortBadge)" : "پەیوەندیی دەنگی")
                    )
                        .font(.headline)
                        .foregroundStyle(.white.opacity(0.8))
                }

                Spacer()

                HStack(spacing: 52) {
                    Button {
                        Task { await store.updateCallStatus(callId: call.id, status: .DECLINED) }
                    } label: {
                        VStack(spacing: 8) {
                            Image(systemName: "phone.down.fill")
                                .font(.title)
                                .frame(width: 72, height: 72)
                                .background(Color.red, in: Circle())
                            Text("ڕەتکردنەوە")
                                .font(.caption.bold())
                        }
                        .foregroundStyle(.white)
                    }

                    Button {
                        Task { await store.updateCallStatus(callId: call.id, status: .ACCEPTED) }
                    } label: {
                        VStack(spacing: 8) {
                            Image(systemName: call.callType == .VIDEO ? "video.fill" : "phone.fill")
                                .font(.title)
                                .frame(width: 72, height: 72)
                                .background(Color.green, in: Circle())
                            Text("وەڵامدانەوە")
                                .font(.caption.bold())
                        }
                        .foregroundStyle(.white)
                    }
                }
                .padding(.bottom, 48)
            }
            .padding()
        }
    }
}
