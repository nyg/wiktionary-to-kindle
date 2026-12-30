package edu.self.w2k.helper;

import java.io.PrintStream;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.ObjectWriter;

class EventWriter {

    private static final ObjectWriter JSON = new ObjectMapper().writerFor(Event.class);

    private final PrintStream out;

    EventWriter(PrintStream out) {
        this.out = out;
    }

    void send(Event event) {
        byte[] json;
        try {
            json = JSON.writeValueAsBytes(event);
        }
        catch (JsonProcessingException e) {
            throw new IllegalStateException("Could not serialise " + event, e);
        }
        synchronized (this) {
            out.writeBytes(json);
            out.write('\n');
            out.flush();
        }
    }
}
