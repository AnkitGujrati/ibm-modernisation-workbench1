package com.workbench.attendance.service;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import com.workbench.attendance.model.FieldOverflowException;
import com.workbench.attendance.model.Person;
import com.workbench.attendance.support.EveryStore;
import com.workbench.attendance.support.ScriptedScreens;
import java.util.List;
import org.junit.Test;

/** ATTINQ. Expected values worked out from qrpglesrc/ATTINQ.rpgle. */
public class DayInquiryServiceTest extends EveryStore {
    private static final String WRONG = "Months must be from 202604 to 202612";
    private static final ScreenKey ENTER = ScreenKey.ENTER;
    private static final ScreenKey F3 = ScreenKey.EXIT;
    private static final ScreenKey F12 = ScreenKey.CANCEL;

    private int counts;

    private DayInquiryService service(DayInquiryScreens screens) {
        DayCountService real = new DayCountService(db.days());
        return new DayInquiryService(db.people(), (employee, from, to) -> {
            counts++;
            return real.count(employee, from, to);
        }, screens);
    }

    private ScriptedScreens run(ScriptedScreens user) {
        service(user).run();
        assertTrue("every screen was shown", user.finished());
        return user;
    }

    private static PersonDays line(int number, int leave, int workFromHome) {
        return new PersonDays(person(number), new DayCounts(leave, workFromHome));
    }

    private static MonthDays month(int month, int leave, int workFromHome) {
        return new MonthDays(month, new DayCounts(leave, workFromHome));
    }

    private void threePeople() {
        addPerson(1003);
        addPerson(1001);
        addPerson(1002);
        addDay(1001, 20260401, "L");
        addDay(1001, 20261231, "W");
        addDay(1002, 20260615, "W");
        addDay(1003, 20260615, "L");
        addDay(1003, 20260616, "L");
        addDay(1003, 20260703, "W");
    }

    /**
     * L32, L33, L38: the list for 202604 to 202612 is there on the first screen, in order of number, and
     * L76-L92 leave out 9999, who is not in ATEMP. Totals: 1 + 0 + 2 = 3 leave, 1 + 1 + 1 = 3 from home.
     */
    @Test
    public void theFirstScreenShowsEverybodyForTheWholePeriod() {
        threePeople();
        addPerson(1004);
        addDay(9999, 20260601, "L");
        addDay(1001, 20260331, "L");
        addDay(1001, 20270101, "L");
        ScriptedScreens user = run(new ScriptedScreens().people(F3, 0, 0));
        assertEquals(List.of(new PeopleOverview(202604, 202612,
                List.of(line(1001, 1, 1), line(1002, 0, 1), line(1003, 2, 1), line(1004, 0, 0)),
                new DayCounts(3, 3))), user.overviews);
        assertEquals(List.of(""), user.inquiryMessages);
    }

    /** L47-L51: each outer limit and one month beside it. The accepted months are used and shown again (L73, L74). */
    @Test
    public void onlyMonthsFromAprilToDecemberInTheRightOrderAreAccepted() {
        threePeople();
        ScriptedScreens user = run(new ScriptedScreens().people(ENTER, 202606, 202607).people(ENTER, 202603, 202612)
                .people(ENTER, 202604, 202613).people(ENTER, 202608, 202607).people(ENTER, 0, 202612)
                .people(ENTER, 202604, 202701).people(ENTER, 202613, 202612).people(ENTER, 202604, 202604)
                .people(ENTER, 202612, 202612).people(F3, 0, 0));
        assertEquals(List.of("", "", WRONG, WRONG, WRONG, WRONG, WRONG, WRONG, "", ""), user.inquiryMessages);
        PeopleOverview june = new PeopleOverview(202606, 202607,
                List.of(line(1001, 0, 0), line(1002, 0, 1), line(1003, 2, 1)), new DayCounts(2, 2));
        for (int i = 1; i <= 7; i++) {
            assertEquals("the last valid months stay, screen " + i, june, user.overviews.get(i));
        }
        assertEquals(new PeopleOverview(202604, 202604, List.of(line(1001, 1, 0), line(1002, 0, 0),
                line(1003, 0, 0)), new DayCounts(1, 0)), user.overviews.get(8));
        assertEquals(new PeopleOverview(202612, 202612, List.of(line(1001, 0, 1), line(1002, 0, 0),
                line(1003, 0, 0)), new DayCounts(0, 1)), user.overviews.get(9));
    }

    /** L47-L55: handleOptions stands in the ELSE branch, so options are not handled after a month mistake. */
    @Test
    public void optionsAreIgnoredWhenTheMonthsAreWrong() {
        threePeople();
        ScriptedScreens user = run(new ScriptedScreens().people(ENTER, 202608, 202607, 1001).people(F3, 0, 0));
        assertEquals(List.of(), user.months);
        assertEquals(List.of("", WRONG), user.inquiryMessages);
    }

    /** L32, L33 and L61: the period of the last time is not remembered. */
    @Test
    public void theNextStartShowsTheWholePeriodAgain() {
        threePeople();
        ScriptedScreens user = new ScriptedScreens().people(ENTER, 202606, 202606).people(F3, 0, 0).people(F3, 0, 0);
        DayInquiryService service = service(user);
        service.run();
        service.run();
        assertEquals(202606, user.overviews.get(1).fromMonth());
        assertEquals(202604, user.overviews.get(2).fromMonth());
        assertEquals(202612, user.overviews.get(2).toMonth());
    }

    /** L56-L58: loadPeople after Enter, also after a month mistake, so a day entered in the meantime appears. */
    @Test
    public void theListIsCountedAgainAfterEveryEnter() {
        addPerson(1001);
        ScriptedScreens user = run(new ScriptedScreens()
                .people(ENTER, 202604, 202612).meanwhile(() -> addDay(1001, 20260601, "L"))
                .people(ENTER, 202612, 202604).meanwhile(() -> addDay(1001, 20260602, "L"))
                .people(F3, 0, 0));
        assertEquals(List.of(new DayCounts(0, 0), new DayCounts(1, 0), new DayCounts(2, 0)),
                user.overviews.stream().map(PeopleOverview::totals).toList());
    }

    /** L18 is never tested, so F12 goes on as Enter; as a CA key it sends no months and no options. */
    @Test
    public void f12OnThePeopleScreenOnlyRefreshes() {
        threePeople();
        ScriptedScreens user = run(new ScriptedScreens().people(ENTER, 202606, 202606)
                .people(F12, 202612, 202604, 1001).meanwhile(() -> addDay(1001, 20260601, "W")).people(F3, 0, 0));
        assertEquals(List.of("", "", ""), user.inquiryMessages);
        assertEquals(List.of(), user.months);
        assertEquals(new PeopleOverview(202606, 202606, List.of(line(1001, 0, 1), line(1002, 0, 1),
                line(1003, 2, 0)), new DayCounts(2, 2)), user.overviews.get(2));
    }

    private void people(int howMany) {
        for (int number = 1; number <= howMany; number++) {
            addPerson(number);
        }
    }

    /** L78: rrn < 500 lets the 500th person in and not the 501st; 2 of the 3 leave days belong to persons 1 and 500. */
    @Test
    public void theListAndItsTotalsStopAfter500People() {
        people(500);
        addDay(1, 20260601, "L");
        addDay(500, 20260601, "L");
        PeopleOverview exact = service(new ScriptedScreens()).overview(202604, 202612);
        assertEquals(500, exact.people().size());
        assertEquals(line(500, 1, 0), exact.people().get(499));
        assertEquals(new DayCounts(2, 0), exact.totals());

        addPerson(501);
        addDay(501, 20260601, "L");
        assertEquals(exact, service(new ScriptedScreens()).overview(202604, 202612));
    }

    /**
     * L89, L90: TLEAV and TWFH are 5,0 in free format. 499 * 200 + 199 = 99,999 fits; 500 * 200 = 100,000 stops the
     * program.
     */
    @Test
    public void aTotalAbove99999StopsTheInquiry() {
        people(500);
        DayCounter fits = (employee, from, to) -> new DayCounts(employee == 1 ? 199 : 200, 0);
        assertEquals(new DayCounts(99999, 0), new DayInquiryService(db.people(), fits, new ScriptedScreens())
                .overview(202604, 202612).totals());
        DayCounter leave = (employee, from, to) -> new DayCounts(200, 0);
        assertThrows(FieldOverflowException.class,
                () -> new DayInquiryService(db.people(), leave, new ScriptedScreens()).run());
        DayCounter home = (employee, from, to) -> new DayCounts(0, 200);
        assertThrows(FieldOverflowException.class,
                () -> new DayInquiryService(db.people(), home, new ScriptedScreens()).run());
    }

    /** L70-L72, L94, L52: no lines, totals 0, options not read and no message. */
    @Test
    public void withoutPeopleTheListIsEmptyAndTheTotalsAreZero() {
        addDay(1001, 20260601, "L");
        ScriptedScreens user = run(new ScriptedScreens().people(ENTER, 202605, 202606).people(F3, 0, 0));
        assertEquals(List.of(new PeopleOverview(202604, 202612, List.of(), new DayCounts(0, 0)),
                new PeopleOverview(202605, 202606, List.of(), new DayCounts(0, 0))), user.overviews);
        assertEquals(List.of("", ""), user.inquiryMessages);
    }

    /**
     * L98-L107: 1003 and 1001 are chosen; READC gives them in list order, 1001 first. L118 takes the person of the
     * line, so 1002 is not shown. L119-L128: the new months June and July, one line each, also with 0 and 0.
     */
    @Test
    public void severalChosenPeopleAreShownInListOrderWithTheNewMonths() {
        threePeople();
        ScriptedScreens user = run(new ScriptedScreens().people(ENTER, 202606, 202607, 1003, 1001)
                .monthsKey(ENTER).monthsKey(F12).people(F3, 0, 0));
        assertEquals(List.of(
                new PersonMonths(person(1001), List.of(month(202606, 0, 0), month(202607, 0, 0))),
                new PersonMonths(person(1003), List.of(month(202606, 2, 0), month(202607, 0, 1)))), user.months);
        assertEquals("the list came back after the last person", 2, user.overviews.size());
    }

    /** L119-L128: 202604 to 202612 are nine lines, and one month is one line. */
    @Test
    public void theMonthsScreenHasALineForEveryMonth() {
        threePeople();
        ScriptedScreens user = run(new ScriptedScreens().people(ENTER, 202604, 202612, 1001).monthsKey(ENTER)
                .people(ENTER, 202612, 202612, 1001).monthsKey(ENTER).people(F3, 0, 0));
        assertEquals(List.of(month(202604, 1, 0), month(202605, 0, 0), month(202606, 0, 0), month(202607, 0, 0),
                month(202608, 0, 0), month(202609, 0, 0), month(202610, 0, 0), month(202611, 0, 0),
                month(202612, 0, 1)), user.months.get(0).months());
        assertEquals(List.of(month(202612, 0, 1)), user.months.get(1).months());
    }

    /** L132, L102, L106: F12 is not tested, so after 1001 and 1002 the third person follows. */
    @Test
    public void f12OnTheMonthsScreenGoesOnToTheNextPerson() {
        threePeople();
        ScriptedScreens user = run(new ScriptedScreens().people(ENTER, 202604, 202612, 1001, 1002, 1003)
                .monthsKey(F12).monthsKey(F12).monthsKey(F12).people(F3, 0, 0));
        assertEquals(List.of(1001, 1002, 1003), user.months.stream().map(m -> m.person().number()).toList());
        assertEquals(2, user.overviews.size());
    }

    /**
     * L102-L104, L56-L59: F3 at the second of three people skips the third and does not reload the list. Counts:
     * 3 people for the first list and 9 months for each of the 2 people shown = 21.
     */
    @Test
    public void f3OnTheMonthsScreenLeavesTheInquiryAtOnce() {
        threePeople();
        ScriptedScreens user = run(new ScriptedScreens().people(ENTER, 202604, 202612, 1001, 1002, 1003)
                .monthsKey(ENTER).monthsKey(F3));
        assertEquals(List.of(1001, 1002), user.months.stream().map(m -> m.person().number()).toList());
        assertEquals(1, user.overviews.size());
        assertEquals(3 + 2 * 9, counts);
    }

    /** L83-L85, L118: choosing 1003 shows number and name of 1003, not of the last or first person read. */
    @Test
    public void theHeadingShowsThePersonOfTheChosenLine() {
        db.add(new Person(1003, "Chen Li", "HR"));
        db.add(new Person(1001, "Asha Rao", "FIN"));
        db.add(new Person(1010, "Jon Berg", "SAL"));
        addDay(1003, 20260601, "L");
        ScriptedScreens user = run(new ScriptedScreens().people(ENTER, 202606, 202606, 1003).monthsKey(ENTER)
                .people(F3, 0, 0));
        assertEquals(List.of(new PersonMonths(new Person(1003, "Chen Li", "HR"), List.of(month(202606, 1, 0)))),
                user.months);
    }
}
