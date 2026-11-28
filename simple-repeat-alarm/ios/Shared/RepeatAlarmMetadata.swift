import AlarmKit
import SwiftUI

/// Data attached to every system alarm, shared by the app and the Live Activity extension.
struct RepeatAlarmMetadata: AlarmMetadata {
    var label: String
}

enum Brand {
    static let accent = Color(red: 0.85, green: 0.31, blue: 0.16)
}
