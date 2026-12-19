import XCTest

final class AppFlowUITests: XCTestCase {
    private var app: XCUIApplication!

    override func setUp() {
        continueAfterFailure = false
        app = XCUIApplication()
        app.launchArguments = [
            "-resetForUITests",
            "-AppleLanguages", "(en)",
            "-AppleLocale", "en_US",
            "-askedNotifications", "YES",
            "-weightUnit", "kg",
        ]
        app.launch()
    }

    private func snap(_ name: String) {
        let attachment = XCTAttachment(screenshot: app.screenshot())
        attachment.name = name
        attachment.lifetime = .keepAlways
        add(attachment)
    }

    private func any(containing text: String) -> XCUIElement {
        app.descendants(matching: .any).matching(NSPredicate(format: "label CONTAINS %@", text)).firstMatch
    }

    private func button(startingWith text: String) -> XCUIElement {
        app.buttons.matching(NSPredicate(format: "label BEGINSWITH %@", text)).firstMatch
    }

    private func expect(_ element: XCUIElement, _ message: String = "", file: StaticString = #filePath, line: UInt = #line) {
        let found = element.waitForExistence(timeout: 5)
        if !found { print("UI HIERARCHY at line \(line):\n\(app.debugDescription)") }
        XCTAssertTrue(found, message, file: file, line: line)
    }

    private func type(_ text: String, into identifier: String) {
        let field = app.descendants(matching: .any).matching(identifier: identifier).firstMatch
        expect(field, identifier)
        field.tap()
        field.typeText(text)
    }

    private func confirm(_ label: String) {
        let sheetButton = app.sheets.buttons[label].firstMatch
        if sheetButton.waitForExistence(timeout: 3) {
            sheetButton.tap()
        } else {
            let matches = app.buttons.matching(identifier: label)
            matches.element(boundBy: matches.count - 1).tap()
        }
    }

    private func openSettings() {
        app.navigationBars.buttons["Settings"].firstMatch.tap()
        expect(app.navigationBars["Settings"])
    }

    func testStartNoteAndEndAFast() {
        expect(any(containing: "Not fasting"))
        snap("timer_idle")

        app.buttons["Start fast"].tap()
        expect(app.buttons["End fast"])
        expect(any(containing: "Fasting"))

        button(startingWith: "Note").tap()
        type("Felt fine all morning", into: "note_field")
        snap("note_editor")
        app.navigationBars.buttons["Save"].tap()
        expect(any(containing: "Felt fine all morning"))
        snap("timer_running")

        app.buttons["End fast"].tap()
        expect(app.alerts["End your fast early?"])
        snap("end_early")
        app.alerts.buttons["Keep fasting"].tap()
        expect(app.buttons["End fast"])

        app.buttons["End fast"].tap()
        app.alerts.buttons["End fast"].tap()
        expect(app.buttons["Start fast"])
        expect(any(containing: "Since last fast"))
        expect(button(startingWith: "Last fast"))

        app.tabBars.buttons["History"].tap()
        expect(any(containing: "Felt fine all morning"))
        expect(any(containing: "Streak"))
        snap("history")
    }

    func testChangeThePlan() {
        button(startingWith: "Plan").tap()
        button(startingWith: "18:6").tap()
        app.navigationBars.buttons["Save"].tap()
        expect(button(startingWith: "Plan, 18:6"))

        app.buttons["Start fast"].tap()
        button(startingWith: "Goal").tap()
        let stepper = app.steppers.firstMatch
        for _ in 0..<4 where !(stepper.exists && stepper.isHittable) { app.swipeUp() }
        expect(stepper)
        let increment = stepper.buttons.element(boundBy: stepper.buttons.count - 1)
        for _ in 0..<10 { increment.tap() }
        expect(any(containing: "28 h"))
        expect(any(containing: "Fasts longer than 24 hours"))
        snap("plan_custom")
        app.navigationBars.buttons["Save"].tap()
        expect(button(startingWith: "Goal, 28 h"))
    }

    func testAddEditAndDeleteAPastFast() {
        app.tabBars.buttons["History"].tap()
        expect(any(containing: "No fasts yet"))
        snap("history_empty")

        app.buttons["Add past fast"].firstMatch.tap()
        type("Long walk", into: "note_field")
        snap("add_past_fast")
        app.navigationBars.buttons["Save"].tap()
        expect(any(containing: "Long walk"))
        expect(any(containing: "1 day"))

        any(containing: "Long walk").tap()
        expect(app.navigationBars["Edit fast"])
        app.buttons["Delete fast"].firstMatch.tap()
        confirm("Delete fast")
        expect(any(containing: "No fasts yet"))
    }

    func testLogAndEditWeight() {
        app.tabBars.buttons["Weight"].tap()
        expect(any(containing: "No weights yet"))
        snap("weight_empty")

        app.buttons["Log weight"].firstMatch.tap()
        type("5", into: "weight_field")
        app.navigationBars.buttons["Save"].tap()
        expect(any(containing: "Enter a weight between"))
        snap("weight_error")

        let field = app.descendants(matching: .any).matching(identifier: "weight_field").firstMatch
        field.tap()
        field.typeText(XCUIKeyboardKey.delete.rawValue)
        field.typeText("82.5")
        app.navigationBars.buttons["Save"].tap()
        expect(any(containing: "82.5 kg"))
        snap("weight")

        any(containing: "82.5 kg").tap()
        expect(app.navigationBars["Edit weight"])
        app.buttons["Delete"].firstMatch.tap()
        confirm("Delete")
        expect(any(containing: "No weights yet"))

        app.buttons["Log weight"].firstMatch.tap()
        type("80", into: "weight_field")
        app.navigationBars.buttons["Save"].tap()
        expect(any(containing: "80.0 kg"))

        openSettings()
        button(startingWith: "Weight unit").tap()
        app.buttons["Pounds"].firstMatch.tap()
        app.navigationBars.buttons["Done"].tap()
        expect(any(containing: "176.4 lb"))
    }

    func testReminderSettings() {
        openSettings()
        snap("settings")
        XCTAssertFalse(any(containing: "Days").exists)
        let toggle = app.switches.matching(NSPredicate(format: "label BEGINSWITH %@", "Remind me")).firstMatch
        expect(toggle)
        toggle.coordinate(withNormalizedOffset: CGVector(dx: 0.92, dy: 0.5)).tap()
        let springboard = XCUIApplication(bundleIdentifier: "com.apple.springboard")
        if springboard.alerts.buttons["Allow"].waitForExistence(timeout: 3) {
            springboard.alerts.buttons["Allow"].tap()
        }
        expect(any(containing: "Every day"))

        button(startingWith: "Days").tap()
        app.buttons["Saturday"].firstMatch.tap()
        app.buttons["Sunday"].firstMatch.tap()
        snap("reminder_days")
        app.navigationBars.buttons.element(boundBy: 0).tap()
        expect(any(containing: "Mon, Tue, Wed, Thu, Fri"))
        snap("settings_reminder")
    }
}
