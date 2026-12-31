package com.workbench.attsnd.repository;

import com.workbench.attsnd.model.DayKey;
import com.workbench.attsnd.model.SentDay;
import java.util.Optional;

/** ATSENT, what HR was last told about each day. No row is ever deleted. */
public interface SentDayRepository {
    /** The first row after this key, as the table is at this moment. */
    Optional<SentDay> findNext(DayKey previous);

    /** Finds the row and reserves it until the running unit of work ends. */
    Optional<SentDay> findForUpdate(DayKey key);

    /** @throws RepositoryException if the day already has a row */
    void insert(SentDay day);

    void update(SentDay day);
}
