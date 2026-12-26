package edu.self.w2k.render;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.function.Consumer;

import org.apache.commons.text.StringEscapeUtils;

import edu.self.w2k.config.EntryLayout;
import edu.self.w2k.config.EntryPart;
import edu.self.w2k.model.WiktionaryEntry;
import edu.self.w2k.model.WiktionaryForm;
import edu.self.w2k.model.WiktionaryFormOf;
import edu.self.w2k.model.WiktionarySense;
import lombok.extern.slf4j.Slf4j;

@Slf4j
public class HtmlDefinitionRenderer implements DefinitionRenderer {

    private static final int VISIBLE_FORMS_THRESHOLD = 30;

    private static final String LIST_ITEM_END = "</li>";

    // A transliteration is worth reading in the forms table, but no book prints the word in it.
    private static final String ROMANIZATION = "romanization";

    // Rows the English and Greek editions list among the forms to name the table's template, not a form.
    private static final Set<String> TEMPLATE_ROW_TAGS = Set.of("inflection-template", "table-tags", "class");

    private final String edition;
    private final LabelSource labelSource;
    private final EntryLayout layout;

    public HtmlDefinitionRenderer() {
        this("");
    }

    public HtmlDefinitionRenderer(String edition) {
        this(edition, EntryLayout.FULL);
    }

    public HtmlDefinitionRenderer(String edition, EntryLayout layout) {
        this.layout = layout;
        this.edition = edition == null ? "" : edition;
        this.labelSource = LabelSource.forEdition(this.edition);
    }

    @Override
    public Optional<RenderedEntry> render(WiktionaryEntry entry) {
        SenseOutline senses = SenseOutline.of(entry.senses(), labelSource);
        if (senses.isEmpty()) {
            return Optional.empty();
        }

        List<WiktionaryForm> filtered = filterForms(entry.forms());
        List<String> inflectionForms = collectInflectionForms(filtered);

        return Optional.of(new RenderedEntry(htmlOf(entry, senses, filtered), inflectionForms,
                collectFormOfLemmas(entry.senses()), PassiveForms.byLemma(filtered)));
    }

    private String htmlOf(WiktionaryEntry entry, SenseOutline senses, List<WiktionaryForm> filtered) {
        EntryBody body = new EntryBody();
        for (EntryPart part : layout.parts()) {
            switch (part) {
                case PART_OF_SPEECH -> body.addInline(Headline.grammar(edition, entry));
                case PRONUNCIATION -> body.addInline(Headline.pronunciation(entry));
                case DEFINITIONS -> body.addBlock(block(sb -> senses.appendTo(sb, layout.examples())));
                case ETYMOLOGY -> body.addBlock(block(sb -> Etymology.appendTo(sb, entry)));
                case SYNONYMS -> body.addBlock(block(sb -> RelatedWords.appendTo(sb, entry)));
                case FORMS -> body.addBlock(block(sb -> appendFormsTable(sb, entry.pos(), filtered)));
                case BLANK_LINE -> body.addBlankLine();
            }
        }
        return body.toHtml();
    }

    private static String block(Consumer<StringBuilder> content) {
        StringBuilder sb = new StringBuilder();
        content.accept(sb);
        return sb.toString();
    }

    /**
     * Returns the distinct lemma words this entry is an inflection of, but only when the entry is
     * "form-of-only", i.e. every sense with a renderable gloss carries a {@code form_of} reference.
     * Mixed entries (at least one sense with an independent meaning) return an empty list so they
     * are kept as regular headwords.
     */
    private static List<String> collectFormOfLemmas(List<WiktionarySense> senses) {
        Set<String> lemmas = new LinkedHashSet<>();
        boolean hasRenderableSense = false;

        for (WiktionarySense sense : senses) {
            if (sense == null || !hasRenderableGloss(sense)) {
                continue;
            }
            hasRenderableSense = true;

            List<String> senseLemmas = lemmaWords(sense.formOf());
            if (senseLemmas.isEmpty()) {
                // a sense with its own meaning — not a form-of-only entry
                return List.of();
            }
            lemmas.addAll(senseLemmas);
        }

        return hasRenderableSense ? List.copyOf(lemmas) : List.of();
    }

    private static List<String> lemmaWords(List<WiktionaryFormOf> formOf) {
        if (formOf == null || formOf.isEmpty()) {
            return List.of();
        }
        List<String> words = new ArrayList<>(formOf.size());
        for (WiktionaryFormOf ref : formOf) {
            String word = ref == null ? null : ref.word();
            if (word != null && !word.isBlank()) {
                words.add(word.strip());
            }
        }
        return words;
    }

    private static boolean hasRenderableGloss(WiktionarySense sense) {
        for (String gloss : sense.glosses()) {
            if (gloss != null && !gloss.isBlank()) {
                return true;
            }
        }
        return false;
    }

    private static List<WiktionaryForm> filterForms(List<WiktionaryForm> forms) {
        if (forms == null || forms.isEmpty()) {
            return List.of();
        }
        List<WiktionaryForm> kept = new ArrayList<>(forms.size());
        for (WiktionaryForm form : forms) {
            if (form == null) {
                continue;
            }
            String text = form.form();
            if (text == null || text.isBlank() || isTemplateRow(form)) {
                continue;
            }
            kept.add(form);
        }
        return kept;
    }

    private static boolean isTemplateRow(WiktionaryForm form) {
        return form.tags() != null && form.tags().stream().anyMatch(TEMPLATE_ROW_TAGS::contains);
    }

    private static boolean isRomanization(WiktionaryForm form) {
        return form.tags() != null && form.tags().contains(ROMANIZATION);
    }

    private static List<String> collectInflectionForms(List<WiktionaryForm> filtered) {
        if (filtered.isEmpty()) {
            return List.of();
        }
        Set<String> seen = LinkedHashSet.newLinkedHashSet(filtered.size());
        for (WiktionaryForm form : filtered) {
            String text = form.form().strip();
            if (isUsableLookupKey(text) && !isRomanization(form)) {
                seen.add(text);
            }
        }
        return List.copyOf(seen);
    }

    public static boolean isUsableLookupKey(String text) {
        if (text.isEmpty()) {
            return false;
        }
        boolean hasLetter = false;
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (Character.isWhitespace(c) || c == '(' || c == ')') {
                return false;
            }
            if (Character.isLetter(c)) {
                hasLetter = true;
            }
        }
        return hasLetter;
    }

    private static boolean shouldRenderVisibleTable(String pos, List<WiktionaryForm> filtered) {
        if (filtered.isEmpty()) {
            return false;
        }
        if (pos != null && "verb".equalsIgnoreCase(pos)) {
            return false;
        }
        return filtered.size() <= VISIBLE_FORMS_THRESHOLD;
    }

    private static void appendFormsTable(StringBuilder sb, String pos, List<WiktionaryForm> filtered) {
        if (!shouldRenderVisibleTable(pos, filtered)) {
            return;
        }
        sb.append("<div><i>Forms:</i></div><ul>");
        for (WiktionaryForm form : filtered) {
            sb.append("<li>");
            String tagAbbrev = InflectionTagAbbreviator.abbreviate(form.tags());
            if (!tagAbbrev.isEmpty()) {
                sb.append(StringEscapeUtils.escapeXml10(tagAbbrev));
                sb.append(": ");
            }
            String article = form.article();
            if (article != null && !article.isBlank()) {
                sb.append(StringEscapeUtils.escapeXml10(article.strip()));
                sb.append(' ');
            }
            sb.append(StringEscapeUtils.escapeXml10(form.form().strip()));
            sb.append(LIST_ITEM_END);
        }
        sb.append("</ul>");
    }
}
