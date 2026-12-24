package com.workbench.payroll.service;

import com.workbench.payroll.model.Employee;
import com.workbench.payroll.model.FieldLimits;
import com.workbench.payroll.model.FixedFormatResult;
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

    // PAYCALC-R04: a 52nd of the yearly salary, whatever hours are on the card. Always fits: at most 192307.69.
    private static BigDecimal salaried(Employee employee) {
        return employee.yearlySalary().divide(WEEKS_PER_YEAR, 2, RoundingMode.HALF_UP);
    }

    private static BigDecimal hourly(Employee employee, TimeCard card) {
        // PAYCALC-R05: normal hours times the rate, rounded before overtime is added.
        // Pay of 10,000,000.00 or more LOSES ITS HIGH DIGITS here, without an error.
        BigDecimal normalPay = roundAndLoseHighDigits(card.normalHours().multiply(employee.hourlyRate()));
        // PAYCALC-R06: the sum loses its high digits in the same way.
        return roundAndLoseHighDigits(normalPay.add(overtime(employee, card)));
    }

    // PAYCALC-R06: overtime at time and a half, rounded once on its own. Too large an amount stops the run.
    private static BigDecimal overtime(Employee employee, TimeCard card) {
        BigDecimal exact = card.overtimeHours().multiply(employee.hourlyRate()).multiply(OVERTIME_FACTOR);
        return FieldLimits.decimal(exact.setScale(2, RoundingMode.HALF_UP), 9, 2, "OTPAY");
    }

    private static BigDecimal roundAndLoseHighDigits(BigDecimal exact) {
        return FixedFormatResult.roundAndLoseHighDigits(exact, 9, 2);
    }
}
