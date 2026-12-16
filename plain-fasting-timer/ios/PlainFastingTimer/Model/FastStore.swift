import Foundation
import Observation

@MainActor
@Observable
final class FastStore {
    private(set) var fasts: [Fast] = []
    var goalMinutes: Int {
        didSet {
            UserDefaults.standard.set(goalMinutes, forKey: Keys.goalMinutes)
            syncNotifications()
        }
    }
    var notifyGoal: Bool {
        didSet {
            UserDefaults.standard.set(notifyGoal, forKey: Keys.notifyGoal)
            syncNotifications()
        }
    }

    var reminderOn: Bool {
        didSet {
            UserDefaults.standard.set(reminderOn, forKey: Keys.reminderOn)
            syncNotifications()
        }
    }
    var reminderMinute: Int {
        didSet {
            UserDefaults.standard.set(reminderMinute, forKey: Keys.reminderMinute)
            syncNotifications()
        }
    }
    var reminderDays: Int {
        didSet {
            UserDefaults.standard.set(reminderDays, forKey: Keys.reminderDays)
            syncNotifications()
        }
    }

    private enum Keys {
        static let goalMinutes = "goalMinutes"
        static let notifyGoal = "notifyGoal"
        static let reminderOn = "reminderOn"
        static let reminderMinute = "reminderMinute"
        static let reminderDays = "reminderDays"
    }

    private let fileURL: URL

    init(fileURL: URL? = nil) {
        let d = UserDefaults.standard
        goalMinutes = d.object(forKey: Keys.goalMinutes) as? Int ?? Plans.defaultGoalMinutes
        notifyGoal = d.object(forKey: Keys.notifyGoal) as? Bool ?? true
        reminderOn = d.object(forKey: Keys.reminderOn) as? Bool ?? false
        reminderMinute = d.object(forKey: Keys.reminderMinute) as? Int ?? Reminder.defaultMinute
        reminderDays = d.object(forKey: Keys.reminderDays) as? Int ?? Reminder.allDays
        self.fileURL = fileURL ?? {
            let dir = FileManager.default.urls(for: .applicationSupportDirectory, in: .userDomainMask)[0]
            try? FileManager.default.createDirectory(at: dir, withIntermediateDirectories: true)
            return dir.appendingPathComponent("fasts.json")
        }()
        load()
    }

    var active: Fast? { FastHistory.active(fasts) }
    var completed: [Fast] { FastHistory.completed(fasts) }

    func fast(id: String) -> Fast? { fasts.first { $0.id == id } }

    @discardableResult
    func start(now: Date = Date()) -> Fast? {
        guard active == nil else { return active }
        let fast = Fast(start: now, goalMinutes: goalMinutes)
        fasts.append(fast)
        persist()
        return fast
    }

    @discardableResult
    func end(now: Date = Date()) -> Fast? {
        guard var fast = active else { return nil }
        fast.end = now
        replace(fast)
        return fast
    }

    func save(_ fast: Fast, now: Date = Date()) -> FastError? {
        if let error = FastRules.validate(fast, others: fasts, now: now) { return error }
        replace(fast)
        return nil
    }

    func setNote(_ note: String) {
        guard var fast = active else { return }
        fast.note = String(note.trimmingCharacters(in: .whitespacesAndNewlines).prefix(Csv.maxNote))
        replace(fast)
    }

    func delete(_ fast: Fast) {
        fasts.removeAll { $0.id == fast.id }
        persist()
    }

    func exportCsv() -> String { Csv.export(fasts) }

    func importCsv(_ text: String, now: Date = Date()) -> Csv.Merge? {
        guard let rows = Csv.parse(text) else { return nil }
        let merge = Csv.merge(existing: fasts, rows: rows, now: now)
        fasts = merge.fasts
        persist()
        return merge
    }

    func syncNotifications() {
        Notifications.sync(
            active: active,
            notify: notifyGoal,
            reminder: reminderOn ? (minute: reminderMinute, days: reminderDays) : nil,
            goalMinutes: goalMinutes
        )
    }

    private func replace(_ fast: Fast) {
        if let i = fasts.firstIndex(where: { $0.id == fast.id }) {
            fasts[i] = fast
        } else {
            fasts.append(fast)
        }
        persist()
    }

    private func load() {
        guard let data = try? Data(contentsOf: fileURL),
              let decoded = try? JSONDecoder().decode([Fast].self, from: data)
        else { return }
        fasts = decoded
    }

    private func persist() {
        if let data = try? JSONEncoder().encode(fasts) {
            try? data.write(to: fileURL, options: .atomic)
        }
        syncNotifications()
    }
}
