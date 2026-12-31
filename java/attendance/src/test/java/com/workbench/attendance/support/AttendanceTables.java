package com.workbench.attendance.support;

import com.workbench.attendance.model.AttendanceDay;
import com.workbench.attendance.model.Person;
import com.workbench.attendance.repository.AttendanceDayRepository;
import com.workbench.attendance.repository.PersonRepository;
import com.workbench.attendance.repository.UnitOfWork;
import java.util.List;

/** The two tables of a test: the repositories under test, and a way to fill and read the tables beside them. */
public interface AttendanceTables extends AutoCloseable {
    PersonRepository people();

    AttendanceDayRepository days();

    UnitOfWork unitOfWork();

    /** Adds rows directly, like ATTDATA.sql or another user, not through the code under test. */
    void add(Person person);

    void add(AttendanceDay day);

    /** Every row of ATDAY by person and date. */
    List<AttendanceDay> allDays();

    @Override
    void close();
}
