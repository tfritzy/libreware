import Foundation

enum Csv {
    static let header = "start,end,goal_minutes"

    struct Row: Equatable {
        var start: Date
        var end: Date?
        var goalMinutes: Int
    }

    struct Merge {
        var fasts: [Fast]
        var added: Int
        var skipped: Int
    }

    private static func formatter(_ zone: TimeZone) -> ISO8601DateFormatter {
        let f = ISO8601DateFormatter()
        f.formatOptions = [.withInternetDateTime]
        f.timeZone = zone
        return f
    }

    static func export(_ fasts: [Fast], zone: TimeZone = .current) -> String {
        let f = formatter(zone)
        var out = header + "\n"
        for fast in fasts.sorted(by: { $0.start < $1.start }) {
            out += f.string(from: fast.start) + ","
            out += (fast.end.map { f.string(from: $0) } ?? "") + ","
            out += "\(fast.goalMinutes)\n"
        }
        return out
    }

    static func parse(_ text: String) -> [Row]? {
        let lines = text
            .replacingOccurrences(of: "\r", with: "")
            .split(separator: "\n", omittingEmptySubsequences: false)
            .map { $0.trimmingCharacters(in: .whitespaces).replacingOccurrences(of: "\u{FEFF}", with: "") }
            .filter { !$0.isEmpty }
        guard let first = lines.first, first.lowercased() == header else { return nil }
        let f = formatter(.current)
        var rows: [Row] = []
        for line in lines.dropFirst() {
            let cells = line.split(separator: ",", omittingEmptySubsequences: false).map { $0.trimmingCharacters(in: .whitespaces) }
            guard cells.count == 3, let start = f.date(from: cells[0]) else { return nil }
            var end: Date?
            if !cells[1].isEmpty {
                guard let e = f.date(from: cells[1]) else { return nil }
                end = e
            }
            guard let goal = Int(cells[2]), (Plans.minHours * 60...Plans.maxHours * 60).contains(goal) else { return nil }
            rows.append(Row(start: start, end: end, goalMinutes: goal))
        }
        return rows
    }

    static func merge(existing: [Fast], rows: [Row], now: Date, newId: () -> String = { UUID().uuidString }) -> Merge {
        var result = existing
        var added = 0
        var skipped = 0
        for row in rows.sorted(by: { $0.start < $1.start }) {
            let fast = Fast(id: newId(), start: row.start, end: row.end, goalMinutes: row.goalMinutes)
            let duplicate = result.contains { $0.start == fast.start && $0.end == fast.end }
            if duplicate || FastRules.validate(fast, others: result, now: now) != nil {
                skipped += 1
            } else {
                result.append(fast)
                added += 1
            }
        }
        return Merge(fasts: result, added: added, skipped: skipped)
    }
}
