package edu.self.w2k.config;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * What a dictionary entry shows, from top to bottom. Written as a comma-separated list of
 * {@link EntryPart} keys, both in the preferences file and on the command line, with {@code full}
 * for {@link #FULL}.
 *
 * @param parts    the parts shown, in order; only {@link EntryPart#BLANK_LINE} may repeat, and
 *                 {@link EntryPart#DEFINITIONS} has to be there
 * @param examples whether each definition is followed by its examples; they are not a part of their
 *                 own because an example says nothing away from the definition it illustrates
 */
public record EntryLayout(List<EntryPart> parts, boolean examples) {

    public static final EntryLayout FULL = new EntryLayout(
            List.of(EntryPart.PART_OF_SPEECH, EntryPart.PRONUNCIATION, EntryPart.DEFINITIONS,
                    EntryPart.BLANK_LINE, EntryPart.ETYMOLOGY,
                    EntryPart.BLANK_LINE, EntryPart.SYNONYMS,
                    EntryPart.BLANK_LINE, EntryPart.FORMS),
            true);

    private static final String FULL_KEY = "full";
    private static final String SEPARATOR = ",";
    private static final String DEFINITIONS_WITH_EXAMPLES = EntryPart.DEFINITIONS.key() + "+examples";

    public EntryLayout {
        parts = List.copyOf(parts);
        Set<EntryPart> seen = EnumSet.noneOf(EntryPart.class);
        for (EntryPart part : parts) {
            if (!seen.add(part) && part != EntryPart.BLANK_LINE) {
                throw new IllegalArgumentException("'%s' is listed twice".formatted(part.key()));
            }
        }
        if (!seen.contains(EntryPart.DEFINITIONS)) {
            throw new IllegalArgumentException("'%s' is missing".formatted(EntryPart.DEFINITIONS.key()));
        }
    }

    /** @throws IllegalArgumentException if the list is not a valid layout, so a typo never drops a part silently */
    public static EntryLayout parse(String text) {
        if (FULL_KEY.equalsIgnoreCase(text.strip())) {
            return FULL;
        }
        List<EntryPart> parts = new ArrayList<>();
        boolean examples = false;
        for (String item : text.split(SEPARATOR, -1)) {
            String key = item.strip();
            if (DEFINITIONS_WITH_EXAMPLES.equalsIgnoreCase(key)) {
                parts.add(EntryPart.DEFINITIONS);
                examples = true;
            }
            else {
                parts.add(EntryPart.fromKey(key).orElseThrow(() -> new IllegalArgumentException(
                        "'%s' is not one of %s".formatted(key, String.join(", ", keys())))));
            }
        }
        return new EntryLayout(parts, examples);
    }

    /** The form {@link #parse} reads back. */
    public String format() {
        if (equals(FULL)) {
            return FULL_KEY;
        }
        return parts.stream()
                    .map(part -> part == EntryPart.DEFINITIONS && examples ? DEFINITIONS_WITH_EXAMPLES : part.key())
                    .collect(Collectors.joining(SEPARATOR));
    }

    /** The parts shown, in a sentence short enough for a form. */
    public String summary() {
        if (equals(FULL)) {
            return "Everything";
        }
        String shown = parts.stream()
                            .filter(part -> part != EntryPart.BLANK_LINE)
                            .map(part -> part == EntryPart.DEFINITIONS && examples
                                    ? part.label() + " with examples"
                                    : part.label())
                            .collect(Collectors.joining(", "))
                            .toLowerCase(Locale.ROOT);
        return Character.toUpperCase(shown.charAt(0)) + shown.substring(1);
    }

    private static List<String> keys() {
        List<String> keys = new ArrayList<>();
        for (EntryPart part : EntryPart.values()) {
            keys.add(part.key());
            if (part == EntryPart.DEFINITIONS) {
                keys.add(DEFINITIONS_WITH_EXAMPLES);
            }
        }
        return keys;
    }
}
