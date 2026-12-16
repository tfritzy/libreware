import SwiftUI

struct NoteEditor: View {
    @Environment(\.dismiss) private var dismiss
    @State private var text: String
    private let onSave: (String) -> Void

    init(note: String, onSave: @escaping (String) -> Void) {
        _text = State(initialValue: note)
        self.onSave = onSave
    }

    var body: some View {
        Form {
            TextField("note_hint", text: $text, axis: .vertical)
                .lineLimit(3...10)
                .accessibilityIdentifier("note_field")
        }
        .navigationTitle("note")
        .navigationBarTitleDisplayMode(.inline)
        .toolbar {
            ToolbarItem(placement: .cancellationAction) {
                Button("cancel") { dismiss() }
            }
            ToolbarItem(placement: .confirmationAction) {
                Button("save") {
                    onSave(text)
                    dismiss()
                }
            }
        }
    }
}
