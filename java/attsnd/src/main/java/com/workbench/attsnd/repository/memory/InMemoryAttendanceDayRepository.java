package com.workbench.attsnd.repository.memory;

import com.workbench.attsnd.model.AttendanceDay;
import com.workbench.attsnd.model.DayKey;
import com.workbench.attsnd.repository.AttendanceDayRepository;
import java.util.Optional;

public class InMemoryAttendanceDayRepository implements AttendanceDayRepository {
    private final KeyedTable<DayKey, AttendanceDay> table;

    public InMemoryAttendanceDayRepository(InMemoryUnitOfWork unitOfWork) {
        table = new KeyedTable<>("ATDAY", AttendanceDay::key, unitOfWork);
    }

    @Override
    public Optional<AttendanceDay> findNext(DayKey previous) {
        return table.findNext(previous);
    }

    @Override
    public Optional<AttendanceDay> find(DayKey key) {
        return table.find(key);
    }

    public void add(AttendanceDay day) {
        table.add(day);
    }

    public void update(AttendanceDay day) {
        table.update(day);
    }

    public void delete(DayKey key) {
        table.delete(key);
    }
}
