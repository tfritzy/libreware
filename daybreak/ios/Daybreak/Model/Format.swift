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

    static func planInfo(_ goalMinutes: Int) -> PlanInfo? {
        guard goalMinutes % 60 == 0 else { return nil }
        let pair: (Int, String)
        switch goalMinutes / 60 {
        case 12: pair = (1, "plan_about_12")
        case 14: pair = (1, "plan_about_14")
        case 16: pair = (2, "plan_about_16")
        case 18: pair = (2, "plan_about_18")
        case 20: pair = (3, "plan_about_20")
        case 23: pair = (4, "plan_about_23")
        case 24: pair = (4, "plan_about_24")
        case 36: pair = (0, "plan_about_36")
        case 48, 72: pair = (0, "plan_about_long")
        default: return nil
        }
        let level = ["level_occasional", "level_easy", "level_moderate", "level_hard", "level_very_hard"][pair.0]
        return PlanInfo(level: L.t(level), effort: pair.0, about: L.t(pair.1))
    }

    static func weightNumber(_ kg: Double, unit: WeightUnit) -> String {
        WeightLog.round(unit.fromKg(kg)).formatted(.number.precision(.fractionLength(1)))
    }

    static func weight(_ kg: Double, unit: WeightUnit) -> String {
        L.t("weight_value", weightNumber(kg, unit: unit), L.t(unit.labelKey))
    }

    static func weightChange(_ kg: Double, unit: WeightUnit) -> String {
        let rounded = WeightLog.round(unit.fromKg(kg))
        let text = L.t("weight_value", abs(rounded).formatted(.number.precision(.fractionLength(1))), L.t(unit.labelKey))
        if rounded > 0 { return "+" + text }
        if rounded < 0 { return "\u{2212}" + text }
        return text
    }

    static func minuteOfDay(_ minute: Int, calendar: Calendar = .current) -> String {
        let date = calendar.date(bySettingHour: minute / 60, minute: minute % 60, second: 0, of: Date()) ?? Date()
        return time(date)
    }

    static func days(_ days: Int, calendar: Calendar = .current) -> String {
        switch days & Reminder.allDays {
        case Reminder.allDays: return L.t("every_day")
        case 0: return L.t("no_days")
        default:
            return Reminder.orderedWeekdays(calendar)
                .filter { Reminder.includes(days, weekday: $0) }
                .map { calendar.shortStandaloneWeekdaySymbols[$0 - 1] }
                .joined(separator: ", ")
        }
    }
}

struct PlanInfo {
    let level: String
    let effort: Int
    let about: String
}
