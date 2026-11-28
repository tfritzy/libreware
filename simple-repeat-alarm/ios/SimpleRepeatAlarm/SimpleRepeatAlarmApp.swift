import SwiftUI

@main
struct SimpleRepeatAlarmApp: App {
    @State private var store = AlarmStore()
    @Environment(\.scenePhase) private var scenePhase

    var body: some Scene {
        WindowGroup {
            RootView()
                .environment(store)
                .tint(Brand.accent)
                .task { await store.observe() }
                .onChange(of: scenePhase) { _, phase in
                    if phase == .active {
                        Task { await store.reconcile() }
                    }
                }
        }
    }
}

struct RootView: View {
    @Environment(AlarmStore.self) private var store
    @AppStorage("setupSkipped") private var setupSkipped = false

    var body: some View {
        if store.isAuthorized || setupSkipped {
            AlarmListView()
        } else {
            SetupView(onSkip: { setupSkipped = true })
        }
    }
}
