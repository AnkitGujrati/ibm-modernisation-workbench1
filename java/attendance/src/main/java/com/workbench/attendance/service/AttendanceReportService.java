package com.workbench.attendance.service;

import com.workbench.attendance.model.FieldLimits;
import com.workbench.attendance.model.Person;
import com.workbench.attendance.repository.PersonRepository;
import java.util.ArrayList;
import java.util.List;

public class AttendanceReportService implements AttendanceReporter {
    private final PersonRepository people;
    private final DayCounter dayCounter;
    private final AttendanceReportPrinter printer;

    public AttendanceReportService(PersonRepository people, DayCounter dayCounter, AttendanceReportPrinter printer) {
        this.people = people;
        this.dayCounter = dayCounter;
        this.printer = printer;
    }

    @Override
    public AttendanceReport run(int fromMonth, int toMonth) {
        FieldLimits.number(fromMonth, 6, "PFROM");
        FieldLimits.number(toMonth, 6, "PTO");
        // ATTRPT-R02: everybody by number, without a limit and also without any days.
        List<AttendanceReportLine> lines =
                people.findAll().stream().map(person -> line(person, fromMonth, toMonth)).toList();
        // ATTRPT-R04, ATTRPT-R09: the totals start at zero in every run and add up the whole period.
        AttendanceReportTotals totals = AttendanceReportTotals.ZERO;
        for (AttendanceReportLine line : lines) {
            totals = totals.plusLosingHighDigits(line.days());
        }
        // ATTRPT-R01: the months are not checked, and are passed on for the heading.
        AttendanceReport report = new AttendanceReport(fromMonth, toMonth, lines, totals);
        printer.print(report);
        return report;
    }

    private AttendanceReportLine line(Person person, int fromMonth, int toMonth) {
        // ATTRPT-R03: the days of the whole period.
        // ATTRPT-R07: counted apart from the months, so both can differ if days are entered in between.
        DayCounts wholePeriod = dayCounter.count(person.number(), fromMonth, toMonth);
        return new AttendanceReportLine(person, wholePeriod, monthsWithDays(person, fromMonth, toMonth));
    }

    private List<MonthDays> monthsWithDays(Person person, int fromMonth, int toMonth) {
        List<MonthDays> months = new ArrayList<>();
        // ATTRPT-R06: steps by adding one, so after 202612 come 202613 and so on, which have no days.
        for (int month = fromMonth; month <= toMonth; month++) {
            DayCounts days = dayCounter.count(person.number(), month, month);
            // ATTRPT-R05: a month without days is left out.
            if (!days.isEmpty()) {
                months.add(new MonthDays(month, days));
            }
        }
        return months;
    }
}
