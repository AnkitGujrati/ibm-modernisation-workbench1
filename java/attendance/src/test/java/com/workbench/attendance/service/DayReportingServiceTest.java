package com.workbench.attendance.service;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertThrows;

import com.workbench.attendance.model.AttendanceDay;
import com.workbench.attendance.model.AttendancePeriod;
import com.workbench.attendance.model.DayCount;
import com.workbench.attendance.model.FieldOverflowException;
import com.workbench.attendance.model.Person;
import com.workbench.attendance.repository.PersonRepository;
import com.workbench.attendance.support.EveryStore;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.stream.IntStream;
import org.junit.Test;

/**
 * Expected values read from ATTRPT and the approved changes of R04 and R05.
 *
 * <p>NOT COMPLETE, waits for the report layout: the page number (R01), the heading repeated on a full page (R06) and
 * the totals line without a page check (R07). The tests of these rules check only what exists.
 */
public class DayReportingServiceTest extends EveryStore {
    private final List<DayReport> printed = new ArrayList<>();

    private DayReport run(int from, int to) {
        return new DayReportingService(db.people(), new DayCounterService(db.days()), printed::add).run(from, to);
    }

    private static DayReportLine person(PersonLine person, MonthLine... months) {
        return new DayReportLine(person, List.of(months));
    }

    /**
     * R01 to R05. Anna: April 2 L, May 1 W, June 1 L = 3 L and 1 W. Ben has no days but is listed. Number 9 is not on
     * the list. Totals: 2 people, 3 L, 1 W.
     */
    @Test
    public void printsEveryoneWithTheirMonthsAndTheTotals() {
        db.add(BEN);
        db.add(ANNA);
        add(1, "L", 20260401, 20260402, 20260601);
        add(1, "W", 20260501);
        add(9, "L", 20260401);
        DayReport report = run(202604, 202612);
        assertEquals(new DayReport(202604, 202612, List.of(
                person(line(ANNA, 3, 1), month(202604, 2, 0), month(202605, 0, 1), month(202606, 1, 0)),
                person(line(BEN, 0, 0))), new DayTotals(3, 1)), report);
        assertEquals(2, report.numberOfPeople());
        assertEquals(List.of(report), printed);
    }

    /** R01: the heading takes the months as asked. R03, R05: only days inside them, here 1 L in May. */
    @Test
    public void theHeadingShowsTheMonthsAskedFor() {
        db.add(ANNA);
        add(1, "L", 20260430, 20260501, 20260601);
        assertEquals(new DayReport(202605, 202605, List.of(person(line(ANNA, 1, 0), month(202605, 1, 0))),
                new DayTotals(1, 0)), run(202605, 202605));
    }

    /** R01: no check of the months; from after to prints everyone with 0 and no month line. */
    @Test
    public void reversedMonthsPrintEveryoneWithZero() {
        db.add(ANNA);
        add(1, "L", 20260401);
        assertEquals(new DayReport(202612, 202604, List.of(person(line(ANNA, 0, 0))), new DayTotals(0, 0)),
                run(202612, 202604));
    }

    /** R02: an empty list still prints the heading and the totals with 0. */
    @Test
    public void nobodyOnTheListPrintsHeadingAndZeroTotals() {
        add(9, "L", 20260401);
        DayReport report = run(202604, 202612);
        assertEquals(new DayReport(202604, 202612, List.of(), new DayTotals(0, 0)), report);
        assertEquals(0, report.numberOfPeople());
        assertEquals(1, printed.size());
    }

    /** R02, L15: no limit in the RPG either. 501 people with 1 day each. */
    @Test
    public void moreThan500PeopleAreAllPrinted() {
        for (int number = 501; number >= 1; number--) {
            db.add(new Person(number, "P", "HR"));
            add(number, "W", 20260401);
        }
        DayReport report = run(202604, 202604);
        assertEquals(IntStream.rangeClosed(1, 501).boxed().toList(),
                report.lines().stream().map(l -> l.person().person().number()).toList());
        assertEquals(501, report.numberOfPeople());
        assertEquals(new DayTotals(0, 501), report.totals());
    }

    /**
     * R04: working days of each month of 2026, from April (starts on a Wednesday) on: 20 for four weeks plus the
     * working days among the last 2 or 3: 22, 21, 22, 23, 21, 22, 22, 21, 23. Together 197.
     */
    @Test
    public void everyMonthOfTheWholePeriod() {
        db.add(ANNA);
        entries(AttendancePeriod.DEFAULT)
                .enter(entry(1, 20260401, 20261231, "L", ""));
        assertEquals(List.of(person(line(ANNA, 197, 0), month(202604, 22, 0), month(202605, 21, 0),
                month(202606, 22, 0), month(202607, 23, 0), month(202608, 21, 0), month(202609, 22, 0),
                month(202610, 22, 0), month(202611, 21, 0), month(202612, 23, 0))), run(202604, 202612).lines());
    }

    /** R04, changed: 202612 is followed by 202701. November and February have no days and get no line. */
    @Test
    public void monthStepsFollowTheCalendar() {
        db.add(ANNA);
        add(1, "L", 20261231);
        add(1, "W", 20270101, 20270104);
        assertEquals(List.of(person(line(ANNA, 1, 2), month(202612, 1, 0), month(202701, 0, 2))),
                run(202611, 202702).lines());
    }

    /** R04, changed: exactly the calendar months are counted: once for the person, then four single months. */
    @Test
    public void onlyCalendarMonthsAreCounted() {
        db.add(ANNA);
        List<String> asked = new ArrayList<>();
        new DayReportingService(db.people(), (number, from, to) -> {
            asked.add(from + "-" + to);
            return new DayCount(0, 0);
        }, printed::add).run(202611, 202702);
        assertEquals(List.of("202611-202702", "202611-202611", "202612-202612", "202701-202701", "202702-202702"),
                asked);
    }

    /** R04, changed: 999999 + 1 no longer fits CURMON, which kept the RPG loop going; now it ends. */
    @Test(timeout = 10000)
    public void theLoopEndsAfterMonth999999() {
        db.add(ANNA);
        add(1, "L", 99991231);
        assertEquals(List.of(person(line(ANNA, 1, 0), month(999912, 1, 0))), run(999912, 999999).lines());
        assertEquals(List.of(person(line(ANNA, 0, 0))), run(999999, 999999).lines());
    }

    /** R05, changed: 60000 * 2 = 120000 and 99999 + 1 = 100000; the RPG would print 20000 and 00000 (TLEAV 5 0). */
    @Test
    public void totalsMayPass99999() {
        db.add(ANNA);
        db.add(BEN);
        DayReport report = new DayReportingService(db.people(),
                (number, from, to) -> number == 1 ? new DayCount(60000, 99999) : new DayCount(60000, 1),
                printed::add).run(202604, 202604);
        assertEquals(new DayTotals(120000, 100000), report.totals());
    }

    /** R05, changed: 100000 people; TPEOP 5 0 of the RPG would lose the 1. */
    @Test
    public void theNumberOfPeopleMayPass99999() {
        List<Person> many = IntStream.rangeClosed(1, 100000).mapToObj(n -> new Person(n, "P", "HR")).toList();
        PersonRepository people = new PersonRepository() {
            @Override public Optional<Person> find(int number) { return Optional.empty(); }

            @Override public List<Person> findAll() { return many; }
        };
        DayReport report = new DayReportingService(people, (number, from, to) -> new DayCount(1, 0), printed::add)
                .run(202604, 202604);
        assertEquals(100000, report.numberOfPeople());
        assertEquals(new DayTotals(100000, 0), report.totals());
    }

    /** R05, L23-L24: the total is taken from the call for the whole period, not from the month lines (0 here). */
    @Test
    public void totalsComeFromThePeriodNotFromTheMonths() {
        db.add(ANNA);
        DayReport report = new DayReportingService(db.people(),
                (number, from, to) -> from == to ? new DayCount(0, 0) : new DayCount(7, 8), printed::add)
                .run(202604, 202605);
        assertEquals(new DayTotals(7, 8), report.totals());
        assertEquals(List.of(), report.lines().get(0).months());
    }

    /**
     * R06, R07: NOT COMPLETE. Without pages the report goes to the printer once, whatever its length: 100 people with
     * a month line each are more lines than a page holds. Page overflow has no test, because there is no Java for it.
     */
    @Test
    public void aLongReportIsHandedToThePrinterOnceWithoutPages() {
        for (int number = 1; number <= 100; number++) {
            db.add(new Person(number, "P", "HR"));
            add(number, "L", 20260401);
        }
        run(202604, 202604);
        assertEquals(1, printed.size());
        assertEquals(100, printed.get(0).lines().size());
        assertEquals(new DayTotals(100, 0), printed.get(0).totals());
    }

    /** R08: a second run gives the same report and no table has changed. */
    @Test
    public void runningTwiceGivesTheSameAndChangesNothing() {
        db.add(ANNA);
        add(1, "L", 20260401);
        List<AttendanceDay> days = db.allDays();
        assertEquals(run(202604, 202612), run(202604, 202612));
        assertEquals(days, db.allDays());
        assertEquals(List.of(ANNA), db.allPeople());
    }

    /** L5-L6: PFROM and PTO 6 0. */
    @Test
    public void monthsThatDoNotFitAreRefused() {
        assertThrows(FieldOverflowException.class, () -> run(1000000, 1000000));
        assertThrows(FieldOverflowException.class, () -> run(202604, 1000000));
        assertEquals(List.of(), printed);
    }
}
