package edu.self.w2k.helper;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.io.IOException;
import java.nio.file.InvalidPathException;
import java.nio.file.Path;
import java.util.function.Consumer;

import edu.self.w2k.config.Preferences;
import edu.self.w2k.pipeline.DictionaryPipeline;
import edu.self.w2k.progress.ProgressListener;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class BuildJobTest {

    @Mock
    private DictionaryPipeline pipeline;

    @Mock
    private EventWriter events;

    @Mock
    private Process kindling;

    @Test
    void should_forward_progress_and_return_the_path_when_the_build_succeeds() throws Exception {
        // Given
        Path mobi = Path.of("/data/w2k-dictionary-el-en.mobi");
        BuildJob unit = new BuildJob(new Request.Build(1, "en", "el"), pipeline, events);
        when(pipeline.run(any(), eq("en"), eq("el"), any(), any())).thenAnswer(invocation -> {
            ProgressListener progress = invocation.getArgument(3);
            progress.onProgress(ProgressListener.Stage.PARSE, 5, 10);
            return mobi;
        });

        // When
        Event result = unit.run(Preferences::defaults);

        // Then
        verify(events).send(new Event.Progress(1, ProgressListener.Stage.PARSE, 5, 10));
        assertThat(result).isEqualTo(new Event.Finished(1, mobi.toString()));
    }

    @Test
    void should_return_the_reason_when_the_build_fails() throws Exception {
        // Given
        BuildJob unit = new BuildJob(new Request.Build(2, "en", "el"), pipeline, events);
        when(pipeline.run(any(), any(), any(), any(), any())).thenThrow(new IOException("HTTP 404"));

        // When
        Event result = unit.run(Preferences::defaults);

        // Then
        assertThat(result).isEqualTo(new Event.Failed(2, "HTTP 404"));
    }

    @Test
    void should_return_the_reason_when_the_preferences_cannot_be_loaded() {
        // Given
        BuildJob unit = new BuildJob(new Request.Build(5, "en", "el"), pipeline, events);

        // When
        Event result = unit.run(() -> {
            throw new InvalidPathException("dumps", "Nul character not allowed");
        });

        // Then
        verifyNoInteractions(pipeline);
        assertThat(result).isEqualTo(new Event.Failed(5, "Nul character not allowed: dumps"));
    }

    @Test
    void should_return_the_error_when_the_heap_runs_out() throws Exception {
        // Given
        BuildJob unit = new BuildJob(new Request.Build(6, "en", "el"), pipeline, events);
        when(pipeline.run(any(), any(), any(), any(), any())).thenThrow(new OutOfMemoryError());

        // When
        Event result = unit.run(Preferences::defaults);

        // Then
        assertThat(result).isEqualTo(new Event.Failed(6, "java.lang.OutOfMemoryError"));
    }

    @Test
    void should_not_start_the_pipeline_when_cancelled_before_running() {
        // Given
        BuildJob unit = new BuildJob(new Request.Build(3, "en", "el"), pipeline, events);
        unit.cancel();

        // When
        Event result = unit.run(Preferences::defaults);

        // Then
        verifyNoInteractions(pipeline);
        assertThat(result).isEqualTo(new Event.Cancelled(3));
    }

    @Test
    void should_destroy_kindling_when_cancelled_just_before_it_starts() throws Exception {
        // Given
        BuildJob unit = new BuildJob(new Request.Build(4, "en", "el"), pipeline, events);
        when(pipeline.run(any(), any(), any(), any(), any())).thenAnswer(invocation -> {
            unit.cancel();
            Consumer<Process> onKindlingStart = invocation.getArgument(4);
            onKindlingStart.accept(kindling);
            throw new IOException("kindling-cli exited with code 143");
        });

        // When
        Event result = unit.run(Preferences::defaults);

        // Then
        verify(kindling).destroy();
        assertThat(result).isEqualTo(new Event.Cancelled(4));
    }
}
