package com.workbench.payroll.service;

import com.workbench.payroll.model.Employee;
import com.workbench.payroll.repository.EmployeeRepository;
import com.workbench.payroll.repository.UnitOfWork;
import java.math.BigDecimal;
import java.util.function.Function;

public class EmployeeMaintenanceService implements EmployeeMaintenance {
    private static final BigDecimal HIGHEST_RAISE_FACTOR = new BigDecimal("1.20");
    private static final String RATE_CHANGED = "PAYRATE";

    private final EmployeeRepository employees;
    private final AuditLogger auditLogger;
    private final UnitOfWork unitOfWork;

    public EmployeeMaintenanceService(EmployeeRepository employees, AuditLogger auditLogger, UnitOfWork unitOfWork) {
        this.employees = employees;
        this.auditLogger = auditLogger;
        this.unitOfWork = unitOfWork;
    }

    @Override
    public void run(EmployeeMaintenanceScreens screens) {
        int employeeNumber = 0;
        String message = "";
        while (true) {
            // EMPMNT-R01: ask for the next employee, showing the last message, until F3.
            EmployeeSelection selection = screens.askEmployee(message);
            if (selection.key() == ScreenKey.EXIT) {
                return;
            }
            // EMPMNT-R03: F12 does not cancel here. It sends no input, so the previous number is looked up again.
            if (selection.key() == ScreenKey.ENTER) {
                employeeNumber = selection.employeeNumber();
            }
            EmployeeMaintenanceResult result = maintain(employeeNumber, screens::askChange);
            // EMPMNT-R05: F3 on the change screen ends the program too.
            if (result == EmployeeMaintenanceResult.EXITED) {
                return;
            }
            message = result.message();
        }
    }

    @Override
    public EmployeeMaintenanceResult maintain(
            int employeeNumber, Function<EmployeeDetails, EmployeeChange> askChange) {
        // EMPMNT-R10: the employee is reserved from the lookup until the update, cancel or refusal.
        // EMPMNT-R09 (changed): the employee and the audit record are saved together.
        return unitOfWork.execute(() -> employees.findForUpdate(employeeNumber)
                .map(employee -> change(employee, askChange.apply(details(employee))))
                // EMPMNT-R02: an unknown number is refused; employees cannot be added here.
                .orElse(EmployeeMaintenanceResult.NOT_FOUND));
    }

    // EMPMNT-R04: the user sees the current values, whatever the employee's status.
    private static EmployeeDetails details(Employee employee) {
        return new EmployeeDetails(employee.number(), employee.name(), employee.department(), employee.hourlyRate(),
                employee.status());
    }

    private EmployeeMaintenanceResult change(Employee employee, EmployeeChange change) {
        // EMPMNT-R05: F3 and F12 discard the changes.
        if (change.key() == ScreenKey.EXIT) {
            return EmployeeMaintenanceResult.EXITED;
        }
        if (change.key() == ScreenKey.CANCEL) {
            return EmployeeMaintenanceResult.CANCELLED;
        }
        // EMPMNT-R06: exactly 20 percent is allowed; a refusal also discards department and status.
        BigDecimal highestRate = employee.hourlyRate().multiply(HIGHEST_RAISE_FACTOR);
        if (change.hourlyRate().compareTo(highestRate) > 0) {
            return EmployeeMaintenanceResult.RAISE_TOO_HIGH;
        }
        save(employee, change);
        return EmployeeMaintenanceResult.UPDATED;
    }

    private void save(Employee employee, EmployeeChange change) {
        // EMPMNT-R07: saved without other checks, even when nothing changed.
        employees.update(employee.withChanges(
                asTyped(change.department(), employee.department()),
                change.hourlyRate(),
                asTyped(change.status(), employee.status())));
        // EMPMNT-R08: only a changed rate is logged.
        if (change.hourlyRate().compareTo(employee.hourlyRate()) != 0) {
            auditLogger.log(employee.number(), RATE_CHANGED);
        }
    }

    /**
     * EMPMNT-R07: SDEPT and SESTS have no CHECK(LC) on screen EMPMNTD, so typed letters arrive as capitals. A value
     * that was left as shown is not typed, so small letters already in the table stay. Letter by letter, because a
     * capital must take the same room on the screen: a letter without such a capital stays as it is.
     */
    private static String asTyped(String entered, String shown) {
        if (entered.equals(shown)) {
            return shown;
        }
        StringBuilder capitals = new StringBuilder(entered.length());
        for (char letter : entered.toCharArray()) {
            capitals.append(Character.toUpperCase(letter));
        }
        return capitals.toString();
    }
}
