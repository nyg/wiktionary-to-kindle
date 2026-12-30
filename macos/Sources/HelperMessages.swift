import Foundation

struct Language: Decodable, Hashable, Identifiable {
    let code: String
    let name: String
    let senses: Int
    let title: String?

    var id: String { code }

    var label: String { "\(name) (\(code))" }
}

struct BuildProgress: Equatable, Decodable {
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

struct Dump: Decodable, Identifiable {
    let path: String
    let edition: String
    let generated: String
    let size: Int64

    var id: String { path }

    var url: URL { URL(filePath: path) }

    /// The date alone, which has to be read and shown in one time zone or it can shift by a day.
    var date: String {
        guard let day = try? Date(generated, strategy: .iso8601.year().month().day()) else { return generated }
        var style = Date.FormatStyle(date: .abbreviated, time: .omitted)
        style.timeZone = .gmt
        return day.formatted(style)
    }

    var sizeLabel: String { size < 0 ? "—" : size.formatted(.byteCount(style: .file)) }
}

struct DumpList: Decodable {
    enum Folder: String, Decodable {
        case readable = "READABLE"
        case missing = "MISSING"
        case unreadable = "UNREADABLE"
    }

    let folder: Folder
    let dumps: [Dump]
}

struct EntryLayout: Codable, Equatable {
    let parts: [String]
    let examples: Bool
}

struct LayoutRow: Decodable, Identifiable {
    private enum CodingKeys: String, CodingKey {
        case part, label, shown, optional
    }

    let id = UUID()
    let part: String
    let label: String
    var shown: Bool
    let optional: Bool

    var isBlankLine: Bool { part == "-" }

    var isDefinitions: Bool { part == "definitions" }

    static func blankLine() -> Self {
        Self(part: "-", label: "Blank line", shown: true, optional: false)
    }
}

struct EditableEntryLayout: Decodable {
    let rows: [LayoutRow]
    let examples: Bool
    let preview: [EntryBlock]
}

enum EntryBlock: Decodable, Sendable {
    struct Run: Decodable {
        let text: String
        let italic: Bool
        let bold: Bool
    }

    case line([Run])
    case item(marker: String, blocks: [EntryBlock])

    private enum CodingKeys: String, CodingKey {
        case runs, marker, blocks
    }

    init(from decoder: Decoder) throws {
        let values = try decoder.container(keyedBy: CodingKeys.self)
        if let runs = try values.decodeIfPresent([Run].self, forKey: .runs) {
            self = .line(runs)
        } else {
            self = .item(marker: try values.decode(String.self, forKey: .marker),
                         blocks: try values.decode([EntryBlock].self, forKey: .blocks))
        }
    }
}

struct Preferences: Decodable {
    private(set) var dumpsDir: String
    private(set) var dictionariesDir: String
    private(set) var kindlingCliPath: String?
    private(set) var kindlingVersion: String?
    let defaultKindlingVersion: String
    private(set) var deleteIntermediateFiles: Bool
    private(set) var entryLayout: EntryLayout
    let entryLayoutSummary: String

    /// Names only the settings to change. An empty kindling-cli path or version goes back to the default.
    struct Changes: Encodable {
        var dumpsDir: String?
        var dictionariesDir: String?
        var kindlingCliPath: String?
        var kindlingVersion: String?
        var deleteIntermediateFiles: Bool?
        var entryLayout: EntryLayout?
    }

    mutating func apply(_ changes: Changes) {
        dumpsDir = changes.dumpsDir ?? dumpsDir
        dictionariesDir = changes.dictionariesDir ?? dictionariesDir
        if let path = changes.kindlingCliPath { kindlingCliPath = path.isEmpty ? nil : path }
        if let version = changes.kindlingVersion { kindlingVersion = version.isEmpty ? nil : version }
        deleteIntermediateFiles = changes.deleteIntermediateFiles ?? deleteIntermediateFiles
        entryLayout = changes.entryLayout ?? entryLayout
    }
}

struct HelperRequest: Encodable {
    let type: String
    var id: Int?
    var edition: String?
    var wordLanguage: String?
    var paths: [String]?
    var changes: Preferences.Changes?
    var layout: EntryLayout?

    /// Requests about the same thing share a topic: only the latest of them is still worth an answer.
    var topic: String {
        switch type {
        case "deleteDumps": "dumps"
        case "savePreferences": "preferences"
        default: type
        }
    }

    static let editions = Self(type: "editions")

    static func wordLanguages(edition: String) -> Self {
        Self(type: "wordLanguages", edition: edition)
    }

    static func build(edition: String, wordLanguage: String) -> Self {
        Self(type: "build", edition: edition, wordLanguage: wordLanguage)
    }

    static let cancel = Self(type: "cancel")

    static let dumps = Self(type: "dumps")

    static func deleteDumps(paths: [String]) -> Self {
        Self(type: "deleteDumps", paths: paths)
    }

    static let preferences = Self(type: "preferences")

    static func savePreferences(_ changes: Preferences.Changes) -> Self {
        Self(type: "savePreferences", changes: changes)
    }

    static func entryLayout(_ layout: EntryLayout?) -> Self {
        Self(type: "entryLayout", layout: layout)
    }
}

struct HelperMessage: Decodable {
    let id: Int?
    let event: HelperEvent

    private enum CodingKeys: String, CodingKey {
        case id
    }

    init(from decoder: Decoder) throws {
        id = try decoder.container(keyedBy: CodingKeys.self).decodeIfPresent(Int.self, forKey: .id)
        event = try HelperEvent(from: decoder)
    }
}

enum HelperEvent: Decodable {
    case languages([Language])
    case progress(BuildProgress)
    case log(String)
    case finished(path: String)
    case failed(String)
    case cancelled
    case dumps(DumpList)
    case preferences(Preferences)
    case entryLayout(EditableEntryLayout)

    private enum Kind: String, Decodable {
        case languages, progress, log, finished, failed, cancelled, dumps, preferences, entryLayout
    }

    private enum CodingKeys: String, CodingKey {
        case type, languages, line, path, message
    }

    init(from decoder: Decoder) throws {
        let values = try decoder.container(keyedBy: CodingKeys.self)
        switch try values.decode(Kind.self, forKey: .type) {
        case .languages: self = .languages(try values.decode([Language].self, forKey: .languages))
        case .progress: self = .progress(try BuildProgress(from: decoder))
        case .log: self = .log(try values.decode(String.self, forKey: .line))
        case .finished: self = .finished(path: try values.decode(String.self, forKey: .path))
        case .failed: self = .failed(try values.decode(String.self, forKey: .message))
        case .cancelled: self = .cancelled
        case .dumps: self = .dumps(try DumpList(from: decoder))
        case .preferences: self = .preferences(try Preferences(from: decoder))
        case .entryLayout: self = .entryLayout(try EditableEntryLayout(from: decoder))
        }
    }
}
