import ActivityKit
import AlarmKit
import Foundation
import SwiftUI

/// Turns a `RepeatAlarm` into AlarmKit alarms. Each ring of a series is one system alarm:
/// repeating alarms use weekly relative schedules (so they keep working even if the app is
/// never opened again), one-time alarms use fixed dates.
enum AlarmService {
    typealias Configuration = AlarmManager.AlarmConfiguration<RepeatAlarmMetadata>

    enum Plan: Equatable {
        case fixed(Date)
        case weekly(hour: Int, minute: Int, weekdays: [Int])
    }

    /// What should be scheduled for this alarm right now.
    static func plan(for alarm: RepeatAlarm, now: Date = Date(), calendar: Calendar = .current) -> [Plan] {
        guard alarm.enabled else { return [] }
        if alarm.isOneTime {
            guard let next = alarm.nextRing(after: now, calendar: calendar) else { return [] }
            let day = calendar.startOfDay(for: next.seriesStart)
            return alarm.series(startingOn: day, calendar: calendar)
                .filter { $0 > now }
                .prefix(RepeatAlarm.maxRingsPerSeries)
                .map { .fixed($0) }
        }
        // Group rings that share a wall-clock time; a ring after midnight shifts its weekdays.
        var plans: [Plan] = []
        for ring in alarm.ringTimes.prefix(RepeatAlarm.maxRingsPerSeries) {
            let weekdays = alarm.days.map { (($0 - 1 + ring.dayOffset) % 7) + 1 }.sorted()
            plans.append(.weekly(hour: ring.hour, minute: ring.minute, weekdays: weekdays))
        }
        return plans
    }

    static func schedule(_ alarm: RepeatAlarm) async throws -> [UUID] {
        var ids: [UUID] = []
        do {
            for plan in plan(for: alarm) {
                let id = UUID()
                _ = try await AlarmManager.shared.schedule(id: id, configuration: configuration(for: alarm, plan: plan))
                ids.append(id)
            }
        } catch {
            cancel(ids)
            throw error
        }
        return ids
    }

    static func cancel(_ ids: [UUID]) {
        for id in ids { try? AlarmManager.shared.cancel(id: id) }
    }

    private static func configuration(for alarm: RepeatAlarm, plan: Plan) -> Configuration {
        let title = alarm.label.isEmpty ? L.t("alarm") : alarm.label
        let stop = AlarmButton(text: LocalizedStringResource(stringLiteral: L.t("stop")), textColor: .white, systemImageName: "stop.fill")
        let alert: AlarmPresentation.Alert
        if alarm.snoozeMinutes > 0 {
            let snooze = AlarmButton(text: LocalizedStringResource(stringLiteral: L.t("snooze")), textColor: .white, systemImageName: "zzz")
            alert = AlarmPresentation.Alert(
                title: LocalizedStringResource(stringLiteral: title),
                stopButton: stop,
                secondaryButton: snooze,
                secondaryButtonBehavior: .countdown
            )
        } else {
            alert = AlarmPresentation.Alert(title: LocalizedStringResource(stringLiteral: title), stopButton: stop)
        }
        let countdown = AlarmPresentation.Countdown(
            title: LocalizedStringResource(stringLiteral: L.t("snoozing_title", title)),
            pauseButton: AlarmButton(text: LocalizedStringResource(stringLiteral: L.t("pause")), textColor: .white, systemImageName: "pause.fill")
        )
        let paused = AlarmPresentation.Paused(
            title: LocalizedStringResource(stringLiteral: L.t("snooze_paused")),
            resumeButton: AlarmButton(text: LocalizedStringResource(stringLiteral: L.t("resume")), textColor: .white, systemImageName: "play.fill")
        )
        let attributes = AlarmAttributes<RepeatAlarmMetadata>(
            presentation: AlarmPresentation(alert: alert, countdown: countdown, paused: paused),
            metadata: RepeatAlarmMetadata(label: alarm.label),
            tintColor: Brand.accent
        )
        let countdownDuration = alarm.snoozeMinutes > 0
            ? Alarm.CountdownDuration(preAlert: nil, postAlert: TimeInterval(alarm.snoozeMinutes * 60))
            : nil

        let schedule: Alarm.Schedule
        switch plan {
        case .fixed(let date):
            schedule = .fixed(date)
        case let .weekly(hour, minute, weekdays):
            schedule = .relative(.init(
                time: .init(hour: hour, minute: minute),
                repeats: .weekly(weekdays.map(localeWeekday))
            ))
        }

        return Configuration(
            countdownDuration: countdownDuration,
            schedule: schedule,
            attributes: attributes,
            stopIntent: nil,
            secondaryIntent: nil,
            sound: .default
        )
    }

    private static func localeWeekday(_ calendarWeekday: Int) -> Locale.Weekday {
        switch calendarWeekday {
        case 1: return .sunday
        case 2: return .monday
        case 3: return .tuesday
        case 4: return .wednesday
        case 5: return .thursday
        case 6: return .friday
        default: return .saturday
        }
    }
}
