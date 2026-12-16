import Foundation

enum CsvFormat {
    static func records(_ text: String) -> [[String]]? {
        var records: [[String]] = []
        var fields: [String] = []
        var field = ""
        var quoted = false
        var wasQuoted = false
        var chars = Array(text)
        if chars.first == "\u{FEFF}" { chars.removeFirst() }

        func endField() {
            fields.append(wasQuoted ? field : field.trimmingCharacters(in: .whitespaces))
            field = ""
            wasQuoted = false
        }

        func endRecord() {
            endField()
            if fields.contains(where: { !$0.isEmpty }) { records.append(fields) }
            fields = []
        }

        var i = 0
        while i < chars.count {
            let c = chars[i]
            if quoted {
                if c == "\"" {
                    if i + 1 < chars.count, chars[i + 1] == "\"" {
                        field.append("\"")
                        i += 1
                    } else {
                        quoted = false
                    }
                } else {
                    field.append(c)
                }
            } else {
                switch c {
                case "\"":
                    guard field.trimmingCharacters(in: .whitespaces).isEmpty, !wasQuoted else { return nil }
                    field = ""
                    quoted = true
                    wasQuoted = true
                case ",":
                    endField()
                case "\r":
                    break
                case "\n", "\r\n":
                    endRecord()
                default:
                    if wasQuoted {
                        guard c.isWhitespace else { return nil }
                    } else {
                        field.append(c)
                    }
                }
            }
            i += 1
        }
        if quoted { return nil }
        endRecord()
        return records
    }

    static func escape(_ value: String) -> String {
        let needsQuotes = value.contains { $0 == "," || $0 == "\"" || $0 == "\n" || $0 == "\r" || $0 == "\r\n" }
            || value != value.trimmingCharacters(in: .whitespaces)
        return needsQuotes ? "\"" + value.replacingOccurrences(of: "\"", with: "\"\"") + "\"" : value
    }

    static func formatter(_ zone: TimeZone) -> ISO8601DateFormatter {
        let f = ISO8601DateFormatter()
        f.formatOptions = [.withInternetDateTime]
        f.timeZone = zone
        return f
    }

    static func header(_ record: [String]) -> String { record.joined(separator: ",").lowercased() }
}

enum Csv {
    static let header = "start,end,goal_minutes,note"
    static let headerV1 = "start,end,goal_minutes"
    static let maxNote = 1000

    struct Row: Equatable {
        var start: Date
        var end: Date?
        var goalMinutes: Int
        var note: String = ""
    }

    struct Merge {
        var fasts: [Fast]
        var added: Int
        var skipped: Int
    }

    static func export(_ fasts: [Fast], zone: TimeZone = .current) -> String {
        let f = CsvFormat.formatter(zone)
        var out = header + "\n"
        for fast in fasts.sorted(by: { $0.start < $1.start }) {
            out += f.string(from: fast.start) + ","
            out += (fast.end.map { f.string(from: $0) } ?? "") + ","
            out += "\(fast.goalMinutes),"
            out += CsvFormat.escape(fast.note) + "\n"
        }
        return out
    }

    static func parse(_ text: String) -> [Row]? {
        guard let records = CsvFormat.records(text), let first = records.first else { return nil }
        let columns: Int
        switch CsvFormat.header(first) {
        case header: columns = 4
        case headerV1: columns = 3
        default: return nil
        }
        let f = CsvFormat.formatter(.current)
        var rows: [Row] = []
        for cells in records.dropFirst() {
            guard cells.count == columns, let start = f.date(from: cells[0]) else { return nil }
            var end: Date?
            if !cells[1].isEmpty {
                guard let e = f.date(from: cells[1]) else { return nil }
                end = e
            }
            guard let goal = Int(cells[2]), (Plans.minHours * 60...Plans.maxHours * 60).contains(goal) else { return nil }
            let note = columns == 4 ? String(cells[3].prefix(maxNote)) : ""
            rows.append(Row(start: start, end: end, goalMinutes: goal, note: note))
        }
        return rows
    }

    static func merge(existing: [Fast], rows: [Row], now: Date, newId: () -> String = { UUID().uuidString }) -> Merge {
        var result = existing
        var added = 0
        var skipped = 0
        for row in rows.sorted(by: { $0.start < $1.start }) {
            let fast = Fast(id: newId(), start: row.start, end: row.end, goalMinutes: row.goalMinutes, note: row.note)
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
