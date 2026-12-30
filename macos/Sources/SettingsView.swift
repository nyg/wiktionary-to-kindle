import SwiftUI
import UniformTypeIdentifiers

struct SettingsView: View {
    @Bindable var app: AppModel
    @Bindable var settings: SettingsModel

    var body: some View {
        TabView(selection: $app.settingsPage) {
            Tab("General", systemImage: "gearshape", value: .general) {
                GeneralSettingsView(settings: settings)
            }
            Tab("Entry Layout", systemImage: "text.book.closed", value: .entryLayout) {
                EntryLayoutView(model: app.entryLayout, settings: settings)
            }
        }
        .alert("The settings could not be read or saved", isPresented: isPresent($settings.error)) {
        } message: {
            Text(settings.error ?? "")
        }
    }
}

private struct GeneralSettingsView: View {
    let settings: SettingsModel

    var body: some View {
        Form {
            if let preferences = settings.preferences {
                Section("Folders") {
                    PathRow(title: "Dumps", path: preferences.dumpsDir, type: .folder) {
                        settings.save(.init(dumpsDir: $0))
                    }
                    PathRow(title: "Dictionaries", path: preferences.dictionariesDir, type: .folder) {
                        settings.save(.init(dictionariesDir: $0))
                    }
                    Toggle(isOn: Binding { preferences.deleteIntermediateFiles } set: {
                        settings.save(.init(deleteIntermediateFiles: $0))
                    }) {
                        Text("Delete intermediate files")
                        Text("The files a build feeds to kindling-cli, in the “intermediate” folder beside the dictionaries.")
                    }
                }
                Section {
                    PathRow(title: "Program", path: preferences.kindlingCliPath, type: .data, placeholder: "Automatic") {
                        settings.save(.init(kindlingCliPath: $0))
                    }
                    VersionField(version: preferences.kindlingVersion ?? "",
                                 defaultVersion: preferences.defaultKindlingVersion) {
                        settings.save(.init(kindlingVersion: $0))
                    }
                    .disabled(preferences.kindlingCliPath != nil)
                } header: {
                    Text("kindling-cli")
                } footer: {
                    Text("Automatic uses the kindling-cli found on the PATH, or downloads this version of it.")
                        .foregroundStyle(.secondary)
                }
            }
        }
        .formStyle(.grouped)
        .scrollDisabled(true)
        .frame(width: 560)
        .fixedSize(horizontal: false, vertical: true)
    }
}

private struct PathRow: View {
    let title: String
    let path: String?
    let type: UTType
    var placeholder = ""
    let choose: (String) -> Void

    @State private var isChoosing = false

    var body: some View {
        LabeledContent(title) {
            HStack {
                Text(path.map(abbreviated) ?? placeholder)
                    .lineLimit(1)
                    .truncationMode(.middle)
                    .help(path ?? "")
                if path != nil, !placeholder.isEmpty {
                    Button("Use \(placeholder)") { choose("") }
                }
                Button("Choose…") { isChoosing = true }
            }
        }
        .fileImporter(isPresented: $isChoosing, allowedContentTypes: [type]) {
            if case .success(let url) = $0 { choose(url.path(percentEncoded: false)) }
        }
        .fileDialogDefaultDirectory(path.map { URL(filePath: $0) })
    }

    private func abbreviated(_ path: String) -> String {
        (path as NSString).abbreviatingWithTildeInPath
    }
}

private struct VersionField: View {
    let version: String
    let defaultVersion: String
    let save: (String) -> Void

    @State private var text = ""
    @FocusState private var isFocused: Bool

    var body: some View {
        TextField("Version", text: $text, prompt: Text(defaultVersion))
            .focused($isFocused)
            .onSubmit(commit)
            .onChange(of: isFocused) { if !isFocused { commit() } }
            .onDisappear(perform: commit)
            .onChange(of: version, initial: true) { text = version }
    }

    private func commit() {
        let trimmed = text.trimmingCharacters(in: .whitespaces)
        if trimmed != version { save(trimmed) }
    }
}
