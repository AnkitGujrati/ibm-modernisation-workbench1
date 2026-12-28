package com.workbench.payroll.service;

import com.workbench.payroll.model.FieldLimits;
import java.math.BigDecimal;

/** The user's answer to the change screen. The values only count with ENTER. Typed letters are saved as capitals. */
public record EmployeeChange(ScreenKey key, String department, BigDecimal hourlyRate, String status) {
    public EmployeeChange {
        department = FieldLimits.text(department, 3, "SDEPT");
        hourlyRate = FieldLimits.decimal(hourlyRate, 7, 2, "SRATE");
        status = FieldLimits.text(status, 1, "SESTS");
    }

    public static EmployeeChange save(String department, BigDecimal hourlyRate, String status) {
        return new EmployeeChange(ScreenKey.ENTER, department, hourlyRate, status);
    }

    /** F12: back to the first question without saving. */
    public static EmployeeChange cancel() {
        return new EmployeeChange(ScreenKey.CANCEL, "", BigDecimal.ZERO, "");
    }

    /** F3: end the program without saving. */
    public static EmployeeChange exit() {
        return new EmployeeChange(ScreenKey.EXIT, "", BigDecimal.ZERO, "");
    }
}
