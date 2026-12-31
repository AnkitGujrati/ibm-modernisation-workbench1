package com.workbench.attsnd.model;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertThrows;

import org.junit.Test;

/** The sizes of ATDAY.pf and ATSENT.pf, each side of every limit: 7P0, 8P0, 1A, 30A, 1A, 5P0, 8P0. */
public class FieldSizesTest {
    private static final String THIRTY = "ABCDEFGHIJKLMNOPQRSTUVWXYZ1234";

    private static void refused(Runnable make) {
        assertThrows(IllegalArgumentException.class, make::run);
    }

    @Test
    public void aDayFitsItsRow() {
        AttendanceDay largest = new AttendanceDay(9999999, 99999999, "L", THIRTY);
        assertEquals(THIRTY, largest.reason());
        refused(() -> new AttendanceDay(10000000, 20260414, "L", ""));
        refused(() -> new AttendanceDay(1, 100000000, "L", ""));
        refused(() -> new AttendanceDay(1, 20260414, "LL", ""));
        refused(() -> new AttendanceDay(1, 20260414, "L", THIRTY + "5"));
        refused(() -> new AttendanceDay(-1, 20260414, "L", ""));
    }

    @Test
    public void aSentDayFitsItsRow() {
        SentDay largest = new SentDay(9999999, 99999999, "L", THIRTY, "S", 99999, 99999999);
        assertEquals(99999, largest.messageCount());
        refused(() -> new SentDay(1, 1, "L", "", "SS", 1, 1));
        refused(() -> new SentDay(1, 1, "L", "", "S", 100000, 1));
        refused(() -> new SentDay(1, 1, "L", "", "S", 1, 100000000));
        refused(() -> new SentDay(1, 1, "L", THIRTY + "5", "S", 1, 1));
    }

    /** ATTSND L6 and ATTBLD line 8: 500 characters. The longest message has 486, so a longer text is an error. */
    @Test
    public void aMessageHasAtMostFiveHundredCharacters() {
        assertEquals(500, new OutboxMessage(1, 1, 1, 1, "x".repeat(500), 0).text().length());
        refused(() -> new OutboxMessage(1, 1, 1, 1, "x".repeat(501), 0));
    }

    /** Fixed-length fields: blanks at the end have no meaning, blanks in front do. */
    @Test
    public void onlyBlanksAtTheEndAreDropped() {
        assertEquals("  a", new AttendanceDay(1, 1, " ", "  a" + " ".repeat(40)).reason());
        assertEquals("", new AttendanceDay(1, 1, " ", "").type());
        assertEquals("a\t", new AttendanceDay(1, 1, "L", "a\t").reason());
    }

    /** ATTSND-R13: packed(5:0). */
    @Test
    public void theCounterHasFiveDigits() {
        assertEquals(1, FiveDigitCounter.next(0));
        assertEquals(99999, FiveDigitCounter.next(99998));
        assertEquals(0, FiveDigitCounter.next(99999));
    }

    /** ATTSND-R01, R10: by person, then by date, as numbers, and nothing is lower than the start. */
    @Test
    public void keysAreOrderedByPersonAndDate() {
        assertEquals(-1, Integer.signum(new DayKey(9, 20261231).compareTo(new DayKey(10, 20260101))));
        assertEquals(-1, Integer.signum(new DayKey(9, 20260409).compareTo(new DayKey(9, 20260410))));
        assertEquals(-1, Integer.signum(DayKey.START.compareTo(new DayKey(0, 0))));
    }
}
