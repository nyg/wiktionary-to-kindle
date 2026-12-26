package edu.self.w2k.command;

import java.io.IOException;
import java.io.InterruptedIOException;
import java.io.UncheckedIOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;
import java.util.concurrent.atomic.AtomicLong;
import java.util.stream.Stream;

import edu.self.w2k.model.LexiconEntry;
import edu.self.w2k.parse.DictionaryParser;
import edu.self.w2k.progress.ProgressListener;
import edu.self.w2k.progress.ProgressListener.Stage;
import edu.self.w2k.render.DefinitionRenderer;
import edu.self.w2k.render.HtmlDefinitionRenderer;
import edu.self.w2k.write.DictionaryWriter;
import lombok.extern.slf4j.Slf4j;

@Slf4j
public class GenerateCommand implements Command {

    private final DictionaryParser parser;
    private final DefinitionRenderer renderer;
    private final DictionaryWriter writer;
    private final Path dumpFile;
    private final Path outputDir;
    private final String srcLang;
    private final String trgLang;
    private final String title;
    private final ProgressListener progress;

    public GenerateCommand(DictionaryParser parser, DefinitionRenderer renderer, DictionaryWriter writer,
                           Path dumpFile, Path outputDir, String srcLang, String trgLang, String title) {
        this(parser, renderer, writer, dumpFile, outputDir, srcLang, trgLang, title, ProgressListener.NOOP);
    }

    public GenerateCommand(DictionaryParser parser, DefinitionRenderer renderer, DictionaryWriter writer,
                           Path dumpFile, Path outputDir, String srcLang, String trgLang, String title,
                           ProgressListener progress) {
        this.parser = parser;
        this.renderer = renderer;
        this.writer = writer;
        this.dumpFile = dumpFile;
        this.outputDir = outputDir;
        this.srcLang = srcLang;
        this.trgLang = trgLang;
        this.title = title;
        this.progress = progress;
    }

    @Override
    public void run() throws IOException {
        execute();
    }

    /**
     * Same work as {@link #run()}, but returns the generated dictionary. The GUI offers to reveal the
     * result on disk, so it needs the path rather than reconstructing the writer's naming scheme.
     */
    public Path execute() throws IOException {
        log.info("Using dump: {}", dumpFile);
        TreeMap<String, List<LexiconEntry>> grouped = new TreeMap<>();
        AtomicLong count = new AtomicLong();

        try (Stream<LexiconEntry> stream = parser.parse(dumpFile, srcLang)
                .flatMap(e -> renderer.render(e)
                        .map(r -> new LexiconEntry(e.word(), r.html(), r.inflectionForms(), r.formOfLemmas(),
                                r.counterpartForms(), e.pos()))
                        .stream())) {
            stream.forEach(e -> {
                // The only cancellation point in the pipeline's longest stage: a multi-gigabyte dump
                // takes tens of minutes to stream, and the GUI's cancel interrupts this thread.
                if (Thread.currentThread().isInterrupted()) {
                    throw new UncheckedIOException(
                            new InterruptedIOException("Generation cancelled after %d entries".formatted(count.get())));
                }
                String key = normaliseKey(e.word());
                if (!key.isEmpty()) {
                    grouped.computeIfAbsent(key, k -> new ArrayList<>()).add(e);
                    count.incrementAndGet();
                }
            });
        }
        catch (UncheckedIOException e) {
            throw e.getCause();
        }

        log.info("Done. {} entries grouped into {} unique keys for srcLang={}, trgLang={}", count.get(), grouped.size(), srcLang, trgLang);

        progress.onProgress(Stage.FOLD, 0, ProgressListener.TOTAL_UNKNOWN);
        foldFormOfEntries(grouped);
        moveFormsToCounterpartLemmas(grouped);
        filterFormsCollidingWithHeadwords(grouped);

        return writer.write(grouped, srcLang, trgLang, title, outputDir);
    }

    /**
     * Folds "form-of-only" lookup keys (e.g. Latin <i>suis</i>, whose only senses are "Datif pluriel
     * de suus.") into their lemma's inflection index. On Kindle an exact headword match shadows the
     * {@code <idx:iform>} index, so keeping these as standalone headwords makes them dead ends. When
     * every entry under a key is a form-of entry with at least one lemma present in the dictionary,
     * the whole key is dropped and each entry's word registered as an inflection form on its
     * lemma, so a lookup resolves straight to the full lemma entry.
     * <p>
     * A lookup only ever opens one entry, the alphabetically first that carries the form. So a form
     * goes to a single lemma, the first its own entries name, and the other entries that list it
     * give it up: French <i>suis</i> would otherwise open <i>estre</i>, "archaic spelling of être".
     * <p>
     * Folding is all-or-nothing per key: if anything under the key must stay — a homograph with its
     * own meaning, or a form-of entry whose lemma is absent — the key keeps all its entries. A
     * partial fold would gain nothing (the surviving headword still shadows the inflection index)
     * and would silently delete the folded entries' definitions. See docs/form-of-folding.md.
     */
    static void foldFormOfEntries(TreeMap<String, List<LexiconEntry>> grouped) {
        Set<String> realKeys = collectRealKeys(grouped);
        Map<String, FoldedForm> foldedForms = new LinkedHashMap<>();
        long folded = 0;

        Iterator<Map.Entry<String, List<LexiconEntry>>> it = grouped.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<String, List<LexiconEntry>> group = it.next();
            List<LexiconEntry> entries = group.getValue();

            Optional<List<List<String>>> lemmaKeysPerEntry = foldableLemmaKeys(entries, group.getKey(), realKeys);
            if (lemmaKeysPerEntry.isEmpty()) {
                continue;
            }

            for (int i = 0; i < entries.size(); i++) {
                String lemmaKey = lemmaKeysPerEntry.get().get(i).getFirst();
                foldedForms.computeIfAbsent(entries.get(i).word().strip(), k -> new FoldedForm(lemmaKey, new HashSet<>()))
                           .partsOfSpeech().add(entries.get(i).pos());
            }
            folded += entries.size();
            it.remove();
        }

        dropFormsOfOtherLemmas(grouped, foldedForms);

        Map<String, Set<String>> extraIforms = new HashMap<>();
        foldedForms.forEach((form, page) ->
                extraIforms.computeIfAbsent(page.lemmaKey(), k -> new LinkedHashSet<>()).add(form));
        mergeExtraIforms(grouped, extraIforms);

        log.info("Folded {} form-of entries into their lemma's inflection index", folded);
    }

    /**
     * What the entries of a folded word say about it.
     *
     * @param lemmaKey      the lemma they name first
     * @param partsOfSpeech the parts of speech they cover
     */
    private record FoldedForm(String lemmaKey, Set<String> partsOfSpeech) {

        /**
         * Only for a part of speech the word's own entries cover: <i>pigeons</i> has a verb entry
         * alone, for <i>piger</i>, which is no reason to take the word away from the noun <i>pigeon</i>.
         */
        private boolean isTakenFrom(String key, LexiconEntry entry) {
            return !lemmaKey.equals(key) && partsOfSpeech.contains(entry.pos());
        }
    }

    private static void dropFormsOfOtherLemmas(TreeMap<String, List<LexiconEntry>> grouped, Map<String, FoldedForm> foldedForms) {
        grouped.forEach((key, entries) -> entries.replaceAll(entry -> {
            List<String> kept = entry.inflectionForms().stream()
                    .filter(form -> !foldedForms.containsKey(form) || !foldedForms.get(form).isTakenFrom(key, entry))
                    .toList();
            return kept.size() == entry.inflectionForms().size() ? entry : entry.withInflectionForms(kept);
        }));
    }

    /**
     * Moves the forms an entry lists on behalf of another lemma (see {@code PassiveForms}) to that
     * lemma, when it is a headword with a meaning of its own. Otherwise they stay where they are,
     * since the entry that lists them is then the only place a lookup can land.
     */
    static void moveFormsToCounterpartLemmas(TreeMap<String, List<LexiconEntry>> grouped) {
        Set<String> realKeys = collectRealKeys(grouped);
        Map<String, Set<String>> extraIforms = new HashMap<>();
        long moved = 0;

        for (Map.Entry<String, List<LexiconEntry>> group : grouped.entrySet()) {
            List<LexiconEntry> entries = group.getValue();
            for (int i = 0; i < entries.size(); i++) {
                LexiconEntry entry = entries.get(i);
                Set<String> leaving = new HashSet<>();
                for (Map.Entry<String, List<String>> counterpart : entry.counterpartForms().entrySet()) {
                    String lemmaKey = normaliseKey(counterpart.getKey());
                    if (!lemmaKey.equals(group.getKey()) && realKeys.contains(lemmaKey)) {
                        extraIforms.computeIfAbsent(lemmaKey, k -> new LinkedHashSet<>()).addAll(counterpart.getValue());
                        leaving.addAll(counterpart.getValue());
                    }
                }
                if (!leaving.isEmpty()) {
                    entries.set(i, entry.withInflectionForms(
                            entry.inflectionForms().stream().filter(form -> !leaving.contains(form)).toList()));
                    moved += leaving.size();
                }
            }
        }

        mergeExtraIforms(grouped, extraIforms);

        log.info("Moved {} forms to their own lemma", moved);
    }

    /**
     * Keys backed by at least one entry with an independent meaning; only these can absorb forms
     * (folding into a form-of-only group would just move the dead end around).
     */
    private static Set<String> collectRealKeys(TreeMap<String, List<LexiconEntry>> grouped) {
        Set<String> realKeys = new HashSet<>();
        for (Map.Entry<String, List<LexiconEntry>> group : grouped.entrySet()) {
            if (group.getValue().stream().anyMatch(e -> e.formOfLemmas().isEmpty())) {
                realKeys.add(group.getKey());
            }
        }
        return realKeys;
    }

    /**
     * Returns each entry's resolvable lemma keys when every entry under the key can fold, or an
     * empty Optional when anything must stay (independent meaning, unusable word, no lemma present).
     */
    private static Optional<List<List<String>>> foldableLemmaKeys(List<LexiconEntry> entries, String ownKey, Set<String> realKeys) {
        List<List<String>> lemmaKeysPerEntry = new ArrayList<>(entries.size());
        for (LexiconEntry e : entries) {
            if (e.formOfLemmas().isEmpty() || !HtmlDefinitionRenderer.isUsableLookupKey(e.word().strip())) {
                return Optional.empty();
            }
            List<String> lemmaKeys = e.formOfLemmas().stream()
                    .map(GenerateCommand::normaliseKey)
                    .filter(key -> !key.equals(ownKey) && realKeys.contains(key))
                    .toList();
            if (lemmaKeys.isEmpty()) {
                return Optional.empty();
            }
            lemmaKeysPerEntry.add(lemmaKeys);
        }
        return Optional.of(lemmaKeysPerEntry);
    }

    private static void mergeExtraIforms(TreeMap<String, List<LexiconEntry>> grouped, Map<String, Set<String>> extraIforms) {
        for (Map.Entry<String, Set<String>> extra : extraIforms.entrySet()) {
            // target groups always survive: they contain a non-form-of entry, which is never removed
            List<LexiconEntry> entries = grouped.get(extra.getKey());
            LexiconEntry first = entries.getFirst();
            Set<String> merged = new LinkedHashSet<>(first.inflectionForms());
            merged.addAll(extra.getValue());
            if (merged.size() != first.inflectionForms().size()) {
                entries.set(0, first.withInflectionForms(List.copyOf(merged)));
            }
        }
    }

    /**
     * Language-agnostic post-pass: drop any inflection form whose normalised text already exists
     * as a headword key in the grouped map. This removes gender-equivalent / cross-reference forms
     * (e.g. fr <i>ingénieure</i> listed under <i>ingénieur</i> while also having its own entry)
     * from the Kindle iform lookup index without depending on per-Wiktionary template markers like
     * {@code équiv-pour}. The visible "Forms:" table in each entry's HTML body is untouched, so
     * readers still see the full paradigm under the lemma.
     */
    static void filterFormsCollidingWithHeadwords(TreeMap<String, List<LexiconEntry>> grouped) {
        for (List<LexiconEntry> entries : grouped.values()) {
            for (int i = 0; i < entries.size(); i++) {
                LexiconEntry e = entries.get(i);
                List<String> forms = e.inflectionForms();
                if (forms.isEmpty()) {
                    continue;
                }
                List<String> kept = new ArrayList<>(forms.size());
                for (String form : forms) {
                    if (!grouped.containsKey(normaliseKey(form))) {
                        kept.add(form);
                    }
                }
                if (kept.size() != forms.size()) {
                    entries.set(i, e.withInflectionForms(List.copyOf(kept)));
                }
            }
        }
    }

    /**
     * Normalises a word into a Kindle lookup key: lowercase, strip, replace {@code "} with {@code '},
     * and escape {@code <}/{@code >} for the Kindle index.
     */
    static String normaliseKey(String word) {
        return word
                .replace('"', '\'')
                .replace("<", "\\<")
                .replace(">", "\\>")
                .toLowerCase(Locale.ROOT)
                .strip();
    }
}
