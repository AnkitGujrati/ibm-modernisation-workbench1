package com.workbench.attendance.repository;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import com.workbench.attendance.model.AttendanceDay;
import com.workbench.attendance.model.AttendanceDayKey;
import com.workbench.attendance.model.AttendancePeriod;
import com.workbench.attendance.model.DayCount;
import com.workbench.attendance.model.Person;
import com.workbench.attendance.repository.jdbc.JdbcAttendanceDayRepository;
import com.workbench.attendance.repository.jdbc.JdbcPersonRepository;
import com.workbench.attendance.repository.jdbc.JdbcUnitOfWork;
import com.workbench.attendance.repository.jdbc.SqlDialect;
import com.workbench.attendance.service.DayCounterService;
import com.workbench.attendance.service.DayEntryRequest;
import com.workbench.attendance.service.DayEntryResult;
import com.workbench.attendance.service.DayEntryService;
import com.workbench.attendance.support.H2Tables;
import java.sql.SQLException;
import java.util.List;
import java.util.Optional;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;

/**
 * ATTENT-R15 (changed) on a real database: rows that another job holds or adds, and changes that the database itself
 * refuses. The entries are for 1 to 7 April 2026: Wed 1, Thu 2, Fri 3, Mon 6 and Tue 7 are working days.
 */
public class H2LockingAndFailureTest {
    private static final DayEntryRequest SAVE = new DayEntryRequest(1, 20260401, 20260407, "W", "NEW");
    private static final DayEntryRequest DELETE = new DayEntryRequest(1, 20260401, 20260407, "D", "");
    private static final AttendanceDay FIRST = day(20260401, "L", "OLD");
    private static final AttendanceDay THIRD = day(20260403, "L", "OLD");

    private H2Tables db;

    @Before
    public void openTables() {
        db = H2Tables.open();
        db.add(new Person(1, "Anna", "HR"));
        db.add(FIRST);
        db.add(THIRD);
    }

    @After
    public void closeTables() {
        if (db != null) {
            db.close();
        }
    }

    private static AttendanceDay day(int date, String type, String reason) {
        return new AttendanceDay(1, date, type, reason);
    }

    private DayEntryService user(AttendanceDayRepository days) {
        return new DayEntryService(db.people(), days, db.unitOfWork(), AttendancePeriod.DEFAULT);
    }

    /** The same service for a second user, who has a connection of his own. */
    private DayEntryService secondUser() {
        return new DayEntryService(new JdbcPersonRepository(db.otherJob(), SqlDialect.H2),
                new JdbcAttendanceDayRepository(db.otherJob(), SqlDialect.H2), new JdbcUnitOfWork(db.otherJob()),
                AttendancePeriod.DEFAULT);
    }

    private void assertInUse(DayEntryRequest request, DayEntryResult result) {
        assertEquals(new DayEntryResult(request, "Anna", "Nothing saved, days in use. Try again"), result);
    }

    private boolean secondUserCanChange(int date) {
        try {
            // Sets the reason to itself, so a free row stays the same.
            return db.execute("UPDATE ATDAY SET ADREAS = ADREAS WHERE ADEMPN = 1 AND ADDATE = ?", date) == 1;
        } catch (SQLException lockTimeout) {
            return false;
        }
    }

    /** CHAIN (L84) of 3 April waits and gives up; the change of 1 and the new row of 2 April are undone. */
    @Test
    public void aRowLockedByAnotherJobTakesTheEntryBack() throws SQLException {
        db.otherJob().setAutoCommit(false);
        db.execute("UPDATE ATDAY SET ADREAS = 'THEIRS' WHERE ADDATE = 20260403");
        assertInUse(SAVE, user(db.days()).enter(SAVE));
        assertInUse(DELETE, user(db.days()).enter(DELETE));
        db.otherJob().rollback();
        db.otherJob().setAutoCommit(true);
        assertEquals(List.of(FIRST, THIRD), db.allDays());

        // Nothing is left locked, and trying again works.
        assertTrue(secondUserCanChange(20260401));
        assertEquals("5 days saved", user(db.days()).enter(SAVE).message());
        assertEquals(5, db.allDays().size());
    }

    /** Someone saves 6 April between our CHAIN (L84) and WRITE (L99) and has committed it: a duplicate key. */
    @Test
    public void aDayAddedByAnotherJobInTheMeantimeTakesTheEntryBack() {
        AttendanceDay theirs = day(20260406, "L", "THEIRS");
        AttendanceDayRepository real = db.days();
        assertInUse(SAVE, user(afterReading(real, 20260406, () -> db.add(theirs))).enter(SAVE));
        assertEquals(List.of(FIRST, THIRD, theirs), db.allDays());
    }

    /** The same, but the other job has not committed yet, so our WRITE waits and gives up. */
    @Test
    public void aDayBeingAddedByAnotherJobTakesTheEntryBack() throws SQLException {
        db.otherJob().setAutoCommit(false);
        db.add(day(20260406, "L", "THEIRS"));
        assertInUse(SAVE, user(db.days()).enter(SAVE));
        db.otherJob().rollback();
        db.otherJob().setAutoCommit(true);
        assertEquals(List.of(FIRST, THIRD), db.allDays());
    }

    /** Any other failure: the database refuses the row of 6 April. Everything goes back and the error is passed on. */
    @Test
    public void aDayRefusedByTheDatabaseIsAnErrorAndSavesNothing() throws SQLException {
        db.execute("ALTER TABLE ATDAY ADD CONSTRAINT STOP6 CHECK (ADDATE <> 20260406)");
        RepositoryException error =
                assertThrows(RepositoryException.class, () -> user(db.days()).enter(SAVE));
        assertFalse(error instanceof RowInUseException);
        assertEquals(List.of(FIRST, THIRD), db.allDays());
        assertTrue(secondUserCanChange(20260401));
    }

    /** One after the other: the last one wins, and nobody is told. */
    @Test
    public void theLastOfTwoUsersWins() {
        DayEntryRequest theirs = new DayEntryRequest(1, 20260401, 20260407, "L", "THEIRS");
        assertEquals("5 days saved", user(db.days()).enter(SAVE).message());
        assertEquals("5 days saved", secondUser().enter(theirs).message());
        assertEquals(List.of(day(20260401, "L", "THEIRS"), day(20260402, "L", "THEIRS"), day(20260403, "L", "THEIRS"),
                day(20260406, "L", "THEIRS"), day(20260407, "L", "THEIRS")), db.allDays());
    }

    /** All rows of an entry stay locked until it is saved; the other job sees none of it before that. */
    @Test
    public void nothingIsVisibleOrFreeBeforeTheEntryIsComplete() {
        AttendanceDayRepository days = afterReading(db.days(), 20260407, () -> {
            assertFalse(secondUserCanChange(20260401));
            assertFalse(secondUserCanChange(20260403));
            assertEquals(List.of(FIRST, THIRD), db.allDays());
        });
        assertEquals("5 days saved", user(days).enter(SAVE).message());
        assertEquals(5, db.allDays().size());
        assertTrue(secondUserCanChange(20260401));
    }

    /** CHAIN (L84) itself locks the row: 3 April is held as soon as it is read, before it is updated (L91). */
    @Test
    public void aDayIsLockedFromTheMomentItIsRead() {
        AttendanceDayRepository days =
                afterReading(db.days(), 20260403, () -> assertFalse(secondUserCanChange(20260403)));
        assertEquals("5 days saved", user(days).enter(SAVE).message());
    }

    /** ATTCNT L2 opens ATDAY for input only (ATTCNT-R02): counting does not wait and locks nothing. */
    @Test
    public void countingDoesNotWaitForALockedDay() throws SQLException {
        db.otherJob().setAutoCommit(false);
        db.execute("UPDATE ATDAY SET ADTYPE = 'W' WHERE ADDATE = 20260403");
        assertEquals(new DayCount(2, 0), new DayCounterService(db.days()).count(1, 202604, 202604));
        db.otherJob().rollback();
        db.otherJob().setAutoCommit(true);
        assertTrue(secondUserCanChange(20260403));
    }

    /** The event happens once, just after the day with this date was looked up. */
    private static AttendanceDayRepository afterReading(AttendanceDayRepository real, int date, Runnable event) {
        return new AttendanceDayRepository() {
            @Override public List<AttendanceDay> findBetween(int employeeNumber, int firstDate, int lastDate) {
                return real.findBetween(employeeNumber, firstDate, lastDate);
            }

            @Override public Optional<AttendanceDay> findForUpdate(AttendanceDayKey key) {
                Optional<AttendanceDay> found = real.findForUpdate(key);
                if (key.date() == date) {
                    event.run();
                }
                return found;
            }

            @Override public void add(AttendanceDay day) { real.add(day); }

            @Override public void update(AttendanceDay day) { real.update(day); }

            @Override public void delete(AttendanceDayKey key) { real.delete(key); }
        };
    }
}
