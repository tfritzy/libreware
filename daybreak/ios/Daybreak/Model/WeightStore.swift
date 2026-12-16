import Foundation
import Observation

@MainActor
@Observable
final class WeightStore {
    private(set) var entries: [WeightEntry] = []
    var unit: WeightUnit {
        didSet { UserDefaults.standard.set(unit.rawValue, forKey: Self.unitKey) }
    }

    private static let unitKey = "weightUnit"
    private let fileURL: URL

    init(fileURL: URL? = nil) {
        unit = UserDefaults.standard.string(forKey: Self.unitKey).flatMap(WeightUnit.init(rawValue:)) ?? .forLocale(.current)
        self.fileURL = fileURL ?? {
            let dir = FileManager.default.urls(for: .applicationSupportDirectory, in: .userDomainMask)[0]
            try? FileManager.default.createDirectory(at: dir, withIntermediateDirectories: true)
            return dir.appendingPathComponent("weights.json")
        }()
        if let data = try? Data(contentsOf: self.fileURL),
           let decoded = try? JSONDecoder().decode([WeightEntry].self, from: data) {
            entries = decoded
        }
    }

    var sorted: [WeightEntry] { WeightLog.sorted(entries) }

    func save(_ entry: WeightEntry) {
        if let i = entries.firstIndex(where: { $0.id == entry.id }) {
            entries[i] = entry
        } else {
            entries.append(entry)
        }
        persist()
    }

    func delete(_ entry: WeightEntry) {
        entries.removeAll { $0.id == entry.id }
        persist()
    }

    func exportCsv() -> String { WeightCsv.export(entries) }

    func importCsv(_ text: String, now: Date = Date()) -> WeightCsv.Merge? {
        guard let rows = WeightCsv.parse(text) else { return nil }
        let merge = WeightCsv.merge(existing: entries, rows: rows, now: now)
        entries = merge.entries
        persist()
        return merge
    }

    private func persist() {
        if let data = try? JSONEncoder().encode(entries) {
            try? data.write(to: fileURL, options: .atomic)
        }
    }
}
