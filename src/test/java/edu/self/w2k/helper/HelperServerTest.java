package edu.self.w2k.helper;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.PipedReader;
import java.io.PipedWriter;
import java.io.PrintStream;
import java.io.StringReader;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.function.Consumer;

import edu.self.w2k.config.Preferences;
import edu.self.w2k.kaikki.KaikkiCatalog;
import edu.self.w2k.kaikki.KaikkiLanguage;
import edu.self.w2k.pipeline.DictionaryPipeline;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class HelperServerTest {

    @Mock
    private KaikkiCatalog catalog;

    @Mock
    private DictionaryPipeline pipeline;

    @Mock
    private Process kindling;

    @Test
    void should_send_editions_sorted_by_name_when_requested() throws Exception {
        // Given
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        HelperServer unit = new HelperServer(catalog, pipeline, Preferences::defaults,
                                             new EventWriter(new PrintStream(out)));
        when(catalog.editions()).thenReturn(List.of("fr", "en"));

        // When
        unit.serve(new StringReader("""
                {"type":"editions","id":1}
                """));

        // Then
        assertThat(out.toString(StandardCharsets.UTF_8)).isEqualTo("""
                {"type":"languages","id":1,"languages":[\
                {"code":"en","name":"English","senses":0},{"code":"fr","name":"French","senses":0}]}
                """);
    }

    @Test
    void should_send_word_languages_with_their_dictionary_title_when_requested() throws Exception {
        // Given
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        HelperServer unit = new HelperServer(catalog, pipeline, Preferences::defaults,
                                             new EventWriter(new PrintStream(out)));
        when(catalog.languagesFor("en")).thenReturn(List.of(new KaikkiLanguage("Greek", 113_000)));

        // When
        unit.serve(new StringReader("""
                {"type":"wordLanguages","id":2,"edition":"en"}
                """));

        // Then
        assertThat(out.toString(StandardCharsets.UTF_8)).isEqualTo("""
                {"type":"languages","id":2,"languages":[\
                {"code":"el","name":"Greek","senses":113000,"title":"W2K Greek–English Dictionary"}]}
                """);
    }

    @Test
    void should_cancel_the_running_build_when_the_requests_end() throws Exception {
        // Given
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        PipedWriter requests = new PipedWriter();
        PipedReader reader = new PipedReader(requests);
        HelperServer unit = new HelperServer(catalog, pipeline, Preferences::defaults,
                                             new EventWriter(new PrintStream(out)));
        when(pipeline.run(any(), eq("en"), eq("el"), any(), any())).thenAnswer(invocation -> {
            Consumer<Process> onKindlingStart = invocation.getArgument(4);
            onKindlingStart.accept(kindling);
            requests.close();
            try {
                new CountDownLatch(1).await();
            }
            catch (InterruptedException e) {
                throw new IOException("kindling-cli interrupted", e);
            }
            return null;
        });
        requests.write("""
                {"type":"build","id":3,"edition":"en","wordLanguage":"el"}
                """);

        // When
        unit.serve(reader);

        // Then
        verify(kindling).destroy();
        assertThat(out.toString(StandardCharsets.UTF_8)).isEqualTo("""
                {"type":"cancelled","id":3}
                """);
    }

    @Test
    void should_refuse_a_second_build_when_one_is_running() throws Exception {
        // Given
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        PipedWriter requests = new PipedWriter();
        PipedReader reader = new PipedReader(requests);
        HelperServer unit = new HelperServer(catalog, pipeline, Preferences::defaults,
                                             new EventWriter(new PrintStream(out)));
        when(pipeline.run(any(), eq("en"), eq("el"), any(), any())).thenAnswer(_ -> {
            requests.write("""
                    {"type":"build","id":5,"edition":"en","wordLanguage":"fr"}
                    {"type":"cancel"}
                    """);
            requests.close();
            try {
                new CountDownLatch(1).await();
            }
            catch (InterruptedException e) {
                throw new IOException("interrupted", e);
            }
            return null;
        });
        requests.write("""
                {"type":"build","id":4,"edition":"en","wordLanguage":"el"}
                """);

        // When
        unit.serve(reader);

        // Then
        assertThat(out.toString(StandardCharsets.UTF_8)).isEqualTo("""
                {"type":"failed","id":5,"message":"A build is already running"}
                {"type":"cancelled","id":4}
                """);
    }

    @Test
    void should_ignore_a_line_when_it_is_not_a_request() throws Exception {
        // Given
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        HelperServer unit = new HelperServer(catalog, pipeline, Preferences::defaults,
                                             new EventWriter(new PrintStream(out)));
        when(catalog.editions()).thenReturn(List.of("en"));

        // When
        unit.serve(new StringReader("""
                {"type":"nonsense"}
                not json
                {"type":"editions","id":6}
                """));

        // Then
        assertThat(out.toString(StandardCharsets.UTF_8)).startsWith("{\"type\":\"languages\",\"id\":6").hasLineCount(1);
    }
}
