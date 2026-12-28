package com.workbench.attendance.service;

import com.workbench.attendance.model.DayCount;
import com.workbench.attendance.model.FieldLimits;
import com.workbench.attendance.model.NumericMonth;
import com.workbench.attendance.model.Person;
import com.workbench.attendance.repository.PersonRepository;
import java.util.ArrayList;
import java.util.List;

public class DayReportingService implements DayReporting {
    private final PersonRepository people;
    private final DayCounter dayCounter;
    private final DayReportPrinter printer;

    public DayReportingService(PersonRepository people, DayCounter dayCounter, DayReportPrinter printer) {
        this.people = people;
        this.dayCounter = dayCounter;
        this.printer = printer;
    }

    @Override
    public DayReport run(int fromMonth, int toMonth) {
        FieldLimits.number(fromMonth, 6, "PFROM");
        FieldLimits.number(toMonth, 6, "PTO");
        // ATTRPT-R02: everyone in number order, also people without days.
        // ATTRPT-R08: only reads; each count is a separate read without a common snapshot.
        List<DayReportLine> lines = people.findAll().stream()
                .map(person -> line(person, fromMonth, toMonth))
                .toList();
        // ATTRPT-R05 (changed): totals of the whole period, not of the month lines, and they may pass 99999.
        DayTotals totals = DayTotals.of(lines.stream().map(DayReportLine::person).toList());
        // ATTRPT-R01: the heading shows the months as they were asked for. Page number: see DayReportPrinter.
        DayReport report = new DayReport(fromMonth, toMonth, lines, totals);
        printer.print(report);
        return report;
    }

    private DayReportLine line(Person person, int fromMonth, int toMonth) {
        // ATTRPT-R03: one line with the days of all requested months, also when they are 0.
        DayCount days = dayCounter.count(person.number(), fromMonth, toMonth);
        return new DayReportLine(new PersonLine(person, days), monthsWithDays(person, fromMonth, toMonth));
    }

    private List<MonthLine> monthsWithDays(Person person, int fromMonth, int toMonth) {
        // ATTRPT-R04 (changed): calendar months, and the loop also ends when toMonth is 999999.
        List<MonthLine> months = new ArrayList<>();
        for (int month = fromMonth; month <= toMonth; month = NumericMonth.next(month)) {
            DayCount days = dayCounter.count(person.number(), month, month);
            if (days.hasDays()) {
                months.add(new MonthLine(month, days));
            }
        }
        return months;
    }
}
