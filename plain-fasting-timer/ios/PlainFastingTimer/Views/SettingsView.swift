import SwiftUI
import UniformTypeIdentifiers

struct SettingsView: View {
    @Environment(FastStore.self) private var store
    @Environment(WeightStore.self) private var weights
    @Environment(\.dismiss) private var dismiss
    @State private var exporting = false
    @State private var importing = false
    @State private var exportDocument = CsvDocument(text: "")
    @State private var exportName = "fasts.csv"
    @State private var importTarget = ImportTarget.fasts
    @State private var message: String?

    private let sourceURL = URL(string: "https://github.com/tfritzy/libreware/tree/master/plain-fasting-timer")!
    private let privacyURL = URL(string: "https://github.com/tfritzy/libreware/blob/master/plain-fasting-timer/store/privacy-policy.md")!

    var body: some View {
        @Bindable var store = store
        @Bindable var weights = weights
        Form {
            Section {
                NavigationLink {
                    PlanPicker(goalMinutes: store.goalMinutes) { store.goalMinutes = $0 }
                } label: {
                    LabeledContent("default_plan", value: Format.planTitle(store.goalMinutes))
                }
            }

            Section("notifications") {
                Toggle("notify_goal", isOn: $store.notifyGoal)
            }

            Section("reminder") {
                Toggle(isOn: Binding(get: { store.reminderOn }, set: setReminder)) {
                    subtitled("remind_start", "remind_start_sub")
                }
                if store.reminderOn {
                    DatePicker("remind_time", selection: reminderTime, displayedComponents: .hourAndMinute)
                    NavigationLink {
                        ReminderDays(days: $store.reminderDays)
                    } label: {
                        LabeledContent("remind_days", value: Format.days(store.reminderDays))
                    }
                }
            }

            Section("weight") {
                Picker("weight_unit", selection: $weights.unit) {
                    ForEach(WeightUnit.allCases) { unit in
                        Text(LocalizedStringKey(unit.nameKey)).tag(unit)
                    }
                }
            }

            Section("your_data") {
                Button {
                    exportDocument = CsvDocument(text: store.exportCsv())
                    exportName = "fasts.csv"
                    exporting = true
                } label: {
                    subtitled("export_history", "export_history_sub")
                }
                Button {
                    importTarget = .fasts
                    importing = true
                } label: {
                    subtitled("import_history", "import_history_sub")
                }
                Button {
                    exportDocument = CsvDocument(text: weights.exportCsv())
                    exportName = "weight.csv"
                    exporting = true
                } label: {
                    subtitled("export_weight", "export_weight_sub")
                }
                Button {
                    importTarget = .weights
                    importing = true
                } label: {
                    subtitled("import_weight", "import_weight_sub")
                }
            }

            Section("about") {
                Text("about_body")
                Link("source_code", destination: sourceURL)
                Link("privacy_policy", destination: privacyURL)
                LabeledContent("version", value: Bundle.main.object(forInfoDictionaryKey: "CFBundleShortVersionString") as? String ?? "")
            }
        }
        .navigationTitle("settings")
        .navigationBarTitleDisplayMode(.inline)
        .toolbar {
            ToolbarItem(placement: .confirmationAction) {
                Button("done") { dismiss() }
            }
        }
        .fileExporter(isPresented: $exporting, document: exportDocument, contentType: .commaSeparatedText, defaultFilename: exportName) { result in
            let ok = (try? result.get()) != nil
            message = ok ? L.t(exportName == "weight.csv" ? "weight_exported" : "exported") : L.t("export_failed")
        }
        .fileImporter(isPresented: $importing, allowedContentTypes: [.commaSeparatedText, .plainText]) { result in
            message = importFile(result)
        }
        .alert(message ?? "", isPresented: Binding(get: { message != nil }, set: { if !$0 { message = nil } })) {
            Button("ok", role: .cancel) {}
        }
    }

    private func subtitled(_ title: LocalizedStringKey, _ subtitle: LocalizedStringKey) -> some View {
        VStack(alignment: .leading, spacing: 2) {
            Text(title).foregroundStyle(.primary)
            Text(subtitle).font(.footnote).foregroundStyle(.secondary)
        }
    }

    private var reminderTime: Binding<Date> {
        Binding(
            get: { Calendar.current.date(bySettingHour: store.reminderMinute / 60, minute: store.reminderMinute % 60, second: 0, of: Date()) ?? Date() },
            set: {
                let c = Calendar.current.dateComponents([.hour, .minute], from: $0)
                store.reminderMinute = (c.hour ?? 0) * 60 + (c.minute ?? 0)
            }
        )
    }

    private func setReminder(_ on: Bool) {
        store.reminderOn = on
        guard on else { return }
        Task {
            _ = await Notifications.requestPermission()
            store.syncNotifications()
        }
    }

    private func importFile(_ result: Result<URL, Error>) -> String {
        let failed = L.t(importTarget == .fasts ? "import_failed" : "import_weight_failed")
        guard let url = try? result.get() else { return failed }
        let scoped = url.startAccessingSecurityScopedResource()
        defer { if scoped { url.stopAccessingSecurityScopedResource() } }
        guard let text = try? String(contentsOf: url, encoding: .utf8) else { return failed }
        switch importTarget {
        case .fasts:
            guard let merge = store.importCsv(text) else { return failed }
            let imported = L.plural("imported", merge.added)
            return merge.skipped == 0 ? imported : L.t("imported_with_skipped", imported, L.plural("skipped", merge.skipped))
        case .weights:
            guard let merge = weights.importCsv(text) else { return failed }
            let imported = L.plural("imported_entries", merge.added)
            return merge.skipped == 0 ? imported : L.t("imported_with_skipped", imported, L.plural("skipped_entries", merge.skipped))
        }
    }
}

enum ImportTarget {
    case fasts, weights
}

struct ReminderDays: View {
    @Binding var days: Int

    var body: some View {
        let calendar = Calendar.current
        List {
            ForEach(Reminder.orderedWeekdays(calendar), id: \.self) { weekday in
                Button {
                    let next = Reminder.toggle(days, weekday: weekday)
                    if next & Reminder.allDays != 0 { days = next }
                } label: {
                    HStack {
                        Text(calendar.standaloneWeekdaySymbols[weekday - 1].localizedCapitalized).foregroundStyle(.primary)
                        Spacer()
                        if Reminder.includes(days, weekday: weekday) {
                            Image(systemName: "checkmark").foregroundStyle(Color.accentColor)
                        }
                    }
                }
            }
        }
        .navigationTitle("remind_days")
        .navigationBarTitleDisplayMode(.inline)
    }
}

struct CsvDocument: FileDocument {
    static var readableContentTypes: [UTType] { [.commaSeparatedText] }
    var text: String

    init(text: String) { self.text = text }

    init(configuration: ReadConfiguration) throws {
        text = configuration.file.regularFileContents.flatMap { String(data: $0, encoding: .utf8) } ?? ""
    }

    func fileWrapper(configuration: WriteConfiguration) throws -> FileWrapper {
        FileWrapper(regularFileWithContents: Data(text.utf8))
    }
}
