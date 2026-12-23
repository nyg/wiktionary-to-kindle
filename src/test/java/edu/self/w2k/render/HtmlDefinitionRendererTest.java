package edu.self.w2k.render;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import edu.self.w2k.config.EntryLayout;
import edu.self.w2k.model.WiktionaryEntry;
import edu.self.w2k.model.WiktionaryExample;
import edu.self.w2k.model.WiktionaryForm;
import edu.self.w2k.model.WiktionaryFormOf;
import edu.self.w2k.model.WiktionaryLinkage;
import edu.self.w2k.model.WiktionarySense;
import edu.self.w2k.model.WiktionarySound;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.assertj.core.api.Assertions.assertThat;

@ExtendWith(MockitoExtension.class)
class HtmlDefinitionRendererTest {

    @Test
    void should_render_html_with_glosses_and_examples_when_senses_have_content() {
        // Given
        WiktionaryExample example = new WiktionaryExample("The apple fell from the tree.");
        WiktionarySense sense = new WiktionarySense(List.of("A round fruit"), List.of(example), List.of());
        WiktionaryEntry entry = new WiktionaryEntry("apple", "en", "noun", List.of(sense), List.of());
        HtmlDefinitionRenderer unit = new HtmlDefinitionRenderer();

        // When
        Optional<RenderedEntry> result = unit.render(entry);

        // Then
        assertThat(result).isPresent();
        String html = result.get().html();
        assertThat(html).isEqualTo("<div><i>noun</i></div>"
                + "<div>A round fruit<ul><li>The apple fell from the tree.</li></ul></div>");
        assertThat(result.get().inflectionForms()).isEmpty();
    }

    @Test
    void should_put_a_blank_line_between_senses_etymology_related_words_and_forms_when_entry_has_them_all() {
        // Given
        WiktionarySense ceremony = new WiktionarySense(List.of("Cérémonie de bienvenue."), List.of(), List.of());
        WiktionarySense lodging = new WiktionarySense(List.of("Fait d’héberger."), List.of(), List.of())
                .withTags(List.of("dated"));
        WiktionaryForm plural = new WiktionaryForm("accueils", List.of("plural"), null, null);
        WiktionaryEntry entry = new WiktionaryEntry("accueil", "fr", "noun", List.of(ceremony, lodging), List.of(plural))
                .withPosTitle("Nom commun")
                .withTags(List.of("masculine"))
                .withSounds(List.of(new WiktionarySound("\\a.kœj\\")))
                .withEtymologyTexts(List.of("Déverbal de accueillir."))
                .withSynonyms(List.of(new WiktionaryLinkage("réception")));
        HtmlDefinitionRenderer unit = new HtmlDefinitionRenderer();

        // When
        Optional<RenderedEntry> result = unit.render(entry);

        // Then
        assertThat(result).isPresent();
        assertThat(result.get().html()).isEqualTo("<div><i>Nom commun, m.</i> \\a.kœj\\</div>"
                + "<ol><li>Cérémonie de bienvenue.</li><li><i>(dated)</i> Fait d’héberger.</li></ol>"
                + "<div>&#160;</div>"
                + "<div>[Déverbal de accueillir.]</div>"
                + "<div>&#160;</div>"
                + "<div>≈ réception</div>"
                + "<div>&#160;</div>"
                + "<div><i>Forms:</i></div><ul><li>pl.: accueils</li></ul>");
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', textBlock = """
            definitions                                 | <div>An animal.</div>
            definitions+examples                        | <div>An animal.<ul><li>The cat sat.</li></ul></div>
            pronunciation,part-of-speech,definitions    | <div>/kat/ <i>noun</i></div><div>An animal.</div>
            etymology,-,definitions,synonyms            | <div>[From Latin cattus.]</div><div>&#160;</div><div>An animal.</div><div>≈ feline</div>
            forms,definitions,-,pronunciation           | <div><i>Forms:</i></div><ul><li>pl.: cats</li></ul><div>An animal.</div><div>&#160;</div><div>/kat/</div>
            """)
    void should_show_the_parts_in_the_order_of_the_layout(String layout, String html) {
        // Given
        WiktionarySense sense = new WiktionarySense(List.of("An animal."),
                List.of(new WiktionaryExample("The cat sat.")), List.of());
        WiktionaryForm plural = new WiktionaryForm("cats", List.of("plural"), null, null);
        WiktionaryEntry entry = new WiktionaryEntry("cat", "en", "noun", List.of(sense), List.of(plural))
                .withSounds(List.of(new WiktionarySound("/kat/")))
                .withEtymologyText("From Latin cattus.")
                .withSynonyms(List.of(new WiktionaryLinkage("feline")));
        HtmlDefinitionRenderer unit = new HtmlDefinitionRenderer("en", EntryLayout.parse(layout));

        // When
        Optional<RenderedEntry> result = unit.render(entry);

        // Then
        assertThat(result).isPresent();
        assertThat(result.get().html()).isEqualTo(html);
        assertThat(result.get().inflectionForms())
                .as("a lookup finds the entry whether or not it shows its forms")
                .containsExactly("cats");
    }

    @Test
    void should_take_sense_labels_from_raw_glosses_when_edition_is_english() {
        // Given
        WiktionarySense sense = new WiktionarySense(List.of("A free transfer."), List.of(), List.of())
                .withRawGlosses(List.of("(soccer) A free transfer."))
                .withTopics(List.of("sports"));
        WiktionaryEntry entry = new WiktionaryEntry("free", "en", "noun", List.of(sense), List.of());
        HtmlDefinitionRenderer unit = new HtmlDefinitionRenderer("en");

        // When
        Optional<RenderedEntry> result = unit.render(entry);

        // Then
        assertThat(result).isPresent();
        assertThat(result.get().html()).isEqualTo("<div><i>noun</i></div><div>(soccer) A free transfer.</div>");
    }

    @Test
    void should_return_empty_when_no_glosses_have_content() {
        // Given
        WiktionarySense emptyGloss = new WiktionarySense(List.of("", "  "), List.of(), List.of());
        WiktionarySense nullGloss = new WiktionarySense(List.of(), List.of(), List.of());
        WiktionaryEntry entry = new WiktionaryEntry("x", "en", "noun", List.of(emptyGloss, nullGloss), List.of());
        HtmlDefinitionRenderer unit = new HtmlDefinitionRenderer();

        // When
        Optional<RenderedEntry> result = unit.render(entry);

        // Then
        assertThat(result).isEmpty();
    }

    @Test
    void should_escape_xml_and_replace_newlines_when_rendering() {
        // Given
        WiktionarySense sense = new WiktionarySense(List.of("A & B\nC"), List.of(), List.of());
        WiktionaryEntry entry = new WiktionaryEntry("x", "en", "noun", List.of(sense), List.of());
        HtmlDefinitionRenderer unit = new HtmlDefinitionRenderer();

        // When
        Optional<RenderedEntry> result = unit.render(entry);

        // Then
        assertThat(result).isPresent();
        String html = result.get().html();
        assertThat(html)
                .contains("&amp;")
                .contains("; ")
                .doesNotContain("\n");
    }

    @Test
    void should_render_visible_forms_table_when_pos_is_noun() {
        // Given
        WiktionarySense sense = new WiktionarySense(List.of("Compagnon."), List.of(), List.of());
        WiktionaryForm pluralNom = new WiktionaryForm("σύντροφοι", List.of("plural", "nominative"), "οι", null);
        WiktionaryForm singularGen = new WiktionaryForm("συντρόφου", List.of("singular", "genitive"), "του", null);
        WiktionaryEntry entry = new WiktionaryEntry("σύντροφος", "el", "noun",
                List.of(sense), List.of(pluralNom, singularGen));
        HtmlDefinitionRenderer unit = new HtmlDefinitionRenderer();

        // When
        Optional<RenderedEntry> result = unit.render(entry);

        // Then
        assertThat(result).isPresent();
        String html = result.get().html();
        assertThat(html)
                .contains("<div><i>Forms:</i></div>")
                .contains("<li>pl. nom.: οι σύντροφοι</li>")
                .contains("<li>sg. gen.: του συντρόφου</li>");
        assertThat(result.get().inflectionForms())
                .containsExactly("σύντροφοι", "συντρόφου");
    }

    @Test
    void should_skip_visible_forms_table_when_pos_is_verb() {
        // Given
        WiktionarySense sense = new WiktionarySense(List.of("Avoir."), List.of(), List.of());
        WiktionaryForm form = new WiktionaryForm("είχα", List.of("singular", "first-person"), null, null);
        WiktionaryEntry entry = new WiktionaryEntry("έχω", "el", "verb", List.of(sense), List.of(form));
        HtmlDefinitionRenderer unit = new HtmlDefinitionRenderer();

        // When
        Optional<RenderedEntry> result = unit.render(entry);

        // Then
        assertThat(result).isPresent();
        String html = result.get().html();
        assertThat(html).doesNotContain("Forms:");
        // iform list still returned for verb lookup
        assertThat(result.get().inflectionForms()).containsExactly("είχα");
    }

    @Test
    void should_skip_visible_forms_table_when_more_than_threshold_forms() {
        // Given
        List<WiktionaryForm> manyForms = new ArrayList<>();
        for (int i = 0; i < 31; i++) {
            manyForms.add(new WiktionaryForm("form" + i, List.of("plural"), null, null));
        }
        WiktionarySense sense = new WiktionarySense(List.of("Definition."), List.of(), List.of());
        WiktionaryEntry entry = new WiktionaryEntry("x", "el", "noun", List.of(sense), manyForms);
        HtmlDefinitionRenderer unit = new HtmlDefinitionRenderer();

        // When
        Optional<RenderedEntry> result = unit.render(entry);

        // Then
        assertThat(result).isPresent();
        assertThat(result.get().html()).doesNotContain("Forms:");
        assertThat(result.get().inflectionForms()).hasSize(31);
    }

    @Test
    void should_keep_all_forms_in_renderer_regardless_of_source_marker() {
        // Given — the renderer is language-agnostic: it does not look at the kaikki `source`
        // field. Per-language cross-reference markers (e.g. fr `équiv-pour`) are handled
        // downstream by GenerateCommand via a headword-collision post-pass, not here.
        WiktionarySense sense = new WiktionarySense(List.of("Compagnon."), List.of(), List.of());
        WiktionaryForm trueInflection = new WiktionaryForm("σύντροφοι", List.of("plural", "nominative"), "οι", null);
        WiktionaryForm equivPour = new WiktionaryForm("συντρόφισσα", List.of("feminine"),
                null, "form line template 'équiv-pour'");
        WiktionaryEntry entry = new WiktionaryEntry("σύντροφος", "el", "noun",
                List.of(sense), List.of(trueInflection, equivPour));
        HtmlDefinitionRenderer unit = new HtmlDefinitionRenderer();

        // When
        Optional<RenderedEntry> result = unit.render(entry);

        // Then — both forms appear in the visible table AND in the iform list
        assertThat(result).isPresent();
        String html = result.get().html();
        assertThat(html).contains("σύντροφοι").contains("συντρόφισσα");
        assertThat(result.get().inflectionForms()).containsExactly("σύντροφοι", "συντρόφισσα");
    }

    @Test
    void should_skip_visible_table_when_forms_empty() {
        // Given
        WiktionarySense sense = new WiktionarySense(List.of("Definition."), List.of(), List.of());
        WiktionaryEntry entry = new WiktionaryEntry("x", "en", "noun", List.of(sense), List.of());
        HtmlDefinitionRenderer unit = new HtmlDefinitionRenderer();

        // When
        Optional<RenderedEntry> result = unit.render(entry);

        // Then
        assertThat(result).isPresent();
        assertThat(result.get().html()).doesNotContain("Forms:");
        assertThat(result.get().inflectionForms()).isEmpty();
    }

    @Test
    void should_dedupe_inflection_forms_preserving_order() {
        // Given (kaikki may list the same form twice with different tag combinations)
        WiktionarySense sense = new WiktionarySense(List.of("Definition."), List.of(), List.of());
        WiktionaryForm a = new WiktionaryForm("σύντροφοι", List.of("plural", "nominative"), "οι", null);
        WiktionaryForm b = new WiktionaryForm("σύντροφοι", List.of("plural", "vocative"), null, null);
        WiktionaryEntry entry = new WiktionaryEntry("σύντροφος", "el", "noun", List.of(sense), List.of(a, b));
        HtmlDefinitionRenderer unit = new HtmlDefinitionRenderer();

        // When
        Optional<RenderedEntry> result = unit.render(entry);

        // Then — iform list deduplicated
        assertThat(result).isPresent();
        assertThat(result.get().inflectionForms()).containsExactly("σύντροφοι");
        // Visible table keeps both rows so the reader sees both functions
        assertThat(result.get().html())
                .contains("pl. nom.")
                .contains("pl. voc.");
    }

    @Test
    void should_drop_structural_non_words_from_inflection_lookup_index() {
        // Given — wiktextract sometimes emits parenthesised alternatives (τη(ν)), multi-word
        // phrases, and pure-punctuation rows as standalone "forms". The renderer drops these
        // language-agnostic structural non-words from the iform index. Real single-token forms
        // (including common Greek articles like η, οι, των) are kept and indexed.
        WiktionarySense sense = new WiktionarySense(List.of("Compagnonne."), List.of(), List.of());
        List<WiktionaryForm> forms = List.of(
                new WiktionaryForm("η", List.of("singular", "nominative"), null, null),
                new WiktionaryForm("των", List.of("plural", "genitive"), null, null),
                new WiktionaryForm("τη(ν)", List.of("singular", "accusative"), null, null),
                new WiktionaryForm("παρακαλώ !", List.of("phrase"), null, null),
                new WiktionaryForm("-", List.of("placeholder"), null, null),
                new WiktionaryForm("σύντροφες", List.of("plural", "nominative"), null, null));
        WiktionaryEntry entry = new WiktionaryEntry("σύντροφος", "el", "noun", List.of(sense), forms);
        HtmlDefinitionRenderer unit = new HtmlDefinitionRenderer();

        // When
        Optional<RenderedEntry> result = unit.render(entry);

        // Then — articles and the real inflection are kept; structural non-words are dropped
        assertThat(result).isPresent();
        assertThat(result.get().inflectionForms())
                .containsExactly("η", "των", "σύντροφες");
    }

    @Test
    void should_drop_template_rows_from_table_and_lookup_index_when_edition_lists_them_as_forms() {
        // Given
        WiktionarySense sense = new WiktionarySense(List.of("Definition."), List.of(), List.of());
        List<WiktionaryForm> forms = List.of(
                new WiktionaryForm("el-κλίση-'λύση'", List.of("inflection-template"), null, "declension"),
                new WiktionaryForm("no-table-tags", List.of("table-tags"), null, null),
                new WiktionaryForm("I", List.of("class"), null, null),
                new WiktionaryForm("λέξεις", List.of("nominative", "plural"), null, "declension"));
        WiktionaryEntry entry = new WiktionaryEntry("λέξη", "el", "noun", List.of(sense), forms);
        HtmlDefinitionRenderer unit = new HtmlDefinitionRenderer();

        // When
        Optional<RenderedEntry> result = unit.render(entry);

        // Then
        assertThat(result).isPresent();
        assertThat(result.get().inflectionForms()).containsExactly("λέξεις");
        assertThat(result.get().html())
                .contains("<li>nom. pl.: λέξεις</li>")
                .doesNotContain("κλίση", "no-table-tags", "class");
    }

    @Test
    void should_show_a_romanization_in_the_table_but_keep_it_out_of_the_lookup_index() {
        // Given
        WiktionarySense sense = new WiktionarySense(List.of("beauty"), List.of(), List.of());
        List<WiktionaryForm> forms = List.of(
                new WiktionaryForm("omorfiá", List.of("romanization"), null, null),
                new WiktionaryForm("ομορφιές", List.of("plural"), null, null));
        WiktionaryEntry entry = new WiktionaryEntry("ομορφιά", "el", "noun", List.of(sense), forms);
        HtmlDefinitionRenderer unit = new HtmlDefinitionRenderer();

        // When
        Optional<RenderedEntry> result = unit.render(entry);

        // Then
        assertThat(result).isPresent();
        assertThat(result.get().inflectionForms()).containsExactly("ομορφιές");
        assertThat(result.get().html()).contains("<li>romanization: omorfiá</li>");
    }

    @Test
    void should_report_passive_forms_under_their_lemma_when_the_headline_names_one() {
        // Given
        WiktionarySense sense = new WiktionarySense(List.of("to raise, lift"), List.of(), List.of());
        List<WiktionaryForm> forms = List.of(
                new WiktionaryForm("σηκώνομαι", List.of("passive"), null, null),
                new WiktionaryForm("σήκωσε", List.of("active", "past"), null, "conjugation"),
                new WiktionaryForm("σηκώθηκε", List.of("passive", "past"), null, "conjugation"));
        WiktionaryEntry entry = new WiktionaryEntry("σηκώνω", "el", "verb", List.of(sense), forms);
        HtmlDefinitionRenderer unit = new HtmlDefinitionRenderer();

        // When
        Optional<RenderedEntry> result = unit.render(entry);

        // Then
        assertThat(result).isPresent();
        assertThat(result.get().inflectionForms()).containsExactly("σηκώνομαι", "σήκωσε", "σηκώθηκε");
        assertThat(result.get().counterpartForms()).containsExactly(Map.entry("σηκώνομαι", List.of("σηκώθηκε")));
    }

    @Test
    void should_collect_form_of_lemmas_when_all_senses_are_form_of() {
        // Given
        WiktionarySense dative = new WiktionarySense(List.of("Datif pluriel de suus."), List.of(),
                List.of(new WiktionaryFormOf("suus")));
        WiktionarySense ablative = new WiktionarySense(List.of("Ablatif pluriel de suus."), List.of(),
                List.of(new WiktionaryFormOf("suus")));
        WiktionaryEntry entry = new WiktionaryEntry("suis", "la", "adj", List.of(dative, ablative), List.of());
        HtmlDefinitionRenderer unit = new HtmlDefinitionRenderer();

        // When
        Optional<RenderedEntry> result = unit.render(entry);

        // Then
        assertThat(result).isPresent();
        assertThat(result.get().formOfLemmas()).containsExactly("suus");
    }

    @Test
    void should_return_empty_form_of_lemmas_when_entry_has_independent_sense() {
        // Given — one form-of sense and one sense with its own meaning: a mixed entry
        WiktionarySense formOf = new WiktionarySense(List.of("Vocatif masculin singulier de rarus."), List.of(),
                List.of(new WiktionaryFormOf("rarus")));
        WiktionarySense independent = new WiktionarySense(List.of("Rare, peu commun."), List.of(), List.of());
        WiktionaryEntry entry = new WiktionaryEntry("rare", "la", "adj", List.of(formOf, independent), List.of());
        HtmlDefinitionRenderer unit = new HtmlDefinitionRenderer();

        // When
        Optional<RenderedEntry> result = unit.render(entry);

        // Then — mixed entries stay regular headwords
        assertThat(result).isPresent();
        assertThat(result.get().formOfLemmas()).isEmpty();
    }

    @Test
    void should_ignore_blank_lemma_words_and_collect_distinct_lemmas_when_form_of() {
        // Given — two lemmas referenced, one twice, plus a blank reference on a sense that also
        // carries a valid one
        WiktionarySense first = new WiktionarySense(List.of("Génitif singulier de canis."), List.of(),
                List.of(new WiktionaryFormOf("canis"), new WiktionaryFormOf("  ")));
        WiktionarySense second = new WiktionarySense(List.of("Deuxième personne de cano."), List.of(),
                List.of(new WiktionaryFormOf(" cano "), new WiktionaryFormOf("canis")));
        WiktionaryEntry entry = new WiktionaryEntry("canis", "la", "verb", List.of(first, second), List.of());
        HtmlDefinitionRenderer unit = new HtmlDefinitionRenderer();

        // When
        Optional<RenderedEntry> result = unit.render(entry);

        // Then — lemma words are stripped and deduplicated
        assertThat(result).isPresent();
        assertThat(result.get().formOfLemmas()).containsExactly("canis", "cano");
    }

    @Test
    void should_return_empty_form_of_lemmas_when_form_of_sense_has_only_blank_words() {
        // Given — the only renderable sense references no usable lemma
        WiktionarySense sense = new WiktionarySense(List.of("Some form gloss."), List.of(),
                List.of(new WiktionaryFormOf(""), new WiktionaryFormOf(null)));
        WiktionaryEntry entry = new WiktionaryEntry("x", "la", "noun", List.of(sense), List.of());
        HtmlDefinitionRenderer unit = new HtmlDefinitionRenderer();

        // When
        Optional<RenderedEntry> result = unit.render(entry);

        // Then — treated as an independent sense: the entry stays a regular headword
        assertThat(result).isPresent();
        assertThat(result.get().formOfLemmas()).isEmpty();
    }

    @Test
    void should_xml_escape_form_article_and_tag_in_visible_table() {
        // Given
        WiktionarySense sense = new WiktionarySense(List.of("Definition."), List.of(), List.of());
        WiktionaryForm form = new WiktionaryForm("a&b", List.of("custom<tag>"), "<art>", null);
        WiktionaryEntry entry = new WiktionaryEntry("x", "en", "noun", List.of(sense), List.of(form));
        HtmlDefinitionRenderer unit = new HtmlDefinitionRenderer();

        // When
        Optional<RenderedEntry> result = unit.render(entry);

        // Then
        assertThat(result).isPresent();
        String html = result.get().html();
        assertThat(html)
                .contains("a&amp;b")
                .contains("&lt;art&gt;")
                .contains("custom&lt;tag&gt;");
    }
}
