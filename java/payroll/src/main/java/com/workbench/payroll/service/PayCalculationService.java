package com.workbench.payroll.service;

import com.workbench.payroll.model.Employee;
import com.workbench.payroll.model.FieldLimits;
import com.workbench.payroll.model.PayRecord;
import com.workbench.payroll.model.TimeCard;
import com.workbench.payroll.repository.EmployeeRepository;
import com.workbench.payroll.repository.PayHistoryRepository;
import com.workbench.payroll.repository.TimeCardRepository;
import com.workbench.payroll.repository.UnitOfWork;
import java.math.BigDecimal;
import java.util.Optional;

public class PayCalculationService implements PayCalculation {
    private final TimeCardRepository timeCards;
    private final EmployeeRepository employees;
    private final PayHistoryRepository payHistory;
    private final UnitOfWork unitOfWork;

    public PayCalculationService(TimeCardRepository timeCards, EmployeeRepository employees,
            PayHistoryRepository payHistory, UnitOfWork unitOfWork) {
        this.timeCards = timeCards;
        this.employees = employees;
        this.payHistory = payHistory;
        this.unitOfWork = unitOfWork;
    }

    @Override
    public void run(int week) {
        FieldLimits.number(week, 6, "PWEEK");
        // PAYCALC-R14: every card of every week is read for update, each in a transaction of its own.
        // PAYCALC-R13 (changed): the pay record and the card status are saved together, card by card.
        Optional<TimeCard> card = unitOfWork.execute(() -> settleIfDue(timeCards.firstForUpdate(), week));
        while (card.isPresent()) {
            TimeCard previous = card.get();
            card = unitOfWork.execute(() -> settleIfDue(timeCards.nextForUpdate(previous.key()), week));
        }
    }

    /** Returns the card it was given, so that the caller can continue after it. */
    private Optional<TimeCard> settleIfDue(Optional<TimeCard> card, int week) {
        // PAYCALC-R01: only approved cards of the requested week; all others stay as they are, without a message.
        card.filter(c -> c.week() == week && c.isApproved()).ifPresent(this::settle);
        return card;
    }

    private void settle(TimeCard card) {
        // PAYCALC-R02: the employee must exist and be active now; rate and salary are today's values too.
        Optional<Employee> employee = employees.find(card.employeeNumber()).filter(Employee::isActive);
        if (employee.isPresent()) {
            pay(employee.get(), card);
        } else {
            // PAYCALC-R03: otherwise the card is marked as an error and nothing is paid.
            timeCards.update(card.rejected());
        }
    }

    private void pay(Employee employee, TimeCard card) {
        BigDecimal gross = GrossPay.of(employee, card);
        BigDecimal tax = WeeklyTax.on(gross);
        // PAYCALC-R10: net is gross minus tax. Always fits: tax is zero or a part of a positive gross.
        BigDecimal net = gross.subtract(tax);
        // PAYCALC-R11: one pay record per card, also for zero pay and without looking for an earlier one.
        payHistory.add(new PayRecord(card.employeeNumber(), card.week(), gross, tax, net));
        // PAYCALC-R12: a processed card is not paid again by a later run.
        timeCards.update(card.processed());
    }
}
