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

    var edition: Language? {
        didSet {
            if edition != oldValue { loadWordLanguages() }
        }
    }

    var wordLanguage: Language?

    @ObservationIgnored private(set) lazy var console = LogConsole()

    @ObservationIgnored private var helper: HelperProcess?
    @ObservationIgnored private var lastID = 0
    @ObservationIgnored private var editionsID = 0
    @ObservationIgnored private var wordLanguagesID = 0
    @ObservationIgnored private var buildID = 0
    @ObservationIgnored private var preferredWordLanguage: String?

    var title: String? { wordLanguage?.title }

    var isRunning: Bool {
        if case .running = phase { true } else { false }
    }

    var canStart: Bool { edition != nil && wordLanguage != nil && !isRunning }

    var output: URL? {
        if case .finished(let url) = phase { url } else { nil }
    }

    func loadEditions() {
        editionsID = nextID()
        send(.editions(id: editionsID))
    }

    func start() {
        guard canStart, let edition, let wordLanguage else { return }
        console.clear()
        phase = .running(nil)
        buildID = nextID()
        send(.build(id: buildID, edition: edition.code, wordLanguage: wordLanguage.code))
    }

    func cancel() {
        guard isRunning else { return }
        send(.cancel)
    }

    private func loadWordLanguages() {
        preferredWordLanguage = wordLanguage?.code ?? preferredWordLanguage
        wordLanguage = nil
        wordLanguages = []
        guard let edition else { return }
        wordLanguagesID = nextID()
        send(.wordLanguages(id: wordLanguagesID, edition: edition.code))
    }

    private func nextID() -> Int {
        lastID += 1
        return lastID
    }

    private func send(_ request: HelperRequest) {
        do {
            try runningHelper().send(request)
        } catch {
            helper = nil
            phase = .failed("The helper could not be reached: \(error.localizedDescription)")
        }
    }

    private func runningHelper() throws -> HelperProcess {
        if let helper { return helper }
        let started = try HelperProcess()
        helper = started
        Task { [weak self] in
            for await batch in started.events {
                self?.apply(batch)
            }
            self?.helperExited(started)
        }
        return started
    }

    private func helperExited(_ exited: HelperProcess) {
        guard helper === exited else { return }
        helper = nil
        phase = .failed("The helper stopped unexpectedly")
    }

    private func apply(_ batch: [HelperEvent]) {
        var lines: [String] = []
        for event in batch {
            switch event {
            case .languages(let id, let languages) where id == editionsID:
                editions = languages
            case .languages(let id, let languages) where id == wordLanguagesID:
                wordLanguages = languages
                wordLanguage = languages.first { $0.code == preferredWordLanguage }
            case .progress(let id, let progress) where id == buildID && isRunning:
                phase = .running(progress)
            case .finished(let id, let path) where id == buildID:
                phase = .finished(URL(filePath: path))
            case .failed(let id, let message) where id == buildID:
                phase = .failed(message)
            case .cancelled(let id) where id == buildID:
                phase = .cancelled
            case .log(let line):
                lines.append(line)
            default:
                break
            }
        }
        console.append(lines)
    }
}
