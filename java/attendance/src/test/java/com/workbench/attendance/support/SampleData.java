package com.workbench.attendance.support;

import com.workbench.attendance.model.AttendanceDay;
import com.workbench.attendance.model.Person;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** The rows of qsqlsrc/ATTDATA.sql, read from the script itself so that no copy can grow different. */
public final class SampleData {
    private static final Pattern PERSON = Pattern.compile("\\((\\d+), '([^']*)', '([^']*)'\\)");
    private static final Pattern DAY = Pattern.compile("\\((\\d+), (\\d{8}), '(.)', '([^']*)'\\)");

    private SampleData() {
    }

    public static void addTo(AttendanceTables db) {
        String sql = script();
        Matcher person = PERSON.matcher(sql);
        while (person.find()) {
            db.add(new Person(Integer.parseInt(person.group(1)), person.group(2), person.group(3)));
        }
        Matcher day = DAY.matcher(sql);
        while (day.find()) {
            db.add(new AttendanceDay(Integer.parseInt(day.group(1)), Integer.parseInt(day.group(2)), day.group(3),
                    day.group(4)));
        }
    }

    /** Maven runs the tests in java/attendance, tools/java-check.sh in the root of the repository. */
    private static String script() {
        for (Path folder = Path.of("").toAbsolutePath(); folder != null; folder = folder.getParent()) {
            Path script = folder.resolve("qsqlsrc/ATTDATA.sql");
            if (Files.exists(script)) {
                try {
                    return Files.readString(script);
                } catch (IOException e) {
                    throw new UncheckedIOException(e);
                }
            }
        }
        throw new AssertionError("qsqlsrc/ATTDATA.sql was not found above the working folder");
    }
}
