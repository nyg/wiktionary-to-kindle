package edu.self.w2k.render;

import java.util.ArrayList;
import java.util.List;

/**
 * Stacks the parts of an entry in the order they are added. A blank line is only written once
 * something follows it, so a part the entry does not have never leaves a gap behind.
 */
final class EntryBody {

    // A Kindle popup ignores CSS margins, and a div stacks flush against the next: a blank line takes a line.
    private static final String BLANK_LINE = "<div>&#160;</div>";

    private final StringBuilder html = new StringBuilder();
    private final List<String> line = new ArrayList<>();
    private boolean blankLineDue;

    /** Adds text that shares its line with the inline parts next to it. */
    void addInline(String text) {
        if (!text.isEmpty()) {
            line.add(text);
        }
    }

    void addBlock(String block) {
        endLine();
        append(block);
    }

    void addBlankLine() {
        endLine();
        blankLineDue = true;
    }

    String toHtml() {
        endLine();
        return html.toString();
    }

    private void endLine() {
        if (!line.isEmpty()) {
            append("<div>" + String.join(" ", line) + "</div>");
            line.clear();
        }
    }

    private void append(String block) {
        if (block.isEmpty()) {
            return;
        }
        if (blankLineDue && !html.isEmpty()) {
            html.append(BLANK_LINE);
        }
        blankLineDue = false;
        html.append(block);
    }
}
