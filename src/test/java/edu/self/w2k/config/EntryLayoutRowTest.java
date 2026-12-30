package edu.self.w2k.config;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.assertj.core.api.Assertions.assertThat;

@ExtendWith(MockitoExtension.class)
class EntryLayoutRowTest {

    @Test
    void should_list_the_parts_left_out_below_the_others_when_the_layout_is_not_the_full_one() {
        // When
        assertThat(EntryLayoutRow.of(EntryLayout.parse("etymology,-,definitions,part-of-speech")))
                // Then
                .containsExactly(new EntryLayoutRow(EntryPart.ETYMOLOGY, true),
                                 new EntryLayoutRow(EntryPart.BLANK_LINE, true),
                                 new EntryLayoutRow(EntryPart.DEFINITIONS, true),
                                 new EntryLayoutRow(EntryPart.PART_OF_SPEECH, true),
                                 new EntryLayoutRow(EntryPart.PRONUNCIATION, false),
                                 new EntryLayoutRow(EntryPart.SYNONYMS, false),
                                 new EntryLayoutRow(EntryPart.FORMS, false));
    }

    @Test
    void should_only_let_a_part_be_left_out_when_it_is_neither_the_definitions_nor_a_blank_line() {
        // When / Then
        assertThat(EntryLayoutRow.of(EntryLayout.FULL)).filteredOn(row -> !row.isOptional())
                .extracting(EntryLayoutRow::part)
                .containsOnly(EntryPart.DEFINITIONS, EntryPart.BLANK_LINE);
    }
}
