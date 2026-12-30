import Foundation
import Observation

@MainActor
@Observable
final class BuildModel {
    enum Phase: Equatable {
        case idle
        case running(BuildProgress?)
        case finished(URL)
        case failed(String)
        case cancelled
    }

    private(set) var editions: [Language] = []
    private(set) var wordLanguages: [Language] = []
    private(set) var phase = Phase.idle

    var showsLog = false

    var edition: Language? {
        didSet {
            if edition != oldValue { loadWordLanguages() }
        }
    }

    var wordLanguage: Language?

    @ObservationIgnored private(set) lazy var console = LogConsole()

    @ObservationIgnored private let helper: HelperClient
    @ObservationIgnored private var preferredWordLanguage: String?

    init(helper: HelperClient) {
        self.helper = helper
        helper.onLog = { [weak self] in self?.console.append($0) }
    }

    var title: String? { wordLanguage?.title }

    var isRunning: Bool {
        if case .running = phase { true } else { false }
    }

    var canStart: Bool { edition != nil && wordLanguage != nil && !isRunning }

    var output: URL? {
        if case .finished(let url) = phase { url } else { nil }
    }

    func loadEditions() {
        helper.send(.editions) { [weak self] in
            switch $0 {
            case .languages(let languages): self?.editions = languages
            case .failed(let message): self?.fail(message)
            default: break
            }
        }
    }

    func start() {
        guard canStart, let edition, let wordLanguage else { return }
        console.clear()
        phase = .running(nil)
        helper.send(.build(edition: edition.code, wordLanguage: wordLanguage.code)) { [weak self] in
            switch $0 {
            case .progress(let progress): self?.phase = .running(progress)
            case .finished(let path): self?.phase = .finished(URL(filePath: path))
            case .failed(let message): self?.fail(message)
            case .cancelled: self?.phase = .cancelled
            default: break
            }
        }
    }

    func cancel() {
        guard isRunning else { return }
        helper.cancelBuild()
    }

    private func loadWordLanguages() {
        preferredWordLanguage = wordLanguage?.code ?? preferredWordLanguage
        wordLanguage = nil
        wordLanguages = []
        guard let edition else { return }
        helper.send(.wordLanguages(edition: edition.code)) { [weak self] in
            switch $0 {
            case .languages(let languages): self?.offer(languages)
            case .failed(let message): self?.fail(message)
            default: break
            }
        }
    }

    private func offer(_ languages: [Language]) {
        wordLanguages = languages
        wordLanguage = languages.first { $0.code == preferredWordLanguage }
    }

    private func fail(_ message: String) {
        phase = .failed(message)
        showsLog = true
    }
}
