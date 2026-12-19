import SwiftUI

struct PlanPicker: View {
    @Environment(\.dismiss) private var dismiss
    @State private var hours: Int
    @State private var custom: Bool
    let onSave: (Int) -> Void

    init(goalMinutes: Int, onSave: @escaping (Int) -> Void) {
        let start = Plans.clampHours(Int((Double(goalMinutes) / 60).rounded()))
        _hours = State(initialValue: start)
        _custom = State(initialValue: !Plans.isPreset(start * 60))
        self.onSave = onSave
    }

    private let columns = [GridItem(.flexible(), spacing: 12), GridItem(.flexible(), spacing: 12)]

    var body: some View {
        ScrollViewReader { proxy in
            ScrollView {
                VStack(alignment: .leading, spacing: 12) {
                    Text("plan_intro")
                        .font(.subheadline)
                        .foregroundStyle(.secondary)
                        .padding(.horizontal, 4)

                    header("plan_group_daily")
                    grid(Plans.dailyHours)

                    header("plan_group_long").padding(.top, 8)
                    grid(Plans.longHours)

                    customCard
                        .padding(.top, 8)
                        .id("custom")

                    if hours > 24 {
                        Text("long_fast_note")
                            .font(.subheadline)
                            .foregroundStyle(.secondary)
                            .padding(.horizontal, 4)
                    }
                }
                .padding()
            }
            .onChange(of: custom) { _, isCustom in
                if isCustom { withAnimation { proxy.scrollTo("custom", anchor: .center) } }
            }
        }
        .background(Color(.systemGroupedBackground))
        .navigationTitle("goal")
        .navigationBarTitleDisplayMode(.inline)
        .toolbar {
            ToolbarItem(placement: .cancellationAction) {
                Button("cancel") { dismiss() }
            }
            ToolbarItem(placement: .confirmationAction) {
                Button("save") {
                    onSave(hours * 60)
                    dismiss()
                }
            }
        }
    }

    private func header(_ key: LocalizedStringKey) -> some View {
        Text(key)
            .font(.footnote.weight(.semibold))
            .foregroundStyle(.secondary)
            .padding(.horizontal, 4)
    }

    private func grid(_ list: [Int]) -> some View {
        LazyVGrid(columns: columns, spacing: 12) {
            ForEach(list, id: \.self) { h in
                PlanCard(hours: h, selected: !custom && hours == h) {
                    hours = h
                    custom = false
                }
            }
        }
    }

    private var customCard: some View {
        HStack(spacing: 12) {
            Button {
                custom = true
            } label: {
                VStack(alignment: .leading, spacing: 2) {
                    Text("custom").font(.headline).foregroundStyle(.primary)
                    Text("plan_custom_hint").font(.caption).foregroundStyle(.secondary)
                }
                .frame(maxWidth: .infinity, alignment: .leading)
                .contentShape(Rectangle())
            }
            .buttonStyle(.plain)
            .accessibilityAddTraits(custom ? .isSelected : [])

            Stepper(value: Binding(get: { hours }, set: { hours = $0; custom = true }), in: Plans.minHours...Plans.maxHours) {
                Text(Format.goalHours(hours * 60)).font(.headline).monospacedDigit()
            }
            .fixedSize()
        }
        .padding(14)
        .background(PlanCard.cardBackground(selected: custom))
    }
}

private struct PlanCard: View {
    let hours: Int
    let selected: Bool
    let onSelect: () -> Void

    static func cardBackground(selected: Bool) -> some View {
        RoundedRectangle(cornerRadius: 20, style: .continuous)
            .fill(selected ? Color.accentColor.opacity(0.14) : Color(.secondarySystemGroupedBackground))
            .overlay(
                RoundedRectangle(cornerRadius: 20, style: .continuous)
                    .strokeBorder(selected ? Color.accentColor : Color(.separator), lineWidth: selected ? 2 : 0.5)
            )
    }

    var body: some View {
        let minutes = hours * 60
        let info = Format.planInfo(minutes)
        Button(action: onSelect) {
            VStack(alignment: .leading, spacing: 0) {
                HStack {
                    Text(Format.planTitle(minutes))
                        .font(.title2.weight(.semibold))
                        .lineLimit(1)
                        .fixedSize()
                    Spacer(minLength: 4)
                    if selected {
                        Image(systemName: "checkmark.circle.fill")
                            .foregroundStyle(Color.accentColor)
                            .accessibilityHidden(true)
                    }
                }
                DayBar(hours: hours).padding(.top, 10)
                Text(Format.planSubtitle(minutes))
                    .font(.caption)
                    .foregroundStyle(.secondary)
                    .padding(.top, 6)
                if let info {
                    EffortView(info: info).padding(.top, 12)
                    Text(info.about)
                        .font(.caption)
                        .foregroundStyle(.secondary)
                        .fixedSize(horizontal: false, vertical: true)
                        .padding(.top, 4)
                }
                Spacer(minLength: 0)
            }
            .frame(maxWidth: .infinity, maxHeight: .infinity, alignment: .topLeading)
            .padding(14)
            .background(Self.cardBackground(selected: selected))
            .contentShape(Rectangle())
        }
        .buttonStyle(.plain)
        .accessibilityAddTraits(selected ? .isSelected : [])
    }
}

private struct DayBar: View {
    let hours: Int

    var body: some View {
        let days = hours <= 24 ? 1 : 3
        HStack(spacing: 3) {
            ForEach(0..<days, id: \.self) { day in
                GeometryReader { geo in
                    ZStack(alignment: .leading) {
                        Capsule().fill(Color(.systemFill))
                        Capsule()
                            .fill(Color.accentColor)
                            .frame(width: geo.size.width * fill(day))
                    }
                }
            }
        }
        .frame(height: 8)
        .accessibilityHidden(true)
    }

    private func fill(_ day: Int) -> CGFloat {
        CGFloat(min(max(hours - day * 24, 0), 24)) / 24
    }
}

private struct EffortView: View {
    let info: PlanInfo

    var body: some View {
        HStack(spacing: 3) {
            if info.effort > 0 {
                ForEach(0..<4, id: \.self) { i in
                    Capsule()
                        .fill(i < info.effort ? Color.accentColor : Color(.systemFill))
                        .frame(width: 12, height: 5)
                }
                .accessibilityHidden(true)
                Spacer().frame(width: 4)
            }
            Text(info.level).font(.caption.weight(.semibold))
        }
    }
}
