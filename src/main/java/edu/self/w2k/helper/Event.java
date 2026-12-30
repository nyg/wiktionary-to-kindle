package edu.self.w2k.helper;

import java.nio.file.FileSystemException;
import java.nio.file.Path;
import java.util.List;
import java.util.Objects;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonTypeInfo;
import com.fasterxml.jackson.annotation.JsonTypeName;
import edu.self.w2k.config.EntryLayout;
import edu.self.w2k.config.EntryLayoutRow;
import edu.self.w2k.config.EntryPart;
import edu.self.w2k.config.LanguageCatalog.Language;
import edu.self.w2k.config.Preferences;
import edu.self.w2k.dump.DumpCatalog;
import edu.self.w2k.dump.DumpFile;
import edu.self.w2k.kindling.KindlingRelease;
import edu.self.w2k.progress.ProgressListener.Stage;
import edu.self.w2k.render.EntryBlock;
import edu.self.w2k.render.SampleEntry;
import edu.self.w2k.write.DictionaryTitles;

@JsonTypeInfo(use = JsonTypeInfo.Id.NAME, property = "type")
sealed interface Event {

    @JsonInclude(JsonInclude.Include.NON_NULL)
    record LanguageItem(String code, String name, long senses, String title) {

        static LanguageItem edition(Language language) {
            return new LanguageItem(language.code(), language.displayName(), language.senses(), null);
        }

        static LanguageItem wordLanguage(Language language, String edition) {
            return new LanguageItem(language.code(), language.displayName(), language.senses(),
                                    DictionaryTitles.autoTitle(language.code(), edition));
        }
    }

    @JsonTypeName("languages")
    record Languages(long id, List<LanguageItem> languages) implements Event {}

    @JsonTypeName("progress")
    record Progress(long id, Stage stage, long done, long total) implements Event {}

    @JsonTypeName("log")
    record Log(String line) implements Event {}

    @JsonTypeName("finished")
    record Finished(long id, String path) implements Event {}

    @JsonTypeName("failed")
    record Failed(long id, String message) implements Event {

        static Failed of(long id, Throwable cause) {
            return new Failed(id, describe(cause));
        }

        /** The message of a file system error is often the bare path, which does not say what went wrong. */
        private static String describe(Throwable cause) {
            if (cause instanceof FileSystemException error && error.getReason() == null) {
                return "%s: %s".formatted(error.getClass().getSimpleName(), error.getFile());
            }
            return Objects.requireNonNullElseGet(cause.getLocalizedMessage(), cause::toString);
        }
    }

    @JsonTypeName("cancelled")
    record Cancelled(long id) implements Event {}

    record DumpItem(String path, String edition, String generated, long size) {

        static DumpItem of(DumpFile dump) {
            return new DumpItem(dump.path().toString(), Language.of(dump.lang()).toString(),
                                dump.generated().toString(), dump.sizeBytes());
        }
    }

    @JsonTypeName("dumps")
    record Dumps(long id, DumpCatalog.FolderState folder, List<DumpItem> dumps) implements Event {

        static Dumps of(long id, DumpCatalog catalog) {
            List<DumpItem> dumps = catalog.list().stream().map(DumpItem::of).toList();
            return new Dumps(id, catalog.folderState(), dumps);
        }
    }

    @JsonTypeName("preferences")
    @JsonInclude(JsonInclude.Include.NON_NULL)
    record CurrentPreferences(long id,
                              String dumpsDir,
                              String dictionariesDir,
                              String kindlingCliPath,
                              String kindlingVersion,
                              String defaultKindlingVersion,
                              boolean deleteIntermediateFiles,
                              EntryLayout entryLayout,
                              String entryLayoutSummary) implements Event {

        static CurrentPreferences of(long id, Preferences preferences) {
            return new CurrentPreferences(id,
                                          preferences.dumpsDir().toString(),
                                          preferences.dictionariesDir().toString(),
                                          preferences.kindlingCliPath().map(Path::toString).orElse(null),
                                          preferences.kindlingVersion().orElse(null),
                                          KindlingRelease.load().version(),
                                          preferences.deleteIntermediateFiles(),
                                          preferences.entryLayout(),
                                          preferences.entryLayout().summary());
        }
    }

    record LayoutRow(EntryPart part, String label, boolean shown, boolean optional) {

        static LayoutRow of(EntryLayoutRow row) {
            return new LayoutRow(row.part(), row.part().label(), row.shown(), row.isOptional());
        }
    }

    @JsonTypeName("entryLayout")
    record ShownEntryLayout(long id, List<LayoutRow> rows, boolean examples, List<EntryBlock> preview)
            implements Event {

        static ShownEntryLayout of(long id, EntryLayout layout) {
            List<LayoutRow> rows = EntryLayoutRow.of(layout).stream().map(LayoutRow::of).toList();
            return new ShownEntryLayout(id, rows, layout.examples(), SampleEntry.preview(layout));
        }
    }
}
