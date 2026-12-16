import Charts
import SwiftUI

struct WeightView: View {
    @Environment(WeightStore.self) private var weights
    @State private var editing: WeightEntry?
    @State private var isNew = false

    var body: some View {
        Group {
            if weights.entries.isEmpty {
                ContentUnavailableView {
                    Label("no_weights", systemImage: "scalemass")
                } description: {
                    Text("no_weights_body")
                } actions: {
                    Button("log_weight") { add() }
                        .buttonStyle(.bordered)
                }
            } else {
                list
            }
        }
        .navigationTitle("tab_weight")
        .navigationBarTitleDisplayMode(.inline)
        .toolbar {
            ToolbarItem(placement: .topBarLeading) {
                Button { add() } label: {
                    Label("log_weight", systemImage: "plus")
                }
            }
        }
        .sheet(item: $editing) { entry in
            NavigationStack { WeightEditor(entry: entry, isNew: isNew) }
        }
    }

    private var list: some View {
        let unit = weights.unit
        let now = Date()
        let latest = WeightLog.latest(weights.entries)
        let change = WeightLog.change(weights.entries)
        let recent = WeightLog.recent(weights.entries, now: now)
        return List {
            Section {
                LazyVGrid(columns: [GridItem(.flexible(), alignment: .leading), GridItem(.flexible(), alignment: .leading)], spacing: 16) {
                    stat("weight_current", latest.map { Format.weight($0.kg, unit: unit) } ?? "–")
                    stat("weight_change", change.map { Format.weightChange($0.kg, unit: unit) } ?? "–")
                }
                .padding(.vertical, 6)
            }

            if recent.count >= 2, let low = recent.map(\.kg).min(), let high = recent.map(\.kg).max() {
                Section("weight_trend") {
                    chart(recent, unit: unit, low: low, high: high)
                }
            }

            Section("all_entries") {
                ForEach(weights.sorted) { entry in
                    Button {
                        isNew = false
                        editing = entry
                    } label: {
                        HStack {
                            Text(Format.dayAndTime(entry.time, now: now)).foregroundStyle(.primary)
                            Spacer()
                            Text(Format.weight(entry.kg, unit: unit)).foregroundStyle(.primary).monospacedDigit()
                        }
                    }
                }
            }
        }
    }

    private func chart(_ entries: [WeightEntry], unit: WeightUnit, low: Double, high: Double) -> some View {
        let pad = max((unit.fromKg(high) - unit.fromKg(low)) * 0.15, 0.5)
        let range = (unit.fromKg(low) - pad)...(unit.fromKg(high) + pad)
        return Chart(entries) { entry in
            LineMark(x: .value("date", entry.time), y: .value("weight", unit.fromKg(entry.kg)))
                .interpolationMethod(.monotone)
            PointMark(x: .value("date", entry.time), y: .value("weight", unit.fromKg(entry.kg)))
                .symbolSize(24)
        }
        .chartYScale(domain: range)
        .chartXAxis {
            AxisMarks(values: .automatic(desiredCount: 4)) { _ in
                AxisGridLine()
                AxisValueLabel(format: .dateTime.month(.abbreviated).day())
            }
        }
        .chartYAxis {
            AxisMarks(position: .leading, values: .automatic(desiredCount: 4)) { value in
                AxisGridLine()
                AxisValueLabel {
                    if let v = value.as(Double.self) { Text(v.formatted(.number.precision(.fractionLength(0)))) }
                }
            }
        }
        .frame(height: 180)
        .padding(.vertical, 8)
        .accessibilityElement()
        .accessibilityLabel(L.t("weight_range", Format.weight(low, unit: unit), Format.weight(high, unit: unit)))
    }

    private func stat(_ title: LocalizedStringKey, _ value: String) -> some View {
        VStack(alignment: .leading, spacing: 2) {
            Text(title).font(.footnote).foregroundStyle(.secondary)
            Text(value).font(.title3.weight(.medium)).monospacedDigit()
        }
        .accessibilityElement(children: .combine)
    }

    private func add() {
        let kg = WeightLog.latest(weights.entries)?.kg ?? 0
        isNew = true
        editing = WeightEntry(time: Date(), kg: kg)
    }
}

struct WeightEditor: View {
    @Environment(WeightStore.self) private var weights
    @Environment(\.dismiss) private var dismiss
    @State private var text: String
    @State private var time: Date
    @State private var showError = false
    @State private var confirmDelete = false
    @FocusState private var focused: Bool
    private let entry: WeightEntry
    private let isNew: Bool

    init(entry: WeightEntry, isNew: Bool) {
        self.entry = entry
        self.isNew = isNew
        _time = State(initialValue: entry.time)
        _text = State(initialValue: "")
    }

    var body: some View {
        let unit = weights.unit
        Form {
            Section {
                HStack {
                    TextField("weight", text: $text)
                        .keyboardType(.decimalPad)
                        .focused($focused)
                        .accessibilityIdentifier("weight_field")
                    Text(LocalizedStringKey(unit.labelKey)).foregroundStyle(.secondary)
                }
                DatePicker("date_and_time", selection: $time, in: ...Date())
            } footer: {
                if showError {
                    Text(L.t("err_weight", Format.weight(WeightLog.minKg, unit: unit), Format.weight(WeightLog.maxKg, unit: unit)))
                        .foregroundStyle(.red)
                }
            }

            if !isNew {
                Section {
                    Button("delete", role: .destructive) { confirmDelete = true }
                }
            }
        }
        .navigationTitle(isNew ? "log_weight" : "edit_weight")
        .navigationBarTitleDisplayMode(.inline)
        .toolbar {
            ToolbarItem(placement: .cancellationAction) {
                Button("cancel") { dismiss() }
            }
            ToolbarItem(placement: .confirmationAction) {
                Button("save") { save(unit: unit) }
            }
        }
        .onAppear {
            if entry.kg > 0 { text = Format.weightNumber(entry.kg, unit: unit) }
            focused = true
        }
        .onChange(of: text) { _, _ in showError = false }
        .confirmationDialog("delete", isPresented: $confirmDelete, titleVisibility: .visible) {
            Button("delete", role: .destructive) {
                weights.delete(entry)
                dismiss()
            }
        }
    }

    private func save(unit: WeightUnit) {
        guard let kg = WeightLog.parse(text, unit: unit) else {
            showError = true
            return
        }
        var updated = entry
        updated.kg = kg
        updated.time = min(time, Date())
        weights.save(updated)
        dismiss()
    }
}
