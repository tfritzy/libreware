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

    private static func dayList(_ days: Set<Int>) -> String {
        orderedWeekdays.filter(days.contains).map(shortWeekday).joined(separator: L.t("list_separator"))
    }

    static func days(_ days: Set<Int>) -> String {
        switch days {
        case []: return L.t("days_once")
        case Set(1...7): return L.t("days_every_day")
        case [2, 3, 4, 5, 6]: return L.t("days_weekdays")
        case [1, 7]: return L.t("days_weekends")
        default: return dayList(days)
        }
    }

    static func interval(_ minutes: Int) -> String {
        if minutes < 60 { return L.t("interval_min", minutes) }
        if minutes % 60 == 0 { return L.plural("interval_hours", minutes / 60) }
        return L.t("interval_h_min", minutes / 60, minutes % 60)
    }

    /// "every 45 min" / "every hour", for use inside sentences.
    static func everyInterval(_ minutes: Int) -> String {
        minutes == 60 ? L.t("every_hour") : L.t("every_interval", interval(minutes))
    }

    static func minutes(_ m: Int) -> String { L.t("interval_min", m) }

    /// "Weekdays · every 30 min until 5:00 PM"
    static func summary(_ alarm: RepeatAlarm, now: Date = Date()) -> String {
        var dayText = days(alarm.days)
        if alarm.isOneTime, let next = alarm.nextRing(after: now) {
            let cal = Calendar.current
            if cal.isDateInToday(next.seriesStart) {
                dayText = L.t("today")
            } else if cal.isDateInTomorrow(next.seriesStart) {
                dayText = L.t("tomorrow")
            } else {
                dayText = next.seriesStart.formatted(.dateTime.weekday(.abbreviated).month(.abbreviated).day())
            }
        }
        guard alarm.intervalEnabled else { return dayText }
        return L.t("schedule_interval", dayText, everyInterval(alarm.intervalMinutes),
                   time(hour: alarm.endHour, minute: alarm.endMinute))
    }

    private static func components(from: Date, to: Date) -> (Int, Int, Int) {
        let total = max(0, Int((to.timeIntervalSince(from) + 59) / 60))
        return (total / 1440, (total / 60) % 24, total % 60)
    }

    /// "6 h 12 min"
    static func shortDuration(from: Date, to: Date) -> String {
        let (d, h, m) = components(from: from, to: to)
        if d == 0 && h == 0 && m == 0 { return L.t("dur_less_than_minute") }
        var parts: [String] = []
        if d > 0 { parts.append(L.t("dur_days", d)) }
        if h > 0 { parts.append(L.t("dur_hours", h)) }
        if m > 0 { parts.append(L.t("dur_minutes", m)) }
        return parts.joined(separator: " ")
    }

    /// "Alarm set for 6 hours and 12 minutes from now."
    static func alarmSetMessage(from: Date, to: Date) -> String {
        let (d, h, m) = components(from: from, to: to)
        var parts: [String] = []
        if d > 0 { parts.append(L.plural("n_days", d)) }
        if h > 0 { parts.append(L.plural("n_hours", h)) }
        if m > 0 { parts.append(L.plural("n_minutes", m)) }
        switch parts.count {
        case 0: return L.t("alarm_set_soon")
        case 1: return L.t("alarm_set", parts[0])
        case 2: return L.t("alarm_set", L.t("join_two", parts[0], parts[1]))
        default: return L.t("alarm_set", L.t("join_three", parts[0], parts[1], parts[2]))
        }
    }

    /// One sentence describing exactly what an alarm does, e.g.
    /// "Rings at 9:00, then every 45 min until 17:00, on weekdays."
    static func describe(_ alarm: RepeatAlarm) -> String {
        let start = time(hour: alarm.hour, minute: alarm.minute)
        let dayPhrase: String? = switch alarm.days {
        case []: nil
        case Set(1...7): L.t("phrase_every_day")
        case [2, 3, 4, 5, 6]: L.t("phrase_weekdays")
        case [1, 7]: L.t("phrase_weekends")
        default: L.t("phrase_days", dayList(alarm.days))
        }
        let text: String
        if !alarm.intervalEnabled {
            text = dayPhrase.map { L.t("desc_days", start, $0) } ?? L.t("desc_once", start)
        } else {
            let every = everyInterval(alarm.intervalMinutes)
            let end = time(hour: alarm.endHour, minute: alarm.endMinute)
            text = dayPhrase.map { L.t("desc_interval_days", start, every, end, $0) }
                ?? L.t("desc_interval_once", start, every, end)
        }
        // A sentence ending on an abbreviated day ("Mo., Do.") shouldn't get a second full stop.
        return text.replacingOccurrences(of: "..", with: ".")
    }
}
