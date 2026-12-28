package com.workbench.attendance;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import com.workbench.attendance.model.AttendanceDay;
import com.workbench.attendance.model.AttendancePeriod;
import com.workbench.attendance.model.Person;
import com.workbench.attendance.repository.AttendanceDayRepository;
import com.workbench.attendance.repository.RowInUseException;
import com.workbench.attendance.service.AttendanceMenuService;
import com.workbench.attendance.service.DayCounterService;
import com.workbench.attendance.service.DayEntryResult;
import com.workbench.attendance.service.DayReport;
import com.workbench.attendance.service.DayReportLine;
import com.workbench.attendance.service.DayReportingService;
import com.workbench.attendance.service.DayTotals;
import com.workbench.attendance.service.MonthLine;
import com.workbench.attendance.service.PeopleList;
import com.workbench.attendance.service.PersonLine;
import com.workbench.attendance.service.PersonMonths;
import com.workbench.attendance.service.ScreenKey;
import com.workbench.attendance.support.EveryStore;
import com.workbench.attendance.support.FailingDays;
import com.workbench.attendance.support.FailingDays.InjectedFailure;
import com.workbench.attendance.support.FailingDays.Moment;
import com.workbench.attendance.support.ScriptedUser;
import java.util.ArrayList;
import java.util.List;
import org.junit.Before;
import org.junit.Test;

/** The whole set through the menu: ATTMNU, ATTENT, ATTINQ with ATTCNT, ATTRPT with ATTCNT. */
public class AttendanceFlowTest extends EveryStore {
    private static final Person CARA = new Person(3, "Cara", "OPS");

    private final List<DayReport> printed = new ArrayList<>();

    @Before
    public void fillTables() {
        db.add(ANNA);
        db.add(BEN);
        db.add(CARA);
        db.add(day(2, 20261231, "L", "OLD"));
        db.add(day(2, 20270101, "L", "OLD"));
    }

    private void menu(AttendancePeriod period, AttendanceDayRepository days, ScriptedUser user) {
        new AttendanceMenuService(entries(period, days), inquiry(period),
                new DayReportingService(db.people(), new DayCounterService(db.days()), printed::add), period).run(user);
    }

    private static DayReportLine printedLine(PersonLine person, MonthLine... months) {
        return new DayReportLine(person, List.of(months));
    }

    /**
     * Period November 2026 to February 2027. 31 December 2026 is a Thursday, 1 January a Friday, 4 January a Monday.
     * Anna: 30 December to 5 January, L: 30, 31, 1, 4, 5 = 5 rows; then 1 to 4 January becomes W: 2 rows.
     *       Left: L on 30, 31 December and 5 January; W on 1 and 4 January.
     * Ben: 31 December deleted, 1 January stays: L.
     * Totals: L 3 + 1 = 4, W 2, 3 people.
     */
    @Test
    public void fromEntryToReportOverAYearEnd() {
        ScriptedUser user = new ScriptedUser()
                .option(1)
                .days(entry(1, 20261230, 20270105, "L", "Trip"))
                .days(entry(1, 20270101, 20270104, "W", ""))
                .days(entry(2, 20261231, 20261231, "D", ""))
                .days(entry(3, 20270226, 20270301, "L", ""))
                .leaveEntry()
                .option(2)
                .list(202612, 202701, 1)
                .monthsKey(ScreenKey.ENTER)
                .leaveList()
                .option(3)
                .option(0)
                .leaveMenu();
        menu(OVER_YEAR_END, db.days(), user);

        assertTrue(user.finished());
        assertEquals(List.of("", "", "", "Report printed", "Choose an option from the list"), user.menuMessages);
        assertEquals(List.of("", "5 days saved", "2 days saved", "1 days deleted",
                "Dates must be from 20261101 to 20270228"),
                user.entryScreens.stream().map(DayEntryResult::message).toList());

        assertEquals(List.of(day(1, 20261230, "L", "TRIP"), day(1, 20261231, "L", "TRIP"), day(1, 20270101, "W", ""),
                day(1, 20270104, "W", ""), day(1, 20270105, "L", "TRIP"), day(2, 20270101, "L", "OLD")),
                db.allDays());
        assertEquals(List.of(ANNA, BEN, CARA), db.allPeople());

        List<PersonLine> lines = List.of(line(ANNA, 3, 2), line(BEN, 1, 0), line(CARA, 0, 0));
        assertEquals(List.of(new PeopleList(202611, 202702, lines, new DayTotals(4, 2), ""),
                new PeopleList(202612, 202701, lines, new DayTotals(4, 2), "")), user.lists);
        assertEquals(List.of(new PersonMonths(ANNA, List.of(month(202612, 2, 0), month(202701, 1, 2)))), user.months);

        assertEquals(List.of(new DayReport(202611, 202702, List.of(
                printedLine(line(ANNA, 3, 2), month(202612, 2, 0), month(202701, 1, 2)),
                printedLine(line(BEN, 1, 0), month(202701, 1, 0)),
                printedLine(line(CARA, 0, 0))), new DayTotals(4, 2))), printed);
        assertEquals(3, printed.get(0).numberOfPeople());
    }

    /** LR ends ATTENT (L34) and ATTINQ (L61), so when the menu opens them again nothing is remembered. */
    @Test
    public void aProgramOpenedAgainStartsFresh() {
        ScriptedUser user = new ScriptedUser()
                .option(1).days(entry(1, 20260401, 20260401, "L", "TRIP")).leaveEntry()
                .option(1).leaveEntry()
                .option(2).list(202604, 202604).leaveList()
                .option(2).leaveList()
                .leaveMenu();
        menu(AttendancePeriod.DEFAULT, db.days(), user);
        assertEquals(DayEntryResult.START, user.entryScreens.get(2));
        assertEquals(List.of(202612, 202604, 202612), user.lists.stream().map(PeopleList::toMonth).toList());
    }

    /**
     * ATTENT-R15, changed. The first entry (Wed 1 and Thu 2 April) is saved. The second one, 1 to 7 April, stops at the
     * fourth of its five days, Monday 6 April, after two changed rows and one new row: none of the three may stay.
     */
    @Test
    public void anEntryThatStopsHalfwayLeavesNothingHalfDone() {
        List<AttendanceDay> before = List.of(day(1, 20260401, "L", "ONE"), day(1, 20260402, "L", "ONE"),
                day(2, 20261231, "L", "OLD"), day(2, 20270101, "L", "OLD"));
        InjectedFailure failure = new InjectedFailure();
        ScriptedUser user = new ScriptedUser()
                .option(1)
                .days(entry(1, 20260401, 20260402, "L", "ONE"))
                .days(entry(1, 20260401, 20260407, "W", "TWO"));
        FailingDays broken = new FailingDays(db.days(), 20260406, Moment.AFTER_THE_WRITE, failure);
        assertSame(failure, assertThrows(InjectedFailure.class, () -> menu(AttendancePeriod.DEFAULT, broken, user)));
        assertEquals(before, db.allDays());

        // The same with a day in use: a message instead of an error, and the report shows only the first entry.
        ScriptedUser again = new ScriptedUser()
                .option(1)
                .days(entry(1, 20260401, 20260407, "W", "TWO"))
                .leaveEntry()
                .option(3)
                .leaveMenu();
        menu(AttendancePeriod.DEFAULT,
                new FailingDays(db.days(), 20260406, Moment.BEFORE_THE_WRITE, new RowInUseException("used")), again);
        assertEquals("Nothing saved, days in use. Try again", again.entryScreens.get(1).message());
        assertEquals(before, db.allDays());
        // Anna 2 L in April. Ben 1 L in December; 1 January 2027 is outside. Totals 3 L.
        assertEquals(List.of(new DayReport(202604, 202612, List.of(printedLine(line(ANNA, 2, 0), month(202604, 2, 0)),
                printedLine(line(BEN, 1, 0), month(202612, 1, 0)), printedLine(line(CARA, 0, 0))),
                new DayTotals(3, 0))), printed);
    }
}
