import SwiftUI

/// Asks for AlarmKit access, or explains how to turn it back on in Settings.
struct SetupView: View {
    @Environment(AlarmStore.self) private var store
    @Environment(\.openURL) private var openURL
    @Environment(\.dismiss) private var dismiss
    var onSkip: (() -> Void)?
    var presentedAsSheet = false

    var body: some View {
        VStack(alignment: .leading, spacing: 0) {
            Spacer()
            Image(systemName: "alarm")
                .font(.system(size: 44, weight: .light))
                .foregroundStyle(Brand.accent)
                .padding(.bottom, 28)

            Text(store.authorization == .denied ? "Alarms are turned off" : "Let your alarms ring")
                .font(.largeTitle.weight(.semibold))
                .padding(.bottom, 12)

            Text(bodyText)
                .font(.body)
                .foregroundStyle(.secondary)
                .fixedSize(horizontal: false, vertical: true)

            VStack(alignment: .leading, spacing: 16) {
                Point(icon: "speaker.wave.2", text: "Rings even in Silent mode and Focus")
                Point(icon: "lock", text: "Full-screen alert on the Lock Screen")
                Point(icon: "zzz", text: "Snooze from the alert or Dynamic Island")
            }
            .padding(.top, 32)

            Spacer()
            Spacer()

            Button {
                Task {
                    if store.authorization == .denied {
                        if let url = URL(string: UIApplication.openSettingsURLString) { openURL(url) }
                    } else if await store.requestAuthorization(), presentedAsSheet {
                        dismiss()
                    }
                }
            } label: {
                Text(store.authorization == .denied ? "Open Settings" : "Allow Alarms")
                    .font(.headline)
                    .frame(maxWidth: .infinity)
                    .padding(.vertical, 6)
            }
            .buttonStyle(.borderedProminent)
            .buttonBorderShape(.capsule)
            .controlSize(.large)

            if let onSkip {
                Button("Not now", action: onSkip)
                    .font(.subheadline)
                    .frame(maxWidth: .infinity)
                    .padding(.top, 14)
                    .foregroundStyle(.secondary)
            }
        }
        .padding(.horizontal, 28)
        .padding(.bottom, 16)
        .onAppear { store.refreshAuthorization() }
    }

    private var bodyText: String {
        if store.authorization == .denied {
            return "Simple Repeat Alarm can't ring without alarm access. Open Settings, then turn on Alarms for Repeat Alarm."
        }
        return "iOS asks once for permission to schedule alarms. Without it, nothing can ring."
    }
}

private struct Point: View {
    let icon: String
    let text: String

    var body: some View {
        HStack(spacing: 14) {
            Image(systemName: icon)
                .font(.body.weight(.medium))
                .foregroundStyle(Brand.accent)
                .frame(width: 24)
            Text(text).font(.callout)
        }
    }
}
