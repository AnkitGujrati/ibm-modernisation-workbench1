package com.workbench.attendance.repository;

import com.workbench.attendance.model.AttendanceDay;
import com.workbench.attendance.model.AttendanceDayKey;
import java.util.List;
import java.util.Optional;

/** ATDAY, the leave and work-from-home days. */
public interface AttendanceDayRepository {
    /**
     * Returns the days of one person in date order, without reserving them.
     *
     * @param firstDate the lowest yyyymmdd number, included; it need not be an existing date
     * @param lastDate the highest yyyymmdd number, included; it need not be an existing date
     */
    List<AttendanceDay> findBetween(int employeeNumber, int firstDate, int lastDate);

    /**
     * Finds the day and reserves the row until the running unit of work ends.
     *
     * @throws RowInUseException if someone else keeps the row locked
     */
    Optional<AttendanceDay> findForUpdate(AttendanceDayKey key);

    /** @throws RowInUseException if the person already has a row for that date */
    void add(AttendanceDay day);

    void update(AttendanceDay day);

    void delete(AttendanceDayKey key);
}
