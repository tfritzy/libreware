import StoreKit
import SwiftUI

struct AlarmListView: View {
    @Environment(AlarmStore.self) private var store
    @Environment(\.requestReview) private var requestReview
    @State private var editing: EditTarget?
    @State private var showSetup = false
    @State private var toast: String?
    @State private var deleted: RepeatAlarm?

    struct EditTarget: Identifiable {
        let alarm: RepeatAlarm
        let isNew: Bool
        var id: UUID { alarm.id }
    }

    var body: some View {
        NavigationStack {
            TimelineView(.periodic(from: .now, by: 15)) { context in
                content(now: context.date)
            }
            .navigationTitle("Alarms")
            .toolbar {
                ToolbarItem(placement: .topBarLeading) {
                    if !store.isAuthorized {
                        Button { showSetup = true } label: {
                            Image(systemName: "exclamationmark.triangle")
                        }
                        .accessibilityLabel("Alarm access is off")
                    }
                }
                ToolbarItem(placement: .topBarTrailing) {
                    Button { editing = EditTarget(alarm: RepeatAlarm(), isNew: true) } label: {
                        Image(systemName: "plus")
                    }
                    .accessibilityLabel("Add alarm")
                }
            }
        }
        .sheet(item: $editing) { target in
            EditAlarmView(alarm: target.alarm, isNew: target.isNew) { result in
                editing = nil
                switch result {
                case .save(let alarm):
                    Task { show(await store.save(alarm)) }
                case .delete(let alarm):
                    store.delete(alarm)
                    deleted = alarm
                    show("Alarm deleted")
                case .cancel:
                    break
                }
            }
        }
        .sheet(isPresented: $showSetup) {
            SetupView(presentedAsSheet: true)
                .presentationDragIndicator(.visible)
        }
        .alert(
            "Something went wrong",
            isPresented: Binding(get: { store.errorMessage != nil }, set: { if !$0 { store.errorMessage = nil } }),
            actions: { Button("OK") { store.errorMessage = nil } },
            message: { Text(store.errorMessage ?? "") }
        )
        .overlay(alignment: .bottom) { toastView }
        .task {
            // Ask regular users for a rating, after the list has settled on screen.
            try? await Task.sleep(for: .seconds(2))
            if ReviewPrompt.shouldAsk(hasEnabledAlarm: store.alarms.contains(where: \.enabled)) {
                requestReview()
            }
        }
        .animation(.snappy, value: toast)
    }

    @ViewBuilder
    private func content(now: Date) -> some View {
        if store.alarms.isEmpty {
            ContentUnavailableView {
                Label("No alarms", systemImage: "alarm")
            } description: {
                Text("Add an alarm that rings once, on certain days, or repeatedly every few minutes.")
            } actions: {
                Button("Add alarm") { editing = EditTarget(alarm: RepeatAlarm(), isNew: true) }
                    .buttonStyle(.borderedProminent)
                    .buttonBorderShape(.capsule)
            }
        } else {
            List {
                Section {
                    ForEach(store.alarms) { alarm in
                        AlarmRow(alarm: alarm, now: now) { on in
                            Task { show(await store.setEnabled(alarm, on)) }
                        }
                        .contentShape(Rectangle())
                        .onTapGesture { editing = EditTarget(alarm: alarm, isNew: false) }
                        .swipeActions {
                            Button(role: .destructive) {
                                store.delete(alarm)
                                deleted = alarm
                                show("Alarm deleted")
                            } label: { Label("Delete", systemImage: "trash") }
                        }
                    }
                } header: {
                    header(now: now)
                }
            }
            .listStyle(.insetGrouped)
            .listRowSpacing(10)
        }
    }

    private func header(now: Date) -> some View {
        let next = store.alarms.compactMap { store.nextRingDate(for: $0, now: now) }.min()
        return VStack(alignment: .leading, spacing: 10) {
            if !store.isAuthorized {
                Button { showSetup = true } label: {
                    HStack {
                        Text("Alarm access is off. Alarms won't ring.")
                        Spacer()
                        Text("Fix").fontWeight(.semibold)
                    }
                    .font(.subheadline)
                    .padding(12)
                    .background(Brand.accent.opacity(0.12), in: RoundedRectangle(cornerRadius: 14))
                    .foregroundStyle(Brand.accent)
                }
            }
            Text(next.map { "Next alarm in \(Format.shortDuration(from: now, to: $0))" } ?? "All alarms are off")
                .font(.subheadline)
                .foregroundStyle(.secondary)
        }
        .textCase(nil)
        .padding(.bottom, 4)
        .listRowInsets(EdgeInsets(top: 0, leading: 4, bottom: 0, trailing: 4))
    }

    private func show(_ message: String?) {
        guard let message else { return }
        toast = message
        let current = message
        Task {
            try? await Task.sleep(for: .seconds(message == "Alarm deleted" ? 5 : 3))
            if toast == current {
                toast = nil
                if current == "Alarm deleted" { deleted = nil }
            }
        }
    }

    @ViewBuilder
    private var toastView: some View {
        if let toast {
            HStack(spacing: 16) {
                Text(toast).font(.subheadline)
                if toast == "Alarm deleted", let alarm = deleted {
                    Button("Undo") {
                        deleted = nil
                        self.toast = nil
                        Task { await store.restore(alarm) }
                    }
                    .font(.subheadline.weight(.semibold))
                }
            }
            .padding(.horizontal, 18)
            .padding(.vertical, 12)
            .background(.regularMaterial, in: Capsule())
            .padding(.bottom, 12)
            .transition(.move(edge: .bottom).combined(with: .opacity))
        }
    }
}

private struct AlarmRow: View {
    let alarm: RepeatAlarm
    let now: Date
    let onToggle: (Bool) -> Void

    var body: some View {
        let (time, period) = Format.timeParts(hour: alarm.hour, minute: alarm.minute)
        HStack(alignment: .center) {
            VStack(alignment: .leading, spacing: 2) {
                if !alarm.label.isEmpty {
                    Text(alarm.label)
                        .font(.subheadline.weight(.medium))
                        .lineLimit(1)
                }
                HStack(alignment: .firstTextBaseline, spacing: 3) {
                    Text(time)
                        .font(.system(size: 46, weight: .light))
                        .monospacedDigit()
                    if let period {
                        Text(period).font(.title3)
                    }
                }
                Text(Format.summary(alarm, now: now))
                    .font(.subheadline)
                    .foregroundStyle(.secondary)
            }
            .foregroundStyle(alarm.enabled ? .primary : .secondary)
            Spacer(minLength: 12)
            Toggle("Enabled", isOn: Binding(get: { alarm.enabled }, set: onToggle))
                .labelsHidden()
        }
        .padding(.vertical, 6)
        .accessibilityElement(children: .combine)
    }
}
