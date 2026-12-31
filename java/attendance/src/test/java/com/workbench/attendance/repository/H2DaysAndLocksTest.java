package com.workbench.attendance.repository;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import com.workbench.attendance.model.AttendanceDay;
import com.workbench.attendance.model.AttendanceDayKey;
import com.workbench.attendance.model.Person;
import com.workbench.attendance.repository.jdbc.JdbcAttendanceDayRepository;
import com.workbench.attendance.repository.jdbc.JdbcPersonRepository;
import com.workbench.attendance.repository.jdbc.JdbcUnitOfWork;
import com.workbench.attendance.repository.jdbc.SqlDialect;
import com.workbench.attendance.service.DayCountService;
import com.workbench.attendance.service.DayCounts;
import com.workbench.attendance.service.DayEntryRequest;
import com.workbench.attendance.service.DayEntryService;
import com.workbench.attendance.support.H2Tables;
import com.workbench.attendance.support.ScriptedScreens;
import java.sql.SQLException;
import java.util.List;
import java.util.Optional;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;

/** Every JDBC method on H2, and what only a real database shows: locks between two users and refused updates. */
public class H2DaysAndLocksTest {
    private static final AttendanceDayKey KEY = new AttendanceDayKey(1001, 20260406);

    private H2Tables db;

    @Before
    public void openTables() {
        db = H2Tables.open();
        db.add(new Person(1001, "Asha Rao", "FIN"));
    }

    @After
    public void closeTables() {
        if (db != null) {
            db.close();
        }
    }

    private static AttendanceDay day(int date, String type, String reason) {
        return new AttendanceDay(1001, date, type, reason);
    }

    private String enter(String type, String reason) {
        return enter(20260406, 20260406, type, reason);
    }

    private String enter(int from, int to, String type, String reason) {
        return new DayEntryService(db.people(), db.days(), db.unitOfWork(), new ScriptedScreens())
                .enter(new DayEntryRequest(1001, from, to, type, reason)).message();
    }

    /** The second user, with a connection of his own. */
    private String otherUserEnters(String type, String reason) {
        return new DayEntryService(new JdbcPersonRepository(db.otherUser(), SqlDialect.H2),
                new JdbcAttendanceDayRepository(db.otherUser(), SqlDialect.H2), new JdbcUnitOfWork(db.otherUser()),
                new ScriptedScreens()).enter(new DayEntryRequest(1001, 20260406, 20260406, type, reason)).message();
    }

    /** The key columns, both limits included, other people left out, and dates in order whatever the insert order. */
    @Test
    public void findByEmployeeReadsOnePersonFromTheFirstToTheLastDate() {
        for (int date : new int[] {20260500, 20260499, 20260400, 20260399}) {
            db.add(day(date, "L", ""));
        }
        db.add(new AttendanceDay(1002, 20260401, "L", ""));
        assertEquals(List.of(day(20260400, "L", ""), day(20260499, "L", "")),
                db.days().findByEmployee(1001, 20260400, 20260499));
        assertEquals(List.of(), db.days().findByEmployee(1003, 0, 99999999));
        assertEquals(List.of(), db.days().findByEmployee(1001, 20260499, 20260400));
    }

    /** CHAR(1) and CHAR(30) come back without their trailing blanks, also when empty. */
    @Test
    public void everyWriteIsReadBackUnchanged() {
        AttendanceDayRepository days = db.days();
        String thirty = "ABCDEFGHIJKLMNOPQRSTUVWXYZ1234";
        days.insert(day(20260406, "L", thirty));
        assertEquals(Optional.of(day(20260406, "L", thirty)), days.findForUpdate(KEY));
        days.update(day(20260406, "", ""));
        assertEquals(List.of(day(20260406, "", "")), db.allDays());
        days.delete(KEY);
        assertEquals(Optional.empty(), days.findForUpdate(KEY));
        assertThrows("no row to change", RepositoryException.class, () -> days.update(day(20260406, "L", "")));
        assertThrows("no row to delete", RepositoryException.class, () -> days.delete(KEY));
    }

    @Test
    public void peopleAreFoundByNumberAndListedInOrder() {
        db.add(new Person(9999999, "", ""));
        db.add(new Person(5, "Five", "HR"));
        assertEquals(Optional.of(new Person(9999999, "", "")), db.people().find(9999999));
        assertEquals(Optional.empty(), db.people().find(6));
        assertEquals(List.of(5, 1001, 9999999), db.people().findAll().stream().map(Person::number).toList());
    }

    /** ATTENT L84 to L91: while the row is held another user cannot change it; after the commit he can. */
    @Test
    public void aRowIsLockedFromTheChainToTheEndOfTheUnitOfWork() {
        db.add(day(20260406, "L", ""));
        db.unitOfWork().execute(() -> {
            db.days().findForUpdate(KEY);
            assertThrows(RepositoryException.class, () -> otherUserEnters("W", ""));
        });
        assertEquals("1 days saved", otherUserEnters("W", ""));
        assertEquals(List.of(day(20260406, "W", "")), db.allDays());
    }

    /** ATTENT-R15: no lock while the screen is open, so the later entry replaces the earlier one silently. */
    @Test
    public void theLaterOfTwoUsersWins() {
        assertEquals("1 days saved", enter("L", "FIRST"));
        assertEquals("1 days saved", otherUserEnters("W", "SECOND"));
        assertEquals(List.of(day(20260406, "W", "SECOND")), db.allDays());
        assertEquals("1 days saved", enter("L", "FIRST"));
        assertEquals(List.of(day(20260406, "L", "FIRST")), db.allDays());
    }

    /** ATTENT-R15: a row that another job keeps locked stops the program; Monday was saved, the held Tuesday stays. */
    @Test
    public void aDayHeldByAnotherUserStopsTheEntry() throws SQLException {
        db.add(day(20260407, "L", "OLD"));
        db.otherUser().setAutoCommit(false);
        db.execute("UPDATE ATDAY SET ADREAS = 'HELD' WHERE ADDATE = 20260407");
        assertThrows(RepositoryException.class, () -> enter(20260406, 20260408, "W", "NEW"));
        db.otherUser().rollback();
        db.otherUser().setAutoCommit(true);
        assertEquals(List.of(day(20260406, "W", "NEW"), day(20260407, "L", "OLD")), db.allDays());
        assertTrue("the connection is usable again", db.underTest().getAutoCommit());
    }

    /** ATTCNT-R02: counting does not wait for a day that is being changed, and does not hold it. */
    @Test
    public void countingDoesNotWaitForALockedDay() throws SQLException {
        db.add(day(20260406, "L", ""));
        db.otherUser().setAutoCommit(false);
        db.execute("UPDATE ATDAY SET ADTYPE = 'W' WHERE ADDATE = 20260406");
        DayCounts counted = new DayCountService(db.days()).count(1001, 202604, 202604);
        assertEquals("one row, whichever version is seen", 1, counted.leave() + counted.workFromHome());
        db.otherUser().commit();
        db.otherUser().setAutoCommit(true);
        assertEquals(new DayCounts(0, 1), new DayCountService(db.days()).count(1001, 202604, 202604));
    }

    /** ATTENT-R14: the database refuses Wednesday 8 April; Monday and Tuesday were committed and stay. */
    @Test
    public void aDayRefusedByTheDatabaseKeepsTheDaysBefore() throws SQLException {
        db.execute("ALTER TABLE ATDAY ADD CONSTRAINT STOP8 CHECK (ADDATE <> 20260408)");
        assertThrows(RepositoryException.class, () -> enter(20260406, 20260410, "L", ""));
        assertEquals(List.of(day(20260406, "L", ""), day(20260407, "L", "")), db.allDays());
        assertEquals("nothing is held", 2, db.execute("DELETE FROM ATDAY"));
    }

    /** The other connection sees a change only after the commit, and never one that was undone. */
    @Test
    public void aUnitOfWorkIsVisibleOnlyWhenItIsDone() {
        UnitOfWork unitOfWork = db.unitOfWork();
        unitOfWork.execute(() -> {
            db.days().insert(day(20260406, "L", ""));
            assertEquals(List.of(), db.allDays());
        });
        assertEquals(1, db.allDays().size());
        assertThrows(ArithmeticException.class, () -> unitOfWork.execute(() -> {
            db.days().delete(KEY);
            throw new ArithmeticException("stop");
        }));
        assertEquals(1, db.allDays().size());
    }
}
