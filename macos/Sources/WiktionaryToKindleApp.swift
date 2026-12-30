import SwiftUI

@main
struct WiktionaryToKindleApp: App {
    @State private var app = AppModel()

    var body: some Scene {
        Window("Wiktionary to Kindle", id: "main") {
            MainView(app: app)
        }
        .defaultSize(width: 600, height: 340)
        .windowResizability(.contentSize)
        .commands {
            CommandGroup(replacing: .appInfo) {
                Button("About Wiktionary to Kindle") { AboutPanel.show() }
            }
            CommandGroup(replacing: .toolbar) {
                pageItem(.build, key: "1")
                pageItem(.dumps, key: "2")
            }
            CommandGroup(replacing: .help) {
                Link("Wiktionary to Kindle on GitHub", destination: AboutPanel.website)
            }
        }

        Settings {
            SettingsView(app: app, settings: app.settings)
        }
    }

    private func pageItem(_ page: AppModel.Page, key: KeyEquivalent) -> some View {
        Toggle(page.rawValue, isOn: Binding { app.page == page } set: { _ in app.page = page })
            .keyboardShortcut(key)
    }
}
