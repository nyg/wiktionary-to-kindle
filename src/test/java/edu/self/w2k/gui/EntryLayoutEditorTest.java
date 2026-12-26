package edu.self.w2k.gui;

import edu.self.w2k.config.EntryLayout;
import edu.self.w2k.config.EntryPart;
import edu.self.w2k.gui.EntryLayoutEditor.Row;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.assertj.core.api.Assertions.assertThat;

@ExtendWith(MockitoExtension.class)
class EntryLayoutEditorTest {

    @Test
    void should_list_the_parts_left_out_below_the_others_when_opened() {
        // When
        EntryLayoutEditor unit = new EntryLayoutEditor(
                EntryLayout.parse("etymology,-,definitions,part-of-speech,pronunciation"));

        // Then
        assertThat(unit.rows()).containsExactly(new Row(EntryPart.ETYMOLOGY, true),
                                                new Row(EntryPart.BLANK_LINE, true),
                                                new Row(EntryPart.DEFINITIONS, true),
                                                new Row(EntryPart.PART_OF_SPEECH, true),
                                                new Row(EntryPart.PRONUNCIATION, true),
                                                new Row(EntryPart.SYNONYMS, false),
                                                new Row(EntryPart.FORMS, false));
    }

    @Test
    void should_follow_the_rows_when_one_is_moved_up_or_down() {
        // Given
        EntryLayoutEditor unit = new EntryLayoutEditor(EntryLayout.parse("definitions,etymology,synonyms"));

        // When
        unit.move(2, 0);
        unit.move(1, 2);

        // Then
        assertThat(unit.layoutProperty().get()).isEqualTo(EntryLayout.parse("synonyms,etymology,definitions"));
    }

    @Test
    void should_bring_a_part_back_where_it_was_when_it_is_switched_off_and_on() {
        // Given
        EntryLayoutEditor unit = new EntryLayoutEditor(EntryLayout.parse("definitions,etymology,synonyms"));

        // When
        unit.show(1, false);
        EntryLayout without = unit.layoutProperty().get();
        unit.show(1, true);

        // Then
        assertThat(without).isEqualTo(EntryLayout.parse("definitions,synonyms"));
        assertThat(unit.layoutProperty().get()).isEqualTo(EntryLayout.parse("definitions,etymology,synonyms"));
    }

    @Test
    void should_add_and_remove_a_blank_line_below_the_given_row() {
        // Given
        EntryLayoutEditor unit = new EntryLayoutEditor(EntryLayout.parse("definitions,etymology"));

        // When
        int added = unit.addBlankLineBelow(0);
        EntryLayout separated = unit.layoutProperty().get();
        unit.removeBlankLine(added);

        // Then
        assertThat(added).isEqualTo(1);
        assertThat(separated).isEqualTo(EntryLayout.parse("definitions,-,etymology"));
        assertThat(unit.layoutProperty().get()).isEqualTo(EntryLayout.parse("definitions,etymology"));
    }

    @Test
    void should_restore_everything_when_the_full_layout_is_loaded() {
        // Given
        EntryLayoutEditor unit = new EntryLayoutEditor(EntryLayout.parse("forms,definitions"));

        // When
        unit.examplesProperty().set(true);
        EntryLayout withExamples = unit.layoutProperty().get();
        unit.load(EntryLayout.FULL);

        // Then
        assertThat(withExamples).isEqualTo(EntryLayout.parse("forms,definitions+examples"));
        assertThat(unit.layoutProperty().get()).isEqualTo(EntryLayout.FULL);
        assertThat(unit.rows()).hasSameSizeAs(EntryLayout.FULL.parts());
    }
}
