import Foundation

/// One ring of an alarm; `seriesStart` identifies which day's series it belongs to.
struct Ring: Equatable {
    let date: Date
    let seriesStart: Date
}

/// A ring expressed as a time of day plus how many days after the series start it falls.
struct RingTime: Hashable {
    let hour: Int
    let minute: Int
    let dayOffset: Int
}

extension RepeatAlarm {
    /// All rings of the series that starts on `day` (ignores whether `day` is an active day).
    func series(startingOn day: Date, calendar: Calendar = .current) -> [Date] {
        guard let start = calendar.date(bySettingHour: hour, minute: minute, second: 0, of: day) else { return [] }
        guard intervalEnabled else { return [start] }
        guard var end = calendar.date(bySettingHour: endHour, minute: endMinute, second: 0, of: day) else { return [start] }
        let fullDay = endHour == hour && endMinute == minute
        if end <= start, let next = calendar.date(byAdding: .day, value: 1, to: end) { end = next }

        let step = TimeInterval(max(1, intervalMinutes) * 60)
        var result: [Date] = []
        var t = start
        while fullDay ? t < end : t <= end {
            result.append(t)
            t += step
        }
        return result
    }

    /// The first ring strictly after `now`, or nil if the alarm can never ring.
    func nextRing(after now: Date, calendar: Calendar = .current) -> Ring? {
        let today = calendar.startOfDay(for: now)
        // Start one day back so a series that crosses midnight is still found.
        for offset in -1...8 {
            guard let day = calendar.date(byAdding: .day, value: offset, to: today) else { continue }
            if !days.isEmpty && !days.contains(calendar.component(.weekday, from: day)) { continue }
            let rings = series(startingOn: day, calendar: calendar)
            if let first = rings.first, let next = rings.first(where: { $0 > now }) {
                return Ring(date: next, seriesStart: first)
            }
        }
        return nil
    }

    /// Rings of one series as wall-clock times (independent of any date or DST).
    var ringTimes: [RingTime] {
        var cal = Calendar(identifier: .gregorian)
        cal.timeZone = TimeZone(identifier: "UTC")!
        let ref = cal.date(from: DateComponents(year: 2001, month: 1, day: 1))!
        return series(startingOn: ref, calendar: cal).map { date in
            let c = cal.dateComponents([.day, .hour, .minute], from: date)
            return RingTime(hour: c.hour ?? 0, minute: c.minute ?? 0, dayOffset: (c.day ?? 1) - 1)
        }
    }

    var ringsPerSeries: Int { ringTimes.count }
    var lastRingTime: RingTime? { ringTimes.last }
}
