package com.workbench.payroll.service;

/** How the maintenance of one employee ended. */
public enum EmployeeMaintenanceResult {
    UPDATED("Employee updated"),
    NOT_FOUND("Employee not found"),
    RAISE_TOO_HIGH("Raise is above 20 percent"),
    CANCELLED(""),
    EXITED("");

    private final String message;

    EmployeeMaintenanceResult(String message) {
        this.message = message;
    }

    /** The text for the user, or empty. */
    public String message() {
        return message;
    }
}
