import Foundation

/// Decides when to ask for an App Store rating: only after regular use (at least
/// `minOpens` opens with an alarm on, over at least `minDays` days). Asks at most once, ever.
enum ReviewPrompt {
    private static let opensKey = "review.opensWithAlarms"
    private static let firstUseKey = "review.firstUse"
    private static let lastAskedKey = "review.lastAsked"
    private static let minOpens = 8
    private static let minDays: TimeInterval = 7

    /// Call when the alarm list appears. Returns true if the review prompt should be shown now.
    static func shouldAsk(hasEnabledAlarm: Bool, now: Date = Date()) -> Bool {
        let d = UserDefaults.standard
        if d.object(forKey: firstUseKey) == nil { d.set(now, forKey: firstUseKey) }
        guard hasEnabledAlarm, d.object(forKey: lastAskedKey) == nil else { return false }
        let opens = d.integer(forKey: opensKey) + 1
        d.set(opens, forKey: opensKey)

        let firstUse = d.object(forKey: firstUseKey) as? Date ?? now
        let day: TimeInterval = 24 * 60 * 60
        guard opens >= minOpens,
              now.timeIntervalSince(firstUse) >= minDays * day
        else { return false }

        d.set(now, forKey: lastAskedKey)
        return true
    }
}
