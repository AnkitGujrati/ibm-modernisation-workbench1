package com.workbench.attendance.model;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertThrows;

import java.time.LocalDate;
import java.util.Optional;
import org.junit.Test;

/** The field sizes of qddssrc/ATEMP.pf and ATDAY.pf, on each side of the limit, and dates as numbers. */
public class FieldSizesTest {
    private static final String THIRTY = "123456789012345678901234567890";

    /** AEEMPN 7P 0, AENAME 30A, AEDEPT 3A. */
    @Test
    public void aPersonFitsTheFieldsOfAtemp() {
        assertEquals(new Person(9999999, THIRTY, "OPS"), new Person(9999999, THIRTY + "  ", "OPS "));
        assertThrows(FieldOverflowException.class, () -> new Person(10000000, "A", "IT"));
        assertThrows(FieldOverflowException.class, () -> new Person(1, THIRTY + "1", "IT"));
        assertThrows(FieldOverflowException.class, () -> new Person(1, "A", "SALE"));
    }

    /** ADEMPN 7P 0, ADDATE 8P 0, ADTYPE 1A, ADREAS 30A. A blank type is an empty text. */
    @Test
    public void aDayFitsTheFieldsOfAtday() {
        assertEquals(new AttendanceDay(9999999, 99999999, "", THIRTY),
                new AttendanceDay(9999999, 99999999, " ", THIRTY + " "));
        assertThrows(FieldOverflowException.class, () -> new AttendanceDay(10000000, 20260401, "L", ""));
        assertThrows(FieldOverflowException.class, () -> new AttendanceDay(1, 100000000, "L", ""));
        assertThrows(FieldOverflowException.class, () -> new AttendanceDay(1, 20260401, "LW", ""));
        assertThrows(FieldOverflowException.class, () -> new AttendanceDay(1, 20260401, "L", THIRTY + "1"));
    }

    /** ATTENT L49, L77, L83: *ISO dates run from 0001-01-01 to 9999-12-31. 1900 was no leap year, 2000 was. */
    @Test
    public void onlyExistingDatesHaveANumber() {
        assertEquals(Optional.of(LocalDate.of(2026, 4, 1)), NumericDate.fromNumber(20260401));
        assertEquals(20260401, NumericDate.toNumber(LocalDate.of(2026, 4, 1)));
        assertEquals(Optional.of(LocalDate.of(1, 1, 1)), NumericDate.fromNumber(10101));
        assertEquals(Optional.of(LocalDate.of(9999, 12, 31)), NumericDate.fromNumber(99991231));
        assertEquals(Optional.of(LocalDate.of(2000, 2, 29)), NumericDate.fromNumber(20000229));
        for (int wrong : new int[] {0, 101, 1231, 19000229, 20260229, 20260631, 20261301, 20260010}) {
            assertEquals(String.valueOf(wrong), Optional.empty(), NumericDate.fromNumber(wrong));
        }
    }
}
