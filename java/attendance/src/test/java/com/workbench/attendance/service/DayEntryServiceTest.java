package com.workbench.attendance.service;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import com.workbench.attendance.model.AttendanceDay;
import com.workbench.attendance.model.AttendanceDayKey;
import com.workbench.attendance.model.AttendancePeriod;
import com.workbench.attendance.repository.RepositoryException;
import com.workbench.attendance.repository.RowInUseException;
import com.workbench.attendance.support.EveryStore;
import com.workbench.attendance.support.FailingDays;
import com.workbench.attendance.support.FailingDays.InjectedFailure;
import com.workbench.attendance.support.FailingDays.Moment;
import com.workbench.attendance.support.ScriptedUser;
import java.util.List;
import java.util.Optional;
import org.junit.Before;
import org.junit.Test;

/**
 * Expected values read from ATTENT and the approved changes of R01, R06 and R15. Calendar: L15 says 2024-01-01 is a
 * Monday; 2026-04-01 is 366 + 365 + 90 = 821 days later, 821 = 117 * 7 + 2, so a Wednesday. The first weekend is
 * 4 and 5 April.
 */
public class DayEntryServiceTest extends EveryStore {
    private static final String IN_USE = "Nothing saved, days in use. Try again";
    private static final String PERIOD = "Dates must be from 20260401 to 20261231";
    private static final String REVERSED = "From date is after to date";

    @Before
    public void addPeople() {
        db.add(ANNA);
        db.add(BEN);
    }

    private DayEntryResult enter(int employee, int from, int to, String type, String reason) {
        return entries(AttendancePeriod.DEFAULT).enter(entry(employee, from, to, type, reason));
    }

    private String message(int from, int to) {
        return message(AttendancePeriod.DEFAULT, from, to);
    }

    private String message(AttendancePeriod period, int from, int to) {
        return entries(period).enter(entry(1, from, to, "W", "")).message();
    }

    /** An entry with a mistake: this message, Anna's name, everything typed still there and nothing saved. */
    private void assertRefused(String message, int from, int to, String type) {
        assertEquals(new DayEntryResult(entry(1, from, to, type, "X"), "Anna", message), enter(1, from, to, type, "X"));
        assertEquals(List.of(), db.allDays());
    }

    // R01

    /** R01, L22-L32 and the change: the type is empty after a save, the rest stays; F3 ends without saving. */
    @Test
    public void entersOneRangeAfterAnotherUntilF3() {
        ScriptedUser user = new ScriptedUser()
                .days(entry(1, 20260401, 20260402, "L", "TRIP"))
                .days(entry(2, 20260401, 20260402, "", "TRIP")) // only the number changed
                .days(entry(2, 20260401, 20260402, "W", "TRIP"))
                .leaveEntry();
        entries(AttendancePeriod.DEFAULT).run(user);

        assertTrue(user.finished());
        assertEquals(List.of(
                new DayEntryResult(entry(0, 0, 0, "", ""), "", ""),
                new DayEntryResult(entry(1, 20260401, 20260402, "", "TRIP"), "Anna", "2 days saved"),
                new DayEntryResult(entry(2, 20260401, 20260402, "", "TRIP"), "Ben", "Type must be L, W or D"),
                new DayEntryResult(entry(2, 20260401, 20260402, "", "TRIP"), "Ben", "2 days saved")),
                user.entryScreens);
        assertEquals(4, db.allDays().size());
    }

    /** R01, L24-L26: F3 at once changes nothing. */
    @Test
    public void f3AtOnceSavesNothing() {
        ScriptedUser user = new ScriptedUser().leaveEntry();
        entries(AttendancePeriod.DEFAULT).run(user);
        assertEquals(1, user.entryScreens.size());
        assertEquals(List.of(), db.allDays());
    }

    /** R01, changed: a left-over D can no longer delete days of the next person; also cleared when the count is 0. */
    @Test
    public void theTypeIsClearedAfterEverySuccessAlsoWithZeroDays() {
        add(1, "L", 20260401);
        add(2, "L", 20260401);
        DayEntryResult first = enter(1, 20260401, 20260401, "D", "X");
        assertEquals(new DayEntryResult(entry(1, 20260401, 20260401, "", "X"), "Anna", "1 days deleted"), first);
        DayEntryRequest left = first.fields();
        assertEquals("Type must be L, W or D",
                enter(2, left.fromDate(), left.toDate(), left.type(), left.reason()).message());
        assertEquals(List.of(day(2, 20260401, "L", "")), db.allDays());

        assertEquals(new DayEntryResult(entry(1, 20260401, 20260401, "", "X"), "Anna", "0 days deleted"),
                enter(1, 20260401, 20260401, "D", "X"));
    }

    // R02, R03

    /** R02, L41-L46: the first check, so the wrong dates and type are not reported; nothing typed is number 0. */
    @Test
    public void anUnknownPersonIsTheFirstMistake() {
        assertEquals(new DayEntryResult(entry(3, 0, 0, "X", "R"), "", "Employee not found"), enter(3, 0, 0, "X", "R"));
        assertEquals("Employee not found", enter(0, 0, 0, "", "").message());
        assertEquals("Employee not found", enter(9999999, 20260401, 20260401, "L", "").message());
        assertEquals(List.of(), db.allDays());
    }

    /** R02: also for D. Days of a person who left the list stay in ATDAY. */
    @Test
    public void daysOfAPersonNotOnTheListCannotBeDeleted() {
        add(3, "L", 20260401);
        assertEquals("Employee not found", enter(3, 20260401, 20260401, "D", "").message());
        assertEquals(List.of(day(3, 20260401, "L", "")), db.allDays());
    }

    /** R03, L41 and L47: the name comes with a success and with a later mistake, and disappears for an unknown one. */
    @Test
    public void theNameIsShownOnceTheNumberIsKnown() {
        assertEquals("Anna", enter(1, 0, 0, "", "").personName());
        assertEquals("Ben", enter(2, 20260401, 20260401, "L", "").personName());
        assertEquals("", enter(3, 20260401, 20260401, "L", "").personName());
    }

    // R04, R05

    /** R04, L49-L53. 2026 is not a leap year. The last day is wrong too, but comes later. */
    @Test
    public void theFirstDayMustExist() {
        for (int wrong : new int[] {0, 20260431, 20260400, 20261301, 20260001, 20260229, 260401}) {
            // 260401 is year 26: a valid date, but outside the period.
            String expected = wrong == 260401 ? PERIOD : "From date is not a valid date";
            assertRefused(expected, wrong, wrong == 260401 ? 20260401 : 0, "?");
        }
    }

    /** R05, L54-L58: an empty last day is 0 and refused; the type is wrong too, but comes later. */
    @Test
    public void theLastDayMustExist() {
        for (int wrong : new int[] {0, 20260431, 20260631, 20261232}) {
            assertRefused("To date is not a valid date", 20260401, wrong, "?");
        }
        // The first day is before the period, but the last day is checked first (L54 before L59).
        assertRefused("To date is not a valid date", 20260331, 0, "?");
    }

    // R06, R07

    /** R06, L13-L14 and L59-L62: 1 April (Wednesday) and 31 December (Thursday) themselves are allowed. */
    @Test
    public void theDefaultPeriodIsAprilToDecember2026() {
        assertRefused(PERIOD, 20260331, 20260401, "?");
        assertRefused(PERIOD, 20261231, 20270101, "?");
        assertRefused(PERIOD, 20260331, 20270101, "?");
        assertEquals("1 days saved", message(20260401, 20260401));
        assertEquals("1 days saved", message(20261231, 20261231));
    }

    /**
     * R06, changed: 202611 to 202702 is 1 November 2026 (Sunday) to 28 February 2027 (Sunday). 2 November is a Monday,
     * 26 February a Friday. 30 and 31 December are Wednesday and Thursday; then Friday 1, Monday 4, Tuesday 5 January.
     */
    @Test
    public void thePeriodSettingMayCrossAYearEnd() {
        String message = "Dates must be from 20261101 to 20270228";
        assertEquals(message, message(OVER_YEAR_END, 20261031, 20261102));
        assertEquals(message, message(OVER_YEAR_END, 20270226, 20270301));
        assertEquals(List.of(), db.allDays());

        assertEquals("1 days saved", message(OVER_YEAR_END, 20261101, 20261102));
        assertEquals("1 days saved", message(OVER_YEAR_END, 20270226, 20270228));
        assertEquals("5 days saved", message(OVER_YEAR_END, 20261230, 20270105));
        assertEquals(List.of(20261102, 20261230, 20261231, 20270101, 20270104, 20270105, 20270226),
                db.allDays().stream().map(AttendanceDay::date).toList());
    }

    /** R06, changed: the last calendar day of the last month, also in a leap year. 29 February 2028 is a Tuesday. */
    @Test
    public void thePeriodEndsOnTheLastCalendarDay() {
        AttendancePeriod leapYear = AttendancePeriod.ofMonths(202802, 202802);
        assertEquals("1 days saved", message(leapYear, 20280229, 20280229));
        assertEquals("Dates must be from 20280201 to 20280229", message(leapYear, 20280229, 20280301));
    }

    /** R07, L63-L66: equal dates mean one day; one day the wrong way round is refused before the type is looked at. */
    @Test
    public void theFirstDayMayNotBeAfterTheLast() {
        assertRefused(REVERSED, 20260402, 20260401, "?");
        assertEquals("1 days saved", message(20260402, 20260402));
    }

    /** R07: L59 tests only the lower limit of the first and the upper limit of the last day, so these get here. */
    @Test
    public void reversedDatesOutsideThePeriodGetTheSameMessage() {
        assertRefused(REVERSED, 20270101, 20260401, "L");
        assertRefused(REVERSED, 20260501, 20260301, "L");
        assertRefused(REVERSED, 20270101, 20260301, "L");
    }

    // R08

    /** R08, L67-L70: the last check. */
    @Test
    public void theTypeMustBeLOrWOrD() {
        assertRefused("Type must be L, W or D", 20260401, 20260401, "");
        assertRefused("Type must be L, W or D", 20260401, 20260401, "X");
    }

    /** R08, R10, R11: NTYPE and NREAS have no CHECK(LC) in ATTENTD, so small letters arrive as capitals. */
    @Test
    public void typedLettersArriveAsCapitals() {
        enter(1, 20260401, 20260401, "l", "Family trip 1");
        assertEquals(List.of(day(1, 20260401, "L", "FAMILY TRIP 1")), db.allDays());
        enter(1, 20260401, 20260401, "w", "Sick");
        assertEquals(List.of(day(1, 20260401, "W", "SICK")), db.allDays());
        enter(1, 20260401, 20260401, "d", "");
        assertEquals(List.of(), db.allDays());
    }

    // R09, R11, R14

    /** R09, L82: Wed 1, Thu 2, Fri 3, Mon 6, Tue 7 April; Sat 4 and Sun 5 are skipped. R11, L95-L99: all fields. */
    @Test
    public void savesMondayToFridayOnly() {
        assertEquals("5 days saved", enter(1, 20260401, 20260407, "L", "TRIP").message());
        assertEquals(List.of(day(1, 20260401, "L", "TRIP"), day(1, 20260402, "L", "TRIP"),
                day(1, 20260403, "L", "TRIP"), day(1, 20260406, "L", "TRIP"), day(1, 20260407, "L", "TRIP")),
                db.allDays());
    }

    /** R09, R14: a weekend alone is a success with 0 days. 1 May 2026, a public holiday in many places, is a Friday. */
    @Test
    public void aWeekendGivesZeroDaysAndAHolidayCounts() {
        assertEquals("0 days saved", message(20260404, 20260405));
        assertEquals(List.of(), db.allDays());
        assertEquals("1 days saved", message(20260501, 20260503));
        assertEquals(List.of(day(1, 20260501, "W", "")), db.allDays());
    }

    /** R09, R14: 1 April to 31 December is 275 days = 39 weeks, 195 days, plus a Wednesday and a Thursday = 197. */
    @Test
    public void theWholePeriodHas197Days() {
        assertEquals("197 days saved", message(20260401, 20261231));
        assertEquals(197, db.allDays().size());
        assertEquals("197 days deleted", enter(1, 20260401, 20261231, "D", "").message());
        assertEquals(List.of(), db.allDays());
    }

    /** R11, NREAS and ADREAS 30A: 30 characters are kept. */
    @Test
    public void aReasonOf30CharactersIsKept() {
        String reason = "R".repeat(30);
        enter(1, 20260401, 20260401, "L", reason);
        assertEquals(List.of(day(1, 20260401, "L", reason)), db.allDays());
    }

    // R10, R12, R13, R14

    /** R10, L85-L93: type and reason are replaced, by a blank reason too; 2 changed + 1 new = 3. Ben's day stays. */
    @Test
    public void anExistingDayIsReplaced() {
        db.add(day(1, 20260401, "L", "TRIP"));
        db.add(day(1, 20260402, "W", "HOME"));
        db.add(day(2, 20260401, "L", "TRIP"));
        assertEquals("3 days saved", enter(1, 20260401, 20260403, "W", "").message());
        List<AttendanceDay> expected = List.of(day(1, 20260401, "W", ""), day(1, 20260402, "W", ""),
                day(1, 20260403, "W", ""), day(2, 20260401, "L", "TRIP"));
        assertEquals(expected, db.allDays());
        // R14: the same save again counts the same days and changes nothing.
        assertEquals("3 days saved", enter(1, 20260401, 20260403, "W", "").message());
        assertEquals(expected, db.allDays());
    }

    /**
     * R12, L86-L87: L, W and any other code go. R13, L94: Friday 3 and Monday 6 April have no row and do not count.
     * Saturday 4 April has a row, but L82 skips it.
     */
    @Test
    public void deletesEveryTypeAndCountsOnlyDaysThatExisted() {
        add(1, "L", 20260401, 20260404);
        add(1, "W", 20260402);
        add(1, "X", 20260407);
        add(1, "L", 20260408);
        add(2, "L", 20260401);
        assertEquals("3 days deleted", enter(1, 20260401, 20260407, "D", "IGNORED").message());
        List<AttendanceDay> left =
                List.of(day(1, 20260404, "L", ""), day(1, 20260408, "L", ""), day(2, 20260401, "L", ""));
        assertEquals(left, db.allDays());
        assertEquals("0 days deleted", enter(1, 20260401, 20260407, "D", "").message());
        assertEquals(left, db.allDays());
    }

    // R15, changed

    private void fillDaysForRollback() {
        db.add(day(1, 20260401, "L", "OLD"));
        db.add(day(1, 20260403, "L", "OLD"));
    }

    private static final List<AttendanceDay> BEFORE =
            List.of(day(1, 20260401, "L", "OLD"), day(1, 20260403, "L", "OLD"));

    /**
     * R15: 1 April is changed and 2 April added before the third day (3 April) is locked. Everything goes back, all
     * fields stay on the screen, also the type.
     */
    @Test
    public void aLockedDayTakesTheWholeEntryBack() {
        fillDaysForRollback();
        FailingDays locked = new FailingDays(db.days(), 20260403, Moment.READ, new RowInUseException("locked"));
        DayEntryRequest request = entry(1, 20260401, 20260407, "W", "NEW");
        assertEquals(new DayEntryResult(request, "Anna", IN_USE),
                entries(AttendancePeriod.DEFAULT, locked).enter(request));
        assertEquals(BEFORE, db.allDays());

        // The user tries again and the row is free: 5 working days.
        assertEquals("5 days saved", entries(AttendancePeriod.DEFAULT).enter(request).message());
        assertEquals(5, db.allDays().size());
    }

    /** R15: the same for D: 1 April was deleted already and comes back with its type and reason. */
    @Test
    public void aLockedDayTakesTheWholeDeleteBack() {
        fillDaysForRollback();
        FailingDays locked = new FailingDays(db.days(), 20260403, Moment.READ, new RowInUseException("locked"));
        DayEntryRequest request = entry(1, 20260401, 20260407, "D", "");
        assertEquals(new DayEntryResult(request, "Anna", IN_USE),
                entries(AttendancePeriod.DEFAULT, locked).enter(request));
        assertEquals(BEFORE, db.allDays());
    }

    /**
     * R15: someone adds 2 April between the CHAIN (L84) and the WRITE (L99). The real store finds the duplicate key;
     * here the CHAIN sees the table as it was just before.
     */
    @Test
    public void aDuplicateDayTakesTheWholeEntryBack() {
        fillDaysForRollback();
        db.add(day(1, 20260402, "W", "THEIRS"));
        FailingDays addedMeanwhile = new FailingDays(db.days(), 0, Moment.READ, null) {
            @Override public Optional<AttendanceDay> findForUpdate(
                    AttendanceDayKey key) {
                return super.findForUpdate(key).filter(found -> found.date() != 20260402);
            }
        };
        DayEntryRequest request = entry(1, 20260401, 20260407, "W", "NEW");
        assertEquals(new DayEntryResult(request, "Anna", IN_USE),
                entries(AttendancePeriod.DEFAULT, addedMeanwhile).enter(request));
        assertEquals(List.of(BEFORE.get(0), day(1, 20260402, "W", "THEIRS"), BEFORE.get(1)), db.allDays());
    }

    /** R15: any other failure is passed on as an error, not as "days in use", and saves nothing either. */
    @Test
    public void anyOtherFailureIsAnErrorAndSavesNothing() {
        fillDaysForRollback();
        for (RuntimeException failure : List.of(new InjectedFailure(), new RepositoryException("disk"))) {
            for (Moment moment : Moment.values()) {
                for (String type : List.of("W", "D")) {
                    FailingDays broken = new FailingDays(db.days(), 20260403, moment, failure);
                    assertSame(failure, assertThrows(RuntimeException.class, () -> entries(AttendancePeriod.DEFAULT,
                            broken).enter(entry(1, 20260401, 20260407, type, "NEW"))));
                    assertEquals(moment + " " + type, BEFORE, db.allDays());
                }
            }
        }
    }

    /** R15: a failed entry does not undo the one before it: one unit of work for each entry. */
    @Test
    public void anEarlierEntryStaysSaved() {
        FailingDays locked = new FailingDays(db.days(), 20260409, Moment.READ, new RowInUseException("locked"));
        DayEntryService service = entries(AttendancePeriod.DEFAULT, locked);
        assertEquals("1 days saved", service.enter(entry(1, 20260401, 20260401, "L", "")).message());
        assertEquals(IN_USE, service.enter(entry(1, 20260408, 20260409, "L", "")).message());
        assertEquals(List.of(day(1, 20260401, "L", "")), db.allDays());
    }
}
