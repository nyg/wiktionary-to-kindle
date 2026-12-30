package edu.self.w2k.helper;

import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.Mockito.verify;

import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.LoggerContext;
import ch.qos.logback.classic.spi.LoggingEvent;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class EventLogAppenderTest {

    @Mock
    private EventWriter events;

    @Test
    void should_send_the_formatted_line_without_the_stack_trace_when_an_event_is_logged() {
        // Given
        LoggerContext context = new LoggerContext();
        EventLogAppender unit = new EventLogAppender(events);
        unit.setContext(context);
        unit.start();
        LoggingEvent event = new LoggingEvent("fqcn", context.getLogger("test"), Level.WARN, "Disk is {}",
                                              new IllegalStateException("boom"), new Object[] {"full"});

        // When
        unit.doAppend(event);

        // Then
        verify(events).send(argThat(sent -> sent instanceof Event.Log(String line)
                && line.matches("\\d{2}:\\d{2}:\\d{2} WARN  - Disk is full")));
    }
}
