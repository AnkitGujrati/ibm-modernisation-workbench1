package com.workbench.attendance.support;

import com.workbench.attendance.model.AttendanceDay;
import com.workbench.attendance.model.Person;
import com.workbench.attendance.repository.AttendanceDayRepository;
import com.workbench.attendance.repository.PersonRepository;
import com.workbench.attendance.repository.UnitOfWork;
import java.util.List;

/** Both tables of one store: the repositories under test, and a direct way to fill and read the rows. */
public interface AttendanceTables extends AutoCloseable {
    PersonRepository people();

    AttendanceDayRepository days();

    UnitOfWork unitOfWork();

    void add(Person row);

    void add(AttendanceDay row);

    /** By number. */
    List<Person> allPeople();

    /** By person and date. */
    List<AttendanceDay> allDays();

    @Override
    void close();
}
