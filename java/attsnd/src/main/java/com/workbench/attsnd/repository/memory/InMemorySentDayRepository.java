package com.workbench.attsnd.repository.memory;

import com.workbench.attsnd.model.DayKey;
import com.workbench.attsnd.model.SentDay;
import com.workbench.attsnd.repository.SentDayRepository;
import java.util.List;
import java.util.Optional;

/** Memory has one user, so there is nothing to reserve. */
public class InMemorySentDayRepository implements SentDayRepository {
    private final KeyedTable<DayKey, SentDay> table;

    public InMemorySentDayRepository(InMemoryUnitOfWork unitOfWork) {
        table = new KeyedTable<>("ATSENT", SentDay::key, unitOfWork);
    }

    @Override
    public Optional<SentDay> findNext(DayKey previous) {
        return table.findNext(previous);
    }

    @Override
    public Optional<SentDay> findForUpdate(DayKey key) {
        return table.find(key);
    }

    @Override
    public void insert(SentDay day) {
        table.add(day);
    }

    @Override
    public void update(SentDay day) {
        table.update(day);
    }

    /** Every row, by person and date. */
    public List<SentDay> all() {
        return table.all();
    }
}
