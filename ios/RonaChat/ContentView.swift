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
            if call.status == .ACCEPTED {
                LiveCallView(call: call)
                    .environmentObject(store)
            } else {
                IncomingCallSheet(call: call)
                    .environmentObject(store)
            }
        }
    }
}
