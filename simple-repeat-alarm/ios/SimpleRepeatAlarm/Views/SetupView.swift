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

            Text(LocalizedStringKey(store.authorization == .denied ? "setup_ios_title_denied" : "setup_ios_title"))
                .font(.largeTitle.weight(.semibold))
                .padding(.bottom, 12)

            Text(bodyText)
                .font(.body)
                .foregroundStyle(.secondary)
                .fixedSize(horizontal: false, vertical: true)

            VStack(alignment: .leading, spacing: 16) {
                Point(icon: "speaker.wave.2", text: L.t("setup_ios_point_silent"))
                Point(icon: "lock", text: L.t("setup_ios_point_lock"))
                Point(icon: "zzz", text: L.t("setup_ios_point_snooze"))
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
                Text(LocalizedStringKey(store.authorization == .denied ? "open_settings" : "allow_alarms"))
                    .font(.headline)
                    .frame(maxWidth: .infinity)
                    .padding(.vertical, 6)
            }
            .buttonStyle(.borderedProminent)
            .buttonBorderShape(.capsule)
            .controlSize(.large)

            if let onSkip {
                Button("not_now", action: onSkip)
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
            return L.t("setup_ios_body_denied")
        }
        return L.t("setup_ios_body")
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
