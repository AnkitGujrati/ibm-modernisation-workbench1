package com.workbench.attendance.service;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import com.workbench.attendance.model.AttendancePeriod;
import com.workbench.attendance.support.ScriptedUser;
import java.util.ArrayList;
import java.util.List;
import org.junit.Test;

/** Expected values read from ATTMNU and the approved changes of R01, R04 and R05. The programs called are recorded. */
public class AttendanceMenuServiceTest {
    private static final String CHOOSE = "Choose an option from the list";

    private final List<String> calls = new ArrayList<>();
    private boolean reportFails;

    private List<String> run(AttendancePeriod period, ScriptedUser user) {
        DayEntry entry = new DayEntry() {
            @Override public void run(DayEntryScreen screen) { calls.add("ATTENT"); }

            @Override public DayEntryResult enter(DayEntryRequest request) { throw new AssertionError(); }
        };
        new AttendanceMenuService(entry, screens -> calls.add("ATTINQ"), (from, to) -> {
            calls.add("ATTRPT " + from + " " + to);
            if (reportFails) {
                throw new IllegalStateException("report failed");
            }
            return null;
        }, period).run(user);
        assertTrue(user.finished());
        return user.menuMessages;
    }

    private List<String> run(ScriptedUser user) {
        return run(AttendancePeriod.DEFAULT, user);
    }

    /** R01, L21-L25: F3 at once calls nothing; the first menu has no message. */
    @Test
    public void f3EndsTheMenu() {
        assertEquals(List.of(""), run(new ScriptedUser().leaveMenu()));
        assertEquals(List.of(), calls);
    }

    /** R02, R03 (L27 clears the message, L29-L32), R04, R05 (L33-L35): the menu comes back after each program. */
    @Test
    public void everyOptionRunsItsProgramAndReturnsToTheMenu() {
        assertEquals(List.of("", "Report printed", "", CHOOSE, ""),
                run(new ScriptedUser().option(3).option(1).option(4).option(2).leaveMenu()));
        assertEquals(List.of("ATTRPT 202604 202612", "ATTENT", "ATTINQ"), calls);
    }

    /** R01, R05, changed: after a choice the option is empty, so Enter alone is 0: refused and no second report. */
    @Test
    public void enterAloneDoesNotRepeatTheLastOption() {
        assertEquals(List.of("", "Report printed", CHOOSE, CHOOSE),
                run(new ScriptedUser().option(3).option(0).option(0).leaveMenu()));
        assertEquals(List.of("ATTRPT 202604 202612"), calls);
    }

    /** R04, changed: the months of the setting. */
    @Test
    public void option3PrintsThePeriodOfTheSetting() {
        run(AttendancePeriod.ofMonths(202611, 202702), new ScriptedUser().option(3).leaveMenu());
        assertEquals(List.of("ATTRPT 202611 202702"), calls);
    }

    /** R05: no error handling in the RPG, so a failed report does not end in "Report printed". */
    @Test
    public void aFailedReportIsNotReportedAsPrinted() {
        reportFails = true;
        ScriptedUser user = new ScriptedUser().option(3).leaveMenu();
        assertThrows(IllegalStateException.class, () -> run(user));
        assertEquals(List.of(""), user.menuMessages);
    }

    /** R06, L36-L37: MOPT is 1 digit; every value except 1, 2 and 3 is refused. */
    @Test
    public void anyOtherOptionIsRefused() {
        for (int option : new int[] {0, 4, 5, 6, 7, 8, 9}) {
            assertEquals(List.of("", CHOOSE), run(new ScriptedUser().option(option).leaveMenu()));
        }
        assertEquals(List.of(), calls);
    }
}
