package com.workbench.attsnd.repository;

import com.workbench.attsnd.model.OutboxMessage;
import com.workbench.attsnd.model.SentDay;
import java.time.LocalDateTime;
import java.util.List;

/** ATOUT, the messages to HR (ATTSND-R21). */
public interface OutboxRepository {
    /**
     * Notes a message that still has to be sent, after all others. The next number in the order is the highest one plus
     * 1, which is safe because only one run is active at a time.
     *
     * @param day the row of ATSENT that belongs to the message
     */
    OutboxMessage add(SentDay day, String text);

    /** The messages that are not marked as sent, in the order in which they were noted. */
    List<OutboxMessage> findUnsent();

    /** @throws RepositoryException if there is no such message, or if it is already marked */
    void markSent(OutboxMessage message, LocalDateTime moment);
}
