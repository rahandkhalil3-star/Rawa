import SwiftUI

struct ContentView: View {
    @EnvironmentObject private var store: MessengerStore

    var body: some View {
        ZStack {
            if store.currentUser == nil {
                AuthView()
            } else {
                HomeView()
            }
        }
        .fullScreenCover(item: $store.activeCall) { call in
            IncomingCallSheet(call: call)
                .environmentObject(store)
        }
    }
}
