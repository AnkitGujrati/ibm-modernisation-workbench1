package com.workbench.attendance.cli;

import com.workbench.attendance.model.AttendanceDay;
import com.workbench.attendance.model.AttendanceDayKey;
import com.workbench.attendance.repository.AttendanceDayRepository;
import com.workbench.attendance.repository.RowInUseException;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/** Acts as if another job holds some rows of ATDAY: they can be counted, but not read for update or changed. */
class LockedDayRepository implements AttendanceDayRepository {
    private final AttendanceDayRepository days;
    private final Set<AttendanceDayKey> locked;

    LockedDayRepository(AttendanceDayRepository days, Set<AttendanceDayKey> locked) {
        this.days = days;
        this.locked = Set.copyOf(locked);
    }

    @Override
    public List<AttendanceDay> findBetween(int employeeNumber, int firstDate, int lastDate) {
        return days.findBetween(employeeNumber, firstDate, lastDate);
    }

    @Override
    public Optional<AttendanceDay> findForUpdate(AttendanceDayKey key) {
        checkFree(key);
        return days.findForUpdate(key);
    }

    @Override
    public void add(AttendanceDay day) {
        checkFree(day.key());
        days.add(day);
    }

    @Override
    public void update(AttendanceDay day) {
        checkFree(day.key());
        days.update(day);
    }

    @Override
    public void delete(AttendanceDayKey key) {
        checkFree(key);
        days.delete(key);
    }

    private void checkFree(AttendanceDayKey key) {
        if (locked.contains(key)) {
            throw new RowInUseException("ATDAY row " + key + " is held by another job");
        }
    }
}
