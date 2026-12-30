package edu.self.w2k.helper;

import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;

import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.LoggerContext;
import edu.self.w2k.config.Preferences;
import edu.self.w2k.kaikki.KaikkiCatalog;
import edu.self.w2k.pipeline.DictionaryPipeline;
import org.slf4j.LoggerFactory;

public final class HelperMain {

    private HelperMain() {}

    static void main() throws IOException {
        EventWriter events = new EventWriter(System.out);
        // Standard output carries the protocol, so the console appender must not write there.
        System.setOut(System.err);
        installLogAppender(events);

        new HelperServer(new KaikkiCatalog(), new DictionaryPipeline(), Preferences::load, events)
                .serve(new InputStreamReader(System.in, StandardCharsets.UTF_8));
    }

    private static void installLogAppender(EventWriter events) {
        LoggerContext context = (LoggerContext) LoggerFactory.getILoggerFactory();
        EventLogAppender appender = new EventLogAppender(events);
        appender.setContext(context);
        appender.start();
        context.getLogger(Logger.ROOT_LOGGER_NAME).addAppender(appender);
    }
}
