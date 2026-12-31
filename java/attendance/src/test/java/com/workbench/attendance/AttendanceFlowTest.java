package com.workbench.attendance;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import com.workbench.attendance.model.AttendanceDay;
import com.workbench.attendance.repository.AttendanceDayRepository;
import com.workbench.attendance.service.AttendanceMenuService;
import com.workbench.attendance.service.AttendanceReport;
import com.workbench.attendance.service.AttendanceReportLine;
import com.workbench.attendance.service.AttendanceReportService;
import com.workbench.attendance.service.AttendanceReportTotals;
import com.workbench.attendance.service.DayCountService;
import com.workbench.attendance.service.DayCounts;
import com.workbench.attendance.service.DayEntryResult;
import com.workbench.attendance.service.DayEntryService;
import com.workbench.attendance.service.DayInquiryService;
import com.workbench.attendance.service.MonthDays;
import com.workbench.attendance.service.PeopleOverview;
import com.workbench.attendance.service.PersonDays;
import com.workbench.attendance.service.PersonMonths;
import com.workbench.attendance.service.ScreenKey;
import com.workbench.attendance.support.EveryStore;
import com.workbench.attendance.support.InjectedFailure;
import com.workbench.attendance.support.InjectedFailure.Moment;
import com.workbench.attendance.support.SampleData;
import com.workbench.attendance.support.ScriptedScreens;
import java.util.ArrayList;
import java.util.List;
import org.junit.Test;

/** The whole set from the menu: entry, overview and report on the same tables. */
public class AttendanceFlowTest extends EveryStore {
    private final List<AttendanceReport> printed = new ArrayList<>();

    private void useMenu(AttendanceDayRepository days, ScriptedScreens user) {
        DayCountService counter = new DayCountService(days);
        new AttendanceMenuService(new DayEntryService(db.people(), days, db.unitOfWork(), user),
                new DayInquiryService(db.people(), counter, user),
                new AttendanceReportService(db.people(), counter, printed::add), user).run();
    }

    private static MonthDays month(int month, int leave, int home) {
        return new MonthDays(month, new DayCounts(leave, home));
    }

    /**
     * Before: 1001 has W on Tuesday 7 April and L on Thursday 9 April; 1002 has W on Monday 1 June.
     * Entry 1, 1001 L Friday 3 to Tuesday 7 April: 3 and 6 are new, 7 is replaced, 4 and 5 are the weekend: 3 saved.
     * Entry 2, 1001 D 6 to 10 April: 6, 7 and 9 exist: 3 deleted. Entry 3, 1002 W Friday 29 May to 1 June: 29 is new,
     * 1 June replaced: 2 saved. Entry 4, unknown 1009. Left: 1001 L 3 April; 1002 W 29 May and W 1 June.
     */
    @Test
    public void fromEntryToOverviewAndReport() {
        addPerson(1001);
        addPerson(1002);
        db.add(day(1001, 20260407, "W", "OLD"));
        db.add(day(1001, 20260409, "L", "OLD"));
        db.add(day(1002, 20260601, "W", "OLD"));
        ScriptedScreens user = new ScriptedScreens()
                .option(1).entry(1001, 20260403, 20260407, "L", "FAMILY").entry(1001, 20260406, 20260410, "D", "")
                .entry(1002, 20260529, 20260601, "W", "HOME").entry(1009, 20260529, 20260601, "W", "HOME")
                .leaveEntry(1001, 20260406, 20260406, "L")
                .option(2).people(ScreenKey.ENTER, 202605, 202606, 1002).monthsKey(ScreenKey.CANCEL)
                .people(ScreenKey.EXIT, 0, 0)
                .option(3).leaveMenu();
        useMenu(db.days(), user);
        assertTrue(user.finished());

        assertEquals(List.of("", "3 days saved", "3 days deleted", "2 days saved", "Employee not found"),
                user.entryResults.stream().map(DayEntryResult::message).toList());
        assertEquals(List.of(day(1001, 20260403, "L", "FAMILY"), day(1002, 20260529, "W", "HOME"),
                day(1002, 20260601, "W", "HOME")), db.allDays());
        assertEquals(List.of(
                new PeopleOverview(202604, 202612, List.of(new PersonDays(person(1001), new DayCounts(1, 0)),
                        new PersonDays(person(1002), new DayCounts(0, 2))), new DayCounts(1, 2)),
                new PeopleOverview(202605, 202606, List.of(new PersonDays(person(1001), new DayCounts(0, 0)),
                        new PersonDays(person(1002), new DayCounts(0, 2))), new DayCounts(0, 2))), user.overviews);
        assertEquals(List.of(new PersonMonths(person(1002), List.of(month(202605, 0, 1), month(202606, 0, 1)))),
                user.months);
        assertEquals(List.of(new AttendanceReport(202604, 202612, List.of(
                new AttendanceReportLine(person(1001), new DayCounts(1, 0), List.of(month(202604, 1, 0))),
                new AttendanceReportLine(person(1002), new DayCounts(0, 2),
                        List.of(month(202605, 0, 1), month(202606, 0, 1)))),
                new AttendanceReportTotals(2, 1, 2))), printed);
        assertEquals(List.of("0|", "1|", "2|", "3|Report printed"), user.menus);
    }

    /**
     * ATTENT-R14 is kept, so an entry is not all or nothing. On the sample data 1001 L for 14 to 17 April (Tuesday
     * to Friday) stops at Thursday 16: 14 (was W, "Work from home") is replaced and 15 is new; 16 is missing and 17
     * keeps the reason Family. Every other row is as before. 243 + 1 = 244 rows, leave 96 + 2 = 98, from home
     * 147 - 1 = 146. After entering it again: 16 is new and 17 replaced, 245 rows and leave 99.
     */
    @Test
    public void aStopHalfwayKeepsTheDaysBeforeAndTheSameEntryCompletesIt() {
        SampleData.addTo(db);
        List<AttendanceDay> expected = new ArrayList<>(db.allDays());
        expected.set(0, day(1001, 20260414, "L", "TRIP"));
        expected.add(1, day(1001, 20260415, "L", "TRIP"));
        AttendanceDayRepository failing = InjectedFailure.on(20260416, Moment.BEFORE_THE_WRITE, db.days());
        assertThrows(InjectedFailure.class, () -> useMenu(failing,
                new ScriptedScreens().option(1).entry(1001, 20260414, 20260417, "L", "TRIP")));
        assertEquals(expected, db.allDays());
        assertEquals(day(1001, 20260417, "L", "Family"), db.allDays().get(2));
        assertTotals(98, 146);

        expected.add(2, day(1001, 20260416, "L", "TRIP"));
        expected.set(3, day(1001, 20260417, "L", "TRIP"));
        ScriptedScreens again = new ScriptedScreens().option(1).entry(1001, 20260414, 20260417, "L", "TRIP")
                .leaveEntry(0, 0, 0, "").leaveMenu();
        useMenu(db.days(), again);
        assertEquals("4 days saved", again.entryResults.get(1).message());
        assertEquals(expected, db.allDays());
        assertEquals(245, expected.size());
        assertTotals(99, 146);
    }

    private void assertTotals(int leave, int home) {
        printed.clear();
        useMenu(db.days(), new ScriptedScreens().option(3).leaveMenu());
        assertEquals(new AttendanceReportTotals(10, leave, home), printed.get(0).totals());
    }
}
