import SwiftUI

/// The sample entry as a Kindle shows it, black on white whatever the system appearance.
struct EntryPreview: View {
    let blocks: [EntryBlock]

    var body: some View {
        ScrollView {
            EntryBlocks(blocks: blocks)
                .font(.system(size: 14, design: .serif))
                .padding(14)
                .frame(maxWidth: .infinity, alignment: .leading)
        }
        .foregroundStyle(.black)
        .background(.white)
        .environment(\.colorScheme, .light)
    }
}

private struct EntryBlocks: View {
    let blocks: [EntryBlock]

    var body: some View {
        VStack(alignment: .leading, spacing: 0) {
            ForEach(blocks.indices, id: \.self) { index in
                switch blocks[index] {
                case .line(let runs):
                    Text(runs.map(attributed).reduce(AttributedString(), +))
                case .item(let marker, let content):
                    HStack(alignment: .firstTextBaseline, spacing: 6) {
                        Text(marker)
                        EntryBlocks(blocks: content)
                    }
                    .padding(.leading, 10)
                }
            }
        }
    }

    private func attributed(_ run: EntryBlock.Run) -> AttributedString {
        var intent: InlinePresentationIntent = []
        if run.italic { intent.insert(.emphasized) }
        if run.bold { intent.insert(.stronglyEmphasized) }
        var text = AttributedString(run.text)
        text.inlinePresentationIntent = intent
        return text
    }
}
