import SwiftUI

struct MainView: View {
    @Bindable var app: AppModel

    var body: some View {
        Group {
            switch app.page {
            case .build: BuildView(app: app, model: app.build)
            case .dumps: DumpsView(app: app, model: app.dumps).frame(minHeight: 300, idealHeight: 340)
            }
        }
        .frame(minWidth: 520, idealWidth: 600, maxWidth: 820)
        .toolbar {
            ToolbarItem(placement: .principal) {
                Picker("Page", selection: $app.page) {
                    ForEach(AppModel.Page.allCases) { Text($0.rawValue).tag($0) }
                }
                .pickerStyle(.segmented)
                .labelsHidden()
            }
        }
        .toolbar(removing: .title)
        .onAppear { app.start() }
        .onReceive(NotificationCenter.default.publisher(for: NSApplication.didBecomeActiveNotification)) { _ in
            app.reload()
        }
    }
}
