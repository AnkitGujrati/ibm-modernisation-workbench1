package com.workbench.attendance.support;

import com.workbench.attendance.model.AttendanceDay;
import com.workbench.attendance.model.AttendancePeriod;
import com.workbench.attendance.model.DayCount;
import com.workbench.attendance.model.Person;
import com.workbench.attendance.repository.AttendanceDayRepository;
import com.workbench.attendance.service.DayCounterService;
import com.workbench.attendance.service.DayEntryRequest;
import com.workbench.attendance.service.DayEntryService;
import com.workbench.attendance.service.DayInquiryService;
import com.workbench.attendance.service.MonthLine;
import com.workbench.attendance.service.PersonLine;
import org.junit.After;
import org.junit.Before;
import org.junit.runner.RunWith;
import org.junit.runners.Parameterized;
import org.junit.runners.Parameterized.Parameter;
import org.junit.runners.Parameterized.Parameters;

/**
 * Runs every test of a subclass twice, with the same expected values: on the in-memory tables and on H2 through JDBC.
 * That is what shows that the two versions give the same results.
 */
@RunWith(Parameterized.class)
public abstract class EveryStore {
    public enum Store { MEMORY, H2 }

    protected static final Person ANNA = new Person(1, "Anna", "HR");
    protected static final Person BEN = new Person(2, "Ben", "IT");
    /** The setting of the tests that cross a year end. */
    protected static final AttendancePeriod OVER_YEAR_END = AttendancePeriod.ofMonths(202611, 202702);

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

    protected void add(int employee, String type, int... dates) {
        for (int date : dates) {
            db.add(day(employee, date, type, ""));
        }
    }

    protected static DayEntryRequest entry(int employee, int from, int to, String type, String reason) {
        return new DayEntryRequest(employee, from, to, type, reason);
    }

    protected static PersonLine line(Person person, int leave, int workFromHome) {
        return new PersonLine(person, new DayCount(leave, workFromHome));
    }

    protected static MonthLine month(int month, int leave, int workFromHome) {
        return new MonthLine(month, new DayCount(leave, workFromHome));
    }

    protected DayEntryService entries(AttendancePeriod period) {
        return entries(period, db.days());
    }

    protected DayEntryService entries(AttendancePeriod period, AttendanceDayRepository days) {
        return new DayEntryService(db.people(), days, db.unitOfWork(), period);
    }

    protected DayInquiryService inquiry(AttendancePeriod period) {
        return new DayInquiryService(db.people(), new DayCounterService(db.days()), period);
    }
}
