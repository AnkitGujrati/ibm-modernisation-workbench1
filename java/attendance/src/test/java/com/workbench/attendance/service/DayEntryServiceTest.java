package com.workbench.attendance.service;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import com.workbench.attendance.model.AttendanceDay;
import com.workbench.attendance.model.AttendanceDayKey;
import com.workbench.attendance.model.FieldOverflowException;
import com.workbench.attendance.model.Person;
import com.workbench.attendance.repository.AttendanceDayRepository;
import com.workbench.attendance.repository.RepositoryException;
import com.workbench.attendance.support.EveryStore;
import com.workbench.attendance.support.InjectedFailure;
import com.workbench.attendance.support.InjectedFailure.Moment;
import com.workbench.attendance.support.ScriptedScreens;
import java.util.List;
import java.util.Optional;
import org.junit.Before;
import org.junit.Test;

/**
 * ATTENT. Expected values worked out from qrpglesrc/ATTENT.rpgle.
 *
 * <p>Weekdays by hand (L82): from Monday 2024-01-01 to 2026-04-01 are 366 + 365 + 31 + 28 + 31 = 821 days, and
 * 821 = 117 * 7 + 2, so 1 April 2026 is a Wednesday. 4 and 5 April (824 and 825, remainders 5 and 6) are the weekend,
 * 6 April (826 = 118 * 7) is a Monday.
 */
public class DayEntryServiceTest extends EveryStore {
    private static final String PERIOD = "Dates must be from 20260401 to 20261231";

    @Before
    public void people() {
        if (db != null) {
            db.add(new Person(1001, "Asha Rao", "FIN"));
            db.add(new Person(1002, "Ben Carter", "FIN"));
        }
    }

    private DayEntryService service(AttendanceDayRepository days) {
        return new DayEntryService(db.people(), days, db.unitOfWork(), new ScriptedScreens());
    }

    private DayEntryResult enter(int employee, int from, int to, String type, String reason) {
        return service(db.days()).enter(new DayEntryRequest(employee, from, to, type, reason));
    }

    private String message(int from, int to, String type) {
        return enter(1001, from, to, type, "").message();
    }

    private List<Integer> dates() {
        return db.allDays().stream().map(AttendanceDay::date).toList();
    }

    /**
     * L41-L71: each entry has the mistake named and every mistake that is still possible after it; the first wins.
     * 20260431 does not exist; 20270101 exists but is outside the period; 20260331 to 20260330 is outside and reversed.
     */
    @Test
    public void theFirstMistakeInTheFixedOrderIsShown() {
        assertEquals(new DayEntryResult("", "Employee not found"), enter(9, 20260431, 20260431, "X", ""));
        assertEquals(new DayEntryResult("Asha Rao", "From date is not a valid date"),
                enter(1001, 20260431, 20260231, "X", ""));
        assertEquals("To date is not a valid date", message(20260331, 20260231, "X"));
        assertEquals(PERIOD, message(20260331, 20260330, "X"));
        assertEquals("From date is after to date", message(20260502, 20260501, "X"));
        assertEquals("Type must be L, W or D", message(20260501, 20260501, "X"));
        assertEquals(List.of(), db.allDays());
    }

    /** L59 tests NFROM only below and NTO only above. 20270105 to 20260401 passes both and fails in L63. */
    @Test
    public void aFromDateAfterThePeriodWithAnEarlierToDateIsAMistakeInTheOrder() {
        assertEquals("From date is after to date", message(20270105, 20260401, "L"));
        assertEquals("From date is after to date", message(20261231, 20260331, "L"));
        assertEquals(PERIOD, message(20270105, 20270105, "L"));
        assertEquals(PERIOD, message(20260330, 20260331, "L"));
    }

    /** L41-L47: number 0 is looked up like any other. The name stays when a later check fails. */
    @Test
    public void thePersonMustBeOnTheList() {
        assertEquals(new DayEntryResult("", "Employee not found"), enter(1003, 20260401, 20260401, "L", ""));
        assertEquals(new DayEntryResult("", "Employee not found"), enter(0, 20260401, 20260401, "L", ""));
        assertEquals(new DayEntryResult("Asha Rao", "Type must be L, W or D"), enter(1001, 20260401, 20260401, "", ""));
        db.add(new Person(0, "Nobody", ""));
        assertEquals(new DayEntryResult("Nobody", "1 days saved"), enter(0, 20260401, 20260401, "L", ""));
        assertEquals(List.of(day(0, 20260401, "L", "")), db.allDays());
    }

    /** L42-L45: the days of someone who left the list stay, but cannot be deleted here. */
    @Test
    public void daysOfSomeoneNotOnTheListCannotBeDeleted() {
        addDay(1003, 20260401, "L");
        assertEquals("Employee not found", enter(1003, 20260401, 20260401, "D", "").message());
        assertEquals(List.of(20260401), dates());
    }

    /** L49-L58. 2026 is no leap year (2026 / 4 has remainder 2); 0 is an empty field. */
    @Test
    public void bothDatesMustExist() {
        for (int wrong : new int[] {0, 1, 20260229, 20260431, 20260400, 20260432, 20261301, 20260001, 99999999}) {
            assertEquals("from " + wrong, "From date is not a valid date", message(wrong, 20260501, "L"));
            assertEquals("to " + wrong, "To date is not a valid date", message(20260501, wrong, "L"));
        }
        assertEquals("a leap day exists, but is outside the period", PERIOD, message(20240229, 20260501, "L"));
        assertEquals("the last day of 9999 exists", PERIOD, message(20260501, 99991231, "L"));
        assertEquals(List.of(), db.allDays());
    }

    /** L13, L14, L59: 1 April (Wednesday) and 31 December (274 days later, 1095 = 156 * 7 + 3, Thursday) are allowed. */
    @Test
    public void theFirstAndTheLastDayOfThePeriodAreAllowed() {
        assertEquals("1 days saved", message(20260401, 20260401, "L"));
        assertEquals("1 days saved", message(20261231, 20261231, "W"));
        assertEquals(PERIOD, message(20260331, 20260331, "L"));
        assertEquals(PERIOD, message(20270101, 20270101, "L"));
        assertEquals(List.of(20260401, 20261231), dates());
    }

    /** L59-L62: one day outside refuses the whole range, also the part inside. */
    @Test
    public void aRangePartlyOutsideThePeriodSavesNothing() {
        assertEquals(PERIOD, message(20260331, 20260402, "L"));
        assertEquals(PERIOD, message(20261230, 20270101, "L"));
        assertEquals(List.of(), db.allDays());
    }

    /** L63: equal dates are one day; one day too early is refused. 1 May 2026 is a Friday (30 days after 1 April). */
    @Test
    public void theFromDateMayBeTheToDateButNotLater() {
        assertEquals("1 days saved", message(20260501, 20260501, "L"));
        assertEquals("From date is after to date", message(20260504, 20260501, "L"));
        assertEquals("From date is after to date", message(20260601, 20260531, "L"));
        assertEquals(List.of(20260501), dates());
    }

    /** L67: exact comparison; the screen, not the program, turns l into L. */
    @Test
    public void onlyTheCapitalsLAndWAndDAreTypes() {
        for (String wrong : new String[] {"", "l", "w", "d", "X", "5"}) {
            assertEquals("Type must be L, W or D", message(20260401, 20260401, wrong));
        }
        assertEquals("1 days saved", message(20260401, 20260401, "L"));
        assertEquals("1 days saved", message(20260401, 20260401, "W"));
        assertEquals("1 days deleted", message(20260401, 20260401, "D"));
        assertEquals("D is never stored", List.of(), db.allDays());
    }

    /** L80-L104: Friday 3 to Monday 6 April: 3 and 6 are saved, 4 and 5 (remainders 5 and 6) are not. */
    @Test
    public void saturdaysAndSundaysAreSkipped() {
        assertEquals("2 days saved", message(20260403, 20260406, "L"));
        assertEquals(List.of(20260403, 20260406), dates());
        assertEquals("0 days saved", message(20260404, 20260405, "W"));
        assertEquals(List.of(20260403, 20260406), dates());
    }

    /** L82 also stands before the delete, so a weekend row from outside the screen stays. */
    @Test
    public void aWeekendRowFromOutsideCannotBeDeleted() {
        addDay(1001, 20260403, "L");
        addDay(1001, 20260404, "L");
        addDay(1001, 20260405, "W");
        assertEquals("1 days deleted", message(20260401, 20260430, "D"));
        assertEquals(List.of(20260404, 20260405), dates());
        assertEquals("0 days deleted", message(20260404, 20260405, "D"));
    }

    /**
     * 1 April to 31 December: 30 + 31 + 30 + 31 + 31 + 30 + 31 + 30 + 31 = 275 days = 39 weeks of 5 working days
     * (195) and 2 more days, Wednesday 30 and Thursday 31 December: 197.
     */
    @Test
    public void theLongestRangeHas197WorkingDays() {
        assertEquals("197 days saved", message(20260401, 20261231, "W"));
        assertEquals(197, db.allDays().size());
        assertEquals("197 days deleted", message(20260401, 20261231, "D"));
        assertEquals(List.of(), db.allDays());
    }

    /** L95-L99: all four fields, the same reason on each day; Thursday 30 April and Friday 1 May cross a month. */
    @Test
    public void aNewDayGetsPersonDateTypeAndReason() {
        String thirty = "ABCDEFGHIJKLMNOPQRSTUVWXYZ1234";
        assertEquals(new DayEntryResult("Asha Rao", "2 days saved"), enter(1001, 20260430, 20260501, "L", thirty));
        assertEquals(List.of(day(1001, 20260430, "L", thirty), day(1001, 20260501, "L", thirty)), db.allDays());
        assertThrows("NREAS has 30 characters", FieldOverflowException.class,
                () -> enter(1001, 20260430, 20260430, "L", thirty + "5"));
    }

    /**
     * L85-L93: Tuesday 7 April exists as W and becomes L with an empty reason; Monday 6 and Wednesday 8 are new, so
     * the count is 3. Day 9 and the same day of another person are not touched.
     */
    @Test
    public void anExistingDayIsReplacedWithoutAWarning() {
        db.add(day(1001, 20260407, "W", "Work from home"));
        db.add(day(1001, 20260409, "W", "Work from home"));
        db.add(day(1002, 20260407, "W", "Work from home"));
        assertEquals("3 days saved", message(20260406, 20260408, "L"));
        assertEquals(List.of(day(1001, 20260406, "L", ""), day(1001, 20260407, "L", ""),
                day(1001, 20260408, "L", ""), day(1001, 20260409, "W", "Work from home"),
                day(1002, 20260407, "W", "Work from home")), db.allDays());
    }

    /** L85-L93: the second time every day is found and changed, which counts as saved. One row per day remains. */
    @Test
    public void theSameEntryTwiceKeepsOneRowPerDay() {
        assertEquals("5 days saved", enter(1001, 20260406, 20260410, "L", "FAMILY").message());
        List<AttendanceDay> once = db.allDays();
        assertEquals("5 days saved", enter(1001, 20260406, 20260410, "L", "FAMILY").message());
        assertEquals(5, once.size());
        assertEquals(once, db.allDays());
    }

    /**
     * L86, L87, L94: of Monday 6 to Friday 10 April only 7 (W) and 9 (L) exist, so 2 are deleted; the gaps are
     * skipped. The reason on the screen does not matter. 13 April and the other person stay.
     */
    @Test
    public void deletingSkipsTheGapsAndTakesBothTypes() {
        addDay(1001, 20260407, "W");
        addDay(1001, 20260409, "L");
        addDay(1001, 20260413, "L");
        addDay(1002, 20260407, "W");
        assertEquals("2 days deleted", enter(1001, 20260406, 20260410, "D", "IGNORED").message());
        assertEquals(List.of(day(1001, 20260413, "L", ""), day(1002, 20260407, "W", "")), db.allDays());
        assertEquals("0 days deleted", message(20260406, 20260410, "D"));
    }

    /**
     * L80-L104 without commit: the program stops on Wednesday 8 April. Monday 6 and Tuesday 7 are saved, the rest is
     * not. The same entry again saves all 5 days (L85 changes the two that exist).
     */
    @Test
    public void afterAFailureTheEarlierDaysStaySavedAndTheSameEntryCompletesIt() {
        for (Moment moment : Moment.values()) {
            DayEntryRequest entry = new DayEntryRequest(1001, 20260406, 20260410, "L", "FAMILY");
            DayEntryService failing = service(InjectedFailure.on(20260408, moment, db.days()));
            assertThrows(InjectedFailure.class, () -> failing.enter(entry));
            assertEquals(moment.name(), List.of(20260406, 20260407), dates());
            assertEquals("5 days saved", service(db.days()).enter(entry).message());
            assertEquals(5, db.allDays().size());
            assertEquals("5 days deleted", message(20260406, 20260410, "D"));
        }
    }

    /** L87: the same for a delete that stops on Wednesday. Again it finds only the 3 days that are left. */
    @Test
    public void aDeleteThatFailsHalfwayKeepsTheRest() {
        for (Moment moment : Moment.values()) {
            assertEquals("5 days saved", message(20260406, 20260410, "W"));
            DayEntryService failing = service(InjectedFailure.on(20260408, moment, db.days()));
            assertThrows(InjectedFailure.class,
                    () -> failing.enter(new DayEntryRequest(1001, 20260406, 20260410, "D", "")));
            assertEquals(moment.name(), List.of(20260408, 20260409, 20260410), dates());
            assertEquals("3 days deleted", message(20260406, 20260410, "D"));
        }
    }

    /** L91: a replaced day keeps its old values when its own update fails; the day before is replaced. */
    @Test
    public void aDayWhoseUpdateFailsKeepsItsOldValues() {
        addDay(1001, 20260406, "W");
        addDay(1001, 20260407, "W");
        DayEntryService failing = service(InjectedFailure.on(20260407, Moment.AFTER_THE_WRITE, db.days()));
        assertThrows(InjectedFailure.class,
                () -> failing.enter(new DayEntryRequest(1001, 20260406, 20260407, "L", "SICK")));
        assertEquals(List.of(day(1001, 20260406, "L", "SICK"), day(1001, 20260407, "W", "")), db.allDays());
    }

    /**
     * L84 finds nothing on Tuesday 7 April, then another user adds that day before L99: the unique key refuses the
     * write and there is no error handling. Monday stays saved, and the row of the other user is not changed.
     */
    @Test
    public void aNewDayAddedByAnotherUserAtTheSameMomentStopsTheEntry() {
        AttendanceDayRepository real = db.days();
        AttendanceDayRepository late = new AttendanceDayRepository() {
            @Override public List<AttendanceDay> findByEmployee(int employee, int first, int last) {
                return real.findByEmployee(employee, first, last);
            }

            @Override public Optional<AttendanceDay> findForUpdate(AttendanceDayKey key) {
                Optional<AttendanceDay> found = real.findForUpdate(key);
                if (key.date() == 20260407 && found.isEmpty() && store == Store.H2) {
                    db.add(day(1001, 20260407, "W", "OTHER USER"));
                }
                return found;
            }

            @Override public void insert(AttendanceDay day) {
                if (day.date() == 20260407 && store == Store.MEMORY) {
                    // Memory has one connection, so the row of the other user would be undone too.
                    throw new RepositoryException("ATDAY already has this row");
                }
                real.insert(day);
            }

            @Override public void update(AttendanceDay day) { real.update(day); }

            @Override public void delete(AttendanceDayKey key) { real.delete(key); }
        };
        DayEntryRequest entry = new DayEntryRequest(1001, 20260406, 20260408, "L", "MINE");
        assertThrows(RepositoryException.class, () -> service(late).enter(entry));
        AttendanceDay monday = day(1001, 20260406, "L", "MINE");
        assertEquals(store == Store.H2 ? List.of(monday, day(1001, 20260407, "W", "OTHER USER")) : List.of(monday),
                db.allDays());
    }

    /** L22-L32: the fields keep what was entered, Enter again repeats it, and F3 saves nothing of what is typed. */
    @Test
    public void theScreenComesBackWithTheLastEntryUntilF3() {
        ScriptedScreens user = new ScriptedScreens().entry(1001, 20260406, 20260406, "L", "FAMILY")
                .entry(1001, 20260406, 20260406, "L", "FAMILY").entry(9, 20260406, 20260406, "L", "FAMILY")
                .leaveEntry(1001, 20260407, 20260407, "L");
        new DayEntryService(db.people(), db.days(), db.unitOfWork(), user).run();
        DayEntryRequest empty = new DayEntryRequest(0, 0, 0, "", "");
        DayEntryRequest first = new DayEntryRequest(1001, 20260406, 20260406, "L", "FAMILY");
        assertEquals(List.of(empty, first, first, new DayEntryRequest(9, 20260406, 20260406, "L", "FAMILY")),
                user.entryFields);
        DayEntryResult saved = new DayEntryResult("Asha Rao", "1 days saved");
        assertEquals(List.of(new DayEntryResult("", ""), saved, saved, new DayEntryResult("", "Employee not found")),
                user.entryResults);
        assertEquals(List.of(day(1001, 20260406, "L", "FAMILY")), db.allDays());
        assertTrue(user.finished());
    }

    /** L34: LR is on after F3, so the next start has empty fields again. */
    @Test
    public void theNextStartBeginsWithEmptyFields() {
        ScriptedScreens user = new ScriptedScreens().entry(1001, 20260406, 20260406, "L", "X")
                .leaveEntry(0, 0, 0, "").leaveEntry(0, 0, 0, "");
        DayEntryService service = new DayEntryService(db.people(), db.days(), db.unitOfWork(), user);
        service.run();
        service.run();
        assertEquals(new DayEntryRequest(0, 0, 0, "", ""), user.entryFields.get(2));
        assertEquals(new DayEntryResult("", ""), user.entryResults.get(2));
    }
}
