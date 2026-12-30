import AppKit
import SwiftUI

/// Owns the text view so that lines are appended to it, rather than the whole log being diffed on each update.
@MainActor
final class LogConsole {
    private static let maxLines = 5_000

    let scrollView = NSTextView.scrollableTextView()
    private var lineCount = 0

    private var textView: NSTextView? { scrollView.documentView as? NSTextView }

    init() {
        textView?.isEditable = false
        textView?.textContainerInset = NSSize(width: 4, height: 6)
        scrollView.borderType = .noBorder
    }

    func append(_ lines: [String]) {
        guard !lines.isEmpty, let storage = textView?.textStorage else { return }
        let followsTail = isAtTail
        let text = lines.joined(separator: "\n") + "\n"
        storage.append(NSAttributedString(string: text, attributes: [
            .font: NSFont.monospacedSystemFont(ofSize: NSFont.smallSystemFontSize, weight: .regular),
            .foregroundColor: NSColor.textColor
        ]))
        lineCount += text.count { $0 == "\n" }
        trim(storage)
        if followsTail {
            textView?.scrollToEndOfDocument(nil)
        }
    }

    func clear() {
        textView?.string = ""
        lineCount = 0
    }

    private var isAtTail: Bool {
        guard let textView else { return true }
        return scrollView.documentVisibleRect.maxY >= textView.bounds.maxY - 20
    }

    private func trim(_ storage: NSTextStorage) {
        let text = storage.string as NSString
        var end = 0
        while lineCount > Self.maxLines {
            end = NSMaxRange(text.lineRange(for: NSRange(location: end, length: 0)))
            lineCount -= 1
        }
        storage.deleteCharacters(in: NSRange(location: 0, length: end))
    }
}

struct LogView: NSViewRepresentable {
    let console: LogConsole

    func makeNSView(context: Context) -> NSScrollView { console.scrollView }

    func updateNSView(_ view: NSScrollView, context: Context) {}
}
