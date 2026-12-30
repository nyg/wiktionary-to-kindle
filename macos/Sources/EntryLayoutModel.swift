import SwiftUI

/// The rows of the entry layout editor. They also hold the parts left out, so that switching one off and on
/// again brings it back where it was.
@MainActor
@Observable
final class EntryLayoutModel {
    private(set) var rows: [LayoutRow] = []
    private(set) var examples = false
    private(set) var preview: [EntryBlock] = []

    @ObservationIgnored private let helper: HelperClient
    @ObservationIgnored private let settings: SettingsModel

    init(helper: HelperClient, settings: SettingsModel) {
        self.helper = helper
        self.settings = settings
    }

    private var layout: EntryLayout {
        EntryLayout(parts: rows.filter(\.shown).map(\.part), examples: examples)
    }

    func open(_ saved: EntryLayout) {
        if saved != layout { load(saved) }
    }

    func reset() {
        load(nil) { [weak self] in self?.save() }
    }

    func move(from source: IndexSet, to destination: Int) {
        rows.move(fromOffsets: source, toOffset: destination)
        edited()
    }

    func canMove(_ id: LayoutRow.ID?, by offset: Int) -> Bool {
        guard let index = index(of: id) else { return false }
        return rows.indices.contains(index + offset)
    }

    func move(_ id: LayoutRow.ID?, by offset: Int) {
        guard canMove(id, by: offset), let index = index(of: id) else { return }
        rows.swapAt(index, index + offset)
        edited()
    }

    func setShown(_ shown: Bool, for id: LayoutRow.ID) {
        guard let index = index(of: id), rows[index].optional else { return }
        rows[index].shown = shown
        edited()
    }

    func setExamples(_ examples: Bool) {
        self.examples = examples
        edited()
    }

    /// Below the given row, or at the end. Returns the new row.
    func addBlankLine(below id: LayoutRow.ID?) -> LayoutRow.ID {
        let row = LayoutRow.blankLine()
        rows.insert(row, at: index(of: id).map { $0 + 1 } ?? rows.endIndex)
        edited()
        return row.id
    }

    func canRemove(_ id: LayoutRow.ID?) -> Bool {
        index(of: id).map { rows[$0].isBlankLine } ?? false
    }

    func remove(_ id: LayoutRow.ID?) {
        guard canRemove(id), let index = index(of: id) else { return }
        rows.remove(at: index)
        edited()
    }

    func index(of id: LayoutRow.ID?) -> Int? {
        rows.firstIndex { $0.id == id }
    }

    private func edited() {
        save()
        helper.send(.entryLayout(layout)) { [weak self] in
            if case .entryLayout(let shown) = $0 { self?.preview = shown.preview }
        }
    }

    private func save() {
        settings.save(Preferences.Changes(entryLayout: layout))
    }

    private func load(_ layout: EntryLayout?, then loaded: @escaping () -> Void = {}) {
        helper.send(.entryLayout(layout)) { [weak self] in
            guard case .entryLayout(let shown) = $0 else { return }
            self?.rows = shown.rows
            self?.examples = shown.examples
            self?.preview = shown.preview
            loaded()
        }
    }
}
