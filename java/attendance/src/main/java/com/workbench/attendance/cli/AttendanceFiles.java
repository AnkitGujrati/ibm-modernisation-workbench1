package com.workbench.attendance.cli;

import com.workbench.attendance.model.AttendanceDay;
import com.workbench.attendance.model.AttendanceDayKey;
import com.workbench.attendance.model.DayCount;
import com.workbench.attendance.model.Person;
import com.workbench.attendance.service.DayReport;
import com.workbench.attendance.service.DayReportLine;
import com.workbench.attendance.service.MonthLine;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** The attendance tables as CSV files in one folder, with the columns of the DDS, and the results of a step. */
class AttendanceFiles {
    private final Path folder;
    private final CsvFile people;
    private final CsvFile days;
    private final CsvFile count;
    private final CsvFile report;

    AttendanceFiles(Path folder) {
        this.folder = folder;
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

    void writeDays(List<AttendanceDay> rows) {
        days.write(rows, day -> List.of(day.employeeNumber(), day.date(), day.type(), day.reason()));
    }

    /** Returns the days that another job holds, or none if there is no file LOCKED.csv. */
    Set<AttendanceDayKey> readLockedDays() {
        Path path = folder.resolve("LOCKED.csv");
        if (Files.notExists(path)) {
            return Set.of();
        }
        return new HashSet<>(new CsvFile(path, "ADEMPN,ADDATE")
                .read(v -> new AttendanceDayKey(Integer.parseInt(v[0]), Integer.parseInt(v[1]))));
    }

    /** The user actions of SESSION.tsv, one on each line. Empty lines are skipped. */
    List<SessionAction> readSession() {
        Path path = folder.resolve("SESSION.tsv");
        List<String> text;
        try {
            text = Files.readAllLines(path, StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new UncheckedIOException("Cannot read " + path, e);
        }
        List<SessionAction> actions = new ArrayList<>();
        for (int i = 0; i < text.size(); i++) {
            if (!text.get(i).isEmpty()) {
                actions.add(SessionAction.parse(i + 1, text.get(i)));
            }
        }
        return actions;
    }

    void writeScreens(List<String> lines) {
        Path path = folder.resolve("SCREENS.tsv");
        try {
            // Not Files.write with lines, which ends each line as the operating system does.
            Files.writeString(path, String.join("", lines.stream().map(line -> line + "\n").toList()));
        } catch (IOException e) {
            throw new UncheckedIOException("Cannot write " + path, e);
        }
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
