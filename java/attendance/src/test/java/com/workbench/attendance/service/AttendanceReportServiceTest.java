package com.workbench.attendance.service;

import static org.junit.Assert.assertEquals;

import com.workbench.attendance.model.AttendanceDay;
import com.workbench.attendance.model.Person;
import com.workbench.attendance.support.EveryStore;
import com.workbench.attendance.support.SampleData;
import java.util.ArrayList;
import java.util.List;
import org.junit.Test;

/** ATTRPT. Expected values worked out from qrpglesrc/ATTRPT.rpgle and ATTCNT.rpgle. */
public class AttendanceReportServiceTest extends EveryStore {
    private final List<AttendanceReport> printed = new ArrayList<>();
    private int counts;

    private AttendanceReport report(int from, int to) {
        return report(new DayCountService(db.days()), from, to);
    }

    private AttendanceReport report(DayCounter counter, int from, int to) {
        return new AttendanceReportService(db.people(), (employee, first, last) -> {
            counts++;
            return counter.count(employee, first, last);
        }, printed::add).run(from, to);
    }

    private static AttendanceReportLine line(Person person, int leave, int workFromHome, MonthDays... months) {
        return new AttendanceReportLine(person, new DayCounts(leave, workFromHome), List.of(months));
    }

    private static MonthDays month(int month, int leave, int workFromHome) {
        return new MonthDays(month, new DayCounts(leave, workFromHome));
    }

    /**
     * L12-L48. 1001: L in April and June, W in June = 2 and 1, months 202604 (1, 0) and 202606 (1, 1); May has
     * nothing and is left out (L34, L35). 1002 has only a type X: 0 and 0 without months. 1003 is not in ATEMP.
     * Totals: 2 people, 2 leave, 1 from home.
     */
    @Test
    public void everybodyIsPrintedByNumberWithOnlyTheMonthsThatHaveDays() {
        addPerson(1002);
        addPerson(1001);
        addDay(1001, 20260331, "L");
        addDay(1001, 20260430, "L");
        addDay(1001, 20260601, "L");
        addDay(1001, 20260602, "W");
        addDay(1002, 20260602, "X");
        addDay(1003, 20260602, "L");
        AttendanceReport report = report(FIRST_MONTH, LAST_MONTH);
        assertEquals(new AttendanceReport(202604, 202612, List.of(
                line(person(1001), 2, 1, month(202604, 1, 0), month(202606, 1, 1)), line(person(1002), 0, 0)),
                new AttendanceReportTotals(2, 2, 1)), report);
        assertEquals("printed once", List.of(report), printed);
    }

    /** L12, L15, L46: with nobody in ATEMP only the heading and a total line with zeros. */
    @Test
    public void withoutPeopleOnlyTheHeadingAndZeroTotalsArePrinted() {
        addDay(1001, 20260601, "L");
        assertEquals(new AttendanceReport(202604, 202612, List.of(), new AttendanceReportTotals(0, 0, 0)),
                report(202604, 202612));
        assertEquals(1, printed.size());
    }

    /** L5-L8, L29: the months are not checked. From after to: heading as given, everybody 0 and 0, no months. */
    @Test
    public void aReversedPeriodPrintsEverybodyWithZeros() {
        addPerson(1001);
        addDay(1001, 20260601, "L");
        assertEquals(new AttendanceReport(202612, 202604, List.of(line(person(1001), 0, 0)),
                new AttendanceReportTotals(1, 0, 0)), report(202612, 202604));
    }

    /** L15-L45 has no limit, unlike ATTINQ L78: person 501 is printed and counted. */
    @Test
    public void moreThan500PeopleAreAllPrinted() {
        for (int number = 1; number <= 501; number++) {
            addPerson(number);
        }
        addDay(501, 20260601, "W");
        AttendanceReport report = report(202606, 202606);
        assertEquals(501, report.lines().size());
        assertEquals(line(person(501), 0, 1, month(202606, 0, 1)), report.lines().get(500));
        assertEquals(new AttendanceReportTotals(501, 0, 1), report.totals());
    }

    /**
     * L42: 202612 + 1 is 202613, up to 202700 and 202701. Only 202612 and 202701 have days. ATTCNT is called once
     * for the whole period and once per number: 202701 - 202612 + 1 = 90, together 91.
     */
    @Test
    public void theMonthNumberGoesUpByOneAlsoAfterDecember() {
        addPerson(1001);
        addDay(1001, 20261231, "L");
        addDay(1001, 20270101, "W");
        assertEquals(List.of(line(person(1001), 1, 1, month(202612, 1, 0), month(202701, 0, 1))),
                report(202612, 202701).lines());
        assertEquals(91, counts);
    }

    /**
     * L23, L24: ADD to a 5,0 field without an error. 50,000 + 49,999 = 99,999 stays; with one more, 100,000 is
     * printed as 0. From home: 60,000 + 60,000 = 120,000 becomes 20,000.
     */
    @Test
    public void aTotalAbove99999LosesItsHighDigit() {
        addPerson(1);
        addPerson(2);
        DayCounter fits = (employee, from, to) -> new DayCounts(employee == 1 ? 50000 : 49999, 0);
        assertEquals(new AttendanceReportTotals(2, 99999, 0), report(fits, 202604, 202604).totals());
        DayCounter tooMany = (employee, from, to) -> new DayCounts(50000, 60000);
        assertEquals(new AttendanceReportTotals(2, 0, 20000), report(tooMany, 202604, 202604).totals());
    }

    /**
     * L19, L23 and L33: someone enters 1 June between the call for the whole period and the calls per month. The
     * line and the grand total say 0, the month says 1.
     */
    @Test
    public void aDayEnteredWhilePrintingShowsOnlyInTheMonth() {
        addPerson(1001);
        DayCountService real = new DayCountService(db.days());
        AttendanceReport report = report((employee, from, to) -> {
            DayCounts days = real.count(employee, from, to);
            if (from != to) {
                addDay(1001, 20260601, "L");
            }
            return days;
        }, 202604, 202612);
        assertEquals(List.of(line(person(1001), 0, 0, month(202606, 1, 0))), report.lines());
        assertEquals(new AttendanceReportTotals(1, 0, 0), report.totals());
    }

    /** L9-L11, L47: totals start at 0 again, and no table is changed. */
    @Test
    public void printingTwiceGivesTheSameReportAndChangesNothing() {
        SampleData.addTo(db);
        List<AttendanceDay> before = db.allDays();
        AttendanceReport first = report(FIRST_MONTH, LAST_MONTH);
        assertEquals(first, report(FIRST_MONTH, LAST_MONTH));
        assertEquals(2, printed.size());
        assertEquals(243, before.size());
        assertEquals(before, db.allDays());
    }

    /** One person of the expected report: leave and from-home days for the months 202604 to 202612. */
    private static AttendanceReportLine person(int number, String name, String department, int leave, int home,
            int... perMonth) {
        List<MonthDays> months = new ArrayList<>();
        for (int i = 0; i < 9; i++) {
            if (perMonth[2 * i] + perMonth[2 * i + 1] > 0) {
                months.add(month(202604 + i, perMonth[2 * i], perMonth[2 * i + 1]));
            }
        }
        return new AttendanceReportLine(new Person(number, name, department), new DayCounts(leave, home), months);
    }

    /**
     * The rows of ATTDATA.sql counted per person, month and type, without the Java. In each row: April L W, May L W,
     * up to December. Leave 9 + 13 + 8 + 11 + 6 + 13 + 6 + 12 + 8 + 10 = 96; from home 10 + 24 + 8 + 8 + 20 + 16 +
     * 14 + 6 + 21 + 20 = 147; 96 + 147 = 243 rows. scope.md, gap 10, reports the same totals from a run on an IBM i.
     */
    @Test
    public void theReportOfTheSampleData() {
        SampleData.addTo(db);
        AttendanceReport report = report(FIRST_MONTH, LAST_MONTH);
        List<AttendanceReportLine> expected = List.of(
                person(1001, "Asha Rao", "FIN", 9, 10, 3, 2, 1, 2, 0, 2, 0, 0, 2, 1, 0, 2, 2, 1, 1, 0, 0, 0),
                person(1002, "Ben Carter", "FIN", 13, 24, 2, 2, 3, 2, 1, 3, 2, 1, 2, 2, 0, 4, 3, 6, 0, 2, 0, 2),
                person(1003, "Chen Li", "HR", 8, 8, 0, 2, 3, 0, 0, 0, 1, 1, 1, 0, 1, 0, 1, 2, 0, 1, 1, 2),
                person(1004, "Divya Nair", "IT", 11, 8, 1, 1, 0, 1, 0, 1, 2, 0, 1, 2, 1, 1, 1, 0, 1, 2, 4, 0),
                person(1005, "Elena Rossi", "IT", 6, 20, 0, 2, 1, 1, 0, 3, 1, 2, 1, 3, 1, 1, 1, 1, 0, 1, 1, 6),
                person(1006, "Farid Khan", "IT", 13, 16, 1, 2, 1, 3, 0, 2, 0, 1, 2, 1, 1, 2, 2, 0, 3, 2, 3, 3),
                person(1007, "Grace Obi", "OPS", 6, 14, 0, 1, 2, 3, 0, 0, 0, 3, 2, 0, 1, 4, 0, 0, 1, 0, 0, 3),
                person(1008, "Hugo Martin", "OPS", 12, 6, 0, 0, 2, 0, 1, 0, 2, 1, 2, 0, 0, 1, 2, 2, 1, 2, 2, 0),
                person(1009, "Isha Patel", "SAL", 8, 21, 0, 3, 0, 2, 1, 4, 1, 1, 2, 2, 1, 3, 0, 0, 1, 5, 2, 1),
                person(1010, "Jon Berg", "SAL", 10, 20, 2, 2, 3, 5, 1, 1, 0, 0, 1, 1, 0, 3, 1, 3, 0, 4, 2, 1));
        for (int i = 0; i < expected.size(); i++) {
            assertEquals(expected.get(i), report.lines().get(i));
        }
        assertEquals(new AttendanceReport(202604, 202612, expected, new AttendanceReportTotals(10, 96, 147)), report);
    }
}
