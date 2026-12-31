package com.workbench.attsnd.queue;

import java.util.ArrayList;
import java.util.List;

/** For tests. */
public class InMemoryMessageQueue implements MessageQueue {
    private final List<String> messages = new ArrayList<>();

    @Override
    public void send(String text) {
        messages.add(text);
    }

    public List<String> messages() {
        return List.copyOf(messages);
    }
}
