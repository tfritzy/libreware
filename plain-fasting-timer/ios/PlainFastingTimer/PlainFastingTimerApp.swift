import SwiftUI

@main
struct PlainFastingTimerApp: App {
    @State private var store = FastStore()

    var body: some Scene {
        WindowGroup {
            RootView()
                .environment(store)
        }
    }
}

struct RootView: View {
    @Environment(FastStore.self) private var store
    @Environment(\.scenePhase) private var scenePhase
    @State private var showSettings = false

    var body: some View {
        TabView {
            NavigationStack {
                TimerView()
                    .toolbar { settingsButton }
            }
            .tabItem { Label("tab_timer", systemImage: "timer") }

            NavigationStack {
                HistoryView()
                    .toolbar { settingsButton }
            }
            .tabItem { Label("tab_history", systemImage: "chart.bar") }
        }
        .sheet(isPresented: $showSettings) {
            NavigationStack { SettingsView() }
        }
        .onChange(of: scenePhase) { _, phase in
            if phase == .active { store.syncNotifications() }
        }
    }

    private var settingsButton: some ToolbarContent {
        ToolbarItem(placement: .topBarTrailing) {
            Button { showSettings = true } label: {
                Label("settings", systemImage: "gearshape")
            }
        }
    }
}
