package edu.self.w2k.config;

import java.util.Arrays;
import java.util.List;
import java.util.stream.Stream;

/**
 * A row of the entry layout editors. Unlike an {@link EntryLayout}, the rows also hold the parts left
 * out, so that switching one off and on again brings it back where it was.
 */
public record EntryLayoutRow(EntryPart part, boolean shown) {

    /** The rows an editor opens on: the parts shown, then those left out. */
    public static List<EntryLayoutRow> of(EntryLayout layout) {
        Stream<EntryLayoutRow> shown = layout.parts().stream().map(part -> new EntryLayoutRow(part, true));
        Stream<EntryLayoutRow> leftOut = Arrays.stream(EntryPart.values())
                .filter(part -> part != EntryPart.BLANK_LINE && !layout.parts().contains(part))
                .map(part -> new EntryLayoutRow(part, false));
        return Stream.concat(shown, leftOut).toList();
    }

    public boolean isBlankLine() {
        return part == EntryPart.BLANK_LINE;
    }

    /** Definitions cannot be left out, and a blank line is removed instead. */
    public boolean isOptional() {
        return part != EntryPart.DEFINITIONS && !isBlankLine();
    }
}
