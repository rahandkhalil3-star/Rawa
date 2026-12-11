import SwiftUI
import PhotosUI
import AVKit
import UniformTypeIdentifiers

private struct PlayableVideoItem: Identifiable {
    let id = UUID()
    let url: URL
}

struct ChatDetailView: View {
    @EnvironmentObject private var store: MessengerStore
    let chat: ChatThread

    @State private var draftText = ""
    @State private var selectedPhotoItem: PhotosPickerItem?
    @State private var showFileImporter = false
    @State private var playingVideo: PlayableVideoItem?
    @State private var isPreparingMedia = false

    private var peerId: String {
        chat.memberUids.first { $0 != store.currentUser?.uid } ?? (store.currentUser?.uid ?? "")
    }

    private var chatTitle: String {
        if chat.selfChat {
            return chat.title.isEmpty ? "تێبینییەکانم و ڤیدیۆی 4K" : chat.title
        }
        return chat.peerName ?? (chat.title.isEmpty ? "گفتوگۆ" : chat.title)
    }

    var body: some View {
        VStack(spacing: 0) {
            ScrollViewReader { proxy in
                ScrollView {
                    LazyVStack(spacing: 10) {
                        ForEach(store.messages) { msg in
                            MessageBubbleView(
                                message: msg,
                                isMine: msg.senderId == store.currentUser?.uid,
                                onPlayVideo: { url in
                                    playingVideo = PlayableVideoItem(url: url)
                                }
                            )
                            .id(msg.id)
                        }
                    }
                    .padding()
                }
                .onChange(of: store.messages.count) { _ in
                    if let last = store.messages.last {
                        withAnimation {
                            proxy.scrollTo(last.id, anchor: .bottom)
                        }
                    }
                }
            }

            if isPreparingMedia {
                HStack(spacing: 8) {
                    ProgressView()
                    Text("ئامادەکردنی فایلی ڕەسەن بێ کەمکردنەوەی کوالێتی...")
                        .font(.caption)
                        .foregroundStyle(.secondary)
                }
                .padding(.vertical, 6)
            }

            Divider()

            HStack(spacing: 8) {
                PhotosPicker(selection: $selectedPhotoItem, matching: .any(of: [.videos, .images])) {
                    Image(systemName: "photo.on.rectangle.angled")
                        .font(.title3)
                        .frame(width: 38, height: 38)
                        .background(Color.blue.opacity(0.12), in: Circle())
                }

                Button {
                    showFileImporter = true
                } label: {
                    Image(systemName: "paperclip")
                        .font(.title3)
                        .frame(width: 38, height: 38)
                        .background(Color.teal.opacity(0.12), in: Circle())
                }

                TextField("نامەیەک بنووسە...", text: $draftText, axis: .vertical)
                    .textFieldStyle(.roundedBorder)
                    .lineLimit(1...4)

                Button {
                    let text = draftText
                    draftText = ""
                    Task {
                        await store.sendTextMessage(chat: chat, text: text)
                    }
                } label: {
                    Image(systemName: "paperplane.fill")
                        .foregroundStyle(.white)
                        .frame(width: 38, height: 38)
                        .background(
                            draftText.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty ? Color.gray : Color.blue,
                            in: Circle()
                        )
                }
                .disabled(draftText.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty)
            }
            .padding(10)
            .background(.bar)
        }
        .navigationTitle(chatTitle)
        .navigationBarTitleDisplayMode(.inline)
        .toolbar {
            ToolbarItemGroup(placement: .topBarTrailing) {
                Menu {
                    ForEach(CallQualityPreset.allCases) { preset in
                        Button {
                            store.preferredCallQuality = preset
                        } label: {
                            HStack {
                                Text(preset.labelKu)
                                if store.preferredCallQuality == preset {
                                    Image(systemName: "checkmark")
                                }
                            }
                        }
                    }
                } label: {
                    Text(store.preferredCallQuality.shortBadge)
                        .font(.caption.bold())
                }

                Button {
                    Task { await store.startCall(calleeId: peerId, calleeName: chatTitle, callType: .AUDIO) }
                } label: {
                    Image(systemName: "phone.fill")
                }

                Button {
                    Task { await store.startCall(calleeId: peerId, calleeName: chatTitle, callType: .VIDEO, quality: store.preferredCallQuality) }
                } label: {
                    Image(systemName: "video.fill")
                }

                Button {
                    Task { await store.startCall(calleeId: peerId, calleeName: chatTitle, callType: .SCREEN_SHARE, quality: store.preferredCallQuality) }
                } label: {
                    Image(systemName: "rectangle.on.rectangle")
                }
            }
        }
        .onAppear {
            store.observeMessages(chatId: chat.id)
        }
        .onChange(of: selectedPhotoItem) { newItem in
            guard let newItem else { return }
            Task {
                isPreparingMedia = true
                defer { isPreparingMedia = false }
                if let transferred = try? await newItem.loadTransferable(type: OriginalMediaFileTransferable.self) {
                    let meta = await LosslessMediaHelper.buildMetadata(for: transferred.url)
                    await store.sendAttachmentMessage(chat: chat, attachment: meta)
                }
                selectedPhotoItem = nil
            }
        }
        .fileImporter(isPresented: $showFileImporter, allowedContentTypes: [.item], allowsMultipleSelection: false) { result in
            if case .success(let urls) = result, let url = urls.first {
                Task {
                    isPreparingMedia = true
                    defer { isPreparingMedia = false }
                    if let meta = try? await LosslessMediaHelper.copyDocumentLosslessly(from: url) {
                        await store.sendAttachmentMessage(chat: chat, attachment: meta)
                    }
                }
            }
        }
        .fullScreenCover(item: $playingVideo) { item in
            NavigationStack {
                VideoPlayer(player: AVPlayer(url: item.url))
                    .ignoresSafeArea()
                    .toolbar {
                        ToolbarItem(placement: .topBarLeading) {
                            Button("داخستن") {
                                playingVideo = nil
                            }
                            .buttonStyle(.borderedProminent)
                        }
                    }
            }
        }
    }
}

private struct MessageBubbleView: View {
    let message: ChatMessage
    let isMine: Bool
    let onPlayVideo: (URL) -> Void

    private var localFileURL: URL? {
        guard let path = message.attachmentLocalPath,
              FileManager.default.fileExists(atPath: path) else { return nil }
        return URL(fileURLWithPath: path)
    }

    var body: some View {
        HStack {
            if isMine { Spacer(minLength: 44) }

            VStack(alignment: .leading, spacing: 6) {
                if message.messageType != .TEXT {
                    HStack(spacing: 6) {
                        Image(systemName: message.messageType == .VIDEO_4K ? "video.fill" : (message.messageType == .IMAGE ? "photo.fill" : "doc.fill"))
                        Text(message.isUltraHd4K ? "4K UHD ڕەسەن" : "کوالێتی ڕەسەن")
                            .font(.caption2.bold())
                    }
                    .padding(.horizontal, 8)
                    .padding(.vertical, 3)
                    .background(isMine ? Color.white.opacity(0.22) : Color.blue.opacity(0.14), in: Capsule())
                }

                Text(message.text)
                    .font(.body)

                if message.messageType != .TEXT {
                    HStack(spacing: 8) {
                        Text(LosslessMediaHelper.formatFileSize(message.attachmentSizeBytes))
                            .font(.caption2)
                            .opacity(0.8)

                        if let w = message.attachmentWidth, let h = message.attachmentHeight {
                            Text("\(w)×\(h)")
                                .font(.caption2)
                                .opacity(0.8)
                        }
                    }

                    if let localFileURL {
                        HStack(spacing: 10) {
                            if message.messageType == .VIDEO_4K {
                                Button {
                                    onPlayVideo(localFileURL)
                                } label: {
                                    Label("لێدان", systemImage: "play.fill")
                                        .font(.caption.bold())
                                }
                                .buttonStyle(.bordered)
                            }
                            ShareLink(item: localFileURL) {
                                Label("ناردن / هەڵگرتن", systemImage: "square.and.arrow.up")
                                    .font(.caption.bold())
                            }
                            .buttonStyle(.bordered)
                        }
                    }
                }
            }
            .padding(12)
            .foregroundStyle(isMine ? .white : .primary)
            .background(
                isMine ? Color.blue : Color(.secondarySystemBackground),
                in: RoundedRectangle(cornerRadius: 18)
            )

            if !isMine { Spacer(minLength: 44) }
        }
    }
}
