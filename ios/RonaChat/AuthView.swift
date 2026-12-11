import SwiftUI

struct AuthView: View {
    @EnvironmentObject private var store: MessengerStore

    var body: some View {
        VStack(spacing: 20) {
            Spacer()

            ZStack {
                RoundedRectangle(cornerRadius: 36)
                    .fill(
                        LinearGradient(
                            colors: [Color(red: 0.05, green: 0.33, blue: 0.90), Color(red: 0.02, green: 0.71, blue: 0.83)],
                            startPoint: .topLeading,
                            endPoint: .bottomTrailing
                        )
                    )
                    .frame(width: 128, height: 128)
                    .shadow(color: Color.cyan.opacity(0.35), radius: 22, y: 8)
                Image(systemName: "bolt.bubble.fill")
                    .font(.system(size: 56))
                    .foregroundStyle(.white)
            }

            Spacer()

            if !store.isFirebaseConfigured {
                VStack(alignment: .leading, spacing: 8) {
                    Label("ڕێکخستنی Firebase بۆ iOS ماوە", systemImage: "exclamationmark.triangle.fill")
                        .font(.headline)
                        .foregroundStyle(.orange)
                    Text("فایلی GoogleService-Info.plist زیاد بکە.")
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

            VStack(spacing: 10) {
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
                    .padding(.vertical, 15)
                    .background(Color.blue, in: RoundedRectangle(cornerRadius: 16))
                    .foregroundStyle(.white)
                }
                .disabled(store.isBusy || !store.isFirebaseConfigured)

                Button {
                    Task { await store.signInWithFacebook() }
                } label: {
                    HStack(spacing: 12) {
                        Image(systemName: "f.cursive.circle.fill")
                            .font(.title2)
                        Text("چوونەژوورەوە بە فەیسبووک")
                            .font(.headline)
                    }
                    .frame(maxWidth: .infinity)
                    .padding(.vertical, 15)
                    .background(Color(red: 0.09, green: 0.47, blue: 0.95), in: RoundedRectangle(cornerRadius: 16))
                    .foregroundStyle(.white)
                }
                .disabled(store.isBusy || !store.isFirebaseConfigured)

                Button {
                    Task { await store.signInWithApple() }
                } label: {
                    HStack(spacing: 12) {
                        Image(systemName: "apple.logo")
                            .font(.title2)
                        Text("چوونەژوورەوە بە ئەپڵ ئایدی")
                            .font(.headline)
                    }
                    .frame(maxWidth: .infinity)
                    .padding(.vertical, 15)
                    .background(Color.white.opacity(0.12), in: RoundedRectangle(cornerRadius: 16))
                    .overlay(
                        RoundedRectangle(cornerRadius: 16)
                            .stroke(Color.white.opacity(0.28), lineWidth: 1)
                    )
                    .foregroundStyle(.white)
                }
                .disabled(store.isBusy || !store.isFirebaseConfigured)
            }
        }
        .padding(24)
        .frame(maxWidth: .infinity, maxHeight: .infinity)
        .background(
            LinearGradient(
                colors: [Color(red: 0.03, green: 0.05, blue: 0.14), Color.black],
                startPoint: .top,
                endPoint: .bottom
            )
            .ignoresSafeArea()
        )
    }
}
