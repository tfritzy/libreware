import Charts
import SwiftUI

struct HistoryView: View {
    @Environment(FastStore.self) private var store
    @State private var editing: Fast?
    @State private var adding: Fast?

    var body: some View {
        Group {
            if store.completed.isEmpty {
                ContentUnavailableView {
                    Label("no_fasts", systemImage: "clock")
                } description: {
                    Text("no_fasts_body")
                } actions: {
                    Button("add_past_fast") { adding = newFast() }
                        .buttonStyle(.bordered)
                }
            } else {
                list
            }
        }
        .navigationTitle("tab_history")
        .navigationBarTitleDisplayMode(.inline)
        .toolbar {
            ToolbarItem(placement: .topBarLeading) {
                Button { adding = newFast() } label: {
                    Label("add_past_fast", systemImage: "plus")
                }
            }
        }
        .sheet(item: $editing) { fast in
            NavigationStack { EditFastView(fast: fast, isNew: false) }
        }
        .sheet(item: $adding) { fast in
            NavigationStack { EditFastView(fast: fast, isNew: true) }
        }
    }

    private var list: some View {
        let stats = FastHistory.stats(store.fasts)
        let recent = FastHistory.recent(store.fasts)
        let now = Date()
        return List {
            Section {
                LazyVGrid(columns: [GridItem(.flexible(), alignment: .leading), GridItem(.flexible(), alignment: .leading)], spacing: 16) {
                    stat("stat_streak", L.plural("streak_days", stats.streak))
                    stat("stat_average", stats.averageRecent.map(Format.duration) ?? "–")
                    stat("stat_longest", stats.longest.map(Format.duration) ?? "–")
                    stat("stat_goals_met", L.t("goals_met_value", stats.goalsMet, stats.completed))
                }
                .padding(.vertical, 6)
            }

            Section(L.t("last_fasts", recent.count)) {
                Chart {
                    ForEach(Array(recent.enumerated()), id: \.element.id) { index, fast in
                        BarMark(
                            x: .value("day", "\(index)"),
                            y: .value("hours", fast.duration(now: now) / 3600),
                            width: .ratio(0.6)
                        )
                        .foregroundStyle(fast.reachedGoal(now: now) ? Color.accentColor : Color.accentColor.opacity(0.4))
                        .cornerRadius(4)
                        RectangleMark(
                            x: .value("day", "\(index)"),
                            y: .value("goal", Double(fast.goalMinutes) / 60),
                            width: .ratio(0.8),
                            height: 2
                        )
                        .foregroundStyle(.secondary)
                    }
                }
                .chartXAxis {
                    AxisMarks { value in
                        AxisValueLabel {
                            if let key = value.as(String.self), let i = Int(key), recent.indices.contains(i) {
                                Text(Format.weekday(recent[i].start))
                            }
                        }
                    }
                }
                .chartYAxis {
                    AxisMarks(position: .leading) { value in
                        AxisGridLine()
                        AxisValueLabel {
                            if let hours = value.as(Double.self) {
                                Text(Format.goalHours(Int(hours * 60)))
                            }
                        }
                    }
                }
                .frame(height: 180)
                .padding(.vertical, 8)
                .accessibilityHidden(true)
            }

            Section("all_fasts") {
                ForEach(store.completed) { fast in
                    Button { editing = fast } label: { row(fast, now: now) }
                }
            }
        }
    }

    private func stat(_ title: LocalizedStringKey, _ value: String) -> some View {
        VStack(alignment: .leading, spacing: 2) {
            Text(title).font(.footnote).foregroundStyle(.secondary)
            Text(value).font(.title3.weight(.medium)).monospacedDigit()
        }
        .accessibilityElement(children: .combine)
    }

    private func row(_ fast: Fast, now: Date) -> some View {
        HStack(alignment: .firstTextBaseline) {
            VStack(alignment: .leading, spacing: 2) {
                Text(Format.dayName(fast.start, now: now)).foregroundStyle(.primary)
                Text(L.t("time_range", Format.time(fast.start), Format.time(fast.end ?? now)))
                    .font(.footnote)
                    .foregroundStyle(.secondary)
                if let line = fast.note.split(separator: "\n").first(where: { !$0.trimmingCharacters(in: .whitespaces).isEmpty }) {
                    Text(String(line))
                        .font(.footnote)
                        .foregroundStyle(.secondary)
                        .lineLimit(1)
                }
            }
            Spacer()
            VStack(alignment: .trailing, spacing: 2) {
                Text(Format.duration(fast.duration(now: now))).foregroundStyle(.primary).monospacedDigit()
                Text(fast.reachedGoal(now: now) ? L.t("goal_met") : L.t("goal_of", Format.goalHours(fast.goalMinutes)))
                    .font(.footnote)
                    .foregroundStyle(fast.reachedGoal(now: now) ? Color.accentColor : .secondary)
            }
        }
    }

    private func newFast() -> Fast {
        let calendar = Calendar.current
        let now = Date()
        let minute = calendar.component(.minute, from: now)
        let end = calendar.date(byAdding: .minute, value: -(minute % 5), to: now).flatMap {
            calendar.date(bySetting: .second, value: 0, of: $0)
        } ?? now
        let goal = store.goalMinutes
        var start = end.addingTimeInterval(-TimeInterval(goal * 60))
        if let lastEnd = FastHistory.lastEnd(store.fasts), start < lastEnd, lastEnd < end {
            start = lastEnd
        }
        return Fast(start: start, end: min(end, store.active?.start ?? end), goalMinutes: goal)
    }
}
