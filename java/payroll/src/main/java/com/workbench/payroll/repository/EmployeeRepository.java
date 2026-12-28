package com.workbench.payroll.repository;

import com.workbench.payroll.model.Employee;
import java.util.Optional;

/** EMPMAST, the employee master. */
public interface EmployeeRepository {
    Optional<Employee> find(int number);

    /** Finds the employee and reserves the row until the running unit of work ends. */
    Optional<Employee> findForUpdate(int number);

    void update(Employee employee);
}
