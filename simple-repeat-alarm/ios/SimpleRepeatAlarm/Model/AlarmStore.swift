import AlarmKit
import Foundation
import Observation

@MainActor
@Observable
final class AlarmStore {
    private(set) var alarms: [RepeatAlarm] = []
    private(set) var authorization: AlarmManager.AuthorizationState = AlarmManager.shared.authorizationState
    /// Last scheduling problem, shown to the user.
    var errorMessage: String?

    /// While > 0, system alarms exist that aren't recorded yet, so reconciling must wait.
    private var applying = 0
    private var reconciling = false

    private let fileURL: URL = {
        let dir = FileManager.default.urls(for: .applicationSupportDirectory, in: .userDomainMask)[0]
        try? FileManager.default.createDirectory(at: dir, withIntermediateDirectories: true)
        return dir.appendingPathComponent("alarms.json")
    }()

    init() {
        load()
    }

    var isAuthorized: Bool { authorization == .authorized }

    // MARK: - Permission

    @discardableResult
    func requestAuthorization() async -> Bool {
        do {
            authorization = try await AlarmManager.shared.requestAuthorization()
        } catch {
            authorization = AlarmManager.shared.authorizationState
        }
        if isAuthorized { await reconcile() }
        return isAuthorized
    }

    func refreshAuthorization() {
        authorization = AlarmManager.shared.authorizationState
    }

    // MARK: - Editing

    /// Saves (and enables) an alarm; returns the "Alarm set for ..." message.
    func save(_ alarm: RepeatAlarm) async -> String? {
        var alarm = alarm
        alarm.enabled = true
        await apply(alarm)
        return alarmSetMessage(for: alarm)
    }

    func setEnabled(_ alarm: RepeatAlarm, _ enabled: Bool) async -> String? {
        var alarm = alarm
        alarm.enabled = enabled
        await apply(alarm)
        return enabled ? alarmSetMessage(for: alarm) : nil
    }

    func delete(_ alarm: RepeatAlarm) {
        AlarmService.cancel(alarm.scheduledIDs)
        alarms.removeAll { $0.id == alarm.id }
        persist()
    }

    /// Re-adds a deleted alarm (undo).
    func restore(_ alarm: RepeatAlarm) async {
        var alarm = alarm
        alarm.scheduledIDs = []
        await apply(alarm)
    }

    /// Stores the alarm and replaces its system alarms with a fresh schedule.
    private func apply(_ alarm: RepeatAlarm) async {
        applying += 1
        defer { applying -= 1 }
        var alarm = alarm
        let old = alarms.first { $0.id == alarm.id }?.scheduledIDs ?? alarm.scheduledIDs
        AlarmService.cancel(old)
        alarm.scheduledIDs = []
        alarm.oneShotLastRing = nil
        upsert(alarm)

        guard alarm.enabled else { return }
        if !isAuthorized {
            if authorization == .notDetermined { await requestAuthorization() }
            guard isAuthorized else { return }
        }
        do {
            alarm.scheduledIDs = try await AlarmService.schedule(alarm)
            if alarm.isOneTime, case .fixed(let last)? = AlarmService.plan(for: alarm).last {
                alarm.oneShotLastRing = last
            }
        } catch {
            errorMessage = "Couldn't schedule this alarm. \(error.localizedDescription)"
        }
        upsert(alarm)
    }

    private func upsert(_ alarm: RepeatAlarm) {
        if let i = alarms.firstIndex(where: { $0.id == alarm.id }) {
            alarms[i] = alarm
        } else {
            alarms.append(alarm)
        }
        alarms.sort { ($0.hour, $0.minute, $0.createdAt) < ($1.hour, $1.minute, $1.createdAt) }
        persist()
    }

    // MARK: - Sync with the system

    /// Keeps our alarms and AlarmKit in agreement: removes orphans, turns off finished one-time
    /// alarms and re-creates anything missing.
    func reconcile() async {
        refreshAuthorization()
        guard applying == 0, !reconciling else { return }
        reconciling = true
        defer { reconciling = false }
        guard isAuthorized, let system = try? AlarmManager.shared.alarms else { return }
        let systemIDs = Set(system.map(\.id))
        let known = Set(alarms.flatMap(\.scheduledIDs))
        AlarmService.cancel(Array(systemIDs.subtracting(known)))

        let now = Date()
        for alarm in alarms where alarm.enabled {
            let live = alarm.scheduledIDs.filter { systemIDs.contains($0) }
            if alarm.isOneTime {
                let finished = live.isEmpty && (alarm.oneShotLastRing ?? .distantPast) <= now
                if finished {
                    var done = alarm
                    done.enabled = false
                    done.scheduledIDs = []
                    upsert(done)
                } else if live.count != alarm.scheduledIDs.count {
                    var a = alarm
                    a.scheduledIDs = live
                    upsert(a)
                }
            } else if live.count != alarm.scheduledIDs.count || alarm.scheduledIDs.isEmpty {
                await apply(alarm)
            }
        }
    }

    /// Runs for the app's lifetime, reacting to alarms firing or being stopped.
    func observe() async {
        await reconcile()
        for await _ in AlarmManager.shared.alarmUpdates {
            await reconcile()
        }
    }

    // MARK: - Persistence

    private func load() {
        guard let data = try? Data(contentsOf: fileURL) else { return }
        alarms = (try? JSONDecoder().decode([RepeatAlarm].self, from: data)) ?? []
    }

    private func persist() {
        do {
            let data = try JSONEncoder().encode(alarms)
            try data.write(to: fileURL, options: [.atomic, .completeFileProtectionUntilFirstUserAuthentication])
        } catch {
            errorMessage = "Couldn't save alarms. \(error.localizedDescription)"
        }
    }

    // MARK: - Helpers

    func nextRingDate(for alarm: RepeatAlarm, now: Date = Date()) -> Date? {
        guard alarm.enabled else { return nil }
        if alarm.isOneTime, !alarm.scheduledIDs.isEmpty || alarm.oneShotLastRing != nil {
            // Only rings that are still scheduled count.
            return alarm.nextRing(after: now).flatMap { ring in
                (alarm.oneShotLastRing.map { ring.date <= $0 } ?? true) ? ring.date : nil
            }
        }
        return alarm.nextRing(after: now)?.date
    }

    private func alarmSetMessage(for alarm: RepeatAlarm) -> String? {
        guard isAuthorized, let next = alarm.nextRing(after: Date())?.date else { return nil }
        return "Alarm set for \(Format.longDuration(from: Date(), to: next)) from now."
    }
}
