import SwiftUI

struct BuildView: View {
    let app: AppModel
    @Bindable var model: BuildModel

    @Environment(\.openSettings) private var openSettings

    var body: some View {
        VStack(spacing: 0) {
            Form {
                Section {
                    LabeledContent("Wiktionary edition") {
                        LanguagePicker(languages: model.editions,
                                       placeholder: model.editions.isEmpty ? "Loading…" : "Choose…",
                                       selection: $model.edition)
                            .disabled(model.editions.isEmpty)
                    }

                    LabeledContent("Word language") {
                        LanguagePicker(languages: model.wordLanguages,
                                       placeholder: wordLanguagePlaceholder,
                                       selection: $model.wordLanguage)
                            .disabled(model.wordLanguages.isEmpty)
                    }

                    LabeledContent("Entry layout") {
                        HStack {
                            Text(layoutSummary)
                                .lineLimit(1)
                                .truncationMode(.tail)
                                .frame(maxWidth: 260, alignment: .trailing)
                                .help(layoutSummary)
                            Button("Customize…") {
                                app.settingsPage = .entryLayout
                                openSettings()
                            }
                        }
                    }

                    LabeledContent("Dictionary title", value: model.title ?? "—")
                }
                .disabled(model.isRunning)

                Section {
                    DisclosureGroup("Log", isExpanded: $model.showsLog) {
                        LogView(console: model.console)
                            .frame(height: 220)
                    }
                }
            }
            .formStyle(.grouped)
            .scrollDisabled(true)
            .fixedSize(horizontal: false, vertical: true)

            Divider()
            footer
        }
    }

    private var layoutSummary: String { app.settings.preferences?.entryLayoutSummary ?? "" }

    private var wordLanguagePlaceholder: String {
        if model.edition == nil { return "Choose an edition first" }
        return model.wordLanguages.isEmpty ? "Loading…" : "Choose…"
    }

    private var footer: some View {
        HStack(spacing: 12) {
            status
                .frame(maxWidth: .infinity, alignment: .leading)
            if let output = model.output {
                Button("Show in Finder") {
                    NSWorkspace.shared.activateFileViewerSelecting([output])
                }
            }
            if model.isRunning {
                Button("Cancel", role: .cancel) { model.cancel() }
                    .keyboardShortcut(.cancelAction)
            }
            Button("Build Dictionary") { model.start() }
                .keyboardShortcut(.defaultAction)
                .disabled(!model.canStart)
        }
        .controlSize(.large)
        .padding(.horizontal, 20)
        .padding(.vertical, 14)
        .frame(minHeight: 60)
    }

    @ViewBuilder
    private var status: some View {
        switch model.phase {
        case .idle:
            Text(verbatim: "")
        case .running(let progress):
            ProgressView(value: progress?.fraction) {
                Text(progress?.message ?? "Checking for a newer dump…")
                    .font(.callout)
                    .monospacedDigit()
            }
            .progressViewStyle(.linear)
            .controlSize(.small)
        case .finished(let url):
            Label(url.lastPathComponent, systemImage: "checkmark.circle.fill")
                .symbolRenderingMode(.multicolor)
                .lineLimit(1)
                .truncationMode(.middle)
        case .failed(let message):
            Label(message, systemImage: "exclamationmark.triangle.fill")
                .symbolRenderingMode(.multicolor)
                .lineLimit(2)
                .help(message)
        case .cancelled:
            Text("Cancelled").foregroundStyle(.secondary)
        }
    }
}
