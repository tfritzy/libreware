import Foundation

/// A single alarm.
///
/// - `days` empty: one-time alarm (rings at the next occurrence, then turns itself off).
/// - `days` set: repeats weekly (values are `Calendar` weekdays, 1 = Sunday ... 7 = Saturday).
/// - `intervalEnabled`: after the start time, keeps ringing every `intervalMinutes`
///   until the end time (an end time earlier than the start means "past midnight").
struct RepeatAlarm: Identifiable, Codable, Hashable {
    var id = UUID()
    var hour = 7
    var minute = 0
    var days: Set<Int> = []
    var intervalEnabled = false
    var intervalMinutes = 30
    var endHour = 17
    var endMinute = 0
    var label = ""
    var enabled = true
    /// 0 = snooze off.
    var snoozeMinutes = 10
    /// AlarmKit alarm IDs currently scheduled for this alarm.
    var scheduledIDs: [UUID] = []
    /// For one-time alarms: the last ring that was scheduled.
    var oneShotLastRing: Date?
    var createdAt = Date()

    var isOneTime: Bool { days.isEmpty }

    static let intervalOptions = [1, 2, 3, 5, 10, 15, 20, 30, 45, 60, 90, 120, 180, 240, 360, 480, 720]
    static let snoozeOptions = [0, 1, 3, 5, 10, 15, 20, 30]
    /// Each ring is a separate system alarm on iOS, so keep a series to a sensible size.
    static let maxRingsPerSeries = 100

    init() {}

    // Tolerant decoding so future fields never wipe saved alarms.
    init(from decoder: Decoder) throws {
        let c = try decoder.container(keyedBy: CodingKeys.self)
        id = try c.decode(UUID.self, forKey: .id)
        hour = try c.decodeIfPresent(Int.self, forKey: .hour) ?? 7
        minute = try c.decodeIfPresent(Int.self, forKey: .minute) ?? 0
        days = try c.decodeIfPresent(Set<Int>.self, forKey: .days) ?? []
        intervalEnabled = try c.decodeIfPresent(Bool.self, forKey: .intervalEnabled) ?? false
        let interval = try c.decodeIfPresent(Int.self, forKey: .intervalMinutes) ?? 30
        intervalMinutes = max(1, interval)
        endHour = try c.decodeIfPresent(Int.self, forKey: .endHour) ?? 17
        endMinute = try c.decodeIfPresent(Int.self, forKey: .endMinute) ?? 0
        label = try c.decodeIfPresent(String.self, forKey: .label) ?? ""
        enabled = try c.decodeIfPresent(Bool.self, forKey: .enabled) ?? true
        snoozeMinutes = try c.decodeIfPresent(Int.self, forKey: .snoozeMinutes) ?? 10
        scheduledIDs = try c.decodeIfPresent([UUID].self, forKey: .scheduledIDs) ?? []
        oneShotLastRing = try c.decodeIfPresent(Date.self, forKey: .oneShotLastRing)
        createdAt = try c.decodeIfPresent(Date.self, forKey: .createdAt) ?? Date()
    }
}
