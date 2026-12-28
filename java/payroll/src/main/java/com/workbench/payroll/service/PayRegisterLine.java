package com.workbench.payroll.service;

import java.math.BigDecimal;

/** One pay record on the register. The name is empty if the employee no longer exists. */
public record PayRegisterLine(
        int employeeNumber, String employeeName, BigDecimal gross, BigDecimal tax, BigDecimal net) {
}
