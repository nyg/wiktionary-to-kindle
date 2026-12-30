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
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.CountDownLatch;
import java.util.function.Consumer;

import com.fasterxml.jackson.databind.ObjectMapper;
import edu.self.w2k.config.AppTheme;
import edu.self.w2k.config.EntryLayout;
import edu.self.w2k.config.Preferences;
import edu.self.w2k.kaikki.KaikkiCatalog;
import edu.self.w2k.kaikki.KaikkiLanguage;
import edu.self.w2k.kindling.KindlingRelease;
import edu.self.w2k.pipeline.DictionaryPipeline;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.io.TempDir;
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

    @TempDir
    private Path dir;

    @Test
    void should_send_editions_sorted_by_name_when_requested() throws Exception {
        // Given
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        HelperServer unit = new HelperServer(catalog, pipeline, dir.resolve("preferences.properties"),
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
        HelperServer unit = new HelperServer(catalog, pipeline, dir.resolve("preferences.properties"),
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
        HelperServer unit = new HelperServer(catalog, pipeline, dir.resolve("preferences.properties"),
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
        HelperServer unit = new HelperServer(catalog, pipeline, dir.resolve("preferences.properties"),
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
        HelperServer unit = new HelperServer(catalog, pipeline, dir.resolve("preferences.properties"),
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

    @Test
    void should_send_the_dumps_newest_first_when_requested() throws Exception {
        // Given
        Path preferences = Preferences.defaults().withDumpsDir(dir).store(dir.resolve("preferences.properties"));
        Path french = Files.writeString(dir.resolve("raw-wiktextract-data-fr-2026-12-01.jsonl.gz"), "abc");
        Path greek = Files.writeString(dir.resolve("raw-wiktextract-data-el-2026-12-08.jsonl.gz"), "a");
        ObjectMapper json = new ObjectMapper();
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        HelperServer unit = new HelperServer(catalog, pipeline, preferences, new EventWriter(new PrintStream(out)));

        // When
        unit.serve(new StringReader("""
                {"type":"dumps","id":7}
                """));

        // Then
        assertThat(out.toString(StandardCharsets.UTF_8)).isEqualTo("""
                {"type":"dumps","id":7,"folder":"READABLE","dumps":[\
                {"path":%s,"edition":"Greek (el)","generated":"2026-12-08","size":1},\
                {"path":%s,"edition":"French (fr)","generated":"2026-12-01","size":3}]}
                """.formatted(json.writeValueAsString(greek.toString()), json.writeValueAsString(french.toString())));
    }

    @Test
    void should_say_that_the_dumps_folder_is_missing_when_nothing_was_downloaded_yet() throws Exception {
        // Given
        Path preferences = Preferences.defaults()
                                      .withDumpsDir(dir.resolve("dumps"))
                                      .store(dir.resolve("preferences.properties"));
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        HelperServer unit = new HelperServer(catalog, pipeline, preferences, new EventWriter(new PrintStream(out)));

        // When
        unit.serve(new StringReader("""
                {"type":"dumps","id":8}
                """));

        // Then
        assertThat(out.toString(StandardCharsets.UTF_8)).isEqualTo("""
                {"type":"dumps","id":8,"folder":"MISSING","dumps":[]}
                """);
    }

    @Test
    void should_delete_only_the_listed_dumps_when_asked_to_delete_files() throws Exception {
        // Given
        Path dumps = Files.createDirectory(dir.resolve("dumps"));
        Path preferences = Preferences.defaults().withDumpsDir(dumps).store(dir.resolve("preferences.properties"));
        Path french = Files.writeString(dumps.resolve("raw-wiktextract-data-fr-2026-12-01.jsonl.gz"), "abc");
        Path greek = Files.writeString(dumps.resolve("raw-wiktextract-data-el-2026-12-08.jsonl.gz"), "a");
        ObjectMapper json = new ObjectMapper();
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        HelperServer unit = new HelperServer(catalog, pipeline, preferences, new EventWriter(new PrintStream(out)));

        // When
        unit.serve(new StringReader("""
                {"type":"deleteDumps","id":9,"paths":%s}
                """.formatted(json.writeValueAsString(List.of(french.toString(), preferences.toString())))));

        // Then
        assertThat(french).doesNotExist();
        assertThat(preferences).exists();
        assertThat(out.toString(StandardCharsets.UTF_8)).isEqualTo("""
                {"type":"dumps","id":9,"folder":"READABLE","dumps":[\
                {"path":%s,"edition":"Greek (el)","generated":"2026-12-08","size":1}]}
                """.formatted(json.writeValueAsString(greek.toString())));
    }

    @Test
    void should_send_the_preferences_when_requested() throws Exception {
        // Given
        Path preferences = Preferences.defaults()
                                      .withDumpsDir(dir.resolve("dumps"))
                                      .withDictionariesDir(dir.resolve("dictionaries"))
                                      .withEntryLayout(EntryLayout.parse("definitions+examples,-,etymology"))
                                      .store(dir.resolve("preferences.properties"));
        ObjectMapper json = new ObjectMapper();
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        HelperServer unit = new HelperServer(catalog, pipeline, preferences, new EventWriter(new PrintStream(out)));

        // When
        unit.serve(new StringReader("""
                {"type":"preferences","id":10}
                """));

        // Then
        assertThat(out.toString(StandardCharsets.UTF_8)).isEqualTo("""
                {"type":"preferences","id":10,"dumpsDir":%s,"dictionariesDir":%s,\
                "defaultKindlingVersion":"%s","deleteIntermediateFiles":false,\
                "entryLayout":{"parts":["definitions","-","etymology"],"examples":true},\
                "entryLayoutSummary":"Definitions with examples, etymology"}
                """.formatted(json.writeValueAsString(dir.resolve("dumps").toString()),
                              json.writeValueAsString(dir.resolve("dictionaries").toString()),
                              KindlingRelease.load().version()));
    }

    @Test
    void should_keep_the_theme_and_every_setting_not_named_when_saving_preferences() throws Exception {
        // Given
        Path preferences = Preferences.defaults()
                                      .withDumpsDir(dir.resolve("dumps"))
                                      .withDictionariesDir(dir.resolve("dictionaries"))
                                      .withTheme(AppTheme.PRIMER)
                                      .withEntryLayout(EntryLayout.parse("definitions"))
                                      .store(dir.resolve("preferences.properties"));
        Path kindlingCli = dir.resolve("kindling-cli");
        Path elsewhere = dir.resolve("elsewhere");
        ObjectMapper json = new ObjectMapper();
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        HelperServer unit = new HelperServer(catalog, pipeline, preferences, new EventWriter(new PrintStream(out)));

        // When
        unit.serve(new StringReader("""
                {"type":"savePreferences","id":11,"changes":{"kindlingCliPath":%s,"kindlingVersion":" v0.28.0 "}}
                {"type":"savePreferences","id":12,"changes":{"dictionariesDir":%s,"deleteIntermediateFiles":true}}
                """.formatted(json.writeValueAsString(kindlingCli.toString()),
                              json.writeValueAsString(elsewhere.toString()))));

        // Then
        assertThat(Preferences.load(preferences)).isEqualTo(Preferences.defaults()
                .withDumpsDir(dir.resolve("dumps"))
                .withDictionariesDir(elsewhere)
                .withKindlingCliPath(Optional.of(kindlingCli))
                .withKindlingVersion(Optional.of("v0.28.0"))
                .withTheme(AppTheme.PRIMER)
                .withDeleteIntermediateFiles(true)
                .withEntryLayout(EntryLayout.parse("definitions")));
        assertThat(out.toString(StandardCharsets.UTF_8)).hasLineCount(2).endsWith("""
                {"type":"preferences","id":12,"dumpsDir":%s,"dictionariesDir":%s,\
                "kindlingCliPath":%s,"kindlingVersion":"v0.28.0",\
                "defaultKindlingVersion":"%s","deleteIntermediateFiles":true,\
                "entryLayout":{"parts":["definitions"],"examples":false},"entryLayoutSummary":"Definitions"}
                """.formatted(json.writeValueAsString(dir.resolve("dumps").toString()),
                              json.writeValueAsString(elsewhere.toString()),
                              json.writeValueAsString(kindlingCli.toString()),
                              KindlingRelease.load().version()));
    }

    @Test
    void should_go_back_to_the_default_kindling_cli_when_its_path_and_version_are_saved_empty() throws Exception {
        // Given
        Path preferences = Preferences.defaults()
                                      .withKindlingCliPath(Optional.of(Path.of("/w2k/kindling-cli")))
                                      .withKindlingVersion(Optional.of("v0.28.0"))
                                      .store(dir.resolve("preferences.properties"));
        HelperServer unit = new HelperServer(catalog, pipeline, preferences,
                                             new EventWriter(new PrintStream(new ByteArrayOutputStream())));

        // When
        unit.serve(new StringReader("""
                {"type":"savePreferences","id":13,"changes":{"kindlingCliPath":"","kindlingVersion":""}}
                """));

        // Then
        assertThat(Preferences.load(preferences)).isEqualTo(Preferences.defaults());
    }

    @Test
    void should_say_why_when_the_preferences_cannot_be_saved() throws Exception {
        // Given
        Path notAFolder = Files.createFile(dir.resolve("file"));
        ObjectMapper json = new ObjectMapper();
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        HelperServer unit = new HelperServer(catalog, pipeline, notAFolder.resolve("preferences.properties"),
                                             new EventWriter(new PrintStream(out)));

        // When
        unit.serve(new StringReader("""
                {"type":"savePreferences","id":14,"changes":{"deleteIntermediateFiles":true}}
                """));

        // Then
        assertThat(out.toString(StandardCharsets.UTF_8)).isEqualTo("""
                {"type":"failed","id":14,"message":%s}
                """.formatted(json.writeValueAsString("FileAlreadyExistsException: " + notAFolder)));
    }

    @Test
    void should_send_the_rows_and_a_preview_when_an_entry_layout_is_shown() throws Exception {
        // Given
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        HelperServer unit = new HelperServer(catalog, pipeline, dir.resolve("preferences.properties"),
                                             new EventWriter(new PrintStream(out)));

        // When
        unit.serve(new StringReader("""
                {"type":"entryLayout","id":15,"layout":{"parts":["part-of-speech","-","definitions"],"examples":false}}
                """));

        // Then
        assertThat(out.toString(StandardCharsets.UTF_8)).isEqualTo("""
                {"type":"entryLayout","id":15,"rows":[\
                {"part":"part-of-speech","label":"Part of speech","shown":true,"optional":true},\
                {"part":"-","label":"Blank line","shown":true,"optional":false},\
                {"part":"definitions","label":"Definitions","shown":true,"optional":false},\
                {"part":"pronunciation","label":"Pronunciation","shown":false,"optional":true},\
                {"part":"etymology","label":"Etymology","shown":false,"optional":true},\
                {"part":"synonyms","label":"Synonyms and antonyms","shown":false,"optional":true},\
                {"part":"forms","label":"Table of forms","shown":false,"optional":true}],\
                "examples":false,"preview":[\
                {"runs":[{"text":"lantern","italic":false,"bold":true}]},\
                {"runs":[{"text":"noun","italic":true,"bold":false}]},\
                {"runs":[{"text":"\u00a0","italic":false,"bold":false}]},\
                {"marker":"1.","blocks":[{"runs":[\
                {"text":"A portable light in a protective case.","italic":false,"bold":false}]}]},\
                {"marker":"2.","blocks":[{"runs":[\
                {"text":"(architecture) A structure on a roof that lets in light.","italic":false,"bold":false}]}]}]}
                """);
    }

    @Test
    void should_show_the_full_layout_when_none_is_named() throws Exception {
        // Given
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        HelperServer unit = new HelperServer(catalog, pipeline, dir.resolve("preferences.properties"),
                                             new EventWriter(new PrintStream(out)));

        // When
        unit.serve(new StringReader("""
                {"type":"entryLayout","id":16}
                """));

        // Then
        assertThat(out.toString(StandardCharsets.UTF_8)).contains("\"part\":\"forms\"", "\"examples\":true")
                .doesNotContain("\"shown\":false");
    }
}
