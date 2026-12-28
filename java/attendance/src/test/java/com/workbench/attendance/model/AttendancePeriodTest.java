package com.workbench.attendance.model;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertThrows;

import java.time.LocalDate;
import java.util.Optional;
import org.junit.Test;

/** The period setting (ATTENT-R06, ATTINQ-R01, changed), and dates and months as numbers. */
public class AttendancePeriodTest {
    private static void assertPeriod(AttendancePeriod period, int... expected) {
        assertEquals(expected[0], period.firstMonth());
        assertEquals(expected[1], period.lastMonth());
        assertEquals(expected[2], period.firstDay());
        assertEquals(expected[3], period.lastDay());
    }

    /** ATTENT L13-L14, ATTINQ L25-L26, ATTMNU L18-L19. */
    @Test
    public void theDefaultIsThePeriodOfTheRpg() {
        assertPeriod(AttendancePeriod.DEFAULT, 202604, 202612, 20260401, 20261231);
    }

    /** February has 28 days in 2027, 29 in 2028 and 28 in 2100. */
    @Test
    public void theLastDayIsTheLastCalendarDay() {
        assertPeriod(AttendancePeriod.ofMonths(202611, 202702), 202611, 202702, 20261101, 20270228);
        assertPeriod(AttendancePeriod.ofMonths(202802, 202802), 202802, 202802, 20280201, 20280229);
        assertPeriod(AttendancePeriod.ofMonths(210002, 210004), 210002, 210004, 21000201, 21000430);
    }

    @Test
    public void aSettingThatIsNotAPeriodIsRefused() {
        assertThrows(IllegalArgumentException.class, () -> AttendancePeriod.ofMonths(202701, 202612));
        assertThrows(IllegalArgumentException.class, () -> AttendancePeriod.ofMonths(202600, 202612));
        assertThrows(IllegalArgumentException.class, () -> AttendancePeriod.ofMonths(202604, 202613));
    }

    /** ATTINQ-R07, ATTRPT-R04, changed: after month 12 month 01 of the next year, otherwise add 1. */
    @Test
    public void theNextMonthFollowsTheCalendar() {
        assertEquals(202605, NumericMonth.next(202604));
        assertEquals(202612, NumericMonth.next(202611));
        assertEquals(202701, NumericMonth.next(202612));
        assertEquals(1000000, NumericMonth.next(999999));
    }

    /** ATTENT L49 and L54, TEST(DE) *ISO: the first date is 0001-01-01. */
    @Test
    public void onlyExistingDatesAreDates() {
        assertEquals(Optional.of(LocalDate.of(2028, 2, 29)), NumericDate.parse(20280229));
        assertEquals(Optional.of(LocalDate.of(1, 1, 1)), NumericDate.parse(10101));
        assertEquals(Optional.of(LocalDate.of(9999, 12, 31)), NumericDate.parse(99991231));
        for (int wrong : new int[] {0, 101, 20270229, 21000229, 20260432, 20261301, 20260015, 99999999}) {
            assertEquals(Optional.empty(), NumericDate.parse(wrong));
        }
    }
}
