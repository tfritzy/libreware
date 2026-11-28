import Foundation

enum Format {
    private static let timeFormatter: DateFormatter = {
        let f = DateFormatter()
        f.locale = .autoupdatingCurrent
        f.setLocalizedDateFormatFromTemplate("jmm")
        return f
    }()

    static var uses24Hour: Bool { !(timeFormatter.dateFormat ?? "").contains("a") }

    static func date(hour: Int, minute: Int) -> Date {
        Calendar.current.date(bySettingHour: hour, minute: minute, second: 0, of: Date()) ?? Date()
    }

    /// "7:30 AM" / "19:30"
    static func time(hour: Int, minute: Int) -> String {
        timeFormatter.string(from: date(hour: hour, minute: minute))
    }

    /// ("7:30", "AM") — period is nil in 24-hour locales.
    static func timeParts(hour: Int, minute: Int) -> (String, String?) {
        if uses24Hour { return (time(hour: hour, minute: minute), nil) }
        let h = hour % 12 == 0 ? 12 : hour % 12
        let period = hour < 12 ? timeFormatter.amSymbol : timeFormatter.pmSymbol
        return (String(format: "%d:%02d", h, minute), period)
    }

    static func time(_ ring: RingTime) -> String { time(hour: ring.hour, minute: ring.minute) }

    /// Calendar weekdays (1 = Sunday) in the user's preferred order.
    static var orderedWeekdays: [Int] {
        let first = Calendar.current.firstWeekday
        return (0..<7).map { ((first - 1 + $0) % 7) + 1 }
    }

    static func shortWeekday(_ weekday: Int) -> String {
        Calendar.current.shortWeekdaySymbols[weekday - 1]
    }

    static func narrowWeekday(_ weekday: Int) -> String {
        Calendar.current.veryShortWeekdaySymbols[weekday - 1]
    }

    static func days(_ days: Set<Int>) -> String {
        switch days {
        case []: return "Once"
        case Set(1...7): return "Every day"
        case [2, 3, 4, 5, 6]: return "Weekdays"
        case [1, 7]: return "Weekends"
        default: return orderedWeekdays.filter(days.contains).map(shortWeekday).joined(separator: ", ")
        }
    }

    static func interval(_ minutes: Int) -> String {
        if minutes < 60 { return "\(minutes) min" }
        if minutes % 60 == 0 { return minutes == 60 ? "1 hour" : "\(minutes / 60) hours" }
        return "\(minutes / 60) h \(minutes % 60) min"
    }

    /// "Weekdays · every 30 min until 5:00 PM"
    static func summary(_ alarm: RepeatAlarm, now: Date = Date()) -> String {
        var dayText = days(alarm.days)
        if alarm.isOneTime, let next = alarm.nextRing(after: now) {
            let cal = Calendar.current
            if cal.isDateInToday(next.seriesStart) {
                dayText = "Today"
            } else if cal.isDateInTomorrow(next.seriesStart) {
                dayText = "Tomorrow"
            } else {
                dayText = next.seriesStart.formatted(.dateTime.weekday(.abbreviated).month(.abbreviated).day())
            }
        }
        guard alarm.intervalEnabled else { return dayText }
        return "\(dayText) · every \(interval(alarm.intervalMinutes)) until \(time(hour: alarm.endHour, minute: alarm.endMinute))"
    }

    private static func components(from: Date, to: Date) -> (Int, Int, Int) {
        let total = max(0, Int((to.timeIntervalSince(from) + 59) / 60))
        return (total / 1440, (total / 60) % 24, total % 60)
    }

    /// "6 h 12 min"
    static func shortDuration(from: Date, to: Date) -> String {
        let (d, h, m) = components(from: from, to: to)
        if d == 0 && h == 0 && m == 0 { return "less than 1 min" }
        var parts: [String] = []
        if d > 0 { parts.append("\(d) d") }
        if h > 0 { parts.append("\(h) h") }
        if m > 0 { parts.append("\(m) min") }
        return parts.joined(separator: " ")
    }

    /// "6 hours and 12 minutes"
    static func longDuration(from: Date, to: Date) -> String {
        let (d, h, m) = components(from: from, to: to)
        func unit(_ n: Int, _ s: String) -> String { "\(n) \(s)\(n == 1 ? "" : "s")" }
        var parts: [String] = []
        if d > 0 { parts.append(unit(d, "day")) }
        if h > 0 { parts.append(unit(h, "hour")) }
        if m > 0 { parts.append(unit(m, "minute")) }
        switch parts.count {
        case 0: return "less than 1 minute"
        case 1: return parts[0]
        case 2: return "\(parts[0]) and \(parts[1])"
        default: return "\(parts[0]), \(parts[1]) and \(parts[2])"
        }
    }

    /// One sentence describing exactly what an alarm does, e.g.
    /// "Rings at 9:00, then every 45 min until 17:00, on weekdays."
    static func describe(_ alarm: RepeatAlarm) -> String {
        let start = time(hour: alarm.hour, minute: alarm.minute)
        var text = alarm.isOneTime && !alarm.intervalEnabled ? "Rings once at \(start)" : "Rings at \(start)"
        if alarm.intervalEnabled {
            text += ", then every \(interval(alarm.intervalMinutes)) until \(time(hour: alarm.endHour, minute: alarm.endMinute))"
        }
        switch alarm.days {
        case []: text += alarm.intervalEnabled ? ", one day only" : ""
        case Set(1...7): text += ", every day"
        case [2, 3, 4, 5, 6]: text += ", on weekdays"
        case [1, 7]: text += ", on weekends"
        default: text += ", on " + orderedWeekdays.filter(alarm.days.contains).map(shortWeekday).joined(separator: ", ")
        }
        return text + "."
    }
}
