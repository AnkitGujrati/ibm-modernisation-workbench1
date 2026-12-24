package com.workbench.payroll.model;

import java.math.BigDecimal;

/** A row of EMPMAST. */
public record Employee(
        int number,
        String name,
        String department,
        BigDecimal hourlyRate,
        String status,
        String type,
        BigDecimal yearlySalary) {

    private static final String ACTIVE = "A";
    private static final String SALARIED = "S";

    public Employee {
        number = FieldLimits.number(number, 7, "EMEMPN");
        name = FieldLimits.text(name, 30, "EMNAME");
        department = FieldLimits.text(department, 3, "EMDEPT");
        hourlyRate = FieldLimits.decimal(hourlyRate, 7, 2, "EMRATE");
        status = FieldLimits.text(status, 1, "EMSTAT");
        type = FieldLimits.text(type, 1, "EMTYPE");
        yearlySalary = FieldLimits.decimal(yearlySalary, 9, 2, "EMSAL");
    }

    public boolean isActive() {
        return status.equals(ACTIVE);
    }

    /** Any other type, even blank, counts as hourly. */
    public boolean isSalaried() {
        return type.equals(SALARIED);
    }

    public Employee withChanges(String newDepartment, BigDecimal newHourlyRate, String newStatus) {
        return new Employee(number, name, newDepartment, newHourlyRate, newStatus, type, yearlySalary);
    }
}
