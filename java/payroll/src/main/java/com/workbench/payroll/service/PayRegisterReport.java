package com.workbench.payroll.service;

import java.time.LocalDate;
import java.util.List;

/**
 * The payroll register of a week, without layout.
 *
 * @param headingDate the job date, printed at the top of every page
 */
public record PayRegisterReport(LocalDate headingDate, List<PayRegisterLine> lines, PayRegisterTotals totals) {
    public PayRegisterReport {
        lines = List.copyOf(lines);
    }
}
