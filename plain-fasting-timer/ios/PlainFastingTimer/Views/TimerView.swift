import StoreKit
import SwiftUI

struct TimerView: View {
    @Environment(FastStore.self) private var store
    @Environment(\.requestReview) private var requestReview
    @AppStorage("askedNotifications") private var askedNotifications = false
    @State private var notificationsDenied = false
    @State private var confirmEnd = false
    @State private var editingPlan = false
    @State private var editingStart = false
    @State private var editingFast: Fast?
    @State private var editingNote = false

    var body: some View {
        TimelineView(.periodic(from: .now, by: 1)) { context in
            content(now: context.date)
        }
        .navigationTitle("tab_timer")
        .navigationBarTitleDisplayMode(.inline)
        .task { notificationsDenied = await Notifications.isDenied() }
        .alert("end_early_title", isPresented: $confirmEnd) {
            Button("keep_fasting", role: .cancel) {}
            Button("end_fast") { endFast() }
        } message: {
            if let fast = store.active {
                Text(L.t("end_early_body", Format.duration(fast.duration(now: Date())), Format.goalHours(fast.goalMinutes)))
            }
        }
        .sheet(isPresented: $editingPlan) {
            NavigationStack {
                PlanPicker(goalMinutes: store.active?.goalMinutes ?? store.goalMinutes) { minutes in
                    if var fast = store.active {
                        fast.goalMinutes = minutes
                        _ = store.save(fast)
                    } else {
                        store.goalMinutes = minutes
                    }
                }
            }
        }
        .sheet(isPresented: $editingStart) {
            if let fast = store.active {
                NavigationStack { EditFastView(fast: fast, isNew: false) }
            }
        }
        .sheet(item: $editingFast) { fast in
            NavigationStack { EditFastView(fast: fast, isNew: false) }
        }
        .sheet(isPresented: $editingNote) {
            NavigationStack {
                NoteEditor(note: store.active?.note ?? "") { store.setNote($0) }
            }
        }
    }

    private func content(now: Date) -> some View {
        let fast = store.active
        return List {
            Section {
                ring(fast: fast, now: now)
                    .frame(maxWidth: .infinity)
                    .listRowBackground(Color.clear)
                    .listRowInsets(EdgeInsets(top: 8, leading: 0, bottom: 8, trailing: 0))
            }

            if fast != nil, store.notifyGoal, notificationsDenied {
                Section {
                    VStack(alignment: .leading, spacing: 8) {
                        Text("banner_notifications_off")
                        Button("turn_on") { openSettings() }
                    }
                }
            }

            Section {
                if let fast {
                    Button { editingStart = true } label: {
                        row("started", value: Format.dayAndTime(fast.start, now: now))
                    }
                    Button { editingPlan = true } label: {
                        row("goal", value: Format.goalHours(fast.goalMinutes), detail: Format.dayAndTime(fast.goalAt, now: now))
                    }
                    Button { editingNote = true } label: {
                        noteRow(fast.note)
                    }
                } else {
                    Button { editingPlan = true } label: {
                        row("plan", value: Format.planTitle(store.goalMinutes), detail: Format.planSubtitle(store.goalMinutes))
                    }
                    if let last = store.completed.first {
                        Button { editingFast = last } label: {
                            row("last_fast", value: Format.duration(last.duration(now: now)), detail: Format.dayAndTime(last.end ?? now, now: now))
                        }
                    }
                }
            }

            Section {
                Button {
                    if let fast {
                        if fast.reachedGoal(now: Date()) { endFast() } else { confirmEnd = true }
                    } else {
                        startFast()
                    }
                } label: {
                    Text(fast == nil ? "start_fast" : "end_fast")
                        .font(.headline)
                        .frame(maxWidth: .infinity)
                        .padding(.vertical, 6)
                }
                .buttonStyle(.borderedProminent)
                .listRowBackground(Color.clear)
                .listRowInsets(EdgeInsets())
            }
        }
    }

    private func ring(fast: Fast?, now: Date) -> some View {
        let progress = fast?.progress(now: now) ?? 0
        let reached = fast?.reachedGoal(now: now) ?? false
        let sinceLast = store.completed.first?.end.map { now.timeIntervalSince($0) }
        return ZStack {
            Circle()
                .stroke(Color.accentColor.opacity(0.15), lineWidth: 16)
            Circle()
                .trim(from: 0, to: min(progress, 1))
                .stroke(Color.accentColor, style: StrokeStyle(lineWidth: 16, lineCap: .round))
                .rotationEffect(.degrees(-90))
            VStack(spacing: 6) {
                Text(fast == nil ? "not_fasting" : (reached ? "goal_reached" : "fasting"))
                    .font(.subheadline)
                    .foregroundStyle(.secondary)
                Text(Format.clock(fast?.duration(now: now) ?? sinceLast ?? 0))
                    .font(.system(size: 52, weight: .light))
                    .monospacedDigit()
                    .lineLimit(1)
                    .minimumScaleFactor(0.5)
                Group {
                    if let fast {
                        if reached {
                            Text(L.t("goal_of", Format.goalHours(fast.goalMinutes)))
                        } else {
                            Text(L.t("time_left", Format.duration(fast.goalAt.timeIntervalSince(now) + 59)))
                        }
                    } else if sinceLast != nil {
                        Text("since_last_fast")
                    }
                }
                .font(.subheadline)
                .foregroundStyle(.secondary)
            }
            .padding(.horizontal, 36)
        }
        .frame(width: 280, height: 280)
        .padding(.vertical, 12)
        .accessibilityElement(children: .combine)
    }

    private func row(_ title: LocalizedStringKey, value: String, detail: String? = nil) -> some View {
        HStack {
            Text(title).foregroundStyle(.primary)
            Spacer()
            VStack(alignment: .trailing, spacing: 2) {
                Text(value).foregroundStyle(.primary)
                if let detail {
                    Text(detail).font(.footnote).foregroundStyle(.secondary)
                }
            }
            Image(systemName: "chevron.right")
                .font(.footnote.weight(.semibold))
                .foregroundStyle(.tertiary)
        }
    }

    private func noteRow(_ note: String) -> some View {
        HStack {
            VStack(alignment: .leading, spacing: 2) {
                Text("note").foregroundStyle(.primary)
                if !note.isEmpty {
                    Text(note).font(.footnote).foregroundStyle(.secondary).lineLimit(2)
                }
            }
            Spacer()
            Text(note.isEmpty ? "add" : "edit").foregroundStyle(.secondary)
            Image(systemName: "chevron.right")
                .font(.footnote.weight(.semibold))
                .foregroundStyle(.tertiary)
        }
    }

    private func startFast() {
        store.start()
        guard !askedNotifications, store.notifyGoal else { return }
        askedNotifications = true
        Task {
            _ = await Notifications.requestPermission()
            notificationsDenied = await Notifications.isDenied()
            store.syncNotifications()
        }
    }

    private func endFast() {
        store.end()
        if ReviewPrompt.shouldAsk(completedFasts: store.completed.count) {
            requestReview()
        }
    }

    private func openSettings() {
        if let url = URL(string: UIApplication.openNotificationSettingsURLString) {
            UIApplication.shared.open(url)
        }
    }
}
