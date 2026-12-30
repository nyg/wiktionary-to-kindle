import SwiftUI

@main
struct WiktionaryToKindleApp: App {
    @State private var model = BuildModel()

    var body: some Scene {
        Window("Wiktionary to Kindle", id: "main") {
            BuildView(model: model)
                .frame(minWidth: 520, idealWidth: 600, maxWidth: 820)
        }
        .defaultSize(width: 600, height: 305)
        .windowResizability(.contentSize)
    }
}
