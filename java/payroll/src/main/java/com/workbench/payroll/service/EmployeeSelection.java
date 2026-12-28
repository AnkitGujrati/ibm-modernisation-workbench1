package com.workbench.payroll.service;

import com.workbench.payroll.model.FieldLimits;

/** The user's answer to the question which employee to change. The number only counts with ENTER. */
public record EmployeeSelection(ScreenKey key, int employeeNumber) {
    public EmployeeSelection {
        employeeNumber = FieldLimits.number(employeeNumber, 7, "SEMPN");
    }
}
