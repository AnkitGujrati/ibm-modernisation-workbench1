package com.workbench.attendance.model;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertThrows;

import com.workbench.attendance.service.DayEntryRequest;
import com.workbench.attendance.service.PeopleListInput;
import java.util.Map;
import org.junit.Test;

/** The largest value of every DDS field fits; one step more is refused instead of being stored wrongly. */
public class FieldSizesTest {
    private static final String TEXT30 = "N".repeat(30);

    private static void refused(Runnable work) {
        assertThrows(FieldOverflowException.class, work::run);
    }

    /** ATEMP.pf: 7P0, 30A, 3A. */
    @Test
    public void person() {
        assertEquals(TEXT30, new Person(9999999, TEXT30, "ABC").name());
        refused(() -> new Person(10000000, "", ""));
        refused(() -> new Person(1, TEXT30 + "N", ""));
        refused(() -> new Person(1, "", "ABCD"));
    }

    /** ATDAY.pf: 7P0, 8P0, 1A, 30A. */
    @Test
    public void attendanceDay() {
        assertEquals(TEXT30, new AttendanceDay(9999999, 99999999, "L", TEXT30).reason());
        refused(() -> new AttendanceDay(10000000, 1, "L", ""));
        refused(() -> new AttendanceDay(1, 100000000, "L", ""));
        refused(() -> new AttendanceDay(1, 1, "LL", ""));
        refused(() -> new AttendanceDay(1, 1, "L", TEXT30 + "N"));
    }

    /** ATTENTD: NEMPN 7Y0, NFROM and NTO 8Y0, NTYPE 1A, NREAS 30A. */
    @Test
    public void entryScreen() {
        assertEquals(TEXT30, new DayEntryRequest(9999999, 99999999, 99999999, "D", TEXT30).reason());
        refused(() -> new DayEntryRequest(10000000, 0, 0, "", ""));
        refused(() -> new DayEntryRequest(0, 100000000, 0, "", ""));
        refused(() -> new DayEntryRequest(0, 0, 100000000, "", ""));
        refused(() -> new DayEntryRequest(0, 0, 0, "LW", ""));
        refused(() -> new DayEntryRequest(0, 0, 0, "", TEXT30 + "N"));
    }

    /** ATTINQD: QFROM and QTO 6Y0. */
    @Test
    public void listScreen() {
        assertEquals(999999, PeopleListInput.enter(999999, 999999, Map.of()).toMonth());
        refused(() -> PeopleListInput.enter(1000000, 1, Map.of()));
        refused(() -> PeopleListInput.enter(1, 1000000, Map.of()));
    }

    /** Blanks at the end of a fixed-length field have no meaning; blanks at the start do. */
    @Test
    public void trailingBlanksDoNotCount() {
        assertEquals(new Person(1, "ANNA", "HR"), new Person(1, "ANNA" + " ".repeat(30), "HR "));
        assertEquals(" ANNA", new Person(1, " ANNA", "").name());
        assertEquals(new AttendanceDay(1, 1, "", ""), new AttendanceDay(1, 1, " ", " ".repeat(30)));
    }
}
