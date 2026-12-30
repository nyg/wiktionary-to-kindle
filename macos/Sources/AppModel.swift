import Observation

@MainActor
@Observable
final class AppModel {
    enum Page: String, CaseIterable, Identifiable {
        case build = "Build"
        case dumps = "Dumps"

        var id: Self { self }
    }

    enum SettingsPage {
        case general, entryLayout
    }

    var page = Page.build
    var settingsPage = SettingsPage.general

    let build: BuildModel
    let dumps: DumpsModel
    let settings: SettingsModel
    let entryLayout: EntryLayoutModel

    init() {
        let helper = HelperClient()
        build = BuildModel(helper: helper)
        dumps = DumpsModel(helper: helper)
        settings = SettingsModel(helper: helper)
        entryLayout = EntryLayoutModel(helper: helper, settings: settings)
    }

    func start() {
        build.loadEditions()
        settings.load()
    }

    /// The files may have changed while the app was in the background.
    func reload() {
        settings.load()
        if page == .dumps { dumps.refresh() }
    }
}
