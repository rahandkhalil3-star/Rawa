import SwiftUI

struct AuthView: View {
    @EnvironmentObject private var store: MessengerStore

    var body: some View {
        ScrollView {
            VStack(spacing: 20) {
                VStack(spacing: 12) {
                    ZStack {
                        RoundedRectangle(cornerRadius: 28)
                            .fill(
                                LinearGradient(
                                    colors: [Color(red: 0.05, green: 0.33, blue: 0.90), Color(red: 0.02, green: 0.71, blue: 0.83)],
                                    startPoint: .topLeading,
                                    endPoint: .bottomTrailing
                                )
                            )
                            .frame(width: 96, height: 96)
                        Image(systemName: "bolt.bubble.fill")
                            .font(.system(size: 44))
                            .foregroundStyle(.white)
                    }

                    Text("RonaChat — ڕۆناچات")
                        .font(.largeTitle.bold())
                    Text("پەیوەندیی مێسینجەری، ئاگادارکەرەوەی فلاشی سامت و ناردنی ڤیدیۆی 4K بێ کەمکردنەوەی کوالێتی")
                        .font(.subheadline)
                        .foregroundStyle(.secondary)
                        .multilineTextAlignment(.center)
                }
                .padding(.top, 24)

                VStack(spacing: 12) {
                    FeatureRow(
                        icon: "flashlight.on.fill",
                        tint: .orange,
                        title: "فلاشی سامتی پەیوەندی",
                        subtitle: "کاتێک پەیوەندی دێت فلاش بە شێوەی زیرەک هەڵدەبێت"
                    )
                    FeatureRow(
                        icon: "4k.tv.fill",
                        tint: .blue,
                        title: "ناردنی ڤیدیۆی 4K و فایلی ڕەسەن",
                        subtitle: "بەبێ کەمکردنەوەی کوالێتی و ڕوونی ڤیدیۆکان"
                    )
                    FeatureRow(
                        icon: "iphone.and.arrow.forward",
                        tint: .teal,
                        title: "هاوکاتکردن لەگەڵ ئەندرۆید",
                        subtitle: "هەمان هەژمار و گفتوگۆ لە نێوان ئایفۆن و ئەندرۆیددا"
                    )
                }
                .padding()
                .background(.ultraThinMaterial, in: RoundedRectangle(cornerRadius: 20))

                if !store.isFirebaseConfigured {
                    VStack(alignment: .leading, spacing: 8) {
                        Label("ڕێکخستنی Firebase بۆ iOS ماوە", systemImage: "exclamationmark.triangle.fill")
                            .font(.headline)
                            .foregroundStyle(.orange)
                        Text("بۆ چوونەژوورەوە لەسەر ئایفۆن، فایلی GoogleService-Info.plist لە Firebase Console بۆ ناسنامەی com.aistudio.ronachat.mvrqzt زیاد بکە.")
                            .font(.caption)
                            .foregroundStyle(.secondary)
                    }
                    .frame(maxWidth: .infinity, alignment: .leading)
                    .padding()
                    .background(Color.orange.opacity(0.12), in: RoundedRectangle(cornerRadius: 16))
                }

                if let error = store.errorMessage {
                    Text(error)
                        .font(.footnote)
                        .foregroundStyle(.red)
                        .frame(maxWidth: .infinity, alignment: .leading)
                        .padding()
                        .background(Color.red.opacity(0.1), in: RoundedRectangle(cornerRadius: 12))
                }

                Button {
                    Task { await store.signInWithGoogle() }
                } label: {
                    HStack(spacing: 12) {
                        if store.isBusy {
                            ProgressView().tint(.white)
                        } else {
                            Image(systemName: "g.circle.fill")
                                .font(.title2)
                        }
                        Text("چوونەژوورەوە بە جیمەیڵ (Google)")
                            .font(.headline)
                    }
                    .frame(maxWidth: .infinity)
                    .padding(.vertical, 16)
                    .background(Color.blue, in: RoundedRectangle(cornerRadius: 16))
                    .foregroundStyle(.white)
                }
                .disabled(store.isBusy || !store.isFirebaseConfigured)
            }
            .padding(20)
        }
    }
}

private struct FeatureRow: View {
    let icon: String
    let tint: Color
    let title: String
    let subtitle: String

    var body: some View {
        HStack(spacing: 14) {
            Image(systemName: icon)
                .font(.title2)
                .foregroundStyle(tint)
                .frame(width: 42, height: 42)
                .background(tint.opacity(0.14), in: RoundedRectangle(cornerRadius: 12))
            VStack(alignment: .leading, spacing: 2) {
                Text(title).font(.headline)
                Text(subtitle).font(.caption).foregroundStyle(.secondary)
            }
            Spacer()
        }
    }
}
