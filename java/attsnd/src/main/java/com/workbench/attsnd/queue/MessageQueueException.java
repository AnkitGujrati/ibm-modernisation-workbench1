package com.workbench.attsnd.queue;

/** A message could not be put on the queue, or it is not certain that it is there. */
public class MessageQueueException extends RuntimeException {
    private static final long serialVersionUID = 1L;

    public MessageQueueException(String message, Throwable cause) {
        super(message, cause);
    }
}
