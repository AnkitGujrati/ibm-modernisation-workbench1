package com.workbench.attsnd.repository.memory;

import com.workbench.attsnd.model.OutboxMessage;
import com.workbench.attsnd.model.SentDay;
import com.workbench.attsnd.repository.OutboxRepository;
import com.workbench.attsnd.repository.RepositoryException;
import java.time.LocalDateTime;
import java.util.List;

public class InMemoryOutboxRepository implements OutboxRepository {
    private final KeyedTable<Long, OutboxMessage> table;

    public InMemoryOutboxRepository(InMemoryUnitOfWork unitOfWork) {
        table = new KeyedTable<>("ATOUT", OutboxMessage::sequence, unitOfWork);
    }

    /** Puts back a row that was saved before, with its own number and mark. */
    public void restore(OutboxMessage message) {
        table.add(message);
    }

    @Override
    public OutboxMessage add(SentDay day, String text) {
        long last = table.findLast().map(OutboxMessage::sequence).orElse(0L);
        OutboxMessage message = OutboxMessage.unsent(last + 1, day, text);
        table.add(message);
        return message;
    }

    @Override
    public List<OutboxMessage> findUnsent() {
        return table.all().stream().filter(message -> !message.isSent()).toList();
    }

    @Override
    public void markSent(OutboxMessage message, LocalDateTime moment) {
        if (table.find(message.sequence()).filter(OutboxMessage::isSent).isPresent()) {
            throw new RepositoryException("ATOUT: message " + message.sequence() + " is already marked as sent");
        }
        table.update(message.sentAt(moment));
    }

    /** Every row, in the order in which the messages were noted. */
    public List<OutboxMessage> all() {
        return table.all();
    }
}
