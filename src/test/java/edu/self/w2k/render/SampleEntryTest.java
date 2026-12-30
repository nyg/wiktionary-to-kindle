package edu.self.w2k.render;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.junit.jupiter.MockitoExtension;

import edu.self.w2k.config.EntryLayout;
import edu.self.w2k.render.EntryBlock.Item;
import edu.self.w2k.render.EntryBlock.Line;
import edu.self.w2k.render.EntryBlock.Run;

import static org.assertj.core.api.Assertions.assertThat;

@ExtendWith(MockitoExtension.class)
class SampleEntryTest {

    @Test
    void should_show_every_part_when_the_layout_is_full() {
        // When
        List<EntryBlock> preview = SampleEntry.preview(EntryLayout.FULL);

        // Then
        assertThat(preview).containsExactly(
                new Line(List.of(new Run("lantern", false, true))),
                new Line(List.of(new Run("noun", true, false), new Run(" /ˈlæn.tən/", false, false))),
                new Item("1.", List.of(
                        new Line(List.of(new Run("A portable light in a protective case.", false, false))),
                        new Item("•", List.of(new Line(List.of(new Run("She hung the ", false, false),
                                                               new Run("lantern", false, true),
                                                               new Run(" by the door.", false, false))))))),
                new Item("2.", List.of(
                        new Line(List.of(new Run("(architecture) A structure on a roof that lets in light.",
                                                 false, false))))),
                new Line(List.of(new Run("\u00a0", false, false))),
                new Line(List.of(new Run("[From Middle English lanterne, from Old French lanterne.]", false, false))),
                new Line(List.of(new Run("\u00a0", false, false))),
                new Line(List.of(new Run("≈ lamp, light", false, false))),
                new Line(List.of(new Run("\u00a0", false, false))),
                new Line(List.of(new Run("Forms:", true, false))),
                new Item("•", List.of(new Line(List.of(new Run("pl.: lanterns", false, false))))));
    }

    @Test
    void should_follow_the_layout_when_it_is_not_the_full_one() {
        // When
        List<EntryBlock> preview = SampleEntry.preview(EntryLayout.parse("synonyms,definitions"));

        // Then
        assertThat(preview).hasSize(4)
                .startsWith(new Line(List.of(new Run("lantern", false, true))),
                            new Line(List.of(new Run("≈ lamp, light", false, false))))
                .contains(new Item("1.", List.of(
                        new Line(List.of(new Run("A portable light in a protective case.", false, false))))));
    }
}
