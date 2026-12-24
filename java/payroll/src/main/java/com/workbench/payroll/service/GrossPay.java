package com.workbench.payroll.service;

import com.workbench.payroll.model.Employee;
import com.workbench.payroll.model.FieldLimits;
import com.workbench.payroll.model.TimeCard;
import java.math.BigDecimal;
import java.math.RoundingMode;

/** Gross pay of one employee for one time card. */
final class GrossPay {
    private static final BigDecimal WEEKS_PER_YEAR = new BigDecimal("52");
    private static final BigDecimal OVERTIME_FACTOR = new BigDecimal("1.5");

    private GrossPay() {
    }

    static BigDecimal of(Employee employee, TimeCard card) {
        return employee.isSalaried() ? salaried(employee) : hourly(employee, card);
    }

    // PAYCALC-R04: a 52nd of the yearly salary, whatever hours are on the card.
    private static BigDecimal salaried(Employee employee) {
        return employee.yearlySalary().divide(WEEKS_PER_YEAR, 2, RoundingMode.HALF_UP);
    }

    private static BigDecimal hourly(Employee employee, TimeCard card) {
        // PAYCALC-R05: normal hours times the rate, rounded before overtime is added.
        BigDecimal normalPay = amount(card.normalHours().multiply(employee.hourlyRate()), "GROSS");
        // PAYCALC-R06: overtime at time and a half, rounded once on its own.
        BigDecimal overtimePay = amount(
                card.overtimeHours().multiply(employee.hourlyRate()).multiply(OVERTIME_FACTOR), "OTPAY");
        return FieldLimits.decimal(normalPay.add(overtimePay), 9, 2, "GROSS");
    }

    private static BigDecimal amount(BigDecimal exact, String field) {
        return FieldLimits.decimal(exact.setScale(2, RoundingMode.HALF_UP), 9, 2, field);
    }
}
