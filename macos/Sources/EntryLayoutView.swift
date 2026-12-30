import SwiftUI

struct EntryLayoutView: View {
    let model: EntryLayoutModel
    let settings: SettingsModel

    @State private var selection: LayoutRow.ID?

    var body: some View {
        VStack(alignment: .leading, spacing: 12) {
            Text("Drag the parts of an entry into the order you want, and untick those you do not need.")
                .foregroundStyle(.secondary)
            HStack(spacing: 16) {
                rows
                EntryPreview(blocks: model.preview)
                    .border(.separator)
            }
            buttons
        }
        .padding(20)
        .frame(width: 700, height: 470)
        .onChange(of: settings.preferences?.entryLayout, initial: true) { _, layout in
            if let layout { model.open(layout) }
        }
    }

    private var rows: some View {
        List(selection: $selection) {
            ForEach(model.rows) { row in
                LayoutRowView(row: row, model: model)
            }
            .onMove { model.move(from: $0, to: $1) }
        }
        .listStyle(.bordered)
        .onKeyPress(.space) {
            guard let row = model.rows.first(where: { $0.id == selection }), row.optional else { return .ignored }
            model.setShown(!row.shown, for: row.id)
            return .handled
        }
        .onDeleteCommand { model.remove(selection) }
    }

    private var buttons: some View {
        HStack {
            Button("Move Up", systemImage: "chevron.up") { model.move(selection, by: -1) }
                .labelStyle(.iconOnly)
                .disabled(!model.canMove(selection, by: -1))
            Button("Move Down", systemImage: "chevron.down") { model.move(selection, by: 1) }
                .labelStyle(.iconOnly)
                .disabled(!model.canMove(selection, by: 1))
            Button("Add Blank Line") { selection = model.addBlankLine(below: selection) }
            Button("Remove") { model.remove(selection) }
                .disabled(!model.canRemove(selection))
            Spacer()
            Button("Reset") { model.reset() }
        }
    }
}

/// The name stands beside a bare check box because a check box takes the press, and the row could not be
/// dragged by its name.
private struct LayoutRowView: View {
    let row: LayoutRow
    let model: EntryLayoutModel

    var body: some View {
        HStack {
            Toggle(row.label, isOn: Binding { row.shown } set: { model.setShown($0, for: row.id) })
                .labelsHidden()
                .disabled(!row.optional)
                .opacity(row.isBlankLine ? 0 : 1)
                .accessibilityHidden(row.isBlankLine)
            Text(row.label)
                .foregroundStyle(row.shown && !row.isBlankLine ? .primary : .secondary)
            Spacer()
            if row.isDefinitions {
                Toggle("with examples", isOn: Binding { model.examples } set: { model.setExamples($0) })
            }
            Image(systemName: "line.3.horizontal")
                .foregroundStyle(.tertiary)
                .accessibilityHidden(true)
        }
        .toggleStyle(.checkbox)
        .padding(.vertical, 3)
    }
}
