package edu.self.w2k.render;

import java.util.List;

import edu.self.w2k.model.WiktionaryEntry;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.assertj.core.api.Assertions.assertThat;

@ExtendWith(MockitoExtension.class)
class EtymologyTest {

    @Test
    void should_bracket_the_etymology_when_the_entry_has_one() {
        // Given
        WiktionaryEntry entry = new WiktionaryEntry("accueil", "fr", "noun", List.of(), List.of())
                .withEtymologyTexts(List.of("Déverbal de accueillir."));
        StringBuilder html = new StringBuilder();

        // When
        Etymology.appendTo(html, entry);

        // Then
        assertThat(html).hasToString("<div>[Déverbal de accueillir.]</div>");
    }

    @Test
    void should_append_nothing_when_the_entry_has_no_etymology() {
        // Given
        WiktionaryEntry entry = new WiktionaryEntry("x", "fr", "noun", List.of(), List.of());
        StringBuilder html = new StringBuilder();

        // When
        Etymology.appendTo(html, entry);

        // Then
        assertThat(html).isEmpty();
    }

    @Test
    void should_keep_each_part_on_its_own_line_when_the_edition_lists_several() {
        // Given
        WiktionaryEntry entry = new WiktionaryEntry("chat", "fro", "noun", List.of(), List.of())
                .withEtymologyTexts(List.of("(Nom 1) Du latin cattus.", "(Nom 2) À rapprocher de chaffaut."));

        // When
        List<String> result = Etymology.linesOf(entry);

        // Then
        assertThat(result).containsExactly("(Nom 1) Du latin cattus.", "(Nom 2) À rapprocher de chaffaut.");
    }

    @Test
    void should_drop_the_ancestry_tree_when_the_english_edition_prints_one() {
        // Given
        WiktionaryEntry entry = new WiktionaryEntry("dictionary", "en", "noun", List.of(), List.of())
                .withEtymologyText("""
                        Etymology tree
                        Proto-Italic *deikō
                        Latin dīcō
                        ▲
                        English dictionary
                        From Middle English dixionare, a learned borrowing from Medieval Latin dictiōnārium.""");

        // When
        List<String> result = Etymology.linesOf(entry);

        // Then
        assertThat(result)
                .containsExactly("From Middle English dixionare, a learned borrowing from Medieval Latin dictiōnārium.");
    }

    @Test
    void should_drop_the_whole_tree_when_a_node_ends_in_an_abbreviation() {
        // Given
        WiktionaryEntry entry = new WiktionaryEntry("gardło", "csb", "noun", List.of(), List.of())
                .withLang("Kashubian")
                .withEtymologyText("""
                        Etymology tree
                        Proto-Indo-European *gʷerh₃-der.
                        Proto-Slavic *gъ̀rdlo
                        Kashubian gardło
                        Inherited from Proto-Slavic *gъ̀rdlo.""");

        // When
        List<String> result = Etymology.linesOf(entry);

        // Then
        assertThat(result).containsExactly("Inherited from Proto-Slavic *gъ̀rdlo.");
    }

    @Test
    void should_keep_the_prose_when_it_is_short_and_has_no_period() {
        // Given
        WiktionaryEntry entry = new WiktionaryEntry("cadens", "la", "verb", List.of(), List.of())
                .withLang("Latin")
                .withEtymologyText("""
                        Etymology tree
                        Latin cadō
                        Latin cadēns
                        Present active participle of cadō (“fall”)""");

        // When
        List<String> result = Etymology.linesOf(entry);

        // Then
        assertThat(result).containsExactly("Present active participle of cadō (“fall”)");
    }

    @Test
    void should_drop_the_tree_when_the_word_is_a_reconstruction() {
        // Given
        WiktionaryEntry entry = new WiktionaryEntry("durьnъ", "sla-pro", "adj", List.of(), List.of())
                .withLang("Proto-Slavic")
                .withEtymologyText("""
                        Etymology tree
                        Proto-Indo-European *-nósder.
                        Proto-Slavic *durьnъ
                        From *durь + *-ьnъ.""");

        // When
        List<String> result = Etymology.linesOf(entry);

        // Then
        assertThat(result).containsExactly("From *durь + *-ьnъ.");
    }

    @Test
    void should_drop_every_tree_and_keep_the_prose_around_them_when_the_text_has_several() {
        // Given
        WiktionaryEntry entry = new WiktionaryEntry("-о-", "bg", "interfix", List.of(), List.of())
                .withLang("Bulgarian")
                .withEtymologyText("""
                        Of two origins.
                        Etymology tree
                        Proto-Slavic *-o-
                        Bulgarian -о-
                        For native terms, inherited from Proto-Slavic *-o-.
                        Etymology tree
                        Latin -o-lbor.
                        Bulgarian -о-
                        For borrowings, borrowed from Latin -o-.""");

        // When
        List<String> result = Etymology.linesOf(entry);

        // Then
        assertThat(result).containsExactly(
                "Of two origins.",
                "For native terms, inherited from Proto-Slavic *-o-.",
                "For borrowings, borrowed from Latin -o-.");
    }

    @Test
    void should_break_the_line_and_draw_a_bullet_when_the_text_carries_wiki_list_items() {
        // Given
        WiktionaryEntry entry = new WiktionaryEntry("είναι", "el", "verb", List.of(), List.of())
                .withEtymologyText("""
                        From Ancient Greek εἶναι.
                        * (For the noun): Semantic loan from German Sein.
                        *
                        ** (For the verb) From Medieval Greek ἔναι.""");
        StringBuilder html = new StringBuilder();

        // When
        Etymology.appendTo(html, entry);

        // Then
        assertThat(html).hasToString("<div>[From Ancient Greek εἶναι."
                + "<br/>• (For the noun): Semantic loan from German Sein."
                + "<br/>• (For the verb) From Medieval Greek ἔναι.]</div>");
    }

    @Test
    void should_strip_wiki_magic_words_and_language_markers_when_cleaning() {
        // Given
        WiktionaryEntry entry = new WiktionaryEntry("x", "de", "noun", List.of(), List.of())
                .withEtymologyTexts(List.of("Substantiv zu dem Verb ordiri ^(→ la)\n__NOEDITSECTION__"));

        // When
        List<String> result = Etymology.linesOf(entry);

        // Then
        assertThat(result).containsExactly("Substantiv zu dem Verb ordiri");
    }

    @Test
    void should_keep_the_whole_text_when_it_runs_long() {
        // Given
        String history = "lorem ".repeat(400).strip();
        WiktionaryEntry entry = new WiktionaryEntry("x", "en", "noun", List.of(), List.of())
                .withEtymologyText(history);

        // When
        List<String> result = Etymology.linesOf(entry);

        // Then
        assertThat(result).containsExactly(history);
    }
}
