import Observation

@MainActor
@Observable
final class DumpsModel {
    private(set) var list: DumpList?
    var error: String?

    @ObservationIgnored private let helper: HelperClient

    init(helper: HelperClient) {
        self.helper = helper
    }

    func refresh() {
        helper.send(.dumps) { [weak self] in
            switch $0 {
            case .dumps(let list): self?.list = list
            case .failed(let message): self?.error = message
            default: break
            }
        }
    }

    func delete(_ dumps: [Dump]) {
        helper.send(.deleteDumps(paths: dumps.map(\.path))) { [weak self] in
            switch $0 {
            case .dumps(let list): self?.list = list
            case .failed(let message):
                self?.refresh()
                self?.error = message
            default: break
            }
        }
    }
}
