import SwiftUI

struct DumpsView: View {
    let app: AppModel
    @Bindable var model: DumpsModel

    @State private var selection: Set<Dump.ID> = []
    @State private var sortOrder = [KeyPathComparator(\Dump.generated, order: .reverse), KeyPathComparator(\Dump.edition)]
    @State private var doomed: [Dump] = []

    var body: some View {
        VStack(spacing: 0) {
            table
            Divider()
            footer
        }
        .onAppear { model.refresh() }
        .onChange(of: app.build.isRunning) { model.refresh() }
        .onChange(of: app.settings.preferences?.dumpsDir) { model.refresh() }
        .alert(deletionTitle, isPresented: isPresent($doomed)) {
            Button("Delete", role: .destructive) { model.delete(doomed) }
            Button("Cancel", role: .cancel) {}
        } message: {
            Text("This frees \(freedSpace) and cannot be undone. A dump is downloaded again when a dictionary needs it.")
        }
        .alert("The dumps could not be updated", isPresented: isPresent($model.error)) {
        } message: {
            Text(model.error ?? "")
        }
    }

    private var dumps: [Dump] {
        (model.list?.dumps ?? []).sorted(using: sortOrder)
    }

    private var table: some View {
        Table(dumps, selection: $selection, sortOrder: $sortOrder) {
            TableColumn("Edition", value: \.edition)
            TableColumn("Generated", value: \.generated) { Text($0.date) }
            TableColumn("Size", value: \.size) { Text($0.sizeLabel).monospacedDigit() }
        }
        .contextMenu(forSelectionType: Dump.ID.self) { ids in
            if !ids.isEmpty {
                Button("Show in Finder") {
                    NSWorkspace.shared.activateFileViewerSelecting(dumps(ids).map(\.url))
                }
                Button("Delete…", role: .destructive) { doomed = dumps(ids) }
            }
        }
        .alternatingRowBackgrounds(dumps.isEmpty ? .disabled : .enabled)
        .onDeleteCommand { doomed = dumps(selection) }
        .overlay { emptyState }
    }

    @ViewBuilder
    private var emptyState: some View {
        if let list = model.list, list.dumps.isEmpty {
            switch list.folder {
            case .readable:
                ContentUnavailableView("No Dumps", systemImage: "tray",
                                       description: Text("Building a dictionary downloads the dump it needs."))
            case .missing:
                ContentUnavailableView("No Dumps", systemImage: "tray",
                                       description: Text("The folder is created on the first download."))
            case .unreadable:
                ContentUnavailableView("The Folder Cannot Be Read", systemImage: "lock",
                                       description: Text("""
                                           macOS protects your Documents folder. Allow access in System Settings › \
                                           Privacy & Security › Files & Folders, or choose another folder in Settings.
                                           """))
            }
        }
    }

    private var footer: some View {
        HStack(spacing: 12) {
            Text(app.settings.preferences?.dumpsDir ?? "")
                .font(.callout)
                .foregroundStyle(.secondary)
                .lineLimit(1)
                .truncationMode(.middle)
                .textSelection(.enabled)
                .frame(maxWidth: .infinity, alignment: .leading)
            Button("Delete…") { doomed = dumps(selection) }
                .disabled(dumps(selection).isEmpty)
        }
        .controlSize(.large)
        .padding(.horizontal, 20)
        .padding(.vertical, 14)
        .frame(minHeight: 60)
    }

    private var deletionTitle: String {
        guard let first = doomed.first, doomed.count == 1 else { return "Delete \(doomed.count) dumps?" }
        return "Delete the \(first.edition) dump of \(first.date)?"
    }

    private var freedSpace: String {
        doomed.reduce(0) { $0 + max($1.size, 0) }.formatted(.byteCount(style: .file))
    }

    private func dumps(_ ids: Set<Dump.ID>) -> [Dump] {
        dumps.filter { ids.contains($0.id) }
    }
}
