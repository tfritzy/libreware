import XCTest
@testable import SimpleRepeatAlarm

final class ScheduleTests: XCTestCase {
    private var cal: Calendar = {
        var c = Calendar(identifier: .gregorian)
        c.timeZone = TimeZone(identifier: "America/New_York")!
        return c
    }()

    // 2026-11-25 is a Wednesday.
    private func at(_ day: Int, _ h: Int, _ m: Int) -> Date {
        cal.date(from: DateComponents(year: 2026, month: 11, day: day, hour: h, minute: m))!
    }

    private func alarm(_ configure: (inout RepeatAlarm) -> Void) -> RepeatAlarm {
        var a = RepeatAlarm()
        configure(&a)
        return a
    }

    func testOneTimeLaterToday() {
        let a = alarm { $0.hour = 9; $0.minute = 0 }
        XCTAssertEqual(a.nextRing(after: at(25, 8, 0), calendar: cal)?.date, at(25, 9, 0))
    }

    func testOneTimeTomorrowWhenPassed() {
        let a = alarm { $0.hour = 7 }
        XCTAssertEqual(a.nextRing(after: at(25, 8, 0), calendar: cal)?.date, at(26, 7, 0))
    }

    func testWeekdaysSkipWeekend() {
        let a = alarm { $0.hour = 7; $0.days = [2, 6] } // Mon, Fri
        XCTAssertEqual(a.nextRing(after: at(27, 7, 0), calendar: cal)?.date, at(30, 7, 0))
    }

    func testIntervalInsideWindow() {
        let a = alarm { $0.hour = 9; $0.intervalEnabled = true; $0.intervalMinutes = 30; $0.endHour = 17 }
        let ring = a.nextRing(after: at(25, 12, 10), calendar: cal)
        XCTAssertEqual(ring?.date, at(25, 12, 30))
        XCTAssertEqual(ring?.seriesStart, at(25, 9, 0))
        XCTAssertEqual(a.ringsPerSeries, 17)
    }

    func testIntervalAcrossMidnight() {
        let a = alarm {
            $0.hour = 22; $0.days = [4]; $0.intervalEnabled = true; $0.intervalMinutes = 60; $0.endHour = 2
        }
        let ring = a.nextRing(after: at(26, 0, 30), calendar: cal)
        XCTAssertEqual(ring?.date, at(26, 1, 0))
        XCTAssertEqual(ring?.seriesStart, at(25, 22, 0))
    }

    func testFullDayWindowHasNoDuplicate() {
        let a = alarm { $0.hour = 8; $0.intervalEnabled = true; $0.intervalMinutes = 60; $0.endHour = 8 }
        XCTAssertEqual(a.ringsPerSeries, 24)
    }

    func testWeeklyPlanShiftsDaysAfterMidnight() {
        let a = alarm {
            $0.hour = 23; $0.days = [7]; $0.intervalEnabled = true; $0.intervalMinutes = 60; $0.endHour = 0
        }
        let plans = AlarmService.plan(for: a, now: at(25, 12, 0), calendar: cal)
        XCTAssertEqual(plans, [
            .weekly(hour: 23, minute: 0, weekdays: [7]),
            .weekly(hour: 0, minute: 0, weekdays: [1]),
        ])
    }

    func testOneTimePlanOnlyFutureRings() {
        let a = alarm { $0.hour = 9; $0.intervalEnabled = true; $0.intervalMinutes = 60; $0.endHour = 12 }
        let plans = AlarmService.plan(for: a, now: at(25, 10, 30), calendar: cal)
        XCTAssertEqual(plans, [.fixed(at(25, 11, 0)), .fixed(at(25, 12, 0))])
    }
}
