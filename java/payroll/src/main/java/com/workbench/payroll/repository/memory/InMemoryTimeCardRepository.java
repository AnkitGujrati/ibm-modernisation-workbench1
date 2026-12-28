package com.workbench.payroll.repository.memory;

import com.workbench.payroll.model.TimeCard;
import com.workbench.payroll.model.TimeCardKey;
import com.workbench.payroll.repository.TimeCardRepository;
import java.util.List;
import java.util.Optional;

/** Memory has one user, so the reads reserve nothing. */
public class InMemoryTimeCardRepository implements TimeCardRepository {
    private final KeyedTable<TimeCardKey, TimeCard> table;

    public InMemoryTimeCardRepository(InMemoryUnitOfWork unitOfWork) {
        table = new KeyedTable<>("TIMECARD", TimeCard::key, unitOfWork);
    }

    public void add(TimeCard card) {
        table.add(card);
    }

    @Override
    public Optional<TimeCard> firstForUpdate() {
        return table.first();
    }

    @Override
    public Optional<TimeCard> nextForUpdate(TimeCardKey previous) {
        return table.after(previous);
    }

    @Override
    public void update(TimeCard card) {
        table.update(card);
    }

    /** Returns the cards in the order in which they were added, not in key order. */
    public List<TimeCard> all() {
        return table.all();
    }
}
