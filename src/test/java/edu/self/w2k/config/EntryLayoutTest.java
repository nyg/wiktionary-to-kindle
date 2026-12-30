package edu.self.w2k.config;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

@ExtendWith(MockitoExtension.class)
class EntryLayoutTest {

    @Test
    void should_keep_the_order_and_the_blank_lines_when_parsing() {
        // When
        EntryLayout unit = EntryLayout.parse(" Etymology , -, definitions+examples,-,forms");

        // Then
        assertThat(unit.parts()).containsExactly(EntryPart.ETYMOLOGY, EntryPart.BLANK_LINE, EntryPart.DEFINITIONS,
                                                 EntryPart.BLANK_LINE, EntryPart.FORMS);
        assertThat(unit.examples()).isTrue();
    }

    @Test
    void should_leave_the_examples_out_when_definitions_are_listed_alone() {
        // When
        EntryLayout unit = EntryLayout.parse("definitions");

        // Then
        assertThat(unit).isEqualTo(new EntryLayout(List.of(EntryPart.DEFINITIONS), false));
    }

    @ParameterizedTest
    @ValueSource(strings = {"full", "definitions", "definitions+examples,-,-,etymology", "forms,pronunciation,definitions"})
    void should_write_the_text_it_was_read_from(String text) {
        // When
        String result = EntryLayout.parse(text).format();

        // Then
        assertThat(result).isEqualTo(text);
    }

    @Test
    void should_read_and_write_full_when_every_part_is_in_its_usual_place() {
        // Given
        String spelledOut = "part-of-speech,pronunciation,definitions+examples,-,etymology,-,synonyms,-,forms";

        // When
        EntryLayout unit = EntryLayout.parse(spelledOut);

        // Then
        assertThat(unit).isEqualTo(EntryLayout.FULL).isEqualTo(EntryLayout.parse("Full"));
        assertThat(unit.format()).isEqualTo("full");
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', textBlock = """
            full                                          | Everything
            definitions                                   | Definitions
            etymology,-,definitions+examples,-,synonyms   | Etymology, definitions with examples, synonyms and antonyms
            """)
    void should_sum_up_the_parts_in_their_own_order(String text, String summary) {
        // When / Then
        assertThat(EntryLayout.parse(text).summary()).isEqualTo(summary);
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', textBlock = """
            definitions,etimology             | 'etimology' is not one of part-of-speech, pronunciation, definitions, definitions+examples, etymology, synonyms, forms, -
            definitions,                      | '' is not one of
            definitions,full                  | 'full' is not one of
            etymology,forms                   | 'definitions' is missing
            forms,definitions,forms           | 'forms' is listed twice
            definitions,definitions+examples  | 'definitions' is listed twice
            """, quoteCharacter = '"')
    void should_say_what_is_wrong_when_the_list_is_not_a_layout(String text, String message) {
        // When / Then
        assertThatIllegalArgumentException().isThrownBy(() -> EntryLayout.parse(text))
                .withMessageContaining(message);
    }
}
