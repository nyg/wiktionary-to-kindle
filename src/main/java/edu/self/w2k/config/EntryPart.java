package edu.self.w2k.config;

import java.util.Arrays;
import java.util.Optional;

import com.fasterxml.jackson.annotation.JsonValue;

/** A building block of a dictionary entry. */
public enum EntryPart {

    PART_OF_SPEECH("part-of-speech", "Part of speech"),
    PRONUNCIATION("pronunciation", "Pronunciation"),
    DEFINITIONS("definitions", "Definitions"),
    ETYMOLOGY("etymology", "Etymology"),
    SYNONYMS("synonyms", "Synonyms and antonyms"),
    FORMS("forms", "Table of forms"),
    BLANK_LINE("-", "Blank line");

    private final String key;
    private final String label;

    EntryPart(String key, String label) {
        this.key = key;
        this.label = label;
    }

    @JsonValue
    public String key() {
        return key;
    }

    public String label() {
        return label;
    }

    public static Optional<EntryPart> fromKey(String key) {
        return Arrays.stream(values())
                     .filter(part -> part.key.equalsIgnoreCase(key))
                     .findFirst();
    }
}
