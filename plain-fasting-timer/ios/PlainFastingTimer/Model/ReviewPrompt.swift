import Foundation

enum ReviewPrompt {
    private static let firstUseKey = "review.firstUse"
    private static let lastAskedKey = "review.lastAsked"
    private static let minFasts = 5
    private static let minDays: TimeInterval = 7

    static func shouldAsk(completedFasts: Int, now: Date = Date()) -> Bool {
        let d = UserDefaults.standard
        if d.object(forKey: firstUseKey) == nil { d.set(now, forKey: firstUseKey) }
        guard d.object(forKey: lastAskedKey) == nil, completedFasts >= minFasts else { return false }
        let firstUse = d.object(forKey: firstUseKey) as? Date ?? now
        guard now.timeIntervalSince(firstUse) >= minDays * 24 * 3600 else { return false }
        d.set(now, forKey: lastAskedKey)
        return true
    }
}
