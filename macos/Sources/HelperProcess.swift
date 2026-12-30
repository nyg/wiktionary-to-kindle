import Foundation

/// The bundled Java helper: one JSON request per line in, one JSON event per line out.
final class HelperProcess: Sendable {
    /// Finishes when the helper exits. Events arrive in batches, so a burst costs the window one update.
    let messages: AsyncStream<[HelperMessage]>

    private let input: FileHandle

    init() throws {
        let resources = Bundle.main.resourceURL ?? Bundle.main.bundleURL
        let requests = Pipe()
        let responses = Pipe()

        let process = Process()
        process.executableURL = resources.appending(path: "runtime/bin/java")
        process.arguments = [
            "-XX:MaxRAMPercentage=75",
            "-Dfile.encoding=UTF-8",
            // The cover is drawn with AWT, which would otherwise put a second icon in the Dock.
            "-Djava.awt.headless=true",
            "-cp", resources.appending(path: "helper.jar").path(percentEncoded: false),
            "edu.self.w2k.helper.HelperMain"
        ]
        process.standardInput = requests
        process.standardOutput = responses

        input = requests.fileHandleForWriting
        // Writing to a helper that has died must throw, not kill the app with SIGPIPE.
        _ = fcntl(input.fileDescriptor, F_SETNOSIGPIPE, 1)
        try process.run()

        let output = responses.fileHandleForReading
        let (stream, continuation) = AsyncStream.makeStream(of: [HelperMessage].self)
        messages = stream
        Thread.detachNewThread {
            Self.read(from: output, into: continuation)
        }
    }

    func send(_ request: HelperRequest) throws {
        var line = try JSONEncoder().encode(request)
        line.append(UInt8(ascii: "\n"))
        try input.write(contentsOf: line)
    }

    /// Splits on the newline byte alone: `AsyncBytes.lines` also breaks on U+2028 and U+0085, which
    /// JSON strings may hold unescaped.
    private static func read(from output: FileHandle, into continuation: AsyncStream<[HelperMessage]>.Continuation) {
        let decoder = JSONDecoder()
        var pending = Data()
        while true {
            let chunk = output.availableData
            if chunk.isEmpty { break }
            pending.append(chunk)
            guard let lastNewline = pending.lastIndex(of: UInt8(ascii: "\n")) else { continue }
            let messages = pending[..<lastNewline]
                .split(separator: UInt8(ascii: "\n"))
                .compactMap { try? decoder.decode(HelperMessage.self, from: Data($0)) }
            pending = Data(pending[pending.index(after: lastNewline)...])
            continuation.yield(messages)
        }
        continuation.finish()
    }
}
