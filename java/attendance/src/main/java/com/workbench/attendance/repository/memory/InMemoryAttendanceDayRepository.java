package com.workbench.attendance.repository.memory;

import com.workbench.attendance.model.AttendanceDay;
import com.workbench.attendance.model.AttendanceDayKey;
import com.workbench.attendance.repository.AttendanceDayRepository;
import java.util.List;
import java.util.Optional;

/** Memory has one user, so there is nothing to reserve. */
public class InMemoryAttendanceDayRepository implements AttendanceDayRepository {
    private final KeyedTable<AttendanceDayKey, AttendanceDay> table;

    public InMemoryAttendanceDayRepository(InMemoryUnitOfWork unitOfWork) {
        table = new KeyedTable<>("ATDAY", AttendanceDay::key, unitOfWork);
    }

    @Override
    public List<AttendanceDay> findByEmployee(int employeeNumber, int firstDate, int lastDate) {
        return table.between(new AttendanceDayKey(employeeNumber, firstDate),
                new AttendanceDayKey(employeeNumber, lastDate));
    }

    @Override
    public Optional<AttendanceDay> findForUpdate(AttendanceDayKey key) {
        return table.find(key);
    }

    @Override
    public void insert(AttendanceDay day) {
        table.add(day);
    }

    @Override
    public void update(AttendanceDay day) {
        table.update(day);
    }

    @Override
    public void delete(AttendanceDayKey key) {
        table.delete(key);
    }

    /** Every row, by person and date. */
    public List<AttendanceDay> all() {
        return table.all();
    }
}
