package com.workbench.payroll.service;

import java.math.BigDecimal;

/** The current values shown to the user. Number and name cannot be changed. */
public record EmployeeDetails(int number, String name, String department, BigDecimal hourlyRate, String status) {
}
