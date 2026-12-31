package com.workbench.attendance.support;

import com.workbench.attendance.service.AttendanceMenuScreens;
import com.workbench.attendance.service.DayEntryRequest;
import com.workbench.attendance.service.DayEntryResult;
import com.workbench.attendance.service.DayEntryScreens;
import com.workbench.attendance.service.DayInquiryScreens;
import com.workbench.attendance.service.PeopleOverview;
import com.workbench.attendance.service.PersonMonths;
import com.workbench.attendance.service.ScreenKey;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.Set;
import java.util.function.Supplier;

/** Plays a user: gives prepared answers in order and remembers everything that was shown. */
public class ScriptedScreens implements AttendanceMenuScreens, DayEntryScreens, DayInquiryScreens {
    public final List<String> menus = new ArrayList<>();
    public final List<DayEntryRequest> entryFields = new ArrayList<>();
    public final List<DayEntryResult> entryResults = new ArrayList<>();
    public final List<PeopleOverview> overviews = new ArrayList<>();
    public final List<String> inquiryMessages = new ArrayList<>();
    public final List<PersonMonths> months = new ArrayList<>();
    private final Deque<Supplier<Object>> answers = new ArrayDeque<>();

    private ScriptedScreens then(Object answer) {
        answers.add(() -> answer);
        return this;
    }

    /** Something that happens while the next screen is open, before the user answers it. */
    public ScriptedScreens meanwhile(Runnable event) {
        Supplier<Object> next = answers.removeLast();
        answers.add(() -> {
            event.run();
            return next.get();
        });
        return this;
    }

    public ScriptedScreens option(int option) {
        return then(new AttendanceMenuScreens.Answer(ScreenKey.ENTER, option));
    }

    public ScriptedScreens leaveMenu() {
        return then(new AttendanceMenuScreens.Answer(ScreenKey.EXIT, 1));
    }

    public ScriptedScreens entry(int employee, int from, int to, String type, String reason) {
        return then(new DayEntryScreens.Answer(ScreenKey.ENTER,
                new DayEntryRequest(employee, from, to, type, reason)));
    }

    /** F3 with the fields filled in, which must not be saved. */
    public ScriptedScreens leaveEntry(int employee, int from, int to, String type) {
        return then(new DayEntryScreens.Answer(ScreenKey.EXIT, new DayEntryRequest(employee, from, to, type, "")));
    }

    public ScriptedScreens people(ScreenKey key, int from, int to, Integer... chosen) {
        return then(new PeopleAnswer(key, from, to, Set.of(chosen)));
    }

    public ScriptedScreens monthsKey(ScreenKey key) {
        return then(key);
    }

    public boolean finished() {
        return answers.isEmpty();
    }

    @Override
    public AttendanceMenuScreens.Answer askOption(int option, String message) {
        menus.add(option + "|" + message);
        return (AttendanceMenuScreens.Answer) answers.remove().get();
    }

    @Override
    public DayEntryScreens.Answer askEntry(DayEntryRequest shown, DayEntryResult result) {
        entryFields.add(shown);
        entryResults.add(result);
        return (DayEntryScreens.Answer) answers.remove().get();
    }

    @Override
    public PeopleAnswer askPeople(PeopleOverview overview, String message) {
        overviews.add(overview);
        inquiryMessages.add(message);
        return (PeopleAnswer) answers.remove().get();
    }

    @Override
    public ScreenKey showMonths(PersonMonths shown) {
        months.add(shown);
        return (ScreenKey) answers.remove().get();
    }
}
