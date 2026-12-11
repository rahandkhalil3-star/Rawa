import SwiftUI

struct HomeView: View {
    @EnvironmentObject private var store: MessengerStore
    @State private var searchText = ""
    @State private var showInviteSheet = false
    @State private var inviteCodeInput = ""

    private var filteredChats: [ChatThread] {
        let q = searchText.trimmingCharacters(in: .whitespacesAndNewlines).lowercased()
        guard !q.isEmpty else { return store.chats }
        return store.chats.filter {
            $0.title.lowercased().contains(q) ||
            ($0.peerName?.lowercased().contains(q) ?? false) ||
            $0.lastMessageText.lowercased().contains(q)
        }
    }

    var body: some View {
        TabView {
            // Tab 1: Chats
            NavigationStack {
                VStack(spacing: 0) {
                    if !store.chats.isEmpty {
                        ScrollView(.horizontal, showsIndicators: false) {
                            HStack(spacing: 14) {
                                ForEach(store.chats) { chat in
                                    NavigationLink(value: chat) {
                                        VStack(spacing: 6) {
                                            ZStack(alignment: .bottomTrailing) {
                                                Circle()
                                                    .fill(Color.blue.opacity(0.16))
                                                    .frame(width: 56, height: 56)
                                                    .overlay(
                                                        Text(String((chat.peerName ?? chat.title).prefix(1)).uppercased())
                                                            .font(.title3.bold())
                                                            .foregroundStyle(.blue)
                                                    )
                                                Circle()
                                                    .fill(Color.green)
                                                    .frame(width: 14, height: 14)
                                                    .overlay(Circle().stroke(Color(.systemBackground), lineWidth: 2))
                                            }
                                            Text(chat.selfChat ? "تێبینییەکانم" : (chat.peerName ?? chat.title))
                                                .font(.caption2)
                                                .lineLimit(1)
                                                .frame(width: 64)
                                        }
                                    }
                                    .buttonStyle(.plain)
                                }
                            }
                            .padding(.horizontal)
                            .padding(.vertical, 10)
                        }
                    }

                    List(filteredChats) { chat in
                        NavigationLink(value: chat) {
                            HStack(spacing: 12) {
                                Circle()
                                    .fill(Color.blue.opacity(0.15))
                                    .frame(width: 50, height: 50)
                                    .overlay(
                                        Text(String((chat.peerName ?? chat.title).prefix(1)).uppercased())
                                            .font(.headline.bold())
                                            .foregroundStyle(.blue)
                                    )
                                VStack(alignment: .leading, spacing: 4) {
                                    Text(chat.selfChat ? "تێبینییەکانم و ڤیدیۆی 4K" : (chat.peerName ?? chat.title))
                                        .font(.headline)
                                    Text(chat.lastMessageText)
                                        .font(.subheadline)
                                        .foregroundStyle(.secondary)
                                        .lineLimit(1)
                                }
                            }
                            .padding(.vertical, 4)
                        }
                    }
                    .listStyle(.plain)
                }
                .searchable(text: $searchText, prompt: "گەڕان لە گفتوگۆکان...")
                .navigationTitle("ڕۆناچات")
                .navigationDestination(for: ChatThread.self) { chat in
                    ChatDetailView(chat: chat)
                }
                .toolbar {
                    ToolbarItem(placement: .topBarTrailing) {
                        Button {
                            showInviteSheet = true
                        } label: {
                            Image(systemName: "person.badge.plus")
                        }
                    }
                }
            }
            .tabItem {
                Label("گفتوگۆکان", systemImage: "bubble.left.and.bubble.right.fill")
            }

            // Tab 2: Calls & Silent Flash Monitor
            NavigationStack {
                List {
                    Section {
                        VStack(alignment: .leading, spacing: 10) {
                            Label("فلاشی سامت لە کاتی پەیوەندیی هاتوودا", systemImage: "flashlight.on.fill")
                                .font(.headline)
                                .foregroundStyle(.orange)
                            Text("کاتێک پەیوەندی لە ڕۆناچاتەوە دێت، فلاشی پشتەوەی ئایفۆن بە شێوەی خۆکار دەدرەوشێتەوە.")
                                .font(.caption)
                                .foregroundStyle(.secondary)

                            Button {
                                store.torchController.triggerTestBurst(pattern: store.flashPattern)
                            } label: {
                                Label(
                                    store.torchController.isFlashing ? "فلاش کاردەکات..." : "تاقیکردنەوەی فلاش",
                                    systemImage: "bolt.fill"
                                )
                                .frame(maxWidth: .infinity)
                            }
                            .buttonStyle(.borderedProminent)
                        }
                        .padding(.vertical, 6)
                    }

                    Section("تۆماری پەیوەندییەکان") {
                        if store.calls.isEmpty {
                            Text("هێشتا هیچ پەیوەندییەک تۆمار نەکراوە")
                                .foregroundStyle(.secondary)
                        } else {
                            ForEach(store.calls) { call in
                                HStack {
                                    Image(systemName: call.callType == .VIDEO ? "video.fill" : "phone.fill")
                                        .foregroundStyle(.blue)
                                    VStack(alignment: .leading) {
                                        Text(call.callerId == store.currentUser?.uid ? call.calleeName : call.callerName)
                                            .font(.headline)
                                        Text(call.status.rawValue)
                                            .font(.caption)
                                            .foregroundStyle(.secondary)
                                    }
                                    Spacer()
                                    if call.flashTriggered {
                                        Image(systemName: "flashlight.on.fill")
                                            .foregroundStyle(.orange)
                                    }
                                }
                            }
                        }
                    }
                }
                .navigationTitle("پەیوەندییەکان")
            }
            .tabItem {
                Label("پەیوەندییەکان", systemImage: "phone.fill")
            }

            // Tab 3: Settings
            NavigationStack {
                Form {
                    if let profile = store.userProfile {
                        Section("هەژمارەکەم") {
                            HStack {
                                Text("ناو")
                                Spacer()
                                Text(profile.displayName).foregroundStyle(.secondary)
                            }
                            HStack {
                                Text("ئیمەیڵ")
                                Spacer()
                                Text(profile.email).foregroundStyle(.secondary)
                            }
                            HStack {
                                Text("کۆدی بانگهێشت")
                                Spacer()
                                Text(profile.inviteCode).bold().foregroundStyle(.blue)
                            }
                        }
                    }

                    Section("ئاگادارکەرەوەی فلاش") {
                        Toggle("کارکردنی فلاش لە کاتی سامت", isOn: $store.flashOnSilent)
                        Picker("شێوازی فلاش", selection: $store.flashPatternRaw) {
                            ForEach(FlashPattern.allCases) { pattern in
                                Text(pattern.labelKu).tag(pattern.rawValue)
                            }
                        }
                    }

                    Section {
                        Button(role: .destructive) {
                            store.signOut()
                        } label: {
                            Text("چوونەدەرەوە لە هەژمار")
                        }
                    }
                }
                .navigationTitle("ڕێکخستنەکان")
            }
            .tabItem {
                Label("ڕێکخستنەکان", systemImage: "gearshape.fill")
            }

            // Tab 4: Verified Admin Dashboard (ONLY visible for rahand.plus1@gmail.com)
            if store.isAdmin {
                AdminDashboardView()
                    .tabItem {
                        Label("ئەدمین", systemImage: "shield.checkered")
                    }
            }
        }
        .sheet(isPresented: $showInviteSheet) {
            NavigationStack {
                Form {
                    Section("زیادکردنی هاوڕێ بە کۆد") {
                        TextField("بۆ نموونە: RC8A2F1B", text: $inviteCodeInput)
                            .textInputAutocapitalization(.characters)
                    }
                    if let code = store.userProfile?.inviteCode {
                        Section("کۆدی تۆ") {
                            Text(code).font(.title3.bold()).foregroundStyle(.blue)
                        }
                    }
                }
                .navigationTitle("گفتوگۆی نوێ")
                .toolbar {
                    ToolbarItem(placement: .cancellationAction) {
                        Button("پاشگەزبوونەوە") { showInviteSheet = false }
                    }
                    ToolbarItem(placement: .confirmationAction) {
                        Button("دەستپێکردن") {
                            Task {
                                _ = await store.startChatByInviteCode(inviteCodeInput)
                                inviteCodeInput = ""
                                showInviteSheet = false
                            }
                        }
                    }
                }
            }
        }
    }
}
