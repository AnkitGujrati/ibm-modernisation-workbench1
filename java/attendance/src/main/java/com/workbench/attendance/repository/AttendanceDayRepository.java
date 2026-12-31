package com.workbench.attendance.repository;

import com.workbench.attendance.model.AttendanceDay;
import com.workbench.attendance.model.AttendanceDayKey;
import java.util.List;
import java.util.Optional;

/** ATDAY, one row per person and day. */
public interface AttendanceDayRepository {
    /**
     * The rows of one person in date order, read without locks.
     *
     * @param firstDate lowest yyyymmdd number, included; it need not be an existing date
     * @param lastDate highest yyyymmdd number, included; it need not be an existing date
     */
    List<AttendanceDay> findByEmployee(int employeeNumber, int firstDate, int lastDate);

    /** Finds the row and reserves it until the running unit of work ends. */
    Optional<AttendanceDay> findForUpdate(AttendanceDayKey key);

    /** @throws RepositoryException if the person already has a row for this day */
    void insert(AttendanceDay day);

    void update(AttendanceDay day);

    void delete(AttendanceDayKey key);
}
