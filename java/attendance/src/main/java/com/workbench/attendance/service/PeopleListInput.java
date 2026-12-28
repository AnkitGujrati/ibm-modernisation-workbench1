package com.workbench.attendance.service;

import com.workbench.attendance.model.FieldLimits;
import java.util.Map;

/**
 * What the user did on the list screen.
 *
 * @param fromMonth as yyyymm; the same for toMonth
 * @param options the options typed in the list, by employee number
 */
public record PeopleListInput(ScreenKey key, int fromMonth, int toMonth, Map<Integer, String> options) {
    public PeopleListInput {
        fromMonth = FieldLimits.number(fromMonth, 6, "QFROM");
        toMonth = FieldLimits.number(toMonth, 6, "QTO");
        options = Map.copyOf(options);
    }

    /** Enter */
    public static PeopleListInput enter(int fromMonth, int toMonth, Map<Integer, String> options) {
        return new PeopleListInput(ScreenKey.ENTER, fromMonth, toMonth, options);
    }

    /** F3 */
    public static PeopleListInput exit() {
        return new PeopleListInput(ScreenKey.EXIT, 0, 0, Map.of());
    }

    /** F12, which sends nothing that was typed. */
    public static PeopleListInput cancel() {
        return new PeopleListInput(ScreenKey.CANCEL, 0, 0, Map.of());
    }

    boolean asksMonthsOf(PersonLine line) {
        return "5".equals(options.get(line.person().number()));
    }
}
