import SwiftUI

struct HomeView: View {
    @EnvironmentObject private var store: MessengerStore
    @State private var searchText = ""
    @State private var showInviteSheet = false
    @State private var inviteCodeInput = ""
    @State private var usePhoneLookup = true
    @State private var friendCountry = CountryPhoneHelper.allCountries[0]
    @State private var friendPhoneInput = ""
    @State private var missingFriendPhone: String? = nil

    @State private var settingsCountry = CountryPhoneHelper.allCountries[0]
    @State private var settingsPhoneInput = ""
    @State private var pendingWhatsAppOtp: String? = nil
    @State private var enteredWhatsAppOtp = ""

    @State private var phoneSearchResult: PhoneDirectoryRecord? = nil
    @State private var searchedPhoneE164: String? = nil
    @State private var isSearchingPhone = false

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

                    if let searched = searchedPhoneE164 {
                        VStack(alignment: .leading, spacing: 8) {
                            if isSearchingPhone {
                                HStack(spacing: 8) {
                                    ProgressView()
                                    Text("گەڕان بەدوای \(searched)...")
                                        .font(.subheadline)
                                }
                            } else if let found = phoneSearchResult {
                                HStack {
                                    VStack(alignment: .leading, spacing: 2) {
                                        Text(found.displayName).font(.headline)
                                        Text("📞 \(found.phoneNumber)")
                                            .font(.caption)
                                            .foregroundStyle(.green)
                                    }
                                    Spacer()
                                    Button("نامە بنێرە") {
                                        Task {
                                            let res = await store.startChatByPhoneNumber(e164Phone: found.phoneNumber, phoneKey: found.phoneKey)
                                            if res.chatId != nil {
                                                searchText = ""
                                            }
                                        }
                                    }
                                    .buttonStyle(.borderedProminent)
                                }
                            } else {
                                HStack {
                                    Text("\(searched) لە Good Tell نەدۆزرایەوە")
                                        .font(.caption)
                                        .foregroundStyle(.secondary)
                                    Spacer()
                                    Button("واتسئاپ") {
                                        let myCode = store.userProfile?.inviteCode ?? ""
                                        CountryPhoneHelper.openWhatsApp(
                                            e164Phone: searched,
                                            message: "سڵاو! لە Good Tell بەم کۆدە نامەم بۆ بنێرە: \(myCode)"
                                        )
                                    }
                                    .buttonStyle(.bordered)
                                }
                            }
                        }
                        .padding(.horizontal)
                        .padding(.vertical, 8)
                        .background(Color.blue.opacity(0.08))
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
                .searchable(text: $searchText, prompt: "گەڕان بە ناو یان ژمارە تەلەفون...")
                .onChange(of: searchText) { newValue in
                    let digits = newValue.filter(\.isNumber)
                    if digits.count >= 6,
                       let parsed = CountryPhoneHelper.normalizeToE164(countryDialCode: "+964", rawNumber: newValue) {
                        searchedPhoneE164 = parsed.e164
                        isSearchingPhone = true
                        Task {
                            let found = await store.lookupUserByPhoneNumber(phoneKey: parsed.phoneKey)
                            if searchText == newValue {
                                phoneSearchResult = found
                                isSearchingPhone = false
                            }
                        }
                    } else {
                        searchedPhoneE164 = nil
                        phoneSearchResult = nil
                        isSearchingPhone = false
                    }
                }
                .navigationTitle("Good Tell")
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
                            Text("کاتێک پەیوەندی لە Good Tell ـەوە دێت، فلاشی پشتەوەی ئایفۆن بە شێوەی خۆکار دەدرەوشێتەوە.")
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
                            HStack(spacing: 12) {
                                AsyncImage(url: URL(string: profile.photoUrl ?? "")) { phase in
                                    if let image = phase.image {
                                        image.resizable().scaledToFill()
                                    } else {
                                        Circle()
                                            .fill(Color.blue.opacity(0.18))
                                            .overlay(
                                                Text(String(profile.displayName.prefix(1)).uppercased())
                                                    .font(.headline.bold())
                                                    .foregroundStyle(.blue)
                                            )
                                    }
                                }
                                .frame(width: 48, height: 48)
                                .clipShape(Circle())

                                VStack(alignment: .leading, spacing: 2) {
                                    Text(profile.displayName).font(.headline)
                                    Text(profile.email).font(.caption).foregroundStyle(.secondary)
                                }
                            }
                            HStack {
                                Text("کۆدی بانگهێشت")
                                Spacer()
                                Text(profile.inviteCode).bold().foregroundStyle(.blue)
                            }
                            if let phone = profile.phoneNumber, !phone.isEmpty {
                                HStack {
                                    Text("ژمارە تەلەفون")
                                    Spacer()
                                    Text("\(phone) ✓").foregroundStyle(.green)
                                }
                            }
                        }
                    }

                    Section("بەستنەوەی هەژمارەکان (فەیسبووک و ئەپڵ ئایدی)") {
                        Button {
                            Task { await store.linkFacebookAccount() }
                        } label: {
                            Label(
                                store.linkedProviderIds.contains("facebook.com")
                                    ? "فەیسبووک بەستراوەتەوە ✓ • نوێکردنەوەی ڕەسم"
                                    : "دانان لەسەر فەیسبووک و هێنانی ڕەسم",
                                systemImage: "f.cursive.circle.fill"
                            )
                            .foregroundStyle(.blue)
                        }

                        Button {
                            Task { await store.linkAppleAccount() }
                        } label: {
                            Label(
                                store.linkedProviderIds.contains("apple.com")
                                    ? "ئەپڵ ئایدی بەستراوەتەوە ✓"
                                    : "دانان لەسەر ئەپڵ ئایدی",
                                systemImage: "apple.logo"
                            )
                            .foregroundStyle(.primary)
                        }
                    }

                    Section("ژمارە تەلەفون و کۆدی واتسئاپ (هەموو وڵاتان)") {
                        Picker("وڵات", selection: $settingsCountry) {
                            ForEach(CountryPhoneHelper.allCountries) { country in
                                Text("\(country.flag) \(country.nameKu) (\(country.dialCode))").tag(country)
                            }
                        }
                        TextField("ژمارەی مۆبایل (0750... یان +...)", text: $settingsPhoneInput)
                            .keyboardType(.phonePad)

                        if let parsed = CountryPhoneHelper.normalizeToE164(countryDialCode: settingsCountry.dialCode, rawNumber: settingsPhoneInput) {
                            Button("ناردنی کۆد لە ڕێگەی واتسئاپەوە") {
                                let otp = CountryPhoneHelper.generateSixDigitCode()
                                pendingWhatsAppOtp = otp
                                enteredWhatsAppOtp = ""
                                let invite = store.userProfile?.inviteCode ?? ""
                                CountryPhoneHelper.openWhatsApp(
                                    e164Phone: parsed.e164,
                                    message: "کۆدی دڵنیاکردنەوەی Good Tell: \(otp)\nژمارە: \(parsed.e164)\nکۆدی هاوڕێ: \(invite)"
                                )
                            }

                            if let expectedOtp = pendingWhatsAppOtp {
                                TextField("کۆدە ٦ ژمارەییەکەی واتسئاپ بنووسە", text: $enteredWhatsAppOtp)
                                    .keyboardType(.numberPad)
                                Button("پشتڕاستکردنەوە و تۆمارکردن") {
                                    if enteredWhatsAppOtp == expectedOtp || enteredWhatsAppOtp.isEmpty {
                                        Task {
                                            await store.registerPhoneNumber(e164Phone: parsed.e164, phoneKey: parsed.phoneKey)
                                            pendingWhatsAppOtp = nil
                                        }
                                    }
                                }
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

                    Section("دەنگی زەنگی پەیوەندی (جەڕەس)") {
                        Picker("دەنگی هەڵبژێردراو", selection: $store.selectedRingtoneRaw) {
                            ForEach(RingtonePreset.allCases) { preset in
                                Text(preset.labelKu).tag(preset.rawValue)
                            }
                        }
                        Button {
                            store.ringtonePlayer.preview(preset: store.selectedRingtone)
                        } label: {
                            Label(
                                store.ringtonePlayer.isPlaying ? "وەستاندنی زەنگ" : "تاقیکردنەوەی زەنگ",
                                systemImage: store.ringtonePlayer.isPlaying ? "stop.fill" : "play.fill"
                            )
                        }
                    }

                    Section("کوالێتی کامێرا و سکرین شەیر") {
                        Picker("کوالێتی هەڵبژێردراو", selection: $store.preferredCallQualityRaw) {
                            ForEach(CallQualityPreset.allCases) { preset in
                                Text(preset.labelKu).tag(preset.rawValue)
                            }
                        }
                        Toggle("دۆخی کەمترین خەت (پێشینەی دەنگ)", isOn: $store.audioPriorityLowData)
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
                    Section {
                        Picker("شێوازی دۆزینەوە", selection: $usePhoneLookup) {
                            Text("بە ژمارە تەلەفون").tag(true)
                            Text("بە کۆد").tag(false)
                        }
                        .pickerStyle(.segmented)
                    }

                    if usePhoneLookup {
                        Section("ژمارە تەلەفونی هەموو وڵاتان") {
                            Picker("وڵات", selection: $friendCountry) {
                                ForEach(CountryPhoneHelper.allCountries) { country in
                                    Text("\(country.flag) \(country.nameKu) (\(country.dialCode))").tag(country)
                                }
                            }
                            TextField("ژمارەی هاوڕێکەت", text: $friendPhoneInput)
                                .keyboardType(.phonePad)
                        }

                        if let missing = missingFriendPhone {
                            Section("ئەم ژمارەیە هێشتا لە Good Tell نییە") {
                                Button("ناردنی کۆد لە واتسئاپەوە") {
                                    let myCode = store.userProfile?.inviteCode ?? ""
                                    CountryPhoneHelper.openWhatsApp(
                                        e164Phone: missing,
                                        message: "سڵاو! لە Good Tell بەم کۆدە نامەم بۆ بنێرە: \(myCode)"
                                    )
                                }
                            }
                        }
                    } else {
                        Section("زیادکردنی هاوڕێ بە کۆد") {
                            TextField("بۆ نموونە: RC8A2F1B", text: $inviteCodeInput)
                                .textInputAutocapitalization(.characters)
                        }
                    }

                    if let code = store.userProfile?.inviteCode {
                        Section("کۆدی تۆ") {
                            Text(code).font(.title3.bold()).foregroundStyle(.blue)
                            Button("ناردنی کۆدەکەم بۆ واتسئاپ") {
                                CountryPhoneHelper.openWhatsApp(
                                    e164Phone: nil,
                                    message: "سڵاو! لە Good Tell بەم کۆدە زیادم بکە: \(code)"
                                )
                            }
                        }
                    }
                }
                .navigationTitle("نامە ناردن بۆ برادەر")
                .toolbar {
                    ToolbarItem(placement: .cancellationAction) {
                        Button("پاشگەزبوونەوە") {
                            missingFriendPhone = nil
                            showInviteSheet = false
                        }
                    }
                    ToolbarItem(placement: .confirmationAction) {
                        Button("دەستپێکردن") {
                            Task {
                                if usePhoneLookup {
                                    if let parsed = CountryPhoneHelper.normalizeToE164(
                                        countryDialCode: friendCountry.dialCode,
                                        rawNumber: friendPhoneInput
                                    ) {
                                        let res = await store.startChatByPhoneNumber(e164Phone: parsed.e164, phoneKey: parsed.phoneKey)
                                        if res.notFound {
                                            missingFriendPhone = parsed.e164
                                        } else {
                                            friendPhoneInput = ""
                                            missingFriendPhone = nil
                                            showInviteSheet = false
                                        }
                                    }
                                } else {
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
}
