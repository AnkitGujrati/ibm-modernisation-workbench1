package com.workbench.attendance.service;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertThrows;

import com.workbench.attendance.model.DayCount;
import com.workbench.attendance.model.FieldOverflowException;
import com.workbench.attendance.support.EveryStore;
import org.junit.Test;

/** Expected values read from ATTCNT. */
public class DayCounterServiceTest extends EveryStore {
    private DayCount count(int employee, int from, int to) {
        return new DayCounterService(db.days()).count(employee, from, to);
    }

    /** R01, L15-L17: 202604 * 100 = 20260400 to 202605 * 100 + 99 = 20260599; both months count completely. */
    @Test
    public void countsFromTheFirstDayOfTheFirstMonthToTheLastDayOfTheLastMonth() {
        add(1, "L", 20260331, 20260401, 20260430, 20260501, 20260531, 20260601);
        assertEquals(new DayCount(4, 0), count(1, 202604, 202605));
        assertEquals(new DayCount(2, 0), count(1, 202604, 202604));
        assertEquals(new DayCount(1, 0), count(1, 202606, 202606));
    }

    /** R01, L15-L17 and L21 (greater than): the numbers 20260400 and 20260499 themselves are inside. */
    @Test
    public void theLimitsArePlainNumbers() {
        add(1, "W", 20260399, 20260400, 20260499, 20260500);
        assertEquals(new DayCount(0, 2), count(1, 202604, 202604));
    }

    /** R01: no check of the months. 202600 to 202612 is 20260000 to 20261299; 202613 and reversed months give 0. */
    @Test
    public void monthsThatDoNotExistAreNoError() {
        add(1, "L", 20251231, 20260101, 20261231, 20270101);
        assertEquals(new DayCount(2, 0), count(1, 202600, 202612));
        assertEquals(new DayCount(0, 0), count(1, 202613, 202613));
        assertEquals(new DayCount(0, 0), count(1, 202612, 202601));
        // 999999 * 100 + 99 = 99999999 just fits TODAT 8 0; 0 * 100 = 0.
        assertEquals(new DayCount(4, 0), count(1, 0, 999999));
    }

    /** R02, L18-L30: SETLL and READE on the person; the neighbours in the key order do not count. */
    @Test
    public void countsOnlyTheRequestedPerson() {
        add(1, "L", 20260401);
        add(2, "L", 20260401, 20260402);
        add(3, "L", 20260401);
        assertEquals(new DayCount(2, 0), count(2, 202604, 202612));
        assertEquals(new DayCount(0, 0), count(4, 202604, 202612));
    }

    /** R02: ATTCNT does not test the weekday. 20260404 is a Saturday, 20260405 a Sunday. */
    @Test
    public void aWeekendRowFromAnotherToolCounts() {
        add(1, "W", 20260404, 20260405);
        assertEquals(new DayCount(0, 2), count(1, 202604, 202604));
    }

    /** R03 (L24-L26), R04 (L27-L29) and R05: 2 L, 3 W; blank, small l, small w and D are left out. */
    @Test
    public void countsLeaveAndWorkFromHomeApartAndIgnoresOtherCodes() {
        add(1, "L", 20260401, 20260402);
        add(1, "W", 20260403, 20260406, 20260407);
        add(1, "", 20260408);
        add(1, "l", 20260409);
        add(1, "w", 20260410);
        add(1, "D", 20260413);
        assertEquals(new DayCount(2, 3), count(1, 202604, 202604));
    }

    /** R06, L12-L13 and L32: starts at 0 every time, on the same object too. */
    @Test
    public void everyCountStartsAtZero() {
        add(1, "L", 20260401);
        DayCounterService counter = new DayCounterService(db.days());
        assertEquals(new DayCount(1, 0), counter.count(1, 202604, 202604));
        assertEquals(new DayCount(1, 0), counter.count(1, 202604, 202604));
        assertEquals(new DayCount(0, 0), counter.count(1, 202605, 202605));
        assertEquals(1, db.allDays().size());
    }

    /** L4-L6: PEMP 7 0, PFROM 6 0, PTO 6 0. */
    @Test
    public void parametersThatDoNotFitAreRefused() {
        assertEquals(new DayCount(0, 0), count(9999999, 202604, 202604));
        assertThrows(FieldOverflowException.class, () -> count(10000000, 202604, 202604));
        assertThrows(FieldOverflowException.class, () -> count(1, 1000000, 202604));
        assertThrows(FieldOverflowException.class, () -> count(1, 202604, 1000000));
    }
}
