package edu.self.w2k.helper;

import ch.qos.logback.classic.PatternLayout;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.AppenderBase;

class EventLogAppender extends AppenderBase<ILoggingEvent> {

    private static final String PATTERN = "%d{HH:mm:ss} %-5level - %msg%nopex";

    private final EventWriter events;
    private final PatternLayout layout = new PatternLayout();

    EventLogAppender(EventWriter events) {
        this.events = events;
        setName("events");
    }

    @Override
    public void start() {
        layout.setContext(getContext());
        layout.setPattern(PATTERN);
        layout.start();
        super.start();
    }

    @Override
    protected void append(ILoggingEvent event) {
        events.send(new Event.Log(layout.doLayout(event)));
    }
}
