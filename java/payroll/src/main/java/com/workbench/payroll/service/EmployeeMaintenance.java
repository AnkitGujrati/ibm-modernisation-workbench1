package com.workbench.payroll.service;

import java.util.function.Function;

/** Changes department, hourly rate and status of employees. Replaces RPG program EMPMNT. */
public interface EmployeeMaintenance {
    /** Handles one employee after another until the user presses F3. */
    void run(EmployeeMaintenanceScreens screens);

    /**
     * Handles one employee.
     *
     * @param askChange shows the current values and returns the user's answer; the employee stays reserved, and the
     *     transaction open, until it returns
     */
    EmployeeMaintenanceResult maintain(int employeeNumber, Function<EmployeeDetails, EmployeeChange> askChange);
}
