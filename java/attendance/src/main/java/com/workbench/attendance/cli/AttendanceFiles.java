package com.workbench.attendance.cli;

import com.workbench.attendance.model.AttendanceDay;
import com.workbench.attendance.model.DayCount;
import com.workbench.attendance.model.Person;
import com.workbench.attendance.service.DayReport;
import com.workbench.attendance.service.DayReportLine;
import com.workbench.attendance.service.MonthLine;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/** The attendance tables as CSV files in one folder, with the columns of the DDS, and the results of a step. */
class AttendanceFiles {
    private final CsvFile people;
    private final CsvFile days;
    private final CsvFile count;
    private final CsvFile report;

    AttendanceFiles(Path folder) {
        people = new CsvFile(folder.resolve("ATEMP.csv"), "AEEMPN,AENAME,AEDEPT");
        days = new CsvFile(folder.resolve("ATDAY.csv"), "ADEMPN,ADDATE,ADTYPE,ADREAS");
        count = new CsvFile(folder.resolve("COUNT.csv"), "PEMP,PFROM,PTO,PLEAV,PWFH");
        report = new CsvFile(folder.resolve("REPORT.csv"), "FORMAT,FROM,TO,NUMBER,NAME,DEPT,PEOPLE,LEAVE,WFH");
    }

    List<Person> readPeople() {
        return people.read(v -> new Person(Integer.parseInt(v[0]), v[1], v[2]));
    }

    List<AttendanceDay> readDays() {
        return days.read(v -> new AttendanceDay(Integer.parseInt(v[0]), Integer.parseInt(v[1]), v[2], v[3]));
    }

    /** One line with the parameters of ATTCNT as they are after the call. */
    void writeCount(int employeeNumber, int fromMonth, int toMonth, DayCount result) {
        List<Object> row = List.of(employeeNumber, fromMonth, toMonth, result.leave(), result.workFromHome());
        count.write(List.of(row), values -> values);
    }

    /**
     * The report lines in the order in which ATTRPT prints them. FORMAT is the record format of printer file ATTPRT:
     * ATHDR (once, because there are no pages), ATPER, ATMON and ATTOT. Columns that a format does not have are empty.
     */
    void writeReport(DayReport result) {
        List<List<Object>> rows = new ArrayList<>();
        rows.add(List.of("ATHDR", result.fromMonth(), result.toMonth(), "", "", "", "", "", ""));
        for (DayReportLine line : result.lines()) {
            Person person = line.person().person();
            DayCount total = line.person().days();
            rows.add(List.of("ATPER", "", "", person.number(), person.name(), person.department(), "",
                    total.leave(), total.workFromHome()));
            for (MonthLine month : line.months()) {
                rows.add(List.of("ATMON", month.month(), month.month(), "", "", "", "",
                        month.days().leave(), month.days().workFromHome()));
            }
        }
        rows.add(List.of("ATTOT", "", "", "", "", "", result.numberOfPeople(), result.totals().leave(),
                result.totals().workFromHome()));
        report.write(rows, values -> values);
    }
}
