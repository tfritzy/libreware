import XCTest
@testable import Daybreak

final class FastTests: XCTestCase {
    private let now = Date(timeIntervalSince1970: 1_800_000_000)
    private let hour: TimeInterval = 3600

    private func done(_ id: String, startHoursAgo: Double, hours: Double, goalHours: Int = 16) -> Fast {
        let start = now.addingTimeInterval(-startHoursAgo * hour)
        return Fast(id: id, start: start, end: start.addingTimeInterval(hours * hour), goalMinutes: goalHours * 60)
    }

    func testRunningFastProgress() {
        let f = Fast(id: "a", start: now.addingTimeInterval(-12 * hour), goalMinutes: 16 * 60)
        XCTAssertTrue(f.isActive)
        XCTAssertEqual(f.duration(now: now), 12 * hour)
        XCTAssertEqual(f.progress(now: now), 0.75, accuracy: 0.0001)
        XCTAssertFalse(f.reachedGoal(now: now))
        XCTAssertEqual(f.goalAt, now.addingTimeInterval(4 * hour))
        XCTAssertTrue(f.reachedGoal(now: now.addingTimeInterval(4 * hour)))
    }

    func testFinishedFastStopsCounting() {
        let f = done("a", startHoursAgo: 30, hours: 17)
        XCTAssertEqual(f.duration(now: now), 17 * hour)
        XCTAssertEqual(f.duration(now: now.addingTimeInterval(100 * hour)), 17 * hour)
        XCTAssertTrue(f.reachedGoal(now: now))
    }

    func testStartInFutureIsRejected() {
        XCTAssertEqual(FastRules.validate(Fast(id: "a", start: now.addingTimeInterval(60)), others: [], now: now), .inFuture)
        XCTAssertEqual(FastRules.validate(Fast(id: "a", start: now.addingTimeInterval(-hour), end: now.addingTimeInterval(60)), others: [], now: now), .inFuture)
    }

    func testEndMustFollowStart() {
        let start = now.addingTimeInterval(-hour)
        XCTAssertEqual(FastRules.validate(Fast(id: "a", start: start, end: start), others: [], now: now), .endBeforeStart)
        XCTAssertEqual(FastRules.validate(Fast(id: "a", start: start, end: start.addingTimeInterval(-hour)), others: [], now: now), .endBeforeStart)
    }

    func testOverlongFastIsRejected() {
        let f = Fast(id: "a", start: now.addingTimeInterval(-8 * 24 * hour), end: now.addingTimeInterval(-hour))
        XCTAssertEqual(FastRules.validate(f, others: [], now: now), .tooLong)
        XCTAssertNil(FastRules.validate(Fast(id: "a", start: now.addingTimeInterval(-72 * hour), end: now), others: [], now: now))
    }

    func testOverlapsAreRejected() {
        let existing = [done("x", startHoursAgo: 40, hours: 16)]
        let inside = Fast(id: "a", start: now.addingTimeInterval(-35 * hour), end: now.addingTimeInterval(-30 * hour))
        XCTAssertEqual(FastRules.validate(inside, others: existing, now: now), .overlaps)
        let touching = Fast(id: "a", start: now.addingTimeInterval(-24 * hour), end: now.addingTimeInterval(-10 * hour))
        XCTAssertNil(FastRules.validate(touching, others: existing, now: now))
        let running = [Fast(id: "r", start: now.addingTimeInterval(-5 * hour))]
        XCTAssertEqual(FastRules.validate(Fast(id: "a", start: now.addingTimeInterval(-3 * hour), end: now.addingTimeInterval(-2 * hour)), others: running, now: now), .overlaps)
        XCTAssertNil(FastRules.validate(Fast(id: "a", start: now.addingTimeInterval(-9 * hour), end: now.addingTimeInterval(-6 * hour)), others: running, now: now))
    }

    func testEditingAFastDoesNotOverlapItself() {
        var f = done("a", startHoursAgo: 30, hours: 16)
        let original = f
        f.end = f.end?.addingTimeInterval(hour)
        XCTAssertNil(FastRules.validate(f, others: [original], now: now))
    }

    func testStats() {
        let fasts = [
            done("1", startHoursAgo: 200, hours: 14),
            done("2", startHoursAgo: 150, hours: 18),
            done("3", startHoursAgo: 100, hours: 16),
            Fast(id: "live", start: now.addingTimeInterval(-2 * hour)),
        ]
        let s = FastHistory.stats(fasts)
        XCTAssertEqual(s.completed, 3)
        XCTAssertEqual(s.averageRecent, 16 * hour)
        XCTAssertEqual(s.longest, 18 * hour)
        XCTAssertEqual(s.goalsMet, 2)
        XCTAssertEqual(FastHistory.active(fasts)?.id, "live")
        XCTAssertEqual(FastHistory.recent(fasts).map(\.id), ["1", "2", "3"])
        XCTAssertEqual(FastHistory.lastEnd(fasts), fasts[2].end)
    }

    func testAverageUsesTheLastSeven() {
        let fasts = (1...10).map { i in done("\(i)", startHoursAgo: 300 - Double(i) * 24, hours: i <= 3 ? 30 : 16) }
        XCTAssertEqual(FastHistory.stats(fasts).averageRecent, 16 * hour)
        XCTAssertEqual(FastHistory.recent(fasts).count, 7)
        XCTAssertEqual(FastHistory.recent(fasts).last?.id, "10")
    }

    func testEmptyStats() {
        let s = FastHistory.stats([])
        XCTAssertEqual(s.completed, 0)
        XCTAssertNil(s.averageRecent)
        XCTAssertNil(s.longest)
    }

    func testPlanNames() {
        XCTAssertEqual(Plans.ratio(16 * 60), "16:8")
        XCTAssertEqual(Plans.ratio(23 * 60), "23:1")
        XCTAssertNil(Plans.ratio(24 * 60))
        XCTAssertNil(Plans.ratio(36 * 60))
        XCTAssertNil(Plans.ratio(16 * 60 + 30))
        XCTAssertTrue(Plans.isPreset(18 * 60))
        XCTAssertFalse(Plans.isPreset(17 * 60))
        XCTAssertEqual(Plans.clampHours(500), Plans.maxHours)
        XCTAssertEqual(Plans.clampHours(0), Plans.minHours)
    }

    func testEveryPresetPlanHasGuidance() {
        for hours in Plans.presetHours {
            XCTAssertNotNil(Format.planInfo(hours * 60), "\(hours) h")
        }
        XCTAssertEqual(Format.planInfo(20 * 60)?.effort, 3)
        XCTAssertNil(Format.planInfo(17 * 60))
    }
}

final class CsvTests: XCTestCase {
    private let zone = TimeZone(identifier: "America/Chicago")!
    private var t0: Date {
        var c = Calendar(identifier: .gregorian)
        c.timeZone = zone
        return c.date(from: DateComponents(year: 2026, month: 12, day: 14, hour: 20, minute: 30))!
    }
    private let hour: TimeInterval = 3600

    func testExportFormat() {
        let csv = Csv.export([
            Fast(id: "a", start: t0, end: t0.addingTimeInterval(16 * hour + 12 * 60), goalMinutes: 960, note: "Felt good"),
            Fast(id: "b", start: t0.addingTimeInterval(40 * hour)),
        ], zone: zone)
        XCTAssertEqual(csv, "start,end,goal_minutes,note\n2026-12-14T20:30:00-06:00,2026-12-15T12:42:00-06:00,960,Felt good\n2026-12-16T12:30:00-06:00,,960,\n")
    }

    func testRoundTrip() {
        let fasts = [
            Fast(id: "a", start: t0, end: t0.addingTimeInterval(16 * hour), goalMinutes: 960),
            Fast(id: "b", start: t0.addingTimeInterval(30 * hour), end: t0.addingTimeInterval(48 * hour), goalMinutes: 18 * 60,
                 note: "Hungry at 10, \"fine\" after\nSecond line"),
            Fast(id: "c", start: t0.addingTimeInterval(50 * hour), end: t0.addingTimeInterval(66 * hour), goalMinutes: 960, note: " spaces "),
        ]
        let rows = Csv.parse(Csv.export(fasts, zone: zone))!
        let merged = Csv.merge(existing: [], rows: rows, now: t0.addingTimeInterval(100 * hour))
        XCTAssertEqual(merged.added, 3)
        XCTAssertEqual(merged.fasts.map(\.note), fasts.map(\.note))
        XCTAssertEqual(merged.fasts.map(\.start), fasts.map(\.start))
        XCTAssertEqual(merged.fasts.map(\.end), fasts.map(\.end))
        XCTAssertEqual(merged.fasts.map(\.goalMinutes), fasts.map(\.goalMinutes))
    }

    func testImportSkipsDuplicatesAndOverlaps() {
        let existing = [Fast(id: "a", start: t0, end: t0.addingTimeInterval(16 * hour), goalMinutes: 960)]
        let text = "start,end,goal_minutes\r\n" +
            "2026-12-14T20:30:00-06:00,2026-12-15T12:30:00-06:00,960\r\n" +
            "2026-12-15T10:00:00-06:00,2026-12-15T20:00:00-06:00,960\r\n" +
            "2026-12-16T02:30:00Z,2026-12-16T18:30:00Z,960\r\n"
        let merged = Csv.merge(existing: existing, rows: Csv.parse(text)!, now: t0.addingTimeInterval(100 * hour))
        XCTAssertEqual(merged.added, 1)
        XCTAssertEqual(merged.skipped, 2)
        XCTAssertEqual(merged.fasts.count, 2)
    }

    func testRejectsOtherFiles() {
        XCTAssertNil(Csv.parse(""))
        XCTAssertNil(Csv.parse("name,amount\nx,1\n"))
        XCTAssertNil(Csv.parse("start,end,goal_minutes\nnot a date,,960\n"))
        XCTAssertNil(Csv.parse("start,end,goal_minutes\n2026-12-14T20:30:00-06:00,,0\n"))
        XCTAssertNil(Csv.parse("start,end,goal_minutes,note\n2026-12-14T20:30:00-06:00,,960\n"))
        XCTAssertNil(Csv.parse("start,end,goal_minutes,note\n2026-12-14T20:30:00-06:00,,960,\"open\n"))
        XCTAssertEqual(Csv.parse("\u{FEFF}start,end,goal_minutes\n")?.count, 0)
        XCTAssertEqual(Csv.parse("\u{FEFF}start,end,goal_minutes,note\n")?.count, 0)
    }

    func testImportsTheOlderFormatWithoutNotes() {
        let rows = Csv.parse("start,end,goal_minutes\n2026-12-14T20:30:00-06:00,2026-12-15T12:30:00-06:00,960\n")
        XCTAssertEqual(rows, [Csv.Row(start: t0, end: t0.addingTimeInterval(16 * hour), goalMinutes: 960, note: "")])
    }

    func testQuotedFields() {
        XCTAssertEqual(CsvFormat.records("a,\"b,c\",\"d\"\"e\",\n")!, [["a", "b,c", "d\"e", ""]])
        XCTAssertEqual(CsvFormat.escape("x,y"), "\"x,y\"")
        XCTAssertEqual(CsvFormat.escape("plain"), "plain")
    }

    func testOldSavedFastsStillDecode() throws {
        let json = #"[{"id":"a","start":0,"end":3600,"goalMinutes":960}]"#
        let fasts = try JSONDecoder().decode([Fast].self, from: Data(json.utf8))
        XCTAssertEqual(fasts.first?.note, "")
    }
}

final class StreakTests: XCTestCase {
    private var calendar: Calendar = {
        var c = Calendar(identifier: .gregorian)
        c.timeZone = TimeZone(identifier: "America/Chicago")!
        return c
    }()

    private func at(_ day: Int, _ hour: Int) -> Date {
        calendar.date(from: DateComponents(year: 2026, month: 12, day: day, hour: hour))!
    }

    private func fast(_ id: String, _ day: Int, _ hour: Int, _ hours: Int, goal: Int = 16) -> Fast {
        let start = at(day, hour)
        return Fast(id: id, start: start, end: start.addingTimeInterval(TimeInterval(hours * 3600)), goalMinutes: goal * 60)
    }

    func testCountsDaysEndingWithAMetGoal() {
        let fasts = [fast("a", 10, 20, 16), fast("b", 11, 20, 16), fast("c", 12, 20, 17), fast("d", 13, 20, 16)]
        XCTAssertEqual(FastHistory.streak(fasts, now: at(14, 18), calendar: calendar), 4)
        XCTAssertEqual(FastHistory.streak(fasts, now: at(15, 9), calendar: calendar), 4)
        XCTAssertEqual(FastHistory.streak(fasts, now: at(16, 9), calendar: calendar), 0)
    }

    func testMissedGoalBreaksTheStreak() {
        let fasts = [fast("a", 10, 20, 16), fast("b", 11, 20, 12), fast("c", 12, 20, 16)]
        XCTAssertEqual(FastHistory.streak(fasts, now: at(13, 18), calendar: calendar), 1)
    }

    func testLongFastCountsTheDaysInside() {
        let fasts = [fast("a", 9, 20, 16), fast("b", 10, 20, 72, goal: 72)]
        XCTAssertEqual(FastHistory.streak(fasts, now: at(13, 21), calendar: calendar), 4)
    }

    func testMorningFastsCountOnTheDayTheyMostlyCover() {
        let fasts = [fast("a", 10, 7, 18), fast("b", 11, 7, 16), fast("c", 12, 7, 18), fast("d", 13, 7, 16)]
        XCTAssertEqual(FastHistory.streak(fasts, now: at(14, 10), calendar: calendar), 4)
    }

    func testRunningFastKeepsTheStreakAlive() {
        let done = [fast("a", 11, 15, 16), fast("b", 12, 15, 16)]
        let fasts = done + [Fast(id: "live", start: at(13, 15), end: nil, goalMinutes: 16 * 60)]
        XCTAssertEqual(FastHistory.streak(fasts, now: at(14, 4), calendar: calendar), 2)
        XCTAssertEqual(FastHistory.streak(done, now: at(14, 4), calendar: calendar), 0)
    }

    func testEveryOtherDayIsNotAStreak() {
        let fasts = [fast("a", 10, 20, 16), fast("b", 12, 20, 16)]
        XCTAssertEqual(FastHistory.streak(fasts, now: at(13, 18), calendar: calendar), 1)
    }
}

final class WeightTests: XCTestCase {
    private let zone = TimeZone(identifier: "America/Chicago")!
    private var t0: Date {
        var c = Calendar(identifier: .gregorian)
        c.timeZone = zone
        return c.date(from: DateComponents(year: 2026, month: 12, day: 1, hour: 7))!
    }
    private let day: TimeInterval = 86400

    func testParsesNumbersInEitherUnit() {
        XCTAssertEqual(WeightLog.parse("72.5", unit: .kg)!, 72.5, accuracy: 1e-9)
        XCTAssertEqual(WeightLog.parse(" 72,5 ", unit: .kg)!, 72.5, accuracy: 1e-9)
        XCTAssertEqual(WeightLog.parse("٧٢٫٥", unit: .kg)!, 72.5, accuracy: 1e-9)
        XCTAssertEqual(WeightLog.parse("200", unit: .lb)!, 90.7184, accuracy: 1e-4)
    }

    func testRejectsBadWeights() {
        for text in ["", "abc", "72.555", "-70", "5", "900"] {
            XCTAssertNil(WeightLog.parse(text, unit: .kg), text)
        }
        XCTAssertNil(WeightLog.parse("1000", unit: .lb))
    }

    func testChangeOverTheLastThirtyDays() {
        let entries = [
            WeightEntry(id: "a", time: t0.addingTimeInterval(-40 * day), kg: 90),
            WeightEntry(id: "b", time: t0.addingTimeInterval(-25 * day), kg: 85),
            WeightEntry(id: "c", time: t0.addingTimeInterval(-10 * day), kg: 83),
            WeightEntry(id: "d", time: t0, kg: 82.4),
        ]
        let change = WeightLog.change(entries)!
        XCTAssertEqual(change.kg, -2.6, accuracy: 1e-9)
        XCTAssertEqual(change.since, t0.addingTimeInterval(-25 * day))
        XCTAssertEqual(WeightLog.sorted(entries).map(\.id), ["d", "c", "b", "a"])
        XCTAssertNil(WeightLog.change([WeightEntry(id: "a", time: t0, kg: 80)]))
    }

    func testCsvRoundTrip() {
        let entries = [WeightEntry(id: "a", time: t0, kg: 82.4), WeightEntry(id: "b", time: t0.addingTimeInterval(day), kg: 90.718474)]
        let text = WeightCsv.export(entries, zone: zone)
        XCTAssertEqual(text, "time,weight_kg\n2026-12-01T07:00:00-06:00,82.4\n2026-12-02T07:00:00-06:00,90.72\n")
        let merged = WeightCsv.merge(existing: [], rows: WeightCsv.parse(text)!, now: t0.addingTimeInterval(2 * day))
        XCTAssertEqual(merged.added, 2)
        XCTAssertEqual(merged.entries.map(\.kg), [82.4, 90.72])
    }

    func testCsvSkipsDuplicatesAndFutureEntries() {
        let existing = [WeightEntry(id: "a", time: t0, kg: 82.4)]
        let text = "time,weight_kg\n2026-12-01T07:00:00-06:00,82.4\n2026-12-03T07:00:00-06:00,82.0\n2026-12-30T07:00:00-06:00,81\n"
        let merged = WeightCsv.merge(existing: existing, rows: WeightCsv.parse(text)!, now: t0.addingTimeInterval(5 * day))
        XCTAssertEqual(merged.added, 1)
        XCTAssertEqual(merged.skipped, 2)
        XCTAssertNil(WeightCsv.parse("start,end,goal_minutes,note\n"))
        XCTAssertNil(WeightCsv.parse("time,weight_kg\n2026-12-01T07:00:00-06:00,5\n"))
    }
}

final class ReminderTests: XCTestCase {
    private var calendar: Calendar = {
        var c = Calendar(identifier: .gregorian)
        c.timeZone = TimeZone(identifier: "America/Chicago")!
        return c
    }()

    private func at(_ day: Int, _ hour: Int, _ minute: Int = 0) -> Date {
        calendar.date(from: DateComponents(year: 2026, month: 12, day: day, hour: hour, minute: minute))!
    }

    func testNextReminder() {
        XCTAssertEqual(Reminder.next(after: at(16, 9), minuteOfDay: 20 * 60, days: Reminder.allDays, calendar: calendar), at(16, 20))
        XCTAssertEqual(Reminder.next(after: at(16, 20), minuteOfDay: 20 * 60, days: Reminder.allDays, calendar: calendar), at(17, 20))
        let wednesday = Reminder.toggle(0, weekday: 4)
        XCTAssertEqual(Reminder.next(after: at(16, 21), minuteOfDay: 20 * 60, days: wednesday, calendar: calendar), at(23, 20))
        XCTAssertNil(Reminder.next(after: at(16, 9), minuteOfDay: 20 * 60, days: 0, calendar: calendar))
    }

    func testDayBitsMatchAndroid() {
        XCTAssertEqual(Reminder.bit(2), 1)
        XCTAssertEqual(Reminder.bit(1), 1 << 6)
        XCTAssertEqual(Reminder.bit(7), 1 << 5)
        XCTAssertTrue(Reminder.includes(Reminder.allDays, weekday: 1))
    }
}
