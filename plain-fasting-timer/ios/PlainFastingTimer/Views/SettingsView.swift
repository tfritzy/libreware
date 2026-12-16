import SwiftUI
import UniformTypeIdentifiers

struct SettingsView: View {
    @Environment(FastStore.self) private var store
    @Environment(\.dismiss) private var dismiss
    @State private var exporting = false
    @State private var importing = false
    @State private var exportDocument = CsvDocument(text: "")
    @State private var message: String?

    private let sourceURL = URL(string: "https://github.com/tfritzy/libreware/tree/master/plain-fasting-timer")!
    private let privacyURL = URL(string: "https://github.com/tfritzy/libreware/blob/master/plain-fasting-timer/store/privacy-policy.md")!

    var body: some View {
        @Bindable var store = store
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

            Section("your_data") {
                Button {
                    exportDocument = CsvDocument(text: store.exportCsv())
                    exporting = true
                } label: {
                    subtitled("export_history", "export_history_sub")
                }
                Button { importing = true } label: {
                    subtitled("import_history", "import_history_sub")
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
        .fileExporter(isPresented: $exporting, document: exportDocument, contentType: .commaSeparatedText, defaultFilename: "fasts.csv") { result in
            message = (try? result.get()) != nil ? L.t("exported") : L.t("export_failed")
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

    private func importFile(_ result: Result<URL, Error>) -> String {
        guard let url = try? result.get() else { return L.t("import_failed") }
        let scoped = url.startAccessingSecurityScopedResource()
        defer { if scoped { url.stopAccessingSecurityScopedResource() } }
        guard let text = try? String(contentsOf: url, encoding: .utf8), let merge = store.importCsv(text) else {
            return L.t("import_failed")
        }
        let imported = L.plural("imported", merge.added)
        return merge.skipped == 0 ? imported : L.t("imported_with_skipped", imported, L.plural("skipped", merge.skipped))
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
