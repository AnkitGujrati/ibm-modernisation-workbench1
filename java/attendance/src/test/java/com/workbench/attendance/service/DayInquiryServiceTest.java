package com.workbench.attendance.service;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import com.workbench.attendance.model.AttendancePeriod;
import com.workbench.attendance.model.DayCount;
import com.workbench.attendance.model.Person;
import com.workbench.attendance.support.EveryStore;
import com.workbench.attendance.support.ScriptedUser;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.junit.Test;

/** Expected values read from ATTINQ and the approved changes of R01, R02, R03, R05 and R07. */
public class DayInquiryServiceTest extends EveryStore {
    private static final String MONTHS = "Months must be from 202604 to 202612";
    private static final Person CARA = new Person(3, "Cara", "OPS");

    private void addPeopleAndDays() {
        db.add(CARA);
        db.add(ANNA);
        db.add(BEN);
        add(1, "L", 20260401, 20260504);
        add(1, "W", 20260505);
        add(2, "W", 20261231);
        add(9, "L", 20260401); // not on the attendance list
    }

    private ScriptedUser run(AttendancePeriod period, ScriptedUser user) {
        inquiry(period).run(user);
        assertTrue("every answer was asked for", user.finished());
        return user;
    }

    private ScriptedUser run(ScriptedUser user) {
        return run(AttendancePeriod.DEFAULT, user);
    }

    private static List<Integer> months(PeopleList list) {
        return List.of(list.fromMonth(), list.toMonth());
    }

    /** R02 (L32-L33), R03 (number order, Cara without days), R04, R05: 2 + 0 + 0 = 2 leave, 1 + 1 + 0 = 2 at home. */
    @Test
    public void startsWithEveryoneAndTheWholePeriod() {
        addPeopleAndDays();
        ScriptedUser user = run(new ScriptedUser().leaveList());
        assertEquals(List.of(new PeopleList(202604, 202612,
                List.of(line(ANNA, 2, 1), line(BEN, 0, 1), line(CARA, 0, 0)), new DayTotals(2, 2), "")), user.lists);
    }

    /** R03, R05: no people, no lines, totals 0 and no message. The months can still be changed. */
    @Test
    public void anEmptyAttendanceListShowsNoLines() {
        add(9, "L", 20260401);
        ScriptedUser user = run(new ScriptedUser().list(202605, 202606).leaveList());
        assertEquals(List.of(new PeopleList(202604, 202612, List.of(), new DayTotals(0, 0), ""),
                new PeopleList(202605, 202606, List.of(), new DayTotals(0, 0), "")), user.lists);
    }

    /** R01, L47-L48: each limit and one step outside it; the months in use stay and the message goes away again. */
    @Test
    public void monthsOutsideThePeriodAreRefused() {
        addPeopleAndDays();
        ScriptedUser user = run(new ScriptedUser()
                .list(202605, 202606)
                .list(202603, 202612)
                .list(202604, 202613)
                .list(202606, 202605)
                .list(0, 0)
                .list(202604, 202612)
                .list(202604, 202604)
                .list(202612, 202612)
                .leaveList());
        assertEquals(List.of("", "", MONTHS, MONTHS, MONTHS, MONTHS, "", "", ""),
                user.lists.stream().map(PeopleList::message).toList());
        List<Integer> kept = List.of(202605, 202606);
        assertEquals(List.of(List.of(202604, 202612), kept, kept, kept, kept, kept, List.of(202604, 202612),
                List.of(202604, 202604), List.of(202612, 202612)),
                user.lists.stream().map(DayInquiryServiceTest::months).toList());
        // Anna in April: 1 leave. Ben in December: 1 at home.
        assertEquals(new DayTotals(1, 0), user.lists.get(7).totals());
        assertEquals(new DayTotals(0, 1), user.lists.get(8).totals());
    }

    /** R01, L48-L55: options typed together with wrong months are lost. */
    @Test
    public void optionsTypedWithWrongMonthsAreLost() {
        addPeopleAndDays();
        ScriptedUser user = run(new ScriptedUser().list(202604, 202701, 1).leaveList());
        assertEquals(List.of(), user.months);
        assertEquals(MONTHS, user.lists.get(1).message());
    }

    /** R01, R02, changed: the setting gives the start and the limits, also over a year end. */
    @Test
    public void thePeriodSettingMayCrossAYearEnd() {
        db.add(ANNA);
        add(1, "L", 20261031, 20261102, 20261231);
        add(1, "W", 20270101, 20270226, 20270301);
        ScriptedUser user = run(OVER_YEAR_END, new ScriptedUser()
                .list(202612, 202701)
                .list(202610, 202702)
                .list(202611, 202703)
                .leaveList());
        String message = "Months must be from 202611 to 202702";
        assertEquals(List.of(
                new PeopleList(202611, 202702, List.of(line(ANNA, 2, 2)), new DayTotals(2, 2), ""),
                new PeopleList(202612, 202701, List.of(line(ANNA, 1, 1)), new DayTotals(1, 1), ""),
                new PeopleList(202612, 202701, List.of(line(ANNA, 1, 1)), new DayTotals(1, 1), message),
                new PeopleList(202612, 202701, List.of(line(ANNA, 1, 1)), new DayTotals(1, 1), message)), user.lists);
    }

    /** R02, L56-L58: every Enter counts again, so an entry made in between is seen. */
    @Test
    public void everyEnterCountsAgain() {
        addPeopleAndDays();
        ScriptedUser user = run(new ScriptedUser()
                .meanwhile(() -> add(3, "L", 20260601)).list(202604, 202612)
                .leaveList());
        assertEquals(line(CARA, 0, 0), user.lists.get(0).lines().get(2));
        assertEquals(line(CARA, 1, 0), user.lists.get(1).lines().get(2));
        assertEquals(new DayTotals(3, 2), user.lists.get(1).totals());
    }

    /** R03, changed: the RPG stops after 500 (L27, L78); now 501 people are shown, in number order, and counted. */
    @Test
    public void moreThan500PeopleAreAllShown() {
        List<Integer> numbers = new ArrayList<>();
        for (int number = 501; number >= 1; number--) {
            db.add(new Person(number, "P" + number, "HR"));
            add(number, "L", 20260401);
            numbers.add(0, number);
        }
        ScriptedUser user = run(new ScriptedUser().list(202604, 202604, 501).monthsKey(ScreenKey.ENTER).leaveList());
        assertEquals(numbers, user.lists.get(0).lines().stream().map(l -> l.person().number()).toList());
        assertEquals(new DayTotals(501, 0), user.lists.get(0).totals());
        assertEquals(501, user.months.get(0).person().number());
    }

    /** R05, changed: 60000 + 60000 = 120000 and 99999 + 1 = 100000; TLEAV and TWFH of the RPG stop at 99999. */
    @Test
    public void totalsMayPass99999() {
        db.add(ANNA);
        db.add(BEN);
        ScriptedUser user = new ScriptedUser().leaveList();
        new DayInquiryService(db.people(),
                (number, from, to) -> number == 1 ? new DayCount(60000, 99999) : new DayCount(60000, 1),
                AttendancePeriod.DEFAULT).run(user);
        assertEquals(new DayTotals(120000, 100000), user.lists.get(0).totals());
    }

    /** R06, L97-L108 and R08: Anna and Cara in list order; Ben's other value is skipped; then a fresh list. */
    @Test
    public void option5OpensTheMonthsOfEveryChosenPerson() {
        addPeopleAndDays();
        ScriptedUser user = run(new ScriptedUser()
                .list(PeopleListInput.enter(202604, 202605, Map.of(3, "5", 2, "4", 1, "5")))
                .monthsKey(ScreenKey.ENTER)
                .monthsKey(ScreenKey.ENTER)
                .leaveList());
        // R02, L50-L54: the months typed together with option 5 are used at once.
        assertEquals(List.of(
                new PersonMonths(ANNA, List.of(month(202604, 1, 0), month(202605, 1, 1))),
                new PersonMonths(CARA, List.of(month(202604, 0, 0), month(202605, 0, 0)))), user.months);
        assertEquals(2, user.lists.size());
    }

    /** R06: no option, no months screen. */
    @Test
    public void withoutOption5NoMonthsAreShown() {
        addPeopleAndDays();
        assertEquals(List.of(), run(new ScriptedUser().list(202604, 202612).leaveList()).months);
    }

    /** R07, L119-L128: nine lines, 202604 to 202612; only April, May and December have days. */
    @Test
    public void everyMonthHasALineAlsoWithoutDays() {
        addPeopleAndDays();
        add(1, "L", 20261201);
        ScriptedUser user = run(new ScriptedUser().list(202604, 202612, 1).monthsKey(ScreenKey.ENTER).leaveList());
        assertEquals(List.of(new PersonMonths(ANNA, List.of(month(202604, 1, 0), month(202605, 1, 1),
                month(202606, 0, 0), month(202607, 0, 0), month(202608, 0, 0), month(202609, 0, 0),
                month(202610, 0, 0), month(202611, 0, 0), month(202612, 1, 0)))), user.months);
    }

    /**
     * R07, L119-L128, changed: after 202612 comes 202701, not 202613 to 202700. L121 counts one month at a time, so
     * the leave of 1 February is not in the January line: that shows 0 leave.
     */
    @Test
    public void monthStepsFollowTheCalendar() {
        db.add(ANNA);
        add(1, "L", 20261231);
        add(1, "W", 20270101);
        add(1, "L", 20270201);
        ScriptedUser user = run(OVER_YEAR_END,
                new ScriptedUser().list(202611, 202702, 1).monthsKey(ScreenKey.ENTER).leaveList());
        assertEquals(List.of(new PersonMonths(ANNA, List.of(month(202611, 0, 0), month(202612, 1, 0),
                month(202701, 0, 1), month(202702, 1, 0)))), user.months);
    }

    /** R08, L18 and L102: F12 is never tested, so it goes on to the next chosen person like Enter. */
    @Test
    public void f12OnTheMonthsScreenGoesOnToTheNextPerson() {
        addPeopleAndDays();
        ScriptedUser user = run(new ScriptedUser().list(202604, 202612, 1, 2)
                .monthsKey(ScreenKey.CANCEL).monthsKey(ScreenKey.CANCEL).leaveList());
        assertEquals(List.of(ANNA, BEN), user.months.stream().map(PersonMonths::person).toList());
        assertEquals(2, user.lists.size());
    }

    /** R09, L42-L44: F3 on the list shows nothing more. */
    @Test
    public void f3OnTheListEndsTheInquiry() {
        addPeopleAndDays();
        assertEquals(1, run(new ScriptedUser().leaveList()).lists.size());
    }

    /** R09, L102-L104 and L56: F3 on the months of Anna skips Ben and does not build the list again. */
    @Test
    public void f3OnTheMonthsScreenEndsTheInquiryToo() {
        addPeopleAndDays();
        ScriptedUser user = run(new ScriptedUser().list(202604, 202612, 1, 2).monthsKey(ScreenKey.EXIT));
        assertEquals(List.of(ANNA), user.months.stream().map(PersonMonths::person).toList());
        assertEquals(1, user.lists.size());
    }

    /** R10: F12 keeps the months in use, clears the message (L46) and reads no options. */
    @Test
    public void f12OnTheListOnlyRefreshes() {
        addPeopleAndDays();
        ScriptedUser user = run(new ScriptedUser()
                .list(202604, 202605)
                .list(202604, 202613)
                .meanwhile(() -> add(2, "L", 20260410))
                .list(new PeopleListInput(ScreenKey.CANCEL, 202606, 202606, Map.of(1, "5")))
                .leaveList());
        PeopleList refreshed = user.lists.get(3);
        assertEquals(List.of(202604, 202605), months(refreshed));
        assertEquals("", refreshed.message());
        assertEquals(line(BEN, 1, 0), refreshed.lines().get(1));
        assertEquals(List.of(), user.months);
    }

    /** R11, L80 and L121: saved after the list was built, so the list says 2 leave and the months 1 + 2 = 3. */
    @Test
    public void theMonthsAreCountedLaterThanTheList() {
        addPeopleAndDays();
        ScriptedUser user = run(new ScriptedUser()
                .meanwhile(() -> add(1, "L", 20260506)).list(202604, 202605, 1)
                .monthsKey(ScreenKey.ENTER)
                .leaveList());
        assertEquals(line(ANNA, 2, 1), user.lists.get(0).lines().get(0));
        assertEquals(List.of(month(202604, 1, 0), month(202605, 2, 1)), user.months.get(0).lines());
        assertEquals(line(ANNA, 3, 1), user.lists.get(1).lines().get(0));
    }
}
