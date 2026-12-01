import ActivityKit
import AlarmKit
import SwiftUI
import WidgetKit

@main
struct AlarmWidgetBundle: WidgetBundle {
    var body: some Widget {
        AlarmLiveActivity()
    }
}

/// Lock Screen and Dynamic Island UI while an alarm is snoozing (AlarmKit countdown).
struct AlarmLiveActivity: Widget {
    var body: some WidgetConfiguration {
        ActivityConfiguration(for: AlarmAttributes<RepeatAlarmMetadata>.self) { context in
            HStack(alignment: .center) {
                VStack(alignment: .leading, spacing: 2) {
                    Text(title(context.attributes))
                        .font(.headline)
                    StatusText(mode: context.state.mode)
                        .font(.subheadline)
                        .foregroundStyle(.secondary)
                }
                Spacer()
                Countdown(mode: context.state.mode)
                    .font(.system(size: 40, weight: .light))
                    .monospacedDigit()
                    .foregroundStyle(Brand.accent)
            }
            .padding(20)
            .activityBackgroundTint(nil)
        } dynamicIsland: { context in
            DynamicIsland {
                DynamicIslandExpandedRegion(.leading) {
                    Label(title(context.attributes), systemImage: "alarm")
                        .font(.headline)
                        .lineLimit(1)
                }
                DynamicIslandExpandedRegion(.trailing) {
                    Countdown(mode: context.state.mode)
                        .font(.title2.weight(.light))
                        .monospacedDigit()
                        .foregroundStyle(Brand.accent)
                }
                DynamicIslandExpandedRegion(.bottom) {
                    StatusText(mode: context.state.mode)
                        .font(.subheadline)
                        .foregroundStyle(.secondary)
                        .frame(maxWidth: .infinity, alignment: .leading)
                }
            } compactLeading: {
                Image(systemName: "zzz").foregroundStyle(Brand.accent)
            } compactTrailing: {
                Countdown(mode: context.state.mode)
                    .monospacedDigit()
                    .frame(maxWidth: 52)
                    .foregroundStyle(Brand.accent)
            } minimal: {
                Image(systemName: "zzz").foregroundStyle(Brand.accent)
            }
            .keylineTint(Brand.accent)
        }
    }

    private func title(_ attributes: AlarmAttributes<RepeatAlarmMetadata>) -> String {
        let label = attributes.metadata?.label ?? ""
        return label.isEmpty ? L.t("alarm") : label
    }
}

private struct Countdown: View {
    let mode: AlarmPresentationState.Mode

    var body: some View {
        switch mode {
        case .countdown(let countdown):
            Text(countdown.fireDate, style: .timer)
                .multilineTextAlignment(.trailing)
        default:
            Image(systemName: "alarm")
        }
    }
}

private struct StatusText: View {
    let mode: AlarmPresentationState.Mode

    var body: some View {
        switch mode {
        case .countdown: Text("snoozing")
        case .paused: Text("snooze_paused")
        default: Text("ringing")
        }
    }
}
