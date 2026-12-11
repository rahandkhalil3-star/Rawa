import SwiftUI

struct AdminDashboardView: View {
    @EnvironmentObject private var store: MessengerStore
    @State private var selectedSection = 0
    @State private var inspectedChat: ChatThread?

    var body: some View {
        NavigationStack {
            VStack(spacing: 12) {
                HStack(spacing: 12) {
                    StatCard(title: "هەژمارەکان", value: "\(store.adminUsers.count)", color: .blue)
                    StatCard(title: "گفتوگۆکان", value: "\(store.adminChats.count)", color: .teal)
                }
                .padding(.horizontal)

                Picker("بەش", selection: $selectedSection) {
                    Text("گفتوگۆکان").tag(0)
                    Text("ئەکاونتەکان").tag(1)
                }
                .pickerStyle(.segmented)
                .padding(.horizontal)

                if selectedSection == 0 {
                    List(store.adminChats) { chat in
                        Button {
                            store.observeAdminChatMessages(chatId: chat.id)
                            inspectedChat = chat
                        } label: {
                            VStack(alignment: .leading, spacing: 4) {
                                HStack {
                                    Text(chat.title.isEmpty ? (chat.peerName ?? "گفتوگۆ") : chat.title)
                                        .font(.headline)
                                    Spacer()
                                    Text("\(chat.memberUids.count) ئەندام")
                                        .font(.caption2)
                                        .padding(.horizontal, 8)
                                        .padding(.vertical, 3)
                                        .background(Color.blue.opacity(0.12), in: Capsule())
                                }
                                Text(chat.lastMessageText)
                                    .font(.subheadline)
                                    .foregroundStyle(.secondary)
                                    .lineLimit(1)
                            }
                            .padding(.vertical, 4)
                        }
                        .buttonStyle(.plain)
                    }
                    .listStyle(.plain)
                } else {
                    List(store.adminUsers) { user in
                        HStack(spacing: 12) {
                            Circle()
                                .fill(Color.blue.opacity(0.15))
                                .frame(width: 44, height: 44)
                                .overlay(
                                    Text(String(user.displayName.prefix(1)).uppercased())
                                        .font(.headline)
                                        .foregroundStyle(.blue)
                                )
                            VStack(alignment: .leading, spacing: 2) {
                                HStack {
                                    Text(user.displayName).font(.headline)
                                    Text(user.platform.labelKu)
                                        .font(.caption2.bold())
                                        .padding(.horizontal, 8)
                                        .padding(.vertical, 2)
                                        .background(
                                            (user.platform == .IOS ? Color.purple : Color.green).opacity(0.15),
                                            in: Capsule()
                                        )
                                }
                                Text(user.email).font(.caption).foregroundStyle(.secondary)
                                Text("کۆد: \(user.inviteCode)").font(.caption2).foregroundStyle(.tertiary)
                            }
                        }
                        .padding(.vertical, 4)
                    }
                    .listStyle(.plain)
                }
            }
            .navigationTitle("بەشی ئەدمین")
            .sheet(item: $inspectedChat) { chat in
                NavigationStack {
                    List(store.adminMessages) { msg in
                        VStack(alignment: .leading, spacing: 4) {
                            HStack {
                                Text(msg.senderName).font(.caption.bold()).foregroundStyle(.blue)
                                Spacer()
                                if msg.isUltraHd4K {
                                    Text("4K UHD")
                                        .font(.caption2.bold())
                                        .padding(.horizontal, 6)
                                        .padding(.vertical, 2)
                                        .background(Color.orange.opacity(0.2), in: Capsule())
                                }
                            }
                            Text(msg.text).font(.body)
                        }
                    }
                    .navigationTitle(chat.title.isEmpty ? "پشکنینی گفتوگۆ" : chat.title)
                    .navigationBarTitleDisplayMode(.inline)
                }
            }
        }
    }
}

private struct StatCard: View {
    let title: String
    let value: String
    let color: Color

    var body: some View {
        VStack(alignment: .leading, spacing: 4) {
            Text(title).font(.caption).foregroundStyle(.secondary)
            Text(value).font(.title.bold()).foregroundStyle(color)
        }
        .frame(maxWidth: .infinity, alignment: .leading)
        .padding()
        .background(color.opacity(0.1), in: RoundedRectangle(cornerRadius: 16))
    }
}
