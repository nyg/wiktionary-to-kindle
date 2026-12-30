package edu.self.w2k.helper;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.Reader;
import java.nio.file.Path;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicReference;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.ObjectReader;
import edu.self.w2k.config.EntryLayout;
import edu.self.w2k.config.LanguageCatalog;
import edu.self.w2k.config.LanguageCatalog.Language;
import edu.self.w2k.config.Preferences;
import edu.self.w2k.dump.DumpCatalog;
import edu.self.w2k.dump.DumpFile;
import edu.self.w2k.kaikki.KaikkiCatalog;
import edu.self.w2k.kaikki.LanguageCodeResolver;
import edu.self.w2k.pipeline.DictionaryPipeline;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * Serves a native front-end over a pair of streams: one JSON {@link Request} per line in, one JSON
 * {@link Event} per line out. The end of the request stream means the front-end is gone, so it cancels
 * a running build instead of leaving it orphaned.
 */
@Slf4j
@RequiredArgsConstructor
class HelperServer {

    private static final ObjectReader JSON = new ObjectMapper().readerFor(Request.class);

    private final KaikkiCatalog catalog;
    private final DictionaryPipeline pipeline;
    private final Path preferencesFile;
    private final EventWriter events;

    private final AtomicReference<BuildJob> running = new AtomicReference<>();

    void serve(Reader requests) throws IOException {
        try (ExecutorService executor = Executors.newVirtualThreadPerTaskExecutor();
             BufferedReader lines = new BufferedReader(requests)) {
            try {
                String line;
                while ((line = lines.readLine()) != null) {
                    handle(line, executor);
                }
            }
            finally {
                cancelBuild();
                executor.shutdownNow();
            }
        }
    }

    private void handle(String line, ExecutorService executor) {
        Request request;
        try {
            request = JSON.readValue(line);
        }
        catch (JsonProcessingException e) {
            log.warn("Ignoring a malformed request: {}", e.getOriginalMessage());
            return;
        }
        switch (request) {
            case Request.Editions(long id) ->
                    executor.execute(() -> answer(id, () -> new Event.Languages(id, editions())));
            case Request.WordLanguages(long id, String edition) ->
                    executor.execute(() -> answer(id, () -> new Event.Languages(id, wordLanguages(edition))));
            case Request.Build build -> startBuild(build, executor);
            case Request.Cancel() -> cancelBuild();
            // The rest only reads and writes local files, and on this thread it does so in the order requested.
            case Request.Dumps(long id) -> answer(id, () -> Event.Dumps.of(id, dumpCatalog()));
            case Request.DeleteDumps(long id, List<String> paths) -> answer(id, () -> deleteDumps(id, paths));
            case Request.ReadPreferences(long id) -> answer(id, () -> Event.CurrentPreferences.of(id, preferences()));
            case Request.SavePreferences(long id, Request.Changes changes) ->
                    answer(id, () -> savePreferences(id, changes));
            case Request.ShowEntryLayout(long id, EntryLayout layout) ->
                    answer(id, () -> Event.ShownEntryLayout.of(id, layout));
        }
    }

    private void answer(long id, Callable<Event> work) {
        Event event;
        try {
            event = work.call();
        }
        catch (Exception e) {
            log.error("Request failed: {}", e.toString(), e);
            event = Event.Failed.of(id, e);
        }
        events.send(event);
    }

    private Preferences preferences() {
        return Preferences.load(preferencesFile);
    }

    private Event savePreferences(long id, Request.Changes changes) throws IOException {
        Preferences updated = changes.applyTo(preferences());
        updated.store(preferencesFile);
        return Event.CurrentPreferences.of(id, updated);
    }

    private DumpCatalog dumpCatalog() {
        return new DumpCatalog(preferences().dumpsDir());
    }

    /** Deletes only what the dumps folder lists as a dump, whatever the request names. */
    private Event deleteDumps(long id, List<String> paths) throws IOException {
        DumpCatalog catalog = dumpCatalog();
        for (DumpFile dump : catalog.list()) {
            if (paths.contains(dump.path().toString())) {
                catalog.delete(dump);
            }
        }
        return Event.Dumps.of(id, catalog);
    }

    private List<Event.LanguageItem> editions() {
        List<Language> served = catalog.editions().stream().map(Language::of).sorted().toList();
        List<Language> editions = served.isEmpty() ? LanguageCatalog.editions() : served;
        return editions.stream().map(Event.LanguageItem::edition).toList();
    }

    private List<Event.LanguageItem> wordLanguages(String edition) {
        List<Language> scoped = LanguageCodeResolver.toLanguages(edition, catalog.languagesFor(edition));
        List<Language> languages = scoped.isEmpty() ? LanguageCatalog.wordLanguages() : scoped;
        return languages.stream().map(language -> Event.LanguageItem.wordLanguage(language, edition)).toList();
    }

    private void startBuild(Request.Build request, ExecutorService executor) {
        BuildJob job = new BuildJob(request, pipeline, events);
        if (!running.compareAndSet(null, job)) {
            events.send(new Event.Failed(request.id(), "A build is already running"));
            return;
        }
        executor.execute(() -> {
            Event outcome = job.run(this::preferences);
            running.set(null);
            events.send(outcome);
        });
    }

    private void cancelBuild() {
        BuildJob job = running.get();
        if (job != null) {
            job.cancel();
        }
    }
}
