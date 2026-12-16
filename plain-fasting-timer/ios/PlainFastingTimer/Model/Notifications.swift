import Foundation
import UserNotifications

enum Notifications {
    private static let goalId = "goal"

    static func requestPermission() async -> Bool {
        (try? await UNUserNotificationCenter.current().requestAuthorization(options: [.alert, .sound])) ?? false
    }

    static func isDenied() async -> Bool {
        await UNUserNotificationCenter.current().notificationSettings().authorizationStatus == .denied
    }

    static func sync(active: Fast?, notify: Bool, now: Date = Date()) {
        let center = UNUserNotificationCenter.current()
        center.removePendingNotificationRequests(withIdentifiers: [goalId])
        guard notify, let fast = active, fast.goalAt > now else { return }
        let content = UNMutableNotificationContent()
        content.title = L.t("notif_goal_title", Format.goalHours(fast.goalMinutes))
        content.body = L.t("notif_goal_body")
        content.sound = .default
        let trigger = UNTimeIntervalNotificationTrigger(timeInterval: fast.goalAt.timeIntervalSince(now), repeats: false)
        center.add(UNNotificationRequest(identifier: goalId, content: content, trigger: trigger))
    }
}
