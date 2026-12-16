import SwiftUI

struct EditFastView: View {
    @Environment(FastStore.self) private var store
    @Environment(\.dismiss) private var dismiss
    @State private var draft: Fast
    @State private var error: FastError?
    @State private var confirmDelete = false
    @State private var editingGoal = false
    let isNew: Bool

    init(fast: Fast, isNew: Bool) {
        _draft = State(initialValue: fast)
        self.isNew = isNew
    }

    var body: some View {
        Form {
            Section {
                DatePicker("started", selection: $draft.start, in: ...Date())
                if let end = draft.end {
                    DatePicker("ended", selection: Binding(get: { end }, set: { draft.end = $0 }), in: ...Date())
                }
                Button { editingGoal = true } label: {
                    HStack {
                        Text("goal").foregroundStyle(.primary)
                        Spacer()
                        Text(Format.goalHours(draft.goalMinutes)).foregroundStyle(.secondary)
                        Image(systemName: "chevron.right")
                            .font(.footnote.weight(.semibold))
                            .foregroundStyle(.tertiary)
                    }
                }
                LabeledContent("length", value: Format.duration(draft.duration(now: Date())))
            } footer: {
                if let error {
                    Text(LocalizedStringKey(error.messageKey)).foregroundStyle(.red)
                }
            }

            Section("note") {
                TextField("note_hint", text: $draft.note, axis: .vertical)
                    .lineLimit(2...6)
                    .accessibilityIdentifier("note_field")
            }

            if !isNew {
                Section {
                    Button("delete_fast", role: .destructive) { confirmDelete = true }
                }
            }
        }
        .navigationTitle(isNew ? "add_past_fast" : "edit_fast")
        .navigationBarTitleDisplayMode(.inline)
        .toolbar {
            ToolbarItem(placement: .cancellationAction) {
                Button("cancel") { dismiss() }
            }
            ToolbarItem(placement: .confirmationAction) {
                Button("save") {
                    var fast = draft
                    fast.note = String(fast.note.trimmingCharacters(in: .whitespacesAndNewlines).prefix(Csv.maxNote))
                    error = store.save(fast)
                    if error == nil { dismiss() }
                }
            }
        }
        .onChange(of: draft) { _, _ in error = nil }
        .confirmationDialog("delete_fast", isPresented: $confirmDelete, titleVisibility: .visible) {
            Button("delete_fast", role: .destructive) {
                store.delete(draft)
                dismiss()
            }
        }
        .sheet(isPresented: $editingGoal) {
            NavigationStack {
                PlanPicker(goalMinutes: draft.goalMinutes) { draft.goalMinutes = $0 }
            }
        }
    }
}
