package edu.self.w2k.helper;

import java.io.IOException;
import java.nio.file.Path;
import java.util.Objects;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Supplier;

import edu.self.w2k.config.Preferences;
import edu.self.w2k.pipeline.DictionaryPipeline;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@RequiredArgsConstructor
class BuildJob {

    private final Request.Build request;
    private final DictionaryPipeline pipeline;
    private final EventWriter events;

    private final AtomicReference<Thread> worker = new AtomicReference<>();
    private final AtomicReference<Process> kindling = new AtomicReference<>();
    private volatile boolean cancelled;

    Event run(Supplier<Preferences> preferences) {
        worker.set(Thread.currentThread());
        if (cancelled) {
            return new Event.Cancelled(request.id());
        }
        try {
            Path mobi = pipeline.run(preferences.get(), request.edition(), request.wordLanguage(),
                                     (stage, done, total) ->
                                             events.send(new Event.Progress(request.id(), stage, done, total)),
                                     this::onKindlingStart);
            return new Event.Finished(request.id(), mobi.toString());
        }
        // Errors too: the dictionary is grouped in memory, and the front-end waits until it is told the outcome.
        catch (IOException | RuntimeException | Error e) {
            if (cancelled) {
                return new Event.Cancelled(request.id());
            }
            log.error("Pipeline failed: {}", e.toString(), e);
            return new Event.Failed(request.id(), Objects.requireNonNullElseGet(e.getLocalizedMessage(), e::toString));
        }
    }

    void cancel() {
        cancelled = true;
        Thread thread = worker.get();
        if (thread != null) {
            thread.interrupt();
        }
        Process process = kindling.get();
        if (process != null) {
            process.destroy();
        }
    }

    private void onKindlingStart(Process process) {
        kindling.set(process);
        if (cancelled) {
            process.destroy();
        }
    }
}
