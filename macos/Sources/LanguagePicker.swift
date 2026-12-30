import SwiftUI

/// A pop-up button over a searchable list: an edition offers up to several hundred languages, too many for a menu.
struct LanguagePicker: View {
    let languages: [Language]
    let placeholder: String
    @Binding var selection: Language?

    @State private var isPresented = false

    var body: some View {
        Button {
            isPresented = true
        } label: {
            HStack(spacing: 6) {
                Text(selection?.label ?? placeholder)
                    .foregroundStyle(selection == nil ? .secondary : .primary)
                Image(systemName: "chevron.up.chevron.down")
                    .imageScale(.small)
                    .foregroundStyle(.secondary)
            }
        }
        .popover(isPresented: $isPresented, arrowEdge: .bottom) {
            LanguageList(languages: languages, selection: $selection, isPresented: $isPresented)
        }
    }
}

private struct LanguageList: View {
    let languages: [Language]
    @Binding var selection: Language?
    @Binding var isPresented: Bool

    @State private var query = ""
    @State private var highlighted: Language.ID?
    @FocusState private var isSearching: Bool

    init(languages: [Language], selection: Binding<Language?>, isPresented: Binding<Bool>) {
        self.languages = languages
        _selection = selection
        _isPresented = isPresented
        _highlighted = State(initialValue: selection.wrappedValue?.id ?? languages.first?.id)
    }

    private var matches: [Language] {
        let text = query.trimmingCharacters(in: .whitespaces)
        guard !text.isEmpty else { return languages }
        return languages.filter {
            $0.name.localizedStandardContains(text) || $0.code.lowercased().hasPrefix(text.lowercased())
        }
    }

    var body: some View {
        VStack(spacing: 0) {
            TextField("Search", text: $query, prompt: Text("Search languages"))
                .textFieldStyle(.roundedBorder)
                .labelsHidden()
                .focused($isSearching)
                .padding(10)
                .onSubmit { choose(highlighted) }
                .onKeyPress(.downArrow) { move(by: 1) }
                .onKeyPress(.upArrow) { move(by: -1) }
            Divider()
            ScrollViewReader { proxy in
                List(matches, selection: $highlighted) { language in
                    HStack {
                        Text(language.label)
                        Spacer()
                        if language.senses > 0 {
                            Text("\(language.senses.formatted(.number.notation(.compactName))) senses")
                                .foregroundStyle(.secondary)
                                .monospacedDigit()
                        }
                    }
                    .contentShape(.rect)
                    .onTapGesture { choose(language.id) }
                }
                .listStyle(.plain)
                .task(id: highlighted) {
                    if let highlighted { proxy.scrollTo(highlighted) }
                }
            }
            .overlay {
                if matches.isEmpty { ContentUnavailableView.search(text: query) }
            }
        }
        .frame(width: 340, height: 360)
        .onAppear { isSearching = true }
        .onChange(of: query) { highlighted = matches.first?.id }
    }

    private func move(by offset: Int) -> KeyPress.Result {
        let current = matches.firstIndex { $0.id == highlighted } ?? -1
        let next = current + offset
        if matches.indices.contains(next) { highlighted = matches[next].id }
        return .handled
    }

    private func choose(_ id: Language.ID?) {
        guard let language = matches.first(where: { $0.id == id }) else { return }
        selection = language
        isPresented = false
    }
}
