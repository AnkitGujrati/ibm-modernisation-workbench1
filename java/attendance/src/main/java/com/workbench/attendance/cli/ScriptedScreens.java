package com.workbench.attendance.cli;

import com.workbench.attendance.model.DayCount;
import com.workbench.attendance.model.Person;
import com.workbench.attendance.service.AttendanceScreens;
import com.workbench.attendance.service.DayEntryRequest;
import com.workbench.attendance.service.DayEntryResult;
import com.workbench.attendance.service.DayReport;
import com.workbench.attendance.service.DayReportLine;
import com.workbench.attendance.service.DayReportPrinter;
import com.workbench.attendance.service.MonthLine;
import com.workbench.attendance.service.PeopleList;
import com.workbench.attendance.service.PeopleListInput;
import com.workbench.attendance.service.PersonLine;
import com.workbench.attendance.service.PersonMonths;
import com.workbench.attendance.service.ScreenKey;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.Queue;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * Answers every screen with the next action of a script, and writes down everything that is shown or printed.
 *
 * <p>When the script has ended, every screen is answered with F3.
 */
class ScriptedScreens implements AttendanceScreens, DayReportPrinter {
    private final Queue<SessionAction> script;
    private final List<String> shown = new ArrayList<>();

    ScriptedScreens(List<SessionAction> script) {
        this.script = new ArrayDeque<>(script);
    }

    /** Returns one tab-separated line for each thing shown so far. */
    List<String> shown() {
        return List.copyOf(shown);
    }

    @Override
    public OptionalInt askOption(String message) {
        // MenuScreen always shows the option empty.
        int option = 0;
        write("MENU", option, message);
        return next("MENU", 1)
                .filter(ScriptedScreens::isEnter)
                .map(action -> OptionalInt.of(action.number(0, option)))
                .orElse(OptionalInt.empty());
    }

    @Override
    public Optional<DayEntryRequest> askDays(DayEntryResult previous) {
        DayEntryRequest fields = previous.fields();
        write("ENTRY", fields.employeeNumber(), previous.personName(), fields.fromDate(), fields.toDate(),
                fields.type(), fields.reason(), previous.message());
        return next("ENTRY", 5)
                .filter(ScriptedScreens::isEnter)
                .map(action -> new DayEntryRequest(
                        action.number(0, fields.employeeNumber()),
                        action.number(1, fields.fromDate()),
                        action.number(2, fields.toDate()),
                        storable(action, action.text(3, fields.type())),
                        storable(action, action.text(4, fields.reason()))));
    }

    @Override
    public PeopleListInput showPeople(PeopleList list) {
        for (PersonLine line : list.lines()) {
            writePerson("PERSON", line);
        }
        write("PEOPLE", list.fromMonth(), list.toMonth(), list.totals().leave(), list.totals().workFromHome(),
                list.message());
        Optional<SessionAction> next = next("PEOPLE", 3);
        if (next.isEmpty()) {
            return PeopleListInput.exit();
        }
        SessionAction action = next.get();
        return switch (action.key()) {
            case ENTER -> PeopleListInput.enter(action.number(0, list.fromMonth()), action.number(1, list.toMonth()),
                    options(action, list));
            case EXIT -> PeopleListInput.exit();
            case CANCEL -> PeopleListInput.cancel();
        };
    }

    @Override
    public ScreenKey showMonths(PersonMonths months) {
        for (MonthLine line : months.lines()) {
            writeMonth("MONTH", line);
        }
        write("MONTHS", months.person().number(), months.person().name());
        return next("MONTHS", 0).map(SessionAction::key).orElse(ScreenKey.EXIT);
    }

    @Override
    public void print(DayReport report) {
        write("ATHDR", report.fromMonth(), report.toMonth());
        for (DayReportLine line : report.lines()) {
            writePerson("ATPER", line.person());
            for (MonthLine month : line.months()) {
                writeMonth("ATMON", month);
            }
        }
        write("ATTOT", report.numberOfPeople(), report.totals().leave(), report.totals().workFromHome());
    }

    /** Returns the next action, or empty if the script has ended. */
    private Optional<SessionAction> next(String shownScreen, int fields) {
        SessionAction action = script.poll();
        if (action == null) {
            return Optional.empty();
        }
        if (!action.screen().equals(shownScreen)) {
            throw action.wrong("the action is for screen " + action.screen() + " but screen " + shownScreen
                    + " is shown");
        }
        if (action.values().size() > fields) {
            throw action.wrong("screen " + shownScreen + " has " + fields + " input fields but "
                    + action.values().size() + " values are given");
        }
        return Optional.of(action);
    }

    /** Returns false for F3. The menu and the entry screen do not define F12, so a keyboard would refuse it there. */
    private static boolean isEnter(SessionAction action) {
        if (action.key() == ScreenKey.CANCEL) {
            throw action.wrong("screen " + action.screen() + " has no F12");
        }
        return action.key() == ScreenKey.ENTER;
    }

    /** The tables are CSV files without quoting, so a comma cannot be stored. */
    private static String storable(SessionAction action, String text) {
        if (text.contains(",")) {
            throw action.wrong("'" + text + "' has a comma, which ATDAY.csv cannot hold");
        }
        return text;
    }

    /** Reads options in the form 1001=5;1002=5. The user can type them only beside a person in the list. */
    private static Map<Integer, String> options(SessionAction action, PeopleList list) {
        Map<String, Integer> listed = new HashMap<>();
        for (PersonLine line : list.lines()) {
            listed.put(String.valueOf(line.person().number()), line.person().number());
        }
        Map<Integer, String> options = new HashMap<>();
        String typed = action.text(2, "");
        for (String option : typed.isEmpty() ? new String[0] : typed.split(";")) {
            String[] parts = option.split("=", -1);
            if (parts.length != 2) {
                throw action.wrong("'" + option + "' is not an option in the form 1001=5");
            }
            Integer number = listed.get(parts[0]);
            if (number == null) {
                throw action.wrong("person " + parts[0] + " is not in the list");
            }
            options.put(number, parts[1]);
        }
        return options;
    }

    private void writePerson(String kind, PersonLine line) {
        Person person = line.person();
        write(kind, person.number(), person.name(), person.department(), line.days().leave(),
                line.days().workFromHome());
    }

    private void writeMonth(String kind, MonthLine line) {
        DayCount days = line.days();
        write(kind, line.month(), days.leave(), days.workFromHome());
    }

    private void write(String kind, Object... values) {
        shown.add(Stream.concat(Stream.of(kind), Stream.of(values)).map(String::valueOf)
                .collect(Collectors.joining("\t")));
    }
}
