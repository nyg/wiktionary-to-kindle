import Observation

@MainActor
@Observable
final class SettingsModel {
    private(set) var preferences: Preferences?
    var error: String?

    @ObservationIgnored private let helper: HelperClient

    init(helper: HelperClient) {
        self.helper = helper
    }

    func load() {
        helper.send(.preferences) { [weak self] in self?.receive($0) }
    }

    /// Shows the change at once, then what the helper made of it.
    func save(_ changes: Preferences.Changes) {
        preferences?.apply(changes)
        helper.send(.savePreferences(changes)) { [weak self] in
            self?.receive($0)
            if case .failed = $0 { self?.load() }
        }
    }

    private func receive(_ event: HelperEvent) {
        switch event {
        case .preferences(let preferences): self.preferences = preferences
        case .failed(let message): error = message
        default: break
        }
    }
}
