package com.workbench.attendance.cli;

import com.workbench.attendance.model.Person;
import com.workbench.attendance.service.AttendanceMenuScreens;
import com.workbench.attendance.service.DayEntryRequest;
import com.workbench.attendance.service.DayEntryResult;
import com.workbench.attendance.service.DayEntryScreens;
import com.workbench.attendance.service.DayInquiryScreens;
import com.workbench.attendance.service.MonthDays;
import com.workbench.attendance.service.PeopleOverview;
import com.workbench.attendance.service.PersonDays;
import com.workbench.attendance.service.PersonMonths;
import com.workbench.attendance.service.ScreenKey;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * All screens of the application, answered from a file. Notes every screen shown, one line each, with the lines of a
 * list before the screen they belong to. An empty number field is noted as empty, like the 5250 screen shows it.
 */
class SessionScreens implements DayEntryScreens, DayInquiryScreens, AttendanceMenuScreens {
    private static final String SHOW_MONTHS = "5";

    private final SessionAnswers answers;
    private final List<String> shown = new ArrayList<>();

    SessionScreens(SessionAnswers answers) {
        this.answers = answers;
    }

    void write(Path file) {
        TextFile.write(file, shown);
    }

    @Override
    public DayEntryScreens.Answer askEntry(DayEntryRequest entry, DayEntryResult result) {
        note("ENTRY", blankIfZero(entry.employeeNumber()), result.employeeName(), blankIfZero(entry.fromDate()),
                blankIfZero(entry.toDate()), entry.type(), entry.reason(), result.message());
        SessionAnswers.Answer answer = answers.next("ENTRY", 5, false);
        if (answer.key() != ScreenKey.ENTER) {
            return new DayEntryScreens.Answer(answer.key(), entry);
        }
        // ATTENT-R07, ATTENT-R13: type and reason have no CHECK(LC), so typed letters become capitals.
        return new DayEntryScreens.Answer(answer.key(), new DayEntryRequest(answer.number(0, 7, 0),
                answer.number(1, 8, 0), answer.number(2, 8, 0), capitals(answer.text(3)),
                capitals(answer.text(4))));
    }

    @Override
    public PeopleAnswer askPeople(PeopleOverview overview, String message) {
        for (PersonDays line : overview.people()) {
            Person person = line.person();
            note("PERSON", blankIfZero(person.number()), person.name(), person.department(), line.days().leave(),
                    line.days().workFromHome());
        }
        note("PEOPLE", overview.fromMonth(), overview.toMonth(), overview.totals().leave(),
                overview.totals().workFromHome(), message);
        SessionAnswers.Answer answer = answers.next("PEOPLE", 3, true);
        if (answer.key() != ScreenKey.ENTER) {
            return new PeopleAnswer(answer.key(), overview.fromMonth(), overview.toMonth(), Set.of());
        }
        return new PeopleAnswer(answer.key(), answer.number(0, 6, overview.fromMonth()),
                answer.number(1, 6, overview.toMonth()), chosen(answer, overview));
    }

    @Override
    public ScreenKey showMonths(PersonMonths months) {
        for (MonthDays month : months.months()) {
            note("MONTH", month.month(), month.days().leave(), month.days().workFromHome());
        }
        note("MONTHS", blankIfZero(months.person().number()), months.person().name());
        return answers.next("MONTHS", 0, true).key();
    }

    @Override
    public AttendanceMenuScreens.Answer askOption(int option, String message) {
        note("MENU", blankIfZero(option), message);
        SessionAnswers.Answer answer = answers.next("MENU", 1, false);
        int chosen = answer.key() == ScreenKey.ENTER ? answer.number(0, 1, 0) : option;
        return new AttendanceMenuScreens.Answer(answer.key(), chosen);
    }

    /** Reads options such as 1001=5;1003=5. The screen has only the people listed, and accepts only blank and 5. */
    private static Set<Integer> chosen(SessionAnswers.Answer answer, PeopleOverview overview) {
        Set<Integer> listed =
                overview.people().stream().map(line -> line.person().number()).collect(Collectors.toSet());
        Set<Integer> chosen = new HashSet<>();
        for (String entry : answer.text(2).split(";")) {
            if (entry.isBlank()) {
                continue;
            }
            String[] parts = entry.split("=", -1);
            if (parts.length != 2 || !parts[0].strip().matches("[0-9]{1,7}")) {
                throw answer.error("'" + entry + "' must be a number, = and an option");
            }
            int employee = Integer.parseInt(parts[0].strip());
            String option = parts[1].strip();
            if (!listed.contains(employee)) {
                throw answer.error("person " + employee + " is not in the list");
            }
            if (!option.isEmpty() && !option.equals(SHOW_MONTHS)) {
                throw answer.error("option '" + option + "' is not allowed, only blank or 5");
            }
            if (option.equals(SHOW_MONTHS)) {
                chosen.add(employee);
            }
        }
        return chosen;
    }

    /** Letter by letter, because a capital must take the same room: a letter without such a capital stays as it is. */
    private static String capitals(String typed) {
        StringBuilder capitals = new StringBuilder(typed.length());
        for (char letter : typed.toCharArray()) {
            capitals.append(Character.toUpperCase(letter));
        }
        return capitals.toString();
    }

    private static String blankIfZero(int number) {
        return number == 0 ? "" : String.valueOf(number);
    }

    private void note(Object... fields) {
        shown.add(Stream.of(fields).map(field -> String.valueOf(field).replace('\t', ' '))
                .collect(Collectors.joining("\t")));
    }
}
