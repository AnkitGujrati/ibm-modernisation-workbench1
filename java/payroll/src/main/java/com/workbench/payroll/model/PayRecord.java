package com.workbench.payroll.model;

import java.math.BigDecimal;

/** A row of PAYHIST: what one employee was paid for one time card. */
public record PayRecord(int employeeNumber, int week, BigDecimal gross, BigDecimal tax, BigDecimal net) {
    public PayRecord {
        employeeNumber = FieldLimits.number(employeeNumber, 7, "PYEMPN");
        week = FieldLimits.number(week, 6, "PYWEEK");
        gross = FieldLimits.decimal(gross, 9, 2, "PYGROS");
        tax = FieldLimits.decimal(tax, 9, 2, "PYTAX");
        net = FieldLimits.decimal(net, 9, 2, "PYNET");
    }
}
