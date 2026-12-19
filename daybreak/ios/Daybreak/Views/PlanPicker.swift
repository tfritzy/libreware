import SwiftUI

struct PlanPicker: View {
    @Environment(\.dismiss) private var dismiss
    @State private var goalMinutes: Int
    @State private var customHours: Int
    let onSave: (Int) -> Void

    init(goalMinutes: Int, onSave: @escaping (Int) -> Void) {
        _goalMinutes = State(initialValue: goalMinutes)
        _customHours = State(initialValue: Plans.clampHours(Int((Double(goalMinutes) / 60).rounded())))
        self.onSave = onSave
    }

    var body: some View {
        List {
            Section {
                ForEach(Plans.presetHours, id: \.self) { hours in
                    Button { goalMinutes = hours * 60 } label: {
                        HStack {
                            VStack(alignment: .leading, spacing: 2) {
                                Text(Format.planTitle(hours * 60)).foregroundStyle(.primary)
                                Text(Format.planSubtitle(hours * 60)).font(.footnote).foregroundStyle(.secondary)
                                if let guide = Format.planGuide(hours * 60) {
                                    Text(guide).font(.footnote).foregroundStyle(.secondary)
                                }
                            }
                            Spacer()
                            if goalMinutes == hours * 60 {
                                Image(systemName: "checkmark").foregroundStyle(Color.accentColor)
                            }
                        }
                    }
                }
            } header: {
                Text("plan_intro").textCase(nil)
            }

            Section {
                Button { goalMinutes = customHours * 60 } label: {
                    HStack {
                        Text("custom").foregroundStyle(.primary)
                        Spacer()
                        if !Plans.isPreset(goalMinutes) {
                            Image(systemName: "checkmark").foregroundStyle(Color.accentColor)
                        }
                    }
                }
                Stepper(value: $customHours, in: Plans.minHours...Plans.maxHours) {
                    Text(Format.goalHours(customHours * 60)).monospacedDigit()
                }
                .onChange(of: customHours) { _, hours in goalMinutes = hours * 60 }
            } footer: {
                if goalMinutes > 24 * 60 {
                    Text("long_fast_note")
                }
            }
        }
        .navigationTitle("goal")
        .navigationBarTitleDisplayMode(.inline)
        .toolbar {
            ToolbarItem(placement: .cancellationAction) {
                Button("cancel") { dismiss() }
            }
            ToolbarItem(placement: .confirmationAction) {
                Button("save") {
                    onSave(goalMinutes)
                    dismiss()
                }
            }
        }
    }
}
