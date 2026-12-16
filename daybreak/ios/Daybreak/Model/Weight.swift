import Foundation

struct WeightEntry: Codable, Identifiable, Equatable, Hashable {
    var id: String
    var time: Date
    var kg: Double

    init(id: String = UUID().uuidString, time: Date, kg: Double) {
        self.id = id
        self.time = time
        self.kg = kg
    }
}

enum WeightUnit: String, CaseIterable, Identifiable {
    case kg, lb

    var id: String { rawValue }
    var perKg: Double { self == .kg ? 1 : 1 / 0.45359237 }
    var labelKey: String { self == .kg ? "unit_kg" : "unit_lb" }
    var nameKey: String { self == .kg ? "kilograms" : "pounds" }

    func fromKg(_ kg: Double) -> Double { kg * perKg }
    func toKg(_ value: Double) -> Double { value / perKg }

    static func forLocale(_ locale: Locale) -> WeightUnit {
        locale.measurementSystem == .us ? .lb : .kg
    }
}

struct WeightChange: Equatable {
    var kg: Double
    var since: Date
}

enum WeightLog {
    static let minKg = 20.0
    static let maxKg = 400.0
    static let changeDays = 30

    static func sorted(_ entries: [WeightEntry]) -> [WeightEntry] { entries.sorted { $0.time > $1.time } }

    static func latest(_ entries: [WeightEntry]) -> WeightEntry? { entries.max { $0.time < $1.time } }

    static func isValid(kg: Double) -> Bool { (minKg...maxKg).contains(kg) }

    static func parse(_ text: String, unit: WeightUnit) -> Double? {
        var normalized = ""
        for c in text.trimmingCharacters(in: .whitespaces) {
            if let digit = c.wholeNumberValue, c.isNumber {
                normalized += String(digit)
            } else if c == "," || c == "." || c == "\u{066B}" {
                normalized += "."
            } else {
                normalized.append(c)
            }
        }
        guard normalized.range(of: #"^\d{1,4}(\.\d{0,2})?$"#, options: .regularExpression) != nil,
              let value = Double(normalized)
        else { return nil }
        let kg = unit.toKg(value)
        return isValid(kg: kg) ? kg : nil
    }

    static func round(_ value: Double) -> Double { (value * 10).rounded(.toNearestOrAwayFromZero) / 10 }

    static func change(_ entries: [WeightEntry], days: Int = changeDays) -> WeightChange? {
        guard let latest = latest(entries) else { return nil }
        let cutoff = latest.time.addingTimeInterval(-TimeInterval(days * 86400))
        guard let base = entries.filter({ $0.time >= cutoff && $0.time < latest.time }).min(by: { $0.time < $1.time }) else {
            return nil
        }
        return WeightChange(kg: latest.kg - base.kg, since: base.time)
    }

    static func recent(_ entries: [WeightEntry], now: Date, days: Int = 90) -> [WeightEntry] {
        let cutoff = now.addingTimeInterval(-TimeInterval(days * 86400))
        return entries.filter { $0.time >= cutoff }.sorted { $0.time < $1.time }
    }
}

enum WeightCsv {
    static let header = "time,weight_kg"

    struct Row: Equatable {
        var time: Date
        var kg: Double
    }

    struct Merge {
        var entries: [WeightEntry]
        var added: Int
        var skipped: Int
    }

    static func number(_ kg: Double) -> String {
        let rounded = (kg * 100).rounded(.toNearestOrAwayFromZero) / 100
        var text = String(format: "%.2f", locale: Locale(identifier: "en_US_POSIX"), rounded)
        while text.hasSuffix("0") { text.removeLast() }
        if text.hasSuffix(".") { text.removeLast() }
        return text
    }

    static func export(_ entries: [WeightEntry], zone: TimeZone = .current) -> String {
        let f = CsvFormat.formatter(zone)
        var out = header + "\n"
        for e in entries.sorted(by: { $0.time < $1.time }) {
            out += f.string(from: e.time) + "," + number(e.kg) + "\n"
        }
        return out
    }

    static func parse(_ text: String) -> [Row]? {
        guard let records = CsvFormat.records(text), let first = records.first, CsvFormat.header(first) == header else {
            return nil
        }
        let f = CsvFormat.formatter(.current)
        var rows: [Row] = []
        for cells in records.dropFirst() {
            guard cells.count == 2, let time = f.date(from: cells[0]), let kg = Double(cells[1]), WeightLog.isValid(kg: kg) else {
                return nil
            }
            rows.append(Row(time: time, kg: kg))
        }
        return rows
    }

    static func merge(existing: [WeightEntry], rows: [Row], now: Date, newId: () -> String = { UUID().uuidString }) -> Merge {
        var result = existing
        var added = 0
        var skipped = 0
        for row in rows.sorted(by: { $0.time < $1.time }) {
            if row.time > now || result.contains(where: { $0.time == row.time }) {
                skipped += 1
            } else {
                result.append(WeightEntry(id: newId(), time: row.time, kg: row.kg))
                added += 1
            }
        }
        return Merge(entries: result, added: added, skipped: skipped)
    }
}
