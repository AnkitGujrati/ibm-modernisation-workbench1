package com.workbench.attsnd.queue;

/** The queue from which the HR system takes its messages. What happens after it is not known here (ATTSND-R20). */
public interface MessageQueue {
    /**
     * Puts one message on the queue, behind all others.
     *
     * <p>This is not part of a database transaction and cannot be undone.
     *
     * @throws MessageQueueException if the message may not be on the queue
     */
    void send(String text);
}
