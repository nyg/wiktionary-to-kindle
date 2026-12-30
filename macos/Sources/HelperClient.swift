import Foundation

/// Starts the helper when it is first needed, and hands each answer to whoever asked for it.
@MainActor
final class HelperClient {
    typealias Receiver = (HelperEvent) -> Void

    private struct Pending {
        let id: Int
        let receive: Receiver
    }

    var onLog: ([String]) -> Void = { _ in }

    private var process: HelperProcess?
    private var lastID = 0
    private var pending: [String: Pending] = [:]

    /// `receive` also gets a `failed` event when the helper cannot be reached. A newer request on the same
    /// topic takes the place of this one, whose answer is then dropped.
    func send(_ request: HelperRequest, receive: @escaping Receiver) {
        lastID += 1
        pending[request.topic] = Pending(id: lastID, receive: receive)
        var numbered = request
        numbered.id = lastID
        write(numbered)
    }

    func cancelBuild() {
        write(.cancel)
    }

    private func write(_ request: HelperRequest) {
        do {
            try runningProcess().send(request)
        } catch {
            process = nil
            failPending("The helper could not be reached: \(error.localizedDescription)")
        }
    }

    private func runningProcess() throws -> HelperProcess {
        if let process { return process }
        let started = try HelperProcess()
        process = started
        Task { [weak self] in
            for await batch in started.messages {
                self?.deliver(batch)
            }
            self?.exited(started)
        }
        return started
    }

    private func exited(_ exited: HelperProcess) {
        guard process === exited else { return }
        process = nil
        failPending("The helper stopped unexpectedly")
    }

    private func failPending(_ message: String) {
        let abandoned = pending.values
        pending = [:]
        abandoned.forEach { $0.receive(.failed(message)) }
    }

    private func deliver(_ batch: [HelperMessage]) {
        var lines: [String] = []
        for message in batch {
            if case .log(let line) = message.event {
                lines.append(line)
                continue
            }
            guard let (topic, request) = pending.first(where: { $0.value.id == message.id }) else { continue }
            if case .progress = message.event {} else { pending[topic] = nil }
            request.receive(message.event)
        }
        onLog(lines)
    }
}
