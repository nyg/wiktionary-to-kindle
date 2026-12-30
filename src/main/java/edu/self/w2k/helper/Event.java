package edu.self.w2k.helper;

import java.util.List;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonTypeInfo;
import com.fasterxml.jackson.annotation.JsonTypeName;
import edu.self.w2k.config.LanguageCatalog.Language;
import edu.self.w2k.progress.ProgressListener.Stage;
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
    record Failed(long id, String message) implements Event {}

    @JsonTypeName("cancelled")
    record Cancelled(long id) implements Event {}
}
