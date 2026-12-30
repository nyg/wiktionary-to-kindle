import AppKit

@MainActor
enum AboutPanel {
    static let website = URL(string: "https://github.com/nyg/wiktionary-to-kindle")!

    static func show() {
        // The version would otherwise be followed by the build number, which is the same.
        NSApp.orderFrontStandardAboutPanel(options: [.version: "", .credits: credits])
        NSApp.activate()
    }

    static var credits: NSAttributedString {
        let centered = NSMutableParagraphStyle()
        centered.alignment = .center
        centered.paragraphSpacing = 6
        let attributes: [NSAttributedString.Key: Any] = [
            .font: NSFont.systemFont(ofSize: NSFont.smallSystemFontSize),
            .foregroundColor: NSColor.labelColor,
            .paragraphStyle: centered
        ]
        let credits = NSMutableAttributedString(string: "Builds Kindle dictionaries from Wiktionary.\n",
                                                attributes: attributes)
        credits.append(NSAttributedString(string: website.absoluteString,
                                          attributes: attributes.merging([.link: website]) { $1 }))
        credits.append(NSAttributedString(string: "\nBSD 3-Clause License", attributes: attributes))
        return credits
    }
}
