package edu.self.w2k.helper;

import java.nio.file.Path;
import java.util.List;
import java.util.Optional;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonSubTypes;
import com.fasterxml.jackson.annotation.JsonTypeInfo;
import edu.self.w2k.config.EntryLayout;
import edu.self.w2k.config.Preferences;

@JsonTypeInfo(use = JsonTypeInfo.Id.NAME, property = "type")
@JsonSubTypes({
        @JsonSubTypes.Type(value = Request.Editions.class, name = "editions"),
        @JsonSubTypes.Type(value = Request.WordLanguages.class, name = "wordLanguages"),
        @JsonSubTypes.Type(value = Request.Build.class, name = "build"),
        @JsonSubTypes.Type(value = Request.Cancel.class, name = "cancel"),
        @JsonSubTypes.Type(value = Request.Dumps.class, name = "dumps"),
        @JsonSubTypes.Type(value = Request.DeleteDumps.class, name = "deleteDumps"),
        @JsonSubTypes.Type(value = Request.ReadPreferences.class, name = "preferences"),
        @JsonSubTypes.Type(value = Request.SavePreferences.class, name = "savePreferences"),
        @JsonSubTypes.Type(value = Request.ShowEntryLayout.class, name = "entryLayout")
})
@JsonIgnoreProperties(ignoreUnknown = true)
sealed interface Request {

    record Editions(long id) implements Request {}

    record WordLanguages(long id, String edition) implements Request {}

    record Build(long id, String edition, String wordLanguage) implements Request {}

    record Cancel() implements Request {}

    record Dumps(long id) implements Request {}

    record DeleteDumps(long id, List<String> paths) implements Request {}

    record ReadPreferences(long id) implements Request {}

    record SavePreferences(long id, Changes changes) implements Request {}

    /** Without a layout, the full one. */
    record ShowEntryLayout(long id, EntryLayout layout) implements Request {

        public ShowEntryLayout {
            layout = layout == null ? EntryLayout.FULL : layout;
        }
    }

    /** Names only the settings to change. An empty kindling-cli path or version goes back to the default. */
    record Changes(String dumpsDir,
                   String dictionariesDir,
                   String kindlingCliPath,
                   String kindlingVersion,
                   Boolean deleteIntermediateFiles,
                   EntryLayout entryLayout) {

        Preferences applyTo(Preferences current) {
            Preferences updated = current;
            if (dumpsDir != null) {
                updated = updated.withDumpsDir(Path.of(dumpsDir));
            }
            if (dictionariesDir != null) {
                updated = updated.withDictionariesDir(Path.of(dictionariesDir));
            }
            if (kindlingCliPath != null) {
                updated = updated.withKindlingCliPath(text(kindlingCliPath).map(Path::of));
            }
            if (kindlingVersion != null) {
                updated = updated.withKindlingVersion(text(kindlingVersion));
            }
            if (deleteIntermediateFiles != null) {
                updated = updated.withDeleteIntermediateFiles(deleteIntermediateFiles);
            }
            if (entryLayout != null) {
                updated = updated.withEntryLayout(entryLayout);
            }
            return updated;
        }

        private static Optional<String> text(String value) {
            return Optional.of(value.strip()).filter(text -> !text.isEmpty());
        }
    }
}
