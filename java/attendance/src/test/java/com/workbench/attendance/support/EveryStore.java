package com.workbench.attendance.support;

import com.workbench.attendance.model.AttendanceDay;
import com.workbench.attendance.model.Person;
import org.junit.After;
import org.junit.Before;
import org.junit.runner.RunWith;
import org.junit.runners.Parameterized;
import org.junit.runners.Parameterized.Parameter;
import org.junit.runners.Parameterized.Parameters;

/** Runs every test of a subclass twice, with the same expected values: in memory, and on H2 through JDBC. */
@RunWith(Parameterized.class)
public abstract class EveryStore {
    public enum Store { MEMORY, H2 }

    protected static final int FIRST_MONTH = 202604;
    protected static final int LAST_MONTH = 202612;

    @Parameter
    public Store store;

    protected AttendanceTables db;

    @Parameters(name = "{0}")
    public static Object[] stores() {
        return Store.values();
    }

    @Before
    public void openTables() {
        db = store == Store.MEMORY ? new MemoryTables() : H2Tables.open();
    }

    @After
    public void closeTables() {
        if (db != null) {
            db.close();
        }
    }

    protected static AttendanceDay day(int employee, int date, String type, String reason) {
        return new AttendanceDay(employee, date, type, reason);
    }

    protected void addDay(int employee, int date, String type) {
        db.add(day(employee, date, type, ""));
    }

    protected void addPerson(int number) {
        db.add(person(number));
    }

    protected static Person person(int number) {
        return new Person(number, "PERSON " + number, "IT");
    }
}
