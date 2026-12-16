import Foundation
import UserNotifications

enum Notifications {
    static let goalId = "goal"
    static let reminderPrefix = "reminder-"
    static let goalCategory = "goal"
    static let reminderCategory = "reminder"
    static let endAction = "end_fast"
    static let startAction = "start_fast"

    static func registerCategories() {
        let end = UNNotificationAction(identifier: endAction, title: L.t("end_fast"))
        let start = UNNotificationAction(identifier: startAction, title: L.t("start_fast"))
        UNUserNotificationCenter.current().setNotificationCategories([
            UNNotificationCategory(identifier: goalCategory, actions: [end], intentIdentifiers: []),
            UNNotificationCategory(identifier: reminderCategory, actions: [start], intentIdentifiers: []),
        ])
    }

    static func requestPermission() async -> Bool {
        (try? await UNUserNotificationCenter.current().requestAuthorization(options: [.alert, .sound])) ?? false
    }

    static func isDenied() async -> Bool {
        await UNUserNotificationCenter.current().notificationSettings().authorizationStatus == .denied
    }

    static func sync(active: Fast?, notify: Bool, reminder: (minute: Int, days: Int)?, goalMinutes: Int, now: Date = Date()) {
        let center = UNUserNotificationCenter.current()
        let reminderIds = (1...7).map { reminderPrefix + "\($0)" }
        center.removePendingNotificationRequests(withIdentifiers: [goalId] + reminderIds)

        if notify, let fast = active, fast.goalAt > now {
            let content = UNMutableNotificationContent()
            content.title = L.t("notif_goal_title", Format.goalHours(fast.goalMinutes))
            content.body = L.t("notif_goal_body")
            content.sound = .default
            content.categoryIdentifier = goalCategory
            let trigger = UNTimeIntervalNotificationTrigger(timeInterval: fast.goalAt.timeIntervalSince(now), repeats: false)
            center.add(UNNotificationRequest(identifier: goalId, content: content, trigger: trigger))
        }

        guard let reminder, active == nil else { return }
        for weekday in 1...7 where Reminder.includes(reminder.days, weekday: weekday) {
            let content = UNMutableNotificationContent()
            content.title = L.t("notif_reminder_title")
            content.body = L.t("notif_reminder_body", Format.goalHours(goalMinutes))
            content.sound = .default
            content.categoryIdentifier = reminderCategory
            var when = DateComponents()
            when.weekday = weekday
            when.hour = reminder.minute / 60
            when.minute = reminder.minute % 60
            let trigger = UNCalendarNotificationTrigger(dateMatching: when, repeats: true)
            center.add(UNNotificationRequest(identifier: reminderPrefix + "\(weekday)", content: content, trigger: trigger))
        }
    }
}
