package com.workbench.attsnd.queue;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;

/** Adds each message as one line in UTF-8 to a file. For the command line, to compare the messages with the RPG. */
public class FileMessageQueue implements MessageQueue {
    private final Path file;

    public FileMessageQueue(Path file) {
        this.file = file;
    }

    @Override
    public void send(String text) {
        try {
            Files.writeString(file, text + '\n', StandardCharsets.UTF_8, StandardOpenOption.CREATE,
                    StandardOpenOption.APPEND);
        } catch (IOException e) {
            throw new MessageQueueException("The message could not be added to " + file, e);
        }
    }
}
