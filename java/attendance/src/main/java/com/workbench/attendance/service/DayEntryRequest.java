package com.workbench.attendance.service;

import com.workbench.attendance.model.FieldLimits;

/**
 * What the user filled in on the entry screen.
 *
 * @param fromDate as typed, yyyymmdd; may be no existing date, and is 0 when left empty
 * @param toDate as typed, like fromDate
 * @param type L, W or D; compared exactly, so a screen has to pass capitals
 * @param reason stored as it is, so a screen has to pass capitals
 */
public record DayEntryRequest(int employeeNumber, int fromDate, int toDate, String type, String reason) {
    static final DayEntryRequest EMPTY = new DayEntryRequest(0, 0, 0, "", "");

    public DayEntryRequest {
        employeeNumber = FieldLimits.number(employeeNumber, 7, "NEMPN");
        fromDate = FieldLimits.number(fromDate, 8, "NFROM");
        toDate = FieldLimits.number(toDate, 8, "NTO");
        type = FieldLimits.text(type, 1, "NTYPE");
        reason = FieldLimits.text(reason, 30, "NREAS");
    }
}
