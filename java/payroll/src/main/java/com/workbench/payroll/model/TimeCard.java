package com.workbench.payroll.model;

import java.math.BigDecimal;

/** A row of TIMECARD. */
public record TimeCard(int employeeNumber, int week, BigDecimal normalHours, BigDecimal overtimeHours, String status) {
    private static final String APPROVED = "A";
    private static final String PROCESSED = "P";
    private static final String REJECTED = "E";

    public TimeCard {
        employeeNumber = FieldLimits.number(employeeNumber, 7, "TCEMPN");
        week = FieldLimits.number(week, 6, "TCWEEK");
        normalHours = FieldLimits.decimal(normalHours, 5, 2, "TCHRS");
        overtimeHours = FieldLimits.decimal(overtimeHours, 5, 2, "TCOT");
        status = FieldLimits.text(status, 1, "TCSTAT");
    }

    public TimeCardKey key() {
        return new TimeCardKey(week, employeeNumber);
    }

    public boolean isApproved() {
        return status.equals(APPROVED);
    }

    public TimeCard processed() {
        return withStatus(PROCESSED);
    }

    public TimeCard rejected() {
        return withStatus(REJECTED);
    }

    private TimeCard withStatus(String newStatus) {
        return new TimeCard(employeeNumber, week, normalHours, overtimeHours, newStatus);
    }
}
