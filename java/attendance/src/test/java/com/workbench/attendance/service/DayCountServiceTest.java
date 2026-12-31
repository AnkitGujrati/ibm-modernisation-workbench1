package com.workbench.attendance.service;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertThrows;

import com.workbench.attendance.model.FieldOverflowException;
import com.workbench.attendance.support.EveryStore;
import org.junit.Test;

/** ATTCNT. Expected values worked out from qrpglesrc/ATTCNT.rpgle. */
public class DayCountServiceTest extends EveryStore {
    private DayCounts count(int employee, int from, int to) {
        return new DayCountService(db.days()).count(employee, from, to);
    }

    /**
     * L15-L17: April to June is 202604 * 100 = 20260400 up to 202606 * 100 + 99 = 20260699, both included.
     * 20260331 and 20260701 lie outside, so 20260401 L, 20260531 W, 20260630 L give 2 and 1.
     */
    @Test
    public void bothTheFirstAndTheLastMonthAreIncluded() {
        addDay(1, 20260331, "L");
        addDay(1, 20260401, "L");
        addDay(1, 20260531, "W");
        addDay(1, 20260630, "L");
        addDay(1, 20260701, "W");
        assertEquals(new DayCounts(2, 1), count(1, 202604, 202606));
        assertEquals("April only", new DayCounts(1, 0), count(1, 202604, 202604));
        assertEquals("June only", new DayCounts(1, 0), count(1, 202606, 202606));
    }

    /** L15-L21: the limits are numbers, not dates. 20260400 and 20260499 count for April; 20260399 and 20260500 not. */
    @Test
    public void theLimitsAreTheNumbersZeroAndNinetyNineOfTheMonth() {
        addDay(1, 20260399, "L");
        addDay(1, 20260400, "L");
        addDay(1, 20260499, "W");
        addDay(1, 20260500, "W");
        assertEquals(new DayCounts(1, 1), count(1, 202604, 202604));
    }

    /** L20-L23: the first row (20260601) is above TODAT 20260499, or below FRMDAT for a later start: LEAVE, 0 and 0. */
    @Test
    public void theFirstMonthAfterTheLastGivesZeros() {
        addDay(1, 20260501, "L");
        addDay(1, 20260601, "W");
        assertEquals(new DayCounts(0, 0), count(1, 202606, 202604));
        assertEquals("a month that does not exist", new DayCounts(0, 0), count(1, 202613, 202613));
        assertEquals("the range may cross a year", new DayCounts(1, 1), count(1, 202512, 202701));
    }

    /** L15: PFROM and PTO are 6,0 and TODAT is 8,0, so 999999 * 100 + 99 = 99999999 still fits. Seven digits do not. */
    @Test
    public void theLargestMonthFits() {
        addDay(1, 99999999, "L");
        assertEquals(new DayCounts(1, 0), count(1, 999999, 999999));
        assertThrows(FieldOverflowException.class, () -> count(1, 202604, 1000000));
        assertThrows(FieldOverflowException.class, () -> count(10000000, 202604, 202612));
    }

    /** L19, L30: READE on PEMP stops at another person. ATEMP is not read, so number 2 needs no entry there. */
    @Test
    public void onlyTheDaysOfTheRequestedPersonAreCounted() {
        addDay(1, 20260430, "L");
        addDay(2, 20260401, "W");
        addDay(2, 20260402, "W");
        addDay(3, 20260401, "L");
        assertEquals(new DayCounts(0, 2), count(2, 202604, 202612));
        assertEquals("an unknown person", new DayCounts(0, 0), count(4, 202604, 202612));
    }

    /** L24-L29: 1 per row. 2026-04-04 is a Saturday and 2026-04-05 a Sunday; ATTCNT does not look at weekdays. */
    @Test
    public void eachRecordIsOneDayAlsoOnAWeekend() {
        addDay(1, 20260403, "L");
        addDay(1, 20260404, "L");
        addDay(1, 20260405, "W");
        addDay(1, 20260406, "W");
        addDay(1, 20260407, "W");
        assertEquals(new DayCounts(2, 3), count(1, 202604, 202604));
    }

    /** L24, L27: the comparison is exact. Other types change nothing, and the row after them is still read. */
    @Test
    public void otherTypesAreLeftOutAndDoNotStopTheCount() {
        addDay(1, 20260401, "l");
        addDay(1, 20260402, "w");
        addDay(1, 20260403, "");
        addDay(1, 20260406, "D");
        addDay(1, 20260407, "X");
        assertEquals(new DayCounts(0, 0), count(1, 202604, 202604));
        addDay(1, 20260408, "L");
        addDay(1, 20260409, "W");
        assertEquals(new DayCounts(1, 1), count(1, 202604, 202604));
    }

    /** L12, L13: Z-ADD 0 on every call, so the second call of the same program does not add to the first. */
    @Test
    public void everyCountStartsAgainAtZero() {
        addDay(1, 20260401, "L");
        addDay(1, 20260402, "W");
        DayCountService service = new DayCountService(db.days());
        assertEquals(new DayCounts(1, 1), service.count(1, 202604, 202612));
        assertEquals(new DayCounts(1, 1), service.count(1, 202604, 202612));
        assertEquals(new DayCounts(0, 0), service.count(2, 202604, 202612));
    }
}
