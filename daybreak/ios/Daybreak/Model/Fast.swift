import Foundation

struct Fast: Codable, Identifiable, Equatable, Hashable {
    var id: String
    var start: Date
    var end: Date?
    var goalMinutes: Int
    var note: String

    init(id: String = UUID().uuidString, start: Date, end: Date? = nil, goalMinutes: Int = Plans.defaultGoalMinutes, note: String = "") {
        self.id = id
        self.start = start
        self.end = end
        self.goalMinutes = goalMinutes
        self.note = note
    }

    init(from decoder: Decoder) throws {
        let c = try decoder.container(keyedBy: CodingKeys.self)
        id = try c.decode(String.self, forKey: .id)
        start = try c.decode(Date.self, forKey: .start)
        end = try c.decodeIfPresent(Date.self, forKey: .end)
        goalMinutes = try c.decode(Int.self, forKey: .goalMinutes)
        note = try c.decodeIfPresent(String.self, forKey: .note) ?? ""
    }

    var isActive: Bool { end == nil }
    var goal: TimeInterval { TimeInterval(goalMinutes * 60) }
    var goalAt: Date { start.addingTimeInterval(goal) }

    func duration(now: Date) -> TimeInterval { max(0, (end ?? now).timeIntervalSince(start)) }
    func reachedGoal(now: Date) -> Bool { duration(now: now) >= goal }
    func progress(now: Date) -> Double { goal <= 0 ? 1 : duration(now: now) / goal }
}

enum FastError: Error, Equatable {
    case endBeforeStart, inFuture, overlaps, tooLong

    var messageKey: String {
        switch self {
        case .endBeforeStart: "err_end_before_start"
        case .inFuture: "err_future"
        case .overlaps: "err_overlap"
        case .tooLong: "err_too_long"
        }
    }
}

enum FastRules {
    static let maxDuration: TimeInterval = 7 * 24 * 3600

    static func validate(_ candidate: Fast, others: [Fast], now: Date) -> FastError? {
        if candidate.start > now { return .inFuture }
        if let end = candidate.end, end > now { return .inFuture }
        if let end = candidate.end, end <= candidate.start { return .endBeforeStart }
        if candidate.duration(now: now) > maxDuration { return .tooLong }
        let candidateEnd = candidate.end ?? .distantFuture
        let overlaps = others.contains { other in
            other.id != candidate.id && other.start < candidateEnd && candidate.start < (other.end ?? .distantFuture)
        }
        return overlaps ? .overlaps : nil
    }
}

struct FastStats: Equatable {
    var completed: Int
    var streak: Int
    var averageRecent: TimeInterval?
    var longest: TimeInterval?
    var goalsMet: Int
}

enum FastHistory {
    static let recentCount = 7

    static func completed(_ fasts: [Fast]) -> [Fast] {
        fasts.filter { !$0.isActive }.sorted { $0.start > $1.start }
    }

    static func active(_ fasts: [Fast]) -> Fast? { fasts.first { $0.isActive } }

    static func recent(_ fasts: [Fast], count: Int = recentCount) -> [Fast] {
        Array(completed(fasts).prefix(count).reversed())
    }

    static func stats(_ fasts: [Fast], now: Date = Date(), calendar: Calendar = .current) -> FastStats {
        let done = completed(fasts)
        let recent = done.prefix(recentCount)
        let epoch = Date(timeIntervalSince1970: 0)
        return FastStats(
            completed: done.count,
            streak: streak(fasts, now: now, calendar: calendar),
            averageRecent: recent.isEmpty ? nil : recent.reduce(0) { $0 + $1.duration(now: epoch) } / Double(recent.count),
            longest: done.map { $0.duration(now: epoch) }.max(),
            goalsMet: done.filter { $0.reachedGoal(now: epoch) }.count
        )
    }

    static func lastEnd(_ fasts: [Fast]) -> Date? { completed(fasts).first?.end }

    static func streak(_ fasts: [Fast], now: Date = Date(), calendar: Calendar = .current) -> Int {
        let epoch = Date(timeIntervalSince1970: 0)
        var days = Set<Date>()
        for fast in completed(fasts) where fast.reachedGoal(now: epoch) {
            guard let end = fast.end else { continue }
            days.formUnion(fastDays(start: fast.start, end: end, calendar: calendar))
        }
        let today = calendar.startOfDay(for: now)
        var day = today
        if !days.contains(day), let yesterday = calendar.date(byAdding: .day, value: -1, to: day) { day = yesterday }
        if !days.contains(day), let running = active(fasts).map({ calendar.startOfDay(for: $0.start) }),
           let yesterday = calendar.date(byAdding: .day, value: -1, to: today), running >= yesterday,
           let before = calendar.date(byAdding: .day, value: -1, to: running) {
            day = before
        }
        var count = 0
        while days.contains(day) {
            count += 1
            guard let previous = calendar.date(byAdding: .day, value: -1, to: day) else { break }
            day = previous
        }
        return count
    }

    private static func fastDays(start: Date, end: Date, calendar: Calendar) -> [Date] {
        var covered: [(day: Date, seconds: TimeInterval)] = []
        var day = calendar.startOfDay(for: start)
        while let next = calendar.date(byAdding: .day, value: 1, to: day) {
            let from = max(start, day)
            if from >= end { break }
            covered.append((day, min(end, next).timeIntervalSince(from)))
            day = next
        }
        guard let most = covered.map(\.seconds).max(), let main = covered.last(where: { $0.seconds == most }) else { return [] }
        return covered.filter { $0.seconds >= 12 * 3600 }.map(\.day) + [main.day]
    }
}

enum Plans {
    static let defaultGoalMinutes = 16 * 60
    static let minHours = 1
    static let maxHours = 120
    static let dailyHours = [12, 14, 16, 18, 20, 23]
    static let longHours = [24, 36, 48, 72]
    static let presetHours = dailyHours + longHours

    static func isPreset(_ goalMinutes: Int) -> Bool {
        goalMinutes % 60 == 0 && presetHours.contains(goalMinutes / 60)
    }

    static func eatingHours(_ goalMinutes: Int) -> Int? {
        guard goalMinutes % 60 == 0 else { return nil }
        let h = goalMinutes / 60
        return (1...23).contains(h) ? 24 - h : nil
    }

    static func ratio(_ goalMinutes: Int) -> String? {
        eatingHours(goalMinutes).map { "\(goalMinutes / 60):\($0)" }
    }

    static func clampHours(_ hours: Int) -> Int { min(max(hours, minHours), maxHours) }
}
