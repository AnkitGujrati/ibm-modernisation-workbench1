package com.workbench.attendance.support;

import com.workbench.attendance.model.AttendanceDay;
import com.workbench.attendance.model.Person;
import com.workbench.attendance.repository.AttendanceDayRepository;
import com.workbench.attendance.repository.PersonRepository;
import com.workbench.attendance.repository.UnitOfWork;
import com.workbench.attendance.repository.memory.InMemoryAttendanceDayRepository;
import com.workbench.attendance.repository.memory.InMemoryPersonRepository;
import com.workbench.attendance.repository.memory.InMemoryUnitOfWork;
import java.util.List;

public class MemoryTables implements AttendanceTables {
    private final InMemoryUnitOfWork unitOfWork = new InMemoryUnitOfWork();
    private final InMemoryPersonRepository people = new InMemoryPersonRepository(unitOfWork);
    private final InMemoryAttendanceDayRepository days = new InMemoryAttendanceDayRepository(unitOfWork);

    @Override public PersonRepository people() { return people; }

    @Override public AttendanceDayRepository days() { return days; }

    @Override public UnitOfWork unitOfWork() { return unitOfWork; }

    @Override public void add(Person person) { people.add(person); }

    @Override public void add(AttendanceDay day) { days.insert(day); }

    @Override public List<AttendanceDay> allDays() { return days.all(); }

    @Override public void close() { }
}
