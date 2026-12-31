package com.workbench.attendance.cli;

import com.workbench.attendance.model.AttendanceDay;
import com.workbench.attendance.model.Person;
import com.workbench.attendance.service.AttendanceReport;
import com.workbench.attendance.service.AttendanceReportLine;
import com.workbench.attendance.service.AttendanceReportTotals;
import com.workbench.attendance.service.DayCounts;
import com.workbench.attendance.service.MonthDays;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/** The attendance tables and the report as CSV files in one folder. The tables have the columns of the DDS. */
class AttendanceFiles {
    private final CsvFile people;
    private final CsvFile days;
    private final CsvFile report;

    AttendanceFiles(Path folder) {
        people = new CsvFile(folder.resolve("ATEMP.csv"), "AEEMPN,AENAME,AEDEPT");
        days = new CsvFile(folder.resolve("ATDAY.csv"), "ADEMPN,ADDATE,ADTYPE,ADREAS");
        report = new CsvFile(folder.resolve("REPORT.csv"), "FORMAT,FROM,TO,NUMBER,NAME,DEPT,PEOPLE,LEAVE,WFH");
    }

    List<Person> readPeople() {
        return people.read(v -> new Person(Integer.parseInt(v.get(0)), v.get(1), v.get(2)));
    }

    List<AttendanceDay> readDays() {
        return days.read(v ->
                new AttendanceDay(Integer.parseInt(v.get(0)), Integer.parseInt(v.get(1)), v.get(2), v.get(3)));
    }

    void writeDays(List<AttendanceDay> rows) {
        days.write(rows, r -> List.of(r.employeeNumber(), r.date(), r.type(), r.reason()));
    }

    /** One row per record format that the RPG prints, in the same order, without pages. */
    void writeReport(AttendanceReport printed) {
        List<List<Object>> rows = new ArrayList<>();
        rows.add(List.of("ATHDR", printed.fromMonth(), printed.toMonth(), "", "", "", "", "", ""));
        for (AttendanceReportLine line : printed.lines()) {
            Person person = line.person();
            DayCounts total = line.days();
            rows.add(List.of("ATPER", "", "", person.number(), person.name(), person.department(), "",
                    total.leave(), total.workFromHome()));
            for (MonthDays month : line.months()) {
                rows.add(List.of("ATMON", month.month(), month.month(), "", "", "", "",
                        month.days().leave(), month.days().workFromHome()));
            }
        }
        AttendanceReportTotals totals = printed.totals();
        rows.add(List.of("ATTOT", "", "", "", "", "", totals.people(), totals.leave(), totals.workFromHome()));
        report.write(rows, row -> row);
    }
}
