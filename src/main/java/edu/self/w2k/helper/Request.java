package edu.self.w2k.helper;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonSubTypes;
import com.fasterxml.jackson.annotation.JsonTypeInfo;

@JsonTypeInfo(use = JsonTypeInfo.Id.NAME, property = "type")
@JsonSubTypes({
        @JsonSubTypes.Type(value = Request.Editions.class, name = "editions"),
        @JsonSubTypes.Type(value = Request.WordLanguages.class, name = "wordLanguages"),
        @JsonSubTypes.Type(value = Request.Build.class, name = "build"),
        @JsonSubTypes.Type(value = Request.Cancel.class, name = "cancel")
})
@JsonIgnoreProperties(ignoreUnknown = true)
sealed interface Request {

    record Editions(long id) implements Request {}

    record WordLanguages(long id, String edition) implements Request {}

    record Build(long id, String edition, String wordLanguage) implements Request {}

    record Cancel() implements Request {}
}
