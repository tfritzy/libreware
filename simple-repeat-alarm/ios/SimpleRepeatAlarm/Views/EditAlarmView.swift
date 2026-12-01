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
                    DatePicker("time", selection: startTime, displayedComponents: .hourAndMinute)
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
                    Text("days")
                } footer: {
                    Text(draft.days.isEmpty ? L.t("no_days") : Format.days(draft.days))
                }

                Section {
                    Picker("ring_every", selection: ringEvery.animation()) {
                        Text("off_ring_once").tag(0)
                        ForEach(RepeatAlarm.intervalOptions, id: \.self) { Text(Format.interval($0)).tag($0) }
                    }
                    if draft.intervalEnabled {
                        DatePicker("until", selection: endTime, displayedComponents: .hourAndMinute)
                    }
                } footer: {
                    if draft.intervalEnabled { Text(intervalFooter) }
                }

                Section {
                    TextField("label", text: $draft.label)
                        .submitLabel(.done)
                    Picker("snooze", selection: $draft.snoozeMinutes) {
                        ForEach(RepeatAlarm.snoozeOptions, id: \.self) { m in
                            Text(m == 0 ? L.t("off") : Format.minutes(m)).tag(m)
                        }
                    }
                } footer: {
                    Text("ios_sound_note")
                }

                if !isNew {
                    Section {
                        Button("delete_alarm", role: .destructive) { confirmDelete = true }
                            .frame(maxWidth: .infinity)
                    }
                }
            }
            .navigationTitle(LocalizedStringKey(isNew ? "new_alarm" : "edit_alarm"))
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .cancellationAction) {
                    Button("cancel") { onFinish(.cancel) }
                }
                ToolbarItem(placement: .confirmationAction) {
                    Button("save") {
                        var a = draft
                        a.label = a.label.trimmingCharacters(in: .whitespacesAndNewlines)
                        onFinish(.save(a))
                    }
                    .fontWeight(.semibold)
                    .disabled(tooManyRings)
                }
            }
            .confirmationDialog("delete_confirm", isPresented: $confirmDelete, titleVisibility: .visible) {
                Button("delete_alarm", role: .destructive) { onFinish(.delete(original)) }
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
            return L.t("too_many_rings", n, RepeatAlarm.maxRingsPerSeries)
        }
        guard let last = draft.lastRingTime else { return "" }
        let start = Format.time(hour: draft.hour, minute: draft.minute)
        let nextDay = last.dayOffset > 0 ? " " + L.t("next_day") : ""
        return L.plural("rings_range", n, start, Format.time(last)) + nextDay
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
