package com.workbench.attendance.service;

import com.workbench.attendance.model.FieldLimits;

/**
 * What the user typed on the entry screen. Nothing typed is 0 or blank.
 *
 * <p>ATTENT-R08, ATTENT-R10, ATTENT-R11: NTYPE and NREAS have no CHECK(LC) on screen ATTENTD, so typed letters arrive
 * as capitals.
 *
 * @param fromDate as yyyymmdd; the same for toDate
 * @param type L for leave, W for work from home, D to delete
 */
public record DayEntryRequest(int employeeNumber, int fromDate, int toDate, String type, String reason) {
    public static final DayEntryRequest EMPTY = new DayEntryRequest(0, 0, 0, "", "");

    public DayEntryRequest {
        employeeNumber = FieldLimits.number(employeeNumber, 7, "NEMPN");
        fromDate = FieldLimits.number(fromDate, 8, "NFROM");
        toDate = FieldLimits.number(toDate, 8, "NTO");
        type = capitals(FieldLimits.text(type, 1, "NTYPE"));
        reason = capitals(FieldLimits.text(reason, 30, "NREAS"));
    }

    DayEntryRequest withoutType() {
        return new DayEntryRequest(employeeNumber, fromDate, toDate, "", reason);
    }

    /** Letter by letter, because a capital must take the same room on the screen. */
    private static String capitals(String typed) {
        StringBuilder capitals = new StringBuilder(typed.length());
        for (char letter : typed.toCharArray()) {
            capitals.append(Character.toUpperCase(letter));
        }
        return capitals.toString();
    }
}
