package com.workbench.attendance.service;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import com.workbench.attendance.support.ScriptedScreens;
import java.util.ArrayList;
import java.util.List;
import org.junit.Test;

/** ATTMNU. Expected values worked out from qrpglesrc/ATTMNU.rpgle. */
public class AttendanceMenuServiceTest {
    private static final String OTHER = "Choose an option from the list";

    private final List<String> called = new ArrayList<>();

    private List<String> run(ScriptedScreens user) {
        DayEntry entry = new DayEntry() {
            @Override public void run() { called.add("ATTENT"); }

            @Override public DayEntryResult enter(DayEntryRequest request) { throw new AssertionError("not called"); }
        };
        DayInquiry inquiry = new DayInquiry() {
            @Override public void run() { called.add("ATTINQ"); }

            @Override public PeopleOverview overview(int from, int to) { throw new AssertionError("not called"); }
        };
        AttendanceReporter reporter = (from, to) -> {
            called.add("ATTRPT " + from + " " + to);
            return new AttendanceReport(from, to, List.of(), new AttendanceReportTotals(0, 0, 0));
        };
        new AttendanceMenuService(entry, inquiry, reporter, user).run();
        assertTrue(user.finished());
        return user.menus;
    }

    /** L21-L25: F3 leaves before the option is looked at (the script sends option 1 with it). */
    @Test
    public void f3LeavesWithoutCallingAnything() {
        assertEquals(List.of("0|"), run(new ScriptedScreens().leaveMenu()));
        assertEquals(List.of(), called);
    }

    /** L27, L29, L30: the old message is gone after option 1; the option stays in the field. */
    @Test
    public void optionOneOpensTheEntry() {
        assertEquals(List.of("0|", "9|" + OTHER, "1|"), run(new ScriptedScreens().option(9).option(1).leaveMenu()));
        assertEquals(List.of("ATTENT"), called);
    }

    /** L27, L31, L32. */
    @Test
    public void optionTwoOpensTheOverview() {
        assertEquals(List.of("0|", "9|" + OTHER, "2|"), run(new ScriptedScreens().option(9).option(2).leaveMenu()));
        assertEquals(List.of("ATTINQ"), called);
    }

    /** L18, L19, L33-L35. */
    @Test
    public void optionThreePrintsTheWholePeriod() {
        assertEquals(List.of("0|", "3|Report printed"), run(new ScriptedScreens().option(3).leaveMenu()));
        assertEquals(List.of("ATTRPT 202604 202612"), called);
    }

    /** L36, L37: MOPT is 1,0, so 0 (empty) and 4 to 9 are left. */
    @Test
    public void anyOtherOptionShowsAMessage() {
        for (int option : new int[] {0, 4, 5, 6, 7, 8, 9}) {
            assertEquals(List.of("0|", option + "|" + OTHER),
                    run(new ScriptedScreens().option(option).leaveMenu()));
        }
        assertEquals(List.of(), called);
    }

    /** L21-L39: the menu comes back after every choice, also for the same option twice. */
    @Test
    public void theMenuComesBackUntilF3() {
        assertEquals(List.of("0|", "1|", "1|", "3|Report printed", "2|"),
                run(new ScriptedScreens().option(1).option(1).option(3).option(2).leaveMenu()));
        assertEquals(List.of("ATTENT", "ATTENT", "ATTRPT 202604 202612", "ATTINQ"), called);
    }
}
