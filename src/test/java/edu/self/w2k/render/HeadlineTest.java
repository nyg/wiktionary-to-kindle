package edu.self.w2k.render;

import java.util.List;

import edu.self.w2k.model.WiktionaryEntry;
import edu.self.w2k.model.WiktionarySense;
import edu.self.w2k.model.WiktionarySound;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.assertj.core.api.Assertions.assertThat;

@ExtendWith(MockitoExtension.class)
class HeadlineTest {

    @Test
    void should_show_part_of_speech_gender_and_pronunciation_when_the_entry_has_all_three() {
        // Given
        WiktionaryEntry entry = new WiktionaryEntry("chat", "fr", "noun", List.of(), List.of())
                .withPosTitle("Nom commun 1")
                .withTags(List.of("masculine", "letter"))
                .withSounds(List.of(new WiktionarySound(null), new WiktionarySound("\\ʃa\\"), new WiktionarySound("[ʃɑ]")));

        // When
        String grammar = Headline.grammar("fr", entry);
        String pronunciation = Headline.pronunciation(entry);

        // Then
        assertThat(grammar).isEqualTo("<i>Nom commun, m.</i>");
        assertThat(pronunciation).isEqualTo("\\ʃa\\");
    }

    @Test
    void should_wrap_the_pronunciation_in_slashes_when_the_edition_leaves_it_bare() {
        // Given
        WiktionaryEntry entry = new WiktionaryEntry("λέξη", "el", "noun", List.of(), List.of())
                .withSounds(List.of(new WiktionarySound("ˈle.ksi")));

        // When
        String grammar = Headline.grammar("el", entry);
        String pronunciation = Headline.pronunciation(entry);

        // Then
        assertThat(grammar).isEqualTo("<i>ουσιαστικό</i>");
        assertThat(pronunciation).isEqualTo("/ˈle.ksi/");
    }

    @Test
    void should_take_the_gender_from_the_senses_when_the_entry_has_no_tags_of_its_own() {
        // Given
        WiktionarySense cat = new WiktionarySense(List.of("cat"), List.of(), List.of())
                .withTags(List.of("masculine"));
        WiktionarySense tomcat = new WiktionarySense(List.of("tomcat"), List.of(), List.of())
                .withTags(List.of("masculine", "specifically"));
        WiktionarySense glossless = new WiktionarySense(List.of(), List.of(), List.of());
        WiktionaryEntry entry = new WiktionaryEntry("chat", "fr", "noun", List.of(cat, tomcat, glossless), List.of());

        // When
        String grammar = Headline.grammar("en", entry);
        String pronunciation = Headline.pronunciation(entry);

        // Then
        assertThat(grammar).isEqualTo("<i>noun, m.</i>");
        assertThat(pronunciation).isEmpty();
    }

    @Test
    void should_show_the_pronunciation_alone_when_nothing_else_is_known() {
        // Given
        WiktionaryEntry entry = new WiktionaryEntry("x", "en", null, List.of(), List.of())
                .withSounds(List.of(new WiktionarySound("/ɛks/")));

        // When
        String grammar = Headline.grammar("en", entry);
        String pronunciation = Headline.pronunciation(entry);

        // Then
        assertThat(grammar).isEmpty();
        assertThat(pronunciation).isEqualTo("/ɛks/");
    }

    @Test
    void should_be_empty_when_the_entry_has_no_part_of_speech_grammar_or_pronunciation() {
        // Given
        WiktionaryEntry entry = new WiktionaryEntry("x", "en", null, List.of(), List.of());

        // When
        String grammar = Headline.grammar("en", entry);
        String pronunciation = Headline.pronunciation(entry);

        // Then
        assertThat(grammar).isEmpty();
        assertThat(pronunciation).isEmpty();
    }
}
