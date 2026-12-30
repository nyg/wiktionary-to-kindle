import Foundation

struct Language: Decodable, Hashable, Identifiable {
    let code: String
    let name: String
    let senses: Int
    let title: String?

    var id: String { code }

    var label: String { "\(name) (\(code))" }
}

struct BuildProgress: Equatable {
    enum Stage: String, Decodable {
        case download = "DOWNLOAD"
        case parse = "PARSE"
        case fold = "FOLD"
        case writeHTML = "WRITE_HTML"
        case kindling = "KINDLING"
    }

    let stage: Stage
    let done: Int64
    let total: Int64

    var fraction: Double? {
        total > 0 ? min(max(Double(done) / Double(total), 0), 1) : nil
    }

    var message: String {
        switch stage {
        case .download:
            guard total > 0 else { return "Downloading dump… \(megabytes(done))" }
            return "Downloading dump… \(megabytes(done)) of \(megabytes(total))"
        case .parse: return "Parsing entries…"
        case .fold: return "Folding inflected forms…"
        case .writeHTML: return "Writing HTML \(done) of \(total)…"
        case .kindling: return "Building MOBI with kindling-cli…"
        }
    }

    private func megabytes(_ bytes: Int64) -> String {
        bytes.formatted(.byteCount(style: .file, allowedUnits: [.mb, .gb]))
    }
}

struct HelperRequest: Encodable {
    let type: String
    var id: Int?
    var edition: String?
    var wordLanguage: String?

    static func editions(id: Int) -> Self {
        Self(type: "editions", id: id)
    }

    static func wordLanguages(id: Int, edition: String) -> Self {
        Self(type: "wordLanguages", id: id, edition: edition)
    }

    static func build(id: Int, edition: String, wordLanguage: String) -> Self {
        Self(type: "build", id: id, edition: edition, wordLanguage: wordLanguage)
    }

    static let cancel = Self(type: "cancel")
}

enum HelperEvent: Decodable {
    case languages(id: Int, languages: [Language])
    case progress(id: Int, progress: BuildProgress)
    case log(line: String)
    case finished(id: Int, path: String)
    case failed(id: Int, message: String)
    case cancelled(id: Int)

    private enum Kind: String, Decodable {
        case languages, progress, log, finished, failed, cancelled
    }

    private enum CodingKeys: String, CodingKey {
        case type, id, languages, stage, done, total, line, path, message
    }

    init(from decoder: Decoder) throws {
        let values = try decoder.container(keyedBy: CodingKeys.self)
        func id() throws -> Int { try values.decode(Int.self, forKey: .id) }

        switch try values.decode(Kind.self, forKey: .type) {
        case .languages:
            self = .languages(id: try id(), languages: try values.decode([Language].self, forKey: .languages))
        case .progress:
            self = .progress(id: try id(), progress: BuildProgress(
                stage: try values.decode(BuildProgress.Stage.self, forKey: .stage),
                done: try values.decode(Int64.self, forKey: .done),
                total: try values.decode(Int64.self, forKey: .total)))
        case .log:
            self = .log(line: try values.decode(String.self, forKey: .line))
        case .finished:
            self = .finished(id: try id(), path: try values.decode(String.self, forKey: .path))
        case .failed:
            self = .failed(id: try id(), message: try values.decode(String.self, forKey: .message))
        case .cancelled:
            self = .cancelled(id: try id())
        }
    }
}
