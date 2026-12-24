package com.workbench.payroll.service;

import com.workbench.payroll.model.Employee;
import com.workbench.payroll.model.FieldLimits;
import com.workbench.payroll.model.PayRecord;
import com.workbench.payroll.repository.EmployeeRepository;
import com.workbench.payroll.repository.PayHistoryRepository;
import com.workbench.payroll.repository.UnitOfWork;
import java.time.LocalDate;
import java.util.List;

public class PayRegisterService implements PayRegister {
    private static final int WAGES_ACCOUNT = 600000;
    private static final int TAX_PAYABLE_ACCOUNT = 230000;
    private static final int BANK_ACCOUNT = 100000;
    private static final String PAYROLL_SOURCE = "PAY";

    private final PayHistoryRepository payHistory;
    private final EmployeeRepository employees;
    private final PayRegisterPrinter printer;
    private final LedgerPosting ledger;
    private final UnitOfWork unitOfWork;
    private final LocalDate jobDate;

    public PayRegisterService(PayHistoryRepository payHistory, EmployeeRepository employees,
            PayRegisterPrinter printer, LedgerPosting ledger, UnitOfWork unitOfWork, LocalDate jobDate) {
        this.payHistory = payHistory;
        this.employees = employees;
        this.printer = printer;
        this.ledger = ledger;
        this.unitOfWork = unitOfWork;
        this.jobDate = jobDate;
    }

    @Override
    public PayRegisterReport run(int week) {
        FieldLimits.number(week, 6, "PWEEK");
        // PAYREG-R10: always the whole week, also when it was posted before.
        PayRegisterReport report = report(payHistory.findByWeek(week));
        // PAYREG-R05: printed before the ledger is posted, also for a week without pay.
        printer.print(report);
        postToLedger(report.totals(), week);
        return report;
    }

    private PayRegisterReport report(List<PayRecord> payRecords) {
        // PAYREG-R01: every pay record of the week, in the order of the table.
        List<PayRegisterLine> lines = payRecords.stream().map(this::line).toList();
        // PAYREG-R04: totals start at zero in every run and silently lose high digits after every add.
        PayRegisterTotals totals = PayRegisterTotals.ZERO;
        for (PayRecord payRecord : payRecords) {
            totals = totals.plusLosingHighDigits(payRecord);
        }
        // PAYREG-R03: the heading shows the job date and not the week; when to repeat it is up to the printer.
        return new PayRegisterReport(jobDate, lines, totals);
    }

    private PayRegisterLine line(PayRecord payRecord) {
        // PAYREG-R02: no name if the employee no longer exists; the status does not matter.
        String name = employees.find(payRecord.employeeNumber()).map(Employee::name).orElse("");
        return new PayRegisterLine(
                payRecord.employeeNumber(), name, payRecord.gross(), payRecord.tax(), payRecord.net());
    }

    private void postToLedger(PayRegisterTotals totals, int week) {
        // PAYREG-R11 (changed): the three postings are saved together.
        // PAYREG-R09: marked as payroll, with the week as reference.
        unitOfWork.execute(() -> {
            // PAYREG-R06: gross pay is a debit to wages.
            ledger.post(WAGES_ACCOUNT, totals.gross(), PAYROLL_SOURCE, week);
            // PAYREG-R07: tax is a credit to tax payable.
            ledger.post(TAX_PAYABLE_ACCOUNT, totals.tax().negate(), PAYROLL_SOURCE, week);
            // PAYREG-R08: net pay is a credit to the bank.
            ledger.post(BANK_ACCOUNT, totals.net().negate(), PAYROLL_SOURCE, week);
        });
    }
}
