package com.workbench.payroll.service;

/** The conversation with the user. Whatever user interface is built later implements this. */
public interface EmployeeMaintenanceScreens {
    /** @param message result of the previous employee, or empty */
    EmployeeSelection askEmployee(String message);

    /** Called while the employee is reserved for this user. */
    EmployeeChange askChange(EmployeeDetails current);
}
