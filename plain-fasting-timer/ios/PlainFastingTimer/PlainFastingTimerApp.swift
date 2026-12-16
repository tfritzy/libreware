import SwiftUI
import UserNotifications

@MainActor
final class AppDelegate: NSObject, UIApplicationDelegate, UNUserNotificationCenterDelegate {
    let store: FastStore
    let weights: WeightStore

    override init() {
        if ProcessInfo.processInfo.arguments.contains("-resetForUITests") {
            let dir = FileManager.default.urls(for: .applicationSupportDirectory, in: .userDomainMask)[0]
            for name in ["fasts.json", "weights.json"] {
                try? FileManager.default.removeItem(at: dir.appendingPathComponent(name))
            }
            if let id = Bundle.main.bundleIdentifier {
                UserDefaults.standard.removePersistentDomain(forName: id)
            }
        }
        store = FastStore()
        weights = WeightStore()
        super.init()
    }

    func application(_ application: UIApplication, didFinishLaunchingWithOptions launchOptions: [UIApplication.LaunchOptionsKey: Any]? = nil) -> Bool {
        UNUserNotificationCenter.current().delegate = self
        Notifications.registerCategories()
        return true
    }

    nonisolated func userNotificationCenter(
        _ center: UNUserNotificationCenter,
        willPresent notification: UNNotification
    ) async -> UNNotificationPresentationOptions {
        [.banner, .sound]
    }

    nonisolated func userNotificationCenter(_ center: UNUserNotificationCenter, didReceive response: UNNotificationResponse) async {
        let action = response.actionIdentifier
        await MainActor.run {
            switch action {
            case Notifications.endAction: store.end()
            case Notifications.startAction: store.start()
            default: break
            }
        }
    }
}

@main
struct PlainFastingTimerApp: App {
    @UIApplicationDelegateAdaptor(AppDelegate.self) private var appDelegate

    var body: some Scene {
        WindowGroup {
            RootView()
                .environment(appDelegate.store)
                .environment(appDelegate.weights)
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

            NavigationStack {
                WeightView()
                    .toolbar { settingsButton }
            }
            .tabItem { Label("tab_weight", systemImage: "scalemass") }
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
