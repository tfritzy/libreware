import SwiftUI

struct EditAlarmView: View {
    enum Result {
        case save(RepeatAlarm)
        case delete(RepeatAlarm)
        case cancel
    }

    @State private var draft: RepeatAlarm
    @State private var confirmDelete = false
    private let original: RepeatAlarm
    private let isNew: Bool
    private let onFinish: (Result) -> Void

    init(alarm: RepeatAlarm, isNew: Bool, onFinish: @escaping (Result) -> Void) {
        _draft = State(initialValue: alarm)
        original = alarm
        self.isNew = isNew
        self.onFinish = onFinish
    }

    private var startTime: Binding<Date> {
        Binding(
            get: { Format.date(hour: draft.hour, minute: draft.minute) },
            set: { date in
                let c = Calendar.current.dateComponents([.hour, .minute], from: date)
                draft.hour = c.hour ?? 0
                draft.minute = c.minute ?? 0
            }
        )
    }

    private var endTime: Binding<Date> {
        Binding(
            get: { Format.date(hour: draft.endHour, minute: draft.endMinute) },
            set: { date in
                let c = Calendar.current.dateComponents([.hour, .minute], from: date)
                draft.endHour = c.hour ?? 0
                draft.endMinute = c.minute ?? 0
            }
        )
    }

    /// 0 = interval off.
    private var ringEvery: Binding<Int> {
        Binding(
            get: { draft.intervalEnabled ? draft.intervalMinutes : 0 },
            set: { minutes in
                draft.intervalEnabled = minutes > 0
                if minutes > 0 { draft.intervalMinutes = minutes }
            }
        )
    }

    var body: some View {
        NavigationStack {
            Form {
                Section {
                    DatePicker("Time", selection: startTime, displayedComponents: .hourAndMinute)
                        .datePickerStyle(.wheel)
                        .labelsHidden()
                        .frame(maxWidth: .infinity)
                } footer: {
                    // Plain-language description of exactly what this alarm will do.
                    Text(Format.describe(draft))
                        .font(.body)
                        .foregroundStyle(.primary)
                        .multilineTextAlignment(.center)
                        .frame(maxWidth: .infinity)
                        .padding(.top, 4)
                }

                Section {
                    DayPicker(selection: $draft.days)
                        .listRowInsets(EdgeInsets(top: 12, leading: 12, bottom: 12, trailing: 12))
                } header: {
                    Text("Days")
                } footer: {
                    Text(draft.days.isEmpty ? "No days selected: rings once, then turns off." : Format.days(draft.days))
                }

                Section {
                    Picker("Ring every", selection: ringEvery.animation()) {
                        Text("Off (ring once)").tag(0)
                        ForEach(RepeatAlarm.intervalOptions, id: \.self) { Text(Format.interval($0)).tag($0) }
                    }
                    if draft.intervalEnabled {
                        DatePicker("Until", selection: endTime, displayedComponents: .hourAndMinute)
                    }
                } footer: {
                    if draft.intervalEnabled { Text(intervalFooter) }
                }

                Section {
                    TextField("Label", text: $draft.label)
                        .submitLabel(.done)
                    Picker("Snooze", selection: $draft.snoozeMinutes) {
                        ForEach(RepeatAlarm.snoozeOptions, id: \.self) { m in
                            Text(m == 0 ? "Off" : "\(m) min").tag(m)
                        }
                    }
                } footer: {
                    Text("Alarms use your iPhone's alarm sound and ring even in Silent mode.")
                }

                if !isNew {
                    Section {
                        Button("Delete Alarm", role: .destructive) { confirmDelete = true }
                            .frame(maxWidth: .infinity)
                    }
                }
            }
            .navigationTitle(isNew ? "New Alarm" : "Edit Alarm")
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .cancellationAction) {
                    Button("Cancel") { onFinish(.cancel) }
                }
                ToolbarItem(placement: .confirmationAction) {
                    Button("Save") {
                        var a = draft
                        a.label = a.label.trimmingCharacters(in: .whitespacesAndNewlines)
                        onFinish(.save(a))
                    }
                    .fontWeight(.semibold)
                    .disabled(tooManyRings)
                }
            }
            .confirmationDialog("Delete this alarm?", isPresented: $confirmDelete, titleVisibility: .visible) {
                Button("Delete Alarm", role: .destructive) { onFinish(.delete(original)) }
            }
        }
        .interactiveDismissDisabled(draft != original)
    }

    private var tooManyRings: Bool {
        draft.intervalEnabled && draft.ringsPerSeries > RepeatAlarm.maxRingsPerSeries
    }

    private var intervalFooter: String {
        let n = draft.ringsPerSeries
        if tooManyRings {
            return "That's \(n) rings. Choose a longer interval or an earlier end time (up to \(RepeatAlarm.maxRingsPerSeries))."
        }
        guard let last = draft.lastRingTime else { return "" }
        let start = Format.time(hour: draft.hour, minute: draft.minute)
        let nextDay = last.dayOffset > 0 ? " (next day)" : ""
        return "\(n) \(n == 1 ? "ring" : "rings"), \(start) to \(Format.time(last))\(nextDay)."
    }
}

private struct DayPicker: View {
    @Binding var selection: Set<Int>

    var body: some View {
        HStack(spacing: 6) {
            ForEach(Format.orderedWeekdays, id: \.self) { day in
                let on = selection.contains(day)
                Button {
                    if on { selection.remove(day) } else { selection.insert(day) }
                } label: {
                    Text(Format.narrowWeekday(day))
                        .font(.subheadline.weight(.medium))
                        .frame(maxWidth: .infinity)
                        .aspectRatio(1, contentMode: .fit)
                        .background(on ? Brand.accent : Color(.tertiarySystemFill), in: Circle())
                        .foregroundStyle(on ? Color.white : Color.primary)
                }
                .buttonStyle(.plain)
                .accessibilityLabel(Calendar.current.weekdaySymbols[day - 1])
                .accessibilityAddTraits(on ? .isSelected : [])
            }
        }
        .sensoryFeedback(.selection, trigger: selection)
    }
}
