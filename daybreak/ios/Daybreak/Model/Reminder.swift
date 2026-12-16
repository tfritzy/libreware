import Foundation

enum Reminder {
    static let allDays = 0b1111111
    static let defaultMinute = 20 * 60

    static func bit(_ weekday: Int) -> Int { 1 << ((weekday + 5) % 7) }

    static func includes(_ days: Int, weekday: Int) -> Bool { days & bit(weekday) != 0 }

    static func toggle(_ days: Int, weekday: Int) -> Int { days ^ bit(weekday) }

    static func orderedWeekdays(_ calendar: Calendar = .current) -> [Int] {
        (0..<7).map { (calendar.firstWeekday - 1 + $0) % 7 + 1 }
    }

    static func next(after now: Date, minuteOfDay: Int, days: Int, calendar: Calendar = .current) -> Date? {
        guard days & allDays != 0 else { return nil }
        let today = calendar.startOfDay(for: now)
        for offset in 0...7 {
            guard let date = calendar.date(byAdding: .day, value: offset, to: today),
                  includes(days, weekday: calendar.component(.weekday, from: date)),
                  let at = calendar.date(bySettingHour: minuteOfDay / 60, minute: minuteOfDay % 60, second: 0, of: date),
                  at > now
            else { continue }
            return at
        }
        return nil
    }
}
