import Foundation

enum Format {
    static func time(_ date: Date) -> String {
        date.formatted(date: .omitted, time: .shortened)
    }

    static func dayName(_ date: Date, now: Date = Date(), calendar: Calendar = .current) -> String {
        if calendar.isDate(date, inSameDayAs: now) { return L.t("today") }
        if let yesterday = calendar.date(byAdding: .day, value: -1, to: now), calendar.isDate(date, inSameDayAs: yesterday) {
            return L.t("yesterday")
        }
        let sameYear = calendar.component(.year, from: date) == calendar.component(.year, from: now)
        return sameYear
            ? date.formatted(.dateTime.weekday(.abbreviated).month(.abbreviated).day())
            : date.formatted(.dateTime.weekday(.abbreviated).month(.abbreviated).day().year())
    }

    static func dayAndTime(_ date: Date, now: Date = Date()) -> String {
        L.t("day_at_time", dayName(date, now: now), time(date))
    }

    static func weekday(_ date: Date) -> String {
        date.formatted(.dateTime.weekday(.abbreviated))
    }

    static func duration(_ seconds: TimeInterval) -> String {
        let totalMinutes = max(0, Int(seconds / 60))
        let hours = totalMinutes / 60
        let minutes = totalMinutes % 60
        if hours == 0 { return L.t("dur_minutes", minutes) }
        if minutes == 0 { return L.t("dur_hours", hours) }
        return L.t("dur_hours_minutes", hours, minutes)
    }

    static func clock(_ seconds: TimeInterval) -> String {
        let total = max(0, Int(seconds))
        let h = (total / 3600).formatted(.number.grouping(.never))
        let m = ((total / 60) % 60).formatted(.number.precision(.integerLength(2)))
        let s = (total % 60).formatted(.number.precision(.integerLength(2)))
        return "\(h):\(m):\(s)"
    }

    static func goalHours(_ goalMinutes: Int) -> String {
        duration(TimeInterval(goalMinutes * 60))
    }

    static func planTitle(_ goalMinutes: Int) -> String {
        if let eating = Plans.eatingHours(goalMinutes) {
            return "\((goalMinutes / 60).formatted()):\(eating.formatted())"
        }
        return goalHours(goalMinutes)
    }

    static func planSubtitle(_ goalMinutes: Int) -> String {
        if let eating = Plans.eatingHours(goalMinutes) {
            return L.t("plan_daily", goalMinutes / 60, eating)
        }
        return goalMinutes < 24 * 60 ? L.t("custom") : L.t("plan_extended")
    }
}
