package com.workbench.attsnd.repository;

import com.workbench.attsnd.model.AttendanceDay;
import com.workbench.attsnd.model.DayKey;
import java.util.Optional;

/**
 * ATDAY, one row per person and day. This application only reads it, and only rows that are committed: a day that
 * another program saves and then undoes must not reach HR.
 */
public interface AttendanceDayRepository {
    /** The first row after this key, as the table is at this moment. */
    Optional<AttendanceDay> findNext(DayKey previous);

    Optional<AttendanceDay> find(DayKey key);
}
