package com.workbench.attendance.support;

import com.workbench.attendance.service.AttendanceScreens;
import com.workbench.attendance.service.DayEntryRequest;
import com.workbench.attendance.service.DayEntryResult;
import com.workbench.attendance.service.PeopleList;
import com.workbench.attendance.service.PeopleListInput;
import com.workbench.attendance.service.PersonMonths;
import com.workbench.attendance.service.ScreenKey;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.function.Supplier;

/** Answers the screens in the given order and keeps what was shown. A screen without an answer fails the test. */
public class ScriptedUser implements AttendanceScreens {
    public final List<String> menuMessages = new ArrayList<>();
    public final List<DayEntryResult> entryScreens = new ArrayList<>();
    public final List<PeopleList> lists = new ArrayList<>();
    public final List<PersonMonths> months = new ArrayList<>();

    private final Deque<Supplier<Object>> answers = new ArrayDeque<>();

    private ScriptedUser answer(Object answer) {
        answers.add(() -> answer);
        return this;
    }

    public ScriptedUser option(int option) { return answer(OptionalInt.of(option)); }

    public ScriptedUser leaveMenu() { return answer(OptionalInt.empty()); }

    public ScriptedUser days(DayEntryRequest request) { return answer(Optional.of(request)); }

    public ScriptedUser leaveEntry() { return answer(Optional.empty()); }

    /** Enter on the list screen; option 5 is typed beside each of these people. */
    public ScriptedUser list(int from, int to, Integer... chosen) {
        Map<Integer, String> options = new HashMap<>();
        for (Integer number : chosen) {
            options.put(number, "5");
        }
        return list(PeopleListInput.enter(from, to, options));
    }

    public ScriptedUser list(PeopleListInput input) { return answer(input); }

    public ScriptedUser leaveList() { return answer(PeopleListInput.exit()); }

    public ScriptedUser monthsKey(ScreenKey key) { return answer(key); }

    /** Something that happens while the screen that is answered next is open. */
    public ScriptedUser meanwhile(Runnable event) {
        answers.add(() -> {
            event.run();
            return answers.remove().get();
        });
        return this;
    }

    public boolean finished() { return answers.isEmpty(); }

    private <T> T next(Class<T> type) { return type.cast(answers.remove().get()); }

    @Override public OptionalInt askOption(String message) {
        menuMessages.add(message);
        return next(OptionalInt.class);
    }

    @Override public Optional<DayEntryRequest> askDays(DayEntryResult previous) {
        entryScreens.add(previous);
        Optional<?> typed = next(Optional.class);
        return typed.map(DayEntryRequest.class::cast);
    }

    @Override public PeopleListInput showPeople(PeopleList list) {
        lists.add(list);
        return next(PeopleListInput.class);
    }

    @Override public ScreenKey showMonths(PersonMonths shown) {
        months.add(shown);
        return next(ScreenKey.class);
    }
}
